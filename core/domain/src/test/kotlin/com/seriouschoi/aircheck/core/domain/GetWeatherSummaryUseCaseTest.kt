package com.seriouschoi.aircheck.core.domain

import com.seriouschoi.aircheck.core.domain.model.air.AirMeasurement
import com.seriouschoi.aircheck.core.domain.model.air.AirPollutant
import com.seriouschoi.aircheck.core.domain.model.air.AirMeasurementStatus
import com.seriouschoi.aircheck.core.domain.model.air.AirQuality
import com.seriouschoi.aircheck.core.domain.model.air.PollutantData
import com.seriouschoi.aircheck.core.domain.model.BjdLocation
import com.seriouschoi.aircheck.core.domain.model.error.DataErrorTarget
import com.seriouschoi.aircheck.core.domain.model.kma.PrecipitationType
import com.seriouschoi.aircheck.core.domain.model.kma.SkyCondition
import com.seriouschoi.aircheck.core.domain.model.weather.WeatherCondition
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidLandFcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidLandFcstDay
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidTa
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidTaDay
import com.seriouschoi.aircheck.core.domain.model.kma.KmaUltraSrtNcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaVilageFcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaVilageFcstItem
import com.seriouschoi.aircheck.core.domain.port.AirQualityPort
import com.seriouschoi.aircheck.core.domain.port.BjdPort
import com.seriouschoi.aircheck.core.domain.port.KmaRawWeatherPort
import com.seriouschoi.aircheck.core.domain.usecase.GetWeatherSummaryUseCase
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class GetWeatherSummaryUseCaseTest {

    @Test
    fun `한 항목이 실패하면 그 항목만 비우고 errors에 담는다`() {
        val result = createUseCase(ncst = Result.failure(RuntimeException())).execute(LAT, LNG, NOW).getOrThrow()

        assertNull(result.current, "초단기실황이 실패했으니 현재 날씨는 비어야 합니다.")
        assertEquals(listOf(DataErrorTarget.ULTRA_SRT_NCST), result.errors.map { it.target })
        assertEquals("역삼동", result.locationName)
        assertNotNull(result.airQuality, "대기질은 성공했으니 채워져야 합니다.")
        assertEquals(true, result.hourly.isNotEmpty(), "단기예보는 성공했으니 시간별 예보가 있어야 합니다.")
    }

    @Test
    fun `current는 강수형태를 실황에서, 하늘상태를 가장 가까운 단기예보에서 가져온다`() {
        val result = createUseCase(
            ncst = Result.success(ncst(PrecipitationType.NONE)),
            vilage = Result.success(
                KmaVilageFcst(
                    baseTime = kst(13, 5),
                    items = listOf(
                        item(kst(13, 10), sky = SkyCondition.CLEAR),
                        item(kst(13, 11), sky = SkyCondition.OVERCAST)
                    )
                )
            )
        ).execute(LAT, LNG, NOW).getOrThrow()

        // 10:30 기준 10시(맑음)와 11시(흐림)가 같은 거리라 앞의 10시를 쓴다.
        assertEquals(WeatherCondition.CLEAR, result.current?.condition)
    }

    @Test
    fun `hourly는 현재 정시부터, 예보가 없는 시각은 직전 예보로 채운다`() {
        val result = createUseCase(
            vilage = Result.success(
                KmaVilageFcst(
                    baseTime = kst(13, 5),
                    items = listOf(
                        item(kst(13, 9), temperature = 1.0),
                        item(kst(13, 12), temperature = 4.0)
                    )
                )
            )
        ).execute(LAT, LNG, NOW).getOrThrow()

        // 10:30 → 10시부터. 10·11시는 9시 예보로 채운다. 마지막 예보(12시) 이후는 담지 않는다.
        assertEquals(listOf(kst(13, 10), kst(13, 11), kst(13, 12)), result.hourly.map { it.time })
        assertEquals(listOf(1.0, 1.0, 4.0), result.hourly.map { it.temperature })
    }

    @Test
    fun `daily는 하루치가 온전한 날은 단기, 아니면 중기를 쓴다`() {
        val result = createUseCase(
            vilage = Result.success(
                KmaVilageFcst(
                    baseTime = kst(13, 5),
                    items = listOf(
                        // 14일: 최저·최고가 모두 있어 단기 사용
                        item(kst(14, 6), minTemperature = -3.0, precipitationProbability = 20),
                        item(kst(14, 15), maxTemperature = 5.0, precipitationType = PrecipitationType.SNOW),
                        // 16일: 최고만 있는 반쪽 날 → 중기 사용
                        item(kst(16, 0), sky = SkyCondition.CLEAR),
                        item(kst(16, 15), maxTemperature = 9.0)
                    )
                )
            ),
            midLand = Result.success(
                KmaMidLandFcst(
                    baseTime = kst(12, 18), regId = "11B00000",
                    days = listOf(
                        KmaMidLandFcstDay(
                            date = LocalDate.of(2026, 12, 16),
                            amPrecipProb = 30, pmPrecipProb = 60,
                            amWeather = "흐리고 비", pmWeather = "구름많고 눈",
                            precipProb = null, weather = null
                        )
                    )
                )
            ),
            midTa = Result.success(
                KmaMidTa(
                    baseTime = kst(12, 18), regId = "11B10101",
                    days = listOf(KmaMidTaDay(LocalDate.of(2026, 12, 16), minTemperature = -1, maxTemperature = 7))
                )
            )
        ).execute(LAT, LNG, NOW).getOrThrow()

        val dec14 = result.daily.single { it.date == LocalDate.of(2026, 12, 14) }
        assertEquals(-3.0 to 5.0, dec14.minTemperature to dec14.maxTemperature)
        assertEquals(WeatherCondition.SNOW, dec14.condition, "단기 시각 중 눈이 있으면 그날은 눈이어야 합니다.")

        val dec16 = result.daily.single { it.date == LocalDate.of(2026, 12, 16) }
        assertEquals(-1.0 to 7.0, dec16.minTemperature to dec16.maxTemperature, "반쪽 날은 중기기온을 써야 합니다.")
        assertEquals(WeatherCondition.SNOW, dec16.condition, "오전 비와 오후 눈 중 눈이 영향이 더 큽니다.")
        assertEquals(60, dec16.precipitationProbability, "오전·오후 중 높은 강수확률이어야 합니다.")
    }

    @Test
    fun `오늘 minTemperature·maxTemperature는 최신 발표에 없으면 첫 발표에서, condition은 최신 발표에서 가져온다`() {
        val result = createUseCase(
            // 08시 발표: 오늘 06시(최저)가 지나 빠져 있다
            vilage = Result.success(
                KmaVilageFcst(
                    baseTime = kst(13, 8),
                    items = listOf(
                        item(kst(13, 11), sky = SkyCondition.CLEAR),
                        item(kst(13, 15), maxTemperature = 5.0, sky = SkyCondition.CLEAR)
                    )
                )
            ),
            // 전날 23시 발표: 오늘 00시부터
            vilageOfDay = Result.success(
                KmaVilageFcst(
                    baseTime = kst(12, 23),
                    items = listOf(
                        item(kst(13, 3), precipitationType = PrecipitationType.RAIN),
                        item(kst(13, 6), minTemperature = -4.0),
                        item(kst(13, 15), maxTemperature = 3.0)
                    )
                )
            )
        ).execute(LAT, LNG, NOW).getOrThrow()

        val today = result.daily.single { it.date == LocalDate.of(2026, 12, 13) }
        assertEquals(-4.0, today.minTemperature, "최저는 그날 첫 발표에서 채워야 합니다.")
        assertEquals(5.0, today.maxTemperature, "최신 발표에 있는 최고는 최신 값을 써야 합니다.")
        assertEquals(
            WeatherCondition.CLEAR, today.condition,
            "지나간 새벽 비가 오늘 날씨를 덮으면 안 됩니다."
        )
    }

    @Test
    fun `airQuality의 worst는 가장 나쁜 등급, 같으면 더 유독한 물질이다`() {
        val result = createUseCase(
            air = Result.success(airQuality(pm10Grade = 3, pm25Grade = 2, o3Grade = 3))
        ).execute(LAT, LNG, NOW).getOrThrow()

        assertEquals(
            AirMeasurement(AirPollutant.PM10, value = 50.0, grade = 3),
            result.airQuality?.worst
        )
    }

    @Test
    fun `airQuality의 measurements는 물질을 모두 담고, 없는 value와 grade는 null이다`() {
        val result = createUseCase(
            air = Result.success(airQuality(pm10Grade = 2, pm25Grade = null, o3Grade = 1))
        ).execute(LAT, LNG, NOW).getOrThrow()

        assertEquals(
            listOf(
                AirMeasurement(AirPollutant.PM25, value = 20.0, grade = null),
                AirMeasurement(AirPollutant.PM10, value = 50.0, grade = 2),
                AirMeasurement(AirPollutant.O3, value = 0.03, grade = 1),
                AirMeasurement(AirPollutant.NO2, value = null, grade = null),
                AirMeasurement(AirPollutant.SO2, value = null, grade = null),
                AirMeasurement(AirPollutant.CO, value = null, grade = null)
            ),
            result.airQuality?.measurements
        )
    }

    /** 기본값은 모두 정상인 상태이고, 각 테스트는 확인하려는 조건만 바꿔서 넘긴다. */
    @Test
    fun `외부 조회 6개는 동시에 진행된다`() {
        // 여섯 조회가 모두 시작돼야 열리는 문. 순서대로 부르면 첫 조회가 문 앞에서 끝내 못 지나간다.
        val gate = CountDownLatch(6)
        fun <T> whenAllStarted(value: T): T {
            gate.countDown()
            check(gate.await(5, TimeUnit.SECONDS)) {
                "외부 조회가 동시에 진행되지 않았습니다."
            }
            return value
        }

        val kmaPort = mockk<KmaRawWeatherPort>()
        every { kmaPort.getUltraSrtNcst(any()) } answers {
            whenAllStarted(Result.success(ncst(PrecipitationType.NONE)))
        }
        every { kmaPort.getVilageFcst(any()) } answers {
            whenAllStarted(Result.success(KmaVilageFcst(kst(13, 5), emptyList())))
        }
        every { kmaPort.getVilageFcstOfDay(any(), any()) } answers {
            whenAllStarted(Result.success(KmaVilageFcst(kst(12, 23), emptyList())))
        }
        every { kmaPort.getMidLandFcst(any()) } answers {
            whenAllStarted(Result.success(KmaMidLandFcst(kst(12, 18), "11B00000", emptyList())))
        }
        every { kmaPort.getMidTa(any()) } answers {
            whenAllStarted(Result.success(KmaMidTa(kst(12, 18), "11B10101", emptyList())))
        }
        val airPort = mockk<AirQualityPort>()
        every { airPort.getAirQuality(any(), any()) } answers {
            whenAllStarted(Result.success(airQuality(pm10Grade = 1)))
        }

        val result = GetWeatherSummaryUseCase(bjdPort(), kmaPort, airPort)
            .execute(LAT, LNG, NOW).getOrThrow()

        assertEquals(emptyList<DataErrorTarget>(), result.errors.map { it.target })
    }

    private fun createUseCase(
        ncst: Result<KmaUltraSrtNcst> = Result.success(ncst(PrecipitationType.NONE)),
        vilage: Result<KmaVilageFcst> = Result.success(KmaVilageFcst(kst(13, 5), listOf(item(kst(13, 10))))),
        vilageOfDay: Result<KmaVilageFcst> =
            Result.success(KmaVilageFcst(kst(12, 23), emptyList())),
        midLand: Result<KmaMidLandFcst> = Result.success(KmaMidLandFcst(kst(12, 18), "11B00000", emptyList())),
        midTa: Result<KmaMidTa> = Result.success(KmaMidTa(kst(12, 18), "11B10101", emptyList())),
        air: Result<AirQuality> = Result.success(airQuality(pm10Grade = 1))
    ): GetWeatherSummaryUseCase {
        val kmaPort = mockk<KmaRawWeatherPort>()
        every { kmaPort.getUltraSrtNcst(any()) } returns ncst
        every { kmaPort.getVilageFcst(any()) } returns vilage
        every { kmaPort.getVilageFcstOfDay(any(), any()) } returns vilageOfDay
        every { kmaPort.getMidLandFcst(any()) } returns midLand
        every { kmaPort.getMidTa(any()) } returns midTa

        val airPort = mockk<AirQualityPort>()
        every { airPort.getAirQuality(any(), any()) } returns air

        return GetWeatherSummaryUseCase(
            bjdPort = bjdPort(),
            kmaRawWeatherPort = kmaPort,
            airQualityPort = airPort
        )
    }

    private fun bjdPort(): BjdPort = mockk<BjdPort>().also {
        every { it.locate(any(), any()) } returns BjdLocation(
            name = "역삼동", doCode = 1100000000L, sigunguCode = 1168000000L, lat = LAT, lng = LNG
        )
    }

    private companion object {
        const val LAT = 37.5
        const val LNG = 127.0
        val KST: ZoneId = ZoneId.of("Asia/Seoul")

        /** 2026-12-13 10:30 KST */
        val NOW: Instant = LocalDateTime.of(2026, 12, 13, 10, 30).atZone(KST).toInstant()

        fun kst(day: Int, hour: Int): Instant = LocalDateTime.of(2026, 12, day, hour, 0).atZone(KST).toInstant()

        fun ncst(precipitationType: PrecipitationType) = KmaUltraSrtNcst(
            baseTime = kst(13, 10), temperature = 2.0, precipitation1h = null,
            windEastWest = null, windNorthSouth = null, humidity = 50,
            precipitationType = precipitationType, windDirection = null, windSpeed = 2.0
        )

        fun item(
            time: Instant,
            temperature: Double? = 0.0,
            minTemperature: Double? = null,
            maxTemperature: Double? = null,
            sky: SkyCondition? = SkyCondition.OVERCAST,
            precipitationType: PrecipitationType? = PrecipitationType.NONE,
            precipitationProbability: Int? = 0
        ) = KmaVilageFcstItem(
            forecastTime = time, temperature = temperature,
            minTemperature = minTemperature, maxTemperature = maxTemperature,
            sky = sky, precipitationType = precipitationType, precipitationProbability = precipitationProbability,
            precipitation = null, snowfall = null, humidity = 50, windSpeed = 2.0, windDirection = null,
            windEastWest = null, windNorthSouth = null, waveHeight = null
        )

        fun airQuality(pm10Grade: Int?, pm25Grade: Int? = null, o3Grade: Int? = null) = AirQuality(
            pm10 = pollutantData(50.0, pm10Grade),
            pm25 = pollutantData(20.0, pm25Grade),
            o3 = pollutantData(0.03, o3Grade)
        )

        fun pollutantData(value: Double, grade: Int?) = PollutantData(
            value = value, station = "강남구", grade = grade,
            status = AirMeasurementStatus.NORMAL, dataTime = NOW
        )
    }
}
