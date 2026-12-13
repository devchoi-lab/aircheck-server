package com.seriouschoi.aircheck.core.domain.model.air

import java.time.Instant

/**
 * 대기질 (GET /api/v1/weather/air 응답으로 그대로 나간다. 필드를 바꾸면 앱도 같이 바꿔야 한다)
 *
 * 농도와 에어코리아 1시간 등급(1:좋음 / 2:보통 / 3:나쁨 / 4:매우나쁨)을 담는다.
 * PM10/PM2.5 값이 메인 측정소에 없으면 주변 측정소에서 가져오고,
 * 그 측정소 이름을 pm10Station/pm25Station에 담는다.
 *
 * @param stationName 메인 측정소 이름 (예: 중구)
 * @param sidoName 시도명 (예: 서울)
 * @param dataTime 측정 시각 (UTC)
 * @param pm10 미세먼지 PM10 농도 (μg/m³)
 * @param pm10Station PM10 값을 가져온 측정소
 * @param pm25 초미세먼지 PM2.5 농도 (μg/m³)
 * @param pm25Station PM2.5 값을 가져온 측정소
 * @param khaiValue 통합대기환경지수 (CAI)
 * @param khaiGrade 통합대기환경지수 등급 (1~4)
 * @param so2 아황산가스 (ppm)
 * @param co 일산화탄소 (ppm)
 * @param o3 오존 (ppm)
 * @param no2 이산화질소 (ppm)
 */
data class AirQuality(
    val stationName: String,
    val sidoName: String,
    val dataTime: Instant,

    // 미세먼지
    val pm10: Int?,
    val pm10Station: String,
    val pm10Grade: Int? = null,
    val pm10Flag: AirMeasurementStatus = AirMeasurementStatus.NORMAL,
    val pm25: Int?,
    val pm25Station: String,
    val pm25Grade: Int? = null,
    val pm25Flag: AirMeasurementStatus = AirMeasurementStatus.NORMAL,

    // 통합지수
    val khaiValue: Int? = null,
    val khaiGrade: Int? = null,

    // 가스류
    val so2: Double? = null,
    val so2Grade: Int? = null,
    val so2Flag: AirMeasurementStatus = AirMeasurementStatus.NORMAL,
    val co: Double? = null,
    val coGrade: Int? = null,
    val coFlag: AirMeasurementStatus = AirMeasurementStatus.NORMAL,
    val o3: Double? = null,
    val o3Grade: Int? = null,
    val o3Flag: AirMeasurementStatus = AirMeasurementStatus.NORMAL,
    val no2: Double? = null,
    val no2Grade: Int? = null,
    val no2Flag: AirMeasurementStatus = AirMeasurementStatus.NORMAL
)
