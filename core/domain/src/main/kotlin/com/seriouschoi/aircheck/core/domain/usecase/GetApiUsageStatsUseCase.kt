package com.seriouschoi.aircheck.core.domain.usecase

import com.seriouschoi.aircheck.core.domain.port.ApiUsagePort
import com.seriouschoi.aircheck.core.domain.port.ApiUsageStats
import jakarta.inject.Inject
import jakarta.inject.Named
import java.time.LocalDate

/** 기간별 외부 API 사용량을 조회한다 (관리자용). */
@Named
class GetApiUsageStatsUseCase @Inject constructor(
    private val apiUsagePort: ApiUsagePort
) {
    fun execute(startDate: LocalDate, endDate: LocalDate): List<ApiUsageStats> =
        apiUsagePort.getStats(startDate, endDate)
}
