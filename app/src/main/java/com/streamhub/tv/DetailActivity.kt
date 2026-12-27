package com.streamhub.tv

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import coil.load
import java.util.concurrent.Executors

class DetailActivity : Activity() {

    companion object {
        private const val EXTRA_ID = "id"
        private const val EXTRA_AUTOPLAY = "autoplay"

        fun start(context: Context, id: String, autoPlay: Boolean = false) {
            context.startActivity(
                Intent(context, DetailActivity::class.java)
                    .putExtra(EXTRA_ID, id)
                    .putExtra(EXTRA_AUTOPLAY, autoPlay)
            )
        }
    }

    private val io = Executors.newSingleThreadExecutor()

    private lateinit var id: String
    private var autoPlay = false
    private var autoStarted = false
    private var details: ArchiveApi.Details? = null

    private lateinit var poster: ImageView
    private lateinit var titleView: TextView
    private lateinit var metaView: TextView
    private lateinit var descView: TextView
    private lateinit var playButton: Button
    private lateinit var restartButton: Button
    private lateinit var favButton: Button
    private lateinit var statusView: TextView
    private lateinit var episodesLabel: TextView
    private lateinit var episodesContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersive()
        setContentView(R.layout.activity_detail)

        id = intent.getStringExtra(EXTRA_ID).orEmpty()
        if (id.isBlank()) {
            finish()
            return
        }
        autoPlay = intent.getBooleanExtra(EXTRA_AUTOPLAY, false)

        poster = findViewById(R.id.poster)
        titleView = findViewById(R.id.detailTitle)
        metaView = findViewById(R.id.detailMeta)
        descView = findViewById(R.id.detailDesc)
        playButton = findViewById(R.id.playButton)
        restartButton = findViewById(R.id.restartButton)
        favButton = findViewById(R.id.favButton)
        statusView = findViewById(R.id.detailStatus)
        episodesLabel = findViewById(R.id.episodesLabel)
        episodesContainer = findViewById(R.id.episodesContainer)

        playButton.isEnabled = false
        favButton.isEnabled = false

        playButton.setOnClickListener {
            val file = details?.videos?.firstOrNull() ?: return@setOnClickListener
            play(file, Prefs.resumeMs(this, keyFor(file)))
        }
        restartButton.setOnClickListener {
            val file = details?.videos?.firstOrNull() ?: return@setOnClickListener
            Prefs.clearResume(this, keyFor(file))
            play(file, 0L)
        }
        favButton.setOnClickListener {
            val loaded = details ?: return@setOnClickListener
            val favorite = Favorites.toggle(this, MediaCard(id, loaded.title, loaded.year))
            updateFavorite(favorite)
        }

        load()
    }

    private fun load() {
        io.execute {
            val result = runCatching { ArchiveApi.metadata(id) }
            if (isFinishing || isDestroyed) return@execute
            runOnUiThread {
                result.onSuccess { bind(it) }
                    .onFailure {
                        statusView.text = "Couldn't load this title.\nCheck your internet connection and try again."
                        statusView.visibility = View.VISIBLE
                    }
            }
        }
    }

    private fun bind(loaded: ArchiveApi.Details) {
        details = loaded
        titleView.text = loaded.title

        val meta = buildList {
            loaded.year?.let { add(it) }
            if (loaded.videos.size > 1) add("${loaded.videos.size} episodes")
            add("Free · Public domain")
        }.joinToString(" · ")
        metaView.text = meta

        descView.text = loaded.description.ifBlank { "No description available for this title." }
        poster.load(ArchiveApi.imageUrl(id)) {
            crossfade(200)
            placeholder(R.drawable.img_placeholder)
            error(R.drawable.img_placeholder)
        }

        statusView.visibility = View.GONE
        favButton.isEnabled = true
        updateFavorite(Favorites.contains(this, id))

        val first = loaded.videos.firstOrNull()
        if (first == null) {
            playButton.isEnabled = false
            playButton.text = "No video"
            statusView.text = "No playable video file was found for this title."
            statusView.visibility = View.VISIBLE
            return
        }

        playButton.isEnabled = true
        refreshPlayButton(first)
        bindEpisodes(loaded)

        if (autoPlay && !autoStarted) {
            autoStarted = true
            play(first, Prefs.resumeMs(this, keyFor(first)))
            finish()
        }
    }

    private fun refreshPlayButton(file: ArchiveApi.VideoFile) {
        val resume = Prefs.resumeMs(this, keyFor(file))
        if (resume > 15_000L) {
            playButton.text = "▶  Resume ${timeText(resume)}"
            restartButton.visibility = View.VISIBLE
        } else {
            playButton.text = "▶  Play"
            restartButton.visibility = View.GONE
        }
    }

    private fun bindEpisodes(loaded: ArchiveApi.Details) {
        if (loaded.videos.size <= 1) {
            episodesLabel.visibility = View.GONE
            episodesContainer.visibility = View.GONE
            return
        }
        episodesLabel.visibility = View.VISIBLE
        episodesContainer.visibility = View.VISIBLE
        episodesContainer.removeAllViews()

        loaded.videos.forEach { file ->
            val row = layoutInflater.inflate(R.layout.item_episode, episodesContainer, false)
            row.findViewById<TextView>(R.id.epTitle).text = prettyName(file.name)

            val resume = Prefs.resumeMs(this, keyFor(file))
            val size = sizeText(file.size)
            row.findViewById<TextView>(R.id.epMeta).text = buildString {
                if (resume > 15_000L) append("Resume ").append(timeText(resume))
                if (size.isNotEmpty()) {
                    if (isNotEmpty()) append(" · ")
                    append(size)
                }
            }

            row.setOnClickListener {
                play(file, Prefs.resumeMs(this, keyFor(file)))
            }
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
            episodesContainer.addView(row, params)
        }
    }

    private fun prettyName(name: String): String {
        var base = name.substringBeforeLast('.')
            .replace('_', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
        base = base.replace(Regex("(?i)\\bs(\\d{1,2})e(\\d{1,3})\\b")) { match ->
            "S" + match.groupValues[1].padStart(2, '0') +
                "E" + match.groupValues[2].padStart(2, '0')
        }
        return base
    }

    private fun updateFavorite(favorite: Boolean) {
        favButton.text = if (favorite) "♥  In favourites" else "♡  Favourite"
    }

    private fun keyFor(file: ArchiveApi.VideoFile): String = "$id/${file.name}"

    private fun play(file: ArchiveApi.VideoFile, startMs: Long) {
        val loaded = details ?: return
        val subtitleName = loaded.subtitleFor(file.name)
        PlayerActivity.start(
            context = this,
            title = loaded.title,
            url = ArchiveApi.streamUrl(id, file.name),
            subtitleUrl = subtitleName?.let { ArchiveApi.streamUrl(id, it) },
            startMs = startMs,
            resumeKey = keyFor(file),
            live = false
        )
    }

    override fun onResume() {
        super.onResume()
        val loaded = details ?: return
        if (autoPlay) return
        loaded.videos.firstOrNull()?.let { refreshPlayButton(it) }
        bindEpisodes(loaded)
    }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdownNow()
    }
}
