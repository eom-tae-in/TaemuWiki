// region app
plugins {
    alias(libs.plugins.android.app)
    alias(libs.plugins.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "cafe.app"
    compileSdk = 37
    defaultConfig { minSdk = 26 }
    buildTypes { release { optimization { enable = true } } }
}

kotlin {
    compilerOptions { allWarningsAsErrors = true }
}
// endregion
