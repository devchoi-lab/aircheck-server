package com.seriouschoi.aircheck.integration

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.context.annotation.Import
import org.springframework.data.redis.core.StringRedisTemplate

/**
 * GET /api/v1/weather/summary 통합 테스트. (#184)
 * 컨테이너와 설정은 [IntegrationTestContainers]를 가져다 쓴다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(IntegrationTestContainers::class)
class WeatherSummaryApiIntegrationTest(
    @Autowired private val rest: TestRestTemplate,
    @Autowired private val objectMapper: ObjectMapper,
    @Autowired private val redisTemplate: StringRedisTemplate
) {

    @BeforeEach
    fun setUp() {
        // 원본 응답이 Redis에 남으면 앞 테스트의 성공 결과가 실패 테스트를 가린다.
        redisTemplate.keys("*").takeIf { it.isNotEmpty() }?.let { redisTemplate.delete(it) }
        FakeExternalApis.reset()
        FakeExternalApis.stubAllSuccess()
    }

    @Test
    fun `외부 API가 모두 성공하면 current, hourly, daily, airQuality를 돌려준다`() {
        val body = get(SEOUL)

        assertEquals(
            FakeResponses.CURRENT_TEMPERATURE,
            body.path("current").path("temperature").asDouble()
        )
        assertEquals("CLEAR", body.path("current").path("condition").asText())
        assertTrue(body.path("hourly").size() > 0)

        // 앱은 이 둘로 오늘 예보를 찾는다. daily의 첫 날이 today여야 한다 (#215)
        assertEquals("Asia/Seoul", body.path("timeZone").asText())
        assertEquals(body.path("today").asText(), body.path("daily").path(0).path("date").asText())

        val today = body.path("daily").path(0)
        assertEquals(12.0, today.path("minTemperature").asDouble())
        assertEquals(24.0, today.path("maxTemperature").asDouble())

        // 가짜 응답은 초미세먼지·미세먼지·오존이 모두 보통(2) → 더 유독한 초미세먼지
        val worst = body.path("airQuality").path("worst")
        assertEquals(2, worst.path("grade").asInt())
        assertEquals("PM25", worst.path("pollutant").asText())

        val ozone = body.path("airQuality").path("measurements")
            .single { it.path("pollutant").asText() == "O3" }
        assertEquals(0.030, ozone.path("value").asDouble())
        assertEquals(2, ozone.path("grade").asInt())

        assertEquals(0, body.path("errors").size())
    }

    @Test
    fun `대기질만 실패하면 날씨는 그대로 주고 airQuality는 null, errors에 이유를 담는다`() {
        FakeExternalApis.stubAirQualityFailure()

        val body = get(SEOUL)

        assertEquals(
            FakeResponses.CURRENT_TEMPERATURE,
            body.path("current").path("temperature").asDouble()
        )
        assertTrue(body.path("airQuality").isNull)
        assertEquals(1, body.path("errors").size())
        assertEquals("AIR_QUALITY", body.path("errors").path(0).path("target").asText())
    }

    @Test
    fun `서비스 지역 밖 좌표는 404이고 외부 API를 부르지 않는다`() {
        // 도쿄: 가장 가까운 법정동이 50km보다 멀다.
        val response = rest.getForEntity(
            "/api/v1/weather/summary?lat=35.6762&lng=139.6503", String::class.java
        )

        assertEquals(404, response.statusCode.value())
        assertTrue(FakeExternalApis.server.allServeEvents.isEmpty())
    }

    private fun get(query: String): JsonNode {
        val response = rest.getForEntity("/api/v1/weather/summary?$query", String::class.java)
        assertEquals(200, response.statusCode.value())
        return objectMapper.readTree(response.body)
    }

    private companion object {
        const val SEOUL = "lat=37.5665&lng=126.9780"
    }
}
