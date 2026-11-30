package dev.kyralabs.pingogram.feature.miniapp.web

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** What a Mini App's WebView takes from the app's graph: the accounts' WebView profiles. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface MiniAppEntryPoint {
    fun profiles(): MiniAppProfiles
}
