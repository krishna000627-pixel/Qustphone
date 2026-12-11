package neth.iecal.questphone.app.screens.quest.setup

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import neth.iecal.questphone.app.screens.etc.SettingsBadge
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsToggleRow
import neth.iecal.questphone.app.screens.quest.setup.components.AutoDestruct
import neth.iecal.questphone.app.screens.quest.setup.components.SelectDaysOfWeek
import neth.iecal.questphone.app.screens.quest.setup.components.SetTimeRange
import neth.iecal.questphone.data.QuestInfoState
import nethical.questphone.core.core.utils.formatHour

@Composable
fun CommonSetBaseQuest(
    createdOnDate: String,
    questInfoState: QuestInfoState,
    isTimeRangeSupported: Boolean = true,
    onAdvancedMdEditor: () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    var statExpanded by remember { mutableStateOf(false) }
    val totalStats = questInfoState.statReward1 + questInfoState.statReward2 +
        questInfoState.statReward3 + questInfoState.statReward4

    // Normalize legacy default (e.g. 5) onto QuestBlock's unified 10 / 25 / 50 tiers
    LaunchedEffect(Unit) {
        if (questInfoState.reward !in setOf(10, 25, 50)) {
            questInfoState.reward = when {
                questInfoState.reward >= 35 -> 50
                questInfoState.reward >= 15 -> 25
                else -> 10
            }
        }
    }

    // Section 1: Quest Details
    SettingsSectionHeader("Quest Details")
    SettingsSectionCard {
        OutlinedTextField(
            value = questInfoState.title,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            onValueChange = { questInfoState.title = it },
            label = { Text("Quest Title") },
            placeholder = { Text("e.g. Study Physics Chapter 5") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = questInfoState.instructions,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            onValueChange = { questInfoState.instructions = it },
            label = { Text("Instructions (optional)") },
            placeholder = { Text("Steps, notes, or checklist for completing this quest") },
            shape = RoundedCornerShape(12.dp),
            minLines = 3,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onAdvancedMdEditor) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Markdown Editor",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Open Markdown Editor", fontSize = 12.sp)
            }
        }
    }

    // Section 2: Schedule
    SettingsSectionHeader("Schedule")
    SettingsSectionCard {
        SelectDaysOfWeek(questInfoState)

        if (isTimeRangeSupported) {
            HorizontalDivider(color = colors.outline.copy(alpha = 0.14f))
            SetTimeRange(questInfoState)
        }

        HorizontalDivider(color = colors.outline.copy(alpha = 0.14f))
        AutoDestruct(questInfoState)
    }

    // Section 3: Rewards & Rules (Unified QuestBlock Easy +10 / Medium +25 / Hard +50)
    SettingsSectionHeader("Rewards & Rules")
    SettingsSectionCard {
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
                    Triple(10, "Easy", "+10 GC"),
                    Triple(25, "Medium", "+25 GC"),
                    Triple(50, "Hard", "+50 GC"),
                ).forEach { (coins, name, rewardLbl) ->
                    val selected = questInfoState.reward == coins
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
                            .clickable { questInfoState.reward = coins }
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

        val windowLabel = if (questInfoState.initialTimeRange.size >= 2) {
            if (questInfoState.initialTimeRange[0] == 0 && questInfoState.initialTimeRange[1] == 24) {
                "all day"
            } else {
                "${formatHour(questInfoState.initialTimeRange[0])} to ${formatHour(questInfoState.initialTimeRange[1])}"
            }
        } else {
            "the active window"
        }

        SettingsToggleRow(
            title = "HardLock Mode",
            subtitle = "Blocks distracting apps ($windowLabel) until this quest is complete. Coins cannot unlock apps during HardLock.",
            checked = questInfoState.isHardLock,
            onCheckedChange = { questInfoState.isHardLock = it }
        )

        HorizontalDivider(color = colors.outline.copy(alpha = 0.14f))

        // Stat Rewards Accordion
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { statExpanded = !statExpanded }
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Stat Rewards", style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(
                    "Attribute points awarded on completion",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (totalStats > 0) {
                    SettingsBadge(text = "+$totalStats pts")
                }
                Icon(
                    imageVector = if (statExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant
                )
            }
        }

        if (statExpanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StatRow("Strength", questInfoState.statReward1) { questInfoState.statReward1 = it }
                StatRow("Intelligence", questInfoState.statReward2) { questInfoState.statReward2 = it }
                StatRow("Focus", questInfoState.statReward3) { questInfoState.statReward3 = it }
                StatRow("Discipline", questInfoState.statReward4) { questInfoState.statReward4 = it }
            }
        }
    }
}

@Composable
private fun StatRow(name: String, value: Int, onValueChange: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedIconButton(
                onClick = { if (value > 0) onValueChange(value - 1) },
                modifier = Modifier.size(30.dp)
            ) {
                Text("-", fontSize = 16.sp, color = colors.onSurface)
            }
            Text(
                text = "$value",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.primary,
                modifier = Modifier.width(26.dp),
                textAlign = TextAlign.Center
            )
            OutlinedIconButton(
                onClick = { onValueChange(value + 1) },
                modifier = Modifier.size(30.dp)
            ) {
                Text("+", fontSize = 16.sp, color = colors.onSurface)
            }
        }
    }
}
