package com.seriouschoi.aircheck.integration

import com.seriouschoi.aircheck.core.domain.model.BjdLocation
import com.seriouschoi.aircheck.core.domain.port.KmaRawWeatherPort
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.data.redis.core.StringRedisTemplate
import org.testcontainers.DockerClientFactory
import org.testcontainers.containers.GenericContainer

/**
 * 기상청 원본 Redis 캐시 통합 테스트. (#180)
 * 컨테이너와 설정은 [IntegrationTestContainers]를 가져다 쓴다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(IntegrationTestContainers::class)
class KmaRawCacheIntegrationTest(
    @Autowired private val kmaRawWeatherPort: KmaRawWeatherPort,
    @Autowired private val redisTemplate: StringRedisTemplate,
    @Autowired private val redis: GenericContainer<*>
) {

    // 서울특별시 중구 (서울시청)
    private val seoul = BjdLocation(name = "테스트동", doCode = 1100000000, sigunguCode = 1114000000, lat = 37.5665, lng = 126.9780)

    @BeforeEach
    fun setUp() {
        redisTemplate.keys("kma:*").takeIf { it.isNotEmpty() }?.let { redisTemplate.delete(it) }
        FakeExternalApis.reset()
        FakeExternalApis.stubAllSuccess()
    }

    @Test
    fun `같은 격자를 두 번 조회하면 기상청 초단기실황은 한 번만 호출된다`() {
        val first = kmaRawWeatherPort.getUltraSrtNcst(seoul).getOrThrow()
        val second = kmaRawWeatherPort.getUltraSrtNcst(seoul).getOrThrow()

        assertEquals(first, second)
        assertEquals(1, FakeExternalApis.requestCount("/kma/short/getUltraSrtNcst"))
    }

    @Test
    fun `단기예보·중기육상·중기기온도 같은 위치를 두 번 조회하면 기상청은 한 번씩만 호출된다`() {
        repeat(2) {
            kmaRawWeatherPort.getVilageFcst(seoul).getOrThrow()
            kmaRawWeatherPort.getMidLandFcst(seoul).getOrThrow()
            kmaRawWeatherPort.getMidTa(seoul).getOrThrow()
        }

        listOf("/kma/short/getVilageFcst", "/kma/mid/getMidLandFcst", "/kma/mid/getMidTa").forEach { path ->
            assertEquals(1, FakeExternalApis.requestCount(path), path)
        }
    }

    @Test
    fun `Redis가 응답하지 않아도 기상청을 직접 호출해 결과를 준다`() {
        val docker = DockerClientFactory.instance().client()
        docker.pauseContainerCmd(redis.containerId).exec()
        try {
            val result = kmaRawWeatherPort.getUltraSrtNcst(seoul)

            assertEquals(FakeResponses.CURRENT_TEMPERATURE, result.getOrThrow().temperature)
            assertEquals(1, FakeExternalApis.requestCount("/kma/short/getUltraSrtNcst"))
        } finally {
            docker.unpauseContainerCmd(redis.containerId).exec()
        }
    }
}
