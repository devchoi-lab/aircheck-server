package com.seriouschoi.aircheck.core.domain.model.kma

import com.seriouschoi.aircheck.core.domain.model.PrecipitationType
import java.time.Instant

/**
 * 기상청 초단기실황을 가공 없이 담은 모델.
 *
 * 기상청이 준 항목을 그대로 담는다. 값이 없거나 읽을 수 없으면 기본값 대신 null이다.
 * 하늘상태(SKY)는 초단기실황에 없다.
 */
data class KmaUltraSrtNcst(
    /** 발표 시각 (UTC) */
    val baseTime: Instant,
    /** 기온 (℃) */
    val temperature: Double?,
    /** 1시간 강수량 (mm) */
    val precipitation1h: Double?,
    /** 동서바람성분 (m/s). 동(+), 서(-) */
    val windEastWest: Double?,
    /** 남북바람성분 (m/s). 북(+), 남(-) */
    val windNorthSouth: Double?,
    /** 습도 (%) */
    val humidity: Int?,
    /** 강수형태 */
    val precipitationType: PrecipitationType?,
    /** 풍향 (deg) */
    val windDirection: Int?,
    /** 풍속 (m/s) */
    val windSpeed: Double?
)
