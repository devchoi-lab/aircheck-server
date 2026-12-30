package com.seriouschoi.aircheck.core.domain.usecase

import com.seriouschoi.aircheck.core.domain.exception.LocationNotFoundException
import com.seriouschoi.aircheck.core.domain.mapper.hourlyWeather
import com.seriouschoi.aircheck.core.domain.model.weather.HourlyForecast
import com.seriouschoi.aircheck.core.domain.model.weather.KST
import com.seriouschoi.aircheck.core.domain.port.BjdPort
import com.seriouschoi.aircheck.core.domain.port.KmaRawWeatherPort
import jakarta.inject.Inject
import jakarta.inject.Named
import java.time.Instant

/**
 * 시간별 예보만 만든다. 앱 이벤트 날씨가 일정의 위치마다 부른다 (#228)
 *
 * - 날씨 요약과 같은 단기예보 조회로 같은 규칙([hourlyWeather])을 쓴다.
 *   요약 화면의 시간별 예보와 어긋나지 않는다
 * - 단기예보는 격자·발표시각 키로 캐시되고 요약과 키가 같다
 */
@Named
class GetHourlyForecastUseCase @Inject constructor(
    private val bjdPort: BjdPort,
    private val kmaRawWeatherPort: KmaRawWeatherPort
) {
    /**
     * 법정동을 찾지 못하면 [LocationNotFoundException]으로 실패한다.
     * 단기예보가 이 API의 전부라서 단기예보가 실패하면 실패한다.
     *
     * @param now 기준 시각. 테스트에서 고정하려고 받는다.
     */
    fun execute(lat: Double, lng: Double, now: Instant = Instant.now()): Result<HourlyForecast> {
        val location = bjdPort.locate(lat, lng)
            ?: return Result.failure(LocationNotFoundException(lat, lng))

        return kmaRawWeatherPort.getVilageFcst(location).map { vilage ->
            HourlyForecast(
                timeZone = KST,
                today = now.atZone(KST).toLocalDate(),
                hourly = hourlyWeather(vilage.items, now)
            )
        }
    }
}
