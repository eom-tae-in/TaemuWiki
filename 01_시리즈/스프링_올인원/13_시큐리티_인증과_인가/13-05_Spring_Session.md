---
id: "13-05"
title: "Spring Session: 분산 세션"
part: "13 Spring Security ② 인증과 인가"
track: "시큐리티"
type: chapter
level: 실무
status: 완료
animation: 계획
star: false
verified: 2026-11-11
versions: "Spring Security 7.1 · Spring Session 4.1 · Spring Boot 4.1"
tags: [spring, spring/security]
---

# 13-05. Spring Session: 분산 세션

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 서버가 여러 대일 때 로그인이 풀리지 않게 하려면?
>
> 이 장을 마치면,
> - 서버 여러 대에서 로그인이 풀리는 이유와 **스티키 세션의 한계**를 **설명할 수 있어요**
> - `SessionRepositoryFilter`가 `HttpSession`을 **바꿔치기하는 원리**를 **그릴 수 있어요**
> - Redis·JDBC 세션 저장소를 Boot로 **설정하고 고를 수 있어요**
> - 세션 **직렬화** 문제를 예방하고, JSON 직렬화로 **바꿀 수 있어요**
> - 사용자 이름으로 세션을 찾는 **인덱싱**으로 "모든 기기에서 로그아웃"과 분산 동시 세션 제어를 **구현할 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[13-04_세션_관리와_RememberMe|13-04 세션 관리]], [[12-05_SecurityContext|12-05 SecurityContext 저장]] · 📌 기준 Spring Security 7.1 · Spring Session 4.1 · Boot 4.1 (확인 2026-11-11)

> **한 줄 요약**: 서블릿 세션은 기본적으로 **그 서버의 메모리**에 있어서, 요청이 다른 서버로 가면 로그인이 풀려요. Spring Session은 **맨 앞의 필터**가 `HttpSession`을 **Redis·DB에 저장되는 세션으로 바꿔치기**해서, 어느 서버로 가든 같은 세션을 보게 해요. 애플리케이션 코드와 스프링 시큐리티는 **아무것도 바꾸지 않아도** 돼요.

🗺 **지금 어디쯤?** `시큐리티` › `13 Spring Security ② 인증과 인가` › **Spring Session** — 앞 장에서 한 서버 안의 세션 관리를 봤어요. 이 장에서는 서버가 **여러 대**일 때 세션을 공유하는 법을 보고, 다음 장부터는 인증에서 **인가**로 넘어가요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **수평 확장(scale-out)** | 서버를 **여러 대로 늘려** 트래픽을 나누는 것 |
| **로드 밸런서** | 들어온 요청을 여러 서버에 **나눠 주는** 장치 (Nginx, AWS ALB …) |
| **스티키 세션(sticky session)** | 로드 밸런서가 **같은 사용자를 늘 같은 서버로** 보내는 설정 |
| **세션 저장소(session store)** | 세션을 서버 메모리 대신 **외부(Redis·DB)에** 두는 곳 |
| **`SessionRepository`** | Spring Session의 세션 **저장·조회·삭제** 인터페이스 |
| **직렬화(serialization)** | 객체를 **바이트·문자열로 바꿔** 저장소에 넣는 것. 꺼낼 땐 역직렬화 |
| **인덱스 세션 저장소** | 세션을 **사용자 이름으로도 찾을 수 있게** 색인을 유지하는 저장소 |
| **`WebSession`** | WebFlux(리액티브)의 세션 ([[15-14_리액티브_보안\|15-14]]) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**가 커지면서 서버를 한 대에서 세 대로 늘렸어요. 그날부터 고객센터 전화가 울렸어요.

> "로그인했는데 장바구니에 담으려니 또 로그인하래요. 그리고 다시 하면 또 …"

원인은 간단했어요. 톰캣의 세션은 **그 톰캣의 메모리**에 있어요. 로그인 요청이 서버 A로 가서 A의 메모리에 세션이 생겼는데, 다음 요청이 서버 B로 가면 B는 그 세션 ID를 몰라요. B 입장에선 처음 보는 손님이에요.

첫 해결책은 **스티키 세션**이었어요. 로드 밸런서가 쿠키를 보고 같은 손님을 늘 같은 서버로 보내요. 당장은 됐지만 새 문제가 생겼어요.

1. **배포할 때마다 로그아웃** — 서버 A를 재시작하면 A의 메모리 세션이 모두 사라져, A에 묶여 있던 손님은 전부 로그인이 풀려요. 무중단 배포([[22-07_무중단_배포|22-07]])가 사실상 불가능해요.
2. **장애 때 세션 증발** — 서버 하나가 죽으면 그 서버의 손님은 모두 튕겨요.
3. **부하 불균형** — 오래 머무는 손님이 몰린 서버만 바빠져요. 오토스케일링으로 서버를 늘려도 기존 손님은 옮겨 가지 않아요.
4. **"모든 기기에서 로그아웃"이 불가능** — 한 사용자의 세션이 어느 서버에 있는지 알 수 없어요.

