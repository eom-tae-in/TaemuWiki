---
id: "15-15"
title: "Kotlin 코루틴과 스프링"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 심화
status: 완료
animation: 없음
star: false
verified: 2026-11-11
versions: "Spring Framework 7.0 · Spring Boot 4.1 · Kotlin 2.3 · kotlinx.coroutines 1.10"
tags: [spring, spring/reactive, kotlin]
---

# 15-15. Kotlin 코루틴과 스프링

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: Reactor 연산자 대신 평범한 순차 코드처럼 리액티브 앱을 쓸 수 있을까?
>
> 이 장을 마치면,
> - **`suspend` 함수**와 **`Flow`로** WebFlux 컨트롤러·서비스·리포지토리를 만들 수 있어요
> - `Mono`/`Flux` ↔ 코루틴 변환(`awaitSingle` · `awaitSingleOrNull` · `asFlow` · `asFlux` · `mono { }`)과 그 함정(빈 `Mono`)을 알아요
> - `coroutineScope` + `async`로 병렬 호출을 쓰고, **취소가 Reactor까지 전파**되는 것을 보여줄 수 있어요
> - **Reactor Context ↔ 코루틴 컨텍스트**, 그리고 Spring 7.0의 **`PropagationContextElement`** 자동 적용을 실행 결과로 설명할 수 있어요
> - Kotlin + Spring 기본(**all-open(`spring`) 플러그인**, **JSpecify 널 안전성**)을 설정할 수 있어요
>
> ⏱ 45분 · 난이도 🔴 심화 · 선수 지식: [[15-03_Mono와_Flux|15-03 Mono·Flux]], [[15-07_Context와_컨텍스트_전파|15-07 Context]], 코틀린 코루틴 기초([[28-00_코루틴_내부_동작_지도|코틀린 올인원 28부]]) · 📌 기준 Spring Framework 7.0 · Kotlin 2.3 (확인 2026-11-11)

> **한 줄 요약**: Spring은 **`suspend` 함수를 `Mono`로, `Flow`를 `Flux`로** 자동 변환해요. 그래서 WebFlux 컨트롤러·`WebClient`·Spring Data 리포지토리를 **연산자 체인 없이 순차 코드**로 쓸 수 있고, 내부는 여전히 논블로킹이에요. 변환은 `kotlinx-coroutines-reactor`가 하고, Reactor Context는 코루틴의 `ReactorContext` 요소로 보이며, Spring 7.0은 Reactor 자동 전파가 켜져 있으면 suspend 핸들러에 **`PropagationContextElement`를** 붙여 ThreadLocal(MDC 등)까지 복원해요.

🗺 **지금 어디쯤?** `리액티브` › `15 리액티브` › **Kotlin 코루틴** — 15-01~15-14를 Reactor API로 배웠다면, 이 장은 같은 일을 **코루틴 문법**으로 해요. 다음 장 [[15-16_가상_스레드_vs_리액티브|15-16]]에서 마지막으로 가상 스레드와 비교해요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **`suspend` 함수** | 기다리는 동안 **스레드를 놓아주고** 나중에 이어서 실행되는 함수. 반환 값 하나 → `Mono`에 대응 |
| **`Flow<T>`** | 코루틴의 비동기 스트림. 여러 값 → `Flux`에 대응 |
| **`coroutineScope` / `async`** | 자식 코루틴을 동시에 실행하고 모두 끝날 때까지 기다리는 블록 / 결과를 돌려주는 자식 |
| **디스패처** | 코루틴을 어느 스레드에서 돌릴지 정하는 것(`Dispatchers.IO` · `Default` · `Unconfined`) |
| **`ReactorContext`** | 코루틴 컨텍스트 안에 들어 있는 Reactor `Context`(`kotlinx-coroutines-reactor`) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 주문 화면 API를 Reactor로 쓰면 이랬어요.

```kotlin
fun page(id: Long): Mono<OrderPage> =
    orders.findById(id)
        .switchIfEmpty(Mono.error(NotFound(id)))
        .flatMap { o -> Mono.zip(menu.find(o.menuId), stock.find(o.menuId)).map { t -> OrderPage(o, t.t1, t.t2) } }
        .onErrorResume(TimeoutException::class.java) { Mono.just(OrderPage.empty()) }
```

