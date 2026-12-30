// region api
dependencies {
    api(project(":loan"))     // 내놓는 함수의 타입이 LoanStore라서
    testImplementation(testFixtures(project(":loan")))
}
// endregion
