---
id: "58-17"
title: JDBC·R2DBC와 코루틴
part: "[[58-00_트랙_서버_지도]]"
type: concept
level: 3
scope: platform
platforms: [jvm]
stability: stable
prereq:
  - "[[26-02_디스패처와_withContext]]"
  - "[[34-03_블로킹_코드와_입출력_다루기]]"
  - "[[19-04_자원_관리와_use]]"
related:
  - "[[58-16_Exposed로_데이터베이스_접근]]"
  - "[[58-12_스프링의_코루틴_지원]]"
  - "[[57-01_성능_문제_해결]]"
aliases: [JDBC, R2DBC, 연결 풀, 커넥션 풀, HikariCP, SQL 인젝션]
examples:
  - _examples/server-lab/database/src/main/kotlin/cafe/OrderStore.kt
  - _examples/server-lab/database/src/main/kotlin/cafe/ReactiveStore.kt
  - _examples/server-lab/database/src/test/kotlin/cafe/OrderStoreTest.kt
sources:
  - coroutines-api:Dispatchers.IO
  - coroutines-api:limitedParallelism
  - hikaricp:pool-sizing
  - r2dbc-docs:home
  - spring-docs:r2dbc
  - exposed-docs:transactions
checked_kotlin: "2.5.0"
checked_on: 2026-12-24
status: review
tags: [kotlin/server]
---

# 58-17. JDBC·R2DBC와 코루틴 — 진짜 줄은 연결 앞에 있어요

> **한 줄 요약**: 코루틴을 아무리 많이 띄워도 데이터베이스는 **연결 수만큼만** 일해요. JDBC는 연결 수에 맞춘 줄을 따로 두고 부르고, R2DBC는 드라이버와 쓸 까닭을 확인하고 골라요.

![[58-17_line.svg]]

- 연결은 비싸서 몇 개를 만들어 두고 돌려써요.
- JDBC 조회는 `limitedParallelism(연결 수)`에서 불러요.
- R2DBC는 스레드를 아끼지만 연결은 똑같이 써요.

> [!abstract] 🧭 이 노트의 자리
> **앞에서** [[58-16_Exposed로_데이터베이스_접근|Exposed]]로 표를 다뤘어요. 그 아래에는 JDBC나 R2DBC가 있어요.
> **이 노트**는 한 층 내려가서 코루틴 서버가 데이터베이스를 기다리는 방법을 재 봐요.
> **다음**은 다른 서버 프레임워크들을 둘러보는 [[58-18_그_밖의_서버_프레임워크|그 밖의 프레임워크]]예요.
>
> 이 노트의 목표
> 1. 연결 풀의 크기와 디스패처의 크기를 함께 정할 수 있어요.
> 2. 취소, 두 번 빌리기, 글 이어 붙이기의 함정을 피할 수 있어요.
> 3. R2DBC로 갈지 재 보고 정할 수 있어요.
>
> 읽는 시간 약 18분 · 회독 레벨 3

## 1. 왜 필요할까

Ktor 서버를 코루틴으로 잘 만들었어요. 손님이 몰리자 느려졌어요. CPU는 놀고 있고, 스레드도 모자라지 않아 보여요. 로그에는 "Connection is not available"이 찍혀요.

데이터베이스 드라이버인 JDBC는 1997년에 나왔고 **막는** 방식이에요. 코루틴 안에서 그냥 부르면 스레드가 묶여요. 그런데 스레드를 풀어도 여전히 느려요. 줄이 다른 곳에 있기 때문이에요.

## 2. 직관

은행에 창구가 네 개 있어요. 대기 의자를 백 개에서 천 개로 늘려도 일이 끝나는 빠르기는 같아요. 의자가 코루틴이고, 창구가 데이터베이스 연결이에요.

창구 앞에 서서 기다리는 사람이 건물의 복도까지 막으면 다른 볼일도 못 봐요. 번호표를 뽑고 의자에 앉으면 복도가 비어요. 이 노트에서 하는 일은 거의 **복도를 비우는 일**이에요.

> [!tip] 🧩 비유가 깨지는 지점
> 창구를 늘리면 은행은 빨라져요. 데이터베이스의 연결은 안에서 CPU와 디스크를 나눠 써요. 어느 수를 넘으면 늘릴수록 느려져요.

## 3. 정확한 정의

![[58-17_two.svg]]

