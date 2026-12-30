package com.seriouschoi.aircheck.core.domain.model.weather

import java.time.Instant

/**
 * 한 시간의 예보. 기상청 예보에 없는 시각은 직전 시각의 예보로 채운다.
 *
 * 날씨 요약의 시간별 예보(GET /api/v1/weather/summary)와
 * 시간별 예보만 주는 API(GET /api/v1/weather/hourly, #228)가 같이 쓴다.
 * 응답으로 그대로 나가서 필드를 바꾸면 앱도 같이 바꿔야 한다.
 *
 * @param time 예보 시각 (UTC, 정시)
 */
data class HourlyWeather(
    val time: Instant,
    val condition: WeatherCondition?,
    val temperature: Double?,
    val feelsLike: Double?
)
