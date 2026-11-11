---
id: "14-09"
title: "Spring Authorization Server — 우리 회사의 OAuth2·OIDC 서버"
part: "14 Spring Security ③ 토큰 · OAuth2 · 최신 인증"
track: "시큐리티"
type: chapter
level: 심화
status: 완료
animation: 없음
star: false
verified: 2026-11-11
versions: "Spring Security 7.1 (Authorization Server 포함) · Spring Boot 4.1"
tags: [spring, spring/security]
---

# 14-09. Spring Authorization Server — 우리 회사의 OAuth2·OIDC 서버

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 우리 회사만의 OAuth2·OIDC 서버를 만들려면?
>
> 이 장을 마치면,
> - Spring Security 7에 **통합된 Authorization Server**의 구성(엔드포인트 · `RegisteredClient` · 저장소 · 키)을 **설명할 수 있어요**
> - Boot **속성만으로** 띄우는 방법과 **자바 설정 + JDBC 저장소**로 운영형을 만드는 방법을 고를 수 있어요
> - **토큰 커스터마이징**(`OAuth2TokenCustomizer`)과 토큰 설정(수명 · 갱신 토큰 회전)을 하고, JDBC 저장 시의 **직렬화 함정**을 피할 수 있어요
> - **기본으로 꺼진 기능**(기기 흐름 · PAR · 동적 클라이언트 등록)을 켜고, **Keycloak 같은 제품과 비교**해 선택할 수 있어요
>
> ⏱ 45분 · 난이도 🔴 심화 · 선수 지식: [[14-04_OAuth2_핵심_개념|14-04 OAuth 2.0]], [[14-05_OpenID_Connect|14-05 OIDC]], [[14-08_OAuth2_Resource_Server|14-08 리소스 서버]] · 📌 기준 Spring Security 7.1 · Boot 4.1 (확인 2026-11-11)

> **한 줄 요약**: Spring Authorization Server(SAS)는 스프링 시큐리티 위에 **OAuth 2.1·OIDC 인가 서버**를 조립하는 프레임워크예요. 7.0부터 **스프링 시큐리티의 한 모듈**(`spring-security-oauth2-authorization-server`)이 되었어요. **클라이언트(`RegisteredClient`) · 인가 기록(`OAuth2AuthorizationService`) · 동의 · 서명 키(`JWKSource`)**를 빈으로 주면 인가·토큰·JWK·조회·폐기·UserInfo 엔드포인트가 생기고, 토큰 내용은 `OAuth2TokenCustomizer`로 바꿔요. **"완제품"이 아니라 "부품 상자"**라서, 로그인 화면·회원 관리·관리 콘솔은 우리가 만들어요.

🗺 **지금 어디쯤?** `시큐리티` › `14 Spring Security ③` › **Spring Authorization Server** — [[14-04_OAuth2_핵심_개념|14-04]]~[[14-08_OAuth2_Resource_Server|14-08]]의 실험에서 계속 써 온 그 인가 서버를 이번엔 **직접 조립**해요. 다음 장 [[14-10_패스워드리스_인증|14-10]]은 그 로그인 화면에 붙일 패스키·일회용 토큰이에요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **SAS (Spring Authorization Server)** | 스프링으로 만드는 OAuth2·OIDC **인가 서버** 구현. 7.0부터 스프링 시큐리티 모듈 |
| **`RegisteredClient`** | 인가 서버에 **등록된 클라이언트** 한 개(ID·비밀·그랜트·redirect·스코프·설정) |
| **`OAuth2Authorization`** | 인가 **한 건의 기록**(누가·어느 클라이언트에·어떤 토큰들을). `OAuth2AuthorizationService`가 저장 |
| **`OAuth2AuthorizationConsent`** | 사용자가 클라이언트에 **허락한 스코프** 기록 |
| **`JWKSource`** | 토큰 서명에 쓰는 **키 묶음** |
| **`AuthorizationServerSettings`** | 발급자(`issuer`)와 엔드포인트 경로 |
| **`OAuth2TokenCustomizer`** | 발급 직전에 토큰 클레임·헤더를 **고치는** 훅 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**는 앱·웹·POS·파트너사 API가 늘면서 각자 로그인을 만들었어요([[13-11_엔터프라이즈_인증|13-11]] 2절과 비슷해요).

1. **서비스마다 로그인** — 주문 앱, 포인트 웹, 파트너 포털이 각자 회원 테이블과 토큰 발급 코드를 가졌어요. [[14-02_JWT_인증_구현|14-02]]의 `/token`이 세 벌이었죠.
2. **파트너 연동 요청** — 배달 플랫폼이 "OAuth로 고객 동의를 받아 주문 내역을 가져가고 싶다"고 했어요. 동의 화면, 클라이언트 등록, 스코프, 갱신 토큰을 제대로 갖춘 서버가 필요했어요.
3. **외부 제품은 부담** — Keycloak을 검토했지만, 회원 DB·로그인 화면·사내 규칙을 깊게 바꿔야 해서 운영팀이 부담스러워했어요.

