---
id: "14-09"
title: "HSTS와 Mixed Content"
part: "14 브라우저와 웹 네트워크"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Chrome 161, nginx 1.29.8"
tags: [network]
aliases: [HSTS, Strict-Transport-Security, 혼합 콘텐츠, Mixed Content, preload, includeSubDomains, upgrade-insecure-requests, SSL stripping]
---

# 14-09. HSTS와 Mixed Content

**http를 https로 넘기는 설정을 다 해 뒀어요. 그런데 왜 보안 점검에서 "HSTS가 없다"고 할까요?**

> **한 문장 답**: 넘기기 전의 **첫 요청 하나**는 여전히 평문이라서요. HSTS는 브라우저가 그 요청을 아예 안 보내게 해요.

![[네트워크_14-09_대표.svg]]

**기억할 세 줄**

1. HSTS는 "이 이름은 https로만 오세요"를 브라우저가 **기억하게** 하는 헤더예요.
2. 한번 기억하면 **서버에서 바로 되돌릴 수 없어요.** 기간을 짧게 시작해요.
3. https 화면 안의 http는 그림만 https로 올려 주고, 스크립트와 `fetch`는 **막아요.**

## 0. 학습 정보

- **목표**
  - 301만으로 부족한 까닭을 말해요.
  - HSTS를 사고 없이 켜는 차례를 알아요.
  - 섞인 콘텐츠 오류를 보고 고칠 자리를 찾아요.
