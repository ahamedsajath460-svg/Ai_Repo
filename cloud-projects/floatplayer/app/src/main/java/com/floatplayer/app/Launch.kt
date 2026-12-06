package com.floatplayer.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.floatplayer.app.data.PrefsStore

fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

object Launch {
    fun hasOverlay(ctx: Context) = Settings.canDrawOverlays(ctx)

    fun play(ctx: Context, uri: String, title: String) {
        ctx.startActivity(
            Intent(ctx, PlayerActivity::class.java)
                .setData(Uri.parse(uri))
                .putExtra("title", title)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }

    /** Starts the floating window. Returns false if the overlay permission is missing. */
    fun floating(ctx: Context, uri: String, title: String, pos: Long = -1L): Boolean {
        if (!hasOverlay(ctx)) {
            Toast.makeText(ctx, "Allow \"Display over other apps\" for Float Player", Toast.LENGTH_LONG).show()
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return false
        }
        val prefs = PrefsStore(ctx)
        val start = if (pos >= 0) pos else if (prefs.rememberPosition) prefs.getPosition(uri) else 0L
        val i = Intent(ctx, FloatingPlayerService::class.java)
            .setAction(FloatingPlayerService.ACTION_START)
            .putExtra("uri", uri)
            .putExtra("title", title)
            .putExtra("pos", start)
        ContextCompat.startForegroundService(ctx, i)
        return true
    }

    /** Start floating window and send the app to the background so the other app is visible. */
    fun floatAndHide(ctx: Context, uri: String, title: String) {
        if (floating(ctx, uri, title)) ctx.findActivity()?.moveTaskToBack(true)
    }

    fun displayName(ctx: Context, uri: Uri): String {
        try {
            if (uri.scheme == "content") {
                ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) {
                        val n = it.getString(0)
                        if (!n.isNullOrBlank()) return n.substringBeforeLast('.')
                    }
                }
            }
        } catch (e: Exception) {
        }
        return uri.lastPathSegment?.substringBeforeLast('.') ?: "Video"
    }
}
