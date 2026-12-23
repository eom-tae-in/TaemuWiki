---
id: "11-06"
title: 제네릭과 nullability
part: "[[11-00_null_안전성_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[11-02_nullable_타입]]"
  - "[[11-03_안전한_호출과_엘비스_연산자]]"
related:
  - "[[15-02_제네릭_클래스와_함수]]"
  - "[[18-08_맵과_집합]]"
  - "[[18-05_컬렉션_필터링]]"
  - "[[11-07_플랫폼_타입_미리보기]]"
aliases: [제네릭 nullability, "T & Any", 확실히 non-null인 타입, definitely non-nullable type, filterNotNull, mapNotNull, listOfNotNull, "T : Any"]
examples:
  - _examples/core/src/commonMain/kotlin/core/nullsafety/NullabilityAndGenerics.kt
  - _examples/core/src/compileErrors/kotlin/core/nullsafety/GenericNullRules.kt
sources:
  - kotlin-docs:generics
  - kotlin-docs:null-safety
  - kotlin-docs:map-operations
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/null-safety]
---

# 11-06. 제네릭과 nullability — `T`에도 null이 들어온다

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 물음표가 없으면 null이 없다고 배웠어요. 그런데 `<T>`의 `T`에는 물음표가 없어도 null이 들어올 수 있어요.
> **이 노트**는 그 예외를 설명하고, 목록과 맵 속의 null을 다루는 방법을 정리해요. 제네릭 자체는 [[15-01_제네릭이_필요한_이유|제네릭이 필요한 이유]]부터 배우니, 여기서는 "`T`는 부를 때 정해지는 타입의 자리"라고만 알면 충분해요.
> **다음**은 [[11-07_플랫폼_타입_미리보기|플랫폼 타입 미리보기]]예요.
>
> 이 노트의 목표
> 1. `<T>`와 `<T : Any>`의 차이를 null로 설명할 수 있어요.
> 2. "값이 null"과 "값이 없음"이 섞이는 자리를 알아볼 수 있어요.
> 3. `filterNotNull`, `mapNotNull`, `orEmpty`를 골라 쓸 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 2

## 1. 왜 필요할까

"목록의 첫 원소를 주고, 비었으면 null을 주는" 함수를 만들었어요. 설문 응답 목록 `[null, 5]`에 불렀더니 null이 나왔어요. 목록이 **비었다는** 뜻일까요, 첫 사람이 **답하지 않았다는** 뜻일까요? null 하나에 두 뜻이 겹쳤어요. 이런 일은 아무 타입이나 담는 도구를 만들 때 생겨요.

## 2. 직관

`T`는 **크기를 아직 안 적은 상자**예요. 상자를 만드는 공장은 안에 무엇이 들어올지 몰라요. "빈 봉투(null)가 들어올 수도 있다"고 생각하고 만들어야 해요.

공장이 "빈 봉투는 받지 않아요"라고 써 붙이면 그때부터는 안심할 수 있어요. 그 안내문이 `T : Any`예요.

## 3. 정확한 정의

| 적는 법 | 뜻 | `T`에 `String?`를 넣으면 |
|---|---|---|
| `<T>` | 상한이 `Any?`. null이 될 수 있는 타입도 돼요 | 돼요 |
| `<T : Any>` | 상한이 `Any`. null이 될 수 있는 타입은 안 돼요 | 컴파일 오류 |
| `T?` | `T`의 값 또는 null | |
| `T & Any` | `T`에서 null을 뺀 타입 | |

- **상한(upper bound)**: `T` 자리에 올 수 있는 타입의 가장 위예요. 적지 않으면 `Any?`예요.
- **`T & Any`**: "확실히 non-null인 타입(definitely non-nullable type)"이라고 불러요. `T`가 `String?`이면 `String`이에요.

