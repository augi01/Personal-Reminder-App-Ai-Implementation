package com.augi.kyutreminder.ui.alarm

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.augi.kyutreminder.ui.components.KyutMascot
import com.augi.kyutreminder.ui.components.TopToast
import kotlinx.coroutines.delay

// One alarm design per category, same layout, different
// accent system, so I know what kind of alarm it is at a
// glance: school deep red, personal coral pink, government
// amber, company lavender.
private data class AlarmTheme(
    val eyebrow: String,
    val icon: ImageVector,
    val background: List<Color>,
    val accent: Color,
    val buttonText: Color,
    val softText: Color
)

private fun alarmTheme(category: String): AlarmTheme {
    return when (category) {
        "School" -> AlarmTheme(
            eyebrow = "SCHOOL",
            icon = Icons.Outlined.Book,
            background = listOf(Color(0xFFC81E3A), Color(0xFF8F1230), Color(0xFF4C0519)),
            accent = Color(0xFFE11D48),
            buttonText = Color(0xFF9F1239),
            softText = Color(0xFFFECDD3)
        )
        "Government" -> AlarmTheme(
            eyebrow = "GOVERNMENT",
            icon = Icons.Outlined.AccountBalance,
            background = listOf(Color(0xFFF59E0B), Color(0xFFD97706), Color(0xFF78350F)),
            accent = Color(0xFFB45309),
            buttonText = Color(0xFF92400E),
            softText = Color(0xFFFEF3C7)
        )
        "Company" -> AlarmTheme(
            eyebrow = "COMPANY",
            icon = Icons.Outlined.MailOutline,
            background = listOf(Color(0xFF7C6CF0), Color(0xFF5B4BC4), Color(0xFF2E1065)),
            accent = Color(0xFF7C6CF0),
            buttonText = Color(0xFF5B21B6),
            softText = Color(0xFFDDD6FE)
        )
        // Personal, and anything unknown, gets coral pink.
        else -> AlarmTheme(
            eyebrow = "PERSONAL",
            icon = Icons.Outlined.FavoriteBorder,
            background = listOf(Color(0xFFFF8FAB), Color(0xFFFF4D7E), Color(0xFF7C2D4E)),
            accent = Color(0xFFFF4D7E),
            buttonText = Color(0xFFC2184F),
            softText = Color(0xFFFFE4EC)
        )
    }
}

// Full screen alarm. This same screen is used by the real
// alarm activity, so what I preview in the app is what
// rings on the lock screen.
@Composable
fun AlarmScreen(
    onBack: () -> Unit,
    title: String = "CC 6 task due tomorrow",
    detail: String = "I prepared the draft in its side chat. Please review it today so tomorrow is only for submitting.",
    deadlineLabel: String = "Tomorrow\n11:59 PM",
    estimateLabel: String = "About\n2 hours",
    soundLabel: String = "Alarm ringing. Volume rising.",
    snoozeLabel: String = "Snooze 1 hour",
    backLabel: String = "Back to app",
    category: String = "School",
    onReview: (() -> Unit)? = null,
    onSnooze: (() -> Unit)? = null
) {
    var message by remember { mutableStateOf<String?>(null) }
    val theme = alarmTheme(category)

    // Toast hides itself after a few seconds, same as the main app.
    LaunchedEffect(message) {
        if (message != null) {
            delay(3000L)
            message = null
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(theme.background))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 22.dp, end = 22.dp, top = 25.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            KyutMascot(tileSize = 104.dp)
            Spacer(Modifier.height(22.dp))
            // Category pill: icon tile plus eyebrow, in the
            // accent color of this alarm type.
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.20f))
                    .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(theme.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        theme.icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Text(
                    theme.eyebrow + " · A REMINDER FOR YOU, SIR",
                    color = theme.softText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                title,
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Text(
                detail,
                color = theme.softText,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            Text(
                soundLabel,
                color = theme.softText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            // Deadline and estimated work, so I know how urgent it is.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FactCard("DEADLINE", deadlineLabel, theme, Modifier.weight(1f))
                FactCard("ESTIMATED WORK", estimateLabel, theme, Modifier.weight(1f))
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    message = "Sound stopped. Opening the side chat draft, sir."
                    onReview?.invoke()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = theme.buttonText
                )
            ) {
                Text("Review it now", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    message = "Snoozed, sir. I will remind you again."
                    onSnooze?.invoke()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                shape = RoundedCornerShape(22.dp)
            ) {
                Text(snoozeLabel, color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                shape = RoundedCornerShape(22.dp)
            ) {
                Text(backLabel, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        // Pop up message slides down from the top, not a card
        // stuck at the bottom of the alarm screen.
        TopToast(
            message = message,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

// Small glass card for deadline and estimate facts.
@Composable
private fun FactCard(label: String, value: String, theme: AlarmTheme, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White.copy(alpha = 0.20f))
            .border(1.dp, theme.softText.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
            .padding(18.dp)
    ) {
        Text(label, color = theme.softText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(value, color = Color.White, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
    }
}
