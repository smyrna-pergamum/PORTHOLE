package com.davidsakbulut.porthole

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Draws the real app screens to PNG for the website. Runs only when the build
 * passes `-PportholeShots=<dir>`; a normal test run skips it.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xxhdpi")
class StoreScreenshots {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val outDir: String? = System.getProperty("porthole.shots")?.takeIf { it.isNotBlank() }

    @Test
    fun homeAndControlDeck() {
        assumeTrue("screenshots not requested", outDir != null)
        // The animated logo never idles, so drive the clock by hand.
        rule.mainClock.autoAdvance = false
        settle()
        save("home")
        rule.onNodeWithText("Deck").performClick()
        settle()
        save("control-deck")
    }

    private fun settle() {
        repeat(3) {
            rule.mainClock.advanceTimeBy(700)
            rule.mainClock.advanceTimeByFrame()
        }
    }

    private fun save(name: String) {
        val dir = File(requireNotNull(outDir)).apply { mkdirs() }
        rule.runOnUiThread {
            val view = rule.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
