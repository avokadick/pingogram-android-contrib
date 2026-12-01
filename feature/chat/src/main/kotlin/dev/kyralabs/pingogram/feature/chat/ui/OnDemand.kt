package dev.kyralabs.pingogram.feature.chat.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.ViewModel

/**
 * A view model of the conversation that is made only once the user first asks for what it does: a sheet or dialog most
 * conversations never open, whose view model would otherwise be made, and start its work, in the conversation's first
 * frame (`docs/audit/smoothness-audit-2026-12.md`, F4). Events [send] before it exists wait, and go to it once it does
 * ([viewModelOrNull]); once asked for, it stays for the screen, after process death too.
 */
@Stable
internal class OnDemand<E>(
    private val requested: MutableState<Boolean>,
) {
    /** The events sent before the view model exists, in order. */
    private val waiting = mutableListOf<E>()

    /** Where events go once the view model exists. */
    private var target: ((E) -> Unit)? = null

    /** Whether the view model has been asked for. */
    val isRequested: Boolean get() = requested.value

    /** Sends [event] to the view model, which it asks for first if it does not exist yet. */
    fun send(event: E) {
        val to = target
        if (to != null) {
            to(event)
        } else {
            waiting += event
            requested.value = true
        }
    }

    /** From now on events go to [to], the waiting ones first; null again once it leaves. */
    fun attach(to: ((E) -> Unit)?) {
        target = to
        if (to != null) {
            val events = waiting.toList()
            waiting.clear()
            events.forEach(to)
        }
    }
}

/** An [OnDemand] whose request survives configuration changes and process death. */
@Composable
internal fun <E> rememberOnDemand(): OnDemand<E> {
    val requested = rememberSaveable { mutableStateOf(false) }
    return remember(requested) { OnDemand(requested) }
}

/**
 * The view model [create] makes once this has been asked for, with the events that waited for it handed to [deliver],
 * and every later one; null before it is asked for, so nothing is made.
 */
@Composable
internal fun <E, VM : ViewModel> OnDemand<E>.viewModelOrNull(
    create: @Composable () -> VM,
    deliver: (VM, E) -> Unit,
): VM? {
    if (!isRequested) return null
    val viewModel = create()
    DisposableEffect(this, viewModel) {
        attach { deliver(viewModel, it) }
        onDispose { attach(null) }
    }
    return viewModel
}
