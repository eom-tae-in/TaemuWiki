---
id: "12-05"
title: "SecurityContext와 SecurityContextHolder"
part: "12 Spring Security ① 아키텍처"
track: "시큐리티"
type: chapter
level: 실무
status: 완료
animation: 계획
star: true
verified: 2026-11-05
versions: "Spring Security 7.1 · Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/security]
---

# 12-05. SecurityContext와 SecurityContextHolder

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 로그인한 사용자 정보는 어디에 보관되고, 어떻게 꺼낼까?
>
> 이 장을 마치면,
> - `SecurityContextHolder` → `SecurityContext` → `Authentication`의 **세 겹 구조**와 `Authentication`의 다섯 가지 정보를 **설명할 수 있어요**
> - 보관 전략(`ThreadLocal`·`InheritableThreadLocal`·`Global`) 중 서버에 맞는 것을 **고를 수 있어요**
> - 요청 사이에 로그인이 유지되는 원리(`SecurityContextRepository`)와 **6.0부터의 명시적 저장**을 **설명하고 코드로 쓸 수 있어요**
> - 컨트롤러에서 `@AuthenticationPrincipal`로 사용자를 **꺼낼 수 있어요**
> - `@Async`·스레드 풀에서 사용자 정보가 사라지는 문제를 **찾아 고칠 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[01-07_동시성_기초와_ThreadLocal|01-07 ThreadLocal]], [[12-04_보안_필터_체인_해부|12-04 필터 체인 해부]] · 📌 기준 Spring Security 7.1 · Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: 로그인한 사용자(`Authentication`)는 `SecurityContext`에 담겨 **요청을 처리하는 스레드의 `ThreadLocal`**(`SecurityContextHolder`)에 놓여요. 요청이 시작되면 `SecurityContextHolderFilter`가 **세션에서 꺼내 올려 두고**, 요청이 끝나면 **깨끗이 비워요**. 세션에 **넣는 일**은 6.0부터 로그인 코드가 **명시적으로** 해야 해요.

🗺 **지금 어디쯤?** `시큐리티` › `12 Spring Security ① 아키텍처` › **SecurityContext** — 앞 장에서 보안 필터들의 순서를 봤어요. 그 필터들이 **결과를 주고받는 공용 보관함**이 이 장의 주제예요. 다음 장에서는 이 모든 필터를 설정하는 **`HttpSecurity` DSL**을 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **`Authentication`** | "누가, 어떤 권한으로" 인증됐는지 담은 객체. 로그인 **결과**이자 로그인 **요청**의 모양이기도 해요 |
| **`SecurityContext`** | `Authentication` 하나를 담는 **봉투**. 나중에 다른 정보를 더 담을 수 있게 한 겹 감쌌어요 |
| **`SecurityContextHolder`** | 현재 스레드의 `SecurityContext`를 넣고 꺼내는 **보관함**. 어디서든 `SecurityContextHolder.getContext()`로 접근해요 |
| **`ThreadLocal`** | 스레드마다 **따로** 값을 가지는 자바 변수. 같은 코드라도 스레드가 다르면 다른 값을 봐요 ([[01-07_동시성_기초와_ThreadLocal\|01-07]]) |
| **principal** | 인증된 주체. 보통 `UserDetails` 객체(아이디·권한…)나 사용자 이름 |
| **credentials** | 자격 증명(비밀번호 등). 인증이 끝나면 보통 **지워요** |
| **authorities** | 권한 목록 (`ROLE_BARISTA`, `menu:write` …) |
| **`SecurityContextRepository`** | 요청과 요청 **사이에** `SecurityContext`를 보관하는 저장소. 기본은 HTTP 세션 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 초창기 코드는 로그인한 회원을 **파라미터로 끌고 다녔어요**.

```java
@PostMapping("/orders")
public Order order(HttpSession session, @RequestBody OrderRequest req) {
    Member member = (Member) session.getAttribute("loginMember");           // ① 세션에서 꺼내
    return orderService.order(member, req);                                   // ② 넘기고
}

public Order order(Member member, OrderRequest req) {
    couponService.use(member, req.couponId());                                // ③ 또 넘기고
    pointService.earn(member, req.price());                                   // ④ 또 넘기고
    auditLogger.log(member, "ORDER");                                         // ⑤ 감사 로그에도…
    …
}
```

문제가 생겼어요.

1. **모든 메서드 시그니처에 `member`가 번진다** — 감사 로그처럼 깊숙한 곳에서 "누가 했지?"가 필요하면 그 경로의 메서드를 **전부** 고쳐야 해요.
2. **웹 계층에 묶인다** — `HttpSession`은 웹 요청에만 있어요. 같은 서비스를 배치나 메시지 리스너에서 부르면 `member`를 어디서 구하죠?
3. **보안 필터끼리도 공유가 필요하다** — 인증 필터가 알아낸 "누구"를 인가 필터가, 그리고 컨트롤러가 알아야 해요. 필터끼리는 파라미터로 주고받을 방법이 없어요.

**해결 아이디어**: 요청 하나는 보통 **스레드 하나**가 처음부터 끝까지 처리해요. 그렇다면 "지금 이 스레드의 사용자"를 **스레드에 붙여 두면**, 같은 스레드 안의 어떤 코드든 파라미터 없이 꺼낼 수 있어요. 그게 `SecurityContextHolder`예요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 손님이 매장에 들어오면 보안 검색대 첫 단계에서 **목걸이 홀더**를 걸어 줘요(`SecurityContextHolder`). 홀더 안에는 **출입증 카드**(`SecurityContext`)가 꽂혀 있고, 카드에는 이름·직급·출입 등급(`Authentication`)이 적혀 있어요.
>
> - 매장 안 어느 직원이든 손님 목을 보면 **누군지 바로 알아요**. 손님이 "저 태인이에요"라고 매번 말할 필요가 없어요(파라미터 없이 `getContext()`).
> - 지난번 방문 때 받은 카드는 **보관함**(`SecurityContextRepository` — 세션)에 맡겨 둬요. 다시 오면 첫 단계에서 보관함에서 꺼내 홀더에 꽂아 줘요.
> - 손님이 나갈 때는 홀더를 **반드시 회수**해요. 다음 손님이 같은 홀더를 받으면 남의 카드를 걸고 다니게 되니까요.
>
> **비유와 실제가 다른 점**: 실제 "목"은 **스레드**예요. 손님(요청)이 다른 직원(다른 스레드)에게 일을 넘기면, 그 직원 목에는 **홀더가 없어요**. `@Async`나 스레드 풀에 일을 맡기면 사용자 정보가 사라지는 이유예요(4.6). 그리고 6.0부터는 매장이 카드를 보관함에 **자동으로 넣어 주지 않아요**. 카드를 새로 발급한 창구(로그인 처리)가 **직접 맡겨야** 해요(4.4).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 세 겹 구조와 `Authentication`의 다섯 정보

