// region app
plugins {
    id("lab.kotlin-base")
    application
}

dependencies {
    implementation(project(":planner"))
    runtimeOnly(libs.slf4j.jdk14)
}

application { mainClass = "lab.app.MainKt" }
// endregion
