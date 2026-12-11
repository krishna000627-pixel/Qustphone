package neth.iecal.questphone.app.screens.etc

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import neth.iecal.questphone.core.study.StudyExam
import neth.iecal.questphone.core.study.StudySubject
import neth.iecal.questphone.core.study.StudySuiteStore

private val STUDY_TABS = listOf("Classes", "Homework", "Tests")

@Composable
fun StudySuiteScreen(navController: NavHostController) {
    val cs = MaterialTheme.colorScheme
    var selectedTab by remember { mutableIntStateOf(0) }
    var tick by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            Column(modifier = Modifier.background(cs.background)) {
                SettingsTopBar(
                    title = "Study Suite",
                    subtitle = "Classes, Homework & Test Tracker · Synced",
                    onBack = { navController.popBackStack() }
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    STUDY_TABS.forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Surface(
                            onClick = { selectedTab = idx },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) cs.primary else cs.surfaceContainerLow,
                            border = if (active) null else BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 9.dp)
                            ) {
                                Text(
                                    text = label,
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
    ) { pad ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
        ) {
            when (selectedTab) {
                0 -> StudyClassesTab(tick = tick, onChanged = { tick++ })
                1 -> StudyHomeworkTab(tick = tick, onChanged = { tick++ })
                2 -> StudyTestsTab(tick = tick, onChanged = { tick++ })
            }
        }
    }
}

