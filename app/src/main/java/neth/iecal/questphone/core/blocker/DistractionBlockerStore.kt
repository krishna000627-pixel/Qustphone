package neth.iecal.questphone.core.blocker

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone

/**
 * QuestBlock-grade Distraction Blocker configuration, daily usage counters,
 * Commitment Lock (tightening applies immediately; loosening waits until midnight),
 * Unlock Carry-Over, Website Blocker, Shorts/Reels Blocker, YouTube Study Gate,
 * Anti-Tamper, Focus Escape Guard, Media Auto-Pause, and Auto-Bedtime state.
 */
object DistractionBlockerStore {

    private const val PREFS = "qp_distraction_blocker"

    private const val KEY_FUN_LIMIT_MIN = "fun_limit_min"
    private const val KEY_PENDING_FUN_LIMIT_MIN = "pending_fun_limit_min"
    private const val KEY_PENDING_FUN_LIMIT_DAY = "pending_fun_limit_day"

    private const val KEY_EXAM_MODE = "exam_mode"
    private const val KEY_QUIET_ENABLED = "quiet_enabled"
    private const val KEY_QUIET_START = "quiet_start_hr"
    private const val KEY_QUIET_END = "quiet_end_hr"
    private const val KEY_STUDY_HOURS_ENABLED = "study_hours_enabled"
    private const val KEY_STUDY_START = "study_start_hr"
    private const val KEY_STUDY_END = "study_end_hr"

    private const val KEY_UNLOCK_CARRY_OVER = "unlock_carry_over"
    private const val KEY_PAUSE_MEDIA = "pause_media_at_limit"
    private const val KEY_BLOCK_SHORTS = "block_shorts_reels"
    private const val KEY_YT_STUDY_GATE = "yt_study_gate"
    private const val KEY_ANTI_TAMPER = "anti_tamper"
    private const val KEY_FOCUS_ESCAPE_GUARD = "focus_escape_guard"
    private const val KEY_AUTO_BEDTIME = "auto_bedtime"

    private const val KEY_BLOCKED_SITES = "blocked_sites"
    private const val KEY_APP_FREE_LIMITS = "app_free_limits_json"
    private const val KEY_APP_CATEGORIES = "app_categories_json"
    private const val KEY_AWAY_MAP = "unlock_away_map_json"

    private const val KEY_USAGE_DAY = "usage_day_num"
    private const val KEY_FUN_MS_TODAY = "fun_ms_today"
    private const val KEY_SHORTS_MS_TODAY = "shorts_ms_today"
    private const val KEY_YT_SHORTS_COUNT = "yt_shorts_count"
    private const val KEY_IG_REELS_COUNT = "ig_reels_count"
    private const val KEY_BEDTIME_DONE_DAY = "bedtime_done_day"

    const val EXAM_FUN_LIMIT_MIN = 30

    data class BlockerConfig(
        val funLimitMin: Int = 0,
        val pendingFunLimitMin: Int? = null,
        val examMode: Boolean = false,
        val quietEnabled: Boolean = false,
        val quietStartHour: Int = 22,
        val quietEndHour: Int = 7,
        val studyHoursEnabled: Boolean = false,
        val studyStartHour: Int = 8,
        val studyEndHour: Int = 16,
        val unlockCarryOver: Boolean = true,
        val pauseMediaAtLimit: Boolean = true,
        val blockShortsReels: Boolean = true,
        val ytStudyGate: Boolean = false,
        val antiTamper: Boolean = true,
        val focusEscapeGuard: Boolean = true,
        val autoBedtime: Boolean = false,
        val blockedSites: Set<String> = emptySet(),
    )

