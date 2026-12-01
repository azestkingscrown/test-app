package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.ChatMessageEntity
import com.example.data.model.DeviceCalendarEvent
import com.example.data.model.DeviceContactItem
import com.example.data.model.MessageType
import com.example.data.model.ScheduleEntity
import com.example.data.model.ServerConfig
import com.example.data.model.SharedContactEntity
import com.example.data.model.SyncState
import com.example.data.repository.CircleRepository
import com.example.util.DateUtils
import com.example.util.YearMonthKey
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CircleViewModel(
    private val repository: CircleRepository,
) : ViewModel() {

    val schedules: StateFlow<List<ScheduleEntity>> = repository.schedulesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val contacts: StateFlow<List<SharedContactEntity>> = repository.contactsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val messages: StateFlow<List<ChatMessageEntity>> = repository.messagesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val serverConfig: StateFlow<ServerConfig> = repository.serverConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ServerConfig())

    val syncState: StateFlow<SyncState> = repository.syncState

    private val _displayedMonth = MutableStateFlow(DateUtils.currentYearMonth())
    val displayedMonth: StateFlow<YearMonthKey> = _displayedMonth.asStateFlow()

    private val _selectedDateKey = MutableStateFlow(DateUtils.todayKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _deviceCalendarEvents = MutableStateFlow<List<DeviceCalendarEvent>>(emptyList())
    val deviceCalendarEvents: StateFlow<List<DeviceCalendarEvent>> = _deviceCalendarEvents.asStateFlow()

    private val _deviceContacts = MutableStateFlow<List<DeviceContactItem>>(emptyList())
    val deviceContacts: StateFlow<List<DeviceContactItem>> = _deviceContacts.asStateFlow()

    private val _connectionTestMessage = MutableStateFlow<String?>(null)
    val connectionTestMessage: StateFlow<String?> = _connectionTestMessage.asStateFlow()

    private val _isTestingConnection = MutableStateFlow(false)
    val isTestingConnection: StateFlow<Boolean> = _isTestingConnection.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    fun hasContactsPermission(): Boolean = repository.deviceBridge.hasContactsPermission()
    fun hasCalendarPermission(): Boolean = repository.deviceBridge.hasCalendarPermission()

    fun selectDate(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun prevMonth() {
        _displayedMonth.value = _displayedMonth.value.prevMonth()
    }

    fun nextMonth() {
        _displayedMonth.value = _displayedMonth.value.nextMonth()
    }

    fun jumpToToday() {
        _displayedMonth.value = DateUtils.currentYearMonth()
        _selectedDateKey.value = DateUtils.todayKey()
    }

    fun addSchedule(
        title: String,
        dateKey: String,
        startTime: String,
        endTime: String,
        location: String,
        memo: String,
        colorIndex: Int,
        alsoSaveToDeviceCalendar: Boolean,
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val saved = repository.saveSchedule(
                ScheduleEntity(
                    title = title.trim(),
                    dateKey = dateKey,
                    startTime = startTime,
                    endTime = endTime,
                    location = location.trim(),
                    memo = memo.trim(),
                    colorIndex = colorIndex,
                ),
            )
            if (alsoSaveToDeviceCalendar) {
                repository.deviceBridge.exportScheduleToDeviceCalendar(saved)
                    .onSuccess { emitMessage("공유 일정이 저장되고 기기 캘린더에도 등록되었습니다.") }
                    .onFailure { emitMessage("공유 일정은 저장됐지만 기기 캘린더 등록 실패: ${it.message}") }
            } else {
                emitMessage("공유 일정이 등록되었습니다.")
            }
        }
    }

    fun deleteSchedule(id: String) {
        viewModelScope.launch {
            repository.deleteSchedule(id)
            emitMessage("일정이 삭제되었습니다.")
        }
    }

    fun exportScheduleToDevice(schedule: ScheduleEntity) {
        viewModelScope.launch {
            repository.deviceBridge.exportScheduleToDeviceCalendar(schedule)
                .onSuccess { emitMessage("'${schedule.title}' 일정을 기기 캘린더에 저장했습니다.") }
                .onFailure { emitMessage(it.message ?: "기기 캘린더 저장에 실패했습니다.") }
        }
    }

    fun loadDeviceCalendarEvents() {
        viewModelScope.launch {
            repository.deviceBridge.readDeviceCalendarEvents()
                .onSuccess { events ->
                    _deviceCalendarEvents.value = events
                    if (events.isEmpty()) {
                        emitMessage("가져올 기기 캘린더 일정이 없습니다.")
                    }
                }
                .onFailure { emitMessage(it.message ?: "기기 캘린더를 읽을 수 없습니다.") }
        }
    }

    fun importDeviceCalendarEvents(selected: List<DeviceCalendarEvent>) {
        if (selected.isEmpty()) return
        viewModelScope.launch {
            selected.forEach { ev ->
                repository.saveSchedule(
                    ScheduleEntity(
                        title = ev.title,
                        dateKey = ev.dateKey,
                        startTime = ev.startTime,
                        endTime = ev.endTime,
                        location = ev.location,
                        memo = ev.description,
                        colorIndex = 0,
                    ),
                )
            }
            emitMessage("기기 캘린더에서 일정 ${selected.size}건을 가져왔습니다.")
        }
    }

    fun exportSchedulesIcs(uri: Uri) {
        viewModelScope.launch {
            val list = schedules.value
            if (list.isEmpty()) {
                emitMessage("내보낼 일정이 없습니다.")
                return@launch
            }
            val ics = repository.deviceBridge.buildIcsContent(list)
            repository.deviceBridge.writeTextToUri(uri, ics)
                .onSuccess { emitMessage("일정 ${list.size}건을 ICS 파일로 저장했습니다.") }
                .onFailure { emitMessage("ICS 저장 실패: ${it.message}") }
        }
    }

    fun addContact(
        name: String,
        phoneNumber: String,
        groupTag: String,
        memo: String,
    ) {
        if (name.isBlank() || phoneNumber.isBlank()) return
        viewModelScope.launch {
            repository.saveContact(
                SharedContactEntity(
                    name = name.trim(),
                    phoneNumber = phoneNumber.trim(),
                    groupTag = groupTag.trim().ifEmpty { "지인" },
                    memo = memo.trim(),
                ),
            )
            emitMessage("공유 연락처에 '${name.trim()}'님이 추가되었습니다.")
        }
    }

    fun deleteContact(id: String) {
        viewModelScope.launch {
            repository.deleteContact(id)
            emitMessage("연락처가 삭제되었습니다.")
        }
    }

    fun exportContactToDevice(contact: SharedContactEntity) {
        viewModelScope.launch {
            repository.deviceBridge.exportContactToDevice(contact)
                .onSuccess { emitMessage("'${contact.name}'님을 기기 연락처에 저장했습니다.") }
                .onFailure { emitMessage(it.message ?: "기기 연락처 저장에 실패했습니다.") }
        }
    }

    fun exportContactVcf(contact: SharedContactEntity, uri: Uri) {
        viewModelScope.launch {
            val vcf = repository.deviceBridge.buildVcfContent(contact)
            repository.deviceBridge.writeTextToUri(uri, vcf)
                .onSuccess { emitMessage("'${contact.name}' 연락처를 VCF 파일로 저장했습니다.") }
                .onFailure { emitMessage("VCF 저장 실패: ${it.message}") }
        }
    }

    fun loadDeviceContacts() {
        viewModelScope.launch {
            repository.deviceBridge.readDeviceContacts()
                .onSuccess { items ->
                    _deviceContacts.value = items
                    if (items.isEmpty()) {
                        emitMessage("기기에서 불러올 연락처가 없습니다.")
                    }
                }
                .onFailure { emitMessage(it.message ?: "기기 연락처를 읽을 수 없습니다.") }
        }
    }

    fun importDeviceContacts(selected: List<DeviceContactItem>, groupTag: String = "지인") {
        if (selected.isEmpty()) return
        viewModelScope.launch {
            selected.forEach { item ->
                repository.saveContact(
                    SharedContactEntity(
                        name = item.name,
                        phoneNumber = item.phoneNumber,
                        groupTag = groupTag,
                    ),
                )
            }
            emitMessage("기기 연락처 ${selected.size}건을 공유 목록에 추가했습니다.")
        }
    }

    fun sendTextMessage(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.sendMessage(text = text, messageType = MessageType.TEXT)
        }
    }

    fun sendPhotoAttachment(uri: Uri, caption: String = "") {
        viewModelScope.launch {
            repository.deviceBridge.copyUriToInternalCache(uri)
                .onSuccess { cached ->
                    repository.sendMessage(
                        text = caption.ifBlank { "사진을 공유했습니다." },
                        messageType = MessageType.IMAGE,
                        attachmentName = cached.displayName,
                        attachmentLocalPath = cached.localFile.absolutePath,
                        attachmentMimeType = cached.mimeType,
                    )
                }
                .onFailure { emitMessage("사진 첨부 실패: ${it.message}") }
        }
    }

    fun sendFileAttachment(uri: Uri) {
        viewModelScope.launch {
            repository.deviceBridge.copyUriToInternalCache(uri)
                .onSuccess { cached ->
                    repository.sendMessage(
                        text = "파일을 공유했습니다.",
                        messageType = MessageType.FILE,
                        attachmentName = cached.displayName,
                        attachmentLocalPath = cached.localFile.absolutePath,
                        attachmentMimeType = cached.mimeType,
                    )
                }
                .onFailure { emitMessage("파일 첨부 실패: ${it.message}") }
        }
    }

    fun saveAttachmentToStorage(localPath: String, destUri: Uri) {
        viewModelScope.launch {
            repository.deviceBridge.copyLocalFileToUri(localPath, destUri)
                .onSuccess { emitMessage("첨부파일을 기기 저장소에 저장했습니다.") }
                .onFailure { emitMessage("파일 저장 실패: ${it.message}") }
        }
    }

    fun shareScheduleToChat(schedule: ScheduleEntity) {
        viewModelScope.launch {
            val summary = buildString {
                append("${schedule.title}\n")
                append("${DateUtils.formatKoreanShortDate(schedule.dateKey)} ${schedule.startTime}~${schedule.endTime}")
                if (schedule.location.isNotBlank()) append("\n장소: ${schedule.location}")
            }
            repository.sendMessage(
                text = summary,
                messageType = MessageType.SCHEDULE,
                attachmentName = schedule.title,
            )
            emitMessage("일정을 채팅방에 공유했습니다.")
        }
    }

    fun shareContactToChat(contact: SharedContactEntity) {
        viewModelScope.launch {
            val summary = buildString {
                append("${contact.name} (${contact.groupTag})\n")
                append(contact.phoneNumber)
                if (contact.memo.isNotBlank()) append("\n메모: ${contact.memo}")
            }
            repository.sendMessage(
                text = summary,
                messageType = MessageType.CONTACT,
                attachmentName = contact.name,
            )
            emitMessage("연락처를 채팅방에 공유했습니다.")
        }
    }

    fun saveServerSettings(
        serverBaseUrl: String,
        groupId: String,
        authToken: String,
        myDisplayName: String,
        myPhoneNumber: String,
        syncAfterSave: Boolean,
    ) {
        viewModelScope.launch {
            repository.saveServerConfig(
                serverBaseUrl = serverBaseUrl,
                groupId = groupId,
                authToken = authToken,
                myDisplayName = myDisplayName,
                myPhoneNumber = myPhoneNumber,
            )
            if (syncAfterSave && serverBaseUrl.trim().isNotEmpty()) {
                syncNow()
            } else {
                emitMessage("설정이 저장되었습니다.")
            }
        }
    }

    fun testServerConnection(
        serverBaseUrl: String,
        groupId: String,
        authToken: String,
    ) {
        viewModelScope.launch {
            _isTestingConnection.value = true
            _connectionTestMessage.value = null
            val testConfig = ServerConfig(
                serverBaseUrl = serverBaseUrl.trim(),
                groupId = groupId.trim().ifEmpty { "my-circle" },
                authToken = authToken.trim(),
            )
            repository.testConnection(testConfig)
                .onSuccess { msg -> _connectionTestMessage.value = "성공: $msg" }
                .onFailure { err -> _connectionTestMessage.value = "실패: ${err.message}" }
            _isTestingConnection.value = false
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            repository.syncAll()
                .onSuccess { msg -> emitMessage(msg) }
                .onFailure { err -> emitMessage(err.message ?: "동기화에 실패했습니다.") }
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            repository.exportBackupJson(uri)
                .onSuccess { emitMessage(it) }
                .onFailure { emitMessage("백업 실패: ${it.message}") }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            repository.importBackupJson(uri)
                .onSuccess { emitMessage(it) }
                .onFailure { emitMessage("복원 실패: ${it.message}") }
        }
    }

    fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    class Factory(private val repository: CircleRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CircleViewModel(repository) as T
        }
    }
}
