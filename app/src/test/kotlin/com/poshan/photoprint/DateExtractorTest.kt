package com.poshan.photoprint

import com.poshan.photoprint.core.date.DateExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.poshan.photoprint.core.model.*
import com.poshan.photoprint.core.sorter.ChronologicalSorter
import java.util.Calendar

class DateExtractorTest {

    @Test
    fun testGpsBannerDateAndTimeExtraction() {
        // Typical GPS Map Camera stamp from Jharkhand
        val sampleText = """
            Chandipur, Jonka, Jharkhand 816116, भारत
            Lat 24.079308° Long 87.773035°
            शुक्रवार, 29/10/2026 10:55 AM GMT +05:30
            Note : Captured by GPS Map Camera
        """.trimIndent()

        val millis = DateExtractor.parseDateAndTimeFromText(sampleText)
        assertNotNull("Should extract timestamp from GPS banner", millis)

        val cal = Calendar.getInstance()
        cal.timeInMillis = millis!!

        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.OCTOBER, cal.get(Calendar.MONTH))
        assertEquals(29, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(10, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(55, cal.get(Calendar.MINUTE))
    }

    @Test
    fun testAfternoonPmTimeSorting() {
        val morningText = "29/10/2026 10:15 AM"
        val afternoonText = "29/10/2026 01:30 PM"

        val morningMillis = DateExtractor.parseDateAndTimeFromText(morningText)!!
        val afternoonMillis = DateExtractor.parseDateAndTimeFromText(afternoonText)!!

        assertTrue("Morning photo must precede afternoon photo", morningMillis < afternoonMillis)

        val calAfternoon = Calendar.getInstance()
        calAfternoon.timeInMillis = afternoonMillis
        assertEquals(13, calAfternoon.get(Calendar.HOUR_OF_DAY)) // 1:30 PM = 13:30
        assertEquals(30, calAfternoon.get(Calendar.MINUTE))
    }

    @Test
    fun testHindiDigitsNormalization() {
        val hindiInput = "शुक्रवार, २९/१०/२०२६ १०:५५ AM"
        val normalized = DateExtractor.normalizeHindiDigits(hindiInput)
        assertEquals("शुक्रवार, 29/10/2026 10:55 AM", normalized)

        val millis = DateExtractor.parseDateAndTimeFromText(normalized)
        assertNotNull(millis)
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis!!
        assertEquals(29, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.OCTOBER, cal.get(Calendar.MONTH))
    }

    @Test
    fun testTextualMonthFormat() {
        val text = "Captured on 15 Oct 2026 11:45 AM at Anganwadi Center"
        val millis = DateExtractor.parseDateAndTimeFromText(text)
        assertNotNull(millis)

        val cal = Calendar.getInstance()
        cal.timeInMillis = millis!!
        assertEquals(15, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.OCTOBER, cal.get(Calendar.MONTH))
        assertEquals(11, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, cal.get(Calendar.MINUTE))
    }

    @Test
    fun testUserReportPhotosWatermarkExtraction() {
        // Photo #1 from user's live test
        val photo1Text = """
            Jonka, Jharkhand, India
            Xqhc+jwh, Jonka, Jharkhand 816116, India
            Lat 24.979253° Long 87.772901°
            Monday, 16/03/2026 10:56 AM GMT +05:30
        """.trimIndent()

        val millis1 = DateExtractor.parseDateAndTimeFromText(photo1Text)
        assertNotNull("Photo 1 watermark must be extracted", millis1)
        val cal1 = Calendar.getInstance()
        cal1.timeInMillis = millis1!!
        assertEquals(2026, cal1.get(Calendar.YEAR))
        assertEquals(Calendar.MARCH, cal1.get(Calendar.MONTH))
        assertEquals(16, cal1.get(Calendar.DAY_OF_MONTH))
        assertEquals(10, cal1.get(Calendar.HOUR_OF_DAY))
        assertEquals(56, cal1.get(Calendar.MINUTE))

        // Photo #2 from user's live test
        val photo2Text = """
            Jonka, Jharkhand, India
            Xqhc+jwh, Jonka, Jharkhand 816116, India
            Lat 24.979286° Long 87.772938°
            Saturday, 06/06/2026 09:18 AM GMT +05:30
        """.trimIndent()

        val millis2 = DateExtractor.parseDateAndTimeFromText(photo2Text)
        assertNotNull("Photo 2 watermark must be extracted", millis2)
        val cal2 = Calendar.getInstance()
        cal2.timeInMillis = millis2!!
        assertEquals(2026, cal2.get(Calendar.YEAR))
        assertEquals(Calendar.JUNE, cal2.get(Calendar.MONTH))
        assertEquals(6, cal2.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, cal2.get(Calendar.HOUR_OF_DAY))
        assertEquals(18, cal2.get(Calendar.MINUTE))
    }

    @Test
    fun decemberBannersSortByStampInBothDirections() {
        val photos = listOf("26/12/2026 11:29", "O1／12／2O26 11:29",
            "07/12/202611:01", "15/12/2026 10:52").mapIndexed { index, stamp ->
            PhotoItem(uriString = "$index", dateMillis =
                DateExtractor.parseDateAndTimeFromText("$stamp AM GMT +05:30")!!)
        }
        fun days(order: PhotoSortOrder) = ChronologicalSorter.sort(photos, order).map {
            Calendar.getInstance().apply { timeInMillis = it.dateMillis!! }.get(Calendar.DAY_OF_MONTH)
        }
        assertEquals(listOf(1, 7, 15, 26), days(ReportOptions().sortOrder))
        assertEquals(listOf(26, 15, 7, 1), days(PhotoSortOrder.DESCENDING))
        assertEquals(listOf(26, 1, 7, 15), days(PhotoSortOrder.NONE))
    }

    @Test
    fun fileNameFallbackAndInvalidDates() {
        assertEquals(DateExtractor.parseDateAndTimeFromText("26/12/2026 11:29:00")!!,
            DateExtractor.parseDateFromFileName("IMG_20261226_112900.jpg"))
        assertEquals(null, DateExtractor.parseDateAndTimeFromText("31/02/2026 11:29 AM"))
        assertEquals(null, DateExtractor.parseDateAndTimeFromText("Lat 24.979 Long 87.772 GMT +05:30"))
    }

    @Test fun noisyAndSmallStamps() {
        val expected = DateExtractor.parseDateAndTimeFromText("07/12/2026 11:29 AM")!!
        listOf("O7/l2/2O26 11:29 AM", "०७ दिसंबर २०२६ ११:२९ AM", "07–12–20 26 11 : 29 AM",
            "2026-12-07\n11:29 AM", "Dec 7th, 2026 11:29 AM", "07 12 2026 11:29 AM",
            "07/12/\n2026 11:29 AM", "7 Dec. 2026 11:29 AM").forEach {
            assertEquals(it, expected, DateExtractor.parseDateAndTimeFromText(it))
        }
    }

    @Test fun preferStampedDateAndRejectAmbiguity() {
        assertEquals(DateExtractor.parseDateAndTimeFromText("07/12/2026 11:29 AM")!!,
            DateExtractor.parseDateAndTimeFromText("01/01/2024\nMonday 07/12/2026 11:29 AM GMT +05:30"))
        assertEquals(null, DateExtractor.parseDateAndTimeFromText("12/06/2026\n13/06/2026"))
        assertEquals(null, DateExtractor.parseDateAndTimeFromText("29/02/2025 10:10 AM"))
        assertEquals(DateExtractor.parseDateAndTimeFromText("25/12/2026")!!,
            DateExtractor.parseDateAndTimeFromText("12/25/2026"))
        assertEquals(DateExtractor.parseDateAndTimeFromText("2026-04-03")!!,
            DateExtractor.parseDateAndTimeFromText("03/04/2026"))
    }

    @Test fun shortYearIsNotJoinedToHour() {
        assertEquals(DateExtractor.parseDateAndTimeFromText("01/05/2020 13:40")!!,
            DateExtractor.parseDateAndTimeFromText("01/05/20 01:40Pm"))
        assertEquals(DateExtractor.parseDateAndTimeFromText("07/03/2026 12:00 PM")!!,
            DateExtractor.parseDateAndTimeFromText("07/03/2026 12:00PM GMT+05:30"))
    }
}
