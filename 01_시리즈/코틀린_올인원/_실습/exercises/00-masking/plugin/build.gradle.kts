plugins { kotlin("jvm") }

kotlin {
    jvmToolchain(21)
    compilerOptions.optIn.addAll(
        "org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi",
        "org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI",
    )
}

dependencies {
    compileOnly("org.jetbrains.kotlin:kotlin-compiler-embeddable:2.5.0") // 앱의 코틀린과 같은 판
}
