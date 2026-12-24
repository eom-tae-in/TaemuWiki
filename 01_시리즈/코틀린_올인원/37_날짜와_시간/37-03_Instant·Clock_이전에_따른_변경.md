---
id: "37-03"
title: Instant·Clock 이전에 따른 변경
part: "[[37-00_날짜와_시간_지도]]"
type: concept
level: 2
scope: platform
platforms: [common]
stability: beta
since: "2.3.0"
prereq:
  - "[[37-02_kotlinx-datetime_기초]]"
related:
  - "[[54-01_소스·바이너리·동작_호환성]]"
  - "[[22-02_표준_어노테이션]]"
  - "[[46-03_Gradle_의존성_관리]]"
aliases: [kotlinx.datetime.Instant, kotlin.time.Instant, Instant 이전, 0.6.x-compat]
examples:
  - _examples/datetime/src/compileErrors/kotlin/dates/OldImports.kt
  - _examples/datetime/src/compileErrors/kotlin/dates/OldNames.kt
  - _examples/datetime/src/compileErrors/kotlin/dates/OldZones.kt
  - _examples/datetime/src/compileErrors/kotlin/dates/TwoStars.kt
sources:
  - repo:kotlinx-datetime
  - repo:kotlinx-datetime-changelog
  - kotlin-api:kotlin.time.Instant
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/stdlib]
---

# 37-03. Instant·Clock 이전에 따른 변경 — 이름은 그대로인데 주소가 바뀌었어요

> **한 줄 요약**: `Instant`와 `Clock`이 `kotlinx-datetime`에서 표준 라이브러리의 `kotlin.time`으로 옮겨 갔어요. 우리 코드는 `import`를 고치면 되고, **남의 라이브러리**가 옛 주소를 쓰는지는 실행해 봐야 알아요.

![[37-03_moved.svg]]

- 2025년 전에 쓰인 예제는 `import`부터 고쳐요.
- 0.9에서는 **시간대를 얻는 법**도 바뀌었어요.
- 컴파일이 돼도 **실행해서** 확인해요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[37-02_kotlinx-datetime_기초|kotlinx-datetime]]의 지금 모습을 배웠어요.
> **이 노트**는 옛 코드와 옛 글을 만났을 때 읽어요. 새로 시작한다면 건너뛰어도 돼요.
> **다음**은 [[37-04_시간_의존_코드_테스트|시간 의존 코드 테스트]]예요.
>
> 이 노트의 목표
> 1. 옛 예제를 보고 무엇이 바뀌었는지 알아봐요.
> 2. 오류와 경고를 순서대로 고칠 수 있어요.
> 3. 옛 라이브러리와 부딪혔을 때 길을 고를 수 있어요.
>
> 읽는 시간 약 12분 · 회독 레벨 2

## 1. 왜 필요할까

검색해서 찾은 코드를 붙여 넣었어요.

**코드: 몇 해 전에는 잘 되던 코드예요.**

```kotlin title="OldImports.kt" snippet="_examples/datetime/src/compileErrors/kotlin/dates/OldImports.kt#imports"
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

class Order(val orderedAt: Instant) // ❌ 컴파일 오류(DEPRECATION_ERROR)

fun order(clock: Clock): Order = Order(clock.now()) // ❌ 컴파일 오류(DEPRECATION_ERROR)
```

코드가 틀린 것이 아니라 **시기가 지난** 거예요. 언제 무엇이 바뀌었는지 알면 금방 고쳐요.

## 2. 직관

단골 가게가 길 건너로 이사했어요. 간판도 주인도 파는 것도 같아요. 옛 주소로 가면 "이사했어요"라는 쪽지가 붙어 있어요.

우리는 주소록만 고치면 돼요. 그런데 옛 주소로 물건을 대던 **거래처**가 있다면 그쪽도 고쳐야 물건이 와요.

> [!tip] 🧩 비유가 깨지는 지점
> 사람은 쪽지를 읽고 새 가게로 가요. 이미 컴파일된 라이브러리는 쪽지를 못 읽어요. 옛 주소에서 클래스를 못 찾으면 그 자리에서 멈춰요(6절).

## 3. 정확한 정의

