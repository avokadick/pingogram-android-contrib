package dev.kyralabs.pingogram.feature.miniapp.web

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Which picker a page's file input opens (`docs/adr/0044-mini-apps.md` point 6). */
class MiniAppFilePickTest {
    private fun pick(
        vararg accept: String,
        multiple: Boolean = false,
    ) = filePickFor(arrayOf(*accept), multiple)

    @Test
    fun `an input that names no type opens the document picker for any file`() {
        val any = FilePick.Documents(listOf("*/*"), multiple = false)

        assertEquals(any, filePickFor(null, multiple = false))
        assertEquals(any, pick())
        assertEquals(any, pick(""))
        assertEquals(any, pick("*/*"))
    }

    @Test
    fun `photos, videos or both open the Photo Picker showing them`() {
        assertEquals(FilePick.Media(MediaKind.Images, multiple = false), pick("image/*"))
        assertEquals(FilePick.Media(MediaKind.Images, multiple = false), pick("image/png", "image/jpeg"))
        assertEquals(FilePick.Media(MediaKind.Videos, multiple = false), pick("video/*"))
        assertEquals(FilePick.Media(MediaKind.ImagesAndVideos, multiple = false), pick("image/*,video/mp4"))
    }

    @Test
    fun `one exact type shows only files of that type, however the page wrote it`() {
        assertEquals(FilePick.Media(MediaKind.Only("image/png"), multiple = false), pick(" IMAGE/PNG "))
        assertEquals(FilePick.Media(MediaKind.Only("video/mp4"), multiple = false), pick("video/mp4", "video/mp4"))
    }

    @Test
    fun `other types open the document picker for them`() {
        assertEquals(
            FilePick.Documents(listOf("application/pdf", "image/*"), multiple = false),
            pick("application/pdf", "image/*"),
        )
    }

    @Test
    fun `a file extension, which pickers cannot filter by, lets the user pick any file`() {
        assertEquals(FilePick.Documents(listOf("*/*"), multiple = false), pick("image/*,.heic"))
        assertEquals(FilePick.Documents(listOf("*/*"), multiple = false), pick(".pdf"))
    }

    @Test
    fun `an input taking several files lets the user pick several`() {
        assertEquals(FilePick.Media(MediaKind.Images, multiple = true), pick("image/*", multiple = true))
        assertEquals(FilePick.Documents(listOf("*/*"), multiple = true), pick(multiple = true))
    }
}
