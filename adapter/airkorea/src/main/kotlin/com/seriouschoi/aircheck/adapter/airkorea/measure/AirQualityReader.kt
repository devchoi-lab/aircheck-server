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
     * 가까운 순으로 정렬된 측정소 목록을 받아, 첫 측정소의 공기질을 리턴한다.
     * 첫 측정소에 PM10·PM25가 없으면 다음 측정소의 농도·등급·상태로 채운다.
     *
     * @param nearbyStations 가까운 순 측정소 목록. 비어 있으면 안 된다.
     * @return 모든 측정소에 PM 데이터가 없으면 null
     */
    fun fetch(nearbyStations: List<Pair<String, StationInfo>>): AirQuality? {
        require(nearbyStations.isNotEmpty()) { "측정소 목록이 비어 있음" }

        // 메인 측정소 (가장 가까운 곳)
        val (mainStation, mainInfo) = nearbyStations.first()
        val mainData = fetchRawData(mainStation)

        // 가까운 순 측정값. 주변 측정소는 필요할 때만 조회한다.
        val measured = sequenceOf(mainStation to mainData) +
            nearbyStations.asSequence().drop(1)
                .map { (station, _) -> station to fetchRawData(station) }

        val pm10Source = measured.firstOrNull {
            it.second?.pm10Value?.toIntOrNull() != null
        }
        val pm25Source = measured.firstOrNull {
            it.second?.pm25Value?.toIntOrNull() != null
        }

        // 둘 다 없으면 실패
        if (pm10Source == null && pm25Source == null) return null

        // 농도·등급·상태는 같은 측정소 것이어야 하므로 측정소의 데이터를 통째로 고른다.
        // 값이 있는 측정소가 없으면 메인 측정소를 쓴다.
        val (pm10Station, pm10Data) = pm10Source ?: (mainStation to mainData)
        val (pm25Station, pm25Data) = pm25Source ?: (mainStation to mainData)

        val dataTime = listOfNotNull(mainData, pm10Data, pm25Data)
            .map { it.dataTime }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()

        return AirQuality(
            stationName = mainStation,
            sidoName = mainInfo.sidoName,
            dataTime = dataTime.kstToInstant(),
            // 미세먼지 (메인 측정소에 없으면 주변 측정소)
            pm10 = pm10Data?.pm10Value?.toIntOrNull(),
            pm10Station = pm10Station,
            pm10Grade = pm10Data?.pm10Grade1h?.toIntOrNull(),
            pm10Flag = pm10Data?.pm10Flag.toAirMeasurementStatus(),
            pm25 = pm25Data?.pm25Value?.toIntOrNull(),
            pm25Station = pm25Station,
            pm25Grade = pm25Data?.pm25Grade1h?.toIntOrNull(),
            pm25Flag = pm25Data?.pm25Flag.toAirMeasurementStatus(),
            // 통합지수 (메인 측정소)
            khaiValue = mainData?.khaiValue?.toIntOrNull(),
            khaiGrade = mainData?.khaiGrade?.toIntOrNull(),
            // 가스류 (메인 측정소)
            so2 = mainData?.so2Value?.toDoubleOrNull(),
            so2Grade = mainData?.so2Grade?.toIntOrNull(),
            so2Flag = mainData?.so2Flag.toAirMeasurementStatus(),
            co = mainData?.coValue?.toDoubleOrNull(),
            coGrade = mainData?.coGrade?.toIntOrNull(),
            coFlag = mainData?.coFlag.toAirMeasurementStatus(),
            o3 = mainData?.o3Value?.toDoubleOrNull(),
            o3Grade = mainData?.o3Grade?.toIntOrNull(),
            o3Flag = mainData?.o3Flag.toAirMeasurementStatus(),
            no2 = mainData?.no2Value?.toDoubleOrNull(),
            no2Grade = mainData?.no2Grade?.toIntOrNull(),
            no2Flag = mainData?.no2Flag.toAirMeasurementStatus()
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
