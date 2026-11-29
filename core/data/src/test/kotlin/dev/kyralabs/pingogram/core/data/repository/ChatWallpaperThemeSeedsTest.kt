package dev.kyralabs.pingogram.core.data.repository

import dev.kyralabs.pingogram.core.domain.model.AppearanceSettings
import dev.kyralabs.pingogram.core.domain.model.ChatWallpaperSeeds
import dev.kyralabs.pingogram.core.domain.model.FileRef
import dev.kyralabs.pingogram.core.domain.model.Wallpaper
import dev.kyralabs.pingogram.core.domain.model.WallpaperImage
import dev.kyralabs.pingogram.core.domain.repository.AccountGraph
import dev.kyralabs.pingogram.core.domain.repository.AccountRepositories
import dev.kyralabs.pingogram.core.testing.FakeAccountGraphs
import dev.kyralabs.pingogram.core.testing.FakeAppearanceRepository
import dev.kyralabs.pingogram.core.testing.FakeChatWallpaperSeedsRepository
import dev.kyralabs.pingogram.core.testing.FakeWallpaperRepository
import dev.kyralabs.pingogram.core.testing.FakeWallpaperSeedRepository
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.lang.reflect.Proxy as ReflectProxy

/**
 * The active account's chat wallpaper seeds kept for the app's colors (ADR 0045): per theme, a photo's kept seed, a
 * fill's from its colors, none for a pattern or no wallpaper; kept as they were until TDLib announces a theme; the
 * other account's after a switch; written only when they change.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatWallpaperThemeSeedsTest {
    private val first = FakeWallpaperRepository()
    private val second = FakeWallpaperRepository()
    private val graphs = FakeAccountGraphs(persistentListOf(account(0, first), account(1, second)))
    private val photoSeeds = FakeWallpaperSeedRepository(mapOf(PHOTO.id to PHOTO_SEED))
    private val appearance = FakeAppearanceRepository(AppearanceSettings())
    private val kept = FakeChatWallpaperSeedsRepository(appearance)

    private fun TestScope.started() {
        ChatWallpaperThemeSeeds(graphs, photoSeeds, { FILL_SEED }, appearance, kept, backgroundScope).start()
        runCurrent()
    }

    private val seeds get() = appearance.current.chatWallpaperSeeds

    @Test
    fun `a photo's kept seed and a fill's own, for light and for dark theme`() =
        runTest {
            first.announce(light = PHOTO, dark = FILL)
            started()

            assertEquals(ChatWallpaperSeeds(light = PHOTO_SEED, dark = FILL_SEED), seeds)
        }

    @Test
    fun `a pattern or no wallpaper has no seed, nor a photo whose seed is not found yet, until it is`() =
        runTest {
            appearance.save(AppearanceSettings(chatWallpaperSeeds = ChatWallpaperSeeds(1, 2)))
            val other = Wallpaper.Photo(9, IMAGE, isBlurred = false)
            first.announce(light = PATTERN, dark = other)
            started()
            assertEquals(ChatWallpaperSeeds(), seeds)

            photoSeeds.seeds.value += other.id to 0x00AA00
            runCurrent()
            assertEquals(ChatWallpaperSeeds(dark = 0x00AA00), seeds)

            first.announce(light = null, dark = null)
            runCurrent()
            assertEquals(ChatWallpaperSeeds(), seeds)
        }

    @Test
    fun `until TDLib announces the wallpapers, the seeds kept before stay and nothing is written`() =
        runTest {
            appearance.save(AppearanceSettings(chatWallpaperSeeds = ChatWallpaperSeeds(1, 2)))
            started()

            assertEquals(ChatWallpaperSeeds(1, 2), seeds)
            assertTrue(kept.writes.isEmpty())
        }

    @Test
    fun `seeds are written only when they change`() =
        runTest {
            appearance.save(AppearanceSettings(chatWallpaperSeeds = ChatWallpaperSeeds(PHOTO_SEED, FILL_SEED)))
            first.announce(light = PHOTO, dark = FILL)
            started()
            first.announce(light = PHOTO, dark = FILL)
            runCurrent()

            assertTrue(kept.writes.isEmpty())
        }

    @Test
    fun `switching accounts keeps the other account's seeds`() =
        runTest {
            first.announce(light = PHOTO, dark = PHOTO)
            second.announce(light = FILL, dark = PATTERN)
            started()

            graphs.active.value = 1
            runCurrent()

            assertEquals(ChatWallpaperSeeds(light = FILL_SEED, dark = null), seeds)
        }

    private fun account(
        slot: Int,
        wallpapers: FakeWallpaperRepository,
    ) = AccountGraph(
        slot,
        ReflectProxy.newProxyInstance(
            AccountRepositories::class.java.classLoader,
            arrayOf(AccountRepositories::class.java),
        ) { self, method, args ->
            // Identity, as an account's graph has.
            when (method.name) {
                "wallpaperRepository" -> wallpapers
                "equals" -> self === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(self)
                "toString" -> "AccountRepositories($slot)"
                else -> error("Not used here: ${method.name}")
            }
        } as AccountRepositories,
    )

    private companion object {
        val IMAGE = WallpaperImage(FileRef(1, 1_000))
        val PHOTO = Wallpaper.Photo(1, IMAGE, isBlurred = false)
        val PATTERN = Wallpaper.Pattern(2, IMAGE, intensity = 50, isInverted = false)
        val FILL = Wallpaper.Fill(3, persistentListOf(0x336699))
        const val PHOTO_SEED = 0xFF112233.toInt()
        const val FILL_SEED = 0xFF445566.toInt()
    }
}
