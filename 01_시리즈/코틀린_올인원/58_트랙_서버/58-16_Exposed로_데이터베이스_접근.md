---
id: "58-16"
title: Exposed로 데이터베이스 접근
part: "[[58-00_트랙_서버_지도]]"
type: concept
level: 3
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[21-02_타입_안전한_빌더]]"
  - "[[14-07_위임_프로퍼티]]"
  - "[[58-03_Ktor_개요]]"
related:
  - "[[58-14_JPA_엔티티_설계_함정]]"
  - "[[58-17_JDBC·R2DBC와_코루틴]]"
  - "[[21-04_DSL_설계와_실제_사례]]"
aliases: [Exposed, Exposed DSL, Exposed DAO, SchemaUtils, IntIdTable, 타입 안전한 SQL]
examples:
  - _examples/server-lab/exposed/src/main/kotlin/cafe/Tables.kt
  - _examples/server-lab/exposed/src/main/kotlin/cafe/OrderBook.kt
  - _examples/server-lab/exposed/src/test/kotlin/cafe/ExposedTrapsTest.kt
sources:
  - exposed-docs:about
  - exposed-docs:transactions
  - exposed-docs:migrations
  - exposed-docs:migration-1-0
  - exposed-docs:spring-boot
  - exposed-docs:whats-new-160
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/server]
---

# 58-16. Exposed로 데이터베이스 접근 — SQL을 닮은 코틀린 코드

> **한 줄 요약**: Exposed는 표를 코틀린 객체로 적고, SQL을 **타입이 있는 코드**로 쓰게 해 줘요. 무엇이 데이터베이스로 나가는지는 여전히 눈에 보여요.

![[58-16_flow.svg]]

- 표는 `object`, 칸은 타입이 있는 프로퍼티예요.
- 조회와 저장은 `transaction { }` 안에서만 돼요.
- 그 블록은 실패하면 다시 돌아요. 다른 일을 섞지 않아요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[58-14_JPA_엔티티_설계_함정|JPA]]가 객체 뒤에 표를 숨기면서 생기는 함정을 봤어요.
> **이 노트**는 반대로 표를 앞에 드러내는 JetBrains의 라이브러리 Exposed를 써요.
> **다음**은 그 아래에서 연결과 스레드가 어떻게 기다리는지 보는 [[58-17_JDBC·R2DBC와_코루틴|JDBC와 R2DBC]]예요.
>
> 이 노트의 목표
> 1. 표를 적고 저장, 조회, 집계를 코드로 할 수 있어요.
> 2. `transaction` 블록이 언제 다시 도는지 말할 수 있어요.
> 3. JPA, Exposed, JDBC 가운데 고르고 까닭을 댈 수 있어요.
>
> 읽는 시간 약 15분 · 회독 레벨 3

## 1. 왜 필요할까

관계형 데이터베이스는 엑셀 같은 **표**에 데이터를 둬요. 표에 묻는 말이 SQL이에요. `select menu from orders where cups >= 2`는 "두 잔 이상인 주문의 메뉴를 줘요"예요.

코틀린에서 SQL은 그냥 글이에요. `cups`를 `cup`으로 적어도 컴파일돼요. 손님이 그 주소를 처음 부를 때 터져요. 숫자 칸을 `getString`으로 읽어도 아무도 말리지 않아요.

JPA는 SQL을 숨겨서 이 문제를 풀어요. 대신 언제 무엇이 나가는지 짐작해야 해요. SQL은 그대로 보면서 타입만 얻고 싶을 때 Exposed를 써요.

## 2. 직관

식당의 주문 종이와 같아요. 빈 종이에 글로 적으면 "라떼 두게"처럼 주방이 못 읽는 말이 나와요. 칸이 인쇄된 종이라면 메뉴 칸과 수량 칸이 있고, 수량 칸에는 숫자만 들어가요. 그래도 주방에 가는 것은 같은 종이예요.

> [!tip] 🧩 비유가 깨지는 지점
> 칸이 맞아도 주방에 재료가 없을 수 있어요. 진짜 표에 그 칸이 있는지는 컴파일러가 몰라요. 표와 코드를 맞추는 일은 따로 해요.

## 3. 정확한 정의

![[58-16_two.svg]]

