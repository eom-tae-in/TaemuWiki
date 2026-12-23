---
id: "13-11"
title: value class
part: "[[13-00_클래스와_객체_지도]]"
type: concept
level: 2
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[13-01_클래스와_생성자]]"
  - "[[13-06_data_class]]"
related:
  - "[[10-07_타입_별칭(typealias)]]"
  - "[[23-03_다중_필드_value_class]]"
  - "[[40-05_자바에서_코틀린_호출하기]]"
aliases: [value class, 값 클래스, inline class, 인라인 클래스, JvmInline, 맹글링, 박싱되는 자리]
examples:
  - _examples/core/src/commonMain/kotlin/core/classes/ValueClasses.kt
  - _examples/core/src/jvmMain/kotlin/core/classes/ValueClassBoxing.kt
  - _examples/core/src/compileErrors/kotlin/core/classes/ValueClassRules.kt
sources:
  - kotlin-docs:inline-classes
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/classes]
---

# 13-11. value class — 값 하나에 이름표 붙이기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[13-10_중첩_클래스와_inner_클래스|중첩 클래스와 inner 클래스]]로 클래스의 자리를 정리했어요.
> **이 노트**는 값 하나를 감싸 새 타입을 만들면서도, 실행할 때는 되도록 감싸지 않는 `value class`예요.
> **다음**은 이 파트를 모아 보는 [[13-99_클래스와_객체_복습|클래스와 객체 복습]]이에요.
>
> 이 노트의 목표
> 1. 뜻이 다른 숫자와 글자를 타입으로 구별할 수 있어요.
> 2. 언제 감싼 객체가 생기는지(박싱) 말할 수 있어요.
> 3. `typealias`, `data class`와 비교해 고를 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 2

## 1. 왜 필요할까

`cancel(userId: Int, orderId: Int)`를 `cancel(order.id, user.id)`로 불렀어요. 둘 다 `Int`라 컴파일되고, 엉뚱한 사람의 엉뚱한 주문이 취소돼요. `data class UserId(val value: Int)`로 감싸면 막을 수 있지만, 번호 백만 개를 다룰 때 객체도 백만 개가 생겨요. 이름표는 붙이고 싶고, 포장지 값은 내고 싶지 않아요.

## 2. 직관

컵에 붙이는 **스티커**예요. "설탕", "소금"이라고 붙여 두면 헷갈리지 않아요. 컵을 새로 산 것이 아니라 같은 컵에 이름만 붙였어요. 다만 택배로 보낼 때(제네릭이나 nullable 자리)는 스티커가 떨어질 수 있어서 상자에 담아야 해요.

## 3. 정확한 정의

**`value class`** 는 주 생성자에 프로퍼티가 정확히 하나인 클래스예요. JVM에서는 `@JvmInline`을 함께 적어요.

| 할 수 있는 것 | 할 수 없는 것 |
|---|---|
| 함수, `init`, 부 생성자 | 값을 저장하는 다른 프로퍼티 |
| 인터페이스 구현 | 다른 클래스를 상속하거나 상속받기 |
| 계산하는 프로퍼티 | `lateinit`, 위임 프로퍼티 |
| `==` 비교 | `===` 비교 |

`equals`, `hashCode`, `toString`은 감싼 값을 바탕으로 만들어져요.

