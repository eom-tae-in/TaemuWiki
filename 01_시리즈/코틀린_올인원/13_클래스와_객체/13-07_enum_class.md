---
id: "13-07"
title: enum class
part: "[[13-00_클래스와_객체_지도]]"
type: concept
level: 1
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[13-01_클래스와_생성자]]"
  - "[[09-06_if와_when]]"
related:
  - "[[13-08_sealed_클래스와_닫힌_계층]]"
  - "[[13-05_인터페이스와_기본_구현]]"
aliases: [열거형, enum, 이넘, enum class, entries, ordinal, valueOf, 상수 목록]
examples:
  - _examples/core/src/commonMain/kotlin/core/classes/Enums.kt
  - _examples/core/src/compileErrors/kotlin/core/classes/EnumRules.kt
sources:
  - kotlin-docs:enum-classes
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/classes]
---

# 13-07. enum class — 고를 수 있는 것이 정해져 있을 때

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[13-06_data_class|data class]]로 내용이 자유로운 자료를 담았어요.
> **이 노트**는 고를 수 있는 값이 몇 개로 **정해져 있는** 타입, `enum class`예요.
> **다음**은 종류마다 담는 것이 다를 때 쓰는 [[13-08_sealed_클래스와_닫힌_계층|sealed 클래스와 닫힌 계층]]이에요.
>
> 이 노트의 목표
> 1. 글자나 숫자 대신 enum으로 상태를 나타낼 수 있어요.
> 2. `when`이 빠진 가지를 찾아 주는 것을 이용할 수 있어요.
> 3. enum을 안전하게 저장하고 다시 읽을 수 있어요.
>
> 읽는 시간 약 20분 · 회독 레벨 1

## 1. 왜 필요할까

주문 상태를 글자로 적었어요. 어떤 곳은 `"cooking"`, 어떤 곳은 `"Cooking"`, 어떤 곳은 `"cookng"`이에요. 셋 다 컴파일되고, 화면에는 아무 상태도 안 떠요. 숫자로 바꿔 `status == 2`라고 적으면 이번에는 2가 무엇인지 아무도 몰라요. 상태가 셋뿐이라면 **셋 말고는 적을 수도 없어야** 해요.

## 2. 직관

enum은 **신호등**이에요. 빨강, 노랑, 초록이 전부예요. "보라"를 켜 달라고 할 수 없고, 새 색을 더하려면 신호등 자체를 새로 만들어야 해요. 불 하나하나는 세상에 하나씩만 있어요.

## 3. 정확한 정의

**`enum class`** 는 객체의 목록이 선언에 적힌 것으로 정해진 클래스예요. 적힌 하나하나를 **enum 항목(entry)** 이라고 해요.

| 멤버 | 뜻 |
|---|---|
| `entries` | 항목 전부의 목록. 적힌 순서대로예요 |
| `name` | 항목의 이름 그대로인 글자 |
| `ordinal` | 몇 번째인지. 0부터 세요 |
| `valueOf("COOKING")` | 이름으로 찾기. 없으면 `IllegalArgumentException` |
| `<`, `>` | 적힌 순서로 비교해요 |

