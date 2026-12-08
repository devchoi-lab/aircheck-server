package com.seriouschoi.aircheck.core.kma.parser

import com.seriouschoi.aircheck.core.domain.model.PrecipitationType
import com.seriouschoi.aircheck.core.domain.model.SkyCondition

/*
 * 단기예보에는 오전/오후 개념이 없어, 반나절의 시각별 값에서 대표값을 하나 고른다.
 */

/**
 * 반나절의 강수형태 대표값. 값이 없으면 null.
 *
 * 비(또는 소나기)와 눈이 따로 나오면 우산과 눈 대비가 모두 필요하므로 비/눈으로 합친다.
 * 그 밖에는 [priority]가 가장 높은 값을 쓴다.
 */
internal fun representativePrecipitationType(values: List<PrecipitationType>): PrecipitationType? {
    val hasRain = PrecipitationType.RAIN in values || PrecipitationType.SHOWER in values
    if (hasRain && PrecipitationType.SNOW in values) return PrecipitationType.RAIN_SNOW
    return values.maxByOrNull { it.priority }
}

/** 대비가 더 필요한 예보일수록 크다. enum 선언 순서(기상청 코드순)와는 다르다. */
private val PrecipitationType.priority: Int
    get() = when (this) {
        PrecipitationType.RAIN_SNOW -> 8 // 우산이 필요하고 눈 대비도 해야 함
        PrecipitationType.SNOW -> 7 // 눈은 우산 말고도 대비가 필요해 비보다 위
        PrecipitationType.RAIN -> 6 // 소나기보다 전반적인 비
        PrecipitationType.SHOWER -> 5
        PrecipitationType.RAINDROP_SNOW_FLURRY -> 4 // 날림과 빗방울은 약한 신호
        PrecipitationType.SNOW_FLURRY -> 3
        PrecipitationType.RAINDROP -> 2
        PrecipitationType.UNKNOWN -> 1 // 모르는 값을 "강수 없음"으로 덮지 않음
        PrecipitationType.NONE -> 0
    }

/**
 * 반나절의 하늘상태 대표값. 값이 없으면 null.
 *
 * 하늘상태는 경고가 아니므로 가장 많이 나온 값을 쓰고, 동률이면 [tieRank]가 높은(더 흐린) 값을 쓴다.
 */
internal fun representativeSky(values: List<SkyCondition>): SkyCondition? =
    values.groupingBy { it }.eachCount().entries
        .maxWithOrNull(compareBy<Map.Entry<SkyCondition, Int>> { it.value }.thenBy { it.key.tieRank })
        ?.key

private val SkyCondition.tieRank: Int
    get() = when (this) {
        SkyCondition.OVERCAST -> 3
        SkyCondition.MOSTLY_CLOUDY -> 2
        SkyCondition.UNKNOWN -> 1 // 모르는 값을 "맑음"으로 덮지 않음
        SkyCondition.CLEAR -> 0
    }
