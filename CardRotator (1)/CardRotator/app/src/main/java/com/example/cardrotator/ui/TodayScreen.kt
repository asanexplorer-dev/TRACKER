package com.example.cardrotator.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.format.DateTimeFormatter

/** Read-only checklist: what is left, what is new, what is already scanned today. */
@Composable
fun TodayScreen(vm: CardViewModel, onBack: () -> Unit) {
    val ui by vm.rotation.collectAsStateWithLifecycle()
    val left = ui.items.filter { it.status != Status.Scanned }
    val done = ui.items.filter { it.status == Status.Scanned }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Back", fontSize = 20.sp) }
                Column {
                    Text("Today", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text(DateTimeFormatter.ofPattern("EEEE d MMMM").format(ui.today), fontSize = 16.sp, color = MaterialTheme.colorScheme.outline)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Stat("Scanned", ui.scanned, ScannedGreen, Modifier.weight(1f))
                Stat("Left", ui.left, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                Stat("New", ui.newLeft, MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
            }
        }
        if (ui.total > 0) item {
            LinearProgressIndicator(
                progress = { ui.scanned.toFloat() / ui.total },
                modifier = Modifier.fillMaxWidth().height(10.dp),
                color = ScannedGreen,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
        }

        item { Section("Left to scan (${left.size})") }
        if (left.isEmpty()) item { Text(if (ui.total == 0) "No cards yet." else "All done for today ✓", fontSize = 20.sp, color = ScannedGreen) }
        items(left, key = { it.card.id }) { TodayRow(it) }

        item { Section("Scanned today (${done.size})") }
        if (done.isEmpty()) item { Text("Nothing scanned yet.", fontSize = 18.sp, color = MaterialTheme.colorScheme.outline) }
        items(done, key = { it.card.id }) { TodayRow(it) }
    }
}

@Composable
private fun Section(text: String) {
    Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun Stat(label: String, value: Int, color: Color, modifier: Modifier) {
    Column(
        modifier.background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp)).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$value", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = color, textAlign = TextAlign.Center)
        Text(label, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TodayRow(item: TodayItem) {
    val scanned = item.status == Status.Scanned
    Row(
        Modifier.fillMaxWidth()
            .alpha(if (scanned) 0.6f else 1f)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(item.card.nickname, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(item.card.number, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        CardBadges(item)
    }
}
