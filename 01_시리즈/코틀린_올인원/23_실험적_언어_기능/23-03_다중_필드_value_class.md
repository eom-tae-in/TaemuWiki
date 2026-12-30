---
id: "23-03"
title: 다중 필드 value class
part: "[[23-00_실험적_언어_기능_지도]]"
type: concept
level: 3
scope: language
platforms: [common]
stability: experimental
since: "2.5.0"
prereq:
  - "[[13-11_value_class]]"
  - "[[13-06_data_class]]"
related:
  - "[[13-08_sealed_클래스와_닫힌_계층]]"
  - "[[23-04_이름_기반_구조_분해]]"
  - "[[40-05_자바에서_코틀린_호출하기]]"
aliases: [다중 필드 value class, 전체 value class, full value class, value object, 값 객체 선언, Valhalla, inline value class]
examples:
  - _examples/previews/src/main/kotlin/preview/FullValueClasses.kt
  - _examples/previews/src/compileErrors/kotlin/preview/FullValueClassRules.kt
sources:
  - keep:full-value-classes
  - keep:inline-value-classes
  - keep:valhalla-value-classes
  - kotlin-docs:whatsnew25
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/previews]
---

# 23-03. 다중 필드 value class — 값이 여럿이어도 '값'으로

> **한 줄 요약**: 2.5.0의 실험 기능을 켜면 `value class`에 프로퍼티를 여럿 둘 수 있어요. 이런 클래스는 **누구인지가 아니라 무슨 값인지**로만 구별돼요.

![[23-03_kinds.svg]]

- `data class`에서 "같은 객체인가?"라는 물음을 뺀 모양이에요.
- 지금은 **보통 객체로** 만들어져요. 아직 더 빠르지 않아요.
- `@JvmInline`이 있느냐 없느냐로 뜻이 갈려요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[13-11_value_class|value class]]는 값을 하나만 담는다고 배웠어요.
> **이 노트**는 그 제한을 푸는 실험 기능과, 그 때문에 표기가 어떻게 바뀌는지를 봐요.
> **다음**은 여기서 만든 값을 꺼낼 때도 쓰는 [[23-04_이름_기반_구조_분해|이름 기반 구조 분해]]예요.
>
> 이 노트의 목표
> 1. 전체 value class와 data class의 차이를 네 가지 말할 수 있어요.
> 2. value object와 추상 value class를 읽을 수 있어요.
> 3. `value class` 앞에 무엇이 붙었는지로 종류를 가릴 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 3

## 1. 왜 필요할까

3000원 두 개가 있어요. `Money(3000, "원")`을 두 번 만들었을 때 이 둘은 다른 돈일까요? 돈으로서는 같아요. "이 3000원"과 "저 3000원"을 가려야 할 일이 없어요.

그런데 `data class`로 만들면 `==`은 참이고 `===`은 거짓이에요. 누군가 실수로 `===`을 쓰거나, 이 객체로 잠금(`synchronized`)을 걸면 **우연히 같은 객체였는지**에 따라 결과가 달라져요. 뜻 없는 차이가 코드에 새어 나와요.

## 2. 직관

지폐에는 일련번호가 있어서 하나하나 구별돼요. 통장에 적힌 "3,000원"은 달라요. 어제 적힌 3,000원과 오늘 적힌 3,000원을 가를 번호가 없어요. 숫자와 통화가 같으면 같은 값이에요.

`data class`는 일련번호가 있는 지폐예요. 전체 value class는 통장에 적힌 금액이에요.

> [!tip] 🧩 비유가 깨지는 지점
> 통장의 숫자는 종이도 필요 없어요. 하지만 2.5.0에서는 **속으로는 지폐처럼** 객체를 만들어요. 번호를 못 보게 했을 뿐이에요.

## 3. 정확한 정의

