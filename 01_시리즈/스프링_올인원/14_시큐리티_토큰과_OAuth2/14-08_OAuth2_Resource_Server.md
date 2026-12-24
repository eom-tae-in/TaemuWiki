---
id: "14-08"
title: "OAuth2 Resource Server — API는 토큰을 어떻게 검증할까"
part: "14 Spring Security ③ 토큰 · OAuth2 · 최신 인증"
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

# 14-08. OAuth2 Resource Server — API는 토큰을 어떻게 검증할까

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: API 서버는 들어온 토큰을 어떻게 검증할까?
>
> 이 장을 마치면,
> - 리소스 서버가 **JWT를 스스로 검증**(`issuer-uri`·`jwk-set-uri`, 서명·만료·발급자·대상)하는 방법과 **키 교체**가 어떻게 따라가는지 **설명할 수 있어요**
> - **불투명 토큰 조회(introspection)를** 설정하고(7.1 `RestClientOpaqueTokenIntrospector`), JWT와의 **맞바꿈**(즉시 폐기 vs 조회 비용)을 실행 결과로 비교할 수 있어요
> - 여러 발급자를 믿는 **멀티 테넌시**를 `JwtIssuerAuthenticationManagerResolver`로 구성할 수 있어요
> - 표준 **오류 응답**(`WWW-Authenticate`)과 7.0의 **보호 리소스 메타데이터**(RFC 9728)를 읽을 수 있어요
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[14-02_JWT_인증_구현|14-02 리소스 서버 기본]], [[14-04_OAuth2_핵심_개념|14-04 OAuth 2.0]] · 📌 기준 Spring Security 7.1 · Boot 4.1 (확인 2026-11-11)

> **한 줄 요약**: 리소스 서버의 검증 방식은 둘이에요. **JWT**는 인가 서버의 **공개키(JWK Set)로** **스스로** 검증해 빠르지만, 인가 서버가 폐기해도 **만료까지 통과**해요. **불투명 토큰**은 요청마다 인가 서버에 **물어봐서(introspection)** 폐기가 즉시 반영되지만, 그만큼 인가 서버에 의존해요. Boot에선 `issuer-uri` 한 줄이 디스커버리 → JWK → 발급자 검증까지 해요.

🗺 **지금 어디쯤?** `시큐리티` › `14 Spring Security ③` › **OAuth2 Resource Server** — [[14-02_JWT_인증_구현|14-02]]에서 리소스 서버의 흐름과 권한 매핑을, [[14-07_OAuth2_Client|14-07]]에서 토큰을 **보내는** 쪽을 봤어요. 이 장은 **외부 인가 서버**가 발급한 토큰을 **받는** 쪽을 완성해요. 다음 장 [[14-09_Spring_Authorization_Server|14-09]]에서 그 인가 서버를 직접 만들어요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **`issuer-uri`** | 인가 서버의 발급자 주소. 디스커버리로 JWK Set 주소를 찾고 `iss`도 검증해요 |
| **`jwk-set-uri`** | 공개키 목록 주소(`/oauth2/jwks`). 디스커버리 없이 키만 받을 때 |
| **불투명(opaque) 토큰** | 내용 없는 무작위 문자열. 인가 서버만 의미를 알아요 |
| **토큰 조회(introspection)** | 리소스 서버가 인가 서버의 `/oauth2/introspect`에 "이 토큰 살아 있어?"라고 묻는 것 (RFC 7662) |
| **멀티 테넌시** | 리소스 서버 하나가 **여러 발급자**(테넌트별 인가 서버)의 토큰을 받는 것 |
| **보호 리소스 메타데이터** | 리소스 서버가 "나는 이런 토큰을 받아요"를 알리는 문서 `/.well-known/oauth-protected-resource` (RFC 9728) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 주문 API가 본사 인가 서버(Keycloak)의 토큰을 받기 시작했어요.

1. **공개키를 파일로 복사** — 인가 서버의 공개키를 PEM으로 받아 설정에 넣었어요. 인가 서버가 **키를 교체**한 날, 모든 API가 401을 냈어요.
2. **폐기한 토큰이 계속 통한다** — 보안팀이 유출된 토큰을 인가 서버에서 폐기했는데, 주문 API는 그 토큰을 만료(1시간)까지 받아 줬어요. "폐기했는데 왜 되죠?"
3. **가맹점마다 인가 서버** — 가맹점 체인 두 곳이 각자 인가 서버를 쓰게 되자, API 하나가 **두 발급자**의 토큰을 받아야 했어요.

