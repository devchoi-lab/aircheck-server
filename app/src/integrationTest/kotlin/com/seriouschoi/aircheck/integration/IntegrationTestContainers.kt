package com.seriouschoi.aircheck.integration

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.springframework.test.context.DynamicPropertyRegistrar
import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.MariaDBContainer

/**
 * 통합 테스트용 컨테이너와 설정. 테스트 클래스에서 `@Import`로 가져다 쓴다.
 *
 * 우리 서버(필터~어댑터~캐시~DB)는 진짜로 띄우고, 바깥(기상청/에어코리아)만 가짜 서버로 대체한다.
 * DB는 운영과 같은 MariaDB 11, 캐시는 운영과 같은 Redis 8 컨테이너다. Docker가 필요하다.
 * 모든 통합 테스트가 이 설정을 가져오면 스프링이 컨텍스트를 한 번만 띄워 재사용한다.
 */
@TestConfiguration(proxyBeanMethods = false)
class IntegrationTestContainers {

    /** 접속 정보(spring.datasource.*)는 @ServiceConnection이 채운다. */
    @Bean
    @ServiceConnection
    fun mariaDb(): MariaDBContainer<*> = MariaDBContainer("mariadb:11")

    /** 접속 정보(spring.data.redis.*)는 @ServiceConnection이 채운다. */
    @Bean
    @ServiceConnection(name = "redis")
    fun redis(): GenericContainer<*> = GenericContainer("redis:8-alpine").withExposedPorts(6379)

    /** 가짜 외부 API 주소처럼 실행할 때 정해지는 설정. */
    @Bean
    fun fakeExternalApiProperties() = DynamicPropertyRegistrar { registry ->
        // 서버 기동 시 측정소 API를 부르므로, 다른 빈이 뜨기 전에 측정소 응답을 준비한다.
        FakeExternalApis.stubStations()

        registry.add("appcheck.enabled") { "false" }
        registry.add("airkorea.api-key") { "test-key" }
        registry.add("kma.api.key") { "test-key" }
        registry.add("kma.api.base-url") { FakeExternalApis.kmaShortUrl }
        registry.add("kma.api.mid-url") { FakeExternalApis.kmaMidUrl }
        registry.add("airkorea.base-url") { FakeExternalApis.airKoreaUrl }
        registry.add("airkorea.station-url") { FakeExternalApis.stationUrl }
    }
}
