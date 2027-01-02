package io.github.agaruppa.minisphoto.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import io.github.agaruppa.minisphoto.data.LibraryPreferences
import coil3.request.allowHardware
import io.github.agaruppa.minisphoto.data.MediaImage
import io.github.agaruppa.minisphoto.data.StorageAccess
import io.github.agaruppa.minisphoto.data.isRaw
import io.github.agaruppa.minisphoto.data.isSvg
import io.github.agaruppa.minisphoto.decoder.ExifOrientationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.aomedia.avif.android.AvifDecoder
import java.io.File
import java.nio.ByteBuffer

internal suspend fun loadEditorPreview(context: Context, image: MediaImage): Bitmap? = withContext(Dispatchers.IO) {
    val isFile = image.uri.scheme == "file" || image.path.startsWith(context.filesDir.absolutePath)
    val standardBitmap = runCatching {
        if (image.isRaw || Build.VERSION.SDK_INT < 28) {
            ExifOrientationHelper.decodeWithBitmapFactoryAndExif(
                context = context,
                uri = image.uri,
                path = image.path,
                maxDimPx = 1600,
            )
        } else {
            val source = if (isFile) ImageDecoder.createSource(File(image.path))
            else ImageDecoder.createSource(context.contentResolver, image.uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val scale = minOf(1f, 1600f / maxOf(info.size.width, info.size.height))
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1)
                )
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
    }.getOrNull()

    if (standardBitmap != null) return@withContext standardBitmap

    val avifBitmap = runCatching {
        val bytes = if (isFile) {
            File(image.path).readBytes()
        } else {
            context.contentResolver.openInputStream(image.uri)?.use { it.readBytes() }
        }
        if (bytes != null && bytes.isNotEmpty()) {
            val buffer = ByteBuffer.allocateDirect(bytes.size).apply {
                put(bytes)
                flip()
            }
            if (AvifDecoder.isAvifImage(buffer)) {
                val info = AvifDecoder.Info()
                if (AvifDecoder.getInfo(buffer, bytes.size, info)) {
                    val scale = minOf(1f, 1600f / maxOf(info.width, info.height))
                    val targetW = (info.width * scale).toInt().coerceAtLeast(1)
                    val targetH = (info.height * scale).toInt().coerceAtLeast(1)
                    val fullBitmap = Bitmap.createBitmap(info.width, info.height, Bitmap.Config.ARGB_8888)
                    if (AvifDecoder.decode(buffer, bytes.size, fullBitmap)) {
                        if (targetW != info.width || targetH != info.height) {
                            val scaled = Bitmap.createScaledBitmap(fullBitmap, targetW, targetH, true)
                            fullBitmap.recycle()
                            scaled
                        } else {
                            fullBitmap
                        }
                    } else {
                        fullBitmap.recycle()
                        null
                    }
                } else null
            } else null
        } else null
    }.getOrNull()

    if (avifBitmap != null) avifBitmap
    else if (image.isSvg) {
        runCatching {
            val req = coil3.request.ImageRequest.Builder(context)
                .data(image.uri)
                .size(1600, 1600)
                .build()
            val res = coil3.SingletonImageLoader.get(context).execute(req)
            (res.image as? coil3.BitmapImage)?.bitmap
        }.getOrNull()
    } else null
}

