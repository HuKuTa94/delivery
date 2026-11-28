plugins {
    id("common-setup")
}

dependencies {
    // project
    implementation(project(":backend:core:domain"))
    implementation(project(":backend:core:application"))

    testImplementation(testFixtures(project(":backend:core:domain")))
    testFixturesImplementation(testFixtures(project(":backend:core:domain")))

    testImplementation(testFixtures(project(":backend:core:application")))
    testFixturesImplementation(testFixtures(project(":backend:core:application")))

    implementation(project(":backend:infrastructure:persistence:orm:commons"))

    // integration test foundation (Testcontainers + Liquibase)
    testImplementation(testFixtures(project(":backend:infrastructure:persistence:orm:commons")))

    // jackson — ApplicationEventSerializer runtime in box-event integration tests
    testImplementation(libs.jackson.module.kotlin)

    // ktorm
    implementation(libs.ktorm.core)
    implementation(libs.ktorm.support.postgresql)

    // mockito
    testImplementation(libs.mockito.kotlin)

    // spring
    implementation(libs.spring.tx)
    implementation(platform(libs.spring.boot.bom))
    implementation(libs.spring.boot.starter.logging)
    testImplementation(libs.spring.jdbc)
    testImplementation(libs.spring.context)
}