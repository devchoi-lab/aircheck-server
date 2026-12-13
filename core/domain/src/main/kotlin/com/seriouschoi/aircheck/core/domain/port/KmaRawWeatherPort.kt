package com.seriouschoi.aircheck.core.domain.port

import com.seriouschoi.aircheck.core.domain.model.BjdLocation
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidLandFcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidTa
import com.seriouschoi.aircheck.core.domain.model.kma.KmaUltraSrtNcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaVilageFcst
import java.time.LocalDate

/**
 * 기상청(KMA) 응답을 가공 없이 조회하는 Port (아웃바운드)
 *
 * 앱용으로 합치거나 계산하지 않고, 기상청이 준 항목을 그대로 담아 돌려준다.
 * 조합은 UseCase(GetWeatherSummaryUseCase)가 한다.
 * 실패 원인은 호출한 쪽이 보고 판단한다.
 * 구현체: KmaRawWeatherAdapter
 */
interface KmaRawWeatherPort {
    /** 초단기실황 */
    fun getUltraSrtNcst(location: BjdLocation): Result<KmaUltraSrtNcst>

    /** 단기예보 (최신 발표) */
    fun getVilageFcst(location: BjdLocation): Result<KmaVilageFcst>

    /**
     * [date] 00시부터 담긴 단기예보 (전날 23시 발표).
     *
     * 최신 발표는 지난 시각이 빠져서, 오후에는 그날 최저·최고기온이 없다.
     * 그날 하루치가 필요할 때 쓴다.
     *
     * @param date KST 날짜
     */
    fun getVilageFcstOfDay(location: BjdLocation, date: LocalDate): Result<KmaVilageFcst>

    /** 중기육상예보 */
    fun getMidLandFcst(location: BjdLocation): Result<KmaMidLandFcst>

    /** 중기기온예보 */
    fun getMidTa(location: BjdLocation): Result<KmaMidTa>
}
