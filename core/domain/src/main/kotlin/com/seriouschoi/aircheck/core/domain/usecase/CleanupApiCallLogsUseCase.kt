package com.seriouschoi.aircheck.core.domain.usecase

import com.seriouschoi.aircheck.core.domain.port.ApiUsagePort
import jakarta.inject.Inject
import jakarta.inject.Named

/** 보관 기간이 지난 외부 API 호출 로그를 지운다 (관리자 수동 정리, 매일 스케줄러). */
@Named
class CleanupApiCallLogsUseCase @Inject constructor(
    private val apiUsagePort: ApiUsagePort
) {
    /** 지운 로그 수를 돌려준다. */
    fun execute(retentionDays: Int): Int = apiUsagePort.cleanupOldLogs(retentionDays)
}
