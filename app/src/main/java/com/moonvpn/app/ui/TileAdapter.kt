package com.moonvpn.app.ui

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.moonvpn.app.R
import com.moonvpn.app.databinding.ItemTileBinding

data class Tile(
    val id: String,
    val label: String,
    val iconRes: Int,
    val colorRes: Int,
    val selected: Boolean = false,
    val keywords: String = ""
)

class TileAdapter(
    private val onClick: (Tile) -> Unit,
    private val onCountChanged: (Int) -> Unit
) : RecyclerView.Adapter<TileAdapter.VH>() {

    private val all = mutableListOf<Tile>()
    private val shown = mutableListOf<Tile>()
    private var query = ""

    fun submit(tiles: List<Tile>) {
        all.clear()
        all.addAll(tiles)
        apply()
    }

    fun filter(text: String) {
        query = text
        apply()
    }

    private fun apply() {
        shown.clear()
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            shown.addAll(all)
        } else {
            shown.addAll(all.filter { it.label.lowercase().contains(q) || it.keywords.lowercase().contains(q) })
        }
        notifyDataSetChanged()
        onCountChanged(shown.size)
    }

    override fun getItemCount(): Int = shown.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemTileBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val tile = shown[position]
        val ctx = holder.itemView.context
        val b = holder.binding
        b.tileLabel.text = tile.label
        b.tileIcon.setImageResource(tile.iconRes)
        b.tileBg.background = ContextCompat.getDrawable(ctx, R.drawable.bg_tile)?.mutate()
        b.tileBg.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, tile.colorRes))
        b.tileBg.foreground = if (tile.selected) ContextCompat.getDrawable(ctx, R.drawable.bg_tile_ring) else null
        b.tileLabel.setTextColor(ContextCompat.getColor(ctx, if (tile.selected) R.color.accent else R.color.text_primary))
        b.root.setOnClickListener { onClick(tile) }
    }

    class VH(val binding: ItemTileBinding) : RecyclerView.ViewHolder(binding.root)
}
