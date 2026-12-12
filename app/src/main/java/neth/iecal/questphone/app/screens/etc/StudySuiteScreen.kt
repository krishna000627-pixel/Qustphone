package neth.iecal.questphone.app.screens.etc

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import neth.iecal.questphone.core.study.MockTestEntry
import neth.iecal.questphone.core.study.StudyExam
import neth.iecal.questphone.core.study.StudySubject
import neth.iecal.questphone.core.study.StudySuiteStore
import neth.iecal.questphone.core.sync.AutoMirrorEngine
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private sealed class StudyPage {
    data object Hub : StudyPage()
    data object Attendance : StudyPage()
    data object Syllabus : StudyPage()
    data class SubjectDetail(val subjectId: String) : StudyPage()
    data object Tests : StudyPage()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudySuiteScreen(navController: NavController) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var page by remember { mutableStateOf<StudyPage>(StudyPage.Hub) }
    var tick by remember { mutableIntStateOf(0) }
    var showAddMockDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        AutoMirrorEngine.triggerSync(ctx, debounceMs = 0L)
        tick++
    }

    fun goBack() {
        page = when (page) {
            StudyPage.Hub -> {
                navController.popBackStack()
                return
            }
            is StudyPage.SubjectDetail -> StudyPage.Syllabus
            else -> StudyPage.Hub
        }
    }

    BackHandler(enabled = page !is StudyPage.Hub) { goBack() }

    val pageTitle = when (val p = page) {
        StudyPage.Hub -> "Study Suite"
        StudyPage.Attendance -> "Attendance"
        StudyPage.Syllabus -> "Syllabus & Chapters"
        is StudyPage.SubjectDetail -> StudySuiteStore.SUBJECTS.firstOrNull { it.id == p.subjectId }?.name ?: "Chapters"
        StudyPage.Tests -> "Tests & Mocks"
    }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = pageTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = cs.onBackground,
                        )
                        if (page is StudyPage.Hub) {
                            Text(
                                text = "Synced with QuestBlock",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { goBack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = cs.onBackground,
                        )
                    }
                },
                actions = {
                    if (page is StudyPage.Hub) {
                        Surface(
                            onClick = {
                                AutoMirrorEngine.triggerSync(ctx, debounceMs = 0L)
                                tick++
                                Toast.makeText(ctx, "Synced with QuestBlock", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(999.dp),
                            color = cs.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.padding(end = 12.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = "Sync",
                                    tint = cs.primary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = "Sync",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface,
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.background),
            )
        },
        floatingActionButton = {
            if (page is StudyPage.Tests) {
                FloatingActionButton(
                    onClick = { showAddMockDialog = true },
                    containerColor = cs.primary,
                    contentColor = cs.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Log Mock")
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (val p = page) {
                StudyPage.Hub -> StudyHubPage(
                    tick = tick,
                    onChanged = { tick++ },
                    onOpenAttendance = { page = StudyPage.Attendance },
                    onOpenSyllabus = { page = StudyPage.Syllabus },
                    onOpenTests = { page = StudyPage.Tests },
                )
                StudyPage.Attendance -> AttendanceSubPage(
                    tick = tick,
                    onChanged = { tick++ },
                )
                StudyPage.Syllabus -> SyllabusOverviewSubPage(
                    tick = tick,
                    onOpenSubject = { id -> page = StudyPage.SubjectDetail(id) },
                )
                is StudyPage.SubjectDetail -> SubjectDetailSubPage(
                    subjectId = p.subjectId,
                    tick = tick,
                    onChanged = { tick++ },
                )
                StudyPage.Tests -> TestsSubPage(
                    tick = tick,
                    onChanged = { tick++ },
                )
            }
        }
    }

    if (showAddMockDialog) {
        AddMockTestDialog(
            onDismiss = { showAddMockDialog = false },
            onSave = { title, scored, total, p, c, m ->
                StudySuiteStore.addMockTest(ctx, title, scored, total, p, c, m)
                tick++
                showAddMockDialog = false
            },
        )
    }
}

// ============================================================================
// PAGE 0 — STUDY HUB
// ============================================================================
@Composable
private fun StudyHubPage(
    tick: Int,
    onChanged: () -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenSyllabus: () -> Unit,
    onOpenTests: () -> Unit,
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val today = remember(tick) { StudySuiteStore.todayAttKey() }
    val schoolToday = remember(tick) { StudySuiteStore.getAttendanceEffective(ctx, today, "s") }
    val coachingToday = remember(tick) { StudySuiteStore.getAttendanceEffective(ctx, today, "c1") }
    val schoolStats = remember(tick) { StudySuiteStore.slotAttendanceStats(ctx, "s") }
    val coachingStats = remember(tick) { StudySuiteStore.slotAttendanceStats(ctx, "c1") }

    val totalCh = StudySuiteStore.totalChaptersCount().coerceAtLeast(1)
    val taughtCount = remember(tick) { StudySuiteStore.totalStageCount(ctx, "taught") }
    val wroteCount = remember(tick) { StudySuiteStore.totalStageCount(ctx, "copy") }
    val learntCount = remember(tick) { StudySuiteStore.totalStageCount(ctx, "done") }
    val revisedCount = remember(tick) { StudySuiteStore.totalStageCount(ctx, "wrev") }
    val learntPct = (learntCount * 100) / totalCh

    val mocks = remember(tick) { StudySuiteStore.getMockTests(ctx) }
    val mockAvg = if (mocks.isEmpty()) null else mocks.map { it.pct }.average().toFloat()

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        // Today's Quick Attendance Pulse
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cs.surface,
                border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "TODAY'S CHECK-IN",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = cs.primary,
                        )
                        Text(
                            text = SimpleDateFormat("EEE, dd MMM", Locale.US).format(Calendar.getInstance().time),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                    QuickAttRow("School", schoolToday) { status ->
                        StudySuiteStore.setAttendance(ctx, today, "s", status)
                        onChanged()
                    }
                    QuickAttRow("Coaching", coachingToday) { status ->
                        StudySuiteStore.setAttendance(ctx, today, "c1", status)
                        onChanged()
                    }
                }
            }
        }

        // Sub-page navigation cards
        item {
            Text(
                text = "WORKSPACES",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 2.dp),
            )
        }

        item {
            val sPct = pctText(schoolStats.first, schoolStats.second)
            val cPct = pctText(coachingStats.first, coachingStats.second)
            val combinedP = schoolStats.first + coachingStats.first
            val combinedA = schoolStats.second + coachingStats.second
            val combinedPct = if (combinedP + combinedA == 0) 0 else (combinedP * 100) / (combinedP + combinedA)
            HubNavCard(
                icon = Icons.Rounded.EventAvailable,
                title = "Attendance",
                subtitle = "School $sPct · Coaching $cPct",
                ringPct = combinedPct,
                ringColor = if (combinedPct >= 75 || combinedP + combinedA == 0) cs.primary else cs.error,
                onClick = onOpenAttendance,
            )
        }

        item {
            HubNavCard(
                icon = Icons.Rounded.MenuBook,
                title = "Syllabus & Chapters",
                subtitle = "Taught $taughtCount · Wrote $wroteCount · Learnt $learntCount · Revised $revisedCount",
                ringPct = learntPct,
                ringColor = cs.primary,
                onClick = onOpenSyllabus,
            )
        }

        item {
            val mockLabel = when {
                mocks.isEmpty() -> "No mock tests logged yet"
                else -> "${mocks.size} mocks · Avg ${"%.1f".format(mockAvg ?: 0f)}%"
            }
            HubNavCard(
                icon = Icons.Rounded.Assessment,
                title = "Tests & Mocks",
                subtitle = "$mockLabel · School exams",
                ringPct = (mockAvg ?: 0f).toInt(),
                ringColor = cs.secondary,
                onClick = onOpenTests,
            )
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun QuickAttRow(label: String, current: String, onSelect: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("P" to "Present", "A" to "Absent", "H" to "Holiday").forEach { (code, text) ->
                val selected = current == code
                val bg = when {
                    !selected -> cs.surfaceVariant.copy(alpha = 0.55f)
                    code == "P" -> Color(0xFF2E7D32)
                    code == "A" -> cs.error
                    else -> cs.secondary
                }
                val fg = if (selected) Color.White else cs.onSurfaceVariant
                Surface(
                    onClick = { onSelect(if (selected) "" else code) },
                    shape = RoundedCornerShape(10.dp),
                    color = bg,
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HubNavCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    ringPct: Int,
    ringColor: Color,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.2f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            MiniRing(pct = ringPct, color = ringColor, sizeDp = 50)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
            )
        }
    }
}

