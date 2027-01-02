package io.github.agaruppa.minisphoto.ui

import io.github.agaruppa.minisphoto.data.FolderFilterMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Папка в фильтре сравнивается только по целым сегментам пути от корня тома:
 * `/Pictures/Screenshots` не должна накрывать `/MyPictures/Screenshots`.
 */
class MediaUriUtilsTest {

    @Test
    fun folderWithSameTailIsNotExcluded() {
        assertFalse(
            isPathExcluded(
                "/storage/emulated/0/MyPictures/Screenshots/x.jpg",
                setOf("/Pictures/Screenshots")
            )
        )
    }

    @Test
    fun folderAtStorageRootIsExcluded() {
        assertTrue(
            isPathExcluded(
                "/storage/emulated/0/Pictures/Screenshots/x.jpg",
                setOf("/Pictures/Screenshots")
            )
        )
    }

    @Test
    fun folderOnSdCardIsExcluded() {
        assertTrue(
            isPathExcluded(
                "/storage/6638-3034/Pictures/Screenshots/x.jpg",
                setOf("/Pictures/Screenshots")
            )
        )
        assertFalse(
            isPathExcluded(
                "/storage/6638-3034/MyPictures/Screenshots/x.jpg",
                setOf("/Pictures/Screenshots")
            )
        )
    }

    @Test
    fun folderPathItselfIsExcluded() {
        assertTrue(
            isPathExcluded(
                "/storage/emulated/0/Pictures/Screenshots",
                setOf("/Pictures/Screenshots")
            )
        )
    }

    @Test
    fun siblingFolderWithSharedPrefixIsNotExcluded() {
        assertFalse(
            isPathExcluded(
                "/storage/emulated/0/Pictures/Screenshots2/x.jpg",
                setOf("/Pictures/Screenshots")
            )
        )
    }

    @Test
    fun absoluteFullPathEntryIsExcluded() {
        assertTrue(
            isPathExcluded(
                "/storage/emulated/0/DCIM/Camera/a.jpg",
                setOf("/storage/emulated/0/DCIM/Camera")
            )
        )
        assertFalse(
            isPathExcluded(
                "/storage/emulated/0/Backup/DCIM/Camera/a.jpg",
                setOf("/storage/emulated/0/DCIM/Camera")
            )
        )
    }

    @Test
    fun relativeEntryMatchesOnlyFromStorageRoot() {
        assertTrue(
            isPathExcluded(
                "/storage/emulated/0/Pictures/Screenshots/x.jpg",
                setOf("Pictures/Screenshots")
            )
        )
        assertFalse(
            isPathExcluded(
                "/storage/emulated/0/Backup/Pictures/Screenshots/x.jpg",
                setOf("Pictures/Screenshots")
            )
        )
    }

    @Test
    fun emptyFilterNeverExcludes() {
        assertFalse(isPathExcluded("/storage/emulated/0/Pictures/x.jpg", emptySet()))
    }

    @Test
    fun blacklistHidesExcludedFolder() {
        assertFalse(
            shouldIncludeMediaPath(
                "/storage/emulated/0/Pictures/Screenshots/x.jpg",
                FolderFilterMode.BLACKLIST,
                setOf("/Pictures/Screenshots"),
                emptySet()
            )
        )
        assertTrue(
            shouldIncludeMediaPath(
                "/storage/emulated/0/DCIM/Camera/x.jpg",
                FolderFilterMode.BLACKLIST,
                setOf("/Pictures/Screenshots"),
                emptySet()
            )
        )
    }

    @Test
    fun emptyWhitelistHidesEverything() {
        assertFalse(
            shouldIncludeMediaPath(
                "/storage/emulated/0/DCIM/Camera/x.jpg",
                FolderFilterMode.WHITELIST,
                emptySet(),
                emptySet()
            )
        )
    }

    @Test
    fun whitelistShowsOnlyListedFolders() {
        assertTrue(
            shouldIncludeMediaPath(
                "/storage/emulated/0/DCIM/Camera/x.jpg",
                FolderFilterMode.WHITELIST,
                emptySet(),
                setOf("/DCIM/Camera")
            )
        )
        assertFalse(
            shouldIncludeMediaPath(
                "/storage/emulated/0/Pictures/Screenshots/x.jpg",
                FolderFilterMode.WHITELIST,
                emptySet(),
                setOf("/DCIM/Camera")
            )
        )
    }

    @Test
    fun sdcardAndSelfPrimaryAliasesAreNormalized() {
        assertTrue(
            isPathExcluded(
                "/sdcard/Pictures/Screenshots/x.jpg",
                setOf("/Pictures/Screenshots")
            )
        )
        assertTrue(
            isPathExcluded(
                "/storage/self/primary/Pictures/Screenshots/x.jpg",
                setOf("/Pictures/Screenshots")
            )
        )
        assertTrue(
            isPathExcluded(
                "/storage/emulated/10/Pictures/Screenshots/x.jpg",
                setOf("/Pictures/Screenshots")
            )
        )
    }
}
