---
id: "36-02"
title: kotlinx.serialization 기초
part: "[[36-00_직렬화_지도]]"
type: concept
level: 2
scope: platform
platforms: [common, jvm]
stability: stable
prereq:
  - "[[36-01_직렬화_개념]]"
  - "[[08-03_첫_Gradle_프로젝트]]"
related:
  - "[[19-01_예외_처리_기초]]"
  - "[[13-06_data_class]]"
aliases: [kotlinx.serialization, "@Serializable", encodeToString, decodeFromString, SerializationException, MissingFieldException]
examples:
  - _examples/serialization/build.gradle.kts
  - _examples/serialization/src/commonMain/kotlin/ser/Orders.kt
  - _examples/serialization/src/commonTest/kotlin/ser/OrdersTest.kt
  - _examples/serialization/src/jvmMain/kotlin/ser/OrderFiles.kt
  - _examples/serialization/src/compileErrors/kotlin/ser/NoSerializer.kt
exercises: [36-serialization]
sources:
  - kotlin-docs:serialization-get-started
  - kotlin-docs:serialization-classes
  - repo:kotlinx-serialization
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/serialization]
---

# 36-02. kotlinx.serialization 기초 — 읽기는 실패할 수 있는 일이에요

> **한 줄 요약**: 클래스에 `@Serializable`을 붙이고 `Json.encodeToString`과 `Json.decodeFromString`을 불러요. 읽을 때는 **네 가지로 실패할 수 있으니** 그 자리에서 다뤄요.

![[36-02_two-parts.svg]]

- 플러그인과 라이브러리, **둘 다** 더해요.
- 안에 든 클래스에도 `@Serializable`이 있어야 해요.
- 밖에서 온 글을 읽는 자리에서 **실패를 값으로** 바꿔요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[36-01_직렬화_개념|직렬화 개념]]에서 무엇이 건너가고 무엇이 사라지는지 봤어요.
> **이 노트**는 프로젝트에 더하고, 적고, 읽고, 실패를 다루는 데까지예요.
> **다음**은 [[36-03_직렬화_세부_설정|직렬화 세부 설정]]이에요. 이름이 다르거나 버전이 다른 글을 읽어요.
>
> 이 노트의 목표
> 1. 새 프로젝트에 직렬화를 설정할 수 있어요.
> 2. 안에 목록과 다른 클래스가 든 객체를 적고 읽을 수 있어요.
> 3. 역직렬화가 실패하는 네 가지를 구별하고 다룰 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 2

## 1. 왜 필요할까

주문이 서버에 도착해요. 주문 안에는 품목이 여럿이고, 품목에는 메뉴와 수량이 있어요. 손으로 만들면 중괄호 안의 대괄호 안의 중괄호를 맞추느라 하루가 가요.

읽는 쪽은 더해요. 이름이 빠졌을 때, 수량 자리에 글자가 왔을 때를 다 확인해야 해요. 이 노트에서는 그 일을 맡기고, **맡긴 일이 실패했을 때**에 집중해요.

## 2. 직관

입국 심사대를 떠올려요. 심사관은 서류의 칸을 차례로 봐요. 꼭 있어야 할 칸이 비었거나, 숫자 칸에 글자가 있거나, 처음 보는 칸이 있으면 돌려보내요.

심사를 지난 사람은 안에서 다시 검사받지 않아요. 문에서 꼼꼼하면 안이 편해요.

> [!tip] 🧩 비유가 깨지는 지점
> 심사관은 서류가 **진짜인지**도 봐요. 직렬화 라이브러리는 모양만 봐요. "수량 9999잔"은 모양이 맞으니 지나가요. 뜻이 맞는지는 우리가 확인해요.

## 3. 정확한 정의

설정은 두 줄이에요.

**코드: `build.gradle.kts`에 플러그인과 라이브러리를 더해요.**

```kotlin fragment
plugins { kotlin("plugin.serialization") version "2.5.0" }

dependencies { implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0") }
```

플러그인의 버전은 **코틀린과 같게** 맞춰요. 라이브러리의 버전은 따로 올라가요.

그대로 적고 읽을 수 있는 타입은 이래요.

| 타입 | JSON에서 |
|---|---|
| `Int`, `Double`, `Boolean` | 숫자, `true`/`false` |
| `String`, `enum` | 따옴표 글자 |
| `List`, `Set` | 배열 |
| `Map` | 객체. 열쇠는 글자, 숫자, `enum`처럼 값 하나여야 해요 |
| `Pair`, `Duration`, `Instant`, `Uuid` | 라이브러리가 미리 정해 뒀어요 |
| `@Serializable`이 붙은 클래스 | 객체 |

