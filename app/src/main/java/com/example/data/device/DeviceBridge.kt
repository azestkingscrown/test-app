package com.example.data.device

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import com.example.data.model.DeviceCalendarEvent
import com.example.data.model.DeviceContactItem
import com.example.data.model.ScheduleEntity
import com.example.data.model.SharedContactEntity
import com.example.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.TimeZone

data class CachedAttachment(
    val displayName: String,
    val mimeType: String,
    val localFile: File,
)

class DeviceBridge(private val context: Context) {

    fun hasContactsPermission(): Boolean {
        val read = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
        val write = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS)
        return read == PackageManager.PERMISSION_GRANTED && write == PackageManager.PERMISSION_GRANTED
    }

    fun hasCalendarPermission(): Boolean {
        val read = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR)
        val write = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR)
        return read == PackageManager.PERMISSION_GRANTED && write == PackageManager.PERMISSION_GRANTED
    }

    suspend fun readDeviceContacts(): Result<List<DeviceContactItem>> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return@withContext Result.failure(SecurityException("연락처 읽기 권한이 필요합니다."))
        }
        runCatching {
            val result = LinkedHashMap<String, DeviceContactItem>()
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
            )
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numCol = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val id = cursor.getString(idCol) ?: continue
                    val name = cursor.getString(nameCol)?.trim().orEmpty()
                    val number = cursor.getString(numCol)?.trim().orEmpty()
                    if (name.isNotEmpty() && number.isNotEmpty()) {
                        val dedupeKey = "$name|$number"
                        if (!result.containsKey(dedupeKey)) {
                            result[dedupeKey] = DeviceContactItem(
                                deviceContactId = id,
                                name = name,
                                phoneNumber = number,
                            )
                        }
                    }
                }
            }
            result.values.toList()
        }
    }

    suspend fun exportContactToDevice(contact: SharedContactEntity): Result<Unit> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return@withContext Result.failure(SecurityException("연락처 쓰기 권한이 필요합니다."))
        }
        runCatching {
            val ops = ArrayList<ContentProviderOperation>()
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                    .build(),
            )
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
                    )
                    .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, contact.name)
                    .build(),
            )
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
                    )
                    .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, contact.phoneNumber)
                    .withValue(
                        ContactsContract.CommonDataKinds.Phone.TYPE,
                        ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE,
                    )
                    .build(),
            )
            val noteText = buildString {
                if (contact.groupTag.isNotBlank()) append("[${contact.groupTag}] ")
                if (contact.memo.isNotBlank()) append(contact.memo)
            }.trim()
            if (noteText.isNotEmpty()) {
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(
                            ContactsContract.Data.MIMETYPE,
                            ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE,
                        )
                        .withValue(ContactsContract.CommonDataKinds.Note.NOTE, noteText)
                        .build(),
                )
            }
            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            Unit
        }
    }

    suspend fun readDeviceCalendarEvents(): Result<List<DeviceCalendarEvent>> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return@withContext Result.failure(SecurityException("캘린더 읽기 권한이 필요합니다."))
        }
        runCatching {
            val now = System.currentTimeMillis()
            val pastWindow = now - 7L * 24 * 60 * 60 * 1000
            val futureWindow = now + 90L * 24 * 60 * 60 * 1000
            val projection = arrayOf(
                CalendarContract.Events._ID,
                CalendarContract.Events.TITLE,
                CalendarContract.Events.DTSTART,
                CalendarContract.Events.DTEND,
                CalendarContract.Events.EVENT_LOCATION,
                CalendarContract.Events.DESCRIPTION,
            )
            val selection = "${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} <= ? AND ${CalendarContract.Events.DELETED} != 1"
            val selectionArgs = arrayOf(pastWindow.toString(), futureWindow.toString())

            val events = mutableListOf<DeviceCalendarEvent>()
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${CalendarContract.Events.DTSTART} ASC",
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(CalendarContract.Events._ID)
                val titleCol = cursor.getColumnIndexOrThrow(CalendarContract.Events.TITLE)
                val startCol = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTSTART)
                val endCol = cursor.getColumnIndexOrThrow(CalendarContract.Events.DTEND)
                val locCol = cursor.getColumnIndexOrThrow(CalendarContract.Events.EVENT_LOCATION)
                val descCol = cursor.getColumnIndexOrThrow(CalendarContract.Events.DESCRIPTION)

                while (cursor.moveToNext()) {
                    val title = cursor.getString(titleCol)?.trim().orEmpty()
                    if (title.isEmpty()) continue
                    val startMillis = cursor.getLong(startCol)
                    val endMillis = cursor.getLong(endCol).let { if (it > startMillis) it else startMillis + 3600_000L }
                    events.add(
                        DeviceCalendarEvent(
                            deviceEventId = cursor.getLong(idCol),
                            title = title,
                            dateKey = DateUtils.millisToDateKey(startMillis),
                            startTime = DateUtils.millisToTime(startMillis),
                            endTime = DateUtils.millisToTime(endMillis),
                            location = cursor.getString(locCol)?.trim().orEmpty(),
                            description = cursor.getString(descCol)?.trim().orEmpty(),
                        ),
                    )
                }
            }
            events
        }
    }

    suspend fun exportScheduleToDeviceCalendar(schedule: ScheduleEntity): Result<Unit> = withContext(Dispatchers.IO) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return@withContext Result.failure(SecurityException("캘린더 쓰기 권한이 필요합니다."))
        }
        runCatching {
            val calendarId = findPrimaryWritableCalendarId()
                ?: throw IllegalStateException("기기에 쓰기 가능한 캘린더 계정이 없습니다.")

            val startMillis = DateUtils.combineToMillis(schedule.dateKey, schedule.startTime)
            val endMillis = DateUtils.combineToMillis(schedule.dateKey, schedule.endTime).let {
                if (it > startMillis) it else startMillis + 3600_000L
            }

            val values = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.TITLE, schedule.title)
                put(CalendarContract.Events.DTSTART, startMillis)
                put(CalendarContract.Events.DTEND, endMillis)
                put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
                put(CalendarContract.Events.EVENT_LOCATION, schedule.location)
                put(CalendarContract.Events.DESCRIPTION, schedule.memo)
            }
            val inserted = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
            if (inserted == null) {
                throw IllegalStateException("기기 캘린더 등록에 실패했습니다.")
            }
            Unit
        }
    }

    private fun findPrimaryWritableCalendarId(): Long? {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
        )
        var fallbackId: Long? = null
        context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            projection,
            "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?",
            arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
            null,
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
            val primaryCol = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.IS_PRIMARY)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                if (fallbackId == null) fallbackId = id
                if (cursor.getInt(primaryCol) == 1) return id
            }
        }
        return fallbackId
    }

    suspend fun copyUriToInternalCache(uri: Uri): Result<CachedAttachment> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = "첨부파일_${System.currentTimeMillis()}"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        c.getString(idx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    }
                }
            }
            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            val dir = File(context.filesDir, "shared_attachments").apply { mkdirs() }
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._가-힣-]"), "_")
            val destFile = File(dir, "${System.currentTimeMillis()}_$safeName")
            resolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("선택한 파일을 읽을 수 없습니다.")
            CachedAttachment(displayName = displayName, mimeType = mimeType, localFile = destFile)
        }
    }

    suspend fun writeTextToUri(uri: Uri, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
            } ?: throw IllegalStateException("저장소 파일에 쓸 수 없습니다.")
            Unit
        }
    }

    suspend fun readTextFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: throw IllegalStateException("저장소 파일을 읽을 수 없습니다.")
        }
    }

    suspend fun copyLocalFileToUri(sourcePath: String, destUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFile = File(sourcePath)
            if (!sourceFile.exists()) throw IllegalStateException("로컬 첨부파일을 찾을 수 없습니다.")
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: throw IllegalStateException("저장소 위치에 저장할 수 없습니다.")
            Unit
        }
    }

    fun buildIcsContent(schedules: List<ScheduleEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("BEGIN:VCALENDAR")
        sb.appendLine("VERSION:2.0")
        sb.appendLine("PRODID:-//Urimoim//Shared Circle Calendar//KO")
        for (item in schedules) {
            sb.appendLine("BEGIN:VEVENT")
            sb.appendLine("UID:${item.id}@urimoim")
            sb.appendLine("DTSTART:${DateUtils.formatIcsTimestamp(item.dateKey, item.startTime)}")
            sb.appendLine("DTEND:${DateUtils.formatIcsTimestamp(item.dateKey, item.endTime)}")
            sb.appendLine("SUMMARY:${item.title.replace("\n", " ")}")
            if (item.location.isNotBlank()) sb.appendLine("LOCATION:${item.location.replace("\n", " ")}")
            if (item.memo.isNotBlank()) sb.appendLine("DESCRIPTION:${item.memo.replace("\n", "\\n")}")
            sb.appendLine("END:VEVENT")
        }
        sb.appendLine("END:VCALENDAR")
        return sb.toString()
    }

    fun buildVcfContent(contact: SharedContactEntity): String {
        return buildString {
            appendLine("BEGIN:VCARD")
            appendLine("VERSION:3.0")
            appendLine("FN:${contact.name}")
            appendLine("N:${contact.name};;;;")
            appendLine("TEL;TYPE=CELL:${contact.phoneNumber}")
            if (contact.memo.isNotBlank() || contact.groupTag.isNotBlank()) {
                appendLine("NOTE:[${contact.groupTag}] ${contact.memo}".trim())
            }
            appendLine("END:VCARD")
        }
    }
}
