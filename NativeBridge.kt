package com.noor.camera

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * جسر JavaScript ← أندرويد لحفظ الصور والفيديو في المعرض.
 * (روابط blob:/download لا تعمل داخل WebView، فتصل الملفات على دفعات base64.)
 */
class NativeBridge(private val ctx: Context) {

    private val ui = Handler(Looper.getMainLooper())
    private var out: OutputStream? = null
    private var uri: Uri? = null
    private var file: File? = null
    private var mime = "application/octet-stream"

    private fun toast(m: String) = ui.post { Toast.makeText(ctx, m, Toast.LENGTH_SHORT).show() }

    @JavascriptInterface
    fun begin(name: String, mimeType: String): Boolean {
        abort()
        return try {
            mime = mimeType.substringBefore(';').trim().ifEmpty { "application/octet-stream" }
            val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val kind = when {
                mime.startsWith("image/") -> 0
                mime.startsWith("video/") -> 1
                else -> 2
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rel = when (kind) { 0 -> "Pictures/Noor"; 1 -> "Movies/Noor"; else -> "Download/Noor" }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, safe)
                    put(MediaStore.MediaColumns.MIME_TYPE, mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, rel)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val coll = when (kind) {
                    0 -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    1 -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    else -> MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                }
                uri = ctx.contentResolver.insert(coll, values)
                out = uri?.let { ctx.contentResolver.openOutputStream(it) }
            } else {
                val base = when (kind) {
                    0 -> Environment.DIRECTORY_PICTURES
                    1 -> Environment.DIRECTORY_MOVIES
                    else -> Environment.DIRECTORY_DOWNLOADS
                }
                val dir = File(Environment.getExternalStoragePublicDirectory(base), "Noor").apply { mkdirs() }
                file = File(dir, safe)
                out = FileOutputStream(file)
            }
            out != null
        } catch (e: Exception) {
            abort()
            false
        }
    }

    @JavascriptInterface
    fun chunk(b64: String) {
        out?.write(Base64.decode(b64, Base64.DEFAULT))
    }

    @JavascriptInterface
    fun end() {
        try {
            out?.flush(); out?.close()
            out = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                uri?.let {
                    val v = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    ctx.contentResolver.update(it, v, null, null)
                }
            } else {
                file?.let { MediaScannerConnection.scanFile(ctx, arrayOf(it.absolutePath), arrayOf(mime), null) }
            }
            toast("تم الحفظ في المعرض")
        } catch (e: Exception) {
            toast("تعذّر الحفظ")
        } finally {
            uri = null; file = null
        }
    }

    @JavascriptInterface
    fun abort() {
        try { out?.close() } catch (_: Exception) {}
        out = null
        try { uri?.let { ctx.contentResolver.delete(it, null, null) } } catch (_: Exception) {}
        try { file?.delete() } catch (_: Exception) {}
        uri = null; file = null
    }
}
