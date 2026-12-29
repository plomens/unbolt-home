// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.design

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import com.unbolt.home.SuiteContract
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Receives a design pack from Hub's shelf or a file manager and installs it into Home.
 *
 * The contract matches the other three hosts exactly: 16 MB cap, a zip whose `manifest.json` says
 * `schema: ubpack/1`, temp-then-rename into `files/design/active.ubpack`, and `devmode.on` so the
 * pack actually renders. Home then maps what it can honestly support from the tokens — accent and
 * corner scale — rather than pretending to repaint a launcher from web tokens.
 */
class PackImportActivity : Activity() {

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val message = try {
            val packId = importFrom(intent)
            if (packId != null && PackTheme.apply(this)) {
                announcePackApplied(packId)
                "Design pack installed and active."
            } else {
                "That file is not a design pack."
            }
        } catch (e: Exception) {
            Log.w(TAG, "import failed", e)
            "Design pack import failed: ${e.javaClass.simpleName}"
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        try {
            startActivity(
                Intent()
                    .setClassName(this, "com.unbolt.home.UnboltHomeLauncher")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
        } catch (ignored: Throwable) {
        }
        finish()
    }

    private fun importFrom(intent: Intent?): String? {
        if (intent == null || intent.action != Intent.ACTION_VIEW) return null
        val uri: Uri = intent.data ?: return null

        val bytes = contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0L
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > MAX_PACK_BYTES) return null
                out.write(buf, 0, n)
            }
            out.toByteArray()
        } ?: return null

        if (bytes.isEmpty()) return null
        val manifest = manifestOf(bytes) ?: return null
        if (manifest.optString("schema") != "ubpack/1") return null
        // Spec §5.2: a host that is not declared, or is older than the pack's floor, refuses.
        if (!hostsOf(manifest).contains(HOST_ID)) {
            Toast.makeText(this, "This pack is not for Unbolt Home", Toast.LENGTH_LONG).show()
            return null
        }
        val floor = floorsOf(manifest)[HOST_ID].orEmpty()
        val mine = runCatching { packageManager.getPackageInfo(packageName, 0).versionName.orEmpty() }.getOrDefault("")
        if (floor.isNotEmpty()) {
            if (!isValidSemver(floor)) {
                Log.w(TAG, "ignoring malformed minHost: $floor")
            } else if (mine.isNotEmpty() && isValidSemver(mine) && compareVersions(mine, floor) < 0) {
                Toast.makeText(this, "Needs Unbolt Home $floor or newer", Toast.LENGTH_LONG).show()
                return null
            }
        }

        val dir = File(filesDir, "design")
        if (!dir.isDirectory && !dir.mkdirs()) return null

        val tmp = File(dir, "incoming.ubpack.tmp")
        FileOutputStream(tmp).use { out ->
            out.write(bytes)
            out.fd.sync()
        }
        // Spec case 8: no signature is never auto-installed. Invalid/malformed also refused.
        val trust = PackSignature.verify(tmp, PackSignature.loadTrusted(applicationContext))
        if (trust.status == "invalid" || trust.status == "none" || trust.status == "malformed") {
            tmp.delete()
            Log.w(TAG, "refused: ${trust.detail}")
            return null
        }
        val active = File(dir, "active.ubpack")
        if (active.exists() && !active.delete()) return null
        if (!tmp.renameTo(active)) return null

        FileOutputStream(File(dir, "devmode.on")).close()
        return manifest.optString("id", "unknown")
    }

    /** The pack's manifest, or null when the archive has none. Nothing else is trusted. */
    private fun manifestOf(bytes: ByteArray): JSONObject? = runCatching {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: return null
                if (entry.name != "manifest.json") continue
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0L
                while (true) {
                    val n = zis.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > 64 * 1024) return null
                    out.write(buf, 0, n)
                }
                return JSONObject(out.toString("UTF-8"))
            }
            null
        }
    }.getOrNull()

    private fun hostsOf(manifest: JSONObject): Set<String> {
        val array = manifest.optJSONArray("hosts") ?: return emptySet()
        val out = mutableSetOf<String>()
        for (i in 0 until array.length()) {
            when (val value = array.opt(i)) {
                is String -> out += value
                is JSONObject -> value.optString("id").takeIf { it.isNotEmpty() }?.let(out::add)
            }
        }
        return out
    }

    private fun floorsOf(manifest: JSONObject): Map<String, String> {
        val array = manifest.optJSONArray("hosts") ?: return emptyMap()
        val out = mutableMapOf<String, String>()
        for (i in 0 until array.length()) {
            val o = array.optJSONObject(i) ?: continue
            val id = o.optString("id")
            if (id.isNotEmpty()) out[id] = o.optString("minHost")
        }
        return out
    }

    /** True when v is a strict MAJOR.MINOR.PATCH version. */
    private fun isValidSemver(v: String?): Boolean {
        val parts = (v ?: return false).trim().split('.')
        if (parts.size != 3) return false
        return parts.all { it.toIntOrNull() != null }
    }

    /** Numeric MAJOR.MINOR.PATCH comparison; a malformed version sorts below everything. */
    private fun compareVersions(a: String, b: String): Int {
        fun parse(v: String): IntArray? {
            val parts = v.trim().split('.')
            if (parts.size != 3) return null
            val nums = IntArray(3)
            for (i in 0..2) nums[i] = parts[i].toIntOrNull() ?: return null
            return nums
        }
        val x = parse(a) ?: return -1
        val y = parse(b) ?: return 1
        for (i in 0..2) if (x[i] != y[i]) return x[i].compareTo(y[i])
        return 0
    }

    private fun announcePackApplied(packId: String) {
        try {
            val targets = listOf(
                "com.unbolt.dev", "com.unbolt.hub", "com.unbolt.manager",
                "com.polyqon.app", "com.unbolt.home", "com.unbolt.unpaq"
            )
            val eventId = java.util.UUID.randomUUID().toString()
            val ts = System.currentTimeMillis()
            for (pkg in targets) {
                val i = Intent(SuiteContract.Action.PACK_APPLIED).apply {
                    setPackage(pkg)
                    putExtra(SuiteContract.Extra.PACK_ID, packId)
                    putExtra(SuiteContract.Extra.HOST, HOST_ID)
                    putExtra(SuiteContract.Extra.SOURCE, packageName)
                    putExtra(SuiteContract.Extra.EVENT_ID, eventId)
                    putExtra(SuiteContract.Extra.CONTRACT_VERSION, SuiteContract.CONTRACT_VERSION)
                    putExtra(SuiteContract.Extra.TS, ts)
                }
                try { sendBroadcast(i) } catch (_: Throwable) {}
            }
        } catch (_: Throwable) {}
    }

    private companion object {
        const val TAG = "HomePackImport"
        /** This host's id in spec/objects.json — what a pack must declare to reach the launcher. */
        const val HOST_ID = "unbolt-home"
        const val MAX_PACK_BYTES = 16L * 1024 * 1024
    }
}
