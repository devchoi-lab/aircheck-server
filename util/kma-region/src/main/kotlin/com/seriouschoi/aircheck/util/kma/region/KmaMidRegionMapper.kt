package com.seriouschoi.aircheck.util.kma.region

import com.seriouschoi.aircheck.util.geo.LatLng
import com.seriouschoi.aircheck.util.geo.nearestTo

/**
 * 위경도 → 중기예보 예보구역코드(regId) 변환
 *
 * getMidLandFcst와 getMidTa는 격자 좌표(nx, ny) 대신 예보구역코드(regId)를 요구함.
 * 입력 좌표와 각 구역 대표 좌표가 가장 가까운 구역을 반환.
 *
 * 좌표 데이터 출처 (Kakao Geocoding API 기반 생성):
 *   - mid-land-region-latlon.csv : getMidLandFcst용 남한 10개 광역 구역
 *       원본: 기상청28_중기예보 조회서비스_오픈API활용가이드_241128 "중기육상예보구역 코드 정보 표"
 *   - mid-region-latlon.csv      : getMidTa용 도시별 기온 구역 (C타입)
 *       원본: 중기예보_중기기온예보구역코드_2025.12.xlsx
 *   - CSV 재생성: ./gradlew :util:kma-region:generateMidRegionCsv
 */
object KmaMidRegionMapper {

    /**
     * getMidLandFcst용 예보구역코드 반환 — 남한 10개 광역 구역.
     *
     * 범위 밖 좌표는 기하학적으로 가장 가까운 구역으로 매핑됨 (결과가 임의적일 수 있음).
     * fallback(11B00000)은 CSV 로드 실패 등 극단적 상황에서만 동작.
     */
    fun toLandRegId(lat: Double, lng: Double): String =
        landRegions.nearestTo(LatLng(lat, lng)) { LatLng(it.lat, it.lng) }?.regId
            ?: FALLBACK_LAND_REG_ID

    /**
     * getMidTa용 예보구역코드 반환 — 도시별 기온 구역 (C타입).
     *
     * 범위 밖 좌표는 기하학적으로 가장 가까운 구역으로 매핑됨 (결과가 임의적일 수 있음).
     * fallback(11B10101)은 CSV 로드 실패 등 극단적 상황에서만 동작.
     */
    fun toTaRegId(lat: Double, lng: Double): String =
        taRegions.nearestTo(LatLng(lat, lng)) { LatLng(it.lat, it.lng) }?.regId
            ?: FALLBACK_TA_REG_ID

    private const val FALLBACK_LAND_REG_ID = "11B00000" // fallback — 서울·인천·경기
    private const val FALLBACK_TA_REG_ID = "11B10101"   // fallback — 서울
    private const val LAND_CSV = "/mid-land-region-latlon.csv"
    private const val TA_CSV = "/mid-region-latlon.csv"

    // 두 CSV의 열 순서: regId,name,lat,lng
    private const val REG_ID = 0
    private const val LAT = 2
    private const val LNG = 3
    private const val COLUMN_COUNT = 4

    private data class Region(val regId: String, val lat: Double, val lng: Double)

    private val landRegions: List<Region> by lazy { loadLandRegions() }
    private val taRegions: List<Region> by lazy { loadTaRegions() }

    /** mid-land-region-latlon.csv: regId, name, lat, lng */
    private fun loadLandRegions(): List<Region> {
        val stream = KmaMidRegionMapper::class.java.getResourceAsStream(LAND_CSV)
            ?: error("리소스를 찾을 수 없음: $LAND_CSV")
        return stream.bufferedReader().useLines { lines ->
            lines.drop(1)
                .filter { it.isNotBlank() }
                .mapNotNull { line ->
                    val parts = line.split(",")
                    if (parts.size < COLUMN_COUNT) return@mapNotNull null
                    val regId = parts[REG_ID]
                    val lat = parts[LAT].toDoubleOrNull() ?: return@mapNotNull null
                    val lng = parts[LNG].toDoubleOrNull() ?: return@mapNotNull null
                    Region(regId, lat, lng)
                }
                .toList()
        }
    }

    /** mid-region-latlon.csv: regId, name, lat, lng (C타입) */
    private fun loadTaRegions(): List<Region> {
        val stream = KmaMidRegionMapper::class.java.getResourceAsStream(TA_CSV)
            ?: error("리소스를 찾을 수 없음: $TA_CSV")
        return stream.bufferedReader().useLines { lines ->
            lines.drop(1)
                .filter { it.isNotBlank() }
                .mapNotNull { line ->
                    val parts = line.split(",")
                    if (parts.size < COLUMN_COUNT) return@mapNotNull null
                    val regId = parts[REG_ID]
                    val lat = parts[LAT].toDoubleOrNull() ?: return@mapNotNull null
                    val lng = parts[LNG].toDoubleOrNull() ?: return@mapNotNull null
                    Region(regId, lat, lng)
                }
                .toList()
        }
    }
}