SAS는 3번의 중간 지점이에요. 표준 엔드포인트와 보안 검증은 **프레임워크가** 하고, 회원·화면·규칙은 **스프링 코드로** 우리 방식대로 붙여요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 본사에 **발레 키 발급 창구**([[14-04_OAuth2_핵심_개념|14-04]])를 직접 차려요.
>
> - **`RegisteredClient`** = 창구에 비치한 **제휴 업체 명부**(업체 코드, 비밀번호, 받을 수 있는 키 종류, 돌려보낼 주소).
> - **`OAuth2AuthorizationService`** = **발급 대장**. 누구에게 어떤 키를 언제 줬는지 적어 둬요. 회수(폐기)·조회도 이 대장으로.
> - **`JWKSource`** = 창구의 **도장**. 도장 견본(공개키)은 `/oauth2/jwks` 게시판에 붙여 둬요.
> - **`OAuth2TokenCustomizer`** = 발급 직전에 키에 **추가 표식**(직급 등)을 새기는 직원.
>
> **비유와 실제가 다른 점**: 창구 건물(로그인 화면), 손님 명부(회원 DB), 창구 관리 프로그램(클라이언트 관리 화면)은 **SAS에 들어 있지 않아요**. 프레임워크는 "창구 업무 규칙"까지만 줘요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 엔드포인트 — 기본으로 켜지는 것과 직접 켜는 것

| 엔드포인트 | 경로 | 기본 |
|---|---|---|
| 인가 | `/oauth2/authorize` | ✅ |
| 토큰 | `/oauth2/token` | ✅ (authorization_code · client_credentials · refresh_token · **token-exchange** · device_code 그랜트) |
| JWK Set | `/oauth2/jwks` | ✅ |
| 토큰 조회 · 폐기 | `/oauth2/introspect` · `/oauth2/revoke` | ✅ |
| 인가 서버 메타데이터 | `/.well-known/oauth-authorization-server` | ✅ |
| OIDC: 디스커버리 · UserInfo · 로그아웃 | `/.well-known/openid-configuration` · `/userinfo` · `/connect/logout` | `.oidc(...)`로 켬 (Boot 기본 체인은 켬) |
| 기기 인가 · 기기 확인 | `/oauth2/device_authorization` · `/oauth2/device_verification` | ❌ `deviceAuthorizationEndpoint(...)` |
| PAR (RFC 9126) | `/oauth2/par` | ❌ `pushedAuthorizationRequestEndpoint(...)` |
| 동적 클라이언트 등록 (OIDC) | `/connect/register` | ❌ `oidc(o -> o.clientRegistrationEndpoint(...))` |

5.2의 메타데이터에서 기기 인가는 켰으니 보이고, PAR은 안 켜서 `null`이었어요. `code_challenge_methods_supported`는 **`["S256"]`만**이에요.

### 4.2 두 가지 시작 방법

| | **Boot 속성만** | **자바 설정** |
|---|---|---|
| 클라이언트 | `spring.security.oauth2.authorizationserver.client.<id>.*` → 메모리 저장 | `RegisteredClientRepository` 빈 (JDBC 등) |
| 인가 기록 · 동의 | 메모리 | `JdbcOAuth2AuthorizationService` · `JdbcOAuth2AuthorizationConsentService` |
| 서명 키 | **기동할 때마다 새 RSA 키 생성** | `JWKSource` 빈으로 고정 키 |
| 체인 | Boot 기본 두 체인(인가 서버 + 폼 로그인) | 직접 구성 (기기·PAR·동적 등록 켜기) |
| 쓰는 곳 | 학습·개발·테스트 ([[14-04_OAuth2_핵심_개념\|14-04]]~[[14-08_OAuth2_Resource_Server\|14-08]]) | **운영** |

속성 방식의 키 자동 생성이 운영에서 위험한 이유: 재시작하면 키가 바뀌어 **이미 나간 토큰을 리소스 서버가 검증할 수 없게** 돼요(옛 `kid`가 사라짐). 인스턴스가 여러 대면 **서로 다른 키**로 서명해요. [[14-08_OAuth2_Resource_Server|14-08]]의 AS1·AS2가 서로의 토큰을 못 받은 것(M3)도 이 때문이에요.

### 4.3 운영형 구성 요소

```mermaid
flowchart TB
    subgraph SAS["Spring Authorization Server"]
        EP["엔드포인트 필터들<br>authorize · token · jwks · introspect · revoke · userinfo …"]
        RC[("RegisteredClientRepository<br>oauth2_registered_client")]
        AZ[("OAuth2AuthorizationService<br>oauth2_authorization")]
        CS[("OAuth2AuthorizationConsentService<br>oauth2_authorization_consent")]
        K["JWKSource<br>(키스토어 · KMS)"]
        TC["OAuth2TokenCustomizer"]
    end
    U["UserDetailsService / 로그인 화면<br>(우리가 만듦)"] --> EP
    EP --> RC & AZ & CS
    EP --> K
    EP --> TC
```

- **JDBC 스키마**는 jar 안에 있어요: `org/springframework/security/oauth2/server/authorization/oauth2-authorization-schema.sql`, `…/oauth2-authorization-consent-schema.sql`, `…/client/oauth2-registered-client-schema.sql`. 5.1은 `spring.sql.init.schema-locations`로 H2에 만들었어요.
- `oauth2_authorization` 테이블엔 **토큰 값 자체**(액세스·갱신·코드)가 저장돼요(5.2 J). DB 접근 통제와 저장 시 암호화를 고려해요.
- 사용자 인증은 평범한 스프링 시큐리티예요. 폼 로그인·MFA([[13-10_다중_인증_MFA|13-10]])·패스키([[14-10_패스워드리스_인증|14-10]])·LDAP([[13-11_엔터프라이즈_인증|13-11]]) 무엇이든 붙여요.

