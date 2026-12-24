---
id: "16-03"
title: "관측성 1: 메트릭과 Micrometer"
part: "16 Spring Boot 운영 · 관측성 · 배포"
track: "부트"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-11-12
versions: "Spring Boot 4.1 · Micrometer 1.17 · Prometheus Java client 1.7"
tags: [spring, spring/boot]
---

# 16-03. 관측성 1: 메트릭과 Micrometer

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 요청 수·응답 시간·에러율은 어떻게 수집할까?
>
> 이 장을 마치면,
> - 관측성 3요소(**메트릭 · 로그 · 트레이스**)의 역할을 구분할 수 있어요
> - Micrometer의 **`MeterRegistry` 퍼사드**와 계측 타입(**Counter · Gauge · Timer · DistributionSummary**)을 골라 쓸 수 있어요
> - **태그와 카디널리티 폭발**을 이해하고 `MeterFilter`로 막을 수 있어요
> - Boot가 기본으로 주는 메트릭(JVM · HTTP · Tomcat · 실행기 …)과 **`http.server.requests`의 태그**를 읽을 수 있어요
> - **Prometheus** 형식으로 내보내고, **`@Timed` · `@Counted` · `@MeterTag`를** 쓸 수 있어요
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[16-01_Actuator|16-01 Actuator]] · 📌 기준 Spring Boot 4.1 · Micrometer 1.17 (확인 2026-11-12)

> **한 줄 요약**: **Micrometer**는 메트릭계의 SLF4J예요. 코드는 `MeterRegistry`에 **이름 + 태그**로 계측기(Counter·Gauge·Timer·DistributionSummary)를 만들고, 어디로 보낼지(Prometheus·OTLP·Datadog…)는 **레지스트리 의존성**이 정해요. Boot는 JVM·HTTP 요청·커넥션 풀 등 **기본 메트릭을 자동으로** 붙여 주고, `/actuator/prometheus`로 내보내요. 태그 값이 끝없이 늘어나는 것(사용자 ID, 원시 URL)은 **시계열 폭발**을 일으키니 막아야 해요.

🗺 **지금 어디쯤?** `부트` › `16 운영 · 관측성 · 배포` › **메트릭** — 관측성의 첫 번째 축이에요. 다음 장 [[16-04_Observation과_분산_추적|16-04]]에서 Observation API로 메트릭과 트레이스를 한 번에 만들어요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **메트릭** | 시간에 따라 집계된 숫자(요청 수, 지연 분포, 메모리) — "얼마나·얼마나 자주" |
| **로그** | 개별 사건의 기록 — "무슨 일이" |
| **트레이스** | 요청 하나가 여러 구성 요소를 지나간 경로와 시간 — "어디서 느렸나" |
| **계측기(Meter)** | 이름 + 태그로 식별되는 메트릭 하나. 이름·태그 조합마다 **시계열 하나** |
| **카디널리티** | 한 메트릭 이름에 생기는 **태그 값 조합의 수**. 많을수록 저장·비용 폭증 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 운영 초기의 질문들이에요.

1. **"지금 느린가?"** — 로그를 grep해서 응답 시간을 눈으로 세었어요. 평균은 괜찮아 보였는데 일부 손님은 5초씩 기다렸어요(평균이 꼬리 지연을 숨김).
2. **"언제부터 오류가 늘었나?"** — 시간대별 집계가 없어 장애 시작 시점을 추정했어요.
3. **도구를 바꾸려니 코드 전체 수정** — 모니터링 SaaS를 바꾸자 그 회사 SDK 호출을 모든 코드에서 바꿔야 했어요.
4. **사용자별 방문 수를 메트릭으로** — 태그에 사용자 ID를 넣었다가 메트릭 저장소 비용이 폭증했어요.

