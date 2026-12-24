---
id: "14-07"
title: "OAuth2 Client — 서버가 다른 API를 부를 때"
part: "14 Spring Security ③ 토큰 · OAuth2 · 최신 인증"
track: "시큐리티"
type: chapter
level: 심화
status: 완료
animation: 없음
star: false
verified: 2026-11-11
versions: "Spring Security 7.1 · Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/security]
---

# 14-07. OAuth2 Client — 서버가 다른 API를 부를 때

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 내 서버가 다른 API를 호출할 때 토큰은 어떻게 얻고 갱신할까?
>
> 이 장을 마치면,
> - `OAuth2AuthorizedClient` · `OAuth2AuthorizedClientManager` · `OAuth2AuthorizedClientProvider`의 **역할 분담**을 **설명할 수 있어요**
> - **Client Credentials**로 서버 간 호출을 구성하고, 토큰이 **언제 재사용되고 언제 새로 받는지** 말할 수 있어요
> - `RestClient`에 `OAuth2ClientHttpRequestInterceptor`를 붙이고, 7.0의 **HTTP 서비스 클라이언트 + `@ClientRegistrationId`로** 선언형 호출을 만들 수 있어요
> - 토큰 **저장소**(메모리·JDBC)와 **401 처리**(실패 핸들러)를 운영에 맞게 설정할 수 있어요
>
> ⏱ 40분 · 난이도 🔴 심화 · 선수 지식: [[14-04_OAuth2_핵심_개념|14-04 그랜트 타입]], [[14-06_OAuth2_Login_소셜_로그인|14-06 oauth2Login]], [[07-02_RestClient|07-02 RestClient]] · 📌 기준 Spring Security 7.1 · Boot 4.1 (확인 2026-11-11)

> **한 줄 요약**: 우리 서버가 토큰이 필요한 API를 부를 때, 토큰을 **어디서 받고(Provider) · 어디에 두고(Service/Repository) · 언제 다시 받을지(Manager)를** 스프링이 관리해요. 우리는 `RestClient`에 **인터셉터 하나**(또는 HTTP 인터페이스에 **`@ClientRegistrationId`** 하나)를 붙이고 "어느 등록으로"만 알려 주면, 요청마다 **유효한 토큰을 자동으로** 실어 보내요.

🗺 **지금 어디쯤?** `시큐리티` › `14 Spring Security ③` › **OAuth2 Client** — [[14-06_OAuth2_Login_소셜_로그인|14-06]]은 **사용자 로그인**이었어요. 이 장은 **우리 서버가 클라이언트가 되어** 다른 API를 부르는 쪽이에요. 다음 장 [[14-08_OAuth2_Resource_Server|14-08]]은 그 호출을 **받는** API 쪽이에요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **`OAuth2AuthorizedClient`** | "이 등록(`registrationId`) + 이 주체(principal)"에 대해 받은 **토큰 묶음**(액세스·갱신 토큰) |
| **`OAuth2AuthorizedClientProvider`** | 그랜트 타입별로 토큰을 **받아 오거나 갱신**하는 부품 (client_credentials, refresh_token, authorization_code, token-exchange, jwt-bearer) |
| **`OAuth2AuthorizedClientManager`** | "지금 쓸 토큰을 줘" 하면 **저장소 확인 → 필요하면 Provider로 새로 받기 → 저장**까지 하는 관리자 |
| **`OAuth2AuthorizedClientService` / `Repository`** | 토큰 **저장소**. 서비스는 애플리케이션 단위(메모리·JDBC), 리포지토리는 요청·세션 단위 |
| **`OAuth2ClientHttpRequestInterceptor`** | `RestClient` 요청에 `Authorization: Bearer`를 **자동으로** 붙이는 인터셉터 (6.4) |
| **`@ClientRegistrationId`** | HTTP 인터페이스(`@HttpExchange`)에 "이 등록의 토큰을 써"라고 표시 (7.0) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café** 주문 서버가 매일 밤 **본사 메뉴 API**에서 메뉴를 동기화해요. 본사 API는 Client Credentials 토큰을 요구해요.