이 장의 도구들이 각각의 답이에요. 1번은 **`issuer-uri`/`jwk-set-uri`와 `kid` 기반 키 갱신**, 2번은 **불투명 토큰 조회**(또는 짧은 수명), 3번은 **`JwtIssuerAuthenticationManagerResolver`예요**.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 매장 직원(리소스 서버)이 손님의 본사 출입증(액세스 토큰)을 확인하는 두 방식이에요.
>
> - **JWT** = 출입증에 본사 **도장**이 찍혀 있어요. 직원은 본사가 나눠 준 **도장 견본첩**(JWK Set)만 있으면 혼자 확인해요. 빠르고 본사가 바빠도 상관없어요. 대신 본사가 "이 출입증 취소"라고 해도 직원은 **모르고** 유효기간까지 들여보내요.
> - **불투명 토큰** = 출입증엔 **번호만** 있어요. 직원이 매번 본사에 **전화해서** "이 번호 유효해요?"라고 물어요. 취소는 바로 반영되지만, 손님마다 전화해야 하고 본사 전화가 안 되면 아무도 못 들어와요.
> - **도장 교체** = 본사가 새 도장을 만들면 견본첩에 **새 견본을 추가**하고(새 `kid`), 직원은 모르는 도장을 보면 견본첩을 **다시 받아 와요**.
>
> **비유와 실제가 다른 점**: 실제 JWT 리소스 서버도 폐기 확인이 필요하면 조회를 섞거나(중요 API만), 토큰 수명을 짧게 해서 "모르는 시간"을 줄여요([[14-03_토큰_보안_실전|14-03]]).

---

## 4. 🟢 핵심 개념과 동작 원리

**입구는 하나예요.** JWT든 불투명 토큰이든 `oauth2ResourceServer(...)`를 켜면 **`BearerTokenAuthenticationFilter`가** 체인에 들어가 같은 순서로 일해요.

1. 요청에서 토큰을 꺼내요(`BearerTokenAuthenticationConverter`, 기본은 `Authorization: Bearer …` 헤더만).
2. 토큰이 **없으면 그냥 통과**시켜요. 거절은 뒤의 인가 필터 몫이라, `permitAll` 경로는 토큰 없이도 열려요. 토큰이 **있는데 틀리면** 그 자리에서 401이에요.
3. 요청에 맞는 `AuthenticationManager`를 골라 검증을 맡겨요. 이 장의 JWT · 불투명 토큰 · 멀티 테넌시는 전부 **이 매니저만 바꾸는** 설정이에요.
4. 성공하면 결과를 `SecurityContext`에 넣고 계속 진행해요. 세션이 아니라 **요청 속성**에만 저장하니 요청마다 다시 검증해요.

### 4.1 JWT 검증 — `issuer-uri` 한 줄이 하는 일

```mermaid
flowchart LR
    P["spring.security.oauth2.resourceserver<br>.jwt.issuer-uri"] --> S["SupplierJwtDecoder<br>(첫 요청 때 생성)"]
    S --> D["디스커버리<br>/.well-known/openid-configuration"]
    D --> J["jwks_uri → JWK Set<br>(Nimbus 캐시, 모르는 kid면 다시 받기)"]
    S --> V["검증기: JwtTypeValidator · JwtTimestampValidator(60초)<br>· JwtIssuerValidator(issuer)"]
```

| 속성 | 하는 일 |
|---|---|
| `issuer-uri` | 디스커버리로 `jwks_uri` 찾기 + **`iss` 검증**. 가장 권장 |
| `jwk-set-uri` | 키 주소만 직접 지정 (디스커버리 없음, `iss` 검증은 따로) |
| `public-key-location` | PEM 공개키 파일 — 키 교체를 자동으로 못 따라가요 (2절의 1번) |
| `jws-algorithms` | 허용 서명 알고리즘, 기본 `RS256` |
| `audiences` | `aud` 검증 ([[14-01_토큰_기반_인증과_JWT\|14-01]] 함정 3) |

- Boot는 `issuer-uri`로 **`SupplierJwtDecoder`를** 만들어요. 디코더를 **첫 요청 때** 만들어서, 리소스 서버가 인가 서버보다 **먼저 떠도** 기동에 실패하지 않아요(5.1 J0). 컨테이너 기동 순서가 제각각인 환경에서 중요해요.
- **키 교체**: JWT 헤더의 `kid`로 JWK Set에서 키를 골라요. 기본은 Nimbus의 내장 JWK 캐시를 쓰고, 캐시에 **없는 `kid`가** 오면 JWK Set을 다시 받아요. 인가 서버가 새 키를 **미리 JWK Set에 추가**하고, 옛 키로 서명된 토큰이 다 만료된 뒤 옛 키를 빼면 무중단으로 교체돼요. 스프링 캐시를 쓰려면 `NimbusJwtDecoder.withJwkSetUri(...).cache(cache)`.

### 4.2 JWT vs 불투명 토큰

