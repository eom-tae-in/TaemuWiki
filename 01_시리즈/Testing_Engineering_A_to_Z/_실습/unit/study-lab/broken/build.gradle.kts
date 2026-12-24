evaluationDependsOn(":core")
val coreTests = project(":core").extensions.getByType<SourceSetContainer>()["test"].output

dependencies {
    "testImplementation"(project(":core"))
    "testImplementation"(project(":tool"))
    // core의 테스트 도우미(대역, 공통 계약)를 함께 써요
    "testImplementation"(coreTests)
    "testRuntimeOnly"("com.h2database:h2:2.4.240")
}

// 실패하는 것이 정상인 예제예요. 그래서 check와 build에 연결하지 않아요.
// 하나만 볼 때: ./show study.ch01.EmptyTests
tasks.named<Test>("test") {
    onlyIf("교육용 실패 예제는 -Pbroken을 붙일 때만 실행해요") { project.hasProperty("broken") }
}
