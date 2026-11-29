package dev.kyralabs.pingogram.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.cash.turbine.test
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.AppearanceSettings
import dev.kyralabs.pingogram.core.domain.model.BubbleCorners
import dev.kyralabs.pingogram.core.domain.model.ChatAppearance
import dev.kyralabs.pingogram.core.domain.model.ChatWallpaper
import dev.kyralabs.pingogram.core.domain.model.ChatWallpaperSeeds
import dev.kyralabs.pingogram.core.domain.model.ColorSource
import dev.kyralabs.pingogram.core.domain.model.Contrast
import dev.kyralabs.pingogram.core.domain.model.GroupBubbles
import dev.kyralabs.pingogram.core.domain.model.ThemeMode
import dev.kyralabs.pingogram.core.domain.model.ThemePalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException

/** [DataStoreAppearanceRepository] on a real Preferences DataStore in a temporary file. */
class DataStoreAppearanceRepositoryTest {
    @TempDir
    lateinit var directory: File

    private val file get() = File(directory, "settings.preferences_pb")

    private fun TestScope.dataStore(scope: CoroutineScope = backgroundScope): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })

    private fun TestScope.repository(dataStore: DataStore<Preferences> = dataStore()) =
        DataStoreAppearanceRepository(dataStore)

    @Test
    fun `reads the defaults before anything is saved`() =
        runTest {
            assertEquals(AppearanceSettings(), repository().appearance.first())
        }

    @Test
    fun `saves each setting`() =
        runTest {
            val repository = repository()

            repository.setThemeMode(ThemeMode.Dark)
            repository.setColorSource(ColorSource.Basic)
            repository.setContrast(Contrast.High)
            repository.setAmoled(true)

            assertEquals(
                AppearanceSettings(
                    themeMode = ThemeMode.Dark,
                    colorSource = ColorSource.Basic,
                    contrast = Contrast.High,
                    amoled = true,
                ),
                repository.appearance.first(),
            )
        }

    @Test
    fun `saving succeeds`() =
        runTest {
            assertEquals(Outcome.Success(Unit), repository().setThemeMode(ThemeMode.Light))
        }

    @Test
    fun `emits every change, and nothing for a setting saved again unchanged`() =
        runTest {
            val repository = repository()

            repository.appearance.test {
                assertEquals(AppearanceSettings(), awaitItem())

                repository.setThemeMode(ThemeMode.Light)
                assertEquals(AppearanceSettings(themeMode = ThemeMode.Light), awaitItem())

                repository.setThemeMode(ThemeMode.Light)
                repository.setAmoled(true)
                assertEquals(AppearanceSettings(themeMode = ThemeMode.Light, amoled = true), awaitItem())
            }
        }

    @Test
    fun `settings survive the app process`() =
        runTest {
            val firstProcess = CoroutineScope(Job() + StandardTestDispatcher(testScheduler))
            val first = repository(dataStore(firstProcess))
            first.setContrast(Contrast.Medium)
            first.setColorSource(ColorSource.Basic)
            // One DataStore per file at a time: the first one goes with its scope.
            firstProcess.coroutineContext[Job]?.cancelAndJoin()

            val restarted = repository().appearance.first()

            assertEquals(AppearanceSettings(contrast = Contrast.Medium, colorSource = ColorSource.Basic), restarted)
        }

    @Test
    fun `a color theme survives the app process and turns the wallpaper's colors off with it`() =
        runTest {
            val firstProcess = CoroutineScope(Job() + StandardTestDispatcher(testScheduler))
            val first = repository(dataStore(firstProcess))
            assertEquals(Outcome.Success(Unit), first.setPalette(ThemePalette.Teal))
            firstProcess.coroutineContext[Job]?.cancelAndJoin()

            val restarted = repository().appearance.first()

            assertEquals(AppearanceSettings(colorSource = ColorSource.Basic, palette = ThemePalette.Teal), restarted)
        }

    @Test
    fun `turning the wallpaper's colors back on keeps the color theme`() =
        runTest {
            val repository = repository()
            repository.setPalette(ThemePalette.Monochrome)

            repository.setColorSource(ColorSource.PhoneWallpaper)

            assertEquals(
                AppearanceSettings(colorSource = ColorSource.PhoneWallpaper, palette = ThemePalette.Monochrome),
                repository.appearance.first(),
            )
        }

    @Test
    fun `chat wallpaper colors are a source of their own, which a color theme replaces`() =
        runTest {
            val repository = repository()

            repository.setColorSource(ColorSource.ChatWallpaper)
            assertEquals(ColorSource.ChatWallpaper, repository.appearance.first().colorSource)
            assertEquals(false, repository.appearance.first().dynamicColor)

            repository.setPalette(ThemePalette.Red)
            assertEquals(ColorSource.Basic, repository.appearance.first().colorSource)
        }

    @Test
    fun `before color sources, the dynamic color switch alone says the source`() =
        runTest {
            val off = dataStore()
            off.edit { it[booleanPreferencesKey("appearance.dynamic_color")] = false }
            assertEquals(ColorSource.Basic, repository(off).appearance.first().colorSource)

            off.edit { it[booleanPreferencesKey("appearance.dynamic_color")] = true }
            assertEquals(ColorSource.PhoneWallpaper, repository(off).appearance.first().colorSource)
        }

    @Test
    fun `the dynamic color switch is written beside the source, for an older version`() =
        runTest {
            val dataStore = dataStore()
            repository(dataStore).setColorSource(ColorSource.ChatWallpaper)

            assertEquals(false, dataStore.data.first()[booleanPreferencesKey("appearance.dynamic_color")])
        }

    @Test
    fun `the chat wallpaper's seeds are kept, and a missing one removed`() =
        runTest {
            val dataStore = dataStore()
            val repository = repository(dataStore)
            val seeds = DataStoreChatWallpaperSeedsRepository(dataStore)

            assertEquals(Outcome.Success(Unit), seeds.setSeeds(ChatWallpaperSeeds(light = 0x112233, dark = 0x445566)))
            assertEquals(ChatWallpaperSeeds(0x112233, 0x445566), repository.appearance.first().chatWallpaperSeeds)

            seeds.setSeeds(ChatWallpaperSeeds(light = 0x778899))
            assertEquals(ChatWallpaperSeeds(light = 0x778899), repository.appearance.first().chatWallpaperSeeds)
        }

    @Test
    fun `the chat appearance survives the app process`() =
        runTest {
            val firstProcess = CoroutineScope(Job() + StandardTestDispatcher(testScheduler))
            val first = repository(dataStore(firstProcess))
            first.setChatTextScale(1.2f)
            first.setBubbleCorners(BubbleCorners.Large)
            first.setChatWallpaper(ChatWallpaper.SecondaryToPrimary)
            first.setGroupBubbles(GroupBubbles.Tinted)
            first.setWallpaperDimming(35)
            firstProcess.coroutineContext[Job]?.cancelAndJoin()

            val restarted = repository().appearance.first()

            assertEquals(
                ChatAppearance(1.2f, BubbleCorners.Large, ChatWallpaper.SecondaryToPrimary, GroupBubbles.Tinted, 35),
                restarted.chat,
            )
        }

    @Test
    fun `a text size off the steps or out of range reads as the nearest step`() =
        runTest {
            val dataStore = dataStore()
            dataStore.edit { it[floatPreferencesKey("appearance.chat.text_scale")] = 1.17f }
            assertEquals(
                1.15f,
                repository(dataStore)
                    .appearance
                    .first()
                    .chat.textScale,
                0.001f,
            )

            dataStore.edit { it[floatPreferencesKey("appearance.chat.text_scale")] = 9f }
            assertEquals(
                ChatAppearance.MAX_TEXT_SCALE,
                repository(dataStore)
                    .appearance
                    .first()
                    .chat.textScale,
                0.001f,
            )
        }

    @Test
    fun `the wallpaper dims by 30 percent in dark theme until the user changes it`() =
        runTest {
            assertEquals(
                30,
                repository(dataStore())
                    .appearance
                    .first()
                    .chat.wallpaperDimming,
            )
        }

    @Test
    fun `the wallpaper's dimming stays within 0 to 100 percent`() =
        runTest {
            val dataStore = dataStore()
            val repository = repository(dataStore)
            repository.setWallpaperDimming(140)
            assertEquals(
                100,
                repository.appearance
                    .first()
                    .chat.wallpaperDimming,
            )

            dataStore.edit { it[intPreferencesKey("appearance.chat.wallpaper_dimming")] = -5 }
            assertEquals(
                0,
                repository(dataStore)
                    .appearance
                    .first()
                    .chat.wallpaperDimming,
            )
        }

    @Test
    fun `a value saved by another version that this one does not know reads as the default`() =
        runTest {
            val dataStore = dataStore()
            dataStore.edit {
                it[stringPreferencesKey("appearance.theme_mode")] = "Sepia"
                it[stringPreferencesKey("appearance.contrast")] = "Extreme"
                it[stringPreferencesKey("appearance.palette")] = "Chartreuse"
                it[stringPreferencesKey("appearance.chat.bubble_corners")] = "Square"
                it[stringPreferencesKey("appearance.chat.wallpaper")] = "Photo"
                it[stringPreferencesKey("appearance.chat.group_bubbles")] = "Rainbow"
            }

            assertEquals(AppearanceSettings(), repository(dataStore).appearance.first())
        }

    @Test
    fun `settings that cannot be read count as the defaults`() =
        runTest {
            val repository = DataStoreAppearanceRepository(FailingDataStore())

            assertEquals(AppearanceSettings(), repository.appearance.first())
        }

    @Test
    fun `a setting that cannot be written fails`() =
        runTest {
            val result = DataStoreAppearanceRepository(FailingDataStore()).setAmoled(true)

            assertTrue((result as Outcome.Failure).error is DomainError.Unknown)
        }

    /** A settings file that can be neither read nor written, as on a failing disk. */
    private class FailingDataStore : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw IOException("Disk unavailable") }

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            throw IOException("Disk full: ${transform(emptyPreferences()).asMap().size} keys not written")
    }
}
