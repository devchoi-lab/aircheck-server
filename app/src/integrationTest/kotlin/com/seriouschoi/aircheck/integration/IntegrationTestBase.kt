package com.seriouschoi.aircheck.integration

import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.MariaDBContainer

/**
 * 통합 테스트 공통 부모.
 *
 * 우리 서버(필터~어댑터~캐시~DB)는 진짜로 띄우고, 바깥(기상청/에어코리아)만 가짜 서버로 대체한다.
 * DB는 운영과 같은 MariaDB 11, 캐시는 운영과 같은 Redis 8 컨테이너다. Docker가 필요하다.
 * 모든 통합 테스트가 이 클래스를 상속하면 설정이 같아져, 스프링이 컨텍스트를 한 번만 띄워 재사용한다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class IntegrationTestBase {

    companion object {
        private val mariaDb = MariaDBContainer("mariadb:11").also { it.start() }

        val redis: GenericContainer<*> = GenericContainer("redis:8-alpine")
            .withExposedPorts(6379)
            .also { it.start() }

        @JvmStatic
        @DynamicPropertySource
        fun properties(registry: DynamicPropertyRegistry) {
            // 서버 기동 시 측정소 API를 부르므로, 컨텍스트가 뜨기 전에 측정소 응답을 준비한다.
            FakeExternalApis.stubStations()

            registry.add("spring.datasource.url") { mariaDb.jdbcUrl }
            registry.add("spring.datasource.username") { mariaDb.username }
            registry.add("spring.datasource.password") { mariaDb.password }

            registry.add("spring.data.redis.host") { redis.host }
            registry.add("spring.data.redis.port") { redis.getMappedPort(6379) }

            registry.add("appcheck.enabled") { "false" }
            registry.add("airkorea.api-key") { "test-key" }
            registry.add("kma.api.key") { "test-key" }
            registry.add("kma.api.base-url") { FakeExternalApis.kmaShortUrl }
            registry.add("kma.api.mid-url") { FakeExternalApis.kmaMidUrl }
            registry.add("airkorea.base-url") { FakeExternalApis.airKoreaUrl }
            registry.add("airkorea.station-url") { FakeExternalApis.stationUrl }
        }
    }
}
