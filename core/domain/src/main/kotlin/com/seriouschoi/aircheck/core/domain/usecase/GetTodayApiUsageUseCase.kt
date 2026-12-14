package com.seriouschoi.aircheck.core.domain.usecase

import com.seriouschoi.aircheck.core.domain.port.ApiUsagePort
import com.seriouschoi.aircheck.core.domain.port.ApiUsageStats
import jakarta.inject.Inject
import jakarta.inject.Named

/** 오늘 외부 API 사용량을 API 종류별로 조회한다 (관리자용). */
@Named
class GetTodayApiUsageUseCase @Inject constructor(
    private val apiUsagePort: ApiUsagePort
) {
    fun execute(): List<ApiUsageStats> = apiUsagePort.getTodayStats()
}
