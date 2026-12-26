---
tags: [java, spring, security]
---
# 5부. 세션과 브라우저 보안 ^part-5

이전: [[AS-4부_비밀번호_다중_인증_계정_복구|4부]] · [[AS_학습_로드맵|학습 로드맵]] · 다음: [[AS-6부_Spring_Security_내부_동작|6부]]

> [!abstract] 5부에서 할 수 있게 되는 일
> 로그인한 u1을 다음 요청에서 어떻게 알아보는지, 그리고 브라우저가 **저절로 쿠키를 붙이는** 성질을 남이 어떻게 이용하는지 봐요. CSRF, CORS, XSS는 이름이 비슷하지만 막는 것이 서로 달라요.

![[as-p5_브라우저가_저절로_하는_일.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[AS-5부_세션과_브라우저_보안#^as-16\|16장]] | 로그인 전과 후의 세션은 무엇이 다를까? | 세션이 끝나는 네 까닭을 정하고 확인해요 |
| [[AS-5부_세션과_브라우저_보안#^as-17\|17장]] | CSRF 보호가 필요한 기준은 무엇일까? | 끄기 전에 물어볼 한 문장을 알아요 |
| [[AS-5부_세션과_브라우저_보안#^as-18\|18장]] | CORS를 허용하면 누구나 API를 쓸 수 있을까? | 읽기와 하기를 나눠 설정해요 |
| [[AS-5부_세션과_브라우저_보안#^as-19\|19장]] | XSS·CSP와 쿠키 속성은 무엇을 막을까? | 넣는 자리마다 맞는 방법을 골라요 |

> [!note] 이번 부의 실험
> 공격하는 페이지도 당하는 서버도 모두 **내 컴퓨터**에 있어요. 끼워 넣는 스크립트는 제목을 바꾸거나 시험 서버의 지어낸 메일 주소를 바꾸는 것뿐이에요. 다른 사람의 사이트에 해 보면 안 돼요.

---

## 16장. 로그인 전과 후의 세션은 무엇이 다를까? ^as-16

**먼저 알면 좋은 것**: [[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-10|10장]]의 쿠키, [[AS-2부_신뢰_경계와_개인정보_최소화#^as-06|06장]]의 최근 인증 · 이전 [[AS-4부_비밀번호_다중_인증_계정_복구#^as-15|15장]] · 다음 [[AS-5부_세션과_브라우저_보안#^as-17|17장]]

### 먼저 답부터

**브라우저가 들고 다니는 것은 "번호"이고, 누구인지는 서버의 보관함에 있어요. 로그인하는 순간 번호를 새로 바꾸고, 로그아웃하면 보관함을 비워요.**

![[as-16-1_번호와_보관함.svg]]

- 로그인 **전에도** 세션이 있을 수 있어요. 그래서 로그인할 때 번호를 바꿔요.
- 끝내는 까닭은 넷이에요. 로그아웃, 오래 쉼, 로그인한 지 오래됨, 다른 곳에서 로그인.
- 서버에서 지우면 **바로** 끝나요. 이 점이 토큰과 가장 달라요.

### 먼저 예상해 보세요

> u1이 도서관 PC에서 로그인하고 창만 닫았어요. 세션은 "30분 쉬면 끝"으로 정해 뒀어요. 다음 사람이 5분마다 새로 고침하면 언제 끝날까요?

**업무에 물어볼 것**: 이용자는 하루에 몇 번 로그인해도 참을까요? 함께 쓰는 기기가 있나요? 한 사람이 여러 기기를 동시에 쓰나요?

**이번 장에서 바뀌는 것**: 로그인하는 방법은 같아요. **번호를 바꾸는지**와 **끝내는 규칙**만 바꿔요.

### 세션의 하루를 따라가요

```mermaid
sequenceDiagram
    participant B as 브라우저
    participant S as 서버
    participant V as 세션 보관함
    B->>S: GET /login
    S->>V: 세션 만들기(CSRF 값)
    S-->>B: 쿠키: 번호 1
    B->>S: POST /login, 번호 1
    S->>V: 번호 1을 번호 2로 바꾸고 u1을 적음
    S-->>B: 쿠키: 번호 2
    B->>S: GET /me, 번호 2
    S->>V: 번호 2는 누구?
    V-->>S: u1
    B->>S: POST /logout, 번호 2
    S->>V: 번호 2를 지움
```

```text out=java/SessionLife part=1
로그인부터 로그아웃까지                     결과
로그인 전에도 세션 번호가 있나              있음
로그인 뒤 번호가 바뀌었나                   바뀜
새 번호로 /me                               u1
옛 번호로 /me                               302 /login
로그아웃 뒤, 적어 둔 번호로 /me             302 /login
```

로그인 창을 여는 순간 이미 세션이 생겼어요. CSRF 값([[AS-5부_세션과_브라우저_보안#^as-17|17장]])을 담아 둬야 해서예요. 로그인에 성공하자 번호가 바뀌었고, 옛 번호로는 아무것도 볼 수 없었어요.

**정확히 말하면** 스프링은 로그인에 성공하면 서블릿의 `changeSessionId()`로 **번호만** 바꾸고 안의 내용은 남겨요. 누구인지는 `SecurityContext`라는 상자에 담아 세션에 저장하고, 다음 요청에서 꺼내요. 이 상자의 여행은 [[AS-6부_Spring_Security_내부_동작#^as-21|21장]]에서 따라가요.

> [!note]- 더 깊이: 스프링이 저절로 저장하지 않는 때
> 폼 로그인처럼 스프링이 만든 로그인은 상자를 알아서 저장해요. 하지만 컨트롤러에서 직접 `SecurityContextHolder.setContext(...)`만 부르면 **이번 요청에서만** 로그인돼요. 다음 요청에도 이어지게 하려면 `SecurityContextRepository.saveContext(...)`를 불러야 해요. 스프링 시큐리티 6부터의 처음 동작이라, 옛 예제를 옮기면 "로그인했는데 다음 화면에서 풀려요"가 돼요.

### 쉰 시간과 전체 시간을 따로 세요

![[as-16-2_끝나는_네_가지.svg]]

쉰 시간만 세면 처음 질문의 답은 "**영영 안 끝나요**"예요. 부를 때마다 시계가 처음으로 돌아가니까요.

```text out=java/SessionLife part=2
2초 쉬면 끝(유휴 만료)
3초 쉬고 /me                                302 /login
1초마다 부르며 6초                          u1 (안 끝나요)
4초가 지나면 끝(절대 만료)도 켬, 1초마다    됨,됨,됨,끝,끝,끝
```

그래서 로그인한 때를 세션에 적어 두고, 그때부터 정한 시간이 지나면 쓰고 있어도 끝내요.

```java src=SessionLife#login
.formLogin(f -> f.successHandler((req, res, who) -> {
    var session = req.getSession();
    session.setMaxInactiveInterval(idle);        // 쉰 지 얼마면 끝낼까(초)
    session.setAttribute("loginAt", System.currentTimeMillis());
    res.sendRedirect("/me");
}))
.addFilterBefore(new TooOld(old), AuthorizationFilter.class)
```

```java src=SessionLife#absolute
/** 계속 쓰고 있어도 로그인한 지 오래되면 끝내요. */
static class TooOld extends OncePerRequestFilter {
    final long limit; TooOld(long seconds) { limit = seconds * 1000; }

    @Override protected void doFilterInternal(HttpServletRequest req,
            HttpServletResponse res, FilterChain next)
            throws ServletException, IOException {
        var session = req.getSession(false);
        Object at = session == null ? null : session.getAttribute("loginAt");
        if (at != null && System.currentTimeMillis() - (long) at > limit) {
            session.invalidate();
            SecurityContextHolder.clearContext();
        }
        next.doFilter(req, res);
    }
}
```

**정확히 말하면** 앞의 것을 **유휴 만료**, 뒤의 것을 **절대 만료**라고 해요. 서블릿 세션에는 유휴 만료만 있어요. 절대 만료는 위처럼 직접 만들어야 해요. 쿠키의 `Max-Age`는 브라우저가 지우는 시간이라 도둑이 적어 둔 번호에는 힘이 없어요.

### 한 번에 몇 곳까지 로그인할까요

```text out=java/SessionLife part=3
한 번에 한 곳만: PC로 로그인한 뒤 PC        u1
그때 휴대전화                               끝난 세션
```

`maximumSessions(1)`이면 PC에서 로그인하는 순간 휴대전화의 세션이 끝나요. 먼저 쓰던 쪽을 살리고 새 로그인을 막을 수도 있지만, 창을 닫고 온 본인이 못 들어오게 돼요.

> [!note]- 더 깊이: 서버가 여러 대일 때
> 이 기능의 명단은 처음에는 **서버 하나의 메모리**에 있어요. 서버가 두 대면 각자 자기 명단만 봐요. 세션 자체도 마찬가지라, 다음 요청이 다른 서버로 가면 로그인이 풀려요. 같은 서버로만 보내거나(고정 연결), 세션을 Redis 같은 곳에 함께 두거나(Spring Session), 번호 대신 서명한 토큰을 쓰는 방법이 있어요. 그 맞바꿈은 [[AS-10부_토큰_형식과_검증_정책#^as-39|39장]]와 [[AS-13부_브라우저_모바일_실시간_연결#^as-48|48장]]에서 이어져요.

### 일부러 깨 봐요: 로그인할 때 번호를 안 바꿔요

도둑이 먼저 서버에서 번호를 하나 받아요. 그 번호를 u1의 브라우저에 심어요. u1이 그 번호를 단 채 로그인해요.

![[as-16-3_심어_둔_번호.svg]]

```text out=java/SessionLife part=4
번호를 그대로 둠: 도둑이 심은 번호로 /me    u1
번호를 바꿈(처음 값): 심은 번호로 /me       302 /login
```

**원인**: 번호를 그대로 두면 도둑이 이미 아는 번호에 u1이 적혀요. 비밀번호를 몰라도 u1로 보여요. 이것을 **세션 고정**이라고 해요.

**고친 뒤**: 스프링의 처음 값은 로그인할 때 번호를 바꾸는 거예요. 심은 번호는 옛것이 됐어요. `sessionFixation(none())`이 설정에 있다면 까닭을 꼭 물어보세요.

**그래도 남는 위험**: 로그인한 **뒤의** 번호를 훔치면 막을 수 없어요. 번호를 심거나 훔치는 길은 하위 도메인의 쿠키([[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-10|10장]])와 XSS([[AS-5부_세션과_브라우저_보안#^as-19|19장]])예요.

### 무엇을 고를까요

| 정할 것 | 짧게 하면 | 길게 하면 |
|---|---|---|
| 쉰 시간 | 함께 쓰는 PC가 안전해요 | 글을 쓰다 잠시 비운 사람이 다시 로그인하지 않아요 |
| 전체 시간 | 훔친 번호가 곧 쓸모없어져요 | 매일 로그인하지 않아요 |
| 동시 로그인 | 계정 나눠 쓰기를 줄여요 | 휴대전화와 PC를 함께 써요 |

전체 시간을 길게 잡고 **중요한 일을 할 때만** 다시 확인하면([[AS-2부_신뢰_경계와_개인정보_최소화#^as-06|06장]]) 편함과 안전을 함께 얻을 수 있어요.

> [!example] 실무에서 만나면
> "배포할 때마다 모두 로그아웃돼요"는 세션이 서버 메모리에 있다는 뜻이에요. "가끔 로그인이 풀려요"는 서버가 둘 이상인데 세션을 함께 쓰지 않는다는 뜻일 때가 많아요. 로그인이 풀린 요청을 받은 서버의 이름이 로그인한 서버와 다른지부터 봐요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | OWASP: 번호는 64비트 이상 무작위, 유휴와 절대 만료를 서버에서. NIST SP 800-63B-4: 쿠키의 기한에 기대지 말 것(SHALL NOT), 두 가지 증거를 쓰는 단계에서 전체 24시간, 쉼 1시간 이하 권고(SHOULD) |
| **프레임워크 기본값** | 유휴 만료 30분(스프링 부트), 로그인할 때 번호 바꾸기, 동시 로그인 제한 없음, 절대 만료 **없음** |
| **이 책의 선택** | 쉼 30분, 전체 12시간, 중요한 일은 5분 안의 확인 |
| **여러분이 정할 것** | 두 시간의 숫자와 까닭, 함께 쓰는 기기에서의 규칙, 보관함의 자리 |

### 한 장으로 정리하면

| 질문 | 서버 세션 |
|---|---|
| **나온 배경** | HTTP는 앞의 요청을 기억하지 않아요 |
| **푸는 문제** | 요청마다 비밀번호를 보내지 않고도 누구인지 알아봐요 |
| **움직이는 방법** | 짐작할 수 없는 번호를 쿠키로 주고, 내용은 서버의 보관함에 둬요 |
| **장점** | 서버에서 지우면 바로 끝나요. 쿠키에는 아무 정보가 없어요 |
| **단점과 한계** | 보관함을 서버들이 함께 써야 해요. 번호를 훔치면 그 사람이 돼요 |
| **맞는 때** | 브라우저로 쓰는 서비스, 바로 로그아웃시켜야 하는 서비스 |
| **맞지 않는 때** | 다른 회사의 API를 부르는 앱처럼 쿠키가 없는 곳 |
| **대안과 맞바꿈** | 서명한 토큰은 보관함 없이 확인하지만 바로 끝내기 어려워요([[AS-12부_갱신_회수_로그아웃#^as-44\|44장]]) |

### 스스로 확인하기

**핵심 세 문장**

1. 쿠키에는 번호만 있고, 누구인지는 서버의 보관함에 있어요.
2. 로그인할 때 번호를 바꿔야 미리 심어 둔 번호가 쓸모없어져요.
3. 쉰 시간만 세면 계속 부르는 도둑의 세션은 안 끝나요.

**직접 풀어 보기**: 도서관 PC에 맞는 세션 규칙을 세 줄로 적어 보세요. 다른 업무로는 [[AS_연습문제#^ex-16|연습문제 16]], 답은 [[AS_연습문제_해설#^sol-16|해설 16]].

**면접 질문**: "세션 고정 공격은 무엇이고 스프링은 어떻게 막나요?" 꼬리 질문까지 [[AS_면접_질문#^iv-16|면접 질문 16]]에 있어요.

**이 장의 실습**: [[AS_실습_과제와_기록#^d01|D01]] 로그인 앞뒤의 세션 번호 견주기, [[AS_실습_과제와_기록#^d04|D04]] 로그아웃에 필요한 조건

**다음 장으로**: 브라우저는 우리 서버로 가는 요청이면 무조건 이 쿠키를 붙여요. 그 요청을 **남이 시켰다면** 어떻게 될까요?

### 출처

- [OWASP 세션 관리](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html), [NIST SP 800-63B-4 5절](https://pages.nist.gov/800-63-4/sp800-63b/session/)
- [Spring Security 세션 관리](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html)
- 실행한 것: `ch16.SessionLife`, 과제 `cards.Portal`. **증거의 수준**: 서버 하나의 로컬 실험. 시간은 빨리 보려고 초 단위로 줄였어요. 서버 여러 대는 해 보지 않았어요. 확인한 날 2026-12-25

---

## 17장. CSRF 보호가 필요한 기준은 무엇일까? ^as-17

**먼저 알면 좋은 것**: [[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-10|10장]]의 SameSite, [[AS-5부_세션과_브라우저_보안#^as-16|16장]]의 세션 · 이전 [[AS-5부_세션과_브라우저_보안#^as-16|16장]] · 다음 [[AS-5부_세션과_브라우저_보안#^as-18|18장]]

### 먼저 답부터

**"브라우저가 자격을 저절로 붙이는가?" 하나로 정해요. 쿠키면 필요하고, 우리 스크립트가 머리글에 넣는 토큰이면 필요 없어요. JWT인지 세션인지는 상관없어요.**

![[as-17-1_누가_붙이나.svg]]

- **CSRF**는 u1이 로그인해 둔 채로 연 남의 페이지가, u1의 이름으로 일을 시키는 공격이에요.
- 도둑은 답을 **읽지 못해도** 돼요. 일이 벌어지면 성공이에요.
- 막는 방법은 "남의 페이지가 알 수 없는 값"을 함께 요구하는 거예요.

### 먼저 예상해 보세요

> 팀장이 말해요. "우리는 JWT를 쓰니까 CSRF 보호는 꺼도 돼요." 무엇을 물어봐야 이 말이 맞는지 알 수 있을까요?

**업무에 물어볼 것**: 자격은 어디에 담겨 오나요? 상태를 바꾸는 GET 주소가 있나요? 같은 회사의 다른 이름(블로그, 이벤트 페이지)은 누가 관리하나요?

**이번 장에서 바뀌는 것**: 남의 페이지가 보내는 폼은 같아요. **우리 문의 설정**만 바꿔요.

### 남의 페이지는 고양이 사진만 보여 줘요

u1이 자전거 서비스에 로그인해 둔 채로 고양이 사진 페이지를 열었어요. 그 페이지는 보이지 않게 이 일을 해요.

```js src=17-csrf.mjs#evil
/** 남의 페이지가 하는 일. 화면에는 고양이 사진만 보여요. */
const evilForm = to => {
  const f = document.createElement('form');
  f.method = 'POST'; f.action = to;                  // 주소만 알면 돼요
  f.innerHTML = '<input name="to" value="thief@evil.test">';
  document.body.append(f); f.submit();
};
```

폼은 어느 주소로든 보낼 수 있어요. 그러면 브라우저는 받는 쪽의 쿠키를 붙여요.

```mermaid
sequenceDiagram
    participant U as u1의 브라우저
    participant E as evil.other.test
    participant R as rent.example.test
    Note over U,R: u1은 이미 로그인했어요
    U->>E: 고양이 사진 보기
    E-->>U: 사진과 숨은 폼
    U->>R: POST /mail (to=도둑의 메일) + u1의 세션 쿠키
    R-->>U: 바뀌었어요
    Note over U: 화면은 못 읽어도 일은 벌어졌어요
```

진짜 Chromium으로 열 가지 문에 해 봤어요.

```text out=browser/17-csrf
문과 세션 쿠키                                알림 메일             답
CSRF 확인을 끔, SameSite=None                 도둑의 메일로 바뀜    200
CSRF 확인을 끔, SameSite=Lax                  그대로                302
같은 것을 blog.example.test에서               도둑의 메일로 바뀜    200
CSRF 확인을 켬, SameSite=None                 그대로                403
CSRF 확인을 켬, blog.example.test에서         그대로                403
Sec-Fetch-Site를 봄, blog.example.test에서    그대로                403
CSRF 확인을 켰지만 GET으로 바꾸는 주소        도둑의 메일로 바뀜    200
JWT를 쿠키에 담고 확인을 끔                   도둑의 메일로 바뀜    200
JWT를 머리글로 받는 문(세션 설정은 안 적음)   도둑의 메일로 바뀜    200
JWT를 머리글로 받는 문, STATELESS             그대로                401
```

![[as-17-2_문마다_결과.svg]]

**정확히 말하면** 이 공격이 되려면 셋이 필요해요. 자격이 저절로 붙고, 상태를 바꾸는 요청이고, 도둑이 요청의 **모든 칸을 미리 채울 수** 있어야 해요. CSRF 값은 셋째를 깨요.

### 모르는 값 하나를 함께 요구해요

서버가 세션마다 무작위 값을 만들고, 우리 페이지의 폼에 숨겨 넣어요. 상태를 바꾸는 요청에 이 값이 없거나 틀리면 403이에요. 남의 페이지는 우리 페이지를 **읽을 수 없어서**([[AS-5부_세션과_브라우저_보안#^as-18|18장]]) 값을 몰라요.

스프링은 처음부터 이렇게 해요. GET, HEAD, OPTIONS, TRACE는 "읽기만 하는 요청"으로 보고 확인하지 않아요. 표의 "GET으로 바꾸는 주소" 줄이 뚫린 까닭이에요. 확인을 켜 두었어도 **GET으로 상태를 바꾸면** 소용없어요.

> [!note]- 더 깊이: 화면을 스크립트로 그리는 앱이라면
> 폼이 없으니 값을 쿠키(`XSRF-TOKEN`)로 주고, 스크립트가 읽어서 머리글(`X-XSRF-TOKEN`)로 되돌려 보내게 해요. 이 쿠키는 스크립트가 읽어야 해서 `HttpOnly`가 아니에요. 남의 페이지는 이 쿠키를 읽지 못하니 머리글을 만들 수 없어요. 스프링 시큐리티 7에서는 `csrf(c -> c.spa())` 한 줄이 이 설정을 해 줘요.
>
> 스프링이 주는 값은 요청마다 달라 보여요. 압축된 답의 길이로 비밀을 맞히는 공격(BREACH)을 어렵게 하려고 무작위 값을 섞어서예요. 안에 든 진짜 값은 세션 동안 같아요.

### SameSite와 Sec-Fetch-Site는 무엇을 더해 주나요

`SameSite=Lax`는 남의 사이트가 보낸 폼에 쿠키를 붙이지 않게 해요. 그래서 둘째 줄은 로그인하러 가라는 답(302)이 나왔어요. 하지만 **blog.example.test**에서 보낸 폼은 뚫렸어요. 브라우저는 뒤의 이름이 같으면 같은 편(same-site)으로 봐요.

요즘 브라우저는 요청마다 "누가 시켰는지"를 `Sec-Fetch-Site` 머리글로 알려 줘요. 스크립트가 바꿀 수 없는 머리글이에요. 이것으로 거르는 문도 하위 이름에서 온 폼을 막았어요.

```java src=Csrf#fetch
/** 토큰 대신 브라우저가 붙이는 Sec-Fetch-Site를 보는 문. */
@Bean @Order(4) SecurityFilterChain fetchSite(HttpSecurity http)
        throws Exception {
    RequestMatcher foreign = q -> !q.getMethod().equals("GET")
            && !"same-origin".equals(q.getHeader("Sec-Fetch-Site"));
    return http.securityMatcher("/fetch/**").csrf(c -> c.disable())
            .authorizeHttpRequests(a -> a
                    .requestMatchers(foreign).denyAll()
                    .anyRequest().authenticated()).build();
}
```

**정확히 말하면** OWASP는 요즘 브라우저만 상대한다면 이 머리글로 막는 방법도 된다고 적어요. 다만 머리글이 없는 옛 브라우저를 위해 `Origin`을 확인하는 대비책을 꼭 두라고 해요. 위 코드는 머리글이 없으면 거절해서 옛 브라우저는 아예 못 써요.

### 일부러 깨 봐요: 토큰을 쓰는 문인데 세션도 받아 줘요

"JWT를 머리글로만 받으니 꺼도 된다"는 **맞는** 말이에요. 그런데 표의 끝에서 둘째 줄은 뚫렸어요.

```java src=Csrf#bearer
/** 토큰을 머리글로만 받는 문. 그런데 세션을 어떻게 할지 안 적었어요. */
@Bean @Order(3) SecurityFilterChain bearer(HttpSecurity http)
        throws Exception {
    return http.securityMatcher("/bearer/**")
            .authorizeHttpRequests(a -> a.anyRequest().authenticated())
            .oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults()))
            .csrf(c -> c.disable()).build();
}
```

**원인**: 토큰 확인을 **더했을** 뿐, 세션을 보지 말라고는 안 적었어요. 같은 서버에 폼 로그인이 있으니 브라우저가 붙인 세션 쿠키로도 u1이 됐어요. 자격이 저절로 붙는 길이 하나 남아 있던 거예요. 토큰을 쿠키에 담은 문도 같은 까닭으로 뚫렸어요.

**고친 뒤**: `sessionCreationPolicy(STATELESS)`를 적은 문은 세션 쿠키를 보지 않아 401이에요. [[AS_실습_과제와_기록#^d02|D02]]에서 이것만 따로 확인해요.

**그래도 남는 위험**: 우리 페이지에 남의 스크립트가 들어오면([[AS-5부_세션과_브라우저_보안#^as-19|19장]]) CSRF 값을 읽어서 함께 보내요. CSRF 보호는 **남의 페이지**만 막아요.

### 무엇을 고를까요

| 방법 | 맞는 때 | 대가 |
|---|---|---|
| 세션마다 CSRF 값(스프링의 처음 값) | 쿠키로 로그인하는 모든 웹 | 페이지마다 값을 넣어야 해요 |
| 쿠키로 주고 머리글로 받기 | 화면을 스크립트로 그리는 앱 | 값이 든 쿠키를 스크립트가 읽을 수 있어요 |
| Sec-Fetch-Site와 Origin 확인 | 요즘 브라우저만 쓰는 곳 | 옛 브라우저를 위한 대비책이 필요해요 |
| SameSite만 | 혼자서는 고르지 않아요 | 하위 이름과 갓 만든 쿠키의 예외가 있어요 |
| 끄기 | 쿠키를 자격으로 **전혀** 안 받는 API | 나중에 누가 폼 로그인을 더하면 뚫려요 |

> [!example] 실무에서 만나면
> `csrf(c -> c.disable())`를 보면 옆 줄을 찾아요. 같은 문에 `STATELESS`가 있고 쿠키에서 토큰을 꺼내는 코드가 없으면 괜찮아요. 하나라도 어긋나면 이 장의 폼을 로컬에서 보내 봐요. 끈 까닭을 주석 한 줄로 남기면 다음 사람이 덜 헤매요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | RFC 9110: GET은 상태를 바꾸지 않는 안전한 메서드. OWASP: 상태를 바꾸는 요청에 CSRF 값이나 Fetch Metadata 확인, SameSite는 겹쳐 쓰는 방어 |
| **프레임워크 기본값** | 스프링은 **켜져** 있고 GET, HEAD, OPTIONS, TRACE는 확인하지 않아요. 토큰 문(`oauth2ResourceServer`)은 `Authorization` 머리글로 온 요청만 확인에서 빼 줘요 |
| **이 책의 선택** | 브라우저 문은 켜고, `/api/**`는 `STATELESS`와 함께 꺼요 |
| **여러분이 정할 것** | 어느 문이 쿠키를 자격으로 받는지의 표, 하위 이름을 누가 관리하는지 |

### 한 장으로 정리하면

| 질문 | CSRF 보호 |
|---|---|
| **나온 배경** | 브라우저는 누가 시킨 요청이든 쿠키를 붙여요 |
| **푸는 문제** | 남의 페이지가 u1의 이름으로 일을 시키는 것을 막아요 |
| **움직이는 방법** | 우리 페이지만 아는 값을 함께 요구하고, 없으면 403이에요 |
| **장점** | 이용자는 모르게 막아요. 스프링에 들어 있어요 |
| **단점과 한계** | XSS가 있으면 소용없어요. GET으로 바꾸는 주소는 못 지켜요 |
| **맞는 때** | 쿠키(세션이든 토큰이든)로 로그인하는 모든 변경 요청 |
| **맞지 않는 때** | 머리글의 토큰만 받는 API, 서버끼리의 호출 |
| **대안과 맞바꿈** | 머리글로 토큰을 보내면 필요 없지만, 스크립트가 토큰을 쥐게 돼요([[AS-13부_브라우저_모바일_실시간_연결#^as-48\|48장]]) |

### 스스로 확인하기

**핵심 세 문장**

1. 브라우저가 저절로 붙이는 자격이면 CSRF 보호가 필요해요.
2. SameSite는 같은 회사의 다른 이름을 막지 않아요.
3. 끄려면 세션을 안 본다는 설정(`STATELESS`)이 함께 있어야 해요.

**직접 풀어 보기**: 팀장에게 물어볼 두 문장을 적어 보세요. 다른 업무로는 [[AS_연습문제#^ex-17|연습문제 17]], 답은 [[AS_연습문제_해설#^sol-17|해설 17]].

**면접 질문**: "REST API에서는 CSRF 보호를 꺼도 되나요?" 꼬리 질문까지 [[AS_면접_질문#^iv-17|면접 질문 17]]에 있어요.

**이 장의 실습**: [[AS_실습_과제와_기록#^d03|D03]] 같은 세션으로 CSRF 값 있고 없고, [[AS_실습_과제와_기록#^d04|D04]] 로그아웃에 필요한 조건

**다음 장으로**: 남의 페이지가 요청을 **보내는** 것은 봤어요. 그 답을 **읽는** 것은 누가 정할까요?

### 출처

- [OWASP CSRF 막기](https://cheatsheetseries.owasp.org/cheatsheets/Cross-Site_Request_Forgery_Prevention_Cheat_Sheet.html), [RFC 9110 9.2.1절 안전한 메서드](https://www.rfc-editor.org/rfc/rfc9110#section-9.2.1)
- [Spring Security CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html), [Fetch Metadata](https://w3c.github.io/webappsec-fetch-metadata/)
- 실행한 것: `browser/17-csrf`(서버는 `ch17.Csrf`), 과제 `cards.Portal`. **증거의 수준**: Chromium 하나로 본 로컬 실험. Firefox와 Safari는 해 보지 않았어요. 확인한 날 2026-12-25

---

## 18장. CORS를 허용하면 누구나 API를 쓸 수 있을까? ^as-18

**먼저 알면 좋은 것**: [[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-10|10장]]의 출처와 사이트, [[AS-5부_세션과_브라우저_보안#^as-17|17장]]의 남의 폼 · 이전 [[AS-5부_세션과_브라우저_보안#^as-17|17장]] · 다음 [[AS-5부_세션과_브라우저_보안#^as-19|19장]]

### 먼저 답부터

**아니요. CORS는 "남의 페이지가 답을 읽어도 되는지"를 브라우저에게 알려 주는 표시예요. 누가 API를 써도 되는지는 여전히 토큰과 권한이 정해요.**

![[as-18-2_누가_막나.svg]]

- 처음에는 **못 읽어요.** 이것이 동일 출처 정책이고, CORS는 그 예외를 적는 방법이에요.
- 못 읽어도 **일은 벌어질 수** 있어요. CSRF와 헷갈리지 마세요.
- 모든 출처를 되비추면서 쿠키를 허락하면 **남의 페이지가 u1의 답을 읽어요.**

### 먼저 예상해 보세요

> 개발 중에 화면에 "CORS 오류"가 떠서 `*`을 넣었더니 안 돼요. 검색해 보니 온 출처를 그대로 되돌려주면 된다고 해서 그렇게 했더니 잘 돼요. 무엇이 열렸을까요?

**업무에 물어볼 것**: 이 API를 부르는 웹 주소는 몇 개이고 누가 관리하나요? 쿠키로 로그인하나요, 머리글의 토큰인가요?

**이번 장에서 바뀌는 것**: 부르는 페이지의 코드는 같아요. **서버가 붙이는 머리글**만 바꿔요.

### 읽는 것과 하는 것을 나눠 봐요

`evil.other.test`의 페이지가 u1의 쿠키를 달고 우리 API를 불러요.

```js src=18-cors.mjs#call
/** 페이지 안에서 부르는 코드. 쿠키를 함께 보내 달라고 해요. */
const call = async ([url, method, type, token]) => {
  const headers = {};
  if (type) headers['Content-Type'] = type;
  if (token) headers.Authorization = 'Bearer x';
  const body = method === 'GET' ? undefined : '{}';
  try {
    const how = { method, headers, body, credentials: 'include' };
    return '읽음: ' + await (await fetch(url, how)).text();
  } catch { return '못 읽음'; }
};
```

세 가지 설정에서 세 가지를 따로 적었어요. 미리 물었는지, **서버가 일을 했는지**, 페이지가 답을 읽었는지예요.

```text out=browser/18-cors
설정과 부른 출처    보낸 요청        미리 묻기      서버가 일함 페이지가 받은 것
설정 없음, evil     GET              안 함          예          못 읽음
설정 없음, evil     POST text/plain  안 함          예          못 읽음
설정 없음, evil     POST JSON        함(허락 없음)  아니요      못 읽음
이름을 적음, web    GET              안 함          예          읽음: u1의 대여 기록
이름을 적음, web    POST JSON        함(200)        예          읽음: u1의 대여 기록
이름을 적음, evil   GET              안 함          아니요      못 읽음
이름을 적음, evil   POST text/plain  안 함          아니요      못 읽음
이름을 적음, evil   POST JSON        함(403)        아니요      못 읽음
모두 되비춤, evil   GET              안 함          예          읽음: u1의 대여 기록
모두 되비춤, evil   POST text/plain  안 함          예          읽음: u1의 대여 기록
```

![[as-18-1_읽기와_하기.svg]]

첫 두 줄이 중요해요. 설정이 없을 때 페이지는 답을 **못 읽었지만** 서버는 **일을 했어요.** 브라우저가 답을 가렸을 뿐이에요. 이 요청이 상태를 바꾸는 일이었다면 [[AS-5부_세션과_브라우저_보안#^as-17|17장]]의 CSRF예요.

**정확히 말하면** 브라우저는 폼으로도 보낼 수 있는 **단순한 요청**(GET, 또는 `text/plain`이나 폼 형식의 POST)은 묻지 않고 바로 보내요. 답에 허락하는 머리글이 없으면 스크립트에게 안 보여 줘요.

### 단순하지 않으면 먼저 물어봐요

`application/json`이나 `Authorization` 머리글이 붙으면 폼으로는 만들 수 없는 요청이에요. 그래서 브라우저가 **먼저 물어봐요**(사전 요청).

```mermaid
sequenceDiagram
    participant P as web.example.test의 페이지
    participant B as 브라우저
    participant A as API
    P->>B: fetch(JSON POST)
    B->>A: OPTIONS, Origin: web, 이 방법과 머리글 써도 돼요?
    A-->>B: 200, Access-Control-Allow-Origin: web
    B->>A: POST, Origin: web, 쿠키나 토큰
    A-->>B: 200, Allow-Origin: web, 내용
    B-->>P: 내용을 보여 줌
```

설정이 없는 서버는 물음에 허락하지 않았고, JSON POST는 **아예 가지 않았어요**(셋째 줄의 "아니요"). 이름을 적은 서버도 evil의 물음에 403으로 답했어요.

물음(OPTIONS)에는 토큰이 **안 붙어요.** 그래서 인증보다 CORS 확인이 먼저 와야 해요. 스프링에서 `http.cors(...)`를 적으면 이 확인이 필터 줄의 앞쪽에 들어가요. MVC의 `@CrossOrigin`만 붙이면 물음이 인증에서 401로 막혀요.

### 이름을 적은 출처에만 열어요

```java src=Cors#list
/** 이름을 적은 출처만 읽게 해 줘요. */
static CorsConfigurationSource only(String origin) {
    var c = new CorsConfiguration();
    c.setAllowedOrigins(List.of(origin));
    c.setAllowedMethods(List.of("GET", "POST"));
    c.setAllowedHeaders(List.of("Authorization", "Content-Type"));
    c.setAllowCredentials(true);
    return request -> c;
}
```

이 설정에서 스프링은 허락하지 않은 출처의 요청을 **컨트롤러에 가기 전에** 403으로 거절했어요. 그래서 evil의 줄은 "서버가 일함"도 모두 아니요예요.

**정확히 말하면** 이 거절은 덤이에요. `Origin`은 브라우저만 정직하게 적어요. 브라우저가 아닌 프로그램은 빼거나 마음대로 적어요. [[AS_실습_과제와_기록#^d05|D05]]의 마지막 줄에서 `Origin` 없이 토큰만 가진 프로그램은 200을 받았어요.

> [!note]- 더 깊이: 허락한 뒤에 확인할 머리글
> - `Access-Control-Allow-Credentials: true`면 출처에 `*`을 쓸 수 없어요. 브라우저가 거절해요.
> - 출처마다 답이 다르면 `Vary: Origin`이 있어야 해요. 없으면 공유 캐시가 한 출처의 허락을 다른 출처에 줘요([[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-11|11장]]). 스프링은 붙여 줘요.
> - 스크립트가 읽을 수 있는 응답 머리글은 몇 개뿐이에요. `Retry-After`나 `WWW-Authenticate`를 읽게 하려면 `Access-Control-Expose-Headers`에 적어요.
> - `Access-Control-Max-Age`는 물음의 답을 기억하는 시간이에요. 길면 설정을 고쳐도 늦게 반영돼요.

### 일부러 깨 봐요: 모두에게 "당신은 괜찮아요"라고 답해요

```java src=Cors#mirror
/** 누가 물어도 "당신은 괜찮아요"라고 답해요. */
static CorsConfigurationSource everyone() {
    var c = new CorsConfiguration();
    c.setAllowedOriginPatterns(List.of("*"));        // 온 출처를 그대로 되비춰요
    c.setAllowedMethods(List.of("*"));
    c.setAllowedHeaders(List.of("*"));
    c.setAllowCredentials(true);
    return request -> c;
}
```

**원인**: 표의 마지막 두 줄에서 evil의 페이지가 **`u1의 대여 기록`을 읽었어요.** `*`과 쿠키를 함께 쓰는 것은 브라우저가 막아 주지만, 온 출처를 하나하나 되비추면 막아 줄 수 없어요. `allowedOriginPatterns("*")`가 바로 그 일이에요.

**고친 뒤**: 운영의 웹 주소를 설정에 **그대로** 적어요. 개발 주소(`http://localhost:3000`)는 개발 설정 파일에만 둬요. 끝 글자로 비교하는 규칙(`endsWith("example.test")`)은 `evil-example.test`도 받아 주니 쓰지 않아요.

**그래도 남는 위험**: 허락한 웹 주소에 XSS([[AS-5부_세션과_브라우저_보안#^as-19|19장]])가 있으면 그 페이지의 이름으로 모두 읽혀요. 허락하는 이름이 늘수록 지킬 곳도 늘어요.

### 무엇을 고를까요

| 상황 | 설정 | 까닭 |
|---|---|---|
| 웹과 API가 같은 출처 | CORS를 안 켜요 | 필요 없으면 안 여는 것이 가장 안전해요 |
| 다른 출처의 우리 웹, 머리글 토큰 | 이름을 적고 credentials는 끔 | 쿠키가 안 가니 CSRF 걱정도 없어요 |
| 다른 출처의 우리 웹, 쿠키 | 이름을 적고 credentials를 켬 | CSRF 보호를 함께 켜요 |
| 누구나 읽는 공개 정보 | `*`, credentials는 끔 | 로그인과 상관없는 답이라 괜찮아요 |
| 파트너의 서버가 부름 | CORS를 안 켜요 | 서버끼리는 CORS를 안 봐요 |

> [!example] 실무에서 만나면
> "CORS 오류"라고 뜬다고 모두 CORS 설정 탓은 아니에요. 서버가 500이나 401로 답하면서 허락 머리글을 안 붙이면 브라우저는 그것도 CORS 오류라고 말해요. 개발자 도구의 네트워크 칸에서 **물음이 실패했는지, 본 요청이 실패했는지**와 상태 코드를 먼저 봐요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | WHATWG Fetch: 단순한 요청은 묻지 않고, credentials와 `*`은 함께 못 써요. RFC 6750 같은 토큰 표준은 CORS와 별개예요 |
| **프레임워크 기본값** | 스프링은 CORS가 **꺼져** 있어요. 켜면 허락 안 한 출처를 403으로 거절해요. `allowedOrigins("*")`에 credentials를 켜면 오류를 내지만 `allowedOriginPatterns("*")`은 받아 줘요 |
| **이 책의 선택** | `/api/**`는 `https://web.example.test` 하나, credentials 끔 |
| **여러분이 정할 것** | 허락할 주소의 목록과 주인, 목록을 바꾸는 절차 |

### 한 장으로 정리하면

| 질문 | CORS |
|---|---|
| **나온 배경** | 브라우저는 남의 출처의 답을 못 읽게 해요. 그런데 웹과 API의 주소가 갈라졌어요 |
| **푸는 문제** | 정한 출처의 페이지에만 답을 읽게 해 줘요 |
| **움직이는 방법** | 서버가 허락하는 출처를 머리글로 알리고 브라우저가 지켜요 |
| **장점** | 화면 코드를 바꾸지 않고 서버 설정만으로 정해요 |
| **단점과 한계** | 브라우저만 지켜요. 단순한 요청이 도착하는 것은 못 막아요 |
| **맞는 때** | 다른 출처의 우리 웹이 API를 부를 때 |
| **맞지 않는 때** | API를 지키는 수단으로 쓸 때. 그건 인증과 인가의 일이에요 |
| **대안과 맞바꿈** | 앞단에서 웹과 API를 한 출처로 묶으면 CORS가 사라져요. 대신 앞단을 관리해야 해요 |

### 스스로 확인하기

**핵심 세 문장**

1. CORS는 남의 페이지가 답을 읽어도 되는지를 정해요.
2. 답을 못 읽어도 서버는 이미 일을 했을 수 있어요.
3. 온 출처를 되비추며 쿠키를 허락하면 누구에게나 연 것과 같아요.

**직접 풀어 보기**: 개발용 주소를 운영에서 허락하지 않으려면 설정을 어떻게 나눌지 적어 보세요. 다른 업무로는 [[AS_연습문제#^ex-18|연습문제 18]], 답은 [[AS_연습문제_해설#^sol-18|해설 18]].

**면접 질문**: "CORS는 무엇을 보호하고 무엇을 보호하지 않나요?" 꼬리 질문까지 [[AS_면접_질문#^iv-18|면접 질문 18]]에 있어요.

**이 장의 실습**: [[AS_실습_과제와_기록#^d05|D05]] 허락한 출처, 안 한 출처, 토큰 없는 요청 견주기

**다음 장으로**: 여기까지는 모두 **남의 페이지** 이야기였어요. 우리 페이지 안에서 남의 스크립트가 돌면 어떻게 될까요?

### 출처

- [WHATWG Fetch의 CORS](https://fetch.spec.whatwg.org/#http-cors-protocol), [MDN CORS](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/CORS)
- [Spring Security CORS](https://docs.spring.io/spring-security/reference/servlet/integrations/cors.html)
- 실행한 것: `browser/18-cors`(서버는 `ch18.Cors`), 과제 `cards.Portal`. **증거의 수준**: Chromium 하나로 본 로컬 실험. 확인한 날 2026-12-25

---

## 19장. XSS·CSP와 쿠키 속성은 무엇을 막을까? ^as-19

**먼저 알면 좋은 것**: [[AS-3부_HTTP_HTTPS와_브라우저의_경계#^as-10|10장]]의 HttpOnly, [[AS-5부_세션과_브라우저_보안#^as-17|17장]]의 CSRF 값 · 이전 [[AS-5부_세션과_브라우저_보안#^as-18|18장]] · 다음 [[AS-6부_Spring_Security_내부_동작#^as-20|20장]]

### 먼저 답부터

**XSS는 남이 쓴 글이 우리 페이지의 "코드"가 되는 일이에요. 넣는 자리마다 글자로 바꾸는 것이 첫째 방어, CSP는 실수했을 때의 둘째 방어, HttpOnly는 훔쳐 가는 것만 막는 셋째예요.**

![[as-19-1_글자가_코드가_되는_곳.svg]]

- 우리 페이지에서 돈 스크립트는 **우리 이름**으로 움직여요.
- 글자로 바꾸는 방법은 HTML, 주소, 스크립트 **자리마다** 달라요.
- HttpOnly 쿠키는 못 읽어도 **쓸 수는** 있어요.

### 먼저 예상해 보세요

> 세션 쿠키에 HttpOnly를 붙였어요. 누군가 "이제 XSS가 있어도 세션은 안전하다"고 말해요. 이 말이 맞을까요?

**업무에 물어볼 것**: 이용자가 쓴 글이 화면에 나오는 곳은 어디인가요? 굵은 글씨나 링크 같은 **꾸밈**을 허락하나요? 바깥에서 불러오는 스크립트는 몇 개인가요?

**이번 장에서 바뀌는 것**: 후기의 글자는 같아요. **화면에 넣는 방법**만 바꿔요.

### 넣는 방법이 글자와 코드를 갈라요

u2가 후기에 이런 글을 남겼어요. 시험이라 하는 일은 제목을 바꾸는 것뿐이에요.

```js src=19-xss.mjs#marks
const TAG = '<img src=x onerror="document.title=\'돌았음\'">';
const LINK = "javascript:void(document.title='돌았음')";
```

```java src=Board#render
case "raw"    -> "<p>" + text + "</p>";                       // 그대로 이어 붙임
case "html"   -> "<p>" + HtmlUtils.htmlEscape(text) + "</p>";  // 글자로 바꿈
case "href"   -> "<a id=a href=\"" + HtmlUtils.htmlEscape(text)
                     + "\">누리집</a>";                       // 주소 자리
```

```text out=browser/19-xss part=1
후기를 화면에 그리는 방법                         후기 속 스크립트
HTML에 그대로 이어 붙임                           돌았음
HTML 글자로 바꿔서 붙임                           안 돌았음
화면 코드에서 innerHTML로 넣음                    돌았음
화면 코드에서 textContent로 넣음                  안 돌았음
HTML 글자로 바꿔서 href에 넣음                    돌았음
```

그대로 이어 붙이면 `<img …>`가 진짜 태그가 돼요. `<`를 `&lt;`로 바꾸면 화면에는 똑같이 보이지만 태그가 아니라 **글자**예요.

마지막 줄을 보세요. 글자로 **바꿨는데도** 돌았어요. `javascript:`로 시작하는 주소에는 바꿀 글자가 없어요. 주소 자리에는 `https:`로 시작하는지 확인하는 **다른** 검사가 필요해요.

**정확히 말하면** 저장된 글에서 오면 저장형, 주소의 값에서 오면 반사형, 화면 스크립트가 스스로 넣으면 DOM형 XSS라고 불러요. 이름은 달라도 고치는 곳은 하나예요. **화면에 넣는 그 순간**이에요. 저장할 때 바꾸면 같은 글을 앱이나 엑셀로 내보낼 때 깨져요.

| 넣는 자리 | 맞는 방법 |
|---|---|
| HTML 본문과 속성 | 템플릿이 저절로 바꾸게 둬요(타임리프의 `th:text`, 리액트의 `{값}`) |
| 화면 코드 | `innerHTML` 대신 `textContent` |
| 주소(`href`, `src`) | `https:`와 `mailto:`처럼 허락할 방식만 받아요 |
| 스크립트 안의 자료 | 이어 붙이지 말고 JSON으로 따로 받아요 |
| 꾸밈을 허락하는 글 | 검증된 정리 도구(DOMPurify, OWASP Java HTML Sanitizer)로 허락할 태그만 남겨요 |

### CSP는 실수했을 때를 위한 둘째 줄이에요

브라우저에게 "이 번호표가 붙은 스크립트만 돌려라"라고 알려요.

```java src=Board#csp
/** 이번 답에서만 쓰는 번호표(nonce)가 붙은 스크립트만 돌려요. */
static String policy(String nonce) {
    return "default-src 'self'; script-src 'nonce-" + nonce + "'; "
            + "object-src 'none'; base-uri 'none'; frame-ancestors 'none'";
}
```

```mermaid
flowchart LR
    A["후기 속 스크립트"] --> B{"글자로<br>바꿨나"}
    B -->|예| C["글자로 보임"]
    B -->|깜빡함| D{"CSP의<br>번호표가 있나"}
    D -->|없음| E["브라우저가 안 돌림"]
    D -->|CSP가 없거나<br>unsafe-inline| F["돌아감"]
```

```text out=browser/19-xss part=2
그대로 붙였지만 CSP가 있음                        후기 속 스크립트
script-src에 'unsafe-inline'                      돌았음
script-src 'nonce-…'                              안 돌았음
innerHTML + script-src 'nonce-…'                  안 돌았음
```

똑같이 그대로 붙인 실수인데, 번호표를 쓰는 CSP는 막았고 `'unsafe-inline'`을 적은 CSP는 **못 막았어요.** 오류를 없애려고 이 말을 넣으면 CSP가 없는 것과 비슷해져요.

> [!note]- 더 깊이: CSP를 켜는 차례
> 1. `Content-Security-Policy-Report-Only`로 시작해요. 막지 않고 어기는 것만 알려 줘요.
> 2. 화면에 바로 적은 스크립트와 `onclick=` 속성을 파일로 옮기고 번호표를 붙여요.
> 3. 며칠 동안 새 위반이 없으면 진짜 머리글로 바꿔요.
>
> 번호표는 답마다 새로 만들어야 해요. 그래서 HTML을 오래 캐시하는 페이지와는 안 맞아요. 그때는 스크립트 내용의 해시를 적는 방법이 있어요. 모든 `<script>`에 번호표를 저절로 붙이는 필터는 만들지 마세요. 끼어든 스크립트에도 붙어요.

**정확히 말하면** CSP는 XSS를 **고치지 않아요.** 돌지 못하게 할 뿐이고, 그 자리에 가짜 로그인 폼을 그리는 HTML은 여전히 들어올 수 있어요.

### 일부러 깨 봐요: HttpOnly면 안전하다고 믿어요

스크립트가 한 번 돌았다고 해 봐요.

```js src=19-xss.mjs#stolen
/** 스크립트가 한 번 돌면 할 수 있는 일. 우리 페이지의 이름으로 움직여요. */
const inside = async () => {
  const token = localStorage.getItem('at');  // 저장소의 토큰
  const cookie = document.cookie.includes('JSESSIONID');  // HttpOnly 쿠키
  const _csrf = document.querySelector('meta[name=_csrf]').content;
  const body = new URLSearchParams({ to: 'thief@evil.test', _csrf });
  // 쿠키는 저절로 붙어요
  const r = await fetch('/mail', { method: 'POST', body });
  return { token: token !== null, cookie, changed: r.ok };
};
```

```text out=browser/19-xss part=3
스크립트가 돈 다음에 해 본 일                     결과
localStorage의 토큰 읽기                          읽음
HttpOnly 세션 쿠키 읽기                           못 읽음
그 쿠키로 알림 메일 바꾸기                        바뀜
```

![[as-19-2_한_번_돌면.svg]]

**원인**: HttpOnly는 `document.cookie`로 **읽는 것**만 막아요. 우리 페이지에서 보낸 요청에는 쿠키가 저절로 붙고, CSRF 값도 페이지 안에 있으니 읽어서 함께 보낼 수 있어요. 도둑은 쿠키를 가져가지 않고 **그 자리에서** 메일을 바꿨어요.

**고친 뒤**: 먼저 화면에 넣는 곳을 고쳐요. 메일 바꾸기 같은 일에는 비밀번호나 패스키를 한 번 더 물어요([[AS-2부_신뢰_경계와_개인정보_최소화#^as-06|06장]]). 스크립트는 그 답을 몰라요.

**그래도 남는 위험**: 우리가 불러오는 **바깥 스크립트**(분석, 광고, 채팅)도 우리 이름으로 움직여요. 꼭 필요한 것만 두고, 돈과 개인정보를 다루는 화면에는 아예 넣지 않아요.

### 무엇을 고를까요

| 방어 | 막는 것 | 못 막는 것 |
|---|---|---|
| 자리마다 글자로 바꾸기 | 글이 코드가 되는 일 | 빠뜨린 한 곳 |
| CSP(번호표) | 빠뜨린 곳의 스크립트 | 가짜 폼 같은 HTML, `unsafe-inline`을 적은 경우 |
| HttpOnly | 세션 번호를 가져가기 | 열려 있는 동안 쓰기 |
| 토큰을 메모리에만 | 나중에 저장소를 뒤지기 | 돌고 있는 동안 가로채기 |
| 중요한 일에 다시 확인 | 몰래 시키는 큰일 | 읽기 |

> [!example] 실무에서 만나면
> 코드에서 `innerHTML`, `v-html`, `dangerouslySetInnerHTML`, `th:utext`를 찾아보세요. 이용자가 쓴 글이 닿는 곳이면 그 줄이 문제예요. 관리자 화면을 특히 봐요. 이용자의 글을 **가장 큰 권한**을 가진 사람이 열어 보는 곳이에요.

### 누가 정한 것인가요

| 정한 쪽 | 내용 |
|---|---|
| **표준과 권고** | OWASP: 자리에 맞춰 바꾸기가 먼저, CSP는 둘째 방어. W3C CSP Level 3: 번호표와 해시로 스크립트 허락 |
| **프레임워크 기본값** | 스프링은 CSP를 **붙이지 않아요.** 서비스마다 달라서예요. 톰캣의 세션 쿠키에는 HttpOnly가 붙어요. 옛 `X-XSS-Protection`은 0으로 꺼서 보내요 |
| **이 책의 선택** | 번호표 CSP, 세션은 HttpOnly 쿠키, 메일 바꾸기에는 다시 확인 |
| **여러분이 정할 것** | 꾸밈을 허락할 곳, 바깥 스크립트의 목록과 책임자, CSP 위반 보고를 볼 사람 |

### 한 장으로 정리하면

| 질문 | XSS 방어 |
|---|---|
| **나온 배경** | HTML은 글자와 코드가 한 줄에 섞여 있어요 |
| **푸는 문제** | 남이 쓴 글이 우리 페이지의 코드로 돌지 않게 해요 |
| **움직이는 방법** | 넣는 자리에 맞춰 글자로 바꾸고, CSP로 허락한 스크립트만 돌려요 |
| **장점** | 요즘 템플릿은 처음부터 바꿔 줘요 |
| **단점과 한계** | 한 곳만 빠뜨려도 뚫려요. CSP는 옛 화면에 켜기 어려워요 |
| **맞는 때** | 남이 쓴 글자가 화면에 닿는 모든 곳. 이름, 메일 제목, 파일 이름도요 |
| **맞지 않는 때** | 글을 저장할 때 미리 바꾸는 방식. 다른 곳에서 깨져요 |
| **대안과 맞바꿈** | 꾸밈을 아예 막으면 간단해져요. 글쓴이가 불편해해요 |

### 스스로 확인하기

**핵심 세 문장**

1. 같은 글이라도 넣는 자리에 따라 맞는 방법이 달라요.
2. CSP는 실수했을 때를 위한 것이고 `unsafe-inline`을 적으면 힘을 잃어요.
3. HttpOnly는 가져가는 것만 막고, 그 자리에서 쓰는 것은 못 막아요.

**직접 풀어 보기**: "HttpOnly면 안전하다"를 맞는 문장으로 고쳐 보세요. 다른 업무로는 [[AS_연습문제#^ex-19|연습문제 19]], 답은 [[AS_연습문제_해설#^sol-19|해설 19]].

**면접 질문**: "토큰을 localStorage와 HttpOnly 쿠키 가운데 어디에 저장하겠습니까?" 꼬리 질문까지 [[AS_면접_질문#^iv-19|면접 질문 19]]에 있어요.

**이 장의 실습**: 따로 준비한 카드는 없어요. `19-xss`의 `csp` 값을 바꿔 가며 어느 줄이 달라지는지 보세요. 통합 프로젝트는 화면 서버(`capstone/web/WebServer.java`)에 CSP를 넣었어요.

**다음 장으로**: 브라우저 쪽을 다 봤어요. 이제 요청이 서버에 도착한 다음, 스프링 시큐리티 안에서 무슨 일이 어떤 차례로 벌어지는지 따라가요.

### 출처

- [OWASP XSS 막기](https://cheatsheetseries.owasp.org/cheatsheets/Cross_Site_Scripting_Prevention_Cheat_Sheet.html), [OWASP CSP](https://cheatsheetseries.owasp.org/cheatsheets/Content_Security_Policy_Cheat_Sheet.html), [W3C CSP Level 3](https://www.w3.org/TR/CSP3/)
- [Spring Security 응답 머리글](https://docs.spring.io/spring-security/reference/servlet/exploits/headers.html)
- 실행한 것: `browser/19-xss`(서버는 `ch19.Board`). **증거의 수준**: 무해한 표식으로 본 Chromium 로컬 실험. 정리 도구(DOMPurify 등)는 돌려 보지 않았어요. 확인한 날 2026-12-25

---
