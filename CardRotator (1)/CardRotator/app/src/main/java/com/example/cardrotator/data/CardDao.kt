package com.example.cardrotator.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {
    @Query("SELECT * FROM cards ORDER BY sortOrder, id")
    fun observeCards(): Flow<List<CardEntity>>

    @Query("SELECT * FROM cards ORDER BY sortOrder, id")
    suspend fun getAllCards(): List<CardEntity>

    @Query("SELECT * FROM cards WHERE number = :number LIMIT 1")
    suspend fun findByNumber(number: String): CardEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM cards")
    suspend fun maxSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCard(card: CardEntity): Long

    @Query("UPDATE cards SET nickname = :name WHERE id = :id")
    suspend fun renameCard(id: Long, name: String)

    @Query("UPDATE cards SET number = :number, format = :format WHERE id = :id")
    suspend fun updateNumber(id: Long, number: String, format: String)

    @Query("UPDATE cards SET sortOrder = :order WHERE id = :id")
    suspend fun setSortOrder(id: Long, order: Int)

    @Query("DELETE FROM cards WHERE id = :id")
    suspend fun deleteCard(id: Long)

    @Query("SELECT * FROM usage WHERE date = :date")
    fun observeUsage(date: String): Flow<List<UsageEntity>>

    @Query("SELECT * FROM usage WHERE cardId = :cardId ORDER BY timestamp DESC")
    fun observeHistory(cardId: Long): Flow<List<UsageEntity>>

    /** Returns -1 if this card is already used on that date. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUsage(usage: UsageEntity): Long

    @Query("DELETE FROM usage WHERE id = :id")
    suspend fun deleteUsage(id: Long)

    @Query("DELETE FROM usage WHERE date = :date")
    suspend fun deleteUsageForDate(date: String)

    /** Keeps the per-card counters in sync with the usage table (the source of truth). */
    @Query(
        "UPDATE cards SET " +
            "usageCount = (SELECT COUNT(*) FROM usage WHERE usage.cardId = cards.id), " +
            "lastUsedDate = (SELECT MAX(date) FROM usage WHERE usage.cardId = cards.id)"
    )
    suspend fun recomputeStats()
}
