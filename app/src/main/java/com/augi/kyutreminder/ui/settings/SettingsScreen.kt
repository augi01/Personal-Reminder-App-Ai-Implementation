package com.augi.kyutreminder.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.augi.kyutreminder.ui.components.BottomSpacer
import com.augi.kyutreminder.ui.components.MutedText
import com.augi.kyutreminder.ui.components.ScreenHeader
import com.augi.kyutreminder.ui.components.SectionTitle
import com.augi.kyutreminder.ui.components.glassCard
import com.augi.kyutreminder.ui.theme.CoralPink
import com.augi.kyutreminder.ui.theme.Ink
import com.augi.kyutreminder.ui.theme.Lavender

// Settings screen. Alarm sound is first because it is the
// most important part of this app, rules are below it.
@Composable
fun SettingsScreen(showToast: (String) -> Unit, onTestAlarm: () -> Unit) {
    var selectedSound by remember { mutableStateOf("Jarvis voice") }
    var escalating by remember { mutableStateOf(true) }
    var vibration by remember { mutableStateOf(true) }
    var routine by remember { mutableStateOf(true) }
    var essays by remember { mutableStateOf(true) }
    var companyMail by remember { mutableStateOf(true) }
    var submit by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Your rules, sir", "Settings", showMascot = true)
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            item {
                SectionTitle("Alarm sound")
                SoundRow(
                    title = "Jarvis voice",
                    detail = "Sir, action needed. British butler AI.",
                    icon = Icons.Outlined.VolumeUp,
                    color = Ink,
                    selected = selectedSound == "Jarvis voice"
                ) {
                    selectedSound = "Jarvis voice"
                    showToast("Previewing Jarvis voice.")
                }
                SoundRow(
                    title = "Classic bell",
                    detail = "Real alarm clock ringing.",
                    icon = Icons.Outlined.Notifications,
                    color = CoralPink,
                    selected = selectedSound == "Classic bell"
                ) {
                    selectedSound = "Classic bell"
                    showToast("Previewing Classic bell.")
                }
                SoundRow(
                    title = "my-alarm.mp3",
                    detail = "0:12. From your files. Saved in app.",
                    icon = Icons.Outlined.MusicNote,
                    color = Lavender,
                    selected = selectedSound == "my-alarm.mp3"
                ) {
                    selectedSound = "my-alarm.mp3"
                    showToast("Previewing my-alarm.mp3.")
                }
                // Custom sound gets copied into the app storage, so it
                // still works even if the original file is deleted.
                Text(
                    text = "+ Add from my files",
                    color = Color(0xFFC2184F),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(horizontal = 22.dp, vertical = 7.dp)
                        .fillMaxWidth()
                        .heightIn(min = 60.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = 0.45f))
                        .border(2.dp, CoralPink.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                        .clickable { showToast("File picker opens here, sir. The sound gets copied into the app.") }
                        .padding(vertical = 18.dp)
                )
                ToggleRow("Escalating volume", "Louder every 15 seconds until you act", escalating) {
                    escalating = it
                    showToast(if (it) "Turned on, sir." else "Turned off, sir.")
                }
                ToggleRow("Vibration", "Pulse pattern synced with sound", vibration) {
                    vibration = it
                    showToast(if (it) "Turned on, sir." else "Turned off, sir.")
                }
                // Small test alarm button. Kept small on purpose,
                // it is only for checking sound and permissions.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onTestAlarm) {
                        Text("Test alarm", color = CoralPink, fontWeight = FontWeight.Bold)
                    }
                }

                SectionTitle("Autopilot rules")
                ToggleRow("Routine school tasks", "Start automatically in a side chat", routine) {
                    routine = it
                    showToast(if (it) "Turned on, sir." else "Turned off, sir.")
                }
                ToggleRow("Essays needing your knowledge", "Ask permission before starting", essays) {
                    essays = it
                    showToast(if (it) "Turned on, sir." else "Turned off, sir.")
                }
                ToggleRow("Important company email", "Surface deadlines and opportunities", companyMail) {
                    companyMail = it
                    showToast(if (it) "Turned on, sir." else "Turned off, sir.")
                }
                ToggleRow("Submit anything for you", "Never. You review and submit", submit) {
                    submit = it
                    showToast(if (it) "Turned on, sir." else "Turned off, sir.")
                }
                BottomSpacer()
            }
        }
    }
}

// One alarm sound option with a radio circle on the right.
@Composable
private fun SoundRow(
    title: String,
    detail: String,
    icon: ImageVector,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .padding(horizontal = 22.dp, vertical = 7.dp)
            .fillMaxWidth()
            .glassCard(26.dp)
            .clickable { onClick() }
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(color.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(27.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            MutedText(detail)
        }
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .border(2.dp, if (selected) CoralPink else Color(0xFFCFC9E6), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Box(Modifier.size(14.dp).clip(CircleShape).background(CoralPink))
            }
        }
    }
}

// One rule with a switch. Switches belong here in settings,
// not on the reminder lists.
@Composable
private fun ToggleRow(title: String, detail: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .padding(horizontal = 22.dp, vertical = 7.dp)
            .fillMaxWidth()
            .glassCard(26.dp)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            MutedText(detail)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CoralPink,
                checkedTrackColor = Color(0xFFFF8FAB),
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFFE7E2F2)
            )
        )
    }
}
