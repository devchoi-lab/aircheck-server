package com.seriouschoi.aircheck.core.airkorea.cache

import com.seriouschoi.aircheck.core.airkorea.api.AirKoreaApi
import com.seriouschoi.aircheck.core.airkorea.common.kstToInstant
import com.seriouschoi.aircheck.core.airkorea.dto.AirKoreaDto
import com.seriouschoi.aircheck.core.airkorea.dto.AirKoreaItemDto
import com.seriouschoi.aircheck.core.airkorea.dto.toMeasurementFlag
import com.seriouschoi.aircheck.core.airkorea.station.StationCache
import com.seriouschoi.aircheck.core.airkorea.station.nearestTo
import com.seriouschoi.aircheck.core.domain.exception.AirQualityNotFoundException
import com.seriouschoi.aircheck.core.domain.model.AirQuality
import com.seriouschoi.aircheck.core.domain.port.ApiUsagePort
import com.seriouschoi.aircheck.util.rediscache.RedisJsonCache
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.time.Duration

/**
 * 대기질 조회와 캐시.
 *
 * 측정소별 에어코리아 응답을 Redis에 캐시한다. (#185)
 * 여러 위치가 같은 측정소를 쓰므로, 위치별 최종 결과보다 측정소별로 캐시하는 게 호출이 더 준다.
 * 가까운 측정소 찾기와 주변 측정소로 채우기는 매번 계산한다.
 * 실패·빈 응답은 캐시하지 않는다.
 */
