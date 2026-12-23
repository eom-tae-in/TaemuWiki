---
id: "16-04"
title: nullable 수신 객체와 제네릭 확장
part: "[[16-00_확장과_수신_객체_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[16-01_확장_함수]]"
  - "[[11-02_nullable_타입]]"
  - "[[15-02_제네릭_클래스와_함수]]"
related:
  - "[[16-06_스코프_함수]]"
  - "[[11-06_제네릭과_nullability]]"
  - "[[13-09_object와_companion_object]]"
aliases: [nullable 수신 객체, nullable receiver, 제네릭 확장 함수, generic extension function, companion 확장, companion object extension]
examples:
  - _examples/core/src/commonMain/kotlin/core/extensions/NullableAndGenericReceivers.kt
  - _examples/core/src/compileErrors/kotlin/core/extensions/ExtensionRules.kt
sources:
  - kotlin-docs:extensions
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/extensions]
---

# 16-04. nullable 수신 객체와 제네릭 확장 — `String?`, `T`, `Companion`에도 붙이기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[16-03_수신_객체와_this_해석|this가 누구인지]] 찾는 규칙을 배웠어요.
> **이 노트**는 점 앞에 올 수 있는 타입을 넓혀요. `null`일 수 있는 타입, 아무 타입 `T`, 그리고 클래스 이름이에요.
> **다음**은 확장 함수를 람다로 만드는 [[16-05_수신_객체_지정_람다|수신 객체 지정 람다]]예요.
>
> 이 노트의 목표
> 1. `String?`에 붙인 확장이 `null`에서도 불리는 까닭을 알아요.
> 2. 타입 매개변수를 쓰는 확장을 만들 수 있어요.
> 3. `클래스이름.함수()`로 부르는 확장을 만들 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 2

## 1. 왜 필요할까

닉네임이 없으면 "손님"이라고 보여 주는 코드가 화면마다 있어요. `if (name == null || name.isBlank()) "손님" else name`이요. `name.orGuest()`처럼 부르고 싶은데 `name`이 `null`일 수 있어요. 점을 찍을 수나 있을까요?

목록의 처음과 끝을 꺼내는 함수도 `List<Int>`용, `List<String>`용을 따로 만들고 싶지 않아요.

## 2. 직관

확장 함수는 객체를 **첫 인자로 받는 함수**라고 했어요. 인자로는 `null`도 넘길 수 있잖아요? 받는 쪽의 타입이 `String?`이면 되고요. 점을 찍은 모양에 속지 않고 "인자를 넘긴다"고 생각하면 이 노트의 규칙이 다 자연스러워요.

## 3. 정확한 정의

```kotlin fragment
fun String?.orGuest(): String          // null도 받는 확장
fun <T> List<T>.ends(): Pair<T, T>?    // 타입 매개변수는 함수 이름 앞, 점 앞에서도 써요
fun Temperature.Companion.ofFahrenheit(value: Int): Temperature
```