| 버전 | 바뀐 것 |
|---|---|
| kotlinx-datetime 0.7.0 | `kotlinx.datetime.Instant`와 `Clock`을 뺐어요. `dayOfMonth`는 `day`, `monthNumber`는 `month`가 됐어요 |
| kotlinx-datetime 0.7.1 | 옛 이름으로 적으면 새 타입을 알려 주는 별칭을 뒀어요 |
| Kotlin 2.3.0 | 표준 라이브러리의 `kotlin.time.Instant`와 `Clock`이 안정됐어요 |
| kotlinx-datetime 0.8.0 | `TimeZone` 자체를 직렬화하지 말라고 알려요 |
| kotlinx-datetime 0.9.0 | `TimeZone.of`를 `TimeZoneContext`로 바꾸고, 없는 시각의 규칙을 적게 했어요 |

옮긴 까닭은 순간이 달력보다 넓게 쓰이기 때문이에요. 로그나 파일의 시각을 적으려고 달력 라이브러리를 더할 일은 없어요.

## 4. 가장 작은 예제

고치기는 짧아요.

```kotlin fragment
import kotlin.time.Clock      // 예전: kotlinx.datetime.Clock
import kotlin.time.Instant    // 예전: kotlinx.datetime.Instant
```

함수의 이름과 쓰는 법은 같아요. `Clock.System.now()`도 그대로예요.

## 5. 실행 과정 따라가기

![[37-03_order.svg]]

**첫째, 오류를 고쳐요.** 날짜에서 달과 날을 꺼내는 이름도 바뀌었어요.

**코드: `monthNumber`는 `month.number`로, `dayOfMonth`는 `day`로 바꿔요.**

```kotlin title="OldNames.kt" snippet="_examples/datetime/src/compileErrors/kotlin/dates/OldNames.kt#names"
fun monthOf(day: LocalDate): Int = day.monthNumber // ❌ 컴파일 오류(DEPRECATION_ERROR)
fun dayOf(day: LocalDate): Int = day.dayOfMonth // ❌ 컴파일 오류(DEPRECATION_ERROR)
```

컴파일러의 안내에 바꿀 식이 들어 있어서 IDE의 빠른 수정으로 한꺼번에 고쳐요. [[22-02_표준_어노테이션|`@Deprecated`와 `ReplaceWith`]]가 하는 일이에요.

**둘째, 경고를 고쳐요.** 이쪽은 생각이 필요해요.

**코드: 아직 되지만 두 군데를 물어봐요.**

```kotlin title="OldZones.kt" snippet="_examples/datetime/src/compileErrors/kotlin/dates/OldZones.kt#zones"
val seoul: TimeZone = TimeZone.of("Asia/Seoul") // ⚠️ 컴파일 경고(DEPRECATION)
fun startOf(at: LocalDateTime): Instant = at.toInstant(seoul) // ⚠️ 컴파일 경고(DEPRECATION)
```

- `TimeZone.of("…")`는 `TimeZoneContext.System.get("…")`이 됐어요. 여기저기 바꿔 적기보다 `TimeZoneContext`나 `TimeZone`을 매개변수로 받는 편이 좋다고 권해요.
- `toInstant(zone)`에는 `TransitionHandler`를 더해요. 예전과 똑같이 두려면 `USE_OFFSET_BEFORE`예요.

**셋째, 돌려 봐요.** 테스트가 시간을 다루는 곳을 지나가는지 확인해요.

## 6. 내부에서는

0.9.1에는 옛 이름이 **별칭**으로만 남아 있어요. 컴파일러가 읽는 쪽지이고, 실행할 때 쓸 클래스는 없어요.

그래서 옛 버전으로 컴파일된 라이브러리를 새 버전과 함께 쓰면 컴파일은 되고 실행에서 멈춰요.

**결과: 0.6.2로 만든 라이브러리를 0.9.1과 함께 돌렸어요.**

```text fragment
java.lang.NoClassDefFoundError: kotlinx/datetime/Clock$System
Caused by: java.lang.ClassNotFoundException: kotlinx.datetime.Clock$System
```

Gradle은 한 라이브러리의 버전이 여럿이면 가장 높은 것 하나만 골라요. 우리가 0.9.1을 적는 순간 옛 라이브러리도 0.9.1을 만나요.

## 7. 다른 개념과의 관계

- **[[54-01_소스·바이너리·동작_호환성|호환성]]**: 소스는 `import`만 고치면 되지만, 이미 컴파일된 것끼리는 깨졌어요. 두 가지를 나눠 생각하는 좋은 예예요.
- **[[46-03_Gradle_의존성_관리|의존성 관리]]**: `./gradlew dependencies`로 누가 옛 버전을 데려왔는지 찾아요.
- **[[36-02_kotlinx.serialization_기초|직렬화]]**: `Instant`를 직렬화한다면 `kotlinx.serialization`이 1.9.0보다 낮지 않아야 해요.

