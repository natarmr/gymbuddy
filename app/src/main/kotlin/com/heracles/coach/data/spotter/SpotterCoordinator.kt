package com.heracles.coach.data.spotter

import android.content.Context
import com.heracles.coach.data.settings.AppSettings
import com.heracles.coach.data.voice.CachedVoiceSpeaker
import com.heracles.coach.data.voice.SpeakerId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

enum class SpotterState {
    IDLE, LISTENING_CONFIG, COUNTDOWN, AWAIT_GO, COUNTING, SET_DONE, WORKOUT_DONE, ERROR,
}

data class SpotterSnapshot(
    val state: SpotterState = SpotterState.IDLE,
    val config: SpotterConfig? = null,
    val setIndex: Int = 0,
    val currentReps: Int = 0,
    val countdown: Int = 0,
    val elapsedSec: Double = 0.0,
    val micLevel: Float = 0f,
    val transcript: String = "",
    val statusMessage: String = "",
    val todayRecords: List<SpotterSetRecord> = emptyList(),
    val sttQueries: Int = 0,
)

/** Voice-controlled Spotter state machine: speak workout -> 3s countdown -> GO -> count -> set done. */
class SpotterCoordinator(
    context: Context,
    private val settings: AppSettings,
    private val onUi: (SpotterSnapshot) -> Unit,
) {
    private val appContext = context.applicationContext
    private val store = SpotterStore(File(appContext.filesDir, "spotter"))
    private val stt = SarvamSttClient(settings.sarvamApiKey, languageCode = "unknown")
    private val tts = CachedVoiceSpeaker(context, settings) { _, _ -> }
    private val voiceTag: SpeakerId get() = SpeakerId(settings.sarvamVoice)

    /** Speaks via cached Sarvam Bulbul voice with Android TTS fallback. */
    private fun say(text: String) = tts.speakText(text, settings.language, voiceTag)
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var capture: VoiceCapture? = null
    private var countingJob: Job? = null
    private var countdownJob: Job? = null

    @Volatile
    private var state = SpotterState.IDLE
    private var config: SpotterConfig? = null
    private var setIndex = 0
    private var currentReps = 0
    private var setStartedAtMs = 0L
    private var transcript = ""
    private var statusMessage = ""
    private var micLevel = 0f
    private var countdown = 0
    private var elapsedSec = 0.0
    private val repCadenceMs = 2500L

    fun snapshot(): SpotterSnapshot = SpotterSnapshot(
        state = state,
        config = config,
        setIndex = setIndex,
        currentReps = currentReps,
        countdown = countdown,
        elapsedSec = elapsedSec,
        micLevel = micLevel,
        transcript = transcript,
        statusMessage = statusMessage,
        todayRecords = store.readForDate(LocalDate.now()),
        sttQueries = stt.queryCount,
    )

    private fun publish() = onUi(snapshot())

    fun start() {
        statusMessage = ""
        state = SpotterState.LISTENING_CONFIG
        capture = VoiceCapture(
            onLevel = { level ->
                micLevel = level
                publish()
            },
            onSpeechCaptured = { wav -> handleSpeech(wav) },
            onError = { message ->
                statusMessage = message
                state = SpotterState.ERROR
                publish()
            },
        ).also { it.silenceTimeoutMs = 700L; it.start() }
        publish()
    }

    private fun handleSpeech(wav: ByteArray) {
        val text = stt.transcribe(wav)
        scope.launch {
            transcript = text ?: ""
            when (state) {
                SpotterState.LISTENING_CONFIG -> {
                    val parsed = SpotterCommandParser.parseConfig(transcript)
                    if (parsed != null) {
                        config = parsed
                        setIndex = 1
                        state = SpotterState.COUNTDOWN
                        statusMessage = "${parsed.exercise} · ${parsed.reps} reps × ${parsed.sets} sets"
                        publish()
                        runCountdown()
                    } else {
                        statusMessage = if (transcript.isBlank()) "Didn't hear that — try again." else "Say exercise, reps and sets."
                        publish()
                    }
                }
                SpotterState.AWAIT_GO, SpotterState.COUNTING -> {
                    when (SpotterCommandParser.parseCommand(transcript, settings.language)) {
                        SpotterVoiceCommand.GO -> if (state == SpotterState.AWAIT_GO) startSet()
                        SpotterVoiceCommand.STOP -> if (state == SpotterState.COUNTING) finishSet(early = true)
                        SpotterVoiceCommand.UNKNOWN -> {
                            statusMessage = if (state == SpotterState.AWAIT_GO) "Say GO to start." else "Say STOP to finish this set."
                            publish()
                        }
                    }
                }
                else -> publish()
            }
        }
    }

    private fun runCountdown() {
        countdownJob?.cancel()
        countdownJob = scope.launch {
            for (n in 3 downTo 1) {
                countdown = n
                say(SpotterPhrases.number(n, settings.language))
                publish()
                delay(1000L)
            }
            countdown = 0
            state = SpotterState.AWAIT_GO
            statusMessage = "Say GO to start set 1."
            capture?.silenceTimeoutMs = 400L
            say(SpotterPhrases.sayGo(settings.language))
            publish()
        }
    }

    /** Manual GO fallback (e.g. button or noisy room). */
    fun startSetManually() {
        if (state == SpotterState.AWAIT_GO) startSet()
    }

    private fun startSet() {
        val cfg = config ?: return
        countingJob?.cancel()
        state = SpotterState.COUNTING
        currentReps = 0
        elapsedSec = 0.0
        setStartedAtMs = System.currentTimeMillis()
        statusMessage = "Set $setIndex of ${cfg.sets} — counting to ${cfg.reps}. Say STOP to finish early."
        capture?.silenceTimeoutMs = 400L
        say(SpotterPhrases.go(settings.language))
        publish()
        countingJob = scope.launch {
            for (rep in 1..cfg.reps) {
                delay(repCadenceMs)
                if (state != SpotterState.COUNTING) return@launch
                currentReps = rep
                elapsedSec = (System.currentTimeMillis() - setStartedAtMs) / 1000.0
                say(SpotterPhrases.number(rep, settings.language))
                publish()
            }
            delay(repCadenceMs / 2)
            if (state == SpotterState.COUNTING) finishSet(early = false)
        }
    }

    /** Manual STOP fallback. */
    fun stopSetManually() {
        if (state == SpotterState.COUNTING) finishSet(early = true)
    }

    private fun finishSet(early: Boolean) {
        val cfg = config ?: return
        countingJob?.cancel()
        val duration = (System.currentTimeMillis() - setStartedAtMs) / 1000.0
        val day = LocalDate.now().toString()
        store.append(
            SpotterSetRecord(
                exercise = cfg.exercise,
                setIndex = setIndex,
                totalSets = cfg.sets,
                targetReps = cfg.reps,
                actualReps = currentReps,
                durationSec = duration,
                completedEarly = early,
                weightKg = cfg.weightKg,
                timestampMs = System.currentTimeMillis(),
                day = day,
            ),
        )
        say(SpotterPhrases.setDone(settings.language))
        statusMessage = "Set $setIndex done — $currentReps reps."
        if (setIndex >= cfg.sets) {
            state = SpotterState.WORKOUT_DONE
            say(SpotterPhrases.workoutDone(settings.language))
            capture?.stop()
        } else {
            setIndex++
            state = SpotterState.SET_DONE
            scope.launch {
                delay(1200L)
                if (state == SpotterState.SET_DONE) {
                    state = SpotterState.AWAIT_GO
                    statusMessage = "Say GO for set $setIndex."
                    say(SpotterPhrases.sayGo(settings.language))
                    publish()
                }
            }
        }
        publish()
    }

    /** Pause listening when leaving Spotter, preserving workout/config/set state. */
    fun pause() {
        countingJob?.cancel()
        countdownJob?.cancel()
        capture?.stop()
        capture = null
        tts.stop()
        if (state == SpotterState.COUNTING) {
            state = SpotterState.AWAIT_GO
            currentReps = 0
            statusMessage = "Say GO to restart set $setIndex."
        }
        publish()
    }

    /** Resume listening with the current state after returning to Spotter. */
    fun resume() {
        if (state == SpotterState.IDLE || state == SpotterState.ERROR || state == SpotterState.WORKOUT_DONE) {
            publish()
            return
        }
        if (capture == null) {
            start()
            if (state != SpotterState.LISTENING_CONFIG) {
                state = if (state == SpotterState.COUNTDOWN) SpotterState.AWAIT_GO else state
                capture?.silenceTimeoutMs = 400L
            }
            statusMessage = if (state == SpotterState.AWAIT_GO) "Say GO to start set $setIndex." else statusMessage
            publish()
        }
    }

    fun stop() {
        pause()
    }

    fun close() {
        stop()
        tts.close()
        scope.cancel()
    }
}
