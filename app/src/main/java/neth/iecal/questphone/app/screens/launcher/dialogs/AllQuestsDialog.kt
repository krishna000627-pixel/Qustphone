package neth.iecal.questphone.app.screens.launcher.dialogs

import android.app.Application
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.app.screens.quest.canonicalQuestType
import neth.iecal.questphone.app.screens.quest.questTypeDetailTag
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.core.utils.managers.QuestHelper
import neth.iecal.questphone.data.CommonQuestInfo
import neth.iecal.questphone.data.IntegrationId
import nethical.questphone.core.core.utils.formatHour
import nethical.questphone.core.core.utils.getCurrentDate
import nethical.questphone.core.core.utils.getCurrentDay
import javax.inject.Inject

private val DIALOG_QUEST_TYPES = listOf(
    IntegrationId.DAILY,
    IntegrationId.WEEKLY,
    IntegrationId.CHALLENGE,
    IntegrationId.ROUTINE,
    IntegrationId.DEEP_FOCUS,
    IntegrationId.ONE_TIME,
)

@HiltViewModel
class AllQuestDialogViewModel @Inject constructor(
    questRepository: QuestRepository,
    application: Application
) : AndroidViewModel(application) {

    val completedQuests = SnapshotStateList<String>()

    private val todayQuests = MutableStateFlow<List<CommonQuestInfo>>(emptyList())
    private val allActiveQuests = MutableStateFlow<List<CommonQuestInfo>>(emptyList())

    val questList = MutableStateFlow<List<CommonQuestInfo>>(emptyList())
    val showAllTypesScope = MutableStateFlow(false)
    val selectedType = MutableStateFlow<IntegrationId?>(null)
    val isLoading = mutableStateOf(true)
    private var hardLockedOnly = false

    init {
        viewModelScope.launch {
            questRepository.getAllQuests().collectLatest { unfiltered ->
                val todayDay = getCurrentDay()
                val todayDate = getCurrentDate()

                val active = unfiltered.filter {
                    !it.is_destroyed &&
                        (it.start_date.isBlank() || it.start_date <= todayDate) &&
                        (it.auto_destruct.isBlank() || it.auto_destruct >= todayDate)
                }
                val forToday = active.filter {
                    it.selected_days.isEmpty() || it.selected_days.contains(todayDay)
                }

                allActiveQuests.value = active
                todayQuests.value = forToday

                completedQuests.clear()
                completedQuests.addAll(
                    active.filter { it.last_completed_on == todayDate }.map { it.id }
                )

                rebuildList()
                isLoading.value = false
            }
        }
    }

    fun showOnlyHardLocked() {
        hardLockedOnly = true
        rebuildList()
    }

    fun showAll() {
        hardLockedOnly = false
        rebuildList()
    }

    fun setAllTypesScope(showAllQuests: Boolean) {
        showAllTypesScope.value = showAllQuests
        rebuildList()
    }

    fun setSelectedType(type: IntegrationId?) {
        selectedType.value = type
        rebuildList()
    }

    private fun rebuildList() {
        val pool = if (showAllTypesScope.value || selectedType.value != null) {
            allActiveQuests.value
        } else {
            todayQuests.value
        }
        val filtered = pool.filter { q ->
            (!hardLockedOnly || q.isHardLock) &&
                (selectedType.value == null || q.canonicalQuestType() == selectedType.value)
        }
        questList.value = filtered
    }
}

