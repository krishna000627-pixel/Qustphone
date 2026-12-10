package neth.iecal.questphone.app.screens.quest

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.app.screens.etc.SettingsBadge
import neth.iecal.questphone.app.screens.etc.SettingsEmptyState
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.app.theme.LocalCustomTheme
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.data.CommonQuestInfo
import nethical.questphone.core.core.utils.formatHour
import nethical.questphone.core.core.utils.getCurrentDate
import java.time.LocalTime
import javax.inject.Inject

enum class QuestSortMode { DEFAULT, CATEGORY, STREAK, TIME_WINDOW, STAT }

@HiltViewModel
class ListAllQuestsViewModel @Inject constructor(
    private val questRepository: QuestRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _sortMode = MutableStateFlow(QuestSortMode.DEFAULT)
    val sortMode: StateFlow<QuestSortMode> = _sortMode

    private val _questList = MutableStateFlow<List<CommonQuestInfo>>(emptyList())
    var questList = MutableStateFlow<List<CommonQuestInfo>>(emptyList())

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _questList.value = questRepository.getAllQuests().first()
            applyFilters()
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
        applyFilters()
    }

    fun setSortMode(mode: QuestSortMode) {
        _sortMode.value = mode
        applyFilters()
    }

    private fun applyFilters() {
        val base = if (_searchQuery.value.isBlank()) {
            _questList.value
        } else {
            _questList.value.filter {
                it.title.contains(_searchQuery.value, ignoreCase = true) ||
                    it.instructions.contains(_searchQuery.value, ignoreCase = true) ||
                    it.category.contains(_searchQuery.value, ignoreCase = true)
            }
        }
        questList.value = when (_sortMode.value) {
            QuestSortMode.CATEGORY -> base.sortedBy { it.category }
            QuestSortMode.STREAK -> base.sortedByDescending { it.completionStreak }
            QuestSortMode.TIME_WINDOW -> base.sortedBy { it.time_range.firstOrNull() ?: 0 }
            QuestSortMode.STAT -> base.sortedByDescending {
                it.statReward1 + it.statReward2 + it.statReward3 + it.statReward4
            }
            else -> base
        }
    }
}

private fun isQuestOverdue(quest: CommonQuestInfo): Boolean {
    val now = LocalTime.now()
    val endHour = quest.time_range.getOrNull(1) ?: return false
    val today = getCurrentDate()
    return now.hour > endHour &&
        quest.last_completed_on != today &&
        !quest.is_destroyed &&
        quest.selected_days.isNotEmpty()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListAllQuests(
    navHostController: NavHostController,
    viewModel: ListAllQuestsViewModel = hiltViewModel()
) {
    val colors = MaterialTheme.colorScheme
    val labels = LocalCustomTheme.current.labels
    val searchQuery by viewModel.searchQuery.collectAsState()
    val questList by viewModel.questList.collectAsState()
    val sortMode by viewModel.sortMode.collectAsState()
    var showSortMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = labels.questsHeader,
                subtitle = "${questList.size} total",
                onBack = { navHostController.popBackStack() },
                actions = {
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Sort",
                                tint = colors.onBackground
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            QuestSortMode.entries.forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            mode.name.replace('_', ' ').lowercase()
                                                .replaceFirstChar { it.uppercase() }
                                        )
                                    },
                                    onClick = {
                                        viewModel.setSortMode(mode)
                                        showSortMenu = false
                                    },
                                    trailingIcon = {
                                        if (sortMode == mode) {
                                            Icon(Icons.Default.Done, contentDescription = null, tint = colors.primary)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { navHostController.navigate(RootRoute.AddNewQuest.route) },
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
                shape = RoundedCornerShape(14.dp),
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(labels.addQuest, fontWeight = FontWeight.SemiBold) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.onSearchQueryChange(it) },
                    label = { Text("Search quests") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (questList.isEmpty()) {
                item {
                    SettingsEmptyState(
                        title = "No quests found",
                        subtitle = if (searchQuery.isBlank()) {
                            "Tap ${labels.addQuest} below to create your first quest."
                        } else {
                            "No quests match \"$searchQuery\"."
                        }
                    )
                }
            } else {
                items(questList, key = { it.id }) { quest ->
                    QuestListCard(
                        quest = quest,
                        onClick = { navHostController.navigate("${RootRoute.ViewQuest.route}${quest.id}") }
                    )
                }
            }
        }
    }
}

@Composable
fun QuestListCard(quest: CommonQuestInfo, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val overdue = isQuestOverdue(quest)
    SettingsSectionCard(
        accentBorder = if (overdue) colors.error.copy(alpha = 0.55f) else null,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = quest.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            SettingsBadge(text = "+${quest.reward} GC", color = colors.primary)
        }

        if (quest.category.isNotBlank() || quest.completionStreak > 0 || overdue) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (quest.category.isNotBlank()) {
                    QuestCategoryBadge(quest.category, quest.categoryColor)
                }
                if (quest.completionStreak > 0) {
                    QuestStreakBadge(quest.completionStreak)
                }
                if (overdue) {
                    OverdueBadge()
                }
            }
        }

        val timeText = if (quest.time_range.size >= 2) {
            if (quest.time_range[0] == 0 && quest.time_range[1] == 24) {
                "All day"
            } else {
                "${formatHour(quest.time_range[0])} - ${formatHour(quest.time_range[1])}"
            }
        } else {
            "All day"
        }

        val daysText = if (quest.selected_days.size == 7) {
            "Every day"
        } else {
            quest.selected_days.joinToString(", ") { it.name.take(3) }
        }

        Text(
            text = "$timeText · $daysText",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant
        )
    }
}
