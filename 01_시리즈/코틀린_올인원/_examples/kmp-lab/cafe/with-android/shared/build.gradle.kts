// 45-01. 안드로이드 타깃을 더한 공유 모듈의 모양. SDK가 필요해서 이 저장소의 빌드에는 넣지 않았고 돌려 보지 않았다.
// 공식 예제 kotlin-hands-on/get-started-with-cm의 main 브랜치(2026-12-25)를 따랐다.

// region shared
plugins {
    kotlin("multiplatform")
    id("com.android.kotlin.multiplatform.library")
}

kotlin {
    jvm()
    android {
        namespace = "cafe.shared"
        compileSdk = 37
        minSdk = 24
        withHostTest { }
    }
}
// endregion
