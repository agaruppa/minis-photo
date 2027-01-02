@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package io.github.agaruppa.minisphoto.ui

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForwardIos
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import io.github.agaruppa.minisphoto.ui.theme.MinisFilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import java.text.SimpleDateFormat
import java.util.Date
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import io.github.agaruppa.minisphoto.R
import io.github.agaruppa.minisphoto.data.AlbumAction
import io.github.agaruppa.minisphoto.data.CornerStyle
import io.github.agaruppa.minisphoto.data.GridSpacing
import io.github.agaruppa.minisphoto.data.MediaImage
import io.github.agaruppa.minisphoto.data.MediaRepository
import io.github.agaruppa.minisphoto.data.SecureSharingMode
import io.github.agaruppa.minisphoto.data.StorageAccess
import io.github.agaruppa.minisphoto.data.uniqueDestinationFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val IMAGE_EXTENSIONS = setOf(
    "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif", "svg"
) + io.github.agaruppa.minisphoto.data.RAW_IMAGE_EXTENSIONS
private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "mov", "webm", "3gp", "avi", "flv", "ts")

data class FolderItem(
    val file: File,
    val isDirectory: Boolean,
    val mediaCount: Int = 0,
    val mediaImage: MediaImage? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderBrowserScreen(
    padding: PaddingValues = PaddingValues(0.dp),
    cornerStyle: CornerStyle = CornerStyle.ROUNDED,
    gridSpacing: GridSpacing = GridSpacing.STANDARD,
    timelineDateFormat: io.github.agaruppa.minisphoto.data.TimelineDateFormat = io.github.agaruppa.minisphoto.data.TimelineDateFormat.SYSTEM_DEFAULT,
    customTimelineDateFormat: String = "d. MMMM yyyy",
    secureSharingMode: SecureSharingMode = SecureSharingMode.OFF,
    favorites: Set<Long> = emptySet(),
    onOpenMedia: (MediaImage, List<MediaImage>) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storageRoots = remember { getStorageRoots(context) }
    var currentDirectory by remember {
        mutableStateOf(
            storageRoots.firstOrNull() ?: Environment.getExternalStorageDirectory() ?: File("/storage/emulated/0")
        )
    }
    var isListView by rememberSaveable { mutableStateOf(false) }
    var folderItems by remember { mutableStateOf<List<FolderItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var selectedPaths by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectionMenuExpanded by remember { mutableStateOf(false) }
    var showPropertiesSheet by remember { mutableStateOf(false) }
    var confirmDeleteDialog by remember { mutableStateOf(false) }
    var pendingFolderOp by remember { mutableStateOf<FolderOp?>(null) }
    var renameTarget by remember { mutableStateOf<File?>(null) }
    var pickerAlbums by remember { mutableStateOf<List<MediaAlbum>>(emptyList()) }
    var pendingAfterAccess by remember { mutableStateOf<(() -> Unit)?>(null) }
    var awaitingAllFilesAccess by remember { mutableStateOf(false) }
    var showStorageAccessDialog by remember { mutableStateOf(false) }
    val mediaRepository = remember { MediaRepository(context.applicationContext) }

    LaunchedEffect(pendingFolderOp) {
        if (pendingFolderOp != null && pickerAlbums.isEmpty()) {
            pickerAlbums = withContext(Dispatchers.IO) {
                runCatching { buildMediaAlbums(mediaRepository.loadImages(persistSnapshot = false), emptyMap()) }
                    .getOrDefault(emptyList())
            }
        }
    }

    val isSelectionMode = selectedPaths.isNotEmpty()

    val isAtRoot = remember(currentDirectory, storageRoots) {
        storageRoots.any { it.absolutePath == currentDirectory.absolutePath } || currentDirectory.parentFile == null
    }

    BackHandler(enabled = true) {
        if (isSelectionMode) {
            selectedPaths = emptySet()
        } else if (!isAtRoot && currentDirectory.parentFile != null) {
            currentDirectory = currentDirectory.parentFile!!
        } else {
            FolderOpsRefreshSignal.request()
            onBack()
        }
    }

    LaunchedEffect(currentDirectory, reloadNonce) {
        selectedPaths = emptySet()
        isLoading = true
        folderItems = withContext(Dispatchers.IO) {
            loadDirectoryContents(currentDirectory)
        }
        isLoading = false
    }

    val directories = remember(folderItems) { folderItems.filter { it.isDirectory } }
    val mediaFiles = remember(folderItems) { folderItems.mapNotNull { it.mediaImage } }
    val allSelectablePaths = remember(folderItems) {
        folderItems.mapTo(mutableSetOf()) { it.file.absolutePath }
    }
    val selectedDirectories = remember(directories, selectedPaths) {
        directories.filter { it.file.absolutePath in selectedPaths }.map { it.file }
    }
    val selectedMediaItems = remember(mediaFiles, selectedPaths) {
        mediaFiles.filter { it.path in selectedPaths }
    }

    fun togglePathSelection(path: String) {
        selectedPaths = if (path in selectedPaths) selectedPaths - path else selectedPaths + path
    }

    fun notifyOpFailure(outcome: FolderOpOutcome) {
        val message = when {
            outcome.accessDeniedCount > 0 -> R.string.toast_folder_op_no_access
            outcome.noSpaceCount > 0 -> R.string.toast_folder_op_no_space
            else -> R.string.toast_folder_op_failed
        }
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    fun executeFolderOp(op: FolderOp, targetDir: File, paths: List<String>) {
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                val preScanFiles = collectRealFilePaths(paths)
                val opOutcome = moveOrCopyPaths(paths, targetDir, op == FolderOp.MOVE)
                val postScanFiles = collectRealFilePaths(opOutcome.newPaths + opOutcome.orphanPaths)
                Triple(opOutcome, preScanFiles, postScanFiles)
            }
            val (opOutcome, preScanFiles, postScanFiles) = outcome
            if (opOutcome.newPaths.isNotEmpty() || opOutcome.orphanPaths.isNotEmpty()) {
                val allToScan = (preScanFiles + postScanFiles).distinct()
                if (allToScan.isNotEmpty()) {
                    MediaScannerConnection.scanFile(
                        context,
                        allToScan.toTypedArray(),
                        null,
                        null
                    )
                }
            }
            if (opOutcome.newPaths.isNotEmpty()) {
                Toast.makeText(
                    context,
                    context.getString(
                        if (op == FolderOp.MOVE) R.string.toast_folder_moved_count else R.string.toast_folder_copied_count,
                        opOutcome.newPaths.size
                    ),
                    Toast.LENGTH_SHORT
                ).show()
            }
            if (opOutcome.orphanPaths.isNotEmpty()) {
                Toast.makeText(context, R.string.toast_folder_move_original_left, Toast.LENGTH_LONG).show()
            }
            if (opOutcome.failedCount > 0) notifyOpFailure(opOutcome)
            selectedPaths = emptySet()
            reloadNonce++
        }
    }

    fun performRename(file: File, newName: String) {
        scope.launch {
            val (renamed, scanPaths) = withContext(Dispatchers.IO) {
                val parent = file.parentFile ?: return@withContext false to emptyList<String>()
                val destination = File(parent, newName)
                val isSameCaseInsensitive = file.name.equals(newName, ignoreCase = true) && file.name != newName
                val oldFiles = collectRealFilePaths(listOf(file.absolutePath))
                val ok = runCatching {
                    if (destination.exists() && !isSameCaseInsensitive) {
                        false
                    } else if (isSameCaseInsensitive) {
                        val tmp = File(parent, ".rename_tmp_${System.nanoTime()}_${file.name}")
                        if (!file.renameTo(tmp)) false
                        else if (tmp.renameTo(destination)) true
                        else {
                            tmp.renameTo(file)
                            false
                        }
                    } else {
                        file.renameTo(destination)
                    }
                }.getOrDefault(false)
                if (!ok) {
                    false to emptyList()
                } else {
                    val newFiles = collectRealFilePaths(listOf(destination.absolutePath))
                    true to (oldFiles + newFiles).distinct()
                }
            }
            if (renamed) {
                if (scanPaths.isNotEmpty()) {
                    MediaScannerConnection.scanFile(context, scanPaths.toTypedArray(), null, null)
                }
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_rename_success, newName),
                    Toast.LENGTH_SHORT
                ).show()
                selectedPaths = emptySet()
                reloadNonce++
            } else {
                Toast.makeText(context, R.string.toast_rename_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * Deletes the selected files and directories. Runs only with storage access (see
     * [withStorageAccess]); the scanner gets the real files, not the directory path, so their
     * MediaStore rows disappear instead of lingering as ghosts.
     */
    fun performDelete(pathsToDelete: List<String>) {
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                val deleted = mutableListOf<String>()
                val scannedFiles = mutableListOf<String>()
                var failed = 0
                for (p in pathsToDelete) {
                    val f = File(p)
                    val filesBefore = collectRealFilePaths(listOf(p))
                    val ok = runCatching {
                        if (f.isDirectory) f.deleteRecursively() else f.delete()
                    }.getOrDefault(false)
                    if (ok || !f.exists()) {
                        deleted.add(p)
                        scannedFiles.addAll(filesBefore)
                    } else {
                        failed++
                        // Partial directory delete: scan files that were actually removed from disk.
                        filesBefore.filterNotTo(scannedFiles) { File(it).exists() }
                    }
                }
                DeleteOutcome(deleted, failed, scannedFiles.distinct())
            }
            if (outcome.scannedFiles.isNotEmpty()) {
                MediaScannerConnection.scanFile(context, outcome.scannedFiles.toTypedArray(), null, null)
            }
            if (outcome.deletedPaths.isNotEmpty()) {
                Toast.makeText(
                    context,
                    context.getString(R.string.toast_folder_deleted_count, outcome.deletedPaths.size),
                    Toast.LENGTH_SHORT
                ).show()
            }
            if (outcome.failedCount > 0) {
                Toast.makeText(context, R.string.toast_folder_delete_failed, Toast.LENGTH_LONG).show()
            }
            selectedPaths = emptySet()
            reloadNonce++
        }
    }

    val writePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingAfterAccess
        pendingAfterAccess = null
        if (granted) {
            action?.invoke()
        } else {
            Toast.makeText(context, R.string.toast_folder_op_no_access, Toast.LENGTH_LONG).show()
        }
    }

    /**
     * Файловая операция выполняется только при доступе к общему хранилищу: на Android 11+
     * это `MANAGE_EXTERNAL_STORAGE` (All files access), без него запись в DCIM, Download,
     * Pictures и на SD-карту молча отклоняется. Нет доступа — объясняем, зачем он нужен,
     * и ведём в системные настройки; после возвращения (ON_RESUME) повторяем операцию.
     */
    fun withStorageAccess(action: () -> Unit) {
        if (StorageAccess.hasWriteAccess(context)) {
            action()
            return
        }
        pendingAfterAccess = action
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            showStorageAccessDialog = true
        } else {
            writePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && awaitingAllFilesAccess) {
                awaitingAllFilesAccess = false
                val action = pendingAfterAccess
                pendingAfterAccess = null
                if (StorageAccess.hasWriteAccess(context)) {
                    action?.invoke()
                } else {
                    Toast.makeText(context, R.string.toast_folder_op_no_access, Toast.LENGTH_LONG).show()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun runFolderOp(op: FolderOp, targetDir: File) {
        val paths = selectedPaths.toList()
        pendingFolderOp = null
        if (paths.isEmpty()) return
        withStorageAccess { executeFolderOp(op, targetDir, paths) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (isSelectionMode) {
                        Text(
                            text = stringResource(R.string.selected_count, selectedPaths.size),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Column {
                            Text(
                                text = if (isAtRoot) stringResource(R.string.section_folder_view) else currentDirectory.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentDirectory.absolutePath,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (isSelectionMode) {
                        IconButton(onClick = { selectedPaths = emptySet() }) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_clear_selection))
                        }
                    } else {
                        IconButton(onClick = {
                            if (!isAtRoot && currentDirectory.parentFile != null) {
                                currentDirectory = currentDirectory.parentFile!!
                            } else {
                                FolderOpsRefreshSignal.request()
                                onBack()
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                        }
                    }
                },
                actions = {
                    if (isSelectionMode) {
                        val allSelected = allSelectablePaths.isNotEmpty() && selectedPaths.size >= allSelectablePaths.size
                        IconButton(onClick = {
                            selectedPaths = if (allSelected) emptySet() else allSelectablePaths
                        }) {
                            Icon(
                                Icons.Outlined.SelectAll,
                                contentDescription = stringResource(if (allSelected) R.string.action_clear_selection else R.string.action_select_all),
                                tint = if (allSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (selectedMediaItems.isNotEmpty() && selectedDirectories.isEmpty()) {
                            IconButton(onClick = {
                                val toShare = selectedMediaItems
                                scope.launch {
                                    val uris = prepareShareUris(context, toShare, secureSharingMode)
                                    if (uris.isEmpty()) {
                                        reportShareFailure(
                                            context,
                                            "no shareable uri prepared (mode=$secureSharingMode, items=${toShare.size})"
                                        )
                                        return@launch
                                    }
                                    val mimeType = toShare.map { it.mimeType.ifBlank { if (it.isVideo) "video/*" else "image/*" } }
                                        .distinct()
                                        .let { types ->
                                            when {
                                                types.size == 1 -> types.first()
                                                types.all { it.startsWith("image/") } -> "image/*"
                                                types.all { it.startsWith("video/") } -> "video/*"
                                                else -> "*/*"
                                            }
                                        }
                                    val intent = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
                                        type = mimeType
                                        if (uris.size == 1) {
                                            putExtra(Intent.EXTRA_STREAM, uris.first())
                                        } else {
                                            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                                        }
                                        clipData = ClipData.newUri(context.contentResolver, mimeType, uris.first()).apply {
                                            uris.drop(1).forEach { addItem(ClipData.Item(it)) }
                                        }
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    startShareChooser(context, intent)
                                }
                            }) {
                                Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.action_share))
                            }
                        }
                        IconButton(onClick = { confirmDeleteDialog = true }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.action_delete))
                        }
                        Box {
                            IconButton(onClick = { selectionMenuExpanded = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.action_more))
                            }
                            DropdownMenu(
                                expanded = selectionMenuExpanded,
                                onDismissRequest = { selectionMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_properties)) },
                                    leadingIcon = { Icon(Icons.Outlined.Info, null) },
                                    onClick = {
                                        selectionMenuExpanded = false
                                        showPropertiesSheet = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_move_to_album)) },
                                    leadingIcon = { Icon(Icons.Outlined.DriveFileMove, null) },
                                    onClick = {
                                        selectionMenuExpanded = false
                                        pendingFolderOp = FolderOp.MOVE
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_copy_to_album)) },
                                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                                    onClick = {
                                        selectionMenuExpanded = false
                                        pendingFolderOp = FolderOp.COPY
                                    }
                                )
                                if (selectedPaths.size == 1) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.action_rename)) },
                                        leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
                                        onClick = {
                                            selectionMenuExpanded = false
                                            renameTarget = selectedPaths.firstOrNull()?.let { File(it) }
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(if (allSelected) R.string.action_clear_selection else R.string.action_select_all)) },
                                    leadingIcon = { Icon(Icons.Outlined.SelectAll, null) },
                                    onClick = {
                                        selectionMenuExpanded = false
                                        selectedPaths = if (allSelected) emptySet() else allSelectablePaths
                                    }
                                )
                            }
                        }
                    } else {
                        IconButton(onClick = { isListView = !isListView }) {
                            Icon(
                                if (isListView) Icons.Outlined.GridView else Icons.AutoMirrored.Outlined.ViewList,
                                contentDescription = stringResource(if (isListView) R.string.view_grid else R.string.view_list)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        modifier = Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Storage Roots Selector if multiple roots available (e.g. Internal + SD card)
            if (storageRoots.size > 1) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(storageRoots) { root ->
                        val isSelected = currentDirectory.absolutePath.startsWith(root.absolutePath)
                        val isSd = root.absolutePath != "/storage/emulated/0" && !root.absolutePath.startsWith("/data")
                        MinisFilterChip(
                            selected = isSelected,
                            onClick = { currentDirectory = root },
                            leadingIcon = {
                                Icon(
                                    if (isSd) Icons.Outlined.SdCard else Icons.Outlined.Storage,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(if (isSd) stringResource(R.string.storage_sd_card) else stringResource(R.string.storage_internal))
                            }
                        )
                    }
                }
            }

            // Path Breadcrumb Navigation
            val pathSegments = remember(currentDirectory, storageRoots) {
                computeBreadcrumbs(currentDirectory, storageRoots)
            }
            if (pathSegments.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(pathSegments) { segment ->
                        Text(
                            text = segment.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (segment.file == currentDirectory) FontWeight.Bold else FontWeight.Normal,
                            color = if (segment.file == currentDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clickable { currentDirectory = segment.file }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                        if (segment != pathSegments.last()) {
                            Text(
                                text = "/",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            }

            if (!isLoading && directories.isEmpty() && mediaFiles.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            stringResource(R.string.folder_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else if (isListView) {
                val currentLocale = rememberAppLocale()
                val formatItemDate: (Long) -> String = remember(timelineDateFormat, customTimelineDateFormat, currentLocale) {
                    { dateTakenMillis ->
                        val localDate = java.time.Instant.ofEpochMilli(dateTakenMillis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                        val formatter = getTimelineFormatter(
                            format = timelineDateFormat,
                            isSameYear = false,
                            showDayOfWeek = false,
                            locale = currentLocale,
                            customPattern = customTimelineDateFormat,
                            smartYearHiding = false
                        )
                        localDate.format(formatter)
                    }
                }
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Directories Section
                    if (directories.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.folder_section_folders, directories.size),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp, start = 4.dp)
                            )
                        }
                        items(directories, key = { it.file.absolutePath }) { item ->
                            val isSelected = item.file.absolutePath in selectedPaths
                            Card(
                                shape = RoundedCornerShape(cornerStyle.dp.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected)
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ),
                                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(cornerStyle.dp.dp))
                                    .combinedClickable(
                                        onClick = {
                                            if (isSelectionMode) togglePathSelection(item.file.absolutePath)
                                            else currentDirectory = item.file
                                        },
                                        onLongClick = { togglePathSelection(item.file.absolutePath) }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Outlined.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = item.file.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = stringResource(R.string.folder_items_count, item.mediaCount),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isSelectionMode) {
                                        Icon(
                                            if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(22.dp),
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        )
                                    } else {
                                        Icon(
                                            Icons.AutoMirrored.Outlined.ArrowForwardIos,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Media Files Section
                    if (mediaFiles.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.folder_section_media, mediaFiles.size),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp, start = 4.dp)
                            )
                        }
                        items(mediaFiles, key = { it.path }) { image ->
                            val isSelected = image.path in selectedPaths
                            Card(
                                shape = RoundedCornerShape(cornerStyle.dp.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected)
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                ),
                                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(cornerStyle.dp.dp))
                                    .combinedClickable(
                                        onClick = {
                                            if (isSelectionMode) togglePathSelection(image.path)
                                            else onOpenMedia(image, mediaFiles)
                                        },
                                        onLongClick = { togglePathSelection(image.path) }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Card(
                                        shape = RoundedCornerShape((cornerStyle.dp.dp / 2).coerceAtLeast(4.dp)),
                                        modifier = Modifier.size(56.dp)
                                    ) {
                                        MediaThumbnail(
                                            image = image,
                                            modifier = Modifier.fillMaxSize(),
                                            targetSizePx = 160,
                                            isFavorite = image.id in favorites
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = image.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (image.sizeBytes > 0) {
                                                Text(
                                                    text = formatBytes(image.sizeBytes),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "•",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.outline
                                                )
                                            }
                                            Text(
                                                text = formatItemDate(image.dateTaken),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (image.isVideo && image.durationMs > 0) {
                                                Text(
                                                    text = "•",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.outline
                                                )
                                                Text(
                                                    text = formatDuration(image.durationMs),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    if (isSelectionMode) {
                                        Icon(
                                            if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.padding(end = 6.dp).size(22.dp),
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(128.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(gridSpacing.dp.dp),
                    verticalArrangement = Arrangement.spacedBy(gridSpacing.dp.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Directories Section
                    if (directories.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = stringResource(R.string.folder_section_folders, directories.size),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp, start = 4.dp)
                            )
                        }
                        items(directories, key = { it.file.absolutePath }) { item ->
                            val isSelected = item.file.absolutePath in selectedPaths
                            Card(
                                shape = RoundedCornerShape(cornerStyle.dp.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected)
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ),
                                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(cornerStyle.dp.dp))
                                    .combinedClickable(
                                        onClick = {
                                            if (isSelectionMode) togglePathSelection(item.file.absolutePath)
                                            else currentDirectory = item.file
                                        },
                                        onLongClick = { togglePathSelection(item.file.absolutePath) }
                                    )
                            ) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Text(
                                            text = item.file.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = stringResource(R.string.folder_items_count, item.mediaCount),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isSelectionMode) {
                                        Icon(
                                            if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(8.dp)
                                                .size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Media Files Section
                    if (mediaFiles.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = stringResource(R.string.folder_section_media, mediaFiles.size),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp, start = 4.dp)
                            )
                        }
                        items(mediaFiles, key = { it.path }) { image ->
                            val isSelected = image.path in selectedPaths
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(cornerStyle.dp.dp))
                                    .combinedClickable(
                                        onClick = {
                                            if (isSelectionMode) togglePathSelection(image.path)
                                            else onOpenMedia(image, mediaFiles)
                                        },
                                        onLongClick = { togglePathSelection(image.path) }
                                    )
                            ) {
                                Card(
                                    shape = RoundedCornerShape(cornerStyle.dp.dp),
                                    border = if (isSelected) BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    MediaThumbnail(
                                        image = image,
                                        modifier = Modifier.fillMaxSize(),
                                        targetSizePx = 256,
                                        isFavorite = image.id in favorites
                                    )
                                }
                                if (isSelectionMode) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPropertiesSheet && isSelectionMode) {
        SelectionPropertiesSheet(
            selectedMedia = selectedMediaItems,
            selectedDirectories = selectedDirectories,
            timelineDateFormat = timelineDateFormat,
            customTimelineDateFormat = customTimelineDateFormat,
            onDismiss = { showPropertiesSheet = false }
        )
    }

    if (confirmDeleteDialog && isSelectionMode) {
        val countToDelete = selectedPaths.size
        AlertDialog(
            onDismissRequest = { confirmDeleteDialog = false },
            title = { Text(stringResource(R.string.folder_delete_confirm_title)) },
            text = { Text(stringResource(R.string.folder_delete_confirm_desc, countToDelete)) },
            confirmButton = {
                TextButton(onClick = {
                    val pathsToDelete = selectedPaths.toList()
                    confirmDeleteDialog = false
                    withStorageAccess { performDelete(pathsToDelete) }
                }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showStorageAccessDialog) {
        AlertDialog(
            onDismissRequest = {
                showStorageAccessDialog = false
                pendingAfterAccess = null
            },
            icon = { Icon(Icons.Outlined.FolderOpen, null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(stringResource(R.string.folder_op_access_title)) },
            text = { Text(stringResource(R.string.folder_op_access_desc)) },
            confirmButton = {
                Button(onClick = {
                    showStorageAccessDialog = false
                    awaitingAllFilesAccess = true
                    val intent = Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    runCatching { context.startActivity(intent) }
                        .onFailure {
                            runCatching {
                                context.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                            }
                        }
                }) {
                    Text(stringResource(R.string.action_grant_access))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showStorageAccessDialog = false
                    pendingAfterAccess = null
                    Toast.makeText(context, R.string.toast_folder_op_no_access, Toast.LENGTH_LONG).show()
                }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    val pendingOp = pendingFolderOp
    if (pendingOp != null) {
        val currentNorm = remember(currentDirectory) {
            runCatching { currentDirectory.canonicalPath }.getOrDefault(currentDirectory.absolutePath)
                .trimEnd('/').lowercase()
        }
        val currentAlbumId = remember(pickerAlbums, currentNorm) {
            pickerAlbums.firstOrNull { album ->
                val albumNorm = runCatching { File(album.folderPath).canonicalPath }.getOrDefault(album.folderPath)
                    .trimEnd('/').lowercase()
                albumNorm.isNotBlank() && albumNorm == currentNorm
            }?.id
        }
        AlbumPickerSheet(
            action = if (pendingOp == FolderOp.MOVE) AlbumAction.MOVE else AlbumAction.COPY,
            selectedCount = selectedPaths.size,
            albums = pickerAlbums,
            currentAlbumId = currentAlbumId,
            onDismiss = { pendingFolderOp = null },
            onSelectAlbum = { album -> runFolderOp(pendingOp, folderDirectoryOf(album)) },
            onCreateAlbum = { name -> runFolderOp(pendingOp, createPicturesFolder(name)) },
        )
    }

    renameTarget?.let { file ->
        val pairedRawSibling = remember(file.absolutePath) { hasPairedRawSibling(file) }
        val siblingNames = remember(folderItems) { folderItems.mapTo(HashSet()) { it.file.name } }
        RenameFileDialog(
            currentName = file.name,
            isDirectory = file.isDirectory,
            existingNames = siblingNames,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                renameTarget = null
                withStorageAccess { performRename(file, newName) }
            },
            hint = if (pairedRawSibling) stringResource(R.string.rename_file_paired_hint) else null
        )
    }
}

private enum class FolderOp { MOVE, COPY }

/** Target directory of an album picked from [AlbumPickerSheet]. */
private fun folderDirectoryOf(album: MediaAlbum): File {
    album.folderPath.takeIf { it.isNotBlank() }?.let { return File(it) }
    album.images.firstOrNull()?.let { media ->
        File(media.path).parentFile?.takeIf { it.exists() }?.let { return it }
    }
    return File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), album.name)
}

/** New album directory, same location and name sanitising as AlbumRepository.createNewAlbumDirectory. */
private fun createPicturesFolder(albumName: String): File {
    val cleanName = albumName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), cleanName)
    if (!dir.exists()) dir.mkdirs()
    return dir
}

private fun hasPairedRawSibling(file: File): Boolean {
    val ext = file.extension.lowercase(Locale.ROOT)
    if (ext !in IMAGE_EXTENSIONS || ext in io.github.agaruppa.minisphoto.data.RAW_IMAGE_EXTENSIONS) return false
    val base = file.nameWithoutExtension
    val siblings = runCatching { file.parentFile?.listFiles() }.getOrNull() ?: return false
    return siblings.any { sibling ->
        sibling.isFile &&
            sibling.nameWithoutExtension.equals(base, ignoreCase = true) &&
            sibling.extension.lowercase(Locale.ROOT) in io.github.agaruppa.minisphoto.data.RAW_IMAGE_EXTENSIONS
    }
}

/**
 * Moves or copies files/directories into [targetDir], never overwriting an existing entry:
 * a name clash gets the " (1)" suffix from [uniqueDestinationFile]. Returns the new paths
 * plus the failure counters, so the caller can tell "no storage access" and "no free space"
 * from a generic failure instead of showing one vague toast.
 */
private fun moveOrCopyPaths(paths: List<String>, targetDir: File, move: Boolean): FolderOpOutcome {
    val newPaths = mutableListOf<String>()
    val orphanPaths = mutableListOf<String>()
    var failedCount = 0
    var accessDeniedCount = 0
    var noSpaceCount = 0
    runCatching { if (!targetDir.exists()) targetDir.mkdirs() }
    val targetPath = targetDir.absolutePath
    val targetCanonical = runCatching { targetDir.canonicalPath }.getOrNull()
    for (path in paths) {
        val src = File(path)
        val srcCanonical = runCatching { src.canonicalPath }.getOrNull() ?: src.absolutePath
        val srcParentCanonical = runCatching { src.parentFile?.canonicalPath }.getOrNull()
        val effectiveTargetCanonical = targetCanonical ?: targetPath
        if (!src.exists() ||
            srcCanonical == effectiveTargetCanonical ||
            effectiveTargetCanonical.startsWith(srcCanonical + File.separator) ||
            src.absolutePath == targetPath ||
            targetPath.startsWith(src.absolutePath + File.separator) ||
            (srcParentCanonical != null && srcParentCanonical == targetCanonical)
        ) {
            failedCount++
            continue
        }
        val dst = runCatching { uniqueDestinationFile(targetDir, src.name) }.getOrNull()
        if (dst == null) {
            failedCount++
            continue
        }
        val moved = if (move) runCatching { src.renameTo(dst) }.getOrDefault(false) else false
        if (moved) {
            newPaths.add(dst.absolutePath)
            continue
        }
        // Свободное место проверяем до копирования: usableSpace == 0 значит "неизвестно",
        // такой случай не блокируем.
        val needed = runCatching { if (src.isDirectory) treeSize(src) else src.length() }.getOrDefault(0L)
        val free = runCatching { dst.parentFile?.usableSpace ?: 0L }.getOrDefault(0L)
        if (needed > 0L && free > 0L && free < needed) {
            noSpaceCount++
            failedCount++
            continue
        }
        var denied = false
        val copied = runCatching {
            if (src.isDirectory) {
                val ok = src.copyRecursively(dst, overwrite = false) { _, ioEx ->
                    if (isAccessDenied(ioEx)) denied = true
                    throw ioEx
                }
                ok && dst.exists() && treeSize(dst) >= needed
            } else {
                val expectedLen = src.length()
                val copiedBytes = src.inputStream().use { input ->
                    dst.outputStream().use { output -> input.copyTo(output) }
                }
                dst.setLastModified(src.lastModified())
                dst.exists() && copiedBytes == expectedLen && dst.length() == expectedLen
            }
        }.onFailure { error ->
            if (isAccessDenied(error)) denied = true
            runCatching { dst.deleteRecursively() }
        }.getOrDefault(false)
        if (!copied) {
            runCatching { dst.deleteRecursively() }
            if (denied) accessDeniedCount++
            failedCount++
            continue
        }
        if (move) {
            val removed = runCatching {
                if (src.isDirectory) src.deleteRecursively() else src.delete()
            }.getOrDefault(false)
            if (removed || !src.exists()) {
                newPaths.add(dst.absolutePath)
            } else {
                // Копия есть, оригинал остался: отдельный счётчик, в newPaths не попадает.
                orphanPaths.add(dst.absolutePath)
            }
        } else {
            newPaths.add(dst.absolutePath)
        }
    }
    return FolderOpOutcome(newPaths, failedCount, accessDeniedCount, noSpaceCount, orphanPaths)
}

/** Итог операции: новые пути и счётчики отказов по причинам. */
private data class FolderOpOutcome(
    val newPaths: List<String>,
    val failedCount: Int,
    val accessDeniedCount: Int,
    val noSpaceCount: Int,
    /** Перемещение: копия создана, оригинал удалить не удалось. */
    val orphanPaths: List<String> = emptyList(),
)

/** Итог удаления: что удалено, сколько отказов и какие файлы отдать сканеру. */
private data class DeleteOutcome(
    val deletedPaths: List<String>,
    val failedCount: Int,
    val scannedFiles: List<String>,
)

private fun collectRealFilePaths(paths: List<String>): List<String> {
    val result = mutableListOf<String>()
    for (p in paths) {
        val f = File(p)
        if (f.isDirectory) {
            runCatching {
                f.walkTopDown().filter { it.isFile }.forEach { result.add(it.absolutePath) }
            }
        } else {
            result.add(f.absolutePath)
        }
    }
    return result
}

/** Суммарный размер дерева файлов (для проверки свободного места). */
private fun treeSize(dir: File): Long =
    dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

/** Отказ по правам (EACCES / Permission denied) — отдельно от прочих ошибок ввода-вывода. */
private fun isAccessDenied(error: Throwable): Boolean {
    val message = error.message ?: ""
    return message.contains("EACCES") || message.contains("Permission denied", ignoreCase = true)
}

private data class Breadcrumb(val name: String, val file: File)

private fun computeBreadcrumbs(current: File, roots: List<File>): List<Breadcrumb> {
    val matchingRoot = roots.firstOrNull { current.absolutePath.startsWith(it.absolutePath) }
    val list = mutableListOf<Breadcrumb>()
    var curr: File? = current
    while (curr != null) {
        val name = when {
            matchingRoot != null && curr.absolutePath == matchingRoot.absolutePath -> {
                if (curr.absolutePath.startsWith("/storage/emulated/0")) "Internal" else "SD Card"
            }
            curr.name.isNotBlank() -> curr.name
            else -> curr.path
        }
        list.add(0, Breadcrumb(name, curr))
        if (matchingRoot != null && curr.absolutePath == matchingRoot.absolutePath) {
            break
        }
        curr = curr.parentFile
    }
    return list
}

private fun getStorageRoots(context: Context): List<File> {
    val roots = mutableListOf<File>()
    val emulated = Environment.getExternalStorageDirectory()
    if (emulated != null && emulated.exists()) {
        roots.add(emulated)
    } else {
        roots.add(File("/storage/emulated/0"))
    }
    runCatching {
        ContextCompat.getExternalFilesDirs(context, null).forEach { dir ->
            if (dir != null) {
                val path = dir.absolutePath
                val rootPath = path.substringBefore("/Android/data")
                if (rootPath.isNotBlank() && rootPath != path) {
                    val root = File(rootPath)
                    if (root.exists() && root !in roots) {
                        roots.add(root)
                    }
                }
            }
        }
    }
    return roots
}

private fun loadDirectoryContents(directory: File): List<FolderItem> {
    if (!directory.exists() || !directory.canRead()) return emptyList()
    val files = directory.listFiles() ?: return emptyList()
    val items = mutableListOf<FolderItem>()

    for (file in files) {
        if (file.name.startsWith(".")) continue
        if (file.isDirectory) {
            val count = runCatching {
                file.listFiles()?.count { child ->
                    !child.name.startsWith(".") && (child.isDirectory || isMediaFile(child))
                } ?: 0
            }.getOrDefault(0)
            items.add(FolderItem(file = file, isDirectory = true, mediaCount = count))
        } else if (isMediaFile(file)) {
            val ext = file.extension.lowercase(Locale.ROOT)
            val isVid = ext in VIDEO_EXTENSIONS
            val resolvedMime = android.webkit.MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(ext)
                ?: if (isVid) "video/*" else "image/*"
            val orientation = if (!isVid && ext != "svg") {
                io.github.agaruppa.minisphoto.decoder.ExifOrientationHelper.readRotationDegrees(file)
            } else 0
            val media = MediaImage(
                id = syntheticFileId(file),
                uri = Uri.fromFile(file),
                name = file.name,
                dateTaken = file.lastModified(),
                width = 0,
                height = 0,
                path = file.absolutePath,
                bucketId = directory.hashCode().toLong(),
                bucketName = directory.name,
                isVideo = isVid,
                durationMs = 0L,
                mimeType = resolvedMime,
                sizeBytes = file.length(),
                orientation = orientation,
            )
            items.add(FolderItem(file = file, isDirectory = false, mediaImage = media))
        }
    }

    return items.sortedWith(compareByDescending<FolderItem> { it.isDirectory }.thenBy { it.file.name.lowercase(Locale.ROOT) })
}

/**
 * Negative, deterministic ids keep raw filesystem entries out of the positive MediaStore id
 * space, so every `id > 0` branch falls back to path based handling for these items.
 */
private fun syntheticFileId(file: File): Long {
    val hash = file.absolutePath.hashCode().toLong()
    return -(if (hash < 0) -hash else hash) - 1L
}

private fun isMediaFile(file: File): Boolean {
    val ext = file.extension.lowercase(Locale.ROOT)
    return ext in IMAGE_EXTENSIONS || ext in VIDEO_EXTENSIONS
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1000.0)).toInt()
    val index = digitGroups.coerceIn(0, units.size - 1)
    val value = bytes / Math.pow(1000.0, index.toDouble())
    return if (index == 0) "$bytes B" else String.format(Locale.US, "%.1f %s", value, units[index])
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val hours = minutes / 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes % 60, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

/**
 * Refresh requests raised when the folder browser closes: moves, copies, renames and deletes
 * performed there change MediaStore behind the gallery's back, so Photos and Albums have to be
 * re-read. [GalleryViewModel] registers its `checkForChanges()` here.
 * Kept as a separate object (not a call wired through GalleryScaffold's `onBack` lambda): the
 * GalleryScaffold composable sits at the JVM 64 KB method limit and any edit to it overflows it.
 */
internal object FolderOpsRefreshSignal {
    private val listeners = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()

    fun register(listener: () -> Unit) {
        if (!listeners.contains(listener)) listeners.add(listener)
    }

    fun unregister(listener: () -> Unit) {
        listeners.remove(listener)
    }

    fun request() {
        for (listener in listeners) listener()
    }
}
