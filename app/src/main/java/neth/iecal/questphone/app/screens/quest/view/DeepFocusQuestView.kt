package neth.iecal.questphone.app.screens.quest.view

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import neth.iecal.questphone.app.screens.etc.SettingsSectionHeader
import neth.iecal.questphone.app.screens.etc.SettingsSectionCard
import neth.iecal.questphone.app.screens.etc.SettingsBadge
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Surface
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat.startForegroundService
import androidx.core.content.edit
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.application
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import neth.iecal.questphone.app.screens.components.TopBarActions
import neth.iecal.questphone.app.screens.quest.view.components.MdPad
import neth.iecal.questphone.app.screens.quest.view.dialogs.QuestSkipperDialog
import neth.iecal.questphone.app.theme.LocalCustomTheme
import neth.iecal.questphone.app.theme.smoothYellow
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.StatsRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.core.services.AppBlockerService
import neth.iecal.questphone.core.services.AppBlockerServiceInfo
import neth.iecal.questphone.core.focus.HardFocusController
import neth.iecal.questphone.core.services.INTENT_ACTION_START_DEEP_FOCUS
import neth.iecal.questphone.core.services.INTENT_ACTION_STOP_DEEP_FOCUS
import neth.iecal.questphone.core.utils.managers.QuestHelper
import neth.iecal.questphone.data.CommonQuestInfo
import nethical.questphone.core.core.utils.VibrationHelper
import nethical.questphone.core.core.utils.formatHour
import nethical.questphone.core.core.utils.getCurrentDate
import nethical.questphone.core.core.utils.managers.sendRefreshRequest
import nethical.questphone.data.game.InventoryItem
import nethical.questphone.data.json
import nethical.questphone.data.quest.focus.DeepFocus
import nethical.questphone.data.xpToRewardForQuest
import javax.inject.Inject

private const val PREF_NAME = "deep_focus_prefs"
private const val KEY_START_TIME = "start_time_"
private const val KEY_PAUSED_ELAPSED = "paused_elapsed_"

