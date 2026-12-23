---
id: "13-09"
title: "CSRF · CORS · 보안 헤더 설정"
part: "13 Spring Security ② 인증과 인가"
track: "시큐리티"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-11-11
versions: "Spring Security 7.1 · Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/security]
---

# 13-09. CSRF · CORS · 보안 헤더 설정

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 시큐리티의 기본 방어 기능은 어떻게 설정하고, 언제 끌까?
>
> 이 장을 마치면,
> - CSRF 토큰의 두 저장 방식(세션 동기화 토큰·쿠키)과 **BREACH 방어(XOR)를** **설명할 수 있어요**
> - 7.0의 **`csrf.spa()`로** SPA에 CSRF를 **설정할 수 있어요**
> - STATELESS API에서 CSRF를 **꺼도 되는 근거**를 말하고 판단할 수 있어요
> - CORS 설정과 **사전 요청(preflight)의** 흐름을 이해하고, 7.1의 `PreFlightRequestFilter`를 **고를 수 있어요**
> - HSTS·CSP·프레임 옵션 등 **보안 헤더**와 **`StrictHttpFirewall`을** 상황에 맞게 **조정할 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[12-02_웹_공격의_이해|12-02 웹 공격]], [[06-12_CORS|06-12 CORS]], [[13-03_폼_로그인과_로그아웃|13-03 로그인 CSRF]] · 📌 기준 Spring Security 7.1 · Framework 7.0 · Boot 4.1 (확인 2026-11-11)

> **한 줄 요약**: [[12-02_웹_공격의_이해|12-02]]에서 본 기본 방어들은 **기본으로 켜져 있고**, 이 장은 그걸 **앱 구조에 맞게 조정**하는 법이에요. 쿠키로 인증하는 SPA는 CSRF를 끄지 말고 `csrf.spa()`로 쿠키 → 헤더 토큰 전달을 켜고, 다른 출처의 프론트엔드는 **CORS**로 명시적으로 허용하고, 헤더는 기본값 위에 **CSP·HSTS**를 더해요. 끄는 건 **근거가 있을 때만**이에요.

🗺 **지금 어디쯤?** `시큐리티` › `13 Spring Security ② 인증과 인가` › **CSRF · CORS · 보안 헤더** — 앞 장들에서 인증과 인가를 다 봤어요. 이 장에서는 그 둘과 별개로 동작하는 **브라우저 대상 방어 장치**를 설정하고, 다음 장에서는 7.0의 새 기능 **다중 인증(MFA)을** 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **CSRF 토큰** | 우리 사이트 화면만 아는 **무작위 값**. 상태를 바꾸는 요청에 함께 보내 진짜 화면에서 온 요청임을 증명해요 |
| **동기화 토큰 패턴** | 토큰을 **서버 세션**에 두고, 폼의 숨은 필드와 비교하는 방식 |
| **쿠키 토큰 방식(double submit)** | 토큰을 **쿠키**로 내려 주고, JS가 그 값을 **헤더**에 다시 실어 보내는 방식 |
| **BREACH** | 압축된 HTTPS 응답의 **길이 변화**로 응답 속 비밀을 추측하는 공격 |
| **CORS** | 브라우저가 **다른 출처**의 응답을 읽어도 되는지 서버가 허락하는 규칙 ([[06-12_CORS\|06-12]]) |
| **사전 요청(preflight)** | 본 요청 전에 브라우저가 `OPTIONS`로 "이 요청 보내도 돼요?"라고 묻는 것 |
| **HSTS** | "앞으로 우리 사이트엔 **HTTPS로만** 접속해"라고 브라우저에 지시하는 헤더 |
| **CSP** | "이 페이지에서 **어디서 온 스크립트·이미지만** 실행·표시해"라고 지시하는 헤더 |
| **`HttpFirewall`** | 요청 **경로·헤더**의 수상한 형태를 체인 실행 **전에** 거절하는 장치 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**가 화면을 React SPA로 바꾸면서 세 개의 "403 지옥"을 겪었어요.

1. **"POST만 하면 403이에요"** — 프론트엔드 개발자가 로그인은 되는데 주문 버튼만 누르면 403이 난다고 했어요. 백엔드 개발자는 검색해서 `csrf.disable()`을 넣었어요. 문제는 사라졌고, 이 앱은 **세션 쿠키로 로그인**하는 앱이었어요. CSRF 방어가 통째로 사라졌어요.
2. **"브라우저 콘솔에 CORS 에러가 나요"** — 프론트엔드를 `app.springcafe.com`, API를 `api.springcafe.com`으로 나누자 모든 요청이 막혔어요. 누군가 `allowedOrigins("*")` + `allowCredentials(true)`를 시도했다가 시작 오류가 났고, 다음엔 `cors.disable()`을 시도했는데 여전히 막혔어요.
3. **"관리자 대시보드를 iframe에 못 띄워요"** — 사내 포털에 넣으려다 `X-Frame-Options: DENY`에 막히자 `headers.disable()`로 헤더를 **전부** 껐어요. 클릭재킹·MIME 스니핑 방어가 같이 사라졌어요.

