// 예제 복합 빌드 — 노트 코드의 원본이자 검증 대상 (코틀린_설계_01_구조와_규약 §9, ADR-0007)
// 실행: ./gradlew -p examples check verifyCompileErrors verifyBytecodeSnapshots verifyTraces

pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    // JDK 툴체인 자동 내려받기 (Kotlin 공식 Gradle 문서 권장)
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "kai-examples"

include(
    "core",          // 언어 핵심 예제 (멀티플랫폼: JVM·JS·Wasm·Native)
    "concurrency",   // 코루틴·동시성 예제 + 시각화 실행 기록 생성기
    "platform-jvm",  // JVM 전용 비교 컴파일(예: -Xlambdas=class)과 바이트코드 스냅숏
    "java-interop",  // 자바와 코틀린을 한 모듈에 섞은 예제 (40 파트)
    "metaprogramming",  // kotlin-reflect와 메타데이터 예제 (22 파트)
    "serialization", // kotlinx.serialization 예제 (36 파트, 멀티플랫폼)
    "datetime",      // kotlinx-datetime 예제 (37 파트, 멀티플랫폼)
    "libraries",     // kotlinx-io, atomicfu, 영속 컬렉션, kotlinx.html 예제 (38 파트, 멀티플랫폼)
    "official-tour", // DataFrame과 kotlinx.rpc 맛보기 (38-06, JVM)
    "web-basics",    // JDK만으로 만든 작은 서버와 클라이언트 (06 파트)
    "compiler-lab",  // 컴파일러를 불러 단계별 결과와 옵션을 확인하는 예제 (47 파트)
    "previews",      // 실험 기능을 켜고 컴파일하는 예제 (23 파트)
    "benchmarks",    // 벤치마크 예제 (40-08). 검사에서는 컴파일만 한다
    "platform-benchmarks",  // 같은 벤치마크를 JVM·JS·Wasm에서 재는 예제 (38-05). 검사에서는 컴파일만 한다
    "verifier",      // 컴파일 실패 기대·바이트코드 스냅숏 검사 도구
    "command-line",  // 명령줄 컴파일·스크립트 예제 (08-04, 08-05)
)

// 독자가 폴더째 복사해 쓰는 독립 프로젝트 (08-03)
includeBuild("first-project")
// 모듈 셋으로 된 빌드 연습용 독립 프로젝트 (46-02~46-04)
includeBuild("gradle-lab")
// 빌드 단계를 눈으로 보는 연습용 독립 프로젝트. 출력 기록은 lifecycle-lab/record.sh로 다시 만든다 (46-01, 46-06)
includeBuild("lifecycle-lab")
// gradle-lab의 되풀이하는 설정을 컨벤션 플러그인으로 옮긴 독립 프로젝트 (46-05, 46-99)
includeBuild("convention-lab")
// 고친 뒤 어떤 파일이 다시 컴파일되는지 보는 독립 프로젝트 (47-04)
includeBuild("recompile-lab")
// 같은 @ToMap을 KSP, kapt, 컴파일러 플러그인으로 처리하고 공식 플러그인의 전과 후를 보는 독립 프로젝트 (48 파트)
includeBuild("codegen-lab")
// JUnit, power-assert, 목, 통합 테스트, 속성 기반 테스트, 커버리지를 하나씩 켜 보는 독립 프로젝트 (49 파트)
includeBuild("testing-lab")
// 멈춰 볼 코드, 스택 트레이스, 로깅, 버전 충돌을 해 보는 독립 프로젝트 (50 파트)
includeBuild("debug-lab")
// 포매터, 린터, 문서, ABI 검사를 문지기로 묶어 보는 독립 프로젝트 (51 파트)
includeBuild("quality-lab")
// 규칙과 저장을 모듈로 나누고 포트와 어댑터로 잇는 독립 프로젝트 (53-06, 53-07)
includeBuild("loan-lab")
// 느린 까닭을 가르고, 멈춘 프로그램을 들여다보고, 버전을 나눠 올려 보는 독립 프로젝트 (57 파트)
includeBuild("ops-lab")
includeBuild("server-lab")
includeBuild("android-lab")
// 코틀린을 자바스크립트로 만들어 실행 순서, 상호운용, 달라지는 동작, 크기를 보는 독립 프로젝트 (41 파트)
includeBuild("js-lab")
// 코틀린을 WebAssembly로 만들어 속 모양, 두 타깃, 상호운용, 빠르기, 스택을 보는 독립 프로젝트 (42 파트)
includeBuild("wasm-lab")
// 같은 코틀린을 JVM, JS, Wasm으로 함께 만들며 소스셋, expect/actual, 의존성, 산출물을 보는 독립 프로젝트 (44 파트)
includeBuild("kmp-lab")
// 앱의 시작점과 공유 코드를 모듈로 나눈 프로젝트 (45-01)
includeBuild("kmp-lab/cafe")
// 화면을 데스크톱과 웹이 함께 쓰는 Compose Multiplatform 프로젝트 (60 파트)
includeBuild("cmp-lab")
// "3분 전"을 만드는 작은 라이브러리를 설계하고, 판을 바꿔 끼워 재고, 내놓는 연습을 하는 독립 프로젝트 (53-01~53-05, 54, 55 파트)
includeBuild("library-lab")
// 실무에서 겪는 사고를 작게 되살리고 고친 뒤를 견주는 독립 프로젝트 (62 파트)
includeBuild("case-lab")
// 칸을 기억하는 노트북 엔진, 표와 그래프, 우리만의 스크립트, 명령줄 도구를 만들어 보는 독립 프로젝트 (61 파트)
includeBuild("data-lab")
