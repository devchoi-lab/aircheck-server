package com.seriouschoi.aircheck.core.domain.model.air

import java.time.Instant

/**
 * 대기질 (GET /api/v1/weather/air 응답으로 그대로 나간다. 필드를 바꾸면 앱도 같이 바꿔야 한다)
 *
 * 농도와 에어코리아 1시간 등급(1~4)을 담는다.
 *
 * 등급 표시 이름 (#206). 값과 경계는 에어코리아 그대로, 이름만 앱에서 바꿔 보여 준다.
 * 근거는 에어코리아 등급별 건강 영향 설명이다. 2등급부터 영향이 생길 수 있다고 되어 있어,
 * 영향이 없는 1등급만 "좋음"으로 표시한다.
 *
 * | 값 | 에어코리아 | 표시 | 에어코리아 설명 (요약) |
 * |---|-----------|------|---------------------|
 * | 1 | 좋음 | 좋음 | 질환자군에서도 영향 없음 |
 * | 2 | 보통 | 나쁨 | 환자군 만성 노출 시 경미한 영향 가능 |
 * | 3 | 나쁨 | 매우 나쁨 | 환자군·민감군 유해, 일반인도 불쾌감 가능 |
 * | 4 | 매우나쁨 | 최악 | 환자군·민감군 심각, 일반인도 약한 영향 가능 |
 *
 * - 출처: https://www.airkorea.or.kr/web/khaiInfo?pMENU_NO=129 "지수구간별 개요"
 * - 에어코리아 경계표의 PM 기준은 24시간 예측 이동평균이다.
 *   여기 등급은 1시간 등급이라 같은 경계를 1시간 농도에 댄 값이다
 * - WHO 2021 대기질 지침은 실시간 등급용이 아니라 쓰지 않는다 (#206)
 * PM10/PM2.5 값이 메인 측정소에 없으면 주변 측정소에서 농도·등급·상태를 함께 가져오고,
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
