package com.example.truyenhay.data.repository

import android.util.Log
import com.example.truyenhay.data.model.Rating
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class RatingRepository {

    private val firestore = FirebaseFirestore.getInstance()

    private fun getSafeRatingId(storyId: String, userId: String): String {
        // Sử dụng định dạng: safeStoryId + "_" + userId theo yêu cầu
        val safeStoryId = storyId.replace("/", "_")
        return "${safeStoryId}_$userId"
    }

    suspend fun submitOrUpdateRating(rating: Rating): Result<Unit> {
        return try {
            val ratingId = getSafeRatingId(rating.storyId, rating.userId)
            val docRef = firestore.collection("ratings").document(ratingId)
            val doc = docRef.get().await()

            if (doc.exists()) {
                // CẬP NHẬT: Chỉ cập nhật các trường cần thiết, giữ nguyên createdAt
                val updates = mutableMapOf<String, Any>(
                    "ratingValue" to rating.ratingValue,
                    "reviewText" to rating.reviewText,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "userName" to rating.userName
                )
                rating.userAvatar?.let { updates["userAvatar"] = it }
                
                docRef.update(updates).await()
                Log.d("RatingRepository", "Đã cập nhật đánh giá hiện có: $ratingId")
            } else {
                // TẠO MỚI: Thiết lập cả createdAt và updatedAt
                val newRatingData = hashMapOf(
                    "id" to ratingId,
                    "storyId" to rating.storyId,
                    "userId" to rating.userId,
                    "userName" to rating.userName,
                    "userAvatar" to rating.userAvatar,
                    "ratingValue" to rating.ratingValue,
                    "reviewText" to rating.reviewText,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(newRatingData).await()
                Log.d("RatingRepository", "Đã tạo đánh giá mới: $ratingId")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("RatingRepository", "Gửi/cập nhật đánh giá thất bại", e)
            Result.failure(e)
        }
    }

    fun listenRatings(storyId: String): Flow<List<Rating>> = callbackFlow {
        val subscription = firestore.collection("ratings")
            .whereEqualTo("storyId", storyId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val ratings = snapshot?.toObjects(Rating::class.java) ?: emptyList()
                trySend(ratings)
            }
        awaitClose { subscription.remove() }
    }

    suspend fun getMyRating(storyId: String, userId: String): Rating? {
        return try {
            val ratingId = getSafeRatingId(storyId, userId)
            val doc = firestore.collection("ratings").document(ratingId).get().await()
            doc.toObject(Rating::class.java)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun deleteRating(ratingId: String): Result<Unit> {
        return try {
            val doc = firestore.collection("ratings").document(ratingId).get().await()
            val createdAt = doc.getTimestamp("createdAt")
            if (createdAt != null && !canDeleteRating(createdAt)) {
                return Result.failure(Exception("Không thể xóa đánh giá sau 7 ngày"))
            }
            firestore.collection("ratings").document(ratingId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun canDeleteRating(createdAt: Timestamp): Boolean {
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, -7)
        val sevenDaysAgo = calendar.time
        return createdAt.toDate().after(sevenDaysAgo)
    }

    data class RatingSummary(
        val average: Float,
        val count: Int
    )

    fun calculateSummary(ratings: List<Rating>): RatingSummary {
        if (ratings.isEmpty()) return RatingSummary(0f, 0)
        val sum = ratings.sumOf { it.ratingValue }
        return RatingSummary(sum.toFloat() / ratings.size, ratings.size)
    }
}
