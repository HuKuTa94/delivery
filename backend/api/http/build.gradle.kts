plugins {
    id("common-setup")
}

dependencies {
    // project
    implementation(project(":backend:core:domain"))
    implementation(project(":backend:core:application"))
    testImplementation(testFixtures(project(":backend:core:domain")))
    testImplementation(testFixtures(project(":backend:core:application")))

    // frameworks
    implementation(platform(libs.spring.boot.bom))
    implementation(libs.spring.boot.starter.web)
    testImplementation(libs.spring.boot.starter.test)

    // jackson: request bodies are Kotlin classes without a default constructor
    implementation(libs.jackson.module.kotlin)
}