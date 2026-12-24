// 노트: 54-01, 54-02. 옛 판으로 컴파일한 프로그램을 새 판과 함께 돌려 무엇이 깨지는지 잰다.
// 실행: ../gradlew -p . -q :compat:run
plugins { application }

dependencies { implementation(kotlin("compiler-embeddable")) }

application { mainClass = "compat.CompatKt" }

tasks.test {
    val table = rootDir.resolve("../golden/library-compat.txt")
    inputs.files(table, "cases")
    systemProperty("compat.table", table.path)
}