| | JWT (자체 검증) | 불투명 토큰 (조회) |
|---|---|---|
| 검증 | JWK 공개키로 **로컬** | 요청마다 인가 서버 `/oauth2/introspect` |
| 폐기 반영 | **만료까지 통과**(5.2 J2) | **즉시 401**(O2) |
| 인가 서버 장애 시 | 계속 동작(캐시된 키) | **API도 실패** |
| 지연·부하 | 낮음 | 요청마다 네트워크 왕복 |
| 내용 노출 | 클레임이 보임 | 아무것도 안 보임 |
| 인증 객체 | `JwtAuthenticationToken` | `BearerTokenAuthentication` |
| 스프링 설정 | `oauth2ResourceServer(o -> o.jwt(...))` | `o.opaqueToken(t -> t.introspector(...))` |

어느 쪽이든 **표준 흐름은 같아요**([[14-02_JWT_인증_구현|14-02]] 4.1). 차이는 "토큰 문자열 → 인증 객체"를 만드는 한 단계뿐이에요. 실무에선 **JWT + 짧은 수명**이 기본이고, 즉시 폐기가 꼭 필요한 API(결제 등)나 외부에 토큰 내용을 보이면 안 될 때 불투명 토큰을 써요. 조회 결과를 몇 초 캐시해 부하를 줄이기도 해요(그만큼 폐기 반영이 늦어져요).

7.1에서 조회 클라이언트가 `RestTemplate` 기반 `SpringOpaqueTokenIntrospector`에서 **`RestClient` 기반 `RestClientOpaqueTokenIntrospector`로** 하나 더 생겼어요. Boot 4.1의 자동 구성(`opaquetoken.introspection-uri` 속성)은 아직 `SpringOpaqueTokenIntrospector`를 만들어요.

### 4.3 멀티 테넌시 — 여러 발급자

```java
var resolver = JwtIssuerAuthenticationManagerResolver.fromTrustedIssuers(
        "https://auth.gangnam.springcafe.com", "https://auth.busan.springcafe.com");
http.oauth2ResourceServer(o -> o.authenticationManagerResolver(resolver));
```

1. 토큰의 `iss`를 **서명 확인 전에** 읽어요(그래서 위조 가능한 값이에요).
2. `iss`가 **신뢰 목록에 없으면** 즉시 거부(`Invalid issuer`, 5.2 M4).
3. 있으면 그 발급자의 디스커버리·JWK로 만든 `AuthenticationManager`를 (캐시해서) 써요. 여기서 **그 발급자의 키로 서명을 검증**하니, `iss`만 신뢰 발급자로 바꾼 위조 토큰은 서명에서 걸려요(M5).

신뢰 목록은 **고정 목록**이나 `Predicate`로 줘요. "아무 발급자나 디스커버리해서 믿기"는 하지 마세요. 공격자가 자기 인가 서버를 세워 토큰을 만들 수 있어요.

### 4.4 오류 응답과 보호 리소스 메타데이터

| 상황 | 응답 |
|---|---|
| 토큰 없음 | **401** `WWW-Authenticate: Bearer resource_metadata="…/.well-known/oauth-protected-resource"` (P2) |
| 서명·만료·발급자·폐기 | **401** `Bearer error="invalid_token", error_description="…"` (J·O·M) |
| 스코프 부족 | **403** `Bearer error="insufficient_scope"` ([[14-02_JWT_인증_구현\|14-02]] S6) |

7.0부터 401 응답의 `resource_metadata`가 **RFC 9728 보호 리소스 메타데이터** 주소를 알려 줘요. 클라이언트(특히 AI 에이전트·MCP 같은 범용 클라이언트)는 이 문서를 보고 "어느 인가 서버에서, 어떤 방식으로 토큰을 받아야 하는지" 스스로 찾을 수 있어요. 기본 문서엔 `resource`, `bearer_methods_supported: ["header"]`, `tls_client_certificate_bound_access_tokens: true`만 있고(P1), **`authorization_servers`는 비어 있어요**. 쓰려면 `oauth2ResourceServer(o -> o.protectedResourceMetadata(m -> …))`로 채워요.

---

## 5. 🟡 코드로 보기

> [!info] 실행 환경
> [[14-04_OAuth2_핵심_개념|14-04]]의 **내장 인가 서버를 두 대**(AS1, AS2 — 각자 다른 서명 키) 띄우고, 리소스 서버 앱 하나에 **체인 세 개**(`/jwt/**` JWT, `/opaque/**` 불투명 토큰, `/multi/**` 멀티 테넌시)를 두었어요. 리소스 서버를 **인가 서버보다 먼저** 기동했어요. AS1에는 불투명 토큰을 받는 클라이언트(`cafe-ref`, `token.access-token-format=reference`)를 추가했어요.

### 5.1 설정

```properties
spring.security.oauth2.resourceserver.jwt.issuer-uri=http://localhost:9000          # /jwt/** 체인용
```

