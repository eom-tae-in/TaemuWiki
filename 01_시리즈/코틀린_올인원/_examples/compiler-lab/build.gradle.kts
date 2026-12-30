// 컴파일러를 프로그램 안에서 불러 단계별 결과를 보는 예제 (47 파트).
// 실행: ./gradlew -q :compiler-lab:run
plugins {
    id("kai.jvm")
    application
}

dependencies {
    implementation(libs.kotlin.compiler.embeddable)
}

application { mainClass = "compilerlab.PeekMainKt" }

tasks.test {
    dependsOn(tasks.jar)
    systemProperty("peek.jar", tasks.jar.get().archiveFile.get().asFile.absolutePath)
}

tasks.named<JavaExec>("run") {
    dependsOn(tasks.jar)
    systemProperty("peek.jar", tasks.jar.get().archiveFile.get().asFile.absolutePath)
}
