package neth.iecal.questphone.app.screens.game

import android.app.usage.UsageStatsManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
import neth.iecal.questphone.R
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.app.screens.etc.SettingsBadge
import neth.iecal.questphone.app.screens.etc.SettingsEmptyState
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import nethical.questphone.core.core.utils.getCurrentDate
import nethical.questphone.data.MockTestScore
import nethical.questphone.data.StudyClass
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.IsoFields
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject

data class AscensionState(
    val battlePower: Int = 0,
    val grade: String = "?",
    val questScore: Int = 0,
    val studyScore: Int = 0,
    val screenScore: Int = 0,
    val streakScore: Int = 0,
    val bossName: String = "",
    val bossHpFraction: Float = 1f,
    val bossDefeated: Boolean = false,
    val rivalName: String = "",
    val yourQuestsToday: Int = 0,
    val rivalQuestsToday: Int = 0,
    val totalQuests: Int = 0,
    val weeklyGrade: String = "?",
    val studyHoursToday: Float = 0f,
    val studyGoalHours: Float = 4f,
    val studyStreak: Int = 0,
    val daysToExam: Long? = null,
    val targetExam: String = "",
    val lastMockPct: Int = 0,
    val lastMockName: String = "",
    val todayClasses: List<StudyClass> = emptyList(),
    val leaderboard: List<LeaderboardEntry> = emptyList()
)

data class LeaderboardEntry(
    val rank: Int,
    val name: String,
    val score: Int,
    val grade: String,
    val studyHours: Float,
    val isYou: Boolean = false
)

