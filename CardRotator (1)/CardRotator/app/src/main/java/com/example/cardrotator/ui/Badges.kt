package com.example.cardrotator.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

val ScannedGreen = Color(0xFF7CE38B)
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun Pill(text: String, background: Color, textColor: Color = Color.Black) {
    Text(
        text,
        color = textColor,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.background(background, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** SCANNED ✓ time / NEXT / WAITING, plus NEW for cards that were never scanned. */
@Composable
fun CardBadges(item: TodayItem, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        when (item.status) {
            Status.Scanned -> {
                val time = item.scannedAt?.let { timeFmt.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())) } ?: ""
                Pill("✓ $time", ScannedGreen)
            }
            Status.Next -> Pill("NEXT", MaterialTheme.colorScheme.primary)
            Status.Waiting -> if (!item.isNew) Pill("WAITING", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (item.isNew) Pill("NEW", MaterialTheme.colorScheme.secondary)
    }
}
