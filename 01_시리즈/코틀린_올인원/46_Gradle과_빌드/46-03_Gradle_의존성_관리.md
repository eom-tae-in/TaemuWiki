---
id: "46-03"
title: Gradle 의존성 관리
part: "[[46-00_Gradle과_빌드_지도]]"
type: concept
level: 2
scope: implementation
platforms: [common]
stability: stable
prereq:
  - "[[05-03_빌드와_의존성_기초]]"
  - "[[46-02_Gradle_Kotlin_DSL]]"
related:
  - "[[46-05_멀티_모듈과_컨벤션_플러그인]]"
  - "[[46-06_Gradle_빌드_성능]]"
  - "[[46-08_재현_가능한_빌드]]"
aliases: [implementation, api와 implementation, 버전 카탈로그, version catalog, libs.versions.toml, BOM, 의존성 충돌]
examples:
  - _examples/gradle-lab/calendar/build.gradle.kts
  - _examples/gradle-lab/planner/build.gradle.kts
  - _examples/gradle-lab/gradle/libs.versions.toml
viz: [tool-api-vs-implementation]
sources:
  - gradle-docs:configurations
  - gradle-docs:java-library
  - gradle-docs:version-catalogs
  - gradle-docs:platforms
  - gradle-docs:graph-resolution
  - gradle-docs:dependency-best-practices
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/build]
---

# 46-03. Gradle 의존성 관리 — 누가, 언제, 어느 버전을 보나

> **한 줄 요약**: 라이브러리를 더할 때는 "내 공개 함수에 그 타입이 보이나"로 `api`와 `implementation`을 고르고, 버전은 카탈로그 한 곳에 적고, 실제로 무엇이 쓰이는지는 `dependencies`로 확인해요.

![[46-03_four-configs.svg]]

- 고민되면 `implementation`이에요. 모자라면 컴파일러가 알려 줘요.
- 같은 라이브러리의 버전이 둘이면 **높은 쪽 하나만** 남아요.
- 카탈로그는 내가 적는 버전을 모으고, BOM은 **딸려 온 것의 버전**까지 맞춰요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[05-03_빌드와_의존성_기초|의존성 기초]]에서 라이브러리를 한 줄로 더해 봤어요. [[46-02_Gradle_Kotlin_DSL|Kotlin DSL]]로 그 줄을 읽는 법도 배웠어요.
> **이 노트**는 모듈이 여럿일 때 의존성이 어디까지 보이고, 버전이 어떻게 정해지는지 다뤄요.
> **다음**은 컴파일러를 설정하는 [[46-04_Kotlin_Gradle_플러그인(KGP)|Kotlin Gradle 플러그인]]이에요.
>
> 이 노트의 목표
> 1. 네 가지 구성 가운데 하나를 까닭을 대며 고를 수 있어요.
> 2. 버전 충돌이 어떻게 풀렸는지 찾아볼 수 있어요.
> 3. 버전 카탈로그와 BOM을 함께 쓸 수 있어요.
>
> 읽는 시간 약 22분 · 회독 레벨 2

## 1. 왜 필요할까

두 가지 일이 자주 생겨요.

- 어제까지 되던 앱이 라이브러리 하나를 더한 뒤 `NoSuchMethodError`로 멈춰요. 나는 다른 라이브러리를 건드리지 않았어요.
- 모듈 하나의 한 줄을 고쳤는데 200개 모듈이 다시 컴파일돼요.

앞은 **버전**이, 뒤는 **보이는 범위**가 정해지는 규칙을 몰라서 생겨요.

## 2. 직관

회사에서 외주를 맡기는 일을 떠올려요.

- 내가 맡긴 업체가 **또 다른 업체**에 일을 맡겨요. 나는 그 업체의 이름을 몰라도 돼요. 이것이 `implementation`이에요.
- 계약서에 "결과물은 가나다 업체의 양식으로 드립니다"라고 적혀 있다면, 나도 그 양식을 알아야 해요. 이것이 `api`예요.

