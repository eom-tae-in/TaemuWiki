// region settings
dependencyResolutionManagement {
    repositories { gradlePluginPortal() }
    versionCatalogs {
        create("libs") { from(files("../gradle/libs.versions.toml")) }   // 버전 표를 같이 쓴다
    }
}

rootProject.name = "build-logic"
// endregion
