package com.karan.anuj.core.domain.meditate

import com.karan.anuj.core.domain.track.TrackEntry
import com.karan.anuj.core.domain.track.TrackRepository
import com.karan.anuj.core.domain.track.Tracker
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** How practised the user says they are. It sets how long a sitting is and how demanding a breathing exercise is. */
enum class Level { BEGINNER, INTERMEDIATE, ADVANCED }

/**
 * A way of sitting in silence. The timer is the same for all of them; the
 * kind is what the session is remembered as.
 */
/** Where the level the user meditates at is kept, so it is set once and not asked before every session. */
interface MeditationLevelStore {
    val level: Flow<Level>

    suspend fun set(level: Level)
}

enum class SittingKind { BREATH, BODY_SCAN, MANTRA, LOVING_KINDNESS, VIPASSANA, WALKING }

/** How long a sitting is offered at, in minutes; the user can change it before starting. */
fun Level.sittingMinutes(): Int = when (this) {
    Level.BEGINNER -> 5
    Level.INTERMEDIATE -> 10
    Level.ADVANCED -> 20
}

/** What the breath is doing in one step of an exercise. The side is the nostril, for the exercise that alternates them. */
enum class BreathPhase { INHALE, HOLD, EXHALE, INHALE_LEFT, EXHALE_RIGHT, INHALE_RIGHT, EXHALE_LEFT, PUMP, REST }

data class BreathStep(val phase: BreathPhase, val seconds: Int)

/** Where a breathing exercise has got to at one moment. */
data class BreathMoment(
    /** Counted from 1. */
    val round: Int,
    val step: BreathStep,
    /** How many seconds of this step have passed, as a whole number. */
    val secondsIntoStep: Int,
    /** How far through this step, from 0 to 1, for drawing the circle. */
    val shareOfStep: Float,
    /** Which step of the whole exercise this is, counted from 0, so a change of step can be noticed. */
    val stepNumber: Int,
)

/**
 * A breathing exercise laid out in time: the steps of one round, and how
 * many rounds.
 */
data class BreathPlan(val steps: List<BreathStep>, val rounds: Int) {
    private val roundSeconds: Int = steps.sumOf { it.seconds }
    val totalSeconds: Int = roundSeconds * rounds

    /** @return where the exercise is [elapsedSeconds] after starting, or null once it is over */
    fun at(elapsedSeconds: Double): BreathMoment? {
        if (roundSeconds == 0 || elapsedSeconds >= totalSeconds) return null
        val round = (elapsedSeconds / roundSeconds).toInt()
        var intoRound = elapsedSeconds - round * roundSeconds
        steps.forEachIndexed { index, step ->
            if (intoRound < step.seconds) {
                return BreathMoment(round + 1, step, intoRound.toInt(), (intoRound / step.seconds).toFloat(), round * steps.size + index)
            }
            intoRound -= step.seconds
        }
        return null
    }
}

/**
 * A breathing exercise. Each one says for itself what a round is at each
 * level, so a new exercise is a new object here and nothing that runs or
 * draws an exercise changes.
 *
 * @property key the name it is remembered under; never changed once used
 */
sealed class BreathExercise(val key: String) {

    abstract fun plan(level: Level): BreathPlan

    /** A step that lasts no time is left out, so a level without a hold simply has none. */
    protected fun round(vararg steps: Pair<BreathPhase, Int>): List<BreathStep> =
        steps.filter { it.second > 0 }.map { BreathStep(it.first, it.second) }

    /**
     * Alternate-nostril breathing: in through the left, out through the
     * right, in through the right, out through the left. The hold comes in
     * with practice, up to the classic one to four to two.
     */
    data object AnulomVilom : BreathExercise("ANULOM_VILOM") {
        override fun plan(level: Level): BreathPlan {
            val (inhale, hold, exhale, rounds) = when (level) {
                Level.BEGINNER -> listOf(4, 0, 6, 6)
                Level.INTERMEDIATE -> listOf(4, 4, 8, 10)
                Level.ADVANCED -> listOf(4, 16, 8, 12)
            }
            return BreathPlan(
                round(
                    BreathPhase.INHALE_LEFT to inhale, BreathPhase.HOLD to hold, BreathPhase.EXHALE_RIGHT to exhale,
                    BreathPhase.INHALE_RIGHT to inhale, BreathPhase.HOLD to hold, BreathPhase.EXHALE_LEFT to exhale,
                ),
                rounds,
            )
        }
    }

