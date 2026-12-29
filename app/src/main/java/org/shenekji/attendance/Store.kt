package org.shenekji.attendance

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Student(val id: String, val name: String)

data class Section(
    val id: String,
    var name: String,
    val students: MutableList<Student> = mutableListOf()
)

data class Record(
    val name: String,
    val studentId: String,
    val time: Long,
    val method: String
)

data class Session(
    val id: String,
    val sectionId: String,
    var title: String,
    val startedAt: Long,
    val records: MutableList<Record> = mutableListOf()
)

/** All data lives in two JSON files in the app's private folder. Nothing leaves the phone. */
object Store {

    private const val SECTIONS = "sections.json"
    private const val SESSIONS = "sessions.json"

    val sections = mutableListOf<Section>()
    val sessions = mutableListOf<Session>()

    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        sections.clear(); sessions.clear()
        runCatching {
            val f = File(ctx.filesDir, SECTIONS)
            if (f.exists()) {
                val arr = JSONArray(f.readText())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val sec = Section(o.getString("id"), o.getString("name"))
                    val st = o.optJSONArray("students") ?: JSONArray()
                    for (j in 0 until st.length()) {
                        val s = st.getJSONObject(j)
                        sec.students.add(Student(s.optString("id"), s.optString("name")))
                    }
                    sections.add(sec)
                }
            }
        }
        runCatching {
            val f = File(ctx.filesDir, SESSIONS)
            if (f.exists()) {
                val arr = JSONArray(f.readText())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val se = Session(
                        o.getString("id"), o.optString("sectionId"),
                        o.optString("title"), o.optLong("startedAt")
                    )
                    val rs = o.optJSONArray("records") ?: JSONArray()
                    for (j in 0 until rs.length()) {
                        val r = rs.getJSONObject(j)
                        se.records.add(
                            Record(
                                r.optString("name"), r.optString("studentId"),
                                r.optLong("time"), r.optString("method")
                            )
                        )
                    }
                    sessions.add(se)
                }
            }
        }
    }

    fun saveSections(ctx: Context) {
        val arr = JSONArray()
        for (sec in sections) {
            val o = JSONObject()
            o.put("id", sec.id); o.put("name", sec.name)
            val st = JSONArray()
            for (s in sec.students) {
                st.put(JSONObject().put("id", s.id).put("name", s.name))
            }
            o.put("students", st)
            arr.put(o)
        }
        File(ctx.filesDir, SECTIONS).writeText(arr.toString())
    }

    @Synchronized
    fun saveSessions(ctx: Context) {
        val arr = JSONArray()
        for (se in sessions) {
            val o = JSONObject()
            o.put("id", se.id); o.put("sectionId", se.sectionId)
            o.put("title", se.title); o.put("startedAt", se.startedAt)
            val rs = JSONArray()
            for (r in se.records) {
                rs.put(
                    JSONObject().put("name", r.name).put("studentId", r.studentId)
                        .put("time", r.time).put("method", r.method)
                )
            }
            o.put("records", rs)
            arr.put(o)
        }
        File(ctx.filesDir, SESSIONS).writeText(arr.toString())
    }

    fun section(id: String?): Section? = sections.firstOrNull { it.id == id }

    fun session(id: String?): Session? = sessions.firstOrNull { it.id == id }

    fun newId(): String = System.currentTimeMillis().toString(36) +
            (1000..9999).random().toString(36)

    fun newSession(ctx: Context, sectionId: String, title: String): Session {
        val s = Session(newId(), sectionId, title, System.currentTimeMillis())
        sessions.add(0, s)
        saveSessions(ctx)
        return s
    }

    /** Adds a student to a session; returns false if the same person is already recorded. */
    @Synchronized
    fun mark(ctx: Context, session: Session, name: String, studentId: String, method: String): Boolean {
        val key = if (studentId.isNotBlank()) studentId else name.trim()
        val exists = session.records.any {
            (if (it.studentId.isNotBlank()) it.studentId else it.name.trim())
                .equals(key, ignoreCase = true)
        }
        if (exists) return false
        session.records.add(Record(name.trim(), studentId.trim(), System.currentTimeMillis(), method))
        saveSessions(ctx)
        return true
    }

    fun fmt(t: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(t))

    fun fmtTime(t: Long): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(t))

    /** QR payload for one student. Self-contained, so scanning works even on another phone. */
    fun qrPayload(sectionId: String, s: Student): String =
        "TFQ1|$sectionId|${s.id}|${s.name}"
}