> [!info] 🖥️ 플랫폼: JVM — [Exposed 문서, 소개](https://www.jetbrains.com/help/exposed/about.html)
> Exposed는 데이터베이스 드라이버 위에 놓이는 가벼운 라이브러리예요. SQL을 닮은 DSL과 객체를 다루는 DAO가 있고, 막는 방식인 JDBC와 막지 않는 방식인 R2DBC를 모두 지원해요.

> [!note] 🕰️ Exposed 1.0부터 — [옮겨 가는 안내](https://www.jetbrains.com/help/exposed/migration-guide-1-0-0.html)
> 2026년 1월의 1.0부터 패키지 이름이 `org.jetbrains.exposed.v1`로 시작해요. `org.jetbrains.exposed.sql`로 시작하는 예제는 그보다 앞의 글이에요.

## 4. 가장 작은 예제

**코드: 손님 표와 주문 표예요. `IntIdTable`이 번호 칸을 만들어 줘요.**

```kotlin title="Tables.kt" snippet="_examples/server-lab/exposed/src/main/kotlin/cafe/Tables.kt#tables"
object Guests : IntIdTable("guests") {
    val name = varchar("name", length = 50)
}

object Orders : IntIdTable("orders") {
    val menu = varchar("menu", length = 50)
    val cups = integer("cups")
    val memo = varchar("memo", length = 200).nullable()
    val guest = reference("guest_id", Guests)
}
```

`nullable()`을 붙인 `memo`만 `String?`이에요. 나머지는 null을 넣으려 하면 컴파일되지 않아요.

**코드: 주문을 넣고 새 번호를 받아요.**

```kotlin title="OrderBook.kt" snippet="_examples/server-lab/exposed/src/main/kotlin/cafe/OrderBook.kt#place"
fun place(guestId: Int, line: OrderLine): Int = transaction(database) {
    val id = Orders.insertAndGetId {
        it[menu] = line.menu
        it[cups] = line.cups
        it[memo] = line.memo
        it[guest] = guestId
    }
    id.value
}
```

`it[cups] = "두 잔"`이라고 적으면 컴파일 오류예요. `cups`가 `Column<Int>`라서요.

## 5. 실행 과정 따라가기

**코드: 조건을 적고, 돌아온 줄을 우리 클래스로 바꿔요.**

```kotlin title="OrderBook.kt" snippet="_examples/server-lab/exposed/src/main/kotlin/cafe/OrderBook.kt#find"
fun bigOrders(atLeast: Int): List<OrderLine> = transaction(database) {
    Orders.selectAll()
        .where { Orders.cups greaterEq atLeast }
        .map { row ->
            OrderLine(row[Orders.menu], row[Orders.cups], row[Orders.memo])
        }
}
```

`greaterEq`는 [[12-03_지역_함수·infix·tailrec|infix 함수]]예요. 코틀린의 `>=`는 참과 거짓을 돌려줘야 해서 SQL의 조건을 만드는 데 쓸 수 없어요.

**코드: 정말 무엇이 나갔는지 받아 적어 봤어요.**

```kotlin title="OrderBookTest.kt" snippet="_examples/server-lab/exposed/src/test/kotlin/cafe/OrderBookTest.kt#sql"
@Test
fun theSqlLooksLikeTheCode() {
    val sent = database.sqlOf {
        Orders.select(Orders.menu).where { Orders.cups greaterEq 2 }.toList()
    }
    assertEquals(
        "SELECT ORDERS.MENU FROM ORDERS WHERE ORDERS.CUPS >= 2",
        sent.single(),
    )
}
```

### 표 둘을 이어서 세기

**코드: 손님마다 몇 잔을 마셨는지 데이터베이스가 세게 해요.**

```kotlin title="OrderBook.kt" snippet="_examples/server-lab/exposed/src/main/kotlin/cafe/OrderBook.kt#join"
fun cupsByGuest(): Map<String, Int> = transaction(database) {
    val total = Orders.cups.sum()
    (Orders innerJoin Guests)
        .select(Guests.name, total)
        .groupBy(Guests.name)
        .associate { row -> row[Guests.name] to (row[total] ?: 0) }
}
```

`total`은 `Int?`예요. 더할 줄이 하나도 없으면 SQL의 합은 null이기 때문이에요. Exposed가 그 사실을 타입에 옮겨 놨어요.

### 고치기

**코드: 읽어 와서 더하지 않고, 데이터베이스에 한 잔 더하라고 해요.**

```kotlin title="OrderBook.kt" snippet="_examples/server-lab/exposed/src/main/kotlin/cafe/OrderBook.kt#update"
fun addCup(orderId: Int): Boolean = transaction(database) {
    val changed = Orders.update({ Orders.id eq orderId }) {
        it.update(cups, cups + 1)
    }
    changed == 1
}
```

두 사람이 동시에 눌러도 둘 다 더해져요. 읽고 더해서 쓰면 [[32-01_코루틴의_경쟁_조건|한쪽이 사라질 수 있어요]].

## 6. 내부에서는

### 조회식은 아직 조회가 아니에요

**코드: 블록 밖으로 들고 나온 조회식은 못 써요.**

```kotlin title="ExposedTrapsTest.kt" snippet="_examples/server-lab/exposed/src/test/kotlin/cafe/ExposedTrapsTest.kt#lazy"
@Test
fun aQueryDoesNotRunUntilItIsRead() {
    val query = transaction(database) { Orders.selectAll() }

    val failure = assertFailsWith<IllegalStateException> { query.toList() }
    assertEquals("No transaction in context.", failure.message)
}
```

`selectAll()`은 무엇을 물을지 적은 종이예요. 처음 **읽을 때** 데이터베이스로 가요. [[18-09_시퀀스와_지연_평가|시퀀스]]처럼 미뤄 두는 거예요. 블록 안에서 `map`이나 `toList`로 값을 꺼내서 나와요.

### 블록이 다시 도는 까닭

![[58-16_retry.svg]]

**코드: 편지를 한 통만 보내려 했는데 세 통이 나갔어요.**

```kotlin title="ExposedTrapsTest.kt" snippet="_examples/server-lab/exposed/src/test/kotlin/cafe/ExposedTrapsTest.kt#retry"
@Test
fun aFailedBlockRunsThreeTimes() {
    var lettersSent = 0
    assertFailsWith<SQLException> {
        transaction(database) {
            lettersSent++   // 편지를 보낸다고 하자
            exec("insert into nowhere values (1)")
        }
    }
    assertEquals(3, lettersSent)
}
```

연결이 잠깐 끊기는 일은 흔하니 다시 해 보는 거예요. 블록 첫 줄에 `maxAttempts = 1`을 적으면 한 번만 돌아요. SQL 예외에만 그렇게 해요. 우리가 던진 예외는 한 번에 되돌리고 끝나요.

## 7. 다른 개념과의 관계

- **[[14-07_위임_프로퍼티|위임 프로퍼티]]**: DAO의 `var cups by Orders.cups`가 이 문법이에요.
- **[[21-04_DSL_설계와_실제_사례|DSL 설계]]**: 수신 객체와 infix 함수를 실제로 쓴 큰 예예요.
- **[[53-07_코틀린으로_표현하는_아키텍처|아키텍처]]**: `ResultRow`는 저장 층 밖으로 내보내지 않아요. `OrderLine`으로 바꿔서 줘요.

## 8. 실전 판단 기준과 대안

![[58-16_choose.svg]]

### DAO도 쓸까?

**코드: 같은 표 위에 객체를 얹어요.**

```kotlin title="Entities.kt" snippet="_examples/server-lab/exposed/src/main/kotlin/cafe/Entities.kt#dao"
class Guest(id: EntityID<Int>) : IntEntity(id) {
    companion object : IntEntityClass<Guest>(Guests)

    var name by Guests.name
}

class CafeOrder(id: EntityID<Int>) : IntEntity(id) {
    companion object : IntEntityClass<CafeOrder>(Orders)

    var menu by Orders.menu
    var cups by Orders.cups
    var guest by Guest referencedOn Orders.guest
}
```

`CafeOrder[id].cups = 7`이라고 쓰면 블록이 끝날 때 `UPDATE`가 나가요. 편하지만 JPA처럼 연관을 읽을 때 조심해야 해요.

![[58-16_ask.svg]]

**코드: 주문 둘과 손님 둘이에요. 나간 조회를 셌어요.**

```kotlin title="ExposedTrapsTest.kt" snippet="_examples/server-lab/exposed/src/test/kotlin/cafe/ExposedTrapsTest.kt#n-plus-one"
@Test
fun askingEachGuestOneByOne() {
    listOf("멩", "이").forEach { name ->
        val guest = database.addGuest(name)
        book.place(guest, OrderLine("라테", 1, memo = null))
    }
    val oneByOne = database.sqlOf {
        CafeOrder.all().forEach { it.guest.name }
    }
    val together = database.sqlOf {
        CafeOrder.all().with(CafeOrder::guest).forEach { it.guest.name }
    }
    assertEquals(3, oneByOne.size)   // 주문 1번, 손님 2번
    assertEquals(2, together.size)
}
```

### 표를 만들고 바꾸는 일

`SchemaUtils.create(Orders)`는 테스트와 연습에 써요. 운영하는 표는 바꾼 기록이 남아야 해요. Exposed가 차이를 SQL 파일로 만들어 주지만 **실행은 하지 않아요**. Flyway 같은 도구에 맡기고, 만들어진 파일에 `DROP`이 있는지 사람이 봐요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 안쪽 transaction이 따로 되돌려질 줄 알아요
> 기본 설정에서 안쪽 블록은 바깥 것을 **함께 써요**. 안쪽의 예외를 잡아 버리면 안쪽에서 넣은 줄이 그대로 남아요.

**코드: 쿠폰이 지났는데 쿠폰 커피가 주문됐어요.**

```kotlin title="ExposedTrapsTest.kt" snippet="_examples/server-lab/exposed/src/test/kotlin/cafe/ExposedTrapsTest.kt#nested"
@Test
fun aFailedInnerBlockLeavesItsRows() {
    transaction(database) {
        insertOrder("라테")
        runCatching {
            transaction(database) {
                insertOrder("쿠폰 커피")
                error("쿠폰이 지났어요")
            }
        }
    }
    val menus = book.bigOrders(atLeast = 0).map { it.menu }
    assertEquals(listOf("라테", "쿠폰 커피"), menus)
}
```

따로 되돌리려면 `database.useNestedTransactions = true`를 켜요. 그 전에 확인할 것을 저장보다 앞에 두면 대개 필요 없어요.

- **"컴파일되면 저장된다"**: `it[menu]`를 빠뜨려도 컴파일돼요. 표의 `NOT NULL`이 실행할 때 막아요.
- **"읽은 줄에는 칸이 다 있다"**: `select(Orders.menu)`로 읽고 `row[Orders.cups]`를 꺼내면 예외예요. 고른 칸만 들어 있어요.
- **"`suspend` 함수에서 `transaction`을 불러도 된다"**: 불리지만 스레드를 막아요. [[58-17_JDBC·R2DBC와_코루틴|다음 노트]]에서 다뤄요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: `selectAll()`은 칸을 다 읽어요. 긴 글이 든 칸이 있으면 `select(…)`로 필요한 것만 읽어요.
- **안전성**: 값은 따옴표를 처리해서 넣어 줘요. `exec("…")`에 글을 이어 붙이면 그 보호가 없어요.
- **유지보수**: 라이브러리 버전은 한곳에서 맞춰요. 스프링 부트 4에는 전용 스타터가 있고, 부트의 트랜잭션 설정을 하나 빼야 한다고 문서가 안내해요.

> [!warning] 🧪 실험적 · Exposed 1.6 — [1.6.0의 새 기능](https://www.jetbrains.com/help/exposed/whats-new-160.html)
> R2DBC 위에서 쓰는 DAO는 실험적이에요. R2DBC의 DSL은 정식이에요.

> [!note]- 🔎 이 노트에서 확인한 방법
> Exposed 1.6.2, H2 2.5, 코틀린 2.5.0, JDK 21에서 테스트로 돌렸어요. 컴파일 오류 넷은 따로 컴파일해서 봤어요. 스프링 스타터와 마이그레이션 도구는 돌리지 않고 문서로 확인했어요.

## 11. 확인 문제

1. `transaction { Orders.selectAll() }`을 돌려받아 화면에 뿌리려 했더니 예외가 나요. 어디를 고칠까요?
2. 주문을 저장한 뒤 결제 회사에 요청하는 코드를 같은 `transaction` 안에 뒀어요. 무엇이 걱정될까요?
3. `row[total] ?: 0`에서 `?: 0`을 지우면 어떻게 될까요?
4. 팀이 스프링과 JPA를 잘 쓰고 있어요. 통계 화면의 SQL이 복잡해졌어요. 모두 Exposed로 바꿀까요?

> [!example]- 🧩 정답과 해설
> 1. 블록 안에서 `map { … }`이나 `toList()`로 꺼내요. 화면에 줄 것이라면 `OrderLine` 같은 클래스로 바꿔서 나와요.
> 2. SQL이 실패해 블록이 다시 돌면 결제 요청도 다시 나가요. 결제를 기다리는 동안 연결도 쥐고 있어요. 블록 밖으로 빼요.
> 3. 컴파일되지 않아요. `Map<String, Int>`에 `Int?`를 넣을 수 없어요.
> 4. 아니요. 그 화면만 JDBC나 Exposed로 써요. 익숙한 곳까지 바꾸는 값이 더 커요.

## 12. 핵심 정리

Exposed는 표를 `object`로 적고 SQL을 타입 있는 코드로 쓰게 해요. 조회식은 읽을 때 나가니 `transaction` 안에서 값을 꺼내요. 그 블록은 SQL이 실패하면 세 번까지 돌아서 데이터베이스 일만 둬야 해요. 안쪽 블록은 바깥과 한 몸이에요. DAO는 편하지만 연관을 읽을 때 조회 수를 봐요.

## 이 개념이 쓰이는 코틀린 노트

- [[58-17_JDBC·R2DBC와_코루틴]] — 연결 풀과 코루틴, R2DBC로 바꾸기
- [[58-19_서버_관측_가능성]] — 나간 조회를 기록하고 세기
