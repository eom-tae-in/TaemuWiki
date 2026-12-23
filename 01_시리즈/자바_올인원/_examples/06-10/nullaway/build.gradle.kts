// 06-10 실습 3 — JSpecify 표시를 NullAway(Error Prone 플러그인)가 컴파일할 때 검사
import net.ltgt.gradle.errorprone.errorprone

plugins {
    java
    id("net.ltgt.errorprone") version "5.2.0"      // javac 포크와 --add-exports를 알아서 처리해요
}
repositories { mavenCentral() }
dependencies {
    implementation("org.jspecify:jspecify:1.0.0")
    errorprone("com.google.errorprone:error_prone_core:2.54.0")
    errorprone("com.uber.nullaway:nullaway:0.14.4")
}
tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.errorprone {
        error("NullAway")                          // 경고 대신 컴파일 오류로
        option("NullAway:OnlyNullMarked", "true")  // @NullMarked 범위만 검사
    }
}
