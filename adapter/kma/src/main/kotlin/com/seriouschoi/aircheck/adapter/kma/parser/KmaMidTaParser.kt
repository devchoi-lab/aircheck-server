// 기상청 응답 필드 이름(taMin3 등)의 "며칠 뒤"와 같은 숫자로 둔다 (#240)
@file:Suppress("MagicNumber")

package com.seriouschoi.aircheck.adapter.kma.parser

import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidTa
import com.seriouschoi.aircheck.core.domain.model.kma.KmaMidTaDay
import com.seriouschoi.aircheck.adapter.kma.common.KST_ZONE
import com.seriouschoi.aircheck.adapter.kma.dto.MidTaDto
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 중기기온예보 항목을 가공 없이 [KmaMidTa]로 옮긴다.
 *
 * 값이 없는 날짜도 걸러내지 않는다. 값이 없으면 null이다.
 * [base]는 발표 시각(KST)이고, 각 날짜는 발표일 + N일이다.
 */
internal fun parseMidTa(item: MidTaDto, base: LocalDateTime): KmaMidTa {
    val baseDate = base.toLocalDate()
    return KmaMidTa(
        baseTime = base.atZone(KST_ZONE).toInstant(),
        regId = item.regId,
        days = listOf(
            midTaDay(baseDate, 3, item.taMin3, item.taMax3),
            midTaDay(baseDate, 4, item.taMin4, item.taMax4),
            midTaDay(baseDate, 5, item.taMin5, item.taMax5),
            midTaDay(baseDate, 6, item.taMin6, item.taMax6),
            midTaDay(baseDate, 7, item.taMin7, item.taMax7),
            midTaDay(baseDate, 8, item.taMin8, item.taMax8),
            midTaDay(baseDate, 9, item.taMin9, item.taMax9),
            midTaDay(baseDate, 10, item.taMin10, item.taMax10)
        )
    )
}

private fun midTaDay(baseDate: LocalDate, offset: Long, min: Int?, max: Int?) =
    KmaMidTaDay(date = baseDate.plusDays(offset), minTemperature = min, maxTemperature = max)
