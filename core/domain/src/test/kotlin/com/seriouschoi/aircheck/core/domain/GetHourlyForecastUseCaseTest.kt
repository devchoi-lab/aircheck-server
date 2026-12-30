package com.seriouschoi.aircheck.core.domain

import com.seriouschoi.aircheck.core.domain.exception.LocationNotFoundException
import com.seriouschoi.aircheck.core.domain.model.BjdLocation
import com.seriouschoi.aircheck.core.domain.model.kma.KmaVilageFcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaVilageFcstItem
import com.seriouschoi.aircheck.core.domain.model.kma.PrecipitationType
import com.seriouschoi.aircheck.core.domain.model.kma.SkyCondition
import com.seriouschoi.aircheck.core.domain.port.BjdPort
import com.seriouschoi.aircheck.core.domain.port.KmaRawWeatherPort
import com.seriouschoi.aircheck.core.domain.usecase.GetHourlyForecastUseCase
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** 시간별 예보 API 계약 (#228). 시간별 예보 규칙 자체는 GetWeatherSummaryUseCaseTest가 본다 */
class GetHourlyForecastUseCaseTest {

    private val kmaPort = mockk<KmaRawWeatherPort>()

    @Test
    fun `현재 정시부터 시간별 예보와 예보 지역 시간대·오늘 날짜를 준다`() {
        every { kmaPort.getVilageFcst(any()) } returns Result.success(vilage(10, 11, 12))

        val forecast = useCase(found = true).execute(LAT, LNG, NOW).getOrThrow()

        assertEquals(KST, forecast.timeZone)
        assertEquals(LocalDate.of(2026, 12, 13), forecast.today)
        assertEquals(listOf(kst(10), kst(11), kst(12)), forecast.hourly.map { it.time })
    }

    @Test
    fun `단기예보가 실패하면 실패한다`() {
        every { kmaPort.getVilageFcst(any()) } returns Result.failure(RuntimeException())

        assertTrue(useCase(found = true).execute(LAT, LNG, NOW).isFailure)
    }

    @Test
    fun `법정동을 찾지 못하면 기상청을 부르지 않고 LocationNotFoundException으로 실패한다`() {
        val result = useCase(found = false).execute(LAT, LNG, NOW)

        assertTrue(result.exceptionOrNull() is LocationNotFoundException)
        verify(exactly = 0) { kmaPort.getVilageFcst(any()) }
    }

    private fun useCase(found: Boolean): GetHourlyForecastUseCase {
        val bjdPort = mockk<BjdPort>()
        every { bjdPort.locate(any(), any()) } returns if (found) {
            BjdLocation(
                name = "역삼동", doCode = 1100000000L, sigunguCode = 1168000000L, lat = LAT, lng = LNG
            )
        } else {
            null
        }
        return GetHourlyForecastUseCase(bjdPort = bjdPort, kmaRawWeatherPort = kmaPort)
    }

    private companion object {
        const val LAT = 37.5
        const val LNG = 127.0
        val KST: ZoneId = ZoneId.of("Asia/Seoul")

        /** 2026-12-13 10:30 KST */
        val NOW: Instant = LocalDateTime.of(2026, 12, 13, 10, 30).atZone(KST).toInstant()

        fun kst(hour: Int): Instant =
            LocalDateTime.of(2026, 12, 13, hour, 0).atZone(KST).toInstant()

        fun vilage(vararg hours: Int) = KmaVilageFcst(
            baseTime = kst(5),
            items = hours.map { hour ->
                KmaVilageFcstItem(
                    forecastTime = kst(hour), temperature = 0.0,
                    minTemperature = null, maxTemperature = null,
                    sky = SkyCondition.CLEAR, precipitationType = PrecipitationType.NONE,
                    precipitationProbability = 0, precipitation = null, snowfall = null,
                    humidity = 50, windSpeed = 2.0, windDirection = null,
                    windEastWest = null, windNorthSouth = null, waveHeight = null
                )
            }
        )
    }
}
