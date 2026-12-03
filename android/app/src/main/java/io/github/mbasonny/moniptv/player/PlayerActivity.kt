package io.github.mbasonny.moniptv.player

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.ComponentActivity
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
import kotlin.math.abs
import kotlinx.coroutines.launch

/** Lecteur plein écran : haut/bas (ou glisser) = chaîne suivante/précédente, OK (ou toucher) = infos. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PlayerActivity : ComponentActivity() {
    private lateinit var view: PlayerView
    private lateinit var info: TextView
    private lateinit var spinner: ProgressBar
    private var player: ExoPlayer? = null
    private lateinit var zapper: Zapper
    private val channels get() = PlayQueue.channels
    private val handler = Handler(Looper.getMainLooper())
    private val hideInfo = Runnable { info.animate().alpha(0f).setDuration(300).start() }
    private val retry = Runnable { player?.prepare() }
    private val playerHttp by lazy {
        Services.get(this).http.newBuilder().connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS).build()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (channels.isEmpty()) { finish(); return }
        zapper = Zapper(channels.size, savedInstanceState?.getInt("index") ?: intent.getIntExtra("index", 0))

        view = PlayerView(this).apply {
            useController = false
            keepScreenOn = true
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            setShutterBackgroundColor(Color.BLACK)
        }
        info = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setBackgroundColor(0xCC0B1F4B.toInt())
            setPadding(40, 24, 40, 24)
        }
        spinner = ProgressBar(this)
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(view, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(spinner, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.CENTER))
            addView(info, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply { setMargins(48, 0, 48, 48) })
        })

        val gestures = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapUp(e: MotionEvent): Boolean { showInfo(); return true }
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (abs(vy) > abs(vx) && abs(vy) > 800) { if (vy < 0) zap(zapper.next()) else zap(zapper.previous()); return true }
                return false
            }
        })
        view.setOnTouchListener { _, ev -> gestures.onTouchEvent(ev) }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onStart() {
        super.onStart()
        if (channels.isEmpty()) return
        player = ExoPlayer.Builder(this)
            .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(15_000, 50_000, 2_500, 5_000).build())
            .build().also { p ->
                view.player = p
                p.addListener(listener)
            }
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
        outState.putInt("index", zapper.index)
    }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            spinner.visibility = if (state == Player.STATE_BUFFERING) android.view.View.VISIBLE else android.view.View.GONE
            if (state == Player.STATE_READY) {
                zapper.onPlaying()
                val c = channels[zapper.index]
                lifecycleScope.launch { Services.get(this@PlayerActivity).prefs.addRecent(c) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val p = player ?: return
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                p.seekToDefaultPosition(); p.prepare(); return
            }
            if (zapper.onError()) {
                handler.postDelayed(retry, 2_000)
            } else {
                spinner.visibility = android.view.View.GONE
                showInfo("Chaîne indisponible pour le moment\n▲▼ pour changer de chaîne", sticky = true)
            }
        }
    }

    private fun zap(index: Int) {
        val p = player ?: return
        handler.removeCallbacks(retry)
        val c = channels[index]
        val ds = OkHttpDataSource.Factory(playerHttp).apply {
            setUserAgent(c.userAgent ?: DEFAULT_UA)
            c.referrer?.let { setDefaultRequestProperties(mapOf("Referer" to it)) }
        }
        val item = MediaItem.Builder().setUri(c.url).apply {
            if (c.url.contains(".m3u8", ignoreCase = true)) setMimeType(MimeTypes.APPLICATION_M3U8)
        }.build()
        p.setMediaSource(
            DefaultMediaSourceFactory(ds)
                .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(1)) // échec rapide : message clair en ~15 s au lieu de 2 min
                .createMediaSource(item),
        )
        p.playWhenReady = true
        p.prepare()
        showInfo()
    }

    private fun showInfo(text: String? = null, sticky: Boolean = false) {
        val c: Channel = channels[zapper.index]
        info.text = text?.let { "${c.name}\n$it" } ?: "${zapper.index + 1}. ${c.name}\n${c.group}"
        info.animate().cancel(); info.alpha = 1f
        handler.removeCallbacks(hideInfo)
        if (!sticky) handler.postDelayed(hideInfo, 3_000)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_CHANNEL_UP -> { zap(zapper.next()); true }
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_CHANNEL_DOWN -> { zap(zapper.previous()); true }
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_INFO -> { showInfo(); true }
        else -> super.onKeyDown(keyCode, event)
    }

    companion object {
        private const val DEFAULT_UA = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"

        fun start(context: Context, index: Int) =
            context.startActivity(Intent(context, PlayerActivity::class.java).putExtra("index", index))
    }
}
