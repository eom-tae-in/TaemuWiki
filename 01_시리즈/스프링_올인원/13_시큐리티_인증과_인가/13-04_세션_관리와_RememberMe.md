---
id: "13-04"
title: "세션 관리와 Remember-Me"
part: "13 Spring Security ② 인증과 인가"
track: "시큐리티"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-11-11
versions: "Spring Security 7.1 · Spring Boot 4.1"
tags: [spring, spring/security]
---

# 13-04. 세션 관리와 Remember-Me

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 로그인 상태를 안전하게 유지하려면?
>
> 이 장을 마치면,
> - 세션 생성 정책 네 가지(`ALWAYS`·`IF_REQUIRED`·`NEVER`·`STATELESS`)의 차이를 **설명하고 고를 수 있어요**
> - 세션 고정 보호 전략과 **동시 세션 제어**(한 계정 N대)를 **설정할 수 있어요**
> - 세션 만료·타임아웃과 그때의 사용자 경험을 **설계할 수 있어요**
> - Remember-Me의 **해시 토큰 방식과 영구 토큰 방식**을 비교하고, 민감 기능에서 **재로그인을 요구할 수 있어요**
> - 세션 쿠키의 `HttpOnly`·`Secure`·`SameSite`를 **알맞게 설정할 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[13-03_폼_로그인과_로그아웃|13-03 폼 로그인]], [[12-02_웹_공격의_이해|12-02 세션 고정·하이재킹]] · 📌 기준 Spring Security 7.1 · Boot 4.1 (확인 2026-11-11)

> **한 줄 요약**: 로그인 상태는 **세션**(서버 메모리 + `JSESSIONID` 쿠키)에 살고, 스프링 시큐리티는 그 세션을 **언제 만들지**(생성 정책), **로그인 때 ID를 바꿀지**(고정 보호), **한 계정에 몇 개 허용할지**(동시 세션)로 다뤄요. 세션이 끝난 뒤에도 로그인을 이어 주는 **Remember-Me**는 편리한 만큼 **"완전한 인증이 아님"**으로 취급해 민감한 기능 앞에서는 다시 로그인하게 해요.

🗺 **지금 어디쯤?** `시큐리티` › `13 Spring Security ② 인증과 인가` › **세션 관리와 Remember-Me** — 앞 장에서 로그인과 로그아웃이 세션을 만들고 지우는 과정을 봤어요. 이 장에서는 그 **사이**, 로그인 상태를 지키는 법을 보고, 다음 장에서는 서버가 여러 대일 때 세션을 **공유**하는 Spring Session을 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **HTTP 세션** | 서버가 사용자별로 들고 있는 **보관함**. 브라우저는 그 번호(`JSESSIONID` 쿠키)만 가져요 ([[01-10_서블릿과_서블릿_컨테이너\|01-10]]) |
| **세션 생성 정책** | 스프링 시큐리티가 세션을 **만들어도 되는지·써도 되는지** 정하는 규칙 |
| **세션 타임아웃** | 마지막 요청 뒤 **아무 요청이 없으면** 세션을 버리는 시간. Boot 기본 30분 |
| **동시 세션 제어** | 한 계정이 동시에 가질 수 있는 **세션 수**를 제한하는 기능 |
| **`SessionRegistry`** | "누가 어떤 세션을 갖고 있나"를 기억하는 **명부**. 동시 세션 제어가 써요 |
| **Remember-Me** | 세션이 끝나도 **쿠키**로 다시 로그인시켜 주는 "로그인 유지" 기능 |
| **완전한 인증(fully authenticated)** | 이번 접속에서 **직접 자격 증명을 입력**한 상태. remember-me·익명은 아니에요 |
| **쿠키 속성** | `HttpOnly`(JS 접근 금지) · `Secure`(HTTPS만) · `SameSite`(다른 사이트 요청에 안 실음) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 앱을 운영하며 세션 관련 민원이 쌓였어요.

- **"공용 PC에서 로그인했는데 다음 사람이 내 계정을 쓰고 있었어요."** 세션이 영원히 살아 있었고, 로그아웃을 잊은 손님의 세션을 다음 사람이 그대로 이어 썼어요.
- **"계정 하나를 직원 다섯이 같이 써요."** 매장 관리자 계정을 공유하니 누가 무슨 일을 했는지 감사 로그로 알 수 없었어요.
- **"매번 로그인하기 귀찮아요."** 세션 타임아웃을 30분으로 줄이자 단골손님들이 불평했어요.
- **"API 서버 메모리가 계속 늘어요."** 모바일 앱이 부르는 무상태 API인데도 요청마다 세션이 만들어져 쌓였어요.

편의(오래 유지)와 안전(빨리 끊기)은 서로 당겨요. 스프링 시큐리티는 이 줄다리기를 **설정으로** 조절하게 해요. 세션을 **안 만들 곳은 안 만들고**(생성 정책), 로그인 순간 **번호를 바꾸고**(고정 보호), **동시 사용을 제한하고**(동시 세션), 오래 유지하고 싶은 손님에겐 **별도의 약한 증표**(Remember-Me)를 주되 중요한 일에는 **다시 확인**해요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> - **세션** = 손님에게 맡긴 **보관함 번호표**. 번호표만 보여 주면 보관함(로그인 상태)을 쓸 수 있어요.
> - **세션 생성 정책** = 보관함을 **언제 열어 줄지** 규칙. "모든 손님에게"(ALWAYS), "필요한 손님에게만"(IF_REQUIRED), "이미 있는 손님만 쓰게"(NEVER), "보관함 없는 테이크아웃 전용 창구"(STATELESS).
> - **세션 고정 보호** = 로그인하는 순간 **새 번호표로 바꿔 주기**. 누가 미리 번호를 엿봤어도 소용없어요.
> - **동시 세션 제어** = 회원 한 명당 **보관함 한 개**. 새로 받으면 예전 보관함은 비워져요(또는 새로 못 받게 막아요).
> - **세션 타임아웃** = 30분 동안 아무도 안 찾은 보관함은 **비우기**.
> - **Remember-Me** = "다음에도 바로 들어오세요" **단골 카드**. 보관함이 비워져도 카드로 다시 들어올 수 있어요. 하지만 **금고실**(비밀번호 변경·결제 수단 등록)에선 신분증을 다시 보여 줘야 해요.
>
> **비유와 실제가 다른 점**: 진짜 단골 카드는 사진이 붙어 있지만, Remember-Me 쿠키는 **훔치면 그대로 쓸 수 있는** 문자열이에요. 그래서 유효 기간을 두고, 비밀번호가 바뀌면 무효가 되게 하고(해시 방식), 도난을 감지하게 하고(영구 토큰 방식), 민감한 기능엔 쓰지 못하게 해요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 세션 생성 정책 — 만들까, 쓸까

