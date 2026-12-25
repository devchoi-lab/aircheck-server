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

    private fun parse(p: List<String>): BjdData? {
        if (p.size < 9) return null
        val lat = p[7].toDoubleOrNull()
        val lng = p[8].toDoubleOrNull()
        return BjdData(
            code = p[0],
            doGroup = BjdGroup(name = p[2], code = p[1].toLongOrNull() ?: return null),
            guGroup = if (p[3].isNotBlank()) {
                BjdGroup(name = p[4], code = p[3].toLongOrNull() ?: return null)
            } else null,
            dongGroup = if (p[5].isNotBlank()) {
                BjdGroup(name = p[6], code = p[5].toLongOrNull() ?: return null)
            } else null,
            latLng = if (lat != null && lng != null) LatLng(lat, lng) else null
        )
    }
}
