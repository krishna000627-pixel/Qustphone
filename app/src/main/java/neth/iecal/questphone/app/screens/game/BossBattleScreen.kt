package neth.iecal.questphone.app.screens.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import neth.iecal.questphone.app.screens.etc.SettingsBadge
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import nethical.questphone.core.core.utils.getCurrentDate
import java.time.LocalDate
import java.time.temporal.IsoFields
import javax.inject.Inject

data class BossData(
    val name: String,
    val emoji: String = "",
    val description: String,
    val hpMax: Int,
    val reward: Int,
    val xpReward: Int,
    val penaltyCoins: Int
)

private val BOSSES = listOf(
    BossData("The Procrastinator", "", "Feeds on wasted hours. Slay it by completing all quests this week.", 100, 500, 300, 150),
    BossData("Shadow of Distraction", "", "Watches you scroll. Close it by hitting your screen time limit every day.", 120, 600, 350, 180),
    BossData("The Sloth King", "", "Rules over inertia. Defeat him by maintaining your streak all 7 days.", 80, 400, 250, 100),
    BossData("Exam Demon", "", "Emerges before every test. Beat him by completing all study quests this week.", 150, 700, 400, 200),
    BossData("The Midnight Owl", "", "Drains your sleep. Defeat by finishing all quests before 9 PM every day.", 90, 450, 280, 120),
)

@HiltViewModel
class BossBattleViewModel @Inject constructor(
    val userRepository: UserRepository,
    val questRepository: QuestRepository
) : ViewModel() {

    private val _boss = MutableStateFlow<BossData?>(null)
    val boss = _boss.asStateFlow()

    private val _bossHp = MutableStateFlow(100)
    val bossHp = _bossHp.asStateFlow()

    private val _questsCompleted = MutableStateFlow(0)
    val questsCompleted = _questsCompleted.asStateFlow()

    private val _questsTotal = MutableStateFlow(0)
    val questsTotal = _questsTotal.asStateFlow()

    private val _alreadyDefeated = MutableStateFlow(false)
    val alreadyDefeated = _alreadyDefeated.asStateFlow()

    private val _victory = MutableStateFlow(false)
    val victory = _victory.asStateFlow()

    init { viewModelScope.launch { load() } }

    private suspend fun load() {
        val u = userRepository.userInfo
        val thisWeek = getIsoWeek()

        val weekNum = LocalDate.now().get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        val boss = BOSSES[weekNum % BOSSES.size]
        _boss.value = boss
        _bossHp.value = boss.hpMax

        _alreadyDefeated.value = u.lastBossBattleWeek == thisWeek && u.bossDefeatedCount > 0

        val today = getCurrentDate()
        val allQuests = questRepository.getAllQuests().first()
        val todayQuests = allQuests.filter { !it.is_destroyed }
        val completedToday = todayQuests.count { it.last_completed_on == today }

        _questsTotal.value = todayQuests.size
        _questsCompleted.value = completedToday

        val dmgPerQuest = if (todayQuests.isNotEmpty()) boss.hpMax / todayQuests.size else 0
        val currentHp = (boss.hpMax - (completedToday * dmgPerQuest)).coerceAtLeast(0)
        _bossHp.value = currentHp

        if (currentHp == 0 && u.lastBossBattleWeek != thisWeek) {
            _victory.value = true
        }
    }

    fun claimVictory() {
        val boss = _boss.value ?: return
        val u = userRepository.userInfo
        u.lastBossBattleWeek = getIsoWeek()
        u.bossDefeatedCount++
        userRepository.addCoins(boss.reward, "Boss Battle victory - ${boss.name}")
        userRepository.addXp(boss.xpReward)
        userRepository.saveUserInfo()
        _victory.value = false
        _alreadyDefeated.value = true
    }

    private fun getIsoWeek(): String {
        val date = LocalDate.now()
        val week = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        val year = date.get(IsoFields.WEEK_BASED_YEAR)
        return "$year-W$week"
    }
}

@Composable
fun BossBattleScreen(navController: NavController, vm: BossBattleViewModel = hiltViewModel()) {
    val cs = MaterialTheme.colorScheme
    val boss by vm.boss.collectAsState()
    val hp by vm.bossHp.collectAsState()
    val qDone by vm.questsCompleted.collectAsState()
    val qTotal by vm.questsTotal.collectAsState()
    val defeated by vm.alreadyDefeated.collectAsState()
    val victory by vm.victory.collectAsState()

    val hpFraction = if (boss != null && boss!!.hpMax > 0) hp.toFloat() / boss!!.hpMax else 1f
    val hpColor = when {
        hpFraction > 0.6f -> cs.primary
        hpFraction > 0.3f -> cs.tertiary
        else -> cs.error
    }

    if (victory && boss != null) {
        VictoryDialog(boss = boss!!, onClaim = { vm.claimVictory() })
    }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            SettingsTopBar(
                title = "Weekly Boss",
                subtitle = if (defeated) "Defeated this week" else "Active encounter",
                onBack = { navController.popBackStack() }
            )
        }
    ) { padding ->
        boss?.let { b ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
            ) {
                item {
                    SettingsSectionCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(if (defeated) cs.primaryContainer else cs.errorContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (defeated) Icons.Rounded.EmojiEvents else Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = if (defeated) cs.onPrimaryContainer else cs.onErrorContainer,
                                    modifier = Modifier.size(34.dp)
                                )
                            }

                            Text(
                                text = b.name,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface,
                                textAlign = TextAlign.Center
                            )

                            Text(
                                text = b.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(4.dp))

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "BOSS HP",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = hpColor
                                    )
                                    Text(
                                        text = "$hp / ${b.hpMax}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = hpColor
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { hpFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp)),
                                    color = hpColor,
                                    trackColor = cs.surfaceContainerHighest,
                                    strokeCap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }

                item {
                    SettingsSectionHeader("Battle Progress")
                    SettingsSectionCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Today's Damage",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface
                                )
                                SettingsBadge(
                                    text = "${b.hpMax - hp} DMG",
                                    containerColor = cs.primaryContainer,
                                    contentColor = cs.onPrimaryContainer
                                )
                            }
                            Text(
                                text = "$qDone of $qTotal quests completed today.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                            Text(
                                text = "Complete all quests every day this week to slay the boss.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    SettingsSectionHeader("Stakes")
                    SettingsSectionCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.MonetizationOn, null, tint = cs.primary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "+${b.reward} Coins on victory",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = cs.onSurface
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Star, null, tint = cs.secondary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "+${b.xpReward} XP on victory",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = cs.onSurface
                                )
                            }
                            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Warning, null, tint = cs.error, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Penalty if failed: -${b.penaltyCoins} coins",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.error
                                )
                            }
                        }
                    }
                }

                if (defeated) {
                    item {
                        Surface(
                            color = cs.primaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = cs.onPrimaryContainer
                                )
                                Text(
                                    text = "Boss defeated this week. Come back next week for a new challenge.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = cs.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VictoryDialog(boss: BossData, onClaim: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = {},
        containerColor = cs.surfaceContainerHigh,
        icon = {
            Icon(
                imageVector = Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "Boss Defeated",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "You slayed ${boss.name}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "+${boss.reward} Coins  |  +${boss.xpReward} XP",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = cs.primary
                )
            }
        },
        confirmButton = {
            Button(onClick = onClaim, shape = RoundedCornerShape(10.dp)) {
                Text("Claim Rewards")
            }
        }
    )
}
