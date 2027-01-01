// core:domain 모듈 설정 (#245)
// 도메인은 바깥 라이브러리 버전이 바뀌어도 흔들리지 않게 순수 Java·Kotlin 위주로 둔다.
// - 허용: 언어 확장·표준 명세(kotlinx-coroutines, jakarta.inject), 프레임워크 없는 util:*
// - 금지: 아래 표의 프레임워크. 문서 설명은 feature 쪽 DTO에 붙인다 (#184, #198)
// 전에는 주석으로만 있어서 어겨도 빌드가 통과했다. 이제 금지 라이브러리가 들어오면 빌드가 멈춘다.
// 클래스패스에 없으면 코드에서 import해도 컴파일이 안 되니, 의존성만 막으면 코드도 같이 막힌다
plugins {
    id("aircheck.kotlin")
}

// 전이 의존성까지 본다. util:* 모듈이 Spring을 끌고 와도 잡힌다
val forbiddenGroups = listOf(
    "org.springframework",
    "com.fasterxml.jackson",
    "jakarta.persistence",
    "org.hibernate",
    "io.swagger",
    "org.springdoc",
)

configurations.matching { it.name == "compileClasspath" || it.name == "runtimeClasspath" }
    .configureEach {
        val configurationName = name
        incoming.afterResolve {
            val found = resolutionResult.allComponents
                .mapNotNull { it.moduleVersion }
                .filter { module -> forbiddenGroups.any { module.group.startsWith(it) } }
                .map { "${it.group}:${it.name}" }
            if (found.isNotEmpty()) {
                throw GradleException(
                    "${project.path}의 ${configurationName}에 도메인 금지 라이브러리가 있다: $found " +
                        "(build-logic/aircheck.domain)"
                )
            }
        }
    }
