package neth.iecal.questphone.core.focus

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.view.KeyEvent
import neth.iecal.questphone.core.rules.UnifiedRulesStore
import neth.iecal.questphone.core.services.AppBlockerServiceInfo
import neth.iecal.questphone.core.services.INTENT_ACTION_START_DEEP_FOCUS
import neth.iecal.questphone.core.services.INTENT_ACTION_STOP_DEEP_FOCUS
import neth.iecal.questphone.core.sync.QuestBlockBridge

/**
 * QuestBlock-grade Hard Focus Pomodoro controller for QuestPhone.
 *
 * Starting a Focus Quest or manual Hard Focus Pomodoro:
 * 1. Persists `focusUntil`, `focusTitle`, and `strict` in UnifiedRulesStore (survives force-kill/reboot).
 * 2. Stops background entertainment media playback immediately.
 * 3. Starts AppBlockerService Deep Focus lockdown with the study whitelist.
 * 4. Broadcasts ACTION_FOCUS_STATE to QuestBlock so both apps enforce the exact same session end time.
 */
object HardFocusController {

    fun startHardFocus(
        ctx: Context,
        durationMs: Long,
        title: String,
        exceptionApps: Set<String> = STUDY_WHITELIST,
        strictOverride: Boolean? = null,
    ) {
        val safeDuration = durationMs.coerceAtLeast(60_000L)
        val untilMs = System.currentTimeMillis() + safeDuration
        val rules = UnifiedRulesStore.load(ctx)
        val strict = strictOverride ?: rules.strictFocus

        UnifiedRulesStore.saveSharedFocus(ctx, untilMs, title.ifBlank { "Hard Focus Pomodoro" }, strict)
        stopMediaPlayback(ctx)

        val exceptions = ArrayList<String>(exceptionApps + STUDY_WHITELIST + ctx.packageName)
        AppBlockerServiceInfo.deepFocus.exceptionApps = exceptions.toHashSet()
        AppBlockerServiceInfo.deepFocus.duration = safeDuration
        AppBlockerServiceInfo.deepFocus.isRunning = true

        runCatching {
            val intent = Intent(INTENT_ACTION_START_DEEP_FOCUS).apply {
                setPackage(ctx.packageName)
                putStringArrayListExtra("exception", exceptions)
                putExtra("duration", safeDuration)
            }
            ctx.applicationContext.sendBroadcast(intent)
        }

        QuestBlockBridge.broadcastFocusState(ctx, untilMs, title.ifBlank { "Hard Focus Pomodoro" }, strict)
    }

    fun stopHardFocus(ctx: Context) {
        UnifiedRulesStore.saveSharedFocus(ctx, 0L, "", false)
        AppBlockerServiceInfo.deepFocus.isRunning = false
        AppBlockerServiceInfo.deepFocus.duration = 0L
        runCatching {
            val intent = Intent(INTENT_ACTION_STOP_DEEP_FOCUS).setPackage(ctx.packageName)
            ctx.applicationContext.sendBroadcast(intent)
        }
        QuestBlockBridge.broadcastFocusState(ctx, 0L, "", false)
    }

    fun stopMediaPlayback(ctx: Context) {
        runCatching {
            val am = ctx.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            val now = android.os.SystemClock.uptimeMillis()
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_STOP, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_STOP, 0))
        }
    }
}
