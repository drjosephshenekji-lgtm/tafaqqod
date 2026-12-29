package org.shenekji.attendance

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

object Export {

    /** Shown at the bottom of everything the app produces. */
    const val CREDIT = "تفقّد — إعداد د. جوزيف جورج شنكجي · dr.josephshenekji@gmail.com"

    private fun sharedDir(ctx: Context): File {
        val d = File(ctx.cacheDir, "shared")
        if (!d.exists()) d.mkdirs()
        return d
    }

    private fun safe(s: String): String =
        s.replace(Regex("[^\\p{L}\\p{N} _-]"), "_").trim().ifBlank { "attendance" }

    /** CSV with a UTF-8 BOM so Arabic opens correctly in Excel. */
    fun sessionCsv(ctx: Context, session: Session): File {
        val sec = Store.section(session.sectionId)
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.append("#,الاسم,الرقم الجامعي,وقت الحضور,الطريقة\n")
        session.records.forEachIndexed { i, r ->
            sb.append(i + 1).append(',')
                .append(csv(r.name)).append(',')
                .append(csv(r.studentId)).append(',')
                .append(csv(Store.fmt(r.time))).append(',')
                .append(csv(r.method)).append('\n')
        }
        sb.append("\n")
        sb.append(csv("الشعبة")).append(',').append(csv(sec?.name ?: "-")).append('\n')
        sb.append(csv("الجلسة")).append(',').append(csv(session.title)).append('\n')
        sb.append(csv("عدد الحاضرين")).append(',').append(session.records.size).append('\n')
        sec?.let {
            if (it.students.isNotEmpty()) {
                sb.append(csv("من أصل")).append(',').append(it.students.size).append('\n')
            }
        }
        sb.append('\n')
        sb.append(csv(CREDIT)).append('\n')
        val f = File(sharedDir(ctx), safe(session.title) + ".csv")
        f.writeText(sb.toString(), Charsets.UTF_8)
        return f
    }

    /** Printable HTML page with every student's QR code. */
    fun qrSheetHtml(ctx: Context, section: Section): File {
        val sb = StringBuilder()
        sb.append("<!doctype html><html dir=\"rtl\" lang=\"ar\"><head><meta charset=\"utf-8\">")
        sb.append("<title>").append(esc(section.name)).append("</title><style>")
        sb.append("body{font-family:sans-serif;margin:16px}")
        sb.append(".g{display:flex;flex-wrap:wrap;gap:10px}")
        sb.append(".c{border:1px solid #999;border-radius:8px;padding:8px;width:170px;text-align:center;page-break-inside:avoid}")
        sb.append(".c img{width:150px;height:150px}.n{font-size:13px;font-weight:bold;margin-top:4px}")
        sb.append(".i{font-size:11px;color:#555}h1{font-size:18px}</style></head><body>")
        sb.append("<h1>").append(esc(section.name)).append("</h1><div class=\"g\">")
        for (s in section.students) {
            val payload = Store.qrPayload(section.id, s)
            val b64 = Img.pngBase64(Qr.bitmap(payload, 300))
            sb.append("<div class=\"c\"><img src=\"data:image/png;base64,").append(b64).append("\">")
            sb.append("<div class=\"n\">").append(esc(s.name)).append("</div>")
            if (s.id.isNotBlank()) sb.append("<div class=\"i\">").append(esc(s.id)).append("</div>")
            sb.append("</div>")
        }
        sb.append("</div>")
        sb.append("<p style=\"font-size:12px;color:#666;margin-top:18px\">")
        sb.append(esc(CREDIT)).append("</p>")
        sb.append("</body></html>")
        val f = File(sharedDir(ctx), safe(section.name) + "_QR.html")
        f.writeText(sb.toString(), Charsets.UTF_8)
        return f
    }

    fun share(ctx: Context, file: File, mime: String, subject: String) {
        val uri: Uri = FileProvider.getUriForFile(
            ctx, ctx.packageName + ".fileprovider", file
        )
        val i = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, subject))
    }

    private fun csv(s: String): String =
        if (s.contains(',') || s.contains('"') || s.contains('\n'))
            "\"" + s.replace("\"", "\"\"") + "\"" else s

    fun esc(s: String): String = s
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;")
}
