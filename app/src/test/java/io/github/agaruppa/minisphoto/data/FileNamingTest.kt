package io.github.agaruppa.minisphoto.data

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileNamingTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun freeNameIsUsedAsIs() {
        val dir = temp.newFolder("restore-free")
        val target = uniqueDestinationFile(dir, "photo.jpg")
        assertEquals(File(dir, "photo.jpg"), target)
    }

    @Test
    fun takenNameGetsCounterSuffix() {
        val dir = temp.newFolder("restore-taken")
        File(dir, "photo.jpg").writeText("a")
        val target = uniqueDestinationFile(dir, "photo.jpg")
        assertEquals(File(dir, "photo (1).jpg"), target)
    }

    @Test
    fun counterIncrementsUntilFree() {
        val dir = temp.newFolder("restore-counter")
        File(dir, "photo.jpg").writeText("a")
        File(dir, "photo (1).jpg").writeText("b")
        val target = uniqueDestinationFile(dir, "photo.jpg")
        assertEquals(File(dir, "photo (2).jpg"), target)
    }

    @Test
    fun nameWithoutExtensionKeepsSuffixOutside() {
        val dir = temp.newFolder("restore-noext")
        File(dir, "notes").writeText("a")
        val target = uniqueDestinationFile(dir, "notes")
        assertEquals(File(dir, "notes (1)"), target)
    }

    @Test
    fun dottedNameKeepsLastSegmentAsExtension() {
        val dir = temp.newFolder("restore-dots")
        File(dir, "my.photo.jpg").writeText("a")
        val target = uniqueDestinationFile(dir, "my.photo.jpg")
        assertEquals(File(dir, "my.photo (1).jpg"), target)
    }
}
