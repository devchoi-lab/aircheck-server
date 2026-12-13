plugins {
    kotlin("jvm")
}

dependencies {
    // OpenAPI Schema annotations
    // 새 코드에서는 쓰지 않는다. domain은 바깥(API 문서)을 모르게 둔다 (#184).
    // 응답으로 나가는 도메인 모델도 @Schema 없이 이름·타입만 문서에 나오게 한다.
    // 설명이 꼭 필요하면 feature 쪽에 응답 DTO를 두고 거기에 붙인다.
    // 남은 사용처(AirQuality, Deprecated ShortForecast)를 정리하면 이 의존을 지운다.
    compileOnly(libs.swagger.annotations)

    // DI 표준 어노테이션 (Jakarta EE / JSR-330) — Spring 비의존
    compileOnly(libs.jakarta.inject.api)

    // 로깅 유틸리티 (errorWithId 확장함수 포함)
    implementation(project(":util:logging"))

    // Test
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.mockk)
}
