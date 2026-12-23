---
id: "14-06"
title: "OAuth2 Login — 소셜 로그인 붙이기"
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

# 14-06. OAuth2 Login — 소셜 로그인 붙이기

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 소셜 로그인을 스프링으로 붙이려면?
>
> 이 장을 마치면,
> - `oauth2Login()`이 만드는 **두 필터**(`OAuth2AuthorizationRequestRedirectFilter`, `OAuth2LoginAuthenticationFilter`)와 전체 흐름을 **설명할 수 있어요**
> - `ClientRegistration`을 Boot 속성으로 설정하고, `CommonOAuth2Provider`가 없는 **카카오·네이버** 같은 공급자를 **직접 등록할 수 있어요**
> - `OAuth2UserService`로 **회원 가입·계정 연동**(`(iss, sub)` 키)과 **우리 앱 권한 부여**를 구현할 수 있어요
> - SPA·모바일과 함께 쓸 때 **우리 서비스 토큰을 어떻게 줄지** 고르고, `authorization_request_not_found` 같은 **자주 나는 오류**를 해결할 수 있어요
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[14-04_OAuth2_핵심_개념|14-04 OAuth 2.0]], [[14-05_OpenID_Connect|14-05 OIDC]] · 📌 기준 Spring Security 7.1 · Boot 4.1 (확인 2026-11-11)

> **한 줄 요약**: `oauth2Login()` 한 줄이면 **인가 요청 만들기(state·nonce·PKCE) → 콜백에서 코드 교환 → ID 토큰 검증·사용자 정보 조회 → 세션 로그인**까지 전부 해요. 우리가 할 일은 **공급자 등록**(Boot 속성, OIDC면 `issuer-uri` 하나)과 **"이 소셜 사용자를 우리 회원과 어떻게 연결할까"를** `OAuth2UserService`로 정하는 것이에요.

🗺 **지금 어디쯤?** `시큐리티` › `14 Spring Security ③` › **OAuth2 Login** — [[14-04_OAuth2_핵심_개념|14-04]]·[[14-05_OpenID_Connect|14-05]]에서 손으로 따라간 흐름을 스프링이 자동으로 해요. 다음 장 [[14-07_OAuth2_Client|14-07]]에서는 로그인 말고 **우리 서버가 다른 API를 호출**할 때의 토큰 관리를 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **`oauth2Login()`** | 스프링 시큐리티의 "OAuth2/OIDC로 로그인" 기능 |
| **`ClientRegistration`** | 공급자 하나에 대한 우리 앱의 등록 정보(client id·secret·주소·스코프). `registrationId`로 구분 (`google`, `kakao`) |
| **`ClientRegistrationRepository`** | 등록 정보 저장소. Boot가 `spring.security.oauth2.client.*` 속성으로 만들어요 |
| **`CommonOAuth2Provider`** | 구글·깃허브·페이스북·X·옥타의 **주소·스코프 기본값** 모음 |
| **`OAuth2UserService`** | 토큰을 받은 뒤 **사용자 정보를 만드는** 부품. OIDC는 `OidcUserService`, 그 밖엔 `DefaultOAuth2UserService` |
| **`OAuth2AuthenticationToken`** | 소셜 로그인 결과 인증 객체. principal은 `OidcUser`/`OAuth2User` |
| **`{baseUrl}/login/oauth2/code/{registrationId}`** | 기본 콜백(redirect) 주소. 공급자 콘솔에 이 주소를 등록해요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**가 "카카오로 1초 가입"을 직접 구현했던 시절이에요.

1. **콜백 컨트롤러 300줄** — `state` 만들고 세션에 넣고, 콜백에서 비교하고, `RestTemplate`으로 토큰 교환하고, 사용자 정보 API 부르고, JSON 파싱하고, 회원 찾고, `SecurityContext`에 넣고, 세션 저장까지. 네이버를 붙일 때 또 300줄.
2. **보안 구멍** — 바쁜 날 누군가 `state` 비교를 주석 처리했어요. PKCE는 아예 없었어요([[14-04_OAuth2_핵심_개념|14-04]] 함정).
3. **이메일로 회원 연결** — "같은 이메일이면 같은 사람"으로 자동 연결했다가, 이메일 인증이 안 된 공급자 계정으로 **남의 회원 계정에 로그인**되는 사고가 났어요([[14-05_OpenID_Connect|14-05]] 오해 3).

`oauth2Login()`은 1번과 2번을 **표준대로** 해 줘요. 3번(우리 회원과의 연결 규칙)만 우리가 `OAuth2UserService`에 정확히 쓰면 돼요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 카페 입구에 **"제휴사 회원증으로 입장"** 키오스크를 놓았어요.
>
> - **`ClientRegistration`** = 제휴사마다 붙인 **제휴 계약서**(카카오 창구 주소, 우리 가게 코드, 받을 정보 범위).
> - **`OAuth2AuthorizationRequestRedirectFilter`** = 손님을 **제휴사 창구로 안내**하는 직원. 접수 번호(`state`)와 암호 지문(PKCE)을 챙겨 보내요.
> - **`OAuth2LoginAuthenticationFilter`** = 손님이 받아 온 **번호표(코드)를 들고 뒷문으로** 제휴사에 가서 확인서를 받아 오는 직원.
> - **`OAuth2UserService`** = 확인서를 보고 **우리 가게 회원 명부**에서 손님을 찾거나 새로 적는 매니저. "카카오 회원 12345번 = 우리 회원 7번"
>
> **비유와 실제가 다른 점**: 실제로는 손님(브라우저)이 우리 가게 → 제휴사 → 우리 가게로 **리다이렉트**되는 사이에, 우리 가게가 "누가 어디로 갔는지"를 **세션**에 적어 둬요. 손님이 돌아왔을 때 그 메모(세션)를 못 찾으면 로그인이 실패해요(`authorization_request_not_found`, 5.3).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 두 필터와 흐름

