---
id: "12-03"
title: "Spring Security 전체 구조: DelegatingFilterProxy · FilterChainProxy · SecurityFilterChain"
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

# 12-03. Spring Security 전체 구조: DelegatingFilterProxy · FilterChainProxy · SecurityFilterChain

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 스프링 시큐리티는 요청 흐름의 어디에 끼어들까?
>
> 이 장을 마치면,
> - 스프링 시큐리티가 **서블릿 필터**로 설계된 이유를 **설명할 수 있어요**
> - `DelegatingFilterProxy` → `FilterChainProxy` → `SecurityFilterChain`으로 이어지는 **3단 구조를 그릴 수 있어요**
> - 체인이 여러 개일 때 **어떤 체인이 요청을 맡는지** 예측하고, 순서를 **고를 수 있어요**
> - 로그 레벨과 `@EnableWebSecurity(debug = true)`로 **실제 동작을 확인할 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[01-10_서블릿과_서블릿_컨테이너|01-10 서블릿과 필터]], [[06-11_필터_인터셉터_AOP|06-11 필터·인터셉터·AOP]], [[12-02_웹_공격의_이해|12-02 웹 공격]] · 📌 기준 Spring Security 7.1 · Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: 스프링 시큐리티는 톰캣 필터 사슬에 **필터 하나**(`DelegatingFilterProxy`)로 끼어들고, 그 필터는 스프링 빈 **`FilterChainProxy`에게** 일을 넘기며, `FilterChainProxy`는 여러 **`SecurityFilterChain`** 중 요청에 맞는 **첫 번째 체인**의 보안 필터들을 차례로 실행해요. 이 모든 일이 **`DispatcherServlet`보다 먼저** 일어나요.

🗺 **지금 어디쯤?** `시큐리티` › `12 Spring Security ① 아키텍처` › **전체 구조** — 앞 장에서 막아야 할 웹 공격들을 봤어요. 이 장에서는 그 공격을 막는 장치들이 **요청 흐름의 어디에** 놓이는지 큰 그림을 그리고, 다음 장에서는 체인 안의 **보안 필터를 하나씩** 해부해요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **서블릿 필터(Filter)** | 서블릿 컨테이너(톰캣)가 **서블릿보다 먼저** 실행하는 가로채기 장치. 요청을 검사·변형하거나 아예 막을 수 있어요 |
| **필터 체인(FilterChain)** | 필터들을 줄 세운 사슬. 필터가 `chain.doFilter()`를 불러야 **다음 필터**로 넘어가요 |
| **서블릿 컨테이너** | 톰캣처럼 HTTP 요청을 받아 필터·서블릿을 실행해 주는 프로그램. 스프링 빈을 **모르는** 세계예요 |
| **`DelegatingFilterProxy`** | 톰캣에 등록되는 **대리 필터**. 진짜 일은 스프링 컨테이너의 빈에게 **위임(delegate)해요** |
| **`FilterChainProxy`** | 스프링 시큐리티의 **총괄 필터** 빈. 여러 보안 체인 중 하나를 골라 실행해요. 빈 이름은 `springSecurityFilterChain` |
| **`SecurityFilterChain`** | "어떤 요청에(matcher) + 어떤 보안 필터들을(filters)" 적용할지 묶은 **보안 규칙 한 세트** |
| **보안 필터** | `CsrfFilter`, `UsernamePasswordAuthenticationFilter`, `AuthorizationFilter`처럼 **한 가지 보안 일**만 하는 필터 |
| **`DispatcherServlet`** | 스프링 MVC의 **정문**. 모든 요청을 받아 컨트롤러로 보내는 서블릿 ([[06-02_DispatcherServlet_흐름\|06-02]]) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 초창기, 개발자는 컨트롤러마다 보안 코드를 넣었어요.

```java
@PostMapping("/orders")
public Order order(HttpSession session, @RequestBody OrderRequest req) {
    Member member = (Member) session.getAttribute("loginMember");   // ① 매번 로그인 확인
    if (member == null) throw new UnauthorizedException();
    if (!csrfTokenMatches(session, req)) throw new ForbiddenException();  // ② 매번 CSRF 확인
    return orderService.order(member, req);
}

@GetMapping("/admin/sales")
public SalesReport sales(HttpSession session) {
    Member member = (Member) session.getAttribute("loginMember");
    if (member == null || !member.isAdmin()) throw new ForbiddenException(); // ③ 권한 확인도 매번
    return salesService.report();
}
```

컨트롤러가 50개를 넘자 문제가 드러났어요.

1. **빠뜨리기 쉽다** — 새로 만든 `/admin/coupons`에 ③을 깜빡했고, 아무나 쿠폰을 발급했어요. 보안은 "**한 군데라도 빠지면 끝**"이에요.
2. **컨트롤러에 닿기 전에 막아야 할 것도 있다** — 정적 파일(`/images/**`), 에러 페이지, 다른 서블릿으로 가는 요청은 컨트롤러를 거치지 않아요. 컨트롤러 안의 검사로는 못 막아요.
3. **보안 로직이 비즈니스 로직과 뒤엉킨다** — 주문 코드를 읽으려는데 절반이 보안 코드예요.

**해결 아이디어**: 보안은 **모든 요청이 반드시 지나가는 입구**에서, **한곳에 모아** 처리하자. 서블릿 세계에서 그 입구가 바로 **필터**예요. 필터는 `DispatcherServlet`보다 먼저, 정적 파일 요청까지 **모든 요청**에 끼어들 수 있어요.

그런데 필터는 톰캣이 관리하고, 보안 규칙에 필요한 것들(회원 조회 서비스, 비밀번호 인코더…)은 스프링 빈이에요. 이 두 세계를 잇는 게 이 장의 주제예요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> Spring Café 본사 건물(톰캣)에 들어오려면 **건물 정문 경비실**(서블릿 필터 사슬)을 지나야 해요. 건물 관리 회사는 Spring Café 직원 명부를 몰라요.
>
> - **`DelegatingFilterProxy`** = 건물 경비실에 놓인 **Spring Café 전용 인터폰**. 건물 경비원은 손님이 오면 인터폰만 눌러 줘요. 실제 판단은 인터폰 너머 Spring Café 쪽이 해요.
> - **`FilterChainProxy`** = 인터폰을 받는 **Spring Café 보안 실장**. 손님이 어디로 가는지 보고 맞는 **보안 검색대 라인**을 골라 줘요.
> - **`SecurityFilterChain`** = **검색대 라인**. "배달 기사 라인(`/api/**`)"은 신분 확인만 빠르게, "일반 손님 라인(나머지)"은 출입증 발급·가방 검사까지. 라인마다 거치는 **검색 단계(보안 필터)가** 달라요.
> - **보안 필터** = 라인 위의 각 **검색 단계**: 위조 서류 확인(CSRF), 신분증 확인(인증), 출입 등급 확인(인가).
>
> **비유와 실제가 다른 점**: 실제 보안 실장은 라인을 고를 때 **위에서부터 순서대로** 물어보고 **처음 맞는 라인 하나**만 보내요. 두 라인에 동시에 서는 일은 없어요. 그리고 검색대를 통과한 뒤에야 손님은 **카운터(`DispatcherServlet`)에** 도착해요. 카운터 직원은 손님이 검색대를 거쳤는지 따로 확인하지 않아요.