근본 해결은 세션을 **서버 밖**으로 꺼내는 거예요. 모든 서버가 같은 저장소(Redis·DB)를 보면, 요청이 어디로 가든 같은 세션이에요. 문제는 `HttpSession`이 서블릿 컨테이너가 만드는 객체라는 점이에요. Spring Session은 이걸 **필터로 바꿔치기**해서, 애플리케이션 코드는 그대로 둔 채 저장 위치만 바꿔요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> Spring Café가 매장을 세 곳(서버 A·B·C)으로 늘렸어요.
>
> - **예전**: 손님의 **보관함**(세션)이 각 매장 안에 있었어요. A 매장에서 짐을 맡기고 B 매장에 가면 B는 그 번호표를 몰라요.
> - **스티키 세션**: 입구 안내원(로드 밸런서)이 "손님은 A 매장 전용이에요"라고 늘 A로 보내요. A가 공사로 문을 닫으면 짐이 사라져요.
> - **Spring Session**: 보관함을 세 매장이 함께 쓰는 **중앙 물류 창고**(Redis·DB)로 옮겼어요. 각 매장 입구엔 **물류 연락원**(`SessionRepositoryFilter`)이 서 있어서, 손님 번호표를 보면 창고에서 보관함을 가져다 매장에 놓아 주고, 손님이 나갈 때 변경 사항을 창고에 다시 보내요. 매장 직원들(컨트롤러·스프링 시큐리티)은 예전처럼 "보관함"을 쓸 뿐, 그게 창고에서 왔는지 몰라요.
> - 창고에는 **이름표 색인**(인덱스)도 있어서 "태인 손님 보관함 전부 비워 주세요"(모든 기기 로그아웃)가 가능해요.
>
> **비유와 실제가 다른 점**: 진짜 물류 창고는 물건을 그대로 옮기지만, 세션 저장소에는 객체를 **바이트로 바꿔서**(직렬화) 넣어요. 그래서 세션에 넣는 객체는 **직렬화 가능**해야 하고, 클래스를 바꾸면 창고의 옛 보관함을 **못 읽을** 수 있어요(4.4). 그리고 창고가 멈추면 **모든 매장의 로그인이 멈춰요**. 창고 자체의 가용성이 중요해져요.

---

## 4. 🟢 핵심 개념과 동작 원리

> [!todo] 🎬 애니메이션 계획 — `13-05-shared-session.svg`
> 로드밸런서가 요청을 다른 서버로 보내도, 두 서버가 같은 Redis 세션을 조회해 로그인이 유지되는 장면. 아직 제작 전이라 아래 구조도와 단계 설명으로 대신해요.

```mermaid
flowchart LR
    U(["브라우저<br>Cookie: SESSION=abc"]) --> LB["로드 밸런서<br>(스티키 없음)"]
    LB -->|"요청 1: 로그인"| A
    LB -->|"요청 2: 주문 목록"| B
    subgraph A["서버 A"]
        A1["SessionRepositoryFilter<br>(order MIN+50)"] --> A2["시큐리티 체인<br>(order -100)"] --> A3["컨트롤러"]
    end
    subgraph B["서버 B"]
        B1["SessionRepositoryFilter"] --> B2["시큐리티 체인"] --> B3["컨트롤러"]
    end
    A1 <-->|"세션 abc 저장"| R[("세션 저장소<br>Redis · DB")]
    B1 <-->|"세션 abc 조회"| R
    classDef store fill:#EBFBEE,stroke:#2B8A3E,color:#1F2328
    class R store
```

1. **가장 먼저 끼어들기** — `SessionRepositoryFilter`는 순서 `Integer.MIN_VALUE + 50`으로 등록돼 **스프링 시큐리티(-100)보다도 먼저** 실행돼요. 시큐리티가 세션을 쓸 때 이미 바꿔치기된 세션을 보게 하려는 거예요.
2. **요청 감싸기** — 원래 요청을 `SessionRepositoryRequestWrapper`로 감싸요. 이 감싸개의 `getSession()`은 톰캣 세션이 아니라 **저장소의 세션**을 돌려줘요.
3. **쿠키로 찾기** — `SESSION` 쿠키(기본 이름, 값은 세션 ID의 base64)로 세션 ID를 읽어 저장소에서 꺼내요. 없거나 만료면 필요할 때 새로 만들어요.
4. **평소처럼 쓰기** — 스프링 시큐리티의 `HttpSessionSecurityContextRepository`는 평소처럼 `request.getSession().setAttribute("SPRING_SECURITY_CONTEXT", …)`를 해요. 실제로는 저장소 세션에 들어가요.
5. **응답 직전에 저장** — 요청이 끝나면(또는 응답이 커밋되기 직전·포워드 직전) 바뀐 내용을 저장소에 **커밋**하고, 새 세션이면 `Set-Cookie: SESSION=…`을 내려요.
6. **다른 서버도 같은 결과** — 서버 B도 같은 쿠키로 같은 저장소를 조회하니 **같은 로그인 상태**예요.

### 4.1 스티키 세션 vs 세션 저장소

| | 스티키 세션 | 세션 저장소 (Spring Session) |
|---|---|---|
| 설정 위치 | 로드 밸런서 | 애플리케이션 (+ Redis·DB) |
| 서버 재시작·장애 | 그 서버 사용자 **로그아웃** | 영향 없음 |
| 무중단 배포·오토스케일링 | 어려움 | 쉬움 |
| 사용자별 세션 조회·강제 로그아웃 | 불가 | 가능 (인덱스 저장소) |
| 새 의존성 | 없음 | 저장소 운영 필요, 요청마다 네트워크 왕복 |
| 세션 객체 제약 | 없음 | **직렬화 가능**해야 함 |

### 4.2 저장소 고르기 — Redis와 JDBC

Boot 4.1 레퍼런스는 서블릿 앱용으로 두 저장소를 스타터 하나로 자동 구성해 줘요.

| | Redis (`spring-boot-starter-session-data-redis`) | JDBC (`spring-boot-starter-session-jdbc`) |
|---|---|---|
| 속도 | 메모리라 **빠름** | DB 왕복, 상대적으로 느림 |
| 만료 처리 | Redis TTL | 매분 정리 작업(`cleanup-cron`, 기본 `0 * * * * *`) |
| 사용자별 조회 | **인덱스 저장소**(`@EnableRedisIndexedHttpSession`)에서 지원. 기본 `RedisSessionRepository`는 미지원 | 기본 지원 (`PRINCIPAL_NAME` 칼럼) |
| 운영 부담 | Redis 클러스터·고가용성 필요 | 이미 있는 DB 재사용 가능 |
| 잘 맞는 곳 | 트래픽 많은 서비스 | 트래픽이 적당하고 Redis를 따로 두기 싫을 때 |

