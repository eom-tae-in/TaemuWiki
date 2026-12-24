---
id: "14-05"
title: "OpenID Connect (OIDC) — OAuth 2.0 위의 로그인"
part: "14 Spring Security ③ 토큰 · OAuth2 · 최신 인증"
track: "시큐리티"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-11-11
versions: "Spring Security 7.1 (Authorization Server 포함) · Spring Boot 4.1"
tags: [spring, spring/security]
---

# 14-05. OpenID Connect (OIDC) — OAuth 2.0 위의 로그인

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: OAuth는 '인가'인데, 로그인(인증)은 어떻게 할까?
>
> 이 장을 마치면,
> - OIDC가 OAuth 2.0에 **무엇을 더했는지**(`openid` 스코프, **ID 토큰**, UserInfo, 디스커버리)를 **설명할 수 있어요**
> - ID 토큰의 클레임(`iss` `sub` `aud` `azp` `nonce` `auth_time` `sid`)을 읽고 **클라이언트가 검증해야 할 것**을 말할 수 있어요
> - **액세스 토큰과 ID 토큰의 쓰임새**를 구분하고, `nonce`가 무엇을 막는지 알아요
> - **디스커버리**(`.well-known/openid-configuration`)와 **로그아웃**(RP-initiated, Back-channel)의 동작을 설명할 수 있어요
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[14-04_OAuth2_핵심_개념|14-04 OAuth 2.0]], [[14-01_토큰_기반_인증과_JWT|14-01 JWT]] · 📌 기준 Spring Security 7.1(Authorization Server 포함) · Boot 4.1 (확인 2026-11-11)

> **한 줄 요약**: OAuth 2.0만으로는 클라이언트가 "**누가** 로그인했는지"를 표준 방식으로 알 수 없어요. OIDC는 `scope`에 **`openid`를** 넣으면 토큰 응답에 **ID 토큰**(서명된 JWT, "이 사용자가 이 시각에 이 클라이언트를 위해 인증됐다")을 함께 주고, 프로필은 **UserInfo**로, 서버 주소·키는 **디스커버리 문서**로 알려 줘요. **ID 토큰은 클라이언트가 읽는 로그인 증명서**, **액세스 토큰은 API에 내는 출입증**이에요.

🗺 **지금 어디쯤?** `시큐리티` › `14 Spring Security ③` › **OpenID Connect** — [[14-04_OAuth2_핵심_개념|14-04]]의 인가 흐름 위에 "로그인"을 얹어요. 다음 장 [[14-06_OAuth2_Login_소셜_로그인|14-06]]에서 스프링 `oauth2Login()`이 이 모든 걸 자동으로 처리하는 걸 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **OIDC (OpenID Connect)** | OAuth 2.0 위에 얹은 **인증(로그인) 표준** (OpenID Foundation, 2014) |
| **OP / RP** | OpenID Provider(= 인가 서버, 구글·카카오) / Relying Party(= 클라이언트, 우리 앱) |
| **ID 토큰** | 로그인 결과를 담은 **서명된 JWT**. 클라이언트가 읽어요 |
| **`openid` 스코프** | "OIDC로 해 주세요"라는 신호. 이게 있어야 ID 토큰이 나와요 |
| **UserInfo 엔드포인트** | 액세스 토큰을 내면 **프로필 클레임**을 돌려주는 API (`/userinfo`) |
| **디스커버리** | `/.well-known/openid-configuration` — OP의 주소·키·지원 기능을 담은 **안내 문서** |
| **`nonce`** | 인가 요청마다 만드는 일회용 값. ID 토큰에 그대로 돌아와 **재전송**을 막아요 |
| **`sid`** | OP의 로그인 세션 ID. 로그아웃 연동에 써요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**가 "카카오로 로그인"을 OAuth 2.0만으로 만들던 2013년 무렵을 떠올려 봐요.

1. **"누구인지"를 묻는 방법이 제각각** — 액세스 토큰을 받은 뒤, 카카오는 `/v2/user/me`, 페이스북은 `/me`, 구글은 `/userinfo`를 불러 **각자 다른 JSON**에서 사용자 ID를 꺼냈어요. 로그인 연동마다 코드가 새로 필요했어요.
2. **액세스 토큰으로 "로그인"을 증명하는 위험** — 어떤 앱은 "이 액세스 토큰으로 프로필이 조회되면 그 사람으로 로그인"시켰어요. 그런데 액세스 토큰은 **다른 앱을 위해 발급된 것**일 수도 있어요. 공격자가 자기 앱에서 받은 피해자의 토큰을 우리 앱에 내밀면 피해자로 로그인됐어요(토큰 대체 공격).
3. **설정 주소를 하드코딩** — 인가·토큰·키 주소를 앱마다 손으로 적었고, 제공자가 키를 바꾸면 앱이 깨졌어요.