---

## 4. 🟢 핵심 개념과 동작 원리

> [!todo] 🎬 애니메이션 계획 — `12-03-security-request-flow.svg`
> 요청이 톰캣 필터 → `DelegatingFilterProxy` → `FilterChainProxy` → 매칭된 `SecurityFilterChain`의 보안 필터들 → `DispatcherServlet`으로 이동하는 장면. 아직 제작 전이라 아래 구조도와 단계 설명으로 대신해요.

```mermaid
flowchart LR
    C(["브라우저"]) --> F1["톰캣 필터 ①<br>(문자 인코딩 등)"]
    subgraph SC["서블릿 컨테이너 (톰캣)"]
        F1 --> DFP["DelegatingFilterProxy<br>이름: springSecurityFilterChain"]
        DFP --> F3["톰캣 필터 ③ …"]
        F3 --> DS["DispatcherServlet"]
    end
    subgraph AC["스프링 ApplicationContext"]
        FCP["FilterChainProxy<br>(빈)"]
        FCP --> M{"요청에 맞는<br>첫 번째 체인?"}
        M -->|"/api/**"| SFC1["SecurityFilterChain 0<br>보안 필터 12개"]
        M -->|"그 외"| SFC2["SecurityFilterChain 1<br>보안 필터 15개"]
    end
    DFP -. "위임" .-> FCP
    SFC1 -. "통과하면 다시<br>톰캣 사슬로" .-> F3
    SFC2 -.-> F3
    DS --> CTRL["@Controller"]
    classDef sec fill:#FFF9DB,stroke:#F08C00,color:#1F2328
    class DFP,FCP,SFC1,SFC2 sec
```

1. **톰캣이 필터 사슬을 실행** — 요청이 들어오면 톰캣은 등록된 필터들을 순서대로 불러요. 그중 하나가 이름이 `springSecurityFilterChain`인 `DelegatingFilterProxy`예요.
2. **대리 필터가 빈을 찾아 위임** — `DelegatingFilterProxy`는 스프링 컨테이너에서 같은 이름의 빈을 찾아 `doFilter()`를 그대로 넘겨요. 그 빈이 `FilterChainProxy`예요.
3. **체인 고르기** — `FilterChainProxy`는 등록된 `SecurityFilterChain` 목록을 **순서대로** 돌며 `matches(request)`를 물어요. **처음 `true`인 체인 하나**만 골라요.
4. **보안 필터 실행** — 고른 체인의 보안 필터들(헤더 쓰기 → CSRF 검사 → 인증 → … → 인가)을 차례로 실행해요. 어느 필터든 요청을 **막을 수**(401·403·리다이렉트) 있어요.
5. **원래 사슬로 복귀** — 마지막 보안 필터까지 통과하면, `FilterChainProxy`는 **톰캣의 원래 필터 사슬**의 다음 필터를 불러요. 결국 `DispatcherServlet` → 컨트롤러에 도착해요.
6. **뒷정리** — 응답이 끝나면 `FilterChainProxy`가 이 요청에서 쓴 보안 정보(`SecurityContext`)를 **스레드에서 깨끗이 지워요**([[12-05_SecurityContext|12-05]]).

### 4.1 왜 서블릿 필터일까

| 후보 위치 | 장점 | 보안에 부족한 점 |
|---|---|---|
| **서블릿 필터** ✅ | **모든 요청**(정적 파일·에러 디스패치 포함)에 `DispatcherServlet`보다 먼저 끼어듦. 요청·응답을 감싸거나 중단 가능 | 스프링 빈을 모름 → `DelegatingFilterProxy`로 해결 |
| MVC 인터셉터 | 컨트롤러 정보(핸들러)를 앎 | `DispatcherServlet`을 거치는 요청만, 정적 리소스·다른 서블릿은 사각지대 |
| AOP(메서드) | 서비스 메서드 단위로 세밀함 | HTTP 요청·응답(세션, 쿠키, 리다이렉트)을 다루기 어려움 → **메서드 보안**으로 보완 ([[13-08_메서드_보안\|13-08]]) |

그래서 스프링 시큐리티는 **웹 계층은 필터로**, 더 세밀한 규칙은 **메서드 보안(AOP)으로** 두 겹을 쌓아요. 서블릿 필터와 MVC 인터셉터의 차이는 [[06-11_필터_인터셉터_AOP|06-11]]에서 자세히 봤어요.

### 4.2 `DelegatingFilterProxy` — 두 세계를 잇는 다리

톰캣은 필터를 **자기 방식대로** 만들고(`new` 또는 `ServletContext#addFilter`) 시작 초기에 등록해요. 이때 스프링 컨테이너는 아직 준비 중일 수도 있어요. 반대로 보안 필터는 `UserDetailsService`, `PasswordEncoder` 같은 **빈이 필요**해요.

`DelegatingFilterProxy`는 이 시차를 **지연 조회**로 풀어요.

- 톰캣에는 **껍데기 필터**만 등록해요. 생성자에 빈 **이름**만 들고 있어요.
- **첫 요청**이 오면(또는 초기화 시점에 컨텍스트가 준비돼 있으면) `WebApplicationContext`에서 그 이름의 빈을 꺼내 기억해요.
- 이후 모든 요청은 그 빈의 `doFilter()`로 넘겨요.

`DelegatingFilterProxy`는 스프링 시큐리티가 아니라 **스프링 프레임워크**(`spring-web`) 클래스예요. "톰캣에 등록된 필터가 스프링 빈을 쓰고 싶다"는 일반적인 문제의 해법이라, 시큐리티 말고도 쓸 수 있어요.

Spring Boot에서는 이 등록을 **자동 구성**이 해 줘요. `SecurityFilterAutoConfiguration`이 `DelegatingFilterProxyRegistrationBean`으로 `springSecurityFilterChain` 대리 필터를 **순서 -100**에 등록해요. 순서 값이 작을수록 먼저 실행되니, 대부분의 애플리케이션 필터보다 **앞에** 서요.

### 4.3 `FilterChainProxy` — 체인을 고르고, 공통 일을 한다

