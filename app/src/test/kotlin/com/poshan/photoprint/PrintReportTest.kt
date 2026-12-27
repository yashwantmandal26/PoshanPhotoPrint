package com.poshan.photoprint

import com.poshan.photoprint.core.date.DateExtractor
import com.poshan.photoprint.core.generator.A4PdfGenerator
import com.poshan.photoprint.core.generator.CompressedJpegImage
import com.poshan.photoprint.core.generator.ExportQuality
import com.poshan.photoprint.core.layout.A4LayoutCalculator
import com.poshan.photoprint.core.model.PhotoItem
import com.poshan.photoprint.ui.PoshanUiState
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class PrintReportTest {
    @Test fun modesAndLegacySettings() {
        assertEquals(2, ExportQuality.entries.size)
        assertEquals(ExportQuality.COMPRESSED, PoshanUiState().exportQuality)
        for (old in listOf("LOW", "BALANCED", "KB500", "MB1"))
            assertEquals(ExportQuality.COMPRESSED, ExportQuality.fromSaved(old))
        assertEquals(ExportQuality.ORIGINAL, ExportQuality.fromSaved("HQ_PRINT"))
    }

    @Test fun pagePayloadsPlusActualPdfStructureFitTwoMegabytes() {
        for (n in listOf(1, 2, 4, 6, 12, 30, 100)) {
            val out = ByteArrayOutputStream()
            val payload = ByteArray(A4PdfGenerator.pageBudget(n))
            A4PdfGenerator.writePages(595.28f, 841.89f, n, out) {
                CompressedJpegImage(2480, 3508, payload)
            }
            assertTrue(out.size() <= 2_000_000)
            assertTrue(out.size() >= 1_900_000)
        }
    }

    @Test fun fullAndPartialSheetsHaveUniqueNames() {
        val names = (0..12).map { A4PdfGenerator.pageName("unit", it) }
        assertEquals(13, names.distinct().size)
        assertEquals(names, names.sorted())
        assertTrue(names.last().endsWith("_013.jpg"))
    }

    @Test fun pageTargetsUseAbsolutePositions() {
        val first = A4LayoutCalculator.computeLayout(List(6) { .75f })
        val last = A4LayoutCalculator.computeLayout(listOf(1f, 1f, 1f))
        assertEquals(5, first.photoAt(.75f, .82f, 0))
        assertEquals(8, last.photoAt(.5f, .75f, 6))
        assertEquals(-1, last.photoAt(.1f, .75f, 6))
        assertEquals(-1, first.photoAt(1.01f, .3f, 0))
    }

    @Test fun gridFitsPortraitAndLandscapeWithoutCropping() {
        for (n in 1..8) for (header in listOf(0, 63)) {
            val ratios = List(n) { listOf(.75f, 1.5f, .5625f, 1f)[it % 4] }
            val plan = A4LayoutCalculator.computeLayout(ratios, 595, 842 - header, 20f, 9f)
            plan.cells.forEachIndexed { i, cell ->
                val r = cell.contentBounds
                assertEquals(ratios[i], r.width / r.height, .001f)
                assertTrue(r.left >= 19.99f && r.top >= 19.99f)
                assertTrue(r.right <= 575.01f && r.bottom <= plan.pageHeight - 19.99f)
                if (i == n - 1 && n % 2 == 1) assertEquals(595f, r.left + r.right, .01f)
                if (i >= 2) assertTrue(plan.cells[i - 2].contentBounds.bottom < r.top)
            }
        }
    }

    @Test fun datesOutsideOldWindow() {
        for (year in listOf(1955, 2017, 2036, 2101)) {
            val stamp = DateExtractor.parseDateAndTimeFromText("12/04/$year 11:20 AM")
            assertNotNull(stamp)
            assertTrue(PhotoItem.formatDateOnly(stamp).endsWith(year.toString()))
        }
    }
}
