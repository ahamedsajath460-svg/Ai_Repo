@file:OptIn(ExperimentalMaterial3Api::class)

package com.floatplayer.app

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenLockRotation
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.floatplayer.app.data.PlayerErrors
import com.floatplayer.app.data.PrefsStore
import com.floatplayer.app.data.SavedVideo
import com.floatplayer.app.ui.FPTheme
import com.floatplayer.app.ui.Red
import com.floatplayer.app.ui.formatDuration
import kotlin.math.max
import kotlin.math.roundToInt

/** Full screen video player: ExoPlayer + gestures + Picture-in-Picture + hand-off to the floating window. */
class PlayerActivity : ComponentActivity() {

    companion object {
        private const val ACTION_PIP_TOGGLE = "com.floatplayer.app.PIP_TOGGLE"
    }

    private lateinit var prefs: PrefsStore
    private var player: ExoPlayer? = null
    private var uri = ""
    private var title = ""
    private var startPos = -1L
    private var logged = false
    private var retry = 0
    private val handler = Handler(Looper.getMainLooper())

    private var inPip by mutableStateOf(false)
    private var errorMessage by mutableStateOf<String?>(null)
    private var videoSize by mutableStateOf(VideoSize.UNKNOWN)
    private var isPlayingState by mutableStateOf(false)
    private var tracksTick by mutableIntStateOf(0)
    private var titleState by mutableStateOf("")

    private var brightness = -1f
    private var volAccum = -1f
    private var pipReceiver: BroadcastReceiver? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PrefsStore(this)
        if (!resolveIntent(intent)) {
            Toast.makeText(this, "No video to play", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        createPlayer()
        addOnPictureInPictureModeChangedListener { info: PictureInPictureModeChangedInfo ->
            inPip = info.isInPictureInPictureMode
            if (inPip) registerPipReceiver() else {
                unregisterPipReceiver()
                hideSystemBars()
            }
        }
        setContent {
            FPTheme(charcoal = prefs.theme == 1) { PlayerUI() }
        }
        hideSystemBars()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (resolveIntent(intent)) loadMedia()
    }

    @Suppress("DEPRECATION")
    private fun streamExtra(i: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        else i.getParcelableExtra(Intent.EXTRA_STREAM)

    private fun resolveIntent(i: Intent): Boolean {
        var u: Uri? = i.data
        if (u == null && Intent.ACTION_SEND == i.action) {
            u = streamExtra(i)
            if (u == null) {
                val t = i.getStringExtra(Intent.EXTRA_TEXT)
                val m = t?.let { Regex("https?://\\S+").find(it) }
                u = m?.value?.let { Uri.parse(it) }
            }
        }
        if (u == null) return false
        uri = u.toString()
        title = i.getStringExtra("title") ?: Launch.displayName(this, u)
        titleState = title
        startPos = i.getLongExtra("pos", -1L)
        return true
    }

    // ------------------------------------------------------------ player

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            isPlayingState = isPlaying
            if (inPip) updatePipParams()
        }

        override fun onVideoSizeChanged(size: VideoSize) {
            videoSize = size
        }

        override fun onTracksChanged(tracks: Tracks) {
            tracksTick++
        }

        override fun onPlaybackStateChanged(state: Int) {
            val p = player ?: return
            if (state == Player.STATE_READY) {
                errorMessage = null
                retry = 0
                if (!logged) {
                    logged = true
                    prefs.addHistory(SavedVideo(uri, title, max(p.duration, 0L), 0L))
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val p = player ?: return
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                p.seekToDefaultPosition()
                p.prepare()
                return
            }
            if (PlayerErrors.isNetwork(error) && retry < 3) {
                retry++
                errorMessage = "Connection problem. Retrying ($retry/3)..."
                handler.postDelayed({ player?.prepare() }, 2000)
                return
            }
            errorMessage = PlayerErrors.message(error)
        }
    }

    private fun createPlayer() {
        val p = ExoPlayer.Builder(this)
            .setAudioAttributes(
                androidx.media3.common.AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
        p.addListener(listener)
        player = p
        loadMedia()
    }

    private fun loadMedia() {
        val p = player ?: return
        savePosition()
        errorMessage = null
        retry = 0
        logged = false
        p.setMediaItem(
            MediaItem.Builder().setUri(uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build()).build()
        )
        p.setPlaybackSpeed(prefs.defaultSpeed)
        p.prepare()
        val pos = if (startPos >= 0) startPos else if (prefs.rememberPosition) prefs.getPosition(uri) else 0L
        if (pos > 0) p.seekTo(pos)
        p.playWhenReady = true
    }

    private fun savePosition() {
        val p = player ?: return
        if (uri.isEmpty() || !prefs.rememberPosition) return
        val d = p.duration
        val pos = p.currentPosition
        prefs.setPosition(uri, if (d > 0 && pos > d - 3000) 0L else pos)
    }

    private fun hideSystemBars() {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !inPip) hideSystemBars()
    }

    override fun onStop() {
        super.onStop()
        savePosition()
        if (!prefs.backgroundPlayback && !isChangingConfigurations) player?.pause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        unregisterPipReceiver()
        savePosition()
        player?.release()
        player = null
        super.onDestroy()
    }

    // ------------------------------------------------------------ PiP

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (prefs.autoPip && player?.isPlaying == true && errorMessage == null && !isFinishing) enterPip(false)
    }