// ============================================================================
// SUB-PAGE 1 — ATTENDANCE (SCHOOL & COACHING ONLY)
// ============================================================================
@Composable
private fun AttendanceSubPage(tick: Int, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var selectedOffset by remember { mutableIntStateOf(0) }
    val selectedDay = remember(selectedOffset) { StudySuiteStore.dayKeyOffset(selectedOffset) }

    val schoolStats = remember(tick) { StudySuiteStore.slotAttendanceStats(ctx, "s") }
    val coachingStats = remember(tick) { StudySuiteStore.slotAttendanceStats(ctx, "c1") }
    val schoolStatus = remember(tick, selectedDay) { StudySuiteStore.getAttendanceEffective(ctx, selectedDay, "s") }
    val coachingStatus = remember(tick, selectedDay) { StudySuiteStore.getAttendanceEffective(ctx, selectedDay, "c1") }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        // Side-by-side School & Coaching summary rings
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AttendanceStatCard("School", schoolStats.first, schoolStats.second, Modifier.weight(1f))
                AttendanceStatCard("Coaching", coachingStats.first, coachingStats.second, Modifier.weight(1f))
            }
        }

        // 7-Day Date Strip
        item {
            Text(
                text = "LAST 7 DAYS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items((0..6).toList()) { offset ->
                    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
                    val dayShort = SimpleDateFormat("EEE", Locale.US).format(cal.time)
                    val dateNum = SimpleDateFormat("dd", Locale.US).format(cal.time)
                    val isSel = offset == selectedOffset
                    Surface(
                        onClick = { selectedOffset = offset },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSel) cs.primary else cs.surface,
                        border = BorderStroke(1.dp, if (isSel) cs.primary else cs.outline.copy(alpha = 0.2f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = if (offset == 0) "Today" else dayShort,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSel) cs.onPrimary else cs.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = dateNum,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) cs.onPrimary else cs.onSurface,
                            )
                        }
                    }
                }
            }
        }

        // Daily Check-in Card for selected date
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cs.surface,
                border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val isSun = StudySuiteStore.isSunday(selectedDay)
                    Text(
                        text = if (isSun) "Sunday (Auto Holiday)" else "Mark Attendance",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                    QuickAttRow("School", schoolStatus) { status ->
                        StudySuiteStore.setAttendance(ctx, selectedDay, "s", status)
                        onChanged()
                    }
                    QuickAttRow("Coaching", coachingStatus) { status ->
                        StudySuiteStore.setAttendance(ctx, selectedDay, "c1", status)
                        onChanged()
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceStatCard(label: String, present: Int, absent: Int, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val total = present + absent
    val pct = if (total == 0) 0 else (present * 100) / total
    val safe = total == 0 || pct >= 75
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.2f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MiniRing(pct = pct, color = if (safe) Color(0xFF2E7D32) else cs.error, sizeDp = 62)
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
            )
            Text(
                text = "$present P · $absent A",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
            )
            Text(
                text = if (total == 0) "No logs yet" else if (safe) "Above 75%" else "Below 75%",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (total == 0) cs.onSurfaceVariant else if (safe) Color(0xFF2E7D32) else cs.error,
            )
        }
    }
}

