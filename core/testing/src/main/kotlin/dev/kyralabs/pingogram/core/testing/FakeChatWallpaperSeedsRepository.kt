package dev.kyralabs.pingogram.core.testing

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.ChatWallpaperSeeds
import dev.kyralabs.pingogram.core.domain.repository.ChatWallpaperSeedsRepository

/** [ChatWallpaperSeedsRepository] into [appearance]'s settings, as the settings file keeps them; each in [writes]. */
class FakeChatWallpaperSeedsRepository(
    private val appearance: FakeAppearanceRepository,
) : ChatWallpaperSeedsRepository {
    val writes = mutableListOf<ChatWallpaperSeeds>()

    override suspend fun setSeeds(seeds: ChatWallpaperSeeds): Outcome<Unit> {
        writes += seeds
        appearance.save(appearance.current.copy(chatWallpaperSeeds = seeds))
        return Outcome.Success(Unit)
    }
}
