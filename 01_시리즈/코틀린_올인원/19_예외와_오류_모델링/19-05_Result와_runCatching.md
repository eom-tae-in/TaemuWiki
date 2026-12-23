---
id: "19-05"
title: Result와 runCatching
part: "[[19-00_예외와_오류_모델링_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[19-01_예외_처리_기초]]"
  - "[[12-08_고차_함수]]"
related:
  - "[[13-11_value_class]]"
  - "[[62-06_runCatching이_취소를_삼키는_문제]]"
aliases: [Result, runCatching, mapCatching, getOrElse, recover]
examples:
  - _examples/core/src/commonMain/kotlin/core/failures/Results.kt
sources:
  - kotlin-api:kotlin.Result
  - kotlin-api:kotlin.runCatching
  - keep:result
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/errors]
---

# 19-05. Result와 runCatching — 실패를 상자에 담기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 예외는 던져지면 위로 날아갔어요. [[19-04_자원_관리와_use|`use`]]도 닫아 줄 뿐 막지 않았어요.
> **이 노트**는 성공한 값이나 던져진 예외를 상자 하나에 담는 `Result`와, 그 상자를 만드는 `runCatching`이에요.
> **다음**은 예외, `null`, `Result`, sealed 가운데 무엇을 쓸지 정하는 [[19-06_오류_모델링_선택_기준|선택 기준]]이에요.
>
> 이 노트의 목표
> 1. `runCatching`으로 만들고 `getOrElse`, `fold`로 꺼낼 수 있어요.
> 2. `map`과 `mapCatching`의 차이를 말할 수 있어요.
> 3. `runCatching`이 너무 많이 잡는다는 것을 알고 조심할 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 2

## 1. 왜 필요할까

주소 열 개에서 가격을 받아 와요. 셋째가 실패했다고 나머지를 멈추고 싶지 않아요. 열 번을 다 해 보고, 된 것과 안 된 것을 **나중에** 나눠 보고 싶어요. 예외는 곧바로 날아가 버리니, 어딘가에 붙들어 둘 상자가 필요해요.

## 2. 직관

택배 상자를 떠올려요. 상자 안에는 물건이 들었거나, "배송 실패: 주소 없음"이라는 쪽지가 들었어요. 상자는 쌓아 두고, 옮기고, 나중에 열 수 있어요. 열기 전에는 어느 쪽인지 몰라도 돼요.

## 3. 정확한 정의

- **`Result<T>`**: 성공한 `T` 값, 또는 실패의 `Throwable` 하나를 담아요.
- **`runCatching { … }`**: 블록을 실행해 값이면 성공, 예외면 실패로 담아요.

| 꺼내기 | 실패면 |
|---|---|
| `getOrNull()` | `null` |
| `getOrDefault(값)`, `getOrElse { e -> 값 }` | 대신할 값 |
| `getOrThrow()` | 담아 둔 예외를 다시 던져요 |
| `exceptionOrNull()` | 담아 둔 예외 |
| `fold(onSuccess, onFailure)` | 두 갈래 가운데 하나를 실행해요 |

