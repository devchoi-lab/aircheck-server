package com.seriouschoi.aircheck.core.domain.model.kma

import java.time.Instant
import java.time.LocalDate

/**
 * 기상청 중기육상예보를 가공 없이 담은 모델.
 *
 * 기상청이 준 항목을 날짜별로 옮기기만 한다. 날씨는 원문 문자열 그대로이고(타입으로 바꾸지 않는다),
 * 값이 없는 날짜도 걸러내지 않는다. 값이 없거나 읽을 수 없으면 기본값 대신 null이다.
 */
data class KmaMidLandFcst(
    /** 발표 시각 (UTC) */
    val baseTime: Instant,
    /** 예보구역코드 */
    val regId: String,
    /** 발표일 기준 3~10일 후 예보 (날짜 오름차순, 8개) */
    val days: List<KmaMidLandFcstDay>
)

/**
 * 중기육상예보 하루치.
 *
 * 기상청은 3~7일 후는 오전/오후를 나눠 주고, 8~10일 후는 오전/오후 구분 없이 한 값만 준다.
 * 구분해서 준 날은 am/pm 값만, 한 값만 준 날은 [precipProb]/[weather]만 채운다.
 */
data class KmaMidLandFcstDay(
    /** 예보 날짜 (KST). 발표일 + N일 */
    val date: LocalDate,
    /** 오전 강수확률 (%). 3~7일 후 */
    val amPrecipProb: Int?,
    /** 오후 강수확률 (%). 3~7일 후 */
    val pmPrecipProb: Int?,
    /** 오전 날씨 문구 원문. 3~7일 후 */
    val amWeather: String?,
    /** 오후 날씨 문구 원문. 3~7일 후 */
    val pmWeather: String?,
    /** 강수확률 (%). 8~10일 후 */
    val precipProb: Int?,
    /** 날씨 문구 원문. 8~10일 후 */
    val weather: String?
)
