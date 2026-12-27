package com.streamhub.tv

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private val io = Executors.newSingleThreadExecutor()
    private lateinit var movieAdapter: MediaAdapter
    private lateinit var tvAdapter: MediaAdapter
    private lateinit var liveAdapter: MediaAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersive()
        setContentView(R.layout.activity_main)

        liveAdapter = MediaAdapter(230, ::openCard)
        movieAdapter = MediaAdapter(230, ::openCard)
        tvAdapter = MediaAdapter(230, ::openCard)

        setupShelf(R.id.liveRow, liveAdapter)
        setupShelf(R.id.movieRow, movieAdapter)
        setupShelf(R.id.tvRow, tvAdapter)

        liveAdapter.submit(LiveChannels.all)
        findViewById<TextView>(R.id.liveStatus).visibility = View.GONE

        loadRow("feature_films", movieAdapter, R.id.movieStatus)
        loadRow("classic_tv", tvAdapter, R.id.tvStatus)

        findViewById<Button>(R.id.navMovies).setOnClickListener {
            BrowseActivity.start(this, BrowseActivity.MODE_MOVIES)
        }
        findViewById<Button>(R.id.navTv).setOnClickListener {
            BrowseActivity.start(this, BrowseActivity.MODE_TV)
        }
        findViewById<Button>(R.id.navLive).setOnClickListener {
            BrowseActivity.start(this, BrowseActivity.MODE_LIVE)
        }
        findViewById<Button>(R.id.navSearch).setOnClickListener {
            SearchActivity.start(this)
        }
        findViewById<Button>(R.id.navFavorites).setOnClickListener {
            BrowseActivity.start(this, BrowseActivity.MODE_FAVORITES)
        }

        findViewById<Button>(R.id.heroPlay).setOnClickListener {
            DetailActivity.start(this, "his_girl_friday", autoPlay = true)
        }
        findViewById<Button>(R.id.heroBrowse).setOnClickListener {
            BrowseActivity.start(this, BrowseActivity.MODE_MOVIES)
        }

        val firstFocus = findViewById<Button>(R.id.heroPlay)
        firstFocus.post { firstFocus.requestFocus() }
    }

    private fun setupShelf(id: Int, adapter: MediaAdapter) {
        findViewById<RecyclerView>(id).apply {
            layoutManager = LinearLayoutManager(this@MainActivity, RecyclerView.HORIZONTAL, false)
            this.adapter = adapter
            addItemDecoration(RowSpacing(16))
            itemAnimator = null
            setHasFixedSize(false)
        }
    }

    private fun loadRow(collection: String, adapter: MediaAdapter, statusId: Int) {
        io.execute {
            val result = runCatching { ArchiveApi.search(collection, null, 1, 24) }
            if (isFinishing || isDestroyed) return@execute
            runOnUiThread {
                val status = findViewById<TextView>(statusId)
                result.onSuccess { search ->
                    status.visibility = View.GONE
                    adapter.submit(search.items)
                }.onFailure {
                    status.text = "Couldn't load this row. Check your internet connection."
                    status.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun openCard(card: MediaCard) {
        if (card.isLive) {
            PlayerActivity.startLive(this, card)
        } else {
            DetailActivity.start(this, card.id)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdownNow()
    }
}
