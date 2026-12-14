package com.seriouschoi.aircheck.core.domain.model

/** 앱 버전 확인 결과. 업데이트가 필요하면 스토어 주소를 함께 준다. */
data class VersionCheckResult(
    val needUpdate: Boolean,
    val updateUrl: String?
)
