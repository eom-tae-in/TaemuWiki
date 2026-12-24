// 노트: 44-02, 44-03, 시각화 V30. 일부러 컴파일되지 않게 적은 모듈 셋. 오류 문장을 기록하려고 둔다.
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

rootProject.name = "broken"

include("no-actual")      // js에 actual이 없다
include("wrong-shape")    // actual의 인자 타입이 다르다
include("java-in-common") // 공통 코드에서 java.io.File을 쓴다
include("many-expects")   // 45-06 expect 다섯, js에 actual이 없다
include("io-in-common")   // 45-06 공통 코드에서 Dispatchers.IO와 runBlocking을 쓴다
