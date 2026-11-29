plugins {
    id("common-setup")
}

dependencies {
    // project
    implementation(project(":backend:core:domain"))
    implementation(project(":backend:core:application"))

    // frameworks
    implementation(platform(libs.spring.boot.bom))
    implementation(libs.spring.boot.starter)

    // coroutines: the job's thread runs the suspend use case to its end
    implementation(libs.kotlinx.coroutines.core)
}