> [!quote] 📜 명세 — [공식 문서 · 인라인 value 클래스](https://kotlinlang.org/docs/inline-classes.html)
> 인라인 클래스는 주 생성자에서 초기화하는 프로퍼티 하나를 가져야 해요. 실행할 때 이 프로퍼티로 객체를 나타내요. 컴파일러는 감싼 객체도 남겨 두고, 되도록 감싼 값을 바로 써요. 하지만 **다른 타입으로 쓰일 때**는 박싱돼요. 두 모습이 있어서 `===` 비교는 뜻이 없고 금지돼 있어요.

> [!tip] 🧩 비유가 깨지는 지점
> 스티커는 떼어 내면 누구나 내용물을 바꿔 붙일 수 있어요. 코틀린의 이름표는 **컴파일러가 지켜요.** `UserId`를 `Int` 자리에 넣을 수도, `Int`를 `UserId` 자리에 넣을 수도 없어요. 꺼내려면 `.value`라고 말해야 해요.

## 4. 가장 작은 예제

```kotlin title="ValueClasses.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/ValueClasses.kt#wrapper"
@JvmInline
value class UserId(val value: Int)

@JvmInline
value class OrderId(val value: Int)

fun cancel(user: UserId, order: OrderId): String = "${user.value}번 회원의 ${order.value}번 주문"
```

`cancel(UserId(7), OrderId(31))`은 `7번 회원의 31번 주문`이에요. 순서를 바꾸면 컴파일되지 않아요.

```kotlin title="ValueClassRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/classes/ValueClassRules.kt#value-class-rules"
@JvmInline
value class UserId(val value: Int)

@JvmInline
value class OrderId(val value: Int)

@JvmInline
value class Point(val x: Int, val y: Int) // ❌ 컴파일 오류(INLINE_CLASS_CONSTRUCTOR_WRONG_PARAMETERS_SIZE)

fun cancel(user: UserId, order: OrderId) {}

fun valueClassRules(user: UserId, order: OrderId) {
    cancel(order, user) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
    cancel(user, 3) // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
    user === user // ❌ 컴파일 오류(FORBIDDEN_IDENTITY_EQUALS)
}
```

`Argument type mismatch: actual type is 'OrderId', but 'UserId' was expected.` 1절의 사고가 실행 전에 잡혔어요.

## 5. 실행 과정 따라가기

**① 규칙과 계산도 담아요.**

```kotlin title="ValueClasses.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/ValueClasses.kt#validated"
@JvmInline
value class Percent(val value: Int) {
    init {
        require(value in 0..100) { "0에서 100 사이여야 해요: $value" }
    }

    operator fun plus(other: Percent): Percent = Percent(minOf(100, value + other.value))
    fun of(amount: Int): Int = amount * value / 100
    override fun toString(): String = "$value%"
}
```

`Percent(70) + Percent(50)`은 `100%`, `Percent(15).of(10_000)`은 1500이에요. `Percent(120)`은 만들어지지 않아요. `Percent`를 받은 함수는 0에서 100 사이라는 것을 믿어도 돼요.

**② 비교는 내용과 타입을 함께 봐요.**

```kotlin title="ValueClasses.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/ValueClasses.kt#equality"
fun valueEquality(): List<Boolean> = listOf(
    UserId(7) == UserId(7),
    setOf(UserId(7), UserId(7)).size == 1,
    UserId(7).equals(OrderId(7)),
)
```

`[true, true, false]`예요. 같은 7이라도 회원 번호와 주문 번호는 달라요.

## 6. 내부에서는

**JVM에서 `UserId`를 받는 함수는 실제로 `int`를 받아요.** 매개변수의 타입을 실행 중에 확인해 봤어요.

```kotlin title="ValueClassBoxing.kt" snippet="_examples/core/src/jvmMain/kotlin/core/classes/ValueClassBoxing.kt#signatures"
fun plain(id: UserId): Int = id.value
fun maybe(id: UserId?): Int = id?.value ?: -1

fun parameterTypes(): List<String> =
    Class.forName("core.classes.ValueClassBoxingKt").declaredMethods
        .filter { it.name.startsWith("plain") || it.name.startsWith("maybe") }
        .map { it.name.substringBefore('-') + "(" + it.parameterTypes.single().simpleName + ")" }
        .sorted()
```

결과는 `[maybe(UserId), plain(int)]`이에요. `plain`에는 감싼 객체가 없고, `maybe`는 `null`을 나타내야 해서 객체가 필요했어요.

| 자리 | JVM에서 |
|---|---|
| `UserId`인 매개변수, 지역 변수, 프로퍼티 | 감싼 값 그대로 |
| `List<UserId>`, 제네릭 `T` | 박싱 |
| `UserId?` (감싼 것이 `Int` 같은 기본 타입일 때) | 박싱 |
| `Any`나 구현한 인터페이스로 쓸 때 | 박싱 |

```kotlin title="ValueClasses.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/ValueClasses.kt#boxing-places"
fun <T> generic(value: T): T = value
fun nullable(value: UserId?): Int = value?.value ?: -1

fun boxingPlaces(): List<Int> {
    val id = UserId(7)
    val ids: List<UserId> = listOf(id)                      // 제네릭 자리
    return listOf(generic(id).value, nullable(id), ids[0].value)
}
```

셋 다 7이에요. 박싱되든 아니든 **결과는 같고**, 만들어지는 객체의 수만 달라요.

> [!note] 🖥️ JVM에서는 — [공식 문서 · 인라인 value 클래스](https://kotlinlang.org/docs/inline-classes.html#mangling)
> `fun find(id: UserId)`와 `fun find(id: Int)`는 JVM에서 둘 다 `find(int)`가 돼 부딪쳐요. 그래서 컴파일러가 이름 뒤에 해시를 붙여요. 위의 `cancel`은 `cancel-z7MVyxY(int, int)`로 컴파일됐어요. 이것을 **맹글링**이라고 해요. 자바에서는 `-`가 든 이름을 부를 수 없어서, 자바에 내놓을 함수에는 `@JvmName`을 붙여요.

## 7. 다른 개념과의 관계

- **[[10-07_타입_별칭(typealias)|`typealias`]]**: 별명일 뿐 새 타입이 아니에요. `typealias UserId = Int`는 1절의 사고를 못 막아요.
- **[[13-06_data_class|data class]]**: 프로퍼티가 둘 이상일 때의 선택이에요.
- **[[23-03_다중_필드_value_class|다중 필드 value class]]**: 프로퍼티가 여럿인 value class의 진행 상황은 그 노트에서 봐요.

## 8. 실전 판단 기준과 대안

| 하고 싶은 일 | 선택 |
|---|---|
| 같은 `Int`, `String`이지만 섞이면 안 됨 | `value class` |
| 값 하나에 규칙이 있음(백분율, 우편번호) | `value class` + `init` |
| 긴 함수 타입에 짧은 이름 | `typealias` |
| 값이 둘 이상 | `data class` |
| 시간의 길이 | 이미 있어요. 표준 라이브러리의 `Duration`이 value class예요 |

번호(`UserId`), 금액(`Won`), 단위가 있는 수(`Meters`)부터 시작하면 효과가 커요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "감싼 객체는 하나도 생기지 않는다."** 6절의 표처럼 자리에 따라 생겨요. `List<UserId>`에 담으면 하나씩 박싱돼요.

**오해 2 — "감싸면 느려진다."** 매개변수나 지역 변수로 쓰는 동안은 원래 값과 같은 모양으로 다녀요. 느려질까 봐 `Int`를 그대로 쓸 이유는 거의 없어요.

> [!warning] ⚠️ 함정
> **JVM에서 `@JvmInline`을 빼면 컴파일되지 않아요.** `value class Tag(val name: String)`만 적으면 Kotlin 2.4.21은 `value classes without '@JvmInline' annotation are not yet supported.`라고 해요. 여러 플랫폼이 함께 쓰는 코드(commonMain)에서는 `import kotlin.jvm.JvmInline`을 적어요. JVM이 아닌 곳에서는 이 애너테이션이 아무 일도 하지 않아요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 아주 자주 도는 반복에서 `List<UserId>`를 쓰면 박싱이 쌓여요. 재 보고 문제일 때만 `IntArray` 같은 모양을 생각해요.
- **안전성**: `value` 프로퍼티를 꺼내는 순간 보호가 끝나요. 꺼내는 자리를 저장소나 화면 같은 가장자리로 몰아요.
- **유지보수**: 저장하거나 서버로 보낼 때 어떤 모양이 되는지 확인해요. 직렬화 도구마다 다룰 수 있는지가 달라요.

## 11. 확인 문제

1. `value class Won(val amount: Int)`에 "원"을 붙여 출력하게 만들어 보세요.
2. `fun <T> show(x: T)`에 `UserId(7)`을 넘기면 JVM에서 박싱될까요?
3. `value class Name(val text: String)`일 때 `Name?`은 박싱될까요?

> [!example]- 🧩 정답과 해설
> 1. `override fun toString(): String = "${amount}원"`을 본문에 적어요.
> 2. 박싱돼요. `T`는 무엇이든 담는 참조 자리예요.
> 3. 필요 없을 때가 많아요. `String`은 이미 참조라서 `null`로 "없음"을 나타낼 수 있어요. `Int`를 감싼 `UserId?`는 `int`로 `null`을 나타낼 수 없어 박싱돼요.

## 12. 핵심 정리

`value class`는 값 하나를 감싸 새 타입을 만들고, 실행할 때는 되도록 감싼 값을 그대로 써요. 뜻이 다른 숫자를 바꿔 넣는 실수를 컴파일러가 막아 줘요. `init`으로 규칙을 담으면 받은 쪽은 다시 검사하지 않아도 돼요. 제네릭, 인터페이스, 기본 타입을 감싼 nullable 자리에서는 객체로 박싱되지만 결과는 같아요. 이름만 붙이려면 `typealias`, 값이 둘 이상이면 `data class`예요.

## 이 개념이 쓰이는 코틀린 노트

- [[23-03_다중_필드_value_class]] — 프로퍼티가 여럿인 경우
- [[40-05_자바에서_코틀린_호출하기]] — 맹글링된 이름 다루기
- [[10-07_타입_별칭(typealias)]] — 별명과의 차이
