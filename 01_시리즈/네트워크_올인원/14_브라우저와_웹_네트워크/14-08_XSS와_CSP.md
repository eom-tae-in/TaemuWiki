---
id: "14-08"
title: "XSS와 CSP"
part: "14 브라우저와 웹 네트워크"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Chrome 161, nginx 1.29.8"
tags: [network]
aliases: [XSS, 크로스 사이트 스크립팅, Cross-Site Scripting, CSP, Content-Security-Policy, nonce, Trusted Types, setHTML, 출력 인코딩, SRI]
---

# 14-08. XSS와 CSP

**누가 댓글에 이상한 글을 남긴 뒤로, 그 글을 본 사람들의 계정에서 글이 저절로 올라가요. 왜 그럴까요?**

> **한 문장 답**: 댓글에 섞인 코드를 우리 화면이 **글자가 아니라 코드로** 읽었어요. 그 코드는 보는 사람의 로그인으로 무엇이든 해요.

![[네트워크_14-08_대표.svg]]

**기억할 세 줄**

1. 사용자가 쓴 것은 **글자로만** 화면에 넣어요. 저장할 때가 아니라 **보여 줄 때** 바꿔요.
2. CSP는 놓친 것을 막는 **두 번째 겹**이에요. 첫 겹을 대신하지 못해요.
3. XSS가 뚫리면 동일 출처 정책, CSRF 방어가 함께 무너져요. 코드가 **우리 출처**로 돌거든요.

## 0. 학습 정보

- **목표**
  - XSS가 생기는 자리를 코드에서 찾아요.
  - 출력 처리, CSP, HttpOnly가 각각 무엇을 막는지 나눠요.
  - CSP를 서비스를 깨지 않고 켜는 차례를 알아요.
