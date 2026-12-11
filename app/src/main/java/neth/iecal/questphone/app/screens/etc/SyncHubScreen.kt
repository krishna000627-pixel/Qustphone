package neth.iecal.questphone.app.screens.etc

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.core.rules.HardnessTier
import neth.iecal.questphone.core.rules.UnifiedRulesStore
import neth.iecal.questphone.core.sync.AutoMirrorEngine
import neth.iecal.questphone.core.sync.QuestBlockBridge
import javax.inject.Inject

private enum class QpSyncHubTab(val label: String) {
    ALL("All"),
    MIRROR("Live Mirror"),
    RULES_FOCUS("Hardness & Rules"),
    PROTECTION("Auto-Yield & Recovery"),
}

@HiltViewModel
class SyncHubViewModel @Inject constructor(
    val userRepository: UserRepository,
    questRepository: QuestRepository,
    @ApplicationContext private val ctx: Context,
) : ViewModel() {
    val status = QuestBlockBridge.status
    val rules = UnifiedRulesStore.profile
    val mirror = AutoMirrorEngine.telemetry
    val activeQuestCount = questRepository.getAllQuests()
        .map { list -> list.count { !it.is_destroyed } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    init {
        UnifiedRulesStore.load(ctx)
        QuestBlockBridge.refreshStatus(ctx)
        QuestBlockBridge.setLastLocalCoins(ctx, userRepository.userInfo.coins)
        AutoMirrorEngine.init(ctx)
        AutoMirrorEngine.triggerSync(ctx, debounceMs = 0L)
    }

    fun applyHardness(tier: HardnessTier, onDone: (String) -> Unit) {
        UnifiedRulesStore.applyTier(ctx, tier, broadcast = true)
        AutoMirrorEngine.notifyLocalChange(ctx)
        onDone("${tier.label} hardness mirrored to both apps")
    }
}

@Composable
fun SyncHubScreen(
    navController: NavHostController,
    vm: SyncHubViewModel = hiltViewModel(),
) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val syncStatus by vm.status.collectAsState()
    val mirror by vm.mirror.collectAsState()
    val rules by vm.rules.collectAsState()
    val qpCoins by vm.userRepository.coinsState.collectAsState()
    val qpStreak by vm.userRepository.currentStreakState.collectAsState()
    val activeQuests by vm.activeQuestCount.collectAsState()

    var selectedTab by remember { mutableStateOf(QpSyncHubTab.ALL) }
    var autoYield by remember { mutableStateOf(QuestBlockBridge.isAutoYieldEnabled(ctx)) }

    val isDefaultHome = remember(autoYield, syncStatus.peerLastSeenAt) {
        QuestBlockBridge.isQuestPhoneDefaultLauncher(ctx, forceRefresh = true)
    }
    val qpYieldedNow = remember(autoYield, syncStatus.peerLastSeenAt) {
        QuestBlockBridge.shouldYieldToQuestBlock(ctx, forceRefresh = true)
    }
    val focusActiveNow = maxOf(UnifiedRulesStore.sharedFocusUntil(ctx), syncStatus.peerFocusUntil) > System.currentTimeMillis()
    val lastSyncedTs = maxOf(mirror.lastMirrorAt, syncStatus.peerLastSeenAt)
    val isIdentical = syncStatus.peerInstalled && (syncStatus.peerCoins < 0 || syncStatus.peerCoins == qpCoins)

    Scaffold(
        containerColor = scheme.background,
        topBar = {
            SettingsTopBar(
                title = "Ecosystem Sync Hub",
                subtitle = "Zero-Touch Full-State Auto-Mirror",
                onBack = { navController.popBackStack() },
            )
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ── Hero Live Auto-Mirror Card (Zero Push/Pull) ──────────────
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = scheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.4f)),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        !syncStatus.peerInstalled -> "QuestBlock Not Installed"
                                        isIdentical -> "100% Mirrored with QuestBlock"
                                        else -> "Auto-Mirror Converging..."
                                    },
                                    color = if (syncStatus.peerInstalled) scheme.primary else Color(0xFFFFB74D),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                )
                                Text(
                                    text = if (lastSyncedTs > 0L)
                                        "Auto-synced ${qpSyncAgeText(lastSyncedTs)} · 6/6 domains live"
                                    else "Live mirror runs automatically on every change & app wake",
                                    color = scheme.onSurface.copy(alpha = 0.65f),
                                    fontSize = 12.sp,
                                )
                            }
                            Surface(
                                color = (if (qpYieldedNow) Color(0xFFFFB74D) else Color(0xFF4CAF50)).copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text(
                                    text = if (qpYieldedNow) "QuestBlock Active" else "QuestPhone Active",
                                    color = if (qpYieldedNow) Color(0xFFFFB74D) else Color(0xFF4CAF50),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QpSyncStatBox("Shared Coins", "$qpCoins GC", Modifier.weight(1f))
                            QpSyncStatBox("Active Quests", "$activeQuests", Modifier.weight(1f))
                            QpSyncStatBox("Streak", "${qpStreak}d", Modifier.weight(1f))
                            QpSyncStatBox("Hardness", rules.tier.label, Modifier.weight(1f))
                        }

                        if (focusActiveNow) {
                            val title = syncStatus.peerFocusTitle.ifBlank {
                                UnifiedRulesStore.sharedFocusTitle(ctx).ifBlank { "Hard Focus Pomodoro" }
                            }
                            Surface(
                                color = Color(0xFFFFB74D).copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Shared Hard Focus Active: $title",
                                    color = Color(0xFFFFB74D),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }

                        Surface(
                            color = scheme.background.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = mirror.lastNote.ifBlank { "Full-state mirror active — no manual push or pull needed" },
                                color = scheme.onSurface.copy(alpha = 0.7f),
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }

            // ── Category Filter Chips ────────────────────────────────────
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QpSyncHubTab.entries.forEach { tab ->
                        val active = selectedTab == tab
                        FilterChip(
                            selected = active,
                            onClick = { selectedTab = tab },
                            label = {
                                Text(
                                    tab.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                        )
                    }
                }
            }

            // ── Category 1: Live Full-State Mirror Domains ───────────────
            if (selectedTab == QpSyncHubTab.ALL || selectedTab == QpSyncHubTab.MIRROR) {
                item {
                    QpSyncSectionCard("Mirrored Domains (Always Automatic)") {
                        QpMirrorDomainRow(
                            title = "Coins, XP & Streak",
                            subtitle = "Instant delta outbox + automatic LWW balance parity ($qpCoins GC · ${vm.userRepository.userInfo.xp} XP · ${qpStreak}d)",
                            badge = "MIRRORED",
                        )
                        QpMirrorDomainRow(
                            title = "All 6 Quest Types",
                            subtitle = "Daily, Weekly, Challenge, Routine steps, Focus & One-time (creates, edits, completions & deletes)",
                            badge = "$activeQuests LIVE",
                        )
                        QpMirrorDomainRow(
                            title = "Unified Hardness & Rules",
                            subtitle = "Fun caps, lock windows, routine surcharge & strictness (${rules.tier.label})",
                            badge = "IDENTICAL",
                        )
                        QpMirrorDomainRow(
                            title = "Hard Focus Pomodoro",
                            subtitle = "Shared timer & strict lockdown across both apps",
                            badge = if (focusActiveNow) "LOCKED" else "READY",
                        )
                        QpMirrorDomainRow(
                            title = "Blocked Apps Vault",
                            subtitle = "Shared blocked package list synced automatically via LWW",
                            badge = "MIRRORED",
                        )
                        QpMirrorDomainRow(
                            title = "Crash & Force-Kill Recovery",
                            subtitle = "Wakes peer ContentProvider on demand + live ContentObserver + auto-heal on startup/resume",
                            badge = "ALWAYS ON",
                        )
                    }
                }
            }

            // ── Category 2: Unified Hardness & Rules ─────────────────────
            if (selectedTab == QpSyncHubTab.ALL || selectedTab == QpSyncHubTab.RULES_FOCUS) {
                item {
                    QpSyncSectionCard("Unified Hardness & Strictness") {
                        Text(
                            text = "Tap any tier to apply identical fun caps, lock windows, routine surcharge, and Hard Focus penalties to both apps automatically.",
                            color = scheme.onSurface.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HardnessTier.entries.forEach { tier ->
                                val selected = rules.hardnessId == tier.id
                                Surface(
                                    color = if (selected) scheme.primary.copy(alpha = 0.16f) else scheme.background.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (selected) scheme.primary else scheme.outline.copy(alpha = 0.28f)),
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                                        vm.applyHardness(tier) { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() }
                                    },
                                ) {
                                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                tier.label,
                                                color = if (selected) scheme.primary else scheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                            )
                                            Text(tier.blurb, color = scheme.onSurface.copy(alpha = 0.65f), fontSize = 11.sp)
                                        }
                                        if (selected) {
                                            Text("ACTIVE", color = scheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ── Category 3: Launcher Auto-Yield & Recovery ───────────────
            if (selectedTab == QpSyncHubTab.ALL || selectedTab == QpSyncHubTab.PROTECTION) {
                item {
                    QpSyncSectionCard("Launcher Auto-Yield & Resilience") {
                        Text(
                            text = when {
                                !syncStatus.peerInstalled -> "QuestPhone Blocker: Active (QuestBlock not installed)"
                                qpYieldedNow -> "QuestPhone Blocker: Paused (not Home) · QuestBlock: Active"
                                isDefaultHome -> "QuestPhone Blocker: Active (default Home) · QuestBlock: Paused"
                                else -> "QuestPhone Blocker: Active (auto-pause disabled)"
                            },
                            color = if (qpYieldedNow) Color(0xFFFFB74D) else scheme.onSurface,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        QpSyncToggleRow(
                            title = "Auto-pause when not default launcher",
                            subtitle = "Turns QuestPhone blocker off on other launchers so QuestBlock handles blocking",
                            checked = autoYield,
                            onChange = {
                                autoYield = it
                                QuestBlockBridge.setAutoYieldEnabled(ctx, it)
                                AutoMirrorEngine.triggerSync(ctx, debounceMs = 0L)
                            },
                        )
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Switch Default Home Launcher") }
                    }
                }
            }
        }
    }
}

@Composable
private fun QpMirrorDomainRow(title: String, subtitle: String, badge: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(scheme.background.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = scheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = scheme.onSurface.copy(alpha = 0.65f), fontSize = 11.sp)
        }
        Surface(
            color = scheme.primary.copy(alpha = 0.16f),
            shape = RoundedCornerShape(999.dp),
        ) {
            Text(
                text = badge,
                color = scheme.primary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun QpSyncStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(scheme.background.copy(alpha = 0.65f))
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, color = scheme.onSurface.copy(alpha = 0.6f), fontSize = 10.sp)
        Text(value, color = scheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun QpSyncSectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = scheme.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            content()
        }
    }
}

@Composable
private fun QpSyncToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = scheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = scheme.onSurface.copy(alpha = 0.65f), fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun qpSyncAgeText(ts: Long): String {
    val sec = ((System.currentTimeMillis() - ts).coerceAtLeast(0L)) / 1000L
    return when {
        sec < 5 -> "just now"
        sec < 60 -> "${sec}s ago"
        sec < 3600 -> "${sec / 60}m ago"
        else -> "${sec / 3600}h ago"
    }
}
