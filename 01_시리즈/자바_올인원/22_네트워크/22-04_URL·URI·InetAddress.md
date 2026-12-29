---
id: "22-04"
title: URL·URI·InetAddress
part: "[[22-00_네트워크_지도]]"
level: 3
since: "JDK 1.0 (URL·InetAddress), 1.4 (URI)"
checked_jdk: 25
status: review
prereq: ["[[22-01_네트워크_기초_한_장]]", "[[19-09_ServiceLoader와_SPI]]"]
aliases: [URL, URI, InetAddress, InetSocketAddress, URI.resolve, normalize, relativize, URLEncoder, URLDecoder, 퍼센트 인코딩, percent-encoding, application/x-www-form-urlencoded, URL.equals, DNS 캐시, networkaddress.cache.ttl, networkaddress.cache.negative.ttl, networkaddress.cache.stale.ttl, sun.net.inetaddr.ttl, InetAddressResolverProvider, 이름 해석기 SPI, JEP 418, 역방향 조회, getHostName, getCanonicalHostName, ofLiteral, createUnresolved, RFC 3986, RFC 2396]
tags: [java/network, level/3, interview]
---

# 22-04. URL·URI·InetAddress — 주소를 읽고, 이름을 풀고, 너무 오래 기억하지 않기

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(22-01~03) 소켓은 IP 주소와 포트로 연결했어요. 사람이 쓰는 건 `https://shop.example.com/orders?page=2` 같은 주소와 이름이에요. 이 노트는 그 사이를 다뤄요.
> **이 노트**에서는 JDK 18의 이름 해석기 SPI로 **가짜 DNS**를 끼워 넣고 자바가 DNS에 몇 번 묻는지 셌어요. DNS에서 주소를 바꿔도 자바는 **캐시된 옛 주소**를 계속 줬고(기본 30초), "그런 이름 없음"이라는 답도 10초 동안 기억해서 이름을 등록한 뒤에도 실패했어요. JDK 21의 `stale.ttl`을 켜자 DNS가 죽어도 지난 답으로 버텼어요. `URL.equals()`는 **DNS에 물어서** 이름이 다른 두 URL을 IP가 같다는 이유로 같다고 했고, `HashSet<URL>`에 셋을 넣자 둘이 됐어요. 같은 일을 `URI`로 하면 질의 0번이에요.
> **다음**은 이 모든 걸 감싸는 HTTP 클라이언트예요: [[22-05_HttpClient|22-05 HttpClient]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **`URI`는 자원을 가리키는 주소 문자열의 문법(스킴·호스트·경로·쿼리…)을 다루는 순수한 값이고, `URL`은 그 주소로 실제 연결을 여는 옛 API예요. `InetAddress`는 IP 주소 하나를 나타내며, 이름으로 만들 땐 운영체제(또는 끼워 넣은 해석기)에 DNS 질의를 해서 그 답을 **정해진 시간 동안 캐시**해요.**

> [!tip] 🏭 자바 공장 비유 — 거래처 주소록
> - **URI** = 주소를 적는 **양식**. "어느 운송 방식(https), 어느 회사(호스트), 몇 번 창구(포트), 어느 부서(경로), 무슨 조건(쿼리)". 양식을 채우고 읽고 고치는 건 종이 위에서 끝나요. 전화할 필요가 없어요.
> - **InetAddress** = 회사 이름을 **실제 번지수**로 바꾼 결과. 전화번호부(DNS)에 물어봐야 알아요.
> - **공장의 주소록 캐시** = 한 번 물어본 번지수를 수첩에 적어 두고 한동안은 다시 안 물어봐요. 빠르지만, 거래처가 이사하면 수첩이 지워질 때까지 옛 번지로 트럭을 보내요.
> - **URL.equals** = 두 거래처 주소가 같은지 보려고 **매번 전화번호부에 전화하는** 직원. 이름이 달라도 번지수가 같으면 "같은 회사"라고 해요.
>
> **비유가 깨지는 지점**: 진짜 수첩은 "이 번지에 그런 회사 없음"을 적어 두지 않지만, 자바는 **실패한 답도** 적어 둬요(4절). 그리고 수첩의 유효 기간은 DNS가 알려 준 TTL이 아니라 **자바 설정**이 정해요.

## 2. URI — 주소의 문법

```text
① URI 해부                                                                              (실측)
  여러 인자 생성자 → https://kim@shop.example.com:8443/api/v1/자바%20책?q=자바&page=2#top
  toASCIIString() → https://kim@shop.example.com:8443/api/v1/%EC%9E%90%EB%B0%94%20%EC%B1%85?q=%EC%9E%90%EB%B0%94&page=2#top
  scheme=https userInfo=kim host=shop.example.com port=8443
  path=/api/v1/자바 책 rawPath=/api/v1/자바%20책
  query=q=자바&page=2 rawQuery=q=자바&page=2 fragment=top
  문자열 하나로 공백이 든 URI → URISyntaxException: Illegal character in path at index 27
  포트를 안 쓰면 getPort() = -1, toURL().getDefaultPort() = 443
  mailto:kim@shop.example.com → opaque=true, host=null
② 상대 경로 풀기와 정규화  (기준: https://shop.example.com/docs/guide/index.html?v=1)
  intro.html                 → https://shop.example.com/docs/guide/intro.html
  ../img/logo.png            → https://shop.example.com/docs/img/logo.png
  /api/items                 → https://shop.example.com/api/items
  ?v=2                       → https://shop.example.com/docs/guide/?v=2
  #top                       → https://shop.example.com/docs/guide/index.html?v=1#top
  //cdn.example.com/x.js     → https://cdn.example.com/x.js
  /a/b/../c/./d.html normalize → /a/c/d.html
  relativize(docs/, docs/guide/index.html) → guide/index.html
  대소문자: equals(HTTPS://Shop.Example.com/A, https://shop.example.com/A) = true, 경로 /A vs /a = false
```

- **부분마다 `get…`과 `getRaw…`가 있어요.** `getPath()`는 `%20`을 풀어 `자바 책`, `getRawPath()`는 인코딩된 그대로예요. 서명·캐시 키처럼 **바이트 그대로**가 중요할 땐 raw를, 사람이 볼 값은 풀린 것을 써요.
- **문자열 하나짜리 생성자(`new URI(s)`, `URI.create(s)`)는 이미 올바른 URI를 받아요.** 공백 같은 금지 문자가 있으면 거절해요. 사용자 입력을 조립할 땐 **여러 인자 생성자**가 각 부분을 알맞게 인코딩해 줘요(실측: 공백 → `%20`). 한글은 `toString()`에선 그대로 두고 `toASCIIString()`에서 UTF-8 퍼센트 인코딩돼요.
- **상대 경로 풀기(`resolve`)는 브라우저가 링크를 따라가는 규칙이에요.** `../`는 한 단계 위, `/`로 시작하면 호스트의 루트, `//`로 시작하면 스킴만 물려받아요.
- **자바의 `URI`는 옛 규격(RFC 2396)을 따라요.** 그래서 `?v=2`를 풀면 `…/guide/?v=2`가 됐어요. 지금의 규격(RFC 3986)과 브라우저는 `…/guide/index.html?v=2`예요. 쿼리만 바꾼 상대 주소를 자바로 풀 땐 결과를 확인하세요.
- **비교 규칙.** 스킴과 호스트는 대소문자를 무시하고, 경로는 구별해요. `getPort()`는 적지 않으면 −1이라, 기본 포트(https 443)는 직접 채우거나 `URL.getDefaultPort()`로 얻어요. `mailto:` 같은 **불투명** URI는 `//`가 없어 호스트가 없어요.

**핵심 정리** — 부분마다 풀린 값(`getPath`)과 원래 값(`getRawPath`). 입력 조립은 여러 인자 생성자로. `resolve`는 링크 따라가기지만 자바는 RFC 2396이라 `?쿼리`만 있는 상대 주소가 다르게 풀려요(실측).

## 3. 인코딩 — 폼과 경로는 규칙이 달라요

```text
③ 인코딩 — 폼(쿼리 값)과 경로는 규칙이 달라요                                               (실측)
  원래 값: 자바 책&a=b+c
  URLEncoder.encode (application/x-www-form-urlencoded) → %EC%9E%90%EB%B0%94+%EC%B1%85%26a%3Db%2Bc
  URI 경로 인코딩                                     → /search/자바%20책&a=b+c
  URLDecoder.decode("a+b%2Bc") → a b+c   URI 경로의 a+b%2Bc → /a+b+c
  경로에 URLEncoder를 쓰면: https://shop.example.com/search/%EC%9E%90%EB%B0%94+%EC%B1%85 → 서버가 읽은 경로 /search/자바+책
  쿼리를 이어 붙이기: ?q=a%26b%3Dc  (인코딩 안 하면 ?q=a&b=c — 값이 둘로 쪼개짐)
```

- **`URLEncoder`는 이름과 달리 "URL 인코더"가 아니에요.** HTML 폼 제출 형식(`application/x-www-form-urlencoded`)용이라 공백을 `+`로 바꾸고 `&`·`=`·`+`까지 전부 인코딩해요. **쿼리의 값 하나**를 인코딩하는 데 알맞아요.
- **경로에선 `+`가 그냥 `+`예요.** 그래서 경로 조각을 `URLEncoder`로 인코딩하면 `자바 책`이 서버에서 `자바+책`으로 읽혀요(실측). 경로는 `URI` 생성자(공백 → `%20`)로 만들어요. 반대로 경로엔 `&`·`=`가 그대로 써도 되는 글자라 인코딩되지 않았어요.
- **값을 인코딩하지 않고 이어 붙이면 구조가 바뀌어요.** `q=a&b=c`는 값이 `a&b=c`인 매개변수 하나가 아니라 `q=a`, `b=c` 두 개예요. 사용자 입력이 쿼리 구조를 바꿀 수 있다는 뜻이라 보안 문제로도 이어져요(24장).
- JDK 10부터 `URLEncoder.encode(s, StandardCharsets.UTF_8)`처럼 `Charset`을 받는 메서드가 있어서 예외 처리가 필요 없어요. 문자 집합을 안 주는 옛 메서드는 폐기 예정이에요.

**핵심 정리** — `URLEncoder` = 폼·쿼리 **값** 전용(공백 → `+`). 경로는 `URI`의 여러 인자 생성자(공백 → `%20`). 값은 반드시 인코딩해서 이어 붙여요(실측: 안 하면 매개변수가 둘로 쪼개짐).

## 4. InetAddress와 DNS 캐시 — 바뀐 주소를 못 보는 이유

`InetAddress.getByName("shop.test")`는 이름을 IP로 바꿔요. JDK 18부터는 이 과정을 **이름 해석기 SPI**(`InetAddressResolverProvider`, JEP 418)로 바꿔 끼울 수 있어요. `ServiceLoader`로 찾는 구조라(19-09) `META-INF/services`에 등록한 가짜 DNS를 클래스 경로에 두고, 질의 횟수를 세었어요.

```text
⑤ DNS 캐시 — 바뀐 주소를 못 봐요                                                           (실측)
  설정: networkaddress.cache.ttl = null (기본 — 보안 관리자가 없으면 30초)
  1) shop.test → 10.0.0.1   DNS 질의 누적 1
  DNS에서 shop.test를 10.0.0.2로 바꿈
  2) shop.test → 10.0.0.1   DNS 질의 누적 1  ← 캐시가 옛 주소를 줌
  3) 10.0.0.5(숫자 주소) → 10.0.0.5   DNS 질의 누적 1  ← 숫자는 묻지 않음
  4) 숫자로 만든 주소의 toString = "/10.0.0.9", getHostName() = other.test   질의 [역방향 10.0.0.9, other.test]
⑥ TTL 1초로 줄이면, 그리고 DNS가 죽으면
  설정: ttl = 1초, stale.ttl = (없음)
  1) shop.test → 10.0.0.1   질의 1
  DNS 변경 후 1.2초 → 10.0.0.2   질의 2  ← TTL이 지나 다시 물음
  DNS 장애 + 1.2초 → UnknownHostException   질의 3  ← 실패
  설정: ttl = 1초, stale.ttl = 60초
  DNS 장애 + 1.2초 → 10.0.0.2   질의 3  ← 실패했지만 지난 답(stale)을 계속 씀
⑦ '없다'는 답도 캐시돼요
  설정: networkaddress.cache.negative.ttl = 10초
  1) new.test → UnknownHostException   질의 1
  DNS에 new.test 등록
  2) new.test → UnknownHostException   질의 1  ← '없다'는 답도 캐시돼서 묻지도 않음
```

- **자바는 DNS 답을 스스로 캐시해요.** 유효 시간은 DNS 서버가 준 TTL이 아니라 자바의 **보안 속성** `networkaddress.cache.ttl`이 정해요. 기본값은 비어 있고 그러면 **30초**예요. 그 사이 DNS가 바뀌어도 옛 주소를 줘요(실측 ⑤-2).
- **실패도 캐시해요.** `networkaddress.cache.negative.ttl` 기본 10초. 서비스가 막 뜨는 중이라 이름이 아직 없을 때 한 번 실패하면, 이름이 생긴 뒤에도 10초 동안 실패해요(실측 ⑦).
- **JDK 21의 `stale.ttl`.** TTL이 지난 뒤 다시 묻다 DNS가 실패하면, 지정한 시간 동안 **지난 답을 계속** 써요(실측 ⑥). DNS 서버의 짧은 장애가 서비스 장애로 번지지 않게 해 줘요. 기본은 꺼져 있어요.
- **설정하는 법.** `$JAVA_HOME/conf/security/java.security` 파일, 실행 중 `Security.setProperty("networkaddress.cache.ttl", "10")`(첫 이름 조회 **전에**), 또는 시스템 속성 `-Dsun.net.inetaddr.ttl=10`(보안 속성이 없을 때만). 실습은 자식 JVM마다 첫 조회 전에 `Security.setProperty`로 정했어요.
- **숫자 주소는 묻지 않아요.** `getByName("10.0.0.5")`는 질의 0번이에요. 그런데 그 객체에 `getHostName()`을 부르면 **역방향 조회**(IP → 이름)를 하고, 그 이름을 다시 정방향으로 확인해 일치할 때만 이름을 줘요(실측 ④: 질의 2번). 요청마다 상대 주소의 `getHostName()`을 로그에 찍는 코드는 요청마다 DNS를 두 번 부를 수 있어요.
- **`getCanonicalHostName()`은 이름을 알아도 물어봐요.** `getHostName()`은 처음 만들 때 쓴 이름이 있으면 그걸 그대로 줘요. `getCanonicalHostName()`은 그 이름을 믿지 않고 IP로 역방향 조회를 해서 정식 이름을 찾고, 못 찾으면 IP 문자열을 줘요. `getByAddress("별명", …)`로 만든 127.0.0.1에서 앞은 `별명`, 뒤는 `localhost`였어요(실측).

> [!example]- 🔮 예측해 보기: 데이터베이스가 장애 조치로 다른 서버로 넘어가면서 DNS 이름(`db.prod.internal`)이 새 주소를 가리키게 됐어요. 대부분의 앱 서버는 1분 안에 회복했는데, 몇 대는 30분 넘게 옛 주소로 연결을 시도하다 실패했어요. 같은 코드, 같은 커넥션 풀이었어요. 무엇이 달랐을까요? (클릭해서 정답 확인)
> **정답**: 이름 캐시와 연결의 수명, 두 층을 봐야 해요. ① **JVM의 DNS 캐시 설정**: 그 몇 대가 쓰던 이미지의 `java.security`에 누군가 `networkaddress.cache.ttl=-1`(영원히)을 넣어 뒀거나, 오래된 JDK에서 보안 관리자를 켜 두어 기본값이 "영원히"였을 수 있어요. 그러면 프로세스를 재시작할 때까지 옛 주소를 써요(실측 ⑤처럼 DNS가 바뀌어도 캐시가 옛 주소를 줌). ② **이미 열린 연결**: DNS 캐시가 30초여도 커넥션 풀이 붙잡은 옛 연결은 이름을 다시 풀지 않아요. 옛 서버가 패킷을 버리면 연결 시간 초과까지 기다려요(22-02). 풀의 최대 수명(max lifetime)이 없으면 오래 남아요. 해결은 캐시 TTL을 명시적으로 짧게(클라우드에선 보통 5~30초), 풀에 최대 수명과 검증을 두고, `stale.ttl`로 DNS 장애엔 버티게 하는 거예요. 그리고 장애 조치 훈련으로 실제 회복 시간을 재 봐요.
> **흔한 오해**: "DNS 레코드의 TTL을 30초로 해 두면 클라이언트도 30초 뒤엔 새 주소를 쓴다" — 자바는 레코드의 TTL을 보지 않고 **자기 설정**으로 캐시해요. 운영체제·사이드카의 캐시, 커넥션 풀까지 층마다 따로예요.
> **더 생각해 보기**: 보안 관리자는 JDK 24에서 영구히 꺼졌어요(JEP 486). 그럼 "보안 관리자가 있으면 영원히 캐시"라는 옛 기본값은 지금 어떻게 됐을까요?

**핵심 정리** — 자바는 DNS 답을 자기 설정으로 캐시(성공 30초, 실패 10초, 실측). DNS가 바뀌어도 그 시간 동안 옛 주소. JDK 21 `stale.ttl`로 DNS 장애에 버티기. 숫자 주소는 묻지 않지만 `getHostName()`은 역방향 + 정방향 조회.

## 5. URL을 쓰지 말아야 할 때 — equals가 DNS에 물어요

```text
⑧ URL.equals는 DNS에 물어요                                                               (실측)
  URL 세 개를 만든 뒤 DNS 질의 0번
  shop.test URL equals alias.test URL → true   질의 [shop.test, alias.test]  ← 같은 IP라 '같다'
  HashSet<URL>에 3개 넣기 → 크기 2   질의 누적 3
  같은 비교를 URI로 → false, HashSet<URI> 크기 3   추가 질의 0
  DNS가 죽었을 때 다른 이름 URL equals → false (1~3 ms, 질의 [down.test, down2.test])
```

- **`URL.equals`와 `hashCode`는 호스트 이름을 IP로 풀어 비교해요.** 이름이 다른 `shop.test`와 `alias.test`가 같은 IP라서 같다고 했고, `HashSet<URL>`에 셋을 넣자 둘이 됐어요. 반대로 같은 이름이라도 DNS 답이 바뀌면 어제 넣은 키를 오늘 못 찾을 수 있어요. 그리고 비교 한 번이 **네트워크 호출**이라 DNS가 느리면 `equals`가 몇 초씩 멈춰요. 자바 문서도 "호스트 비교에 이름 해석이 필요해서 블로킹 연산"이라고 적어 두었어요.
- **`URI`는 글자만 비교해요.** 질의 0번. 컬렉션의 키, 캐시의 키, 비교는 항상 `URI`로 해요.
- **`URL` 생성자는 JDK 20부터 폐기 예정이에요.** 문자열을 제대로 검사하지 않아 잘못된 주소도 받아들였거든요. `URI.create(s).toURL()`로 만들어요. `URL`이 필요한 건 옛 API(`openConnection`, 클래스 로더)에 넘길 때뿐이에요.

**핵심 정리** — `URL.equals`·`hashCode`는 DNS 질의(실측: 다른 이름이 같다고 나옴, 질의 3번). 비교·키는 `URI`(질의 0번). `URL`은 `URI.create(s).toURL()`로 만들어 옛 API에 넘길 때만.

## 6. 숫자 주소 — 파서마다 달라요

```text
④ 숫자 주소 읽기                                                                          (실측)
  getByName("10.0.0.5"  ) → 10.0.0.5
  getByName("127.1"     ) → 127.0.0.1 (루프백)
  getByName("2130706433") → 127.0.0.1 (루프백)
  getByName("0x7f.1"    ) → UnknownHostException
  getByName("010.0.0.1" ) → 10.0.0.1
  getByName("::1"       ) → 0:0:0:0:0:0:0:1 (루프백),  "[::1]"도 같음
  Inet4Address.ofLiteral("127.1") → 127.0.0.1,  ofLiteral("010.0.0.1") → 10.0.0.1
  10.0.0.5의 isSiteLocal=true, 169.254.1.1 isLinkLocal=true, 0.0.0.0 isAnyLocal=true
  createUnresolved → shop.example.com/<unresolved>:443 isUnresolved=true
```

- IPv4 주소는 `a.b.c.d` 말고도 `127.1`(빈 자리를 0으로 채움), `2130706433`(32비트 정수 하나) 같은 옛 형식이 있고, 자바는 이것들을 받아들여요. 그런데 **`010.0.0.1`을 자바는 10진수로 읽어 10.0.0.1**로 봤지만, C 라이브러리의 오래된 함수는 앞의 0을 8진수로 읽어 8.0.0.1로 봐요. 같은 문자열을 프로그램마다 다른 주소로 읽는 거예요. 사용자가 준 주소를 "내부 주소면 거부"처럼 검사할 땐, **검사한 결과(`InetAddress`)를 그대로 연결에 쓰세요.** 문자열을 다시 넘기면 다른 파서가 다르게 읽을 수 있어요(24장).
- JDK 22의 `InetAddress.ofLiteral`·`Inet4Address.ofLiteral`은 **숫자 주소만** 받고 DNS는 절대 부르지 않아요. 이름이 들어오면 예외예요. 주소 문자열을 파싱만 할 땐 이걸 써요.
- `isSiteLocalAddress()`(사설 대역), `isLoopbackAddress()`, `isLinkLocalAddress()`(169.254), `isAnyLocalAddress()`(0.0.0.0)로 주소의 성격을 알 수 있어요.
- `InetSocketAddress.createUnresolved(host, port)`는 이름을 풀지 않은 주소예요. 프록시(SOCKS·HTTP)에게 "이 이름으로 연결해 달라"고 맡길 때, DNS 조회를 프록시 쪽에서 하게 하려고 써요.

**핵심 정리** — 숫자 주소는 옛 형식까지 받아들이고 파서마다 다르게 읽을 수 있어요(실측 `010.0.0.1` → 10.0.0.1). 검사한 `InetAddress`를 그대로 쓰고, 파싱만 할 땐 JDK 22 `ofLiteral`.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `URI` = 주소 문법(값), `URL` = 연결용 옛 API(생성자는 JDK 20부터 폐기 예정 → `URI.create(s).toURL()`)
> 2. `getPath`(풀린 값) vs `getRawPath`(인코딩된 값) · 입력 조립은 여러 인자 생성자
> 3. `resolve`는 링크 따라가기, 단 자바는 RFC 2396 — `?v=2` → `…/guide/?v=2`(실측)
> 4. `URLEncoder` = 폼·쿼리 값 전용(공백 → `+`), 경로는 `URI`(공백 → `%20`)
> 5. DNS 캐시: 성공 30초, 실패 10초(실측) — 자바 설정이 정함, DNS의 TTL이 아님 · JDK 21 `stale.ttl`
> 6. `URL.equals`·`hashCode`는 DNS 질의(실측: 다른 이름이 같다고 나옴) → 비교·키는 `URI`
> 7. `getHostName()`은 역방향 + 정방향 조회(실측 2번) · 숫자 주소는 파서마다 다르게 읽힘 → JDK 22 `ofLiteral`

## 8. ✅ 스스로 설명해 보기

- [ ] `URI`와 `URL`의 차이와 각각을 쓸 때를 말할 수 있다
- [ ] `URLEncoder`를 경로에 쓰면 안 되는 이유를 실측 예로 설명할 수 있다
- [ ] 자바의 DNS 캐시(성공·실패·stale)가 어떻게 동작하고 어디서 설정하는지 말할 수 있다
- [ ] `URL.equals`의 문제를 설명할 수 있다
- [ ] 이름 해석기 SPI로 무엇을 할 수 있는지 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. DNS 레코드의 TTL을 10초로 정하면 자바도 10초 뒤에 다시 묻는다
> B. `HashSet<URL>`에 이름이 다른 URL 두 개를 넣었는데 크기가 1일 수 있다
> C. `URLEncoder.encode`는 경로와 쿼리 어디에나 안전하게 쓸 수 있다
> D. 이름 조회에 한 번 실패하면, 그 직후 DNS에 이름이 생겨도 한동안 계속 실패할 수 있다
> E. `InetAddress.getByName("10.0.0.5")`는 DNS에 묻지 않는다
> **정답**: B, D, E
> **해설**: 자바는 레코드 TTL이 아니라 `networkaddress.cache.ttl`(기본 30초)로 캐시해요(A). `URLEncoder`는 폼 형식이라 경로에선 `+`가 공백으로 돌아오지 않아요(C, 실측).

> [!example]- 🧩 퀴즈 2: 주소 문자열을 다루는 코드예요. 출력 세 줄은? (클릭해서 정답 확인)
> ```java
> import java.net.*;
> import java.nio.charset.StandardCharsets;
>
> public class Quiz {
>     public static void main(String[] args) {
>         URI base = URI.create("https://shop.example.com/a/b/c.html");
>         System.out.println(base.resolve("../d/e.html") + " " + base.resolve("?x=1").getPath());
>
>         System.out.println(URI.create("/a/./b/../../c").normalize() + " [" + URI.create("https://shop.example.com/x%20y").getPath() + "]");
>
>         String q = URLEncoder.encode("1+1=2 & 3", StandardCharsets.UTF_8);
>         System.out.println(q + " " + URLDecoder.decode(q, StandardCharsets.UTF_8) + " " + URI.create("/p/" + q).getPath());
>     }
> }
> ```
> **정답**:
> ```text
> https://shop.example.com/a/d/e.html /a/b/
> /c [/x y]
> 1%2B1%3D2+%26+3 1+1=2 & 3 /p/1+1=2+&+3
> ```
> **해설**: ① `../d/e.html`은 `c.html`이 있는 `/a/b/`에서 한 단계 올라가 `/a/d/e.html`이에요. `?x=1`만 있는 상대 주소는 자바(RFC 2396)에선 경로의 마지막 조각을 버려 `/a/b/`가 돼요. 브라우저라면 `/a/b/c.html`이에요. ② `normalize`는 `.`를 지우고 `b/..`를 상쇄한 뒤 `a/..`도 상쇄해 `/c`. `getPath()`는 `%20`을 풀어 공백이 든 `/x y`를 돌려줘요. ③ `URLEncoder`는 `+`를 `%2B`, `=`를 `%3D`, 공백을 `+`, `&`를 `%26`으로 바꿔요. `URLDecoder`로 풀면 원래대로예요. 하지만 같은 문자열을 **경로**에 넣으면 `URI`는 `+`를 공백으로 바꾸지 않아 `1+1=2+&+3`이 돼요. 공백이 `+`로 남는 거예요. 폼 인코딩과 경로 인코딩을 섞으면 이렇게 값이 바뀌어요. 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[22-05_HttpClient|22-05 HttpClient]] — `HttpURLConnection`에서 `java.net.http.HttpClient`, 그리고 JDK 26의 HTTP/3까지.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(이름 해석의 길과 캐시 구조, 이름 해석기 SPI, `URL`이 프로토콜 처리기를 찾는 법) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/22-04/` (`AddrLab.java` — ①\~④는 그 자리에서, ⑤\~⑧은 `resolver/`(가짜 DNS `lab/FakeDns.java`와 `META-INF/services` 등록, 자식 프로그램 `lab/DnsChild.java`)를 `work/`에 컴파일해 설정을 바꾼 자식 JVM으로 돌리고 지워요 / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/22-04
> java -Dstdout.encoding=UTF-8 AddrLab.java
> java -Dstdout.encoding=UTF-8 quiz/Quiz.java
> ```
> **변형 과제**
> 1. `DnsChild`의 `cache` 부분에서 31초를 기다린 뒤 다시 물어보세요. 기본 30초가 맞나요?
> 2. `FakeDns`가 이름 하나에 주소 두 개(`10.0.0.1`, `10.0.0.2`)를 돌려주게 바꾸고 `getAllByName`과 `getByName`을 비교해 보세요. `getByName`은 어느 것을 주나요? 그게 연결 실패 시 다음 주소로 넘어가는 데 어떤 의미인가요?
> 3. `java.net.preferIPv6Addresses=true`를 주면 `localhost`가 무엇으로 풀리나요? 이 환경은 IPv6가 꺼져 있다는 점(22-02의 `strace`에서 `EAFNOSUPPORT`)도 함께 확인해 보세요.

