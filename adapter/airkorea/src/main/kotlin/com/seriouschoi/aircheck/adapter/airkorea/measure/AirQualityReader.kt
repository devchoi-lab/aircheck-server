package com.seriouschoi.aircheck.adapter.airkorea.measure

import com.seriouschoi.aircheck.adapter.airkorea.api.AirKoreaApi
import com.seriouschoi.aircheck.adapter.airkorea.common.kstToInstant
import com.seriouschoi.aircheck.adapter.airkorea.dto.AirKoreaDto
import com.seriouschoi.aircheck.adapter.airkorea.dto.AirKoreaItemDto
import com.seriouschoi.aircheck.adapter.airkorea.dto.toAirMeasurementStatus
import com.seriouschoi.aircheck.adapter.airkorea.station.StationInfo
import com.seriouschoi.aircheck.core.domain.model.air.AirQuality
import com.seriouschoi.aircheck.core.domain.model.air.PollutantData
import com.seriouschoi.aircheck.core.domain.port.ApiUsagePort
import com.seriouschoi.aircheck.infra.rediscache.RedisJsonCache
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.time.Duration

/**
 * 측정소별 대기질 조회.
 *
 * 측정소별 에어코리아 응답을 Redis에 캐시한다. (#185)
 * 여러 위치가 같은 측정소를 쓰므로, 위치별 최종 결과보다 측정소별로 캐시하는 게 호출이 더 준다.
 * 측정소 목록·가까운 측정소 찾기는 [com.seriouschoi.aircheck.adapter.airkorea.AirKoreaAdapter]가 맡는다.
 * 실패·빈 응답은 캐시하지 않는다.
 */
@Component
class AirQualityReader(
    @Value("\${airkorea.api-key}") private val apiKey: String,
    private val airKoreaApi: AirKoreaApi,
    private val apiUsagePort: ApiUsagePort?,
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
     * 물질마다 값이 있는 가장 가까운 측정소의 측정값으로 공기질을 만든다. (#211)
     *
     * @param nearbyStations 가까운 순 측정소 목록. 비어 있으면 안 된다.
     * @return 모든 측정소에 어떤 물질의 값도 없으면 null
     */
    fun fetch(nearbyStations: List<Pair<String, StationInfo>>): AirQuality? {
        require(nearbyStations.isNotEmpty()) { "측정소 목록이 비어 있음" }

        // 필요할 때만 조회하고, 한 번 조회한 측정소는 다시 조회하지 않는다.
        val measured: List<Lazy<StationData?>> = nearbyStations.map { (station, _) ->
            lazy { fetchRawData(station)?.let { StationData(station, it) } }
        }

        val airQuality = AirQuality(
            pm10 = measured.nearest(
                value = AirKoreaItemDto::pm10Value,
                grade = AirKoreaItemDto::pm10Grade1h,
                flag = AirKoreaItemDto::pm10Flag
            ),
            pm25 = measured.nearest(
                value = AirKoreaItemDto::pm25Value,
                grade = AirKoreaItemDto::pm25Grade1h,
                flag = AirKoreaItemDto::pm25Flag
            ),
            so2 = measured.nearest(
                value = AirKoreaItemDto::so2Value,
                grade = AirKoreaItemDto::so2Grade,
                flag = AirKoreaItemDto::so2Flag
            ),
            co = measured.nearest(
                value = AirKoreaItemDto::coValue,
                grade = AirKoreaItemDto::coGrade,
                flag = AirKoreaItemDto::coFlag
            ),
            o3 = measured.nearest(
                value = AirKoreaItemDto::o3Value,
                grade = AirKoreaItemDto::o3Grade,
                flag = AirKoreaItemDto::o3Flag
            ),
            no2 = measured.nearest(
                value = AirKoreaItemDto::no2Value,
                grade = AirKoreaItemDto::no2Grade,
                flag = AirKoreaItemDto::no2Flag
            )
        )
        return airQuality.takeIf { it != AirQuality() }
    }

    /** 측정소와 그 측정소의 에어코리아 응답 */
    private data class StationData(val station: String, val item: AirKoreaItemDto)

    /** [value]가 있는 가장 가까운 측정소의 측정값. 없으면 null */
    private fun List<Lazy<StationData?>>.nearest(
        value: (AirKoreaItemDto) -> String,
        grade: (AirKoreaItemDto) -> String,
        flag: (AirKoreaItemDto) -> String?
    ): PollutantData? =
        firstNotNullOfOrNull { measured ->
            measured.value?.let { (station, item) ->
                value(item).toDoubleOrNull()?.let {
                    PollutantData(
                        value = it,
                        station = station,
                        grade = grade(item).toIntOrNull(),
                        status = flag(item).toAirMeasurementStatus(),
                        dataTime = item.dataTime.kstToInstant()
                    )
                }
            }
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
        // 어떤 이유로 실패하든 이 측정소만 건너뛰고 주변 측정소로 채운다 (#240)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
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
        // 실패를 기록하고 그대로 다시 던진다. 예외를 삼키지 않는다 (#240)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            apiUsagePort?.recordFailure(API_TYPE, e.message)
            throw e
        }

        apiUsagePort?.recordSuccess(API_TYPE, System.currentTimeMillis() - startTime)
        return checkNotNull(parsed.response?.body?.items?.firstOrNull()) { "측정값 없음" }
    }
}
