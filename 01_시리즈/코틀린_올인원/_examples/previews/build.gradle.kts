// 실험 기능 예제 (23 파트). 옵션은 노트에서 다루는 기능만큼만 켠다. 다른 모듈에는 번지지 않는다.
plugins {
    id("kai.jvm")
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-Xcollection-literals",
            "-Xcompanion-blocks-and-extensions",
            "-Xfull-value-classes",
            "-Xcontext-sensitive-resolution",
            "-Xexplicit-context-arguments",
            "-Xlocal-type-aliases",
        )
    }
}
