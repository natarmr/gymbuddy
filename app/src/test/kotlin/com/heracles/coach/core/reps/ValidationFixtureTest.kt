package com.heracles.coach.core.reps

import com.heracles.coach.core.exercises.defaultRegistry
import com.heracles.coach.core.feedback.FormRules
import com.heracles.coach.core.model.FormVerdict
import com.heracles.coach.core.model.RepFeatures
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.InputStreamReader

/** Regression: calibrated correct-form video fixtures must count exact reps with zero false Wrongs. */
@Serializable
data class FixtureFrame(
    val frame: Int,
    val timestampMs: Long,
    val confidence: Float,
    val angles: Map<String, Double>,
)

@Serializable
data class ReplayFixture(
    val exercise: String,
    val tracked: String,
    val downDeg: Int,
    val upDeg: Int,
    val expectedReps: Int,
    val frames: List<FixtureFrame>,
)

class ValidationFixtureTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun calibratedCorrectFormVideosCountExactRepsWithZeroFalseWrongs() {
        val names = requireNotNull(javaClass.classLoader?.getResource("fixtures"))
            .let { url -> File(url.toURI()).listFiles { f -> f.name.startsWith("replay_") && f.extension == "json" } }
            ?.map { it.name } ?: emptyList()
        org.junit.Assume.assumeTrue("No replay fixtures yet — run tools/run_video_validation.sh", names.isNotEmpty())

        names.forEach { name ->
            val text = javaClass.classLoader!!.getResourceAsStream("fixtures/$name")!!
                .use { InputStreamReader(it, Charsets.UTF_8).readText() }
            val fixture = json.decodeFromString<ReplayFixture>(text)
            val def = defaultRegistry.select(fixture.exercise)
            assertEquals("$name: definition must be VALIDATED after calibration", "VALIDATED", def.status.wire)

            val phaseMachine = PhaseMachine(definition = def)
            val verdicts = ArrayList<FormVerdict>()
            var now = 0.0
            val dt = 0.1
            fixture.frames.forEach { f ->
                val tracked = f.angles[fixture.tracked] ?: return@forEach
                val lean = f.angles["torso_lean_deg"]
                val assessment = phaseMachine.update(tracked, lean, f.confidence, now, f.angles)
                now += dt
                val event = assessment.repEvent ?: return@forEach
                val features = RepFeatures(
                    exercise = def.name,
                    repIndex = event.repIndex,
                    depthDeg = event.depthDeg.toFloat(),
                    tempoSec = event.tempoS.toFloat(),
                    torsoLeanDeg = (assessment.repPeakLeanDeg ?: lean ?: 0.0).toFloat(),
                    kneeDriftDeg = event.driftDeg?.toFloat(),
                    valid = event.valid,
                    confidence = f.confidence,
                )
                verdicts.add(
                    FormRules.evaluate(
                        features = features,
                        baselineLeanDeg = assessment.leanBaselineDeg,
                        leanConsecutiveFrames = assessment.repMaxLeanConsecutiveFrames,
                        lowConfidenceFrames = assessment.lowConfidenceFrames,
                        definition = def,
                    )
                )
            }
            assertEquals("$name: rep count", fixture.expectedReps, verdicts.size)
            assertTrue("$name: false Wrong on correct-form video: $verdicts", verdicts.all { it is FormVerdict.Correct })
        }
    }
}
