package neth.iecal.questphone.app.screens.quest.stats.specific

import androidx.compose.foundation.BorderStroke

// BaseQuestStatsViewVM.kt
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toLocalDateTime
import neth.iecal.questphone.R
import neth.iecal.questphone.app.screens.etc.SettingsBadge
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.StatsRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.data.CommonQuestInfo
import neth.iecal.questphone.data.StatsInfo
import nethical.questphone.core.core.utils.daysSince
import nethical.questphone.core.core.utils.formatHour
import nethical.questphone.core.core.utils.getStartOfWeek
import nethical.questphone.core.core.utils.toJavaDayOfWeek
import nethical.questphone.data.game.InventoryItem
import nethical.questphone.data.json
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import kotlin.time.ExperimentalTime

@HiltViewModel
class BaseQuestStatsViewVM @Inject constructor(
    private val userRepository: UserRepository,
    private val questRepository: QuestRepository,
    private val statsRepository: StatsRepository
) : ViewModel() {

    // Loading state
    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // Quest data
    private val _baseData = MutableStateFlow(CommonQuestInfo())
    val baseData: StateFlow<CommonQuestInfo> = _baseData.asStateFlow()

    private val _successfulDates = MutableStateFlow<List<kotlinx.datetime.LocalDate>>(emptyList())
    val successfulDates: StateFlow<List<kotlinx.datetime.LocalDate>> = _successfulDates.asStateFlow()

    // Quest statistics
    private val _totalPerformableQuests = MutableStateFlow(0)
    val totalPerformableQuests: StateFlow<Int> = _totalPerformableQuests.asStateFlow()

    private val _totalSuccessfulQuests = MutableStateFlow(0)
    val totalSuccessfulQuests: StateFlow<Int> = _totalSuccessfulQuests.asStateFlow()

    private val _totalFailedQuests = MutableStateFlow(0)
    val totalFailedQuests: StateFlow<Int> = _totalFailedQuests.asStateFlow()

    private val _currentStreak = MutableStateFlow(0)
    val currentStreak: StateFlow<Int> = _currentStreak.asStateFlow()

    private val _longestStreak = MutableStateFlow(0)
    val longestStreak: StateFlow<Int> = _longestStreak.asStateFlow()

    private val _failureRate = MutableStateFlow(0f)
    val failureRate: StateFlow<Float> = _failureRate.asStateFlow()

    private val _successRate = MutableStateFlow(0f)
    val successRate: StateFlow<Float> = _successRate.asStateFlow()

    private val _totalCoins = MutableStateFlow(0)
    val totalCoins: StateFlow<Int> = _totalCoins.asStateFlow()

    private val _weeklyAverageCompletions = MutableStateFlow(0.0)
    val weeklyAverageCompletions: StateFlow<Double> = _weeklyAverageCompletions.asStateFlow()

    // Dialog states
    private val _showCalendarDialog = MutableStateFlow(false)
    val showCalendarDialog: StateFlow<Boolean> = _showCalendarDialog.asStateFlow()

    private val _selectedDate = MutableStateFlow<LocalDate?>(null)
    val selectedDate: StateFlow<LocalDate?> = _selectedDate.asStateFlow()

    private val _currentYearMonth = MutableStateFlow(YearMonth.now())
    val currentYearMonth: StateFlow<YearMonth> = _currentYearMonth.asStateFlow()

    private val _isQuestEditorInfoDialogVisible = MutableStateFlow(false)
    val isQuestEditorInfoDialogVisible: StateFlow<Boolean> = _isQuestEditorInfoDialogVisible.asStateFlow()

    private val _isQuestDeleterInfoDialogVisible = MutableStateFlow(false)
    val isQuestDeleterInfoDialogVisible: StateFlow<Boolean> = _isQuestDeleterInfoDialogVisible.asStateFlow()

    fun loadQuestStats(questId: String) {
        viewModelScope.launch {
            try {
                _isLoading.value = true

                val baseData = questRepository.getQuestById(questId) ?: return@launch
                _baseData.value = baseData

                val stats = statsRepository.getStatsByQuestId(baseData.id).first()

                val successfulDates = stats.map { it.date }
                _successfulDates.value = successfulDates

                val allowedDays = baseData.selected_days.map { it.toJavaDayOfWeek() }.toSet()
                val totalPerformableQuests = daysSince(baseData.created_on, allowedDays)
                val totalSuccessfulQuests = stats.size
                val totalFailedQuests = totalPerformableQuests - totalSuccessfulQuests
                val currentStreak = calculateCurrentStreak(stats, allowedDays)
                val longestStreak = calculateLongestStreak(stats, allowedDays)
                val failureRate = if (totalPerformableQuests > 0)
                    (totalFailedQuests.toFloat() / totalPerformableQuests) * 100 else 0f
                val successRate = if (totalPerformableQuests > 0)
                    (totalSuccessfulQuests.toFloat() / totalPerformableQuests) * 100 else 0f
                val totalCoins = totalSuccessfulQuests * baseData.reward
                val weeklyAverageCompletions = weeklyAverage(stats)

                _totalPerformableQuests.value = totalPerformableQuests
                _totalSuccessfulQuests.value = totalSuccessfulQuests
                _totalFailedQuests.value = totalFailedQuests
                _currentStreak.value = currentStreak
                _longestStreak.value = longestStreak
                _failureRate.value = failureRate
                _successRate.value = successRate
                _totalCoins.value = totalCoins
                _weeklyAverageCompletions.value = weeklyAverageCompletions

            } catch (e: Exception) {
                // Handle error
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun showCalendarDialog() {
        _showCalendarDialog.value = true
    }

    fun hideCalendarDialog() {
        _showCalendarDialog.value = false
    }

    fun updateCurrentYearMonth(yearMonth: YearMonth) {
        _currentYearMonth.value = yearMonth
    }

    fun updateSelectedDate(date: LocalDate?) {
        _selectedDate.value = date
    }

    fun showQuestEditorDialog() {
        _isQuestEditorInfoDialogVisible.value = true
    }

    fun hideQuestEditorDialog() {
        _isQuestEditorInfoDialogVisible.value = false
    }

    fun showQuestDeleterDialog() {
        _isQuestDeleterInfoDialogVisible.value = true
    }

    fun hideQuestDeleterDialog() {
        _isQuestDeleterInfoDialogVisible.value = false
    }

    fun deductFromInventory(item: InventoryItem){
        userRepository.deductFromInventory(item)
    }
    fun doesUserHaveItem(item: InventoryItem): Boolean {
        return userRepository.getInventoryItemCount(item)>0
    }

    fun deleteQuest(onSuccess: () -> Unit) {
        viewModelScope.launch {
            try {
                val quest = questRepository.getQuest(_baseData.value.title)
                quest?.let {
                    it.is_destroyed = true
                    questRepository.upsertQuest(it)
                    onSuccess()
                }
            } catch (e: Exception) {
                // Handle error
            }
        }
    }
}

@OptIn(ExperimentalTime::class)
@Composable
fun BaseQuestStatsView(
    id: String,
    navController: NavHostController,
    viewModel: BaseQuestStatsViewVM = hiltViewModel()
) {
    val cs = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()

    val isLoading by viewModel.isLoading.collectAsState()
    val baseData by viewModel.baseData.collectAsState()
    val successfulDates by viewModel.successfulDates.collectAsState()
    val totalPerformableQuests by viewModel.totalPerformableQuests.collectAsState()
    val totalSuccessfulQuests by viewModel.totalSuccessfulQuests.collectAsState()
    val currentStreak by viewModel.currentStreak.collectAsState()
    val longestStreak by viewModel.longestStreak.collectAsState()
    val successRate by viewModel.successRate.collectAsState()
    val weeklyAverageCompletions by viewModel.weeklyAverageCompletions.collectAsState()
    val totalCoins by viewModel.totalCoins.collectAsState()
    val showCalendarDialog by viewModel.showCalendarDialog.collectAsState()
    val currentYearMonth by viewModel.currentYearMonth.collectAsState()
    val isQuestEditorInfoDialogVisible by viewModel.isQuestEditorInfoDialogVisible.collectAsState()
    val isQuestDeleterInfoDialogVisible by viewModel.isQuestDeleterInfoDialogVisible.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadQuestStats(id)
    }

    Scaffold(
        containerColor = cs.background,
        topBar = {
            SettingsTopBar(
                title = baseData.title.ifBlank { "Quest Analytics" },
                subtitle = if (baseData.is_destroyed) "Destroyed" else baseData.integration_id.name,
                onBack = { navController.popBackStack() },
                actions = {
                    if (currentStreak > 0) {
                        SettingsBadge(text = "${currentStreak}d streak", color = cs.primary)
                    }
                }
            )
        }
    ) { padding ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = cs.primary)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            QuestHeader(baseData, currentStreak)

            SettingsSectionHeader("Performance")
            ProgressStatsSection(
                successRate = successRate,
                longestStreak = longestStreak,
                weeklyAverage = weeklyAverageCompletions,
                totalCoins = totalCoins,
                totalSuccessful = totalSuccessfulQuests,
                totalPerformable = totalPerformableQuests
            )

            SettingsSectionHeader("Completion History")
            val successfulJavaDates = remember(successfulDates) {
                successfulDates.map { LocalDate.of(it.year, it.monthNumber, it.dayOfMonth) }.toSet()
            }
            CalendarSection(
                questStats = successfulJavaDates,
                onShowFullCalendar = { viewModel.showCalendarDialog() }
            )

            SettingsSectionHeader("Quest Configuration")
            QuestDetailsCard(
                baseData = baseData,
                onQuestEditorClicked = { viewModel.showQuestEditorDialog() },
                onQuestDeleterClicked = { viewModel.showQuestDeleterDialog() }
            )

            Spacer(Modifier.height(24.dp))
        }

        if (isQuestEditorInfoDialogVisible) {
            UseItemDialog(
                item = InventoryItem.QUEST_EDITOR,
                doesUserOwnEditor = viewModel.doesUserHaveItem(InventoryItem.QUEST_EDITOR),
                onDismiss = { viewModel.hideQuestEditorDialog() }
            ) {
                viewModel.deductFromInventory(InventoryItem.QUEST_EDITOR)
                navController.navigate(baseData.integration_id.name + "/${baseData.id}")
            }
        }

        if (isQuestDeleterInfoDialogVisible) {
            UseItemDialog(
                item = InventoryItem.QUEST_DELETER,
                doesUserOwnEditor = viewModel.doesUserHaveItem(InventoryItem.QUEST_DELETER),
                onDismiss = { viewModel.hideQuestDeleterDialog() }
            ) {
                viewModel.deductFromInventory(InventoryItem.QUEST_DELETER)
                viewModel.deleteQuest {
                    navController.popBackStack()
                }
            }
        }

        if (showCalendarDialog) {
            val successfulJavaDatesDialog = remember(successfulDates) {
                successfulDates.map { LocalDate.of(it.year, it.monthNumber, it.dayOfMonth) }.toSet()
            }
            CalendarDialog(
                successfulDates = successfulJavaDatesDialog,
                currentYearMonth = remember { mutableStateOf(currentYearMonth) },
                onDismiss = { viewModel.hideCalendarDialog() }
            )
        }
    }
}