## 8. 실전 판단 기준과 대안

![[37-03_class-missing.svg]]

compat 버전은 `0.9.1-0.6.x-compat`처럼 이름 끝에 표시가 붙어요. 옛 클래스가 그대로 들어 있어서 옛 라이브러리가 돌아가요. 6절의 프로그램도 이것으로 바꾸니 멈추지 않았어요.

대신 `Instant`가 두 종류가 돼요. 경계에서 `toStdlibInstant()`와 `toDeprecatedInstant()`로 바꿔 줘야 해요. README는 compat 버전을 0.8.x까지만 약속하니 오래 기대지 않아요.

우리가 **라이브러리를 만드는 쪽**이라면 공개 함수의 타입부터 `kotlin.time`으로 옮겨요. 우리 때문에 다른 사람이 compat 버전에 묶이지 않게요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`Instant`가 표준 라이브러리에 있으니 kotlinx-datetime은 필요 없다."** 순간만 다룬다면 맞아요. `LocalDate`와 시간대는 여전히 `kotlinx-datetime`에 있어요.

> [!warning] ⚠️ 함정: 별표 `import` 두 줄
> 두 패키지에 같은 이름이 있어서 컴파일러가 못 골라요.

**코드: 어느 `Instant`인지 모른대요.**

```kotlin title="TwoStars.kt" snippet="_examples/datetime/src/compileErrors/kotlin/dates/TwoStars.kt#stars"
import kotlin.time.*
import kotlinx.datetime.*

fun midnight(day: LocalDate, zone: TimeZone): Instant = day.atStartOfDayIn(zone) // ❌ 컴파일 오류(OVERLOAD_RESOLUTION_AMBIGUITY)
```

`import kotlin.time.Instant`를 따로 한 줄 적으면 풀려요. 이름을 콕 집은 `import`가 별표보다 앞서요.

## 10. 주의점 — 성능·안전성·유지보수

- **안전성**: 라이브러리 버전을 올리는 일은 기능 추가와 섞지 않아요. 무엇 때문에 깨졌는지 헷갈려요.
- **유지보수**: `timeZone.toString()`을 저장하거나 견주던 코드가 있다면 `timeZone.id`로 바꿔요. 0.9.0부터 `toString()`에 진단용 정보가 더 붙어요.
- **성능**: 달라지는 것은 없어요. 옮긴 타입은 하는 일이 같아요.

## 11. 확인 문제

1. `import kotlinx.datetime.*`만 있는 파일에서 `Clock.System.now()`가 안 돼요. 무엇을 더할까요?
2. 우리 코드는 다 고쳤는데 배포한 뒤 `ClassNotFoundException: kotlinx.datetime.Instant`가 났어요. 어디를 볼까요?
3. `at.toInstant(zone)`의 경고를 `REJECT_TRANSITIONS`로 고쳤어요. 예전과 무엇이 달라질까요?

> [!example]- 🧩 정답과 해설
> 1. `import kotlin.time.Clock` 한 줄이에요. 별표보다 앞서서 새 타입을 골라요.
> 2. 의존하는 라이브러리예요. 의존성 트리에서 옛 `kotlinx-datetime`을 쓰는 것을 찾아 버전을 올려요.
> 3. 서머타임이 바뀌는 시각에 예외가 나요. 예전에는 조용히 옮겨 줬어요. 사용자가 고른 시각이라면 예외보다 `USE_OFFSET_BEFORE`가 맞을 수 있어요.

## 12. 핵심 정리

`Instant`와 `Clock`은 `kotlin.time`으로 이사했고, 달력은 `kotlinx-datetime`에 남았어요. 버전을 올린 다음 오류, 경고, 실행의 순서로 고쳐요. 실행 중에 클래스를 못 찾으면 옛 버전을 쓰는 라이브러리를 찾고, compat 버전은 잠깐만 써요.

## 이 개념이 쓰이는 코틀린 노트

- [[37-04_시간_의존_코드_테스트]] — 옮긴 `Clock`으로 테스트하기
- [[54-01_소스·바이너리·동작_호환성]] — 깨지는 변경의 종류
- [[08-05_스크립트와_REPL]] — 스크립트에서 날짜 라이브러리 쓰기
