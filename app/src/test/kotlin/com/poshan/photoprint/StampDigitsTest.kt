package com.poshan.photoprint

import com.poshan.photoprint.core.date.StampDigits
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StampDigitsTest {
    private fun read(text: String, size: Int): String? {
        val image = BufferedImage(640, 130, BufferedImage.TYPE_INT_RGB)
        val g = image.createGraphics()
        try {
            g.font = Font("SansSerif", Font.PLAIN, size)
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            g.drawString(text, 120, 90)
        } finally {
            g.dispose()
        }
        return StampDigits.read(image.getRGB(0, 0, 640, 130, null, 0, 640), 640, 130)
    }

    @Test fun readsVisibleDatesWithoutGuessingOtherDates() {
        // Logical SansSerif resolves to different installed fonts on different hosts.
        val dates = (12..32).mapNotNull { read("Friday, 18/04/2025 11:05 AM", it) }
        assertTrue(dates.isNotEmpty() && dates.all { it == "18/04/2025" })
        assertNull(read("Lat 24.979444 Long 87.77299", 20))
        assertNull(read("32/13/2025", 20))
        assertNull(read("", 20))
    }
}
