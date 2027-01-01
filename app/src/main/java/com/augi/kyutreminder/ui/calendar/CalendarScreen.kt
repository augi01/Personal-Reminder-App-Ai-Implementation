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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.augi.kyutreminder.data.Reminder
import com.augi.kyutreminder.data.ReminderFormat
import com.augi.kyutreminder.ui.components.ArmedStatus
import com.augi.kyutreminder.ui.components.BottomSpacer
import com.augi.kyutreminder.ui.components.MutedText
import com.augi.kyutreminder.ui.components.ScreenHeader
import com.augi.kyutreminder.ui.components.SectionTitle
import com.augi.kyutreminder.ui.components.glassCard
import com.augi.kyutreminder.ui.home.categoryColor
import com.augi.kyutreminder.ui.theme.CoralPink
import com.augi.kyutreminder.ui.theme.FaintInk
import com.augi.kyutreminder.ui.theme.Ink
import java.util.Calendar

// Calendar screen. This is for seeing when things fall.
// No checkboxes here, checking tasks is done in the Tasks screen.
// Shows the current month, dots on days with reminders.
@Composable
fun CalendarScreen(reminders: List<Reminder>, onSyncClick: () -> Unit) {
    val today = remember { Calendar.getInstance() }
    val upcoming = reminders.filter { !it.done }

    // Day of month to dot color, for this month only.
    val dots = remember(reminders) {
        val map = mutableMapOf<Int, Color>()
        upcoming.forEach { reminder ->
            val due = Calendar.getInstance().apply { timeInMillis = reminder.dueAtMillis }
            if (due.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                due.get(Calendar.MONTH) == today.get(Calendar.MONTH)
            ) {
                map[due.get(Calendar.DAY_OF_MONTH)] = categoryColor(reminder.category)
            }
        }
        map
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(ReminderFormat.monthTitle(today), "Calendar", onBellClick = onSyncClick)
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
                        Text(ReminderFormat.monthName(today), color = Ink, style = MaterialTheme.typography.titleMedium)
                        Text(
                            upcoming.size.toString() + " reminders",
                            color = FaintInk,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(Modifier.fillMaxWidth()) {
                        listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT").forEach {
                            Text(it, color = FaintInk, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    MonthGrid(today = today, dots = dots)
                }
                SectionTitle("Coming next")
            }
            if (upcoming.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 22.dp)
                            .fillMaxWidth()
                            .glassCard(26.dp)
                            .padding(18.dp)
                    ) {
                        Text("Nothing scheduled, sir.", color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        MutedText("Reminders you add will show here by date.")
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
            items(upcoming, key = { it.id }) { reminder ->
                CalendarRow(reminder)
                Spacer(Modifier.height(14.dp))
            }
            item { BottomSpacer() }
        }
    }
}

// Month grid for the current month. Today is the dark square,
// colored dots mark days that have reminders.
@Composable
private fun MonthGrid(today: Calendar, dots: Map<Int, Color>) {
    val firstOfMonth = Calendar.getInstance().apply {
        set(Calendar.YEAR, today.get(Calendar.YEAR))
        set(Calendar.MONTH, today.get(Calendar.MONTH))
        set(Calendar.DAY_OF_MONTH, 1)
    }
    // Sunday is 1 in Calendar, so blanks before day 1:
    val leadingBlanks = firstOfMonth.get(Calendar.DAY_OF_WEEK) - 1
    val daysInMonth = firstOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
    val cells: List<Int?> = List(leadingBlanks) { null } + (1..daysInMonth).toList()
    val todayDay = today.get(Calendar.DAY_OF_MONTH)

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                // Pad the last week so columns stay aligned.
                val padded = week + List(7 - week.size) { null }
                padded.forEach { day ->
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(0.92f),
                        contentAlignment = Alignment.Center
                    ) {
                        if (day != null) {
                            val selected = day == todayDay
                            val dot = dots[day]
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
                                    color = if (selected) Color.White else Ink,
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
}

// One calendar item. Date badge on the left, color bar for category.
@Composable
private fun CalendarRow(reminder: Reminder) {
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
            Text(ReminderFormat.badgeDay(reminder.dueAtMillis), color = Ink, style = MaterialTheme.typography.titleMedium)
            Text(ReminderFormat.badgeMonth(reminder.dueAtMillis), color = CoralPink, style = MaterialTheme.typography.labelSmall)
        }
        Box(
            Modifier
                .size(width = 5.dp, height = 52.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(categoryColor(reminder.category))
        )
        Column(Modifier.weight(1f)) {
            Text(reminder.title, color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            MutedText(ReminderFormat.timeLabel(reminder.dueAtMillis) + ". " + reminder.detail)
        }
        ArmedStatus("Armed")
    }
}
