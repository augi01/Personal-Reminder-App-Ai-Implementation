package com.augi.kyutreminder.ui.home

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.augi.kyutreminder.data.ReminderItem
import com.augi.kyutreminder.data.SampleData
import com.augi.kyutreminder.ui.components.AnalogClock
import com.augi.kyutreminder.ui.components.ArmedStatus
import com.augi.kyutreminder.ui.components.BottomSpacer
import com.augi.kyutreminder.ui.components.MutedText
import com.augi.kyutreminder.ui.components.ScreenHeader
import com.augi.kyutreminder.ui.components.SectionTitle
import com.augi.kyutreminder.ui.components.glassCard
import com.augi.kyutreminder.ui.theme.CoralPink
import com.augi.kyutreminder.ui.theme.Ink

// Home screen. Clock card on top, then upcoming reminders.
@Composable
fun HomeScreen(onBellClick: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        // Header is outside the LazyColumn so it stays sticky.
        ScreenHeader("Good day, sir", "Kyut Reminder", showMascot = true, onBellClick = onBellClick)
        LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
            item {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 22.dp)
                        .fillMaxWidth()
                        .glassCard(32.dp)
                        .padding(horizontal = 22.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .size(170.dp)
                            .glassCard(999.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AnalogClock()
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Next: Monthsary with Ms. Ganda",
                        color = Ink,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    MutedText("Today, all day. Offline alarm armed.")
                }
                SectionTitle("Upcoming")
            }
            // Upcoming reminders. No on and off switches here,
            // reminders stay armed until I mark them done.
            items(SampleData.upcoming) { item ->
                UpcomingRow(item)
                Spacer(Modifier.height(14.dp))
            }
            item { BottomSpacer() }
        }
    }
}

// One upcoming reminder card with icon, title, and armed status.
@Composable
private fun UpcomingRow(item: ReminderItem) {
    val icon: ImageVector = when (item.id) {
        1 -> Icons.Outlined.FavoriteBorder
        2 -> Icons.Outlined.Book
        else -> Icons.Outlined.MailOutline
    }
    Row(
        modifier = Modifier
            .padding(horizontal = 22.dp)
            .fillMaxWidth()
            .glassCard(26.dp)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(item.color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = item.color, modifier = Modifier.size(27.dp))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.title, color = Ink, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                if (item.tag != null) {
                    Text(
                        item.tag,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(CoralPink)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            MutedText(item.detail)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(item.whenLabel, color = Ink, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(5.dp))
            ArmedStatus(item.statusLabel)
        }
    }
}
