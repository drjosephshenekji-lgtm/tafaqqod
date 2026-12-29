package org.shenekji.attendance

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var spSection: Spinner
    private lateinit var tvInfo: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        Store.load(this)

        spSection = findViewById(R.id.spSection)
        tvInfo = findViewById(R.id.tvSectionInfo)

        findViewById<Button>(R.id.btnSections).setOnClickListener {
            startActivity(Intent(this, SectionsActivity::class.java))
        }
        findViewById<Button>(R.id.btnQr).setOnClickListener {
            current()?.let {
                startActivity(Intent(this, QrSheetActivity::class.java)
                    .putExtra("sectionId", it.id))
            }
        }
        findViewById<Button>(R.id.btnSessions).setOnClickListener {
            startActivity(Intent(this, SessionListActivity::class.java))
        }
        findViewById<Button>(R.id.btnAbout).setOnClickListener { about() }
        findViewById<TextView>(R.id.tvEmail).setOnClickListener { email() }
        findViewById<Button>(R.id.btnScan).setOnClickListener {
            startSession { id ->
                startActivity(Intent(this, ScanActivity::class.java).putExtra("sessionId", id))
            }
        }
        findViewById<Button>(R.id.btnServer).setOnClickListener {
            startSession { id ->
                startActivity(Intent(this, ServerActivity::class.java).putExtra("sessionId", id))
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val names = Store.sections.map { it.name }
        spSection.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, names
        )
        if (names.isEmpty()) {
            tvInfo.text = getString(R.string.no_sections)
        } else {
            val sec = Store.sections[0]
            tvInfo.text = getString(R.string.students_count, sec.students.size)
        }
        spSection.setSelection(0)
        spSection.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: android.widget.AdapterView<*>?, v: android.view.View?, pos: Int, id: Long) {
                Store.sections.getOrNull(pos)?.let {
                    tvInfo.text = getString(R.string.students_count, it.students.size)
                }
            }
            override fun onNothingSelected(p: android.widget.AdapterView<*>?) {}
        }
    }

    private fun about() {
        AlertDialog.Builder(this)
            .setTitle(R.string.about)
            .setMessage(R.string.about_body)
            .setPositiveButton(android.R.string.ok, null)
            .setNeutralButton(R.string.author_email) { _, _ -> email() }
            .show()
    }

    /** Opens the user's mail app addressed to the author. */
    private fun email() {
        val i = Intent(Intent.ACTION_SENDTO).apply {
            data = android.net.Uri.parse("mailto:" + getString(R.string.author_email))
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.app_name))
        }
        runCatching { startActivity(i) }
            .onFailure { Toast.makeText(this, R.string.author_email, Toast.LENGTH_LONG).show() }
    }

    private fun current(): Section? {
        val sec = Store.sections.getOrNull(spSection.selectedItemPosition)
        if (sec == null) Toast.makeText(this, R.string.no_sections, Toast.LENGTH_LONG).show()
        return sec
    }

    /** Asks for a session title, creates the session, then hands its id to [go]. */
    private fun startSession(go: (String) -> Unit) {
        val sec = current() ?: return
        val et = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            setHint(R.string.session_title)
            setText(
                sec.name + " – " +
                        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            )
            setPadding(48, 36, 48, 12)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.start_session)
            .setView(et)
            .setPositiveButton(R.string.save) { _, _ ->
                val title = et.text.toString().ifBlank { sec.name }
                val s = Store.newSession(this, sec.id, title)
                go(s.id)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