```mermaid
flowchart LR
    H["SecurityContextHolder<br>(스레드별 보관함)"] --> C["SecurityContext<br>(봉투)"]
    C --> A["Authentication"]
    A --> P["principal<br>누구? (UserDetails)"]
    A --> CR["credentials<br>비밀번호 (인증 후 지움)"]
    A --> AU["authorities<br>권한 목록"]
    A --> D["details<br>IP·세션 ID 등 부가 정보"]
    A --> AT["authenticated<br>인증 완료 여부"]
```

| 정보 | 메서드 | Spring Café 예 |
|---|---|---|
| **principal** | `getPrincipal()` | `UserDetails`(아이디 `taein`) — 폼 로그인. JWT면 `Jwt` 객체 |
| **credentials** | `getCredentials()` | 로그인 직전엔 `"coffee1234"`, 인증 후엔 `null`(지움) |
| **authorities** | `getAuthorities()` | `[ROLE_BARISTA]` |
| **details** | `getDetails()` | `WebAuthenticationDetails`(접속 IP, 세션 ID) |
| **authenticated** | `isAuthenticated()` | 인증 전 요청 객체는 `false`, 인증 결과는 `true` |
| (편의) **name** | `getName()` | `"taein"` — principal에서 이름을 꺼낸 것 |

`Authentication`은 **두 얼굴**이 있어요. 로그인 **전**에는 "이 아이디·비밀번호로 인증해 주세요"라는 **요청서**(`unauthenticated`), 로그인 **후**에는 "이 사람은 인증됐고 권한은 이것"이라는 **결과**(`authenticated`)예요. 같은 `UsernamePasswordAuthenticationToken` 클래스가 두 역할을 다 해요. 이 흐름은 [[13-01_인증_아키텍처|13-01]]에서 자세히 봐요.

### 4.2 보관 전략 — 어떤 "목"에 걸까

`SecurityContextHolder`는 실제 보관을 **전략(`SecurityContextHolderStrategy`)**에게 맡겨요.

| 전략 | 보관 방식 | 쓰는 곳 |
|---|---|---|
| **`MODE_THREADLOCAL`** (기본) | 스레드마다 따로 | **서버 애플리케이션** — 요청 하나 = 스레드 하나 |
| `MODE_INHERITABLETHREADLOCAL` | 부모 스레드가 `new Thread()`로 **만든** 자식에게 복사 | 직접 스레드를 만드는 단순한 프로그램. **스레드 풀에는 부적합** |
| `MODE_GLOBAL` | JVM 전체에 **하나** | 데스크톱 앱(사용자가 한 명). **서버에선 절대 금지** |

바꾸는 법은 시스템 속성 `-Dspring.security.strategy=MODE_INHERITABLETHREADLOCAL`이나 `SecurityContextHolder.setStrategyName(...)`이에요. 하지만 서버라면 **기본값 그대로** 두고, 다른 스레드로 넘길 때는 4.6의 명시적 전파를 쓰는 게 정석이에요.

> [!info]- 💡 잠깐, `InheritableThreadLocal`이 스레드 풀에서 위험한 이유는?
> `InheritableThreadLocal`은 자식 스레드가 **만들어지는 순간**에 부모 값을 복사해요. 스레드 풀의 스레드는 처음 한 번 만들어진 뒤 **재사용**돼요. 그래서 첫 작업을 맡긴 사용자(예: 태인)의 정보가 그 스레드에 **영원히 남고**, 나중에 다른 사용자(민지)의 작업을 할 때도 태인으로 보일 수 있어요. 보안 정보에서 이건 **권한 상승 사고**예요. 자세히: [[01-07_동시성_기초와_ThreadLocal|01-07]]

### 4.3 요청 하나의 생애 — 꺼내고, 쓰고, 비운다

> [!todo] 🎬 애니메이션 계획 — `12-05-context-lifecycle.svg`
> 요청 시작 시 세션에서 `SecurityContext`를 꺼내 `ThreadLocal`에 넣고, 응답 후 깨끗이 비우는 장면. 아직 제작 전이라 아래 시퀀스 다이어그램과 단계 설명으로 대신해요.

```mermaid
sequenceDiagram
    autonumber
    participant T as 톰캣 스레드 (exec-7)
    participant F as SecurityContextHolderFilter
    participant R as SecurityContextRepository<br>(세션)
    participant H as SecurityContextHolder<br>(ThreadLocal)
    participant X as 뒤 필터들 · 컨트롤러
    T->>F: GET /orders (Cookie: JSESSIONID=ABC)
    F->>R: loadDeferredContext(request)
    R-->>F: Supplier (아직 세션 안 읽음)
    F->>H: setDeferredContext(supplier)
    F->>X: chain.doFilter()
    X->>H: getContext() — 이때 처음 세션을 읽음
    H-->>X: SecurityContext(태인, ROLE_BARISTA)
    X-->>F: 응답
    F->>H: clearContext() (finally)
    Note over T,H: exec-7은 깨끗한 상태로 다음 요청을 받음
```

1. **불러오기 예약** — `SecurityContextHolderFilter`가 저장소에게 "이 요청의 컨텍스트를 **나중에** 불러올 수 있는 `Supplier`"를 받아요. 세션을 **아직 읽지 않아요**.
2. **보관함에 올리기** — 그 `Supplier`를 현재 스레드의 보관함에 올려요(`setDeferredContext`).
3. **실제로 필요할 때 읽기** — 뒤의 필터나 컨트롤러가 `getContext()`를 처음 부를 때 세션을 읽어요. 공개 페이지처럼 아무도 묻지 않으면 **세션을 읽지도, 만들지도 않아요**(6.0의 성능 개선).
4. **반드시 비우기** — 응답이 끝나면 `finally`에서 `clearContext()`. `FilterChainProxy`도 한 번 더 비워요([[12-03_Spring_Security_전체_구조|12-03]]). 톰캣 스레드는 풀에서 재사용되니, 비우지 않으면 **다음 요청이 남의 로그인으로 처리**돼요.

### 4.4 저장은 명시적으로 — 6.0의 가장 큰 변화

기본 저장소는 **두 저장소를 묶은 것**이에요(`DelegatingSecurityContextRepository`).

| 저장소 | 보관 위치 | 수명 |
|---|---|---|
| `RequestAttributeSecurityContextRepository` | 요청 속성 | **이번 요청** 동안 (포워드·에러 디스패치에서도 유지) |
| `HttpSessionSecurityContextRepository` | HTTP 세션, 키 `SPRING_SECURITY_CONTEXT` | **다음 요청**들까지 (로그인 유지) |

5.x까지는 `SecurityContextPersistenceFilter`가 **응답할 때 자동으로** 홀더의 내용을 세션에 저장했어요. 편했지만 문제가 있었어요. 모든 응답에서 "컨텍스트가 바뀌었나"를 따지려고 요청·응답을 감싸야 했고, 리다이렉트처럼 응답이 **먼저 커밋**되면 세션을 만들 수 없었어요. 그래서 6.0부터는:

