---
id: "16-04"
title: "관측성 2: Observation과 분산 추적"
part: "16 Spring Boot 운영 · 관측성 · 배포"
track: "부트"
type: chapter
level: 심화
status: 완료
animation: 완료
star: true
verified: 2026-11-12
versions: "Spring Boot 4.1 · Micrometer Tracing 1.7 · OpenTelemetry Java 1.62"
tags: [spring, spring/boot]
---

# 16-04. 관측성 2: Observation과 분산 추적 🎬

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 요청 하나가 여러 서비스를 거칠 때 전체 경로를 어떻게 추적할까?
>
> 이 장을 마치면,
> - **Observation API**로 한 번 계측해 **메트릭과 트레이스를 함께** 얻는 원리를 설명할 수 있어요
> - **Trace · Span · 부모-자식 관계**와 **W3C `traceparent`** 헤더 전파를 실행 결과로 읽을 수 있어요
> - Micrometer Tracing의 **브리지(OpenTelemetry · Brave)**와 Boot 4의 **`spring-boot-starter-opentelemetry`** · OTLP 내보내기를 설정할 수 있어요
> - **로그 상관관계**(로그에 `traceId-spanId`), **샘플링**, **낮은/높은 카디널리티 키**를 구분해 쓸 수 있어요
> - 백엔드(Tempo · Zipkin · Jaeger)와 Boot 4.2의 **관측 규약 선택**을 알아요
>
> ⏱ 45분 · 난이도 🔴 심화 · 선수 지식: [[16-03_메트릭과_Micrometer|16-03 메트릭]], [[15-07_Context와_컨텍스트_전파|15-07 컨텍스트 전파]] · 📌 기준 Spring Boot 4.1 (확인 2026-11-12)

> **한 줄 요약**: Spring은 HTTP 요청·클라이언트 호출·DB 등을 **Observation**으로 계측하고, Observation 하나에 **핸들러 여러 개**가 붙어 **메트릭(타이머)과 트레이스(span)**를 동시에 만들어요. 서비스 경계에서는 `traceparent` 헤더로 **같은 traceId**가 이어지고, 각 구간이 부모-자식 **span**이 되어 Tempo·Zipkin·Jaeger에서 **폭포 그래프**로 보여요. Boot 4는 `spring-boot-starter-opentelemetry` 하나로 OpenTelemetry 브리지와 **OTLP 내보내기**를 구성하고, 로그에 `traceId-spanId`를 자동으로 붙여요.

🗺 **지금 어디쯤?** `부트` › `16 운영 · 관측성 · 배포` › **Observation과 분산 추적** — [[16-03_메트릭과_Micrometer|16-03]]의 메트릭에 트레이스를 더해 관측성 3요소를 완성해요. 마이크로서비스 관점은 [[20-09_MSA_관측성|20-09]]에서 이어져요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **Trace** | 요청 하나가 시스템을 지나간 **전체 여정**. `traceId`(32자 16진수)로 묶여요 |
| **Span** | 여정의 **한 구간**(서버 처리, 클라이언트 호출, 내부 작업). `spanId` · 부모 `spanId` · 시작/끝 · 속성 |
| **Observation** | Micrometer의 계측 단위. "이 구간을 관찰해" 하면 핸들러들이 메트릭·span·로그를 만들어요 |
| **컨텍스트 전파** | 서비스 경계를 넘을 때 `traceId`·`spanId`를 헤더(`traceparent`)로 넘기는 것 |
| **샘플링** | 모든 요청이 아니라 **일부만** 추적을 내보내는 것(비용 절감) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**가 주문 서비스 → 메뉴 서비스 → 재고 서비스로 나뉜 뒤, "주문이 가끔 3초 걸린다"는 신고가 왔어요.

1. **어느 서비스가 느린가?** — 각 서비스의 평균 응답 시간 메트릭은 다 괜찮았어요. 느린 요청 하나의 경로를 따라갈 방법이 없었어요.
2. **로그를 엮을 수 없다** — 세 서비스 로그를 시간으로 맞춰 보며 같은 요청을 추측했어요.
3. **계측 코드가 두 벌** — 메트릭용 타이머와 추적용 span 코드를 따로 넣다 보니 이름도 시간도 달랐어요.
4. **벤더 SDK에 종속** — 추적 도구를 바꾸려면 모든 서비스 코드를 고쳐야 했어요.