- **JDBC**: 자바의 표준 방식이에요. 답이 올 때까지 스레드가 기다려요.
- **R2DBC**: 리액티브 방식의 규격이에요. [[34-02_리액티브_라이브러리_연동|`Publisher`]]를 돌려주니 `suspend`와 `Flow`로 바꿔 써요.
- **연결 풀**: 미리 만든 연결을 빌려주고 돌려받는 곳이에요. JDBC에서는 HikariCP를 많이 써요.

## 4. 가장 작은 예제

**코드: JDBC의 맨 얼굴이에요. 물음표 자리에 값을 따로 넣어요.**

```kotlin title="OrderStore.kt" snippet="_examples/server-lab/database/src/main/kotlin/cafe/OrderStore.kt#query"
fun Connection.ordersOf(menu: String): List<Order> =
    prepareStatement("select menu, cups, memo from orders where menu = ?")
        .use { statement ->
            statement.setString(1, menu)
            statement.executeQuery().use { rows ->
                buildList { while (rows.next()) add(rows.toOrder()) }
            }
        }

private fun ResultSet.toOrder() =
    Order(getString("menu"), getInt("cups"), getString("memo"))
```

연결, 문장, 결과 셋 다 닫아야 해서 [[19-04_자원_관리와_use|`use`]]가 잘 어울려요. `getString`은 null을 돌려줄 수 있는데 자바 함수라 [[40-04_코틀린에서_자바_호출하기|컴파일러가 모르니]] 받는 쪽의 타입을 잘 적어요.

**코드: 풀을 만들어요. 몇 개까지, 얼마나 기다릴지를 정해요.**

```kotlin title="OrderStore.kt" snippet="_examples/server-lab/database/src/main/kotlin/cafe/OrderStore.kt#pool"
fun openPool(url: String, size: Int, patience: Duration = 30.seconds) =
    HikariDataSource(HikariConfig().apply {
        jdbcUrl = url
        maximumPoolSize = size
        connectionTimeout = patience.inWholeMilliseconds
    })
```

## 5. 실행 과정 따라가기

### 풀이 모자라면

연결 네 개에 200ms짜리 조회 스무 개를 한꺼번에 보냈어요. 300ms까지만 기다리게 했더니 많은 요청이 빈손으로 돌아왔어요.

**코드: 위는 모두 몰려가고, 아래는 네 개씩만 보내요.**

```kotlin title="OrderStoreTest.kt" snippet="_examples/server-lab/database/src/test/kotlin/cafe/OrderStoreTest.kt#impatient"
@Test
fun tooManyAsksGetNoConnection(): Unit = runBlocking {
    val answers = coroutineScope {
        List(20) {
            async(Dispatchers.IO) {
                runCatching { pool.connection.use { it.slowQuery(200) } }
            }
        }.awaitAll()
    }
    val refused = answers.mapNotNull { it.exceptionOrNull() }
    assertTrue(refused.isNotEmpty())
    assertTrue(refused.all { it is SQLTransientConnectionException })
}

@Test
fun aLaneMakesThemWaitInstead(): Unit = runBlocking {
    coroutineScope {
        repeat(20) { launch { database.use { it.slowQuery(200) } } }
    }
}
```

**코드: 그 줄은 이렇게 만들어요. 줄의 너비가 연결 수와 같아요.**

```kotlin title="OrderStore.kt" snippet="_examples/server-lab/database/src/main/kotlin/cafe/OrderStore.kt#lane"
class Database(private val pool: DataSource, poolSize: Int) {
    private val lane = Dispatchers.IO.limitedParallelism(poolSize)

    suspend fun <T> use(block: (Connection) -> T): T =
        withContext(lane) { pool.connection.use(block) }

    suspend fun <T> transaction(block: (Connection) -> T): T =
        use { connection -> connection.atomically(block) }
}
```

줄에서 기다리는 것은 코루틴이라 스레드도, 연결을 기다리는 시계도 쓰지 않아요.

### 복도를 비우면

![[58-17_lane.svg]]

**코드: 조회가 몰렸을 때 상관없는 일을 하나 부탁하고 시간을 재는 함수예요.**

```kotlin title="OrderStoreTest.kt" snippet="_examples/server-lab/database/src/test/kotlin/cafe/OrderStoreTest.kt#hungry"
/** 조회 100개를 띄워 둔 채 상관없는 일이 얼마나 기다리는지 잰다. */
private suspend fun waitOfOtherWork(query: suspend () -> Unit): Duration =
    coroutineScope {
        repeat(100) { launch(Dispatchers.IO) { query() } }
        delay(20.milliseconds)
        measureTime {
            withContext(Dispatchers.IO) { }   // 파일을 읽는 자리라고 하자
        }
    }
```