1. **읽기 어렵다** — `flatMap` 안의 `zip` 안의 `map`… 비즈니스 흐름이 연산자에 묻혔어요.
2. **디버깅이 어렵다** — 예외 스택 트레이스가 Reactor 내부로 가득 찼어요([[15-08_리액티브_테스트와_디버깅|15-08]]).
3. **팀 진입 장벽** — "`map`이냐 `flatMap`이냐"를 매번 설명해야 했어요.

코루틴은 **같은 논블로킹 실행을 순차 코드 모양으로** 쓰게 해 줘요.

```kotlin
suspend fun page(id: Long): OrderPage = coroutineScope {
    val o = orders.findById(id) ?: throw NotFound(id)
    val m = async { menu.find(o.menuId) }
    val s = async { stock.find(o.menuId) }
    OrderPage(o, m.await(), s.await())
}
```

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> - **Reactor 체인** = 레시피를 **조립 라인 도면**으로 그리기. "이 칸 다음 저 칸, 여기서 갈라지고 여기서 합침".
> - **코루틴** = 레시피를 **평소 말투로 순서대로** 적되, "우유 데우는 동안(= `delay`·DB 대기)엔 **다른 손님 주문을 받으세요**"가 자동으로 적용되는 것.
> - **`async`** = 바리스타 두 명에게 동시에 맡기고 둘 다 끝나면 합치기.
> - **`ReactorContext` / `PropagationContextElement`** = 주문 태그(15-07)를 코루틴이 재개될 때마다 **앞치마 주머니에 다시 꽂아 주는** 도우미.
>
> **비유와 실제가 다른 점**: 코루틴이 "기다리는 동안 다른 일"을 하려면 기다리는 함수가 **진짜 `suspend`여야** 해요. JDBC처럼 블로킹 API를 부르면 코루틴이어도 스레드가 막혀요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 Reactor ↔ 코루틴 대응

| Reactor | 코루틴 | 5.2 |
|---|---|---|
| `Mono<T>` 반환 | `suspend fun …: T` | |
| `Mono<T>`(비어 있을 수 있음) | `suspend fun …: T?` | |
| `Flux<T>` | `Flow<T>` | |
| `mono.awaitSingle()` | 값 하나 기다리기 | `라떼` |
| `Mono.empty().awaitSingleOrNull()` | 비면 `null` | `null` |
| `Mono.empty().awaitSingle()` | **비면 예외** | `NoSuchElementException` |
| `flux.asFlow()` / `flow.asFlux()` | 스트림 변환 | `[10, 20, 30]` / `[a, b]` |
| `mono { … }` / `flux { … }` | 코루틴으로 `Mono`/`Flux` 만들기 | `DefaultDispatcher-worker`에서 실행 |

- `Flux.asFlow()`는 내부 버퍼만큼 **위로 `request(64)`를** 보내요(V8). 배압은 이어지지만 단위가 버퍼 크기예요.
- 빈 결과가 정상일 수 있으면 `awaitSingleOrNull()` + 널 처리. `awaitSingle()`은 비면 `NoSuchElementException`(15-10의 "빈 `Mono` 200" 함정과 반대 방향으로 조심).

### 4.2 WebFlux 컨트롤러 · `WebClient` · 리포지토리

```kotlin
@GetMapping("/menu/{name}")
suspend fun menu(@PathVariable name: String): Menu? = repo.findByName(name)        // suspend → Mono

@GetMapping("/menus", produces = [MediaType.APPLICATION_NDJSON_VALUE])
fun menus(): Flow<Menu> = flow { for (i in 1..3) { delay(300); emit(Menu(…)) } }     // Flow → Flux, 스트리밍

val m: Menu = client.get().uri("/menu/라떼").retrieve().awaitBody()                  // WebClient 확장 함수
val all: Flow<Menu> = client.get().uri("/menus").retrieve().bodyToFlow()

interface MenuRepository : CoroutineCrudRepository<Menu, Long> {                   // Spring Data
    suspend fun findByName(name: String): Menu?
    fun findByPriceGreaterThanEqual(price: Int): Flow<Menu>
}
```

