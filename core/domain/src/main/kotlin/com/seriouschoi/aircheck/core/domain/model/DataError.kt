package com.seriouschoi.aircheck.core.domain.model

/**
 * 결과 항목별 에러 정보.
 * target: 어느 항목의 에러인지.
 * errorCode: 클라이언트가 UI 분기에 사용.
 * errorId: 서버 로그에서 grep으로 추적 가능한 UUID.
 */
data class DataError(
    val target: DataErrorTarget,
    val errorCode: DataErrorCode,
    val errorId: String
)

/** 에러가 난 항목. */
enum class DataErrorTarget {
    @Deprecated("기존 날씨 API 전용. 새 코드는 ULTRA_SRT_NCST·VILAGE_FCST를 쓴다. (#184)")
    SHORT_FORECAST,     // 초단기실황 + 단기예보 (기존 API)
    ULTRA_SRT_NCST,     // 초단기실황
    VILAGE_FCST,        // 단기예보
    VILAGE_FCST_OF_DAY, // 그날 00시부터의 단기예보 (일별 최저·최고기온용)
    MID_LAND_FORECAST,  // 중기육상예보
    MID_TA_FORECAST,    // 중기기온예보
    AIR_QUALITY         // 대기질
}

/**
 * 에러코드.
 */
enum class DataErrorCode {
    API_UNAVAILABLE     // 외부 API 호출 실패
}
