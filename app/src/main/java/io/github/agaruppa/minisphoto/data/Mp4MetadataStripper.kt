package io.github.agaruppa.minisphoto.data

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Removes user data, location atoms, and creation timestamps from MP4/MOV files without touching
 * the media samples. Everything is done at the box level, so it stays codec agnostic and works
 * for HEVC, AV1, H.264, etc.
 *
 * Crucially, stripped boxes are replaced with zero-filled `free` boxes of the exact same byte
 * length so `moov` and top-level box sizes never shift. That keeps `stco`/`co64` chunk offsets
 * intact for faststart MP4/MOV files (`moov` before `mdat`).
 */
internal object Mp4MetadataStripper {

    private const val MAX_MOOV_BYTES = 64L * 1024L * 1024L
    private const val MAX_TOP_LEVEL_STRIP_BYTES = 16L * 1024L * 1024L

    private val CONTAINER_BOXES = setOf(
        "moov", "trak", "mdia", "minf", "stbl", "dinf", "edts", "mvex", "moof", "traf", "mfra"
    )
    private val TIME_BOXES = setOf("mvhd", "tkhd", "mdhd")
    private val LOCATION_BOXES = setOf("\u00A9xyz", "loci", "\u00A9lat", "\u00A9lon")
    private val META_LOCATION_MARKERS = listOf(
        "com.apple.quicktime.location.ISO6709".toByteArray(Charsets.ISO_8859_1),
        "com.apple.quicktime.location".toByteArray(Charsets.ISO_8859_1),
        "location.ISO6709".toByteArray(Charsets.ISO_8859_1),
        "\u00A9xyz".toByteArray(Charsets.ISO_8859_1),
        "loci".toByteArray(Charsets.ISO_8859_1),
        "gps".toByteArray(Charsets.ISO_8859_1),
    )

    private class Header(val totalSize: Long, val headerSize: Int, val type: String)

    /**
     * Rewrites [input] into [output]. Returns false when the file does not look
     * like a valid MP4/MOV or the rewrite hits an unexpected box layout.
     */
    fun strip(input: InputStream, output: OutputStream, stripAll: Boolean): Boolean {
        return runCatching {
            var sawAnyBox = false
            DataInputStream(BufferedInputStream(input, 64 * 1024)).use { source ->
                DataOutputStream(BufferedOutputStream(output, 64 * 1024)).use { target ->
                    while (true) {
                        val header = readHeader(source) ?: break
                        sawAnyBox = true
                        val payloadSize = payloadSizeOf(header)
                        when {
                            header.type == "moov" -> {
                                val payload = readPayload(source, payloadSize, MAX_MOOV_BYTES)
                                val rewritten = rewriteContainer(payload, stripAll)
                                if (rewritten.size != payload.size) {
                                    throw IOException("moov size changed (${payload.size} -> ${rewritten.size})")
                                }
                                writeHeader(target, header)
                                target.write(rewritten)
                            }
                            stripAll && (header.type == "meta" || header.type == "uuid") -> {
                                if (payloadSize < 0L) {
                                    // Top-level metadata extending to EOF: read bounded and replace with free
                                    val payload = readPayload(source, -1L, MAX_TOP_LEVEL_STRIP_BYTES)
                                    writeFreeHeaderAndZeros(target, header.headerSize, payload.size.toLong())
                                } else {
                                    skipFully(source, payloadSize)
                                    writeFreeHeaderAndZeros(target, header.headerSize, payloadSize)
                                }
                            }
                            else -> {
                                writeHeader(target, header)
                                copyPayload(source, target, payloadSize)
                            }
                        }
                    }
                    target.flush()
                }
            }
            sawAnyBox
        }.getOrDefault(false)
    }

