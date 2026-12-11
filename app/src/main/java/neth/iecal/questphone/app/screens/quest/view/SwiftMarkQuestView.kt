package neth.iecal.questphone.app.screens.quest.view

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import neth.iecal.questphone.app.screens.components.TopBarActions
import neth.iecal.questphone.app.screens.etc.SettingsBadge
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.quest.view.components.MdPad
import neth.iecal.questphone.app.screens.quest.view.dialogs.QuestSkipperDialog
import neth.iecal.questphone.app.theme.smoothYellow
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.StatsRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.core.rules.UnifiedRulesStore
import neth.iecal.questphone.core.sync.QuestBlockBridge
import neth.iecal.questphone.data.CommonQuestInfo
import nethical.questphone.core.core.utils.VibrationHelper
import nethical.questphone.core.core.utils.formatHour
import nethical.questphone.core.core.utils.getCurrentDate
import nethical.questphone.data.BaseIntegrationId
import nethical.questphone.data.game.InventoryItem
import nethical.questphone.data.xpToRewardForQuest
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject

@HiltViewModel
class SwiftMarkQuestViewVModel @Inject constructor(
    questRepository: QuestRepository,
    userRepository: UserRepository,
    statsRepository: StatsRepository,
    application: Application
) : ViewQuestVM(questRepository, userRepository, statsRepository, application) {

    fun persistRoutineCheckedSteps(quest: CommonQuestInfo, checked: Set<Int>) {
        val today = getCurrentDate()
        val obj = runCatching {
            if (quest.quest_json.isNotBlank()) JSONObject(quest.quest_json) else JSONObject()
        }.getOrDefault(JSONObject())
        val arr = JSONArray()
        checked.sorted().forEach { arr.put(it) }
        obj.put("checkedSteps", arr)
        obj.put("checkedDate", today)
        quest.quest_json = obj.toString()
        quest.last_updated = System.currentTimeMillis()
        viewModelScope.launch {
            questRepository.updateQuest(quest)
            val appCtx = getApplication<Application>()
            neth.iecal.questphone.core.sync.AutoMirrorEngine.recordQuestUpdated(appCtx, quest.title)
            neth.iecal.questphone.core.sync.AutoMirrorEngine.notifyLocalChange(appCtx)
        }
    }

    fun completeTypedQuest(quest: CommonQuestInfo, autoArchiveOneTime: Boolean) {
        if (quest.integration_id == BaseIntegrationId.CHALLENGE ||
            quest.integration_id == BaseIntegrationId.DAILY ||
            quest.integration_id == BaseIntegrationId.WEEKLY ||
            quest.integration_id == BaseIntegrationId.ROUTINE
        ) {
            quest.completionStreak = quest.completionStreak + 1
        }
        if (quest.integration_id == BaseIntegrationId.ONE_TIME && autoArchiveOneTime) {
            quest.is_destroyed = true
        }
        commonQuestInfo = quest
        saveMarkedQuestToDb()
        val appCtx = getApplication<Application>()
        neth.iecal.questphone.core.sync.AutoMirrorEngine.recordQuestUpdated(appCtx, quest.title)
        neth.iecal.questphone.core.sync.AutoMirrorEngine.notifyLocalChange(appCtx)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwiftMarkQuestView(
    commonQuestInfo: CommonQuestInfo,
    viewModel: SwiftMarkQuestViewVModel = hiltViewModel()
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val isQuestComplete by viewModel.isQuestComplete.collectAsState()
    val isInTimeRange by viewModel.isInTimeRange.collectAsState()
    val coins by viewModel.coins.collectAsState()
    val scrollState = rememberScrollState()
    val hideStartQuestBtn = isQuestComplete || !isInTimeRange
    val todayStr = remember { getCurrentDate() }

    val typedMeta = remember(commonQuestInfo.quest_json) {
        runCatching { JSONObject(commonQuestInfo.quest_json) }.getOrNull()
    }
    val routineSteps = remember(typedMeta) {
        val arr = typedMeta?.optJSONArray("steps")
        if (arr != null) List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() } else emptyList()
    }
    val challengeDays = remember(typedMeta) { typedMeta?.optInt("challengeDays", 0) ?: 0 }
    val autoArchiveOneTime = remember(typedMeta) { typedMeta?.optBoolean("autoArchive", true) ?: true }

    val initialChecked = remember(commonQuestInfo.id, typedMeta, todayStr) {
        if (typedMeta?.optString("checkedDate") == todayStr) {
            val arr = typedMeta.optJSONArray("checkedSteps")
            if (arr != null) (0 until arr.length()).map { arr.optInt(it, -1) }.filter { it >= 0 }.toSet()
            else emptySet()
        } else emptySet()
    }
    var checkedSteps by remember(commonQuestInfo.id) { mutableStateOf(initialChecked) }
    val allRoutineStepsChecked = routineSteps.isEmpty() || checkedSteps.size >= routineSteps.size

    val typeBadgeLabel = when (commonQuestInfo.integration_id) {
        BaseIntegrationId.DAILY -> "Daily"
        BaseIntegrationId.WEEKLY -> "Weekly"
        BaseIntegrationId.CHALLENGE -> if (challengeDays > 0) "${challengeDays}d Challenge" else "Challenge"
        BaseIntegrationId.ROUTINE -> "Routine"
        BaseIntegrationId.ONE_TIME -> "One-time"
        else -> "Quest"
    }

    LaunchedEffect(Unit) {
        viewModel.setCommonQuest(commonQuestInfo)
    }

    Scaffold(
        modifier = Modifier.safeDrawingPadding(),
        containerColor = cs.background,
        topBar = {
            TopAppBar(
                title = {},
                colors = TopAppBarDefaults.topAppBarColors(containerColor = cs.background),
                actions = {
                    TopBarActions(coins, 0, isCoinsVisible = true)
                }
            )
        },
        floatingActionButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isQuestComplete && viewModel.getInventoryItemCount(InventoryItem.QUEST_SKIPPER) > 0) {
                    Surface(
                        onClick = {
                            VibrationHelper.vibrate(50)
                            viewModel.isQuestSkippedDialogVisible.value = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = cs.surfaceContainerHigh,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f))
                    ) {
                        Image(
                            painter = painterResource(nethical.questphone.data.R.drawable.quest_skipper),
                            contentDescription = "Use quest skipper",
                            modifier = Modifier
                                .padding(10.dp)
                                .size(26.dp)
                        )
                    }
                }
                if (!hideStartQuestBtn) {
                    Button(
                        enabled = allRoutineStepsChecked,
                        onClick = {
                            VibrationHelper.vibrate(100)
                            if (routineSteps.isNotEmpty()) {
                                val allIdx = routineSteps.indices.toSet()
                                checkedSteps = allIdx
                                viewModel.persistRoutineCheckedSteps(commonQuestInfo, allIdx)
                            }
                            viewModel.completeTypedQuest(commonQuestInfo, autoArchiveOneTime)
                            val qTypeName = commonQuestInfo.integration_id.name.lowercase()
                            if (commonQuestInfo.integration_id == BaseIntegrationId.ROUTINE) {
                                UnifiedRulesStore.markRoutineDoneDate(ctx, getCurrentDate())
                            }
                            QuestBlockBridge.broadcastCompletion(ctx, qTypeName, commonQuestInfo.title)
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = if (allRoutineStepsChecked) "Mark as Complete" else "Tick All Steps (${checkedSteps.size}/${routineSteps.size})",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        QuestSkipperDialog(viewModel)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SettingsSectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = commonQuestInfo.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            textDecoration = if (hideStartQuestBtn) TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f)
                        )
                        SettingsBadge(
                            text = when {
                                isQuestComplete -> "Completed"
                                !isInTimeRange -> "Outside Window"
                                else -> typeBadgeLabel
                            },
                            color = if (isQuestComplete) cs.primary else cs.onSurfaceVariant
                        )
                    }

                    val baseXp = xpToRewardForQuest(viewModel.level)
                    val hasBooster = !isQuestComplete && viewModel.isBoosterActive(InventoryItem.XP_BOOSTER)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsBadge(
                            text = "+${commonQuestInfo.reward} GC · +$baseXp XP",
                            color = cs.primary
                        )
                        if (hasBooster) {
                            SettingsBadge(text = "+$baseXp XP Boost", color = smoothYellow)
                        }
                    }

                    Text(
                        text = "Window: ${formatHour(commonQuestInfo.time_range[0])} - ${formatHour(commonQuestInfo.time_range[1])}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }

            // Challenge Day Progress Card
            if (commonQuestInfo.integration_id == BaseIntegrationId.CHALLENGE) {
                val target = if (challengeDays > 0) challengeDays else 21
                val currentDay = commonQuestInfo.completionStreak.coerceAtLeast(if (isQuestComplete) 1 else 0)
                val frac = (currentDay.toFloat() / target.toFloat()).coerceIn(0f, 1f)
                SettingsSectionHeader("Challenge Progress")
                SettingsSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Day $currentDay of $target",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface
                        )
                        Text(
                            text = "${(frac * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { frac },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape),
                        color = cs.primary,
                        trackColor = cs.surfaceVariant
                    )
                    Text(
                        text = if (currentDay >= target) {
                            "Challenge milestone reached! Keep going to extend your streak."
                        } else {
                            "${target - currentDay} day(s) remaining to conquer this challenge."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }

            // Persistent Routine Checklist
            if (routineSteps.isNotEmpty()) {
                SettingsSectionHeader("Routine Checklist (${checkedSteps.size}/${routineSteps.size})")
                SettingsSectionCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        routineSteps.forEachIndexed { idx, step ->
                            val done = idx in checkedSteps || isQuestComplete
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isQuestComplete) {
                                        val next = if (idx in checkedSteps) checkedSteps - idx else checkedSteps + idx
                                        checkedSteps = next
                                        viewModel.persistRoutineCheckedSteps(commonQuestInfo, next)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = done,
                                    onCheckedChange = if (isQuestComplete) null else { checked ->
                                        val next = if (checked) checkedSteps + idx else checkedSteps - idx
                                        checkedSteps = next
                                        viewModel.persistRoutineCheckedSteps(commonQuestInfo, next)
                                    }
                                )
                                Text(
                                    text = step,
                                    fontSize = 14.sp,
                                    color = if (done) cs.onSurfaceVariant else cs.onSurface,
                                    textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                                )
                            }
                        }
                    }
                }
            }

            if (commonQuestInfo.instructions.isNotBlank()) {
                SettingsSectionHeader("Instructions")
                SettingsSectionCard {
                    MdPad(commonQuestInfo)
                }
            }

            Spacer(Modifier.height(80.dp))
        }
    }
}
