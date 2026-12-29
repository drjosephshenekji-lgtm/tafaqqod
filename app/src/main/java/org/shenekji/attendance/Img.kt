package org.shenekji.attendance

import android.graphics.Bitmap
import android.util.Base64
import java.io.ByteArrayOutputStream

object Img {
    fun pngBase64(bmp: Bitmap): String {
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
