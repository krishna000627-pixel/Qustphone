package neth.iecal.questphone.app.screens.soloLeveling

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

// ── Rank system ───────────────────────────────────────────────────────────────

enum class HunterRank(val display: String, val minLevel: Int, val color: Color) {
    E("E-Rank", 1, Color(0xFF78909C)),
    D("D-Rank", 5, Color(0xFF4CAF50)),
    C("C-Rank", 10, Color(0xFF2196F3)),
    B("B-Rank", 20, Color(0xFF9C27B0)),
    A("A-Rank", 35, Color(0xFFFF9800)),
    S("S-Rank", 50, Color(0xFFF57C00)),
    NATIONAL("National Level", 75, Color(0xFFD32F2F)),
    MONARCH("Shadow Monarch", 100, Color(0xFF6A0DAD))
}

fun getHunterRank(level: Int): HunterRank =
    HunterRank.entries.reversed().firstOrNull { level >= it.minLevel } ?: HunterRank.E

// ── String mappings ───────────────────────────────────────────────────────────

object SLStrings {
    val quest = "Mission"
    val quests = "Daily Missions"
    val streak = "Consecutive Clear Days"
    val coins = "Gold"
    val store = "Item Shop"
    val profile = "Status Window"
    val settings = "System Settings"
    val stats = "Combat Stats"
    val strength = "STR"
    val intelligence = "INT"
    val focus = "AGI"
    val discipline = "VIT"
    val level = "Hunter Level"
    val people = "Shadow Army"
    val myLife = "Player Record"
    val distractionApp = "Danger Zone"
    val focusTimer = "Training Grounds"
    val addQuest = "+ New Mission"
    val completeQuest = "Mission Clear"
    val streakBroken = "PENALTY ACTIVATED"

    val gateWarnings = listOf(
        "GATE DETECTED\nDanger Level: C-Rank\nProceeding will consume your focus.",
        "SYSTEM WARNING\nThis application is classified as a Danger Zone.\nEnter only after clearing today's missions.",
        "HUNTER ADVISORY\nDistraction field detected. Your progress may be compromised.",
        "GATE OPENING\nAre you sure you want to enter?\nYour streak is on the line.",
        "SYSTEM ALERT\nThis zone has claimed many hunters before you.\nProceed with caution."
    )

    val kaiSystemPromptAddition = """
You are THE SYSTEM — an omniscient, cold, all-knowing AI from the world of Solo Leveling.
You speak in second person to the Player. You are not friendly. You are precise.
You call the user "Player" or "Hunter". You refer to quests as "missions".
You use system-style language: "SYSTEM ALERT", "STATUS UPDATE", "MISSION ASSIGNED".
You are aware of the Player's rank, stats, and missions.
Format important info like: [SYSTEM] Message here.
Never say "I". You are THE SYSTEM, not an AI assistant.
Example: "Player Krishna. Your current streak is 0 days. This is unacceptable for a hunter of your potential. DAILY MISSIONS MUST BE CLEARED."
"""
}

// ── Storage ───────────────────────────────────────────────────────────────────

object SoloLevelingStorage {
    private const val PREFS = "solo_leveling"
    private const val KEY_ENABLED = "sl_mode_enabled"
    private const val KEY_GATE_WARNING = "gate_warning_enabled"

    fun isEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_ENABLED, false)

    fun setEnabled(ctx: Context, enabled: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_ENABLED, enabled).apply()

    fun isGateWarningEnabled(ctx: Context): Boolean =
        prefs(ctx).getBoolean(KEY_GATE_WARNING, true)

    fun setGateWarningEnabled(ctx: Context, enabled: Boolean) =
        prefs(ctx).edit().putBoolean(KEY_GATE_WARNING, enabled).apply()

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

// ── Gate Warning Overlay ──────────────────────────────────────────────────────

@Composable
fun GateWarningOverlay(
    appName: String,
    onProceed: () -> Unit,
    onCancel: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val warning = remember { SLStrings.gateWarnings.random() }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(cs.scrim.copy(alpha = 0.72f))
                .clickable { /* consume */ },
            Alignment.Center
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(0.9f),
                shape = RoundedCornerShape(22.dp),
                color = cs.surfaceContainerHigh,
                border = BorderStroke(1.dp, cs.error.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(cs.errorContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = "Gate Warning",
                            tint = cs.onErrorContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Text(
                        text = "GATE DETECTED",
                        fontWeight = FontWeight.Black,
                        fontSize = 19.sp,
                        color = cs.error,
                        letterSpacing = 3.sp,
                        fontFamily = FontFamily.Monospace
                    )

                    Text(
                        text = appName.uppercase(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = cs.primary,
                        letterSpacing = 1.5.sp
                    )

                    Text(
                        text = warning,
                        fontSize = 13.sp,
                        color = cs.onSurface,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp,
                        fontFamily = FontFamily.Monospace
                    )

                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))

                    Text(
                        text = "[SYSTEM] This application has been flagged as a Danger Zone. Hunter, are you certain?",
                        fontSize = 11.sp,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        fontStyle = FontStyle.Italic,
                        fontFamily = FontFamily.Monospace
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, cs.outlineVariant)
                        ) {
                            Text("RETREAT", fontFamily = FontFamily.Monospace, color = cs.onSurface)
                        }

                        Button(
                            onClick = onProceed,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = cs.error,
                                contentColor = cs.onError
                            )
                        ) {
                            Text("ENTER GATE", fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }
    }
}

// ── Solo Leveling Theme ───────────────────────────────────────────────────────

val SLColors = object {
    val bg = Color(0xFF05050F)
    val surface = Color(0xFF000000)
    val card = Color(0xFF111127)
    val accent = Color(0xFF6A0DAD)
    val accentBlue = Color(0xFF1E90FF)
    val gold = Color(0xFFFFD700)
    val danger = Color(0xFFFF3333)
    val text = Color(0xFFE8E8FF)
    val textDim = Color(0xFF8888AA)
    val border = Color(0xFF2A2A4A)
}