### 4.4 토큰 설정과 커스터마이징

| 설정 (`TokenSettings`) | 기본값 | 5.1 |
|---|---|---|
| `accessTokenTimeToLive` | 5분 | 10분 |
| `refreshTokenTimeToLive` | 60분 | |
| `reuseRefreshTokens` | `true` (회전 안 함) | **`false`** (회전) |
| `accessTokenFormat` | `self-contained`(JWT) | 불투명은 `reference` ([[14-08_OAuth2_Resource_Server\|14-08]]) |
| `authorizationCodeTimeToLive` · `deviceCodeTimeToLive` | 5분 | |

- **회전**: `reuseRefreshTokens(false)`면 갱신할 때마다 새 갱신 토큰을 주고 옛 것은 무효(5.2 A2·A3). 다만 SAS는 옛 토큰이 다시 와도 **가족 전체를 폐기하지는 않아요**(A4: 최신 토큰은 계속 유효). [[14-03_토큰_보안_실전|14-03]]의 재사용 탐지가 필요하면 커스텀 Provider로 더해야 해요.
- **`OAuth2TokenCustomizer<JwtEncodingContext>`**: 토큰 종류(`ACCESS_TOKEN`, `id_token`), 그랜트, principal을 보고 클레임을 더해요. 5.1은 사용자 토큰에만 `roles`를 넣었어요(client_credentials 토큰엔 사용자 없음).
- **JDBC 저장 시 주의**: 인가 기록엔 토큰 클레임이 **Jackson 3 + 다형성 타입 검증기**로 JSON 저장돼요. 커스터마이저에서 `List.of(...)`·`stream().toList()` 같은 **불변 컬렉션**을 클레임 값으로 넣으면 기록을 다시 읽을 때 `InvalidTypeIdException: Could not resolve type id 'java.util.ImmutableCollections$ListN'`으로 **갱신 요청이 500**이 났어요(5.3). `new ArrayList<>(…)`처럼 허용된 타입으로 넣어요. 메모리 저장소에선 안 드러나서 운영에서야 터지는 함정이에요.

### 4.5 기기 흐름 · 동적 클라이언트 등록

- **기기 흐름**: `deviceAuthorizationEndpoint`를 켜면 기기 확인 엔드포인트도 함께 켜져요. 5.2 D: TV가 `user_code`를 받고 폴링하면 `authorization_pending`, 휴대폰(로그인된 브라우저)에서 `/oauth2/device_verification?user_code=…` → **동의 화면** → 제출하면 TV의 다음 폴링에서 토큰이 나와요.
- **동적 클라이언트 등록**(OIDC DCR): 파트너가 `client.create` 스코프의 **초기 액세스 토큰**으로 `POST /connect/register`를 부르면 `client_id`·`client_secret`·`registration_access_token`을 돌려줘요(5.2 R, 201). 7.1.1의 기본 검증기는 등록 요청의 **`scope`를 거부**해요(`invalid_scope`). 스스로 스코프를 달고 들어오는 권한 상승을 막는 기본값이라, 스코프는 관리자가 따로 부여해요.

### 4.6 SAS vs Keycloak 같은 제품

| | **Spring Authorization Server** | **Keycloak · Okta · Entra ID 등** |
|---|---|---|
| 성격 | 프레임워크(부품) — 코드로 조립 | 완제품 — 설정·콘솔로 운영 |
| 로그인 화면·회원 관리·관리 콘솔 | **직접 만듦** | 기본 제공 |
| 사내 규칙·기존 회원 DB 연동 | 자유로움(스프링 코드) | SPI·확장으로, 제품 방식에 맞춰야 |
| 소셜·SAML·LDAP 브로커링 | 직접 조립 | 대부분 기본 제공 |
| 운영 부담 | 우리 애플리케이션처럼 배포·패치 | 제품 업그레이드·클러스터 운영 |
| 잘 맞는 곳 | 스프링 팀이 운영하는 **맞춤형** 인가 서버, 임베디드 | 범용 SSO, 관리 기능이 필요한 조직, 빠른 도입 |

어느 쪽이든 **리소스 서버·클라이언트 쪽 코드는 같아요**([[14-06_OAuth2_Login_소셜_로그인|14-06]]~[[14-08_OAuth2_Resource_Server|14-08]]). 표준을 지키니 나중에 바꿔도 `issuer-uri`만 바뀌어요.

---

## 5. 🟡 코드로 보기

> [!info] 실행 환경
> Boot 4.1.1 · Security 7.1.1 · H2 메모리 DB. Boot의 인가 서버 **자동 구성은 끄고**(`OAuth2AuthorizationServerAutoConfiguration` 제외) 자바 설정으로 조립했어요. 클라이언트 요청은 `HttpClient`로 보냈어요.

### 5.1 운영형 인가 서버 조립

