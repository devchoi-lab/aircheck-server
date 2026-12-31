package com.seriouschoi.aircheck.core.domain.mapper

import com.seriouschoi.aircheck.core.domain.calc.calculateFeelsLike
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidLandFcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidLandFcstDay
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidTa
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidTaDay
import com.seriouschoi.aircheck.core.domain.model.kma.KmaUltraSrtNcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaVilageFcstItem
import com.seriouschoi.aircheck.core.domain.model.kma.MidLandWeatherType
import com.seriouschoi.aircheck.core.domain.model.weather.CurrentWeather
import com.seriouschoi.aircheck.core.domain.model.weather.HourlyWeather
import com.seriouschoi.aircheck.core.domain.model.weather.KST
import com.seriouschoi.aircheck.core.domain.model.weather.WeatherCondition
import com.seriouschoi.aircheck.core.domain.model.weather.WeatherSummary
import com.seriouschoi.aircheck.core.domain.model.weather.mostImpactful
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/*
 * 기상청 원본 → 날씨 요약(현재·시간별·일별) 맵핑 (#196에서 GetWeatherSummaryUseCase에서 분리).
 * 빈 시각 채우기, 단기·중기 선택 같은 규칙이 섞인 맵핑이다. 외부 호출 없는 순수 함수만 둔다.
 */

/** 시간별 예보 개수 (현재 시각 포함) */
private const val HOURLY_COUNT = 48L

/** 강수형태는 실황, 하늘상태는 실황에 없어서 현재와 가장 가까운 단기예보 시각의 값을 쓴다. */
internal fun currentWeather(
    ncst: KmaUltraSrtNcst,
    items: List<KmaVilageFcstItem>,
    now: Instant
): CurrentWeather {
    val nearest = items.minByOrNull { Duration.between(it.forecastTime, now).abs() }
    return CurrentWeather(
        observedAt = ncst.baseTime,
        condition = WeatherCondition.of(nearest?.sky, ncst.precipitationType),
        temperature = ncst.temperature,
        feelsLike = calculateFeelsLike(ncst.baseTime.kstMonth(), ncst.temperature, ncst.windSpeed, ncst.humidity)
    )
}

/**
 * 현재 정시부터 최대 [HOURLY_COUNT]시간. 예보에 없는 시각은 직전 시각의 예보로 채운다.
 * 직전 예보도 없는 앞쪽 시각(발표 직후)과 마지막 예보 이후는 담지 않는다.
 */
internal fun hourlyWeather(
    items: List<KmaVilageFcstItem>, now: Instant
): List<HourlyWeather> {
    val last = items.maxOfOrNull { it.forecastTime } ?: return emptyList()
    val start = now.truncatedTo(ChronoUnit.HOURS)
    val end = minOf(start.plus(HOURLY_COUNT - 1, ChronoUnit.HOURS), last)
    val byTime = items.associateBy { it.forecastTime }

    var previous = items.lastOrNull { it.forecastTime < start }
    return generateSequence(start) { it.plus(1, ChronoUnit.HOURS) }
        .takeWhile { it <= end }
        .mapNotNull { time ->
            byTime[time]?.let { previous = it }
            previous?.let { item ->
                HourlyWeather(
                    time = time,
                    condition = WeatherCondition.of(item.sky, item.precipitationType),
                    temperature = item.temperature,
                    feelsLike = calculateFeelsLike(time.kstMonth(), item.temperature, item.windSpeed, item.humidity)
                )
            }
        }
        .toList()
}

/**
 * [today]부터 날짜별 예보. 단기와 중기를 합친다.
 * [today]는 받는다. 응답의 오늘과 자르는 기준을 같은 값으로 두려고 (#215).
 *
 * 단기 최저·최고기온은 최신 발표에 없으면(지난 시각) 그날 첫 발표([dayStartItems])에서 채운다.
 * 날씨·강수확률은 최신 발표의 남은 시각만 본다. 지나간 새벽 비가 오늘 날씨를 덮지 않게.
 *
 * 단기에 그날 최저·최고기온이 모두 있으면(하루치가 온전하면) 단기를 쓴다.
 * 아니면(오늘 오후, 단기 마지막 반쪽 날 등) 항목별로 중기를 쓰고, 중기에 없으면 단기를 쓴다.
 * 모든 항목이 없는 날짜는 담지 않는다.
 */