@HiltViewModel
class AscensionHallViewModel @Inject constructor(
    val userRepository: UserRepository,
    val questRepository: QuestRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AscensionState())
    val state = _state.asStateFlow()

    internal val _needsReload = MutableStateFlow(false)

    fun load(ctx: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val u = userRepository.userInfo
            val today = getCurrentDate()
            val allQuests = questRepository.getAllQuests().first()
            val active = allQuests.filter { !it.is_destroyed }
            val total = active.size
            val yourDone = active.count { it.last_completed_on == today }

            val questPct = if (total > 0) yourDone.toFloat() / total else 0f
            val questScore = (questPct * 40).toInt()

            val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            val startOfDay = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val statsMap = usm?.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY, startOfDay, System.currentTimeMillis()
            ) ?: emptyList()
            val studyAppMs = statsMap.filter { it.packageName in u.studyApps }
                .sumOf { it.totalTimeInForeground }
            val classHours = u.studyDailyLogHours[today] ?: 0f
            val screenStudyHours = studyAppMs / 3_600_000f
            val totalStudyHours = classHours + screenStudyHours
            val studyPct = if (u.dailyStudyQuotaHours > 0)
                (totalStudyHours / u.dailyStudyQuotaHours).coerceIn(0f, 1f) else 0f
            val studyScore = (studyPct * 30).toInt()

            val totalMs = statsMap.sumOf { it.totalTimeInForeground }
            val targetMs = TimeUnit.HOURS.toMillis(3)
            val screenFraction = (1f - totalMs.toFloat() / (targetMs * 2)).coerceIn(0f, 1f)
            val screenScore = (screenFraction * 20).toInt()

            val streakScore = minOf(u.streak.currentStreak, 10)
            val battlePower = questScore + studyScore + screenScore + streakScore

            val grade = when {
                battlePower >= 90 -> "S"; battlePower >= 80 -> "A"
                battlePower >= 70 -> "B"; battlePower >= 60 -> "C"
                battlePower >= 50 -> "D"; else -> "F"
            }

            val weekNum = LocalDate.now().get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
            val bossNames = listOf(
                "The Procrastinator",
                "Shadow of Distraction",
                "The Sloth King",
                "Exam Demon",
                "The Midnight Owl"
            )
            val bossName = bossNames[weekNum % bossNames.size]
            val bossHpMax = 100
            val dmgPerQuest = if (total > 0) bossHpMax / total else 0
            val bossHp = (bossHpMax - yourDone * dmgPerQuest).coerceAtLeast(0)
            val bossDefeated = u.lastBossBattleWeek == "${LocalDate.now().get(IsoFields.WEEK_BASED_YEAR)}-W$weekNum"

            val seed = today.hashCode().toLong()
            val rivalDone = ((total * (0.6f + (seed % 100) / 333f)).toInt()).coerceIn(0, total)

            val daysToExam = runCatching {
                ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(u.studyTargetDate))
            }.getOrNull()
            val todayClasses = u.studyClasses.filter {
                LocalDate.now().dayOfWeek.value in it.daysOfWeek
            }
            val lastMock = u.studyMockScores.firstOrNull()
            val lastMockPct = lastMock?.let { it.obtainedMarks * 100 / it.totalMarks.coerceAtLeast(1) } ?: 0

            val myEntry = LeaderboardEntry(0, u.username.ifBlank { "You" }, battlePower, grade, totalStudyHours, true)
            val aiStudents = generateLeaderboard(today)
            val allEntries = (aiStudents + myEntry).sortedByDescending { it.score }
                .mapIndexed { i, e -> e.copy(rank = i + 1) }

            _state.value = AscensionState(
                battlePower = battlePower, grade = grade,
                questScore = questScore, studyScore = studyScore,
                screenScore = screenScore, streakScore = streakScore,
                bossName = bossName,
                bossHpFraction = bossHp.toFloat() / bossHpMax, bossDefeated = bossDefeated,
                rivalName = u.rivalName, yourQuestsToday = yourDone,
                rivalQuestsToday = rivalDone, totalQuests = total,
                weeklyGrade = grade,
                studyHoursToday = totalStudyHours, studyGoalHours = u.dailyStudyQuotaHours,
                studyStreak = u.studyStreak, daysToExam = daysToExam,
                targetExam = u.studyTargetExam,
                lastMockPct = lastMockPct, lastMockName = lastMock?.examName ?: "",
                todayClasses = todayClasses, leaderboard = allEntries
            )

            u.lastProductivityScore = battlePower
            u.lastProductivityDate = today
            userRepository.saveUserInfo()
        }
    }

    fun markClassComplete(cls: StudyClass) {
        val today = LocalDate.now().toString()
        val info = userRepository.userInfo
        val label = cls.subject.ifBlank { cls.name }
        info.studyDailyLogHours[today] = (info.studyDailyLogHours[today] ?: 0f) + cls.durationHours
        info.studySubjectHours[label] = (info.studySubjectHours[label] ?: 0f) + cls.durationHours
        val key = "cls_done_${cls.id}_$today"
        info.studyDailyLogHours[key] = 1f
        val yesterday = LocalDate.now().minusDays(1).toString()
        info.studyStreak = when (info.studyLastLogDate) {
            today -> info.studyStreak; yesterday -> info.studyStreak + 1; else -> 1
        }
        info.studyLastLogDate = today
        userRepository.addCoins((cls.durationHours * 5).toInt().coerceAtLeast(1), "Class: ${cls.name}")
        userRepository.addXp((cls.durationHours * 10).toInt())
        userRepository.saveUserInfo()
        _needsReload.value = true
    }

    fun isClassDoneToday(cls: StudyClass): Boolean {
        val today = LocalDate.now().toString()
        return userRepository.userInfo.studyDailyLogHours.containsKey("cls_done_${cls.id}_$today")
    }

    fun addMockScore(score: MockTestScore) {
        userRepository.userInfo.studyMockScores.add(0, score)
        userRepository.saveUserInfo()
        _needsReload.value = true
    }

    fun removeMockScore(id: String) {
        userRepository.userInfo.studyMockScores.removeAll { it.id == id }
        userRepository.saveUserInfo()
        _needsReload.value = true
    }

    fun addClass(cls: StudyClass) {
        userRepository.userInfo.studyClasses.add(cls)
        userRepository.saveUserInfo()
        _needsReload.value = true
    }

    fun removeClass(id: String) {
        userRepository.userInfo.studyClasses.removeAll { it.id == id }
        userRepository.saveUserInfo()
        _needsReload.value = true
    }

    fun consumeReload() { _needsReload.value = false }

    fun estimateRank(exam: String, pct: Float): String = when (exam.uppercase()) {
        "JEE" -> when {
            pct >= 99f -> "Top 500 - IIT Bombay/Delhi"
            pct >= 97f -> "Top 2,000 - Top IIT"
            pct >= 93f -> "Top 10,000 - NIT+"
            pct >= 85f -> "Top 30,000 - NIT"
            else -> "Below 30,000 - keep pushing"
        }
        "NEET" -> when {
            pct >= 99f -> "Top 100 - AIIMS Delhi"
            pct >= 95f -> "Top 1,000 - AIIMS"
            pct >= 88f -> "Top 10,000 - Govt Medical"
            else -> "Focus on NCERT"
        }
        "UPSC" -> when {
            pct >= 75f -> "High chance Mains"
            pct >= 60f -> "Prelims likely"
            else -> "Focus on fundamentals"
        }
        else -> if (pct >= 80f) "Strong performance" else "Needs more practice"
    }
}

