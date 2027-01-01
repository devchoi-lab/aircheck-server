// 모듈들이 같이 쓰는 빌드 설정을 convention plugin으로 둔다 (#245)
// 서버 빌드와 따로 컴파일되는 작은 빌드다. 루트 settings의 includeBuild로 붙는다
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
    // 서버와 같은 버전 카탈로그를 쓴다. 버전은 gradle/libs.versions.toml 한 곳에서만 정한다
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"