```mermaid
sequenceDiagram
    autonumber
    participant B as 브라우저
    participant R as OAuth2AuthorizationRequestRedirectFilter
    participant L as OAuth2LoginAuthenticationFilter
    participant P as 공급자(OP)
    B->>B: GET /me → 인증 필요 → 302 /oauth2/authorization/cafe
    B->>R: GET /oauth2/authorization/{registrationId}
    R->>R: 인가 요청 생성 (state · nonce · PKCE) → 세션에 저장
    R-->>B: 302 → OP /authorize?…
    B->>P: 로그인 · 동의
    P-->>B: 302 → /login/oauth2/code/cafe?code&state
    B->>L: GET /login/oauth2/code/cafe?code&state
    L->>L: 세션의 인가 요청 꺼내 state 비교
    L->>P: 코드 교환 (백 채널, code_verifier)
    P-->>L: access_token · id_token
    L->>L: ID 토큰 검증 · OAuth2UserService.loadUser()
    L-->>B: 세션 로그인 → 302 원래 요청(/me)
```

1. 로그인이 필요하면 진입점이 `/oauth2/authorization/{registrationId}`로 보내요. 등록이 여럿이면 기본 로그인 페이지가 공급자 목록을 보여 줘요.
2. **`OAuth2AuthorizationRequestRedirectFilter`가** 인가 요청을 만들고(`DefaultOAuth2AuthorizationRequestResolver`) **세션에 저장**한 뒤(`HttpSessionOAuth2AuthorizationRequestRepository`) 공급자로 보내요. 5.2의 실제 파라미터: `response_type, client_id, scope, state, redirect_uri, nonce, code_challenge, code_challenge_method`.
3. 공급자가 콜백(`/login/oauth2/code/*`)으로 코드를 돌려줘요.
4. **`OAuth2LoginAuthenticationFilter`가** 세션의 인가 요청을 꺼내 `state`를 비교하고, 백 채널로 코드를 교환하고, OIDC면 **ID 토큰을 검증**(서명·`iss`·`aud`·`nonce`, [[14-05_OpenID_Connect|14-05]] 8절)해요.
5. **`OAuth2UserService.loadUser()`가** principal을 만들어요. 여기가 **우리 회원과 연결하는 지점**이에요(4.3).
6. 인증 결과(`OAuth2AuthenticationToken`)를 세션에 저장하고 원래 요청으로 돌려보내요. 받은 액세스 토큰은 `OAuth2AuthorizedClientRepository`에 보관돼 [[14-07_OAuth2_Client|14-07]]에서 API 호출에 써요.

**7.0의 변화 — PKCE 기본**: `ClientRegistration.ClientSettings`의 `requireProofKey` 기본값이 6.5의 `false`에서 7.x **`true`로** 바뀌어, 기밀 클라이언트(`client_secret_basic`)도 PKCE를 붙여요(5.2). 스프링 인가 서버는 기본으로 PKCE를 **요구**하므로, PKCE를 끈 6.5식 클라이언트는 `[invalid_request] OAuth 2.0 Parameter: code_challenge`로 실패해요(5.3 B).

### 4.2 공급자 등록 — Boot 속성

| 공급자 유형 | 설정 |
|---|---|
| **`CommonOAuth2Provider`**(google·github·facebook·x·okta) | `registration.<id>.client-id/secret`만. `<id>`가 이름과 같으면 주소·스코프·사용자 이름 속성이 자동 |
| **OIDC 지원 공급자**(카카오 OIDC, Keycloak, 우리 인가 서버) | `provider.<id>.issuer-uri` 하나 → 디스커버리로 나머지 자동 |
| **OAuth 2.0만 지원**(네이버, 카카오 비-OIDC) | `authorization-uri`, `token-uri`, `user-info-uri`, `user-name-attribute`를 직접 |

| `CommonOAuth2Provider` | 기본 스코프 | 사용자 이름 속성 |
|---|---|---|
| `GOOGLE` · `OKTA` | `openid, profile, email` | `sub` |
| `GITHUB` | `read:user` | `id` |
| `FACEBOOK` | `public_profile, email` | `id` |
| `X` | `users.read, tweet.read` | `username` |

기본 콜백 주소는 `{baseUrl}/{action}/oauth2/code/{registrationId}` → 로그인이면 `{baseUrl}/login/oauth2/code/kakao`. 이 주소를 **공급자 콘솔에 정확히** 등록해요([[14-04_OAuth2_핵심_개념|14-04]] 4.3).

### 4.3 `OAuth2UserService` — 회원 연결

