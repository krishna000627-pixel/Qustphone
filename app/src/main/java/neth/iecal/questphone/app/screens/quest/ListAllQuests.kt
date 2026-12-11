package neth.iecal.questphone.app.screens.quest

import android.app.Application
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.app.screens.etc.SettingsBadge
import neth.iecal.questphone.app.screens.etc.SettingsEmptyState
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.app.screens.game.rewardUserForQuestCompl
import neth.iecal.questphone.app.theme.LocalCustomTheme
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.StatsRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.core.rules.UnifiedRulesStore
import neth.iecal.questphone.core.sync.QuestBlockBridge
import neth.iecal.questphone.data.CommonQuestInfo
import neth.iecal.questphone.data.IntegrationId
import neth.iecal.questphone.data.StatsInfo
import nethical.questphone.core.core.utils.VibrationHelper
import nethical.questphone.core.core.utils.formatHour
import nethical.questphone.core.core.utils.getCurrentDate
import nethical.questphone.data.BaseIntegrationId
import nethical.questphone.data.json
import nethical.questphone.data.quest.focus.DeepFocus
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime
import java.util.UUID
import javax.inject.Inject

enum class QuestSortMode { DEFAULT, CATEGORY, STREAK, TIME_WINDOW, STAT }

private val CANONICAL_QUEST_TYPES = listOf(
    IntegrationId.DAILY,
    IntegrationId.WEEKLY,
    IntegrationId.CHALLENGE,
    IntegrationId.ROUTINE,
    IntegrationId.DEEP_FOCUS,
    IntegrationId.ONE_TIME,
)

fun CommonQuestInfo.canonicalQuestType(): IntegrationId = when (integration_id) {
    BaseIntegrationId.WEEKLY -> IntegrationId.WEEKLY
    BaseIntegrationId.CHALLENGE -> IntegrationId.CHALLENGE
    BaseIntegrationId.ROUTINE -> IntegrationId.ROUTINE
    BaseIntegrationId.DEEP_FOCUS -> IntegrationId.DEEP_FOCUS
    BaseIntegrationId.ONE_TIME, BaseIntegrationId.OPTIONAL_QUEST -> IntegrationId.ONE_TIME
    else -> IntegrationId.DAILY
}

fun CommonQuestInfo.routineStepsList(): List<String> {
    val arr = runCatching { JSONObject(quest_json).optJSONArray("steps") }.getOrNull() ?: return emptyList()
    return List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
}

fun CommonQuestInfo.routineCheckedStepsToday(todayStr: String = getCurrentDate()): Set<Int> {
    val obj = runCatching { JSONObject(quest_json) }.getOrNull() ?: return emptySet()
    if (obj.optString("checkedDate") != todayStr) return emptySet()
    val arr = obj.optJSONArray("checkedSteps") ?: return emptySet()
    return (0 until arr.length()).map { arr.optInt(it, -1) }.filter { it >= 0 }.toSet()
}

fun CommonQuestInfo.challengeTargetDays(): Int {
    val d = runCatching { JSONObject(quest_json).optInt("challengeDays", 21) }.getOrDefault(21)
    return if (d > 0) d else 21
}

fun CommonQuestInfo.questTypeDetailTag(): String? {
    val type = canonicalQuestType()
    return when (type) {
        IntegrationId.ROUTINE -> {
            val steps = routineStepsList()
            val done = routineCheckedStepsToday().size
            if (steps.isNotEmpty()) "$done/${steps.size} steps" else "Checklist"
        }
        IntegrationId.CHALLENGE -> "Day $completionStreak/${challengeTargetDays()}"
        IntegrationId.DEEP_FOCUS -> {
            val mins = runCatching {
                (json.decodeFromString<DeepFocus>(quest_json).nextFocusDurationInMillis / 60_000L).toInt()
            }.getOrDefault(25)
            "${if (mins > 0) mins else 25}m focus"
        }
        IntegrationId.WEEKLY -> {
            if (selected_days.size in 1..6) {
                selected_days.joinToString(" · ") { it.name.take(3) }
            } else {
                "Weekly"
            }
        }
        IntegrationId.ONE_TIME -> "Single task"
        else -> null
    }
}

