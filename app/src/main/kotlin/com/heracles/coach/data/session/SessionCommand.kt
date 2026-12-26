package com.heracles.coach.data.session

/** Voice actions shared by coaching workflows; buttons dispatch the same actions. */
enum class SessionCommand { GO, STOP, PAUSE, RESUME, FINISH, NEW, UNKNOWN }

/** Monotonic active time shared by set-based workflows. Pauses never add duration. */
class ActiveSetClock(private val now: () -> Long) {
    private var accumulated = 0L
    private var started: Long? = null
    fun reset() { accumulated = 0L; started = now() }
    fun pause() { started?.let { accumulated += now() - it }; started = null }
    fun resume() { if (started == null) started = now() }
    fun elapsedMs(): Long = accumulated + (started?.let { now() - it } ?: 0L)
}
