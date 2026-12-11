package neth.iecal.questphone.app.screens.quest

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val QUEST_CATEGORIES = listOf(
    "Study"    to 0xFF2196F3L,
    "Health"   to 0xFF4CAF50L,
    "Personal" to 0xFFFF9800L,
    "Work"     to 0xFF9C27B0L,
    "Other"    to 0xFF607D8BL,
)

@Composable
fun QuestCategoryBadge(
    category: String,
    colorArgb: Long,
    modifier: Modifier = Modifier
) {
    if (category.isBlank()) return
    val accent = Color(colorArgb)
    Row(
        modifier = modifier
            .background(accent.copy(alpha = 0.16f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(accent, RoundedCornerShape(50))
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = category,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
fun QuestStreakBadge(streak: Int, modifier: Modifier = Modifier) {
    if (streak <= 0) return
    val cs = MaterialTheme.colorScheme
    val bg = if (streak >= 7) cs.primaryContainer else cs.secondaryContainer
    val fg = if (streak >= 7) cs.onPrimaryContainer else cs.onSecondaryContainer
    Box(
        modifier = modifier
            .background(bg, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = "${streak}d",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
fun OverdueBadge(modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .background(cs.errorContainer, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = "Overdue",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = cs.onErrorContainer
        )
    }
}
