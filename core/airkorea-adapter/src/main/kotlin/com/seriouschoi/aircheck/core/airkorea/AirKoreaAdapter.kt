package com.seriouschoi.aircheck.core.airkorea

import com.seriouschoi.aircheck.core.airkorea.cache.AirQualityCache
import com.seriouschoi.aircheck.core.airkorea.station.StationCache
import com.seriouschoi.aircheck.core.airkorea.station.nearestTo
import com.seriouschoi.aircheck.core.domain.exception.AirQualityNotFoundException
import com.seriouschoi.aircheck.core.domain.model.AirQuality
import com.seriouschoi.aircheck.core.domain.port.AirQualityPort
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

// ── Adapter 구현 ───────────────────────────────────────────────────────────

@Component
class AirKoreaAdapter(
    private val stationCache: StationCache,
    private val airQualityCache: AirQualityCache
) : AirQualityPort {

    private val log = LoggerFactory.getLogger(javaClass)

    /**
     * lat, lng를 기반으로, 공기질 정보를 가져온다.
     *
     * 측정소 목록([StationCache])에서 가까운 측정소를 골라,
     * 그 측정소들의 측정값([AirQualityCache])으로 공기질을 만든다.
     */
    override fun getAirQuality(lat: Double, lng: Double): Result<AirQuality> =
        Result.runCatching {
            val nearby = stationCache.load().nearestTo(lat, lng, limit = NEARBY_LIMIT)
            if (nearby.isEmpty()) throw AirQualityNotFoundException(lat, lng, "주변 측정소 없음")
            airQualityCache.fetch(nearby)
                ?: throw AirQualityNotFoundException(lat, lng, "주변 ${nearby.size}개 측정소 모두 PM 데이터 없음")
        }
            .onFailure {
                // 데이터가 없는 것은 장애가 아니므로 에러 로그를 남기지 않는다
                if (it is AirQualityNotFoundException) log.warn(it.message)
                else log.error("대기질 조회 실패 (lat=$lat, lng=$lng)", it)
            }

    private companion object {
        /** 메인 측정소에 값이 없을 때 채우는 데 쓸 주변 측정소 수 (메인 포함) */
        const val NEARBY_LIMIT = 5
    }
}
