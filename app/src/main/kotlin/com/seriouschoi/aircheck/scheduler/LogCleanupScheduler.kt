package com.seriouschoi.aircheck.scheduler

import com.seriouschoi.aircheck.core.domain.usecase.CleanupApiCallLogsUseCase
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class LogCleanupScheduler(
    private val cleanupApiCallLogsUseCase: CleanupApiCallLogsUseCase
) {
    private val log = LoggerFactory.getLogger(javaClass)
    
    companion object {
        const val RETENTION_DAYS = 30
    }
    
    /**
     * 매일 새벽 3시에 30일 지난 로그 삭제
     */
    @Scheduled(cron = "0 0 3 * * *")
    fun cleanupOldLogs() {
        log.info("API 로그 정리 시작 (보관 기간: ${RETENTION_DAYS}일)")
        
        try {
            val deletedCount = cleanupApiCallLogsUseCase.execute(RETENTION_DAYS)
            log.info("API 로그 정리 완료: ${deletedCount}건 삭제")
        // 스케줄 작업의 맨 바깥이라, 어떤 실패든 로그로 남기고 다음 날 다시 돈다 (#240)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            log.error("API 로그 정리 실패: ${e.message}", e)
        }
    }
}