    private fun enterPip(showToast: Boolean = true) {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            if (showToast) Toast.makeText(this, "Picture-in-Picture is not supported on this device", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            enterPictureInPictureMode(buildPipParams())
        } catch (e: Exception) {
            if (showToast) Toast.makeText(this, "Cannot enter Picture-in-Picture", Toast.LENGTH_SHORT).show()
        }
    }

    private fun buildPipParams(): PictureInPictureParams {
        val b = PictureInPictureParams.Builder()
        val vs = videoSize
        if (vs.width > 0 && vs.height > 0) {
            val r = (vs.width.toFloat() / vs.height).coerceIn(0.5f, 2.3f)
            b.setAspectRatio(Rational((r * 1000).roundToInt(), 1000))
        }
        b.setActions(listOf(pipAction()))
        return b.build()
    }

    private fun updatePipParams() {
        try {
            setPictureInPictureParams(buildPipParams())
        } catch (e: Exception) {
        }
    }

    private fun pipAction(): RemoteAction {
        val playing = player?.isPlaying == true
        val icon = Icon.createWithResource(this, if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        val pi = PendingIntent.getBroadcast(
            this, 1, Intent(ACTION_PIP_TOGGLE).setPackage(packageName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val label = if (playing) "Pause" else "Play"
        return RemoteAction(icon, label, label, pi)
    }

    private fun registerPipReceiver() {
        if (pipReceiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val p = player ?: return
                if (p.isPlaying) p.pause() else p.play()
            }
        }
        pipReceiver = r
        ContextCompat.registerReceiver(this, r, IntentFilter(ACTION_PIP_TOGGLE), ContextCompat.RECEIVER_NOT_EXPORTED)
        updatePipParams()
    }

    private fun unregisterPipReceiver() {
        pipReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (e: Exception) {
            }
        }
        pipReceiver = null
    }

    // ------------------------------------------------------------ floating hand-off

    private fun switchToFloating() {
        val p = player ?: return
        val pos = p.currentPosition
        if (Launch.floating(this, uri, title, pos)) {
            p.pause()
            savePosition()
            moveTaskToBack(true)
            finish()
        }
    }

    // ------------------------------------------------------------ gestures helpers

    private fun changeBrightness(delta: Float): Int {
        val cur = if (brightness < 0) {
            val b = window.attributes.screenBrightness
            if (b < 0) 0.5f else b
        } else brightness
        brightness = (cur + delta).coerceIn(0.02f, 1f)
        val lp = window.attributes
        lp.screenBrightness = brightness
        window.attributes = lp
        return (brightness * 100).roundToInt()
    }

    private fun changeVolume(delta: Float): Int {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val maxV = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (volAccum < 0) volAccum = am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
        volAccum = (volAccum + delta * maxV).coerceIn(0f, maxV.toFloat())
        am.setStreamVolume(AudioManager.STREAM_MUSIC, volAccum.roundToInt(), 0)
        return (volAccum / maxV * 100).roundToInt()
    }

    private fun resetVolumeAccum() {
        volAccum = -1f
    }

    // ------------------------------------------------------------ UI

    @Composable
    private fun PlayerUI() {
        val p = player ?: return
        var controls by remember { mutableStateOf(true) }
        var bump by remember { mutableIntStateOf(0) }
        var pos by remember { mutableLongStateOf(0L) }
        var dur by remember { mutableLongStateOf(0L) }
        var seeking by remember { mutableStateOf(false) }
        var seekPos by remember { mutableFloatStateOf(0f) }
        var speed by remember { mutableFloatStateOf(p.playbackParameters.speed) }
        var muted by remember { mutableStateOf(false) }
        var hud by remember { mutableStateOf<String?>(null) }
        var menuSpeed by remember { mutableStateOf(false) }
        var menuCc by remember { mutableStateOf(false) }
        var rotLocked by remember { mutableStateOf(false) }
        val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        val playing = isPlayingState
        val err = errorMessage
        val vs = videoSize
        @Suppress("UNUSED_VARIABLE") val tt = tracksTick

        LaunchedEffect(Unit) {
            while (true) {
                if (!seeking) {
                    pos = p.currentPosition
                    dur = max(p.duration, 0L)
                }
                kotlinx.coroutines.delay(400)
            }
        }
        LaunchedEffect(controls, playing, bump) {
            val s = prefs.autoHideSec
            if (controls && playing && s > 0) {
                kotlinx.coroutines.delay(s * 1000L)
                controls = false
            }
        }
        LaunchedEffect(hud) {
            if (hud != null) {
                kotlinx.coroutines.delay(900)
                hud = null
            }
        }

        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(
                factory = { c ->
                    PlayerView(c).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        this.player = p
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (!inPip) {
                Row(Modifier.fillMaxSize()) {
                    for (left in listOf(true, false)) {
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .pointerInput(left) {
                                    detectTapGestures(
                                        onTap = {
                                            controls = !controls
                                            bump++
                                        },
                                        onDoubleTap = {
                                            if (left) {
                                                p.seekBack()
                                                hud = "-10 s"
                                            } else {
                                                p.seekForward()
                                                hud = "+10 s"
                                            }
                                        }
                                    )
                                }
                                .pointerInput(left) {
                                    detectVerticalDragGestures(
                                        onDragStart = { resetVolumeAccum() }
                                    ) { change, dragAmount ->
                                        change.consume()
                                        val d = -dragAmount / size.height * 1.2f
                                        hud = if (left) "Brightness " + changeBrightness(d) + "%"
                                        else "Volume " + changeVolume(d) + "%"
                                    }
                                }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = controls && !inPip && err == null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(Modifier.fillMaxSize()) {
                    // top bar
                    Row(
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                            .statusBarsPadding()
                            .displayCutoutPadding()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { finish() }) { Icon(Icons.Rounded.ArrowBack, "Back", tint = Color.White) }
                        Column(Modifier.weight(1f)) {
                            Text(titleState, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                            if (vs.width > 0) {
                                Text("${vs.width} x ${vs.height}", color = Color(0xFFBBBBBB), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Box {
                            IconButton(onClick = { menuCc = true; bump++ }) { Icon(Icons.Rounded.ClosedCaption, "Subtitles", tint = Color.White) }
                            DropdownMenu(expanded = menuCc, onDismissRequest = { menuCc = false }) {
                                val groups = p.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                                if (groups.isEmpty()) {
                                    DropdownMenuItem(text = { Text("No subtitles available") }, enabled = false, onClick = {})
                                } else {
                                    DropdownMenuItem(text = { Text("Off") }, onClick = {
                                        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                                        menuCc = false
                                    })
                                    groups.forEachIndexed { idx, g ->
                                        val lang = g.getTrackFormat(0).language
                                        val label = if (lang.isNullOrBlank() || lang == "und") "Track ${idx + 1}"
                                        else java.util.Locale(lang).displayLanguage
                                        DropdownMenuItem(text = { Text(label + if (g.isSelected) "  (on)" else "") }, onClick = {
                                            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                                .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, 0)).build()
                                            menuCc = false
                                        })
                                    }
                                }
                            }
                        }
                        IconButton(onClick = { enterPip() }) { Icon(Icons.Rounded.PictureInPictureAlt, "Picture in picture", tint = Color.White) }
                        IconButton(onClick = { switchToFloating() }) { Icon(Icons.Rounded.Layers, "Floating window", tint = Color.White) }
                    }

                    // centre controls
                    Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { p.seekBack(); bump++ }, modifier = Modifier.size(56.dp)) {
                            Icon(Icons.Rounded.Replay10, "Rewind 10 seconds", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                        Spacer(Modifier.width(20.dp))
                        FilledIconButton(
                            onClick = {
                                if (p.playbackState == Player.STATE_ENDED) {
                                    p.seekTo(0)
                                    p.play()
                                } else if (p.isPlaying) p.pause() else p.play()
                                bump++
                            },
                            modifier = Modifier.size(68.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Red, contentColor = Color.White)
                        ) {
                            Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", modifier = Modifier.size(40.dp))
                        }
                        Spacer(Modifier.width(20.dp))
                        IconButton(onClick = { p.seekForward(); bump++ }, modifier = Modifier.size(56.dp)) {
                            Icon(Icons.Rounded.Forward10, "Forward 10 seconds", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                    }

                    // bottom bar
                    Column(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                            .navigationBarsPadding()
                            .displayCutoutPadding()
                            .padding(horizontal = 12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(formatDuration(if (seeking) seekPos.toLong() else pos), color = Color.White, style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = (if (seeking) seekPos else pos.toFloat()).coerceIn(0f, max(dur, 1L).toFloat()),
                                onValueChange = {
                                    seeking = true
                                    seekPos = it
                                    bump++
                                },
                                onValueChangeFinished = {
                                    p.seekTo(seekPos.toLong())
                                    pos = seekPos.toLong()
                                    seeking = false
                                },
                                valueRange = 0f..max(dur, 1L).toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = Red,
                                    activeTrackColor = Red,
                                    inactiveTrackColor = Color(0x55FFFFFF)
                                ),
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                            )
                            Text(formatDuration(dur), color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                TextButton(onClick = { menuSpeed = true; bump++ }) {
                                    Text(speedLabel(speed) + "x", color = Color.White)
                                }
                                DropdownMenu(expanded = menuSpeed, onDismissRequest = { menuSpeed = false }) {
                                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { s ->
                                        DropdownMenuItem(text = { Text(speedLabel(s) + "x" + if (s == speed) "  (current)" else "") }, onClick = {
                                            speed = s
                                            p.setPlaybackSpeed(s)
                                            menuSpeed = false
                                        })
                                    }
                                }
                            }
                            IconButton(onClick = {
                                muted = !muted
                                p.volume = if (muted) 0f else 1f
                                bump++
                            }) {
                                Icon(if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp, "Mute", tint = Color.White)
                            }
                            IconButton(onClick = {
                                rotLocked = !rotLocked
                                requestedOrientation = if (rotLocked) ActivityInfo.SCREEN_ORIENTATION_LOCKED
                                else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                hud = if (rotLocked) "Rotation locked" else "Auto rotate"
                            }) {
                                Icon(if (rotLocked) Icons.Rounded.ScreenLockRotation else Icons.Rounded.ScreenRotation, "Rotation", tint = Color.White)
                            }
                            IconButton(onClick = {
                                requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                                else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                bump++
                            }) {
                                Icon(if (landscape) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, "Fullscreen", tint = Color.White)
                            }
                        }
                    }
                }
            }

            hud?.let {
                Text(
                    it,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xCC000000))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (err != null && !inPip) {
                Column(
                    Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.ErrorOutline, null, tint = Red, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(err, color = Color.White, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = {
                            errorMessage = null
                            retry = 0
                            p.prepare()
                        }) { Text("Retry") }
                        OutlinedButton(onClick = { finish() }) { Text("Close") }
                    }
                }
            }
        }
    }

    private fun speedLabel(s: Float): String = if (s % 1f == 0f) s.toInt().toString() else s.toString()
}