private fun generateLeaderboard(today: String): List<LeaderboardEntry> {
    val names = listOf(
        "Arjun S.", "Priya M.", "Rohan K.", "Ananya T.", "Dev P.",
        "Ishaan R.", "Sneha G.", "Karthik N.", "Meera V.", "Aditya L.",
        "Pooja S.", "Rahul B.", "Kavya M.", "Vikram R.", "Nisha P."
    )
    val seed = today.hashCode()
    return names.mapIndexed { i, name ->
        val rng = (seed + i * 7919).hashCode()
        val score = (35 + Math.abs(rng % 65)).coerceIn(0, 100)
        val studyH = (1f + Math.abs((rng / 100) % 80) / 10f).coerceIn(0f, 12f)
        val grade = when {
            score >= 90 -> "S"; score >= 80 -> "A"; score >= 70 -> "B"
            score >= 60 -> "C"; score >= 50 -> "D"; else -> "F"
        }
        LeaderboardEntry(0, name, score, grade, studyH)
    }
}

@Composable
fun AscensionHallScreen(
    navController: NavController,
    vm: AscensionHallViewModel = hiltViewModel()
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val s by vm.state.collectAsState()
    val needsReload by vm._needsReload.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }
    val tabs = listOf("Realm", "Study", "Arena", "Stats")

    LaunchedEffect(Unit) { vm.load(ctx) }
    LaunchedEffect(needsReload) { if (needsReload) { vm.load(ctx); vm.consumeReload() } }

    if (showSettings) {
        AscensionSettingsScreen(vm, onBack = { showSettings = false; vm._needsReload.value = true })
        return
    }

    val subtitle = if (s.targetExam.isNotBlank()) {
        s.targetExam + if (s.daysToExam != null) " · ${s.daysToExam}d left" else ""
    } else {
        "Grade ${s.grade} · ${s.battlePower} Power"
    }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            Column {
                SettingsTopBar(
                    title = "Ascension Hall",
                    subtitle = subtitle,
                    onBack = { navController.popBackStack() },
                    actions = {
                        SettingsBadge(
                            text = "${s.grade} · ${s.battlePower}",
                            containerColor = cs.primaryContainer,
                            contentColor = cs.onPrimaryContainer
                        )
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Rounded.Settings, "Settings", tint = cs.onSurfaceVariant)
                        }
                    }
                )
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = cs.background,
                    contentColor = cs.primary
                ) {
                    tabs.forEachIndexed { i, t ->
                        Tab(
                            selected = selectedTab == i,
                            onClick = { selectedTab = i },
                            text = {
                                Text(
                                    text = t,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selectedTab == i) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selectedTab == i) cs.primary else cs.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedTab) {
                0 -> RealmTab(s, vm, navController)
                1 -> StudyTab(s, vm)
                2 -> ArenaTab(s, navController)
                3 -> StatsTab(navController)
            }
        }
    }
}

