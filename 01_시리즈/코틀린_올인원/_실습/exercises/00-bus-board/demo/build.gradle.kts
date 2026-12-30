plugins {
    kotlin("jvm")
    application
}

kotlin { jvmToolchain(21) }

application { mainClass = "bus.DemoKt" }

dependencies { implementation(project(":shared")) }
