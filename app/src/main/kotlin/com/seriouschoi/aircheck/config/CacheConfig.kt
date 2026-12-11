package com.seriouschoi.aircheck.config

import com.github.benmanes.caffeine.cache.Caffeine
import org.springframework.cache.CacheManager
import org.springframework.cache.caffeine.CaffeineCacheManager
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.util.concurrent.TimeUnit

@Configuration
class CacheConfig {

    @Bean
    fun cacheManager(): CacheManager {
        return object : CaffeineCacheManager() {
            override fun createNativeCaffeineCache(name: String): com.github.benmanes.caffeine.cache.Cache<Any, Any> {
                // 날씨/대기질: 1시간. 측정소 목록은 Redis로 옮겼다. (#185)
                return Caffeine.newBuilder()
                    .expireAfterWrite(60, TimeUnit.MINUTES)
                    .maximumSize(1000)
                    .build()
            }
        }
    }
}
