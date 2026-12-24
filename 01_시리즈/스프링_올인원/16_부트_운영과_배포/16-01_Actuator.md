---
id: "16-01"
title: "Actuator: 운영을 위한 엔드포인트"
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

# 16-01. Actuator: 운영을 위한 엔드포인트

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 실행 중인 애플리케이션의 상태를 어떻게 들여다볼까?
>
> 이 장을 마치면,
> - Actuator 엔드포인트(health · info · metrics · env · loggers · beans · conditions · mappings · threaddump · heapdump …)가 **무엇을 보여주는지** 말할 수 있어요
> - **노출(exposure)과 접근(access)을** 구분해 설정하고, 기본값이 **health만 노출**인 이유를 설명할 수 있어요
> - **관리 포트 분리**와 **민감 정보 마스킹(`show-values`)으로** 운영 엔드포인트를 안전하게 둘 수 있어요
> - **`@Endpoint`로** 커스텀 엔드포인트를 만들 수 있어요
> - Boot 4.1에서 `/actuator/info`의 **프로세스 정보에 추가된 항목**(가동 시간 · 시작 시각 · 시간대 …)과 인증서 정보를 켤 수 있어요
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[05-05_자동_구성의_원리|05-05 자동 구성]], [[05-07_외부_설정과_우선순위|05-07 외부 설정]], [[05-09_로깅|05-09 로깅]] · 📌 기준 Spring Boot 4.1 (확인 2026-11-12)

> **한 줄 요약**: `spring-boot-starter-actuator`를 넣으면 앱 내부 상태를 보는 **엔드포인트 묶음**이 생겨요. 각 엔드포인트는 **접근(access: 끔/읽기 전용/전체)과** **노출(HTTP·JMX에 내놓을지)이** 따로 정해지고, HTTP 기본 노출은 **`health`뿐**이에요. 더 열 때는 `management.endpoints.web.exposure.include`로 **필요한 것만**, 값은 기본으로 `******`로 가려지며(`show-values=never`), 운영에선 **관리 포트를 분리**하고 보안을 걸어요.

🗺 **지금 어디쯤?** `부트` › `16 운영 · 관측성 · 배포` › **Actuator** — 16부의 입구예요. 다음 장 [[16-02_Health와_프로브|16-02]]에서 `health`를, [[16-03_메트릭과_Micrometer|16-03]]에서 `metrics`를 깊게 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **엔드포인트** | 운영 정보를 보거나 조작하는 단위. ID로 구분(`health`, `env`, `loggers` …) |
| **접근(access)** | 엔드포인트를 쓸 수 있는지: `none`(끔) · `read-only`(읽기만) · `unrestricted`(쓰기까지) |
| **노출(exposure)** | 어떤 기술(HTTP, JMX)로 바깥에 내놓을지 |
| **관리 포트** | 앱 트래픽과 분리된 Actuator 전용 포트(`management.server.port`) |
| **sanitize(마스킹)** | `env`·`configprops`에서 값을 `******`로 가리는 것 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 운영 첫 달, 새벽에 주문이 안 된다는 연락을 받았어요.

1. **어떤 설정으로 떠 있나?** — 서버에 SSH로 들어가 `application.yml`·환경 변수·실행 인자를 하나씩 확인했어요. 실제로 적용된 값이 무엇인지 확신할 수 없었어요.
2. **로그 레벨을 올리려면 재시작** — DEBUG 로그가 필요했지만 재시작하면 문제 상황이 사라졌어요.
3. **스레드가 어디서 멈췄나?** — `jstack`을 쓰려고 컨테이너에 JDK 도구를 설치해야 했어요.
4. **자동 구성이 왜 안 됐나?** — 빈이 등록됐는지, 어떤 조건에서 빠졌는지 알 길이 없었어요.

