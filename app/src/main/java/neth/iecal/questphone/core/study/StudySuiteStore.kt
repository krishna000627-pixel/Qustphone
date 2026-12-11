package neth.iecal.questphone.core.study

import android.content.Context
import neth.iecal.questphone.core.sync.AutoMirrorEngine
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StudySubject(val id: String, val name: String, val totalChapters: Int)
data class StudyExam(val id: String, val name: String)
data class MockTestEntry(val id: Long, val title: String, val scored: Float, val total: Float, val dateStr: String)
data class StudyHomework(
    val id: Long,
    val subj: String,
    val text: String,
    val due: Long,
    val doneAt: Long = 0L,
) {
    val done: Boolean get() = doneAt > 0L
}

object StudySuiteStore {
    private const val PREFS_KV = "qp_study_suite"
    private const val PREFS_HW = "qp_study_homework"

    val SUBJECTS = listOf(
        StudySubject("P", "Physics", 14),
        StudySubject("C", "Chemistry", 10),
        StudySubject("M", "Maths", 13),
        StudySubject("H", "Hindi", 12),
        StudySubject("E", "English", 14),
    )

    val EXAMS = listOf(
        StudyExam("mt1", "MT 1"),
        StudyExam("quarterly", "Quarterly"),
        StudyExam("mt2", "MT 2"),
        StudyExam("halfyearly", "Half-Yearly"),
        StudyExam("mt3", "MT 3"),
    )

    private fun kvSp(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS_KV, Context.MODE_PRIVATE)
    private fun hwSp(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS_HW, Context.MODE_PRIVATE)

    private fun notifySync(ctx: Context) {
        AutoMirrorEngine.recordStudyUpdated(ctx)
        AutoMirrorEngine.notifyLocalChange(ctx)
    }

