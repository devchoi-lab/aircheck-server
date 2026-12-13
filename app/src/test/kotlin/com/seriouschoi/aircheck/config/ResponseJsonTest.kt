package com.seriouschoi.aircheck.config

import com.fasterxml.jackson.databind.ObjectMapper
import com.seriouschoi.aircheck.core.domain.model.AirQuality
import com.seriouschoi.aircheck.core.domain.model.DailyForecast
import com.seriouschoi.aircheck.core.domain.model.PrecipitationType
import com.seriouschoi.aircheck.core.domain.model.SkyCondition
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
            stationName = "중구",
            sidoName = "서울",
            dataTime = Instant.parse("2026-03-20T00:00:00Z"),
            pm10 = 45,
            pm10Station = "중구",
            pm25 = 23,
            pm25Station = "중구"
        )

        val node = objectMapper.readTree(objectMapper.writeValueAsString(response))

        assertEquals("2026-03-20T00:00:00Z", node["dataTime"].asText())
    }

    @Test
    fun `DailyForecast date는 YYYY-MM-DD 문자열이다`() {
        val forecast = DailyForecast(
            date = LocalDate.of(2026, 3, 20),
            minTemp = 1.0,
            maxTemp = 12.0,
            amPrecipProb = 10,
            pmPrecipProb = 20,
            amSky = SkyCondition.CLEAR,
            pmSky = SkyCondition.OVERCAST,
            amPrecipitationType = PrecipitationType.NONE,
            pmPrecipitationType = PrecipitationType.SHOWER,
            isPartial = true
        )

        val node = objectMapper.readTree(objectMapper.writeValueAsString(forecast))

        assertEquals("2026-03-20", node["date"].asText())
        assertEquals(true, node["isPartial"]?.asBoolean())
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