```java
@Bean @Order(1)
SecurityFilterChain authorizationServer(HttpSecurity http) throws Exception {
    http.oauth2AuthorizationServer(as -> {
            http.securityMatcher(as.getEndpointsMatcher());
            as.oidc(o -> o.clientRegistrationEndpoint(Customizer.withDefaults()))          // ① OIDC + 동적 등록
              .deviceAuthorizationEndpoint(Customizer.withDefaults())                      // ② 기기 흐름
              .deviceVerificationEndpoint(Customizer.withDefaults());
        })
        .authorizeHttpRequests(a -> a.anyRequest().authenticated())
        .exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(
            new LoginUrlAuthenticationEntryPoint("/login"), new MediaTypeRequestMatcher(MediaType.TEXT_HTML)))
        .oauth2ResourceServer(rs -> rs.jwt(Customizer.withDefaults()));                   // UserInfo·등록 엔드포인트가 토큰을 받음
    return http.build();
}

@Bean @Order(2)
SecurityFilterChain login(HttpSecurity http) throws Exception {                           // 사용자 로그인 화면 (우리 몫)
    http.authorizeHttpRequests(a -> a.anyRequest().authenticated()).formLogin(Customizer.withDefaults());
    return http.build();
}

@Bean
RegisteredClientRepository registeredClients(JdbcTemplate jdbc) {
    var repo = new JdbcRegisteredClientRepository(jdbc);                                  // ③ JDBC
    repo.save(RegisteredClient.withId(UUID.randomUUID().toString())
        .clientId("cafe-web").clientSecret("{bcrypt}…")
        .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
        .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
        .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
        .redirectUri("https://cafe.springcafe.com/login/oauth2/code/cafe")
        .scope(OidcScopes.OPENID).scope("order:read")
        .tokenSettings(TokenSettings.builder().accessTokenTimeToLive(Duration.ofMinutes(10))
            .reuseRefreshTokens(false).build())                                           // ④ 회전
        .build());
    // cafe-tv(device_code), registrar(client_credentials, scope client.create)도 같은 방식으로 저장
    return repo;
}

@Bean OAuth2AuthorizationService authorizationService(JdbcTemplate jdbc, RegisteredClientRepository repo) {
    return new JdbcOAuth2AuthorizationService(jdbc, repo);
}
@Bean OAuth2AuthorizationConsentService consentService(JdbcTemplate jdbc, RegisteredClientRepository repo) {
    return new JdbcOAuth2AuthorizationConsentService(jdbc, repo);
}

@Bean JWKSource<SecurityContext> jwkSource(KeyStoreKeys keys) {                           // ⑤ 고정 키
    RSAKey current = keys.load("cafe-2026-11");                                            // 키스토어·KMS에서
    return new ImmutableJWKSet<>(new JWKSet(List.of(current /*, 다음 키 */)));
}

@Bean AuthorizationServerSettings settings() {
    return AuthorizationServerSettings.builder().issuer("https://auth.springcafe.com").build();   // ⑥ 공개 주소 고정
}

@Bean OAuth2TokenCustomizer<JwtEncodingContext> accessTokenRoles() {
    return c -> {
        if (OAuth2TokenType.ACCESS_TOKEN.equals(c.getTokenType()) && c.getPrincipal().getPrincipal() instanceof UserDetails) {
            c.getClaims().claim("roles", c.getPrincipal().getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).filter(a -> a.startsWith("ROLE_")).map(a -> a.substring(5))
                .collect(Collectors.toCollection(ArrayList::new)));                       // ⑦ 불변 리스트 금지
        }
    };
}
```

```properties
spring.sql.init.mode=always
spring.sql.init.schema-locations=\
  classpath:org/springframework/security/oauth2/server/authorization/oauth2-authorization-schema.sql,\
  classpath:org/springframework/security/oauth2/server/authorization/oauth2-authorization-consent-schema.sql,\
  classpath:org/springframework/security/oauth2/server/authorization/client/oauth2-registered-client-schema.sql
```

⑤ 키는 실험에선 기동 시 한 번 만들었지만, 운영에선 **키스토어·KMS**에서 읽고, 교체할 땐 **새 키를 JWK Set에 먼저 추가**한 뒤 서명을 바꾸고, 옛 토큰이 모두 만료되면 옛 키를 빼요([[14-08_OAuth2_Resource_Server|14-08]] 4.1). ⑥ 프록시 뒤라면 공개 주소로 고정해요([[14-05_OpenID_Connect|14-05]] 함정 1).

### 5.2 실행해 보기

```
// 결과 (Boot 4.1.1 · Security 7.1.1 · H2)
M issuer = http://localhost:43615 · token_endpoint = …/oauth2/token · jwks_uri = …/oauth2/jwks
M introspection_endpoint = …/oauth2/introspect · revocation_endpoint = …/oauth2/revoke
M device_authorization_endpoint = …/oauth2/device_authorization
M pushed_authorization_request_endpoint = null                                            ← 켜지 않음
M grant_types_supported = ["authorization_code","client_credentials","refresh_token",
                           "urn:ietf:params:oauth:grant-type:token-exchange","urn:ietf:params:oauth:grant-type:device_code"]
M code_challenge_methods_supported = ["S256"]
M (oidc) registration_endpoint = …/connect/register

A  access_token payload = {"sub":"taein","aud":"cafe-web","scope":["openid","order:read"],"roles":["MANAGER","USER"],
                           "iss":"http://localhost:39011","exp":…,"iat":…,"jti":"0014…"} expires_in=599
A2 갱신 1회              = 200 새 refresh 다름=true
A3 옛 refresh 재사용      = 400 {"error":"invalid_grant"}
A4 재사용 뒤 최신 refresh = 200 {"access_token":"eyJraWQiOiJjYWZlLTIwMjYtMTEiLCJhbGciOiJSUzI…   ← 가족 폐기 없음

J oauth2_registered_client 행 = [cafe-tv, cafe-web, registrar]
J oauth2_authorization 행     = [taein/authorization_code/at=true/rt=true]

D1 device_authorization = 200 user_code=KTRS-NLJT verification_uri=…/oauth2/device_verification expires_in=300
D2 승인 전 폴링          = 400 {"error":"authorization_pending","error_uri":"…rfc8628#section-3.5"}
D3 휴대폰에서 코드 확인   = 200 동의 화면 (client_id=cafe-tv, scope 체크박스 menu:read)
D3b 동의 제출            = 302 → http://localhost:43615/?success
D4 승인 후 폴링          = 200 payload={"sub":"taein","aud":"cafe-tv","scope":["menu:read"],"roles":["MANAGER","USER"],…}

R0 (scope 포함 등록 요청) = 400 {"error":"invalid_scope","error_description":"Invalid Client Registration: scope",…}
R  동적 등록(scope 없이)  = 201 client_id=Q5tpR9d_Gfip… client_secret 발급=true registration_access_token 발급=true
                            token_endpoint_auth_method=client_secret_basic
R2 등록 후 클라이언트 수   = 4
```