### 🔬 내부 동작

#### 이름 해석의 길과 캐시 구조

`getByName(host)` → 숫자 주소면 바로 만들고 끝 → 아니면 JVM 안의 캐시(이름별 항목, 만료 시각 포함)를 보고 → 없거나 만료면 해석기를 불러요. 기본 해석기는 운영체제의 `getaddrinfo`를 부르고, 운영체제는 `/etc/nsswitch.conf` 순서대로 `/etc/hosts`, DNS(`/etc/resolv.conf`의 서버) 등을 봐요(실습 환경의 `strace`에서 `nscd` 소켓을 먼저 찾는 것도 보였어요). 같은 이름을 여러 스레드가 동시에 물으면 한 스레드만 실제로 묻고 나머지는 기다려요. 캐시 정책은 처음 쓸 때 보안 속성을 읽어 정해져서, 그 뒤에 `Security.setProperty`를 바꿔도 반영되지 않아요. 실습이 설정마다 자식 JVM을 따로 띄운 이유예요.

#### 이름 해석기 SPI

JDK 18의 `java.net.spi.InetAddressResolverProvider`를 상속해 `META-INF/services`에 등록하면 JVM 전체의 이름 해석을 대신해요. `Configuration.builtinResolver()`로 기본 해석기를 받아 일부만 바꾸고 나머지는 넘길 수 있어요(실습의 `localhost`). 쓰임은 ① 테스트에서 DNS를 흉내 내기(이 노트처럼, 외부 DNS 없이 결정적으로), ② 운영체제를 거치지 않는 DNS 클라이언트(DNS over HTTPS 등) 붙이기, ③ 조회 횟수·지연 측정이에요. 해석기는 시스템 클래스 로더에서 처음 이름을 풀 때 한 번 찾아서, 실습처럼 클래스 경로에 있어야 해요.

