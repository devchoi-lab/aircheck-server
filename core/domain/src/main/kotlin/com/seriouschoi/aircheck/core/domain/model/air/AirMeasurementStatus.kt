package com.seriouschoi.aircheck.core.domain.model.air

/**
 * 측정자료 상태 (에어코리아 *Flag 필드).
 * API에서 null로 내려오면 NORMAL. 값이 있으면 해당 시간대 측정값을 믿을 수 없다.
 *
 * @param apiValue 에어코리아 API가 내려주는 한글 문자열. NORMAL은 API가 null을 주는 정상 상태.
 */
enum class AirMeasurementStatus(val apiValue: String) {
    NORMAL(""),
    INSPECTION_AND_CALIBRATION("점검및교정"),
    EQUIPMENT_CHECK("장비점검"),
    DATA_ABNORMAL("자료이상"),
    COMMUNICATION_FAILURE("통신장애")
}
