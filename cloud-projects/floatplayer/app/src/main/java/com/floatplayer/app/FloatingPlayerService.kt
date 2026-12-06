package com.floatplayer.app

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaStyleNotificationHelper
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.floatplayer.app.data.PlayerErrors
import com.floatplayer.app.data.PrefsStore
import com.floatplayer.app.data.SavedVideo
import kotlin.math.max

/**
 * Floating (overlay) video player. Runs as a media-playback foreground service so playback
 * continues while the user is in other apps. The window can be dragged, resized, minimized to
 * a mini player, snapped to screen edges and restored to the full player.
 */
class FloatingPlayerService : Service() {

    companion object {
        const val ACTION_START = "com.floatplayer.app.action.START"
        const val ACTION_TOGGLE = "com.floatplayer.app.action.TOGGLE"
        const val ACTION_STOP = "com.floatplayer.app.action.STOP"
        private const val CHANNEL = "floating_playback"
        private const val NOTIF_ID = 42
    }

    private lateinit var wm: WindowManager
    private lateinit var prefs: PrefsStore
    private lateinit var lp: WindowManager.LayoutParams
    private val handler = Handler(Looper.getMainLooper())

    private var player: ExoPlayer? = null
    private var session: MediaSession? = null
    private var root: FrameLayout? = null
    private var playerView: PlayerView? = null
    private var controls: FrameLayout? = null
    private var miniLayer: FrameLayout? = null
    private var playBtn: ImageButton? = null
    private var miniPlayBtn: ImageButton? = null
    private var muteBtn: ImageButton? = null
    private var seek: SeekBar? = null
    private var timeText: TextView? = null
    private var errorText: TextView? = null

    private var curUri = ""
    private var curTitle = ""
    private var aspect = 9f / 16f
    private var mini = false
    private var normalWidth = 0
    private var controlsVisible = true
    private var logged = false
    private var retry = 0
    private var userSeeking = false
    private var dragging = false
    private var muted = false

    private val red = Color.parseColor("#E53935")

    private val hideRunnable = Runnable { showControls(false) }
    private val ticker = object : Runnable {
        override fun run() {
            updateProgress()
            handler.postDelayed(this, 500)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = PrefsStore(this)
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Floating playback", NotificationManager.IMPORTANCE_LOW))
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(), type)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val uri = intent.getStringExtra("uri")
                if (uri == null) {
                    stopSelf()
                } else {
                    open(uri, intent.getStringExtra("title") ?: "Video", intent.getLongExtra("pos", 0L))
                }
            }
            ACTION_TOGGLE -> togglePlay()
            ACTION_STOP -> stopSelf()
            else -> if (player == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    // ---------------------------------------------------------------- playback

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updatePlayIcons()
            refreshNotification()
            if (isPlaying) {
                scheduleHide()
            } else {
                handler.removeCallbacks(hideRunnable)
                savePosition()
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                aspect = (videoSize.height.toFloat() / (videoSize.width * videoSize.pixelWidthHeightRatio))
                    .coerceIn(0.4f, 2f)
                if (root != null) applySize(if (mini) dp(150) else lp.width)
            }
        }

        override fun onPlaybackStateChanged(state: Int) {
            val p = player ?: return
            when (state) {
                Player.STATE_READY -> {
                    errorText?.visibility = View.GONE
                    retry = 0
                    if (!logged) {
                        logged = true
                        prefs.addHistory(SavedVideo(curUri, curTitle, max(p.duration, 0L), 0L))
                    }
                    updateProgress()
                }
                Player.STATE_ENDED -> {
                    showControls(true)
                    updatePlayIcons()
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            handleError(error)
        }
    }

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val p = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
        p.addListener(listener)
        player = p
        playerView?.player = p
        session = MediaSession.Builder(this, p).setId("float_player_session").build()
        return p
    }

    private fun open(uri: String, title: String, pos: Long) {
        if (root == null) {
            try {
                buildUi()
            } catch (e: Exception) {
                Toast.makeText(this, "Cannot show floating window. Check the overlay permission.", Toast.LENGTH_LONG).show()
                stopSelf()
                return
            }
        }
        savePosition()
        curUri = uri
        curTitle = title
        logged = false
        retry = 0
        errorText?.visibility = View.GONE
        val p = ensurePlayer()
        p.setMediaItem(
            MediaItem.Builder().setUri(uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build()).build()
        )
        p.setPlaybackSpeed(prefs.defaultSpeed)
        p.prepare()
        if (pos > 0) p.seekTo(pos)
        p.playWhenReady = true
        refreshNotification()
        showControls(true)
    }

    private fun togglePlay() {
        val p = player ?: return
        if (p.playbackState == Player.STATE_ENDED) {
            p.seekTo(0)
            p.play()
        } else if (p.isPlaying) p.pause() else p.play()
    }

