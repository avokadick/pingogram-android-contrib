package dev.kyralabs.pingogram.feature.miniapp.web

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** Opens Android's picker for a page's file input ([FilePick]); [onPicked] gets the files picked, null for none. */
internal fun interface MiniAppFiles {
    fun pick(
        pick: FilePick,
        onPicked: (List<Uri>?) -> Unit,
    )
}

/**
 * The pickers a Mini App's file inputs open, one at a time: a new input's request ends the one before with no files.
 * A pick that cannot open (no app on the device handles it) ends with none.
 */
@Composable
internal fun rememberMiniAppFiles(): MiniAppFiles {
    val waiting = remember { WaitingPick() }
    val media = rememberLauncherForActivityResult(PickVisualMedia()) { waiting.end(listOfNotNull(it)) }
    val mediaFiles = rememberLauncherForActivityResult(PickMultipleVisualMedia()) { waiting.end(it) }
    val document = rememberLauncherForActivityResult(OpenDocument()) { waiting.end(listOfNotNull(it)) }
    val documents = rememberLauncherForActivityResult(OpenMultipleDocuments()) { waiting.end(it) }
    return remember(waiting, media, mediaFiles, document, documents) {
        MiniAppFiles { pick, onPicked ->
            waiting.start(onPicked)
            try {
                when (pick) {
                    is FilePick.Media -> {
                        val request = PickVisualMediaRequest(pick.kind.visualMediaType())
                        if (pick.multiple) mediaFiles.launch(request) else media.launch(request)
                    }

                    is FilePick.Documents -> {
                        val types = pick.mimeTypes.toTypedArray()
                        if (pick.multiple) documents.launch(types) else document.launch(types)
                    }
                }
            } catch (_: ActivityNotFoundException) {
                waiting.end(emptyList())
            }
        }
    }
}

/** The page waiting for its files; it hears once, nothing for an empty pick. */
private class WaitingPick {
    private var onPicked: ((List<Uri>?) -> Unit)? = null

    fun start(next: (List<Uri>?) -> Unit) {
        end(emptyList())
        onPicked = next
    }

    fun end(files: List<Uri>) {
        val waiting = onPicked ?: return
        onPicked = null
        waiting(files.ifEmpty { null })
    }
}

private fun MediaKind.visualMediaType(): PickVisualMedia.VisualMediaType =
    when (this) {
        MediaKind.Images -> PickVisualMedia.ImageOnly
        MediaKind.Videos -> PickVisualMedia.VideoOnly
        MediaKind.ImagesAndVideos -> PickVisualMedia.ImageAndVideo
        is MediaKind.Only -> PickVisualMedia.SingleMimeType(mimeType)
    }