- **선행 지식**: [[13-13_HTTPS_적용|13-13 HTTPS 적용]], [[12-08_리다이렉트와_포워드|12-08 리다이렉트와 포워드]]
- **난이도**: 보통
- **관련 장**: [[13-09_인증서의_만료와_갱신과_폐기|13-09 인증서의 만료와 갱신과 폐기]], [[14-04_쿠키와_브라우저_저장소|14-04 쿠키와 브라우저 저장소]], [[14-08_XSS와_CSP|14-08 XSS와 CSP]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| HSTS | 1 | 3 | 5 | 3 | 4 |
| Mixed Content | 1 | 4 | 3 | 3 | 4 |
| preload 목록 | 1 | 1 | 3 | 1 | 3 |

## 1. 한 문장 정의

- **HSTS**(HTTP Strict Transport Security)는 정한 기간 동안 이 이름을 **https로만** 열라고 브라우저에 알리는 응답 헤더예요.
- **혼합 콘텐츠**(Mixed Content)는 https로 연 화면 안에 http 주소로 적힌 그림, 스크립트, 요청이 섞인 것이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 이사한 가게
> 옛 가게 앞의 "옆 건물로 이사했어요"라는 안내문이 301이에요. 갈 때마다 옛 가게에 먼저 들러요. HSTS는 손님이 **새 주소를 외운 것**이에요. 옛 가게에 안 들러요.

**비유와 다른 점**은 외운 뒤에는 **옛 가게로 못 간다**는 거예요. 새 가게가 문을 닫아도 브라우저는 http로 안 가요.

## 3. 등장 배경

사람들은 주소창에 `example.com`만 쳤고, 브라우저는 http부터 열었어요. 같은 와이파이의 공격자가 그 첫 평문을 가로채면, 사용자에게는 http 화면을 계속 보여 주고 자기만 서버와 https로 말할 수 있었어요. 이 공격을 **SSL 벗겨 내기**(SSL stripping)라고 해요.

RFC 6797(2012)이 HSTS로 그 틈을 막았어요. 지금은 브라우저도 바뀌었어요. 크롬과 사파리는 http 주소도 https로 **먼저** 열어 봐요. 크롬 154부터는 https가 안 되면 http로 가기 전에 사용자에게 물어요. 그래도 HSTS가 필요한 까닭은 바로 다음에 있어요.

## 4. 핵심 개념

### 4.1 기억하면 두 가지가 달라져요

- **평문이 안 나가요.** `http://`로 된 링크를 눌러도 브라우저 안에서 `https://`로 바꿔요. 개발자 도구에는 307로 보이는데 서버가 준 것이 아니에요.
- **인증서 오류를 무시하고 갈 수 없어요.**

![[네트워크_14-09_인증서_오류.svg]]

브라우저가 https를 먼저 열어 보는 것만으로는 이 보호가 없어요. 가짜 서버를 만난 사용자가 "계속하기"를 누르면 끝이에요.

### 4.2 섞인 http는 올리거나 막아요

![[네트워크_14-09_섞인_것.svg]]

- **그림, 소리, 영상**은 https로 바꿔서 요청해요. 그 주소가 https를 안 받으면 안 보여요.
- **나머지는 막아요.** 스크립트가 길에서 바뀌면 화면 전체를 빼앗기니까요.
- `Content-Security-Policy: upgrade-insecure-requests`를 적으면 막을 것도 https로 올려요. 옛 글에 `http://`가 수만 개 박혀 있을 때 써요.

**깨지는 때**는 상대 서버가 https를 아예 안 받을 때예요. 올려도 실패해요.

## 5. 내부 구조

```http
Strict-Transport-Security: max-age=31536000; includeSubDomains
```

| 적는 것 | 뜻 | 주의 |
|---|---|---|
| `max-age` | 기억할 초. 답을 받을 때마다 **다시 처음부터** 세요 | 0이면 잊어요 |
| `includeSubDomains` | 아래 이름 모두 | 사내의 `http://wiki.example.com`까지 막혀요 |
| `preload` | 브라우저에 미리 넣는 목록에 동의 | 되돌리는 데 몇 달 |

- **https 답에 붙은 것만** 들어요. http 답의 헤더는 버려요. 공격자가 http 답에 아무거나 적을 수 있어서예요.
- **이름마다** 기억하고 포트는 안 가려요. IP 주소로 연 곳에는 안 통해요.
- **브라우저마다** 기억해요. curl은 `--hsts` 파일을 줄 때만 기억해요.

## 6. 내부 동작 원리

### 6.1 첫 방문의 틈과 preload

한 번도 안 온 브라우저는 기억이 없어요. 그 틈을 막으려고 크롬이 만든 **preload 목록**은 브라우저 안에 이름을 미리 넣어 둬요.

**지금은 권하지 않아요.** 목록을 받는 hstspreload.org가 스스로 그렇게 적고 있어요(2026년 12월 확인). 브라우저가 http 주소도 https로 먼저 열어서 얻는 것이 작아졌고, 빼는 데는 몇 달이 걸려요. **HSTS 헤더 자체는 여전히 권해요.**

### 6.2 기간은 조금씩 늘려요

![[네트워크_14-09_늘리기.svg]]

`max-age`는 **약속**이에요. 한 해를 적은 뒤 https에 문제가 생기면, 헤더를 지워도 이미 외운 브라우저는 한 해 동안 http로 안 와요.

`max-age=0`을 보내면 잊지만, 그 답도 **https로** 줘야 해요. https가 죽어 있으면 보낼 방법이 없어요. 그래서 단계마다 그 기간만큼 기다리며 살펴봐요.

## 7. 시각화

![[네트워크_14-09_합친_그림.svg]]

## 8. 실제 데이터 예시

크롬에서 "https 먼저 열기"를 끄고 HSTS만 남겨서 본 결과예요.

| 한 일 | 나간 요청 |
|---|---|
| 처음 `http://www.example.com/` | http 301, https 200 |
| **http 답**으로 HSTS를 받은 뒤 다시 | http 301, https 200. 무시했어요 |
| **https 답**으로 받은 뒤 `http://example.com/` | 안에서 307, https 200 |
| 서브도메인 `http://www.example.com/` | 안에서 307, https 200 |
| `max-age=0`을 받은 뒤 다시 | http 301, https 200 |

섞인 콘텐츠는 콘솔에 이렇게 남아요.

```text
requested an insecure script 'http://img.example.com/lib.js'.
This request has been blocked; the content must be served over HTTPS.
```

## 9. 실제 코드 및 설정 예시

**설정: nginx에서 HSTS를 켜요.** https를 받는 `server`에 적어요. 처음에는 `300`으로 시작해요. `always`가 있어야 404에도 붙어요.

```nginx
add_header Strict-Transport-Security "max-age=300" always;
```

nginx는 안쪽 `location`에 `add_header`가 하나라도 있으면 바깥의 것을 **물려받지 않아요.** 그런 `location`에는 다시 적어요.

**설정: 스프링 시큐리티는 이미 붙여요.** https로 온 요청에 한 해와 `includeSubDomains`가 기본이에요. 처음 켜는 서비스라면 줄여요.

```java
http.headers(h -> h.httpStrictTransportSecurity(s -> s
    .maxAgeInSeconds(300).includeSubDomains(false)));
```

앞에 로드밸런서가 있으면 앱은 http로 받아서 이 헤더를 안 붙일 수 있어요. 한곳에서만 붙여요([[13-11_TLS_종료_위치|13-11 TLS 종료 위치]]).

**명령: 헤더를 확인해요.** 주소를 바꿔요.

```bash
curl -sI https://www.example.com/ | grep -i strict-transport
```

**코드: 데이터에 남은 http 주소를 찾아요.** 표와 열 이름을 바꿔요.

```sql
SELECT id FROM post WHERE body LIKE '%src="http://%';
```

## 10. 장점과 단점

| 장점 | 단점 |
|---|---|
| 첫 방문 뒤로 평문이 안 나가요 | 첫 방문은 못 막아요 |
| 왕복 하나(301)가 줄어요 | https가 죽으면 http로 돌아갈 길이 없어요 |
| 인증서 오류를 무시하지 못해요 | 하위 이름 하나라도 http면 같이 막혀요 |

## 11. 관련 기술과 비교

| 방법 | 첫 요청 | 인증서 오류 무시 | 되돌리기 |
|---|---|---|---|
| 301로 넘기기 | 평문이 나가요 | 할 수 있어요 | 설정만 지우면 돼요 |
| 브라우저의 https 먼저 열기 | https로 가요 | 할 수 있어요 | 브라우저가 정해요 |
| HSTS | https로 가요(기억한 뒤) | **못 해요** | `max-age`만큼 남아요 |
| HTTPS 레코드([[11-05_DNS_레코드\|11-05 DNS 레코드]]) | https로 가요 | 할 수 있어요 | DNS의 TTL만큼 |

301은 없애지 않아요. 기억이 없는 브라우저와 다른 프로그램에 필요해요.

## 12. 실제 서비스 적용 사례

- **로그인과 결제가 있는 서비스**: 301과 HSTS를 함께 켜고, 쿠키에는 `Secure`를 적어요. 평문으로 나간 첫 요청에 로그인 쿠키가 실리는 것을 두 겹으로 막아요.
- **개발용 이름**: `.dev`로 끝나는 이름은 통째로 preload 목록에 있어요. `http://`로는 열 수 없어서 로컬에서는 `localhost`나 `.test`를 써요.
- **오래된 게시판**: 옛 글의 `http://` 그림은 브라우저가 올려 주지만, 상대가 https를 안 받으면 깨져요. 그림을 우리 서버로 옮겨요.

## 13. 장애 상황과 해결 방법

### 13.1 HSTS를 켠 날 사내 도구가 다 안 열려요

**상황**: `www`에 HSTS를 켰는데 `http://wiki.example.com`이 안 열려요. 서버는 그대로예요.

**원인**: `example.com`이 `includeSubDomains`를 줬어요. 브라우저가 `wiki`도 https로만 열어요.

**확인**: `chrome://net-internals/#hsts`에서 이름을 조회해요. 시크릿 창에서는 열려요.

**임시 해결**: `https://example.com`에서 `max-age=0; includeSubDomains`를 보내고, 급한 사람은 같은 화면에서 이름을 지워요. **근본 해결**: 하위 이름을 모두 https로 옮긴 뒤 다시 켜요. **재발 방지**: 켜기 전에 DNS의 이름을 모두 뽑아 https로 열리는지 확인해요.

### 13.2 인증서가 만료됐는데 사용자가 넘어갈 수도 없어요

**상황**: 인증서가 새벽에 끝났어요. 사용자에게 "계속하기"도 안 보여요.

**원인**: HSTS가 있으면 인증서 오류를 무시할 수 없어요. 뜻한 대로 동작한 거예요.

**확인**: `openssl s_client`로 만료 날짜를 봐요([[13-09_인증서의_만료와_갱신과_폐기|13-09 인증서의 만료와 갱신과 폐기]]).

**임시 해결**: 새 인증서를 받아 바로 바꿔요. HSTS를 끄는 것은 도움이 안 돼요. **근본 해결**: 갱신을 자동으로 해요. **재발 방지**: 바깥에서 만료 날짜를 재서 14일 전에 알려요.

### 13.3 운영에서만 지도와 결제 창이 안 떠요

**상황**: 개발(http)에서는 되는데 운영(https)에서만 안 돼요.

**원인**: `<script src="http://…">`가 박혀 있어요. https 화면에서는 막혀요.

**확인**: 콘솔에서 `Mixed Content`를 찾아요. 막힌 주소가 적혀 있어요.

**임시 해결**: `upgrade-insecure-requests`를 켜요. **근본 해결**: 주소를 `https://`로 고쳐요. **재발 방지**: 개발도 https로 하고, 코드에서 `http://`를 찾는 검사를 둬요.

## 14. 자주 하는 오해

- **"301이 있으니 HSTS는 필요 없다."** 301을 받으려면 평문 요청이 한 번 나가야 해요. 인증서 오류를 무시하는 것도 못 막아요.
- **"브라우저가 다 https로 여니 HSTS는 끝났다."** 가짜 인증서에서 "계속하기"를 없애는 것은 HSTS뿐이에요.
- **"HSTS를 끄려면 헤더를 지우면 된다."** 외운 브라우저는 그대로예요. `max-age=0`을 https로 보내요.
- **"preload까지 해야 완성이다."** 지금은 목록을 운영하는 쪽도 권하지 않아요.

## 15. 실습

**환경**: Docker. [[14-01_브라우저의_구조와_연결_관리|14-01 브라우저의 구조와 연결 관리]]의 브라우저 상자를 써요.

**준비: 상자를 켜요.**

```bash
docker image inspect netlab-browser:1 > /dev/null 2>&1 \
  || docker build -t netlab-browser:1 _examples/14-01/browser
cd _examples/14-01 && . ./lib.sh && lab 14-09
```

**HSTS: https로 받은 뒤부터 http 301이 사라져요.** http로 받은 것은 무시하고, `max-age=0` 뒤에는 되돌아와요.

```bash
see hsts.mjs
```

**서버의 기록: 307은 서버에 안 보여요.** 80번 포트에는 기억하기 전과 잊은 뒤에 연 것만 남아요.

```bash
log | grep ':80/'
```

**인증서 오류: 기억한 뒤에는 "계속하기"가 없어요.**

```bash
see wrong.mjs
```

**섞인 콘텐츠: 그림만 되고 셋은 막혀요.**

```bash
see mixed.mjs /mixed
```

**upgrade-insecure-requests: 넷 다 돼요.** 서버 기록에는 모두 443번으로 와요.

```bash
see mixed.mjs /upgraded; log | tail -5
```

**정리**: `$DC down && rm -r certs`

## 16. 핵심 요약

- HSTS는 브라우저가 기억하는 약속이에요. 평문 첫 요청과 "인증서 오류 무시"를 없애요.
- https 답에 붙은 것만 듣고, `max-age`가 끝나거나 0을 받을 때까지 남아요.
- 짧게 시작해서 늘려요. `includeSubDomains`는 모든 하위 이름을 확인한 뒤에 켜요.
- https 화면 안의 http는 그림류만 올려 주고 나머지는 막아요.

- 실무에서 특히: 스프링 시큐리티의 기본이 한 해예요. 처음 https를 켤 때 확인해요.
- 면접에서 특히: 301과의 차이를 "첫 평문 요청"과 "계속하기"로 말해요.
- 장애 분석에서 특히: 어떤 브라우저에서만 http가 안 열리면 HSTS의 기억을 의심해요.

## 17. 이해도 검증

1. **(객관식)** https 화면에서 https로 올려 주는 것은?
   ① `http://…/a.js` ② `http://…/a.png` ③ `fetch('http://…')` ④ `<iframe src="http://…">`
2. **(단답형)** 브라우저가 HSTS를 잊게 하는 값은?
3. **(단답형)** 막힐 http 주소까지 https로 올리는 CSP의 이름은?
4. **(계산)** `max-age=2592000`은 며칠인가요? 사용자가 20일마다 들어오면 기억이 끊기나요?
5. **(계산)** 왕복 80ms인 사용자가 `http://` 링크로 들어와요. TLS 1.3이고 연결이 새로 필요해요. HSTS가 있으면 301을 거치는 것보다 얼마나 빨라지나요? 이름은 같고 DNS는 이미 알아요.
6. **(서술형)** http 답에 붙은 HSTS를 왜 무시할까요?
7. **(동작 원리)** 개발자 도구의 307은 누가 준 것인가요?
8. **(장애 분석)** 새 직원의 노트북에서만 `http://old.example.com`이 열리고 나머지는 안 열려요. 무엇을 의심하겠어요?
9. **(설계)** 하위 이름이 40개인 회사가 HSTS를 켜려고 해요. 어떤 차례로 하겠어요?

> [!success]- 정답과 해설
> 1. **올려 주는 것**: 그림(`a.png`)이에요. 나머지는 막혀요.
> 2. **잊게 하는 값**: `max-age=0`이에요. https로 보내야 해요.
> 3. **모두 올리는 CSP**: `upgrade-insecure-requests`예요.
> 4. **30일의 기억**: 2,592,000 ÷ 86,400 = 30일이에요. 들어올 때마다 다시 30일을 세니 20일마다 오면 안 끊겨요.
> 5. **301을 없앤 시간**: 80번 포트에 TCP를 맺는 왕복 80ms와 301을 받는 왕복 80ms, 모두 160ms가 줄어요. https 쪽의 시간은 같아요.
> 6. **http 답의 HSTS**: 길에서 누가 끼워 넣었을 수 있어요. https가 없는 서비스에 HSTS를 심으면 사용자가 못 들어오게 돼요.
> 7. **307을 준 쪽**: 브라우저 자신이에요. 서버에는 http 요청이 안 왔어요.
> 8. **새 노트북에서만 열림**: 다른 노트북은 `example.com`의 `includeSubDomains`를 외웠고, 새 노트북은 아직이에요. 그 노트북도 곧 안 열려요.
> 9. **40개를 켜는 차례**: 이름을 모두 뽑아 https로 열리는지 보고, 안 되는 것부터 고쳐요. 이름마다 `max-age=300`으로 켜고 5분, 한 주, 한 달로 늘려요. 다 되면 `includeSubDomains`를 다시 짧은 기간부터 켜요.

## 18. 예상 기술 면접 질문

**Q1. HSTS가 무엇이고 왜 필요한가요?**

- 답변: 정한 기간 동안 https로만 열라고 브라우저에 기억시키는 헤더예요. 301 전의 평문 요청을 없애고, 인증서 오류를 무시하지 못하게 해요.
- 꼬리 질문: 첫 방문은요? (못 막아요. preload 목록이 있었지만 지금은 권하지 않고, 브라우저가 https를 먼저 열어 봐요.)

**Q2. HSTS를 켤 때 조심할 점은요?**

- 답변: 되돌리기 어려워요. 기간을 짧게 시작하고, `includeSubDomains`는 하위 이름이 다 https인지 확인한 뒤에 켜요.
- 꼬리 질문: 이미 한 해로 켰는데 문제가 생기면요? (https를 고치는 것이 유일한 길이에요. 살아 있다면 `max-age=0`을 보내요.)

**Q3. Mixed Content가 무엇인가요?**

- 답변: https 화면에 http 자원이 섞인 거예요. 그림류는 https로 올려 주고, 스크립트와 `fetch`는 막아요.
- 꼬리 질문: 왜 스크립트는 막나요? (길에서 바뀌면 화면 전체를 조종당해요.)

**Q4. http에서 https로 옮긴 뒤 로그인 쿠키는 무엇을 확인하나요?**

- 답변: `Secure`가 있는지요. 없으면 평문 요청이 하나라도 나갈 때 함께 새요.
- 꼬리 질문: HSTS가 있으면 Secure는 없어도 되나요? (아니요. 기억이 없는 브라우저가 있어요.)

## 19. 참고 자료

2026-12-24에 확인했어요. HSTS의 동작, 인증서 오류 화면, 섞인 콘텐츠는 크롬 161로 직접 봤어요. preload의 권고, 크롬 154의 물어보기, 사파리의 동작, 스프링의 기본값은 문서로만 봤어요.

- [RFC 6797](https://www.rfc-editor.org/rfc/rfc6797): HSTS의 정의, http 답 무시, 오류를 무시하지 못하게 하기
- [MDN: Strict-Transport-Security](https://developer.mozilla.org/en-US/docs/Web/HTTP/Reference/Headers/Strict-Transport-Security): 적는 값
- [HSTS Preload List Submission](https://hstspreload.org/): 늘리는 단계, preload를 권하지 않는다는 안내
- [MDN: Mixed content](https://developer.mozilla.org/en-US/docs/Web/Security/Defenses/Mixed_content): 올리는 것과 막는 것
- [Chromium: Ask-before-HTTP](https://chromium.googlesource.com/chromium/src/+show/main/docs/security/ask-before-http/ask-before-http-adoption-guide.md): 크롬 154부터의 기본값
- [Spring Security: Security HTTP Response Headers](https://docs.spring.io/spring-security/reference/servlet/exploits/headers.html): HSTS의 기본값(7.2)
