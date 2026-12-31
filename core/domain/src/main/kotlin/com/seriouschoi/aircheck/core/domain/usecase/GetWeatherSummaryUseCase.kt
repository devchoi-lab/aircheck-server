package com.seriouschoi.aircheck.core.domain.usecase

import com.seriouschoi.aircheck.core.domain.exception.LocationNotFoundException
import com.seriouschoi.aircheck.core.domain.mapper.currentWeather
import com.seriouschoi.aircheck.core.domain.mapper.dailyWeather
import com.seriouschoi.aircheck.core.domain.mapper.hourlyWeather
import com.seriouschoi.aircheck.core.domain.model.air.AirQuality
import com.seriouschoi.aircheck.core.domain.model.air.measurements
import com.seriouschoi.aircheck.core.domain.model.air.worstMeasurement
import com.seriouschoi.aircheck.core.domain.model.error.DataErrorTarget
import com.seriouschoi.aircheck.core.domain.model.error.DataError
import com.seriouschoi.aircheck.core.domain.model.error.toDataError
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidLandFcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidTa
import com.seriouschoi.aircheck.core.domain.model.kma.KmaUltraSrtNcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaVilageFcst
import com.seriouschoi.aircheck.core.domain.model.weather.KST
import com.seriouschoi.aircheck.core.domain.model.weather.WeatherSummary
import com.seriouschoi.aircheck.core.domain.port.AirQualityPort
import com.seriouschoi.aircheck.core.domain.port.BjdPort
import com.seriouschoi.aircheck.core.domain.port.KmaRawWeatherPort
import jakarta.inject.Inject
import jakarta.inject.Named
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory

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

        val errors = dataErrors(fetched, lat, lng)

        val forecastItems = fetched.vilage.getOrNull()?.items.orEmpty()
        return Result.success(
            WeatherSummary(
                locationName = location.name,
                timeZone = KST,
                today = today,
                current = fetched.ncst.getOrNull()?.let { currentWeather(it, forecastItems, now) },
                airQuality = fetched.air.getOrNull()?.let {
                    WeatherSummary.Air(it.worstMeasurement(), it.measurements())
                },
                hourly = hourlyWeather(forecastItems, now),
                daily = dailyWeather(
                    items = forecastItems,
                    dayStartItems = fetched.vilageOfDay.getOrNull()?.items.orEmpty(),
                    midLand = fetched.midLand.getOrNull(),
                    midTa = fetched.midTa.getOrNull(),
                    today = today
                ),
                errors = errors
            )
        )
    }

    /** 조회마다 실패한 것만 [DataError]로 모은다. 실패 로그도 여기서 남긴다. */
    private fun dataErrors(
        fetched: Fetched,
        lat: Double,
        lng: Double
    ): List<DataError> = listOfNotNull(
        fetched.ncst.toDataError(
            DataErrorTarget.ULTRA_SRT_NCST, log,
            "초단기실황 조회 실패 (lat=$lat, lng=$lng)"
        ),
        fetched.vilage.toDataError(
            DataErrorTarget.VILAGE_FCST, log,
            "단기예보 조회 실패 (lat=$lat, lng=$lng)"
        ),
        fetched.vilageOfDay.toDataError(
            DataErrorTarget.VILAGE_FCST_OF_DAY, log,
            "오늘 단기예보 조회 실패 (lat=$lat, lng=$lng)"
        ),
        fetched.midLand.toDataError(
            DataErrorTarget.MID_LAND_FORECAST, log,
            "중기육상예보 조회 실패 (lat=$lat, lng=$lng)"
        ),
        fetched.midTa.toDataError(
            DataErrorTarget.MID_TA_FORECAST, log,
            "중기기온예보 조회 실패 (lat=$lat, lng=$lng)"
        ),
        fetched.air.toDataError(
            DataErrorTarget.AIR_QUALITY, log,
            "대기질 조회 실패 (lat=$lat, lng=$lng)"
        )
    )
}

/** 병렬로 받은 외부 조회 결과. 각각 실패해도 나머지는 채운다. */
private data class Fetched(
    val ncst: Result<KmaUltraSrtNcst>,
    val vilage: Result<KmaVilageFcst>,
    val vilageOfDay: Result<KmaVilageFcst>,
    val midLand: Result<KmaMidLandFcst>,
    val midTa: Result<KmaMidTa>,
    val air: Result<AirQuality>
)
