package com.example.data.repository

import android.net.Uri
import com.example.data.device.DeviceBridge
import com.example.data.local.AppDatabase
import com.example.data.local.ServerPreferences
import com.example.data.model.ChatMessageEntity
import com.example.data.model.CircleBackupPayload
import com.example.data.model.MessageType
import com.example.data.model.ScheduleEntity
import com.example.data.model.ServerConfig
import com.example.data.model.SharedContactEntity
import com.example.data.model.SyncState
import com.example.data.model.SyncStatus
import com.example.data.remote.ExternalServerClient
import com.example.data.remote.toDto
import com.example.data.remote.toEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

class CircleRepository(
    private val database: AppDatabase,
    private val preferences: ServerPreferences,
    val deviceBridge: DeviceBridge,
) {
    private val scheduleDao = database.scheduleDao()
    private val contactDao = database.contactDao()
    private val chatDao = database.chatDao()

    val schedulesFlow: Flow<List<ScheduleEntity>> = scheduleDao.observeAll()
    val contactsFlow: Flow<List<SharedContactEntity>> = contactDao.observeAll()
    val messagesFlow: Flow<List<ChatMessageEntity>> = chatDao.observeAll()
    val serverConfigFlow: Flow<ServerConfig> = preferences.configFlow

    private val _syncState = MutableStateFlow<SyncState>(SyncState.LocalOnly)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    suspend fun saveServerConfig(
        serverBaseUrl: String,
        groupId: String,
        authToken: String,
        myDisplayName: String,
        myPhoneNumber: String,
    ) {
        preferences.saveConfig(
            serverBaseUrl = serverBaseUrl,
            groupId = groupId,
            authToken = authToken,
            myDisplayName = myDisplayName,
            myPhoneNumber = myPhoneNumber,
        )
        val config = preferences.getConfigOnce()
        if (!config.isConfigured) {
            _syncState.value = SyncState.LocalOnly
        }
    }

    suspend fun testConnection(configOverride: ServerConfig? = null): Result<String> = withContext(Dispatchers.IO) {
        val config = configOverride ?: preferences.getConfigOnce()
        val api = ExternalServerClient.create(config)
            ?: return@withContext Result.failure(IllegalArgumentException("올바른 외부 서버 주소(http:// 또는 https://)를 입력해주세요."))
        runCatching {
            val start = System.currentTimeMillis()
            val response = api.checkHealth()
            val elapsed = System.currentTimeMillis() - start
            if (response.isSuccessful) {
                val serverName = response.body()?.serverName?.takeIf { it.isNotBlank() } ?: "외부 공유 서버"
                "$serverName 연결 성공 (${elapsed}ms)"
            } else {
                throw IllegalStateException("서버 응답 오류 (HTTP ${response.code()})")
            }
        }
    }

    suspend fun syncAll(): Result<String> = withContext(Dispatchers.IO) {
        val config = preferences.getConfigOnce()
        if (!config.isConfigured) {
            _syncState.value = SyncState.LocalOnly
            return@withContext Result.failure(IllegalStateException("외부 서버 주소가 아직 설정되지 않았습니다."))
        }
        val api = ExternalServerClient.create(config)
            ?: run {
                val err = "외부 서버 주소 형식이 올바르지 않습니다."
                _syncState.value = SyncState.Error(err)
                return@withContext Result.failure(IllegalArgumentException(err))
            }

        _syncState.value = SyncState.Syncing
        runCatching {
            // 1. Push pending local items to external server
            scheduleDao.getPending().forEach { item ->
                api.upsertSchedule(config.groupId, item.toDto())
                scheduleDao.updateSyncStatus(item.id, SyncStatus.SYNCED)
            }
            contactDao.getPending().forEach { item ->
                api.upsertContact(config.groupId, item.toDto())
                contactDao.updateSyncStatus(item.id, SyncStatus.SYNCED)
            }
            chatDao.getPending().forEach { msg ->
                var remoteUrl = msg.attachmentRemoteUrl
                if (remoteUrl == null && !msg.attachmentUri.isNullOrBlank()) {
                    val localFile = File(msg.attachmentUri)
                    if (localFile.exists()) {
                        val mediaType = (msg.attachmentMimeType ?: "application/octet-stream").toMediaTypeOrNull()
                        val part = MultipartBody.Part.createFormData(
                            "file",
                            msg.attachmentName ?: localFile.name,
                            localFile.asRequestBody(mediaType),
                        )
                        remoteUrl = runCatching {
                            api.uploadAttachment(config.groupId, part).url
                        }.getOrNull()
                    }
                }
                val dto = msg.copy(attachmentRemoteUrl = remoteUrl).toDto()
                api.postMessage(config.groupId, dto)
                chatDao.updateSyncResult(msg.id, SyncStatus.SYNCED, remoteUrl)
            }

            // 2. Pull latest shared group data from external server
            val remoteSchedules = api.getSchedules(config.groupId).map { it.toEntity() }
            if (remoteSchedules.isNotEmpty()) scheduleDao.upsertAll(remoteSchedules)

            val remoteContacts = api.getContacts(config.groupId).map { it.toEntity() }
            if (remoteContacts.isNotEmpty()) contactDao.upsertAll(remoteContacts)

            val remoteMessages = api.getMessages(config.groupId).map { it.toEntity(config.myDisplayName) }
            if (remoteMessages.isNotEmpty()) chatDao.upsertAll(remoteMessages)

            val now = System.currentTimeMillis()
            preferences.updateLastSyncedAt(now)
            _syncState.value = SyncState.Connected(now, "동기화 완료")
            "외부 서버 동기화가 완료되었습니다."
        }.onFailure { e ->
            val msg = e.localizedMessage ?: "외부 서버에 연결할 수 없습니다."
            _syncState.value = SyncState.Error(msg)
        }
    }

    suspend fun saveSchedule(schedule: ScheduleEntity): ScheduleEntity = withContext(Dispatchers.IO) {
        val config = preferences.getConfigOnce()
        val withAuthor = schedule.copy(
            authorName = schedule.authorName.ifBlank { config.myDisplayName },
            syncStatus = SyncStatus.PENDING,
            updatedAt = System.currentTimeMillis(),
        )
        scheduleDao.upsert(withAuthor)

        val api = ExternalServerClient.create(config)
        if (api != null) {
            runCatching {
                api.upsertSchedule(config.groupId, withAuthor.toDto())
                scheduleDao.updateSyncStatus(withAuthor.id, SyncStatus.SYNCED)
                val now = System.currentTimeMillis()
                preferences.updateLastSyncedAt(now)
                _syncState.value = SyncState.Connected(now)
            }.onFailure {
                scheduleDao.updateSyncStatus(withAuthor.id, SyncStatus.FAILED)
                _syncState.value = SyncState.Error("일정이 로컬에 임시 저장되었습니다 (서버 전송 대기)")
            }
        }
        withAuthor
    }

    suspend fun deleteSchedule(id: String) = withContext(Dispatchers.IO) {
        scheduleDao.deleteById(id)
        val config = preferences.getConfigOnce()
        ExternalServerClient.create(config)?.let { api ->
            runCatching { api.deleteSchedule(config.groupId, id) }
        }
    }

    suspend fun saveContact(contact: SharedContactEntity): SharedContactEntity = withContext(Dispatchers.IO) {
        val config = preferences.getConfigOnce()
        val enriched = contact.copy(
            sharedBy = contact.sharedBy.ifBlank { config.myDisplayName },
            syncStatus = SyncStatus.PENDING,
            updatedAt = System.currentTimeMillis(),
        )
        contactDao.upsert(enriched)

        val api = ExternalServerClient.create(config)
        if (api != null) {
            runCatching {
                api.upsertContact(config.groupId, enriched.toDto())
                contactDao.updateSyncStatus(enriched.id, SyncStatus.SYNCED)
                val now = System.currentTimeMillis()
                preferences.updateLastSyncedAt(now)
                _syncState.value = SyncState.Connected(now)
            }.onFailure {
                contactDao.updateSyncStatus(enriched.id, SyncStatus.FAILED)
                _syncState.value = SyncState.Error("연락처가 로컬에 임시 저장되었습니다 (서버 전송 대기)")
            }
        }
        enriched
    }

    suspend fun deleteContact(id: String) = withContext(Dispatchers.IO) {
        contactDao.deleteById(id)
        val config = preferences.getConfigOnce()
        ExternalServerClient.create(config)?.let { api ->
            runCatching { api.deleteContact(config.groupId, id) }
        }
    }

    suspend fun sendMessage(
        text: String,
        messageType: String = MessageType.TEXT,
        attachmentName: String? = null,
        attachmentLocalPath: String? = null,
        attachmentMimeType: String? = null,
    ) = withContext(Dispatchers.IO) {
        val config = preferences.getConfigOnce()
        val message = ChatMessageEntity(
            senderName = config.myDisplayName,
            isMine = true,
            text = text.trim(),
            messageType = messageType,
            attachmentName = attachmentName,
            attachmentUri = attachmentLocalPath,
            attachmentMimeType = attachmentMimeType,
            syncStatus = SyncStatus.PENDING,
            timestamp = System.currentTimeMillis(),
        )
        chatDao.upsert(message)

        val api = ExternalServerClient.create(config)
        if (api != null) {
            runCatching {
                var remoteUrl: String? = null
                if (!attachmentLocalPath.isNullOrBlank()) {
                    val file = File(attachmentLocalPath)
                    if (file.exists()) {
                        val mediaType = (attachmentMimeType ?: "application/octet-stream").toMediaTypeOrNull()
                        val part = MultipartBody.Part.createFormData(
                            "file",
                            attachmentName ?: file.name,
                            file.asRequestBody(mediaType),
                        )
                        remoteUrl = runCatching {
                            api.uploadAttachment(config.groupId, part).url
                        }.getOrNull()
                    }
                }
                api.postMessage(config.groupId, message.copy(attachmentRemoteUrl = remoteUrl).toDto())
                chatDao.updateSyncResult(message.id, SyncStatus.SYNCED, remoteUrl)
                val now = System.currentTimeMillis()
                preferences.updateLastSyncedAt(now)
                _syncState.value = SyncState.Connected(now)
            }.onFailure {
                chatDao.updateSyncResult(message.id, SyncStatus.FAILED)
                _syncState.value = SyncState.Error("메시지 전송 대기 중 (외부 서버 미응답)")
            }
        }
    }

    suspend fun exportBackupJson(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val config = preferences.getConfigOnce()
            val payload = CircleBackupPayload(
                exportedAt = System.currentTimeMillis(),
                groupId = config.groupId,
                schedules = scheduleDao.getAllOnce(),
                contacts = contactDao.getAllOnce(),
                messages = chatDao.getAllOnce(),
            )
            val adapter = ExternalServerClient.moshi.adapter(CircleBackupPayload::class.java)
            val json = adapter.indent("  ").toJson(payload)
            deviceBridge.writeTextToUri(uri, json).getOrThrow()
            "일정 ${payload.schedules.size}건, 연락처 ${payload.contacts.size}건, 대화 ${payload.messages.size}건을 저장소에 백업했습니다."
        }
    }

    suspend fun importBackupJson(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val json = deviceBridge.readTextFromUri(uri).getOrThrow()
            val adapter = ExternalServerClient.moshi.adapter(CircleBackupPayload::class.java)
            val payload = adapter.fromJson(json)
                ?: throw IllegalArgumentException("올바른 우리모임 백업 파일 형식이 아닙니다.")
            if (payload.schedules.isNotEmpty()) scheduleDao.upsertAll(payload.schedules)
            if (payload.contacts.isNotEmpty()) contactDao.upsertAll(payload.contacts)
            if (payload.messages.isNotEmpty()) chatDao.upsertAll(payload.messages)
            "일정 ${payload.schedules.size}건, 연락처 ${payload.contacts.size}건, 대화 ${payload.messages.size}건을 복원했습니다."
        }
    }
}
