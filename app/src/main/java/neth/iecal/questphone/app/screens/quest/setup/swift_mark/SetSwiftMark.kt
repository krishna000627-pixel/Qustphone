package neth.iecal.questphone.app.screens.quest.setup.swift_mark

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import neth.iecal.questphone.app.screens.etc.MarkdownComposer
import neth.iecal.questphone.app.screens.etc.MdComponent
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.app.screens.etc.parseMarkdown
import neth.iecal.questphone.app.screens.quest.setup.CommonSetBaseQuest
import neth.iecal.questphone.app.screens.quest.setup.QuestSetupViewModel
import neth.iecal.questphone.app.screens.quest.setup.ReviewDialog
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import nethical.questphone.data.BaseIntegrationId
import nethical.questphone.data.DayOfWeek
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject

@HiltViewModel
class SetSwiftMarkViewModelQuest @Inject constructor(
    questRepository: QuestRepository,
    userRepository: UserRepository
) : QuestSetupViewModel(questRepository, userRepository)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetSwiftMark(
    editQuestId: String? = null,
    navController: NavHostController,
    questType: BaseIntegrationId = BaseIntegrationId.DAILY,
    viewModel: SetSwiftMarkViewModelQuest = hiltViewModel()
) {
    val colors = MaterialTheme.colorScheme
    val questInfoState by viewModel.questInfoState.collectAsState()
    var isMdEditorVisible by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val isReviewDialogVisible by viewModel.isReviewDialogVisible.collectAsState()
    val parsedMarkdown = remember { mutableStateOf(listOf<MdComponent>()) }
    val cScope = rememberCoroutineScope()

    // Per-quest-type settings (mirroring QuestBlock's QuestCreatorScreen)
    var difficultyLevel by remember { mutableIntStateOf(if (questType == BaseIntegrationId.CHALLENGE) 2 else 1) }
    var challengeDays by remember { mutableIntStateOf(21) }
    var routineSteps by remember { mutableStateOf(listOf<String>()) }
    var newStepText by remember { mutableStateOf("") }
    var archiveAfterDone by remember { mutableStateOf(questType == BaseIntegrationId.ONE_TIME) }

    BackHandler(isMdEditorVisible) {
        isMdEditorVisible = false
    }

    LaunchedEffect(editQuestId, questType) {
        viewModel.loadQuestUpperData(editQuestId, questType)
        if (editQuestId != null) {
            val existing = viewModel.loadQuestData(editQuestId)
            val raw = existing?.quest_json.orEmpty()
            if (raw.isNotBlank()) {
                runCatching {
                    val o = JSONObject(raw)
                    if (o.has("difficulty")) difficultyLevel = o.optInt("difficulty", 1).coerceIn(1, 3)
                    if (o.has("challengeDays")) challengeDays = o.optInt("challengeDays", 21).coerceIn(3, 365)
                    if (o.has("archiveAfterDone")) archiveAfterDone = o.optBoolean("archiveAfterDone", true)
                    val arr = o.optJSONArray("steps")
                    if (arr != null) {
                        routineSteps = List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
                    }
                }
            }
        }
    }

    fun buildTypedQuestJson(): String = JSONObject().apply {
        put("questType", questType.name.lowercase())
        put("difficulty", difficultyLevel)
        put("rewardCoins", when (difficultyLevel) { 3 -> 50; 2 -> 25; else -> 10 })
        when (questType) {
            BaseIntegrationId.CHALLENGE -> put("challengeDays", challengeDays)
            BaseIntegrationId.ROUTINE -> {
                val arr = JSONArray()
                routineSteps.filter { it.isNotBlank() }.forEach { arr.put(it.trim()) }
                put("steps", arr)
            }
            BaseIntegrationId.ONE_TIME -> put("archiveAfterDone", archiveAfterDone)
            else -> {}
        }
    }.toString()

    val (typeTitle, typeSubtitle) = when (questType) {
        BaseIntegrationId.DAILY -> "Daily Quest" to "Repeats every day to build a streak"
        BaseIntegrationId.WEEKLY -> "Weekly Quest" to "Active only on the weekdays you choose"
        BaseIntegrationId.CHALLENGE -> "Challenge Quest" to "Complete N days in a row for a streak challenge"
        BaseIntegrationId.ROUTINE -> "Routine Quest" to "Checklist of steps · satisfies Routine-First"
        BaseIntegrationId.ONE_TIME -> "One-time Quest" to "Single to-do completed once"
        else -> "Quest Setup" to "Mark done on completion"
    }

    if (isReviewDialogVisible) {
        val baseQuest = viewModel.getBaseQuestInfo().copy(
            reward = when (difficultyLevel) { 3 -> 50; 2 -> 25; else -> 10 }
        )
        ReviewDialog(
            items = listOf(baseQuest),
            onConfirm = {
                cScope.launch {
                    viewModel.addQuestToDb(buildTypedQuestJson()) {
                        navController.popBackStack()
                    }
                }
            },
            onDismiss = {
                viewModel.isReviewDialogVisible.value = false
            }
        )
    }

    if (isMdEditorVisible) {
        MarkdownComposer(
            list = parsedMarkdown.value,
            generatedMarkdown = questInfoState
        )
        return
    }

    val canSubmit = questInfoState.title.isNotBlank() &&
        questInfoState.selectedDays.isNotEmpty() &&
        (questType != BaseIntegrationId.ROUTINE || routineSteps.isNotEmpty())

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = if (editQuestId == null) typeTitle else "Edit $typeTitle",
                subtitle = typeSubtitle,
                onBack = { navController.popBackStack() },
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── Type-Specific Settings Card (mirroring QuestBlock) ───────
            SettingsSectionHeader("${typeTitle.substringBefore(" ")} Settings")
            SettingsSectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Unified Difficulty & Coin Reward Preset (matches QuestBlock Easy=10 / Med=25 / Hard=50)
                    Text("Difficulty & Coin Reward", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1 to "Easy (+10)", 2 to "Medium (+25)", 3 to "Hard (+50)").forEach { (lvl, lbl) ->
                            val selected = difficultyLevel == lvl
                            Surface(
                                color = if (selected) colors.primary.copy(alpha = 0.16f) else colors.background,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) colors.primary else colors.outline.copy(alpha = 0.3f)),
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable {
                                    difficultyLevel = lvl
                                }
                            ) {
                                Text(
                                    text = lbl,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) colors.primary else colors.onSurface,
                                    modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                                )
                            }
                        }
                    }

                    when (questType) {
                        BaseIntegrationId.DAILY -> {
                            Text(
                                text = "Scheduled for all 7 days automatically to keep your daily streak active across both apps.",
                                fontSize = 12.sp,
                                color = colors.onSurfaceVariant,
                            )
                        }

                        BaseIntegrationId.WEEKLY -> {
                            Text("Quick Weekday Presets", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        questInfoState.selectedDays = setOf(
                                            DayOfWeek.MON, DayOfWeek.TUE, DayOfWeek.WED, DayOfWeek.THU, DayOfWeek.FRI
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text("Mon-Fri", fontSize = 12.sp) }
                                OutlinedButton(
                                    onClick = {
                                        questInfoState.selectedDays = setOf(DayOfWeek.SAT, DayOfWeek.SUN)
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text("Weekends", fontSize = 12.sp) }
                                OutlinedButton(
                                    onClick = {
                                        questInfoState.selectedDays = setOf(DayOfWeek.MON, DayOfWeek.WED, DayOfWeek.FRI)
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text("M/W/F", fontSize = 12.sp) }
                            }
                        }

                        BaseIntegrationId.CHALLENGE -> {
                            Text("Challenge Length (days in a row)", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(7, 14, 21, 30, 60).forEach { days ->
                                    val selected = challengeDays == days
                                    Surface(
                                        color = if (selected) colors.primary.copy(alpha = 0.16f) else colors.background,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outline.copy(alpha = 0.3f)),
                                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable {
                                            challengeDays = days
                                        }
                                    ) {
                                        Text(
                                            text = "${days}d",
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) colors.primary else colors.onSurface,
                                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                        )
                                    }
                                }
                            }
                        }

                        BaseIntegrationId.ROUTINE -> {
                            Text("Routine Checklist Steps (${routineSteps.size})", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = colors.onSurface)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newStepText,
                                    onValueChange = { newStepText = it },
                                    placeholder = { Text("Add a routine step...") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                FilledIconButton(
                                    onClick = {
                                        val clean = newStepText.trim()
                                        if (clean.isNotBlank()) {
                                            routineSteps = routineSteps + clean
                                            newStepText = ""
                                        }
                                    }
                                ) { Icon(Icons.Default.Add, contentDescription = "Add step") }
                            }
                            routineSteps.forEachIndexed { idx, step ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${idx + 1}. $step", fontSize = 13.sp, color = colors.onSurface, modifier = Modifier.weight(1f))
                                    IconButton(onClick = {
                                        routineSteps = routineSteps.toMutableList().also { it.removeAt(idx) }
                                    }) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove step", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }

                        BaseIntegrationId.ONE_TIME -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Auto-archive after completion", fontSize = 13.sp, color = colors.onSurface)
                                    Text("Marks this quest done once and clears it from future days", fontSize = 11.sp, color = colors.onSurfaceVariant)
                                }
                                Switch(checked = archiveAfterDone, onCheckedChange = { archiveAfterDone = it })
                            }
                        }

                        else -> {}
                    }
                }
            }

            CommonSetBaseQuest(
                createdOnDate = viewModel.userCreatedOn,
                questInfoState = questInfoState,
                onAdvancedMdEditor = {
                    parsedMarkdown.value = parseMarkdown(questInfoState.instructions)
                    isMdEditorVisible = true
                }
            )

            Spacer(Modifier.height(4.dp))

            Button(
                enabled = canSubmit,
                onClick = { viewModel.isReviewDialogVisible.value = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(imageVector = Icons.Default.Done, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (editQuestId == null) "Create $typeTitle" else "Save Changes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!canSubmit) {
                Text(
                    text = when {
                        questInfoState.title.isBlank() -> "Enter a quest title to continue."
                        questType == BaseIntegrationId.ROUTINE && routineSteps.isEmpty() -> "Add at least one routine checklist step."
                        else -> "Select at least one active day."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}