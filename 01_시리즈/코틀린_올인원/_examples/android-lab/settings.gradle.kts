// 노트: 59 파트. 안드로이드 라이브러리 가운데 JVM에서도 도는 것으로 만든 독립 프로젝트. SDK가 필요 없다.
// 실행: ../gradlew -p . check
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

rootProject.name = "android-lab"

include("screen")  // 59-01, 59-03, 59-04 수명 주기, 스코프, 흐름 모으기
include("compose") // 59-04~59-11 Compose 런타임