OIDC는 이걸 표준으로 정리했어요. **"로그인 결과는 ID 토큰으로, 받는 쪽(`aud`)이 명시된 서명 문서로"**, **"프로필은 UserInfo로, 정해진 클레임 이름으로"**, **"주소와 키는 디스커버리 문서로"**.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> [[14-04_OAuth2_핵심_개념|14-04]]의 대리 주차 창구(인가 서버)를 다시 떠올려요.
>
> - **액세스 토큰** = 발레 키. 주차장(API)에 내는 거예요. 요원(클라이언트)은 키가 **누구 차인지** 꼭 알 필요가 없어요.
> - **ID 토큰** = 창구가 요원에게 따로 써 주는 **본인 확인서**. "**이 손님(태인)이** **오후 2시**에 **당신(cafe-web) 앞에서** 신분 확인을 마쳤음 — 창구 도장". 요원은 확인서를 **자기가 읽고** 손님을 맞아요. 주차장에 내는 게 아니에요.
> - **`nonce`** = 요원이 창구에 갈 때 쓴 **일회용 접수 번호**. 확인서에 그 번호가 찍혀 와야 "내가 방금 요청한 확인서"라고 믿어요. 옛 확인서를 복사해 와도 번호가 달라 소용없어요.
> - **디스커버리 문서** = 창구 입구의 **안내판**. "발급은 2번 창구, 도장 견본은 여기, 확인서 형식은 이것."
>
> **비유와 실제가 다른 점**: 실제 ID 토큰은 **클라이언트용(`aud`=client_id)으로** 발급돼서, 다른 앱이나 API에 내밀면 안 돼요. 확인서를 주차장 출입증처럼 쓰는 순간 OIDC의 안전장치가 무너져요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 OAuth 2.0에 더해진 것

| | OAuth 2.0 | + OIDC |
|---|---|---|
| 목적 | 인가 위임 | **인증(로그인)** + 인가 |
| 요청 | `scope=order:read` | `scope=`**`openid`**` profile …` + **`nonce`** |
| 토큰 응답 | `access_token`, `refresh_token` | + **`id_token`** (5.2 T) |
| 사용자 정보 | 제공자마다 다른 API | **UserInfo** + 표준 클레임 (`name`, `email`, `preferred_username` …) |
| 설정 | 수동 | **디스커버리** + JWK Set |
| 로그아웃 | 없음 | RP-initiated, Back-channel, Front-channel 로그아웃 |

흐름 자체는 [[14-04_OAuth2_핵심_개념|14-04]]의 **Authorization Code + PKCE 그대로**예요. `openid`를 넣었을 뿐인데 응답에 `id_token`이 붙고, `openid`가 없으면 ID 토큰이 없어요(5.2 N).

### 4.2 ID 토큰 읽기

```json
{ "iss": "http://localhost:42227",        // 발급자 — 디스커버리의 issuer와 같아야
  "sub": "taein",                           // 사용자 식별자 — OP 안에서 고유, 바뀌지 않음
  "aud": "cafe-web",                        // 이 토큰을 받을 클라이언트 = 우리 client_id
  "azp": "cafe-web",                        // 토큰을 요청한 당사자
  "nonce": "n-43507630",                    // 우리가 보낸 값 그대로
  "auth_time": 1794384301,                  // 사용자가 실제로 인증한 시각
  "sid": "KwhOc3RVVt4ZF51V4tR9_8nE-z-K…",   // OP 세션 ID (로그아웃 연동)
  "exp": 1794386102, "iat": 1794384302, "jti": "8202ad4b-…",
  "name": "엄태인", "preferred_username": "taein", "email": "taein@springcafe.com", "email_verified": true }
```

클라이언트가 **반드시** 확인하는 것(OIDC Core 3.1.3.7):

1. **서명** — 디스커버리의 `jwks_uri` 공개키로.
2. **`iss`** = 기대한 OP.
3. **`aud`에 내 `client_id`가 있음** (+ 여럿이면 `azp` = 내 `client_id`).
4. **`exp`·`iat`** — 시계 오차 허용(스프링 클라이언트 기본 60초).
5. **`nonce`** = 이번 인가 요청에 보낸 값.

이 중 3번이 2절의 "토큰 대체 공격"을 막아요. 다른 앱용 ID 토큰은 `aud`가 달라 거부돼요. 5번은 **ID 토큰 재전송**(예전에 가로챈 ID 토큰을 다시 넣기)을 막아요.

`sub`는 **OP 안에서만** 고유해요. 우리 회원 DB와 연결할 땐 **`(iss, sub)` 쌍**을 키로 써요. 이메일은 바뀌거나 재사용될 수 있어서 키로 쓰면 계정 탈취로 이어질 수 있어요([[14-06_OAuth2_Login_소셜_로그인|14-06]] 함정).

### 4.3 액세스 토큰 vs ID 토큰

| | 액세스 토큰 | ID 토큰 |
|---|---|---|
| 받는 쪽(`aud`) | **리소스 서버**(API) | **클라이언트**(우리 앱) |
| 쓰는 법 | `Authorization: Bearer`로 API에 제출 | 클라이언트가 **읽고 검증**해 로그인 처리 |
| 형식 | 아무거나(JWT·불투명) — 클라이언트는 해석하지 않음 | **항상 JWT** |
| 담는 것 | 스코프·권한 | 사용자 신원·인증 시각·세션 |