    private fun rewriteContainer(payload: ByteArray, stripAll: Boolean): ByteArray {
        val source = DataInputStream(ByteArrayInputStream(payload))
        val output = ByteArrayOutputStream(payload.size)
        val target = DataOutputStream(output)

        while (true) {
            val header = readHeader(source) ?: break
            val payloadSize = payloadSizeOf(header)
            if (payloadSize < 0 || payloadSize > source.available()) {
                throw IOException("invalid child box ${header.type}")
            }
            val child = ByteArray(payloadSize.toInt())
            source.readFully(child)

            when {
                stripAll && (header.type == "udta" || header.type == "meta" || header.type == "uuid") ->
                    writeFreeBoxSameSize(target, header)
                stripAll && header.type in LOCATION_BOXES ->
                    writeFreeBoxSameSize(target, header)
                !stripAll && header.type == "udta" -> {
                    val rewritten = rewriteUdta(child)
                    writeHeader(target, header)
                    target.write(rewritten)
                }
                !stripAll && header.type == "meta" -> {
                    if (containsLocationMarker(child)) {
                        writeFreeBoxSameSize(target, header)
                    } else {
                        writeHeader(target, header)
                        target.write(child)
                    }
                }
                !stripAll && header.type in LOCATION_BOXES ->
                    writeFreeBoxSameSize(target, header)
                stripAll && header.type in TIME_BOXES -> {
                    writeHeader(target, header)
                    target.write(zeroTimes(child))
                }
                header.type in CONTAINER_BOXES -> {
                    val rewritten = rewriteContainer(child, stripAll)
                    writeHeader(target, header)
                    target.write(rewritten)
                }
                else -> {
                    writeHeader(target, header)
                    target.write(child)
                }
            }
        }

        target.flush()
        return output.toByteArray()
    }

    private fun rewriteUdta(payload: ByteArray): ByteArray {
        // udta may contain standard boxes (©xyz, loci, meta) or trailing 0-padding (QuickTime 4-byte terminator).
        // If parsing fails due to proprietary udta layout, fall back to zeroing location boxes if present,
        // or keeping udta untouched if no location markers exist.
        return runCatching {
            val source = DataInputStream(ByteArrayInputStream(payload))
            val output = ByteArrayOutputStream(payload.size)
            val target = DataOutputStream(output)
            while (source.available() >= 8) {
                val header = readHeader(source) ?: break
                val payloadSize = payloadSizeOf(header)
                if (payloadSize < 0 || payloadSize > source.available()) {
                    throw IOException("invalid udta child ${header.type}")
                }
                val child = ByteArray(payloadSize.toInt())
                source.readFully(child)
                when {
                    header.type in LOCATION_BOXES -> writeFreeBoxSameSize(target, header)
                    header.type == "meta" && containsLocationMarker(child) -> writeFreeBoxSameSize(target, header)
                    else -> {
                        writeHeader(target, header)
                        target.write(child)
                    }
                }
            }
            val trailing = source.available()
            if (trailing > 0) {
                val rest = ByteArray(trailing)
                source.readFully(rest)
                target.write(rest)
            }
            target.flush()
            val result = output.toByteArray()
            if (result.size != payload.size) throw IOException("udta size mismatch")
            result
        }.getOrElse {
            // If udta has non-standard layout AND contains a location marker, zero-fill its contents
            // inside a free box equivalent; otherwise preserve original udta.
            if (containsLocationMarker(payload)) ByteArray(payload.size) else payload
        }
    }

