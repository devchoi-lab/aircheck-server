import io.gitlab.arturbosch.detekt.Detekt
import io.gitlab.arturbosch.detekt.extensions.DetektExtension
import io.gitlab.arturbosch.detekt.report.ReportMergeTask
import io.spring.gradle.dependencymanagement.dsl.DependencyManagementExtension
import org.gradle.accessors.dm.LibrariesForLibs
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

// 모든 Kotlin 모듈의 공통 설정 (#245). 전에는 루트 build.gradle.kts의 subprojects { }에 있었다
val libs = the<LibrariesForLibs>()

pluginManager.apply("org.jetbrains.kotlin.jvm")

// 라이브러리 버전은 Spring Boot BOM을 따른다. 카탈로그 규칙은 libs.versions.toml 맨 위에 있다
pluginManager.apply("io.spring.dependency-management")
extensions.configure<DependencyManagementExtension> {
    imports {
        mavenBom(libs.spring.boot.bom.get().toString())
    }
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        freeCompilerArgs.add("-Xjsr305=strict")
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}

// ── 모듈 방향 ────────────────────────────────────────────────────────────────
// 헥사고날 구조(app → domain ← adapter)를 빌드가 지킨다. 어기는 project 의존을 넣으면 빌드가 멈춘다
// 맨 앞 경로가 층이다. 예: :adapter:kma → adapter. 표에 없는 층(app)은 모든 모듈을 붙일 수 있다
val allowedLayers = mapOf(
    "core" to setOf("util"),
    "util" to setOf("util"),
    "infra" to setOf("util"),
    "adapter" to setOf("core", "util", "infra"),
    "feature" to setOf("core", "util"),
)

fun layerOf(path: String): String = path.removePrefix(":").substringBefore(":")

val myLayer = layerOf(path)
allowedLayers[myLayer]?.let { allowed ->
    configurations.configureEach {
        dependencies.withType<ProjectDependency>().configureEach {
            val target = layerOf(path)
            if (target !in allowed) {
                throw GradleException(
                    "${project.path}($myLayer)는 ${path}(${target})를 의존할 수 없다. " +
                        "${myLayer} 층이 붙일 수 있는 층: $allowed (build-logic/aircheck.kotlin)"
                )
            }
        }
    }
}

// ── 정적 분석 ────────────────────────────────────────────────────────────────
// detekt 기본 규칙을 쓴다. 경고가 있어도 빌드는 실패시키지 않는다.
// 경고는 code scanning이 모아서 보이고, PR에는 새로 생긴 경고만 보인다 (#237)
pluginManager.apply("io.gitlab.arturbosch.detekt")
extensions.configure<DetektExtension> {
    buildUponDefaultConfig = true
    // 기본 규칙에서 바꾼 것과 이유는 이 파일에 적는다 (#240)
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
    ignoreFailures = true
}

// 모듈마다 나온 SARIF는 루트의 detektReportMerge가 하나로 합친다 (#237)
val detektReportMerge = rootProject.tasks.named<ReportMergeTask>("detektReportMerge")
tasks.withType<Detekt>().configureEach {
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
detektReportMerge.configure {
    input.from(tasks.withType<Detekt>().map { it.sarifReportFile })
}

// 스프링 의존성 관리가 detekt 실행용 Kotlin까지 1.9로 바꿔서 detekt가 안 돈다.
// detekt 실행용(detekt 설정)만 detekt가 만들어진 Kotlin 버전으로 둔다. 우리 코드 빌드와는 상관없다
configurations.matching { it.name == "detekt" }.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin") useVersion("2.0.21")
    }
}
