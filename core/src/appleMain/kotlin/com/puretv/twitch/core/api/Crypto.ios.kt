package com.puretv.twitch.core.api

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import platform.CoreCrypto.CC_SHA256
import platform.CoreCrypto.CC_SHA256_DIGEST_LENGTH
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecSuccess
import platform.Security.kSecRandomDefault

@OptIn(ExperimentalForeignApi::class)
actual fun secureRandomBytes(size: Int): ByteArray = ByteArray(size).also { bytes ->
    if (bytes.isNotEmpty()) {
        val status = bytes.usePinned {
            SecRandomCopyBytes(kSecRandomDefault, size.toULong(), it.addressOf(0))
        }
        check(status == errSecSuccess) { "SecRandomCopyBytes failed: $status" }
    }
}

@OptIn(ExperimentalForeignApi::class)
actual object Sha256 {
    actual fun digest(input: ByteArray): ByteArray {
        val output = ByteArray(CC_SHA256_DIGEST_LENGTH)
        output.usePinned { destination ->
            val pointer = destination.addressOf(0).reinterpret<UByteVar>()
            val result = input.usePinned { source ->
                val data = if (input.isEmpty()) null else source.addressOf(0)
                CC_SHA256(data, input.size.toUInt(), pointer)
            }
            checkNotNull(result) { "CC_SHA256 failed" }
        }
        return output
    }
}
