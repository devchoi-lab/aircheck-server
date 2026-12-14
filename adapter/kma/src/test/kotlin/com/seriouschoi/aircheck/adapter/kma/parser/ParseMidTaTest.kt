package com.seriouschoi.aircheck.adapter.kma.parser

import com.seriouschoi.aircheck.adapter.kma.dto.MidTaDto
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * parseMidTa 테스트. 기상청 값을 날짜별로 그대로 담고, 값이 없으면 null이어야 한다.
 */
class ParseMidTaTest {

    private val base = LocalDateTime.of(2026, 12, 7, 18, 0)

    @Test
    fun `최저 최고기온을 발표일 + N일 날짜로 담는다`() {
        val result = parseMidTa(MidTaDto(regId = "11B10101", taMin3 = -2, taMax3 = 5, taMin10 = 1, taMax10 = 8), base)

        assertEquals(Instant.parse("2026-12-07T09:00:00Z"), result.baseTime)
        assertEquals("11B10101", result.regId)
        val day3 = result.days.first()
        assertEquals(LocalDate.of(2026, 12, 10), day3.date)
        assertEquals(-2, day3.minTemperature)
        assertEquals(5, day3.maxTemperature)
        val day10 = result.days.last()
        assertEquals(LocalDate.of(2026, 12, 17), day10.date)
        assertEquals(1, day10.minTemperature)
        assertEquals(8, day10.maxTemperature)
    }

    @Test
    fun `값이 없는 날짜도 걸러내지 않고 null로 둔다`() {
        val result = parseMidTa(MidTaDto(regId = "11B10101"), base)

        assertEquals(8, result.days.size)
        assertNull(result.days.first().minTemperature)
        assertNull(result.days.first().maxTemperature)
    }
}