- **M**: 토큰 엔드포인트가 기본으로 **token-exchange**(RFC 8693)도 지원해요([[14-07_OAuth2_Client|14-07]] 4.5).
- **A**: 커스터마이저가 넣은 `roles`, 우리가 정한 10분 수명(`expires_in=599`), 고정 키의 `kid`(`cafe-2026-11`, A4의 토큰 헤더 앞부분)가 보여요.
- **A2~A4**: 회전은 되지만 재사용 탐지는 없어요(4.4).
- **J**: 인가 기록에 토큰 값이 그대로 저장돼요(4.3).
- **D**: 기기 흐름 전체(대기 → 휴대폰 동의 → 토큰). 기기 토큰에도 사용자(`sub=taein`)와 `roles`가 들어 있어요.
- **R**: 등록 요청에 `scope`를 넣으면 거부(R0), 빼면 201.

### 5.3 함정 재현 — JDBC + 불변 리스트 클레임

```
// ⑦에서 .collect(toCollection(ArrayList::new)) 대신 .toList()를 쓰면
A  access_token 발급        = 200 (roles 클레임 정상)
A2 갱신 1회                  = 500 Internal Server Error
   Caused by: tools.jackson.databind.exc.InvalidTypeIdException: Could not resolve type id
   'java.util.ImmutableCollections$ListN' as a subtype of `java.lang.Object`: Configured `PolymorphicTypeValidator`
   (of type `tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator`) denied resolution
```

발급(A)은 성공했는데 **기록을 DB에서 다시 읽는 갱신(A2)**에서 터졌어요. 7.x의 JSON 저장은 Jackson 3의 다형성 타입 검증기로 **허용된 타입만** 되살려서, JDK 내부 불변 컬렉션 타입은 거부돼요([[13-13_시큐리티_6에서_7_마이그레이션|13-13]]의 Jackson 3 전환과 같은 줄기). 클레임 값은 `String`, `ArrayList`, `HashMap`, `Long` 같은 평범한 타입으로 넣어요.

> [!example] 🧪 직접 해보기
> 1. 5.1의 `JWKSource` 빈을 지우고(Boot가 키를 생성) 인가 서버를 재시작해 보세요. 재시작 전 토큰을 [[14-08_OAuth2_Resource_Server|14-08]]의 리소스 서버에 보내면 `no matching key(s) found`로 401이에요.
> 2. `pushedAuthorizationRequestEndpoint(Customizer.withDefaults())`를 추가하고 메타데이터의 `pushed_authorization_request_endpoint`가 생기는지 확인해요.
> 3. 5.2의 `R` 응답에 있는 `registration_client_uri`와 `registration_access_token`으로 `GET`해 보세요. 등록된 클라이언트 정보를 다시 읽어 올 수 있어요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "SAS를 넣으면 Keycloak처럼 로그인 화면과 관리 콘솔이 생긴다"
> **왜 그렇게 생각하기 쉬울까?** 둘 다 "인가 서버"니까요.
> ✅ **사실**: SAS는 **프로토콜 엔드포인트와 검증**까지예요. 로그인 화면은 기본 폼 로그인 수준이고, 회원 관리·클라이언트 관리 화면·감사 로그 UI는 없어요. 그걸 직접 만들 여유가 없으면 제품(4.6)이 더 맞아요.

> [!failure] ❌ 오해 2: "Boot 속성으로 띄운 인가 서버를 그대로 운영에 써도 된다"
> **왜 그렇게 생각하기 쉬울까?** 14-04~14-08 실험이 그걸로 잘 돌았으니까요.
> ✅ **사실**: 속성 방식은 클라이언트·인가 기록이 **메모리**라 재시작하면 사라지고, 서명 키가 **기동마다 새로 생성**돼 이미 나간 토큰이 검증되지 않아요(4.2). 운영에선 JDBC 저장소 + 고정 키 + 공개 `issuer`를 써요(5.1).

