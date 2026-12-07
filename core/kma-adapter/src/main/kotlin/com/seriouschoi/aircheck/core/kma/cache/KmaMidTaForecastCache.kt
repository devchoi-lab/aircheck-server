package com.seriouschoi.aircheck.core.kma.cache

import com.seriouschoi.aircheck.core.kma.common.forecastJson
import com.seriouschoi.aircheck.core.kma.common.runWithUsage
import com.seriouschoi.aircheck.core.kma.api.KmaMidApi
import com.seriouschoi.aircheck.core.kma.calc.toMidFcstTmFc
import com.seriouschoi.aircheck.core.kma.calc.calculateMidFcstBase
import com.seriouschoi.aircheck.util.kma.region.KmaMidRegionMapper
import com.seriouschoi.aircheck.core.domain.model.MidTaForecast
import com.seriouschoi.aircheck.core.domain.model.MidTaForecastDay
import com.seriouschoi.aircheck.core.domain.port.ApiUsagePort
import com.seriouschoi.aircheck.core.kma.dto.KmaApiDto
import com.seriouschoi.aircheck.core.kma.dto.MidTaDto
import org.springframework.beans.factory.annotation.Value
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Component
import java.time.LocalDate

@Component
class KmaMidTaForecastCache(
    @Value("\${kma.api.key:}") private val apiKey: String,
    private val kmaMidApi: KmaMidApi,
    private val apiUsagePort: ApiUsagePort?
) {
    @Cacheable("kma-mid-ta-forecast", key = "#lat + '_' + #lng")
    fun fetch(lat: Double, lng: Double): MidTaForecast {
        check(apiKey.isNotBlank()) { "KMA API key not configured" }
        val regId = KmaMidRegionMapper.toTaRegId(lat, lng)
        val base = calculateMidFcstBase()
        return runWithUsage("KMA_MID_TA", apiUsagePort) {
            val response = kmaMidApi.getMidTa(
                serviceKey = apiKey, pageNo = 1, numOfRows = 10, dataType = "JSON",
                regId = regId, tmFc = base.toMidFcstTmFc()
            )
            check(response.isNotEmpty()) { "KMA mid-ta: empty response" }
            val parsed = forecastJson.decodeFromString<KmaApiDto<MidTaDto>>(response)
            check(parsed.response.header.resultCode == "00") {
                "KMA mid-ta error: ${parsed.response.header.resultMsg}"
            }
            val item = parsed.response.body?.items?.item?.firstOrNull()
                ?: error("KMA mid-ta: no data")
            parseMidTaForecast(item, base.toLocalDate())
        }
    }
}

/**
 * 중기기온예보 항목에서 3~10일 예보를 만든다.
 * 값이 없으면 0도로 채우지 않고 null로 둔다. 최저·최고가 모두 없는 날짜는 담지 않는다.
 */
internal fun parseMidTaForecast(item: MidTaDto, baseDate: LocalDate): MidTaForecast {
    val days = (3..10).map { offset ->
        val date = baseDate.plusDays(offset.toLong())
        when (offset) {
            3  -> MidTaForecastDay(date, item.taMin3, item.taMax3)
            4  -> MidTaForecastDay(date, item.taMin4, item.taMax4)
            5  -> MidTaForecastDay(date, item.taMin5, item.taMax5)
            6  -> MidTaForecastDay(date, item.taMin6, item.taMax6)
            7  -> MidTaForecastDay(date, item.taMin7, item.taMax7)
            8  -> MidTaForecastDay(date, item.taMin8, item.taMax8)
            9  -> MidTaForecastDay(date, item.taMin9, item.taMax9)
            10 -> MidTaForecastDay(date, item.taMin10, item.taMax10)
            else -> MidTaForecastDay(date, null, null)
        }
    }
    return MidTaForecast(days.filter { it.hasAnyValue() })
}

private fun MidTaForecastDay.hasAnyValue(): Boolean = listOfNotNull(minTemp, maxTemp).isNotEmpty()