Micrometer는 1·2를 **표준 계측기와 분포(히스토그램·분위수)로**, 3을 **벤더 중립 퍼사드**로 풀고, 4는 설계 규칙(카디널리티 관리)으로 막아요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> - **Counter** = 출입문 **카운터 클릭기**. 올라가기만 해요(주문 수).
> - **Gauge** = **대기열 전광판**. 지금 몇 명인지, 올라갔다 내려갔다 해요(대기 주문 수).
> - **Timer** = 주문별 **스톱워치 + 기록장**. 횟수·총 시간·최대·분포(추출 시간).
> - **DistributionSummary** = 시간이 아닌 값의 기록장(결제 금액 분포).
> - **태그** = 기록장의 **칸 나누기**(메뉴별, 채널별). 칸이 "손님 이름별"이 되면 기록장이 끝없이 두꺼워져요(카디널리티 폭발).
> - **Micrometer** = 어느 본사(Prometheus·Datadog…)에 보고하든 **같은 양식**으로 적는 표준 장부.
>
> **비유와 실제가 다른 점**: 메트릭은 개별 사건을 기억하지 않아요. "3번 손님이 왜 늦었나"는 트레이스·로그로 봐요([[16-04_Observation과_분산_추적|16-04]]).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 관측성 3요소

| | 메트릭 | 로그 | 트레이스 |
|---|---|---|---|
| 질문 | 얼마나·추세·경보 | 무엇이 일어났나 | 어디서 느렸나·어떤 경로 |
| 비용 | 낮음(집계) | 높음(사건마다) | 중간(샘플링) |
| Spring 도구 | Micrometer `MeterRegistry` | SLF4J·Logback([[05-09_로깅\|05-09]]) | Micrometer Tracing(16-04) |
| 묶는 법 | 공통 태그(`application`) | `traceId` MDC | `traceId` |

### 4.2 계측 타입

```java
Counter counter = Counter.builder("cafe.orders").description("주문 수").tag("channel", "app").register(registry);
Timer timer = Timer.builder("cafe.brew").publishPercentiles(0.5, 0.99).register(registry);
DistributionSummary amounts = DistributionSummary.builder("cafe.order.amount").baseUnit("won")
    .serviceLevelObjectives(5000, 10000).register(registry);
Gauge.builder("cafe.queue.size", waiting, Queue::size).register(registry);        // 값을 "읽어 가는" 방식
registry.counter("cafe.orders.by.menu", "menu", menu).increment();                // 짧은 형태(태그 값별 계측기)
```

| 타입 | 언제 | 5.1 결과 |
|---|---|---|
| **Counter** | 단조 증가(요청·주문·오류 수) | `cafe.orders` COUNT 3 · Prometheus `cafe_orders_total{application="cafe",channel="app"} 3.0` |
| **Gauge** | 현재 값(큐 길이·풀 사용량·캐시 크기) | `cafe.queue.size` VALUE 2 |
| **Timer** | 시간(지연) — 횟수·합·최대·분포 | `cafe.brew` COUNT 3, TOTAL 0.071s, MAX 0.030s, `quantile="0.99"` 0.031 |
| **DistributionSummary** | 시간이 아닌 분포(금액·크기) | `cafe.order.amount` COUNT 3, TOTAL 22000, SLO 버킷 `le=5000` 2 · `le=10000` 2 · `+Inf` 3 |

- **이름은 점 표기**(`cafe.orders`)로 쓰고, 레지스트리가 형식을 바꿔요(Prometheus: `cafe_orders_total`, 단위·접미사 자동).
- **Gauge는 객체를 약하게 참조**해요. 참조 대상이 GC되면 값이 `NaN`이 되니 빈·필드처럼 오래 사는 객체를 넘겨요.
- 평균 대신 **분포**: `publishPercentiles`(앱에서 계산, 인스턴스 간 합칠 수 없음) vs **`percentiles-histogram`**(버킷을 내보내 Prometheus에서 `histogram_quantile`로 **여러 인스턴스를 합쳐** 계산). 운영에선 히스토그램이 정석이에요.

### 4.3 태그와 카디널리티

```java
registry.counter("cafe.visits", "userId", userId).increment();                     // ✗ 사용자마다 시계열
@Bean MeterFilter capVisits() {
    return MeterFilter.maximumAllowableTags("cafe.visits", "userId", 50, MeterFilter.deny());   // 상한
}
```

