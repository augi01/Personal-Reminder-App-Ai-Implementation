package com.augi.kyutreminder

import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.augi.kyutreminder.alarm.AlarmScheduler
import com.augi.kyutreminder.data.Reminder
import com.augi.kyutreminder.data.ReminderRepository
import com.augi.kyutreminder.sync.CalendarSync
import com.augi.kyutreminder.sync.CalendarSyncWorker
import com.augi.kyutreminder.sync.SyncWatcher
import com.augi.kyutreminder.ui.add.AddScreen
import com.augi.kyutreminder.ui.alarm.AlarmScreen
import com.augi.kyutreminder.ui.calendar.CalendarScreen
import com.augi.kyutreminder.ui.components.KyutBottomNav
import com.augi.kyutreminder.ui.components.KyutScreen
import com.augi.kyutreminder.ui.components.MeshBackground
import com.augi.kyutreminder.ui.components.TopToast
import com.augi.kyutreminder.ui.home.HomeScreen
import com.augi.kyutreminder.ui.settings.SettingsScreen
import com.augi.kyutreminder.ui.tasks.TasksScreen
import com.augi.kyutreminder.ui.theme.KyutReminderTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Entry point of the app. Like index.html in my web projects.
class MainActivity : ComponentActivity() {

    // Watches the phone calendar storage. When Google sync
    // delivers a new Kyut Reminders event, this fires and
    // the app imports it right away instead of waiting for
    // the next background sync.
    private val calendarHandler = Handler(Looper.getMainLooper())
    private var calendarObserver: ContentObserver? = null

    // Small delay so a burst of calendar changes becomes
    // one sync, not many syncs in a row.
    private val debouncedSync = Runnable { syncCalendarNow() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Background calendar sync every 15 minutes, plus
        // one sync now. Both quietly do nothing until
        // calendar permission is allowed in Settings.
        CalendarSyncWorker.schedule(this)
        // Always on background sync. Starts the quiet
        // watcher service and the exact alarm wake chain
        // unless Augi turned it off in Settings.
        SyncWatcher.start(this)
        syncCalendarNow()
        watchCalendarChanges()
        // Alarm Review button opens the app straight to Tasks.
        val startScreen = if (
            intent.getStringExtra(AlarmScheduler.EXTRA_OPEN_SCREEN) == AlarmScheduler.OPEN_TASKS
        ) {
            KyutScreen.Tasks
        } else {
            KyutScreen.Home
        }
        setContent {
            KyutReminderTheme {
                KyutApp(startScreen = startScreen)
            }
        }
    }

    // Coming back to the app is a good sync moment, like
    // after kyut added a task while I was on Wi-Fi.
    override fun onResume() {
        super.onResume()
        syncCalendarNow()
        // Permission may have just been allowed in Settings,
        // so try watching the calendar again.
        watchCalendarChanges()
    }

    override fun onDestroy() {
        calendarHandler.removeCallbacks(debouncedSync)
        calendarObserver?.let { observer ->
            try {
                contentResolver.unregisterContentObserver(observer)
            } catch (e: Exception) {
                // Already unregistered. Nothing to do.
            }
        }
        calendarObserver = null
        super.onDestroy()
    }

    // Registers the calendar watcher once. Safe to call
    // again, it does nothing if already watching.
    private fun watchCalendarChanges() {
        if (calendarObserver != null) return
        val observer = object : ContentObserver(calendarHandler) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                calendarHandler.removeCallbacks(debouncedSync)
                calendarHandler.postDelayed(debouncedSync, 2000L)
            }
        }
        try {
            contentResolver.registerContentObserver(
                CalendarContract.Events.CONTENT_URI,
                true,
                observer
            )
            calendarObserver = observer
        } catch (e: Exception) {
            // No calendar permission yet. Sync on open and
            // the background job still cover it, and this
            // is tried again on the next resume.
        }
    }

    private fun syncCalendarNow() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                CalendarSync.sync(this@MainActivity)
            } catch (e: Exception) {
                // Sync problems must never crash the app.
            }
        }
    }

    // If the app is already open and the alarm sends me here,
    // restart with the new intent so Tasks opens.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }
}

// Main screen holder. It switches between the 5 screens and the alarm.
// No navigation library yet, simple state is enough for now.
// Reminders come from the local database as a Flow, so every
// screen updates by itself when data changes.
@Composable
fun KyutApp(startScreen: KyutScreen = KyutScreen.Home) {
    val context = LocalContext.current
    val repository = remember { ReminderRepository(context) }
    val scope = rememberCoroutineScope()
    val reminders by repository.reminders.collectAsState(initial = emptyList())

    var screen by remember { mutableStateOf(startScreen) }
    var toast by remember { mutableStateOf<String?>(null) }

    // First run adds the starter reminders and arms them.
    LaunchedEffect(Unit) {
        launch(Dispatchers.IO) { repository.ensureSeeded() }
    }

    // Toast hides itself after a few seconds.
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2600L)
            toast = null
        }
    }

    // Alarm preview takes the whole screen, no bottom nav.
    if (screen == KyutScreen.Alarm) {
        AlarmScreen(onBack = { screen = KyutScreen.Home })
        return
    }

    MeshBackground {
        Box(Modifier.fillMaxSize()) {
            when (screen) {
                KyutScreen.Home -> HomeScreen(
                    reminders = reminders,
                    onProfileClick = { screen = KyutScreen.Settings }
                )
                KyutScreen.Calendar -> CalendarScreen(
                    reminders = reminders,
                    onProfileClick = { screen = KyutScreen.Settings }
                )
                KyutScreen.Add -> AddScreen(
                    onSave = { reminder: Reminder ->
                        scope.launch(Dispatchers.IO) { repository.add(reminder) }
                        toast = "Saved, sir. Reminder is set on this phone. It works even offline."
                        screen = KyutScreen.Tasks
                    },
                    showToast = { toast = it }
                )
                KyutScreen.Tasks -> TasksScreen(
                    reminders = reminders,
                    onToggleDone = { reminder ->
                        scope.launch(Dispatchers.IO) {
                            repository.setDone(reminder, !reminder.done)
                        }
                    },
                    onRemove = { reminder ->
                        scope.launch(Dispatchers.IO) { repository.remove(reminder) }
                    },
                    onUndoRemove = { reminder ->
                        scope.launch(Dispatchers.IO) { repository.restore(reminder) }
                    },
                    showToast = { toast = it }
                )
                KyutScreen.Settings -> SettingsScreen(
                    showToast = { toast = it }
                )
                KyutScreen.Alarm -> Unit
            }

            // Toast drops from the top, not the bottom. Easier to notice.
            TopToast(
                message = toast,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            // Bottom nav stays fixed while the screen content scrolls under it.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 0.dp)
            ) {
                KyutBottomNav(current = screen, onSelect = { screen = it })
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun KyutAppPreview() {
    KyutReminderTheme {
        KyutApp()
    }
}