1. **매번 토큰 발급** — 처음엔 호출마다 `/oauth2/token`을 먼저 불렀어요. 메뉴 300개를 동기화하면 토큰 요청도 300번. 인가 서버가 **속도 제한**을 걸었어요.
2. **직접 캐시하니 만료 처리 실수** — 토큰을 static 변수에 넣었더니, 만료 직전 토큰으로 보낸 요청이 본사에 도착할 땐 만료돼 **401**이 쏟아졌어요. 시계가 서로 몇 초씩 달랐거든요.
3. **401이 나도 같은 토큰을 계속** — 본사가 키를 교체해 토큰이 무효가 됐는데, 캐시된 토큰을 만료 시각까지 계속 보냈어요.
4. **여러 API · 여러 그랜트** — 결제사 API는 다른 클라이언트 ID, 사용자 대신 부르는 캘린더 API는 Authorization Code… 코드가 그랜트마다 따로 자랐어요.

스프링 OAuth2 Client는 이걸 **등록(Registration) → 관리자(Manager) → 공급자(Provider) → 저장소(Service)로** 정리하고, HTTP 클라이언트엔 인터셉터만 붙이게 해요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 카페가 본사 창고(다른 API)에서 재료를 받아 와야 해요. 창고는 **출입증**(액세스 토큰)을 요구해요.
>
> - **`ClientRegistration`** = 창고와 맺은 **출입 계약서**(우리 가게 코드, 비밀번호, 받을 수 있는 구역).
> - **`OAuth2AuthorizedClientProvider`** = **출입증 발급 창구에 가는 직원**. 계약 종류(그랜트)마다 가는 창구가 달라요.
> - **`OAuth2AuthorizedClientService`** = **출입증 보관함**.
> - **`OAuth2AuthorizedClientManager`** = 배달 기사에게 출입증을 건네주는 **매니저**. 보관함을 보고 "아직 유효하네" 하면 그걸 주고, "1분 안에 만료" 하면 창구 직원을 보내 **새로 받아** 보관함에 넣고 줘요.
> - **인터셉터** = 배달 차량에 붙은 **자동 출입증 거치대**. 기사는 신경 쓰지 않아도 출입증이 매번 붙어 있어요.
>
> **비유와 실제가 다른 점**: 진짜 매니저는 출입증이 거절당하면(401) 알아서 버리지 않아요. "거절되면 보관함에서 빼라"는 **실패 핸들러**를 우리가 정해 줘야 해요(5.3).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 부품 분담

```mermaid
flowchart LR
    RC["RestClient<br>+ OAuth2ClientHttpRequestInterceptor"] -->|"① authorize(registrationId, principal)"| M["OAuth2AuthorizedClientManager"]
    M -->|"② 있나?"| S[("OAuth2AuthorizedClientService<br>메모리 · JDBC")]
    M -->|"③ 없거나 만료 임박"| P["OAuth2AuthorizedClientProvider<br>client_credentials · refresh_token · …"]
    P -->|"④ POST /oauth2/token"| AS["인가 서버"]
    M -->|"⑤ 저장"| S
    RC -->|"⑥ Authorization: Bearer …"| API["다른 API (리소스 서버)"]
```

1. 인터셉터가 요청 속성의 `clientRegistrationId`와 현재 principal로 매니저에게 토큰을 달라고 해요.
2. 매니저가 저장소에서 `(registrationId, principal)`의 `OAuth2AuthorizedClient`를 찾아요.
3. 없거나 **만료가 임박**하면 Provider가 새로 받아요. "임박"의 기준은 Provider의 **`clockSkew`(기본 60초)예요**.
4. ⑤ 받은 토큰을 저장하고 ⑥ 요청 헤더에 붙여요.

### 4.2 매니저 두 종류

| | `DefaultOAuth2AuthorizedClientManager` | `AuthorizedClientServiceOAuth2AuthorizedClientManager` |
|---|---|---|
| 어디서 | **HTTP 요청 처리 중** (`HttpServletRequest` 필요) | **어디서든** — 배치, `@Scheduled`, 메시지 리스너 |
| 저장소 | `OAuth2AuthorizedClientRepository`(요청·세션 단위) | `OAuth2AuthorizedClientService`(애플리케이션 단위) |
| 잘 맞는 그랜트 | 사용자 대신 부르는 Authorization Code(+갱신) | **Client Credentials** |

사용자가 [[14-06_OAuth2_Login_소셜_로그인|oauth2Login]]으로 받은 토큰으로 사용자의 캘린더 API를 부른다면 앞의 것을, 사용자와 무관한 서버 간 호출이면 뒤의 것을 써요.

### 4.3 토큰이 재사용되는 조건 — `clockSkew`

`ClientCredentialsOAuth2AuthorizedClientProvider`는 `지금 > 만료 시각 − clockSkew(60초)`이면 **만료로 보고** 새 토큰을 받아요. 요청이 상대에게 도착하는 사이 만료되는 걸 막는 여유예요(2절의 2번 문제).