private val EXIF_TAGS_TO_PRESERVE = listOf(
    ExifInterface.TAG_MAKE,
    ExifInterface.TAG_MODEL,
    ExifInterface.TAG_LENS_MAKE,
    ExifInterface.TAG_LENS_MODEL,
    ExifInterface.TAG_F_NUMBER,
    ExifInterface.TAG_APERTURE_VALUE,
    ExifInterface.TAG_EXPOSURE_TIME,
    ExifInterface.TAG_SHUTTER_SPEED_VALUE,
    @Suppress("DEPRECATION")
    ExifInterface.TAG_ISO_SPEED_RATINGS,
    ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
    ExifInterface.TAG_FOCAL_LENGTH,
    ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM,
    ExifInterface.TAG_FLASH,
    ExifInterface.TAG_WHITE_BALANCE,
    ExifInterface.TAG_SCENE_CAPTURE_TYPE,
    ExifInterface.TAG_EXPOSURE_BIAS_VALUE,
    ExifInterface.TAG_EXPOSURE_PROGRAM,
    ExifInterface.TAG_METERING_MODE,
    ExifInterface.TAG_LIGHT_SOURCE,
    ExifInterface.TAG_COLOR_SPACE,
    ExifInterface.TAG_DIGITAL_ZOOM_RATIO,
    ExifInterface.TAG_DATETIME_ORIGINAL,
    ExifInterface.TAG_DATETIME,
    ExifInterface.TAG_DATETIME_DIGITIZED,
    ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
    ExifInterface.TAG_OFFSET_TIME,
    ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
    ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
    ExifInterface.TAG_SUBSEC_TIME,
    ExifInterface.TAG_SUBSEC_TIME_DIGITIZED,
    ExifInterface.TAG_IMAGE_DESCRIPTION,
    ExifInterface.TAG_USER_COMMENT,
    ExifInterface.TAG_ARTIST,
    ExifInterface.TAG_COPYRIGHT,
    "DocumentName",
    "XPTitle",
    "XPComment",
    "XPAuthor",
    "XPKeywords",
    "XPSubject",
    ExifInterface.TAG_GPS_LATITUDE,
    ExifInterface.TAG_GPS_LATITUDE_REF,
    ExifInterface.TAG_GPS_LONGITUDE,
    ExifInterface.TAG_GPS_LONGITUDE_REF,
    ExifInterface.TAG_GPS_ALTITUDE,
    ExifInterface.TAG_GPS_ALTITUDE_REF,
    ExifInterface.TAG_GPS_TIMESTAMP,
    ExifInterface.TAG_GPS_DATESTAMP,
    ExifInterface.TAG_GPS_PROCESSING_METHOD,
    ExifInterface.TAG_GPS_IMG_DIRECTION,
    ExifInterface.TAG_GPS_IMG_DIRECTION_REF,
    ExifInterface.TAG_GPS_SPEED,
    ExifInterface.TAG_GPS_SPEED_REF,
    ExifInterface.TAG_IMAGE_UNIQUE_ID
)

internal fun readEditorExifTags(context: Context, sourceImage: MediaImage): Map<String, String> {
    return runCatching {
        val directFile = sourceImage.path.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() && it.canRead() }
        val srcExif = (if (directFile != null) {
            runCatching { ExifInterface(directFile) }.getOrNull()
        } else null) ?: run {
            val targetUri = if (Build.VERSION.SDK_INT >= 29 && sourceImage.uri.scheme == android.content.ContentResolver.SCHEME_CONTENT) {
                runCatching { MediaStore.setRequireOriginal(sourceImage.uri) }.getOrDefault(sourceImage.uri)
            } else sourceImage.uri
            runCatching {
                context.contentResolver.openInputStream(targetUri)?.use { ExifInterface(it) }
            }.getOrNull() ?: if (targetUri != sourceImage.uri) {
                runCatching {
                    context.contentResolver.openInputStream(sourceImage.uri)?.use { ExifInterface(it) }
                }.getOrNull()
            } else null
        } ?: return emptyMap()

        val map = mutableMapOf<String, String>()
        for (tag in EXIF_TAGS_TO_PRESERVE) {
            val value = when (tag) {
                ExifInterface.TAG_USER_COMMENT -> io.github.agaruppa.minisphoto.data.decodeExifUserComment(srcExif)
                ExifInterface.TAG_IMAGE_DESCRIPTION -> io.github.agaruppa.minisphoto.data.decodeExifTagSmartly(srcExif, tag)
                else -> srcExif.getAttribute(tag)
            }
            if (!value.isNullOrBlank()) {
                map[tag] = value
            }
        }
        val effectiveTitle = sourceImage.title.takeIf {
            it.isNotBlank() && it != sourceImage.name && it != sourceImage.name.substringBeforeLast('.')
        }
        if (effectiveTitle != null) {
            map["DocumentName"] = effectiveTitle
            map["XPTitle"] = effectiveTitle
        }
        map
    }.onFailure { error ->
        android.util.Log.w("MinisPhoto", "editor: EXIF read failed for ${sourceImage.name}", error)
    }.getOrDefault(emptyMap())
}

private fun applyExifTags(dstExif: ExifInterface, tags: Map<String, String>) {
    for ((tag, value) in tags) {
        if (tag == ExifInterface.TAG_USER_COMMENT || tag == ExifInterface.TAG_IMAGE_DESCRIPTION) {
            io.github.agaruppa.minisphoto.data.setExifAttributeUnicode(dstExif, tag, value)
        } else {
            dstExif.setAttribute(tag, value)
        }
    }
    dstExif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
    dstExif.setAttribute(ExifInterface.TAG_SOFTWARE, "Minis Photo")
}

