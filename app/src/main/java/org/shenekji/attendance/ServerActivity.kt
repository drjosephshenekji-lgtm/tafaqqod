package org.shenekji.attendance

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/** Students-scan-my-QR mode: the phone hosts the sign-in page on the local network. */
class ServerActivity : AppCompatActivity() {

    private var server: AttendanceServer? = null
    private lateinit var session: Session
    private lateinit var list: ListView
    private lateinit var tvCount: TextView
    private val ui = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { refresh(); ui.postDelayed(this, 1500) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_server)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Store.load(this)
        val s = Store.session(intent.getStringExtra("sessionId"))
        if (s == null) { finish(); return }
        session = s
        title = session.title

        list = findViewById(R.id.list)
        tvCount = findViewById(R.id.tvCount)
        val ivQr = findViewById<ImageView>(R.id.ivQr)
        val tvUrl = findViewById<TextView>(R.id.tvUrl)

        val ip = AttendanceServer.localIp()
        if (ip == null) {
            Toast.makeText(this, R.string.no_wifi, Toast.LENGTH_LONG).show()
            tvUrl.setText(R.string.no_wifi)
        } else {
            var port = 8080
            var started = false
            while (!started && port < 8090) {
                try {
                    val srv = AttendanceServer(this, session, port) { ui.post { refresh() } }
                    srv.start(NANO_TIMEOUT, false)
                    server = srv
                    started = true
                } catch (e: Exception) {
                    port++
                }
            }
            if (started) {
                val url = "http://$ip:$port/"
                tvUrl.text = url
                ivQr.setImageBitmap(Qr.bitmap(url, 700))
            } else {
                tvUrl.text = getString(R.string.no_wifi)
            }
        }

        findViewById<Button>(R.id.btnStop).setOnClickListener { finish() }
        refresh()
    }

    private fun refresh() {
        tvCount.text = getString(R.string.present_count, session.records.size)
        list.adapter = ArrayAdapter(
            this, android.R.layout.simple_list_item_1,
            ArrayList(session.records).reversed().map {
                "${it.name}${if (it.studentId.isBlank()) "" else " — " + it.studentId}" +
                        "   (${Store.fmtTime(it.time)})"
            }
        )
    }

    override fun onStart() {
        super.onStart()
        ui.postDelayed(tick, 1500)
    }

    override fun onStop() {
        super.onStop()
        ui.removeCallbacks(tick)
    }

    override fun onDestroy() {
        super.onDestroy()
        server?.stop()
        server = null
    }

    companion object {
        private const val NANO_TIMEOUT = 10000
    }
}