분산 추적은 1·2를 **traceId로 엮인 span 트리**로, Observation API는 3을 **한 번 계측 → 여러 결과**로, OpenTelemetry·OTLP는 4를 **표준 형식**으로 풀어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> - **Trace** = 주문 한 건에 붙는 **주문 번호표**. 카운터 → 주방 → 포장대를 지나도 같은 번호예요.
> - **Span** = 각 공정의 **작업 기록 카드**(누가, 언제 시작·끝, 무엇을). 카드에는 "이 일을 시킨 앞 공정 카드 번호(부모)"가 적혀 있어요.
> - **traceparent 헤더** = 다른 매장(서비스)으로 넘길 때 **번호표를 같이 보내는 것**.
> - **Observation** = 공정마다 붙이는 **"관찰 시작/끝" 버튼**. 누르면 시간 기록장(메트릭)과 작업 카드(span)가 **동시에** 채워져요.
> - **샘플링** = 모든 주문의 카드를 본사에 보내지 않고 **10장 중 1장**만 보내기.
>
> **비유와 실제가 다른 점**: 샘플링은 **trace 단위**로 정해져요. 앞 공정이 "보관 대상"으로 표시한 번호표(`-01` 플래그)는 뒤 공정도 따라서 보관해요(S2).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 Observation — 한 번 계측하면 메트릭 + 트레이스

```java
String brewed = Observation.createNotStarted("cafe.brew", observationRegistry)
    .contextualName("음료 추출")                         // span 이름
    .lowCardinalityKeyValue("menu.category", "coffee")   // 메트릭 태그 + span 속성
    .highCardinalityKeyValue("order.id", "42")           // span 속성에만
    .observe(() -> brew(menu));
```

```mermaid
flowchart LR
  O["Observation<br>cafe.brew"] --> M["DefaultMeterObservationHandler<br>→ Timer cafe.brew{menu.category, error}"]
  O --> T["TracingObservationHandler<br>→ Span '음료 추출' {menu.category, order.id}"]
  O --> L["(로그 상관관계)<br>MDC traceId·spanId"]
```

5.1 결과:
- 메트릭 `cafe.brew` 태그 = `[error=none, menu.category=coffee]` — **낮은 카디널리티 키만**(T3).
- span `음료 추출` 속성 = `[menu.category=coffee, order.id=42]` — **둘 다**(T2).
- 그래서 **주문 ID 같은 값은 high-cardinality 키**로: 트레이스에서 검색할 수 있고 메트릭 시계열은 늘지 않아요([[16-03_메트릭과_Micrometer|16-03]] 카디널리티).
- 애노테이션 `@Observed(name = "cafe.grind", contextualName = "원두 갈기", lowCardinalityKeyValues = {"bean", "arabica"})` + `management.observations.annotations.enabled=true` → 타이머 `cafe.grind{bean, class, method, error}`와 span `원두 갈기`(T4).
- Spring이 이미 Observation으로 계측하는 것: **HTTP 서버**(MVC·WebFlux), **HTTP 클라이언트**(`RestClient`·`WebClient`·`RestTemplate` — Boot가 만든 빌더를 쓸 때), JDBC(datasource-micrometer 등), 메시징(Kafka·RabbitMQ), `@Scheduled`, R2DBC …

### 4.2 Trace · Span · 전파

![[16-04-trace-waterfall.svg]]

1. **루트 span** — 요청이 `cafe-order`에 들어오며 `http post /orders/{name}`이 시작돼요.
2. **부르는 쪽 span** — 메뉴 서비스를 부르는 순간 `http get`(CLIENT)이 그 아래에 생겨요.
3. **서비스 넘기** — `traceparent` 헤더가 추적 번호를 실어 날라, 메뉴 서비스의 서버 span이 안쪽에 쌓여요.
4. **내 코드의 span** — `음료 추출`과 그 안의 `원두 갈기`가 계단처럼 붙어요.
5. **폭포 완성** — 부르는 쪽 76ms와 메뉴 서비스 30ms의 차이 46ms는 메뉴 서비스 바깥(연결, 전송, 변환)에서 쓴 시간이에요.

그림의 숫자는 아래 표(5.1에서 수집)의 값이에요.

5.1에서 수집한 span 5개(모두 같은 traceId `2db6d657…`):

| 서비스 | span 이름 | 종류 | 부모 | 시작 | 길이 |
|---|---|---|---|---|---|
| cafe-order | `http post /orders/{name}` | SERVER | (루트) | +0ms | 147ms |
| cafe-order | `http get` | CLIENT | `http post /orders/{name}` | +45ms | 76ms |
| cafe-menu | `http get /menus/{name}` | SERVER | `http get`(클라이언트) | +58ms | 30ms |
| cafe-order | `음료 추출` | INTERNAL | `http post /orders/{name}` | +122ms | 21ms |
| cafe-order | `원두 갈기` | INTERNAL | `음료 추출` | +126ms | 7ms |

