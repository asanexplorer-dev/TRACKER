package com.example.cardrotator.ui

import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.ceil

@Composable
fun RotationScreen(vm: CardViewModel, onOpenManage: () -> Unit, onOpenToday: () -> Unit) {
    val ui by vm.rotation.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val undo by vm.undoInfo.collectAsStateWithLifecycle()
    val current = ui.current
    val currentItem = ui.items.firstOrNull { it.status == Status.Next }
    val addCards = rememberImportPicker(vm)

    // The auto-advance timer only runs while the app is in the foreground.
    var resumed by remember { mutableStateOf(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumed = true }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { resumed = false }

    var secondsLeft by remember { mutableIntStateOf(0) }
    LaunchedEffect(current?.id, settings.autoAdvance, settings.autoAdvanceSeconds, resumed) {
        if (current == null || !settings.autoAdvance || !resumed) return@LaunchedEffect
        secondsLeft = settings.autoAdvanceSeconds
        while (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
        vm.markScanned(current)
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        // Top bar: current card name (with NEW tag) and quick actions
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    current?.nickname ?: "Card Rotator",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (currentItem?.isNew == true) {
                    Spacer(Modifier.width(8.dp))
                    Pill("NEW", MaterialTheme.colorScheme.secondary)
                }
            }
            OutlinedButton(onClick = addCards) { Text("＋ Add", fontSize = 16.sp) }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = onOpenManage) { Text("Cards", fontSize = 16.sp) }
        }

        // Today at a glance; tap for the full checklist
        if (ui.loaded && ui.total > 0) {
            Column(Modifier.fillMaxWidth().clickable(onClick = onOpenToday).padding(vertical = 8.dp)) {
                val counts = buildString {
                    append("${ui.scanned} scanned · ${ui.left} left")
                    if (ui.newLeft > 0) append(" · ${ui.newLeft} new")
                }
                Text(counts, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                LinearProgressIndicator(
                    progress = { ui.scanned.toFloat() / ui.total },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(8.dp),
                    color = ScannedGreen,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Text("Tap for today's list", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Spacer(Modifier.height(4.dp))

        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                !ui.loaded -> CircularProgressIndicator()
                ui.total == 0 -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Import your card screenshots to get started.", fontSize = 22.sp, textAlign = TextAlign.Center)
                    BigButton("Add cards", onClick = addCards)
                }
                current == null -> AllUsed(ui.today, onAdd = addCards)
                else -> Column(Modifier.verticalScroll(rememberScrollState())) {
                    CardFace(current, settings.regenerate, Modifier.fillMaxWidth())
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        if (current != null && settings.autoAdvance) {
            Text(
                "Auto-advance in ${secondsLeft}s",
                Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        undo?.let { info ->
            UndoBar(info) { vm.undoLast() }
            Spacer(Modifier.height(8.dp))
        }
        if (current != null) BigButton("Mark as scanned") { vm.markScanned(current) }
    }
}

@Composable
private fun AllUsed(today: LocalDate, onAdd: () -> Unit) {
    val reset = today.plusDays(1).atStartOfDay(ZoneId.systemDefault())
    val text = DateTimeFormatter.ofPattern("EEEE d MMM, HH:mm").format(reset)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("No cards left today", fontSize = 34.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text("Next reset: $text", fontSize = 22.sp, textAlign = TextAlign.Center)
        Button(onClick = onAdd, modifier = Modifier.height(64.dp)) { Text("＋ Add new cards", fontSize = 20.sp) }
    }
}

@Composable
private fun UndoBar(info: UndoInfo, onUndo: () -> Unit) {
    val left by produceState(10, info) {
        while (true) {
            value = ceil((info.deadline - SystemClock.elapsedRealtime()) / 1000.0).toInt().coerceAtLeast(0)
            delay(250)
        }
    }
    OutlinedButton(onClick = onUndo, modifier = Modifier.fillMaxWidth().height(56.dp)) {
        Text("Undo last scan: ${info.nickname} (${left}s)", fontSize = 18.sp)
    }
}