5.1 결과:
- suspend 컨트롤러는 `reactor-http-epoll`에서 시작해 `delay` 뒤 **`kotlinx.coroutines.DefaultExecutor`에서** 이어졌어요. Spring이 suspend 핸들러를 **`Dispatchers.Unconfined`로** 실행해, 재개한 쪽 스레드에서 그대로 이어가기 때문이에요(8절).
- suspend 함수가 `null`을 반환하면 **200 + 빈 본문**(C2) — `Mono.empty()`와 같아요. 404가 필요하면 `ResponseStatusException`이나 `ResponseEntity`.
- `Flow` 컨트롤러는 NDJSON으로 **흘려 보냈어요**: 도착 365 · 633 · 934ms(C3).
- `CoroutineCrudRepository`: `count()` 3, `findByName("녹차")` → `null`, `Flow` 쿼리 `[라떼, 모카]`(R1·R2). R2DBC 위에서 동작해요([[15-12_R2DBC와_리액티브_데이터|15-12]]).

### 4.3 병렬과 취소

```kotlin
suspend fun page(): String = coroutineScope {
    val a = async { menuClient.find() }      // 200ms
    val b = async { stockClient.find() }     // 300ms
    "${a.await()} + ${b.await()}"
}
```

- `async` 둘 → **302ms**, 순차 → **500ms**(C4). `Mono.zip`([[15-11_WebClient_심화|15-11]])의 코루틴판이에요.
- **구조화된 동시성**: `coroutineScope` 안의 한 `async`가 실패하면 형제도 취소되고 예외가 위로 가요.
- **취소 전파**: 코루틴을 취소하자 `awaitSingle()`로 기다리던 `Mono`가 **`cancel` 신호를 받았어요**(X1: `[Mono 취소됨, 코루틴 취소: JobCancellationException]`). 반대로 WebFlux에서 클라이언트가 끊으면 `Mono` 취소 → 코루틴 취소로 이어져요.

### 4.4 컨텍스트 — Reactor Context, ThreadLocal, 7.0

| 상황 | 결과 |
|---|---|
| `WebFilter`가 `contextWrite(traceId)` → suspend 컨트롤러에서 `currentCoroutineContext()[ReactorContext]` | `traceId=req-42`(C5) |
| `mono { … }`가 `contextWrite`된 Context 읽기 | `t-1`(V7) |
| `runBlocking(Dispatchers.IO)` 안에서 `delay` 뒤 ThreadLocal | **`null`**(P1) |
| `runBlocking(Dispatchers.IO + PropagationContextElement())` | **`t-main`**(P2) |
| suspend 컨트롤러, `delay` 뒤 ThreadLocal — 기본(`limited`) | **`null`**(P3) |
| suspend 컨트롤러 — **`spring.reactor.context-propagation=auto`** | **`req-7`**(P4) |

- 코루틴 안에서 Reactor Context는 **`ReactorContext` 요소**로 보여요. 반대로 코루틴에서 만든 `Mono`(`mono { }`)는 구독자의 Context를 이어받아요.
- **`PropagationContextElement`**(spring-core, `@since 7.0`)는 생성 시점의 ThreadLocal(context-propagation에 등록된 것)을 캡처해 **코루틴이 스레드에 올라올 때마다 복원**해요.
- Spring 7.0의 `CoroutinesUtils.invokeSuspendingFunction`은 **Reactor 자동 전파(`Hooks.isAutomaticContextPropagationEnabled()`)가 켜져 있으면 `Dispatchers.Unconfined + PropagationContextElement()`로** suspend 핸들러를 실행해요. 그래서 Boot에서 `spring.reactor.context-propagation=auto`만 켜면 suspend 컨트롤러에서도 MDC 등이 복원돼요(P4). [[15-07_Context와_컨텍스트_전파|15-07]]의 자동 모드가 코루틴까지 이어지는 거예요.

### 4.5 Kotlin + Spring 기본

```xml
<!-- kotlin-maven-plugin -->
<compilerPlugins><plugin>spring</plugin></compilerPlugins>          <!-- all-open: 스프링 어노테이션 클래스를 open으로 -->
<!-- 의존성: kotlin-reflect, kotlinx-coroutines-reactor, tools.jackson.module:jackson-module-kotlin(Jackson 3) -->
```