/** Unified Classes Tab: School & Coaching Attendance + Syllabus Class Tracker */
@Composable
private fun StudyClassesTab(tick: Int, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var selectedSubj by remember { mutableStateOf(StudySuiteStore.SUBJECTS.first()) }

    val today = remember { StudySuiteStore.todayAttKey() }
    val (present, totalAtt) = remember(tick) { StudySuiteStore.overallAttendanceStats(ctx) }
    val attPct = if (totalAtt > 0) (present * 100) / totalAtt else 100
    val safeGreen = Color(0xFF4CAF50)
    val attColor = if (attPct >= 75) safeGreen else cs.error

    val totalChapters = remember { StudySuiteStore.SUBJECTS.sumOf { it.totalChapters } }
    val totalDone = remember(tick) {
        StudySuiteStore.SUBJECTS.sumOf { StudySuiteStore.getDoneChapters(ctx, it.id).size }
    }
    val doneSet = remember(tick, selectedSubj) {
        StudySuiteStore.getDoneChapters(ctx, selectedSubj.id)
    }
    val chapPct = if (totalChapters > 0) (totalDone * 100) / totalChapters else 0

    // Only School and Coaching (no Coaching 2)
    val slots = listOf(
        Triple("s", "School", "Daily school classes"),
        Triple("c1", "Coaching", "Daily coaching classes"),
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
    ) {
        // 1. Unified Attendance & Today's Classes Card
        item {
            SettingsSectionCard(accentBorder = attColor.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "Attendance & Classes",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface
                        )
                        Text(
                            if (totalAtt > 0) "$present present of $totalAtt logged · $today" else "Mark today's School & Coaching",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Text("$attPct%", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = attColor)
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (attPct / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = attColor,
                    trackColor = cs.surfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                slots.forEachIndexed { idx, (slotKey, title, subtitle) ->
                    val status = remember(tick) { StudySuiteStore.getAttendance(ctx, today, slotKey) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val isP = status == "P"
                            val isA = status == "A"
                            Surface(
                                onClick = {
                                    StudySuiteStore.setAttendance(ctx, today, slotKey, if (isP) "" else "P")
                                    onChanged()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isP) safeGreen else cs.surfaceVariant.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    "P",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (isP) Color.White else cs.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                            Surface(
                                onClick = {
                                    StudySuiteStore.setAttendance(ctx, today, slotKey, if (isA) "" else "A")
                                    onChanged()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isA) cs.error else cs.surfaceVariant.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    "A",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (isA) cs.onError else cs.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                    if (idx < slots.lastIndex) {
                        HorizontalDivider(color = cs.outline.copy(alpha = 0.14f))
                    }
                }
            }
        }

        // 2. Class Syllabus & Chapter Progress
        item { SettingsSectionHeader("Class Syllabus ($totalDone/$totalChapters · $chapPct%)") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StudySuiteStore.SUBJECTS) { subj ->
                    val sDone = remember(tick, subj) { StudySuiteStore.getDoneChapters(ctx, subj.id).size }
                    val active = selectedSubj.id == subj.id
                    Surface(
                        onClick = { selectedSubj = subj },
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) cs.primary.copy(alpha = 0.18f) else cs.surfaceContainerLow,
                        border = BorderStroke(1.dp, if (active) cs.primary else cs.outline.copy(alpha = 0.25f))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(subj.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (active) cs.primary else cs.onSurface)
                            Text("$sDone/${subj.totalChapters}", fontSize = 10.sp, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            SettingsSectionCard {
                Text(
                    text = "${selectedSubj.name} Chapters (${doneSet.size}/${selectedSubj.totalChapters})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface
                )
                Spacer(Modifier.height(8.dp))
                val nums = (1..selectedSubj.totalChapters).toList()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    nums.chunked(5).forEach { rowNums ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            rowNums.forEach { num ->
                                val isDone = num in doneSet
                                Surface(
                                    onClick = {
                                        StudySuiteStore.toggleChapter(ctx, selectedSubj.id, num)
                                        onChanged()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isDone) cs.primary else cs.surfaceVariant.copy(alpha = 0.45f),
                                    border = if (isDone) null else BorderStroke(1.dp, cs.outline.copy(alpha = 0.2f)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Ch $num",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDone) cs.onPrimary else cs.onSurface
                                        )
                                    }
                                }
                            }
                            repeat(5 - rowNums.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyHomeworkTab(tick: Int, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var subjId by remember { mutableStateOf("P") }
    var input by remember { mutableStateOf("") }
    val items = remember(tick) { StudySuiteStore.getHomework(ctx) }
    val openItems = remember(items) { items.filter { !it.done } }
    val doneItems = remember(items) { items.filter { it.done }.take(10) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
    ) {
        item {
            SettingsSectionCard {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(StudySuiteStore.SUBJECTS) { s ->
                        val active = subjId == s.id
                        Surface(
                            onClick = { subjId = s.id },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) cs.primary else cs.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Text(
                                text = s.name,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) cs.onPrimary else cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Add homework or assignment...", fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    FilledIconButton(
                        onClick = {
                            if (input.isNotBlank()) {
                                StudySuiteStore.addHomework(ctx, subjId, input)
                                input = ""
                                onChanged()
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add")
                    }
                }
            }
        }

        item { SettingsSectionHeader("Pending (${openItems.size})") }
        if (openItems.isEmpty()) {
            item {
                SettingsSectionCard {
                    Text("No pending homework.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        } else {
            items(openItems, key = { it.id }) { hw ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cs.surfaceContainerLow,
                    border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                StudySuiteStore.toggleHomeworkDone(ctx, hw.id)
                                onChanged()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = cs.primary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = hw.subj,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = cs.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = hw.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                StudySuiteStore.deleteHomework(ctx, hw.id)
                                onChanged()
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Delete", tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        if (doneItems.isNotEmpty()) {
            item { SettingsSectionHeader("Completed (${doneItems.size})") }
            items(doneItems, key = { "done_${it.id}" }) { hw ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cs.surfaceVariant.copy(alpha = 0.3f))
                        .clickable {
                            StudySuiteStore.toggleHomeworkDone(ctx, hw.id)
                            onChanged()
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(16.dp))
                    Text(
                        text = "${hw.subj} · ${hw.text}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        textDecoration = TextDecoration.LineThrough,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** Unified Test Tracker Tab: Mock Tests + School & Board Exams */
@Composable
private fun StudyTestsTab(tick: Int, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var editing by remember { mutableStateOf<Pair<StudyExam, StudySubject>?>(null) }
    var scoreInput by remember { mutableStateOf("") }

    var showAddMock by remember { mutableStateOf(false) }
    var mockTitle by remember { mutableStateOf("") }
    var mockScored by remember { mutableStateOf("") }
    var mockTotal by remember { mutableStateOf("300") }

    val mockTests = remember(tick) { StudySuiteStore.getMockTests(ctx) }
    val avgMockPct = remember(mockTests) {
        if (mockTests.isEmpty()) null
        else (mockTests.map { (it.scored / it.total) * 100f }.average()).toInt()
    }

    editing?.let { (exam, subj) ->
        val maxM = StudySuiteStore.maxMarksFor(exam.id, subj.id)
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("${exam.name} · ${subj.name}", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = scoreInput,
                    onValueChange = { scoreInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Marks out of $maxM") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val v = scoreInput.toFloatOrNull()?.coerceIn(0f, maxM.toFloat())
                        StudySuiteStore.setMark(ctx, exam.id, subj.id, v)
                        editing = null
                        onChanged()
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        StudySuiteStore.setMark(ctx, exam.id, subj.id, null)
                        editing = null
                        onChanged()
                    }
                ) { Text("Clear") }
            }
        )
    }

    if (showAddMock) {
        AlertDialog(
            onDismissRequest = { showAddMock = false },
            title = { Text("Log Mock Test", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = mockTitle,
                        onValueChange = { mockTitle = it },
                        label = { Text("Test Name (e.g. JEE Mock #1)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = mockScored,
                            onValueChange = { mockScored = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Scored") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = mockTotal,
                            onValueChange = { mockTotal = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Out of") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val sc = mockScored.toFloatOrNull()
                        val tot = mockTotal.toFloatOrNull() ?: 300f
                        if (sc != null) {
                            StudySuiteStore.addMockTest(ctx, mockTitle, sc, tot)
                            mockTitle = ""
                            mockScored = ""
                            mockTotal = "300"
                            showAddMock = false
                            onChanged()
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddMock = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
    ) {
        // 1. Mock Tests Section
        item {
            SettingsSectionCard(accentBorder = cs.primary.copy(alpha = 0.4f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Mock Tests", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.onSurface)
                        Text(
                            if (avgMockPct != null) "${mockTests.size} logged · Avg $avgMockPct%" else "Track JEE, PYQ & chapter mock tests",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = { showAddMock = true },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Log", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (mockTests.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        mockTests.forEach { m ->
                            val pct = ((m.scored / m.total) * 100f).toInt()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cs.surfaceVariant.copy(alpha = 0.38f))
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                                    Text(
                                        "${m.scored.toInt()}/${m.total.toInt()} · $pct%${if (m.dateStr.isNotBlank()) " · ${m.dateStr}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.primary
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        StudySuiteStore.deleteMockTest(ctx, m.id)
                                        onChanged()
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Delete", tint = cs.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. School & Board Exams Section
        item { SettingsSectionHeader("School & Board Exams") }
        items(StudySuiteStore.EXAMS) { exam ->
            SettingsSectionCard {
                Text(exam.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.onSurface)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudySuiteStore.SUBJECTS.forEach { subj ->
                        val mark = remember(tick, exam, subj) { StudySuiteStore.getMark(ctx, exam.id, subj.id) }
                        val maxM = StudySuiteStore.maxMarksFor(exam.id, subj.id)
                        Surface(
                            onClick = {
                                scoreInput = mark?.first?.let { if (it % 1f == 0f) it.toInt().toString() else it.toString() } ?: ""
                                editing = exam to subj
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (mark != null) cs.primary.copy(alpha = 0.16f) else cs.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, if (mark != null) cs.primary.copy(alpha = 0.45f) else cs.outline.copy(alpha = 0.2f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(subj.id, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (mark != null) cs.primary else cs.onSurfaceVariant)
                                Text(
                                    text = if (mark != null) "${mark.first.toInt()}/$maxM" else "--",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
