package neth.iecal.questphone.data

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import kotlinx.serialization.Serializable
import neth.iecal.questphone.R
import neth.iecal.questphone.app.screens.quest.setup.deep_focus.SetDeepFocus
import neth.iecal.questphone.app.screens.quest.setup.swift_mark.SetSwiftMark
import neth.iecal.questphone.app.screens.quest.view.DeepFocusQuestView
import neth.iecal.questphone.app.screens.quest.view.SwiftMarkQuestView
import nethical.questphone.data.BaseIntegrationId

fun BaseIntegrationId.toAdv(): IntegrationId =
    runCatching { IntegrationId.valueOf(this.name) }.getOrDefault(IntegrationId.DAILY)

@Serializable
enum class IntegrationId(
    val icon: Int = R.drawable.ic_quest_daily,
    val label: String = "",
    val description: String = "",
    val setupScreen: @Composable (String?, NavHostController) -> Unit = { id, navController ->
        SetSwiftMark(id, navController)
    },
    val viewScreen: @Composable (CommonQuestInfo) -> Unit = { baseQuest ->
        SwiftMarkQuestView(baseQuest)
    },
    val isLoginRequired: Boolean = false,
    val isDeprecated: Boolean = false,
    val rewardCoins: Int = 10,
    val docLink: String = "",
) {
    DAILY(
        icon = R.drawable.ic_quest_daily,
        label = "Daily",
        description = "Every day. Builds a streak and syncs 1:1 with QuestBlock.",
        setupScreen = { id, navController -> SetSwiftMark(id, navController, BaseIntegrationId.DAILY) },
        viewScreen = { baseQuest -> SwiftMarkQuestView(baseQuest) },
        rewardCoins = 10,
    ),
    WEEKLY(
        icon = R.drawable.ic_quest_weekly,
        label = "Weekly",
        description = "Only on the specific days of the week you pick.",
        setupScreen = { id, navController -> SetSwiftMark(id, navController, BaseIntegrationId.WEEKLY) },
        viewScreen = { baseQuest -> SwiftMarkQuestView(baseQuest) },
        rewardCoins = 10,
    ),
    CHALLENGE(
        icon = R.drawable.ic_quest_challenge,
        label = "Challenge",
        description = "Do it every day for N days in a row for a streak challenge.",
        setupScreen = { id, navController -> SetSwiftMark(id, navController, BaseIntegrationId.CHALLENGE) },
        viewScreen = { baseQuest -> SwiftMarkQuestView(baseQuest) },
        rewardCoins = 25,
    ),
    ROUTINE(
        icon = R.drawable.ic_quest_routine,
        label = "Routine",
        description = "A multi-step checklist. Completing it satisfies Routine-First on both apps.",
        setupScreen = { id, navController -> SetSwiftMark(id, navController, BaseIntegrationId.ROUTINE) },
        viewScreen = { baseQuest -> SwiftMarkQuestView(baseQuest) },
        rewardCoins = 15,
    ),
    DEEP_FOCUS(
        icon = R.drawable.ic_quest_focus,
        label = "Focus",
        description = "Auto-starts a QuestBlock-grade Hard Focus Pomodoro lockdown session.",
        setupScreen = { id, navController -> SetDeepFocus(id, navController) },
        viewScreen = { baseQuest -> DeepFocusQuestView(baseQuest) },
        rewardCoins = 25,
    ),
    ONE_TIME(
        icon = R.drawable.ic_quest_onetime,
        label = "One-time",
        description = "A plain to-do quest. Done once and archived.",
        setupScreen = { id, navController -> SetSwiftMark(id, navController, BaseIntegrationId.ONE_TIME) },
        viewScreen = { baseQuest -> SwiftMarkQuestView(baseQuest) },
        rewardCoins = 10,
    ),
    // Hidden legacy aliases for backwards compatibility with pre-v531 local Room DB rows
    SWIFT_MARK(
        icon = R.drawable.ic_quest_daily,
        label = "Daily",
        description = "Mark as done and earn coins instantly.",
        setupScreen = { id, navController -> SetSwiftMark(id, navController, BaseIntegrationId.SWIFT_MARK) },
        viewScreen = { baseQuest -> SwiftMarkQuestView(baseQuest) },
        rewardCoins = 10,
    ),
    OPTIONAL_QUEST(
        icon = R.drawable.ic_quest_onetime,
        label = "One-time",
        description = "Optional bonus quest.",
        setupScreen = { id, navController -> SetSwiftMark(id, navController, BaseIntegrationId.OPTIONAL_QUEST) },
        viewScreen = { baseQuest -> SwiftMarkQuestView(baseQuest) },
        rewardCoins = 10,
    ),
}
