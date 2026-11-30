package dev.kyralabs.pingogram.push

/** Wraps a Web Push private key for storage and unwraps it again ([KeystorePrivateKeyCipher]). */
interface PrivateKeyCipher {
    fun wrap(key: ByteArray): ByteArray

    fun unwrap(wrapped: ByteArray): ByteArray
}
