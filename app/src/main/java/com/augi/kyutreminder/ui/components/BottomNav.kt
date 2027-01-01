package com.augi.kyutreminder.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.augi.kyutreminder.ui.theme.CoralPink
import com.augi.kyutreminder.ui.theme.Ink
import com.augi.kyutreminder.ui.theme.MutedInk

// All screens of the app. Alarm is separate, it has no nav.
enum class KyutScreen { Home, Calendar, Add, Tasks, Settings, Alarm }

// Bottom nav with icons only, no text labels.
// Add button is in the center and raised, it is the main action.
// The outer box is taller than the pill so the raised circle
// is never cut off by the pill shape.
@Composable
fun KyutBottomNav(current: KyutScreen, onSelect: (KyutScreen) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 16.dp)
            .height(96.dp)
    ) {
        // The pill itself. Frosted but solid, so scrolling
        // content under it stays hidden.
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(76.dp)
                .frostedNav()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavIcon(Icons.Outlined.Home, "Home", current == KyutScreen.Home) { onSelect(KyutScreen.Home) }
            NavIcon(Icons.Outlined.CalendarMonth, "Calendar", current == KyutScreen.Calendar) { onSelect(KyutScreen.Calendar) }
            // Empty slot in the middle. The real Add circle is
            // drawn on top of the pill below, outside its clip.
            Box(Modifier.size(62.dp))
            NavIcon(Icons.Outlined.Checklist, "Tasks", current == KyutScreen.Tasks) { onSelect(KyutScreen.Tasks) }
            NavIcon(Icons.Outlined.Person, "Settings", current == KyutScreen.Settings) { onSelect(KyutScreen.Settings) }
        }
        // Raised Add circle. Sits just above the pill, full
        // circle visible. The top padding lowers it a little
        // so it does not float too high above the nav.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 10.dp)
                .size(62.dp)
                .shadow(16.dp, CircleShape, ambientColor = CoralPink.copy(alpha = 0.45f), spotColor = CoralPink.copy(alpha = 0.45f))
                .clip(CircleShape)
                .background(CoralPink)
                .clickable { onSelect(KyutScreen.Add) },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Add, contentDescription = "Add", tint = Color.White, modifier = Modifier.size(30.dp))
        }
    }
}

// One nav icon. Selected one gets a white circle behind it,
// centered on the icon so both line up.
@Composable
private fun NavIcon(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(if (selected) Color.White else Color.Transparent)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) Ink else MutedInk, modifier = Modifier.size(26.dp))
    }
}