    // ── Chapters ──────────────────────────────────────────────────────────────
    fun getDoneChapters(ctx: Context, subjId: String): Set<Int> {
        val raw = kvSp(ctx).getString("chap_study_$subjId", "").orEmpty()
        return raw.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    fun toggleChapter(ctx: Context, subjId: String, chapterNum: Int) {
        val cur = getDoneChapters(ctx, subjId).toMutableSet()
        if (chapterNum in cur) cur.remove(chapterNum) else cur.add(chapterNum)
        kvSp(ctx).edit().putString("chap_study_$subjId", cur.sorted().joinToString(",")).apply()
        notifySync(ctx)
    }

    // ── Homework (1:1 compatible with QuestBlock Hw JSON) ─────────────────────
    fun getHomeworkRaw(ctx: Context): String = hwSp(ctx).getString("items", "[]") ?: "[]"

    fun getHomework(ctx: Context): List<StudyHomework> = runCatching {
        val arr = JSONArray(getHomeworkRaw(ctx))
        List(arr.length()) { idx ->
            val o = arr.getJSONObject(idx)
            StudyHomework(
                id = o.optLong("i", idx + 1L),
                subj = o.optString("s", "P"),
                text = o.optString("t", ""),
                due = o.optLong("d", 0L),
                doneAt = o.optLong("x", 0L),
            )
        }
    }.getOrDefault(emptyList())

    fun addHomework(ctx: Context, subj: String, text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val arr = runCatching { JSONArray(getHomeworkRaw(ctx)) }.getOrDefault(JSONArray())
        val nextId = hwSp(ctx).getLong("seq", System.currentTimeMillis() % 100000L) + 1L
        hwSp(ctx).edit().putLong("seq", nextId).apply()
        val now = System.currentTimeMillis()
        val due = now + 24L * 60L * 60L * 1000L
        arr.put(
            JSONObject()
                .put("i", nextId)
                .put("s", subj)
                .put("t", clean)
                .put("d", due)
                .put("c", 0)
                .put("k", "")
                .put("e", 25)
                .put("a", now)
                .put("x", 0L)
                .put("o", false)
                .put("p", false)
                .put("r", 0)
                .put("m", 0)
        )
        hwSp(ctx).edit().putString("items", arr.toString()).apply()
        notifySync(ctx)
    }

    fun toggleHomeworkDone(ctx: Context, id: Long) {
        val arr = runCatching { JSONArray(getHomeworkRaw(ctx)) }.getOrDefault(JSONArray())
        val now = System.currentTimeMillis()
        for (idx in 0 until arr.length()) {
            val o = arr.getJSONObject(idx)
            if (o.optLong("i") == id) {
                val curDone = o.optLong("x", 0L) > 0L
                o.put("x", if (curDone) 0L else now)
                o.put("o", !curDone && now <= o.optLong("d", Long.MAX_VALUE))
                break
            }
        }
        hwSp(ctx).edit().putString("items", arr.toString()).apply()
        notifySync(ctx)
    }

    fun deleteHomework(ctx: Context, id: Long) {
        val arr = runCatching { JSONArray(getHomeworkRaw(ctx)) }.getOrDefault(JSONArray())
        val next = JSONArray()
        for (idx in 0 until arr.length()) {
            val o = arr.getJSONObject(idx)
            if (o.optLong("i") != id) next.put(o)
        }
        hwSp(ctx).edit().putString("items", next.toString()).apply()
        notifySync(ctx)
    }

    // ── Attendance (att_<yyyymmdd>_<s|c1|c2> = P|A) ───────────────────────────
    fun todayAttKey(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    fun getAttendance(ctx: Context, day: String, slot: String): String =
        kvSp(ctx).getString("att_${day}_$slot", "").orEmpty()

    fun setAttendance(ctx: Context, day: String, slot: String, status: String) {
        val ed = kvSp(ctx).edit()
        if (status.isBlank()) ed.remove("att_${day}_$slot") else ed.putString("att_${day}_$slot", status)
        ed.apply()
        notifySync(ctx)
    }

    fun overallAttendanceStats(ctx: Context): Pair<Int, Int> {
        var present = 0
        var total = 0
        kvSp(ctx).all.forEach { (k, v) ->
            if (k.startsWith("att_") && (k.endsWith("_s") || k.endsWith("_c1")) && v is String && (v == "P" || v == "A")) {
                total++
                if (v == "P") present++
            }
        }
        return present to total
    }

    // ── Marks (marks_<testId>_<subj> = "got|max") ─────────────────────────────
    fun maxMarksFor(testId: String, subjId: String): Int =
        if (testId.startsWith("mt")) 20 else if (subjId == "P" || subjId == "C") 70 else 80

    fun getMark(ctx: Context, testId: String, subjId: String): Pair<Float, Float>? {
        val raw = kvSp(ctx).getString("marks_${testId}_$subjId", null) ?: return null
        val parts = raw.split('|')
        val got = parts.getOrNull(0)?.toFloatOrNull() ?: return null
        val max = parts.getOrNull(1)?.toFloatOrNull() ?: maxMarksFor(testId, subjId).toFloat()
        return got to max
    }

    fun setMark(ctx: Context, testId: String, subjId: String, got: Float?) {
        val ed = kvSp(ctx).edit()
        if (got == null) {
            ed.remove("marks_${testId}_$subjId")
        } else {
            val max = maxMarksFor(testId, subjId)
            val gotStr = if (got % 1f == 0f) got.toInt().toString() else String.format(Locale.US, "%.1f", got)
            ed.putString("marks_${testId}_$subjId", "$gotStr|$max")
        }
        ed.apply()
        notifySync(ctx)
    }


    // ── Mock Tests (stored under marks_mock_list so AutoMirrorEngine mirrors automatically) ──
    fun getMockTests(ctx: Context): List<MockTestEntry> = runCatching {
        val raw = kvSp(ctx).getString("marks_mock_list", "[]") ?: "[]"
        val arr = JSONArray(raw)
        List(arr.length()) { idx ->
            val o = arr.getJSONObject(idx)
            MockTestEntry(
                id = o.optLong("id", idx + 1L),
                title = o.optString("title", "Mock Test"),
                scored = o.optDouble("scored", 0.0).toFloat(),
                total = o.optDouble("total", 300.0).toFloat().coerceAtLeast(1f),
                dateStr = o.optString("date", ""),
            )
        }.reversed()
    }.getOrDefault(emptyList())

    fun addMockTest(ctx: Context, title: String, scored: Float, total: Float) {
        val cleanTitle = title.trim().ifBlank { "Mock Test" }
        val safeTotal = total.coerceAtLeast(1f)
        val safeScored = scored.coerceIn(0f, safeTotal)
        val raw = kvSp(ctx).getString("marks_mock_list", "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        val today = SimpleDateFormat("dd MMM", Locale.US).format(Date())
        arr.put(
            JSONObject()
                .put("id", System.currentTimeMillis())
                .put("title", cleanTitle)
                .put("scored", safeScored.toDouble())
                .put("total", safeTotal.toDouble())
                .put("date", today)
        )
        kvSp(ctx).edit().putString("marks_mock_list", arr.toString()).apply()
        notifySync(ctx)
    }

    fun deleteMockTest(ctx: Context, id: Long) {
        val raw = kvSp(ctx).getString("marks_mock_list", "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        val next = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optLong("id") != id) next.put(o)
        }
        kvSp(ctx).edit().putString("marks_mock_list", next.toString()).apply()
        notifySync(ctx)
    }

    // ── Mirror Export & Merge ─────────────────────────────────────────────────
    fun exportKvJson(ctx: Context): JSONObject {
        val obj = JSONObject()
        kvSp(ctx).all.forEach { (k, v) ->
            if ((k.startsWith("chap_") || k.startsWith("att_") || k.startsWith("marks_")) && v is String) {
                obj.put(k, v)
            }
        }
        return obj
    }

    fun applyRemote(ctx: Context, kv: JSONObject?, homeworkJson: String?) {
        if (kv != null) {
            val ed = kvSp(ctx).edit()
            val keys = kv.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (k.startsWith("chap_") || k.startsWith("att_") || k.startsWith("marks_")) {
                    val v = kv.optString(k, "")
                    if (v.isEmpty()) ed.remove(k) else ed.putString(k, v)
                }
            }
            ed.apply()
        }
        if (!homeworkJson.isNullOrBlank() && homeworkJson.startsWith("[")) {
            hwSp(ctx).edit().putString("items", homeworkJson).apply()
        }
    }
}