- **all-open(`spring`)**: Kotlin 클래스는 기본 `final`이라 CGLIB 프록시(AOP, `@Transactional`, `@Configuration`)를 못 만들어요. `spring` 플러그인은 `@Component`·`@Transactional`·`@Async`·`@Cacheable` 등이 붙은 클래스를 `open`으로 컴파일해요. O1: `@Service CafeService final? false`, 일반 `PlainClass final? true`.
- **널 안전성**: Spring Framework 7 · Boot 4는 API에 **JSpecify** 널 표시(`@Nullable`, `@NullMarked`)를 달았고, Kotlin 2.3은 이를 **기본으로 엄격하게** 읽어요. 실험 중 `(ctx as WebServerApplicationContext).webServer.port`가 **컴파일 오류**(`Only safe (?.) or non-null asserted (!!.) calls are allowed on a nullable receiver of type 'WebServer?'`)가 났어요 — `getWebServer()`가 `@Nullable`이기 때문이에요. 이 오류는 `-Xjsr305=strict` 없이도 났어요(그 옵션은 옛 JSR-305 어노테이션용).
- 요청 파라미터의 널 가능성도 Kotlin 타입으로: `name: String?`는 선택(N1: 없으면 `손님`), `times: Int`는 필수(N2: 없으면 **400**).
- JSON은 Boot 4 기준 **Jackson 3** `jackson-module-kotlin`(`tools.jackson.module`)이 데이터 클래스·기본값·널을 이해해요.

---

## 5. 🟡 코드로 보기

> 실험 공통: Kotlin 2.3.21 · kotlinx.coroutines 1.10.2 · Spring Boot 4.1.1(WebFlux + Data R2DBC, r2dbc-h2) · jackson-module-kotlin 3.1.5 · JDK 21. 스레드 이름의 `@coroutine#N`은 테스트에서 켜진 코루틴 디버그 표시예요.

### 5.1 컨트롤러 · 리포지토리 · WebClient — 실행해 보기

```kotlin
@GetMapping("/menu/{name}")
suspend fun menu(@PathVariable name: String): Menu? {
    val before = th(); delay(50)
    val m = repo.findByName(name)
    return m?.copy(name = "${m.name} (시작 $before → delay 뒤 ${th()})")
}
@GetMapping("/trace")
suspend fun trace() = "ReactorContext traceId=" + currentCoroutineContext()[ReactorContext]?.context?.getOrDefault("traceId", "없음")
@GetMapping("/greet") fun greet(@RequestParam name: String?, @RequestParam times: Int) = "안녕 ${name ?: "손님"} x$times"
```

```
R1 CoroutineCrudRepository.count() = 3 / findByName(라떼) = Menu(id=2, name=라떼, price=5000) / 없는 이름 = null
R2 Flow 쿼리 price>=5000 = [라떼, 모카]
C1 suspend 컨트롤러 = {"id":2,"name":"라떼 (시작 reactor-http-epoll-N → delay 뒤 kotlinx.coroutines.DefaultExecutor)","price":5000}
C2 suspend가 null 반환 = 200 OK 본문=(없음)
C3 Flow 컨트롤러(NDJSON) bodyToFlow = [메뉴1, 메뉴2, 메뉴3] 도착 시각 [365, 633, 934]
C4 coroutineScope+async = 메뉴 + 재고 302ms / 순차 500ms
C5 WebFilter의 Reactor Context → 코루틴 = ReactorContext traceId=req-42
C6 suspend 서비스 = 가격=5500
N1 name 없음(String?) times=2 = 안녕 손님 x2
N2 times 없음(Int, 필수) = 400 BAD_REQUEST
O1 @Service CafeService final? false / 일반 클래스 PlainClass final? true / 실제 빈 클래스 = CafeService
```

### 5.2 변환 · 취소 — 실행해 보기

```kotlin
Mono.empty<String>().awaitSingle()                                                   // V3
mono { currentCoroutineContext()[ReactorContext]?.context?.get<String>("traceId") }
    .contextWrite(Context.of("traceId", "t-1"))                                       // V7
Flux.range(1, 1000).doOnRequest { requested.add(it) }.asFlow().take(3).toList()     // V8
val job = launch(Dispatchers.Default) { Mono.delay(Duration.ofSeconds(5)).doOnCancel { … }.awaitSingle() }
delay(100); job.cancelAndJoin()                                                      // X1
```

```
V1 Mono.awaitSingle() = 라떼
V2 Mono.empty().awaitSingleOrNull() = null
V3 Mono.empty().awaitSingle() = NoSuchElementException: null
V4 Flux.asFlow() = [10, 20, 30]
V5 flow.asFlux() = [a, b]
V6 mono { } 빌더 = 코루틴에서 만든 Mono @DefaultDispatcher-worker-N
V7 mono { }가 Reactor Context 읽기 = t-1
V8 Flux.asFlow().take(3) = [1, 2, 3] / 위로 간 request = [64]
X1 코루틴 취소 → Mono 취소 전파 = [Mono 취소됨, 코루틴 취소: JobCancellationException]
```

