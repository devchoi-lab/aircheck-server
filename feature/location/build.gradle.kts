plugins {
    kotlin("jvm")
    kotlin("plugin.spring")
}

dependencies {
    implementation(project(":core:domain"))

    // Spring Web (Controller)
    implementation(libs.spring.boot.starter.web)

    // OpenAPI / Swagger
    implementation(libs.springdoc.openapi.webmvc.ui)
}
