package com.seriouschoi.aircheck.core.domain.model.air

import io.swagger.v3.oas.annotations.media.Schema

/**
 * 측정기기 상태 플래그.
 * API에서 null로 내려오면 NORMAL. 값이 있으면 해당 시간대 측정값 신뢰 불가.
 *
 * @param apiValue 에어코리아 API에서 내려오는 한글 문자열. NORMAL은 API가 null을 반환하는 정상 상태.
 */
@Schema(description = "측정기기 상태 플래그")
enum class AirMeasurementStatus(val apiValue: String) {
    @Schema(description = "정상")
    NORMAL(""),

    @Schema(description = "점검및교정")
    INSPECTION_AND_CALIBRATION("점검및교정"),

    @Schema(description = "장비점검")
    EQUIPMENT_CHECK("장비점검"),

    @Schema(description = "자료이상")
    DATA_ABNORMAL("자료이상"),

    @Schema(description = "통신장애")
    COMMUNICATION_FAILURE("통신장애")
}