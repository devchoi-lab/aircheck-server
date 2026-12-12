package com.seriouschoi.aircheck.integration

import com.seriouschoi.aircheck.core.domain.port.AirQualityPort
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.data.redis.core.StringRedisTemplate

/**
 * 에어코리아 원본 Redis 캐시 통합 테스트. (#185)
 * 컨테이너와 설정은 [IntegrationTestContainers]를 가져다 쓴다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(IntegrationTestContainers::class)
class AirKoreaCacheIntegrationTest(
    @Autowired private val airQualityPort: AirQualityPort,
    @Autowired private val redisTemplate: StringRedisTemplate
) {

    @BeforeEach
    fun setUp() {
        redisTemplate.keys("airkorea:*").takeIf { it.isNotEmpty() }?.let { redisTemplate.delete(it) }
        FakeExternalApis.reset()
        FakeExternalApis.stubAllSuccess()
    }

    @Test
    fun `서로 다른 위치를 조회해도 측정소 목록은 한 번만 받는다`() {
        airQualityPort.getAirQuality(37.5665, 126.9780).getOrThrow() // 서울
        airQualityPort.getAirQuality(35.0980, 129.0320).getOrThrow() // 부산

        assertEquals(1, FakeExternalApis.requestCount("/airkorea/station/getMsrstnList"))
    }

    @Test
    fun `가까운 위치 둘이 같은 측정소를 쓰면 측정값은 한 번만 받는다`() {
        airQualityPort.getAirQuality(37.5665, 126.9780).getOrThrow() // 서울시청
        airQualityPort.getAirQuality(37.5700, 126.9800).getOrThrow() // 근처

        assertEquals(1, FakeExternalApis.requestCount(MEASURE_PATH))
    }

    private companion object {
        const val MEASURE_PATH = "/airkorea/air/getMsrstnAcctoRltmMesureDnsty"
    }
}
