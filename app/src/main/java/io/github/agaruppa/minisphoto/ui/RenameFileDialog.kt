@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package io.github.agaruppa.minisphoto.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.agaruppa.minisphoto.R

@Composable
internal fun RenameFileDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    hint: String? = null,
    isDirectory: Boolean = false,
    existingNames: Set<String> = emptySet(),
) {
    val lastDot = if (isDirectory) -1 else currentName.lastIndexOf('.')
    val nameWithoutExt = if (lastDot > 0) currentName.substring(0, lastDot) else currentName
    val ext = if (lastDot > 0 && lastDot < currentName.lastIndex) currentName.substring(lastDot + 1) else ""
    var newName by remember(currentName) { mutableStateOf(nameWithoutExt) }
    val trimmedName = newName.trim()
    val finalCandidate = if (ext.isNotEmpty()) "$trimmedName.$ext" else trimmedName
    val invalidChars = newName.any { it.isISOControl() || it == '/' || it == ':' || it == '\\' } ||
        trimmedName == "." ||
        trimmedName == ".."
    val nameConflict = remember(finalCandidate, currentName, existingNames) {
        if (finalCandidate.equals(currentName, ignoreCase = true)) {
            false
        } else {
            existingNames.any { it.equals(finalCandidate, ignoreCase = true) }
        }
    }
    val hasError = invalidChars || nameConflict
    val invalidText = stringResource(R.string.rename_file_invalid)
    val existsText = stringResource(R.string.toast_rename_name_taken)
    val supporting: String? = when {
        invalidChars -> invalidText
        nameConflict -> existsText
        else -> hint
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_file_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(stringResource(R.string.rename_file_hint)) },
                    singleLine = true,
                    isError = hasError,
                    supportingText = if (supporting != null) { { Text(supporting) } } else null,
                    modifier = Modifier.fillMaxWidth(),
                    suffix = if (ext.isNotEmpty()) { { Text(".$ext", color = MaterialTheme.colorScheme.outline) } } else null
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(finalCandidate)
                    onDismiss()
                },
                enabled = trimmedName.isNotBlank() && !hasError && trimmedName != nameWithoutExt
            ) {
                Text(stringResource(R.string.action_rename))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
