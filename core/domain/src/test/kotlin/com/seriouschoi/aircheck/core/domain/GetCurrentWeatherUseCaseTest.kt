package com.seriouschoi.aircheck.core.domain

import com.seriouschoi.aircheck.core.domain.exception.LocationNotFoundException
import com.seriouschoi.aircheck.core.domain.model.BjdLocation
import com.seriouschoi.aircheck.core.domain.model.kma.KmaUltraSrtNcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaVilageFcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaVilageFcstItem
import com.seriouschoi.aircheck.core.domain.model.kma.PrecipitationType
import com.seriouschoi.aircheck.core.domain.model.kma.SkyCondition
import com.seriouschoi.aircheck.core.domain.model.weather.WeatherCondition
import com.seriouschoi.aircheck.core.domain.port.BjdPort
import com.seriouschoi.aircheck.core.domain.port.KmaRawWeatherPort
import com.seriouschoi.aircheck.core.domain.usecase.GetCurrentWeatherUseCase
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** 현재 날씨 API 계약 (#224). 날씨상태 규칙 자체는 GetWeatherSummaryUseCaseTest가 본다 */
class GetCurrentWeatherUseCaseTest {

    private val kmaPort = mockk<KmaRawWeatherPort>()

    @Test
    fun `기온은 초단기실황, 하늘상태는 단기예보로 만든다`() {
        givenNcst(PrecipitationType.NONE)
        every { kmaPort.getVilageFcst(any()) } returns Result.success(vilage(SkyCondition.CLEAR))

        val current = useCase(found = true).execute(LAT, LNG, NOW).getOrThrow()

        assertEquals(2.0, current.temperature)
        assertEquals(WeatherCondition.CLEAR, current.condition)
    }

    @Test
    fun `초단기실황이 실패하면 실패한다`() {
        every { kmaPort.getUltraSrtNcst(any()) } returns Result.failure(RuntimeException())
        every { kmaPort.getVilageFcst(any()) } returns Result.success(vilage(SkyCondition.CLEAR))

        assertTrue(useCase(found = true).execute(LAT, LNG, NOW).isFailure)
    }

    @Test
    fun `단기예보만 실패하면 기온은 채우고, 비·눈이 아니면 날씨상태는 null이다`() {
        every { kmaPort.getVilageFcst(any()) } returns Result.failure(RuntimeException())

        givenNcst(PrecipitationType.NONE)
        val clear = useCase(found = true).execute(LAT, LNG, NOW).getOrThrow()
        givenNcst(PrecipitationType.RAIN)
        val rain = useCase(found = true).execute(LAT, LNG, NOW).getOrThrow()

        assertEquals(2.0, clear.temperature)
        assertNull(clear.condition)
        assertEquals(WeatherCondition.RAIN, rain.condition)
    }

    @Test
    fun `법정동을 찾지 못하면 기상청을 부르지 않고 LocationNotFoundException으로 실패한다`() {
        val result = useCase(found = false).execute(LAT, LNG, NOW)

        assertTrue(result.exceptionOrNull() is LocationNotFoundException)
        verify(exactly = 0) { kmaPort.getUltraSrtNcst(any()) }
        verify(exactly = 0) { kmaPort.getVilageFcst(any()) }
    }

    private fun givenNcst(type: PrecipitationType) {
        every { kmaPort.getUltraSrtNcst(any()) } returns Result.success(ncst(type))
    }

    private fun useCase(found: Boolean): GetCurrentWeatherUseCase {
        val bjdPort = mockk<BjdPort>()
        every { bjdPort.locate(any(), any()) } returns if (found) {
            BjdLocation(
                name = "역삼동", doCode = 1100000000L, sigunguCode = 1168000000L, lat = LAT, lng = LNG
            )
        } else {
            null
        }
        return GetCurrentWeatherUseCase(bjdPort = bjdPort, kmaRawWeatherPort = kmaPort)
    }

    private companion object {
        const val LAT = 37.5
        const val LNG = 127.0
        val KST: ZoneId = ZoneId.of("Asia/Seoul")

        /** 2026-12-13 10:30 KST */
        val NOW: Instant = LocalDateTime.of(2026, 12, 13, 10, 30).atZone(KST).toInstant()

        fun kst(hour: Int): Instant =
            LocalDateTime.of(2026, 12, 13, hour, 0).atZone(KST).toInstant()

        fun ncst(precipitationType: PrecipitationType) = KmaUltraSrtNcst(
            baseTime = kst(10), temperature = 2.0, precipitation1h = null,
            windEastWest = null, windNorthSouth = null, humidity = 50,
            precipitationType = precipitationType, windDirection = null, windSpeed = 2.0
        )

        fun vilage(sky: SkyCondition) = KmaVilageFcst(
            baseTime = kst(5),
            items = listOf(
                KmaVilageFcstItem(
                    forecastTime = kst(10), temperature = 0.0,
                    minTemperature = null, maxTemperature = null,
                    sky = sky, precipitationType = PrecipitationType.NONE,
                    precipitationProbability = 0, precipitation = null, snowfall = null,
                    humidity = 50, windSpeed = 2.0, windDirection = null,
                    windEastWest = null, windNorthSouth = null, waveHeight = null
                )
            )
        )
    }
}
