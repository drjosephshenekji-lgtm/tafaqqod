package org.shenekji.attendance

import android.net.Uri
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class StudentsActivity : AppCompatActivity() {

    private lateinit var sec: Section
    private lateinit var list: ListView
    private lateinit var tvCount: TextView

    private val picker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? -> uri?.let { importCsv(it) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_students)
        Store.load(this)
        val s = Store.section(intent.getStringExtra("sectionId"))
        if (s == null) { finish(); return }
        sec = s
        title = sec.name

        list = findViewById(R.id.list)
        tvCount = findViewById(R.id.tvCount)

        findViewById<Button>(R.id.btnAdd).setOnClickListener { editStudent(null) }
        findViewById<Button>(R.id.btnImport).setOnClickListener {
            picker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
        }
        list.setOnItemLongClickListener { _, _, pos, _ ->
            val st = sec.students[pos]
            AlertDialog.Builder(this)
                .setTitle(st.name)
                .setItems(arrayOf(getString(R.string.student_name), getString(R.string.delete))) { _, which ->
                    if (which == 0) editStudent(st) else {
                        sec.students.remove(st); Store.saveSections(this); refresh()
                    }
                }
                .show()
            true
        }
        refresh()
    }

    private fun refresh() {
        tvCount.text = getString(R.string.students_count, sec.students.size)
        list.adapter = ArrayAdapter(
            this, android.R.layout.simple_list_item_1,
            sec.students.map { if (it.id.isBlank()) it.name else "${it.name} — ${it.id}" }
        )
    }

    private fun editStudent(st: Student?) {
        val v = layoutInflater.inflate(R.layout.dialog_student, null)
        val etName = v.findViewById<EditText>(R.id.etName)
        val etId = v.findViewById<EditText>(R.id.etId)
        etName.setText(st?.name ?: "")
        etId.setText(st?.id ?: "")
        AlertDialog.Builder(this)
            .setTitle(if (st == null) R.string.add_student else R.string.student_name)
            .setView(v)
            .setPositiveButton(R.string.save) { _, _ ->
                val name = etName.text.toString().trim()
                if (name.isEmpty()) return@setPositiveButton
                val id = etId.text.toString().trim()
                if (st == null) sec.students.add(Student(id, name))
                else {
                    val i = sec.students.indexOf(st)
                    if (i >= 0) sec.students[i] = Student(id, name)
                }
                Store.saveSections(this)
                refresh()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /**
     * Reads a CSV/TSV exported from Excel. Looks for a name column and an id column
     * by header, and otherwise takes the first column as the name.
     */
    private fun importCsv(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)!!.use { ins ->
                ins.readBytes().toString(Charsets.UTF_8).removePrefix("\uFEFF")
            }
            val lines = text.split('\n').map { it.trim('\r', ' ') }.filter { it.isNotBlank() }
            if (lines.isEmpty()) { toast("CSV فارغ"); return }

            val sep = listOf(',', ';', '\t').maxByOrNull { c -> lines[0].count { it == c } } ?: ','
            var nameCol = 0
            var idCol = -1
            var start = 0
            val head = splitCsv(lines[0], sep).map { it.lowercase() }
            val nameKeys = listOf("name", "الاسم", "اسم", "student", "الطالب")
            val idKeys = listOf("id", "رقم", "الرقم", "number", "no", "code")
            val hasHeader = head.any { h -> nameKeys.any { h.contains(it) } || idKeys.any { h.contains(it) } }
            if (hasHeader) {
                start = 1
                head.forEachIndexed { i, h ->
                    if (nameKeys.any { h.contains(it) } && nameCol == 0) nameCol = i
                    if (idKeys.any { h.contains(it) } && idCol == -1) idCol = i
                }
            } else if (head.size > 1) {
                // No header: assume "id,name" if the first cell looks numeric, else "name,id"
                if (head[0].all { it.isDigit() } && head[0].isNotEmpty()) { idCol = 0; nameCol = 1 }
                else { nameCol = 0; idCol = 1 }
            }

            var added = 0
            for (i in start until lines.size) {
                val cells = splitCsv(lines[i], sep)
                val name = cells.getOrNull(nameCol)?.trim().orEmpty()
                if (name.isEmpty()) continue
                val id = if (idCol >= 0) cells.getOrNull(idCol)?.trim().orEmpty() else ""
                val dup = sec.students.any {
                    (it.id.isNotBlank() && it.id == id) ||
                            (it.id.isBlank() && id.isBlank() && it.name.equals(name, true))
                }
                if (!dup) { sec.students.add(Student(id, name)); added++ }
            }
            Store.saveSections(this)
            refresh()
            toast("تمت إضافة $added طالباً")
        } catch (e: Exception) {
            toast("تعذّر قراءة الملف: ${e.message}")
        }
    }

    private fun splitCsv(line: String, sep: Char): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var quoted = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && quoted && i + 1 < line.length && line[i + 1] == '"' -> { sb.append('"'); i++ }
                c == '"' -> quoted = !quoted
                c == sep && !quoted -> { out.add(sb.toString()); sb.setLength(0) }
                else -> sb.append(c)
            }
            i++
        }
        out.add(sb.toString())
        return out
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_LONG).show()
}
