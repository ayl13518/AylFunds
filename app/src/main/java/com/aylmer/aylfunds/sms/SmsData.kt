package com.aylmer.aylfunds.sms

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import javax.inject.Singleton

/** A sender the user wants read, and the account its transactions belong to. */
@Entity(tableName = "sms_senders")
data class SmsSender(
    @PrimaryKey
    @ColumnInfo(collate = ColumnInfo.NOCASE)
    val sender: String,
    val accName: String,
)

/** A transaction read from a text. It changes no balance until the user confirms it. */
@Entity(
    tableName = "sms_drafts",
    indices = [Index(value = ["fingerprint"], unique = true)]
)
data class SmsDraft(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** Same transaction = same fingerprint, so a repeated text is not added twice. */
    val fingerprint: String,
    val sender: String,
    val tranType: String,
    val amount: Double,
    val dateTrans: String,
    val accName: String,
    val budName: String,
    val note: String,
    val status: String = PENDING,
) {
    companion object {
        const val PENDING = "Pending"
        const val CONFIRMED = "Confirmed"
        const val DISMISSED = "Dismissed"
    }
}

@Dao
interface SmsDao {
    @Query("SELECT * FROM sms_senders ORDER BY sender")
    fun getSenders(): Flow<List<SmsSender>>

    @Query("SELECT * FROM sms_senders WHERE sender = :sender COLLATE NOCASE LIMIT 1")
    suspend fun findSender(sender: String): SmsSender?

    @Upsert
    suspend fun upsertSender(sender: SmsSender)

    @Query("DELETE FROM sms_senders WHERE sender = :sender COLLATE NOCASE")
    suspend fun deleteSender(sender: String)

    @Query("SELECT * FROM sms_drafts WHERE status = 'Pending' ORDER BY dateTrans DESC, id DESC")
    fun getPendingDrafts(): Flow<List<SmsDraft>>

    /** Returns -1 when this transaction was already read before. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDraft(draft: SmsDraft): Long

    /** Returns 1 only for the call that made the change, so a double tap cannot confirm twice. */
    @Query("UPDATE sms_drafts SET status = :to WHERE id = :id AND status = :from")
    suspend fun changeStatus(id: Long, from: String, to: String): Int
}

/** Kept apart from the budget database, so changes here can never affect accounts or transactions. */
@Database(entities = [SmsSender::class, SmsDraft::class], version = 1, exportSchema = true)
abstract class SmsDatabase : RoomDatabase() {
    abstract fun smsDao(): SmsDao
}

@Module
@InstallIn(SingletonComponent::class)
object SmsModule {
    @Singleton
    @Provides
    fun provideSmsDatabase(@ApplicationContext context: Context): SmsDatabase =
        Room.databaseBuilder(context, SmsDatabase::class.java, "sms.db").build()

    @Provides
    fun provideSmsDao(database: SmsDatabase): SmsDao = database.smsDao()
}
