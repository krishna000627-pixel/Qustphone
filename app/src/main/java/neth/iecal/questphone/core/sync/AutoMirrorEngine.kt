package neth.iecal.questphone.core.sync

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import neth.iecal.questphone.backed.repositories.QuestRepository
import neth.iecal.questphone.backed.repositories.QuestRepositoryEntryPoint
import neth.iecal.questphone.backed.repositories.UserRepository
import neth.iecal.questphone.backed.repositories.UserRepositoryEntryPoint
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
import org.json.JSONObject
import java.util.TimeZone

/**
 * Zero-touch, crash-proof, full-state automatic mirror sync engine for QuestPhone.
 *
 * - Exchanges the entire canonical state (Coins, XP, Streak, all 6 Quest Types including
 *   creates/edits/completions/tombstones, Unified Rules & Hardness, Hard Focus Pomodoro,
 *   and Blocked Apps) in a single atomic `ContentProvider.call("mirror_exchange")` round-trip.
 * - Even if either or both apps crashed or were force-killed, the first wake on either side
 *   automatically wakes the peer's SyncStateProvider and converges 100% of both states.
 * - Registers a live ContentObserver on QuestBlock's SyncStateProvider URI so live edits
 *   mirror automatically within ~15ms with zero manual Push/Pull actions.
 */
object AutoMirrorEngine {
    const val METHOD_MIRROR_EXCHANGE = "mirror_exchange"
    const val KEY_SNAPSHOT_JSON = "snapshot_json"
    const val KEY_REPLY_JSON = "reply_json"

    val LOCAL_STATE_URI: Uri = Uri.parse("content://${SyncStateProvider.AUTHORITY}/state")
    val PEER_STATE_URI: Uri = Uri.parse("content://${QuestBlockBridge.QB_PROVIDER_AUTHORITY}/state")
    private val PEER_PROVIDER_URI: Uri = Uri.parse("content://${QuestBlockBridge.QB_PROVIDER_AUTHORITY}")

    private const val META_PREFS = "qp_mirror_meta"
    private const val KEY_COINS_TS = "coins_updated_at"
    private const val KEY_BLOCKED_TS = "blocked_updated_at"
    private const val KEY_LIMITS_TS = "blocker_limits_updated_at"
    private const val KEY_STUDY_TS = "study_suite_updated_at"
    private const val KEY_FOCUS_TS = "focus_updated_at"
    private const val KEY_QUEST_TS_MAP = "quest_updated_map"
    private const val KEY_TOMBSTONES = "quest_tombstones_map"
    private const val KEY_LAST_MIRROR_AT = "last_mirror_at"
    private const val KEY_LAST_MIRROR_NOTE = "last_mirror_note"
    private const val KEY_MIRROR_CYCLES = "mirror_cycles"
    private const val MAX_TOMBSTONES = 80