세 경우 모두 "기본 방어가 내 앱 구조와 안 맞는다 → 끈다"였어요. 이 장의 목표는 **끄지 않고 맞추는 것**이에요. 각 방어가 **무엇을** 막는지 알면, 무엇을 열고 무엇을 유지할지 정확히 고를 수 있어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> - **CSRF 토큰** = 매장 안에서만 받을 수 있는 **번호표 도장**. 주문서(POST)에 이 도장이 있어야 접수해요. 사기꾼은 매장 밖에서 주문서를 위조해 보낼 수 있지만 도장은 찍을 수 없어요.
>   - 세션 방식 = 도장 원본을 **카운터 금고**(세션)에 두고 대조.
>   - 쿠키 방식 = 도장을 **손님 지갑**(쿠키)에 넣어 주고, 손님이 주문서에 **직접 옮겨 적게**(헤더) 해요. 위조범은 손님 지갑을 열어 볼 수 없어요(동일 출처 정책).
> - **CORS** = 다른 건물에 있는 **우리 분점 직원**이 본점 금고 장부를 **읽어 가도 되는지** 정해 둔 명단. 명단에 없는 건물에서 온 사람은 장부를 들고 나갈 수 없어요. 사전 요청은 분점 직원이 "이 서류 양식으로 요청해도 되나요?"라고 **먼저 전화로 묻는** 절차예요.
> - **보안 헤더** = 손님에게 건네는 **주의 안내문**: "이 매장 사진을 다른 건물 창문에 걸지 마세요"(프레임 금지), "다음부터는 정문(HTTPS)으로만 오세요"(HSTS), "우리 매장 인쇄물만 믿으세요"(CSP).
> - **방화벽** = 정문의 **수상한 주소 걸러내기**: "본점/../금고실" 같은 꼼수 주소가 적힌 쪽지는 아예 받지 않아요.
>
> **비유와 실제가 다른 점**: CORS는 이름과 달리 **보안을 푸는** 장치예요. 브라우저의 기본은 "다른 출처 응답 못 읽음"이고, CORS 설정은 그 **예외를 허락**하는 거예요. 그래서 `cors.disable()`은 보안을 끄는 게 아니라 **허락을 못 하게** 만들어 오히려 프론트엔드가 막혀요(2장 ②).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 CSRF 토큰 — 저장 방식과 전달 방식

| | 세션 저장 (`HttpSessionCsrfTokenRepository`, 기본) | 쿠키 저장 (`CookieCsrfTokenRepository`) |
|---|---|---|
| 토큰 위치 | 서버 세션 | 브라우저 쿠키 `XSRF-TOKEN` (JS가 읽게 `HttpOnly` 꺼짐) |
| 클라이언트가 보내는 법 | 폼 숨은 필드 `_csrf` 또는 헤더 `X-CSRF-TOKEN` | 헤더 **`X-XSRF-TOKEN`** (Axios·Angular가 자동) 또는 `_csrf` |
| 잘 맞는 곳 | 서버 렌더링(Thymeleaf) | SPA |
| 세션 필요 | 예 | 아니요 (토큰 자체는) |

**지연 로딩**(6.0+): 토큰은 **필요할 때** 만들어요. 폼을 그리거나 POST를 검사할 때 처음 꺼내고, 그 전엔 세션도 쿠키도 건드리지 않아요. 덕분에 공개 페이지에서 세션이 생기지 않아요.

**XOR 마스킹(BREACH 방어)**: 6.0부터 기본 `XorCsrfTokenRequestAttributeHandler`는 화면에 내보내는 토큰을 **요청마다 무작위 값과 XOR**해서 매번 다른 문자열로 보여 줘요. 진짜 토큰은 같지만 응답 본문 속 문자열이 매번 달라, 압축 길이로 비밀을 추측하는 BREACH 공격이 통하지 않아요. 서버는 받은 값을 다시 XOR해서 원래 토큰과 비교해요.

SPA에서 이게 문제가 돼요. 쿠키에는 **원래 토큰**이 들어 있는데, XOR 처리기는 헤더 값도 **마스킹된 값**으로 기대해요. 쿠키 값을 그대로 헤더에 실으면 불일치로 403이에요. 6.x에선 이걸 맞추는 커스텀 처리기를 직접 만들어야 했어요.

### 4.2 7.0의 `csrf.spa()`

```java
.csrf(csrf -> csrf.spa())
```

이 한 줄이 하는 일은 세 가지예요.

1. 저장소를 `CookieCsrfTokenRepository.withHttpOnlyFalse()`로 — JS가 `XSRF-TOKEN` 쿠키를 읽을 수 있게.
2. 처리기를 SPA 전용으로 — **헤더로 온 값은 원래 토큰(평문)으로**, 폼 파라미터로 온 값은 XOR 값으로 비교.
3. 토큰을 **매 요청 즉시 로드** — 지연 로딩을 꺼서 첫 GET 응답에서부터 쿠키가 내려가게.

5.1에서 GET 한 번에 `XSRF-TOKEN` 쿠키가 생기고, 쿠키 + `X-XSRF-TOKEN` 헤더로 POST하면 200, 헤더 없이 쿠키만 보내면 403인 걸 확인해요. 쿠키만으론 통과하지 못하는 게 핵심이에요. 위조 사이트도 **쿠키는** 실어 보낼 수 있지만(브라우저가 자동 첨부), **헤더에 쓸 값을 읽을 수는** 없어요.

### 4.3 CSRF를 꺼도 되는 경우 — 판단 기준

| 앱 | 인증 수단 | CSRF |
|---|---|---|
| 서버 렌더링 웹 | 세션 쿠키 | **켬** (기본 그대로) |
| 같은 도메인 SPA | 세션 쿠키 | **켬** — `csrf.spa()` |
| 모바일 앱 · 서버 간 API | `Authorization: Bearer` 헤더 (쿠키 없음) | **꺼도 됨** + `STATELESS` |
| SPA인데 JWT를 **쿠키**에 저장 | 쿠키 | **켬** — 쿠키로 인증하면 CSRF 대상 |

기준은 하나예요. **"브라우저가 자격 증명을 자동으로 붙이는가?"** 쿠키와 HTTP Basic(브라우저가 기억)은 자동이라 CSRF가 필요하고, `Authorization: Bearer`는 JS가 직접 넣어야 해서 위조 요청에 실리지 않아요. 레퍼런스도 "브라우저가 처리할 수 있는 요청이라면 CSRF 보호를 쓰라. 브라우저가 아닌 클라이언트만 쓰는 서비스라면 끌 수 있다"고 안내해요.

끌 때도 **그 체인만** 꺼요. API 체인(`securityMatcher("/api/**")`, Bearer, `STATELESS`)에서만 `csrf.disable()`하고 웹 체인은 그대로 둬요([[12-06_HttpSecurity_설정|12-06]]).

