package com.karan.anuj.core.domain.screentext

import com.karan.anuj.core.domain.record.RecordStamps
import kotlinx.coroutines.flow.Flow

@JvmInline
value class ClipId(val value: String)

/**
 * The app a piece of text was taken from.
 *
 * @property appName the name the phone shows for it; empty when the phone would not say
 * @property packageName the app's fixed id, kept so the name can be looked up again
 */
data class ClipSource(val appName: String = "", val packageName: String = "")

/** Text taken from the screen, as handed to whatever is done with it next. */
data class TakenText(val text: String, val source: ClipSource)

/**
 * A piece of text taken from another app's screen and kept.
 *
 * @property title what it is listed under; the text's first line until the user gives another
 */
data class ScreenClip(
    val id: ClipId,
    val title: String,
    val text: String,
    val source: ClipSource,
    val stamps: RecordStamps,
)

interface ScreenClipRepository {
    /** Kept clips that are not deleted, newest first. */
    fun observe(): Flow<List<ScreenClip>>

    suspend fun get(id: ClipId): ScreenClip?

    suspend fun save(clip: ScreenClip)
}

/** What can be done with text taken from the screen. One row per kind is stored. */
enum class ClipActionKind { COPY, SEARCH, SAVE, INBOX, SHARE }

/**
 * One button under the selected text, as the user has set it.
 *
 * @property position where it stands among the buttons, lowest first
 * @property address for [ClipActionKind.SEARCH], the web address the text is
 * sent to, with [TEXT_MARK] where the text goes; empty for the others
 */
data class ClipAction(
    val kind: ClipActionKind,
    val enabled: Boolean = true,
    val position: Int,
    val address: String = "",
    val stamps: RecordStamps,
) {
    companion object {
        const val TEXT_MARK = "%s"
        private const val DEFAULT_SEARCH = "https://www.google.com/search?q=$TEXT_MARK"

        /** The buttons a new install starts with: all of them, in the order of [ClipActionKind]. */
        fun defaults(now: Long): List<ClipAction> = ClipActionKind.entries.mapIndexed { index, kind ->
            ClipAction(
                kind = kind,
                position = index,
                address = if (kind == ClipActionKind.SEARCH) DEFAULT_SEARCH else "",
                stamps = RecordStamps.created(now),
            )
        }
    }
}

interface ClipActionRepository {
    /** Every stored button, in no particular order. Empty until the first ones are written. */
    fun observe(): Flow<List<ClipAction>>

    suspend fun getAll(): List<ClipAction>

    suspend fun save(actions: List<ClipAction>)
}