그 결과가 5.2의 R1·R2예요.

- 토큰 수명이 **5분**이면, 4분 동안 같은 토큰을 재사용해요(R1: 세 번 모두 같은 `jti`).
- 토큰 수명이 **30초**처럼 `clockSkew`보다 짧으면, 받은 순간부터 "만료 임박"이라 **호출마다 새 토큰**을 받아요(R2: 세 번 모두 다른 `jti`). 인가 서버 쪽 수명을 짧게 잡았거나, 우리가 `clockSkew`를 크게 잡았을 때 생기는 숨은 부하예요.

### 4.4 HTTP 클라이언트 연동

| 방식 | 설정 | 등록 지정 |
|---|---|---|
| **`RestClient` + 인터셉터** (6.4) | `builder.requestInterceptor(new OAuth2ClientHttpRequestInterceptor(manager))` | 요청마다 `.attributes(clientRegistrationId("menu-sync"))` |
| **HTTP 서비스 클라이언트** (7.0) | `OAuth2RestClientHttpServiceGroupConfigurer.from(manager)` 빈 | 인터페이스·메서드에 **`@ClientRegistrationId("menu-sync")`** |
| `WebClient` | `ServletOAuth2AuthorizedClientExchangeFilterFunction`(서블릿) / `ServerOAuth2AuthorizedClientExchangeFilterFunction`(리액티브), 7.0 `OAuth2WebClientHttpServiceGroupConfigurer` | `.attributes(clientRegistrationId(...))` / `@ClientRegistrationId` |

HTTP 서비스 클라이언트는 Spring Framework 7의 **HTTP 인터페이스 그룹**(`@ImportHttpServices`)이에요([[07-03_HTTP_인터페이스_클라이언트|07-03]]). 스프링 시큐리티 7.0은 여기에 `@ClientRegistrationId`를 붙이면 `ClientRegistrationIdProcessor`가 요청 속성에 등록 ID를 넣고, 그룹의 `RestClient`에 인터셉터를 달아 줘요. **`@ClientRegistrationId`가 없는 인터페이스는 영향이 없어서** 설정을 안심하고 넣어도 돼요.

### 4.5 다른 그랜트 Provider

| Provider | 쓰는 때 |
|---|---|
| `client_credentials` | 서버 간 (이 장의 주제) |
| `refresh_token` | 사용자 토큰 갱신 ([[14-06_OAuth2_Login_소셜_로그인\|oauth2Login]] 뒤 사용자 API 호출) |
| `authorization_code` | 사용자 동의가 필요한 첫 획득 — 필요하면 사용자를 인가 화면으로 보냄 (`oauth2Client()`) |
| `token-exchange` (6.3, RFC 8693) | 받은 사용자 토큰을 **다른 서비스용 토큰으로 교환** — MSA에서 사용자 신원을 유지하며 하위 서비스 호출 ([[14-11_보안_아키텍처_실전\|14-11]]) |
| `jwt-bearer` (5.5, RFC 7523) | JWT를 그랜트로 제출해 토큰 받기 |

`OAuth2AuthorizedClientProviderBuilder.builder().clientCredentials().refreshToken().build()`처럼 필요한 것만 조립해요. password는 7.0에서 제거됐어요([[13-13_시큐리티_6에서_7_마이그레이션|13-13]]).

---

## 5. 🟡 코드로 보기

> [!info] 실행 환경
> [[14-04_OAuth2_핵심_개념|14-04]]의 **내장 인가 서버**를 띄우고, 클라이언트 앱 안에 "외부 메뉴 API" 역할의 **리소스 서버 엔드포인트**(`/remote/menu`, `SCOPE_menu:sync` 필요)를 두어, 앱이 **실제 HTTP로** 자기 엔드포인트를 부르게 했어요. Boot 4의 `RestClient.Builder` 빈과 HTTP 서비스 클라이언트 속성은 `spring-boot-restclient` 모듈 몫이라, 이 실험에선 `RestClient.builder()`와 프레임워크의 `@ImportHttpServices`를 직접 썼어요.

### 5.1 설정

```properties
spring.security.oauth2.client.registration.menu-sync.client-id=cafe-batch
spring.security.oauth2.client.registration.menu-sync.client-secret=batch-secret
spring.security.oauth2.client.registration.menu-sync.authorization-grant-type=client_credentials
spring.security.oauth2.client.registration.menu-sync.scope=menu:sync
spring.security.oauth2.client.registration.menu-sync.provider=cafe-as
spring.security.oauth2.client.provider.cafe-as.issuer-uri=https://auth.springcafe.com
```