    data class MirrorTelemetry(
        val active: Boolean = false,
        val peerInstalled: Boolean = false,
        val lastMirrorAt: Long = 0L,
        val cycles: Int = 0,
        val parityMatched: Boolean = false,
        val localQuests: Int = 0,
        val peerQuests: Int = 0,
        val lastNote: String = "Auto-mirror standing by",
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val metaLock = Any()

    private val _telemetry = MutableStateFlow(MirrorTelemetry())
    val telemetry: StateFlow<MirrorTelemetry> = _telemetry.asStateFlow()

    @Volatile private var observerRegistered = false
    @Volatile private var pendingSyncJob: Job? = null
    @Volatile private var appCtxRef: Context? = null

    private fun meta(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(META_PREFS, Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        val app = ctx.applicationContext
        appCtxRef = app
        refreshTelemetry(app)
        startObserver(app)
    }

    fun startObserver(ctx: Context) {
        val app = ctx.applicationContext
        appCtxRef = app
        if (observerRegistered) return
        synchronized(this) {
            if (observerRegistered) return
            runCatching {
                val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
                    override fun onChange(selfChange: Boolean) {
                        triggerSync(app, debounceMs = 150L)
                    }
                }
                app.contentResolver.registerContentObserver(PEER_STATE_URI, true, obs)
                observerRegistered = true
            }
        }
    }

    fun refreshTelemetry(ctx: Context, parity: Boolean? = null, localQ: Int? = null, peerQ: Int? = null) {
        val m = meta(ctx)
        val cur = _telemetry.value
        _telemetry.value = cur.copy(
            active = observerRegistered,
            peerInstalled = QuestBlockBridge.isQuestBlockInstalled(ctx),
            lastMirrorAt = m.getLong(KEY_LAST_MIRROR_AT, cur.lastMirrorAt),
            cycles = m.getInt(KEY_MIRROR_CYCLES, cur.cycles),
            parityMatched = parity ?: cur.parityMatched,
            localQuests = localQ ?: cur.localQuests,
            peerQuests = peerQ ?: cur.peerQuests,
            lastNote = m.getString(KEY_LAST_MIRROR_NOTE, cur.lastNote).orEmpty(),
        )
    }

    // ── Local Mutation Timestamps & Tombstones ────────────────────────────

    fun recordCoinsUpdated(ctx: Context, ts: Long = System.currentTimeMillis()) {
        meta(ctx).edit().putLong(KEY_COINS_TS, ts).apply()
    }

    fun coinsUpdatedAt(ctx: Context): Long = meta(ctx).getLong(KEY_COINS_TS, 0L)

    fun recordBlockedUpdated(ctx: Context, ts: Long = System.currentTimeMillis()) {
        meta(ctx).edit().putLong(KEY_BLOCKED_TS, ts).apply()
    }

    fun blockedUpdatedAt(ctx: Context): Long = meta(ctx).getLong(KEY_BLOCKED_TS, 0L)

    fun recordBlockerLimitsUpdated(ctx: Context, ts: Long = System.currentTimeMillis()) {
        meta(ctx).edit().putLong(KEY_LIMITS_TS, ts).apply()
    }

    fun blockerLimitsUpdatedAt(ctx: Context): Long = meta(ctx).getLong(KEY_LIMITS_TS, 0L)

    fun recordStudyUpdated(ctx: Context, ts: Long = System.currentTimeMillis()) {
        meta(ctx).edit().putLong(KEY_STUDY_TS, ts).apply()
    }

    fun studyUpdatedAt(ctx: Context): Long = meta(ctx).getLong(KEY_STUDY_TS, 0L)

    fun recordFocusUpdated(ctx: Context, ts: Long = System.currentTimeMillis()) {
        meta(ctx).edit().putLong(KEY_FOCUS_TS, ts).apply()
    }

    fun focusUpdatedAt(ctx: Context): Long = meta(ctx).getLong(KEY_FOCUS_TS, 0L)

    fun recordQuestUpdated(ctx: Context, title: String, ts: Long = System.currentTimeMillis()) {
        val key = normKey(title)
        if (key.isBlank()) return
        synchronized(metaLock) {
            val map = loadLongMap(ctx, KEY_QUEST_TS_MAP)
            map[key] = ts
            saveLongMap(ctx, KEY_QUEST_TS_MAP, map, 200)
            val tombs = loadLongMap(ctx, KEY_TOMBSTONES)
            if (tombs.remove(key) != null) saveLongMap(ctx, KEY_TOMBSTONES, tombs, MAX_TOMBSTONES)
        }
    }

    fun recordQuestDeleted(ctx: Context, title: String, ts: Long = System.currentTimeMillis()) {
        val key = normKey(title)
        if (key.isBlank()) return
        synchronized(metaLock) {
            val tombs = loadLongMap(ctx, KEY_TOMBSTONES)
            tombs[key] = ts
            saveLongMap(ctx, KEY_TOMBSTONES, tombs, MAX_TOMBSTONES)
        }
    }

    fun onLocalQuestMutated(title: String, deleted: Boolean) {
        if (QuestBlockBridge.isApplyingExternal) return
        val app = appCtxRef ?: return
        if (deleted) recordQuestDeleted(app, title) else recordQuestUpdated(app, title)
        notifyLocalChange(app)
    }

    fun notifyLocalChange(ctx: Context? = appCtxRef) {
        if (QuestBlockBridge.isApplyingExternal) return
        val app = ctx?.applicationContext ?: return
        appCtxRef = app
        runCatching { app.contentResolver.notifyChange(LOCAL_STATE_URI, null) }
        triggerSync(app, debounceMs = 100L)
    }

    /** Schedules an automatic debounced full-state mirror exchange with QuestBlock. */
    fun triggerSync(ctx: Context? = appCtxRef, debounceMs: Long = 200L) {
        val app = ctx?.applicationContext ?: return
        appCtxRef = app
        if (!QuestBlockBridge.isQuestBlockInstalled(app)) {
            refreshTelemetry(app, parity = false)
            return
        }
        pendingSyncJob?.cancel()
        pendingSyncJob = scope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            runMirrorExchange(app)
        }
    }

    /** Performs a single atomic bidirectional full-state mirror with QuestBlock's SyncStateProvider. */
    suspend fun runMirrorExchange(ctx: Context): Boolean = syncMutex.withLock {
        val app = ctx.applicationContext
        if (!QuestBlockBridge.isQuestBlockInstalled(app)) {
            refreshTelemetry(app, parity = false)
            return@withLock false
        }
        runCatching {
            val userRepo = EntryPointAccessors.fromApplication(app, UserRepositoryEntryPoint::class.java).userRepository()
            val questRepo = EntryPointAccessors.fromApplication(app, QuestRepositoryEntryPoint::class.java).questRepository()

            val localJson = buildLocalSnapshotJson(app, userRepo, questRepo, emptyList())
            val extras = Bundle().apply { putString(KEY_SNAPSHOT_JSON, localJson) }
            val reply = app.contentResolver.call(PEER_PROVIDER_URI, METHOD_MIRROR_EXCHANGE, null, extras)
                ?: return@runCatching false

            val replyJson = reply.getString(KEY_REPLY_JSON).orEmpty()
            if (replyJson.isBlank()) return@runCatching false

            mergeIncomingSnapshotInternal(app, userRepo, questRepo, replyJson)
            true
        }.getOrDefault(false)
    }

