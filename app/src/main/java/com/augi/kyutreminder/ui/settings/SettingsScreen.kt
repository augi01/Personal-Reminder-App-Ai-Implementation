package com.augi.kyutreminder.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
import com.augi.kyutreminder.sync.CalendarSync
import com.augi.kyutreminder.sync.CalendarSyncWorker
import com.augi.kyutreminder.sync.GoogleAuth
import com.augi.kyutreminder.sync.SyncWatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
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
    // Bumped after returning from a system settings page,
    // so the permission status lines re-check themselves.
    var permissionRefresh by remember { mutableIntStateOf(0) }
    var syncRefresh by remember { mutableIntStateOf(0) }
    var syncing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var routine by remember { mutableStateOf(true) }
    var essays by remember { mutableStateOf(true) }
    var companyMail by remember { mutableStateOf(true) }
    var submit by remember { mutableStateOf(false) }
    // More settings stays closed so the top of Settings
    // looks clean. Permissions and sync live inside it.
    var moreOpen by remember { mutableStateOf(false) }
    // Google account signed in inside the app, if any.
    // Only my personal account belongs here. School and
    // business accounts stay with kyut on the server side.
    var signedInEmail by remember { mutableStateOf(GoogleAuth.signedInEmail(context)) }
    // Always on background sync toggle. Default on.
    var backgroundSync by remember {
        mutableStateOf(SyncWatcher.isEnabled(context))
    }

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

    // Opens a system settings page and refreshes the
    // permission status lines when I come back.
    val settingsPage = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        permissionRefresh++
    }

    // Notification permission, asked when the test alarm is tapped.
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionRefresh++
            startTestAlarm(context, showToast) { intent -> settingsPage.launch(intent) }
        } else {
            showToast("Notifications are off, sir. The alarm needs them.")
        }
    }

    // Runs one calendar sync and reports what happened.
    fun runSync() {
        if (syncing) return
        syncing = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    CalendarSync.sync(context)
                } catch (e: Exception) {
                    null
                }
            }
            syncing = false
            syncRefresh++
            signedInEmail = GoogleAuth.signedInEmail(context)
            when {
                result == null -> showToast("Sync failed, sir. Try again on Wi-Fi.")
                result.needsSignIn -> showToast(
                    "Google sign in expired, sir. Sign in again below."
                )
                !result.calendarFound -> showToast(
                    if (result.source == "google") {
                        "No Kyut Reminders calendar on this Google " +
                            "account, sir. Sign in with your personal account."
                    } else {
                        "Kyut Reminders calendar not found yet, sir. " +
                            "Check Google account sync on this phone."
                    }
                )
                result.imported + result.updated + result.removed == 0 ->
                    showToast("Synced, sir. No new tasks from kyut.")
                else -> showToast(
                    "Synced, sir. " + result.imported + " new, " +
                        result.updated + " updated, " + result.removed + " removed."
                )
            }
        }
    }

    // Calendar permissions, read and write together. Read
    // imports tasks from kyut. Write deletes the calendar
    // event when I remove a synced task in the app.
    // Asked here in Settings only, so first launch stays
    // calm. Denied is fine, the app still works with
    // manual reminders.
    val calendarPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        permissionRefresh++
        if (result[Manifest.permission.READ_CALENDAR] == true) {
            CalendarSyncWorker.schedule(context)
            runSync()
            if (result[Manifest.permission.WRITE_CALENDAR] != true) {
                showToast(
                    "Read allowed, sir. Without write, removing a synced " +
                        "task will not delete its calendar event."
                )
            }
        } else {
            showToast("Calendar permission off, sir. Tasks from kyut cannot sync yet.")
        }
    }

    // Google approval screen. It opens when I tap Sign in
    // and Google still needs account choice or consent.
    val googleApproval = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        when (val result = GoogleAuth.resultFromIntent(context, activityResult.data)) {
            is GoogleAuth.TokenResult.Ready -> {
                // Google may return a token without the
                // email. Save a placeholder so sync uses the
                // Google path; sync replaces it with the real
                // email from the calendar list.
                val email = result.email ?: "Google account"
                GoogleAuth.saveSignedInEmail(context, email)
                signedInEmail = email
                showToast("Signed in, sir. Syncing from Google now.")
                CalendarSyncWorker.schedule(context)
                runSync()
            }
            is GoogleAuth.TokenResult.NeedsResolution ->
                showToast("Google sign in did not finish, sir.")
            is GoogleAuth.TokenResult.Failed ->
                showToast("Google sign in failed, sir. " + result.message)
        }
    }

    // Starts Google sign in. If access was already approved,
    // no screen shows and sync runs right away.
    fun signInWithGoogle() {
        scope.launch {
            when (val result = GoogleAuth.authorize(context)) {
                is GoogleAuth.TokenResult.Ready -> {
                    val email = result.email ?: "Google account"
                    GoogleAuth.saveSignedInEmail(context, email)
                    signedInEmail = email
                    showToast("Signed in, sir. Syncing from Google now.")
                    CalendarSyncWorker.schedule(context)
                    runSync()
                }
                is GoogleAuth.TokenResult.NeedsResolution -> {
                    try {
                        googleApproval.launch(
                            IntentSenderRequest.Builder(
                                result.pendingIntent.intentSender
                            ).build()
                        )
                    } catch (e: Exception) {
                        showToast("Could not open Google sign in, sir.")
                    }
                }
                is GoogleAuth.TokenResult.Failed ->
                    showToast("Google sign in failed, sir. " + result.message)
            }
        }
    }

    // Asks for both calendar permissions in one prompt.
    fun requestCalendarPermission() {
        calendarPermission.launch(
            arrayOf(
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR
            )
        )
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Your rules, sir", "Settings", showMascot = true)
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            item {
                SectionTitle("Alarm sound")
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
                        detail = "Copied into the app. Safe to delete the original file.",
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
                // Everything technical lives in here, closed by
                // default, so Settings stays clean up top.
                Spacer(Modifier.height(22.dp))
                val chevronTurn by animateFloatAsState(
                    targetValue = if (moreOpen) 180f else 0f,
                    label = "moreSettingsChevron"
                )
                Row(
                    modifier = Modifier
                        .padding(horizontal = 22.dp, vertical = 7.dp)
                        .fillMaxWidth()
                        .glassCard(26.dp)
                        .clickable { moreOpen = !moreOpen }
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "More settings",
                            color = Ink,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        MutedText("Alarm permissions, test alarm, calendar sync")
                    }
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (moreOpen) "Close more settings" else "Open more settings",
                        tint = CoralPink,
                        modifier = Modifier
                            .size(28.dp)
                            .rotate(chevronTurn)
                    )
                }
                AnimatedVisibility(
                    visible = moreOpen,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        SectionTitle("Alarm permissions")
                        // Permission status, so I can see exactly what is
                        // missing when the alarm does not pop up by itself.
                        // Tapping a not allowed line opens its settings page.
                        // permissionRefresh in the key forces a re-check
                        // after coming back from system settings.
                        val notificationsOn = remember(permissionRefresh) {
                            NotificationHelper.notificationsEnabled(context)
                        }
                        val fullScreenOn = remember(permissionRefresh) {
                            NotificationHelper.canUseFullScreenIntent(context)
                        }
                        val exactOn = remember(permissionRefresh) {
                            AlarmScheduler.canScheduleExact(context)
                        }
                        val overlayOn = remember(permissionRefresh) {
                            Settings.canDrawOverlays(context)
                        }
                        PermissionStatusRow(
                            label = "Notifications",
                            allowed = notificationsOn,
                            allowedText = "on",
                            blockedText = "off, tap to allow"
                        ) {
                            settingsPage.launch(appNotificationSettingsIntent(context))
                        }
                        PermissionStatusRow(
                            label = "Full-screen alarm pop-up",
                            allowed = fullScreenOn,
                            allowedText = "allowed",
                            blockedText = "not allowed, tap to allow"
                        ) {
                            if (Build.VERSION.SDK_INT >= 34) {
                                settingsPage.launch(fullScreenSettingsIntent(context))
                            }
                        }
                        PermissionStatusRow(
                            label = "Exact alarms",
                            allowed = exactOn,
                            allowedText = "allowed",
                            blockedText = "not allowed, tap to allow"
                        ) {
                            if (Build.VERSION.SDK_INT >= 31) {
                                settingsPage.launch(exactAlarmSettingsIntent(context))
                            }
                        }
                        // Needed so the alarm can take the whole screen
                        // while the phone is in use. Xiaomi and Redmi
                        // phones block the alarm screen without this,
                        // and it only shows a banner instead.
                        PermissionStatusRow(
                            label = "Display over other apps",
                            allowed = overlayOn,
                            allowedText = "allowed",
                            blockedText = "not allowed, tap to allow"
                        ) {
                            try {
                                settingsPage.launch(overlaySettingsIntent(context))
                            } catch (e: Exception) {
                                // Some phones have no overlay page.
                                // Open the app details page instead.
                                settingsPage.launch(appDetailsSettingsIntent(context))
                            }
                        }

                        // Phone brand settings can still block the pop-up
                        // even when every permission above is allowed.
                        Text(
                            text = "Display over other apps is what lets the alarm take " +
                                "the whole screen while you are using the phone, " +
                                "especially on Xiaomi and Redmi. If the alarm still " +
                                "does not pop up by itself, also set this app battery " +
                                "to Unrestricted and allow pop-up windows and " +
                                "autostart in your phone settings.",
                            color = Ink.copy(alpha = 0.62f),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp)
                        )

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
                                    startTestAlarm(context, showToast) { intent ->
                                        settingsPage.launch(intent)
                                    }
                                }
                            }) {
                                Text("Test alarm", color = CoralPink, fontWeight = FontWeight.Bold)
                            }
                        }

                        // What happened the last time an alarm tried to
                        // take the whole screen. Screenshot this if the
                        // alarm still only shows a banner.
                        val lastLaunch = remember(permissionRefresh, moreOpen) {
                            AlarmPrefs.lastLaunch(context)
                        }
                        Text(
                            text = "Last alarm launch: " +
                                (lastLaunch ?: "no alarm has rung yet."),
                            color = Ink.copy(alpha = 0.62f),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                        )

                        SectionTitle("Background sync")
                        ToggleRow(
                            title = "Always on, sir",
                            detail = "Kyut checks Google every few minutes " +
                                "with the app closed, so new tasks import " +
                                "and arm by themselves. Shows a quiet " +
                                "watching note. Uses a little battery " +
                                "and data.",
                            checked = backgroundSync
                        ) { enabled ->
                            backgroundSync = enabled
                            SyncWatcher.setEnabled(context, enabled)
                            syncRefresh++
                            showToast(
                                if (enabled) {
                                    "Background sync on, sir. Kyut is watching."
                                } else {
                                    "Background sync off, sir. Open the " +
                                        "app to sync."
                                }
                            )
                        }
                        val lastBackground = remember(syncRefresh, moreOpen) {
                            SyncWatcher.lastBackgroundSyncMillis(context)
                        }
                        val lastBackgroundResult =
                            remember(syncRefresh, moreOpen) {
                                SyncWatcher.lastBackgroundResult(context)
                            }
                        Text(
                            text = if (lastBackground > 0L) {
                                "Last background sync " + SimpleDateFormat(
                                    "MMM d, h:mm a", Locale.getDefault()
                                ).format(Date(lastBackground)) +
                                    (lastBackgroundResult?.let { ": " + it }
                                        ?: "") + "."
                            } else {
                                "No background sync yet, sir."
                            },
                            color = Ink.copy(alpha = 0.62f),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(
                                horizontal = 22.dp, vertical = 4.dp
                            )
                        )
                        Text(
                            text = "On Xiaomi and Redmi, also set this " +
                                "app battery to Unrestricted and allow " +
                                "autostart in phone settings, or the " +
                                "phone can still kill the watcher.",
                            color = Ink.copy(alpha = 0.62f),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(
                                horizontal = 22.dp, vertical = 4.dp
                            )
                        )

                        SectionTitle("Google account")
                        Text(
                            text = "Sign in with your personal Google account and " +
                                "the app reads the Kyut Reminders calendar " +
                                "straight from Google, no phone calendar " +
                                "middleman. Your school and business accounts " +
                                "stay with kyut. Kyut reads those and writes " +
                                "the important reminders into Kyut Reminders.",
                            color = Ink.copy(alpha = 0.62f),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                        )
                        if (signedInEmail != null) {
                            PermissionStatusRow(
                                label = signedInEmail.orEmpty(),
                                allowed = true,
                                allowedText = "signed in",
                                blockedText = ""
                            ) { }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 22.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = {
                                    GoogleAuth.signOut(context)
                                    signedInEmail = null
                                    showToast(
                                        "Signed out, sir. Sync falls back to " +
                                            "the phone calendar."
                                    )
                                }) {
                                    Text(
                                        "Sign out",
                                        color = CoralPink,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 22.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { signInWithGoogle() }) {
                                    Text(
                                        "Sign in with Google",
                                        color = CoralPink,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                text = "First time needs the one time Google Cloud " +
                                    "setup in docs/google-signin-setup.md, sir.",
                                color = Ink.copy(alpha = 0.62f),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                            )
                        }

                        SectionTitle("Google Calendar sync")
                        // Read imports tasks. Write lets removing
                        // a synced task delete its calendar event
                        // too. The line is green only with both.
                        val calendarReadAllowed = remember(permissionRefresh, syncRefresh) {
                            CalendarSync.hasPermission(context)
                        }
                        val calendarAllowed = remember(permissionRefresh, syncRefresh) {
                            calendarReadAllowed && CalendarSync.hasWritePermission(context)
                        }
                        PermissionStatusRow(
                            label = "Calendar read and write",
                            allowed = calendarAllowed,
                            allowedText = "allowed",
                            blockedText = "not allowed, tap to allow"
                        ) {
                            requestCalendarPermission()
                        }
                        // Which calendar was matched on this phone.
                        // No stale fallback on purpose. If it is
                        // not found now, Settings must say so and
                        // show the diagnostics list below.
                        val matchedCalendar = remember(permissionRefresh, syncRefresh) {
                            if (calendarReadAllowed) {
                                CalendarSync.matchedCalendar(context)
                            } else {
                                null
                            }
                        }
                        val foundName = matchedCalendar?.name
                        // Every calendar the phone sees, saved by
                        // the scan above. Screenshot material when
                        // the Kyut Reminders calendar is missing.
                        val calendarsOnPhone = remember(permissionRefresh, syncRefresh) {
                            CalendarSync.calendarDiagnostics(context)
                        }
                        val lastSync = remember(syncRefresh) {
                            CalendarSync.lastSyncMillis(context)
                        }
                        Text(
                            text = when {
                                !calendarReadAllowed ->
                                    "Allow calendar read and write so tasks kyut writes " +
                                        "in Google Calendar can reach this app, and " +
                                        "removing a synced task deletes its event too."
                                foundName != null ->
                                    "Calendar found: " + foundName +
                                        ". Tasks from kyut import here and arm offline alarms." +
                                        if (!calendarAllowed) {
                                            " Write is not allowed yet, so removing a " +
                                                "synced task here will not delete its " +
                                                "calendar event. Tap the line above to allow it."
                                        } else {
                                            ""
                                        }
                                else ->
                                    "Kyut Reminders calendar not found yet. Check that your " +
                                        "personal Google account calendar sync is on and the " +
                                        "calendar is visible in the Google Calendar app."
                            },
                            color = Ink.copy(alpha = 0.62f),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                        )
                        // Matched, but Google is not delivering new
                        // events for it to this phone. The app still
                        // reads what is already here. This switch
                        // lives in Google Calendar, not in this app.
                        if (matchedCalendar != null && !matchedCalendar.syncEvents) {
                            Text(
                                text = "Warning, sir: calendar sync is off for " +
                                    foundName.orEmpty() +
                                    " in Google Calendar settings, so new tasks " +
                                    "from kyut may not reach this phone. Open " +
                                    "Google Calendar, go to Settings, tap that " +
                                    "calendar, and turn Sync on.",
                                color = Color(0xFFC2184F),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                            )
                        }
                        // Not found. Show exactly what the phone
                        // calendar storage sees, with sync flags,
                        // so one screenshot explains the problem.
                        if (calendarReadAllowed && matchedCalendar == null) {
                            Text(
                                text = "Calendars on this phone: " +
                                    (calendarsOnPhone ?: "none found") + ".",
                                color = Ink.copy(alpha = 0.62f),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = "Sync is automatic: on open, on resume, " +
                                "every few minutes in the background while " +
                                "always on sync is enabled, and every 15 " +
                                "minutes as backstop. Sync now " +
                                "only forces it right away. Signed in, the app " +
                                "asks Google directly. Signed out, it falls back " +
                                "to the phone calendar below, which can lag " +
                                "minutes behind Google.",
                            color = Ink.copy(alpha = 0.62f),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                        )
                        Text(
                            text = if (lastSync > 0L) {
                                "Last synced " + SimpleDateFormat(
                                    "MMM d, h:mm a", Locale.getDefault()
                                ).format(Date(lastSync)) + "."
                            } else {
                                "Not synced yet."
                            },
                            color = Ink.copy(alpha = 0.62f),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                enabled = !syncing,
                                onClick = {
                                    if (signedInEmail != null || calendarReadAllowed) {
                                        runSync()
                                    } else {
                                        requestCalendarPermission()
                                    }
                                }
                            ) {
                                Text(
                                    if (syncing) "Syncing" else "Sync now",
                                    color = CoralPink,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                    }
                }
                BottomSpacer()
            }
        }
    }
}

