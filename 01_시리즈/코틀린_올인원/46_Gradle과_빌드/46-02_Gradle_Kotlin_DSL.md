---
id: "46-02"
title: Gradle Kotlin DSL
part: "[[46-00_Gradle과_빌드_지도]]"
type: concept
level: 2
scope: implementation
platforms: [common]
stability: stable
prereq:
  - "[[08-03_첫_Gradle_프로젝트]]"
  - "[[21-02_타입_안전한_빌더]]"
related:
  - "[[46-01_Gradle_핵심_개념과_빌드_단계]]"
  - "[[46-03_Gradle_의존성_관리]]"
  - "[[46-04_Kotlin_Gradle_플러그인(KGP)]]"
aliases: [Kotlin DSL, build.gradle.kts, 타입 안전 접근자, type-safe accessor, Groovy DSL]
examples:
  - _examples/gradle-lab/app/build.gradle.kts
  - _examples/gradle-lab/settings.gradle.kts
sources:
  - gradle-docs:kotlin-dsl
  - gradle-docs:groovy-to-kotlin
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/build]
---

# 46-02. Gradle Kotlin DSL — 빌드 파일도 코틀린 코드예요

> **한 줄 요약**: `build.gradle.kts`는 진짜 코틀린 파일이라 자동 완성과 오타 검사가 되고, `plugins` 블록을 먼저 읽어 `implementation` 같은 이름을 만들어 준 뒤 나머지를 컴파일해요.

![[46-02_plugins-first.svg]]

- 중괄호 블록은 특별한 문법이 아니라 **람다를 받는 함수**예요.
- 이름이 빨갛다면 그 이름을 만드는 플러그인이 `plugins { }`에 있는지 봐요.
- 태스크는 `tasks.register`로 만들어요. `create`는 쓰지 않아요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[08-03_첫_Gradle_프로젝트|첫 Gradle 프로젝트]]에서 빌드 파일을 받아 적어 봤어요. [[21-02_타입_안전한_빌더|DSL을 만드는 법]]도 배웠어요.
> **이 노트**는 그 둘을 이어 빌드 파일을 코틀린 코드로 읽어요.
> **다음**은 `dependencies` 블록을 깊이 보는 [[46-03_Gradle_의존성_관리|의존성 관리]]예요.
>
> 이 노트의 목표
> 1. 빌드 파일의 각 줄이 어떤 코틀린 문법인지 말할 수 있어요.
> 2. "Unresolved reference" 오류의 까닭을 찾을 수 있어요.
> 3. Groovy로 쓴 예제를 Kotlin DSL로 옮길 수 있어요.
>
> 읽는 시간 약 18분 · 회독 레벨 2

## 1. 왜 필요할까

블로그에서 찾은 설정을 `build.gradle.kts`에 붙여 넣었더니 온통 빨간 줄이에요. 그 글은 Groovy로 쓴 `build.gradle`이었어요. 비슷해 보이는데 뭘 고쳐야 할까요?

빌드 파일을 주문처럼 외우면 이럴 때 막혀요. 코틀린 코드로 읽으면, 이미 아는 문법이에요.

## 2. 직관

빌드 파일은 식당의 주문서예요. 그런데 이 주문서는 **메뉴판을 먼저 고르면 그 메뉴 이름이 인쇄돼 나와요.**

`plugins { }`가 메뉴판을 고르는 일이에요. 자바 메뉴판을 고르면 `implementation`이라는 칸이 생기고, 실행 메뉴판(`application`)을 고르면 `run`이라는 칸이 생겨요. 인쇄되지 않은 이름을 적으면 바로 "그런 메뉴는 없어요"라고 해요.

> [!tip] 🧩 비유가 깨지는 지점
> 식당은 주문서를 받고 바로 요리하지만, Gradle은 주문서를 다 읽고 할 일의 순서를 정한 뒤에 시작해요. 빌드 파일에 적은 줄이 곧바로 "실행"되는 것이 아니라 "설정"이에요.

