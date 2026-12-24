// 노트: 59-12. Room 3을 JVM에서 돌린다. SQLite는 라이브러리에 든 것을 쓴다.
// region plugins
plugins {
    id("com.google.devtools.ksp")
    id("androidx.room3")
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation("androidx.room3:room3-runtime:3.0.3")
    implementation("androidx.sqlite:sqlite-bundled:2.7.1")
    ksp("androidx.room3:room3-compiler:3.0.3")
    kspTest("androidx.room3:room3-compiler:3.0.3")
}
// endregion

dependencies {
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
}