JDBC 저장소는 `SPRING_SESSION`(세션 한 줄: ID, 생성·마지막 접근·만료 시각, `PRINCIPAL_NAME`)과 `SPRING_SESSION_ATTRIBUTES`(속성 하나당 한 줄, 값은 바이트) 두 테이블을 써요. 스키마 파일은 `spring-session-jdbc` jar 안에 DB별로 있어요(`schema-h2.sql`, `schema-postgresql.sql` …). 운영에서는 Boot의 자동 초기화보다 Flyway로 관리하는 게 안전해요([[08-14_DB_마이그레이션|08-14]]).

### 4.3 스프링 시큐리티와 함께 쓸 때 — 바뀌는 것과 안 바뀌는 것

| 항목 | 바뀌나? |
|---|---|
| `SecurityFilterChain` 설정, 로그인·로그아웃 코드 | ❌ 그대로 |
| `SecurityContext` 저장 위치 | ✅ 세션 저장소의 `SPRING_SECURITY_CONTEXT` 속성 |
| 세션 쿠키 | ✅ 이름이 `JSESSIONID` → **`SESSION`**, 기본 `HttpOnly`·`SameSite=Lax` (`DefaultCookieSerializer`) |
| 세션 고정 보호(`changeSessionId`) | ✅ 저장소 세션의 ID가 바뀌어요 (Spring Session이 `changeSessionId()` 지원) |
| 동시 세션 제어 | ⚠️ 기본 `SessionRegistryImpl`(메모리)로는 **다른 서버 세션을 몰라요** → `SpringSessionBackedSessionRegistry` 필요 |
| `server.servlet.session.cookie.*` 속성 | ✅ Boot가 `DefaultCookieSerializer`에 반영해요 |
| 세션 타임아웃 | `spring.session.timeout` (없으면 `server.servlet.session.timeout`) |

### 4.4 직렬화 — 세션에 넣은 것은 바이트가 된다

메모리 세션에서는 객체를 **참조**로 넣었지만, 저장소 세션에서는 **바이트로 바꿔** 넣어요. 기본은 **자바 직렬화**(JDBC의 `SerializingConverter`, Redis의 `JdkSerializationRedisSerializer`)예요. 그래서 세 가지를 조심해요.

1. **`Serializable`이 아니면 실패** — 세션에 넣은 객체(그리고 그 안의 필드 전부)가 `Serializable`이어야 해요. `SecurityContext`의 principal로 JPA 엔티티를 넣으면 지연 로딩 프록시 때문에 실패하기 쉬워요([[13-02_UserDetailsService와_PasswordEncoder|13-02]] 함정 1).
2. **클래스를 바꾸면 옛 세션을 못 읽음** — 배포 후 `CafeUser`에 필드를 추가하면 `serialVersionUID`가 달라져 **배포 전 세션의 역직렬화가 실패**해요. 사용자는 갑자기 로그아웃돼요. `serialVersionUID`를 명시하거나 JSON 직렬화를 써요.
3. **스프링 시큐리티 버전업** — 시큐리티 클래스(`UsernamePasswordAuthenticationToken` 등)의 직렬화 형식도 메이저 버전 사이에 바뀔 수 있어요. 메이저 업그레이드 배포 때는 기존 세션이 무효가 될 수 있다고 계획해요.

**JSON 직렬화**는 클래스 변경에 더 너그럽고 저장소에서 사람이 읽을 수 있어요. 대신 스프링 시큐리티 타입을 위한 Jackson 모듈(7.0+ Jackson 3용 `SecurityJacksonModules`, Jackson 2용 `SecurityJackson2Modules`)을 등록하고, 내 principal 클래스도 Jackson으로 읽을 수 있게 해야 해요(5.3). 역직렬화는 공격 표면이기도 해서, 시큐리티 모듈은 **허용 목록**에 있는 타입만 읽게 막아 둬요.

### 4.5 인덱싱 — 사용자 이름으로 세션 찾기

`FindByIndexNameSessionRepository#findByPrincipalName("taein")`은 그 사용자의 **모든 세션**을 돌려줘요. 저장소는 세션을 저장할 때 `SecurityContext`의 사용자 이름을 꺼내 색인해 둬요(JDBC는 `PRINCIPAL_NAME` 칼럼). 이걸로 할 수 있는 일이에요.

- **모든 기기에서 로그아웃** — 비밀번호를 바꾸면 그 사용자의 세션을 모두 삭제(5.2).
- **로그인 기기 목록** — "현재 로그인된 기기 3대" 화면.
- **분산 동시 세션 제어** — `SpringSessionBackedSessionRegistry`를 `sessionManagement().sessionRegistry(…)`에 넣으면 [[13-04_세션_관리와_RememberMe|13-04]]의 `maximumSessions`가 **서버 전체** 기준으로 동작해요.

---

## 5. 🟡 코드로 보기

### 5.1 서버 두 대가 세션을 공유하는 모습 — 실행해 보기

같은 JVM에서 Boot 앱 두 개(서버 A·B)를 서로 다른 포트로 띄우고, **같은 H2 데이터베이스**를 JDBC 세션 저장소로 쓰게 했어요. 로그인은 A에서, 주문 조회는 B에서 해요.

```xml
<!-- 의존성 -->
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-session-jdbc</artifactId></dependency>
<dependency><groupId>com.h2database</groupId><artifactId>h2</artifactId></dependency>
```