    /** In, hold, out, hold, all the same length. */
    data object Box : BreathExercise("BOX") {
        override fun plan(level: Level): BreathPlan {
            val (side, rounds) = when (level) {
                Level.BEGINNER -> 3 to 6
                Level.INTERMEDIATE -> 4 to 10
                Level.ADVANCED -> 6 to 10
            }
            return BreathPlan(round(BreathPhase.INHALE to side, BreathPhase.HOLD to side, BreathPhase.EXHALE to side, BreathPhase.HOLD to side), rounds)
        }
    }

    /** In for four, hold for seven, out for eight. The counts are the exercise; practice adds rounds. */
    data object FourSevenEight : BreathExercise("FOUR_SEVEN_EIGHT") {
        override fun plan(level: Level): BreathPlan {
            val rounds = when (level) {
                Level.BEGINNER -> 4
                Level.INTERMEDIATE -> 6
                Level.ADVANCED -> 8
            }
            return BreathPlan(round(BreathPhase.INHALE to 4, BreathPhase.HOLD to 7, BreathPhase.EXHALE to 8), rounds)
        }
    }

    /** Quick, sharp breaths out, one a second, then a rest. Practice lengthens the run of breaths. */
    data object Kapalbhati : BreathExercise("KAPALBHATI") {
        override fun plan(level: Level): BreathPlan {
            val strokes = when (level) {
                Level.BEGINNER -> 30
                Level.INTERMEDIATE -> 60
                Level.ADVANCED -> 120
            }
            return BreathPlan(round(BreathPhase.PUMP to strokes, BreathPhase.REST to REST_SECONDS), ROUNDS)
        }

        private const val REST_SECONDS = 30
        private const val ROUNDS = 3
    }

    companion object {
        /** Built on first use: the exercises are objects of this class, so they do not exist yet while it is loading. */
        val all: List<BreathExercise> by lazy { listOf(AnulomVilom, Box, FourSevenEight, Kapalbhati) }
    }
}

/** How many counts of a mantra make one round of a mala. */
const val JAPA_ROUND = 108

/**
 * What the meditation page shows above its buttons.
 *
 * @property streakDays days in a row with at least one session, ending today, or yesterday if today has none yet
 * @property sessions the most recent sessions, newest first
 */
data class MeditationStats(
    val minutesToday: Double = 0.0,
    val sessionsToday: Int = 0,
    val streakDays: Int = 0,
    val sessions: List<TrackEntry> = emptyList(),
)

private const val SESSIONS_SHOWN = 20

/**
 * Sums up [sessions]. A streak is still alive on a day that has no session
 * yet, as long as the day before had one: the day is not over.
 */
fun meditationStats(sessions: List<TrackEntry>, today: LocalDate, zone: ZoneId): MeditationStats {
    fun dayOf(entry: TrackEntry) = Instant.ofEpochMilli(entry.at).atZone(zone).toLocalDate()
    val newestFirst = sessions.sortedByDescending { it.at }
    val days = newestFirst.map(::dayOf).toSet()
    val lastDay = if (today in days) today else today.minusDays(1)
    val streak = generateSequence(lastDay) { it.minusDays(1) }.takeWhile { it in days }.count()
    val ofToday = newestFirst.filter { dayOf(it) == today }
    return MeditationStats(ofToday.sumOf { it.amount ?: 0.0 }, ofToday.size, streak, newestFirst.take(SESSIONS_SHOWN))
}

class ObserveMeditationUseCase @Inject constructor(private val entries: TrackRepository) {
    /**
     * @param fromMillis how far back to look; a streak cannot be longer than this reaches
     * @param untilMillis the instant tomorrow begins
     */
    operator fun invoke(fromMillis: Long, untilMillis: Long, today: LocalDate, zone: ZoneId): Flow<MeditationStats> =
        entries.observeBetween(fromMillis, untilMillis).map { all -> meditationStats(all.filter {
            it.tracker == Tracker.Meditation
        }, today, zone) }
}