| 정책 | 스프링 시큐리티가 세션을 **만드나** | 있는 세션에서 컨텍스트를 **읽나** | 쓰는 곳 |
|---|:-:|:-:|---|
| `ALWAYS` | 항상 | 예 | 모든 요청에 세션이 필요한 레거시 앱 (드묾) |
| **`IF_REQUIRED`** (기본) | **필요할 때만** (로그인 성공, 요청 저장 등) | 예 | 일반 웹 앱 |
| `NEVER` | 안 만듦 | 예 (다른 누군가 만든 세션이면) | 세션은 다른 계층이 관리 |
| `STATELESS` | 안 만듦 | **아니요** | JWT·Basic 같은 무상태 API |

주의할 점이 둘 있어요. 첫째, 이 정책은 **스프링 시큐리티의** 행동만 바꿔요. 내 컨트롤러가 `request.getSession()`을 부르거나 JSP·Thymeleaf가 세션을 쓰면 세션은 **만들어져요**. `NEVER`인데 세션이 생긴다면 대개 이 경우예요. 둘째, `STATELESS`는 "세션에 저장하지 않는다"는 뜻이라, 폼 로그인처럼 **세션이 있어야 하는 기능**과 함께 쓰면 로그인해도 다음 요청에서 풀려요.

```java
.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))   // API 체인
```

### 4.2 세션 고정 보호 — 로그인 순간 번호 바꾸기

[[12-02_웹_공격의_이해|12-02]]에서 본 세션 고정 공격을 막는 전략이에요. 로그인 성공 때 `SessionAuthenticationStrategy`가 실행해요.

| 전략 (`sessionFixation(f -> f.…)`) | 동작 | 비고 |
|---|---|---|
| **`changeSessionId()`** (기본) | 같은 세션을 두고 **ID만 교체** (서블릿 3.1 `changeSessionId()`) | 빠르고 속성 유지 |
| `migrateSession()` | **새 세션**을 만들고 속성을 **모두 복사** | 옛 서블릿 컨테이너용 |
| `newSession()` | 새 세션을 만들고 **스프링 시큐리티 속성만** 복사 | 로그인 전 데이터를 버리고 싶을 때 |
| `none()` | 아무것도 안 함 | **쓰지 마세요** |

[[13-03_폼_로그인과_로그아웃|13-03]]의 실행 결과에서 로그인 전후 세션 ID가 1 → 2로 바뀐 게 기본 전략이에요.

### 4.3 동시 세션 제어 — 한 계정에 몇 대까지

```java
.sessionManagement(s -> s
    .maximumSessions(1)                     // ① 한 계정 1세션
    .maxSessionsPreventsLogin(false)        // ② 기본: 새 로그인이 이기고 옛 세션 만료
    .expiredUrl("/login?expired"))          // ③ 만료된 세션이 다음에 오면 보낼 곳
```

```java
@Bean
HttpSessionEventPublisher httpSessionEventPublisher() {   // ④ 필수에 가까움
    return new HttpSessionEventPublisher();
}
```

| 설정 | 새 로그인이 한도를 넘으면 |
|---|---|
| `maxSessionsPreventsLogin(false)` (기본) | 새 로그인 **성공**, 가장 오래 안 쓴 세션이 **만료 표시**됨. 그 세션의 다음 요청은 `ConcurrentSessionFilter`가 막아요 |
| `maxSessionsPreventsLogin(true)` | 새 로그인이 **실패**(`SessionAuthenticationException: Maximum sessions of 1 for this principal exceeded`) |

④ `SessionRegistry`는 세션이 **사라진 것**(타임아웃·로그아웃)을 서블릿 컨테이너의 세션 이벤트로 알아요. `HttpSessionEventPublisher`가 그 이벤트를 스프링 이벤트로 바꿔 전달해요. 이게 없으면 타임아웃된 세션이 명부에 **남아서**, `maxSessionsPreventsLogin(true)`일 때 사용자가 **영영 로그인하지 못하는** 사고가 나요(함정 2).

6.5부터는 사용자마다 한도를 다르게 줄 수 있어요. `maximumSessions(SessionLimit)`은 `Authentication`을 받아 숫자를 돌려주는 함수예요.

```java
.maximumSessions(auth -> auth.getAuthorities().stream()
        .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")) ? 1 : 3)    // 관리자 1대, 회원 3대 (-1이면 무제한)
```

**서버가 여러 대**라면 기본 `SessionRegistryImpl`(메모리)로는 다른 서버의 세션을 몰라요. Spring Session의 `SpringSessionBackedSessionRegistry`를 써야 해요([[13-05_Spring_Session|13-05]]).

### 4.4 세션 만료와 타임아웃

| 설정 | 뜻 |
|---|---|
| `server.servlet.session.timeout=30m` (Boot, 기본 30분) | 마지막 요청 후 이 시간 동안 요청이 없으면 컨테이너가 세션을 버림 |
| `sessionManagement(s -> s.invalidSessionUrl("/login?timeout"))` | **유효하지 않은 세션 ID**로 요청이 오면(타임아웃 뒤 등) 보낼 곳 |
| `expiredUrl(…)` / `expiredSessionStrategy(…)` | **동시 세션 제어로 만료된** 세션이 오면 보낼 곳·응답 |

