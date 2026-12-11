package com.seriouschoi.aircheck.util.rediscache

import com.fasterxml.jackson.core.JsonProcessingException
import com.fasterxml.jackson.databind.ObjectMapper
import com.seriouschoi.aircheck.util.logging.errorWithId
import org.slf4j.LoggerFactory
import org.springframework.dao.DataAccessException
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Component
import java.time.Duration

/**
 * 외부 API(기상청, 에어코리아) 원본을 Redis에 JSON으로 캐시한다. (#180, #185)
 *
 * - 캐시에 있으면 그 값을, 없으면 [getOrLoad]의 loader를 불러 저장한 뒤 돌려준다.
 * - loader가 예외를 던지면 저장하지 않고 그대로 던진다. 실패는 캐시하지 않는다.
 * - Redis 장애(연결 실패, 타임아웃)나 JSON 변환 실패는 서비스를 멈추지 않는다.
 *   에러 로그를 남기고 loader 결과를 그대로 쓴다. 캐시는 성능용 부품이라 없어도 동작해야 한다.
 */
@Component
class RedisJsonCache(
    private val redis: StringRedisTemplate,
    private val objectMapper: ObjectMapper
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun <T : Any> getOrLoad(key: String, type: Class<T>, ttl: Duration, loader: () -> T): T {
        read(key, type)?.let { return it }
        val value = loader()
        write(key, value, ttl)
        return value
    }

    private fun <T : Any> read(key: String, type: Class<T>): T? =
        try {
            redis.opsForValue().get(key)?.let { objectMapper.readValue(it, type) }
        } catch (e: DataAccessException) {
            log.errorWithId("Redis 캐시 조회 실패, 원본 API를 직접 조회한다 (key=$key)", e)
            null
        } catch (e: JsonProcessingException) {
            // 모델이 바뀌어 예전 JSON을 읽지 못하는 경우. 새로 받아 덮어쓴다.
            log.errorWithId("Redis 캐시 값 변환 실패, 원본 API를 직접 조회한다 (key=$key)", e)
            null
        }

    private fun write(key: String, value: Any, ttl: Duration) {
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(value), ttl)
        } catch (e: DataAccessException) {
            log.errorWithId("Redis 캐시 저장 실패 (key=$key)", e)
        } catch (e: JsonProcessingException) {
            log.errorWithId("Redis 캐시 값 변환 실패 (key=$key)", e)
        }
    }
}