`FilterChainProxy`가 하는 일은 "체인 고르기"만이 아니에요. **모든 보안 체인에 공통인 일**을 여기서 해요.

| 공통 일 | 내용 |
|---|---|
| **방화벽(HttpFirewall)** | `StrictHttpFirewall`이 `;`, `//`, `%2e`, 허용되지 않은 HTTP 메서드처럼 **경로 조작에 쓰이는 수상한 요청**을 체인 실행 전에 거절해요(기본 400) |
| **체인 선택** | 체인 목록에서 `matches()`가 처음 참인 체인 하나 |
| **뒷정리** | `finally` 블록에서 `SecurityContextHolder`를 **항상** 비워요. 스레드 풀이 스레드를 재사용해도 이전 사용자 정보가 새지 않게요 |
| **관측성** | `ObservationRegistry`가 있으면 체인 실행을 관측 구간으로 감싸요 ([[16-04_Observation과_분산_추적\|16-04]]) |

"방화벽과 뒷정리"는 개별 보안 필터가 하면 **빠뜨릴 수 있는** 일이에요. 총괄 필터 한 곳에서 하니 어떤 체인을 타든 보장돼요.

### 4.4 `SecurityFilterChain` 여러 개 — 첫 번째로 맞는 것 하나

`SecurityFilterChain`은 인터페이스가 아주 단순해요.

```java
public interface SecurityFilterChain {
    boolean matches(HttpServletRequest request);   // 이 체인이 맡을 요청인가?
    List<Filter> getFilters();                     // 맡는다면 실행할 보안 필터들
}
```

Spring Café처럼 **API 서버와 웹 화면이 한 앱**에 있으면 체인을 나눠요.

| 체인 | 맡는 요청 | 성격 |
|---|---|---|
| `@Order(1)` API 체인 | `securityMatcher("/api/**")` | HTTP Basic(또는 JWT), 세션 없음, CSRF 끔 |
| `@Order(2)` 웹 체인 | 나머지 **모든** 요청 | 폼 로그인, 세션, CSRF 켬 |

규칙은 두 가지예요.

- **순서대로 물어서 처음 맞는 하나만** — `/api/menus`는 API 체인이 먼저 맞으니 웹 체인은 **보지도 않아요**. 두 체인의 규칙이 합쳐지지 않아요.
- **"모든 요청" 체인은 맨 뒤에** — `securityMatcher`가 없는 체인은 **모든 요청**에 맞아요. 이게 앞에 오면 뒤 체인은 영원히 선택되지 않아요. 스프링 시큐리티는 이런 배치를 **시작할 때 잡아내** `UnreachableFilterChainException`을 던져요(8장 🔬 3).

체인 설정 DSL은 [[12-06_HttpSecurity_설정|12-06]]에서 자세히 다뤄요.

> [!info]- 💡 잠깐, `securityMatcher`와 `requestMatchers`는 뭐가 달라요?
> 둘 다 "요청 경로 조건"이라 헷갈려요. **`securityMatcher`는 "이 체인이 어떤 요청을 맡을지"**(체인 선택, 4.4의 `matches()`), **`authorizeHttpRequests(a -> a.requestMatchers(...))`는 "맡은 요청 중 어떤 경로에 어떤 권한이 필요한지"**(체인 안의 인가 규칙)예요. `securityMatcher("/api/**")` 체인 안에서 `requestMatchers("/menus")`라고 쓰면 그 규칙은 영원히 쓰이지 않아요. 이 체인에는 `/api/**`만 들어오니까요. 자세히: [[12-06_HttpSecurity_설정|12-06]]

### 4.5 디버깅 — 지금 어떤 체인이 동작하나

스프링 시큐리티의 동작은 눈에 안 보여서 "왜 401이지?"가 자주 나와요. 세 가지 도구를 순서대로 써요.

| 도구 | 설정 | 보이는 것 |
|---|---|---|
| **시작 로그** | `logging.level.org.springframework.security=DEBUG` | 시작 시 `Will secure Or [PathPattern [/api/**]] with filters: DisableEncodeUrlFilter, …` · `Will secure any request with filters: …` — 체인별 필터 목록 |
| **요청 로그** | 같은 설정 | 요청마다 `Securing GET /orders` → (통과하면) `Secured GET /orders` |
| **상세 추적** | `logging.level.org.springframework.security=TRACE` | 체인 매칭 시도(`Trying to match request against … (1/2)`), 필터 하나하나 `Invoking CsrfFilter (5/15)` |
| **디버그 필터** | `@EnableWebSecurity(debug = true)` | 요청마다 헤더·서블릿 경로와 **적용된 필터 목록**을 INFO로 출력. 시작 시 "Do not use in a production system!" 경고 |

`debug = true`는 요청 헤더(쿠키·`Authorization` 포함)까지 찍어요. **운영에서 절대 켜지 마세요.** 개발 중에도 커밋 전에 꺼야 해요.

---

## 5. 🟡 코드로 보기

> 아래 코드는 Boot 4.1 프로젝트를 가정하고 `import`는 생략했어요.

### 5.1 최소 예제 — 직접 만든 필터로 "필터가 먼저"임을 확인하기

스프링 시큐리티 없이, 서블릿 필터가 `DispatcherServlet`보다 먼저 실행되고 요청을 **막을 수 있다**는 것부터 봐요.

```java
@Component
@Order(-100)
public class TinySecurityFilter extends OncePerRequestFilter {                // ① 요청당 한 번만
    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        System.out.println("[필터] " + req.getMethod() + " " + req.getRequestURI());
        if (req.getRequestURI().startsWith("/admin") && req.getHeader("X-Staff") == null) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN);                     // ② 여기서 끝 — 컨트롤러 안 감
            return;
        }
        chain.doFilter(req, res);                                              // ③ 다음 필터로
        System.out.println("[필터] 응답 " + res.getStatus());                    // ④ 돌아오는 길
    }
}

@RestController
class SalesController {
    @GetMapping("/admin/sales") String sales() {
        System.out.println("[컨트롤러] 매출 조회");
        return "오늘 매출 1,200,000원";
    }
}
// GET /admin/sales (헤더 없음) 출력:
// [필터] GET /admin/sales
// GET /admin/sales (X-Staff: 1) 출력:
// [필터] GET /admin/sales
// [컨트롤러] 매출 조회
// [필터] 응답 200
```

① `OncePerRequestFilter`는 포워드·에러 디스패치에서 같은 요청에 두 번 실행되는 걸 막아 줘요(스프링 `spring-web` 클래스).
② `chain.doFilter()`를 **부르지 않으면** 요청은 거기서 끝나요. 보안 필터가 401·403을 만드는 방법이 이거예요.
③④ 부르면 다음 필터 → … → `DispatcherServlet` → 컨트롤러까지 갔다가 **같은 길로 돌아와요**. 필터는 요청 전과 응답 후 모두에 끼어들 수 있어요.

