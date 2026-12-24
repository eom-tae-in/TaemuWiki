---
id: "15-07"
title: "Reactor Context와 컨텍스트 전파"
part: "15 리액티브: Project Reactor와 WebFlux"
track: "리액티브"
type: chapter
level: 심화
status: 완료
animation: 없음
star: false
verified: 2026-11-11
versions: "Reactor 3.8 · context-propagation 1.2 · Spring Boot 4.1 · Spring Framework 7.0"
tags: [spring, spring/reactive]
---

# 15-07. Reactor Context와 컨텍스트 전파

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: ThreadLocal을 못 쓰는데 추적 ID와 인증 정보는 어떻게 전달할까?
>
> 이 장을 마치면,
> - 리액티브에서 **ThreadLocal이 사라지고 새는** 두 가지 문제를 실행 결과로 보여줄 수 있어요
> - **Reactor Context**를 `contextWrite`로 쓰고 `deferContextual`로 읽으며, **"아래에서 쓰고 위에서 읽는다"** 규칙을 설명할 수 있어요
> - Micrometer **context-propagation** 라이브러리로 Context ↔ ThreadLocal(MDC)을 잇는 방법과 `contextCapture` · `Hooks.enableAutomaticContextPropagation`의 차이를 알아요
> - Spring Boot의 **`spring.reactor.context-propagation=auto`로** WebFlux 로그에 추적 ID를 붙일 수 있어요
>
> ⏱ 40분 · 난이도 🔴 심화 · 선수 지식: [[15-05_스케줄러와_스레드|15-05 스케줄러]], [[15-02_Reactive_Streams와_배압|15-02 구독 흐름]] · 📌 기준 Reactor 3.8 · Boot 4.1 (확인 2026-11-11)

> **한 줄 요약**: 리액티브 파이프라인은 단계마다 **스레드가 바뀌어서** ThreadLocal에 넣은 값이 안 보이고, 공용 워커에 남은 값은 **다음 요청에 새요**. 대신 **구독자 쪽에 붙는 불변 맵인 Reactor `Context`를** 써요. **`contextWrite`로 아래(구독자 쪽)에서 쓰고, `deferContextual`로 위에서 읽어요.** 로깅 MDC처럼 꼭 ThreadLocal이 필요한 라이브러리는 **context-propagation**이 Context 값을 ThreadLocal로 **복원**해 주고, Boot에서는 `spring.reactor.context-propagation=auto`로 켜요.

🗺 **지금 어디쯤?** `리액티브` › `15 리액티브` › **Context와 컨텍스트 전파** — [[15-05_스케줄러와_스레드|15-05]]에서 스레드가 바뀌는 걸 봤죠. 이 장은 그래도 값을 전달하는 법이에요. 다음 장 [[15-08_리액티브_테스트와_디버깅|15-08]]에서 Context를 넣어 테스트해요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **ThreadLocal** | 스레드마다 따로 있는 저장 칸. MVC에선 "요청 = 스레드"라 요청 범위 저장소로 썼어요 |
| **MDC** | SLF4J의 ThreadLocal 맵. 로그 패턴의 `%X{traceId}`가 여기서 값을 읽어요 |
| **Reactor `Context`** | **구독(subscription)마다** 붙는 불변 키-값 맵. 스레드가 아니라 **구독자 체인**을 따라가요 |
| **`ContextView`** | 읽기 전용 Context. `deferContextual`에서 받는 타입 |
| **context-propagation** | Micrometer의 라이브러리. Reactor Context · ThreadLocal · 코루틴 컨텍스트 사이에서 값을 **캡처·복원**해요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**가 MVC에서 WebFlux로 옮긴 뒤 운영팀이 항의했어요.

```java
// MVC 시절 필터: 요청 스레드에 추적 ID를 넣고, 로그 패턴 %X{traceId}로 찍었어요
MDC.put("traceId", request.getHeader("X-Trace-Id"));
```

1. **로그에서 추적 ID가 사라졌다** — WebFlux에선 필터가 `reactor-http-epoll-1`에서 넣었는데, 실제 로그는 `Mono.delay` 뒤 `parallel-3`에서 찍혔어요(5.1 TL1: `TRACE=null`).
2. **다른 손님의 ID가 찍혔다** — 정리를 빼먹은 ThreadLocal이 **공용 워커 스레드에 남아**, 다음 요청 로그에 앞 요청의 ID가 붙었어요(TL2: `B가 읽은 TRACE=주문A의 t-A`). 인증 정보였다면 보안 사고예요.
3. **수동 전달은 지옥** — 모든 메서드 인자에 `traceId`를 넘기기 시작했어요.

