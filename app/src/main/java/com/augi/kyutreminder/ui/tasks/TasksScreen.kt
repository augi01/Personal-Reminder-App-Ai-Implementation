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
import com.augi.kyutreminder.data.SampleData
import com.augi.kyutreminder.data.TaskItem
import com.augi.kyutreminder.ui.components.ArmedStatus
import com.augi.kyutreminder.ui.components.BottomSpacer
import com.augi.kyutreminder.ui.components.KyutMascot
import com.augi.kyutreminder.ui.components.MutedText
import com.augi.kyutreminder.ui.components.ScreenHeader
import com.augi.kyutreminder.ui.components.glassCard
import com.augi.kyutreminder.ui.theme.CoralPink
import com.augi.kyutreminder.ui.theme.Ink
import com.augi.kyutreminder.ui.theme.MutedInk

// Tasks screen. This is where I check finished work.
// Marking done is what stops the alarms.
@Composable
fun TasksScreen(showToast: (String) -> Unit) {
    // Local state for now. Later this reads from the database.
    var tasks by remember { mutableStateOf(SampleData.tasks) }
    var taskToRemove by remember { mutableStateOf<TaskItem?>(null) }
    var lastRemoved by remember { mutableStateOf<TaskItem?>(null) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Friday, Jan 1", "Your tasks")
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
                        Text("Kyut is preparing a task", color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        MutedText("Started in its side chat. Waiting for you to review.")
                    }
                    ArmedStatus("Working")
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
                            lastRemoved?.let { removed -> tasks = tasks + removed }
                            lastRemoved = null
                            showToast("Task restored, sir.")
                        }) {
                            Text("Undo", color = CoralPink, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
            }
            items(tasks, key = { it.id }) { task ->
                TaskRow(
                    task = task,
                    onToggle = {
                        tasks = tasks.map {
                            if (it.id == task.id) it.copy(done = !it.done) else it
                        }
                        showToast(if (!task.done) "Marked done, sir. Alarms stopped." else "Reopened, sir.")
                    },
                    onLongPress = { taskToRemove = task }
                )
                Spacer(Modifier.height(14.dp))
            }
            item { BottomSpacer() }
        }
    }

    // Confirm first before removing. Remove is different from done,
    // done keeps the record, remove deletes the reminder.
    taskToRemove?.let { task ->
        AlertDialog(
            onDismissRequest = { taskToRemove = null },
            title = { Text("Remove this task?") },
            text = { Text("This removes the reminder. It is different from marking it done.") },
            confirmButton = {
                TextButton(onClick = {
                    tasks = tasks.filterNot { it.id == task.id }
                    lastRemoved = task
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
private fun TaskRow(task: TaskItem, onToggle: () -> Unit, onLongPress: () -> Unit) {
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
                .background(if (task.done) CoralPink else Color.White.copy(alpha = 0.75f))
                .border(2.dp, if (task.done) CoralPink else Color(0xFFCFC9E6), CircleShape)
                .clickable { onToggle() },
            contentAlignment = Alignment.Center
        ) {
            if (task.done) {
                Icon(Icons.Outlined.Check, contentDescription = "Done", tint = Color.White, modifier = Modifier.size(17.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(task.title, color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            MutedText(task.detail)
        }
        Text(
            task.priority,
            color = if (task.priority == "High") Color(0xFFC2184F) else MutedInk,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (task.priority == "High") Color(0xFFFFE0EA) else Color.White.copy(alpha = 0.75f))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
