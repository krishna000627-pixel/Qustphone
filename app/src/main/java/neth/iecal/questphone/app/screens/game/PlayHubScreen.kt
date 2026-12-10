package neth.iecal.questphone.app.screens.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import androidx.compose.ui.unit.sp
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
    val activeChain: String = "",
    val activeChainStep: Int = 0,
    val activeChainTotal: Int = 0,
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

        val chainId = u.activeQuestChainIds.firstOrNull() ?: ""
        val chainTemplates = listOf(
            Triple("morning_warrior", "Morning Warrior", 5),
            Triple("deep_focus", "Deep Focus Initiate", 5),
            Triple("strength_arc", "Strength Arc", 5)
        )
        val chain = chainTemplates.find { it.first == chainId }
        val chainStep = if (chain != null) {
            active.count { q -> q.title.isNotBlank() && q.last_completed_on != "0001-01-01" }
                .coerceIn(0, chain.third)
        } else 0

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
            activeChain = chain?.second ?: "",
            activeChainStep = chainStep,
            activeChainTotal = chain?.third ?: 0,
            weeklyGrade = grade
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayHubScreen(navController: NavController, vm: PlayHubViewModel = hiltViewModel()) {
    val s by vm.state.collectAsState()
    val customTheme = LocalCustomTheme.current
    val labels = customTheme.labels
    val colors = MaterialTheme.colorScheme

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = labels.ascension,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onBackground
                        )
                        Text(
                            text = "Campaign, Bosses & Trials",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background)
            )
        },
        containerColor = colors.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            // Boss Battle
            item {
                PlaySurfaceCard(
                    onClick = { navController.navigate(RootRoute.BossBattle.route) },
                    accent = colors.error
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
                                    color = colors.error
                                )
                                Text(
                                    text = s.bossRank,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            Text(
                                text = s.bossName.ifBlank { "Weekly Encounter" },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface
                            )
                            if (s.bossDefeated) {
                                Text(
                                    text = "Defeated this week",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF4CAF50),
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else {
                                LinearProgressIndicator(
                                    progress = { s.bossHpFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = colors.error,
                                    trackColor = colors.surfaceVariant,
                                    strokeCap = StrokeCap.Round
                                )
                                Text(
                                    text = "${(s.bossHpFraction * 100).toInt()}% HP remaining",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.error.copy(alpha = 0.14f))
                                .border(1.dp, colors.error.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_qp_ascension),
                                contentDescription = "Boss Battle",
                                tint = colors.error,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            // Rival Duel
            item {
                val rivalAccent = if (s.isWinningRival) Color(0xFF4CAF50) else colors.error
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
                                        color = if (s.isWinningRival) Color(0xFF4CAF50) else colors.onSurface
                                    )
                                    Text("You", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                }
                                Text("vs", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${s.rivalQuestsToday}",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = if (!s.isWinningRival) colors.error else colors.onSurface
                                    )
                                    Text("Rival", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                }
                                Text(
                                    text = "/ ${s.totalQuests} today",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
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

            // Productivity Score + Weekly Report
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val scoreColor = gradeColor(s.productivityGrade)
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
                                color = scoreColor
                            )
                            Text("Today's Score", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            Text(
                                text = "Grade ${s.productivityGrade}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = scoreColor
                            )
                        }
                    }

                    val weeklyColor = gradeColor(s.weeklyGrade)
                    PlaySurfaceCard(
                        onClick = { navController.navigate(RootRoute.WeeklyReport.route) },
                        accent = colors.primary,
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
                                tint = colors.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = s.weeklyGrade,
                                style = MaterialTheme.typography.headlineMedium,
                                color = weeklyColor
                            )
                            Text("Weekly Grade", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            Text(
                                text = "Open Chronicle",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary
                            )
                        }
                    }
                }
            }

            // Quest Chains
            item {
                PlaySurfaceCard(
                    onClick = { navController.navigate(RootRoute.QuestChains.route) },
                    accent = colors.primary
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
                            Text(
                                text = "QUEST CHAINS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary
                            )
                            if (s.activeChain.isNotBlank()) {
                                Text(
                                    text = s.activeChain,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface
                                )
                                LinearProgressIndicator(
                                    progress = { if (s.activeChainTotal > 0) s.activeChainStep.toFloat() / s.activeChainTotal else 0f },
                                    modifier = Modifier
                                        .fillMaxWidth(0.8f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = colors.primary,
                                    trackColor = colors.surfaceVariant,
                                    strokeCap = StrokeCap.Round
                                )
                                Text(
                                    text = "Step ${s.activeChainStep} / ${s.activeChainTotal}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = "No active chain — start a multi-day arc",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open",
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Store + Stats Hub shortcuts
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PlaySurfaceCard(
                        onClick = { navController.navigate(RootRoute.Store.route) },
                        accent = colors.primary,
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
                                tint = colors.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = labels.store,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface
                            )
                            Text(
                                text = "Themes & artifacts",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }

                    PlaySurfaceCard(
                        onClick = { navController.navigate(RootRoute.StatsHub.route) },
                        accent = colors.secondary,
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
                                tint = colors.secondary,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = labels.analytics,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface
                            )
                            Text(
                                text = "Usage & records",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

private fun gradeColor(grade: String) = when (grade) {
    "S" -> Color(0xFFD4A853)
    "A" -> Color(0xFF4CAF50)
    "B" -> Color(0xFF42A5F5)
    "C" -> Color(0xFFFF9800)
    "D" -> Color(0xFFFF5722)
    else -> Color(0xFFE53935)
}

@Composable
private fun PlaySurfaceCard(
    onClick: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier.fillMaxWidth(),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}
