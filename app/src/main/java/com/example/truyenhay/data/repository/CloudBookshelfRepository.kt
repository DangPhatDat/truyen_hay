package com.example.truyenhay.data.repository

import android.content.Context
import android.util.Log
import com.example.truyenhay.data.local.AppDatabase
import com.example.truyenhay.data.local.DownloadedStoryEntity
import com.example.truyenhay.data.local.FavoriteStoryEntity
import com.example.truyenhay.data.model.Story
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class CloudBookshelfRepository(private val context: Context) {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val database = AppDatabase.getDatabase(context)
    
    private val favoriteDao = database.favoriteStoryDao()
    private val downloadedDao = database.downloadedStoryDao()

    private fun getUserId(): String? = auth.currentUser?.uid

    // --- Đồng bộ Dấu trang (Bookmarks) ---

    suspend fun syncBookmarksFromCloud() = withContext(Dispatchers.IO) {
        val uid = getUserId() ?: return@withContext
        try {
            val snapshot = firestore.collection("users").document(uid)
                .collection("bookmarks").get().await()
            
            val cloudBookmarks = snapshot.documents.mapNotNull { it.data }
            
            cloudBookmarks.forEach { data ->
                val storyId = data["storyId"] as? String ?: return@forEach
                val updatedAt = data["updatedAt"] as? Long ?: 0L
                
                val local = favoriteDao.getFavoriteById(storyId, uid)
                if (local == null || updatedAt > local.updatedAt) {
                    val entity = FavoriteStoryEntity(
                        id = storyId,
                        userId = uid,
                        title = data["title"] as? String ?: "",
                        author = data["author"] as? String ?: "",
                        coverUrl = data["coverUrl"] as? String,
                        description = data["description"] as? String ?: "",
                        readUrl = data["readUrl"] as? String,
                        source = data["source"] as? String ?: "GUTENDEX",
                        pageTitle = data["pageTitle"] as? String,
                        updatedAt = updatedAt
                    )
                    favoriteDao.insertFavorite(entity)
                } else if (local.updatedAt > updatedAt) {
                    uploadBookmark(local)
                }
            }
            
            // Xử lý các dấu trang cục bộ không có trên đám mây (tải chúng lên)
            val allLocal = favoriteDao.getAllFavorites(uid)
            val cloudIds = cloudBookmarks.map { it["storyId"] as? String }.toSet()
            allLocal.forEach { local ->
                if (!cloudIds.contains(local.id)) {
                    uploadBookmark(local)
                }
            }
        } catch (e: Exception) {
            Log.e("CloudSync", "Đồng bộ dấu trang thất bại", e)
        }
    }

    suspend fun uploadBookmark(favorite: FavoriteStoryEntity) {
        val uid = getUserId() ?: return
        val data = mapOf(
            "storyId" to favorite.id,
            "title" to favorite.title,
            "author" to favorite.author,
            "coverUrl" to favorite.coverUrl,
            "description" to favorite.description,
            "source" to favorite.source,
            "readUrl" to favorite.readUrl,
            "pageTitle" to favorite.pageTitle,
            "createdAt" to favorite.addedAt,
            "updatedAt" to favorite.updatedAt
        )
        try {
            firestore.collection("users").document(uid)
                .collection("bookmarks").document(favorite.id)
                .set(data, SetOptions.merge()).await()
        } catch (e: Exception) {
            Log.e("CloudSync", "Tải dấu trang lên thất bại", e)
        }
    }

    suspend fun deleteBookmarkFromCloud(storyId: String) {
        val uid = getUserId() ?: return
        try {
            firestore.collection("users").document(uid)
                .collection("bookmarks").document(storyId)
                .delete().await()
        } catch (e: Exception) {
            Log.e("CloudSync", "Xóa dấu trang thất bại", e)
        }
    }

    // --- Đồng bộ Metadata Truyện đã tải ---

    suspend fun syncDownloadsFromCloud() = withContext(Dispatchers.IO) {
        val uid = getUserId() ?: return@withContext
        try {
            val snapshot = firestore.collection("users").document(uid)
                .collection("downloads").get().await()
            
            snapshot.documents.forEach { doc ->
                val data = doc.data ?: return@forEach
                val storyId = data["storyId"] as? String ?: return@forEach
                val updatedAt = data["updatedAt"] as? Long ?: 0L
                
                val local = downloadedDao.getDownloadedStoryById(storyId, uid)
                if (local == null) {
                    // Chỉ chèn nếu chưa tồn tại cục bộ. 
                    // Nếu đã tồn tại cục bộ, nội dung cục bộ là ưu tiên.
                    val entity = DownloadedStoryEntity(
                        id = storyId,
                        userId = uid,
                        title = data["title"] as? String ?: "",
                        author = data["author"] as? String ?: "",
                        coverUrl = data["coverUrl"] as? String,
                        description = data["description"] as? String ?: "",
                        source = data["source"] as? String ?: "GUTENDEX",
                        readUrl = data["readUrl"] as? String,
                        pageTitle = data["pageTitle"] as? String,
                        localContent = null, // Các mục trên đám mây không có nội dung cục bộ cho đến khi được tải lại
                        localFilePath = null,
                        isLocalAvailable = false,
                        downloadedAt = data["downloadedAt"] as? Long ?: System.currentTimeMillis(),
                        updatedAt = updatedAt
                    )
                    downloadedDao.insertDownloadedStory(entity)
                }
            }
        } catch (e: Exception) {
            Log.e("CloudSync", "Đồng bộ danh sách tải xuống thất bại", e)
        }
    }

    suspend fun uploadDownloadedStory(story: Story) {
        val uid = getUserId() ?: return
        
        try {
            val data = mapOf(
                "storyId" to story.id,
                "title" to story.title,
                "author" to story.author,
                "coverUrl" to story.coverUrl,
                "description" to story.description,
                "source" to story.source.name,
                "readUrl" to story.readUrl,
                "pageTitle" to story.pageTitle,
                "downloadedAt" to System.currentTimeMillis(),
                "updatedAt" to System.currentTimeMillis()
            )

            firestore.collection("users").document(uid)
                .collection("downloads").document(story.id)
                .set(data, SetOptions.merge()).await()
        } catch (e: Exception) {
            Log.e("CloudSync", "Tải metadata tải xuống thất bại", e)
        }
    }

    suspend fun deleteDownloadFromCloud(storyId: String) {
        val uid = getUserId() ?: return
        try {
            firestore.collection("users").document(uid)
                .collection("downloads").document(storyId)
                .delete().await()
        } catch (e: Exception) {
            Log.e("CloudSync", "Xóa metadata tải xuống thất bại", e)
        }
    }
}
