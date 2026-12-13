package com.seriouschoi.aircheck.core.domain.model

import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.time.LocalDate

/**
 * 날씨 요약. 앱 날씨 화면에 필요한 값만 담는다. (#184)
 * 기존 API의 CurrentWeather·HourlyForecast 등과 겹치지 않게 하위 타입은 중첩한다.
 *
 * GET /api/v1/weather/summary 응답으로 그대로 나간다. 필드를 바꾸면 앱도 같이 바꿔야 한다.
 */
@Schema(description = "날씨 요약. 항목마다 원본 API가 달라 일부가 실패해도 나머지는 채운다.")
data class WeatherSummary(
    @Schema(description = "법정동명", example = "역삼동")
    val locationName: String,
    @Schema(description = "현재 날씨. 초단기실황이 실패하면 null")
    val current: Current?,
    @Schema(description = "가장 나쁜 대기질 등급. 대기질 조회 실패 또는 등급이 없으면 null")
    val airQuality: WorstAirGrade?,
    @Schema(description = "현재 정시부터 최대 48시간. 단기예보가 실패하면 빈 목록")
    val hourly: List<Hourly>,
    @Schema(description = "오늘부터 날짜 오름차순. 단기·중기를 합친다")
    val daily: List<Daily>,
    @Schema(description = "실패한 항목. 모두 성공하면 빈 목록")
    val errors: List<DataError>
) {
    data class Current(
        @Schema(description = "초단기실황 발표 시각 (UTC)", example = "2026-12-13T01:00:00Z")
        val observedAt: Instant,
        @Schema(description = "강수형태는 실황, 하늘상태는 가장 가까운 단기예보 시각 기준. 모르면 null")
        val condition: WeatherCondition?,
        @Schema(description = "기온 (℃)", example = "2.0")
        val temperature: Double?,
        @Schema(description = "체감온도 (℃). 기상청 산출 조건(겨울 풍속 등)이 안 맞으면 null")
        val feelsLike: Double?
    )

    /** 한 시간의 예보. 기상청 예보에 없는 시각은 직전 시각의 예보로 채운다. */
    data class Hourly(
        @Schema(description = "예보 시각 (UTC, 정시)", example = "2026-12-13T02:00:00Z")
        val time: Instant,
        val condition: WeatherCondition?,
        val temperature: Double?,
        val feelsLike: Double?
    )

    data class Daily(
        @Schema(description = "날짜 (KST)", example = "2026-12-13")
        val date: LocalDate,
        @Schema(description = "그날 날씨 중 사용자에게 영향이 가장 큰 날씨상태")
        val condition: WeatherCondition?,
        @Schema(description = "그날 강수확률 중 가장 높은 값 (%)", example = "60")
        val precipitationProbability: Int?,
        val minTemperature: Double?,
        val maxTemperature: Double?
    )
}