    private fun sp(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun dayNumber(now: Long = System.currentTimeMillis()): Long =
        (now + TimeZone.getDefault().getOffset(now)) / 86_400_000L

    private fun ensureToday(ctx: Context) {
        val prefs = sp(ctx)
        val today = dayNumber()
        val storedDay = prefs.getLong(KEY_USAGE_DAY, -1L)
        if (storedDay != today) {
            val edit = prefs.edit()
                .putLong(KEY_USAGE_DAY, today)
                .putLong(KEY_FUN_MS_TODAY, 0L)
                .putLong(KEY_SHORTS_MS_TODAY, 0L)
                .putInt(KEY_YT_SHORTS_COUNT, 0)
                .putInt(KEY_IG_REELS_COUNT, 0)
                .remove(KEY_AWAY_MAP)

            // Apply any pending Commitment Lock loosening at midnight
            val pendingDay = prefs.getLong(KEY_PENDING_FUN_LIMIT_DAY, -1L)
            if (pendingDay in 1L until today) {
                val pendingVal = prefs.getInt(KEY_PENDING_FUN_LIMIT_MIN, -1)
                if (pendingVal >= 0) {
                    edit.putInt(KEY_FUN_LIMIT_MIN, pendingVal)
                }
                edit.remove(KEY_PENDING_FUN_LIMIT_MIN).remove(KEY_PENDING_FUN_LIMIT_DAY)
            }
            edit.apply()
        }
    }

    fun load(ctx: Context): BlockerConfig {
        ensureToday(ctx)
        val p = sp(ctx)
        val pendingDay = p.getLong(KEY_PENDING_FUN_LIMIT_DAY, -1L)
        val pendingVal = if (pendingDay == dayNumber()) p.getInt(KEY_PENDING_FUN_LIMIT_MIN, -1).takeIf { it >= 0 } else null
        return BlockerConfig(
            funLimitMin = p.getInt(KEY_FUN_LIMIT_MIN, 0),
            pendingFunLimitMin = pendingVal,
            examMode = p.getBoolean(KEY_EXAM_MODE, false),
            quietEnabled = p.getBoolean(KEY_QUIET_ENABLED, false),
            quietStartHour = p.getInt(KEY_QUIET_START, 22),
            quietEndHour = p.getInt(KEY_QUIET_END, 7),
            studyHoursEnabled = p.getBoolean(KEY_STUDY_HOURS_ENABLED, false),
            studyStartHour = p.getInt(KEY_STUDY_START, 8),
            studyEndHour = p.getInt(KEY_STUDY_END, 16),
            unlockCarryOver = p.getBoolean(KEY_UNLOCK_CARRY_OVER, true),
            pauseMediaAtLimit = p.getBoolean(KEY_PAUSE_MEDIA, true),
            blockShortsReels = p.getBoolean(KEY_BLOCK_SHORTS, true),
            ytStudyGate = p.getBoolean(KEY_YT_STUDY_GATE, false),
            antiTamper = p.getBoolean(KEY_ANTI_TAMPER, true),
            focusEscapeGuard = p.getBoolean(KEY_FOCUS_ESCAPE_GUARD, true),
            autoBedtime = p.getBoolean(KEY_AUTO_BEDTIME, false),
            blockedSites = p.getStringSet(KEY_BLOCKED_SITES, emptySet())?.toSet() ?: emptySet(),
        )
    }

    /**
     * Commitment Lock: tightening the fun limit (lowering minutes, or turning it ON from 0)
     * applies immediately. Loosening (raising minutes, or turning it OFF to 0) is queued for midnight.
     */
    fun setFunLimitMin(ctx: Context, newMinutes: Int): Boolean {
        ensureToday(ctx)
        val p = sp(ctx)
        val current = p.getInt(KEY_FUN_LIMIT_MIN, 0)
        val clamped = newMinutes.coerceIn(0, 240)
        val isTightening = (current == 0 && clamped > 0) || (current > 0 && clamped in 1 until current)
        return if (isTightening || current == clamped) {
            p.edit()
                .putInt(KEY_FUN_LIMIT_MIN, clamped)
                .remove(KEY_PENDING_FUN_LIMIT_MIN)
                .remove(KEY_PENDING_FUN_LIMIT_DAY)
                .apply()
            true
        } else {
            p.edit()
                .putInt(KEY_PENDING_FUN_LIMIT_MIN, clamped)
                .putLong(KEY_PENDING_FUN_LIMIT_DAY, dayNumber())
                .apply()
            false // queued for midnight
        }
    }

    fun effectiveFunLimitMin(ctx: Context): Int {
        val c = load(ctx)
        return when {
            c.examMode && c.funLimitMin > 0 -> minOf(c.funLimitMin, EXAM_FUN_LIMIT_MIN)
            c.examMode -> EXAM_FUN_LIMIT_MIN
            else -> c.funLimitMin
        }
    }

    fun setExamMode(ctx: Context, enabled: Boolean) = sp(ctx).edit().putBoolean(KEY_EXAM_MODE, enabled).apply()
    fun setQuietHours(ctx: Context, enabled: Boolean, startHr: Int? = null, endHr: Int? = null) {
        val e = sp(ctx).edit().putBoolean(KEY_QUIET_ENABLED, enabled)
        if (startHr != null) e.putInt(KEY_QUIET_START, startHr.coerceIn(0, 23))
        if (endHr != null) e.putInt(KEY_QUIET_END, endHr.coerceIn(0, 23))
        e.apply()
    }
    fun setStudyHours(ctx: Context, enabled: Boolean, startHr: Int? = null, endHr: Int? = null) {
        val e = sp(ctx).edit().putBoolean(KEY_STUDY_HOURS_ENABLED, enabled)
        if (startHr != null) e.putInt(KEY_STUDY_START, startHr.coerceIn(0, 23))
        if (endHr != null) e.putInt(KEY_STUDY_END, endHr.coerceIn(0, 23))
        e.apply()
    }
    fun setUnlockCarryOver(ctx: Context, enabled: Boolean) = sp(ctx).edit().putBoolean(KEY_UNLOCK_CARRY_OVER, enabled).apply()
    fun setPauseMediaAtLimit(ctx: Context, enabled: Boolean) = sp(ctx).edit().putBoolean(KEY_PAUSE_MEDIA, enabled).apply()
    fun setBlockShortsReels(ctx: Context, enabled: Boolean) = sp(ctx).edit().putBoolean(KEY_BLOCK_SHORTS, enabled).apply()
    fun setYtStudyGate(ctx: Context, enabled: Boolean) = sp(ctx).edit().putBoolean(KEY_YT_STUDY_GATE, enabled).apply()
    fun setAntiTamper(ctx: Context, enabled: Boolean) = sp(ctx).edit().putBoolean(KEY_ANTI_TAMPER, enabled).apply()
    fun setFocusEscapeGuard(ctx: Context, enabled: Boolean) = sp(ctx).edit().putBoolean(KEY_FOCUS_ESCAPE_GUARD, enabled).apply()
    fun setAutoBedtime(ctx: Context, enabled: Boolean) = sp(ctx).edit().putBoolean(KEY_AUTO_BEDTIME, enabled).apply()

    // ── Website Blocker ──────────────────────────────────────────────────

    fun addBlockedSite(ctx: Context, rawDomain: String) {
        val clean = normalizeDomain(rawDomain)
        if (clean.isBlank()) return
        val next = load(ctx).blockedSites.toMutableSet().apply { add(clean) }
        sp(ctx).edit().putStringSet(KEY_BLOCKED_SITES, next).apply()
    }

    fun removeBlockedSite(ctx: Context, domain: String) {
        val next = load(ctx).blockedSites.toMutableSet().apply { remove(domain) }
        sp(ctx).edit().putStringSet(KEY_BLOCKED_SITES, next).apply()
    }

    fun normalizeDomain(raw: String): String =
        raw.trim().lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .substringBefore("/")
            .substringBefore("?")
            .trim()

    fun matchedSite(ctx: Context, urlOrText: String): String? {
        val sites = load(ctx).blockedSites
        if (sites.isEmpty()) return null
        val lower = urlOrText.trim().lowercase()
        return sites.firstOrNull { domain ->
            lower == domain || lower.contains("://$domain") || lower.contains(".$domain") || lower.startsWith("$domain/")
        }
    }

    // ── Lock Windows & Fun Limit Evaluation ──────────────────────────────

    fun isInLockWindowNow(ctx: Context): Boolean {
        val c = load(ctx)
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        if (c.examMode && hour in 8 until 20) return true
        if (c.quietEnabled && isHourInWindow(hour, c.quietStartHour, c.quietEndHour)) return true
        if (c.studyHoursEnabled && isHourInWindow(hour, c.studyStartHour, c.studyEndHour)) return true
        return false
    }

    private fun isHourInWindow(hour: Int, start: Int, end: Int): Boolean =
        if (start == end) false
        else if (start < end) hour in start until end
        else hour >= start || hour < end

    fun funMsToday(ctx: Context): Long {
        ensureToday(ctx)
        return sp(ctx).getLong(KEY_FUN_MS_TODAY, 0L)
    }

    fun addFunMs(ctx: Context, deltaMs: Long) {
        if (deltaMs <= 0L) return
        ensureToday(ctx)
        val p = sp(ctx)
        p.edit().putLong(KEY_FUN_MS_TODAY, p.getLong(KEY_FUN_MS_TODAY, 0L) + deltaMs).apply()
    }

    fun isFunLimitReached(ctx: Context): Boolean {
        val limitMin = effectiveFunLimitMin(ctx)
        if (limitMin <= 0) return false
        return funMsToday(ctx) >= limitMin * 60_000L
    }

    fun funMinutesUsedToday(ctx: Context): Int = (funMsToday(ctx) / 60_000L).toInt()

    // ── Shorts / Reels Stats ─────────────────────────────────────────────

    fun recordShortBlocked(ctx: Context, isInstagramReels: Boolean) {
        ensureToday(ctx)
        val p = sp(ctx)
        val key = if (isInstagramReels) KEY_IG_REELS_COUNT else KEY_YT_SHORTS_COUNT
        p.edit().putInt(key, p.getInt(key, 0) + 1).apply()
    }

    fun shortsBlockedToday(ctx: Context): Pair<Int, Int> {
        ensureToday(ctx)
        val p = sp(ctx)
        return p.getInt(KEY_YT_SHORTS_COUNT, 0) to p.getInt(KEY_IG_REELS_COUNT, 0)
    }

    // ── Per-App Free Allowance (minutes/day) & Categories ────────────────

    fun getAppFreeLimitMin(ctx: Context, pkg: String): Int {
        val raw = sp(ctx).getString(KEY_APP_FREE_LIMITS, null) ?: return 0
        return runCatching { JSONObject(raw).optInt(pkg, 0) }.getOrDefault(0)
    }

    fun setAppFreeLimitMin(ctx: Context, pkg: String, minutes: Int) {
        val raw = sp(ctx).getString(KEY_APP_FREE_LIMITS, null)
        val obj = runCatching { if (raw != null) JSONObject(raw) else JSONObject() }.getOrDefault(JSONObject())
        if (minutes <= 0) obj.remove(pkg) else obj.put(pkg, minutes.coerceIn(1, 180))
        sp(ctx).edit().putString(KEY_APP_FREE_LIMITS, obj.toString()).apply()
    }

    fun getAppCategory(ctx: Context, pkg: String): String {
        val raw = sp(ctx).getString(KEY_APP_CATEGORIES, null) ?: return "neutral"
        return runCatching { JSONObject(raw).optString(pkg, "neutral") }.getOrDefault("neutral")
    }

    fun setAppCategory(ctx: Context, pkg: String, category: String) {
        val raw = sp(ctx).getString(KEY_APP_CATEGORIES, null)
        val obj = runCatching { if (raw != null) JSONObject(raw) else JSONObject() }.getOrDefault(JSONObject())
        obj.put(pkg, category)
        sp(ctx).edit().putString(KEY_APP_CATEGORIES, obj.toString()).apply()
    }

    // ── Unlock Carry-Over ────────────────────────────────────────────────

    fun markAppLeft(ctx: Context, pkg: String, now: Long = System.currentTimeMillis()) {
        if (!load(ctx).unlockCarryOver) return
        ensureToday(ctx)
        val raw = sp(ctx).getString(KEY_AWAY_MAP, null)
        val obj = runCatching { if (raw != null) JSONObject(raw) else JSONObject() }.getOrDefault(JSONObject())
        obj.put(pkg, now)
        sp(ctx).edit().putString(KEY_AWAY_MAP, obj.toString()).apply()
    }

    fun consumeCarryOverExtensionMs(ctx: Context, pkg: String, expiryMs: Long, now: Long = System.currentTimeMillis()): Long {
        if (!load(ctx).unlockCarryOver) return 0L
        ensureToday(ctx)
        val raw = sp(ctx).getString(KEY_AWAY_MAP, null) ?: return 0L
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return 0L
        val awayAt = obj.optLong(pkg, 0L)
        if (awayAt <= 0L) return 0L
        obj.remove(pkg)
        sp(ctx).edit().putString(KEY_AWAY_MAP, obj.toString()).apply()
        if (expiryMs <= awayAt || dayNumber(awayAt) != dayNumber(now)) return 0L
        return (now - awayAt).coerceIn(0L, 4 * 60 * 60_000L)
    }

    // ── Bedtime & Media Auto-Pause ───────────────────────────────────────

    fun isBedtimeDoneToday(ctx: Context): Boolean = sp(ctx).getLong(KEY_BEDTIME_DONE_DAY, -1L) == dayNumber()
    fun markBedtimeDoneToday(ctx: Context) = sp(ctx).edit().putLong(KEY_BEDTIME_DONE_DAY, dayNumber()).apply()

    fun pauseBackgroundMedia(ctx: Context) {
        if (!load(ctx).pauseMediaAtLimit) return
        runCatching {
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .build()
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            }
        }
    }

