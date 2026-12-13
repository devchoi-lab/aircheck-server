package com.seriouschoi.aircheck.core.domain.usecase

import com.seriouschoi.aircheck.core.domain.calc.calculateFeelsLike
import com.seriouschoi.aircheck.core.domain.exception.LocationNotFoundException
import com.seriouschoi.aircheck.core.domain.model.air.AirQuality
import com.seriouschoi.aircheck.core.domain.model.air.worstGrade
import com.seriouschoi.aircheck.core.domain.model.error.DataErrorTarget
import com.seriouschoi.aircheck.core.domain.model.error.toDataError
import com.seriouschoi.aircheck.core.domain.model.weather.WeatherCondition
import com.seriouschoi.aircheck.core.domain.model.weather.WeatherSummary
import com.seriouschoi.aircheck.core.domain.model.weather.mostImpactful
import com.seriouschoi.aircheck.core.domain.model.kma.*
import com.seriouschoi.aircheck.core.domain.port.AirQualityPort
import com.seriouschoi.aircheck.core.domain.port.BjdPort
import com.seriouschoi.aircheck.core.domain.port.KmaRawWeatherPort
import jakarta.inject.Inject
import jakarta.inject.Named
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 기상청 원본과 대기질로 날씨 요약을 만든다. (#184)
 *
 * 기상청 원본 Port([KmaRawWeatherPort])를 받아 여기서 조합한다.
 */
@Named
class GetWeatherSummaryUseCase @Inject constructor(
    private val bjdPort: BjdPort,
    private val kmaRawWeatherPort: KmaRawWeatherPort,
    private val airQualityPort: AirQualityPort
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /**
     * 법정동을 찾지 못하면 어떤 API도 호출하지 않고 [LocationNotFoundException]으로 실패한다.
     * 법정동을 찾은 뒤 외부 조회 6개는 서로 기다리지 않아 병렬로 부른다 (#196).
     * 캐시가 비었을 때 시간이 합산되지 않고 가장 느린 조회만큼 걸린다.
     * 법정동을 찾은 뒤에는 항목별 실패를 [com.seriouschoi.aircheck.core.domain.model.weather.WeatherSummary.errors]에 담고 나머지 항목은 채운다.
     *
     * @param now 기준 시각. 테스트에서 고정하려고 받는다.
     */
    fun execute(lat: Double, lng: Double, now: Instant = Instant.now()): Result<WeatherSummary> {
        val location = bjdPort.locate(lat, lng)
            ?: return Result.failure(LocationNotFoundException(lat, lng))

        val today = now.atZone(KST).toLocalDate()
        // Port는 블로킹 호출이라 IO 디스패처에서 돌린다.
        // 요청 스레드는 runBlocking으로 여섯 조회가 끝날 때까지만 기다린다.
        val fetched = runBlocking(Dispatchers.IO) {
            val ncst = async { kmaRawWeatherPort.getUltraSrtNcst(location) }
            val vilage = async { kmaRawWeatherPort.getVilageFcst(location) }
            val vilageOfDay = async { kmaRawWeatherPort.getVilageFcstOfDay(location, today) }
            val midLand = async { kmaRawWeatherPort.getMidLandFcst(location) }
            val midTa = async { kmaRawWeatherPort.getMidTa(location) }
            val air = async { airQualityPort.getAirQuality(location.lat, location.lng) }
            Fetched(
                ncst.await(), vilage.await(), vilageOfDay.await(),
                midLand.await(), midTa.await(), air.await()
            )
        }
        val (ncst, vilage, vilageOfDay, midLand, midTa, air) = fetched

        val errors = listOfNotNull(
            ncst.toDataError(DataErrorTarget.ULTRA_SRT_NCST, log, "초단기실황 조회 실패 (lat=$lat, lng=$lng)"),
            vilage.toDataError(DataErrorTarget.VILAGE_FCST, log, "단기예보 조회 실패 (lat=$lat, lng=$lng)"),
            vilageOfDay.toDataError(
                DataErrorTarget.VILAGE_FCST_OF_DAY, log,
                "오늘 단기예보 조회 실패 (lat=$lat, lng=$lng)"
            ),
            midLand.toDataError(DataErrorTarget.MID_LAND_FORECAST, log, "중기육상예보 조회 실패 (lat=$lat, lng=$lng)"),
            midTa.toDataError(DataErrorTarget.MID_TA_FORECAST, log, "중기기온예보 조회 실패 (lat=$lat, lng=$lng)"),
            air.toDataError(DataErrorTarget.AIR_QUALITY, log, "대기질 조회 실패 (lat=$lat, lng=$lng)")
        )

        val forecastItems = vilage.getOrNull()?.items.orEmpty()
        return Result.success(
            WeatherSummary(
                locationName = location.name,
                current = ncst.getOrNull()?.let { currentWeather(it, forecastItems, now) },
                airQuality = air.getOrNull()?.worstGrade(),
                hourly = hourlyWeather(forecastItems, now),
                daily = dailyWeather(
                    items = forecastItems,
                    dayStartItems = vilageOfDay.getOrNull()?.items.orEmpty(),
                    midLand = midLand.getOrNull(),
                    midTa = midTa.getOrNull(),
                    now = now
                ),
                errors = errors
            )
        )
    }
}

private val KST: ZoneId = ZoneId.of("Asia/Seoul")

/** 병렬로 받은 외부 조회 결과. 각각 실패해도 나머지는 채운다. */
private data class Fetched(
    val ncst: Result<KmaUltraSrtNcst>,
    val vilage: Result<KmaVilageFcst>,
    val vilageOfDay: Result<KmaVilageFcst>,
    val midLand: Result<KmaMidLandFcst>,
    val midTa: Result<KmaMidTa>,
    val air: Result<AirQuality>
)

/** 시간별 예보 개수 (현재 시각 포함) */
private const val HOURLY_COUNT = 48L

/** 강수형태는 실황, 하늘상태는 실황에 없어서 현재와 가장 가까운 단기예보 시각의 값을 쓴다. */
private fun currentWeather(
    ncst: KmaUltraSrtNcst,
    items: List<KmaVilageFcstItem>,
    now: Instant
): WeatherSummary.Current {
    val nearest = items.minByOrNull { Duration.between(it.forecastTime, now).abs() }
    return WeatherSummary.Current(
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
private fun hourlyWeather(
    items: List<KmaVilageFcstItem>, now: Instant
): List<WeatherSummary.Hourly> {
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
                WeatherSummary.Hourly(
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
 * 오늘부터 날짜별 예보. 단기와 중기를 합친다.
 *
 * 단기 최저·최고기온은 최신 발표에 없으면(지난 시각) 그날 첫 발표([dayStartItems])에서 채운다.
 * 날씨·강수확률은 최신 발표의 남은 시각만 본다. 지나간 새벽 비가 오늘 날씨를 덮지 않게.
 *
 * 단기에 그날 최저·최고기온이 모두 있으면(하루치가 온전하면) 단기를 쓴다.
 * 아니면(오늘 오후, 단기 마지막 반쪽 날 등) 항목별로 중기를 쓰고, 중기에 없으면 단기를 쓴다.
 * 모든 항목이 없는 날짜는 담지 않는다.
 */
private fun dailyWeather(
    items: List<KmaVilageFcstItem>,
    dayStartItems: List<KmaVilageFcstItem>,
    midLand: KmaMidLandFcst?,
    midTa: KmaMidTa?,
    now: Instant
): List<WeatherSummary.Daily> {
    val today = now.atZone(KST).toLocalDate()
    val shortByDate = items.groupBy { it.forecastTime.atZone(KST).toLocalDate() }
    val dayStartByDate = dayStartItems.groupBy { it.forecastTime.atZone(KST).toLocalDate() }
    val midLandByDate = midLand?.days.orEmpty().associateBy { it.date }
    val midTaByDate = midTa?.days.orEmpty().associateBy { it.date }

    return (shortByDate.keys + midLandByDate.keys + midTaByDate.keys)
        .filter { it >= today }
        .sorted()
        .mapNotNull { date ->
            val short = shortByDate[date]?.let { it: List<KmaVilageFcstItem> ->
                shortDay(it, dayStartByDate[date].orEmpty())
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
