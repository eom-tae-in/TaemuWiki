---
id: "16-02"
title: "Health 체크와 Kubernetes 프로브"
part: "16 Spring Boot 운영 · 관측성 · 배포"
track: "부트"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-11-12
versions: "Spring Boot 4.1"
tags: [spring, spring/boot]
---

# 16-02. Health 체크와 Kubernetes 프로브

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: '서버가 살아 있음'과 '요청을 받을 준비가 됨'은 어떻게 다를까?
>
> 이 장을 마치면,
> - `HealthIndicator`의 결과가 **상태 집계(`status.order`)로** 하나의 상태와 **HTTP 코드(200/503)가** 되는 과정을 설명할 수 있어요
> - **헬스 그룹**으로 용도별 체크(운영·프로브)를 나눌 수 있어요
> - **liveness vs readiness**(`AvailabilityState`)의 차이와, **외부 의존성을 liveness에 넣으면 안 되는 이유**를 실행 결과로 보여줄 수 있어요
> - Boot 4에서 **프로브가 기본으로 켜진다**는 것과 `/livez`·`/readyz` 경로를 알아요
> - **SSL 인증서 만료 체크**와 커스텀 `HealthIndicator`를 만들 수 있어요
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[16-01_Actuator|16-01 Actuator]] · 📌 기준 Spring Boot 4.1 (확인 2026-11-12)

> **한 줄 요약**: `/actuator/health`는 여러 `HealthIndicator`(디스크·DB·사용자 정의…)의 상태를 **가장 나쁜 것 기준으로 집계**해 하나의 상태로 만들고, `DOWN`·`OUT_OF_SERVICE`면 **503**을 돌려줘요. 쿠버네티스용으로는 **liveness**(살아 있나 — 아니면 재시작)와 **readiness**(트래픽 받을 준비가 됐나 — 아니면 서비스에서 빼기)를 **따로** 두고, liveness엔 **앱 내부 상태만** 넣어요. Boot 4는 이 두 프로브 그룹을 **기본으로 켜요**.

🗺 **지금 어디쯤?** `부트` › `16 운영 · 관측성 · 배포` › **Health와 프로브** — [[16-01_Actuator|16-01]]에서 본 `health` 엔드포인트를 깊게 봐요. 프로브 설정은 [[16-06_컨테이너_이미지와_배포|16-06]]에서 쿠버네티스 매니페스트로 이어져요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **`HealthIndicator`** | 구성 요소 하나의 상태(`Health`: 상태 + 세부 정보)를 계산하는 빈 |
| **상태(Status)** | `UP` · `DOWN` · `OUT_OF_SERVICE` · `UNKNOWN` · 사용자 정의 |
| **헬스 그룹** | 일부 인디케이터만 모은 별도 경로(`/actuator/health/{그룹}`) |
| **liveness 프로브** | "프로세스가 고장 났나?" 실패하면 쿠버네티스가 **컨테이너를 재시작** |
| **readiness 프로브** | "지금 요청을 받아도 되나?" 실패하면 **서비스 엔드포인트에서 제외**(재시작 없음) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**는 쿠버네티스에 올리면서 프로브를 `/actuator/health` 하나로 설정했어요.

```yaml
livenessProbe:  { httpGet: { path: /actuator/health, port: 8080 } }
readinessProbe: { httpGet: { path: /actuator/health, port: 8080 } }
```

1. **결제사 장애가 전체 재시작으로** — 결제 게이트웨이 헬스가 `DOWN`이 되자 `/actuator/health` 전체가 503(5.1 H3), liveness가 실패해 **모든 파드가 계속 재시작**됐어요. 재시작해도 결제사는 그대로 죽어 있었는데요.
2. **기동 중 트래픽** — 캐시를 데우는 30초 동안에도 트래픽이 들어와 오류가 났어요.
3. **종료 중 트래픽** — 배포할 때 종료되는 파드로 요청이 들어가 502가 났어요.

