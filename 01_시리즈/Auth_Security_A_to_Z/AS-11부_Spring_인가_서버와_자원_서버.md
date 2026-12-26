---
tags: [java, spring, security, oauth]
---
# 11부. Spring 인가 서버와 자원 서버 ^part-11

이전: [[AS-10부_토큰_형식과_검증_정책|10부]] · [[AS_학습_로드맵|학습 로드맵]] · 다음: [[AS-12부_갱신_회수_로그아웃|12부]]

> [!abstract] 11부에서 할 수 있게 되는 일
> 라이브러리를 넣으면 인가 서버가 오 분 만에 켜져요. **켜지는 것과 맡아서 운영하는 것은 달라요.** 직접 할지부터 정하고, 로그인 한 번을 처음부터 끝까지 이어 보고, 토큰이 권한이 되는 안쪽을 들여다봐요. 마지막에는 "시험을 통과했다"가 무엇을 확인했다는 말인지 따져요.

![[as-p11_네_질문.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[AS-11부_Spring_인가_서버와_자원_서버#^as-40\|40장]] | 계정 서버를 직접 운영해야 할까? | 우리 숫자로 비용과 책임의 표를 만들어요 |
| [[AS-11부_Spring_인가_서버와_자원_서버#^as-41\|41장]] | 하나의 로컬 시험에서 발급과 검증을 연결할 수 있을까? | 로그인 한 번의 걸음마다 받는 것과 확인할 것을 짚어요 |
| [[AS-11부_Spring_인가_서버와_자원_서버#^as-42\|42장]] | 자원 서버는 Bearer 토큰을 어떻게 Authentication으로 바꿀까? | 401과 403을 보고 멈춘 자리를 찾아요 |
| [[AS-11부_Spring_인가_서버와_자원_서버#^as-43\|43장]] | 모의 사용자만 넣은 시험이 놓치는 것은? | 시험 종류마다 건너뛴 자리를 적어요 |

> [!note] 이번 부의 실험
> 인가 서버와 API는 이 컴퓨터 안에서 돌아요. 스프링 시큐리티 7.1.3에 들어 있는 인가 서버를 썼어요. 비용표의 숫자는 모두 **지어낸 가정**이고 어느 회사의 요금도 아니에요.

---

## 40장. 계정 서버를 직접 운영해야 할까? ^as-40

**먼저 알면 좋은 것**: [[AS-8부_OAuth_권한_위임#^as-28|28장]]의 네 역할, [[AS-10부_토큰_형식과_검증_정책#^as-38|38장]]의 키 바꾸기 · 이전 [[AS-10부_토큰_형식과_검증_정책#^as-39|39장]] · 다음 [[AS-11부_Spring_인가_서버와_자원_서버#^as-41|41장]]

### 먼저 답부터

**대부분은 아니에요. 로그인은 맡기고 "우리 회원이 무엇을 해도 되는지"만 직접 해요. 여러 앱과 협력사에 토큰을 내줘야 하고 새벽에도 돌볼 사람이 있을 때 직접 운영을 생각해요.**

![[as-40-1_누가_맡나.svg]]

- 켜는 데는 오 분, **맡는 데는 몇 해**가 걸려요.
- 맡겨도 **회원의 상태와 권한**은 우리 일이에요.
- 비용은 요금만이 아니라 **사람의 시간**이에요.

### 먼저 예상해 보세요

> 인가 서버를 메모리 저장으로 켜서 며칠 잘 썼어요. 보안 고침을 넣으려고 오후 두 시에 다시 켰어요. 이용자들에게 무슨 일이 생길까요?

**업무에 물어볼 것**: 이 로그인을 쓰는 앱이 몇 개인가요? 로그인이 30분 멈추면 무엇이 함께 멈추나요? 누가 새벽에 전화를 받나요?

**이번 장에서 바뀌는 것**: 코드보다 **책임을 누가 갖는지**를 정해요.

### 맡기는 방법은 세 가지예요

| 방법 | 우리가 하는 일 | 보기 |
|---|---|---|
| **바깥 로그인만** 쓰기 | OIDC로 신원을 받고 우리 세션을 만들어요([[AS-9부_OIDC_본인확인_계정_연결#^as-32\|32장]]) | 카카오·구글 로그인, 회사 계정 |
| **관리형 서비스** | 로그인 화면과 계정 보관을 요금 내고 맡겨요 | 클라우드의 계정 서비스 |
| **직접 운영** | 인가 서버를 우리가 켜고 지켜요 | Spring Authorization Server, Keycloak |

**정확히 말하면** 계정을 보관하고 로그인을 맡아 주는 쪽을 **IdP**(신원 제공자)라고 해요. 셋을 섞을 수도 있어요. 고객은 바깥 로그인, 직원은 회사 IdP처럼요.

### 비용은 모양이 달라요

아래 숫자는 셈을 보이려고 지어냈어요. 여러분의 숫자로 바꿔 돌리는 것이 이 표의 쓸모예요.

```python src=40_cost.py#assume
HOUR = 60_000                         # 개발자 한 시간(원)
PLANS = {      # 처음 만들기(시간), 해마다 돌보기(시간), 서버비(원/월)
    '바깥 로그인만': (80, 60, 0),
    '관리형 서비스': (120, 80, 0),
    '직접 운영':     (480, 400, 400_000),
}
FREE, PER_USER = 10_000, 30           # 관리형: 무료 인원, 한 사람의 월 요금(원)
```

```python src=40_cost.py#cost
def yearly(plan, users, years=3, per_user=PER_USER):
    """만드는 비용을 3년에 나눠 담은 한 해 비용(원)."""
    build, keep, servers = PLANS[plan]
    fee = max(0, users - FREE) * per_user * 12 if plan == '관리형 서비스' else 0
    return (build / years + keep) * HOUR + servers * 12 + fee
```

```text out=models/40_cost part=1
한 달 이용자          바깥 로그인만     관리형 서비스     직접 운영
1,000명               520만             720만             3,840만
10,000명              520만             720만             3,840만
50,000명              520만             2,160만           3,840만
100,000명             520만             3,960만           3,840만
300,000명             520만             11,160만          3,840만
```

![[as-40-2_비용의_모양.svg]]

만나는 곳은 한 사람의 요금과 우리가 쓰는 시간에 따라 크게 움직여요.

```text out=models/40_cost part=2
한 사람의 월 요금     직접 운영이 더 싸지는 이용자
10원                  약 270,000명부터
30원                  약 97,000명부터
100원                 약 36,000명부터
```

> [!note]- 더 깊이: 돌보는 시간을 반으로 봤다면
> ```text out=models/40_cost part=3
> 돌보는 시간을 반으로 봤다면
> 한 사람의 월 요금     직접 운영이 더 싸지는 이용자
> 10원                  약 130,000명부터
> 30원                  약 50,000명부터
> 100원                 약 22,000명부터
> ```
>
> 가정 하나를 반으로 줄였을 뿐인데 만나는 곳도 거의 반이 됐어요. 그래서 이 표의 **답보다 가정**을 먼저 의논해야 해요. 특히 "돌보는 시간"은 늘 적게 잡혀요. 키 바꾸기, 새 버전 넣기, 계정 복구 문의, 감사 자료를 하나씩 적어 셈하세요.

돈으로 안 보이는 것도 있어요.

| 표에 안 나오는 것 | 물어볼 것 |
|---|---|
| 옮기기 | 비밀번호 해시와 회원 번호를 내보낼 수 있나요 |
| 멈춤 | 제공자가 멈추면 우리도 멈춰요. 이미 로그인한 사람은요 |
| 지역과 법 | 회원 정보가 어느 나라에 저장되나요 |
| 바꿀 수 있는 범위 | 로그인 화면과 규칙을 어디까지 고칠 수 있나요 |

### 일부러 깨 봐요: 메모리에 두고 다시 켜기

예제 코드는 대부분 메모리에 저장해요. 껐다 켜 봤어요.

```text out=java/Restart part=1
인가 서버를 껐다 켜면             메모리에 뒀을 때        DB와 키 보관소
등록해 둔 협력사 앱               모름                    알아봄
이미 나간 액세스 토큰             거절                    받음
갱신 토큰                         401 invalid_client      됨
브라우저의 로그인                 다시 로그인             다시 로그인
```

![[as-40-3_껐다_켜면.svg]]

**원인**: 등록한 앱, 내준 토큰의 장부, 서명 키, 로그인 세션이 모두 서버의 메모리에 있었어요. 키가 바뀌었으니 이미 나간 토큰도 거절돼요.

**고친 뒤**: 등록과 장부는 DB로, 키는 키 보관소로 옮겨요.

```java src=ch40/Restart#stores
@Bean @Primary RegisteredClientRepository apps(DataSource db) {
    return new JdbcRegisteredClientRepository(new JdbcTemplate(db));
}
@Bean OAuth2AuthorizationService authorizations(DataSource db,
        RegisteredClientRepository apps) {
    return new JdbcOAuth2AuthorizationService(new JdbcTemplate(db), apps);
}
@Bean @Primary RSAKey keptKey() { return KEPT; }   // 키 보관소에서 읽었다고 쳐요
```

스프링 문서도 메모리 저장은 **개발과 시험에서만**(ONLY) 쓰라고 적어요. 그런데 아무것도 안 적으면 토큰 장부는 메모리예요.

**그래도 남는 위험**: 브라우저의 로그인 세션은 여전히 사라져요. 세션도 밖에 두거나([[AS-5부_세션과_브라우저_보안#^as-16|16장]]), 다시 로그인하게 할지 정해야 해요. 그리고 장부를 DB에 뒀으니 **DB를 지켜야** 해요.

```text out=java/Restart part=2
DB에 적힌 것                      모양
앱의 비밀값                       해시
갱신 토큰                         원문 그대로
```

앱의 비밀값은 해시인데 **갱신 토큰은 원문 그대로** 들어 있어요. 액세스 토큰도 마찬가지예요. 이 표를 읽은 사람은 아직 안 끝난 액세스 토큰을 바로 쓸 수 있고, 앱의 비밀값까지 알면 갱신도 해요. 접근할 수 있는 사람을 줄이고, 백업도 같은 등급으로 다루고, 칸을 암호화할지 정해요([[AS-15부_애플리케이션과_데이터_보호#^as-58|58장]]).

> [!note]- 더 깊이: 끝난 줄은 누가 치우나요
> ```text out=java/Restart part=3
> 로그인 다섯 번, 모두 끝난 뒤
> 갱신 토큰                         400 invalid_grant
> 표에 남은 줄                      5줄
> 우리가 치운 줄                    5줄
> ```
>
> 로그인할 때마다 한 줄씩 쌓이고, 끝나도 저절로 안 지워졌어요. 우리가 치워야 해요.
>
> ```java src=ch40/Restart#sweep
> // 갱신 토큰이 끝난 줄을 지워요. 진짜라면 정해 둔 시각마다 나눠서 해요.
> int gone = db.update("""
>         DELETE FROM oauth2_authorization
>          WHERE COALESCE(refresh_token_expires_at, access_token_expires_at,
>                         authorization_code_expires_at) < ?
>         """, java.sql.Timestamp.from(java.time.Instant.now()));
> ```
>
> 쓰고 끝난 토큰이 다시 온 것을 알아채려면([[AS-12부_갱신_회수_로그아웃#^as-45|45장]]) 바로 지우지 말고 얼마 동안 남겨 둬요. 그 기간도 정할 것이에요.

> [!note]- 더 깊이: DB로 바꿨더니 갱신만 500이 됐어요
> 이 실험을 만들다 겪은 일이에요. 토큰에 대상을 `List.of(API)`로 적었더니 저장은 되고 **되읽을 때** 실패했어요. 스프링이 JSON에서 되살릴 종류를 목록으로 제한하는데, `List.of`가 만드는 안쪽 종류가 그 목록에 없었어요.
>
> ```java src=ch40/Restart#plain
> /** DB에서 되읽을 때 스프링이 믿는 목록 종류로 담아요. List.of면 500이에요. */
> @Bean @Primary OAuth2TokenCustomizer<JwtEncodingContext> plainList() {
>     return c -> {
>         if (!OAuth2TokenType.ACCESS_TOKEN.equals(c.getTokenType())) return;
>         c.getJwsHeader().type("at+jwt");
>         c.getClaims().audience(new ArrayList<>(List.of(API)));
>     };
> }
> ```
>
> 메모리로 시험할 때는 안 보여요. **운영과 같은 저장소로** 갱신까지 한 번 돌려 보세요.

### 고르는 차례예요

```mermaid
flowchart LR
    A[로그인이 필요해요] --> B{우리 앱만 쓰나}
    B -- 예 --> C[바깥 로그인이나 비밀번호 + 세션]
    B -- "협력사, 여러 앱" --> D{맡길 수 있나}
    D -- 예 --> E[관리형 서비스]
    D -- "법, 특별한 규칙" --> F{돌볼 사람이 있나}
    F -- 예 --> G[직접 운영]
    F -- 아니요 --> E
```

처음 질문이 중요해요. 우리 웹 하나만 로그인한다면 인가 서버가 **필요 없어요**. [[AS-5부_세션과_브라우저_보안#^as-16|16장]]의 세션이면 돼요.

### 무엇을 고를까요

| 상황 | 고를 것 | 까닭 |
|---|---|---|
| 작은 서비스 하나 | 바깥 로그인 + 우리 세션 | 비밀번호를 안 가져요 |
| 앱이 여럿, 보안 담당자가 없음 | 관리형 서비스 | 키와 고침을 맡겨요 |
| 협력사에 토큰을 내줌, 담당자가 있음 | 직접 운영 | 규칙을 우리가 정해요 |
| 사내 도구 열 개 | 회사 IdP 하나 | 퇴사 처리가 한 곳에서 돼요 |

> [!example] 실무에서 만나면
> "라이브러리가 있으니 직접 하죠"라는 말이 나오면 **담당자 이름을 적을 칸**을 내미세요. 키 바꾸기, 보안 고침, 새벽 장애, 계정 복구, 감사 답변. 다섯 칸이 비어 있으면 아직 직접 할 때가 아니에요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | 누가 운영하든 토큰과 코드의 규칙은 같아요: RFC 6749, 9700. 직접 할지는 표준이 정하지 않아요 |
| **프레임워크 기본값** | 토큰 장부를 안 정하면 메모리. 갱신 토큰은 DB에 원문으로, 앱의 비밀값은 해시로 저장 |
| **이 책의 선택** | 배우려고 직접 켜요. 이 책의 가상 서비스가 협력사 없이 웹 하나라면 바깥 로그인과 세션을 골랐을 거예요 |
| **여러분이 정할 것** | 책임을 맡을 사람, 멈춰도 되는 시간, 떠날 때의 방법 |

### 한 장으로 정리하면

| 질문 | 인가 서버 직접 운영 |
|---|---|
| **나온 배경** | 앱이 늘자 로그인과 토큰을 한곳에서 맡고 싶었어요 |
| **푸는 문제** | 앱마다 비밀번호를 다루지 않게 해요 |
| **움직이는 방법** | 앱을 등록하고, 로그인시키고, 서명한 토큰을 내줘요 |
| **장점** | 규칙과 화면을 우리가 정해요 |
| **단점과 한계** | 키, 고침, 장애, 복구가 모두 우리 일이에요 |
| **맞는 때** | 앱과 협력사가 많고 돌볼 팀이 있을 때 |
| **맞지 않는 때** | 우리 웹 하나만 로그인할 때 |
| **대안과 맞바꿈** | 관리형 서비스. 시간을 아끼는 대신 요금과 의존이 생겨요 |

### 스스로 확인하기

**핵심 세 문장**

1. 로그인은 맡겨도 권한은 못 맡겨요.
2. 비용표에서 답보다 가정을 먼저 의논해요.
3. 메모리 저장은 다시 켜는 순간 모두를 로그아웃시켜요.

**직접 풀어 보기**: 처음 질문에 답해 보세요. 그리고 `40_cost.py`의 가정을 여러분의 숫자로 바꿔 돌려 보세요. 다른 업무로는 [[AS_연습문제#^ex-40|연습문제 40]], 답은 [[AS_연습문제_해설#^sol-40|해설 40]].

**면접 질문**: "인증 서버를 직접 만들겠다는 제안을 받으면 어떻게 검토하시겠습니까?" 꼬리 질문까지 [[AS_면접_질문#^iv-40|면접 질문 40]]에 있어요.

**이 장의 실습**: [[AS_실습_과제와_기록#^c01|C01]] 적힌 버전과 진짜로 쓰는 버전

**다음 장으로**: 운영은 안 하더라도 안은 알아야 해요. 인가 서버를 켜고 로그인 한 번을 끝까지 따라가요.

### 출처

- [Spring Authorization Server 핵심 부품](https://docs.spring.io/spring-security/reference/servlet/oauth2/authorization-server/core-model-components.html): 메모리 저장은 개발과 시험에서만
- [RFC 9700 OAuth 보안 권고](https://www.rfc-editor.org/rfc/rfc9700.html)
- 실행한 것: `40_cost.py`, `ch40.Restart`. **증거의 수준**: 비용은 지어낸 가정으로 셈한 것. 다시 켜기는 서버를 실제로 껐다 켜며 실행했고, DB는 같은 프로그램 안의 H2, 키 보관소는 메모리에 남겨 둔 키로 흉내 냈어요. 관리형 서비스는 써 보지 않았어요. 확인한 날 2026-12-25

---

## 41장. 하나의 로컬 시험에서 발급과 검증을 연결할 수 있을까? ^as-41

**먼저 알면 좋은 것**: [[AS-8부_OAuth_권한_위임#^as-29|29장]]의 인가 코드, [[AS-8부_OAuth_권한_위임#^as-30|30장]]의 세 값, [[AS-9부_OIDC_본인확인_계정_연결#^as-32|32장]]의 ID 토큰 · 이전 [[AS-11부_Spring_인가_서버와_자원_서버#^as-40|40장]] · 다음 [[AS-11부_Spring_인가_서버와_자원_서버#^as-42|42장]]

### 먼저 답부터

**할 수 있어요. 인가 서버, 앱, API를 한 컴퓨터에서 켜고 로그인 한 번을 끝까지 이어 보면, 따로 볼 때는 맞던 설정이 어긋나는 곳이 드러나요.**

![[as-41-1_여섯_걸음.svg]]

- 앱은 주소를 외우지 않아요. **안내장**에서 읽어요.
- 걸음마다 **확인하는 쪽이 달라요**.
- 돌아올 주소는 **글자 하나까지** 등록한 것과 같아야 해요.

### 먼저 예상해 보세요

> 등록한 주소는 `https://…/callback`이에요. 앱이 `https://…/callback/`처럼 끝에 빗금 하나를 더 적었어요. 이용자는 어느 화면을 볼까요? 앱에는 어떤 오류가 올까요?

**업무에 물어볼 것**: 개발, 시험, 운영의 돌아올 주소가 각각 무엇인가요? 누가 등록하고 누가 지우나요?

**이번 장에서 바뀌는 것**: 마지막 실험에서 **돌아올 주소의 글자 하나**만 바꿔요.

### 인가 서버는 안내장을 내걸어요

앱은 발급자 이름 하나만 알면 돼요. 나머지는 `/.well-known/openid-configuration`에 있어요.

```text out=java/FullTrip part=1
안내장의 칸                           값
issuer                                https://auth.example.test
authorization_endpoint                …/oauth2/authorize
token_endpoint                        …/oauth2/token
jwks_uri                              …/oauth2/jwks
code_challenge_methods_supported      [S256]
```

**정확히 말하면** 이 문서를 **메타데이터**(discovery 문서)라고 해요. 받은 문서의 `issuer`가 내가 물어본 이름과 **정확히 같은지** 확인해야 해요(MUST). 다르면 남의 안내장을 받은 거예요.

### 서버의 설정은 두 토막이에요

어느 주소를 맡을지, 로그인 안 한 사람을 어디로 보낼지예요.

```java src=ride/Issuer#chain
@Bean @Order(1)
public SecurityFilterChain issuer(HttpSecurity http) throws Exception {
    return http.oauth2AuthorizationServer(as -> {
                http.securityMatcher(as.getEndpointsMatcher());
                as.oidc(Customizer.withDefaults());
            })
            .authorizeHttpRequests(a -> a.anyRequest().authenticated())
            .exceptionHandling(e -> e.defaultAuthenticationEntryPointFor(
                    new LoginUrlAuthenticationEntryPoint("/login"),
                    new MediaTypeRequestMatcher(MediaType.TEXT_HTML)))
            .build();
}
```

그리고 토큰을 받아 갈 앱의 등록이에요.

```java src=ride/Issuer#client
public static RegisteredClient.Builder mobile() {
    return RegisteredClient.withId("local-mobile").clientId(Ride.CLIENT)
            // 공개 클라이언트
            .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .redirectUri(Ride.CALLBACK)
            .scope("openid").scope("rental.read").scope("rental.return")
            .clientSettings(ClientSettings.builder().requireProofKey(true)
                    .requireAuthorizationConsent(false).build())
            .tokenSettings(TokenSettings.builder()
                    .accessTokenTimeToLive(Duration.ofMinutes(5)).build());
}
```

| 등록한 칸 | 뜻 | 틀리면 |
|---|---|---|
| `NONE` | 비밀값을 못 지키는 앱(공개 클라이언트) | 앱 안의 비밀값이 새요 |
| `redirectUri` | 코드를 돌려줄 주소 | 로그인이 400에서 멈춰요 |
| `scope` | 이 앱이 청할 수 있는 범위 | 넓으면 샜을 때 손해가 커요 |
| `requireProofKey` | 원래 값(PKCE) 필수 | 가로챈 코드가 통해요 |
| `accessTokenTimeToLive` | 액세스 토큰의 수명 | 길면 끊기 어려워요 |

### 로그인 한 번을 끝까지 이어요

```mermaid
sequenceDiagram
    participant 앱
    participant 브라우저
    participant 인가 as 인가 서버
    participant API as 대여 API
    앱->>인가: 안내장 주세요
    앱->>브라우저: 인가 주소로 (state, nonce, 도전값)
    브라우저->>인가: 로그인
    인가-->>브라우저: 등록된 주소로 돌려보냄 (코드, state)
    브라우저->>앱: 코드, state
    앱->>앱: state가 내 것인가
    앱->>인가: 코드 + 원래 값
    인가-->>앱: ID 토큰, 액세스 토큰
    앱->>앱: 서명, iss, aud, exp, nonce
    앱->>API: 액세스 토큰
    API->>API: 서명, 대상, 범위, 소유자
    API-->>앱: B17
```

```text out=java/FullTrip part=2
누가 어디로             보낸 것                       받은 것
브라우저 → 인가 서버    앱, 범위, state, 도전값       302 코드와 state
앱 안에서               돌아온 state                  내가 보낸 것과 같음
앱 → 인가 서버          코드, 원래 값                 200 액세스 토큰, ID 토큰
앱 안에서               ID 토큰의 nonce와 aud         내 로그인, 내 앱
앱 → 대여 API           액세스 토큰                   200 B17
앱 → 대여 API           ID 토큰                       401
```

두 토큰은 들어 있는 칸부터 달라요.

```text out=java/FullTrip part=3
토큰            들어 있는 칸
ID 토큰         aud, auth_time, azp, exp, iat, iss, jti, nonce, sid, sub
액세스 토큰     aud, client_id, exp, iat, iss, jti, nbf, scope, sub
```

| 칸 | ID 토큰 | 액세스 토큰 |
|---|---|---|
| `aud` | 앱(ride-mobile) | API(rental.example.test) |
| `nonce`, `auth_time` | 있음: 이 로그인의 이야기 | 없음 |
| `scope`, `client_id` | 없음 | 있음: 무엇을, 누가 부르나 |

그래서 ID 토큰을 API에 내면 401이에요.

> [!note]- 더 깊이: 기준 코드의 시험 다섯 개는 무엇을 이어 보나요
> 처음 받은 기준 코드의 `CodeFlowTest`가 같은 길을 자동으로 확인해요.
>
> | 시험 | 확인하는 걸음 |
> |---|---|
> | `issuerMetadataMatchesConfiguration` | 안내장의 이름과 주소 |
> | `pkceFlowAndOidcIdentity` | 코드, 교환, ID 토큰, API까지 전부. 범위가 모자란 POST는 403 |
> | `idTokenIsNotAcceptedAsApiCredential` | ID 토큰은 API에서 401 |
> | `endingSessionDoesNotEraseIssuedAccessToken` | 로그아웃해도 나간 토큰은 200([[AS-12부_갱신_회수_로그아웃#^as-46|46장]]) |
> | `publicClientRequiresPkce` | 도전값이 없으면 코드 대신 오류 |

> [!note]- 더 깊이: 어느 서버를 먼저 켜야 하나요
> API가 켜질 때 인가 서버의 안내장을 읽는다면, 인가 서버가 멈춘 날 API도 못 켜져요. 스프링 부트의 `issuer-uri` 설정은 **첫 토큰이 올 때까지** 읽기를 미뤄요. 하지만 직접 `JwtDecoders.fromIssuerLocation(…)`으로 빈을 만들면 켤 때 바로 읽어요. 문서는 `SupplierJwtDecoder`로 감싸라고 알려 줘요. 이 차이는 문서로 확인했고 이 책에서 따로 재현하지 않았어요.

### 일부러 깨 봐요: 돌아올 주소를 조금 바꿔요

```text out=java/FullTrip part=4
등록한 주소: https://client.example.test/callback
인가 요청에 적은 주소                       답        브라우저가 간 곳
https://client…/callback                    302       앱으로, 코드와
https://client…/callback/                   400       안 감
https://client…/callback?next=home          400       안 감
https://client…/Callback                    400       안 감
http://client.example.test/callback         400       안 감
https://evil.example.test/callback          400       안 감
https://client…/callback#x                  400       안 감
```

![[as-41-2_돌아올_주소.svg]]

빗금 하나, 물음표 뒤의 값, 대소문자만 달라도 400이에요. 그리고 **브라우저는 어디로도 안 가요**. 앱은 오류조차 못 받고, 이용자는 인가 서버의 오류 화면을 봐요.

**원인**: 인가 서버가 틀린 주소를 "못 믿을 주소"로 봐요. 그곳으로 오류를 보내면 그 자체가 남의 주소로 보내 주는 통로가 돼요.

**고친 뒤**: 등록한 글자를 그대로 써요. 돌아온 뒤 갈 화면은 주소에 붙이지 말고 `state`에 묶어 우리 쪽에 저장해요.

**그래도 남는 위험**: 등록된 주소의 화면에 열린 리다이렉트([[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-11|11장]])가 있으면 코드가 다시 샐 수 있어요. 안 쓰는 주소는 지워요.

예외가 하나 있어요. 컴퓨터에 설치한 앱은 빈 포트를 그때그때 받아요.

```text out=java/FullTrip part=5
등록한 주소: http://127.0.0.1:8400/back
인가 요청에 적은 주소                       답        브라우저가 간 곳
http://127.0.0.1:8400/back                  302       앱으로, 코드와
http://127.0.0.1:51234/back                 302       앱으로, 코드와
http://127.0.0.1:51234/other                400       안 감
http://localhost:8400/back                  400       안 감
```

`127.0.0.1`은 **포트만** 달라도 돼요. 길이 다르거나 `localhost`라고 적으면 안 돼요([[AS-13부_브라우저_모바일_실시간_연결#^as-49|49장]]).

코드를 바꿀 때도 같은 주소를 다시 적어야 해요.

```text out=java/FullTrip part=6
코드를 바꿀 때만 다른 주소를 적으면         400 invalid_grant
```

### 무엇을 고를까요

| 상황 | 고를 것 | 까닭 |
|---|---|---|
| 개발·시험·운영의 주소가 다름 | 환경마다 앱을 따로 등록 | 운영 등록에 `localhost`가 안 남아요 |
| 가지(branch)마다 미리 보기 주소 | 고정된 주소 하나가 받아서 넘김 | `*.example`을 등록할 수 없어요 |
| 로그인 뒤 보던 화면으로 | 우리 쪽에 저장하고 `state`로 찾음 | 주소에 붙이면 400이에요 |
| 설치형 앱 | `http://127.0.0.1:{포트}/길` | 포트만 바꿀 수 있어요 |

> [!example] 실무에서 만나면
> "운영에서만 로그인이 안 돼요"의 첫 확인은 브라우저 주소 창의 `redirect_uri`예요. 등록한 글자와 나란히 놓고 보세요. 프록시 뒤의 앱이 자기 주소를 `http://`로 알고 있을 때 자주 어긋나요([[AS-2부_신뢰_경계와_개인정보_최소화#^as-05|05장]]).

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | 돌아올 주소는 글자 그대로 견주기, 설치형 앱의 포트만 예외(MUST): RFC 9700. 루프백 IP는 어느 포트든 허락(MUST), `localhost`는 권하지 않음: RFC 8252. 안내장의 `issuer`가 같은지(MUST): RFC 8414, OIDC Discovery |
| **프레임워크 기본값** | 스프링 인가 서버는 원래 값(PKCE)을 처음부터 요구하고, 동의 화면은 꺼 둬요 |
| **이 책의 선택** | 액세스 토큰 5분, 종류 `at+jwt`, 대상은 대여 API |
| **여러분이 정할 것** | 환경마다의 등록, 등록을 바꾸고 지우는 절차 |

### 한 장으로 정리하면

| 질문 | 발급과 검증을 이은 시험 |
|---|---|
| **나온 배경** | 따로 시험한 두 서버가 운영에서 처음 만났어요 |
| **푸는 문제** | 이름, 대상, 주소처럼 양쪽이 같아야 하는 값을 봐요 |
| **움직이는 방법** | 진짜 로그인으로 받은 토큰을 진짜 API에 내요 |
| **장점** | 설정이 어긋난 곳이 첫 시험에서 드러나요 |
| **단점과 한계** | 느리고, 실패하면 어느 걸음인지 찾아야 해요 |
| **맞는 때** | 대표 로그인 한두 개 |
| **맞지 않는 때** | 토큰의 모든 칸을 비트는 시험. 그건 서명한 토큰이 빨라요 |
| **대안과 맞바꿈** | 시험용 인가 서버를 컨테이너로 켜기. 운영과 같지만 더 느려요 |

### 스스로 확인하기

**핵심 세 문장**

1. 앱은 발급자 이름으로 안내장을 읽고, 그 이름이 같은지 봐요.
2. 돌아올 주소는 글자 하나까지 같아야 하고, 틀리면 앱으로 안 돌아와요.
3. 앱은 ID 토큰을, API는 액세스 토큰을 확인해요.

**직접 풀어 보기**: 처음 질문에 답해 보세요. 그리고 여러분 서비스의 등록된 돌아올 주소를 모두 적어, 안 쓰는 것을 찾아보세요. 다른 업무로는 [[AS_연습문제#^ex-41|연습문제 41]], 답은 [[AS_연습문제_해설#^sol-41|해설 41]].

**면접 질문**: "인가 코드 흐름에서 redirect_uri를 정확히 일치시켜야 하는 이유는 무엇인가요?" 꼬리 질문까지 [[AS_면접_질문#^iv-41|면접 질문 41]]에 있어요.

**이 장의 실습**: [[AS_실습_과제와_기록#^e01|E01]] 안내서와 설정 견주기, [[AS_실습_과제와_기록#^e02|E02]] state, nonce, PKCE의 자리 적기, [[AS_실습_과제와_기록#^e03|E03]] PKCE를 넣은 요청과 빼먹은 요청, [[AS_실습_과제와_기록#^e04|E04]] 두 토큰을 제자리에 내기

**다음 장으로**: API가 토큰을 받았어요. 그 글자가 어떻게 `SCOPE_rental.read`라는 권한이 됐을까요?

### 출처

- [RFC 8414 인가 서버 메타데이터](https://www.rfc-editor.org/rfc/rfc8414.html), [OIDC Discovery](https://openid.net/specs/openid-connect-discovery-1_0.html)
- [RFC 9700 2.1 돌아올 주소](https://www.rfc-editor.org/rfc/rfc9700.html), [RFC 8252 7.3 루프백](https://www.rfc-editor.org/rfc/rfc8252.html)
- [Spring 자원 서버: 켜질 때의 동작](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)
- 실행한 것: `ch41.FullTrip`, 기준 코드 `CodeFlowTest`. **증거의 수준**: 이 컴퓨터 안의 인가 서버로 실행. 바깥 제공자마다 주소를 견주는 법이 조금씩 달라요. 확인한 날 2026-12-25

---

## 42장. 자원 서버는 Bearer 토큰을 어떻게 Authentication으로 바꿀까? ^as-42

**먼저 알면 좋은 것**: [[AS-6부_Spring_Security_내부_동작#^as-21|21장]]의 로그인 과정, [[AS-6부_Spring_Security_내부_동작#^as-22|22장]]의 인가 규칙, [[AS-10부_토큰_형식과_검증_정책#^as-37|37장]]의 확인할 칸 · 이전 [[AS-11부_Spring_인가_서버와_자원_서버#^as-41|41장]] · 다음 [[AS-11부_Spring_인가_서버와_자원_서버#^as-43|43장]]

### 먼저 답부터

**필터가 머리글에서 글자를 꺼내고, 디코더가 서명과 칸을 확인하고, 변환기가 범위를 권한 이름으로 바꿔요. 그 결과가 `JwtAuthenticationToken`이고, 그다음부터는 비밀번호 로그인과 같은 길이에요.**

![[as-42-1_세_자리.svg]]

- 확인하는 자리와 **권한을 만드는 자리**가 달라요.
- `rental.read`는 스프링 안에서 `SCOPE_rental.read`가 돼요.
- 남이 적은 글자를 **그대로 우리 권한으로 삼지 않아요**.

### 먼저 예상해 보세요

> 토큰의 `scope`에 `rental.read`가 분명히 있어요. 규칙에는 `hasAuthority("rental.read")`라고 적었어요. 답은 무엇일까요?

**업무에 물어볼 것**: 협력사가 보내는 묶음 이름 가운데 우리가 받아들일 것은 무엇인가요? 그 목록을 누가 고치나요?

**이번 장에서 바뀌는 것**: 토큰은 맞아요. **권한으로 바꾸는 코드**만 바꿔요.

### 세 자리를 손으로 불러 봐요

필터가 하는 일을 하나씩 직접 부르면 이래요.

```java src=ch42/InsideFilter#steps
var bearer = new BearerTokenAuthenticationToken(raw);     // ① 꺼낸 글자
Jwt jwt = decoder.decode(bearer.getToken());              // ② 확인을 마친 칸들
var who = new JwtAuthenticationConverter().convert(jwt);  // ③ 스프링이 쓰는 모양
```

```text out=java/InsideFilter part=1
자리                나온 것                         무엇이 들어 있나
① 꺼내기            BearerTokenAuthenticationToken  인증됨 false
② 확인              Jwt                             sub u1, scope 낱말 2개
③ 권한으로 바꾸기   JwtAuthenticationToken          인증됨 true
                                                    FACTOR_BEARER
                                                    SCOPE_rental.read
                                                    SCOPE_rental.return
```

처음에는 인증 안 된 글자였고, 마지막에는 인증된 사람과 권한이 됐어요. `scope` 한 칸의 두 낱말이 권한 두 개가 됐고, 7.1에서는 "Bearer 토큰으로 왔다"는 `FACTOR_BEARER`도 붙어요([[AS-2부_신뢰_경계와_개인정보_최소화#^as-06|06장]]).

```mermaid
sequenceDiagram
    participant F as BearerTokenAuthenticationFilter
    participant M as AuthenticationManager
    participant P as JwtAuthenticationProvider
    participant D as JwtDecoder
    participant C as JwtAuthenticationConverter
    F->>F: 머리글에서 글자 꺼내기
    F->>M: BearerTokenAuthenticationToken
    M->>P: 맡아 줄 사람
    P->>D: decode(글자)
    D->>D: 서명, 그다음 검증기들
    D-->>P: Jwt
    P->>C: convert(Jwt)
    C-->>P: 권한이 붙은 JwtAuthenticationToken
    P-->>F: 인증된 Authentication
    F->>F: SecurityContext에 넣고 다음 필터로
```

| 부품 | 맡은 일 | 바꾸고 싶을 때 |
|---|---|---|
| `BearerTokenResolver` | 어디에서 꺼낼지 | 거의 안 바꿔요 |
| `JwtDecoder` | 키와 서명 | 발급자 주소, 알고리즘 |
| `OAuth2TokenValidator` | 칸의 값 | 대상, 종류, 앱 |
| `JwtAuthenticationConverter` | 칸을 권한으로 | 협력사의 묶음 이름 |

### 어디서 멈췄는지가 답에 보여요

```text out=java/InsideFilter part=2
보낸 것                   마지막으로 닿은 자리  답    답에 적힌 까닭
아무것도 없음             ④ 인가 규칙           401   Bearer만
Basic 자격                ④ 인가 규칙           401   Bearer만
Bearer 뒤가 빈 칸         ① 꺼내기              401   invalid_token
주소에 붙임               ④ 인가 규칙           401   Bearer만
다른 키로 서명            ② 확인                401   invalid_token
다른 API의 토큰           ② 확인                401   invalid_token
범위가 모자람             ④ 인가 규칙           403   insufficient_scope
맞는 토큰                 ④ 인가 규칙           200   없음
```

![[as-42-2_어디서_멈췄나.svg]]

세 가지를 구별하세요.

| 본 것 | 뜻 | 먼저 볼 곳 |
|---|---|---|
| 401, `Bearer`만 | 토큰이 안 왔어요 | 화면 코드, 머리글을 지우는 프록시 |
| 401, `invalid_token` | 왔는데 확인에 떨어졌어요 | 만료, 키, 대상, 종류 |
| 403, `insufficient_scope` | 누구인지는 알아요. 범위가 모자라요 | 앱이 청한 범위, 권한 접두어 |

주소에 붙인 토큰은 **안 온 것과 같아요**. 스프링이 처음부터 그 자리를 안 봐요. 표준도 주소에 싣지 말라고 해요.

> [!note]- 더 깊이: 기준 코드의 시험과 짝지어 보면
> | 시험(`TokenTest`) | 비튼 것 | 멈추는 자리 |
> |---|---|---|
> | `noCredential` | 토큰 없음 | 인가 규칙 |
> | `independentTestKeyIsNotTrusted` | 다른 키 | 확인: 서명 |
> | `unexpectedIssuer`, `differentAudience`, `differentClient` | 발급자, 대상, 앱 | 확인: 검증기 |
> | `differentTokenType` | 종류 | 확인: 검증기 |
> | `expired`, `notYetValid` | 시간 | 확인: 검증기 |
> | `validButMissingReadScope` | 범위 | 인가 규칙, 403 |

### 일부러 깨 봐요: 접두어를 빼먹어요

```text out=java/InsideFilter part=3
규칙에 적은 글자                        답
hasAuthority("rental.read")             403
hasRole("rental.read")                  403
hasAuthority("SCOPE_rental.read")       200
```

**원인**: 스프링은 `scope`의 낱말마다 `SCOPE_`를 앞에 붙여요. `hasRole("rental.read")`은 또 `ROLE_rental.read`를 찾아요. 둘 다 그런 권한이 없으니 403이에요.

**고친 뒤**: `hasAuthority("SCOPE_rental.read")`. 접두어를 없앨 수도 있지만, 남겨 두면 "토큰에서 온 허락"과 "우리 역할"이 이름부터 갈려요([[AS-7부_사용자_지역_자원별_인가_모델#^as-24|24장]]).

**그래도 남는 위험**: 막히는 쪽으로 틀린 것은 금방 보여요. 다음은 **열리는 쪽**으로 틀린 거예요.

### 협력사의 말은 표로 옮겨요

협력사의 직원도 우리 API를 써요. 협력사의 인가 서버는 `groups` 칸에 묶음 이름을 적어 보내요.

```java src=ch42/InsideFilter#rights
/** 협력사가 적은 글자를 그대로 우리 권한으로 삼아요. */
static Collection<GrantedAuthority> asWritten(Jwt jwt) {
    return AuthorityUtils.createAuthorityList(
            jwt.getClaimAsStringList("groups"));
}
/** 우리가 적어 둔 표에 있는 것만 우리 권한으로 바꿔요. */
static final Map<String, String> TABLE =
        Map.of("partner-support", "SCOPE_rental.read");
static Collection<GrantedAuthority> byTable(Jwt jwt) {
    return AuthorityUtils.createAuthorityList(
            jwt.getClaimAsStringList("groups").stream()
                    .map(TABLE::get).filter(Objects::nonNull).toList());
}
```

```text out=java/InsideFilter part=4
협력사 토큰의 groups          그대로 옮김     표로 바꿈
partner-support               대여 조회 403   대여 조회 200
partner-support, ROLE_ADMIN   관리자 200      관리자 403
모르는 발급자                 대여 조회 401   대여 조회 401
```

![[as-42-3_협력사의_말.svg]]

그대로 옮긴 서버에서는 협력사가 `ROLE_ADMIN`이라고 적는 순간 우리 관리자가 돼요. 서명도 발급자도 맞아요. **적을 자격이 없는 말**을 적었을 뿐이에요.

발급자가 둘이면 확인하는 사람도 둘로 나눠요.

```java src=ch42/InsideFilter#issuers
/** 믿는 발급자마다 확인하는 사람을 따로 둬요. 목록에 없으면 거절이에요. */
static AuthenticationManagerResolver<HttpServletRequest> known(
        Converter<Jwt, Collection<GrantedAuthority>> partnerRights) {
    var ours = new JwtAuthenticationProvider(decoder(KEY, ISSUER));
    var theirs = new JwtAuthenticationProvider(
            decoder(PARTNER, PARTNER_ISSUER));
    var turn = new JwtAuthenticationConverter();
    turn.setJwtGrantedAuthoritiesConverter(partnerRights);
    theirs.setJwtAuthenticationConverter(turn);
    Map<String, AuthenticationManager> trusted = Map.of(
            ISSUER, ours::authenticate, PARTNER_ISSUER, theirs::authenticate);
    return new JwtIssuerAuthenticationManagerResolver(trusted::get);
}
```

토큰에 적힌 발급자는 **우리 목록에서 고르는 데만** 써요. 목록에 없으면 키를 받으러 가지도 않고 401이에요.

> [!note]- 더 깊이: 같은 번호의 다른 사람
> 협력사의 `sub`가 `u1`이고 우리에게도 `u1`이 있다면 다른 사람이에요. 업무 DB에서는 **발급자와 `sub`를 함께** 찾아야 해요. 이 책의 `membership` 표가 두 칸을 묶어 쓰는 까닭이에요([[AS-7부_사용자_지역_자원별_인가_모델#^as-26|26장]]).

### 무엇을 고를까요

| 상황 | 고를 것 | 까닭 |
|---|---|---|
| 우리 인가 서버 하나 | 처음 변환기 그대로 | `SCOPE_`로 충분해요 |
| 범위가 다른 칸에 옴 | 칸 이름만 바꾼 변환기 | 확인은 건드리지 않아요 |
| 협력사가 여럿 | 발급자마다 디코더와 표 | 한 곳의 실수가 안 번져요 |
| 권한이 자주 바뀜 | 업무 DB에서 읽기 | 토큰은 만들 때의 사진이에요 |

> [!example] 실무에서 만나면
> 규칙이 이상할 때는 지금 요청의 `Authentication`에 **무슨 권한이 들어 있는지**부터 찍어 보세요. 토큰 원문은 찍지 말고 `getAuthorities()`만요. 접두어와 빠진 범위가 바로 보여요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | 머리글로 보내기, 주소에 싣지 않기, `invalid_token`과 `insufficient_scope`: RFC 6750 |
| **프레임워크 기본값** | `scope`나 `scp` 칸에 `SCOPE_` 붙이기, 이름은 `sub`, 머리글에서만 꺼내기 |
| **이 책의 선택** | 접두어를 그대로 두고, 협력사의 묶음은 표로 옮겨요 |
| **여러분이 정할 것** | 믿을 발급자의 목록, 묶음 이름과 권한의 표, 그 표를 고칠 사람 |

### 한 장으로 정리하면

| 질문 | 토큰에서 Authentication으로 |
|---|---|
| **나온 배경** | API는 로그인 화면이 없고 토큰만 와요 |
| **푸는 문제** | 글자를 "확인된 사람과 권한"으로 바꿔요 |
| **움직이는 방법** | 꺼내기, 확인, 권한으로 바꾸기 |
| **장점** | 뒤의 인가 규칙은 로그인 방식을 몰라도 돼요 |
| **단점과 한계** | 권한은 토큰을 만들 때의 값이에요 |
| **맞는 때** | 앱과 API가 나뉘어 있을 때 |
| **맞지 않는 때** | 브라우저와 한 서버뿐일 때. 세션이 단순해요 |
| **대안과 맞바꿈** | 뜻 없는 토큰이면 디코더 대신 물어보기([[AS-10부_토큰_형식과_검증_정책#^as-39\|39장]]) |

### 스스로 확인하기

**핵심 세 문장**

1. 확인은 "진짜인가", 변환은 "우리에게 무슨 권한인가"예요.
2. 오류 코드 없는 401은 토큰이 안 온 거예요.
3. 남의 묶음 이름은 우리 표에 있는 것만 받아요.

**직접 풀어 보기**: 처음 질문에 답해 보세요. 그리고 여러분 코드에서 토큰의 칸을 권한으로 바꾸는 곳을 찾아, 모르는 이름이 오면 어떻게 되는지 보세요. 다른 업무로는 [[AS_연습문제#^ex-42|연습문제 42]], 답은 [[AS_연습문제_해설#^sol-42|해설 42]].

**면접 질문**: "Spring Security 리소스 서버가 JWT를 받아 인가하기까지의 과정을 설명해 주세요." 꼬리 질문까지 [[AS_면접_질문#^iv-42|면접 질문 42]]에 있어요.

**이 장의 실습**: [[AS_실습_과제와_기록#^f05|F05]] 시계를 손에 쥐고 경계 보기

**다음 장으로**: 규칙을 고쳤으니 시험을 붙일 차례예요. 시험은 토큰을 진짜로 확인하고 있을까요?

### 출처

- [Spring 자원 서버: JWT가 처리되는 방법](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html), [발급자가 여럿일 때](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/multitenancy.html)
- [RFC 6750 Bearer 토큰](https://www.rfc-editor.org/rfc/rfc6750.html)
- 실행한 것: `ch42.InsideFilter`, 기준 코드 `TokenTest`. **증거의 수준**: 스프링 시큐리티 7.1.3으로 실행. 멈춘 자리는 자리마다 표시를 남기는 코드를 끼워 넣어 봤어요. 확인한 날 2026-12-25

---

## 43장. 모의 사용자만 넣은 시험이 놓치는 것은 무엇일까? ^as-43

**먼저 알면 좋은 것**: [[AS-11부_Spring_인가_서버와_자원_서버#^as-41|41장]]의 전체 흐름, [[AS-11부_Spring_인가_서버와_자원_서버#^as-42|42장]]의 세 자리 · 이전 [[AS-11부_Spring_인가_서버와_자원_서버#^as-42|42장]] · 다음 [[AS-12부_갱신_회수_로그아웃#^as-44|44장]]

### 먼저 답부터

**토큰을 확인하는 코드를 통째로 놓쳐요. 모의 사용자는 "이미 확인됐다"고 치고 시작하거든요. 규칙은 모의 사용자로 빠르게, 확인은 서명한 토큰으로, 이어짐은 진짜 로그인으로 나눠 시험해요.**

![[as-43-1_시험과_결함.svg]]

- 시험의 이름보다 **무엇을 건너뛰었는지**가 중요해요.
- 많이 돌리는 것은 빠른 시험, **하나는 끝까지** 이은 시험이에요.
- 결함을 **일부러 심어 봐야** 시험을 믿을 수 있어요.

### 먼저 예상해 보세요

> 서명을 아예 안 보는 디코더로 바꿨어요. 시험 200개가 모두 모의 사용자(`with(jwt())`)를 써요. 몇 개가 실패할까요?

**업무에 물어볼 것**: 어떤 결함이 나가면 가장 큰일인가요? 그 결함을 알아챌 시험이 하나라도 있나요?

**이번 장에서 바뀌는 것**: 시험은 그대로 두고 **서버에 결함 하나씩**을 심어요.

### 시험마다 건너뛰는 자리가 있어요

```java src=ch43/WhatMocksSkip#kinds
/** 1. 메서드만 불러요. 로그인한 사람은 우리가 자리에 앉혀요. */
static boolean method(Web.Server s) {
    var book = s.get(Book.class);
    return as("u1", () -> book.read("R1").isPresent())
            && as("u2", () -> book.read("R1").isEmpty());
}
/** 2. 진짜 필터를 지나지만, 토큰 확인은 "됐다"고 쳐요. */
static boolean mockUser(Web.Server s) throws Exception {
    var mvc = mvc(s);
    return code(mvc, get(R1).with(seat("u1", "SCOPE_rental.read"))) == 200
            && code(mvc, get(R1).with(seat("u2", "SCOPE_rental.read"))) == 404
            && code(mvc, get(R1).with(seat("u1", "SCOPE_other"))) == 403
            && code(mvc, get(R1)) == 401;
}
static RequestPostProcessor seat(String who, String right) {
    return jwt().jwt(j -> j.subject(who))
            .authorities(new SimpleGrantedAuthority(right));
}
/** 3. 우리가 서명한 토큰을 내요. 확인하는 코드가 진짜로 돌아요. */
static boolean signed(Web.Server s) {
    return hit(s, Mint.access(OURS, "u1", READ)) == 200
            && hit(s, Mint.access(OURS, "u2", READ)) == 404
            && hit(s, Mint.access(OURS, "u1", "other")) == 403
            && hit(s, Mint.access(THEIRS, "u1", READ)) == 401
            && hit(s, Mint.token(OURS, t -> t.audience = List.of(BILL))) == 401;
}
/** 4. 로그인해서 받은 토큰을 내요. */
static boolean issued(Web.Server s) {
    var browser = s.caller(); PortalDoor.login(browser, "u1");
    var trip = new Trip(CLIENT, WEB + "/cb", "openid " + READ);
    String body = s.caller().post("/oauth2/token",
            trip.swap(trip.go(browser).query("code"))).body();
    return hit(s, field(body, "access_token")) == 200
            && hit(s, field(body, "id_token")) == 401;
}
```

![[as-43-2_건너뛴_곳.svg]]

**정확히 말하면** `with(jwt())`는 시험용 `Jwt`를 만들어 **인증이 끝난 상태**로 넣어요. 디코더와 검증기는 불리지 않아요. 스프링 문서도 "가짜 Jwt를 만들어" 인가 규칙이 볼 수 있게 한다고 설명해요. 잘못된 도구가 아니라 **보는 곳이 다른** 도구예요.

### 결함을 심고 물어봤어요

```text out=java/WhatMocksSkip
심은 결함                     메서드      모의 사용자   서명한 토큰     발급된 토큰
결함 없음                     통과        통과          통과            통과
소유자 확인이 빠짐            알아챔      알아챔        알아챔          모름
범위 규칙이 빠짐              모름        알아챔        알아챔          모름
서명을 안 봄                  모름        모름          알아챔          알아챔
대상을 안 봄                  모름        모름          알아챔          모름
인가 서버가 대상을 안 적음    모름        모름          모름            알아챔
웹 화면의 출처를 안 적음      모름        모름          모름            모름
```

첫 줄은 멀쩡한 서버예요. 네 시험이 모두 통과해야 나머지 줄이 뜻이 있어요.

| 심은 결함 | 알아챈 시험 | 까닭 |
|---|---|---|
| 소유자 확인이 빠짐 | 왼쪽 셋 | u2로도 물어봤어요. 발급된 토큰 시험은 u1만 써요 |
| 서명을 안 봄 | 서명한 토큰, 발급된 토큰 | 다른 키의 토큰이 통했고, ID 토큰의 답이 401에서 403으로 바뀌었어요 |
| 대상을 안 봄 | 서명한 토큰만 | 대상을 비튼 토큰은 여기서만 만들어요 |
| 인가 서버가 대상을 안 적음 | 발급된 토큰만 | 우리가 찍은 토큰에는 늘 대상이 있어요 |

마지막 결함은 아무도 몰랐어요. 웹 화면의 출처가 허락 목록에서 빠졌는데, 이건 **브라우저만 지키는 규칙**이라서요([[AS-5부_세션과_브라우저_보안#^as-18|18장]]).

### 브라우저까지 띄우면 보여요

진짜 화면이 하는 일을 그대로 했어요. 로그인하러 보내고, 코드를 바꾸고, 자전거 번호를 그려요.

```js src=43-real.mjs#page
/** 웹 화면이 하는 일. 코드가 없으면 로그인하러 가고, 있으면 대여를 불러요. */
const script = AUTH => `
const b64 = b => btoa(String.fromCharCode(...new Uint8Array(b)))
  .replace(/\\+/g, '-').replace(/\\//g, '_').replace(/=/g, '');
const back = location.origin + '/cb', q = new URLSearchParams(location.search);
if (!q.has('code')) {
  const verifier = b64(crypto.getRandomValues(new Uint8Array(32)));
  const state = b64(crypto.getRandomValues(new Uint8Array(16)));
  sessionStorage.verifier = verifier; sessionStorage.state = state;
  const bytes = new TextEncoder().encode(verifier);
  const hash = await crypto.subtle.digest('SHA-256', bytes);
  location = '${AUTH}/oauth2/authorize?' + new URLSearchParams({
    response_type: 'code', client_id: 'ride-mobile', redirect_uri: back,
    scope: 'openid rental.read', state,
    code_challenge: b64(hash), code_challenge_method: 'S256' });
} else if (q.get('state') === sessionStorage.state) {
  const body = new URLSearchParams({ grant_type: 'authorization_code',
    code: q.get('code'), redirect_uri: back, client_id: 'ride-mobile',
    code_verifier: sessionStorage.verifier });
  const got = await fetch('${AUTH}/oauth2/token', { method: 'POST', body });
  const token = (await got.json()).access_token;
  const headers = { Authorization: 'Bearer ' + token };
  const r = await fetch('${AUTH}/api/rentals/R1', { headers });
  const bike = r.ok ? await r.text() : 'error ' + r.status;
  document.querySelector('#bike').textContent = bike;
}`;
```

```text out=browser/43-real
심은 결함                     화면에 보인 것      실브라우저
결함 없음                     B17                 통과
소유자 확인이 빠짐            B17                 모름
범위 규칙이 빠짐              B17                 모름
서명을 안 봄                  B17                 모름
대상을 안 봄                  B17                 모름
인가 서버가 대상을 안 적음    error 401           알아챔
웹 화면의 출처를 안 적음      못 읽음             알아챔
```

브라우저 시험은 이어짐과 출처를 알아챘어요. 하지만 소유자도 대상도 모른 채 지나갔어요. **화면이 잘 나오는 것은 안전하다는 뜻이 아니에요.**

> [!note]- 더 깊이: 기준 코드의 시험 30개를 나눠 보면
> ![[as-43-3_서른_개.svg]]
>
> `RentalTest`의 `mockPrincipalIsNotAValidatedJwt`는 이름 그대로예요. 모의 사용자가 **우리 서비스 코드에서 거절되는지** 봐요. 이 책의 서비스는 주인이 `Jwt`가 아니면 받지 않거든요. 로그인 세션 시험 7개는 토큰이 아니라 쿠키 쪽을 봐요.

### 일부러 깨 봐요: 앞 시험이 뒤 시험을 망쳐요

시험이 DB를 함께 쓸 때 생기는 일이에요. 앞 시험은 u1의 소속을 끝내고, 뒤 시험은 u1이 읽을 수 있는지 봐요.

```text out=cards/C03 part=2
시험을 도는 차례              앞 시험           뒤 시험
처음으로 안 돌려놓음          통과              실패
시험마다 처음으로 돌려놓음    통과              통과
뒤 시험부터(안 돌려놓음)      통과              통과
```

**원인**: 앞 시험이 바꾼 소속이 그대로 남았어요. 차례를 바꾸면 통과하니 "가끔 실패하는 시험"으로 보여요.

**고친 뒤**: 시험마다 처음 자료를 다시 넣어요. 기준 코드도 `@BeforeEach`에서 지우고 다시 넣어요.

**그래도 남는 위험**: 돌려놓는 것은 DB만이에요. 메모리의 세션, 기억해 둔 공개키, 시계는 따로 챙겨야 해요.

### 시험의 지도를 그려요

```mermaid
flowchart LR
    Q[무엇이 걱정인가] --> A["누가 무엇을 해도 되나"]
    Q --> B["틀린 토큰이 통하나"]
    Q --> C["두 서버가 맞물리나"]
    Q --> D["화면에서 되나"]
    A --> A1[메서드, 모의 사용자: 많이]
    B --> B1[서명한 토큰: 칸마다 하나]
    C --> C1[발급된 토큰: 대표 로그인]
    D --> D1[실브라우저: 가장 중요한 길 하나]
```

### 무엇을 고를까요

| 걱정 | 시험 | 몇 개 |
|---|---|---|
| 권한 행렬의 칸들 | 모의 사용자나 서명한 토큰 | 칸마다 하나([[AS-17부_검증과_설계_검토#^as-64\|64장]]) |
| 토큰의 칸마다 거절 | 서명한 토큰 | 칸마다 하나 |
| 인가 서버 설정이 바뀜 | 발급된 토큰 | 앱마다 하나 |
| 쿠키, 출처, 리다이렉트 | 실브라우저 | 가장 중요한 길 한둘 |

> [!example] 실무에서 만나면
> 시험이 몇 개인지보다 이 질문이 나아요. "`JwtDecoder`가 아무거나 받게 바꾸면 **무엇이 빨개지나요?**" 한 번 바꿔 돌려 보세요. 모두 초록이면 토큰 확인을 보는 시험이 없는 거예요. 확인이 끝나면 꼭 되돌려요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | 시험 종류를 정한 표준은 없어요. OWASP ASVS는 확인할 요구 사항을, WSTG는 살펴볼 방법을 알려 줘요 |
| **프레임워크 기본값** | `jwt()`는 처음에 `scope`가 `read`인 가짜 토큰을 넣고 디코더를 안 불러요 |
| **이 책의 선택** | 규칙은 서명한 토큰으로도 봐요. 토큰 하나 찍는 비용이 작아서요 |
| **여러분이 정할 것** | 건너뛴 자리의 목록, 결함을 심어 보는 때 |

### 한 장으로 정리하면

| 질문 | 시험의 종류를 나누기 |
|---|---|
| **나온 배경** | 시험은 초록인데 운영에서 남의 토큰이 통했어요 |
| **푸는 문제** | 시험이 안 본 자리를 드러내요 |
| **움직이는 방법** | 종류마다 건너뛴 자리를 적고, 결함을 심어 확인해요 |
| **장점** | 빠른 시험과 이은 시험이 서로 메워요 |
| **단점과 한계** | 생각 못 한 결함은 심을 수도 없어요 |
| **맞는 때** | 로그인과 권한이 걸린 모든 코드 |
| **맞지 않는 때** | 모든 규칙을 실브라우저로 보려는 것. 느리고 자주 흔들려요 |
| **대안과 맞바꿈** | 결함을 저절로 심는 도구(변이 시험). 넓게 보지만 오래 걸려요 |

### 스스로 확인하기

**핵심 세 문장**

1. 모의 사용자는 확인이 끝난 사람을 앉히는 거예요.
2. 통과한 시험 옆에 건너뛴 자리를 함께 적어요.
3. 결함을 심어서 빨개지는 것을 봐야 시험이에요.

**직접 풀어 보기**: 처음 질문에 답해 보세요. 그리고 여러분의 보안 시험 하나를 골라 진짜로 지나는 자리와 건너뛴 자리를 적어 보세요. 다른 업무로는 [[AS_연습문제#^ex-43|연습문제 43]], 답은 [[AS_연습문제_해설#^sol-43|해설 43]].

**면접 질문**: "인증과 인가를 테스트할 때 모의 사용자만 쓰면 무엇을 놓치나요?" 꼬리 질문까지 [[AS_면접_질문#^iv-43|면접 질문 43]]에 있어요.

**이 장의 실습**: [[AS_실습_과제와_기록#^c02|C02]] 기준 파일을 새 폴더에서 돌리기, [[AS_실습_과제와_기록#^c03|C03]] 소속 넷과 대여 셋, [[AS_실습_과제와_기록#^c04|C04]] 세션과 두 가지 토큰

**다음 장으로**: 토큰을 내주고 확인하는 것까지 이어졌어요. 이제 그 토큰을 **얼마나 살려 둘지** 정해요.

### 출처

- [Spring OAuth 2.0 시험](https://docs.spring.io/spring-security/reference/servlet/test/mockmvc/oauth2.html): `jwt()`가 넣는 것
- [OWASP WSTG](https://owasp.org/www-project-web-security-testing-guide/), [OWASP ASVS](https://owasp.org/www-project-application-security-verification-standard/)
- 실행한 것: `ch43.WhatMocksSkip`, `browser/43-real`, 기준 코드의 시험 30개. **증거의 수준**: 결함 여섯 개를 심어 실행. 알아챈 결과는 각 시험에 무엇을 적었는지에 달려 있어요. 브라우저는 Chromium 하나예요. 확인한 날 2026-12-25

---
