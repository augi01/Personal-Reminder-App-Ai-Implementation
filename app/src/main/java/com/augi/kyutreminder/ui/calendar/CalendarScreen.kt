package com.augi.kyutreminder.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.augi.kyutreminder.data.ReminderItem
import com.augi.kyutreminder.data.SampleData
import com.augi.kyutreminder.ui.components.ArmedStatus
import com.augi.kyutreminder.ui.components.BottomSpacer
import com.augi.kyutreminder.ui.components.MutedText
import com.augi.kyutreminder.ui.components.ScreenHeader
import com.augi.kyutreminder.ui.components.SectionTitle
import com.augi.kyutreminder.ui.components.glassCard
import com.augi.kyutreminder.ui.theme.CoralPink
import com.augi.kyutreminder.ui.theme.FaintInk
import com.augi.kyutreminder.ui.theme.Ink
import com.augi.kyutreminder.ui.theme.Lavender
import com.augi.kyutreminder.ui.theme.Peach

// Calendar screen. This is for seeing when things fall.
// No checkboxes here, checking tasks is done in the Tasks screen.
@Composable
fun CalendarScreen(onSyncClick: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("January 2027", "Calendar", onBellClick = onSyncClick)
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            item {
                Column(
                    Modifier
                        .padding(horizontal = 22.dp)
                        .fillMaxWidth()
                        .glassCard(30.dp)
                        .padding(horizontal = 18.dp, vertical = 22.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("January", color = Ink, style = MaterialTheme.typography.titleMedium)
                        Text("12 reminders", color = FaintInk, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(Modifier.fillMaxWidth()) {
                        listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT").forEach {
                            Text(it, color = FaintInk, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    MonthGrid()
                }
                SectionTitle("Friday, Jan 1")
            }
            item {
                CalendarRow(SampleData.calendarItems[0], showArmed = true)
                SectionTitle("Coming next")
            }
            items(SampleData.calendarItems.drop(1)) { item ->
                CalendarRow(item, showArmed = false)
                Spacer(Modifier.height(14.dp))
            }
            item { BottomSpacer() }
        }
    }
}

// Month grid for January 2027. Hardcoded for now, real dates
// will come when calendar sync is wired.
@Composable
private fun MonthGrid() {
    val leading = listOf(27, 28, 29, 30, 31)
    val days = leading.map { it to true } + (1..31).map { it to false } + (1..6).map { it to true }
    // Colored dots under days that have reminders.
    val dots = mapOf(1 to CoralPink, 8 to Lavender, 14 to Peach, 22 to Color(0xFF12B76A))
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        days.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { (day, muted) ->
                    val selected = !muted && day == 1
                    val dot = if (muted) null else dots[day]
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(0.92f),
                        contentAlignment = Alignment.Center
                    ) {
                        // Number and dot live in one column inside the
                        // selected background, so the dot is never
                        // half outside the dark square.
                        Column(
                            modifier = Modifier
                                .size(width = 40.dp, height = 46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) Ink else Color.Transparent),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                day.toString(),
                                color = when {
                                    selected -> Color.White
                                    muted -> Color(0xFFC4BFD9)
                                    else -> Ink
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(3.dp))
                            // Dot space is always there, even with no
                            // dot, so numbers stay aligned in the grid.
                            Box(
                                Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(dot ?: Color.Transparent)
                            )
                        }
                    }
                }
            }
        }
    }
}

// One calendar item. Date badge on the left, color bar for category.
@Composable
private fun CalendarRow(item: ReminderItem, showArmed: Boolean) {
    val parts = item.whenLabel.split(" ")
    Row(
        modifier = Modifier
            .padding(horizontal = 22.dp)
            .fillMaxWidth()
            .glassCard(26.dp)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(Color.White.copy(alpha = 0.75f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(parts.firstOrNull().orEmpty(), color = Ink, style = MaterialTheme.typography.titleMedium)
            Text(parts.getOrNull(1).orEmpty(), color = CoralPink, style = MaterialTheme.typography.labelSmall)
        }
        Box(
            Modifier
                .size(width = 5.dp, height = 52.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(item.color)
        )
        Column(Modifier.weight(1f)) {
            Text(item.title, color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            MutedText(item.detail)
        }
        if (showArmed) ArmedStatus(item.statusLabel)
    }
}
