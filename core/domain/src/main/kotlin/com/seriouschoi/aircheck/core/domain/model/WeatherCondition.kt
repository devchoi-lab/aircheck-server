package com.seriouschoi.aircheck.core.domain.model

/**
 * 앱에 보여 줄 날씨상태. (#184)
 *
 * 하늘상태(맑음·구름많음·흐림)와 강수(비·눈·비/눈·소나기)를 묶은 값이다.
 * 단기예보(SKY·PTY 코드)와 중기예보(문구)가 체계가 달라서, 둘 다 이 타입으로 바꿔 현재·시간별·일별에 같이 쓴다.
 * 요소는 중기예보 문구([MidLandWeatherType])와 같다.
 *
 * @param priority 사용자에게 영향이 큰 날씨일수록 크다. 여러 값 중 하나를 고를 때 쓴다 ([mostImpactful]).
 */
enum class WeatherCondition(val priority: Int) {
    CLEAR(0),
    MOSTLY_CLOUDY(2),
    OVERCAST(3),

    // 소나기는 짧고 국지적이라 비보다 아래
    MOSTLY_CLOUDY_SHOWER(10),
    OVERCAST_SHOWER(11),
    MOSTLY_CLOUDY_RAIN(20),
    OVERCAST_RAIN(21),

    // 눈은 우산 말고도 교통·빙판 대비가 필요해 비보다 위
    MOSTLY_CLOUDY_SNOW(30),
    OVERCAST_SNOW(31),

    // 비/눈은 우산과 눈 대비가 모두 필요
    MOSTLY_CLOUDY_RAIN_SNOW(40),
    OVERCAST_RAIN_SNOW(41),

    /** 기상청 문서에 없는 값. 모르는 값을 "맑음"으로 덮지 않으려고 맑음보다 위에 둔다. */
    UNKNOWN(1);

    companion object {
        /**
         * 단기예보 하늘상태(SKY)와 강수형태(PTY)를 날씨상태로 바꾼다.
         *
         * - 강수가 없으면 하늘상태 그대로. 하늘상태를 모르면 null.
         * - 강수가 있으면 하늘이 흐림이거나 하늘을 모를 때(비가 오면 대개 흐림) 흐리고 X, 맑음·구름많음이면 구름많고 X.
         *   ("맑고 비"는 중기예보에 없어 구름많고 X로 합친다)
         * - 초단기에만 있는 강수는 가까운 값으로 합친다: 빗방울 → 비, 빗방울눈날림 → 비/눈, 눈날림 → 눈.
         * - 강수형태가 문서에 없는 값이면 [UNKNOWN]. 강수형태를 모르면(null) 강수 없음으로 보지 않고 null.
         */
        fun of(sky: SkyCondition?, precipitation: PrecipitationType?): WeatherCondition? {
            val overcast = sky == null || sky == SkyCondition.OVERCAST || sky == SkyCondition.UNKNOWN
            return when (precipitation) {
                null -> null
                PrecipitationType.UNKNOWN -> UNKNOWN
                PrecipitationType.NONE -> when (sky) {
                    null -> null
                    SkyCondition.CLEAR -> CLEAR
                    SkyCondition.MOSTLY_CLOUDY -> MOSTLY_CLOUDY
                    SkyCondition.OVERCAST -> OVERCAST
                    SkyCondition.UNKNOWN -> UNKNOWN
                }
                PrecipitationType.RAIN, PrecipitationType.RAINDROP ->
                    if (overcast) OVERCAST_RAIN else MOSTLY_CLOUDY_RAIN
                PrecipitationType.RAIN_SNOW, PrecipitationType.RAINDROP_SNOW_FLURRY ->
                    if (overcast) OVERCAST_RAIN_SNOW else MOSTLY_CLOUDY_RAIN_SNOW
                PrecipitationType.SNOW, PrecipitationType.SNOW_FLURRY ->
                    if (overcast) OVERCAST_SNOW else MOSTLY_CLOUDY_SNOW
                PrecipitationType.SHOWER ->
                    if (overcast) OVERCAST_SHOWER else MOSTLY_CLOUDY_SHOWER
            }
        }

        /** 중기예보 문구 타입을 날씨상태로 바꾼다. 요소가 같아 이름으로 옮긴다. */
        fun of(midLand: MidLandWeatherType): WeatherCondition = valueOf(midLand.name)
    }
}

/** 사용자에게 영향이 가장 큰 날씨상태. 비어 있으면 null. */
fun Iterable<WeatherCondition>.mostImpactful(): WeatherCondition? = maxByOrNull { it.priority }
