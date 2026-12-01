package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.ChatMessageEntity
import com.example.data.model.ScheduleEntity
import com.example.data.model.SharedContactEntity
import com.example.data.model.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY dateKey ASC, startTime ASC")
    fun observeAll(): Flow<List<ScheduleEntity>>

    @Query("SELECT * FROM schedules ORDER BY dateKey ASC, startTime ASC")
    suspend fun getAllOnce(): List<ScheduleEntity>

    @Query("SELECT * FROM schedules WHERE syncStatus != :synced")
    suspend fun getPending(synced: String = SyncStatus.SYNCED): List<ScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: ScheduleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(schedules: List<ScheduleEntity>)

    @Query("UPDATE schedules SET syncStatus = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: String, status: String)

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ContactDao {
    @Query("SELECT * FROM shared_contacts ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<SharedContactEntity>>

    @Query("SELECT * FROM shared_contacts ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllOnce(): List<SharedContactEntity>

    @Query("SELECT * FROM shared_contacts WHERE syncStatus != :synced")
    suspend fun getPending(synced: String = SyncStatus.SYNCED): List<SharedContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(contact: SharedContactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(contacts: List<SharedContactEntity>)

    @Query("UPDATE shared_contacts SET syncStatus = :status WHERE id = :id")
    suspend fun updateSyncStatus(id: String, status: String)

    @Query("DELETE FROM shared_contacts WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    suspend fun getAllOnce(): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages WHERE syncStatus != :synced")
    suspend fun getPending(synced: String = SyncStatus.SYNCED): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(message: ChatMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(messages: List<ChatMessageEntity>)

    @Query("UPDATE chat_messages SET syncStatus = :status, attachmentRemoteUrl = COALESCE(:remoteUrl, attachmentRemoteUrl) WHERE id = :id")
    suspend fun updateSyncResult(id: String, status: String, remoteUrl: String? = null)

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [
        ScheduleEntity::class,
        SharedContactEntity::class,
        ChatMessageEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scheduleDao(): ScheduleDao
    abstract fun contactDao(): ContactDao
    abstract fun chatDao(): ChatDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "urimoim_local_cache.db",
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also {
                    INSTANCE = it
                }
            }
        }
    }
}