- ID 토큰을 API에 Bearer로 보내면 안 돼요. 스프링 인가 서버의 `/userinfo`에 ID 토큰을 Bearer로 내자 **401**이었어요(5.2 U2).
- 반대로 액세스 토큰을 열어 사용자 정보를 꺼내는 것도 피해요. 액세스 토큰 형식은 OP 마음대로 바뀔 수 있어요.

### 4.4 UserInfo와 스코프별 클레임

UserInfo는 **액세스 토큰**으로 부르는 API예요(`openid` 스코프 필요). 돌려주는 클레임은 **허락된 스코프**에 따라 걸러져요.

| 스코프 | 클레임 |
|---|---|
| `openid` | `sub` |
| `profile` | `name`, `family_name`, `given_name`, `preferred_username`, `picture`, `locale` … |
| `email` | `email`, `email_verified` |
| `address` · `phone` | `address` · `phone_number`, `phone_number_verified` |

5.2에서 ID 토큰엔 `email`이 들어 있었지만(커스터마이저가 무조건 넣었어요), UserInfo는 `email` 스코프가 없어서 `email`을 **빼고** 돌려줬어요(U). 스프링 인가 서버의 기본 UserInfo는 ID 토큰의 클레임을 **스코프로 걸러서** 돌려주거든요. ID 토큰에 무엇을 넣을지도 스코프에 맞추는 게 좋아요.

### 4.5 디스커버리

`GET {issuer}/.well-known/openid-configuration` 하나로 클라이언트가 필요한 모든 걸 알아요. 스프링 클라이언트·리소스 서버의 `issuer-uri` 설정이 바로 이 문서를 읽어요([[14-06_OAuth2_Login_소셜_로그인|14-06]], [[14-08_OAuth2_Resource_Server|14-08]]).

| 필드 | 5.2의 값 |
|---|---|
| `issuer` | `http://localhost:42227` |
| `authorization_endpoint` · `token_endpoint` | `/oauth2/authorize` · `/oauth2/token` |
| `jwks_uri` | `/oauth2/jwks` |
| `userinfo_endpoint` | `/userinfo` |
| `end_session_endpoint` | `/connect/logout` |
| `id_token_signing_alg_values_supported` | `["RS256"]` |
| `subject_types_supported` | `["public"]` |

`issuer` 값은 ID 토큰의 `iss`와 **글자 하나까지** 같아야 해요. 프록시 뒤에서 `http`/`https`나 포트가 어긋나면 로그인이 실패해요(7절).

### 4.6 로그아웃

```mermaid
sequenceDiagram
    autonumber
    participant B as 브라우저
    participant RP as 우리 앱 (RP)
    participant OP as OP (인가 서버)
    participant RP2 as 다른 앱 (RP2)
    Note over B,OP: RP-initiated logout
    B->>RP: POST /logout
    RP->>RP: 우리 세션 삭제
    RP-->>B: 302 → OP end_session_endpoint?id_token_hint&post_logout_redirect_uri&state
    B->>OP: GET /connect/logout …
    OP->>OP: OP 세션 삭제
    OP-->>B: 302 → post_logout_redirect_uri?state
    Note over OP,RP2: Back-channel logout
    OP->>RP2: POST /logout/connect/back-channel/{id}  logout_token(JWT: sid · sub · events)
    RP2->>RP2: 그 sid의 세션 삭제
```

- **RP-initiated**: 우리 앱이 로그아웃할 때 OP 세션도 끝내도록 브라우저를 `end_session_endpoint`로 보내요. `id_token_hint`로 누구의 세션인지 알려 주고, `post_logout_redirect_uri`는 **등록된 값**이어야 해요. 5.2에서 등록된 주소는 `302 → http://127.0.0.1:8080/?state=bye`, 등록 안 된 주소는 **400**(세션 유지)이었어요. 로그아웃 뒤 다시 인가 요청을 보내자 로그인 페이지로 갔어요(L2).
- **Back-channel**: OP가 **서버 대 서버로** 다른 RP들에게 `logout_token`(JWT)을 보내, 같은 OP 세션으로 로그인한 앱들을 **한 번에** 로그아웃시켜요. 스프링 클라이언트는 6.2부터 `oidcLogout(l -> l.backChannel(...))`로 **받는 쪽**을 지원해요(기본 경로 `/logout/connect/back-channel/{registrationId}`). 스프링 인가 서버(7.1.1)에는 **보내는 기능이 없어서**, OP가 Keycloak·Okta 같은 제품일 때 주로 써요.
- **Front-channel**: OP 로그아웃 페이지가 각 RP의 로그아웃 URL을 iframe으로 여는 방식. 서드파티 쿠키 차단으로 점점 안 쓰여요.

---

## 5. 🟡 코드로 보기

