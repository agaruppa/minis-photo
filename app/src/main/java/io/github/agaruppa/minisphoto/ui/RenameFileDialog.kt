@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package io.github.agaruppa.minisphoto.ui

import io.github.agaruppa.minisphoto.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
internal fun RenameFileDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    hint: String? = null,
    isDirectory: Boolean = false,
) {
    val nameWithoutExt = if (isDirectory) currentName else currentName.substringBeforeLast('.')
    val ext = if (isDirectory) "" else currentName.substringAfterLast('.', "")
    var newName by remember { mutableStateOf(nameWithoutExt) }
    val trimmedName = newName.trim()
    val invalid = newName.contains('/') ||
        newName.contains(':') ||
        newName.contains('\\') ||
        trimmedName == "." ||
        trimmedName == ".."
    val invalidText = stringResource(R.string.rename_file_invalid)
    val supporting: String? = if (invalid) invalidText else hint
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
                    isError = invalid,
                    supportingText = if (supporting != null) { { Text(supporting) } } else null,
                    modifier = Modifier.fillMaxWidth(),
                    suffix = if (ext.isNotEmpty()) { { Text(".$ext", color = MaterialTheme.colorScheme.outline) } } else null
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val finalName = if (ext.isNotEmpty()) "$trimmedName.$ext" else trimmedName
                    onConfirm(finalName)
                    onDismiss()
                },
                enabled = newName.isNotBlank() && !invalid && trimmedName != nameWithoutExt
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