#### `URL`이 프로토콜 처리기를 찾는 법

`URL`은 스킴(`http`, `https`, `file`, `jar`)마다 `URLStreamHandler`를 찾아 `openConnection()`을 맡겨요. `jar:file:/app.jar!/config.properties` 같은 주소로 jar 안의 자원을 읽는 클래스 로딩(12-12, 20-01)도 이 구조예요. `URL.equals`가 DNS에 묻는 것도 이 처리기의 `equals`·`hostsEqual` 구현 때문이에요. JDK 9부터는 `URLStreamHandlerProvider`로 새 스킴을 등록할 수 있어요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| JDK 1.0 | `URL`, `InetAddress`, `URLEncoder` | |
| 1.4 | `URI`(RFC 2396 + IPv6 표기 RFC 2732), IPv6 지원 | |
| 6 | `networkaddress.cache.ttl` 기본값 30초(보안 관리자가 없을 때) | |
| 9 | `URLStreamHandlerProvider` | |
| 10 | `URLEncoder.encode(String, Charset)`, `URLDecoder.decode(String, Charset)` | |
| 18 | 이름 해석기 SPI `InetAddressResolverProvider`(JEP 418) | |
| 20 | `URL`의 공개 생성자 폐기 예정 → `URI.toURL()` | |
| 21 | `networkaddress.cache.stale.ttl` — DNS 실패 시 지난 답 재사용(JDK-8304885) | |
| 22 | `InetAddress.ofLiteral`·`Inet4Address.ofLiteral`·`Inet6Address.ofLiteral` | |
| 24 | 보안 관리자 영구 비활성화(JEP 486) — "영원히 캐시" 기본값이 사라짐 | |