리액티브에서 "요청 범위"는 **스레드가 아니라 구독**이에요. 그래서 값도 **구독에 붙여** 전달해야 해요. 그게 Reactor Context예요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> - **ThreadLocal** = **직원 앞치마 주머니**. MVC에선 한 직원이 주문 하나를 끝까지 맡아서 주머니에 주문표를 넣어 둬도 됐어요. 리액티브에선 공정마다 **다른 직원**이 이어받으니 주머니엔 없고, 깜빡 안 비운 주머니엔 **이전 손님 주문표**가 남아 있어요.
> - **Reactor Context** = **트레이에 붙인 주문 태그**. 누가 트레이를 들든 태그는 따라가요. 태그는 **손님(구독자) 쪽에서 붙이고**, 주방(소스) 쪽 직원이 읽어요.
> - **context-propagation** = 직원이 트레이를 받을 때 **태그 내용을 잠깐 주머니에 옮겨 적고**, 넘길 때 **다시 비워 주는** 규칙. 주머니만 볼 줄 아는 옛 직원(MDC 로깅)도 일할 수 있어요.
>
> **비유와 실제가 다른 점**: 태그는 트레이가 **위(소스)로 올라가는 구독 단계**에서 붙어요. 그래서 `contextWrite`는 **읽는 곳보다 아래**에 있어야 보여요(4.2).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 ThreadLocal이 깨지는 두 가지 방식

| 문제 | 원인 | 5.1 |
|---|---|---|
| **사라짐** | `publishOn`·시간 연산자·I/O 콜백으로 **다른 스레드**에서 실행 | `main`에서 `t-1` 설정 → `publishOn` 뒤 `TRACE=null @parallel-N` |
| **누수** | 공용 워커는 여러 요청이 **번갈아** 씀. 지우지 않은 값이 남음 | 같은 워커의 다음 작업이 `주문A의 t-A`를 읽음 |

`try-finally`로 지우는 것도 한 스레드에서 끝나는 코드에서나 통해요. 리액티브 단계는 여러 스레드에 흩어져요.

### 4.2 Reactor Context — 아래에서 쓰고 위에서 읽기

```java
Mono.deferContextual(ctx -> Mono.just("trace=" + ctx.get("traceId")))   // 읽기 (위쪽)
    .publishOn(Schedulers.parallel())
    .contextWrite(Context.of("traceId", "t-1"));                           // 쓰기 (아래쪽)
```

```mermaid
flowchart BT
  W["contextWrite(traceId=t-1)<br>구독 신호에 Context를 실어 올려 보냄"] --> P["publishOn"] --> R["deferContextual<br>(읽기)"]
  R -. "데이터는 아래로" .-> P -.-> W
```

`subscribe()`는 **구독자 → 소스 방향(아래 → 위)으로** 올라가고, Context는 이 **구독 신호에 실려** 올라가요. 그래서:

| 규칙 | 5.2 |
|---|---|
| `contextWrite`가 읽는 곳 **아래**면 보임, 스레드가 바뀌어도 OK | `읽기=t-1` |
| `contextWrite`가 읽는 곳 **위**면 안 보임 | `읽기=없음` |
| 같은 키를 두 번 쓰면 **읽는 곳에 가까운 쪽**이 이김 | `가까운 쪽` |
| `flatMap` **안쪽**에도 전달 | `[라떼=t-4, 모카=t-4]` |
| **구독마다 다른 Context** — 같은 파이프라인을 요청별로 재사용 | `요청-1` / `요청-2` |
| **불변** — `put`은 새 Context를 돌려줌 | `c0=Context1{a=1}`, `c1=Context2{a=1, b=2}` |
| 없는 키를 `get` → `NoSuchElementException` | `getOrDefault` · `getOrEmpty` 사용 |

읽는 법: `Mono.deferContextual(ctx -> …)`, `Flux.deferContextual`, 연산자 안에선 `transformDeferredContextual((흐름, ctx) -> …)`. 쓰는 법: `contextWrite(Context.of(…))`, 기존 값을 바꾸려면 `contextWrite(ctx -> ctx.put(…))`.