| 공급자 | 기본 서비스 | 하는 일 |
|---|---|---|
| OIDC (`openid` 스코프) | `OidcUserService` | 검증된 ID 토큰으로 `OidcUser` 생성, 필요하면 UserInfo도 호출 |
| OAuth 2.0 | `DefaultOAuth2UserService` | `user-info-uri` 호출 → `user-name-attribute`로 이름 결정 → `OAuth2User` |

여기를 감싸서(위임 + 확장) 우리 규칙을 넣어요.

- **식별 키는 `(iss, sub)`**(OIDC) 또는 `(registrationId, 공급자 사용자 ID)`(OAuth 2.0). 이메일은 키가 아니에요.
- **없으면 가입, 있으면 연결** — 신규 가입이면 약관 동의·추가 정보 화면으로 보낼 수도 있어요(성공 핸들러에서 분기).
- **우리 앱 권한 부여** — 기본 권한은 `OIDC_USER`(또는 `OAUTH2_USER`)와 `SCOPE_…`뿐이에요(5.2). `ROLE_MEMBER`처럼 우리 권한을 **여기서** 더해요([[13-07_권한_설계|13-07]]).

### 4.4 SPA·모바일과 함께 쓸 때 — 우리 서비스 토큰

`oauth2Login()`의 결과는 **서버 세션**이에요. 프런트가 SPA·모바일이면 "로그인 결과를 어떻게 넘길지"를 정해야 해요.

| 전략 | 방법 | 평가 |
|---|---|---|
| **BFF (권장)** | SPA와 같은 사이트의 서버가 `oauth2Login`을 하고, SPA엔 **세션 쿠키만**. API 호출은 BFF를 거침 | 브라우저에 토큰이 없음, CSRF는 쿠키 방어로 ([[14-11_보안_아키텍처_실전\|14-11]]) |
| **일회용 코드 교환** | 로그인 성공 핸들러가 짧은 **일회용 코드**를 만들어 SPA 콜백으로 리다이렉트 → SPA가 `POST /auth/exchange`로 우리 JWT 받기 | 토큰이 URL에 안 남음. [[14-03_토큰_보안_실전\|14-03]]의 저장 규칙 적용 |
| ~~리다이렉트 URL에 토큰~~ | `…/callback?token=eyJ…` | **금지** — 히스토리·로그·리퍼러로 유출 |
| **네이티브 앱** | 앱이 시스템 브라우저로 **직접** Authorization Code + PKCE (공개 클라이언트, RFC 8252) | 서버 `oauth2Login`을 거치지 않음. 공급자 토큰을 우리 토큰으로 바꾸는 엔드포인트 필요 |

---

## 5. 🟡 코드로 보기

> [!info] 실행 환경
> [[14-04_OAuth2_핵심_개념|14-04]]의 **내장 인가 서버**를 `localhost:<포트A>`에, 이 장의 **클라이언트 앱**을 `127.0.0.1:<포트B>`에 띄우고, `HttpClient`(쿠키 저장 + 리다이렉트 수동 추적)로 브라우저처럼 따라갔어요. 카카오·네이버 설정(5.4)은 외부 개발자 콘솔이 필요해 **실행하지 않았어요**.

### 5.1 클라이언트 설정

```properties
spring.security.oauth2.client.registration.cafe.client-id=cafe-login
spring.security.oauth2.client.registration.cafe.client-secret=login-secret
spring.security.oauth2.client.registration.cafe.scope=openid,profile
spring.security.oauth2.client.provider.cafe.issuer-uri=http://localhost:44167      # ① 디스커버리
```

```java
@Bean
SecurityFilterChain web(HttpSecurity http) throws Exception {
    http.authorizeHttpRequests(a -> a.requestMatchers("/login**", "/error").permitAll().anyRequest().authenticated())
        .oauth2Login(o -> o.userInfoEndpoint(u -> u.oidcUserService(memberLinkingUserService())));   // ②
    return http.build();
}

OidcUserService memberLinkingUserService() {
    OidcUserService delegate = new OidcUserService();
    return new OidcUserService() {
        @Override public OidcUser loadUser(OidcUserRequest req) {
            OidcUser user = delegate.loadUser(req);                                       // ③ 표준 처리 먼저
            Member m = members.findByIssAndSub(user.getIssuer().toString(), user.getSubject())   // ④ (iss, sub)
                              .orElseGet(() -> members.join(user.getIssuer().toString(), user.getSubject(), user.getPreferredUsername()));
            Set<GrantedAuthority> authorities = new HashSet<>(user.getAuthorities());
            authorities.add(new SimpleGrantedAuthority("ROLE_MEMBER"));                   // ⑤ 우리 앱 권한
            return new DefaultOidcUser(authorities, user.getIdToken(), user.getUserInfo(), "preferred_username");
        }
    };
}
```

① OIDC 공급자는 `issuer-uri`만으로 인가·토큰·JWK·UserInfo 주소가 채워져요. ② 사용자 서비스만 바꿨어요. ③ ID 토큰 검증·UserInfo 조회는 표준 서비스에 맡기고, ④ 회원 연결과 ⑤ 권한 추가만 했어요.

### 5.2 전체 흐름 — 실행해 보기

