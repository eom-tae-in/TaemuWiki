// 노트: 44-02, 시각화 V29. 타깃 일곱 개를 적었을 때 저절로 생기는 소스셋과 이어진 모양을 찍는다. 컴파일은 하지 않는다.
// 실행: ./record.sh
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "tree"
