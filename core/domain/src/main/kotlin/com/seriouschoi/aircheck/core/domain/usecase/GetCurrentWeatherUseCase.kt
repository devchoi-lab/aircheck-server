package com.seriouschoi.aircheck.core.domain.usecase

import com.seriouschoi.aircheck.core.domain.exception.LocationNotFoundException
import com.seriouschoi.aircheck.core.domain.mapper.currentWeather
import com.seriouschoi.aircheck.core.domain.model.weather.CurrentWeather
import com.seriouschoi.aircheck.core.domain.port.BjdPort
import com.seriouschoi.aircheck.core.domain.port.KmaRawWeatherPort
import jakarta.inject.Inject
import jakarta.inject.Named
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import java.time.Instant

/**
 * 현재 날씨만 만든다. 앱의 저장한 위치 목록에서 동마다 부른다 (#224)
 *
 * - 날씨 요약과 같은 두 조회(초단기실황·단기예보)로 같은 규칙([currentWeather])을 쓴다.
 *   기준이 같아 목록과 요약 화면의 현재 날씨가 어긋나지 않는다
 * - 두 조회는 격자·발표시각 키로 캐시되고 요약과 키가 같다. 목록에서 부르면 요약 캐시도 찬다
 * - 하늘상태가 더 자주 바뀌는 초단기예보는 아직 쓰지 않는다. 필요해지면 고도화 때 붙인다
 */
@Named
class GetCurrentWeatherUseCase @Inject constructor(
    private val bjdPort: BjdPort,
    private val kmaRawWeatherPort: KmaRawWeatherPort
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /**
     * 법정동을 찾지 못하면 [LocationNotFoundException]으로 실패한다.
     * 기온이 이 API의 핵심이라 초단기실황이 실패하면 실패한다.
     * 단기예보만 실패하면 하늘상태 없이 만든다. 비·눈이 오면 날씨상태가 나오고, 아니면 null이다.
     *
     * @param now 기준 시각. 테스트에서 고정하려고 받는다.
     */
    fun execute(lat: Double, lng: Double, now: Instant = Instant.now()): Result<CurrentWeather> {
        val location = bjdPort.locate(lat, lng)
            ?: return Result.failure(LocationNotFoundException(lat, lng))

        // Port는 블로킹 호출이라 IO 디스패처에서 병렬로 부른다. 느린 쪽만큼만 걸린다
        val (ncst, vilage) = runBlocking(Dispatchers.IO) {
            val ncst = async { kmaRawWeatherPort.getUltraSrtNcst(location) }
            val vilage = async { kmaRawWeatherPort.getVilageFcst(location) }
            ncst.await() to vilage.await()
        }
        vilage.onFailure {
            log.warn("단기예보 조회 실패, 하늘상태 없이 현재 날씨를 만든다 (lat=$lat, lng=$lng)", it)
        }
        return ncst.map { currentWeather(it, vilage.getOrNull()?.items.orEmpty(), now) }
    }
}
