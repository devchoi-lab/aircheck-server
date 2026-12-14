package com.seriouschoi.aircheck.adapter.kma.parser

import com.seriouschoi.aircheck.core.domain.model.kma.PrecipitationType
import com.seriouschoi.aircheck.core.domain.model.kma.SkyCondition
import mu.KotlinLogging

/*
 * 기상청 코드값(PTY·SKY 등) 읽기. 초단기실황·단기예보 원본 파서가 같이 쓴다.
 * (#193에서 기존 KmaWeatherParser를 지우며 이 부분만 옮겼다)
 */

private val codeLogger = KotlinLogging.logger {}

/** 기상청 결측값 기준: +900 이상, -900 이하는 Missing 값 */
private const val KMA_MISSING_ABS = 900

/** 코드값 문자열을 Int로 읽는다. 숫자가 아니거나 결측값이면 null. */
internal fun String.toKmaCodeOrNull(): Int? =
    toIntOrNull()?.takeIf { kotlin.math.abs(it) < KMA_MISSING_ABS }

/** 결측이면 null, 정의되지 않은 코드면 UNKNOWN(경고 로그에 원래 코드를 남김). */
internal fun String.toPrecipitationTypeOrNull(): PrecipitationType? =
    toKmaCodeOrNull()?.let { code ->
        PrecipitationType.fromCode(code).also {
            if (it == PrecipitationType.UNKNOWN) codeLogger.warn { "정의되지 않은 PTY 코드: $code" }
        }
    }

/** 결측이면 null, 정의되지 않은 코드면 UNKNOWN(경고 로그에 원래 코드를 남김). */
internal fun String.toSkyConditionOrNull(): SkyCondition? =
    toKmaCodeOrNull()?.let { code ->
        SkyCondition.fromCode(code).also {
            if (it == SkyCondition.UNKNOWN) codeLogger.warn { "정의되지 않은 SKY 코드: $code" }
        }
    }