해결은 **"살아 있음"과 "받을 준비"를 분리**하는 거예요. Boot의 `AvailabilityState`(Liveness/Readiness)와 헬스 그룹이 그 도구예요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> - **liveness** = 바리스타가 **쓰러지지 않았나**. 쓰러졌으면 교대(재시작)해야 해요.
> - **readiness** = 지금 **주문을 받을 수 있나**. 원두 준비 중·마감 정리 중이면 "잠시 다른 매장으로" 안내(트래픽 제외)할 뿐, 바리스타를 교대시키진 않아요.
> - **결제 단말기 고장** = 주문을 받을 수 없으니 readiness 문제일 수는 있어도, **바리스타를 교대시킨다고(liveness) 단말기가 고쳐지진 않아요**.
> - **상태 집계** = 체크리스트에서 **가장 나쁜 항목**이 매장 상태가 돼요.
>
> **비유와 실제가 다른 점**: readiness에 외부 의존성을 넣는 것도 신중해야 해요. 모든 파드가 같은 결제사에 의존하면 **전부 동시에 빠져** 매장 전체가 문을 닫아요(7절 함정 2).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 상태 집계와 HTTP 코드

```properties
management.endpoint.health.status.order=DOWN,OUT_OF_SERVICE,UP,UNKNOWN     # 기본(앞이 더 나쁨)
management.endpoint.health.status.http-mapping.DOWN=503                     # 기본: DOWN·OUT_OF_SERVICE → 503
management.endpoint.health.show-details=never                               # 기본: 상태만
```

| 결제 인디케이터 상태(5.1) | 전체 상태 | HTTP |
|---|---|---|
| `UP` | UP | 200 |
| `DOWN` | **DOWN** | **503** |
| `OUT_OF_SERVICE` | **OUT_OF_SERVICE** | **503** |
| 사용자 정의 `DEGRADED`(순서 미등록) | **UP** — 집계에서 빠짐 | 200 |
| `DEGRADED`(`status.order`에 등록, `http-mapping.DEGRADED=200`) | **DEGRADED** | 200 |

- 사용자 정의 상태는 **`status.order`에 넣어야** 집계에 반영돼요(H6 vs H8). HTTP 코드도 `http-mapping`으로 정해요.
- `show-details=always`면 구성 요소별 상태와 세부 정보가 보여요(H2: `diskSpace`, `livenessState`, `payment`, `ping`, `readinessState`, `ssl`). 운영에선 `when-authorized`.

### 4.2 헬스 그룹

```properties
management.endpoint.health.group.ops.include=payment,diskSpace
management.endpoint.health.group.ops.show-details=always
```

- 5.2 G1·G2: `groups: [liveness, ops, readiness]`, `/actuator/health/ops` → `payment` + `diskSpace`만.
- 그룹마다 `show-details`·`status.order`·`http-mapping`·`additional-path`를 따로 줄 수 있어요.
- 구성 요소 하나만 보려면 `/actuator/health/payment`(H7).

### 4.3 liveness vs readiness — `AvailabilityState`

| | liveness | readiness |
|---|---|---|
| 질문 | 내부 상태가 고장 났나? | 지금 트래픽을 받아도 되나? |
| 실패 시(쿠버네티스) | **컨테이너 재시작** | 서비스에서 **제외**(재시작 없음) |
| Boot 상태 | `LivenessState.CORRECT` / `BROKEN` | `ReadinessState.ACCEPTING_TRAFFIC` / `REFUSING_TRAFFIC` |
| 기본 그룹 구성 | `livenessState` | `readinessState` |
| 들어가도 되는 것 | **앱 내부 상태만**(교착, 복구 불가 오류) | 앱 준비 상태, (신중히) 필수 의존성 |

- Boot는 기동이 끝나면 `ACCEPTING_TRAFFIC`, 종료가 시작되면 `REFUSING_TRAFFIC`을 스스로 발행해요. 앱 코드도 `AvailabilityChangeEvent.publish(ctx, ReadinessState.REFUSING_TRAFFIC)`로 바꿀 수 있어요(G4: readiness **503 `OUT_OF_SERVICE`**, liveness는 200).
- `LivenessState.BROKEN`을 발행하면 liveness **503 `DOWN`**(G5) — 복구 불가능한 내부 오류를 감지했을 때 재시작을 요청하는 방법이에요.
- 현재 상태는 `ApplicationAvailability` 빈으로 읽어요(G6).