타임아웃과 동시 세션 만료는 **다른 사건**이에요. 타임아웃은 세션이 **사라진** 것이라 다음 요청은 그냥 익명이 되고(진입점 → 로그인 페이지, [[12-07_보안_예외_처리|12-07]]), 동시 세션 만료는 세션이 **살아 있지만 "만료" 표시**가 된 것이라 `ConcurrentSessionFilter`가 별도 응답을 해요. 5.1에서 기본 응답(200 + 안내 문구)을 직접 봐요. 화면 앱이라면 `expiredUrl`로 친절한 페이지를 보여 주는 게 좋아요.

### 4.5 Remember-Me — 두 가지 방식

로그인 폼에 `name="remember-me"` 체크박스가 체크돼 있으면, 로그인 성공 때 `remember-me` 쿠키(기본 **2주**, `HttpOnly`)를 줘요. 세션이 없는 요청이 오면 `RememberMeAuthenticationFilter`가 이 쿠키로 **다시 인증**해요.

| | 해시 토큰 (`TokenBasedRememberMeServices`, 기본) | 영구 토큰 (`PersistentTokenBasedRememberMeServices`) |
|---|---|---|
| 쿠키 내용 | `base64(아이디:만료시각:알고리즘:서명)` | `base64(시리즈:토큰)` — 무작위 값 |
| 서명·검증 | `SHA-256(아이디:만료:비밀번호해시:키)` — 7.x 기본 SHA-256 | DB `persistent_logins` 테이블의 값과 비교 |
| 서버 저장 | 없음 | 있음 (시리즈별 한 줄) |
| 비밀번호 변경 시 | **자동 무효** (서명에 비밀번호 해시가 들어가서) | 별도 처리 필요 (해당 사용자 토큰 삭제) |
| 도난 감지 | 못 함 — 만료까지 유효 | **함** — 쓸 때마다 토큰을 바꾸고, 옛 토큰이 다시 오면 도난으로 보고 그 시리즈 전부 삭제 (`CookieTheftException`) |
| 개별 기기 로그아웃 | 어려움 | 시리즈 단위로 가능 |
| 단점 | 쿠키에 아이디가 보임 | DB 필요, 탭 여러 개가 동시에 토큰을 갱신하면 오탐 가능 |

**키(`key`)**는 서명용 비밀값이에요. 지정하지 않으면 시작할 때마다 무작위로 만들어져 **재배포하면 모든 remember-me가 무효**가 돼요. 서버가 여러 대면 서로 다른 키라 서버를 옮겨 다닐 때 풀려요. 운영에서는 비밀 저장소의 고정 키를 넣어요.

### 4.6 "완전한 인증"과 재로그인 요구

remember-me로 들어온 사용자는 `RememberMeAuthenticationToken`을 가져요. 인증된 건 맞지만 **이번에 비밀번호를 친 건 아니에요**. 쿠키를 훔친 사람일 수도 있죠. 그래서 인가 규칙에 두 단계가 있어요.

| 규칙 | 익명 | remember-me | 이번에 로그인 |
|---|:-:|:-:|:-:|
| `authenticated()` | ❌ | ✅ | ✅ |
| `fullyAuthenticated()` | ❌ | ❌ → **로그인 페이지로** | ✅ |
| `rememberMe()` | ❌ | ✅ | ❌ |

`fullyAuthenticated()`에서 거부된 remember-me 사용자는 403이 아니라 **진입점(로그인 페이지)**으로 가요. `ExceptionTranslationFilter`가 remember-me를 익명과 같은 취급("인증 부족")을 하거든요([[12-07_보안_예외_처리|12-07]] 4.1). 비밀번호 변경, 결제 수단 등록, 주소 변경 같은 곳에 걸어 둬요.

### 4.7 쿠키 보안 속성

| 속성 | 막는 것 | 세션 쿠키 설정 (Boot) | remember-me 쿠키 |
|---|---|---|---|
| `HttpOnly` | XSS로 쿠키 읽기 | 톰캣 기본 켜짐 (`server.servlet.session.cookie.http-only`) | 항상 켜짐 |
| `Secure` | HTTP 도청 | `server.servlet.session.cookie.secure=true` | 요청이 HTTPS면 자동 (`useSecureCookie`로 강제) |
| `SameSite` | CSRF (다른 사이트 POST에 쿠키 안 실음) | `server.servlet.session.cookie.same-site=lax` | 컨테이너 기본값을 따름 |
| `Max-Age` | — | 없음 (브라우저 닫으면 삭제) | 2주 (`tokenValiditySeconds`) |

앱이 로드 밸런서 뒤에서 HTTP로 받는다면 `request.isSecure()`가 거짓이라 remember-me 쿠키에 `Secure`가 안 붙어요. `server.forward-headers-strategy=framework`(또는 `native`)로 `X-Forwarded-Proto`를 반영하거나 `useSecureCookie(true)`로 강제해요.

---

## 5. 🟡 코드로 보기

> 아래 코드는 Boot 4.1 프로젝트를 가정하고 `import`는 생략했어요.

### 5.1 Remember-Me와 동시 세션 — 실행해 보기

```java
@Bean
SecurityFilterChain chain(HttpSecurity http) throws Exception {
    http.authorizeHttpRequests(a -> a
            .requestMatchers("/account/**").fullyAuthenticated()                      // ①
            .anyRequest().authenticated())
        .formLogin(Customizer.withDefaults())
        .rememberMe(r -> r.key("spring-cafe-remember-me-key"))                        // ②
        .sessionManagement(s -> s.maximumSessions(1));                                // ③
    return http.build();
}

@Bean HttpSessionEventPublisher httpSessionEventPublisher() { return new HttpSessionEventPublisher(); }
```

