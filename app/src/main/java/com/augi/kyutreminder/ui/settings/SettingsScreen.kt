package com.augi.kyutreminder.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.augi.kyutreminder.alarm.AlarmPrefs
import com.augi.kyutreminder.alarm.AlarmScheduler
import com.augi.kyutreminder.alarm.AlarmSoundPlayer
import com.augi.kyutreminder.alarm.NotificationHelper
import com.augi.kyutreminder.ui.components.BottomSpacer
import com.augi.kyutreminder.ui.components.MutedText
import com.augi.kyutreminder.ui.components.ScreenHeader
import com.augi.kyutreminder.ui.components.SectionTitle
import com.augi.kyutreminder.ui.components.glassCard
import com.augi.kyutreminder.ui.theme.CoralPink
import com.augi.kyutreminder.ui.theme.Ink
import com.augi.kyutreminder.ui.theme.Lavender
import java.io.File

// Settings screen. Alarm sound is first because it is the
// most important part of this app, rules are below it.
@Composable
fun SettingsScreen(showToast: (String) -> Unit) {
    val context = LocalContext.current

    // Sound choice and toggles are saved, so they stay
    // after closing the app.
    var selectedSound by remember { mutableStateOf(AlarmPrefs.sound(context)) }
    var customName by remember { mutableStateOf(AlarmPrefs.customName(context)) }
    var escalating by remember { mutableStateOf(AlarmPrefs.escalating(context)) }
    var vibration by remember { mutableStateOf(AlarmPrefs.vibration(context)) }
    var routine by remember { mutableStateOf(true) }
    var essays by remember { mutableStateOf(true) }
    var companyMail by remember { mutableStateOf(true) }
    var submit by remember { mutableStateOf(false) }

    // Pick a sound from my files. The file gets copied into
    // the app storage, so deleting the original is fine.
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val saved = copySoundIntoApp(context, uri)
            if (saved != null) {
                customName = saved.first
                selectedSound = AlarmPrefs.SOUND_CUSTOM
                AlarmPrefs.setCustom(context, saved.first, saved.second)
                AlarmPrefs.setSound(context, AlarmPrefs.SOUND_CUSTOM)
                showToast("Saved in app, sir. " + saved.first)
                AlarmSoundPlayer.preview(context, AlarmPrefs.SOUND_CUSTOM)
            } else {
                showToast("Could not copy that file, sir.")
            }
        }
    }

    // Notification permission, asked when the test alarm is tapped.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startTestAlarm(context, showToast)
        } else {
            showToast("Notifications are off, sir. The alarm needs them.")
        }
    }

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
                    selected = selectedSound == AlarmPrefs.SOUND_JARVIS
                ) {
                    selectedSound = AlarmPrefs.SOUND_JARVIS
                    AlarmPrefs.setSound(context, AlarmPrefs.SOUND_JARVIS)
                    showToast("Previewing Jarvis voice.")
                    AlarmSoundPlayer.preview(context, AlarmPrefs.SOUND_JARVIS)
                }
                SoundRow(
                    title = "Classic bell",
                    detail = "Real alarm clock ringing.",
                    icon = Icons.Outlined.Notifications,
                    color = CoralPink,
                    selected = selectedSound == AlarmPrefs.SOUND_BELL
                ) {
                    selectedSound = AlarmPrefs.SOUND_BELL
                    AlarmPrefs.setSound(context, AlarmPrefs.SOUND_BELL)
                    showToast("Previewing Classic bell.")
                    AlarmSoundPlayer.preview(context, AlarmPrefs.SOUND_BELL)
                }
                SoundRow(
                    title = "Gentle chime",
                    detail = "Soft sound for personal events.",
                    icon = Icons.Outlined.MusicNote,
                    color = Lavender,
                    selected = selectedSound == AlarmPrefs.SOUND_CHIME
                ) {
                    selectedSound = AlarmPrefs.SOUND_CHIME
                    AlarmPrefs.setSound(context, AlarmPrefs.SOUND_CHIME)
                    showToast("Previewing Gentle chime.")
                    AlarmSoundPlayer.preview(context, AlarmPrefs.SOUND_CHIME)
                }
                // Custom sound row only shows after a file is added.
                if (customName != null) {
                    SoundRow(
                        title = customName.orEmpty(),
                        detail = "From your files. Saved in app.",
                        icon = Icons.Outlined.MusicNote,
                        color = Lavender,
                        selected = selectedSound == AlarmPrefs.SOUND_CUSTOM
                    ) {
                        selectedSound = AlarmPrefs.SOUND_CUSTOM
                        AlarmPrefs.setSound(context, AlarmPrefs.SOUND_CUSTOM)
                        showToast("Previewing " + customName.orEmpty() + ".")
                        AlarmSoundPlayer.preview(context, AlarmPrefs.SOUND_CUSTOM)
                    }
                }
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
                        .clickable { filePicker.launch(arrayOf("audio/*")) }
                        .padding(vertical = 18.dp)
                )
                ToggleRow("Escalating volume", "Louder every 15 seconds until you act", escalating) {
                    escalating = it
                    AlarmPrefs.setEscalating(context, it)
                    showToast(if (it) "Turned on, sir." else "Turned off, sir.")
                }
                ToggleRow("Vibration", "Pulse pattern synced with sound", vibration) {
                    vibration = it
                    AlarmPrefs.setVibration(context, it)
                    showToast(if (it) "Turned on, sir." else "Turned off, sir.")
                }
                // Small test alarm button. Kept small on purpose,
                // it is only for checking sound and permissions.
                // It rings for real in 10 seconds.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = {
                        if (Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            startTestAlarm(context, showToast)
                        }
                    }) {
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

// Checks the alarm permissions first, then schedules the test.
// If a permission is missing, it opens the right settings page.
private fun startTestAlarm(context: android.content.Context, showToast: (String) -> Unit) {
    if (!AlarmScheduler.canScheduleExact(context)) {
        showToast("Allow exact alarms for Kyut Reminder, sir, then tap Test alarm again.")
        if (Build.VERSION.SDK_INT >= 31) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:" + context.packageName)
            }
            context.startActivity(intent)
        }
        return
    }
    if (!NotificationHelper.canUseFullScreenIntent(context)) {
        showToast("Allow full screen alarms for Kyut Reminder, sir, then tap Test alarm again.")
        if (Build.VERSION.SDK_INT >= 34) {
            val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:" + context.packageName)
            }
            context.startActivity(intent)
        }
        return
    }
    AlarmScheduler.scheduleTestAlarm(context)
    showToast("Test alarm in 10 seconds, sir. Lock your phone and wait.")
}

// Copies the picked audio file into the app private storage.
// Returns the file name and the saved path, or null if it failed.
private fun copySoundIntoApp(context: android.content.Context, uri: Uri): Pair<String, String>? {
    return try {
        var name = "custom-alarm.mp3"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) {
                cursor.getString(index)?.let { name = it }
            }
        }
        val folder = File(context.filesDir, "sounds")
        if (!folder.exists()) folder.mkdirs()
        // Keep the original extension so the player knows the format.
        val extension = name.substringAfterLast('.', "mp3")
        val target = File(folder, "custom_alarm." + extension)
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        name to target.absolutePath
    } catch (e: Exception) {
        null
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
