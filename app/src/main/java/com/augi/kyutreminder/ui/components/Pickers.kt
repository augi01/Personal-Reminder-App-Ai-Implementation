package com.augi.kyutreminder.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.augi.kyutreminder.ui.theme.CoralPink
import com.augi.kyutreminder.ui.theme.FaintInk
import com.augi.kyutreminder.ui.theme.Ink
import com.augi.kyutreminder.ui.theme.Lavender
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// In-app glass date and time pickers. They replace the old
// system dialogs so picking a date feels like the rest of
// the app, same glass card, coral accent, roomy targets.

// Shared glass sheet shell for both pickers.
@Composable
private fun PickerSheet(
    title: String,
    preview: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .glassCard(28.dp)
                .padding(22.dp)
        ) {
            Text(
                title,
                color = FaintInk,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                preview,
                color = Ink,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(18.dp))
            content()
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Cancel stays quiet, confirm is the one coral action.
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White.copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(18.dp))
                        .clickable { onDismiss() }
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Cancel", color = Ink, fontWeight = FontWeight.Bold)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(CoralPink)
                        .clickable { onConfirm() }
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Use this", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// Month grid date picker. Chevrons move months, today gets
// a lavender ring, the picked day fills coral. Past days
// are dimmed and cannot be picked.
@Composable
fun KyutDatePicker(
    initial: Calendar,
    onDismiss: () -> Unit,
    onPick: (Calendar) -> Unit
) {
    var picked by remember {
        mutableStateOf((initial.clone() as Calendar).apply {
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        })
    }
    var shownYear by remember { mutableIntStateOf(initial.get(Calendar.YEAR)) }
    var shownMonth by remember { mutableIntStateOf(initial.get(Calendar.MONTH)) }

    val today = remember { Calendar.getInstance() }
    val monthLabel = remember(shownYear, shownMonth) {
        val cal = Calendar.getInstance()
        cal.set(shownYear, shownMonth, 1)
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }
    val preview = SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
        .format(picked.time)

    fun moveMonth(step: Int) {
        val cal = Calendar.getInstance()
        cal.set(shownYear, shownMonth, 1)
        cal.add(Calendar.MONTH, step)
        shownYear = cal.get(Calendar.YEAR)
        shownMonth = cal.get(Calendar.MONTH)
    }

    PickerSheet(
        title = "PICK A DATE",
        preview = preview,
        onDismiss = onDismiss,
        onConfirm = { onPick(picked) }
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                monthLabel,
                color = Ink,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            MonthChevron(left = true) { moveMonth(-1) }
            Spacer(Modifier.size(8.dp))
            MonthChevron(left = false) { moveMonth(1) }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach { day ->
                Text(
                    day,
                    color = FaintInk,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        // Build the grid cells: blanks before the 1st, then days.
        val first = Calendar.getInstance()
        first.set(shownYear, shownMonth, 1)
        val blanks = first.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = List(blanks) { 0 } + (1..daysInMonth).toList()
        cells.chunked(7).forEach { week ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                week.forEach { day ->
                    if (day == 0) {
                        Spacer(Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val cell = Calendar.getInstance()
                        cell.set(shownYear, shownMonth, day)
                        val isPicked = sameDay(cell, picked)
                        val isToday = sameDay(cell, today)
                        val isPast = dayBefore(cell, today)
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .background(
                                    if (isPicked) CoralPink else Color.Transparent
                                )
                                .border(
                                    width = if (isToday && !isPicked) 2.dp else 0.dp,
                                    color = if (isToday && !isPicked) {
                                        Lavender
                                    } else {
                                        Color.Transparent
                                    },
                                    shape = CircleShape
                                )
                                .clickable(enabled = !isPast) {
                                    picked = (picked.clone() as Calendar).apply {
                                        set(Calendar.YEAR, shownYear)
                                        set(Calendar.MONTH, shownMonth)
                                        set(Calendar.DAY_OF_MONTH, day)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                day.toString(),
                                color = when {
                                    isPicked -> Color.White
                                    isPast -> FaintInk.copy(alpha = 0.45f)
                                    else -> Ink
                                },
                                fontWeight = if (isPicked || isToday) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.SemiBold
                                }
                            )
                        }
                    }
                }
                // Pad a short last week so cells keep their size.
                repeat(7 - week.size) {
                    Spacer(Modifier.weight(1f).aspectRatio(1f))
                }
            }
        }
    }
}

@Composable
private fun MonthChevron(left: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            if (left) Icons.Filled.ChevronLeft else Icons.Filled.ChevronRight,
            contentDescription = if (left) "Previous month" else "Next month",
            tint = CoralPink,
            modifier = Modifier.size(26.dp)
        )
    }
}

