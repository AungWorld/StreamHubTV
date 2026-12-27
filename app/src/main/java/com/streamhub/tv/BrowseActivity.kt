package com.streamhub.tv

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.concurrent.Executors

/**
 * One screen for every collection: movies, TV, live channels, favourites and
 * search results. Grids load more pages as the user scrolls down.
 */
class BrowseActivity : Activity() {

    companion object {
        const val MODE_MOVIES = "movies"
        const val MODE_TV = "tv"
        const val MODE_LIVE = "live"
        const val MODE_FAVORITES = "favorites"
        const val MODE_SEARCH = "search"

        private const val EXTRA_MODE = "mode"
        private const val EXTRA_QUERY = "query"
        private const val PAGE_SIZE = 40

        fun start(context: Context, mode: String, query: String? = null) {
            val intent = Intent(context, BrowseActivity::class.java)
                .putExtra(EXTRA_MODE, mode)
                .putExtra(EXTRA_QUERY, query)
            context.startActivity(intent)
        }
    }

    private val io = Executors.newSingleThreadExecutor()
    private val items = mutableListOf<MediaCard>()

    private lateinit var adapter: MediaAdapter
    private lateinit var grid: RecyclerView
    private lateinit var progress: ProgressBar
    private lateinit var emptyView: TextView
    private lateinit var countLabel: TextView
    private lateinit var hintView: TextView
    private lateinit var titleView: TextView

    private var mode = MODE_MOVIES
    private var query: String? = null
    private var page = 1
    private var loading = false
    private var endReached = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersive()
        setContentView(R.layout.activity_browse)

        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_MOVIES
        query = intent.getStringExtra(EXTRA_QUERY)

        titleView = findViewById(R.id.screenTitle)
        hintView = findViewById(R.id.screenHint)
        countLabel = findViewById(R.id.countLabel)
        progress = findViewById(R.id.progress)
        emptyView = findViewById(R.id.empty)
        grid = findViewById(R.id.grid)

        val density = resources.displayMetrics.density
        val widthDp = (resources.displayMetrics.widthPixels / density).toInt()
        val spans = ((widthDp - 48) / 210).coerceAtLeast(2)
        val cardWidth = ((widthDp - 76) / spans - 20).coerceIn(140, 260)

        adapter = MediaAdapter(
            widthDp = cardWidth,
            onClick = ::openCard,
            onLongClick = ::removeFavourite
        )
        grid.layoutManager = GridLayoutManager(this, spans)
        grid.addItemDecoration(GridSpacing(10))
        grid.adapter = adapter
        grid.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0 || mode == MODE_LIVE || mode == MODE_FAVORITES || mode == MODE_SEARCH && items.isEmpty()) return
                val manager = recyclerView.layoutManager as? GridLayoutManager ?: return
                if (manager.findLastVisibleItemPosition() >= adapter.itemCountValue() - 6) {
                    loadPage()
                }
            }
        })

        when (mode) {
            MODE_LIVE -> setupLive()
            MODE_FAVORITES -> {
                titleView.text = "Favourites"
                hintView.text = "Saved on this TV · Press and hold OK to remove a title"
            }

            MODE_SEARCH -> {
                titleView.text = "Search results"
                hintView.text = "“${query.orEmpty()}” · Free movies and TV episodes"
                loadPage()
            }

            MODE_TV -> {
                titleView.text = "TV Shows"
                hintView.text = "Classic series and episodes from the Internet Archive"
                loadPage()
            }

            else -> {
                titleView.text = "Movies"
                hintView.text = "Public-domain films from the Internet Archive · Free to watch"
                loadPage()
            }
        }
    }

    private fun setupLive() {
        titleView.text = "Live TV"
        hintView.text = "Free broadcast streams · India, Australia & worldwide"
        val channels = LiveChannels.all
        items.addAll(channels)
        adapter.submit(channels)
        countLabel.text = "${channels.size} channels"
        progress.visibility = View.GONE
    }

    private fun loadPage() {
        if (loading || endReached) return
        loading = true
        if (page == 1) {
            progress.visibility = View.VISIBLE
            emptyView.visibility = View.GONE
        }

        io.execute {
            val result = runCatching {
                when (mode) {
                    MODE_TV -> ArchiveApi.search("classic_tv", null, page, PAGE_SIZE)
                    MODE_SEARCH -> ArchiveApi.search(null, query, page, PAGE_SIZE)
                    else -> ArchiveApi.search("feature_films", null, page, PAGE_SIZE)
                }
            }
            if (isFinishing || isDestroyed) return@execute
            runOnUiThread {
                loading = false
                progress.visibility = View.GONE
                result.onSuccess { found ->
                    if (found.items.isEmpty()) {
                        endReached = true
                        if (items.isEmpty()) {
                            showEmpty("No titles found.\nTry a different search or check your connection.")
                        }
                    } else {
                        emptyView.visibility = View.GONE
                        items.addAll(found.items)
                        adapter.add(found.items)
                        countLabel.text = if (found.total > 0) {
                            "${items.size} of ${found.total}"
                        } else {
                            "${items.size} titles"
                        }
                        page += 1
                        if (found.items.size < PAGE_SIZE) endReached = true
                    }
                }.onFailure {
                    if (items.isEmpty()) {
                        showEmpty("Couldn't load titles.\nCheck your internet connection and try again.")
                    }
                }
            }
        }
    }

    private fun refreshFavourites() {
        val favourites = Favorites.list(this)
        items.clear()
        items.addAll(favourites)
        adapter.submit(favourites)
        countLabel.text = "${favourites.size} saved"
        progress.visibility = View.GONE
        if (favourites.isEmpty()) {
            showEmpty("No favourites yet.\nOpen a movie or show and choose “Favourite” to save it here.")
        } else {
            emptyView.visibility = View.GONE
        }
    }

    private fun showEmpty(message: String) {
        emptyView.text = message
        emptyView.visibility = View.VISIBLE
    }

    private fun openCard(card: MediaCard) {
        if (card.isLive) {
            PlayerActivity.startLive(this, card)
        } else {
            DetailActivity.start(this, card.id)
        }
    }

    private fun removeFavourite(card: MediaCard): Boolean {
        if (mode != MODE_FAVORITES) return false
        Favorites.toggle(this, card)
        Toast.makeText(this, "Removed from favourites", Toast.LENGTH_SHORT).show()
        refreshFavourites()
        return true
    }

    override fun onResume() {
        super.onResume()
        if (mode == MODE_FAVORITES) refreshFavourites()
    }

    override fun onDestroy() {
        super.onDestroy()
        io.shutdownNow()
    }
}
