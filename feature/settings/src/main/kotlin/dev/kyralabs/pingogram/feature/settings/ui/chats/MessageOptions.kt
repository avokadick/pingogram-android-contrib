package dev.kyralabs.pingogram.feature.settings.ui.chats

import dev.kyralabs.pingogram.core.domain.repository.ListenSettingsRepository
import dev.kyralabs.pingogram.core.domain.repository.MiniAppSettingsRepository
import javax.inject.Inject

/**
 * The Chats page's Messages settings kept in repositories of their own: whether messages can be listened to ([listen],
 * `REQUIREMENTS.md` FR-X26) and whether bots' Mini Apps open ([miniApps], FR-X30).
 */
class MessageOptions
    @Inject
    constructor(
        val listen: ListenSettingsRepository,
        val miniApps: MiniAppSettingsRepository,
    )
