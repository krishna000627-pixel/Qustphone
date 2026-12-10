package neth.iecal.questphone.app.screens.etc

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import neth.iecal.questphone.core.youtube.YouTubeAllowanceManager

@Composable
fun YouTubeAllowanceCard(
    studyPackages: Set<String>,
    ratio: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val state = remember(studyPackages, ratio) {
        YouTubeAllowanceManager.getState(context, studyPackages, ratio)
    }

    val fraction = if (state.earnedMinutes > 0)
        (state.remainingMinutes.toFloat() / state.earnedMinutes.toFloat()).coerceIn(0f, 1f)
    else 0f

    val barColor = when {
        fraction > 0.5f -> Color(0xFF4CAF50)
        fraction > 0.2f -> Color(0xFFFF9800)
        else -> colors.error
    }

    SettingsSectionCard(
        modifier = modifier,
        accentBorder = barColor.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "YouTube Allowance",
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface
            )
            SettingsBadge(text = "${state.remainingMinutes}m left", color = barColor)
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = barColor,
            trackColor = colors.surfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Earned: ${state.earnedMinutes}m",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
            Text(
                text = "Used: ${state.usedMinutes}m",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
        Text(
            text = "Study ${(1f / ratio).toInt()}h to earn 1h YouTube",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant
        )
    }
}