스프링 시큐리티는 이 아이디어를 **크게 키운** 거예요. 필터 하나가 아니라 체인을, 체인 하나가 아니라 여러 체인을 둬요. (참고로 `@Component` 필터를 시큐리티 체인 **안에** 넣으려 하면 함정이 있어요. [[12-04_보안_필터_체인_해부|12-04]]에서 다뤄요.)

### 5.2 ☕ Spring Café 실무 — API 체인과 웹 체인 나누기

```java
@Configuration
@EnableWebSecurity
public class CafeSecurityConfig {

    @Bean
    @Order(1)                                                                 // ① 먼저 물어본다
    SecurityFilterChain apiChain(HttpSecurity http) throws Exception {
        http
            .securityMatcher("/api/**")                                        // ② 이 체인이 맡는 요청
            .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
            .httpBasic(Customizer.withDefaults())
            .csrf(csrf -> csrf.disable())                                      // ③ 쿠키 안 쓰는 API
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        return http.build();
    }

    @Bean
    @Order(2)                                                                 // ④ 나머지 전부
    SecurityFilterChain webChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/menus").permitAll()
                .anyRequest().authenticated())
            .formLogin(Customizer.withDefaults());
        return http.build();
    }
}
```

이 설정으로 체인 구조와 요청 결과를 테스트에서 찍어 봤어요.

```java
@Autowired FilterChainProxy proxy;                                           // ⑤ 진짜 FilterChainProxy를 주입
@Autowired ApplicationContext ctx;
@Autowired MockMvc mvc;

@Test
void structure() throws Exception {
    System.out.println("springSecurityFilterChain 빈 타입 = "
            + ctx.getBean("springSecurityFilterChain").getClass().getSimpleName());
    ctx.getBeansOfType(DelegatingFilterProxyRegistrationBean.class).forEach((n, r) ->
            System.out.println("서블릿 컨테이너 등록: " + n + " order=" + r.getOrder() + " name=" + r.getFilterName()));
    int i = 0;
    for (SecurityFilterChain chain : proxy.getFilterChains()) {
        System.out.println("체인 " + (++i) + " 필터 " + chain.getFilters().size() + "개");
        for (String uri : new String[] {"/api/menus", "/menus"})
            System.out.println("  " + uri + " 매칭? " + chain.matches(new MockHttpServletRequest("GET", uri)));
    }
    System.out.println("GET /api/menus → " + mvc.perform(get("/api/menus")).andReturn().getResponse().getStatus());
    System.out.println("GET /menus → " + mvc.perform(get("/menus")).andReturn().getResponse().getStatus());
    MockHttpServletResponse r = mvc.perform(get("/orders")).andReturn().getResponse();
    System.out.println("GET /orders → " + r.getStatus() + " Location=" + r.getHeader("Location"));
}
// 출력 (Boot 4.1.1 · Security 7.1.1, logging.level.org.springframework.security.web.FilterChainProxy=DEBUG):
// springSecurityFilterChain 빈 타입 = CompositeFilterChainProxy
// 서블릿 컨테이너 등록: securityFilterChainRegistration order=-100 name=springSecurityFilterChain
// 체인 1 필터 12개
//   /api/menus 매칭? true
//   /menus 매칭? false
// 체인 2 필터 15개
//   /api/menus 매칭? true
//   /menus 매칭? true
// DEBUG o.s.security.web.FilterChainProxy : Securing GET /api/menus
// GET /api/menus → 401
// DEBUG o.s.security.web.FilterChainProxy : Securing GET /menus
// DEBUG o.s.security.web.FilterChainProxy : Secured GET /menus
// GET /menus → 200
// DEBUG o.s.security.web.FilterChainProxy : Securing GET /orders
// GET /orders → 302 Location=/login
```

① ④ `@Order`가 작은 체인을 먼저 물어봐요. 체인 빈의 **선언 순서가 아니라 `@Order`가** 기준이에요.
② `securityMatcher`가 있는 체인은 `/api/**`에만 맞아요. 출력에서 체인 1은 `/menus`에 `false`예요.
③ API 체인은 쿠키 세션을 안 쓰니 CSRF를 껐어요([[12-02_웹_공격의_이해|12-02]] 4.3). 필터 수가 웹 체인보다 **3개 적은** 이유가 이런 차이예요(CSRF·폼 로그인 관련 필터 등).
⑤ 출력 첫 줄을 보세요. `springSecurityFilterChain`이라는 **이름의 빈**은 `CompositeFilterChainProxy`예요. 7.x는 원래의 `FilterChainProxy` 앞에 경로 파싱 캐시 필터를 붙인 **복합 필터**로 감싸 등록해요(8장 🔬 2). `FilterChainProxy` **타입**으로 주입하면 안쪽 진짜 `FilterChainProxy`가 와요.

결과를 4.4의 규칙으로 읽어 볼게요.

- `/api/menus` → 체인 1(API)이 먼저 맞음 → 체인 2도 `true`지만 **묻지 않음** → HTTP Basic 인증이 없어 **401**.
- `/menus` → 체인 1 불일치 → 체인 2 → `permitAll` → **200**. `Secured` 로그는 보안 필터를 모두 통과했다는 뜻이에요.
- `/orders` → 체인 2 → 인증 필요 → 폼 로그인 체인이라 **로그인 페이지로 302 리다이렉트**. 같은 "인증 없음"인데 체인에 따라 401과 302로 달라요([[12-07_보안_예외_처리|12-07]]).

> [!example] 🧪 직접 해보기
> 1. `application.properties`에 `logging.level.org.springframework.security=TRACE`를 넣고 `/menus`를 호출해 보세요. `Trying to match request against DefaultSecurityFilterChain … (1/2)`와 `Invoking HeaderWriterFilter (2/15)`처럼 **필터가 하나씩 실행되는 순서**가 찍혀요. 이 목록이 다음 장의 주제예요.
> 2. 두 체인의 `@Order`를 서로 바꿔 보세요. 앱이 **시작조차 안 되고** `UnreachableFilterChainException`이 나요. "모든 요청" 체인이 앞에 있으면 API 체인에 닿을 수 없으니까요.
> 3. `@EnableWebSecurity(debug = true)`로 바꾸고 요청을 보내 보세요. 콘솔에 `Security filter chain: [ DisableEncodeUrlFilter … ]`가 요청마다 찍혀요. 확인했으면 **꼭 되돌리세요**.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "스프링 시큐리티는 스프링 MVC(인터셉터·AOP) 위에서 동작한다"
> **왜 그렇게 생각하기 쉬울까?** 설정을 `@Configuration` 클래스에 빈으로 쓰고, 컨트롤러와 같은 프로젝트에 있으니 MVC의 일부처럼 느껴져요.
> ✅ **사실**: 웹 보안은 **서블릿 필터**예요. `DispatcherServlet`이 요청을 받기 **전에** 모든 일이 끝나요. 그래서 `@ControllerAdvice`의 `@ExceptionHandler`는 시큐리티 필터에서 난 401·403 예외를 **잡지 못해요**([[12-07_보안_예외_처리|12-07]]). 설정이 빈으로 되어 있는 건 `DelegatingFilterProxy` 덕분에 필터가 빈을 쓸 수 있어서일 뿐이에요.

