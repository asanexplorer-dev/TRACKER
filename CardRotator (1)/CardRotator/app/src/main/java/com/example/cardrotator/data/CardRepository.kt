package com.example.cardrotator.data

import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

sealed interface AddResult {
    data class Added(val card: CardEntity) : AddResult
    data class Duplicate(val existingNickname: String) : AddResult
}

class CardRepository(private val db: AppDatabase) {
    private val dao = db.dao()

    val cards: Flow<List<CardEntity>> = dao.observeCards()
    fun usageFor(date: String): Flow<List<UsageEntity>> = dao.observeUsage(date)
    fun history(cardId: Long): Flow<List<UsageEntity>> = dao.observeHistory(cardId)

    suspend fun exists(number: String): Boolean = dao.findByNumber(number) != null

    suspend fun addCard(number: String, detectedFormat: String?, imagePath: String, nickname: String?): AddResult =
        db.withTransaction {
            val existing = dao.findByNumber(number)
            if (existing != null) {
                AddResult.Duplicate(existing.nickname)
            } else {
                val card = CardEntity(
                    number = number,
                    nickname = nickname ?: "Card …${number.takeLast(4)}",
                    format = resolveFormat(number, detectedFormat),
                    imagePath = imagePath,
                    sortOrder = dao.maxSortOrder() + 1,
                    addedDate = LocalDate.now().toString(),
                )
                val id = dao.insertCard(card)
                if (id == -1L) AddResult.Duplicate(number) else AddResult.Added(card.copy(id = id))
            }
        }

    /** Returns the usage row id, or null if the card was already used on [date]. */
    suspend fun markScanned(cardId: Long, date: LocalDate): Long? = db.withTransaction {
        val id = dao.insertUsage(UsageEntity(cardId = cardId, date = date.toString(), timestamp = System.currentTimeMillis()))
        if (id == -1L) null else { dao.recomputeStats(); id }
    }

    suspend fun undo(usageId: Long) = db.withTransaction {
        dao.deleteUsage(usageId)
        dao.recomputeStats()
    }

    suspend fun resetDay(date: LocalDate) = db.withTransaction {
        dao.deleteUsageForDate(date.toString())
        dao.recomputeStats()
    }

    suspend fun rename(id: Long, name: String) = dao.renameCard(id, name)

    /** Returns an error message, or null on success. */
    suspend fun updateNumber(card: CardEntity, input: String): String? = db.withTransaction {
        val number = input.filter { it.isDigit() }
        if (number.isEmpty()) return@withTransaction "Enter digits only"
        val other = dao.findByNumber(number)
        if (other != null && other.id != card.id) return@withTransaction "Already used by “${other.nickname}”"
        dao.updateNumber(card.id, number, resolveFormat(number, card.format))
        null
    }

    suspend fun move(id: Long, delta: Int) = db.withTransaction {
        val list = dao.getAllCards().toMutableList()
        val from = list.indexOfFirst { it.id == id }
        val to = from + delta
        if (from >= 0 && to in list.indices) {
            list.add(to, list.removeAt(from))
            list.forEachIndexed { index, c -> dao.setSortOrder(c.id, index) }
        }
    }

    suspend fun delete(card: CardEntity) {
        dao.deleteCard(card.id) // usage rows cascade
        withContext(Dispatchers.IO) { File(card.imagePath).delete() }
    }
}
