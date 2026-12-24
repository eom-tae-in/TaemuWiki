---
id: "62-15"
title: JS에서 Long 정밀도 손실
part: "[[62-00_실전_사례_지도]]"
type: case
level: 2
scope: platform
platforms: [js, jvm]
stability: stable
prereq:
  - "[[41-04_JS에서_달라지는_동작]]"
  - "[[36-02_kotlinx.serialization_기초]]"
related:
  - "[[41-03_JS_상호운용]]"
  - "[[36-03_직렬화_세부_설정]]"
aliases: [MAX_SAFE_INTEGER, LongAsStringSerializer, 주문 번호 끝자리, JSON의 큰 숫자, 2의 53제곱]
examples:
  - _examples/js-lab/orders/src/commonMain/kotlin/orders/OrderView.kt
  - _examples/js-lab/orders/src/jsMain/kotlin/orders/OrderPage.kt
  - _examples/js-lab/orders/src/jsTest/kotlin/orders/OrderPageTest.kt
  - _examples/js-lab/orders/src/commonTest/kotlin/orders/OrderViewTest.kt
sources:
  - mdn:json-parse
  - mdn:max-safe-integer
  - serialization-api:long-as-string
  - serialization-api:decode-from-dynamic
  - kotlin-docs:js-to-kotlin-interop
checked_kotlin: "2.5.0"
checked_on: 2026-12-25
status: review
tags: [kotlin/js, kotlin/serialization]
---

# 62-15. JS에서 Long 정밀도 손실 — 취소를 눌렀더니 없는 주문이래요

> **한 줄 요약**: 자바스크립트의 숫자는 2의 53제곱을 넘는 정수를 **가까운 다른 수로 바꿔요.** 화면으로 보내는 번호는 숫자가 아니라 글자로 적어요.

![[62-15_journey.svg]]

- 번호는 서버에서도, 주고받는 글에서도 멀쩡해요. `JSON.parse`가 읽는 순간 바뀌어요.
- 예외도 경고도 없어요. 서로 다른 번호 여럿이 같은 번호가 돼요.
- 코틀린 앱과 서버끼리만 주고받을 때는 안 나타나요. 화면이 붙는 날 나타나요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[41-04_JS에서_달라지는_동작|자바스크립트에서 숫자가 달라지는 것]]을 배웠어요.
> **이 노트**는 그 차이가 서버와 화면 **사이의 글**을 지나며 일으킨 사고예요.
> **다음** 사례도 JSON이에요. 코드는 멀쩡한데 [[62-16_직렬화_플러그인_누락_런타임_오류|빌드 파일 한 줄]]이 빠졌어요.
>
> 이 노트의 목표
> 1. 번호가 바뀌는 지점을 두 번의 확인으로 찾을 수 있어요.
> 2. 번호를 글자로 보내도록 타입을 고칠 수 있어요.
> 3. 옛 앱이 깨지지 않는 배포 순서를 정할 수 있어요.
>
> 읽는 시간 약 10분 · 회독 레벨 2

## 1. 증상

주문 번호를 1, 2, 3에서 큰 번호로 바꿨어요. 서버를 여러 대로 늘리면서, 시각과 서버 번호를 섞은 `Long`을 쓰기로 했거든요.

휴대폰 앱은 문제가 없어요. 웹 화면에서만 취소 단추가 "없는 주문이에요"라고 해요. 서버의 기록에는 이상한 요청이 있어요.

**결과: 끝자리가 모두 0이에요**

```text fragment
GET  /orders           → "id":7123456789012345677
POST /orders/7123456789012346000/cancel  404
```

## 2. 재현

**코드: 서버는 주문을 글로 바꿔 보내요**

```kotlin title="OrderView.kt" snippet="_examples/js-lab/orders/src/commonMain/kotlin/orders/OrderView.kt#before"
@Serializable
data class OrderView(val id: Long, val menu: String)

/** 서버가 화면에 보내는 글 */
fun orderListJson(orders: List<OrderView>): String =
    Json.encodeToString(orders)
```

**코드: 웹 화면은 그 글을 읽어 취소 주소를 만들어요**

