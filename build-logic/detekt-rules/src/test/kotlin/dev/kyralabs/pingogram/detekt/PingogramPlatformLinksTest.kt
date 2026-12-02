package dev.kyralabs.pingogram.detekt

import io.gitlab.arturbosch.detekt.api.Finding
import io.gitlab.arturbosch.detekt.test.assertThat
import io.gitlab.arturbosch.detekt.test.lint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.createParentDirectories
import kotlin.io.path.writeText

/** [PingogramPlatformLinks]: links that would open through the window's handler, outside core:ui's helper file. */
class PingogramPlatformLinksTest {
    @TempDir
    lateinit var projectDir: Path

    private fun lint(
        code: String,
        path: String = FEATURE_SOURCE,
    ): List<Finding> {
        val file = projectDir.resolve(path).createParentDirectories()
        file.writeText(code.trimIndent())
        return PingogramPlatformLinks().lint(file)
    }

    @Test
    fun `reports reading LocalUriHandler, qualified or not`() {
        val code =
            """
            @Composable fun Open() {
                val handler = LocalUriHandler.current
                val again = androidx.compose.ui.platform.LocalUriHandler.current
            }
            """

        assertEquals(2, lint(code).size)
    }

    @Test
    fun `reports building a LinkAnnotation Url, and importing it to build one unnamed`() {
        val code =
            """
            import androidx.compose.ui.text.LinkAnnotation.Url

            val link = LinkAnnotation.Url("https://pingogram.app")
            val other = Url("https://pingogram.app")
            """

        assertEquals(2, lint(code).size)
    }

    @Test
    fun `allows the helpers, providing the handler, and reading a Url's address`() {
        val code =
            """
            @Composable fun Open(link: LinkAnnotation) {
                val handler = rememberAppUriHandler()
                val url = (link as? LinkAnnotation.Url)?.url
                val styled = appLink("https://pingogram.app", null, rememberAppLinkListener())
                CompositionLocalProvider(LocalUriHandler provides handler) { }
            }
            """

        assertThat(lint(code)).isEmpty()
    }

    @Test
    fun `allows core ui's helper file and tests`() {
        val code = "@Composable fun handler() = LocalUriHandler.current"

        assertThat(lint(code, path = "core/ui/src/main/kotlin/dev/kyralabs/pingogram/core/ui/link/AppUriHandler.kt"))
            .isEmpty()
        assertThat(lint(code, path = "feature/chat/src/test/kotlin/dev/kyralabs/pingogram/feature/chat/LinkTest.kt"))
            .isEmpty()
        assertThat(lint(code, path = "core/ui/src/main/kotlin/dev/kyralabs/pingogram/core/ui/text/Other.kt"))
            .singleElement()
    }

    @Test
    fun `the message points to the helper`() {
        val message = lint("@Composable fun handler() = LocalUriHandler.current").single().message

        assertTrue(message.endsWith("use core:ui's rememberAppUriHandler()."), message)
    }

    private companion object {
        const val FEATURE_SOURCE = "feature/chat/src/main/kotlin/dev/kyralabs/pingogram/feature/chat/LinkOpener.kt"
    }
}
