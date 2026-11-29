package dev.kyralabs.pingogram.core.data.repository

import javax.inject.Inject

/**
 * What an outgoing message gets before it goes, as the settings say: its options' defaults ([sendDefaults]) and its
 * text's links without tracking ([links]). One injected part for the repositories that send.
 */
class OutgoingRules
    @Inject
    constructor(
        val sendDefaults: SendDefaults,
        val links: OutgoingLinkCleaner,
    )
