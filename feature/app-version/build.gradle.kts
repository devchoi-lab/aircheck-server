plugins {
    id("aircheck.spring")
}

dependencies {
    implementation(project(":core:domain"))

    // Spring Web (Controller)
    implementation(libs.spring.boot.starter.web)
}