- 사용자 80명이 방문했는데 계측기는 **50개**에서 멈췄어요(5.2 C1). 상한이 없으면 사용자 수만큼 시계열이 생겨 메모리·저장 비용이 폭증해요.
- 태그 값은 **유한하고 작은 집합**만: 메뉴 종류, 상태 코드, 결과(`SUCCESS`/`CLIENT_ERROR`…), **URI 템플릿**.
- Boot의 `http.server.requests`는 원시 경로가 아니라 **템플릿**(`/menus/{name}`)을 `uri` 태그로 써요(M2). 그래도 템플릿 수가 너무 많아지면 `management.metrics.web.server.max-uri-tags`(기본 100)에서 막아요.
- 공통 태그: `management.metrics.tags.application=cafe` → 모든 계측기에 `application="cafe"`(P1).

### 4.4 Boot 기본 메트릭

5.1 M1: 실험 앱(MVC + Actuator)의 `/actuator/metrics` 이름 60개, 접두사별로 `application · cafe(직접 만든 것) · disk · executor · http · jvm · logback · process · system · tomcat`.

| 그룹 | 예 |
|---|---|
| JVM | `jvm.memory.used`, `jvm.gc.pause`, `jvm.threads.live`, `jvm.classes.loaded` |
| HTTP 서버 | `http.server.requests`(태그: `method` · `uri` · `status` · `outcome` · `exception` · `error`), `http.server.requests.active` |
| 웹 서버 | `tomcat.sessions.*` 등 |
| 실행기 | `executor.active`, `executor.queued`(Boot의 `applicationTaskExecutor`) |
| 기타 | `logback.events`, `process.cpu.usage`, `system.cpu.usage`, `disk.free`, `application.ready.time` |
| (해당 의존성이 있을 때) | `hikaricp.connections.*`, `http.client.requests`, `spring.data.repository.invocations`, 캐시·Kafka … |

`http.server.requests`의 태그 값(M2): `uri = [/orders/{menu}, /orders/next, /bad/{userId}, /menus/{name}, /annotated/{menu}, /actuator/metrics, /boom]`, `status = [500, 200]`, `outcome = [SUCCESS, SERVER_ERROR]`, `exception = [IllegalStateException, none]`.

### 4.5 Prometheus로 내보내기 · Grafana

```xml
<dependency><groupId>io.micrometer</groupId><artifactId>micrometer-registry-prometheus</artifactId></dependency>
```
```properties
management.endpoints.web.exposure.include=health,prometheus
management.metrics.distribution.percentiles-histogram.http.server.requests=true
management.metrics.distribution.slo.http.server.requests=50ms,200ms
```

- `/actuator/prometheus`가 Prometheus 텍스트 형식을 내보내요(P1). Prometheus가 주기적으로 **긁어 가고(pull)**, Grafana가 질의해 그려요.
- `percentiles-histogram=true`면 `/menus/{name}` 하나에만 **버킷 줄 71개**가 생겼어요(P2). 버킷 × 태그 조합이 곧 시계열 수라, 히스토그램은 **필요한 메트릭에만** 켜요.
- 대표 질의(PromQL):
  - 초당 요청: `sum by (uri) (rate(http_server_requests_seconds_count{application="cafe"}[1m]))`
  - 오류율: `sum(rate(http_server_requests_seconds_count{outcome="SERVER_ERROR"}[5m])) / sum(rate(http_server_requests_seconds_count[5m]))`
  - p99 지연: `histogram_quantile(0.99, sum by (le, uri) (rate(http_server_requests_seconds_bucket[5m])))`

### 4.6 애노테이션 — `@Timed` · `@Counted` · `@MeterTag`

```java
@Timed(value = "cafe.service.brew", extraTags = {"layer", "service"})
@Counted(value = "cafe.service.calls")
public String brew(@MeterTag(key = "menu") String menu) { … }
```
```properties
management.observations.annotations.enabled=true       # 기본 false
# + spring-boot-starter-aspectj (Boot 4에서 spring-boot-starter-aop의 새 이름)
```