    private fun savePosition() {
        val p = player ?: return
        if (curUri.isEmpty() || !prefs.rememberPosition) return
        val d = p.duration
        val pos = p.currentPosition
        prefs.setPosition(curUri, if (d > 0 && pos > d - 3000) 0L else pos)
    }

    private fun handleError(e: PlaybackException) {
        val p = player ?: return
        if (e.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
            p.seekToDefaultPosition()
            p.prepare()
            return
        }
        if (PlayerErrors.isNetwork(e) && retry < 3) {
            retry++
            showError("Connection problem. Retrying ($retry/3)...")
            handler.postDelayed({ player?.prepare() }, 2000)
            return
        }
        showError(PlayerErrors.message(e) + "\nTap to retry")
        showControls(true)
    }

    private fun showError(msg: String) {
        errorText?.text = msg
        errorText?.visibility = View.VISIBLE
    }

    // ---------------------------------------------------------------- UI

    @Suppress("DEPRECATION")
    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    private fun screenSize(): Point {
        return if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.currentWindowMetrics.bounds
            Point(b.width(), b.height())
        } else {
            val p = Point()
            wm.defaultDisplay.getRealSize(p)
            p
        }
    }

    private fun iconBtn(ctx: Context, res: Int, sizeDp: Int, bg: Int = 0x80000000.toInt(), onClick: () -> Unit): ImageButton {
        return ImageButton(ctx).apply {
            setImageResource(res)
            setColorFilter(Color.WHITE)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(bg)
            }
            val pad = dp(sizeDp / 4)
            setPadding(pad, pad, pad, pad)
            setOnClickListener {
                onClick()
                scheduleHide()
            }
        }
    }

    private fun buildUi() {
        val ctx: Context = ContextThemeWrapper(this, R.style.Theme_FloatPlayer)
        val screen = screenSize()
        val presets = intArrayOf(200, 280, 360)
        val w = if (prefs.rememberWindow && prefs.floatW > 0) prefs.floatW
        else dp(presets[prefs.floatSize.coerceIn(0, 2)])

        val frame = FrameLayout(ctx)
        frame.background = GradientDrawable().apply {
            setColor(Color.BLACK)
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), 0x33FFFFFF)
        }
        frame.clipToOutline = true
        frame.elevation = dp(8).toFloat()

        val pv = PlayerView(ctx).apply {
            useController = false
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            setShutterBackgroundColor(Color.BLACK)
            setKeepContentOnPlayerReset(true)
        }
        playerView = pv
        frame.addView(pv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val et = TextView(ctx).apply {
            setTextColor(Color.WHITE)
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(0xB3000000.toInt())
            visibility = View.GONE
            setOnClickListener {
                retry = 0
                visibility = View.GONE
                player?.prepare()
            }
        }
        errorText = et
        frame.addView(et, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))

        // ---- full controls
        val c = FrameLayout(ctx).apply { setBackgroundColor(0x66000000) }
        controls = c

        val top = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(4), dp(6), 0)
        }
        val handle = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_drag)
            setColorFilter(0xCCFFFFFF.toInt())
        }
        top.addView(handle, LinearLayout.LayoutParams(dp(28), dp(28)))
        top.addView(View(ctx), LinearLayout.LayoutParams(0, 1, 1f))
        val btnSize = 32
        top.addView(iconBtn(ctx, R.drawable.ic_remove, btnSize) { enterMini() }, LinearLayout.LayoutParams(dp(btnSize), dp(btnSize)).apply { setMargins(dp(3), 0, dp(3), 0) })
        top.addView(iconBtn(ctx, R.drawable.ic_expand, btnSize) { expand() }, LinearLayout.LayoutParams(dp(btnSize), dp(btnSize)).apply { setMargins(dp(3), 0, dp(3), 0) })
        top.addView(iconBtn(ctx, R.drawable.ic_close, btnSize, red) { stopSelf() }, LinearLayout.LayoutParams(dp(btnSize), dp(btnSize)).apply { setMargins(dp(3), 0, 0, 0) })
        c.addView(top, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP))

        val center = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        center.addView(iconBtn(ctx, R.drawable.ic_rewind, 38) { player?.seekBack() }, LinearLayout.LayoutParams(dp(38), dp(38)).apply { setMargins(dp(8), 0, dp(8), 0) })
        val pb = iconBtn(ctx, R.drawable.ic_pause, 50, red) { togglePlay() }
        playBtn = pb
        center.addView(pb, LinearLayout.LayoutParams(dp(50), dp(50)).apply { setMargins(dp(8), 0, dp(8), 0) })
        center.addView(iconBtn(ctx, R.drawable.ic_forward, 38) { player?.seekForward() }, LinearLayout.LayoutParams(dp(38), dp(38)).apply { setMargins(dp(8), 0, dp(8), 0) })
        c.addView(center, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))

        val bottom = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), 0, dp(6), dp(4))
        }
        val mb = iconBtn(ctx, R.drawable.ic_volume_up, 28, 0x00000000) {
            muted = !muted
            player?.volume = if (muted) 0f else 1f
            muteBtn?.setImageResource(if (muted) R.drawable.ic_volume_off else R.drawable.ic_volume_up)
        }
        muteBtn = mb
        bottom.addView(mb, LinearLayout.LayoutParams(dp(28), dp(28)))
        val sb = SeekBar(ctx).apply {
            progressTintList = ColorStateList.valueOf(red)
            thumbTintList = ColorStateList.valueOf(red)
            progressBackgroundTintList = ColorStateList.valueOf(0x55FFFFFF)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, progress: Int, fromUser: Boolean) {
                    if (fromUser) timeText?.text = fmt(progress.toLong()) + " / " + fmt(max(player?.duration ?: 0L, 0L))
                }

                override fun onStartTrackingTouch(s: SeekBar?) {
                    userSeeking = true
                    handler.removeCallbacks(hideRunnable)
                }

                override fun onStopTrackingTouch(s: SeekBar?) {
                    player?.seekTo((s?.progress ?: 0).toLong())
                    userSeeking = false
                    scheduleHide()
                }
            })
        }
        seek = sb
        bottom.addView(sb, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val tv = TextView(ctx).apply {
            setTextColor(Color.WHITE)
            textSize = 10f
            text = "0:00 / 0:00"
        }
        timeText = tv
        bottom.addView(tv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        c.addView(bottom, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply { rightMargin = dp(34) })

        val resize = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_resize)
            setColorFilter(Color.WHITE)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        attachResize(resize)
        c.addView(resize, FrameLayout.LayoutParams(dp(30), dp(30), Gravity.BOTTOM or Gravity.END))
        frame.addView(c, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // ---- mini controls
        val m = FrameLayout(ctx)
        val mpb = iconBtn(ctx, R.drawable.ic_pause, 34, 0x99000000.toInt()) { togglePlay() }
        miniPlayBtn = mpb
        m.addView(mpb, FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER))
        m.addView(
            iconBtn(ctx, R.drawable.ic_close, 24, red) { stopSelf() },
            FrameLayout.LayoutParams(dp(24), dp(24), Gravity.TOP or Gravity.END).apply { setMargins(0, dp(4), dp(4), 0) }
        )
        m.visibility = View.GONE
        miniLayer = m
        frame.addView(m, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // ---- window
        lp = WindowManager.LayoutParams(
            w,
            (w * aspect).toInt(),
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        if (prefs.rememberWindow && prefs.floatX >= 0 && prefs.floatY >= 0) {
            lp.x = prefs.floatX
            lp.y = prefs.floatY
        } else {
            lp.x = screen.x - w - dp(12)
            lp.y = (screen.y * 0.25f).toInt()
        }

        val gd = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
                dragging = true
                lp.x -= distanceX.toInt()
                lp.y -= distanceY.toInt()
                clampPosition()
                updateLayout()
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (mini) exitMini() else showControls(!controlsVisible)
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (!mini) cycleSize()
                return true
            }
        })
        frame.setOnTouchListener { _, ev ->
            gd.onTouchEvent(ev)
            if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
                if (dragging) {
                    dragging = false
                    onDragEnd()
                }
            }
            true
        }

        root = frame
        applySizeNoUpdate(w)
        wm.addView(frame, lp)
        handler.post(ticker)
    }

    private fun attachResize(handle: View) {
        var startW = 0
        var sx = 0f
        var sy = 0f
        handle.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startW = lp.width
                    sx = ev.rawX
                    sy = ev.rawY
                    handler.removeCallbacks(hideRunnable)
                    v.parent.requestDisallowInterceptTouchEvent(true)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - sx
                    val dy = (ev.rawY - sy) / aspect
                    applySize(startW + ((dx + dy) / 2f).toInt())
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    saveGeometry()
                    scheduleHide()
                }
            }
            true
        }
    }

    private fun updateLayout() {
        val r = root ?: return
        try {
            wm.updateViewLayout(r, lp)
        } catch (e: Exception) {
        }
    }

    private fun applySizeNoUpdate(wPx: Int) {
        val s = screenSize()
        var w = wPx.coerceIn(dp(140), max(dp(140), s.x))
        var h = (w * aspect).toInt()
        val maxH = (s.y * 0.85f).toInt()
        if (h > maxH) {
            h = maxH
            w = (h / aspect).toInt()
        }
        lp.width = w
        lp.height = h
        clampPosition()
    }

    private fun applySize(wPx: Int) {
        applySizeNoUpdate(wPx)
        updateLayout()
    }

    private fun clampPosition() {
        val s = screenSize()
        lp.x = lp.x.coerceIn(0, max(0, s.x - lp.width))
        lp.y = lp.y.coerceIn(0, max(0, s.y - lp.height))
    }

    private fun onDragEnd() {
        if (prefs.edgeSnap) {
            val sw = screenSize().x
            val margin = dp(8)
            val target = (if (lp.x + lp.width / 2 < sw / 2) margin else sw - lp.width - margin).coerceAtLeast(0)
            ValueAnimator.ofInt(lp.x, target).apply {
                duration = 180
                addUpdateListener {
                    lp.x = it.animatedValue as Int
                    updateLayout()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        saveGeometry()
                    }
                })
                start()
            }
        } else {
            saveGeometry()
        }
    }

    private fun saveGeometry() {
        if (mini || !prefs.rememberWindow || root == null) return
        prefs.floatX = lp.x
        prefs.floatY = lp.y
        prefs.floatW = lp.width
    }

    private fun cycleSize() {
        val order = listOf(dp(200), dp(280), dp(360))
        val next = order.firstOrNull { it > lp.width + dp(10) } ?: order[0]
        applySize(next)
        saveGeometry()
    }

    private fun enterMini() {
        if (mini) return
        normalWidth = lp.width
        saveGeometry()
        mini = true
        handler.removeCallbacks(hideRunnable)
        controls?.visibility = View.GONE
        miniLayer?.visibility = View.VISIBLE
        applySize(dp(150))
        onDragEnd()
    }

    private fun exitMini() {
        if (!mini) return
        mini = false
        miniLayer?.visibility = View.GONE
        applySize(if (normalWidth > 0) normalWidth else dp(280))
        showControls(true)
    }

    private fun showControls(show: Boolean) {
        controlsVisible = show
        val c = controls ?: return
        if (mini) return
        if (show) {
            c.visibility = View.VISIBLE
            c.animate().alpha(1f).setDuration(150).start()
            scheduleHide()
        } else {
            c.animate().alpha(0f).setDuration(150).withEndAction {
                if (!controlsVisible) c.visibility = View.GONE
            }.start()
        }
    }

    private fun scheduleHide() {
        handler.removeCallbacks(hideRunnable)
        val sec = prefs.autoHideSec
        if (sec > 0 && controlsVisible && !mini && player?.isPlaying == true) {
            handler.postDelayed(hideRunnable, sec * 1000L)
        }
    }

    private fun updatePlayIcons() {
        val playing = player?.isPlaying == true
        val res = if (playing) R.drawable.ic_pause else R.drawable.ic_play
        playBtn?.setImageResource(res)
        miniPlayBtn?.setImageResource(res)
    }

    private fun updateProgress() {
        val p = player ?: return
        if (!controlsVisible || mini) return
        val d = p.duration
        if (d > 0) seek?.max = d.toInt()
        if (!userSeeking) {
            seek?.progress = p.currentPosition.toInt()
            timeText?.text = fmt(p.currentPosition) + " / " + fmt(max(d, 0L))
        }
    }

    private fun fmt(ms: Long): String {
        val s = ms / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
    }

    private fun expand() {
        val pos = player?.currentPosition ?: 0L
        savePosition()
        startActivity(
            Intent(this, PlayerActivity::class.java)
                .setData(Uri.parse(curUri))
                .putExtra("title", curTitle)
                .putExtra("pos", pos)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
        stopSelf()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (root != null) applySize(lp.width)
    }

    // ---------------------------------------------------------------- notification

    private fun buildNotification(): Notification {
        val playing = player?.isPlaying == true
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
        val toggle = PendingIntent.getService(this, 1, Intent(this, FloatingPlayerService::class.java).setAction(ACTION_TOGGLE), flags)
        val stop = PendingIntent.getService(this, 2, Intent(this, FloatingPlayerService::class.java).setAction(ACTION_STOP), flags)
        val b = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_play)
            .setContentTitle(if (curTitle.isEmpty()) "Floating player" else curTitle)
            .setContentText("Floating window is active")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(if (playing) R.drawable.ic_pause else R.drawable.ic_play, if (playing) "Pause" else "Play", toggle)
            .addAction(R.drawable.ic_close, "Close", stop)
        session?.let { b.setStyle(MediaStyleNotificationHelper.MediaStyle(it).setShowActionsInCompactView(0, 1)) }
        return b.build()
    }

    private fun refreshNotification() {
        getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification())
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        savePosition()
        saveGeometry()
        root?.let {
            try {
                wm.removeView(it)
            } catch (e: Exception) {
            }
        }
        root = null
        session?.release()
        session = null
        player?.release()
        player = null
        super.onDestroy()
    }
}
