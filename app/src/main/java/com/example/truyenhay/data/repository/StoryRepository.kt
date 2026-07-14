package com.example.truyenhay.data.repository

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.example.truyenhay.data.api.RetrofitClient
import com.example.truyenhay.data.local.*
import com.example.truyenhay.data.mapper.GutendexMapper
import com.example.truyenhay.data.mapper.WikisourceMapper
import com.example.truyenhay.data.model.Story
import com.example.truyenhay.data.model.StorySource
import com.example.truyenhay.data.model.dto.gutendex.GutendexBookResponse
import com.example.truyenhay.data.model.dto.wikisource.WikisourceParseResponse
import com.example.truyenhay.data.model.dto.wikisource.WikisourceSearchResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import okhttp3.Request
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import kotlin.coroutines.resume

class StoryRepository(context: Context) {

    private val gutendexApi = RetrofitClient.gutendexApi
    private val wikisourceApi = RetrofitClient.wikisourceApi
    private val wikimediaApi = RetrofitClient.wikimediaApi
    private val database = AppDatabase.getDatabase(context)
    private val favoriteDao = database.favoriteStoryDao()
    private val historyDao = database.readingHistoryDao()
    private val downloadedDao = database.downloadedStoryDao()
    private val importedDao = database.importedStoryDao()
    private val cloudRepository = CloudBookshelfRepository(context)
    private val okHttpClient = OkHttpClient()
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Tải nội dung HTML hoặc văn bản thô từ một URL trực tiếp.
     * Cho các sách từ Gutendex.
     */
    suspend fun fetchUrlContent(url: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(url).build()
            val response = okHttpClient.newCall(request).execute()
            if (response.isSuccessful) {
                Result.success(response.body?.string() ?: "")
            } else {
                Result.failure(Exception("Tải nội dung thất bại: ${response.code}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getWikisourcePageviews(pageTitle: String): Long = withContext(Dispatchers.IO) {
        try {
            val sdf = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
            val calendar = java.util.Calendar.getInstance()
            
            // Ngày kết thúc: hôm qua
            calendar.add(java.util.Calendar.DAY_OF_YEAR, -1)
            val end = sdf.format(calendar.time)
            
            // Ngày bắt đầu: 30 ngày trước
            calendar.add(java.util.Calendar.DAY_OF_YEAR, -29)
            val start = sdf.format(calendar.time)

            val response = wikimediaApi.getPageviews(
                project = "vi.wikisource.org",
                article = pageTitle,
                start = start,
                end = end
            ).execute()

            if (response.isSuccessful) {
                val totalViews = response.body()?.items?.sumOf { it.views } ?: 0L
                totalViews
            } else {
                0L
            }
        } catch (e: Exception) {
            0L
        }
    }

    fun getHomeStories(page: Int = 1, callback: (Result<List<Story>>) -> Unit) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        gutendexApi.getBooks(languages = "en", page = page).enqueue(object : Callback<GutendexBookResponse> {
            override fun onResponse(call: Call<GutendexBookResponse>, response: Response<GutendexBookResponse>) {
                if (response.isSuccessful) {
                    val dtos = response.body()?.results ?: emptyList()
                    callback(Result.success(dtos.map { GutendexMapper.mapToStory(it) }))
                } else {
                    handleHomeFallback(uid, callback, "Lỗi Gutendex: ${response.code()}")
                }
            }
            override fun onFailure(call: Call<GutendexBookResponse>, t: Throwable) {
                handleHomeFallback(uid, callback, t.message ?: "Lỗi mạng")
            }
        })
    }

    private fun handleHomeFallback(uid: String?, callback: (Result<List<Story>>) -> Unit, errorMsg: String) {
        if (uid != null) {
            repositoryScope.launch {
                val downloaded = getDownloadedStories(uid)
                if (downloaded.isNotEmpty()) {
                    callback(Result.success(downloaded))
                } else {
                    callback(Result.failure(Exception(errorMsg)))
                }
            }
        } else {
            callback(Result.failure(Exception(errorMsg)))
        }
    }

    fun searchGutendexStories(keyword: String, page: Int = 1, callback: (Result<List<Story>>) -> Unit) {
        gutendexApi.getBooks(search = keyword, languages = "en", page = page).enqueue(object : Callback<GutendexBookResponse> {
            override fun onResponse(call: Call<GutendexBookResponse>, response: Response<GutendexBookResponse>) {
                if (response.isSuccessful) {
                    val dtos = response.body()?.results ?: emptyList()
                    callback(Result.success(dtos.map { GutendexMapper.mapToStory(it) }))
                } else {
                    callback(Result.failure(Exception("Lỗi tìm kiếm Gutendex: ${response.code()}")))
                }
            }
            override fun onFailure(call: Call<GutendexBookResponse>, t: Throwable) {
                callback(Result.failure(t))
            }
        })
    }

    fun searchWikisourceStories(keyword: String, callback: (Result<List<Story>>) -> Unit) {
        wikisourceApi.search(keyword).enqueue(object : Callback<WikisourceSearchResponse> {
            override fun onResponse(call: Call<WikisourceSearchResponse>, response: Response<WikisourceSearchResponse>) {
                if (response.isSuccessful) {
                    val dtos = response.body()?.query?.search ?: emptyList()
                    callback(Result.success(dtos.map { WikisourceMapper.mapToStory(it) }))
                } else {
                    callback(Result.failure(Exception("Lỗi Wikisource: ${response.code()}")))
                }
            }
            override fun onFailure(call: Call<WikisourceSearchResponse>, t: Throwable) {
                callback(Result.failure(t))
            }
        })
    }

    fun getWikisourceHtml(pageTitle: String, callback: (Result<String>) -> Unit) {
        wikisourceApi.parse(pageTitle).enqueue(object : Callback<WikisourceParseResponse> {
            override fun onResponse(call: Call<WikisourceParseResponse>, response: Response<WikisourceParseResponse>) {
                if (response.isSuccessful) {
                    val html = response.body()?.parse?.text?.get("*")
                    if (html != null) {
                        callback(Result.success(html))
                    } else {
                        callback(Result.failure(Exception("Nội dung trống từ Wikisource")))
                    }
                } else {
                    callback(Result.failure(Exception("Lỗi phân giải Wikisource: ${response.code()}")))
                }
            }
            override fun onFailure(call: Call<WikisourceParseResponse>, t: Throwable) {
                callback(Result.failure(t))
            }
        })
    }

    // Lưu trữ cục bộ - Truyện yêu thích
    suspend fun addToFavorites(story: Story, userId: String) = withContext(Dispatchers.IO) {
        val entity = story.toFavoriteEntity(userId)
        favoriteDao.insertFavorite(entity)
        cloudRepository.uploadBookmark(entity)
    }

    suspend fun removeFromFavorites(storyId: String, userId: String) = withContext(Dispatchers.IO) {
        Log.d("Favorites", "Đang xóa truyện yêu thích storyId = $storyId cho người dùng = $userId")
        favoriteDao.deleteFavoriteById(storyId, userId)
        cloudRepository.deleteBookmarkFromCloud(storyId)
        
        // Xử lý các ID cũ cho Gutendex
        if (storyId.startsWith("gutendex_")) {
            val legacyId = storyId.removePrefix("gutendex_")
            Log.d("Favorites", "Đang thử xóa truyện yêu thích cũ storyId = $legacyId cho người dùng = $userId")
            favoriteDao.deleteFavoriteById(legacyId, userId)
            cloudRepository.deleteBookmarkFromCloud(legacyId)
        }
    }

    suspend fun getFavoriteStories(userId: String): List<Story> = withContext(Dispatchers.IO) {
        favoriteDao.getAllFavorites(userId).map { it.toStory() }
    }

    fun getFavoriteStoriesFlow(userId: String): Flow<List<Story>> {
        return favoriteDao.getAllFavoritesFlow(userId).map { list ->
            Log.d("Favorites", "Số lượng yêu thích = ${list.size} cho người dùng = $userId")
            list.map { it.toStory() }
        }
    }

    suspend fun isFavorite(storyId: String, userId: String): Boolean = withContext(Dispatchers.IO) {
        favoriteDao.isFavorite(storyId, userId)
    }

    // Lưu trữ cục bộ - Lịch sử
    suspend fun saveReadingHistory(story: Story, userId: String) = withContext(Dispatchers.IO) {
        historyDao.insertOrUpdateHistory(story.toHistoryEntity(userId))
    }

    suspend fun getReadingHistory(userId: String): List<Story> = withContext(Dispatchers.IO) {
        historyDao.getAllHistory(userId).map { it.toStory() }
    }

    suspend fun getRecentHistory(userId: String): List<Story> = withContext(Dispatchers.IO) {
        historyDao.getRecentHistory(userId).map { it.toStory() }
    }

    suspend fun getReadingHistoryById(storyId: String, userId: String): ReadingHistoryEntity? = withContext(Dispatchers.IO) {
        historyDao.getHistoryById(storyId, userId)
    }

    suspend fun updateReadingPosition(storyId: String, userId: String, scrollY: Int) = withContext(Dispatchers.IO) {
        historyDao.updateScrollPosition(storyId, userId, scrollY, System.currentTimeMillis())
    }

    suspend fun clearReadingHistory(userId: String) = withContext(Dispatchers.IO) {
        historyDao.clearHistory(userId)
    }

    // Đọc Ngoại tuyến
    suspend fun downloadStory(story: Story, userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val content = when (story.source) {
                StorySource.GUTENDEX -> {
                    val url = story.readUrl ?: return@withContext Result.failure(Exception("Không có URL đọc"))
                    fetchUrlContent(url).getOrThrow()
                }
                StorySource.WIKISOURCE_VI -> {
                    val pageTitle = story.pageTitle ?: return@withContext Result.failure(Exception("Không có tiêu đề trang"))
                    getWikisourceHtmlSuspend(pageTitle).getOrThrow()
                }
                StorySource.LOCAL_IMPORT, StorySource.LOCAL_PDF -> {
                    return@withContext Result.failure(Exception("Tệp đã nhập không cần tải thêm"))
                }
            }
            
            val entity = story.toDownloadedEntity(userId, content)
            downloadedDao.insertDownloadedStory(entity)
            cloudRepository.uploadDownloadedStory(story)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeDownloadedStory(storyId: String, userId: String, removeFromCloud: Boolean = false) = withContext(Dispatchers.IO) {
        if (removeFromCloud) {
            downloadedDao.deleteDownloadedStoryById(storyId, userId)
            cloudRepository.deleteDownloadFromCloud(storyId)
        } else {
            // Chỉ xóa nội dung cục bộ nhưng giữ lại bản ghi (với isLocalAvailable = false)
            val entity = downloadedDao.getDownloadedStoryById(storyId, userId)
            if (entity != null) {
                val updated = entity.copy(
                    localContent = null,
                    localFilePath = null,
                    isLocalAvailable = false,
                    updatedAt = System.currentTimeMillis()
                )
                downloadedDao.insertDownloadedStory(updated)
            }
        }
    }

    suspend fun getDownloadedStories(userId: String): List<Story> = withContext(Dispatchers.IO) {
        downloadedDao.getAllDownloadedStories(userId).map { it.toStory() }
    }

    suspend fun isDownloaded(storyId: String, userId: String): Boolean = withContext(Dispatchers.IO) {
        downloadedDao.isDownloaded(storyId, userId)
    }

    suspend fun getDownloadedStoryById(storyId: String, userId: String): DownloadedStoryEntity? = withContext(Dispatchers.IO) {
        downloadedDao.getDownloadedStoryById(storyId, userId)
    }

    suspend fun getOfflineContent(storyId: String, userId: String): String? = withContext(Dispatchers.IO) {
        downloadedDao.getDownloadedStoryById(storyId, userId)?.localContent
    }

    suspend fun clearAllDownloads(userId: String) = withContext(Dispatchers.IO) {
        downloadedDao.deleteAllDownloadedStories(userId)
    }

    suspend fun getDownloadedStoriesCount(userId: String): Int = withContext(Dispatchers.IO) {
        downloadedDao.getDownloadedStoriesCount(userId)
    }

    suspend fun getOfflineStorageSize(userId: String): Long = withContext(Dispatchers.IO) {
        downloadedDao.getTotalStorageSize(userId) ?: 0L
    }

    suspend fun getImportedStoryById(id: String, userId: String): Story? = withContext(Dispatchers.IO) {
        importedDao.getImportedStoryById(id, userId)?.toStory()
    }
    
    suspend fun getAllImportedStories(userId: String): List<Story> = withContext(Dispatchers.IO) {
        importedDao.getAllImportedStories(userId).map { it.toStory() }
    }
    
    suspend fun saveImportedStory(story: Story, userId: String) = withContext(Dispatchers.IO) {
        val entity = story.toImportedEntity(userId, story.pageTitle ?: "", "", "")
        importedDao.insertImportedStory(entity)
    }

    private suspend fun getWikisourceHtmlSuspend(pageTitle: String): Result<String> = suspendCancellableCoroutine { continuation ->
        getWikisourceHtml(pageTitle) { result ->
            continuation.resume(result)
        }
    }
}
