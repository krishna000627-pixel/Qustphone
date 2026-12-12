package neth.iecal.questphone.core.study

import android.content.Context
import neth.iecal.questphone.core.sync.AutoMirrorEngine
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class StudySubject(
    val id: String,
    val name: String,
    val accentHex: Long,
    val chapters: List<String>,
    val groups: List<Pair<Int, String>> = emptyList(),
) {
    val totalChapters: Int get() = chapters.size
}

data class StudyExam(val id: String, val name: String)

data class MockTestEntry(
    val id: Long,
    val title: String,
    val scored: Float,
    val total: Float,
    val dateLabel: String,
    val physics: String = "",
    val chemistry: String = "",
    val maths: String = "",
) {
    val pct: Float get() = if (total > 0f) (scored * 100f / total).coerceIn(0f, 100f) else 0f
}

/**
 * 1:1 mirrored store for Study Suite (Attendance, 4-stage Syllabus Chapters, Tests & Mocks).
 * Key format matches QuestBlock's SharedPreferences verbatim so AutoMirrorEngine syncs seamlessly:
 * - Chapters: chap_taught_<id>, chap_copy_<id> (Wrote), chap_done_<id> (Learnt), chap_wrev_<id> (Revised)
 * - Attendance: att_<yyyyMMdd>_s (School), att_<yyyyMMdd>_c1 (Coaching)
 * - Marks: marks_<test>_<subj> ("got|max"), marks_mock_list (JSON array)
 */
object StudySuiteStore {
    private const val PREFS_KV = "qp_study_suite"
    private const val PREFS_HW = "qp_study_homework"

    val SUBJECTS = listOf(
        StudySubject(
            id = "P",
            name = "Physics",
            accentHex = 0xFF4FC3F7,
            chapters = listOf(
                "Electric Charge and Electric Field",
                "Electrostatic Potential and Capacitance",
                "Current Electricity",
                "Moving Charges and Magnetism",
                "Magnetism and Matter",
                "Electromagnetic Induction",
                "Alternating Current",
                "Electromagnetic Waves",
                "Ray Optics and Optical Instruments",
                "Wave Optics",
                "Dual Nature of Radiation and Matter",
                "Atoms",
                "Nuclei",
                "Semiconductor Electronics: Materials, Devices and Simple Circuits",
            ),
        ),
        StudySubject(
            id = "C",
            name = "Chemistry",
            accentHex = 0xFF81C784,
            chapters = listOf(
                "Solutions",
                "Electrochemistry",
                "Chemical Kinetics",
                "d- and f-block Elements",
                "Co-ordination Compounds",
                "Haloalkanes and Haloarenes",
                "Alcohols, Phenols and Ethers",
                "Aldehydes, Ketones and Carboxylic Acids",
                "Amines",
                "Bio-molecules",
            ),
        ),
        StudySubject(
            id = "M",
            name = "Maths",
            accentHex = 0xFFFFB74D,
            chapters = listOf(
                "Relations and Functions",
                "Inverse Trigonometric Functions",
                "Matrices",
                "Determinants",
                "Continuity and Differentiability (5A) + Differentiation (5B)",
                "Application of Derivatives",
                "Integration (7A) + Definite Integral (7B)",
                "Application of Integrals",
                "Differential Equations",
                "Vector Algebra",
                "Three-dimensional Geometry",
                "Linear Programming",
                "Probability",
            ),
        ),
        StudySubject(
            id = "H",
            name = "हिन्दी",
            accentHex = 0xFFE57373,
            chapters = listOf(
                "आत्मपरिचय / एक गीत—दिन जल्दी-जल्दी ढलता है!",
                "पतंग",
                "कविता के बहाने / बात सीधी थी पर",
                "कैमरे में बंद अपाहिज",
                "उषा",
                "बादल राग",
                "कवितावली (उत्तर कांड से) / लक्ष्मण-मूर्च्छा और राम का विलाप",
                "रुबाइयाँ",
                "छोटा मेरा खेत / बगुलों के पंख",
                "भक्तिन",
                "बाजार दर्शन",
                "काले मेघा पानी दे",
                "पहलवान की ढोलक",
                "शिरीष के फूल",
                "श्रम विभाजन और जाति-प्रथा / मेरी कल्पना का आदर्श समाज",
                "सिल्वर वेडिंग",
                "जूझ",
                "अतीत में दबे पाँव",
                "हिन्दी साहित्य का इतिहास",
                "व्याकरण",
                "पत्र-लेखन",
                "अनुच्छेद लेखन",
                "निबंध लेखन",
                "अपठित बोध",
                "अभिव्यक्ति और माध्यम",
            ),
            groups = listOf(
                1 to "काव्य खण्ड",
                10 to "गद्य खण्ड",
                16 to "वितान भाग-2",
                19 to "अन्य खण्ड",
            ),
        ),
        StudySubject(
            id = "E",
            name = "English",
            accentHex = 0xFFBA68C8,
            chapters = listOf(
                "The Last Lesson",
                "Lost Spring",
                "Deep Water",
                "The Rattrap",
                "Indigo",
                "Poets and Pancakes",
                "The Interview",
                "Going Places",
                "My Mother at Sixty-six",
                "Keeping Quiet",
                "A Thing of Beauty",
                "A Roadside Stand",
                "Aunt Jennifer's Tigers",
                "The Third Level",
                "The Tiger King",
                "Journey to the End of the Earth",
                "The Enemy",
                "On the Face of It",
                "Memories of Childhood",
                "Reading Comprehension",
                "Writing Skills",
                "Grammar",
            ),
            groups = listOf(
                1 to "Flamingo · Prose",
                9 to "Flamingo · Poetry",
                14 to "Vistas",
                20 to "Sections",
            ),
        ),
    )