```java
@Bean
OAuth2AuthorizedClientManager authorizedClientManager(ClientRegistrationRepository repo,
                                                      OAuth2AuthorizedClientService service) {
    var manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(repo, service);        // ① 요청 밖에서도
    manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
        .clientCredentials()                                                                     // ② 필요한 그랜트만
        .build());
    return manager;
}

@Bean
RestClient menuClient(RestClient.Builder builder, OAuth2AuthorizedClientManager manager) {
    var interceptor = new OAuth2ClientHttpRequestInterceptor(manager);
    return builder.baseUrl("https://menu.springcafe.com").requestInterceptor(interceptor).build();
}

// 사용
menuClient.get().uri("/remote/menu").attributes(clientRegistrationId("menu-sync")).retrieve().body(String.class);   // ③
```

```java
// 7.0 HTTP 서비스 클라이언트
@HttpExchange
@ClientRegistrationId("menu-sync")                                                               // ④ 타입 수준 선언
interface MenuApi { @GetExchange("/remote/menu") String menu(); }

@Configuration
@ImportHttpServices(types = MenuApi.class)
class MenuApiConfig {
    @Bean OAuth2RestClientHttpServiceGroupConfigurer securityConfigurer(OAuth2AuthorizedClientManager manager) {
        return OAuth2RestClientHttpServiceGroupConfigurer.from(manager);                         // ⑤
    }
}
```

① 배치·스케줄러에서도 쓸 수 있는 서비스 기반 매니저. ② Client Credentials만 조립. ③ `clientRegistrationId(...)`(`RequestAttributeClientRegistrationIdResolver`의 static 메서드)로 등록을 지정해요. ④ 인터페이스에 한 번만 붙이면 모든 메서드에 적용. ⑤ 그룹의 `RestClient`에 인터셉터, 프록시 팩토리에 `ClientRegistrationIdProcessor`를 넣어 줘요.

### 5.2 실행해 보기

```
// 결과 (Boot 4.1.1 · Security 7.1.1 · Framework 7.0.9, 실제 HTTP)
R1 RestClient menu-sync ×3            = ["sub=cafe-batch jti=a896820b ttl=300s", "…jti=a896820b…", "…jti=a896820b…"]
R2 RestClient menu-short(TTL 30s) ×3  = ["sub=cafe-short jti=918ca82b ttl=30s", "…jti=a37e1a12…", "…jti=5101bd05…"]
R3 HTTP 인터페이스 @ClientRegistrationId ×2 = ["sub=cafe-batch jti=a896820b ttl=300s", "…jti=a896820b…"]
R4 clientRegistrationId 없이           = 401 UNAUTHORIZED  WWW-Authenticate: Bearer resource_metadata="http://127.0.0.1:41441/.well-known/oauth-protected-resource"
R5 저장된 authorized client(menu-sync, anonymousUser) = menu-sync scopes=[menu:sync] refresh=null  서비스 타입=InMemoryOAuth2AuthorizedClientService
```

- **R1**: 5분짜리 토큰을 세 번 모두 재사용(같은 `jti`). 인가 서버엔 토큰 요청이 한 번만 갔어요.
- **R2**: 수명 30초 < `clockSkew` 60초라 **매번 새 토큰**(4.3).
- **R3**: HTTP 인터페이스도 같은 매니저·저장소를 써서 R1의 토큰을 **그대로 재사용**했어요.
- **R4**: 등록 ID를 안 주면 인터셉터는 아무것도 붙이지 않아요. 토큰 없는 요청 → 401.
- **R5**: Client Credentials는 사용자가 없으니 principal이 **`anonymousUser`로** 저장됐어요(인터셉터의 기본 익명 주체). 갱신 토큰은 없어요([[14-04_OAuth2_핵심_개념|14-04]] C1).

### 5.3 ☕ Spring Café 운영 설정

```java
@Bean
RestClient menuClient(RestClient.Builder builder, OAuth2AuthorizedClientManager manager,
                      OAuth2AuthorizedClientService service) {
    var interceptor = new OAuth2ClientHttpRequestInterceptor(manager);
    interceptor.setAuthorizationFailureHandler(
        OAuth2ClientHttpRequestInterceptor.authorizationFailureHandler(service));     // ① 401·403이면 캐시 제거
    return builder.baseUrl(menuBaseUrl).requestInterceptor(interceptor).build();
}

@Bean
OAuth2AuthorizedClientService authorizedClientService(JdbcOperations jdbc, ClientRegistrationRepository repo) {
    return new JdbcOAuth2AuthorizedClientService(jdbc, repo);                         // ② 여러 인스턴스가 공유 (미실행)
}
```

