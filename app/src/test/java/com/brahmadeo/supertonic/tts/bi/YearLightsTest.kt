package com.brahmadeo.supertonic.tts.bi

import com.brahmadeo.supertonic.tts.utils.YearLights
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The year's lamps are counted out of the minutes the app has always kept. */
class YearLightsTest {
    private val ms = mapOf<String, Any>("ms:2026-12-29" to 600_000L, "ms:2026-12-30" to 20_000L, "ms:2026-12-31" to 3_900_000L, "ms:2026-11-02" to 60_000L, "ms:2027-01-01" to 180_000L, "ms:2026-13-01" to 5L, "ms:book.epub" to 7L, "hr:2026-12:9" to 60_000L, "ms:2026-12-05" to 0L)

    @Test fun theLampsOfAYear() {
        val y = YearLights.of(2026, ms, LocalDate.of(2026, 12, 31)); assertEquals(365, y.minutes.size); assertEquals(4, y.lamps); assertEquals(10 + 1 + 65 + 1, y.total)
        assertEquals(3, y.row); assertEquals(LocalDate.of(2026, 12, 31), y.day(y.best)); assertEquals(365, y.today); assertEquals(31, y.month(12).size); assertEquals(listOf(10, 1, 65), y.month(12).takeLast(3)); assertEquals(1, y.month(11)[1]); assertEquals(28, y.month(2).size)
    }

    @Test fun theNewYearBeginsInTheDark() {
        val dark = YearLights.of(2027, ms - "ms:2027-01-01", LocalDate.of(2027, 1, 1)); assertEquals(0, dark.lamps); assertEquals(0, dark.best); assertEquals(0, dark.row); assertEquals(1, dark.today)
        assertEquals(1, YearLights.of(2027, ms, LocalDate.of(2027, 1, 1)).lamps); assertEquals(0, YearLights.of(2026, ms, LocalDate.of(2027, 1, 1)).today); assertTrue(YearLights.of(2028, ms, LocalDate.of(2028, 2, 29)).month(2).size == 29)
    }
}
