package com.example.truyenhay.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.truyenhay.data.local.AppDatabase
import com.example.truyenhay.data.local.ImportedStoryEntity
import com.example.truyenhay.data.local.toStory
import com.example.truyenhay.data.model.Story
import com.example.truyenhay.data.model.StorySource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipInputStream

class ImportRepository(private val context: Context) {
    private val importedStoryDao = AppDatabase.getDatabase(context).importedStoryDao()

    suspend fun importFile(uri: Uri, userId: String): Result<Story> = withContext(Dispatchers.IO) {
        try {
            val contentResolver = context.contentResolver
            var fileName = ""
            var fileSize = 0L
            
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    fileName = cursor.getString(nameIndex)
                    fileSize = cursor.getLong(sizeIndex)
                }
            }

            if (fileSize > 50 * 1024 * 1024) { // Giới hạn 50MB
                return@withContext Result.failure(Exception("File quá lớn, vui lòng chọn file khác."))
            }

            val mimeType = contentResolver.getType(uri) ?: "application/octet-stream"
            val extension = fileName.substringAfterLast('.', "").lowercase()
            
            val fileType = when {
                mimeType == "text/plain" || extension == "txt" -> "TXT"
                mimeType == "text/html" || extension == "html" || extension == "htm" -> "HTML"
                mimeType == "application/epub+zip" || extension == "epub" -> "EPUB"
                mimeType == "application/pdf" || extension == "pdf" -> "PDF"
                else -> return@withContext Result.failure(Exception("Định dạng này chưa được hỗ trợ."))
            }

            val id = UUID.randomUUID().toString()
            val internalFile = File(context.filesDir, "imported_${userId}_$id.$extension")
            
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(internalFile).use { output ->
                    input.copyTo(output)
                }
            }

            var localContent: String? = null
            if (fileType == "TXT") {
                localContent = processTxtFile(internalFile)
            } else if (fileType == "HTML") {
                localContent = internalFile.readText()
            } else if (fileType == "EPUB") {
                localContent = processEpubFile(internalFile)
                if (localContent == null) {
                    internalFile.delete()
                    return@withContext Result.failure(Exception("Không thể đọc file EPUB này."))
                }
            }

            val source = if (fileType == "PDF") StorySource.LOCAL_PDF else StorySource.LOCAL_IMPORT
            
            val importedEntity = ImportedStoryEntity(
                id = id,
                userId = userId,
                title = fileName.substringBeforeLast('.'),
                author = "Tệp hệ thống",
                description = "File được nhập từ thiết bị",
                fileName = fileName,
                mimeType = mimeType,
                fileType = fileType,
                source = source.name,
                localContent = localContent,
                localFilePath = internalFile.absolutePath,
                coverUrl = null,
                importedAt = System.currentTimeMillis(),
                lastOpenedAt = System.currentTimeMillis()
            )

            importedStoryDao.insertImportedStory(importedEntity)

            Result.success(importedEntity.toStory())
        } catch (e: Exception) {
            Log.e("ImportRepository", "Nhập file thất bại", e)
            Result.failure(Exception("Không thể nhập file này: ${e.message}"))
        }
    }

    private fun processTxtFile(file: File): String {
        val text = file.readText()
        val escaped = text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
        
        return escaped.split("\n").joinToString("") { line ->
            if (line.trim().isEmpty()) "<p><br></p>" else "<p>$line</p>"
        }
    }

    private fun processEpubFile(file: File): String? {
        try {
            // Trích xuất EPUB cơ bản
            val chapters = mutableListOf<String>()
            ZipInputStream(file.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name.endsWith(".xhtml") || entry.name.endsWith(".html")) {
                        val content = zip.readBytes().toString(Charsets.UTF_8)
                        // Trích xuất nội dung body nếu có thể
                        val bodyMatch = "<body[^>]*>(.*?)</body>".toRegex(RegexOption.DOT_MATCHES_ALL).find(content)
                        chapters.add(bodyMatch?.groupValues?.get(1) ?: content)
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            return if (chapters.isNotEmpty()) chapters.joinToString("<hr/>") else null
        } catch (e: Exception) {
            return null
        }
    }

    suspend fun getImportedStories(userId: String): List<Story> = withContext(Dispatchers.IO) {
        importedStoryDao.getAllImportedStories(userId).map { it.toStory() }
    }

    suspend fun deleteImportedStory(id: String, userId: String) = withContext(Dispatchers.IO) {
        val entity = importedStoryDao.getImportedStoryById(id, userId)
        entity?.localFilePath?.let { File(it).delete() }
        importedStoryDao.deleteImportedStoryById(id, userId)
    }

    suspend fun updateLastOpenedAt(id: String, userId: String) = withContext(Dispatchers.IO) {
        importedStoryDao.updateLastOpenedAt(id, userId, System.currentTimeMillis())
    }
}