5.2 A1: `cafe.service.brew` 태그 `[application, class, exception=none, layer=service, menu=라떼, method=brew]` count 1, `cafe.service.calls` 태그에 `result=success`.

- 애노테이션은 **AOP 프록시**로 동작해요. 같은 클래스 안의 자기 호출에는 안 걸리고, `@MeterTag` 값도 카디널리티 규칙을 지켜야 해요.
- 컨트롤러의 HTTP 지연은 이미 `http.server.requests`가 있으니, 애노테이션은 **서비스·배치 같은 업무 단위**에 써요. 메트릭과 트레이스를 함께 원하면 `@Observed`([[16-04_Observation과_분산_추적|16-04]]).

---

## 5. 🟡 코드로 보기

> 실험 공통: Spring Boot 4.1.1(MVC + Actuator + `micrometer-registry-prometheus` + `spring-boot-starter-aspectj`) · Micrometer 1.17.1 · Prometheus Java client 1.7.0 · JDK 21. 주문 3건(라떼 5000원 ×2, 모카 12000원), 메뉴 조회 5건, 오류 1건, `/bad/{userId}` 80건.

### 5.1 계측기와 기본 메트릭 — 실행해 보기

```
M1 /actuator/metrics 이름 60개, 접두사 = [application, cafe, disk, executor, http, jvm, logback, process, system, tomcat]
M2 http.server.requests 태그 = [{"tag":"exception","values":["IllegalStateException","none"]},{"tag":"method","values":["POST","GET"]},
   {"tag":"application","values":["cafe"]},{"tag":"error","values":["IllegalStateException","none"]},
   {"tag":"uri","values":["/orders/{menu}","/orders/next","/bad/{userId}","/menus/{name}","/annotated/{menu}","/actuator/metrics","/boom"]},
   {"tag":"outcome","values":["SUCCESS","SERVER_ERROR"]},{"tag":"status","values":["500","200"]}]
M3 uri=/menus/{name} 요청 수 = [{"statistic":"COUNT","value":5.0},{"statistic":"TOTAL_TIME","value":0.0105},{"statistic":"MAX","value":0.0034}]
M4 cafe.orders = {"availableTags":[{"tag":"application","values":["cafe"]},{"tag":"channel","values":["app"]}],"description":"주문 수",
   "measurements":[{"statistic":"COUNT","value":3.0}]}
M5 cafe.orders.by.menu menu=라떼 = [{"statistic":"COUNT","value":2.0}]
M6 cafe.queue.size(Gauge) = [{"statistic":"VALUE","value":2.0}]
M7 cafe.brew(Timer) = [{"statistic":"COUNT","value":3.0},{"statistic":"TOTAL_TIME","value":0.0708},{"statistic":"MAX","value":0.0304}]
M8 cafe.order.amount(Summary) = [{"statistic":"COUNT","value":3.0},{"statistic":"TOTAL","value":22000.0}]
```

### 5.2 카디널리티 · 애노테이션 · Prometheus — 실행해 보기

```
C1 cafe.visits 계측기 수(사용자 80명, 상한 50 + deny) = 50
A1 @Timed/@Counted/@MeterTag = [[tag(application=cafe), tag(class=…OrderService), tag(exception=none), tag(layer=service), tag(menu=라떼), tag(method=brew)] count=1]
   / [[tag(application=cafe), tag(class=…OrderService), tag(exception=none), tag(menu=라떼), tag(method=brew), tag(result=success)] 1.0]
P1 /actuator/prometheus 일부:
   # TYPE cafe_orders_total counter
   cafe_orders_total{application="cafe",channel="app"} 3.0
   cafe_orders_by_menu_total{application="cafe",menu="라떼"} 2.0
   cafe_orders_by_menu_total{application="cafe",menu="모카"} 1.0
   cafe_queue_size{application="cafe"} 2.0
   cafe_brew_seconds{application="cafe",quantile="0.99"} 0.030932992
   cafe_brew_seconds_count{application="cafe"} 3
   cafe_order_amount_won_bucket{application="cafe",le="5000.0"} 2
   cafe_order_amount_won_bucket{application="cafe",le="10000.0"} 2
   cafe_order_amount_won_bucket{application="cafe",le="+Inf"} 3
   http_server_requests_seconds_bucket{application="cafe",error="none",exception="none",method="GET",outcome="SUCCESS",status="200",uri="/menus/{name}",le="0.05"} 5
   http_server_requests_seconds_count{application="cafe",error="none",exception="none",method="GET",outcome="SUCCESS",status="200",uri="/menus/{name}"} 5
P2 /menus/{name}의 히스토그램 버킷 줄 수(percentiles-histogram=true) = 71
```