> [!failure] ❌ 오해 3: "`reuseRefreshTokens(false)`면 갱신 토큰 탈취가 탐지된다"
> **왜 그렇게 생각하기 쉬울까?** 회전 = 재사용 탐지로 함께 설명되는 경우가 많아요([[14-03_토큰_보안_실전|14-03]]).
> ✅ **사실**: SAS는 회전만 해요. 옛 토큰이 다시 오면 `invalid_grant`로 거절할 뿐, 같은 계열의 최신 토큰은 계속 유효했어요(5.2 A4). 탐지와 가족 폐기가 필요하면 갱신 토큰 그랜트의 `AuthenticationProvider`를 감싸서 직접 더해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 인스턴스마다 다른 서명 키
> **증상**: 인가 서버를 2대로 늘리자 토큰 검증이 반반 확률로 실패해요.
> **원인**: 각 인스턴스가 기동 때 키를 따로 만들었어요. 리소스 서버가 가져간 JWK Set엔 한 대의 키만 있어요.
> **해결**: `JWKSource`를 **공유 키**(키스토어·KMS·DB)로. 교체는 "추가 → 전환 → 제거" 순서.

> [!warning] ⚠️ 함정 2: 토큰 커스터마이저의 클레임 타입
> **증상**: 메모리 저장소에선 잘 되다가 JDBC로 바꾸자 갱신·조회가 500.
> **원인**: 불변 컬렉션·사용자 정의 객체를 클레임에 넣어 Jackson 3 타입 검증기에 걸렸어요(5.3).
> **해결**: 클레임은 JSON 기본 타입(`String`, `Number`, `Boolean`, `ArrayList`, `HashMap`)으로. 꼭 필요하면 Jackson 모듈과 허용 타입을 등록해요.

> [!warning] ⚠️ 함정 3: 동의·스코프 설계를 나중에
> **증상**: 파트너가 받아 간 토큰으로 내부 관리 API까지 호출됐어요.
> **원인**: 모든 클라이언트에 같은 넓은 스코프를 줬고, 리소스 서버도 스코프를 검사하지 않았어요.
> **해결**: 1st-party/3rd-party 클라이언트를 나눠 스코프를 좁게, 3rd-party는 **동의 필수**(`requireAuthorizationConsent(true)`), 리소스 서버는 `SCOPE_…`로 인가([[14-02_JWT_인증_구현|14-02]]).

**베스트 프랙티스**

- **운영 = 자바 설정 + JDBC + 고정 키 + 고정 `issuer`**.
- **PKCE 기본(S256만), Implicit·Password 없음** — 기본값을 바꾸지 않기.
- **토큰 커스터마이저는 단순 타입**, 액세스 토큰엔 필요한 최소 클레임만.
- **기기·PAR·동적 등록은 필요할 때만 켜기**, 동적 등록의 스코프는 관리자가 부여.
- **토큰 값이 DB에 있음** — 접근 통제, 필요하면 저장 암호화.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 7.0 모듈 편입과 기본 구성 (펼치기)
> - 좌표 `org.springframework.security:spring-security-oauth2-authorization-server:7.1.1`(스프링 시큐리티 BOM이 버전 관리). 패키지는 예전 SAS 1.x와 같은 `org.springframework.security.oauth2.server.authorization`이고, `RegisteredClient`·`JdbcOAuth2AuthorizationService` 등은 `@since 7.0`으로 표시돼 있어요.
> - `HttpSecurity#oauth2AuthorizationServer(Customizer)` → `OAuth2AuthorizationServerConfigurer#createConfigurers()` 기본: 클라이언트 인증 · 메타데이터 · 인가 · 토큰 · 조회 · 폐기. 기기·PAR·동적 등록은 해당 메서드를 불러야 추가돼요([[14-04_OAuth2_핵심_개념|14-04]] 8절).
> - Boot `OAuth2AuthorizationServerJwtAutoConfiguration#jwkSource()`: `@ConditionalOnMissingBean` — 없으면 **2048비트 RSA 키를 새로 생성**하고 `kid`는 `UUID.randomUUID()`(4.2).
>
> 📁 `spring-security-config/.../server/authorization/OAuth2AuthorizationServerConfigurer.java` / `spring-boot-security-oauth2-authorization-server/.../servlet/OAuth2AuthorizationServerJwtAutoConfiguration.java`

> [!info]- 🔬 소스 코드로 확인 2 — 저장소와 스키마 (펼치기)
> - jar 안 스키마: `oauth2-authorization-schema.sql`(토큰 값·메타데이터 컬럼), `oauth2-authorization-consent-schema.sql`, `client/oauth2-registered-client-schema.sql`.
> - `JdbcOAuth2AuthorizationService`는 인가 속성·토큰 메타데이터(클레임 포함)를 JSON으로 저장하고, 읽을 때 다형성 타입 검증기를 통과한 타입만 되살려요(5.3의 오류 지점).
>
> 📁 `spring-security-oauth2-authorization-server/.../JdbcOAuth2AuthorizationService.java`, `.../client/JdbcRegisteredClientRepository.java`

