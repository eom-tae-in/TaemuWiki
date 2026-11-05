// JVM 전용 비교 컴파일.
// 같은 예제 파일을 이전 람다 생성 방식(-Xlambdas=class)으로 컴파일해, 심화 절에서 기본 방식(invokedynamic)과 비교한다.
// 이 모듈의 클래스는 :core와 같은 패키지 이름을 쓰므로 :core와 한 클래스패스에 두지 않는다.
plugins {
    id("kai.jvm")
}

sourceSets {
    main {
        kotlin.srcDir("../core/src/commonMain/kotlin/core/functions")
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xlambdas=class")
    }
}
