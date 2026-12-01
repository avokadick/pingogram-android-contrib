package dev.kyralabs.pingogram.push

import dev.kyralabs.pingogram.core.common.Dispatcher
import dev.kyralabs.pingogram.core.common.PingogramDispatchers
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runInterruptible
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.net.URLConnection
import javax.inject.Inject
import javax.net.ssl.HttpsURLConnection
import kotlin.time.Duration.Companion.seconds

/**
 * Posts the test push with Android's own `HttpsURLConnection`, no library (owner, 2026-12-01): HTTPS only, under the
 * app's cleartext-off network config; off the main thread with a 10 s timeout; no redirects; and nothing but the
 * encrypted message, with the headers RFC 8030 and RFC 8188 ask for. Its `User-Agent` is "Pingogram" alone: Android's
 * default names the Android version and the phone model (owner, 2026-12-01).
 */
internal class HttpsPushServer(
    private val io: CoroutineDispatcher,
    /** Opens the connection to an address; tests pass their own. */
    private val open: (URL) -> URLConnection,
) : PushServer {
    @Inject
    constructor(
        @Dispatcher(PingogramDispatchers.IO) io: CoroutineDispatcher,
    ) : this(io, URL::openConnection)

    override suspend fun post(
        endpoint: String,
        body: ByteArray,
    ): PushServer.Answer? {
        if (!isHttps(endpoint)) return null
        return runInterruptible(io) {
            try {
                (open(URL(endpoint)) as? HttpsURLConnection)?.let { send(it, body) }
            } catch (_: IOException) {
                null
            }
        }
    }

    private fun send(
        connection: HttpsURLConnection,
        body: ByteArray,
    ): PushServer.Answer =
        try {
            connection.apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT
                readTimeout = TIMEOUT
                instanceFollowRedirects = false
                useCaches = false
                doOutput = true
                setFixedLengthStreamingMode(body.size)
                setRequestProperty("Content-Type", "application/octet-stream")
                setRequestProperty("Content-Encoding", "aes128gcm")
                setRequestProperty("TTL", TIME_TO_LIVE)
                setRequestProperty("Urgency", "high")
                setRequestProperty("User-Agent", USER_AGENT)
            }
            connection.outputStream.use { it.write(body) }
            val code = connection.responseCode
            val text = (connection.errorStream ?: connection.inputStream)?.use { it.readUpTo(BODY_BYTES) }
            PushServer.Answer(
                code = code,
                retryAfter = connection.getHeaderField("Retry-After"),
                body = text?.toString(Charsets.UTF_8).orEmpty(),
            )
        } finally {
            connection.disconnect()
        }

    internal companion object {
        private val TIMEOUT = 10.seconds.inWholeMilliseconds.toInt()

        /** Seconds the server may keep the test push for: it is useless once the test has given up waiting. */
        private const val TIME_TO_LIVE = "60"

        /** Who sends the test push, without a version or a device, which Android's default would add. */
        private const val USER_AGENT = "Pingogram"

        /** Enough of an error body for its code, such as ntfy's `"code":42908`. */
        private const val BODY_BYTES = 1024

        /** Only `https://` addresses with a host: never cleartext, whatever the distributor gave. */
        fun isHttps(endpoint: String): Boolean =
            try {
                URL(endpoint).let { it.protocol == "https" && it.host.isNotEmpty() }
            } catch (_: IOException) {
                false
            }
    }
}

/** At most [limit] bytes of the stream: `readNBytes` is Android 13+ only. */
private fun InputStream.readUpTo(limit: Int): ByteArray {
    val buffer = ByteArray(limit)
    var read = 0
    while (read < limit) {
        val count = read(buffer, read, limit - read)
        if (count < 0) break
        read += count
    }
    return buffer.copyOf(read)
}
