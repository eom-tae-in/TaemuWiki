// 어노테이션·리플렉션·메타데이터 예제 (22 파트). JVM에서만 되는 kotlin-reflect와 kotlin-metadata-jvm을 써요.
plugins {
    id("kai.jvm")
}

dependencies {
    implementation(libs.kotlin.reflect)
    implementation(libs.kotlin.metadata.jvm)
}