```java
@RestController
class OrderApi {
    @GetMapping("/orders")
    String orders(@AuthenticationPrincipal UserDetails u, @Value("${cafe.server}") String server) {
        return "[서버 " + server + "] " + u.getUsername() + "님의 주문 목록";
    }
}

// 체인: anyRequest().authenticated() + formLogin (데모라 CSRF는 끔)
static ConfigurableApplicationContext start(String name, String initSchema) {
    return new SpringApplicationBuilder(App.class).properties(
            "server.port=0", "cafe.server=" + name,
            "spring.datasource.url=jdbc:h2:mem:cafe-sessions;DB_CLOSE_DELAY=-1",     // ① 두 서버가 같은 DB
            "spring.session.jdbc.initialize-schema=" + initSchema).run();          // ② A만 스키마 생성
}

try (var a = start("A", "always"); var b = start("B", "never")) {
    // HttpClient + CookieManager로 A에 POST /login → B에 GET /orders
    // 그다음 DB 테이블 조회, B에서 findByPrincipalName → 삭제 → A에 다시 요청
}
// 출력 (Boot 4.1.1 · Spring Session 4.1.1 · Security 7.1.1, 내장 톰캣 2대):
// ① 서버 A 로그인 → 302 Set-Cookie=SESSION=YmE5NDIyYWItYmY3Mi00ZGVlLTg0NzItNTU4NTk5M2Q0ZDky; Path=/; HttpOnly; SameSite=Lax
// ② 서버 B GET /orders → 200 [서버 B] taein님의 주문 목록
// ③ SPRING_SESSION = [{PRINCIPAL_NAME=taein, MAX_INACTIVE_INTERVAL=1800}]
// ③ 속성 이름 = [SPRING_SECURITY_CONTEXT]
// ④ 서버 B에서 taein 세션 찾기 = 1개, 저장소=JdbcIndexedSessionRepository
// ⑤ 세션 삭제 후 서버 A GET /orders → 302 Location=http://localhost:35911/login
```

① 같은 저장소를 보는 것, 이것이 분산 세션의 전부예요. 실무에서는 H2 대신 공용 DB나 Redis예요.
② 두 서버가 동시에 스키마를 만들려다 충돌하지 않게 A만 만들었어요. 운영에서는 Flyway로 미리 만들어요.

결과를 읽어 볼게요.

- ① 쿠키 이름이 **`SESSION`이고**, 값은 세션 ID(UUID)를 base64로 감싼 것이에요. `HttpOnly`와 `SameSite=Lax`가 기본으로 붙었어요.
- ② 로그인은 A에서 했는데 B가 **같은 사용자**를 알아봤어요. 스프링 시큐리티 설정은 한 줄도 바꾸지 않았어요.
- ③ DB에는 세션 한 줄(사용자 이름 `taein`, 1800초 = 30분)과 속성 한 줄(`SPRING_SECURITY_CONTEXT`)이 저장됐어요. 로그인 상태가 정말 **서버 밖**에 있어요.
- ④⑤ B에서 사용자 이름으로 세션을 찾아 지우자, A로 가는 다음 요청은 **로그인 페이지로** 갔어요. "모든 기기에서 로그아웃"이 이렇게 동작해요.

### 5.2 ☕ Spring Café 실무 — Redis 세션 + 모든 기기 로그아웃 + 분산 동시 세션

```xml
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-session-data-redis</artifactId></dependency>
```

```java
@Configuration
@EnableRedisIndexedHttpSession(maxInactiveIntervalInSeconds = 1800)   // ① 인덱스 저장소 (사용자별 조회)
class SessionConfig {
}

@Configuration
class SecurityConfig {
    @Bean
    <S extends Session> SpringSessionBackedSessionRegistry<S> sessionRegistry(
            FindByIndexNameSessionRepository<S> sessions) {
        return new SpringSessionBackedSessionRegistry<>(sessions);      // ② 서버 전체를 아는 명부
    }

    @Bean
    SecurityFilterChain web(HttpSecurity http, SessionRegistry sessionRegistry) throws Exception {
        http.authorizeHttpRequests(a -> a.anyRequest().authenticated())
            .formLogin(Customizer.withDefaults())
            .sessionManagement(s -> s
                .maximumSessions(3)
                .sessionRegistry(sessionRegistry));                     // ③
        return http.build();
    }
}

@Service
class LogoutEverywhereService {
    private final FindByIndexNameSessionRepository<? extends Session> sessions;

    LogoutEverywhereService(FindByIndexNameSessionRepository<? extends Session> sessions) { this.sessions = sessions; }

    public int logoutAll(String username) {                            // ④
        Set<String> ids = sessions.findByPrincipalName(username).keySet();
        ids.forEach(sessions::deleteById);
        return ids.size();
    }
}
```

```properties
spring.data.redis.host=redis.internal
spring.data.redis.port=6379
server.servlet.session.cookie.secure=true
```

① Redis 기본 저장소(`RedisSessionRepository`)는 단순하고 빠르지만 **사용자별 조회를 못 해요**. 모든 기기 로그아웃·분산 동시 세션이 필요하면 **인덱스 저장소**(`RedisIndexedSessionRepository`)를 써요. `@Enable…HttpSession`을 붙이면 Boot의 세션 자동 구성은 물러나고 애노테이션 속성이 설정을 대신해요.
② ③ `SpringSessionBackedSessionRegistry`가 저장소에서 세션 목록을 읽으니, `maximumSessions(3)`이 서버 A·B·C를 **합쳐서** 3개로 동작해요. 이때는 `HttpSessionEventPublisher`가 없어도 돼요(세션 상태를 저장소가 알아요).
④ 비밀번호 변경·계정 탈취 의심 때 호출해요. Remember-Me를 쓴다면 그 토큰도 함께 지워야 해요([[13-04_세션_관리와_RememberMe|13-04]]).

### 5.3 세션을 JSON으로 저장하기 (Redis)

```java
@Bean
RedisSerializer<Object> springSessionDefaultRedisSerializer() {           // ① 이 이름의 빈을 Spring Session이 씀
    JsonMapper mapper = JsonMapper.builder()
            .addModules(SecurityJacksonModules.getModules(getClass().getClassLoader()))   // ② 시큐리티 타입
            .build();
    return new GenericJacksonJsonRedisSerializer(mapper);                // ③ Jackson 3 기반 직렬화기
}
```

