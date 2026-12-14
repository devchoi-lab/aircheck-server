package com.seriouschoi.aircheck.core.domain.usecase

import com.seriouschoi.aircheck.core.domain.model.ServiceVersion
import com.seriouschoi.aircheck.core.domain.port.ServiceVersionPort
import jakarta.inject.Inject
import jakarta.inject.Named

/** OS별 서비스 버전 설정을 조회한다 (관리자용). */
@Named
class GetServiceVersionUseCase @Inject constructor(
    private val serviceVersionPort: ServiceVersionPort
) {
    /** 설정이 없으면 null. */
    fun execute(osType: String): ServiceVersion? =
        serviceVersionPort.getServiceVersion(osType)
}