    private fun containsLocationMarker(data: ByteArray): Boolean {
        for (marker in META_LOCATION_MARKERS) {
            if (indexOfBytes(data, marker) >= 0) return true
        }
        return false
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        val limit = haystack.size - needle.size
        outer@ for (i in 0..limit) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun writeFreeBoxSameSize(output: DataOutputStream, original: Header) {
        val payloadSize = payloadSizeOf(original)
        writeFreeHeaderAndZeros(output, original.headerSize, payloadSize)
    }

    private fun writeFreeHeaderAndZeros(output: DataOutputStream, headerSize: Int, payloadSize: Long) {
        val totalSize = payloadSize + headerSize
        if (headerSize == 16) {
            output.writeInt(1)
            writeType(output, "free")
            output.writeLong(totalSize)
        } else {
            output.writeInt(totalSize.toInt())
            writeType(output, "free")
        }
        val zeros = ByteArray(minOf(payloadSize, 64L * 1024L).toInt())
        var remaining = payloadSize
        while (remaining > 0) {
            val chunk = minOf(remaining, zeros.size.toLong()).toInt()
            output.write(zeros, 0, chunk)
            remaining -= chunk
        }
    }

    private fun zeroTimes(payload: ByteArray): ByteArray {
        if (payload.size < 12) return payload
        val copy = payload.copyOf()
        val version = copy[0].toInt() and 0xFF
        if (version == 1) {
            for (index in 4 until minOf(20, copy.size)) copy[index] = 0
        } else {
            for (index in 4 until minOf(12, copy.size)) copy[index] = 0
        }
        return copy
    }

    private fun readHeader(input: DataInputStream): Header? {
        val first = input.read()
        if (first < 0) return null
        val size32 = (first shl 24) or
            (input.readUnsignedByte() shl 16) or
            (input.readUnsignedByte() shl 8) or
            input.readUnsignedByte()
        val typeBytes = ByteArray(4)
        input.readFully(typeBytes)
        val type = String(typeBytes, Charsets.ISO_8859_1)

        return when (size32) {
            0 -> Header(-1L, 8, type)
            1 -> {
                val extSize = input.readLong()
                if (extSize < 16L) throw IOException("invalid 64-bit box size $extSize for $type")
                Header(extSize, 16, type)
            }
            else -> {
                val unsignedSize = size32.toLong() and 0xFFFFFFFFL
                if (unsignedSize < 8L) throw IOException("invalid box size $unsignedSize for $type")
                Header(unsignedSize, 8, type)
            }
        }
    }

    private fun payloadSizeOf(header: Header): Long {
        if (header.totalSize < 0) return -1L
        val size = header.totalSize - header.headerSize
        if (size < 0) throw IOException("invalid box size")
        return size
    }

    private fun readPayload(input: InputStream, payloadSize: Long, maxBytes: Long): ByteArray {
        if (payloadSize < 0) {
            val out = ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > maxBytes) throw IOException("unbounded box exceeds limit")
                out.write(buf, 0, n)
            }
            return out.toByteArray()
        }
        if (payloadSize > maxBytes) throw IOException("box too large: $payloadSize")
        val bytes = ByteArray(payloadSize.toInt())
        var offset = 0
        while (offset < bytes.size) {
            val read = input.read(bytes, offset, bytes.size - offset)
            if (read < 0) throw EOFException()
            offset += read
        }
        return bytes
    }

    private fun skipFully(input: InputStream, count: Long) {
        val buf = ByteArray(64 * 1024)
        var remaining = count
        while (remaining > 0) {
            val read = input.read(buf, 0, minOf(remaining, buf.size.toLong()).toInt())
            if (read < 0) throw EOFException()
            remaining -= read
        }
    }

    private fun copyPayload(input: InputStream, output: OutputStream, payloadSize: Long) {
        val buffer = ByteArray(64 * 1024)
        if (payloadSize < 0) {
            while (true) {
                val read = input.read(buffer)
                if (read < 0) return
                output.write(buffer, 0, read)
            }
        }
        var remaining = payloadSize
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
            if (read < 0) throw EOFException()
            output.write(buffer, 0, read)
            remaining -= read
        }
    }

    private fun writeHeader(output: DataOutputStream, header: Header) {
        when {
            header.headerSize == 16 -> {
                output.writeInt(1)
                writeType(output, header.type)
                output.writeLong(header.totalSize)
            }
            header.totalSize < 0 -> {
                output.writeInt(0)
                writeType(output, header.type)
            }
            else -> {
                output.writeInt(header.totalSize.toInt())
                writeType(output, header.type)
            }
        }
    }

    private fun writeType(output: DataOutputStream, type: String) {
        output.write(type.toByteArray(Charsets.ISO_8859_1))
    }
}
