package com.seriouschoi.aircheck.feature.weather

import com.seriouschoi.aircheck.core.domain.model.weather.WeatherSummary
import com.seriouschoi.aircheck.core.domain.usecase.GetWeatherSummaryUseCase
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@Tag(name = "Weather", description = "날씨 및 대기질 API")
@RestController
@RequestMapping("/api/v1")
class WeatherSummaryController(
    private val getWeatherSummaryUseCase: GetWeatherSummaryUseCase
) {
    @Operation(
        summary = "날씨 요약 조회",
        description = "앱 날씨 화면에 필요한 현재·시간별·일별 날씨와 가장 나쁜 대기질 등급을 조회합니다. " +
            "일부 항목이 실패해도 나머지는 채우고, 실패한 항목은 errors에 담습니다."
    )
    @ApiResponses(
        value = [
            ApiResponse(
                responseCode = "200",
                description = "조회 성공 (일부 항목 실패 포함)",
                content = [
                    Content(schema = Schema(implementation = WeatherSummary::class))
                ]
            ),
            ApiResponse(responseCode = "404", description = "해당 좌표의 법정동을 찾을 수 없음")
        ]
    )
    @GetMapping("/weather/summary")
    fun getWeatherSummary(
        @Parameter(description = "위도 (예: 37.5665)", example = "37.5665")
        @RequestParam lat: Double,
        @Parameter(description = "경도 (예: 126.9780)", example = "126.9780")
        @RequestParam lng: Double
    ): ResponseEntity<WeatherSummary> =
        ResponseEntity.ok(getWeatherSummaryUseCase.execute(lat, lng).getOrThrow())
}