> [!quote] 📜 명세 — [공식 문서 · enum 클래스](https://kotlinlang.org/docs/enum-classes.html)
> enum 항목은 저마다 하나의 객체예요. 항목은 자기만의 본문을 가질 수 있고, enum 클래스는 인터페이스를 구현할 수 있지만 다른 클래스를 상속할 수는 없어요. 모든 enum 클래스는 `Comparable`을 구현하고, 순서는 선언한 차례예요.

> [!tip] 🧩 비유가 깨지는 지점
> 신호등은 한 번에 하나만 켜져 있고 시간이 지나면 저절로 바뀌어요. enum 항목은 스스로 바뀌지 않아요. "지금 무엇인지"는 `var status`처럼 **그것을 담은 변수**가 기억해요.

## 4. 가장 작은 예제

```kotlin title="Enums.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/Enums.kt#declaration"
enum class OrderStatus(val label: String) {
    RECEIVED("접수"),
    COOKING("조리 중"),
    DELIVERED("배달 완료");                                   // 뒤에 함수가 있으면 세미콜론

    val isFinished: Boolean get() = this == DELIVERED
}
```

항목마다 생성자의 인자(`"접수"`)를 가질 수 있어요. 화면에 보일 글자를 항목 옆에 두면, 다른 곳에서 다시 `when`으로 바꿀 일이 없어요.

## 5. 실행 과정 따라가기

**① `else` 없이 `when`이 완성돼요.**

```kotlin title="Enums.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/Enums.kt#exhaustive-when"
fun nextStep(status: OrderStatus): String = when (status) {
    OrderStatus.RECEIVED -> "주방에 알리기"
    OrderStatus.COOKING -> "배달원 부르기"
    OrderStatus.DELIVERED -> "후기 부탁하기"
}
```

셋을 다 적었으니 컴파일러가 빠짐없다고 판단해요. 하나를 빠뜨리면 이래요.

```kotlin title="EnumRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/classes/EnumRules.kt#enum-rules"
enum class Light { RED, YELLOW, GREEN }

fun action(light: Light): String = when (light) { // ❌ 컴파일 오류(NO_ELSE_IN_WHEN)
    Light.RED -> "멈춤"
    Light.GREEN -> "가기"
}

val light: Light = "RED" // ❌ 컴파일 오류(INITIALIZER_TYPE_MISMATCH)
```

`'when' expression must be exhaustive. Add the 'YELLOW' branch or an 'else' branch.` 무엇이 빠졌는지 이름까지 알려 줘요. 마지막 줄에서는 글자 `"RED"`가 `Light`가 될 수 없다고 막혀요. 글자는 바꿔 읽어야 해요.

**② 목록과 찾기예요.**

```kotlin title="Enums.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/Enums.kt#entries"
fun entriesAndLookup(): List<Any?> = listOf(
    OrderStatus.entries.map { it.label },
    OrderStatus.COOKING.name,
    OrderStatus.COOKING.ordinal,
    OrderStatus.valueOf("COOKING").label,
    OrderStatus.entries.find { it.name == "LOST" },          // 없으면 null
    OrderStatus.RECEIVED < OrderStatus.DELIVERED,            // 선언한 순서로 비교
)
```

`[[접수, 조리 중, 배달 완료], COOKING, 1, 조리 중, null, true]`예요. 없는 이름을 `valueOf`로 찾으면 예외가 나고, `entries.find`는 `null`을 줘요. 바깥에서 온 글자는 뒤쪽이 알맞아요.

## 6. 내부에서는

**항목은 이름표가 아니라 객체예요.** `OrderStatus.COOKING`은 `label`을 가진 객체이고, 프로그램 전체에 하나뿐이에요. 그래서 `==`로 비교해도, `===`로 비교해도 같아요.

**항목마다 다르게 행동할 수도 있어요.**

```kotlin title="Enums.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/Enums.kt#per-constant"
enum class Discount {
    NONE { override fun apply(price: Int) = price },
    HALF { override fun apply(price: Int) = price / 2 },
    THOUSAND_OFF { override fun apply(price: Int) = maxOf(0, price - 1_000) };

    abstract fun apply(price: Int): Int
}
```

3,000원에 차례로 적용하면 `[3000, 1500, 2000]`이에요. 항목을 더하면서 `apply`를 빠뜨리면 컴파일되지 않아요.

**`entries`와 `values()`** — 예전 코드에는 `values()`가 있어요. 부를 때마다 새 배열을 만들어요. `entries`는 미리 만든 목록 하나를 돌려줘서 더 가볍고, `List`라서 `map`이나 `find`를 바로 쓸 수 있어요. 새 코드에는 `entries`를 써요.

## 7. 다른 개념과의 관계

- **[[13-08_sealed_클래스와_닫힌_계층|sealed 계층]]**: 종류는 정해져 있지만 종류마다 **담는 자료가 다를 때** 써요.
- **[[09-06_if와_when|`when` 식]]**: enum의 장점이 드러나는 자리예요.
- **[[13-09_object와_companion_object|`companion object`]]**: 저장한 코드로 항목을 찾는 함수를 두는 곳이에요.

## 8. 실전 판단 기준과 대안

**저장은 순서가 아니라 정한 코드로 해요.**

```kotlin title="Enums.kt" snippet="_examples/core/src/commonMain/kotlin/core/classes/Enums.kt#stable-code"
enum class Grade(val code: String) {
    BASIC("B"), GOLD("G"), VIP("V");

    companion object {
        fun fromCode(code: String): Grade? = entries.find { it.code == code }   // 저장은 순서가 아니라 code로
    }
}
```

`Grade.fromCode("V")`는 `VIP`, 모르는 글자는 `null`이에요.

| 저장하는 값 | 위험 |
|---|---|
| `ordinal` (0, 1, 2) | 가운데에 항목을 끼우면 예전 자료의 뜻이 모두 밀려요 |
| `name` ("GOLD") | 코드에서 이름을 바꾸면 예전 자료를 못 읽어요 |
| 따로 정한 `code` ("G") | 코드를 고쳐도 그대로예요 |

| enum | sealed |
|---|---|
| 항목은 객체 하나씩 | 종류마다 객체를 여럿 만들 수 있어요 |
| 항목마다 같은 프로퍼티 | 종류마다 다른 프로퍼티 |
| `entries`로 모두 훑을 수 있음 | 훑는 기능이 없어요 |

## 9. 흔한 오해와 실패 사례

**오해 1 — "`else`를 적어 두면 안전하다."** `else -> "알 수 없음"`을 적어 두면, 나중에 `CANCELED`를 더했을 때 컴파일러가 아무 말도 하지 않아요. 우리 코드의 enum이라면 항목을 모두 적어요.

**오해 2 — "enum 항목은 타입이다."** `fun cook(status: OrderStatus.COOKING)`은 안 돼요. 항목은 값이고, 타입은 `OrderStatus`예요.

> [!warning] ⚠️ 함정
> **`valueOf`는 바깥에서 온 글자에 약해요.** 서버가 새 상태 `"REFUNDED"`를 보내기 시작한 날, 예전 앱의 `OrderStatus.valueOf(text)`는 예외로 멈춰요. 바깥 자료는 `fromCode`처럼 `null`을 돌려주는 함수로 읽고, 모르는 값이 왔을 때 할 일을 정해 둬요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 비교와 `when`은 아주 빨라요. 항목이 수백 개이고 자주 찾는다면 `entries.associateBy { it.code }`를 한 번 만들어 둬요.
- **안전성**: 항목에 `var`를 두지 않아요. 항목은 하나뿐이라 한 곳에서 바꾸면 프로그램 전체에서 바뀌어요.
- **유지보수**: 다른 모듈이나 팀이 쓰는 enum에 항목을 더하면 그쪽의 `when`이 다시 컴파일할 때 깨질 수 있어요. 미리 알려요.

## 11. 확인 문제

1. `OrderStatus.entries.filter { !it.isFinished }.map { it.name }`은 무엇일까요?
2. 요일을 enum으로 만들 때 `ordinal`이 0이면 월요일이라고 쓰는 코드의 문제는 무엇일까요?
3. "결제 수단: 카드(카드 번호), 계좌(은행 이름), 현금"을 enum으로 만들기 어려운 이유는 무엇일까요?

> [!example]- 🧩 정답과 해설
> 1. `[RECEIVED, COOKING]`이에요.
> 2. 누군가 일요일을 맨 앞으로 옮기면 뜻이 조용히 밀려요. 순서가 뜻을 갖는다면 `val number: Int`처럼 프로퍼티로 적어요.
> 3. 카드 번호는 결제마다 달라서 하나뿐인 항목에 담을 수 없어요. 종류마다 담는 것도 달라요. sealed 계층이 맞아요.

## 12. 핵심 정리

`enum class`는 고를 수 있는 값이 정해진 타입이고, 항목 하나하나는 프로그램에 하나뿐인 객체예요. 글자나 숫자로 상태를 적을 때 생기는 오타와 수수께끼가 사라져요. `when`에 항목을 모두 적으면 `else`가 필요 없고, 항목을 더했을 때 고칠 곳을 컴파일러가 짚어 줘요. 저장할 때는 `ordinal` 대신 따로 정한 코드를 쓰고, 바깥 글자는 `null`을 돌려주는 함수로 읽어요. 종류마다 담는 자료가 다르면 sealed 계층을 써요.

## 이 개념이 쓰이는 코틀린 노트

- [[13-08_sealed_클래스와_닫힌_계층]] — 종류마다 다른 자료를 담기
- [[20-03_대수적_데이터_타입]] — 상태를 타입으로 나타내기
- [[13-09_object와_companion_object]] — 찾는 함수를 두는 자리
