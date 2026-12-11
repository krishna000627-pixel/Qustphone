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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.core.rules.HardnessTier
import neth.iecal.questphone.core.rules.UnifiedRuleProfile
import neth.iecal.questphone.core.rules.UnifiedRulesStore
import neth.iecal.questphone.core.sync.QuestBlockBridge
import org.json.JSONArray
import javax.inject.Inject

private enum class QpSyncHubTab(val label: String) {
    ALL("All"),
    COINS_QUESTS("Coins & Quests"),
    RULES_FOCUS("Rules & Focus"),
    PROTECTION("Resilience"),
}

@HiltViewModel
class SyncHubViewModel @Inject constructor(
    val userRepository: UserRepository,
    private val questRepository: QuestRepository,
    @ApplicationContext private val ctx: Context,
) : ViewModel() {
    val status = QuestBlockBridge.status
    val rules = UnifiedRulesStore.profile

    init {
        UnifiedRulesStore.load(ctx)
        QuestBlockBridge.refreshStatus(ctx)
        QuestBlockBridge.setLastLocalCoins(ctx, userRepository.userInfo.coins)
    }

    fun syncEverything(onDone: (String) -> Unit) = viewModelScope.launch(Dispatchers.IO) {
        val pulled = pullFromProviderInternal()
        val u = userRepository.userInfo
        val activeCount = questRepository.getAllQuestsAsList().count { !it.is_destroyed }
        QuestBlockBridge.setLastLocalCoins(ctx, u.coins)
        QuestBlockBridge.requestSync(ctx, u.coins, u.xp, u.streak.currentStreak, activeCount)
        withContext(Dispatchers.Main) {
            onDone(if (pulled) "Synced & pulled live state from QuestBlock" else "Sync request sent to QuestBlock")
        }
    }

    fun forceProviderPull(onDone: (String) -> Unit) = viewModelScope.launch(Dispatchers.IO) {
        val ok = pullFromProviderInternal()
        withContext(Dispatchers.Main) {
            onDone(if (ok) "Pulled live state directly from QuestBlock provider" else "QuestBlock provider unreachable")
        }
    }

    private fun pullFromProviderInternal(): Boolean {
        val snap = QuestBlockBridge.pullPeerProviderState(ctx) ?: return false
        val ackIds = mutableListOf<String>()
        if (snap.outboxJson.isNotBlank() && QuestBlockBridge.isCoinSyncEnabled(ctx)) {
            runCatching {
                val arr = JSONArray(snap.outboxJson)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    val delta = o.optInt("delta", 0)
                    val reason = o.optString("reason", "QuestBlock Sync").ifBlank { "QuestBlock Sync" }
                    if (id.isNotBlank()) ackIds += id
                    if (delta != 0 && !QuestBlockBridge.isEventApplied(ctx, id)) {
                        userRepository.applyExternalCoinDelta(delta, "QuestBlock: $reason")
                        if (id.isNotBlank()) QuestBlockBridge.markEventsApplied(ctx, listOf(id))
                    }
                }
            }
        }
        if (ackIds.isNotEmpty()) {
            QuestBlockBridge.ackPeerProviderEvents(ctx, ackIds)
        }
        UnifiedRuleProfile.fromJson(snap.rulesJson)?.let { remote ->
            UnifiedRulesStore.applyRemote(ctx, remote)
        }
        QuestBlockBridge.recordPeerFocus(ctx, snap.focusUntil, snap.focusTitle)
        if (snap.focusUntil > System.currentTimeMillis()) {
            UnifiedRulesStore.saveSharedFocus(ctx, snap.focusUntil, snap.focusTitle, snap.focusStrict)
        }
        if (snap.coins >= 0) {
            QuestBlockBridge.recordPeerSnapshot(
                ctx = ctx,
                coins = snap.coins,
                xp = 0,
                streak = 0,
                activeQuests = 0,
                yielded = snap.yielded,
                focusActive = snap.focusUntil > System.currentTimeMillis(),
                summary = if (ackIds.isNotEmpty()) "Provider pulled ${ackIds.size} event(s)" else "Provider sync OK",
            )
        }
        return true
    }

    fun pushCoins(onDone: (String) -> Unit) = viewModelScope.launch(Dispatchers.IO) {
        val u = userRepository.userInfo
        val activeCount = questRepository.getAllQuestsAsList().count { !it.is_destroyed }
        QuestBlockBridge.pushBalanceReconcile(ctx, u.coins, u.xp, u.streak.currentStreak, activeCount)
        withContext(Dispatchers.Main) { onDone("Pushed QuestPhone balance to QuestBlock") }
    }

    fun pullCoins(onDone: (String) -> Unit) {
        val snap = QuestBlockBridge.refreshStatus(ctx)
        if (snap.peerCoins < 0) {
            onDone("Tap Sync Everything first to read QuestBlock balance")
            return
        }
        userRepository.reconcileExternalCoins(snap.peerCoins, "Pulled balance from QuestBlock")
        onDone("Matched QuestPhone coins to QuestBlock (${snap.peerCoins} GC)")
    }

    fun pushQuests(onDone: (String) -> Unit) = viewModelScope.launch(Dispatchers.IO) {
        val quests = questRepository.getAllQuestsAsList().filter { !it.is_destroyed }
        val u = userRepository.userInfo
        QuestBlockBridge.pushQuests(ctx, quests, u.coins, u.xp, u.streak.currentStreak)
        withContext(Dispatchers.Main) { onDone("Pushed ${quests.size} active quest(s) to QuestBlock") }
    }

    fun applyHardness(tier: HardnessTier, onDone: (String) -> Unit) {
        UnifiedRulesStore.applyTier(ctx, tier, broadcast = true)
        onDone("Applied ${tier.label} hardness to both apps")
    }

    fun pushRules(onDone: (String) -> Unit) {
        val current = UnifiedRulesStore.load(ctx)
        UnifiedRulesStore.saveLocal(ctx, current, broadcast = true)
        onDone("Pushed unified rules to QuestBlock")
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
    val rules by vm.rules.collectAsState()
    val qpCoins by vm.userRepository.coinsState.collectAsState()

    var selectedTab by remember { mutableStateOf(QpSyncHubTab.ALL) }
    var autoYield by remember { mutableStateOf(QuestBlockBridge.isAutoYieldEnabled(ctx)) }
    var coinSync by remember { mutableStateOf(QuestBlockBridge.isCoinSyncEnabled(ctx)) }
    var questSync by remember { mutableStateOf(QuestBlockBridge.isQuestSyncEnabled(ctx)) }

    LaunchedEffect(Unit) {
        vm.syncEverything {}
    }

    val isDefaultHome = remember(autoYield, syncStatus.peerLastSeenAt) {
        QuestBlockBridge.isQuestPhoneDefaultLauncher(ctx, forceRefresh = true)
    }
    val qpYieldedNow = remember(autoYield, syncStatus.peerLastSeenAt) {
        QuestBlockBridge.shouldYieldToQuestBlock(ctx, forceRefresh = true)
    }
    val focusActiveNow = maxOf(UnifiedRulesStore.sharedFocusUntil(ctx), syncStatus.peerFocusUntil) > System.currentTimeMillis()

    Scaffold(
        containerColor = scheme.background,
        topBar = {
            SettingsTopBar(
                title = "Ecosystem Sync Hub",
                subtitle = "QuestPhone <-> QuestBlock Bridge",
                onBack = { navController.popBackStack() },
            )
        },
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ── Hero Card ────────────────────────────────────────────────
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = scheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.35f)),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        !syncStatus.peerInstalled -> "QuestBlock Not Installed"
                                        syncStatus.peerLastSeenAt > 0L -> "Connected to QuestBlock"
                                        else -> "QuestBlock Ready"
                                    },
                                    color = if (syncStatus.peerInstalled) scheme.primary else Color(0xFFFFB74D),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                )
                                Text(
                                    text = if (syncStatus.peerLastSeenAt > 0L)
                                        "Last sync ${qpSyncAgeText(syncStatus.peerLastSeenAt)} · Queue: ${syncStatus.pendingCount}"
                                    else "Tap Sync Everything to run initial handshake",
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
                            QpSyncStatBox("QuestPhone", "$qpCoins GC", Modifier.weight(1f))
                            QpSyncStatBox("QuestBlock", if (syncStatus.peerCoins >= 0) "${syncStatus.peerCoins} GC" else "--", Modifier.weight(1f))
                            QpSyncStatBox("Hardness", rules.tier.label, Modifier.weight(1f))
                        }

                        if (focusActiveNow) {
                            val title = syncStatus.peerFocusTitle.ifBlank { UnifiedRulesStore.sharedFocusTitle(ctx).ifBlank { "Hard Focus Pomodoro" } }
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

                        Button(
                            onClick = { vm.syncEverything { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() } },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Sync Everything Now (Push + Provider Pull)", fontWeight = FontWeight.SemiBold) }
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
                            label = { Text(tab.label, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium) },
                        )
                    }
                }
            }

            // ── Category 1: Coins & Quests ───────────────────────────────
            if (selectedTab == QpSyncHubTab.ALL || selectedTab == QpSyncHubTab.COINS_QUESTS) {
                item {
                    QpSyncSectionCard("Coins & 6-Type Quests") {
                        QpSyncToggleRow(
                            title = "Guaranteed Coin Sync",
                            subtitle = "Persistent outbox + UUID ACK deduplication across both apps",
                            checked = coinSync,
                            onChange = { coinSync = it; QuestBlockBridge.setCoinSyncEnabled(ctx, it) },
                        )
                        QpSyncToggleRow(
                            title = "Cross-App Quest Sync",
                            subtitle = "Syncs Daily, Weekly, Challenge, Routine, Focus, and One-time quests",
                            checked = questSync,
                            onChange = { questSync = it; QuestBlockBridge.setQuestSyncEnabled(ctx, it) },
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { vm.pushCoins { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() } },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Push Coins") }
                            OutlinedButton(
                                onClick = { vm.pullCoins { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() } },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Pull Coins") }
                        }
                        OutlinedButton(
                            onClick = { vm.pushQuests { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() } },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Push All Active Quests to QuestBlock") }
                    }
                }
            }

            // ── Category 2: Unified Hardness & Rules ─────────────────────
            if (selectedTab == QpSyncHubTab.ALL || selectedTab == QpSyncHubTab.RULES_FOCUS) {
                item {
                    QpSyncSectionCard("Unified Hardness & Strictness") {
                        Text(
                            text = "Same 4 strictness tiers as QuestBlock. Picking a tier syncs fun caps, lock windows, routine surcharge, and Hard Focus penalties to both apps.",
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
                                            Text(tier.label, color = if (selected) scheme.primary else scheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                            Text(tier.blurb, color = scheme.onSurface.copy(alpha = 0.65f), fontSize = 11.sp)
                                        }
                                        if (selected) {
                                            Text("ACTIVE", color = scheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { vm.pushRules { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() } },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Push Current Rules to QuestBlock") }
                    }
                }
            }

            // ── Category 3: Force-Kill Resilience & Auto-Yield ───────────
            if (selectedTab == QpSyncHubTab.ALL || selectedTab == QpSyncHubTab.PROTECTION) {
                item {
                    QpSyncSectionCard("Launcher Auto-Yield & Force-Kill Capture") {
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
                                vm.syncEverything {}
                            },
                        )
                        Text(
                            text = "3-Layer Sync: Live Broadcast Push + Force-Kill-Proof ContentProvider Pull + Blocker Service Watchdog",
                            color = scheme.onSurface.copy(alpha = 0.65f),
                            fontSize = 11.sp,
                        )
                        if (syncStatus.lastSummary.isNotBlank()) {
                            Text("Last event: ${syncStatus.lastSummary}", color = scheme.onSurface.copy(alpha = 0.65f), fontSize = 11.sp)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { vm.forceProviderPull { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show() } },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Force Pull") }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        ctx.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                            ) { Text("Switch Home") }
                        }
                    }
                }
            }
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
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, color = scheme.onSurface.copy(alpha = 0.6f), fontSize = 11.sp)
        Text(value, color = scheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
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