Actuator는 이것들을 **HTTP 엔드포인트로** 제공해요: `env`(적용된 설정과 출처), `loggers`(실행 중 레벨 변경), `threaddump`, `conditions`(자동 구성 평가 결과), `beans` …

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> - **Actuator** = 매장 **뒷문의 점검 패널**. 전력 상태(health), 매장 정보(info), 판매 계기판(metrics), 설비 설정표(env), 방송 볼륨(loggers)이 있어요.
> - **접근(access)** = 패널의 각 스위치에 **덮개**를 씌울지: 아예 잠금(none) · 보기만(read-only) · 조작 가능(unrestricted).
> - **노출(exposure)** = 그 스위치를 **손님 쪽 창구(HTTP)에도** 내놓을지. 기본은 "전력 상태" 표시등 하나만 밖에 보여요.
> - **관리 포트** = 점검 패널을 **직원 전용 출입문**으로 옮기기.
> - **마스킹** = 설정표의 금고 비밀번호 칸을 `******`로 가리기.
>
> **비유와 실제가 다른 점**: 덮개(access)와 창구 노출(exposure)은 **둘 다 열려야** 밖에서 쓸 수 있어요. 노출만 했는데 access가 `none`이면 404예요(5.3 S4).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 주요 엔드포인트

| ID | 보여주는 것 | 비고 |
|---|---|---|
| `health` | 상태(UP/DOWN), 그룹(liveness·readiness) | 기본 노출, [[16-02_Health와_프로브\|16-02]] |
| `info` | 빌드·git·자바·OS·**프로세스**·SSL 인증서·`info.*` 속성 | 기여자별로 켬(4.4) |
| `metrics` | Micrometer 계측값 | [[16-03_메트릭과_Micrometer\|16-03]] |
| `env` | 적용된 설정 값과 **출처(property source)** | 값은 기본 마스킹 |
| `configprops` | `@ConfigurationProperties` 빈의 값 | 값은 기본 마스킹 |
| `loggers` | 로거 레벨 조회 · **실행 중 변경** | `POST` |
| `beans` · `conditions` · `mappings` | 빈 목록 · 자동 구성 조건 평가 · URL 매핑 | 디버깅용 |
| `threaddump` · `heapdump` | 스레드 덤프 · 힙 덤프 파일 | **heapdump는 기본 접근 `none`** |
| `scheduledtasks` · `sbom` · `caches` · `flyway` · `httpexchanges` … | 기능별(조건부) | |
| `shutdown` | 앱 종료 | 기본 접근 `none` |

5.1 A2: 모두 노출했을 때 이 실험 앱에서 보인 엔드포인트 — `beans, cafe(커스텀), conditions, configprops, env, health, info, loggers, mappings, metrics, sbom, scheduledtasks, threaddump`(경로 변수용 링크 제외). `heapdump`·`shutdown`은 접근이 `none`이라 없었어요.

### 4.2 접근(access)과 노출(exposure)

```properties
# 노출: HTTP로 무엇을 내놓을지 (기본: health)
management.endpoints.web.exposure.include=health,info,metrics,loggers
management.endpoints.web.exposure.exclude=env

# 접근: 엔드포인트별 none / read-only / unrestricted
management.endpoints.access.default=read-only           # 전체 기본값(지정 안 하면 엔드포인트별 기본)
management.endpoint.loggers.access=read-only            # 조회만, POST는 405
management.endpoint.heapdump.access=unrestricted        # 기본 none → 필요할 때만
```

| 설정(5.3) | 결과 |
|---|---|
| 기본 | `/actuator` 링크에 `health`만, `/actuator/info`·`/actuator/env` → **404** |
| `loggers.access=read-only` | GET 200, POST **405 Method Not Allowed** |
| 노출했지만 `cafe.access=none` | **404** |

- **접근**(Boot 3.4+의 `Access` 모델)은 엔드포인트가 **존재하고 무엇을 허용하는지**, **노출**은 **어느 통로로 내놓는지**예요. 옛 `management.endpoint.<id>.enabled`는 3.4에서 `access`로 바뀌었어요.
- `*`로 전부 노출하는 건 개발 환경에서만. 운영에선 **필요한 목록만**.

### 4.3 민감 정보 — `show-values`

```properties
management.endpoint.env.show-values=never            # 기본: 모든 값 ******
management.endpoint.configprops.show-values=never
# when-authorized: 인증된 사용자(+역할)에게만, always: 항상(개발용)
```

- 기본(`never`): `cafe.payment.secret-key` → `"value":"******"`, 출처(`commandLineArgs`)만 보여요(5.2 A3).
- `always`: `cafe.name` → `스프링카페`, **`secret-key` → `sk-1234`**(S2). **모든 값이 그대로** 나와요. 운영에서 `always`는 금지, 필요하면 `when-authorized` + 역할(`management.endpoint.env.roles`).
- 키 이름 기반 부분 마스킹이 필요하면 `SanitizingFunction` 빈으로 규칙을 추가해요.

