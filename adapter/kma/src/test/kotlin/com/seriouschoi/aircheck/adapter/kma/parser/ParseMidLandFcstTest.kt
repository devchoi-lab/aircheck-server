package com.seriouschoi.aircheck.adapter.kma.parser

import com.seriouschoi.aircheck.adapter.kma.dto.MidLandFcstDto
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * parseMidLandFcst 테스트. 기상청 값을 가공하지 않고 담고, 값이 없으면 null이어야 한다.
 */
class ParseMidLandFcstTest {

    private val base = LocalDateTime.of(2026, 12, 7, 18, 0)

    @Test
    fun `3~7일은 오전 오후로, 8~10일은 한 값으로 원문 그대로 담는다`() {
        val result = parseMidLandFcst(
            MidLandFcstDto(
                regId = "11B00000",
                rnSt3Am = 10, rnSt3Pm = 20, wf3Am = "맑음", wf3Pm = "구름많고 비",
                rnSt8 = 30, wf8 = "흐리고 비/눈"
            ),
            base
        )

        assertEquals(Instant.parse("2026-12-07T09:00:00Z"), result.baseTime)
        assertEquals("11B00000", result.regId)
        val day3 = result.days.first()
        assertEquals(LocalDate.of(2026, 12, 10), day3.date)
        assertEquals(10, day3.amPrecipProb)
        assertEquals(20, day3.pmPrecipProb)
        assertEquals("맑음", day3.amWeather)
        assertEquals("구름많고 비", day3.pmWeather)
        assertNull(day3.precipProb)
        assertNull(day3.weather)

        val day8 = result.days[5]
        assertEquals(LocalDate.of(2026, 12, 15), day8.date)
        assertEquals(30, day8.precipProb)
        assertEquals("흐리고 비/눈", day8.weather)
        assertNull(day8.amPrecipProb)
        assertNull(day8.amWeather)
    }

    @Test
    fun `값이 없는 날짜도 걸러내지 않고, 없거나 빈 값은 null이다`() {
        val result = parseMidLandFcst(MidLandFcstDto(regId = "11B00000", wf3Am = "  ", rnSt3Am = null), base)

        assertEquals(8, result.days.size)
        assertEquals(LocalDate.of(2026, 12, 17), result.days.last().date)
        assertNull(result.days.first().amWeather)
        assertNull(result.days.first().amPrecipProb)
    }
}
