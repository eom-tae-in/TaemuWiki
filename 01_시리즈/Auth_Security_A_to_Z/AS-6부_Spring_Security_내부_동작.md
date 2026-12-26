---
tags: [java, spring, security]
---
# 6부. Spring Security 내부 동작 ^part-6

이전: [[AS-5부_세션과_브라우저_보안|5부]] · [[AS_학습_로드맵|학습 로드맵]] · 다음: [[AS-7부_사용자_지역_자원별_인가_모델|7부]]

> [!abstract] 6부에서 할 수 있게 되는 일
> 요청 하나가 서버에 들어와 답이 되어 나갈 때까지를 **지나는 차례대로** 따라가요. 401이나 403이 나왔을 때 "어디서 막혔는지"를 짐작하지 않고 찾을 수 있게 돼요.

![[as-p6_한_요청의_길.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[AS-6부_Spring_Security_내부_동작#^as-20\|20장]] | 요청은 왜 컨트롤러에 도착하지 않았을까? | 어느 보안 문이 골라졌는지 찾아요 |
| [[AS-6부_Spring_Security_내부_동작#^as-21\|21장]] | 인증 객체는 어떻게 만들어지고 사라질까? | 로그인 요청의 안쪽을 차례로 그려요 |
| [[AS-6부_Spring_Security_내부_동작#^as-22\|22장]] | URL 검사와 메서드 검사를 모두 두면 충분할까? | 검사가 빠지는 길을 찾아 막아요 |
| [[AS-6부_Spring_Security_내부_동작#^as-23\|23장]] | 거절 응답은 누가 만들까? | 401, 403, 500을 뜻대로 내보내요 |

> [!note] 이번 부의 실험
> 모든 필터 앞에 "지나갔어요"라고 적는 관찰용 껍데기를 씌웠어요(`kit.Trace`). 필터의 동작은 바꾸지 않아요. 필터의 이름과 차례는 Spring Security 7.1.3에서 본 것이고, 판이 바뀌면 달라질 수 있어요.

---

## 20장. 요청은 왜 컨트롤러에 도착하지 않았을까? ^as-20

**먼저 알면 좋은 것**: [[AS-1부_한_번의_요청으로_이해하는_인증과_인가#^as-02|02장]]의 401과 403, [[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-08|08장]]의 요청 읽는 법 · 이전 [[AS-5부_세션과_브라우저_보안#^as-19|19장]] · 다음 [[AS-6부_Spring_Security_내부_동작#^as-21|21장]]

### 먼저 답부터

**컨트롤러보다 앞에 보안 문이 서 있어요. 문이 여러 개면 주소를 보고 위에서부터 처음 맞는 문 하나만 골라요. 거기서 막히면 컨트롤러는 불리지 않아요.**

![[as-20-1_문_셋.svg]]

- 문은 **하나만** 지나요. 첫 문을 지난 뒤 다음 문으로 가지 않아요.
- 그래서 **좁은 주소의 문을 먼저**, 나머지를 받는 문을 맨 뒤에 둬요.
- 어느 문에도 안 맞으면 **아무 확인 없이** 지나가요. 나머지를 받는 문이 꼭 필요한 까닭이에요.

### 먼저 예상해 보세요

> `/api/**`는 누구나, `/api/admin/**`는 관리자만 쓰게 문을 두 개 만들었어요. 코드에는 `/api/**` 문이 위에 있어요. 로그인하지 않고 `/api/admin/members`를 부르면 무엇이 나올까요?

**업무에 물어볼 것**: 이 서버의 주소는 몇 갈래인가요? 갈래마다 누가, 무엇을 들고 오나요(세션, 토큰, 아무것도)? 새 주소를 더하는 사람은 문이 있다는 것을 알까요?

**이번 장에서 바뀌는 것**: 컨트롤러는 한 줄도 안 바꿔요. **문의 주소와 순서**만 바꿔요.

### 문까지 가는 길에 껍데기가 셋 있어요

```mermaid
flowchart TD
    A[요청] --> B[톰캣의 필터 줄]
    B --> C["DelegatingFilterProxy<br/>스프링 쪽으로 넘겨줌"]
    C --> D["FilterChainProxy<br/>방화벽 확인, 문 고르기"]
    D -->|/oauth2/...| E[문 1: 인가 서버]
    D -->|/api/...| F[문 2: 대여 API]
    D -->|나머지 모두| G[문 3: 포털]
    E --> H[DispatcherServlet]
    F --> H
    G --> H
    H --> I[컨트롤러]
```

| 이름 | 하는 일 | 왜 따로 있나 |
|---|---|---|
| `DelegatingFilterProxy` | 톰캣이 부르면 스프링의 필터를 찾아 넘겨요 | 톰캣은 스프링이 만든 객체를 모르니까요 |
| `FilterChainProxy` | 이상한 주소를 거르고, 문을 고르고, 끝나면 뒷정리해요 | 문이 여럿이어도 입구는 하나여야 하니까요 |
| `SecurityFilterChain` | 주소 조건과 필터 목록이에요. 우리가 만드는 **문**이에요 | 주소 갈래마다 필요한 필터가 달라요 |

이 책의 서버에는 문이 셋이고, 필터는 문마다 25개, 13개, 15개예요. 문을 고르는 규칙은 아주 짧아요.

```java src=WhichChain#pick
/** 위에서부터 물어보고, 처음 "내 것"이라고 한 문 하나만 써요. */
static int pick(FilterChainProxy proxy, String method, String path) {
    List<SecurityFilterChain> doors = proxy.getFilterChains();
    for (int i = 0; i < doors.size(); i++)
        if (doors.get(i).matches(new MockHttpServletRequest(method, path)))
            return i + 1;
    return 0;                                   // 아무 문도 안 지나요
}
```

위의 코드는 규칙을 보여 주려고 다시 쓴 것이에요. 진짜 요청을 보내 견줘 보면 여섯 번 모두 같은 문이었어요.

```text out=java/WhichChain part=1
문 3개, 필터 수 [25, 13, 15]
요청                                 고른 문   답    마지막으로 간 필터
/oauth2/jwks                         인가 서버 200   NimbusJwkSetEndpointFilter
/api/tenants/A/rentals/R1            대여 API  401   AuthorizationFilter
/portal                              포털      302   AuthorizationFilter
/typo                                포털      302   AuthorizationFilter
/api/tenants/A/rentals/R1 + 토큰     대여 API  200   컨트롤러 쪽으로
/api/typo + 토큰                     대여 API  403   AuthorizationFilter
```

`/api/typo`는 없는 주소인데 404가 아니라 403이에요. `/typo`는 로그인하러 가라고 해요. 문이 "적지 않은 주소는 모두 막음"으로 끝나서, 그런 주소가 있는지 **찾아보기 전에** 답이 나갔어요.

**정확히 말하면** 필터는 서블릿 표준의 것이고, `SecurityFilterChain`은 스프링 시큐리티가 그 안에 따로 만든 줄이에요. 톰캣이 아는 필터는 하나뿐이에요. 고르기는 목록의 차례대로 `matches(request)`를 물어 처음 `true`인 것에서 멈춰요.

### 문을 고르는 말과 문 안의 말이 달라요

| 적는 곳 | 뜻 | 안 맞으면 |
|---|---|---|
| `securityMatcher("/api/**")` | 이 문이 **맡는** 주소 | 다음 문에 물어봐요 |
| `requestMatchers("/api/…").hasAuthority(…)` | 이 문 **안에서** 필요한 권한 | 다음 줄을 봐요. 끝까지 없으면 거절 |

```java src=ApiDoor#chain
@Bean @Order(2)
public SecurityFilterChain api(HttpSecurity http) throws Exception {
    return http.securityMatcher("/api/**")
            .cors(c -> c.configurationSource(origins()))
            .sessionManagement(s -> s
                    .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(c -> c.disable())
            .csrf(c -> c.disable())      // 쿠키를 자격으로 받지 않아서 꺼요
            .authorizeHttpRequests(a -> a
                    .requestMatchers(HttpMethod.GET, "/api/tenants/*/rentals/*")
                        .hasAuthority("SCOPE_rental.read")
                    .requestMatchers(HttpMethod.POST,
                            "/api/tenants/*/rentals/*/return-requests")
                        .hasAuthority("SCOPE_rental.return")
                    .anyRequest().denyAll())
            .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults()))
            .build();
}
```

위 코드의 첫 줄이 문의 주소, `requestMatchers`가 문 안의 규칙이에요. 규칙도 **위에서부터 처음 맞는 줄 하나**만 써요.

> [!note]- 더 깊이: 문 안에서 줄을 빼먹으면
> `anyRequest()`를 빼먹으면 안 적은 주소는 **거절**이에요. 소스의 `RequestMatcherDelegatingAuthorizationManager`는 맞는 줄이 없으면 "Denying request"를 남기고 거절해요. 반대로 **어느 문에도 안 맞은** 주소는 필터 없이 지나가요. 둘은 정반대라서 자주 헷갈려요.

### 막힌 곳을 찾는 차례

| 볼 것 | 어떻게 | 알게 되는 것 |
|---|---|---|
| 문의 목록 | `logging.level.org.springframework.security=DEBUG`로 켜면 시작할 때 문마다 필터 목록이 나와요 | 문이 몇 개이고 무엇이 들어 있나 |
| 이 요청의 문 | 같은 설정에서 요청마다 `Securing GET /api/…` | 보안 문에 닿았나 |
| 마지막 필터 | `TRACE`로 올리면 지나는 필터를 하나씩 적어요 | 어디서 멈췄나 |

`Securing`만 있고 `Secured`가 없으면 문 안에서 막힌 거예요. `No security for`가 보이면 **어느 문에도 안 걸린** 주소예요. 둘 다 `FilterChainProxy`가 남기는 말이에요. `TRACE`에는 요청의 자세한 내용이 많으니 운영에서는 잠깐만 켜고 꺼요.

### 일부러 깨 봐요: 넓은 문을 앞에 세워요

```java src=WhichChain#hidden
/** /api/** 문이 먼저 서 있으면, 뒤의 관리자 문은 불릴 일이 없어요. */
@Boot @RestController static class Hidden {
    @Bean @Order(1) SecurityFilterChain api(HttpSecurity http)
            throws Exception {
        return http.securityMatcher("/api/**")
                .authorizeHttpRequests(a -> a.anyRequest().permitAll())
                .build();
    }
    @Bean @Order(2) SecurityFilterChain admin(HttpSecurity http)
            throws Exception {
        return http.securityMatcher("/api/admin/**")
                .authorizeHttpRequests(a -> a.anyRequest().hasRole("ADMIN"))
                .build();
    }
    @GetMapping("/api/admin/members") String members() { return "회원 목록"; }
```

![[as-20-2_가려진_문.svg]]

```text out=java/WhichChain part=2
문의 순서                     로그인 안 하고 관리자 목록    어느 문에도 없는 주소
넓은 문이 먼저                200 회원 목록                 200 ok
좁은 문이 먼저 + 나머지 닫음  403                           403
모든 요청을 받는 문이 먼저면: 서버가 안 켜짐(UnreachableFilterChainException)
```

**원인**: `/api/admin/members`도 `/api/**`에 맞아요. 첫 문이 데려가서 "누구나"로 통과시켰고, 관리자 문은 불린 적이 없어요. 서버는 **아무 경고 없이** 켜졌어요.

**고친 뒤**: 좁은 문을 먼저 세우고, 맨 뒤에 나머지를 모두 닫는 문을 뒀어요. 관리자 목록도, 안 적은 `/other/health`도 403이에요.

**그래도 남는 위험**: 스프링 시큐리티 7.1.3이 켤 때 막아 주는 것은 두 가지예요. **모든 요청을 받는 문**이 뒤의 문을 가릴 때와 **똑같은 주소 조건**의 문이 둘일 때예요. "넓은 주소가 좁은 주소를 가림"은 못 알아채요. 로그인 없이 관리자 주소를 부르는 시험을 하나 두세요.

### 무엇을 고를까요

| 방법 | 맞는 때 | 조심할 것 |
|---|---|---|
| 문 하나에 규칙 여러 줄 | 모두 같은 방법으로 들어와요 | 세션과 토큰이 섞이면 CSRF 판단이 어려워져요([[AS-5부_세션과_브라우저_보안#^as-17\|17장]]) |
| 갈래마다 문 하나 | 화면은 세션, API는 토큰이에요 | 순서와 나머지 문을 챙겨야 해요 |
| 서버를 나눔 | 다루는 팀과 배포가 달라요 | 겹치는 설정을 맞춰야 해요([[AS-14부_MSA_게이트웨이_장치_신뢰#^as-52\|52장]]) |

> [!example] 실무에서 만나면
> "새 API를 만들었는데 403이에요. 컨트롤러에 중단점을 걸어도 안 멈춰요." 컨트롤러 잘못이 아니에요. 새 주소가 문의 규칙에 없어서예요. `denyAll()`로 끝낸 문이 **할 일을 한 것**이니, `permitAll()`로 바꾸지 말고 필요한 권한과 함께 한 줄을 더하세요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | 필터의 차례와 넘기기는 서블릿 표준. 문을 나누는 방법을 정한 표준은 없어요. OWASP는 "기본은 거절"을 권해요 |
| **프레임워크 기본값** | `securityMatcher`를 안 적으면 모든 요청을 받아요. 처음 맞는 문 하나만 써요. 문서는 조건 없는 문을 하나 두라고 권해요(recommended) |
| **이 책의 선택** | 인가 서버, API, 포털의 문 셋. API와 포털은 `denyAll()`로 끝내요 |
| **여러분이 정할 것** | 주소를 몇 갈래로 나눌지, 나머지를 닫을지 로그인을 시킬지 |

### 한 장으로 정리하면

| 질문 | 보안 필터 체인 |
|---|---|
| **나온 배경** | 컨트롤러마다 확인 코드를 넣으면 한 곳쯤은 꼭 빠져요 |
| **푸는 문제** | 모든 요청이 컨트롤러보다 먼저 같은 확인을 지나게 해요 |
| **움직이는 방법** | 주소로 문 하나를 고르고, 그 문의 필터를 차례로 지나요 |
| **장점** | 업무 코드가 보안 확인을 몰라도 돼요. 갈래마다 다른 방법을 쓸 수 있어요 |
| **단점과 한계** | 순서가 틀려도 조용히 켜져요. 주소만 알고 자료의 주인은 몰라요([[AS-6부_Spring_Security_내부_동작#^as-22\|22장]]) |
| **맞는 때** | 서블릿으로 HTTP 요청을 받는 서버 |
| **맞지 않는 때** | 예약 작업이나 메시지 처리처럼 HTTP가 아닌 일. 필터를 안 지나요 |
| **대안과 맞바꿈** | 게이트웨이에서 막으면 서버마다 안 써도 되지만, 안쪽에서 바로 부르는 길이 열려요([[AS-14부_MSA_게이트웨이_장치_신뢰#^as-52\|52장]]) |

### 스스로 확인하기

**핵심 세 문장**

1. 요청은 문 하나만 지나고, 위에서부터 처음 맞는 문이에요.
2. 넓은 문이 앞에 서면 뒤의 좁은 문은 없는 것과 같아요.
3. 어느 문에도 안 걸린 주소는 열려 있어요. 나머지를 받는 문을 꼭 둬요.

**직접 풀어 보기**: `/api/**`(토큰), `/api/public/**`(누구나), 화면(세션)의 문 셋을 세울 순서와 주소 조건을 적어 보세요. 다른 업무로는 [[AS_연습문제#^ex-20|연습문제 20]], 답은 [[AS_연습문제_해설#^sol-20|해설 20]].

**면접 질문**: "스프링 시큐리티에서 요청이 컨트롤러에 닿기까지의 과정을 설명해 주세요." 꼬리 질문까지 [[AS_면접_질문#^iv-20|면접 질문 20]]에 있어요.

**이 장의 실습**: [[AS_실습_과제와_기록#^c05|C05]] 세 문의 선택 경로 그리기, [[AS_실습_과제와_기록#^d02|D02]] 브라우저 세션으로 API 부르기

**다음 장으로**: 문을 골랐으니 안으로 들어가 봐요. 필터들은 이 요청이 **u1의 것**이라는 사실을 어디에 적어 둘까요?

### 출처

- [Spring Security 구조](https://docs.spring.io/spring-security/reference/servlet/architecture.html), [여러 개의 HttpSecurity](https://docs.spring.io/spring-security/reference/servlet/configuration/java.html)
- [OWASP 인가](https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html)
- Spring Security 7.1.3 소스: `FilterChainProxy`, `WebSecurityFilterChainValidator`, `RequestMatcherDelegatingAuthorizationManager`
- 실행한 것: `ch20.WhichChain`, 과제 `cards.Portal`. **증거의 수준**: 소스에서 확인하고 로컬 서버에서 실행. 확인한 날 2026-12-25

---

## 21장. 인증 객체는 어떻게 만들어지고 사라질까? ^as-21

**먼저 알면 좋은 것**: [[AS-6부_Spring_Security_내부_동작#^as-20|20장]]의 문 고르기, [[AS-4부_비밀번호_다중_인증_계정_복구#^as-12|12장]]의 비밀번호 견주기, [[AS-5부_세션과_브라우저_보안#^as-16|16장]]의 세션 · 이전 [[AS-6부_Spring_Security_내부_동작#^as-20|20장]] · 다음 [[AS-6부_Spring_Security_내부_동작#^as-22|22장]]

### 먼저 답부터

**필터가 "누구인지" 적은 표를 상자에 담아 지금 스레드에 붙여 두고, 요청이 끝나면 떼어 내요. 표는 로그인할 때 한 번 만들고, 다음 요청부터는 세션에서 꺼내거나 토큰에서 다시 만들어요.**

![[as-21-1_요청마다_지나는_필터.svg]]

- **표**(`Authentication`)에는 이름, 권한, 확인됐는지가 적혀 있어요.
- **상자**(`SecurityContext`)는 표를 담고, **지금 스레드**에 붙어 있어요.
- 다른 스레드에 일을 맡기면 상자는 **따라가지 않아요**.

### 먼저 예상해 보세요

> u1이 로그인한 뒤 `/me`를 열었어요. 이때 서버는 u1의 비밀번호를 다시 견줄까요? 회원 표를 다시 찾아볼까요?

**업무에 물어볼 것**: 로그인한 뒤 권한이 바뀌면 언제부터 달라져야 하나요? 요청이 끝난 뒤에도 계속되는 일이 있나요? 그 일은 누구 이름으로 남아야 하나요?

**이번 장에서 바뀌는 것**: 로그인 방법은 그대로예요. 안에서 **누가 누구를 부르는지**를 적어 봐요.

### 필터를 차례로 읽어요

문 하나에 필터가 15개쯤 있지만 묶어 보면 다섯 가지 일이에요. 차례에는 까닭이 있어요.

| 차례 | 필터 | 하는 일 | 여기 있는 까닭 |
|---|---|---|---|
| 준비 | `SecurityContextHolderFilter` | 상자를 꺼낼 **준비**, 끝나면 비움 | 뒤의 모두가 상자를 써요 |
| 준비 | `HeaderWriterFilter` | 보안 머리글을 붙임 | 앞에서 거절해도 붙어야 해요 |
| 보호 | `CorsFilter` | 남의 출처가 읽어도 되는지([[AS-5부_세션과_브라우저_보안#^as-18\|18장]]) | 미리 묻는 요청에는 자격이 없어요 |
| 보호 | `CsrfFilter` | 우리 페이지가 보냈는지([[AS-5부_세션과_브라우저_보안#^as-17\|17장]]) | 로그인과 로그아웃도 지켜야 해요 |
| 끝내기 | `LogoutFilter` | 로그아웃 주소면 여기서 끝냄 | 로그인 확인보다 앞이에요 |
| 누구 | `UsernamePasswordAuthenticationFilter` | 로그인 주소면 비밀번호를 확인 | 세션을 쓰는 문에만 있어요 |
| 누구 | `BearerTokenAuthenticationFilter` | 머리글의 토큰을 확인 | 토큰을 쓰는 문에만 있어요 |
| 누구 | `RequestCacheAwareFilter` | 로그인 전에 가려던 주소를 되살림 | 로그인한 뒤에야 쓸모 있어요 |
| 누구 | `AnonymousAuthenticationFilter` | 아직 아무도 없으면 "익명" 표를 넣음 | 뒤에서 빈 상자를 따로 안 다뤄도 돼요 |
| 검사 | `ExceptionTranslationFilter` | 뒤에서 난 거절을 답으로 바꿈([[AS-6부_Spring_Security_내부_동작#^as-23\|23장]]) | 검사보다 **앞**에 있어야 잡아요 |
| 검사 | `AuthorizationFilter` | 해도 되는지 물어봄 | 누구인지 정해진 다음이에요 |

실제로 네 요청을 보내 적은 것이에요.

```text out=java/Walkthrough part=1
필터(위에서 아래로)                   POST 로그인  화면 열기  API+토큰  API 맨손
SecurityContextHolderFilter           지남         지남       지남      지남
HeaderWriterFilter                    지남         지남       지남      지남
CorsFilter                            -            -          지남      지남
CsrfFilter                            지남         지남       -         -
LogoutFilter                          지남         지남       지남      지남
UsernamePasswordAuthenticationFilter  여기까지     지남       -         -
BearerTokenAuthenticationFilter       -            -          지남      지남
RequestCacheAwareFilter               -            지남       -         -
AnonymousAuthenticationFilter         -            지남       지남      지남
SessionManagementFilter               -            -          지남      지남
ExceptionTranslationFilter            -            지남       지남      지남
AuthorizationFilter                   -            지남       지남      여기까지
컨트롤러 쪽으로                       -            여기까지   여기까지  -
```

로그인 요청은 비밀번호 필터에서 **답까지 나가고 끝나요**. 그래서 `/login`을 받는 컨트롤러가 없어도 돼요. 토큰이 없는 API 요청은 마지막 검사까지 갔다가 거절당했어요. 토큰 필터는 **토큰이 없으면 그냥 지나 보내요**. 막는 일은 검사 필터의 몫이에요.

> [!note]- 더 깊이: 직접 만든 필터는 어디에 넣을까요
> `addFilterBefore(내필터, AuthorizationFilter.class)`처럼 자리를 정해요. 누구인지 알아야 하는 필터는 인증 필터 **뒤**, 거절을 401이나 403으로 바꾸고 싶으면 `ExceptionTranslationFilter` **뒤**예요. 필터를 `@Component`로 만들면 스프링 부트가 톰캣의 필터 줄에도 넣어서 문 **밖에서** 한 번 더 돌 수 있어요. 문서는 그럴 때 등록을 끄는 방법을 알려 줘요.

### 로그인 한 번의 안쪽이에요

```mermaid
sequenceDiagram
    participant F as 비밀번호 필터
    participant M as AuthenticationManager
    participant P as DaoAuthenticationProvider
    participant U as UserDetailsService
    participant E as PasswordEncoder
    participant R as SecurityContextRepository
    F->>M: 확인 전 표(u1, 비밀번호)
    M->>P: 이 종류의 표를 다룰 수 있나요?
    P->>U: u1을 찾아 주세요
    U-->>P: 이름, 저장된 값, 권한
    P->>E: 적은 것과 저장된 값이 맞나요?
    E-->>P: 맞음
    P-->>M: 확인된 표
    M-->>F: 비밀번호를 지운 표
    F->>R: 상자를 세션에 저장
```

| 이름 | 맡은 일 | 모르는 것 |
|---|---|---|
| `AuthenticationManager` | 묻는 창구. 보통 `ProviderManager`가 방법들을 차례로 물어봐요 | 비밀번호를 어떻게 견주는지 |
| `AuthenticationProvider` | 방법 하나. 비밀번호, 토큰, 패스키마다 따로예요 | 다른 방법이 있는지 |
| `UserDetailsService` | 이름으로 회원을 찾아요 | 비밀번호가 맞는지 |
| `PasswordEncoder` | 적은 것과 저장된 값을 견줘요([[AS-4부_비밀번호_다중_인증_계정_복구#^as-12\|12장]]) | 누구의 것인지 |
| `SecurityContextRepository` | 상자를 요청 사이에 보관해요(세션이나 요청 안) | 안에 든 것의 뜻 |

이렇게 나눈 덕분에 회원 표가 바뀌면 `UserDetailsService`만, 저장 방법이 바뀌면 `PasswordEncoder`만 고쳐요.

```java src=Walkthrough#parts
/** 회원을 찾는 일만 해요. 비밀번호가 맞는지는 몰라요. */
UserDetailsService people() {
    return name -> {
        note("  UserDetailsService: " + name + "을 찾음");
        if (!name.equals("u1")) throw new UsernameNotFoundException("없음");
        return User.withUsername(name).password(kept).roles("RIDER").build();
    };
}

/** 묶는 일을 해요. 방법(Provider) 여러 개를 차례로 물어봐요. */
AuthenticationManager manager(PasswordEncoder encoder) {
    var byPassword = new DaoAuthenticationProvider(people());
    byPassword.setPasswordEncoder(encoder);
    var manager = new ProviderManager(byPassword);
    return ask -> {
        note("AuthenticationManager: 받은 표 " + show(ask));
        Authentication answer = manager.authenticate(ask);
        note("AuthenticationManager: 내준 표 " + show(answer));
        return answer;
    };
}
```

```text out=java/Walkthrough part=2
# 로그인 요청 하나
AuthenticationManager: 받은 표 u1, 확인됨=false, 비밀번호 있음
    권한 []
  UserDetailsService: u1을 찾음
  PasswordEncoder: 견줌 → 맞음
AuthenticationManager: 내준 표 u1, 확인됨=true, 비밀번호 지워짐
    권한 [FACTOR_PASSWORD, ROLE_RIDER]
SecurityContextRepository: 세션에서 꺼냄 → 비어 있음
SecurityContextRepository: 세션에 u1을 넣음
```

![[as-21-2_표_한_장의_변화.svg]]

**정확히 말하면** 필터가 만든 표와 답으로 받은 표는 같은 종류(`UsernamePasswordAuthenticationToken`)지만 **다른 객체**예요. 비밀번호는 `ProviderManager`가 성공한 뒤에 지워요(처음 값). 그래서 상자를 세션에 저장해도 비밀번호는 안 들어가요. 권한의 `FACTOR_PASSWORD`는 "비밀번호로 확인했다"는 표시이고, [[AS-2부_신뢰_경계와_개인정보_최소화#^as-06|06장]]의 단계 올리기가 이걸 봐요.

> [!note]- 더 깊이: 저장하기 전에 왜 세션을 한 번 꺼내 볼까요
> 기록의 끝에서 둘째 줄이 "세션에서 꺼냄 → 비어 있음"이에요. 이미 다른 방법으로 확인된 **같은 사람**이면 앞의 권한을 새 표에 합치려고 봐요. 비밀번호로 들어온 u1이 패스키까지 하면 `FACTOR_PASSWORD`와 다른 표시가 함께 남는 까닭이에요. `AbstractAuthenticationProcessingFilter`의 소스에서 확인했어요.

### 다음 요청은 비밀번호를 다시 안 봐요

```text out=java/Walkthrough part=3
# 다음 요청 GET /me
AuthorizationFilter: 물어봄
SecurityContextRepository: 세션에서 꺼냄 → u1
컨트롤러: u1
```

회원을 찾지도, 비밀번호를 견주지도 않았어요. 세션의 상자를 꺼냈을 뿐이에요. 게다가 **검사 필터가 물어본 다음에야** 꺼냈어요. 아무도 안 물으면 세션을 읽지 않아요.

**정확히 말하면** 표는 로그인한 때의 **사진**이에요. 관리자가 u1의 권한을 빼도 세션 속 표는 그대로예요. 바로 바뀌어야 하는 권한은 표에 담지 말고 그때그때 자료에서 확인해요([[AS-7부_사용자_지역_자원별_인가_모델#^as-24|24장]]). 토큰은 요청마다 표를 새로 만들지만 토큰 안의 값도 **발급한 때의 사진**이에요([[AS-10부_토큰_형식과_검증_정책#^as-39|39장]]).

### 상자는 스레드에 붙어 있어요

`SecurityContextHolder`는 상자를 `ThreadLocal`에 둬요. 스레드마다 따로 있는 주머니예요. 그래서 메서드마다 "지금 누구"를 넘기지 않아도 돼요. 대신 다른 스레드에서는 안 보여요.

```java src=OtherThread#request
static String request(String name, Callable<String> work) throws Exception {
    var box = SecurityContextHolder.createEmptyContext();       // 늘 새 상자
    box.setAuthentication(UsernamePasswordAuthenticationToken
            .authenticated(name, null, java.util.List.of()));
    SecurityContextHolder.setContext(box);
    try { return work.call(); }
    finally { SecurityContextHolder.clearContext(); }           // 꼭 비워요
}
```

톰캣은 스레드를 다시 써요. 안 비우면 다음 사람이 앞사람의 상자를 보게 돼요. 그래서 스프링은 요청이 끝날 때 꼭 비워요.

```text out=java/OtherThread part=2
요청이 끝난 뒤 같은 스레드: u1 → 모름
```

**정확히 말하면** 있던 상자의 표를 바꾸지 않고 **늘 새 상자**를 만드는 까닭도 있어요. 같은 세션의 두 요청이 동시에 돌면 상자 하나를 함께 볼 수 있어요. 문서도 새 상자를 만들라고 해요.

### 일부러 깨 봐요: 스레드 풀이 상자를 물려받게 해요

"다른 스레드에서 누구인지 모름"을 만나면 검색에서 `MODE_INHERITABLETHREADLOCAL`을 권하는 글을 만나요. 새 스레드가 부모의 상자를 물려받게 하는 설정이에요. 스레드가 하나인 풀에 u1과 u2가 차례로 일을 맡겨 봐요.

```java src=OtherThread#inherit
SecurityContextHolder.setStrategyName(
        SecurityContextHolder.MODE_INHERITABLETHREADLOCAL);
try (var pool = Executors.newFixedThreadPool(1)) {
    row(w, "새 스레드가 물려받게 한 설정 + 스레드 풀",
            request("u1", () -> pool.submit(OtherThread::who).get()),
            request("u2", () -> pool.submit(OtherThread::who).get()));
}
```

![[as-21-3_다른_스레드.svg]]

```text out=java/OtherThread part=1
일을 맡긴 곳                                    u1의 요청   u2의 요청
같은 스레드                                     u1          u2
보통 스레드 풀                                  모름        모름
상자를 함께 보내는 풀                           u1          u2
새 스레드가 물려받게 한 설정 + 스레드 풀        u1          u1
```

**원인**: 물려받기는 스레드가 **만들어질 때 한 번**만 일어나요. 풀은 스레드를 다시 쓰니 u2의 일을 u1의 상자가 붙은 스레드가 맡았어요. 이번에는 "모름"이 아니라 **남의 이름**이에요. 오류도 안 나요.

**고친 뒤**: 일을 맡기는 순간의 상자를 함께 보내고, 끝나면 치워요.

```java src=OtherThread#delegate
try (ExecutorService plain = Executors.newFixedThreadPool(1)) {
    // 맡기는 순간의 상자를 함께 보내고, 끝나면 치워요
    var pool = new DelegatingSecurityContextExecutorService(plain);
    row(w, "상자를 함께 보내는 풀",
            request("u1", () -> pool.submit(OtherThread::who).get()),
            request("u2", () -> pool.submit(OtherThread::who).get()));
}
```

**그래도 남는 위험**: 그 일이 도는 동안 로그아웃하거나 권한이 빠져도 보낸 상자는 그대로예요. 오래 걸리거나 나중에 도는 일은 상자 대신 **누가 시켰는지**를 자료로 남기고, 돌 때 다시 확인해요([[AS-14부_MSA_게이트웨이_장치_신뢰#^as-53|53장]]).

### 무엇을 고를까요

| 다른 스레드의 일 | 방법 | 까닭 |
|---|---|---|
| 요청 안에서 잠깐 나눠 하기 | 상자를 함께 보내는 풀 | 권한 확인이 그대로 돼요 |
| 누구인지 필요한 것이 이름뿐 | 이름을 인자로 넘기기 | 숨은 의존이 없어 읽기 쉬워요 |
| 요청이 끝난 뒤의 일 | 시킨 사람을 표에 저장 | 상자는 요청과 함께 끝나야 해요 |

> [!example] 실무에서 만나면
> "운영에서만 작성자가 가끔 다른 사람으로 저장돼요." 개발할 때는 혼자 쓰니 안 보여요. `@Async`, `CompletableFuture`, `parallelStream()` 안에서 `SecurityContextHolder`를 읽는 곳을 먼저 찾아보세요. `CompletableFuture`와 `parallelStream()`은 우리가 만든 풀이 아닌 **공용 풀**을 써요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | 이 객체들의 이름과 모양은 표준이 아니에요. 스프링의 설계예요 |
| **프레임워크 기본값** | 상자는 `ThreadLocal`, 요청이 끝나면 비움, 성공하면 비밀번호를 지움, 폼 로그인은 세션에 저장, 토큰은 요청 안에만 |
| **이 책의 선택** | `SecurityContextHolder`는 웹 가까운 곳에서만 읽고, 업무 코드에는 이름을 넘겨요 |
| **여러분이 정할 것** | 권한을 표에 담을지 그때그때 볼지, 다른 스레드의 일이 누구 이름으로 남을지 |

### 한 장으로 정리하면

| 질문 | 인증 객체와 상자 |
|---|---|
| **나온 배경** | 로그인 방법은 늘어나는데, 업무 코드는 "누구인지"만 알면 돼요 |
| **푸는 문제** | 방법이 무엇이든 같은 모양의 표로 만들어 줘요 |
| **움직이는 방법** | 창구가 방법들에게 묻고, 답을 상자에 담아 스레드에 붙이고, 요청이 끝나면 비워요 |
| **장점** | 패스키를 더해도 업무 코드가 그대로예요 |
| **단점과 한계** | 스레드가 바뀌면 사라져요. 표는 만든 때의 사진이에요 |
| **맞는 때** | 요청 하나를 스레드 하나가 끝까지 맡는 서버 |
| **맞지 않는 때** | 요청이 여러 스레드를 오가는 리액티브 서버. 거기서는 다른 상자(`ReactiveSecurityContextHolder`)를 써요 |
| **대안과 맞바꿈** | 이름을 인자로 넘기면 분명하지만 메서드마다 인자가 늘어요 |

### 스스로 확인하기

**핵심 세 문장**

1. 창구가 방법에게, 방법이 회원 찾기와 비밀번호 견주기에게 물어요.
2. 다음 요청은 세션의 사진을 꺼내 볼 뿐, 회원을 다시 찾지 않아요.
3. 상자는 스레드에 붙어 있어서, 풀에 맡길 때는 함께 보내야 해요.

**직접 풀어 보기**: 처음 질문에 답하고, u1이 정지된 뒤에도 `/me`가 열리는 시간이 얼마인지 말해 보세요. 다른 업무로는 [[AS_연습문제#^ex-21|연습문제 21]], 답은 [[AS_연습문제_해설#^sol-21|해설 21]].

**면접 질문**: "SecurityContextHolder는 왜 ThreadLocal을 쓰고, 비동기 작업에서는 어떻게 해야 하나요?" 꼬리 질문까지 [[AS_면접_질문#^iv-21|면접 질문 21]]에 있어요.

**이 장의 실습**: 카드는 없어요. `./run ch21.Walkthrough`를 돌리고, 틀린 비밀번호를 보내게 고쳐서 기록이 어디서 끊기는지 보세요.

**다음 장으로**: 누구인지는 알았어요. 이제 "해도 되는지"를 어디서 물을까요? 주소에서 물으면 충분할까요?

### 출처

- [Spring Security 인증 구조](https://docs.spring.io/spring-security/reference/servlet/authentication/architecture.html), [상자 보관](https://docs.spring.io/spring-security/reference/servlet/authentication/persistence.html), [다른 스레드](https://docs.spring.io/spring-security/reference/servlet/integrations/concurrency.html)
- Spring Security 7.1.3 소스: `FilterOrderRegistration`, `ProviderManager`, `AbstractAuthenticationProcessingFilter`, `SecurityContextHolderFilter`
- 실행한 것: `ch21.Walkthrough`, `ch21.OtherThread`. **증거의 수준**: 소스에서 확인하고 로컬에서 실행. 물려받기 실험은 스레드 하나짜리 풀이에요. 확인한 날 2026-12-25

---

## 22장. URL 검사와 메서드 검사를 모두 두면 충분할까? ^as-22

**먼저 알면 좋은 것**: [[AS-1부_한_번의_요청으로_이해하는_인증과_인가#^as-03|03장]]의 대여 하나를 지키는 다섯 확인, [[AS-6부_Spring_Security_내부_동작#^as-20|20장]]의 문 안의 규칙 · 이전 [[AS-6부_Spring_Security_내부_동작#^as-21|21장]] · 다음 [[AS-6부_Spring_Security_내부_동작#^as-23|23장]]

### 먼저 답부터

**충분하지 않아요. 주소와 메서드의 문은 "반납 기능을 쓸 수 있는 사람인가"만 알아요. "이 자전거가 내 것인가"는 자료를 고치는 자리에서 물어야 해요.**

![[as-22-1_세_문이_아는_것.svg]]

- 주소의 문은 **HTTP로 온 것**만 봐요. 예약 작업은 안 지나요.
- 메서드의 문은 **밖에서 부를 때만** 서 있어요.
- 마지막 문은 SQL의 `WHERE owner_id = ?`예요. 자료를 바꾸는 바로 그 순간에 물어요.

### 먼저 예상해 보세요

> `guarded()`에 "반납 권한이 있어야 함" 표시를 붙였어요. 같은 클래스의 `nightly()`가 `this.guarded(id)`를 불러요. 권한이 없는 u1이 `nightly()`를 부르면 막힐까요?

**업무에 물어볼 것**: 이 일을 시작하는 길이 몇 가지인가요(화면, 앱, 예약 작업, 메시지, 관리 도구)? 기능을 쓸 수 있는 사람과 **이 자료**를 다룰 수 있는 사람이 같은가요?

**이번 장에서 바뀌는 것**: 하는 일은 모두 "반납 요청 적기"로 같아요. **어디서 묻는지**만 바꿔요.

### 같은 반납에 이르는 길이 여럿이에요

```mermaid
flowchart LR
    A[앱의 요청] --> U{주소의 문}
    V[새로 더한 /v2 주소] --> U
    U --> M{메서드의 문}
    B[예약 작업] --> M
    C[메시지 처리] --> M
    M --> Q{"자료의 문<br/>WHERE owner_id = ?"}
    Q --> D[(대여 표)]
```

뒤로 갈수록 모이는 길이 많아요. 그래서 빠지면 큰일 나는 확인은 **뒤쪽**에 둬요. 앞쪽 문은 헛걸음을 일찍 돌려보내는 일을 해요.

```java src=ThreeDoors#url
@Bean SecurityFilterChain door(HttpSecurity http) throws Exception {
    return http.authorizeHttpRequests(a -> a
                    .requestMatchers(HttpMethod.POST, "/plain/*")
                        .hasAuthority("SCOPE_rental.return")
                    .anyRequest().authenticated())
```

```java src=ThreeDoors#service
@Service static class Returns {
    final JdbcTemplate db; Returns(JdbcTemplate db) { this.db = db; }

    /** 문이 없는 메서드. 부르는 쪽이 확인했으리라 믿어요. */
    public int plain(String id) {
        return db.update("UPDATE rental SET requested = TRUE "
                + "WHERE tenant = 'A' AND rental_id = ?", id);
    }
    /** 메서드 앞에 문이 있어요. */
    @PreAuthorize("hasAuthority('SCOPE_rental.return')")
    public int guarded(String id) { return plain(id); }

    /** 같은 클래스의 메서드를 바로 불러요. 문을 지나지 않아요. */
    public int nightly(String id) { return this.guarded(id); }

    /** 메서드의 문과 "내 것만"이라는 자료의 문이 함께 있어요. */
    @PreAuthorize("hasAuthority('SCOPE_rental.return')")
    public int mine(String id) {
        String me = SecurityContextHolder.getContext()
                .getAuthentication().getName();
        return db.update("UPDATE rental SET requested = TRUE "
                + "WHERE tenant = 'A' AND rental_id = ? AND owner_id = ?",
                id, me);
    }
}
```

반납 범위가 **없는** u1이 네 길로 불러 봐요.

```text out=java/ThreeDoors part=1
반납 범위가 없는 u1                     답                    바뀐 대여
주소의 문                               403                   0건
나중에 더한 주소(/v2/…)                 200                   1건
메서드의 문                             403                   0건
같은 클래스에서 부름                    200                   1건
```

`/v2/plain/…`은 나중에 더한 주소예요. 규칙에 안 적혀서 "로그인만 하면 됨"에 걸렸고, 반납이 적혔어요. 주소의 문은 **주소를 적은 만큼만** 지켜요.

**정확히 말하면** 두 문의 안에는 같은 모양의 심판이 있어요. `AuthorizationManager`예요. "이 표를 가진 사람이 이것을 해도 되나"를 물으면 된다, 안 된다를 답해요. 주소의 문은 "이것"이 HTTP 요청이고, 메서드의 문은 메서드 부름이에요.

> [!note]- 더 깊이: 표시를 붙였는데 아무 일도 안 일어나면
> 스프링 부트는 메서드의 문을 **저절로 켜지 않아요**. 설정 클래스에 `@EnableMethodSecurity`가 없으면 `@PreAuthorize`는 그냥 글자예요. 오류도 안 나요. 이 책의 실험 서버는 `kit.Boot`에 켜 두었어요. 권한 없는 사람으로 부르는 시험이 있으면 바로 드러나요.

### HTTP가 아닌 길은 필터를 안 지나요

```text out=java/ThreeDoors part=2
HTTP 없이 바로 부름(예약 작업, 시험)    답                    바뀐 대여
문이 없는 메서드                        됨                    1건
메서드의 문                             거절(누구인지 없음)   0건
new로 직접 만든 객체                    됨                    1건
```

예약 작업이나 메시지 처리는 서비스를 바로 불러요. 문이 없는 메서드는 그대로 됐고, 메서드의 문은 "누구인지 없음"으로 거절했어요. 셋째 줄은 `new`로 만든 객체예요. 스프링이 만든 문지기가 없으니 표시가 있어도 그냥 돼요.

**정확히 말하면** 시험도 두 갈래가 필요해요. HTTP로 부르는 시험은 주소의 문까지 지나고, 서비스를 바로 부르는 시험은 메서드의 문을 봐요. `new`로 만들어 부르는 단위 시험은 **업무 규칙만** 봐요. 셋 다 쓸모 있지만 서로를 대신하지 못해요([[AS-17부_검증과_설계_검토#^as-64|64장]]).

### 기능 권한이 있어도 남의 것은 못 바꿔야 해요

이번에는 반납 범위가 **있는** u1이 u2의 R2를 반납해요.

```text out=java/ThreeDoors part=3
반납 범위가 있는 u1이 u2의 R2를         답                    바뀐 대여
주소의 문                               200                   1건
메서드의 문                             200                   1건
메서드의 문 + 자료의 문                 200                   0건
그 길로 자기 R1을                       200                   1건
```

주소의 문도 메서드의 문도 통과했고, u2의 자전거에 반납 요청이 적혔어요. 두 문은 시킨 일을 했어요. 물은 것이 "반납 기능을 쓸 수 있나"였으니까요. 주인을 물은 것은 SQL의 조건뿐이에요.

마지막 묶음의 셋째 줄은 200인데 **0건**이에요. 자료는 지켰지만 답이 거짓말을 해요. 바뀐 줄이 0이면 404로 답하게 해야 해요([[AS-7부_사용자_지역_자원별_인가_모델#^as-26|26장]]).

> [!note]- 더 깊이: 먼저 찾아보고 견주면 안 되나요
> 대여를 읽어 `if (!rental.owner().equals(me))`로 견주고 고치는 방법도 있어요. 읽기와 고치기 **사이에** 주인이 바뀌면 틀려요. 고치는 SQL에 조건을 넣으면 확인과 고치기가 한 번에 일어나요. `@PostAuthorize`는 메서드가 **끝난 뒤** 돌려줄 값을 보고 막아요. 읽기에는 쓸 수 있지만, 고치는 메서드에 붙이면 이미 고친 뒤예요. 트랜잭션이 되돌려 주는지까지 확인해야 해요.

### 일부러 깨 봐요: 같은 클래스에서 불러요

처음 질문의 답은 첫 결과 표의 마지막 줄이에요. 권한 없는 u1이 `nightly()`로 들어가자 `guarded()`의 표시는 아무 일도 하지 않았고 반납이 적혔어요.

![[as-22-2_문지기를_안_거친_부름.svg]]

**원인**: 스프링은 서비스 객체를 바꾸지 않고, 앞에 **문지기 객체**(프록시)를 하나 더 세워요. 컨트롤러가 받은 것은 문지기예요. `this`는 문지기가 아니라 **진짜 객체 자신**이라 안에서 부르면 문지기를 안 지나요. `@Transactional`이 안 먹는 까닭과 같아요.

**고친 뒤**: 셋 가운데 고르세요.

| 방법 | 좋은 점 | 아쉬운 점 |
|---|---|---|
| 밖에서 부르는 `nightly()`에도 표시 | 가장 쉬워요 | 새 입구마다 잊지 말아야 해요 |
| `guarded()`를 다른 서비스로 옮김 | 부르면 늘 문지기를 지나요 | 클래스가 늘어요 |
| 자료의 문을 `guarded()` 안에 둠 | 어떻게 불러도 물어요 | 기능 권한은 따로 봐야 해요 |

**그래도 남는 위험**: `final` 메서드와 `private` 메서드에 붙인 표시도 안 먹어요. 문지기는 진짜 클래스를 물려받아 만드는데, 둘은 바꿔 쓸 수 없어요. 표시가 있다는 것은 "막힌다"는 증거가 아니에요. 권한 없는 사람으로 **불러 본 결과**가 증거예요.

### 무엇을 고를까요

| 물을 것 | 두는 곳 | 보기 |
|---|---|---|
| 로그인했나, 토큰에 범위가 있나 | 주소의 문 | `hasAuthority("SCOPE_rental.return")` |
| 이 일을 할 역할인가 | 메서드의 문이나 서비스 | 관리자만 하는 조회 |
| 이 자료를 다룰 수 있나 | 자료를 고치는 SQL이나 서비스 | `WHERE owner_id = ?` |
| 지금 해도 되는 상태인가 | 서비스와 SQL | 아직 반납 안 한 대여만 |

> [!example] 실무에서 만나면
> 코드 검토에서 "`@PreAuthorize` 붙어 있으니 됐어요"라는 말을 들으면 세 가지를 물어보세요. 이 메서드를 **안에서** 부르는 곳이 있나요? HTTP 말고 부르는 곳이 있나요? 남의 번호를 넣으면 무엇이 막나요?

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | OWASP API 보안 2023의 첫째 위험이 **객체마다의 인가 빠짐**(BOLA)이에요. OWASP는 요청마다, 객체마다 확인하라고 권해요 |
| **프레임워크 기본값** | 메서드 보안은 꺼져 있어요(`@EnableMethodSecurity`로 켬). 켜면 프록시로 끼어들어요 |
| **이 책의 선택** | 범위는 주소의 문, 주인과 지역은 SQL 조건. 서비스에도 범위 확인을 한 번 더 |
| **여러분이 정할 것** | 두 번 묻는 확인을 어디까지 둘지, 예약 작업은 누구 이름으로 돌지 |

### 한 장으로 정리하면

| 질문 | 세 겹의 확인 |
|---|---|
| **나온 배경** | 문을 하나만 두면 새 주소, 예약 작업, 안에서 부르는 길로 돌아가요 |
| **푸는 문제** | 어느 길로 와도 마지막에는 "내 것인지"를 물어요 |
| **움직이는 방법** | 필터가 범위를, 프록시가 메서드를, SQL이 주인을 확인해요 |
| **장점** | 앞의 문에 구멍이 나도 자료는 지켜요 |
| **단점과 한계** | 규칙이 여러 곳에 흩어져요. 한눈에 보이는 권한표가 필요해요([[AS-17부_검증과_설계_검토#^as-64\|64장]]) |
| **맞는 때** | 같은 일을 시작하는 길이 둘 이상인 서비스 |
| **맞지 않는 때** | 누구나 같은 것을 보는 공개 자료. 자료의 문이 물을 것이 없어요 |
| **대안과 맞바꿈** | DB의 행 단위 보안은 SQL을 빼먹어도 지키지만, 규칙이 DB로 옮겨 가고 연결마다 누구인지 알려 줘야 해요([[AS-7부_사용자_지역_자원별_인가_모델#^as-26\|26장]]) |

### 스스로 확인하기

**핵심 세 문장**

1. 주소와 메서드의 문은 기능을, SQL의 조건은 자료의 주인을 물어요.
2. `this.`로 부르면 문지기를 안 지나서 `@PreAuthorize`가 안 먹어요.
3. 표시가 있다는 것보다, 권한 없는 사람으로 불러 본 결과를 믿어요.

**직접 풀어 보기**: 여러분의 서비스에서 `@PreAuthorize`나 `@Transactional`이 붙은 메서드를 `this`로 부르는 곳을 찾아보세요. 다른 업무로는 [[AS_연습문제#^ex-22|연습문제 22]], 답은 [[AS_연습문제_해설#^sol-22|해설 22]].

**면접 질문**: "@PreAuthorize가 동작하지 않는 경우를 설명해 주세요." 꼬리 질문까지 [[AS_면접_질문#^iv-22|면접 질문 22]]에 있어요.

**이 장의 실습**: [[AS_실습_과제와_기록#^a02|A02]] 범위를 조회에서 반납으로 바꾸기. `./run ch22.ThreeDoors`에서 `nightly()`에 `@PreAuthorize`를 붙이고 다시 돌려 보세요.

**다음 장으로**: 거절이 필터에서도, 메서드에서도, 업무 코드에서도 나요. 부르는 쪽이 받는 401과 403은 결국 **누가** 쓰는 걸까요?

### 출처

- [Spring Security 메서드 보안](https://docs.spring.io/spring-security/reference/servlet/authorization/method-security.html), [인가 구조](https://docs.spring.io/spring-security/reference/servlet/authorization/architecture.html), [Spring 프록시 이해하기](https://docs.spring.io/spring-framework/reference/core/aop/proxying.html)
- [OWASP API1:2023 객체 단위 인가 빠짐](https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/)
- 실행한 것: `ch22.ThreeDoors`. **증거의 수준**: 로컬 서버와 메모리 DB에서 실행. `final`과 `private`은 문서로만 확인. 확인한 날 2026-12-25

---

## 23장. 거절 응답은 누가 만들까? ^as-23

**먼저 알면 좋은 것**: [[AS-1부_한_번의_요청으로_이해하는_인증과_인가#^as-02|02장]]의 401과 403, [[AS-6부_Spring_Security_내부_동작#^as-21|21장]]의 필터 차례, [[AS-6부_Spring_Security_내부_동작#^as-22|22장]]의 메서드의 문 · 이전 [[AS-6부_Spring_Security_내부_동작#^as-22|22장]] · 다음 [[AS-7부_사용자_지역_자원별_인가_모델#^as-24|24장]]

### 먼저 답부터

**거절은 여러 곳에서 나지만, 401과 403으로 바꾸는 일은 번역 필터 하나가 맡아요. 그런데 "모든 예외를 잡는" 처리기를 만들면 그 필터보다 먼저 거절을 삼켜서 500이 돼요.**

![[as-23-1_거절마다_답하는_곳.svg]]

- 누군지 모르면 **시작점**(`AuthenticationEntryPoint`)이 401로 답해요.
- 누군지 알지만 안 되면 **거절 처리기**(`AccessDeniedHandler`)가 403으로 답해요.
- 컨트롤러 **안에서** 난 예외는 스프링 MVC가 먼저 봐요. 여기서 순서가 꼬여요.

### 먼저 예상해 보세요

> 팀에 `@ExceptionHandler(Exception.class)`로 모든 오류를 500으로 바꾸는 코드가 있어요. `@PreAuthorize`에 걸린 u1은 무엇을 받을까요?

**업무에 물어볼 것**: 부르는 쪽은 답을 보고 무엇을 하나요(다시 로그인, 토큰 갱신, 안내, 다시 시도)? 그 넷을 구별할 만큼의 정보를 주고 있나요? 고객센터는 무엇으로 기록을 찾나요?

**이번 장에서 바뀌는 것**: 권한 규칙은 그대로예요. **답을 쓰는 사람**만 바꿔요.

### 번역 필터는 뒤에서 난 거절만 잡아요

```mermaid
sequenceDiagram
    participant T as ExceptionTranslationFilter
    participant A as AuthorizationFilter
    participant M as 스프링 MVC와 컨트롤러
    participant P as 시작점(401)
    participant D as 거절 처리기(403)
    T->>A: 다음으로
    alt 주소의 문이 거절
        A-->>T: AccessDeniedException
    else 메서드의 문이 거절
        A->>M: 다음으로
        M-->>A: AccessDeniedException
        A-->>T: 그대로 올라옴
    end
    alt 익명이면
        T->>P: 누구인지부터
    else 누군지 알면
        T->>D: 권한이 모자라요
    end
```

예외는 부른 쪽으로 거슬러 올라가요. 번역 필터는 검사 필터 **앞에** 서서 `try`로 감싸고 있어요. 그래서 뒤에서 난 것만 잡아요. **앞에 있는** 토큰 필터의 거절은 못 잡고, 토큰 필터가 시작점을 직접 불러요.

**정확히 말하면** 주소의 문은 "거절"이라는 한 가지 예외만 던져요. 401과 403을 가르는 것은 번역 필터예요. 표가 익명이면 "아직 누군지 모르는 사람"이라 401, 아니면 403이에요. 기억하기(remember-me)로 들어온 사람도 401 쪽으로 보내 다시 로그인하게 해요.

```text out=java/WhoAnswers part=1
# 스프링의 처음 동작
거절이 생긴 곳              답   마지막으로 간 곳    본문
토큰 필터: 망가진 토큰      401  BearerToken…Filter  없음
주소의 문: 토큰 없음        401  AuthorizationFilter 없음
주소의 문: 범위 모자람      403  AuthorizationFilter 없음
메서드의 문: 범위 모자람    403  컨트롤러            없음
업무 코드의 오류            500  컨트롤러            JSON: status만
방화벽: 이상한 주소(//)     401  AuthorizationFilter 없음
```

세 가지를 보세요. 메서드의 문이 거절한 요청도 **컨트롤러까지 갔다가** 403이 됐어요. 처음 값의 거절은 본문이 **비어 있어요**. 그리고 마지막 줄은 맞는 토큰을 들고 갔는데 401이에요.

> [!note]- 더 깊이: 맞는 토큰인데 왜 401일까요
> `/a//read`처럼 이상한 주소는 방화벽(`StrictHttpFirewall`)이 필터보다 먼저 400으로 거절해요. 스프링 부트는 그 오류 화면을 만들려고 `/error`로 **안에서 한 번 더** 보내요. 문은 이것도 새 요청처럼 검사하는데, 토큰 필터는 오류용 보내기에서는 돌지 않아요. 그래서 익명이 되어 401로 바뀌어요. 진짜 까닭인 400이 가려진 거예요. 업무 오류의 500은 앞에서 만든 표가 요청에 남아 있어 그대로 보였어요. 아래의 고친 판은 `DispatcherType.ERROR`를 열어서 400이 보여요.

### 답의 머리글은 표준, 본문은 우리 것이에요

토큰을 쓰는 API의 401과 403에는 `WWW-Authenticate` 머리글이 있어요. 부르는 쪽 라이브러리가 읽는 표준 자리예요([[AS-1부_한_번의_요청으로_이해하는_인증과_인가#^as-02|02장]]). 본문은 비어 있으니 우리 서비스의 코드를 넣을 수 있어요.

```java src=WhoAnswers#writer
/** 표준 머리글은 스프링에 맡기고, 본문만 우리 모양으로 써요. */
static void write(HttpServletRequest req, HttpServletResponse res,
                  String code) throws IOException {
    res.setContentType("application/problem+json;charset=UTF-8");
    res.getWriter().write("""
            {"status":%d,"code":"%s"}""".formatted(res.getStatus(), code));
}
static HttpSecurity answers(HttpSecurity http) throws Exception {
    var entry = new BearerTokenAuthenticationEntryPoint();
    var denied = new BearerTokenAccessDeniedHandler();
    return http.oauth2ResourceServer(r -> r
            .authenticationEntryPoint((req, res, e) -> {
                entry.commence(req, res, e);
                write(req, res, "LOGIN_REQUIRED");
            })
            .accessDeniedHandler((req, res, e) -> {
                denied.handle(req, res, e);
                write(req, res, "NOT_ALLOWED");
            }));
}
```

스프링이 만든 시작점과 처리기를 **먼저 부르고** 본문만 더했어요. 직접 401만 쓰면 `WWW-Authenticate`를 빼먹기 쉬워요. 401에는 이 머리글이 꼭 있어야 해요(MUST, RFC 9110).

| 알려도 되는 것 | 알리면 안 되는 것 | 서버 기록에만 |
|---|---|---|
| 상태 번호, 정해 둔 코드, 필요한 범위 | 자료가 있는지, 주인이 누구인지 | 거절한 규칙, 누가, 어느 자료 |
| 사건 번호 | 예외 글, 클래스 이름, 서버 주소 | 예외의 전체 내용 |
| 다시 해도 되는지 | "비밀번호는 맞아요" | 토큰은 **앞부분도** 남기지 않기([[AS-16부_보안_운영과_장애_대응#^as-60\|60장]]) |

### 일부러 깨 봐요: 모든 예외를 잡아요

```java src=WhoAnswers#swallow
/** "모르는 오류는 모두 500으로" 처리하려던 코드예요. */
@RestControllerAdvice static class CatchAll {
    @ExceptionHandler(Exception.class)
    ResponseEntity<String> any(Exception e) {
        return ResponseEntity.status(500).body("서버 오류: " + e.getMessage());
    }
}
```

![[as-23-2_삼킨_거절.svg]]

```text out=java/WhoAnswers part=2
# 모든 예외를 잡는 처리기를 더함
거절이 생긴 곳              답   마지막으로 간 곳    본문
토큰 필터: 망가진 토큰      401  BearerToken…Filter  없음
주소의 문: 토큰 없음        401  AuthorizationFilter 없음
주소의 문: 범위 모자람      403  AuthorizationFilter 없음
메서드의 문: 범위 모자람    500  컨트롤러            서버 오류: Access Denied
업무 코드의 오류            500  컨트롤러            서버 오류: db.internal 접속 실패
방화벽: 이상한 주소(//)     401  AuthorizationFilter 없음
```

**원인**: `@RestControllerAdvice`는 스프링 MVC 안에서 돌아요. 메서드의 문이 던진 `AccessDeniedException`이 번역 필터까지 올라가기 **전에** 여기서 잡혀 500이 됐어요. 주소의 문이 던진 것은 MVC에 닿지도 않아서 그대로 403이에요. 같은 권한 부족인데 **어느 문이 막았는지에 따라** 답이 달라졌어요. 덤으로 `db.internal`이라는 안쪽 주소까지 나갔어요.

**고친 뒤**: 보안 예외는 되던져서 번역 필터가 답하게 하고, 나머지는 까닭을 숨기고 사건 번호만 줘요.

```java src=WhoAnswers#careful
/** 보안 예외는 되던져서 필터가 답하게 하고, 나머지는 까닭을 숨겨요. */
@RestControllerAdvice static class Careful {
    @ExceptionHandler({AccessDeniedException.class,
                       AuthenticationException.class})
    void leave(RuntimeException e) { throw e; }

    @ExceptionHandler(Exception.class)
    ProblemDetail any(Exception e) {
        String id = UUID.randomUUID().toString();     // 기록에서 찾을 번호
        LOG.error("사건 {}", id, e);
        var p = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "잠시 뒤에 다시 해 주세요");
        p.setProperty("incident", id);
        return p;
    }
}
```

```text out=java/WhoAnswers part=3
# 보안 예외는 되던지고, 본문은 우리 모양으로
거절이 생긴 곳              답   마지막으로 간 곳    본문
토큰 필터: 망가진 토큰      401  BearerToken…Filter  JSON: LOGIN_REQUIRED
주소의 문: 토큰 없음        401  AuthorizationFilter JSON: LOGIN_REQUIRED
주소의 문: 범위 모자람      403  AuthorizationFilter JSON: NOT_ALLOWED
메서드의 문: 범위 모자람    403  컨트롤러            JSON: NOT_ALLOWED
업무 코드의 오류            500  컨트롤러            JSON: 잠시 뒤에 다시 해 주세요
방화벽: 이상한 주소(//)     400  컨트롤러            JSON: status만
```

두 문의 403이 같아졌고, 업무 오류에는 안쪽 이야기가 없어요. 이상한 주소도 이제 400이에요.

**그래도 남는 위험**: 사건 번호로 기록을 찾을 수 있어야 쓸모가 있어요. 그리고 `/error`를 열면 그 화면이 보여 주는 것도 누구나 봐요. `spring.web.error.include-message` 같은 설정을 켜지 않았는지 확인하세요.

### 무엇을 고를까요

| 부르는 쪽 | 401이면 | 403이면 |
|---|---|---|
| 브라우저 화면(세션) | 로그인 화면으로 보내기(302) | 안내 화면. 로그인으로 보내면 빙빙 돌아요 |
| 앱, SPA(토큰) | 토큰을 한 번 갱신하고 다시. 또 401이면 로그인 | 다시 하지 않고 안내 |
| 다른 서버 | 토큰을 새로 받아 한 번만 다시 | 다시 하지 않고 담당자에게 알림 |

> [!example] 실무에서 만나면
> "SPA에서 API를 부르면 JSON 대신 로그인 화면의 HTML이 와요." 화면용 문의 시작점(302)이 API 요청에도 답한 거예요. API의 문을 따로 만들거나([[AS-6부_Spring_Security_내부_동작#^as-20|20장]]), 요청이 화면인지 API인지에 따라 시작점을 나눠요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | 401에는 `WWW-Authenticate`가 꼭 필요(MUST, RFC 9110). 토큰의 오류 코드는 RFC 6750(`invalid_token` 401, `insufficient_scope` 403, 각 SHOULD). 오류 본문의 모양은 RFC 9457 |
| **프레임워크 기본값** | 토큰 문은 본문 없이 머리글만. 폼 로그인 문은 302. 아무 로그인 방법도 안 적은 문은 익명에게도 403 |
| **이 책의 선택** | 머리글은 스프링에 맡기고, 본문은 `code`만 더해요. 남의 자료는 403이 아니라 404 |
| **여러분이 정할 것** | 코드의 이름 목록, 부르는 쪽이 할 일, 사건 번호를 찾을 수 있는 사람 |

### 한 장으로 정리하면

| 질문 | 거절을 답으로 바꾸는 곳 |
|---|---|
| **나온 배경** | 거절은 여러 층에서 나는데 부르는 쪽은 한 가지 약속만 알아요 |
| **푸는 문제** | 어디서 막혔든 같은 뜻에는 같은 답을 줘요 |
| **움직이는 방법** | 번역 필터가 예외를 잡아 익명이면 시작점, 아니면 거절 처리기를 불러요 |
| **장점** | 업무 코드는 예외만 던지면 돼요 |
| **단점과 한계** | 앞의 필터와 MVC 안의 예외는 따로 챙겨야 해요 |
| **맞는 때** | 서블릿 필터를 지나는 HTTP 요청 |
| **맞지 않는 때** | 예약 작업과 메시지 처리. 답을 받을 상대가 없으니 기록과 재시도 규칙이 필요해요 |
| **대안과 맞바꿈** | 보안 예외까지 MVC 처리기에서 쓰면 한곳에 모이지만 표준 머리글과 401 구분을 직접 해야 해요 |

### 스스로 확인하기

**핵심 세 문장**

1. 번역 필터가 뒤에서 난 거절을 받아 401과 403으로 나눠요.
2. `Exception`을 모두 잡으면 메서드의 문이 낸 403이 500으로 바뀌어요.
3. 밖에는 상태와 코드와 사건 번호만, 까닭은 서버 기록에 남겨요.

**직접 풀어 보기**: 여러분 서비스의 `@ExceptionHandler` 목록을 보고 보안 예외를 삼키는 것이 있는지 찾아보세요. 다른 업무로는 [[AS_연습문제#^ex-23|연습문제 23]], 답은 [[AS_연습문제_해설#^sol-23|해설 23]].

**면접 질문**: "401과 403은 스프링 시큐리티 안에서 각각 누가 만드나요?" 꼬리 질문까지 [[AS_면접_질문#^iv-23|면접 질문 23]]에 있어요.

**이 장의 실습**: [[AS_실습_과제와_기록#^f04|F04]] 같은 주소에서 401과 403 가르기, [[AS_실습_과제와_기록#^c06|C06]] 비밀값이 없는 시험 보고서 만들기

**다음 장으로**: 이제 요청이 어디를 지나는지 알아요. 하지만 "관리자면 다 돼요"라는 **규칙 자체**가 틀렸다면 어떤 문도 소용없어요. 규칙을 만드는 법으로 넘어가요.

### 출처

- [RFC 9110 15.5.2, 15.5.4](https://www.rfc-editor.org/rfc/rfc9110.html#name-401-unauthorized), [RFC 6750 3절](https://www.rfc-editor.org/rfc/rfc6750.html#section-3), [RFC 9457 오류 본문](https://www.rfc-editor.org/rfc/rfc9457.html)
- [Spring Security 예외 다루기](https://docs.spring.io/spring-security/reference/servlet/architecture.html#servlet-exceptiontranslationfilter), [모든 보내기를 검사](https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html)
- Spring Security 7.1.3 소스: `ExceptionTranslationFilter`, `HttpStatusRequestRejectedHandler`
- 실행한 것: `ch23.WhoAnswers`, 과제 `cards.Tokens`. **증거의 수준**: 소스에서 확인하고 로컬 서버에서 실행. 확인한 날 2026-12-25

---
