package neth.iecal.questphone.app.screens.etc

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private enum class PomodoroCardPhase { FOCUS, SHORT_BREAK, LONG_BREAK }

@Composable
fun PomodoroCard() {
    val cs = MaterialTheme.colorScheme
    val focusMins = 25
    val shortBreak = 5
    val longBreak = 15
    val cyclesBeforeLong = 4

    var phase by remember { mutableStateOf(PomodoroCardPhase.FOCUS) }
    var cycleCount by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }
    var totalSecs by remember { mutableIntStateOf(focusMins * 60) }
    var secsLeft by remember { mutableIntStateOf(focusMins * 60) }

    val phaseColor = when (phase) {
        PomodoroCardPhase.FOCUS -> cs.primary
        PomodoroCardPhase.SHORT_BREAK -> cs.secondary
        PomodoroCardPhase.LONG_BREAK -> cs.tertiary
    }
    val phaseLabel = when (phase) {
        PomodoroCardPhase.FOCUS -> "FOCUS"
        PomodoroCardPhase.SHORT_BREAK -> "SHORT BREAK"
        PomodoroCardPhase.LONG_BREAK -> "LONG BREAK"
    }

    fun nextPhase() {
        if (phase == PomodoroCardPhase.FOCUS) {
            cycleCount++
            if (cycleCount % cyclesBeforeLong == 0) {
                phase = PomodoroCardPhase.LONG_BREAK
                totalSecs = longBreak * 60
            } else {
                phase = PomodoroCardPhase.SHORT_BREAK
                totalSecs = shortBreak * 60
            }
        } else {
            phase = PomodoroCardPhase.FOCUS
            totalSecs = focusMins * 60
        }
        secsLeft = totalSecs
        running = false
    }

    LaunchedEffect(running, secsLeft) {
        if (running && secsLeft > 0) {
            delay(1000)
            secsLeft--
        } else if (running && secsLeft == 0) {
            nextPhase()
        }
    }

    val progress = if (totalSecs > 0) secsLeft.toFloat() / totalSecs else 0f
    val animProgress by animateFloatAsState(progress, tween(900, easing = LinearEasing), label = "p")
    val timeStr = "%02d:%02d".format(secsLeft / 60, secsLeft % 60)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, phaseColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SettingsBadge(
                text = phaseLabel,
                containerColor = phaseColor.copy(alpha = 0.14f),
                contentColor = phaseColor
            )

            Box(
                modifier = Modifier
                    .size(128.dp)
                    .clip(CircleShape)
                    .background(phaseColor.copy(alpha = 0.08f))
                    .border(2.dp, phaseColor.copy(alpha = 0.65f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = timeStr,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        color = cs.onSurface
                    )
                    Text(
                        text = "Cycle ${cycleCount + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }

            LinearProgressIndicator(
                progress = { animProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = phaseColor,
                trackColor = cs.surfaceContainerHighest,
                strokeCap = StrokeCap.Round
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { running = !running },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 10.dp)
                ) {
                    Text(if (running) "Pause" else "Start", fontWeight = FontWeight.SemiBold)
                }
                FilledTonalButton(
                    onClick = {
                        running = false
                        secsLeft = totalSecs
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 10.dp)
                ) {
                    Text("Reset")
                }
                OutlinedButton(
                    onClick = { nextPhase() },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 10.dp)
                ) {
                    Text("Skip")
                }
            }

            Text(
                text = "25 min focus · 5 min break · long break every $cyclesBeforeLong cycles",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant
            )
        }
    }
}
