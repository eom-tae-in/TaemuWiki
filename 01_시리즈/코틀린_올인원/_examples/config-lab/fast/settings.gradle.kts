// 노트: 62-02. 실행: ../../gradlew -p . help --profile
dependencyResolutionManagement {
    repositories { mavenCentral() }
}

rootProject.name = "cafe-fast"

include("menu", "order", "pay", "stock", "staff", "coupon", "table", "report")