### 4.4 `info` — Boot 4.1의 프로세스 정보

```properties
management.info.process.enabled=true    # 기본 false
management.info.java.enabled=true       # 기본 false
management.info.os.enabled=true         # 기본 false
management.info.ssl.enabled=true        # 기본 false — SSL 번들 인증서 정보·만료
management.info.env.enabled=true        # info.* 속성 노출
info.cafe.owner=태인
```

5.2 A7: `info` 최상위 `[cafe, java, process]`, `process` 키 = `[cpus, currentTime, locale, memory, owner, parentPid, pid, startTime, timezone, uptime, workingDirectory]`, `uptime = PT3.7S`, `timezone = Etc/UTC`.

- **Boot 4.1에서 추가된 항목**: `uptime` · `startTime` · `currentTime` · `timezone` · `locale` · `workingDirectory`(4.0.0의 `ProcessInfo`엔 `cpus` · `memory` · `virtualThreads` · `pid` · `parentPid` · `owner`만). `virtualThreads`는 가상 스레드 스케줄러 정보가 있을 때만 나와요(이 실험은 `null`이라 생략됨).
- `ssl`은 `SslInfo`로 SSL 번들의 인증서 체인·유효기간·상태를 보여줘요(4.0과 같은 구조). 만료 경고는 health 쪽에서 다뤄요([[16-02_Health와_프로브|16-02]]).
- 빌드·git 정보는 각각 `META-INF/build-info.properties`(빌드 플러그인의 `build-info` 목표)와 `git.properties`(git-commit-id 플러그인)가 있으면 자동으로 들어가요.

### 4.5 관리 포트 분리

```properties
management.server.port=8081            # Actuator 전용 포트
management.server.address=127.0.0.1    # 필요하면 내부 인터페이스만
```

5.4: 앱 포트의 `/actuator/health` → **404**, 관리 포트의 `/actuator/health` → 200, 관리 포트의 `/menu` → 404. 별도 포트는 **별도 서블릿 컨텍스트**라 앱의 필터·보안과도 분리돼요. 로드밸런서는 앱 포트만, 모니터링·쿠버네티스 프로브는 관리 포트만 열어요.

### 4.6 보안

- Spring Security가 있으면 Boot 기본 보안이 Actuator에도 적용돼요(`health`를 제외하면 인증 필요). 직접 체인을 만들 땐 **`EndpointRequest`** 매처로 Actuator 경로를 지정해요([[12-08_부트의_보안_자동_구성|12-08]]).

```java
@Bean @Order(1) SecurityFilterChain actuator(HttpSecurity http) throws Exception {
    return http.securityMatcher(EndpointRequest.toAnyEndpoint())
        .authorizeHttpRequests(a -> a
            .requestMatchers(EndpointRequest.to("health", "info")).permitAll()
            .anyRequest().hasRole("OPS"))
        .httpBasic(Customizer.withDefaults())
        .build();
}
```

### 4.7 커스텀 엔드포인트

```java
@Component @Endpoint(id = "cafe")
class CafeEndpoint {
    @ReadOperation  Map<String, Object> status() { … }                         // GET /actuator/cafe
    @ReadOperation  Map<String, Object> menu(@Selector String name) { … }      // GET /actuator/cafe/{name}
    @WriteOperation String setOpen(boolean open) { … }                         // POST /actuator/cafe  {"open": false}
    // @DeleteOperation → DELETE
}
```

- 기술 중립(`@Endpoint`)이라 HTTP·JMX 양쪽에 노출돼요. HTTP 전용은 `@WebEndpoint`.
- 5.2 A6: `{"open":true,"sold":{"라떼":12,"모카":7}}` → selector `{"menu":"라떼","sold":12}` → `POST {"open":false}` → `영업 상태 = false`.
- 쓰기 작업(`@WriteOperation`)은 접근이 `unrestricted`일 때만 열려요.

---

## 5. 🟡 코드로 보기

> 실험 공통: Spring Boot 4.1.1(MVC + `spring-boot-starter-actuator`) · Micrometer 1.17.1 · JDK 21. 실행 인자 `--cafe.name=스프링카페 --cafe.payment.secret-key=sk-1234`.

### 5.1 기본값과 전체 노출 — 실행해 보기