- 메뉴 서비스가 받은 헤더: `traceparent: 00-2db6d6572dad539823d66cf76ec49744-23290a8b64f4b266-03` — 형식은 `버전-traceId-부모spanId-플래그`. 부모 spanId `23290a8b…`가 주문 서비스의 **클라이언트 span**이에요. 플래그 `01`은 "샘플링됨", `02`는 W3C Trace Context 레벨 2의 "trace ID가 무작위" 표시라 `03`이에요.
- 기본 전파 형식: **생성은 W3C**, 받을 때는 **W3C · B3 · B3 멀티 헤더**를 모두 읽어요(`management.tracing.propagation.produce=[W3C]`, `consume=[W3C, B3, B3_MULTI]`). 옛 Zipkin/Sleuth 시스템과 섞여도 받아들여요.
- **같은 스레드 밖**(비동기·리액티브)으로 갈 땐 컨텍스트 전파가 필요해요 — `@Async` 실행기는 Boot가 감싸고, Reactor는 `spring.reactor.context-propagation=auto`([[15-07_Context와_컨텍스트_전파|15-07]]).

### 4.3 브리지와 내보내기 — Boot 4

| 구성 | 의존성(Boot 4) | 설명 |
|---|---|---|
| **OpenTelemetry + OTLP** | `spring-boot-starter-opentelemetry` | Micrometer Tracing **OTel 브리지** + OTel SDK + **OTLP 내보내기**(트레이스·메트릭·로그) |
| Brave + Zipkin | `spring-boot-starter-zipkin`(+ `micrometer-tracing-bridge-brave`) | Zipkin 형식 |

```properties
spring.application.name=cafe-order                                                     # → 리소스 service.name
management.tracing.sampling.probability=1.0                                            # 기본 0.1
management.opentelemetry.tracing.export.otlp.endpoint=http://otel-collector:4318/v1/traces
# Boot 3의 management.otlp.tracing.endpoint는 4.0.0부터 이 이름으로(옛 이름은 error 수준 deprecated)
```

- 5.1 T5: 가짜 OTLP 수신기가 **`POST 2회, 1,898바이트, Content-Type=application/x-protobuf`**를 받았어요. 기본 전송은 HTTP(`transport=http`), 일괄 내보내기(`schedule-delay` 기본 5초, 실험은 100ms).
- 코드는 **Micrometer Tracing/Observation API만** 써요. 브리지를 Brave로 바꿔도 코드는 그대로예요.
- 보통은 앱 → **OpenTelemetry Collector** → 백엔드(Tempo·Jaeger·Zipkin·상용 APM)로 보내요. 앱은 OTLP만 알면 돼요.

### 4.4 로그 상관관계

Boot는 추적이 켜져 있으면 로그에 상관관계 ID를 자동으로 넣어요(5.2).

```
2026-11-12T00:15:08.843Z  INFO 16223 --- [cafe-menu] [o-auto-1-exec-1] [8edfa502550ded8f6f0325dff42aae19-bf7b9faadc44cd6f] cafe.menu : 메뉴 조회 latte
```

- `[traceId-spanId]` 부분이 기본 로그 형식의 상관관계 칸(`logging.pattern.correlation`)이에요. MDC에도 `traceId`·`spanId`가 있어(T1: 두 서비스 모두 같은 `MDC traceId`) JSON 로그·구조화 로그에서 필드로 쓸 수 있어요.
- 로그 백엔드(Loki·Elasticsearch)에서 traceId로 검색하면 **여러 서비스 로그가 한 요청 단위**로 모여요.
- **배기지(baggage)**: `management.tracing.baggage.remote-fields=cafe-store`처럼 업무 값(매장 ID)을 헤더로 함께 전파하고, `correlation.fields`로 MDC에 넣을 수 있어요.

### 4.5 샘플링

| 상황(5.3) | 결과 |
|---|---|
| 기본 `sampling.probability=0.1`, 요청 200건 | 내보낸 span **21개**(약 10%) |
| 상위 서비스가 `traceparent …-01`(샘플링됨)을 보냄 | 이 서비스도 **반드시 기록**, 같은 traceId·부모 spanId로 이어짐 |

