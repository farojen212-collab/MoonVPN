package com.moonvpn.app.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.moonvpn.app.R
import com.moonvpn.app.core.Profile
import com.moonvpn.app.databinding.ItemServerBinding

class ServerAdapter(
    private val onClick: (Profile) -> Unit,
    private val onPing: (Profile) -> Unit,
    private val onLongClick: (Profile) -> Unit
) : RecyclerView.Adapter<ServerAdapter.VH>() {

    companion object {
        const val PING_RUNNING = -2L
        const val PING_FAILED = -1L
    }

    private val items = ArrayList<Profile>()
    private val pings = HashMap<String, Long>()
    private var selectedId: String = ""

    fun submit(list: List<Profile>, selected: String) {
        items.clear()
        items.addAll(list)
        selectedId = selected
        notifyDataSetChanged()
    }

    fun setSelected(id: String) {
        selectedId = id
        notifyDataSetChanged()
    }

    fun pingState(id: String): Long? = pings[id]

    fun setPing(id: String, value: Long) {
        pings[id] = value
        val idx = items.indexOfFirst { it.id == id }
        if (idx >= 0) notifyItemChanged(idx)
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemServerBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val b = holder.b
        val p = items[position]
        val ctx = b.root.context
        val density = ctx.resources.displayMetrics.density
        b.tvName.text = p.name
        b.tvAddr.text = "${p.host}:${p.port}"
        b.tvProto.text = p.protocol.uppercase()
        b.tvSource.text = ctx.getString(R.string.source_prefix, p.source)
        b.tvSource.isVisible = p.source.isNotBlank()

        val isSel = p.id == selectedId
        b.ivSelected.isVisible = isSel
        b.card.strokeColor = ContextCompat.getColor(ctx, if (isSel) R.color.accent else R.color.stroke)
        b.card.strokeWidth = ((if (isSel) 1.5f else 1f) * density).toInt()

        when (val ping = pings[p.id]) {
            null -> {
                b.tvPing.setText(R.string.ping)
                b.tvPing.setTextColor(ContextCompat.getColor(ctx, R.color.amber))
            }
            PING_RUNNING -> {
                b.tvPing.setText(R.string.pinging)
                b.tvPing.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary))
            }
            PING_FAILED -> {
                b.tvPing.setText(R.string.ping_failed)
                b.tvPing.setTextColor(ContextCompat.getColor(ctx, R.color.red))
            }
            else -> {
                b.tvPing.text = ctx.getString(R.string.ping_ms, ping)
                val color = when {
                    ping < 300 -> R.color.green
                    ping < 800 -> R.color.amber
                    else -> R.color.red
                }
                b.tvPing.setTextColor(ContextCompat.getColor(ctx, color))
            }
        }

        b.tvPing.setOnClickListener { onPing(p) }
        b.card.setOnClickListener { onClick(p) }
        b.card.setOnLongClickListener {
            onLongClick(p)
            true
        }
    }

    class VH(val b: ItemServerBinding) : RecyclerView.ViewHolder(b.root)
}
