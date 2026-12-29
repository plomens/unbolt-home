// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.design

import org.json.JSONObject
import java.io.File
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.zip.ZipInputStream

/**
 * Pack signatures, as specified in `spec/UBPACK.md` § 6.
 *
 * Integrity and identity are separate questions. Every entry's hash must match what the signer
 * recorded (so an added, removed or edited file is caught), and the signing key must be one this
 * build trusts. Intact but unknown is **unverified**, never **invalid** — and a broken signature
 * is never allowed to install.
 *
 * This is the same algorithm as `tools/ubpack_sign.py`, Manager's `PackSignature.java`,
 * Hub's `PackSignature.java` and Unpaq's `PackArchive`: one payload format, byte for byte.
 */
internal object PackSignature {
    const val ENTRY = "signature.json"
    private const val ALG = "ecdsa-p256-sha256"
    private const val PAYLOAD_HEADER = "ubpack-signature/1"
    private const val KEYS_ASSET = "spec/pack-keys.json"

    /** One of: none, valid, unverified, invalid. */
    data class Result(val status: String, val keyId: String?, val detail: String)

    fun loadTrusted(context: android.content.Context): Map<String, String> = runCatching {
        val doc = JSONObject(context.assets.open(KEYS_ASSET).bufferedReader().use { it.readText() })
        val keys = doc.optJSONObject("keys") ?: return emptyMap()
        val out = LinkedHashMap<String, String>()
        keys.keys().forEach { id -> out[id] = keys.optString(id) }
        out
    }.getOrDefault(emptyMap())

    fun verify(pack: File, trusted: Map<String, String>): Result {
        val entries = LinkedHashMap<String, ByteArray>()
        var signature: String? = null
        runCatching {
            ZipInputStream(pack.inputStream()).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val data = zis.readBytes()
                    if (entry.name == ENTRY) signature = data.toString(Charsets.UTF_8)
                    else entries[entry.name] = data
                }
            }
        }.onFailure { return Result("invalid", null, "cannot read the archive: ${it.javaClass.simpleName}") }
        return verify(entries, signature, trusted)
    }

    fun verify(entries: Map<String, ByteArray>, signatureJson: String?, trusted: Map<String, String>): Result {
        val raw = signatureJson?.takeIf { it.isNotBlank() }
            ?: return Result("none", null, "no signature")
        val doc = runCatching { JSONObject(raw) }
            .getOrElse { return Result("invalid", null, "signature.json is not valid JSON") }
        if (doc.optString("alg") != ALG) return Result("invalid", null, "unsupported alg")
        val keyId = doc.optString("keyId")
        val files = doc.optJSONObject("files") ?: return Result("invalid", null, "missing keyId or files")
        if (keyId.isEmpty()) return Result("invalid", null, "missing keyId or files")

        val claimed = LinkedHashMap<String, String>()
        files.keys().forEach { name -> claimed[name] = files.optString(name) }

        val actual = LinkedHashMap<String, String>()
        entries.forEach { (name, data) -> actual[name] = sha256Hex(data) }

        if (claimed.keys != actual.keys) {
            return Result("invalid", keyId, "archive changed after signing")
        }
        claimed.forEach { (name, hash) ->
            if (actual[name] != hash) return Result("invalid", keyId, "$name does not match its hash")
        }

        val keyB64 = trusted[keyId]
            ?: return Result("unverified", keyId, "signed by $keyId (key not trusted here)")
        return runCatching {
            val key = KeyFactory.getInstance("EC")
                .generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(keyB64)))
            val verifier = Signature.getInstance("SHA256withECDSA")
            verifier.initVerify(key)
            verifier.update(payload(claimed, keyId))
            if (verifier.verify(Base64.getDecoder().decode(doc.optString("sig")))) {
                Result("valid", keyId, "signed by $keyId")
            } else {
                Result("invalid", keyId, "signature does not match the key")
            }
        }.getOrElse { Result("invalid", keyId, "could not verify: ${it.javaClass.simpleName}") }
    }

    /** The exact bytes a signature covers: identical to tools/ubpack_sign.py. */
    fun payload(files: Map<String, String>, keyId: String): ByteArray {
        val lines = mutableListOf(PAYLOAD_HEADER, keyId)
        files.keys.sorted().forEach { name -> lines += "${files[name]}  $name" }
        return (lines.joinToString("\n") + "\n").toByteArray(Charsets.UTF_8)
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
