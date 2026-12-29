package org.shenekji.attendance

import android.content.Context
import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.IHTTPSession
import fi.iki.elonen.NanoHTTPD.Method
import fi.iki.elonen.NanoHTTPD.Response
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * A tiny web server that runs on the teacher's phone.
 * Students on the same hotspot / Wi-Fi open the page and sign themselves in.
 * No internet connection is used at any point.
 */
class AttendanceServer(
    private val ctx: Context,
    private val session: Session,
    port: Int = 8080,
    private val onChange: () -> Unit
) : NanoHTTPD(port) {

    override fun serve(sessionHttp: IHTTPSession): Response {
        return try {
            when {
                sessionHttp.uri.startsWith("/submit") -> submit(sessionHttp)
                else -> html(form(null))
            }
        } catch (e: Exception) {
            html(page("<p>خطأ: ${Export.esc(e.message ?: "")}</p>"))
        }
    }

    private fun submit(s: IHTTPSession): Response {
        // For urlencoded POSTs NanoHTTPD puts the fields into parameters after parseBody().
        if (s.method == Method.POST) {
            runCatching { s.parseBody(HashMap<String, String>()) }
        }
        val params: Map<String, String> = s.parameters.mapValues { it.value.firstOrNull().orEmpty() }
        val name = params["name"].orEmpty().trim()
        val sid = params["sid"].orEmpty().trim()
        if (name.isEmpty()) return html(form("الرجاء إدخال الاسم"))

        val ok = Store.mark(ctx, session, name, sid, "WEB")
        onChange()
        val msg = if (ok)
            "<div class=\"ok\">\u2705 تم تسجيل حضورك<br><b>${Export.esc(name)}</b></div>"
        else
            "<div class=\"warn\">\u2139\ufe0f حضورك مسجّل مسبقاً<br><b>${Export.esc(name)}</b></div>"
        return html(page(msg + "<p class=\"small\">يمكنك إغلاق الصفحة الآن.</p>"))
    }

    private fun form(error: String?): String {
        val sec = Store.section(session.sectionId)
        val sb = StringBuilder()
        sb.append("<h1>").append(Export.esc(session.title)).append("</h1>")
        if (sec != null) sb.append("<p class=\"small\">").append(Export.esc(sec.name)).append("</p>")
        if (error != null) sb.append("<div class=\"warn\">").append(Export.esc(error)).append("</div>")
        sb.append("<form method=\"post\" action=\"/submit\">")
        val students = sec?.students.orEmpty()
        if (students.isNotEmpty()) {
            sb.append("<label>اختر اسمك</label><select name=\"name\" required>")
            sb.append("<option value=\"\">— اختر —</option>")
            for (st in students) {
                sb.append("<option value=\"").append(Export.esc(st.name)).append("\">")
                    .append(Export.esc(st.name))
                if (st.id.isNotBlank()) sb.append(" (").append(Export.esc(st.id)).append(")")
                sb.append("</option>")
            }
            sb.append("</select>")
        } else {
            sb.append("<label>الاسم الثلاثي</label>")
            sb.append("<input name=\"name\" required autocomplete=\"name\">")
            sb.append("<label>الرقم الجامعي (اختياري)</label>")
            sb.append("<input name=\"sid\" inputmode=\"numeric\">")
        }
        sb.append("<button type=\"submit\">تسجيل حضوري</button></form>")
        return page(sb.toString())
    }

    private fun page(body: String): String = """<!doctype html>
<html dir="rtl" lang="ar"><head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>تفقّد</title><style>
*{box-sizing:border-box}
body{font-family:system-ui,-apple-system,"Segoe UI",sans-serif;margin:0;padding:24px;
background:#f3f6f4;color:#14231d;display:flex;justify-content:center}
.card{background:#fff;border-radius:16px;padding:22px;max-width:460px;width:100%;
box-shadow:0 6px 24px rgba(0,0,0,.08)}
h1{font-size:20px;margin:0 0 4px}
.small{font-size:13px;color:#5a6b63;margin:0 0 16px}
label{display:block;font-size:14px;font-weight:600;margin:14px 0 6px}
input,select{width:100%;padding:13px;font-size:16px;border:1px solid #c6d2cc;border-radius:10px}
button{width:100%;margin-top:20px;padding:15px;font-size:17px;font-weight:700;border:0;
border-radius:10px;background:#0B6E4F;color:#fff}
.ok{background:#e4f5ec;border:1px solid #0B6E4F;padding:16px;border-radius:12px;
text-align:center;font-size:17px}
.warn{background:#fdf1dc;border:1px solid #c98b17;padding:14px;border-radius:12px;
text-align:center}
footer{margin-top:18px;font-size:12px;color:#7c8c85;text-align:center}
</style></head><body><div class="card">$body
<footer>تفقّد — د. جوزيف جورج شنكجي<br>dr.josephshenekji@gmail.com</footer></div></body></html>"""

    private fun html(s: String): Response =
        NanoHTTPD.newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", s)

    companion object {
        /** First non-loopback IPv4 address: works for Wi-Fi and for the phone's own hotspot. */
        fun localIp(): String? {
            try {
                val ifs = NetworkInterface.getNetworkInterfaces() ?: return null
                val candidates = mutableListOf<Pair<String, String>>()
                for (nif in ifs) {
                    if (!nif.isUp || nif.isLoopback) continue
                    for (addr in nif.inetAddresses) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            candidates.add(nif.name to addr.hostAddress.orEmpty())
                        }
                    }
                }
                // prefer wlan / ap interfaces over cellular (rmnet)
                return candidates.firstOrNull {
                    it.first.startsWith("wlan") || it.first.startsWith("ap") ||
                            it.first.startsWith("swlan") || it.first.startsWith("bridge")
                }?.second ?: candidates.firstOrNull()?.second
            } catch (e: Exception) {
                return null
            }
        }
    }
}