**누가 쓰나**: WebFlux에서는 보통 **`WebFilter`가** `chain.filter(exchange).contextWrite(…)`로 써요. Spring Security의 `ReactiveSecurityContextHolder`도 같은 방식으로 인증 정보를 Context에 둬요([[15-14_리액티브_보안|15-14]]).

### 4.3 그래도 ThreadLocal이 필요하면 — context-propagation

로깅 MDC, 일부 트레이싱·보안 라이브러리는 **ThreadLocal만** 읽어요. Micrometer **context-propagation**은 "이 ThreadLocal ↔ 이 Context 키"를 등록해 두면 둘 사이를 옮겨 줘요.

```java
ContextRegistry.getInstance().registerThreadLocalAccessor("traceId", TRACE);         // 키 ↔ ThreadLocal
ContextRegistry.getInstance().registerThreadLocalAccessor(new Slf4jThreadLocalAccessor("traceId"));   // MDC용
```

| 방식 | 하는 일 | 5.3 |
|---|---|---|
| 아무것도 안 함 | Context에만 있음 | `map`에서 `TRACE=null` |
| **`handle` · `tap`** (기본, "제한 모드") | 이 두 연산자 안에서만 ThreadLocal **복원** | `handle`에서 `TRACE=t-ctx @parallel-N` |
| **`contextCapture()`** | 구독 시점의 **ThreadLocal 값을 Context로 캡처** | `main`의 `t-main`이 Context로 |
| **`Hooks.enableAutomaticContextPropagation()`** ("자동 모드") | **모든 연산자 경계**에서 Context → ThreadLocal 복원, 끝나면 정리 | `map`에서 `TRACE=t-auto @parallel-N`, 같은 워커의 다음 작업은 `null`(누수 없음) |

MDC는 `Slf4jThreadLocalAccessor`로 같은 방식이에요(MDC1: `MDC traceId=mdc-1 @parallel-N`). 이 접근자의 Context 키는 `cp.slf4j`이고, 값은 MDC 맵이에요(MDC2).

### 4.4 Spring Boot · WebFlux에서 켜기

| 설정 | 동작 |
|---|---|
| `spring.reactor.context-propagation=limited` (**기본**) | 자동 전파 끔. `handle`·`tap`에서만 복원 |
| `spring.reactor.context-propagation=auto` | Boot가 시작할 때 `Hooks.enableAutomaticContextPropagation()` 호출 |

5.4(필터가 `X-Trace-Id`를 Context에 넣고, 컨트롤러가 `Mono.delay` 뒤 `parallel`에서 MDC를 읽음):
- 기본: `Context=req-42 / map 안 MDC=null`
- `auto`: `Context=req-42 / map 안 MDC=req-42`

Micrometer Tracing을 쓰면 추적 정보(Observation)가 Context에 들어가고, `auto` 모드에서 로그 MDC의 `traceId`·`spanId`로 복원돼요. 자동 모드는 연산자마다 복원·정리를 하므로 **약간의 비용**이 있어요. 로그 상관관계가 필요할 때 켜요.

### 4.5 코루틴 — `PropagationContextElement` (Spring Framework 7.0)

Kotlin 코루틴도 재개될 때 스레드가 바뀌어요. Spring Framework 7.0의 `org.springframework.core.PropagationContextElement`는 코루틴의 `ThreadContextElement`로, **생성 시점의 ThreadLocal 스냅숏을 캡처해 코루틴이 재개될 때마다 복원**해요. `kotlinx-coroutines-reactor`가 있으면 코루틴 안의 Reactor Context에서 값을 꺼내 복원해요. Reactor 자동 전파가 켜져 있으면 Spring이 suspend 핸들러에 이 요소를 **자동으로** 붙여요([[15-15_Kotlin_코루틴과_스프링|15-15]] 5.3에서 실행 확인).

```kotlin
runBlocking(Dispatchers.IO + PropagationContextElement()) {
    suspendingFunction()          // delay 뒤에도 로그에 traceId
}
```

자세한 코루틴 연동은 [[15-15_Kotlin_코루틴과_스프링|15-15]]에서 다뤄요.

---

## 5. 🟡 코드로 보기

> 실험 공통: `TRACE`는 `ThreadLocal<String>`, `th()`는 스레드 이름(숫자는 `-N`). Reactor 3.8.7 · context-propagation 1.2.1 · Boot 4.1.1 · JDK 21.

### 5.1 ThreadLocal의 두 문제 — 실행해 보기

