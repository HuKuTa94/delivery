plugins {
    id("common-setup")
}

dependencies {
    // project
    implementation(project(":backend:core:domain"))
    implementation(project(":backend:core:application"))
    testImplementation(testFixtures(project(":backend:core:domain")))
    testFixturesImplementation(testFixtures(project(":backend:core:domain")))
}