package com.seriouschoi.aircheck.core.domain.model.kma

import com.seriouschoi.aircheck.core.domain.model.PrecipitationType
import com.seriouschoi.aircheck.core.domain.model.SkyCondition
import java.time.Instant

/**
 * 기상청 단기예보를 가공 없이 담은 모델.
 *
 * 기상청은 시각·항목마다 한 행으로 주는데, 이를 예보 시각별로 묶기만 한다.
 * 일별로 합치거나 개수를 자르지 않는다. 값이 없거나 읽을 수 없으면 기본값 대신 null이다.
 */
data class KmaVilageFcst(
    /** 발표 시각 (UTC) */
    val baseTime: Instant,
    /** 예보 시각 오름차순 */
    val items: List<KmaVilageFcstItem>
)

/** 예보 시각 한 곳의 단기예보 값. TMN·TMX는 해당 날짜의 특정 시각에만 온다. */
data class KmaVilageFcstItem(
    /** 예보 시각 (UTC) */
    val forecastTime: Instant,
    /** 1시간 기온 (℃) */
    val temperature: Double?,
    /** 일 최저기온 (℃) */
    val minTemperature: Double?,
    /** 일 최고기온 (℃) */
    val maxTemperature: Double?,
    /** 하늘상태 */
    val sky: SkyCondition?,
    /** 강수형태 */
    val precipitationType: PrecipitationType?,
    /** 강수확률 (%) */
    val precipitationProbability: Int?,
    /** 1시간 강수량. 기상청 범주 문자열 그대로 (예: "강수없음", "1mm 미만", "1.0mm") */
    val precipitation: String?,
    /** 1시간 신적설. 기상청 범주 문자열 그대로 (예: "적설없음", "1cm 미만") */
    val snowfall: String?,
    /** 습도 (%) */
    val humidity: Int?,
    /** 풍속 (m/s) */
    val windSpeed: Double?,
    /** 풍향 (deg) */
    val windDirection: Int?,
    /** 동서바람성분 (m/s). 동(+), 서(-) */
    val windEastWest: Double?,
    /** 남북바람성분 (m/s). 북(+), 남(-) */
    val windNorthSouth: Double?,
    /** 파고 (m) */
    val waveHeight: Double?
)
