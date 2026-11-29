package dev.kyralabs.pingogram.feature.chat.ui.emoji

import app.cash.turbine.test
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.StickerSetDetails
import dev.kyralabs.pingogram.core.domain.model.StickerSetKind
import dev.kyralabs.pingogram.core.domain.model.StickerSetSummary
import dev.kyralabs.pingogram.core.domain.repository.StickerSettings
import dev.kyralabs.pingogram.core.testing.FakeStickerSettingsRepository
import dev.kyralabs.pingogram.feature.chat.ui.FakeMessageActionRepository
import dev.kyralabs.pingogram.feature.chat.ui.FakeStickerSetRepository
import dev.kyralabs.pingogram.feature.chat.ui.panel.sticker
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** A tapped custom emoji's pack (FR-X29): found from its sticker's set, opened by its link, only while it is on. */
@OptIn(ExperimentalCoroutinesApi::class)
class EmojiPackViewModelTest {
    private val settings = FakeStickerSettingsRepository()
    private val emoji = FakeMessageActionRepository()
    private val sets = FakeStickerSetRepository()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        emoji.customEmoji = Outcome.Success(mapOf(EMOJI to sticker(fileId = 1, setId = SET)))
        sets.sets[SET] = Outcome.Success(details(SET, name = "PixelFaces"))
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(): EmojiPackViewModel {
        val viewModel = EmojiPackViewModel(settings, emoji, sets)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.enabled.collect {} }
        runCurrent()
        return viewModel
    }

    @Test
    fun `a tapped custom emoji opens its pack's link`() =
        runTest {
            val viewModel = viewModel()

            viewModel.effects.test {
                viewModel.open(EMOJI)
                assertEquals(EmojiPackEffect.Open("https://t.me/addemoji/PixelFaces"), awaitItem())
            }
            assertEquals(listOf(listOf(EMOJI)), emoji.customEmojiRequests)
        }

    @Test
    fun `turned off in Settings, it opens nothing and asks nothing`() =
        runTest {
            settings.settings.value = StickerSettings(opensEmojiPacks = false)
            val viewModel = viewModel()

            assertFalse(viewModel.enabled.value)
            viewModel.effects.test {
                viewModel.open(EMOJI)
                runCurrent()
                expectNoEvents()
            }
            assertTrue(emoji.customEmojiRequests.isEmpty())
        }

    @Test
    fun `a custom emoji Telegram does not know, or outside any set, says it was not found`() =
        runTest {
            emoji.customEmoji = Outcome.Success(mapOf(OTHER to sticker(fileId = 2, setId = 0)))
            val viewModel = viewModel()

            viewModel.effects.test {
                viewModel.open(EMOJI)
                assertEquals(EmojiPackEffect.Failed(DomainError.NotFound), awaitItem())
                viewModel.open(OTHER)
                assertEquals(EmojiPackEffect.Failed(DomainError.NotFound), awaitItem())
            }
        }

    @Test
    fun `offline, the failure is what the snackbar says`() =
        runTest {
            emoji.customEmoji = Outcome.Failure(DomainError.Network)
            val viewModel = viewModel()

            viewModel.effects.test {
                viewModel.open(EMOJI)
                assertEquals(EmojiPackEffect.Failed(DomainError.Network), awaitItem())
            }
        }

    @Test
    fun `a set that cannot be read fails as Telegram says`() =
        runTest {
            sets.sets[SET] = Outcome.Failure(DomainError.FloodWait(30))
            val viewModel = viewModel()

            viewModel.effects.test {
                viewModel.open(EMOJI)
                assertEquals(EmojiPackEffect.Failed(DomainError.FloodWait(30)), awaitItem())
            }
        }

    private fun details(
        id: Long,
        name: String,
    ) = StickerSetDetails(
        StickerSetSummary(id, "Pixel faces", 64, cover = null, name = name, kind = StickerSetKind.Emoji),
        persistentListOf(),
    )

    private companion object {
        const val EMOJI = 5_000L
        const val OTHER = 5_001L
        const val SET = 77L
    }
}
