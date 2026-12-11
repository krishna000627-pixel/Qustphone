package neth.iecal.questphone.app.screens.etc

import android.content.Context
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.core.utils.UsageStatsHelper
import nethical.questphone.core.core.utils.getCurrentDate
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import javax.inject.Inject

data class ScoreBreakdown(
    val questScore: Int,
    val studyScore: Int,
    val screenTimeScore: Int,
    val streakScore: Int,
    val total: Int,
    val grade: String,
    val commentary: String
)

@HiltViewModel
class ProductivityScoreViewModel @Inject constructor(
    val userRepository: UserRepository,
    val questRepository: QuestRepository
) : ViewModel() {

    private val _score = MutableStateFlow<ScoreBreakdown?>(null)
    val score = _score.asStateFlow()

    fun load(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val u = userRepository.userInfo
            val today = getCurrentDate()
            val allQuests = questRepository.getAllQuests().first()
            val active = allQuests.filter { !it.is_destroyed }
            val completed = active.count { it.last_completed_on == today }
            val total = active.size

            val questPct = if (total > 0) completed.toFloat() / total else 0f
            val questScore = (questPct * 40).toInt()

            val helper = UsageStatsHelper(context)
            val stats = helper.getForegroundStatsByDay(LocalDate.now())
            val studyMs = stats.filter { it.packageName in u.studyApps }.sumOf { it.totalTime }
            val classHours = u.studyDailyLogHours[today] ?: 0f
            val screenStudyHours = studyMs / 3_600_000f
            val totalStudyHours = classHours + screenStudyHours
            val quotaHours = u.dailyStudyQuotaHours
            val studyPct = if (quotaHours > 0) (totalStudyHours / quotaHours).coerceIn(0f, 1f) else 0f
            val studyScore = (studyPct * 30).toInt()

            val totalMs = stats.sumOf { it.totalTime }
            val targetMs = TimeUnit.HOURS.toMillis(3)
            val screenFraction = (1f - (totalMs.toFloat() / (targetMs * 2))).coerceIn(0f, 1f)
            val screenScore = (screenFraction * 20).toInt()

            val streakScore = minOf(u.streak.currentStreak, 10)
            val totalScore = questScore + studyScore + screenScore + streakScore

            val grade = when {
                totalScore >= 90 -> "S"
                totalScore >= 80 -> "A"
                totalScore >= 70 -> "B"
                totalScore >= 60 -> "C"
                totalScore >= 50 -> "D"
                else -> "F"
            }
            val commentary = when (grade) {
                "S" -> "Top 1% execution today."
                "A" -> "Strong performance. Keep this momentum."
                "B" -> "Solid day. A bit more focus pushes you to S-rank."
                "C" -> "Average output. Tighten your schedule."
                "D" -> "Slow day. Finish one quest at a time."
                else -> "Reset and win tomorrow."
            }

            u.lastProductivityScore = totalScore
            u.lastProductivityDate = today
            userRepository.saveUserInfo()

            _score.value = ScoreBreakdown(questScore, studyScore, screenScore, streakScore, totalScore, grade, commentary)
        }
    }
}

@Composable
fun ProductivityScoreScreen(navController: NavController, vm: ProductivityScoreViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val score by vm.score.collectAsState()

    LaunchedEffect(Unit) { vm.load(context) }

    val gradeColor = when (score?.grade) {
        "S", "A" -> cs.primary
        "B" -> cs.secondary
        "C" -> cs.tertiary
        else -> cs.error
    }

    val animScore by animateIntAsState(
        targetValue = score?.total ?: 0,
        animationSpec = tween(900, easing = EaseOutCubic),
        label = "score"
    )

    Scaffold(
        containerColor = cs.background,
        topBar = {
            SettingsTopBar(
                title = "Productivity Score",
                subtitle = "Today's performance",
                onBack = { navController.popBackStack() }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
        ) {
            if (score == null) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                return@LazyColumn
            }
            val s = score!!

            item {
                SettingsSectionCard {
                    Column(
                        modifier = Modifier
                            .padding(24.dp)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(Modifier.size(172.dp), contentAlignment = Alignment.Center) {
                            val trackColor = cs.surfaceContainerHighest
                            Canvas(Modifier.fillMaxSize()) {
                                val stroke = 18f
                                val sweep = (animScore / 100f) * 270f
                                drawArc(
                                    color = trackColor,
                                    startAngle = 135f,
                                    sweepAngle = 270f,
                                    useCenter = false,
                                    style = Stroke(stroke, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = gradeColor,
                                    startAngle = 135f,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    style = Stroke(stroke, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$animScore",
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.Black,
                                    color = gradeColor
                                )
                                Text(
                                    text = "/ 100",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = "Grade ${s.grade}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black,
                            color = gradeColor
                        )
                        Text(
                            text = s.commentary,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                SettingsSectionHeader("Score Breakdown")
                SettingsSectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ScoreBar("Quests", s.questScore, 40, cs.primary)
                        ScoreBar("Study Time", s.studyScore, 30, cs.secondary)
                        ScoreBar("Screen Time", s.screenTimeScore, 20, cs.tertiary)
                        ScoreBar("Streak Bonus", s.streakScore, 10, cs.primary)
                    }
                }
            }

            item {
                SettingsSectionHeader("Formula")
                SettingsSectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Quests (40 pts) - daily quest completion ratio",
                            "Study (30 pts) - study hours vs daily quota",
                            "Screen Time (20 pts) - lower usage earns more points",
                            "Streak (10 pts) - 1 point per streak day, capped at 10"
                        ).forEach {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreBar(label: String, value: Int, max: Int, color: Color) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
            Text(
                "$value / $max",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
        LinearProgressIndicator(
            progress = { (value.toFloat() / max).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color,
            trackColor = cs.surfaceContainerHighest,
            strokeCap = StrokeCap.Round
        )
    }
}