```java
@Bean @Order(1)
SecurityFilterChain jwt(HttpSecurity http) throws Exception {
    http.securityMatcher("/jwt/**", "/.well-known/**")
        .authorizeHttpRequests(a -> a.anyRequest().hasAuthority("SCOPE_menu:sync"))
        .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()));                   // ① Boot의 issuer-uri 디코더
    return http.build();
}

@Bean @Order(2)
SecurityFilterChain opaque(HttpSecurity http) throws Exception {
    var introspector = RestClientOpaqueTokenIntrospector
        .withIntrospectionUri("http://localhost:9000/oauth2/introspect")
        .clientId("cafe-ref").clientSecret("ref-secret").build();                       // ② 7.1
    http.securityMatcher("/opaque/**")
        .authorizeHttpRequests(a -> a.anyRequest().hasAuthority("SCOPE_menu:sync"))
        .oauth2ResourceServer(o -> o.opaqueToken(t -> t.introspector(introspector)));
    return http.build();
}

@Bean @Order(3)
SecurityFilterChain multi(HttpSecurity http) throws Exception {
    var resolver = JwtIssuerAuthenticationManagerResolver.fromTrustedIssuers(
        "http://localhost:9000", "http://localhost:9100");                               // ③ 신뢰 발급자 고정
    http.securityMatcher("/multi/**")
        .authorizeHttpRequests(a -> a.anyRequest().hasAuthority("SCOPE_menu:sync"))
        .oauth2ResourceServer(o -> o.authenticationManagerResolver(resolver));
    return http.build();
}
```

### 5.2 실행해 보기

```
// 결과 (Boot 4.1.1 · Security 7.1.1, 인가 서버 2대 + 리소스 서버, 실제 HTTP)
J0 JwtDecoder 빈 = SupplierJwtDecoder (인가 서버보다 먼저 기동했는데도 시작 성공)
J1 JWT 토큰 = eyJraWQiOiI2OTg3NTVkNS1k… 조각=3 → /jwt/menu = 200 JwtAuthenticationToken cafe-batch [FACTOR_BEARER, SCOPE_menu:sync]
J2 JWT 폐기(/oauth2/revoke) = 200 → introspect={"active":false} → /jwt/menu 다시 = 200 JwtAuthenticationToken …   ← 폐기돼도 통과
O1 불투명 토큰 = O_KrZcjT684ONqFmX4bd_XMk… (길이 128, 점 0개) → /opaque/menu = 200 BearerTokenAuthentication cafe-ref [FACTOR_BEARER, SCOPE_menu:sync]
O2 불투명 토큰 폐기 = 200 → /opaque/menu 다시 = 401 [Bearer error="invalid_token", error_description="Provided token isn't active"]
O3 JWT를 /opaque에 = 200 BearerTokenAuthentication cafe-batch […]                    ← 조회는 형식과 무관
M1 AS1 토큰 → /multi = 200 JwtAuthenticationToken cafe-batch […]
M2 AS2 토큰 → /multi = 200 JwtAuthenticationToken cafe-batch […]
M3 AS2 토큰 → /jwt(AS1만 신뢰) = 401 [Bearer error="invalid_token", error_description="… Signed JWT rejected: Another algorithm expected, or no matching key(s) found"]
M4 신뢰 안 하는 발급자 토큰 → /multi = 401 [Bearer error="invalid_token", error_description="Invalid issuer"]
M5 iss만 AS1로 위조한 토큰 → /multi = 401 [Bearer error="invalid_token", error_description="… no matching key(s) found"]
P1 /.well-known/oauth-protected-resource = 200 {"resource":"http://127.0.0.1:42385","bearer_methods_supported":["header"],"tls_client_certificate_bound_access_tokens":true}
P2 토큰 없음 = 401 WWW-Authenticate: Bearer resource_metadata="http://127.0.0.1:42385/.well-known/oauth-protected-resource"
```

- **J0**: 리소스 서버를 인가 서버보다 먼저 띄웠는데도 기동 성공. 첫 요청(J1)에서 디스커버리와 JWK를 가져왔어요.
- **J2 vs O2**: 같은 인가 서버에서 폐기했는데, **JWT는 계속 통과**(로컬 검증), **불투명 토큰은 즉시 401**(조회). 이 장의 핵심 맞바꿈이에요.
- **O3**: 스프링 인가 서버는 자기가 발급한 JWT도 조회에 응답해요. 조회 방식은 토큰 형식과 상관없이 "인가 서버에 묻기"예요.
- **M3·M5**: 다른 발급자의 토큰은 **키가 없어서** 서명 단계에서 걸렸어요. `iss`만 바꾼 위조(M5)도 마찬가지예요.
- **M4**: 신뢰 목록에 없는 발급자는 서명 확인 전에 `Invalid issuer`.
- 인증 객체 타입이 JWT는 `JwtAuthenticationToken`, 불투명은 `BearerTokenAuthentication`이에요. 컨트롤러에서 `@AuthenticationPrincipal Jwt`를 쓰는 코드는 불투명 토큰으로 바꾸면 깨져요(`OAuth2AuthenticatedPrincipal`로).