### 4.4 외부 의존성을 liveness에 넣으면

| 구성(5.2) | 결제 DOWN일 때 |
|---|---|
| 기본(liveness = `livenessState`) | liveness **200**, readiness **200**, 전체 `/actuator/health` 503(H4) |
| readiness에 `payment` 추가 | readiness **503**, liveness 200(G3) |
| ✗ liveness에 `payment` 추가 | liveness **503**(G8) → **모든 파드 재시작 루프** |

외부 시스템 장애는 **재시작으로 고쳐지지 않아요**. liveness에 넣으면 장애가 **연쇄 재시작**으로 커지고, 재시작 동안 캐시·커넥션이 날아가 복구도 늦어져요. 외부 의존성은 **readiness에도 신중히**(전 파드가 동시에 빠질 수 있음) — 차라리 서킷 브레이커·대체 응답으로 처리하고, 헬스는 **운영 그룹**(`ops`)에서 경보용으로 봐요.

### 4.5 Boot 4에서 바뀐 점 — 프로브 기본 켜짐

| | Boot 3.5 | **Boot 4.0+** |
|---|---|---|
| `management.endpoint.health.probes.enabled` 기본 | `false`(쿠버네티스 환경 감지 시에만 자동) | **`true`** |
| 결과 | 로컬에선 `groups` 없음 | 어디서나 `{"groups":["liveness","readiness"],"status":"UP"}`(H1) |

- `management.endpoint.health.probes.add-additional-paths=true`면 **메인 포트**에 `/livez`·`/readyz`도 생겨요(G7). 관리 포트를 분리해도([[16-01_Actuator|16-01]]) 프로브는 앱 포트로 확인하고 싶을 때 써요 — "앱이 실제로 요청을 받는 포트가 살아 있나"를 보기 좋아요.
- `HealthIndicator` 등 헬스 API는 Boot 4에서 **`spring-boot-health` 모듈**의 `org.springframework.boot.health.contributor` 패키지로 옮겨졌어요(Boot 3: `org.springframework.boot.actuate.health`). 마이그레이션 시 import를 바꿔요([[16-08_부트_3에서_4_마이그레이션|16-08]]).

### 4.6 SSL 인증서 만료 체크

```properties
spring.ssl.bundle.jks.soon.keystore.location=file:certs/soon.p12     # SSL 번들(웹 서버·클라이언트에서 공용)
management.health.ssl.certificate-validity-warning-threshold=14d     # 기본 14일
```

5.3: 5일 남은 인증서는 **`expiringChains`**, 365일짜리는 `validChains`, 컴포넌트 상태는 **`UP`이에요**. 만료 임박은 **경고**(세부 정보)일 뿐 DOWN이 아니고, **이미 만료·아직 유효하지 않은** 인증서가 `invalidChains`에 들어가면 DOWN이에요. 그러니 만료 임박은 이 정보를 메트릭·알림으로 연결해 미리 교체해요(인증서 정보는 `/actuator/info`의 `ssl`에서도, [[16-01_Actuator|16-01]]).

### 4.7 커스텀 `HealthIndicator`

```java
@Component("payment")                                           // 빈 이름(접미사 HealthIndicator 제외)이 구성 요소 이름
class PaymentHealth implements HealthIndicator {
    @Override public Health health() {
        return gateway.ping()
            ? Health.up().withDetail("latencyMs", 42).build()
            : Health.down().withDetail("gateway", "pg.example.com").build();
    }
}
```

- **빨라야 해요**: 프로브는 몇 초마다 불려요. 느린 체크는 `management.endpoint.health.logging.slow-indicator-threshold`(기본 10초)를 넘으면 경고 로그가 남아요. 비싼 체크는 결과를 캐시하거나 백그라운드에서 갱신해요.
- 리액티브 앱은 `ReactiveHealthIndicator`(`Mono<Health>`).

---

## 5. 🟡 코드로 보기

