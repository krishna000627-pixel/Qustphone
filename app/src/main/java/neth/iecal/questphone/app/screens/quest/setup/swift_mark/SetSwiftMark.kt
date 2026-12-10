package neth.iecal.questphone.app.screens.quest.setup.swift_mark

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import neth.iecal.questphone.R
import neth.iecal.questphone.app.navigation.RootRoute
import neth.iecal.questphone.app.screens.etc.MarkdownComposer
import neth.iecal.questphone.app.screens.etc.MdComponent
import neth.iecal.questphone.app.screens.etc.SettingsTopBar
import neth.iecal.questphone.app.screens.etc.parseMarkdown
import neth.iecal.questphone.app.screens.quest.setup.CommonSetBaseQuest
import neth.iecal.questphone.app.screens.quest.setup.QuestSetupViewModel
import neth.iecal.questphone.app.screens.quest.setup.ReviewDialog
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.data.IntegrationId
import nethical.questphone.data.BaseIntegrationId
import javax.inject.Inject

@HiltViewModel
class SetSwiftMarkViewModelQuest @Inject constructor(
    questRepository: QuestRepository,
    userRepository: UserRepository
) : QuestSetupViewModel(questRepository, userRepository)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetSwiftMark(
    editQuestId: String? = null,
    navController: NavHostController,
    viewModel: SetSwiftMarkViewModelQuest = hiltViewModel()
) {
    val colors = MaterialTheme.colorScheme
    val questInfoState by viewModel.questInfoState.collectAsState()
    var isMdEditorVisible by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val isReviewDialogVisible by viewModel.isReviewDialogVisible.collectAsState()
    val parsedMarkdown = remember { mutableStateOf(listOf<MdComponent>()) }
    val cScope = rememberCoroutineScope()

    BackHandler(isMdEditorVisible) {
        isMdEditorVisible = false
    }

    LaunchedEffect(Unit) {
        viewModel.loadQuestUpperData(editQuestId, BaseIntegrationId.SWIFT_MARK)
    }

    if (isReviewDialogVisible) {
        val baseQuest = viewModel.getBaseQuestInfo()
        ReviewDialog(
            items = listOf(baseQuest),
            onConfirm = {
                if (editQuestId == null) {
                    viewModel.addQuestToDb("") {
                        navController.popBackStack()
                    }
                } else {
                    cScope.launch {
                        val questInfo = viewModel.loadQuestData(editQuestId)
                        viewModel.addQuestToDb(questInfo?.quest_json ?: "") {
                            navController.popBackStack()
                        }
                    }
                }
            },
            onDismiss = {
                viewModel.isReviewDialogVisible.value = false
            }
        )
    }

    if (isMdEditorVisible) {
        MarkdownComposer(
            list = parsedMarkdown.value,
            generatedMarkdown = questInfoState
        )
        return
    }

    val canSubmit = questInfoState.title.isNotBlank() && questInfoState.selectedDays.isNotEmpty()

    Scaffold(
        containerColor = colors.background,
        topBar = {
            SettingsTopBar(
                title = if (editQuestId == null) "Swift Mark Quest" else "Edit Swift Mark",
                subtitle = "Mark done manually on completion",
                onBack = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = {
                        navController.navigate("${RootRoute.IntegrationDocs.route}${IntegrationId.SWIFT_MARK.name}")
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

            Spacer(Modifier.height(4.dp))

            Button(
                enabled = canSubmit,
                onClick = { viewModel.isReviewDialogVisible.value = true },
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