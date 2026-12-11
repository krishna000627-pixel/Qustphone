package neth.iecal.questphone.app.screens.etc

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import neth.iecal.questphone.core.focus.HardFocusController
import neth.iecal.questphone.core.rules.UnifiedRulesStore
import neth.iecal.questphone.core.sync.AutoMirrorEngine
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import neth.iecal.questphone.app.theme.LocalCustomTheme
import neth.iecal.questphone.backed.repositories.UserRepository
import javax.inject.Inject

enum class PomodoroPhase { WORK, SHORT_BREAK, LONG_BREAK }

@HiltViewModel
class FocusTimerViewModel @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val appContext: android.content.Context,
    val userRepository: UserRepository
) : ViewModel() {

    private val _phase = MutableStateFlow(PomodoroPhase.WORK)
    val phase = _phase.asStateFlow()

    private val _secondsLeft = MutableStateFlow(0)
    val secondsLeft = _secondsLeft.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning = _isRunning.asStateFlow()

    private val _sessionCount = MutableStateFlow(0)
    val sessionCount = _sessionCount.asStateFlow()

    private val _coinsEarned = MutableStateFlow(0)
    val coinsEarned = _coinsEarned.asStateFlow()

    private var timerJob: Job? = null

    init { resetTimer() }

    private fun totalSeconds(): Int {
        val u = userRepository.userInfo
        return when (_phase.value) {
            PomodoroPhase.WORK -> u.pomodoroWorkMinutes * 60
            PomodoroPhase.SHORT_BREAK -> u.pomodoroBreakMinutes * 60
            PomodoroPhase.LONG_BREAK -> u.pomodoroBreakMinutes * 60 * 3
        }
    }

    fun selectPhase(newPhase: PomodoroPhase) {
        timerJob?.cancel()
        _isRunning.value = false
        _phase.value = newPhase
        _secondsLeft.value = totalSeconds()
    }

    fun resetTimer() {
        timerJob?.cancel()
        _isRunning.value = false
        _secondsLeft.value = totalSeconds()
    }

    fun toggleTimer() {
        if (_isRunning.value) {
            timerJob?.cancel()
            _isRunning.value = false
        } else {
            _isRunning.value = true
            timerJob = viewModelScope.launch {
                while (_secondsLeft.value > 0) {
                    delay(1000)
                    _secondsLeft.value--
                }
                onPhaseComplete()
            }
        }
    }

    private fun onPhaseComplete() {
        _isRunning.value = false
        if (_phase.value == PomodoroPhase.WORK) {
            val reward = userRepository.userInfo.pomodoroCoinReward
            userRepository.addCoins(reward)
            _coinsEarned.value += reward
            _sessionCount.value++
            FocusSessionStore.save(
                appContext,
                FocusSession(
                    startMs = System.currentTimeMillis() - totalSeconds() * 1000L,
                    durationMs = totalSeconds() * 1000L,
                    coinsEarned = reward,
                    phase = "WORK"
                )
            )
            _phase.value = if (_sessionCount.value % 4 == 0) PomodoroPhase.LONG_BREAK
            else PomodoroPhase.SHORT_BREAK
        } else {
            _phase.value = PomodoroPhase.WORK
        }
        resetTimer()
    }

    fun skipPhase() {
        timerJob?.cancel()
        onPhaseComplete()
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusTimerScreen(
    navController: NavController,
    vm: FocusTimerViewModel = hiltViewModel()
) {
    val phase by vm.phase.collectAsState()
    val secondsLeft by vm.secondsLeft.collectAsState()
    val isRunning by vm.isRunning.collectAsState()
    val sessionCount by vm.sessionCount.collectAsState()
    val coinsEarned by vm.coinsEarned.collectAsState()

    val colors = MaterialTheme.colorScheme
    val labels = LocalCustomTheme.current.labels
    val u = vm.userRepository.userInfo

    val ctx = LocalContext.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            nowMs = System.currentTimeMillis()
        }
    }
    val syncedUntil = UnifiedRulesStore.sharedFocusUntil(ctx)
    val syncedTitle = UnifiedRulesStore.sharedFocusTitle(ctx)
    val syncedStrict = UnifiedRulesStore.sharedFocusStrict(ctx)
    val syncedRemainMs = (syncedUntil - nowMs).coerceAtLeast(0L)
    val isSyncedFocusActive = syncedRemainMs > 0L
    val isSyncedTest = syncedTitle.contains("TEST", ignoreCase = true)

    var workMins by remember { mutableStateOf(u.pomodoroWorkMinutes) }
    var breakMins by remember { mutableStateOf(u.pomodoroBreakMinutes) }
    var coinReward by remember { mutableStateOf(u.pomodoroCoinReward) }

    val totalSecs = when (phase) {
        PomodoroPhase.WORK -> workMins * 60
        PomodoroPhase.SHORT_BREAK -> breakMins * 60
        PomodoroPhase.LONG_BREAK -> breakMins * 60 * 3
    }.coerceAtLeast(1)

    val progress = (secondsLeft.toFloat() / totalSecs).coerceIn(0f, 1f)
    val animProgress by animateFloatAsState(progress, tween(450), label = "focusProgress")

    val phaseColor = when (phase) {
        PomodoroPhase.WORK -> colors.primary
        PomodoroPhase.SHORT_BREAK -> colors.tertiary
        PomodoroPhase.LONG_BREAK -> colors.secondary
    }
    val phaseLabel = when (phase) {
        PomodoroPhase.WORK -> "DEEP FOCUS"
        PomodoroPhase.SHORT_BREAK -> "SHORT BREAK"
        PomodoroPhase.LONG_BREAK -> "LONG BREAK"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = labels.focus,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onBackground
                        )
                        Text(
                            text = "Session ${sessionCount + 1} · +$coinReward ${labels.currency.lowercase()} per cycle",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background)
            )
        },
        containerColor = colors.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // Phase selector pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.outline.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    PomodoroPhase.WORK to "Focus",
                    PomodoroPhase.SHORT_BREAK to "Short Break",
                    PomodoroPhase.LONG_BREAK to "Long Break"
                ).forEach { (itemPhase, text) ->
                    val selected = phase == itemPhase
                    Surface(
                        onClick = { vm.selectPhase(itemPhase) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) phaseColor else Color.Transparent,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = text,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.onPrimary else colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Cycle progress dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(4) { i ->
                    val filled = i < (sessionCount % 4)
                    Box(
                        modifier = Modifier
                            .size(if (filled) 10.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (filled) phaseColor else colors.surfaceVariant)
                            .border(
                                width = 1.dp,
                                color = if (filled) phaseColor else colors.outline.copy(alpha = 0.35f),
                                shape = CircleShape
                            )
                    )
                }
            }

            // Circular dial
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(250.dp)
            ) {
                val trackColor = colors.surfaceVariant
                Canvas(modifier = Modifier.size(250.dp)) {
                    val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(trackColor, 0f, 360f, false, style = stroke)
                    drawArc(phaseColor, -90f, animProgress * 360f, false, style = stroke)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val displaySecs = if (isSyncedFocusActive) (syncedRemainMs / 1000L).toInt() else secondsLeft
                    val dialText = if (displaySecs >= 3600) {
                        "%d:%02d:%02d".format(displaySecs / 3600, (displaySecs % 3600) / 60, displaySecs % 60)
                    } else {
                        "%02d:%02d".format(displaySecs / 60, displaySecs % 60)
                    }
                    Text(
                        text = dialText,
                        fontSize = if (displaySecs >= 3600) 44.sp else 54.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1).sp,
                        color = colors.onBackground
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            isSyncedTest -> "TEST FOCUS"
                            isSyncedFocusActive && syncedStrict -> "STRICT FOCUS"
                            isSyncedFocusActive -> syncedTitle.ifBlank { "FOCUS ACTIVE" }.uppercase()
                            else -> phaseLabel
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSyncedFocusActive) colors.error else phaseColor,
                        letterSpacing = 1.6.sp
                    )
                    if (coinsEarned > 0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "+$coinsEarned ${labels.currency} earned today",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary
                        )
                    }
                }
            }

            if (isSyncedFocusActive) {
                if (isSyncedTest || !syncedStrict) {
                    Button(
                        onClick = {
                            HardFocusController.stopHardFocus(ctx)
                            AutoMirrorEngine.notifyLocalChange(ctx)
                            nowMs = System.currentTimeMillis()
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.error,
                            contentColor = colors.onError
                        )
                    ) {
                        Text(
                            text = if (isSyncedTest) "Leave Test Focus" else "Leave Focus",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.error.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Strict Focus active · locked until timer ends",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.error,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            // Primary controls
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { vm.resetTimer() },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface),
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.35f))
                ) {
                    Text("Reset", fontWeight = FontWeight.Medium)
                }

                Button(
                    onClick = { vm.toggleTimer() },
                    modifier = Modifier.weight(1.4f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = phaseColor,
                        contentColor = colors.onPrimary
                    )
                ) {
                    Text(
                        text = if (isRunning) "Pause" else "Start",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                OutlinedButton(
                    onClick = { vm.skipPhase() },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurfaceVariant),
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.35f))
                ) {
                    Text("Skip", fontWeight = FontWeight.Medium)
                }
            }

            // Adaptive Configuration Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = colors.surface),
                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.24f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "TIMER CONFIGURATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        fontWeight = FontWeight.Bold
                    )
                    FocusStepperRow(
                        label = "Work Duration",
                        valueText = "${workMins} min",
                        accent = phaseColor,
                        onDecrement = {
                            if (workMins > 5) {
                                workMins -= 5
                                u.pomodoroWorkMinutes = workMins
                                vm.userRepository.saveUserInfo()
                                vm.resetTimer()
                            }
                        },
                        onIncrement = {
                            if (workMins < 90) {
                                workMins += 5
                                u.pomodoroWorkMinutes = workMins
                                vm.userRepository.saveUserInfo()
                                vm.resetTimer()
                            }
                        }
                    )
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.18f))
                    FocusStepperRow(
                        label = "Break Duration",
                        valueText = "${breakMins} min",
                        accent = phaseColor,
                        onDecrement = {
                            if (breakMins > 1) {
                                breakMins -= 1
                                u.pomodoroBreakMinutes = breakMins
                                vm.userRepository.saveUserInfo()
                                vm.resetTimer()
                            }
                        },
                        onIncrement = {
                            if (breakMins < 30) {
                                breakMins += 1
                                u.pomodoroBreakMinutes = breakMins
                                vm.userRepository.saveUserInfo()
                                vm.resetTimer()
                            }
                        }
                    )
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.18f))
                    FocusStepperRow(
                        label = "${labels.currency} per Session",
                        valueText = "$coinReward",
                        accent = phaseColor,
                        onDecrement = {
                            if (coinReward >= 5) {
                                coinReward -= 5
                                u.pomodoroCoinReward = coinReward
                                vm.userRepository.saveUserInfo()
                            }
                        },
                        onIncrement = {
                            coinReward += 5
                            u.pomodoroCoinReward = coinReward
                            vm.userRepository.saveUserInfo()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusStepperRow(
    label: String,
    valueText: String,
    accent: Color,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalIconButton(
                onClick = onDecrement,
                modifier = Modifier.size(32.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = colors.surfaceVariant,
                    contentColor = accent
                )
            ) {
                Text("-", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                modifier = Modifier.widthIn(min = 52.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            FilledTonalIconButton(
                onClick = onIncrement,
                modifier = Modifier.size(32.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = colors.surfaceVariant,
                    contentColor = accent
                )
            ) {
                Text("+", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}