@HiltViewModel
class ListAllQuestsViewModel @Inject constructor(
    application: Application,
    private val questRepository: QuestRepository,
    private val userRepository: UserRepository,
    private val statsRepository: StatsRepository,
) : AndroidViewModel(application) {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _sortMode = MutableStateFlow(QuestSortMode.DEFAULT)
    val sortMode: StateFlow<QuestSortMode> = _sortMode

    private val _selectedType = MutableStateFlow<IntegrationId?>(null)
    val selectedType: StateFlow<IntegrationId?> = _selectedType

    private val _allActiveQuests = MutableStateFlow<List<CommonQuestInfo>>(emptyList())
    val allActiveQuests: StateFlow<List<CommonQuestInfo>> = _allActiveQuests

    val questList = MutableStateFlow<List<CommonQuestInfo>>(emptyList())

    init {
        viewModelScope.launch {
            questRepository.getAllQuests().collectLatest { raw ->
                _allActiveQuests.value = raw.filter { !it.is_destroyed }
                applyFilters()
            }
        }
    }

    fun refresh() = applyFilters()

    fun onSearchQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
        applyFilters()
    }

    fun setSortMode(mode: QuestSortMode) {
        _sortMode.value = mode
        applyFilters()
    }

    fun setSelectedType(type: IntegrationId?) {
        _selectedType.value = type
        applyFilters()
    }

    /** Quick-complete Daily, Weekly, Challenge, Routine, or One-time quest inline from the board. */
    fun quickCompleteQuest(quest: CommonQuestInfo) {
        val today = getCurrentDate()
        if (quest.last_completed_on == today) return
        val ctx = getApplication<Application>()
        VibrationHelper.vibrate(80)
        viewModelScope.launch {
            val autoArchive = runCatching { JSONObject(quest.quest_json).optBoolean("autoArchive", true) }.getOrDefault(true)
            val updated = quest.copy(
                last_completed_on = today,
                completionStreak = quest.completionStreak + 1,
                is_destroyed = quest.integration_id == BaseIntegrationId.ONE_TIME && autoArchive,
                synced = false,
                last_updated = System.currentTimeMillis(),
            )
            questRepository.upsertQuest(updated)
            statsRepository.upsertStats(
                StatsInfo(
                    id = UUID.randomUUID().toString(),
                    quest_id = updated.id,
                    user_id = userRepository.getUserId()
                )
            )
            rewardUserForQuestCompl(updated)
            if (updated.integration_id == BaseIntegrationId.ROUTINE) {
                UnifiedRulesStore.markRoutineDoneDate(ctx, today)
            }
            QuestBlockBridge.broadcastCompletion(ctx, updated.integration_id.name.lowercase(), updated.title)
            neth.iecal.questphone.core.sync.AutoMirrorEngine.recordQuestUpdated(ctx, updated.title)
            neth.iecal.questphone.core.sync.AutoMirrorEngine.notifyLocalChange(ctx)
        }
    }

    /** Toggle an individual Routine step inline with persistence; auto-completes when all steps ticked. */
    fun toggleRoutineStepInline(quest: CommonQuestInfo, stepIndex: Int) {
        val today = getCurrentDate()
        if (quest.last_completed_on == today) return
        val steps = quest.routineStepsList()
        if (stepIndex !in steps.indices) return
        val current = quest.routineCheckedStepsToday(today)
        val next = if (stepIndex in current) current - stepIndex else current + stepIndex
        VibrationHelper.vibrate(40)

        viewModelScope.launch {
            val obj = runCatching {
                if (quest.quest_json.isNotBlank()) JSONObject(quest.quest_json) else JSONObject()
            }.getOrDefault(JSONObject())
            val arr = JSONArray()
            next.sorted().forEach { arr.put(it) }
            obj.put("checkedSteps", arr)
            obj.put("checkedDate", today)

            val updated = quest.copy(
                quest_json = obj.toString(),
                last_updated = System.currentTimeMillis(),
            )
            questRepository.updateQuest(updated)
            val appCtx = getApplication<Application>()
            neth.iecal.questphone.core.sync.AutoMirrorEngine.recordQuestUpdated(appCtx, updated.title)
            if (next.size >= steps.size && steps.isNotEmpty()) {
                quickCompleteQuest(updated)
            } else {
                neth.iecal.questphone.core.sync.AutoMirrorEngine.notifyLocalChange(appCtx)
            }
        }
    }

    private fun applyFilters() {
        val byType = _selectedType.value?.let { sel ->
            _allActiveQuests.value.filter { it.canonicalQuestType() == sel }
        } ?: _allActiveQuests.value

        val base = if (_searchQuery.value.isBlank()) {
            byType
        } else {
            val q = _searchQuery.value
            byType.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.instructions.contains(q, ignoreCase = true) ||
                    it.category.contains(q, ignoreCase = true) ||
                    it.canonicalQuestType().label.contains(q, ignoreCase = true)
            }
        }

        questList.value = when (_sortMode.value) {
            QuestSortMode.CATEGORY -> base.sortedBy { it.category }
            QuestSortMode.STREAK -> base.sortedByDescending { it.completionStreak }
            QuestSortMode.TIME_WINDOW -> base.sortedBy { it.time_range.firstOrNull() ?: 0 }
            QuestSortMode.STAT -> base.sortedByDescending {
                it.statReward1 + it.statReward2 + it.statReward3 + it.statReward4
            }
            else -> base
        }
    }
}