① 인터셉터의 **기본 실패 핸들러는 아무것도 하지 않아요**. 상대가 `401 invalid_token`(키 교체 등)이나 `403 insufficient_scope`를 주면 캐시된 토큰을 지우도록 `RemoveAuthorizedClientOAuth2AuthorizationFailureHandler`를 걸어야, 다음 호출에서 새 토큰을 받아요(2절의 3번 문제).
② 기본 `InMemoryOAuth2AuthorizedClientService`는 인스턴스마다 따로라, 서버 10대면 토큰도 10개 받아요. 대개는 그걸로 충분하지만, 사용자 토큰(갱신 토큰 포함)을 재시작 후에도 써야 하면 JDBC 저장소를 써요. 스키마는 `classpath:org/springframework/security/oauth2/client/oauth2-client-schema.sql`이에요. 토큰을 DB에 두면 **암호화**도 고려해요.

> [!example] 🧪 직접 해보기
> 1. 5.1의 매니저에 `.clientCredentials(c -> c.clockSkew(Duration.ofSeconds(10)))`를 주고 R2를 다시 돌려 보세요. 30초 토큰도 재사용돼요.
> 2. R1 사이에 인가 서버의 키를 바꾸거나(재시작) 메뉴 API가 401을 돌려주게 해 보세요. 실패 핸들러가 없으면 같은 토큰을 계속 보내고, 있으면 다음 호출에서 새 토큰을 받아요.
> 3. `MenuApi`에 `@ClientRegistrationId`가 없는 메서드를 하나 더 두고, 그 메서드는 토큰 없이 나가는지 확인해 보세요(메서드 수준 선언).

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "토큰은 호출마다 새로 받는 게 안전하다"
> **왜 그렇게 생각하기 쉬울까?** 새 토큰이면 만료 걱정이 없으니까요.
> ✅ **사실**: 인가 서버에 불필요한 부하를 주고 속도 제한에 걸려요. 매니저가 `clockSkew`를 두고 **재사용**하는 게 표준이에요(R1). 오히려 토큰 수명이 `clockSkew`보다 짧아 의도치 않게 매번 받고 있지 않은지 확인해요(R2).

> [!failure] ❌ 오해 2: "`oauth2Login`을 켜면 다른 API 호출도 자동으로 된다"
> **왜 그렇게 생각하기 쉬울까?** 로그인할 때 액세스 토큰을 받았으니까요.
> ✅ **사실**: 로그인 때 받은 토큰은 `OAuth2AuthorizedClientRepository`에 저장될 뿐, 쓰려면 **`RestClient`에 인터셉터**를 달고 등록 ID를 지정해야 해요. 사용자 토큰이면 요청 문맥의 매니저(`DefaultOAuth2AuthorizedClientManager`)와 `refresh_token` Provider도 필요해요.

> [!failure] ❌ 오해 3: "401이 오면 스프링이 알아서 토큰을 버리고 다시 받는다"
> **왜 그렇게 생각하기 쉬울까?** 토큰 관리를 통째로 맡겼다고 생각하니까요.
> ✅ **사실**: `OAuth2ClientHttpRequestInterceptor`의 기본 실패 핸들러는 **빈 동작**이에요. `authorizationFailureHandler(service 또는 repository)`를 설정해야 401·403 때 캐시가 지워져요(5.3 ①). 재시도 자체는 하지 않으니, 필요하면 호출 쪽에서 한 번 재시도해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 배치에서 `DefaultOAuth2AuthorizedClientManager`
> **증상**: `@Scheduled` 동기화 작업에서 `IllegalArgumentException: servletRequest cannot be null`.
> **원인**: 기본 매니저는 **HTTP 요청 문맥**을 전제로 해요. 스케줄러 스레드엔 요청이 없어요.
> **해결**: 요청 밖에서는 `AuthorizedClientServiceOAuth2AuthorizedClientManager`(5.1 ①). 웹과 배치가 섞이면 매니저를 둘 두고 용도별로 주입해요.

> [!warning] ⚠️ 함정 2: 토큰 수명 < `clockSkew`
> **증상**: 인가 서버 로그에 토큰 발급이 API 호출 수만큼 찍혀요.
> **원인**: 상대 인가 서버가 30초짜리 토큰을 주는데, 우리 Provider는 60초 전부터 만료로 봐요(R2).
> **해결**: `clockSkew`를 토큰 수명보다 충분히 작게(예: 수명의 1/3) 조정하거나, 인가 서버와 수명을 협의해요.

