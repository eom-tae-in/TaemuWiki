---
id: "46-04"
title: Kotlin Gradle 플러그인 (KGP)
part: "[[46-00_Gradle과_빌드_지도]]"
type: concept
level: 2
scope: implementation
platforms: [common]
stability: stable
prereq:
  - "[[46-02_Gradle_Kotlin_DSL]]"
  - "[[40-01_JVM_기초]]"
related:
  - "[[40-09_jvmTarget과_툴체인]]"
  - "[[40-06_자바_프로젝트의_코틀린_전환]]"
  - "[[46-06_Gradle_빌드_성능]]"
aliases: [KGP, Kotlin Gradle Plugin, compilerOptions, jvmToolchain, 툴체인, toolchain, 소스셋, source set, explicitApi]
examples:
  - _examples/gradle-lab/calendar/build.gradle.kts
  - _examples/gradle-lab/calendar/src/test/kotlin/lab/calendar/HolidaysTest.kt
sources:
  - kotlin-docs:gradle-configure-project
  - kotlin-docs:gradle-compiler-options
  - kotlin-docs:gradle-compilation-and-caches
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/build]
---

# 46-04. Kotlin Gradle 플러그인 (KGP) — 컴파일러에게 부탁하는 곳

> **한 줄 요약**: `kotlin("jvm")` 한 줄이 컴파일 태스크와 `kotlin { }` 블록을 더해 주고, 컴파일러에게 바라는 것은 그 안의 `compilerOptions`에, 쓸 JDK는 `jvmToolchain`에 적어요.

![[46-04_what-it-adds.svg]]

- 플러그인의 버전이 곧 **코틀린의 버전**이에요.
- `jvmToolchain`은 컴파일에 **쓰는** JDK, `jvmTarget`은 결과가 **돌아갈** JVM이에요.
- 예제에 `kotlinOptions`가 나오면 오래된 글이에요. 지금은 `compilerOptions`예요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[46-02_Gradle_Kotlin_DSL|빌드 파일을 읽는 법]]과 [[46-03_Gradle_의존성_관리|의존성을 고르는 법]]을 배웠어요.
> **이 노트**는 빌드 파일에서 코틀린 컴파일러를 설정하는 `kotlin { }` 블록을 봐요.
> **다음**은 이 설정을 여러 모듈이 나눠 쓰는 [[46-05_멀티_모듈과_컨벤션_플러그인|컨벤션 플러그인]]이에요.
>
> 이 노트의 목표
> 1. 경고를 오류로 바꾸는 것 같은 컴파일러 옵션을 알맞은 자리에 적을 수 있어요.
> 2. 세 가지 JDK 숫자를 구별할 수 있어요.
> 3. main과 test 소스셋의 관계를 설명할 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 2

## 1. 왜 필요할까

내 컴퓨터에서는 되는데 서버에서 이런 오류가 나요.

```text fragment
java.lang.UnsupportedClassVersionError: … class file version 65.0,
this version of the Java Runtime only recognizes … up to 61.0
```

JDK 21로 만든 것을 JVM 17에서 실행한 거예요. 빌드 파일 어디에 무엇을 적어야 할까요? "자바 버전"처럼 보이는 자리가 여럿이라 헷갈려요.

## 2. 직관

번역가에게 일을 맡기는 의뢰서예요.

- 어떤 번역가에게 맡기나: 플러그인과 그 버전
- 어떤 사전을 쓰나: `jvmToolchain`
- 어느 나라 독자가 읽나: `jvmTarget`
- 더 부탁할 것은: `compilerOptions`. "애매하면 멈추고 물어봐 주세요" 같은 것이에요

> [!tip] 🧩 비유가 깨지는 지점
> 사전과 독자가 달라도 번역은 돼요. 하지만 최신 사전에만 있는 낱말(새 JDK의 클래스)을 쓰면 독자는 못 읽어요. 컴파일러가 늘 막아 주지는 않아요. 10절에서 다시 봐요.

## 3. 정확한 정의

**KGP**는 Gradle이 코틀린을 다루게 해 주는 플러그인이에요. JVM만 쓰면 `kotlin("jvm")`, 여러 플랫폼이면 `kotlin("multiplatform")`을 적어요.

**소스셋**은 함께 컴파일되는 소스와 그 의존성의 묶음이에요.

![[46-04_source-sets.svg]]

컴파일러 옵션은 세 곳에 적을 수 있어요.

![[46-04_three-levels.svg]]

