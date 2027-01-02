package io.github.agaruppa.minisphoto.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.agaruppa.minisphoto.R
import io.github.agaruppa.minisphoto.data.FolderFilterMode
import io.github.agaruppa.minisphoto.data.NaturalOrderComparator
import io.github.agaruppa.minisphoto.data.StorageAccess
import io.github.agaruppa.minisphoto.ui.theme.MinisFilterChip
import io.github.agaruppa.minisphoto.ui.theme.minisFilterChipColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

internal fun normalizeStoragePath(path: String, primaryRootPath: String): String {
    val clean = path.trim().trimEnd('/')
    if (clean.isBlank()) return ""
    val cleanPrimary = primaryRootPath.trimEnd('/').ifBlank { "/storage/emulated/0" }
    return when {
        clean.equals("/sdcard", ignoreCase = true) -> cleanPrimary
        clean.startsWith("/sdcard/", ignoreCase = true) -> cleanPrimary + clean.substring("/sdcard".length)
        clean.equals("/storage/self/primary", ignoreCase = true) -> cleanPrimary
        clean.startsWith("/storage/self/primary/", ignoreCase = true) ->
            cleanPrimary + clean.substring("/storage/self/primary".length)
        else -> clean
    }
}

internal fun isFolderInList(folderPath: String, activeFolders: Set<String>): Boolean {
    val clean = folderPath.trim().trimEnd('/')
    if (clean.isBlank()) return false
    return activeFolders.any { it.trim().trimEnd('/').equals(clean, ignoreCase = true) }
}

internal fun discoverStorageRoots(
    primaryRoot: File,
    externalAppDirs: List<File?>,
    albumFolderPaths: Collection<String>,
): List<File> {
    val roots = mutableListOf<File>()
    val seen = mutableSetOf<String>()
    val primaryPath = primaryRoot.absolutePath.trimEnd('/').ifBlank { "/storage/emulated/0" }

    fun addRoot(dir: File) {
        val clean = dir.absolutePath.trimEnd('/')
        if (clean.isNotBlank() && seen.add(clean.lowercase(Locale.ROOT))) {
            roots.add(File(clean))
        }
    }

    addRoot(File(primaryPath))

    for (dir in externalAppDirs) {
        if (dir == null) continue
        val path = dir.absolutePath
        val rootPath = path.substringBefore("/Android/data")
        if (rootPath.isNotBlank() && rootPath != path) {
            val root = File(rootPath)
            if (root.exists()) addRoot(root)
        }
    }

    for (rawPath in albumFolderPaths) {
        val normalized = normalizeStoragePath(rawPath, primaryPath)
        val volumeRoot = storageRootOf(normalized) ?: continue
        addRoot(File(volumeRoot))
    }

    return roots
}

/**
 * Merges direct filesystem subdirectories (when readable) with parent/child directories inferred
 * from MediaStore album paths so Android 11+ devices without All Files Access can still browse
 * and select any media folder in primary storage (DCIM, Pictures, Download, etc.) without hitting
 * Android SAF's ACTION_OPEN_DOCUMENT_TREE privacy block.
 */
internal fun buildPickerSubdirectories(
    currentDir: File,
    fsChildren: List<File>?,
    albumFolderPaths: Collection<String>,
    primaryRootPath: String = "/storage/emulated/0",
): List<File> {
    val cleanPrimary = primaryRootPath.trimEnd('/').ifBlank { "/storage/emulated/0" }
    val currentPath = normalizeStoragePath(currentDir.absolutePath, cleanPrimary)
    val prefix = if (currentPath == "/") "/" else "$currentPath/"
    val byLowerName = LinkedHashMap<String, File>()

    fsChildren.orEmpty().forEach { child ->
        val name = child.name
        if (name.isNotBlank() && !name.startsWith(".") && child.isDirectory) {
            byLowerName.putIfAbsent(name.lowercase(Locale.ROOT), child)
        }
    }

    for (rawPath in albumFolderPaths) {
        val normalized = normalizeStoragePath(rawPath, cleanPrimary)
        if (normalized.length <= prefix.length) continue
        if (!normalized.startsWith(prefix, ignoreCase = true)) continue
        val remainder = normalized.substring(prefix.length)
        val directChildName = remainder.substringBefore('/')
        if (directChildName.isBlank() || directChildName.startsWith(".")) continue
        val key = directChildName.lowercase(Locale.ROOT)
        if (!byLowerName.containsKey(key)) {
            byLowerName[key] = File(currentPath, directChildName)
        }
    }

    return byLowerName.values.sortedWith { a, b ->
        NaturalOrderComparator.compare(a.name, b.name)
    }
}

