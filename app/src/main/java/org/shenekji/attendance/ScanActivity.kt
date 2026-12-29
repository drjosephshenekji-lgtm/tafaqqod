package org.shenekji.attendance

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.zxing.ResultPoint
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.DecoratedBarcodeView

/** Teacher-scans-students mode: fully offline, one device, no network at all. */
class ScanActivity : AppCompatActivity() {

    private lateinit var barcode: DecoratedBarcodeView
    private lateinit var tvStatus: TextView
    private lateinit var session: Session
    private var lastText = ""
    private var lastAt = 0L

    private val askCamera = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) barcode.resume()
        else { Toast.makeText(this, R.string.camera_needed, Toast.LENGTH_LONG).show(); finish() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_scan)
        Store.load(this)
        val s = Store.session(intent.getStringExtra("sessionId"))
        if (s == null) { finish(); return }
        session = s
        title = session.title

        barcode = findViewById(R.id.barcode)
        tvStatus = findViewById(R.id.tvStatus)
        barcode.setStatusText(getString(R.string.scan_hint))
        updateCount()

        findViewById<Button>(R.id.btnFinish).setOnClickListener {
            startActivity(
                Intent(this, SessionActivity::class.java).putExtra("sessionId", session.id)
            )
            finish()
        }

        barcode.decodeContinuous(object : BarcodeCallback {
            override fun barcodeResult(result: BarcodeResult) {
                handle(result.text ?: return)
            }
            override fun possibleResultPoints(resultPoints: MutableList<ResultPoint>?) {}
        })
    }

    private fun handle(text: String) {
        val now = System.currentTimeMillis()
        if (text == lastText && now - lastAt < 2500) return
        lastText = text; lastAt = now

        val parts = text.split('|')
        if (parts.size < 4 || parts[0] != "TFQ1") {
            tvStatus.text = getString(R.string.unknown_qr)
            return
        }
        val studentId = parts[2]
        val name = parts.drop(3).joinToString("|")
        feedback()
        val ok = Store.mark(this, session, name, studentId, "QR")
        tvStatus.text =
            if (ok) getString(R.string.marked, name) else getString(R.string.already_marked, name)
        updateCount()
    }

    /** Short beep + vibration, using framework APIs only (no extra dependency). */
    private fun feedback() {
        runCatching {
            android.media.ToneGenerator(
                android.media.AudioManager.STREAM_NOTIFICATION, 80
            ).startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 150)
        }
        runCatching {
            val v = getSystemService(Context.VIBRATOR_SERVICE) as android.os.Vibrator
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                v.vibrate(android.os.VibrationEffect.createOneShot(90, 120))
            } else {
                @Suppress("DEPRECATION") v.vibrate(90)
            }
        }
    }

    private fun updateCount() {
        barcode.setStatusText(
            getString(R.string.present_count, session.records.size) + " · " +
                    getString(R.string.scan_hint)
        )
    }

    override fun onResume() {
        super.onResume()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) barcode.resume() else askCamera.launch(Manifest.permission.CAMERA)
    }

    override fun onPause() {
        super.onPause()
        barcode.pause()
    }
}
