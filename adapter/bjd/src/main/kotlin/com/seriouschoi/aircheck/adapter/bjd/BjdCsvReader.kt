package com.seriouschoi.aircheck.adapter.bjd

import com.seriouschoi.aircheck.util.geo.LatLng

/**
 * 법정동 CSV 읽기
 *
 * CSV 데이터 출처: 국토교통부_전국 법정동 공공데이터
 * CSV 재생성: ./gradlew :adapter:bjd:generateBjdCsv
 */
internal object BjdCsvReader {

    private const val CSV = "/bjd-lat-lng.csv"

    // CSV 열 순서: code,doCode,doName,guCode,guName,dongCode,dongName,lat,lng
    private const val CODE = 0
    private const val DO_CODE = 1
    private const val DO_NAME = 2
    private const val GU_CODE = 3
    private const val GU_NAME = 4
    private const val DONG_CODE = 5
    private const val DONG_NAME = 6
    private const val LAT = 7
    private const val LNG = 8
    private const val COLUMN_COUNT = 9

    /** bjd-lat-lng.csv: code, doCode, doName, guCode, guName, dongCode, dongName, lat, lng */
    fun read(): List<BjdData> {
        val stream = BjdCsvReader::class.java.getResourceAsStream(CSV)
            ?: error("리소스를 찾을 수 없음: $CSV")
        return stream.bufferedReader().useLines { lines ->
            lines.drop(1)
                .filter { it.isNotBlank() }
                .mapNotNull { line -> parse(line.split(",")) }
                .toList()
        }
    }

    // 형식이 맞지 않는 줄은 그 자리에서 null로 끝낸다 (#240)
    @Suppress("ReturnCount")
    private fun parse(p: List<String>): BjdData? {
        if (p.size < COLUMN_COUNT) return null
        val lat = p[LAT].toDoubleOrNull()
        val lng = p[LNG].toDoubleOrNull()
        return BjdData(
            code = p[CODE],
            doGroup = BjdGroup(name = p[DO_NAME], code = p[DO_CODE].toLongOrNull() ?: return null),
            guGroup = if (p[GU_CODE].isNotBlank()) {
                BjdGroup(name = p[GU_NAME], code = p[GU_CODE].toLongOrNull() ?: return null)
            } else null,
            dongGroup = if (p[DONG_CODE].isNotBlank()) {
                BjdGroup(name = p[DONG_NAME], code = p[DONG_CODE].toLongOrNull() ?: return null)
            } else null,
            latLng = if (lat != null && lng != null) LatLng(lat, lng) else null
        )
    }
}
