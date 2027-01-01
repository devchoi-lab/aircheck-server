// Spring 빈을 만드는 모듈의 공통 설정 (#245)
// plugin.spring은 @Component 등이 붙은 Kotlin 클래스를 open으로 만든다. Spring이 프록시를 만들려면 필요하다
plugins {
    id("aircheck.kotlin")
}

pluginManager.apply("org.jetbrains.kotlin.plugin.spring")
