package com.seriouschoi.aircheck.core.domain.model.air

import java.time.Instant

/**
 * 대기질 (GET /api/v1/weather/air 응답으로 그대로 나간다. 필드를 바꾸면 앱도 같이 바꿔야 한다)
 *
 * 물질별 농도와 에어코리아 1시간 등급(1~4)을 담는다.
 *
 * 등급 표시 이름 (#206, #208). 값과 경계는 에어코리아 그대로, 이름만 앱에서 바꿔 보여 준다.
 * 근거는 에어코리아 등급별 건강 영향 설명이다. 2등급부터 영향이 생길 수 있다고 되어 있어,
 * 영향이 없는 1등급만 "좋음"으로 표시한다.
 * 3·4등급은 설명(유해한 영향, 심각한 영향)에 맞춰 "유해"·"심각"으로 부른다.
 * "매우 나쁨"처럼 에어코리아 이름과 겹치면 같은 말이 다른 등급을 가리켜 헷갈린다.
 *
 * | 값 | 에어코리아 | 표시 | 에어코리아 설명 (요약) |
 * |---|-----------|------|---------------------|
 * | 1 | 좋음 | 좋음 | 질환자군에서도 영향 없음 |
 * | 2 | 보통 | 나쁨 | 환자군 만성 노출 시 경미한 영향 가능 |
 * | 3 | 나쁨 | 유해 | 환자군·민감군 유해, 일반인도 불쾌감 가능 |
 * | 4 | 매우나쁨 | 심각 | 환자군·민감군 심각, 일반인도 약한 영향 가능 |
 *
 * - 출처: https://www.airkorea.or.kr/web/khaiInfo?pMENU_NO=129 "지수구간별 개요"
 * - 에어코리아 경계표의 PM 기준은 24시간 예측 이동평균이다.
 *   여기 등급은 1시간 등급이라 같은 경계를 1시간 농도에 댄 값이다
 * - WHO 2021 대기질 지침은 실시간 등급용이 아니라 쓰지 않는다 (#206)
 *
 * 물질마다 값이 있는 가장 가까운 측정소의 측정값을 쓴다. (#211)
 * 그래서 측정소와 측정 시각은 전체가 아니라 물질마다 있다. 주변에도 값이 없는 물질은 null이다.
 *
 * @param pm10 미세먼지 (μg/m³)
 * @param pm25 초미세먼지 (μg/m³)
 * @param so2 아황산가스 (ppm)
 * @param co 일산화탄소 (ppm)
 * @param o3 오존 (ppm)
 * @param no2 이산화질소 (ppm)
 */
data class AirQuality(
    val pm10: PollutantData? = null,
    val pm25: PollutantData? = null,
    val so2: PollutantData? = null,
    val co: PollutantData? = null,
    val o3: PollutantData? = null,
    val no2: PollutantData? = null
)

/**
 * 물질 하나의 측정값. 모두 같은 측정소의 같은 시각 값이다.
 *
 * @param value 농도. 단위는 [AirQuality]의 물질별 설명 참고
 * @param station 측정소 이름 (예: 중구)
 * @param grade 에어코리아 1시간 등급 (1~4). 없으면 null
 * @param status 측정자료 상태
 * @param dataTime 측정 시각 (UTC)
 */
data class PollutantData(
    val value: Double,
    val station: String,
    val grade: Int?,
    val status: AirMeasurementStatus,
    val dataTime: Instant
)