### 5.3 ThreadLocal 전파 — 실행해 보기

```kotlin
ContextRegistry.getInstance().registerThreadLocalAccessor("cafe.trace", TRACE)
TRACE.set("t-main")
runBlocking(Dispatchers.IO) { delay(10); TRACE.get() }                                  // P1
runBlocking(Dispatchers.IO + PropagationContextElement()) { delay(10); TRACE.get() }    // P2

// WebFilter: chain.filter(ex).contextWrite(Context.of("cafe.trace", 헤더))
@GetMapping("/tl") suspend fun tl(): String { delay(20); return "delay 뒤 ThreadLocal=" + TRACE.get() }   // P3·P4
```

```
P1 PropagationContextElement 없이 = IO에서 ThreadLocal=null @DefaultDispatcher-worker-N
P2 PropagationContextElement 있음 = IO에서 ThreadLocal=t-main @DefaultDispatcher-worker-N
P3 suspend 컨트롤러, 기본(limited) = delay 뒤 ThreadLocal=null @kotlinx.coroutines.DefaultExecutor
P4 suspend 컨트롤러, spring.reactor.context-propagation=auto = delay 뒤 ThreadLocal=req-7 @kotlinx.coroutines.DefaultExecutor
```

### 5.4 ☕ Spring Café 실무 — 주문 화면 서비스

```kotlin
@Service
class OrderPageService(
    private val orders: OrderRepository,                         // CoroutineCrudRepository
    private val menuClient: WebClient,
    private val pointClient: WebClient,
) {
    suspend fun page(id: Long): OrderPage = coroutineScope {
        val order = orders.findById(id) ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "주문 $id 없음")   // ① null → 404
        val menu = async { menuClient.get().uri("/menus/{id}", order.menuId).retrieve().awaitBody<Menu>() }      // ② 동시에
        val point = async {
            withTimeoutOrNull(500) { pointClient.get().uri("/points/{m}", order.memberId).retrieve().awaitBody<Int>() } ?: 0   // ③ 타임아웃 → 대체값
        }
        OrderPage(order, menu.await(), point.await())
    }

    fun live(store: Long): Flow<OrderEvent> = orders.liveEvents(store)                                          // ④ 스트림은 Flow
        .catch { e -> log.warn("실시간 주문 오류", e) }
}
```

① 없으면 명시적으로 404(C2 함정). ② `async`로 병렬. ③ `withTimeoutOrNull`로 시도 상한과 대체값(Reactor의 `timeout(…, fallback)`에 해당). ④ 스트림은 `Flow`, 오류는 `catch`. (저장소·클라이언트는 설명용이라 이 블록은 실행하지 않았어요.)

> [!example] 🧪 직접 해보기
> 1. 5.1의 `menu`에서 `repo.findByName`을 블로킹 JDBC 호출로 바꾸면 스레드가 어떻게 되는지([[15-05_스케줄러와_스레드|15-05]]) 생각해 보고, `withContext(Dispatchers.IO) { … }`로 감싸 보세요.
> 2. 5.2 V8에서 `.asFlow().buffer(8)`을 넣으면 위로 가는 `request`가 어떻게 바뀌는지 확인하세요.
> 3. `coroutineScope` 안의 `async` 하나에서 예외를 던지면 다른 `async`가 취소되는지 로그로 확인하세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`suspend`를 붙이면 블로킹 코드도 논블로킹이 된다"
> **왜 그렇게 생각하기 쉬울까?** `suspend`가 "멈췄다 재개"라는 마법처럼 보여요.
> ✅ **사실**: 스레드를 놓아주는 건 **그 안에서 부르는 함수가 진짜 중단 함수일 때**(`delay`, `awaitBody`, R2DBC 리포지토리)예요. JDBC·`Thread.sleep`은 코루틴 안에서도 스레드를 막아요. 불가피하면 `withContext(Dispatchers.IO)`로 격리.

> [!failure] ❌ 오해 2: "suspend 컨트롤러가 `null`을 반환하면 404다"
> **왜 그렇게 생각하기 쉬울까?** Kotlin에서 `null`은 "없음"이니까요.
> ✅ **사실**: 빈 `Mono`처럼 **200 + 빈 본문**(C2). 404는 예외나 `ResponseEntity`로.

