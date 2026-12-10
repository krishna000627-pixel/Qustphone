package neth.iecal.questphone.app.screens.etc

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import kotlinx.coroutines.launch
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.data.CommonQuestInfo
import nethical.questphone.core.core.utils.getCurrentDate
import nethical.questphone.data.BaseIntegrationId
import nethical.questphone.data.DayOfWeek
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject

data class QuestImportPreview(
    val title: String,
    val reward: Int,
    val days: Set<DayOfWeek>,
    val timeStart: Int,
    val timeEnd: Int,
    val instructions: String,
    val isHardLock: Boolean,
    val stat1: Int = 0,
    val stat2: Int = 0,
    val stat3: Int = 0,
    val stat4: Int = 0,
    val isOptional: Boolean = false,
    val startDate: String = "",
    val autoDestruct: String = ""
)

@HiltViewModel
class JsonQuestConverterViewModel @Inject constructor(
    private val questRepository: QuestRepository
) : ViewModel() {

    private val _previews = MutableStateFlow<List<QuestImportPreview>>(emptyList())
    val previews = _previews.asStateFlow()

    private val _parseError = MutableStateFlow<String?>(null)
    val parseError = _parseError.asStateFlow()

    private val _isErrorFatal = MutableStateFlow(false)
    val isErrorFatal = _isErrorFatal.asStateFlow()

    private val _importCount = MutableStateFlow(0)
    val importCount = _importCount.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting = _isImporting.asStateFlow()

    fun parseJson(raw: String) {
        _parseError.value = null
        _isErrorFatal.value = false
        _previews.value = emptyList()
        _importCount.value = 0

        val trimmed = raw.trim()
        if (trimmed.isBlank()) {
            _isErrorFatal.value = true
            _parseError.value = "Nothing to parse — paste some JSON first."
            return
        }

        try {
            val arr = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                trimmed.startsWith("{") -> JSONArray().apply { put(JSONObject(trimmed)) }
                else -> throw Exception("JSON must start with [ (array) or { (single object)")
            }

            val dateRegex = Regex("""^\d{4}-\d{2}-\d{2}$""")
            fun validDate(raw: String): String = raw.trim().let { if (dateRegex.matches(it)) it else "" }

            fun buildPreview(
                obj: JSONObject,
                fallbackTitle: String,
                days: Set<DayOfWeek>,
                startDate: String,
                autoDestruct: String
            ) = QuestImportPreview(
                title = obj.optString("title", fallbackTitle).ifBlank { fallbackTitle },
                reward = obj.optInt("reward", 5).coerceIn(1, 999),
                days = days,
                timeStart = obj.optInt("timeStart", 0).coerceIn(0, 23),
                timeEnd = obj.optInt("timeEnd", 24).coerceIn(1, 24),
                instructions = obj.optString("instructions", ""),
                isHardLock = obj.optBoolean("isHardLock", false),
                stat1 = obj.optInt("stat1", 0).coerceIn(0, 99),
                stat2 = obj.optInt("stat2", 0).coerceIn(0, 99),
                stat3 = obj.optInt("stat3", 0).coerceIn(0, 99),
                stat4 = obj.optInt("stat4", 0).coerceIn(0, 99),
                isOptional = obj.optString("type", "").trim().lowercase() == "optional"
                    || obj.optBoolean("isOptional", false),
                startDate = startDate,
                autoDestruct = autoDestruct
            )

            fun parseDaysField(obj: JSONObject): Set<DayOfWeek> {
                val days = mutableSetOf<DayOfWeek>()
                val daysArr = obj.optJSONArray("days")
                if (daysArr != null) {
                    for (d in 0 until daysArr.length()) {
                        val rawDay = daysArr.getString(d).trim().uppercase()
                        DayOfWeek.entries.firstOrNull {
                            it.name == rawDay || it.name.startsWith(rawDay.take(3))
                        }?.let { days.add(it) }
                    }
                }
                if (days.isEmpty()) days.addAll(DayOfWeek.entries)
                return days
            }

            val limit = minOf(arr.length(), 50)
            var seriesEntryCount = 0
            var anyDefaultedDays = false
            val parsed = mutableListOf<QuestImportPreview>()

            for (i in 0 until limit) {
                val obj = arr.getJSONObject(i)

                if (obj.optBoolean("series", false)) {
                    val seriesStart = validDate(obj.optString("startDate", ""))
                    if (seriesStart.isEmpty()) {
                        throw Exception("Series #${i + 1} needs a valid \"startDate\" (yyyy-MM-dd).")
                    }
                    val entries = obj.optJSONArray("entries")
                        ?: throw Exception("Series #${i + 1} needs an \"entries\" array.")

                    val startLocalDate = java.time.LocalDate.parse(seriesStart)
                    val entryLimit = minOf(entries.length(), 50 - parsed.size)

                    for (j in 0 until entryLimit) {
                        val entryObj = entries.getJSONObject(j)
                        val date = startLocalDate.plusDays(j.toLong())
                        val weekday = DayOfWeek.valueOf(date.dayOfWeek.name.take(3))
                        val dateStr = date.toString()

                        parsed.add(
                            buildPreview(
                                entryObj,
                                fallbackTitle = "Day ${j + 1}",
                                days = setOf(weekday),
                                startDate = dateStr,
                                autoDestruct = dateStr
                            )
                        )
                        seriesEntryCount++
                    }
                    continue
                }

                parsed.add(
                    buildPreview(
                        obj,
                        fallbackTitle = "Quest ${i + 1}",
                        days = parseDaysField(obj),
                        startDate = validDate(obj.optString("startDate", "")),
                        autoDestruct = validDate(obj.optString("autoDestruct", ""))
                    )
                )
                if (obj.optJSONArray("days") == null) anyDefaultedDays = true
            }

            _previews.value = parsed

            val warning = buildString {
                if (parsed.size >= 50) append("Capped at 50 quests total. ")
                if (seriesEntryCount > 0) append("Generated $seriesEntryCount dated quest(s) from series. ")
                if (anyDefaultedDays) append("Quests without 'days' default to all days.")
            }
            if (warning.isNotBlank()) {
                _isErrorFatal.value = false
                _parseError.value = warning
            }
        } catch (e: Exception) {
            _isErrorFatal.value = true
            _parseError.value = "Parse error: ${e.message}"
        }
    }

    fun importAll() {
        viewModelScope.launch(Dispatchers.IO) {
            _isImporting.value = true
            var count = 0
            _previews.value.forEach { p ->
                questRepository.upsertQuest(
                    CommonQuestInfo(
                        title = p.title,
                        reward = p.reward,
                        integration_id = if (p.isOptional) BaseIntegrationId.OPTIONAL_QUEST else BaseIntegrationId.SWIFT_MARK,
                        selected_days = p.days,
                        start_date = p.startDate,
                        auto_destruct = if (p.autoDestruct.isNotEmpty()) p.autoDestruct else CommonQuestInfo().auto_destruct,
                        time_range = listOf(p.timeStart, p.timeEnd),
                        instructions = p.instructions,
                        isHardLock = p.isHardLock,
                        statReward1 = p.stat1,
                        statReward2 = p.stat2,
                        statReward3 = p.stat3,
                        statReward4 = p.stat4,
                        created_on = getCurrentDate()
                    )
                )
                count++
            }
            _importCount.value = count
            _previews.value = emptyList()
            _isImporting.value = false
        }
    }

    fun clearResults() {
        _previews.value = emptyList()
        _parseError.value = null
        _isErrorFatal.value = false
        _importCount.value = 0
    }
}

