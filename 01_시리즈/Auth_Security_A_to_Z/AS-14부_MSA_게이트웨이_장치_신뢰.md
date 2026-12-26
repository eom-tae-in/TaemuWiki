---
tags: [java, spring, security, msa, gateway, iot]
---
# 14부. MSA, 게이트웨이, 장치 신뢰 ^part-14

이전: [[AS-13부_브라우저_모바일_실시간_연결|13부]] · [[AS_학습_로드맵|학습 로드맵]] · 다음: [[AS-15부_애플리케이션과_데이터_보호|15부]]

> [!abstract] 14부에서 할 수 있게 되는 일
> 지금까지는 앱이 서버 하나를 불렀어요. 서비스가 여럿이면 **서비스가 서비스를** 부르고, 끝에는 **자물쇠**가 있어요. "안쪽에서 온 요청이니까 괜찮다"는 말을 하나씩 근거로 바꿔요.

![[as-p14_네_관계.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[AS-14부_MSA_게이트웨이_장치_신뢰#^as-52\|52장]] | 게이트웨이가 로그인했으면 내부 서비스는 안전할까? | 안쪽 서비스가 믿는 것을 적고, 위조와 직접 부름을 막아요 |
| [[AS-14부_MSA_게이트웨이_장치_신뢰#^as-53\|53장]] | 서비스끼리 호출할 때 누구의 권한을 쓰나? | 서비스 자신의 일과 사람을 대신하는 일을 나눠요 |
| [[AS-14부_MSA_게이트웨이_장치_신뢰#^as-54\|54장]] | 이벤트와 캐시를 권한 근거로 써도 될까? | 옛 답으로 허락하는 시간을 계산하고 줄여요 |
| [[AS-14부_MSA_게이트웨이_장치_신뢰#^as-55\|55장]] | 자전거 잠금장치를 어떻게 믿을까? | 사람, 장치, 명령의 근거를 따로 확인해요 |

> [!note] 이번 부의 실험
> 게이트웨이는 진짜 nginx, 캐시 알림은 진짜 Redis, 서비스 사이의 연결은 진짜 상호 TLS로 돌렸어요. 모두 이 컴퓨터 한 대 안이에요. 자물쇠는 프로그램으로 만든 가짜이고, 진짜 자전거와 네트워크 장비는 쓰지 않았어요.

---

## 52장. 게이트웨이가 로그인했으면 내부 서비스는 안전할까? ^as-52

**먼저 알면 좋은 것**: [[AS-2부_신뢰_경계와_개인정보_최소화#^as-05|05장]]의 믿으면 안 되는 머리글, [[AS-10부_토큰_형식과_검증_정책#^as-39|39장]]의 토큰 검증, [[AS-7부_사용자_지역_자원별_인가_모델#^as-26|26장]]의 객체 권한 · 이전 [[AS-13부_브라우저_모바일_실시간_연결#^as-51|51장]] · 다음 [[AS-14부_MSA_게이트웨이_장치_신뢰#^as-53|53장]]

### 먼저 답부터

**아니요. 게이트웨이는 토큰이 맞는지까지만 알아요. 누가 불렀는지, 나에게 온 것인지, 이 사람의 대여인지는 안쪽 서비스가 스스로 확인해요.**

![[as-52-1_세_가지_확인.svg]]

- 안쪽 서비스는 게이트웨이를 **거치지 않고도** 불릴 수 있어요.
- 머리글에 적힌 이름은 **누가 적었는지**까지 확인해야 근거가 돼요.
- "이 대여가 이 사람의 것인가"는 **대여 표를 가진 쪽**만 알아요.

### 먼저 예상해 보세요

> 사내 포털 앞에 게이트웨이를 뒀어요. 로그인한 사람의 번호를 `X-User-Id`에 적어 안쪽 서비스로 넘겨요. 안쪽 서비스는 방화벽 안에 있어요. 어떤 서비스 하나가 뚫리면 무엇까지 할 수 있을까요?

**업무에 물어볼 것**: 안쪽 서비스를 부를 수 있는 것은 모두 몇 개인가요? 게이트웨이를 안 거치는 길(배치, 운영 도구, 점검용 포트)이 있나요?

**이번 장에서 바뀌는 것**: 대여 서비스의 업무 코드는 그대로예요. **문**이 무엇을 믿는지만 바꿔요.

### 게이트웨이는 문 앞에서 한 번 거르는 서버예요

**게이트웨이**(API Gateway)는 모든 바깥 요청을 먼저 받아 안쪽 서비스로 나눠 주는 서버예요. 서비스가 열 개면 토큰 확인, 요청 수 제한, 주소 나누기를 열 번 만들게 돼요. 그것을 한곳에 모으려고 나왔어요.

nginx의 `auth_request`는 요청마다 확인 창구에 먼저 묻고, 2xx면 통과, 401이나 403이면 그대로 막아요.

```mermaid
sequenceDiagram
    participant A as 시민 앱
    participant G as 게이트웨이(nginx)
    participant K as 확인 창구
    participant R as 대여 서비스
    A->>G: GET /rentals/R1 + 바깥 토큰
    G->>K: 이 토큰 맞나요
    K-->>G: 200, u1, 내부용 토큰
    G->>R: GET /rentals/R1 + 내부용 토큰
    R->>R: 서명, 대상, 이 사람의 대여인가
    R-->>A: 200
```

```text out=java/Gateway part=1
토큰 없이 게이트웨이로: 401
확인 창구를 밖에서 바로: 404
```

확인 창구는 `internal`이라 밖에서 부르면 404예요.

**정확히 말하면** 게이트웨이가 하는 것은 **인증과 큰 거름**이에요. OWASP도 "세밀한 인가는 업무 정보가 있는 서비스에 두고, 게이트웨이를 건너뛰는 직접 접근을 막으라"고 해요.

### 안쪽이 무엇을 믿는지, 다섯 가지로 견줘요

같은 대여 서비스 앞에 문 다섯을 만들고, nginx 하나가 다섯 길로 나눠 보내요.

```java src=ch52/Gateway#conf
static final String CONF = """
        server {
          listen PORT;
          location = /_check {             # 확인 창구. 밖에서는 못 불러요
            internal;
            proxy_pass http://CHECK/check;
            proxy_pass_request_body off;
            proxy_set_header Content-Length "";
          }
          auth_request     /_check;        # 아래 길은 모두 먼저 물어봐요
          auth_request_set $who   $upstream_http_x_user_id;
          auth_request_set $inner $upstream_http_x_inner_token;

          location /raw/ {                 # 1. 온 머리글을 그대로
            proxy_pass http://TRUST/;
          }
          location /set/ {                 # 2. 확인한 이름으로 덮어씀
            proxy_set_header X-User-Id $who;
            proxy_set_header Authorization "";
            proxy_pass http://TRUST/;
          }
          location /mtls/ {                # 3. 2 + 게이트웨이의 인증서
            proxy_set_header X-User-Id $who;
            proxy_set_header Authorization "";
            proxy_ssl_certificate     /lab/it.crt;
            proxy_ssl_certificate_key /lab/it.key;
            proxy_ssl_trusted_certificate /lab/ca.crt;
            proxy_ssl_verify on;           # 안쪽 서버도 확인해요
            proxy_ssl_name rental.internal.test;
            proxy_pass https://TLS/;
          }
          location /inner/ {               # 4. 게이트웨이가 서명한 토큰
            proxy_set_header X-User-Id "";
            proxy_set_header Authorization "Bearer $inner";
            proxy_pass http://INNER/;
          }
          location /pass/ {                # 5. 원래 토큰을 그대로
            proxy_set_header X-User-Id "";
            proxy_pass http://PASS/;
          }
        }""";
```

네 가지로 공격했어요. 모두 u2의 대여 `R2`를 노려요.

| 공격 | 한 일 |
|---|---|
| **머리글 위조** | u1이 자기 토큰을 내면서 `X-User-Id: u2`를 함께 적어요 |
| **직접 부름** | 게이트웨이를 거치지 않고 안쪽 주소를 바로 불러요 |
| **다른 서비스** | 뚫린 알림 서비스가 자기가 가진 인증서와 토큰을 써요 |
| **남의 R2** | u1이 아무 꾸밈 없이 R2를 달라고 해요 |

![[as-52-2_다섯_방식.svg]]

```text out=java/Gateway part=2
안쪽 서비스가 믿는 것   본인 R1  머리글 위조 직접 부름   다른 서비스  남의 R2
머리글을 그대로 넘김    200      200         200         200          404
확인한 이름으로 덮어씀  200      404         200         200          404
덮어씀 + 상호 TLS       200      404         연결 거절   403          404
내부용 서명 토큰        200      404         401         401          404
원래 토큰을 그대로      200      404         401         200          404
```

하나씩 보면 이래요.

- **머리글을 그대로 넘기면** 바깥 사람이 적은 이름이 안까지 들어가요.
- **덮어쓰면** 바깥의 위조는 막지만, 안쪽 주소를 아는 쪽은 여전히 u2가 될 수 있어요.
- **상호 TLS를 더하면** 게이트웨이의 인증서가 없는 연결은 시작도 못 해요.
- **내부용 서명 토큰**은 보낸 쪽이 아니라 **토큰 자체**를 확인해요. 알림 서비스 앞으로 온 토큰은 대상이 달라 안 통해요.
- **원래 토큰을 그대로** 넘기면 서비스마다 확인할 수 있어요. 대신 그 토큰을 받아 본 모든 서비스가 다른 서비스에 다시 쓸 수 있어요.

### 상호 TLS는 "누가 연결했나"까지 봐야 해요

**상호 TLS**(mTLS)는 서버뿐 아니라 부르는 쪽도 인증서를 내는 연결이에요([[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-08|08장]]). 사내 인증 기관이 서비스마다 하나씩 줘요.

```java src=ch52/Gateway#x509
@Bean SecurityFilterChain door(HttpSecurity http) throws Exception {
    return http
            .x509(x -> x.userDetailsService(name ->     // 인증서의 CN
                    User.withUsername(name).password("")
                            .authorities("CALLER_" + name).build()))
            .authorizeHttpRequests(a -> a
                    .anyRequest().hasAuthority("CALLER_gateway"))
            .build();
}
```

```text out=java/Gateway part=3
상호 TLS에서 인증서의 이름은 안 보면: 다른 서비스 200
```

"사내 인증서만 있으면 통과"로 두면 뚫린 알림 서비스도 게이트웨이 행세를 할 수 있어요. 그래서 인증서의 **이름**이 `gateway`인지까지 봤어요.

> [!note]- 더 깊이: 스프링 부트에서 상호 TLS를 켜는 설정
> ```properties
> server.ssl.key-store=file:/run/secrets/rental.p12
> server.ssl.key-store-password=${RENTAL_STORE_PASSWORD}
> server.ssl.trust-store=file:/run/secrets/internal-ca.p12
> server.ssl.trust-store-password=${CA_STORE_PASSWORD}
> server.ssl.client-auth=need
> ```
> - `need`는 인증서가 없으면 연결을 끊고, `want`는 있으면 보고 없으면 그냥 들여요. 한 서버에 사람의 문과 서비스의 문이 함께 있으면 `want`로 두고 문마다 따로 검사해요([[AS-14부_MSA_게이트웨이_장치_신뢰#^as-55|55장]]).
> - `trust-store`에는 **사내 인증 기관만** 넣어요. 공개 인증 기관까지 넣으면 아무나 산 인증서가 통과해요.
> - 스프링의 `x509()`는 처음에 인증서의 `CN`을 이름으로 써요.
> - 인증서는 기한이 있어요. 새것으로 바꾸는 일을 자동으로 하지 않으면 어느 날 모든 연결이 한꺼번에 끊겨요.
> - 게이트웨이도 **안쪽 서버의 인증서**를 확인해야 해요. nginx의 `proxy_ssl_verify`는 처음에 꺼져 있어요.

### 내부용 토큰은 바깥 토큰보다 짧고 좁아요

확인 창구가 바깥 토큰을 확인한 뒤, 안쪽에서만 쓸 토큰을 새로 만들어요.

![[as-52-3_토큰을_갈아_끼움.svg]]

```java src=ch52/Gateway#desk
/** 바깥 토큰을 확인하고, 안쪽에서 쓸 이름과 짧은 토큰을 돌려줘요. */
@GetMapping("/check")
void check(Principal who, HttpServletResponse out) {
    out.setHeader("X-User-Id", who.getName());
    out.setHeader("X-Inner-Token", Mint.token(gatewayKey, s -> {
        s.issuer = INNER; s.sub = who.getName(); s.client = "gateway";
        s.audience = List.of(RENTAL);             // 갈 곳 하나만
        s.until = 60;                             // 1분
    }));
}
```

받는 쪽은 세 가지를 확인해요. 게이트웨이가 냈는지, **나에게** 온 것인지, 기한 안인지예요.

```java src=ch52/Gateway#inner
@Bean SecurityFilterChain door(HttpSecurity http) throws Exception {
    return http.authorizeHttpRequests(a -> a.anyRequest().authenticated())
            .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults()))
            .build();
}
@Bean JwtDecoder decoder(Trusted from) {
    var decoder = NimbusJwtDecoder.withPublicKey(from.key())
            .validateType(false).build();
    decoder.setJwtValidator(JwtValidators.createAtJwtValidator()
            .issuer(from.issuer())          // 게이트웨이가 낸 것
            .audience(from.audience())      // 나(대여 서비스)에게 온 것
            .clientId(from.client()).build());
    return decoder;
}
```

**정확히 말하면** 이 토큰도 가진 사람이 쓰는 표예요. 1분 안에 대여용 토큰을 훔치면 대여 서비스에서 통해요. 그래서 중요한 곳에서는 상호 TLS와 함께 써요([[AS-14부_MSA_게이트웨이_장치_신뢰#^as-53|53장]]).

### 일부러 깨 봐요: "게이트웨이가 다 봤겠지"

대여 서비스에서 "이 사람의 대여인가"를 묻는 줄을 뺐어요. 문은 다섯 가지 그대로예요.

```java src=ch52/Gateway#rental
/** 안쪽의 대여 서비스. 문이 어떤 방법이든 업무 코드는 같아요. */
@RestController static class Rental {
    static final Map<String, String> OWNER = Map.of("R1", "u1", "R2", "u2");

    @GetMapping("/rentals/{id}")
    String mine(@PathVariable String id, HttpServletRequest q) {
        if (!who(q).equals(OWNER.get(id)))                        // 객체 권한
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return id;
    }
    @GetMapping("/unchecked/{id}")
    String any(@PathVariable String id, HttpServletRequest q) {
        who(q);
        return id;               // "게이트웨이가 다 봤겠지"
    }
    /** 토큰 문이면 검증한 토큰의 주인, 머리글 문이면 적혀 온 이름. */
    static String who(HttpServletRequest q) {
        var user = q.getUserPrincipal() instanceof JwtAuthenticationToken t
                ? t.getName() : q.getHeader("X-User-Id");
        if (user == null)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return user;
    }
}
```

```text out=java/Gateway part=4
객체 권한을 안 보는 서비스: u1이 남의 R2를 불러요
머리글을 그대로 넘김    200
확인한 이름으로 덮어씀  200
덮어씀 + 상호 TLS       200
내부용 서명 토큰        200
원래 토큰을 그대로      200
```

**원인**: 다섯 방식 모두 "이 요청은 u1의 것"까지만 알려 줘요. R2가 u1의 것인지는 아무도 안 봤어요. 게이트웨이는 대여 표를 모르니 볼 수도 없어요.

**고친 뒤**: 객체 권한은 대여 서비스가 대여를 찾는 문장 안에서 확인해요([[AS-7부_사용자_지역_자원별_인가_모델#^as-26|26장]]). 위의 표에서 "남의 R2"가 모두 404인 까닭이 이 줄이에요.

**그래도 남는 위험**: 게이트웨이나 확인 창구가 뚫리면 누구의 이름이든 적을 수 있어요. 서명 키는 확인 창구만 갖고, 위험한 일(결제, 권한 바꾸기)은 안쪽에서 바깥 로그인을 다시 확인하게 해요.

### 신뢰 계약을 한 장에 적어요

"안쪽이니까"를 없애려면 받는 쪽이 무엇을 믿는지 글로 적어요. 대여 API의 계약은 이래요.

| 항목 | 계약 | 확인하는 쪽 |
|---|---|---|
| **부르는 쪽** | 게이트웨이뿐. 인증서의 이름 `gateway` | 대여 서비스의 문 |
| **사람** | 내부용 토큰의 `sub`. `X-User-Id`는 안 봄 | 대여 서비스의 문 |
| **대상과 기한** | `aud`는 `rental-internal`, 1분 | 대여 서비스의 문 |
| **객체 권한** | 지역, 소속, 빌린 사람 | 대여 서비스의 SQL |
| **지우는 머리글** | `X-User-Id`, `X-Forwarded-*` | 게이트웨이 |
| **다른 길** | 배치와 운영 도구는 자기 인증서와 자기 범위로 | 대여 서비스의 문 |
| **실패할 때** | 확인 창구가 멈추면 막음. 건너뛰지 않음 | 게이트웨이 |

> [!note]- 더 깊이: 게이트웨이가 요청을 바꿀 때 놓치는 것
> - nginx는 바깥에서 온 머리글을 **거의 그대로** 뒤로 넘겨요. 안쪽에서 뜻이 있는 이름은 하나씩 덮어쓰거나 비워야 해요.
> - 새 길(`location`)을 더할 때 `proxy_set_header`를 하나라도 적으면 위에서 적은 것이 안 내려와요. 위조를 막던 줄도 함께 사라질 수 있어요.
> - 주소를 바꾸면 요청마다 서명하는 방식(DPoP, [[AS-13부_브라우저_모바일_실시간_연결#^as-49|49장]])이 깨져요. 앱이 서명한 주소와 서버가 본 주소가 달라지기 때문이에요. 서버가 바깥 주소를 알도록 `X-Forwarded-*`를 믿을 곳에서만 받게 해요([[AS-2부_신뢰_경계와_개인정보_최소화#^as-05|05장]]).
> - 게이트웨이와 뒤의 서버가 주소를 다르게 읽으면(`//`, `%2F`, 끝의 `/`) 앞에서 막은 길이 뒤에서 열려요. 그래서 뒤에서도 막아요.

### 무엇을 고를까요

| 상황 | 고를 것 | 까닭 |
|---|---|---|
| 서비스가 하나둘 | 원래 토큰을 넘기고 각자 확인 | 더 만들 것이 없어요 |
| 서비스가 여럿, 로그인 방법도 여럿 | 내부용 서명 토큰 | 안쪽은 한 모양만 알면 돼요 |
| 돈이나 권한을 다루는 서비스 | 상호 TLS + 내부용 토큰 | 연결과 사람을 따로 증명 |
| 고칠 수 없는 옛 프로그램 | 덮어쓴 머리글 + 상호 TLS + 이름 확인 | 토큰을 못 읽는 프로그램이에요 |
| 어느 방식이든 | 객체 권한은 서비스에서 | 대여 표가 거기 있어요 |

> [!example] 실무에서 만나면
> "방화벽 안이라 괜찮아요"라는 말을 들으면 이렇게 물어요. **"안쪽 서비스 하나가 뚫리면 `curl` 한 줄로 무엇을 할 수 있나요?"** 답이 "아무나 될 수 있다"라면, 그 회사의 보안은 가장 약한 서비스 하나와 같아요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | 중간 서버가 적는 머리글을 이용자가 못 바꾸게(ASVS 4.1.3), 토큰의 대상을 좁히고 받는 쪽이 확인(RFC 9700 2.3절), 믿는 머리글은 지우고 새로 적고 건너뛰지 못하게(OWASP) |
| **프레임워크 기본값** | nginx `auth_request`는 2xx 통과, 401·403 거절. `proxy_ssl_verify`는 꺼짐. 스프링 `x509()`는 `CN`을 읽음 |
| **이 책의 선택** | 내부용 토큰 1분, 대상 하나, 인증서 이름 확인 |
| **여러분이 정할 것** | 안쪽 서비스마다 부를 수 있는 쪽의 목록 |

### 한 장으로 정리하면

| 질문 | 게이트웨이와 안쪽 서비스의 신뢰 |
|---|---|
| **나온 배경** | 서비스마다 로그인 확인을 만들다 보니 서로 달라졌어요 |
| **푸는 문제** | 바깥 요청을 한곳에서 거르고, 안쪽에는 확인된 이름을 전해요 |
| **움직이는 방법** | 게이트웨이가 확인하고, 서명한 토큰이나 상호 TLS로 전달해요 |
| **장점** | 바깥 규칙을 한곳에서 바꿔요 |
| **단점과 한계** | 한곳이 멈추면 모두 멈추고, 업무 규칙은 못 봐요 |
| **맞는 때** | 서비스가 여럿이고 바깥 문이 하나일 때 |
| **맞지 않는 때** | 서비스 하나. 그 서비스가 바로 확인하면 돼요 |
| **대안과 맞바꿈** | 서비스마다 바깥 토큰을 확인하기. 단순하지만 토큰이 여러 곳을 돌아다녀요 |

### 스스로 확인하기

**핵심 세 문장**

1. 게이트웨이는 토큰을 보고, 서비스는 그 사람의 것인지를 봐요.
2. 머리글은 누가 적었는지 증명될 때만 근거예요.
3. 안쪽 서비스 하나가 뚫려도 다른 서비스가 스스로 막아야 해요.

**직접 풀어 보기**: 처음 질문의 사내 포털에서 다섯 방식 가운데 무엇을 쓰고 있는지 고르고, 네 공격의 결과를 적어 보세요. [[AS_연습문제#^ex-52|연습문제 52]], [[AS_연습문제_해설#^sol-52|해설 52]].

**면접 질문**: "API 게이트웨이에서 인증을 하면 내부 서비스는 인증을 안 해도 됩니까?" 꼬리 질문까지 [[AS_면접_질문#^iv-52|면접 질문 52]]에 있어요.

**이 장의 실습**: `./run ch52.Gateway`. `hasAuthority("CALLER_gateway")`를 `authenticated()`로 바꿔 알림 서비스가 들어오는지 보세요. 과제는 [[AS_실습_과제와_기록#^j02|J02]]예요.

**다음 장으로**: 게이트웨이 뒤에서는 서비스가 서비스를 불러요. 대여 서비스가 정산 서비스를 부를 때는 누구의 권한으로 불러야 할까요?

### 출처

- [nginx auth_request](https://nginx.org/en/docs/http/ngx_http_auth_request_module.html), [nginx proxy 모듈](https://nginx.org/en/docs/http/ngx_http_proxy_module.html)
- [RFC 9700 2.3절 접근 토큰의 권한 제한](https://www.rfc-editor.org/rfc/rfc9700.html#section-2.3), [OWASP ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 4.1.3
- OWASP [마이크로서비스 보안](https://cheatsheetseries.owasp.org/cheatsheets/Microservices_Security_Cheat_Sheet.html), [신원 전달 방식](https://cheatsheetseries.owasp.org/cheatsheets/Identity_Propagation_Patterns_Cheat_Sheet.html)
- [스프링 시큐리티 X.509 인증](https://docs.spring.io/spring-security/reference/servlet/authentication/x509.html)
- 실행한 것: `ch52.Gateway`(nginx 1.29, 스프링 앱 여섯). **증거의 수준**: 다섯 방식과 네 공격은 이 컴퓨터에서 실행. 방화벽이나 네트워크 정책으로 직접 접근을 막는 것은 돌려 보지 않았어요. 확인한 날 2026-12-25

---

## 53장. 서비스끼리 호출할 때 누구의 권한을 쓰나? ^as-53

**먼저 알면 좋은 것**: [[AS-1부_한_번의_요청으로_이해하는_인증과_인가#^as-03|03장]]의 사람과 프로그램, [[AS-8부_OAuth_권한_위임#^as-31|31장]]의 클라이언트 자격 증명, [[AS-11부_Spring_인가_서버와_자원_서버#^as-40|40장]]의 토큰 대상 · 이전 [[AS-14부_MSA_게이트웨이_장치_신뢰#^as-52|52장]] · 다음 [[AS-14부_MSA_게이트웨이_장치_신뢰#^as-54|54장]]

### 먼저 답부터

**사람이 없는 일이면 서비스 자신의 권한으로, 사람을 대신하는 일이면 그 사람의 권한 안에서 불러요. 대신할 때는 원래 토큰을 그대로 넘기지 않고, 받는 서비스에 맞춘 토큰으로 바꿔요.**

![[as-53-1_네_가지_자격.svg]]

- **연결**(상호 TLS)은 어느 서비스인지, **토큰**은 누구를 위해 무엇을 하는지 알려 줘요.
- 바꾼 토큰에는 **주인과 대신하는 쪽**이 함께 적혀요.
- 서비스 하나에 모든 권한을 주면, 남의 부탁을 **자기 힘으로** 들어주게 돼요.

### 먼저 예상해 보세요

> 매일 밤 보고서를 만드는 배치가 있어요. 낮에는 관리자가 화면에서 "지금 만들기"를 눌러 같은 프로그램을 부르기도 해요. 두 경우에 정산 서비스가 봐야 하는 권한이 같을까요?

**업무에 물어볼 것**: 이 호출은 누가 시킨 일인가요? 그 사람이 회사를 나가도 돌아야 하나요? 기록에는 누구의 이름이 남아야 하나요?

**이번 장에서 바뀌는 것**: 서비스가 하나 늘어요. 대여 서비스가 **정산 서비스**(포인트)를 불러요.

### 부르는 까닭이 둘이면 자격도 둘이에요

| | 서비스 자신의 일 | 사람을 대신하는 일 |
|---|---|---|
| **보기** | 밤마다 지역별 포인트 합계 | u1의 화면에 u1의 포인트 |
| **권한의 한계** | 그 서비스에 준 범위 | **그 사람의 권한과 서비스에 준 범위가 겹치는 만큼** |
| **토큰의 주인(`sub`)** | 서비스 | 사람 |
| **사람이 나가면** | 계속 돎 | 멈춤 |
| **받는 방법** | 클라이언트 자격 증명([[AS-8부_OAuth_권한_위임#^as-31\|31장]]) | 토큰 교환 |

정산 서비스는 두 종류를 이렇게 갈라요.

```java src=ch53/FourCalls#point
static final Map<String, Integer> POINTS = Map.of("u1", 320, "u2", 90);
static final Map<String, String> MANAGES = Map.of("m1", "A");

@RestController static class Api {
    @PreAuthorize("hasAuthority('SCOPE_point.read')")
    @GetMapping("/points/mine")
    int mine(@AuthenticationPrincipal Jwt who) {
        return found(POINTS.get(who.getSubject()));
    }
    @PreAuthorize("hasAuthority('SCOPE_point.report')")
    @GetMapping("/points/regions/{region}")
    int region(@PathVariable String region,
               @AuthenticationPrincipal Jwt who) {
        boolean itself = who.getSubject()          // 서비스 자기 자신의 토큰
                .equals(who.getClaimAsString("client_id"));
        boolean manager = region.equals(MANAGES.get(who.getSubject()));
        return found(itself || manager ? 410 : null);
    }
    static int found(Integer value) {
        if (value == null)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return value;
    }
}
```

`region`에서 주인과 클라이언트의 이름이 같으면 서비스 자신의 토큰이에요. 사람이면 그 지역의 관리자인지 더 봐요.

**정확히 말하면** 이 구분은 사람의 번호와 서비스의 이름이 절대 겹치지 않을 때만 맞아요. RFC 9700은 인가 서버가 클라이언트에게 이 이름을 마음대로 고르지 못하게 하라고 해요(SHOULD NOT).

### 네 방법으로 불러 봐요

정산 서비스는 상호 TLS로만 열려 있어요. 그 위에서 토큰을 네 가지로 바꿔 불렀어요.

```text out=java/FourCalls part=2
정산 서비스를 부르는 방법               내 포인트   A 지역 합계
1. 배치: 자기 토큰                      403         200
2. 대여: u1의 토큰을 그대로             401         401
3. 대여: u1을 대신하는 토큰             200         403
4. 대여: 인증서만, 토큰 없이            401         401
   인증서 없이 u1을 대신하는 토큰       연결 거절   연결 거절
```

- **배치 자신의 토큰**으로는 합계가 200이고 "내 포인트"는 403이에요. 배치에게는 "나"가 없어요.
- **u1의 토큰을 그대로** 넘기면 401이에요. 그 토큰의 대상은 대여 API예요.
- **u1을 대신하는 토큰**은 u1의 포인트만 열어요. 지역 합계는 범위가 없어 403이에요.
- **인증서만** 내면 401이에요. 대여 서비스인 것은 알지만 누구를 위해 왔는지 몰라요.
- **인증서 없이** 토큰만 내면 연결부터 안 돼요.

"원래 토큰을 받아 주게 정산의 확인을 느슨하게 하자"는 유혹이 커요. 그러면 정산으로 간 토큰으로 대여까지 부를 수 있게 돼요([[AS-10부_토큰_형식과_검증_정책#^as-37|37장]]).

### 토큰 교환은 "이 사람을 대신한다"고 밝히고 바꾸는 거예요

**토큰 교환**(Token Exchange, RFC 8693)은 가진 토큰을 인가 서버에 내고 다른 서비스용 토큰을 받는 방법이에요. 원래 토큰(`subject_token`)과 내 토큰(`actor_token`)을 함께 내요.

```mermaid
sequenceDiagram
    participant A as 시민 앱
    participant R as 대여 서비스
    participant I as 인가 서버
    participant P as 정산 서비스
    A->>R: 내역 + u1의 토큰
    R->>I: u1의 토큰 + 내 토큰
    I->>I: 바꿔 줘도 되나
    I-->>R: 정산용 토큰
    R->>P: 정산용 토큰
    P-->>R: 320
    R-->>A: 대여 내역과 포인트
```

```java src=ch53/FourCalls#exchange
/** 사람의 토큰을 정산 서비스용 토큰으로 바꿔요. 내가 대신한다는 것도 적어요. */
static Web.Reply exchange(Web.Caller auth, String person, String mine,
                          String scope) {
    String access = "urn:ietf:params:oauth:token-type:access_token";
    return auth.post("/oauth2/token", Map.of(
            "grant_type", "urn:ietf:params:oauth:grant-type:token-exchange",
            "client_id", "rental-service",
            "subject_token", person, "subject_token_type", access,
            "actor_token", mine, "actor_token_type", access,
            "scope", scope));
}
static Web.Reply itself(Web.Caller auth, String name, String scope) {
    return auth.post("/oauth2/token", Map.of("grant_type",
            "client_credentials", "client_id", name, "scope", scope));
}
```

![[as-53-3_토큰이_달라진_칸.svg]]

```text out=java/FourCalls part=1
토큰에 적힌 것
  u1의 원래 토큰
    sub=u1  act=없음
    aud=rental.example.test  scope=[rental.read]  묶음=없음
  배치 자신의 토큰
    sub=report-batch  act=없음
    aud=point.internal.test  scope=[point.report]  묶음=인증서
  u1을 대신하는 토큰
    sub=u1  act=rental-service
    aud=point.internal.test  scope=[point.read]  묶음=인증서
```

`act`는 **대신하는 쪽**이에요. 정산의 기록에 "u1이 봤다"가 아니라 "u1을 대신해 대여 서비스가 봤다"고 남길 수 있어요.

> [!note]- 더 깊이: 대신하기와 되기는 달라요
> RFC 8693은 둘을 나눠요.
> - **위임**(delegation): 대여 서비스가 자기 신분을 지닌 채 u1을 대신해요. 토큰에 `sub`와 `act`가 함께 있어요.
> - **가장**(impersonation): 받는 쪽에서 보면 그냥 u1이에요. `act`가 없어요. 고객 상담원이 이용자 화면을 보는 기능이 이렇게 되면, 누가 봤는지 기록이 안 남아요.
>
> 대신이 여러 번 이어지면 `act` 안에 `act`가 들어가요. 권한을 정할 때는 **맨 바깥**의 대신하는 쪽만 보고, 안쪽은 기록으로만 써요(MUST).

### 바꿀 때 권한이 넓어지지 않는지 우리가 봐야 해요

u1은 **읽기**만 허락했어요. 대여 서비스가 그 토큰으로 "포인트 쓰기"를 부탁했어요.

```text out=java/FourCalls part=5
토큰 바꾸기를 부탁                                  인가 서버의 답
배치가 u1의 토큰을 바꾸려 함                        400 unauthorized_client
읽기만 허락한 u1의 토큰으로 point.spend(처음 값)    200 넓어진 토큰
같은 부탁, 원래 범위와 견주게 한 뒤                 400 invalid_scope
point.read는 그대로                                 200
```

처음 값에서는 **200**이에요. 스프링 인가 서버는 요청한 범위가 **대여 서비스에 등록돼 있는지**만 보고, 사람이 허락한 범위와는 견주지 않았어요. 두 서비스의 범위 이름이 다르니 무엇이 무엇에 해당하는지 서버가 알 수 없어요. 그래서 표를 우리가 적어요.

```java src=ch53/FourCalls#narrow
/** 바꿔 줄 범위마다, 원래 토큰에 있어야 하는 범위. */
static final Map<String, String> NEEDS = Map.of(
        "point.read", "rental.read",
        "point.report", "rental.read",
        "point.spend", "rental.return");

static void noMoreThanAsked(JwtEncodingContext ctx) {
    var had = ctx.getAuthorization().getAuthorizedScopes();
    for (String want : ctx.getAuthorizedScopes())
        if (!had.contains(NEEDS.get(want)))
            throw new OAuth2AuthenticationException("invalid_scope");
}
```

**정확히 말하면** 이것은 표준을 어긴 것이 아니에요. RFC 8693은 무엇을 허락할지를 인가 서버의 정책에 맡겨요. OWASP는 "교환을 허락하고 권한을 좁히는 일은 발급하는 쪽이 해야 한다"고 해요. 배치의 `unauthorized_client`는 교환을 등록하지 않은 클라이언트라서예요.

### 상호 TLS는 연결을, 토큰은 일을 증명해요

바꾼 토큰도 훔치면 쓸 수 있어요. 그래서 토큰에 **대여 서비스의 인증서 지문**을 적어 뒀어요(`cnf`, RFC 8705). 다른 인증서로 온 연결에서는 안 통해야 해요.

```text out=java/FourCalls part=3
알림 서비스가 훔쳐 자기 인증서로 냄     내 포인트
at+jwt 검증기만                         200
묶인 인증서까지 확인                    401
```

토큰에 지문이 적혀 있는데도 첫 줄은 **200**이에요. 스프링의 `createAtJwtValidator()`에는 이 확인이 **안 들어 있어요**. 아래처럼 더해야 해요.

```java src=ch53/FourCalls#bound
static OAuth2TokenValidator<Jwt> plain() {
    return JwtValidators.createAtJwtValidator()
            .issuer(ISSUER).audience(POINT)
            .validators(v -> v.put("client_id", jwt ->     // 부를 수 있는 둘
                    Set.of("rental-service", "report-batch")
                            .contains(jwt.getClaimAsString("client_id"))
                            ? OAuth2TokenValidatorResult.success()
                            : OAuth2TokenValidatorResult.failure(
                                    new OAuth2Error("invalid_token"))))
            .build();
}
/** 위의 검증에 "묶인 인증서와 지금 인증서가 같은가"를 더해요. */
static OAuth2TokenValidator<Jwt> bound() {
    return JwtValidators.createDefaultWithValidators(
            List.of(new JwtTypeValidator("at+jwt"), plain()));
}
```

`createDefaultWithValidators`는 기한과 **묶인 인증서** 확인을 알아서 더해 줘요. 다만 이쪽만 쓰면 토큰의 종류를 `JWT`로 보니, `at+jwt` 확인을 함께 넣었어요.

| | 증명하는 것 | 못 하는 것 |
|---|---|---|
| **상호 TLS** | 이 연결의 반대편이 어느 서비스인지 | 누구를 위해, 무엇을 하러 왔는지 |
| **토큰** | 누구를 위해, 무엇을, 어디에서 | 지금 이 토큰을 낸 쪽이 주인인지 |
| **인증서에 묶은 토큰** | 둘 다 | 그 서비스 자체가 뚫린 경우 |

### 서비스는 인증서로 토큰을 받아요

```java src=ch53/FourCalls#clients
static RegisteredClient.Builder service(String name) {
    return RegisteredClient.withId(name).clientId(name)
            .clientAuthenticationMethod(
                    ClientAuthenticationMethod.TLS_CLIENT_AUTH)
            .authorizationGrantType(
                    AuthorizationGrantType.CLIENT_CREDENTIALS)
            .clientSettings(ClientSettings.builder()
                    .x509CertificateSubjectDN("CN=" + name).build())
            .tokenSettings(TokenSettings.builder()
                    .accessTokenTimeToLive(Duration.ofMinutes(1))
                    .x509CertificateBoundAccessTokens(true)   // 인증서에 묶기
                    .build());
}
@Bean @Primary RegisteredClientRepository known() {
    return new InMemoryRegisteredClientRepository(
            Issuer.mobile().build(),
            service("report-batch").scope("point.report").build(),
            service("rental-service")
                    .authorizationGrantType(
                            AuthorizationGrantType.TOKEN_EXCHANGE)
                    .scope("point.read").scope("point.spend")
                    .scope("point.report").build());
}
```

비밀번호(`client_secret`) 대신 `TLS_CLIENT_AUTH`를 썼어요. 코드나 설정에 넣을 비밀값이 하나 줄어요. 토큰은 1분만 살아요.

### 일부러 깨 봐요: 만능 서비스 계정

보고서 화면 서버에 모든 지역의 합계를 볼 수 있는 토큰을 줬어요. A 지역 관리자 m1이 화면에서 **B 지역**을 골랐어요.

![[as-53-2_만능_계정.svg]]

```text out=java/FourCalls part=4
A 관리자 m1이 보고서 화면에서           A 지역      B 지역
화면 서버가 자기 만능 토큰으로 부름     200         200
화면 서버가 m1을 대신해서 부름          200         404
```

**원인**: 화면 서버가 m1의 부탁을 **자기 힘으로** 들어줬어요. 정산은 부른 쪽이 만능이니 규칙대로 줬고요. 이런 일을 **혼동된 대리인**(confused deputy)이라고 해요.

**고친 뒤**: m1의 부탁이면 m1을 대신하는 토큰으로 불러요. 정산이 m1의 지역을 보고 404를 줘요. 밤에 도는 배치만 자기 토큰을 쓰고, 화면에서 배치의 길을 부를 수 없게 나눠요.

**그래도 남는 위험**: 대여 서비스가 뚫리면, 그 순간 대여 서비스를 거쳐 가는 사람들의 토큰을 바꿀 수 있어요. 바꿀 수 있는 대상과 범위를 서비스마다 가장 좁게 등록해 둬요.

### 무엇을 고를까요

| 상황 | 고를 것 | 까닭 |
|---|---|---|
| 밤에 도는 배치, 정산 마감 | 서비스 자신의 토큰, 좁은 범위 | 사람이 없어요 |
| 이용자 화면을 채우려고 다른 서비스를 부름 | 토큰 교환 | 그 사람의 권한 안에서 |
| 서비스 둘이 한 팀, 한 대상 | 원래 토큰 전달 | 대상이 정말 같을 때만 |
| 큐에 넣고 나중에 처리 | 토큰 말고 **누가 시켰는지**와 승인 기록 | 처리할 때 토큰은 이미 끝났어요 |
| 관리자가 이용자를 대신함 | 기한이 있는 위임 + `act` | 누가 했는지 남아요 |

> [!example] 실무에서 만나면
> 사고 조사에서 "u1이 포인트를 다 썼다"는 기록이 나왔어요. u1은 아니라고 해요. 기록에 **대신한 쪽**이 없으면 앱이 했는지, 배치가 했는지, 상담원이 했는지 알 수 없어요. `sub`와 함께 `act`나 `client_id`를 남겨요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | 교환 요청의 모양과 `act`: RFC 8693. 인증서에 묶은 토큰은 받는 쪽이 견주고 다르면 401(MUST): RFC 8705. 객체 권한은 처음 부탁한 사람 기준(ASVS 8.3.3) |
| **프레임워크 기본값** | 스프링 인가 서버는 교환할 때 클라이언트에 등록된 범위만 봄. `createAtJwtValidator()`는 묶인 인증서를 안 봄 |
| **이 책의 선택** | 서비스 토큰 1분, 인증서로 클라이언트 확인, 범위 짝 표 |
| **여러분이 정할 것** | 서비스마다 자기 일과 대신하는 일의 목록 |

### 한 장으로 정리하면

| 질문 | 서비스 사이의 권한 |
|---|---|
| **나온 배경** | 서비스를 나누자 한 번의 클릭이 여러 서비스를 거치게 됐어요 |
| **푸는 문제** | 뒤쪽 서비스도 처음 부탁한 사람의 권한만큼만 하게 해요 |
| **움직이는 방법** | 자기 일은 자기 토큰, 남의 일은 토큰 교환, 연결은 상호 TLS |
| **장점** | 뒤쪽까지 최소 권한이 이어지고 기록에 둘 다 남아요 |
| **단점과 한계** | 호출마다 인가 서버를 한 번 더 거치고, 그쪽이 멈추면 못 바꿔요 |
| **맞는 때** | 서비스마다 다루는 정보의 민감함이 다를 때 |
| **맞지 않는 때** | 한 프로그램 안의 모듈. 함수로 부르면 돼요 |
| **대안과 맞바꿈** | 원래 토큰 전달. 빠르지만 토큰 하나가 여러 곳에서 통해요 |

### 스스로 확인하기

**핵심 세 문장**

1. 사람이 없는 일과 사람을 대신하는 일은 자격이 달라요.
2. 토큰을 바꿀 때 주인은 그대로 두고 대상과 범위는 좁혀요.
3. 만능 계정은 남의 부탁을 자기 힘으로 들어줘요.

**직접 풀어 보기**: 처음 질문의 보고서 배치를 밤과 낮으로 나눠, 각각의 토큰에 `sub`, `act`, `aud`, `scope`를 적어 보세요. [[AS_연습문제#^ex-53|연습문제 53]], [[AS_연습문제_해설#^sol-53|해설 53]].

**면접 질문**: "마이크로서비스 사이의 호출에서 사용자의 권한을 어떻게 전달합니까?" 꼬리 질문까지 [[AS_면접_질문#^iv-53|면접 질문 53]]에 있어요.

**이 장의 실습**: `./run ch53.FourCalls`. `rental-service`에서 `TOKEN_EXCHANGE`를 빼고 돌려 보세요. 과제는 [[AS_실습_과제와_기록#^j03|J03]]이에요.

**다음 장으로**: 정산이 매번 "m1은 지금도 A 관리자인가"를 물으면 느려요. 그래서 답을 잠깐 들고 있기로 해요. 그 답은 언제까지 믿어도 될까요?

### 출처

- [RFC 8693 토큰 교환](https://www.rfc-editor.org/rfc/rfc8693.html) 1.1절, 4.1절, 5절, [RFC 8705 상호 TLS](https://www.rfc-editor.org/rfc/rfc8705.html) 3절
- [RFC 9700 4.15절 주인 행세를 하는 클라이언트](https://www.rfc-editor.org/rfc/rfc9700.html#section-4.15), [OWASP ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 8.3.3
- [OWASP 신원 전달 방식](https://cheatsheetseries.owasp.org/cheatsheets/Identity_Propagation_Patterns_Cheat_Sheet.html)
- 소스 `OAuth2TokenExchangeAuthenticationProvider`, `DefaultOAuth2TokenCustomizers`, `JwtValidators`(스프링 시큐리티 7.1.3)
- 실행한 것: `ch53.FourCalls`(인가 서버와 정산 서비스를 상호 TLS로). **증거의 수준**: 네 방법, 범위 넓어짐, 묶인 인증서는 이 컴퓨터에서 실행. 서비스 메시와 상용 인가 서버는 돌려 보지 않았어요. 확인한 날 2026-12-25

---

## 54장. 이벤트와 캐시를 권한 근거로 써도 될까? ^as-54

**먼저 알면 좋은 것**: [[AS-7부_사용자_지역_자원별_인가_모델#^as-27|27장]]의 검사와 실행 사이, [[AS-12부_갱신_회수_로그아웃#^as-44|44장]]의 토큰 수명, [[AS-12부_갱신_회수_로그아웃#^as-46|46장]]의 회수 지연 · 이전 [[AS-14부_MSA_게이트웨이_장치_신뢰#^as-53|53장]] · 다음 [[AS-14부_MSA_게이트웨이_장치_신뢰#^as-55|55장]]

### 먼저 답부터

**보여 주는 데는 써도 돼요. 되돌리기 어려운 승인에는 쓰지 않고, 바꾸는 그 순간에 원천을 확인해요. 캐시를 쓰는 곳에는 "최대 몇 초까지 틀려도 되는가"를 숫자로 적어요.**

![[as-54-1_50초.svg]]

- 캐시가 옛 답을 주는 시간은 **남은 수명**만큼이에요.
- 알림(이벤트)은 **빨리 고치는 수단**이에요. 안 올 수도 있어요.
- 승인은 캐시가 아니라 **바꾸는 문장 안에서** 확인해요.

### 먼저 예상해 보세요

> 회원 등급을 60초 동안 캐시해요. 등급이 내려가면 "지워 주세요"라는 이벤트를 보내요. 그런데 그 이벤트가 사라졌어요. 옛 등급으로 할인받을 수 있는 시간은 최대 얼마일까요?

**업무에 물어볼 것**: 틀린 답으로 할 수 있는 가장 나쁜 일은 무엇인가요? 그 일은 되돌릴 수 있나요? 몇 초까지 괜찮다고 누가 정했나요?

**이번 장에서 바뀌는 것**: 소속을 묻는 자리에 **캐시와 알림**이 끼어들어요.

### 권한의 답도 신선한 정도가 있어요

"u1은 A 지역 소속인가"의 답이 있는 곳은 셋이에요.

| 답이 있는 곳 | 얼마나 옛것일 수 있나 | 바뀌면 |
|---|---|---|
| **원천**(소속 표) | 지금 | 바로 바뀜 |
| **캐시** | 채운 뒤 수명만큼 | 지우거나 만료를 기다림 |
| **토큰에 적은 소속** | 토큰의 수명만큼 | 새 토큰을 받을 때까지 그대로 |

캐시는 원천을 덜 부르려고 답을 잠깐 들고 있는 거예요. 빨라지는 대신 **그동안 틀릴 수 있어요**.

### 옛 답으로 허락하는 시간을 계산해요

캐시 수명은 60초예요. 채운 지 10초 뒤에 u1의 소속이 끝났고, 알림은 사라졌어요. 1초마다 물어보는 서버를 흉내 냈어요.

```python src=models/54_window.py#cache
class Cache:
    """답을 ttl초 동안 들고 있어요. 없으면 source에 물어요."""
    def __init__(self, source, ttl, sliding=False, keep_when_down=False):
        self.source, self.ttl = source, ttl
        self.sliding, self.keep = sliding, keep_when_down
        self.value, self.until = None, 0

    def ask(self, now):
        if now < self.until:
            if self.sliding:                  # 읽을 때마다 수명이 늘어요
                self.until = now + self.ttl
            return self.value
        try:
            self.value = self.source(now)
        except ConnectionError:
            if not (self.keep and self.value is not None):
                return False                  # 모르면 막아요
            return self.value                 # 모르면 옛 답을 써요
        self.until = now + self.ttl
        return self.value

    def forget(self): self.until = 0          # 무효화 이벤트가 왔을 때
```

```text out=models/54_window part=1
캐시 60초, 채운 지 10초 뒤에 소속이 끝남      옛 허락
이벤트가 2초 뒤에 도착                        2초
이벤트가 사라짐                               50초
사라짐 + 토큰은 290초 더 유효                 50초
```

답은 **50초**예요. 토큰이 290초 더 살아 있어도 340초가 되지 않아요. 토큰과 캐시를 **둘 다** 통과해야 허락하니, 먼저 끝나는 쪽이 끝을 정해요.

이 50초에는 전제가 넷 있어요.

| 전제 | 깨지면 |
|---|---|
| 읽어도 수명이 안 늘어나요 | 자주 묻는 사람은 **영원히** 옛 답 |
| 만료되면 바로 원천에 물어요 | 뒤에서 천천히 갱신하면 그만큼 더 |
| 원천이 멈추면 막아요 | 옛 답을 계속 쓰면 멈춘 시간만큼 더 |
| 캐시가 한 겹이에요 | 겹마다 수명이 더해져요 |

![[as-54-2_상한이_깨질_때.svg]]

```text out=models/54_window part=2
50초가 상한이 아니게 되는 때                  옛 허락
읽을 때마다 수명이 늘어남                     끝이 없음
원천이 3분 멈추고, 그동안 옛 답을 씀          225초
원천이 3분 멈추고, 모르면 막음                50초
공용 캐시가 한 겹 더(서버 안은 59초에 채움)   109초
캐시 없이 소속을 토큰에 적음(5분)             290초
```

공용 캐시가 한 겹 더 있으면, 공용 캐시가 만료되기 직전의 옛 답을 서버 안 캐시가 **새것처럼** 60초 더 들고 있어요. 109초는 1초 단위로 센 값이고, 끝없이 잘게 세면 110초에 가까워요.

**정확히 말하면** 상한을 말하려면 숫자와 전제를 함께 적어야 해요. "캐시가 60초니까 최대 1분"은 전제를 확인하지 않은 말이에요.

### 알림은 사라질 수 있어요

진짜 Redis로 서버 셋을 돌렸어요. 캐시는 2초이고, 채운 지 0.5초 뒤에 소속이 끝나요. 2번과 3번 서버는 알림이 나가는 순간 0.3초 동안 끊겨 있었어요.

![[as-54-3_놓친_알림.svg]]

```text out=java/StaleWindow part=1
캐시 2.0초, 채운 지 0.5초 뒤에 u1의 소속이 끝남. 알림을 받은 서버: 1대
서버                                      옛 답으로 허락
1. 알림을 들은 서버                       0.1초 안
2. 알림이 올 때 끊겨 있던 서버            약 1.4초
3. 똑같이 끊겼지만 기록을 이어 읽은 서버  약 0.3초
```

Redis의 Pub/Sub는 그때 **연결돼 있던 서버에만** 한 번 보내요. Redis 문서는 놓친 메시지는 영영 사라진다고 적어요. 2번 서버는 다시 연결된 뒤에도 모르고 있다가 만료를 기다렸어요. 셈으로는 1.5초이고, 잰 값은 마지막으로 허락한 순간이라 조금 작게 나와요.

```java src=ch54/StaleWindow#pubsub
/** 알림(Pub/Sub)으로 지워요. 끊긴 사이의 알림은 다시 오지 않아요. */
static class ByPubSub extends Server {
    StatefulRedisPubSubConnection<String, String> line;
    @Override void connect() {
        line = redis.connectPubSub();
        line.addListener(new RedisPubSubAdapter<>() {
            @Override public void message(String channel, String user) {
                forget(user);
            }
        });
        line.sync().subscribe(CHANNEL);
    }
    @Override void disconnect() { line.close(); }
}
```

3번 서버는 알림 대신 **기록**(Stream)을 읽어요. 어디까지 읽었는지 적어 두고, 돌아오면 그다음부터 이어 읽어요.

```java src=ch54/StaleWindow#stream
/** 기록(Stream)으로 지워요. 어디까지 읽었는지 적어 두고 이어서 읽어요. */
static class ByStream extends Server {
    volatile boolean on; String seen = "0-0"; Thread reader;
    @Override void connect() {
        on = true;
        reader = Thread.ofVirtual().start(() -> {
            try (var c = redis.connect()) {
                while (on) for (var m : c.sync().xread(
                        XReadArgs.Builder.block(50),
                        XReadArgs.StreamOffset.from(STREAM, seen))) {
                    forget(m.getBody().get("user"));
                    seen = m.getId();
                }
            }
        });
    }
```

```mermaid
sequenceDiagram
    participant D as 소속 표
    participant Q as Redis
    participant P as 알림을 듣는 서버
    participant T as 기록을 읽는 서버
    Note over P,T: 둘 다 잠깐 끊김
    D->>D: u1 소속 끝남
    D->>Q: 알림 + 기록
    Q--xP: 연결이 없어 사라짐
    Note over P,T: 다시 연결
    T->>Q: 마지막으로 읽은 것 다음부터
    Q-->>T: u1 소속 끝남
    T->>T: 캐시에서 지움
    Note over P: 만료까지 옛 답
```

> [!note]- 더 깊이: 이벤트로 권한을 맞출 때 생기는 네 가지
> - **유실**: 소속은 바꿨는데 이벤트를 못 보냈어요. 소속을 바꾸는 트랜잭션 안에서 "보낼 이벤트"도 표에 적고 나중에 보내요(아웃박스).
> - **지연**: 이벤트가 밀리면 그만큼 옛 답이에요. 밀린 시간을 지표로 봐요.
> - **중복**: 같은 이벤트가 두 번 와도 캐시를 지우는 일은 두 번 해도 같아요. 그래서 "값을 바꿔라"보다 "**지워라**"가 안전해요.
> - **순서 바뀜**: "소속 끝"과 "다시 소속"이 거꾸로 오면 틀린 값이 남아요. 이벤트에는 번호를 적고, 값은 원천에서 다시 읽어요.
>
> 가끔 원천과 캐시를 통째로 견줘 어긋난 것을 찾는 일(대사)도 둬요.

### 승인은 캐시를 안 보고 그 자리에서 확인해요

2번 서버의 캐시가 "소속 있음"이라고 답하는 그 순간에 대여를 확정해 봤어요.

```java src=ch54/StaleWindow#rent
/** 대여 확정. 캐시를 보지 않고, 바꾸는 문장 안에서 지금 상태를 확인해요. */
static int rent(String user, String bike) {
    return write(db, """
            UPDATE bike SET rider = ?
             WHERE id = ? AND rider IS NULL
               AND EXISTS (SELECT 1 FROM region r
                             JOIN membership m ON m.region = r.id
                            WHERE r.id = bike.region AND r.status = 'OPEN'
                              AND m.user_id = ? AND m.active)
            """, user, bike, user);
}
```

```text out=java/StaleWindow part=2
끝난 직후, 2번 서버의 캐시: 소속 있음. 그때 대여를 확정하면: 0건
```

캐시가 틀려도 **0건**이에요. 바꾸는 문장이 지금의 소속과 지역 상태를 함께 확인하니까요([[AS-7부_사용자_지역_자원별_인가_모델#^as-27|27장]]).

다른 서비스가 원천을 갖고 있으면 셋 가운데 맞는 것을 써요. 도구의 이름이 최신성을 보장하지는 않아요.

| 도구 | 맡길 일 | 맡기지 않을 일 |
|---|---|---|
| **캐시**(Redis) | 참고용 상태. 지도, 메뉴 | 마지막 승인 |
| **동기 호출**(HTTP) | 지금의 판단. "이 대여를 확정해도 되나" | 1초에 수천 번 묻는 화면 |
| **이벤트**(Kafka, Stream) | 바뀐 뒤에 할 일. 캐시 지우기, 알림, 통계 | 답을 기다려야 하는 승인 |

동기 호출도 "확인만 하고 나중에 확정"하면 그 사이에 바뀔 수 있어요. 확인과 확정을 원천 쪽에서 한 번에 하게 해요.

### 일마다 허용할 시간을 따로 정해요

A 지역이 점검으로 멈췄어요. 새로 빌리는 것은 막아야 하지만, 이미 빌린 사람의 **반납**까지 막으면 안 돼요.

```java src=ch54/StaleWindow#giveback
/** 반납 접수. 지역이 멈췄어도 빌린 사람의 접수는 받아 둬요. */
static int giveBack(String user, String bike) {
    return write(db, """
            INSERT INTO return_note (bike, rider, state)
            SELECT b.id, b.rider, 'WAITING' FROM bike b
             WHERE b.id = ? AND b.rider = ?
               AND NOT EXISTS (SELECT 1 FROM return_note n
                                WHERE n.bike = b.id)
            """, bike, user);
}
```

```text out=java/StaleWindow part=3
하려는 일                                 운영 중     A 지역 중지 뒤
u1이 새로 빌리기                          1건         0건
u2가 빌려 둔 B28의 반납을 접수                        1건
u2가 같은 반납을 한 번 더 접수                        0건
u1이 u2의 B28을 반납 접수                             0건
```

반납은 **접수**만 받아요. 확정과 보상은 자물쇠가 잠긴 것을 확인한 뒤예요([[AS-14부_MSA_게이트웨이_장치_신뢰#^as-55|55장]]).

```text out=java/StaleWindow part=4
접수한 반납: [B28 | u2 | WAITING]. 자물쇠가 잠긴 것을 확인할 때까지 기다려요
중지 전에 빌린 자전거: [B17 | u1, B28 | u2]
```

| 하는 일 | 볼 곳 | 허용할 옛 답 | 모르면 |
|---|---|---|---|
| 지도에 자전거 수 | 캐시 | 30초 | 옛 숫자와 시각을 보여 줌 |
| 메뉴와 단추 | 캐시 | 60초 | 보이되 눌렀을 때 다시 확인 |
| 새로 빌리기 | 원천, 바꾸는 문장 안 | 0초 | 막음 |
| 반납 접수 | 대여 표(빌린 사람) | 0초 | 접수증만 주고 나중에 확인 |
| 보상, 권한 바꾸기 | 원천 + 다시 로그인 | 0초 | 막고 보류 |

숫자는 이 책의 가정이에요. 여러분의 숫자는 업무 담당자와 정해요.

### 일부러 깨 봐요: 유실된 무효화 이벤트

회원 등급 캐시를 "이벤트가 오니까" 수명 없이 뒀어요. 이벤트 하나가 사라지자 그 회원은 **영원히** 옛 등급이 됐어요.

**원인**: 빨리 고치는 수단을 마지막 안전망으로 썼어요. 이벤트가 안 온 것은 **아무 표시가 없어** 아무도 몰랐어요.

**고친 뒤**: 이벤트가 와도 수명은 꼭 둬요. 이벤트가 만드는 시간(보통)과 수명이 만드는 시간(최대)을 둘 다 적어요. 돈이 나가는 순간에는 등급을 원천에서 다시 읽어요.

**그래도 남는 위험**: 수명을 줄이면 원천에 가는 요청이 늘어요. 같은 사람을 1초마다 묻는다면 60초를 10초로 줄일 때 원천의 일은 6배가 돼요.

### 무엇을 고를까요

| 상황 | 고를 것 | 까닭 |
|---|---|---|
| 화면에 보여 주기만 | 캐시 + 수명 | 틀려도 다시 확인해요 |
| 1초 안에 막아야 함 | 원천에 묻기 | 캐시로는 약속을 못 해요 |
| 서버가 많고 가끔 바뀜 | 캐시 + 기록(Stream이나 Kafka) + 수명 | 보통은 빠르고 최악도 정해져요 |
| 원천이 멈췄을 때 | 읽기는 옛 답, 승인은 막음 | 일마다 다르게 |
| 다른 서비스의 소속을 써야 함 | 승인만 그 서비스에 묻기 | 원천이 거기 있어요 |

> [!example] 실무에서 만나면
> "권한을 뺐는데 아직 돼요"라는 신고가 오면 **몇 겹**인지부터 세요. 토큰, 서버 안 캐시, 공용 캐시, 앞단의 응답 캐시, 화면이 들고 있는 메뉴. 겹마다 수명을 적어 더하면 신고의 "아직"이 정상인지 사고인지 보여요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | 권한이 바뀌면 바로 적용하고, 못 하면 알리고 되돌릴 방법을 둠(ASVS 8.3.2) |
| **프레임워크 기본값** | Redis Pub/Sub는 많아야 한 번 보냄. 놓치면 끝 |
| **이 책의 선택** | 표시는 캐시, 승인은 바꾸는 문장 안에서, 수명은 꼭 둠 |
| **여러분이 정할 것** | 일마다 허용할 시간과 그것을 정한 사람 |

### 한 장으로 정리하면

| 질문 | 권한의 캐시와 이벤트 |
|---|---|
| **나온 배경** | 요청마다 소속을 물으면 느리고, 원천이 멈추면 모두 멈춰요 |
| **푸는 문제** | 덜 묻고도 권한이 바뀐 것을 제때 알아요 |
| **움직이는 방법** | 수명이 있는 캐시 + 바뀔 때 알림 + 승인은 원천 |
| **장점** | 빠르고 원천의 부담이 줄어요 |
| **단점과 한계** | 틀린 시간이 생기고, 겹치면 더 길어져요 |
| **맞는 때** | 자주 읽고 가끔 바뀌며 틀려도 되돌릴 수 있는 일 |
| **맞지 않는 때** | 돈, 권한, 문 열기 |
| **대안과 맞바꿈** | 짧은 토큰만 쓰기. 단순하지만 토큰 수명만큼 늦어요 |

### 스스로 확인하기

**핵심 세 문장**

1. 옛 답으로 허락하는 시간은 남은 수명만큼이고, 전제가 깨지면 더 길어요.
2. 이벤트는 빨리 고치는 수단, 수명은 마지막 안전망이에요.
3. 보여 줄 때는 캐시, 승인할 때는 원천이에요.

**직접 풀어 보기**: 캐시 수명이 120초이고 채운 지 45초 뒤에 권한이 끝났어요. 이벤트가 사라졌다면 최대 몇 초인가요? 공용 캐시 120초가 한 겹 더 있으면요? [[AS_연습문제#^ex-54|연습문제 54]], [[AS_연습문제_해설#^sol-54|해설 54]].

**면접 질문**: "권한 정보를 캐시해도 됩니까? 권한이 회수되면 어떻게 됩니까?" 꼬리 질문까지 [[AS_면접_질문#^iv-54|면접 질문 54]]에 있어요.

**이 장의 실습**: `python3 models/54_window.py`와 `./box up redis` 뒤 `./run ch54.StaleWindow`. 과제는 [[AS_실습_과제와_기록#^j04|J04]], [[AS_실습_과제와_기록#^j05|J05]]예요.

**다음 장으로**: 반납 접수는 자물쇠가 잠겨야 끝나요. 그런데 "잠겼어요"라고 말한 것이 정말 우리 자물쇠일까요?

### 출처

- [Redis Pub/Sub의 전달 보장](https://redis.io/docs/latest/develop/pubsub/), [Redis Streams](https://redis.io/docs/latest/develop/data-types/streams/)
- [OWASP ASVS 5.0](https://owasp.org/www-project-application-security-verification-standard/) 8.3.2
- 실행한 것: `models/54_window.py`(1초 단위 흉내), `ch54.StaleWindow`(Redis 8.2). **증거의 수준**: 50초와 109초, 225초는 계산, 놓친 알림은 이 컴퓨터의 진짜 Redis 한 대로 확인. 여러 컴퓨터와 긴 장애는 돌려 보지 않았어요. 확인한 날 2026-12-25

---

## 55장. 자전거 잠금장치를 어떻게 믿을까? ^as-55

**먼저 알면 좋은 것**: [[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-08|08장]]의 인증서, [[AS-10부_토큰_형식과_검증_정책#^as-37|37장]]의 서명과 종류, [[AS-14부_MSA_게이트웨이_장치_신뢰#^as-53|53장]]의 상호 TLS · 이전 [[AS-14부_MSA_게이트웨이_장치_신뢰#^as-54|54장]] · 다음 [[AS-15부_애플리케이션과_데이터_보호#^as-56|56장]]

### 먼저 답부터

**사람, 장치, 명령을 따로 확인해요. 빌린 사람인지는 토큰과 대여 표로, 우리 자물쇠인지는 장치마다 다른 인증서와 등록부로, 이번에 보낸 명령인지는 서명과 번호와 기한으로 알아요.**

![[as-55-1_세_근거.svg]]

- 사람의 토큰을 자물쇠에 **주지 않아요**. 자물쇠에는 그 자물쇠만 쓸 수 있는 명령을 줘요.
- 같은 명령이 두 번 와도 **한 번만** 움직여요.
- 보고가 없으면 실패가 아니라 **모름**이에요.

### 먼저 예상해 보세요

> 앱에서 문을 여는 스마트 도어를 만들어요. 가장 쉬운 길은 앱이 이용자의 토큰을 도어에 보내고, 도어가 그 토큰으로 서버에 물어보는 거예요. 무엇이 문제일까요?

**업무에 물어볼 것**: 장치를 잃어버리거나 도둑맞으면 누가, 어떻게 등록을 푸나요? 장치에 시계와 저장할 곳이 있나요? 두 번 움직이면 위험한가요?

**이번 장에서 바뀌는 것**: 부르는 쪽이 사람도 서비스도 아닌 **물건**이에요. 밖에 있고, 뜯길 수 있고, 연결이 자주 끊겨요.

### 장치도 자기 신분증이 있어야 해요

**장치 인증**은 "이 연결의 반대편이 우리가 등록한 그 장치인가"를 확인하는 일이에요. 장치마다 키를 따로 만들고, 그 키의 인증서로 상호 TLS를 해요.

| 방법 | 하나가 뜯기면 | 하나만 막을 수 있나 |
|---|---|---|
| 모든 장치에 같은 비밀값 | **모든 장치**인 척할 수 있음 | 못 막음 |
| 장치마다 다른 인증서 | 그 장치인 척만 | 등록부에서 그 줄만 |

AWS의 IoT 문서도 장치마다 다른 인증서를 주라고 권해요. 그래야 하나씩 막을 수 있기 때문이에요.

등록부는 **표**예요. 인증서의 기한이 남아 있어도 등록이 풀렸으면 안 들여요.

```java src=ch55/MockLock#tables
for (String s : """
        CREATE TABLE device (
          id VARCHAR(16) PRIMARY KEY, bike VARCHAR(8) UNIQUE,
          state VARCHAR(8) NOT NULL);       -- ACTIVE, RETIRED
        CREATE TABLE rental (
          bike VARCHAR(8) PRIMARY KEY, rider VARCHAR(8) NOT NULL);
        CREATE TABLE command (
          id VARCHAR(40) PRIMARY KEY, device VARCHAR(16) NOT NULL,
          asked_by VARCHAR(8) NOT NULL,     -- 누구의 부탁인지
          until TIMESTAMP NOT NULL,
          state VARCHAR(8) NOT NULL)        -- SENT DONE UNKNOWN
        """.replaceAll("--.*", "").split(";")) db.execute(s);
```

### 문을 둘로 나눠요

한 서버에 사람의 문과 장치의 문을 따로 만들었어요.

```java src=ch55/MockLock#doors
/** 사람의 문: 액세스 토큰. */
@Bean @Order(1) SecurityFilterChain people(HttpSecurity http)
        throws Exception {
    return http.securityMatcher("/api/**").csrf(c -> c.disable())
            .authorizeHttpRequests(a -> a
                    .anyRequest().hasAuthority("SCOPE_rental.return"))
            .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults()))
            .build();
}
/** 장치의 문: 등록부에 살아 있는 장치의 인증서. */
@Bean @Order(2) SecurityFilterChain devices(HttpSecurity http,
        JdbcTemplate db) throws Exception {
    return http.securityMatcher("/devices/**").csrf(c -> c.disable())
            .x509(x -> x.userDetailsService(name -> {
                if (db.queryForList("SELECT 1 FROM device WHERE id = ?"
                        + " AND state = 'ACTIVE'", name).isEmpty())
                    throw new UsernameNotFoundException("등록 안 됨");
                return User.withUsername(name).password("")
                        .authorities("DEVICE").build();
            }))
            .authorizeHttpRequests(a -> a
                    .anyRequest().hasAuthority("DEVICE"))
            .build();
}
```

```text out=java/MockLock part=1
누가 무엇을 부르나                                답
u1의 토큰: 자기가 빌린 B17 열기                   202
u2의 토큰: u1이 빌린 B17 열기                     404
L-17의 인증서: 사람처럼 B17 열기를 부탁           401
u1의 토큰: 자물쇠인 척 명령 가져가기              403
L-17의 인증서: 자기 명령 가져가기                 200
L-28의 인증서: L-17의 명령 가져가기               404
L-93의 인증서(기한은 남음, 등록은 해제)           403
```

- 사람의 토큰으로는 장치의 문에 못 들어가고(403), 장치의 인증서로는 사람의 문에 못 들어가요(401).
- `L-28`은 진짜 우리 자물쇠지만 `L-17`의 명령은 못 가져가요(404).
- `L-93`은 인증서가 멀쩡해도 등록이 풀려 403이에요.

```java src=ch55/MockLock#device
/** 장치가 자기 명령을 가져가요. 주소의 이름이 아니라 인증서의 이름으로 봐요. */
@GetMapping("/devices/{id}/command")
ResponseEntity<String> take(@PathVariable String id, Principal device) {
    if (!device.getName().equals(id))
        return ResponseEntity.notFound().build();
    return ResponseEntity.of(Optional.ofNullable(outbox.get(id)));
}
/** 장치의 보고. 그 장치에게 보낸 명령에만 결과를 적어요. */
@PostMapping("/devices/{id}/reports/{command}")
ResponseEntity<Void> report(@PathVariable String id,
        @PathVariable String command, Principal device) {
    int n = db.update("""
            UPDATE command SET state = 'DONE'
             WHERE id = ? AND device = ?
               AND state IN ('SENT', 'UNKNOWN')
            """, command, device.getName());
    return n == 1 ? ResponseEntity.noContent().build()
            : ResponseEntity.notFound().build();
}
```

주소에 적힌 이름이 아니라 **인증서에서 나온 이름**으로 견줘요. 객체 권한([[AS-7부_사용자_지역_자원별_인가_모델#^as-26|26장]])과 똑같은 규칙이에요.

### 명령에는 번호, 받을 장치, 기한을 적고 서명해요

서버는 사람의 권한을 확인한 뒤 **명령 하나**를 만들어요.

```java src=ch55/MockLock#unlock
/** 사람의 부탁. 이 사람이 이 자전거를 빌렸는지 보고 명령을 만들어요. */
@PostMapping("/api/bikes/{bike}/unlock")
ResponseEntity<String> unlock(@PathVariable String bike, Principal who) {
    var device = db.queryForList("""
            SELECT d.id FROM device d JOIN rental r ON r.bike = d.bike
             WHERE r.bike = ? AND r.rider = ? AND d.state = 'ACTIVE'
            """, String.class, bike, who.getName());
    if (device.isEmpty()) return ResponseEntity.notFound().build();
    String id = UUID.randomUUID().toString();
    var until = Instant.now().plusSeconds(30);
    db.update("INSERT INTO command VALUES (?, ?, ?, ?, 'SENT')", id,
            device.getFirst(), who.getName(),
            java.sql.Timestamp.from(until));
    outbox.put(device.getFirst(), sign(id, device.getFirst(), until));
    return ResponseEntity.accepted().body(id);       // 202: 아직 안 끝남
}
```

```java src=ch55/MockLock#sign
/** 명령 하나: 번호, 받을 장치, 유효 시간. 종류도 적어 다른 토큰과 섞이지 않게 해요. */
static String sign(String id, String device, Instant until) {
    var claims = JwtClaimsSet.builder().id(id).audience(List.of(device))
            .issuedAt(until.minusSeconds(30)).expiresAt(until)
            .claim("action", "UNLOCK").build();
    var head = JwsHeader.with(SignatureAlgorithm.RS256)
            .type("lock-command+jwt").build();
    return signer.encode(JwtEncoderParameters.from(head, claims))
            .getTokenValue();
}
```

답은 200이 아니라 **202**예요. "부탁은 받았고, 아직 안 열렸다"는 뜻이에요.

```mermaid
sequenceDiagram
    participant U as u1의 앱
    participant S as 서버
    participant L as 자물쇠 L-17
    U->>S: B17 열어 주세요 + 토큰
    S->>S: u1이 빌렸나
    S-->>U: 202, 명령 번호
    L->>S: 내 명령 있나요(인증서)
    S-->>L: 서명한 명령
    L->>L: 서명, 받을 장치, 기한, 번호
    L->>L: 모터를 한 번 움직임
    L->>S: 이 번호 했어요(인증서)
    S->>S: SENT에서 DONE으로
    U->>S: 어떻게 됐나요
    S-->>U: DONE
```

상호 TLS로 이미 서버를 확인했는데 왜 또 서명할까요? 명령은 메시지 브로커, 통신사, 대여소의 중계기를 거칠 수 있어요. 연결은 **한 구간**만 증명하고, 서명은 끝까지 남아요.

### 자물쇠도 스스로 확인해요

![[as-55-2_자물쇠의_확인.svg]]

```java src=ch55/MockLock#lock
/** 가짜 자물쇠. 명령에 서명한 공개 키와, 처리한 명령의 번호를 기억해요. */
static class Lock {
    final String id; final NimbusJwtDecoder reader;
    final Set<String> done = new HashSet<>();      // 꺼져도 남는 곳에 둬야 해요
    int motor;                                     // 모터가 움직인 횟수

    Lock(String id, Clock clock) throws Exception {
        this.id = id;
        var time = new JwtTimestampValidator(Duration.ofSeconds(5));
        time.setClock(clock);                      // 자물쇠 자신의 시계
        reader = NimbusJwtDecoder.withPublicKey(commands.toRSAPublicKey())
                .validateType(false).build();
        reader.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTypeValidator("lock-command+jwt"),
                new JwtAudienceValidator(id), time));
    }
    String take(String command) {
        Jwt c;
        try { c = reader.decode(command); }
        catch (JwtException e) { return "거절"; }
        if (!done.add(c.getId())) return "이미 함";  // 다시 움직이지 않아요
        motor++;
        return "엶";
    }
    /** "이 번호 했어요?"에 답해요. 움직이지는 않아요. */
    String did(String command) {
        return done.contains(command) ? "했음" : "안 했음";
    }
}
```

```text out=java/MockLock part=2
L-17 자물쇠에 온 명령                             한 일
방금 가져온 명령                                  엶
같은 명령이 한 번 더                              이미 함
L-28에게 보낸 명령                                거절
1분 전에 끝난 명령                                거절
서명을 바꿔 붙인 명령                             거절
모터가 움직인 횟수                                1
시계가 5분 느린 자물쇠에 1분 전에 끝난 명령       엶
```

마지막 줄은 조심할 곳이에요. **시계가 5분 느린 자물쇠**는 끝난 명령을 열었어요. 기한은 장치의 시계로 재기 때문이에요. AWS 문서도 장치가 접속하기 전에 시계를 맞추라고 해요.

**정확히 말하면** 처리한 번호는 전원이 꺼져도 남는 곳에 적어야 해요. 이 실험은 메모리에 뒀어요. 기한이 지난 번호는 지워도 돼요. 다시 와도 기한에서 걸려요.

> [!note]- 더 깊이: 시계를 믿기 어려운 장치라면
> - 장치가 먼저 **무작위 값**을 보내고, 서버가 그 값을 명령에 넣어 서명해요. 장치는 방금 보낸 값이 들어 있는지만 봐요. 시계가 없어도 옛 명령을 가려요. 대신 한 번 더 오가야 해요.
> - 명령마다 커지는 번호를 붙이고, 마지막에 처리한 번호보다 작으면 버려요. 서버와 장치가 번호를 잃어버리지 않아야 해요.
> - 키는 꺼낼 수 없는 부품(보안 칩)에 두는 것이 좋아요. 그래도 뜯긴 장치가 그 키를 **쓰는** 것은 못 막으니 등록을 풀 길이 필요해요.

### 보고가 없으면 "모름"이에요

자물쇠는 열렸는데 "했어요"라는 보고가 사라졌어요. 서버가 아는 것은 **보고가 없다**뿐이에요.

![[as-55-3_모름.svg]]

```text out=java/MockLock part=3
자물쇠는 열렸는데 보고가 사라짐                   모터
실패로 보고 새 명령을 만듦                        2번
같은 번호의 명령을 다시 보냄(이미 함)             1번
그 번호를 했는지 물어봄(했음)                     1번
서버의 기록: 보고가 없을 때 UNKNOWN, 물어본 뒤 DONE
L-28이 L-17의 명령에 결과를 적으려 하면: 404
```

- **실패로 보고 새 명령**을 만들면 모터가 두 번 움직여요. 문 열기라면 괜찮을 수 있지만, 잔돈을 내주는 기계라면 돈이 두 번 나가요.
- **같은 번호를 다시 보내면** 자물쇠가 이미 한 번호라서 안 움직여요.
- **했는지 물어보면** 움직일 걱정 없이 답을 알아요.

```mermaid
stateDiagram-v2
    [*] --> SENT: 명령을 보냄
    SENT --> DONE: 했다는 보고
    SENT --> UNKNOWN: 기한까지 보고 없음
    UNKNOWN --> DONE: 물어보니 했음
    UNKNOWN --> NOT_DONE: 기한이 지났고 안 했음
    NOT_DONE --> [*]: 이때 새 명령을 만들어도 됨
    DONE --> [*]
```

기한이 여기서 한 번 더 쓸모 있어요. 기한이 지난 뒤 "안 했음"이면 그 명령은 **앞으로도 안 해요**. 그때 새 명령을 만들어도 두 번 움직이지 않아요.

### 일부러 깨 봐요: 사용자 토큰을 장치에 주기

스마트 도어가 이용자의 토큰을 받아 서버에 물어보게 했어요.

**원인**: 토큰은 **그 사람이 할 수 있는 모든 일**의 표예요. 도어는 문 하나만 열면 되는데 이용 내역과 결제까지 볼 수 있는 표를 받았어요. 도어 하나가 뜯기면 그 앞을 지나간 모든 사람의 토큰이 새요.

**고친 뒤**: 앱은 서버에 부탁하고, 서버는 도어에게 **이 문, 이 동작, 30초**만 적은 명령을 줘요. 도어가 뜯겨도 남는 것은 끝난 명령 몇 개예요.

**그래도 남는 위험**: 서버와 연결이 끊기면 문이 안 열려요. 연결 없이도 열어야 하면 앱이 서버에서 미리 받은 짧은 명령을 도어에 전할 수 있어요. 그러면 그 시간 동안에는 회수가 안 돼요.

### 무엇을 고를까요

| 상황 | 고를 것 | 까닭 |
|---|---|---|
| 늘 연결된 장치 | 장치 인증서 + 서명한 명령 | 이 장의 방식 |
| 가끔만 연결됨 | 앱이 전하는 짧은 명령 | 회수가 늦는 것을 받아들여요 |
| 시계를 못 믿음 | 장치가 준 무작위 값에 서명 | 한 번 더 오가요 |
| 두 번 움직이면 위험 | 번호 기억 + 물어본 뒤 새 명령 | 모름을 실패로 적지 않아요 |
| 아주 작은 장치 | 장치마다 다른 비밀 키로 하는 서명(HMAC) | 공개 키 계산이 버거울 때. 서버도 그 키를 지켜야 해요 |

> [!example] 실무에서 만나면
> "앱에는 반납 완료인데 자전거는 안 잠겼어요"는 **세 근거를 섞은** 결과일 때가 많아요. 사람이 반납을 눌렀다는 것과, 자물쇠가 잠겼다고 보고한 것과, 그 보고가 그 자전거의 것이라는 것은 서로 다른 사실이에요. 화면에도 "접수했어요"와 "잠긴 것을 확인했어요"를 나눠 적어요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | 부르는 쪽도 인증하는 TLS(RFC 8446 4.4.2절), 토큰의 종류를 적어 섞이지 않게(RFC 8725 3.11절). 장치마다 다른 인증서와 시계 맞추기는 AWS IoT의 권고 |
| **프레임워크 기본값** | 스프링 `x509()`는 인증서의 이름을 읽어 우리 등록부에 물어요. `JwtTimestampValidator`의 여유는 60초라 5초로 줄였어요 |
| **이 책의 선택** | 명령의 기한 30초, 번호는 UUID, 상태 `UNKNOWN` |
| **여러분이 정할 것** | 장치의 등록과 해제를 누가 하는지, 연결이 끊겼을 때 무엇을 허락할지 |

### 한 장으로 정리하면

| 질문 | 장치를 믿는 방법 |
|---|---|
| **나온 배경** | 물건이 네트워크에 붙었고, 물건은 밖에 있어요 |
| **푸는 문제** | 가짜 장치, 훔친 명령, 두 번 움직이는 일을 막아요 |
| **움직이는 방법** | 장치 인증서 + 등록부 + 서명한 명령(번호, 받을 장치, 기한) |
| **장점** | 하나가 뜯겨도 그 하나만 막으면 돼요 |
| **단점과 한계** | 키를 넣고 바꾸고 폐기하는 일이 장치 수만큼 생겨요 |
| **맞는 때** | 자물쇠, 문, 단말, 자판기 |
| **맞지 않는 때** | 읽기만 하는 값싼 센서. 키 관리가 더 비쌀 수 있어요 |
| **대안과 맞바꿈** | 앱이 가까이서 명령을 전하기. 연결이 없어도 되지만 회수가 늦어요 |

### 스스로 확인하기

**핵심 세 문장**

1. 사람, 장치, 명령은 서로 다른 근거로 확인해요.
2. 명령에는 번호, 받을 장치, 기한이 있고 한 번만 움직여요.
3. 보고가 없으면 모름이고, 새로 하기 전에 물어봐요.

**직접 풀어 보기**: 처음 질문의 스마트 도어에서, 토큰을 받는 방식과 명령을 받는 방식이 뜯겼을 때 새는 것을 견줘 적어 보세요. [[AS_연습문제#^ex-55|연습문제 55]], [[AS_연습문제_해설#^sol-55|해설 55]].

**면접 질문**: "IoT 장치에 명령을 보낼 때 무엇을 인증하고, 명령이 중복되거나 응답이 없으면 어떻게 합니까?" 꼬리 질문까지 [[AS_면접_질문#^iv-55|면접 질문 55]]에 있어요.

**이 장의 실습**: `./run ch55.MockLock`. `done.add(…)` 줄을 지우고 모터가 몇 번 움직이는지 보세요. 과제는 [[AS_실습_과제와_기록#^j06|J06]]이에요.

**다음 장으로**: 이제 부르는 쪽은 모두 확인했어요. 남은 것은 **무엇을 내주는가**예요. 200을 받은 응답 안에 주면 안 되는 칸이 섞여 있다면요?

### 출처

- [AWS IoT Core의 X.509 클라이언트 인증서](https://docs.aws.amazon.com/iot/latest/developerguide/x509-client-certs.html), [AWS IoT Core 보안 권고](https://docs.aws.amazon.com/iot/latest/developerguide/security-best-practices.html)
- [RFC 8446 TLS 1.3](https://www.rfc-editor.org/rfc/rfc8446.html) 4.4.2절, [RFC 8725 JWT 보안 권고](https://www.rfc-editor.org/rfc/rfc8725.html) 3.11절
- [스프링 시큐리티 X.509 인증](https://docs.spring.io/spring-security/reference/servlet/authentication/x509.html)
- 실행한 것: `ch55.MockLock`. **증거의 수준**: 서버, 상호 TLS, 서명과 중복 확인은 이 컴퓨터에서 실행. 자물쇠는 프로그램이고, 진짜 장치, 무선 통신, 보안 칩은 돌려 보지 않았어요. 확인한 날 2026-12-25

---
