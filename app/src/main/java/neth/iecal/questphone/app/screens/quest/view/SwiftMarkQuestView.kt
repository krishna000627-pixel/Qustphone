package neth.iecal.questphone.app.screens.quest.view

import android.app.Application
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsBadge
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import neth.iecal.questphone.app.screens.components.TopBarActions
import neth.iecal.questphone.app.screens.quest.view.components.MdPad
import neth.iecal.questphone.app.screens.quest.view.dialogs.QuestSkipperDialog
import neth.iecal.questphone.app.theme.LocalCustomTheme
import neth.iecal.questphone.app.theme.smoothYellow
import neth.iecal.questphone.data.CommonQuestInfo
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.StatsRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import nethical.questphone.core.core.utils.VibrationHelper
import nethical.questphone.core.core.utils.formatHour
import nethical.questphone.data.game.InventoryItem
import nethical.questphone.data.xpToRewardForQuest
import javax.inject.Inject

@HiltViewModel
class SwiftMarkQuestViewVModel @Inject constructor (questRepository: QuestRepository,
                                                    userRepository: UserRepository, statsRepository: StatsRepository,
                                                    application: Application
) : ViewQuestVM(questRepository, userRepository, statsRepository, application)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwiftMarkQuestView(
    commonQuestInfo: CommonQuestInfo,
    viewModel: SwiftMarkQuestViewVModel = hiltViewModel()
) {
    val cs = MaterialTheme.colorScheme
    val isQuestComplete by viewModel.isQuestComplete.collectAsState()
    val isInTimeRange by viewModel.isInTimeRange.collectAsState()
    val coins by viewModel.coins.collectAsState()
    val scrollState = rememberScrollState()
    val hideStartQuestBtn = isQuestComplete || !isInTimeRange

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
                        onClick = {
                            VibrationHelper.vibrate(100)
                            viewModel.saveMarkedQuestToDb()
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(text = "Mark as Complete", fontWeight = FontWeight.SemiBold)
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
                                else -> "Swift Mark"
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