## 3. 정확한 정의

**Kotlin DSL**은 코틀린으로 Gradle을 설정하는 방법이에요. 파일 이름이 `.gradle.kts`로 끝나면 켜져요.

**타입 안전 접근자**는 플러그인이 더한 것들을 코틀린 이름으로 부를 수 있게 Gradle이 만들어 주는 확장이에요. `implementation`, `kotlin { }`, `tasks.test`가 그래요.

> [!quote] 📜 명세 — [Gradle Kotlin DSL Primer](https://docs.gradle.org/current/userguide/kotlin_dsl.html)
> 쓸 수 있는 접근자는 `plugins { }` 블록 바로 뒤, 나머지를 실행하기 직전에 정해져요. 그 뒤에 만든 것에는 접근자가 없어요.

빌드 파일의 문법은 모두 앞에서 배운 것이에요.

| 빌드 파일 | 코틀린 문법 |
|---|---|
| `dependencies { … }` | 수신 객체 지정 람다를 받는 함수 |
| `implementation("…")` | 확장 함수 호출 |
| `` `java-library` `` | 백틱으로 감싼 이름의 프로퍼티 |
| `libs.slf4j.api` | 프로퍼티를 이어 읽기 |
| `mainClass = "…"` | `=`를 바꿔 쓰는 연산자 함수 |

## 4. 가장 작은 예제

**코드: 모듈 셋을 묶는 `settings.gradle.kts`예요.**

```kotlin title="settings.gradle.kts" snippet="_examples/gradle-lab/settings.gradle.kts#settings"
rootProject.name = "gradle-lab"

dependencyResolutionManagement {
    repositories { mavenCentral() }
}

include("calendar", "planner", "app")
```

**코드: 그중 `app` 모듈의 메뉴판이에요. `alias(…)`는 [[46-03_Gradle_의존성_관리|버전 카탈로그]]에 적은 이름이에요.**

```kotlin title="app/build.gradle.kts" snippet="_examples/gradle-lab/app/build.gradle.kts#plugins"
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}
```

**코드: 메뉴판 덕분에 생긴 `implementation`과 `runtimeOnly`를 써요.**

```kotlin title="app/build.gradle.kts" snippet="_examples/gradle-lab/app/build.gradle.kts#dependencies"
dependencies {
    implementation(project(":planner"))
    implementation(platform(libs.coroutines.bom))   // 버전 목록만 가져온다
    implementation(libs.coroutines.core)            // 버전을 적지 않는다
    runtimeOnly(libs.slf4j.jdk14)                   // 실행할 때만 필요하다
}
```

`runtimeOnly`를 `runtimeOnyl`로 잘못 적어 봤어요.

**결과: 줄 번호와 틀린 이름을 바로 알려 줘요.**

```text fragment
e: …/app/build.gradle.kts:13:5: Unresolved reference 'runtimeOnyl'.
```

Groovy 파일에 같은 오타를 넣으면 그 줄을 실행하다가 `Could not find method runtimeOnyl()`이라고 해요.

![[46-02_typo.svg]]

## 5. 실행 과정 따라가기

접근자가 언제 생기는지 확인해 봐요. 빌드 파일 안에서 `tool`이라는 구성을 새로 만들고 바로 써요.

**코드: 만든 다음 줄인데도 이름을 몰라요.**

```kotlin fragment
configurations.create("tool")
dependencies { tool(libs.slf4j.api) }   // Unresolved reference 'tool'
```

스크립트는 **통째로 컴파일한 뒤** 실행돼요. 컴파일할 때는 첫 줄이 아직 실행되지 않아서 `tool`이라는 이름이 세상에 없어요. 이럴 때는 글자로 불러요.

![[46-02_no-accessor.svg]]

```kotlin fragment
dependencies { "tool"(libs.slf4j.api) }
```

글자를 함수처럼 부르는 이 모양은 `String`에 `invoke` 연산자를 더해 둔 것이에요. 대신 오타는 그 줄을 실행할 때 `Configuration with name 'toool' not found.`로 알게 돼요.

## 6. 내부에서는

빌드 파일에 할 일(태스크)을 하나 더해 봐요.

**코드: 이름을 적은 파일을 만들어 jar에 넣어요.**

```kotlin title="app/build.gradle.kts" snippet="_examples/gradle-lab/app/build.gradle.kts#task"
val buildInfo = tasks.register("buildInfo") {
    val outputFile = layout.buildDirectory.file("build-info.txt")
    val versionText = provider { "이름=${project.name}" }
    inputs.property("version", versionText)
    outputs.file(outputFile)
    doLast { outputFile.get().asFile.writeText(versionText.get()) }
}

tasks.jar { from(buildInfo) }
```

`register`의 중괄호는 바로 실행되지 않아요. 누가 그 태스크를 필요로 할 때 실행돼요. `from(buildInfo)`는 "jar를 만들 때 이것이 필요하다"는 연결이에요.

![[46-02_register-create.svg]]

`provider { … }`도 같은 생각이에요. 값을 지금 계산하지 않고, 필요할 때 계산하는 상자예요. `inputs`와 `outputs`를 적어 두면 Gradle이 바뀐 것이 없을 때 그 일을 건너뛰어요.

> [!note] 🕰️ Gradle 9.6부터 — [Kotlin DSL Primer](https://docs.gradle.org/current/userguide/kotlin_dsl.html)
> `val buildInfo by tasks.registering { … }`라는 예전 모양은 이제 권하지 않는다는 경고가 나와요. 위처럼 `val buildInfo = tasks.register("buildInfo") { … }`로 적어요.

> [!note]- ⚙️ 구현 세부 · Gradle 9.7.0과 Kotlin 2.5.0 — [Kotlin DSL Primer](https://docs.gradle.org/current/userguide/kotlin_dsl.html)
> 빌드 파일은 프로젝트의 코틀린이 아니라 **Gradle에 들어 있는 코틀린**으로 컴파일돼요. 9.7.0에는 2.4.0이 들어 있어요. 그래서 내 코드에서 되는 최신 문법이 빌드 파일에서는 안 될 수 있어요.

## 7. 다른 개념과의 관계

- **[[21-02_타입_안전한_빌더|DSL 만들기]]**: `dependencies { }` 안에서 `implementation`이 보이는 까닭이에요.
- **[[14-09_provideDelegate로_위임_생성_제어|provideDelegate]]**: 예전 모양인 `by tasks.registering`이 이름을 알아낸 방법이에요.
- **[[46-01_Gradle_핵심_개념과_빌드_단계|빌드 단계]]**: 설정과 실행이 나뉘는 까닭을 자세히 다뤄요.
- **[[08-05_스크립트와_REPL|스크립트]]**: `.kts` 파일을 실행하는 또 다른 방법이에요.

## 8. 실전 판단 기준과 대안

Groovy 예제를 옮길 때는 이것부터 바꿔요.

![[46-02_groovy-to-kotlin.svg]]

**코드: Groovy로 쓴 세 줄이에요.**

```groovy
implementation 'a:b:1.0'
include 'app'
group 'com.example'
```

**코드: 같은 줄을 Kotlin DSL로 옮겼어요.**

```kotlin fragment
implementation("a:b:1.0")
include("app")
group = "com.example"
```

나머지는 표에서 찾아요.

| Groovy | Kotlin DSL |
|---|---|
| `id 'org.jetbrains.kotlin.jvm' version '2.5.0'` | `kotlin("jvm") version "2.5.0"` |
| `task hello { … }` | `tasks.register("hello") { … }` |
| `test { … }` | `tasks.test { … }` |
| `withType(Test) { … }` | `tasks.withType<Test>().configureEach { … }` |
| `def junit = '6.0.3'` | `val junit = "6.0.3"` |

새 프로젝트는 Kotlin DSL로 시작해요. 잘 돌아가는 Groovy 빌드는 급히 옮기지 않아도 돼요. 두 가지를 한 프로젝트에 섞을 수 있으니 고칠 일이 있는 모듈부터 옮겨요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "빌드 파일의 `println`은 그 태스크를 실행할 때 나온다."** 태스크의 `doLast` 밖에 있으면 설정할 때 나와요. 다른 태스크를 실행해도 나와요.

**오해 2 — "`kotlin("jvm")`과 `id("…")`는 다르다."** `kotlin("jvm")`은 `id("org.jetbrains.kotlin.jvm")`을 줄인 함수예요.

> [!warning] ⚠️ 함정: 빨간 줄이 진짜 오류가 아닐 때가 있어요
> `plugins`를 고친 직후에는 IDE가 새 이름을 아직 몰라요. Gradle 프로젝트를 다시 불러온 뒤에도 빨간지 봐요. 터미널에서 `./gradlew help`가 성공하면 파일은 멀쩡한 거예요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 처음 한 번은 Groovy보다 느려요. 스크립트를 컴파일하니까요. 결과는 저장해 두고 다시 써요.
- **안전성**: 빌드 파일에 비밀번호를 적지 않아요. `providers.gradleProperty("…")`나 환경 변수로 읽어요.
- **유지보수**: 빌드 파일이 백 줄을 넘으면 [[46-05_멀티_모듈과_컨벤션_플러그인|컨벤션 플러그인]]으로 옮겨요. 조건문과 반복문이 늘고 있다면 옮길 때예요.

## 11. 확인 문제

1. `tasks.test { useJUnitPlatform() }`에서 `tasks`, `test`, `{ }`는 각각 어떤 코틀린 문법인가요?
2. `apply(plugin = "java-library")` 아래에 `implementation("…")`을 적었더니 `Unresolved reference`예요. 두 가지로 고쳐 보세요.
3. Groovy의 `testImplementation 'org.junit.jupiter:junit-jupiter:6.0.3'`을 Kotlin DSL로 바꿔 보세요.
4. `tasks.create("report") { file("big.txt").readText() }` 때문에 다른 일을 시켜도 빌드가 느려졌어요. 왜이고 어떻게 고칠까요?

> [!example]- 🧩 정답과 해설
> 1. `tasks`는 프로퍼티, `test`는 접근자로 만들어진 확장 프로퍼티, `{ }`는 그것을 함수처럼 불러(`invoke`) 넘긴 람다예요.
> 2. `plugins { `` `java-library` `` }`로 옮기거나, `"implementation"("…")`처럼 글자로 불러요. 앞의 방법이 나아요.
> 3. `testImplementation("org.junit.jupiter:junit-jupiter:6.0.3")`이에요. 괄호와 큰따옴표를 더했어요.
> 4. `create`는 다른 일을 시켜도 중괄호를 실행하고, 파일 읽기가 `doLast` 밖에 있어 설정할 때마다 읽어요. `register`로 바꾸고 읽기는 `doLast { … }` 안으로 옮겨요.

## 12. 핵심 정리

`build.gradle.kts`는 컴파일되는 코틀린 코드예요. Gradle은 `plugins { }`를 먼저 읽어 `implementation` 같은 이름을 만들고 나머지를 컴파일해요. 그 뒤에 생긴 이름은 글자로 불러요. 태스크는 `register`로 만들어 필요할 때만 설정하게 하고, 할 일은 `doLast`에 적어요.

## 이 개념이 쓰이는 코틀린 노트

- [[46-03_Gradle_의존성_관리]] — `dependencies` 깊이 보기
- [[46-04_Kotlin_Gradle_플러그인(KGP)]] — `kotlin { }` 깊이 보기
- [[46-05_멀티_모듈과_컨벤션_플러그인]] — 빌드 코드를 나눠 쓰기
- [[21-02_타입_안전한_빌더]] — 이 모양을 직접 만드는 법
