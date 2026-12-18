package com.example.cardrotator.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cardrotator.data.CardEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private sealed interface Dlg {
    data class Preview(val card: CardEntity) : Dlg
    data class Rename(val card: CardEntity) : Dlg
    data class EditNumber(val card: CardEntity) : Dlg
    data class Delete(val card: CardEntity) : Dlg
    data object ResetToday : Dlg
}

private enum class Filter(val label: String) {
    All("All"), Left("Left"), New("New"), Scanned("Scanned");

    fun matches(item: TodayItem) = when (this) {
        All -> true
        Left -> item.status != Status.Scanned
        New -> item.isNew
        Scanned -> item.status == Status.Scanned
    }
}

private fun addedLabel(added: String, today: LocalDate): String? = when {
    added.isEmpty() -> null
    added == today.toString() -> "added today"
    else -> runCatching { "added " + DateTimeFormatter.ofPattern("d MMM").format(LocalDate.parse(added)) }.getOrNull()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManageScreen(vm: CardViewModel, onBack: () -> Unit, onHistory: (Long) -> Unit) {
    val cards by vm.cards.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val ui by vm.rotation.collectAsStateWithLifecycle()
    val addCards = rememberImportPicker(vm)

    var dialog by remember { mutableStateOf<Dlg?>(null) }
    var numberError by remember { mutableStateOf<String?>(null) }
    var expandedId by remember { mutableStateOf<Long?>(null) }
    var filter by remember { mutableStateOf(Filter.All) }

    val statusById = ui.items.associateBy { it.card.id }
    val visible = cards.filter { c -> statusById[c.id]?.let(filter::matches) ?: true }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Back", fontSize = 20.sp) }
                Text("Cards", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
        }
        item { BigButton("＋ Add cards from gallery", onClick = addCards) }
        item {
            Text(
                "${ui.total} cards · ${ui.scanned} scanned · ${ui.left} left · ${ui.newLeft} new",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Filter.entries.forEach { f ->
                    val n = ui.items.count { f.matches(it) }
                    FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text("${f.label} $n", fontSize = 16.sp) })
                }
            }
        }

        items(visible, key = { it.id }) { card ->
            val item = statusById[card.id]
            val index = cards.indexOf(card)
            val expanded = expandedId == card.id
            Column(
                Modifier.fillMaxWidth()
                    .alpha(if (item?.status == Status.Scanned) 0.6f else 1f)
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                    .clickable { expandedId = if (expanded) null else card.id }
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(card.nickname, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (item != null) CardBadges(item)
                }
                Text(card.number, fontSize = 18.sp)
                val fmt = if (card.format == "EAN_13") "EAN-13 ✓" else card.format
                val details = listOfNotNull(
                    fmt,
                    "used ${card.usageCount}×",
                    "last: ${card.lastUsedDate ?: "never"}",
                    addedLabel(card.addedDate, ui.today),
                ).joinToString(" · ")
                Text(details, fontSize = 14.sp, color = MaterialTheme.colorScheme.outline)
                if (expanded) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = { dialog = Dlg.Preview(card) }) { Text("Preview") }
                        OutlinedButton(onClick = { dialog = Dlg.Rename(card) }) { Text("Rename") }
                        OutlinedButton(onClick = { numberError = null; dialog = Dlg.EditNumber(card) }) { Text("Edit number") }
                        OutlinedButton(onClick = { onHistory(card.id) }) { Text("History") }
                        if (filter == Filter.All) {
                            OutlinedButton(onClick = { vm.move(card, -1) }, enabled = index > 0) { Text("Move up") }
                            OutlinedButton(onClick = { vm.move(card, 1) }, enabled = index < cards.lastIndex) { Text("Move down") }
                        }
                        OutlinedButton(
                            onClick = { dialog = Dlg.Delete(card) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) { Text("Delete") }
                    }
                }
            }
        }

        item {
            Column(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                SettingSwitch(
                    "New cards first",
                    "Cards never scanned before jump to the front of today's queue.",
                    settings.newFirst,
                ) { vm.setNewFirst(it) }
                SettingSwitch(
                    "Regenerated barcode",
                    "Draw a clean barcode from the number instead of showing your screenshot.",
                    settings.regenerate,
                ) { vm.setRegenerate(it) }
                SettingSwitch(
                    "Auto-advance timer",
                    "Marks the card as scanned after a delay. Off by default; the app cannot hear a scanner beep.",
                    settings.autoAdvance,
                ) { vm.setAutoAdvance(it) }
                if (settings.autoAdvance) {
                    var seconds by remember(settings.autoAdvanceSeconds) { mutableFloatStateOf(settings.autoAdvanceSeconds.toFloat()) }
                    Text("Advance after ${seconds.roundToInt()} seconds", fontSize = 18.sp)
                    Slider(
                        value = seconds,
                        onValueChange = { seconds = it },
                        onValueChangeFinished = { vm.setAutoAdvanceSeconds(seconds.roundToInt()) },
                        valueRange = 5f..120f,
                    )
                }
            }
        }
        item {
            OutlinedButton(
                onClick = { dialog = Dlg.ResetToday },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Reset today's usage", fontSize = 18.sp) }
        }
    }

    when (val d = dialog) {
        null -> Unit
        is Dlg.Preview -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(d.card.nickname) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { CardFace(d.card, settings.regenerate) } },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Close") } },
        )
        is Dlg.Rename -> TextInputDialog(
            title = "Rename card",
            initial = d.card.nickname,
            label = "Nickname",
            onConfirm = { vm.rename(d.card, it); dialog = null },
            onDismiss = { dialog = null },
        )
        is Dlg.EditNumber -> TextInputDialog(
            title = "Edit card number",
            initial = d.card.number,
            label = "Card number",
            digitsOnly = true,
            error = numberError,
            onConfirm = { text -> vm.editNumber(d.card, text) { err -> if (err == null) dialog = null else numberError = err } },
            onDismiss = { dialog = null },
        )
        is Dlg.Delete -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Delete card?") },
            text = { Text("“${d.card.nickname}” and its usage history will be removed.") },
            confirmButton = { TextButton(onClick = { vm.delete(d.card); dialog = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
        Dlg.ResetToday -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Reset today's usage?") },
            text = {
                Text(
                    "Every card will become available again for ${LocalDate.now()}. " +
                        "Only use this if you really need to; history for other days is kept."
                )
            },
            confirmButton = { TextButton(onClick = { vm.resetToday(); dialog = null }) { Text("Reset", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, fontSize = 14.sp, color = MaterialTheme.colorScheme.outline)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