private fun applyExifToFile(file: File, tags: Map<String, String>) {
    if (tags.isEmpty() || !file.exists()) return
    runCatching {
        val exif = ExifInterface(file)
        applyExifTags(exif, tags)
        exif.saveAttributes()
    }
}

/** True when the file lives on the primary shared volume (/storage/emulated/<user>), not on an SD card. */
private fun isOnPrimaryStorage(file: File): Boolean {
    val primaryRoot = runCatching { android.os.Environment.getExternalStorageDirectory().absolutePath }.getOrNull()
        ?: return false
    val path = file.absolutePath
    return path == primaryRoot || path.startsWith("$primaryRoot/")
}

private enum class DirectWriteResult { OK, PERMISSION_OR_PATH_FALLBACK, FATAL_IO }

private fun isPermissionOrPathError(error: Throwable): Boolean {
    if (error is SecurityException || error is java.nio.file.AccessDeniedException || error is java.io.FileNotFoundException) {
        return true
    }
    var cur: Throwable? = error
    while (cur != null) {
        if (cur is android.system.ErrnoException) {
            return cur.errno == android.system.OsConstants.EACCES ||
                cur.errno == android.system.OsConstants.EPERM ||
                cur.errno == android.system.OsConstants.EROFS ||
                cur.errno == android.system.OsConstants.ENOENT ||
                cur.errno == android.system.OsConstants.ENAMETOOLONG
        }
        val msg = cur.message.orEmpty()
        if (msg.contains("ENOSPC", ignoreCase = true) || msg.contains("No space left", ignoreCase = true)) {
            return false
        }
        if (msg.contains("EACCES", ignoreCase = true) || msg.contains("Permission denied", ignoreCase = true)) {
            return true
        }
        cur = cur.cause
    }
    return false
}

/**
 * Atomic in-place overwrite: bytes go to a hidden sibling temp file, EXIF is applied there, then
 * the temp file is moved over the original. A failure at any step leaves the original untouched.
 * Distinguishes permission/path errors (safe to fall back to MediaStore URI consent) from fatal
 * I/O errors such as ENOSPC where falling back to an unatomic OutputStream would destroy the original.
 */
private fun writeViaTempFile(targetFile: File, bytes: ByteArray, tags: Map<String, String>): DirectWriteResult {
    val parent = targetFile.absoluteFile.parentFile ?: return DirectWriteResult.PERMISSION_OR_PATH_FALLBACK
    val tempFile = File(parent, ".${targetFile.name}.minisphoto_tmp")
    return try {
        tempFile.writeBytes(bytes)
        applyExifToFile(tempFile, tags)
        java.nio.file.Files.move(
            tempFile.toPath(),
            targetFile.toPath(),
            java.nio.file.StandardCopyOption.REPLACE_EXISTING
        )
        DirectWriteResult.OK
    } catch (error: Throwable) {
        if (error is kotlinx.coroutines.CancellationException) throw error
        android.util.Log.w("MinisPhoto", "editor: direct overwrite of ${targetFile.name} failed", error)
        runCatching { tempFile.delete() }
        if (isPermissionOrPathError(error)) DirectWriteResult.PERMISSION_OR_PATH_FALLBACK else DirectWriteResult.FATAL_IO
    }
}

private fun openTruncatingOutputStream(context: Context, uri: Uri): java.io.OutputStream? {
    return try {
        context.contentResolver.openOutputStream(uri, "wt")
    } catch (se: SecurityException) {
        throw se
    } catch (_: IllegalArgumentException) {
        context.contentResolver.openOutputStream(uri, "w")
    } catch (_: UnsupportedOperationException) {
        context.contentResolver.openOutputStream(uri, "w")
    }
}

private fun copyExifMetadata(context: Context, sourceImage: MediaImage, destUri: Uri) {
    val tags = readEditorExifTags(context, sourceImage)
    if (tags.isEmpty()) return
    runCatching {
        context.contentResolver.openFileDescriptor(destUri, "rw")?.use { pfd ->
            val dstExif = ExifInterface(pfd.fileDescriptor)
            applyExifTags(dstExif, tags)
            dstExif.saveAttributes()
        }
    }
}