- 샘플러는 **부모 기반 + traceId 비율**(`parent-based-trace-id-ratio`)이에요. 루트에서 정한 결정을 하위 서비스가 따라야 trace가 **중간에 끊기지 않아요**.
- 개발·스테이징은 1.0, 운영은 트래픽에 맞게 낮추고, 오류 trace를 놓치지 않으려면 **Collector의 tail 샘플링**(끝난 뒤 오류·지연 trace만 보존)을 써요.
- 메트릭 쪽 **exemplar**(`management.tracing.exemplars.include=sampled-traces`): Prometheus 히스토그램 버킷에 샘플 traceId를 붙여 "p99 막대 → 그 trace"로 바로 이동할 수 있어요.

### 4.6 백엔드와 관측 규약

| 백엔드 | 특징 |
|---|---|
| **Grafana Tempo** | 오브젝트 스토리지 기반, Grafana에서 Loki·Prometheus와 연결 |
| **Jaeger** | CNCF, OTLP 직접 수신 |
| **Zipkin** | 가장 오래된 오픈소스, Brave 생태계 |

- **관측 규약(conventions)**: 이름·태그가 Micrometer 방식(`http.server.requests`, `uri`, `status`)인지, OpenTelemetry 시맨틱 규약(`http.server.request.duration`, `http.route`, `http.response.status_code`)인지의 문제예요. **Boot 4.2**(이 글 기준 RC2, 미출시)에는 `management.observations.conventions=micrometer | open-telemetry`(기본 `micrometer`)가 추가될 예정이에요. 4.1에선 사용자 정의 `ObservationConvention` 빈으로 바꿔요.

---

## 5. 🟡 코드로 보기

> 실험 공통: Spring Boot 4.1.1(MVC + `spring-boot-starter-restclient` + `spring-boot-starter-opentelemetry` + `spring-boot-starter-aspectj`) · Micrometer Tracing 1.7.1 · OpenTelemetry Java 1.62.0 · JDK 21. 두 앱(`cafe-order` → `cafe-menu`)을 띄우고, span은 사용자 정의 `SpanExporter` 빈으로 수집하면서 OTLP는 JDK `HttpServer`로 만든 가짜 수신기로 보냈어요.

### 5.1 두 서비스 추적 — 실행해 보기

```java
// cafe-order
@PostMapping("/orders/{name}") Map<String, Object> order(@PathVariable String name) {
    Map<?, ?> m = menuClient.get().uri("/menus/{n}", name).retrieve().body(Map.class);       // Boot RestClient.Builder로 만든 클라이언트
    String brewed = Observation.createNotStarted("cafe.brew", obs).contextualName("음료 추출")
        .lowCardinalityKeyValue("menu.category", "coffee").highCardinalityKeyValue("order.id", "42")
        .observe(() -> { brewer.grind(); sleep(10); return name + " 완성"; });
    return Map.of("메뉴 서비스 응답", m, "결과", brewed, "주문 서비스 MDC traceId", MDC.get("traceId"));
}
// cafe-menu
@GetMapping("/menus/{name}") Map<String, String> menu(@PathVariable String name, @RequestHeader("traceparent") String tp) {
    return Map.of("menu", name, "받은 traceparent", tp, "MDC traceId", MDC.get("traceId"), "MDC spanId", MDC.get("spanId"));
}
@Bean SpanExporter collect() { return new Collect(); }      // OTel SDK가 이 빈에도 span을 보냄
```

```
T1 주문 응답 = {"주문 서비스 MDC traceId":"2db6d6572dad539823d66cf76ec49744",
   "메뉴 서비스 응답":{"MDC traceId":"2db6d6572dad539823d66cf76ec49744","받은 traceparent":"00-2db6d6572dad539823d66cf76ec49744-23290a8b64f4b266-03",
   "MDC spanId":"1a81c4f2b3298a49","menu":"latte"},"결과":"latte 완성"}
T2 수집된 span 5개, traceId 종류 1개 = [2db6d6572dad539823d66cf76ec49744]
   cafe-order | http post /orders/{name} kind=SERVER   span=176c2e8352c59ad9 parent=(없음/루트)  +0ms   147ms attrs=[exception=none, http.url=/orders/latte, method=POST, outcome=SUCCESS, status=200, uri=/orders/{name}]
   cafe-order | http get                 kind=CLIENT   span=23290a8b64f4b266 parent=http post…  +45ms  76ms  attrs=[client.name=127.0.0.1, …, uri=/menus/{n}]
   cafe-menu  | http get /menus/{name}   kind=SERVER   span=1a81c4f2b3298a49 parent=http get     +58ms  30ms  attrs=[…, uri=/menus/{name}]
   cafe-order | 음료 추출                 kind=INTERNAL span=585d0349c79f4f0d parent=http post…  +122ms 21ms  attrs=[menu.category=coffee, order.id=42]
   cafe-order | 원두 갈기                 kind=INTERNAL span=3e7b8553fdf9929b parent=음료 추출   +126ms 7ms   attrs=[bean=arabica, class=…Brewer, method=grind]
T3 cafe.brew 타이머 태그(메트릭) = [[tag(error=none), tag(menu.category=coffee)]]
T4 cafe.grind(@Observed) 타이머 태그 = [[tag(bean=arabica), tag(class=…Brewer), tag(error=none), tag(method=grind)]]
T5 OTLP 수신기: POST 2회, 1898바이트, Content-Type=application/x-protobuf
```