> [!info] 실행 환경
> [[14-04_OAuth2_핵심_개념|14-04]]와 같은 **내장 Spring Authorization Server**(Boot 4.1 속성)를 띄우고, 클라이언트 요청을 `HttpClient`로 손으로 보냈어요. Boot의 기본 인가 서버 체인은 `.oidc(withDefaults())`를 켜 둬서 디스커버리·UserInfo·로그아웃 엔드포인트가 바로 있어요.

### 5.1 ID 토큰에 프로필 클레임 넣기 (인가 서버 쪽)

```java
@Bean
OAuth2TokenCustomizer<JwtEncodingContext> idTokenClaims(MemberRepository members) {
    return ctx -> {
        if (OidcParameterNames.ID_TOKEN.equals(ctx.getTokenType().getValue())) {        // ID 토큰에만
            Member m = members.findByUsername(ctx.getPrincipal().getName());
            ctx.getClaims().claim("name", m.name())
                           .claim("preferred_username", m.username())
                           .claim("email", m.email()).claim("email_verified", m.emailVerified());
        }
    };
}
```

스프링 인가 서버는 `OAuth2TokenCustomizer<JwtEncodingContext>` 빈을 찾아 ID 토큰·액세스 토큰(JWT)을 만들 때 불러요([[14-09_Spring_Authorization_Server|14-09]]). 실험에선 고정값을 넣었어요.

### 5.2 디스커버리 → 로그인 → ID 토큰 검증 → UserInfo → 로그아웃 — 실행해 보기

```java
String d = get("/.well-known/openid-configuration").body();                         // ① 안내판
String nonce = "n-" + random();
// 인가 요청에 scope=openid profile, nonce 추가 → 로그인 · 동의 → code → 토큰 교환 (14-04와 같음)
String idToken = json(tokenResponse, "id_token");

JwtDecoder dec = NimbusJwtDecoder.withJwkSetUri(json(d, "jwks_uri")).build();        // ② 공개키로 서명 검증
Jwt id = dec.decode(idToken);
boolean ok = id.getIssuer().toString().equals(json(d, "issuer"))                     // ③ iss
          && id.getAudience().contains("cafe-web")                                   //    aud
          && nonce.equals(id.getClaimAsString("nonce"));                             //    nonce

get("/userinfo", "Authorization", "Bearer " + accessToken);                          // ④ 프로필
get("/connect/logout?id_token_hint=" + idToken
    + "&post_logout_redirect_uri=" + enc("http://127.0.0.1:8080/") + "&state=bye");  // ⑤ RP-initiated 로그아웃
```

```
// 결과 (Boot 4.1.1 · Security 7.1.1 Authorization Server, 실제 HTTP)
D issuer = http://localhost:42227
D authorization_endpoint = http://localhost:42227/oauth2/authorize · token_endpoint = …/oauth2/token
D jwks_uri = …/oauth2/jwks · userinfo_endpoint = …/userinfo · end_session_endpoint = …/connect/logout
D scopes_supported = ["openid"] · id_token_signing_alg_values_supported = ["RS256"] · subject_types_supported = ["public"]
T id_token header  = {"kid":"96773693-5824-4466-aa31-b5b840935624","alg":"RS256"}
T id_token payload = {"sub":"taein","email_verified":true,"iss":"http://localhost:42227","preferred_username":"taein",
                      "nonce":"n-43507630","sid":"KwhOc3RVVt4ZF51V4tR9_8nE-z-K-kuo2wnJ1XxRL8s","aud":"cafe-web","azp":"cafe-web",
                      "auth_time":1794384301,"name":"엄태인","exp":1794386102,"iat":1794384302,"jti":"8202ad4b-…","email":"taein@springcafe.com"}
V 서명 검증 OK, iss 일치=true aud에 client_id=true nonce 일치=true azp=cafe-web
U  /userinfo (access token, scope=openid profile) = 200 {"sub":"taein","preferred_username":"taein","name":"엄태인"}
U2 /userinfo 에 id_token을 Bearer로             = 401
L0 (로그인 상태) 등록 안 된 post_logout_redirect_uri = 400 (오류 페이지) → 그 뒤 인가 요청은 로그인 없이 code 발급(세션 유지)
L  RP-initiated logout                           = 302 → http://127.0.0.1:8080/?state=bye
L2 로그아웃 후 다시 authorize                       = 302 → http://localhost:42227/login
N  openid 없이 (cafe-spa, scope=order:read)       = 200 id_token 있음=false scope=order:read
N2 openid 없는 토큰으로 /userinfo                    = 403
```

- **T**: ID 토큰 수명(`exp - iat`)은 30분(1800초), 액세스 토큰(5분)과 따로예요. `aud`·`azp` 모두 `cafe-web`, 우리가 보낸 `nonce`가 그대로 왔어요.
- **U**: `profile` 스코프만 허락됐으니 `email`은 빠졌어요(4.4).
- **U2**: ID 토큰은 API 출입증이 아니에요(4.3).
- **N·N2**: `openid` 없이 받은 토큰은 ID 토큰도 없고, UserInfo도 403(스코프 부족)이에요. "로그인"하려면 `openid`가 필수예요.
- 디스커버리의 `scopes_supported`엔 `openid`만 있어요. 클라이언트별 스코프는 각 클라이언트 등록에서 정해지거든요.