### 5.3 ☕ Spring Café 실무 — 주문 메트릭 설계

```java
@Component
class OrderMetrics {
    private final MeterRegistry registry;
    private final Timer brew;
    OrderMetrics(MeterRegistry registry, OrderQueue queue) {
        this.registry = registry;
        this.brew = Timer.builder("cafe.brew").description("음료 추출 시간")
            .publishPercentilesHistogram(true).serviceLevelObjectives(Duration.ofSeconds(60), Duration.ofSeconds(180))  // ① SLO 버킷
            .register(registry);
        Gauge.builder("cafe.queue.size", queue, OrderQueue::size).register(registry);                                     // ② 빈 참조
    }
    void ordered(Order o) {
        registry.counter("cafe.orders", "menu", o.menuCategory(), "channel", o.channel()).increment();                   // ③ 유한 태그
    }
    <T> T timeBrew(Supplier<T> work) { return brew.record(work); }
}
```

```properties
management.metrics.tags.application=cafe                     # ④ 공통 태그
management.metrics.tags.region=seoul
management.metrics.distribution.percentiles-histogram.http.server.requests=true
management.metrics.enable.jvm.classes=false                  # ⑤ 안 보는 메트릭은 끄기
```

① "3분 안에 나간 비율" 같은 SLO를 버킷으로. ② Gauge는 오래 사는 빈을 참조. ③ 메뉴 **카테고리**(커피·티·디저트)처럼 유한한 값만 태그로 — 메뉴 이름이 수백 개라면 카테고리로 묶어요. ④ 인스턴스·서비스 구분은 공통 태그. ⑤ 쓰지 않는 메트릭은 비용만 늘려요. (이 클래스는 설명용이라 실행하지 않았고, 각 계측기 동작은 5.1~5.2에서 확인했어요.)

> [!example] 🧪 직접 해보기
> 1. 5.2의 `capVisits` 필터를 지우고 `/bad/{userId}` 1,000건을 보내 계측기 수와 `/actuator/prometheus` 크기를 비교하세요.
> 2. `publishPercentiles(0.99)`를 쓴 인스턴스 두 개의 p99를 "합칠" 수 있는지 생각해 보고, 히스토그램 방식과 비교하세요.
> 3. `MeterFilter.renameTag("cafe", "menu", "item")`처럼 태그 이름을 바꿔 보세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "평균 응답 시간이 낮으면 사용자도 빠르다고 느낀다"
> **왜 그렇게 생각하기 쉬울까?** 숫자 하나로 보기 편하니까요.
> ✅ **사실**: 평균은 꼬리 지연을 숨겨요. p95·p99를 보고, 여러 인스턴스를 합치려면 **히스토그램 버킷**(`percentiles-histogram`)으로 Prometheus에서 계산해요.

> [!failure] ❌ 오해 2: "태그는 많을수록 분석에 좋다"
> **왜 그렇게 생각하기 쉬울까?** 나중에 자를 수 있는 축이 많아지니까요.
> ✅ **사실**: 태그 값 조합마다 시계열이 생겨요. 사용자 ID·주문 ID·원시 URL은 금지, 개별 사건 분석은 로그·트레이스로. `MeterFilter`로 상한을 둬요(C1).