private fun sameDay(a: Calendar, b: Calendar): Boolean {
    return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}

private fun dayBefore(a: Calendar, b: Calendar): Boolean {
    val left = Calendar.getInstance()
    left.set(a.get(Calendar.YEAR), a.get(Calendar.MONTH), a.get(Calendar.DAY_OF_MONTH))
    val right = Calendar.getInstance()
    right.set(b.get(Calendar.YEAR), b.get(Calendar.MONTH), b.get(Calendar.DAY_OF_MONTH))
    return left.before(right)
}

// Time picker with hour and minute grids plus AM or PM.
// Minutes step by five, which is all a reminder needs.
@Composable
fun KyutTimePicker(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onPick: (hour: Int, minute: Int) -> Unit
) {
    var hour12 by remember {
        mutableIntStateOf(
            when {
                initialHour == 0 -> 12
                initialHour > 12 -> initialHour - 12
                else -> initialHour
            }
        )
    }
    var minute by remember {
        mutableIntStateOf((initialMinute / 5) * 5)
    }
    var isPm by remember { mutableStateOf(initialHour >= 12) }

    val preview = hour12.toString() + ":" +
        minute.toString().padStart(2, '0') +
        if (isPm) " PM" else " AM"

    PickerSheet(
        title = "PICK A TIME",
        preview = preview,
        onDismiss = onDismiss,
        onConfirm = {
            val hour24 = when {
                isPm && hour12 != 12 -> hour12 + 12
                !isPm && hour12 == 12 -> 0
                else -> hour12
            }
            onPick(hour24, minute)
        }
    ) {
        // AM and PM segmented toggle.
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color.White.copy(alpha = 0.45f))
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            listOf(false, true).forEach { pm ->
                val selected = isPm == pm
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) CoralPink else Color.Transparent)
                        .clickable { isPm = pm }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (pm) "PM" else "AM",
                        color = if (selected) Color.White else Ink,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        PickerLabel("HOUR")
        Spacer(Modifier.height(10.dp))
        (1..12).chunked(4).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                row.forEach { hour ->
                    NumberCell(
                        text = hour.toString(),
                        selected = hour12 == hour,
                        modifier = Modifier.weight(1f)
                    ) { hour12 = hour }
                }
            }
            Spacer(Modifier.height(9.dp))
        }
        Spacer(Modifier.height(9.dp))
        PickerLabel("MINUTE")
        Spacer(Modifier.height(10.dp))
        (0..55 step 5).chunked(4).forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                row.forEach { value ->
                    NumberCell(
                        text = value.toString().padStart(2, '0'),
                        selected = minute == value,
                        modifier = Modifier.weight(1f)
                    ) { minute = value }
                }
            }
            Spacer(Modifier.height(9.dp))
        }
    }
}

@Composable
private fun PickerLabel(text: String) {
    Text(
        text,
        color = FaintInk,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold
    )
}

// One tappable number in the time grids.
@Composable
private fun NumberCell(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) CoralPink else Color.White.copy(alpha = 0.55f)
            )
            .border(
                1.dp,
                if (selected) CoralPink else Color.White.copy(alpha = 0.8f),
                RoundedCornerShape(16.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            color = if (selected) Color.White else Ink,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )
    }
}
