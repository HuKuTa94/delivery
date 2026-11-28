plugins {
    id("common-setup")
    alias(libs.plugins.spring.boot)
}

tasks.bootJar {
    archiveFileName.set("delivery.jar")
}

dependencies {
    // project
    // core
    api(project(":backend:core:domain"))
    api(project(":backend:core:application"))

    // api adapters
    api(project(":backend:api:http"))
    api(project(":backend:api:kafka"))
    api(project(":backend:api:scheduler"))

    // infrastructure adapters
    api(project(":backend:infrastructure:grpc"))
    api(project(":backend:infrastructure:kafka"))
    api(project(":backend:infrastructure:persistence:orm:ktorm"))
    api(project(":backend:infrastructure:persistence:orm:spring"))
    api(project(":backend:infrastructure:persistence:in-memory"))
    implementation(project(":backend:infrastructure:persistence:orm:commons"))
    implementation(project(":backend:infrastructure:persistence:migrations"))

    // integration test foundation (Testcontainers + Liquibase)
    testImplementation(testFixtures(project(":backend:infrastructure:persistence:orm:commons")))

    // frameworks
    // spring
    implementation(platform(libs.spring.boot.bom))
    implementation(libs.spring.boot.starter.web)
    implementation(libs.spring.boot.starter.jdbc)
    implementation(libs.spring.boot.starter.data.jpa)
    implementation(libs.spring.boot.starter.actuator)
    implementation(libs.spring.kafka)
    implementation(libs.micrometer.registry.prometheus)

    // grpc
    implementation(platform(libs.grpc.bom))
    implementation(libs.grpc.kotlin.stub)

    // ktorm
    implementation(libs.ktorm.core)
    implementation(libs.ktorm.support.postgresql)
}