> [!failure] ❌ 오해 3: "코루틴에서는 MDC·추적 ID가 알아서 따라온다"
> **왜 그렇게 생각하기 쉬울까?** 코루틴은 "순차 코드"처럼 보이니까요.
> ✅ **사실**: 재개될 때 **다른 스레드**일 수 있어요(C1: epoll → DefaultExecutor). 기본 설정이면 ThreadLocal은 `null`(P3). `spring.reactor.context-propagation=auto`(Spring 7.0이 `PropagationContextElement`를 붙임, P4)나 직접 `PropagationContextElement()`(P2)를 써요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `awaitSingle()`로 빈 결과를 받아 500
> **증상**: 조회 결과가 없을 때 `NoSuchElementException`으로 500이 났어요.
> **원인**: 비어 있을 수 있는 `Mono`에 `awaitSingle()`(V3).
> **해결**: `awaitSingleOrNull()` + `?: throw NotFound(…)` 또는 `?: 기본값`.

> [!warning] ⚠️ 함정 2: 컨트롤러에서 `runBlocking`
> **증상**: 트래픽이 늘자 응답이 멈췄어요.
> **원인**: 일반(`suspend` 아닌) 컨트롤러 안에서 `runBlocking { … }`으로 코루틴을 기다려 이벤트 루프 스레드를 막았어요.
> **해결**: 컨트롤러 자체를 `suspend fun`으로. `runBlocking`은 `main`·테스트에서만.

> [!warning] ⚠️ 함정 3: `final` 클래스라 `@Transactional`이 안 걸림
> **증상**: Kotlin 서비스의 `@Transactional`이 무시되거나 "Cannot subclass final class" 오류.
> **원인**: all-open(`spring`) 플러그인 없이 컴파일해 클래스·메서드가 `final`(O1의 `PlainClass`처럼).
> **해결**: `kotlin-maven-plugin`/Gradle에 `spring` 플러그인. JPA 엔티티라면 `jpa`(no-arg) 플러그인도.

**베스트 프랙티스**

- 새 Kotlin WebFlux 코드는 **`suspend` + `Flow`**, 경계에서만 `Mono`/`Flux`.
- 병렬은 `coroutineScope { async }`, 시간 상한은 `withTimeout`/`withTimeoutOrNull`.
- 빈 결과는 `awaitSingleOrNull`, 404는 명시적으로.
- 로그·추적은 **`spring.reactor.context-propagation=auto`**(+ Micrometer Tracing).
- 빌드에 **`spring` 플러그인**, JSpecify 널 정보를 그대로 활용(`!!` 남발 금지).

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스로 확인 1 — Spring이 suspend 함수를 부르는 방법 (펼치기)
> - `InvocableHandlerMethod`(WebFlux)는 suspend 함수면 exchange 속성 `org.springframework.web.server.CoWebFilter.context`(코루틴 `CoWebFilter`가 넣은 컨텍스트)를 찾고, 없으면 `CoroutinesUtils.invokeSuspendingFunction(method, target, args)`를 불러 `Mono`로 받아요.
> - `CoroutinesUtils.invokeSuspendingFunction`(`@since 5.2`): `Hooks.isAutomaticContextPropagationEnabled()`이면 `Dispatchers.getUnconfined().plus(new PropagationContextElement())`, 아니면 `Dispatchers.getUnconfined()`로 `mono(…)`를 만들어요. **Unconfined**라서 C1처럼 재개한 스레드에서 이어지고, 자동 전파면 P4처럼 ThreadLocal이 복원돼요.
>
> 📁 `spring-core` 7.0.9 `CoroutinesUtils` · `PropagationContextElement`, `spring-webflux` 7.0.9 `InvocableHandlerMethod`