### 🔁 다른 언어로 치면

- **JavaScript**: 브라우저·Node의 `URL` 클래스는 WHATWG 표준을 따라 `new URL('?v=2', base)`가 `…/index.html?v=2`예요(자바와 다름). `encodeURIComponent`는 공백을 `%20`으로, `URLSearchParams`는 `+`로 바꿔서 자바의 두 규칙과 같은 구분이 있어요.
- **Python**: `urllib.parse.quote`(경로, 공백 `%20`)와 `quote_plus`(폼, 공백 `+`), `urljoin`(RFC 3986). 이름 해석은 매번 운영체제에 묻고 자체 캐시가 없어요.
- **Go**: `net/url`과 `url.PathEscape`·`url.QueryEscape`로 구분. 순수 Go DNS 해석기가 있어 `/etc/resolv.conf`를 직접 읽어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`URL`과 `URI`는 이름만 다르고 같은 것이다"
> **사실**: `URL.equals`·`hashCode`는 DNS에 물어요. 비교 결과도 다르고(실측) 비용도 네트워크 호출이에요.

> [!bug] 🙅 흔한 오해: "JVM은 DNS를 영원히 캐시한다"
> **사실**: 지금은 기본 30초예요. "영원히"는 보안 관리자를 켰던 시절의 기본값이었고, JDK 24에서 보안 관리자가 영구히 꺼졌어요. 다만 누군가 `java.security`에 `-1`을 넣어 두면 지금도 영원히예요.

