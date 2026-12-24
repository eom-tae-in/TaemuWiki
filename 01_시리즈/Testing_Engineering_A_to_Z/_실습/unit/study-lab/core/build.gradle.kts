dependencies {
    "testRuntimeOnly"("com.h2database:h2:2.4.240")   // 12장: 유일 제약이 있는 진짜 관계형 DB
    "testImplementation"(project(":tool"))
}