**전체 value class**(full value class)는 `value class`에 `@JvmInline` 없이, 하나 이상의 `val` 프로퍼티를 주 생성자에 적은 클래스예요. 제안서에서는 다중 필드 value class(multi-field value class)라고도 불러요.

![[23-03_compare.svg]]

프로퍼티가 없으면 `value object`로 적어요. `sealed`나 `abstract`를 붙여 상위 타입을 만들 수도 있어요.

> [!warning] 🧪 실험적 · Kotlin 2.5.0 — [Kotlin 2.5.0의 새 기능](https://kotlinlang.org/docs/whatsnew25.html)
> 컴파일러 옵션 `-Xfull-value-classes`를 켜야 해요. 켜면 `@JvmInline`이 없는 `value class Seat(val number: Int)`처럼 **값이 하나인 것도** 전체 value class가 돼요.

## 4. 가장 작은 예제

**코드: 금액과 통화가 함께 값이에요.**

```kotlin title="FullValueClasses.kt" snippet="_examples/previews/src/main/kotlin/preview/FullValueClasses.kt#money"
value class Money(val amount: Long, val currency: String) {
    init { require(amount >= 0) { "금액은 0 이상이에요: $amount" } }

    operator fun plus(other: Money): Money {
        require(currency == other.currency) { "통화가 달라요" }
        return Money(amount + other.amount, currency)
    }
}
```

- `Money(3000, "원") == Money(3000, "원")`은 참이에요.
- 둘을 `Set`에 넣으면 하나만 남아요.
- `toString()`은 `Money(amount=3500, currency=원)`처럼 나와요.
- `init`으로 규칙을 지키게 할 수 있어요. `Money(-1, "원")`은 만들어지지 않아요.

## 5. 실행 과정 따라가기

갈래가 있는 값을 만들어요.

**코드: 내는 값과, 값이 없는 "무료"예요.**

```kotlin title="FullValueClasses.kt" snippet="_examples/previews/src/main/kotlin/preview/FullValueClasses.kt#hierarchy"
sealed interface Fee

value class Paid(val money: Money) : Fee

value object Free : Fee

fun text(fee: Fee): String = when (fee) {
    is Paid -> "${fee.money.amount}${fee.money.currency}"
    Free -> "무료"
}
```

`Free`는 담을 것이 없는 값이라 `value object`예요. `data object`와 닮았지만 `===`로 비교할 수 없어요.

공통 규칙은 추상 value class에 모아요.

**코드: 시작이 끝보다 늦으면 만들지 않아요.**

```kotlin title="FullValueClasses.kt" snippet="_examples/previews/src/main/kotlin/preview/FullValueClasses.kt#abstract"
sealed value class Period<T : Comparable<T>> protected constructor(start: T, end: T) {
    init { require(start <= end) { "시작이 끝보다 늦어요: $start > $end" } }
}

value class Hours(val start: Int, val end: Int) : Period<Int>(start, end)
```

`Hours(18, 9)`를 만들면 이렇게 돼요.

1. `Hours`가 `start`와 `end`를 받아요.
2. 상위 클래스 `Period`에 두 값을 넘겨요.
3. `Period`의 `init`이 `18 <= 9`를 검사해 예외를 던져요.

`Period`는 값을 **저장하지 않아요.** `val`을 붙이지 않은 생성자 매개변수로 받아 검사만 해요. 값은 끝에 있는 `Hours`가 다 가져요.

## 6. 내부에서는

`@JvmInline`이 있고 없고가 JVM에서 이렇게 달라요.

**코드: 값 하나짜리 둘을 나란히 뒀어요.**

```kotlin title="FullValueClasses.kt" snippet="_examples/previews/src/main/kotlin/preview/FullValueClasses.kt#inline"
@JvmInline
value class OrderId(val value: Int)

value class Seat(val number: Int)

fun find(id: OrderId): Int = id.value

fun sit(seat: Seat): Int = seat.number
```

> [!note]- ⚙️ 구현 세부 · Kotlin 2.5.0 — `_examples/previews/src/main/kotlin/preview/FullValueClasses.kt`
> `find`는 `find-3iluuBs(int)`로, `sit`은 `sit(Seat)`로 컴파일됐어요. 인라인 쪽은 `int`로 벗겨지고 이름 뒤에 글자가 붙어요. 전체 쪽은 객체를 그대로 받고 이름도 그대로예요. `Money`의 클래스 파일은 `private final` 필드 둘과 `equals`, `hashCode`, `toString`이 있는 보통 클래스예요.

그럼 무엇이 좋아졌을까요? 지금 얻는 것은 **뜻**이고, 빠르기는 다음 단계의 이야기예요.

![[23-03_stages.svg]]

자바 쪽에서는 JVM이 "신원이 없는 클래스"를 직접 지원하는 [Project Valhalla](https://openjdk.org/projects/valhalla/)가 준비되고 있어요. 코틀린은 나중에 전체 value class를 그쪽으로 컴파일하려고 해요. 2.5.0에는 시험용 옵션 `-Xvalhalla-value-classes`가 있지만 JVM 대상 28 이상과 미리 보기 옵션이 필요해요.

## 7. 다른 개념과의 관계

- **[[13-06_data_class|data class]]**: `copy()`와 `componentN()`이 필요하면 아직 이쪽이에요.
- **[[13-11_value_class|인라인 value class]]**: 값 하나를 벗겨 다녀요. 이쪽은 안정 기능이에요.
- **[[23-04_이름_기반_구조_분해|이름 기반 구조 분해]]**: `(val amount, val currency) = money`로 꺼내요. 이름으로 꺼내는 데에는 `componentN()`이 필요 없어요.

`value class`라는 두 단어의 뜻이 바뀌는 셈이라 표기도 정리하는 중이에요.

| 적은 것 | 지금 | 전체 value class가 자리 잡은 뒤 |
|---|---|---|
| `@JvmInline value class` | 인라인 | 인라인 |
| `value class`, 값 하나, JVM | 컴파일 오류 | 전체 |
| `value class`, 값 하나, JVM이 아닌 곳 | 인라인 | 전체 |
| `inline value class` | 준비 중 | 인라인 |

> [!info] 🖥️ 플랫폼: JS, Wasm, Native — [KEEP · Explicit inline value classes](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0468-inline-value-classes.md)
> JVM이 아닌 곳에서는 `@JvmInline` 없는 `value class`가 지금껏 인라인이었어요. 뜻이 바뀌는 쪽이에요. 제안서는 2.5.20에서 경고, 2.6에서 오류를 낼 계획이라고 적어요. 공통 코드라면 지금부터 `@JvmInline`을 붙여 두면 바뀌지 않아요.

## 8. 실전 판단 기준과 대안

| 상황 | 지금 쓸 것 |
|---|---|
| 값 하나에 이름표 | `@JvmInline value class` |
| 값이 둘 이상 | `data class`. `===`을 쓰지 않기로 약속해요 |
| 복사해 일부만 바꾸는 일이 잦아요 | `data class`의 `copy()` |
| 신원이 없다는 것을 컴파일러가 지켜 주길 바라요 | 안정된 뒤에 전체 value class |

## 9. 흔한 오해와 실패 사례

**오해 — "value class로 바꾸면 메모리를 덜 쓴다."** 2.5.0의 전체 value class는 `data class`와 똑같이 객체예요.

모양에도 제한이 있어요.

![[23-03_shape.svg]]

**코드: 컴파일되지 않는 두 가지예요.**

```kotlin title="FullValueClassRules.kt" snippet="_examples/previews/src/compileErrors/kotlin/preview/FullValueClassRules.kt#shape"
value class Counter(var count: Int, val name: String) // ❌ 컴파일 오류(VALUE_CLASS_CONSTRUCTOR_NOT_FINAL_READ_ONLY_PARAMETER)

value class Size(val width: Int, val height: Int) {
    val area = width * height // ❌ 컴파일 오류(PROPERTY_WITH_BACKING_FIELD_INSIDE_VALUE_CLASS)
}
```

**코드: 넓이는 부를 때마다 곱해요.**

```kotlin fragment
val area get() = width * height
```

**코드: 신원을 묻거나 순서로 꺼내면 안 돼요.**

```kotlin title="FullValueClassRules.kt" snippet="_examples/previews/src/compileErrors/kotlin/preview/FullValueClassRules.kt#identity"
value class Money(val amount: Long, val currency: String)

fun use(a: Money, b: Money) {
    println(a === b) // ❌ 컴파일 오류(FORBIDDEN_IDENTITY_EQUALS)
    val [amount, currency] = a // ❌ 컴파일 오류(COMPONENT_FUNCTION_MISSING)
    val more = a.copy(amount = 1) // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}
```

> [!warning] ⚠️ 함정: 안에 든 것까지 안 바뀌는 것은 아니에요
> `value class Playlist(val songs: MutableList<String>)`를 만들고 바깥에서 목록에 노래를 더하면 `Playlist`의 내용도 바뀌어요. 막아 주는 것은 `songs`를 **다른 목록으로 바꾸는 일**뿐이에요. 담는 것도 `List`처럼 읽기 전용으로 골라요.

> [!warning] ⚠️ 함정: 2.5.0에서 `inline value class`라고 쓰지 않아요
> 2.5.0은 이 표기를 받아 주지만, `-Xfull-value-classes`를 켠 채 컴파일하니 `inline`을 무시하고 **전체** value class로 만들었어요. 직접 확인한 결과예요. 정식 지원은 2.5.20 계획이니 그 전에는 `@JvmInline`을 써요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 아직 나아지는 것이 없어요. 뜻을 위해 쓰는 기능이에요.
- **안전성**: `Any` 타입으로 넘기면 `===` 비교를 막지 못해요. 신원이 아주 사라진 것은 아니에요.
- **유지보수**: 프로퍼티를 더하거나 빼면 값의 뜻이 바뀌어요. `equals`, 저장한 모양, 이미 컴파일된 코드가 함께 영향을 받아요. 공개하는 타입이라면 처음에 신중히 정해요.

## 11. 확인 문제

1. `Money(3000, "원") === Money(3000, "원")`은 참일까요, 거짓일까요?
2. `value class Size(val w: Int, val h: Int) { val area = w * h }`를 고쳐 봐요.
3. 옵션을 켰을 때 `@JvmInline value class A(val x: Int)`와 `value class B(val x: Int)`를 받는 함수는 JVM에서 각각 무엇을 받을까요?

> [!example]- 🧩 정답과 해설
> 1. 둘 다 아니에요. 컴파일되지 않아요. 신원이 없으니 물음이 뜻을 잃어요.
> 2. `val area get() = w * h`예요. 저장하지 않고 계산해요.
> 3. `A`는 `int`로 벗겨지고, `B`는 `B` 객체를 그대로 받아요.

## 12. 핵심 정리

전체 value class는 값을 여럿 담고, 값으로만 비교돼요. `===`과 `copy()`, `componentN()`이 없고 `var`도 못 써요.

2.5.0에서는 보통 객체라서 빨라지는 것은 없고, 나중에 JVM의 Valhalla가 준비되면 그 위에 얹을 계획이에요. `@JvmInline`이 있으면 인라인, 없으면 전체라고 읽어요. 지금 쓰는 코드에서는 `data class`와 `@JvmInline value class`가 안전한 선택이에요.

## 이 개념이 쓰이는 코틀린 노트

- [[13-11_value_class]] — 값 하나짜리, 안정된 value class
- [[13-06_data_class]] — 지금 값 여럿을 묶는 방법
