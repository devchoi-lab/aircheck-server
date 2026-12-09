package com.seriouschoi.aircheck.core.kma.cache

import com.seriouschoi.aircheck.core.kma.common.forecastJson
import com.seriouschoi.aircheck.core.kma.common.runWithUsage
import com.seriouschoi.aircheck.core.kma.api.KmaMidApi
import com.seriouschoi.aircheck.core.kma.calc.toMidFcstTmFc
import com.seriouschoi.aircheck.core.kma.calc.toMidLandRegId
import com.seriouschoi.aircheck.core.kma.calc.calculateMidFcstBase
import com.seriouschoi.aircheck.core.domain.model.MidLandForecast
import com.seriouschoi.aircheck.core.domain.model.MidLandForecastDay
import com.seriouschoi.aircheck.core.domain.model.MidLandWeather
import com.seriouschoi.aircheck.core.domain.model.MidLandWeatherType
import com.seriouschoi.aircheck.core.domain.port.ApiUsagePort
import com.seriouschoi.aircheck.core.kma.dto.KmaApiDto
import com.seriouschoi.aircheck.core.kma.dto.MidLandFcstDto
import mu.KotlinLogging
import org.springframework.beans.factory.annotation.Value
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Component
import java.time.LocalDate

/**
 * 중기육상예보 조회 캐시 빈.
 *
 * 캐시 키: sigunguCode — 법정동 코드 기준이므로 lat/lng 정규화 없이도 캐시 효율이 높음.
 * 강원도는 시군구로 영동/영서 예보구역이 갈리므로 도 코드(doCode)가 아니라 시군구 코드로 구분한다.
 */
@Component
class KmaMidLandForecastCache(
    @Value("\${kma.api.key:}") private val apiKey: String,
    private val kmaMidApi: KmaMidApi,
    private val apiUsagePort: ApiUsagePort?
) {
    @Cacheable("kma-mid-land-forecast", key = "#sigunguCode")
    fun fetch(doCode: Long, sigunguCode: Long): MidLandForecast {
        check(apiKey.isNotBlank()) { "KMA API key not configured" }
        val regId = toMidLandRegId(doCode, sigunguCode)
        val base = calculateMidFcstBase()
        return runWithUsage("KMA_MID_LAND_FCST", apiUsagePort) {
            val response = kmaMidApi.getMidLandFcst(
                serviceKey = apiKey, pageNo = 1, numOfRows = 10, dataType = "JSON",
                regId = regId, tmFc = base.toMidFcstTmFc()
            )
            check(response.isNotEmpty()) { "KMA mid-land fcst: empty response" }
            val parsed = forecastJson.decodeFromString<KmaApiDto<MidLandFcstDto>>(response)
            check(parsed.response.header.resultCode == "00") {
                "KMA mid-land fcst error: ${parsed.response.header.resultMsg}"
            }
            val item = parsed.response.body?.items?.item?.firstOrNull()
                ?: error("KMA mid-land fcst: no data")
            parseMidLandForecast(item, base.toLocalDate())
        }
    }
}

private val midLandLogger = KotlinLogging.logger {}

/**
 * 기상청 날씨 문구를 타입과 원문으로 만든다.
 * 값이 없거나 비어 있으면 null, 문서에 없는 문구이면 UNKNOWN(경고 로그에 원문을 남김).
 * 타입을 찾을 때만 앞뒤 공백을 무시하고, text에는 원문을 가공하지 않고 그대로 담는다.
 */
private fun String?.toMidLandWeather(): MidLandWeather? {
    if (isNullOrBlank()) return null
    val type = MidLandWeatherType.fromKmaText(trim())
    if (type == MidLandWeatherType.UNKNOWN) midLandLogger.warn { "정의되지 않은 중기육상예보 날씨 문구: $this" }
    return MidLandWeather(type, this)
}

/**
 * 중기육상예보 항목에서 3~10일 예보를 만든다.
 * 값이 없으면 기본값(0, "")으로 채우지 않고 null로 둔다. 8~10일은 단일값을 오전/오후에 공통으로 쓴다.
 * 모든 값이 없는 날짜는 담지 않는다 (발표시각에 따라 앞쪽 날짜는 값이 오지 않는다).
 * 날씨는 기상청 문구 원문과 타입을 함께 담는다.
 */
internal fun parseMidLandForecast(item: MidLandFcstDto, baseDate: LocalDate): MidLandForecast {
    val days = (3..10).map { offset ->
        val date = baseDate.plusDays(offset.toLong())
        when (offset) {
            3  -> MidLandForecastDay(date, item.rnSt3Am, item.rnSt3Pm, item.wf3Am.toMidLandWeather(), item.wf3Pm.toMidLandWeather())
            4  -> MidLandForecastDay(date, item.rnSt4Am, item.rnSt4Pm, item.wf4Am.toMidLandWeather(), item.wf4Pm.toMidLandWeather())
            5  -> MidLandForecastDay(date, item.rnSt5Am, item.rnSt5Pm, item.wf5Am.toMidLandWeather(), item.wf5Pm.toMidLandWeather())
            6  -> MidLandForecastDay(date, item.rnSt6Am, item.rnSt6Pm, item.wf6Am.toMidLandWeather(), item.wf6Pm.toMidLandWeather())
            7  -> MidLandForecastDay(date, item.rnSt7Am, item.rnSt7Pm, item.wf7Am.toMidLandWeather(), item.wf7Pm.toMidLandWeather())
            8  -> item.wf8.toMidLandWeather().let { MidLandForecastDay(date, item.rnSt8, item.rnSt8, it, it) }
            9  -> item.wf9.toMidLandWeather().let { MidLandForecastDay(date, item.rnSt9, item.rnSt9, it, it) }
            10 -> item.wf10.toMidLandWeather().let { MidLandForecastDay(date, item.rnSt10, item.rnSt10, it, it) }
            else -> MidLandForecastDay(date, null, null, null, null)
        }
    }
    return MidLandForecast(days.filter { it.hasAnyValue() })
}

private fun MidLandForecastDay.hasAnyValue(): Boolean =
    listOfNotNull(amPrecipProb, pmPrecipProb, amWeather, pmWeather).isNotEmpty()