    fun getAllAppFreeLimits(ctx: Context): Map<String, Int> {
        val raw = sp(ctx).getString(KEY_APP_FREE_LIMITS, null).orEmpty()
        val obj = runCatching { if (raw.isNotBlank()) JSONObject(raw) else JSONObject() }.getOrDefault(JSONObject())
        val map = mutableMapOf<String, Int>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.optInt(k, 0)
            if (v > 0) map[k] = v
        }
        return map
    }

    fun applySyncedLimits(
        ctx: Context,
        funLimitMin: Int,
        examMode: Boolean,
        quietEnabled: Boolean,
        quietStartHour: Int,
        quietEndHour: Int,
        studyHoursEnabled: Boolean,
        studyStartHour: Int,
        studyEndHour: Int,
        blockShortsReels: Boolean,
        pauseMediaAtLimit: Boolean,
        autoBedtime: Boolean,
        blockedSites: Set<String>,
    ) {
        val existingSites = load(ctx).blockedSites
        val mergedSites = (existingSites + blockedSites).map { normalizeDomain(it) }.filter { it.isNotBlank() }.toSet()
        sp(ctx).edit()
            .putInt(KEY_FUN_LIMIT_MIN, funLimitMin.coerceAtLeast(0))
            .putBoolean(KEY_EXAM_MODE, examMode)
            .putBoolean(KEY_QUIET_ENABLED, quietEnabled)
            .putInt(KEY_QUIET_START, quietStartHour.coerceIn(0, 23))
            .putInt(KEY_QUIET_END, quietEndHour.coerceIn(0, 23))
            .putBoolean(KEY_STUDY_HOURS_ENABLED, studyHoursEnabled)
            .putInt(KEY_STUDY_START, studyStartHour.coerceIn(0, 23))
            .putInt(KEY_STUDY_END, studyEndHour.coerceIn(0, 23))
            .putBoolean(KEY_BLOCK_SHORTS, blockShortsReels)
            .putBoolean(KEY_PAUSE_MEDIA, pauseMediaAtLimit)
            .putBoolean(KEY_AUTO_BEDTIME, autoBedtime)
            .putStringSet(KEY_BLOCKED_SITES, mergedSites)
            .apply()
    }

}
