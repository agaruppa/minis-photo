@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package io.github.agaruppa.minisphoto.ui

import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.agaruppa.minisphoto.R
import io.github.agaruppa.minisphoto.data.AlbumOperationResult
import io.github.agaruppa.minisphoto.data.ExifEditRequest
import io.github.agaruppa.minisphoto.data.MediaImage
import io.github.agaruppa.minisphoto.data.SettingsPreferences
import io.github.agaruppa.minisphoto.data.SettingsState
import io.github.agaruppa.minisphoto.data.isGif
import io.github.agaruppa.minisphoto.data.isMotionPhoto
import io.github.agaruppa.minisphoto.data.isPanorama
import io.github.agaruppa.minisphoto.data.isRaw
import io.github.agaruppa.minisphoto.data.timelineComparator
import io.github.agaruppa.minisphoto.ui.theme.MinisFilterChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private enum class FormatsTabFilter {
    ALL, VIDEOS, RAW, GIF, PANORAMA, MOTION
}

@Composable
internal fun GalleryMemoriesSection(
    images: List<MediaImage>,
    settings: SettingsState,
    settingsPreferences: SettingsPreferences,
    padding: PaddingValues,
    gridState: LazyGridState,
    cellSize: Dp,
    onCellSizeChange: (Dp) -> Unit,
    selectedIds: Set<Long>,
    favorites: Set<Long>,
    onToggleSelection: (Long) -> Unit,
    onSetSelection: (Long, Boolean) -> Unit,
    onSetBatchSelection: (Collection<Long>, Boolean) -> Unit,
    onSetDateSelection: (List<Long>, Boolean) -> Unit,
    onRegisterBoundsResolver: ((Long) -> Rect?) -> Unit,
    onRegisterScrollToMedia: (suspend (Long) -> Unit) -> Unit,
    onOpenMedia: (MediaImage, List<MediaImage>) -> Unit,
) {
    val today = LocalDate.now()
    val memories = remember(images, today) {
        images.filter {
            val date = Instant.ofEpochMilli(it.dateTaken).atZone(ZoneId.systemDefault()).toLocalDate()
            date.year < today.year && date.month == today.month && date.dayOfMonth == today.dayOfMonth
        }
    }
    Column(Modifier.fillMaxSize().padding(padding)) {
        AnimatedVisibility(
            visible = !settings.dismissedMemoriesTip,
            enter = fadeIn() + androidx.compose.animation.expandVertically(),
            exit = fadeOut() + androidx.compose.animation.shrinkVertically()
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.memories_tip_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = stringResource(R.string.memories_tip_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    IconButton(
                        onClick = { settingsPreferences.setDismissedMemoriesTip(true) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (memories.isEmpty()) {
            EmptyState(stringResource(R.string.empty_memories), PaddingValues(0.dp))
        } else {
            PhotoGrid(
                memories, PaddingValues(0.dp), gridState, cellSize = cellSize, onCellSizeChange = onCellSizeChange,
                showTimeline = true,
                layoutMode = settings.photoGridLayout,
                animateGifThumbnails = settings.animateGifThumbnails,
                timelineDateFormat = settings.timelineDateFormat,
                customTimelineDateFormat = settings.customTimelineDateFormat,
                useRelativeDates = settings.useRelativeDates,
                showDayOfWeek = settings.showDayOfWeek,
                cornerStyle = settings.cornerStyle,
                gridSpacing = settings.gridSpacing,
                showVideoDuration = settings.showVideoDurationBadge,
                showFormatBadge = settings.showMediaFormatBadge,
                showFileNames = settings.showFileNames,
                showFastScrollbar = settings.showFastScrollbar,
                selectedIds = selectedIds,
                favorites = favorites,
                onToggleSelection = onToggleSelection,
                onSetSelection = onSetSelection,
                onSetBatchSelection = onSetBatchSelection,
                onSetDateSelection = onSetDateSelection,
                onRegisterBoundsResolver = onRegisterBoundsResolver,
                onRegisterScrollToMedia = onRegisterScrollToMedia,
            ) { item ->
                if (selectedIds.isNotEmpty()) onToggleSelection(item.id)
                else onOpenMedia(item, memories)
            }
        }
    }
}

@Composable
internal fun GalleryFormatsSection(
    images: List<MediaImage>,
    settings: SettingsState,
    padding: PaddingValues,
    gridState: LazyGridState,
    cellSize: Dp,
    onCellSizeChange: (Dp) -> Unit,
    selectedIds: Set<Long>,
    favorites: Set<Long>,
    onPick: ((MediaImage) -> Unit)?,
    onToggleSelection: (Long) -> Unit,
    onSetSelection: (Long, Boolean) -> Unit,
    onSetBatchSelection: (Collection<Long>, Boolean) -> Unit,
    onRegisterBoundsResolver: ((Long) -> Rect?) -> Unit,
    onRegisterScrollToMedia: (suspend (Long) -> Unit) -> Unit,
    onOpenMedia: (MediaImage, List<MediaImage>) -> Unit,
) {
    var formatFilter by remember { mutableStateOf(FormatsTabFilter.ALL) }
    val allVideos = remember(images) { images.filter { it.isVideo } }
    val allRaw = remember(images) { images.mapNotNull { if (it.isRaw) it else it.pairedRaw } }
    val allGifs = remember(images) { images.filter { it.isGif } }
    val allPanos = remember(images) { images.filter { it.isPanorama } }
    val allMotion = remember(images) { images.filter { it.isMotionPhoto } }
    val allSpecial = remember(allVideos, allRaw, allGifs, allPanos, allMotion, settings.timelineDateSource) {
        (allVideos + allRaw + allGifs + allPanos + allMotion)
            .distinctBy { it.id }
            .sortedWith(timelineComparator(settings.timelineDateSource))
    }
    val currentFiltered = when (formatFilter) {
        FormatsTabFilter.ALL -> allSpecial
        FormatsTabFilter.VIDEOS -> allVideos
        FormatsTabFilter.RAW -> allRaw
        FormatsTabFilter.GIF -> allGifs
        FormatsTabFilter.PANORAMA -> allPanos
        FormatsTabFilter.MOTION -> allMotion
    }

    if (allSpecial.isEmpty()) {
        EmptyState(stringResource(R.string.empty_special_formats), padding)
    } else {
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .nestedScroll(ConsumeHorizontalNestedScroll)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    MinisFilterChip(
                        selected = formatFilter == FormatsTabFilter.ALL,
                        onClick = { formatFilter = FormatsTabFilter.ALL },
                        label = { Text(stringResource(R.string.filter_all_count, allSpecial.size)) },
                    )
                }
                if (allVideos.isNotEmpty()) item {
                    MinisFilterChip(
                        selected = formatFilter == FormatsTabFilter.VIDEOS,
                        onClick = { formatFilter = FormatsTabFilter.VIDEOS },
                        label = { Text(stringResource(R.string.filter_videos_count, allVideos.size)) },
                    )
                }
                if (allRaw.isNotEmpty()) item {
                    MinisFilterChip(
                        selected = formatFilter == FormatsTabFilter.RAW,
                        onClick = { formatFilter = FormatsTabFilter.RAW },
                        label = { Text(stringResource(R.string.filter_raw_count, allRaw.size)) },
                    )
                }
                if (allGifs.isNotEmpty()) item {
                    MinisFilterChip(
                        selected = formatFilter == FormatsTabFilter.GIF,
                        onClick = { formatFilter = FormatsTabFilter.GIF },
                        label = { Text(stringResource(R.string.filter_gifs_count, allGifs.size)) },
                    )
                }
                if (allPanos.isNotEmpty()) item {
                    MinisFilterChip(
                        selected = formatFilter == FormatsTabFilter.PANORAMA,
                        onClick = { formatFilter = FormatsTabFilter.PANORAMA },
                        label = { Text(stringResource(R.string.filter_panoramas_count, allPanos.size)) },
                    )
                }
                if (allMotion.isNotEmpty()) item {
                    MinisFilterChip(
                        selected = formatFilter == FormatsTabFilter.MOTION,
                        onClick = { formatFilter = FormatsTabFilter.MOTION },
                        label = { Text(stringResource(R.string.filter_motion_count, allMotion.size)) },
                    )
                }
            }
            if (currentFiltered.isEmpty()) {
                val filterLabel = when (formatFilter) {
                    FormatsTabFilter.ALL -> stringResource(R.string.filter_all_count, 0).substringBefore(" (")
                    FormatsTabFilter.VIDEOS -> stringResource(R.string.filter_videos_count, 0).substringBefore(" (")
                    FormatsTabFilter.RAW -> "RAW"
                    FormatsTabFilter.GIF -> "GIF"
                    FormatsTabFilter.PANORAMA -> stringResource(R.string.filter_panoramas_count, 0).substringBefore(" (")
                    FormatsTabFilter.MOTION -> stringResource(R.string.filter_motion_count, 0).substringBefore(" (")
                }
                EmptyState(stringResource(R.string.empty_format_type, filterLabel), PaddingValues(0.dp))
            } else {
                PhotoGrid(
                    images = currentFiltered,
                    padding = PaddingValues(0.dp),
                    gridState = gridState,
                    cellSize = cellSize,
                    onCellSizeChange = onCellSizeChange,
                    layoutMode = settings.photoGridLayout,
                    animateGifThumbnails = settings.animateGifThumbnails,
                    timelineDateSource = settings.timelineDateSource,
                    cornerStyle = settings.cornerStyle,
                    gridSpacing = settings.gridSpacing,
                    showVideoDuration = settings.showVideoDurationBadge,
                    showFormatBadge = settings.showMediaFormatBadge,
                    showFileNames = settings.showFileNames,
                    showFastScrollbar = settings.showFastScrollbar,
                    selectedIds = selectedIds,
                    favorites = favorites,
                    onToggleSelection = if (onPick == null) onToggleSelection else null,
                    onSetSelection = if (onPick == null) onSetSelection else null,
                    onSetBatchSelection = if (onPick == null) onSetBatchSelection else null,
                    onRegisterBoundsResolver = onRegisterBoundsResolver,
                    onRegisterScrollToMedia = onRegisterScrollToMedia,
                ) { item ->
                    if (selectedIds.isNotEmpty()) onToggleSelection(item.id)
                    else if (onPick != null) onPick(item)
                    else onOpenMedia(item, currentFiltered)
                }
            }
        }
    }
}

@Composable
internal fun GalleryExternalViewerHost(
    externalMedia: MediaImage?,
    externalMediaList: List<MediaImage>,
    viewerSessionId: Long,
    favorites: Set<Long>,
    settings: SettingsState,
    settingsPreferences: SettingsPreferences,
    availableAlbums: List<MediaAlbum>,
    onExitExternalViewerIfNeeded: () -> Boolean,
    onUpdateExternalMedia: (MediaImage?, List<MediaImage>) -> Unit,
    onClearViewerSourceKey: () -> Unit,
    onBumpViewerSession: () -> Unit,
    onRenameMedia: (MediaImage, String, (MediaImage?) -> Unit) -> Unit,
    onEditMetadata: (MediaImage, ExifEditRequest, (MediaImage?) -> Unit) -> Unit,
    onOpenEditor: (MediaImage) -> Unit,
    onMoveToAlbum: (List<MediaImage>, File, String, (AlbumOperationResult) -> Unit) -> Unit,
    onCopyToAlbum: (List<MediaImage>, File, String, (AlbumOperationResult) -> Unit) -> Unit,
    onTrashFeedbackChange: (TrashFeedback?) -> Unit,
    getAlbumDir: (MediaAlbum) -> File,
    createAlbumDir: (String) -> File,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    externalMedia?.let { media ->
        val extItems = remember(media, externalMediaList) {
            if (externalMediaList.any { it.id == media.id }) externalMediaList else listOf(media)
        }
        val extInitialIndex = remember(media.id, extItems) {
            extItems.indexOfFirst { it.id == media.id }.coerceAtLeast(0)
        }
        androidx.compose.runtime.key(viewerSessionId) {
            PhotoViewer(
                images = extItems,
                initialPage = extInitialIndex,
                favorites = favorites,
                autoPlay = settings.autoPlayVideo,
                loop = settings.loopVideo,
                videoDoubleTapToZoom = settings.videoDoubleTapToZoom,
                videoGestureControls = settings.videoGestureControls,
                showViewerUserComments = settings.showViewerUserComments,
                viewerHeaderStyle = settings.viewerHeaderStyle,
                showViewerPageCount = settings.showViewerPageCount,
                showViewerTime = settings.showViewerTime,
                showFilmstrip = settings.showFilmstrip,
                dismissedFilmstripTip = settings.dismissedFilmstripTip,
                onDismissFilmstripTip = { settingsPreferences.setDismissedFilmstripTip(true) },
                pinchToRotate = settings.pinchToRotate,
                showImageRotateButton = settings.showImageRotateButton,
                dismissedRotateTip = settings.dismissedRotateTip,
                onDismissRotateTip = { settingsPreferences.setDismissedRotateTip(true) },
                doubleTapZoomLevel = settings.doubleTapZoomLevel,
                multiStageZoom = settings.multiStageZoom,
                timelineDateFormat = settings.timelineDateFormat,
                customTimelineDateFormat = settings.customTimelineDateFormat,
                smartYearHiding = settings.smartYearHiding,
                isLocked = false,
                isInTrash = false,
                confirmDeleteSetting = settings.confirmDelete,
                deleteMode = settings.deleteMode,
                secureSharingMode = settings.secureSharingMode,
                onSetSecureSharingMode = { settingsPreferences.setSecureSharingMode(it) },
                dismissedSecureSharingTip = settings.dismissedSecureSharingTip,
                onDismissSecureSharingTip = { settingsPreferences.setDismissedSecureSharingTip(true) },
                videoMuted = settings.videoMuted,
                onSetVideoMuted = { settingsPreferences.setVideoMuted(it) },
                preferredEditor = settings.preferredEditor,
                preferredEditorComponent = settings.preferredEditorComponent,
                lastUsedEditorId = settings.lastUsedEditorId,
                preferredVideoEditorComponent = settings.preferredVideoEditorComponent,
                lastUsedVideoEditorId = settings.lastUsedVideoEditorId,
                onSetPreferredEditor = { settingsPreferences.setPreferredEditor(it) },
                onSetPreferredExternalEditor = { settingsPreferences.setPreferredExternalEditor(it) },
                onSetLastUsedEditorId = { settingsPreferences.setLastUsedEditorId(it) },
                onSetPreferredVideoEditor = { settingsPreferences.setPreferredVideoEditorComponent(it) },
                onSetLastUsedVideoEditorId = { settingsPreferences.setLastUsedVideoEditorId(it) },
                availableAlbums = availableAlbums,
                viewerBottomActions = settings.viewerBottomActions,
                onSaveViewerBottomActions = { settingsPreferences.setViewerBottomActions(it) },
                onToggleFavorite = { },
                onClose = {
                    if (!onExitExternalViewerIfNeeded()) {
                        onUpdateExternalMedia(null, emptyList())
                        onClearViewerSourceKey()
                    }
                },
                onRename = { renamedTarget, newName ->
                    onRenameMedia(renamedTarget, newName) { updated ->
                        if (updated != null) {
                            val nextList = externalMediaList.map { if (it.id == renamedTarget.id) updated else it }
                            val nextCurrent = if (externalMedia.id == renamedTarget.id) updated else externalMedia
                            onUpdateExternalMedia(nextCurrent, nextList)
                            Toast.makeText(context, context.getString(R.string.toast_rename_success, updated.name), Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, R.string.toast_rename_failed, Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onDelete = { items, _ ->
                    scope.launch {
                        val actuallyDeletedIds = withContext(Dispatchers.IO) {
                            val removed = HashSet<Long>()
                            items.forEach { item ->
                                val ok = runCatching {
                                    val deletedRow = context.contentResolver.delete(item.uri, null, null) > 0
                                    if (deletedRow) true
                                    else item.path.isNotBlank() && File(item.path).delete()
                                }.getOrDefault(false)
                                if (ok) removed.add(item.id)
                            }
                            removed
                        }
                        if (actuallyDeletedIds.isEmpty()) {
                            Toast.makeText(context, R.string.toast_could_not_request_removal, Toast.LENGTH_SHORT).show()
                            return@launch
                        }
                        val remaining = externalMediaList.filterNot { it.id in actuallyDeletedIds }
                        if (remaining.isEmpty()) {
                            onUpdateExternalMedia(null, emptyList())
                            onClearViewerSourceKey()
                            onExitExternalViewerIfNeeded()
                        } else {
                            val nextCurrent = if (externalMedia.id in actuallyDeletedIds) remaining.first() else externalMedia
                            onUpdateExternalMedia(nextCurrent, remaining)
                            if (externalMedia.id in actuallyDeletedIds) onBumpViewerSession()
                        }
                    }
                },
                onRestore = { _, _ -> },
                onEditMetadata = { metaTarget, request ->
                    onEditMetadata(metaTarget, request) { updated ->
                        if (updated != null) {
                            val nextList = externalMediaList.map { if (it.id == metaTarget.id) updated else it }
                            val nextCurrent = if (externalMedia.id == metaTarget.id) updated else externalMedia
                            onUpdateExternalMedia(nextCurrent, nextList)
                        }
                    }
                },
                onEdit = onOpenEditor,
                onLock = { },
                onUnlock = { },
                onMoveToAlbum = { mediaList, dir, name, onDone ->
                    onMoveToAlbum(mediaList, dir, name) { result ->
                        if (result.successCount > 0) {
                            onTrashFeedbackChange(TrashFeedback(TrashFeedbackType.MOVED_TO_ALBUM, result.successCount, name))
                            onUpdateExternalMedia(null, externalMediaList)
                        } else {
                            Toast.makeText(context, R.string.toast_could_not_move_media, Toast.LENGTH_SHORT).show()
                        }
                        onDone(result)
                    }
                },
                onCopyToAlbum = { mediaList, dir, name, onDone ->
                    onCopyToAlbum(mediaList, dir, name) { result ->
                        if (result.successCount > 0) {
                            onTrashFeedbackChange(TrashFeedback(TrashFeedbackType.COPIED_TO_ALBUM, result.successCount, name))
                        } else {
                            Toast.makeText(context, R.string.toast_could_not_copy_media, Toast.LENGTH_SHORT).show()
                        }
                        onDone(result)
                    }
                },
                getAlbumDir = getAlbumDir,
                createAlbumDir = createAlbumDir,
            )
        }
    }
}

@Composable
internal fun GalleryEditorOverlayHost(
    editorImage: MediaImage?,
    externalEditOnly: Boolean,
    editorReturnViewerId: Long?,
    editorReturnExternalMedia: MediaImage?,
    lockedIds: Set<Long>,
    viewerImages: List<MediaImage>?,
    onCloseEditor: () -> Unit,
    onSaveVaultEdit: (suspend (MediaImage, ByteArray, String, String, Map<String, String>, Boolean) -> MediaImage?)?,
    onIngestSavedMedia: (suspend (Uri) -> MediaImage?)?,
    onSetLockedIds: (Set<Long>, Boolean) -> Unit,
    onSyncExternalUri: ((Uri) -> Unit)?,
    onExitExternalViewerIfNeeded: () -> Boolean,
    onClearEditorAndReturnRefs: () -> Unit,
    onSetViewerImages: (List<MediaImage>?) -> Unit,
    onSetSelectedId: (Long?) -> Unit,
    onSetExternalMedia: (MediaImage?) -> Unit,
    onBumpViewerSession: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    AnimatedVisibility(
        visible = editorImage != null,
        enter = fadeIn(animationSpec = tween(220)) + slideInVertically(
            initialOffsetY = { it / 10 },
            animationSpec = tween(220, easing = FastOutSlowInEasing)
        ),
        exit = fadeOut(animationSpec = tween(180)) + slideOutVertically(
            targetOffsetY = { it / 10 },
            animationSpec = tween(180, easing = FastOutSlowInEasing)
        )
    ) {
        editorImage?.let { image ->
            EditorScreen(
                image = image,
                onClose = onCloseEditor,
                onSaveVaultEdit = onSaveVaultEdit,
                onSavedVault = { saved, overwritten, savedMedia ->
                    val msg = if (!saved || savedMedia == null) {
                        context.getString(R.string.toast_edited_failed)
                    } else if (overwritten) {
                        context.getString(R.string.toast_edited_overwritten_vault)
                    } else {
                        context.getString(R.string.toast_edited_saved_vault)
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    if (!saved || savedMedia == null) return@EditorScreen

                    val returnId = editorReturnViewerId
                    onClearEditorAndReturnRefs()
                    ThumbnailCache.remove(image.id)
                    ThumbnailCache.remove(savedMedia.id)

                    if (returnId != null) {
                        val currentList = viewerImages
                        if (overwritten) {
                            onSetViewerImages(currentList?.map { item ->
                                if (item.id == savedMedia.id) savedMedia else item
                            })
                            onSetSelectedId(savedMedia.id)
                        } else {
                            if (currentList != null && currentList.none { it.id == savedMedia.id }) {
                                val origIdx = currentList.indexOfFirst { it.id == returnId }
                                val updatedList = currentList.toMutableList()
                                if (origIdx >= 0) updatedList.add(origIdx, savedMedia) else updatedList.add(0, savedMedia)
                                onSetViewerImages(updatedList)
                            }
                            onSetSelectedId(savedMedia.id)
                        }
                        onBumpViewerSession()
                    }
                },
                onSaved = { saved, overwritten, savedUri ->
                    val wasLegacyLocked = image.id in lockedIds
                    val msg = if (!saved) {
                        context.getString(R.string.toast_edited_failed)
                    } else if (overwritten) {
                        context.getString(R.string.toast_edited_overwritten)
                    } else {
                        context.getString(R.string.toast_edited_saved)
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    if (!saved) return@EditorScreen

                    val returnId = editorReturnViewerId
                    val returnExt = editorReturnExternalMedia
                    onClearEditorAndReturnRefs()
                    ThumbnailCache.remove(image.id)

                    if (externalEditOnly) {
                        onExitExternalViewerIfNeeded()
                        return@EditorScreen
                    }

                    if (returnId != null) {
                        onSetSelectedId(returnId)
                        if (savedUri != null && onIngestSavedMedia != null) {
                            scope.launch {
                                val loaded = onIngestSavedMedia(savedUri)
                                if (loaded != null) {
                                    if (!overwritten && wasLegacyLocked && loaded.id > 0L) {
                                        onSetLockedIds(setOf(loaded.id), true)
                                    }
                                    if (overwritten) {
                                        onSetViewerImages(viewerImages?.map { item ->
                                            when {
                                                item.id == loaded.id -> loaded.copy(pairedRaw = item.pairedRaw)
                                                item.pairedRaw?.id == loaded.id -> item.copy(pairedRaw = loaded)
                                                else -> item
                                            }
                                        })
                                        onSetSelectedId(returnId)
                                    } else {
                                        val currentList = viewerImages
                                        if (currentList != null && currentList.none { it.id == loaded.id }) {
                                            val origIdx = currentList.indexOfFirst { it.id == returnId || it.pairedRaw?.id == returnId }
                                            if (origIdx >= 0) {
                                                val updatedList = currentList.toMutableList()
                                                updatedList.add(origIdx, loaded)
                                                onSetViewerImages(updatedList)
                                            }
                                        }
                                        onSetSelectedId(loaded.id)
                                    }
                                    onBumpViewerSession()
                                } else {
                                    onBumpViewerSession()
                                }
                            }
                        } else {
                            if (savedUri != null) onSyncExternalUri?.invoke(savedUri)
                            onBumpViewerSession()
                        }
                    } else if (returnExt != null) {
                        if (savedUri != null) onSyncExternalUri?.invoke(savedUri)
                        onSetExternalMedia(returnExt)
                        onBumpViewerSession()
                    } else if (savedUri != null) {
                        onSyncExternalUri?.invoke(savedUri)
                    }
                }
            )
        }
    }
}
