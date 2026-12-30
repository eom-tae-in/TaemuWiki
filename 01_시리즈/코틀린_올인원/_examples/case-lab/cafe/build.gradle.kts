plugins { kotlin("plugin.serialization") }

dependencies {
    // region price
    implementation(project(":price-new"))   // 고친 판
    implementation(project(":receipt"))
    // endregion
    implementation(project(":coupon"))
    implementation(project(":coupon-fixed"))
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
}
