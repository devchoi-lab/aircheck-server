plugins {
    kotlin("jvm")
    kotlin("plugin.spring")
    kotlin("plugin.serialization")
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":util:kma-region"))
    implementation(project(":util:logging"))

    // Spring
    implementation(libs.spring.boot.starter.web)
    implementation(libs.spring.boot.starter.cache)
    implementation(libs.spring.boot.autoconfigure)
    // 기상청 원본 캐시 (#180)
    implementation(libs.spring.boot.starter.data.redis)
    
    // Kotlin Serialization
    implementation(libs.kotlinx.serialization.json)
    
    // Coroutines
    implementation(libs.kotlinx.coroutines.core)
    
    // Logging
    implementation(libs.kotlin.logging)
    
    // Test
    testImplementation(libs.junit.jupiter)
}