> [!failure] ❌ 오해 2: "체인이 여러 개면 요청이 모든 체인을 차례로 거친다"
> **왜 그렇게 생각하기 쉬울까?** "필터 **체인**"이라는 이름 때문에 체인끼리도 이어져 있을 것 같아요.
> ✅ **사실**: `FilterChainProxy#getFilters()`는 목록을 돌다가 **처음 `matches()`가 참인 체인의 필터만** 돌려주고 반복을 멈춰요. 체인 사이에 규칙이 합쳐지거나 상속되지 않아요. API 체인에서 CSRF를 껐다고 웹 체인의 CSRF가 꺼지지 않는 것도, 반대로 웹 체인의 인가 규칙이 API 요청에 적용되지 않는 것도 이 때문이에요.

> [!failure] ❌ 오해 3: "`@Bean SecurityFilterChain` 선언 순서대로 체인이 선택된다"
> **왜 그렇게 생각하기 쉬울까?** 한 클래스에 위에서 아래로 쓰니 그 순서대로 될 것 같아요.
> ✅ **사실**: `WebSecurityConfiguration`은 `SecurityFilterChain` 빈들을 **`@Order` 기준으로 정렬**해서 받아요. 같은 순서(또는 `@Order` 없음)면 빈 등록 순서에 기대게 되는데, 클래스가 여러 개로 나뉘면 예측하기 어려워요. 체인이 둘 이상이면 **항상 `@Order`를 명시**하세요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: "모든 요청" 체인을 먼저 두기
> **증상**: 앱 시작 시 `UnreachableFilterChainException: A filter chain that matches any request [...] has already been configured, which means that this filter chain [...] will never get invoked.` 
> **원인**: `securityMatcher`가 없는 체인(모든 요청)이 `@Order`상 앞에 있어요. 뒤 체인은 선택될 일이 없어요.
> **해결**: 좁은 체인(`/api/**`, `/admin/**`)에 작은 `@Order`를, 모든 요청 체인에 **가장 큰** `@Order`를 줘요. 6.5부터는 이 실수를 전용 예외 `UnreachableFilterChainException`으로 시작 단계에서 알려 줘요.

> [!warning] ⚠️ 함정 2: 필터 순서를 `DelegatingFilterProxy`보다 앞에 둔 커스텀 필터가 보안 정보를 못 본다
> **증상**: 요청 로깅 필터에서 `SecurityContextHolder.getContext().getAuthentication()`을 찍었더니 항상 `null`이에요.
> **원인**: 커스텀 필터의 순서가 -100보다 작아서(**더 먼저**) 실행됐어요. 그 시점엔 아직 시큐리티 체인이 인증 정보를 채우기 전이에요. 반대로 응답 후엔 `FilterChainProxy`가 이미 비운 뒤예요.
> **해결**: 인증 정보가 필요한 일은 시큐리티 체인 **안에** 필터를 넣거나(`addFilterAfter`, [[12-04_보안_필터_체인_해부|12-04]]), 시큐리티 뒤(순서 > -100)의 서블릿 필터·MVC 인터셉터에서 해요. 시큐리티 필터 순서 자체는 `spring.security.filter.order`로 바꿀 수 있지만 거의 바꿀 일이 없어요.

> [!warning] ⚠️ 함정 3: 디버그 설정을 운영에 그대로 배포
> **증상**: 운영 로그에 고객의 `Cookie`·`Authorization` 헤더가 남았어요.
> **원인**: `@EnableWebSecurity(debug = true)`나 시큐리티 `TRACE` 로그가 운영 프로필에도 켜져 있었어요. `DebugFilter`는 요청 헤더 전체를 INFO로 찍어요.
> **해결**: 디버그 옵션은 `dev` 프로필 전용 설정 파일에만 두고, 운영 로그 레벨은 `WARN` 이상으로 둬요. 코드 리뷰 체크리스트에 `debug = true`를 넣어 두세요.

**베스트 프랙티스**

- **체인은 "인증 방식이 다른 영역"마다 하나** — API(토큰·무상태)와 웹(세션·폼), 관리자(사내망·MFA)처럼요. 경로마다 체인을 쪼개면 오히려 복잡해져요. 같은 인증 방식 안의 경로별 차이는 체인 **안의** 인가 규칙으로 표현해요.
- **"모든 요청" 체인은 하나, 맨 뒤에** — 빠진 경로가 기본적으로 보호되게 하는 안전망이에요.
- **동작이 이상하면 먼저 `TRACE` 로그로 어떤 체인·필터가 돌았는지 본다** — 설정을 추측으로 고치기 전에요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Security 7.1.1 · Framework 7.0.9 · Boot 4.1.1 소스**로 요청 하나가 지나가는 길을 확인해 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — `DelegatingFilterProxy`: 지연 조회와 위임 (펼치기)
> ```java
> public void doFilter(ServletRequest request, ServletResponse response, FilterChain filterChain) {
>     Filter delegateToUse = this.delegate;
>     if (delegateToUse == null) {
>         synchronized (this.delegateMonitor) {                 // 첫 요청에서 한 번만
>             delegateToUse = this.delegate;
>             if (delegateToUse == null) {
>                 WebApplicationContext wac = findWebApplicationContext();
>                 // 컨텍스트가 없으면 IllegalStateException("No WebApplicationContext found …")
>                 delegateToUse = initDelegate(wac);            // wac.getBean(targetBeanName, Filter.class)
>             }
>             this.delegate = delegateToUse;
>         }
>     }
>     invokeDelegate(delegateToUse, request, response, filterChain);   // delegate.doFilter(...)
> }
> ```
> - `initFilterBean()`에서도 컨텍스트가 준비돼 있으면 미리 `initDelegate()`를 해요. 준비 전이면 **첫 요청까지 미뤄요** — 이것이 "톰캣 필터 등록이 스프링 컨테이너보다 이른" 시차를 푸는 핵심이에요.
> - `targetFilterLifecycle`(기본 `false`) 때문에 대상 빈의 `Filter#init()`·`destroy()`는 부르지 않아요. 빈의 생명주기는 **스프링 컨테이너**가 관리해요.
>
> 📁 `spring-web/.../web/filter/DelegatingFilterProxy.java`

