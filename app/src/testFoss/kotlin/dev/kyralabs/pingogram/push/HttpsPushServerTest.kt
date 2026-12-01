package dev.kyralabs.pingogram.push

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URL
import java.security.cert.Certificate
import javax.net.ssl.HttpsURLConnection

/** [HttpsPushServer]: one POST of the encrypted message to an `https://` address, within 10 s, and its answer. */
class HttpsPushServerTest {
    private val opened = mutableListOf<FakeConnection>()
    private var reply: (FakeConnection) -> Unit = { it.code = 201 }

    private fun runServer(block: suspend (HttpsPushServer) -> Unit) =
        runTest {
            val server =
                HttpsPushServer(StandardTestDispatcher(testScheduler)) { url ->
                    FakeConnection(url).also {
                        opened += it
                        reply(it)
                    }
                }
            block(server)
        }

    @Test
    fun `only an https address with a host is posted to`() {
        assertEquals(true, HttpsPushServer.isHttps("https://ntfy.sh/upAbc123?up=1"))
        assertEquals(false, HttpsPushServer.isHttps("http://ntfy.sh/upAbc123?up=1"))
        assertEquals(false, HttpsPushServer.isHttps("content://ntfy.sh/upAbc123"))
        assertEquals(false, HttpsPushServer.isHttps("https:///upAbc123"))
        assertEquals(false, HttpsPushServer.isHttps("not an address"))
    }

    @Test
    fun `a cleartext address is not contacted at all`() =
        runServer { server ->
            assertNull(server.post("http://ntfy.sh/upAbc123", BODY))
            assertEquals(emptyList<FakeConnection>(), opened)
        }

    @Test
    fun `it posts only the encrypted message, with Web Push's headers, 10 s timeouts and no redirects`() =
        runServer { server ->
            val answer = server.post(ENDPOINT, BODY)

            val connection = opened.single()
            assertEquals(PushServer.Answer(code = 201), answer)
            assertEquals(ENDPOINT, connection.url.toString())
            assertEquals("POST", connection.requestMethod)
            assertArrayEquals(BODY, connection.sent.toByteArray())
            assertEquals(
                mapOf(
                    "Content-Type" to "application/octet-stream",
                    "Content-Encoding" to "aes128gcm",
                    "TTL" to "60",
                    "Urgency" to "high",
                    "User-Agent" to "Pingogram",
                ),
                connection.headers,
            )
            assertEquals(listOf(10_000, 10_000), listOf(connection.connectTimeout, connection.readTimeout))
            assertFalse(connection.instanceFollowRedirects)
            assertTrue(connection.disconnected)
        }

    @Test
    fun `the user agent is Pingogram alone, with no version or device`() =
        runServer { server ->
            server.post(ENDPOINT, BODY)

            assertEquals("Pingogram", opened.single().headers["User-Agent"])
        }

    @Test
    fun `an error answer keeps its code, Retry-After and body`() =
        runServer { server ->
            reply = {
                it.code = 429
                it.retryAfter = "3600"
                it.error = """{"code":42908,"http":429}"""
            }

            val answer = server.post(ENDPOINT, BODY)

            assertEquals(PushServer.Answer(429, "3600", """{"code":42908,"http":429}"""), answer)
        }

    @Test
    fun `no answer, as when offline or past the timeout, is null`() =
        runServer { server ->
            reply = { it.failure = IOException("timeout") }

            assertNull(server.post(ENDPOINT, BODY))
            assertTrue(opened.single().disconnected)
        }

    /** A connection that records what was sent and answers as [reply] set it up; nothing goes on the network. */
    class FakeConnection(
        url: URL,
    ) : HttpsURLConnection(url) {
        val headers = mutableMapOf<String, String>()
        val sent = ByteArrayOutputStream()
        var code = 0
        var retryAfter: String? = null
        var error: String? = null
        var failure: IOException? = null
        var disconnected = false

        override fun setRequestProperty(
            key: String,
            value: String,
        ) {
            headers[key] = value
        }

        override fun getOutputStream(): OutputStream = failure?.let { throw it } ?: sent

        override fun getResponseCode(): Int = code

        override fun getErrorStream(): InputStream? = error?.let { ByteArrayInputStream(it.toByteArray()) }

        override fun getInputStream(): InputStream = ByteArrayInputStream(ByteArray(0))

        override fun getHeaderField(name: String): String? = retryAfter.takeIf { name == "Retry-After" }

        override fun disconnect() {
            disconnected = true
        }

        override fun connect() = Unit

        override fun usingProxy(): Boolean = false

        override fun getCipherSuite(): String = ""

        override fun getLocalCertificates(): Array<Certificate> = emptyArray()

        override fun getServerCertificates(): Array<Certificate> = emptyArray()
    }

    private companion object {
        const val ENDPOINT = "https://ntfy.sh/upAbc123?up=1"
        val BODY = byteArrayOf(1, 2, 3, 4)
    }
}
