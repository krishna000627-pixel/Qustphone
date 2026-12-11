package neth.iecal.questphone.core.sync

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.core.rules.UnifiedRuleProfile
import neth.iecal.questphone.core.rules.UnifiedRulesStore
import neth.iecal.questphone.data.CommonQuestInfo
import nethical.questphone.core.core.utils.getCurrentDate
import nethical.questphone.data.BaseIntegrationId
import nethical.questphone.data.DayOfWeek
import nethical.questphone.data.json
import nethical.questphone.data.quest.focus.DeepFocus
import nethical.questphone.data.quest.focus.FocusTimeConfig
import org.json.JSONArray
import javax.inject.Inject

/**
 * Receives high-reliability cross-app sync broadcasts from QuestBlock:
 * - ACTION_SYNC_EVENTS: batched idempotent coin deltas (deduplicated by event_id, ACKed back)
 * - ACTION_COIN_DELTA: single coin delta fallback
 * - ACTION_SYNC_ACK: confirms QuestBlock applied our queued outbox events + updates peer snapshot
 * - ACTION_REQUEST_STATUS / QB_ACTION_STATUS_REPLY: replies with live QuestPhone status + flushes outbox
 * - ACTION_BALANCE_RECONCILE: aligns QuestPhone coins to QuestBlock's balance
 * - ACTION_QUEST_SYNC: imports quests pushed from QuestBlock (title-deduplicated)
 */
@AndroidEntryPoint
class QuestBlockSyncReceiver : BroadcastReceiver() {

    @Inject lateinit var userRepository: UserRepository
    @Inject lateinit var questRepository: QuestRepository

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appCtx = context.applicationContext
        val replyPkg = intent.getStringExtra(QuestBlockBridge.EXTRA_REPLY_PACKAGE)
            ?.takeIf { it.isNotBlank() }
            ?: QuestBlockBridge.QUESTBLOCK_PKG

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val peerCoins = intent.getIntExtra(QuestBlockBridge.EXTRA_COINS, -1)
                val peerXp = intent.getIntExtra(QuestBlockBridge.EXTRA_XP, 0)
                val peerStreak = intent.getIntExtra(QuestBlockBridge.EXTRA_STREAK, 0)
                val peerQuests = intent.getIntExtra(QuestBlockBridge.EXTRA_ACTIVE_QUESTS, 0)
                val peerYielded = intent.getBooleanExtra(QuestBlockBridge.EXTRA_YIELDED, false)
                val peerFocus = intent.getBooleanExtra(QuestBlockBridge.EXTRA_FOCUS_ACTIVE, false)

