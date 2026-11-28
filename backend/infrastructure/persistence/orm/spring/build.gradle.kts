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

    // spring jpa
    implementation(platform(libs.spring.boot.bom))
    implementation(libs.spring.boot.starter.jdbc)
    implementation(libs.spring.boot.starter.data.jpa)

    // data base
    implementation(libs.liquibase.core)
    runtimeOnly(libs.postgresql)

    // mockito
    testImplementation(libs.mockito.kotlin)

    // jackson
    testImplementation(libs.jackson.module.kotlin)

    // integration test foundation (Testcontainers + Liquibase) + Spring test support
    testImplementation(testFixtures(project(":backend:infrastructure:persistence:orm:commons")))
    testImplementation(libs.spring.boot.starter.test)
}