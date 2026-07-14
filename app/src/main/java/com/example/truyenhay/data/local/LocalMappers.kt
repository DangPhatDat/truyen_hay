package com.example.truyenhay.data.local

import com.example.truyenhay.data.model.Story
import com.example.truyenhay.data.model.StorySource

fun FavoriteStoryEntity.toStory(): Story {
    return Story(
        id = this.id,
        title = this.title,
        author = this.author,
        coverUrl = this.coverUrl,
        description = this.description,
        source = StorySource.valueOf(this.source),
        readUrl = this.readUrl,
        pageTitle = this.pageTitle,
        downloadCount = this.downloadCount,
        updatedAt = this.updatedAt,
        isLocalAvailable = true // Favorites are usually just links, but they don't have "downloaded" content logic here
    )
}

fun Story.toFavoriteEntity(userId: String): FavoriteStoryEntity {
    return FavoriteStoryEntity(
        id = this.id,
        userId = userId,
        title = this.title,
        author = this.author,
        coverUrl = this.coverUrl,
        description = this.description,
        readUrl = this.readUrl,
        source = this.source.name,
        pageTitle = this.pageTitle,
        downloadCount = this.downloadCount,
        updatedAt = this.updatedAt
    )
}

fun Story.toHistoryEntity(userId: String): ReadingHistoryEntity {
    return ReadingHistoryEntity(
        id = this.id,
        userId = userId,
        title = this.title,
        author = this.author,
        coverUrl = this.coverUrl,
        description = this.description,
        source = this.source.name,
        readUrl = this.readUrl,
        pageTitle = this.pageTitle,
        downloadCount = this.downloadCount,
        scrollY = this.scrollY,
        lastReadAt = if (this.lastReadAt > 0) this.lastReadAt else System.currentTimeMillis()
    )
}

fun ReadingHistoryEntity.toStory(): Story {
    return Story(
        id = this.id,
        title = this.title,
        author = this.author,
        coverUrl = this.coverUrl,
        description = this.description,
        source = StorySource.valueOf(this.source),
        readUrl = this.readUrl,
        pageTitle = this.pageTitle,
        downloadCount = this.downloadCount,
        lastReadAt = this.lastReadAt,
        scrollY = this.scrollY
    )
}

fun DownloadedStoryEntity.toStory(): Story {
    return Story(
        id = this.id,
        title = this.title,
        author = this.author,
        coverUrl = this.coverUrl,
        description = this.description,
        source = StorySource.valueOf(this.source),
        readUrl = this.readUrl,
        pageTitle = this.pageTitle,
        localContent = this.localContent,
        localFilePath = if (this.isLocalAvailable) this.localFilePath else null,
        downloadCount = this.downloadCount,
        updatedAt = this.updatedAt,
        isLocalAvailable = this.isLocalAvailable
    )
}

fun Story.toDownloadedEntity(userId: String, content: String?): DownloadedStoryEntity {
    return DownloadedStoryEntity(
        id = this.id,
        userId = userId,
        title = this.title,
        author = this.author,
        coverUrl = this.coverUrl,
        description = this.description,
        source = this.source.name,
        readUrl = this.readUrl,
        pageTitle = this.pageTitle,
        localContent = content,
        isLocalAvailable = content != null || this.localFilePath != null,
        downloadCount = this.downloadCount,
        updatedAt = this.updatedAt
    )
}

fun ImportedStoryEntity.toStory(): Story {
    return Story(
        id = this.id,
        title = this.title,
        author = this.author,
        coverUrl = this.coverUrl,
        description = this.description,
        source = StorySource.valueOf(this.source),
        pageTitle = this.fileName,
        localContent = this.localContent,
        localFilePath = this.localFilePath,
        updatedAt = this.updatedAt,
        isLocalAvailable = true
    )
}

fun Story.toImportedEntity(userId: String, fileName: String, mimeType: String, fileType: String): ImportedStoryEntity {
    return ImportedStoryEntity(
        id = this.id,
        userId = userId,
        title = this.title,
        author = this.author,
        description = this.description,
        fileName = fileName,
        mimeType = mimeType,
        fileType = fileType,
        source = this.source.name,
        localContent = this.localContent,
        localFilePath = this.localFilePath,
        coverUrl = this.coverUrl,
        importedAt = System.currentTimeMillis(),
        lastOpenedAt = System.currentTimeMillis(),
        updatedAt = this.updatedAt
    )
}
