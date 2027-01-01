package com.seriouschoi.aircheck.core.domain.model.weather

import java.time.Instant

/**
 * 현재 날씨.
 *
 * 날씨 요약의 현재 날씨(GET /api/v1/weather/summary)와
 * 현재 날씨만 주는 API(GET /api/v1/weather/current, #224)가 같이 쓴다.
 * 두 곳의 기준이 같아서 목록에서 본 날씨와 요약 화면의 현재 날씨가 어긋나지 않는다.
 * 응답으로 그대로 나가서 필드를 바꾸면 앱도 같이 바꿔야 한다.
 *
 * @param observedAt 초단기실황 발표 시각 (UTC)
 * @param condition 강수형태는 실황, 하늘상태는 현재와 가장 가까운 단기예보 시각 기준.
 *   알 수 없으면 null
 * @param temperature 초단기실황 기온 (℃)
 * @param feelsLike 체감온도. 겨울철 산출 조건 밖이면 기온. 계산에 필요한 값이 없으면 null
 */
data class CurrentWeather(
    val observedAt: Instant,
    val condition: WeatherCondition?,
    val temperature: Double?,
    val feelsLike: Double?
)
