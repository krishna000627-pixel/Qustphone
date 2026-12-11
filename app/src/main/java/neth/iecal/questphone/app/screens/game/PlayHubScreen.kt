package neth.iecal.questphone.app.screens.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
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
import neth.iecal.questphone.R
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.app.screens.etc.SettingsBadge
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.app.theme.LocalCustomTheme
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import nethical.questphone.core.core.utils.getCurrentDate
import java.time.LocalDate
import java.time.temporal.IsoFields
import javax.inject.Inject

data class PlayHubState(
    val bossName: String = "",
    val bossRank: String = "WEEKLY BOSS",
    val bossHpFraction: Float = 1f,
    val bossDefeated: Boolean = false,
    val rivalName: String = "",
    val yourQuestsToday: Int = 0,
    val rivalQuestsToday: Int = 0,
    val totalQuests: Int = 0,
    val isWinningRival: Boolean = false,
    val productivityScore: Int = 0,
    val productivityGrade: String = "?",
    val weeklyGrade: String = "?"
)

@HiltViewModel
class PlayHubViewModel @Inject constructor(
    val userRepository: UserRepository,
    val questRepository: QuestRepository
) : ViewModel() {

    private val _state = MutableStateFlow(PlayHubState())
    val state = _state.asStateFlow()

    init { viewModelScope.launch { load() } }

    private suspend fun load() {
        val u = userRepository.userInfo
        val today = getCurrentDate()
        val allQuests = questRepository.getAllQuests().first()
        val active = allQuests.filter { !it.is_destroyed }
        val total = active.size
        val yourDone = active.count { it.last_completed_on == today }

        val weekNum = LocalDate.now().get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        val bossList = listOf(
            "The Procrastinator" to "TIER V WYRM",
            "Shadow of Distraction" to "TIER IV PHANTOM",
            "The Sloth King" to "TIER V SOVEREIGN",
            "Exam Demon" to "TIER V OVERLORD",
            "The Midnight Owl" to "TIER III SPECTER"
        )
        val boss = bossList[weekNum % bossList.size]
        val bossHpMax = 100
        val dmgPerQuest = if (total > 0) bossHpMax / total else 0
        val bossHp = (bossHpMax - yourDone * dmgPerQuest).coerceAtLeast(0)
        val bossDefeated = u.lastBossBattleWeek == run {
            val year = LocalDate.now().get(IsoFields.WEEK_BASED_YEAR)
            "$year-W$weekNum"
        }

        val seed = today.hashCode().toLong()
        val rivalDone = ((total * (0.6f + (seed % 100) / 333f)).toInt()).coerceIn(0, total)

        val questPct = if (total > 0) yourDone.toFloat() / total else 0f
        val score = (questPct * 40 + minOf(u.streak.currentStreak, 10)).toInt()
        val grade = when {
            score >= 90 -> "S"; score >= 80 -> "A"; score >= 65 -> "B"
            score >= 50 -> "C"; score >= 35 -> "D"; else -> "F"
        }

        _state.value = PlayHubState(
            bossName = boss.first,
            bossRank = boss.second,
            bossHpFraction = bossHp.toFloat() / bossHpMax,
            bossDefeated = bossDefeated,
            rivalName = u.rivalName,
            yourQuestsToday = yourDone,
            rivalQuestsToday = rivalDone,
            totalQuests = total,
            isWinningRival = yourDone >= rivalDone,
            productivityScore = score,
            productivityGrade = grade,
            weeklyGrade = grade
        )
    }
}

@Composable
fun PlayHubScreen(navController: NavController, vm: PlayHubViewModel = hiltViewModel()) {
    val s by vm.state.collectAsState()
    val labels = LocalCustomTheme.current.labels
    val cs = MaterialTheme.colorScheme

    Scaffold(
        containerColor = cs.background,
        topBar = {
            SettingsTopBar(
                title = labels.ascension,
                subtitle = "Bosses, Rival & Trials",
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
            contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
        ) {
            item {
                PlaySurfaceCard(
                    onClick = { navController.navigate(RootRoute.BossBattle.route) },
                    accent = cs.error
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "WEEKLY BOSS",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.error
                                )
                                Text(
                                    text = s.bossRank,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            Text(
                                text = s.bossName.ifBlank { "Weekly Encounter" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface
                            )
                            if (s.bossDefeated) {
                                SettingsBadge(
                                    text = "Defeated this week",
                                    containerColor = cs.primaryContainer,
                                    contentColor = cs.onPrimaryContainer
                                )
                            } else {
                                LinearProgressIndicator(
                                    progress = { s.bossHpFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = cs.error,
                                    trackColor = cs.surfaceContainerHighest,
                                    strokeCap = StrokeCap.Round
                                )
                                Text(
                                    text = "${(s.bossHpFraction * 100).toInt()}% HP remaining",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.errorContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_qp_ascension),
                                contentDescription = "Boss Battle",
                                tint = cs.onErrorContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            item {
                val rivalAccent = if (s.isWinningRival) cs.primary else cs.error
                PlaySurfaceCard(
                    onClick = { navController.navigate(RootRoute.RivalScreen.route) },
                    accent = rivalAccent
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "RIVAL DUEL · ${s.rivalName.ifBlank { "Challenger" }}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = rivalAccent
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${s.yourQuestsToday}",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (s.isWinningRival) cs.primary else cs.onSurface
                                    )
                                    Text("You", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                }
                                Text("vs", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${s.rivalQuestsToday}",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (!s.isWinningRival) cs.error else cs.onSurface
                                    )
                                    Text("Rival", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                }
                                Text(
                                    text = "/ ${s.totalQuests} today",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_qp_profile),
                            contentDescription = "Rival",
                            tint = rivalAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val scoreColor = gradeColor(s.productivityGrade, cs)
                    PlaySurfaceCard(
                        onClick = { navController.navigate(RootRoute.ProductivityScore.route) },
                        accent = scoreColor,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_qp_analytics),
                                contentDescription = "Score",
                                tint = scoreColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "${s.productivityScore}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = scoreColor
                            )
                            Text("Today's Score", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            Text(
                                text = "Grade ${s.productivityGrade}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = scoreColor
                            )
                        }
                    }

                    val weeklyColor = gradeColor(s.weeklyGrade, cs)
                    PlaySurfaceCard(
                        onClick = { navController.navigate(RootRoute.WeeklyReport.route) },
                        accent = cs.primary,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_qp_focus),
                                contentDescription = "Weekly Report",
                                tint = cs.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = s.weeklyGrade,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = weeklyColor
                            )
                            Text("Weekly Grade", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            Text(
                                text = "Open Report",
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.primary
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PlaySurfaceCard(
                        onClick = { navController.navigate(RootRoute.Store.route) },
                        accent = cs.primary,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_qp_store),
                                contentDescription = labels.store,
                                tint = cs.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = labels.store,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface
                            )
                            Text(
                                text = "Themes & items",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }

                    PlaySurfaceCard(
                        onClick = { navController.navigate(RootRoute.StatsHub.route) },
                        accent = cs.secondary,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_qp_analytics),
                                contentDescription = labels.analytics,
                                tint = cs.secondary,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = labels.analytics,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface
                            )
                            Text(
                                text = "Usage & records",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun gradeColor(grade: String, cs: ColorScheme): Color = when (grade) {
    "S", "A" -> cs.primary
    "B" -> cs.secondary
    "C" -> cs.tertiary
    else -> cs.error
}

@Composable
private fun PlaySurfaceCard(
    onClick: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier.fillMaxWidth(),
    content: @Composable ColumnScope.() -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            content = content
        )
    }
}
