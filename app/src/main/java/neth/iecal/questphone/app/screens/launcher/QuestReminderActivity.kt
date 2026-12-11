package neth.iecal.questphone.app.screens.launcher

import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import neth.iecal.questphone.app.theme.LauncherTheme
import neth.iecal.questphone.app.theme.customThemes.PitchBlackTheme

class QuestReminderActivity : ComponentActivity() {

    private var timer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val questTitle = intent.getStringExtra(EXTRA_QUEST_TITLE) ?: "No active quest"
        val questTime = intent.getStringExtra(EXTRA_QUEST_TIME) ?: ""
        val targetPkg = intent.getStringExtra(EXTRA_TARGET_PKG)

        setContent {
            var progress by remember { mutableFloatStateOf(1f) }
            var secondsLeft by remember { mutableIntStateOf(10) }

            DisposableEffect(Unit) {
                val cdt = object : CountDownTimer(10_000, 100) {
                    override fun onTick(ms: Long) {
                        progress = ms / 10_000f
                        secondsLeft = (ms / 1000).toInt() + 1
                    }

                    override fun onFinish() {
                        launchTarget(targetPkg)
                    }
                }.start()
                timer = cdt
                onDispose { cdt.cancel() }
            }

            LauncherTheme(PitchBlackTheme()) {
                val cs = MaterialTheme.colorScheme
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cs.background.copy(alpha = 0.9f))
                        .clickable { launchTarget(targetPkg) },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = cs.surfaceContainerHigh,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "ACTIVE QUEST",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.primary,
                                letterSpacing = 1.5.sp
                            )

                            Text(
                                text = questTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                                textAlign = TextAlign.Center
                            )

                            if (questTime.isNotEmpty()) {
                                Text(
                                    text = questTime,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.secondary
                                )
                            }

                            Spacer(Modifier.height(4.dp))

                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = cs.primary,
                                trackColor = cs.surfaceContainerHighest,
                                strokeCap = StrokeCap.Round
                            )

                            Text(
                                text = "Opening in $secondsLeft s · tap anywhere to continue",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    private fun launchTarget(pkg: String?) {
        timer?.cancel()
        if (!pkg.isNullOrEmpty()) {
            try {
                val launch = packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(launch)
                }
            } catch (_: Exception) {}
        }
        finish()
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_QUEST_TITLE = "quest_title"
        const val EXTRA_QUEST_TIME = "quest_time"
        const val EXTRA_TARGET_PKG = "target_pkg"
    }
}
