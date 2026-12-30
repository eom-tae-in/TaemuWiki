// region old-app
plugins { kotlin("kapt") }

dependencies {
    compileOnly(project(":annotations"))
    kapt(project(":java-processor"))
}
// endregion
