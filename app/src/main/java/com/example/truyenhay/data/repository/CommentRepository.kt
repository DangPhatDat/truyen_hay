package com.example.truyenhay.data.repository

import android.util.Log
import com.example.truyenhay.data.model.Comment
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class CommentRepository {

    private val firestore = FirebaseFirestore.getInstance()

    suspend fun postComment(comment: Comment): Result<Unit> {
        return try {
            val docRef = firestore.collection("comments").document()
            val commentWithId = comment.copy(id = docRef.id)
            docRef.set(commentWithId).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteComment(commentId: String): Result<Unit> {
        return try {
            firestore.collection("comments").document(commentId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getComments(storyId: String): Flow<List<Comment>> = callbackFlow {
        val subscription = firestore.collection("comments")
            .whereEqualTo("storyId", storyId)
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("CommentRepository", "Error loading comments for $storyId", error)
                    close(error)
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    Log.d("Comments", "Current storyId = $storyId")
                    Log.d("Comments", "Loaded comments count = ${snapshot.size()}")
                    val comments = snapshot.toObjects(Comment::class.java)
                    trySend(comments)
                } else {
                    trySend(emptyList())
                }
            }

        awaitClose { subscription.remove() }
    }
}
