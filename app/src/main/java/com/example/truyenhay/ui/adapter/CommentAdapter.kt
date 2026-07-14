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
import com.example.truyenhay.data.model.Comment
import com.example.truyenhay.data.model.UserProfile
import com.example.truyenhay.databinding.ItemCommentBinding
import com.example.truyenhay.util.TimeUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class CommentAdapter(
    private val onDeleteClick: (Comment) -> Unit
) : ListAdapter<Comment, CommentAdapter.ViewHolder>(CommentDiffCallback()) {

    private val adapterScope = CoroutineScope(Dispatchers.Main)

    class ViewHolder(val binding: ItemCommentBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemCommentBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val comment = getItem(position)
        val currentUserId = FirebaseAuth.getInstance().currentUser?.uid

        holder.binding.tvUserName.text = comment.userName
        holder.binding.tvContent.text = comment.content
        
        holder.binding.tvTime.text = TimeUtils.formatDateTime(comment.timestamp)

        // Đặt lại trạng thái hình ảnh để tái sử dụng (recycling)
        holder.binding.ivAvatar.setImageResource(R.drawable.ic_person)
        
        // Sử dụng Base64 riêng của người dùng nếu có bằng cách lấy hồ sơ
        if (!comment.userAvatar.isNullOrBlank()) {
            Glide.with(holder.binding.ivAvatar.context)
                .load(comment.userAvatar)
                .placeholder(R.drawable.ic_person)
                .circleCrop()
                .into(holder.binding.ivAvatar)
        }
        
        // Thử lấy hồ sơ mới cho Base64
        adapterScope.launch {
             try {
                 val doc = withContext(Dispatchers.IO) {
                     FirebaseFirestore.getInstance().collection("users").document(comment.userId).get().await()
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
                 // Bỏ qua lỗi tải cho từng avatar riêng lẻ
             }
        }

        if (comment.userId == currentUserId) {
            holder.binding.btnDeleteComment.visibility = View.VISIBLE
            holder.binding.btnDeleteComment.setOnClickListener {
                onDeleteClick(comment)
            }
        } else {
            holder.binding.btnDeleteComment.visibility = View.GONE
        }
    }

    class CommentDiffCallback : DiffUtil.ItemCallback<Comment>() {
        override fun areItemsTheSame(oldItem: Comment, newItem: Comment) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Comment, newItem: Comment) = oldItem == newItem
    }
}
