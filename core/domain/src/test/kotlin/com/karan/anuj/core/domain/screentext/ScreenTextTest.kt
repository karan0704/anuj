package com.karan.anuj.core.domain.screentext

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenTextTest {

    private val screen = Box(0f, 0f, 1000f, 2000f)

    @Test
    fun `dragging a corner moves only that corner`() {
        val frame = Box(100f, 100f, 500f, 500f)

        assertEquals(Box(100f, 100f, 600f, 650f), frame.dragged(Corner.BOTTOM_RIGHT, 100f, 150f, screen, 50f))
        assertEquals(Box(50f, 80f, 500f, 500f), frame.dragged(Corner.TOP_LEFT, -50f, -20f, screen, 50f))
    }

    @Test
    fun `a corner cannot be dragged past its opposite or off the screen`() {
        val frame = Box(100f, 100f, 500f, 500f)

        assertEquals(Box(100f, 100f, 150f, 150f), frame.dragged(Corner.BOTTOM_RIGHT, -900f, -900f, screen, 50f))
        assertEquals(Box(0f, 0f, 500f, 500f), frame.dragged(Corner.TOP_LEFT, -900f, -900f, screen, 50f))
    }

    @Test
    fun `a moved frame keeps its size and stops at the edge`() {
        val frame = Box(100f, 100f, 500f, 500f)

        assertEquals(Box(600f, 1600f, 1000f, 2000f), frame.moved(900f, 5000f, screen))
    }

    private val picture = listOf(
        TextLine(
            "Green Park",
            Box(0f, 300f, 400f, 350f),
            listOf(TextPart("Green", Box(0f, 300f, 180f, 350f)), TextPart("Park", Box(200f, 300f, 400f, 350f))),
        ),
        TextLine(
            "Flat 12",
            Box(0f, 100f, 300f, 150f),
            listOf(TextPart("Flat", Box(0f, 100f, 150f, 150f)), TextPart("12", Box(170f, 100f, 300f, 150f))),
        ),
    )

    @Test
    fun `words come back in reading order with their line breaks kept`() {
        val words = ScreenText(fromPicture = picture).words(screen)

        assertEquals(listOf("Flat", "12", "Green", "Park"), words.map { it.text })
        assertEquals("Flat 12\nGreen Park", words.joined())
    }

    @Test
    fun `only the words inside the frame are taken, even from the middle of a line`() {
        val words = ScreenText(fromPicture = picture).words(Box(160f, 90f, 420f, 360f))

        assertEquals("12\nPark", words.joined())
    }

    @Test
    fun `the picture is used whenever it was read, and the report of the app when it was not`() {
        val reported = listOf(TextLine("Call mum today", Box(0f, 0f, 140f, 50f)))

        assertEquals("Flat 12\nGreen Park", ScreenText(reported, picture).words(screen).joined())
        assertEquals(listOf("Call", "mum", "today"), ScreenText(reported).words(screen).map { it.text })
    }

    @Test
    fun `a run without word positions shares its width out by word length`() {
        val parts = TextLine("ab cdef", Box(0f, 0f, 70f, 10f)).parts()

        assertEquals(listOf(Box(0f, 0f, 20f, 10f), Box(30f, 0f, 70f, 10f)), parts.map { it.box })
    }

    @Test
    fun `a finger under a line means the nearest word of that line, not of the next`() {
        val words = ScreenText(fromPicture = picture).words(screen)

        assertEquals(1, words.nearestTo(290f, 170f))
        assertEquals(2, words.nearestTo(50f, 320f))
        assertEquals(null, emptyList<TextWord>().nearestTo(0f, 0f))
    }

    @Test
    fun `a title is the first line that says something`() {
        assertEquals("Flat 12, Green Park", titleOf("\n  \nFlat 12, Green Park\nPune"))
        assertEquals("", titleOf("  "))
    }
}