> [!info]- 🔬 소스 코드로 확인 2 — 빈 `springSecurityFilterChain`이 만들어지기까지 (펼치기)
> 1. **Boot**: `SecurityFilterAutoConfiguration`이 `springSecurityFilterChain` 빈이 있으면(`@ConditionalOnBean(name = DEFAULT_FILTER_NAME)`) `DelegatingFilterProxyRegistrationBean`을 등록해요. 순서는 `SecurityFilterProperties.DEFAULT_FILTER_ORDER = OrderedFilter.REQUEST_WRAPPER_FILTER_MAX_ORDER - 100` = **-100**, 디스패처 타입은 기본 **전부**(`REQUEST`, `ERROR`, `ASYNC`, `FORWARD`, `INCLUDE`). 속성 접두사는 `spring.security.filter`.
> 2. **Security config**: `@EnableWebSecurity` → `WebSecurityConfiguration#springSecurityFilterChain()`(`@Bean(name = "springSecurityFilterChain")`). 등록된 `SecurityFilterChain` 빈들을 `webSecurity.addSecurityFilterChainBuilder()`로 넣고, `WebSecurityCustomizer`를 적용한 뒤 `webSecurity.build()`. `SecurityFilterChain` 빈이 **하나도 없으면** 여기서 직접 기본 체인(`anyRequest().authenticated()` + `formLogin` + `httpBasic`)을 만들어요.
> 3. **`WebSecurity#performBuild()`**: `ignoring()` 경로마다 필터가 **빈** `DefaultSecurityFilterChain`을 먼저 넣고(그리고 "This is not recommended -- please use permitAll" 경고), 그다음 체인 빌더들을 `build()`해 `new FilterChainProxy(securityFilterChains)`. 방화벽·`RequestRejectedHandler`·`WebSecurityFilterChainValidator`·`FilterChainDecorator`를 설정하고, `debugEnabled`면 `new DebugFilter(filterChainProxy)`로 감싸요.
> 4. **7.x의 포장**: `WebSecurityConfiguration`의 `BeanDefinitionRegistryPostProcessor`가 `springSecurityFilterChain` 빈 정의를 꺼내, **`ServletRequestPathFilter`**(요청 경로를 한 번 파싱해 요청 속성에 캐시 — `PathPatternRequestMatcher`용) + 원래 `FilterChainProxy`를 묶은 **`CompositeFilterChainProxy`로** 바꿔 같은 이름으로 다시 등록해요. 5.2 출력의 `CompositeFilterChainProxy`가 이거예요.
>
> 📁 `spring-boot-security/.../autoconfigure/web/servlet/SecurityFilterAutoConfiguration.java`, `SecurityFilterProperties.java` / `spring-security-config/.../configuration/WebSecurityConfiguration.java`, `.../builders/WebSecurity.java`

> [!info]- 🔬 소스 코드로 확인 3 — `FilterChainProxy#doFilter()`와 체인 검증 (펼치기)
> ```java
> public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) {
>     boolean clearContext = request.getAttribute(FILTER_APPLIED) == null;   // 포워드 등 재진입 판별
>     if (!clearContext) { doFilterInternal(request, response, chain); return; }
>     try {
>         request.setAttribute(FILTER_APPLIED, Boolean.TRUE);
>         doFilterInternal(request, response, chain);
>     } catch (Exception ex) {
>         // RequestRejectedException이면 requestRejectedHandler(기본 400), 아니면 다시 던짐
>     } finally {
>         this.securityContextHolderStrategy.clearContext();                  // 항상 비운다
>         request.removeAttribute(FILTER_APPLIED);
>     }
> }
>
> private void doFilterInternal(...) {
>     FirewalledRequest firewallRequest = this.firewall.getFirewalledRequest(request);  // StrictHttpFirewall
>     List<Filter> filters = getFilters(firewallRequest);   // 처음 matches()가 참인 체인의 필터
>     if (filters == null || filters.isEmpty()) {           // "No security for …" — 그냥 통과
>         firewallRequest.reset();
>         this.filterChainDecorator.decorate(chain).doFilter(firewallRequest, firewallResponse);
>         return;
>     }
>     FilterChain reset = (req, res) -> { firewallRequest.reset(); chain.doFilter(req, res); }; // "Secured …"
>     this.filterChainDecorator.decorate(reset, filters).doFilter(firewallRequest, firewallResponse);
> }
> ```
> - `VirtualFilterChainDecorator`가 만드는 `VirtualFilterChain`이 보안 필터 목록을 인덱스로 하나씩 실행하고, 다 끝나면 `reset` → **원래 톰캣 체인**(`chain.doFilter`)으로 돌아가요. 관측성이 켜지면 `ObservationFilterChainDecorator`가 이 자리를 맡아요.
> - **체인 검증**: `afterPropertiesSet()` → `WebSecurityFilterChainValidator#validate()`가 "모든 요청" 체인(`AnyRequestMatcher`) 뒤에 다른 체인이 있거나, 같은 matcher의 체인이 둘이면 `UnreachableFilterChainException`을 던져요(함정 1).
>
> 📁 `spring-security-web/.../web/FilterChainProxy.java`, `.../DefaultSecurityFilterChain.java`, `.../firewall/StrictHttpFirewall.java` / `spring-security-config/.../builders/WebSecurityFilterChainValidator.java`

