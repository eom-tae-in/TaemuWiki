// 노트: 60 파트. 같은 화면을 데스크톱과 웹에서 돌려 보는 독립 프로젝트.
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
    }
}

rootProject.name = "cmp-lab"

// region modules
include("shared")      // 화면과 상태
include("desktopApp")  // 데스크톱의 main
include("webApp")      // 웹의 main
// endregion