### 4.4 CORS — 시큐리티 앞에서 처리해야 하는 이유

```mermaid
sequenceDiagram
    autonumber
    participant B as 브라우저 (app.springcafe.com)
    participant S as API (api.springcafe.com)
    B->>S: OPTIONS /api/orders<br>Origin: https://app.springcafe.com<br>Access-Control-Request-Method: POST
    Note over S: 사전 요청엔 쿠키가 없음 → 인증 없음
    S-->>B: 200 Access-Control-Allow-Origin: https://app.springcafe.com<br>Allow-Credentials: true · Max-Age: 3600
    B->>S: POST /api/orders (쿠키 + X-XSRF-TOKEN)
    S-->>B: 200 + Access-Control-Allow-Origin
```

레퍼런스의 설명대로, **사전 요청에는 쿠키가 실리지 않아요**. 시큐리티가 먼저 처리하면 "인증 없음"으로 거부하고, 브라우저는 본 요청을 아예 보내지 않아요. 그래서 CORS는 **시큐리티의 인가보다 먼저** 처리돼야 해요.

| 방법 | 동작 |
|---|---|
| 이름이 **`corsConfigurationSource`인** `UrlBasedCorsConfigurationSource` 빈 등록 | 시큐리티가 **자동으로** `cors()`를 켜고, 그 이름의 빈으로 `CorsFilter`를 만들어 체인(헤더 필터 다음)에 넣어요 |
| `http.cors(withDefaults())` + Spring MVC CORS 설정 | 소스 빈이 없으면 MVC의 CORS 설정(`@CrossOrigin`, `WebMvcConfigurer`)을 써요 |
| 7.1 `cors(c -> c.preFlightRequestHandler(handler))` | 사전 요청만 프레임워크의 `PreFlightRequestHandler`로 처리하는 `PreFlightRequestFilter`를 `CorsFilter` 자리 앞에 넣어요 (소스와 함께 쓰면 시작 오류) |
| `cors(c -> c.disable())` | 시큐리티의 CORS **지원을** 끔 — 브라우저 보호는 그대로라 다른 출처 프론트엔드가 **못 씀** |

설정할 때 지킬 것:

- `allowCredentials(true)`(쿠키 포함)면 `allowedOrigins("*")`를 쓸 수 없어요(시작 오류). 출처를 **정확히** 나열하거나 `allowedOriginPatterns("https://*.springcafe.com")`을 써요.
- 허용 메서드·헤더는 **필요한 것만**. `X-XSRF-TOKEN`처럼 프론트가 보내는 커스텀 헤더를 `allowedHeaders`에 넣어야 해요.
- `maxAge`로 사전 요청 결과를 캐시하게 하면 `OPTIONS` 왕복이 줄어요.

### 4.5 보안 헤더 조정

기본 헤더([[12-02_웹_공격의_이해|12-02]] 4.7) 위에 **더하고**, 꼭 필요한 것만 **좁게** 열어요.

| 헤더 | 기본 | 조정 예 |
|---|---|---|
| `Strict-Transport-Security` | HTTPS 요청에 `max-age=31536000 ; includeSubDomains` | `hsts.maxAgeInSeconds(63072000).preload(true)` — 브라우저 사전 등록 목록용 |
| `Content-Security-Policy` | **없음** | `contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'self'; frame-ancestors 'none'"))`, 처음엔 `.reportOnly()` |
| `X-Frame-Options` | `DENY` | 같은 출처 iframe만: `frameOptions(f -> f.sameOrigin())` — 전체 끄기 대신 |
| `Referrer-Policy` | 없음 (브라우저 기본) | `referrerPolicy(r -> r.policy(STRICT_ORIGIN_WHEN_CROSS_ORIGIN))` |
| `Permissions-Policy` | 없음 | `permissionsPolicyHeader(p -> p.policy("camera=(), geolocation=()"))` |
| `Cache-Control` 등 | `no-cache, no-store …` | 정적 리소스는 스프링 리소스 핸들러가 자체 캐시 헤더를 쓰면 시큐리티가 덮어쓰지 않아요 |

HSTS의 `preload`는 브라우저 제조사의 "HTTPS 전용 사이트 목록"에 등록하겠다는 뜻이라 **되돌리기 어려워요**. 모든 하위 도메인이 HTTPS로 준비된 뒤에 켜요.

### 4.6 `StrictHttpFirewall` — 체인 전의 경로 검사

`FilterChainProxy`는 체인을 고르기 **전에** 방화벽으로 요청을 검사해요([[12-03_Spring_Security_전체_구조|12-03]]). 기본 `StrictHttpFirewall`이 거절하는 것:

| 거절 대상 | 이유 |
|---|---|
| 정규화되지 않은 경로(`/a/../b`, `/./`, 인코딩된 `%2e`) | 보안 규칙 우회 |
| 세미콜론(`;jsessionid=…`, 경로 매개변수) | 매처와 컨테이너의 해석 차이 |
| 인코딩된 슬래시(`%2F`), 백슬래시, 인코딩된 퍼센트(`%25`), 널 문자 | 이중 디코딩·경로 혼동 |
| 출력 불가 문자, 허용되지 않은 HTTP 메서드(`TRACE` 등) | XST 등 |
| (설정 시) 허용되지 않은 호스트·헤더·파라미터 이름 | 호스트 헤더 공격 |

거절은 `RequestRejectedException` → 기본 **400**이에요(5.1 ⑥⑦). 레거시 URL에 세미콜론이 꼭 필요하다면 `setAllowSemicolon(true)`처럼 **그 항목만** 풀어요. 방화벽을 통째로 `DefaultHttpFirewall`로 바꾸는 건 권하지 않아요.

```java
@Bean
HttpFirewall httpFirewall() {
    StrictHttpFirewall firewall = new StrictHttpFirewall();
    firewall.setAllowedHostnames(host -> host.equals("api.springcafe.com") || host.equals("localhost"));  // 호스트 헤더 고정
    return firewall;
}
```

