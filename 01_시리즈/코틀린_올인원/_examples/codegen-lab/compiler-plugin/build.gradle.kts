import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

// region plugin
dependencies {
    compileOnly("org.jetbrains.kotlin:kotlin-compiler-embeddable:2.5.0") // 쓰는 쪽의 코틀린과 같은 판
}
// endregion

extensions.configure<KotlinJvmProjectExtension> {
    compilerOptions.optIn.addAll(
        "org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi",
        "org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI",
    )
}