@HiltViewModel
class DeepFocusQuestViewVM @Inject constructor(questRepository: QuestRepository,
                                               userRepository: UserRepository,
                                               statsRepository: StatsRepository,
                                               application: Application
) : ViewQuestVM(
    questRepository, userRepository, statsRepository, application
){
    val isQuestRunning = MutableStateFlow(false)
    val isTimerActive = MutableStateFlow(false)
    val isAppInForeground = MutableStateFlow(false)
    val questHelper = QuestHelper(application)

    var deepFocus = DeepFocus()
    val focusDuration = MutableStateFlow(0L)

    var questKey = ""
    val startTimeKey = KEY_START_TIME + questKey
    val pausedElapsedKey = KEY_PAUSED_ELAPSED + questKey
    val prefs = application.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)


    fun setDeepFocus(){
        deepFocus = json.decodeFromString<DeepFocus>(commonQuestInfo.quest_json)
        questKey =  commonQuestInfo.title.replace(" ", "_").lowercase()

        isQuestRunning.value = questHelper.isQuestRunning(commonQuestInfo.id)
        if (isQuestRunning.value && !isQuestComplete.value) {
            isTimerActive.value = true
        }
        focusDuration.value = deepFocus.nextFocusDurationInMillis
        Log.d("Deep Focus Length",focusDuration.value.toString())
    }

    fun encodeToCommonQuest(){
        commonQuestInfo.quest_json = json.encodeToString(deepFocus)
    }

    fun startQuest(){
        questHelper.setQuestRunning(commonQuestInfo.id, true)
        isQuestRunning.value = true
        isTimerActive.value = true

        if(!AppBlockerServiceInfo.isUsingAccessibilityService && AppBlockerServiceInfo.appBlockerService==null){
            startForegroundService(application,Intent(application, AppBlockerService::class.java))
        }
        // Clear any existing data and set fresh start time
        prefs.edit {
            putLong(KEY_START_TIME + questKey, System.currentTimeMillis())
                .putLong(KEY_PAUSED_ELAPSED + questKey, 0L)
        }

        val intent = Intent(INTENT_ACTION_START_DEEP_FOCUS)
        intent.putStringArrayListExtra("exception", deepFocus.unrestrictedApps.toCollection(ArrayList()))
        intent.putExtra("duration", deepFocus.nextFocusDurationInMillis)
        application.sendBroadcast(intent)
        HardFocusController.startHardFocus(application, deepFocus.nextFocusDurationInMillis, commonQuestInfo.title, deepFocus.unrestrictedApps)
    }

    fun onDeepFocusComplete(){
        HardFocusController.stopHardFocus(application)
        questHelper.setQuestRunning(commonQuestInfo.id, false)
        deepFocus.incrementTime()
        focusDuration.value = deepFocus.nextFocusDurationInMillis
        encodeToCommonQuest()
        saveMarkedQuestToDb()

        isQuestRunning.value = false
        isTimerActive.value = false

        progress.value = 1f
        // Clear saved times
        prefs.edit {
            remove(startTimeKey)
                .remove(pausedElapsedKey)
        }

        sendRefreshRequest(application, INTENT_ACTION_STOP_DEEP_FOCUS)

        AppBlockerServiceInfo.deepFocus.isRunning = false
    }

    fun saveState(){
        if (isQuestRunning.value) {
            val prefs = application.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val startTimeKey = KEY_START_TIME + questKey
            val savedStartTime = prefs.getLong(startTimeKey, 0L)

            if (savedStartTime > 0) {
                val pausedElapsedKey = KEY_PAUSED_ELAPSED + questKey
                val elapsedTime = System.currentTimeMillis() - savedStartTime
                prefs.edit { putLong(pausedElapsedKey, elapsedTime) }
            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DeepFocusQuestView(
    commonQuestInfo: CommonQuestInfo,
    viewModel: DeepFocusQuestViewVM = hiltViewModel()
) {
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val isInTimeRange by viewModel.isInTimeRange.collectAsState()
    val isQuestComplete by viewModel.isQuestComplete.collectAsState()
    val isQuestRunning by viewModel.isQuestRunning.collectAsState()
    val timerActive by viewModel.isTimerActive.collectAsState()
    val progress by viewModel.progress.collectAsState()
    val coins by viewModel.coins.collectAsState()
    val duration by viewModel.focusDuration.collectAsState()

    val questKey = commonQuestInfo.title.replace(" ", "_").lowercase()
    val startTimeKey = KEY_START_TIME + questKey
    val pausedElapsedKey = KEY_PAUSED_ELAPSED + questKey
    val isHideStartButton = isQuestComplete || isQuestRunning || !isInTimeRange
    val scrollState = rememberScrollState()

    LaunchedEffect(Unit) {
        viewModel.setCommonQuest(commonQuestInfo)
        viewModel.setDeepFocus()
    }

    LaunchedEffect(timerActive) {
        if (timerActive) {
            val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val savedStartTime = prefs.getLong(startTimeKey, 0L)
            val pausedElapsed = prefs.getLong(pausedElapsedKey, 0L)
            val startTime = if (savedStartTime == 0L) {
                val newStartTime = System.currentTimeMillis() - pausedElapsed
                prefs.edit { putLong(startTimeKey, newStartTime) }
                newStartTime
            } else savedStartTime

            while (progress < 1f) {
                val elapsedTime = System.currentTimeMillis() - startTime
                viewModel.progress.value = (elapsedTime / duration.toFloat()).coerceIn(0f, 1f)
                delay(1000)
            }
        }
    }

    LaunchedEffect(progress) {
        if (progress >= 1f && isQuestRunning) {
            viewModel.onDeepFocusComplete()
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.saveState() }
    }

    BackHandler(isQuestRunning) {}

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = cs.background,
        floatingActionButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 8.dp
                )
            ) {
                if (!isQuestComplete && viewModel.getInventoryItemCount(InventoryItem.QUEST_SKIPPER) > 0) {
                    Surface(
                        onClick = {
                            VibrationHelper.vibrate(50)
                            viewModel.isQuestSkippedDialogVisible.value = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = cs.surfaceContainerHigh,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.55f))
                    ) {
                        Image(
                            painter = painterResource(nethical.questphone.data.R.drawable.quest_skipper),
                            contentDescription = "Use quest skipper",
                            modifier = Modifier
                                .padding(10.dp)
                                .size(26.dp)
                        )
                    }
                }
                if (!isHideStartButton) {
                    Button(
                        onClick = {
                            VibrationHelper.vibrate(100)
                            viewModel.startQuest()
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(text = "Start Focusing", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    ) { innerPadding ->
        if (isQuestRunning && progress < 1f || isQuestComplete) {
            LocalCustomTheme.current.DeepFocusThemeObjects(
                innerPadding,
                progress,
                commonQuestInfo.id + getCurrentDate()
            )
        }

        QuestSkipperDialog(viewModel)

        Box(Modifier.fillMaxSize()) {
            Column(Modifier.padding(WindowInsets.statusBarsIgnoringVisibility.asPaddingValues())) {
                TopBarActions(coins, 0, isCoinsVisible = true)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SettingsSectionCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = commonQuestInfo.title,
                                    textDecoration = if (!isInTimeRange) TextDecoration.LineThrough else TextDecoration.None,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                SettingsBadge(
                                    text = when {
                                        isQuestComplete -> "Completed"
                                        isQuestRunning -> "Active"
                                        !isInTimeRange -> "Outside Window"
                                        else -> "${duration / 60_000}m"
                                    },
                                    color = if (isQuestComplete || isQuestRunning) cs.primary else cs.onSurfaceVariant
                                )
                            }

                            val baseXp = xpToRewardForQuest(viewModel.level)
                            val hasBooster = !isQuestComplete && viewModel.isBoosterActive(InventoryItem.XP_BOOSTER)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SettingsBadge(
                                    text = "+${commonQuestInfo.reward} GC · +$baseXp XP",
                                    color = cs.primary
                                )
                                if (hasBooster) {
                                    SettingsBadge(text = "+$baseXp XP Boost", color = smoothYellow)
                                }
                            }

                            Text(
                                text = "Window: ${formatHour(commonQuestInfo.time_range[0])} - ${formatHour(commonQuestInfo.time_range[1])}",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )

                            if (isQuestRunning && progress < 1f) {
                                val remainingSeconds = ((duration * (1 - progress)) / 1000).toInt()
                                val minutes = remainingSeconds / 60
                                val seconds = remainingSeconds % 60
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Remaining", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                                        Text(
                                            text = "$minutes:${seconds.toString().padStart(2, '0')}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Black,
                                            color = cs.primary
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { progress.coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = cs.primary,
                                        trackColor = cs.surfaceContainerHighest
                                    )
                                }
                            }
                        }
                    }

                    val pm = context.packageManager
                    val apps = viewModel.deepFocus.unrestrictedApps.mapNotNull { packageName ->
                        try {
                            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString() to packageName
                        } catch (_: PackageManager.NameNotFoundException) {
                            null
                        }
                    }

                    if (apps.isNotEmpty()) {
                        SettingsSectionHeader("Allowed Apps During Focus")
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            apps.forEach { (appName, packageName) ->
                                Surface(
                                    onClick = {
                                        val intent = pm.getLaunchIntentForPackage(packageName)
                                        intent?.let { context.startActivity(it) }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = cs.surfaceContainerLow,
                                    border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = appName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = cs.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (commonQuestInfo.instructions.isNotBlank()) {
                        SettingsSectionHeader("Instructions")
                        SettingsSectionCard {
                            MdPad(commonQuestInfo)
                        }
                    }

                    Spacer(
                        Modifier.height(
                            WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues()
                                .calculateBottomPadding() + 80.dp
                        )
                    )
                }
            }
        }
    }
}