### 5.3 ☕ Spring Café — 스프링 클라이언트는 이걸 다 해 준다

```properties
spring.security.oauth2.client.registration.cafe.client-id=cafe-web
spring.security.oauth2.client.registration.cafe.client-secret=web-secret
spring.security.oauth2.client.registration.cafe.scope=openid,profile,order:read
spring.security.oauth2.client.provider.cafe.issuer-uri=https://auth.springcafe.com     # ① 디스커버리로 나머지 자동
```

```java
http.oauth2Login(Customizer.withDefaults())
    .logout(l -> l.logoutSuccessHandler(oidcLogoutSuccessHandler))                      // ② RP-initiated
    .oidcLogout(o -> o.backChannel(Customizer.withDefaults()));                          // ③ Back-channel 수신

@Bean OidcClientInitiatedLogoutSuccessHandler oidcLogoutSuccessHandler(ClientRegistrationRepository repo) {
    var h = new OidcClientInitiatedLogoutSuccessHandler(repo);
    h.setPostLogoutRedirectUri("{baseUrl}/");
    return h;
}
```

① `issuer-uri` 하나로 디스커버리 문서를 읽어 인가·토큰·JWK·UserInfo 주소를 채워요. ② 로그아웃 성공 후 `end_session_endpoint`로 `id_token_hint`와 함께 보내 줘요. ③ OP의 `logout_token`을 받아 해당 `sid` 세션을 끝내요. `nonce` 생성·검증, ID 토큰 서명·`iss`·`aud`·`azp`·`exp` 검증도 자동이에요(8절). 실제 연결은 [[14-06_OAuth2_Login_소셜_로그인|14-06]]에서 실행해 봐요.

> [!example] 🧪 직접 해보기
> 1. `https://accounts.google.com/.well-known/openid-configuration`을 브라우저로 열어 이 장의 필드를 찾아보세요. 카카오도 `https://kauth.kakao.com/.well-known/openid-configuration`을 제공해요.
> 2. 5.2에서 `nonce`를 다른 값으로 바꿔 비교해 보세요. 서명은 통과하지만 **nonce 검사에서** 걸러야 해요. 서명 검증만으로는 재전송을 못 막는다는 걸 확인해요.
> 3. 인가 요청에 `scope=openid profile email`을 넣고, `cafe-web` 등록 스코프에 `email`을 추가해 다시 해 보세요. UserInfo에 `email`이 나타나요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "액세스 토큰이 JWT니까 거기서 사용자 정보를 꺼내 로그인 처리하면 된다"
> **왜 그렇게 생각하기 쉬울까?** 액세스 토큰에도 `sub`가 들어 있는 경우가 많아요.
> ✅ **사실**: 액세스 토큰은 **리소스 서버용**이라 형식이 보장되지 않고(불투명일 수도), `aud`가 우리 앱이 아닐 수도 있어요. 2절의 토큰 대체 공격이 바로 이 실수에서 나와요. 로그인은 **ID 토큰**(`aud` = 내 client_id, `nonce` 확인)으로 해요.

> [!failure] ❌ 오해 2: "ID 토큰을 API에 보내 인증하면 된다"
> **왜 그렇게 생각하기 쉬울까?** 사용자 정보가 다 들어 있는 서명된 JWT니까요.
> ✅ **사실**: ID 토큰의 `aud`는 **클라이언트**예요. API가 이걸 받아 주면 다른 클라이언트의 ID 토큰도 통과시키게 되고, 스코프 같은 인가 정보도 없어요. 스프링 인가 서버도 ID 토큰을 Bearer로 받지 않았어요(5.2 U2). API엔 **액세스 토큰**을 보내요.

> [!failure] ❌ 오해 3: "이메일로 사용자를 식별하면 된다"
> **왜 그렇게 생각하기 쉬울까?** 사람이 읽기 쉽고 고유해 보여요.
> ✅ **사실**: 이메일은 바뀌고, 일부 제공자에선 **검증되지 않은** 이메일을 줄 수도 있어요(`email_verified`). 계정 식별은 **`(iss, sub)`로** 하고, 이메일로 기존 계정과 자동 연결할 땐 `email_verified=true`이고 믿을 만한 제공자일 때만 해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 프록시 뒤에서 `issuer` 불일치
> **증상**: 운영에 올리자 로그인이 `[invalid_id_token] The ID Token contains invalid claims: {iss=http://auth:9000}` 같은 오류로 실패해요.
> **원인**: 인가 서버가 자기 주소를 내부 주소(`http://auth:9000`)로 인식해 그 값으로 `iss`를 찍었는데, 클라이언트는 공개 주소(`https://auth.springcafe.com`)를 기대했어요.
> **해결**: 인가 서버에 `spring.security.oauth2.authorizationserver.issuer`를 **공개 주소로 고정**하고, 프록시 헤더(`server.forward-headers-strategy`)를 맞춰요. 디스커버리 문서의 `issuer`와 클라이언트 설정의 `issuer-uri`가 **글자 하나까지** 같은지 확인해요.

