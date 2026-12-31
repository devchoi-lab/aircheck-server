// 기상청 응답 필드 이름(wf3Am 등)의 "며칠 뒤"와 같은 숫자로 둔다 (#240)
@file:Suppress("MagicNumber")

package com.seriouschoi.aircheck.adapter.kma.parser

import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidLandFcst
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidLandFcstDay
import com.seriouschoi.aircheck.adapter.kma.common.KST_ZONE
import com.seriouschoi.aircheck.adapter.kma.dto.MidLandFcstDto
import java.time.LocalDate
import java.time.LocalDateTime

private fun String?.toWeatherTextOrNull(): String? = this?.takeIf { it.isNotBlank() }

/**
 * 중기육상예보 항목을 가공 없이 [KmaMidLandFcst]로 옮긴다.
 *
 * 날씨는 문구 원문 그대로 담고, 값이 없는 날짜도 걸러내지 않는다. 값이 없거나 비어 있으면 null이다.
 * [base]는 발표 시각(KST)이고, 각 날짜는 발표일 + N일이다.
 */
internal fun parseMidLandFcst(item: MidLandFcstDto, base: LocalDateTime): KmaMidLandFcst {
    val baseDate = base.toLocalDate()
    return KmaMidLandFcst(
        baseTime = base.atZone(KST_ZONE).toInstant(),
        regId = item.regId,
        days = listOf(
            splitDay(baseDate, 3, item.rnSt3Am, item.rnSt3Pm, item.wf3Am, item.wf3Pm),
            splitDay(baseDate, 4, item.rnSt4Am, item.rnSt4Pm, item.wf4Am, item.wf4Pm),
            splitDay(baseDate, 5, item.rnSt5Am, item.rnSt5Pm, item.wf5Am, item.wf5Pm),
            splitDay(baseDate, 6, item.rnSt6Am, item.rnSt6Pm, item.wf6Am, item.wf6Pm),
            splitDay(baseDate, 7, item.rnSt7Am, item.rnSt7Pm, item.wf7Am, item.wf7Pm),
            singleDay(baseDate, 8, item.rnSt8, item.wf8),
            singleDay(baseDate, 9, item.rnSt9, item.wf9),
            singleDay(baseDate, 10, item.rnSt10, item.wf10)
        )
    )
}

/** 오전/오후를 나눠 준 날(3~7일 후) */
// 응답이 날짜마다 다른 필드(wf3Am, wf4Am…)라 한 날짜의 값을 하나씩 받는다 (#240)
@Suppress("LongParameterList")
private fun splitDay(baseDate: LocalDate, offset: Long, rnAm: Int?, rnPm: Int?, wfAm: String?, wfPm: String?) =
    KmaMidLandFcstDay(
        date = baseDate.plusDays(offset),
        amPrecipProb = rnAm, pmPrecipProb = rnPm,
        amWeather = wfAm.toWeatherTextOrNull(), pmWeather = wfPm.toWeatherTextOrNull(),
        precipProb = null, weather = null
    )

/** 한 값만 준 날(8~10일 후) */
private fun singleDay(baseDate: LocalDate, offset: Long, rn: Int?, wf: String?) =
    KmaMidLandFcstDay(
        date = baseDate.plusDays(offset),
        amPrecipProb = null, pmPrecipProb = null, amWeather = null, pmWeather = null,
        precipProb = rn, weather = wf.toWeatherTextOrNull()
    )
