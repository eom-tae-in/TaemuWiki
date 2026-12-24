// region plugin-app
dependencies {
    compileOnly(project(":annotations"))
    kotlinCompilerPluginClasspath(project(":compiler-plugin"))
}
// endregion
