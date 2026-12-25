package com.seriouschoi.aircheck.adapter.airkorea.station

import com.seriouschoi.aircheck.adapter.airkorea.api.StationApi
import com.seriouschoi.aircheck.infra.rediscache.RedisJsonCache
import com.seriouschoi.aircheck.util.geo.LatLng
import com.seriouschoi.aircheck.util.geo.sortedByDistanceTo
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.time.Duration

/**
 * 전국 측정소 목록. Redis에 캐시한다. (#185)
 *
 * 측정소 목록은 거의 변하지 않으므로 24시간 캐시한다. 만료되면 다음 조회 때 다시 받는다.
 * 목록을 받지 못하거나 비어 있으면 예외를 던진다. 실패는 캐시하지 않는다.
 */
@Component
class StationReader(
    @Value("\${airkorea.api-key}") private val apiKey: String,
    private val stationApi: StationApi,
    private val cache: RedisJsonCache
) {
    private val log = LoggerFactory.getLogger(javaClass)

    private val json = Json { ignoreUnknownKeys = true }

    /** 측정소명 → 측정소 정보 */
    fun load(): Map<String, StationInfo> =
        cache.getOrLoad(KEY, StationList::class.java, TTL) { StationList(fetch()) }.stations

    private fun fetch(): Map<String, StationInfo> {
        log.info("측정소 목록 조회 (API 호출)")
        val response = stationApi.getStationList(
            serviceKey = apiKey,
            pageNo = 1,
            numOfRows = 700,
            returnType = "json",
            ver = "1.1"
        )
        val parsed = json.decodeFromString<StationDto>(response)

        val stations = parsed.response?.body?.items.orEmpty().mapNotNull { station ->
            val lng = station.dmX.toDoubleOrNull() ?: return@mapNotNull null
            val lat = station.dmY.toDoubleOrNull() ?: return@mapNotNull null
            val sidoName = station.addr.split(" ").firstOrNull() ?: ""
            station.stationName to StationInfo(lat, lng, sidoName)
        }.toMap()

        check(stations.isNotEmpty()) { "측정소 목록이 비어 있음" }
        log.info("측정소 {}개 조회 완료", stations.size)
        return stations
    }

    private companion object {
        const val KEY = "airkorea:stations"
        val TTL: Duration = Duration.ofHours(24)
    }
}

/** 가까운 측정소 [limit]개를 거리순으로 반환한다. */
fun Map<String, StationInfo>.nearestTo(lat: Double, lng: Double, limit: Int): List<Pair<String, StationInfo>> =
    entries
        .sortedByDistanceTo(LatLng(lat, lng)) { (_, info) -> LatLng(info.lat, info.lng) }
        .take(limit)
        .map { it.key to it.value }

// ── 모델 ───────────────────────────────────────────────────────────────────

data class StationInfo(
    val lat: Double,
    val lng: Double,
    val sidoName: String
)

/** Redis에 JSON으로 저장할 때 쓰는 감싼 타입. Map은 제네릭이라 타입 정보 없이 읽을 수 없다. */
data class StationList(val stations: Map<String, StationInfo>)

@Serializable
data class StationDto(val response: StationBodyDto? = null)

@Serializable
data class StationBodyDto(val body: StationItemsDto? = null)

@Serializable
data class StationItemsDto(val items: List<StationItemDto> = emptyList())

/**
 * 측정소 목록 조회(getMsrstnList) 응답의 측정소 한 건.
 * 출처: 에어코리아 측정소정보 기술문서 v1.2
 *
 * ver=1.1로 호출한다 (StationReader.fetch).
 * 1.1 이전 버전은 dmX와 dmY가 뒤바뀌어 제공되므로, ver을 바꾸면 좌표 해석이 달라진다.
 */
@Serializable
data class StationItemDto(
    /** 측정소명. 대기질 조회의 키로 쓴다. 예: "종로구" */
    val stationName: String = "",
    /** 측정소 주소. 맨 앞 단어를 시도명으로 쓴다. 예: "서울 종로구 종로35가길 19종로5,6가 동 주민센터" */
    val addr: String = "",
    /** 경도 (WGS84)(longitude). ver=1.1 기준. 예: "127.005028" */
    val dmX: String = "",
    /** 위도 (WGS84)(latitude). ver=1.1 기준. 예: "37.572025" */
    val dmY: String = ""
)