```java
TRACE.set("t-1");
Mono.just(1).publishOn(Schedulers.parallel()).map(x -> "TRACE=" + TRACE.get()).block();          // TL1

Scheduler one = Schedulers.newSingle("worker");
Mono.fromCallable(() -> { TRACE.set("주문A의 t-A"); return "A 처리"; }).subscribeOn(one).block();  // 지우지 않음
Mono.fromCallable(() -> "B가 읽은 TRACE=" + TRACE.get()).subscribeOn(one).block();                // TL2
```

```
TL1 main에서 ThreadLocal=t-1, publishOn 뒤 읽기 = TRACE=null @parallel-N
TL2 같은 워커 스레드를 쓰는 다음 요청 = A 처리 → B가 읽은 TRACE=주문A의 t-A (누수)
```

### 5.2 Reactor Context — 실행해 보기

```java
static Mono<String> readTrace(String where) {
    return Mono.deferContextual(ctx -> Mono.just(where + "=" + ctx.getOrDefault("traceId", "없음")));
}
readTrace("읽기").publishOn(Schedulers.parallel()).contextWrite(Context.of("traceId", "t-1"));               // CX1
Mono.just(1).contextWrite(Context.of("traceId", "t-1")).flatMap(x -> readTrace("읽기"));                    // CX2
readTrace("읽기").contextWrite(ctx -> ctx.put("traceId", "가까운 쪽")).contextWrite(ctx -> ctx.put("traceId", "먼 쪽"));  // CX3
pipeline.contextWrite(Context.of("traceId", "요청-1"));  pipeline.contextWrite(Context.of("traceId", "요청-2"));      // CX5
```

```
CX1 contextWrite 아래쪽에서 쓰고 위쪽에서 읽기 = 읽기=t-1
CX2 contextWrite가 읽는 곳보다 위에 있으면 = 읽기=없음
CX3 같은 키 두 번 = 읽기=가까운 쪽
CX4 flatMap 안쪽에서도 = [라떼=t-4, 모카=t-4]
CX5 같은 파이프라인, 구독마다 다른 Context = 주문 처리=요청-1 / 주문 처리=요청-2
CX6 불변: c0=Context1{a=1} c1=Context2{a=1, b=2}
CX7 없는 키를 get = NoSuchElementException: Context is empty
```

### 5.3 context-propagation — 실행해 보기

```java
ContextRegistry.getInstance().registerThreadLocalAccessor("traceId", TRACE);
Mono.just(1).publishOn(Schedulers.parallel()).map(x -> "TRACE=" + TRACE.get()).contextWrite(Context.of("traceId", "t-ctx"));      // CP0
Mono.just(1).publishOn(Schedulers.parallel()).handle((x, sink) -> sink.next("TRACE=" + TRACE.get())).contextWrite(…);            // CP1
TRACE.set("t-main"); readTrace("Context에서").publishOn(Schedulers.parallel()).contextCapture();                                 // CP2
Hooks.enableAutomaticContextPropagation();
Mono.just(1).publishOn(Schedulers.parallel()).map(x -> "TRACE=" + TRACE.get()).contextWrite(Context.of("traceId", "t-auto"));    // CP3
```

```
CP0 Hooks 없음: contextWrite → map에서 ThreadLocal = TRACE=null
CP1 Hooks 없음: handle에서 ThreadLocal = TRACE=t-ctx @parallel-N
CP2 contextCapture(): main의 ThreadLocal을 Context로 = Context에서=t-main
CP3 Hooks.enableAutomaticContextPropagation: map에서 ThreadLocal = TRACE=t-auto @parallel-N
CP4 자동 전파 후 같은 워커 = 다음 작업이 본 TRACE=null (복원 뒤 정리됨)
MDC1 Slf4jThreadLocalAccessor + 자동 전파 = MDC traceId=mdc-1 @parallel-N
MDC2 Context에 MDC 맵을 직접 = MDC traceId=mdc-ctx @parallel-N / Slf4jThreadLocalAccessor.KEY=cp.slf4j
```

### 5.4 ☕ Spring Café 실무 — WebFlux 추적 ID 필터