internal suspend fun renderEditedBitmapToBytes(
    context: Context,
    image: MediaImage,
    rotation: Int,
    flipH: Boolean,
    flipV: Boolean,
    straightenAngle: Float = 0f,
    perspectiveH: Float = 0f,
    perspectiveV: Float = 0f,
    filter: EditorFilter = EditorFilter.ORIGINAL,
    filterIntensity: Float = 1f,
    adjustments: EditorAdjustments = EditorAdjustments(),
    crop: RectF,
    requestedWidth: Int?,
    requestedHeight: Int?,
    strokes: List<BrushStroke>,
    textOverlays: List<TextOverlay>,
    targetMaxBytes: Long? = null,
    format: ExportFormat = ExportFormat.JPEG
): ByteArray = withContext(Dispatchers.IO) {
    val isFile = image.uri.scheme == "file" || image.path.startsWith(context.filesDir.absolutePath)
    val rawSource: Bitmap = runCatching {
        if (image.isRaw || Build.VERSION.SDK_INT < 28) {
            ExifOrientationHelper.decodeWithBitmapFactoryAndExif(
                context = context,
                uri = image.uri,
                path = image.path,
                maxDimPx = null,
            ) ?: error("Could not decode image")
        } else {
            val source = if (isFile) ImageDecoder.createSource(File(image.path))
            else ImageDecoder.createSource(context.contentResolver, image.uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
    }.getOrNull() ?: runCatching {
        val bytes = if (isFile) {
            File(image.path).readBytes()
        } else {
            context.contentResolver.openInputStream(image.uri)?.use { it.readBytes() }
        }
        if (bytes != null && bytes.isNotEmpty()) {
            val buffer = ByteBuffer.allocateDirect(bytes.size).apply {
                put(bytes)
                flip()
            }
            val info = AvifDecoder.Info()
            if (AvifDecoder.getInfo(buffer, bytes.size, info)) {
                val bmp = Bitmap.createBitmap(info.width, info.height, Bitmap.Config.ARGB_8888)
                if (AvifDecoder.decode(buffer, bytes.size, bmp)) {
                    bmp
                } else {
                    bmp.recycle()
                    null
                }
            } else null
        } else null
    }.getOrNull() ?: (if (image.isSvg) {
        runCatching {
            val req = coil3.request.ImageRequest.Builder(context)
                .data(image.uri)
                .size(coil3.size.Size.ORIGINAL)
                .allowHardware(false)
                .memoryCachePolicy(coil3.request.CachePolicy.DISABLED)
                .diskCachePolicy(coil3.request.CachePolicy.DISABLED)
                .build()
            val res = coil3.SingletonImageLoader.get(context).execute(req)
            (res.image as? coil3.BitmapImage)?.bitmap?.copy(Bitmap.Config.ARGB_8888, false)
        }.getOrNull()
    } else null) ?: error("Could not decode image")

    var currentBitmap: Bitmap = rawSource
    try {
        val matrix = Matrix()
        if (rotation != 0) matrix.postRotate(rotation.toFloat())
        if (flipH || flipV) matrix.postScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f)
        if (!matrix.isIdentity) {
            val rotated = Bitmap.createBitmap(currentBitmap, 0, 0, currentBitmap.width, currentBitmap.height, matrix, true)
            if (rotated !== currentBitmap) currentBitmap.recycle()
            currentBitmap = rotated
        }

        if (straightenAngle != 0f || perspectiveH != 0f || perspectiveV != 0f) {
            val geomMatrix = Matrix()
            if (straightenAngle != 0f) {
                val rad = Math.toRadians(kotlin.math.abs(straightenAngle).toDouble())
                val r = currentBitmap.width.toFloat() / currentBitmap.height.toFloat().coerceAtLeast(1f)
                val maxR = maxOf(r, 1f / r)
                val scale = (Math.cos(rad) + Math.sin(rad) * maxR).toFloat()
                geomMatrix.postRotate(straightenAngle, currentBitmap.width / 2f, currentBitmap.height / 2f)
                geomMatrix.postScale(scale, scale, currentBitmap.width / 2f, currentBitmap.height / 2f)
            }
            if (perspectiveH != 0f || perspectiveV != 0f) {
                val rect = RectF(0f, 0f, currentBitmap.width.toFloat(), currentBitmap.height.toFloat())
                geomMatrix.postConcat(buildPerspectiveMatrix(rect, perspectiveH, perspectiveV))
            }
            val transformed = Bitmap.createBitmap(currentBitmap.width, currentBitmap.height, Bitmap.Config.ARGB_8888)
            Canvas(transformed).drawBitmap(currentBitmap, geomMatrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            currentBitmap.recycle()
            currentBitmap = transformed
        }

        val left = (crop.left * currentBitmap.width).toInt().coerceIn(0, currentBitmap.width - 1)
        val top = (crop.top * currentBitmap.height).toInt().coerceIn(0, currentBitmap.height - 1)
        val cropWidth = (crop.width() * currentBitmap.width).toInt().coerceIn(1, currentBitmap.width - left)
        val cropHeight = (crop.height() * currentBitmap.height).toInt().coerceIn(1, currentBitmap.height - top)
        val cropped = Bitmap.createBitmap(currentBitmap, left, top, cropWidth, cropHeight)
        if (cropped !== currentBitmap) currentBitmap.recycle()
        currentBitmap = cropped

        val needsColorPass = filter != EditorFilter.ORIGINAL || adjustments.isModified || !currentBitmap.isMutable
        if (needsColorPass) {
            val adjusted = Bitmap.createBitmap(currentBitmap.width, currentBitmap.height, Bitmap.Config.ARGB_8888)
            val colorMatrix = buildEditorColorMatrix(filter, filterIntensity, adjustments)
            val adjustedCanvas = Canvas(adjusted)
            adjustedCanvas.drawBitmap(
                currentBitmap,
                0f,
                0f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(colorMatrix) }
            )
            if (adjustments.vignette > 0.005f) {
                drawEditorVignette(
                    adjustedCanvas,
                    RectF(0f, 0f, adjusted.width.toFloat(), adjusted.height.toFloat()),
                    adjustments.vignette
                )
            }
            currentBitmap.recycle()
            currentBitmap = adjusted
        }

        val width = requestedWidth?.coerceIn(1, 16384) ?: currentBitmap.width
        val height = requestedHeight?.coerceIn(1, 16384) ?: currentBitmap.height
        if (width != currentBitmap.width || height != currentBitmap.height) {
            val scaled = Bitmap.createScaledBitmap(currentBitmap, width, height, true)
            if (scaled !== currentBitmap) currentBitmap.recycle()
            currentBitmap = scaled
        }
        if (!currentBitmap.isMutable && (strokes.isNotEmpty() || textOverlays.isNotEmpty())) {
            val mutableCopy = currentBitmap.copy(Bitmap.Config.ARGB_8888, true)
            if (mutableCopy != null) {
                currentBitmap.recycle()
                currentBitmap = mutableCopy
            }
        }
        renderBrushes(currentBitmap, strokes, crop)
        renderTextOverlays(currentBitmap, textOverlays, crop)
        val resized = currentBitmap

        val bos = java.io.ByteArrayOutputStream()
        if (targetMaxBytes != null && targetMaxBytes > 0) {
            var quality = format.defaultQuality
            var fits = false
            if (format != ExportFormat.PNG) {
                while (!fits && quality >= 25) {
                    bos.reset()
                    resized.compress(format.compressFormat, quality, bos)
                    if (bos.size() <= targetMaxBytes) {
                        fits = true
                        break
                    }
                    quality -= 10
                }
            }
            if (!fits) {
                var scale = 0.85f
                while (!fits && scale >= 0.15f) {
                    val sw = (resized.width * scale).toInt().coerceAtLeast(64)
                    val sh = (resized.height * scale).toInt().coerceAtLeast(64)
                    val scaled = Bitmap.createScaledBitmap(resized, sw, sh, true)
                    quality = format.defaultQuality
                    if (format == ExportFormat.PNG) {
                        bos.reset()
                        scaled.compress(format.compressFormat, 100, bos)
                        if (bos.size() <= targetMaxBytes) {
                            fits = true
                        }
                    } else {
                        while (!fits && quality >= 30) {
                            bos.reset()
                            scaled.compress(format.compressFormat, quality, bos)
                            if (bos.size() <= targetMaxBytes) {
                                fits = true
                                break
                            }
                            quality -= 15
                        }
                    }
                    if (scaled !== resized) scaled.recycle()
                    if (fits) break
                    scale -= 0.15f
                }
            }
        } else {
            resized.compress(format.compressFormat, format.defaultQuality, bos)
        }

        bos.toByteArray()
    } finally {
        if (!currentBitmap.isRecycled) currentBitmap.recycle()
    }
}

internal suspend fun saveEditedCopy(
    context: Context,
    image: MediaImage,
    rotation: Int,
    flipH: Boolean,
    flipV: Boolean,
    straightenAngle: Float = 0f,
    perspectiveH: Float = 0f,
    perspectiveV: Float = 0f,
    filter: EditorFilter = EditorFilter.ORIGINAL,
    filterIntensity: Float = 1f,
    adjustments: EditorAdjustments = EditorAdjustments(),
    crop: RectF,
    requestedWidth: Int?,
    requestedHeight: Int?,
    strokes: List<BrushStroke>,
    textOverlays: List<TextOverlay>,
    targetMaxBytes: Long? = null,
    format: ExportFormat = ExportFormat.JPEG
): Uri = withContext(Dispatchers.IO) {
    val bytes = renderEditedBitmapToBytes(
        context, image, rotation, flipH, flipV,
        straightenAngle, perspectiveH, perspectiveV,
        filter, filterIntensity, adjustments,
        crop, requestedWidth, requestedHeight, strokes, textOverlays,
        targetMaxBytes, format
    )

    val nowMs = System.currentTimeMillis()
    val nowSec = nowMs / 1000L
    val preservedTakenMs = image.dateTaken.takeIf { it > 0L } ?: nowMs
    val targetRelativePath = run {
        val primaryPrefix = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/') + "/"
        val relDir = if (image.path.startsWith(primaryPrefix)) {
            image.path.removePrefix(primaryPrefix).substringBeforeLast('/', "")
        } else if (image.path.startsWith("/storage/emulated/0/")) {
            image.path.removePrefix("/storage/emulated/0/").substringBeforeLast('/', "")
        } else {
            ""
        }
        val topSegment = relDir.substringBefore('/')
        if (relDir.isNotBlank() && (topSegment.equals("DCIM", ignoreCase = true) || topSegment.equals("Pictures", ignoreCase = true))) {
            relDir
        } else {
            "Pictures/MinisPhoto"
        }
    }
    val effectiveTitle = image.title.takeIf {
        it.isNotBlank() && it != image.name && it != image.name.substringBeforeLast('.')
    }
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, image.name.substringBeforeLast('.') + "_minisphoto." + format.extension)
        put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
        put(MediaStore.Images.Media.DATE_ADDED, nowSec)
        put(MediaStore.Images.Media.DATE_MODIFIED, nowSec)
        put(MediaStore.Images.Media.DATE_TAKEN, preservedTakenMs)
        if (effectiveTitle != null) {
            put(MediaStore.Images.Media.TITLE, effectiveTitle)
        }
        if (Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.Images.Media.RELATIVE_PATH, targetRelativePath)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("Could not create copy")
    try {
        context.contentResolver.openOutputStream(uri)?.use { outputStream ->
            outputStream.write(bytes)
        } ?: error("Could not write copy")
        copyExifMetadata(context, image, uri)
        if (Build.VERSION.SDK_INT >= 29) {
            val updateValues = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
                put(MediaStore.Images.Media.DATE_ADDED, nowSec)
                put(MediaStore.Images.Media.DATE_MODIFIED, nowSec)
                put(MediaStore.Images.Media.DATE_TAKEN, preservedTakenMs)
                if (effectiveTitle != null) {
                    put(MediaStore.Images.Media.TITLE, effectiveTitle)
                }
            }
            context.contentResolver.update(uri, updateValues, null, null)
        }
        val newId = uri.lastPathSegment?.toLongOrNull()
        if (newId != null && effectiveTitle != null) {
            runCatching {
                LibraryPreferences(context).setCustomTitle(newId, effectiveTitle)
            }
        }
        uri
    } catch (t: Throwable) {
        // A half-written copy must not stay behind as an invisible IS_PENDING row.
        runCatching { context.contentResolver.delete(uri, null, null) }
        throw t
    }
}

