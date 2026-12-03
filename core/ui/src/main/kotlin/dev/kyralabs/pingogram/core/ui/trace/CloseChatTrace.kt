package dev.kyralabs.pingogram.core.ui.trace

import android.os.Build
import android.os.Trace

/**
 * The trace section `closeChat` (`docs/adr/0049-chat-list-under-the-conversation.md`, Measurement): from Back leaving a
 * conversation for the chat list ([begin], `:app`, once the back press or gesture is committed) until the chat list
 * has drawn its first frame ([end], `feature:chats`). An async section, as it spans frames; `CloseChatBenchmark`
 * measures it. It costs a check of the API level while no trace records the app. Main thread only.
 */
object CloseChatTrace {
    const val SECTION = "closeChat"

    /** Whether a close is being traced. */
    private var closing = false

    /** Back left a conversation for the chat list; a close still being traced is given up (its section ends here). */
    fun begin() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        if (closing) Trace.endAsyncSection(SECTION, COOKIE)
        closing = true
        Trace.beginAsyncSection(SECTION, COOKIE)
    }

    /** The chat list has drawn its first frame; once per [begin], and nothing without one (the app's start). */
    fun end() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !closing) return
        closing = false
        Trace.endAsyncSection(SECTION, COOKIE)
    }

    /** One conversation closes at a time, so one cookie. */
    private const val COOKIE = 0
}