```
// 결과 (Boot 4.1.1 · Security 7.1.1, 클라이언트 127.0.0.1:45391 · 인가 서버 localhost:44167, 실제 HTTP)
A 302 → http://127.0.0.1:45391/oauth2/authorization/cafe
A 302 → http://localhost:44167/oauth2/authorize?response_type=code&client_id=cafe-login&scope=openid%20profile&state=Nea6RR6t…
A   인가 요청 파라미터 = [response_type, client_id, scope, state, redirect_uri, nonce, code_challenge, code_challenge_method]
A 302 → http://localhost:44167/login
A POST /login(인가 서버) 302 → http://localhost:44167/oauth2/authorize?response_type=code&client_id=cafe-login&…
A 302 → http://127.0.0.1:45391/login/oauth2/code/cafe?code=8Lfy5GfQ…&state=…
A 302 → http://127.0.0.1:45391/me?continue
A 결과 = 200 OAuth2AuthenticationToken | principal=DefaultOidcUser | name=taein
         | authorities=[OIDC_USER, ROLE_MEMBER, SCOPE_openid, SCOPE_profile] | iss=http://localhost:44167 sub=taein preferred_username=taein
A 회원 DB = {http://localhost:44167|taein=Member[id=1, iss=http://localhost:44167, sub=taein, nickname=taein]}
A2 두 번째 /me = 200 … 리다이렉트 0번 (세션 로그인)
A3 쿠키 = [JSESSIONID@localhost, JSESSIONID@127.0.0.1]
```

- 클라이언트 코드에 PKCE 설정이 하나도 없는데 `code_challenge`가 붙었어요(4.1의 7.0 기본값). `nonce`는 `openid` 스코프 때문에 붙었어요.
- 콜백 처리 뒤 원래 요청 `/me`로 돌아갔고(`?continue`는 저장된 요청 표시), 두 번째부터는 세션이라 리다이렉트가 없어요.
- 권한: `OIDC_USER`와 `SCOPE_openid`·`SCOPE_profile`이 기본, `ROLE_MEMBER`는 ⑤에서 더한 거예요.
- 쿠키가 **호스트별로 하나씩**(`localhost`, `127.0.0.1`) 있어요. 5.3에서 이게 왜 중요한지 봐요.

### 5.3 자주 나는 오류 두 가지 — 실행해 보기

```
// B: 6.5식 등록(ClientSettings.requireProofKey(false))으로 같은 흐름
B   인가 요청 파라미터 = [response_type, client_id, scope, state, redirect_uri, nonce]           ← PKCE 없음
B 302 → http://127.0.0.1:36819/login/oauth2/code/cafe?error=invalid_request&error_description=OAuth 2.0 Parameter: code_challenge…
B 302 → http://127.0.0.1:36819/login?error
B 실패 원인 = [invalid_request] OAuth 2.0 Parameter: code_challenge

// C: 클라이언트도 localhost(포트만 다름)로 띄우고 같은 흐름
C 302 → http://localhost:38415/oauth2/authorization/cafe
C 302 → http://localhost:45023/oauth2/authorize?…  → /login → POST /login → /oauth2/authorize…
C 302 → http://localhost:38415/login/oauth2/code/cafe?code=ltsjS1ca…
C 302 → http://localhost:38415/login?error
C 실패 원인 = [authorization_request_not_found]
C 쿠키 = [JSESSIONID@localhost]                                                                ← 하나뿐!
```

- **B**: 인가 서버가 PKCE를 요구하는데 클라이언트가 안 보냈어요. 로그인 화면도 거치지 않고 바로 오류로 돌아왔어요(요청 검증이 먼저). 7.x 클라이언트 기본값이면 생기지 않지만, 공급자가 PKCE를 지원하지 않아 끈 경우와 반대 방향의 설정 불일치를 조심해요.
- **C**: 쿠키는 **포트를 구분하지 않아요**. 인가 서버(`localhost:45023`) 로그인이 `JSESSIONID@localhost`를 **덮어써서**, 콜백 때 클라이언트(`localhost:38415`)가 자기 세션(저장해 둔 인가 요청)을 못 찾았어요. 로컬 개발에서 가장 흔한 오류예요. 해결: 호스트 이름을 다르게(`127.0.0.1` vs `localhost`), 또는 한쪽의 세션 쿠키 이름을 바꿔요(`server.servlet.session.cookie.name`).
- 두 경우 모두 기본 로그인 페이지엔 **"Invalid credentials"만** 보였어요. 원인을 보려면 `failureHandler`에서 예외 메시지를 로그로 남기거나 `org.springframework.security` 로그를 `TRACE`로 올려요.

### 5.4 ☕ 카카오 · 네이버 등록 (미실행 — 공급자 문서로 최신값 확인)

