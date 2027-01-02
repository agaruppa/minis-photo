package io.github.agaruppa.minisphoto.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

data class DuplicateGroup(
    val items: List<MediaImage>,
    val exact: Boolean,
) {
    val reclaimableBytes: Long get() = items.drop(1).sumOf { it.sizeBytes }
}

class DuplicateDetector(private val context: Context) {
    suspend fun scan(
        media: List<MediaImage>,
        onProgress: (done: Int, total: Int) -> Unit,
    ): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val photos = media.filter { !it.isVideo && it.sizeBytes > 0 }
        val exactGroups = mutableListOf<DuplicateGroup>()
        val exactIds = mutableSetOf<Long>()

        // Hash only same-byte-size candidates. Grouping solely by sizeBytes catches identical files
        // even if MediaStore stored swapped or missing width/height on one copy.
        photos.groupBy { it.sizeBytes }.values
            .filter { it.size > 1 }
            .forEach { candidates ->
                coroutineContext.ensureActive()
                candidates.mapNotNull { item ->
                    coroutineContext.ensureActive()
                    checksum(item)?.let { it to item }
                }
                    .groupBy({ it.first }, { it.second }).values
                    .filter { it.size > 1 }
                    .forEach { group ->
                        exactGroups += DuplicateGroup(group.sortedByDescending { it.dateTaken }, exact = true)
                        exactIds += group.map { it.id }
                    }
            }

        val remaining = photos.filterNot { it.id in exactIds }
        val fingerprints = ArrayList<Pair<MediaImage, Long>>(remaining.size)
        remaining.forEachIndexed { index, item ->
            coroutineContext.ensureActive()
            fingerprint(item)?.let { fingerprints += item to it }
            onProgress(index + 1, remaining.size)
        }

        // Union visually close fingerprints. A strict threshold limits false positives.
        val parent = IntArray(fingerprints.size) { it }
        fun root(value: Int): Int {
            var i = value
            while (parent[i] != i) {
                parent[i] = parent[parent[i]]
                i = parent[i]
            }
            return i
        }
        fun union(a: Int, b: Int) {
            val ra = root(a)
            val rb = root(b)
            if (ra != rb) parent[rb] = ra
        }
        // Six independent bands guarantee that fingerprints within five bit
        // changes share at least one band (pigeonhole principle), avoiding O(n²).
        val bands = HashMap<Long, MutableList<Int>>()
        for (i in fingerprints.indices) {
            coroutineContext.ensureActive()
            val candidates = hashSetOf<Int>()
            for (band in 0 until 6) {
                val start = band * 11
                val width = if (band == 5) 9 else 11
                val mask = (1L shl width) - 1
                val key = (band.toLong() shl 56) or ((fingerprints[i].second ushr start) and mask)
                bands[key]?.let(candidates::addAll)
            }
            for (j in candidates) {
                val a = fingerprints[i].first
                val b = fingerprints[j].first
                // Do not flag intentional RAW+JPEG camera pairs in the same folder as similar duplicates.
                if (a.isRaw != b.isRaw &&
                    rawPairFolderKey(a) == rawPairFolderKey(b) &&
                    rawPairStem(a.name) == rawPairStem(b.name)
                ) {
                    continue
                }
                val sameShape = kotlin.math.abs(orientedAspect(a) - orientedAspect(b)) < 0.035f
                if (sameShape && java.lang.Long.bitCount(fingerprints[i].second xor fingerprints[j].second) <= 5) {
                    union(i, j)
                }
            }
            for (band in 0 until 6) {
                val start = band * 11
                val width = if (band == 5) 9 else 11
                val mask = (1L shl width) - 1
                val key = (band.toLong() shl 56) or ((fingerprints[i].second ushr start) and mask)
                bands.getOrPut(key) { mutableListOf() }.add(i)
            }
        }
        val similarGroups = fingerprints.indices.groupBy { root(it) }.values
            .filter { it.size > 1 }
            .map { indexes ->
                DuplicateGroup(
                    indexes.map { fingerprints[it].first }
                        .sortedWith(compareByDescending<MediaImage> { it.width.toLong() * it.height }.thenByDescending { it.dateTaken }),
                    exact = false,
                )
            }
        (exactGroups + similarGroups).sortedByDescending { it.reclaimableBytes }
    }

    private fun orientedAspect(item: MediaImage): Float {
        val swap = item.orientation == 90 || item.orientation == 270
        val w = if (swap) item.height else item.width
        val h = if (swap) item.width else item.height
        return w.toFloat() / h.coerceAtLeast(1).toFloat()
    }

    private fun checksum(item: MediaImage): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        context.contentResolver.openInputStream(item.uri)?.use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count <= 0) break
                digest.update(buffer, 0, count)
            }
        } ?: return null
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    private fun decodeSmallSoftwareBitmap(item: MediaImage): Bitmap? {
        if (Build.VERSION.SDK_INT >= 29) {
            runCatching { context.contentResolver.loadThumbnail(item.uri, Size(64, 64), null) }
                .getOrNull()
                ?.let { bmp ->
                    if (bmp.config != Bitmap.Config.HARDWARE) return bmp
                    val sw = bmp.copy(Bitmap.Config.ARGB_8888, false)
                    bmp.recycle()
                    if (sw != null) return sw
                }
        }
        if (Build.VERSION.SDK_INT >= 28) {
            runCatching {
                val src = if (item.uri.scheme == "file" && item.path.isNotBlank()) {
                    ImageDecoder.createSource(File(item.path))
                } else {
                    ImageDecoder.createSource(context.contentResolver, item.uri)
                }
                ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val maxSide = maxOf(info.size.width, info.size.height).coerceAtLeast(1)
                    val sample = (maxSide / 64).coerceAtLeast(1)
                    decoder.setTargetSampleSize(sample)
                }
            }.getOrNull()?.let { return it }
        }
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(item.uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (maxSide / (sample * 2) >= 64) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(item.uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull()
    }

    private fun fingerprint(item: MediaImage): Long? = runCatching {
        val bitmap = decodeSmallSoftwareBitmap(item) ?: return@runCatching null
        var scaled: Bitmap? = null
        try {
            scaled = if (bitmap.width == 9 && bitmap.height == 8) bitmap
            else Bitmap.createScaledBitmap(bitmap, 9, 8, true)
            var hash = 0L
            var bit = 0
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    val left = scaled.getPixel(x, y)
                    val right = scaled.getPixel(x + 1, y)
                    fun luma(c: Int) = ((c shr 16 and 255) * 299 + (c shr 8 and 255) * 587 + (c and 255) * 114)
                    if (luma(left) > luma(right)) hash = hash or (1L shl bit)
                    bit++
                }
            }
            hash
        } finally {
            if (scaled != null && scaled !== bitmap && !scaled.isRecycled) scaled.recycle()
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }.getOrNull()
}