**코드: 연결 풀에 바로 간 조회와 줄을 거친 조회를 견줬어요.**

```kotlin title="OrderStoreTest.kt" snippet="_examples/server-lab/database/src/test/kotlin/cafe/OrderStoreTest.kt#hungry-test"
@Test
fun waitingForConnectionsStarvesOtherWork(): Unit = runBlocking {
    val patient = openPool(url, POOL_SIZE)
    val crowded = waitOfOtherWork {
        patient.connection.use { it.slowQuery(20) }
    }
    val withLane = waitOfOtherWork {
        database.use { it.slowQuery(20) }
    }
    println("함께 쓰면 $crowded, 줄을 따로 두면 $withLane")
    assertTrue(withLane < crowded)
    patient.close()
}
```

`Dispatchers.IO`는 기본 64개까지 함께 돌아요. 조회 백 개가 그 자리를 다 차지하고, 그중 예순 개는 **연결을 기다리기만** 해요.

> [!info] 🖥️ 플랫폼: JVM — [kotlinx.coroutines의 Dispatchers.IO](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines/-dispatchers/-i-o.html)
> `Dispatchers.IO.limitedParallelism(n)`으로 만든 줄은 IO의 64개 제한에 묶이지 않아요. 데이터베이스마다 줄을 하나씩 두는 쓰임을 문서도 예로 들어요.

## 6. 내부에서는

### 되돌리기

**코드: 트랜잭션은 같은 연결에서 시작하고 끝나야 해요.**

```kotlin title="OrderStore.kt" snippet="_examples/server-lab/database/src/main/kotlin/cafe/OrderStore.kt#transaction"
fun <T> Connection.atomically(block: (Connection) -> T): T {
    autoCommit = false
    try {
        return block(this).also { commit() }
    } catch (failure: Throwable) {
        rollback()
        throw failure
    } finally {
        autoCommit = true
    }
}
```

블록의 타입이 `suspend`가 아닌 것은 일부러예요. 안에서 `delay`나 다른 서버를 기다리면 그동안 연결을 쥐고 있게 돼요. 못 하게 막아 두는 편이 나아요.

### 취소해도 조회는 끝까지 가요

![[58-17_cancel.svg]]

**코드: 100ms만 기다리라고 했지만 1초가 걸려요.**

```kotlin title="OrderStoreTest.kt" snippet="_examples/server-lab/database/src/test/kotlin/cafe/OrderStoreTest.kt#cancel"
@Test
fun aRunningQueryIgnoresCancellation(): Unit = runBlocking {
    val taken = measureTime {
        assertFailsWith<TimeoutCancellationException> {
            withTimeout(100.milliseconds) {
                database.use { it.slowQuery(1000) }
            }
        }
    }
    assertTrue(taken >= 1.seconds)
}
```

[[27-01_협력적_취소|취소는 협력]]인데 JDBC는 코루틴을 몰라요. 데이터베이스 쪽에 시간을 알려 줘요. `statement.queryTimeout = 3`이면 3초 뒤에 드라이버가 조회를 멈추게 해요.

### R2DBC의 맨 얼굴

**코드: 연결을 여는 것도 기다림이라 `suspend`예요. 닫는 일은 취소돼도 하게 둬요.**

```kotlin title="ReactiveStore.kt" snippet="_examples/server-lab/database/src/main/kotlin/cafe/ReactiveStore.kt#open"
suspend fun <T> ConnectionFactory.use(block: suspend (Connection) -> T): T {
    val connection = create().awaitSingle()
    try {
        return block(connection)
    } finally {
        withContext(NonCancellable) { connection.close().awaitFirstOrNull() }
    }
}
```

**코드: 결과가 `Flow`로 흘러와요. `$1`은 물음표와 같은 자리표예요.**

```kotlin title="ReactiveStore.kt" snippet="_examples/server-lab/database/src/main/kotlin/cafe/ReactiveStore.kt#find"
fun Connection.ordersOf(menu: String): Flow<Order> = flow {
    val result = createStatement(
        "select menu, cups, memo from orders where menu = $1",
    ).bind("$1", menu).execute().awaitSingle()

    val orders = result.map { row ->
        Order(
            menu = row.get("menu", String::class.java)!!,
            cups = row.get("cups", Int::class.javaObjectType)!!,
            memo = row.get("memo", String::class.java),
        )
    }
    emitAll(orders.asFlow())
}
```

## 7. 다른 개념과의 관계

