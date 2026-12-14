plugins {
    kotlin("jvm")
}

dependencies {
    // domain 의존 규칙: 바깥 라이브러리 버전이 바뀌어도 흔들리지 않게 순수 Java·Kotlin 위주로 둔다.
    // - 허용: 언어 확장·표준 명세(kotlinx-coroutines, jakarta.inject), 프레임워크 없는 util:*
    // - 금지: Spring, Jackson, JPA, Swagger, infra:* 등. 문서 설명은 feature 쪽 DTO에 붙인다 (#184, #198)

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
