package com.example.truyenhay.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.truyenhay.data.model.Story
import com.example.truyenhay.databinding.ItemContinueReadingBinding

class ContinueReadingAdapter(
    private val onItemClick: (Story) -> Unit
) : ListAdapter<Story, ContinueReadingAdapter.ViewHolder>(StoryDiffCallback()) {

    class ViewHolder(val binding: ItemContinueReadingBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemContinueReadingBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val story = getItem(position)
        holder.binding.tvTitle.text = story.title
        holder.binding.tvAuthor.text = story.author

        Glide.with(holder.itemView.context)
            .load(story.coverUrl)
            .placeholder(android.R.drawable.ic_menu_gallery)
            .into(holder.binding.ivCover)

        holder.itemView.setOnClickListener { onItemClick(story) }
        holder.binding.btnContinue.setOnClickListener { onItemClick(story) }
    }

    class StoryDiffCallback : DiffUtil.ItemCallback<Story>() {
        override fun areItemsTheSame(oldItem: Story, newItem: Story) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Story, newItem: Story) = oldItem == newItem
    }
}
