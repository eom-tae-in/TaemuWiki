// region server
plugins {
    alias(libs.plugins.jvm)
    application
}

application { mainClass = "ServerKt" }

dependencies {
    implementation(project(":core"))
    implementation(libs.ktor.server.cio)
}
// endregion

kotlin { jvmToolchain(21) }

dependencies {
    testImplementation(libs.kotlin.test)
    testImplementation(libs.ktor.server.test)
}