① Spring Session의 Redis 설정은 `springSessionDefaultRedisSerializer`라는 이름의 `RedisSerializer` 빈이 있으면 그것을 써요.
② `SecurityJacksonModules`(7.0+, Jackson 3)는 `UsernamePasswordAuthenticationToken`, `User`, `SimpleGrantedAuthority` 같은 시큐리티 타입의 (역)직렬화 규칙과 **허용 목록**을 등록해요. 내 principal 타입(`CafeUser`)은 별도로 허용 목록에 추가하고 Jackson이 읽을 수 있게(생성자 애노테이션 또는 레코드) 만들어야 해요.
③ Spring Data Redis의 Jackson 3 직렬화기 클래스 이름은 버전에 따라 달라질 수 있어요. 쓰는 Spring Data Redis 버전의 API를 확인하세요. 직렬화 방식을 바꾸면 **기존 세션은 읽을 수 없으니** 배포 시점에 모든 사용자가 한 번 로그아웃된다고 계획해요.

> [!example] 🧪 직접 해보기
> 1. 5.1에서 서버 B만 `spring.session.jdbc.initialize-schema=never` 대신 Spring Session 의존성을 빼고(일반 톰캣 세션) 띄워 보세요. ②가 302 → `/login`이 돼요. 세션 공유가 없을 때의 모습이에요.
> 2. 로그인 후 `CafeUser`에 필드를 하나 추가하고(새 `serialVersionUID`) 서버를 다시 띄워 보세요. 기존 세션이 역직렬화되지 않아 로그아웃돼요(4.4 ②).
> 3. Redis라면 `redis-cli`로 `KEYS spring:session:*`를 실행해 세션 키 구조를 직접 보세요. 인덱스 저장소는 `…:index:…PRINCIPAL_NAME_INDEX_NAME:taein` 같은 색인 키를 추가로 만들어요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Spring Session을 쓰려면 스프링 시큐리티 설정이나 컨트롤러 코드를 바꿔야 한다"
> **왜 그렇게 생각하기 쉬울까?** 세션 저장 위치가 바뀌니 세션을 쓰는 코드도 바뀔 것 같아요.
> ✅ **사실**: `SessionRepositoryFilter`가 `HttpServletRequest#getSession()`의 **반환값만** 바꿔치기해요. `HttpSession` API를 쓰는 모든 코드(시큐리티의 `HttpSessionSecurityContextRepository` 포함)는 그대로 동작해요(5.1 ②). 바뀌는 건 의존성·저장소 설정과, 직렬화 가능성 같은 **세션에 넣는 객체의 조건**이에요.

> [!failure] ❌ 오해 2: "Redis 세션이면 사용자별 세션 조회가 당연히 된다"
> **왜 그렇게 생각하기 쉬울까?** Redis에 다 들어 있으니 찾을 수 있을 것 같아요.
> ✅ **사실**: 기본 `RedisSessionRepository`는 **세션 ID로만** 찾아요. 사용자 이름 색인을 유지하는 건 `RedisIndexedSessionRepository`(`@EnableRedisIndexedHttpSession`)예요. 색인 유지에는 Redis 키스페이스 알림 같은 추가 비용이 들어서 기본값이 아니에요. JDBC 저장소는 `PRINCIPAL_NAME` 칼럼으로 기본 지원해요.

> [!failure] ❌ 오해 3: "세션 저장소를 쓰면 무상태(stateless)가 된다"
> **왜 그렇게 생각하기 쉬울까?** 서버에 상태가 없어지니 "무상태 서버"라고 부르기도 해요.
> ✅ **사실**: **애플리케이션 서버**는 무상태가 되지만, 시스템 전체로는 상태가 **저장소로 옮겨 갔을 뿐**이에요. 여전히 세션이 있고, CSRF 보호가 필요하고, 저장소 장애가 로그인 장애가 돼요. 진짜 무상태 인증(토큰)과는 다른 선택이에요([[14-01_토큰_기반_인증과_JWT|14-01]]).

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 배포 직후 전 사용자 로그아웃
> **증상**: 새 버전 배포마다 사용자가 모두 로그아웃돼요. 로그엔 `SerializationFailedException`·`InvalidClassException`이 쌓여요.
> **원인**: 세션에 넣은 클래스(principal, 장바구니 객체)가 바뀌어 옛 바이트를 역직렬화하지 못해요.
> **해결**: 세션에는 **작고 안정적인 객체**만 넣고 `serialVersionUID`를 명시해요. 자주 바뀌는 데이터(장바구니)는 세션 대신 DB·Redis 별도 키에 두고 세션엔 ID만 둬요. 형식을 바꿔야 한다면 JSON 직렬화를 고려해요.

> [!warning] ⚠️ 함정 2: 세션이 너무 커서 모든 요청이 느리다
> **증상**: Spring Session 도입 후 응답 시간이 수십 ms씩 늘었어요. 세션 하나가 수백 KB예요.
> **원인**: 세션에 상품 목록·검색 결과처럼 큰 객체를 넣었어요. 요청마다 저장소에서 읽고(Redis 기본 저장소는 세션 전체), 바뀌면 다시 써요.
> **해결**: 세션엔 로그인 정보와 작은 식별자만. 필요하면 `FlushMode`·`SaveMode`(`ON_SET_ATTRIBUTE` 등)로 쓰기 횟수를 조절해요. 세션 크기를 모니터링 지표로 남겨요.

> [!warning] ⚠️ 함정 3: 분산 환경에서 동시 세션 제어가 안 먹는다
> **증상**: `maximumSessions(1)`인데 서버 수만큼 동시 로그인이 돼요([[13-04_세션_관리와_RememberMe|13-04]] 문제 2).
> **원인**: 기본 `SessionRegistryImpl`은 서버 메모리에 있어 다른 서버의 세션을 몰라요.
> **해결**: 인덱스 저장소 + `SpringSessionBackedSessionRegistry`를 `sessionRegistry(…)`로 지정해요(5.2).

