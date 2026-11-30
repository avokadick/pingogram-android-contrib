plugins {
    alias(libs.plugins.pingogram.android.feature)
    // Kotlin warnings fail the build here (docs/audit/v1-readiness.md).
    alias(libs.plugins.pingogram.kotlin.warnings)
}

dependencies {
    // The bridge's web message listener and document-start script, and one WebView profile per account
    // (docs/adr/0044-mini-apps.md point 5 and 7): never addJavascriptInterface.
    implementation(libs.androidx.webkit)

    testImplementation(projects.core.testing)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