### 5.3 ☕ Spring Café 운영 — 결제 API만 조회 섞기

```java
@Bean
SecurityFilterChain api(HttpSecurity http, OpaqueTokenIntrospector introspector) throws Exception {
    http.authorizeHttpRequests(a -> a
            .requestMatchers("/payments/**").access(activeTokenOnly(introspector))      // 결제는 폐기 즉시 반영
            .anyRequest().hasAuthority("SCOPE_order:read"))
        .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()));                    // 나머지는 JWT 로컬 검증
    return http.build();
}

AuthorizationManager<RequestAuthorizationContext> activeTokenOnly(OpaqueTokenIntrospector introspector) {
    return (auth, ctx) -> {
        if (!(auth.get() instanceof JwtAuthenticationToken jwt)) return new AuthorizationDecision(false);
        try { introspector.introspect(jwt.getToken().getTokenValue()); return new AuthorizationDecision(true); }   // 비활성이면 예외
        catch (OAuth2IntrospectionException e) { return new AuthorizationDecision(false); }
    };
}
```

대부분의 API는 JWT로 빠르게, **폐기 즉시 반영이 필요한 경로만** 조회를 덧붙이는 절충이에요(미실행 스케치). 조회 결과는 짧게(수 초) 캐시해 부하를 줄일 수 있어요.

> [!example] 🧪 직접 해보기
> 1. 5.1의 `issuer-uri`를 `jwk-set-uri=http://localhost:9000/oauth2/jwks`로 바꾸고 다른 발급자의 토큰(서명은 같은 키)을 넣어 보세요. `iss` 검증이 빠져 있다는 걸 확인하고 `JwtIssuerValidator`를 추가해요.
> 2. 인가 서버를 재시작(새 키)한 뒤 새 토큰으로 J1을 다시 해 보세요. 리소스 서버를 재시작하지 않아도 모르는 `kid`라서 JWK Set을 다시 받아 통과해요.
> 3. `oauth2ResourceServer(o -> o.protectedResourceMetadata(m -> m.protectedResourceMetadataCustomizer(b -> b.authorizationServer("http://localhost:9000"))))`로 채우고 P1을 다시 확인해 보세요. 문서에 `authorization_servers`가 생겨요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "인가 서버에서 토큰을 폐기하면 모든 API가 바로 거부한다"
> **왜 그렇게 생각하기 쉬울까?** 폐기 엔드포인트가 200을 돌려주니까요.
> ✅ **사실**: JWT를 **로컬에서 검증**하는 리소스 서버는 폐기를 몰라요(5.2 J2). 폐기가 즉시 통하려면 불투명 토큰(조회)이나 차단 목록([[14-03_토큰_보안_실전|14-03]])이 필요해요. JWT라면 수명을 짧게 잡아요.

> [!failure] ❌ 오해 2: "`public-key-location`으로 공개키를 박아 두면 디스커버리 의존이 없어 더 안전하다"
> **왜 그렇게 생각하기 쉬울까?** 네트워크 호출이 줄어드니까요.
> ✅ **사실**: 인가 서버가 키를 교체하면 **배포 전까지 전부 401**이에요(2절). `issuer-uri`/`jwk-set-uri`는 `kid`로 새 키를 자동으로 받아요. 기동 시점 의존도 `SupplierJwtDecoder`가 첫 요청까지 미뤄요(J0).

> [!failure] ❌ 오해 3: "멀티 테넌시는 토큰의 `iss`를 보고 그 주소의 디스커버리를 따라가면 된다"
> **왜 그렇게 생각하기 쉬울까?** 발급자가 늘 때마다 설정을 고치기 귀찮으니까요.
> ✅ **사실**: `iss`는 서명 확인 **전에** 읽는 값이라 공격자가 마음대로 써요. 신뢰하지 않는 주소를 따라가면 **공격자의 인가 서버 키로 공격자의 토큰을 검증**하게 돼요. 신뢰 발급자 목록(또는 DB 기반 `Predicate`)을 꼭 둬요(M4).

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 인가 서버 장애가 곧 API 장애
> **증상**: 인가 서버 점검 중에 불투명 토큰을 쓰는 API가 전부 401·500이 났어요.
> **원인**: 조회 방식은 요청마다 인가 서버에 물어요.
> **해결**: 꼭 필요한 곳만 조회(5.3), 조회 결과 짧은 캐시, 인가 서버 이중화. JWT는 캐시된 키로 계속 동작해요.

> [!warning] ⚠️ 함정 2: `iss` 불일치로 전부 401
> **증상**: 리소스 서버는 `https://auth.springcafe.com`을 기대하는데, 토큰 `iss`는 `http://auth:9000`.
> **원인**: 인가 서버가 내부 주소로 자신을 인식했어요([[14-05_OpenID_Connect|14-05]] 함정 1과 같은 원인).
> **해결**: 인가 서버 `issuer`를 공개 주소로 고정, 리소스 서버 `issuer-uri`도 같은 문자열로.

