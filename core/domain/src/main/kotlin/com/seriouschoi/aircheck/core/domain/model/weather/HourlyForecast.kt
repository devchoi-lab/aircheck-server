package com.seriouschoi.aircheck.core.domain.model.weather

import java.time.LocalDate
import java.time.ZoneId

/**
 * 시간별 예보만 담은 응답 (#228). 앱 이벤트 날씨가 일정마다 부른다.
 *
 * 날씨 요약은 대기질·중기예보까지 불러와서 일정마다 부르기엔 무겁다.
 * 시간별 예보와 시각 표시에 필요한 값만 담는다.
 * GET /api/v1/weather/hourly 응답으로 그대로 나간다. 필드를 바꾸면 앱도 같이 바꿔야 한다.
 *
 * @param timeZone 예보 지역의 시간대. 앱은 시각을 이 시간대로 보여 준다 (요약과 같음, #215)
 * @param today 예보 지역의 오늘 날짜 (요약과 같음, #215)
 * @param hourly 현재 정시부터 최대 48시간, 시간순. 요약의 hourly와 같은 값이다
 */
data class HourlyForecast(
    val timeZone: ZoneId,
    val today: LocalDate,
    val hourly: List<HourlyWeather>
)
