package io.github.agaruppa.minisphoto.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

class Mp4MetadataStripperTest {

    private fun box(type: String, payload: ByteArray): ByteArray {
        val typeBytes = type.toByteArray(Charsets.ISO_8859_1)
        require(typeBytes.size == 4)
        val out = ByteBuffer.allocate(8 + payload.size)
        out.putInt(8 + payload.size)
        out.put(typeBytes)
        out.put(payload)
        return out.array()
    }

    @Test
    fun faststartStripLocationPreservesFileLengthAndMdatOffset() {
        val ftyp = box("ftyp", "isom\u0000\u0000\u0002\u0000".toByteArray(Charsets.ISO_8859_1))
        val xyzPayload = "+37.3318-122.0312/".toByteArray(Charsets.ISO_8859_1)
        val xyzBox = box("\u00A9xyz", xyzPayload)
        val udtaBox = box("udta", xyzBox)
        val metaLoc = box("meta", "com.apple.quicktime.location.ISO6709+37.3318-122.0312/".toByteArray(Charsets.ISO_8859_1))
        val mvhdPayload = ByteArray(20).apply {
            // version 0: flags(4), creationTime(4), modTime(4), timescale(4), duration(4)
            this[4] = 0x12; this[5] = 0x34; this[6] = 0x56; this[7] = 0x78
        }
        val mvhdBox = box("mvhd", mvhdPayload)
        val moov = box("moov", mvhdBox + udtaBox + metaLoc)
        val mdatPayload = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)
        val mdat = box("mdat", mdatPayload)

        val original = ftyp + moov + mdat
        val mdatStartOffset = ftyp.size + moov.size

        val outLoc = ByteArrayOutputStream()
        assertTrue(Mp4MetadataStripper.strip(ByteArrayInputStream(original), outLoc, stripAll = false))
        val strippedLoc = outLoc.toByteArray()

        // Exact byte size & mdat position MUST be preserved so stco/co64 offsets stay valid.
        assertEquals(original.size, strippedLoc.size)
        assertArrayEquals(
            mdat,
            strippedLoc.copyOfRange(mdatStartOffset, strippedLoc.size)
        )
        val strippedStr = String(strippedLoc, Charsets.ISO_8859_1)
        assertFalse("GPS coordinates must be scrubbed", strippedStr.contains("+37.3318"))
        assertFalse("QuickTime location key must be scrubbed", strippedStr.contains("location.ISO6709"))
        assertTrue("Replaced boxes should become free boxes", strippedStr.contains("free"))
    }

    @Test
    fun stripAllZerosTimestampsAndReplacesUdtaMetaWithFreeBoxes() {
        val ftyp = box("ftyp", "mp42\u0000\u0000\u0000\u0000".toByteArray(Charsets.ISO_8859_1))
        val mvhdPayload = ByteArray(20).apply {
            this[4] = 0x01; this[5] = 0x02; this[6] = 0x03; this[7] = 0x04
            this[8] = 0x05; this[9] = 0x06; this[10] = 0x07; this[11] = 0x08
        }
        val mvhdBox = box("mvhd", mvhdPayload)
        val metaBox = box("meta", "secret-camera-model-xyz".toByteArray(Charsets.ISO_8859_1))
        val moov = box("moov", mvhdBox + metaBox)
        val mdat = box("mdat", ByteArray(32) { it.toByte() })
        val original = ftyp + moov + mdat

        val outAll = ByteArrayOutputStream()
        assertTrue(Mp4MetadataStripper.strip(ByteArrayInputStream(original), outAll, stripAll = true))
        val result = outAll.toByteArray()

        assertEquals(original.size, result.size)
        assertFalse(String(result, Charsets.ISO_8859_1).contains("secret-camera-model"))
        // Check mvhd creation/mod timestamps were zeroed (ftyp + 8 byte moov hdr + 8 byte mvhd hdr + 4 byte ver/flags)
        val timeStart = ftyp.size + 8 + 8 + 4
        for (i in 0 until 8) {
            assertEquals("mvhd timestamp byte $i must be zeroed", 0.toByte(), result[timeStart + i])
        }
    }
}
