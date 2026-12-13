package com.seriouschoi.aircheck.core.kma.parser

import com.seriouschoi.aircheck.core.domain.model.CurrentWeather
import com.seriouschoi.aircheck.core.domain.model.DailyForecast
import com.seriouschoi.aircheck.core.domain.model.HourlyForecast
import com.seriouschoi.aircheck.core.domain.model.PrecipitationType
import com.seriouschoi.aircheck.core.domain.model.SkyCondition
import com.seriouschoi.aircheck.core.kma.common.KST_ZONE
import com.seriouschoi.aircheck.core.domain.calc.calculateFeelsLike
import com.seriouschoi.aircheck.core.kma.dto.FcstDto
import com.seriouschoi.aircheck.core.kma.dto.NcstDto
import mu.KotlinLogging
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val codeLogger = KotlinLogging.logger {}

/** 기상청 결측값 기준: +900 이상, -900 이하는 Missing 값 */
private const val KMA_MISSING_ABS = 900

/** 코드값 문자열을 Int로 읽는다. 숫자가 아니거나 결측값이면 null. */
internal fun String.toKmaCodeOrNull(): Int? = toIntOrNull()?.takeIf { kotlin.math.abs(it) < KMA_MISSING_ABS }

/** 결측이면 null, 정의되지 않은 코드면 UNKNOWN(경고 로그에 원래 코드를 남김). */
internal fun String.toPrecipitationTypeOrNull(): PrecipitationType? = toKmaCodeOrNull()?.let { code ->
    PrecipitationType.fromCode(code).also {
        if (it == PrecipitationType.UNKNOWN) codeLogger.warn { "정의되지 않은 PTY 코드: $code" }
    }
}

/** 결측이면 null, 정의되지 않은 코드면 UNKNOWN(경고 로그에 원래 코드를 남김). */
internal fun String.toSkyConditionOrNull(): SkyCondition? = toKmaCodeOrNull()?.let { code ->
    SkyCondition.fromCode(code).also {
        if (it == SkyCondition.UNKNOWN) codeLogger.warn { "정의되지 않은 SKY 코드: $code" }
    }
}

/**
 * 초단기실황 항목에서 현재 날씨를 만든다.
 *
 * 항목이 없거나 숫자로 읽을 수 없으면 기본값(0 등)으로 채우지 않고 null로 둔다.
 * 초단기실황에는 하늘상태(SKY)가 없어 강수형태(PTY)만 기상청 값 그대로 담는다.
 */
internal fun parseCurrentWeather(
    items: List<NcstDto>,
    kstNow: LocalDateTime = LocalDateTime.now(KST_ZONE)
): CurrentWeather {
    var temperature: Double? = null; var humidity: Int? = null; var precipitation: Double? = null
    var windSpeed: Double? = null; var windDirection: Int? = null; var pty: PrecipitationType? = null
    items.forEach { item ->
        when (item.category) {
            "T1H" -> item.obsrValue.toDoubleOrNull()?.let { temperature = it }
            "REH" -> item.obsrValue.toIntOrNull()?.let { humidity = it }
            "RN1" -> item.obsrValue.toDoubleOrNull()?.let { precipitation = it }
            "WSD" -> item.obsrValue.toDoubleOrNull()?.let { windSpeed = it }
            "VEC" -> item.obsrValue.toIntOrNull()?.let { windDirection = it }
            "PTY" -> item.obsrValue.toPrecipitationTypeOrNull()?.let { pty = it }
        }
    }
    return CurrentWeather(
        temperature = temperature,
        feelsLike = calculateFeelsLike(kstNow.monthValue, temperature, windSpeed, humidity),
        precipitation = precipitation,
        humidity = humidity,
        windSpeedMs = windSpeed,
        windDirection = windDirection,
        precipitationType = pty
    )
}

/**
 * 단기예보 항목에서 시간별 예보를 만든다.
 *
 * 항목이 없거나 숫자로 읽을 수 없으면 기본값으로 채우지 않고 null로 둔다.
 * 참고: 기상청 SNO는 범주 문자열(예: "적설없음")이라 숫자로 읽을 수 없으면 snowfall은 null이다.
 */
