package com.seriouschoi.aircheck.core.domain.model.kma

import java.time.Instant
import java.time.LocalDate

/**
 * 기상청 중기기온예보를 가공 없이 담은 모델.
 *
 * 기상청이 준 최저·최고기온을 날짜별로 옮기기만 한다. 값이 없는 날짜도 걸러내지 않는다.
 * 값이 없으면 기본값 대신 null이다.
 */
data class KmaMidTa(
    /** 발표 시각 (UTC) */
    val baseTime: Instant,
    /** 예보구역코드 */
    val regId: String,
    /** 발표일 기준 3~10일 후 예보 (날짜 오름차순, 8개) */
    val days: List<KmaMidTaDay>
)

/** 중기기온예보 하루치 */
data class KmaMidTaDay(
    /** 예보 날짜 (KST). 발표일 + N일 */
    val date: LocalDate,
    /** 최저기온 (℃) */
    val minTemperature: Int?,
    /** 최고기온 (℃) */
    val maxTemperature: Int?
)
