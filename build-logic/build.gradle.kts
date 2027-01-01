// convention plugin은 src/main/kotlin의 *.gradle.kts 파일 하나가 플러그인 하나다 (#245)
// 파일 이름이 플러그인 id다. 예: aircheck.spring.gradle.kts → id("aircheck.spring")
plugins {
    `kotlin-dsl`
}

dependencies {
    // 플러그인 jar는 컴파일에만 쓴다. 실행할 때는 루트 build.gradle.kts가 apply false로 올려 둔 것을 쓴다
    // implementation으로 넣으면 같은 플러그인이 두 번 올라가 버전이 꼬인다
    compileOnly(libs.kotlin.gradle.plugin)
    compileOnly(libs.dependency.management.gradle.plugin)
    compileOnly(libs.detekt.gradle.plugin)

    // 플러그인 안에서도 모듈처럼 libs.spring.boot.bom으로 쓰게 한다.
    // Gradle이 만든 카탈로그 클래스(LibrariesForLibs)가 든 jar를 컴파일 경로에 넣는다
    compileOnly(files(libs.javaClass.superclass.protectionDomain.codeSource.location))
}