> [!failure] ❌ 오해 3: "`publishPercentiles`로 구한 p99를 인스턴스별로 평균 내면 전체 p99다"
> **왜 그렇게 생각하기 쉬울까?** 숫자끼리 평균은 자연스러우니까요.
> ✅ **사실**: 분위수는 평균할 수 없어요. 앱 내부 분위수는 인스턴스 하나의 값일 뿐이고, 전체 분위수는 버킷을 합쳐 계산해야 해요(4.2).

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 카디널리티 폭발
> **증상**: Prometheus 메모리가 계속 늘고 메트릭 비용 청구서가 열 배가 됐어요.
> **원인**: `customerId` 태그, 원시 경로를 `uri`로 기록하는 커스텀 필터.
> **해결**: 태그 값은 유한 집합, `MeterFilter.maximumAllowableTags`·`deny`, `max-uri-tags`, 정기적으로 시계열 수 점검.

> [!warning] ⚠️ 함정 2: Gauge가 `NaN`
> **증상**: 대기열 게이지가 어느 순간부터 `NaN`.
> **원인**: 메서드 안의 지역 리스트를 Gauge에 넘겨 GC됐어요(약한 참조).
> **해결**: 빈·필드처럼 오래 사는 객체를 넘기거나, `Gauge.builder(…).strongReference(true)`.

> [!warning] ⚠️ 함정 3: 모든 Timer에 히스토그램
> **증상**: 메트릭 수가 갑자기 몇 배.
> **원인**: `management.metrics.distribution.percentiles-histogram.all=true`(전부).
> **해결**: 핵심 지표(`http.server.requests`, 핵심 업무 타이머)에만, 필요한 SLO 버킷만.

**베스트 프랙티스**

- 이름은 `도메인.대상.동작`(`cafe.orders`), 단위는 기본 단위(초·바이트)로.
- 태그는 **유한·저카디널리티**, 공통 태그로 서비스·환경 구분.
- 지연은 **히스토그램 + PromQL `histogram_quantile`**, SLO 버킷.
- 기본 메트릭(HTTP·JVM·풀)부터 대시보드, 업무 메트릭은 적게·의미 있게.
- 메트릭 = 추세·경보, 원인 분석 = 로그·트레이스.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스로 확인 1 — Boot 설정 기본값 (펼치기)
> - Boot 4.1.1 메타데이터: `management.metrics.web.server.max-uri-tags` · `web.client.max-uri-tags` = **100**, `management.observations.annotations.enabled` = **false**, `management.prometheus.metrics.export.enabled` = true. 옛 `management.metrics.web.server.request.autotime.percentiles-histogram`은 3.0.0부터 error 수준 deprecated(→ `management.metrics.distribution.percentiles-histogram`).
> - `management.observations.annotations.enabled`는 actuator-autoconfigure 3.2.0 메타데이터엔 없고 **3.4.0부터** 있어요.
> - Boot 4의 AOP 스타터는 **`spring-boot-starter-aspectj`**(Maven Central에서 `spring-boot-starter-aop`는 4.0.0-M2가 마지막, `aspectj`는 4.0.0-M3부터).
>
> 📁 `spring-boot-*` 4.1.1 설정 메타데이터, `spring-boot-actuator-autoconfigure` 3.1.0 · 3.2.0 · 3.4.0 · 3.5.0, Maven Central 메타데이터

