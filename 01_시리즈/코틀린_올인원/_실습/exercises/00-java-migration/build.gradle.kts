// 실습 모듈: src/main/java의 자바를 코틀린으로 옮기고, 시리즈 폴더에서 _examples/gradlew -p _실습 :00-java-migration:test 로 확인해요.
// src/keep/java는 고치지 않는 자바예요. 옮긴 코틀린이 이 자바와 계속 맞물려야 해요.
plugins {
    id("kai.jvm")
}

sourceSets.main {
    java.srcDir("src/keep/java")
}