> [!warning] ⚠️ 함정 3: JWT 전용 코드가 불투명 토큰에서 깨짐
> **증상**: 조회 방식으로 바꾸자 `@AuthenticationPrincipal Jwt jwt`가 `null`이에요.
> **원인**: 인증 객체가 `BearerTokenAuthentication`, principal은 `OAuth2AuthenticatedPrincipal`이에요(5.2).
> **해결**: 공통 코드는 `Authentication#getName()`이나 `@AuthenticationPrincipal OAuth2AuthenticatedPrincipal`처럼 **두 방식에 다 맞는 타입**으로 써요.

**베스트 프랙티스**

- **`issuer-uri` 사용** — 키 교체 자동, `iss` 검증, 지연 생성.
- **`audiences` 설정** — 다른 서비스용 토큰 거부.
- **기본은 JWT + 짧은 수명**, 즉시 폐기가 필요한 곳만 조회.
- **멀티 테넌시는 신뢰 목록 필수**.
- **401/403 응답은 표준 그대로** — 클라이언트가 `invalid_token`이면 갱신, `insufficient_scope`면 재동의로 분기.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 0 — 입구 `BearerTokenAuthenticationFilter` (펼치기)
> - `doFilterInternal()`: `authenticationConverter.convert(request)` → `null`이면 `filterChain.doFilter()`로 통과, 형식이 깨졌으면 곧바로 `BearerTokenAuthenticationEntryPoint#commence()` → 아니면 `authenticationManagerResolver.resolve(request).authenticate(...)`.
> - 생성자가 `AuthenticationManager` 대신 **`AuthenticationManagerResolver<HttpServletRequest>`를** 받을 수 있어서, 4.3의 멀티 테넌시가 필터를 바꾸지 않고 끼워져요. 7.0부터 토큰 꺼내기는 `AuthenticationConverter`가 맡고 `setBearerTokenResolver()`는 deprecated예요.
> - 결과가 **DPoP에 묶인 토큰**이면 `invalid_token`으로 거부해요. 소유 증명이 필요한 토큰을 일반 Bearer로 낮춰 쓰는 것을 막으려는 거예요.
>
> 📁 `spring-security-oauth2-resource-server/.../web/authentication/BearerTokenAuthenticationFilter.java`

> [!info]- 🔬 소스 코드로 확인 1 — Boot의 디코더·조회기 (펼치기)
> - `JwtDecoderConfiguration#jwtDecoderByIssuerUri()`는 `new SupplierJwtDecoder(this::supplyJwtDecoder)`를 돌려줘요. 공급자는 `NimbusJwtDecoder.withIssuerLocation(issuer)` → 기본 검증기 + `audiences`가 있으면 대상 검증기를 붙여요.
> - `OpaqueTokenIntrospectionConfiguration`은 `SpringOpaqueTokenIntrospector`를 만들어요(Boot 4.1.1). Spring Security 7.1의 `RestClientOpaqueTokenIntrospector`(`@since 7.1`, `withIntrospectionUri(...).clientId(...).clientSecret(...)`)는 직접 빈으로 등록해요.
>
> 📁 `spring-boot-security-oauth2-resource-server/.../JwtDecoderConfiguration.java`, `OpaqueTokenIntrospectionConfiguration.java` / `spring-security-oauth2-resource-server/.../introspection/RestClientOpaqueTokenIntrospector.java`

> [!info]- 🔬 소스 코드로 확인 2 — JWK 캐시 (펼치기)
> - `NimbusJwtDecoder.JwkSetUriJwtDecoderBuilder`: 기본 `cache = new NoOpCache("default")`이고, 그 경우 `JWKSourceBuilder.create(…).refreshAheadCache(false).cache(true)` — 즉 **Nimbus 내장 캐시**를 써요. `cache(Cache)`로 스프링 캐시를 주면 내장 캐시 대신 그걸 써요. 캐시에 없는 `kid`가 오면 JWK Set을 다시 받아요(`JWKSetCacheRefreshEvaluator`).
>
> 📁 `spring-security-oauth2-jose/.../jwt/NimbusJwtDecoder.java`

