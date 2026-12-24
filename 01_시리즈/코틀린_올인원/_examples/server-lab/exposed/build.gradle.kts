// region dependencies
val exposed = "1.6.2"

dependencies {
    implementation("org.jetbrains.exposed:exposed-core:$exposed")
    implementation("org.jetbrains.exposed:exposed-jdbc:$exposed")
    implementation("org.jetbrains.exposed:exposed-dao:$exposed")   // DAO를 쓸 때만
    runtimeOnly("com.h2database:h2:2.5.252")
}
// endregion

dependencies { runtimeOnly("org.slf4j:slf4j-nop:2.0.17") }
