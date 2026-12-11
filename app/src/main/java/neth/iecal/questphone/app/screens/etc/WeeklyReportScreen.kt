package neth.iecal.questphone.app.screens.etc

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

data class WeeklyReportData(
    val questsCompleted: Int,
    val questsTotal: Int,
    val completionPct: Int,
    val bestDay: String,
    val worstDay: String,
    val statGains: Map<String, Int>,
    val coinsEarned: Int,
    val grade: String,
    val kaiCommentary: String
)

@HiltViewModel
class WeeklyReportViewModel @Inject constructor(
    val userRepository: UserRepository,
    val questRepository: QuestRepository,
) : ViewModel() {

    private val _report = MutableStateFlow<WeeklyReportData?>(null)
    val report = _report.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading = _isLoading.asStateFlow()

    init { viewModelScope.launch { generate() } }

    private suspend fun generate() {
        _isLoading.value = true
        val u = userRepository.userInfo
        val sp = u.statPoints
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val today = LocalDate.now()
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

        val allQuests = questRepository.getAllQuests().first()
        val active = allQuests.filter { !it.is_destroyed }

        val dayCompletions = (0..6).associate { offset ->
            val date = weekStart.plusDays(offset.toLong())
            val label = date.dayOfWeek.name.take(3)
            val count = active.count { it.last_completed_on == date.format(fmt) }
            label to count
        }

        val totalCompleted = dayCompletions.values.sum()
        val totalPossible = active.size * 7
        val pct = if (totalPossible > 0) (totalCompleted * 100 / totalPossible) else 0

        val bestDay = dayCompletions.maxByOrNull { it.value }?.key ?: "-"
        val worstDay = dayCompletions.minByOrNull { it.value }?.key ?: "-"

        val grade = when {
            pct >= 90 -> "S"; pct >= 80 -> "A"; pct >= 65 -> "B"
            pct >= 50 -> "C"; pct >= 35 -> "D"; else -> "F"
        }

        val commentary = defaultCommentary(grade)

        _report.value = WeeklyReportData(
            questsCompleted = totalCompleted,
            questsTotal = totalPossible,
            completionPct = pct,
            bestDay = bestDay,
            worstDay = worstDay,
            statGains = mapOf(
                sp.name1 to sp.value1,
                sp.name2 to sp.value2,
                sp.name3 to sp.value3,
                sp.name4 to sp.value4
            ),
            coinsEarned = u.coins,
            grade = grade,
            kaiCommentary = commentary
        )
        _isLoading.value = false
    }

    private fun defaultCommentary(grade: String) = when (grade) {
        "S", "A" -> "Outstanding week. You are building momentum that compounds every day."
        "B", "C" -> "Decent week. Identify which days you fell short and fix that pattern."
        else -> "Tough week. Reset and refocus. What matters most is how you respond next week."
    }
}

@Composable
fun WeeklyReportScreen(navController: NavController, vm: WeeklyReportViewModel = hiltViewModel()) {
    val cs = MaterialTheme.colorScheme
    val report by vm.report.collectAsState()
    val isLoading by vm.isLoading.collectAsState()

    val gradeColor = when (report?.grade) {
        "S", "A" -> cs.primary
        "B" -> cs.secondary
        "C" -> cs.tertiary
        else -> cs.error
    }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            SettingsTopBar(
                title = "Weekly Report",
                subtitle = "Current week summary",
                onBack = { navController.popBackStack() }
            )
        }
    ) { padding ->
        if (isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("Reviewing your week...", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
            return@Scaffold
        }

        report?.let { r ->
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
                                .padding(24.dp)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "WEEKLY GRADE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.onSurfaceVariant
                            )
                            Text(
                                text = r.grade,
                                fontSize = 56.sp,
                                fontWeight = FontWeight.Black,
                                color = gradeColor
                            )
                            Text(
                                text = "${r.completionPct}% completion · ${r.questsCompleted}/${r.questsTotal} quests",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    SettingsSectionCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "SUMMARY NOTE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = cs.primary
                            )
                            Text(
                                text = "\"${r.kaiCommentary}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = cs.onSurface
                            )
                        }
                    }
                }

                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DayCard("Best Day", r.bestDay, cs.primary, Modifier.weight(1f))
                        DayCard("Lowest Day", r.worstDay, cs.error, Modifier.weight(1f))
                    }
                }

                item {
                    SettingsSectionHeader("Current Stats")
                    SettingsSectionCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            r.statGains.forEach { (name, value) ->
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                    Text(name, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                                    Text(
                                        "$value pts",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = cs.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCard(label: String, day: String, color: Color, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    SettingsSectionCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Text(
                text = day,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
    }
}
