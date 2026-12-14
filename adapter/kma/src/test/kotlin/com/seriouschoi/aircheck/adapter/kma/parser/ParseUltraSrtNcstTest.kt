package com.seriouschoi.aircheck.adapter.kma.parser

import com.seriouschoi.aircheck.core.domain.model.kma.PrecipitationType
import com.seriouschoi.aircheck.adapter.kma.dto.NcstDto
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant

/**
 * parseUltraSrtNcst 테스트. 기상청 항목을 가공 없이 담고, 값이 없으면 null이어야 한다.
 */
class ParseUltraSrtNcstTest {

    private fun item(category: String, value: String) = NcstDto(
        baseDate = "20260320", baseTime = "1300",
        category = category, obsrValue = value, nx = 60, ny = 127
    )

    @Test
    fun `8개 항목과 발표 시각을 그대로 담는다`() {
        val result = parseUltraSrtNcst(
            listOf(
                item("T1H", "20.7"), item("RN1", "0"), item("UUU", "-1.2"), item("VVV", "0.8"),
                item("REH", "49"), item("PTY", "1"), item("VEC", "158"), item("WSD", "1.8")
            )
        )

        assertEquals(Instant.parse("2026-03-20T04:00:00Z"), result.baseTime)
        assertEquals(20.7, result.temperature)
        assertEquals(0.0, result.precipitation1h)
        assertEquals(-1.2, result.windEastWest)
        assertEquals(0.8, result.windNorthSouth)
        assertEquals(49, result.humidity)
        assertEquals(PrecipitationType.RAIN, result.precipitationType)
        assertEquals(158, result.windDirection)
        assertEquals(1.8, result.windSpeed)
    }

    @Test
    fun `없거나 결측이거나 읽을 수 없는 값은 null이다`() {
        val result = parseUltraSrtNcst(listOf(item("T1H", "-999"), item("REH", "abc"), item("WSD", "1.8")))

        assertNull(result.temperature)
        assertNull(result.humidity)
        assertNull(result.precipitationType)
        assertEquals(1.8, result.windSpeed)
    }

    @Test
    fun `항목이 하나도 없으면 예외를 던진다`() {
        assertThrows<IllegalStateException> { parseUltraSrtNcst(emptyList()) }
    }
}
