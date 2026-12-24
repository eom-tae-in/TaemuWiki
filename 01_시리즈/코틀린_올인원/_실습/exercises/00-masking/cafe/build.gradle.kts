// 라이브러리를 쓰는 앱. 고치지 않아요.
plugins {
    kotlin("jvm")
    id("com.google.devtools.ksp")
}

kotlin { jvmToolchain(21) }

dependencies {
    implementation(project(":masking"))
    ksp(project(":processor"))
    kotlinCompilerPluginClasspath(project(":plugin"))
    testImplementation(kotlin("test"))
}