```
A1 기본 /actuator = 200 {"_links":{"self":{…},"health":{…},"health-path":{…}}}
A1 기본 /actuator/health = 200 {"groups":["liveness","readiness"],"status":"UP"}
A1 기본 /actuator/info = 404 / env = 404
A2 exposure=* 엔드포인트 21개 = [self, cafe, cafe-name, beans, conditions, configprops, configprops-prefix, env, env-toMatch,
   info, loggers, loggers-name, threaddump, sbom, sbom-id, scheduledtasks, mappings, health, health-path, metrics, metrics-requiredMetricName]
```

### 5.2 env · loggers · 커스텀 · info — 실행해 보기

```bash
curl localhost:8080/actuator/loggers/ops.cafe
curl -X POST -H 'Content-Type: application/json' -d '{"configuredLevel":"DEBUG"}' localhost:8080/actuator/loggers/ops.cafe
```

```
A3 env 값 기본(show-values=never) = 200 {…"property":{"source":"commandLineArgs","value":"******"}, …}
A4 loggers 조회 = 200 {"effectiveLevel":"INFO"}
A4 loggers POST DEBUG = 204 → 200 {"configuredLevel":"DEBUG","effectiveLevel":"DEBUG"}
A6 커스텀 /actuator/cafe = 200 {"open":true,"sold":{"라떼":12,"모카":7}} / selector = 200 {"menu":"라떼","sold":12}
   / POST = 200 영업 상태 = false → 200 {"open":false,"sold":{"라떼":12,"모카":7}}
A7 info 최상위 키 = [cafe, java, process] / cafe = {"owner":"태인"}
A7 info.process 키 = [cpus, currentTime, locale, memory, owner, parentPid, pid, startTime, timezone, uptime, workingDirectory]
   / uptime = "PT3.705620067S" / timezone = "Etc/UTC"
A8 threaddump 앞부분 = 200 {"threads":[{"blockedCount":28,"blockedTime":-1,"daemon":false, …
```

### 5.3 show-values와 access — 실행해 보기

```
--management.endpoint.env.show-values=always --management.endpoint.loggers.access=read-only --management.endpoint.cafe.access=none
S1 show-values=always: cafe.name = {"value":"스프링카페"}
S2 show-values=always: secret-key = {"value":"sk-1234"}            ← 운영 금지
S3 loggers access=read-only: GET = 200 / POST = 405 Method Not Allowed
S4 cafe access=none = 404
```

### 5.4 관리 포트 — 실행해 보기

```
--management.server.port=0
M1 앱 포트 /actuator/health = 404 / /menu = 200 메뉴
M2 관리 포트(별도) /actuator/health = 200 {"groups":["liveness","readiness"],"status":"UP"} / /menu = 404
```

### 5.5 ☕ Spring Café 실무 — 운영 설정 한 세트

```yaml
management:
  server:
    port: 8081                                   # ① 직원 전용 출입문
  endpoints:
    web:
      exposure:
        include: health, info, metrics, prometheus, loggers   # ② 필요한 것만
  endpoint:
    env:
      show-values: when-authorized               # ③ 권한 있는 운영자만 값 확인
      roles: OPS
    loggers:
      access: unrestricted                       # ④ 장애 때 레벨 변경
    heapdump:
      access: none                               # ⑤ 기본값 유지(필요 시 일시적으로)
  info:
    process:
      enabled: true                              # ⑥ 가동 시간·시작 시각(4.1)
    java:
      enabled: true
info:
  cafe:
    owner: 태인
```

① 관리 포트 분리 + 네트워크 정책으로 내부에서만. ② 노출 최소화. ③ 값 확인은 인증 + 역할. ④ 로그 레벨 변경은 운영의 핵심 도구. ⑤ 힙 덤프는 수 GB·개인 정보 포함 가능 — 평소엔 끄고 필요할 때만. ⑥ "언제 재시작됐지?"를 바로 확인. (YAML 설정 묶음 자체는 실행하지 않았고, 각 항목은 5.1~5.4에서 개별 확인했어요.)