> [!info]- 🔬 소스로 확인 2 — `PropagationContextElement` (펼치기)
> - `ThreadContextElement<ContextSnapshot.Scope>`를 구현해요. 생성자에서 `ContextSnapshotFactory.captureAll()`로 등록된 ThreadLocal을 캡처하고, 코루틴이 스레드에 올라올 때 `updateThreadContext`에서 `setThreadLocals()`, 내려갈 때 `restoreThreadContext`에서 원래대로 되돌려요.
> - `kotlinx-coroutines-reactor`가 있으면 `updateThreadContext`에서 먼저 코루틴 컨텍스트의 **`ReactorContext`에서 스냅숏을 만들어**(`captureFrom(contextView)`) 복원하고, `ReactorContext`가 없을 때만 생성 시점에 캡처한 ThreadLocal 스냅숏을 써요. 그래서 P4에서 WebFilter의 `contextWrite` 값이 ThreadLocal로 나왔어요.
>
> 📁 `spring-core` 7.0.9 `org.springframework.core.PropagationContextElement`(`@since 7.0`)

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Spring Framework 5.2 (2019) | **코루틴 지원**: suspend 컨트롤러, `Flow`, `WebClient` 확장, `CoroutinesUtils` | Kotlin 1.3 코루틴 안정화 직후 |
> | Spring Data (2019~) | `CoroutineCrudRepository` 등 코루틴 리포지토리 | |
> | 6.0~6.1 | `CoWebFilter`, 코루틴 컨텍스트 지정(`invokeSuspendingFunction(context, …)`, `@since 6.0`) | |
> | **7.0 (2025)** | **`PropagationContextElement`**, 자동 전파 시 suspend 핸들러에 자동 적용, **JSpecify 널 표시** | MDC·추적이 코루틴에서도 |
> | Kotlin 2.x | JSpecify 어노테이션을 기본 엄격 처리 | 컴파일 시 널 오류(4.5) |
> | 2026 | Kotlin 2.3.21 · kotlinx.coroutines 1.10.2(Boot 4.1.1 관리 버전) | 이 장의 기준 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **`suspend` = `Mono`, `Flow` = `Flux`** — 컨트롤러·`WebClient`·리포지토리 모두.
> - `awaitSingle`(비면 예외) vs `awaitSingleOrNull`, `asFlow`/`asFlux`, `mono { }`.
> - 병렬은 `coroutineScope { async }`(302ms vs 500ms), 취소는 Reactor까지 전파.
> - suspend 핸들러는 **Unconfined** — 재개 스레드가 바뀜. ThreadLocal은 **`PropagationContextElement`**(7.0, 자동 전파면 자동).
> - Kotlin 설정: **`spring`(all-open) 플러그인**, JSpecify 널 안전성.
> - 🔑 **한 문장 암기**: "**레시피는 평소 말투로(suspend), 동시에 맡길 땐 async, 주문 태그는 PropagationContextElement가 주머니에 다시 꽂아 준다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[15-03_Mono와_Flux|15-03 Mono·Flux]], [[15-07_Context와_컨텍스트_전파|15-07 Context]], [[15-11_WebClient_심화|15-11 WebClient]], [[15-12_R2DBC와_리액티브_데이터|15-12 R2DBC]], [[11-00_null_안전성_지도|코틀린 null 안전성]]
- 이 장을 기반으로 하는 개념: [[15-16_가상_스레드_vs_리액티브|15-16 가상 스레드 vs 리액티브(코루틴 포함 비교)]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)**
- (a) `Mono.just("라떼").awaitSingleOrNull()`
- (b) `Flux.empty<Int>().asFlow().toList()`
- (c) suspend 컨트롤러가 `delay(100)` 두 번을 `coroutineScope { async {…}; async {…} }`로 감싸 실행할 때 대략의 시간

> [!success]- 정답과 해설
> (a) `라떼`. (b) `[]` — 빈 `Flux`는 빈 `Flow`. (c) **약 100ms** — 두 `delay`가 동시에 진행돼요(C4의 302ms와 같은 원리).

**문제 2. (버그 찾기)** 문제 세 가지는?

```kotlin
@RestController
class PointController(private val jdbc: JdbcTemplate, private val client: WebClient) {
    @GetMapping("/points/{id}")
    fun points(@PathVariable id: Long): Int = runBlocking {                              // ①
        val p = jdbc.queryForObject("SELECT point FROM member WHERE id = ?", Int::class.java, id)   // ②
        val bonus = client.get().uri("/bonus/$id").retrieve().bodyToMono<Int>().awaitSingle()      // ③
        p!! + bonus
    }
}
```

> [!success]- 정답과 해설
> ① **컨트롤러에서 `runBlocking`** — 이벤트 루프를 막아요. `suspend fun points(…)`로.
> ② **블로킹 JDBC** — 코루틴 안이어도 스레드를 막아요. R2DBC/코루틴 리포지토리나 `withContext(Dispatchers.IO)`.
> ③ **보너스가 없을 때 `awaitSingle()`** — 빈 응답이면 `NoSuchElementException`. `awaitSingleOrNull() ?: 0` 또는 `awaitBodyOrNull<Int>()`.

