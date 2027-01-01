package com.augi.kyutreminder.ui.add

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.augi.kyutreminder.ui.components.BottomSpacer
import com.augi.kyutreminder.ui.components.ScreenHeader
import com.augi.kyutreminder.ui.components.glassCard
import com.augi.kyutreminder.ui.theme.CoralPink
import com.augi.kyutreminder.ui.theme.FaintInk
import com.augi.kyutreminder.ui.theme.Ink

// Add reminder screen. Manual reminders only, the rest is
// detected automatically from email and calendar.
@Composable
fun AddScreen(onSave: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Or just tell kyut in chat", "Add reminder")
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            item {
                FieldCard("TITLE") {
                    Text("Review capstone chapter 1", color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                }
                ChipField("WHEN", listOf("Tomorrow", "This weekend", "Pick date"), "Tomorrow")
                ChipField("TIME", listOf("7:00 AM", "9:00 AM", "7:00 PM"), "9:00 AM")
                ChipField("CATEGORY", listOf("School", "Personal", "Government", "Company"), "School")
                ChipField("ALARM STYLE", listOf("Normal", "Full-screen + Jarvis voice"), "Full-screen + Jarvis voice")
                Button(
                    onClick = onSave,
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
private fun ChipField(label: String, options: List<String>, initial: String) {
    var selected by remember(label) { mutableStateOf(initial) }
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
                        .clickable { selected = option }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
    }
}
