// region tool
plugins { application }

dependencies {
    implementation("com.github.ajalt.clikt:clikt:5.2.1")
}

application {
    mainClass = "tool.SalesTotalKt"
    applicationName = "sales-total"
    applicationDefaultJvmArgs =
        listOf("-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8")
}
// endregion

// 리눅스의 자바는 LC_ALL=C이면 한글 폴더에 든 jar를 못 찾는다. 이 저장소의 경로에 한글이 있어서
// 설치한 도구와 자료를 영어 이름의 폴더로 옮겨 놓고 그 안에서 테스트한다.
// 여럿이 쓰는 /tmp에는 남이 같은 이름을 먼저 만들 수 있어서, 나만 쓰는 Gradle 폴더에 둔다
val testHome = gradle.gradleUserHomeDir.resolve("sales-total-test")
val prepareTestHome = tasks.register<Sync>("prepareTestHome") {
    from(tasks.installDist) { into("build/install/sales-total") }
    from("data") { into("data") }
    into(testHome)
}

tasks.test {
    inputs.files(prepareTestHome)
    workingDir = testHome
}
