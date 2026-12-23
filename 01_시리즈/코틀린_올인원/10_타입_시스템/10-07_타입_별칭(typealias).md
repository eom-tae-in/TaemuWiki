---
id: "10-07"
title: 타입 별칭 (typealias)
part: "[[10-00_타입_시스템_지도]]"
type: concept
level: 1
scope: language
platforms: [common]
stability: stable
prereq:
  - "[[10-01_타입이_하는_일]]"
  - "[[10-03_타입_추론]]"
related:
  - "[[13-11_value_class]]"
  - "[[12-04_함수_타입]]"
  - "[[13-10_중첩_클래스와_inner_클래스]]"
aliases: [타입 별칭, typealias, type alias, 중첩 타입 별칭, nested type alias, 지역 타입 별칭]
examples:
  - _examples/core/src/commonMain/kotlin/core/types/TypeAliases.kt
  - _examples/core/src/compileErrors/kotlin/core/types/AliasRules.kt
  - _examples/core/src/compileErrors/kotlin/core/types/ValueClassRules.kt
sources:
  - kotlin-docs:type-aliases
  - kotlin-docs:whatsnew22
  - kotlin-docs:whatsnew23
checked_kotlin: "2.4.21"
checked_on: 2026-12-23
status: review
tags: [kotlin/types]
---

# 10-07. 타입 별칭 (typealias) — 긴 타입에 붙이는 별명

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[10-03_타입_추론|타입 추론]]에서 타입을 생략하는 법을 봤어요. 그래도 매개변수처럼 꼭 적어야 하는 자리가 있어요.
> **이 노트**는 그 자리에 적을 긴 타입에 **짧은 이름을 붙이는** `typealias`예요. 별명은 별명일 뿐, 새 타입이 아니라는 점이 핵심이에요.
> **다음**은 [[10-99_타입_시스템_복습|타입 시스템 복습]]이에요. 더 깊은 규칙은 [[10-08_명세로_보는_타입_시스템(심화)|명세로 보는 타입 시스템]]에 있어요.
>
> 이 노트의 목표
> 1. 함수 타입과 제네릭 타입에 별칭을 붙여 읽기 쉽게 만들 수 있어요.
> 2. 별칭이 실수를 막아 주지 못하는 이유를 설명할 수 있어요.
> 3. 별칭, value class, 일반 클래스 중에서 고를 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 1

## 1. 왜 필요할까

주문을 확인하는 규칙을 받는 함수예요.

```kotlin fragment
fun acceptAll(orders: Map<String, Int>, check: (menu: String, count: Int) -> Boolean): Boolean
```

읽다가 숨이 차요. 게다가 이 모양이 함수 열 곳에 되풀이되면, `Map<String, Int>`가 가격표인지 재고표인지도 헷갈려요. 이 모양에 **이름**을 붙이면 좋겠어요.

## 2. 직관

전화번호부에 `010-1234-5678` 대신 "엄마"라고 저장하는 것과 같아요.

- 누를 때 편하고, 누구인지 바로 알아요.
- 하지만 전화를 받는 곳은 **같은 번호**예요. "엄마"로 걸든 번호로 걸든 차이가 없어요.
- 같은 번호를 "엄마"와 "집"으로 두 번 저장해도 전화기는 말리지 않아요.

## 3. 정확한 정의

- **타입 별칭**: `typealias 이름 = 타입`으로 이미 있는 타입에 붙인 다른 이름이에요. **새 타입을 만들지 않아요.** 별칭과 원래 타입은 어디서나 서로 바꿔 쓸 수 있어요.
- **적을 수 있는 자리**: 파일의 최상위, 또는 클래스·인터페이스·object의 안쪽(중첩 타입 별칭)이에요.