- **[[58-16_Exposed로_데이터베이스_접근|Exposed]]**: `exposed-r2dbc`로 바꾸면 표 객체와 조건은 그대로예요. `transaction`이 `suspendTransaction`이 되고, 조회식이 `Flow`예요.
- **[[58-12_스프링의_코루틴_지원|스프링]]**: R2DBC라면 `suspend` 함수의 `@Transactional`이 정말로 일해요.
- **[[57-01_성능_문제_해결|성능 문제]]**: 풀에서 기다린 시간은 HikariCP의 메트릭으로 봐요.

**코드: 스프링에 R2DBC의 트랜잭션 관리자를 두고 같은 실패를 시켜 봤어요. 이번에는 남지 않아요.**

```kotlin title="SpringReactiveTest.kt" snippet="_examples/server-lab/database/src/test/kotlin/cafe/SpringReactiveTest.kt#service"
@Service
class Ledger(private val client: DatabaseClient) {
    @Transactional
    suspend fun writeThenFail(menu: String) {
        client.sql("insert into ledger values (:menu)")
            .bind("menu", menu)
            .await()
        delay(5)   // 다른 스레드로 옮겨 갈 수 있다
        error("문제가 생겼어요")
    }

    suspend fun count(): Long =
        client.sql("select count(*) from ledger")
            .map { row -> row.get(0) as Long }
            .awaitSingle()
}
```

## 8. 실전 판단 기준과 대안

![[58-17_choose.svg]]

### 연결은 몇 개가 알맞을까

