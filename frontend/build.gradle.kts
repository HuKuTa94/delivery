import org.jetbrains.kotlin.gradle.targets.js.testing.KotlinJsTest
import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpackConfig
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootExtension

plugins {
    // By id only: build-logic already has the plugin on the classpath, Gradle refuses a version for it
    id(libs.plugins.kotlin.multiplatform.get().pluginId)
}

// yarn.lock here instead of kotlin-js-store/ of the root: the page is the only JS of the build
rootProject.plugins.withType<YarnPlugin> {
    rootProject.the<YarnRootExtension>().lockFileDirectoryProperty.set(layout.projectDirectory)
}

kotlin {
    js {
        browser {
            commonWebpackConfig {
                // jsBrowserDevelopmentRun on :8087 proxies /api/ to the app on :8080, as nginx of the stands on :8086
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
            // Tests run in Node (jsNodeTest), no browser needed
            testTask {
                enabled = false
            }
        }
        nodejs {
            // Smoke tests (package `smoke`): own run jsNodeSmokeTest, only via `smokeTest`, not in `check`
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
                    // The UI under test changes outside the build: never up to date
                    outputs.upToDateWhen { false }
                }
            }
        }
        binaries.executable()
    }

    sourceSets {
        jsMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
        }
        jsTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

// Common detekt sources are main/test/testFixtures only
detekt {
    source.from(
        "src/jsMain/kotlin",
        "src/jsTest/kotlin",
    )
}

tasks {
    // `test` runs jsNodeTest, as `make test` (`test --rerun`), `make run` and the suites (`-x test`) expect;
    // excluding `test` also leaves jsNodeTest out of `check`
    val test = register("test") {
        group = "verification"
        description = "Runs the unit tests of the UI in Node."
        dependsOn("jsNodeTest")
    }

    val testExcluded = test.name in gradle.startParameter.excludedTaskNames
    named<KotlinJsTest>("jsNodeTest") {
        onlyIf("`test` is not excluded") { !testExcluded }
        // Smoke tests need a running UI: only in `smokeTest`
        filter.excludeTestsMatching("*.smoke.*")
        // --rerun of `test` doesn't reach jsNodeTest: rerun on every call
        outputs.upToDateWhen { false }
    }

    register("smokeTest") {
        group = "verification"
        description = "Runs smoke tests against a running UI in Node (-PuiUrl=..., default http://localhost:8086)"
        dependsOn("jsNodeSmokeTest")
    }
}
