package dev.kyralabs.pingogram.feature.chat.ui

import dev.kyralabs.pingogram.core.domain.model.Message
import dev.kyralabs.pingogram.feature.chat.ui.composer.ComposerMode
import dev.kyralabs.pingogram.feature.chat.ui.thread.composer

/** The composer's mode with the messages fetched for its bar: of this chat by id, and of another chat. */
internal class ComposerTargetState(
    val mode: ComposerMode,
    val targets: Map<Long, Message?>,
    val elsewhere: Message?,
)