### 5.2 로그 상관관계 — 실행해 보기

```
2026-11-12T00:15:08.843Z  INFO 16223 --- [cafe-menu] [o-auto-1-exec-1] [8edfa502550ded8f6f0325dff42aae19-bf7b9faadc44cd6f] cafe.menu : 메뉴 조회 latte
```

### 5.3 샘플링 — 실행해 보기

```
S1 기본 샘플링(0.1)으로 요청 200건 → 내보낸 span 21개
S2 상위가 sampled(-01) traceparent 보냄 → 응답 {"MDC traceId":"4bf92f3577b34da6a3ce929d0e0e4736",
   "받은 traceparent":"00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01",…}
   / 내보낸 span [4bf92f3577b34da6a3ce929d0e0e4736 parent=00f067aa0ba902b7]
```

### 5.4 ☕ Spring Café 실무 — 관측성 설정 한 세트

```yaml
spring:
  application.name: cafe-order                   # ① 서비스 이름 = 추적의 service.name, 메트릭 태그
management:
  tracing:
    sampling.probability: 0.2                    # ② 운영 비율 (Collector tail 샘플링과 함께)
    baggage:
      remote-fields: cafe-store                  # ③ 매장 ID를 서비스 간 전파
      correlation.fields: cafe-store             #    로그 MDC에도
  opentelemetry:
    resource-attributes:
      deployment.environment: prod               # ④ 환경 구분
    tracing.export.otlp.endpoint: http://otel-collector:4318/v1/traces
  otlp.metrics.export.url: http://otel-collector:4318/v1/metrics   # ⑤ 메트릭도 OTLP로(선택)
  observations.annotations.enabled: true         # ⑥ @Observed
```

```java
@Service
class PaymentService {
    @Observed(name = "cafe.payment", contextualName = "결제", lowCardinalityKeyValues = {"pg", "toss"})   // ⑦ 업무 구간
    Receipt pay(Order o) { … }
}
```

① 서비스 이름은 필수. ② 비율 + tail 샘플링으로 오류 trace 보존. ③ 업무 키 전파는 배기지로(카디널리티 주의 — 메트릭 태그로는 쓰지 않기). ④ 리소스 속성으로 환경·버전. ⑤ 메트릭을 Prometheus 대신 OTLP로 보낼 수도 있어요. ⑥⑦ 업무 구간은 `@Observed`로 메트릭 + span 한 번에. (Collector·백엔드가 없어 이 묶음은 실행하지 않았고, 개별 동작은 5.1~5.3에서 확인했어요.)

> [!example] 🧪 직접 해보기
> 1. 5.1에서 `RestClient.builder()`(Boot 빌더가 아닌 정적 빌더)로 바꾸면 클라이언트 span과 `traceparent` 헤더가 어떻게 되는지 확인하세요.
> 2. `management.tracing.propagation.produce=B3`으로 바꾸고 메뉴 서비스가 받은 헤더 이름을 보세요.
> 3. `highCardinalityKeyValue("order.id", …)`를 `lowCardinalityKeyValue`로 바꾸고 `cafe.brew` 타이머 수가 주문마다 늘어나는지 확인하세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "메트릭과 트레이스는 따로 계측해야 한다"
> **왜 그렇게 생각하기 쉬울까?** 도구가 다르니까요(Prometheus vs Tempo).
> ✅ **사실**: Observation 하나에 핸들러가 붙어 타이머와 span이 **같은 이름·시간**으로 만들어져요(T2·T3). 업무 구간은 `@Observed`나 `Observation.observe()` 한 번이면 돼요.

