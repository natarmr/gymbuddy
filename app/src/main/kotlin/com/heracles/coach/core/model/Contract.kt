package com.heracles.coach.core.model

/**
 * Immutable data contract for the form-coach HUD.
 *
 * Pure Kotlin: no Android, camera, or MediaPipe dependencies. Validation is
 * eager so malformed pose output never reaches the rep state machine.
 * Ported from Heracles `repcoach/contract.py` with LLM-only fields removed.
 */
object Contract {
    const val LANDMARK_COUNT = 33
    val ALLOWED_SOURCES = setOf("camera", "file", "mock")
    val ALLOWED_CUE_STATES = setOf("idle", "pending", "final")
    val ALLOWED_LATENCY_MODES = setOf("live", "mock", "simulated")
}

/** Single normalized pose landmark. `z` is optional depth relative to hips. */
data class Landmark(
    val x: Float,
    val y: Float,
    val visibility: Float = 1f,
    val z: Float = 0f,
) {
    init {
        require(x in 0f..1f) { "Landmark.x must be in [0, 1], got $x" }
        require(y in 0f..1f) { "Landmark.y must be in [0, 1], got $y" }
        require(visibility in 0f..1f) { "Landmark.visibility must be in [0, 1], got $visibility" }
    }
}

data class SessionInfo(
    val id: String,
    val exercise: String,
    val source: String,
) {
    init {
        require(source in Contract.ALLOWED_SOURCES) {
            "source must be one of ${Contract.ALLOWED_SOURCES}, got $source"
        }
    }
}

/** Derived joint angles in degrees; null means low visibility / no person. */
data class Joints(
    val kneeAngle: Double? = null,
    val hipAngle: Double? = null,
    val torsoLeanDeg: Double? = null,
)

/** Summary of the most recently completed rep. `formScore` is a UI heuristic, not medical advice. */
data class LastRep(
    val index: Int,
    val depthDeg: Double,
    val tempoS: Double,
    val driftDeg: Double?,
    val formScore: Double,
) {
    init {
        require(index >= 1) { "LastRep.index must be >= 1, got $index" }
        require(formScore in 0.0..100.0) { "formScore must be in [0, 100], got $formScore" }
    }
}

/** Local cue state shown in the HUD (speech is handled by VoiceSpeaker). */
data class CueState(
    val text: String = "",
    val state: String = "idle",
    val ageMs: Long = 0L,
) {
    init {
        require(state in Contract.ALLOWED_CUE_STATES) {
            "cue state must be one of ${Contract.ALLOWED_CUE_STATES}, got $state"
        }
    }
}

/** Pipeline timing snapshot; always includes worst-case, not just averages. */
data class LatencyState(
    val mode: String = "mock",
    val poseP95Ms: Double = 0.0,
    val worstPoseMs: Double = 0.0,
    val audioStartMs: Double = 0.0,
    val frameAgeMs: Long = 0L,
) {
    init {
        require(mode in Contract.ALLOWED_LATENCY_MODES) {
            "latency mode must be one of ${Contract.ALLOWED_LATENCY_MODES}, got $mode"
        }
    }
}

/** Top-level state pushed to the HUD each rendered frame. */
data class HudState(
    val t: Double,
    val frameIdx: Long,
    val fps: Double,
    val session: SessionInfo,
    val landmarks: List<Landmark> = emptyList(),
    val joints: Joints = Joints(),
    val rep: RepState = RepState(),
    val cue: CueState = CueState(),
    val latency: LatencyState = LatencyState(),
    val holdS: Double? = null,
    val holdState: String? = null,
) {
    init {
        require(landmarks.isEmpty() || landmarks.size == Contract.LANDMARK_COUNT) {
            "landmarks must have length 0 or ${Contract.LANDMARK_COUNT}, got ${landmarks.size}"
        }
    }
}
