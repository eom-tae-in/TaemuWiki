// DataFrame과 kotlinx.rpc 맛보기 (38-06)
plugins {
    id("kai.official-tour")
}

// region dependencies
dependencies {
    implementation(libs.kotlinx.dataframe.core)
    implementation(libs.kotlinx.dataframe.csv)
    implementation(libs.kotlinx.rpc.client)
    implementation(libs.kotlinx.rpc.server)
    implementation(libs.kotlinx.rpc.json)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
}
// endregion
