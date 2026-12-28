package com.seriouschoi.aircheck.core.domain.model.weather

import com.seriouschoi.aircheck.core.domain.model.air.AirMeasurement
import com.seriouschoi.aircheck.core.domain.model.error.DataError
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 날씨 요약. 앱 날씨 화면에 필요한 값만 담는다. (#184)
 * 대기질·시간별·일별은 이 요약에서만 쓰여 하위 타입으로 중첩한다.
 * 현재 날씨는 현재 날씨 API(#224)와 같이 써서 [CurrentWeather]로 따로 둔다.
 *
 * GET /api/v1/weather/summary 응답으로 그대로 나간다. 필드를 바꾸면 앱도 같이 바꿔야 한다.
 * 도메인이 바깥(Swagger)을 모르게 @Schema는 붙이지 않는다. 문서에는 이름·타입만 나온다.
 *
 * 항목마다 원본 API가 달라서 일부가 실패해도 나머지는 채운다.
 * 실패한 항목은 비우고 [errors]에 이유를 담는다.
 *
 * @param locationName 법정동명
 * @param timeZone 예보 지역의 시간대 (#215). 앱은 시각을 이 시간대로 보여 준다
 * @param today 예보 지역의 오늘 날짜 (#215). [daily]를 이 날부터 자른다.
 *   앱은 기기 시계 대신 이 값으로 오늘 예보를 찾는다
 * @param current 현재 날씨. 초단기실황이 실패하면 null
 * @param airQuality 대기질. 조회가 실패하면 null
 * @param hourly 현재 정시부터 최대 48시간. 단기예보가 실패하면 비어 있다
 * @param daily 오늘부터 날짜 오름차순. 단기·중기를 합친다
 * @param errors 실패한 항목. 모두 성공하면 비어 있다
 */
data class WeatherSummary(
    val locationName: String,
    val timeZone: ZoneId,
    val today: LocalDate,
    val current: CurrentWeather?,
    val airQuality: Air?,
    val hourly: List<Hourly>,
    val daily: List<Daily>,
    val errors: List<DataError>
) {
    /**
     * 대기질. (#209)
     *
     * 물질마다 값을 가져온 측정소가 다를 수 있지만 요약에는 담지 않는다.
     * 측정소가 필요하면 GET /api/v1/weather/air를 쓴다.
     *
     * @param worst 등급이 가장 나쁜 물질. 등급이 하나도 없으면 null
     * @param measurements 물질별 농도와 등급. 값이 없는 물질도 항상 모두 담는다
     */
    data class Air(
        val worst: AirMeasurement?,
        val measurements: List<AirMeasurement>
    )

    /** 한 시간의 예보. 기상청 예보에 없는 시각은 직전 시각의 예보로 채운다. */
    data class Hourly(
        /** 예보 시각 (UTC, 정시) */
        val time: Instant,
        val condition: WeatherCondition?,
        val temperature: Double?,
        val feelsLike: Double?
    )

    /**
     * 하루의 예보.
     *
     * @param condition 그날 날씨 중 사용자에게 영향이 가장 큰 날씨상태
     * @param precipitationProbability 그날 강수확률 중 가장 높은 값 (%)
     */
    data class Daily(
        /** 날짜 ([timeZone] 기준) */
        val date: LocalDate,
        val condition: WeatherCondition?,
        val precipitationProbability: Int?,
        val minTemperature: Double?,
        val maxTemperature: Double?
    )
}