> [!bug] 🙅 흔한 오해: "`URLEncoder.encode`면 URL 어디에 넣어도 안전하다"
> **사실**: 폼 형식이라 경로에 쓰면 공백이 `+`로 남아요(실측 `자바+책`). 경로는 `URI`로 인코딩해요.

### 🏭 20년차 실무 노트

- **DNS TTL을 명시하세요.** 클라우드·쿠버네티스처럼 주소가 자주 바뀌는 곳에선 `networkaddress.cache.ttl`을 5~30초로 명시하고, `stale.ttl`을 켜서 DNS 일시 장애에 버티게 해요. 이미지·`java.security`를 바꾸는 사람이 이 값을 건드렸는지 배포 때 확인해요.
- **연결 풀은 이름을 다시 풀지 않아요.** DNS가 바뀌어도 풀이 붙잡은 연결은 그대로라, 풀에 최대 수명과 유휴 정리를 둬요(23장). 장애 조치 시간은 "DNS 캐시 + 풀 수명 + 연결 시간 초과"의 합이에요.
- **URL은 문자열로 이어 붙이지 마세요.** `"https://api/" + id + "?q=" + query`는 인코딩 누락의 지름길이에요. `URI`의 여러 인자 생성자나 `HttpRequest`·스프링의 `UriComponentsBuilder` 같은 빌더로 만들어요.
- **로그에 `getHostName()`을 찍지 마세요.** 요청마다 역방향 DNS를 부를 수 있어요(실측 질의 2번). IP(`getHostAddress()`)를 찍고, 이름이 필요하면 따로 조회해요.