> 실험 공통: Spring Boot 4.1.1(MVC + Actuator) · JDK 21. 커스텀 `payment` 인디케이터의 상태를 테스트에서 바꿔 가며 요청했어요. 디스크 용량 숫자는 `…`로 줄였어요.

### 5.1 집계와 HTTP 코드 — 실행해 보기

```
H1 기본(show-details=never) = 200 {"groups":["liveness","readiness"],"status":"UP"}
H2 show-details=always = 200 {"components":{"diskSpace":{…,"status":"UP"},"livenessState":{"status":"UP"},
   "payment":{"details":{"gateway":"pg.example.com","latencyMs":42},"status":"UP"},"ping":{"status":"UP"},
   "readinessState":{"status":"UP"},"ssl":{"details":{"expiringChains":[],"invalidChains":[],"validChains":[]},"status":"UP"}},
   "groups":["liveness","readiness"],"status":"UP"}
H3 결제 DOWN → 전체 = 503 {…,"status":"DOWN"}
H4 결제 DOWN → liveness = 200 {"status":"UP"} / readiness = 200 {"status":"UP"}
H5 결제 OUT_OF_SERVICE → 전체 = 503 {…,"status":"OUT_OF_SERVICE"}
H6 사용자 정의 상태 DEGRADED(순서 미등록) = 200 {…,"status":"UP"}
H7 컴포넌트 하나 /actuator/health/payment = 200 {"details":{"gateway":"pg.example.com","latencyMs":-1},"status":"DEGRADED"}
H8 status.order에 DEGRADED 등록 = 200 {"groups":["liveness","readiness"],"status":"DEGRADED"}
```

### 5.2 그룹과 프로브 — 실행해 보기

```java
AvailabilityChangeEvent.publish(ctx, ReadinessState.REFUSING_TRAFFIC);    // G4
AvailabilityChangeEvent.publish(ctx, LivenessState.BROKEN);               // G5
```

```
G1 그룹 목록 = 200 {"groups":["liveness","ops","readiness"],"status":"UP"}
G2 ops 그룹 = 200 {"components":{"diskSpace":{…},"payment":{…,"status":"UP"}},"status":"UP"}
G3 결제 DOWN: readiness(결제 포함) = 503 {"status":"DOWN"} / liveness = 200 {"status":"UP"}
G4 ReadinessState.REFUSING_TRAFFIC 발행 → readiness = 503 {"status":"OUT_OF_SERVICE"} / liveness = 200 {"status":"UP"}
G5 LivenessState.BROKEN 발행 → liveness = 503 {"status":"DOWN"}
G6 ApplicationAvailability = liveness BROKEN / readiness ACCEPTING_TRAFFIC
G7 add-additional-paths: /livez = 200 {"status":"UP"} / /readyz = 200 {"status":"UP"}
G8 ✗ liveness에 외부 의존성(payment) 포함 + 결제 DOWN → liveness = 503 {"status":"DOWN"}
```

### 5.3 SSL 인증서 — 실행해 보기

```bash
keytool -genkeypair -alias soon -keyalg RSA -validity 5   -dname "CN=cafe-soon" -keystore certs/soon.p12 -storetype PKCS12 -storepass changeit
keytool -genkeypair -alias ok   -keyalg RSA -validity 365 -dname "CN=cafe-ok"   -keystore certs/ok.p12   -storetype PKCS12 -storepass changeit
```

```
S1 ssl 컴포넌트(유효 5일·365일, 경고 임계 14일) = 200 {"details":{
   "expiringChains":[{"alias":"soon","certificates":[{"subject":"CN=cafe-soon","validity":{"status":"VALID"},"validityEnds":"2026-11-17T00:05:10Z",…}]}],
   "invalidChains":[],
   "validChains":[{"alias":"ok","certificates":[{"subject":"CN=cafe-ok","validity":{"status":"VALID"},"validityEnds":"2027-11-12T00:05:11Z",…}]}]},
   "status":"UP"}
```

### 5.4 ☕ Spring Café 실무 — 프로브 설계