> [!warning] ⚠️ 함정 3: 사용자 토큰과 서버 토큰을 섞음
> **증상**: 배치가 "마지막으로 로그인한 사용자"의 토큰으로 API를 불러 남의 데이터를 가져왔어요.
> **원인**: principal을 잘못 정해 사용자 토큰 저장소에서 꺼냈어요.
> **해결**: 서버 간 호출은 **Client Credentials 전용 등록**으로, principal은 서비스 자신(또는 익명)으로. 사용자 대신 부르는 호출은 **그 요청의 사용자** principal로만. 등록 ID를 용도별로 분리해요(`menu-sync` vs `calendar`).

**베스트 프랙티스**

- **매니저 + 인터셉터**(또는 `@ClientRegistrationId`)로, 토큰 코드를 직접 쓰지 않기.
- **용도에 맞는 매니저** — 요청 안: Default, 요청 밖: AuthorizedClientService.
- **실패 핸들러 설정** — 401·403 시 캐시 제거.
- **`clockSkew` < 토큰 수명**, 저장소는 필요할 때만 JDBC(+암호화).
- **HTTP 인터페이스엔 타입 수준 `@ClientRegistrationId`** — 선언 한 줄로 보호.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 인터셉터 (펼치기)
> - `OAuth2ClientHttpRequestInterceptor`(`@since 6.4`): `clientRegistrationIdResolver = RequestAttributeClientRegistrationIdResolver`(요청 속성), `principalResolver = SecurityContextHolderPrincipalResolver`(없으면 `AnonymousAuthenticationToken("anonymousUser")`), **`authorizationFailureHandler` 기본값 = 빈 람다**.
> - 응답이 `401`이면 `invalid_token`, `403`이면 `insufficient_scope`로 보고(`WWW-Authenticate`의 Bearer 오류도 해석) 실패 핸들러를 불러요. `authorizationFailureHandler(service|repository)`가 `RemoveAuthorizedClientOAuth2AuthorizationFailureHandler`를 만들어 줘요.
>
> 📁 `spring-security-oauth2-client/.../web/client/OAuth2ClientHttpRequestInterceptor.java`

> [!info]- 🔬 소스 코드로 확인 2 — 7.0 HTTP 서비스 클라이언트 (펼치기)
> - `@ClientRegistrationId`(`@since 7.0`, 메서드·타입): `ClientRegistrationIdProcessor`(`HttpRequestValues.Processor`)가 읽어 요청 속성에 등록 ID를 넣어요.
> - `OAuth2RestClientHttpServiceGroupConfigurer`(`@since 7.0`): `groups.forEachClient((g, client) -> client.requestInterceptor(interceptor))` + `groups.forEachProxyFactory((g, f) -> f.httpRequestValuesProcessor(processor))`. 리액티브는 `OAuth2WebClientHttpServiceGroupConfigurer`.
>
> 📁 `spring-security-oauth2-client/.../annotation/ClientRegistrationId.java`, `.../web/client/support/OAuth2RestClientHttpServiceGroupConfigurer.java`, `.../web/client/ClientRegistrationIdProcessor.java`