클래스에서는 값을 실제로 담는 프로퍼티만 적어요. `get()`으로 셈하는 프로퍼티나 `by`로 맡긴 프로퍼티는 빠져요.

## 4. 가장 작은 예제

**코드: 주문과 품목이에요.**

```kotlin title="Orders.kt" snippet="_examples/serialization/src/commonMain/kotlin/ser/Orders.kt#types"
@Serializable
data class OrderItem(val menu: String, val count: Int) {
    init {
        require(count > 0) { "수량은 1부터예요: $count" }
    }
}

@Serializable
data class Order(val number: Int, val items: List<OrderItem>, val memo: String?)
```

**코드: 적는 함수와 읽는 함수예요.**

```kotlin title="Orders.kt" snippet="_examples/serialization/src/commonMain/kotlin/ser/Orders.kt#both-ways"
fun Order.toJson(): String = Json.encodeToString(this)

fun orderOf(text: String): Order = Json.decodeFromString(text)
```

`decodeFromString`에 타입을 적지 않아도 돼요. 돌려줄 타입이 `Order`라 컴파일러가 알아요.

**코드: 안에 든 목록까지 한 번에 오가요.**

```kotlin title="OrdersTest.kt" snippet="_examples/serialization/src/commonTest/kotlin/ser/OrdersTest.kt#nested"
val order = Order(7, listOf(OrderItem("라테", 2)), memo = null)

assertEquals("""{"number":7,"items":[{"menu":"라테","count":2}],"memo":null}""", order.toJson())
assertEquals(order, orderOf(order.toJson()))
```

## 5. 실행 과정 따라가기

글이 객체가 되려면 네 단계를 지나요.

![[36-02_decode.svg]]

마지막 단계가 중요해요. 역직렬화도 `init` 블록을 실행해요. 그래서 4절에서 적은 **"수량은 1부터"** 라는 규칙이 밖에서 온 글에도 지켜져요.

**코드: 모양은 맞지만 규칙에 어긋난 글이에요.**

```kotlin title="OrdersTest.kt" snippet="_examples/serialization/src/commonTest/kotlin/ser/OrdersTest.kt#init"
val noCount = """{"number": 7, "items": [{"menu": "라테", "count": 0}], "memo": null}"""

val problem = assertFailsWith<IllegalArgumentException> { orderOf(noCount) }
assertEquals("수량은 1부터예요: 0", problem.message)
```

나머지 실패는 라이브러리가 알려 줘요.

![[36-02_failures.svg]]

오류 글에는 `$.items[0].count`처럼 **어디가 틀렸는지**가 적혀 있어요. `$`는 글의 맨 바깥이에요.

## 6. 내부에서는

`@Serializable`은 표시일 뿐이에요. 컴파일러 플러그인이 그 표시를 보고 `Order.serializer()`라는 함수를 만들어 둬요. `encodeToString(order)`는 그 함수를 불러 직렬화기를 얻어요.

플러그인은 안에 든 타입도 확인해요.

**코드: 주소에 표시를 빠뜨렸어요.**

```kotlin title="NoSerializer.kt" snippet="_examples/serialization/src/compileErrors/kotlin/ser/NoSerializer.kt#nested"
class Address(val street: String)

@Serializable
class Delivery(val menu: String, val to: Address) // ❌ 컴파일 오류(SERIALIZER_NOT_FOUND)
```

그런데 **바깥 클래스**에 빠뜨리면 컴파일러가 잡지 못해요.

**코드: 컴파일은 되고 실행하면 실패해요.**

```kotlin title="OrderFilesTest.kt" snippet="_examples/serialization/src/jvmTest/kotlin/ser/OrderFilesTest.kt#plain"
class Visitor(val name: String)

assertFailsWith<SerializationException> { Json.encodeToString(Visitor("하나")) }
```

## 7. 다른 개념과의 관계

- **[[13-06_data_class|data class]]**: 꼭 `data class`여야 하는 것은 아니에요. 다만 왕복한 뒤 `==`로 견줄 수 있어 테스트가 쉬워요.
- **[[19-01_예외_처리_기초|예외]]**: `SerializationException`은 `IllegalArgumentException`의 하위 타입이에요.
- **[[35-04_표준_라이브러리의_입출력|파일 입출력]]**: 글로 바꿨으니 파일에 쓰는 것은 한 줄이에요.

**코드: 주문 목록을 파일에 남겨요.**

