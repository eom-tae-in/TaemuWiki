// 노트: 59-13. R8이 무엇을 덜어 내는지 보는 작은 앱. R8은 안드로이드 SDK에 든 것을 r8.sh로 돌린다.
kotlin {
    compilerOptions { jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17 }
}

java {
    targetCompatibility = JavaVersion.VERSION_17
}
