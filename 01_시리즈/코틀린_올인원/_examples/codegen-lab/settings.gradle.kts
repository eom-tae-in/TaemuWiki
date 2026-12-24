// 노트: 48-01~48-05. 같은 @ToMap을 KSP, kapt, 컴파일러 플러그인이 각각 처리하는 독립 프로젝트.
// 실행: ../gradlew -p . test
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "codegen-lab"

// region modules
include("annotations")                 // 우리가 붙일 스티커
include("processor", "app")            // KSP 프로세서와, 그것을 쓰는 앱
include("java-processor", "old-app")   // 자바 어노테이션 프로세서와, kapt로 쓰는 앱
include("compiler-plugin", "plugin-app") // 컴파일러 플러그인과, 그것을 쓰는 앱
include("official")                    // 공식 플러그인의 전과 후
// endregion
