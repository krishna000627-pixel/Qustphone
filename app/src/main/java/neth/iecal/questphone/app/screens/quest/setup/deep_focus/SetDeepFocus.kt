package neth.iecal.questphone.app.screens.quest.setup.deep_focus

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import neth.iecal.questphone.R
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.app.screens.etc.MarkdownComposer
import neth.iecal.questphone.app.screens.etc.MdComponent
import neth.iecal.questphone.app.screens.etc.SettingsActionRow
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.app.screens.etc.parseMarkdown
import neth.iecal.questphone.app.screens.quest.setup.CommonSetBaseQuest
import neth.iecal.questphone.app.screens.quest.setup.QuestSetupViewModel
import neth.iecal.questphone.app.screens.quest.setup.ReviewDialog
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.data.IntegrationId
import nethical.questphone.data.BaseIntegrationId
import nethical.questphone.data.json
import nethical.questphone.data.quest.focus.DeepFocus
import nethical.questphone.data.quest.focus.FocusTimeConfig
import javax.inject.Inject

@HiltViewModel
class SetDeepFocusViewModelQuest @Inject constructor(
    questRepository: QuestRepository,
    userRepository: UserRepository
) : QuestSetupViewModel(questRepository, userRepository) {
    var selectedApps: SnapshotStateList<String> = mutableStateListOf()
    var focusTimeConfig = MutableStateFlow(FocusTimeConfig())
    var showAppSelectionDialog = MutableStateFlow(false)

    fun getDeepFocusQuest(): DeepFocus {
        return DeepFocus(
            focusTimeConfig = focusTimeConfig.value,
            unrestrictedApps = selectedApps.toSet(),
            nextFocusDurationInMillis = focusTimeConfig.value.initialTimeInMs
        )
    }

    fun saveQuest(onSuccess: () -> Unit) {
        addQuestToDb(json.encodeToString(getDeepFocusQuest())) { onSuccess() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("UnrememberedMutableState")
@Composable
fun SetDeepFocus(
    editQuestId: String? = null,
    navController: NavHostController,
    viewModel: SetDeepFocusViewModelQuest = hiltViewModel()
) {
    val colors = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val showAppSelectionDialog by viewModel.showAppSelectionDialog.collectAsState()
    val selectedApps = viewModel.selectedApps
    val focusTimeConfig by viewModel.focusTimeConfig.collectAsState()
    val questInfoState by viewModel.questInfoState.collectAsState()
    val isReviewDialogVisible by viewModel.isReviewDialogVisible.collectAsState()

    val scrollState = rememberScrollState()
    val parsedMarkdown = remember { mutableStateOf(listOf<MdComponent>()) }
    var isMdEditorVisible by remember { mutableStateOf(false) }

    BackHandler(isMdEditorVisible) {
        isMdEditorVisible = false
    }

    LaunchedEffect(Unit) {
        viewModel.loadQuestUpperData(editQuestId, BaseIntegrationId.DEEP_FOCUS) {
            val deepFocus = json.decodeFromString<DeepFocus>(it.quest_json)
            viewModel.focusTimeConfig.value = deepFocus.focusTimeConfig
            selectedApps.addAll(deepFocus.unrestrictedApps)
        }
    }

    if (showAppSelectionDialog) {
        SelectAppsDialog(
            selectedApps = viewModel.selectedApps,
            onDismiss = { viewModel.showAppSelectionDialog.value = false }
        )
    }

    if (isMdEditorVisible) {
        MarkdownComposer(
            list = parsedMarkdown.value,
            generatedMarkdown = questInfoState
        )
        return
    }

    if (isReviewDialogVisible) {
        val baseQuest = viewModel.getBaseQuestInfo()
        val deepFocus = viewModel.getDeepFocusQuest()
        ReviewDialog(
            items = listOf(baseQuest, deepFocus),
            onConfirm = {
                viewModel.saveQuest {
                    navController.popBackStack()
                }
            },
            onDismiss = { viewModel.isReviewDialogVisible.value = false }
        )
    }

    val canSubmit = questInfoState.title.isNotBlank() && questInfoState.selectedDays.isNotEmpty()

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = if (editQuestId == null) "Deep Focus Quest" else "Edit Deep Focus",
                subtitle = "Timed distraction lock with allowed app exceptions",
                onBack = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = {
                        navController.navigate("${RootRoute.IntegrationDocs.route}${IntegrationId.DEEP_FOCUS.name}")
                    }) {
                        Icon(
                            painter = painterResource(R.drawable.outline_help_24),
                            contentDescription = "Help",
                            tint = colors.onBackground
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CommonSetBaseQuest(
                createdOnDate = viewModel.userCreatedOn,
                questInfoState = questInfoState,
                onAdvancedMdEditor = {
                    parsedMarkdown.value = parseMarkdown(questInfoState.instructions)
                    isMdEditorVisible = true
                }
            )

            SettingsSectionHeader("Focus Rules")
            SettingsSectionCard {
                SettingsActionRow(
                    title = "Allowed App Exceptions",
                    subtitle = "Essential apps that stay accessible during Deep Focus",
                    badgeText = "${selectedApps.size} selected",
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.showAppSelectionDialog.value = true
                    }
                )
                HorizontalDivider(color = colors.outline.copy(alpha = 0.14f))
                SetFocusTimeUI(focusTimeConfig) {
                    viewModel.focusTimeConfig.value = it
                }
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = { viewModel.isReviewDialogVisible.value = true },
                enabled = canSubmit,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(imageVector = Icons.Default.Done, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (editQuestId == null) "Create Quest" else "Save Changes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!canSubmit) {
                Text(
                    text = if (questInfoState.title.isBlank()) "Enter a quest title to continue."
                    else "Select at least one active day.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}