```yaml
management:
  server.port: 8081
  endpoint:
    health:
      probes:
        add-additional-paths: true                 # ① /livez, /readyz를 앱 포트(8080)에도
      group:
        liveness.include: livenessState            # ② 내부 상태만 (기본값 그대로 명시)
        readiness.include: readinessState, db      # ③ 자기 DB 정도만 (외부 결제사 X)
        ops:                                       # ④ 경보·대시보드용
          include: payment, db, diskSpace, ssl
          show-details: always
```

```yaml
# 쿠버네티스 (16-06에서 자세히)
livenessProbe:  { httpGet: { path: /livez,  port: 8080 }, periodSeconds: 10, failureThreshold: 3 }
readinessProbe: { httpGet: { path: /readyz, port: 8080 }, periodSeconds: 5,  failureThreshold: 2 }
startupProbe:   { httpGet: { path: /livez,  port: 8080 }, periodSeconds: 5,  failureThreshold: 30 }   # ⑤ 느린 기동 보호
```

```java
@Component
class CacheWarmer {                                          // ⑥ 준비 끝날 때까지 트래픽 거부
    private final ApplicationEventPublisher events;
    @EventListener(ApplicationReadyEvent.class) void warm() {
        AvailabilityChangeEvent.publish(events, this, ReadinessState.REFUSING_TRAFFIC);
        menuCache.loadAll();
        AvailabilityChangeEvent.publish(events, this, ReadinessState.ACCEPTING_TRAFFIC);
    }
}
```

① 앱 포트로 실제 서빙 여부 확인. ② liveness는 내부만. ③ readiness엔 자기 소유 의존성 정도. ④ 외부 의존성은 경보용 그룹. ⑤ 기동이 느리면 startupProbe로 liveness 오판 방지. ⑥ 데우는 동안 readiness를 내려 둬요. (쿠버네티스 매니페스트와 `CacheWarmer`는 설명용이라 실행하지 않았어요. 개별 동작은 5.1~5.2에서 확인했어요.)

> [!example] 🧪 직접 해보기
> 1. `payment` 인디케이터에 `Thread.sleep(11_000)`을 넣고 느린 인디케이터 경고 로그를 확인하세요.
> 2. `management.endpoint.health.cache.time-to-live=5s`를 주고 상태를 바꿨을 때 응답이 바로 바뀌는지 보세요.
> 3. 앱 종료(`ctx.close()`) 직전과 직후의 readiness 상태를 `ApplicationAvailability`로 찍어 보세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "liveness와 readiness는 `/actuator/health` 하나로 충분하다"
> **왜 그렇게 생각하기 쉬울까?** 둘 다 "건강한가"를 묻는 것 같으니까요.
> ✅ **사실**: 실패 시 동작이 달라요(재시작 vs 트래픽 제외). 전체 헬스를 liveness에 쓰면 외부 장애로 재시작 루프가 나요(H3 → G8과 같은 효과).

> [!failure] ❌ 오해 2: "사용자 정의 상태를 반환하면 전체 상태에 반영된다"
> **왜 그렇게 생각하기 쉬울까?** `Health.status("DEGRADED")`로 만들었으니까요.
> ✅ **사실**: `status.order`에 없으면 집계에서 빠져 전체 `UP`이에요(H6). 순서와 HTTP 매핑을 등록해요(H8).

> [!failure] ❌ 오해 3: "인증서 만료가 임박하면 헬스가 DOWN이 된다"
> **왜 그렇게 생각하기 쉬울까?** "SSL 헬스 체크"라는 이름 때문에요.
> ✅ **사실**: 임박은 `expiringChains`에 나올 뿐 `UP`이에요(S1). DOWN은 이미 무효한 체인일 때예요. 임박 경고는 별도 알림으로 연결해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 외부 의존성이 liveness에
> **증상**: 결제사 장애 때 모든 파드가 재시작을 반복하고 장애가 길어졌어요.
> **원인**: liveness가 전체 헬스(또는 외부 의존성 포함 그룹)를 봤어요(G8).
> **해결**: liveness = `livenessState`만. 외부 의존성은 경보용 그룹.