@Composable
private fun RealmTab(s: AscensionState, vm: AscensionHallViewModel, navController: NavController) {
    val cs = MaterialTheme.colorScheme
    val gradeAccent = ahGradeColor(s.grade, cs)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
    ) {
        item {
            SettingsSectionCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                        Text(
                            text = "BATTLE POWER",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurfaceVariant
                        )
                        Text(
                            text = "${s.battlePower}",
                            fontSize = 44.sp,
                            fontWeight = FontWeight.Black,
                            color = gradeAccent
                        )
                        Text(
                            text = "Grade ${s.grade}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = gradeAccent
                        )
                        Text(
                            text = gradeCommentary(s.grade),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ScorePill("Quests", "${s.questScore}/40", cs.primary)
                        ScorePill("Study", "${s.studyScore}/30", cs.secondary)
                        ScorePill("Screen", "${s.screenScore}/20", cs.tertiary)
                        ScorePill("Streak", "${s.streakScore}/10", cs.primary)
                    }
                }
            }
        }

        if (s.todayClasses.isNotEmpty()) {
            item { SettingsSectionHeader("Today's Classes") }
            items(s.todayClasses, key = { it.id }) { cls ->
                val done = vm.isClassDoneToday(cls)
                SettingsSectionCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = cls.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface
                            )
                            Text(
                                text = "${cls.subject} · ${cls.durationHours}h · ${cls.startTime}",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        if (done) {
                            SettingsBadge(
                                text = "Done",
                                containerColor = cs.primaryContainer,
                                contentColor = cs.onPrimaryContainer
                            )
                        } else {
                            FilledTonalButton(
                                onClick = { vm.markClassComplete(cls) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Mark Done", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionHeader("Weekly Encounter")
            AHCard(onClick = { navController.navigate(RootRoute.BossBattle.route) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "WEEKLY BOSS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.error
                        )
                        Text(
                            text = s.bossName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface
                        )
                        if (s.bossDefeated) {
                            SettingsBadge(
                                text = "Defeated this week",
                                containerColor = cs.primaryContainer,
                                contentColor = cs.onPrimaryContainer
                            )
                        } else {
                            LinearProgressIndicator(
                                progress = { s.bossHpFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = cs.error,
                                trackColor = cs.surfaceContainerHighest,
                                strokeCap = StrokeCap.Round
                            )
                            Text(
                                text = "${(s.bossHpFraction * 100).toInt()}% HP remaining",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(cs.errorContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Shield, null, tint = cs.onErrorContainer)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AHCard(
                    onClick = { navController.navigate(RootRoute.Store.route) },
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Storefront, null, tint = cs.primary, modifier = Modifier.size(22.dp))
                        Text("Store", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                        Text("Items & boosters", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
                AHCard(
                    onClick = { navController.navigate(RootRoute.WeeklyReport.route) },
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.TrendingUp, null, tint = cs.secondary, modifier = Modifier.size(22.dp))
                        Text("Weekly Report", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                        Text("Grade ${s.weeklyGrade}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyTab(s: AscensionState, vm: AscensionHallViewModel) {
    val cs = MaterialTheme.colorScheme
    val info = vm.userRepository.userInfo
    var showAddClass by remember { mutableStateOf(false) }
    var showAddMock by remember { mutableStateOf(false) }
    var className by remember { mutableStateOf("") }
    var classSubject by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("2") }
    var startTime by remember { mutableStateOf("09:00") }
    var selectedDays by remember { mutableStateOf(setOf<Int>()) }
    var isRecorded by remember { mutableStateOf(false) }
    var mockName by remember { mutableStateOf("") }
    var obtained by remember { mutableStateOf("") }
    var total by remember { mutableStateOf("") }
    var mockNotes by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    val dayNames = listOf("M", "T", "W", "T", "F", "S", "S")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
    ) {
        item {
            val frac = (s.studyHoursToday / s.studyGoalHours.coerceAtLeast(0.5f)).coerceIn(0f, 1f)
            SettingsSectionCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("Today's Study", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                        Text(
                            "${String.format("%.1f", s.studyHoursToday)}h / ${s.studyGoalHours}h",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { frac },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = cs.primary,
                        trackColor = cs.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("${s.studyStreak}d streak", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        if (s.daysToExam != null) {
                            Text("${s.daysToExam}d to ${s.targetExam}", style = MaterialTheme.typography.bodySmall, color = cs.primary)
                        }
                    }
                }
            }
        }

        if (s.lastMockName.isNotBlank()) {
            item {
                SettingsSectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Last Mock: ${s.lastMockName}", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                        Text(
                            "${s.lastMockPct}%",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (s.lastMockPct >= 75) cs.primary else if (s.lastMockPct >= 50) cs.tertiary else cs.error
                        )
                        Text(
                            vm.estimateRank(s.targetExam, s.lastMockPct.toFloat()),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
        }

        val subjectHours = info.studySubjectHours
        if (subjectHours.isNotEmpty()) {
            item { SettingsSectionHeader("Subject Hours") }
            items(subjectHours.entries.sortedByDescending { it.value }.toList()) { (subj, hrs) ->
                val maxH = subjectHours.values.maxOrNull()?.coerceAtLeast(0.1f) ?: 1f
                SettingsSectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text(subj, style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                            Text("${String.format("%.1f", hrs)}h", style = MaterialTheme.typography.labelLarge, color = cs.primary, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { (hrs / maxH).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = cs.primary,
                            trackColor = cs.surfaceContainerHighest,
                            strokeCap = StrokeCap.Round
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsSectionHeader("All Classes")
                FilledTonalButton(
                    onClick = { showAddClass = !showAddClass },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (showAddClass) {
            item {
                val timePicker = android.app.TimePickerDialog(
                    ctx,
                    { _, h, m -> startTime = "%02d:%02d".format(h, m) },
                    9, 0, true
                )
                SettingsSectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("New Class", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = className,
                            onValueChange = { className = it },
                            label = { Text("Class name") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        if (info.studySubjects.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                info.studySubjects.forEach { subj ->
                                    FilterChip(
                                        selected = classSubject == subj,
                                        onClick = { classSubject = subj },
                                        label = { Text(subj, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(false to "Live", true to "Recorded").forEach { (rec, label) ->
                                FilterChip(
                                    selected = isRecorded == rec,
                                    onClick = { isRecorded = rec },
                                    label = { Text(label) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("1", "1.5", "2", "2.5", "3").forEach { h ->
                                FilterChip(
                                    selected = duration == h,
                                    onClick = { duration = h },
                                    label = { Text("${h}h", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                        if (!isRecorded) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = startTime,
                                    onValueChange = {},
                                    label = { Text("Time") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    readOnly = true,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                FilledTonalButton(onClick = { timePicker.show() }, shape = RoundedCornerShape(10.dp)) {
                                    Text("Pick")
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            dayNames.forEachIndexed { i, d ->
                                val day = i + 1
                                val sel = day in selectedDays
                                Surface(
                                    onClick = { selectedDays = if (sel) selectedDays - day else selectedDays + day },
                                    shape = CircleShape,
                                    color = if (sel) cs.primary else cs.surfaceContainerHighest,
                                    contentColor = if (sel) cs.onPrimary else cs.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(d, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = {
                                if (className.isNotBlank() && selectedDays.isNotEmpty()) {
                                    vm.addClass(
                                        StudyClass(
                                            id = UUID.randomUUID().toString(),
                                            name = className,
                                            subject = classSubject,
                                            durationHours = duration.toFloatOrNull() ?: 2f,
                                            daysOfWeek = selectedDays.sorted(),
                                            startTime = if (isRecorded) "Recorded" else startTime
                                        )
                                    )
                                    className = ""; classSubject = ""; selectedDays = emptySet(); showAddClass = false
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Add Class")
                        }
                    }
                }
            }
        }

        if (info.studyClasses.isEmpty() && !showAddClass) {
            item {
                SettingsEmptyState(
                    title = "No classes added",
                    subtitle = "Tap Add above to track recurring live or recorded classes."
                )
            }
        } else {
            items(info.studyClasses.toList(), key = { it.id }) { cls ->
                var confirmDelete by remember { mutableStateOf(false) }
                val days = cls.daysOfWeek.joinToString(" · ") {
                    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").getOrElse(it - 1) { "?" }
                }
                SettingsSectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(cls.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                Text(
                                    "${cls.subject} · ${cls.durationHours}h · ${cls.startTime}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                                Text(days, style = MaterialTheme.typography.labelSmall, color = cs.primary)
                            }
                            IconButton(onClick = { confirmDelete = true }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Delete, "Delete", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (confirmDelete) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
                                Button(
                                    onClick = { vm.removeClass(cls.id); confirmDelete = false },
                                    colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError),
                                    shape = RoundedCornerShape(8.dp)
                                ) { Text("Delete") }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsSectionHeader("Mock Tests")
                FilledTonalButton(
                    onClick = { showAddMock = !showAddMock },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        if (showAddMock) {
            item {
                SettingsSectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Add Mock Score", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = mockName,
                            onValueChange = { mockName = it },
                            label = { Text("Test name") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = obtained,
                                onValueChange = { obtained = it },
                                label = { Text("Scored") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = total,
                                onValueChange = { total = it },
                                label = { Text("Total") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                        OutlinedTextField(
                            value = mockNotes,
                            onValueChange = { mockNotes = it },
                            label = { Text("Notes (optional)") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = {
                                val obt = obtained.toIntOrNull() ?: return@Button
                                val tot = total.toIntOrNull() ?: return@Button
                                if (mockName.isBlank()) return@Button
                                vm.addMockScore(
                                    MockTestScore(
                                        id = UUID.randomUUID().toString(),
                                        examName = mockName,
                                        date = LocalDate.now().toString(),
                                        totalMarks = tot,
                                        obtainedMarks = obt,
                                        notes = mockNotes
                                    )
                                )
                                mockName = ""; obtained = ""; total = ""; mockNotes = ""; showAddMock = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Score")
                        }
                    }
                }
            }
        }

        val mocks = info.studyMockScores
        if (mocks.isEmpty() && !showAddMock) {
            item {
                SettingsEmptyState(
                    title = "No mock tests logged",
                    subtitle = "Record mock scores to track accuracy and estimated rank."
                )
            }
        } else {
            items(mocks, key = { it.id }) { mock ->
                val pct = mock.obtainedMarks * 100f / mock.totalMarks.coerceAtLeast(1)
                var confirmDelete by remember { mutableStateOf(false) }
                SettingsSectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(mock.examName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                Text(mock.date, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                            IconButton(onClick = { confirmDelete = true }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Delete, "Delete", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            "${mock.obtainedMarks}/${mock.totalMarks} · ${pct.toInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (pct >= 75f) cs.primary else if (pct >= 50f) cs.tertiary else cs.error
                        )
                        Text(vm.estimateRank(s.targetExam, pct), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        if (confirmDelete) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
                                Button(
                                    onClick = { vm.removeMockScore(mock.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError),
                                    shape = RoundedCornerShape(8.dp)
                                ) { Text("Delete") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArenaTab(s: AscensionState, navController: NavController) {
    val cs = MaterialTheme.colorScheme
    val isWinning = s.yourQuestsToday >= s.rivalQuestsToday

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
    ) {
        item {
            AHCard(onClick = { navController.navigate(RootRoute.RivalScreen.route) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "SHADOW RIVAL · ${s.rivalName.ifBlank { "Challenger" }}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isWinning) cs.primary else cs.error
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "${s.yourQuestsToday}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Black,
                                color = if (isWinning) cs.primary else cs.onSurface
                            )
                            Text("You", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                        Text("VS", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "${s.rivalQuestsToday}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Black,
                                color = if (!isWinning) cs.error else cs.onSurface
                            )
                            Text("Rival", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                        Text("/ ${s.totalQuests} today", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                    Text(
                        text = if (isWinning) "You are ahead - maintain momentum." else "Rival is ahead - catch up today.",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isWinning) cs.primary else cs.error
                    )
                }
            }
        }

        item {
            SettingsSectionHeader("Exam Leaderboard")
            Text(
                text = "Simulated daily Battle Power rankings.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
        }

        items(s.leaderboard) { entry ->
            val bg = if (entry.isYou) cs.primaryContainer.copy(alpha = 0.45f) else cs.surfaceContainerLow
            val border = if (entry.isYou) cs.primary else cs.outlineVariant.copy(alpha = 0.5f)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bg,
                border = BorderStroke(1.dp, border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${entry.rank}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (entry.rank <= 3 || entry.isYou) cs.primary else cs.onSurfaceVariant,
                            modifier = Modifier.width(34.dp)
                        )
                        Column {
                            Text(
                                text = if (entry.isYou) "${entry.name} (You)" else entry.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = if (entry.isYou) FontWeight.Bold else FontWeight.Medium,
                                color = if (entry.isYou) cs.primary else cs.onSurface
                            )
                            Text(
                                text = "${String.format("%.1f", entry.studyHours)}h studied",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${entry.score}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ahGradeColor(entry.grade, cs)
                        )
                        Text(
                            text = entry.grade,
                            style = MaterialTheme.typography.labelSmall,
                            color = ahGradeColor(entry.grade, cs)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsTab(navController: NavController) {
    val cs = MaterialTheme.colorScheme
    val entries = listOf(
        Triple(R.drawable.baseline_phone_android_24, "Screen Time", RootRoute.ShowScreentimeStats.route),
        Triple(R.drawable.baseline_timer_24, "Focus Sessions", RootRoute.FocusSessionHistory.route),
        Triple(R.drawable.baseline_local_fire_department_24, "Stat History", RootRoute.StatHistory.route),
        Triple(R.drawable.coin_icon, "Coin Log", RootRoute.CoinTransactionLog.route),
        Triple(R.drawable.baseline_inventory_24, "Backup & Restore", RootRoute.BackupRestore.route),
    )
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
    ) {
        items(entries) { (iconRes, label, route) ->
            AHCard(onClick = { navController.navigate(route) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(iconRes),
                            contentDescription = label,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AscensionSettingsScreen(vm: AscensionHallViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val info = vm.userRepository.userInfo
    var exam by remember { mutableStateOf(info.studyTargetExam.ifBlank { "JEE" }) }
    var targetDate by remember { mutableStateOf(info.studyTargetDate) }
    var subjectsText by remember { mutableStateOf(info.studySubjects.joinToString(", ")) }
    var dailyGoal by remember { mutableStateOf(info.dailyStudyQuotaHours.toInt().toString()) }
    var saved by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }
    var appSearch by remember { mutableStateOf("") }
    var appRefresh by remember { mutableIntStateOf(0) }

    val cal = Calendar.getInstance()
    val datePicker = android.app.DatePickerDialog(
        ctx,
        { _, y, m, d -> targetDate = "%04d-%02d-%02d".format(y, m + 1, d) },
        cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
    )

    Scaffold(
        containerColor = cs.background,
        topBar = {
            SettingsTopBar(
                title = "Ascension Settings",
                subtitle = "Exam target & study apps",
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
        ) {
            item {
                SettingsSectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Target Exam", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("JEE", "NEET", "UPSC", "Other").forEach { e ->
                                FilterChip(selected = exam == e, onClick = { exam = e }, label = { Text(e) })
                            }
                        }

                        Text("Exam Date", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = if (targetDate.isBlank()) "Not set" else targetDate,
                                onValueChange = {},
                                label = { Text("Date") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                readOnly = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            FilledTonalButton(onClick = { datePicker.show() }, shape = RoundedCornerShape(10.dp)) {
                                Text("Pick")
                            }
                        }

                        OutlinedTextField(
                            value = subjectsText,
                            onValueChange = { subjectsText = it },
                            label = { Text("Subjects (comma separated)") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Text("Daily Study Goal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("4", "6", "8", "10", "12").forEach { h ->
                                FilterChip(selected = dailyGoal == h, onClick = { dailyGoal = h }, label = { Text("${h}h") })
                            }
                        }

                        Button(
                            onClick = {
                                val subjects = subjectsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                                info.studyTargetExam = exam
                                info.studyTargetDate = targetDate
                                info.studySubjects = subjects.toMutableList()
                                info.dailyStudyQuotaHours = dailyGoal.toFloatOrNull() ?: 4f
                                vm.userRepository.saveUserInfo()
                                saved = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Settings")
                        }

                        if (saved) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = cs.primary, modifier = Modifier.size(16.dp))
                                Text("Saved", style = MaterialTheme.typography.labelMedium, color = cs.primary)
                            }
                        }
                    }
                }
            }

            item {
                SettingsSectionHeader("Study App Tracking")
                Text(
                    text = "Screen time from these apps counts toward your study hours.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }

            item {
                SettingsSectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (info.studyApps.isEmpty()) {
                            Text(
                                text = "No study apps selected yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        } else {
                            info.studyApps.toList().forEach { pkg ->
                                val name = runCatching {
                                    ctx.packageManager.getApplicationLabel(
                                        ctx.packageManager.getApplicationInfo(pkg, 0)
                                    ).toString()
                                }.getOrDefault(pkg)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(name, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                                    IconButton(
                                        onClick = {
                                            info.studyApps = info.studyApps.toMutableSet().apply { remove(pkg) }
                                            vm.userRepository.saveUserInfo()
                                            appRefresh++
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Rounded.Delete, "Remove", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        FilledTonalButton(
                            onClick = { showAppPicker = !showAppPicker },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (showAppPicker) "Close App Picker" else "Add Study App")
                        }
                    }
                }
            }

            if (showAppPicker) {
                item {
                    OutlinedTextField(
                        value = appSearch,
                        onValueChange = { appSearch = it },
                        label = { Text("Search installed apps") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
                item {
                    val installed = remember(appRefresh) {
                        ctx.packageManager.getInstalledApplications(0)
                            .filter { it.packageName != ctx.packageName }
                            .map { it.packageName to ctx.packageManager.getApplicationLabel(it).toString() }
                            .sortedBy { it.second }
                    }
                    SettingsSectionCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            installed.filter { it.second.contains(appSearch, true) }.take(15).forEach { (pkg, name) ->
                                val added = pkg in info.studyApps
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (added) cs.primaryContainer.copy(alpha = 0.5f) else Color.Transparent)
                                        .clickable {
                                            if (!added) {
                                                info.studyApps = info.studyApps.toMutableSet().apply { add(pkg) }
                                                vm.userRepository.saveUserInfo()
                                                appRefresh++
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(name, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                                    if (added) {
                                        Icon(Icons.Rounded.Check, null, tint = cs.primary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScorePill(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
        Text(value, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AHCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    content: @Composable ColumnScope.() -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content
        )
    }
}

private fun ahGradeColor(grade: String, cs: ColorScheme): Color = when (grade) {
    "S", "A" -> cs.primary
    "B" -> cs.secondary
    "C" -> cs.tertiary
    else -> cs.error
}

private fun gradeCommentary(grade: String) = when (grade) {
    "S" -> "Top 1% discipline today."
    "A" -> "Strong momentum. Keep going."
    "B" -> "Solid day. Push slightly further for S-rank."
    "C" -> "Average output. Tighten focus."
    "D" -> "Slow day. Finish one quest at a time."
    else -> "Reset and win tomorrow."
}
