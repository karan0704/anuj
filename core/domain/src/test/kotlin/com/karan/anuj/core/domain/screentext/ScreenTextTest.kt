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

    @Test
    fun `text the app reported is used when it is inside the frame`() {
        val heading = TextLine("Heading", Box(100f, 100f, 400f, 150f))
        val text = ScreenText(fromApp = listOf(heading), fromPicture = listOf(TextLine("Headlng", Box(100f, 105f, 300f, 145f))))

        assertEquals(listOf(heading), text.inside(Box(50f, 50f, 600f, 300f)))
    }

    @Test
    fun `a paragraph the frame cuts through gives only the lines inside, read from the picture`() {
        val paragraph = TextLine("one two three", Box(0f, 100f, 1000f, 400f))
        val lines = listOf(
            TextLine("one", Box(0f, 100f, 300f, 200f)),
            TextLine("two", Box(0f, 200f, 300f, 300f)),
            TextLine("three", Box(0f, 300f, 300f, 400f)),
        )
        val text = ScreenText(fromApp = listOf(paragraph), fromPicture = lines)

        assertEquals(listOf("two"), text.inside(Box(0f, 190f, 400f, 310f)).map { it.text })
    }

    @Test
    fun `text inside an image comes from the picture, in reading order`() {
        val text = ScreenText(
            fromPicture = listOf(TextLine("below", Box(10f, 300f, 200f, 350f)), TextLine("above", Box(10f, 100f, 200f, 150f))),
        )

        assertEquals(listOf("above", "below"), text.inside(screen).map { it.text })
    }

    @Test
    fun `a title is the first line that says something`() {
        assertEquals("Flat 12, Green Park", titleOf("\n  \nFlat 12, Green Park\nPune"))
        assertEquals("", titleOf("  "))
    }
}
