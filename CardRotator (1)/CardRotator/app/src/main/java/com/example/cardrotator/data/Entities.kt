package com.example.cardrotator.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** The card number is the unique identity; usage is tracked against it. */
@Entity(tableName = "cards", indices = [Index(value = ["number"], unique = true)])
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val number: String,
    val nickname: String,
    /** ZXing-style name, e.g. EAN_13, CODE_128, or UNKNOWN. */
    val format: String,
    /** Absolute path of the private copy of the screenshot. */
    val imagePath: String,
    val sortOrder: Int,
    /** ISO date (yyyy-MM-dd) or null. Derived from the usage table. */
    val lastUsedDate: String? = null,
    val usageCount: Int = 0,
    /** ISO date the card was imported; empty for cards created before v1.1. */
    val addedDate: String = "",
)

/**
 * One row per card per calendar day. The unique (cardId, date) index means the
 * database itself refuses a second use of a card on the same day.
 */
@Entity(
    tableName = "usage",
    foreignKeys = [ForeignKey(
        entity = CardEntity::class,
        parentColumns = ["id"],
        childColumns = ["cardId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index(value = ["cardId", "date"], unique = true)],
)
data class UsageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cardId: Long,
    val date: String,
    val timestamp: Long,
)

fun isValidEan13(s: String): Boolean {
    if (s.length != 13 || !s.all { it.isDigit() }) return false
    val sum = (0 until 12).sumOf { i -> (s[i] - '0') * if (i % 2 == 0) 1 else 3 }
    return (10 - sum % 10) % 10 == s[12] - '0'
}

/** Decides which format string to store for a number, given what the scanner detected (if anything). */
fun resolveFormat(number: String, detected: String?): String {
    val d = detected?.takeIf { it != "UNKNOWN" }
    return when {
        d == "EAN_13" -> if (isValidEan13(number)) "EAN_13" else "UNKNOWN"
        d != null -> d
        isValidEan13(number) -> "EAN_13"
        else -> "UNKNOWN"
    }
}
