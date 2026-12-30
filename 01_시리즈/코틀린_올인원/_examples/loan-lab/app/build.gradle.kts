plugins { application }

// region wires
dependencies {
    implementation(project(":loan"))
    implementation(project(":loan-file"))
    testImplementation(testFixtures(project(":loan")))
}
// endregion

application { mainClass = "app.MainKt" }
