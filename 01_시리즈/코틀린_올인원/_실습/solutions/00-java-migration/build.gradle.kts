// 정답 모듈: 같은 이름의 실습 폴더에 있는 테스트를 정답 코드로 실행해요 (kai.exercise-solution).
// 고치지 않는 자바(src/keep/java)도 실습 폴더의 것을 그대로 써요.
plugins {
    id("kai.exercise-solution")
}

sourceSets.main {
    java.srcDir("../../exercises/00-java-migration/src/keep/java")
}
