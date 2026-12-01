package com.example.data.remote

import com.example.data.model.ChatMessageEntity
import com.example.data.model.ScheduleEntity
import com.example.data.model.ServerConfig
import com.example.data.model.SharedContactEntity
import com.example.data.model.SyncStatus
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class HealthResponse(
    val status: String? = "ok",
    val serverName: String? = null,
    val timestamp: Long? = null,
)

@JsonClass(generateAdapter = true)
data class ScheduleDto(
    val id: String,
    val title: String,
    val dateKey: String,
    val startTime: String,
    val endTime: String,
    val location: String = "",
    val memo: String = "",
    val authorName: String = "",
    val colorIndex: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)

@JsonClass(generateAdapter = true)
data class ContactDto(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val groupTag: String = "지인",
    val memo: String = "",
    val sharedBy: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
)

@JsonClass(generateAdapter = true)
data class ChatMessageDto(
    val id: String,
    val senderName: String,
    val text: String,
    val messageType: String = "TEXT",
    val attachmentName: String? = null,
    val attachmentRemoteUrl: String? = null,
    val attachmentMimeType: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
)

@JsonClass(generateAdapter = true)
data class AttachmentUploadResponse(
    val url: String,
    val fileName: String? = null,
)

interface ExternalServerApi {
    @GET("health")
    suspend fun checkHealth(): Response<HealthResponse>

    @GET("groups/{groupId}/schedules")
    suspend fun getSchedules(@Path("groupId") groupId: String): List<ScheduleDto>

    @POST("groups/{groupId}/schedules")
    suspend fun upsertSchedule(
        @Path("groupId") groupId: String,
        @Body schedule: ScheduleDto,
    ): ScheduleDto

    @DELETE("groups/{groupId}/schedules/{id}")
    suspend fun deleteSchedule(
        @Path("groupId") groupId: String,
        @Path("id") id: String,
    ): Response<Unit>

    @GET("groups/{groupId}/contacts")
    suspend fun getContacts(@Path("groupId") groupId: String): List<ContactDto>

    @POST("groups/{groupId}/contacts")
    suspend fun upsertContact(
        @Path("groupId") groupId: String,
        @Body contact: ContactDto,
    ): ContactDto

    @DELETE("groups/{groupId}/contacts/{id}")
    suspend fun deleteContact(
        @Path("groupId") groupId: String,
        @Path("id") id: String,
    ): Response<Unit>

    @GET("groups/{groupId}/messages")
    suspend fun getMessages(@Path("groupId") groupId: String): List<ChatMessageDto>

    @POST("groups/{groupId}/messages")
    suspend fun postMessage(
        @Path("groupId") groupId: String,
        @Body message: ChatMessageDto,
    ): ChatMessageDto

    @Multipart
    @POST("groups/{groupId}/attachments")
    suspend fun uploadAttachment(
        @Path("groupId") groupId: String,
        @Part file: MultipartBody.Part,
    ): AttachmentUploadResponse
}

object ExternalServerClient {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun create(config: ServerConfig): ExternalServerApi? {
        if (!config.isConfigured) return null
        val baseUrl = config.normalizedBaseUrl()
        val logger = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        val okHttp = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val builder = chain.request().newBuilder()
                    .header("Accept", "application/json")
                    .header("X-Group-Id", config.groupId)
                if (config.authToken.isNotBlank()) {
                    builder.header("Authorization", "Bearer ${config.authToken}")
                }
                chain.proceed(builder.build())
            }
            .addInterceptor(logger)
            .build()

        return runCatching {
            Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(okHttp)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(ExternalServerApi::class.java)
        }.getOrNull()
    }
}

fun ScheduleEntity.toDto(): ScheduleDto = ScheduleDto(
    id = id,
    title = title,
    dateKey = dateKey,
    startTime = startTime,
    endTime = endTime,
    location = location,
    memo = memo,
    authorName = authorName,
    colorIndex = colorIndex,
    updatedAt = updatedAt,
)

fun ScheduleDto.toEntity(): ScheduleEntity = ScheduleEntity(
    id = id,
    title = title,
    dateKey = dateKey,
    startTime = startTime,
    endTime = endTime,
    location = location,
    memo = memo,
    authorName = authorName,
    colorIndex = colorIndex,
    syncStatus = SyncStatus.SYNCED,
    updatedAt = updatedAt,
)

fun SharedContactEntity.toDto(): ContactDto = ContactDto(
    id = id,
    name = name,
    phoneNumber = phoneNumber,
    groupTag = groupTag,
    memo = memo,
    sharedBy = sharedBy,
    updatedAt = updatedAt,
)

fun ContactDto.toEntity(): SharedContactEntity = SharedContactEntity(
    id = id,
    name = name,
    phoneNumber = phoneNumber,
    groupTag = groupTag,
    memo = memo,
    sharedBy = sharedBy,
    syncStatus = SyncStatus.SYNCED,
    updatedAt = updatedAt,
)

fun ChatMessageEntity.toDto(): ChatMessageDto = ChatMessageDto(
    id = id,
    senderName = senderName,
    text = text,
    messageType = messageType,
    attachmentName = attachmentName,
    attachmentRemoteUrl = attachmentRemoteUrl,
    attachmentMimeType = attachmentMimeType,
    timestamp = timestamp,
)

fun ChatMessageDto.toEntity(myDisplayName: String): ChatMessageEntity = ChatMessageEntity(
    id = id,
    senderName = senderName,
    isMine = senderName == myDisplayName,
    text = text,
    messageType = messageType,
    attachmentName = attachmentName,
    attachmentUri = null,
    attachmentRemoteUrl = attachmentRemoteUrl,
    attachmentMimeType = attachmentMimeType,
    syncStatus = SyncStatus.SYNCED,
    timestamp = timestamp,
)
