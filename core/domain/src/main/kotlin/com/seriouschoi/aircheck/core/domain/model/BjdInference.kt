package com.seriouschoi.aircheck.core.domain.model

/**
 * 글자로 추론한 법정동 (#229). 앱 이벤트 날씨가 일정의 장소를 정할 때 쓴다.
 *
 * @param area 날씨를 볼 읍면동. [level]이 동이 아니면 대표 동이다
 * @param level 글자가 어느 단위까지 맞았는지. 앱은 동이 아니면 대표 동이라는 걸 보여 준다
 *   (예: SIDO면 "서울특별시 (청운동 기준)")
 */
data class BjdInference(
    val area: BjdArea,
    val level: Level
) {
    enum class Level {
        /** 읍면동까지 맞았다. [area]가 그 동이다 */
        DONG,

        /** 시군구까지 맞았다. [area]는 그 시군구의 대표 동이다 */
        SIGUNGU,

        /** 시도만 맞았다. [area]는 그 시도의 대표 동이다 */
        SIDO
    }
}
