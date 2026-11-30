package dev.kyralabs.pingogram.push

/**
 * The UnifiedPush Android protocol, `AND_3` (https://unifiedpush.org/developers/spec/android/): the broadcasts between
 * Pingogram and the distributor app, their extras and their limits (`docs/adr/0043-unifiedpush-for-foss.md`).
 */
internal object UnifiedPushProtocol {
    const val ACTION_REGISTER = "org.unifiedpush.android.distributor.REGISTER"
    const val ACTION_UNREGISTER = "org.unifiedpush.android.distributor.UNREGISTER"
    const val ACTION_MESSAGE_ACK = "org.unifiedpush.android.distributor.MESSAGE_ACK"

    const val ACTION_NEW_ENDPOINT = "org.unifiedpush.android.connector.NEW_ENDPOINT"
    const val ACTION_REGISTRATION_FAILED = "org.unifiedpush.android.connector.REGISTRATION_FAILED"
    const val ACTION_MESSAGE = "org.unifiedpush.android.connector.MESSAGE"
    const val ACTION_UNREGISTERED = "org.unifiedpush.android.connector.UNREGISTERED"
    const val ACTION_TEMP_UNAVAILABLE = "org.unifiedpush.android.connector.TEMP_UNAVAILABLE"

    const val EXTRA_TOKEN = "token"
    const val EXTRA_PI = "pi"
    const val EXTRA_MESSAGE = "message"
    const val EXTRA_ENDPOINT = "endpoint"
    const val EXTRA_ID = "id"
    const val EXTRA_BYTES_MESSAGE = "bytesMessage"
    const val EXTRA_REASON = "reason"
    const val EXTRA_USE_DISTRIBUTOR = "useDistributor"

    /** The package the identifying `PendingIntent` of a registration names, below Android 14. */
    const val DUMMY_APP = "org.unifiedpush.dummy_app"

    const val MAX_TOKEN_BYTES = 100
    const val MAX_ID_BYTES = 100
    const val MAX_ENDPOINT_BYTES = 1000
    const val MAX_MESSAGE_BYTES = 4096
}
