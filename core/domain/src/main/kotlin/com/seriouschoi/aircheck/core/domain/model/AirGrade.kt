package com.seriouschoi.aircheck.core.domain.model

import io.swagger.v3.oas.annotations.media.Schema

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
 * 가장 나쁜 대기질 등급과 그 등급을 낸 물질.
 *
 * @param grade 에어코리아 1시간 등급 (1:좋음 / 2:보통 / 3:나쁨 / 4:매우나쁨)
 */
data class WorstAirGrade(
    @Schema(description = "에어코리아 1시간 등급. 1 좋음, 2 보통, 3 나쁨, 4 매우나쁨", example = "2")
    val grade: Int,
    @Schema(description = "등급을 정한 물질. 등급이 같으면 더 유독한 물질")
    val pollutant: AirPollutant
)

/**
 * 물질별 등급 중 가장 나쁜 등급. 등급이 같으면 더 유독한 물질([AirPollutant] 순서).
 * 모든 등급이 없으면 null.
 */
fun AirQuality.worstGrade(): WorstAirGrade? =
    listOf(
        AirPollutant.PM25 to pm25Grade,
        AirPollutant.PM10 to pm10Grade,
        AirPollutant.O3 to o3Grade,
        AirPollutant.NO2 to no2Grade,
        AirPollutant.SO2 to so2Grade,
        AirPollutant.CO to coGrade
    ).mapNotNull { (pollutant, grade) ->
        grade?.let { WorstAirGrade(it, pollutant) }
    }.maxWithOrNull(
        compareBy<WorstAirGrade> { it.grade }.thenByDescending { it.pollutant.ordinal }
    )
