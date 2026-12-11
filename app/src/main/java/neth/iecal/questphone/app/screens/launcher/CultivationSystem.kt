package neth.iecal.questphone.app.screens.launcher

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nethical.questphone.data.xpToLevelUp

// --- Cultivation Realms (20 total, 9 sub-levels each = 180 cultivation levels) ---

data class CultivationRealm(
    val name: String,
    val color: Color,
    val glowColor: Color,
    val emoji: String,
    val flavorText: String
)

val CULTIVATION_REALMS = listOf(
    CultivationRealm("Mortal Body", Color(0xFF78909C), Color(0xFF546E7A), "I", "The path begins with a single breath."),
    CultivationRealm("Qi Condensation", Color(0xFF26A69A), Color(0xFF00897B), "II", "Qi gathers within the dantian."),
    CultivationRealm("Foundation Building", Color(0xFF4CAF50), Color(0xFF388E3C), "III", "The foundation is laid in silence."),
    CultivationRealm("Core Formation", Color(0xFF2196F3), Color(0xFF1976D2), "IV", "A golden core pulses with life."),
    CultivationRealm("Nascent Soul", Color(0xFF9C27B0), Color(0xFF7B1FA2), "V", "The soul awakens beyond the flesh."),
    CultivationRealm("Soul Transformation", Color(0xFFFF5722), Color(0xFFE64A19), "VI", "The self is reforged in heavenly fire."),
    CultivationRealm("Void Refinement", Color(0xFF0288D1), Color(0xFF0277BD), "VII", "Void and self become one."),
    CultivationRealm("Body Integration", Color(0xFF2E7D32), Color(0xFF1B5E20), "VIII", "Heaven and body are no longer separate."),
    CultivationRealm("Mahayana", Color(0xFFF57C00), Color(0xFFE65100), "IX", "One step from transcendence."),
    CultivationRealm("Tribulation Crossing", Color(0xFFD32F2F), Color(0xFFC62828), "X", "Face the heavenly tribulation without fear."),
    CultivationRealm("True Immortal", Color(0xFFF9A825), Color(0xFFF57F17), "XI", "Mortality is shed like an old robe."),
    CultivationRealm("Earth Immortal", Color(0xFF795548), Color(0xFF5D4037), "XII", "The earth trembles at your step."),
    CultivationRealm("Heaven Immortal", Color(0xFF1565C0), Color(0xFF0D47A1), "XIII", "Stars bow before your presence."),
    CultivationRealm("Profound Immortal", Color(0xFF7B1FA2), Color(0xFF6A1B9A), "XIV", "Mysteries unravel at your gaze."),
    CultivationRealm("Golden Immortal", Color(0xFFEF6C00), Color(0xFFE65100), "XV", "Gold flows through your meridians."),
    CultivationRealm("Taiyi Golden Immortal", Color(0xFFFF8F00), Color(0xFFFF6F00), "XVI", "One of the ten thousand chosen."),
    CultivationRealm("Daluo Golden Immortal", Color(0xFF00838F), Color(0xFF006064), "XVII", "Beyond the cycle of reincarnation."),
    CultivationRealm("Quasi-Saint", Color(0xFF6A1B9A), Color(0xFF4A148C), "XVIII", "The Dao whispers your name."),
    CultivationRealm("Saint", Color(0xFFC2185B), Color(0xFF880E4F), "XIX", "A Saint walks where gods once feared."),
    CultivationRealm("Dao Ancestor", Color(0xFF455A64), Color(0xFF263238), "XX", "The Dao itself. Boundless. Eternal.")
)

val SUB_LEVEL_NAMES = listOf(
    "1", "2", "3",
    "4", "5", "6",
    "7", "8", "9 - Peak"
)

data class CultivationInfo(
    val realm: CultivationRealm,
    val realmIndex: Int,
    val subLevel: Int,
    val subLevelName: String,
    val nextBreakthrough: String,
    val isMaxRealm: Boolean,
    val xpIntoLevel: Int,
    val xpNeeded: Int
)

fun getCultivationInfo(level: Int, currentXp: Int, xpNeeded: Int): CultivationInfo {
    val zeroLevel = (level - 1).coerceAtLeast(0)
    val realmIndex = (zeroLevel / 9).coerceAtMost(CULTIVATION_REALMS.size - 1)
    val subLevel = (zeroLevel % 9) + 1
    val realm = CULTIVATION_REALMS[realmIndex]
    val isMaxRealm = realmIndex >= CULTIVATION_REALMS.size - 1 && subLevel == 9
    val nextRealm = if (realmIndex + 1 < CULTIVATION_REALMS.size) CULTIVATION_REALMS[realmIndex + 1].name else "The Dao"
    val nextBreakthrough = if (subLevel < 9) {
        "${realm.name} ${SUB_LEVEL_NAMES[subLevel]}"
    } else {
        if (!isMaxRealm) "Breakthrough to $nextRealm" else "The Dao - Peak of Existence"
    }
    return CultivationInfo(
        realm = realm,
        realmIndex = realmIndex,
        subLevel = subLevel,
        subLevelName = "${realm.name} - ${SUB_LEVEL_NAMES[subLevel - 1]}",
        nextBreakthrough = nextBreakthrough,
        isMaxRealm = isMaxRealm,
        xpIntoLevel = currentXp,
        xpNeeded = xpNeeded
    )
}

@Composable
fun CultivationCard(
    level: Int,
    currentXp: Int,
    streak: Int,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val xpNeeded = xpToLevelUp(level)
    val info = getCultivationInfo(level, currentXp, xpNeeded)
    val progress = if (xpNeeded > 0) (currentXp.toFloat() / xpNeeded).coerceIn(0f, 1f) else 1f
    val animProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(800),
        label = "xp_progress"
    )
    val accent = cs.primary

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = info.realm.emoji,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = accent
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = info.realm.name.uppercase(),
                            fontSize = 11.sp,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = "Stage ${SUB_LEVEL_NAMES[info.subLevel - 1]}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(cs.tertiaryContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${streak}d streak",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = cs.onTertiaryContainer
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Cultivation Qi",
                        fontSize = 11.sp,
                        color = cs.onSurfaceVariant
                    )
                    Text(
                        text = "$currentXp / $xpNeeded XP",
                        fontSize = 11.sp,
                        color = accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                LinearProgressIndicator(
                    progress = { animProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = accent,
                    trackColor = cs.surfaceContainerHighest,
                    strokeCap = StrokeCap.Round
                )
            }

            Text(
                text = "Next: ${info.nextBreakthrough}",
                fontSize = 11.sp,
                color = cs.onSurfaceVariant
            )
        }
    }
}