> [!example] 🧪 직접 해보기
> 1. `management.endpoints.access.default=read-only`를 주고 `POST /actuator/loggers/…`가 어떻게 되는지 보세요.
> 2. `/actuator/conditions`에서 `DataSourceAutoConfiguration`이 왜 빠졌는지(또는 들어갔는지) 찾아보세요.
> 3. `SanitizingFunction` 빈으로 `.*key.*`만 가리고 나머지는 보이게 만들어 보세요(`show-values=always`와 함께).

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Actuator를 넣으면 모든 엔드포인트가 열린다"
> **왜 그렇게 생각하기 쉬울까?** 옛 버전(Boot 1.x)은 많은 엔드포인트가 기본 노출이었어요.
> ✅ **사실**: HTTP 기본 노출은 **`health`뿐**이에요(A1). `heapdump`·`shutdown`은 노출해도 기본 접근이 `none`이에요.

> [!failure] ❌ 오해 2: "`env`는 값이 보이니 설정 확인용으로 열어 두면 된다"
> **왜 그렇게 생각하기 쉬울까?** 개발 중엔 값이 보였던 기억 때문이에요(`show-values=always`).
> ✅ **사실**: 기본은 모든 값 `******`(A3). `always`면 비밀 키까지 그대로 나와요(S2). 운영에선 `when-authorized` + 역할.

> [!failure] ❌ 오해 3: "노출(exposure)에 넣었으니 쓸 수 있다"
> **왜 그렇게 생각하기 쉬울까?** 설정이 하나라고 생각하니까요.
> ✅ **사실**: 접근(access)도 열려 있어야 해요. 노출됐어도 `access=none`이면 404, `read-only`면 쓰기 405(S3·S4).

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `exposure.include=*`가 운영까지
> **증상**: 보안 점검에서 `/actuator/env`, `/actuator/beans`, `/actuator/mappings`가 외부에서 보인다는 지적.
> **원인**: 개발용 `*` 설정이 운영 프로필에도 남았어요.
> **해결**: 운영 프로필에 명시적 목록, 관리 포트 분리, 보안 체인(`EndpointRequest`).

> [!warning] ⚠️ 함정 2: 힙 덤프로 장애 확대
> **증상**: 메모리 문제 조사하려고 `heapdump`를 받았더니 앱이 몇 초 멈추고 디스크가 찼어요.
> **원인**: 힙 덤프는 **전체 힙을 파일로** 쓰는 동안 앱이 멈추고, 파일에 개인 정보가 들어가요.
> **해결**: 평소 `access: none`(3.5+ 기본), 필요할 때 트래픽에서 뺀 인스턴스에서만, 파일 보관·폐기 규칙.

> [!warning] ⚠️ 함정 3: 로그 레벨을 올려 두고 잊음
> **증상**: 며칠 뒤 디스크 사용량 폭증.
> **원인**: `loggers`로 DEBUG를 켜고 되돌리지 않았어요(재시작 전까지 유지).
> **해결**: 바꿀 때 **되돌림 시각**을 기록(런북), `configuredLevel: null`로 원복, 범위를 좁은 로거로.

**베스트 프랙티스**

- 노출은 **목록으로 최소**, 위험 엔드포인트(`heapdump`·`shutdown`·`env`)는 접근으로 잠그기.
- **관리 포트 분리** + 내부 네트워크 + 보안 체인.
- 값 마스킹 기본 유지(`show-values: never` 또는 `when-authorized`).
- 운영 도구: `health`(프로브), `info`(버전·가동 시간), `metrics`/`prometheus`, `loggers`.
- 커스텀 엔드포인트로 **업무 운영 정보**(영업 상태 등)를 노출하되 쓰기는 권한 있는 사람만.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스로 확인 1 — 기본값들 (펼치기)
> - `spring-boot-actuator-autoconfigure` 4.1.1 설정 메타데이터: `management.endpoints.web.exposure.include` 기본 `["health"]`, `management.endpoint.env.show-values`·`configprops.show-values` 기본 `never`, `management.info.process/java/os/ssl/env.enabled` 기본 `false`, `management.info.build/git/defaults.enabled` 기본 `true`.
> - `HeapDumpWebEndpoint`·`ShutdownEndpoint`: `@WebEndpoint(id = "heapdump", defaultAccess = Access.NONE)`, `@Endpoint(id = "shutdown", defaultAccess = Access.NONE)`. 3.4.0의 `HeapDumpWebEndpoint`에는 `defaultAccess`가 없고(기본 허용), **3.5.0부터 `NONE`이에요**.
>
> 📁 `spring-boot-actuator` 3.4.0 · 3.5.0 · 4.0.0 · 4.1.1 jar 바이트코드, `spring-boot-actuator-autoconfigure` 4.1.1 메타데이터

