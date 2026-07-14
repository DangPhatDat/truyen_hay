package com.example.truyenhay.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.truyenhay.data.model.Story
import com.example.truyenhay.databinding.ItemHistoryBinding
import com.example.truyenhay.util.TimeUtils

class HistoryAdapter(
    private var history: List<Story>,
    private val onItemClick: (Story) -> Unit
) : RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder>() {

    class HistoryViewHolder(val binding: ItemHistoryBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val binding = ItemHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return HistoryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        val story = history[position]
        holder.binding.tvHistoryTitle.text = story.title
        holder.binding.tvHistoryInfo.text = "Tác giả: ${story.author}"
        holder.binding.tvHistoryTime.text = TimeUtils.formatRelativeTime(story.lastReadAt)
        
        Glide.with(holder.itemView.context)
            .load(story.coverUrl)
            .placeholder(android.R.drawable.ic_menu_report_image)
            .into(holder.binding.ivHistoryCover)

        holder.itemView.setOnClickListener { onItemClick(story) }
    }

    override fun getItemCount() = history.size

    fun updateData(newList: List<Story>) {
        history = newList
        notifyDataSetChanged()
    }
}
