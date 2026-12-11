package neth.iecal.questphone.app.screens.etc

import android.app.DatePickerDialog
import android.app.usage.UsageStatsManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import neth.iecal.questphone.backed.repositories.UserRepository
import nethical.questphone.data.MockTestScore
import nethical.questphone.data.StudyClass
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject

// ── ViewModel ─────────────────────────────────────────────────────────────────

@HiltViewModel
class StudyTrackerViewModel @Inject constructor(
    val userRepository: UserRepository
) : ViewModel() {

    private val _refreshKey = MutableStateFlow(0)
    val refreshKey = _refreshKey.asStateFlow()

    fun refresh() { _refreshKey.value++ }

    /** Called when user marks a coaching class as done — logs its duration */
    fun markClassComplete(cls: StudyClass) {
        val today = LocalDate.now().toString()
        val info = userRepository.userInfo
        val label = cls.subject.ifBlank { cls.name }
        info.studyDailyLogHours[today] = (info.studyDailyLogHours[today] ?: 0f) + cls.durationHours
        info.studySubjectHours[label] = (info.studySubjectHours[label] ?: 0f) + cls.durationHours
        // Mark this class as completed today so we don't double count
        val key = "cls_done_${cls.id}_$today"
        info.studyDailyLogHours[key] = 1f   // sentinel value
        updateStreak(today)
        val coins = (cls.durationHours * 5).toInt().coerceAtLeast(1)
        userRepository.addCoins(coins, "Class: ${cls.name}")
        // XP — 10 XP per hour studied
        userRepository.addXp((cls.durationHours * 10).toInt())
        // Bonus if this class pushed us over the daily study goal
        val totalAfter = (info.studyDailyLogHours[today] ?: 0f) + (info.studyDailyLogHours["screen_$today"] ?: 0f)
        val totalBefore = totalAfter - cls.durationHours
        if (totalAfter >= info.dailyStudyQuotaHours && totalBefore < info.dailyStudyQuotaHours) {
            userRepository.addXp(100)
            userRepository.addCoins(25, "Daily study goal reached! 🎯")
        }
        userRepository.saveUserInfo()
        refresh()
    }

    fun isClassDoneToday(cls: StudyClass): Boolean {
        val today = LocalDate.now().toString()
        return userRepository.userInfo.studyDailyLogHours.containsKey("cls_done_${cls.id}_$today")
    }

    /** Syncs today's screen time from tracked study apps into the daily log */
    fun syncScreenTimeToday(ctx: Context) {
        val info = userRepository.userInfo
        val trackedApps = info.studyApps
        if (trackedApps.isEmpty()) return
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return
        val now = System.currentTimeMillis()
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfDay, now)
        val totalMs = stats.filter { it.packageName in trackedApps }
            .sumOf { it.totalTimeInForeground }
        val totalHours = totalMs / 3_600_000f
        val today = LocalDate.now().toString()
        // Store screen time separately so it doesn't overwrite class completions
        val prevScreenTime = info.studyDailyLogHours["screen_$today"] ?: 0f
        val diff = totalHours - prevScreenTime
        if (diff > 0.01f) {
            info.studyDailyLogHours["screen_$today"] = totalHours
            val subject = "Screen Time (Apps)"
            info.studySubjectHours[subject] = (info.studySubjectHours[subject] ?: 0f) + diff
            updateStreak(today)
            userRepository.saveUserInfo()
        }
    }

    fun getTodayScreenTimeMs(ctx: Context): Map<String, Long> {
        val trackedApps = userRepository.userInfo.studyApps
        if (trackedApps.isEmpty()) return emptyMap()
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyMap()
        val now = System.currentTimeMillis()
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfDay, now)
            .filter { it.packageName in trackedApps && it.totalTimeInForeground > 0 }
            .associate { it.packageName to it.totalTimeInForeground }
    }

    fun getTodayTotalHours(): Float {
        val today = LocalDate.now().toString()
        val info = userRepository.userInfo
        // Sum class completions + screen time, ignore sentinel keys
        val classHours = info.studyDailyLogHours
            .filter { it.key == today }.values.sumOf { it.toDouble() }.toFloat()
        val screenHours = info.studyDailyLogHours["screen_$today"] ?: 0f
        return classHours + screenHours
    }

    private fun updateStreak(today: String) {
        val info = userRepository.userInfo
        val yesterday = LocalDate.now().minusDays(1).toString()
        info.studyStreak = when (info.studyLastLogDate) {
            today     -> info.studyStreak
            yesterday -> info.studyStreak + 1
            else      -> 1
        }
        info.studyLastLogDate = today
    }

    fun addMockScore(score: MockTestScore) {
        userRepository.userInfo.studyMockScores.add(0, score)
        userRepository.saveUserInfo()
        refresh()
    }

    fun removeMockScore(id: String) {
        userRepository.userInfo.studyMockScores.removeAll { it.id == id }
        userRepository.saveUserInfo()
        refresh()
    }

    fun addClass(cls: StudyClass) {
        userRepository.userInfo.studyClasses.add(cls)
        userRepository.saveUserInfo()
        refresh()
    }

    fun removeClass(id: String) {
        userRepository.userInfo.studyClasses.removeAll { it.id == id }
        userRepository.saveUserInfo()
        refresh()
    }

    fun saveMeta(exam: String, targetDate: String, subjects: List<String>, dailyGoal: Float) {
        userRepository.userInfo.studyTargetExam = exam
        userRepository.userInfo.studyTargetDate = targetDate
        userRepository.userInfo.studySubjects = subjects.toMutableList()
        userRepository.userInfo.dailyStudyQuotaHours = dailyGoal
        userRepository.saveUserInfo()
        refresh()
    }

    fun estimateRank(exam: String, pct: Float): String = when (exam.uppercase()) {
        "JEE"  -> when {
            pct >= 99f -> "Top 500 — IIT Bombay/Delhi likely 🏆"
            pct >= 97f -> "Top 2,000 — Good IIT 🎯"
            pct >= 93f -> "Top 10,000 — NIT+ 📈"
            pct >= 85f -> "Top 30,000 — NIT 📊"
            else       -> "Below 30,000 — keep pushing 💪"
        }
        "NEET" -> when {
            pct >= 99f -> "Top 100 — AIIMS Delhi likely 🏆"
            pct >= 95f -> "Top 1,000 — AIIMS 🎯"
            pct >= 88f -> "Top 10,000 — Govt Medical 📈"
            pct >= 75f -> "Top 50,000 — State college 📊"
            else       -> "Below 50,000 — focus on NCERT 💪"
        }
        "UPSC" -> when {
            pct >= 75f -> "High chance of clearing Mains 🏆"
            pct >= 60f -> "Prelims likely, Mains needs work 📈"
            pct >= 50f -> "Prelims borderline 📊"
            else       -> "Focus on basics first 💪"
        }
        else -> if (pct >= 80f) "Looking strong! 🎯" else "Needs improvement 💪"
    }
}

