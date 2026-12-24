import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

// region pinned
kotlin {
    compilerOptions {
        languageVersion = KotlinVersion.KOTLIN_2_4   // 규칙은 2.4
        apiVersion = KotlinVersion.KOTLIN_2_4        // 표준 라이브러리도
    }
}
// endregion
