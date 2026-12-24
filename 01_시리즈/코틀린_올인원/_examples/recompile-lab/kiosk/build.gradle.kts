plugins {
    kotlin("jvm")
    application
}

kotlin { jvmToolchain(21) }

dependencies { implementation(project(":menu")) }

application { mainClass = "lab.kiosk.MainKt" }
