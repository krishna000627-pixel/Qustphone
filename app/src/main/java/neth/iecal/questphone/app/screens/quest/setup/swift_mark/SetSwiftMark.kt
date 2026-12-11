package neth.iecal.questphone.app.screens.quest.setup.swift_mark

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import neth.iecal.questphone.R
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

private data class QuestTypeVisuals(
    val title: String,
    val badge: String,
    val subtitle: String,
    val drawableRes: Int,
)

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
        if (editQuestId == null && questInfoState.selectedDays.isEmpty() && questType != BaseIntegrationId.WEEKLY) {
            questInfoState.selectedDays = DayOfWeek.entries.toSet()
        }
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

    val visuals = when (questType) {
        BaseIntegrationId.DAILY -> QuestTypeVisuals(
            title = "Daily Quest",
            badge = "DAILY STREAK",
            subtitle = "Repeats every day to build momentum across both apps",
            drawableRes = R.drawable.ic_quest_daily,
        )
        BaseIntegrationId.WEEKLY -> QuestTypeVisuals(
            title = "Weekly Quest",
            badge = "WEEKDAY SCHEDULE",
            subtitle = "Active only on the specific days of the week you pick",
            drawableRes = R.drawable.ic_quest_weekly,
        )
        BaseIntegrationId.CHALLENGE -> QuestTypeVisuals(
            title = "Challenge Quest",
            badge = "STREAK CHALLENGE",
            subtitle = "Complete consecutive days in a row to conquer your goal",
            drawableRes = R.drawable.ic_quest_challenge,
        )
        BaseIntegrationId.ROUTINE -> QuestTypeVisuals(
            title = "Routine Quest",
            badge = "ROUTINE-FIRST",
            subtitle = "Ordered step checklist · unlocks Routine-First surcharge",
            drawableRes = R.drawable.ic_quest_routine,
        )
        BaseIntegrationId.ONE_TIME -> QuestTypeVisuals(
            title = "One-time Quest",
            badge = "SINGLE TO-DO",
            subtitle = "Complete once and automatically clear from future days",
            drawableRes = R.drawable.ic_quest_onetime,
        )
        else -> QuestTypeVisuals(
            title = "Quest Setup",
            badge = "QUEST",
            subtitle = "Mark done on completion",
            drawableRes = R.drawable.ic_quest_daily,
        )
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
                title = if (editQuestId == null) visuals.title else "Edit ${visuals.title}",
                subtitle = visuals.subtitle,
                onBack = { navController.popBackStack() },
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── Hero Emblem Banner ───────────────────────────────────────
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = visuals.drawableRes),
                            contentDescription = visuals.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            color = colors.primary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = visuals.badge,
                                color = colors.primary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = visuals.subtitle,
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }

            // ── Quest Details & Schedule ─────────────────────────────────
            CommonSetBaseQuest(
                createdOnDate = viewModel.userCreatedOn,
                questInfoState = questInfoState,
                onAdvancedMdEditor = {
                    parsedMarkdown.value = parseMarkdown(questInfoState.instructions)
                    isMdEditorVisible = true
                }
            )

            // ── Tailored Quest-Type Settings Card ────────────────────────
            SettingsSectionHeader("${visuals.title.substringBefore(" ")} Settings")
            SettingsSectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Centered 2-line Difficulty & Coin Reward Cards
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Difficulty & Reward",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(
                                Triple(1, "Easy", "+10 GC"),
                                Triple(2, "Medium", "+25 GC"),
                                Triple(3, "Hard", "+50 GC"),
                            ).forEach { (lvl, name, rewardLbl) ->
                                val selected = difficultyLevel == lvl
                                Surface(
                                    color = if (selected) colors.primary.copy(alpha = 0.15f) else colors.surfaceVariant.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) colors.primary else colors.outline.copy(alpha = 0.22f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { difficultyLevel = lvl }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) colors.primary else colors.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                        Surface(
                                            color = if (selected) colors.primary.copy(alpha = 0.22f) else colors.background.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = rewardLbl,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (selected) colors.primary else colors.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = colors.outline.copy(alpha = 0.14f))

                    when (questType) {
                        BaseIntegrationId.DAILY -> {
                            Surface(
                                color = colors.surfaceVariant.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Active every day by default. Completing it daily builds your shared streak across QuestPhone and QuestBlock.",
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        BaseIntegrationId.WEEKLY -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Quick Weekday Presets",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface
                                )
                                val presets = listOf(
                                    "Mon–Fri" to setOf(DayOfWeek.MON, DayOfWeek.TUE, DayOfWeek.WED, DayOfWeek.THU, DayOfWeek.FRI),
                                    "Weekends" to setOf(DayOfWeek.SAT, DayOfWeek.SUN),
                                    "M / W / F" to setOf(DayOfWeek.MON, DayOfWeek.WED, DayOfWeek.FRI),
                                    "All Days" to DayOfWeek.entries.toSet(),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    presets.forEach { (label, days) ->
                                        val active = questInfoState.selectedDays == days
                                        Surface(
                                            color = if (active) colors.primary.copy(alpha = 0.16f) else colors.surfaceVariant.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(
                                                if (active) 1.5.dp else 1.dp,
                                                if (active) colors.primary else colors.outline.copy(alpha = 0.22f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { questInfoState.selectedDays = days }
                                        ) {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = label,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (active) colors.primary else colors.onSurface,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        BaseIntegrationId.CHALLENGE -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Challenge Length",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(7, 14, 21, 30, 60).forEach { days ->
                                        val selected = challengeDays == days
                                        Surface(
                                            color = if (selected) colors.primary.copy(alpha = 0.16f) else colors.surfaceVariant.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(
                                                if (selected) 1.5.dp else 1.dp,
                                                if (selected) colors.primary else colors.outline.copy(alpha = 0.22f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { challengeDays = days }
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 10.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(1.dp)
                                            ) {
                                                Text(
                                                    text = "$days",
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (selected) colors.primary else colors.onSurface
                                                )
                                                Text(
                                                    text = "days",
                                                    fontSize = 10.sp,
                                                    color = if (selected) colors.primary.copy(alpha = 0.85f) else colors.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                                Surface(
                                    color = colors.surfaceVariant.copy(alpha = 0.3f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Goal: complete $challengeDays consecutive days in a row to finish this challenge.",
                                        fontSize = 12.sp,
                                        color = colors.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        BaseIntegrationId.ROUTINE -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Routine Checklist Steps",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurface
                                    )
                                    Surface(
                                        color = colors.primary.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = "${routineSteps.size} added",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = newStepText,
                                        onValueChange = { newStepText = it },
                                        placeholder = { Text("Add a routine step...", fontSize = 13.sp) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            val clean = newStepText.trim()
                                            if (clean.isNotBlank()) {
                                                routineSteps = routineSteps + clean
                                                newStepText = ""
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                        modifier = Modifier.height(54.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Add step", modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    }
                                }

                                if (routineSteps.isEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf("Hydrate", "Stretch 5m", "Plan top 3", "Read 15m").forEach { suggestion ->
                                            AssistChip(
                                                onClick = { routineSteps = routineSteps + suggestion },
                                                label = { Text("+ $suggestion", fontSize = 12.sp) },
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        routineSteps.forEachIndexed { idx, step ->
                                            Surface(
                                                color = colors.surfaceVariant.copy(alpha = 0.35f),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(24.dp)
                                                            .clip(CircleShape)
                                                            .background(colors.primary.copy(alpha = 0.18f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = "${idx + 1}",
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = colors.primary
                                                        )
                                                    }
                                                    Text(
                                                        text = step,
                                                        fontSize = 13.sp,
                                                        color = colors.onSurface,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    IconButton(
                                                        onClick = {
                                                            routineSteps = routineSteps.toMutableList().also { it.removeAt(idx) }
                                                        },
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Close,
                                                            contentDescription = "Remove step",
                                                            tint = colors.onSurfaceVariant,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        BaseIntegrationId.ONE_TIME -> {
                            Surface(
                                color = colors.surfaceVariant.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "Auto-archive after completion",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onSurface
                                        )
                                        Text(
                                            text = "Clears this quest from future days once finished",
                                            fontSize = 11.sp,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = archiveAfterDone,
                                        onCheckedChange = { archiveAfterDone = it }
                                    )
                                }
                            }
                        }

                        else -> {}
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                enabled = canSubmit,
                onClick = { viewModel.isReviewDialogVisible.value = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Icon(imageVector = Icons.Default.Done, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (editQuestId == null) "Create ${visuals.title}" else "Save Changes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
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
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}