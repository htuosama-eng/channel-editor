package com.osama.channeleditor

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.osama.channeleditor.databinding.ItemChannelBinding

class ChannelAdapter : RecyclerView.Adapter<ChannelAdapter.VH>() {

    private var items: List<Channel> = emptyList()

    fun submitList(list: List<Channel>) {
        items = list
        notifyDataSetChanged()
    }

    class VH(val b: ItemChannelBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val b = ItemChannelBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(b)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val ch = items[position]
        holder.b.tvName.text = ch.cleanName
        if (ch.cleanName != ch.originalName) {
            holder.b.tvOriginal.visibility = View.VISIBLE
            holder.b.tvOriginal.text = ch.originalName
        } else {
            holder.b.tvOriginal.visibility = View.GONE
        }
        val sat = if (ch.orbitalLabel.isNotEmpty()) "${ch.satellite} • ${ch.orbitalLabel}" else ch.satellite
        holder.b.tvSat.text = sat
    }

    override fun getItemCount(): Int = items.size
}