> [!info]- 🔬 소스 코드로 확인 3 — 멀티 테넌시와 메타데이터 (펼치기)
> - `JwtIssuerAuthenticationManagerResolver.fromTrustedIssuers(String... | Collection | Predicate)`: 요청의 Bearer 토큰에서 `iss`만 파싱 → 신뢰 여부 확인(아니면 `Invalid issuer`) → 발급자별 `JwtAuthenticationProvider`(`JwtDecoders.fromIssuerLocation`)를 만들어 캐시.
> - `OAuth2ProtectedResourceMetadataFilter`(`@since 7.0`, `/.well-known/oauth-protected-resource`), `OAuth2ResourceServerConfigurer#protectedResourceMetadata(...)`로 문서 내용을 바꿔요. `BearerTokenAuthenticationEntryPoint`가 401에 `resource_metadata`를 붙여요(7.1에서 값 결정 함수 교체 가능).
>
> 📁 `spring-security-oauth2-resource-server/.../authentication/JwtIssuerAuthenticationManagerResolver.java`, `.../web/OAuth2ProtectedResourceMetadataFilter.java` / `spring-security-config/.../OAuth2ResourceServerConfigurer.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | 5.1 | JWT 리소스 서버 | |
> | 5.2 | 불투명 토큰 조회, `NimbusJwtDecoder` | |
> | 5.3 | `JwtIssuerAuthenticationManagerResolver` 멀티 테넌시 | |
> | 5.6 | `SpringOpaqueTokenIntrospector` | |
> | 6.5 | DPoP 증명 토큰 지원 ([[14-03_토큰_보안_실전\|14-03]]) | 발신자 제약 |
> | **7.0 (2025-11)** | RFC 9728 보호 리소스 메타데이터, `FACTOR_BEARER`, `JwtTypeValidator` 기본 | 범용 클라이언트 탐색 |
> | **7.1** | `RestClientOpaqueTokenIntrospector`, `DPoPAuthenticationEntryPoint` | `RestClient` 전환 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **JWT**: JWK로 로컬 검증 — 빠르고 독립적, 폐기는 만료까지 모름. **불투명**: 매번 조회 — 즉시 폐기, 인가 서버 의존.
> - **`issuer-uri`** = 디스커버리 + JWK(`kid`로 키 교체 자동) + `iss` 검증, Boot는 `SupplierJwtDecoder`로 지연 생성.
> - **멀티 테넌시** = `JwtIssuerAuthenticationManagerResolver` + **신뢰 목록**.
> - 오류: 없음 401(+`resource_metadata`) · 무효 401 `invalid_token` · 부족 403 `insufficient_scope`. 7.0 RFC 9728 메타데이터.
> - 🔑 **한 문장 암기**: "**도장 견본첩으로 혼자 확인(JWT)하거나, 매번 본사에 전화(조회)하거나 — 취소를 바로 알려면 전화.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[14-02_JWT_인증_구현|14-02 리소스 서버 기본]], [[14-03_토큰_보안_실전|14-03 폐기 전략]], [[14-05_OpenID_Connect|14-05 디스커버리]]
- 이 장을 기반으로 하는 개념: [[14-09_Spring_Authorization_Server|14-09 인가 서버]], [[14-11_보안_아키텍처_실전|14-11 MSA 검증 위치]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.1의 리소스 서버에 다음 요청을 보내면?
- (a) AS1의 불투명 토큰(활성) → `/jwt/menu`
- (b) AS2의 JWT → `/opaque/menu` (조회는 AS1에)
- (c) AS1의 JWT, 폐기 후 → `/multi/menu`

> [!success]- 정답과 해설
> (a) **401 `invalid_token`** — `error_description="… Malformed token"`. JWT 체인은 점 없는 문자열을 JWT로 파싱하지 못해요.
> (b) **401** `error_description="Provided token isn't active"` — AS1에 AS2의 토큰을 물으니 AS1은 모르는 토큰이라 비활성으로 답해요.
> (c) **200** — 멀티 테넌시 체인도 JWT 로컬 검증이라 폐기를 몰라요(J2와 같은 이유).

**문제 2. (버그 찾기)** 테넌트가 계속 늘어나는 SaaS의 설정이에요. 보안 문제는?

```java
var resolver = new JwtIssuerAuthenticationManagerResolver(issuer -> {
    JwtDecoder decoder = JwtDecoders.fromIssuerLocation(issuer);        // 토큰의 iss를 그대로 따라감
    var provider = new JwtAuthenticationProvider(decoder);
    return provider::authenticate;
});
```

> [!success]- 정답과 해설
> **어떤 발급자든 믿어요.** 공격자가 `https://evil.example`에 인가 서버를 띄우고 그 키로 서명한 토큰(`iss=https://evil.example`, `scope=admin`)을 보내면, 리소스 서버가 그 디스커버리·키로 검증해 통과시켜요. 신뢰하는 테넌트 발급자를 **DB 목록으로 조회하는 `Predicate`를** `fromTrustedIssuers(...)`에 주거나, 위 함수 안에서 목록에 없는 `iss`는 거부해야 해요(오해 3).

**문제 3. (설계 선택)** 각 API에 맞는 방식은? ⓐ JWT 로컬 검증 ⓑ 불투명 토큰 조회 ⓒ JWT + 특정 경로만 조회
- (A) 메뉴 조회 API (초당 수천 요청, 폐기 지연 5분 허용)
- (B) 외부 파트너에게 공개하는 API, 토큰 내용을 파트너가 보면 안 됨
- (C) 주문 API는 빠르게, 단 환불만 폐기 즉시 반영

