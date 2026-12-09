package com.seriouschoi.aircheck.core.kma

import com.seriouschoi.aircheck.core.domain.model.BjdLocation
import com.seriouschoi.aircheck.core.domain.model.kma.KmaUltraSrtNcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaVilageFcst
import com.seriouschoi.aircheck.core.domain.port.ApiUsagePort
import com.seriouschoi.aircheck.core.domain.port.KmaRawWeatherPort
import com.seriouschoi.aircheck.core.kma.api.KmaApi
import com.seriouschoi.aircheck.core.kma.calc.KmaGridConverter
import com.seriouschoi.aircheck.core.kma.calc.calculateBaseDateTime
import com.seriouschoi.aircheck.core.kma.calc.calculateVilageFcstBaseDateTime
import com.seriouschoi.aircheck.core.kma.common.forecastJson
import com.seriouschoi.aircheck.core.kma.common.runWithUsage
import com.seriouschoi.aircheck.core.kma.dto.FcstDto
import com.seriouschoi.aircheck.core.kma.dto.KmaApiDto
import com.seriouschoi.aircheck.core.kma.dto.NcstDto
import com.seriouschoi.aircheck.core.kma.parser.parseUltraSrtNcst
import com.seriouschoi.aircheck.core.kma.parser.parseVilageFcst
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

/**
 * KmaRawWeatherPort 구현체.
 *
 * 기상청 응답을 가공 없이 돌려준다. 캐시는 쓰지 않는다.
 * 실패는 삼키지 않고 Result.failure로 돌려준다.
 */
@Component
class KmaRawWeatherAdapter(
    @Value("\${kma.api.key:}") private val apiKey: String,
    private val kmaApi: KmaApi,
    private val apiUsagePort: ApiUsagePort?
) : KmaRawWeatherPort {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun getUltraSrtNcst(location: BjdLocation): Result<KmaUltraSrtNcst> =
        runCatching {
            check(apiKey.isNotBlank()) { "KMA API key not configured" }
            val grid = KmaGridConverter.toGrid(location.lat, location.lng)
            val (baseDate, baseTime) = calculateBaseDateTime()
            runWithUsage("KMA_ULTRA_SRT_NCST", apiUsagePort) {
                val response = kmaApi.getUltraSrtNcst(
                    serviceKey = apiKey, pageNo = 1, numOfRows = 60, dataType = "JSON",
                    baseDate = baseDate, baseTime = baseTime, nx = grid.nx, ny = grid.ny
                )
                val parsed = forecastJson.decodeFromString<KmaApiDto<NcstDto>>(response)
                check(parsed.response.header.resultCode == "00") {
                    "KMA NCST error: ${parsed.response.header.resultMsg}"
                }
                parseUltraSrtNcst(parsed.response.body?.items?.item ?: error("KMA NCST: no items"))
            }
        }.onFailure { log.error("초단기실황 조회 실패 (lat=${location.lat}, lng=${location.lng})", it) }

    /**
     * 단기예보. 최대 +5일 예보이고 시각·항목마다 한 행이라 1000행을 넘는다. 잘리지 않게 넉넉히 요청한다.
     */
    override fun getVilageFcst(location: BjdLocation): Result<KmaVilageFcst> =
        runCatching {
            check(apiKey.isNotBlank()) { "KMA API key not configured" }
            val grid = KmaGridConverter.toGrid(location.lat, location.lng)
            val (baseDate, baseTime) = calculateVilageFcstBaseDateTime()
            runWithUsage("KMA_VILAGE_FCST", apiUsagePort) {
                val response = kmaApi.getVilageFcst(
                    serviceKey = apiKey, pageNo = 1, numOfRows = 2000, dataType = "JSON",
                    baseDate = baseDate, baseTime = baseTime, nx = grid.nx, ny = grid.ny
                )
                val parsed = forecastJson.decodeFromString<KmaApiDto<FcstDto>>(response)
                check(parsed.response.header.resultCode == "00") {
                    "KMA vilage fcst error: ${parsed.response.header.resultMsg}"
                }
                parseVilageFcst(parsed.response.body?.items?.item ?: error("KMA vilage fcst: no items"))
            }
        }.onFailure { log.error("단기예보 조회 실패 (lat=${location.lat}, lng=${location.lng})", it) }
}
