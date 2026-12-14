package com.seriouschoi.aircheck.core.domain.usecase

import com.seriouschoi.aircheck.core.domain.port.ApiUsagePort
import com.seriouschoi.aircheck.core.domain.port.HourlyStats
import jakarta.inject.Inject
import jakarta.inject.Named
import java.time.LocalDate

/** 하루의 외부 API 사용량을 시간대별로 조회한다 (관리자용). */
@Named
class GetHourlyApiUsageUseCase @Inject constructor(
    private val apiUsagePort: ApiUsagePort
) {
    fun execute(date: LocalDate): List<HourlyStats> = apiUsagePort.getHourlyStats(date)
}