> [!danger] 🔥 실무 사고 — 장애 조치는 1분, 몇몇 서버는 40분
> **증상**: 데이터베이스가 장애 조치로 대기 서버로 넘어갔어요. DNS 이름은 30초 안에 새 주소를 가리켰고 대부분의 앱 서버는 1분 안에 회복했는데, 배치 서버 몇 대는 40분 동안 연결 시간 초과를 내다가 재시작 후에야 회복했어요.
> **원인**: 배치 서버는 몇 년 전 만든 별도 이미지를 썼는데, 그 이미지의 `java.security`에 "DNS 질의를 줄여 성능을 높인다"며 `networkaddress.cache.ttl=-1`이 들어 있었어요. JVM은 처음 받은 옛 주소를 프로세스가 끝날 때까지 썼어요. 게다가 커넥션 풀의 최대 수명이 없어서 옛 연결이 계속 시도됐고, 옛 서버가 패킷을 버려서 매번 연결 시간 초과(22-02)까지 기다렸어요.
> **해결**: 모든 이미지의 `networkaddress.cache.ttl`을 30초로 통일하고 `stale.ttl`을 켰어요. 풀에 최대 수명 30분과 연결 시간 제한 3초를 두었어요. 분기마다 장애 조치 훈련을 하면서 모든 서버 종류의 회복 시간을 재기로 했어요.
> **교훈**: 이름은 바뀌어요. 이름을 얼마나 오래 믿을지(DNS 캐시), 연결을 얼마나 오래 믿을지(풀 수명)를 명시하지 않으면 장애 조치는 서버마다 다른 시간이 걸려요.