> [!warning] ⚠️ 함정 2: 로그아웃이 "우리 앱만" 됐다
> **증상**: 로그아웃 버튼을 눌렀는데 "로그인" 버튼을 누르자 비밀번호 입력 없이 바로 다시 로그인돼요.
> **원인**: 우리 세션만 지웠고 **OP 세션은 살아 있어서**, 다음 인가 요청에서 OP가 바로 코드를 줬어요(SSO니까 정상 동작이에요).
> **해결**: 의도가 "완전히 로그아웃"이라면 **RP-initiated 로그아웃**(`OidcClientInitiatedLogoutSuccessHandler`)으로 OP 세션도 끝내요. `post_logout_redirect_uri`는 OP에 등록해야 해요(미등록 → 400, 5.2 L0).

> [!warning] ⚠️ 함정 3: ID 토큰을 오래 들고 다님
> **증상**: 프런트엔드가 ID 토큰을 `localStorage`에 저장하고 "로그인 상태" 판단에 계속 썼어요.
> **원인**: ID 토큰은 **로그인 순간**의 증명서예요. 그 뒤의 세션 유지 수단이 아니에요.
> **해결**: ID 토큰은 로그인 처리에 쓰고, 이후 상태는 **우리 앱의 세션**(또는 짧은 액세스 토큰 + 갱신 토큰)으로 관리해요. 로그아웃용 `id_token_hint` 정도만 서버에 보관해요.

**베스트 프랙티스**

- **로그인 = `openid` + ID 토큰 검증**(서명·`iss`·`aud`·`azp`·`exp`·`nonce`), API = 액세스 토큰.
- **식별 키는 `(iss, sub)`**, 이메일은 `email_verified` 확인 후 보조로.
- **`issuer-uri` 하나로 설정** — 디스커버리에 맡기고 주소를 하드코딩하지 않기.
- **로그아웃은 RP-initiated**, 여러 앱이 SSO로 묶였다면 Back-channel까지.
- **직접 검증하지 말고 `oauth2Login()`** — 위 검증이 기본으로 들어 있어요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 스프링 클라이언트의 ID 토큰 검증 (펼치기)
> - `OidcIdTokenValidator`: 필수 클레임(`iss` `sub` `aud` `exp` `iat`) 확인, `iss` = 프로바이더의 issuer, `aud`에 `client_id`, `aud`가 여럿이면 `azp` 확인, `azp`가 있으면 `client_id`와 같아야 함, `exp`·`iat`는 `DEFAULT_CLOCK_SKEW = 60초` 허용.
> - `OidcAuthorizationCodeAuthenticationProvider`: 인가 요청에 저장해 둔 `nonce`를 해시해(`createHash`, SHA-256) ID 토큰의 `nonce`와 비교, 다르면 `invalid_nonce`. 즉 스프링은 요청에 **원문이 아니라 해시**를 `nonce`로 보내요.
> - `DefaultOAuth2AuthorizationRequestResolver`: `openid` 스코프면 `applyNonce(...)`로 nonce를 붙여요.
>
> 📁 `spring-security-oauth2-client/.../oidc/authentication/OidcIdTokenValidator.java`, `OidcAuthorizationCodeAuthenticationProvider.java`, `.../web/DefaultOAuth2AuthorizationRequestResolver.java` (7.1.1)

> [!info]- 🔬 소스 코드로 확인 2 — 로그아웃 지원 범위 (펼치기)
> - 클라이언트: `OidcClientInitiatedLogoutSuccessHandler`(RP-initiated), `OidcLogoutConfigurer` + `OidcBackChannelLogoutFilter`(`@since 6.2`, 기본 경로 `/logout/connect/back-channel/{registrationId}`), `OidcBackChannelLogoutHandler`(`@since 6.4`), `OidcSessionRegistry`(sid ↔ 세션 매핑).
> - 인가 서버(7.1.1): `end_session_endpoint`(`/connect/logout`, RP-initiated)를 제공해요. 소스에 back-channel `logout_token` **발신** 구현은 없어요.
>
> 📁 `spring-security-config/.../oauth2/client/OidcLogoutConfigurer.java`, `OidcBackChannelLogoutFilter.java` / `spring-boot-security-oauth2-authorization-server`의 `OidcEndpoint.logoutUri = "/connect/logout"`

