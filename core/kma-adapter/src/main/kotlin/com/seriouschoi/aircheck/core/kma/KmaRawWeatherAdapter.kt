package com.seriouschoi.aircheck.core.kma

import com.seriouschoi.aircheck.core.domain.model.BjdLocation
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidLandFcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidTa
import com.seriouschoi.aircheck.core.domain.model.kma.KmaUltraSrtNcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaVilageFcst
import com.seriouschoi.aircheck.core.domain.port.ApiUsagePort
import com.seriouschoi.aircheck.core.domain.port.KmaRawWeatherPort
import com.seriouschoi.aircheck.core.kma.api.KmaApi
import com.seriouschoi.aircheck.core.kma.api.KmaMidApi
import com.seriouschoi.aircheck.core.kma.cache.KmaRawCache
import com.seriouschoi.aircheck.core.kma.calc.KmaGridConverter
import com.seriouschoi.aircheck.core.kma.calc.calculateBaseDateTime
import com.seriouschoi.aircheck.core.kma.calc.calculateMidFcstBase
import com.seriouschoi.aircheck.core.kma.calc.calculateVilageFcstBaseDateTime
import com.seriouschoi.aircheck.core.kma.calc.toMidFcstTmFc
import com.seriouschoi.aircheck.core.kma.calc.toMidLandRegId
import com.seriouschoi.aircheck.core.kma.common.forecastJson
import com.seriouschoi.aircheck.core.kma.common.runWithUsage
import com.seriouschoi.aircheck.core.kma.dto.FcstDto
import com.seriouschoi.aircheck.core.kma.dto.KmaApiDto
import com.seriouschoi.aircheck.core.kma.dto.MidLandFcstDto
import com.seriouschoi.aircheck.core.kma.dto.MidTaDto
import com.seriouschoi.aircheck.core.kma.dto.NcstDto
import com.seriouschoi.aircheck.core.kma.parser.parseMidLandFcst
import com.seriouschoi.aircheck.core.kma.parser.parseMidTa
import com.seriouschoi.aircheck.core.kma.parser.parseUltraSrtNcst
import com.seriouschoi.aircheck.core.kma.parser.parseVilageFcst
import com.seriouschoi.aircheck.util.kma.region.KmaMidRegionMapper
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.time.Duration

/**
 * KmaRawWeatherPort 구현체.
 *
 * 기상청 응답을 가공 없이 돌려준다.
 * 실패는 삼키지 않고 Result.failure로 돌려준다.
 * 초단기실황은 [KmaRawCache](Redis)에 캐시한다. 나머지는 아직 캐시하지 않는다. (#180)
 */
@Component
class KmaRawWeatherAdapter(
    @Value("\${kma.api.key:}") private val apiKey: String,
    private val kmaApi: KmaApi,
    private val kmaMidApi: KmaMidApi,
    private val apiUsagePort: ApiUsagePort?,
    private val cache: KmaRawCache
) : KmaRawWeatherPort {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun getUltraSrtNcst(location: BjdLocation): Result<KmaUltraSrtNcst> =
        runCatching {
            check(apiKey.isNotBlank()) { "KMA API key not configured" }
            val grid = KmaGridConverter.toGrid(location.lat, location.lng)
            val (baseDate, baseTime) = calculateBaseDateTime()
            // 같은 격자·같은 발표시각이면 기상청 응답이 같다.
            val key = "kma:ultra-srt-ncst:${grid.nx}_${grid.ny}:$baseDate$baseTime"
            cache.getOrLoad(key, KmaUltraSrtNcst::class.java, CACHE_TTL) {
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

    /** 중기육상예보. 발표는 하루 1회(18시)이고, 예보구역은 법정동 코드로 정한다. */
    override fun getMidLandFcst(location: BjdLocation): Result<KmaMidLandFcst> =
        runCatching {
            check(apiKey.isNotBlank()) { "KMA API key not configured" }
            val regId = toMidLandRegId(location.doCode, location.sigunguCode)
            val base = calculateMidFcstBase()
            runWithUsage("KMA_MID_LAND_FCST", apiUsagePort) {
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
                parseMidLandFcst(item, base)
            }
        }.onFailure { log.error("중기육상예보 조회 실패 (doCode=${location.doCode}, sigunguCode=${location.sigunguCode})", it) }

    /** 중기기온예보. 발표는 하루 1회(18시)이고, 예보구역은 위경도로 가장 가까운 지점을 고른다. */
    override fun getMidTa(location: BjdLocation): Result<KmaMidTa> =
        runCatching {
            check(apiKey.isNotBlank()) { "KMA API key not configured" }
            val regId = KmaMidRegionMapper.toTaRegId(location.lat, location.lng)
            val base = calculateMidFcstBase()
            runWithUsage("KMA_MID_TA", apiUsagePort) {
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
                parseMidTa(item, base)
            }
        }.onFailure { log.error("중기기온예보 조회 실패 (lat=${location.lat}, lng=${location.lng})", it) }

    private companion object {
        /** 초단기실황은 매시 발표라, 키에 발표시각이 들어가 1시간이 지나면 어차피 새 키가 된다. */
        val CACHE_TTL: Duration = Duration.ofMinutes(60)
    }
}
