package com.augi.kyutreminder

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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
import kotlinx.coroutines.delay

// Entry point of the app. Like index.html in my web projects.
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KyutReminderTheme {
                KyutApp()
            }
        }
    }
}

// Main screen holder. It switches between the 5 screens and the alarm.
// No navigation library yet, simple state is enough for now.
@Composable
fun KyutApp() {
    var screen by remember { mutableStateOf(KyutScreen.Home) }
    var toast by remember { mutableStateOf<String?>(null) }

    // Toast hides itself after a few seconds.
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2600L)
            toast = null
        }
    }

    // Alarm takes the whole screen, no bottom nav while it rings.
    if (screen == KyutScreen.Alarm) {
        AlarmScreen(onBack = { screen = KyutScreen.Home })
        return
    }

    MeshBackground {
        Box(Modifier.fillMaxSize()) {
            when (screen) {
                KyutScreen.Home -> HomeScreen(onBellClick = { screen = KyutScreen.Alarm })
                KyutScreen.Calendar -> CalendarScreen(
                    onSyncClick = { toast = "Kyut syncs this calendar while you are on Wi-Fi." }
                )
                KyutScreen.Add -> AddScreen(
                    onSave = { toast = "Saved, sir. Alarm armed on this phone. It fires even offline." }
                )
                KyutScreen.Tasks -> TasksScreen(showToast = { toast = it })
                KyutScreen.Settings -> SettingsScreen(
                    showToast = { toast = it },
                    onTestAlarm = { screen = KyutScreen.Alarm }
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
