package com.seriouschoi.aircheck.adapter.kma.parser

import com.seriouschoi.aircheck.core.domain.model.kma.PrecipitationType
import com.seriouschoi.aircheck.core.domain.model.kma.SkyCondition
import com.seriouschoi.aircheck.adapter.kma.dto.FcstDto
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant
import java.util.Locale

/**
 * parseVilageFcst 테스트. 예보 시각별로 묶기만 하고, 기상청 값을 가공하지 않으며, 값이 없으면 null이어야 한다.
 */
class ParseVilageFcstTest {

    private fun row(
        category: String,
        value: String,
        fcstDate: String = "20260320",
        fcstTime: String = "1500"
    ) = FcstDto(
        baseDate = "20260320", baseTime = "1400", category = category,
        fcstDate = fcstDate, fcstTime = fcstTime, fcstValue = value, nx = 60, ny = 127
    )

    @Test
    fun `같은 예보 시각의 행을 묶고 값을 그대로 담는다`() {
        val result = parseVilageFcst(
            listOf(
                row("TMP", "20"), row("SKY", "3"), row("PTY", "1"), row("POP", "60"),
                row("PCP", "1mm 미만"), row("SNO", "적설없음"), row("REH", "55"), row("WSD", "2.5"),
                row("VEC", "180"), row("UUU", "-1.5"), row("VVV", "2.0"), row("WAV", "0.5")
            )
        )

        assertEquals(Instant.parse("2026-03-20T05:00:00Z"), result.baseTime)
        assertEquals(1, result.items.size)
        val item = result.items.single()
        assertEquals(Instant.parse("2026-03-20T06:00:00Z"), item.forecastTime)
        assertEquals(20.0, item.temperature)
        assertEquals(SkyCondition.MOSTLY_CLOUDY, item.sky)
        assertEquals(PrecipitationType.RAIN, item.precipitationType)
        assertEquals(60, item.precipitationProbability)
        assertEquals("1mm 미만", item.precipitation)
        assertEquals("적설없음", item.snowfall)
        assertEquals(55, item.humidity)
        assertEquals(2.5, item.windSpeed)
        assertEquals(180, item.windDirection)
        assertEquals(-1.5, item.windEastWest)
        assertEquals(2.0, item.windNorthSouth)
        assertEquals(0.5, item.waveHeight)
    }

    @Test
    fun `예보 시각 오름차순으로 정렬하고 개수를 자르지 않는다`() {
        val rows = (0 until 60).map { h ->
            val day = 20 + h / 24
            val time = "%02d00".format(Locale.ROOT, h % 24)
            row("TMP", "10", fcstDate = "202603$day", fcstTime = time)
        }.reversed()

        val result = parseVilageFcst(rows)

        assertEquals(60, result.items.size)
        assertEquals(result.items.map { it.forecastTime }.sorted(), result.items.map { it.forecastTime })
    }

    @Test
    fun `없거나 결측이거나 읽을 수 없는 값은 null이다`() {
        val item = parseVilageFcst(listOf(row("TMP", "-999"), row("POP", "abc"), row("WSD", "2.5"))).items.single()

        assertNull(item.temperature)
        assertNull(item.precipitationProbability)
        assertNull(item.sky)
        assertNull(item.precipitation)
        assertEquals(2.5, item.windSpeed)
    }

    @Test
    fun `항목이 하나도 없으면 예외를 던진다`() {
        assertThrows<IllegalStateException> { parseVilageFcst(emptyList()) }
    }
}
