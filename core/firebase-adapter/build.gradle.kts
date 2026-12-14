plugins {
    kotlin("jvm")
    kotlin("plugin.spring")
}

dependencies {
    // Spring
    implementation(libs.spring.context)
    implementation(libs.spring.web)
    
    // Jakarta
    implementation(libs.jakarta.servlet.api)
    implementation(libs.jakarta.annotation.api)
    
    // JWT 검증
    implementation(libs.java.jwt)
    implementation(libs.jwks.rsa)
    
    // Logging
    implementation(libs.slf4j.api)
}
