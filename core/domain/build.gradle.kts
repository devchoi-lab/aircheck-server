plugins {
    id("aircheck.domain")
}

dependencies {
    // domain 의존 규칙(허용·금지)은 build-logic/aircheck.domain에 있고, 어기면 빌드가 멈춘다 (#245)

    // DI 표준 어노테이션 (Jakarta EE / JSR-330) — Spring 비의존
    compileOnly(libs.jakarta.inject.api)

    // 외부 조회 병렬화 (#196). Spring이 아닌 순수 Kotlin 라이브러리
    implementation(libs.kotlinx.coroutines.core)

    // 로깅 유틸리티 (errorWithId 확장함수 포함)
    implementation(project(":util:logging"))

    // Test
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.mockk)
}
