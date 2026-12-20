package com.pulseaudio.app.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

class AudioImportLaunchers(
    private val launchFiles: () -> Unit,
    private val launchFolder: () -> Unit,
) {
    fun importFiles() = launchFiles()

    fun importFolder() = launchFolder()
}

/**
 * SAF pickers for audio documents. The system picker grants temporary read access; the
 * repository copies bytes immediately and never asks for a storage permission.
 */
@Composable
fun rememberAudioImportLaunchers(
    onFiles: (List<Uri>) -> Unit,
    onFolder: (Uri) -> Unit,
): AudioImportLaunchers {
    val currentOnFiles by rememberUpdatedState(onFiles)
    val currentOnFolder by rememberUpdatedState(onFolder)

    val filesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) currentOnFiles(uris)
    }
    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) currentOnFolder(uri)
    }

    return remember(filesLauncher, folderLauncher) {
        AudioImportLaunchers(
            launchFiles = { filesLauncher.launch(arrayOf("audio/*")) },
            launchFolder = { folderLauncher.launch(null) },
        )
    }
}
