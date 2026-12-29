package org.shenekji.attendance

import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.ListView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class SessionListActivity : AppCompatActivity() {

    private lateinit var list: ListView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        title = getString(R.string.sessions)
        Store.load(this)
        list = findViewById(R.id.list)

        list.setOnItemClickListener { _, _, pos, _ ->
            startActivity(
                Intent(this, SessionActivity::class.java)
                    .putExtra("sessionId", Store.sessions[pos].id)
            )
        }
        list.setOnItemLongClickListener { _, _, pos, _ ->
            val se = Store.sessions[pos]
            AlertDialog.Builder(this)
                .setTitle(se.title)
                .setMessage(R.string.confirm_delete)
                .setPositiveButton(R.string.delete) { _, _ ->
                    Store.sessions.remove(se)
                    Store.saveSessions(this)
                    refresh()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
            true
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        list.adapter = object : ArrayAdapter<String>(
            this, android.R.layout.simple_list_item_2, android.R.id.text1,
            Store.sessions.map { it.title }
        ) {
            override fun getView(
                position: Int,
                convertView: android.view.View?,
                parent: android.view.ViewGroup
            ): android.view.View {
                val v = super.getView(position, convertView, parent)
                val se = Store.sessions[position]
                v.findViewById<android.widget.TextView>(android.R.id.text2).text =
                    getString(R.string.present_count, se.records.size) +
                            "  ·  " + Store.fmt(se.startedAt)
                return v
            }
        }
    }
}
