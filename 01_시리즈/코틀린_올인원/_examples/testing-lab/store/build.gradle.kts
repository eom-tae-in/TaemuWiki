// region suites
plugins { `java-test-fixtures` }

testing {
    suites {
        named<JvmTestSuite>("test") { useJUnitJupiter("6.0.3") }

        register<JvmTestSuite>("integrationTest") {
            dependencies {
                implementation(project())
                implementation(testFixtures(project()))
                runtimeOnly("com.h2database:h2:2.6.260")
            }
            targets.configureEach { testTask { shouldRunAfter(tasks.test) } }
        }
    }
}

tasks.check { dependsOn(testing.suites.named("integrationTest")) }
// endregion

dependencies {
    testFixturesApi(kotlin("test-junit5"))
}

// region container
dependencies {
    "integrationTestImplementation"("org.testcontainers:testcontainers-junit-jupiter:2.0.5")
    "integrationTestImplementation"("org.testcontainers:testcontainers-postgresql:2.0.5")
    "integrationTestRuntimeOnly"("org.postgresql:postgresql:42.7.15")
}
// endregion

// 컨테이너는 이미지를 내려받으니 -Pcontainers를 줄 때만 띄운다
tasks.named<Test>("integrationTest") {
    useJUnitPlatform { if (!providers.gradleProperty("containers").isPresent) excludeTags("container") }
}
