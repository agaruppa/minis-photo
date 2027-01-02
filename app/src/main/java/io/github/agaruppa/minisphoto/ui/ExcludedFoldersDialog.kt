package io.github.agaruppa.minisphoto.ui

import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PhotoAlbum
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
import androidx.compose.runtime.getValue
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
import io.github.agaruppa.minisphoto.R
import io.github.agaruppa.minisphoto.data.FolderFilterMode
import io.github.agaruppa.minisphoto.ui.theme.MinisFilterChip
import io.github.agaruppa.minisphoto.ui.theme.minisFilterChipColors
import java.io.File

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
    val isWhitelist = folderFilterMode == FolderFilterMode.WHITELIST
    val activeFolders = if (isWhitelist) includedFolders else excludedFolders

    val openDocumentTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            val resolved = getPathFromTreeUri(uri)
            if (resolved != null && resolved.isNotBlank()) {
                val clean = resolved.trimEnd('/')
                if (clean in activeFolders) {
                    Toast.makeText(
                        context,
                        if (isWhitelist) R.string.dialog_folder_already_whitelisted else R.string.dialog_folder_already_excluded,
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    if (isWhitelist) {
                        onAddIncludedFolder(clean)
                        Toast.makeText(context, R.string.toast_folder_whitelisted, Toast.LENGTH_SHORT).show()
                    } else {
                        onAddExcludedFolder(clean)
                        Toast.makeText(context, R.string.toast_folder_excluded, Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                Toast.makeText(context, R.string.toast_auto_backup_folder_failed, Toast.LENGTH_LONG).show()
            }
        }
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
                                runCatching {
                                    openDocumentTreeLauncher.launch(null)
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        R.string.toast_no_system_folder_picker,
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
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
                                    stringResource(R.string.exclude_option_system_picker),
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
                                folderPath.isNotBlank() && folderPath in activeFolders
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
                                        if (folderPath.isNotBlank()) {
                                            val clean = folderPath.trimEnd('/')
                                            if (isWhitelist) {
                                                onAddIncludedFolder(clean)
                                                Toast.makeText(context, R.string.toast_folder_whitelisted, Toast.LENGTH_SHORT).show()
                                            } else {
                                                onAddExcludedFolder(clean)
                                                Toast.makeText(context, R.string.toast_folder_excluded, Toast.LENGTH_SHORT).show()
                                            }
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
}
