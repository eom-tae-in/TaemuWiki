---
title: Gradle과 빌드 지도
aliases: [코틀린 Gradle과 빌드]
tags: [kotlin]
---

# 46. Gradle과 빌드 — 지도

> [!abstract] 이 파트에서 다루는 것
> Gradle과 Kotlin DSL, 의존성·빌드 관리
> 홈: [[00-00_코틀린_올인원_홈|코틀린 올인원 홈]] · 진행: ▱▱▱▱▱▱▱▱▱▱ 0/9 (검증됨 기준)

> [!info] 자동 생성 노트
> `npm run maps`가 계획 레지스트리와 노트 상태로 만들어요. 직접 고치지 않아요. 흐린 링크는 아직 쓰지 않은 노트예요.

## 노트

| 번호 | 노트 | 유형 | 상태 | 요약 |
|---|---|---|---|---|
| 46-01 | [[46-01_Gradle_핵심_개념과_빌드_단계\|Gradle 핵심 개념과 빌드 단계]] | 개념 | 검토 중 | 프로젝트·태스크·플러그인, 초기화·구성·실행 단계 |
| 46-02 | [[46-02_Gradle_Kotlin_DSL\|Gradle Kotlin DSL]] | 개념 | 검토 중 | `build.gradle.kts`, 타입 안전 접근자, Groovy DSL과의 차이 |
| 46-03 | [[46-03_Gradle_의존성_관리\|Gradle 의존성 관리]] | 개념 | 검토 중 | 구성(`implementation`/`api`/`compileOnly`/`runtimeOnly`), 전이 의존성, 충돌 해결, 버전 카탈로그, BOM |
| 46-04 | [[46-04_Kotlin_Gradle_플러그인(KGP)\|Kotlin Gradle 플러그인 (KGP)]] | 개념 | 검토 중 | `compilerOptions`, 툴체인, 소스셋 (상태) |
| 46-05 | [[46-05_멀티_모듈과_컨벤션_플러그인\|멀티 모듈과 컨벤션 플러그인]] | 개념 | 검토 중 | 멀티 모듈, 컨벤션 플러그인, 모듈 경계 |
| 46-06 | [[46-06_Gradle_빌드_성능\|Gradle 빌드 성능]] | 개념 | 검토 중 | 증분 컴파일, 빌드 캐시, 구성 캐시, 데몬, 빌드 리포트 |
| 46-07 | [[46-07_그_밖의_빌드_도구\|그 밖의 빌드 도구]] | 개념 | 검토 중 | Maven(안정, 2.3.20의 기본값 자동 구성), Kotlin Toolchain(구 Amper, `module.yaml` 선언형, Alpha), Build Tools API(JVM Beta), `kotlinc` 직접 사용 (상태) |
| 46-08 | [[46-08_재현_가능한_빌드\|재현 가능한 빌드]] | 개념 | 검토 중 | 의존성 잠금, 검증 메타데이터, Wrapper |
| 46-99 | [[46-99_Gradle과_빌드_복습\|Gradle과 빌드 복습]] | 복습 | 검토 중 |  |

---

⬅️ [[42-00_Kotlin_Wasm_지도|42. Kotlin Wasm]] · ➡️ [[47-00_컴파일러_지도|47. 컴파일러]]
