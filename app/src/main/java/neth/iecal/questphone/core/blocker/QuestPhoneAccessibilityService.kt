package neth.iecal.questphone.core.blocker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import neth.iecal.questphone.core.rules.UnifiedRulesStore
import neth.iecal.questphone.core.sync.QuestBlockBridge

/**
 * Lightweight QuestBlock-grade AccessibilityService for QuestPhone.
 *
 * Automatically yields when QuestPhone is NOT the active default launcher and QuestBlock
 * is installed, so both apps never conflict.
 *
 * Enforces:
 * 1. YouTube Shorts & Instagram Reels Blocker (with daily count tracking)
 * 2. Browser Website Domain Blocker (reads Chrome/Brave/Edge/Firefox/Samsung/Via URL bar)
 * 3. YouTube Study Gate (allows study videos; blocks fun videos during lock window / fun limit)
 * 4. Strict Anti-Tamper (blocks Force Stop / Uninstall on QuestPhone in Android Settings)
 * 5. Hard Focus Escape Guard (blocks Notification Shade, Quick Settings, Recents, Power Menu)
 * 6. Auto-Bedtime Mode (taps Bedtime tile in Quick Settings once daily when Fun Limit hits)
 */
class QuestPhoneAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastShortsBackAt = 0L
    private var lastSiteBlockAt = 0L
    private var lastYtCheckAt = 0L
    private var lastGuardAt = 0L
    private var bedtimeBusy = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        if (pkg == packageName) return

        // Mutual auto-yield: if QuestPhone is NOT the default Home launcher and QuestBlock is installed, yield.
        if (QuestBlockBridge.shouldYieldToQuestBlock(this)) return

        val cfg = DistractionBlockerStore.load(this)
        val hardFocus = UnifiedRulesStore.isHardFocusActive(this)

        // 1. Hard Focus Escape Guard (Notification Shade, Quick Settings, Recents, Power Menu)
        if (hardFocus && cfg.focusEscapeGuard) {
            guardFocusEscape(pkg, event)
        }

        // 2. Strict Anti-Tamper (Settings force-stop / uninstall protection for QuestPhone)
        if ((cfg.antiTamper || hardFocus) && pkg == "com.android.settings") {
            guardSettingsTamper(hardFocus)
        }

        // 3. YouTube Shorts & Instagram Reels Blocker
        if (cfg.blockShortsReels && (pkg in YOUTUBE_PKGS || pkg in INSTAGRAM_PKGS)) {
            checkShortsAndReels(pkg, cfg)
        }

        // 4. Browser Website Blocker
        if (cfg.blockedSites.isNotEmpty() && pkg in BROWSERS) {
            checkBrowserWebsite(pkg)
        }

        // 5. YouTube Study Gate
        if (cfg.ytStudyGate && pkg in YOUTUBE_PKGS) {
            checkYouTubeStudyGate(cfg)
        }
    }

    private fun guardFocusEscape(pkg: String, event: AccessibilityEvent) {
        val now = SystemClock.uptimeMillis()
        if (now - lastGuardAt < 650L) return
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km?.isKeyguardLocked == true) return

        val cls = event.className?.toString().orEmpty().lowercase()
        val isSystemUiShade = pkg == "com.android.systemui" && (
            cls.contains("notification") ||
                cls.contains("quicksettings") ||
                cls.contains("status_bar") ||
                cls.contains("globalactions") ||
                cls.contains("recents")
            )
        if (isSystemUiShade) {
            lastGuardAt = now
            performGlobalAction(GLOBAL_ACTION_BACK)
            showToast("Locked during Hard Focus")
        }
    }

    private fun guardSettingsTamper(hardFocus: Boolean) {
        val now = SystemClock.uptimeMillis()
        if (now - lastGuardAt < 900L) return
        val root = rootInActiveWindow ?: return
        val sb = StringBuilder()
        collectText(root, sb, 0)
        val lower = sb.toString().lowercase()
        if (lower.contains("questphone") && (
                lower.contains("force stop") ||
                    lower.contains("uninstall") ||
                    lower.contains("accessibility") ||
                    lower.contains("disable")
                )
        ) {
            lastGuardAt = now
            performGlobalAction(GLOBAL_ACTION_HOME)
            showToast(if (hardFocus) "Hard Focus anti-tamper active" else "Anti-tamper protection is on")
        }
    }

    private fun checkShortsAndReels(pkg: String, cfg: DistractionBlockerStore.BlockerConfig) {
        val now = SystemClock.uptimeMillis()
        if (now - lastShortsBackAt < 1_200L) return
        val root = rootInActiveWindow ?: return
        val isIg = pkg in INSTAGRAM_PKGS
        val hit = if (isIg) {
            hasViewIdPart(root, IG_REELS_IDS, 0) || hasSelectedTabNamed(root, "reels", 0)
        } else {
            hasViewIdPart(root, YT_SHORTS_IDS, 0) || hasExactLabel(root, "remix", 0)
        }
        if (hit) {
            lastShortsBackAt = now
            DistractionBlockerStore.recordShortBlocked(this, isInstagramReels = isIg)
            performGlobalAction(GLOBAL_ACTION_BACK)
            showToast(if (isIg) "Instagram Reels blocked" else "YouTube Shorts blocked")
            if (cfg.autoBedtime && DistractionBlockerStore.isFunLimitReached(this)) {
                maybeTriggerBedtime()
            }
        }
    }

    private fun checkBrowserWebsite(pkg: String) {
        val now = SystemClock.uptimeMillis()
        if (now - lastSiteBlockAt < 1_200L) return
        val root = rootInActiveWindow ?: return
        val url = findBrowserUrl(root, pkg) ?: return
        val matched = DistractionBlockerStore.matchedSite(this, url) ?: return
        lastSiteBlockAt = now
        performGlobalAction(GLOBAL_ACTION_BACK)
        showToast("Blocked site: $matched")
    }

    private fun checkYouTubeStudyGate(cfg: DistractionBlockerStore.BlockerConfig) {
        val now = SystemClock.uptimeMillis()
        if (now - lastYtCheckAt < 2_500L) return
        lastYtCheckAt = now
        val shouldGate = DistractionBlockerStore.isFunLimitReached(this) ||
            DistractionBlockerStore.isInLockWindowNow(this) ||
            UnifiedRulesStore.isHardFocusActive(this)
        if (!shouldGate) return

        val root = rootInActiveWindow ?: return
        val sb = StringBuilder()
        collectText(root, sb, 0)
        val text = sb.toString().lowercase()
        // Only judge when a video player is active (indicated by Subscribe / Share / Comments controls)
        val isWatchScreen = text.contains("subscribe") || text.contains("comments") || text.contains("save")
        if (!isWatchScreen) return

        val isStudyVideo = STUDY_KEYWORDS.any { text.contains(it) }
        if (!isStudyVideo) {
            DistractionBlockerStore.pauseBackgroundMedia(this)
            performGlobalAction(GLOBAL_ACTION_BACK)
            showToast("YouTube Study Gate: Study videos only right now")
        }
    }

    fun maybeTriggerBedtime() {
        if (bedtimeBusy || DistractionBlockerStore.isBedtimeDoneToday(this)) return
        bedtimeBusy = true
        DistractionBlockerStore.markBedtimeDoneToday(this)
        performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
        mainHandler.postDelayed({
            runCatching {
                val root = rootInActiveWindow
                val hits = root?.findAccessibilityNodeInfosByText("Bedtime")
                hits?.firstOrNull()?.let { clickClickableParent(it) }
            }
            mainHandler.postDelayed({
                performGlobalAction(GLOBAL_ACTION_BACK)
                bedtimeBusy = false
            }, 500L)
        }, 700L)
    }

    private fun clickClickableParent(node: AccessibilityNodeInfo?): Boolean {
        var cur = node
        repeat(6) {
            if (cur == null) return false
            if (cur!!.isClickable) return cur!!.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            cur = cur!!.parent
        }
        return false
    }

    private fun findBrowserUrl(root: AccessibilityNodeInfo, pkg: String): String? {
        val ids = listOf(
            "$pkg:id/url_bar",
            "$pkg:id/mozac_browser_toolbar_url_view",
            "$pkg:id/location_bar_edit_text",
            "$pkg:id/addressbarEdit",
        )
        for (id in ids) {
            val found = root.findAccessibilityNodeInfosByViewId(id)
            val txt = found?.firstOrNull()?.text?.toString()?.trim()
            if (!txt.isNullOrBlank()) return txt
        }
        return scanForUrlText(root, 0)
    }

    private fun scanForUrlText(node: AccessibilityNodeInfo?, depth: Int): String? {
        if (node == null || depth > 8) return null
        val txt = node.text?.toString()?.trim().orEmpty()
        if (txt.contains(".") && !txt.contains(" ") && txt.length in 4..120) {
            return txt
        }
        for (i in 0 until node.childCount) {
            val hit = scanForUrlText(node.getChild(i), depth + 1)
            if (hit != null) return hit
        }
        return null
    }

    private fun hasViewIdPart(node: AccessibilityNodeInfo?, parts: List<String>, depth: Int): Boolean {
        if (node == null || depth > 12) return false
        val id = node.viewIdResourceName?.lowercase().orEmpty()
        if (id.isNotEmpty() && parts.any { id.contains(it) }) return true
        for (i in 0 until node.childCount) {
            if (hasViewIdPart(node.getChild(i), parts, depth + 1)) return true
        }
        return false
    }

    private fun hasSelectedTabNamed(node: AccessibilityNodeInfo?, name: String, depth: Int): Boolean {
        if (node == null || depth > 10) return false
        val label = (node.contentDescription ?: node.text)?.toString()?.lowercase().orEmpty()
        if (node.isSelected && label.contains(name)) return true
        for (i in 0 until node.childCount) {
            if (hasSelectedTabNamed(node.getChild(i), name, depth + 1)) return true
        }
        return false
    }

    private fun hasExactLabel(node: AccessibilityNodeInfo?, target: String, depth: Int): Boolean {
        if (node == null || depth > 10) return false
        val label = (node.contentDescription ?: node.text)?.toString()?.trim()?.lowercase().orEmpty()
        if (label == target) return true
        for (i in 0 until node.childCount) {
            if (hasExactLabel(node.getChild(i), target, depth + 1)) return true
        }
        return false
    }

    private fun collectText(node: AccessibilityNodeInfo?, out: StringBuilder, depth: Int) {
        if (node == null || depth > 10 || out.length > 2500) return
        node.text?.let { if (it.isNotBlank()) out.append(it).append(' ') }
        node.contentDescription?.let { if (it.isNotBlank()) out.append(it).append(' ') }
        for (i in 0 until node.childCount) {
            collectText(node.getChild(i), out, depth + 1)
        }
    }

    private fun showToast(msg: String) {
        mainHandler.post {
            runCatching { Toast.makeText(applicationContext, msg, Toast.LENGTH_SHORT).show() }
        }
    }

    companion object {
        @Volatile
        var instance: QuestPhoneAccessibilityService? = null

        fun isRunning(): Boolean = instance != null

        fun isEnabled(context: Context): Boolean {
            if (instance != null) return true
            val pkg = context.packageName
            val shortName = QuestPhoneAccessibilityService::class.java.simpleName
            val fullName = QuestPhoneAccessibilityService::class.java.name
            val enabledByManager = runCatching {
                val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
                am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                    ?.any { info ->
                        val si = info.resolveInfo?.serviceInfo
                        si != null && si.packageName == pkg &&
                            (si.name == fullName || si.name.endsWith(".$shortName"))
                    } == true
            }.getOrDefault(false)
            if (enabledByManager) return true

            val enabledBySettings = runCatching {
                val raw = Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ).orEmpty()
                raw.split(':').any { entry ->
                    entry.contains(pkg, ignoreCase = true) && entry.contains(shortName, ignoreCase = true)
                }
            }.getOrDefault(false)
            return enabledBySettings
        }

        fun openAccessibilitySettings(context: Context) {
            val component = ComponentName(context, QuestPhoneAccessibilityService::class.java).flattenToString()
            val targeted = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val args = Bundle().apply { putString(":settings:fragment_args_key", component) }
                putExtra(":settings:fragment_args_key", component)
                putExtra(":settings:show_fragment_args", args)
            }
            runCatching { context.startActivity(targeted) }.onFailure {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        }

        private val YOUTUBE_PKGS = setOf(
            "com.google.android.youtube",
            "app.revanced.android.youtube",
            "app.rvx.android.youtube",
        )
        private val INSTAGRAM_PKGS = setOf(
            "com.instagram.android",
            "com.instagram.lite",
        )
        private val BROWSERS = setOf(
            "com.android.chrome",
            "com.chrome.beta",
            "com.brave.browser",
            "com.microsoft.emmx",
            "org.mozilla.firefox",
            "com.opera.browser",
            "com.sec.android.app.sbrowser",
            "mark.via.gp",
            "com.duckduckgo.mobile.android",
        )
        private val YT_SHORTS_IDS = listOf("reel_recycler", "reel_player_page_container", "shorts_container")
        private val IG_REELS_IDS = listOf("clips_viewer_view_pager", "clips_video_container", "reel_viewer_root")
        private val STUDY_KEYWORDS = listOf(
            "lecture", "physics", "chemistry", "maths", "mathematics", "calculus", "organic",
            "jee", "neet", "ncert", "class 12", "class 11", "board exam", "revision", "one shot",
            "tutorial", "coding", "programming", "kotlin", "python", "algorithm", "course", "study",
            "pyq", "mock test", "syllabus", "derivation", "formula", "english grammar"
        )
    }
}
