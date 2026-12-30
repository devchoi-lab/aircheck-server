package com.seriouschoi.aircheck.feature.weather

import com.seriouschoi.aircheck.core.domain.model.weather.HourlyForecast
import com.seriouschoi.aircheck.core.domain.usecase.GetHourlyForecastUseCase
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
class HourlyForecastController(
    private val getHourlyForecastUseCase: GetHourlyForecastUseCase
) {
    @Operation(
        summary = "시간별 예보 조회",
        description = "현재 정시부터 최대 48시간 시간별 예보만 조회합니다. 앱의 이벤트 날씨에서 씁니다. " +
            "날씨 요약의 hourly와 같은 값입니다."
    )
    @ApiResponses(
        value = [
            ApiResponse(
                responseCode = "200",
                description = "조회 성공",
                content = [Content(schema = Schema(implementation = HourlyForecast::class))]
            ),
            ApiResponse(responseCode = "404", description = "해당 좌표의 법정동을 찾을 수 없음"),
            ApiResponse(responseCode = "500", description = "단기예보 조회 실패")
        ]
    )
    @GetMapping("/weather/hourly")
    fun getHourlyForecast(
        @Parameter(description = "위도 (예: 37.5665)", example = "37.5665")
        @RequestParam lat: Double,
        @Parameter(description = "경도 (예: 126.9780)", example = "126.9780")
        @RequestParam lng: Double
    ): ResponseEntity<HourlyForecast> =
        ResponseEntity.ok(getHourlyForecastUseCase.execute(lat, lng).getOrThrow())
}