> [!info]- 🔬 소스로 확인 2 — 4.1의 `ProcessInfo` (펼치기)
> - `spring-boot` 4.0.0 `org.springframework.boot.info.ProcessInfo`의 공개 getter: `getCpus` · `getMemory` · `getVirtualThreads` · `getPid` · `getParentPid` · `getOwner`.
> - 4.1.1에서 추가: `getUptime` · `getStartTime` · `getCurrentTime` · `getTimezone` · `getLocale` · `getWorkingDirectory`. `ProcessInfoContributor`가 이 객체를 `info.process`로 내보내요(A7).
> - `SslInfo`(인증서 체인·`CertificateValidityInfo`)는 4.0.0과 4.1.1의 공개 API가 같아요.
>
> 📁 `spring-boot` 4.0.0 · 4.1.1 `ProcessInfo` · `SslInfo`, `spring-boot-actuator` `ProcessInfoContributor` · `SslInfoContributor`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Boot 1.x (2014) | Actuator 등장, 많은 엔드포인트 기본 노출 | 편하지만 위험 |
> | Boot 2.0 (2018) | `/actuator` 기본 경로, **HTTP 기본 노출 최소화**, 기술 중립 `@Endpoint`, Micrometer | 안전한 기본값 |
> | Boot 3.0 (2022) | `env`·`configprops` **값 기본 마스킹**(`show-values`) | 민감 정보 보호 |
> | Boot 3.3 (2024) | `info`의 프로세스 정보, `sbom` 엔드포인트 | |
> | Boot 3.4 (2024) | **접근(Access) 모델**: `management.endpoint.<id>.access` · `management.endpoints.access.default` | `enabled` 대체 |
> | Boot 3.5 (2025) | `heapdump` 기본 접근 `NONE` | 3.5.0 jar 확인 |
> | **Boot 4.1 (2026)** | `info.process`에 **uptime · startTime · currentTime · timezone · locale · workingDirectory** | 4.0.0 · 4.1.1 jar 비교 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - Actuator = 운영용 엔드포인트 묶음. **HTTP 기본 노출은 `health`뿐**.
> - **접근(none/read-only/unrestricted) + 노출(include/exclude)** 둘 다 열려야 사용 가능.
> - `env`·`configprops` 값은 기본 `******`, `always`는 운영 금지.
> - 관리 포트 분리, 보안은 `EndpointRequest`.
> - 커스텀은 `@Endpoint` + `@ReadOperation`/`@WriteOperation`/`@Selector`.
> - 4.1: `info.process`에 가동 시간·시작 시각·시간대 등.
> - 🔑 **한 문장 암기**: "**점검 패널은 뒷문(관리 포트)에, 스위치는 덮개(access)와 창구(exposure) 둘 다 열어야 쓰고, 금고 번호는 가린다(show-values).**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[05-07_외부_설정과_우선순위|05-07 외부 설정]], [[05-09_로깅|05-09 로깅]], [[12-08_부트의_보안_자동_구성|12-08 보안 자동 구성]]
- 이 장을 기반으로 하는 개념: [[16-02_Health와_프로브|16-02 Health]] → [[16-03_메트릭과_Micrometer|16-03 메트릭]] → [[16-06_컨테이너_이미지와_배포|16-06 쿠버네티스 배포]]

---

## 11. 🏋️ 연습 문제

**문제 1. (응답 예측)** 다음 설정에서 각 요청의 상태 코드는?

```properties
management.endpoints.web.exposure.include=health,loggers,heapdump
management.endpoint.loggers.access=read-only
```
- (a) `GET /actuator/heapdump`
- (b) `POST /actuator/loggers/ops.cafe`
- (c) `GET /actuator/env`

> [!success]- 정답과 해설
> (a) **404** — 노출 목록에 있어도 heapdump의 기본 접근이 `none`이에요.
> (b) **405** — 읽기 전용(S3).
> (c) **404** — 노출 목록에 없어요(A1).

**문제 2. (버그 찾기)** 운영 설정의 문제 세 가지는?

```yaml
management:
  endpoints.web.exposure.include: "*"
  endpoint:
    env.show-values: always
    shutdown.access: unrestricted
```

