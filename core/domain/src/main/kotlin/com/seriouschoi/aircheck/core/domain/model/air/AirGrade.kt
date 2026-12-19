package com.seriouschoi.aircheck.core.domain.model.air

/**
 * 대기오염 물질. 선언 순서가 유독성 순서다 (앞이 더 유독). (#184)
 *
 * 등급이 같을 때 어떤 물질을 보여 줄지 정하는 데 쓴다.
 * 국내 건강 영향과 사용자 인지도 기준이다. 미세먼지(PM10)는 초미세먼지를 포함한다.
 */
enum class AirPollutant {
    PM25,
    PM10,
    O3,
    NO2,
    SO2,
    CO
}

/**
 * 물질 하나의 농도와 등급. (#209)
 *
 * @param value 농도. 단위는 PM25·PM10이 μg/m³, 나머지는 ppm. 측정값이 없으면 null
 * @param grade 에어코리아 1시간 등급 (1~4). 표시 이름은 [AirQuality] 참고. 없으면 null
 */
data class AirMeasurement(
    val pollutant: AirPollutant,
    val value: Double?,
    val grade: Int?
)

/** 물질별 농도와 등급. 값이 없는 물질도 빼지 않고 [AirPollutant] 순서로 모두 담는다. */
fun AirQuality.measurements(): List<AirMeasurement> =
    AirPollutant.entries.map { pollutant ->
        when (pollutant) {
            AirPollutant.PM25 -> AirMeasurement(pollutant, pm25?.toDouble(), pm25Grade)
            AirPollutant.PM10 -> AirMeasurement(pollutant, pm10?.toDouble(), pm10Grade)
            AirPollutant.O3 -> AirMeasurement(pollutant, o3, o3Grade)
            AirPollutant.NO2 -> AirMeasurement(pollutant, no2, no2Grade)
            AirPollutant.SO2 -> AirMeasurement(pollutant, so2, so2Grade)
            AirPollutant.CO -> AirMeasurement(pollutant, co, coGrade)
        }
    }

/**
 * 등급이 가장 나쁜 물질. 등급이 같으면 더 유독한 물질([AirPollutant] 순서).
 * 등급이 하나도 없으면 null.
 */
fun AirQuality.worstMeasurement(): AirMeasurement? =
    measurements()
        .filter { it.grade != null }
        .maxWithOrNull(
            compareBy<AirMeasurement> { it.grade }.thenByDescending { it.pollutant.ordinal }
        )