// ============================================================================
// SUB-PAGE 2A — SYLLABUS OVERVIEW (5 SUBJECTS + 4-STAGE SUMMARY)
// ============================================================================
@Composable
private fun SyllabusOverviewSubPage(
    tick: Int,
    onOpenSubject: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val totalCh = StudySuiteStore.totalChaptersCount()
    val taught = remember(tick) { StudySuiteStore.totalStageCount(ctx, "taught") }
    val wrote = remember(tick) { StudySuiteStore.totalStageCount(ctx, "copy") }
    val learnt = remember(tick) { StudySuiteStore.totalStageCount(ctx, "done") }
    val revised = remember(tick) { StudySuiteStore.totalStageCount(ctx, "wrev") }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        // 4-Stage KPI Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StageKpiChip("Taught", "$taught/$totalCh", Color(0xFF4FC3F7), Modifier.weight(1f))
                StageKpiChip("Wrote", "$wrote/$totalCh", Color(0xFFFFB74D), Modifier.weight(1f))
                StageKpiChip("Learnt", "$learnt/$totalCh", Color(0xFF81C784), Modifier.weight(1f))
                StageKpiChip("Revised", "$revised/$totalCh", Color(0xFFBA68C8), Modifier.weight(1f))
            }
        }

        item {
            Text(
                text = "SUBJECTS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
            )
        }

        items(StudySuiteStore.SUBJECTS, key = { it.id }) { subj ->
            val t = remember(tick) { StudySuiteStore.getTaught(ctx, subj.id).size }
            val w = remember(tick) { StudySuiteStore.getWrote(ctx, subj.id).size }
            val l = remember(tick) { StudySuiteStore.getLearnt(ctx, subj.id).size }
            val r = remember(tick) { StudySuiteStore.getRevised(ctx, subj.id).size }
            val accent = Color(subj.accentHex)
            val pct = if (subj.totalChapters == 0) 0 else (l * 100) / subj.totalChapters

            Surface(
                onClick = { onOpenSubject(subj.id) },
                shape = RoundedCornerShape(18.dp),
                color = cs.surface,
                border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    MiniRing(pct = pct, color = accent, sizeDp = 52)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = subj.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                        )
                        Text(
                            text = "Taught $t · Wrote $w · Learnt $l · Revised $r",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                        )
                        LinearProgressIndicator(
                            progress = { (l.toFloat() / subj.totalChapters.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = accent,
                            trackColor = cs.surfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun StageKpiChip(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.2f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                fontSize = 10.sp,
            )
        }
    }
}

// ============================================================================
// SUB-PAGE 2B — SUBJECT DETAIL (CONNECTED 4-STAGE PIPELINE, NO TOP LEGEND BOX)
// ============================================================================
@Composable
private fun SubjectDetailSubPage(
    subjectId: String,
    tick: Int,
    onChanged: () -> Unit,
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val subj = StudySuiteStore.SUBJECTS.first { it.id == subjectId }
    val accent = Color(subj.accentHex)

    var filter by remember { mutableIntStateOf(0) } // 0=All, 1=Remaining, 2=Learnt, 3=Revised
    val taught = remember(tick) { StudySuiteStore.getTaught(ctx, subj.id) }
    val wrote = remember(tick) { StudySuiteStore.getWrote(ctx, subj.id) }
    val learnt = remember(tick) { StudySuiteStore.getLearnt(ctx, subj.id) }
    val revised = remember(tick) { StudySuiteStore.getRevised(ctx, subj.id) }
    val groupMap = remember(subj.id) { subj.groups.toMap() }

    val chapterIndices = (1..subj.totalChapters).filter { n ->
        when (filter) {
            1 -> n !in learnt
            2 -> n in learnt
            3 -> n in revised
            else -> true
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("All", "Remaining", "Learnt", "Revised").forEachIndexed { idx, label ->
                    val sel = filter == idx
                    Surface(
                        onClick = { filter = idx },
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) accent else cs.surface,
                        border = BorderStroke(1.dp, if (sel) accent else cs.outline.copy(alpha = 0.2f)),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            color = if (sel) Color.Black else cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }

        items(chapterIndices, key = { it }) { n ->
            val groupHeader = groupMap[n]
            if (groupHeader != null && filter == 0) {
                Text(
                    text = groupHeader.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = accent,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp),
                )
            }

            val isTaught = n in taught
            val isWrote = n in wrote
            val isLearnt = n in learnt
            val isRevised = n in revised

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cs.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isLearnt) accent.copy(alpha = 0.35f) else cs.outline.copy(alpha = 0.18f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "%02d".format(n),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isLearnt) accent else cs.onSurfaceVariant,
                        )
                        Text(
                            text = subj.chapters[n - 1],
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Connected 4-Stage Pipeline: Taught -> Wrote -> Learnt -> Revised
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .padding(top = 10.dp)
                                .height(2.dp)
                                .background(cs.outline.copy(alpha = 0.2f))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            PipelineNode("Taught", isTaught, Color(0xFF4FC3F7)) {
                                StudySuiteStore.toggleTaught(ctx, subj.id, n)
                                onChanged()
                            }
                            PipelineNode("Wrote", isWrote, Color(0xFFFBBF24)) {
                                val err = StudySuiteStore.toggleWrote(ctx, subj.id, n)
                                if (err != null) Toast.makeText(ctx, err, Toast.LENGTH_SHORT).show()
                                else onChanged()
                            }
                            PipelineNode("Learnt", isLearnt, Color(0xFF4ADE80)) {
                                val err = StudySuiteStore.toggleLearnt(ctx, subj.id, n)
                                if (err != null) Toast.makeText(ctx, err, Toast.LENGTH_SHORT).show()
                                else onChanged()
                            }
                            PipelineNode("Revised", isRevised, Color(0xFFC084FC)) {
                                val err = StudySuiteStore.toggleRevised(ctx, subj.id, n)
                                if (err != null) Toast.makeText(ctx, err, Toast.LENGTH_SHORT).show()
                                else onChanged()
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun PipelineNode(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (active) accent else cs.surfaceVariant)
                .border(
                    width = 1.5.dp,
                    color = if (active) accent else cs.outline.copy(alpha = 0.45f),
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (active) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = label,
                    tint = Color.Black,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) accent else cs.onSurfaceVariant,
            fontSize = 10.sp,
        )
    }
}

// ============================================================================
// SUB-PAGE 3 — TESTS & MOCKS
// ============================================================================
@Composable
private fun TestsSubPage(tick: Int, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var mode by remember { mutableIntStateOf(0) } // 0 = Mock Tests, 1 = School & Board
    var selectedExamId by remember { mutableStateOf(StudySuiteStore.EXAMS.first().id) }
    var editingSubject by remember { mutableStateOf<StudySubject?>(null) }

    val mocks = remember(tick) { StudySuiteStore.getMockTests(ctx) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        // Mode Switcher
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(cs.surface)
                    .border(1.dp, cs.outline.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                listOf("Mock Tests", "School & Board").forEachIndexed { idx, label ->
                    val sel = mode == idx
                    Surface(
                        onClick = { mode = idx },
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) cs.primary else Color.Transparent,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                color = if (sel) cs.onPrimary else cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (mode == 0) {
            // Mock Tests KPI Strip
            item {
                val avg = if (mocks.isEmpty()) "-" else "${"%.1f".format(mocks.map { it.pct }.average())}%"
                val best = if (mocks.isEmpty()) "-" else "${"%.1f".format(mocks.maxOf { it.pct })}%"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StageKpiChip("Mocks", "${mocks.size}", cs.primary, Modifier.weight(1f))
                    StageKpiChip("Average", avg, Color(0xFF81C784), Modifier.weight(1f))
                    StageKpiChip("Best", best, Color(0xFFFFB74D), Modifier.weight(1f))
                }
            }

            if (mocks.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cs.surface,
                        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "No mock tests logged",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                            )
                            Text(
                                text = "Tap + below to record a JEE or custom mock score.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(mocks, key = { it.id }) { m ->
                    MockTestCard(m) {
                        StudySuiteStore.deleteMockTest(ctx, m.id)
                        onChanged()
                    }
                }
            }
        } else {
            // School & Board Exams (MT 1, Quarterly, MT 2, Half-yearly, MT 3)
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(StudySuiteStore.EXAMS, key = { it.id }) { exam ->
                        val sel = exam.id == selectedExamId
                        Surface(
                            onClick = { selectedExamId = exam.id },
                            shape = RoundedCornerShape(12.dp),
                            color = if (sel) cs.primary else cs.surface,
                            border = BorderStroke(1.dp, if (sel) cs.primary else cs.outline.copy(alpha = 0.2f)),
                        ) {
                            Text(
                                text = exam.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                color = if (sel) cs.onPrimary else cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            item {
                val avgPct = remember(tick, selectedExamId) { StudySuiteStore.examAveragePct(ctx, selectedExamId) }
                val examName = StudySuiteStore.EXAMS.first { it.id == selectedExamId }.name
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        val ringVal = (avgPct ?: 0f).toInt()
                        val ringCol = when {
                            avgPct == null -> cs.outline
                            avgPct >= 75f -> Color(0xFF2E7D32)
                            avgPct >= 50f -> Color(0xFFFFB74D)
                            else -> cs.error
                        }
                        MiniRing(pct = ringVal, color = ringCol, sizeDp = 56)
                        Column {
                            Text(
                                text = examName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                            )
                            Text(
                                text = if (avgPct == null) "Tap any subject below to enter marks"
                                       else "Overall ${"%.1f".format(avgPct)}% · Pass threshold 33%",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            items(StudySuiteStore.SUBJECTS, key = { it.id }) { subj ->
                val mark = remember(tick, selectedExamId) { StudySuiteStore.getMark(ctx, selectedExamId, subj.id) }
                val maxM = StudySuiteStore.maxMarksFor(selectedExamId, subj.id)
                val passM = maxM * 0.33f
                val failed = mark != null && mark.first < passM - 0.001f

                Surface(
                    onClick = { editingSubject = subj },
                    shape = RoundedCornerShape(16.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, if (failed) cs.error.copy(alpha = 0.5f) else cs.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = subj.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                            )
                            Text(
                                text = "Max $maxM · Pass ${fmtNum(passM)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        if (mark == null) {
                            Text(
                                text = "Add",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.primary,
                            )
                        } else {
                            val pct = (mark.first * 100f / mark.second)
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${fmtNum(mark.first)} / $maxM",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (failed) cs.error else cs.onSurface,
                                )
                                Text(
                                    text = "${"%.1f".format(pct)}%${if (failed) " · Below pass" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (failed) cs.error else Color(0xFF2E7D32),
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }

    editingSubject?.let { subj ->
        val current = StudySuiteStore.getMark(ctx, selectedExamId, subj.id)
        val maxM = StudySuiteStore.maxMarksFor(selectedExamId, subj.id)
        var text by remember(subj.id, selectedExamId) { mutableStateOf(current?.first?.let { fmtNum(it) } ?: "") }
        AlertDialog(
            onDismissRequest = { editingSubject = null },
            title = { Text("${subj.name} (out of $maxM)", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Marks scored") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            },
            confirmButton = {
                Button(onClick = {
                    val v = text.trim().toFloatOrNull()
                    StudySuiteStore.setMark(ctx, selectedExamId, subj.id, v)
                    onChanged()
                    editingSubject = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    StudySuiteStore.setMark(ctx, selectedExamId, subj.id, null)
                    onChanged()
                    editingSubject = null
                }) { Text("Clear") }
            },
        )
    }
}

@Composable
private fun MockTestCard(m: MockTestEntry, onDelete: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val barColor = when {
        m.pct >= 75f -> Color(0xFF2E7D32)
        m.pct >= 50f -> Color(0xFFFFB74D)
        else -> cs.error
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.2f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = m.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                    if (m.dateLabel.isNotBlank()) {
                        Text(
                            text = m.dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${fmtNum(m.scored)}/${fmtNum(m.total)} (${"%.1f".format(m.pct)}%)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = barColor,
                    )
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete",
                            tint = cs.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            LinearProgressIndicator(
                progress = { (m.pct / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = barColor,
                trackColor = cs.surfaceVariant,
            )
            if (m.physics.isNotBlank() || m.chemistry.isNotBlank() || m.maths.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (m.physics.isNotBlank()) Text("P: ${m.physics}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    if (m.chemistry.isNotBlank()) Text("C: ${m.chemistry}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    if (m.maths.isNotBlank()) Text("M: ${m.maths}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun AddMockTestDialog(
    onDismiss: () -> Unit,
    onSave: (String, Float, Float, String, String, String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var scored by remember { mutableStateOf("") }
    var total by remember { mutableStateOf("300") }
    var p by remember { mutableStateOf("") }
    var c by remember { mutableStateOf("") }
    var m by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Mock Test", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Test Name (e.g. JEE Main Mock 4)") },
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = scored,
                        onValueChange = { scored = it },
                        label = { Text("Scored") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = total,
                        onValueChange = { total = it },
                        label = { Text("Max") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = p,
                        onValueChange = { p = it },
                        label = { Text("Phy") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = c,
                        onValueChange = { c = it },
                        label = { Text("Chem") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = m,
                        onValueChange = { m = it },
                        label = { Text("Math") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val sc = scored.trim().toFloatOrNull() ?: 0f
                val tot = total.trim().toFloatOrNull() ?: 300f
                onSave(title, sc, tot, p, c, m)
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

// ============================================================================
// SHARED MINIMAL HELPERS
// ============================================================================
@Composable
private fun MiniRing(pct: Int, color: Color, sizeDp: Int) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier = Modifier.size(sizeDp.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(sizeDp.dp)) {
            val stroke = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
            drawArc(track, 0f, 360f, false, style = stroke)
            drawArc(color, -90f, (pct.coerceIn(0, 100) / 100f) * 360f, false, style = stroke)
        }
        Text(
            text = "$pct%",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun pctText(p: Int, a: Int): String = if (p + a == 0) "-" else "${(p * 100) / (p + a)}%"

private fun fmtNum(v: Float): String = if (v % 1f == 0f) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