```java
// 테스트 시나리오 (MockMvc)
MockHttpSession pc = new MockHttpSession();
MvcResult login = mvc.perform(post("/login").session(pc).with(csrf())
        .param("username", "taein").param("password", "coffee1234").param("remember-me", "on")).andReturn();
Cookie rm = login.getResponse().getCookie("remember-me");
mvc.perform(get("/orders").cookie(rm));                       // 세션 없이 쿠키만
mvc.perform(get("/account/password").cookie(rm));
MockHttpSession phone = new MockHttpSession();                 // 다른 기기에서 다시 로그인
mvc.perform(post("/login").session(phone).with(csrf()).param("username", "taein").param("password", "coffee1234"));
mvc.perform(get("/orders").session(pcSession));                // 예전 PC 세션
mvc.perform(get("/orders").session(phone));

// 출력 (Boot 4.1.1 · Security 7.1.1):
// ① 로그인 → 302  쿠키 maxAge=1209600 httpOnly=true
// ① 쿠키 디코딩 = taein:1795570804837:SHA256:e6727dfb9007…
// ② 쿠키만으로 GET /orders           → 200 주문 목록
// ② 쿠키만으로 GET /account/password → 302 Location=/login
// ③ PC 세션으로 GET /orders  → 200 body=This session has been expired (possibly due to multiple concurrent logins being attempted as the same user).
// ③ 폰 세션으로 GET /orders  → 200 주문 목록
```

① 비밀번호 변경 같은 민감 경로는 `fullyAuthenticated()`예요.
② 키를 고정했어요. 실무에선 하드코딩 대신 환경 변수·비밀 저장소로 넣어요.
③ 한 계정 1세션이에요.

결과를 읽어 볼게요.

- **쿠키 내용**: `아이디:만료시각(밀리초):SHA256:서명` — 4.5 표의 해시 토큰 형식 그대로예요. `1209600`초 = 14일, `HttpOnly`도 붙었어요. 아이디가 base64로만 감싸여 있어 **누구나 읽을 수 있다**는 점도 확인돼요.
- **쿠키만으로**: 세션이 없어도 `/orders`는 200 — `RememberMeAuthenticationFilter`가 다시 인증했어요. 하지만 `/account/password`는 **로그인 페이지로** 보냈어요(4.6).
- **동시 세션**: 폰에서 로그인하자 PC 세션이 만료됐고, PC의 다음 요청에 `ConcurrentSessionFilter`의 기본 안내 문구가 나갔어요. 기본 응답은 **상태 코드 200에 텍스트 본문**이라 화면 앱이라면 `expiredUrl("/login?expired")`로 바꾸는 게 좋아요.

### 5.2 ☕ Spring Café 실무 — 웹·API 체인별 세션 정책

```java
@Bean @Order(1)
SecurityFilterChain apiChain(HttpSecurity http) throws Exception {
    http.securityMatcher("/api/**")
        .authorizeHttpRequests(a -> a.anyRequest().authenticated())
        .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()))
        .csrf(c -> c.disable())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));   // ① API는 세션 없음
    return http.build();
}

@Bean @Order(2)
SecurityFilterChain webChain(HttpSecurity http, PersistentTokenRepository tokenRepository,
                             @Value("${cafe.security.remember-me-key}") String rememberMeKey) throws Exception {
    http.authorizeHttpRequests(a -> a
            .requestMatchers("/", "/menus/**", "/login").permitAll()
            .requestMatchers("/account/**", "/payments/methods/**").fullyAuthenticated()   // ② 금고실
            .requestMatchers("/admin/**").hasRole("ADMIN")
            .anyRequest().authenticated())
        .formLogin(f -> f.loginPage("/login"))
        .rememberMe(r -> r
            .key(rememberMeKey)
            .tokenRepository(tokenRepository)                                             // ③ 영구 토큰 방식
            .tokenValiditySeconds((int) Duration.ofDays(30).toSeconds())
            .useSecureCookie(true))
        .sessionManagement(s -> s
            .invalidSessionUrl("/login?timeout")                                          // ④
            .maximumSessions(auth -> isAdmin(auth) ? 1 : 3)                              // ⑤ 6.5+
            .expiredUrl("/login?expired"));
    return http.build();
}

@Bean
PersistentTokenRepository persistentTokenRepository(DataSource dataSource) {
    JdbcTokenRepositoryImpl repo = new JdbcTokenRepositoryImpl();
    repo.setDataSource(dataSource);                       // 테이블은 Flyway로 미리 생성 (아래)
    return repo;
}

@Bean HttpSessionEventPublisher httpSessionEventPublisher() { return new HttpSessionEventPublisher(); }

private static boolean isAdmin(Authentication auth) {
    return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
}
```

```sql
-- V7__remember_me.sql (JdbcTokenRepositoryImpl.CREATE_TABLE_SQL과 같은 구조)
create table persistent_logins (
    username  varchar(64) not null,
    series    varchar(64) primary key,
    token     varchar(64) not null,
    last_used timestamp   not null
);
```

```properties
server.servlet.session.timeout=30m
server.servlet.session.cookie.secure=true
server.servlet.session.cookie.same-site=lax
server.forward-headers-strategy=framework        # 로드 밸런서 뒤에서 HTTPS 인식
```

① API는 JWT로 매번 인증하니 세션을 만들지 않아요. 메모리가 쌓이던 민원이 해결돼요.
② 비밀번호·결제 수단 화면은 remember-me로는 못 들어가요.
③ 30일짜리 로그인 유지라 **도난 감지**가 되는 영구 토큰 방식을 골랐어요. 비밀번호를 바꾸면 `tokenRepository.removeUserTokens(username)`을 불러 모든 기기의 로그인 유지를 끊어요.
④ 타임아웃 뒤 첫 요청에 "오래 사용하지 않아 로그아웃됐어요" 안내를 보여 줄 수 있어요.
⑤ 관리자 계정은 공유를 막으려 1대, 손님은 폰·PC·태블릿 3대까지 허용해요.

