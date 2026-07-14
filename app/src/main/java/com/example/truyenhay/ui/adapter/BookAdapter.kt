package com.example.truyenhay.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.truyenhay.R
import com.example.truyenhay.data.model.Story
import com.example.truyenhay.data.model.StorySource
import com.example.truyenhay.databinding.ItemBookBinding
import com.example.truyenhay.databinding.ItemLoadingFooterBinding
import com.example.truyenhay.databinding.ItemStoryHorizontalBinding
import com.example.truyenhay.databinding.ItemStoryTrendingBinding

class BookAdapter(
    private val style: Int = STYLE_GRID,
    private val onItemClick: (Story) -> Unit
) : ListAdapter<Story, RecyclerView.ViewHolder>(StoryDiffCallback()) {

    private var showFooter = false

    companion object {
        const val STYLE_GRID = 0
        const val STYLE_HORIZONTAL = 1
        const val STYLE_TRENDING = 2
        
        const val TYPE_ITEM = 10
        const val TYPE_LOADING = 11
    }

    class GridViewHolder(val binding: ItemBookBinding) : RecyclerView.ViewHolder(binding.root)
    class HorizontalViewHolder(val binding: ItemStoryHorizontalBinding) : RecyclerView.ViewHolder(binding.root)
    class TrendingViewHolder(val binding: ItemStoryTrendingBinding) : RecyclerView.ViewHolder(binding.root)
    class LoadingViewHolder(val binding: ItemLoadingFooterBinding) : RecyclerView.ViewHolder(binding.root)

    override fun getItemViewType(position: Int): Int {
        return if (showFooter && position == itemCount - 1) TYPE_LOADING else TYPE_ITEM
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        if (viewType == TYPE_LOADING) {
            val binding = ItemLoadingFooterBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return LoadingViewHolder(binding)
        }

        return when (style) {
            STYLE_HORIZONTAL -> {
                val binding = ItemStoryHorizontalBinding.inflate(LayoutInflater.from(parent.context), parent, false)
                HorizontalViewHolder(binding)
            }
            STYLE_TRENDING -> {
                val binding = ItemStoryTrendingBinding.inflate(LayoutInflater.from(parent.context), parent, false)
                TrendingViewHolder(binding)
            }
            else -> {
                val binding = ItemBookBinding.inflate(LayoutInflater.from(parent.context), parent, false)
                GridViewHolder(binding)
            }
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is LoadingViewHolder) return

        val story = getItem(position)
        
        when (holder) {
            is GridViewHolder -> {
                holder.binding.tvBookTitle.text = story.title
                holder.binding.tvBookInfo.text = story.author
                holder.binding.tvSourceLabel.text = getSourceName(story.source)
                loadImage(holder.itemView, story.coverUrl, holder.binding.ivBookCover)
                
                // Show cloud icon if metadata exists but content is missing locally
                holder.binding.ivCloudSync.visibility = if (!story.isLocalAvailable) View.VISIBLE else View.GONE
            }
            is HorizontalViewHolder -> {
                holder.binding.storyTitle.text = story.title
                val infoText = when(story.source) {
                    StorySource.GUTENDEX -> "${story.formatCount(story.downloadCount.toLong())} lượt tải"
                    StorySource.WIKISOURCE_VI -> "Wikisource VI"
                    StorySource.LOCAL_IMPORT -> "Tệp đã nhập"
                    StorySource.LOCAL_PDF -> "Tệp PDF"
                }
                holder.binding.storyInfo.text = infoText
                loadImage(holder.itemView, story.coverUrl, holder.binding.storyCover)
            }
            is TrendingViewHolder -> {
                holder.binding.trendingRank.text = (position + 1).toString()
                holder.binding.storyTitle.text = story.title
                val metaText = when(story.source) {
                    StorySource.GUTENDEX -> "${story.type} • ${story.formatCount(story.downloadCount.toLong())} lượt tải"
                    StorySource.WIKISOURCE_VI -> "${story.type} • Wikisource VI"
                    StorySource.LOCAL_IMPORT -> "${story.type} • Tệp đã nhập"
                    StorySource.LOCAL_PDF -> "${story.type} • Tệp PDF"
                }
                holder.binding.storyMeta.text = metaText
                loadImage(holder.itemView, story.coverUrl, holder.binding.storyCover)
            }
        }

        holder.itemView.setOnClickListener { onItemClick(story) }
    }

    private fun getSourceName(source: StorySource): String {
        return when(source) {
            StorySource.GUTENDEX -> "Gutendex"
            StorySource.WIKISOURCE_VI -> "Wikisource VI"
            StorySource.LOCAL_IMPORT -> "Local"
            StorySource.LOCAL_PDF -> "PDF"
        }
    }

    private fun loadImage(view: View, url: String?, imageView: android.widget.ImageView) {
        Glide.with(view.context)
            .load(url)
            .placeholder(android.R.drawable.ic_menu_report_image)
            .error(android.R.drawable.ic_menu_report_image)
            .into(imageView)
    }

    override fun getItemCount(): Int {
        val count = super.getItemCount()
        return if (showFooter) count + 1 else count
    }

    fun setShowFooter(show: Boolean) {
        if (showFooter != show) {
            showFooter = show
            if (show) {
                notifyItemInserted(super.getItemCount())
            } else {
                notifyItemRemoved(super.getItemCount())
            }
        }
    }

    fun updateData(newList: List<Story>) {
        submitList(newList)
    }

    class StoryDiffCallback : DiffUtil.ItemCallback<Story>() {
        override fun areItemsTheSame(oldItem: Story, newItem: Story) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Story, newItem: Story) = oldItem == newItem
    }
}
