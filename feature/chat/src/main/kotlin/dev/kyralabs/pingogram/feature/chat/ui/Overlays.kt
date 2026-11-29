package dev.kyralabs.pingogram.feature.chat.ui

import dev.kyralabs.pingogram.core.domain.model.Chat
import dev.kyralabs.pingogram.core.domain.model.ChatHistory
import dev.kyralabs.pingogram.feature.chat.ui.attach.AttachOption
import dev.kyralabs.pingogram.feature.chat.ui.attach.PollSheet
import dev.kyralabs.pingogram.feature.chat.ui.attach.PreviewDraft
import dev.kyralabs.pingogram.feature.chat.ui.attach.isChannel
import dev.kyralabs.pingogram.feature.chat.ui.checklist.ChecklistSheet
import dev.kyralabs.pingogram.feature.chat.ui.composer.ComposerBar
import dev.kyralabs.pingogram.feature.chat.ui.composer.ComposerMode
import dev.kyralabs.pingogram.feature.chat.ui.thread.composer
import kotlinx.collections.immutable.ImmutableList

/**
 * The composer's mode with the bar messages fetched for it, the actions sheet, the delete confirmation, the attach
 * preview and whether the poll form is open.
 */
internal class Overlays(
    val composerTargets: ComposerTargetState,
    val sheet: MessageActionsSheet?,
    val deleteDialog: DeleteMessagesDialog?,
    val preview: PreviewDraft?,
    val pollOpen: Boolean,
    val checklistOpen: Boolean,
) {
    val mode: ComposerMode get() = composerTargets.mode

    /** The poll form while it is open, where the user may write and the chat takes polls. */
    fun pollSheet(
        chat: Chat,
        canWrite: Boolean,
        canSchedule: Boolean,
        options: ImmutableList<AttachOption>,
    ): PollSheet? =
        PollSheet(chat.isChannel, canSchedule).takeIf { canWrite && pollOpen && AttachOption.Poll in options }

    /** The checklist form while it is open, where the user may write and the chat takes checklists. */
    fun checklistSheet(
        canWrite: Boolean,
        canSchedule: Boolean,
        options: ImmutableList<AttachOption>,
    ): ChecklistSheet? =
        ChecklistSheet(canSchedule).takeIf {
            canWrite && checklistOpen &&
                AttachOption.Checklist in options
        }

    fun bar(
        chat: Chat,
        history: ChatHistory,
        people: ChatPeople,
    ): ComposerBar? = composerBar(mode, chat, history, composerTargets.targets, people, composerTargets.elsewhere)
}
