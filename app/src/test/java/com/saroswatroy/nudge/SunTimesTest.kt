package com.saroswatroy.nudge

import com.saroswatroy.nudge.ui.DayPhase
import com.saroswatroy.nudge.ui.SunTimes
import com.saroswatroy.nudge.ui.phaseOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SunTimesTest {
    private val london = ZoneId.of("Europe/London")

    @Test fun londonWinterDaysAreShort() {
        val (rise, set) = SunTimes.today(LocalDate.of(2026, 11, 29), london)
        // Real values are about 07:46 and 15:56.
        assertTrue("sunrise $rise", rise in (7 * 60f + 20)..(8 * 60f + 15))
        assertTrue("sunset $set", set in (15 * 60f + 40)..(16 * 60f + 40))
    }

    @Test fun londonSummerDaysAreLong() {
        val (rise, set) = SunTimes.today(LocalDate.of(2026, 6, 21), london)
        // Real values are about 04:43 and 21:21.
        assertTrue("sunrise $rise", rise in (4 * 60f)..(5 * 60f + 30))
        assertTrue("sunset $set", set in (20 * 60f + 30)..(22 * 60f))
    }

    @Test fun winterAfternoonInLondonIsEvening() {
        val sun = SunTimes.today(LocalDate.of(2026, 11, 29), london)
        assertEquals(DayPhase.Evening, phaseOf(16 * 60, sun))
        assertEquals(DayPhase.Night, phaseOf(19 * 60, sun))
        assertEquals(DayPhase.Day, phaseOf(12 * 60, sun))
        assertEquals(DayPhase.Dawn, phaseOf(8 * 60, sun))
    }
}
