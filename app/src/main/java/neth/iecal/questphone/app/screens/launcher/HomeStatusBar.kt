package neth.iecal.questphone.app.screens.launcher

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nethical.questphone.data.UserInfo
import java.time.LocalDate
import java.time.temporal.IsoFields

/**
 * Compact adaptive status strip shown above the side panel icons on HomeScreen.
 * Shows boss status, rival status, and today's score at a glance.
 */
@Composable
fun HomeStatusBar(
    userInfo: UserInfo,
    onTapScore: () -> Unit,
    onTapBoss: () -> Unit,
    onTapRival: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val score = userInfo.lastProductivityScore
    val grade = when {
        score >= 90 -> "S"
        score >= 80 -> "A"
        score >= 65 -> "B"
        score >= 50 -> "C"
        score >= 35 -> "D"
        else -> "-"
    }
    val gradeColor = when (grade) {
        "S", "A" -> cs.primary
        "B", "C" -> cs.secondary
        "D" -> cs.error
        else -> cs.onSurfaceVariant
    }

    val weekNum = LocalDate.now().get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
    val year = LocalDate.now().get(IsoFields.WEEK_BASED_YEAR)
    val thisWeek = "$year-W$weekNum"
    val bossDefeated = userInfo.lastBossBattleWeek == thisWeek
    val rivalWinning = userInfo.rivalStreak > userInfo.streak.currentStreak

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerHigh.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(gradeColor.copy(alpha = 0.14f))
                    .clickable(onClick = onTapScore)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(grade, fontSize = 11.sp, fontWeight = FontWeight.Black, color = gradeColor)
                Text("$score", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = gradeColor)
            }

            val bossColor = if (bossDefeated) cs.primary else cs.error
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(bossColor.copy(alpha = 0.14f))
                    .clickable(onClick = onTapBoss)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("BOSS", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = bossColor)
                Text(
                    text = if (bossDefeated) "OK" else "!",
                    fontSize = 10.sp,
                    color = bossColor,
                    fontWeight = FontWeight.Bold
                )
            }

            val rivalColor = if (!rivalWinning) cs.primary else cs.error
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(rivalColor.copy(alpha = 0.14f))
                    .clickable(onClick = onTapRival)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("VS", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = rivalColor)
                Text(
                    text = if (!rivalWinning) "W" else "L",
                    fontSize = 10.sp,
                    color = rivalColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
