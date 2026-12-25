package com.seriouschoi.aircheck.adapter.bjd

import com.seriouschoi.aircheck.util.geo.LatLng
import com.seriouschoi.aircheck.util.geo.distanceKmTo
import com.seriouschoi.aircheck.util.geo.nearestTo

/**
 * 위경도 → 법정동(法定洞) 매칭과 이름 검색
 *
 * 데이터는 [BjdCsvReader]로 읽는다.
 */
object BjdMatcher {

    /**
     * 위경도와 가장 가까운 법정동 반환.
     * latLng가 있는 말단 단위(읍면동) 항목 중 최근접 매칭.
     *
     * 가장 가까운 법정동이 [maxDistanceKm]보다 멀면 null (한국 밖 좌표 등).
     */
    fun match(lat: Double, lng: Double, maxDistanceKm: Double): BjdData? {
        val target = LatLng(lat, lng)
        val nearest = points.nearestTo(target) { it.latLng } ?: return null
        return nearest.takeIf { it.latLng.distanceKmTo(target) <= maxDistanceKm }?.bjd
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

    private val bjdList: List<BjdData> by lazy { BjdCsvReader.read() }

    /** 좌표가 있는 법정동. 걸러 낸 결과를 타입으로 남겨 !!를 쓰지 않는다 */
    private class Located(val bjd: BjdData, val latLng: LatLng)

    /** 매칭 대상(latLng가 있는 항목). 호출마다 걸러내지 않도록 한 번만 만든다. */
    private val points: List<Located> by lazy {
        bjdList.mapNotNull { bjd -> bjd.latLng?.let { Located(bjd, it) } }
    }

    /** 검색 대상. 좌표가 있는 읍면동만 넣는다 (시도·시군구 줄에는 좌표가 없다) */
    private val searchEntries: List<SearchEntry> by lazy {
        points.mapNotNull { located ->
            val bjd = located.bjd
            val dong = bjd.dongGroup ?: return@mapNotNull null
            val fullName = listOfNotNull(bjd.doGroup.name, bjd.guGroup?.name, dong.name)
                .joinToString(" ")
            SearchEntry(bjd, dong.name, fullName)
        }
    }
}