// ── Main Screen ───────────────────────────────────────────────────────────────

// ── Remastered Material 3 Study Tracker UI ────────────────────────────────────

@Composable
fun StudyTrackerScreen(
    navController: NavController,
    vm: StudyTrackerViewModel = hiltViewModel()
) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val refreshKey by vm.refreshKey.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }
    val tabs = listOf("Overview", "Mocks", "Classes")

    LaunchedEffect(Unit) { vm.syncScreenTimeToday(ctx) }

    if (showSettings) {
        StudySettingsScreen(vm = vm, onBack = { showSettings = false })
        return
    }

    val exam = remember(refreshKey) { vm.userRepository.userInfo.studyTargetExam }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            Column(modifier = Modifier.background(cs.background)) {
                SettingsTopBar(
                    title = "Study Tracker",
                    subtitle = exam.ifBlank { "Track hours, mocks & classes" },
                    onBack = { navController.popBackStack() },
                    actions = {
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, "Study Settings", tint = cs.onSurfaceVariant)
                        }
                    }
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEachIndexed { i, title ->
                        val active = selectedTab == i
                        Surface(
                            onClick = { selectedTab = i },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) cs.primary else cs.surfaceContainerLow,
                            border = if (active) null else BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = title,
                                    fontSize = 13.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) cs.onPrimary else cs.onSurfaceVariant
                                )
                            }
                        }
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
                0 -> HomeTab(vm, refreshKey, ctx)
                1 -> MocksTab(vm, refreshKey)
                2 -> ClassesTab(vm, refreshKey)
            }
        }
    }
}