---

## 5. 🟡 코드로 보기

### 5.1 SPA CSRF · CORS · 헤더 · 방화벽 — 실행해 보기

```java
@Bean
UrlBasedCorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration c = new CorsConfiguration();
    c.setAllowedOrigins(List.of("https://springcafe.app"));                 // ① 정확한 출처
    c.setAllowedMethods(List.of("GET", "POST"));
    c.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN"));          // ② CSRF 헤더 허용
    c.setAllowCredentials(true);                                            // ③ 쿠키 포함
    c.setMaxAge(3600L);
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/api/**", c);
    return source;
}

@Bean
SecurityFilterChain chain(HttpSecurity http) throws Exception {
    http.authorizeHttpRequests(a -> a.anyRequest().authenticated())
        .cors(Customizer.withDefaults())
        .csrf(csrf -> csrf.spa())                                           // ④
        .headers(h -> h
            .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'self'; frame-ancestors 'none'"))
            .referrerPolicy(r -> r.policy(ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
            .permissionsPolicyHeader(p -> p.policy("camera=(), geolocation=()"))
            .httpStrictTransportSecurity(hsts -> hsts.maxAgeInSeconds(63072000).includeSubDomains(true).preload(true)));
    return http.build();
}
```

```
// 결과 (Boot 4.1.1 · Security 7.1.1, MockMvc)
① GET /api/me (HTTPS, 로그인)      → 200  XSRF-TOKEN 쿠키=bd66dc75…  httpOnly=false
   Strict-Transport-Security: max-age=63072000 ; includeSubDomains ; preload
   Content-Security-Policy: default-src 'self'; frame-ancestors 'none'
   Referrer-Policy: strict-origin-when-cross-origin
   Permissions-Policy: camera=(), geolocation=()
   X-Frame-Options: DENY
② POST /api/orders (쿠키 + X-XSRF-TOKEN 헤더) → 200
③ POST /api/orders (쿠키만, 헤더 없음)         → 403
④ OPTIONS 사전 요청 (springcafe.app)  → 200  Allow-Origin=https://springcafe.app  Allow-Credentials=true  Max-Age=3600
⑤ OPTIONS 사전 요청 (evil.example)    → 403  body=Invalid CORS request
⑥ GET /api/me;jsessionid=x            → 400  (세미콜론)
⑦ GET /api/%2e%2e/me                  → 400  (정규화되지 않은 경로)
```

- 결과 ①: `csrf.spa()` 덕분에 **첫 GET**에서 `XSRF-TOKEN` 쿠키(`HttpOnly` 아님)가 내려왔어요. 헤더 네 개도 설정대로 붙었어요.
- 결과 ②③: 쿠키 값을 **헤더로 옮겨 적어야** 통과해요. 쿠키만으로는 403 — 위조 사이트가 할 수 있는 건 여기까지예요.
- 결과 ④⑤: 허용한 출처의 사전 요청만 200이고, 다른 출처는 `CorsFilter`가 403 "Invalid CORS request"로 끊어요. 사전 요청에 쿠키·인증이 없어도 통과한 건 CORS가 **인가보다 앞**에서 처리됐기 때문이에요.
- 결과 ⑥⑦: 방화벽이 체인 실행 전에 400으로 거절했어요.

① 출처는 정확히, ② 프론트가 보내는 커스텀 헤더(`X-XSRF-TOKEN`)를 허용 목록에, ③ 쿠키를 쓰려면 `allowCredentials(true)` — 이때 `*` 출처는 금지예요.

### 5.2 ☕ Spring Café — 프론트엔드에서 토큰 보내기

```javascript
// Axios: 쿠키 이름 XSRF-TOKEN, 헤더 이름 X-XSRF-TOKEN이 기본값이라 설정 최소
axios.defaults.withCredentials = true;          // 다른 출처면 쿠키 포함 (CORS allowCredentials와 짝)
axios.defaults.withXSRFToken = true;            // 다른 출처 요청에도 XSRF 헤더 첨부 (Axios 1.6+)
await axios.post('https://api.springcafe.com/api/orders', { menuId: 3 });

// fetch: 직접 꺼내서 넣기
const token = document.cookie.split('; ').find(c => c.startsWith('XSRF-TOKEN='))?.split('=')[1];
await fetch('/api/orders', {
  method: 'POST',
  credentials: 'include',
  headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': decodeURIComponent(token) },
  body: JSON.stringify({ menuId: 3 }),
});
```

프론트와 API가 **다른 하위 도메인**(`app.`·`api.`)이면 `XSRF-TOKEN` 쿠키가 프론트 도메인에서 읽혀야 해요. `CookieCsrfTokenRepository`의 쿠키 도메인을 상위 도메인(`.springcafe.com`)으로 맞추거나, 같은 출처 프록시(`app.springcafe.com/api/** → api`)로 묶는 게 단순해요.

```java
// 서버: 쿠키 도메인을 맞추고 싶을 때
CookieCsrfTokenRepository repo = CookieCsrfTokenRepository.withHttpOnlyFalse();
repo.setCookieCustomizer(cookie -> cookie.domain("springcafe.com").secure(true).sameSite("Lax"));
http.csrf(csrf -> csrf.spa().csrfTokenRepository(repo));   // spa() 뒤에 저장소만 교체
```

