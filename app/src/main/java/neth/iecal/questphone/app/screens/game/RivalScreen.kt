package neth.iecal.questphone.app.screens.game

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonOutline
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
import javax.inject.Inject
import kotlin.random.Random

private val RIVAL_NAMES = listOf(
    "Shadow Krishna", "Dark Mirror", "The Other You",
    "Ghost Rival", "Phantom", "Alt Self", "The Shadow"
)

@HiltViewModel
class RivalViewModel @Inject constructor(
    val userRepository: UserRepository,
    val questRepository: QuestRepository
) : ViewModel() {

    private val _rivalName = MutableStateFlow("")
    val rivalName = _rivalName.asStateFlow()

    private val _rivalStreak = MutableStateFlow(0)
    val rivalStreak = _rivalStreak.asStateFlow()

    private val _rivalLevel = MutableStateFlow(1)
    val rivalLevel = _rivalLevel.asStateFlow()

    private val _rivalQuestsToday = MutableStateFlow(0)
    val rivalQuestsToday = _rivalQuestsToday.asStateFlow()

    private val _yourQuestsToday = MutableStateFlow(0)
    val yourQuestsToday = _yourQuestsToday.asStateFlow()

    private val _totalQuests = MutableStateFlow(0)
    val totalQuests = _totalQuests.asStateFlow()

    private val _isWinning = MutableStateFlow(false)
    val isWinning = _isWinning.asStateFlow()

    private val _taunt = MutableStateFlow("")
    val taunt = _taunt.asStateFlow()

    init { viewModelScope.launch { load() } }

    private suspend fun load() {
        val u = userRepository.userInfo
        val today = getCurrentDate()

        if (u.rivalName == "Shadow") {
            u.rivalName = RIVAL_NAMES.random()
        }

        if (u.lastRivalUpdate != today) {
            val allQuests = questRepository.getAllQuests().first()
            val total = allQuests.count { !it.is_destroyed }
            val rivalCompletion = Random.nextFloat() * 0.3f + 0.6f
            val rivalCompleted = (total * rivalCompletion).toInt()

            val yourCompleted = allQuests.count { it.last_completed_on == today && !it.is_destroyed }
            val youWon = yourCompleted > rivalCompleted

            if (youWon) {
                u.rivalStreak = maxOf(0, u.rivalStreak - 1)
            } else {
                u.rivalStreak++
                u.rivalLevel = (u.rivalStreak / 5) + 1
            }
            u.lastRivalUpdate = today
            userRepository.saveUserInfo()
        }

        val allQuests = questRepository.getAllQuests().first()
        val total = allQuests.count { !it.is_destroyed }
        val yourCompleted = allQuests.count { it.last_completed_on == today && !it.is_destroyed }
        val seed = today.hashCode().toLong()
        val rivalCompleted = ((total * (0.6f + (seed % 100) / 333f)).toInt()).coerceIn(0, total)

        _rivalName.value = u.rivalName
        _rivalStreak.value = u.rivalStreak
        _rivalLevel.value = u.rivalLevel
        _rivalQuestsToday.value = rivalCompleted
        _yourQuestsToday.value = yourCompleted
        _totalQuests.value = total
        _isWinning.value = yourCompleted >= rivalCompleted

        _taunt.value = when {
            yourCompleted > rivalCompleted -> "${u.rivalName} is falling behind. Keep pushing."
            yourCompleted == rivalCompleted -> "${u.rivalName} is matching your pace. Who blinks first?"
            else -> "${u.rivalName} is ahead by ${rivalCompleted - yourCompleted} quests today."
        }
    }
}

@Composable
fun RivalScreen(navController: NavController, vm: RivalViewModel = hiltViewModel()) {
    val cs = MaterialTheme.colorScheme
    val rivalName by vm.rivalName.collectAsState()
    val rivalStreak by vm.rivalStreak.collectAsState()
    val rivalLevel by vm.rivalLevel.collectAsState()
    val rivalQ by vm.rivalQuestsToday.collectAsState()
    val yourQ by vm.yourQuestsToday.collectAsState()
    val total by vm.totalQuests.collectAsState()
    val winning by vm.isWinning.collectAsState()
    val taunt by vm.taunt.collectAsState()
    val u = vm.userRepository.userInfo

    Scaffold(
        containerColor = cs.background,
        topBar = {
            SettingsTopBar(
                title = "Your Rival",
                subtitle = if (winning) "You are ahead" else "Behind today",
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
                SettingsSectionCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(cs.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Person, null, tint = cs.onPrimaryContainer)
                            }
                            Text(
                                text = u.getFirstName().ifBlank { "You" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurface
                            )
                            Text(
                                text = "Lv.${u.level}",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.primary
                            )
                            Text(
                                text = "Streak: ${u.streak.currentStreak}d",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }

                        SettingsBadge(
                            text = "VS",
                            containerColor = if (winning) cs.primaryContainer else cs.errorContainer,
                            contentColor = if (winning) cs.onPrimaryContainer else cs.onErrorContainer
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(cs.errorContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.PersonOutline, null, tint = cs.onErrorContainer)
                            }
                            Text(
                                text = rivalName.ifBlank { "Rival" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.error,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Lv.$rivalLevel",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.error
                            )
                            Text(
                                text = "Streak: ${rivalStreak}d",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                SettingsSectionHeader("Today's Battle")
                SettingsSectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "You",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.primary
                                )
                                Text(
                                    text = "$yourQ / $total quests",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { if (total > 0) yourQ.toFloat() / total else 0f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = cs.primary,
                                trackColor = cs.surfaceContainerHighest,
                                strokeCap = StrokeCap.Round
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = rivalName.ifBlank { "Rival" },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.error
                                )
                                Text(
                                    text = "$rivalQ / $total quests",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { if (total > 0) rivalQ.toFloat() / total else 0f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = cs.error,
                                trackColor = cs.surfaceContainerHighest,
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = if (winning) cs.primaryContainer else cs.errorContainer,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "\"$taunt\"",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        color = if (winning) cs.onPrimaryContainer else cs.onErrorContainer
                    )
                }
            }

            item {
                SettingsSectionHeader("How It Works")
                SettingsSectionCard {
                    Text(
                        text = "Your rival simulates a challenger operating at 60-90% daily quest efficiency. Beat them consistently to prevent their streak from growing. If they out-streak you, they level up and raise the bar.",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }
    }
}