**베스트 프랙티스**

- **저장소 고가용성 먼저** — Redis Sentinel·클러스터, DB 이중화. 세션 저장소 장애 = 전체 로그인 장애.
- **세션은 작게, 직렬화 가능하게** — principal은 작은 불변 레코드.
- **쿠키 설정 확인** — `SESSION` 쿠키에 `Secure`, `SameSite`, 필요하면 도메인 공유(`server.servlet.session.cookie.domain`).
- **REST API는 세션보다 토큰을 먼저 검토** — 세션 공유가 필요한 건 주로 브라우저 화면이에요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Session 4.1.1 · Spring Security 7.1.1 소스**로 확인해 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — `SessionRepositoryFilter`의 바꿔치기 (펼치기)
> - `public static final int DEFAULT_ORDER = Integer.MIN_VALUE + 50;` — 시큐리티 필터(-100)보다 훨씬 앞이에요.
> - `doFilterInternal()`: `SessionRepositoryRequestWrapper wrappedRequest = new SessionRepositoryRequestWrapper(request, response)`와 응답 감싸개를 만들어 `filterChain.doFilter(wrappedRequest, wrappedResponse)` → `finally { wrappedRequest.commitSession(); }`.
> - `SessionRepositoryRequestWrapper#getSession(boolean create)`: 요청 속성에 캐시된 세션 → 쿠키(`HttpSessionIdResolver`, 기본 `CookieHttpSessionIdResolver`)로 읽은 ID로 `sessionRepository.findById()` → 없고 `create`면 `sessionRepository.createSession()` → `HttpSessionWrapper`로 감싸 돌려줌.
> - `commitSession()`: 세션이 무효화됐으면 쿠키 만료(`expireSession`), 아니면 `sessionRepository.save(session)` 후 새 세션이거나 ID가 바뀌었으면 `setSessionId()`로 쿠키를 내려요. 포워드·인클루드 직전에도 `SessionCommittingRequestDispatcher`가 커밋해요.
> - `changeSessionId()`도 감싸개가 구현해 저장소 세션의 ID를 바꿔요 — 스프링 시큐리티의 세션 고정 보호가 그대로 동작하는 이유예요.
>
> 📁 `spring-session-core/.../web/http/SessionRepositoryFilter.java`, `CookieHttpSessionIdResolver.java`, `DefaultCookieSerializer.java`(`cookieName = "SESSION"`, `useHttpOnlyCookie = true`, `sameSite = "Lax"`, `useBase64Encoding = true`)

> [!info]- 🔬 소스 코드로 확인 2 — `JdbcIndexedSessionRepository` (펼치기)
> - `DEFAULT_TABLE_NAME = "SPRING_SESSION"`, `DEFAULT_CLEANUP_CRON = "0 * * * * *"`(매분 만료 세션 삭제).
> - 속성 값은 `ConversionService`(기본: `SerializingConverter`/`DeserializingConverter` — 자바 직렬화)로 바이트가 되어 `SPRING_SESSION_ATTRIBUTES.ATTRIBUTE_BYTES`에 들어가요. `setConversionService()`로 바꿀 수 있어요.
> - 저장 시 `IndexResolver`(기본 `PrincipalNameIndexResolver`)가 세션 속성의 `SecurityContext`에서 사용자 이름을 꺼내 `PRINCIPAL_NAME` 칼럼에 넣어요. `findByIndexNameAndIndexValue()`는 `PRINCIPAL_NAME_INDEX_NAME`만 지원해요.
> - 스키마: `SPRING_SESSION(PRIMARY_ID, SESSION_ID, CREATION_TIME, LAST_ACCESS_TIME, MAX_INACTIVE_INTERVAL, EXPIRY_TIME, PRINCIPAL_NAME)` + 인덱스(`SESSION_ID` 유니크, `EXPIRY_TIME`, `PRINCIPAL_NAME`), `SPRING_SESSION_ATTRIBUTES(SESSION_PRIMARY_ID, ATTRIBUTE_NAME, ATTRIBUTE_BYTES)` + `ON DELETE CASCADE`. `PRIMARY_ID`와 `SESSION_ID`를 나눈 건 세션 ID가 바뀌어도(고정 보호) 속성 행을 옮기지 않으려는 거예요.
>
> 📁 `spring-session-jdbc/.../jdbc/JdbcIndexedSessionRepository.java`, `schema-*.sql` / `spring-session-core/.../PrincipalNameIndexResolver.java`, `FindByIndexNameSessionRepository.java`

> [!info]- 🔬 소스 코드로 확인 3 — 시큐리티 연동: `SpringSessionBackedSessionRegistry` (펼치기)
> - 생성자 `SpringSessionBackedSessionRegistry(FindByIndexNameSessionRepository<S> sessionRepository)`.
> - `getAllSessions(principal, includeExpired)` → `sessionRepository.findByPrincipalName(name(principal))`로 모든 서버의 세션을 가져와 `SessionInformation`으로 변환.
> - 반환되는 `SpringSessionBackedSessionInformation#expireNow()`는 저장소 세션에 `…SpringSessionBackedSessionInformation.EXPIRED` 속성을 저장해, 어느 서버에서든 다음 요청 때 `ConcurrentSessionFilter`가 만료를 알아봐요.
> - `registerNewSession()`·`removeSessionInformation()`은 아무것도 안 해요 — 세션의 생성·삭제는 저장소가 이미 알기 때문이에요. 그래서 `HttpSessionEventPublisher`가 필요 없어요.
>
> 📁 `spring-session-core/.../security/SpringSessionBackedSessionRegistry.java`