> [!quote] 📜 명세 — [공식 문서 · 제네릭](https://kotlinlang.org/docs/generics.html)
> 상한을 적지 않으면 기본 상한은 `Any?`예요. 제네릭 타입 `T`를 확실히 non-null로 선언하려면 `T & Any`라고 써요. 이때 `T`의 상한은 null이 될 수 있어야 해요. 코틀린끼리만 쓸 때는 타입 추론이 처리해 주어 직접 적을 일이 드물어요.

> [!tip] 🧩 비유가 깨지는 지점
> 빈 봉투가 든 상자와 빈 상자는 달라요. 그런데 `T?`에서는 둘이 **같은 null**이에요. `T`가 `String?`이면 `T?`는 `String??`가 아니라 그냥 `String?`예요. 물음표는 겹쳐지지 않아요. 1절의 혼란이 여기서 나와요.

## 4. 가장 작은 예제

```kotlin title="NullabilityAndGenerics.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/NullabilityAndGenerics.kt#t-may-be-null"
fun <T> firstOr(values: List<T>, fallback: T): T =
    if (values.isEmpty()) fallback else values[0]

fun tMayBeNull(): List<Any?> {
    val sure: String = firstOr(listOf("가"), "없음")          // T는 String
    val maybe: String? = firstOr(listOf(null, "나"), "없음")  // T는 String?
    return listOf(sure, maybe)
}
```

같은 함수인데 첫째 호출에서는 `T`가 `String`, 둘째 호출에서는 `String?`가 됐어요. 돌려주는 타입이 받은 것을 따라가니, **함수를 두 벌 만들지 않아도** 돼요. 대신 함수의 본문에서는 `T`가 null일 수 있다고 생각해야 해요.

```kotlin title="GenericNullRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/nullsafety/GenericNullRules.kt#generic-null-rules"
fun <T> asAny(value: T): Any = value // ❌ 컴파일 오류(RETURN_TYPE_MISMATCH)

fun <T : Any> firstOrNone(values: List<T>): T? = values.firstOrNull()

fun callWithNulls(answers: List<Int?>): Int? =
    firstOrNone(answers) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
```

첫 오류의 메시지는 `Return type mismatch: expected 'Any', actual 'T (of fun <T> asAny)'.`예요. `T`는 null일 수 있으니 `Any` 자리에 넣을 수 없어요. 둘째는 `<T : Any>`라고 적은 함수에 `List<Int?>`를 넘긴 경우예요.

## 5. 실행 과정 따라가기

**① 뜻이 겹치지 않게 상한을 적어요.**

```kotlin title="NullabilityAndGenerics.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/NullabilityAndGenerics.kt#upper-bound"
fun <T : Any> firstOrNone(values: List<T>): T? =         // T에는 null이 못 들어온다
    if (values.isEmpty()) null else values[0]            // 그래서 null은 "비었다"는 뜻 하나뿐이다
```

원소에 null이 없으니, 돌아온 null의 뜻은 "비었다" 하나예요.

**② 표준 함수의 결과가 겹칠 때를 봐요.**

```kotlin title="NullabilityAndGenerics.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/NullabilityAndGenerics.kt#ambiguous-first"
fun ambiguousFirst(): List<Any?> {
    val answers = listOf(null, 5)
    val empty = emptyList<Int?>()
    return listOf(answers.firstOrNull(), empty.firstOrNull(), answers.isEmpty(), empty.isEmpty())
}
```

| | `firstOrNull()` | `isEmpty()` |
|---|---|---|
| `[null, 5]` | `null` | `false` |
| `[]` | `null` | `true` |

`firstOrNull()`만 보면 같아요. 구별해야 하면 `isEmpty()`를 먼저 물어요.

**③ 맵은 더 자주 겹쳐요.** `map[키]`는 키가 없을 때 null을 주는데, 값도 null일 수 있으면 이렇게 돼요.

```kotlin title="NullabilityAndGenerics.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/NullabilityAndGenerics.kt#ambiguous-map"
fun ambiguousMap(): List<Any?> {
    val nicknames: Map<String, String?> = mapOf("다온" to null, "하람" to "람")
    return listOf(
        nicknames["다온"],                    // 키는 있고 값이 null
        nicknames["지우"],                    // 키가 없음
        "다온" in nicknames,
        "지우" in nicknames,
    )
}
```

결과는 `[null, null, true, false]`예요. 앞의 둘은 구별되지 않고, `in`으로 물어야 달라요. 가장 좋은 방법은 `Map<String, String?>`를 만들지 않는 거예요. 별명이 없는 사람은 맵에 **넣지 않으면** 돼요.

## 6. 내부에서는

**`T & Any`는 "null을 치운 결과"를 말할 때 필요해요.**

```kotlin title="NullabilityAndGenerics.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/NullabilityAndGenerics.kt#definitely-non-null"
fun <T> orElse(value: T, fallback: T & Any): T & Any = value ?: fallback

fun definitelyNonNull(): Int {
    val memo: String? = null
    return orElse(memo, "메모 없음").length                // 결과가 String이라 바로 쓴다
}
```

`orElse(memo, "메모 없음")`에서 `T`는 `String?`예요. 반환 타입이 `T`였다면 결과가 `String?`라서 `.length`를 바로 쓸 수 없어요. `T & Any`는 `String`이라 바로 써요. 함수 이름은 달라도 `?:` 연산자가 하는 일이 바로 이거예요.

직접 적을 일은 드물어요. 공식 문서가 드는 대표적인 예는 null을 받지 않는다고 표시된 자바의 제네릭 메서드를 코틀린에서 오버라이드할 때예요.

**실행 중에는 구별되지 않아요.** JVM에서 `List<String>`과 `List<String?>`는 실행 중에 같은 `List`예요. 그래서 확인되지 않은 캐스트나 자바 코드를 지나면 `List<String>` 안에 null이 숨어 있을 수 있어요. [[11-07_플랫폼_타입_미리보기|다음 노트]]에서 실제로 봐요.

## 7. 다른 개념과의 관계

- **[[15-02_제네릭_클래스와_함수|제네릭 클래스와 함수]]**: 타입 매개변수와 상한의 전체 설명이에요.
- **[[18-08_맵과_집합|맵과 집합]]**: `getOrElse`, `getValue`, `getOrPut`처럼 없음을 다루는 함수들이에요.
- **[[18-05_컬렉션_필터링|컬렉션 필터링]]**: 조건으로 걸러 내는 함수들이에요.

## 8. 실전 판단 기준과 대안

목록 속의 null을 다루는 도구예요.

```kotlin title="NullabilityAndGenerics.kt" snippet="_examples/core/src/commonMain/kotlin/core/nullsafety/NullabilityAndGenerics.kt#collections"
fun collections(): List<Any> {
    val answers: List<Int?> = listOf(3, null, 5)
    val none: List<Int>? = null
    return listOf(
        answers.filterNotNull().sum(),
        listOf("1", "둘", "3").mapNotNull { it.toIntOrNull() },
        listOfNotNull("제목", null, "본문"),
        none.orEmpty().size,
    )
}
```

| 하고 싶은 일 | 함수 | 결과 타입 |
|---|---|---|
| null인 원소 버리기 | `filterNotNull()` | `List<Int?>` → `List<Int>` |
| 바꾸면서 실패한 것 버리기 | `mapNotNull { }` | `List<String>` → `List<Int>` |
| 있는 것만 모아 목록 만들기 | `listOfNotNull(a, b, c)` | `List<T>` |
| 목록이 없으면 빈 목록으로 | `orEmpty()` | `List<Int>?` → `List<Int>` |

버리기 전에 **버려도 되는지** 물어요. 파일의 100줄 중 3줄을 못 읽었다면 `mapNotNull`은 97개를 조용히 돌려줘요. 사용자는 3줄이 사라진 것을 몰라요. 버린 개수를 알려야 한다면 성공과 실패를 나눠 담아요.

제네릭 함수를 직접 만들 때의 기준은 간단해요. null을 결과의 신호로 쓰거나 원소에 null이 있으면 말이 안 되면 `<T : Any>`, 아무것이나 담아 전하기만 하면 `<T>`예요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`T`에 물음표가 없으니 null이 아니다."** `<T>`의 기본 상한은 `Any?`예요. 물음표 없는 `String`과 물음표 없는 `T`는 달라요.

**오해 2 — "`filter { it != null }`이면 충분하다."** 원소는 걸러지지만 **타입은 `List<Int?>`로 남아요.** `filter`는 조건이 무엇을 뜻하는지 모르기 때문이에요. `filterNotNull()`은 결과 타입도 `List<Int>`로 바꿔 줘요.

> [!warning] ⚠️ 함정
> **null을 "없음"의 신호로 쓰는 캐시는 null 결과를 기억하지 못해요.** `cache[id] ?: load(id).also { cache[id] = it }`에서 `load`가 "그런 사람 없음"으로 null을 주면, 다음에도 `cache[id]`가 null이라 **매번 다시 찾아요.** 없는 ID를 계속 조회하는 요청에 느려져요. 표준 함수 `getOrPut`도 값이 null이면 없는 것으로 보고 다시 만들어요. "없음"도 기억해야 하면 값의 타입을 `sealed` 결과로 만들거나 키가 있는지를 따로 물어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: `filterNotNull()`은 새 목록을 만들어요. 한 번 도는 동안 끝낼 수 있으면 `mapNotNull` 하나로 합쳐요.
- **안전성**: `List<Int?>`에서 합계나 평균을 낼 때는 null을 빼는 것과 0으로 치는 것이 다른 답이에요. 어느 쪽인지 코드에 드러나게 써요.
- **유지보수**: 라이브러리 함수의 `<T>`를 나중에 `<T : Any>`로 좁히면 `T?`로 쓰던 코드가 깨져요. 처음에 정해요.

## 11. 확인 문제

1. `fun <T> second(values: List<T>): T? = values.getOrNull(1)`의 결과가 null이면 무엇을 알 수 있을까요?
2. `listOf("3", "x", "5").map { it.toIntOrNull() }`과 `mapNotNull`로 바꾼 것의 타입을 각각 말해 보세요.
3. `<T : Any>`인 함수에서 `T & Any`라고 적으면 어떤 뜻이 더해질까요?

> [!example]- 🧩 정답과 해설
> 1. 둘 중 하나예요. 원소가 두 개보다 적거나, 둘째 원소가 null이에요. `<T : Any>`로 바꾸면 앞의 뜻만 남아요.
> 2. `List<Int?>`(`[3, null, 5]`)와 `List<Int>`(`[3, 5]`)예요. 개수가 달라지니 원래 자리(번호)가 필요하면 `map`을 써요.
> 3. 더해지는 뜻이 없어요. `T`가 이미 null을 받지 않으니 `T & Any`는 `T`와 같아요. 상한이 null이 될 수 있을 때만 쓸모가 있어요.

## 12. 핵심 정리

상한을 적지 않은 `T`에는 null이 될 수 있는 타입도 들어올 수 있고, `<T : Any>`라고 적으면 막혀요. 물음표는 겹쳐지지 않아서, 원소가 null일 수 있는 목록이나 맵에서는 "값이 null"과 "없음"이 같은 null로 보여요. 구별해야 하면 `isEmpty()`나 `in`으로 묻고, 되도록 컬렉션에 null을 담지 않아요. `filterNotNull`과 `mapNotNull`은 null을 버리면서 타입도 바꿔 주는데, 버린 사실을 알려야 하는지는 따로 생각해요.

## 이 개념이 쓰이는 코틀린 노트

- [[15-02_제네릭_클래스와_함수]] — 타입 매개변수와 상한
- [[18-08_맵과_집합]] — 키가 없는 것과 값이 null인 것
- [[11-07_플랫폼_타입_미리보기]] — 목록 속에 숨은 null