                when (action) {
                    QuestBlockBridge.ACTION_SYNC_EVENTS -> {
                        if (QuestBlockBridge.isCoinSyncEnabled(appCtx)) {
                            val raw = intent.getStringExtra(QuestBlockBridge.EXTRA_EVENTS_JSON).orEmpty()
                            val ackIds = mutableListOf<String>()
                            var totalApplied = 0
                            var appliedCount = 0
                            if (raw.isNotBlank()) {
                                val arr = JSONArray(raw)
                                for (i in 0 until arr.length()) {
                                    val obj = arr.optJSONObject(i) ?: continue
                                    val id = obj.optString("id")
                                    val delta = obj.optInt("delta", 0)
                                    val reason = obj.optString("reason", "QuestBlock Sync")
                                        .ifBlank { "QuestBlock Sync" }
                                    if (id.isNotBlank()) ackIds += id
                                    if (delta != 0 && !QuestBlockBridge.isEventApplied(appCtx, id)) {
                                        userRepository.applyExternalCoinDelta(delta, "QuestBlock: $reason")
                                        if (id.isNotBlank()) QuestBlockBridge.markEventsApplied(appCtx, listOf(id))
                                        totalApplied += delta
                                        appliedCount++
                                    }
                                }
                            }
                            val activeCount = questRepository.getAllQuestsAsList().count { !it.is_destroyed }
                            if (peerCoins >= 0) {
                                val summary = if (appliedCount > 0) {
                                    val sign = if (totalApplied >= 0) "+" else ""
                                    "Synced $appliedCount event(s) ($sign$totalApplied coins)"
                                } else {
                                    "Up to date"
                                }
                                QuestBlockBridge.recordPeerSnapshot(
                                    appCtx, peerCoins, peerXp, peerStreak, peerQuests, peerYielded, peerFocus, summary
                                )
                            }
                            val u = userRepository.userInfo
                            QuestBlockBridge.sendAck(
                                ctx = appCtx,
                                ackIds = ackIds,
                                coins = u.coins,
                                xp = u.xp,
                                streak = u.streak.currentStreak,
                                activeQuests = activeCount,
                                targetPackage = replyPkg,
                            )
                            QuestBlockBridge.flushOutbox(appCtx, u.coins, u.xp, u.streak.currentStreak, activeCount)
                        }
                    }

                    QuestBlockBridge.ACTION_COIN_DELTA -> {
                        if (QuestBlockBridge.isCoinSyncEnabled(appCtx)) {
                            val eventId = intent.getStringExtra(QuestBlockBridge.EXTRA_EVENT_ID).orEmpty()
                            val delta = intent.getIntExtra(QuestBlockBridge.EXTRA_DELTA, 0)
                            val reason = intent.getStringExtra(QuestBlockBridge.EXTRA_REASON)
                                ?.takeIf { it.isNotBlank() }
                                ?: "QuestBlock Sync"
                            if (delta != 0 && !QuestBlockBridge.isEventApplied(appCtx, eventId)) {
                                userRepository.applyExternalCoinDelta(delta, "QuestBlock: $reason")
                                if (eventId.isNotBlank()) QuestBlockBridge.markEventsApplied(appCtx, listOf(eventId))
                            }
                            val activeCount = questRepository.getAllQuestsAsList().count { !it.is_destroyed }
                            if (peerCoins >= 0) {
                                QuestBlockBridge.recordPeerSnapshot(
                                    appCtx, peerCoins, peerXp, peerStreak, peerQuests, peerYielded, peerFocus, "Coin delta synced"
                                )
                            }
                            val u = userRepository.userInfo
                            QuestBlockBridge.sendAck(
                                ctx = appCtx,
                                ackIds = if (eventId.isNotBlank()) listOf(eventId) else emptyList(),
                                coins = u.coins,
                                xp = u.xp,
                                streak = u.streak.currentStreak,
                                activeQuests = activeCount,
                                targetPackage = replyPkg,
                            )
                        }
                    }

                    QuestBlockBridge.ACTION_SYNC_ACK,
                    QuestBlockBridge.QB_ACTION_STATUS_REPLY -> {
                        val rawAck = intent.getStringExtra(QuestBlockBridge.EXTRA_ACK_IDS_JSON).orEmpty()
                        if (rawAck.isNotBlank()) {
                            val arr = JSONArray(rawAck)
                            val ids = List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
                            QuestBlockBridge.acknowledgeOutbox(appCtx, ids)
                        }
                        if (peerCoins >= 0) {
                            QuestBlockBridge.recordPeerSnapshot(
                                ctx = appCtx,
                                coins = peerCoins,
                                xp = peerXp,
                                streak = peerStreak,
                                activeQuests = peerQuests,
                                yielded = peerYielded,
                                focusActive = peerFocus,
                                summary = "Connected & synced",
                            )
                        }
                    }

                    QuestBlockBridge.ACTION_REQUEST_STATUS -> {
                        val activeCount = questRepository.getAllQuestsAsList().count { !it.is_destroyed }
                        if (peerCoins >= 0) {
                            QuestBlockBridge.recordPeerSnapshot(
                                appCtx, peerCoins, peerXp, peerStreak, peerQuests, peerYielded, peerFocus, "Handshake OK"
                            )
                        }
                        val u = userRepository.userInfo
                        QuestBlockBridge.sendAck(
                            ctx = appCtx,
                            ackIds = emptyList(),
                            coins = u.coins,
                            xp = u.xp,
                            streak = u.streak.currentStreak,
                            activeQuests = activeCount,
                            targetPackage = replyPkg,
                        )
                        QuestBlockBridge.flushOutbox(appCtx, u.coins, u.xp, u.streak.currentStreak, activeCount)
                    }

                    QuestBlockBridge.ACTION_BALANCE_RECONCILE -> {
                        if (QuestBlockBridge.isCoinSyncEnabled(appCtx)) {
                            val eventId = intent.getStringExtra(QuestBlockBridge.EXTRA_EVENT_ID).orEmpty()
                            val targetCoins = intent.getIntExtra(QuestBlockBridge.EXTRA_TARGET_COINS, -1)
                            val reason = intent.getStringExtra(QuestBlockBridge.EXTRA_REASON)
                                ?.takeIf { it.isNotBlank() }
                                ?: "Balance matched from QuestBlock"
                            if (targetCoins >= 0 && !QuestBlockBridge.isEventApplied(appCtx, eventId)) {
                                userRepository.reconcileExternalCoins(targetCoins, reason)
                                if (eventId.isNotBlank()) QuestBlockBridge.markEventsApplied(appCtx, listOf(eventId))
                            }
                            val activeCount = questRepository.getAllQuestsAsList().count { !it.is_destroyed }
                            val u = userRepository.userInfo
                            QuestBlockBridge.recordPeerSnapshot(
                                ctx = appCtx,
                                coins = if (peerCoins >= 0) peerCoins else u.coins,
                                xp = peerXp,
                                streak = peerStreak,
                                activeQuests = peerQuests,
                                yielded = peerYielded,
                                focusActive = peerFocus,
                                summary = "Balance matched (${u.coins} coins)",
                            )
                            QuestBlockBridge.sendAck(
                                ctx = appCtx,
                                ackIds = if (eventId.isNotBlank()) listOf(eventId) else emptyList(),
                                coins = u.coins,
                                xp = u.xp,
                                streak = u.streak.currentStreak,
                                activeQuests = activeCount,
                                targetPackage = replyPkg,
                            )
                        }
                    }

                    QuestBlockBridge.ACTION_QUEST_SYNC -> {
                        if (QuestBlockBridge.isQuestSyncEnabled(appCtx)) {
                            val eventId = intent.getStringExtra(QuestBlockBridge.EXTRA_EVENT_ID).orEmpty()
                            val rawQuests = intent.getStringExtra(QuestBlockBridge.EXTRA_QUESTS_JSON).orEmpty()
                            var imported = 0
                            if (rawQuests.isNotBlank() && !QuestBlockBridge.isEventApplied(appCtx, eventId)) {
                                val existingTitles = questRepository.getAllQuestsAsList()
                                    .filter { !it.is_destroyed }
                                    .map { it.title.trim().lowercase() }
                                    .toMutableSet()
                                val arr = JSONArray(rawQuests)
                                for (i in 0 until arr.length()) {
                                    val o = arr.optJSONObject(i) ?: continue
                                    val title = o.optString("title").trim()
                                    if (title.isBlank() || title.lowercase() in existingTitles) continue
                                    val notes = o.optString("notes", "")
                                    val category = o.optString("category", "Study").ifBlank { "Study" }
                                    val difficulty = o.optInt("difficulty", 1).coerceIn(1, 3)
                                    val isFocus = o.optBoolean("isTimerQuest", false) || o.optString("questType") == "focus"
                                    val durationMin = (o.optLong("timerDurationMs", 25 * 60 * 1000L) / 60_000L)
                                        .coerceIn(5L, 180L).toInt()
                                    val reward = when (difficulty) {
                                        3 -> 15
                                        2 -> 10
                                        else -> 5
                                    }
                                    val questJson = if (isFocus) {
                                        val cfg = FocusTimeConfig(
                                            initialTime = durationMin.toString(),
                                            finalTime = maxOf(1, durationMin / 60 + 1).toString(),
                                            incrementTime = "5",
                                            initialUnit = "m",
                                            finalUnit = "h",
                                            incrementUnit = "m",
                                        )
                                        json.encodeToString(
                                            DeepFocus(
                                                focusTimeConfig = cfg,
                                                nextFocusDurationInMillis = cfg.initialTimeInMs,
                                            )
                                        )
                                    } else {
                                        "{}"
                                    }
                                    questRepository.upsertQuest(
                                        CommonQuestInfo(
                                            title = title,
                                            reward = reward,
                                            integration_id = when (o.optString("questType", "").lowercase()) {
                                                "focus" -> BaseIntegrationId.DEEP_FOCUS
                                                "weekly" -> BaseIntegrationId.WEEKLY
                                                "challenge" -> BaseIntegrationId.CHALLENGE
                                                "routine" -> BaseIntegrationId.ROUTINE
                                                "onetime" -> BaseIntegrationId.ONE_TIME
                                                else -> if (isFocus) BaseIntegrationId.DEEP_FOCUS else BaseIntegrationId.DAILY
                                            },
                                            selected_days = DayOfWeek.entries.toSet(),
                                            instructions = notes,
                                            quest_json = questJson,
                                            category = category,
                                        )
                                    )
                                    existingTitles += title.lowercase()
                                    imported++
                                }
                                if (eventId.isNotBlank()) QuestBlockBridge.markEventsApplied(appCtx, listOf(eventId))
                            }
                            val activeCount = questRepository.getAllQuestsAsList().count { !it.is_destroyed }
                            if (peerCoins >= 0) {
                                QuestBlockBridge.recordPeerSnapshot(
                                    ctx = appCtx,
                                    coins = peerCoins,
                                    xp = peerXp,
                                    streak = peerStreak,
                                    activeQuests = peerQuests,
                                    yielded = peerYielded,
                                    focusActive = peerFocus,
                                    summary = if (imported > 0) "Imported $imported quest(s) from QuestBlock" else "Quests already up to date",
                                )
                            }
                            val u = userRepository.userInfo
                            QuestBlockBridge.sendAck(
                                ctx = appCtx,
                                ackIds = if (eventId.isNotBlank()) listOf(eventId) else emptyList(),
                                coins = u.coins,
                                xp = u.xp,
                                streak = u.streak.currentStreak,
                                activeQuests = activeCount,
                                targetPackage = replyPkg,
                            )
                        }
                    }

                    QuestBlockBridge.ACTION_RULES_SYNC -> {
                        val rawRules = intent.getStringExtra(QuestBlockBridge.EXTRA_RULES_JSON)
                        val parsed = UnifiedRuleProfile.fromJson(rawRules)
                        if (parsed != null) {
                            val applied = UnifiedRulesStore.applyRemote(appCtx, parsed)
                            if (peerCoins >= 0) {
                                QuestBlockBridge.recordPeerSnapshot(
                                    appCtx, peerCoins, peerXp, peerStreak, peerQuests, peerYielded, peerFocus,
                                    if (applied) "Rules synced (${parsed.tier.label})" else "Rules up to date",
                                )
                            }
                        }
                    }

                    QuestBlockBridge.ACTION_FOCUS_STATE -> {
                        val untilMs = intent.getLongExtra(QuestBlockBridge.EXTRA_FOCUS_UNTIL, 0L)
                        val title = intent.getStringExtra(QuestBlockBridge.EXTRA_FOCUS_TITLE).orEmpty()
                        val strict = intent.getBooleanExtra(QuestBlockBridge.EXTRA_FOCUS_STRICT, false)
                        QuestBlockBridge.recordPeerFocus(appCtx, untilMs, title)
                        UnifiedRulesStore.saveSharedFocus(appCtx, untilMs, title, strict)
                        if (peerCoins >= 0) {
                            val summary = if (untilMs > System.currentTimeMillis()) "Focus active: ${title.ifBlank { "Pomodoro" }}" else "Focus ended"
                            QuestBlockBridge.recordPeerSnapshot(appCtx, peerCoins, peerXp, peerStreak, peerQuests, peerYielded, untilMs > System.currentTimeMillis(), summary)
                        }
                    }

                    QuestBlockBridge.ACTION_COMPLETION_EVENT -> {
                        val qType = intent.getStringExtra(QuestBlockBridge.EXTRA_COMPLETION_TYPE).orEmpty()
                        val title = intent.getStringExtra(QuestBlockBridge.EXTRA_COMPLETION_TITLE).orEmpty()
                        if (qType.equals("routine", ignoreCase = true)) {
                            UnifiedRulesStore.markRoutineDoneDate(appCtx, getCurrentDate())
                        }
                        if (peerCoins >= 0) {
                            QuestBlockBridge.recordPeerSnapshot(
                                appCtx, peerCoins, peerXp, peerStreak, peerQuests, peerYielded, peerFocus,
                                "Completed on QuestBlock: ${title.ifBlank { qType }}",
                            )
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                pendingResult.finish()
            }
        }
    }
}
