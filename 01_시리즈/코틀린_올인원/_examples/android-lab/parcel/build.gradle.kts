// 노트: 59-14. 진짜 Parcelize 컴파일러 플러그인에, 안드로이드의 Parcel 자리에는 순서만 흉내 낸 작은 클래스를 둔다.
// 그레이들 플러그인(plugin.parcelize)은 AGP가 있어야 해서, 컴파일러에 플러그인을 바로 건넨다.
val parcelizeCompiler = configurations.create("parcelizeCompiler")

dependencies {
    parcelizeCompiler("org.jetbrains.kotlin:kotlin-parcelize-compiler:2.5.0") { isTransitive = false }
    implementation("org.jetbrains.kotlin:kotlin-parcelize-runtime:2.5.0")
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    inputs.files(parcelizeCompiler)
    compilerOptions.freeCompilerArgs.add(provider { "-Xplugin=${parcelizeCompiler.singleFile}" })
}