> [!failure] ❌ 오해 2: "아무 HTTP 클라이언트나 쓰면 traceparent가 자동으로 붙는다"
> **왜 그렇게 생각하기 쉬울까?** 서버 쪽은 자동이니까요.
> ✅ **사실**: Boot가 **관측 레지스트리를 설정한 빌더**(`RestClient.Builder`·`WebClient.Builder` 빈)로 만든 클라이언트만 자동 계측돼요. 직접 `RestClient.builder()`로 만들면 `observationRegistry(…)`를 붙여야 해요.

> [!failure] ❌ 오해 3: "샘플링 비율을 서비스마다 따로 정하면 그만큼씩 기록된다"
> **왜 그렇게 생각하기 쉬울까?** 각자 설정값이 있으니까요.
> ✅ **사실**: 부모 기반 샘플러라 **루트의 결정을 따라요**(S2). 하위 서비스 비율은 자기가 루트일 때만 의미가 있어요. 결정이 엇갈리면 trace가 중간에 끊겨요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 끊긴 trace
> **증상**: 주문 서비스 trace에 메뉴 서비스 구간이 없고, 메뉴 서비스엔 별도 trace가 생겨요.
> **원인**: 정적 빌더로 만든 HTTP 클라이언트(헤더 미전파), 비동기 실행기·리액티브 체인에서 컨텍스트 미전파.
> **해결**: Boot 빌더 빈 사용, `@Async`는 Boot 실행기, 리액티브는 `spring.reactor.context-propagation=auto`.

> [!warning] ⚠️ 함정 2: 운영에서 샘플링 1.0
> **증상**: Collector·백엔드 비용과 앱 CPU·네트워크가 크게 늘었어요.
> **원인**: 개발 설정(1.0)이 운영에 그대로.
> **해결**: 운영은 낮은 비율 + tail 샘플링, 프로필별 설정.

> [!warning] ⚠️ 함정 3: span 속성에 개인 정보
> **증상**: 추적 백엔드에서 고객 전화번호·카드 정보가 검색돼요.
> **원인**: `highCardinalityKeyValue`에 요청 본문 값을 그대로 넣었어요.
> **해결**: 식별자만(해시·내부 ID), 민감 값은 넣지 않기, Collector에서 속성 필터링.

**베스트 프랙티스**

- `spring.application.name` 필수, 리소스 속성으로 환경·버전.
- 계측은 **Observation(`@Observed`)** 하나로, 낮은 카디널리티 = 메트릭 태그, 높은 카디널리티 = span 속성.
- 전파는 W3C 기본, 클라이언트는 Boot 빌더로.
- 앱 → **OTLP → Collector** → 백엔드, 샘플링은 비율 + tail.
- 로그엔 traceId(기본 상관관계), 메트릭엔 exemplar로 세 축을 연결.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스로 확인 1 — Boot 4 설정 기본값과 이름 변경 (펼치기)
> - `spring-boot-micrometer-tracing` 4.1.1 메타데이터: `management.tracing.sampling.probability` **0.1**, `propagation.produce` `[W3C]`, `propagation.consume` `[W3C, B3, B3_MULTI]`, `baggage.enabled`·`baggage.correlation.enabled` true, `exemplars.include` `sampled-traces`.
> - `spring-boot-opentelemetry` 4.1.1: `management.opentelemetry.tracing.sampler` `parent-based-trace-id-ratio`, `tracing.export.otlp.transport` `http`, `schedule-delay` `5s`, `max-batch-size` 512. 옛 `management.otlp.tracing.endpoint`(3.5.0엔 있음)는 **`deprecation: error, since 4.0.0, replacement management.opentelemetry.tracing.export.otlp.endpoint`**.
> - Maven Central: `spring-boot-starter-opentelemetry`는 4.0.0-M1부터, `spring-boot-starter-zipkin` 4.1.1 있음.
>
> 📁 `spring-boot-micrometer-tracing` · `spring-boot-opentelemetry` 4.1.1 설정 메타데이터, `spring-boot-actuator-autoconfigure` 3.5.0, Maven Central 메타데이터