> [!warning] ⚠️ 함정 2: 공유 의존성이 readiness에
> **증상**: DB가 잠깐 느려지자 모든 파드가 동시에 서비스에서 빠져 전면 장애.
> **원인**: 모든 파드가 같은 DB 체크를 readiness에 넣어, 같은 순간 모두 `DOWN`.
> **해결**: readiness엔 **이 파드가 요청을 처리할 수 없는** 상황만(기동·종료·자체 자원). 공유 의존성 장애는 앱이 빠르게 실패·대체 응답하게 두는 편이 나아요.

> [!warning] ⚠️ 함정 3: 느린 헬스 체크
> **증상**: 프로브 타임아웃으로 파드가 간헐적으로 재시작.
> **원인**: 헬스 인디케이터가 외부 API를 동기 호출해 몇 초씩 걸렸어요.
> **해결**: 체크는 가볍게(로컬 상태·캐시된 결과), 무거운 확인은 백그라운드에서 갱신, 프로브 `timeoutSeconds`·`failureThreshold` 조정.

**베스트 프랙티스**

- **liveness = 내부 상태만**, **readiness = 이 파드의 준비 상태**, 외부 의존성은 **ops 그룹 + 알림**.
- 사용자 정의 상태는 `status.order`·`http-mapping` 등록.
- 프로브는 앱 포트(`/livez`·`/readyz`) 또는 관리 포트 중 **하나로 일관되게**, startupProbe로 느린 기동 보호.
- 세부 정보는 `when-authorized`, 프로브 경로는 상태만.
- 인증서 만료는 `ssl` 헬스 세부 정보·info로 **미리** 감지.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스로 확인 1 — 설정 기본값과 모듈 이동 (펼치기)
> - `spring-boot-health` 4.1.1 설정 메타데이터: `management.endpoint.health.probes.enabled` **기본 `true`**, `status.order` 기본 `[DOWN, OUT_OF_SERVICE, UP, UNKNOWN]`, `show-details` 기본 `never`, `cache.time-to-live` `0ms`, `logging.slow-indicator-threshold` `10s`, `management.health.ssl.certificate-validity-warning-threshold` `14d`.
> - Boot 3.5.0 `spring-boot-actuator-autoconfigure`: `probes.enabled` 기본 **`false`**. Boot 4.0.0 `spring-boot-health`: **`true`**.
> - 패키지: Boot 3.5.0 `spring-boot-actuator`의 `org.springframework.boot.actuate.health.HealthIndicator` → Boot 4.1.1 `spring-boot-health`의 `org.springframework.boot.health.contributor.HealthIndicator`. 집계기는 `org.springframework.boot.health.actuate.endpoint.SimpleStatusAggregator`, SSL은 `org.springframework.boot.health.application.SslHealthIndicator`.
>
> 📁 `spring-boot-health` 4.0.0 · 4.1.1, `spring-boot-actuator(-autoconfigure)` 3.5.0 jar

