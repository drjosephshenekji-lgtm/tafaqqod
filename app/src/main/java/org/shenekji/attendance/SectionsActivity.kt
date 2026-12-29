package org.shenekji.attendance

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class SectionsActivity : AppCompatActivity() {

    private lateinit var list: ListView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sections)
        title = getString(R.string.manage_sections)
        Store.load(this)
        list = findViewById(R.id.list)

        findViewById<Button>(R.id.btnAdd).setOnClickListener { addOrRename(null) }

        list.setOnItemClickListener { _, _, pos, _ ->
            val sec = Store.sections[pos]
            startActivity(Intent(this, StudentsActivity::class.java).putExtra("sectionId", sec.id))
        }
        list.setOnItemLongClickListener { _, _, pos, _ ->
            val sec = Store.sections[pos]
            AlertDialog.Builder(this)
                .setTitle(sec.name)
                .setItems(arrayOf(getString(R.string.section_name), getString(R.string.delete))) { _, which ->
                    if (which == 0) addOrRename(sec) else confirmDelete(sec)
                }
                .show()
            true
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val names = Store.sections.map { it.name }
        list.adapter = object : ArrayAdapter<String>(
            this, android.R.layout.simple_list_item_2, android.R.id.text1, names
        ) {
            override fun getView(
                position: Int,
                convertView: android.view.View?,
                parent: android.view.ViewGroup
            ): android.view.View {
                val v = super.getView(position, convertView, parent)
                v.findViewById<android.widget.TextView>(android.R.id.text2).text =
                    getString(R.string.students_count, Store.sections[position].students.size)
                return v
            }
        }
    }

    private fun addOrRename(sec: Section?) {
        val et = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT
            setHint(R.string.section_name)
            setText(sec?.name ?: "")
            setPadding(48, 36, 48, 12)
        }
        AlertDialog.Builder(this)
            .setTitle(if (sec == null) R.string.add_section else R.string.section_name)
            .setView(et)
            .setPositiveButton(R.string.save) { _, _ ->
                val name = et.text.toString().trim()
                if (name.isEmpty()) return@setPositiveButton
                if (sec == null) Store.sections.add(Section(Store.newId(), name))
                else sec.name = name
                Store.saveSections(this)
                refresh()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun confirmDelete(sec: Section) {
        AlertDialog.Builder(this)
            .setMessage(R.string.confirm_delete)
            .setPositiveButton(R.string.delete) { _, _ ->
                Store.sections.remove(sec)
                Store.saveSections(this)
                refresh()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
