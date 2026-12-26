---
tags: [java, spring, security, oidc]
---
# 9부. OIDC, 본인확인, 계정 연결 ^part-9

이전: [[AS-8부_OAuth_권한_위임|8부]] · [[AS_학습_로드맵|학습 로드맵]] · 다음: [[AS-10부_토큰_형식과_검증_정책|10부]]

> [!abstract] 9부에서 할 수 있게 되는 일
> 8부에서 받은 토큰은 "무엇을 맡겼는지"만 말했어요. 이제 **"누구인지"를** 다뤄요. 밖에서 온 번호를 확인하고, 우리 회원과 안전하게 잇고, PASS 본인확인과 로그인을 다른 일로 나눠요.

![[as-p9_번호_셋.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[AS-9부_OIDC_본인확인_계정_연결#^as-32\|32장]] | OIDC가 OAuth에 추가하는 정보는 무엇인가? | ID 토큰을 받아 확인하는 로그인을 붙여요 |
| [[AS-9부_OIDC_본인확인_계정_연결#^as-33\|33장]] | 같은 이메일이면 같은 회원으로 합칠 수 있을까? | 계정을 잇고 떼는 절차와 표를 만들어요 |
| [[AS-9부_OIDC_본인확인_계정_연결#^as-34\|34장]] | PASS 본인확인·CI·DI와 서비스 로그인의 차이는 무엇일까? | 본인확인 결과를 어디에 두고 무엇에 쓸지 정해요 |
| [[AS-9부_OIDC_본인확인_계정_연결#^as-35\|35장]] | 카카오·네이버·구글 로그인을 같은 모듈로 묶을 수 있을까? | 공통 계약과 제공자마다의 어댑터를 나눠요 |

> [!note] 이번 부의 실험
> 카카오, 네이버, 구글, 애플, PASS에는 **연결하지 않았어요.** 이 컴퓨터에 따로 켠 제공자 흉내로 실험했고, 실제 제공자의 이야기는 공개 문서에서 옮겨 적으며 본 날짜를 함께 적었어요.

---

## 32장. OIDC가 OAuth에 추가하는 정보는 무엇인가? ^as-32

**먼저 알면 좋은 것**: [[AS-8부_OAuth_권한_위임#^as-28|28장]]의 다섯 단계, [[AS-8부_OAuth_권한_위임#^as-30|30장]]의 nonce · 이전 [[AS-8부_OAuth_권한_위임#^as-31|31장]] · 다음 [[AS-9부_OIDC_본인확인_계정_연결#^as-33|33장]]

### 먼저 답부터

**"누가, 언제, 어느 제공자에서, 우리 앱에 로그인했는지"를 적고 서명한 쪽지, ID 토큰을 더해요. 액세스 토큰은 API에 낼 열쇠이지 로그인 증거가 아니에요.**

![[as-32-1_토큰_둘.svg]]

- 앱은 ID 토큰의 **서명, 발급자, 받을 앱, 기한, nonce**를 확인해야 해요.
- 제공자의 주소와 키는 **안내서**(Discovery)에서 읽어요.
- 사람을 가리키는 값은 **발급자 + sub**예요. 메일이 아니에요.

### 먼저 예상해 보세요

> 휴대전화 앱이 카카오에서 받은 **액세스 토큰**을 우리 서버에 보내요. 서버는 그 토큰으로 카카오에 "이 사람 누구예요?"를 물어 로그인시켜요. 카카오가 u1이라고 답했으면 믿어도 될까요?

**업무에 물어볼 것**: 로그인한 지 오래된 제공자 세션이어도 괜찮나요? 제공자가 한 시간 멈추면 우리 이용자는 어떻게 하나요?

**이번 장에서 바뀌는 것**: 우리가 **제공자 쪽**에서 **앱 쪽**으로 옮겨 앉아요. 남의 인가 서버를 쓰는 도서관 웹을 만들어요.

### OAuth 위에 네 가지가 얹혀요

| 더해진 것 | 하는 일 |
|---|---|
| `openid` 범위 | "로그인이에요"라고 알려요. 이 범위가 있어야 ID 토큰이 나와요 |
| **ID 토큰** | 로그인 결과를 적은 JWT. 읽는 쪽은 앱이에요 |
| **Discovery** | `/.well-known/openid-configuration`에 주소와 키 위치가 있어요 |
| **UserInfo** | 액세스 토큰으로 이름, 메일 같은 것을 더 물어요 |

```java src=OidcClient#client
@Bean ClientRegistrationRepository providers(
        @Value("${provider}") String issuer) {
    return new InMemoryClientRegistrationRepository(
            ClientRegistrations.fromIssuerLocation(issuer)   // 안내서를 읽어요
                    .registrationId("campus")
                    .clientId("library").clientSecret(SECRET)
                    .scope("openid", "profile")
                    .build());
}
@Bean SecurityFilterChain login(HttpSecurity http) throws Exception {
    return http.authorizeHttpRequests(a -> a.anyRequest().authenticated())
            .oauth2Login(o -> o.failureHandler((req, res, e) -> {
                res.setStatus(401);                          // 로그인 안 됨
                res.getWriter().print(code(e));
            }))
            .build();
}
```

발급자 주소 하나만 적었어요. 나머지는 안내서에서 읽어요. 비밀값은 실험이 켜질 때마다 새로 만들어요.

```text out=java/OidcClient part=1
제공자로 보낸 칸          값
response_type             code
scope                     openid profile
code_challenge_method     S256
state                     무작위 44글자
nonce                     무작위 43글자
code_challenge            무작위 43글자
```

`state`, `nonce`, PKCE를 코드에 안 적었는데 모두 나갔어요. 스프링이 저절로 만들고, 비밀값이 있는 앱에도 PKCE를 붙여요(7.1.3의 처음 값).

```mermaid
sequenceDiagram
    participant B as u1의 브라우저
    participant L as 도서관 웹(앱)
    participant P as 제공자
    L->>P: (켜질 때) 안내서를 읽음
    B->>L: 대학 로그인
    L-->>B: 제공자로(state, nonce, challenge)
    B->>P: 로그인, 허락
    P-->>B: 도서관으로(code, state)
    B->>L: code, state
    L->>P: code, verifier, 비밀값
    P-->>L: ID 토큰, 액세스 토큰
    L->>P: 키 목록(서명 확인용)
    L->>L: ID 토큰 확인
    L->>P: UserInfo(액세스 토큰)
    L->>L: sub가 같은가
    L-->>B: 도서관의 세션 쿠키
```

```java src=OidcClient#who
@GetMapping("/me")
Map<String, String> me(@AuthenticationPrincipal OidcUser who) {
    return Map.of("iss", who.getIssuer().toString(),
            "sub", who.getSubject(),
            "auth_time", who.getAuthenticatedAt() == null ? "없음" : "있음");
}
```

```text out=java/OidcClient part=2
돌아온 뒤                 도서관이 아는 것
iss                       안내서의 발급자와 같음
sub                       u1
auth_time                 있음
세션 번호                 바뀜
```

마지막에 남는 것은 **도서관 자신의 세션**이에요. 제공자의 세션과는 따로 살아서, 도서관에서 로그아웃해도 제공자에는 로그인되어 있어요([[AS-12부_갱신_회수_로그아웃#^as-46|46장]]). `auth_time`은 제공자에서 사람을 확인한 시각이에요. "방금 확인한 사람만" 받고 싶다면 `max_age`를 보내고 이 값을 우리가 견줘요.

### 쪽지는 여섯 군데를 봐요

제공자가 한 칸씩 비틀어 보내게 했어요.

```text out=java/OidcClient part=3
제공자가 비튼 것                    도서관의 답
비틀지 않음                         로그인됨
ID 토큰의 발급자                    401 invalid_id_token
ID 토큰을 받을 앱                   401 invalid_id_token
끝난 ID 토큰                        401 invalid_id_token
다른 로그인의 nonce                 401 invalid_nonce
다른 키로 서명(번호는 같음)         401 invalid_id_token
UserInfo의 sub                      401 invalid_user_info_response
```

![[as-32-2_쪽지_확인.svg]]

**정확히 말하면** `iss`는 끝의 `/` 하나까지 같아야 해요(MUST). `aud`에는 우리 `client_id`가 있어야 해요. 토큰을 제공자에게서 HTTPS로 직접 받았다면 서명 확인을 생략해도 된다는 예외가 표준에 있지만, 스프링은 그 경우에도 확인해요. 마지막 줄은 UserInfo의 사람이 바뀌치기되지 않았는지 보는 거예요. `sub`가 다르면 그 정보를 쓰면 안 돼요(MUST NOT).

### 돌아오는 길에서도 멈춰야 해요

```text out=java/OidcClient part=4
돌아오는 길에서                     도서관의 답
허락 화면에서 취소                  401 access_denied
남이 시작한 주소를 연 브라우저      401 authorization_request_not_found
같은 주소를 한 번 더                401 authorization_request_not_found
도서관의 세션이 끝난 뒤             401 authorization_request_not_found
```

| 답 | 화면에서는 |
|---|---|
| `access_denied` | "로그인을 취소했어요. 다른 방법으로 할까요?" |
| `authorization_request_not_found` | "로그인을 처음부터 다시 해 주세요" |
| `invalid_id_token` | 같은 화면 + 안으로는 **경보**. 정상 이용자는 만나지 않아요 |

> [!note]- 더 깊이: 스프링에서 nonce는 왜 43글자일까요
> 스프링은 원래 값을 세션에 두고 **해시한 값**을 보내요. ID 토큰에 돌아온 해시와 세션의 원래 값을 해시한 것을 견줘요. 주소나 토큰에서 nonce를 본 사람도 세션의 원래 값은 몰라요. 표준이 정한 모양은 아니고 스프링의 선택이에요.

### 일부러 깨 봐요: 액세스 토큰을 로그인 증거로 받아요

처음 질문의 서버예요. 이용자가 **다른 게임**에도 같은 제공자로 로그인했다고 해 봐요.

![[as-32-3_다른_앱의_토큰.svg]]

```java src=WrongProof#ways
/** 액세스 토큰을 받아 제공자에게 "누구 것인가요?"만 물어요. */
static String byAccessToken(String access) {
    var who = provider.caller().with(access).get("/userinfo");
    return who.status() == 200
            ? Trip.field(who.body(), "sub") + "로 로그인" : "거절";
}
/** ID 토큰을 받아 "우리 앱에 준 것인가요?"까지 봐요. */
static String byIdToken(String id) {
    try { return ours().decode(id).getSubject() + "로 로그인"; }
    catch (JwtValidationException e) { return "거절: 받을 앱이 다름"; }
    catch (JwtException e) { return "거절"; }
}
static JwtDecoder ours() {
    var d = NimbusJwtDecoder.withJwkSetUri(provider.url("/oauth2/jwks"))
            .build();
    d.setJwtValidator(new DelegatingOAuth2TokenValidator<>(List.of(
            new JwtTimestampValidator(Duration.ofSeconds(60)),
            new JwtIssuerValidator(provider.url("")),
            new JwtClaimValidator<List<String>>("aud",
                    aud -> aud != null && aud.contains("our-app")))));
    return d;
}
```

```text out=java/WrongProof
우리 서버가 받는 것           u1이 우리 앱에서        게임 회사가 가져와서
액세스 토큰(누구인지만)       u1로 로그인             u1로 로그인
ID 토큰(받을 앱까지)          u1로 로그인             거절: 받을 앱이 다름
```

**원인**: 제공자에게 "누구 것인가요?"만 묻고 "**어느 앱에 준 것인가요?**"를 안 물었어요. 액세스 토큰은 API가 읽을 값이라 앱이 판단할 근거가 적혀 있지 않아요.

**고친 뒤**: ID 토큰을 받아 `aud`를 봐요. 휴대전화 앱이라면 서버가 만든 nonce를 먼저 받아 로그인 요청에 넣게 하고, 돌아온 ID 토큰의 nonce까지 견줘요. 더 나은 길은 앱이 **인가 코드**를 서버에 보내고 서버가 직접 바꾸는 거예요.

**그래도 남는 위험**: ID 토큰을 주지 않는 제공자도 있어요. 그때는 "이 토큰을 받은 앱"을 알려 주는 제공자의 주소로 우리 앱인지 꼭 확인해요([[AS-9부_OIDC_본인확인_계정_연결#^as-35|35장]]).

### 무엇을 고를까요

| 상황 | 고를 것 | 까닭 |
|---|---|---|
| 제공자가 OIDC를 지원 | ID 토큰 + 스프링 `oauth2Login` | 확인할 것이 표준으로 정해져 있어요 |
| OAuth만 지원 | 프로필 주소 + 앱 확인 | 확인을 우리가 직접 만들어요 |
| 회사 안의 여러 웹 | 회사의 OIDC 제공자 하나 | 퇴사하면 한 곳에서 막혀요 |

> [!example] 실무에서 만나면
> "어제까지 되던 로그인이 전부 `invalid_id_token`이에요." 서버 시계가 1분 넘게 틀어졌거나, 제공자가 키를 바꿨는데 옛 키를 직접 적어 뒀거나, 발급자 주소가 바뀐 거예요. 스프링은 시계 차이를 60초까지 봐줘요. 키는 파일로 박지 말고 안내서의 `jwks_uri`에서 읽어요([[AS-10부_토큰_형식과_검증_정책#^as-38|38장]]).

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | ID 토큰의 `iss`, `aud`, `exp`, `nonce` 확인(MUST)과 UserInfo의 `sub` 일치(MUST): OIDC Core 3.1.3.7, 5.3.2 |
| **프레임워크 기본값** | state, nonce, PKCE를 저절로. 시계 오차 60초. ID 토큰은 RS256만. UserInfo가 있으면 물어보고 `sub`를 견줘요 |
| **이 책의 선택** | 발급자는 설정에 글자로 적어 두고 안내서와 견줘요. 로그인 뒤에는 우리 세션을 써요 |
| **여러분이 정할 것** | 제공자가 멈췄을 때의 화면, 다시 확인할 시간 |

### 한 장으로 정리하면

| 질문 | OpenID Connect |
|---|---|
| **나온 배경** | OAuth를 로그인에 쓰면서 회사마다 다르게, 때로는 위험하게 만들었어요 |
| **푸는 문제** | "누가 로그인했나"를 앱이 확인할 수 있게 해요 |
| **움직이는 방법** | 서명한 ID 토큰을 주고, 앱이 정해진 칸을 확인해요 |
| **장점** | 확인할 것과 주소가 표준이라 라이브러리에 맡길 수 있어요 |
| **단점과 한계** | 제공자가 멈추면 로그인도 멈춰요. 우리 회원이 누구인지는 따로 정해야 해요 |
| **맞는 때** | 소셜 로그인, 회사의 통합 로그인 |
| **맞지 않는 때** | 사람이 없는 서버끼리의 호출 |
| **대안과 맞바꿈** | SAML은 옛 회사 제품에 넓게 있지만 XML 서명이 까다롭고, 직접 로그인은 비밀번호를 우리가 지켜야 해요 |

### 스스로 확인하기

**핵심 세 문장**

1. ID 토큰은 앱이 읽는 로그인 증거이고, 액세스 토큰은 API가 읽는 열쇠예요.
2. 서명, 발급자, 받을 앱, 기한, nonce, UserInfo의 사람을 모두 봐요.
3. 제공자의 로그인과 우리 서비스의 세션은 따로 살아요.

**직접 풀어 보기**: 처음 질문에 답하고, 쓰는 제공자의 안내서 주소를 열어 `issuer` 값을 글자 그대로 적어 보세요. 다른 업무로는 [[AS_연습문제#^ex-32|연습문제 32]], 답은 [[AS_연습문제_해설#^sol-32|해설 32]].

**면접 질문**: "OAuth 2.0과 OIDC의 차이를 설명해 주세요." 꼬리 질문까지 [[AS_면접_질문#^iv-32|면접 질문 32]]에 있어요.

**이 장의 실습**: [[AS_실습_과제와_기록#^e01|E01]] 안내서와 설정 견주기, [[AS_실습_과제와_기록#^e04|E04]] 두 토큰을 제자리에 내기, [[AS_실습_과제와_기록#^e06|E06]] 따로 도는 로그인 앱

**다음 장으로**: 이제 `sub`를 믿을 수 있어요. 그런데 같은 사람이 카카오로도, 구글로도 들어오면 한 회원일까요, 두 회원일까요?

### 출처

- [OpenID Connect Core 1.0](https://openid.net/specs/openid-connect-core-1_0.html), [Discovery 1.0](https://openid.net/specs/openid-connect-discovery-1_0.html)
- [Spring OAuth 2.0 로그인](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/index.html), Spring Security 7.1.3 소스: `OidcIdTokenValidator`, `OidcUserService`
- 실행한 것: `ch32.OidcClient`, `ch32.WrongProof`. **증거의 수준**: 두 서버를 따로 켜고 진짜 HTTP로 실행. 두 서버 사이는 시험이라 HTTP예요. 확인한 날 2026-12-25

---

## 33장. 같은 이메일이면 같은 회원으로 합칠 수 있을까? ^as-33

**먼저 알면 좋은 것**: [[AS-9부_OIDC_본인확인_계정_연결#^as-32|32장]]의 `iss`와 `sub`, [[AS-2부_신뢰_경계와_개인정보_최소화#^as-06|06장]]의 다시 확인, [[AS-7부_사용자_지역_자원별_인가_모델#^as-27|27장]]의 확인과 변경 사이의 틈 · 이전 [[AS-9부_OIDC_본인확인_계정_연결#^as-32|32장]] · 다음 [[AS-9부_OIDC_본인확인_계정_연결#^as-34|34장]]

### 먼저 답부터

**저절로 합치면 안 돼요. 메일은 확인되지 않았을 수도 있고, 주인이 바뀌기도 해요. 로그인한 사람이 방금 한 번 더 확인하고 스스로 잇게 해요.**

![[as-33-1_네_규칙.svg]]

- 잇는 열쇠는 **발급자와 sub를 함께** 쓴 것이에요.
- 한 외부 계정은 **한 회원에만** 이어져요. DB의 고유 조건으로 지켜요.
- 떼기 전에 **들어올 방법이 하나는 남는지** 봐요.

### 먼저 예상해 보세요

> "이미 `u1@example.test`로 가입한 회원이 있네요. 합쳐 줄게요." 구글이 메일을 확인했다고(`email_verified=true`) 알려 줬다면 안전할까요?

**업무에 물어볼 것**: 이용자가 실수로 두 계정을 만들면 어떻게 돕나요? 포인트가 있는 두 계정을 합치면 누가 책임지나요? 로그인 방법을 모두 잃은 사람은 어떻게 돌아오나요?

**이번 장에서 바뀌는 것**: 로그인은 확인됐어요. **그 사람을 우리 회원 누구로 볼지**만 정해요.

### 번호표는 두 칸으로 읽어요

| 돌아온 값 | 우리 회원 |
|---|---|
| one의 17 | u1 |
| two의 17 | u2 |
| two의 88 | u1 |

`sub`의 17은 **그 제공자 안에서만** 한 사람이에요. 발급자를 빼고 17만 저장하면 남의 계정으로 들어가요.

```java src=Linking#schema
static final String SCHEMA = """
    CREATE TABLE account (
      uid      VARCHAR(40) PRIMARY KEY,       -- 우리가 만든 번호
      password BOOLEAN NOT NULL);             -- 비밀번호로도 들어오나
    CREATE TABLE external_id (
      issuer   VARCHAR(200) NOT NULL,
      subject  VARCHAR(255) NOT NULL,
      uid      VARCHAR(40) NOT NULL REFERENCES account,
      PRIMARY KEY (issuer, subject))          -- 밖의 계정 하나는 한 회원만
    """;
```

**정확히 말하면** OIDC에서 오래 믿을 수 있는 식별자는 `iss`와 `sub`를 합친 것뿐이에요. 메일, 이름, 전화번호를 그 자리에 쓰면 안 돼요(MUST NOT, Core 5.7). 어떤 제공자는 **앱마다 다른** `sub`를 줘요(pairwise). 앱을 새로 등록하거나 회사를 옮기면 같은 사람도 번호가 바뀌어요. 그 전에 옛 앱과 새 앱의 번호를 잇는 절차를 제공자에게 물어봐야 해요.

### 메일로 합치는 네 규칙을 돌려 봐요

```java src=MergeByEmail#rule
boolean merges(Member m, Proof p) {
    return m.email.equals(p.email()) && switch (this) {
        case SAME -> true;
        case VERIFIED -> p.verified();            // 제공자가 확인
        case BOTH -> p.verified() && m.checked;   // 우리도 확인
        case ASK -> false;                        // 로그인해서 직접 이어요
    };
}
```

```text out=java/MergeByEmail part=1
합치는 규칙                         같으면     확인되면   양쪽 확인    안 합침
u1이 다른 단추로 로그인             편함       편함       편함         한 번 더
메일을 확인 안 하는 제공자          뺏김       막힘       막힘         막힘
도둑이 u1 메일로 먼저 가입          뺏김       뺏김       막힘         막힘
회사 메일을 새 직원이 물려받음      뺏김       뺏김       뺏김         막힘
```

처음 질문의 답은 "**아니요**"예요. 구글이 확인한 것은 **지금** 그 메일을 읽을 수 있다는 것뿐이에요. 우리 쪽 회원이 그 메일의 주인이었는지, 그 메일이 물려받은 것은 아닌지는 몰라요. 셋째 줄은 도둑이 u1의 메일로 **먼저** 가입해 두고 기다리는 공격이에요. u1이 나중에 소셜로 들어오면 도둑이 아는 계정에 합쳐져요.

```text out=java/MergeByEmail part=2
이어 둔 뒤 다시 로그인                      누구로
제공자에서 메일을 바꾼 u1                   u1
다른 제공자의 같은 번호 17                  새 회원
```

메일이 바뀌어도 `iss`와 `sub`가 같으면 같은 회원이에요. 번호가 같아도 발급자가 다르면 다른 사람이에요.

합치지 않으면서 친절한 화면은 이렇게 써요. "이 메일로 가입한 적이 있어요. **그 방법으로 로그인한 뒤** 계정 설정에서 이어 주세요." 다만 이 말은 "이 메일이 가입돼 있다"를 알려 줘요. 제공자가 메일을 확인해 준 사람에게만 보여요([[AS-4부_비밀번호_다중_인증_계정_복구#^as-13|13장]]).

### 잇기는 로그인한 사람이 시작해요

![[as-33-2_잇는_차례.svg]]

```java src=Linking#start
@PostMapping("/links/start")
ResponseEntity<String> start(Authentication me, HttpSession session) {
    if (!fresh(me)) return answer(403, "need_reauth");   // 방금 확인했나
    String state = Trip.random();
    session.setAttribute("linking", state);              // 이 브라우저의 일
    return answer(200, state);
}
```

```text out=java/Linking part=1
최근 확인                                 답                      이어진 수
로그인하고 6분 뒤에 이으려 함             403 need_reauth         0건
비밀번호를 다시 확인하고                  200 linked              1건
```

6분 전에 로그인한 세션이라 거절됐어요. 자리를 비운 사이 남이 자기 계정을 이어 두면, 그 뒤로 **언제나** 들어올 수 있어요. 그래서 잇기는 비밀번호 변경만큼 중요한 일이에요.

```java src=Linking#finish
@GetMapping("/links/callback")
ResponseEntity<String> finish(@RequestParam String state,
        @RequestParam String code, Authentication me, HttpSession session) {
    Object mine = session.getAttribute("linking");
    session.removeAttribute("linking");                  // 한 번만
    if (binding && !state.equals(mine)) return answer(400, "not_started_here");
    Proof p = CHECKED.get(code);                         // 제공자 확인
    try {
        db.update("INSERT INTO external_id VALUES (?,?,?)",
                p.iss(), p.sub(), me.getName());
        return answer(200, "linked");
    } catch (DuplicateKeyException already) {            // 먼저 이은 사람이 있음
        String owner = db.queryForObject("SELECT uid FROM external_id"
                + " WHERE issuer=? AND subject=?",
                String.class, p.iss(), p.sub());
        return owner.equals(me.getName())
                ? answer(200, "linked") : answer(409, "conflict");
    }
}
```

```text out=java/Linking part=2
잇기                                      답                      이어진 수
u1이 1번 제공자의 17을                    200 linked              1건
u1이 같은 것을 한 번 더                   200 linked              1건
u2가 2번 제공자의 17을                    200 linked              2건
u2가 1번 제공자의 17을                    409 conflict            2건
  그래도 1번 제공자의 17은                u1의 것
```

넷째 줄에서 409가 나와도 주인은 그대로예요. 먼저 넣어 보고 DB가 막으면 주인을 확인해요. "있는지 보고 넣기"로 하면 두 요청이 동시에 "없네"를 볼 수 있어요([[AS-7부_사용자_지역_자원별_인가_모델#^as-27|27장]]). 화면에는 **누구의 것인지** 말하지 않고 "이미 다른 회원과 이어진 계정이에요"만 보여요.

### 일부러 깨 봐요: 돌아온 결과만 보고 이어요

```mermaid
sequenceDiagram
    participant T as 도둑
    participant S as 우리 서비스
    participant P as 제공자
    participant U as u1(로그인한 채)
    T->>S: 잇기 시작
    T->>P: 도둑의 계정으로 로그인
    P-->>T: 돌아갈 주소(열지 않음)
    T->>U: "이벤트예요!" 하고 그 주소를 보냄
    U->>S: 주소를 엶(u1의 쿠키가 붙음)
    S->>S: 지금 로그인한 u1에 도둑의 계정을 이음
```

```text out=java/Linking part=3
도둑이 자기 밖의 계정을 u1에게 이으려 함  답                      이어진 수
돌아온 결과만 봄                          200 linked              1건
시작한 브라우저인지 봄                    400 not_started_here    0건
```

**원인**: 서버가 "로그인한 사람"과 "제공자가 확인한 계정"만 봤어요. 둘 다 진짜예요. **같은 브라우저가 시작한 일인지**를 안 봤어요. 이제 도둑의 카카오로 u1의 회원에 들어가요.

**고친 뒤**: 시작할 때 만든 값을 세션에 두고 돌아왔을 때 견줘요. [[AS-8부_OAuth_권한_위임#^as-30|30장]]의 state와 같은 일이에요. 로그인 콜백과 잇기 콜백을 한 주소로 쓴다면 "이 거래는 잇기였나 로그인이었나"도 세션에 적어요.

**그래도 남는 위험**: u1의 브라우저 자체가 뚫렸다면 막지 못해요. 그래서 이어지면 **메일이나 푸시로 알리고**, 이어진 계정 목록을 보여 줘요.

### 마지막 문은 남겨 둬요

```java src=Linking#remove
@PostMapping("/links/remove")
ResponseEntity<String> remove(@RequestParam String iss, Authentication me) {
    if (!fresh(me)) return answer(403, "need_reauth");
    return tx.execute(t -> {
        boolean password = db.queryForObject("SELECT password FROM account"
                + " WHERE uid=?" + (locking ? " FOR UPDATE" : ""),
                Boolean.class, me.getName());            // 한 줄로 세워요
        int links = db.queryForObject("SELECT COUNT(*) FROM external_id"
                + " WHERE uid=?", Integer.class, me.getName());
        if (!password && links <= 1) return answer(409, "last_way_in");
        nap(100);                                        // 틈을 넓혀요(실험용)
        db.update("DELETE FROM external_id WHERE uid=? AND issuer=?",
                me.getName(), iss);
        return answer(200, "removed");
    });
}
```

```text out=java/Linking part=4
떼기(u3은 비밀번호가 없고 밖의 계정이 둘) 답                      이어진 수
그냥 셈: 둘을 동시에                      200, 200                0건
회원 줄을 잡고 셈: 둘을 동시에            200, 409                1건
남은 하나까지                             409 last_way_in         1건
```

![[as-33-3_둘을_동시에_떼기.svg]]

> [!note]- 더 깊이: 제공자 쪽에서 먼저 끊으면
> 이용자가 카카오의 설정 화면에서 우리 앱과의 연결을 끊을 수 있어요. 그러면 제공자는 우리에게 알려 주거나(웹훅, 서버 알림) 다음 로그인 때 다시 허락을 물어요. 우리 표의 줄을 바로 지우면 회원이 들어올 길을 잃어요. **줄은 남기고 "끊김"으로 표시**하고, 다른 로그인 방법을 만들도록 안내해요. 저장해 둔 제공자의 갱신 토큰은 지워요.

번호가 바뀌었거나 모든 방법을 잃은 회원의 복구는 로그인과 **같은 세기**여야 해요([[AS-4부_비밀번호_다중_인증_계정_복구#^as-15|15장]]). 상담원이 이름과 생일만 듣고 이어 주면 그 창구가 가장 약한 문이 돼요. 복구하면 기존 세션을 모두 끊고, 옛 연락처로도 알리고, 큰일(포인트 이동, 탈퇴)은 하루쯤 미뤄요.

### 무엇을 고를까요

| 상황 | 고를 것 | 까닭 |
|---|---|---|
| 새 소셜 로그인, 같은 메일의 회원이 있음 | 새 회원으로 두고 잇기를 안내 | 잘못 합친 것은 되돌리기 어려워요 |
| 회사 통합 로그인 | 회사가 관리하는 직원 번호로 미리 잇기 | 메일이 아니라 회사가 책임지는 번호예요 |
| 두 회원을 하나로 합치기 | 두 계정에 모두 로그인한 뒤 | 대여 기록과 소속의 주인이 바뀌는 일이에요([[AS-15부_애플리케이션과_데이터_보호#^as-59\|59장]]) |

> [!example] 실무에서 만나면
> "카카오로 가입했는데 구글로 들어가니 대여 기록이 없대요." 두 회원이 된 거예요. 상담에서 바로 합쳐 주지 말고, 카카오로 로그인해 잇게 안내하세요. 이런 문의가 많다면 로그인 화면에 "지난번에 쓴 방법"을 **그 기기에만** 표시하면 줄어요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | `iss`+`sub`만 안정된 식별자, 메일은 쓰면 안 됨(MUST NOT): OIDC Core 5.7. 구글도 문서에서 메일을 고유 키로 쓰지 말라고 해요 |
| **프레임워크 기본값** | 스프링은 `sub`로 된 이용자를 만들 뿐, 우리 회원과 잇는 일은 하지 않아요 |
| **이 책의 선택** | 저절로 합치지 않아요. 잇기와 떼기는 5분 안의 재확인 |
| **여러분이 정할 것** | 두 회원 합치기를 해 줄지, 복구 창구의 확인 방법, 알림 |

### 한 장으로 정리하면

| 질문 | 계정 잇기 |
|---|---|
| **나온 배경** | 한 사람이 여러 제공자로 들어와요 |
| **푸는 문제** | 밖의 번호를 우리 회원 하나로 모아요 |
| **움직이는 방법** | 로그인하고, 다시 확인하고, 제공자에서 확인받은 번호를 고유 조건 아래 넣어요 |
| **장점** | 메일이 바뀌어도, 제공자가 늘어도 회원이 그대로예요 |
| **단점과 한계** | 한 단계가 늘어요. 이미 갈라진 두 회원은 따로 합쳐야 해요 |
| **맞는 때** | 로그인 방법이 둘 이상인 서비스 |
| **맞지 않는 때** | 로그인 방법이 하나뿐이고 바꿀 일이 없을 때 |
| **대안과 맞바꿈** | 메일로 합치기는 편하지만 그 메일의 역사까지 믿는 거예요 |

### 스스로 확인하기

**핵심 세 문장**

1. 확인된 메일도 "우리 회원과 같은 사람"의 증거는 아니에요.
2. 잇기는 로그인한 사람이, 방금 확인하고, 같은 브라우저에서 끝내요.
3. 뗄 때는 회원 줄을 잡고 세어서 마지막 방법을 지켜요.

**직접 풀어 보기**: 여러분 서비스의 "소셜 로그인" 표에 고유 조건이 있는지, 발급자 칸이 있는지 보세요. 다른 업무로는 [[AS_연습문제#^ex-33|연습문제 33]], 답은 [[AS_연습문제_해설#^sol-33|해설 33]].

**면접 질문**: "소셜 로그인 사용자의 이메일이 기존 회원과 같으면 어떻게 처리하시겠습니까?" 꼬리 질문까지 [[AS_면접_질문#^iv-33|면접 질문 33]]에 있어요.

**이 장의 실습**: [[AS_실습_과제와_기록#^b02|B02]] 재확인 없는 연결, [[AS_실습_과제와_기록#^b03|B03]] 같은 것을 다시, [[AS_실습_과제와_기록#^b04|B04]] 다른 제공자의 같은 번호, [[AS_실습_과제와_기록#^b05|B05]] 이미 이어진 계정, [[AS_실습_과제와_기록#^b06|B06]] 마지막 방법과 복구

**다음 장으로**: 그럼 "정말 이 사람"을 확인해 주는 PASS를 쓰면 메일 문제가 다 풀리지 않을까요?

### 출처

- [OIDC Core 5.7절, 8.1절](https://openid.net/specs/openid-connect-core-1_0.html), [구글 OpenID Connect](https://developers.google.com/identity/openid-connect/openid-connect), [OWASP 인증](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html)
- 실행한 것: `ch33.MergeByEmail`, `ch33.Linking`, 기준 파일 `identity.py`. **증거의 수준**: 로컬 웹과 H2에서 실행. 제공자의 확인은 끝난 것으로 두고 뒤쪽만 시험했어요. 확인한 날 2026-12-25

---

## 34장. PASS 본인확인·CI·DI와 서비스 로그인의 차이는 무엇일까? ^as-34

**먼저 알면 좋은 것**: [[AS-1부_한_번의_요청으로_이해하는_인증과_인가#^as-01|01장]]의 본인확인과 인증, [[AS-2부_신뢰_경계와_개인정보_최소화#^as-04|04장]]의 목적표 · 이전 [[AS-9부_OIDC_본인확인_계정_연결#^as-33|33장]] · 다음 [[AS-9부_OIDC_본인확인_계정_연결#^as-35|35장]]

### 먼저 답부터

**본인확인은 "이 사람이 실제로 그 사람인가"를 확인하는 일이고, 로그인은 "돌아온 사람이 우리 회원인가"를 확인하는 일이에요. 본인확인 결과인 CI와 DI는 회원 번호도, 비밀번호도 아니에요.**

![[as-34-1_네_일.svg]]

- **CI**는 여러 서비스에서 **같은** 값, **DI**는 사이트마다 **다른** 값이에요.
- 회원의 열쇠는 **우리가 만든 번호**를 써요.
- 무엇을 받을 수 있고 무엇에 쓸 수 있는지는 **계약과 법**이 정해요.

### 먼저 예상해 보세요

> "CI는 전 국민에게 하나씩 있고 안 바뀌니까 회원 번호로 딱이네요." 회원표의 첫 칸을 CI로 만들면 무엇이 불편하고 무엇이 위험할까요?

**업무에 물어볼 것**: 왜 본인확인이 필요한가요(나이, 결제, 1인 1계정)? 확인한 결과를 얼마나 오래 믿나요? 휴대전화가 없는 이용자는요?

**이번 장에서 바뀌는 것**: 제공자가 하나 더 있는 것처럼 보이지만, **로그인을 대신하지 않는** 제공자예요.

### 누가 누구에게 무엇을 주나요

```mermaid
sequenceDiagram
    participant U as 이용자
    participant S as 우리 서비스(이용기관)
    participant M as 중개 회사(있을 수도)
    participant K as 본인확인기관
    U->>S: 가입하면서 본인확인
    S->>M: 거래 번호를 만들어 요청
    M->>K: 요청
    K-->>U: 확인 화면(휴대전화 앱 등)
    U->>K: 확인
    K-->>M: 결과
    M-->>S: 암호화한 결과(이름, 생일, CI, DI 등 계약한 항목)
    S->>S: 내가 시작한 거래인가, 한 번만인가
    S->>S: 우리 회원에 "확인함"을 적음
    S-->>U: 로그인은 따로
```

| 이름 | 뜻(KISA 용어 풀이) |
|---|---|
| **본인확인기관** | 법에 따라 지정받아 주민등록번호 대체 수단을 제공하는 곳 |
| **이용기관** | 본인확인서비스를 이용하는 곳. 우리 서비스예요 |
| **CI(연계정보)** | 서비스들 사이의 연계를 위해 기관이 주민등록번호와 공유 비밀로 만든 값 |
| **DI(중복가입 방지정보)** | 한 웹사이트의 중복 가입을 확인하려고, 거기에 **웹사이트 번호**를 더해 만든 값 |

**정확히 말하면** 중개 회사를 거치는지, 어떤 항목이 오는지, 어떻게 암호화하는지는 계약마다 달라요. 이 책은 계약 문서를 보지 못했으니 `계약 확인 필요`로 남겨요. "PASS로 했다"는 말도 부족해요. 그 이름으로 휴대전화 본인확인과 인증서(전자서명) 서비스가 함께 있어서, 우리가 산 것이 무엇인지부터 봐야 해요.

카카오 로그인으로 CI를 받을 수도 있지만, 카카오 문서는 이렇게 못 박아요. "카카오는 본인인증기관이 아니므로 카카오계정의 연계정보로 서비스의 본인 인증을 대신할 수 없음."

### 같은 값이 어디까지 통하는지 세어 봐요

진짜 만드는 방법은 공개되지 않았어요. **재료가 무엇인지**만 흉내 냈어요.

```python src=34_identity.py#make
def ci(person, site):
    return mix(SHARED, person['주민번호'])               # 사이트가 안 들어가요

def di(person, site):
    return mix(SHARED, person['주민번호'], site)         # 사이트가 들어가요

def sub(person, site):
    return mix(APP[site], person['제공자 회원'])         # 앱마다 다른 제공자

def phone(person, site):
    return person['전화']

def inside(person, site):
    return ID.setdefault((person['이름'], site), secrets.token_hex(8))
```

```text out=models/34_identity part=1
p1을 가리키는 값        이웃 서비스와   번호를 바꾸면   남이 물려받나
연계정보(CI)            같음            같음            아님
중복가입 방지정보(DI)   다름            같음            아님
제공자의 sub            다름            같음            아님
전화번호                같음            다름            물려받음
우리가 만든 번호        다름            같음            아님
```

![[as-34-2_어디까지_같나.svg]]

CI의 "이웃에서도 같음"은 **쓸모이자 위험**이에요. 온라인과 매장 회원을 잇는 데 쓰라고 만든 값이라, 새면 여러 회사의 회원표를 한 사람으로 이을 수 있어요.

### 일부러 깨 봐요: CI를 회원 번호로 써요

```text out=models/34_identity part=2
회원표 두 개가 함께 새면        이어지는 사람
CI를 회원 번호로 씀             3명 / 3명
DI를 회원 번호로 씀             0명 / 3명
우리가 만든 번호, CI는 따로     0명 / 3명
```

**원인**: 회원 번호는 대여, 결제, 로그, 분석, 주소창까지 **어디에나** 퍼지는 값이에요. 거기에 다른 회사와 이어지는 값을 썼어요. 불편함도 커요. 본인확인을 안 한 회원에게는 번호를 줄 수 없고, 휴대전화가 없는 사람이나 국내 번호가 없는 외국인은 가입하지 못해요.

**고친 뒤**: 회원 번호는 우리가 무작위로 만들고, CI는 **따로 떼어** 암호화해 둬요.

```sql
CREATE TABLE identity_check (       -- 회원표와 다른 권한, 다른 키
  uid        VARCHAR(40) PRIMARY KEY REFERENCES member,
  ci_lookup  BINARY(32) UNIQUE,     -- 견줄 때: 비밀 키로 만든 HMAC
  ci_sealed  VARBINARY(512),        -- 꺼내야 한다면: 암호화한 값
  checked_at TIMESTAMP NOT NULL,    -- 언제 확인했나
  purpose    VARCHAR(40) NOT NULL   -- 무엇 때문에 받았나
);
```

이 표는 설계 예시이고 실험하지는 않았어요. 견주기만 하면 되는 업무라면 `ci_sealed`는 아예 두지 않는 쪽이 나아요. HMAC과 암호화는 [[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-09|09장]], 키 보관은 [[AS-15부_애플리케이션과_데이터_보호#^as-58|58장]]에서 봐요.

**그래도 남는 위험**: 떼어 둔 표가 새면 회원과 CI가 이어져요. 정보통신망법 제23조의6은 연계정보를 **주민등록번호와 분리해 보관·관리**하고 안전조치를 하도록 정했어요. 적용 범위와 지금의 고시는 법률 검토를 받으세요.

### 본인확인으로 로그인을 대신하면 안 되나요

| | 본인확인 | 로그인 |
|---|---|---|
| 확인하는 것 | 실제 사람 | 등록해 둔 증거를 가진 사람 |
| 얼마나 자주 | 가입, 나이 확인, 복구 때 가끔 | 올 때마다 |
| 돈 | 건마다 비용이 들 수 있어요(계약 확인 필요) | 거의 안 들어요 |
| 번호를 바꾸면 | 새 번호로 다시 확인 | 상관없어요 |
| 이용자가 원하면 | 이름을 숨길 수 없어요 | 별명으로도 돼요 |

비밀번호를 잃은 사람의 **복구**에는 좋은 근거가 돼요. 단, 통신사 명의가 도용됐을 때를 생각해 알림과 유예를 함께 둬요([[AS-9부_OIDC_본인확인_계정_연결#^as-33|33장]]).

> [!note]- 더 깊이: 돌아온 결과를 화면에서 받지 마세요
> 본인확인 창이 닫히며 브라우저가 이름과 생일을 우리 서버에 **보내는** 구조라면 누구나 고칠 수 있어요. 서버가 거래 번호로 결과를 **직접 받아 와야** 해요. 거래는 이 세션이 시작한 것이어야 하고, 한 번만 쓰고, 몇 분 안에 끝나야 해요. [[AS-8부_OAuth_권한_위임#^as-30|30장]]에서 state가 하던 일과 똑같아요.

### 무엇을 고를까요

| 업무 | 필요한 확인 | 저장할 것 |
|---|---|---|
| 자전거 대여, 별명으로 충분 | 로그인만 | 없음 |
| 만 14세 이상만 | 나이 확인 | "확인함"과 날짜. 생일은 필요할 때만 |
| 한 사람 한 계정 | 본인확인 + DI | DI(또는 DI의 HMAC) |
| 매장 회원과 온라인 회원 잇기 | 본인확인 + CI | 떼어 둔 CI, 목적과 동의 |

> [!example] 실무에서 만나면
> "분석 팀에서 CI가 든 표를 달래요. 광고사와 맞춰 보려고요." 받은 목적과 다른 쓰임이에요. [[AS-2부_신뢰_경계와_개인정보_최소화#^as-04|04장]]의 목적표에 없다면 줄 수 없어요. 회원 번호로 충분한지 먼저 묻고, 밖으로 나가는 자료라면 개인정보 담당자와 법률 검토를 거쳐요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | 국내 법과 고시: 본인확인기관의 지정(정보통신망법 제23조의3), 연계정보의 안전조치(제23조의6). KISA가 이용기관용 안내서와 연동 규격을 내요 |
| **프레임워크 기본값** | 없어요. 스프링에는 국내 본인확인 기능이 없어요 |
| **이 책의 선택** | 대여에는 본인확인을 요구하지 않아요. 필요한 업무가 생기면 회원표와 떼어 저장해요 |
| **여러분이 정할 것** | 받을 항목과 목적, 보관 기간, 확인이 안 되는 이용자의 다른 길. **계약 확인 필요** |

### 한 장으로 정리하면

| 질문 | 본인확인과 CI·DI |
|---|---|
| **나온 배경** | 주민등록번호를 받지 않고 실제 사람을 확인해야 했어요 |
| **푸는 문제** | 나이, 1인 1계정, 온·오프라인 회원 연결 |
| **움직이는 방법** | 지정받은 기관이 확인하고, 되돌릴 수 없는 값을 줘요 |
| **장점** | 주민등록번호를 저장하지 않아요 |
| **단점과 한계** | CI는 새면 여러 회사가 이어져요. 확인이 안 되는 사람이 있어요 |
| **맞는 때** | 법이나 업무가 실제 사람을 요구할 때 |
| **맞지 않는 때** | "회원이 맞는지"만 알면 될 때 |
| **대안과 맞바꿈** | 메일이나 전화 소유 확인은 가볍지만 실제 사람인지는 모르고, 신분증 확인은 세지만 다룰 정보가 늘어요 |

### 스스로 확인하기

**핵심 세 문장**

1. 본인확인은 실제 사람을, 로그인은 우리 회원을 확인해요.
2. CI는 서비스 사이에서 같고 DI는 사이트마다 달라요.
3. 회원의 열쇠는 우리가 만든 번호이고, CI는 떼어서 목적과 함께 둬요.

**직접 풀어 보기**: 처음 질문에 불편함 둘, 위험 하나로 답해 보세요. 다른 업무로는 [[AS_연습문제#^ex-34|연습문제 34]], 답은 [[AS_연습문제_해설#^sol-34|해설 34]].

**면접 질문**: "본인인증과 로그인은 무엇이 다른가요?" 꼬리 질문까지 [[AS_면접_질문#^iv-34|면접 질문 34]]에 있어요.

**이 장의 실습**: [[AS_실습_과제와_기록#^b01|B01]] 사람을 가리키는 값 다섯 가지 구분하기

**다음 장으로**: 카카오, 네이버, 구글이 주는 값의 모양이 조금씩 달라요. 하나의 코드로 다룰 수 있을까요?

### 출처

- [KISA 본인확인 용어](https://identity.kisa.or.kr/web/main/contents/M010-05), [KISA 본인확인·연계정보 자료실](https://www.kisa.or.kr/2060308)
- 정보통신망법 제23조의6: 조문을 옮긴 [IT위키 사본](https://www.itwiki.kr/w/%EC%A0%95%EB%B3%B4%ED%86%B5%EC%8B%A0%EB%A7%9D_%EC%9D%B4%EC%9A%A9%EC%B4%89%EC%A7%84_%EB%B0%8F_%EC%A0%95%EB%B3%B4%EB%B3%B4%ED%98%B8_%EB%93%B1%EC%97%90_%EA%B4%80%ED%95%9C_%EB%B2%95%EB%A5%A0_%EC%A0%9C23%EC%A1%B0%EC%9D%986)에서 읽음. [국가법령정보센터](https://www.law.go.kr/법령/정보통신망이용촉진및정보보호등에관한법률)는 본문이 열리지 않아 원문을 직접 보지 못함. 쓰기 전에 지금 조문을 다시 확인하세요
- [카카오 로그인 활용하기](https://developers.kakao.com/docs/latest/kakaologin/utilize), [PASS 앱 소개(본인확인과 PASS 인증서를 따로 적음)](https://apps.apple.com/kr/app/pass-by-u/id1147394645)
- 실행한 것: `models/34_identity`. **증거의 수준**: 지어낸 값으로 한 계산. 실제 본인확인 연동은 **하지 않았고** 연동 규격 문서도 보지 못했어요. 법 조문은 사본으로 확인했으니 원문을 다시 보세요. 확인한 날 2026-12-25

---

## 35장. 카카오·네이버·구글 로그인을 같은 모듈로 묶을 수 있을까? ^as-35

**먼저 알면 좋은 것**: [[AS-9부_OIDC_본인확인_계정_연결#^as-32|32장]]의 확인 여섯 가지, [[AS-9부_OIDC_본인확인_계정_연결#^as-33|33장]]의 이어 주는 표 · 이전 [[AS-9부_OIDC_본인확인_계정_연결#^as-34|34장]] · 다음 [[AS-10부_토큰_형식과_검증_정책#^as-36|36장]]

### 먼저 답부터

**업무 코드가 아는 것은 하나로 묶고, 확인하는 방법은 제공자마다 따로 둬요. "발급자, 번호, 메일 상태"로 바꾸는 곳이 어댑터예요.**

![[as-35-1_어댑터.svg]]

- 겉모양이 같아도 **번호의 범위, 메일의 뜻, 끊는 방법**이 달라요.
- 모르는 것은 "**모름**"이라고 적어요. 좋은 쪽으로 채우지 않아요.
- 새 제공자는 **같은 시험**을 통과해야 붙여요.

### 먼저 예상해 보세요

> 제공자 셋을 `if (provider.equals("kakao"))`로 나눠 처리하고 있어요. 네 번째 제공자를 더하면서 `if` 하나를 빠뜨렸어요. 오류가 날까요?

**업무에 물어볼 것**: 제공자 하나가 로그인을 막으면 그 회원은 어떻게 하나요? 제공자의 정책이 바뀐 것을 누가 알아차리나요?

**이번 장에서 바뀌는 것**: 제공자가 하나에서 셋으로 늘어요. **우리 표와 규칙은 그대로**예요.

### 겉은 같은 단추, 속은 다른 약속이에요

공개 문서에서 본 것을 같은 칸으로 적었어요. 빈칸은 추측으로 채우지 않았어요.

| 볼 것 | 카카오 | 구글 | 애플 | 네이버 |
|---|---|---|---|---|
| ID 토큰(OIDC) | 설정에서 켜면 | 줘요 | 줘요 | 확인 필요 |
| 번호의 범위 | **앱마다** 달라요 | 구글 계정 전체에서 하나, 다시 안 써요 | **개발 팀**의 앱끼리 같아요 | 확인 필요 |
| 메일 | 인증 여부와 유효 여부를 줘요. 허락해야 와요 | `email_verified`를 줘요 | 숨긴 전달 주소일 수 있고, 없는 계정도 있어요 | 확인 필요 |
| 이름 | 허락해야 와요 | 범위에 따라 | **처음 한 번**만 와요 | 확인 필요 |
| 연결 끊기 | `unlink`: 허락 철회와 토큰 폐기 | 토큰 취소 | `auth/revoke`, 유효한 토큰 필요 | 확인 필요 |
| 저쪽에서 끊으면 | 웹훅 | 문서에서 확인하지 않음 | 서명한 서버 알림 | 확인 필요 |

네이버 개발자 문서는 이 책을 쓴 환경에서 열리지 않아 **직접 확인하지 못했어요.** 붙이기 전에 위의 여섯 칸을 문서에서 찾아 채우세요. 다른 칸도 바뀔 수 있으니 붙이는 날 다시 봐요.

**정확히 말하면** 번호의 범위가 가장 비싼 차이예요. 카카오 앱을 새로 만들어 갈아타면 모든 회원의 번호가 바뀌어요. 회사가 앱을 하나 더 만들 때, 서비스를 팔거나 합칠 때 꼭 떠올려야 해요.

### 업무 코드에는 셋만 넘겨요

```java src=Adapters#contract
/** 업무 쪽이 아는 것은 이 셋뿐이에요. 제공자 이름은 나오지 않아요. */
record Person(String iss, String sub, Mail mail) { }
enum Mail { 확인됨, 확인_안됨, 모름, 없음 }

interface Social {
    /** 돌아온 답을 확인하고 사람을 알려 줘요. 확인 못 하면 Refused. */
    Person who(Map<String, Object> answer);
    /** 제공자에게 연결을 끊어 달라고 해요. 끊겼는지 알려 줘요. */
    boolean unlink(String sub);
}
```

```java src=Adapters#oidc
/** ID 토큰을 주는 제공자. 이름과 확인 방법만 다르고 나머지는 같아요. */
record Oidc(String iss, String client) implements Social {
    public Person who(Map<String, Object> a) {
        if (a.containsKey("error")) throw new Refused("취소");
        if (!iss.equals(a.get("iss"))) throw new Refused("발급자가 다름");
        if (!client.equals(a.get("aud"))) throw new Refused("받을 앱이 다름");
        Object ok = a.get("email_verified");
        return new Person(iss, (String) a.get("sub"),
                a.get("email") == null ? Mail.없음 : ok == null ? Mail.모름
                : ok.equals(true) ? Mail.확인됨 : Mail.확인_안됨);
    }
    public boolean unlink(String sub) { return true; }
}
```

```java src=Adapters#profile
/** 프로필 주소만 주는 제공자. 토큰이 우리 앱 것인지 따로 봐요. */
record Profile(String iss, String client) implements Social {
    public Person who(Map<String, Object> a) {
        if (a.containsKey("error")) throw new Refused("취소");
        if (!client.equals(a.get("token_app")))
            throw new Refused("받을 앱이 다름");
        var in = (Map<?, ?>) a.get("response");        // 한 겹 안에 있어요
        return new Person(iss, String.valueOf(in.get("id")),
                in.get("email") == null ? Mail.없음 : Mail.모름);
    }
    public boolean unlink(String sub) { return true; }
}
```

```text out=java/Adapters part=1
돌아온 답                   1번(ID 토큰)              2번(프로필만)
제대로 온 답                17, 메일 확인됨           9017, 메일 모름
다른 앱이 받은 답           거절: 받을 앱이 다름      거절: 받을 앱이 다름
취소                        거절: 취소                거절: 취소
```

ID 토큰이 없는 2번 제공자는 `aud`가 없으니, 토큰을 받은 앱을 **따로 물어서** 견줘요. [[AS-9부_OIDC_본인확인_계정_연결#^as-32|32장]]의 게임 공격을 막는 자리예요. 메일은 왔지만 확인됐는지 알려 주지 않아 "모름"이에요.

```mermaid
flowchart LR
    B[로그인 단추] --> R{등록한 제공자인가}
    R -->|1번| A1[OIDC 어댑터]
    R -->|2번| A2[프로필 어댑터]
    R -->|모르는 이름| X[거절]
    A1 --> P["발급자, 번호, 메일 상태"]
    A2 --> P
    P --> L[(이어 주는 표)]
    L --> M[우리 회원과 세션]
```

### 일부러 깨 봐요: 제공자 차이를 if로 풀어요

```java src=Adapters#tangled
/** 제공자 차이를 if로 푼 코드. 새 제공자는 맨 아래로 흘러가요. */
static Person tangled(String provider, Map<String, Object> a) {
    if (provider.equals("one") && !"app-1".equals(a.get("aud")))
        throw new Refused("받을 앱이 다름");
    if (provider.equals("two")) {
        var in = (Map<?, ?>) a.get("response");
        return new Person(provider, String.valueOf(in.get("id")), Mail.모름);
    }
    return new Person(provider, (String) a.get("sub"),
            Boolean.FALSE.equals(a.get("email_verified"))
                    ? Mail.확인_안됨 : Mail.확인됨);     // 칸이 없으면?
}
```

```text out=java/Adapters part=2
3번 제공자를 더한 날        if로 푼 코드              같은 계약
제대로 온 답(메일 없음)     17, 메일 확인됨           17, 메일 없음
다른 앱이 받은 답           17, 메일 확인됨           거절: 받을 앱이 다름
취소                        null, 메일 확인됨         거절: 취소
```

![[as-35-2_새_제공자를_더한_날.svg]]

처음 질문의 답은 "**오류가 안 나요**"예요. 그래서 위험해요. 새 제공자의 답은 모든 `if`를 지나 맨 아래로 흘러갔고, 거기서 **가장 너그럽게** 처리됐어요.

**원인**: 차이가 코드 여기저기에 흩어져 있어 "빠뜨렸다"를 알려 줄 곳이 없어요. `email_verified` 칸이 **없는 것**을 "거짓이 아님"으로 읽은 것도 문제예요.

**고친 뒤**: 어댑터를 만들지 않으면 **컴파일이 안 되게** 해요. 그리고 모든 어댑터에 같은 시험을 돌려요: 제대로 온 답, 다른 앱의 답, 취소, 메일 없음, 연결 끊기 실패.

**그래도 남는 위험**: 제공자가 답의 모양을 바꾸면 시험은 통과해도 진짜 로그인이 깨져요. 제공자마다 로그인 성공률을 따로 세어 갑자기 떨어지면 알려요([[AS-16부_보안_운영과_장애_대응#^as-60|60장]]).

### 묶지 말아야 할 것도 있어요

| 한 모듈로 묶기 | 제공자마다 따로 두기 |
|---|---|
| state, nonce, PKCE, 세션 만들기 | 안내서와 키, 앱 번호, 비밀값 |
| 발급자와 번호로 회원 찾기 | 답의 모양, 메일의 뜻 |
| 잇기와 떼기의 규칙 | 연결 끊기 요청, 알림 받기 |
| 실패 화면과 기록 | 허락 항목의 심사와 화면 규칙 |

탈퇴할 때는 우리 표를 지우는 일과 제공자에게 끊어 달라는 일이 **따로 실패**할 수 있어요. 끊기 요청을 "해야 할 일"로 적어 두고 될 때까지 다시 해요([[AS-15부_애플리케이션과_데이터_보호#^as-59|59장]]). 애플처럼 유효한 토큰이 있어야 끊을 수 있는 곳은, 끊을 때까지 토큰을 지우면 안 돼요.

> [!note]- 더 깊이: 스프링에서는 어디가 어댑터 자리일까요
> `oauth2Login`에 제공자를 여러 개 등록하면 OIDC인 것은 `OidcUserService`가, 아닌 것은 `OAuth2UserService`가 맡아요. OIDC가 아닌 제공자는 `user-name-attribute`로 번호가 어느 칸에 있는지 알려 줘야 해요. 한 겹 안에 들어 있다면 `OAuth2UserService`를 감싸 꺼내요. 두 길의 끝에서 `발급자, 번호, 메일 상태`로 바꾸면 그 뒤의 코드는 같아져요. 스프링에는 구글, 깃허브 같은 몇 곳의 설정만 들어 있고 카카오와 네이버는 직접 적어요.

### 무엇을 고를까요

| 상황 | 고를 것 | 까닭 |
|---|---|---|
| 제공자 하나, OIDC | 스프링 설정만 | 어댑터가 할 일이 없어요 |
| 둘에서 넷 | 위의 계약과 어댑터 | 다른 점이 한곳에 모여요 |
| 회사마다 자기 로그인을 붙임 | 로그인 중개 서버(Keycloak 같은 제품이나 서비스) | 우리 앱은 발급자 하나만 알면 돼요. 대신 그 서버가 멈추면 모두 멈춰요 |

> [!example] 실무에서 만나면
> "애플 로그인만 이름이 비어 있어요." 애플은 이름과 메일을 **처음 만들 때만** 줘요. 그때 저장에 실패하면 다시는 안 와요. 받은 즉시 저장하고, 비어 있으면 가입 화면에서 직접 묻게 하세요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | OIDC는 확인 방법을 정하지만 메일을 얼마나 확인했는지, 번호를 앱마다 다르게 줄지는 제공자에게 맡겨요 |
| **프레임워크 기본값** | 스프링은 OIDC와 OAuth 로그인을 다른 서비스로 처리해요. 우리 회원과 잇는 표는 없어요 |
| **이 책의 선택** | 공통 모양은 셋(발급자, 번호, 메일 상태). 이용자가 준 이름은 열쇠로 쓰지 않아요 |
| **여러분이 정할 것** | 붙일 제공자, 위 표의 빈칸, 제공자가 멈췄을 때의 다른 로그인 방법 |

### 한 장으로 정리하면

| 질문 | 제공자 어댑터 |
|---|---|
| **나온 배경** | 단추는 비슷한데 제공자마다 주는 값과 약속이 달라요 |
| **푸는 문제** | 차이가 업무 코드로 번지지 않게 해요 |
| **움직이는 방법** | 제공자의 답을 확인하고 같은 모양으로 바꿔 넘겨요 |
| **장점** | 새 제공자를 더해도 표와 규칙이 그대로예요 |
| **단점과 한계** | 제공자만의 좋은 기능이 가려져요. 억지로 다 묶으면 빈칸투성이가 돼요 |
| **맞는 때** | 제공자가 둘 이상이거나 늘 예정일 때 |
| **맞지 않는 때** | 하나뿐일 때 |
| **대안과 맞바꿈** | 로그인 중개 서버는 앱이 단순해지지만 새로 지켜야 할 큰 서버가 생겨요 |

### 스스로 확인하기

**핵심 세 문장**

1. 업무 코드에는 발급자, 번호, 메일 상태만 넘겨요.
2. 번호의 범위가 다르니 앱을 새로 만들기 전에 옮길 방법부터 확인해요.
3. 모르는 값은 "모름"으로 두고, 모든 어댑터에 같은 시험을 돌려요.

**직접 풀어 보기**: 위의 비교표에서 네이버의 여섯 칸을 직접 채워 보고, 본 날짜와 주소를 적으세요. 다른 업무로는 [[AS_연습문제#^ex-35|연습문제 35]], 답은 [[AS_연습문제_해설#^sol-35|해설 35]].

**면접 질문**: "소셜 로그인 제공자를 추가하기 쉬운 구조를 설명해 주세요." 꼬리 질문까지 [[AS_면접_질문#^iv-35|면접 질문 35]]에 있어요.

**이 장의 실습**: 카드는 없어요. `./run ch35.Adapters`에서 "메일은 왔지만 확인 여부가 없는" 새 제공자를 더해 두 코드의 답을 견줘 보세요.

**다음 장으로**: 지금까지 토큰을 "확인했다"고만 말했어요. 토큰 안에는 정확히 무엇이 있고, 무엇을 봐야 확인한 걸까요?

### 출처

- [카카오 로그인 이해하기](https://developers.kakao.com/docs/ko/kakaologin/common), [구글 OpenID Connect](https://developers.google.com/identity/openid-connect/openid-connect), [애플 로그인(WWDC22)](https://developer.apple.com/videos/play/wwdc2022/10122/)
- [Spring OAuth 2.0 로그인 설정](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/core.html)
- 실행한 것: `ch35.Adapters`. **증거의 수준**: 공개 문서의 칸 이름을 본떠 지어낸 답으로 실행. 실제 제공자에는 연결하지 않았어요. 네이버 문서는 보지 못했어요. 확인한 날 2026-12-25

---