### 🎤 면접 포인트

> [!question]- Q. JVM의 DNS 캐시는 어떻게 동작하고, 운영에서 무엇을 주의해야 하나요?
> **답변 뼈대**: InetAddress로 이름을 풀면 JVM이 결과를 자체 캐시에 저장합니다. 유효 시간은 DNS 레코드의 TTL이 아니라 보안 속성 networkaddress.cache.ttl로 정해지며, 지정하지 않으면 30초입니다. 실패한 조회도 networkaddress.cache.negative.ttl, 기본 10초 동안 캐시되어, 이름이 막 생긴 서비스에 처음 실패하면 한동안 계속 실패합니다. JDK 21부터는 stale.ttl을 설정하면 만료 뒤 재조회가 실패해도 지난 답을 계속 써서 DNS 장애에 버틸 수 있습니다. 운영에서는 클라우드처럼 주소가 바뀌는 환경에 맞게 TTL을 명시하고, java.security에 -1 같은 값이 들어 있지 않은지 확인하며, 커넥션 풀은 이름을 다시 풀지 않으므로 최대 수명을 둬야 장애 조치 후 새 주소로 옮겨 갑니다. 그리고 URL.equals와 hashCode는 호스트를 IP로 풀어 비교해서 느리고 결과도 이상하므로 비교나 컬렉션 키에는 URI를 씁니다.
> **꼬리 질문** → "테스트에서 DNS를 흉내 내려면?" → JDK 18의 InetAddressResolverProvider SPI로 가짜 해석기를 등록하면 외부 DNS 없이 이름 해석을 통제하고 조회 횟수까지 셀 수 있습니다. 그 이전에는 hosts 파일을 바꾸거나 jdk.net.hosts.file 속성을 썼습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, 리눅스 6.18): `AddrLab.java`(① 여러 인자 생성자·raw/풀린 값·opaque, ② `resolve`의 RFC 2396 동작(`?v=2` → `…/guide/?v=2`)·`normalize`·`relativize`·대소문자, ③ `URLEncoder` vs 경로 인코딩, ④ 숫자 주소 형식별 `getByName`과 `ofLiteral`, ⑤~⑧ 이름 해석기 SPI 가짜 DNS로 센 질의 횟수 — 캐시·역방향 조회·TTL 1초·`stale.ttl`·실패 캐시·`URL.equals`/`HashSet<URL>`; 세 번 실행해 시간 값 말고는 같음), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- RFC 3986(URI 일반 문법), RFC 2396(자바 `URI`가 따르는 옛 문법), WHATWG URL 표준(`application/x-www-form-urlencoded`), `java.net.URI`·`URL`·`URLEncoder`·`InetAddress` API 문서(JDK 25: 캐시 속성, `URL.equals`의 이름 해석), JEP 418, JEP 486, JDK-8304885와 CSR JDK-8306653(`networkaddress.cache.stale.ttl`, JDK 21), JDK-8294241(URL 생성자 폐기 예정, JDK 20)
