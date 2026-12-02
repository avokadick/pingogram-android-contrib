package dev.kyralabs.pingogram.feature.miniapp.web

/**
 * Which of Android's pickers a page's file input opens (`docs/adr/0044-mini-apps.md` point 6), neither needing a
 * permission: the Photo Picker where the input takes only photos or videos, the document picker for anything else.
 * Only the files the user picks reach the page.
 */
internal sealed interface FilePick {
    /** Whether the input takes several files (`<input multiple>`). */
    val multiple: Boolean

    /** The Photo Picker, showing [kind]. */
    data class Media(
        val kind: MediaKind,
        override val multiple: Boolean,
    ) : FilePick

    /** The document picker, for files of [mimeTypes]: any type, where the input does not narrow it. */
    data class Documents(
        val mimeTypes: List<String>,
        override val multiple: Boolean,
    ) : FilePick
}

/** What the Photo Picker shows. */
internal sealed interface MediaKind {
    data object Images : MediaKind

    data object Videos : MediaKind

    data object ImagesAndVideos : MediaKind

    /** Only files of this one type, such as `image/png`. */
    data class Only(
        val mimeType: String,
    ) : MediaKind
}

/**
 * The picker for an input that accepts [acceptTypes] (each entry as WebView gives it, possibly several separated by
 * commas): any file where it names none, or names a file extension, which Android's pickers do not filter by.
 */
internal fun filePickFor(
    acceptTypes: Array<String>?,
    multiple: Boolean,
): FilePick {
    val types =
        acceptTypes
            .orEmpty()
            .flatMap { it.split(',') }
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
    if (types.isEmpty() || types.any { '/' !in it }) return FilePick.Documents(listOf(ANY_FILE), multiple)
    return mediaKindOf(types)?.let { FilePick.Media(it, multiple) } ?: FilePick.Documents(types, multiple)
}

/** What the Photo Picker shows for [types], or null where they are not only photos and videos. */
private fun mediaKindOf(types: List<String>): MediaKind? {
    val images = types.all { it.startsWith(IMAGE) }
    val videos = types.all { it.startsWith(VIDEO) }
    return when {
        types.size == 1 && !types.single().endsWith("/*") && (images || videos) -> MediaKind.Only(types.single())
        images -> MediaKind.Images
        videos -> MediaKind.Videos
        types.all { it.startsWith(IMAGE) || it.startsWith(VIDEO) } -> MediaKind.ImagesAndVideos
        else -> null
    }
}

private const val ANY_FILE = "*/*"
private const val IMAGE = "image/"
private const val VIDEO = "video/"
