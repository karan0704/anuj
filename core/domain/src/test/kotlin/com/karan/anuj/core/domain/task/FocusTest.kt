package com.karan.anuj.core.domain.task

import org.junit.Assert.assertEquals
import org.junit.Test

class FocusTest {

    @Test
    fun `focus is followed by a short break, and every fourth by a long one`() {
        val settings = FocusSettings(roundsBeforeLongBreak = 4)
        assertEquals(FocusPhase.SHORT_BREAK to 1, FocusPlan.after(FocusPhase.FOCUS, 0, settings))
        assertEquals(FocusPhase.FOCUS to 1, FocusPlan.after(FocusPhase.SHORT_BREAK, 1, settings))
        assertEquals(FocusPhase.LONG_BREAK to 4, FocusPlan.after(FocusPhase.FOCUS, 3, settings))
    }

    @Test
    fun `settings are stored as one line and read back, and bad text gives the usual ones`() {
        val mine = FocusSettings(
            50, 10, 30, 2,
            sound = false, vibrate = true, breaksStartThemselves = false, focusStartsItself = true,
            companion = false, companionSound = CompanionSound.NORMAL,
        )
        assertEquals(mine, FocusSettings.decode(FocusSettings.encode(mine)))
        assertEquals(FocusSettings(), FocusSettings.decode("nonsense"))
        assertEquals(FocusSettings(), FocusSettings.decode(null))
    }

    @Test
    fun `a line saved before the companion came still reads, with it shown and rare sounds`() {
        val old = FocusSettings.decode("50,10,30,2,0,1,0,1")
        assertEquals(50, old.focusMinutes)
        assertEquals(true, old.focusStartsItself)
        assertEquals(true, old.companion)
        assertEquals(CompanionSound.RARE, old.companionSound)
    }
}
