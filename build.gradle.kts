import io.gitlab.arturbosch.detekt.report.ReportMergeTask

// 플러그인 버전은 여기서 한 번만 올린다(apply false). 모듈은 build-logic의 convention plugin을 쓴다 (#245)
plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.spring) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.jpa) apply false
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.dependency.management) apply false
    alias(libs.plugins.detekt)
}

// 모듈마다 나온 detekt SARIF를 하나로 합친다. CI가 이 파일 하나를 code scanning에 올린다 (#237)
// 모듈 쪽 설정(SARIF 켜기, 이 작업에 넣기)은 build-logic/aircheck.kotlin에 있다 (#245)
val detektReportMerge by tasks.registering(ReportMergeTask::class) {
    output.set(layout.buildDirectory.file("reports/detekt/merge.sarif"))
}

allprojects {
    group = "com.seriouschoi"
    version = "0.0.1-SNAPSHOT"

    repositories {
        mavenCentral()
    }
}
