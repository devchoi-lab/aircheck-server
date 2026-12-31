package com.seriouschoi.aircheck.core.domain.model.kma

/**
 * 중기육상예보 날씨 문구 (기상청 wf* 필드). 기상청 문서(하늘상태) 기준.
 *
 * 기상청은 "맑음", "흐리고 비" 같은 문구 하나로 하늘상태와 강수를 함께 내려준다.
 * 앱에 보여 줄 때는 WeatherCondition.of로 바꾼다.
 */
enum class MidLandWeatherType(val kmaText: String?) {
    CLEAR("맑음"),
    MOSTLY_CLOUDY("구름많음"),
    MOSTLY_CLOUDY_RAIN("구름많고 비"),
    MOSTLY_CLOUDY_SNOW("구름많고 눈"),
    MOSTLY_CLOUDY_RAIN_SNOW("구름많고 비/눈"),
    MOSTLY_CLOUDY_SHOWER("구름많고 소나기"),
    OVERCAST("흐림"),
    OVERCAST_RAIN("흐리고 비"),
    OVERCAST_SNOW("흐리고 눈"),
    OVERCAST_RAIN_SNOW("흐리고 비/눈"),
    OVERCAST_SHOWER("흐리고 소나기"),

    /** 값은 왔지만 기상청 문서에 없는 문구 (기상청이 값을 추가했을 때). 값이 없는 것(null)과 구분된다. */
    UNKNOWN(null);

    companion object {
        /** 문구가 일치하는 타입. 앞뒤 공백은 무시한다. 일치하는 것이 없으면 [UNKNOWN]. */
        fun fromKmaText(text: String): MidLandWeatherType = text.trim().let { t ->
            entries.firstOrNull { it.kmaText == t }
        } ?: UNKNOWN
    }
}
