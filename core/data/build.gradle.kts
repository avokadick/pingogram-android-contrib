plugins {
    alias(libs.plugins.pingogram.android.library)
    alias(libs.plugins.pingogram.android.hilt)
    // Kotlin warnings fail the build here (docs/audit/v1-readiness.md).
    alias(libs.plugins.pingogram.kotlin.warnings)
}

dependencies {
    api(projects.core.domain)
    implementation(projects.core.datastore)
    implementation(projects.core.tdlib)
    // The demo's client and its storage (Accounts, docs/adr/0034-demo-mode-for-store-review.md).
    implementation(projects.core.demo)
    // LocationManagerCompat and ContextCompat (AndroidDeviceLocationRepository, AndroidSharedStorageRepository,
    // AndroidNetworkRepository's Data Saver receiver).
    implementation(libs.androidx.core)
    // Whether an activity is visible, for TDLib's "online" option (TdlibNetworkTypeReporter).
    implementation(libs.androidx.lifecycle.process)

    testImplementation(projects.core.testing)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    // AppearanceBackupTest restores a backup's settings into a real settings file (core:datastore's).
    testImplementation(libs.androidx.datastore.preferences)
    // AndroidMediaProcessorTest decodes, turns and writes real images on Robolectric's native graphics (JUnit 4).
    testImplementation(libs.robolectric)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.vintage.engine)
}
