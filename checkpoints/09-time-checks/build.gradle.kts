import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(libs.jspecify)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
}

kotlin {
    jvmToolchain(25)
}

application {
    mainClass = "dev.peloton.MainKt"
}

tasks.named<JavaExec>("run") {
    workingDir = projectDir // so the app finds data/ wherever Gradle is started from
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        // Show each failing test and why, also with ./gradlew -q test.
        quiet {
            events("failed")
            exceptionFormat = TestExceptionFormat.FULL
            showStackTraces = false
        }
    }
    // Prints one summary line after the tests, even with ./gradlew -q test.
    addTestListener(object : TestListener {
        override fun beforeSuite(suite: TestDescriptor) {}
        override fun beforeTest(testDescriptor: TestDescriptor) {}
        override fun afterTest(testDescriptor: TestDescriptor, result: TestResult) {}
        override fun afterSuite(suite: TestDescriptor, result: TestResult) {
            if (suite.parent != null) return
            val skipped = if (result.skippedTestCount > 0) " · ${result.skippedTestCount} skipped" else ""
            val tests = if (result.testCount == 1L) "test" else "tests"
            println(
                if (result.failedTestCount == 0L) "✅ ${result.testCount} $tests passed$skipped"
                else "❌ ${result.failedTestCount} of ${result.testCount} $tests failed$skipped"
            )
        }
    })
}