```java
@Configuration
class TraceConfig {
    TraceConfig() {
        ContextRegistry.getInstance().registerThreadLocalAccessor(new Slf4jThreadLocalAccessor("traceId"));  // ① MDC 등록
    }

    @Bean WebFilter traceFilter() {
        return (exchange, chain) -> {
            String id = Optional.ofNullable(exchange.getRequest().getHeaders().getFirst("X-Trace-Id"))
                .orElseGet(() -> UUID.randomUUID().toString());
            exchange.getResponse().getHeaders().set("X-Trace-Id", id);
            return chain.filter(exchange)
                .contextWrite(Context.of(Slf4jThreadLocalAccessor.KEY, Map.of("traceId", id)));   // ② 체인 맨 아래에서 쓰기
        };
    }
}
// application.properties
// spring.reactor.context-propagation=auto                                                         ③ 자동 복원
// logging.pattern.correlation=[%X{traceId:-}]
```

```
W1 기본(spring.reactor.context-propagation=limited) = Context=req-42 / map 안 MDC=null @parallel-N
W2 spring.reactor.context-propagation=auto          = Context=req-42 / map 안 MDC=req-42 @parallel-N
```

① MDC를 context-propagation에 등록. ② 필터의 `chain.filter(…)` **뒤에** `contextWrite` — 컨트롤러와 서비스 전체가 그 "위"라서 다 읽을 수 있어요. ③ 연산자 어디서 로그를 찍어도 MDC가 채워져요. 실제 서비스라면 직접 만들기보다 **Micrometer Tracing**(`traceId`·`spanId` 자동)을 써요.

> [!example] 🧪 직접 해보기
> 1. 5.4 필터에서 `contextWrite`를 `chain.filter(exchange)` **안쪽**(예: `Mono.just(exchange).contextWrite(…).flatMap(chain::filter)`)으로 옮기면 컨트롤러에서 보이는지 확인하세요.
> 2. 5.3 CP3에서 `Hooks.enableAutomaticContextPropagation()`을 빼고 `map` 대신 `tap`이나 `handle`을 써 보세요.
> 3. CX5처럼 같은 `pipeline`을 두 스레드에서 동시에 다른 Context로 구독해, 값이 섞이지 않는지 확인하세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`contextWrite`를 먼저(위에) 써야 아래에서 읽을 수 있다"
> **왜 그렇게 생각하기 쉬울까?** 코드는 위에서 아래로 실행된다고 생각하니까요.
> ✅ **사실**: Context는 **구독 신호**와 함께 아래 → 위로 올라가요. **읽는 곳보다 아래**에 써야 보여요(CX1 vs CX2).

> [!failure] ❌ 오해 2: "Context는 전역 저장소처럼 언제든 바꿀 수 있다"
> **왜 그렇게 생각하기 쉬울까?** `Map`처럼 생겼으니까요.
> ✅ **사실**: **불변**이고 **구독마다** 따로예요(CX5·CX6). 중간에 값을 "바꾸는" 게 아니라, 위쪽에 새 Context를 보여줄 뿐이에요. 요청 처리 중 변하는 상태 저장소로 쓰면 안 돼요.

> [!failure] ❌ 오해 3: "`spring.reactor.context-propagation=auto`만 켜면 MDC에 값이 들어간다"
> **왜 그렇게 생각하기 쉬울까?** 설정 이름이 "자동 전파"니까요.
> ✅ **사실**: 자동 모드는 **등록된 ThreadLocalAccessor**에 대해 **Context에 있는 값**을 복원할 뿐이에요. 누군가 Context에 값을 넣어야 하고(필터, Micrometer Tracing), 해당 ThreadLocal의 접근자가 등록돼 있어야 해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 공용 스레드에 ThreadLocal 남기기
> **증상**: 가끔 다른 사용자의 ID가 로그·감사 기록에 찍혀요.
> **원인**: `boundedElastic`·이벤트 루프는 여러 요청이 공유하는데, `ThreadLocal.set` 후 정리하지 않았어요(TL2).
> **해결**: 리액티브 코드에선 ThreadLocal에 **직접 쓰지 않기**. 값은 Context에, ThreadLocal은 context-propagation이 **복원·정리**하게.

> [!warning] ⚠️ 함정 2: 필터에서 `contextWrite` 위치 실수
> **증상**: 필터에서 넣은 값이 컨트롤러에서 `없음`.
> **원인**: `contextWrite`를 `chain.filter(exchange)` **앞쪽 흐름**에 붙였어요. 컨트롤러는 그 "아래"가 돼서 못 봐요.
> **해결**: 항상 `chain.filter(exchange).contextWrite(…)` 형태로 **맨 마지막**에.

