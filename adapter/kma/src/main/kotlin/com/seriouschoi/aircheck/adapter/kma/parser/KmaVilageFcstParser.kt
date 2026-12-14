package com.seriouschoi.aircheck.adapter.kma.parser

import com.seriouschoi.aircheck.core.domain.model.kma.KmaVilageFcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaVilageFcstItem
import com.seriouschoi.aircheck.adapter.kma.common.KST_ZONE
import com.seriouschoi.aircheck.adapter.kma.dto.FcstDto
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private const val KMA_MISSING_ABS = 900
private val KMA_DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmm")

private fun String.toKmaDoubleOrNull(): Double? = toDoubleOrNull()?.takeIf { kotlin.math.abs(it) < KMA_MISSING_ABS }

private fun kstInstant(date: String, time: String): Instant =
    LocalDateTime.parse("$date$time", KMA_DATE_TIME_FORMAT).atZone(KST_ZONE).toInstant()

/**
 * 단기예보 항목을 예보 시각별로 묶어 가공 없이 [KmaVilageFcst]로 옮긴다.
 *
 * 일별 합산, 체감온도 계산, 개수 제한은 하지 않는다. 항목이 없거나 읽을 수 없으면(결측 포함) 해당 값은 null이다.
 * PCP·SNO는 범주 문자열이라 문자열 그대로 담는다.
 * 항목이 하나도 없거나 시각을 읽을 수 없으면 예외를 던진다.
 */
internal fun parseVilageFcst(items: List<FcstDto>): KmaVilageFcst {
    val first = items.firstOrNull() ?: error("KMA VilageFcst: no items")
    val baseTime = kstInstant(first.baseDate, first.baseTime)

    val forecasts = items.groupBy { it.fcstDate to it.fcstTime }.map { (key, rows) ->
        val values: Map<String, String> = rows.associate { it.category to it.fcstValue }
        KmaVilageFcstItem(
            forecastTime = kstInstant(key.first, key.second),
            temperature = values["TMP"]?.toKmaDoubleOrNull(),
            minTemperature = values["TMN"]?.toKmaDoubleOrNull(),
            maxTemperature = values["TMX"]?.toKmaDoubleOrNull(),
            sky = values["SKY"]?.toSkyConditionOrNull(),
            precipitationType = values["PTY"]?.toPrecipitationTypeOrNull(),
            precipitationProbability = values["POP"]?.toKmaCodeOrNull(),
            precipitation = values["PCP"],
            snowfall = values["SNO"],
            humidity = values["REH"]?.toKmaCodeOrNull(),
            windSpeed = values["WSD"]?.toKmaDoubleOrNull(),
            windDirection = values["VEC"]?.toKmaCodeOrNull(),
            windEastWest = values["UUU"]?.toKmaDoubleOrNull(),
            windNorthSouth = values["VVV"]?.toKmaDoubleOrNull(),
            waveHeight = values["WAV"]?.toKmaDoubleOrNull()
        )
    }.sortedBy { it.forecastTime }
    return KmaVilageFcst(baseTime = baseTime, items = forecasts)
}