private fun isQuestOverdue(quest: CommonQuestInfo): Boolean {
    val now = LocalTime.now()
    val endHour = quest.time_range.getOrNull(1) ?: return false
    val today = getCurrentDate()
    return now.hour > endHour &&
        quest.last_completed_on != today &&
        !quest.is_destroyed &&
        quest.selected_days.isNotEmpty()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListAllQuests(
    navHostController: NavHostController,
    viewModel: ListAllQuestsViewModel = hiltViewModel()
) {
    val colors = MaterialTheme.colorScheme
    val labels = LocalCustomTheme.current.labels
    val searchQuery by viewModel.searchQuery.collectAsState()
    val questList by viewModel.questList.collectAsState()
    val allActiveQuests by viewModel.allActiveQuests.collectAsState()
    val sortMode by viewModel.sortMode.collectAsState()
    val selectedType by viewModel.selectedType.collectAsState()
    var showSortMenu by remember { mutableStateOf(false) }

    val todayStr = remember { getCurrentDate() }
    val doneTodayCount = remember(allActiveQuests, todayStr) {
        allActiveQuests.count { it.last_completed_on == todayStr }
    }
    val typeCounts = remember(allActiveQuests) {
        CANONICAL_QUEST_TYPES.associateWith { type ->
            allActiveQuests.count { it.canonicalQuestType() == type }
        }
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = labels.questsHeader,
                subtitle = "$doneTodayCount/${allActiveQuests.size} done today · 6 quest types",
                onBack = { navHostController.popBackStack() },
                actions = {
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Sort",
                                tint = colors.onBackground
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            QuestSortMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            mode.name.replace('_', ' ').lowercase()
                                                .replaceFirstChar { it.uppercase() }
                                        )
                                    },
                                    onClick = {
                                        viewModel.setSortMode(mode)
                                        showSortMenu = false
                                    },
                                    trailingIcon = {
                                        if (sortMode == mode) {
                                            Icon(Icons.Default.Done, contentDescription = null, tint = colors.primary)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { navHostController.navigate(RootRoute.AddNewQuest.route) },
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
                shape = RoundedCornerShape(14.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(labels.addQuest, fontWeight = FontWeight.SemiBold) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
        ) {
            item(key = "search_bar") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.onSearchQueryChange(it) },
                    label = { Text("Search quests or types") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "type_filter_strip") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    item {
                        QuestTypeFilterChip(
                            label = "All",
                            count = allActiveQuests.size,
                            iconRes = null,
                            selected = selectedType == null,
                            onClick = { viewModel.setSelectedType(null) }
                        )
                    }
                    items(CANONICAL_QUEST_TYPES, key = { it.name }) { type ->
                        QuestTypeFilterChip(
                            label = type.label,
                            count = typeCounts[type] ?: 0,
                            iconRes = type.icon,
                            selected = selectedType == type,
                            onClick = {
                                viewModel.setSelectedType(if (selectedType == type) null else type)
                            }
                        )
                    }
                }
            }

            if (questList.isEmpty()) {
                item(key = "empty_state") {
                    SettingsEmptyState(
                        title = if (selectedType != null) "No ${selectedType!!.label} quests yet" else "No quests found",
                        subtitle = if (searchQuery.isNotBlank()) {
                            "No quests match \"$searchQuery\"."
                        } else if (selectedType != null) {
                            "Tap ${labels.addQuest} below to create a ${selectedType!!.label} quest — or add one in QuestBlock to auto-mirror."
                        } else {
                            "Tap ${labels.addQuest} below to create your first quest."
                        }
                    )
                }
            } else if (selectedType != null || sortMode != QuestSortMode.DEFAULT) {
                items(questList, key = { it.id }) { quest ->
                    QuestListCard(
                        quest = quest,
                        todayStr = todayStr,
                        onClick = { navHostController.navigate("${RootRoute.ViewQuest.route}${quest.id}") },
                        onQuickComplete = { viewModel.quickCompleteQuest(quest) },
                        onToggleStep = { idx -> viewModel.toggleRoutineStepInline(quest, idx) },
                    )
                }
            } else {
                CANONICAL_QUEST_TYPES.forEach { type ->
                    val group = questList.filter { it.canonicalQuestType() == type }
                    if (group.isNotEmpty()) {
                        val groupDone = group.count { it.last_completed_on == todayStr }
                        item(key = "hdr_${type.name}") {
                            QuestTypeGroupHeader(
                                type = type,
                                doneCount = groupDone,
                                totalCount = group.size,
                                showProgress = type == IntegrationId.DAILY
                            )
                        }
                        items(group, key = { it.id }) { quest ->
                            QuestListCard(
                                quest = quest,
                                todayStr = todayStr,
                                onClick = { navHostController.navigate("${RootRoute.ViewQuest.route}${quest.id}") },
                                onQuickComplete = { viewModel.quickCompleteQuest(quest) },
                                onToggleStep = { idx -> viewModel.toggleRoutineStepInline(quest, idx) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestTypeFilterChip(
    label: String,
    count: Int,
    iconRes: Int?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val bg = if (selected) colors.primary.copy(alpha = 0.16f) else colors.surface
    val border = if (selected) colors.primary else colors.outline.copy(alpha = 0.28f)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        modifier = Modifier
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (iconRes != null) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(5.dp))
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) colors.primary else colors.onSurface
            )
            if (count > 0) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (selected) colors.primary else colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun QuestTypeGroupHeader(
    type: IntegrationId,
    doneCount: Int,
    totalCount: Int,
    showProgress: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(type.icon),
                    contentDescription = type.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
                Text(
                    text = "${type.label} Quests",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )
            }
            Text(
                text = if (showProgress) "$doneCount/$totalCount done today" else "$totalCount",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary
            )
        }
        if (showProgress && totalCount > 0) {
            LinearProgressIndicator(
                progress = { (doneCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = colors.primary,
                trackColor = colors.surfaceVariant
            )
        }
    }
}

@Composable
fun QuestListCard(
    quest: CommonQuestInfo,
    todayStr: String = getCurrentDate(),
    onClick: () -> Unit,
    onQuickComplete: (() -> Unit)? = null,
    onToggleStep: ((Int) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val type = quest.canonicalQuestType()
    val detailTag = remember(quest.id, quest.quest_json, quest.selected_days, quest.integration_id, quest.completionStreak) {
        quest.questTypeDetailTag()
    }
    val routineSteps = remember(quest.id, quest.quest_json) { quest.routineStepsList() }
    val checkedToday = remember(quest.id, quest.quest_json, todayStr) { quest.routineCheckedStepsToday(todayStr) }
    val overdue = isQuestOverdue(quest)
    val doneToday = quest.last_completed_on == todayStr

    SettingsSectionCard(
        accentBorder = when {
            doneToday -> Color(0xFF4CAF50).copy(alpha = 0.45f)
            overdue -> colors.error.copy(alpha = 0.55f)
            else -> null
        },
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceVariant)
                    .border(1.dp, colors.primary.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            ) {
                Image(
                    painter = painterResource(type.icon),
                    contentDescription = type.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = quest.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (doneToday) colors.onSurfaceVariant else colors.onSurface,
                    textDecoration = if (doneToday) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = type.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primary
                    )
                    if (!detailTag.isNullOrBlank()) {
                        Text(
                            text = "· $detailTag",
                            fontSize = 11.sp,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            SettingsBadge(text = "+${quest.reward} GC", color = colors.primary)

            // Inline quick-check button for non-Focus quests (Focus launches Pomodoro via tap)
            if (doneToday) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Done",
                    tint = Color(0xFF4CAF50),
                    modifier = Modifier.size(26.dp)
                )
            } else if (type != IntegrationId.DEEP_FOCUS && (type != IntegrationId.ROUTINE || routineSteps.isEmpty()) && onQuickComplete != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, colors.primary, CircleShape)
                        .background(colors.primary.copy(alpha = 0.10f))
                        .clickable { onQuickComplete() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Complete quest",
                        tint = colors.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Inline Challenge Progress Bar
        if (type == IntegrationId.CHALLENGE) {
            val target = quest.challengeTargetDays()
            val frac = (quest.completionStreak.toFloat() / target.toFloat()).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { frac },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape),
                color = colors.primary,
                trackColor = colors.surfaceVariant
            )
        }

        // Inline Routine Step Checklist (check off directly from the Quest Board!)
        if (type == IntegrationId.ROUTINE && routineSteps.isNotEmpty() && !doneToday) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceVariant.copy(alpha = 0.35f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                routineSteps.forEachIndexed { idx, step ->
                    val stepDone = idx in checkedToday
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onToggleStep?.invoke(idx) }
                            .padding(vertical = 3.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (stepDone) colors.primary else Color.Transparent)
                                .border(1.5.dp, if (stepDone) colors.primary else colors.outline, RoundedCornerShape(5.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (stepDone) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                        Text(
                            text = step,
                            fontSize = 12.sp,
                            color = if (stepDone) colors.onSurfaceVariant else colors.onSurface,
                            textDecoration = if (stepDone) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (quest.category.isNotBlank() || quest.completionStreak > 0 || overdue) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (quest.category.isNotBlank()) {
                    QuestCategoryBadge(quest.category, quest.categoryColor)
                }
                if (quest.completionStreak > 0) {
                    QuestStreakBadge(quest.completionStreak)
                }
                if (overdue) {
                    OverdueBadge()
                }
            }
        }

        val timeText = if (quest.time_range.size >= 2) {
            if (quest.time_range[0] == 0 && quest.time_range[1] == 24) {
                "All day"
            } else {
                "${formatHour(quest.time_range[0])} - ${formatHour(quest.time_range[1])}"
            }
        } else {
            "All day"
        }

        val daysText = if (quest.selected_days.size == 7) {
            "Every day"
        } else if (quest.selected_days.isEmpty()) {
            "Flexible"
        } else {
            quest.selected_days.joinToString(", ") { it.name.take(3) }
        }

        Text(
            text = "$timeText · $daysText",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant
        )
    }
}
