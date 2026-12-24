// region table
plugins { kotlin("plugin.dataframe") }

dependencies {
    implementation("org.jetbrains.kotlinx:dataframe-core:1.0.0")
    implementation("org.jetbrains.kotlinx:dataframe-csv:1.0.0")
    implementation("org.jetbrains.kotlinx:kandy-lets-plot:0.8.6") {
        // 엑셀, 데이터베이스, Arrow를 읽는 부품은 쓰지 않는다
        exclude(module = "dataframe-excel")
        exclude(module = "dataframe-jdbc")
        exclude(module = "dataframe-arrow")
    }
}
// endregion