> [!success]- 정답과 해설
> 1. **전체 노출** — 운영 정보·매핑·빈 목록이 공개돼요. 필요한 목록만.
> 2. **`show-values: always`** — 비밀 키가 그대로 노출(S2). `never` 또는 `when-authorized`.
> 3. **`shutdown` 허용 + 전체 노출** — 누구든 `POST /actuator/shutdown`으로 앱을 끌 수 있어요. 기본(`none`) 유지.

**문제 3. (설계 선택)** 쿠버네티스에 배포하는 주문 서비스예요. 프로브·Prometheus 수집·장애 때 로그 레벨 변경이 필요해요. Actuator를 어떻게 구성할까요?

> [!success]- 정답과 해설
> 관리 포트(예: 8081)를 분리하고 Service에는 앱 포트만 노출, 프로브와 Prometheus는 파드의 관리 포트로 접근. 노출은 `health, info, prometheus, loggers`. `loggers`는 `unrestricted`지만 보안 체인으로 `OPS` 역할만 쓰기 허용, `env`는 노출하지 않거나 `when-authorized`. 헬스 프로브 그룹은 [[16-02_Health와_프로브|16-02]]에서.

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring Boot Actuator를 운영에서 안전하게 쓰려면 어떻게 하나요?
> HTTP 노출은 기본이 `health`뿐이므로 필요한 엔드포인트만 `exposure.include`로 열고, 위험한 `heapdump`·`shutdown`은 접근을 `none`으로 유지합니다. Actuator는 `management.server.port`로 별도 포트에 두고 내부 네트워크에서만 접근하게 하며, Spring Security로 `EndpointRequest` 매처를 써서 운영 역할만 허용합니다. `env`·`configprops`의 값은 기본 마스킹을 유지하거나 `when-authorized`로만 보이게 합니다.
>
> ↳ **꼬리 질문**: 노출과 접근은 어떻게 다른가요? → 접근(Boot 3.4+)은 엔드포인트가 존재하고 읽기/쓰기를 허용하는지, 노출은 그 엔드포인트를 HTTP나 JMX로 내놓을지입니다. 둘 다 허용돼야 HTTP로 쓸 수 있고, 노출됐더라도 `read-only`면 쓰기 요청은 405입니다.

---

## ✅ 셀프 체크

- [ ] 주요 엔드포인트가 무엇을 보여주는지 말할 수 있다
- [ ] 접근과 노출을 구분해 설정할 수 있다
- [ ] `show-values`로 민감 정보를 보호할 수 있다
- [ ] 관리 포트를 분리하고 보안을 걸 수 있다
- [ ] 커스텀 엔드포인트를 만들고 4.1의 info 프로세스 정보를 켤 수 있다

## 📚 참고 자료

- [Spring Boot Reference — Production-ready Features: Endpoints](https://docs.spring.io/spring-boot/reference/actuator/endpoints.html) · [Monitoring and Management over HTTP](https://docs.spring.io/spring-boot/reference/actuator/monitoring.html)
- 소스 대조: `spring-boot-actuator-autoconfigure` 4.1.1 설정 메타데이터(`management.endpoint.env.roles` 포함), spring-boot-actuator 3.0.0 · 3.2.0 · 3.3.0 jar의 `Show` · `ProcessInfoContributor` · `SbomEndpoint` · `Access` 존재 여부, `spring-boot-actuator` 3.4.0 · 3.5.0 · 4.0.0 · 4.1.1 `HeapDumpWebEndpoint`(`defaultAccess`) · `ShutdownEndpoint`, `spring-boot` 4.0.0 · 4.1.1 `ProcessInfo` · `SslInfo`
- 실행 확인: 기본·전체 노출(A1·A2), env 마스킹·loggers 변경·커스텀 엔드포인트·info·threaddump(A3\~A8), show-values·access(S1\~S4), 관리 포트(M1·M2) — Boot 4.1.1 · JDK 21
- 연습 문제 1 실행 확인: (a) 404 · (b) 405 · (c) 404
- 실행하지 않은 것: Spring Security와 `EndpointRequest` 체인(4.6 코드), SSL info, 5.5 설정 묶음 전체, 🧪 1~3

---

⬅️ 이전: [[15-16_가상_스레드_vs_리액티브|15-16 가상 스레드 vs 리액티브]] · 🗺 [[16-00_부트_운영과_배포_개요|파트 지도]] · ➡️ 다음: [[16-02_Health와_프로브|16-02 Health 체크와 Kubernetes 프로브]]