> [!success]- 정답과 해설
> (A) **ⓐ** + 짧은 수명. (B) **ⓑ** — 불투명 토큰이라 내용이 안 보여요(또는 JWE). (C) **ⓒ**(5.3).

---

## 12. 🎤 면접 질문

> [!question]- Q. 리소스 서버에서 JWT와 불투명 토큰 검증의 차이는요?
> JWT는 인가 서버의 JWK Set 공개키로 서명·만료·발급자·대상을 로컬에서 검증해 빠르고 인가 서버 장애에도 동작하지만, 인가 서버에서 폐기해도 만료까지 통과합니다. 불투명 토큰은 요청마다 인가 서버의 introspection 엔드포인트에 물어 폐기가 즉시 반영되고 내용도 숨겨지지만, 지연과 인가 서버 의존이 생깁니다. 보통은 JWT와 짧은 수명을 쓰고, 즉시 폐기가 필요한 경로만 조회를 섞습니다.
>
> ↳ **꼬리 질문**: 인가 서버가 키를 바꾸면요? → `issuer-uri`나 `jwk-set-uri`를 쓰면 토큰의 `kid`가 캐시에 없을 때 JWK Set을 다시 받아 자동으로 따라갑니다. 인가 서버는 새 키를 먼저 추가하고 옛 키는 그 키로 서명한 토큰이 다 만료된 뒤 뺍니다.

> [!question]- Q. 여러 인가 서버의 토큰을 받으려면요?
> `JwtIssuerAuthenticationManagerResolver.fromTrustedIssuers(...)`로 신뢰 발급자 목록을 주고 `authenticationManagerResolver`로 설정합니다. 토큰의 `iss`로 발급자별 검증기를 골라 그 발급자의 키로 서명을 확인합니다. `iss`는 서명 전에 읽는 값이라 목록 없이 따라가면 공격자의 인가 서버를 믿게 되므로 신뢰 목록이 필수입니다.

---

## ✅ 셀프 체크

- [ ] `issuer-uri`가 하는 일(디스커버리 · JWK · `iss` 검증 · 지연 생성)을 설명할 수 있다
- [ ] JWT와 불투명 토큰의 폐기 반영·장애 영향 차이를 실행 결과로 말할 수 있다
- [ ] `RestClientOpaqueTokenIntrospector`로 조회를 설정할 수 있다
- [ ] 멀티 테넌시를 신뢰 목록과 함께 구성할 수 있다
- [ ] 401/403 `WWW-Authenticate`와 RFC 9728 메타데이터를 읽을 수 있다

## 📚 참고 자료

- [Spring Security Reference — OAuth 2.0 Resource Server: JWT](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html) · [Opaque Token](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/opaque-token.html) · [Multitenancy](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/multitenancy.html) · [Protected Resource Metadata](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/protected-resource-metadata.html) — 7.1.1 태그로 확인 2026-11-11
- [RFC 7662 — Token Introspection](https://www.rfc-editor.org/rfc/rfc7662) · [RFC 7009 — Token Revocation](https://www.rfc-editor.org/rfc/rfc7009) · [RFC 9728 — Protected Resource Metadata](https://www.rfc-editor.org/rfc/rfc9728) · [RFC 6750 — Bearer Token Usage](https://www.rfc-editor.org/rfc/rfc6750)
- 소스 대조: `spring-security-oauth2-resource-server` 7.1.1 — `BearerTokenAuthenticationFilter`(2026-12-23 추가), `RestClientOpaqueTokenIntrospector`, `JwtIssuerAuthenticationManagerResolver`, `OAuth2ProtectedResourceMetadataFilter` / `spring-security-oauth2-jose` 7.1.1 — `NimbusJwtDecoder`(JWK 캐시) / `spring-boot-security-oauth2-resource-server` 4.1.1 — `JwtDecoderConfiguration`, `OpaqueTokenIntrospectionConfiguration`
- 실행 확인: 인가 서버 2대 + 리소스 서버 1대로 지연 디코더(J0), JWT 폐기 후 통과(J2), 불투명 토큰 조회·폐기(O1\~O3), 멀티 테넌시(M1\~M5), 보호 리소스 메타데이터(P1·P2), 연습 문제 1의 답 — Boot 4.1.1 · Security 7.1.1 · JDK 21. 5.3의 경로별 조회 섞기는 실행하지 않았어요.

---

⬅️ 이전: [[14-07_OAuth2_Client|14-07 OAuth2 Client]] · 🗺 [[14-00_시큐리티_토큰과_OAuth2_개요|파트 지도]] · ➡️ 다음: [[14-09_Spring_Authorization_Server|14-09 Spring Authorization Server]]