- `SecurityContextHolderFilter`는 **불러오기만** 해요. 응답 때 저장하지 않아요.
- **로그인을 처리한 쪽**(폼 로그인 필터, OAuth2 로그인 필터 …)이 성공 순간에 `securityContextRepository.saveContext(...)`를 **직접** 불러요.
- 그러니 **직접 만든 로그인 API**도 직접 저장해야 해요. 안 하면 "로그인 성공" 응답은 오는데 **다음 요청에서 다시 익명**이에요(5.2에서 재현).

### 4.5 꺼내 쓰기 — 다섯 가지 방법

| 방법 | 코드 | 쓰는 곳 |
|---|---|---|
| **`@AuthenticationPrincipal`** ⭐ | `me(@AuthenticationPrincipal UserDetails user)` | 컨트롤러 — principal을 바로 받음. 익명이면 `null` |
| `@CurrentSecurityContext` | `me(@CurrentSecurityContext SecurityContext ctx)` | 컨트롤러 — 컨텍스트 통째로, SpEL로 일부만도 가능 |
| `Authentication` / `Principal` 파라미터 | `me(Authentication auth)` | 컨트롤러 — 스프링 MVC가 넣어 줌 |
| **`SecurityContextHolder`** | `SecurityContextHolder.getContext().getAuthentication()` | 서비스·감사 로직 등 **컨트롤러 밖** |
| 서블릿 API | `request.getUserPrincipal()`, `request.isUserInRole("ADMIN")` | 레거시 코드 (`SecurityContextHolderAwareRequestFilter`가 연결) |

컨트롤러에서는 `@AuthenticationPrincipal`이 가장 깔끔해요. 테스트할 때도 파라미터만 넣으면 돼요. 서비스 깊숙한 곳에서는 `SecurityContextHolder`를 쓰되, 직접 부르기보다 **작은 도우미 빈**(예: `CurrentMember`)으로 감싸면 테스트에서 바꿔 끼우기 쉬워요(5.3).

### 4.6 다른 스레드로 넘길 때 — 자동으로는 안 따라간다

`ThreadLocal`은 스레드를 **넘지 않아요**. 일을 다른 스레드에 맡기면 그 스레드의 보관함은 비어 있어요.

| 상황 | 기본 동작 | 해결 |
|---|---|---|
| `new Thread(...)` | 비어 있음 | `DelegatingSecurityContextRunnable`로 감싸기 |
| `ExecutorService`(스레드 풀) | 비어 있음 | `DelegatingSecurityContextExecutorService`로 감싸기 |
| **`@Async`** (Boot 자동 구성 실행기) | 비어 있음 | Boot 4: `spring.task.execution.propagate-context=true` + `io.micrometer:context-propagation` 의존성. 또는 실행기를 `DelegatingSecurityContextAsyncTaskExecutor`로 |
| MVC 비동기 (`Callable` 반환) | **자동 전달** | `WebAsyncManagerIntegrationFilter`가 처리 ([[12-04_보안_필터_체인_해부\|12-04]]) |
| 가상 스레드 실행기 | 비어 있음 (가상 스레드도 `ThreadLocal`은 따로) | 위와 같은 감싸기·전파 |
| WebFlux | `ThreadLocal`을 안 씀 | `ReactiveSecurityContextHolder` (Reactor Context) ([[15-14_리액티브_보안\|15-14]]) |

`Delegating…` 감싸개는 **일을 맡기는 순간**의 컨텍스트를 붙잡아 두었다가, 작업 스레드에서 실행 직전에 올리고 끝나면 **원래 상태로 되돌려요**. 스레드 풀이 재사용돼도 남의 정보가 남지 않아요.

### 4.7 7.0의 `Authentication.Builder` — 고치지 말고 새로 만들기

7.0에서 `Authentication#toBuilder()`가 생겼어요. 기존 인증 정보를 바탕으로 **권한·details·principal을 바꾼 새 객체**를 만들어요.

```java
Authentication upgraded = current.toBuilder()
        .authorities(list -> list.add(new SimpleGrantedAuthority("ROLE_MANAGER")))
        .build();
```

왜 생겼을까요? 7.0의 **다중 인증(MFA)** 때문이에요. 비밀번호로 1차 인증된 사용자가 OTP로 2차 인증을 하면, 2차 결과에 **1차 때 얻은 권한(요소 표시)을 합친** 새 `Authentication`을 만들어야 해요. 스프링 시큐리티의 인증 필터들(`AbstractAuthenticationProcessingFilter`, `BasicAuthenticationFilter`, `AuthenticationFilter`…)이 내부에서 바로 이 `toBuilder()`로 권한을 합쳐요(8장 🔬 3). MFA 자체는 [[13-10_다중_인증_MFA|13-10]]에서 다뤄요.

---

## 5. 🟡 코드로 보기

### 5.1 최소 예제 — 스레드를 넘으면 사라진다

```java
class HolderDemo {
    static String who() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a == null ? "null" : a.getName();
    }

    public static void main(String[] args) throws Exception {
        SecurityContext ctx = SecurityContextHolder.createEmptyContext();                       // ①
        ctx.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "taein", null, AuthorityUtils.createAuthorityList("ROLE_BARISTA")));
        SecurityContextHolder.setContext(ctx);
        System.out.println("[" + Thread.currentThread().getName() + "] " + who());

        Thread t = new Thread(() -> System.out.println("[new Thread] " + who()));          // ②
        t.start(); t.join();

        ExecutorService plain = Executors.newFixedThreadPool(1);
        plain.submit(() -> System.out.println("[pool] " + who())).get();                  // ③

        ExecutorService delegating = new DelegatingSecurityContextExecutorService(plain);  // ④
        delegating.submit(() -> System.out.println("[delegating pool] " + who())).get();
        plain.submit(() -> System.out.println("[pool 다시] " + who())).get();               // ⑤

        Authentication upgraded = SecurityContextHolder.getContext().getAuthentication()
                .toBuilder()                                                                 // ⑥
                .authorities(list -> list.addAll(AuthorityUtils.createAuthorityList("ROLE_MANAGER")))
                .build();
        System.out.println("toBuilder → " + upgraded.getClass().getSimpleName() + " " + upgraded.getAuthorities());

        SecurityContextHolder.clearContext();                                                // ⑦
        System.out.println("clear 후 " + who());
        plain.shutdown();
    }
}
// 출력 (spring-security-core 7.1.1, JDK 21에서 실행):
// [main] taein
// [new Thread] null
// [pool] null
// [delegating pool] taein
// [pool 다시] null
// toBuilder → UsernamePasswordAuthenticationToken [ROLE_BARISTA, ROLE_MANAGER]
// clear 후 null
```

