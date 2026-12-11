package neth.iecal.questphone.core.focus

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import neth.iecal.questphone.MainActivity
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.app.theme.LauncherTheme
import neth.iecal.questphone.app.theme.customThemes.PitchBlackTheme
import neth.iecal.questphone.core.rules.UnifiedRulesStore
import neth.iecal.questphone.core.sync.AutoMirrorEngine

/**
 * Full-screen Focus overlay shown when a non-study app is opened during Focus Mode.
 * Displays live Focus countdown, lets you jump straight to the Focus/Pomodoro screen
 * (never looping back into the blocked app), and offers a Leave Focus button during
 * Test Focus or non-strict Focus sessions.
 */
class BacklogWallActivity : ComponentActivity() {

    private fun openQuestPhone(route: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_OPEN_ROUTE, route)
        }
        runCatching { startActivity(intent) }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        onBackPressedDispatcher.addCallback(this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    openQuestPhone(RootRoute.FocusTimer.route)
                }
            }
        )

        setContent {
            var secsLeft by remember { mutableIntStateOf(5) }
            var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

            val focusUntil = UnifiedRulesStore.sharedFocusUntil(this)
            val focusTitle = UnifiedRulesStore.sharedFocusTitle(this)
            val focusStrict = UnifiedRulesStore.sharedFocusStrict(this)
            val remainingMs = (focusUntil - nowMs).coerceAtLeast(0L)
            val isTimedFocus = remainingMs > 0L
            val isTestFocus = focusTitle.contains("TEST", ignoreCase = true)
            val canLeave = isTestFocus || !focusStrict

            LaunchedEffect(Unit) {
                while (secsLeft > 0) {
                    delay(1000)
                    nowMs = System.currentTimeMillis()
                    secsLeft--
                    if (UnifiedRulesStore.sharedFocusUntil(this@BacklogWallActivity) <= nowMs && !isFocusMode()) {
                        openQuestPhone(RootRoute.HomeScreen.route)
                        return@LaunchedEffect
                    }
                }
                openQuestPhone(if (UnifiedRulesStore.isHardFocusActive(this@BacklogWallActivity)) RootRoute.FocusTimer.route else RootRoute.HomeScreen.route)
            }

            val badgeText = when {
                isTestFocus -> "TEST FOCUS"
                isTimedFocus && focusStrict -> "STRICT FOCUS ACTIVE"
                isTimedFocus -> "FOCUS ACTIVE"
                else -> "FOCUS SCHEDULE ACTIVE"
            }

            val timeText = if (isTimedFocus) {
                val totalSec = (remainingMs / 1000L).toInt()
                val h = totalSec / 3600
                val m = (totalSec % 3600) / 60
                val s = totalSec % 60
                if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
            } else {
                "07:50 - 16:00 · Mon-Fri"
            }

            LauncherTheme(PitchBlackTheme()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(Color(0xFFEF5350).copy(alpha = 0.28f), Color.Transparent)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Focus Locked",
                                tint = Color(0xFFEF5350),
                                modifier = Modifier.size(40.dp)
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFFEF5350).copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Color(0xFFEF5350).copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = badgeText,
                                fontSize = 11.sp,
                                color = Color(0xFFEF5350),
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.6.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        if (isTimedFocus) {
                            Text(
                                text = timeText,
                                fontSize = 52.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface,
                                letterSpacing = (-1).sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = focusTitle.ifBlank { "Focus Pomodoro" },
                                fontSize = 15.sp,
                                color = Color.Gray,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Text(
                                text = "Complete your quests\nbefore using apps",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = timeText,
                                fontSize = 13.sp,
                                color = Color.Gray
                            )
                        }

                        Spacer(Modifier.height(28.dp))

                        Button(
                            onClick = { openQuestPhone(RootRoute.FocusTimer.route) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(
                                text = "Open Focus Timer ($secsLeft s)",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (isTimedFocus && canLeave) {
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = {
                                    HardFocusController.stopHardFocus(this@BacklogWallActivity)
                                    AutoMirrorEngine.notifyLocalChange(this@BacklogWallActivity)
                                    openQuestPhone(RootRoute.HomeScreen.route)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color(0xFFEF5350).copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFEF5350))
                            ) {
                                Text(
                                    text = if (isTestFocus) "Leave Test Focus" else "Leave Focus",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else if (!isTimedFocus) {
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = { openQuestPhone(RootRoute.HomeScreen.route) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                            ) {
                                Text("Return Home", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_BLOCKED_APP = "blocked_app"
        const val EXTRA_OPEN_ROUTE = "open_route"
    }
}