internal fun dailyWeather(
    items: List<KmaVilageFcstItem>,
    dayStartItems: List<KmaVilageFcstItem>,
    midLand: KmaMidLandFcst?,
    midTa: KmaMidTa?,
    today: LocalDate
): List<WeatherSummary.Daily> {
    val shortByDate = items.groupBy { it.forecastTime.atZone(KST).toLocalDate() }
    val dayStartByDate = dayStartItems.groupBy { it.forecastTime.atZone(KST).toLocalDate() }
    val midLandByDate = midLand?.days.orEmpty().associateBy { it.date }
    val midTaByDate = midTa?.days.orEmpty().associateBy { it.date }

    return (shortByDate.keys + midLandByDate.keys + midTaByDate.keys)
        .filter { it >= today }
        .sorted()
        .mapNotNull { date ->
            val short = shortByDate[date]?.let { items ->
                shortDay(items, dayStartByDate[date].orEmpty())
            }
            val mid = midDay(
                date = date,
                land = midLandByDate[date],
                ta = midTaByDate[date]
            )
            val day = if (
                short != null && short.minTemperature != null && short.maxTemperature != null
            )
                short
            else WeatherSummary.Daily(
                date = date,
                condition = mid.condition ?: short?.condition,
                precipitationProbability = mid.precipitationProbability ?: short?.precipitationProbability,
                minTemperature = mid.minTemperature ?: short?.minTemperature,
                maxTemperature = mid.maxTemperature ?: short?.maxTemperature
            )
            day.takeUnless { it.isEmpty() }
        }
}

/**
 * 단기예보 하루치. 날씨는 그날 시각별 날씨 중 영향이 가장 큰 것, 강수확률은 가장 높은 값.
 * 최저·최고기온은 [items](최신 발표)에 없으면 [dayStart](그날 첫 발표)에서 가져온다.
 */
private fun shortDay(
    items: List<KmaVilageFcstItem>,
    dayStart: List<KmaVilageFcstItem>
): WeatherSummary.Daily = WeatherSummary.Daily(
    date = items.first().forecastTime.atZone(KST).toLocalDate(),
    condition = items.mapNotNull { WeatherCondition.of(it.sky, it.precipitationType) }.mostImpactful(),
    precipitationProbability = items.mapNotNull { it.precipitationProbability }.maxOrNull(),
    minTemperature = items.firstNotNullOfOrNull { it.minTemperature }
        ?: dayStart.firstNotNullOfOrNull { it.minTemperature },
    maxTemperature = items.firstNotNullOfOrNull { it.maxTemperature }
        ?: dayStart.firstNotNullOfOrNull { it.maxTemperature }
)

/** 중기예보 하루치. 오전·오후(3~7일) 또는 단일값(8~10일) 중 영향이 큰 날씨, 가장 높은 강수확률. */
private fun midDay(date: LocalDate, land: KmaMidLandFcstDay?, ta: KmaMidTaDay?): WeatherSummary.Daily =
    WeatherSummary.Daily(
        date = date,
        condition = listOfNotNull(
            land?.amWeather,
            land?.pmWeather,
            land?.weather
        ).filter { it.isNotBlank() }
            .map { WeatherCondition.of(MidLandWeatherType.fromKmaText(it)) }
            .mostImpactful(),
        precipitationProbability = listOfNotNull(
            land?.amPrecipProb,
            land?.pmPrecipProb,
            land?.precipProb
        ).maxOrNull(),
        minTemperature = ta?.minTemperature?.toDouble(),
        maxTemperature = ta?.maxTemperature?.toDouble()
    )

private fun WeatherSummary.Daily.isEmpty(): Boolean =
    condition == null && precipitationProbability == null && minTemperature == null && maxTemperature == null

private fun Instant.kstMonth(): Int = atZone(KST).monthValue