internal suspend fun performOverwriteWrite(
    context: Context,
    image: MediaImage,
    bytes: ByteArray,
    format: ExportFormat,
    tags: Map<String, String>
): Boolean = withContext(Dispatchers.IO) {
    val isInternalAppFile = image.path.isNotBlank() && (
        image.path.startsWith(context.filesDir.absolutePath) ||
            image.path.startsWith(context.cacheDir.absolutePath)
    )
    var finalSizeBytes = bytes.size.toLong()
    val decodedBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodedBounds) }
    if (isInternalAppFile) {
        val targetFile = File(image.path)
        targetFile.absoluteFile.parentFile?.mkdirs()
        if (writeViaTempFile(targetFile, bytes, tags) != DirectWriteResult.OK) {
            return@withContext false
        }
        finalSizeBytes = targetFile.length().takeIf { it > 0L } ?: finalSizeBytes
    } else {
        val targetUri = canonicalMediaUri(context, image)
        val targetFile = image.path.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
        val directResult = if (targetFile != null &&
            isOnPrimaryStorage(targetFile) &&
            StorageAccess.hasWriteAccess(context)
        ) {
            writeViaTempFile(targetFile, bytes, tags)
        } else {
            DirectWriteResult.PERMISSION_OR_PATH_FALLBACK
        }
        when (directResult) {
            DirectWriteResult.OK -> {
                finalSizeBytes = targetFile?.length()?.takeIf { it > 0L } ?: finalSizeBytes
            }
            DirectWriteResult.FATAL_IO -> return@withContext false
            DirectWriteResult.PERMISSION_OR_PATH_FALLBACK -> {
                // Stage bytes + EXIF in local cacheDir first so the MediaStore URI write is a single
                // truncating pass ("wt") and EXIF never fails mid-write on FUSE/SD cards.
                val staged = File.createTempFile("editor_stage_", ".${format.extension}", context.cacheDir)
                try {
                    staged.writeBytes(bytes)
                    applyExifToFile(staged, tags)
                    finalSizeBytes = staged.length().takeIf { it > 0L } ?: finalSizeBytes
                    val written = openTruncatingOutputStream(context, targetUri)?.use { out ->
                        staged.inputStream().use { input -> input.copyTo(out) }
                        out.flush()
                        true
                    } ?: false
                    if (!written) return@withContext false
                } finally {
                    runCatching { staged.delete() }
                }
            }
        }
    }

    val preservedTakenMs = image.dateTaken.takeIf { it > 0L }
    val preservedAddedSec = when {
        image.dateAdded > 0L -> image.dateAdded / 1000L
        preservedTakenMs != null -> preservedTakenMs / 1000L
        else -> System.currentTimeMillis() / 1000L
    }
    val nowSec = System.currentTimeMillis() / 1000L
    val timestampValues = ContentValues().apply {
        preservedTakenMs?.let { put(MediaStore.Images.Media.DATE_TAKEN, it) }
        put(MediaStore.Images.Media.DATE_ADDED, preservedAddedSec)
    }
    val targetUri = if (image.id > 0) canonicalMediaUri(context, image) else null
    if (targetUri != null) {
        val updateValues = ContentValues().apply {
            put(MediaStore.Images.Media.DATE_MODIFIED, nowSec)
            put(MediaStore.Images.Media.SIZE, finalSizeBytes)
            put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
            // Exported pixels are already baked upright (ORIENTATION_NORMAL).
            put(MediaStore.Images.Media.ORIENTATION, 0)
            if (decodedBounds.outWidth > 0 && decodedBounds.outHeight > 0) {
                put(MediaStore.Images.Media.WIDTH, decodedBounds.outWidth)
                put(MediaStore.Images.Media.HEIGHT, decodedBounds.outHeight)
            }
            preservedTakenMs?.let { put(MediaStore.Images.Media.DATE_TAKEN, it) }
            put(MediaStore.Images.Media.DATE_ADDED, preservedAddedSec)
        }
        runCatching {
            context.contentResolver.update(targetUri, updateValues, null, null)
        }
    }

    if (image.path.isNotBlank() && !image.path.startsWith(context.filesDir.absolutePath)) {
        MediaScannerConnection.scanFile(
            context.applicationContext,
            arrayOf(image.path),
            arrayOf(format.mimeType)
        ) { _, scannedUri ->
            val rowUri = scannedUri ?: targetUri
            if (rowUri != null) {
                runCatching {
                    context.contentResolver.update(rowUri, timestampValues, null, null)
                }
            }
        }
    }

    runCatching {
        coil3.SingletonImageLoader.get(context).memoryCache?.clear()
        coil3.SingletonImageLoader.get(context).diskCache?.clear()
    }

    true
}

