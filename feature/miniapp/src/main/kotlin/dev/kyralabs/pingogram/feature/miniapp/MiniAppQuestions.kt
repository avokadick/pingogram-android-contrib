package dev.kyralabs.pingogram.feature.miniapp

/**
 * The one question a Mini App's screen shows at a time ([MiniAppUiState.question]), whichever handler asks it: the
 * page's requests for the user ([MiniAppRequests]) and its location ([MiniAppLocation]). [onShown] gets the question to
 * show, null for none.
 */
internal class MiniAppQuestions(
    private val onShown: (MiniAppQuestion?) -> Unit,
) {
    /** The question showing; null while none does. */
    var shown: MiniAppQuestion? = null
        private set

    /** Shows [question] unless another one shows; whether it shows. */
    fun ask(question: MiniAppQuestion): Boolean {
        if (shown != null) return false
        shown = question
        onShown(question)
        return true
    }

    /** Hides [question], where it is the one showing. */
    fun close(question: MiniAppQuestion) {
        if (shown != question) return
        shown = null
        onShown(null)
    }
}
