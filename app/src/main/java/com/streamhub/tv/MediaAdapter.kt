package com.streamhub.tv

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import coil.load
import kotlin.math.abs

/**
 * RecyclerView adapter for both the horizontal home shelves and the browse grids.
 * Cards are 16:9 with the title underneath and a strong focus treatment.
 */
class MediaAdapter(
    private val widthDp: Int = 230,
    private val onClick: (MediaCard) -> Unit,
    private val onLongClick: ((MediaCard) -> Boolean)? = null
) : RecyclerView.Adapter<MediaAdapter.Holder>() {

    private val items = mutableListOf<MediaCard>()

    fun submit(cards: List<MediaCard>) {
        items.clear()
        items.addAll(cards)
        notifyDataSetChanged()
    }

    fun add(cards: List<MediaCard>) {
        if (cards.isEmpty()) return
        val start = items.size
        items.addAll(cards)
        notifyItemRangeInserted(start, cards.size)
    }

    fun itemCountValue(): Int = items.size

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_media, parent, false)
        val widthPx = parent.context.dp(widthDp)
        view.layoutParams = RecyclerView.LayoutParams(widthPx, RecyclerView.LayoutParams.WRAP_CONTENT)

        val holder = Holder(view)
        holder.thumbFrame.layoutParams = holder.thumbFrame.layoutParams.apply {
            height = widthPx * 9 / 16
        }

        view.setOnClickListener { holder.card?.let(onClick) }
        view.setOnLongClickListener {
            val card = holder.card ?: return@setOnLongClickListener false
            onLongClick?.invoke(card) ?: false
        }
        view.onFocusChangeListener = View.OnFocusChangeListener { focusedView, hasFocus ->
            focusedView.animate()
                .scaleX(if (hasFocus) 1.05f else 1f)
                .scaleY(if (hasFocus) 1.05f else 1f)
                .setDuration(140)
                .start()
            focusedView.translationZ = if (hasFocus) 12f else 0f
            holder.title.setTextColor(
                ContextCompat.getColor(
                    focusedView.context,
                    if (hasFocus) R.color.accent else R.color.text
                )
            )
        }
        return holder
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(items[position])
    }

    inner class Holder(view: View) : RecyclerView.ViewHolder(view) {

        val thumbFrame: FrameLayout = view.findViewById(R.id.thumbFrame)
        val thumb: ImageView = view.findViewById(R.id.thumb)
        val liveTitle: TextView = view.findViewById(R.id.liveTitle)
        val overlayBadge: TextView = view.findViewById(R.id.overlayBadge)
        val yearBadge: TextView = view.findViewById(R.id.yearBadge)
        val title: TextView = view.findViewById(R.id.cardTitle)
        val subtitle: TextView = view.findViewById(R.id.cardSubtitle)

        var card: MediaCard? = null

        fun bind(item: MediaCard) {
            card = item
            title.text = item.title
            title.setTextColor(ContextCompat.getColor(itemView.context, R.color.text))
            itemView.scaleX = 1f
            itemView.scaleY = 1f
            itemView.translationZ = 0f

            subtitle.text = item.subtitle.orEmpty()
            subtitle.visibility = if (item.subtitle.isNullOrBlank()) View.GONE else View.VISIBLE

            if (item.isLive) {
                title.visibility = View.GONE
                subtitle.visibility = View.GONE
                thumb.visibility = View.GONE
                liveTitle.visibility = View.VISIBLE
                liveTitle.text = item.title
                yearBadge.visibility = View.VISIBLE
                yearBadge.text = item.subtitle.orEmpty()
                overlayBadge.visibility = View.VISIBLE
                overlayBadge.text = "LIVE"
                overlayBadge.setBackgroundResource(R.drawable.live_badge_bg)
                thumbFrame.background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    liveColorsFor(item.id)
                ).apply {
                    cornerRadius = itemView.context.dp(12).toFloat()
                }
            } else {
                title.visibility = View.VISIBLE
                thumb.visibility = View.VISIBLE
                liveTitle.visibility = View.GONE
                thumbFrame.setBackgroundResource(R.drawable.card_bg)
                overlayBadge.visibility = View.VISIBLE
                overlayBadge.text = "FREE"
                overlayBadge.setBackgroundResource(R.drawable.badge_bg)

                thumb.setImageResource(R.drawable.img_placeholder)
                if (!item.imageUrl.isNullOrBlank()) {
                    thumb.load(item.imageUrl) {
                        crossfade(180)
                        error(R.drawable.img_placeholder)
                    }
                }

                val year = item.year
                if (year.isNullOrBlank()) {
                    yearBadge.visibility = View.GONE
                } else {
                    yearBadge.visibility = View.VISIBLE
                    yearBadge.text = year
                }
            }
        }
    }

    private fun liveColorsFor(id: String): IntArray {
        val palette = arrayOf(
            intArrayOf(0xFF0E7490.toInt(), 0xFF11243B.toInt()),
            intArrayOf(0xFF6D28D9.toInt(), 0xFF1B1638.toInt()),
            intArrayOf(0xFFB91C1C.toInt(), 0xFF2A1114.toInt()),
            intArrayOf(0xFF047857.toInt(), 0xFF0E211C.toInt()),
            intArrayOf(0xFFB45309.toInt(), 0xFF2A1B0C.toInt()),
            intArrayOf(0xFF1D4ED8.toInt(), 0xFF0D1730.toInt())
        )
        return palette[abs(id.hashCode()) % palette.size]
    }
}