> [!quote] 📜 명세 — [공식 문서 · 타입 별칭](https://kotlinlang.org/docs/type-aliases.html)
> 별칭은 새 타입이 아니라 이미 있는 타입의 다른 이름이에요. 컴파일러가 별칭을 원래 타입으로 펼쳐요. 별칭은 자기보다 가시성이 좁은 타입을 드러낼 수 없어요.

> [!tip] 🧩 비유가 깨지는 지점
> 전화번호부의 별명은 번호가 바뀌면 한 곳만 고치면 돼요. 별칭도 그럴 것 같지만, 별칭의 오른쪽을 바꾸면 그 별칭을 쓰는 코드의 **타입이 실제로 바뀌어요.** `Map`에 붙인 별칭을 클래스로 바꾸면 `Map`의 함수를 쓰던 곳이 다 깨져요. 별칭은 속을 감추는 벽이 아니에요.

## 4. 가장 작은 예제

```kotlin title="TypeAliases.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/TypeAliases.kt#basic"
typealias PriceTable = Map<String, Int>
typealias OrderCheck = (menu: String, count: Int) -> Boolean

fun cheapest(prices: PriceTable): String? = prices.minByOrNull { it.value }?.key

fun acceptAll(orders: PriceTable, check: OrderCheck): Boolean = orders.all { (menu, count) -> check(menu, count) }
```

`acceptAll(orders, check)`의 선언이 한눈에 들어와요. `OrderCheck`처럼 **함수 타입**에 이름을 붙이는 것이 가장 자주 쓰는 방법이에요. 매개변수 이름(`menu`, `count`)은 읽는 사람을 위한 설명이에요.

별칭에도 타입 매개변수를 둘 수 있어요.

```kotlin title="TypeAliases.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/TypeAliases.kt#generic"
typealias Grouped<T> = Map<String, List<T>>

fun <T> countAll(groups: Grouped<T>): Int = groups.values.sumOf { it.size }
```

## 5. 실행 과정 따라가기

**① 별칭과 원래 타입은 같은 타입이에요.**

```kotlin title="TypeAliases.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/TypeAliases.kt#same-type"
fun sameType(): String? {
    val plain: Map<String, Int> = mapOf("라테" to 4_500, "차" to 4_000)
    val table: PriceTable = plain
    return cheapest(plain) + cheapest(table)
}
```

`plain`은 `Map<String, Int>`이고 `table`은 `PriceTable`인데, 변환 없이 오가요. 컴파일러에게는 처음부터 같은 타입이에요.

**② 그래서 실수를 막지 못해요.**

```kotlin title="TypeAliases.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/TypeAliases.kt#no-protection"
typealias UserId = Long
typealias OrderId = Long

fun cancel(user: UserId, order: OrderId): String = "사용자 ${user}의 주문 $order 취소"
```

| 부르는 코드 | 결과 |
|---|---|
| `cancel(user = 7, order = 42)` | 사용자 7의 주문 42 취소 |
| `cancel(42, 7)` | **컴파일돼요.** 사용자 42의 주문 7이 취소돼요 |

`UserId`와 `OrderId`는 둘 다 `Long`이에요. 이름이 다르니 보호받을 것 같지만, 컴파일러의 눈에는 `cancel(Long, Long)`이에요.

**③ 막고 싶다면 value class예요.**

```kotlin title="TypeAliases.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/TypeAliases.kt#value-class"
@kotlin.jvm.JvmInline
value class SafeUserId(val value: Long)

@kotlin.jvm.JvmInline
value class SafeOrderId(val value: Long)

fun cancelSafely(user: SafeUserId, order: SafeOrderId): String = "사용자 ${user.value}의 주문 ${order.value} 취소"
```

`SafeUserId`와 `SafeOrderId`는 **서로 다른 타입**이에요. 순서를 바꾸면 컴파일되지 않아요.

```kotlin title="ValueClassRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/types/ValueClassRules.kt#value-class-rules"
@JvmInline
value class BuyerId(val value: Long)

@JvmInline
value class TicketId(val value: Long)

fun refund(buyer: BuyerId, ticket: TicketId) {}

fun swapped(buyer: BuyerId, ticket: TicketId) {
    refund(
        ticket, // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
        buyer, // ❌ 컴파일 오류(ARGUMENT_TYPE_MISMATCH)
    )
}
```

## 6. 내부에서는

**별칭은 컴파일이 끝나면 사라져요.** 만들어진 코드에는 원래 타입만 있어요. 그래서 실행 비용이 없고, 대신 실행 중에 별칭의 이름을 알아낼 방법도 없어요.

**클래스 안에 두면 이름이 흩어지지 않아요.**

```kotlin title="TypeAliases.kt" snippet="_examples/core/src/commonMain/kotlin/core/types/TypeAliases.kt#nested"
class SeatMap {
    typealias Row = List<Boolean>

    private val rows = mutableListOf<Row>()

    fun addRow(row: Row) {
        rows += row
    }

    fun emptySeats(): Int = rows.sumOf { row -> row.count { taken -> !taken } }
}

fun frontRow(): SeatMap.Row = listOf(true, false, false)
```

`Row`라는 짧은 이름을 최상위에 두면 다른 `Row`와 부딪히기 쉬워요. `SeatMap` 안에서는 `Row`, 밖에서는 `SeatMap.Row`로 불러요.

> [!note] 🕰️ Kotlin 2.3.0부터 — [중첩 타입 별칭](https://kotlinlang.org/docs/whatsnew23.html)
> 2.2.0에 베타로 들어와 2.3.0에서 안정 기능이 됐어요. 바깥 클래스의 타입 매개변수는 쓸 수 없고, 멀티플랫폼의 `expect`/`actual` 선언에서도 지원하지 않아요.

> [!note] 🧪 Kotlin 2.4.21에서 — [지역 타입 별칭](https://kotlinlang.org/docs/type-aliases.html)
> 함수 안의 별칭은 기본으로 막혀 있어요. 2.4.21의 컴파일러는 `-Xlocal-type-aliases` 옵션으로 켜는 실험 기능이라고 알려 줘요. 안정성을 보장하지 않으니 배우는 단계에서는 쓰지 않아요.

## 7. 다른 개념과의 관계

- **[[12-04_함수_타입|함수 타입]]**: 별칭을 가장 많이 붙이는 타입이에요.
- **[[13-11_value_class|value class]]**: 새 타입을 만들면서 비용을 줄이는 방법이에요.
- **[[09-01_프로그램의_기본_구조|프로그램의 기본 구조]]**: 이름이 부딪힐 때 한 파일에서만 이름을 바꾸는 `import … as`도 있어요. 별칭은 여러 파일에서 함께 써요.

## 8. 실전 판단 기준과 대안

| 바라는 것 | 선택 |
|---|---|
| 긴 타입을 짧게 읽기 | `typealias` |
| 섞이면 안 되는 값을 구별 | value class |
| 값 여러 개를 묶고 이름 붙이기 | `data class` |
| 검증 규칙을 함께 담기 | value class나 클래스에 `init { require(…) }` |
| 라이브러리 이름이 부딪힘 | `import … as` |

별칭을 붙이기 전에 물어요. **원래 타입을 아는 것이 읽는 데 도움이 되나요?** `typealias Text = String`은 읽는 사람을 한 번 더 찾아가게 할 뿐이에요. 이름이 **새로운 뜻**을 더할 때(`OrderCheck`, `PriceTable`)만 값어치가 있어요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "별칭을 쓰면 타입 안전해진다."** 5절에서 봤듯이 보호는 하나도 늘지 않아요. 오히려 안전하다는 착각이 생겨요.

**오해 2 — "별칭에 함수를 더하면 그 별칭에만 생긴다."** `fun PriceTable.total()`이라는 확장 함수를 만들면 `Map<String, Int>` **전부**에 생겨요. 재고표에서도 `total()`이 보여요.

별칭을 둘 수 없는 자리예요.

```kotlin title="AliasRules.kt" snippet="_examples/core/src/compileErrors/kotlin/core/types/AliasRules.kt#alias-rules"
fun localAlias() {
    typealias Names = List<String> // ❌ 컴파일 오류(UNSUPPORTED_FEATURE)
}

class Tree<Node> {
    typealias Path = List<Node> // ❌ 컴파일 오류(UNRESOLVED_REFERENCE)
}

private class Hidden

typealias Exposed = Hidden // ❌ 컴파일 오류(EXPOSED_TYPEALIAS_EXPANDED_TYPE)
```

셋째 오류는 공개된 별칭이 비공개 타입을 드러내려 한 경우예요. 별칭에도 `private`을 붙이면 돼요.

> [!warning] ⚠️ 함정
> **공개 API의 매개변수를 별칭으로만 구별하지 않아요.** `fun transfer(from: AccountId, to: AccountId, amount: Amount)`가 다 `Long`의 별칭이면, 자동 완성에는 친절한 이름이 보이는데 순서를 틀려도 통과해요. 이름이 친절할수록 사람은 덜 확인해요. 섞이면 사고가 나는 값은 별칭이 아니라 타입으로 만들어요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 비용이 없어요. value class도 많은 경우 감싸지 않은 값처럼 다뤄져요.
- **안전성**: 별칭은 문서이고, 타입은 자물쇠예요. 필요한 것이 어느 쪽인지 먼저 정해요.
- **유지보수**: 라이브러리에서 클래스 이름을 바꿀 때 옛 이름을 별칭으로 남기고 `@Deprecated`를 붙이면, 쓰는 쪽이 천천히 옮길 수 있어요.

## 11. 확인 문제

1. `typealias Callback = (String) -> Unit`일 때 `val print: (String) -> Unit = { println(it) }`을 `Callback` 자리에 넣을 수 있을까요?
2. `typealias Meters = Double`, `typealias Feet = Double`로 단위를 나누면 어떤 실수를 막을 수 있을까요?
3. `typealias Matrix = List<List<Double>>`과 `class Matrix(val rows: List<List<Double>>)` 중 무엇을 고를까요?

> [!example]- 🧩 정답과 해설
> 1. 넣을 수 있어요. 별칭은 원래 타입으로 펼쳐지니 두 타입은 같은 타입이에요.
> 2. 막을 수 있는 실수가 없어요. 미터와 피트를 더해도 `Double` + `Double`이에요. 우주 탐사선이 단위를 섞어 사라진 일도 있었어요. 단위마다 value class를 만들어요.
> 3. 목록의 함수를 그대로 쓰면서 읽기만 편하게 하려면 별칭이에요. "줄마다 길이가 같아야 한다"를 지키거나 행렬 곱셈 같은 연산을 붙이고 싶다면 클래스예요. 별칭에는 규칙을 담을 자리가 없어요.

## 12. 핵심 정리

`typealias`는 이미 있는 타입에 붙인 다른 이름이고, 새 타입을 만들지 않아요. 긴 함수 타입이나 제네릭 타입에 뜻이 담긴 이름을 붙이면 선언이 읽기 쉬워져요. 별칭과 원래 타입은 서로 바꿔 쓸 수 있어서, 같은 타입에 붙인 두 별칭이 섞이는 실수는 막지 못해요. 섞이면 안 되는 값은 value class로 만들어요. 한 클래스에서만 뜻이 있는 별칭은 그 클래스 안에 둬요.

## 이 개념이 쓰이는 코틀린 노트

- [[12-04_함수_타입]] — 함수 타입에 이름 붙이기
- [[13-11_value_class]] — 별칭으로 모자랄 때
- [[16-05_수신_객체_지정_람다]] — 긴 빌더 타입의 별칭