```properties
# 카카오 — OIDC 활성화(카카오 개발자 콘솔)했을 때
spring.security.oauth2.client.registration.kakao.client-id=${KAKAO_REST_API_KEY}
spring.security.oauth2.client.registration.kakao.client-secret=${KAKAO_CLIENT_SECRET}
spring.security.oauth2.client.registration.kakao.client-authentication-method=client_secret_post   # ① 카카오는 본문 전송
spring.security.oauth2.client.registration.kakao.scope=openid,profile_nickname
spring.security.oauth2.client.provider.kakao.issuer-uri=https://kauth.kakao.com

# 네이버 — OAuth 2.0 (OIDC 아님) → 주소를 직접
spring.security.oauth2.client.registration.naver.client-id=${NAVER_CLIENT_ID}
spring.security.oauth2.client.registration.naver.client-secret=${NAVER_CLIENT_SECRET}
spring.security.oauth2.client.registration.naver.client-authentication-method=client_secret_post
spring.security.oauth2.client.registration.naver.authorization-grant-type=authorization_code
spring.security.oauth2.client.registration.naver.redirect-uri={baseUrl}/login/oauth2/code/{registrationId}
spring.security.oauth2.client.registration.naver.scope=name,email
spring.security.oauth2.client.provider.naver.authorization-uri=https://nid.naver.com/oauth2.0/authorize
spring.security.oauth2.client.provider.naver.token-uri=https://nid.naver.com/oauth2.0/token
spring.security.oauth2.client.provider.naver.user-info-uri=https://openapi.naver.com/v1/nid/me
spring.security.oauth2.client.provider.naver.user-name-attribute=response                         # ② 응답이 {"response":{…}}
```

① 기본 클라이언트 인증은 `client_secret_basic`(헤더)이에요. 공급자가 본문(`client_secret_post`)을 요구하면 바꿔요. 틀리면 토큰 교환에서 `invalid_client`.
② 네이버 사용자 정보는 `{"resultcode":"00","response":{"id":…,"email":…}}`처럼 **한 단계 안**에 있어요. `user-name-attribute=response`로 받은 뒤, `OAuth2UserService`에서 `response` 맵을 꺼내 펼쳐요.

```java
// 공급자별 사용자 정보 펼치기 (OAuth 2.0 공급자용)
@Bean
OAuth2UserService<OAuth2UserRequest, OAuth2User> socialUserService() {
    DefaultOAuth2UserService delegate = new DefaultOAuth2UserService();
    return req -> {
        OAuth2User u = delegate.loadUser(req);
        String provider = req.getClientRegistration().getRegistrationId();
        Map<String, Object> attrs = switch (provider) {
            case "naver" -> (Map<String, Object>) u.getAttributes().get("response");
            default      -> u.getAttributes();
        };
        Member m = members.link(provider, String.valueOf(attrs.get("id")), attrs);     // (공급자, 공급자 ID)로 연결
        return new DefaultOAuth2User(withMemberRole(u.getAuthorities()), Map.of("memberId", m.id(), "id", attrs.get("id")), "memberId");
    };
}
```

> [!example] 🧪 직접 해보기
> 1. 5.1의 `issuer-uri`를 지우고 `authorization-uri`·`token-uri`·`jwk-set-uri`·`user-info-uri`를 직접 써 보세요. 디스커버리가 무엇을 대신했는지 보여요.
> 2. 5.3 C를 재현한 뒤 `server.servlet.session.cookie.name=CAFE_SESSION`을 클라이언트에 추가해 다시 해 보세요. 같은 `localhost`에서도 성공해요.
> 3. 등록을 두 개(`cafe`, `github`) 두고 `/login`을 열어 보세요. 기본 로그인 페이지가 공급자 목록을 보여 줘요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "소셜 로그인 = 공급자 토큰을 우리 API 인증에 쓰는 것"
> **왜 그렇게 생각하기 쉬울까?** 로그인하면 카카오 액세스 토큰을 받으니까요.
> ✅ **사실**: 공급자 액세스 토큰은 **공급자 API**(카카오 친구 목록 등)를 부르는 용도예요. 우리 앱의 로그인 상태는 **우리 세션**(또는 우리가 발급한 토큰, 4.4)으로 관리해요. 공급자 토큰을 우리 API에 그대로 받으면, 그 토큰이 우리 앱을 위해 발급된 건지 확인할 방법도 마땅치 않아요.

> [!failure] ❌ 오해 2: "콜백 컨트롤러를 만들어야 한다"
> **왜 그렇게 생각하기 쉬울까?** 공급자 콘솔에 콜백 주소를 등록하니까 그 주소의 컨트롤러가 필요해 보여요.
> ✅ **사실**: `/login/oauth2/code/*`는 `OAuth2LoginAuthenticationFilter`가 처리해요. 컨트롤러를 만들면 필터가 먼저 가로채서 호출되지 않거나, 경로를 바꿔 필터를 우회하게 돼요. 로그인 뒤 처리(가입 화면 분기 등)는 `successHandler`나 `OAuth2UserService`에서 해요.

> [!failure] ❌ 오해 3: "같은 이메일이면 기존 회원에 자동 연결하면 편하다"
> **왜 그렇게 생각하기 쉬울까?** 사용자 입장에서 계정이 하나로 합쳐지니 편해요.
> ✅ **사실**: 공급자가 이메일 소유를 검증하지 않았거나, 이메일이 재사용되면 **남의 계정에 들어가는** 길이 돼요. 연결 키는 `(iss, sub)`, 이메일 기반 연결은 `email_verified=true`이고 신뢰하는 공급자일 때만, 가능하면 **기존 계정으로 로그인한 상태에서** "계정 연결"을 하게 해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `authorization_request_not_found`
> **증상**: 공급자 로그인 후 돌아오면 `/login?error`. 로그엔 `[authorization_request_not_found]`.
> **원인**: 인가 요청이 **세션**에 저장되는데 콜백 때 그 세션을 못 찾았어요. 같은 호스트 다른 포트의 쿠키 덮어쓰기(5.3 C), 로드 밸런서 뒤에서 세션 미공유, `SameSite=Strict` 세션 쿠키(공급자에서 돌아오는 요청은 다른 사이트에서 시작돼 쿠키가 안 실림), 콜백 전에 세션이 만료된 경우 등이에요.
> **해결**: 호스트·쿠키 이름 분리, 세션 공유([[13-05_Spring_Session|13-05]]) 또는 스티키 세션, 세션 쿠키는 `SameSite=Lax`(기본) 유지.