    val EXAMS = listOf(
        StudyExam("mt1", "MT 1"),
        StudyExam("qtr", "Quarterly"),
        StudyExam("mt2", "MT 2"),
        StudyExam("half", "Half-yearly"),
        StudyExam("mt3", "MT 3"),
    )

    private fun kvSp(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS_KV, Context.MODE_PRIVATE)
    private fun hwSp(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS_HW, Context.MODE_PRIVATE)

    private fun notifySync(ctx: Context) {
        AutoMirrorEngine.recordStudyUpdated(ctx)
        AutoMirrorEngine.notifyLocalChange(ctx)
    }

    // ── 4-Stage Chapter System (Taught -> Wrote / Learnt -> Revised) ──────────
    private fun readChapterSet(ctx: Context, kind: String, subjId: String): Set<Int> {
        val raw = kvSp(ctx).getString("chap_${kind}_$subjId", "").orEmpty()
        return raw.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()
    }

    private fun writeChapterSet(ctx: Context, kind: String, subjId: String, set: Set<Int>) {
        kvSp(ctx).edit().putString("chap_${kind}_$subjId", set.sorted().joinToString(",")).apply()
    }

    fun getTaught(ctx: Context, subjId: String): Set<Int> = readChapterSet(ctx, "taught", subjId)
    fun getWrote(ctx: Context, subjId: String): Set<Int> = readChapterSet(ctx, "copy", subjId)
    fun getLearnt(ctx: Context, subjId: String): Set<Int> = readChapterSet(ctx, "done", subjId)
    fun getRevised(ctx: Context, subjId: String): Set<Int> = readChapterSet(ctx, "wrev", subjId)

    fun toggleTaught(ctx: Context, subjId: String, n: Int) {
        val t = getTaught(ctx, subjId).toMutableSet()
        if (n in t) {
            t.remove(n)
            writeChapterSet(ctx, "taught", subjId, t)
            writeChapterSet(ctx, "copy", subjId, getWrote(ctx, subjId) - n)
        } else {
            t.add(n)
            writeChapterSet(ctx, "taught", subjId, t)
        }
        notifySync(ctx)
    }

    /** Returns null on success, or a short message if prerequisite isn't met. */
    fun toggleWrote(ctx: Context, subjId: String, n: Int): String? {
        if (n !in getTaught(ctx, subjId)) return "Mark Taught first"
        val cur = getWrote(ctx, subjId).toMutableSet()
        if (!cur.add(n)) cur.remove(n)
        writeChapterSet(ctx, "copy", subjId, cur)
        notifySync(ctx)
        return null
    }

    fun toggleLearnt(ctx: Context, subjId: String, n: Int): String? {
        val cur = getLearnt(ctx, subjId).toMutableSet()
        if (n !in cur && n !in getTaught(ctx, subjId)) return "Mark Taught first"
        if (n in cur) {
            cur.remove(n)
            writeChapterSet(ctx, "done", subjId, cur)
            writeChapterSet(ctx, "wrev", subjId, getRevised(ctx, subjId) - n)
        } else {
            cur.add(n)
            writeChapterSet(ctx, "done", subjId, cur)
        }
        notifySync(ctx)
        return null
    }

