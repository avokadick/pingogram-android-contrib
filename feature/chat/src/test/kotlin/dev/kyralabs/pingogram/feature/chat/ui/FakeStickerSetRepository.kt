package dev.kyralabs.pingogram.feature.chat.ui

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.StickerSetDetails
import dev.kyralabs.pingogram.core.domain.model.StickerSetKind
import dev.kyralabs.pingogram.core.domain.model.StickerSetSummary
import dev.kyralabs.pingogram.core.domain.repository.StickerSetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf

/**
 * The user's installed custom emoji sets ([installedEmoji]) and sets by id ([sets]), every read of one recorded in
 * [setRequests]; what the conversation and its panel never call fails the test.
 */
class FakeStickerSetRepository : StickerSetRepository {
    val installedEmoji = MutableStateFlow<Outcome<List<StickerSetSummary>>>(Outcome.Success(emptyList()))

    val sets = mutableMapOf<Long, Outcome<StickerSetDetails>>()

    val setRequests = mutableListOf<Long>()

    override fun installedSets(kind: StickerSetKind): Flow<Outcome<List<StickerSetSummary>>> =
        if (kind == StickerSetKind.Emoji) installedEmoji else unused()

    override fun stickerSet(setId: Long): Flow<Outcome<StickerSetDetails>> {
        setRequests += setId
        return flowOf(sets[setId] ?: Outcome.Failure(DomainError.NotFound))
    }

    override fun archivedSets(kind: StickerSetKind) = unused()

    override fun trendingSets(kind: StickerSetKind) = unused()

    override suspend fun searchSets(
        query: String,
        kind: StickerSetKind,
    ) = unused()

    override suspend fun findSet(name: String) = unused()

    override suspend fun install(setId: Long) = unused()

    override suspend fun archive(setId: Long) = unused()

    override suspend fun remove(setId: Long) = unused()

    override suspend fun reorder(
        setIds: List<Long>,
        kind: StickerSetKind,
    ) = unused()

    override suspend fun markTrendingViewed(setIds: List<Long>) = unused()

    private fun unused(): Nothing = throw UnsupportedOperationException("Not used by the conversation")
}