> [!info]- 🔬 소스로 확인 2 — Observation 핸들러와 4.2 규약 (펼치기)
> - Boot는 `ObservationRegistry`에 `DefaultMeterObservationHandler`(메트릭)와 Micrometer Tracing의 `TracingObservationHandler`들(span 생성, 전파용 `PropagatingSenderTracingObservationHandler` · `PropagatingReceiverTracingObservationHandler`)을 등록해요. 낮은 카디널리티 키는 양쪽, 높은 카디널리티 키는 span에만 쓰여요(T3).
> - Boot 4.2.0-RC2 `spring-boot-micrometer-observation`: `management.observations.conventions`(타입 `SemanticConventions`: `MICROMETER` · `OPEN_TELEMETRY`, 기본 `micrometer`), `@ConditionalOnSemanticConventions`. 정식 출시 전이라 바뀔 수 있어요.
>
> 📁 `micrometer-tracing` 1.7.1, `spring-boot-micrometer-observation` 4.2.0-RC2 jar

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | 2015~2022 | **Spring Cloud Sleuth**(Brave 기반), 3.1.x가 마지막 | Boot 2 시대의 추적 |
> | **Boot 3.0 (2022)** | **Micrometer Tracing + Observation API**(Micrometer 1.10), Sleuth 대체 | 한 번 계측 → 메트릭 + 트레이스 |
> | Boot 3.1 · 3.2 | 3.1: OTLP 추적 내보내기(`management.otlp.tracing.endpoint`), 3.2: 로그 상관관계(`logging.pattern.correlation`) | 3.0.0 · 3.1.0 · 3.2.0 메타데이터 비교 |
> | **Boot 4.0 (2025)** | **`spring-boot-starter-opentelemetry`**, 설정이 `management.opentelemetry.*`로 | 4.0.0-M1부터 |
> | Boot 4.1 | 이 장의 기준 | |
> | Boot 4.2 (RC2) | `management.observations.conventions`(micrometer / open-telemetry) | 출시 전 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **Observation 하나 → 메트릭(낮은 카디널리티 태그) + span(낮은 + 높은 카디널리티 속성)**.
> - Trace = traceId로 묶인 span 트리, 경계는 **`traceparent`**(W3C).
> - Boot 4: **`spring-boot-starter-opentelemetry`** + `management.opentelemetry.tracing.export.otlp.endpoint`.
> - 로그엔 `[traceId-spanId]` 자동, MDC에도.
> - 샘플링 기본 **0.1**, 부모 기반 — 루트 결정을 따름.
> - 클라이언트는 **Boot 빌더**로, 비동기는 컨텍스트 전파.
> - 🔑 **한 문장 암기**: "**번호표(traceId)는 매장을 넘어도 그대로, 공정 카드(span)엔 앞 공정 번호(부모) — 관찰 버튼(Observation) 한 번에 시간 장부와 작업 카드가 함께 채워진다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[16-03_메트릭과_Micrometer|16-03 메트릭]], [[15-07_Context와_컨텍스트_전파|15-07 컨텍스트 전파]], [[07-02_RestClient|07-02 RestClient]]
- 이 장을 기반으로 하는 개념: [[20-09_MSA_관측성|20-09 MSA 관측성]] → [[22-00_운영과_트러블슈팅_개요|22부 트러블슈팅]]

---

## 11. 🏋️ 연습 문제

**문제 1. (해석)** 메뉴 서비스가 받은 `traceparent: 00-2db6d6572dad539823d66cf76ec49744-23290a8b64f4b266-03`에서 (a) traceId (b) 이 헤더를 보낸 span (c) 샘플링 여부는?

> [!success]- 정답과 해설
> (a) `2db6d6572dad539823d66cf76ec49744`. (b) spanId `23290a8b64f4b266` — 주문 서비스의 **클라이언트 span**(`http get`), 메뉴 서비스 서버 span의 부모가 돼요(T2). (c) 플래그 `03`의 최하위 비트 `01`이 켜져 있으니 **샘플링됨**(`02`는 무작위 traceId 표시).

**문제 2. (버그 찾기)** 문제 세 가지는?

```java
@Service
class StockClient {
    private final RestClient client = RestClient.builder().baseUrl("http://stock").build();         // ①
    int check(String menu, String customerPhone) {
        return Observation.createNotStarted("stock.check", registry)
            .lowCardinalityKeyValue("customer.phone", customerPhone)                                   // ②
            .observe(() -> client.get().uri("/stock/{m}", menu).retrieve().body(Integer.class));
    }
}
// application-prod.yml: management.tracing.sampling.probability: 1.0                                  // ③
```

> [!success]- 정답과 해설
> ① **정적 빌더** — 관측 레지스트리가 없어 클라이언트 span·`traceparent`가 빠져 trace가 끊겨요. Boot `RestClient.Builder` 빈을 주입받아요.
> ② **전화번호를 low-cardinality 키로** — 메트릭 시계열 폭발 + 개인 정보 노출. 넣지 않거나, 필요하면 해시한 내부 ID를 high-cardinality로.
> ③ **운영 샘플링 1.0** — 비용 폭증. 낮은 비율 + tail 샘플링.

