plugins {
    kotlin("jvm") version "2.5.0" apply false
    kotlin("multiplatform") version "2.5.0" apply false
    id("com.google.devtools.ksp") version "2.3.16" apply false
}

subprojects {
    tasks.withType<Test>().configureEach { useJUnitPlatform() }
}
