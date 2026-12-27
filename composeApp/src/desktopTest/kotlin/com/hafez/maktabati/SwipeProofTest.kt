package com.hafez.maktabati

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Drives a real horizontal touch swipe through the reader and proves the page turns.
 * The gesture goes in through the same pointer pipeline a finger uses; nothing here calls
 * the pager or the position writer directly.
 */
@OptIn(ExperimentalTestApi::class)
class SwipeProofTest {

    private fun pageOf(dir: String): Int {
        val f = File(dir, "library.json")
        if (!f.exists()) return -1
        val text = f.readText()
        val m = Regex("\"page\": (\\d+)").find(text) ?: return -1
        return m.groupValues[1].toInt()
    }

    @Test
    fun swipeTurnsThePage() = runDesktopComposeUiTest(width = 411, height = 891) {
        val dir = "/tmp/swipetest"
        File(dir).deleteRecursively()
        File("/tmp/makres3").copyRecursively(File(dir))
        // start the book at page 1 so a forward swipe is one page, and the direction is the
        // reading direction of an Arabic book rather than an accident of a saved position
        val lib = File(dir, "library.json")
        lib.writeText(lib.readText().replace(Regex("\"page\": \\d+"), "\"page\": 0"))
        val platform = DesktopPlatform(dir)

        setContent { App(platform, autoOpen = "book:0") }

        // let the splash finish and the reader open on page 1
        waitUntil(timeoutMillis = 20000) { File(dir, "library.json").length() > 0 }
        repeat(30) { mainClock.advanceTimeBy(100); waitForIdle() }
        val start = pageOf(dir)

        val shots = File("/tmp/swipe-proof").apply { deleteRecursively(); mkdirs() }
        fun shot(name: String) {
            try {
                val img = onRoot().captureToImage().toAwtImage()
                ImageIO.write(img, "png", File(shots, name))
            } catch (t: Throwable) {
                println("capture failed: " + t.message)
            }
        }
        mainClock.autoAdvance = false
        shot("1-before.png")

        // a leftward drag across the middle of the page, the way a thumb moves
        onRoot().performTouchInput {
            // In an Arabic book the next page is to the right, so the thumb drags rightwards.
            // Each step carries real elapsed time, so the pager sees a drag and not an instant jump.
            down(Offset(width * 0.15f, height * 0.5f))
            advanceEventTime(16)
            moveTo(Offset(width * 0.30f, height * 0.5f))
            advanceEventTime(16)
            moveTo(Offset(width * 0.45f, height * 0.5f))
            advanceEventTime(16)
            moveTo(Offset(width * 0.60f, height * 0.5f))
            advanceEventTime(16)
            moveTo(Offset(width * 0.75f, height * 0.5f))
            advanceEventTime(16)
            moveTo(Offset(width * 0.88f, height * 0.5f))
            advanceEventTime(80)
            up()
        }
        // capture the page while it is still sliding, so the proof shows the movement and not
        // only its two endpoints
        repeat(6) { i ->
            mainClock.advanceTimeBy(55)
            shot("2-swipe-" + i + ".png")
        }
        mainClock.autoAdvance = true
        repeat(40) { mainClock.advanceTimeBy(100); waitForIdle() }
        shot("3-after.png")

        val end = pageOf(dir)
        println("SWIPEPROOF start=" + start + " end=" + end)
        assertEquals(start + 1, end, "a horizontal swipe must move exactly one page forward")
    }
}
