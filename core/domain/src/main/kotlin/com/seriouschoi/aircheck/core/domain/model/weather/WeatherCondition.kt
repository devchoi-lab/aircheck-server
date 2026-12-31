// 날씨 상태 사이의 순서(impact)만 뜻하는 값이라 숫자로 둔다 (#240)
@file:Suppress("MagicNumber")

package com.seriouschoi.aircheck.core.domain.model.weather

import com.seriouschoi.aircheck.core.domain.model.kma.MidLandWeatherType
import com.seriouschoi.aircheck.core.domain.model.kma.PrecipitationType
import com.seriouschoi.aircheck.core.domain.model.kma.SkyCondition

/**
 * 앱에 보여 줄 날씨상태. (#184)
 *
 * 단기예보(SKY·PTY 코드)와 중기예보(문구)가 체계가 달라서,
 * 둘 다 이 타입으로 바꿔 현재·시간별·일별에 같이 쓴다.
 *
 * 강수가 있으면 하늘상태(흐림·구름많음)는 구분하지 않는다.
 * 비가 오는지가 중요하지, 흐리고 비인지 구름많고 비인지는 사용자가 신경 쓰지 않는다.
 *
 * @param impact 사용자에게 영향이 큰 날씨일수록 크다.
 *   여러 값 중 하나를 고를 때 쓴다 ([mostImpactful]).
 */
enum class WeatherCondition(val impact: Int) {
    CLEAR(0),
    MOSTLY_CLOUDY(2),
    OVERCAST(3),

    // 소나기는 짧고 국지적이라 비보다 아래
    SHOWER(10),
    RAIN(20),

    // 눈은 우산 말고도 교통·빙판 대비가 필요해 비보다 위
    SNOW(30),

    // 비/눈은 우산과 눈 대비가 모두 필요
    RAIN_SNOW(40),

    /** 기상청 문서에 없는 값. 모르는 값을 "맑음"으로 덮지 않으려고 맑음보다 위에 둔다. */
    UNKNOWN(1);

    companion object {
        /**
         * 단기예보 하늘상태(SKY)와 강수형태(PTY)를 날씨상태로 바꾼다.
         *
         * - 강수가 없으면 하늘상태 그대로. 하늘상태를 모르면 null.
         * - 강수가 있으면 강수만 본다.
         * - 초단기에만 있는 강수는 가까운 값으로 합친다.
         *   빗방울 → 비, 빗방울눈날림 → 비/눈, 눈날림 → 눈.
         * - 강수형태가 문서에 없는 값이면 [UNKNOWN].
         * - 강수형태를 모르면(null) 강수 없음으로 보지 않고 null.
         */
        fun of(sky: SkyCondition?, precipitation: PrecipitationType?): WeatherCondition? =
            when (precipitation) {
                null -> null
                PrecipitationType.UNKNOWN -> UNKNOWN
                PrecipitationType.NONE -> when (sky) {
                    null -> null
                    SkyCondition.CLEAR -> CLEAR
                    SkyCondition.MOSTLY_CLOUDY -> MOSTLY_CLOUDY
                    SkyCondition.OVERCAST -> OVERCAST
                    SkyCondition.UNKNOWN -> UNKNOWN
                }
                PrecipitationType.RAIN, PrecipitationType.RAINDROP -> RAIN
                PrecipitationType.RAIN_SNOW, PrecipitationType.RAINDROP_SNOW_FLURRY -> RAIN_SNOW
                PrecipitationType.SNOW, PrecipitationType.SNOW_FLURRY -> SNOW
                PrecipitationType.SHOWER -> SHOWER
            }

        /** 중기예보 문구 타입을 날씨상태로 바꾼다. 강수가 있으면 하늘상태는 버린다. */
        fun of(midLand: MidLandWeatherType): WeatherCondition = when (midLand) {
            MidLandWeatherType.CLEAR -> CLEAR
            MidLandWeatherType.MOSTLY_CLOUDY -> MOSTLY_CLOUDY
            MidLandWeatherType.OVERCAST -> OVERCAST
            MidLandWeatherType.MOSTLY_CLOUDY_RAIN, MidLandWeatherType.OVERCAST_RAIN -> RAIN
            MidLandWeatherType.MOSTLY_CLOUDY_SNOW, MidLandWeatherType.OVERCAST_SNOW -> SNOW
            MidLandWeatherType.MOSTLY_CLOUDY_RAIN_SNOW,
            MidLandWeatherType.OVERCAST_RAIN_SNOW -> RAIN_SNOW
            MidLandWeatherType.MOSTLY_CLOUDY_SHOWER, MidLandWeatherType.OVERCAST_SHOWER -> SHOWER
            MidLandWeatherType.UNKNOWN -> UNKNOWN
        }
    }
}

/** 사용자에게 영향이 가장 큰 날씨상태. 비어 있으면 null. */
fun Iterable<WeatherCondition>.mostImpactful(): WeatherCondition? = maxByOrNull { it.impact }