    fun toggleRevised(ctx: Context, subjId: String, n: Int): String? {
        if (n !in getLearnt(ctx, subjId)) return "Mark Learnt first"
        val cur = getRevised(ctx, subjId).toMutableSet()
        if (!cur.add(n)) cur.remove(n)
        writeChapterSet(ctx, "wrev", subjId, cur)
        notifySync(ctx)
        return null
    }

    fun totalChaptersCount(): Int = SUBJECTS.sumOf { it.totalChapters }
    fun totalStageCount(ctx: Context, kind: String): Int = SUBJECTS.sumOf { readChapterSet(ctx, kind, it.id).size }

    // ── Attendance (School = "s", Coaching = "c1" ONLY) ───────────────────────
    fun dayKeyOffset(daysAgo: Int): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
        return SimpleDateFormat("yyyyMMdd", Locale.US).format(cal.time)
    }

    fun todayAttKey(): String = dayKeyOffset(0)

    fun isSunday(dayKey: String): Boolean = runCatching {
        val d = SimpleDateFormat("yyyyMMdd", Locale.US).parse(dayKey) ?: return false
        Calendar.getInstance().apply { time = d }.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
    }.getOrDefault(false)

    fun getAttendanceRaw(ctx: Context, day: String, slot: String): String =
        kvSp(ctx).getString("att_${day}_$slot", "").orEmpty()

    fun getAttendanceEffective(ctx: Context, day: String, slot: String): String {
        val raw = getAttendanceRaw(ctx, day, slot)
        return when {
            raw == "H" -> "L"
            raw.isEmpty() && slot == "s" && isSunday(day) -> "L"
            else -> raw
        }
    }

    fun setAttendance(ctx: Context, day: String, slot: String, status: String) {
        val ed = kvSp(ctx).edit()
        if (status.isBlank()) ed.remove("att_${day}_$slot") else ed.putString("att_${day}_$slot", status)
        ed.apply()
        notifySync(ctx)
    }

    fun slotAttendanceStats(ctx: Context, slot: String): Pair<Int, Int> {
        var present = 0
        var absent = 0
        val suffix = "_$slot"
        for ((k, v) in kvSp(ctx).all) {
            if (k.startsWith("att_") && k.endsWith(suffix)) {
                when (v?.toString()) {
                    "P" -> present++
                    "A" -> absent++
                }
            }
        }
        return present to absent
    }

    // ── School & Board Exams (1:1 with QuestBlock MarksScreen) ────────────────
    fun maxMarksFor(testId: String, subjId: String): Int =
        if (testId.startsWith("mt")) 20 else if (subjId == "P" || subjId == "C") 70 else 80

    fun getMark(ctx: Context, testId: String, subjId: String): Pair<Float, Float>? {
        val raw = kvSp(ctx).getString("marks_${testId}_$subjId", null) ?: return null
        val parts = raw.split('|')
        val got = parts.getOrNull(0)?.toFloatOrNull() ?: return null
        val max = maxMarksFor(testId, subjId).toFloat()
        return if (got in 0f..max) got to max else null
    }

    fun setMark(ctx: Context, testId: String, subjId: String, got: Float?) {
        val ed = kvSp(ctx).edit()
        if (got == null) {
            ed.remove("marks_${testId}_$subjId")
        } else {
            val max = maxMarksFor(testId, subjId)
            val clamped = got.coerceIn(0f, max.toFloat())
            val gotStr = if (clamped % 1f == 0f) clamped.toInt().toString() else String.format(Locale.US, "%.1f", clamped)
            ed.putString("marks_${testId}_$subjId", "$gotStr|$max")
        }
        ed.apply()
        notifySync(ctx)
    }

    fun examAveragePct(ctx: Context, testId: String): Float? {
        var gotSum = 0f
        var maxSum = 0f
        for (s in SUBJECTS) {
            val m = getMark(ctx, testId, s.id) ?: continue
            gotSum += m.first
            maxSum += m.second
        }
        return if (maxSum > 0f) (gotSum * 100f / maxSum) else null
    }

    // ── Mock Tests (marks_mock_list) ──────────────────────────────────────────
    fun getMockTests(ctx: Context): List<MockTestEntry> = runCatching {
        val raw = kvSp(ctx).getString("marks_mock_list", "[]") ?: "[]"
        val arr = JSONArray(raw)
        (0 until arr.length()).map { idx ->
            val o = arr.getJSONObject(idx)
            MockTestEntry(
                id = o.optLong("id", idx.toLong() + 1L),
                title = o.optString("title", "Mock Test"),
                scored = o.optDouble("scored", 0.0).toFloat(),
                total = o.optDouble("total", 300.0).toFloat(),
                dateLabel = o.optString("date", ""),
                physics = o.optString("p", ""),
                chemistry = o.optString("c", ""),
                maths = o.optString("m", ""),
            )
        }.sortedByDescending { it.id }
    }.getOrDefault(emptyList())

    fun addMockTest(
        ctx: Context,
        title: String,
        scored: Float,
        total: Float,
        physics: String = "",
        chemistry: String = "",
        maths: String = "",
    ) {
        val cleanTitle = title.trim().ifBlank { "Mock Test" }
        val safeTotal = total.coerceAtLeast(1f)
        val safeScored = scored.coerceIn(0f, safeTotal)
        val raw = kvSp(ctx).getString("marks_mock_list", "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        val today = SimpleDateFormat("dd MMM", Locale.US).format(Date())
        arr.put(JSONObject().apply {
            put("id", System.currentTimeMillis())
            put("title", cleanTitle)
            put("scored", safeScored.toDouble())
            put("total", safeTotal.toDouble())
            put("date", today)
            if (physics.isNotBlank()) put("p", physics.trim())
            if (chemistry.isNotBlank()) put("c", chemistry.trim())
            if (maths.isNotBlank()) put("m", maths.trim())
        })
        kvSp(ctx).edit().putString("marks_mock_list", arr.toString()).apply()
        notifySync(ctx)
    }

    fun deleteMockTest(ctx: Context, id: Long) {
        val raw = kvSp(ctx).getString("marks_mock_list", "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
        val next = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optLong("id", -1L) != id) next.put(o)
        }
        kvSp(ctx).edit().putString("marks_mock_list", next.toString()).apply()
        notifySync(ctx)
    }

    // ── Sync Bridge (AutoMirrorEngine compatibility) ──────────────────────────
    fun getHomeworkRaw(ctx: Context): String = hwSp(ctx).getString("items", "[]") ?: "[]"

    fun exportKvJson(ctx: Context): JSONObject {
        val obj = JSONObject()
        for ((k, v) in kvSp(ctx).all) {
            if (k.startsWith("chap_") || k.startsWith("att_") || k.startsWith("marks_")) {
                obj.put(k, v?.toString().orEmpty())
            }
        }
        return obj
    }

    fun backfillRemote(ctx: Context, kv: JSONObject?): Boolean {
        if (kv == null || kv.length() == 0) return false
        val sp = kvSp(ctx)
        val ed = sp.edit()
        var changed = false
        val keys = kv.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k.startsWith("chap_") || k.startsWith("att_") || k.startsWith("marks_")) {
                val v = kv.optString(k, "")
                if (v.isNotEmpty() && sp.getString(k, "").isNullOrEmpty()) {
                    ed.putString(k, v)
                    changed = true
                }
            }
        }
        if (changed) ed.apply()
        return changed
    }

    fun applyRemote(ctx: Context, kv: JSONObject?, homeworkJson: String?) {
        if (kv != null) {
            val sp = kvSp(ctx)
            val ed = sp.edit()
            val incomingKeys = HashSet<String>()
            val keys = kv.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (k.startsWith("chap_") || k.startsWith("att_") || k.startsWith("marks_")) {
                    incomingKeys.add(k)
                    val v = kv.optString(k, "")
                    if (v.isEmpty()) ed.remove(k) else ed.putString(k, v)
                }
            }
            sp.all.keys.forEach { existing ->
                if (existing != "att_start" &&
                    (existing.startsWith("chap_") || existing.startsWith("att_") || existing.startsWith("marks_")) &&
                    existing !in incomingKeys
                ) {
                    ed.remove(existing)
                }
            }
            ed.apply()
        }
        if (!homeworkJson.isNullOrBlank() && homeworkJson.startsWith("[")) {
            hwSp(ctx).edit().putString("items", homeworkJson).apply()
        }
    }
}
