package com.whatsavail

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.Mac

/**
 * Converts radio addresses into stable, per-install opaque identifiers.
 * The original address is never returned or persisted.
 */
class LocalIdentifierHasher {
    fun hashWifiBssid(bssid: String): String = hashRadioAddress(bssid)

    fun hashRadioAddress(address: String): String {
        val normalized = address.trim().lowercase()
        require(normalized.isNotEmpty() && normalized != "02:00:00:00:00:00") {
            "A usable radio identifier is not available."
        }
        val mac = Mac.getInstance(HMAC_ALGORITHM)
        mac.init(getOrCreateKey())
        return mac.doFinal(normalized.toByteArray(Charsets.UTF_8))
            .joinToString(separator = "") { byte -> "%02x".format(byte) }
    }

    private fun getOrCreateKey(): java.security.Key {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        keyStore.getKey(KEY_ALIAS, null)?.let { return it }

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_HMAC_SHA256,
            ANDROID_KEYSTORE
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY
            )
                .setDigests(KeyProperties.DIGEST_SHA256)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "whatsavail.local-identifiers.v1"
        const val HMAC_ALGORITHM = "HmacSHA256"
    }
}
