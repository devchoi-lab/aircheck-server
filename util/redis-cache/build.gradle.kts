plugins {
    kotlin("jvm")
    kotlin("plugin.spring")
}

dependencies {
    implementation(project(":util:logging"))

    // StringRedisTemplate + ObjectMapper(JSON)
    api(libs.spring.boot.starter.data.redis)
    implementation(libs.spring.boot.starter.web)
}
