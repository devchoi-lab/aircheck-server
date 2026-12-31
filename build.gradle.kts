import io.gitlab.arturbosch.detekt.Detekt
import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import io.gitlab.arturbosch.detekt.report.ReportMergeTask

plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.spring) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.jpa) apply false
    alias(libs.plugins.spring.boot) apply false
    alias(libs.plugins.dependency.management)
    alias(libs.plugins.detekt)
}

// subprojects 블록 안에서는 libs 접근자를 사용할 수 없으므로, 블록 밖에서 값을 변수로 선언해 참조한다.
val springBootBom = libs.spring.boot.bom.get().toString()

// 모듈마다 나온 detekt SARIF를 하나로 합친다. CI가 이 파일 하나를 code scanning에 올린다 (#237)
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

subprojects {
    apply(plugin = "io.spring.dependency-management")

    the<io.spring.gradle.dependencymanagement.dsl.DependencyManagementExtension>().apply {
        imports {
            mavenBom(springBootBom)
        }
    }

    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
        kotlinOptions {
            freeCompilerArgs = listOf("-Xjsr305=strict")
            jvmTarget = "17"
        }
    }

    tasks.withType<Test> {
        useJUnitPlatform()
    }

    // detekt 기본 규칙을 쓴다. 경고가 있어도 빌드는 실패시키지 않는다.
    // 경고는 code scanning이 모아서 보이고, PR에는 새로 생긴 경고만 보인다 (#237)
    apply(plugin = "io.gitlab.arturbosch.detekt")
    the<DetektExtension>().apply {
        buildUponDefaultConfig = true
        // 기본 규칙에서 바꾼 것과 이유는 이 파일에 적는다 (#240)
        config.setFrom(rootProject.file("config/detekt/detekt.yml"))
        ignoreFailures = true
    }
    tasks.withType<Detekt> {
        jvmTarget = "17"
        reports {
            sarif.required.set(true)
            html.required.set(false)
            xml.required.set(false)
            txt.required.set(false)
            md.required.set(false)
        }
        // 파일 위치를 레포 기준 상대 경로로 적어야 code scanning이 코드 줄에 붙인다
        basePath = rootDir.absolutePath
        finalizedBy(detektReportMerge)
    }
    // 스프링 의존성 관리가 detekt 실행용 Kotlin까지 1.9로 바꿔서 detekt가 안 돈다.
    // detekt 실행용(detekt 설정)만 detekt가 만들어진 Kotlin 버전으로 둔다. 우리 코드 빌드와는 상관없다
    configurations.matching { it.name == "detekt" }.all {
        resolutionStrategy.eachDependency {
            if (requested.group == "org.jetbrains.kotlin") useVersion("2.0.21")
        }
    }
    detektReportMerge {
        input.from(tasks.withType<Detekt>().map { it.sarifReportFile })
    }
}