```kotlin title="OrderPage.kt" snippet="_examples/js-lab/orders/src/jsMain/kotlin/orders/OrderPage.kt#page"
/** JSON.parse로 읽은 주문. 컴파일러는 이 타입을 그대로 믿는다 */
external interface ParsedOrder {
    val id: Double
    val menu: String
}

fun cancelUrls(json: String): List<String> =
    JSON.parse<Array<ParsedOrder>>(json).map { "/orders/${it.id}/cancel" }
```

이어진 번호 셋을 보내 봐요.

![[62-15_neighbours.svg]]

없는 주문이라 다행이에요. 바뀐 번호가 마침 있는 주문이었다면 남의 주문이 취소됐을 거예요.

## 3. 원인 찾기

두 곳만 보면 돼요. 브라우저의 네트워크 탭에서 **온 글**을 보면 `…345677`이에요. 콘솔에서 읽은 값을 찍으면 `…346000`이에요. 그 사이에 있는 것은 `JSON.parse`뿐이에요.

자바스크립트의 숫자는 코틀린의 `Double`과 같아요. 자리는 64개지만 정수를 하나도 안 빠뜨리고 셀 수 있는 것은 9,007,199,254,740,991까지예요. 그 뒤로는 띄엄띄엄이라 가장 가까운 수로 가요.

