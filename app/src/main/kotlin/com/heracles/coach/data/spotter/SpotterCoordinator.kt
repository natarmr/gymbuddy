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
import java.util.UUID
import android.os.SystemClock
import kotlinx.coroutines.withContext

enum class SpotterState {
    IDLE, LISTENING_CONFIG, COUNTDOWN, AWAIT_GO, COUNTING, PAUSED, SET_DONE, WORKOUT_DONE, ERROR,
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
    val sessionRecords: List<SpotterSetRecord> = emptyList(),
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
    private var records = store.readAll()
    private val stt = SarvamSttClient(settings.sarvamApiKey, languageCode = "unknown")
    private val tts = CachedVoiceSpeaker(context, settings) { _, _ -> }
    private val voiceTag: SpeakerId get() = SpeakerId(settings.sarvamVoice)

    /** Speaks via cached Sarvam Bulbul voice with Android TTS fallback. */
    private val speechDispatcher = Dispatchers.IO.limitedParallelism(1)
    private fun say(text: String) { scope.launch(speechDispatcher) { tts.speakText(text, settings.language, voiceTag) } }
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private var capture: VoiceCapture? = null
    private var countingJob: Job? = null
    private var countdownJob: Job? = null

    @Volatile
    private var state = SpotterState.IDLE
    private var config: SpotterConfig? = null
    private var setIndex = 0
    private var currentReps = 0
    private var transcript = ""
    private var statusMessage = ""
    private var micLevel = 0f
    private var countdown = 0
    private var elapsedSec = 0.0
    private var sessionId = ""
    private val setupDialogue = SpotterSetupDialogue()
    private val speechMutex = kotlinx.coroutines.sync.Mutex()
    private var lastSetupPrompt = ""
    private val setClock = com.heracles.coach.data.session.ActiveSetClock { SystemClock.elapsedRealtime() }
    private var pausedFrom = SpotterState.AWAIT_GO
    private var generation = 0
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
        todayRecords = records.filter { it.day == LocalDate.now().toString() },
        sttQueries = stt.queryCount,
        sessionRecords = if (sessionId.isBlank()) emptyList() else records.filter { it.sessionId == sessionId },
    )

    private fun publish() = onUi(snapshot())

    fun start() {
        countingJob?.cancel()
        countdownJob?.cancel()
        generation++
        config = null
        setupDialogue.reset()
        lastSetupPrompt = ""
        sessionId = ""
        currentReps = 0
        setIndex = 0
        statusMessage = "Say your workout, sets, reps and weight."
        state = SpotterState.LISTENING_CONFIG
        attachCapture()
        publish()
    }

    private fun attachCapture() {
        if (capture != null) return
        capture = VoiceCapture(
            onLevel = { level -> scope.launch { micLevel = level; publish() } },
            onSpeechCaptured = { wav -> handleSpeech(wav) },
            acceptSpeech = { !tts.isSpeaking },
            onError = { message -> scope.launch {
                pauseSession()
                if (config == null) state = SpotterState.ERROR
                statusMessage = message
                capture?.stop()
                capture = null
                publish()
            } },
        ).also { it.silenceTimeoutMs = 1000L; it.start() }
    }

    private fun handleSpeech(wav: ByteArray) {
        val requestGeneration = generation
        scope.launch {
            speechMutex.lock()
            try {
                val text = withContext(Dispatchers.IO) { stt.transcribe(wav) }
                if (requestGeneration != generation || capture == null) return@launch
                transcript = text ?: ""
                val command = SpotterCommandParser.parseCommand(transcript, settings.language)
                when (command) {
                    SpotterVoiceCommand.FINISH -> { finishWorkout(); return@launch }
                    SpotterVoiceCommand.PAUSE -> { pauseSession(); return@launch }
                    SpotterVoiceCommand.RESUME -> { resumeSession(); return@launch }
                    SpotterVoiceCommand.NEW -> if (state == SpotterState.WORKOUT_DONE) { start(); return@launch }
                    else -> Unit
                }
                when (state) {
                    SpotterState.LISTENING_CONFIG -> {
                        if (transcript.isBlank()) {
                            statusMessage = "No clear speech came through. Please try again."
                        } else {
                            val draft = setupDialogue.accept(transcript)
                            val parsed = draft.configOrNull()
                            if (parsed != null) {
                                beginWorkout(parsed)
                            } else {
                                val heard = buildList {
                                    draft.exercise?.let { add(it.replace('-', ' ')) }
                                    draft.sets?.let { add("$it sets") }
                                    draft.reps?.let { add("$it reps") }
                                    draft.weightKg?.let { add("$it kg") }
                                }.joinToString(" · ")
                                val prompt = "Please say ${draft.missing.joinToString(" and ")}."
                                statusMessage = (if (heard.isNotBlank()) "Heard: $heard. " else "") + prompt
                                if (lastSetupPrompt != prompt) {
                                    say(prompt)
                                    lastSetupPrompt = prompt
                                }
                            }
                        }
                    }
                    SpotterState.AWAIT_GO, SpotterState.SET_DONE -> if (command == SpotterVoiceCommand.GO) startSetManually()
                    SpotterState.COUNTING -> if (command == SpotterVoiceCommand.STOP) finishSet(true)
                    SpotterState.PAUSED -> when (command) {
                        SpotterVoiceCommand.GO -> resumeSession()
                        SpotterVoiceCommand.STOP -> stopSetManually()
                        else -> Unit
                    }
                    else -> Unit
                }
                publish()
            } finally { speechMutex.unlock() }
        }
    }

    private fun beginWorkout(parsed: SpotterConfig) {
        config = parsed
        setupDialogue.reset()
        sessionId = UUID.randomUUID().toString()
        setIndex = 1
        state = SpotterState.COUNTDOWN
        statusMessage = "${parsed.exercise} · ${parsed.sets} sets × ${parsed.reps} reps" +
            (parsed.weightKg?.let { " · ${it.toInt()} kg" } ?: "")
        runCountdown()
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
        if (state == SpotterState.SET_DONE) {
            setIndex++
            startSet()
        } else if (state == SpotterState.AWAIT_GO) startSet()
    }

    private fun startSet() {
        val cfg = config ?: return
        countingJob?.cancel()
        state = SpotterState.COUNTING
        currentReps = 0
        elapsedSec = 0.0
        statusMessage = "Set $setIndex of ${cfg.sets} — counting to ${cfg.reps}. Say STOP to finish early."
        capture?.silenceTimeoutMs = 400L
        say(SpotterPhrases.go(settings.language))
        publish()
        setClock.reset()
        launchCounting()
    }

    private fun launchCounting() {
        val cfg = config ?: return
        setClock.resume()
        countingJob = scope.launch {
            while (currentReps < cfg.reps) {
                delay(repCadenceMs)
                if (state != SpotterState.COUNTING) return@launch
                currentReps++
                elapsedSec = setClock.elapsedMs() / 1000.0
                say(SpotterPhrases.number(currentReps, settings.language))
                publish()
            }
            delay(repCadenceMs / 2)
            if (state == SpotterState.COUNTING) finishSet(early = false)
        }
    }

    /** Manual STOP fallback. */
    fun stopSetManually() {
        if (state == SpotterState.COUNTING || (state == SpotterState.PAUSED && pausedFrom == SpotterState.COUNTING)) finishSet(early = true)
    }

    private fun finishSet(early: Boolean) {
        val cfg = config ?: return
        if (state != SpotterState.COUNTING && !(state == SpotterState.PAUSED && pausedFrom == SpotterState.COUNTING)) return
        countingJob?.cancel()
        setClock.pause()
        val duration = setClock.elapsedMs() / 1000.0
        val day = LocalDate.now().toString()
        try {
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
                sessionId = sessionId,
            ),
        )
        } catch (_: java.io.IOException) {
            pausedFrom = SpotterState.COUNTING
            state = SpotterState.PAUSED
            statusMessage = "Could not save this set. Free some storage, then tap Finish set to retry."
            publish()
            return
        }
        records = store.readAll()
        elapsedSec = duration
        state = if (setIndex >= cfg.sets) SpotterState.WORKOUT_DONE else SpotterState.SET_DONE
        statusMessage = "Set $setIndex saved — $currentReps timed reps. " +
            if (state == SpotterState.WORKOUT_DONE) "Workout complete. Say new workout to begin again." else "Rest, then say GO for the next set."
        say(if (state == SpotterState.WORKOUT_DONE) {
            SpotterPhrases.workoutDone(settings.language)
        } else {
            SpotterPhrases.setDone(settings.language)
        })
        publish()
    }

    fun pauseSession() {
        if (state !in listOf(SpotterState.COUNTING, SpotterState.COUNTDOWN, SpotterState.AWAIT_GO, SpotterState.SET_DONE)) return
        pausedFrom = if (state == SpotterState.COUNTDOWN) SpotterState.AWAIT_GO else state
        if (state == SpotterState.COUNTING) setClock.pause()
        countingJob?.cancel()
        countdownJob?.cancel()
        state = SpotterState.PAUSED
        tts.stop()
        statusMessage = "Paused. Say RESUME to continue or FINISH WORKOUT to save and end."
        publish()
    }

    fun resumeSession() {
        if (state != SpotterState.PAUSED) return
        state = pausedFrom
        attachCapture()
        statusMessage = "Resumed."
        if (state == SpotterState.COUNTING) launchCounting()
        else statusMessage = "Say GO when ready."
        publish()
    }

    fun finishWorkout() {
        if (config == null || state == SpotterState.WORKOUT_DONE) return
        if (state == SpotterState.COUNTING || (state == SpotterState.PAUSED && pausedFrom == SpotterState.COUNTING)) finishSet(true)
        if (state == SpotterState.PAUSED && statusMessage.startsWith("Could not save")) return
        countingJob?.cancel()
        countdownJob?.cancel()
        state = SpotterState.WORKOUT_DONE
        statusMessage = "Workout ended. ${records.count { it.sessionId == sessionId }} sets saved. Say NEW WORKOUT to start again."
        say(SpotterPhrases.workoutDone(settings.language))
        publish()
    }

    /** Leaving the screen preserves partial reps; only an explicit finish saves a set. */
    fun pause() {
        generation++
        pauseSession()
        capture?.stop()
        capture = null
        tts.stop()
        publish()
    }

    fun resume() {
        if (state != SpotterState.IDLE) attachCapture()
        publish()
    }

    fun stop() = pause()

    fun close() {
        stop()
        tts.close()
        scope.cancel()
    }
}
