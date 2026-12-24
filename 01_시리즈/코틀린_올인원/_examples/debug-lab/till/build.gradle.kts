plugins { application }

// region till
dependencies {
    implementation(project(":ledger"))

    // -Pold: 다른 팀이 정한 버전 목록을 그대로 따른다
    if (providers.gradleProperty("old").isPresent) {
        implementation(enforcedPlatform("org.jetbrains.kotlinx:kotlinx-coroutines-bom:1.6.4"))
    }
}
// endregion

dependencies { testImplementation(kotlin("test")) }

application { mainClass = "till.TillKt" }