> [!warning] ⚠️ 함정 2: 프록시 뒤에서 `redirect_uri` 불일치
> **증상**: 운영에서만 공급자 화면에 "redirect_uri mismatch"가 떠요.
> **원인**: `{baseUrl}`이 프록시 내부 주소(`http://10.0.0.5:8080`)로 계산됐어요.
> **해결**: `server.forward-headers-strategy=native`(또는 `framework`)로 `X-Forwarded-*`를 반영하고, 공급자 콘솔에 **공개 주소**를 등록해요. 필요하면 `redirect-uri`를 고정 문자열로 적어요.

> [!warning] ⚠️ 함정 3: 기본 로그인 페이지가 원인을 숨긴다
> **증상**: 어떤 실패든 "Invalid credentials"만 보여서(5.3) 원인을 몰라요.
> **원인**: 보안상 기본 페이지는 상세 오류를 보여 주지 않아요.
> **해결**: `oauth2Login(o -> o.failureHandler(...))`로 `OAuth2AuthenticationException`의 오류 코드(`authorization_request_not_found`, `invalid_request`, `invalid_id_token`, `invalid_client` …)를 **로그**에 남기고, 사용자에겐 일반 문구 + 재시도 버튼을 보여 줘요.

**베스트 프랙티스**

- **OIDC 공급자는 `issuer-uri`**, OAuth 2.0 공급자는 주소·`user-name-attribute`를 정확히.
- **`OAuth2UserService`는 위임 + 확장** — 표준 처리 뒤 `(iss, sub)`로 회원 연결, 우리 권한 추가.
- **SPA는 BFF**, 아니면 일회용 코드 교환. 토큰을 URL에 싣지 않기.
- **실패 원인 로깅** — `failureHandler`로 오류 코드 기록.
- **로컬 개발은 호스트 분리** — 인가 서버와 클라이언트를 `localhost`/`127.0.0.1`로 나누기.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 필터와 기본 경로 (펼치기)
> - `OAuth2AuthorizationRequestRedirectFilter.DEFAULT_AUTHORIZATION_REQUEST_BASE_URI` = `/oauth2/authorization`, `OAuth2LoginAuthenticationFilter.DEFAULT_FILTER_PROCESSES_URI` = `/login/oauth2/code/*`, 세션에 인가 요청이 없으면 오류 코드 `authorization_request_not_found`.
> - 인가 요청 저장은 `HttpSessionOAuth2AuthorizationRequestRepository`(세션). 세션 없이 쓰려면 이 저장소를 바꿔요(쿠키 기반 등).
> - `CommonOAuth2Provider`: `GOOGLE`, `GITHUB`, `FACEBOOK`, `X`, `OKTA`, 기본 redirect `{baseUrl}/{action}/oauth2/code/{registrationId}`.
>
> 📁 `spring-security-oauth2-client/.../web/OAuth2AuthorizationRequestRedirectFilter.java`, `OAuth2LoginAuthenticationFilter.java`, `HttpSessionOAuth2AuthorizationRequestRepository.java` / `spring-security-config/.../oauth2/client/CommonOAuth2Provider.java`

> [!info]- 🔬 소스 코드로 확인 2 — 7.0의 PKCE 기본값 (펼치기)
> - 7.1.1 `ClientRegistration.ClientSettings.Builder`: `private boolean requireProofKey = true;`. 등록의 그랜트가 `authorization_code`가 아니면 `validateAuthorizationGrantTypes()`가 `requireProofKey(false)`로 되돌려요.
> - 6.5.7 jar의 같은 `Builder()` 생성자는 필드를 설정하지 않아 기본 `false`예요(`javap -c`로 확인).
> - `DefaultOAuth2AuthorizationRequestResolver`: `ClientAuthenticationMethod.NONE`이거나 `clientSettings.isRequireProofKey()`면 PKCE(`OAuth2AuthorizationRequestCustomizers.withPkce()`) 적용, `openid` 스코프면 `nonce` 적용.
>
> 📁 `spring-security-oauth2-client/.../registration/ClientRegistration.java`, `.../web/DefaultOAuth2AuthorizationRequestResolver.java` (7.1.1 vs 6.5.7)

