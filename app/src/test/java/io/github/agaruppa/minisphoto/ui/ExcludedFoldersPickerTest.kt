package io.github.agaruppa.minisphoto.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ExcludedFoldersPickerTest {

    @Test
    fun buildPickerSubdirectories_derivesHierarchyFromAlbumsWhenFsBlocked() {
        val albums = listOf(
            "/storage/emulated/0/DCIM/Camera",
            "/storage/emulated/0/DCIM/Screenshots",
            "/storage/emulated/0/Pictures/Telegram",
            "/sdcard/Download/Wallpapers",
            "/storage/self/primary/Movies/Clips",
            "/storage/emulated/0/.hidden/Secret",
            "/storage/1234-5678/DCIM/SdCam",
        )

        val rootChildren = buildPickerSubdirectories(
            currentDir = File("/storage/emulated/0"),
            fsChildren = null,
            albumFolderPaths = albums,
            primaryRootPath = "/storage/emulated/0",
        )
        assertEquals(
            listOf("DCIM", "Download", "Movies", "Pictures"),
            rootChildren.map { it.name },
        )

        val dcimChildren = buildPickerSubdirectories(
            currentDir = File("/storage/emulated/0/DCIM"),
            fsChildren = null,
            albumFolderPaths = albums,
            primaryRootPath = "/storage/emulated/0",
        )
        assertEquals(
            listOf("Camera", "Screenshots"),
            dcimChildren.map { it.name },
        )

        val sdRootChildren = buildPickerSubdirectories(
            currentDir = File("/storage/1234-5678"),
            fsChildren = null,
            albumFolderPaths = albums,
            primaryRootPath = "/storage/emulated/0",
        )
        assertEquals(listOf("DCIM"), sdRootChildren.map { it.name })
    }

    @Test
    fun buildPickerSubdirectories_mergesFsAndAlbumsDeduplicatingCaseInsensitively() {
        val tempRoot = Files.createTempDirectory("minis_picker_test").toFile()
        try {
            val dcim = File(tempRoot, "DCIM").apply { mkdirs() }
            val music = File(tempRoot, "Music").apply { mkdirs() }
            val dotDir = File(tempRoot, ".thumbnails").apply { mkdirs() }
            val regularFile = File(tempRoot, "note.txt").apply { writeText("hi") }

            val result = buildPickerSubdirectories(
                currentDir = tempRoot,
                fsChildren = listOf(dcim, music, dotDir, regularFile),
                albumFolderPaths = listOf(
                    "${tempRoot.absolutePath}/dcim/Camera",
                    "${tempRoot.absolutePath}/Pictures/Screenshots",
                ),
                primaryRootPath = tempRoot.absolutePath,
            )

            assertEquals(listOf("DCIM", "Music", "Pictures"), result.map { it.name })
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun discoverStorageRoots_includesPrimaryAndSdCardFromAlbumsWithoutDuplicates() {
        val roots = discoverStorageRoots(
            primaryRoot = File("/storage/emulated/0"),
            externalAppDirs = emptyList(),
            albumFolderPaths = listOf(
                "/storage/emulated/0/DCIM/Camera",
                "/sdcard/Pictures/Memes",
                "/storage/self/primary/Download",
                "/storage/9016-4EF8/DCIM/Camera",
            ),
        )
        assertEquals(
            listOf("/storage/emulated/0", "/storage/9016-4EF8"),
            roots.map { it.absolutePath },
        )
    }

    @Test
    fun isFolderInList_matchesCaseInsensitivelyAndIgnoresTrailingSlash() {
        val active = setOf("/storage/emulated/0/DCIM/Camera/")
        assertTrue(isFolderInList("/storage/emulated/0/dcim/camera", active))
        assertTrue(isFolderInList("/storage/emulated/0/DCIM/Camera/", active))
        assertFalse(isFolderInList("/storage/emulated/0/DCIM", active))
        assertFalse(isFolderInList("   ", active))
    }
}