> [!info]- 🔬 소스로 확인 2 — 가용성 상태 (펼치기)
> - `ApplicationAvailabilityBean`이 `AvailabilityChangeEvent`를 들어 최신 `LivenessState`·`ReadinessState`를 보관하고, `LivenessStateHealthIndicator`·`ReadinessStateHealthIndicator`가 이를 `UP`/`DOWN`·`OUT_OF_SERVICE`로 바꿔요(G4·G5).
> - `EventPublishingRunListener`가 컨텍스트 시작 후 `LivenessState.CORRECT`, 실행 완료 후 `ReadinessState.ACCEPTING_TRAFFIC`을 발행하고, **웹 서버 애플리케이션 컨텍스트**(`ServletWebServerApplicationContext` · `ReactiveWebServerApplicationContext`)가 닫힐 때 `REFUSING_TRAFFIC`을 발행해 종료 중 트래픽을 거부하게 해요([[16-06_컨테이너_이미지와_배포|16-06]]의 graceful shutdown과 연결).
> - `SslHealthIndicator`는 `SslInfo`의 체인을 유효·만료 임박·무효로 나눠 세부 정보에 넣고, 무효 체인이 있을 때만 `DOWN`이에요(S1). 3.3.0 jar엔 없고 3.4.0 jar부터 있어요.
>
> 📁 `spring-boot` 4.1.1 `org.springframework.boot.availability` · `EventPublishingRunListener`, `spring-boot-web-server` 4.1.1 `ServletWebServerApplicationContext#doClose` · `ReactiveWebServerApplicationContext#doClose`, `spring-boot-actuator` 3.3.0 · 3.4.0 jar 클래스 목록

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Boot 1.x~2.1 | `HealthIndicator`, 상태 집계 | |
> | Boot 2.2 (2019) | **헬스 그룹** | 용도별 체크 |
> | Boot 2.3 (2020) | **`AvailabilityState`**(Liveness·Readiness), 쿠버네티스 프로브 그룹 | 프로브 표준화 |
> | Boot 3.4 (2024) | **`SslHealthIndicator`**(인증서 만료 경고) | 3.4.0 jar에 추가 |
> | **Boot 4.0 (2025)** | 프로브 **기본 켜짐**(`probes.enabled=true`), 헬스 API가 **`spring-boot-health`** 모듈·패키지로 이동 | 3.5.0 false → 4.0.0 true |
> | Boot 4.1 | 이 장의 기준 | |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 상태 집계는 **가장 나쁜 것**(`DOWN > OUT_OF_SERVICE > UP > UNKNOWN`), DOWN·OUT_OF_SERVICE → **503**.
> - 사용자 정의 상태는 `status.order`·`http-mapping`에 등록.
> - **liveness(재시작) ≠ readiness(트래픽 제외)**, liveness엔 내부 상태만.
> - `AvailabilityChangeEvent`로 상태를 바꾸고 `ApplicationAvailability`로 읽기.
> - Boot 4: **프로브 기본 켜짐**, `/livez`·`/readyz`(add-additional-paths), 패키지 이동.
> - SSL 만료 임박은 `expiringChains`(UP), 무효면 DOWN.
> - 🔑 **한 문장 암기**: "**바리스타가 쓰러졌을 때만 교대(liveness), 주문 못 받을 땐 안내만(readiness) — 결제 단말기 고장으로 바리스타를 바꾸지 않는다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[16-01_Actuator|16-01 Actuator]]
- 이 장을 기반으로 하는 개념: [[16-06_컨테이너_이미지와_배포|16-06 쿠버네티스 프로브·graceful shutdown]] → [[20-07_서킷_브레이커|20-07 서킷 브레이커]]

---

## 11. 🏋️ 연습 문제

**문제 1. (응답 예측)** 기본 설정(Boot 4.1)에서 DB 인디케이터가 `DOWN`이면?
- (a) `/actuator/health`
- (b) `/actuator/health/liveness`
- (c) `/actuator/health/readiness`

> [!success]- 정답과 해설
> (a) **503 DOWN** — 전체 집계(H3). (b) **200 UP** — 기본 liveness는 `livenessState`만(H4). (c) **200 UP** — 기본 readiness도 `readinessState`만(H4). DB를 readiness에 넣을지는 설계 선택이에요.

**문제 2. (버그 찾기)** 문제 세 가지는?

```java
@Component("partner")
class PartnerHealth implements HealthIndicator {
    public Health health() {
        boolean ok = restClient.get().uri("https://partner/api/ping").retrieve().toBodilessEntity()   // ① 타임아웃 없음
            .getStatusCode().is2xxSuccessful();
        return ok ? Health.up().build() : Health.status("PARTIAL").build();                          // ②
    }
}
// application.yml
// management.endpoint.health.group.liveness.include: livenessState, partner                     // ③
```

> [!success]- 정답과 해설
> ① **외부 호출 + 타임아웃 없음** — 프로브가 몇 초씩 걸리거나 멈춰요. 타임아웃·캐시된 결과로.
> ② **`PARTIAL` 미등록** — `status.order`에 없으면 집계에서 빠져 경보가 안 울려요(H6).
> ③ **liveness에 외부 파트너** — 파트너 장애 때 전 파드 재시작 루프(G8). ops 그룹으로.

