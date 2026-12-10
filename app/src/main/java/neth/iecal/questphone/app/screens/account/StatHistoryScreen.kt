package neth.iecal.questphone.app.screens.account

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import neth.iecal.questphone.app.screens.etc.SettingsBadge
import neth.iecal.questphone.app.screens.etc.SettingsEmptyState
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import javax.inject.Inject

data class StatSeries(val name: String, val color: Color, val values: List<Pair<String, Int>>)

@HiltViewModel
class StatHistoryViewModel @Inject constructor(
    val userRepository: UserRepository,
    val questRepository: QuestRepository
) : ViewModel() {

    private val _series = MutableStateFlow<List<StatSeries>>(emptyList())
    val series = _series.asStateFlow()

    init {
        viewModelScope.launch {
            val sp = userRepository.userInfo.statPoints
            val statColors = listOf(
                Color(0xFFEF5350), Color(0xFF9C27B0),
                Color(0xFF00BCD4), Color(0xFF4CAF50)
            )
            val statNames = listOf(sp.name1, sp.name2, sp.name3, sp.name4)

            val allQuests = questRepository.getAllQuests().first()
            val today = java.time.LocalDate.now()

            val dayLabels = (29 downTo 0).map { d ->
                val date = today.minusDays(d.toLong())
                "${date.monthValue}/${date.dayOfMonth}" to date.toString()
            }

            val cumulatives = IntArray(4) { 0 }
            val pointsPerStat = Array(4) { mutableListOf<Pair<String, Int>>() }

            dayLabels.forEach { (label, dateStr) ->
                allQuests.filter { it.last_completed_on == dateStr }.forEach { q ->
                    cumulatives[0] += q.statReward1
                    cumulatives[1] += q.statReward2
                    cumulatives[2] += q.statReward3
                    cumulatives[3] += q.statReward4
                }
                for (i in 0..3) pointsPerStat[i].add(label to cumulatives[i])
            }

            _series.value = (0..3).map { i ->
                StatSeries(
                    name = statNames[i],
                    color = statColors[i],
                    values = pointsPerStat[i].takeLast(30)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatHistoryScreen(
    navController: NavController,
    vm: StatHistoryViewModel = hiltViewModel()
) {
    val colors = MaterialTheme.colorScheme
    val series by vm.series.collectAsState()
    var selectedStat by remember { mutableStateOf(0) }
    val sp = vm.userRepository.userInfo.statPoints
    val statNames = listOf(sp.name1, sp.name2, sp.name3, sp.name4)
    val statColors = listOf(
        Color(0xFFEF5350), Color(0xFF9C27B0),
        Color(0xFF00BCD4), Color(0xFF4CAF50)
    )

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = "Stat History",
                subtitle = "30-day cumulative attribute growth",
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
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(statNames) { i, name ->
                        FilterChip(
                            selected = selectedStat == i,
                            onClick = { selectedStat = i },
                            label = { Text(name, fontSize = 12.sp, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = statColors[i].copy(alpha = 0.2f),
                                selectedLabelColor = statColors[i]
                            )
                        )
                    }
                }
            }

            item {
                val currentSeries = series.getOrNull(selectedStat)
                val statName = statNames.getOrElse(selectedStat) { "Stat" }
                val activeColor = statColors.getOrElse(selectedStat) { colors.primary }
                SettingsSectionHeader("$statName · 30-Day Growth")
                val hasAnyData = currentSeries != null && currentSeries.values.any { it.second > 0 }
                if (!hasAnyData) {
                    SettingsEmptyState(
                        title = "No growth recorded yet",
                        subtitle = "Complete quests with $statName rewards to build your 30-day trend."
                    )
                } else {
                    SettingsSectionCard(accentBorder = activeColor.copy(alpha = 0.35f)) {
                        StatLineChart(
                            points = currentSeries.values,
                            color = activeColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                        )
                        val pts = currentSeries.values
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                pts.firstOrNull()?.first ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                            Text(
                                pts.getOrNull(pts.size / 2)?.first ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                            Text(
                                pts.lastOrNull()?.first ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                SettingsSectionHeader("Current Stats")
                SettingsSectionCard {
                    listOf(
                        sp.name1 to sp.value1,
                        sp.name2 to sp.value2,
                        sp.name3 to sp.value3,
                        sp.name4 to sp.value4
                    ).forEachIndexed { i, (name, value) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SettingsBadge(text = name, color = statColors[i])
                            Text(
                                text = "$value pts",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = statColors[i]
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatLineChart(
    points: List<Pair<String, Int>>,
    color: Color,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) return
    val maxVal = points.maxOf { it.second }.coerceAtLeast(1)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stepX = w / (points.size - 1).coerceAtLeast(1)
        val pts = points.mapIndexed { i, (_, v) ->
            Offset(i * stepX, h - (v.toFloat() / maxVal) * h * 0.9f)
        }
        val fill = Path().apply {
            moveTo(pts.first().x, h)
            pts.forEach { lineTo(it.x, it.y) }
            lineTo(pts.last().x, h)
            close()
        }
        drawPath(fill, color.copy(alpha = 0.14f))
        val line = Path().apply {
            pts.forEachIndexed { i, pt -> if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y) }
        }
        drawPath(line, color, style = Stroke(4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        pts.forEach { drawCircle(color, 5f, it) }
    }
}
