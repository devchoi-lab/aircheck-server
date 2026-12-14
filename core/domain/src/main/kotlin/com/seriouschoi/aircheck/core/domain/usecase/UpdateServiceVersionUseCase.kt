package com.seriouschoi.aircheck.core.domain.usecase

import com.seriouschoi.aircheck.core.domain.model.ServiceVersion
import com.seriouschoi.aircheck.core.domain.port.ServiceVersionPort
import jakarta.inject.Inject
import jakarta.inject.Named

/** OS별 서비스 버전 설정을 저장한다 (관리자용). */
@Named
class UpdateServiceVersionUseCase @Inject constructor(
    private val serviceVersionPort: ServiceVersionPort
) {
    /** OS 타입은 대문자로 맞춰 저장한다. */
    fun execute(osType: String, minVersionCode: Int, updateUrl: String?): ServiceVersion {
        val serviceVersion = ServiceVersion(
            osType = osType.uppercase(),
            minVersionCode = minVersionCode,
            updateUrl = updateUrl
        )
        return serviceVersionPort.saveServiceVersion(serviceVersion)
    }
}