> [!info]- 🔬 소스 코드로 확인 3 — 동적 등록의 스코프 검증 (펼치기)
> - `OidcClientRegistrationAuthenticationValidator.DEFAULT_SCOPE_VALIDATOR`: 등록 요청에 비어 있지 않은 `scope`가 있으면 `invalid_scope`("scope must not be set during Dynamic Client Registration"). 예전 동작(아무 스코프나 허용)은 `SIMPLE_SCOPE_VALIDATOR`로 남아 있고, 자바독은 "임의 스코프 주입을 허용할 수 있으니 하위 호환이 꼭 필요할 때만" 쓰라고 해요.
>
> 📁 `spring-security-oauth2-authorization-server/.../oidc/authentication/OidcClientRegistrationAuthenticationValidator.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | ~2019 | Spring Security OAuth 2.x(`@EnableAuthorizationServer`) 지원 종료 발표 | 공백 |
> | 2020~2021 | **Spring Authorization Server** 커뮤니티 주도 프로젝트 → 0.x → 1.0(2022) | OAuth 2.1·OIDC 기반 재출발 |
> | 1.1~1.5 | 기기 흐름, Token Exchange, DPoP, PAR 등 | |
> | Boot 3.1 | Boot 속성 기반 자동 구성 | 시작이 쉬워짐 |
> | **Spring Security 7.0 (2025-11)** | 스프링 시큐리티 모듈로 **편입**, 버전 통일(7.x) | 클라이언트·리소스 서버·인가 서버가 한 BOM |
>
> 2019년 "스프링은 인가 서버를 만들지 않겠다"던 발표가 커뮤니티 요구로 뒤집혀 SAS가 태어났고, 7.0에서 결국 스프링 시큐리티의 한 부분이 됐어요. 이제 인가 서버도 스프링 시큐리티와 **같은 릴리스 주기·마이그레이션 문서**를 따라요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - SAS = 인가 서버 **부품 상자**: `RegisteredClient` · `OAuth2AuthorizationService` · 동의 · `JWKSource` · `AuthorizationServerSettings` · `OAuth2TokenCustomizer`. 7.0부터 스프링 시큐리티 모듈.
> - 기본 엔드포인트: authorize · token · jwks · introspect · revoke · 메타데이터(+ `.oidc()`). 기기·PAR·동적 등록은 **직접 켜기**.
> - 개발은 Boot 속성(메모리·임시 키), 운영은 **JDBC + 고정 키 + 고정 issuer**.
> - 토큰: 기본 5분·60분·회전 안 함. `reuseRefreshTokens(false)`는 회전만(탐지 없음). 커스터마이저 클레임은 **단순 타입**.
> - 로그인 화면·회원·관리 콘솔은 우리 몫 — 없으면 Keycloak 같은 제품.
> - 🔑 **한 문장 암기**: "**창구 규칙은 프레임워크가, 건물·명부·도장 보관은 우리가.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[14-04_OAuth2_핵심_개념|14-04 OAuth 2.0]], [[14-05_OpenID_Connect|14-05 OIDC]], [[14-03_토큰_보안_실전|14-03 회전]], [[14-08_OAuth2_Resource_Server|14-08 키 교체]]
- 이 장을 기반으로 하는 개념: [[14-10_패스워드리스_인증|14-10 패스워드리스 로그인 화면]], [[14-11_보안_아키텍처_실전|14-11 SSO 아키텍처]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.1 서버에서 다음 결과는?
- (a) `cafe-web`이 `scope=openid order:read`로 받은 토큰의 갱신을 두 번 연속 같은 갱신 토큰으로 요청
- (b) 기기 흐름에서 휴대폰이 동의 화면의 **Cancel**을 누른 뒤 TV가 폴링
- (c) `registrar`가 `client.create` 없이 받은 토큰으로 `/connect/register`

> [!success]- 정답과 해설
> (a) 첫 번째 200(새 갱신 토큰), 두 번째 **400 `invalid_grant`** — 회전(`reuseRefreshTokens(false)`)으로 옛 토큰이 무효예요(A3).
> (b) RFC 8628에 따르면 TV의 폴링은 **`access_denied`**를 받아요(사용자 거부 → 더 기다릴 필요 없음). 이 부분은 실행으로 확인하지 못했어요. 실험에서 같은 클라이언트·스코프로 두 번째 기기 흐름을 시작했더니, 첫 번째 동의가 `oauth2_authorization_consent`에 **저장돼 있어서** 휴대폰에서 코드를 확인하는 순간 동의 화면 없이 바로 승인되고 TV가 토큰을 받았거든요. 동의 기록도 운영에서 관리할 데이터라는 뜻이에요.
> (c) **403** — 등록 엔드포인트는 `client.create` 스코프의 초기 액세스 토큰을 요구해요. 실행 확인: `registrar`가 스코프를 생략하고 받은 토큰(스코프 없음)으로 등록하자 403이었어요.

**문제 2. (버그 찾기)** 운영 배포한 인가 서버 설정이에요. 문제 세 가지는?

```properties
spring.security.oauth2.authorizationserver.client.partner.registration.client-id=partner
spring.security.oauth2.authorizationserver.client.partner.registration.client-secret={noop}partner123
spring.security.oauth2.authorizationserver.client.partner.registration.authorization-grant-types=authorization_code,refresh_token
spring.security.oauth2.authorizationserver.client.partner.registration.scopes=openid,order:read,order:write,admin
spring.security.oauth2.authorizationserver.client.partner.require-authorization-consent=false
# 인스턴스 3대, JWKSource 빈 없음
```

> [!success]- 정답과 해설
> 1. **메모리 저장 + 인스턴스마다 다른 서명 키** — 재시작 시 기록 소실, 3대가 서로 다른 키로 서명(함정 1). JDBC + 공유 `JWKSource`.
> 2. **파트너(3rd-party)에 `admin`까지 넓은 스코프, 동의 생략** — 함정 3. 스코프를 최소로, 동의 필수.
> 3. **`{noop}` 평문 비밀** — 저장소가 새면 그대로 노출. `{bcrypt}` 등 해시로(스프링 `PasswordEncoder`로 검증돼요).

**문제 3. (설계 선택)** SAS와 Keycloak 중 무엇이 맞을까요?
- (A) 스프링 팀 3명, 기존 회원 DB·MFA 규칙을 그대로 쓰는 앱 2개용 인가 서버
- (B) 직원 2,000명, 사내 시스템 30개 SSO, AD·SAML 연동, 관리자 콘솔 필요
- (C) 제품 안에 내장되어 고객사마다 배포되는 OAuth2 서버

> [!success]- 정답과 해설
> (A) **SAS** — 기존 스프링 코드·DB를 그대로 붙이기 쉬워요. (B) **Keycloak 등 제품** — 브로커링·콘솔·대규모 SSO를 기본 제공. (C) **SAS** — 애플리케이션에 임베디드하기 좋아요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring Authorization Server로 인가 서버를 만들 때 무엇을 준비하나요?
> `RegisteredClientRepository`(클라이언트), `OAuth2AuthorizationService`(인가·토큰 기록), `OAuth2AuthorizationConsentService`(동의), `JWKSource`(서명 키), `AuthorizationServerSettings`(issuer)를 빈으로 주고, `oauth2AuthorizationServer()` 체인과 사용자 로그인 체인을 구성합니다. 운영에서는 JDBC 저장소, 공유 고정 키, 공개 주소의 issuer를 쓰고, 토큰 클레임은 `OAuth2TokenCustomizer`로 추가합니다. 기기 흐름·PAR·동적 클라이언트 등록은 필요할 때 켭니다.
>
> ↳ **꼬리 질문**: Boot 속성 방식의 한계는요? → 클라이언트와 인가 기록이 메모리에 있고 서명 키가 기동마다 새로 생성돼, 재시작이나 다중 인스턴스에서 토큰 검증이 깨집니다.

> [!question]- Q. SAS와 Keycloak은 어떻게 고르나요?
> SAS는 프레임워크라 로그인 화면·회원 관리·관리 콘솔을 직접 만들지만, 기존 스프링 코드와 회원 DB, 사내 규칙을 자유롭게 붙일 수 있습니다. Keycloak 같은 제품은 SSO·브로커링·콘솔을 기본 제공하지만 제품 방식에 맞춰 확장해야 합니다. 맞춤 규칙이 많고 스프링 팀이 운영하면 SAS, 범용 SSO와 관리 기능이 필요하면 제품을 고릅니다. 표준을 지키므로 클라이언트·리소스 서버 코드는 어느 쪽이든 같습니다.

---

## ✅ 셀프 체크

- [ ] SAS의 구성 요소(클라이언트 · 인가 기록 · 동의 · 키 · 설정 · 커스터마이저)를 설명할 수 있다
- [ ] 기본 엔드포인트와 직접 켜야 하는 엔드포인트를 구분할 수 있다
- [ ] Boot 속성 방식과 운영형(JDBC · 고정 키) 구성의 차이를 말할 수 있다
- [ ] 토큰 설정·커스터마이징과 JDBC 직렬화 함정을 안다
- [ ] SAS와 Keycloak 같은 제품을 상황에 맞게 고를 수 있다

## 📚 참고 자료

- [Spring Security Reference — Spring Authorization Server](https://docs.spring.io/spring-security/reference/servlet/oauth2/authorization-server/index.html) (Getting Started · Configuration Model · Core Components · Protocol Endpoints) — 7.1.1 태그로 확인 2026-11-11
- [Spring Boot Reference — Authorization Server](https://docs.spring.io/spring-boot/reference/security/oauth2.html#security.oauth2.authorization-server) — v4.1.1
- [RFC 8414 — Authorization Server Metadata](https://www.rfc-editor.org/rfc/rfc8414) · [RFC 8628 — Device Grant](https://www.rfc-editor.org/rfc/rfc8628) · [RFC 9126 — PAR](https://www.rfc-editor.org/rfc/rfc9126) · [OpenID Connect Dynamic Client Registration 1.0](https://openid.net/specs/openid-connect-registration-1_0.html)
- 소스 대조: `spring-security-oauth2-authorization-server` 7.1.1 — `RegisteredClient`, `JdbcOAuth2AuthorizationService`, `TokenSettings`, `OidcClientRegistrationAuthenticationValidator`, jar 안 스키마 3종 / `spring-security-config` 7.1.1 — `OAuth2AuthorizationServerConfigurer` / `spring-boot-security-oauth2-authorization-server` 4.1.1 — `OAuth2AuthorizationServerJwtAutoConfiguration`
- 실행 확인: 자바 설정 + JDBC(H2) + 고정 키 + 커스터마이저로 메타데이터(M), Authorization Code·회전(A), DB 행(J), 기기 흐름(D), 동적 등록(R), 불변 리스트 직렬화 오류(5.3) — Boot 4.1.1 · Security 7.1.1 · JDK 21. 연습 문제 1의 (c)와 저장된 동의로 인한 자동 승인도 실행으로 확인했고, (b)의 `access_denied`는 RFC로 답했어요.

---

⬅️ 이전: [[14-08_OAuth2_Resource_Server|14-08 OAuth2 Resource Server]] · 🗺 [[14-00_시큐리티_토큰과_OAuth2_개요|파트 지도]] · ➡️ 다음: [[14-10_패스워드리스_인증|14-10 패스워드리스]]