> [!tip] 🧩 비유가 깨지는 지점
> 이름을 몰라도 그 업체의 물건은 우리 창고에 들어와요. `implementation`으로 감춘 것도 **실행할 때는 전부 함께** 있어요. 감추는 것은 컴파일할 때의 이름뿐이에요.

## 3. 정확한 정의

- **구성**(configuration): 의존성을 쓰임새별로 담는 바구니예요. `implementation`, `api`가 바구니 이름이에요.
- **전이 의존성**: 내가 적은 라이브러리가 필요로 해서 딸려 온 라이브러리예요.
- **클래스패스**: 컴파일하거나 실행할 때 클래스를 찾는 목록이에요. 컴파일용과 실행용이 따로 있어요.

| 구성 | 내가 컴파일할 때 | 실행할 때 | 나를 쓰는 모듈이 컴파일할 때 |
|---|:---:|:---:|:---:|
| `implementation` | ○ | ○ | 안 보여요 |
| `api` | ○ | ○ | **보여요** |
| `compileOnly` | ○ | 없어요 | 안 보여요 |
| `runtimeOnly` | 안 보여요 | ○ | 안 보여요 |

> [!quote] 📜 명세 — [The Java Library Plugin](https://docs.gradle.org/current/userguide/java_library_plugin.html)
> 공개된 곳에 타입이 나타나면 `api`예요. 부모 클래스, 공개 함수의 인자와 결과, 공개 필드가 그런 곳이에요. 함수 본문이나 `private` 멤버에만 나타나면 `implementation`이에요.

## 4. 가장 작은 예제

모듈이 셋이에요. `app`은 `planner`를, `planner`는 `calendar`를 써요.

**코드: `calendar`는 라이브러리 둘을 써요.**

```kotlin title="Holidays.kt" snippet="_examples/gradle-lab/calendar/src/main/kotlin/lab/calendar/Holidays.kt#holidays"
private val log = LoggerFactory.getLogger("calendar")

internal val holidays: List<LocalDate> = listOf(LocalDate(2027, 1, 1), LocalDate(2027, 3, 1))

public fun nextHoliday(from: LocalDate): LocalDate {
    log.debug("{} 다음 쉬는 날을 찾아요", from)
    return holidays.first { it > from }
}
```

`LocalDate`는 공개 함수의 인자와 결과에 있으니 부르는 쪽도 알아야 해요. `LoggerFactory`는 파일 안에서만 써요.

![[46-03_where-type-shows.svg]]

**코드: 그래서 구성이 달라요.**

```kotlin title="calendar/build.gradle.kts" snippet="_examples/gradle-lab/calendar/build.gradle.kts#dependencies"
dependencies {
    api(libs.kotlinx.datetime)          // 공개 함수의 인자와 결과에 LocalDate가 보인다
    implementation(libs.slf4j.api)      // 함수 안에서만 쓴다
    testImplementation(kotlin("test"))
}
```

`api`를 `implementation`으로 바꾸면 `calendar`는 멀쩡하고 **부르는 쪽인 `planner`가** 깨져요.

```text fragment
e: …/Countdown.kt:10:32 Cannot access class 'kotlinx.datetime.LocalDate'.
Check your module classpath for missing or conflicting dependencies.
```

이 메시지를 보면 "내가 부른 라이브러리가 `api`로 내놓아야 할 것을 감췄구나"라고 읽어요.

## 5. 실행 과정 따라가기

이번에는 `planner`가 `calendar`를 어떻게 잇는지 봐요.

**코드: 밖에 내놓는 함수에는 `String`만 있어요.**

```kotlin title="Countdown.kt" snippet="_examples/gradle-lab/planner/src/main/kotlin/lab/planner/Countdown.kt#countdown"
fun countdown(today: String): String {
    val start = LocalDate.parse(today)
    val days = start.daysUntil(nextHoliday(start))
    return "쉬는 날까지 ${days}일"
}
```

**코드: 그래서 `calendar`를 감춰요.**

```kotlin title="planner/build.gradle.kts" snippet="_examples/gradle-lab/planner/build.gradle.kts#dependencies"
dependencies {
    implementation(project(":calendar"))    // 바꿔 볼 줄: api(project(":calendar"))
    testImplementation(kotlin("test"))
}
```

이제 `app`에서 `nextHoliday`를 부르면 `Unresolved reference`예요. 그런데 앱을 실행하면 잘 돌아가요. 실행용 목록에는 `calendar`가 있으니까요.

![[46-03_wall.svg]]

감추는 것의 진짜 이득은 빌드 시간이에요. `calendar`를 고치고 `:app:run`을 다시 실행해 어느 모듈이 컴파일됐는지 봤어요.

![[46-03_who-recompiles.svg]]

> [!viz] V32 · `api` vs `implementation`과 재컴파일 범위
> 🌐 [웹에서 단계·일시정지·속도를 조절하며 보기](https://eom-tae-in.github.io/TaemuWiki/kotlin/viz/tool-api-vs-implementation/)
> **학습 목표**: 가운데 모듈이 implementation을 쓸 때와 api를 쓸 때, 아래 모듈을 고치면 어느 모듈이 다시 컴파일되는지 예측할 수 있어요.
>
> > [!note]- 단계별 설명 (시나리오 2개 · 6단계)
> > **① implementation으로 감추기**
> > 1. app은 planner를, planner는 calendar를 써요. planner가 implementation으로 이어서 app은 calendar의 이름을 몰라요. (build.gradle.kts 8행)
> > 2. nextHoliday의 본문에서 기록하는 글자만 고쳤어요. 밖에서 보이는 모양이 그대로라 calendar만 다시 컴파일돼요. (build.gradle.kts 12·11행)
> >     - 🔮 calendar의 함수 안쪽만 고치고 앱을 다시 실행하면 어느 모듈이 컴파일될까요? → **calendar만**. planner가 보는 것은 calendar의 공개된 모양이에요. 그것이 그대로라 다시 컴파일할 까닭이 없어요.
> > 3. 이번에는 calendar에 공개 함수를 하나 더했어요. planner는 그 모양을 보니 다시 컴파일되고, app은 calendar를 모르니 그대로예요. (build.gradle.kts 11·8행)
> >     - 🔮 calendar에 공개 함수를 더하면 app은 다시 컴파일될까요? → **아니요, app은 calendar를 못 봐요**. planner의 공개된 모양은 그대로예요. implementation이 변화를 막아 줘요.
> >
> > **② api로 내놓기**
> > 1. 주석에 적힌 대로 implementation을 api로 바꿨어요. 이제 app도 calendar를 봐요. 보이는 것이 늘어서 app이 다시 컴파일돼요. (build.gradle.kts 8행)
> > 2. calendar의 본문만 고쳤어요. api로 이어도 공개된 모양이 그대로면 calendar만 컴파일돼요. (build.gradle.kts 12행)
> >     - 🔮 api로 이은 상태에서 calendar의 본문만 고치면 어느 모듈이 컴파일될까요? → **calendar만**. api가 넓히는 것은 보이는 범위예요. 보이는 모양이 그대로면 아무도 다시 컴파일하지 않아요.
> > 3. calendar에 공개 함수를 더했어요. 이번에는 app까지 셋 다 다시 컴파일돼요. 위로 모듈이 더 있다면 거기까지 이어져요. (build.gradle.kts 11행)
> >
> > 모듈 셋짜리 연습 프로젝트(gradle-lab)를 고치며 :app:run을 실행하고, compileKotlin이 실행됐는지 UP-TO-DATE인지 본 결과예요. Gradle 9.7.0과 Kotlin 2.5.0에서 확인했어요.

## 6. 내부에서는

**버전 충돌.** `app`에 코루틴 1.10.2를 적었는데 다른 곳이 1.11.0을 요구하면 어떻게 될까요?

![[46-03_highest-wins.svg]]

무엇이 뽑혔는지, 왜인지는 이렇게 물어봐요.

```bash
./gradlew :app:dependencyInsight --configuration runtimeClasspath --dependency kotlinx-coroutines-core
```

**결과: 까닭과 바뀐 내역이 나와요.**

```text fragment
Selection reasons:
   - By constraint
   - By conflict resolution: between versions 1.11.0 and 1.10.2
org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2 -> 1.11.0
```

전체 나무는 `./gradlew :app:dependencies --configuration runtimeClasspath`로 봐요.

**결과: 화살표와 괄호만 읽을 줄 알면 돼요.**

```text fragment
+--- project ':planner'
|    \--- project ':calendar'
|         +--- org.jetbrains.kotlinx:kotlinx-datetime:0.9.1
|         \--- org.slf4j:slf4j-api:2.0.20
\--- org.jetbrains.kotlinx:kotlinx-coroutines-core -> 1.11.0
```

`->`는 "이 버전으로 바뀌었다", `(*)`는 "위에서 이미 펼쳤다", `(c)`는 "버전 규칙일 뿐 라이브러리는 아니다"예요.

> [!note]- ⚙️ 구현 세부 · Gradle 9.7.0과 Kotlin 2.5.0 — [Graph resolution](https://docs.gradle.org/current/userguide/graph_resolution.html)
> 높은 버전을 고르는 것은 Gradle의 규칙이에요. Maven은 "나에게서 가까운 쪽"을 골라요. 그래서 같은 의존성을 적어도 두 도구의 결과가 다를 수 있어요.

## 7. 다른 개념과의 관계

- **[[13-03_가시성_변경자와_모듈|가시성]]**: `internal`이 모듈 안의 이름을 감춘다면, `implementation`은 모듈이 쓰는 라이브러리를 감춰요.
- **[[46-06_Gradle_빌드_성능|빌드 성능]]**: 5절의 "누가 다시 컴파일되나"를 더 깊이 다뤄요.
- **[[46-08_재현_가능한_빌드|재현 가능한 빌드]]**: 뽑힌 버전을 파일로 잠가 두는 방법이에요.
- **[[40-03_코틀린_구성_요소와_JVM_표현|JVM 표현]]**: `NoSuchMethodError`가 왜 다시 컴파일하지 않은 쪽에서 나는지 알 수 있어요.

## 8. 실전 판단 기준과 대안

**버전은 카탈로그에 모아요.** `gradle/libs.versions.toml`이라는 이름으로 두면 Gradle이 알아서 읽어요.

**코드: 버전, 라이브러리, 플러그인을 나눠 적어요.**

```toml title="libs.versions.toml" snippet="_examples/gradle-lab/gradle/libs.versions.toml#catalog"
[versions]
kotlin = "2.5.0"
datetime = "0.9.1"
slf4j = "2.0.20"
coroutines = "1.11.0"

[libraries]
kotlinx-datetime = { module = "org.jetbrains.kotlinx:kotlinx-datetime", version.ref = "datetime" }
slf4j-api = { module = "org.slf4j:slf4j-api", version.ref = "slf4j" }
slf4j-jdk14 = { module = "org.slf4j:slf4j-jdk14", version.ref = "slf4j" }
coroutines-bom = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-bom", version.ref = "coroutines" }
coroutines-core = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core" }

[plugins]
kotlin-jvm = { id = "org.jetbrains.kotlin.jvm", version.ref = "kotlin" }
```

`kotlinx-datetime`이라는 이름은 `libs.kotlinx.datetime`으로 불러요. 붙임표가 점이 돼요.

**여러 조각으로 된 라이브러리는 BOM을 써요.** 코루틴, JUnit, 스프링처럼 조각의 버전이 서로 맞아야 하는 것들이에요. `coroutines-core`에 버전이 없는 까닭은 `app`이 이렇게 쓰기 때문이에요.

```kotlin fragment
implementation(platform(libs.coroutines.bom))   // 버전 목록만 가져온다
implementation(libs.coroutines.core)            // 버전을 적지 않는다
```

![[46-03_catalog-bom.svg]]

| 상황 | 고를 것 |
|---|---|
| 모듈이 둘 이상 | 카탈로그 |
| 조각이 여럿인 라이브러리 | BOM. 버전은 카탈로그에 |
| 딸려 온 라이브러리에 보안 문제가 있음 | `constraints { }`로 그것의 최저 버전을 올려요 |
| 낮은 버전으로 붙들어야 함 | `strictly`. 까닭과 없앨 날을 적어요 |

## 9. 흔한 오해와 실패 사례

**오해 1 — "카탈로그에 1.10.2라고 적었으니 1.10.2가 쓰인다."** 카탈로그는 내가 **요청하는** 버전이에요. 더 높은 요청이 있으면 그쪽이 뽑혀요.

**오해 2 — "`api`로 하면 다 되니 편하다."** 되긴 해요. 대신 남의 라이브러리를 내 약속에 넣은 셈이라, 나중에 바꾸면 나를 쓰는 모듈이 전부 깨져요.

> [!warning] ⚠️ 함정: 조각 하나만 붙들면 짝이 어긋나요
> `strictly("1.10.2")`를 `kotlinx-coroutines-core`에만 걸어 봤더니, 함께 오는 `kotlinx-coroutines-core-jvm`은 1.11.0 그대로였어요. 이런 어긋남이 실행 중의 `NoSuchMethodError`가 돼요. 버전을 내릴 때는 조각이 아니라 **BOM의 버전**을 내려요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: `api`가 길게 이어진 프로젝트는 아래쪽 모듈 하나를 고칠 때 많은 모듈이 다시 컴파일돼요.
- **안전성**: `1.+`나 `latest.release`처럼 움직이는 버전을 쓰지 않아요. 어제와 오늘의 빌드가 달라져요.
- **유지보수**: `kotlin-stdlib`는 적지 않아요. 플러그인이 맞는 버전을 넣어 줘요. 저장소 주소는 `settings.gradle.kts` 한 곳에 적어요.

## 11. 확인 문제

1. 공개 함수가 `Flow<Order>`를 돌려주는 모듈이 있어요. 코루틴은 어느 구성으로 더할까요? `StateFlow`를 `private` 프로퍼티로만 쓴다면요?
2. 데이터베이스 드라이버는 코드에서 이름을 부르지 않아요. 어느 구성이 맞고, 그 덕에 무엇을 막을 수 있을까요?
3. `dependencies` 결과에 `jackson-core:2.17.0 -> 2.19.1`이 보여요. 무슨 일이 있었나요? 누가 2.19.1을 요구했는지 어떻게 찾나요?
4. 5절에서 `planner`를 `api(project(":calendar"))`로 바꾸고 `calendar`의 함수 **안쪽만** 고치면 `app`은 다시 컴파일될까요?

> [!example]- 🧩 정답과 해설
> 1. 앞은 `api`예요. 부르는 쪽이 `Flow`라는 타입을 알아야 해요. 뒤는 `implementation`이에요.
> 2. `runtimeOnly`예요. 드라이버의 클래스를 코드에서 직접 쓰면 컴파일이 안 되니, 나중에 드라이버를 바꾸기 쉬워요.
> 3. 누군가 2.17.0을, 다른 누군가 2.19.1을 요구해서 높은 쪽이 뽑혔어요. `dependencyInsight --dependency jackson-core`로 요구한 곳을 찾아요.
> 4. 아니에요. 밖에서 보이는 모양이 그대로라 `calendar`만 컴파일돼요. 직접 돌려 확인한 결과예요. `api`가 문제가 되는 것은 공개된 모양이 바뀔 때예요.

## 12. 핵심 정리

공개 함수에 보이는 타입은 `api`, 나머지는 `implementation`이에요. `implementation`은 이름을 감춰서 다시 컴파일되는 모듈을 줄이고, 실행할 때는 모두 함께 있어요. 같은 라이브러리의 버전이 여럿이면 가장 높은 것이 뽑히고, 까닭은 `dependencyInsight`로 봐요. 버전은 카탈로그에 모으고, 조각이 여럿인 라이브러리는 BOM으로 맞춰요.

## 이 개념이 쓰이는 코틀린 노트

- [[46-04_Kotlin_Gradle_플러그인(KGP)]] — 플러그인의 버전도 카탈로그에서
- [[46-05_멀티_모듈과_컨벤션_플러그인]] — 모듈을 나누는 기준
- [[46-08_재현_가능한_빌드]] — 버전 잠그기
- [[05-03_빌드와_의존성_기초]] — 의존성의 첫 그림
