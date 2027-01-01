package com.augi.kyutreminder.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.augi.kyutreminder.ui.theme.CoralPink
import com.augi.kyutreminder.ui.theme.FaintInk
import com.augi.kyutreminder.ui.theme.Ink
import com.augi.kyutreminder.ui.theme.MutedInk
import com.augi.kyutreminder.ui.theme.SoftPink

// Shared header for every screen. Screens keep this outside the
// scrolling list so it stays sticky on top.
@Composable
fun ScreenHeader(
    eyebrow: String,
    title: String,
    showMascot: Boolean = false,
    onProfileClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 22.dp, end = 22.dp, top = 25.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (showMascot) KyutMascot()
        Column(Modifier.weight(1f)) {
            Text(eyebrow, color = FaintInk, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(title, color = Ink, style = MaterialTheme.typography.titleLarge)
        }
        if (onProfileClick != null) {
            ProfileAvatar(onClick = onProfileClick)
        }
    }
}

// My profile avatar in the header. Coral circle with my
// initial. Tapping it opens Settings.
@Composable
fun ProfileAvatar(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(50.dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(listOf(CoralPink, SoftPink))
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            "A",
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

// Small title above a group of cards, like Upcoming or Alarm sound.
@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        color = Ink,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 24.dp, end = 22.dp, top = 22.dp, bottom = 14.dp)
    )
}

// Pop up message that slides down from the top of the screen.
@Composable
fun TopToast(message: String?, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 22.dp, end = 22.dp, top = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Ink.copy(alpha = 0.94f))
                .padding(horizontal = 18.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFFF8FAB)))
            Text(message.orEmpty(), color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

// Green dot plus label. Means the reminder alarm is armed on the phone.
@Composable
fun ArmedStatus(label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF12B76A)))
        Text(label, color = Color(0xFF027A48), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun MutedText(text: String) {
    Text(text, color = MutedInk, style = MaterialTheme.typography.bodyMedium)
}

// Empty space at the end of lists so the last card is not
// hidden behind the bottom nav.
@Composable
fun BottomSpacer() {
    Spacer(Modifier.height(124.dp))
}
