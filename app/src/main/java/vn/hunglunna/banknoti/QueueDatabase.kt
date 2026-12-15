package vn.hunglunna.banknoti

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

@Entity(tableName = "queued_transactions")
data class QueuedTransaction(
    @PrimaryKey val transactionId: String,
    val encryptedPayload: String,
    val status: String = "PENDING",
    val createdAt: Long = System.currentTimeMillis(),
    val lastError: String? = null
)

@Dao
interface QueueDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(item: QueuedTransaction): Long

    @Query("SELECT * FROM queued_transactions WHERE transactionId = :id LIMIT 1")
    suspend fun getById(id: String): QueuedTransaction?

    @Query("SELECT transactionId FROM queued_transactions WHERE status = 'PENDING' ORDER BY createdAt ASC")
    suspend fun pendingIds(): List<String>

    @Query("UPDATE queued_transactions SET status = 'SENT', lastError = NULL WHERE transactionId = :id")
    suspend fun markSent(id: String)

    @Query("UPDATE queued_transactions SET status = 'FAILED', lastError = :error WHERE transactionId = :id")
    suspend fun markFailed(id: String, error: String)

    @Query("UPDATE queued_transactions SET lastError = :reason WHERE transactionId = :id AND status = 'PENDING'")
    suspend fun notePending(id:String,reason:String)

    @Query("UPDATE queued_transactions SET status = 'PENDING', lastError = NULL WHERE transactionId = :id")
    suspend fun markPending(id: String)

    @Query("UPDATE queued_transactions SET status = 'PENDING', lastError = NULL WHERE status = 'FAILED'")
    suspend fun resetFailedToPending()

    @Query("SELECT * FROM queued_transactions ORDER BY createdAt DESC LIMIT 50")
    suspend fun recent(): List<QueuedTransaction>
    @Query("SELECT * FROM queued_transactions ORDER BY createdAt DESC LIMIT 1000")
    suspend fun historyRows(): List<QueuedTransaction>
    @Query("UPDATE queued_transactions SET encryptedPayload = :payload, status = 'PENDING', lastError = NULL WHERE transactionId = :id AND status != 'SENT'")
    suspend fun saveReview(id:String,payload:String):Int
    @Query("DELETE FROM queued_transactions")
    suspend fun clear()
    @Query("SELECT COUNT(*) FROM queued_transactions WHERE status = 'PENDING'")
    suspend fun pendingCount(): Int
}

@Database(
    entities = [QueuedTransaction::class],
    version = 1,
    exportSchema = false
)
abstract class BankNotiDatabase : RoomDatabase() {
    abstract fun queueDao(): QueueDao

    companion object {
        @Volatile
        private var INSTANCE: BankNotiDatabase? = null

        fun get(context: Context): BankNotiDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BankNotiDatabase::class.java,
                    "banknoti-queue.db"
                ).build().also { INSTANCE = it }
            }
    }
}