// Checks the alarm permissions first, then schedules the test.
// If a permission is missing, it opens the right settings page.
private fun startTestAlarm(
    context: android.content.Context,
    showToast: (String) -> Unit,
    openSettings: (Intent) -> Unit
) {
    // Do not schedule silently if a permission is missing.
    // Without full screen permission the alarm only sits in
    // the status bar and never pops up by itself.
    if (!NotificationHelper.notificationsEnabled(context)) {
        showToast("Notifications are off, sir. Turn them on, then tap Test alarm again.")
        openSettings(appNotificationSettingsIntent(context))
        return
    }
    if (!AlarmScheduler.canScheduleExact(context)) {
        showToast("Allow exact alarms for Kyut Reminder, sir, then tap Test alarm again.")
        if (Build.VERSION.SDK_INT >= 31) {
            openSettings(exactAlarmSettingsIntent(context))
        }
        return
    }
    if (!NotificationHelper.canUseFullScreenIntent(context)) {
        showToast("Allow full screen alarms, sir. Without it the alarm cannot pop up by itself.")
        if (Build.VERSION.SDK_INT >= 34) {
            openSettings(fullScreenSettingsIntent(context))
        }
        return
    }
    AlarmScheduler.scheduleTestAlarm(context)
    showToast("Test alarm in 10 seconds, sir. Lock your phone and wait.")
}