> [!example] 🧪 직접 해보기
> 1. 5.1에서 `HttpSessionEventPublisher` 빈을 지우고 `maxSessionsPreventsLogin(true)`로 바꾼 뒤, 로그인 → `session.invalidate()`(로그아웃 대신 세션만 버림) → 다시 로그인해 보세요. 실제 서버라면 명부에 남은 세션 때문에 두 번째 로그인이 막혀요(함정 2).
> 2. 5.1에서 키를 지정하지 않고 앱을 두 번 띄워 보세요. 첫 실행 때 받은 remember-me 쿠키가 두 번째 실행에선 통하지 않아요(4.5).
> 3. 영구 토큰 방식에서 remember-me 쿠키를 복사해 두고, 한 번 사용한 뒤(토큰 교체) 복사본을 다시 보내 보세요. `CookieTheftException`이 나고 그 시리즈가 지워져요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`STATELESS`로 하면 세션이 절대 안 만들어진다"
> **왜 그렇게 생각하기 쉬울까?** 이름이 "상태 없음"이라 앱 전체가 무상태가 될 것 같아요.
> ✅ **사실**: 생성 정책은 **스프링 시큐리티의** 행동만 정해요. 자바독도 `STATELESS`를 "스프링 시큐리티는 `HttpSession`을 만들지 않고, `SecurityContext`를 얻는 데 쓰지도 않는다"고 적어요. 컨트롤러·뷰·다른 라이브러리가 `getSession()`을 부르면 세션은 생겨요. 진짜 무상태를 원하면 그런 코드가 없는지도 확인해요.

> [!failure] ❌ 오해 2: "Remember-Me로 들어온 사용자는 로그인한 사용자와 똑같다"
> **왜 그렇게 생각하기 쉬울까?** 화면에서 보기엔 둘 다 "로그인됨"이고 `authenticated()`도 통과해요.
> ✅ **사실**: remember-me는 `RememberMeAuthenticationToken`이라 `fullyAuthenticated()`를 통과하지 못하고, 거부되면 로그인 페이지로 가요(5.1 ②). 쿠키 도난 가능성 때문에 의도적으로 **한 단계 낮은 신뢰**로 취급해요. 민감한 기능에는 `fullyAuthenticated()`를 걸어야 그 차이가 의미를 가져요.

> [!failure] ❌ 오해 3: "세션 타임아웃을 늘리면 Remember-Me가 필요 없다"
> **왜 그렇게 생각하기 쉬울까?** 둘 다 "로그인 유지"니까 하나로 충분해 보여요.
> ✅ **사실**: 세션은 **서버 메모리**를 차지해요. 타임아웃 2주면 2주 동안 모든 방문자의 세션이 쌓이고, 세션 하이재킹에 노출되는 창도 길어져요. Remember-Me는 서버에 거의 아무것도 남기지 않고(해시 방식) 민감 기능에서 재인증을 강제할 수 있어요. 세션은 짧게, 로그인 유지는 remember-me로 나누는 게 정석이에요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `STATELESS` 체인에 폼 로그인을 넣었다
> **증상**: 로그인 성공 리다이렉트까지는 되는데, 다음 페이지에서 다시 로그인 화면이 떠요.
> **원인**: `STATELESS`는 세션에 컨텍스트를 저장하지도 읽지도 않아요. 폼 로그인의 결과가 다음 요청까지 이어질 수 없어요.
> **해결**: 세션이 필요한 웹 화면과 무상태 API를 **다른 체인**으로 나눠요(5.2). 무상태 체인에는 매 요청 인증(JWT·Basic)만 둬요.

> [!warning] ⚠️ 함정 2: 동시 세션 제어에 `HttpSessionEventPublisher`를 빠뜨렸다
> **증상**: `maxSessionsPreventsLogin(true)`로 설정했더니, 브라우저를 닫고 다음 날 오면 "최대 세션 초과"로 로그인이 안 돼요.
> **원인**: 세션이 타임아웃으로 사라졌는데 `SessionRegistry`는 그 사실을 몰라 **여전히 1개 사용 중**으로 알아요. 세션 종료 이벤트를 전달해 줄 `HttpSessionEventPublisher`가 없었어요.
> **해결**: `HttpSessionEventPublisher` 빈을 등록해요. 서버가 여러 대면 Spring Session 기반 레지스트리를 써요([[13-05_Spring_Session|13-05]]). 사용자 경험상 `maxSessionsPreventsLogin(false)`(옛 세션 만료)가 덜 위험한 기본 선택이에요.

> [!warning] ⚠️ 함정 3: Remember-Me 키를 지정하지 않았다
> **증상**: 배포할 때마다, 또는 서버를 옮겨 다닐 때마다 "로그인 유지"가 풀려요.
> **원인**: 키를 안 주면 실행마다 무작위 키가 생겨요. 다른 키로 만든 서명은 검증에 실패해요.
> **해결**: 모든 서버가 같은 **고정 키**를 비밀 저장소에서 받게 해요. 키가 유출됐다면 키를 바꾸면 모든 해시 토큰이 한 번에 무효가 돼요(일종의 전체 로그아웃).

**베스트 프랙티스**

