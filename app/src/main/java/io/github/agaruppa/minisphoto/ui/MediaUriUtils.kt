@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package io.github.agaruppa.minisphoto.ui

import android.content.ContentUris
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import io.github.agaruppa.minisphoto.data.MediaImage
import io.github.agaruppa.minisphoto.data.Mp4MetadataStripper
import io.github.agaruppa.minisphoto.data.SecureSharingMode
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal fun resolveVolumeName(path: String): String {
    if (path.startsWith("/storage/")) {
        val parts = path.split('/')
        if (parts.size > 2) {
            val candidate = parts[2]
            if (candidate != "emulated" && candidate != "self") {
                return candidate.lowercase(java.util.Locale.ROOT)
            }
        }
    }
    return "external"
}

internal fun canonicalMediaUri(context: android.content.Context, item: MediaImage): Uri {
    if (item.id > 0) {
        val vol = if (Build.VERSION.SDK_INT >= 29) resolveVolumeName(item.path) else "external"
        val baseTable = if (item.isVideo) {
            if (Build.VERSION.SDK_INT >= 29) MediaStore.Video.Media.getContentUri(vol)
            else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            if (Build.VERSION.SDK_INT >= 29) MediaStore.Images.Media.getContentUri(vol)
            else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        return ContentUris.withAppendedId(baseTable, item.id)
    }
    val uriPath = item.uri.path.orEmpty()
    if (item.uri.authority == "media" && (uriPath.contains("/images/media/") || uriPath.contains("/video/media/"))) {
        return item.uri.buildUpon().clearQuery().build()
    }
    if (item.path.isNotBlank()) {
        val vol = if (Build.VERSION.SDK_INT >= 29) resolveVolumeName(item.path) else "external"
        val baseTable = if (item.isVideo) {
            if (Build.VERSION.SDK_INT >= 29) MediaStore.Video.Media.getContentUri(vol)
            else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            if (Build.VERSION.SDK_INT >= 29) MediaStore.Images.Media.getContentUri(vol)
            else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        runCatching {
            context.contentResolver.query(
                baseTable,
                arrayOf(MediaStore.MediaColumns._ID),
                "${MediaStore.MediaColumns.DATA}=?",
                arrayOf(item.path),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(0)
                    if (id > 0) {
                        return ContentUris.withAppendedId(baseTable, id)
                    }
                }
            }
        }
    }
    return item.uri.buildUpon().clearQuery().build()
}

internal fun canonicalMediaUri(item: MediaImage): Uri {
    if (item.id > 0) {
        val vol = if (Build.VERSION.SDK_INT >= 29) resolveVolumeName(item.path) else "external"
        val baseTable = if (item.isVideo) {
            if (Build.VERSION.SDK_INT >= 29) MediaStore.Video.Media.getContentUri(vol)
            else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            if (Build.VERSION.SDK_INT >= 29) MediaStore.Images.Media.getContentUri(vol)
            else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        return ContentUris.withAppendedId(baseTable, item.id)
    }
    val uriPath = item.uri.path.orEmpty()
    if (item.uri.authority == "media" && (uriPath.contains("/images/media/") || uriPath.contains("/video/media/"))) {
        return item.uri.buildUpon().clearQuery().build()
    }
    return item.uri.buildUpon().clearQuery().build()
}

/**
 * Reports a failed share to the user and to logcat. Sharing must never fail silently:
 * an empty uri list or a swallowed startActivity() exception is invisible otherwise.
 */
internal fun reportShareFailure(
    context: android.content.Context,
    message: String,
    error: Throwable? = null
) {
    if (error != null) {
        android.util.Log.e("MinisPhoto", "share failed: $message", error)
    } else {
        android.util.Log.w("MinisPhoto", "share failed: $message")
    }
    runCatching {
        android.widget.Toast.makeText(
            context,
            context.getString(io.github.agaruppa.minisphoto.R.string.toast_share_failed),
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }
}

/**
 * Starts the system share chooser for an already built [target] intent and returns whether it
 * started. A context without an activity token (application, service, preview wrapper) requires
 * FLAG_ACTIVITY_NEW_TASK, otherwise startActivity() throws AndroidRuntimeException.
 */
internal fun startShareChooser(context: android.content.Context, target: Intent): Boolean {
    val chooser = Intent.createChooser(
        target,
        context.getString(io.github.agaruppa.minisphoto.R.string.action_share_media)
    )
    if (context !is android.app.Activity) {
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
        context.startActivity(chooser)
        true
    } catch (e: Exception) {
        reportShareFailure(context, "chooser start failed: ${e.javaClass.simpleName}: ${e.message}", e)
        false
    }
}

internal fun clearSharedMediaCache(context: android.content.Context) {
    val cacheDir = File(context.cacheDir, "shared_media")
    if (cacheDir.exists()) {
        cacheDir.listFiles()?.forEach { runCatching { it.delete() } }
    }
}

private fun copyToSharedCacheUri(context: android.content.Context, item: MediaImage): Uri? {
    val srcFile = File(item.path)
    if (!srcFile.exists() || !srcFile.canRead()) return null
    val cacheDir = File(context.cacheDir, "shared_media").apply { mkdirs() }
    val extension = item.name.substringAfterLast('.', "").ifBlank {
        srcFile.extension.ifBlank { if (item.isVideo) "mp4" else "jpg" }
    }
    val tempFile = runCatching {
        File.createTempFile("share_${item.id}_", ".$extension", cacheDir)
    }.getOrNull() ?: return null
    val copied = runCatching {
        srcFile.inputStream().use { input ->
            tempFile.outputStream().use { output -> input.copyTo(output) }
        }
        tempFile.length() > 0L
    }.getOrDefault(false)
    if (!copied) {
        tempFile.delete()
        return null
    }
    return runCatching {
        androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
    }.getOrElse {
        tempFile.delete()
        null
    }
}

internal fun getShareUri(context: android.content.Context, item: MediaImage): Uri {
    val isPrivateFile = item.path.isNotBlank() && item.path.startsWith(context.filesDir.absolutePath)
    if (isPrivateFile) {
        // Never grant direct FileProvider URI pointing inside filesDir/vault: always share via cache copy.
        return copyToSharedCacheUri(context, item) ?: runCatching {
            androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                java.io.File(item.path)
            )
        }.getOrElse { item.uri }
    }
    if (item.uri.scheme == "file") {
        // Prefer MediaStore content:// URI when available (works for SD cards without FileUriExposedException).
        val mediaUri = canonicalMediaUri(context, item)
        if (mediaUri.scheme == "content") return mediaUri
        // Fall back to FileProvider on direct file if configured, else copy into shared_media cache.
        return runCatching {
            androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                java.io.File(item.path)
            )
        }.getOrElse {
            copyToSharedCacheUri(context, item) ?: item.uri
        }
    }
    return item.uri
}

/**
 * Volume root of a MediaStore-style path: `/storage/emulated/0` (or `/sdcard`, `/storage/self/primary`)
 * for internal storage, `/storage/XXXX-XXXX` for an SD card / USB volume. `null` when outside storage.
 */
internal fun storageRootOf(path: String): String? {
    val clean = path.trim().trimEnd('/')
    if (clean == "/sdcard" || clean.startsWith("/sdcard/")) return "/sdcard"
    if (!clean.startsWith("/storage/")) return null
    val parts = clean.split('/')
    if (parts.size < 3) return null
    val volume = parts[2]
    val rootSegments = if (volume == "emulated" || volume == "self") 4 else 3
    if (parts.size < rootSegments) return null
    return parts.subList(0, rootSegments).joinToString("/")
}

internal fun isPathExcluded(mediaPath: String, excludedFolders: Set<String>): Boolean {
    if (excludedFolders.isEmpty() || mediaPath.isBlank()) return false
    val normalizedMedia = mediaPath.trim().trimEnd('/')
    // Path relative to its storage volume root, so the same folder on the SD card / /sdcard alias matches too.
    val root = storageRootOf(normalizedMedia)
    val mediaRelative = if (root != null) normalizedMedia.removePrefix(root).trimStart('/') else normalizedMedia.trimStart('/')
    for (raw in excludedFolders) {
        val clean = raw.trim().trimEnd('/')
        if (clean.isBlank()) continue
        if (normalizedMedia.equals(clean, ignoreCase = true) || normalizedMedia.startsWith("$clean/", ignoreCase = true)) {
            return true
        }
        val cleanRoot = storageRootOf(clean)
        val rel = if (cleanRoot != null) {
            // If entry is a full path with volume root, compare against same-volume alias or storage-relative path
            // only when volume types match (internal aliases /storage/emulated/0 <-> /sdcard <-> /storage/self/primary).
            val mediaIsInternal = root != null && (root == "/sdcard" || root.startsWith("/storage/emulated/") || root == "/storage/self/primary")
            val cleanIsInternal = cleanRoot == "/sdcard" || cleanRoot.startsWith("/storage/emulated/") || cleanRoot == "/storage/self/primary"
            if (mediaIsInternal && cleanIsInternal) clean.removePrefix(cleanRoot).trimStart('/') else ""
        } else {
            clean.removePrefix("/")
        }
        if (rel.isBlank()) continue
        if (mediaRelative.equals(rel, ignoreCase = true) || mediaRelative.startsWith("$rel/", ignoreCase = true)) {
            return true
        }
    }
    return false
}

internal fun shouldIncludeMediaPath(
    mediaPath: String,
    mode: io.github.agaruppa.minisphoto.data.FolderFilterMode,
    excludedFolders: Set<String>,
    includedFolders: Set<String>,
): Boolean {
    return when (mode) {
        io.github.agaruppa.minisphoto.data.FolderFilterMode.BLACKLIST -> !isPathExcluded(mediaPath, excludedFolders)
        // An empty whitelist shows an empty feed instead of the whole library: the user
        // explicitly switched to "only these folders" and has not added one yet.
        io.github.agaruppa.minisphoto.data.FolderFilterMode.WHITELIST -> isPathExcluded(mediaPath, includedFolders)
    }
}

private val GPS_METADATA_TAGS = listOf(
    ExifInterface.TAG_GPS_LATITUDE,
    ExifInterface.TAG_GPS_LATITUDE_REF,
    ExifInterface.TAG_GPS_LONGITUDE,
    ExifInterface.TAG_GPS_LONGITUDE_REF,
    ExifInterface.TAG_GPS_ALTITUDE,
    ExifInterface.TAG_GPS_ALTITUDE_REF,
    ExifInterface.TAG_GPS_TIMESTAMP,
    ExifInterface.TAG_GPS_DATESTAMP,
    ExifInterface.TAG_GPS_PROCESSING_METHOD,
    ExifInterface.TAG_GPS_AREA_INFORMATION,
    ExifInterface.TAG_GPS_SPEED,
    ExifInterface.TAG_GPS_SPEED_REF,
    ExifInterface.TAG_GPS_TRACK,
    ExifInterface.TAG_GPS_TRACK_REF,
    ExifInterface.TAG_GPS_IMG_DIRECTION,
    ExifInterface.TAG_GPS_IMG_DIRECTION_REF,
    ExifInterface.TAG_GPS_DEST_LATITUDE,
    ExifInterface.TAG_GPS_DEST_LATITUDE_REF,
    ExifInterface.TAG_GPS_DEST_LONGITUDE,
    ExifInterface.TAG_GPS_DEST_LONGITUDE_REF,
    ExifInterface.TAG_GPS_DEST_BEARING,
    ExifInterface.TAG_GPS_DEST_BEARING_REF,
    ExifInterface.TAG_GPS_DEST_DISTANCE,
    ExifInterface.TAG_GPS_DEST_DISTANCE_REF,
    ExifInterface.TAG_GPS_DIFFERENTIAL,
    ExifInterface.TAG_GPS_H_POSITIONING_ERROR,
)

private val ALL_METADATA_TAGS = GPS_METADATA_TAGS + listOf(
    ExifInterface.TAG_MAKE,
    ExifInterface.TAG_MODEL,
    ExifInterface.TAG_SOFTWARE,
    ExifInterface.TAG_ARTIST,
    ExifInterface.TAG_COPYRIGHT,
    ExifInterface.TAG_IMAGE_DESCRIPTION,
    ExifInterface.TAG_USER_COMMENT,
    ExifInterface.TAG_DATETIME,
    ExifInterface.TAG_DATETIME_ORIGINAL,
    ExifInterface.TAG_DATETIME_DIGITIZED,
    ExifInterface.TAG_SUBSEC_TIME,
    ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
    ExifInterface.TAG_SUBSEC_TIME_DIGITIZED,
    ExifInterface.TAG_OFFSET_TIME,
    ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
    ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
    ExifInterface.TAG_CAMERA_OWNER_NAME,
    ExifInterface.TAG_BODY_SERIAL_NUMBER,
    ExifInterface.TAG_IMAGE_UNIQUE_ID,
    ExifInterface.TAG_LENS_MAKE,
    ExifInterface.TAG_LENS_MODEL,
    ExifInterface.TAG_LENS_SERIAL_NUMBER,
    ExifInterface.TAG_LENS_SPECIFICATION,
    ExifInterface.TAG_DEVICE_SETTING_DESCRIPTION,
    ExifInterface.TAG_EXPOSURE_TIME,
    ExifInterface.TAG_F_NUMBER,
    ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
    ExifInterface.TAG_SHUTTER_SPEED_VALUE,
    ExifInterface.TAG_APERTURE_VALUE,
    ExifInterface.TAG_BRIGHTNESS_VALUE,
    ExifInterface.TAG_EXPOSURE_BIAS_VALUE,
    ExifInterface.TAG_MAX_APERTURE_VALUE,
    ExifInterface.TAG_SUBJECT_DISTANCE,
    ExifInterface.TAG_METERING_MODE,
    ExifInterface.TAG_LIGHT_SOURCE,
    ExifInterface.TAG_FLASH,
    ExifInterface.TAG_FOCAL_LENGTH,
    ExifInterface.TAG_MAKER_NOTE,
    "XPTitle",
    "XPComment",
    "XPAuthor",
    "XPKeywords",
    "XPSubject",
)

internal suspend fun prepareShareUris(
    context: android.content.Context,
    items: List<MediaImage>,
    mode: SecureSharingMode
): List<Uri> = withContext(Dispatchers.IO) {
    if (mode == SecureSharingMode.OFF) {
        return@withContext items.map { getShareUri(context, it) }
    }

    val cacheDir = File(context.cacheDir, "shared_media").apply { mkdirs() }
    val now = System.currentTimeMillis()
    cacheDir.listFiles()?.forEach { file ->
        if (now - file.lastModified() > 30 * 60 * 1000L) {
            file.delete()
        }
    }

    val tagsToRemove = if (mode == SecureSharingMode.STRIP_ALL) ALL_METADATA_TAGS else GPS_METADATA_TAGS

    items.mapNotNull { item ->
        if (item.isVideo) {
            shareVideo(context, item, mode, cacheDir)
        } else {
            val extension = item.name.substringAfterLast('.', "").ifBlank {
                when {
                    item.mimeType.contains("png") -> "png"
                    item.mimeType.contains("webp") -> "webp"
                    else -> "jpg"
                }
            }
            val tempFile = runCatching {
                File.createTempFile("share_${item.id}_", ".$extension", cacheDir)
            }.getOrNull() ?: return@mapNotNull null

            val copySuccess = runCatching {
                val inputStream = if (item.path.startsWith(context.filesDir.absolutePath)) {
                    File(item.path).inputStream()
                } else {
                    context.contentResolver.openInputStream(item.uri)
                } ?: return@runCatching false

                inputStream.use { input ->
                    tempFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                true
            }.getOrDefault(false)

            if (copySuccess && tempFile.exists() && tempFile.length() > 0) {
                val stripSuccess = runCatching {
                    val exif = ExifInterface(tempFile.absolutePath)
                    tagsToRemove.forEach { tag ->
                        exif.setAttribute(tag, null)
                    }
                    exif.saveAttributes()
                    true
                }.getOrDefault(false)

                if (!stripSuccess) {
                    // ExifInterface could not rewrite this container (PNG/HEIF/read-only or
                    // damaged file). Sharing the plain copy is still better than sharing nothing:
                    // keep the copy and report the failure in the log.
                    android.util.Log.w(
                        "MinisPhoto",
                        "share: metadata strip failed for ${item.name} (${item.mimeType}), sharing unstripped copy"
                    )
                }
                runCatching {
                    androidx.core.content.FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        tempFile
                    )
                }.getOrElse { error ->
                    android.util.Log.e(
                        "MinisPhoto",
                        "share: FileProvider uri failed for ${item.name}",
                        error
                    )
                    tempFile.delete()
                    null
                }
            } else {
                tempFile.delete()
                null
            }
        }
    }
}

private fun shareVideo(
    context: android.content.Context,
    item: MediaImage,
    mode: SecureSharingMode,
    cacheDir: File
): Uri? {
    val extension = item.name.substringAfterLast('.', "").lowercase().ifBlank {
        when {
            item.mimeType.contains("quicktime", ignoreCase = true) -> "mov"
            item.mimeType.contains("3gpp", ignoreCase = true) -> "3gp"
            else -> "mp4"
        }
    }
    val isMp4 = item.mimeType.contains("mp4", ignoreCase = true) ||
        item.mimeType.contains("quicktime", ignoreCase = true) ||
        extension in setOf("mp4", "m4v", "mov", "3gp", "3g2")
    if (!isMp4) return getShareUri(context, item)

    val tempFile = runCatching {
        File.createTempFile("share_${item.id}_", ".$extension", cacheDir)
    }.getOrNull() ?: return null

    val stripped = runCatching {
        val source = if (item.path.startsWith(context.filesDir.absolutePath)) {
            File(item.path).inputStream()
        } else {
            context.contentResolver.openInputStream(item.uri)
        } ?: return@runCatching false

        source.use { input ->
            tempFile.outputStream().use { output ->
                Mp4MetadataStripper.strip(
                    input = input,
                    output = output,
                    stripAll = mode == SecureSharingMode.STRIP_ALL
                )
            }
        }
    }.getOrDefault(false)

    if (!stripped) {
        tempFile.delete()
        android.util.Log.w(
            "MinisPhoto",
            "share: metadata strip failed for video ${item.name}, falling back to original share URI"
        )
        return getShareUri(context, item)
    }
    if (tempFile.length() <= 0) {
        tempFile.delete()
        return null
    }
    return runCatching {
        androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
    }.getOrElse { error ->
        android.util.Log.e("MinisPhoto", "share: FileProvider uri failed for video ${item.name}", error)
        tempFile.delete()
        null
    }
}