> [!info]- 🔬 설계 의도 — 왜 필터를 톰캣에 직접 등록하지 않고 한 번 더 감쌀까 (펼치기)
> - **톰캣 필터 등록은 한 번, 바꾸기 어렵다.** 보안 필터 15개를 톰캣에 각각 등록하면 체인을 바꿀 때마다 서블릿 설정을 고쳐야 하고, 요청에 따라 다른 필터 세트를 쓰기도 어려워요. 톰캣엔 **하나만** 등록하고 나머지는 스프링이 관리하면 체인을 자유롭게 조합할 수 있어요.
> - **빈의 장점을 그대로.** 보안 필터가 빈이니 DI·AOP·테스트(`MockMvc`가 같은 `FilterChainProxy`를 씀)를 그대로 쓸 수 있어요.
> - **공통 책임의 집중.** 방화벽·`SecurityContext` 정리·관측성을 `FilterChainProxy` 한 곳에서 보장해요. 개별 필터가 이걸 빠뜨려도 안전해요.
> - 레퍼런스 문서는 이 구조를 "`DelegatingFilterProxy` → `FilterChainProxy` → `SecurityFilterChain`"의 세 겹으로 설명하고, `FilterChainProxy`를 "디버깅을 시작하기 좋은 지점"이라고 소개해요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Acegi Security (2003~) · Spring Security 2.0 | `FilterChainProxy`와 `DelegatingFilterProxy`로 필터를 빈으로 관리 | "필터 = 빈" 구조의 시작. XML `<http>` 네임스페이스 |
> | 3.1 (2011) | `SecurityFilterChain` 인터페이스, 여러 `<http>` 요소 | **여러 체인** 정식 지원 |
> | 3.2 (2013) | Java 설정 `@EnableWebSecurity`, `WebSecurityConfigurerAdapter` | XML 없이 설정 |
> | 5.4 (2020) | `SecurityFilterChain` **빈 등록** 방식 도입 | 상속 대신 빈 조합 |
> | **6.0 (2022)** | `WebSecurityConfigurerAdapter` **제거**, `FilterChainProxy.FilterChainDecorator`와 관측성(`ObservationFilterChainDecorator`) | 빈 방식만 남음, 체인 실행을 관측 구간으로 |
> | 6.5 | `UnreachableFilterChainException` — 닿을 수 없는 체인을 시작 시 전용 예외로 | 체인 순서 실수를 조기에 |
> | **7.0 (2025-11)** | `PathPatternRequestMatcher` 기본, `springSecurityFilterChain`을 `ServletRequestPathFilter`와 묶은 `CompositeFilterChainProxy`로 등록, Lambda DSL만 허용 | MVC와 같은 경로 해석기 사용, 설정 문법 정리 |
> | Boot 4.0 (2025-11) | 시큐리티 자동 구성이 `spring-boot-security` 모듈로 분리, 필터 속성 `spring.security.filter.*`는 그대로 | 모듈형 Boot |
>
> 역사의 방향은 일관돼요. **"톰캣에는 하나만, 나머지는 스프링이"** 구조는 20년 동안 그대로이고, 바뀐 건 그 위의 **설정 방식**(XML → 상속 → 빈)과 **경로 해석**(Ant 패턴 → MVC 패턴 → `PathPattern`)이에요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 웹 보안은 **서블릿 필터**: `DispatcherServlet`보다 먼저, 모든 요청에.
> - **3단 구조**: 톰캣의 `DelegatingFilterProxy`(대리, 순서 -100) → 빈 `FilterChainProxy`(방화벽·체인 선택·뒷정리) → `SecurityFilterChain`(matcher + 보안 필터 목록).
> - 체인이 여럿이면 `@Order` 순서로 물어 **처음 맞는 하나만**. "모든 요청" 체인은 맨 뒤.
> - 디버깅은 `DEBUG`(Securing/Secured) → `TRACE`(필터별 실행) → `debug = true`(개발 전용).
> - 🔑 **한 문장 암기**: "**톰캣엔 인터폰 하나, 실장은 첫 번째 맞는 라인으로.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[01-10_서블릿과_서블릿_컨테이너|01-10 서블릿 필터]], [[06-02_DispatcherServlet_흐름|06-02 DispatcherServlet]], [[06-11_필터_인터셉터_AOP|06-11 필터·인터셉터·AOP]], [[05-05_자동_구성의_원리|05-05 자동 구성]]
- 이 장을 기반으로 하는 개념: [[12-04_보안_필터_체인_해부|12-04 체인 안의 필터들]] → [[12-05_SecurityContext|12-05 SecurityContext]] → [[12-06_HttpSecurity_설정|12-06 체인 설정 DSL]] → [[12-07_보안_예외_처리|12-07 401·403]] → [[15-14_리액티브_보안|15-14 WebFlux의 WebFilterChainProxy]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.2의 설정에서 아래 요청의 결과는? (인증 정보는 보내지 않아요)
- (A) `GET /api/menus`
- (B) `GET /menus`
- (C) `GET /api/../menus`
- (D) `GET /admin`

> [!success]- 정답과 해설
> (A) **401** — API 체인(`@Order(1)`)이 맡아요. HTTP Basic 인증이 필요한데 없으니 `WWW-Authenticate: Basic`과 함께 401.
> (B) **200** — 웹 체인이 맡고 `permitAll`이에요.
> (C) **400** — 체인을 고르기 전에 `StrictHttpFirewall`이 `The request was rejected because the URL was not normalized.`로 거절하고(`RequestRejectedException`), `HttpStatusRequestRejectedHandler`가 400을 보내요. MockMvc로 실행해 확인했어요. (브라우저·curl은 `..`를 미리 정규화해 `/menus`로 보내기도 해서, 직접 재현하려면 `curl --path-as-is`를 써요.)
> (D) **302 → `/login`** — 웹 체인이 맡고, 인증이 없으니 폼 로그인 페이지로 보내요.

**문제 2. (버그 찾기)** 아래 설정으로 앱을 띄우자 시작이 실패했어요. 원인과 해결은?

```java
@Bean
SecurityFilterChain web(HttpSecurity http) throws Exception {
    http.authorizeHttpRequests(a -> a.anyRequest().authenticated()).formLogin(Customizer.withDefaults());
    return http.build();
}

@Bean
SecurityFilterChain admin(HttpSecurity http) throws Exception {
    http.securityMatcher("/admin/**")
        .authorizeHttpRequests(a -> a.anyRequest().hasRole("ADMIN"))
        .httpBasic(Customizer.withDefaults());
    return http.build();
}
```

> [!success]- 정답과 해설
> 두 체인 모두 `@Order`가 없어서 등록 순서상 `web`(모든 요청)이 앞에 놓였어요. `WebSecurityFilterChainValidator`가 "모든 요청 체인 뒤의 체인은 절대 호출되지 않는다"며 `UnreachableFilterChainException`을 던져요. `admin`에 `@Order(1)`, `web`에 `@Order(2)`를 주세요. 시작 검사가 없었다면 `/admin/**`도 일반 로그인만으로 열리는 **조용한 보안 구멍**이 됐을 거예요.

**문제 3. (설계 선택)** Spring Café에 세 영역이 생겼어요. 체인을 몇 개로, 어떤 순서로 나누는 게 좋을까요?
- 모바일 앱용 `/api/**` (JWT, 무상태)
- 손님용 웹 화면 (세션, 폼 로그인)
- 손님용 웹 화면 중 `/mypage/**` (로그인 필요), `/menus/**` (누구나)

> [!success]- 정답과 해설
> **체인 2개**: `@Order(1)` `/api/**` 체인(JWT 리소스 서버, `STATELESS`, CSRF 끔), `@Order(2)` 모든 요청 웹 체인(세션, 폼 로그인, CSRF 켬). `/mypage/**`와 `/menus/**`는 **인증 방식이 같으니** 체인을 나누지 않고 웹 체인 안의 `requestMatchers(...).authenticated()` / `.permitAll()` 규칙으로 표현해요. 체인은 "인증 방식"이 다를 때 나누고, "권한"이 다를 때는 인가 규칙으로 나눠요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 스프링 시큐리티의 요청 처리 구조를 설명해 주세요.
> 스프링 시큐리티는 서블릿 필터 기반입니다. 서블릿 컨테이너에는 `DelegatingFilterProxy` 하나가 `springSecurityFilterChain`이라는 이름으로 등록되고, 이 필터는 같은 이름의 스프링 빈인 `FilterChainProxy`에 요청을 위임합니다. `FilterChainProxy`는 등록된 `SecurityFilterChain` 중 요청에 맞는 첫 번째 체인을 골라 그 체인의 보안 필터들(CSRF, 인증, 인가 등)을 순서대로 실행하고, 통과하면 원래 서블릿 필터 체인으로 돌아가 `DispatcherServlet`에 도달합니다. 그래서 보안 검사는 컨트롤러보다 먼저 끝납니다.
>
> ↳ **꼬리 질문**: 왜 `DelegatingFilterProxy`가 필요하죠? → 서블릿 컨테이너는 스프링 빈을 모르고, 필터 등록 시점이 스프링 컨텍스트 준비보다 이를 수 있습니다. 대리 필터는 빈 이름만 들고 있다가 첫 요청 때 컨텍스트에서 빈을 찾아 위임해, 보안 필터가 DI를 받는 빈으로 동작할 수 있게 합니다.
> ↳ **꼬리 질문**: `FilterChainProxy`가 체인 선택 외에 하는 일은? → `HttpFirewall`로 수상한 요청을 거절하고, `finally`에서 `SecurityContextHolder`를 항상 비우며, 관측성 데코레이터를 적용합니다.

> [!question]- Q. `SecurityFilterChain`을 여러 개 두면 어떻게 동작하나요?
> `FilterChainProxy`가 `@Order` 순서대로 각 체인의 `matches(request)`를 확인해 **처음 맞는 체인 하나만** 실행합니다. 체인끼리 규칙이 합쳐지지 않습니다. 그래서 `securityMatcher`로 범위를 좁힌 체인을 앞에, 모든 요청을 받는 체인을 맨 뒤에 둬야 하고, 잘못 배치하면 시작 시 `UnreachableFilterChainException`이 납니다. 보통 API(토큰·무상태)와 웹(세션·폼)처럼 인증 방식이 다른 영역별로 나눕니다.
>
> ↳ **꼬리 질문**: `securityMatcher`와 `requestMatchers`의 차이는? → 전자는 체인이 맡을 요청을 정하고, 후자는 체인 안에서 경로별 인가 규칙을 정합니다.

> [!question]- Q. 시큐리티 필터에서 난 예외를 `@ControllerAdvice`로 처리할 수 없는 이유는?
> 시큐리티 필터는 `DispatcherServlet`보다 앞에서 실행되는 서블릿 필터이고, `@ControllerAdvice`는 `DispatcherServlet` 안의 `HandlerExceptionResolver`가 처리합니다. 인증·인가 예외는 요청이 디스패처에 도달하기 전에 `ExceptionTranslationFilter`가 `AuthenticationEntryPoint`·`AccessDeniedHandler`로 처리합니다. 응답 형식을 바꾸려면 이 두 컴포넌트를 커스터마이즈합니다.
>
> ↳ **꼬리 질문**: 그럼 `@PreAuthorize`로 거부된 경우는? → 메서드 보안은 컨트롤러 호출 중에 `AccessDeniedException`을 던지므로 `@ControllerAdvice`가 먼저 잡을 수 있습니다. 그걸 잡아 버리면 시큐리티의 403 처리가 동작하지 않으니 주의해야 합니다([[12-07_보안_예외_처리|12-07]]).

> [!question]- Q. 스프링 시큐리티 동작을 디버깅하는 방법은?
> `logging.level.org.springframework.security=DEBUG`로 시작 시 체인별 필터 목록과 요청별 `Securing`/`Secured` 로그를 보고, `TRACE`로 체인 매칭 시도와 필터 하나하나의 실행을 봅니다. 개발 환경에서는 `@EnableWebSecurity(debug = true)`로 요청 정보와 적용된 필터 목록을 출력할 수 있지만, 헤더까지 찍히므로 운영에서는 절대 켜지 않습니다.

---

## ✅ 셀프 체크

- [ ] 스프링 시큐리티가 MVC 인터셉터가 아닌 서블릿 필터로 동작하는 이유를 두 가지 이상 말할 수 있다
- [ ] `DelegatingFilterProxy` → `FilterChainProxy` → `SecurityFilterChain` 구조를 그림으로 그리고 각자의 책임을 설명할 수 있다
- [ ] 체인이 여러 개일 때 주어진 요청을 어느 체인이 맡는지 예측하고, `@Order`를 올바르게 매길 수 있다
- [ ] `DEBUG`·`TRACE` 로그와 `debug = true`로 어떤 체인과 필터가 실행됐는지 확인할 수 있다

## 📚 참고 자료

- [Spring Security Reference — Servlet Architecture](https://docs.spring.io/spring-security/reference/servlet/architecture.html) — `DelegatingFilterProxy`, `FilterChainProxy`, `SecurityFilterChain`, 다중 체인, 로깅 — 7.1.1 태그 문서 원문(`servlet/architecture.adoc`)으로 확인 2026-11-05
- [Spring Boot Reference — Security](https://docs.spring.io/spring-boot/reference/web/spring-security.html) — 필터 등록과 순서
- 소스 대조: `spring-web` 7.0.9 — `DelegatingFilterProxy`, `OncePerRequestFilter`, `ServletRequestPathFilter` / `spring-security-web` 7.1.1 — `FilterChainProxy`, `SecurityFilterChain`, `DefaultSecurityFilterChain`, `StrictHttpFirewall`, `debug.DebugFilter` / `spring-security-config` 7.1.1 — `WebSecurityConfiguration`(`springSecurityFilterChain`, `CompositeFilterChainProxy`), `WebSecurity#performBuild`, `WebSecurityFilterChainValidator` / `spring-boot-security` 4.1.1 — `SecurityFilterAutoConfiguration`, `SecurityFilterProperties`
- 실행 확인: 두 체인 구조 테스트 `Ch1203Test` (Boot 4.1.1 · Security 7.1.1, JDK 21, `mvn test`)

---

⬅️ 이전: [[12-02_웹_공격의_이해|12-02 웹 공격의 이해]] · 🗺 [[12-00_시큐리티_아키텍처_개요|파트 지도]] · ➡️ 다음: [[12-04_보안_필터_체인_해부|12-04 보안 필터 체인 해부]]