> [!warning] ⚠️ 함정 3: 블로킹 브리지에서 Context 끊김
> **증상**: `block()`으로 감싼 레거시 코드, `CompletableFuture`로 넘긴 작업에서 추적 ID가 사라져요.
> **원인**: Context는 **Reactor 구독 체인 안에서만** 흘러요. `block()`·`toFuture()` 너머로는 안 가요.
> **해결**: 체인 밖으로 나갈 땐 `ContextSnapshot`(context-propagation)으로 캡처해 `wrap(Runnable)`하거나, `contextCapture()`로 반대 방향 연결.

**베스트 프랙티스**

- 요청 범위 값 = **Context**, 쓰기는 **`WebFilter`의 `chain.filter(…).contextWrite(…)`**.
- 읽기는 `deferContextual`, 없는 키는 `getOrDefault`·`getOrEmpty`.
- MDC·트레이싱 연동은 **context-propagation + `spring.reactor.context-propagation=auto`**, 추적 자체는 Micrometer Tracing에 맡기기.
- Context엔 **작은 불변 값**만(ID, 인증 객체 참조). 큰 객체나 변하는 상태는 넣지 않아요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스로 확인 1 — Context는 구독자에 붙어 있다 (펼치기)
> - 모든 Reactor 구독자는 `CoreSubscriber#currentContext()`를 가져요. 연산자는 위쪽에 구독할 때 **자기 구독자의 Context를 그대로** 물려줘요.
> - `contextWrite(…)`는 `FluxContextWrite`/`MonoContextWrite`(자동 전파가 켜져 있으면 `…RestoringThreadLocals` 변형)로, 위쪽에 구독할 때 `currentContext()`를 **바뀐 Context**로 돌려주는 구독자를 끼워요. 그래서 그 **위쪽**만 새 값을 봐요.
> - `Context.of`는 크기별 전용 클래스(`Context0`~`Context5`, 그 이상은 `ContextN`)를 써요(CX6의 `Context1`·`Context2`). `put`은 항상 새 객체.
>
> 📁 `reactor-core` 3.8.7 — `reactor.util.context.Context`, `Context1`~`Context5` · `ContextN`, `FluxContextWrite`