> [!info]- 🔬 소스 코드로 확인 3 — 사용자 서비스 (펼치기)
> - `OidcUserService`: `retrieveUserInfo` 조건(`OidcUserRequestUtils.shouldRetrieveUserInfo` — UserInfo 주소가 있고, 액세스 토큰 스코프가 프로필류 클레임을 허락할 때 등)이 맞으면 UserInfo를 불러 ID 토큰과 합치고 `sub` 일치를 확인해요. 기본 권한은 `OIDC_USER` + `SCOPE_…`.
> - `DefaultOAuth2UserService`: `user-info-uri` 호출 → `user-name-attribute`가 없으면 오류(`missing_user_name_attribute`), 권한은 `OAUTH2_USER` + `SCOPE_…`.
>
> 📁 `spring-security-oauth2-client/.../oidc/userinfo/OidcUserService.java`, `.../userinfo/DefaultOAuth2UserService.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Spring Social (2010~, 종료) | 공급자별 API 바인딩 | 표준 이전 |
> | **5.0 (2017)** | `oauth2Login()` + OIDC, `CommonOAuth2Provider` | 표준 기반 소셜 로그인 |
> | 5.1~5.3 | `issuer-uri` 디스커버리, PKCE(공개 클라이언트) | |
> | 6.2 · 6.4 | OIDC Back-channel 로그아웃 수신 ([[14-05_OpenID_Connect\|14-05]]) | |
> | 6.5 | `ClientRegistration.ClientSettings`(`requireProofKey`, 기본 false) | 기밀 클라이언트 PKCE 선택 가능 |
> | **7.0 (2025-11)** | `requireProofKey` 기본 **true**, password grant 제거 | PKCE 기본 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - `oauth2Login()` = 리다이렉트 필터(인가 요청 생성·세션 저장) + 로그인 필터(콜백·코드 교환·검증) + 사용자 서비스.
> - 등록: 흔한 공급자는 ID·비밀만, OIDC는 `issuer-uri`, 그 밖엔 주소·`user-name-attribute`.
> - **`OAuth2UserService` 위임 + 확장**으로 `(iss, sub)` 회원 연결과 우리 권한 부여.
> - 7.0부터 PKCE 기본. 흔한 오류: `authorization_request_not_found`(세션 분실), `invalid_request code_challenge`(PKCE 불일치), redirect 불일치(프록시).
> - SPA는 BFF 또는 일회용 코드 교환, 토큰을 URL에 싣지 않기.
> - 🔑 **한 문장 암기**: "**제휴사 창구는 스프링이 안내하고, 회원 명부 연결만 우리가 — 키는 이메일이 아니라 (iss, sub).**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[14-04_OAuth2_핵심_개념|14-04 OAuth 2.0]], [[14-05_OpenID_Connect|14-05 OIDC]], [[13-05_Spring_Session|13-05 세션 공유]], [[13-07_권한_설계|13-07 권한]]
- 이 장을 기반으로 하는 개념: [[14-07_OAuth2_Client|14-07 OAuth2 Client]], [[14-11_보안_아키텍처_실전|14-11 BFF]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.1 설정에서 `scope=openid,profile`을 `scope=profile`(openid 없음)로 바꾸면 무엇이 달라질까요?

> [!success]- 정답과 해설
> OIDC가 아니게 돼서 ID 토큰이 없고, `OidcUserService` 대신 `DefaultOAuth2UserService`가 `user-info-uri`로 사용자 정보를 가져와요. principal은 `DefaultOAuth2User`, 기본 권한은 `OAUTH2_USER` + `SCOPE_profile`. 인가 요청엔 `nonce`가 빠져요(PKCE는 그대로). 5.1의 `memberLinkingUserService()`는 OIDC용이라 호출되지 않아요. 그리고 `openid` 없는 토큰으로는 인가 서버의 UserInfo가 403이라([[14-05_OpenID_Connect|14-05]] N2) 실제로는 로그인이 실패해요. 실행해 보니 `[invalid_user_info_response] … 403 … {"error":"insufficient_scope"}`로 `/login?error`였어요. OIDC 공급자엔 `openid`를 넣어요.

**문제 2. (버그 찾기)** 아래 구성에서 운영 배포 후 문제가 될 부분 세 가지는?

```java
@GetMapping("/login/oauth2/code/kakao")             // 콜백 직접 처리
String callback(@RequestParam String code) { … }

