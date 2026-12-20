package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.documentfile.provider.DocumentFile
import com.example.model.ExternalSubtitleFile
import com.example.model.RecentVideoEntry
import com.example.model.VideoFolder
import com.example.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object LocalMediaScanner {

    private val videoExtensions = setOf(
        "mp4", "mkv", "avi", "mov", "webm", "flv", "wmv", "m4v", "ts", "3gp", "mpg", "mpeg"
    )
    private val subtitleExtensions = setOf("srt", "ass", "ssa", "vtt")

    private val thumbnailCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val metadataCache = HashMap<String, VideoMeta>()

    data class VideoMeta(
        val durationMs: Long,
        val width: Int,
        val height: Int
    )

    suspend fun scanFolder(
        context: Context,
        treeUriString: String,
        recentMap: Map<String, RecentVideoEntry>
    ): VideoFolder = withContext(Dispatchers.IO) {
        val treeUri = Uri.parse(treeUriString)
        val rootDoc = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
        if (rootDoc == null || !rootDoc.exists() || !rootDoc.canRead()) {
            val fallbackName = treeUri.lastPathSegment?.substringAfterLast(':') ?: "Folder"
            return@withContext VideoFolder(
                uriString = treeUriString,
                name = fallbackName,
                videos = emptyList(),
                permissionLost = true
            )
        }

        val folderName = rootDoc.name ?: treeUri.lastPathSegment?.substringAfterLast(':') ?: "Folder"
        val children = runCatching { rootDoc.listFiles() }.getOrDefault(emptyArray())

        val subtitleMap = HashMap<String, ExternalSubtitleFile>()
        val rawVideos = mutableListOf<DocumentFile>()

        for (file in children) {
            if (!file.isFile) continue
            val name = file.name ?: continue
            val ext = name.substringAfterLast('.', "").lowercase()
            val mime = file.type.orEmpty().lowercase()

            when {
                ext in subtitleExtensions -> {
                    val base = normalizeBaseName(name)
                    subtitleMap.putIfAbsent(base, ExternalSubtitleFile(file.uri.toString(), name))
                    // Also index without trailing language tag (e.g. movie.ar.srt -> movie)
                    val strippedLang = base.substringBeforeLast('.')
                    if (strippedLang.isNotBlank() && strippedLang != base) {
                        subtitleMap.putIfAbsent(strippedLang, ExternalSubtitleFile(file.uri.toString(), name))
                    }
                }
                mime.startsWith("video/") || ext in videoExtensions -> {
                    rawVideos.add(file)
                }
            }
        }

        val videos = rawVideos.map { doc ->
            val uriStr = doc.uri.toString()
            val title = doc.name ?: "Video"
            val base = normalizeBaseName(title)
            val matchedSub = subtitleMap[base]
                ?: recentMap[uriStr]?.let { recent ->
                    if (!recent.subtitleUriString.isNullOrBlank() && !recent.subtitleName.isNullOrBlank()) {
                        ExternalSubtitleFile(recent.subtitleUriString, recent.subtitleName)
                    } else null
                }
            val meta = extractMeta(context, doc.uri)
            val recent = recentMap[uriStr]
            VideoItem(
                id = uriStr,
                uriString = uriStr,
                title = title,
                folderUriString = treeUriString,
                folderName = folderName,
                durationMs = meta.durationMs.takeIf { it > 0L } ?: (recent?.durationMs ?: 0L),
                sizeBytes = doc.length().coerceAtLeast(0L),
                lastModifiedMs = doc.lastModified().coerceAtLeast(0L),
                width = meta.width,
                height = meta.height,
                mimeType = doc.type ?: "video/*",
                matchingSubtitle = matchedSub,
                resumePositionMs = recent?.resumePositionMs ?: 0L,
                lastPlayedMs = recent?.lastPlayedMs ?: 0L
            )
        }

        VideoFolder(
            uriString = treeUriString,
            name = folderName,
            videos = videos,
            permissionLost = false
        )
    }

    suspend fun resolvePickedVideos(
        context: Context,
        uriStrings: List<String>,
        pickedBucketTitle: String,
        recentMap: Map<String, RecentVideoEntry>
    ): VideoFolder? = withContext(Dispatchers.IO) {
        if (uriStrings.isEmpty()) return@withContext null
        val items = mutableListOf<VideoItem>()
        for (uriStr in uriStrings) {
            val uri = Uri.parse(uriStr)
            val item = resolveSingleUri(context, uri, pickedBucketTitle, recentMap[uriStr])
            if (item != null) items.add(item)
        }
        if (items.isEmpty()) return@withContext null
        VideoFolder(
            uriString = PICKED_BUCKET_ID,
            name = pickedBucketTitle,
            isPickedBucket = true,
            videos = items
        )
    }

    suspend fun resolveSingleUri(
        context: Context,
        uri: Uri,
        folderName: String = "",
        recent: RecentVideoEntry? = null
    ): VideoItem? = withContext(Dispatchers.IO) {
        val uriStr = uri.toString()
        var displayName: String? = null
        var sizeBytes = 0L

        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }

        val finalTitle = displayName?.takeIf { it.isNotBlank() }
            ?: recent?.title
            ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "Video"

        val meta = extractMeta(context, uri)
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull() ?: "video/*"

        VideoItem(
            id = uriStr,
            uriString = uriStr,
            title = finalTitle,
            folderUriString = PICKED_BUCKET_ID,
            folderName = folderName.ifBlank { recent?.folderName.orEmpty() },
            durationMs = meta.durationMs.takeIf { it > 0L } ?: (recent?.durationMs ?: 0L),
            sizeBytes = sizeBytes.takeIf { it > 0L } ?: (recent?.sizeBytes ?: 0L),
            lastModifiedMs = recent?.lastPlayedMs ?: System.currentTimeMillis(),
            width = meta.width,
            height = meta.height,
            mimeType = mime,
            matchingSubtitle = if (!recent?.subtitleUriString.isNullOrBlank() && !recent?.subtitleName.isNullOrBlank()) {
                ExternalSubtitleFile(recent.subtitleUriString!!, recent.subtitleName!!)
            } else null,
            resumePositionMs = recent?.resumePositionMs ?: 0L,
            lastPlayedMs = recent?.lastPlayedMs ?: 0L
        )
    }

    fun getDisplayName(context: Context, uri: Uri): String {
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Subtitle"
    }

    suspend fun getThumbnail(context: Context, uriString: String): Bitmap? {
        thumbnailCache.get(uriString)?.let { return it }
        return withContext(Dispatchers.IO) {
            thumbnailCache.get(uriString)?.let { return@withContext it }
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, Uri.parse(uriString))
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                val frameTimeUs = if (duration > 5_000L) 2_000_000L else 0L
                val rawBitmap = retriever.getFrameAtTime(
                    frameTimeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: retriever.getFrameAtTime(0L)
                if (rawBitmap != null) {
                    val scaled = scaleDownBitmap(rawBitmap, maxWidth = 420)
                    if (scaled !== rawBitmap) rawBitmap.recycle()
                    thumbnailCache.put(uriString, scaled)
                    scaled
                } else {
                    null
                }
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
    }

    private fun extractMeta(context: Context, uri: Uri): VideoMeta {
        val key = uri.toString()
        metadataCache[key]?.let { return it }
        val retriever = MediaMetadataRetriever()
        val meta = try {
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            VideoMeta(duration, width, height)
        } catch (_: Throwable) {
            VideoMeta(0L, 0, 0)
        } finally {
            runCatching { retriever.release() }
        }
        if (meta.durationMs > 0L) {
            synchronized(metadataCache) {
                metadataCache[key] = meta
            }
        }
        return meta
    }

    private fun scaleDownBitmap(source: Bitmap, maxWidth: Int): Bitmap {
        if (source.width <= maxWidth) return source
        val ratio = maxWidth.toFloat() / source.width.toFloat()
        val targetHeight = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, maxWidth, targetHeight, true)
    }

    private fun normalizeBaseName(fileName: String): String {
        return fileName.substringBeforeLast('.').lowercase().trim()
    }

    const val PICKED_BUCKET_ID = "mada://picked_videos"
}
