package neth.iecal.questphone.app.screens.quest.view

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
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
import org.json.JSONObject
import javax.inject.Inject

@HiltViewModel
class SwiftMarkQuestViewVModel @Inject constructor(
    questRepository: QuestRepository,
    userRepository: UserRepository,
    statsRepository: StatsRepository,
    application: Application
) : ViewQuestVM(questRepository, userRepository, statsRepository, application)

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

    val typedMeta = remember(commonQuestInfo.quest_json) {
        runCatching { JSONObject(commonQuestInfo.quest_json) }.getOrNull()
    }
    val routineSteps = remember(typedMeta) {
        val arr = typedMeta?.optJSONArray("steps")
        if (arr != null) List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() } else emptyList()
    }
    val challengeDays = remember(typedMeta) { typedMeta?.optInt("challengeDays", 0) ?: 0 }
    var checkedSteps by remember(commonQuestInfo.id) { mutableStateOf(setOf<Int>()) }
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
                            viewModel.saveMarkedQuestToDb()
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
                                        checkedSteps = if (idx in checkedSteps) checkedSteps - idx else checkedSteps + idx
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = done,
                                    onCheckedChange = if (isQuestComplete) null else { checked ->
                                        checkedSteps = if (checked) checkedSteps + idx else checkedSteps - idx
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