> [!quote] 📜 명세 — [표준 라이브러리 · runCatching](https://kotlinlang.org/api/core/kotlin-stdlib/kotlin/run-catching.html)
> 주어진 블록을 불러, 성공하면 그 결과를 담아 돌려주고, 블록을 실행하다 던져진 **어떤 `Throwable`이든** 잡아 실패로 담아 돌려줘요.

> [!tip] 🧩 비유가 깨지는 지점
> 택배는 배송 실패만 쪽지로 남기지만, `runCatching`은 **건물이 무너진 것까지** 쪽지로 적어요. 메모리 부족, 아직 안 만든 `TODO()`, 코루틴의 취소까지요. 9절이 이 노트에서 가장 중요해요.

## 4. 가장 작은 예제

```kotlin title="Results.kt" snippet="_examples/core/src/commonMain/kotlin/core/failures/Results.kt#smallest"
fun readPort(text: String): Result<Int> = runCatching { text.trim().toInt() }

fun portOrDefault(text: String): Int = readPort(text).getOrElse { 8080 }
```

`readPort(" 80 ")`은 `Success(80)`이에요. `portOrDefault("팔공")`은 8080이에요. 두 갈래를 다 다루려면 `fold`가 어울려요.

```kotlin title="Results.kt" snippet="_examples/core/src/commonMain/kotlin/core/failures/Results.kt#take-out"
fun explainPort(text: String): String = readPort(text).fold(
    onSuccess = { port -> "포트 $port" },
    onFailure = { error -> "못 읽었어요 (${error::class.simpleName})" },
)
```

## 5. 실행 과정 따라가기

상자를 열지 않고 안의 값을 바꿀 수 있어요. 총액을 사람 수로 나눠요.

```kotlin title="Results.kt" snippet="_examples/core/src/commonMain/kotlin/core/failures/Results.kt#chain"
fun shareEach(totalText: String, people: Int): Result<Int> = runCatching { totalText.toInt() }
    .mapCatching { total ->
        require(people > 0) { "사람이 없어요" }
        total / people
    }
```

| 부르기 | `toInt()` | `mapCatching` | 결과 |
|---|---|---|---|
| `("10000", 2)` | 10000 | 5000 | `Success(5000)` |
| `("만원", 2)` | 실패 | **건너뜀** | `Failure(NumberFormatException)` |
| `("10000", 0)` | 10000 | `require`가 던짐 | `Failure(사람이 없어요)` |

실패는 뒤의 단계를 건너뛰어 끝까지 가요. 되살리고 싶으면 `recover`나 `recoverCatching`이에요.

```kotlin title="Results.kt" snippet="_examples/core/src/commonMain/kotlin/core/failures/Results.kt#recover"
fun priceOf(text: String): Result<Int> = runCatching { text.toInt() }
    .recoverCatching { text.removeSuffix("원").toInt() }
```

`"1500원"`은 첫 시도에 실패하고, 둘째에서 1500이 돼요.

**`map`은 잡지 않아요.** 이름에 `Catching`이 없으면 람다의 예외가 그대로 밖으로 나가요.

```kotlin title="Results.kt" snippet="_examples/core/src/commonMain/kotlin/core/failures/Results.kt#map-throws"
fun mapDoesNotCatch(): String = try {
    runCatching { 5 }.map { error("map 안의 실패") }
    "Result로 감쌌어요"
} catch (e: IllegalStateException) {
    "밖으로 나왔어요"
}
```

결과는 `밖으로 나왔어요`예요.

## 6. 내부에서는

`Result`는 [[13-11_value_class|값 클래스]]예요. 성공일 때는 대개 상자를 따로 만들지 않고 값 자체를 들고 다녀요. 실패일 때만 예외를 감싼 작은 객체를 써요.

값 클래스라서 sealed 클래스가 **아니에요.** `when (result) { is Success -> … }`처럼 나눌 수 없고, `isSuccess`를 확인해도 타입이 좁혀지지 않아요. `fold`나 `getOrElse`를 쓰는 까닭이에요.

`runCatching`은 [[17-02_inline_함수|`inline`]]이고, 속은 `try { Result.success(block()) } catch (e: Throwable) { Result.failure(e) }`와 같아요.

## 7. 다른 개념과의 관계

- **코루틴**: `Result`는 코루틴이 "값이나 예외로 다시 시작해"를 전하려고 들어온 타입이에요.
- **[[11-02_nullable_타입|nullable]]**: 실패의 까닭이 필요 없으면 `null`이 더 가벼워요.
- **[[13-08_sealed_클래스와_닫힌_계층|sealed 결과]]**: 실패의 종류마다 다르게 처리하려면 sealed예요. `Result`의 실패는 `Throwable`이라 무엇이 올지 타입에 안 나타나요.

## 8. 실전 판단 기준과 대안

`Result`를 만든 사람들의 설계 문서는 쓰임을 이렇게 나눠요.

| 상황 | 선택 |
|---|---|
| 여러 일을 하고 실패를 **나중에** 모아 처리해요 | `Result` |
| 남이 준 블록을 대신 실행하고 결과를 전해요 | `Result` |
| "못 찾음" 하나뿐이에요 | `T?` |
| "없음", "모자람", "형식 틀림"을 다르게 다뤄요 | sealed 결과 |

그래서 `fun findUser(name: String): Result<User>`는 권하지 않아요. 없으면 `null`이면 되니까요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정
> **`runCatching`은 잡으면 안 되는 것까지 잡아요.** 코루틴은 멈추라는 신호를 `CancellationException`으로 보내요. `suspend` 함수에서 `runCatching`을 쓰면 그 신호를 "실패 하나"로 바꿔 버리고 계속 일해요. 취소가 안 듣는 프로그램이 돼요. [[62-06_runCatching이_취소를_삼키는_문제|62-06]]에서 고치는 법을 자세히 봐요.

```kotlin title="Results.kt" snippet="_examples/core/src/commonMain/kotlin/core/failures/Results.kt#too-wide"
fun swallowsCancellation(): String = runCatching<String> { throw CancellationException("그만해 주세요") }
    .getOrElse { "계속할게요 (${it::class.simpleName})" }

fun swallowsUnfinished(): Boolean = runCatching { TODO() }.isFailure
```

`swallowsCancellation()`은 `계속할게요 (CancellationException)`를 돌려줘요. 아직 안 만든 `TODO()`도 조용히 실패로 바뀌어요.

필요하면 좁게 잡는 함수를 만들어요. 취소는 다시 던지고, `Error`는 잡지 않아요.

```kotlin title="Results.kt" snippet="_examples/core/src/commonMain/kotlin/core/failures/Results.kt#narrow"
inline fun <T> resultOf(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}
```

**오해 — "`runCatching`이 `try-catch`의 현대식 표현이다."** 예외 하나를 그 자리에서 처리할 뿐이면 `try-catch`가 더 정확해요. 어떤 타입을 잡는지 눈에 보여요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 성공할 때는 거의 공짜예요. 실패할 때는 예외를 만드는 비용이 그대로 들어요.
- **안전성**: 만든 `Result`를 버리지 않아요. `runCatching { save() }` 한 줄은 실패를 **삼키는** 코드예요. 적어도 `onFailure { }`로 기록해요.
- **유지보수**: 공개 함수의 반환 타입으로는 아껴 써요. 받는 쪽은 어떤 예외가 들었는지 문서를 봐야 알아요.

## 11. 확인 문제

1. `runCatching { "7".toInt() }.map { it / 0 }`은 JVM에서 무엇이 될까요?
2. `listOf("1", "둘", "3")`에서 된 것만 더하고, 안 된 것의 개수도 알고 싶어요. `Result`로 써 보세요.
3. `suspend` 함수 안의 `runCatching { fetch() }.getOrNull()`이 위험한 까닭은요?

> [!example]- 🧩 정답과 해설
> 1. `ArithmeticException`이 **밖으로 던져져요.** `map`은 잡지 않아요. `mapCatching`이면 실패로 담겨요.
> 2. `val results = cells.map { runCatching { it.toInt() } }`, `results.sumOf { it.getOrDefault(0) }`, `results.count { it.isFailure }`예요. 4와 1이 나와요.
> 3. 취소 신호까지 `null`로 바뀌어요. 멈추라고 했는데 다음 줄로 가요.

## 12. 핵심 정리

`Result`는 성공한 값이나 예외를 담는 상자이고, `runCatching`이 만들어 줘요. `getOrElse`와 `fold`로 꺼내고, `mapCatching`으로 이어요. `map`과 `recover`의 람다에서 던진 예외는 담기지 않아요. `runCatching`은 `Error`와 코루틴의 취소까지 잡으니, `suspend` 함수에서는 그대로 쓰지 않아요. 실패를 모아 나중에 볼 때 쓰고, 도메인의 실패는 `null`이나 sealed로 나타내요.

## 이 개념이 쓰이는 코틀린 노트

- [[19-06_오류_모델링_선택_기준]] — 네 가지 방법을 한 표로
- [[25-01_중단_함수(suspend)]] — 취소가 예외로 전해지는 세계