```kotlin title="OrderFiles.kt" snippet="_examples/serialization/src/jvmMain/kotlin/ser/OrderFiles.kt#file"
fun saveOrders(file: Path, orders: List<Order>) = file.writeText(Json.encodeToString(orders))

fun loadOrders(file: Path): List<Order> = Json.decodeFromString(file.readText())
```

## 8. 실전 판단 기준과 대안

실패를 어디서 다룰지 정해요.

| 어디서 온 글인가요? | 실패하면 |
|---|---|
| 손님이나 다른 회사의 서버 | 흔한 일이에요. 값으로 바꿔 거절해요 |
| 우리 앱이 저장한 파일 | 버전이 바뀐 것이에요. 기본값을 넣거나 옮겨 적어요 |
| 코드에 함께 넣어 둔 파일 | 우리 실수예요. 예외로 바로 멈춰요 |

**코드: 문 앞에서 한 번만 잡아요.**

```kotlin title="Orders.kt" snippet="_examples/serialization/src/commonMain/kotlin/ser/Orders.kt#receive"
sealed interface Received {
    data class Accepted(val order: Order) : Received
    data object Rejected : Received
}

fun receive(text: String): Received =
    try {
        Received.Accepted(orderOf(text))
    } catch (problem: IllegalArgumentException) {
        Received.Rejected
    }
```

`IllegalArgumentException`을 잡으면 라이브러리의 실패와 `require`의 실패를 함께 잡을 수 있어요.

## 9. 흔한 오해와 실패 사례

**오해 1 — "`String?`이면 빠져도 된다."** 물음표는 `null`이 **올 수 있다**는 뜻이에요. 글에 이름이 아예 없으면 실패해요. 빠져도 되게 하려면 기본값을 적어요. [[36-03_직렬화_세부_설정|36-03]]에서 봐요.

**오해 2 — "`listOf(1, "가")`도 적을 수 있다."** 타입이 `List<Any>`가 돼서 실행할 때 실패해요. 라이브러리는 `Any`를 어떻게 적을지 몰라요.

> [!warning] ⚠️ 함정: 숫자 자리의 따옴표는 봐줘요
> `"count": "2"`는 `Int`로 읽혀요. 거꾸로 `String` 자리에 `3`이 오면 실패해요. 한쪽만 되니 테스트는 **양쪽 모두** 실제 서버가 보낸 글로 해요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: `Json` 객체는 하나를 만들어 계속 써요. 기본 설정이면 `Json`을 그대로 써요.
- **안전성**: 오류 글에는 **받은 글이 그대로** 들어 있어요. 이름과 전화번호가 로그에 남을 수 있으니 통째로 적지 않아요.
- **유지보수**: 실제로 주고받는 글 하나를 파일로 두고 테스트에서 읽어요. 이름을 무심코 바꾸면 그 테스트가 알려 줘요.

## 11. 확인 문제

1. `kotlin("plugin.serialization")` 줄을 빠뜨렸어요. 언제, 어떤 모습으로 알게 될까요?
2. `{"number": 7, "items": [], "memo": null, "table": 3}`을 `Order`로 읽으면 어떻게 되나요?
3. `Order`에 `val total: Int get() = items.sumOf { it.count }`를 더했어요. JSON에 `total`이 생길까요?
4. `receive`가 실패를 죄다 `Rejected`로 바꿔요. 무엇이 아쉬울까요?

> [!example]- 🧩 정답과 해설
> 1. 컴파일은 돼요. 실행해서 적는 순간 "직렬화기를 찾을 수 없다"는 `SerializationException`이 나요.
> 2. `table`은 모르는 이름이라 실패해요. 무시하게 만드는 법은 다음 노트에 있어요.
> 3. 안 생겨요. 값을 담아 두지 않고 셈하는 프로퍼티예요.
> 4. 까닭이 사라져요. 부르는 쪽에는 짧은 까닭을, 로그에는 틀린 자리를 남기면 좋아요. 받은 글 전체는 남기지 않아요.

## 12. 핵심 정리

플러그인은 적고 읽는 코드를 만들고 라이브러리는 JSON을 다뤄요. 안에 든 클래스까지 `@Serializable`이 필요해요. 읽을 때는 이름, 타입, 빠진 값, `init`의 순서로 확인하고, 어긋나면 `IllegalArgumentException`이에요. 밖에서 온 글은 문 앞에서 한 번 잡아 값으로 바꿔요.

## 이 개념이 쓰이는 코틀린 노트

- [[36-03_직렬화_세부_설정]] — 이름과 기본값, 너그러움 정하기
- [[36-04_다형성_직렬화]] — 결제처럼 갈래가 있는 타입
- [[58-05_Ktor_콘텐츠_협상과_직렬화]] — 서버에서 주고받기