// Settings page for this app notifications.
private fun appNotificationSettingsIntent(context: android.content.Context): Intent {
    return Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
}

// Settings page for exact alarms, Android 12 and up.
private fun exactAlarmSettingsIntent(context: android.content.Context): Intent {
    return Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
        data = Uri.parse("package:" + context.packageName)
    }
}

// Settings page for full screen alarms, Android 14 and up.
private fun fullScreenSettingsIntent(context: android.content.Context): Intent {
    return Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
        data = Uri.parse("package:" + context.packageName)
    }
}

// Settings page for display over other apps. This is the
// permission that lets the alarm take the whole screen
// while the phone is in use, especially on Xiaomi phones.
private fun overlaySettingsIntent(context: android.content.Context): Intent {
    return Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
        data = Uri.parse("package:" + context.packageName)
    }
}

// Fallback page if the phone has no overlay settings page.
private fun appDetailsSettingsIntent(context: android.content.Context): Intent {
    return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.parse("package:" + context.packageName)
    }
}

// One permission status line under the test alarm button.
// Green when allowed, pink and tappable when not.
@Composable
private fun PermissionStatusRow(
    label: String,
    allowed: Boolean,
    allowedText: String,
    blockedText: String,
    onFixClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .padding(horizontal = 22.dp, vertical = 4.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.45f))
            .clickable(enabled = !allowed) { onFixClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(if (allowed) Color(0xFF12B76A) else CoralPink)
        )
        Text(
            label,
            color = Ink,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        Text(
            if (allowed) allowedText else blockedText,
            color = if (allowed) Color(0xFF027A48) else Color(0xFFC2184F),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold
        )
    }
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
