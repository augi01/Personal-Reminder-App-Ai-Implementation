package com.augi.kyutreminder.ui.tasks

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.augi.kyutreminder.data.Reminder
import com.augi.kyutreminder.data.ReminderFormat
import com.augi.kyutreminder.ui.components.ArmedStatus
import com.augi.kyutreminder.ui.components.BottomSpacer
import com.augi.kyutreminder.ui.components.KyutMascot
import com.augi.kyutreminder.ui.components.MutedText
import com.augi.kyutreminder.ui.components.ScreenHeader
import com.augi.kyutreminder.ui.components.glassCard
import com.augi.kyutreminder.ui.theme.CoralPink
import com.augi.kyutreminder.ui.theme.Ink
import com.augi.kyutreminder.ui.theme.MutedInk
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Tasks screen. This is where I check finished work.
// Marking done is what stops the alarms, for real now:
// it writes to the database and cancels the alarm.
@Composable
fun TasksScreen(
    reminders: List<Reminder>,
    onToggleDone: (Reminder) -> Unit,
    onRemove: (Reminder) -> Unit,
    onUndoRemove: (Reminder) -> Unit,
    showToast: (String) -> Unit
) {
    var taskToRemove by remember { mutableStateOf<Reminder?>(null) }
    var lastRemoved by remember { mutableStateOf<Reminder?>(null) }
    val todayLabel = SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date())

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(todayLabel, "Your tasks")
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            item {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 22.dp)
                        .fillMaxWidth()
                        .glassCard(26.dp)
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    KyutMascot(tileSize = 54.dp)
                    Column(Modifier.weight(1f)) {
                        Text("Your reminders, sir", color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        MutedText("Check a task done here and its alarms stop.")
                    }
                    ArmedStatus("Ready")
                }
                Spacer(Modifier.height(14.dp))
                // Undo row shows after removing a task, in case it was a mistake.
                if (lastRemoved != null) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 22.dp)
                            .fillMaxWidth()
                            .glassCard(22.dp)
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Task removed.", color = Ink, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            lastRemoved?.let { removed -> onUndoRemove(removed) }
                            lastRemoved = null
                            showToast("Task restored, sir. Reminder is set again.")
                        }) {
                            Text("Undo", color = CoralPink, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
                if (reminders.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 22.dp)
                            .fillMaxWidth()
                            .glassCard(26.dp)
                            .padding(18.dp)
                    ) {
                        Text("No tasks yet, sir.", color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        MutedText("Add a reminder with the + button.")
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
            items(reminders, key = { it.id }) { reminder ->
                TaskRow(
                    reminder = reminder,
                    onToggle = {
                        onToggleDone(reminder)
                        showToast(
                            if (!reminder.done) "Marked done, sir. Alarms stopped."
                            else "Reopened, sir. Reminder is set again."
                        )
                    },
                    onLongPress = { taskToRemove = reminder }
                )
                Spacer(Modifier.height(14.dp))
            }
            item { BottomSpacer() }
        }
    }

    // Confirm first before removing. Remove is different from done,
    // done keeps the record, remove deletes the reminder.
    taskToRemove?.let { reminder ->
        AlertDialog(
            onDismissRequest = { taskToRemove = null },
            title = { Text("Remove this task?") },
            text = { Text("This removes the reminder and cancels its alarms. It is different from marking it done.") },
            confirmButton = {
                TextButton(onClick = {
                    onRemove(reminder)
                    lastRemoved = reminder
                    taskToRemove = null
                    showToast("Task removed, sir. Undo is available.")
                }) {
                    Text("Remove", color = CoralPink, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { taskToRemove = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
// One task card. Tap the circle to mark done,
// long press the card to remove it.
@Composable
private fun TaskRow(reminder: Reminder, onToggle: () -> Unit, onLongPress: () -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 22.dp)
            .fillMaxWidth()
            .glassCard(26.dp)
            .combinedClickable(onClick = {}, onLongClick = onLongPress)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (reminder.done) CoralPink else Color.White.copy(alpha = 0.75f))
                .border(2.dp, if (reminder.done) CoralPink else Color(0xFFCFC9E6), CircleShape)
                .clickable { onToggle() },
            contentAlignment = Alignment.Center
        ) {
            if (reminder.done) {
                Icon(Icons.Outlined.Check, contentDescription = "Done", tint = Color.White, modifier = Modifier.size(17.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(reminder.title, color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            MutedText(
                ReminderFormat.fullLabel(reminder.dueAtMillis) + ". " + reminder.detail
            )
            // Snoozed tasks say when they ring again, so
            // snoozing never looks like the task vanished.
            val snoozedUntil = reminder.snoozedUntilMillis
            if (!reminder.done && snoozedUntil != null &&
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
        Text(
            reminder.category,
            color = MutedInk,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.75f))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
