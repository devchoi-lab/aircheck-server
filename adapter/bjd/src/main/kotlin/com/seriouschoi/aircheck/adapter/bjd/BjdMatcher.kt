package com.seriouschoi.aircheck.adapter.bjd

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 위경도 → 법정동(法定洞) 매칭
 *
 * CSV 데이터 출처: 국토교통부_전국 법정동 공공데이터
 * CSV 재생성: ./gradlew :adapter:bjd:generateBjdCsv
 */
object BjdMatcher {

    /**
     * 위경도와 가장 가까운 법정동 반환.
     * latLng가 있는 말단 단위(읍면동) 항목 중 최근접 매칭.
     *
     * 가장 가까운 법정동이 [maxDistanceKm]보다 멀면 null (한국 밖 좌표 등).
     */
    fun match(lat: Double, lng: Double, maxDistanceKm: Double): BjdData? {
        // 후보마다 삼각함수를 쓰지 않도록 cos은 한 번만 계산하고, km 변환은 최근접 한 곳에만 한다.
        val cosLat = cos(Math.toRadians(lat))
        val nearest = points.minByOrNull { scaledSquaredDistance(it.latLng!!, lat, lng, cosLat) }
            ?: return null
        return nearest.takeIf { distanceKm(nearest.latLng!!, lat, lng) <= maxDistanceKm }
    }

    /**
     * 검색어가 들어 있는 읍면동을 찾는다 (#216).
     *
     * 동 이름이 검색어와 같은 것 → 동 이름이 검색어로 시작하는 것 → 전체 이름(시도 시군구 읍면동)
     * 어딘가에 들어 있는 것 순서다. 같은 순위끼리는 CSV 순서(법정동 코드 순)를 지킨다.
     * 그래서 "강남구"로 찾으면 강남구의 동들이 나온다.
     */
    fun search(query: String, limit: Int): List<BjdData> =
        searchEntries
            .mapNotNull { entry -> searchRank(entry, query)?.let { rank -> rank to entry.bjd } }
            .sortedBy { (rank, _) -> rank }
            .take(limit)
            .map { (_, bjd) -> bjd }

    /** 검색 순위. 작을수록 앞. 검색어가 없으면 null */
    private fun searchRank(entry: SearchEntry, query: String): Int? = when {
        entry.dongName == query -> 0
        entry.dongName.startsWith(query) -> 1
        entry.fullName.contains(query) -> 2
        else -> null
    }

    /** 검색 대상과 비교할 이름. 검색마다 이름을 다시 만들지 않도록 한 번만 만든다 */
    private class SearchEntry(val bjd: BjdData, val dongName: String, val fullName: String)

    /**
     * 최근접 비교용 거리의 제곱 (단위: 도).
     *
     * 위도 1도는 어디서나 약 111km로 같지만, 경도 1도는 경도선이 극으로 모이기 때문에
     * 위도가 높을수록 짧아진다 (111km × cos(위도), 서울은 약 88km).
     * 도 단위 차이를 그대로 제곱해 더하면 경도 쪽이 실제보다 길게 계산되므로,
     * 경도 차이에 cos(위도)를 곱해 위도와 같은 척도로 맞춘다 (등장방형 근사).
     * 가까운 점끼리 비교하는 용도의 근사이며, 한도 판정은 [distanceKm]으로 정확히 계산한다.
     */
    private fun scaledSquaredDistance(point: Pair<Double, Double>, lat: Double, lng: Double, cosLat: Double): Double =
        (point.first - lat).pow(2) + ((point.second - lng) * cosLat).pow(2)

    /** 두 위경도 사이의 거리 (km, 하버사인) */
    private fun distanceKm(point: Pair<Double, Double>, lat: Double, lng: Double): Double {
        val dLat = Math.toRadians(lat - point.first)
        val dLng = Math.toRadians(lng - point.second)
        val h = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(point.first)) * cos(Math.toRadians(lat)) * sin(dLng / 2).pow(2)
        return 2 * EARTH_RADIUS_KM * asin(sqrt(h))
    }

    private const val EARTH_RADIUS_KM = 6371.0088

    private const val CSV = "/bjd-lat-lng.csv"

    private val bjdList: List<BjdData> by lazy { loadBjdList() }

    /** 매칭 대상(latLng가 있는 항목). 호출마다 걸러내지 않도록 한 번만 만든다. */
    private val points: List<BjdData> by lazy { bjdList.filter { it.latLng != null } }

    /** 검색 대상. 좌표가 있는 읍면동만 넣는다 (시도·시군구 줄에는 좌표가 없다) */
    private val searchEntries: List<SearchEntry> by lazy {
        points.mapNotNull { bjd ->
            val dong = bjd.dongGroup ?: return@mapNotNull null
            val fullName = listOfNotNull(bjd.doGroup.name, bjd.guGroup?.name, dong.name)
                .joinToString(" ")
            SearchEntry(bjd, dong.name, fullName)
        }
    }

    /** bjd-lat-lng.csv: code, doCode, doName, guCode, guName, dongCode, dongName, lat, lng */
    private fun loadBjdList(): List<BjdData> {
        val stream = BjdMatcher::class.java.getResourceAsStream(CSV)
            ?: error("리소스를 찾을 수 없음: $CSV")
        return stream.bufferedReader().useLines { lines ->
            lines.drop(1)
                .filter { it.isNotBlank() }
                .mapNotNull { line ->
                    val p = line.split(",")
                    if (p.size < 9) return@mapNotNull null
                    val lat = p[7].toDoubleOrNull()
                    val lng = p[8].toDoubleOrNull()
                    BjdData(
                        code = p[0],
                        doGroup = BjdGroup(name = p[2], code = p[1].toLongOrNull() ?: return@mapNotNull null),
                        guGroup = if (p[3].isNotBlank()) BjdGroup(name = p[4], code = p[3].toLongOrNull() ?: return@mapNotNull null) else null,
                        dongGroup = if (p[5].isNotBlank()) BjdGroup(name = p[6], code = p[5].toLongOrNull() ?: return@mapNotNull null) else null,
                        latLng = if (lat != null && lng != null) Pair(lat, lng) else null
                    )
                }
                .toList()
        }
    }
}
