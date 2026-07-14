package com.example.truyenhay.ui.adapter

import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.truyenhay.R
import com.example.truyenhay.data.model.Rating
import com.example.truyenhay.data.model.UserProfile
import com.example.truyenhay.databinding.ItemRatingBinding
import com.example.truyenhay.util.TimeUtils
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class RatingAdapter : ListAdapter<Rating, RatingAdapter.ViewHolder>(RatingDiffCallback()) {

    private val adapterScope = CoroutineScope(Dispatchers.Main)

    class ViewHolder(val binding: ItemRatingBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemRatingBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val rating = getItem(position)
        holder.binding.tvUserName.text = rating.userName
        holder.binding.ratingBar.rating = rating.ratingValue.toFloat()
        
        if (rating.reviewText.isBlank()) {
            holder.binding.tvReviewText.text = "Không có nhận xét"
            holder.binding.tvReviewText.alpha = 0.6f
        } else {
            holder.binding.tvReviewText.text = rating.reviewText
            holder.binding.tvReviewText.alpha = 1.0f
        }
        holder.binding.tvReviewText.visibility = View.VISIBLE
        
        holder.binding.tvTime.text = TimeUtils.formatDateTime(rating.createdAt)

        // Đặt lại để tái sử dụng
        holder.binding.ivAvatar.setImageResource(R.drawable.ic_person)

        if (!rating.userAvatar.isNullOrBlank()) {
            Glide.with(holder.binding.ivAvatar.context)
                .load(rating.userAvatar)
                .placeholder(R.drawable.ic_person)
                .circleCrop()
                .into(holder.binding.ivAvatar)
        }
        
        // Lấy Base64 nếu có
        adapterScope.launch {
            try {
                 val doc = withContext(Dispatchers.IO) {
                     FirebaseFirestore.getInstance().collection("users").document(rating.userId).get().await()
                 }
                 val profile = doc.toObject(UserProfile::class.java)
                 if (profile != null && !profile.avatarBase64.isNullOrEmpty()) {
                     val bytes = Base64.decode(profile.avatarBase64, Base64.NO_WRAP)
                     Glide.with(holder.binding.ivAvatar.context)
                         .load(bytes)
                         .placeholder(R.drawable.ic_person)
                         .circleCrop()
                         .into(holder.binding.ivAvatar)
                 }
             } catch (e: Exception) {
                 // Bỏ qua
             }
        }
    }

    class RatingDiffCallback : DiffUtil.ItemCallback<Rating>() {
        override fun areItemsTheSame(oldItem: Rating, newItem: Rating) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Rating, newItem: Rating) = oldItem == newItem
    }
}