private val EXAMPLE_MINIMAL = """
[
  {"title": "Study Physics", "reward": 10}
]
""".trim()

private val EXAMPLE_FULL = """
[
  {
    "title": "Study Physics",
    "reward": 10,
    "days": ["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY"],
    "timeStart": 9,
    "timeEnd": 17,
    "instructions": "Complete 2 chapters. Focus on electrostatics.",
    "isHardLock": false,
    "stat1": 0,
    "stat2": 3,
    "stat3": 2,
    "stat4": 1
  },
  {
    "title": "Morning Exercise",
    "reward": 5,
    "days": ["MONDAY","WEDNESDAY","FRIDAY"],
    "timeStart": 6,
    "timeEnd": 8,
    "instructions": "30 min workout. No excuses.",
    "isHardLock": true,
    "stat1": 3,
    "stat2": 0,
    "stat3": 1,
    "stat4": 2
  },
  {
    "title": "Read 20 Pages",
    "reward": 8,
    "days": ["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"],
    "timeStart": 21,
    "timeEnd": 23,
    "instructions": "Any book counts. Track pages.",
    "isHardLock": false,
    "stat1": 0,
    "stat2": 2,
    "stat3": 1,
    "stat4": 1
  }
]
""".trim()

private val DAY_NAMES = listOf(
    "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JsonQuestConverterScreen(
    navController: NavController,
    vm: JsonQuestConverterViewModel = hiltViewModel()
) {
    val colors = MaterialTheme.colorScheme
    val previews by vm.previews.collectAsState()
    val parseError by vm.parseError.collectAsState()
    val isErrorFatal by vm.isErrorFatal.collectAsState()
    val importCount by vm.importCount.collectAsState()
    val isImporting by vm.isImporting.collectAsState()

    var jsonInput by remember { mutableStateOf("") }
    var tutorialExpanded by remember { mutableStateOf(false) }
    var fieldExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(importCount) {
        if (importCount > 0) jsonInput = ""
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "JSON Quest Converter",
                subtitle = "Bulk-import up to 50 quests at once",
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
            contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp)
        ) {
            if (importCount > 0) {
                item {
                    val okGreen = Color(0xFF4CAF50)
                    SettingsSectionCard(accentBorder = okGreen.copy(alpha = 0.5f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Imported $importCount quest${if (importCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = okGreen
                                )
                                Text(
                                    "View them in Quest Analytics -> All Quests.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { vm.clearResults() }) {
                                Text("Dismiss", color = okGreen, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            item {
                SettingsSectionCard {
                    Text(
                        "Paste a JSON array below to bulk-import up to 50 quests at once. Each entry becomes a SwiftMark or Optional quest.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            // Collapsible Tutorial
            item {
                SettingsSectionCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { tutorialExpanded = !tutorialExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Tutorial — How to use this",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primary
                        )
                        Icon(
                            imageVector = if (tutorialExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.primary
                        )
                    }

                    if (tutorialExpanded) {
                        HorizontalDivider(color = colors.outline.copy(alpha = 0.16f))
                        TutorialStep(
                            number = "1",
                            title = "Write your quests as JSON",
                            body = "Create a JSON array [ ... ] where each item is one quest. Only \"title\" is required; all other fields have defaults."
                        )
                        CodeBlock(EXAMPLE_MINIMAL, label = "Minimal (just title)")
                        TutorialStep(
                            number = "2",
                            title = "Add optional fields for control",
                            body = "Customize reward coins, active days, time window, instructions, stat rewards, and hard-lock mode."
                        )
                        CodeBlock(EXAMPLE_FULL, label = "Full example (3 quests)")
                        TutorialStep(
                            number = "3",
                            title = "Paste -> Preview -> Import",
                            body = "Paste your JSON below, tap Preview to validate, then tap Import All."
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceVariant.copy(alpha = 0.5f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Tips", style = MaterialTheme.typography.labelMedium, color = colors.primary)
                            listOf(
                                "Use any AI assistant to convert a syllabus or schedule into QuestPhone JSON",
                                "stat1=Strength, stat2=Intelligence, stat3=Focus, stat4=Discipline",
                                "Missing 'days' defaults to every day; missing time defaults to 0-24",
                                "isHardLock: true blocks distracting apps until the quest is done",
                                "Up to 50 quests per import batch"
                            ).forEach { tip ->
                                Text("• $tip", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Collapsible Field Reference
            item {
                SettingsSectionCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { fieldExpanded = !fieldExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "JSON Fields Reference",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primary
                        )
                        Icon(
                            imageVector = if (fieldExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.primary
                        )
                    }

                    if (fieldExpanded) {
                        HorizontalDivider(color = colors.outline.copy(alpha = 0.16f))
                        FieldRow("title", "String", "required", "Quest name shown in the launcher")
                        FieldRow("reward", "Int", "default: 5", "Coins earned on completion (1-999)")
                        FieldRow("days", "Array<String>", "default: all", "Weekdays: MONDAY..SUNDAY or MON..SUN")
                        FieldRow("timeStart", "Int 0-23", "default: 0", "Hour when the quest becomes active (24h)")
                        FieldRow("timeEnd", "Int 1-24", "default: 24", "Hour when the quest window closes")
                        FieldRow("instructions", "String", "default: \"\"", "Detailed notes shown inside the quest view")
                        FieldRow("isHardLock", "Boolean", "default: false", "Blocks non-study apps until completed")
                        FieldRow("stat1..stat4", "Int", "default: 0", "Strength, Intelligence, Focus, Discipline points")
                        FieldRow("type", "String", "swift_mark", "Set \"optional\" for bonus quests with no streak risk")
                        FieldRow("startDate", "yyyy-MM-dd", "immediate", "Hides quest until this date")
                        FieldRow("autoDestruct", "yyyy-MM-dd", "never", "Self-deletes after this date")
                        FieldRow("series", "Boolean", "false", "Expands an \"entries\" array into consecutive dated quests")

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceVariant.copy(alpha = 0.5f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text("Valid day values", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                            Text(
                                DAY_NAMES.joinToString(" | "),
                                fontSize = 10.sp,
                                color = colors.onSurfaceVariant,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            // Copy Templates
            item {
                val context = LocalContext.current
                var copiedLabel by remember { mutableStateOf("") }

                val templates = listOf(
                    "Master AI Prompt (use with any AI)" to """
You are a QuestPhone quest designer. Convert ANY input (text list, image description, schedule, syllabus, habit list, timetable photo, or goal) into a valid QuestPhone JSON quest array.

RULES:
- Output ONLY valid JSON array, no explanation, no markdown, no backticks
- Every quest needs: title, reward, days, timeStart, timeEnd, instructions, isHardLock, stat1, stat2, stat3, stat4
- title: short action phrase (max 5 words)
- reward: coins 1-50 (harder/longer = more coins)
- days: array of ["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"] (exact uppercase)
- timeStart/timeEnd: 0-24 hour integers (e.g. 9 = 9AM, 21 = 9PM)
- instructions: 1-2 sentences, specific and actionable
- isHardLock: true only if phone should be fully blocked until quest is done (use for study/deep work)
- stat1=Strength (physical), stat2=Intelligence (study/learning), stat3=Focus (concentration), stat4=Discipline (habits/consistency) — values 0-5 each

INPUT TO CONVERT:
[PASTE YOUR TEXT, TIMETABLE, IMAGE DESCRIPTION, HABIT LIST, OR SYLLABUS HERE]
""".trim(),
                    "JEE / NEET Study Plan" to """
[
  {"title":"Physics Morning","reward":20,"days":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY"],"timeStart":6,"timeEnd":9,"instructions":"Solve 30 problems. Focus on weak chapters.","isHardLock":true,"stat1":0,"stat2":5,"stat3":3,"stat4":2},
  {"title":"Chemistry Deep Study","reward":20,"days":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY"],"timeStart":10,"timeEnd":13,"instructions":"Complete one organic chemistry chapter. Make notes.","isHardLock":true,"stat1":0,"stat2":5,"stat3":3,"stat4":2},
  {"title":"Maths Practice","reward":20,"days":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY"],"timeStart":15,"timeEnd":18,"instructions":"Solve calculus/algebra problems. Time each one.","isHardLock":true,"stat1":0,"stat2":4,"stat3":3,"stat4":2},
  {"title":"Evening Revision","reward":10,"days":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"],"timeStart":20,"timeEnd":22,"instructions":"Revise today's topics. Make flashcards.","isHardLock":false,"stat1":0,"stat2":3,"stat3":2,"stat4":2},
  {"title":"Weekend Mock Test","reward":30,"days":["SATURDAY","SUNDAY"],"timeStart":9,"timeEnd":12,"instructions":"Full 3-hour mock test under exam conditions.","isHardLock":true,"stat1":0,"stat2":4,"stat3":5,"stat4":3}
]""".trim(),
                    "Morning Routine" to """
[
  {"title":"Wake Up & No Phone","reward":5,"days":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"],"timeStart":6,"timeEnd":7,"instructions":"No screen for first 30 mins after waking.","isHardLock":true,"stat1":0,"stat2":0,"stat3":2,"stat4":3},
  {"title":"Exercise","reward":10,"days":["MONDAY","WEDNESDAY","FRIDAY"],"timeStart":6,"timeEnd":8,"instructions":"30 min workout — pushups, running, or gym.","isHardLock":true,"stat1":3,"stat2":0,"stat3":1,"stat4":2},
  {"title":"Read 20 Pages","reward":8,"days":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"],"timeStart":21,"timeEnd":23,"instructions":"Read any book. Track pages in notes.","isHardLock":false,"stat1":0,"stat2":2,"stat3":1,"stat4":2}
]""".trim(),
                    "Fitness & Discipline" to """
[
  {"title":"Pushup Challenge","reward":8,"days":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"],"timeStart":6,"timeEnd":7,"instructions":"100 pushups in sets. Track count.","isHardLock":false,"stat1":4,"stat2":0,"stat3":1,"stat4":2},
  {"title":"Evening Walk","reward":5,"days":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"],"timeStart":18,"timeEnd":19,"instructions":"30 min brisk walk. No earphones.","isHardLock":false,"stat1":2,"stat2":0,"stat3":1,"stat4":1},
  {"title":"Sleep by 10:30 PM","reward":7,"days":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"],"timeStart":22,"timeEnd":23,"instructions":"In bed by 10:30 PM. Phone on silent.","isHardLock":true,"stat1":1,"stat2":0,"stat3":1,"stat4":3}
]""".trim(),
                    "Minimal (1 quest)" to EXAMPLE_MINIMAL,
                    "Full Example (3 quests)" to EXAMPLE_FULL,
                    "Optional Quests (no streak risk)" to """
[
  {"title":"Extra Chapter Read","reward":15,"type":"optional","days":["MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"],"timeStart":0,"timeEnd":24,"instructions":"Read one extra chapter beyond today's required study.","isHardLock":false,"stat1":0,"stat2":3,"stat3":1,"stat4":0},
  {"title":"Bonus Workout Set","reward":10,"type":"optional","days":["MONDAY","WEDNESDAY","FRIDAY"],"timeStart":0,"timeEnd":24,"instructions":"An extra set of exercise on top of your normal routine.","isHardLock":false,"stat1":3,"stat2":0,"stat3":0,"stat4":0}
]""".trim(),
                    "Multi-Day Scheduled Plan (series)" to """
[
  {
    "series": true,
    "startDate": "2026-08-31",
    "entries": [
      {"title":"Day 1: Chem 1, Eng 2, Maths 1","reward":15,"instructions":"Chemistry 1 chapter, English 2 chapters, Maths 1 chapter.","stat2":4,"stat3":2,"stat4":1},
      {"title":"Day 2: Phy 1, Hindi 2, Maths 1","reward":15,"instructions":"Physics 1 chapter, Hindi 2 chapters, Maths 1 chapter.","stat2":4,"stat3":2,"stat4":1},
      {"title":"Day 3: Chem 1, Eng 2, Maths 1","reward":15,"instructions":"Chemistry 1 chapter, English 2 chapters, Maths 1 chapter.","stat2":4,"stat3":2,"stat4":1}
    ]
  }
]""".trim()
                )

                SettingsSectionHeader("Copy Templates")
                SettingsSectionCard {
                    templates.forEachIndexed { idx, (label, code) ->
                        val isCopied = copiedLabel == label
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("quest_template", code))
                                    copiedLabel = label
                                }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(label, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                                Text(
                                    code.lines().take(2).joinToString(" ").take(58) + "...",
                                    fontSize = 10.sp,
                                    color = colors.onSurfaceVariant,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            SettingsBadge(
                                text = if (isCopied) "Copied" else "Copy",
                                color = if (isCopied) Color(0xFF4CAF50) else colors.primary
                            )
                        }
                        if (idx < templates.lastIndex) {
                            HorizontalDivider(color = colors.outline.copy(alpha = 0.14f))
                        }
                    }
                }
            }

            // JSON Input
            item {
                SettingsSectionHeader("JSON Input")
                SettingsSectionCard {
                    OutlinedTextField(
                        value = jsonInput,
                        onValueChange = { jsonInput = it },
                        placeholder = {
                            Text(
                                "[ { \"title\": \"Study Physics\", ... } ]",
                                color = colors.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp, max = 280.dp),
                        shape = RoundedCornerShape(12.dp),
                        textStyle = LocalTextStyle.current.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = colors.onSurface
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { vm.parseJson(jsonInput) },
                            enabled = jsonInput.isNotBlank(),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("Preview") }

                        if (jsonInput.isBlank()) {
                            OutlinedButton(
                                onClick = { jsonInput = EXAMPLE_FULL },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) { Text("Load Example") }
                        } else {
                            OutlinedButton(
                                onClick = { jsonInput = ""; vm.clearResults() },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) { Text("Clear") }
                        }
                    }
                }
            }

            if (parseError != null) {
                item {
                    val bannerColor = if (isErrorFatal) colors.error else Color(0xFFF59E0B)
                    SettingsSectionCard(accentBorder = bannerColor.copy(alpha = 0.5f)) {
                        Text(parseError!!, style = MaterialTheme.typography.bodySmall, color = bannerColor)
                    }
                }
            }

            if (previews.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "${previews.size} quest${if (previews.size == 1) "" else "s"} ready",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onBackground
                            )
                            Text(
                                "Review below then import",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { vm.importAll() },
                            enabled = !isImporting,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isImporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.onPrimary
                                )
                            } else {
                                Text("Import All")
                            }
                        }
                    }
                }

                items(previews, key = { it.title + it.timeStart + it.startDate }) { p ->
                    SettingsSectionCard(
                        accentBorder = if (p.isHardLock) colors.error.copy(alpha = 0.4f) else null
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = p.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            SettingsBadge(text = "${p.reward} GC", color = colors.primary)
                        }
                        Text(
                            text = "${p.timeStart}:00 - ${p.timeEnd}:00 · ${p.days.joinToString(", ") { it.name.take(3) }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        if (p.instructions.isNotBlank()) {
                            Text(
                                text = p.instructions,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        if (p.isHardLock || p.isOptional) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (p.isHardLock) SettingsBadge(text = "Hard Lock", color = colors.error)
                                if (p.isOptional) SettingsBadge(text = "Optional", color = Color(0xFF4CAF50))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TutorialStep(number: String, title: String, body: String) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(colors.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Text(number, color = colors.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            Text(body, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun CodeBlock(code: String, label: String) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontSize = 10.sp, color = colors.onSurfaceVariant, fontFamily = FontFamily.Monospace)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceVariant.copy(alpha = 0.55f))
                .border(1.dp, colors.outline.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                .padding(12.dp)
        ) {
            Text(
                text = code,
                fontSize = 10.5.sp,
                color = colors.onSurface,
                fontFamily = FontFamily.Monospace,
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun FieldRow(field: String, type: String, default: String, description: String) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceVariant.copy(alpha = 0.45f))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "\"$field\"",
                fontSize = 12.sp,
                color = colors.primary,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            Text(type, fontSize = 10.sp, color = colors.onSurfaceVariant, fontFamily = FontFamily.Monospace)
            Spacer(Modifier.weight(1f))
            Text(default, fontSize = 10.sp, color = colors.onSurfaceVariant, fontFamily = FontFamily.Monospace)
        }
        Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}