private fun extractAlbumFolderPaths(albums: List<MediaAlbum>): List<String> {
    return albums.mapNotNull { album ->
        album.folderPath.trimEnd('/').ifBlank {
            album.images.firstOrNull { it.path.isNotBlank() }?.let { File(it.path).parent }
                ?: File(album.cover.path).parent
                ?: ""
        }.takeIf { it.isNotBlank() }
    }.distinct()
}

internal fun getPathFromTreeUri(uri: Uri): String? {
    val authority = uri.authority.orEmpty()
    val docId = try {
        DocumentsContract.getTreeDocumentId(uri)
    } catch (_: Exception) {
        try {
            DocumentsContract.getDocumentId(uri)
        } catch (_: Exception) {
            uri.lastPathSegment.orEmpty()
        }
    }
    if (docId.isBlank()) return null
    val primaryRoot = Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
    if (docId.startsWith("raw:")) {
        return docId.removePrefix("raw:").takeIf { it.startsWith("/") }
    }
    if (authority == "com.android.providers.downloads.documents") {
        if (docId == "downloads") {
            return "$primaryRoot/Download"
        }
        if (docId.startsWith("raw:")) {
            return docId.removePrefix("raw:").takeIf { it.startsWith("/") }
        }
        // Opaque msf:/numeric download tree IDs cannot be mapped reliably to a filesystem path.
        return null
    }
    if (authority == "com.android.externalstorage.documents") {
        val split = docId.split(":", limit = 2)
        val type = split.getOrNull(0).orEmpty()
        val relPath = split.getOrNull(1)?.removePrefix("/").orEmpty()
        return when {
            type.equals("primary", ignoreCase = true) -> {
                if (relPath.isBlank()) primaryRoot else "$primaryRoot/$relPath"
            }
            type.equals("home", ignoreCase = true) -> {
                if (relPath.isBlank()) "$primaryRoot/Documents" else "$primaryRoot/Documents/$relPath"
            }
            type.isNotBlank() && !type.contains('/') -> {
                if (relPath.isBlank()) "/storage/$type" else "/storage/$type/$relPath"
            }
            else -> null
        }
    }
    if (docId.startsWith("/")) {
        return docId
    }
    return null
}

