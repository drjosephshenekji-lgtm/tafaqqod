package org.shenekji.attendance

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class SessionActivity : AppCompatActivity() {

    private lateinit var session: Session
    private lateinit var list: ListView
    private lateinit var tvCount: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_session)
        Store.load(this)
        val s = Store.session(intent.getStringExtra("sessionId"))
        if (s == null) { finish(); return }
        session = s

        list = findViewById(R.id.list)
        tvCount = findViewById(R.id.tvCount)
        findViewById<TextView>(R.id.tvTitle).text = session.title

        findViewById<Button>(R.id.btnCsv).setOnClickListener {
            val f = Export.sessionCsv(this, session)
            Toast.makeText(this, f.name, Toast.LENGTH_LONG).show()
            Export.share(this, f, "text/csv", session.title)
        }
        findViewById<Button>(R.id.btnShare).setOnClickListener { shareText() }

        list.setOnItemLongClickListener { _, _, pos, _ ->
            val r = session.records[pos]
            AlertDialog.Builder(this)
                .setTitle(r.name)
                .setMessage(R.string.confirm_delete)
                .setPositiveButton(R.string.delete) { _, _ ->
                    session.records.remove(r)
                    Store.saveSessions(this)
                    refresh()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
            true
        }
        refresh()
    }

    private fun refresh() {
        val sec = Store.section(session.sectionId)
        tvCount.text = getString(R.string.present_count, session.records.size) +
                (if (sec != null && sec.students.isNotEmpty()) " / ${sec.students.size}" else "")
        list.adapter = ArrayAdapter(
            this, android.R.layout.simple_list_item_1,
            ArrayList(session.records).mapIndexed { i, r ->
                "${i + 1}. ${r.name}" +
                        (if (r.studentId.isBlank()) "" else " — ${r.studentId}") +
                        "   (${Store.fmtTime(r.time)})"
            }
        )
    }

    /** Plain-text table, handy for WhatsApp or e-mail to oneself. */
    private fun shareText() {
        val sec = Store.section(session.sectionId)
        val sb = StringBuilder()
        sb.append(session.title).append('\n')
        sec?.let { sb.append(it.name).append('\n') }
        sb.append(getString(R.string.present_count, session.records.size)).append("\n\n")
        session.records.forEachIndexed { i, r ->
            sb.append(i + 1).append(". ").append(r.name)
            if (r.studentId.isNotBlank()) sb.append(" — ").append(r.studentId)
            sb.append("  (").append(Store.fmtTime(r.time)).append(")\n")
        }
        val absent = sec?.students?.filter { st ->
            session.records.none {
                (st.id.isNotBlank() && it.studentId == st.id) || it.name.equals(st.name, true)
            }
        }.orEmpty()
        if (absent.isNotEmpty()) {
            sb.append("\nالغائبون (").append(absent.size).append("):\n")
            absent.forEachIndexed { i, st -> sb.append(i + 1).append(". ").append(st.name).append('\n') }
        }
        sb.append('\n').append(Export.CREDIT).append('\n')
        val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_SUBJECT, session.title)
            putExtra(android.content.Intent.EXTRA_TEXT, sb.toString())
        }
        startActivity(android.content.Intent.createChooser(i, session.title))
    }
}