> [!quote] 📜 명세 — [MDN · `Number.MAX_SAFE_INTEGER`](https://developer.mozilla.org/en-US/docs/Web/JavaScript/Reference/Global_Objects/Number/MAX_SAFE_INTEGER)
> 배정밀도 소수는 -(2의 53제곱 - 1)에서 2의 53제곱 - 1 사이의 정수만 정확하게 나타내고 견줄 수 있어요. 더 큰 정수에는 `BigInt`를 생각해 보라고 해요.

`external interface`의 `id`를 `Long`으로 바꿔도 소용없어요. 코틀린은 밖에서 온 값의 타입을 적힌 대로 믿을 뿐이라, 들어 있는 것은 이미 바뀐 숫자예요. 거기에 1을 더하면 타깃에 따라 `0`이 되거나 `TypeError`가 나요.

## 4. 고치기

글자는 안 바뀌어요. 받는 쪽은 번호로 계산하지 않으니 글자여도 불편이 없어요.

**코드: 코틀린에서는 `Long`이고, 글로 적을 때만 따옴표가 붙어요**

```kotlin title="OrderView.kt" snippet="_examples/js-lab/orders/src/commonMain/kotlin/orders/OrderView.kt#after"
@Serializable
data class SafeOrderView(
    @Serializable(with = LongAsStringSerializer::class) val id: Long,
    val menu: String,
)

fun safeOrderListJson(orders: List<SafeOrderView>): String =
    Json.encodeToString(orders)
```

**결과: 번호에 따옴표가 생겼어요**

```text fragment
[{"id":"7123456789012345677","menu":"라떼"}]
```

> [!quote] 📜 명세 — [`LongAsStringSerializer` API](https://kotlinlang.org/api/kotlinx.serialization/kotlinx-serialization-core/kotlinx.serialization.builtins/-long-as-string-serializer/)
> `Long`을 글자로 적고 읽어요. 절댓값이 2의 53제곱 - 1을 넘는 수를 바르게 못 읽는 바깥 프로그램, 주로 자바스크립트와 주고받을 때 쓰라고 만들었어요.

### 화면도 코틀린이라면

글을 `JSON.parse`에 맡기지 않고 `Json.decodeFromString`으로 바로 읽으면 번호가 안 바뀌어요. 라이브러리가 글자를 직접 읽어 `Long`을 만들거든요.

**코드: 이미 읽은 객체가 아니라 글을 받아요**

```kotlin title="OrderPage.kt" snippet="_examples/js-lab/orders/src/jsMain/kotlin/orders/OrderPage.kt#kotlin-reader"
/** 글을 코틀린 라이브러리로 바로 읽는다. JSON.parse를 거치지 않는다 */
fun cancelUrlsByKotlin(json: String): List<String> =
    Json.decodeFromString<List<OrderView>>(json)
        .map { "/orders/${it.id}/cancel" }
```

그래도 글자로 보내는 쪽을 권해요. 이 글을 읽는 것이 우리 화면 하나로 끝나지 않으니까요.

> [!warning] 🧪 실험적 · kotlinx.serialization 1.13.0의 `decodeFromDynamic` — [API 문서](https://kotlinlang.org/api/kotlinx.serialization/kotlinx-serialization-json/kotlinx.serialization.json/decode-from-dynamic.html)
> 이미 `JSON.parse`를 거친 객체를 코틀린 클래스로 바꾸는 함수예요. 2의 53제곱 - 1을 넘는 수가 `Long` 자리에 있으면 "정밀도를 잃었을 수 있다"며 `SerializationException`을 던져요. 조용히 틀리는 것보다 나아요.

## 5. 다시 생기지 않게

글자로 바꾸는 날에도 옛 앱은 남아 있어요. 순서를 재 봤어요.

![[62-15_rollout.svg]]

서버부터 바꾸고, 앱의 타입은 다음 판에 바꿔요. 다른 언어로 만든 앱은 따옴표를 만나면 멈출 수 있으니 따로 확인해요.

**코드: 가장 큰 번호까지 왕복해 봐요**

```kotlin title="OrderPageTest.kt" snippet="_examples/js-lab/orders/src/jsTest/kotlin/orders/OrderPageTest.kt#round-trip"
@Test
fun textSurvivesTheBrowser() {
    val orders = listOf(id, Long.MAX_VALUE).map { SafeOrderView(it, "라떼") }
    val expected = orders.map { "/orders/${it.id}/cancel" }
    assertEquals(expected, safeCancelUrls(safeOrderListJson(orders)))
}
```

- **시험 자료**에 `Long.MAX_VALUE`를 넣어요. 번호 1, 2, 3으로는 이 사고가 안 보여요.
- **약속 문서**에 "번호는 글자"라고 적어요. 금액처럼 계산하는 값은 숫자로 두되 2의 53제곱을 넘지 않는지 봐요.

## 6. 확인 문제

1. 금액을 원 단위 `Long`으로 보내요. 이것도 글자로 바꿔야 할까요?
2. 화면 담당이 `JSON.parse`에 되살리기 함수를 넣어 `BigInt(value)`로 바꾸겠대요. 될까요?
3. 데이터베이스의 번호가 아직 5만 번대예요. 지금 고칠 필요가 있을까요?

> [!example]- 🧩 정답과 해설
> 1. 9천조 원을 넘지 않는다면 그대로 둬도 정확해요. 화면에서 더하고 빼는 값이라 숫자가 편해요.
> 2. 그 `value`가 이미 바뀐 숫자라 안 돼요. 원래 글자를 주는 셋째 인자 `context.source`를 쓰면 되는데, 브라우저가 지원하는지 봐야 해요. 글자로 보내는 쪽이 간단해요.
> 3. 하나씩 늘어나는 번호라면 급하지 않아요. 번호 만드는 방식을 바꿀 계획이 있다면 **그 전에** 바꿔요. 바꾼 뒤에는 옛 앱과의 순서를 따져야 해요.

## 7. 핵심 정리

자바스크립트의 숫자는 2의 53제곱까지만 정수를 정확히 세요. 서버의 `Long`이 JSON 글을 지나 `JSON.parse`에 닿는 순간, 큰 번호는 예외 없이 이웃 번호로 바뀌어요. 번호는 계산할 값이 아니니 `LongAsStringSerializer`로 글자로 보내요. 서버를 먼저 바꾸면 옛 코틀린 앱도 그대로 읽어요.

## 이 개념이 쓰이는 코틀린 노트

- [[41-04_JS에서_달라지는_동작]] — 숫자가 한 종류인 까닭
- [[41-03_JS_상호운용]] — 밖에서 온 값을 적힌 대로 믿는 것
- [[36-03_직렬화_세부_설정]] — 칸마다 적는 법을 바꾸기
- [[54-01_소스·바이너리·동작_호환성]] — 쓰는 쪽을 깨지 않고 바꾸기