> [!info]- 🔬 소스로 확인 2 — 자동 전파와 Boot 설정 (펼치기)
> - `Hooks.enableAutomaticContextPropagation()`은 context-propagation이 클래스패스에 있을 때 연산자 조립에 훅을 걸어, 신호 전달 전후로 Context → ThreadLocal **복원과 정리**를 해요(`ContextPropagation`, `ContextPropagationSupport`). 제한 모드에선 `handle`·`tap`만 복원해요.
> - Spring Boot `ReactorAutoConfiguration`: `spring.reactor.context-propagation`(`ReactorProperties.ContextPropagationMode`, 기본 `LIMITED`)가 `AUTO`면 `Hooks.enableAutomaticContextPropagation()`을 호출해요(4.1.1 바이트코드).
> - `Slf4jThreadLocalAccessor`의 키는 `cp.slf4j`, 값은 지정한 MDC 키들의 맵이에요.
> - `PropagationContextElement`(spring-core 7.0, `@since 7.0`)는 생성자에서 `ContextSnapshotFactory.captureAll()`로 ThreadLocal을 캡처하고, 코루틴이 스레드에 올라올 때 `ThreadContextElement#updateThreadContext`로 복원해요.
>
> 📁 `reactor-core` 3.8.7 `Hooks` · `ContextPropagation`, `spring-boot-reactor` 4.1.1 `ReactorAutoConfiguration` · `ReactorProperties`, `context-propagation` 1.2.1, `spring-core` 7.0.9 `PropagationContextElement`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Reactor 3.1 (2017) | Context 도입: `subscriberContext(…)`로 쓰고 읽기 | |
> | 3.4 (2020) | **`contextWrite` · `deferContextual` · `ContextView`로** 분리, `subscriberContext` deprecated | 쓰기/읽기 API 구분 |
> | 3.5.0 (2022) | `subscriberContext` 제거, **`contextCapture()`** 추가(context-propagation 연동) | ThreadLocal → Context 캡처 |
> | 3.5.3 (2023) | **`Hooks.enableAutomaticContextPropagation()`** | 모든 연산자에서 ThreadLocal 복원 |
> | Spring Boot 3.2 (2023) | `spring.reactor.context-propagation=limited\|auto` | |
> | Spring Framework 7.0 (2025) | 코루틴용 `PropagationContextElement` | |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 리액티브에서 ThreadLocal은 **사라지고(스레드 전환) 새요(공용 워커)**.
> - **Reactor Context = 구독에 붙은 불변 맵**. `contextWrite`(아래) → `deferContextual`(위).
> - 같은 키는 **가까운 쪽** 승, `flatMap` 안쪽에도 전달, 구독마다 별개.
> - ThreadLocal이 꼭 필요하면 **context-propagation**: 기본은 `handle`·`tap`만, `Hooks.enableAutomaticContextPropagation()`이면 전부.
> - Boot: **`spring.reactor.context-propagation=auto`** + 접근자 등록 + 필터에서 `chain.filter(…).contextWrite(…)`.
> - 🔑 **한 문장 암기**: "**주머니(ThreadLocal) 말고 트레이 태그(Context) — 태그는 손님 쪽(아래)에서 붙이고 주방(위)에서 읽는다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[15-05_스케줄러와_스레드|15-05 스레드 전환]], [[15-02_Reactive_Streams와_배압|15-02 구독 신호의 방향]]
- 이 장을 기반으로 하는 개념: [[15-08_리액티브_테스트와_디버깅|15-08 Context 넣어 테스트]] → [[15-14_리액티브_보안|15-14 ReactiveSecurityContextHolder]] → [[15-15_Kotlin_코루틴과_스프링|15-15 코루틴 컨텍스트]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 각 결과는? (`readTrace`는 5.2와 같음)
- (a) `readTrace("x").contextWrite(Context.of("traceId", "A")).contextWrite(Context.of("traceId", "B"))`
- (b) `Mono.just(1).flatMap(i -> readTrace("x").contextWrite(Context.of("traceId", "A"))).contextWrite(Context.of("traceId", "B"))`
- (c) `readTrace("x").contextWrite(Context.of("user", "kim"))`

> [!success]- 정답과 해설
> (a) `x=A` — 읽는 곳에 가까운 `A`가 이겨요.
> (b) `x=A` — 안쪽 흐름의 `contextWrite(A)`가 바깥 `B`보다 읽는 곳에 가까워요.
> (c) `x=없음` — `traceId` 키가 없어 `getOrDefault`의 기본값.

**문제 2. (버그 찾기)** 이 WebFlux 코드의 문제 두 가지는?

```java
@Bean WebFilter userFilter() {
    return (exchange, chain) -> {
        CURRENT_USER.set(exchange.getRequest().getHeaders().getFirst("X-User"));   // ThreadLocal
        return chain.filter(exchange);
    };
}
@GetMapping("/me") Mono<String> me() {
    return userRepo.findByName(CURRENT_USER.get()).map(User::name);
}
```

> [!success]- 정답과 해설
> 1. **ThreadLocal을 지우지 않음** — 이벤트 루프 스레드에 남아 다음 요청이 앞 사용자로 조회될 수 있어요(TL2). 보안 사고예요.
> 2. **비동기 이후엔 값이 없을 수 있음** — 컨트롤러가 다른 스레드에서 실행되거나 이후 단계에서 `CURRENT_USER.get()`을 부르면 `null`(TL1).
>
> 고친 모습: 필터에서 `chain.filter(exchange).contextWrite(Context.of("user", name))`, 컨트롤러에서 `Mono.deferContextual(ctx -> userRepo.findByName(ctx.get("user")))`. 인증이라면 직접 만들지 말고 Spring Security의 `ReactiveSecurityContextHolder.getContext()`를 써요.

**문제 3. (설계 선택)** 로그마다 `traceId`를 남기고 싶어요. 다음 중 무엇이 가장 적절할까요? (A) 모든 메서드에 `traceId` 인자 추가 (B) ThreadLocal + 필터에서 `finally`로 정리 (C) Micrometer Tracing + `spring.reactor.context-propagation=auto` (D) Context에 넣고 로그마다 `deferContextual`로 꺼내 문자열에 붙이기

> [!success]- 정답과 해설
> **(C)**. 추적 ID 생성·전파(HTTP 헤더, 다른 서비스)를 Tracing이 하고, Context → MDC 복원은 자동 모드가 해 줘요. (A)는 침투적이고, (B)는 리액티브에서 사라짐·누수 문제가 있고, (D)는 동작은 하지만 모든 로그 호출을 바꿔야 해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. WebFlux에서 ThreadLocal을 쓰면 왜 안 되나요? 대안은요?
> 리액티브 파이프라인은 단계마다 다른 스레드에서 실행될 수 있어 ThreadLocal 값이 보이지 않고, 이벤트 루프나 `boundedElastic` 같은 공용 스레드에 정리하지 않은 값이 남아 다른 요청으로 새기도 합니다. 대안은 구독마다 붙는 불변 맵인 Reactor Context입니다. `contextWrite`로 구독자 쪽에서 쓰고 `deferContextual`로 읽으며, 구독 신호와 함께 아래에서 위로 전달되므로 읽는 곳보다 아래에 써야 합니다.
>
> ↳ **꼬리 질문**: 그래도 MDC 같은 ThreadLocal 기반 라이브러리를 써야 하면요? → Micrometer context-propagation에 ThreadLocalAccessor를 등록하면 Context와 ThreadLocal 사이를 캡처·복원해 줍니다. 기본은 `handle`·`tap`에서만 복원하고, `Hooks.enableAutomaticContextPropagation()`(Boot는 `spring.reactor.context-propagation=auto`)을 켜면 모든 연산자에서 복원하고 정리합니다.

> [!question]- Q. Spring Security는 리액티브에서 인증 정보를 어떻게 전달하나요?
> `ReactiveSecurityContextHolder`가 `SecurityContext`를 Reactor Context에 넣고, `ReactiveSecurityContextHolder.getContext()`가 `deferContextual`처럼 Context에서 꺼냅니다. 그래서 MVC의 `SecurityContextHolder`(ThreadLocal) 대신 이 API를 써야 합니다.

---

## ✅ 셀프 체크

- [ ] ThreadLocal의 "사라짐"과 "누수"를 예로 설명할 수 있다
- [ ] `contextWrite`·`deferContextual`의 위치 규칙을 그림으로 설명할 수 있다
- [ ] Context가 불변이고 구독마다 다르다는 걸 안다
- [ ] context-propagation의 제한 모드·`contextCapture`·자동 모드를 구분할 수 있다
- [ ] WebFlux 필터로 추적 ID를 Context에 넣고 MDC로 찍을 수 있다

## 📚 참고 자료

- [Reactor Reference — Adding a Context to a Reactive Sequence](https://projectreactor.io/docs/core/release/reference/advancedFeatures/context.html) · [Context-Propagation Support](https://projectreactor.io/docs/core/release/reference/advanced-contextPropagation.html)
- [Micrometer Context Propagation](https://docs.micrometer.io/context-propagation/reference/) · [Spring Boot — Logging · Correlation IDs](https://docs.spring.io/spring-boot/reference/actuator/tracing.html)
- 소스 대조: `reactor-core` 3.8.7 `Context` · `FluxContextWrite` · `Hooks`, spring-security-core 7.1.1 `ReactiveSecurityContextHolder`(키 `SecurityContext.class`, `deferContextual`), reactor-core 3.0.7 · 3.1.0 · 3.3.0 · 3.4.0 · 3.5.0 · 3.5.3 jar의 `subscriberContext` · `contextWrite` · `contextCapture` · `enableAutomaticContextPropagation` 존재 여부, `spring-boot-reactor` 4.1.1 `ReactorAutoConfiguration`(바이트코드), Boot 3.2.0 autoconfigure jar의 `ReactorProperties$ContextPropagationMode`, `spring-core` 7.0.9 `PropagationContextElement`
- 실행 확인: 연습 문제 1 (a)\~(c), ThreadLocal 사라짐·누수(TL1·TL2), Context 규칙(CX1\~CX7), context-propagation(CP0\~CP4, MDC1·MDC2), WebFlux 필터 → 컨트롤러 MDC(W1 기본 / W2 `auto`) — JDK 21
- 코루틴 `PropagationContextElement`는 [[15-15_Kotlin_코루틴과_스프링|15-15]]에서 Kotlin 2.3.21로 실행 확인(없으면 `null`, 있으면 `t-main`, `spring.reactor.context-propagation=auto`면 suspend 컨트롤러에서도 복원)
- 실행하지 않은 것: Micrometer Tracing 연동

---

⬅️ 이전: [[15-06_에러_처리와_재시도|15-06 에러 처리 · 재시도 · 타임아웃]] · 🗺 [[15-00_Reactor와_WebFlux_개요|파트 지도]] · ➡️ 다음: [[15-08_리액티브_테스트와_디버깅|15-08 리액티브 테스트와 디버깅]]
