package com.seriouschoi.aircheck.scheduler

import org.slf4j.LoggerFactory
import org.springframework.cache.CacheManager
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/**
 * 측정소 목록은 Redis TTL(24시간)로 갱신되므로 여기서 미리 로드·갱신하지 않는다. (#185)
 */
@Component
class CacheRefreshScheduler(
    private val cacheManager: CacheManager
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(fixedRate = 600_000) // 10분
    fun logCacheStats() {
        val airCache = cacheManager.getCache("airquality")
        val weatherCache = cacheManager.getCache("weather")
        log.debug("캐시 상태 - airquality: ${airCache != null}, weather: ${weatherCache != null}")
    }
}
