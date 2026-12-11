package com.arn.scrobble.widget

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.graphics.drawable.toBitmap
import co.touchlab.kermit.Logger
import com.arn.scrobble.R
import java.io.File

class AppWidgetImageProvider : ContentProvider() {

    private fun imagePlaceholder(ctx: Context): ParcelFileDescriptor? {
        // load the placeholder vector, render it to a bitmap, write to a temp file and return its descriptor
        val cachedFile = ctx.cacheDir.resolve("widget/placeholder.png")

        if (!cachedFile.exists()) {
            cachedFile.parentFile?.mkdirs()
            val placeholderDrawable = ctx.getDrawable(R.drawable.vd_album) ?: return null
            val bitmap = placeholderDrawable.toBitmap()
            // write atomically
            val tmpFile = File.createTempFile("placeholder", ".tmp", cachedFile.parentFile)
            tmpFile.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (!tmpFile.renameTo(cachedFile)) {
                tmpFile.delete()
            }
        }

        return ParcelFileDescriptor.open(cachedFile, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val ctx = context ?: return null

        if (mode != "r") return null

        // don't crash the whole process
        return try {
            openImage(ctx, uri)
        } catch (e: Exception) {
            Logger.d(e) { "openFile failed" }
            null
        }
    }

    private fun openImage(ctx: Context, uri: Uri): ParcelFileDescriptor? {
        // content://<authority>/image/<widgetId>/<index>
        val segments = uri.pathSegments
        if (segments.size != 3 || segments[0] != "image")
            return null

        return imagePlaceholder(ctx)
    }

    // Unused but required overrides
    override fun onCreate() = true
    override fun getType(uri: Uri) = "image/*"
    override fun query(u: Uri, p: Array<String>?, s: String?, sA: Array<String>?, so: String?) =
        null

    override fun insert(u: Uri, v: ContentValues?) = null
    override fun delete(u: Uri, s: String?, sA: Array<String>?) = 0
    override fun update(u: Uri, v: ContentValues?, s: String?, sA: Array<String>?) = 0
}