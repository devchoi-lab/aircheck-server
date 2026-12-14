package com.seriouschoi.aircheck.adapter.kma.parser

import com.seriouschoi.aircheck.core.domain.model.kma.KmaUltraSrtNcst
import com.seriouschoi.aircheck.core.domain.model.kma.PrecipitationType
import com.seriouschoi.aircheck.adapter.kma.common.KST_ZONE
import com.seriouschoi.aircheck.adapter.kma.dto.NcstDto
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** 기상청 결측값 기준: +900 이상, -900 이하는 Missing 값 */
private const val KMA_MISSING_ABS = 900

private fun String.toKmaDoubleOrNull(): Double? = toDoubleOrNull()?.takeIf { kotlin.math.abs(it) < KMA_MISSING_ABS }

/**
 * 초단기실황 항목을 가공 없이 [KmaUltraSrtNcst]로 옮긴다.
 *
 * 체감온도 같은 계산은 하지 않는다. 항목이 없거나 읽을 수 없으면(결측 포함) 해당 값은 null이다.
 * 항목이 하나도 없거나 발표 시각을 읽을 수 없으면 예외를 던진다.
 */
internal fun parseUltraSrtNcst(items: List<NcstDto>): KmaUltraSrtNcst {
    val first = items.firstOrNull() ?: error("KMA NCST: no items")
    val baseTime = LocalDateTime
        .parse("${first.baseDate}${first.baseTime}", DateTimeFormatter.ofPattern("yyyyMMddHHmm"))
        .atZone(KST_ZONE).toInstant()

    var temperature: Double? = null; var precipitation1h: Double? = null
    var windEastWest: Double? = null; var windNorthSouth: Double? = null
    var humidity: Int? = null; var windDirection: Int? = null; var windSpeed: Double? = null
    var precipitationType: PrecipitationType? = null
    items.forEach { item ->
        when (item.category) {
            "T1H" -> temperature = item.obsrValue.toKmaDoubleOrNull()
            "RN1" -> precipitation1h = item.obsrValue.toKmaDoubleOrNull()
            "UUU" -> windEastWest = item.obsrValue.toKmaDoubleOrNull()
            "VVV" -> windNorthSouth = item.obsrValue.toKmaDoubleOrNull()
            "REH" -> humidity = item.obsrValue.toKmaCodeOrNull()
            "PTY" -> precipitationType = item.obsrValue.toPrecipitationTypeOrNull()
            "VEC" -> windDirection = item.obsrValue.toKmaCodeOrNull()
            "WSD" -> windSpeed = item.obsrValue.toKmaDoubleOrNull()
        }
    }
    return KmaUltraSrtNcst(
        baseTime = baseTime,
        temperature = temperature,
        precipitation1h = precipitation1h,
        windEastWest = windEastWest,
        windNorthSouth = windNorthSouth,
        humidity = humidity,
        precipitationType = precipitationType,
        windDirection = windDirection,
        windSpeed = windSpeed
    )
}
