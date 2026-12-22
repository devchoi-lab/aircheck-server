package com.seriouschoi.aircheck.config

import com.fasterxml.jackson.databind.ObjectMapper
import com.seriouschoi.aircheck.core.domain.model.air.AirMeasurementStatus
import com.seriouschoi.aircheck.core.domain.model.air.AirQuality
import com.seriouschoi.aircheck.core.domain.model.air.PollutantData
import com.seriouschoi.aircheck.core.domain.model.weather.WeatherSummary
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.SpringBootConfiguration
import org.springframework.boot.test.autoconfigure.json.JsonTest
import org.springframework.context.annotation.Import
import java.time.Instant
import java.time.LocalDate

/**
 * 시각 JSON 형식 테스트.
 * 형식은 [InstantJsonSerializer], [LocalDateJsonSerializer]가 정하고,
 * 같은 형식을 [InstantJsonDeserializer], [LocalDateJsonDeserializer]가 읽는다 (Redis 캐시).
 */
@JsonTest
@Import(
    InstantJsonSerializer::class,
    LocalDateJsonSerializer::class,
    InstantJsonDeserializer::class,
    LocalDateJsonDeserializer::class
)
class ResponseJsonTest(@Autowired private val objectMapper: ObjectMapper) {

    @SpringBootConfiguration
    class TestConfig

    @Test
    fun `AirQuality dataTime은 UTC ISO 8601 문자열이다`() {
        val response = AirQuality(
            pm10 = PollutantData(
                value = 45.0,
                station = "중구",
                grade = 2,
                status = AirMeasurementStatus.NORMAL,
                dataTime = Instant.parse("2026-03-20T00:00:00Z")
            )
        )

        val node = objectMapper.readTree(objectMapper.writeValueAsString(response))

        assertEquals("2026-03-20T00:00:00Z", node["pm10"]["dataTime"].asText())
    }

    @Test
    fun `Daily date는 YYYY-MM-DD 문자열이다`() {
        val day = WeatherSummary.Daily(
            date = LocalDate.of(2026, 3, 20),
            condition = null,
            precipitationProbability = null,
            minTemperature = null,
            maxTemperature = null
        )

        val node = objectMapper.readTree(objectMapper.writeValueAsString(day))

        assertEquals("2026-03-20", node["date"].asText())
    }

    @Test
    fun `쓴 시각 형식을 그대로 다시 읽는다`() {
        val instant = Instant.parse("2026-03-20T00:00:00Z")
        val date = LocalDate.of(2026, 3, 20)

        assertEquals(
            instant,
            objectMapper.readValue(objectMapper.writeValueAsString(instant), Instant::class.java)
        )
        assertEquals(
            date,
            objectMapper.readValue(objectMapper.writeValueAsString(date), LocalDate::class.java)
        )
    }
}