> [!example] 🧪 직접 해보기
> 1. 5.1에서 `csrf.spa()`를 `csrf(c -> c.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse()))`로 바꿔 보세요(6.x에서 흔한 설정). 쿠키 값을 헤더로 보내도 **403**이에요. XOR 처리기가 마스킹된 값을 기대하기 때문이에요(4.1).
> 2. CORS 설정에 `setAllowedOrigins(List.of("*"))`와 `setAllowCredentials(true)`를 함께 두고 사전 요청을 보내 보세요. `IllegalArgumentException: When allowCredentials is true, allowedOrigins cannot contain the special value "*"`가 나요.
> 3. CSP를 `.reportOnly()`로 바꾸고 브라우저에서 인라인 스크립트가 있는 페이지를 열어 보세요. 차단 대신 콘솔에 위반 **보고**만 찍혀요. 정책을 다듬는 단계에서 써요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "REST API니까 CSRF는 끈다"
> **왜 그렇게 생각하기 쉬울까?** "REST API = 무상태 = CSRF 불필요"라는 글이 많아요.
> ✅ **사실**: 기준은 **REST냐가 아니라 인증 수단**이에요(4.3). 세션 쿠키로 로그인하는 SPA의 JSON API는 REST처럼 생겼어도 CSRF 대상이에요. `Authorization: Bearer`처럼 브라우저가 자동으로 붙이지 않는 자격 증명만 쓸 때 끌 수 있어요.

> [!failure] ❌ 오해 2: "`cors.disable()`이나 `allowedOrigins("*")`면 CORS 문제가 해결된다"
> **왜 그렇게 생각하기 쉬울까?** "CORS = 막는 것"으로 알고 있으니 끄거나 다 열면 될 것 같아요.
> ✅ **사실**: 브라우저는 기본적으로 다른 출처 응답을 막고, 서버의 CORS 응답 헤더가 있어야 **허락**돼요. 시큐리티의 CORS를 끄면 허락 헤더가 안 나가 **계속 막혀요**(레퍼런스 경고). `*`는 쿠키 인증(`allowCredentials`)과 함께 쓸 수 없고, 쓸 수 있다 해도 아무 사이트가 우리 API 응답을 읽게 돼요. **필요한 출처만** 나열해요.

> [!failure] ❌ 오해 3: "보안 헤더는 프론트 서버(Nginx)에서 붙이면 되니 시큐리티에선 꺼도 된다"
> **왜 그렇게 생각하기 쉬울까?** 정적 파일은 Nginx가 주니 헤더도 거기서 관리하면 편해 보여요.
> ✅ **사실**: 같은 헤더를 두 곳에서 붙이면 **중복·충돌**(CSP 두 개는 둘 다 적용돼 더 엄격해짐, `X-Frame-Options` 두 값은 무시될 수 있음)이 생기고, API 응답처럼 Nginx를 거치지 않는 경로가 빠지기 쉬워요. 책임을 **한 곳**으로 정하고, 시큐리티에서 끈다면 **해당 헤더만** 꺼요(`headers.frameOptions(f -> f.disable())`), `headers.disable()`로 전부 끄지 않아요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: SPA에서 쿠키 CSRF를 설정했는데 403
> **증상**: `CookieCsrfTokenRepository.withHttpOnlyFalse()`로 바꾸고 Axios도 헤더를 보내는데 여전히 403이에요. 또는 첫 POST에서 쿠키가 아직 없어요.
> **원인**: ① 6.0+ 기본 XOR 처리기가 헤더의 평문 토큰을 거부해요. ② 지연 로딩 때문에 토큰을 꺼낸 적이 없는 요청에선 쿠키가 안 내려와요.
> **해결**: 7.0+라면 **`csrf.spa()`** 한 줄. 6.x라면 레퍼런스의 SPA 예시(평문·XOR을 골라 쓰는 처리기 + 토큰 로드 필터)를 따라요.

> [!warning] ⚠️ 함정 2: CORS 설정을 MVC에만 하고 시큐리티에는 안 했다
> **증상**: `@CrossOrigin`을 붙였는데 사전 요청이 401·403이에요.
> **원인**: MVC의 CORS는 `DispatcherServlet` **안**에서 처리돼요. 시큐리티 체인이 먼저 사전 요청을 "인증 없음"으로 막아 MVC까지 가지 못해요.
> **해결**: `http.cors(withDefaults())`를 켜면 시큐리티가 MVC의 CORS 설정을 **체인 앞단에서** 써요. 또는 `CorsConfigurationSource` 빈을 등록해요.

> [!warning] ⚠️ 함정 3: 로드 밸런서 뒤에서 HSTS·Secure 쿠키가 빠진다
> **증상**: 운영(HTTPS)에서 `Strict-Transport-Security`가 없고, `XSRF-TOKEN`·세션 쿠키에 `Secure`가 안 붙어요.
> **원인**: TLS는 로드 밸런서가 끝내고 앱엔 HTTP로 들어와 `request.isSecure()`가 거짓이에요. HSTS는 HTTPS 요청에만 붙어요.
> **해결**: `server.forward-headers-strategy=framework`(또는 `native`)로 `X-Forwarded-Proto`를 반영해요. 신뢰할 수 있는 프록시만 이 헤더를 보내게 인프라에서 막아 두는 것도 함께 해요.

**베스트 프랙티스**