private fun renderBrushes(target: Bitmap, strokes: List<BrushStroke>, crop: RectF) {
    if (strokes.isEmpty()) return
    val canvas = Canvas(target)
    val fullWidthRef = target.width / crop.width().coerceAtLeast(0.05f)
    val hasPrivacyStroke = strokes.any { it.shape == ShapeType.NONE && (it.effect == BrushEffect.PIXELATE || it.effect == BrushEffect.BLUR) }
    val baseSnapshot = if (hasPrivacyStroke) target.copy(Bitmap.Config.ARGB_8888, false) else null
    val effectCache = HashMap<Pair<BrushEffect, Int>, Bitmap>()
    try {
        strokes.forEach { stroke ->
            if (stroke.shape != ShapeType.NONE && stroke.points.size >= 2) {
                val p1 = stroke.points.first()
                val p2 = stroke.points.last()
                val x1 = (p1.x - crop.left) / crop.width() * target.width
                val y1 = (p1.y - crop.top) / crop.height() * target.height
                val x2 = (p2.x - crop.left) / crop.width() * target.width
                val y2 = (p2.y - crop.top) / crop.height() * target.height
                val strokeWidth = stroke.radius / crop.width() * target.width
                renderShape(canvas, stroke, x1, y1, x2, y2, strokeWidth)
                return@forEach
            }
            if (stroke.effect == BrushEffect.COLOR) {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    strokeWidth = stroke.radius / crop.width() * target.width
                    color = stroke.color
                }
                val path = Path()
                var visible = false
                stroke.points.forEach { point ->
                    val x = (point.x - crop.left) / crop.width() * target.width
                    val y = (point.y - crop.top) / crop.height() * target.height
                    if (!visible) {
                        path.moveTo(x, y)
                        path.lineTo(x + .1f, y + .1f)
                        visible = true
                    } else {
                        path.lineTo(x, y)
                    }
                }
                canvas.drawPath(path, paint)
                return@forEach
            }
            val effectSource = baseSnapshot ?: target
            val effect = effectCache.getOrPut(stroke.effect to stroke.strength) {
                if (stroke.effect == BrushEffect.PIXELATE) {
                    createPixelatedBitmap(effectSource, stroke.strength, fullWidthRef)
                } else {
                    createBlurredBitmap(effectSource, stroke.strength, fullWidthRef)
                }
            }
            val shader = BitmapShader(effect, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                strokeWidth = stroke.radius / crop.width() * target.width
                this.shader = shader
            }
            val path = Path()
            var visible = false
            stroke.points.forEach { point ->
                val x = (point.x - crop.left) / crop.width() * target.width
                val y = (point.y - crop.top) / crop.height() * target.height
                if (!visible) {
                    path.moveTo(x, y)
                    path.lineTo(x + .1f, y + .1f)
                    visible = true
                } else {
                    path.lineTo(x, y)
                }
            }
            canvas.drawPath(path, paint)
        }
    } finally {
        effectCache.values.forEach { if (!it.isRecycled) it.recycle() }
        baseSnapshot?.let { if (!it.isRecycled) it.recycle() }
    }
}

