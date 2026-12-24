// region app
plugins {
    id("com.google.devtools.ksp")
    application
}

dependencies {
    compileOnly(project(":annotations"))
    ksp(project(":processor"))
    implementation(kotlin("reflect")) // 48-01에서 리플렉션과 견줄 때만 쓴다
}
// endregion

application { mainClass = "cafe.FirstCallKt" }

// region options
ksp { arg("typeListPackage", "cafe") }
// endregion