@Composable
fun AllQuestsDialog(
    rootNavController: NavController?,
    viewModel: AllQuestDialogViewModel = hiltViewModel(),
    onDismiss: () -> Unit,
    showOnlyHardLockedQuests: Boolean = false
) {
    val completedQuests = viewModel.completedQuests
    val questList by viewModel.questList.collectAsState()
    val showAllScope by viewModel.showAllTypesScope.collectAsState()
    val selectedType by viewModel.selectedType.collectAsState()
    val isLoading = viewModel.isLoading
    val colors = MaterialTheme.colorScheme

    val completedInList = questList.count { completedQuests.contains(it.id) }
    val progress = if (questList.isEmpty()) 0f
    else (completedInList.toFloat() / questList.size.toFloat()).coerceIn(0f, 1f)

    LaunchedEffect(showOnlyHardLockedQuests) {
        if (showOnlyHardLockedQuests) {
            viewModel.showOnlyHardLocked()
        } else {
            viewModel.showAll()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth(0.94f)
            .wrapContentHeight(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainer,
        shadowElevation = 24.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = colors.primary.copy(alpha = 0.14f)
                ) {
                    Icon(
                        painter = painterResource(neth.iecal.questphone.R.drawable.baseline_gamepad_24),
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier
                            .padding(10.dp)
                            .size(24.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            showOnlyHardLockedQuests -> "Complete Hard Locked Quests"
                            showAllScope -> "All Quests"
                            else -> "Today's Quests"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    if (!isLoading.value && questList.isNotEmpty()) {
                        Text(
                            text = "$completedInList of ${questList.size} completed",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                if (!showOnlyHardLockedQuests) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (showAllScope) colors.primary.copy(alpha = 0.16f) else colors.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { viewModel.setAllTypesScope(!showAllScope) }
                    ) {
                        Text(
                            text = if (showAllScope) "All" else "Today",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (showAllScope) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (!showOnlyHardLockedQuests) {
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        DialogTypePill(
                            label = "All",
                            iconRes = null,
                            selected = selectedType == null,
                            onClick = { viewModel.setSelectedType(null) }
                        )
                    }
                    items(DIALOG_QUEST_TYPES, key = { it.name }) { type ->
                        DialogTypePill(
                            label = type.label,
                            iconRes = type.icon,
                            selected = selectedType == type,
                            onClick = {
                                viewModel.setSelectedType(if (selectedType == type) null else type)
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedContent(
                targetState = isLoading,
                transitionSpec = {
                    fadeIn(animationSpec = tween(250)) togetherWith
                        fadeOut(animationSpec = tween(250))
                },
                label = "loading_content"
            ) { loading ->
                if (loading.value) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.primary)
                    }
                } else {
                    Column {
                        if (questList.isNotEmpty()) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Progress",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${(progress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                val animProgress by animateFloatAsState(
                                    targetValue = progress,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                    label = "progress"
                                )
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                ) {
                                    Box(Modifier.matchParentSize().background(colors.surfaceVariant))
                                    Box(
                                        Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(animProgress)
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(colors.primary, colors.primary.copy(alpha = 0.7f))
                                                )
                                            )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        if (questList.isEmpty()) {
                            EmptyQuestState(selectedType = selectedType)
                        } else {
                            LazyColumn(
                                modifier = Modifier.heightIn(max = 360.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(items = questList, key = { it.id }) { baseQuest ->
                                    val type = baseQuest.canonicalQuestType()
                                    val detailTag = baseQuest.questTypeDetailTag()
                                    val isFailed = QuestHelper.isTimeOver(baseQuest)
                                    val isCompleted = completedQuests.contains(baseQuest.id)

                                    val scale by animateFloatAsState(
                                        targetValue = if (isCompleted) 0.98f else 1f,
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                        label = "scale"
                                    )

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = colors.surface.copy(alpha = if (isCompleted) 0.55f else 1f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .scale(scale)
                                            .border(
                                                1.dp,
                                                if (isCompleted) Color(0xFF4CAF50).copy(alpha = 0.35f)
                                                else colors.outline.copy(alpha = 0.18f),
                                                RoundedCornerShape(14.dp)
                                            )
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable(
                                                onClick = {
                                                    onDismiss()
                                                    rootNavController?.navigate(RootRoute.ViewQuest.route + baseQuest.id)
                                                },
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = ripple(bounded = true),
                                            )
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Image(
                                                painter = painterResource(type.icon),
                                                contentDescription = type.label,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = baseQuest.title,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 15.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = when {
                                                        isFailed && !isCompleted -> colors.error
                                                        isCompleted -> colors.onSurface.copy(alpha = 0.5f)
                                                        else -> colors.onSurface
                                                    },
                                                    textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None
                                                )
                                                val timeLabel = if (baseQuest.time_range.size >= 2 &&
                                                    !(baseQuest.time_range[0] == 0 && baseQuest.time_range[1] == 24)
                                                ) {
                                                    " · ${formatHour(baseQuest.time_range[0])}-${formatHour(baseQuest.time_range[1])}"
                                                } else ""
                                                val subText = buildString {
                                                    append(type.label)
                                                    if (!detailTag.isNullOrBlank()) append(" · $detailTag")
                                                    append(timeLabel)
                                                }
                                                Text(
                                                    text = subText,
                                                    fontSize = 11.sp,
                                                    color = colors.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            if (isCompleted) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "Done",
                                                    tint = Color(0xFF4CAF50),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            } else {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = colors.primary.copy(alpha = 0.14f)
                                                ) {
                                                    Text(
                                                        text = "+${baseQuest.reward} GC",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.primary,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!showOnlyHardLockedQuests && rootNavController != null) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        rootNavController.navigate(RootRoute.ListAllQuest.route)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Quest Board", fontWeight = FontWeight.SemiBold)
                                }
                                FilledTonalButton(
                                    onClick = {
                                        onDismiss()
                                        rootNavController.navigate(RootRoute.AddNewQuest.route)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("New Quest", fontWeight = FontWeight.SemiBold)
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
private fun DialogTypePill(
    label: String,
    iconRes: Int?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) colors.primary.copy(alpha = 0.16f) else colors.surface,
        modifier = Modifier
            .border(
                1.dp,
                if (selected) colors.primary else colors.outline.copy(alpha = 0.22f),
                RoundedCornerShape(10.dp)
            )
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (iconRes != null) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(15.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) colors.primary else colors.onSurface
            )
        }
    }
}

@Composable
private fun EmptyQuestState(selectedType: IntegrationId? = null) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = if (selectedType != null) "No ${selectedType.label} quests" else "No quests scheduled",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Create one below or add it in QuestBlock to sync automatically.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}