- **선행 지식**: [[14-05_동일_출처_정책|14-05 동일 출처 정책]], [[14-04_쿠키와_브라우저_저장소|14-04 쿠키와 브라우저 저장소]]
- **난이도**: 보통
- **관련 장**: [[14-07_CSRF와_방어|14-07 CSRF와 방어]], [[15-04_토큰과_JWT|15-04 토큰과 JWT]], [[28-09_API_보안과_세션_보호|28-09 API 보안과 세션 보호]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| XSS의 원리와 유형 | 2 | 4 | 1 | 5 | 2 |
| 출력 처리 | 1 | 5 | 1 | 3 | 2 |
| CSP | 1 | 3 | 4 | 3 | 4 |

## 1. 한 문장 정의

- **XSS**(Cross-Site Scripting, 크로스 사이트 스크립팅)는 공격자의 코드가 **우리 화면 안에서** 돌게 만드는 공격이에요.
- **CSP**(Content Security Policy, 콘텐츠 보안 정책)는 이 화면에서 어떤 코드와 연결을 허락할지 서버가 헤더로 적는 규칙이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 방송 자막
> 시청자가 보낸 글을 자막으로 **보여 주면** 아무 일도 없어요. 그 글을 방송 진행 지시로 **읽으면** 시청자가 방송을 조종해요.

**비유와 다른 점**은 브라우저가 둘을 **구별할 방법이 없다**는 거예요. HTML은 글과 지시가 한 줄에 섞여 있어요. 우리가 "이건 글이에요"라고 표시해 줘야 해요.

## 3. 등장 배경

게시판에 HTML을 허락하던 시절부터 있던 공격이에요. 서버가 글을 문자열로 이어 붙여 화면을 만들었고, 한 곳만 놓쳐도 뚫렸어요.

지금의 화면 도구(React, Vue, Thymeleaf)는 **기본으로 글자로 바꿔 넣어요.** 그래서 남은 구멍은 대개 그 기본을 일부러 끈 자리예요. CSP는 "그래도 놓친다"를 전제로 2010년대에 더한 두 번째 겹이에요.

## 4. 핵심 개념

### 4.1 들어오는 길은 셋이에요

| 유형 | 나쁜 글이 있는 곳 | 당하는 사람 |
|---|---|---|
| **저장형**(stored) | 우리 DB의 댓글, 별명, 파일 이름 | 그 글을 본 모두 |
| **반사형**(reflected) | 링크 속 검색어. 서버가 화면에 되돌려 줘요 | 링크를 누른 사람 |
| **DOM형** | 링크의 `#` 뒤. 서버에는 안 오고 스크립트가 화면에 넣어요 | 링크를 누른 사람 |

DOM형은 **서버 기록에 안 남아요.** 서버 쪽 검사로도 못 잡아요.

### 4.2 보여 줄 때 바꿔요

| 넣는 자리 | 안전한 방법 |
|---|---|
| 태그 사이의 글 | `textContent`, Thymeleaf `th:text`, React의 `{값}` |
| 꾸민 글(HTML)을 허락해야 할 때 | 검증된 걸러 내기 도구, 새 브라우저의 `setHTML()` |
| 링크 `href` | `https:`로 시작하는지 검사. `javascript:`도 주소라서요 |
| `<script>` 안, `onclick` 안 | 넣지 않아요. JSON으로 따로 받아요 |

**기본을 끄는 이름**을 코드에서 찾아 봐요. `innerHTML`, `th:utext`, `dangerouslySetInnerHTML`, `v-html`이에요.

**저장할 때 바꾸면 안 되는 까닭**이 있어요. 같은 글이 화면, 앱, 메일, CSV로 나가는데 자리마다 바꾸는 방법이 달라요. DB에 `&lt;b&gt;`로 저장하면 앱에는 그 글자가 그대로 보여요.

## 5. 내부 구조

### 5.1 CSP의 난수: 우리 코드에만 표를 붙여요

![[네트워크_14-08_난수.svg]]

**nonce**(한 번 쓰는 난수)는 답마다 새로 만들어요. 고정된 값이면 공격자가 보고 베껴요. 그래서 **HTML을 캐시하면 안 맞아요.** 파일이 바뀌지 않는 정적 화면은 난수 대신 스크립트의 해시를 적어요.

허락할 도메인을 늘어놓는 옛 방식(`script-src 'self' https://cdn…`)은 권하지 않아요. 허락한 CDN에 올라온 다른 코드로 돌아갈 수 있어요. `'unsafe-inline'`을 적으면 댓글의 코드도 허락하는 것이라 CSP를 안 켠 것과 비슷해요.

### 5.2 겹마다 막는 것이 달라요

![[네트워크_14-08_방어마다.svg]]

- **HttpOnly**는 쿠키를 훔쳐 가는 것만 막아요. 코드는 여전히 로그인한 채로 요청을 보내요.
- **connect-src**는 `fetch`가 갈 곳을 좁혀요. 주소창을 옮겨 내보내는 것까지는 못 막아요.
- **nonce**는 코드가 도는 것을 막아서 뒤의 일이 모두 안 일어나요.

> [!note]- 더 깊이: 넣는 자리에서 막는 Trusted Types
> `require-trusted-types-for 'script'`를 적으면 `innerHTML`에 **그냥 문자열을 못 넣어요.** 걸러 내는 함수를 거친 값만 들어가요. DOM형을 뿌리에서 막는 방법이에요.
> 크롬 83, 사파리 26, 파이어폭스 148부터 돼요. 옛 코드가 많으면 먼저 알림만 받는 방식으로 켜요.

## 6. 내부 동작 원리

### 6.1 깨지지 않게 켜는 차례

CSP를 한 번에 켜면 광고, 분석, 채팅 스크립트가 함께 멈춰요. 막지 않고 **알리기만** 하는 헤더부터 써요.

1. `Content-Security-Policy-Report-Only`로 켜요. 걸린 것이 `/report`로 와요.
2. 온 알림을 보고 우리 스크립트에 난수를 붙이고, `onclick="…"`을 코드로 옮겨요.
3. 알림이 조용해지면 `Content-Security-Policy`로 바꿔요. 알림은 계속 받아요.

알림에는 **사용자의 확장 프로그램이 넣은 코드**도 섞여 와요. 우리 코드의 문제인지 `source-file`로 갈라요.

### 6.2 남의 스크립트를 쓸 때

`<script src="https://cdn…">`은 그 회사에 **우리 화면의 열쇠를 주는 것**이에요. 그 파일이 바뀌면 XSS와 똑같아요. 바뀌지 않는 파일이면 해시를 함께 적어요. 다르면 브라우저가 실행하지 않아요. **SRI**(Subresource Integrity)라고 해요.

```html
<script src="https://cdn.example.net/chart-4.1.js"
  integrity="sha384-…" crossorigin="anonymous"></script>
```

## 7. 시각화

![[네트워크_14-08_합친_그림.svg]]

## 8. 실제 데이터 예시

댓글 둘(`<b>좋은</b> 글이에요`와 나쁜 댓글)을 여섯 가지 방법으로 보여 줬어요.

| 방법 | 화면에 보이는 것 | 댓글의 코드 |
|---|---|---|
| `innerHTML` | **좋은** 글이에요 | **돎** |
| `textContent` | `<b>좋은</b> 글이에요`와 태그까지 글자로 | 안 돎 |
| `setHTML()` | **좋은** 글이에요 | 안 돎 |
| `innerHTML` + nonce CSP | **좋은** 글이에요 | 안 돎 |
| `innerHTML` + 알리기만 하는 CSP | **좋은** 글이에요 | **돎**, 알림이 옴 |
| `innerHTML` + Trusted Types | 아무것도 안 보임 | 안 돎, 오류가 남 |

막힌 코드는 콘솔에 이렇게 남아요.

```text
Executing inline event handler violates the following
Content Security Policy directive 'script-src 'nonce-b6e73240…''.
```

## 9. 실제 코드 및 설정 예시

**코드: 화면에 글을 넣어요.** 꾸민 글이 필요 없으면 `textContent`예요.

```javascript
li.textContent = comment;               // 언제나 글자
li.setHTML(comment);                    // 위험한 태그와 속성을 걸러 냄
```

`setHTML()`은 크롬 146, 파이어폭스 148부터이고 사파리는 아직 없어요. 사파리까지 지원하려면 걸러 내기 라이브러리(DOMPurify)를 써요.

**설정: nginx에서 난수를 붙여요.** HTML의 `<script nonce="{{rand}}">` 자리에 답마다 새 값이 들어가요. 앱이 화면을 만든다면 앱에서 만들어요.

```nginx
location / {
  set $csp "script-src 'nonce-$request_id'; object-src 'none'";
  add_header Content-Security-Policy
             "$csp; base-uri 'none'; report-uri /report";
  sub_filter '{{rand}}' $request_id;
}
```

- `object-src 'none'`은 플러그인을, `base-uri 'none'`은 상대 주소의 기준을 바꿔치기하는 것을 막아요.
- `report-uri`는 옛 이름이에요. 새 이름 `report-to`는 받을 곳을 `Reporting-Endpoints` 헤더에 따로 적어요. 지금은 둘 다 적어요.

**코드: 올라온 파일이나 API의 답이 화면으로 열리지 않게 해요.** JSON은 `application/json`으로 주고 이 헤더를 붙여요. 스프링 시큐리티는 기본으로 붙여요.

```http
X-Content-Type-Options: nosniff
```

## 10. 장점과 단점

| 방어 | 장점 | 단점 |
|---|---|---|
| 글자로 넣기 | 뿌리에서 막아요 | 한 곳만 놓쳐도 뚫려요 |
| nonce CSP | 놓친 곳도 막고 알려 줘요 | HTML을 캐시하기 어렵고, 남의 스크립트와 부딪혀요 |
| Trusted Types | 위험한 대입을 코드에서 찾아내요 | 라이브러리까지 고쳐야 할 수 있어요 |

## 11. 관련 기술과 비교

| 기준 | XSS | SQL 인젝션 |
|---|---|---|
| 글이 코드로 읽히는 곳 | 브라우저의 HTML | DB의 SQL |
| 피해를 보는 곳 | 보는 사람의 계정 | 서버의 데이터 |
| 뿌리의 해결 | 글자로 넣기(`textContent`) | 값으로 넣기(`PreparedStatement`) |

둘의 원인이 같아요. **데이터를 코드 자리에 이어 붙인 것**이에요.

## 12. 실제 서비스 적용 사례

- **관리자 화면**: 사용자가 쓴 별명이나 문의 글을 관리자가 봐요. 일반 화면보다 권한이 커서 CSP를 여기부터 켜요.
- **서비스가 보내는 메일**: 주문자 이름을 메일 HTML에 넣을 때도 글자로 바꿔요.
- **올린 SVG**: SVG 안에도 스크립트를 넣을 수 있어요. 다른 사이트의 도메인에서 주거나 PNG로 바꿔요([[14-05_동일_출처_정책|14-05 동일 출처 정책]]).

## 13. 장애 상황과 해결 방법

### 13.1 CSP를 켰더니 결제 버튼이 안 눌려요

**상황**: 배포한 뒤 버튼이 반응이 없어요. 서버 기록에는 오류가 없어요.

**원인**: `<button onclick="pay()">`처럼 태그에 적은 코드는 난수를 붙일 수 없어 막혀요.

**확인**: 콘솔에 `Executing inline event handler violates …`가 있어요.

**임시 해결**: 헤더 이름을 `Content-Security-Policy-Report-Only`로 바꿔 막기를 멈춰요. **근본 해결**: `addEventListener`로 옮겨요. **재발 방지**: 새 화면은 늘 CSP를 켠 채로 테스트해요.

### 13.2 어떤 날부터 화면 전체의 스크립트가 막혀요

**상황**: CSP를 켠 지 한참 됐는데 갑자기 모두 막혀요. 새로 고쳐도 같아요.

**원인**: CDN이 HTML을 캐시했어요. 본문의 난수는 어제 것이고 헤더의 난수는 오늘 것이라 안 맞아요.

**확인**: `curl -i`로 헤더의 `nonce-`와 본문의 `nonce=`가 같은지 봐요.

**임시 해결**: CDN에서 HTML을 지워요. **근본 해결**: HTML에는 `Cache-Control: no-store`를 적거나, 정적 화면이면 해시로 바꿔요. **재발 방지**: 배포 뒤에 두 값이 같은지 자동으로 봐요.

### 13.3 알림이 하루에 수십만 건 와요

**상황**: `/report`가 로그 저장소를 채웠어요.

**원인**: 확장 프로그램이 넣은 코드와, 한 화면에서 되풀이되는 같은 알림이에요.

**확인**: 알림의 `blocked-uri`와 `source-file`을 세어 봐요. `chrome-extension`이면 우리 것이 아니에요.

**임시 해결**: 100건 가운데 하나만 저장해요. **근본 해결**: 확장 프로그램의 것을 버리고, 같은 규칙과 주소는 묶어서 세요. **재발 방지**: 알림의 종류가 **새로 생길 때**만 사람에게 알려요.

## 14. 자주 하는 오해

- **"`<script>`라는 글자만 지우면 된다."** `<img onerror=…>`처럼 다른 길이 수십 가지예요. 지우지 말고 글자로 바꿔요.
- **"React를 쓰니 안전하다."** 기본은 안전해요. `dangerouslySetInnerHTML`과 `href`에 넣은 사용자 주소는 따로 봐요.
- **"CSP를 켰으니 출력 처리는 안 해도 된다."** 코드는 막아도 가짜 로그인 칸을 그려 넣는 것은 못 막아요.
- **"HttpOnly면 끝이다."** 쿠키를 못 훔칠 뿐, 그 화면에서 비밀번호 변경 요청을 보낼 수 있어요.

## 15. 실습

**환경**: Docker. 댓글도 화면도 모두 내 컴퓨터 안의 연습용이에요. 나쁜 댓글은 화면의 제목만 바꿔요. 허락받지 않은 서비스에 넣어 보지 않아요.

**준비: 상자를 켜요.**

```bash
docker image inspect netlab-browser:1 > /dev/null 2>&1 \
  || docker build -t netlab-browser:1 _examples/14-01/browser
cd _examples/14-01 && . ./lib.sh && lab 14-08
```

**넣는 방법: html만 댓글의 코드가 돌아요.**

```bash
for way in html text clean; do echo "== $way"; see try.mjs /plain $way; done
```

**CSP: 같은 innerHTML인데 코드가 막혀요.** 콘솔에 막힌 까닭이 나와요.

```bash
see try.mjs /strict html
```

**난수: 헤더와 본문의 값이 같고, 부를 때마다 바뀌어요.**

```bash
$DC exec -T web curl -sk -i https://www.example.com/strict | grep nonce
```

**알리기만 하기: 코드는 돌지만 서버에 `/report`가 와요.**

```bash
see try.mjs /watch html; log | grep report | tail -1
```

**Trusted Types: 문자열을 넣는 것부터 오류예요.**

```bash
see try.mjs /trusted html
```

**뚫린 뒤에 할 수 있는 일: HttpOnly 쿠키는 못 읽어도 요청은 보내요.** `connect-src`를 적은 쪽은 밖으로 보내는 것만 막혀요.

```bash
see can.mjs
```

**정리**: `$DC down && rm -r certs`

## 16. 핵심 요약

- XSS는 사용자의 글이 우리 화면에서 코드로 읽힌 거예요. 보여 줄 때 글자로 바꿔 막아요.
- CSP의 난수는 우리가 표를 붙인 코드만 돌게 해요. 놓친 것을 막고 알려 줘요.
- HttpOnly는 쿠키만 지켜요. 뚫린 화면은 로그인한 채로 요청을 보내요.

- 실무에서 특히: `innerHTML`, `th:utext`, `dangerouslySetInnerHTML`을 코드에서 찾아 하나씩 까닭을 적어요.
- 면접에서 특히: CSRF와 견줘 "코드가 우리 화면 안에서 돈다"로 시작해요.
- 장애 분석에서 특히: 서버가 멀쩡한데 버튼이 안 되면 콘솔의 CSP 글을 봐요.

## 17. 이해도 검증

1. **(객관식)** 링크의 `#` 뒤에 있는 글을 스크립트가 화면에 넣어 생기는 것은?
   ① 저장형 ② 반사형 ③ DOM형 ④ CSRF
2. **(단답형)** 막지 않고 알리기만 하는 CSP 헤더의 이름은?
3. **(단답형)** 다른 회사의 스크립트가 바뀌면 실행하지 않게 하는 속성은?
4. **(계산)** 난수가 16바이트예요. Base64로 적으면 채움(`=`)을 빼고 몇 글자인가요? 16진수로는요?
5. **(계산)** 화면이 하루에 200만 번 열리고, 한 번에 알림이 0.5개 와요. 하나가 800바이트면 하루에 몇 MB인가요? 100개 가운데 하나만 저장하면요?
6. **(서술형)** 저장할 때 바꾸지 않고 보여 줄 때 바꾸는 까닭은?
7. **(동작 원리)** XSS가 되면 왜 CSRF 토큰도 소용없나요?
8. **(장애 분석)** CSP를 켠 화면이 CDN을 거칠 때만 모두 막혀요. 무엇을 의심하겠어요?
9. **(설계)** 글을 굵게, 링크로 꾸밀 수 있는 게시판을 만들어요. XSS를 어떻게 막겠어요?

> [!success]- 정답과 해설
> 1. **`#` 뒤의 글**: DOM형이에요. `#` 뒤는 서버로 안 가요.
> 2. **알리기만 하는 헤더**: `Content-Security-Policy-Report-Only`예요.
> 3. **바뀌면 실행하지 않기**: `integrity`예요(SRI).
> 4. **난수의 길이**: Base64는 6비트에 한 글자라 128 ÷ 6 = 21.3, 올려서 22글자예요. 16진수는 4비트에 한 글자라 32글자예요.
> 5. **알림의 크기**: 200만 × 0.5 × 800바이트 = 8억 바이트, 약 800MB예요. 100분의 1만 저장하면 8MB예요.
> 6. **보여 줄 때 바꾸기**: 화면, 앱, 메일, CSV마다 바꾸는 방법이 달라요. 원래 글을 남겨야 자리마다 맞게 바꿀 수 있어요.
> 7. **CSRF 토큰과 XSS**: 나쁜 코드가 우리 출처에서 돌아서, 화면의 토큰을 읽고 `same-origin`으로 요청해요.
> 8. **CDN을 거칠 때만 막힘**: HTML이 캐시되어 본문의 난수와 헤더의 난수가 달라졌어요.
> 9. **꾸미는 게시판**: 허락할 태그와 속성만 정하고 검증된 도구로 걸러 내요. 링크는 `https:`만 받아요. 그 위에 nonce CSP를 켜고 로그인 쿠키는 HttpOnly로 둬요.

## 18. 예상 기술 면접 질문

**Q1. XSS가 무엇이고 어떻게 막나요?**

- 답변: 사용자가 넣은 글이 우리 화면에서 코드로 실행되는 거예요. 보여 줄 때 자리에 맞게 글자로 바꾸고, CSP를 두 번째 겹으로 두고, 쿠키는 HttpOnly로 둬요.
- 꼬리 질문: 유형은요? (저장형, 반사형, DOM형이에요. DOM형은 서버에 흔적이 없어요.)

**Q2. 입력을 검사하면 되지 않나요?**

- 답변: 도움은 되지만 충분하지 않아요. `<`가 든 정상적인 글도 있고, 나가는 자리마다 위험한 글자가 달라요. 출력에서 막아야 해요.
- 꼬리 질문: HTML을 허락해야 하면요? (허락할 태그만 남기는 도구로 걸러 내요.)

**Q3. CSP의 nonce는 어떻게 동작하나요?**

- 답변: 답마다 난수를 헤더와 우리 스크립트에 함께 넣어요. 난수가 없는 코드는 브라우저가 실행하지 않아요.
- 꼬리 질문: HTML을 캐시하면요? (난수가 안 맞아요. 정적 화면이면 해시를 써요.)

**Q4. HttpOnly 쿠키면 XSS 피해가 없나요?**

- 답변: 쿠키 값은 못 훔쳐도, 그 화면에서 로그인한 채로 요청을 보낼 수 있어요.
- 꼬리 질문: 그럼 의미가 있나요? (있어요. 다른 컴퓨터에서 오래 쓰는 피해를 막아요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 여섯 가지 방법의 결과, 난수, 알림, `connect-src`는 크롬 161로 직접 봤어요. SRI, Thymeleaf와 React의 동작, 다른 브라우저의 지원은 문서로만 봤어요.

- [MDN: Cross-site scripting (XSS)](https://developer.mozilla.org/en-US/docs/Web/Security/Attacks/XSS): 유형과 방어
- [OWASP: XSS Prevention Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Cross_Site_Scripting_Prevention_Cheat_Sheet.html): 자리마다의 출력 처리
- [MDN: Content Security Policy](https://developer.mozilla.org/en-US/docs/Web/HTTP/Guides/CSP): nonce, 해시, 알리기만 하기
- [W3C: Content Security Policy Level 3](https://www.w3.org/TR/CSP3/): 규칙의 정의
- [MDN: Element.setHTML()](https://developer.mozilla.org/en-US/docs/Web/API/Element/setHTML): 걸러서 넣기와 지원하는 브라우저
- [Tutorial: Using Thymeleaf](https://www.thymeleaf.org/doc/tutorials/3.1/usingthymeleaf.html): `th:text`와 `th:utext`