- **끄기 전에 "무엇을 막는가"를 적는다** — 끄는 설정에는 근거 주석.
- **CSRF: 웹·SPA는 켜고(`csrf.spa()`), Bearer API 체인에서만 끈다.**
- **CORS: 출처·메서드·헤더를 최소로, `allowCredentials`면 `*` 금지, `maxAge`로 사전 요청 줄이기.**
- **CSP는 리포트 모드로 시작, HSTS preload는 준비 끝난 뒤.**
- **방화벽은 항목 단위로만 완화.**

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Security 7.1.1 · Framework 7.0.9 소스**로 확인해 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — `csrf.spa()`의 실체 (펼치기)
> ```java
> // CsrfConfigurer (7.0)
> public CsrfConfigurer<H> spa() {
>     this.csrfTokenRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
>     this.requestHandler = new SpaCsrfTokenRequestHandler();
>     return this;
> }
>
> private static final class SpaCsrfTokenRequestHandler implements CsrfTokenRequestHandler {
>     private final CsrfTokenRequestAttributeHandler plain = new CsrfTokenRequestAttributeHandler();
>     private final CsrfTokenRequestAttributeHandler xor = new XorCsrfTokenRequestAttributeHandler();
>     SpaCsrfTokenRequestHandler() { this.xor.setCsrfRequestAttributeName(null); }   // 지연 로딩 끄기 → 매 요청 토큰 로드
>     public void handle(HttpServletRequest req, HttpServletResponse res, Supplier<CsrfToken> csrfToken) {
>         this.xor.handle(req, res, csrfToken);                                       // 화면용은 XOR(BREACH 방어)
>     }
>     public String resolveCsrfTokenValue(HttpServletRequest req, CsrfToken csrfToken) {
>         String headerValue = req.getHeader(csrfToken.getHeaderName());
>         return (StringUtils.hasText(headerValue) ? this.plain : this.xor).resolveCsrfTokenValue(req, csrfToken);  // 헤더면 평문
>     }
> }
> ```
> - `CookieCsrfTokenRepository` 기본값: 쿠키 `XSRF-TOKEN`, 헤더 `X-XSRF-TOKEN`, 파라미터 `_csrf`.
> - 4.2의 세 가지(저장소·처리기·즉시 로드)가 이 몇 줄이에요.
>
> 📁 `spring-security-config/.../configurers/CsrfConfigurer.java` / `spring-security-web/.../csrf/CookieCsrfTokenRepository.java`, `XorCsrfTokenRequestAttributeHandler.java`

> [!info]- 🔬 소스 코드로 확인 2 — CORS가 체인에 들어가는 방식 (펼치기)
> - `HttpSecurityConfiguration#applyCorsIfAvailable()`: `UrlBasedCorsConfigurationSource` 빈이 있으면 체인에 `cors(withDefaults())`를 **자동** 적용해요. 레퍼런스도 "`UrlBasedCorsConfigurationSource` 인스턴스가 있을 때만 자동 구성"이라고 적어요.
> - `CorsConfigurer#getCorsFilter()`: ① `configurationSource(…)`로 직접 준 소스 → ② 이름이 `corsFilter`인 빈 → ③ 이름이 **`corsConfigurationSource`인** 빈(`CORS_CONFIGURATION_SOURCE_BEAN_NAME`) → ④ 없으면 Spring MVC의 `HandlerMappingIntrospector`(`mvcHandlerMappingIntrospector`)가 가진 CORS 설정. 만든 `CorsFilter`는 순번표 자리(`HeaderWriterFilter` 다음, `CsrfFilter` 앞)에 들어가요. 빈을 **이름으로** 찾는다는 점이 문제 2의 함정이에요. 7.1에서 `preFlightRequestHandler(…)`가 지정되면 `CorsFilter` 대신 프레임워크의 `PreFlightRequestFilter`를 넣고, 소스와 핸들러를 함께 주면 시작 시 오류예요.
> - `CorsFilter`(spring-web): `CorsUtils.isPreFlightRequest()`면 `DefaultCorsProcessor`가 허용 헤더를 쓰고 **체인을 끝내요**(인가까지 가지 않음). 허용되지 않으면 403과 `"Invalid CORS request"`.
>
> 📁 `spring-security-config/.../configurers/CorsConfigurer.java`, `.../configuration/HttpSecurityConfiguration.java` / `spring-web/.../web/filter/CorsFilter.java`, `PreFlightRequestFilter.java`, `.../cors/DefaultCorsProcessor.java`

> [!info]- 🔬 소스 코드로 확인 3 — `StrictHttpFirewall`의 거절 목록 (펼치기)
> - 자바독 목록: 허용되지 않은 HTTP 메서드, 정규화되지 않은 URL, 출력 불가 문자, 세미콜론(`setAllowSemicolon`), 인코딩된 슬래시(`setAllowUrlEncodedSlash`), 백슬래시(`setAllowBackSlash`), 널 문자(`setAllowNull`), 인코딩된 퍼센트(`setAllowUrlEncodedPercent`, `ENCODED_PERCENT = "%25"`), 허용되지 않은 호스트(`setAllowedHostnames`), 헤더 이름·값, 파라미터 이름.
> - 거절은 `RequestRejectedException` → `FilterChainProxy`의 `RequestRejectedHandler`(기본 `HttpStatusRequestRejectedHandler`, 400)([[12-03_Spring_Security_전체_구조|12-03]]).
> - `HttpFirewall` 빈을 등록하면 `WebSecurity`가 그걸 `FilterChainProxy`에 넣어요.
>
> 📁 `spring-security-web/.../firewall/StrictHttpFirewall.java`, `HttpStatusRequestRejectedHandler.java`