@Component
class AirQualityCache(
    @Value("\${airkorea.api-key}") private val apiKey: String,
    private val airKoreaApi: AirKoreaApi,
    private val apiUsagePort: ApiUsagePort?,
    private val stationCache: StationCache,
    private val cache: RedisJsonCache
) {

    private val log = LoggerFactory.getLogger(javaClass)

    private companion object {
        const val API_TYPE = "AIR_KOREA"

        /** 측정값은 매시간 갱신되는데 발표 시각을 미리 알 수 없어 키에 못 넣는다. TTL을 짧게 둬 오래된 값이 남는 시간을 줄인다. */
        val MEASURE_TTL: Duration = Duration.ofMinutes(30)
    }

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    /**
     * lat, lng 기준으로 가까운 측정소의 공기질을 가져온다.
     * 가까운 측정소 정보를 가져와서, 해당 측정소의 공기질 측정 값을 리턴한다.
     */
    fun fetch(lat: Double, lng: Double): AirQuality {
        val nearbyStations = stationCache.load().nearestTo(lat, lng, limit = 5)
        if (nearbyStations.isEmpty()) throw AirQualityNotFoundException(lat, lng, "주변 측정소 없음")
        
        // 메인 측정소 (가장 가까운 곳)
        val (mainStation, mainInfo) = nearbyStations.first()
        val mainData: AirKoreaItemDto? = fetchRawData(mainStation)
        
        // 결과 변수 (기본값: 메인 측정소)
        var pm10: Int? = mainData?.pm10Value?.toIntOrNull()
        var pm10Station: String = mainStation
        var pm25: Int? = mainData?.pm25Value?.toIntOrNull()
        var pm25Station: String = mainStation
        var dataTime = mainData?.dataTime ?: ""
        
        // PM10이 없으면 주변 측정소에서 채우기
        if (pm10 == null) {
            for ((station, _) in nearbyStations.drop(1)) {
                val data = fetchRawData(station)
                val value = data?.pm10Value?.toIntOrNull()
                if (value != null) {
                    pm10 = value
                    pm10Station = station
                    if (dataTime.isEmpty()) dataTime = data.dataTime
                    log.debug("PM10: {} 측정소에서 가져옴 (값: {})", station, value)
                    break
                }
            }
        }
        
        // PM25가 없으면 주변 측정소에서 채우기
        if (pm25 == null) {
            for ((station, _) in nearbyStations.drop(1)) {
                val data = fetchRawData(station)
                val value = data?.pm25Value?.toIntOrNull()
                if (value != null) {
                    pm25 = value
                    pm25Station = station
                    if (dataTime.isEmpty()) dataTime = data.dataTime
                    log.debug("PM25: {} 측정소에서 가져옴 (값: {})", station, value)
                    break
                }
            }
        }
        
        // 둘 다 없으면 실패
        if (pm10 == null && pm25 == null) {
            throw AirQualityNotFoundException(lat, lng, "주변 ${nearbyStations.size}개 측정소 모두 PM 데이터 없음")
        }
        
        return AirQuality(
            stationName = mainStation,
            sidoName = mainInfo.sidoName,
            dataTime = dataTime.kstToInstant(),
            // 미세먼지 (값 없으면 주변 측정소에서 채움)
            pm10 = pm10,
            pm10Station = pm10Station,
            pm10GradeAirKorea = mainData?.pm10Grade1h?.toIntOrNull(),
            pm10Flag = mainData?.pm10Flag.toMeasurementFlag(),
            pm25 = pm25,
            pm25Station = pm25Station,
            pm25GradeAirKorea = mainData?.pm25Grade1h?.toIntOrNull(),
            pm25Flag = mainData?.pm25Flag.toMeasurementFlag(),
            // 통합지수 (메인 측정소)
            khaiValue = mainData?.khaiValue?.toIntOrNull(),
            khaiGrade = mainData?.khaiGrade?.toIntOrNull(),
            // 가스류 (메인 측정소)
            so2 = mainData?.so2Value?.toDoubleOrNull(),
            so2GradeAirKorea = mainData?.so2Grade?.toIntOrNull(),
            so2Flag = mainData?.so2Flag.toMeasurementFlag(),
            co = mainData?.coValue?.toDoubleOrNull(),
            coGradeAirKorea = mainData?.coGrade?.toIntOrNull(),
            coFlag = mainData?.coFlag.toMeasurementFlag(),
            o3 = mainData?.o3Value?.toDoubleOrNull(),
            o3GradeAirKorea = mainData?.o3Grade?.toIntOrNull(),
            o3Flag = mainData?.o3Flag.toMeasurementFlag(),
            no2 = mainData?.no2Value?.toDoubleOrNull(),
            no2GradeAirKorea = mainData?.no2Grade?.toIntOrNull(),
            no2Flag = mainData?.no2Flag.toMeasurementFlag()
        )
    }

    /**
     * 측정소의 원시 데이터. 캐시에 없으면 에어코리아를 호출한다.
     * 조회 실패나 빈 응답은 null이다. 이 측정소는 건너뛰고 주변 측정소로 채운다.
     */
    private fun fetchRawData(stationName: String): AirKoreaItemDto? =
        try {
            cache.getOrLoad("airkorea:measure:$stationName", AirKoreaItemDto::class.java, MEASURE_TTL) {
                requestRawData(stationName)
            }
        } catch (e: Exception) {
            log.error("측정소 {} 조회 실패: {}", stationName, e.message)
            null
        }

    /** 에어코리아 측정값 조회. 실패·빈 응답은 예외로 던져 캐시에 남지 않게 한다. */
    private fun requestRawData(stationName: String): AirKoreaItemDto {
        val startTime = System.currentTimeMillis()

        val parsed = try {
            val response = airKoreaApi.getMeasurementData(
                stationName = stationName,
                serviceKey = apiKey,
                dataTerm = "DAILY",
                pageNo = 1,
                numOfRows = 1,
                returnType = "json",
                ver = "1.5"
            )
            json.decodeFromString<AirKoreaDto>(response)
        } catch (e: Exception) {
            apiUsagePort?.recordFailure(API_TYPE, e.message)
            throw e
        }

        apiUsagePort?.recordSuccess(API_TYPE, System.currentTimeMillis() - startTime)
        return checkNotNull(parsed.response?.body?.items?.firstOrNull()) { "측정값 없음" }
    }
}
