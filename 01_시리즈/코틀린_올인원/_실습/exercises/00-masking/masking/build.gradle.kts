plugins {
    kotlin("multiplatform")
    `maven-publish`
}

group = "com.example.masking"
version = "1.0.0"

// TODO 1: 공개 선언에 가시성과 타입을 꼭 적게 해요(명시적 API 모드).
// TODO 5: ABI 검증을 켜요.
// TODO 6: JVM 쪽 클래스 파일을 자바 17에서도 돌게 해요.
kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs() }
}

// TODO 6: 게시할 파일의 설명서(pom)에 이름, 설명, 주소, 라이선스, 만든 사람, 소스 위치를 적어요.
publishing {
    repositories {
        maven(layout.buildDirectory.dir("repo")) { name = "practice" }
    }
}
