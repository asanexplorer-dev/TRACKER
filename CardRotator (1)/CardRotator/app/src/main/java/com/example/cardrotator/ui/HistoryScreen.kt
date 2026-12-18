package com.example.cardrotator.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun HistoryScreen(vm: CardViewModel, cardId: Long, onBack: () -> Unit) {
    val cards by vm.cards.collectAsStateWithLifecycle()
    val card = cards.firstOrNull { it.id == cardId }
    val flow = remember(cardId) { vm.history(cardId) }
    val rows by flow.collectAsStateWithLifecycle(initialValue = emptyList())
    val fmt = remember { DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Back", fontSize = 20.sp) }
                Column(Modifier.padding(start = 4.dp)) {
                    Text(card?.nickname ?: "History", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("${card?.number ?: ""} · ${rows.size} use(s)", fontSize = 16.sp, color = MaterialTheme.colorScheme.outline)
                }
            }
        }
        if (rows.isEmpty()) item { Text("Never used.", fontSize = 18.sp) }
        items(rows, key = { it.id }) { u ->
            Text(fmt.format(Instant.ofEpochMilli(u.timestamp).atZone(ZoneId.systemDefault())), fontSize = 20.sp)
        }
    }
}