> [!info] 🖥️ 플랫폼: JVM — [HikariCP, 풀의 크기](https://github.com/brettwooldridge/HikariCP/wiki/About-Pool-Sizing)
> 출발점으로 데이터베이스 **서버의** `코어 수 × 2 + 디스크 수`를 들어요. 손님이 만 명이어도 연결은 몇십 개면 되고, 작은 풀 앞에서 기다리게 하는 편이 낫다고 해요.

앱을 여러 대 띄우면 모두 더한 수가 데이터베이스에 걸려요. 열 대에 스무 개씩이면 이백 개예요.

### 가상 스레드라면

[[58-02_JVM_서버_런타임과_가상_스레드|가상 스레드]]에서 JDBC를 부르면 복도가 막히는 문제는 사라져요. 연결을 기다리다 포기하는 문제는 그대로예요. `Semaphore`로 한 번에 들어가는 수를 정해요.

## 9. 흔한 오해와 실패 사례

> [!warning] ⚠️ 함정: 문자열 템플릿으로 SQL을 만들어요
> 코틀린의 `$menu`가 편해서 더 쉽게 빠져요. 손님이 보낸 글이 SQL의 일부가 돼요. 이것을 **SQL 인젝션**이라고 해요.

**코드: 메뉴 이름 대신 이상한 글을 넣었더니 비밀 메뉴가 세어졌어요.**

```kotlin title="OrderStoreTest.kt" snippet="_examples/server-lab/database/src/test/kotlin/cafe/OrderStoreTest.kt#injection"
private fun Connection.countBadly(menu: String): Int =
    createStatement().use { statement ->
        val sql = "select count(*) from orders where menu = '$menu'"
        statement.executeQuery(sql).use { it.next(); it.getInt(1) }
    }

@Test
fun aTemplateLetsTheGuestWriteSql(): Unit = runBlocking {
    database.use { it.add(Order("비밀 메뉴", 1, memo = null)) }
    val trick = "' or '1'='1"

    assertEquals(1, database.use { it.countBadly(trick) })
    assertEquals(0, database.use { it.ordersOf(trick) }.size)
}
```

### 두 번 빌리면 모두 멈춰요

![[58-17_twice.svg]]

**코드: 연결이 네 개인데 네 요청이 두 개씩 빌리려 해요.**

```kotlin title="OrderStoreTest.kt" snippet="_examples/server-lab/database/src/test/kotlin/cafe/OrderStoreTest.kt#borrow-twice"
@Test
fun borrowingTwiceCanBlockEveryone(): Unit = runBlocking {
    val answers = coroutineScope {
        List(POOL_SIZE) {
            async(Dispatchers.IO) {
                runCatching {
                    pool.connection.use {
                        Thread.sleep(50)              // 모두 하나씩 쥐었다
                        pool.connection.use { }       // 하나 더 빌린다
                    }
                }
            }
        }.awaitAll()
    }
    assertTrue(answers.any { it.isFailure })
}
```

트랜잭션 안에서 다른 저장 함수를 부를 때 흔히 생겨요. 그 함수가 연결을 새로 빌리지 않고 **받아서** 쓰게 해요. `fun Connection.add(order)`처럼요.

### R2DBC면 스레드를 안 막는다?

**코드: H2의 R2DBC 드라이버로 200ms짜리 다섯을 스레드 하나에서 겹쳐 봤어요.**

```kotlin title="ReactiveStoreTest.kt" snippet="_examples/server-lab/database/src/test/kotlin/cafe/ReactiveStoreTest.kt#h2-blocks"
@Test
fun thisDriverStillBlocksTheThread(): Unit = runBlocking {
    factory.use { it.run(CREATE_NAP) }   // 정한 시간만큼 쉬는 함수

    val taken = measureTime {
        coroutineScope {
            repeat(5) { launch { factory.use { it.run("call nap(200)") } } }
        }
    }
    assertTrue(taken >= 1.seconds)   // 겹쳤다면 0.2초쯤이다
}
```

겹치지 않고 1초가 걸렸어요. H2는 앱 안에서 도는 데이터베이스라 이 드라이버가 부른 스레드에서 일해요. 규격이 리액티브여도 **드라이버가 어떻게 하는지**는 재 봐야 알아요.

## 10. 주의점 — 성능·안전성·유지보수

- **성능**: 연결을 쥔 채 다른 서버에 묻지 않아요. 200ms의 물음이 끼면 창구 하나가 200ms 동안 닫혀요.
- **안전성**: 연결 하나를 코루틴 여럿이 함께 쓰지 않아요. 문장과 트랜잭션이 서로 섞여요.
- **유지보수**: 줄의 너비와 풀의 크기를 같은 설정값에서 읽어요. 한쪽만 바꾸면 효과가 없어요.

> [!note]- 🔎 이 노트에서 확인한 방법
> JDK 21, HikariCP 7.1.0, H2 2.5, r2dbc-h2 1.1.0, 맥북(M1)에서 쟀어요. 느린 조회는 데이터베이스 안에서 자는 함수로 흉내 냈어요. PostgreSQL 같은 바깥 데이터베이스의 R2DBC 드라이버는 돌려 보지 않았어요. `queryTimeout`은 문서로만 확인했어요.

## 11. 확인 문제

1. 연결이 10개예요. 조회를 `Dispatchers.IO`에서 부르던 것을 `limitedParallelism(100)`으로 바꿨어요. 나아질까요?
2. 주문을 저장하고, 포인트 서버에 묻고, 포인트를 저장하는 일을 트랜잭션 하나에 넣었어요. 붐빌 때 무슨 일이 생길까요?
3. `"order by $column"`에서 `column`은 손님이 고른 정렬 기준이에요. 물음표로 바꿀 수 있을까요?
4. 스프링 MVC와 JPA로 된 서비스를 R2DBC로 옮기자는 말이 나왔어요. 무엇부터 물어볼까요?

> [!example]- 🧩 정답과 해설
> 1. 다른 일이 굶는 것은 나아지지만, 아흔 개가 연결 앞에서 기다리다 포기하는 것은 그대로예요. 10으로 맞춰요.
> 2. 포인트 서버를 기다리는 동안 연결을 쥐고 있어 풀이 금방 비어요. 묻는 일을 먼저 하고 트랜잭션은 짧게 해요.
> 3. 칸 이름에는 자리표를 쓸 수 없어요. `enum`으로 받을 수 있는 이름을 정해 두고 그 안에서 골라요.
> 4. 지금 줄이 어디에 있는지요. 연결 풀이 줄이면 옮겨도 같아요. 스레드가 줄이면 가상 스레드부터 켜 봐요. JPA는 R2DBC 위에서 돌지 않으니 저장 코드를 새로 써야 해요.

## 12. 핵심 정리

데이터베이스의 줄은 연결 앞에 생겨요. JDBC는 연결 수만큼의 줄을 `limitedParallelism`으로 따로 두면 다른 일이 굶지 않고, 기다리다 포기하는 요청도 줄어요. 취소는 조회를 멈추지 못하니 데이터베이스에 시간을 알려 줘요. 요청 하나는 연결 하나만 써요. R2DBC는 스레드를 아끼는 방법이지 데이터베이스를 빠르게 하는 방법이 아니에요.

## 이 개념이 쓰이는 코틀린 노트

- [[58-19_서버_관측_가능성]] — 풀에서 기다린 시간을 메트릭으로 보기
- [[57-01_성능_문제_해결]] — 줄이 어디인지 찾는 차례