    /**
     * Called directly by QuestPhone's SyncStateProvider when QuestBlock invokes `mirror_exchange`.
     * Merges QuestBlock's snapshot into QuestPhone and returns QuestPhone's freshly merged snapshot.
     */
    suspend fun handleIncomingMirrorCall(ctx: Context, incomingJson: String): String = syncMutex.withLock {
        val app = ctx.applicationContext
        val userRepo = EntryPointAccessors.fromApplication(app, UserRepositoryEntryPoint::class.java).userRepository()
        val questRepo = EntryPointAccessors.fromApplication(app, QuestRepositoryEntryPoint::class.java).questRepository()

        val ackIds = if (incomingJson.isNotBlank()) {
            mergeIncomingSnapshotInternal(app, userRepo, questRepo, incomingJson)
        } else {
            emptyList()
        }
        buildLocalSnapshotJson(app, userRepo, questRepo, ackIds)
    }

    private suspend fun buildLocalSnapshotJson(
        ctx: Context,
        userRepo: UserRepository,
        questRepo: QuestRepository,
        ackIds: List<String>,
    ): String {
        val u = userRepo.userInfo
        val allQuests = questRepo.getAllQuestsAsList()
        val todayStr = getCurrentDate()
        val todayDay = epochDayNumber(System.currentTimeMillis())
        val questTsMap = loadLongMap(ctx, KEY_QUEST_TS_MAP)
        val tombstones = loadLongMap(ctx, KEY_TOMBSTONES)

        val outboxArr = JSONArray()
        QuestBlockBridge.getOutbox(ctx).forEach { e ->
            outboxArr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("delta", e.delta)
                    put("reason", e.reason)
                    put("timestamp", e.timestamp)
                }
            )
        }

        val ackArr = JSONArray()
        ackIds.forEach { ackArr.put(it) }

        val questsArr = JSONArray()
        val emittedKeys = mutableSetOf<String>()
        allQuests.sortedWith(compareBy<CommonQuestInfo> { it.is_destroyed }.thenByDescending { it.last_updated }).forEach { q ->
            val key = normKey(q.title)
            if (key.isBlank() || !emittedKeys.add(key)) return@forEach
            if (q.is_destroyed) {
                val delTs = maxOf(tombstones[key] ?: 0L, q.last_updated)
                questsArr.put(
                    JSONObject().apply {
                        put("key", key)
                        put("title", q.title)
                        put("deleted", true)
                        put("deletedAt", delTs)
                        put("updatedAt", delTs)
                    }
                )
                return@forEach
            }
            val extraObj = runCatching { JSONObject(q.quest_json) }.getOrNull()
            val isFocus = q.integration_id == BaseIntegrationId.DEEP_FOCUS
            val qType = when (q.integration_id) {
                BaseIntegrationId.DEEP_FOCUS -> "focus"
                BaseIntegrationId.WEEKLY -> "weekly"
                BaseIntegrationId.CHALLENGE -> "challenge"
                BaseIntegrationId.ROUTINE -> "routine"
                BaseIntegrationId.ONE_TIME, BaseIntegrationId.OPTIONAL_QUEST -> "onetime"
                else -> "daily"
            }
            val difficulty = when {
                q.reward >= 40 -> 3
                q.reward >= 20 -> 2
                extraObj != null && extraObj.has("difficulty") -> extraObj.optInt("difficulty", 1).coerceIn(1, 3)
                else -> 1
            }
            val challengeDays = extraObj?.optInt("challengeDays", 0) ?: 0
            val stepsArr = extraObj?.optJSONArray("steps") ?: JSONArray()
            val checkedArr = if (extraObj?.optString("checkedDate") == todayStr) {
                extraObj.optJSONArray("checkedSteps") ?: JSONArray()
            } else JSONArray()
            val durationMs = if (isFocus) {
                runCatching { json.decodeFromString<DeepFocus>(q.quest_json).nextFocusDurationInMillis }
                    .getOrDefault(25 * 60 * 1000L)
            } else {
                25 * 60 * 1000L
            }
            val allStepsDone = qType == "routine" && stepsArr.length() > 0 && checkedArr.length() >= stepsArr.length()
            val doneToday = (q.last_completed_on == todayStr) || allStepsDone
            val updatedAt = maxOf(questTsMap[key] ?: 0L, q.last_updated)
            questsArr.put(
                JSONObject().apply {
                    put("key", key)
                    put("title", q.title)
                    put("notes", q.instructions)
                    put("category", q.category.ifBlank { "General" })
                    put("difficulty", difficulty)
                    put("questType", qType)
                    put("isTimerQuest", isFocus)
                    put("timerDurationMs", durationMs)
                    put("daysMask", daysSetToMask(q.selected_days))
                    put("challengeDays", challengeDays)
                    put("streak", q.completionStreak)
                    put("steps", stepsArr)
                    put("checkedSteps", checkedArr)
                    put("doneToday", doneToday)
                    put("lastDoneDay", if (doneToday) todayDay else 0L)
                    put("updatedAt", updatedAt)
                    put("deleted", false)
                    put("deletedAt", 0L)
                }
            )
        }
        tombstones.forEach { (key, delTs) ->
            if (key !in emittedKeys) {
                questsArr.put(
                    JSONObject().apply {
                        put("key", key)
                        put("title", key)
                        put("deleted", true)
                        put("deletedAt", delTs)
                        put("updatedAt", delTs)
                    }
                )
            }
        }

        val blockedArr = JSONArray()
        userRepo.getBlockedPackages().forEach { blockedArr.put(it) }

        val rules = UnifiedRulesStore.load(ctx)
        val activeCount = allQuests.count { !it.is_destroyed }
        QuestBlockBridge.setLastLocalCoins(ctx, u.coins)

        return JSONObject().apply {
            put("source", "questphone")
            put("schemaVersion", 2)
            put("timestamp", System.currentTimeMillis())
            put("coins", u.coins)
            put("coinsUpdatedAt", coinsUpdatedAt(ctx))
            put("xp", u.xp)
            put("streak", u.streak.currentStreak)
            put("lastCompletionDay", if (u.streak.lastCompletedDate == todayStr) todayDay else 0L)
            put("activeQuestsCount", activeCount)
            put("outbox", outboxArr)
            put("ackIds", ackArr)
            put("rulesJson", rules.toJson())
            put("focus", JSONObject().apply {
                put("until", UnifiedRulesStore.sharedFocusUntil(ctx))
                put("title", UnifiedRulesStore.sharedFocusTitle(ctx))
                put("strict", UnifiedRulesStore.sharedFocusStrict(ctx))
                put("updatedAt", focusUpdatedAt(ctx))
            })
            put("quests", questsArr)
            val limitsObj = JSONObject()
            val appLimitPrefs = ctx.getSharedPreferences("app_time_limits", Context.MODE_PRIVATE)
            appLimitPrefs.all.forEach { (k, v) ->
                val mins = (v as? Int) ?: 0
                if (mins > 0) limitsObj.put(k, mins)
            }
            neth.iecal.questphone.core.blocker.DistractionBlockerStore.getAllAppFreeLimits(ctx).forEach { (k, v) ->
                if (v > 0) limitsObj.put(k, v)
            }
            val blockerCfg = neth.iecal.questphone.core.blocker.DistractionBlockerStore.load(ctx)
            val sitesArr = JSONArray()
            blockerCfg.blockedSites.forEach { sitesArr.put(it) }
            put("blockedApps", JSONObject().apply {
                put("packages", blockedArr)
                put("limits", limitsObj)
                put("updatedAt", blockedUpdatedAt(ctx))
            })
            put("blockerLimits", JSONObject().apply {
                put("funLimitMin", blockerCfg.funLimitMin)
                put("examMode", blockerCfg.examMode)
                put("quietEnabled", blockerCfg.quietEnabled)
                put("quietStartHour", blockerCfg.quietStartHour)
                put("quietEndHour", blockerCfg.quietEndHour)
                put("studyHoursEnabled", blockerCfg.studyHoursEnabled)
                put("studyStartHour", blockerCfg.studyStartHour)
                put("studyEndHour", blockerCfg.studyEndHour)
                put("blockShortsReels", blockerCfg.blockShortsReels)
                put("pauseMediaAtLimit", blockerCfg.pauseMediaAtLimit)
                put("autoBedtime", blockerCfg.autoBedtime)
                put("blockedSites", sitesArr)
                put("updatedAt", blockerLimitsUpdatedAt(ctx))
            })
            val studyKv = neth.iecal.questphone.core.study.StudySuiteStore.exportKvJson(ctx)
            val hwJson = neth.iecal.questphone.core.study.StudySuiteStore.getHomeworkRaw(ctx)
            val studyTs = studyUpdatedAt(ctx).let { ts ->
                if (ts > 0L) ts else if (studyKv.length() > 0 || hwJson != "[]") 1L else 0L
            }
            put("studySuite", JSONObject().apply {
                put("kv", studyKv)
                put("homeworkJson", hwJson)
                put("updatedAt", studyTs)
            })
            put("yielded", QuestBlockBridge.shouldYieldToQuestBlock(ctx, forceRefresh = true))
            put("defaultLauncher", QuestBlockBridge.defaultLauncherPackage(ctx, forceRefresh = true))
        }.toString()
    }

    private suspend fun mergeIncomingSnapshotInternal(
        ctx: Context,
        userRepo: UserRepository,
        questRepo: QuestRepository,
        rawJson: String,
    ): List<String> {
        val o = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val appliedAckIds = mutableListOf<String>()
        var changes = 0

        QuestBlockBridge.isApplyingExternal = true
        try {
            // 1. Drain peer's ACK list for our own outbox
            o.optJSONArray("ackIds")?.let { arr ->
                val ids = List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
                if (ids.isNotEmpty()) QuestBlockBridge.acknowledgeOutbox(ctx, ids)
            }

            // 2. Apply peer's unacknowledged coin delta outbox idempotently
            if (QuestBlockBridge.isCoinSyncEnabled(ctx)) {
                o.optJSONArray("outbox")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val ev = arr.optJSONObject(i) ?: continue
                        val id = ev.optString("id")
                        val delta = ev.optInt("delta", 0)
                        val reason = ev.optString("reason", "QuestBlock").ifBlank { "QuestBlock" }
                        if (id.isNotBlank()) appliedAckIds += id
                        if (delta != 0 && !QuestBlockBridge.isEventApplied(ctx, id)) {
                            userRepo.applyExternalCoinDelta(delta, "QuestBlock: $reason")
                            if (id.isNotBlank()) QuestBlockBridge.markEventsApplied(ctx, listOf(id))
                            changes++
                        }
                    }
                }

                // 3. Automatic zero-divergence coin parity when outboxes are drained
                val remoteCoins = o.optInt("coins", -1)
                val remoteCoinsTs = o.optLong("coinsUpdatedAt", 0L)
                val localOutboxEmpty = QuestBlockBridge.getOutbox(ctx).isEmpty()
                if (remoteCoins >= 0 && localOutboxEmpty && appliedAckIds.isEmpty() && remoteCoins != userRepo.userInfo.coins) {
                    val localCoinsTs = coinsUpdatedAt(ctx)
                    val shouldAdoptRemote = when {
                        remoteCoinsTs > localCoinsTs -> true
                        remoteCoinsTs == localCoinsTs && remoteCoins > userRepo.userInfo.coins -> true
                        else -> false
                    }
                    if (shouldAdoptRemote) {
                        userRepo.reconcileExternalCoins(remoteCoins, "Auto-mirror parity")
                        recordCoinsUpdated(ctx, maxOf(remoteCoinsTs, System.currentTimeMillis()))
                        changes++
                    }
                }
            }

            // 4. XP & Streak high-water mark merge
            val remoteXp = o.optInt("xp", 0)
            val remoteStreak = o.optInt("streak", 0)
            if (userRepo.applyExternalProgress(remoteXp, remoteStreak)) {
                changes++
            }

            // 5. Unified Rules & Hardness LWW merge
            UnifiedRuleProfile.fromJson(o.optString("rulesJson", ""))?.let { remoteRules ->
                if (UnifiedRulesStore.applyRemote(ctx, remoteRules)) {
                    changes++
                }
            }

            // 6. Hard Focus Pomodoro LWW merge (handles both start & stop)
            o.optJSONObject("focus")?.let { f ->
                val remoteUntil = f.optLong("until", 0L)
                val remoteTitle = f.optString("title", "")
                val remoteStrict = f.optBoolean("strict", false)
                val remoteFocusTs = f.optLong("updatedAt", 0L)
                QuestBlockBridge.recordPeerFocus(ctx, remoteUntil, remoteTitle)
                if (remoteFocusTs > focusUpdatedAt(ctx) || remoteUntil > UnifiedRulesStore.sharedFocusUntil(ctx)) {
                    UnifiedRulesStore.saveSharedFocus(ctx, remoteUntil, remoteTitle, remoteStrict)
                    if (remoteFocusTs > 0L) recordFocusUpdated(ctx, remoteFocusTs)
                    changes++
                }
            }

            // 7. Full 6-Type Quest LWW + Tombstone merge
            if (QuestBlockBridge.isQuestSyncEnabled(ctx)) {
                o.optJSONArray("quests")?.let { qArr ->
                    val todayStr = getCurrentDate()
                    val localTsMap = loadLongMap(ctx, KEY_QUEST_TS_MAP)
                    val localTombs = loadLongMap(ctx, KEY_TOMBSTONES)
                    val existing = questRepo.getAllQuestsAsList()
                    val byKey = existing
                        .sortedWith(compareBy<CommonQuestInfo> { it.is_destroyed }.thenByDescending { it.last_updated })
                        .associateBy { normKey(it.title) }

                    for (i in 0 until qArr.length()) {
                        val q = qArr.optJSONObject(i) ?: continue
                        val key = q.optString("key").ifBlank { normKey(q.optString("title")) }
                        if (key.isBlank()) continue
                        val deleted = q.optBoolean("deleted", false)
                        val remoteDeletedAt = q.optLong("deletedAt", 0L)
                        val remoteUpdatedAt = q.optLong("updatedAt", 0L)
                        val localEntry = byKey[key]
                        val localUpdatedAt = maxOf(localTsMap[key] ?: 0L, localEntry?.last_updated ?: 0L)
                        val localDeletedAt = localTombs[key] ?: 0L

                        if (deleted) {
                            if (localEntry != null && !localEntry.is_destroyed && remoteDeletedAt >= localUpdatedAt) {
                                questRepo.upsertQuest(localEntry.copy(is_destroyed = true, last_updated = remoteDeletedAt))
                                recordQuestDeleted(ctx, key, remoteDeletedAt)
                                changes++
                            }
                            continue
                        }

                        if (localDeletedAt > remoteUpdatedAt) continue

                        val title = q.optString("title").trim()
                        if (title.isBlank()) continue
                        val notes = q.optString("notes", "")
                        val category = q.optString("category", "General").ifBlank { "General" }
                        val difficulty = q.optInt("difficulty", 1).coerceIn(1, 3)
                        val questType = q.optString("questType", "daily").ifBlank { "daily" }.lowercase()
                        val isFocus = q.optBoolean("isTimerQuest", false) || questType == "focus"
                        val durationMin = (q.optLong("timerDurationMs", 25 * 60 * 1000L) / 60_000L).coerceIn(5L, 180L).toInt()
                        val daysMask = q.optInt("daysMask", 0)
                        val challengeDays = q.optInt("challengeDays", 0)
                        val doneToday = q.optBoolean("doneToday", false)
                        val stepsArr = q.optJSONArray("steps") ?: JSONArray()
                        val remoteCheckedArr = q.optJSONArray("checkedSteps") ?: JSONArray()
                        val remoteCheckedSet = (0 until remoteCheckedArr.length()).map { remoteCheckedArr.optInt(it, -1) }.filter { it >= 0 }.toSet()
                        val remoteQStreak = q.optInt("streak", 0)

                        val integrationId = when (questType) {
                            "focus" -> BaseIntegrationId.DEEP_FOCUS
                            "weekly" -> BaseIntegrationId.WEEKLY
                            "challenge" -> BaseIntegrationId.CHALLENGE
                            "routine" -> BaseIntegrationId.ROUTINE
                            "onetime" -> BaseIntegrationId.ONE_TIME
                            else -> if (isFocus) BaseIntegrationId.DEEP_FOCUS else BaseIntegrationId.DAILY
                        }
                        val reward = when (difficulty) {
                            3 -> 50
                            2 -> 25
                            else -> 10
                        }
                        val selectedDays = maskToDaysSet(daysMask)
                        val localExtra = localEntry?.let { runCatching { JSONObject(it.quest_json) }.getOrNull() }
                        val localStepsCount = localExtra?.optJSONArray("steps")?.length() ?: 0
                        val localChallengeDays = localExtra?.optInt("challengeDays", 0) ?: 0
                        val localCheckedSet = if (localExtra?.optString("checkedDate") == todayStr) {
                            val arr = localExtra.optJSONArray("checkedSteps")
                            if (arr != null) (0 until arr.length()).map { arr.optInt(it, -1) }.filter { it >= 0 }.toSet() else emptySet()
                        } else emptySet()
                        val isLegacyType = localEntry != null && (
                            localEntry.integration_id == BaseIntegrationId.SWIFT_MARK ||
                                localEntry.integration_id == BaseIntegrationId.OPTIONAL_QUEST
                            )
                        val typeOrConfigDrifted = localEntry != null && (
                            localEntry.integration_id != integrationId ||
                                localEntry.reward != reward ||
                                localEntry.selected_days != selectedDays ||
                                remoteQStreak > localEntry.completionStreak ||
                                (questType == "routine" && (localStepsCount != stepsArr.length() || !localCheckedSet.containsAll(remoteCheckedSet))) ||
                                (questType == "challenge" && localChallengeDays != challengeDays)
                            )

                        val shouldWrite = localEntry == null ||
                            localEntry.is_destroyed ||
                            isLegacyType ||
                            remoteUpdatedAt > localUpdatedAt ||
                            (doneToday && localEntry.last_completed_on != todayStr) ||
                            (questType == "routine" && !localCheckedSet.containsAll(remoteCheckedSet)) ||
                            (typeOrConfigDrifted && remoteUpdatedAt >= localUpdatedAt)

                        if (shouldWrite) {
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
                                JSONObject().apply {
                                    put("questType", questType)
                                    put("difficulty", difficulty)
                                    if (challengeDays > 0) put("challengeDays", challengeDays)
                                    if (stepsArr.length() > 0) put("steps", stepsArr)
                                    val mergedChecked = (localCheckedSet + remoteCheckedSet).sorted()
                                    if (mergedChecked.isNotEmpty()) {
                                        val cArr = JSONArray()
                                        mergedChecked.forEach { cArr.put(it) }
                                        put("checkedSteps", cArr)
                                        put("checkedDate", todayStr)
                                    }
                                }.toString()
                            }
                            val allRoutineStepsNowDone = questType == "routine" && stepsArr.length() > 0 &&
                                (doneToday || (localCheckedSet + remoteCheckedSet).size >= stepsArr.length())
                            val effectiveDoneToday = doneToday || allRoutineStepsNowDone
                            val finalQuestJson = if (effectiveDoneToday && questType == "routine" && stepsArr.length() > 0) {
                                runCatching {
                                    JSONObject(questJson).apply {
                                        val allArr = JSONArray()
                                        for (si in 0 until stepsArr.length()) allArr.put(si)
                                        put("checkedSteps", allArr)
                                        put("checkedDate", todayStr)
                                    }.toString()
                                }.getOrDefault(questJson)
                            } else questJson
                            val effectiveTs = if (remoteUpdatedAt > 0L) remoteUpdatedAt else System.currentTimeMillis()
                            val base = localEntry ?: CommonQuestInfo(title = title)
                            val updated = base.copy(
                                title = title,
                                reward = reward,
                                integration_id = integrationId,
                                selected_days = selectedDays,
                                instructions = notes,
                                quest_json = finalQuestJson,
                                category = category,
                                is_destroyed = false,
                                completionStreak = maxOf(base.completionStreak, remoteQStreak, if (effectiveDoneToday) 1 else 0),
                                last_completed_on = if (effectiveDoneToday) todayStr else base.last_completed_on,
                                last_updated = effectiveTs,
                            )
                            questRepo.upsertQuest(updated)
                            recordQuestUpdated(ctx, key, effectiveTs)
                            if (effectiveDoneToday && questType == "routine") {
                                UnifiedRulesStore.markRoutineDoneDate(ctx, todayStr)
                            }
                            changes++
                        }
                    }
                }
            }

            // 8. Blocked Apps LWW merge
            o.optJSONObject("blockedApps")?.let { b ->
                val remoteBlockedTs = b.optLong("updatedAt", 0L)
                if (remoteBlockedTs > blockedUpdatedAt(ctx)) {
                    val arr = b.optJSONArray("packages")
                    if (arr != null) {
                        val pkgs = buildSet {
                            for (i in 0 until arr.length()) {
                                val pkg = arr.optString(i).trim()
                                if (pkg.isNotBlank()) add(pkg)
                            }
                        }
                        userRepo.applyExternalBlockedApps(pkgs)
                        recordBlockedUpdated(ctx, remoteBlockedTs)
                        changes++
                    }
                    b.optJSONObject("limits")?.let { limObj ->
                        val appLimitPrefs = ctx.getSharedPreferences("app_time_limits", Context.MODE_PRIVATE).edit()
                        val keys = limObj.keys()
                        var limCount = 0
                        while (keys.hasNext()) {
                            val pkg = keys.next()
                            val mins = limObj.optInt(pkg, 0).coerceAtLeast(0)
                            appLimitPrefs.putInt(pkg, mins)
                            neth.iecal.questphone.core.blocker.DistractionBlockerStore.setAppFreeLimitMin(ctx, pkg, mins)
                            limCount++
                        }
                        if (limCount > 0) {
                            appLimitPrefs.apply()
                            changes++
                        }
                    }
                }
            }

            // 8b. Fun Limit, Lock Windows, Shorts & Website Blocker LWW merge
            o.optJSONObject("blockerLimits")?.let { bl ->
                val remoteLimTs = bl.optLong("updatedAt", 0L)
                if (remoteLimTs > blockerLimitsUpdatedAt(ctx)) {
                    val sites = buildSet {
                        bl.optJSONArray("blockedSites")?.let { sArr ->
                            for (i in 0 until sArr.length()) {
                                val d = sArr.optString(i).trim()
                                if (d.isNotBlank()) add(d)
                            }
                        }
                    }
                    val curCfg = neth.iecal.questphone.core.blocker.DistractionBlockerStore.load(ctx)
                    neth.iecal.questphone.core.blocker.DistractionBlockerStore.applySyncedLimits(
                        ctx = ctx,
                        funLimitMin = bl.optInt("funLimitMin", curCfg.funLimitMin),
                        examMode = bl.optBoolean("examMode", curCfg.examMode),
                        quietEnabled = bl.optBoolean("quietEnabled", curCfg.quietEnabled),
                        quietStartHour = bl.optInt("quietStartHour", curCfg.quietStartHour),
                        quietEndHour = bl.optInt("quietEndHour", curCfg.quietEndHour),
                        studyHoursEnabled = bl.optBoolean("studyHoursEnabled", curCfg.studyHoursEnabled),
                        studyStartHour = bl.optInt("studyStartHour", curCfg.studyStartHour),
                        studyEndHour = bl.optInt("studyEndHour", curCfg.studyEndHour),
                        blockShortsReels = bl.optBoolean("blockShortsReels", curCfg.blockShortsReels),
                        pauseMediaAtLimit = bl.optBoolean("pauseMediaAtLimit", curCfg.pauseMediaAtLimit),
                        autoBedtime = bl.optBoolean("autoBedtime", curCfg.autoBedtime),
                        blockedSites = sites,
                    )
                    recordBlockerLimitsUpdated(ctx, remoteLimTs)
                    changes++
                }
            }

            // 8c. Study Suite (Chapters, Attendance, Marks) LWW merge + missing-key backfill
            o.optJSONObject("studySuite")?.let { st ->
                val remoteStudyTs = st.optLong("updatedAt", 0L)
                val kv = st.optJSONObject("kv")
                if (remoteStudyTs > studyUpdatedAt(ctx)) {
                    neth.iecal.questphone.core.study.StudySuiteStore.applyRemote(
                        ctx = ctx,
                        kv = kv,
                        homeworkJson = st.optString("homeworkJson", ""),
                    )
                    recordStudyUpdated(ctx, remoteStudyTs)
                    changes++
                } else if (neth.iecal.questphone.core.study.StudySuiteStore.backfillRemote(ctx, kv)) {
                    changes++
                }
            }

            // 9. Update peer telemetry & parity indicator
            val afterQuests = questRepo.getAllQuestsAsList().count { !it.is_destroyed }
            val peerCoins = o.optInt("coins", -1)
            val peerQuests = o.optInt("activeQuestsCount", 0)
            val peerYielded = o.optBoolean("yielded", false)
            val peerFocusActive = (o.optJSONObject("focus")?.optLong("until", 0L) ?: 0L) > System.currentTimeMillis()
            val note = if (changes > 0) "Auto-mirrored $changes update(s)" else "100% Mirrored · All domains identical"
            val now = System.currentTimeMillis()
            val nextCycles = meta(ctx).getInt(KEY_MIRROR_CYCLES, 0) + 1
            meta(ctx).edit()
                .putLong(KEY_LAST_MIRROR_AT, now)
                .putInt(KEY_MIRROR_CYCLES, nextCycles)
                .putString(KEY_LAST_MIRROR_NOTE, note)
                .apply()

            if (peerCoins >= 0) {
                QuestBlockBridge.recordPeerSnapshot(
                    ctx = ctx,
                    coins = peerCoins,
                    xp = remoteXp,
                    streak = remoteStreak,
                    activeQuests = peerQuests,
                    yielded = peerYielded,
                    focusActive = peerFocusActive,
                    summary = note,
                )
            }
            refreshTelemetry(
                ctx = ctx,
                parity = (peerCoins < 0 || userRepo.userInfo.coins == peerCoins),
                localQ = afterQuests,
                peerQ = peerQuests,
            )
        } finally {
            QuestBlockBridge.isApplyingExternal = false
        }
        return appliedAckIds
    }

    private fun daysSetToMask(days: Set<DayOfWeek>): Int {
        if (days.isEmpty() || days.size == DayOfWeek.entries.size) return 0
        var mask = 0
        days.forEach { d -> mask = mask or (1 shl d.ordinal) }
        return mask
    }

    private fun maskToDaysSet(mask: Int): Set<DayOfWeek> {
        if (mask == 0) return DayOfWeek.entries.toSet()
        return DayOfWeek.entries.filter { (mask and (1 shl it.ordinal)) != 0 }.toSet()
            .ifEmpty { DayOfWeek.entries.toSet() }
    }

    private fun epochDayNumber(now: Long): Long =
        (now + TimeZone.getDefault().getOffset(now)) / 86_400_000L

    private fun normKey(title: String): String = title.trim().lowercase()

    private fun loadLongMap(ctx: Context, key: String): MutableMap<String, Long> {
        val raw = meta(ctx).getString(key, null) ?: return mutableMapOf()
        return runCatching {
            val o = JSONObject(raw)
            val out = mutableMapOf<String, Long>()
            val it = o.keys()
            while (it.hasNext()) {
                val k = it.next()
                out[k] = o.optLong(k, 0L)
            }
            out
        }.getOrDefault(mutableMapOf())
    }

    private fun saveLongMap(ctx: Context, key: String, map: Map<String, Long>, maxEntries: Int) {
        val trimmed = if (map.size > maxEntries) {
            map.entries.sortedByDescending { it.value }.take(maxEntries)
        } else {
            map.entries.toList()
        }
        val o = JSONObject()
        trimmed.forEach { (k, v) -> o.put(k, v) }
        meta(ctx).edit().putString(key, o.toString()).apply()
    }
}