> [!info]- 🔬 설계 의도 — 왜 "필터로 바꿔치기"일까 (펼치기)
> - **서블릿 표준 API 보존**: `HttpSession`은 서블릿 명세의 인터페이스예요. 컨테이너별 세션 복제(톰캣 클러스터링)는 컨테이너에 묶이고 설정이 복잡해요. 요청 감싸기(데코레이터 패턴)로 같은 인터페이스를 다른 구현으로 돌려주면 컨테이너·프레임워크와 무관하게 동작해요([[01-02_스프링_속_디자인_패턴|01-02]]).
> - **저장소 추상화**: `SessionRepository` 인터페이스 하나로 Redis·JDBC·(커뮤니티) MongoDB·Hazelcast 등을 바꿔 끼워요.
> - **세션 ID 전달 방식도 추상화**: `HttpSessionIdResolver`로 쿠키 대신 헤더(`X-Auth-Token`, `HeaderHttpSessionIdResolver`)를 쓸 수도 있어요. 모바일 앱에 세션을 쓰고 싶을 때의 선택지예요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Spring Session 1.0 (2014) | `SessionRepositoryFilter`, Redis 저장소 | 컨테이너 독립 세션 공유 |
> | 1.2 · 1.3 | JDBC·Hazelcast·MongoDB 저장소, `FindByIndexNameSessionRepository`, `SpringSessionBackedSessionRegistry`(1.3) | 사용자별 조회, 시큐리티 연동 |
> | 2.0 (2017) | WebFlux `WebSession` 지원, `HttpSessionIdResolver`·쿠키 직렬화기 정리 | 리액티브 지원 |
> | 3.0 (2022) | Jakarta EE, `RedisSessionRepository`(기본, 비인덱스) vs `RedisIndexedSessionRepository` 구분, `@EnableRedisIndexedHttpSession` | 단순·빠른 기본값 |
> | 4.0 (2025-11) | Spring Framework 7·Boot 4 기반, JSpecify 널 표기 | |
> | Boot 4.0 | 세션 자동 구성이 `spring-boot-session`·`spring-boot-session-jdbc`·`spring-boot-session-data-redis` 모듈로 분리, 스타터 `spring-boot-starter-session-jdbc` 등 | 모듈형 Boot |
>
> Boot 3 이하의 `spring-session-jdbc` 직접 의존 + `spring.session.store-type` 설정은 옛 방식이에요(Boot 3에서 `store-type` 제거). Boot 4에서는 **스타터를 고르면** 그 저장소가 자동 구성돼요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 서블릿 세션은 **서버 메모리** → 서버 여러 대면 로그인이 풀림. 스티키 세션은 재시작·장애에 약함.
> - Spring Session: **맨 앞 필터**(MIN+50)가 `HttpSession`을 **저장소 세션으로 바꿔치기** — 시큐리티·컨트롤러 코드는 그대로, 쿠키는 `SESSION`.
> - 저장소: **Redis**(빠름, 사용자 조회는 인덱스 저장소) / **JDBC**(기존 DB, `PRINCIPAL_NAME` 기본 색인).
> - 세션 값은 **직렬화**됨 → 작고 안정적인 객체만, `serialVersionUID`, 필요하면 JSON.
> - 인덱스로 **모든 기기 로그아웃**, `SpringSessionBackedSessionRegistry`로 **분산 동시 세션 제어**.
> - 🔑 **한 문장 암기**: "**보관함을 중앙 창고로 — 매장 직원은 몰라도 된다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[13-04_세션_관리와_RememberMe|13-04 세션 관리·동시 세션]], [[12-05_SecurityContext|12-05 SPRING_SECURITY_CONTEXT 속성]], [[10-11_Spring_Data_Redis|10-11 Spring Data Redis]]
- 이 장을 기반으로 하는 개념: [[13-06_인가_아키텍처|13-06 인가]] → [[14-01_토큰_기반_인증과_JWT|14-01 세션 대신 토큰]] → [[15-14_리액티브_보안|15-14 WebSession]] → [[22-07_무중단_배포|22-07 무중단 배포]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 서버 두 대, 스티키 세션 없음. 각 구성에서 "A에서 로그인 → B에서 `/orders`"의 결과는?
- (A) Spring Session 없음
- (B) 두 서버 모두 같은 Redis를 쓰는 Spring Session
- (C) 서버 A만 Spring Session(Redis), 서버 B는 없음

> [!success]- 정답과 해설
> (A) **302 → 로그인** — B는 A 메모리의 세션을 몰라요.
> (B) **200** — 같은 저장소를 조회해요(5.1과 같은 구조).
> (C) **302 → 로그인** — A는 `SESSION` 쿠키를 주지만 B는 `JSESSIONID`만 알아요. 쿠키 이름부터 달라요. 롤링 배포로 Spring Session을 도입하는 중간에 이런 상태가 생기니, 도입 배포 때는 한 번 로그아웃이 생긴다고 공지해요.

**문제 2. (버그 찾기)** Redis 세션으로 바꾼 뒤 "비밀번호 변경 시 모든 기기 로그아웃" 기능이 `UnsupportedOperationException`이나 빈 결과만 내요. 설정에서 무엇이 빠졌을까요?

```java
@Bean SpringSessionBackedSessionRegistry<?> registry(FindByIndexNameSessionRepository<?> repo) { … }
// 의존성: spring-boot-starter-session-data-redis, 별도 @Enable…HttpSession 없음
```

> [!success]- 정답과 해설
> Boot 자동 구성의 기본 Redis 저장소는 **`RedisSessionRepository`(비인덱스)라** 사용자 이름으로 찾을 수 없어요. 그래서 `FindByIndexNameSessionRepository` 빈 자체가 없거나(주입 실패), 조회가 지원되지 않아요. `@EnableRedisIndexedHttpSession`으로 **인덱스 저장소**를 쓰거나(또는 쓰는 Boot 버전의 저장소 유형 설정 속성), JDBC 저장소로 바꿔요(오해 2).

**문제 3. (설계 선택)** 다음 상황에 맞는 선택은? ⓐ 스티키 세션, ⓑ Spring Session + JDBC, ⓒ Spring Session + Redis, ⓓ 세션 없이 JWT.
- (A) 사내 관리 도구, 서버 2대, 하루 사용자 50명, 이미 PostgreSQL 있음, Redis 없음
- (B) Spring Café 손님 웹, 서버 오토스케일 3~20대, 피크 초당 수천 요청
- (C) 모바일 앱 전용 API

> [!success]- 정답과 해설
> (A) **ⓑ** — 트래픽이 적고 DB가 이미 있어 새 인프라 없이 해결돼요. 배포 때 로그아웃도 피할 수 있어요.
> (B) **ⓒ** — 빠르고 TTL로 만료가 깔끔해요. 사용자별 조회가 필요하면 인덱스 저장소로.
> (C) **ⓓ** — 쿠키 세션보다 토큰이 모바일에 자연스러워요([[14-01_토큰_기반_인증과_JWT|14-01]]).
> ⓐ 스티키 세션은 서버가 고정이고 재시작이 드문 작은 시스템의 임시방편으로만 고려해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 서버를 여러 대로 늘렸을 때 세션 문제와 해결 방법은?
> 서블릿 세션은 각 서버 메모리에 있어 로드 밸런서가 요청을 다른 서버로 보내면 세션을 찾지 못해 로그인이 풀립니다. 스티키 세션은 같은 사용자를 같은 서버로 보내 임시로 해결하지만 서버 재시작·장애 때 세션이 사라지고 부하가 치우칩니다. 근본적으로는 Spring Session으로 세션을 Redis나 DB 같은 외부 저장소에 두어 모든 서버가 공유하게 하거나, 세션 대신 토큰 기반 인증을 씁니다.

> [!question]- Q. Spring Session은 어떻게 동작하나요?
> `SessionRepositoryFilter`가 스프링 시큐리티보다 앞(순서 `Integer.MIN_VALUE + 50`)에서 요청을 `SessionRepositoryRequestWrapper`로 감싸, `getSession()`이 컨테이너 세션 대신 `SessionRepository`(Redis·JDBC)의 세션을 돌려주게 합니다. 세션 ID는 기본 `SESSION` 쿠키로 주고받고, 요청이 끝날 때 변경 사항을 저장소에 커밋합니다. `HttpSession` API를 그대로 쓰므로 스프링 시큐리티와 애플리케이션 코드는 바뀌지 않습니다.
>
> ↳ **꼬리 질문**: 세션에 넣는 객체에 어떤 제약이 생기나요? → 저장소에 바이트로 저장되므로 직렬화 가능해야 하고, 클래스가 바뀌면 기존 세션을 읽지 못할 수 있어 작고 안정적인 객체만 넣고 `serialVersionUID`를 관리하거나 JSON 직렬화를 씁니다.

> [!question]- Q. 분산 환경에서 "모든 기기에서 로그아웃"과 동시 세션 제한은 어떻게 하나요?
> 사용자 이름으로 세션을 찾을 수 있는 `FindByIndexNameSessionRepository`(JDBC 저장소, Redis 인덱스 저장소)를 써서 `findByPrincipalName()`으로 세션을 찾아 삭제합니다. 동시 세션 제한은 `SpringSessionBackedSessionRegistry`를 `sessionManagement().sessionRegistry()`에 지정하면 `maximumSessions`가 모든 서버의 세션을 기준으로 동작합니다. 기본 `SessionRegistryImpl`은 서버 메모리라 분산 환경에서 쓸 수 없습니다.

---

## ✅ 셀프 체크

- [ ] 서버 여러 대에서 로그인이 풀리는 이유와 스티키 세션의 한계를 설명할 수 있다
- [ ] `SessionRepositoryFilter`가 시큐리티보다 앞에서 `HttpSession`을 바꿔치기하는 흐름을 그릴 수 있다
- [ ] Redis·JDBC 저장소를 비교해 고르고 Boot 스타터로 설정할 수 있다
- [ ] 세션 직렬화 문제를 예방하는 원칙과 JSON 직렬화 전환 시 주의점을 말할 수 있다
- [ ] 인덱스 저장소로 모든 기기 로그아웃과 분산 동시 세션 제어를 구현할 수 있다

## 📚 참고 자료

- [Spring Session Reference](https://docs.spring.io/spring-session/reference/) — `SessionRepositoryFilter`, JDBC·Redis 저장소, Spring Security 연동
- [Spring Boot Reference — Spring Session](https://docs.spring.io/spring-boot/reference/web/spring-session.html) — Redis·JDBC 스타터, `spring.session.timeout`, `@Enable*HttpSession` 시 자동 구성 후퇴 — `v4.1.1` 태그 문서 원문으로 확인 2026-11-11
- 소스 대조: `spring-session-core` 4.1.1 — `SessionRepositoryFilter`(`DEFAULT_ORDER`, `SessionRepositoryRequestWrapper`, `commitSession`), `DefaultCookieSerializer`, `FindByIndexNameSessionRepository`, `PrincipalNameIndexResolver`, `SpringSessionBackedSessionRegistry` / `spring-session-jdbc` 4.1.1 — `JdbcIndexedSessionRepository`, `schema-h2.sql` / `spring-security-core` 7.1.1 — `jackson.SecurityJacksonModules`(`@since 7.0`) / `spring-boot-session` 4.1.1 — `SessionProperties`
- 실행 확인: 내장 톰캣 2대 + 공용 H2 JDBC 세션 저장소 `Ch1305Test` (Boot 4.1.1 · Spring Session 4.1.1 · Security 7.1.1). Redis 예제(5.2·5.3)는 이 환경에 Redis가 없어 실행하지 않았어요.

---

⬅️ 이전: [[13-04_세션_관리와_RememberMe|13-04 세션 관리와 Remember-Me]] · 🗺 [[13-00_시큐리티_인증과_인가_개요|파트 지도]] · ➡️ 다음: [[13-06_인가_아키텍처|13-06 인가 아키텍처]]
