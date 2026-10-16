package com.karan.anuj.core.domain.task

/** A stretch of a focus session: working, or a break. */
enum class FocusPhase { FOCUS, SHORT_BREAK, LONG_BREAK }

/**
 * How a focus session runs, all of it the user's to change.
 *
 * @property roundsBeforeLongBreak how many focus rounds come before a long break instead of a short one
 * @property breaksStartThemselves a break begins as soon as a focus round ends, without a tap
 * @property focusStartsItself the next focus round begins as soon as a break ends, without a tap
 */
data class FocusSettings(
    val focusMinutes: Int = 25,
    val shortBreakMinutes: Int = 5,
    val longBreakMinutes: Int = 15,
    val roundsBeforeLongBreak: Int = 4,
    val sound: Boolean = true,
    val vibrate: Boolean = true,
    val breaksStartThemselves: Boolean = true,
    val focusStartsItself: Boolean = false,
) {
    fun minutesOf(phase: FocusPhase): Int = when (phase) {
        FocusPhase.FOCUS -> focusMinutes
        FocusPhase.SHORT_BREAK -> shortBreakMinutes
        FocusPhase.LONG_BREAK -> longBreakMinutes
    }.coerceAtLeast(1)

    /** Whether the stretch after [phase] begins by itself. */
    fun nextStartsItself(phase: FocusPhase): Boolean = if (phase == FocusPhase.FOCUS) breaksStartThemselves else focusStartsItself

    companion object {
        const val MOST_MINUTES = 180
        const val MOST_ROUNDS = 12

        /** Stored as one line of numbers and switches: "25,5,15,4,1,1,1,0". */
        fun encode(settings: FocusSettings): String = with(settings) {
            listOf(focusMinutes, shortBreakMinutes, longBreakMinutes, roundsBeforeLongBreak, sound.bit, vibrate.bit, breaksStartThemselves.bit, focusStartsItself.bit)
                .joinToString(",")
        }

        /** Text that cannot be read gives the usual settings. */
        fun decode(text: String?): FocusSettings {
            val n = text.orEmpty().split(",").map { it.trim().toIntOrNull() }
            if (n.size < STORED_PARTS || n.any { it == null }) return FocusSettings()
            return FocusSettings(
                focusMinutes = n[0]!!.coerceIn(1, MOST_MINUTES),
                shortBreakMinutes = n[1]!!.coerceIn(1, MOST_MINUTES),
                longBreakMinutes = n[2]!!.coerceIn(1, MOST_MINUTES),
                roundsBeforeLongBreak = n[3]!!.coerceIn(1, MOST_ROUNDS),
                sound = n[4] == 1,
                vibrate = n[5] == 1,
                breaksStartThemselves = n[6] == 1,
                focusStartsItself = n[7] == 1,
            )
        }

        private const val STORED_PARTS = 8
        private val Boolean.bit: Int get() = if (this) 1 else 0
    }
}

/**
 * The order of a focus session: focus, a short break, focus again, and a
 * long break after every so many focus rounds.
 */
object FocusPlan {
    /**
     * @param roundsDone the focus rounds finished before [ended], counting none for the first
     * @return the phase that follows, and how many focus rounds are then finished
     */
    fun after(ended: FocusPhase, roundsDone: Int, settings: FocusSettings): Pair<FocusPhase, Int> = when (ended) {
        FocusPhase.FOCUS -> {
            val done = roundsDone + 1
            val long = done % settings.roundsBeforeLongBreak.coerceAtLeast(1) == 0
            (if (long) FocusPhase.LONG_BREAK else FocusPhase.SHORT_BREAK) to done
        }
        FocusPhase.SHORT_BREAK, FocusPhase.LONG_BREAK -> FocusPhase.FOCUS to roundsDone
    }
}