- **세션은 짧게(15~30분), 로그인 유지는 remember-me로, 민감 기능은 `fullyAuthenticated()`로.**
- **비밀번호 변경·계정 잠금 시 모든 기기 로그아웃** — 영구 토큰 삭제 + `SessionRegistry`로 세션 만료(`sessionInformation.expireNow()`).
- **쿠키는 `Secure`·`HttpOnly`·`SameSite=Lax`** — 로드 밸런서 뒤라면 forwarded 헤더 설정까지.
- **무상태 API 체인은 `STATELESS`** — 세션 생성 비용과 메모리를 아껴요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Security 7.1.1 소스**로 확인해 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — 생성 정책과 세션 전략이 조립되는 곳 (펼치기)
> - `SessionCreationPolicy`(`@since 3.1`) 자바독: `ALWAYS` "항상 만든다", `NEVER` "만들지 않지만 있으면 쓴다", `IF_REQUIRED` "필요할 때만 만든다", `STATELESS` "만들지 않고 `SecurityContext`를 얻는 데 쓰지도 않는다".
> - `SessionManagementConfigurer`는 정책을 공유 객체로 올려 다른 설정자(`SecurityContextConfigurer`, `RequestCacheConfigurer` 등)가 참조하게 하고, `STATELESS`면 세션 대신 요청 속성 저장소·`NullRequestCache` 쪽으로 기울어요.
> - 로그인 성공 시 실행되는 `SessionAuthenticationStrategy`는 여러 전략을 묶은 `CompositeSessionAuthenticationStrategy`예요. 동시 세션 제어가 켜지면 `ConcurrentSessionControlAuthenticationStrategy`(한도 검사) → 세션 고정 전략(기본 `ChangeSessionIdAuthenticationStrategy`) → `RegisterSessionAuthenticationStrategy`(명부 등록) 순서로 묶이고, CSRF가 켜져 있으면 `CsrfAuthenticationStrategy`(토큰 교체)도 들어가요.
>
> 📁 `spring-security-config/.../http/SessionCreationPolicy.java`, `.../configurers/SessionManagementConfigurer.java` / `spring-security-web/.../authentication/session/*`

> [!info]- 🔬 소스 코드로 확인 2 — 동시 세션 제어 (펼치기)
> - `ConcurrentSessionControlAuthenticationStrategy#onAuthentication()`: 명부에서 이 사용자의 세션 목록을 가져와 `SessionLimit`(6.5+, `Function<Authentication, Integer>`, `-1`이면 무제한)과 비교 → 초과면 `allowableSessionsExceeded()`: `exceptionIfMaximumExceeded`(= `maxSessionsPreventsLogin`)가 참이면 `SessionAuthenticationException("Maximum sessions of {0} for this principal exceeded")`, 아니면 **마지막 요청 시각이 가장 오래된** 세션부터 `expireNow()`.
> - `ConcurrentSessionFilter`: 요청의 세션 정보를 명부에서 찾아 `isExpired()`면 로그아웃 핸들러를 실행하고 `SessionInformationExpiredStrategy`에 응답을 맡겨요. 기본 전략은 본문에 `"This session has been expired (possibly due to multiple concurrent logins being attempted as the same user)."`를 쓰고, `expiredUrl`이 있으면 리다이렉트 전략을 써요. 만료가 아니면 `refreshLastRequest()`로 마지막 요청 시각을 갱신해요.
> - `SessionManagementConfigurer#getSessionRegistry()`: `SessionRegistry` 빈이 있으면 그것, 없으면 `new SessionRegistryImpl()`을 만들어 `DelegatingApplicationListener`에 등록해요. 이 리스너가 받는 `SessionDestroyedEvent`의 출처가 `HttpSessionEventPublisher`예요.
>
> 📁 `spring-security-web/.../authentication/session/ConcurrentSessionControlAuthenticationStrategy.java`, `SessionLimit.java`, `.../session/ConcurrentSessionFilter.java`, `HttpSessionEventPublisher.java` / `spring-security-core/.../session/SessionRegistryImpl.java`

> [!info]- 🔬 소스 코드로 확인 3 — Remember-Me 서비스 (펼치기)
> - `AbstractRememberMeServices`: `SPRING_SECURITY_REMEMBER_ME_COOKIE_KEY = "remember-me"`, `DEFAULT_PARAMETER = "remember-me"`, `TWO_WEEKS_S = 1209600`. 쿠키는 `setHttpOnly(true)`, `Secure`는 `useSecureCookie`가 없으면 `request.isSecure()`를 따라요.
> - `TokenBasedRememberMeServices`: 기본 인코딩·매칭 알고리즘 `RememberMeTokenAlgorithm.SHA256`(`MD5`도 선택 가능). 서명은 `makeTokenSignature()` = `hex(digest(username + ":" + expiry + ":" + password + ":" + key))`, 쿠키 값은 `[username, expiry, algorithm, signature]`를 `:`로 이어 base64. 검증 때 저장소에서 사용자를 다시 읽어 **현재 비밀번호 해시**로 서명을 다시 만들어 비교해요 — 비밀번호가 바뀌면 자동 무효인 이유예요.
> - `PersistentTokenBasedRememberMeServices`: 시리즈·토큰 각 16바이트 무작위(`DEFAULT_SERIES_LENGTH`, `DEFAULT_TOKEN_LENGTH`). `processAutoLoginCookie()`에서 시리즈로 찾은 토큰이 쿠키의 토큰과 다르면 그 사용자의 토큰을 **모두 지우고** `CookieTheftException("Invalid remember-me token (Series/token) mismatch. Implies previous cookie theft attack.")`. 맞으면 **새 토큰**으로 갱신해 쿠키를 다시 내려요.
> - `JdbcTokenRepositoryImpl.CREATE_TABLE_SQL = "create table persistent_logins (username varchar(64) not null, series varchar(64) primary key, token varchar(64) not null, last_used timestamp not null)"`.
>
> 📁 `spring-security-web/.../authentication/rememberme/*`