① `createEmptyContext()`로 **새 봉투**를 만들어 넣어요. `getContext().setAuthentication()`으로 기존 봉투를 고치면, 여러 스레드가 같은 봉투를 공유하는 경우 경쟁 조건이 생길 수 있어 레퍼런스도 새로 만들기를 권해요.
② ③ 새 스레드와 스레드 풀은 **`null`**. 기본 전략이 `ThreadLocal`이니까요.
④ 감싼 실행기는 맡기는 순간의 컨텍스트를 들고 가서 **`taein`**이 보여요.
⑤ 같은 풀 스레드에 감싸지 않고 다시 맡기면 다시 `null`. 감싸개가 작업 뒤 **원래대로 되돌렸다**는 증거예요. 남의 정보가 남지 않아요.
⑥ `toBuilder()`는 **원래 타입을 유지**(`UsernamePasswordAuthenticationToken`)하면서 권한을 더한 새 객체를 만들어요. 원래 객체는 그대로예요.
⑦ 서버에서는 필터가 해 주는 일이지만, 배치·테스트에서 직접 넣었다면 직접 비워야 해요.

### 5.2 ☕ Spring Café — 직접 만든 로그인 API는 저장까지

모바일 웹용 JSON 로그인 API를 직접 만들었어요. 저장을 **빠뜨린 버전**과 **한 버전**을 나란히 실행해 봤어요.

```java
@RestController
public class LoginApi {
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository repository = new HttpSessionSecurityContextRepository(); // ①

    public LoginApi(AuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    @PostMapping("/api/login/no-save")                                    // ❌ 저장 안 함
    String noSave(@RequestParam String username, @RequestParam String password) {
        Authentication auth = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(username, password));   // ②
        SecurityContext ctx = SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(auth);
        SecurityContextHolder.setContext(ctx);                            // 이번 요청에서만 유효
        return "로그인 성공(?): " + auth.getName();
    }

    @PostMapping("/api/login/save")                                       // ✅ 저장함
    String save(@RequestParam String username, @RequestParam String password,
                HttpServletRequest req, HttpServletResponse res) {
        Authentication auth = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(username, password));
        SecurityContext ctx = SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(auth);
        SecurityContextHolder.setContext(ctx);
        repository.saveContext(ctx, req, res);                            // ③
        return "로그인 성공: " + auth.getName();
    }

    @GetMapping("/api/me")
    String me(@AuthenticationPrincipal UserDetails user) {               // ④
        return "나는 " + user.getUsername() + " " + user.getAuthorities();
    }
}
// 각 로그인 뒤 같은 세션으로 GET /api/me (Boot 4.1.1 · Security 7.1.1, MockMvc):
// 저장 안 함 → GET /api/me = 403   세션 속성=[SPRING_SECURITY_SAVED_REQUEST]
// 저장함    → GET /api/me = 200 "나는 taein [ROLE_BARISTA]"   세션 속성=[SPRING_SECURITY_CONTEXT]
```

① 저장소를 직접 만들었어요. 실무에서는 체인과 **같은 저장소**를 써야 하니, `http.securityContext(c -> c.securityContextRepository(repo))`로 체인에 넣은 것과 같은 객체를 빈으로 공유해요.
② `unauthenticated(...)`는 "인증해 주세요" 요청서, `authenticate()`의 결과는 인증 완료된 객체예요. 비밀번호가 틀리면 `BadCredentialsException`이 나요.
③ 이 한 줄이 4.4의 **명시적 저장**이에요. 세션에 `SPRING_SECURITY_CONTEXT` 키로 들어가요. 빠뜨린 쪽은 다음 요청에서 익명이라 거부됐어요. (이 체인엔 폼 로그인·Basic이 없어 기본 진입점이 401 대신 **403**을 보냈어요. [[12-07_보안_예외_처리|12-07]]) 거부된 요청은 "로그인 후 돌아갈 곳"으로 `SPRING_SECURITY_SAVED_REQUEST`에 저장됐고요.
④ `@AuthenticationPrincipal`이 principal(`UserDetails`)을 바로 넣어 줬어요.

> 세션 고정 방어(로그인 시 세션 ID 교체)까지 하려면 직접 만든 로그인에서도 `SessionAuthenticationStrategy`를 불러야 해요. 이런 세부까지 맞추기 어렵다면 직접 만들지 말고 `formLogin()`이나 [[13-03_폼_로그인과_로그아웃|13-03]]의 확장 포인트를 쓰는 게 안전해요.

### 5.3 ☕ Spring Café — 서비스에서 "지금 회원" 꺼내기와 `@Async` 전파

```java
@Component
public class CurrentMember {                                              // ① 작은 도우미
    public Optional<String> username() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth instanceof AnonymousAuthenticationToken) return Optional.empty();
        return Optional.of(auth.getName());
    }
}

@Service
public class ReceiptService {
    @Async
    public CompletableFuture<String> print() {                            // ② 다른 스레드
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return CompletableFuture.completedFuture(
                "[" + Thread.currentThread().getName() + "] " + (a == null ? "null" : a.getName()));
    }
}
```

```properties
# application.properties  — ③ Boot 4가 자동 구성한 실행기에 컨텍스트 전파 장식을 건다
spring.task.execution.propagate-context=true
```

```kotlin
// build.gradle.kts — ④ 전파 라이브러리
implementation("io.micrometer:context-propagation")
```

```
// 같은 호출, 설정만 달리 했을 때 (Boot 4.1.1, @EnableAsync):
// propagate-context 없음   → [task-1] null
// propagate-context=true  → [task-1] taein
```

① 서비스가 `SecurityContextHolder`를 직접 부르는 대신 도우미를 주입받으면, 테스트에서 `CurrentMember`만 가짜로 바꾸면 돼요. 익명 사용자(`AnonymousAuthenticationToken`)도 "로그인 안 함"으로 걸러요.
② `@Async` 메서드는 `task-1` 같은 실행기 스레드에서 돌아요. 기본으로는 `null`이에요.
③ ④ Boot 4의 `spring.task.execution.propagate-context=true`는 자동 구성 실행기에 프레임워크의 `ContextPropagatingTaskDecorator`를 걸어요. 이 장식은 Micrometer **Context Propagation** 라이브러리에 등록된 `ThreadLocal`들을 옮겨 주는데, 스프링 시큐리티 6.5+가 `SecurityContextHolderThreadLocalAccessor`를 거기에 등록해 둬서 `SecurityContext`도 함께 따라가요. 라이브러리가 없으면 속성을 켜도 옮길 수단이 없어요.