> [!info]- 🔬 소스 코드로 확인 3 — Provider와 저장소 (펼치기)
> - `ClientCredentialsOAuth2AuthorizedClientProvider`: `clockSkew = Duration.ofSeconds(60)`, `hasTokenExpired` = `now > expiresAt − clockSkew`.
> - Provider 목록: `AuthorizationCode`, `ClientCredentials`, `RefreshToken`, `JwtBearer`(`@since 5.5`), `TokenExchange`(`@since 6.3`) — 각각 리액티브 짝이 있어요. password Provider는 7.1.1에 없어요.
> - `JdbcOAuth2AuthorizedClientService`(`@since 5.3`), 스키마 `org/springframework/security/oauth2/client/oauth2-client-schema.sql`.
>
> 📁 `spring-security-oauth2-client/.../ClientCredentialsOAuth2AuthorizedClientProvider.java`, `JdbcOAuth2AuthorizedClientService.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Spring Security OAuth 2.x (별도, 종료) | `OAuth2RestTemplate` | |
> | **5.1~5.2** | `OAuth2AuthorizedClientManager`·Provider 구조, `WebClient` 필터 함수 | 그랜트별 조립 |
> | 5.3 · 5.5 | JDBC 저장소, JWT Bearer | |
> | 6.3 | Token Exchange (RFC 8693) | MSA 신원 전달 |
> | **6.4** | `OAuth2ClientHttpRequestInterceptor` (`RestClient`) | `RestTemplate`/`WebClient` 대신 `RestClient` |
> | **7.0 (2025-11)** | HTTP 서비스 클라이언트 + `@ClientRegistrationId`, password grant 제거 | 선언형 호출 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **Registration**(계약) → **Manager**(줄지·새로 받을지) → **Provider**(그랜트별 발급) → **Service/Repository**(보관).
> - 요청 안: `DefaultOAuth2AuthorizedClientManager`, 요청 밖(배치): `AuthorizedClientServiceOAuth2AuthorizedClientManager`.
> - 재사용 규칙: `만료 − clockSkew(60초)`까지. 수명 < 60초면 매번 새로.
> - 연동: `RestClient` + `OAuth2ClientHttpRequestInterceptor`(+ `clientRegistrationId(...)`), 7.0 HTTP 인터페이스 + `@ClientRegistrationId`.
> - **실패 핸들러는 직접 설정** — 기본은 아무것도 안 함.
> - 🔑 **한 문장 암기**: "**출입증은 매니저가 — 보관함에 있으면 재사용, 1분 안에 만료면 새로, 거절되면 버리라고는 우리가 말해 준다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[14-04_OAuth2_핵심_개념|14-04 그랜트]], [[14-06_OAuth2_Login_소셜_로그인|14-06 oauth2Login]], [[07-02_RestClient|07-02 RestClient]]
- 이 장을 기반으로 하는 개념: [[14-08_OAuth2_Resource_Server|14-08 리소스 서버]], [[14-11_보안_아키텍처_실전|14-11 MSA 토큰 전달]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.1 구성에서 인가 서버 토큰 수명이 **2분**, Provider `clockSkew`가 기본(60초)이에요. 0초·30초·70초·140초에 한 번씩 API를 부르면 토큰을 몇 번 받을까요?

> [!success]- 정답과 해설
> **3번**. 0초에 받은 토큰(만료 120초)은 `120 − 60 = 60초`까지만 재사용돼요. 0초(발급) → 30초(재사용) → 70초(60초 지남 → 새로 받음, 만료 190초 → 130초까지 재사용) → 140초(130초 지남 → 새로 받음). 결국 "수명 − 60초"마다 새로 받아요.

**문제 2. (버그 찾기)** 야간 배치 코드예요. 문제 세 가지는?

```java
@Scheduled(cron = "0 0 3 * * *")
void sync() {
    var manager = new DefaultOAuth2AuthorizedClientManager(repo, authorizedClientRepository);
    for (Menu m : menus) {
        String token = tokenClient.fetchToken();                          // 매번 직접 발급
        rest.post().uri("/remote/menu").header("Authorization", "Bearer " + token).body(m).retrieve();
    }
}
```

> [!success]- 정답과 해설
> 1. **요청 밖에서 `DefaultOAuth2AuthorizedClientManager`** — 스케줄러에는 HTTP 요청이 없어 쓸 수 없어요(함정 1). 게다가 만들어 놓고 쓰지도 않아요.
> 2. **메뉴마다 토큰 직접 발급** — 인가 서버 부하·속도 제한(오해 1). 매니저가 재사용하게 해요.
> 3. **401 처리 없음** — 키 교체 시 계속 실패해요. 인터셉터 + `authorizationFailureHandler`로 바꾸면 헤더 코드도 사라져요.

**문제 3. (설계 선택)** 각 호출에 맞는 그랜트·매니저는?
- (A) 매일 새벽 POS로 메뉴 푸시
- (B) 로그인한 사용자의 구글 캘린더에 예약 추가 (웹 요청 처리 중)
- (C) 주문 서비스가 사용자의 요청을 받아 결제 서비스를 부르는데, 결제 서비스도 "누구의 결제인지" 알아야 함

> [!success]- 정답과 해설
> (A) **Client Credentials + `AuthorizedClientServiceOAuth2AuthorizedClientManager`**.
> (B) **Authorization Code(oauth2Login으로 이미 받음) + Refresh Token + `DefaultOAuth2AuthorizedClientManager`**, principal은 현재 사용자.
> (C) **Token Exchange**(RFC 8693) — 사용자 토큰을 결제 서비스용 토큰으로 교환해 신원을 유지해요. 단순히 받은 토큰을 그대로 넘기는(전달) 방법도 있지만 `aud`가 맞지 않을 수 있어요([[14-11_보안_아키텍처_실전|14-11]]).

---

## 12. 🎤 면접 질문

> [!question]- Q. 스프링에서 서버 간 호출에 OAuth2 토큰을 어떻게 붙이나요?
> Client Credentials 그랜트로 `ClientRegistration`을 등록하고, `AuthorizedClientServiceOAuth2AuthorizedClientManager`에 `client_credentials` Provider를 조립합니다. `RestClient`에는 `OAuth2ClientHttpRequestInterceptor`를 달고 요청마다 `clientRegistrationId`를 지정하거나, 7.0이면 HTTP 인터페이스에 `@ClientRegistrationId`를 붙이고 `OAuth2RestClientHttpServiceGroupConfigurer`를 등록합니다. 매니저가 저장소의 토큰을 만료 60초 전까지 재사용하고, 그 뒤엔 새로 받습니다.
>
> ↳ **꼬리 질문**: 상대 API가 401을 주면요? → 인터셉터의 기본 실패 핸들러는 아무것도 하지 않으므로 `authorizationFailureHandler(service)`로 캐시된 토큰을 지우게 설정하고, 필요하면 호출을 한 번 재시도합니다.

> [!question]- Q. `DefaultOAuth2AuthorizedClientManager`와 `AuthorizedClientServiceOAuth2AuthorizedClientManager`의 차이는요?
> 앞의 것은 HTTP 요청 문맥에서 동작하고 요청·세션 단위 저장소를 써서, 로그인한 사용자 대신 API를 부를 때 맞습니다. 뒤의 것은 요청 없이도 동작하고 애플리케이션 단위 `OAuth2AuthorizedClientService`를 써서, 배치나 스케줄러의 Client Credentials 호출에 맞습니다.

---

## ✅ 셀프 체크

- [ ] AuthorizedClient · Manager · Provider · Service의 역할을 설명할 수 있다
- [ ] Client Credentials 호출을 구성하고 토큰 재사용 조건(`clockSkew`)을 말할 수 있다
- [ ] `RestClient` 인터셉터와 7.0 `@ClientRegistrationId` HTTP 인터페이스를 설정할 수 있다
- [ ] 요청 안/밖에 맞는 매니저를 고를 수 있다
- [ ] 401 실패 핸들러와 저장소(메모리·JDBC)를 운영에 맞게 설정할 수 있다

## 📚 참고 자료

- [Spring Security Reference — OAuth 2.0 Client: Core](https://docs.spring.io/spring-security/reference/servlet/oauth2/client/core.html) · [Authorization Grant Support](https://docs.spring.io/spring-security/reference/servlet/oauth2/client/authorization-grants.html) · [Authorized Client Features (RestClient)](https://docs.spring.io/spring-security/reference/servlet/oauth2/client/authorized-clients.html) · [HTTP Service Clients Integration](https://docs.spring.io/spring-security/reference/features/integrations/rest/http-service-client.html) — 7.1.1 태그로 확인 2026-11-11
- [Spring Framework Reference — HTTP Service Clients](https://docs.spring.io/spring-framework/reference/integration/rest-clients.html#rest-http-service-client)
- [RFC 6749 §4.4 Client Credentials](https://www.rfc-editor.org/rfc/rfc6749#section-4.4) · [RFC 8693 Token Exchange](https://www.rfc-editor.org/rfc/rfc8693) · [RFC 7523 JWT Bearer](https://www.rfc-editor.org/rfc/rfc7523)
- 소스 대조: `spring-security-oauth2-client` 7.1.1 — `OAuth2ClientHttpRequestInterceptor`, `ClientRegistrationId`, `OAuth2RestClientHttpServiceGroupConfigurer`, `ClientCredentialsOAuth2AuthorizedClientProvider`, `JdbcOAuth2AuthorizedClientService`
- 실행 확인: 내장 인가 서버 + 클라이언트 앱(자기 리소스 서버 엔드포인트 호출)으로 토큰 재사용(R1), 짧은 수명 재발급(R2), `@ClientRegistrationId` HTTP 인터페이스(R3), 등록 ID 없음(R4), 저장 내용(R5) — Boot 4.1.1 · Security 7.1.1 · Framework 7.0.9 · JDK 21. JDBC 저장소와 실패 핸들러 설정(5.3)은 실행하지 않았어요.

---

⬅️ 이전: [[14-06_OAuth2_Login_소셜_로그인|14-06 OAuth2 Login]] · 🗺 [[14-00_시큐리티_토큰과_OAuth2_개요|파트 지도]] · ➡️ 다음: [[14-08_OAuth2_Resource_Server|14-08 OAuth2 Resource Server]]
