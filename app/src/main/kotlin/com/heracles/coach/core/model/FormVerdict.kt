package com.heracles.coach.core.model

/** Fixed set of short, actionable corrections. No free-form generated text. */
enum class CueId {
    CORRECT,
    WRONG_DEPTH,
    WRONG_FORWARD_LEAN,
    WRONG_KNEE_DRIFT,
    WRONG_TEMPO,
    WRONG_CAMERA,
    NO_PERSON,
}

/** Per-rep summary handed to the deterministic rule engine. */
data class RepFeatures(
    val exercise: String,
    val repIndex: Int,
    val depthDeg: Float,
    val tempoSec: Float,
    val torsoLeanDeg: Float,
    val kneeDriftDeg: Float? = null,
    val valid: Boolean = true,
    val confidence: Float = 1f,
)

/** Local, deterministic verdict. One verdict yields at most one spoken cue. */
sealed interface FormVerdict {
    data object Correct : FormVerdict
    data class Wrong(val cue: CueId) : FormVerdict
    data object LowConfidence : FormVerdict
}
