package com.heracles.coach.data.metrics

/**
 * Secret-redacted diagnostic records. Never log frames, raw landmarks, audio
 * bodies, or API keys. Adapted from Heracles `repcoach/metrics.py::redact`.
 */
object Redactor {
    private const val REDACTED = "[REDACTED]"
    private val SECRET_KEY = Regex(
        "(?i)(api[_-]?subscription[_-]?key|api[_-]?key|secret|password|passwd|authorization|" +
            "credential|cookie|access[_-]?key|refresh[_-]?token|auth[_-]?token|" +
            "bearer[_-]?token|session[_-]?key|private[_-]?key|^token$)"
    )
    private val SECRET_VALUES = listOf(
        Regex("\\bsk-[A-Za-z0-9_-]{16,}\\b"),
        Regex("\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\b"),
        Regex("(?i)\\bBearer\\s+[A-Za-z0-9._~+/=-]{12,}\\b"),
    )

    fun redact(value: Any?): Any? = when (value) {
        is Map<*, *> -> value.entries.associate { (key, item) ->
            val safeKey = key.toString()
            if (SECRET_KEY.containsMatchIn(safeKey)) safeKey to REDACTED
            else safeKey to redact(item)
        }
        is Collection<*> -> value.map { redact(it) }
        is String -> SECRET_VALUES.fold(value) { text, pattern -> pattern.replace(text, REDACTED) }
        else -> value
    }
}

/** Diagnostic export snapshot. All fields are safe to share without secrets. */
data class DiagnosticSnapshot(
    val deviceModel: String = "unknown",
    val androidVersion: String = "unknown",
    val delegate: String = "unknown",
    val poseConfig: Map<String, Any> = emptyMap(),
    val poseP95Ms: Double = 0.0,
    val worstPoseMs: Double = 0.0,
    val frameAgeMs: Long = 0L,
    val worstFrameAgeMs: Long = 0L,
    val droppedFrames: Long = 0L,
    val reps: Int = 0,
    val faults: Int = 0,
    val audioStartMs: Double = 0.0,
    val voiceSource: String = "SILENT_HUD",
    val lastCue: String = "",
    val settings: Map<String, Any> = emptyMap(),
)

/** Emits redacted JSONL rep summaries and diagnostic snapshots. */
class DiagnosticLog {
    private val records = ArrayList<Map<String, Any?>>()

    fun logRep(event: Map<String, Any?>) {
        records.add(mapOf("type" to "rep") + event)
    }

    fun logEvent(eventType: String, fields: Map<String, Any?> = emptyMap()) {
        records.add(mapOf("type" to eventType) + fields)
    }

    fun logSnapshot(snapshot: DiagnosticSnapshot) {
        records.add(mapOf("type" to "diagnostic") + snapshot.asMap())
    }

    fun toJsonL(): String = records.joinToString("\n") { toJson(Redactor.redact(it) as Map<*, *>) }

    fun clear() = records.clear()

    companion object {
        private fun DiagnosticSnapshot.asMap(): Map<String, Any?> = mapOf(
            "device_model" to deviceModel,
            "android_version" to androidVersion,
            "delegate" to delegate,
            "pose_config" to poseConfig,
            "pose_p95_ms" to poseP95Ms,
            "worst_pose_ms" to worstPoseMs,
            "frame_age_ms" to frameAgeMs,
            "worst_frame_age_ms" to worstFrameAgeMs,
            "dropped_frames" to droppedFrames,
            "reps" to reps,
            "faults" to faults,
            "audio_start_ms" to audioStartMs,
            "voice_source" to voiceSource,
            "last_cue" to lastCue,
            "settings" to settings,
        )

        /** Small deterministic JSON serializer for flat/nested maps; no runtime JSON dependency. */
        fun toJson(value: Any?): String = when (value) {
            null -> "null"
            is String -> "\"${escape(value)}\""
            is Boolean, is Number -> value.toString()
            is Map<*, *> -> value.entries.joinToString(",", "{", "}") { (k, v) ->
                "\"${escape(k.toString())}\":${toJson(v)}"
            }
            is Iterable<*> -> value.joinToString(",", "[", "]") { toJson(it) }
            else -> "\"${escape(value.toString())}\""
        }

        private fun escape(text: String): String = buildString {
            for (ch in text) {
                when (ch) {
                    '\\' -> append("\\\\")
                    '"' -> append("\\\"")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
                }
            }
        }
    }
}
