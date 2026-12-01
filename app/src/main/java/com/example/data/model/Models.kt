package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass
import java.util.UUID

object SyncStatus {
    const val SYNCED = "SYNCED"
    const val PENDING = "PENDING"
    const val FAILED = "FAILED"
}

object MessageType {
    const val TEXT = "TEXT"
    const val IMAGE = "IMAGE"
    const val FILE = "FILE"
    const val SCHEDULE = "SCHEDULE"
    const val CONTACT = "CONTACT"
}

@Entity(tableName = "schedules")
@JsonClass(generateAdapter = true)
data class ScheduleEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val dateKey: String, // yyyy-MM-dd
    val startTime: String, // HH:mm
    val endTime: String, // HH:mm
    val location: String = "",
    val memo: String = "",
    val authorName: String = "",
    val colorIndex: Int = 0,
    val syncStatus: String = SyncStatus.PENDING,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "shared_contacts")
@JsonClass(generateAdapter = true)
data class SharedContactEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val phoneNumber: String,
    val groupTag: String = "지인",
    val memo: String = "",
    val sharedBy: String = "",
    val syncStatus: String = SyncStatus.PENDING,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "chat_messages")
@JsonClass(generateAdapter = true)
data class ChatMessageEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val senderName: String,
    val isMine: Boolean = true,
    val text: String,
    val messageType: String = MessageType.TEXT,
    val attachmentName: String? = null,
    val attachmentUri: String? = null,
    val attachmentRemoteUrl: String? = null,
    val attachmentMimeType: String? = null,
    val syncStatus: String = SyncStatus.PENDING,
    val timestamp: Long = System.currentTimeMillis(),
)

data class ServerConfig(
    val serverBaseUrl: String = "",
    val groupId: String = "my-circle",
    val authToken: String = "",
    val myDisplayName: String = "나",
    val myPhoneNumber: String = "",
    val lastSyncedAt: Long = 0L,
) {
    val isConfigured: Boolean
        get() = serverBaseUrl.trim().startsWith("http://") || serverBaseUrl.trim().startsWith("https://")

    fun normalizedBaseUrl(): String {
        val trimmed = serverBaseUrl.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }
}

sealed class SyncState {
    data object LocalOnly : SyncState()
    data object Syncing : SyncState()
    data class Connected(val lastSyncedAt: Long, val message: String = "") : SyncState()
    data class Error(val message: String) : SyncState()
}

data class DeviceCalendarEvent(
    val deviceEventId: Long,
    val title: String,
    val dateKey: String,
    val startTime: String,
    val endTime: String,
    val location: String,
    val description: String,
)

data class DeviceContactItem(
    val deviceContactId: String,
    val name: String,
    val phoneNumber: String,
)

@JsonClass(generateAdapter = true)
data class CircleBackupPayload(
    val exportedAt: Long = System.currentTimeMillis(),
    val groupId: String = "",
    val schedules: List<ScheduleEntity> = emptyList(),
    val contacts: List<SharedContactEntity> = emptyList(),
    val messages: List<ChatMessageEntity> = emptyList(),
)