> [!example] 🧪 직접 해보기
> 1. 5.1을 실행한 뒤 `SecurityContextHolder.setStrategyName(SecurityContextHolder.MODE_INHERITABLETHREADLOCAL)`을 맨 앞에 넣어 보세요. `[new Thread]`는 `taein`이 되지만, 풀을 **컨텍스트 설정 전에** 만들어 두고 한 번 실행시켜 스레드를 만든 뒤라면 `[pool]`은 여전히 `null`이에요. 반대로 설정 **후** 처음 만들어진 풀 스레드는 `taein`을 **영원히** 들고 있어요 — 4.2의 위험이에요.
> 2. 5.2의 `/api/login/save` 뒤에 세션 쿠키를 지우고 `/api/me`를 다시 불러 보세요. 로그인이 유지되는 근거가 **세션**이라는 걸 확인할 수 있어요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`SecurityContextHolder`에 넣으면 로그인이 유지된다"
> **왜 그렇게 생각하기 쉬울까?** 5.x 시절 블로그 코드는 `SecurityContextHolder.getContext().setAuthentication(auth)` 한 줄로 로그인이 유지됐어요. 그때는 `SecurityContextPersistenceFilter`가 응답할 때 **자동 저장**했거든요.
> ✅ **사실**: 6.0부터는 `SecurityContextHolderFilter`가 **불러오기만** 하고 저장하지 않아요. 홀더에 넣은 값은 **이번 요청**에서만 살아 있고, 다음 요청엔 사라져요. 로그인을 직접 구현했다면 `SecurityContextRepository#saveContext()`를 불러야 해요(5.2에서 403 vs 200으로 재현).

> [!failure] ❌ 오해 2: "`SecurityContextHolder`는 static이니 전역 변수다"
> **왜 그렇게 생각하기 쉬울까?** `SecurityContextHolder.getContext()`처럼 **정적 메서드**로 어디서나 부르니 전역 공유처럼 보여요.
> ✅ **사실**: 정적 메서드는 **입구**일 뿐이고, 기본 전략 `ThreadLocalSecurityContextHolderStrategy`는 값을 **스레드마다 따로** 들고 있어요. 동시에 들어온 태인과 민지의 요청은 각자 자기 스레드에서 자기 정보를 봐요. 진짜 전역(`MODE_GLOBAL`)은 서버에서 쓰면 안 되는 별도 모드예요.

> [!failure] ❌ 오해 3: "`@Async`를 쓰면 로그인 정보도 같이 넘어간다"
> **왜 그렇게 생각하기 쉬울까?** 같은 스프링 앱, 같은 요청에서 부른 메서드니 같은 맥락일 것 같아요.
> ✅ **사실**: `@Async`는 **다른 스레드**에서 실행돼요. `ThreadLocal`은 따라가지 않아 기본은 `null`이에요(5.3에서 재현). 실행기를 `DelegatingSecurityContext…`로 감싸거나, Boot 4의 `propagate-context` + context-propagation 라이브러리를 써야 해요. (MVC가 `Callable`을 처리하는 비동기 요청만은 `WebAsyncManagerIntegrationFilter`가 자동으로 넘겨 줘요.)

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 배치·테스트에서 넣고 안 비운다
> **증상**: 통합 테스트를 한꺼번에 돌리면 어떤 테스트는 "관리자 권한이 없어야 하는데" 통과해요. 단독으로 돌리면 실패하고요.
> **원인**: 앞 테스트가 `SecurityContextHolder.setContext(관리자)`를 하고 비우지 않았어요. JUnit은 같은 스레드에서 다음 테스트를 돌리니 **관리자 정보가 남아요**. 스케줄러·배치 스레드에서도 같은 일이 생겨요.
> **해결**: 직접 넣었다면 `try { … } finally { SecurityContextHolder.clearContext(); }`. 테스트는 `@WithMockUser`처럼 테스트 프레임워크가 넣고 비워 주는 방식을 써요([[13-12_시큐리티_테스트|13-12]]).

> [!warning] ⚠️ 함정 2: 세션에 넣은 `Authentication`이 너무 무겁거나 직렬화가 안 된다
> **증상**: Redis 세션([[13-05_Spring_Session|13-05]])으로 바꿨더니 `SerializationException`이 나거나, 세션 하나가 수백 KB가 돼요.
> **원인**: principal에 JPA 엔티티(`Member`)를 통째로 넣었어요. 연관된 주문·쿠폰까지 딸려 직렬화되거나, 직렬화할 수 없는 프록시가 섞였어요.
> **해결**: principal은 **작고 불변**하게 — 아이디·이름·권한 정도만 담은 `UserDetails` 구현(또는 `record`). 최신 데이터가 필요하면 아이디로 DB에서 다시 조회해요.

> [!warning] ⚠️ 함정 3: 권한을 바꿨는데 반영이 안 된다
> **증상**: 관리자가 태인에게 `ROLE_MANAGER`를 줬는데, 태인은 다시 로그인할 때까지 매니저 메뉴를 못 써요.
> **원인**: 권한은 **로그인 시점에** `Authentication`에 담겨 세션에 저장돼요. DB가 바뀌어도 세션 속 객체는 그대로예요.
> **해결**: 즉시 반영이 필요하면 ⓐ 해당 사용자 세션을 만료시켜 재로그인 유도(`SessionRegistry`, [[13-04_세션_관리와_RememberMe|13-04]]), ⓑ 본인 요청이라면 `toBuilder()`로 새 `Authentication`을 만들어 **저장소에 다시 저장**해요.

**베스트 프랙티스**

- **컨트롤러는 `@AuthenticationPrincipal`**, 서비스는 **도우미 빈**으로 — 정적 호출을 코드 곳곳에 흩뿌리지 않아요.
- **새 컨텍스트는 `createEmptyContext()`로** — 기존 봉투를 고치지 않아요.
- **스레드를 넘길 땐 항상 감싸거나 전파** — `Delegating…` 감싸개나 Boot의 `propagate-context`.
- **정적 홀더 대신 `SecurityContextHolderStrategy` 빈을 주입**하는 것도 방법이에요(5.8+). 시큐리티 설정이 이 빈을 찾아 쓰고, 테스트에서 바꿔 끼우기 쉬워요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Security 7.1.1 · Boot 4.1.1 소스**로 확인해 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — `SecurityContextHolder`의 전략 초기화 (펼치기)
> ```java
> public static final String MODE_THREADLOCAL = "MODE_THREADLOCAL";
> public static final String MODE_INHERITABLETHREADLOCAL = "MODE_INHERITABLETHREADLOCAL";
> public static final String MODE_GLOBAL = "MODE_GLOBAL";
> private static final String MODE_PRE_INITIALIZED = "MODE_PRE_INITIALIZED";
> public static final String SYSTEM_PROPERTY = "spring.security.strategy";
> private static String strategyName = System.getProperty(SYSTEM_PROPERTY);
>
> private static void initializeStrategy() {
>     if (MODE_PRE_INITIALIZED.equals(strategyName)) { /* setContextHolderStrategy()로 미리 넣은 전략 사용 */ return; }
>     if (!StringUtils.hasText(strategyName)) strategyName = MODE_THREADLOCAL;     // 기본값
>     if (strategyName.equals(MODE_THREADLOCAL)) { strategy = new ThreadLocalSecurityContextHolderStrategy(); return; }
>     if (strategyName.equals(MODE_INHERITABLETHREADLOCAL)) { strategy = new InheritableThreadLocalSecurityContextHolderStrategy(); return; }
>     if (strategyName.equals(MODE_GLOBAL)) { strategy = new GlobalSecurityContextHolderStrategy(); return; }
>     // 그 외: 클래스 이름으로 보고 리플렉션으로 생성
> }
> ```
> - `ThreadLocalSecurityContextHolderStrategy`는 `ThreadLocal<Supplier<SecurityContext>>`를 들고 있어요. **`Supplier`**를 담는 게 핵심이에요 — `setDeferredContext()`가 세션 읽기를 실제 `getContext()` 시점까지 미룰 수 있는 이유예요(4.3).
> - `SecurityContextHolderStrategy`의 `getDeferredContext()`·`setDeferredContext()`는 `@since 5.8`이에요.
>
> 📁 `spring-security-core/.../core/context/SecurityContextHolder.java`, `ThreadLocalSecurityContextHolderStrategy.java`, `SecurityContextHolderStrategy.java`

