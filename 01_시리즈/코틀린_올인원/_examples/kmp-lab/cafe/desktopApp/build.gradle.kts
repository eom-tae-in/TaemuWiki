// region desktop
plugins {
    alias(libs.plugins.jvm)
    application
}

application { mainClass = "DesktopKt" }

dependencies { implementation(project(":shared")) }
// endregion

kotlin { jvmToolchain(21) }
