package io.github.mbasonny.moniptv.player

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import io.github.mbasonny.moniptv.PlayQueue
import io.github.mbasonny.moniptv.Services
import io.github.mbasonny.moniptv.data.Channel
import io.github.mbasonny.moniptv.domain.Zapper
import io.github.mbasonny.moniptv.ui.Accent
import io.github.mbasonny.moniptv.ui.Accent2
import io.github.mbasonny.moniptv.ui.AtvLogo
import io.github.mbasonny.moniptv.ui.AutereTheme
import io.github.mbasonny.moniptv.ui.Ink
import io.github.mbasonny.moniptv.ui.Mute
import io.github.mbasonny.moniptv.ui.Surface2
import io.github.mbasonny.moniptv.ui.focusBorder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Lecteur AutereTv : commandes à l'écran (précédent, lecture, suivant, muet, format, plein écran, favori). */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PlayerActivity : ComponentActivity() {
    private var player by mutableStateOf<ExoPlayer?>(null)
    private lateinit var zapper: Zapper
    private val channels get() = PlayQueue.channels
    private var index by mutableIntStateOf(0)
    private var controls by mutableStateOf(true)
    private var touch by mutableIntStateOf(0)       // relance le minuteur de masquage
    private var buffering by mutableStateOf(true)
    private var playing by mutableStateOf(false)
    private var muted by mutableStateOf(false)
    private var unavailable by mutableStateOf(false)
    private var resize by mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT)
    private var landscape by mutableStateOf(false)
    private var recorded = false
    private val isTv by lazy { packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) }
    private val http by lazy { Services.get(this).http.newBuilder().connectTimeout(5, TimeUnit.SECONDS).build() }
    private val retry = Runnable { player?.prepare() }
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (channels.isEmpty()) { finish(); return }
        zapper = Zapper(channels.size, savedInstanceState?.getInt("index") ?: intent.getIntExtra("index", 0))
        index = zapper.index
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { AutereTheme { PlayerScreen() } }
    }

    override fun onStart() {
        super.onStart()
        if (channels.isEmpty()) return
        player = ExoPlayer.Builder(this)
            .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(15_000, 50_000, 2_500, 5_000).build())
            .build().also { it.addListener(listener); it.volume = if (muted) 0f else 1f }
        zap(zapper.index)
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacksAndMessages(null)
        player?.release()
        player = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::zapper.isInitialized) outState.putInt("index", zapper.index)
    }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            buffering = state == Player.STATE_BUFFERING
            if (state == Player.STATE_READY) {
                zapper.onPlaying(); unavailable = false
                if (!recorded) {
                    recorded = true
                    val c = channels[zapper.index]
                    lifecycleScope.launch { Services.get(this@PlayerActivity).prefs.addRecent(c) }
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }

        override fun onPlayerError(error: PlaybackException) {
            val p = player ?: return
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW && zapper.onError()) {
                p.seekToDefaultPosition(); p.prepare(); return
            }
            if (zapper.onError()) handler.postDelayed(retry, 2_000)
            else { buffering = false; unavailable = true; controls = true }
        }
    }

    private fun zap(i: Int) {
        val p = player ?: return
        handler.removeCallbacks(retry)
        index = i; unavailable = false; recorded = false; buffering = true
        val c = channels[i]
        val ds = OkHttpDataSource.Factory(http).apply {
            setUserAgent(c.userAgent ?: DEFAULT_UA)
            c.referrer?.let { setDefaultRequestProperties(mapOf("Referer" to it)) }
        }
        val item = MediaItem.Builder().setUri(c.url).apply {
            if (c.url.contains(".m3u8", ignoreCase = true)) setMimeType(MimeTypes.APPLICATION_M3U8)
        }.build()
        p.setMediaSource(DefaultMediaSourceFactory(ds).setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(1)).createMediaSource(item))
        p.playWhenReady = true
        p.prepare()
        showControls()
    }

    private fun next() = zap(zapper.next())
    private fun previous() = zap(zapper.previous())
    private fun showControls() { controls = true; touch++ }
    private fun togglePlay() { player?.let { if (it.isPlaying) it.pause() else it.play() }; showControls() }
    private fun toggleMute() { muted = !muted; player?.volume = if (muted) 0f else 1f; showControls() }
    private fun cycleResize() {
        resize = when (resize) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        showControls()
    }
    private fun toggleFullscreen() {
        landscape = !landscape
        requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        showControls()
    }

    /** Commandes masquées : haut/bas zappe, OK affiche les commandes. Commandes visibles : navigation normale. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_MEDIA_NEXT -> { next(); return true }
                KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_MEDIA_PREVIOUS -> { previous(); return true }
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> { togglePlay(); return true }
            }
            if (!controls) when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_UP -> { next(); return true }
                KeyEvent.KEYCODE_DPAD_DOWN -> { previous(); return true }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_INFO -> { showControls(); return true }
            }
            touch++
        }
        return super.dispatchKeyEvent(event)
    }

    @Composable
    private fun PlayerScreen() {
        val favorites by Services.get(this).prefs.favorites.collectAsState(initial = emptyList())
        val c: Channel = channels[index]
        val isFav = favorites.any { it.key == c.key }
        val playFocus = remember { FocusRequester() }
        BackHandler(enabled = controls && !unavailable) { controls = false }
        LaunchedEffect(controls, touch, unavailable) {
            if (controls) { runCatching { playFocus.requestFocus() } }
            if (controls && !unavailable) { delay(5_000); controls = false }
        }

        Box(
            Modifier.fillMaxSize().background(Color.Black)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { if (controls) controls = false else showControls() },
        ) {
            AndroidView(
                factory = { ctx -> PlayerView(ctx).apply { useController = false; setShutterBackgroundColor(android.graphics.Color.BLACK) } },
                update = { it.player = player; it.resizeMode = resize },
                modifier = Modifier.fillMaxSize(),
            )
            if (buffering && !unavailable) CircularProgressIndicator(color = Accent, modifier = Modifier.align(Alignment.Center).size(56.dp))
            if (unavailable) Column(
                Modifier.align(Alignment.Center).background(Color(0xE6161B2C), RoundedCornerShape(16.dp)).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Chaîne indisponible pour le moment", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("Passe à la chaîne suivante ou précédente.", color = Mute, fontSize = 14.sp)
            }

            AnimatedVisibility(controls, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize()) {
                    // Barre du haut
                    Row(
                        Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CtrlButton(Icons.AutoMirrored.Rounded.ArrowBack, "Retour", 44.dp) { finish() }
                        Spacer(Modifier.width(12.dp))
                        AtvLogo(32.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${index + 1} / ${channels.size} · ${c.group}", color = Mute, fontSize = 13.sp)
                        }
                        Text("● EN DIRECT", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.background(Accent2, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                    // Commandes centrales
                    Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                        CtrlButton(Icons.Rounded.SkipPrevious, "Chaîne précédente", 60.dp) { previous() }
                        CtrlButton(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Lecture / pause", 80.dp, primary = true, modifier = Modifier.focusRequester(playFocus)) { togglePlay() }
                        CtrlButton(Icons.Rounded.SkipNext, "Chaîne suivante", 60.dp) { next() }
                    }
                    // Barre du bas
                    Row(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CtrlButton(if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, if (muted) "Activer le son" else "Couper le son", 48.dp) { toggleMute() }
                        CtrlButton(Icons.Rounded.AspectRatio, "Format de l'image", 48.dp) { cycleResize() }
                        if (!isTv) CtrlButton(if (landscape) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, "Plein écran", 48.dp) { toggleFullscreen() }
                        CtrlButton(if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder, "Favori", 48.dp, tint = if (isFav) Accent else Ink) {
                            lifecycleScope.launch { Services.get(this@PlayerActivity).prefs.toggleFavorite(c) }; showControls()
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            when (resize) { AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Zoom"; AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Étiré"; else -> "Ajusté" } +
                                if (isTv) " · ▲▼ quand les commandes sont masquées : zapper" else "",
                            color = Mute, fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun CtrlButton(icon: ImageVector, label: String, size: Dp, primary: Boolean = false, tint: Color = Ink, modifier: Modifier = Modifier, onClick: () -> Unit) {
        Box(
            modifier.focusBorder(100).size(size)
                .background(if (primary) Accent else Surface2.copy(alpha = 0.85f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, label, tint = if (primary) Color.Black else tint, modifier = Modifier.size(size * 0.55f)) }
    }

    companion object {
        private const val DEFAULT_UA = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"

        fun start(context: Context, index: Int) =
            context.startActivity(Intent(context, PlayerActivity::class.java).putExtra("index", index))
    }
}