> [!info]- 🔬 소스 코드로 확인 2 — `SecurityContextHolderFilter`와 기본 저장소 (펼치기)
> ```java
> private void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain) {
>     if (request.getAttribute(FILTER_APPLIED) != null) { chain.doFilter(request, response); return; }
>     request.setAttribute(FILTER_APPLIED, Boolean.TRUE);
>     Supplier<SecurityContext> deferredContext = this.securityContextRepository.loadDeferredContext(request);
>     try {
>         this.securityContextHolderStrategy.setDeferredContext(deferredContext);
>         chain.doFilter(request, response);
>     } finally {
>         this.securityContextHolderStrategy.clearContext();      // 저장은 하지 않는다
>         request.removeAttribute(FILTER_APPLIED);
>     }
> }
> ```
> - 기본 저장소: `SecurityContextConfigurer`가 `new DelegatingSecurityContextRepository(new RequestAttributeSecurityContextRepository(), new HttpSessionSecurityContextRepository())`를 만들어요.
> - `HttpSessionSecurityContextRepository#saveContext()` → (응답 감싸개가 없으면) `saveContextInHttpSession()` → 컨텍스트가 비었으면 세션에서 제거, 아니면 `request.getSession(allowSessionCreation)` 후 `SPRING_SECURITY_CONTEXT` 키로 저장(`"Stored %s to HttpSession [%s]"` DEBUG 로그).
> - 폼 로그인 성공: `AbstractAuthenticationProcessingFilter#successfulAuthentication()`이 새 컨텍스트를 만들어 홀더에 넣고 `this.securityContextRepository.saveContext(context, request, response)`를 불러요. 이 필터의 기본 저장소 필드는 `RequestAttributeSecurityContextRepository`지만, `formLogin()` 설정자가 체인의 공유 저장소(위의 위임 저장소)로 바꿔 끼워요.
>
> 📁 `spring-security-web/.../context/SecurityContextHolderFilter.java`, `HttpSessionSecurityContextRepository.java`, `DelegatingSecurityContextRepository.java`, `.../authentication/AbstractAuthenticationProcessingFilter.java` / `spring-security-config/.../configurers/SecurityContextConfigurer.java`

> [!info]- 🔬 소스 코드로 확인 3 — 7.0 `Authentication.Builder`와 MFA 권한 합치기 (펼치기)
> ```java
> // Authentication 인터페이스 (7.0)
> default Builder<?> toBuilder() { return new SimpleAuthentication.Builder(this); }
>
> interface Builder<B extends Builder<B>> {
>     B authorities(Consumer<Collection<GrantedAuthority>> authorities);  // 비어 있지 않으면 authenticated 표시
>     default B credentials(@Nullable Object credentials) { throw new UnsupportedOperationException(…); }
>     B details(@Nullable Object details);
>     B principal(@Nullable Object principal);
>     B authenticated(boolean authenticated);
>     Authentication build();
> }
> ```
> - 자바독은 "기본 구현이 있지만 **모든 구현체가 오버라이드해야** 타입이 보존된다"고 적어요. `UsernamePasswordAuthenticationToken`도 `toBuilder()`를 직접 구현해서 5.1 ⑥에서 타입이 유지됐어요.
> - `credentials()`는 기본이 **미지원**이에요. 비밀번호를 새 객체로 옮기는 실수를 막으려는 거예요.
> - `AbstractAuthenticationProcessingFilter#doFilter()`: `attemptAuthentication()` 결과와 현재 `Authentication`을 비교해 `shouldPerformMfa(current, result)`가 참이면 `result.toBuilder().authorities(a -> 현재 권한 중 없는 것 추가).build()`로 **권한을 합친 뒤** 세션 전략·저장을 진행해요. `BasicAuthenticationFilter`, `AuthenticationFilter`, `AbstractPreAuthenticatedProcessingFilter`도 같은 패턴이에요.
>
> 📁 `spring-security-core/.../core/Authentication.java`, `SimpleAuthentication.java`, `.../authentication/UsernamePasswordAuthenticationToken.java` / `spring-security-web/.../authentication/AbstractAuthenticationProcessingFilter.java`

