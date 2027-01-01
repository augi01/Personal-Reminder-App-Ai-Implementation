package com.augi.kyutreminder.ui.add

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.augi.kyutreminder.alarm.AlarmScheduler
import com.augi.kyutreminder.data.Reminder
import com.augi.kyutreminder.data.ReminderFormat
import com.augi.kyutreminder.ui.components.BottomSpacer
import com.augi.kyutreminder.ui.components.ScreenHeader
import com.augi.kyutreminder.ui.components.glassCard
import com.augi.kyutreminder.ui.theme.CoralPink
import com.augi.kyutreminder.ui.theme.FaintInk
import com.augi.kyutreminder.ui.theme.Ink
import java.util.Calendar

// Add reminder screen. Manual reminders only, the rest is
// detected automatically from email and calendar.
// Saving writes to the database and arms the alarm.
@Composable
fun AddScreen(
    onSave: (Reminder) -> Unit,
    showToast: (String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("School") }
    var alarmStyleLabel by remember { mutableStateOf("Full-screen alarm") }

    // Picked date and time. Default is tomorrow at 9 AM.
    var due by remember {
        mutableStateOf(
            Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        )
    }
    var dateChoice by remember { mutableStateOf("Tomorrow") }
    var timeChoice by remember { mutableStateOf("9:00 AM") }

    // Sets the date part only, keeps the picked time.
    fun setDate(calendar: Calendar) {
        due = (due.clone() as Calendar).apply {
            set(Calendar.YEAR, calendar.get(Calendar.YEAR))
            set(Calendar.MONTH, calendar.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, calendar.get(Calendar.DAY_OF_MONTH))
        }
    }

    fun setTime(hour: Int, minute: Int) {
        due = (due.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Or just tell kyut in chat", "Add reminder")
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            item {
                FieldCard("TITLE") {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        placeholder = { Text("Review capstone chapter 1") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                FieldCard("DETAIL (OPTIONAL)") {
                    OutlinedTextField(
                        value = detail,
                        onValueChange = { detail = it },
                        placeholder = { Text("What should I remind you about?") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                ChipField(
                    label = "WHEN",
                    options = listOf("Today", "Tomorrow", "This weekend", "Pick date"),
                    selected = dateChoice
                ) { choice ->
                    dateChoice = choice
                    when (choice) {
                        "Today" -> setDate(Calendar.getInstance())
                        "Tomorrow" -> setDate(
                            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
                        )
                        "This weekend" -> setDate(nextSaturday())
                        "Pick date" -> {
                            DatePickerDialog(
                                context,
                                { _, year, month, day ->
                                    val picked = Calendar.getInstance()
                                    picked.set(year, month, day)
                                    setDate(picked)
                                },
                                due.get(Calendar.YEAR),
                                due.get(Calendar.MONTH),
                                due.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        }
                    }
                }
                ChipField(
                    label = "TIME",
                    options = listOf("7:00 AM", "9:00 AM", "7:00 PM", "Pick time"),
                    selected = timeChoice
                ) { choice ->
                    timeChoice = choice
                    when (choice) {
                        "7:00 AM" -> setTime(7, 0)
                        "9:00 AM" -> setTime(9, 0)
                        "7:00 PM" -> setTime(19, 0)
                        "Pick time" -> {
                            TimePickerDialog(
                                context,
                                { _, hour, minute -> setTime(hour, minute) },
                                due.get(Calendar.HOUR_OF_DAY),
                                due.get(Calendar.MINUTE),
                                false
                            ).show()
                        }
                    }
                }
                // Shows the exact moment that will be saved.
                FieldCard("DUE") {
                    Text(
                        ReminderFormat.fullLabel(due.timeInMillis),
                        color = Ink,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                ChipField(
                    label = "CATEGORY",
                    options = listOf("School", "Personal", "Government", "Company"),
                    selected = category
                ) { category = it }
                ChipField(
                    label = "ALARM STYLE",
                    options = listOf("Normal", "Full-screen alarm"),
                    selected = alarmStyleLabel
                ) { alarmStyleLabel = it }
                Button(
                    onClick = {
                        when {
                            title.isBlank() -> showToast("Give it a title first, sir.")
                            due.timeInMillis <= System.currentTimeMillis() ->
                                showToast("That time already passed, sir. Pick a future time.")
                            else -> {
                                onSave(
                                    Reminder(
                                        title = title.trim(),
                                        detail = detail.trim().ifBlank { "Sir, action needed." },
                                        dueAtMillis = due.timeInMillis,
                                        category = category,
                                        alarmStyle = if (alarmStyleLabel == "Full-screen alarm") {
                                            AlarmScheduler.STYLE_FULL
                                        } else {
                                            AlarmScheduler.STYLE_NORMAL
                                        }
                                    )
                                )
                                title = ""
                                detail = ""
                            }
                        }
                    },
                    modifier = Modifier
                        .padding(horizontal = 22.dp, vertical = 8.dp)
                        .fillMaxWidth()
                        .heightIn(min = 62.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CoralPink, contentColor = Color.White)
                ) {
                    Text("Save reminder", fontWeight = FontWeight.Bold)
                }
                BottomSpacer()
            }
        }
    }
}

// Next Saturday, or today if today is already Saturday.
private fun nextSaturday(): Calendar {
    val calendar = Calendar.getInstance()
    while (calendar.get(Calendar.DAY_OF_WEEK) != Calendar.SATURDAY) {
        calendar.add(Calendar.DAY_OF_YEAR, 1)
    }
    return calendar
}

// Glass card that wraps one form field with its label.
@Composable
private fun FieldCard(label: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(horizontal = 22.dp, vertical = 7.dp)
            .fillMaxWidth()
            .glassCard(24.dp)
            .padding(18.dp)
    ) {
        Text(label, color = FaintInk, style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
// Row of selectable chips, like Tomorrow or 9:00 AM.
// Selected chip turns dark so it is easy to see.
@Composable
private fun ChipField(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    FieldCard(label) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Text(
                    text = option,
                    color = if (isSelected) Color.White else Ink,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isSelected) Ink else Color.White.copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(999.dp))
                        .clickable { onSelect(option) }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
    }
}
