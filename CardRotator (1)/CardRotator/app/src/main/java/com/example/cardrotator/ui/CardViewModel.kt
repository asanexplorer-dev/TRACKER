package com.example.cardrotator.ui

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cardrotator.data.AddResult
import com.example.cardrotator.data.AppDatabase
import com.example.cardrotator.data.CardEntity
import com.example.cardrotator.data.CardRepository
import com.example.cardrotator.data.Settings
import com.example.cardrotator.data.SettingsStore
import com.example.cardrotator.data.UsageEntity
import com.example.cardrotator.scan.CardImporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

enum class Status { Scanned, Next, Waiting }

data class TodayItem(val card: CardEntity, val status: Status, val scannedAt: Long? = null) {
    /** A card that has never been scanned (and isn't scanned right now). */
    val isNew: Boolean get() = status != Status.Scanned && card.usageCount == 0
}

/** Everything the screens need to know about today. Items are in queue order: next, waiting…, then scanned. */
data class RotationUi(
    val loaded: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val items: List<TodayItem> = emptyList(),
) {
    val current: CardEntity? get() = items.firstOrNull { it.status == Status.Next }?.card
    val total: Int get() = items.size
    val scanned: Int get() = items.count { it.status == Status.Scanned }
    val left: Int get() = total - scanned
    val newLeft: Int get() = items.count { it.isNew }
}

data class UndoInfo(val usageId: Long, val nickname: String, val deadline: Long)

data class ReviewItem(
    val imagePath: String,
    val barcode: String?,
    val ocr: String?,
    val format: String?,
)

data class ImportUi(
    val busy: Boolean = false,
    val progress: String = "",
    val review: List<ReviewItem> = emptyList(),
    val notice: String? = null,
    /** Cards added during the current import (auto-saved or confirmed). */
    val added: List<String> = emptyList(),
)

private const val UNDO_WINDOW_MS = 10_000L

private fun addedText(added: List<String>) =
    "Added ${added.size} new card(s):\n" + added.joinToString("\n") { "• $it" }

private fun finishText(added: List<String>) =
    if (added.isEmpty()) "Finished. No new cards added." else "Finished. " + addedText(added)

class CardViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = CardRepository(AppDatabase.get(app))
    private val settingsStore = SettingsStore(app)
    private val importer = CardImporter(app)

    private val _today = MutableStateFlow(LocalDate.now())

    val settings: StateFlow<Settings> =
        settingsStore.flow.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    val cards: StateFlow<List<CardEntity>> =
        repo.cards.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Date and usage rows travel together so a date change never pairs with stale rows. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val usageToday: Flow<Pair<LocalDate, List<UsageEntity>>> =
        _today.flatMapLatest { d -> repo.usageFor(d.toString()).map { d to it } }

    val rotation: StateFlow<RotationUi> = combine(repo.cards, usageToday, settings) { cards, (today, usages), s ->
        val byCard = usages.associateBy { it.cardId }
        // sortedBy is stable: manual order is kept inside each group.
        val ordered = if (s.newFirst) cards.sortedBy { it.usageCount > 0 } else cards
        val unused = ordered.filter { it.id !in byCard }
        val scanned = ordered.filter { it.id in byCard }.sortedByDescending { byCard.getValue(it.id).timestamp }
        val items = unused.mapIndexed { i, c -> TodayItem(c, if (i == 0) Status.Next else Status.Waiting) } +
            scanned.map { TodayItem(it, Status.Scanned, byCard.getValue(it.id).timestamp) }
        RotationUi(true, today, items)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, RotationUi())

    /** Called on every resume and at local midnight; "today" is never cached across days. */
    fun refreshToday() {
        val now = LocalDate.now()
        if (now != _today.value) _today.value = now
    }

    // ---------- scanning ----------
    private val _undo = MutableStateFlow<UndoInfo?>(null)
    val undoInfo: StateFlow<UndoInfo?> = _undo.asStateFlow()
    private var undoJob: Job? = null

    fun markScanned(card: CardEntity) {
        viewModelScope.launch {
            val date = LocalDate.now()
            _today.value = date
            val usageId = repo.markScanned(card.id, date) ?: return@launch
            val info = UndoInfo(usageId, card.nickname, SystemClock.elapsedRealtime() + UNDO_WINDOW_MS)
            _undo.value = info
            undoJob?.cancel()
            undoJob = launch {
                delay(UNDO_WINDOW_MS)
                _undo.update { if (it == info) null else it }
            }
        }
    }

    fun undoLast() {
        val info = _undo.value ?: return
        _undo.value = null
        undoJob?.cancel()
        viewModelScope.launch { repo.undo(info.usageId) }
    }

    fun resetToday() {
        viewModelScope.launch {
            _undo.value = null
            repo.resetDay(LocalDate.now())
        }
    }

    // ---------- settings ----------
    fun setRegenerate(v: Boolean) { viewModelScope.launch { settingsStore.setRegenerate(v) } }
    fun setAutoAdvance(v: Boolean) { viewModelScope.launch { settingsStore.setAutoAdvance(v) } }
    fun setAutoAdvanceSeconds(v: Int) { viewModelScope.launch { settingsStore.setAutoAdvanceSeconds(v) } }
    fun setNewFirst(v: Boolean) { viewModelScope.launch { settingsStore.setNewFirst(v) } }

    // ---------- card management ----------
    fun rename(card: CardEntity, name: String) {
        if (name.isNotBlank()) viewModelScope.launch { repo.rename(card.id, name.trim()) }
    }

    fun editNumber(card: CardEntity, text: String, onResult: (String?) -> Unit) {
        viewModelScope.launch { onResult(repo.updateNumber(card, text)) }
    }

    fun move(card: CardEntity, delta: Int) { viewModelScope.launch { repo.move(card.id, delta) } }
    fun delete(card: CardEntity) { viewModelScope.launch { repo.delete(card) } }
    fun history(cardId: Long): Flow<List<UsageEntity>> = repo.history(cardId)

    // ---------- import ----------
    private val _import = MutableStateFlow(ImportUi())
    val importUi: StateFlow<ImportUi> = _import.asStateFlow()

    fun importImages(uris: List<Uri>) {
        viewModelScope.launch {
            _import.value = ImportUi(busy = true)
            val added = mutableListOf<String>()
            var failed = 0
            val duplicates = mutableListOf<String>()
            val review = mutableListOf<ReviewItem>()

            uris.forEachIndexed { i, uri ->
                _import.update { it.copy(progress = "Reading image ${i + 1} of ${uris.size}…") }
                var file: File? = null
                try {
                    file = importer.copyToPrivateStorage(uri)
                    val a = importer.analyze(file)
                    // A card already in the app is thrown away immediately: no question asked, copy deleted.
                    val knownNumber = when {
                        a.barcodeDigits != null -> a.barcodeDigits.takeIf { repo.exists(it) }
                        a.ocrDigits != null -> a.ocrDigits.takeIf { repo.exists(it) }
                        else -> null
                    }
                    if (knownNumber != null) {
                        duplicates += knownNumber
                        file.delete()
                    } else if (a.barcodeDigits != null && a.barcodeDigits == a.ocrDigits) {
                        when (val r = repo.addCard(a.barcodeDigits, a.barcodeFormat, file.path, null)) {
                            is AddResult.Added -> added += "${r.card.nickname} · ${r.card.number}"
                            is AddResult.Duplicate -> { duplicates += a.barcodeDigits; file.delete() }
                        }
                    } else {
                        // Mismatch or only one method worked: ask the user.
                        review += ReviewItem(file.path, a.barcodeDigits, a.ocrDigits, a.barcodeFormat)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed++
                    file?.delete()
                }
            }

            val lines = buildList {
                add(if (added.isEmpty()) "No cards added automatically." else addedText(added))
                if (duplicates.isNotEmpty()) add("Duplicates deleted (${duplicates.size}): ${duplicates.joinToString()}")
                if (failed > 0) add("Could not read $failed image(s).")
                if (review.isNotEmpty()) add("${review.size} image(s) need your confirmation next.")
            }
            _import.value = ImportUi(review = review, notice = lines.joinToString("\n\n"), added = added)
        }
    }

    fun confirmReview(input: String) {
        val item = _import.value.review.firstOrNull() ?: return
        val number = input.filter { it.isDigit() }
        if (number.isEmpty()) return
        viewModelScope.launch {
            val result = repo.addCard(number, item.format, item.imagePath, null)
            _import.update { s ->
                val rest = s.review.drop(1)
                val added = if (result is AddResult.Added) s.added + "${result.card.nickname} · ${result.card.number}" else s.added
                val notice = when {
                    result is AddResult.Duplicate ->
                        "Duplicate deleted: $number is already saved as “${result.existingNickname}”." +
                            if (rest.isEmpty()) "\n\n" + finishText(added) else ""
                    rest.isEmpty() -> finishText(added)
                    else -> null
                }
                s.copy(review = rest, added = added, notice = notice)
            }
            if (result is AddResult.Duplicate) File(item.imagePath).delete()
        }
    }

    fun skipReview() {
        val item = _import.value.review.firstOrNull() ?: return
        File(item.imagePath).delete()
        _import.update { s ->
            val rest = s.review.drop(1)
            s.copy(review = rest, notice = if (rest.isEmpty()) finishText(s.added) else null)
        }
    }

    fun dismissNotice() { _import.update { it.copy(notice = null) } }
}
