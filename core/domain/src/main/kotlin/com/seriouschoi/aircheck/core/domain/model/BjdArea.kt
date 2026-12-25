package com.seriouschoi.aircheck.core.domain.model

/**
 * 법정동(法定洞) 검색 결과 하나 (#216).
 *
 * 앱은 위치를 저장할 때 이 값을 그대로 담고, 날씨를 볼 때 법정동을 다시 찾지 않는다.
 *
 * @param code        법정동 코드 (10자리). 앱과 서버가 같은 지역을 이 값으로 부른다
 * @param doName      시도 이름 (예: 서울특별시)
 * @param sigunguName 시군구 이름 (예: 강남구). 세종도 "세종시"로 있어서 비지 않는다
 * @param dongName    읍면동 이름 (예: 역삼동)
 * @param lat         법정동 대표 위도. 날씨를 이 좌표로 요청한다
 * @param lng         법정동 대표 경도
 */
data class BjdArea(
    val code: String,
    val doName: String,
    val sigunguName: String,
    val dongName: String,
    val lat: Double,
    val lng: Double
)
