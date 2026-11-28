import org.jetbrains.kotlin.gradle.targets.js.testing.KotlinJsTest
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
        nodejs {
            // Smoke tests of the running UI, the package `smoke` of the tests: a test run of their own,
            // jsNodeSmokeTest, which only `smokeTest` runs, as it is not a part of `check`
            testRuns.create("smoke") {
                executionTask.configure {
                    filter.includeTestsMatching("*.smoke.*")
                    environment(
                        "DELIVERY_UI_URL",
                        providers.gradleProperty("uiUrl").getOrElse("http://localhost:8086"),
                    )
                    useMocha {
                        timeout = "5s"
                    }
                    // The UI under test changes outside of this build, so a previous result never applies
                    outputs.upToDateWhen { false }
                }
            }
        }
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
        description = "Runs the unit tests of the UI in Node."
        dependsOn("jsNodeTest")
    }

    val testExcluded = test.name in gradle.startParameter.excludedTaskNames
    named<KotlinJsTest>("jsNodeTest") {
        onlyIf("`test` is not excluded") { !testExcluded }
        // The smoke tests need a running UI, so they are left out of `test` and run with `smokeTest`
        filter.excludeTestsMatching("*.smoke.*")
        // --rerun of `test` doesn't reach the tasks `test` depends on, so the tests run again on every call
        outputs.upToDateWhen { false }
    }

    register("smokeTest") {
        group = "verification"
        description = "Runs smoke tests against a running UI in Node (-PuiUrl=..., default http://localhost:8086)"
        dependsOn("jsNodeSmokeTest")
    }
}
