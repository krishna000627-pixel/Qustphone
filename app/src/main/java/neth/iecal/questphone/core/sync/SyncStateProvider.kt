package neth.iecal.questphone.core.sync

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import neth.iecal.questphone.core.rules.UnifiedRulesStore
import org.json.JSONArray
import org.json.JSONObject

/**
 * Force-kill-proof sync ContentProvider for QuestPhone.
 *
 * Exposes `content://neth.iecal.questphone.syncprovider` so QuestBlock can pull
 * QuestPhone's authoritative snapshot (coins, pending outbox, unified rules,
 * active Hard Focus Pomodoro, and yield state) even if broadcasts were missed
 * during a force-stop or reboot.
 */
class SyncStateProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = "neth.iecal.questphone.syncprovider"
        const val METHOD_GET_STATE = "get_state"
        const val METHOD_ACK_EVENTS = "ack_events"
        const val KEY_STATE_JSON = "state_json"
        const val KEY_ACK_IDS_JSON = "ack_ids_json"
    }

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context?.applicationContext ?: return null
        return when (method) {
            METHOD_GET_STATE -> {
                val outbox = QuestBlockBridge.getOutbox(ctx)
                val outArr = JSONArray()
                outbox.forEach { e ->
                    outArr.put(
                        JSONObject().apply {
                            put("id", e.id)
                            put("delta", e.delta)
                            put("reason", e.reason)
                            put("timestamp", e.timestamp)
                        }
                    )
                }
                val rules = UnifiedRulesStore.load(ctx)
                val state = JSONObject().apply {
                    put("source", "questphone")
                    put("coins", QuestBlockBridge.lastLocalCoins(ctx))
                    put("yielded", QuestBlockBridge.shouldYieldToQuestBlock(ctx, forceRefresh = true))
                    put("defaultLauncher", QuestBlockBridge.defaultLauncherPackage(ctx, forceRefresh = true))
                    put("focusUntil", UnifiedRulesStore.sharedFocusUntil(ctx))
                    put("focusTitle", UnifiedRulesStore.sharedFocusTitle(ctx))
                    put("focusStrict", UnifiedRulesStore.sharedFocusStrict(ctx))
                    put("rulesJson", rules.toJson())
                    put("outboxJson", outArr.toString())
                    put("timestamp", System.currentTimeMillis())
                }
                Bundle().apply { putString(KEY_STATE_JSON, state.toString()) }
            }

            METHOD_ACK_EVENTS -> {
                val raw = extras?.getString(KEY_ACK_IDS_JSON) ?: arg.orEmpty()
                if (raw.isNotBlank()) {
                    runCatching {
                        val arr = JSONArray(raw)
                        val ids = List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
                        QuestBlockBridge.acknowledgeOutbox(ctx, ids)
                    }
                }
                Bundle().apply { putBoolean("ok", true) }
            }

            else -> null
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = "application/json"
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
