package com.augi.kyutreminder.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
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
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

// How far the calendar can page, in months each way.
private const val MONTH_RANGE = 12L

// Calendar screen. This is for seeing when things fall.
// No checkboxes here, checking tasks is done in the Tasks screen.
// Chevron buttons and swipe move between months, tapping a
// day lists that day below. Coming next always shows the
// upcoming reminders, whatever month is on screen.
@Composable
fun CalendarScreen(reminders: List<Reminder>, onProfileClick: () -> Unit) {
    val today = remember { LocalDate.now() }
    val currentMonth = remember { YearMonth.from(today) }
    var displayedMonth by remember { mutableStateOf(currentMonth) }
    var selectedDate by remember { mutableStateOf(today) }
    val upcoming = reminders.filter { !it.done }

    // Move to another month, kept within one year each way.
    // Selected day follows: today if back on this month,
    // otherwise the first day of the shown month.
    fun goToMonth(month: YearMonth) {
        val clamped = when {
            month.isBefore(currentMonth.minusMonths(MONTH_RANGE)) ->
                currentMonth.minusMonths(MONTH_RANGE)
            month.isAfter(currentMonth.plusMonths(MONTH_RANGE)) ->
                currentMonth.plusMonths(MONTH_RANGE)
            else -> month
        }
        displayedMonth = clamped
        selectedDate = if (clamped == currentMonth) today else clamped.atDay(1)
    }

    fun localDateOf(reminder: Reminder): LocalDate {
        return Instant.ofEpochMilli(reminder.dueAtMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
    }

    // Day of month to dot color, for the displayed month.
    val dots = remember(reminders, displayedMonth) {
        val map = mutableMapOf<Int, Color>()
        upcoming.forEach { reminder ->
            val due = localDateOf(reminder)
            if (YearMonth.from(due) == displayedMonth) {
                map[due.dayOfMonth] = categoryColor(reminder.category)
            }
        }
        map
    }
    val monthCount = upcoming.count { YearMonth.from(localDateOf(it)) == displayedMonth }
    val selectedDayReminders = upcoming.filter { localDateOf(it) == selectedDate }

    // Header title follows the displayed month.
    val headerCalendar = remember(displayedMonth) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, displayedMonth.year)
            set(Calendar.MONTH, displayedMonth.monthValue - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(ReminderFormat.monthTitle(headerCalendar), "Calendar", onProfileClick = onProfileClick)
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            item {
                Column(
                    Modifier
                        .padding(horizontal = 22.dp)
                        .fillMaxWidth()
                        .glassCard(30.dp)
                        // Swipe left or right to change month.
                        // Buttons below do the same job.
                        .pointerInput(displayedMonth) {
                            var dragTotal = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { dragTotal = 0f },
                                onHorizontalDrag = { _, dragAmount ->
                                    dragTotal += dragAmount
                                },
                                onDragEnd = {
                                    if (dragTotal < -80f) {
                                        goToMonth(displayedMonth.plusMonths(1))
                                    } else if (dragTotal > 80f) {
                                        goToMonth(displayedMonth.minusMonths(1))
                                    }
                                }
                            )
                        }
                        .padding(horizontal = 18.dp, vertical = 22.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MonthChevron(
                            icon = Icons.Filled.ChevronLeft,
                            label = "Previous month",
                            enabled = displayedMonth.isAfter(currentMonth.minusMonths(MONTH_RANGE))
                        ) { goToMonth(displayedMonth.minusMonths(1)) }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                ReminderFormat.monthName(headerCalendar),
                                color = Ink,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                monthCount.toString() + " reminders",
                                color = FaintInk,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        MonthChevron(
                            icon = Icons.Filled.ChevronRight,
                            label = "Next month",
                            enabled = displayedMonth.isBefore(currentMonth.plusMonths(MONTH_RANGE))
                        ) { goToMonth(displayedMonth.plusMonths(1)) }
                    }
                    if (displayedMonth != currentMonth) {
                        Spacer(Modifier.height(12.dp))
                        // Jump back to this month in one tap.
                        Box(
                            Modifier
                                .align(Alignment.CenterHorizontally)
                                .clip(RoundedCornerShape(50))
                                .background(CoralPink.copy(alpha = 0.14f))
                                .clickable { goToMonth(currentMonth) }
                                .padding(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Text(
                                "Today",
                                color = CoralPink,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(Modifier.fillMaxWidth()) {
                        listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT").forEach {
                            Text(it, color = FaintInk, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    MonthGrid(
                        month = displayedMonth,
                        today = today,
                        selectedDate = selectedDate,
                        dots = dots,
                        onDayClick = { day -> selectedDate = displayedMonth.atDay(day) }
                    )
                }
                SectionTitle(
                    selectedDate.format(
                        DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())
                    )
                )
            }
            if (selectedDayReminders.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 22.dp)
                            .fillMaxWidth()
                            .glassCard(26.dp)
                            .padding(18.dp)
                    ) {
                        Text("Nothing on this day, sir.", color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        MutedText("Tap another day, or page to another month.")
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
            items(selectedDayReminders, key = { "day-" + it.id }) { reminder ->
                CalendarRow(reminder)
                Spacer(Modifier.height(14.dp))
            }
            item { SectionTitle("Coming next") }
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

// Round chevron button for paging months. Faded at the
// ends of the one year range.
@Composable
private fun MonthChevron(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(46.dp)
            .alpha(if (enabled) 1f else 0.3f)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.7f))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = CoralPink, modifier = Modifier.size(26.dp))
    }
}

// Month grid for the displayed month. Selected day is the
// dark square, today gets a coral ring, colored dots mark
// days that have reminders.
@Composable
private fun MonthGrid(
    month: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate,
    dots: Map<Int, Color>,
    onDayClick: (Int) -> Unit
) {
    // Sunday first. DayOfWeek value is Mon 1 to Sun 7,
    // so Sunday becomes 0 blanks, Monday 1, and so on.
    val leadingBlanks = month.atDay(1).dayOfWeek.value % 7
    val daysInMonth = month.lengthOfMonth()
    val cells: List<Int?> = List(leadingBlanks) { null } + (1..daysInMonth).toList()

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
                            val date = month.atDay(day)
                            val selected = date == selectedDate
                            val isToday = date == today
                            val dot = dots[day]
                            // Number and dot live in one column inside the
                            // selected background, so the dot is never
                            // half outside the dark square.
                            Column(
                                modifier = Modifier
                                    .size(width = 40.dp, height = 46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) Ink else Color.Transparent)
                                    .then(
                                        if (isToday && !selected) {
                                            Modifier.border(1.5.dp, CoralPink, RoundedCornerShape(14.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { onDayClick(day) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    day.toString(),
                                    color = when {
                                        selected -> Color.White
                                        isToday -> CoralPink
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
            val snoozedUntil = reminder.snoozedUntilMillis
            val snoozeNote = if (!reminder.done && snoozedUntil != null &&
                snoozedUntil > System.currentTimeMillis()
            ) {
                " " + ReminderFormat.snoozedLabel(snoozedUntil) + "."
            } else {
                ""
            }
            MutedText(
                ReminderFormat.timeLabel(reminder.dueAtMillis) + ". " +
                    reminder.detail + snoozeNote
            )
        }
        ArmedStatus("Ready")
    }
}