> [!info]- 🔬 설계 의도 — 왜 `ThreadLocal`이고, 왜 저장을 명시적으로 바꿨을까 (펼치기)
> - **`ThreadLocal`은 서블릿 모델과 딱 맞아요.** "요청 하나 = 스레드 하나"라서 파라미터 없이 현재 사용자를 전달할 수 있고, 보안 코드가 비즈니스 메서드 시그니처를 오염시키지 않아요. 대가는 **스레드를 넘을 때의 명시적 전파**예요. 리액티브 스택은 이 가정이 깨지기 때문에 Reactor `Context`를 써요.
> - **명시적 저장은 "보이지 않는 마법"을 줄이려는 선택이에요.** 레퍼런스는 자동 저장의 문제를 이렇게 설명해요. 리다이렉트처럼 응답이 **먼저 커밋**되면 그 뒤엔 세션 ID를 응답에 실을 수 없어 세션을 만들 수 없고, 인증 성공 응답이 커밋된 직후 필터가 끝나기 전에 들어온 **두 번째 요청이 잘못된 인증**을 볼 수도 있어요. 그래서 옛 필터는 요청·응답을 감싸 "커밋 직전에 저장"하는 복잡한 장치를 달아야 했어요. 6.0은 이 장치를 걷어 내고 저장 책임을 **인증에 성공한 메커니즘**으로 옮겼어요.
> - **지연 로딩(`Supplier`)은 성능 최적화예요.** 정적 리소스·공개 API 요청에서 세션을 아예 건드리지 않게 돼요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Acegi · 2.x | `SecurityContextHolder`, `HttpSessionContextIntegrationFilter` | 스레드 + 세션 구조의 시작 |
> | 3.0 | `SecurityContextPersistenceFilter`, `SecurityContextRepository` | 저장소 추상화 |
> | 3.2 | `@AuthenticationPrincipal`(웹), `DelegatingSecurityContextExecutor` 계열 | 꺼내기·전파 도구 |
> | 4.0 | `@AuthenticationPrincipal`이 `spring-security-core`로 | 웹 밖에서도 |
> | 5.2 | `@CurrentSecurityContext` | 컨텍스트 통째 주입 |
> | 5.7 | `SecurityContextHolderFilter`, `RequestAttributeSecurityContextRepository` | 명시적 저장 준비 |
> | 5.8 | `SecurityContextHolderStrategy` 빈 지원, 지연 컨텍스트(`setDeferredContext`) | 정적 의존 줄이기, 세션 지연 로딩 |
> | **6.0 (2022)** | **명시적 저장이 기본**(`requireExplicitSave = true`), `SecurityContextPersistenceFilter` deprecated | 자동 저장의 마법 제거 |
> | 6.5 | `SecurityContextHolderThreadLocalAccessor` (Micrometer Context Propagation) | 실행기 간 자동 전파 경로 |
> | **7.0 (2025-11)** | `Authentication#toBuilder()`·`Authentication.Builder`, MFA에서 권한 합치기, JSpecify 널 표기 | 불변 갱신 패턴 |
> | Boot 4.0 | `spring.task.execution.propagate-context` | 자동 구성 실행기에 전파 장식 |
>
> 6.0 이전 코드를 읽을 때의 번역법: `SecurityContextPersistenceFilter` → `SecurityContextHolderFilter`, "홀더에 넣으면 끝" → "홀더에 넣고 **저장소에 저장**". 마이그레이션 세부는 [[13-13_시큐리티_6에서_7_마이그레이션|13-13]]에서 다뤄요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **Holder → Context → Authentication**(principal · credentials · authorities · details · authenticated).
> - 기본 전략은 **`ThreadLocal`** — 요청 스레드마다 따로. 끝나면 **반드시 비움**.
> - 요청 사이 유지는 **`SecurityContextRepository`(세션 키 `SPRING_SECURITY_CONTEXT`)**. 6.0부터 **로그인한 쪽이 명시적으로 저장**.
> - 꺼내기는 컨트롤러 `@AuthenticationPrincipal`, 그 밖은 `SecurityContextHolder`(도우미 빈으로 감싸기).
> - 🔑 **한 문장 암기**: "**스레드에 걸고, 세션에 맡기고, 나갈 땐 비운다 — 다른 스레드엔 직접 들려 보낸다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[01-07_동시성_기초와_ThreadLocal|01-07 ThreadLocal]], [[03-09_비동기와_스케줄링|03-09 @Async 실행기]], [[12-04_보안_필터_체인_해부|12-04 SecurityContextHolderFilter의 위치]]
- 이 장을 기반으로 하는 개념: [[12-07_보안_예외_처리|12-07 익명 vs 인증 판별]] → [[13-01_인증_아키텍처|13-01 Authentication의 생성]] → [[13-04_세션_관리와_RememberMe|13-04 세션 관리]] → [[13-10_다중_인증_MFA|13-10 MFA와 toBuilder]] → [[15-14_리액티브_보안|15-14 ReactiveSecurityContextHolder]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 기본 전략(`MODE_THREADLOCAL`)에서 아래 코드의 출력은?

```java
SecurityContextHolder.getContext().setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated("minji", null, List.of()));
CompletableFuture<String> f = CompletableFuture.supplyAsync(() -> {
    var a = SecurityContextHolder.getContext().getAuthentication();
    return a == null ? "null" : a.getName();
});
System.out.println(f.get());
System.out.println(SecurityContextHolder.getContext().getAuthentication().getName());
```

> [!success]- 정답과 해설
> ```
> null
> minji
> ```
> `supplyAsync()`는 `ForkJoinPool.commonPool()`의 다른 스레드에서 실행돼 홀더가 비어 있어요. 원래 스레드는 그대로 `minji`예요. `new DelegatingSecurityContextExecutor(ForkJoinPool.commonPool())`을 두 번째 인자로 넘기면 `minji`가 나와요.

**문제 2. (버그 찾기)** 소셜 로그인 콜백을 직접 처리하는 코드예요. 로그인 직후 화면은 정상인데, 새로고침하면 다시 로그인 화면이 떠요. 왜일까요?

```java
@GetMapping("/login/kakao/callback")
public String callback(@RequestParam String code) {
    KakaoUser user = kakaoClient.fetchUser(code);
    Authentication auth = UsernamePasswordAuthenticationToken.authenticated(
            user.email(), null, AuthorityUtils.createAuthorityList("ROLE_MEMBER"));
    SecurityContextHolder.getContext().setAuthentication(auth);
    return "home";
}
```

> [!success]- 정답과 해설
> 홀더에만 넣고 **저장소에 저장하지 않았어요**(오해 1). 이번 요청의 `home` 화면은 홀더를 보니 정상이지만, 다음 요청에선 `SecurityContextHolderFilter`가 세션에서 아무것도 못 찾아 익명이에요. `SecurityContext ctx = SecurityContextHolder.createEmptyContext(); ctx.setAuthentication(auth); SecurityContextHolder.setContext(ctx); securityContextRepository.saveContext(ctx, request, response);`로 고쳐요. 덤으로 기존 봉투를 고치는 `getContext().setAuthentication()`도 `createEmptyContext()`로 바꾸고, 세션 고정 방어도 챙겨야 해요. 이런 세부 때문에 소셜 로그인은 직접 만들기보다 `oauth2Login()`을 써요([[14-06_OAuth2_Login_소셜_로그인|14-06]]).

**문제 3. (설계 선택)** 다음 중 사용자 정보를 얻는 방법으로 가장 알맞은 것을 고르세요.
- (A) `OrderController#myOrders()`에서 현재 회원 아이디가 필요하다
- (B) 주문·쿠폰·포인트 서비스 곳곳의 감사 로그에 "누가"를 남겨야 한다
- (C) 주문 완료 후 `@Async`로 영수증 메일을 보내는데 회원 이름이 필요하다

> [!success]- 정답과 해설
> (A) `@AuthenticationPrincipal` 파라미터 — 가장 명시적이고 테스트하기 쉬워요.
> (B) `SecurityContextHolder`를 감싼 **도우미 빈**(`CurrentMember`)이나 JPA Auditing의 `AuditorAware`([[10-06_Auditing과_도메인_이벤트|10-06]]) — 시그니처를 오염시키지 않아요.
> (C) **값을 파라미터로 넘기기**(`sendReceipt(orderId, memberName)`)가 가장 단순하고 확실해요. 꼭 컨텍스트가 필요하면 `propagate-context` 또는 `DelegatingSecurityContextAsyncTaskExecutor`. 비동기 작업은 "그때의 사용자"를 값으로 들고 가는 편이 디버깅하기 쉬워요.

---

## 12. 🎤 면접 질문

> [!question]- Q. `SecurityContextHolder`는 어떻게 동작하나요?
> 현재 실행 중인 스레드의 `SecurityContext`를 보관하는 홀더입니다. 기본 전략은 `ThreadLocal`이라 요청을 처리하는 스레드마다 별도의 컨텍스트를 갖고, 그 안의 `Authentication`에 principal·credentials·authorities 등 인증 정보가 들어 있습니다. 요청이 시작되면 `SecurityContextHolderFilter`가 저장소(기본 세션)에서 컨텍스트를 지연 로딩하도록 올려 두고, 요청이 끝나면 `finally`에서 비웁니다. 스레드 풀 재사용 때문에 비우지 않으면 다른 사용자의 정보가 남을 수 있습니다.
>
> ↳ **꼬리 질문**: 전략을 `MODE_INHERITABLETHREADLOCAL`로 바꾸면 `@Async`에서도 보이나요? → 새로 생성되는 스레드에는 복사되지만 스레드 풀은 재사용되므로 엉뚱한 사용자 정보가 남을 수 있어 위험합니다. `DelegatingSecurityContext` 계열 실행기나 컨텍스트 전파를 씁니다.

> [!question]- Q. 로그인 상태는 요청 사이에 어떻게 유지되나요? 6.0에서 무엇이 바뀌었나요?
> `SecurityContextRepository`가 요청 사이의 보관을 맡고, 기본은 HTTP 세션(`SPRING_SECURITY_CONTEXT` 키)과 요청 속성을 묶은 위임 저장소입니다. 5.x까지는 `SecurityContextPersistenceFilter`가 응답 시 홀더 내용을 자동 저장했지만, 6.0부터 `SecurityContextHolderFilter`는 불러오기만 하고, 인증에 성공한 메커니즘이 `saveContext()`를 명시적으로 호출합니다. 그래서 직접 만든 로그인 코드는 저장소에 저장하지 않으면 다음 요청에서 익명이 됩니다.
>
> ↳ **꼬리 질문**: 왜 바꿨나요? → 응답 커밋 시점의 자동 저장은 언제 세션이 생기고 저장이 실패하는지 예측하기 어려웠고, 모든 요청에서 세션을 확인하는 비용도 있었습니다. 지연 로딩과 명시적 저장으로 단순하고 빠르게 했습니다.

> [!question]- Q. 컨트롤러에서 로그인 사용자를 얻는 방법은?
> `@AuthenticationPrincipal`로 principal(예: `UserDetails`)을 파라미터로 받는 방법이 가장 깔끔합니다. 그 밖에 `Authentication`·`Principal` 파라미터, `@CurrentSecurityContext`, `SecurityContextHolder.getContext().getAuthentication()`이 있습니다. 익명 사용자일 때 `@AuthenticationPrincipal`은 `null`을 주므로 공개 엔드포인트에서는 처리해야 합니다.
>
> ↳ **꼬리 질문**: 서비스 계층에서는? → 정적 호출을 흩뿌리기보다 홀더를 감싼 도우미 빈이나 `SecurityContextHolderStrategy` 빈을 주입해 테스트 가능성을 높입니다.

> [!question]- Q. `@Async` 메서드에서 `SecurityContextHolder`가 비어 있는 이유와 해결책은?
> `@Async`는 실행기의 다른 스레드에서 실행되고, `ThreadLocal`은 스레드를 넘지 않기 때문입니다. 실행기를 `DelegatingSecurityContextAsyncTaskExecutor`로 감싸 작업 제출 시점의 컨텍스트를 실행 스레드에 복원하거나, Boot 4에서는 `spring.task.execution.propagate-context=true`와 Micrometer context-propagation 라이브러리로 `ContextPropagatingTaskDecorator`를 적용합니다. 가장 단순한 대안은 필요한 값(회원 ID)을 파라미터로 넘기는 것입니다.

> [!question]- Q. Spring Security 7.0의 `Authentication.Builder`는 왜 생겼나요?
> `Authentication#toBuilder()`로 기존 인증의 타입과 정보를 유지하면서 권한·principal·details를 바꾼 새 객체를 만들게 하려는 것입니다. 주 사용처는 다중 인증으로, 2차 요소 인증 결과에 1차 인증에서 얻은 권한을 합칠 때 인증 필터들이 내부적으로 사용합니다. 기존 객체를 변경하지 않는 불변 갱신 패턴이고, 자격 증명은 기본적으로 옮기지 못하게 막아 둡니다.

---

## ✅ 셀프 체크

- [ ] Holder·Context·Authentication 세 겹과 Authentication의 다섯 정보를 그림 없이 설명할 수 있다
- [ ] 세 가지 보관 전략의 차이와, 서버에서 `ThreadLocal`이 기본인 이유·`InheritableThreadLocal`의 위험을 말할 수 있다
- [ ] 6.0의 명시적 저장을 설명하고, 직접 만든 로그인에서 `saveContext()`를 호출하는 코드를 쓸 수 있다
- [ ] `@AuthenticationPrincipal`로 컨트롤러에서 사용자를 꺼낼 수 있다
- [ ] `@Async`·스레드 풀에서 컨텍스트가 사라지는 문제를 두 가지 방법으로 고칠 수 있다

## 📚 참고 자료

- [Spring Security Reference — Servlet Authentication Architecture: SecurityContextHolder](https://docs.spring.io/spring-security/reference/servlet/authentication/architecture.html) · [Persisting Authentication](https://docs.spring.io/spring-security/reference/servlet/authentication/persistence.html) · [Concurrency Support](https://docs.spring.io/spring-security/reference/features/integrations/concurrency.html) — 7.1.1 태그 문서 원문으로 확인 2026-11-05
- 소스 대조: `spring-security-core` 7.1.1 — `SecurityContextHolder`, `ThreadLocalSecurityContextHolderStrategy`, `SecurityContextHolderStrategy`, `Authentication#toBuilder`·`Authentication.Builder`, `SecurityContextHolderThreadLocalAccessor`(`@since 6.5`), `DelegatingSecurityContextExecutorService`, `DelegatingSecurityContextAsyncTaskExecutor`, `CurrentSecurityContext` / `spring-security-web` 7.1.1 — `SecurityContextHolderFilter`, `HttpSessionSecurityContextRepository`, `RequestAttributeSecurityContextRepository`, `AbstractAuthenticationProcessingFilter` / `spring-security-config` 7.1.1 — `SecurityContextConfigurer` / `spring-boot-autoconfigure` 4.1.1 — `TaskExecutorConfigurations`(`spring.task.execution.propagate-context`)
- 실행 확인: 스레드 전파 `Ch1205HolderTest`, 명시적 저장 `Ch1205SaveTest`, `@Async` 전파 `Ch1205AsyncTest` (Boot 4.1.1 · Security 7.1.1, JDK 21)

---

⬅️ 이전: [[12-04_보안_필터_체인_해부|12-04 보안 필터 체인 해부]] · 🗺 [[12-00_시큐리티_아키텍처_개요|파트 지도]] · ➡️ 다음: [[12-06_HttpSecurity_설정|12-06 HttpSecurity DSL로 설정하기]]
