plugins {
    id("common-setup")
}

dependencies {
    // all project dependencies
    implementation(project(":backend:bootstrap"))

    // arch unit
    implementation(libs.archunit.junit5)
}