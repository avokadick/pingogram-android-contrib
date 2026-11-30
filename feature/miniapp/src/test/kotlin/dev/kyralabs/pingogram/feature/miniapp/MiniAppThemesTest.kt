package dev.kyralabs.pingogram.feature.miniapp

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.toArgb
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** A Mini App's colors come from the app's color roles, as the same places in the app use them. */
class MiniAppThemesTest {
    private val colors = darkColorScheme()
    private val theme = miniAppTheme(colors)

    @Test
    fun `the page, its grouped sections and its bars are the app's surfaces`() {
        assertEquals(colors.surface.toArgb(), theme.background)
        assertEquals(colors.surfaceContainerHigh.toArgb(), theme.secondaryBackground)
        assertEquals(colors.surface.toArgb(), theme.sectionBackground)
        assertEquals(colors.surfaceContainer.toArgb(), theme.headerBackground)
        assertEquals(colors.surfaceContainer.toArgb(), theme.bottomBarBackground)
        assertEquals(colors.outlineVariant.toArgb(), theme.sectionSeparator)
    }

    @Test
    fun `text, buttons, links and destructive actions keep their roles`() {
        assertEquals(colors.onSurface.toArgb(), theme.text)
        assertEquals(colors.onSurfaceVariant.toArgb(), theme.hint)
        assertEquals(colors.primary.toArgb(), theme.link)
        assertEquals(colors.primary.toArgb(), theme.button)
        assertEquals(colors.onPrimary.toArgb(), theme.buttonText)
        assertEquals(colors.error.toArgb(), theme.destructiveText)
    }
}
