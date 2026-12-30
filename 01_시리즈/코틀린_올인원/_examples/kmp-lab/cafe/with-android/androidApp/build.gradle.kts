// 45-01. 앱 모듈의 모양. 돌려 보지 않았다.

// region app
plugins { id("com.android.application") }

android {
    namespace = "cafe.app"
    compileSdk = 37
    defaultConfig {
        applicationId = "cafe.app"
        minSdk = 24
    }
}

dependencies { implementation(project(":shared")) }
// endregion