@Composable
fun QuestHeader(baseData: CommonQuestInfo, currentStreak: Int) {
    val cs = MaterialTheme.colorScheme
    SettingsSectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = baseData.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f)
                )
                SettingsBadge(
                    text = if (baseData.is_destroyed) "Destroyed" else "+${baseData.reward} GC",
                    color = if (baseData.is_destroyed) cs.error else cs.primary
                )
            }
            if (baseData.instructions.isNotBlank()) {
                Text(
                    text = baseData.instructions,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsBadge(text = "Streak: ${currentStreak}d", color = cs.primary)
                SettingsBadge(text = baseData.integration_id.name, color = cs.secondary)
            }
        }
    }
}

@Composable
fun ProgressStatsSection(
    successRate: Float,
    longestStreak: Int,
    weeklyAverage: Double,
    totalCoins: Int,
    totalSuccessful: Int,
    totalPerformable: Int
) {
    val cs = MaterialTheme.colorScheme
    val rateColor = when {
        successRate >= 80f -> Color(0xFF4CAF50)
        successRate >= 50f -> cs.primary
        else -> cs.error
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsSectionCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Completion Rate",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface
                    )
                    Text(
                        text = "${successRate.toInt()}% ($totalSuccessful/$totalPerformable)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = rateColor
                    )
                }
                LinearProgressIndicator(
                    progress = { (successRate / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = rateColor,
                    trackColor = cs.surfaceContainerHighest
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatCard(
                title = "Longest Streak",
                value = "${longestStreak}d",
                icon = R.drawable.streak,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                title = "Weekly Avg",
                value = String.format("%.1f", weeklyAverage),
                icon = R.drawable.baseline_extension_24,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatCard(
                title = "Total Completed",
                value = "$totalSuccessful",
                icon = R.drawable.baseline_extension_24,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                title = "Coins Earned",
                value = "$totalCoins GC",
                icon = R.drawable.coin_icon,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun StatCard(title: String, value: String, icon: Int, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title.uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = cs.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = cs.onSurface
            )
        }
    }
}

@Composable
fun CalendarSection(
    questStats: Set<LocalDate>,
    onShowFullCalendar: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val today = LocalDate.now()
    val startOfWeek = today.minusDays(20)
    val days = (0..20).map { startOfWeek.plusDays(it.toLong()) }

    SettingsSectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Last 21 Days",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface
                )
                TextButton(
                    onClick = onShowFullCalendar,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("Full Calendar", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                days.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        week.forEach { day ->
                            val done = questStats.contains(day)
                            val isToday = day == today
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            done -> cs.primary
                                            isToday -> cs.surfaceContainerHighest
                                            else -> cs.surfaceContainerHigh.copy(alpha = 0.5f)
                                        }
                                    )
                                    .border(
                                        width = if (isToday) 1.5.dp else 0.dp,
                                        color = if (isToday) cs.primary else Color.Transparent,
                                        shape = RoundedCornerShape(10.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${day.dayOfMonth}",
                                    fontSize = 11.sp,
                                    fontWeight = if (done || isToday) FontWeight.Bold else FontWeight.Normal,
                                    color = if (done) cs.onPrimary else cs.onSurfaceVariant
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
fun QuestDetailsCard(
    baseData: CommonQuestInfo,
    onQuestEditorClicked: () -> Unit,
    onQuestDeleterClicked: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current

    SettingsSectionCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!baseData.is_destroyed) {
                QuestInfoRow(label = "Expires", value = baseData.auto_destruct)
            } else {
                QuestInfoRow(label = "Status", value = "Destroyed")
            }
            QuestInfoRow(
                label = "Active Days",
                value = baseData.selected_days.joinToString(", ") { it.name.take(3) }
            )
            QuestInfoRow(
                label = "Time Window",
                value = "${formatHour(baseData.time_range[0])} - ${formatHour(baseData.time_range[1])}"
            )
            QuestInfoRow(label = "Created", value = baseData.created_on)
            QuestInfoRow(label = "Type", value = baseData.integration_id.name)
            QuestInfoRow(label = "Reward", value = "${baseData.reward} GC", highlight = true)

            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.45f))

            if (!baseData.is_destroyed) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onQuestEditorClicked,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Edit Quest", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onQuestDeleterClicked,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, cs.error.copy(alpha = 0.5f))
                    ) {
                        Text("Delete Quest", color = cs.error, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = ClipData.newPlainText(baseData.title, json.encodeToString(baseData))
                    clipboard.setPrimaryClip(clip)
                    Toast.makeText(context, "Quest JSON copied", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, cs.outlineVariant)
            ) {
                Text("Copy Quest JSON", color = cs.onSurface, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun QuestInfoRow(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
            color = if (highlight) cs.primary else cs.onSurface
        )
    }
}

@Composable
fun CalendarDialog(
    successfulDates: Set<LocalDate>,
    currentYearMonth: MutableState<YearMonth>,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val ym = currentYearMonth.value
    val firstDayOfMonth = ym.atDay(1)
    val daysInMonth = ym.lengthOfMonth()
    val startOffset = (firstDayOfMonth.dayOfWeek.value - 1)
    val today = LocalDate.now()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = cs.surfaceContainerHigh,
            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { currentYearMonth.value = ym.minusMonths(1) }) {
                        Text("Prev")
                    }
                    Text(
                        text = "${ym.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${ym.year}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                    TextButton(onClick = { currentYearMonth.value = ym.plusMonths(1) }) {
                        Text("Next")
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                        Text(
                            text = d,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val totalCells = startOffset + daysInMonth
                val rows = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (r in 0 until rows) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (c in 0 until 7) {
                                val cellIdx = r * 7 + c
                                val dayNum = cellIdx - startOffset + 1
                                if (dayNum in 1..daysInMonth) {
                                    val date = ym.atDay(dayNum)
                                    val done = successfulDates.contains(date)
                                    val isToday = date == today
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                when {
                                                    done -> cs.primary
                                                    isToday -> cs.surfaceContainerHighest
                                                    else -> cs.surfaceContainerLow
                                                }
                                            )
                                            .border(
                                                width = if (isToday) 1.5.dp else 0.dp,
                                                color = if (isToday) cs.primary else Color.Transparent,
                                                shape = RoundedCornerShape(8.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$dayNum",
                                            fontSize = 11.sp,
                                            fontWeight = if (done || isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = if (done) cs.onPrimary else cs.onSurface
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LegendItem(color = cs.primary, text = "Completed")
                        LegendItem(borderColor = cs.primary, text = "Today")
                    }
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
            }
        }
    }
}

@Composable
fun LegendItem(color: Color? = null, borderColor: Color? = null, text: String) {
    val cs = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color ?: Color.Transparent)
                .border(
                    width = if (borderColor != null) 1.5.dp else 0.dp,
                    color = borderColor ?: Color.Transparent,
                    shape = RoundedCornerShape(4.dp)
                )
        )
        Text(text = text, fontSize = 11.sp, color = cs.onSurfaceVariant)
    }
}

@Composable
private fun UseItemDialog(
    item: InventoryItem,
    doesUserOwnEditor: Boolean,
    onDismiss: () -> Unit,
    onUse: () -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = { Text(item.simpleName, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    painter = painterResource(item.icon),
                    contentDescription = item.simpleName,
                    modifier = Modifier.size(56.dp)
                )
                Text(
                    text = if (doesUserOwnEditor) {
                        "Spend 1 ${item.simpleName} to perform this action?"
                    } else {
                        "You currently have no ${item.simpleName}. Purchase one from the store to continue."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            if (doesUserOwnEditor) {
                Button(onClick = { onUse(); onDismiss() }) { Text("Use") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@OptIn(ExperimentalTime::class)
fun calculateCurrentStreak(
    completed: Collection<StatsInfo>,
    questDays: Set<DayOfWeek>
): Int {
    val completedDates: HashSet<kotlinx.datetime.LocalDate> = completed.map { it.date }.toHashSet()

    var streak = 0
    var currentDate = kotlin.time.Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

    while (true) {
        val javaDay = DayOfWeek.valueOf(currentDate.dayOfWeek.name)
        if (javaDay !in questDays) {
            currentDate = currentDate.minus(1, DateTimeUnit.DAY)
            continue
        }

        if (completedDates.contains(currentDate)) {
            streak++
            currentDate = currentDate.minus(1, DateTimeUnit.DAY)
        } else {
            break
        }
    }

    return streak
}



fun calculateLongestStreak(
    successStats: List<StatsInfo>,
    allowedDays: Set<DayOfWeek>
): Int {
    if (successStats.isEmpty()) return 0

    val completedDates = successStats.map { it.date }.toSet()

    val startDate = completedDates.min()
    val endDate = completedDates.max()

    var currentDate = startDate
    var currentStreak = 0
    var longestStreak = 0

    while (currentDate <= endDate) {
        val javaDay = DayOfWeek.valueOf(currentDate.dayOfWeek.name)
        if (javaDay in allowedDays) {
            if (currentDate in completedDates) {
                currentStreak++
                longestStreak = maxOf(longestStreak, currentStreak)
            } else {
                currentStreak = 0
            }
        }
        while (currentDate <= endDate) {
            currentDate = currentDate.plus(1, DateTimeUnit.DAY)
        }
    }

    return longestStreak
}

fun weeklyAverage(stats: List<StatsInfo>): Double {
    if (stats.isEmpty()) return 0.0

    // Group by the start of the ISO week
    val groupedByWeek = stats.groupBy { it.date.getStartOfWeek() }

    val totalWeeks = groupedByWeek.size
    val totalCompletions = stats.size

    return totalCompletions.toDouble() / totalWeeks
}