> [!info]- 🔬 소스로 확인 2 — `http.server.requests`는 Observation에서 (펼치기)
> - Boot 3+의 HTTP 서버 메트릭은 Spring Framework의 `ServerHttpObservationFilter`(MVC)가 만드는 **Observation**에서 나와요(16-01 A8 mappings에 `webMvcObservationFilter`로 보였어요). Observation 핸들러 중 하나가 Micrometer 타이머를 만들고, 트레이싱이 있으면 다른 핸들러가 span을 만들어요([[16-04_Observation과_분산_추적|16-04]]).
> - 그래서 태그 이름(`method`·`uri`·`status`·`outcome`·`exception`·`error`)은 Spring Framework의 관측 규약(`DefaultServerRequestObservationConvention`)이 정해요.
>
> 📁 `spring-web` 7.0.9 `ServerHttpObservationFilter` · `DefaultServerRequestObservationConvention`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Boot 1.x | 자체 `CounterService`·`GaugeService` | 벤더 종속 |
> | **Boot 2.0 (2018)** | **Micrometer 1.0** 채택, `http.server.requests` | 벤더 중립 퍼사드 |
> | Boot 3.0 (2022) | **Observation API**(Micrometer 1.10)로 HTTP 메트릭 생성, `autotime` 속성 정리 | 메트릭 + 트레이스 통합 기반 |
> | Boot 3.3 (2024) | Micrometer 1.13 — Prometheus Java client **1.x** 기반 레지스트리 | 1.13.0 pom부터 `prometheus-metrics-core` 의존 |
> | Boot 3.4 (2024) | `management.observations.annotations.enabled`(`@Timed`·`@Counted`·`@MeterTag`·`@Observed`) | 애노테이션 계측 간편화 |
> | **Boot 4.0 (2025)** | 모듈 분리(`spring-boot-micrometer-metrics` 등), AOP 스타터 → `spring-boot-starter-aspectj` | |
> | Boot 4.1 · Micrometer 1.17 | 이 장의 기준 | |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 메트릭(추세) · 로그(사건) · 트레이스(경로).
> - Micrometer = 퍼사드, 레지스트리 의존성이 목적지.
> - **Counter(누적) · Gauge(현재) · Timer(시간 분포) · DistributionSummary(값 분포)**.
> - 태그 = 시계열, **카디널리티 관리**(`MeterFilter`, `max-uri-tags`, URI 템플릿).
> - 지연은 **히스토그램 → `histogram_quantile`**.
> - 애노테이션: `management.observations.annotations.enabled` + `spring-boot-starter-aspectj`.
> - 🔑 **한 문장 암기**: "**클릭기·전광판·스톱워치·금액표로 세되, 칸은 메뉴 종류로만 — 손님 이름으로 칸을 나누면 장부가 터진다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[16-01_Actuator|16-01 Actuator]], [[05-09_로깅|05-09 로깅]]
- 이 장을 기반으로 하는 개념: [[16-04_Observation과_분산_추적|16-04 Observation·추적]] → [[20-09_MSA_관측성|20-09 MSA 관측성]] → [[22-00_운영과_트러블슈팅_개요|22부 트러블슈팅]]

---

## 11. 🏋️ 연습 문제

**문제 1. (계측기 고르기)** 각각 어떤 타입?
- (a) 결제 실패 횟수 (b) 현재 열린 SSE 연결 수 (c) 주문 처리 시간 (d) 업로드 파일 크기 (e) 캐시 적중 수

> [!success]- 정답과 해설
> (a) Counter (b) Gauge (c) Timer (d) DistributionSummary(단위 bytes) (e) Counter(적중·실패를 `result` 태그로 나누면 적중률 계산 가능).

**문제 2. (버그 찾기)** 문제 세 가지는?

```java
void record(Order o, HttpServletRequest req) {
    registry.counter("orders", "orderId", String.valueOf(o.id())).increment();             // ①
    registry.timer("latency", "path", req.getRequestURI()).record(o.elapsed());           // ②
    Gauge.builder("pending", new ArrayList<>(o.items()), List::size).register(registry);  // ③
}
```

> [!success]- 정답과 해설
> ① **`orderId` 태그** — 주문마다 시계열(무한 카디널리티). 태그 없이 세고, 개별 주문은 로그·트레이스로.
> ② **원시 URI 태그** — `/menus/1`, `/menus/2`…마다 시계열. 템플릿(`/menus/{id}`)을 쓰거나 `http.server.requests`에 맡겨요.
> ③ **지역 객체를 Gauge에** — 약한 참조라 곧 `NaN`, 게다가 호출마다 같은 이름으로 재등록. 오래 사는 큐를 참조하는 Gauge를 한 번만 등록.

