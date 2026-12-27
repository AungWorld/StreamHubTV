package com.streamhub.tv

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView

/**
 * Fullscreen player for both live HLS streams and Archive.org MP4 files.
 * Side-loaded subtitles (SRT/VTT) are attached when the item provides them.
 */
class PlayerActivity : Activity() {

    companion object {
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_URL = "url"
        private const val EXTRA_SUB = "subtitle"
        private const val EXTRA_START = "start"
        private const val EXTRA_RESUME_KEY = "resumeKey"
        private const val EXTRA_LIVE = "live"

        fun startLive(context: Context, card: MediaCard) {
            start(
                context = context,
                title = card.title,
                url = card.liveUrl ?: return,
                live = true
            )
        }

        fun start(
            context: Context,
            title: String,
            url: String,
            subtitleUrl: String? = null,
            startMs: Long = 0L,
            resumeKey: String = "",
            live: Boolean = false
        ) {
            val intent = Intent(context, PlayerActivity::class.java)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_SUB, subtitleUrl)
                .putExtra(EXTRA_START, startMs)
                .putExtra(EXTRA_RESUME_KEY, resumeKey)
                .putExtra(EXTRA_LIVE, live)
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    private lateinit var playerView: PlayerView
    private lateinit var topBar: View
    private lateinit var titleView: TextView
    private lateinit var liveBadge: TextView
    private lateinit var errorView: TextView

    private var player: ExoPlayer? = null
    private var live = false
    private var resumeKey = ""
    private var controllerVisible = true
    private val handler = Handler(Looper.getMainLooper())

    private val saveTick = object : Runnable {
        override fun run() {
            savePosition()
            handler.postDelayed(this, 5_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersive()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_player)

        playerView = findViewById(R.id.playerView)
        topBar = findViewById(R.id.topBar)
        titleView = findViewById(R.id.playerTitle)
        liveBadge = findViewById(R.id.liveBadge)
        errorView = findViewById(R.id.playerError)

        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "StreamHub TV" }
        val url = intent.getStringExtra(EXTRA_URL)
        val subtitleUrl = intent.getStringExtra(EXTRA_SUB)
        val startMs = intent.getLongExtra(EXTRA_START, 0L)
        resumeKey = intent.getStringExtra(EXTRA_RESUME_KEY).orEmpty()
        live = intent.getBooleanExtra(EXTRA_LIVE, false)

        titleView.text = title
        liveBadge.visibility = if (live) View.VISIBLE else View.GONE

        if (url.isNullOrBlank()) {
            showError("This stream has no playable address.")
            return
        }
        setupPlayer(url, subtitleUrl, startMs)
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private fun setupPlayer(url: String, subtitleUrl: String?, startMs: Long) {
        val trackSelector = DefaultTrackSelector(this)
        val exo = ExoPlayer.Builder(this)
            .setTrackSelector(trackSelector)
            .build()
        player = exo
        playerView.player = exo
        playerView.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)

        val mediaItem = MediaItem.Builder().setUri(url)
        if (!subtitleUrl.isNullOrBlank()) {
            val subtitle = MediaItem.SubtitleConfiguration.Builder(Uri.parse(subtitleUrl))
                .setMimeType(subtitleMime(subtitleUrl))
                .setLanguage("en")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            mediaItem.setSubtitleConfigurations(listOf(subtitle))
        }
        exo.setMediaItem(mediaItem.build())

        // Turn subtitles on by default when the item ships them.
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setPreferredTextLanguage("en")
            .setSelectUndeterminedTextLanguage(true)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .build()

        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    errorView.visibility = View.GONE
                }
                if (playbackState == Player.STATE_ENDED) {
                    if (resumeKey.isNotEmpty()) Prefs.clearResume(this@PlayerActivity, resumeKey)
                    finish()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                showError(
                    "Playback problem\n${error.errorCodeName}\n\n" +
                        "Check your internet connection, then press BACK and try again."
                )
            }
        })

        if (!live && startMs > 0L) exo.seekTo(startMs)
        exo.prepare()
        exo.playWhenReady = true

        playerView.setControllerVisibilityListener(object : PlayerView.ControllerVisibilityListener {
            override fun onVisibilityChanged(visibility: Int) {
                controllerVisible = visibility == View.VISIBLE
                topBar.visibility = visibility
            }
        })
        playerView.showController()
    }

    private fun subtitleMime(url: String): String {
        val path = url.substringBefore('?')
        return when {
            path.endsWith(".vtt", ignoreCase = true) -> MimeTypes.TEXT_VTT
            path.endsWith(".ass", ignoreCase = true) -> MimeTypes.TEXT_SSA
            path.endsWith(".ssa", ignoreCase = true) -> MimeTypes.TEXT_SSA
            else -> MimeTypes.APPLICATION_SUBRIP
        }
    }

    private fun showError(message: String) {
        errorView.text = message
        errorView.visibility = View.VISIBLE
        topBar.visibility = View.GONE
    }

    private fun savePosition() {
        val exo = player ?: return
        if (live || resumeKey.isEmpty()) return
        val duration = exo.duration
        val position = exo.currentPosition
        if (position <= 15_000L) return
        if (duration == C.TIME_UNSET || duration <= 0L) {
            Prefs.saveResume(this, resumeKey, position)
        } else if (position < duration - 30_000L) {
            Prefs.saveResume(this, resumeKey, position)
        } else {
            Prefs.clearResume(this, resumeKey)
        }
    }

    override fun onResume() {
        super.onResume()
        handler.postDelayed(saveTick, 5_000)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(saveTick)
        savePosition()
        player?.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        playerView.player = null
        player?.release()
        player = null
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val exo = player ?: return super.onKeyDown(keyCode, event)
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (!live && !controllerVisible) {
                    exo.seekTo((exo.currentPosition - 10_000L).coerceAtLeast(0L))
                    playerView.showController()
                    return true
                }
            }

            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (!live && !controllerVisible) {
                    exo.seekTo(exo.currentPosition + 10_000L)
                    playerView.showController()
                    return true
                }
            }

            KeyEvent.KEYCODE_MEDIA_REWIND -> {
                if (!live) {
                    exo.seekTo((exo.currentPosition - 10_000L).coerceAtLeast(0L))
                    playerView.showController()
                    return true
                }
            }

            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                if (!live) {
                    exo.seekTo(exo.currentPosition + 10_000L)
                    playerView.showController()
                    return true
                }
            }

            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                if (exo.isPlaying) exo.pause() else exo.play()
                playerView.showController()
                return true
            }

            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                if (!controllerVisible) {
                    playerView.showController()
                    return true
                }
            }

            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                playerView.showController()
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        savePosition()
        super.onBackPressed()
    }
}