> [!quote] 📜 명세 — [공식 문서 · nullable 수신 객체](https://kotlinlang.org/docs/extensions.html#nullable-receivers)
> nullable 타입에 확장을 정의하면 변수의 값이 `null`이어도 부를 수 있어요. 수신 객체가 `null`이면 함수 안의 `this`도 `null`이에요. 제네릭 확장은 타입 매개변수를 함수 이름 앞에 선언해 수신 객체 타입에서 쓸 수 있게 해요. 클래스에 companion object가 있으면 그것에도 확장을 정의할 수 있고, 클래스 이름만으로 불러요.

> [!tip] 🧩 비유가 깨지는 지점
> "첫 인자로 받는 함수"라는 설명은 맨 바깥의 확장에 맞아요. 클래스 안에 만든 멤버 확장은 인자 말고도 **디스패치 수신 객체**가 하나 더 있어요([[16-03_수신_객체와_this_해석|16-03]]).

## 4. 가장 작은 예제

```kotlin title="NullableAndGenericReceivers.kt" snippet="_examples/core/src/commonMain/kotlin/core/extensions/NullableAndGenericReceivers.kt#nullable"
fun String?.orGuest(): String = if (this.isNullOrBlank()) "손님" else this

fun orGuestExamples(): List<String> = listOf("다온".orGuest(), null.orGuest(), "  ".orGuest())
```

`[다온, 손님, 손님]`이에요. `null.orGuest()`가 `NullPointerException` 없이 "손님"을 줘요. `else this`에서 `this`는 `String`으로 좁혀져요. `isNullOrBlank()`가 거짓이면 `null`이 아니라고 컴파일러에 알려 주거든요([[11-04_스마트_캐스트|11-04]]).

## 5. 실행 과정 따라가기

**① `?.`와 `.`은 문이 달라요.**

```kotlin title="NullableAndGenericReceivers.kt" snippet="_examples/core/src/commonMain/kotlin/core/extensions/NullableAndGenericReceivers.kt#two-doors"
fun String?.lengthOrZero(): Int = this?.length ?: 0

fun nullableCallExamples(name: String?): List<Int?> = listOf(name?.length, name?.lengthOrZero(), name.lengthOrZero())
```

`name`이 `null`이면 `[null, null, 0]`이에요.

| 부른 모양 | 일어난 일 |
|---|---|
| `name?.length` | `null`이라 멈춤. 결과 `null` |
| `name?.lengthOrZero()` | `null`이라 **부르지도 않음**. 결과 `null` |
| `name.lengthOrZero()` | 함수에 `null`을 넘김. 함수가 `0`을 돌려줌 |

수신 객체 타입이 `String`이면 `null`일 수 있는 값에 점을 찍을 수 없어요.

```kotlin title="ExtensionRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/extensions/ExtensionRules.kt#receiver-rules"
fun String.initial(): Char = first()

fun initialOf(name: String?): Char = name.initial() // ❌ 컴파일 오류(UNSAFE_CALL)

class Money(val won: Int)

fun Money.Companion.zero(): Int = 0 // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)

fun List<Int>.total(): Int = sum()

val wrong = listOf("가").total() // ❌ 컴파일 오류(UNRESOLVED_REFERENCE_WRONG_RECEIVER)
```

**② 타입 매개변수를 쓰면 타입이 이어져요.**

```kotlin title="NullableAndGenericReceivers.kt" snippet="_examples/core/src/commonMain/kotlin/core/extensions/NullableAndGenericReceivers.kt#generic"
fun <T> List<T>.ends(): Pair<T, T>? = if (isEmpty()) null else first() to last()

fun <T : Comparable<T>> List<T>.isSorted(): Boolean = zipWithNext().all { (left, right) -> left <= right }
```

`listOf(1, 2, 3).ends()`는 `Pair<Int, Int>?`예요. `isSorted`는 비교할 수 있는 원소의 목록에만 붙어요. 상한이 붙는 자리를 좁혀 줘요. 어떤 원소 타입 하나에만 붙일 수도 있어요. 멤버로는 못 하는 일이에요.

```kotlin title="NullableAndGenericReceivers.kt" snippet="_examples/core/src/commonMain/kotlin/core/extensions/NullableAndGenericReceivers.kt#specific"
fun List<Int>.average2(): Int = if (isEmpty()) 0 else sum() / size
```

**③ `T`에 붙이면 받은 타입 그대로 돌려줄 수 있어요.**

```kotlin title="NullableAndGenericReceivers.kt" snippet="_examples/core/src/commonMain/kotlin/core/extensions/NullableAndGenericReceivers.kt#generic-self"
class Draft {
    val lines = mutableListOf<String>()
}

fun <T : Any> T.logged(log: MutableList<String>, name: String): T {
    log += "$name 준비됨"
    return this
}

fun loggedExample(): Pair<List<String>, Int> {
    val log = mutableListOf<String>()
    val draft: Draft = Draft().logged(log, "초안")
    draft.lines += "첫 줄"
    return log to draft.lines.size
}
```

`logged`는 어떤 객체에도 붙고, 결과의 타입이 `Draft`로 남아 바로 `lines`를 쓸 수 있어요. `also`와 `apply`가 바로 이런 모양이에요.

**④ 클래스 이름으로 부르는 확장도 있어요.**

```kotlin title="NullableAndGenericReceivers.kt" snippet="_examples/core/src/commonMain/kotlin/core/extensions/NullableAndGenericReceivers.kt#companion"
class Temperature private constructor(val celsius: Int) {
    companion object {
        fun ofCelsius(value: Int): Temperature = Temperature(value)
    }
}

fun Temperature.Companion.ofFahrenheit(value: Int): Temperature = ofCelsius((value - 32) * 5 / 9)

val warm: Int = Temperature.ofFahrenheit(77).celsius
```

`Temperature.ofFahrenheit(77)`이 25도예요. 단, `Temperature`에 `companion object`가 **있어야** 해요. 없는 클래스에는 붙일 곳이 없어서 `Unresolved reference 'Companion'.` 오류가 나요.

## 6. 내부에서는

표준 라이브러리의 `toString()`도 이 방식이에요. `null`인 변수에 `value.toString()`을 부르면 `"null"`이라는 글자가 나와요. `Any?`에 붙은 확장이 불리기 때문이에요.

후보가 여럿이면 **더 좁은 타입**의 확장이 골라져요. `Any?`와 `String?`에 같은 이름의 확장이 있으면 `String` 변수로는 `String?` 쪽이 불려요. 이때도 보는 것은 선언된 타입이에요.

## 7. 다른 개념과의 관계

- **[[11-03_안전한_호출과_엘비스_연산자|안전한 호출]]**: `null`이면 건너뛰는 것과, `null`을 받아 처리하는 것은 달라요.
- **[[15-02_제네릭_클래스와_함수|상한]]**: `<T : Any>`로 쓰면 `null`일 수 있는 값에는 안 붙어요.
- **[[23-02_companion_블록과_확장]]**: `companion object`가 없는 클래스에도 붙이는 새 문법을 다뤄요.

## 8. 실전 판단 기준과 대안

| 상황 | 선택 |
|---|---|
| `null`에 뜻이 있는 기본값이 있음 | `fun String?.orGuest()` |
| `null`이면 할 일이 없음 | `fun String.…`으로 만들고 부르는 쪽이 `?.` |
| 원소 타입과 상관없는 목록 기능 | `fun <T> List<T>.…` |
| 숫자 목록에만 뜻이 있음 | `fun List<Int>.…` |
| 다른 모듈의 클래스에 만드는 방법 추가 | `fun X.Companion.of…()` |

이름에 `OrNull`, `OrEmpty`, `OrZero`처럼 `null`을 어떻게 다루는지 드러내요. 점만 보고는 `null`이 들어가도 되는지 알 수 없으니까요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`null`에 점을 찍으면 무조건 예외다."** 수신 객체 타입이 nullable인 확장은 `null`에서도 정상으로 불려요.

**오해 2 — "`name?.isNullOrEmpty()`처럼 쓰는 것이 더 안전하다."** `null`일 때 함수가 불리지 않아 결과가 `null`이 돼요. `null`인지 묻는 함수를 `null`일 때 안 부르는 셈이에요.

> [!warning] ⚠️ 함정
> **`T`에 붙인 확장은 어디에나 떠요.** `fun <T> T.save()`를 최상위에 공개하면 숫자에도, `Unit`에도, `null`에도 `save`가 자동 완성돼요. 정말 어떤 타입에도 뜻이 있을 때만 `T`에 붙여요. 저장할 수 있는 것에만 붙이려면 `fun Savable.save()`처럼 인터페이스에 붙여요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 숫자를 제네릭 확장의 `T`로 받으면 객체로 감싸일 수 있어요([[10-05_숫자_타입_자세히_보기|10-05]]).
- **안전성**: nullable 확장이 `null`을 조용히 기본값으로 바꾸면 잘못이 숨어요. 돈이나 수량에는 `orZero` 대신 오류를 드러내요.
- **유지보수**: `null`을 받는 확장이 많아지면 `null`이 끝까지 흘러가요. 들어오는 곳에서 한 번 정리해요.

## 11. 확인 문제

1. `fun <T> List<T>?.sizeOrZero(): Int`를 완성해 보세요.
2. `val text: String? = null`일 때 `text.toString().length`는 얼마일까요?
3. `fun <T> List<T>.second(): T = this[1]`을 `null`을 돌려주는 안전한 함수로 바꿔 보세요.

> [!example]- 🧩 정답과 해설
> 1. `this?.size ?: 0`이에요.
> 2. 4예요. `"null"`이라는 글자의 길이예요. 화면에 `null`이 찍히는 버그가 여기서 와요. `text.orEmpty()`를 써요.
> 3. `fun <T> List<T>.secondOrNull(): T? = getOrNull(1)`이에요. 이름도 함께 바꿨어요.

## 12. 핵심 정리

확장 함수는 객체를 인자로 받는 함수라서, 점 앞의 타입을 넓힐 수 있어요. `String?`에 붙이면 `null`에서도 불리고 `this`가 `null`이 돼요. `?.`로 부르면 `null`일 때 아예 불리지 않아요. 타입 매개변수를 함수 이름 앞에 적어 `List<T>`나 `T`에 붙이고, 상한으로 붙는 자리를 좁혀요. `companion object`가 있는 클래스에는 클래스 이름으로 부르는 확장도 만들 수 있어요.

## 이 개념이 쓰이는 코틀린 노트

- [[16-06_스코프_함수]] — `T`에 붙은 확장의 대표
- [[18-04_컬렉션_변환_연산]] — 제네릭 확장으로 만든 연산들
- [[23-02_companion_블록과_확장]] — companion 확장의 새 문법
