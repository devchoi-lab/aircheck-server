package com.seriouschoi.aircheck.core.domain.model.weather

import java.time.ZoneId

/**
 * 예보 지역의 시간대. 오늘 날짜와 예보 날짜를 이 시간대로 정한다 (#215)
 *
 * - 지금은 지원 지역이 한국뿐이라 한국 시간 하나다. 다른 나라를 지원하면 지역마다 정한다
 * - 요약 응답의 [WeatherSummary.timeZone]으로도 나간다
 */
internal val KST: ZoneId = ZoneId.of("Asia/Seoul")
