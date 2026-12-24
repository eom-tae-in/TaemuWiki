// 노트: 59-13, 59-15. 진짜 앱의 본보기. AGP와 Android SDK가 있어야 해서 여기서는 빌드하지 않는다.
// region root
plugins {
    alias(libs.plugins.android.app) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.ksp) apply false
}
// endregion
