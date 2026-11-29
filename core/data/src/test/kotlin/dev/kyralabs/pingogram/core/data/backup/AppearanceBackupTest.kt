package dev.kyralabs.pingogram.core.data.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.kyralabs.pingogram.core.datastore.DataStoreAppearanceRepository
import dev.kyralabs.pingogram.core.datastore.DataStoreChatWallpaperSeedsRepository
import dev.kyralabs.pingogram.core.datastore.DataStoreSettingsBackupRepository
import dev.kyralabs.pingogram.core.domain.model.ChatWallpaperSeeds
import dev.kyralabs.pingogram.core.domain.model.ColorSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * The color source and the chat wallpaper's seeds through a backup
 * (`docs/adr/0045-theme-and-wallpaper-as-one-look.md`): they go with the appearance settings, and a backup from before
 * color sources restores the source its dynamic color switch said, whatever this phone had chosen.
 */
@RunWith(RobolectricTestRunner::class)
class AppearanceBackupTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun TestScope.phone() =
        PreferenceDataStoreFactory
            .create(scope = backgroundScope) { File(folder.newFolder(), "settings.preferences_pb") }
            .let { store ->
                Triple(
                    DataStoreAppearanceRepository(store),
                    DataStoreSettingsBackupRepository(store),
                    DataStoreChatWallpaperSeedsRepository(store),
                )
            }

    @Test
    fun `a backup from before color sources restores the phone wallpaper's colors or the basic ones as they were`() =
        runTest {
            for ((dynamicColor, source) in listOf(true to ColorSource.PhoneWallpaper, false to ColorSource.Basic)) {
                val (appearance, backups, _) = phone()
                appearance.setColorSource(ColorSource.ChatWallpaper)
                // The settings section of a backup written by 2.6.0 and earlier, as it was saved.
                val old = """{"appearance.dynamic_color":{"type":"boolean","value":$dynamicColor}}"""

                backups.restoreSettings(JSONObject(old).toSettings())

                assertEquals(source, appearance.appearance.first().colorSource)
            }
        }

    @Test
    fun `the color source and the chat wallpaper's seeds go into a backup and come back from it`() =
        runTest {
            val (appearance, backups, seeds) = phone()
            appearance.setColorSource(ColorSource.ChatWallpaper)
            seeds.setSeeds(ChatWallpaperSeeds(light = 0x123456, dark = 0x654321))
            val saved = backups.backedUpSettings().toSettingsJson().toString()

            val (restored, restoredBackups, _) = phone()
            restoredBackups.restoreSettings(JSONObject(saved).toSettings())

            val settings = restored.appearance.first()
            assertEquals(ColorSource.ChatWallpaper, settings.colorSource)
            assertEquals(ChatWallpaperSeeds(light = 0x123456, dark = 0x654321), settings.chatWallpaperSeeds)
        }
}
