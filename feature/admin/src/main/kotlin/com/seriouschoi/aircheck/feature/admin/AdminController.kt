package com.seriouschoi.aircheck.feature.admin

import com.seriouschoi.aircheck.core.domain.model.ServiceVersion
import com.seriouschoi.aircheck.core.domain.port.ApiUsageStats
import com.seriouschoi.aircheck.core.domain.port.HourlyStats
import com.seriouschoi.aircheck.core.domain.usecase.CleanupApiCallLogsUseCase
import com.seriouschoi.aircheck.core.domain.usecase.GetApiUsageStatsUseCase
import com.seriouschoi.aircheck.core.domain.usecase.GetHourlyApiUsageUseCase
import com.seriouschoi.aircheck.core.domain.usecase.GetServiceVersionUseCase
import com.seriouschoi.aircheck.core.domain.usecase.GetTodayApiUsageUseCase
import com.seriouschoi.aircheck.core.domain.usecase.UpdateServiceVersionUseCase
import java.time.LocalDate
import org.springframework.beans.factory.annotation.Value
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

@RestController
@RequestMapping("/admin")
class AdminController(
    private val getTodayApiUsageUseCase: GetTodayApiUsageUseCase,
    private val getApiUsageStatsUseCase: GetApiUsageStatsUseCase,
    private val getHourlyApiUsageUseCase: GetHourlyApiUsageUseCase,
    private val cleanupApiCallLogsUseCase: CleanupApiCallLogsUseCase,
    private val getServiceVersionUseCase: GetServiceVersionUseCase,
    private val updateServiceVersionUseCase: UpdateServiceVersionUseCase,
    @Value("\${admin.api-key}") private val adminApiKey: String
) {
    
    private fun validateApiKey(key: String?) {
        if (key != adminApiKey) {
            throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid API Key")
        }
    }
    
    /**
     * 오늘 API 사용량 조회
     */
    @GetMapping("/api-usage/today")
    fun getTodayUsage(
        @RequestHeader("X-Admin-Key") apiKey: String?
    ): ApiUsageResponse {
        validateApiKey(apiKey)
        val stats = getTodayApiUsageUseCase.execute()
        return ApiUsageResponse(
            date = LocalDate.now(),
            stats = stats,
            limits = API_LIMITS
        )
    }
    
    /**
     * 기간별 API 사용량 조회
     */
    @GetMapping("/api-usage")
    fun getUsage(
        @RequestHeader("X-Admin-Key") apiKey: String?,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) 
        startDate: LocalDate,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) 
        endDate: LocalDate
    ): List<ApiUsageStats> {
        validateApiKey(apiKey)
        return getApiUsageStatsUseCase.execute(startDate, endDate)
    }
    
    /**
     * API 잔여 호출 수 조회
     */
    @GetMapping("/api-usage/remaining")
    fun getRemainingCalls(
        @RequestHeader("X-Admin-Key") apiKey: String?
    ): Map<String, RemainingCalls> {
        validateApiKey(apiKey)
        val stats = getTodayApiUsageUseCase.execute()
        
        return API_LIMITS.mapValues { (apiType, limit) ->
            val used = stats.find { it.apiType == apiType }?.callCount ?: 0
            RemainingCalls(
                limit = limit,
                used = used,
                remaining = limit - used,
                usagePercent = if (limit > 0) (used.toDouble() / limit * 100) else 0.0
            )
        }
    }
    
    /**
     * 시간대별 통계 조회
     */
    @GetMapping("/api-usage/hourly")
    fun getHourlyStats(
        @RequestHeader("X-Admin-Key") apiKey: String?,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        date: LocalDate?
    ): List<HourlyStats> {
        validateApiKey(apiKey)
        return getHourlyApiUsageUseCase.execute(date ?: LocalDate.now())
    }
    
    /**
     * 수동 로그 정리
     */
    @DeleteMapping("/api-usage/cleanup")
    fun cleanupLogs(
        @RequestHeader("X-Admin-Key") apiKey: String?,
        @RequestParam(defaultValue = "30") retentionDays: Int
    ): Map<String, Any> {
        validateApiKey(apiKey)
        val deleted = cleanupApiCallLogsUseCase.execute(retentionDays)
        return mapOf(
            "deletedCount" to deleted,
            "retentionDays" to retentionDays
        )
    }
    
    // ─────────────────────────────────────────────────────────────────────────
    // Service Version Management (강제 업데이트)
    // ─────────────────────────────────────────────────────────────────────────
    
    /**
     * 서비스 버전 조회
     */
    @GetMapping("/service-version/{osType}")
    fun getServiceVersion(
        @RequestHeader("X-Admin-Key") apiKey: String?,
        @PathVariable osType: String
    ): ServiceVersion? {
        validateApiKey(apiKey)
        return getServiceVersionUseCase.execute(osType)
    }
    
    /**
     * 서비스 버전 설정/업데이트
     */
    @PostMapping("/service-version")
    fun updateServiceVersion(
        @RequestHeader("X-Admin-Key") apiKey: String?,
        @RequestBody request: ServiceVersionRequest
    ): ServiceVersion {
        validateApiKey(apiKey)
        return updateServiceVersionUseCase.execute(
            osType = request.osType,
            minVersionCode = request.minVersionCode,
            updateUrl = request.updateUrl
        )
    }
    
    companion object {
        val API_LIMITS = mapOf(
            "OPEN_METEO" to 10_000L,
            "AIR_KOREA" to 10_000L,
            "KMA_ULTRA_SRT_NCST" to 100_000L,
            "KMA_ULTRA_SRT_FCST" to 100_000L,
            "KMA_VILAGE_FCST" to 100_000L,
            "KMA_MID_FCST" to 100_000L,
        )
    }
}

data class ServiceVersionRequest(
    val osType: String,
    val minVersionCode: Int,
    val updateUrl: String? = null
)

data class ApiUsageResponse(
    val date: LocalDate,
    val stats: List<ApiUsageStats>,
    val limits: Map<String, Long>
)

data class RemainingCalls(
    val limit: Long,
    val used: Long,
    val remaining: Long,
    val usagePercent: Double
)