@Composable
fun ExcludedFoldersDialog(
    excludedFolders: Set<String>,
    includedFolders: Set<String> = emptySet(),
    folderFilterMode: FolderFilterMode = FolderFilterMode.BLACKLIST,
    availableAlbums: List<MediaAlbum> = emptyList(),
    onRemoveExcludedFolder: (String) -> Unit,
    onAddExcludedFolder: (String) -> Unit = {},
    onSetFolderFilterMode: (FolderFilterMode) -> Unit = {},
    onAddIncludedFolder: (String) -> Unit = {},
    onRemoveIncludedFolder: (String) -> Unit = {},
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    var showChooserDialog by remember { mutableStateOf(false) }
    var showAlbumPickerDialog by remember { mutableStateOf(false) }
    var showStoragePickerDialog by remember { mutableStateOf(false) }
    val isWhitelist = folderFilterMode == FolderFilterMode.WHITELIST
    val activeFolders = if (isWhitelist) includedFolders else excludedFolders

    fun addFolderPath(rawPath: String): Boolean {
        val clean = rawPath.trim().trimEnd('/')
        if (clean.isBlank()) return false
        if (isFolderInList(clean, activeFolders)) {
            Toast.makeText(
                context,
                if (isWhitelist) R.string.dialog_folder_already_whitelisted else R.string.dialog_folder_already_excluded,
                Toast.LENGTH_SHORT
            ).show()
            return false
        }
        if (isWhitelist) {
            onAddIncludedFolder(clean)
            Toast.makeText(context, R.string.toast_folder_whitelisted, Toast.LENGTH_SHORT).show()
        } else {
            onAddExcludedFolder(clean)
            Toast.makeText(context, R.string.toast_folder_excluded, Toast.LENGTH_SHORT).show()
        }
        return true
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.folder_filter_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MinisFilterChip(
                        modifier = Modifier.weight(1f),
                        selected = !isWhitelist,
                        onClick = { onSetFolderFilterMode(FolderFilterMode.BLACKLIST) },
                        colors = minisFilterChipColors(),
                        label = {
                            Text(
                                stringResource(R.string.folder_filter_mode_blacklist),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        }
                    )
                    MinisFilterChip(
                        modifier = Modifier.weight(1f),
                        selected = isWhitelist,
                        onClick = { onSetFolderFilterMode(FolderFilterMode.WHITELIST) },
                        colors = minisFilterChipColors(),
                        label = {
                            Text(
                                stringResource(R.string.folder_filter_mode_whitelist),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )
                        }
                    )
                }
                Text(
                    text = stringResource(
                        if (isWhitelist) R.string.folder_filter_whitelist_hint
                        else R.string.folder_filter_blacklist_hint
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                if (activeFolders.isEmpty()) {
                    Text(
                        stringResource(
                            if (isWhitelist) R.string.no_whitelisted_folders
                            else R.string.no_excluded_folders
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)
                    ) {
                        items(activeFolders.sorted()) { folderPath ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(folderPath.substringAfterLast('/'), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(folderPath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = {
                                    if (isWhitelist) {
                                        onRemoveIncludedFolder(folderPath)
                                        Toast.makeText(context, R.string.toast_folder_unwhitelisted, Toast.LENGTH_SHORT).show()
                                    } else {
                                        onRemoveExcludedFolder(folderPath)
                                        Toast.makeText(context, R.string.toast_folder_unexcluded, Toast.LENGTH_SHORT).show()
                                    }
                                }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { showChooserDialog = true }) {
                Icon(Icons.Outlined.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(if (isWhitelist) R.string.action_add_whitelisted_folder else R.string.action_add_excluded_folder))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(R.string.action_done_editing))
            }
        }
    )

    if (showChooserDialog) {
        AlertDialog(
            onDismissRequest = { showChooserDialog = false },
            title = {
                Text(
                    stringResource(
                        if (isWhitelist) R.string.dialog_add_whitelisted_folder_title
                        else R.string.dialog_add_excluded_folder_title
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showChooserDialog = false
                                showAlbumPickerDialog = true
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Outlined.PhotoAlbum,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    stringResource(
                                        if (isWhitelist) R.string.whitelist_option_choose_album
                                        else R.string.exclude_option_choose_album
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    stringResource(
                                        if (isWhitelist) R.string.whitelist_option_choose_album_desc
                                        else R.string.exclude_option_choose_album_desc
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                showChooserDialog = false
                                showStoragePickerDialog = true
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Outlined.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    stringResource(R.string.section_folder_view),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    stringResource(
                                        if (isWhitelist) R.string.whitelist_option_system_picker_desc
                                        else R.string.exclude_option_system_picker_desc
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showChooserDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showAlbumPickerDialog) {
        AlertDialog(
            onDismissRequest = { showAlbumPickerDialog = false },
            title = {
                Text(
                    stringResource(
                        if (isWhitelist) R.string.dialog_choose_album_to_whitelist_title
                        else R.string.dialog_choose_album_to_exclude_title
                    )
                )
            },
            text = {
                if (availableAlbums.isEmpty()) {
                    Text(
                        stringResource(R.string.no_albums_to_exclude),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)
                    ) {
                        items(availableAlbums, key = { it.id }) { album ->
                            val folderPath = remember(album) {
                                album.folderPath.trimEnd('/').ifBlank {
                                    album.images.firstOrNull { it.path.isNotBlank() }?.let { File(it.path).parent }
                                        ?: File(album.cover.path).parent
                                        ?: ""
                                }
                            }
                            val isAlreadyInList = remember(folderPath, activeFolders) {
                                isFolderInList(folderPath, activeFolders)
                            }

                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isAlreadyInList)
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                    else
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isAlreadyInList) {
                                        if (addFolderPath(folderPath)) {
                                            showAlbumPickerDialog = false
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Card(
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.size(52.dp)
                                    ) {
                                        MediaThumbnail(album.cover, Modifier.fillMaxSize())
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = album.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isAlreadyInList) {
                                                stringResource(
                                                    if (isWhitelist) R.string.dialog_folder_already_whitelisted
                                                    else R.string.dialog_folder_already_excluded
                                                )
                                            } else {
                                                "${album.images.size} · $folderPath"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isAlreadyInList)
                                                MaterialTheme.colorScheme.primary
                                            else
                                                MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAlbumPickerDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showStoragePickerDialog) {
        StorageFolderPickerDialog(
            isWhitelist = isWhitelist,
            activeFolders = activeFolders,
            availableAlbums = availableAlbums,
            onSelectFolder = { selectedPath ->
                if (addFolderPath(selectedPath)) {
                    showStoragePickerDialog = false
                }
            },
            onDismissRequest = { showStoragePickerDialog = false },
        )
    }
}

@Composable
private fun StorageFolderPickerDialog(
    isWhitelist: Boolean,
    activeFolders: Set<String>,
    availableAlbums: List<MediaAlbum>,
    onSelectFolder: (String) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val albumFolderPaths = remember(availableAlbums) { extractAlbumFolderPaths(availableAlbums) }
    val primaryRoot = remember {
        Environment.getExternalStorageDirectory()?.takeIf { it.exists() }
            ?: File("/storage/emulated/0")
    }
    val storageRoots = remember(primaryRoot, albumFolderPaths) {
        val externalDirs = runCatching {
            ContextCompat.getExternalFilesDirs(context, null).toList()
        }.getOrDefault(emptyList())
        discoverStorageRoots(primaryRoot, externalDirs, albumFolderPaths)
    }

    var currentDir by remember(storageRoots) {
        mutableStateOf(storageRoots.firstOrNull() ?: primaryRoot)
    }
    var subdirectories by remember { mutableStateOf<List<File>>(emptyList()) }
    var hasAllFilesAccess by remember { mutableStateOf(StorageAccess.hasWriteAccess(context)) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowGranted = StorageAccess.hasWriteAccess(context)
                if (nowGranted != hasAllFilesAccess) {
                    hasAllFilesAccess = nowGranted
                    reloadNonce++
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(currentDir, albumFolderPaths, reloadNonce) {
        subdirectories = withContext(Dispatchers.IO) {
            val fsChildren = runCatching { currentDir.listFiles()?.toList() }.getOrNull()
            buildPickerSubdirectories(
                currentDir = currentDir,
                fsChildren = fsChildren,
                albumFolderPaths = albumFolderPaths,
                primaryRootPath = primaryRoot.absolutePath,
            )
        }
    }

    val isAtRoot = remember(currentDir, storageRoots) {
        val clean = currentDir.absolutePath.trimEnd('/')
        storageRoots.any { it.absolutePath.trimEnd('/').equals(clean, ignoreCase = true) } ||
            currentDir.parentFile == null
    }
    val currentAlreadyAdded = remember(currentDir, activeFolders) {
        isFolderInList(currentDir.absolutePath, activeFolders)
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                stringResource(
                    if (isWhitelist) R.string.dialog_add_whitelisted_folder_title
                    else R.string.dialog_add_excluded_folder_title
                )
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (storageRoots.size > 1) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(storageRoots, key = { it.absolutePath }) { root ->
                            val isSelected = currentDir.absolutePath.equals(root.absolutePath, ignoreCase = true) ||
                                currentDir.absolutePath.startsWith(root.absolutePath + "/", ignoreCase = true)
                            val isSd = !root.absolutePath.equals(primaryRoot.absolutePath, ignoreCase = true) &&
                                !root.absolutePath.startsWith("/data")
                            MinisFilterChip(
                                selected = isSelected,
                                onClick = { currentDir = root },
                                colors = minisFilterChipColors(),
                                leadingIcon = {
                                    Icon(
                                        if (isSd) Icons.Outlined.SdCard else Icons.Outlined.Storage,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        if (isSd) stringResource(R.string.storage_sd_card)
                                        else stringResource(R.string.storage_internal)
                                    )
                                }
                            )
                        }
                    }
                }

                // Current directory path bar + Up navigation
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!isAtRoot && currentDir.parentFile != null) {
                        IconButton(
                            onClick = { currentDir.parentFile?.let { currentDir = it } },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.folder_up),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = currentDir.absolutePath,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                if (subdirectories.isEmpty()) {
                    Text(
                        text = stringResource(R.string.folder_section_folders, 0),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp)
                    ) {
                        items(subdirectories, key = { it.absolutePath }) { child ->
                            val alreadyInList = isFolderInList(child.absolutePath, activeFolders)
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                                        alpha = if (alreadyInList) 0.25f else 0.5f
                                    )
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { currentDir = child }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = child.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onSelectFolder(child.absolutePath) },
                                        enabled = !alreadyInList
                                    ) {
                                        Icon(
                                            imageVector = if (alreadyInList) Icons.Outlined.Check else Icons.Outlined.Add,
                                            contentDescription = stringResource(
                                                if (isWhitelist) R.string.action_add_whitelisted_folder
                                                else R.string.action_add_excluded_folder
                                            ),
                                            tint = if (alreadyInList) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // On Android 11+, Scoped Storage hides non-media/empty folders from File.listFiles().
                // Media folders from MediaStore are already shown above; offer 1-tap Settings shortcut
                // if the user also wants to browse empty/non-media directories.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !hasAllFilesAccess) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val intent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }.onFailure {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                                    }
                                }
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.settings_storage_access_title),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(R.string.action_grant),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSelectFolder(currentDir.absolutePath) },
                enabled = !isAtRoot && !currentAlreadyAdded
            ) {
                Text(
                    stringResource(
                        if (isWhitelist) R.string.action_add_whitelisted_folder
                        else R.string.action_add_excluded_folder
                    )
                )
            }
        }
    )
}