**문제 3. (설계 선택)** 오류가 난 요청의 trace는 100% 보고 싶지만 전체 비용은 줄이고 싶어요. 어떻게 할까요?

> [!success]- 정답과 해설
> 앱의 head 샘플링으로는 요청 시작 시점에 오류 여부를 알 수 없어요. 앱은 비교적 높은 비율(또는 1.0)로 OTLP를 Collector에 보내고, **Collector의 tail 샘플링**으로 "오류·지연 trace는 전부, 나머지는 일부"를 보존해요. 앱과 Collector 사이 비용이 부담되면 앱 비율을 중간 정도로 두고 오류 로그·메트릭 exemplar로 보완해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring Boot 3/4에서 분산 추적은 어떻게 동작하나요?
> Spring은 HTTP 서버·클라이언트·메시징 등을 Micrometer Observation으로 계측하고, Observation에 메트릭 핸들러와 Micrometer Tracing 핸들러가 붙어 타이머와 span을 함께 만듭니다. 서비스 경계에서는 W3C `traceparent` 헤더로 traceId와 부모 spanId가 전파돼 같은 trace의 부모-자식 span이 되고, 로그에도 traceId·spanId가 MDC로 들어갑니다. Boot 4에선 `spring-boot-starter-opentelemetry`로 OpenTelemetry 브리지와 OTLP 내보내기를 구성해 Collector를 거쳐 Tempo·Jaeger 같은 백엔드로 보냅니다.
>
> ↳ **꼬리 질문**: low/high cardinality key value의 차이는요? → 낮은 카디널리티 키는 메트릭 태그와 span 속성 둘 다에, 높은 카디널리티 키는 span 속성에만 들어갑니다. 주문 ID처럼 값이 많은 것은 high로 둬야 메트릭 시계열이 폭증하지 않습니다.

---

## ✅ 셀프 체크

- [ ] Observation이 메트릭과 span을 함께 만드는 구조를 설명할 수 있다
- [ ] trace·span·부모 관계와 `traceparent` 형식을 읽을 수 있다
- [ ] Boot 4에서 OpenTelemetry·OTLP 내보내기를 설정할 수 있다
- [ ] 로그 상관관계·배기지·샘플링을 설명할 수 있다
- [ ] 낮은/높은 카디널리티 키를 구분해 쓸 수 있다

## 📚 참고 자료

- [Spring Boot Reference — Tracing](https://docs.spring.io/spring-boot/reference/actuator/tracing.html) · [Observability](https://docs.spring.io/spring-boot/reference/actuator/observability.html)
- [Micrometer Observation](https://docs.micrometer.io/micrometer/reference/observation.html) · [Micrometer Tracing](https://docs.micrometer.io/tracing/reference/) · [W3C Trace Context](https://www.w3.org/TR/trace-context-2/)
- 소스 대조: `spring-boot-micrometer-tracing` · `spring-boot-opentelemetry` 4.1.1 설정 메타데이터, `spring-boot-actuator-autoconfigure` 3.0.0 · 3.1.0 · 3.5.0 메타데이터, `spring-boot` 3.1.0 · 3.2.0 메타데이터(`logging.pattern.correlation`), `spring-boot-micrometer-observation` 4.2.0-RC2(`SemanticConventions`), Maven Central(`spring-boot-starter-opentelemetry` 첫 버전 4.0.0-M1, Sleuth 마지막 3.1.11)
- 실행 확인: 두 서비스 trace·span 트리·`traceparent`·MDC(T1·T2), Observation 메트릭 태그·`@Observed`(T3·T4), OTLP 전송(T5), 로그 상관관계(5.2), 샘플링·부모 기반 결정(S1·S2) — Boot 4.1.1 · OTel Java 1.62.0 · JDK 21
- 실행하지 않은 것: OpenTelemetry Collector·Tempo·Jaeger·Zipkin 백엔드, Brave 브리지, 배기지, exemplar, Boot 4.2 규약 선택, 5.4 설정 묶음, 🧪 1~3

---

⬅️ 이전: [[16-03_메트릭과_Micrometer|16-03 관측성 1]] · 🗺 [[16-00_부트_운영과_배포_개요|파트 지도]] · ➡️ 다음: [[16-05_실행_가능한_JAR_구조|16-05 실행 가능한 JAR의 구조]]
