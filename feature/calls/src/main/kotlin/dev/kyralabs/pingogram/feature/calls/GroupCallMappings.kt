package dev.kyralabs.pingogram.feature.calls

import dev.kyralabs.pingogram.core.domain.model.GroupCallVideoQuality
import dev.kyralabs.pingogram.core.domain.model.MessageSender
import dev.kyralabs.pingogram.core.domain.model.StreamSegment
import dev.kyralabs.pingogram.feature.calls.engine.SegmentResult
import dev.kyralabs.pingogram.feature.calls.engine.StreamQuality
import dev.kyralabs.pingogram.feature.calls.system.SystemEndCause

internal fun GroupCallEndReason.toSystemCause(): SystemEndCause =
    when (this) {
        GroupCallEndReason.Left -> SystemEndCause.Local
        GroupCallEndReason.Ended -> SystemEndCause.Remote
        GroupCallEndReason.Disconnected, is GroupCallEndReason.Failed -> SystemEndCause.Error
    }

internal fun StreamQuality.toVideoQuality(): GroupCallVideoQuality =
    when (this) {
        StreamQuality.Thumbnail -> GroupCallVideoQuality.Thumbnail
        StreamQuality.Medium -> GroupCallVideoQuality.Medium
        StreamQuality.Full -> GroupCallVideoQuality.Full
    }

internal fun StreamSegment.toSegmentResult(): SegmentResult =
    when (this) {
        is StreamSegment.Data -> SegmentResult.Data(bytes)
        StreamSegment.NotReady -> SegmentResult.NotReady
        StreamSegment.Unavailable -> SegmentResult.ResyncNeeded
    }

internal fun MessageSender.id(): Long =
    when (this) {
        is MessageSender.User -> userId
        is MessageSender.Chat -> chatId
    }
