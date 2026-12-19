package com.seriouschoi.aircheck.adapter.airkorea.measure

import com.seriouschoi.aircheck.adapter.airkorea.api.AirKoreaApi
import com.seriouschoi.aircheck.adapter.airkorea.common.kstToInstant
import com.seriouschoi.aircheck.adapter.airkorea.dto.AirKoreaDto
import com.seriouschoi.aircheck.adapter.airkorea.dto.AirKoreaItemDto
import com.seriouschoi.aircheck.adapter.airkorea.dto.toAirMeasurementStatus
import com.seriouschoi.aircheck.adapter.airkorea.station.StationInfo
import com.seriouschoi.aircheck.core.domain.model.air.AirQuality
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
     * 물질마다 값이 있는 가장 가까운 측정소의 농도·등급·상태로 공기질을 만든다. (#211)
     *
     * 주변에도 값이 없는 물질은 농도·등급이 null이다.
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

        val pm10: StationData? = measured.nearestWith { it.pm10Value.toIntOrNull() }
        val pm25: StationData? = measured.nearestWith { it.pm25Value.toIntOrNull() }
        val so2: StationData? = measured.nearestWith { it.so2Value.toDoubleOrNull() }
        val co: StationData? = measured.nearestWith { it.coValue.toDoubleOrNull() }
        val o3: StationData? = measured.nearestWith { it.o3Value.toDoubleOrNull() }
        val no2: StationData? = measured.nearestWith { it.no2Value.toDoubleOrNull() }

        val used: List<StationData> = listOfNotNull(pm10, pm25, so2, co, o3, no2)
        if (used.isEmpty()) return null

        val (nearestStation, nearestInfo) = nearbyStations.first()
        return AirQuality(
            stationName = nearestStation,
            sidoName = nearestInfo.sidoName,
            // 측정소마다 시각이 다를 수 있어, 실제보다 최신으로 보이지 않게 가장 오래된 시각을 쓴다.
            dataTime = used.minOf { it.data.dataTime.kstToInstant() },

            // 앱이 측정소 이름에 null을 받지 못해, 값이 없으면 가장 가까운 측정소 이름을 넣는다.
            pm10 = pm10?.data?.pm10Value?.toIntOrNull(),
            pm10Station = pm10?.station ?: nearestStation,
            pm10Grade = pm10?.data?.pm10Grade1h?.toIntOrNull(),
            pm10Flag = pm10?.data?.pm10Flag.toAirMeasurementStatus(),

            pm25 = pm25?.data?.pm25Value?.toIntOrNull(),
            pm25Station = pm25?.station ?: nearestStation,
            pm25Grade = pm25?.data?.pm25Grade1h?.toIntOrNull(),
            pm25Flag = pm25?.data?.pm25Flag.toAirMeasurementStatus(),

            so2 = so2?.data?.so2Value?.toDoubleOrNull(),
            so2Grade = so2?.data?.so2Grade?.toIntOrNull(),
            so2Flag = so2?.data?.so2Flag.toAirMeasurementStatus(),

            co = co?.data?.coValue?.toDoubleOrNull(),
            coGrade = co?.data?.coGrade?.toIntOrNull(),
            coFlag = co?.data?.coFlag.toAirMeasurementStatus(),

            o3 = o3?.data?.o3Value?.toDoubleOrNull(),
            o3Grade = o3?.data?.o3Grade?.toIntOrNull(),
            o3Flag = o3?.data?.o3Flag.toAirMeasurementStatus(),

            no2 = no2?.data?.no2Value?.toDoubleOrNull(),
            no2Grade = no2?.data?.no2Grade?.toIntOrNull(),
            no2Flag = no2?.data?.no2Flag.toAirMeasurementStatus()
        )
    }

    /** 측정소와 그 측정소의 측정값 */
    private data class StationData(val station: String, val data: AirKoreaItemDto)

    /** [value]가 있는 가장 가까운 측정소. 없으면 null */
    private fun List<Lazy<StationData?>>.nearestWith(
        value: (AirKoreaItemDto) -> Number?
    ): StationData? =
        firstNotNullOfOrNull { measured ->
            measured.value?.takeIf { value(it.data) != null }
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
