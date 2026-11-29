package dev.kyralabs.pingogram.core.ui.illustration

import android.app.UiModeManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.github.takahirom.roborazzi.captureRoboImage
import dev.kyralabs.pingogram.core.domain.model.ThemeMode
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Goldens of every illustration's still frame (ADR 0046), a sheet per set in light and dark, and one scene right to
 * left, at high contrast and in AMOLED.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1000dp-h1100dp-hdpi")
class IllustrationScreenshotTest {
    @After
    fun resetSystemContrast() = setSystemContrast(0f)

    @Test
    fun set1Light() = capture(ThemeMode.Light, set1, columns = 3)

    @Test
    fun set1Dark() = capture(ThemeMode.Dark, set1, columns = 3)

    @Test
    fun set2Light() = capture(ThemeMode.Light, set2, columns = 4)

    @Test
    fun set2Dark() = capture(ThemeMode.Dark, set2, columns = 4)

    @Test
    fun set3Light() = capture(ThemeMode.Light, set3, columns = 6)

    @Test
    fun set3Dark() = capture(ThemeMode.Dark, set3, columns = 6)

    // s01 mirrors; s16 (a clock) does not.
    @Test
    fun rightToLeft() = capture(ThemeMode.Light, listOf(Illustrations.s01, Illustrations.s16), columns = 2, rtl = true)

    @Test
    fun highContrast() {
        setSystemContrast(1f)
        capture(ThemeMode.Light, listOf(Illustrations.s06), columns = 1)
    }

    @Test
    fun amoled() = capture(ThemeMode.Dark, listOf(Illustrations.s06), columns = 1, amoled = true)

    private fun setSystemContrast(level: Float) {
        val uiModeManager = RuntimeEnvironment.getApplication().getSystemService(UiModeManager::class.java)
        shadowOf(uiModeManager).setContrast(level)
    }

    private fun capture(
        themeMode: ThemeMode,
        scenes: List<IllustrationScene>,
        columns: Int,
        rtl: Boolean = false,
        amoled: Boolean = false,
    ) = captureRoboImage {
        CompositionLocalProvider(
            LocalInspectionMode provides true,
            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        ) {
            PingogramTheme(themeMode = themeMode, dynamicColor = false, amoled = amoled) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    // A scrolling column, as an empty state is: the scenes keep their own sizes.
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        scenes.chunked(columns).forEach { row ->
                            Row(horizontalArrangement = Arrangement.Start) { row.forEach { Illustration(it) } }
                        }
                    }
                }
            }
        }
    }

    private companion object {
        val set1 = Illustrations.all.filter { it.number() <= 12 }
        val set2 = Illustrations.all.filter { it.number() in 13..29 }
        val set3 = Illustrations.all.filter { it.number() >= 30 }

        fun IllustrationScene.number(): Int = id.filter(Char::isDigit).toInt()
    }
}
