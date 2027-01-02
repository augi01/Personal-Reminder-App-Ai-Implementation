package com.augi.kyutreminder.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.augi.kyutreminder.data.Reminder
import com.augi.kyutreminder.data.ReminderFormat
import com.augi.kyutreminder.ui.components.AnalogClock
import com.augi.kyutreminder.ui.components.ArmedStatus
import com.augi.kyutreminder.ui.components.BottomSpacer
import com.augi.kyutreminder.ui.components.MutedText
import com.augi.kyutreminder.ui.components.ScreenHeader
import com.augi.kyutreminder.ui.components.SectionTitle
import com.augi.kyutreminder.ui.components.glassCard
import com.augi.kyutreminder.ui.theme.CoralPink
import com.augi.kyutreminder.ui.theme.Ink
import com.augi.kyutreminder.ui.theme.Lavender
import com.augi.kyutreminder.ui.theme.Peach

// Home screen. Clock card on top, then upcoming reminders
// from the local database.
@Composable
fun HomeScreen(reminders: List<Reminder>, onProfileClick: () -> Unit) {
    // Soonest ring first. A snoozed task rings at its
    // snooze time, not its original due time.
    val now = System.currentTimeMillis()
    val upcoming = reminders.filter { !it.done }
        .sortedBy { reminder ->
            val snoozedUntil = reminder.snoozedUntilMillis
            if (snoozedUntil != null && snoozedUntil > now) {
                snoozedUntil
            } else {
                reminder.dueAtMillis
            }
        }
    val next = upcoming.firstOrNull()

    Column(Modifier.fillMaxSize()) {
        // Header is outside the LazyColumn so it stays sticky.
        ScreenHeader("Good day, sir", "Kyut Reminder", showMascot = true, onProfileClick = onProfileClick)
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            item {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 22.dp)
                        .fillMaxWidth()
                        .glassCard(32.dp)
                        .padding(horizontal = 22.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .size(170.dp)
                            .glassCard(999.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AnalogClock()
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        if (next != null) "Next: " + next.title else "Nothing coming up, sir",
                        color = Ink,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    MutedText(
                        if (next != null) {
                            val snoozedUntil = next.snoozedUntilMillis
                            if (snoozedUntil != null && snoozedUntil > now) {
                                ReminderFormat.snoozedLabel(snoozedUntil) +
                                    ". Reminder is set, works offline."
                            } else {
                                ReminderFormat.fullLabel(next.dueAtMillis) +
                                    ". Reminder is set, works offline."
                            }
                        } else {
                            "Add a reminder and I will keep it ready offline."
                        }
                    )
                }
                SectionTitle("Upcoming")
            }
            // Upcoming reminders. No on and off switches here,
            // reminders stay armed until I mark them done.
            if (upcoming.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 22.dp)
                            .fillMaxWidth()
                            .glassCard(26.dp)
                            .padding(18.dp)
                    ) {
                        Text("All clear, sir.", color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        MutedText("No upcoming reminders. Tap + to add one.")
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
            items(upcoming, key = { it.id }) { reminder ->
                UpcomingRow(reminder)
                Spacer(Modifier.height(14.dp))
            }
            item { BottomSpacer() }
        }
    }
}

// One upcoming reminder card with icon, title, and armed status.
@Composable
private fun UpcomingRow(reminder: Reminder) {
    val color = categoryColor(reminder.category)
    Row(
        modifier = Modifier
            .padding(horizontal = 22.dp)
            .fillMaxWidth()
            .glassCard(26.dp)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(categoryIcon(reminder.category), contentDescription = null, tint = color, modifier = Modifier.size(27.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(reminder.title, color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            MutedText(reminder.detail)
            // Snoozed tasks say when they ring again.
            val snoozedUntil = reminder.snoozedUntilMillis
            if (snoozedUntil != null &&
                snoozedUntil > System.currentTimeMillis()
            ) {
                Spacer(Modifier.height(8.dp))
                Text(
                    ReminderFormat.snoozedLabel(snoozedUntil),
                    color = CoralPink,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(CoralPink.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(ReminderFormat.dayLabel(reminder.dueAtMillis), color = Ink, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(5.dp))
            ArmedStatus(ReminderFormat.timeLabel(reminder.dueAtMillis))
        }
    }
}

// Category color and icon, shared style across screens.
fun categoryColor(category: String): Color {
    return when (category) {
        "Personal" -> CoralPink
        "School" -> Color(0xFFE11D48)
        "Government" -> Peach
        "Company" -> Lavender
        else -> CoralPink
    }
}

fun categoryIcon(category: String): ImageVector {
    return when (category) {
        "Personal" -> Icons.Outlined.FavoriteBorder
        "School" -> Icons.Outlined.Book
        "Government" -> Icons.Outlined.AccountBalance
        "Company" -> Icons.Outlined.MailOutline
        else -> Icons.Outlined.Notifications
    }
}