private fun renderTextOverlays(target: Bitmap, overlays: List<TextOverlay>, crop: RectF) {
    if (overlays.isEmpty()) return
    val canvas = Canvas(target)
    overlays.forEach { overlay ->
        val x = (overlay.x - crop.left) / crop.width() * target.width
        val y = (overlay.y - crop.top) / crop.height() * target.height
        val pxSize = (overlay.textSizeRatio / crop.width()) * target.width
        val minPx = (target.width * 0.008f).coerceAtLeast(4f)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = overlay.color
            textSize = pxSize.coerceAtLeast(minPx)
            textAlign = Paint.Align.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val bounds = android.graphics.Rect()
        textPaint.getTextBounds(overlay.text, 0, overlay.text.length, bounds)
        val actualPxSize = textPaint.textSize
        val capBounds = android.graphics.Rect()
        textPaint.getTextBounds("H", 0, 1, capBounds)
        val capH = capBounds.height().toFloat()
        val inkTop = -bounds.top.toFloat()
        val bodyH = if (capH <= 0f) inkTop else minOf(inkTop, capH)
        val paddingX = actualPxSize * 0.4f
        val paddingY = actualPxSize * 0.3f
        val halfW = bounds.width() / 2f + paddingX
        val halfH = maxOf(bodyH / 2f, textPaint.fontMetrics.descent) + paddingY
        val bgRect = RectF(x - halfW, y - halfH, x + halfW, y + halfH)
        canvas.save()
        canvas.rotate(overlay.rotationDeg, x, y)
        if (overlay.bgColor != 0) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = overlay.bgColor
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(bgRect, actualPxSize * 0.25f, actualPxSize * 0.25f, bgPaint)
        }
        val textY = y + bodyH / 2f
        val drawX = x + (textPaint.measureText(overlay.text) / 2f - (bounds.left + bounds.right) / 2f)
        canvas.drawText(overlay.text, drawX, textY, textPaint)
        canvas.restore()
    }
}
