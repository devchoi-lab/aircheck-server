plugins {
    kotlin("jvm")
}

dependencies {
    // OpenAPI(Swagger) 의존은 두지 않는다. domain은 바깥(API 문서)을 모르게 둔다 (#184, #193).
    // 응답으로 나가는 도메인 모델도 @Schema 없이 이름·타입만 문서에 나온다.
    // 설명이 꼭 필요하면 feature 쪽에 응답 DTO를 두고 거기에 붙인다.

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
