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

    // spring context
    implementation(libs.spring.tx)
    implementation(libs.spring.context)
    testImplementation(libs.spring.jdbc)

    // coroutines
    implementation(libs.kotlinx.coroutines.core)

    // Integration-test foundation (Testcontainers + Liquibase), exposed to consumers via testFixtures.
    testFixturesApi(platform(libs.testcontainers.bom))
    testFixturesApi(libs.testcontainers.postgresql)
    testFixturesApi(libs.postgresql)
    testFixturesApi(libs.liquibase.core)
    testFixturesApi(project(":backend:infrastructure:persistence:migrations"))

    // The pool of the test data source
    testFixturesImplementation(libs.hikaricp)

    // Kotest test factories shared by the specs of all ORM modules
    testFixturesImplementation(libs.kotest.framework.engine)
    testFixturesImplementation(libs.kotest.assertions.core.jvm)

    // The use cases under test suspend
    testFixturesImplementation(libs.kotlinx.coroutines.core)
}