@Bean OAuth2UserService<…> svc() {
    return req -> { var u = delegate.loadUser(req);
        Member m = members.findByEmail((String) u.getAttribute("email")).orElseGet(() -> join(u));
        return u; };                                   // 우리 권한 없이 반환
}
// 세션 쿠키: server.servlet.session.cookie.same-site=strict
```

> [!success]- 정답과 해설
> 1. **콜백 컨트롤러** — 필터가 처리하는 경로라 컨트롤러는 의미가 없거나 충돌해요(오해 2).
> 2. **이메일로 회원 연결 + 우리 권한 미부여** — 계정 탈취 위험(오해 3), 그리고 `ROLE_MEMBER` 같은 권한이 없어 인가 규칙에서 막혀요.
> 3. **`SameSite=Strict` 세션 쿠키** — 공급자 사이트에서 돌아오는 콜백 요청에 세션 쿠키가 실리지 않아 `authorization_request_not_found`가 나요(함정 1). 기본 `Lax`로 둬요.

**문제 3. (설계 선택)** 각 상황에 맞는 전략은? ⓐ 서버 세션(`oauth2Login`만) ⓑ BFF ⓒ 일회용 코드 교환 후 우리 JWT ⓓ 네이티브 앱이 직접 Code+PKCE
- (A) Thymeleaf 서버 렌더링 웹
- (B) 같은 도메인에서 서빙되는 React SPA, 보안 최우선
- (C) 기존 JWT 기반 API를 그대로 쓰는 SPA, 다른 도메인
- (D) iOS 앱

> [!success]- 정답과 해설
> (A) **ⓐ**. (B) **ⓑ** — 브라우저에 토큰이 없어요. (C) **ⓒ** — 리다이렉트 URL엔 일회용 코드만, 토큰은 POST 응답 본문으로, 저장은 [[14-03_토큰_보안_실전|14-03]] 규칙대로. (D) **ⓓ** — 시스템 브라우저 + PKCE(공개 클라이언트), 받은 공급자 토큰을 우리 서버에서 검증해 우리 토큰으로 바꿔 줘요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 스프링에서 소셜 로그인은 어떻게 동작하나요?
> `oauth2Login()`을 켜면 `OAuth2AuthorizationRequestRedirectFilter`가 `/oauth2/authorization/{id}` 요청에서 state·nonce·PKCE를 포함한 인가 요청을 만들어 세션에 저장하고 공급자로 리다이렉트합니다. 공급자가 `/login/oauth2/code/{id}`로 코드를 돌려주면 `OAuth2LoginAuthenticationFilter`가 state를 비교하고 코드를 토큰으로 교환한 뒤, OIDC면 ID 토큰을 검증하고 `OAuth2UserService`로 사용자 정보를 만들어 세션에 로그인시킵니다. 우리는 공급자 등록과 `OAuth2UserService` 확장으로 회원 연결·권한 부여를 합니다.
>
> ↳ **꼬리 질문**: `authorization_request_not_found`는 왜 나나요? → 인가 요청이 세션에 저장되는데 콜백 때 세션을 못 찾아서입니다. 같은 호스트의 쿠키 덮어쓰기, 세션 미공유, SameSite=Strict 쿠키가 흔한 원인입니다.

> [!question]- Q. 소셜 계정과 우리 회원은 어떻게 연결하나요?
> OIDC면 `(iss, sub)`, OAuth 2.0이면 `(공급자, 공급자 사용자 ID)`를 키로 연결합니다. 이메일은 변경·미검증 위험이 있어 키로 쓰지 않고, 이메일로 기존 계정과 합칠 때는 검증된 이메일이면서 사용자가 기존 계정으로 로그인한 상태에서 명시적으로 연결하게 합니다. 이 로직은 `OidcUserService`/`DefaultOAuth2UserService`를 위임 방식으로 감싸 넣고, 우리 앱 권한도 함께 부여합니다.

---

## ✅ 셀프 체크

- [ ] `oauth2Login()`의 두 필터와 세션에 인가 요청이 저장되는 이유를 설명할 수 있다
- [ ] Boot 속성으로 OIDC·OAuth 2.0 공급자(카카오·네이버 포함)를 등록할 수 있다
- [ ] `OAuth2UserService`를 감싸 `(iss, sub)` 회원 연결과 우리 권한 부여를 구현할 수 있다
- [ ] SPA·모바일에 로그인 결과를 넘기는 전략을 고를 수 있다
- [ ] `authorization_request_not_found`, PKCE 불일치, redirect 불일치의 원인과 해결을 안다

## 📚 참고 자료

- [Spring Security Reference — OAuth 2.0 Login](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/index.html) · [Core Configuration](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/core.html) · [Advanced Configuration](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/advanced.html) — 7.1.1 태그로 확인 2026-11-11
- [Spring Boot Reference — OAuth2 Client](https://docs.spring.io/spring-boot/reference/security/oauth2.html#security.oauth2.client) — v4.1.1
- [카카오 로그인 REST API](https://developers.kakao.com/docs/latest/ko/kakaologin/rest-api) · [네이버 로그인 API 명세](https://developers.naver.com/docs/login/api/api.md) — 5.4 설정의 최신값은 공급자 문서로 확인하세요
- 소스 대조: `spring-security-oauth2-client` 7.1.1 — `OAuth2AuthorizationRequestRedirectFilter`, `OAuth2LoginAuthenticationFilter`, `HttpSessionOAuth2AuthorizationRequestRepository`, `DefaultOAuth2AuthorizationRequestResolver`, `ClientRegistration.ClientSettings`(6.5.7 jar와 비교), `OidcUserService` / `spring-security-config` 7.1.1 — `CommonOAuth2Provider`
- 실행 확인: 내장 인가 서버 + 클라이언트 앱 두 서버를 띄워 `oauth2Login` 전체 흐름(A), PKCE 끈 등록(B), 같은 호스트 쿠키 충돌(C)과 쿠키 이름 분리로 해결(직접 해보기 2), `openid` 없는 로그인(연습 문제 1) — Boot 4.1.1 · Security 7.1.1 · JDK 21. 카카오·네이버(5.4)는 외부 콘솔이 필요해 실행하지 않았어요.

---

⬅️ 이전: [[14-05_OpenID_Connect|14-05 OpenID Connect (OIDC)]] · 🗺 [[14-00_시큐리티_토큰과_OAuth2_개요|파트 지도]] · ➡️ 다음: [[14-07_OAuth2_Client|14-07 OAuth2 Client]]
