plugins {
    kotlin("jvm")
    id("com.diffplug.spotless")
}

// region spotless
spotless {
    kotlin {
        target("src/**/*.kt")
        ktfmt("0.65.1").kotlinlangStyle()
    }
}
// endregion

val ktlint = configurations.create("ktlint")
val ktfmt = configurations.create("ktfmt")

dependencies {
    ktlint("io.github.ktlint.core:ktlint-cli:2.0.0") {
        attributes { attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL)) }
    }
    ktfmt("org.jetbrains.kotlinx:ktfmt:0.65.1")
}

// messy의 복사본을 도구마다 따로 다듬는다. 결과는 build/tidy 아래에 남는다
fun registerDemo(name: String, tool: Configuration, main: String, vararg options: String, extra: Any? = null) {
    val copyMessy = tasks.register<Sync>("copyFor$name") {
        from("messy")
        extra?.let { from(it) }
        into(layout.buildDirectory.dir("tidy/$name"))
    }
    tasks.register<JavaExec>("format$name") {
        dependsOn(copyMessy)
        classpath = tool
        mainClass = main
        workingDir(layout.buildDirectory.dir("tidy/$name"))
        args(*options)
        isIgnoreExitValue = true
    }
}

val ktlintMain = "io.github.ktlint.core.Main"
val ktfmtMain = "org.jetbrains.kotlinx.ktfmt.cli.Main"

registerDemo("Ktlint", ktlint, ktlintMain, "--format", "--relative", "**/*.kt")
registerDemo("KtlintIdea", ktlint, ktlintMain, "--format", "--relative", "**/*.kt", extra = "settings")
registerDemo("Ktfmt", ktfmt, ktfmtMain, "--kotlinlang-style", ".")

// 고치지 않고 지적만 받는다
tasks.register<JavaExec>("lintMessy") {
    classpath = ktlint
    mainClass = ktlintMain
    workingDir("messy")
    args("--relative", "**/*.kt")
    isIgnoreExitValue = true
}

// ktfmt가 다듬은 것을 ktlint에게 보여 준다. 둘의 생각이 다르다
tasks.register<JavaExec>("lintKtfmtResult") {
    dependsOn("formatKtfmt")
    classpath = ktlint
    mainClass = ktlintMain
    workingDir(layout.buildDirectory.dir("tidy/Ktfmt"))
    args("--relative", "**/*.kt")
    isIgnoreExitValue = true
}