**문제 3. (설계 선택)** 인스턴스 10대인 주문 서비스의 "전체 p99 응답 시간"을 대시보드에 그리려면 Boot와 Prometheus를 어떻게 설정할까요?

> [!success]- 정답과 해설
> `management.metrics.distribution.percentiles-histogram.http.server.requests=true`로 버킷을 내보내고, Prometheus에서 `histogram_quantile(0.99, sum by (le) (rate(http_server_requests_seconds_bucket{application="order"}[5m])))`로 **인스턴스 버킷을 합친 뒤** 계산해요. `publishPercentiles`는 인스턴스별 값이라 합칠 수 없어요. 공통 태그 `application`으로 서비스를 구분해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Micrometer란 무엇이고 Spring Boot에서 메트릭은 어떻게 수집되나요?
> Micrometer는 메트릭 계측을 위한 벤더 중립 퍼사드로, 코드는 `MeterRegistry`에 이름과 태그로 Counter·Gauge·Timer·DistributionSummary를 만들고, 레지스트리 구현(Prometheus·OTLP 등)이 형식과 전송을 담당합니다. Spring Boot는 Actuator와 함께 JVM·HTTP 요청·웹 서버·커넥션 풀 등 기본 메트릭을 자동으로 등록하고, HTTP 메트릭은 Observation API로 만들어 `http.server.requests`에 URI 템플릿 기반 태그를 붙입니다. Prometheus 레지스트리를 넣으면 `/actuator/prometheus`로 수집할 수 있습니다.
>
> ↳ **꼬리 질문**: 카디널리티 폭발이 뭔가요? → 태그 값 조합마다 시계열이 생기므로 사용자 ID나 원시 URL처럼 값이 끝없이 늘어나는 태그를 쓰면 시계열이 폭증해 메모리와 비용이 커지는 문제입니다. 유한한 값만 태그로 쓰고, `MeterFilter.maximumAllowableTags`나 `max-uri-tags`로 상한을 둡니다.

---

## ✅ 셀프 체크

- [ ] 메트릭·로그·트레이스의 역할을 구분할 수 있다
- [ ] 네 가지 계측 타입을 골라 등록할 수 있다
- [ ] 카디널리티 위험을 설명하고 `MeterFilter`로 막을 수 있다
- [ ] `http.server.requests` 태그와 Prometheus 출력을 읽을 수 있다
- [ ] 히스토그램으로 p99를 계산하는 방법과 애노테이션 계측 설정을 안다

## 📚 참고 자료

- [Micrometer Documentation — Concepts](https://docs.micrometer.io/micrometer/reference/concepts.html) · [Spring Boot Reference — Metrics](https://docs.spring.io/spring-boot/reference/actuator/metrics.html)
- [Prometheus — Histograms and summaries](https://prometheus.io/docs/practices/histograms/)
- 소스 대조: Boot 4.1.1 설정 메타데이터(`max-uri-tags`, `observations.annotations.enabled`, deprecated `autotime`), actuator-autoconfigure 3.1.0 · 3.2.0 · 3.4.0 · 3.5.0 메타데이터, Maven Central(`spring-boot-starter-aop` · `spring-boot-starter-aspectj` 버전 목록, micrometer-registry-prometheus 1.12.0 · 1.13.0 pom, Boot 3.3.0의 `micrometer.version` 1.13.0), `spring-web` 7.0.9 관측 필터·규약
- 실행 확인: 기본 메트릭·HTTP 태그·계측 타입(M1~M8), 카디널리티 상한(C1), 애노테이션(A1), Prometheus 출력·히스토그램 버킷(P1·P2) — Boot 4.1.1 · Micrometer 1.17.1 · JDK 21
- 실행하지 않은 것: Prometheus 서버·Grafana(PromQL은 예시), 5.3 `OrderMetrics`, 🧪 1~3

---

⬅️ 이전: [[16-02_Health와_프로브|16-02 Health 체크와 Kubernetes 프로브]] · 🗺 [[16-00_부트_운영과_배포_개요|파트 지도]] · ➡️ 다음: [[16-04_Observation과_분산_추적|16-04 관측성 2]]