> [!info]- 🔬 설계 의도 — 왜 remember-me를 "약한 인증"으로 따로 둘까 (펼치기)
> - **신뢰의 단계**: 인증에는 강도가 있어요. 이번에 비밀번호를 입력한 것 > 오래된 쿠키로 들어온 것 > 익명. 스프링 시큐리티는 이걸 `AuthenticationTrustResolver`(`isAnonymous`, `isRememberMe`, `isFullyAuthenticated`)로 구분하고, 인가 규칙과 예외 번역이 모두 이 구분을 따라요.
> - **해시 방식의 단순함**: 서버 저장 없이 서명만으로 검증하니 확장이 쉬워요. 대신 개별 무효화가 어려운 대가를 비밀번호 해시를 서명에 넣어 "비밀번호 변경 = 전체 무효"로 일부 메웠어요.
> - **영구 토큰의 도난 감지**: "쓸 때마다 바뀌는 토큰"이라는 아이디어(Barry Jaspan의 개선된 지속 로그인 쿠키 제안)를 그대로 구현했어요. 정상 사용자와 도둑이 같은 시리즈를 쓰면 언젠가 한쪽이 옛 토큰을 내밀게 되고, 그 순간 감지돼요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | 2.x · 3.x | `SessionRegistry`, 동시 세션 제어, Remember-Me 두 방식, `SessionCreationPolicy`(3.1) | 기본 구조 |
> | 3.2 · 4.x | 세션 고정 기본 전략이 `changeSessionId()` (서블릿 3.1+) | 속성 복사 없는 ID 교체 |
> | 5.x | `HttpSessionEventPublisher`와 위임 리스너 연동 정리 | |
> | **6.0 (2022)** | 명시적 컨텍스트 저장, `SessionManagementFilter`가 기본 목록에서 빠지고 세션 전략은 인증 메커니즘이 직접 호출, `TokenBasedRememberMeServices` 기본 알고리즘 **SHA-256**(이전 MD5) | 요청마다 세션 확인 비용 제거, 약한 해시 퇴출 |
> | 6.3 · 6.5 | 리액티브 `SessionLimit`(6.3), 서블릿 `SessionLimit`으로 사용자별 동시 세션 한도(6.5) | 역할별 한도 |
> | 7.0 (2025-11) | JSpecify 널 표기, Lambda DSL만 | |
>
> MD5로 서명된 옛 remember-me 쿠키는 6.0+에서도 `matchingAlgorithm`으로 검증할 수 있게 해 두었다가(쿠키에 알고리즘 이름이 들어 있어요), 새로 발급할 때는 SHA-256을 써요. 쿠키 값의 `SHA256` 칸이 그 표시예요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 생성 정책: **IF_REQUIRED**(웹 기본) / **STATELESS**(API) — 시큐리티의 행동만 바꿔요.
> - 로그인 순간 **세션 ID 교체**(기본 `changeSessionId`), 동시 세션은 `maximumSessions` + **`HttpSessionEventPublisher`**.
> - 타임아웃(세션이 사라짐)과 동시 세션 만료(살아 있지만 만료 표시)는 다른 사건.
> - Remember-Me: **해시 토큰**(비밀번호 바뀌면 무효, 서버 저장 없음) vs **영구 토큰**(도난 감지, DB). **키는 고정**.
> - remember-me는 **완전한 인증이 아님** → 민감 기능은 `fullyAuthenticated()`.
> - 🔑 **한 문장 암기**: "**보관함은 짧게, 단골 카드는 길게, 금고실은 신분증으로.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[13-03_폼_로그인과_로그아웃|13-03 로그인·로그아웃]], [[12-02_웹_공격의_이해|12-02 세션 고정·하이재킹]], [[12-07_보안_예외_처리|12-07 remember-me의 거부 처리]]
- 이 장을 기반으로 하는 개념: [[13-05_Spring_Session|13-05 분산 세션·레지스트리]] → [[13-06_인가_아키텍처|13-06 fullyAuthenticated 규칙]] → [[13-10_다중_인증_MFA|13-10 단계 상승 인증]] → [[14-03_토큰_보안_실전|14-03 토큰 수명 관리]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** `rememberMe()`가 켜진 체인에서 규칙이 아래와 같아요. remember-me 쿠키만 가진(세션 없음) 사용자의 각 요청 결과는?

```java
.requestMatchers("/orders/**").authenticated()
.requestMatchers("/account/**").fullyAuthenticated()
.requestMatchers("/welcome-back").rememberMe()
.anyRequest().permitAll()
```
- (A) `GET /orders/1` (B) `GET /account/password` (C) `GET /welcome-back` (D) 방금 비밀번호로 로그인한 사용자의 `GET /welcome-back`

> [!success]- 정답과 해설
> (A) **200** — remember-me도 `authenticated()`는 통과해요.
> (B) **302 → `/login`** — `fullyAuthenticated()` 거부, remember-me는 "인증 부족"으로 진입점행.
> (C) **200** — `rememberMe()`는 remember-me 사용자**만** 허용해요.
> (D) **403** — 비밀번호로 로그인한 사용자는 remember-me 사용자가 아니에요. 완전히 인증된 사용자라 진입점이 아니라 접근 거부 핸들러로 가요.

**문제 2. (버그 찾기)** 매장 관리자 계정 공유를 막으려고 아래처럼 설정했는데, 운영 서버 두 대에서 같은 계정이 동시에 로그인돼요. 무엇이 문제일까요?

```java
.sessionManagement(s -> s.maximumSessions(1).maxSessionsPreventsLogin(true))
// HttpSessionEventPublisher 빈 등록함, 서버 2대 + 로드 밸런서(스티키 세션 없음), 톰캣 기본 세션
```

> [!success]- 정답과 해설
> 기본 `SessionRegistryImpl`은 **각 서버의 메모리**에만 있어요. 서버 A의 명부는 서버 B의 세션을 몰라서, 같은 계정이 A와 B에서 각각 "첫 세션"으로 로그인돼요. 게다가 스티키 세션도 없고 세션 저장소도 공유되지 않으니 로그인 자체가 요청마다 풀릴 거예요. Spring Session(Redis 등)으로 세션을 공유하고 `SpringSessionBackedSessionRegistry`를 `sessionRegistry(…)`에 지정해요([[13-05_Spring_Session|13-05]]).

**문제 3. (설계 선택)** 다음 서비스에 맞는 Remember-Me 방식을 고르세요: ⓐ 해시 토큰, ⓑ 영구 토큰, ⓒ 쓰지 않음.
- (A) 사내 레시피 위키, 직원 200명, 로그인 유지 2주
- (B) Spring Café 손님 앱, 로그인 유지 30일, 포인트·결제 기능 있음
- (C) 정산 관리자 콘솔

> [!success]- 정답과 해설
> (A) **ⓐ** — 위험이 낮고 DB 없이 단순해요. 비밀번호를 바꾸면 자동 무효가 돼요.
> (B) **ⓑ** — 기간이 길고 금전 기능이 있어 **도난 감지**와 기기별 무효화가 가치 있어요. 결제 관련 화면은 `fullyAuthenticated()`로 막아요.
> (C) **ⓒ** — 관리자 콘솔은 매번 로그인(가능하면 MFA, [[13-10_다중_인증_MFA|13-10]])이 맞아요. 세션 타임아웃도 짧게, 동시 세션 1개로.

---

## 12. 🎤 면접 질문

> [!question]- Q. `SessionCreationPolicy`의 종류와 차이는?
> `ALWAYS`는 항상 세션을 만들고, 기본값 `IF_REQUIRED`는 로그인 성공처럼 필요할 때만 만들고, `NEVER`는 만들지는 않지만 이미 있는 세션은 쓰며, `STATELESS`는 만들지도 않고 `SecurityContext`를 읽는 데 쓰지도 않습니다. JWT 같은 무상태 API 체인에 `STATELESS`를 씁니다. 이 정책은 스프링 시큐리티의 동작만 바꾸므로 애플리케이션 코드가 `getSession()`을 호출하면 세션은 여전히 만들어집니다.

> [!question]- Q. 동시 세션 제어는 어떻게 동작하고 무엇을 주의해야 하나요?
> `maximumSessions(n)`을 설정하면 로그인 성공 시 `ConcurrentSessionControlAuthenticationStrategy`가 `SessionRegistry`에서 사용자의 세션 수를 확인해, 기본적으로 가장 오래 사용하지 않은 세션을 만료 표시하거나 `maxSessionsPreventsLogin(true)`면 새 로그인을 거부합니다. 만료된 세션의 다음 요청은 `ConcurrentSessionFilter`가 처리합니다. 세션 종료를 레지스트리에 알리려면 `HttpSessionEventPublisher` 빈이 필요하고, 서버가 여러 대면 Spring Session 기반 레지스트리를 써야 합니다.
>
> ↳ **꼬리 질문**: 사용자마다 한도를 다르게 하려면? → 6.5부터 `maximumSessions(SessionLimit)`으로 `Authentication`에 따라 한도를 계산할 수 있습니다.

> [!question]- Q. Remember-Me의 두 구현을 비교해 주세요.
> `TokenBasedRememberMeServices`는 아이디·만료 시각·비밀번호 해시·키로 만든 SHA-256 서명을 쿠키에 담아 서버 저장 없이 검증합니다. 비밀번호가 바뀌면 자동으로 무효가 되지만 도난 감지는 못 합니다. `PersistentTokenBasedRememberMeServices`는 무작위 시리즈·토큰을 DB에 저장하고 사용할 때마다 토큰을 교체해, 옛 토큰이 다시 오면 도난으로 판단해 해당 사용자의 토큰을 모두 지웁니다. 어느 쪽이든 키를 고정하고, remember-me 사용자는 완전 인증이 아니므로 민감 기능에는 `fullyAuthenticated()`를 겁니다.

> [!question]- Q. 세션 쿠키를 안전하게 하려면?
> `HttpOnly`로 자바스크립트 접근을 막고, `Secure`로 HTTPS에서만 보내고, `SameSite=Lax`로 다른 사이트에서 시작된 POST에 쿠키가 실리지 않게 합니다. Boot에서는 `server.servlet.session.cookie.*` 속성으로 설정하고, 로드 밸런서 뒤라면 forwarded 헤더를 반영해 HTTPS를 인식하게 합니다. 로그인 시 세션 ID를 교체하고 타임아웃을 짧게 두는 것도 함께 합니다.

---

## ✅ 셀프 체크

- [ ] 네 가지 세션 생성 정책의 차이를 말하고 웹·API 체인에 알맞은 것을 고를 수 있다
- [ ] 세션 고정 보호 전략과 동시 세션 제어(`HttpSessionEventPublisher` 포함)를 설정할 수 있다
- [ ] 세션 타임아웃과 동시 세션 만료의 차이, 각각의 사용자 안내를 설계할 수 있다
- [ ] 해시 토큰과 영구 토큰 Remember-Me를 비교하고 `fullyAuthenticated()`로 민감 기능을 보호할 수 있다
- [ ] 세션·remember-me 쿠키의 `HttpOnly`·`Secure`·`SameSite`를 설정할 수 있다

## 📚 참고 자료

- [Spring Security Reference — Authentication Persistence and Session Management](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html) · [Remember-Me Authentication](https://docs.spring.io/spring-security/reference/servlet/authentication/rememberme.html) — 7.1.1 태그 문서 원문으로 확인 2026-11-11
- [Barry Jaspan — Improved Persistent Login Cookie Best Practice](https://web.archive.org/web/2015/http://jaspan.com/improved_persistent_login_cookie_best_practice)
- 소스 대조: `spring-security-config` 7.1.1 — `SessionCreationPolicy`, `SessionManagementConfigurer`(`getSessionRegistry`, `maximumSessions(SessionLimit)`), `RememberMeConfigurer` / `spring-security-web` 7.1.1 — `ConcurrentSessionControlAuthenticationStrategy`, `SessionLimit`(`@since 6.5`), `ConcurrentSessionFilter`, `HttpSessionEventPublisher`, `AbstractRememberMeServices`, `TokenBasedRememberMeServices`(`RememberMeTokenAlgorithm.SHA256`), `PersistentTokenBasedRememberMeServices`, `JdbcTokenRepositoryImpl` / `spring-boot` 4.1.1 — `Session`(`timeout = 30분`)
- 실행 확인: Remember-Me 쿠키·`fullyAuthenticated`·동시 세션 만료 `Ch1304Test` (Boot 4.1.1 · Security 7.1.1, MockMvc)

---

⬅️ 이전: [[13-03_폼_로그인과_로그아웃|13-03 폼 로그인 · HTTP Basic · 로그아웃 동작 원리]] · 🗺 [[13-00_시큐리티_인증과_인가_개요|파트 지도]] · ➡️ 다음: [[13-05_Spring_Session|13-05 Spring Session]]