> [!info]- 🔬 표준으로 확인 3 — OIDC 스펙 (펼치기)
> - **OpenID Connect Core 1.0**: ID 토큰 클레임(2절), 검증 절차(3.1.3.7), `nonce`(3.1.2.1), UserInfo(5.3), 스코프별 표준 클레임(5.4).
> - **OpenID Connect Discovery 1.0**: `/.well-known/openid-configuration`, `issuer`는 ID 토큰 `iss`와 정확히 같아야 함.
> - **RP-Initiated Logout 1.0**, **Back-Channel Logout 1.0**(`logout_token`의 `events` 클레임 `http://schemas.openid.net/event/backchannel-logout`), **Front-Channel Logout 1.0**.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | 2005~2007 | OpenID 1.0·2.0 (XML, URL 기반 신원) | OAuth와 별개 |
> | **2014** | **OpenID Connect 1.0** — OAuth 2.0 위의 JSON/JWT 인증 | 소셜 로그인 표준화 |
> | 2015~ | 구글·마이크로소프트·카카오 등 주요 제공자가 차례로 채택 | |
> | Spring Security 5.0 · 5.1 | `oauth2Login` + OIDC 지원 | |
> | 6.2 · 6.4 | Back-channel 로그아웃 수신, 세션 연동 개선 | |
> | 7.x (Authorization Server 포함) | 인가 서버가 OIDC Provider(디스커버리·UserInfo·`/connect/logout`) | |
>
> SAML([[13-11_엔터프라이즈_인증|13-11]])이 XML로 하던 "누가 로그인했는지 서명된 문서로 알려 주기"를, OIDC는 OAuth 2.0 흐름 위에 JSON·JWT로 다시 만들었어요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - OIDC = OAuth 2.0 + **`openid` 스코프 → ID 토큰** + UserInfo + 디스커버리 + 로그아웃.
> - **ID 토큰은 클라이언트가 읽는 로그인 증명서**(`aud`=client_id), **액세스 토큰은 API 출입증**.
> - 검증: 서명(JWK) · `iss` · `aud`/`azp` · `exp` · **`nonce`**. 식별은 **`(iss, sub)`**.
> - UserInfo는 **허락된 스코프**만큼 클레임을 줘요.
> - 로그아웃: RP-initiated(OP 세션까지), Back-channel(다른 앱까지).
> - 🔑 **한 문장 암기**: "**발레 키는 주차장에, 본인 확인서는 내가 읽는다 — 접수 번호(nonce)까지 맞춰서.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[14-04_OAuth2_핵심_개념|14-04 OAuth 2.0]], [[14-01_토큰_기반_인증과_JWT|14-01 JWT]], [[13-11_엔터프라이즈_인증|13-11 SAML vs OIDC]]
- 이 장을 기반으로 하는 개념: [[14-06_OAuth2_Login_소셜_로그인|14-06 oauth2Login]], [[14-09_Spring_Authorization_Server|14-09 OIDC Provider 만들기]], [[14-11_보안_아키텍처_실전|14-11 SSO 아키텍처]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.2의 인가 서버에서 `cafe-web`이 `scope=openid profile`로 로그인했어요. 다음 결과는?
- (a) 토큰 응답의 키 목록
- (b) 같은 액세스 토큰으로 `/userinfo`
- (c) ID 토큰을 `cafe-spa`(다른 클라이언트)가 받아 4.2의 검증을 하면

> [!success]- 정답과 해설
> (a) `access_token`, `refresh_token`, `id_token`, `scope`, `token_type`, `expires_in` — `openid`가 있으니 `id_token`이 있어요([[14-04_OAuth2_핵심_개념|14-04]] F5).
> (b) 200 `{"sub":"taein","preferred_username":"taein","name":"엄태인"}` — `email` 스코프가 없어 이메일은 빠져요(5.2 U).
> (c) **실패** — `aud`가 `cafe-web`이라 `cafe-spa`의 `client_id`가 없어요. 서명은 맞아도 받는 쪽이 아니에요.

**문제 2. (버그 찾기)** 직접 만든 로그인 콜백이에요. 문제 세 가지는?

```java
Map<String, Object> tokens = exchange(code);                              // 토큰 교환 (PKCE 포함, OK)
String accessToken = (String) tokens.get("access_token");
Map<String, Object> claims = decodeWithoutVerify(accessToken);            // 서명 검증 없이 payload만
Member m = members.findByEmail((String) claims.get("email"))
                  .orElseGet(() -> members.join((String) claims.get("email")));
login(m);
```

> [!success]- 정답과 해설
> 1. **액세스 토큰으로 로그인** — ID 토큰을 써야 해요. 액세스 토큰은 형식도, `aud`도 보장되지 않아요.
> 2. **서명·`iss`·`aud`·`nonce` 검증 없음** — 아무 JWT나 만들어 넣으면 통과해요.
> 3. **이메일로 식별·자동 가입** — 이메일은 바뀌거나 미검증일 수 있어요. `(iss, sub)`로 식별하고, 이메일 연결은 `email_verified` 확인 후에만.

**문제 3. (설계 선택)** 각 요구에 맞는 것을 고르세요: ⓐ ID 토큰 ⓑ 액세스 토큰 ⓒ UserInfo ⓓ RP-initiated 로그아웃 ⓔ Back-channel 로그아웃
- (A) 로그인 직후 "환영합니다, ○○님"과 회원 연결
- (B) 프로필 사진을 나중에 최신으로 다시 가져오기
- (C) 주문 API 호출
- (D) 사내 포털에서 로그아웃하면 같은 SSO의 정산·근태 시스템도 함께 로그아웃

> [!success]- 정답과 해설
> (A) **ⓐ** — 검증한 ID 토큰의 `(iss, sub)`와 `name`. (B) **ⓒ** — 액세스 토큰으로 UserInfo를 다시 부르면 최신 클레임. (C) **ⓑ**. (D) **ⓓ + ⓔ** — 포털이 OP 세션을 끝내고(ⓓ), OP가 다른 시스템들에 `logout_token`을 보내요(ⓔ, OP가 지원해야 함).

---

## 12. 🎤 면접 질문

> [!question]- Q. OAuth 2.0과 OIDC의 차이는요?
> OAuth 2.0은 클라이언트가 사용자 대신 리소스에 접근하도록 액세스 토큰을 위임하는 인가 프로토콜이고, 클라이언트에게 사용자가 누구인지를 표준 방식으로 알려 주지 않습니다. OIDC는 그 위에 `openid` 스코프로 ID 토큰을 추가해, 클라이언트용으로 서명된 JWT에 사용자 식별자와 인증 시각, nonce를 담아 로그인을 표준화했습니다. UserInfo 엔드포인트, 디스커버리, 로그아웃 규격도 함께 정의합니다.
>
> ↳ **꼬리 질문**: nonce는 왜 필요한가요? → 인가 요청마다 만든 일회용 값이 ID 토큰에 그대로 돌아오는지 확인해, 예전에 가로챈 ID 토큰을 다시 넣는 재전송 공격을 막습니다. 스프링은 nonce의 해시를 요청에 보내고 ID 토큰과 비교합니다.

> [!question]- Q. ID 토큰과 액세스 토큰은 어떻게 다르게 쓰나요?
> ID 토큰은 `aud`가 클라이언트라 클라이언트가 검증해서 로그인 처리에만 씁니다. 액세스 토큰은 리소스 서버에 Bearer로 보내는 출입증이고 클라이언트는 그 내용을 해석하지 않습니다. ID 토큰을 API 인증에 쓰거나 액세스 토큰으로 로그인 처리를 하면 다른 클라이언트용 토큰을 받아들이는 토큰 대체 공격에 노출됩니다.

---

## ✅ 셀프 체크

- [ ] OIDC가 OAuth 2.0에 더한 것(openid · ID 토큰 · UserInfo · 디스커버리 · 로그아웃)을 말할 수 있다
- [ ] ID 토큰의 주요 클레임과 클라이언트 검증 항목(서명 · iss · aud/azp · exp · nonce)을 설명할 수 있다
- [ ] 액세스 토큰과 ID 토큰의 쓰임을 구분하고, 사용자 식별 키로 `(iss, sub)`를 쓰는 이유를 안다
- [ ] 디스커버리 문서로 클라이언트가 무엇을 알아내는지 말할 수 있다
- [ ] RP-initiated와 Back-channel 로그아웃의 차이와 스프링의 지원 범위를 안다

## 📚 참고 자료

- [OpenID Connect Core 1.0](https://openid.net/specs/openid-connect-core-1_0.html) · [Discovery 1.0](https://openid.net/specs/openid-connect-discovery-1_0.html) · [RP-Initiated Logout 1.0](https://openid.net/specs/openid-connect-rpinitiated-1_0.html) · [Back-Channel Logout 1.0](https://openid.net/specs/openid-connect-backchannel-1_0.html)
- [Spring Security Reference — OAuth 2.0 Login: OIDC Logout](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/logout.html) · [Authorization Server — OpenID Connect 1.0](https://docs.spring.io/spring-security/reference/servlet/oauth2/authorization-server/protocol-endpoints.html) — 7.1.1 태그로 확인 2026-11-11
- 소스 대조: `spring-security-oauth2-client` 7.1.1 — `OidcIdTokenValidator`, `OidcAuthorizationCodeAuthenticationProvider`, `DefaultOAuth2AuthorizationRequestResolver` / `spring-security-config` 7.1.1 — `OidcLogoutConfigurer`, `OidcBackChannelLogoutFilter`, `OidcBackChannelLogoutHandler`
- 실행 확인: 내장 인가 서버(OIDC 켬)에 실제 HTTP로 디스커버리·ID 토큰 발급과 JWK 검증·UserInfo·RP-initiated 로그아웃·`openid` 없는 요청(D·T·V·U·L·N) — Boot 4.1.1 · Security 7.1.1 · JDK 21. Back-channel 로그아웃은 스프링 인가 서버가 발신하지 않아 실행하지 않았어요.

---

⬅️ 이전: [[14-04_OAuth2_핵심_개념|14-04 OAuth 2.0 핵심 개념과 흐름]] · 🗺 [[14-00_시큐리티_토큰과_OAuth2_개요|파트 지도]] · ➡️ 다음: [[14-06_OAuth2_Login_소셜_로그인|14-06 OAuth2 Login]]