internal fun parseExtendedHourlyForecast(items: List<FcstDto>): List<HourlyForecast> {
    if (items.isEmpty()) return emptyList()
    return items.groupBy { "${it.fcstDate}_${it.fcstTime}" }.map { (timeKey, timeItems) ->
        val (fcstDate, fcstTime) = timeKey.split("_")
        var temperature: Double? = null; var sky: SkyCondition? = null; var pty: PrecipitationType? = null; var pop: Int? = null
        var sno: Double? = null; var windSpeed: Double? = null; var humidity: Int? = null
        timeItems.forEach { item ->
            when (item.category) {
                "TMP" -> item.fcstValue.toDoubleOrNull()?.let { temperature = it }
                "SKY" -> item.fcstValue.toSkyConditionOrNull()?.let { sky = it }
                "PTY" -> item.fcstValue.toPrecipitationTypeOrNull()?.let { pty = it }
                "POP" -> item.fcstValue.toIntOrNull()?.let { pop = it }
                "SNO" -> item.fcstValue.toDoubleOrNull()?.let { sno = it }
                "WSD" -> item.fcstValue.toDoubleOrNull()?.let { windSpeed = it }
                "REH" -> item.fcstValue.toIntOrNull()?.let { humidity = it }
            }
        }
        val kstDateTime: LocalDateTime = LocalDateTime.parse(
            "${fcstDate}${fcstTime}", DateTimeFormatter.ofPattern("yyyyMMddHHmm")
        )
        HourlyForecast(
            time = kstDateTime.atZone(KST_ZONE).toInstant(),
            temperature = temperature,
            feelsLike = calculateFeelsLike(kstDateTime.monthValue, temperature, windSpeed, humidity),
            precipitationProbability = pop,
            snowfall = sno,
            sky = sky,
            precipitationType = pty
        )
    }.sortedBy { it.time }.take(48)
}

/**
 * 단기예보 항목에서 일별 예보를 만든다.
 *
 * 값이 없거나 숫자로 읽을 수 없으면 기본값(0, 맑음 등)으로 채우지 않고 null로 둔다.
 * 오전/오후는 예보 시각이 12시 이전/이후인지로 나눈다.
 * 반나절의 강수확률은 최댓값, 강수형태와 하늘상태는 [representativePrecipitationType], [representativeSky]로 고른다.
 * 받은 날짜를 모두 담는다. 하루 전체를 덮지 못한 날은 [DailyForecast.isPartial]로 알린다.
 */
internal fun parseDailyForecast(items: List<FcstDto>): List<DailyForecast> {
    val dateFmt = DateTimeFormatter.ofPattern("yyyyMMdd")
    return items.groupBy { it.fcstDate }.map { (date, dateItems) ->
        var minTemp: Double? = null
        var maxTemp: Double? = null
        var amPop: Int? = null; var pmPop: Int? = null
        val amSkies = mutableListOf<SkyCondition>(); val pmSkies = mutableListOf<SkyCondition>()
        val amPtys = mutableListOf<PrecipitationType>(); val pmPtys = mutableListOf<PrecipitationType>()
        dateItems.forEach { item ->
            val isAm = (item.fcstTime.substring(0, 2).toIntOrNull() ?: 0) < 12
            when (item.category) {
                // 일 최저/최고기온 (TMN/TMX). 읽을 수 없으면 기존 값 유지
                "TMN" -> item.fcstValue.toDoubleOrNull()?.let { minTemp = it }
                "TMX" -> item.fcstValue.toDoubleOrNull()?.let { maxTemp = it }
                // TMN/TMX가 없을 때를 위해 시간대별 기온(TMP)으로 최솟값/최댓값 갱신
                "TMP" -> item.fcstValue.toDoubleOrNull()?.let { t ->
                    val curMin = minTemp
                    val curMax = maxTemp
                    if (curMin == null || t < curMin) minTemp = t
                    if (curMax == null || t > curMax) maxTemp = t
                }
                "POP" -> item.fcstValue.toIntOrNull()?.let { p ->
                    if (isAm) amPop = maxOf(amPop ?: p, p) else pmPop = maxOf(pmPop ?: p, p)
                }
                "SKY" -> item.fcstValue.toSkyConditionOrNull()?.let { s ->
                    (if (isAm) amSkies else pmSkies).add(s)
                }
                "PTY" -> item.fcstValue.toPrecipitationTypeOrNull()?.let { p ->
                    (if (isAm) amPtys else pmPtys).add(p)
                }
            }
        }
        DailyForecast(
            date = LocalDate.parse(date, dateFmt),
            minTemp = minTemp,
            maxTemp = maxTemp,
            amPrecipProb = amPop, pmPrecipProb = pmPop,
            amSky = representativeSky(amSkies), pmSky = representativeSky(pmSkies),
            amPrecipitationType = representativePrecipitationType(amPtys),
            pmPrecipitationType = representativePrecipitationType(pmPtys),
            isPartial = !coversWholeDay(dateItems)
        )
    }.sortedBy { it.date }
}

/** 0시대부터 21시 이후까지 있으면 하루 전체로 본다. 먼 날짜는 3시간 간격이라 마지막 예보가 21시다. */
private fun coversWholeDay(dateItems: List<FcstDto>): Boolean {
    val hours = dateItems.mapNotNull { it.fcstTime.take(2).toIntOrNull() }
    return 0 in hours && hours.any { it >= 21 }
}
