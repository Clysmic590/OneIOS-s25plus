package com.fahadali.oneos.core.model

import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/** An owner-signed, device-bound tester approval. The private key never ships in the APK. */
object OneiosApprovalToken {
    private const val VERSION = "oneios-approval-v1"
    private const val ACCESS_VERSION = "oneios-access-v1"
    private const val PUBLIC_KEY = "MCowBQYDK2VwAyEA2zTtb+7B/rfjgh2TatZ33Me+QZvKiV9ynGtWuz2SVpc="
    private val CODE = Regex("[0-9a-f]{64}")

    fun approvedCode(text: String, requestCode: String): String? = runCatching {
        if (!CODE.matches(requestCode)) return null
        val lines = text.trimEnd('\n').split('\n')
        val message: String
        val signature: String
        when {
            lines.size == 2 && lines[0] == ACCESS_VERSION -> {
                message = "$ACCESS_VERSION\n"
                signature = lines[1]
            }
            lines.size == 3 && lines[0] == VERSION && lines[1] == requestCode -> {
                message = "$VERSION\n$requestCode\n"
                signature = lines[2]
            }
            else -> return null
        }
        val signatureBytes = Base64.getUrlDecoder().decode(signature)
        if (signatureBytes.size != 64) return null
        val pub = KeyFactory.getInstance("Ed25519").generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(PUBLIC_KEY)))
        val verifier = Signature.getInstance("Ed25519")
        verifier.initVerify(pub)
        verifier.update(message.toByteArray(StandardCharsets.US_ASCII))
        if (verifier.verify(signatureBytes)) requestCode else null
    }.getOrNull()
}
