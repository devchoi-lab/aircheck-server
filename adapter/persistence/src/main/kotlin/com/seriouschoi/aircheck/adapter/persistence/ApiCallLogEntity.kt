package com.seriouschoi.aircheck.adapter.persistence

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import java.time.LocalDateTime


@Entity
@Table(
    name = "api_call_log",
    indexes = [
        Index(name = "idx_api_call_log_called_at", columnList = "calledAt"),
        Index(name = "idx_api_call_log_type_called_at", columnList = "apiType, calledAt")
    ]
)
class ApiCallLogEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,
    
    @Column(nullable = false, length = 50)
    val apiType: String,
    
    @Column(nullable = false)
    val calledAt: LocalDateTime = LocalDateTime.now(),
    
    @Column(nullable = false)
    val success: Boolean,
    
    @Column(nullable = false)
    val responseTimeMs: Long = 0,
    
    @Column(length = ERROR_MESSAGE_LENGTH)
    val errorMessage: String? = null
) {
    companion object {
        // DB 열 길이. 저장할 때도 이 길이로 자른다
        const val ERROR_MESSAGE_LENGTH = 500
    }
}
