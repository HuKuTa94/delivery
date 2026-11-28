import org.gradle.process.ExecOutput
import java.io.File

rootProject.name = "delivery"

includeBuild("build-logic")

// Backend: everything that ships in delivery.jar

// Core
include("backend:core:domain")
include("backend:core:application")

// In/Primary/Drive adapters
include("backend:api:http")
include("backend:api:kafka")
include("backend:api:scheduler")

// Out/Secondary/Driven adapters
include("backend:infrastructure:grpc")
include("backend:infrastructure:kafka")
include("backend:infrastructure:persistence:orm:commons")
include("backend:infrastructure:persistence:orm:ktorm")
include("backend:infrastructure:persistence:orm:spring")
include("backend:infrastructure:persistence:in-memory")
include("backend:infrastructure:persistence:migrations")

// Bootstrap: composition root of whole application (Spring Boot app, bean wiring, boot jar)
include("backend:bootstrap")

// Tests: suites that check the service as a whole

// Architecture tests of dependencies between modules of whole application
include("backend:tests:architecture")

// Smoke tests of the running application
include("backend:tests:smoke")

// End-to-end tests of business flows through the running application
include("backend:tests:e2e")

// Load tests (Gatling) of the running application
include("backend:tests:load")

// Frontend: the page of the field with couriers and orders
include("frontend")

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

// Git hooks setup
val gitDir = File(rootDir, ".git")
val hooksDir = File(rootDir, "tools/git/hooks")

// providers.exec instead of ProcessBuilder: starting a process directly at configuration time is deprecated
fun git(vararg args: String): ExecOutput = providers.exec {
    commandLine("git", *args)
    workingDir = rootDir
    // `git config --get` exits with 1 when the key is not set
    isIgnoreExitValue = true
}

when {
    !gitDir.exists() -> println("Skipping Git hooks setup - '.git' directory not found in $rootDir.")
    !hooksDir.exists() -> println("Skipping Git hooks setup - 'tools/git/hooks' directory not found in $rootDir.")
    else -> {
        val desiredPath = hooksDir.relativeTo(rootDir).path
        val currentPath = runCatching {
            git("config", "--local", "--get", "core.hooksPath")
                .standardOutput
                .asText
                .get()
                .trim()
        }.getOrDefault("")

        if (currentPath == desiredPath) {
            println("Git hooks already configured - skipping.")
        } else {
            runCatching {
                git("config", "--local", "core.hooksPath", desiredPath)
                    .result
                    .get()
            }
            println("Git hooks path configured: $desiredPath")
        }
    }
}