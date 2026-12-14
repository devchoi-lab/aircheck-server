package com.seriouschoi.aircheck.core.domain.usecase

import com.seriouschoi.aircheck.core.domain.model.VersionCheckResult
import com.seriouschoi.aircheck.core.domain.port.ServiceVersionPort
import jakarta.inject.Inject
import jakarta.inject.Named

/** 앱이 강제 업데이트 대상인지 확인한다. */
@Named
class CheckAppVersionUseCase @Inject constructor(
    private val serviceVersionPort: ServiceVersionPort
) {
    /**
     * 현재 버전 코드가 최소 버전보다 낮으면 업데이트가 필요하다.
     * 해당 OS의 버전 설정이 없으면 업데이트가 필요 없는 것으로 본다.
     */
    fun execute(osType: String, currentVersionCode: Int): VersionCheckResult {
        val serviceVersion = serviceVersionPort.getServiceVersion(osType)
            ?: return VersionCheckResult(needUpdate = false, updateUrl = null)

        return VersionCheckResult(
            needUpdate = serviceVersion.needsUpdate(currentVersionCode),
            updateUrl = serviceVersion.updateUrl
        )
    }
}