> [!info]- 🔬 설계 의도 — 왜 대부분 "기본 켜짐"이고, CSP만 아닐까 (펼치기)
> - CSRF·프레임 옵션·nosniff·캐시 헤더·방화벽은 **거의 모든 앱에 맞는 안전한 기본값**이 있어요. 그래서 켜 두고, 앱이 다를 때 **좁게** 바꾸게 했어요.
> - CSP·CORS는 앱마다 정책이 완전히 달라 **안전한 기본값이 없어요**. 잘못된 기본값은 앱을 깨뜨리거나 무의미해요. 그래서 명시적으로 선언하게 했어요.
> - 7.0의 `csrf.spa()`는 "SPA에서 CSRF를 제대로 설정하기 어려워 다들 끈다"는 현실에 대한 답이에요. 안전한 길을 **한 줄**로 만들어 끄는 유혹을 줄이려는 거예요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | 3.2 (2013) | CSRF 기본 켜짐, 보안 헤더 기본 추가 | secure by default |
> | 4.1 | `CookieCsrfTokenRepository` | SPA·Angular 관례 지원 |
> | 4.2 | `CorsConfigurer` (`http.cors()`) | CORS 통합 |
> | 5.x | `StrictHttpFirewall` 기본(4.2.4 도입), 헤더 항목 확장(Referrer-Policy, Feature/Permissions-Policy) | |
> | 5.8 | `X-XSS-Protection: 0` | 폐기된 브라우저 필터 대응 |
> | **6.0 (2022)** | CSRF 토큰 **지연 로딩**, **XOR 마스킹**(BREACH 방어) 기본 | 성능과 보안 — 대신 SPA 설정이 까다로워짐 |
> | **7.0 (2025-11)** | **`csrf.spa()`** | SPA를 한 줄로 |
> | 7.1 | CORS `preFlightRequestHandler` / `PreFlightRequestFilter` | 사전 요청 처리 선택지 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **CSRF**: 세션 토큰(SSR) / 쿠키 → 헤더 토큰(SPA). 6.0+ XOR 마스킹 때문에 SPA는 **`csrf.spa()`**(7.0).
> - **끄는 기준은 인증 수단**: 쿠키·Basic이면 켜고, Bearer 헤더 전용 API 체인만 끈다.
> - **CORS는 허락 장치** — 시큐리티 앞단에서 처리(`CorsConfigurationSource` 빈 + `cors()`), 출처는 정확히, `allowCredentials`면 `*` 금지.
> - **헤더는 기본값 위에 더하기** — CSP(리포트 모드부터), HSTS(preload 신중), 프레임은 `sameOrigin`으로 좁게.
> - **방화벽은 체인 전 400** — 항목 단위로만 완화.
> - 🔑 **한 문장 암기**: "**끄지 말고 맞춰라 — 쿠키면 CSRF, 다른 출처면 CORS, 나머지는 헤더로.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[12-02_웹_공격의_이해|12-02 웹 공격과 기본 방어]], [[06-12_CORS|06-12 CORS]], [[12-03_Spring_Security_전체_구조|12-03 방화벽 위치]], [[12-04_보안_필터_체인_해부|12-04 CorsFilter·CsrfFilter 위치]]
- 이 장을 기반으로 하는 개념: [[13-10_다중_인증_MFA|13-10 MFA]] → [[14-03_토큰_보안_실전|14-03 토큰 저장 위치와 CSRF]] → [[14-11_보안_아키텍처_실전|14-11 BFF 패턴]] → [[22-08_보안_운영|22-08 보안 운영]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** `csrf.spa()`가 켜진 체인에서, 로그인한 사용자가 보낸 요청의 결과는?
- (A) `POST /api/orders` — `XSRF-TOKEN` 쿠키 + 같은 값의 `X-XSRF-TOKEN` 헤더
- (B) `POST /api/orders` — 쿠키만
- (C) `POST /api/orders` — 쿠키 + `_csrf` 파라미터에 쿠키 값 그대로
- (D) `GET /api/orders` — 쿠키·헤더 없음

> [!success]- 정답과 해설
> (A) **200** — 헤더 값은 평문으로 비교해요.
> (B) **403** — 헤더가 없어요(5.1 ③).
> (C) **403** — 파라미터로 온 값은 **XOR 처리기**가 해석해요. 화면에 렌더링된(마스킹된) `_csrf` 값을 넣어야 해요.
> (D) **200** — GET은 검사 대상이 아니고, 응답에 새 `XSRF-TOKEN` 쿠키가 내려와요.

**문제 2. (버그 찾기)** 프론트(`https://app.springcafe.com`)에서 API(`https://api.springcafe.com`)를 부르는데 브라우저 콘솔에 CORS 오류가 나요. 설정의 문제를 찾아보세요.

```java
@Bean CorsConfigurationSource cors() {
    CorsConfiguration c = new CorsConfiguration();
    c.addAllowedOrigin("https://app.springcafe.com/");
    c.setAllowedMethods(List.of("GET"));
    c.setAllowCredentials(true);
    UrlBasedCorsConfigurationSource s = new UrlBasedCorsConfigurationSource();
    s.registerCorsConfiguration("/api/**", c);
    return s;
}
// 프론트: axios.post('/api/orders', …, { withCredentials: true })  — X-XSRF-TOKEN 헤더 포함
```

> [!success]- 정답과 해설
> 1. 출처 끝의 **`/`** — 출처는 `스킴://호스트[:포트]`라 경로 슬래시가 붙으면 브라우저가 보낸 `Origin: https://app.springcafe.com`과 일치하지 않아요(최근 스프링은 끝 슬래시를 정리해 주기도 하지만, 정확히 쓰는 게 안전해요).
> 2. 허용 메서드에 **POST가 없어요**.
> 3. 허용 헤더가 없어 사전 요청의 `Access-Control-Request-Headers: content-type, x-xsrf-token`이 거부돼요. `setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN"))`를 추가해요.
> 4. **빈 이름과 타입**이 가장 큰 문제예요. 시큐리티의 `CorsConfigurer`는 이름이 **`corsConfigurationSource`인** 빈을 찾는데, 이 빈의 이름은 메서드 이름인 `cors`예요. 게다가 반환 타입이 `CorsConfigurationSource`라 `UrlBasedCorsConfigurationSource` 타입으로 찾는 자동 적용 조건에도 걸리지 않아요. 결국 이 설정은 쓰이지 않고 MVC CORS 설정(없음)으로 넘어가요. 메서드 이름을 `corsConfigurationSource`로, 반환 타입을 `UrlBasedCorsConfigurationSource`로 바꾸거나 `http.cors(c -> c.configurationSource(cors()))`로 직접 넘겨요.

**문제 3. (설계 선택)** 각 체인에서 CSRF를 어떻게 할까요?
- (A) Thymeleaf 관리자 화면 — 세션 로그인
- (B) 같은 도메인 React 손님 화면 — 세션 로그인
- (C) 모바일 앱용 `/api/mobile/**` — JWT Bearer
- (D) React 화면인데 JWT를 `HttpOnly` 쿠키에 저장해 보냄

> [!success]- 정답과 해설
> (A) **기본 켜짐** — Thymeleaf가 숨은 필드를 넣어요.
> (B) **`csrf.spa()`**.
> (C) **끔** + `STATELESS` — 그 체인에서만.
> (D) **켬**(`csrf.spa()`) — 인증이 쿠키라 브라우저가 자동 첨부해요. "JWT라서 CSRF 불필요"는 **헤더로 보낼 때만** 맞아요(오해 1).

---

## 12. 🎤 면접 질문

> [!question]- Q. SPA에서 CSRF는 어떻게 처리하나요?
> 세션 쿠키로 인증하는 SPA라면 CSRF를 꺼서는 안 됩니다. 토큰을 `CookieCsrfTokenRepository`로 `XSRF-TOKEN` 쿠키에 내려 주고, 프론트엔드가 그 값을 `X-XSRF-TOKEN` 헤더로 돌려보내는 방식을 씁니다. 6.0부터 기본 처리기가 BREACH 방어를 위해 토큰을 XOR 마스킹하므로 헤더의 평문 토큰과 맞추는 처리가 필요했는데, 7.0의 `csrf.spa()`가 쿠키 저장소, 헤더는 평문·파라미터는 XOR로 비교하는 처리기, 즉시 토큰 로드를 한 번에 설정합니다.
>
> ↳ **꼬리 질문**: 위조 사이트도 쿠키를 보낼 수 있는데 왜 안전하죠? → 브라우저가 쿠키를 자동 첨부해도, 동일 출처 정책 때문에 위조 사이트의 스크립트는 그 쿠키 값을 읽어 헤더에 넣을 수 없습니다.

> [!question]- Q. CSRF 보호를 꺼도 되는 경우는?
> 브라우저가 자격 증명을 자동으로 첨부하지 않는 경우, 즉 `Authorization: Bearer` 헤더로만 인증하고 쿠키를 쓰지 않는 API입니다. 이때도 해당 API 체인에서만 끄고 세션을 `STATELESS`로 둡니다. REST API라는 이유만으로 끄면 안 되며, JWT를 쿠키에 담는 경우에도 CSRF 보호가 필요합니다.

> [!question]- Q. 스프링 시큐리티에서 CORS를 설정할 때 주의할 점은?
> 사전 요청에는 쿠키가 없어 시큐리티가 먼저 처리하면 인증 실패로 막히므로, CORS는 체인 앞단에서 처리돼야 합니다. `UrlBasedCorsConfigurationSource` 빈을 등록하거나 `http.cors()`로 MVC의 CORS 설정을 쓰게 합니다. 출처·메서드·헤더를 필요한 만큼만 허용하고, `allowCredentials(true)`면 `*` 출처를 쓸 수 없으며, `cors.disable()`은 브라우저 보호를 끄는 게 아니라 허용 응답을 못 하게 만들어 다른 출처 프론트엔드가 막힙니다. 7.1부터는 `PreFlightRequestHandler`로 사전 요청을 처리하는 선택지도 있습니다.

> [!question]- Q. 기본 보안 헤더 외에 무엇을 추가하나요?
> CSP로 스크립트·이미지 출처를 제한하고 `frame-ancestors`로 클릭재킹을 막으며, 도입 초기엔 리포트 모드로 위반만 수집합니다. HSTS는 max-age를 늘리고 모든 하위 도메인이 준비되면 preload를 고려하며, Referrer-Policy와 Permissions-Policy로 정보 노출과 브라우저 기능 사용을 제한합니다. 프레임이 필요하면 전체를 끄지 않고 `sameOrigin`이나 CSP로 좁게 엽니다.

---

## ✅ 셀프 체크

- [ ] 세션·쿠키 CSRF 토큰 방식과 XOR 마스킹이 막는 공격을 설명할 수 있다
- [ ] `csrf.spa()`가 설정하는 세 가지를 말하고 SPA에서 토큰을 주고받는 코드를 쓸 수 있다
- [ ] 인증 수단을 기준으로 CSRF를 끌지 판단하고, 끈다면 해당 체인에서만 끌 수 있다
- [ ] CORS 사전 요청 흐름을 설명하고 출처·메서드·헤더를 최소로 허용하는 설정을 쓸 수 있다
- [ ] CSP·HSTS·프레임 옵션을 조정하고 `StrictHttpFirewall`을 항목 단위로 완화할 수 있다

## 📚 참고 자료

- [Spring Security Reference — Cross Site Request Forgery (Servlet)](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html) · [CORS](https://docs.spring.io/spring-security/reference/servlet/integrations/cors.html) · [Security HTTP Response Headers](https://docs.spring.io/spring-security/reference/servlet/exploits/headers.html) · [HttpFirewall](https://docs.spring.io/spring-security/reference/servlet/exploits/firewall.html) — 7.1.1 태그 문서 원문으로 확인 2026-11-11
- [BREACH attack](https://www.breachattack.com/) · [MDN — CORS](https://developer.mozilla.org/docs/Web/HTTP/CORS) · [hstspreload.org](https://hstspreload.org/)
- 소스 대조: `spring-security-config` 7.1.1 — `CsrfConfigurer#spa`·`SpaCsrfTokenRequestHandler`, `CorsConfigurer`(`preFlightRequestHandler`), `HeadersConfigurer`, `HttpSecurityConfiguration#applyCorsIfAvailable` / `spring-security-web` 7.1.1 — `CookieCsrfTokenRepository`, `XorCsrfTokenRequestAttributeHandler`, `StrictHttpFirewall` / `spring-web` 7.0.9 — `CorsFilter`, `PreFlightRequestFilter`
- 실행 확인: SPA CSRF·CORS 사전 요청·헤더·방화벽 `Ch1309Test` (Boot 4.1.1 · Security 7.1.1, MockMvc)

---

⬅️ 이전: [[13-08_메서드_보안|13-08 메서드 보안]] · 🗺 [[13-00_시큐리티_인증과_인가_개요|파트 지도]] · ➡️ 다음: [[13-10_다중_인증_MFA|13-10 다중 인증(MFA)]]
