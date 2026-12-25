package com.heracles.coach.data.pose

import android.content.Context
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

data class PoseModelInfo(
    val filename: String,
    val sha256: String,
    val bytes: Long,
)

/**
 * Verifies the bundled open pose model against `assets/pose/manifest.json`
 * (SHA-256 + size) and stages it in app-private storage for MediaPipe.
 * Vendor binaries are never committed; a missing model returns null so the
 * app can fall back to mock/replay mode without crashing.
 */
object ModelAssetManager {
    private const val ASSET_DIR = "pose"
    private const val MANIFEST = "pose/manifest.json"

    fun readManifest(context: Context): PoseModelInfo? {
        val json = try {
            context.assets.open(MANIFEST).bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            return null
        }
        fun field(name: String): String? =
            Regex("\"$name\"\\s*:\\s*\"([^\"]+)\"").find(json)?.groupValues?.get(1)
        fun longField(name: String): Long? =
            Regex("\"$name\"\\s*:\\s*(\\d+)").find(json)?.groupValues?.get(1)?.toLongOrNull()
        val filename = field("filename") ?: return null
        val sha256 = field("sha256") ?: return null
        val bytes = longField("bytes") ?: return null
        return PoseModelInfo(filename, sha256, bytes)
    }

    /** Copy and verify the model; returns null when absent or checksum mismatch. */
    fun prepareModel(context: Context): Pair<File, PoseModelInfo>? {
        val info = readManifest(context) ?: return null
        val outDir = File(context.filesDir, ASSET_DIR).apply { mkdirs() }
        val target = File(outDir, info.filename)
        val assetPath = "$ASSET_DIR/${info.filename}"
        try {
            if (!target.exists() || target.length() != info.bytes || sha256(target) != info.sha256) {
                context.assets.open(assetPath).use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            }
            if (target.length() != info.bytes || sha256(target) != info.sha256) return null
            return target to info
        } catch (_: Exception) {
            target.delete()
            return null
        }
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(8 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