@Composable
private fun HomeTab(vm: StudyTrackerViewModel, refreshKey: Int, ctx: Context) {
    val cs = MaterialTheme.colorScheme
    val info = remember(refreshKey) { vm.userRepository.userInfo }
    val today = LocalDate.now().toString()
    val todayHours = remember(refreshKey) { vm.getTodayTotalHours() }
    val quotaHours = info.dailyStudyQuotaHours.coerceAtLeast(0.5f)
    val fraction = (todayHours / quotaHours).coerceIn(0f, 1f)
    val screenTimeMap = remember(refreshKey) { vm.getTodayScreenTimeMs(ctx) }
    val dayOfWeek = LocalDate.now().dayOfWeek.value
    val todayClasses = remember(refreshKey) {
        info.studyClasses.filter { dayOfWeek in it.daysOfWeek }
    }
    val daysLeft = remember(info.studyTargetDate) {
        runCatching {
            ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(info.studyTargetDate)).toInt()
        }.getOrNull()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Exam countdown card
        item {
            SettingsSectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = info.studyTargetExam.ifBlank { "No Target Exam Set" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface
                        )
                        Text(
                            text = when {
                                daysLeft != null && daysLeft >= 0 -> "$daysLeft days remaining · ${info.studyTargetDate}"
                                daysLeft != null -> "Exam date passed"
                                else -> "Configure exam & target date in Settings"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    if (daysLeft != null && daysLeft >= 0) {
                        SettingsBadge(text = "${daysLeft}d", color = cs.primary)
                    }
                }
            }
        }

        // Daily progress card
        item {
            SettingsSectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Today's Study Quota",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface
                        )
                        SettingsBadge(
                            text = "${String.format("%.1f", todayHours)}h / ${String.format("%.1f", quotaHours)}h",
                            color = if (fraction >= 1f) Color(0xFF2E7D32) else cs.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = if (fraction >= 1f) Color(0xFF2E7D32) else cs.primary,
                        trackColor = cs.surfaceContainerHighest
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (fraction >= 1f) "Daily goal reached" else "${String.format("%.1f", (quotaHours - todayHours).coerceAtLeast(0f))}h remaining",
                            fontSize = 12.sp,
                            color = if (fraction >= 1f) Color(0xFF2E7D32) else cs.onSurfaceVariant
                        )
                        Text(
                            text = "${info.studyStreak}d streak",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.primary
                        )
                    }
                }
            }
        }

        // Quick KPI row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniStatCard("STREAK", "${info.studyStreak}d", "Study Streak", Modifier.weight(1f))
                MiniStatCard("MOCKS", "${info.studyMockScores.size}", "Tests Logged", Modifier.weight(1f))
                MiniStatCard("CLASSES", "${info.studyClasses.size}", "Scheduled", Modifier.weight(1f))
            }
        }

        // Today's classes
        if (todayClasses.isNotEmpty()) {
            item { SettingsSectionHeader("Today's Classes") }
            items(todayClasses, key = { it.id }) { cls ->
                val done = vm.isClassDoneToday(cls)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (done) cs.primaryContainer.copy(alpha = 0.4f) else cs.surfaceContainerLow,
                    border = BorderStroke(1.dp, if (done) cs.primary.copy(alpha = 0.45f) else cs.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(cls.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = cs.onSurface)
                            Text(
                                text = "${cls.subject} · ${cls.durationHours}h · ${cls.startTime}",
                                fontSize = 12.sp,
                                color = cs.onSurfaceVariant
                            )
                        }
                        if (done) {
                            SettingsBadge(text = "Done", color = cs.primary)
                        } else {
                            FilledTonalButton(
                                onClick = { vm.markClassComplete(cls) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Mark Done", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // Study apps screen time
        item { SettingsSectionHeader("Study App Screen Time") }
        item {
            SettingsSectionCard {
                if (screenTimeMap.isEmpty()) {
                    Text(
                        text = "No tracked study app usage yet today. Add study apps in Settings.",
                        fontSize = 13.sp,
                        color = cs.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        screenTimeMap.entries.sortedByDescending { it.value }.forEach { (pkg, ms) ->
                            val label = runCatching {
                                val pm = ctx.packageManager
                                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                            }.getOrDefault(pkg.substringAfterLast('.'))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(label, fontSize = 13.sp, color = cs.onSurface)
                                Text(formatMs(ms), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = cs.primary)
                            }
                        }
                    }
                }
            }
        }

        // Recent 7-day history
        val recentDays = (6 downTo 0).map { LocalDate.now().minusDays(it.toLong()).toString() }
        item { SettingsSectionHeader("Last 7 Days") }
        item {
            SettingsSectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentDays.forEach { date ->
                        val hrs = info.studyDailyLogHours[date] ?: 0f
                        val pct = (hrs / quotaHours).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (date == today) "Today" else date.takeLast(5),
                                fontSize = 11.sp,
                                color = if (date == today) cs.primary else cs.onSurfaceVariant,
                                fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.width(44.dp)
                            )
                            LinearProgressIndicator(
                                progress = { pct },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = cs.primary,
                                trackColor = cs.surfaceContainerHighest
                            )
                            Text(
                                text = "${String.format("%.1f", hrs)}h",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                                modifier = Modifier.width(38.dp)
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(60.dp)) }
    }
}

@Composable
private fun MocksTab(vm: StudyTrackerViewModel, refreshKey: Int) {
    val cs = MaterialTheme.colorScheme
    val info = remember(refreshKey) { vm.userRepository.userInfo }
    var showAdd by remember { mutableStateOf(false) }
    var examName by remember { mutableStateOf(info.studyTargetExam) }
    var obtained by remember { mutableStateOf("") }
    var total by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsSectionHeader("Mock Tests (${info.studyMockScores.size})")
                FilledTonalButton(
                    onClick = { showAdd = !showAdd },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (showAdd) "Close" else "Log Mock", fontSize = 12.sp)
                }
            }
        }

        if (showAdd) {
            item {
                SettingsSectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = examName,
                            onValueChange = { examName = it },
                            label = { Text("Test / Exam Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = obtained,
                                onValueChange = { obtained = it },
                                label = { Text("Score") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = total,
                                onValueChange = { total = it },
                                label = { Text("Out of") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Notes (optional)") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val obt = obtained.toFloatOrNull() ?: return@Button
                                val tot = total.toFloatOrNull()?.takeIf { it > 0f } ?: return@Button
                                vm.addMockScore(
                                    MockTestScore(
                                        id = UUID.randomUUID().toString(),
                                        examName = examName.ifBlank { "Mock Test" },
                                        date = LocalDate.now().toString(),
                                        totalMarks = tot,
                                        obtainedMarks = obt,
                                        notes = notes
                                    )
                                )
                                obtained = ""
                                total = ""
                                notes = ""
                                showAdd = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Mock Score", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (info.studyMockScores.isEmpty()) {
            item {
                SettingsEmptyState(
                    title = "No mock tests logged",
                    subtitle = "Tap Log Mock to track scores, percentages, and estimated rank."
                )
            }
        } else {
            items(info.studyMockScores.reversed(), key = { it.id }) { score ->
                val pct = if (score.totalMarks > 0f) (score.obtainedMarks / score.totalMarks) * 100f else 0f
                val badgeColor = when {
                    pct >= 80f -> Color(0xFF2E7D32)
                    pct >= 60f -> cs.primary
                    else -> cs.error
                }
                val rankEst = vm.estimateRank(score.examName, pct)
                SettingsSectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(score.examName, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = cs.onSurface)
                                Text(score.date, fontSize = 11.sp, color = cs.onSurfaceVariant)
                            }
                            SettingsBadge(
                                text = "${String.format("%.0f", score.obtainedMarks)}/${String.format("%.0f", score.totalMarks)} (${String.format("%.1f", pct)}%)",
                                color = badgeColor
                            )
                            IconButton(onClick = { vm.removeMockScore(score.id) }) {
                                Icon(Icons.Default.Delete, "Delete", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (rankEst.isNotBlank()) {
                            Text("Est. Rank: $rankEst", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = cs.primary)
                        }
                        if (score.notes.isNotBlank()) {
                            Text(score.notes, fontSize = 12.sp, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(60.dp)) }
    }
}

@Composable
private fun ClassesTab(vm: StudyTrackerViewModel, refreshKey: Int) {
    val cs = MaterialTheme.colorScheme
    val info = remember(refreshKey) { vm.userRepository.userInfo }
    var showAdd by remember { mutableStateOf(false) }
    var className by remember { mutableStateOf("") }
    var classSubject by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("2.0") }
    var startTime by remember { mutableStateOf("16:00") }
    var isRecorded by remember { mutableStateOf(false) }
    var selectedDays by remember { mutableStateOf(setOf(1, 2, 3, 4, 5)) }
    val dayLabels = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "T", 5 to "F", 6 to "S", 7 to "S")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsSectionHeader("Classes (${info.studyClasses.size})")
                FilledTonalButton(
                    onClick = { showAdd = !showAdd },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (showAdd) "Close" else "Add Class", fontSize = 12.sp)
                }
            }
        }

        if (showAdd) {
            item {
                SettingsSectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = className,
                            onValueChange = { className = it },
                            label = { Text("Class Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = classSubject,
                                onValueChange = { classSubject = it },
                                label = { Text("Subject") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = duration,
                                onValueChange = { duration = it },
                                label = { Text("Hours") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.width(96.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(false to "Live", true to "Recorded").forEach { (rec, lbl) ->
                                val active = isRecorded == rec
                                Surface(
                                    onClick = { isRecorded = rec },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) cs.primary else cs.surfaceContainerHigh
                                ) {
                                    Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = lbl,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (active) cs.onPrimary else cs.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        if (!isRecorded) {
                            OutlinedTextField(
                                value = startTime,
                                onValueChange = { startTime = it },
                                label = { Text("Start Time (e.g. 16:00)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            dayLabels.forEach { (d, lbl) ->
                                val sel = d in selectedDays
                                Surface(
                                    onClick = {
                                        selectedDays = if (sel) selectedDays - d else selectedDays + d
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = CircleShape,
                                    color = if (sel) cs.primary else cs.surfaceContainerHigh
                                ) {
                                    Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = lbl,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (sel) cs.onPrimary else cs.onSurfaceVariant
                                        )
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
                                            name = className.trim(),
                                            subject = classSubject.ifBlank { "General" },
                                            durationHours = duration.toFloatOrNull() ?: 2f,
                                            daysOfWeek = selectedDays.sorted(),
                                            startTime = if (isRecorded) "Recorded" else startTime
                                        )
                                    )
                                    className = ""
                                    classSubject = ""
                                    showAdd = false
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Add Class", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (info.studyClasses.isEmpty()) {
            item {
                SettingsEmptyState(
                    title = "No classes scheduled",
                    subtitle = "Add coaching or recorded lectures to log attendance toward your daily quota."
                )
            }
        } else {
            items(info.studyClasses, key = { it.id }) { cls ->
                val dayNames = listOf("", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                val days = cls.daysOfWeek.mapNotNull { dayNames.getOrNull(it) }.joinToString(", ")
                SettingsSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(cls.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = cs.onSurface)
                            Text(
                                text = "${cls.subject} · ${cls.durationHours}h · ${cls.startTime}",
                                fontSize = 12.sp,
                                color = cs.onSurfaceVariant
                            )
                            Text(days, fontSize = 11.sp, color = cs.primary, fontWeight = FontWeight.Medium)
                        }
                        IconButton(onClick = { vm.removeClass(cls.id) }) {
                            Icon(Icons.Default.Delete, "Remove Class", tint = cs.error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(60.dp)) }
    }
}

@Composable
private fun StudySettingsScreen(vm: StudyTrackerViewModel, onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val info = vm.userRepository.userInfo
    var exam by remember { mutableStateOf(info.studyTargetExam) }
    var targetDate by remember { mutableStateOf(info.studyTargetDate) }
    var subjectsText by remember { mutableStateOf(info.studySubjects.joinToString(", ")) }
    var dailyGoal by remember { mutableStateOf(info.dailyStudyQuotaHours.toString()) }
    var saved by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            SettingsTopBar(
                title = "Study Settings",
                subtitle = "Exam target, daily quota & subjects",
                onBack = onBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsSectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = exam,
                        onValueChange = { exam = it; saved = false },
                        label = { Text("Target Exam (e.g. JEE, NEET)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = targetDate,
                        onValueChange = { targetDate = it; saved = false },
                        label = { Text("Target Date (YYYY-MM-DD)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            TextButton(onClick = {
                                val cal = Calendar.getInstance()
                                DatePickerDialog(
                                    ctx,
                                    { _, y, m, d ->
                                        targetDate = "%04d-%02d-%02d".format(y, m + 1, d)
                                        saved = false
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            }) { Text("Pick") }
                        }
                    )
                    OutlinedTextField(
                        value = dailyGoal,
                        onValueChange = { dailyGoal = it; saved = false },
                        label = { Text("Daily Study Goal (Hours)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = subjectsText,
                        onValueChange = { subjectsText = it; saved = false },
                        label = { Text("Subjects (comma-separated)") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val subjects = subjectsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                            vm.saveMeta(
                                exam = exam.trim(),
                                targetDate = targetDate.trim(),
                                subjects = subjects,
                                dailyGoal = dailyGoal.toFloatOrNull() ?: 4f
                            )
                            saved = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Settings", fontWeight = FontWeight.SemiBold)
                    }
                    if (saved) {
                        Text("Settings saved", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = cs.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniStatCard(tag: String, value: String, label: String, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(tag, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = cs.primary)
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Black, color = cs.onSurface)
            Text(label, fontSize = 10.sp, color = cs.onSurfaceVariant)
        }
    }
}

private fun formatMs(ms: Long): String {
    val h = TimeUnit.MILLISECONDS.toHours(ms)
    val m = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}
