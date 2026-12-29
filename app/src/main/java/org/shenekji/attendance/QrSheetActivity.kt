package org.shenekji.attendance

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class QrSheetActivity : AppCompatActivity() {

    private lateinit var sec: Section

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_qrsheet)
        Store.load(this)
        val s = Store.section(intent.getStringExtra("sectionId"))
        if (s == null) { finish(); return }
        sec = s
        title = getString(R.string.qr_sheet)

        findViewById<ListView>(R.id.list).adapter = object : BaseAdapter() {
            override fun getCount() = sec.students.size
            override fun getItem(position: Int) = sec.students[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = convertView ?: LayoutInflater.from(parent.context)
                    .inflate(R.layout.item_qr, parent, false)
                val st = sec.students[position]
                v.findViewById<ImageView>(R.id.iv)
                    .setImageBitmap(Qr.bitmap(Store.qrPayload(sec.id, st), 300))
                v.findViewById<TextView>(R.id.tv).text =
                    if (st.id.isBlank()) st.name else "${st.name}\n${st.id}"
                return v
            }
        }

        findViewById<Button>(R.id.btnShareSheet).setOnClickListener {
            if (sec.students.isEmpty()) {
                Toast.makeText(this, R.string.no_students, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val f = Export.qrSheetHtml(this, sec)
            Export.share(this, f, "text/html", sec.name + " — QR")
        }
    }
}