**문제 3. (설계 선택)** 기동할 때 메뉴 캐시를 2분 동안 데워야 해요. 쿠버네티스와 Boot를 어떻게 설정할까요?

> [!success]- 정답과 해설
> 캐시를 데우는 동안 `ReadinessState.REFUSING_TRAFFIC`(또는 데우기 완료 후 `ACCEPTING_TRAFFIC` 발행)로 readiness를 내려 두고, 쿠버네티스에는 **startupProbe**(예: 5초 × 30회 = 150초)를 둬서 그동안 liveness가 실패로 재시작시키지 않게 해요. liveness는 `livenessState`만 유지해요(5.4 ⑤⑥).

---

## 12. 🎤 면접 질문

> [!question]- Q. liveness와 readiness 프로브의 차이와 Spring Boot에서의 구성은요?
> liveness는 프로세스가 복구 불가능하게 고장 났는지를 보고 실패하면 쿠버네티스가 컨테이너를 재시작합니다. readiness는 지금 트래픽을 받을 수 있는지를 보고 실패하면 서비스 엔드포인트에서 제외만 합니다. Spring Boot는 `LivenessState`·`ReadinessState`를 관리하고 `/actuator/health/liveness`·`/readiness` 그룹으로 노출하며, Boot 4에선 기본으로 켜집니다. liveness엔 앱 내부 상태만 넣고, 외부 의존성은 넣지 않습니다. 외부 장애는 재시작으로 고쳐지지 않고 연쇄 재시작만 일으키기 때문입니다.
>
> ↳ **꼬리 질문**: 기동 중이나 종료 중 트래픽은 어떻게 막나요? → Boot가 기동 완료 후 `ACCEPTING_TRAFFIC`, 종료 시작 시 `REFUSING_TRAFFIC`을 발행해 readiness가 바뀝니다. 추가 준비 작업이 있으면 `AvailabilityChangeEvent`로 직접 내렸다 올리고, 느린 기동은 startupProbe로 보호합니다.

---

## ✅ 셀프 체크

- [ ] 상태 집계 규칙과 HTTP 코드 매핑을 설명할 수 있다
- [ ] 헬스 그룹을 만들고 사용자 정의 상태를 등록할 수 있다
- [ ] liveness와 readiness의 차이, 외부 의존성 배치 원칙을 설명할 수 있다
- [ ] Boot 4의 프로브 기본값과 `/livez`·`/readyz`를 안다
- [ ] SSL 만료 체크 결과를 읽고 커스텀 인디케이터를 만들 수 있다

## 📚 참고 자료

- [Spring Boot Reference — Health · Kubernetes Probes](https://docs.spring.io/spring-boot/reference/actuator/endpoints.html#actuator.endpoints.health) · [Application Availability](https://docs.spring.io/spring-boot/reference/features/spring-application.html#features.spring-application.application-availability)
- [Kubernetes — Configure Liveness, Readiness and Startup Probes](https://kubernetes.io/docs/tasks/configure-pod-container/configure-liveness-readiness-startup-probes/)
- 소스 대조: `spring-boot-health` 4.0.0 · 4.1.1 설정 메타데이터와 클래스 목록, `spring-boot-actuator-autoconfigure` 3.5.0 메타데이터(`probes.enabled=false`), `spring-boot-actuator` 3.3.0 · 3.4.0 · 3.5.0 클래스 목록(`SslHealthIndicator`, `actuate.health.HealthIndicator`)
- 실행 확인: 집계·HTTP 코드·사용자 정의 상태(H1\~H8), 그룹·가용성 상태·추가 경로·liveness 오용(G1\~G8), SSL 만료 임박(S1) — Boot 4.1.1 · JDK 21
- 실행하지 않은 것: 쿠버네티스 위 실제 프로브 동작, 5.4 매니페스트와 `CacheWarmer`, 🧪 1~3, 연습 문제(위 실험 규칙으로 판단)

---

⬅️ 이전: [[16-01_Actuator|16-01 Actuator]] · 🗺 [[16-00_부트_운영과_배포_개요|파트 지도]] · ➡️ 다음: [[16-03_메트릭과_Micrometer|16-03 관측성 1]]
