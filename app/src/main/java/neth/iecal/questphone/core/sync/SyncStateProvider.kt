package neth.iecal.questphone.core.sync

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import neth.iecal.questphone.core.rules.UnifiedRulesStore
import org.json.JSONArray
import org.json.JSONObject

/**
 * Force-kill-proof & crash-proof sync ContentProvider for QuestPhone.
 *
 * Supports atomic bidirectional `mirror_exchange`: even if QuestPhone was completely
 * dead or crashed, Android wakes this provider on demand, merges QuestBlock's full
 * canonical state into QuestPhone, and returns QuestPhone's freshly merged snapshot
 * in the exact same IPC call.
 */
class SyncStateProvider : ContentProvider() {

    companion object {
        const val AUTHORITY = "neth.iecal.questphone.syncprovider"
        const val METHOD_GET_STATE = "get_state"
        const val METHOD_ACK_EVENTS = "ack_events"
        const val METHOD_MIRROR_EXCHANGE = AutoMirrorEngine.METHOD_MIRROR_EXCHANGE
        const val KEY_STATE_JSON = "state_json"
        const val KEY_ACK_IDS_JSON = "ack_ids_json"
    }

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context?.applicationContext ?: return null
        return when (method) {
            METHOD_MIRROR_EXCHANGE -> {
                val incoming = extras?.getString(AutoMirrorEngine.KEY_SNAPSHOT_JSON) ?: arg.orEmpty()
                val replyJson = runCatching {
                    runBlocking(Dispatchers.IO) {
                        withTimeoutOrNull(8_000L) {
                            AutoMirrorEngine.handleIncomingMirrorCall(ctx, incoming)
                        }
                    }
                }.getOrNull().orEmpty()
                Bundle().apply { putString(AutoMirrorEngine.KEY_REPLY_JSON, replyJson) }
            }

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