> [!quote] 📜 명세 — [Compiler options in the Kotlin Gradle plugin](https://kotlinlang.org/docs/gradle-compiler-options.html)
> 위 단계의 값이 아래 단계의 기본값이 돼요. 아래 단계에 적은 값이 그것을 덮어써요. 되도록 `kotlin { }`에 모으고 다른 것만 태스크에 적으라고 권해요.

## 4. 가장 작은 예제

**코드: `calendar` 모듈의 설정이에요.**

```kotlin title="calendar/build.gradle.kts" snippet="_examples/gradle-lab/calendar/build.gradle.kts#kotlin"
kotlin {
    jvmToolchain(21)
    explicitApi()                                   // public에 이름표를 강제한다
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17                // 만드는 바이트코드의 버전
        allWarningsAsErrors = true
        optIn.add("kotlin.time.ExperimentalTime")
    }
}

java { targetCompatibility = JavaVersion.VERSION_17 }
```

| 적은 것 | 하는 일 |
|---|---|
| `jvmToolchain(21)` | JDK 21로 컴파일하고 테스트해요. 없으면 찾아 내려받게 할 수도 있어요 |
| `explicitApi()` | 공개할 것에 `public`과 타입을 꼭 적게 해요. 라이브러리용이에요 |
| `jvmTarget` | JVM 17에서도 돌아가는 `.class`를 만들어요 |
| `allWarningsAsErrors` | 경고가 하나라도 있으면 빌드를 멈춰요 |
| `optIn.add(…)` | 실험적 API를 쓰겠다고 모듈 전체에 동의해요 |

`explicitApi()`를 켜고 `fun noLabel() = 1`을 적어 봤어요.

**결과: 공개인지 아닌지 분명히 하라고 해요.**

```text fragment
e: …/Holidays.kt:21:1 Visibility must be specified in explicit API mode.
```

## 5. 실행 과정 따라가기

숫자 셋을 구별해 봐요.

![[46-04_three-jdks.svg]]

위 설정에서 마지막 줄(`java { targetCompatibility = … }`)을 지우고, 자바 파일을 하나 넣어 빌드했어요.

**결과: 자바와 코틀린이 다른 숫자를 쓴다고 멈춰요.**

```text fragment
⛔ Inconsistent JVM Target Compatibility Between Java and Kotlin Tasks
  Inconsistent JVM-target compatibility detected for tasks
  'compileJava' (21) and 'compileKotlin' (17).
```

`jvmTarget`은 코틀린에게만 하는 말이에요. 자바 컴파일러는 툴체인의 21을 그대로 썼어요. 그래서 둘을 함께 적어야 해요.

**17로 낮출 까닭이 없다면 `jvmTarget`을 아예 적지 않아요.** 그러면 둘 다 툴체인을 따라가니 어긋날 일이 없어요.

## 6. 내부에서는

옵션의 값은 글자가 아니라 타입이 있는 값이에요. `jvmTarget = "17"`로 적으면 빌드 파일이 컴파일되지 않아요. `JvmTarget.JVM_17`을 써요. 오타를 미리 잡으려는 거예요.

전용 이름이 없는 옵션만 글자로 넘겨요.

```kotlin fragment
kotlin { compilerOptions { freeCompilerArgs.add("-Xjdk-release=17") } }
```

테스트가 `internal`을 볼 수 있는 것도 플러그인이 해 준 일이에요.

**코드: `holidays`는 `internal`인데 테스트에서 보여요.**

```kotlin title="HolidaysTest.kt" snippet="_examples/gradle-lab/calendar/src/test/kotlin/lab/calendar/HolidaysTest.kt#internal-test"
class HolidaysTest {
    @Test
    fun findsNext() = assertEquals(LocalDate(2027, 1, 1), nextHoliday(LocalDate(2026, 12, 24)))

    @Test
    fun seesInternal() = assertEquals(2, holidays.size)   // internal이지만 같은 모듈의 테스트라 보인다
}
```

main과 test는 따로 컴파일돼요. 플러그인이 둘을 "연결된 컴파일"로 묶어 두어서 같은 모듈로 쳐요.

> [!note] 🕰️ Kotlin 2.2.0부터 — [Compiler options](https://kotlinlang.org/docs/gradle-compiler-options.html)
> 예전의 `kotlinOptions { }` 블록은 더 쓸 수 없어요. `compilerOptions { }`로 옮기고, 글자로 적던 값을 타입이 있는 값으로 바꿔요. `freeCompilerArgs +=`는 `add`나 `addAll`로 바꿔요.

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — [Configure a Gradle project](https://kotlinlang.org/docs/gradle-configure-project.html)
> 코틀린 컴파일러 자신은 툴체인이 아니라 Gradle이 도는 JDK에서 돌아요. 2.5.0이 완전히 지원하는 Gradle은 8.14부터 9.8.1까지예요. 플러그인은 프로젝트의 `.kotlin` 폴더에 작업 파일을 두니, 이 폴더를 `.gitignore`에 넣어요.

## 7. 다른 개념과의 관계

- **[[40-09_jvmTarget과_툴체인|jvmTarget과 툴체인]]**: 두 숫자의 관계를 끝까지 파고들어요.
- **[[40-05_자바에서_코틀린_호출하기|자바에서 부르기]]**: `-jvm-default` 옵션은 `jvmDefault = JvmDefaultMode.NO_COMPATIBILITY`로 적어요.
- **[[46-06_Gradle_빌드_성능|빌드 성능]]**: 바뀐 파일만 컴파일하는 것과 코틀린 데몬을 다뤄요.
- **[[40-06_자바_프로젝트의_코틀린_전환|자바 프로젝트 전환]]**: 자바와 섞인 모듈에서 컴파일 순서가 어떻게 되는지 봐요.

## 8. 실전 판단 기준과 대안

| 프로젝트 | 적을 것 |
|---|---|
| 서버 앱 | `jvmToolchain(21)`만. 서버의 JVM과 같은 숫자로 |
| 공개 라이브러리 | `jvmToolchain`에 더해 낮은 `jvmTarget`, `explicitApi()` |
| 새 프로젝트 | 처음부터 `allWarningsAsErrors = true` |
| 오래된 프로젝트 | 경고를 다 고친 모듈부터 하나씩 켜요 |
| 한 파일만 실험적 API를 씀 | 빌드 파일 대신 그 파일에 `@OptIn` |

`optIn`을 모듈 전체에 켜면 누가 어디서 실험적 API를 쓰는지 보이지 않아요. 정말 여러 파일에서 쓸 때만 켜요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`jvmToolchain(17)`이면 Gradle도 17로 돈다."** Gradle은 `JAVA_HOME`이나 자기 설정의 JDK로 돌아요. 툴체인은 컴파일과 테스트에만 쓰여요.

**오해 2 — "코틀린 버전을 올리려면 여러 곳을 고쳐야 한다."** 플러그인 버전 하나면 돼요. 표준 라이브러리와 `kotlin("test")`는 그 버전을 따라와요. 따로 고칠 것은 KSP처럼 컴파일러에 붙는 다른 플러그인이에요.

> [!warning] ⚠️ 함정: 모듈마다 플러그인 버전을 적으면 어긋나요
> 한 빌드에서 `kotlin("jvm") version "…"`은 한 번만 적어요. 연습 프로젝트는 맨 위 빌드 파일에 `alias(libs.plugins.kotlin.jvm) apply false`로 버전만 정하고, 버전 숫자는 카탈로그 한 곳에 둬요.

## 10. 주의점 — 성능·안전성·유지보수

툴체인 21에 `jvmTarget` 17이면 **21에만 있는 자바 메서드**도 컴파일을 통과해요. 정말 그런지 JVM 17에서 돌려 봤어요.

![[46-04_new-api-trap.svg]]

- **안전성**: `jvmTarget`을 낮췄다면 `-Xjdk-release`도 같은 숫자로 넘겨요.
- **성능**: 옵션을 바꾸면 그 모듈이 처음부터 다시 컴파일돼요. 자주 바꾸는 값을 옵션으로 만들지 않아요.
- **유지보수**: `-X`로 시작하는 옵션은 언제든 바뀔 수 있어요. 까닭과 없앨 때를 적어 둬요.

## 11. 확인 문제

1. 서버의 JVM은 17이고 개발자들은 JDK 21을 써요. 가장 간단하고 안전한 설정은 무엇일까요?
2. `tasks.compileTestKotlin { compilerOptions { allWarningsAsErrors = false } }`는 무엇을 하나요?
3. 블로그의 `kotlinOptions { jvmTarget = "17" }`을 지금 방식으로 바꿔 보세요.
4. 별도 모듈 `calendar-test-tools`에서 `calendar`의 `internal` 함수를 부르려니 안 돼요. 같은 폴더의 테스트에서는 되는데 왜 다를까요?

> [!example]- 🧩 정답과 해설
> 1. `jvmToolchain(17)`이에요. 컴파일도 테스트도 17로 하니 21에만 있는 것을 쓰면 바로 걸려요. 개발자 컴퓨터의 JDK는 그대로 둬도 돼요.
> 2. 모듈 전체는 경고를 오류로 보되 테스트 코드의 컴파일에서만 풀어 줘요. 좁은 곳에 적은 것이 이기니까요.
> 3. `kotlin { compilerOptions { jvmTarget = JvmTarget.JVM_17 } }`이에요. `org.jetbrains.kotlin.gradle.dsl.JvmTarget`을 import해요.
> 4. main과 test는 플러그인이 연결된 컴파일로 묶어 같은 모듈로 쳐요. 다른 Gradle 모듈은 다른 모듈이라 `internal`이 보이지 않아요.

## 12. 핵심 정리

`kotlin("jvm")` 플러그인의 버전이 코틀린의 버전이에요. 컴파일러 옵션은 `kotlin { compilerOptions { } }`에 타입이 있는 값으로 적고, 다른 것만 태스크에 적어요. `jvmToolchain`은 컴파일에 쓰는 JDK, `jvmTarget`은 결과가 돌아갈 JVM이에요. 까닭이 없다면 툴체인만 적어 자바와 코틀린을 맞춰요.

## 이 개념이 쓰이는 코틀린 노트

- [[40-09_jvmTarget과_툴체인]] — 두 숫자 깊이 보기
- [[46-05_멀티_모듈과_컨벤션_플러그인]] — 설정을 나눠 쓰기
- [[46-06_Gradle_빌드_성능]] — 증분 컴파일과 데몬
- [[40-06_자바_프로젝트의_코틀린_전환]] — 자바와 섞인 모듈