**문제 3. (설계 선택)** Java + Reactor로 된 WebFlux 서비스에 Kotlin 모듈을 추가해요. 기존 서비스는 `Mono<Order>`를 반환해요. Kotlin 쪽 코드는 어떻게 쓰고, MDC 로그는 어떻게 유지할까요?

> [!success]- 정답과 해설
> Kotlin 코드에선 기존 서비스를 `orderService.find(id).awaitSingleOrNull()`로 호출하고, 자신의 API는 `suspend`/`Flow`로 써요(Spring이 경계에서 `Mono`/`Flux`로 바꿔 줘요). MDC는 `spring.reactor.context-propagation=auto` + `Slf4jThreadLocalAccessor` 등록으로 Reactor 쪽과 suspend 핸들러(7.0 `PropagationContextElement` 자동 적용) 모두 복원돼요. 빌드에는 `spring` 플러그인과 `kotlinx-coroutines-reactor`를 넣어요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring WebFlux에서 Kotlin 코루틴을 쓰면 무엇이 좋은가요?
> 같은 논블로킹 실행을 연산자 체인 대신 순차 코드로 쓸 수 있습니다. Spring이 `suspend` 함수를 `Mono`로, `Flow`를 `Flux`로 변환하므로 컨트롤러·`WebClient`(`awaitBody`·`bodyToFlow`)·Spring Data(`CoroutineCrudRepository`)를 모두 코루틴으로 쓸 수 있고, 병렬은 `coroutineScope { async }`, 시간 제한은 `withTimeout`으로 표현합니다. 취소도 Reactor와 양방향으로 전파됩니다. 단, 내부에서 부르는 함수가 진짜 중단 함수여야 하고 블로킹 API는 여전히 격리해야 합니다.
>
> ↳ **꼬리 질문**: 코루틴에서 MDC 같은 ThreadLocal은 어떻게 유지하나요? → 코루틴은 재개될 때 스레드가 바뀔 수 있어 ThreadLocal이 사라집니다. Spring 7.0의 `PropagationContextElement`가 context-propagation에 등록된 ThreadLocal을 캡처해 재개 때마다 복원하고, Reactor 자동 전파가 켜져 있으면 Spring이 suspend 핸들러에 이 요소를 자동으로 붙입니다.

---

## ✅ 셀프 체크

- [ ] suspend 컨트롤러·`Flow` 컨트롤러·코루틴 리포지토리를 만들 수 있다
- [ ] `awaitSingle`/`awaitSingleOrNull`/`asFlow`/`asFlux`/`mono { }`를 구분해 쓸 수 있다
- [ ] `coroutineScope { async }`와 취소 전파를 설명할 수 있다
- [ ] `ReactorContext`와 `PropagationContextElement`의 역할을 설명할 수 있다
- [ ] all-open(`spring`) 플러그인과 JSpecify 널 안전성을 설정·이해한다

## 📚 참고 자료

- [Spring Framework Reference — Kotlin: Coroutines](https://docs.spring.io/spring-framework/reference/languages/kotlin/coroutines.html) · [Kotlin — Spring 지원](https://docs.spring.io/spring-framework/reference/languages/kotlin.html)
- [kotlinx.coroutines — Reactive streams 통합](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-reactor/)
- 소스 대조: `spring-core` 7.0.9 `CoroutinesUtils`(`@since 5.2`, 자동 전파 시 `PropagationContextElement`) · `PropagationContextElement`(`@since 7.0`), `spring-webflux` 7.0.9 `InvocableHandlerMethod`, `spring-boot-web-server` 4.1.1 `WebServerApplicationContext#getWebServer`(`@Nullable`)
- 실행 확인: 컨트롤러·리포지토리·WebClient(R1·R2, C1\~C6, N1·N2), all-open(O1), 변환·취소(V1\~V8, X1), ThreadLocal 전파(P1\~P4), JSpecify 컴파일 오류(`-Xjsr305` 유무 모두) — Kotlin 2.3.21 · kotlinx.coroutines 1.10.2 · Boot 4.1.1 · JDK 21
- 실행하지 않은 것: 5.4 실무 코드, 🧪 1~3, 연습 문제(위 실험 규칙으로 판단), Gradle 빌드

---

⬅️ 이전: [[15-14_리액티브_보안|15-14 리액티브 보안]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-16_가상_스레드_vs_리액티브|15-16 가상 스레드 vs 리액티브]]
