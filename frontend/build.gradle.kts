import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpackConfig
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootExtension

plugins {
    // By id only: build-logic already puts the Kotlin Gradle plugin of the catalog's version on the classpath, and
    // Gradle refuses a version for a plugin on the classpath
    id(libs.plugins.kotlin.multiplatform.get().pluginId)
}

// Kotlin/JS installs the npm packages of the build (webpack, the test runner) for the root project and keeps their
// lock file in kotlin-js-store/ of the root by default. The page is the only JS of the build, so its yarn.lock is kept
// here, next to this script
rootProject.plugins.withType<YarnPlugin> {
    rootProject.the<YarnRootExtension>().lockFileDirectoryProperty.set(layout.projectDirectory)
}

kotlin {
    js {
        browser {
            commonWebpackConfig {
                // jsBrowserDevelopmentRun serves the page on http://localhost:8087 and proxies /api/ to the app on
                // :8080, as nginx of the stands does on :8086, so the page and the API share one origin there too
                devServer = (devServer ?: KotlinWebpackConfig.DevServer()).apply {
                    port = 8087
                    proxy = mutableListOf(
                        KotlinWebpackConfig.DevServer.Proxy(
                            context = mutableListOf("/api"),
                            target = "http://localhost:8080",
                        ),
                    )
                }
            }
            // The tests run in Node (jsNodeTest), so the build needs no browser
            testTask {
                enabled = false
            }
        }
        nodejs()
        binaries.executable()
    }

    sourceSets {
        jsTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

// The common detekt sources are main/test/testFixtures only
detekt {
    source.from(
        "src/jsMain/kotlin",
        "src/jsTest/kotlin",
    )
}

tasks {
    // Unit tests of the repo run as `test`: `make test` runs `test --rerun`, while `make run` and the suites build with
    // `-x test`. Kotlin/JS runs the tests as jsNodeTest of `check` instead, so here `test` runs them, and excluding
    // `test` leaves them out of `check`
    val test = register("test") {
        group = "verification"
        description = "Runs the tests of the UI in Node."
        dependsOn("jsNodeTest")
    }

    val testExcluded = test.name in gradle.startParameter.excludedTaskNames
    named("jsNodeTest") {
        onlyIf("`test` is not excluded") { !testExcluded }
        // --rerun of `test` doesn't reach the tasks `test` depends on, so the tests run again on every call
        outputs.upToDateWhen { false }
    }
}
