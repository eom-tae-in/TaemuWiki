---
tags: [java, spring, kotlin]
---
# 7부. 외부 API와 메시지 계약 ^part-7

이전: [[TE-6부_저장소와_트랜잭션_테스트|6부]] · [[TE_학습_로드맵|학습 로드맵]] · 다음: [[TE-8부_동시_실행과_메시지와_캐시의_재현성|8부]]

> [!abstract] 7부에서 할 수 있게 되는 일
> 우리 코드가 다 맞아도 **건너편**과 말이 안 맞으면 사고가 나요. 필드 이름이 다르거나, 답이 오다가 사라지거나, 같은 소식이 다른 번호로 또 와요. 로컬 HTTP 서버, 계약 파일, 진짜 MySQL로 이 장면들을 하나씩 만들어 확인해요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[TE-7부_외부_API와_메시지_계약#^te-24\|24장]] | 외부 서버 응답을 어떤 수준에서 흉내 낼까? | 알고 싶은 것에 맞춰 대역, 스텁, 기억하는 서버를 골라요 |
| [[TE-7부_외부_API와_메시지_계약#^te-25\|25장]] | 내 API 필드 하나를 바꾸면 누가 깨질까? | 쓰는 쪽의 계약을 돌려 배포해도 되는지 말해요 |
| [[TE-7부_외부_API와_메시지_계약#^te-26\|26장]] | 타임아웃이면 실패로 기록해도 될까? | 다시 보낼 것과 다시 물을 것을 나누고 언제 그만둘지 정해요 |
| [[TE-7부_외부_API와_메시지_계약#^te-27\|27장]] | 이벤트가 문법상 맞아도 소비자가 틀릴 수 있을까? | 같은 이벤트, 같은 보상, 바뀐 내용을 구분해요 |

> [!note] 실습은 `_실습/contract/`에 있어요
> 도커 없이 `./show study.ch24.AdapterTests`처럼 돌려요. [[TE-7부_외부_API와_메시지_계약#^te-27|27장]]의 보상 실험과 [[TE-7부_외부_API와_메시지_계약#^te-25|25장]]의 진짜 API 검증만 `_실습/backend/`에 있고 도커가 필요해요. 자물쇠 코드는 4부에서 만든 것을 그대로 써요.

---

## 24장. 외부 서버 응답을 어떤 수준에서 흉내 낼까? ^te-24

### 먼저 답부터

**서비스의 판단이 궁금하면 인터페이스 대역, 주고받는 모양이 궁금하면 HTTP 스텁, 실제로 몇 번 일어났는지 궁금하면 기억하는 서버로 흉내 내요.**

![[te-24-1_어디를_바꿔_끼우나.svg]]

- 인터페이스 대역을 쓰면 **HTTP 코드는 한 줄도 돌지 않아요.**
- 스텁을 써도 **받은 요청을 들여다보지 않으면** 틀린 요청을 몰라요.
- 답을 잃는 장면은 **받은 것을 기억하는 서버**로 시험해요.

### 어떤 일이 있었나요

> 자물쇠에 여는 명령을 보내는 코드였어요. 서비스 테스트는 모두 초록색이었는데 배포한 날 자전거가 한 대도 열리지 않았어요. 장치는 `commandId`를 기다렸고 우리는 `command_id`를 보내고 있었어요. 테스트의 대역은 자바 메서드로 바로 답해서, **JSON이 만들어진 적이 한 번도 없었어요.**

이 장을 마치면 외부 API 테스트 하나를 보고 "이 테스트는 여기까지 진짜예요"라고 말할 수 있어요. 테스트 대역([[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12|12장]])을 알면 돼요.

### 지킬 약속: 답을 있는 그대로 읽어요

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | "D1로 열어라"라는 명령 |
| 처음 상태 | 자물쇠는 잠겨 있고 D1을 받은 적이 없음 |
| 일어나는 일 | `POST /commands`로 JSON을 보냄 |
| 기대 결과 | 200이면 열림, 4xx면 거절, 답이 없으면 모름 |
| 있으면 안 되는 일 | 거절을 열림으로 읽기, 답이 없는데 끝없이 기다리기 |

### 늘 성공하는 가짜는 어댑터의 결함을 모두 놓쳐요

**어댑터**는 자바 메서드 호출을 HTTP 요청으로 바꾸고, 돌아온 답을 다시 자바 값으로 바꾸는 코드예요. 여기에 결함 네 가지를 하나씩 켤 수 있게 만들었어요.

**코드: 허술한 검사. 자바 객체로 답해요**

```java src=LooseTests#face
@Test void 인터페이스_대역으로() {
    Device always = new Device() {
        public void send(String command) {}
        public Result lookup(String command) { return Result.OPENED; }
    };
    assertEquals(Result.OPENED, new Unlocker(always).open("D1"));
}
```

**코드: 허술한 검사. 무엇을 받아도 성공해요**

```java src=LooseTests#loose
@Test void 무엇이든_성공시키는_스텁으로() {
    lock.stubFor(any(anyUrl()).willReturn(okJson("{\"result\":\"OPENED\"}")));

    var client = new LockClient(URI.create(lock.baseUrl()),
            Duration.ofSeconds(10), AdapterTests.BUG);
    assertEquals(Result.OPENED, new Unlocker(client).open("D1"));
}
```

무엇을 받아도 성공하는 스텁은 진짜 HTTP로 주고받아요. 다만 **어떤 주소로 무엇을 보내도** 성공이라고 답해요.

#### 실행 직전: 네 결함 가운데 몇 개나 잡을까요?

필드 이름이 틀림, 거절을 성공으로 읽음, 시간 제한이 없음, 끊긴 연결을 못 다룸. 두 검사에 하나씩 넣어 봐요.

#### 실행 직후: 하나도 못 잡았어요

![[te-24-2_결함_넷과_흉내_셋.svg]]

늘 성공하는 스텁은 진짜 포트를 거치는데도 인터페이스 대역과 결과가 같아요. HTTP를 쓴다는 것만으로는 부족하고, **보낸 것을 확인하고 나쁜 답도 돌려줘야** 해요.

> [!quote]- 실행 기록 원본: 결함마다 돌린 LooseTests와 AdapterTests
> ```text out=contract/24-loose
> [없음]
> ✓ 무엇이든_성공시키는_스텁으로
> ✓ 인터페이스_대역으로
> [필드_이름이_틀림]
> ✓ 무엇이든_성공시키는_스텁으로
> ✓ 인터페이스_대역으로
> [거절을_성공으로_읽음]
> ✓ 무엇이든_성공시키는_스텁으로
> ✓ 인터페이스_대역으로
> [시간_제한이_없음]
> ✓ 무엇이든_성공시키는_스텁으로
> ✓ 인터페이스_대역으로
> [끊긴_연결을_못_다룸]
> ✓ 무엇이든_성공시키는_스텁으로
> ✓ 인터페이스_대역으로
> ```
> ```text out=contract/24-bugs
> [없음]
> ✓ 느리면_기다리다_만다
> ✓ 약속한_모양으로_보낸다
> ✓ 거절은_거절로_읽는다
> ✓ 끊기면_모른다고_한다
> [필드_이름이_틀림]
> ✓ 느리면_기다리다_만다
> ✕ 약속한_모양으로_보낸다
> ✓ 거절은_거절로_읽는다
> ✓ 끊기면_모른다고_한다
> [거절을_성공으로_읽음]
> ✓ 느리면_기다리다_만다
> ✓ 약속한_모양으로_보낸다
> ✕ 거절은_거절로_읽는다
> ✓ 끊기면_모른다고_한다
> [시간_제한이_없음]
> ✕ 느리면_기다리다_만다
> ✓ 약속한_모양으로_보낸다
> ✓ 거절은_거절로_읽는다
> ✓ 끊기면_모른다고_한다
> [끊긴_연결을_못_다룸]
> ✓ 느리면_기다리다_만다
> ✓ 약속한_모양으로_보낸다
> ✓ 거절은_거절로_읽는다
> ✕ 끊기면_모른다고_한다
> ```

### 스텁은 답하는 일과 받은 것을 보여 주는 일을 해요

**HTTP 스텁**은 내 컴퓨터의 빈 포트에서 기다리는 가짜 서버예요. 이 책은 WireMock을 써요. 우리 어댑터는 주소만 다를 뿐 진짜 장치에 보낼 때와 똑같이 돌아요.

**코드: 빈 포트에 가짜 서버를 띄우고 그 주소를 줘요**

```java src=AdapterTests#server
// static이 아니라서 테스트마다 빈 포트에 새로 떠요
@RegisterExtension WireMockExtension lock = WireMockExtension.newInstance()
        .options(wireMockConfig().dynamicPort()).build();

/** 보통은 넉넉히 기다려요. 짧은 제한은 그것을 시험할 때만 써요. */
LockClient client() { return client(Duration.ofMillis(USUAL)); }
LockClient client(Duration limit) {
    return new LockClient(URI.create(lock.baseUrl()), limit, BUG);
}
```

**코드: 약속한 모양으로 보냈나**

```java src=AdapterTests#shape
@Test void 약속한_모양으로_보낸다() throws Exception {
    lock.stubFor(post("/commands").willReturn(okJson("{\"result\":\"OPENED\"}")));

    client().send("D1");

    lock.verify(1, postRequestedFor(urlEqualTo("/commands"))
            .withHeader("Content-Type", equalTo("application/json"))
            .withRequestBody(equalToJson("""
                    {"commandId":"D1","action":"OPEN"}""")));
}
```

`stubFor`는 무엇을 받으면 무엇을 답할지 정하고, `verify`는 **정말 무엇을 받았는지** 확인해요. 필드 이름을 틀리게 바꾸면 둘을 나란히 보여 줘요.

**기대한 본문**

```text out=contract/24-field lines=9-12
    [equalToJson]
    {
      "commandId" : "D1",
      "action" : "OPEN"
```

**실제로 보낸 본문**

```text out=contract/24-field lines=19-22
    
    {
      "command_id" : "D1",
      "action" : "OPEN"
```

`equalToJson`은 필드의 순서와 빈칸을 무시하고 비교해요. 글자를 통째로 비교하면 순서만 바뀌어도 실패해요([[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-17|17장]]).

### 오류, 느림, 끊김은 서로 다른 장면이에요

| 장면 | 스텁에게 시키는 말 | 어댑터가 해야 할 일 |
|---|---|---|
| 장치가 거절함 | `jsonResponse(본문, 409)` | 거절로 알리고 본문의 까닭을 남겨요 |
| 답이 늦음 | `ok().withFixedDelay(9_000)` | 정한 시간만 기다리고 "모름" |
| 연결이 끊김 | `withFault(CONNECTION_RESET_BY_PEER)` | "모름". 처리됐는지 알 수 없어요 |

**코드: 거절**

```java src=AdapterTests#refused
@Test void 거절은_거절로_읽는다() {
    lock.stubFor(post("/commands").willReturn(
            jsonResponse("{\"code\":\"LOW_BATTERY\"}", 409)));

    var refused = assertThrows(LockRefused.class, () -> client().send("D1"));
    assertEquals("409 {\"code\":\"LOW_BATTERY\"}", refused.getMessage());
}
```

**코드: 느림**

```java src=AdapterTests#slow
@Test void 느리면_기다리다_만다() {
    lock.stubFor(post("/commands").willReturn(ok().withFixedDelay(9_000)));
    var hurried = client(Duration.ofMillis(300));

    assertTimeoutPreemptively(Duration.ofSeconds(3), () ->
            assertThrows(TimeoutException.class, () -> hurried.send("D1")));
}
```

**코드: 끊김**

```java src=AdapterTests#cut
@Test void 끊기면_모른다고_한다() {
    lock.stubFor(post("/commands").willReturn(
            aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));

    assertThrows(TimeoutException.class, () -> client().send("D1"));
}
```

느린 답을 시험할 때는 테스트도 시간 제한으로 감싸요. 그러지 않으면 "시간 제한이 없음" 결함을 만났을 때 테스트가 9초를 서 있어요. 답이 영영 오지 않는 스텁이라면 **테스트도 영영 끝나지 않아요.**

> [!warning]- 더 깊이: 이 실습의 테스트도 처음에는 바쁠 때만 실패했어요
> 처음에는 네 테스트가 모두 300ms만 기다렸어요. 혼자 돌리면 통과했는데 기록을 만들다 한 번 실패했어요. 프로그램 여섯 개를 동시에 돌려 다시 재 봤어요. 실패한 횟수는 돌릴 때마다 달라요.
>
> ![[te-24-4_바쁠_때만_실패한다.svg]]
>
> ```text out=contract/24-busy
> 보통의 제한 300ms: 실패 8번 통과 4번 
> 보통의 제한 10000ms: 통과 12번 
> ```
> 까닭은 둘이었어요. 컴퓨터가 바쁘면 **성공하는 답도 300ms 안에 오지 못했어요.** 그리고 느린 장면에서 포기한 요청이 뒤늦게 도착해 다음 테스트의 "한 번 받았다"에 섞였어요(`Expected exactly 1 … but received 2`). 보통의 테스트는 10초로 넉넉히 두고, 짧은 제한은 느린 장면에만 쓰고, 스텁 서버를 테스트마다 새로 띄웠어요. 이런 테스트를 찾는 법은 [[TE-9부_테스트가_결함을_찾아내는_능력#^te-35|35장]]에서 이어져요.

### 답을 잃는 장면에는 기억이 필요해요

답이 없으면 같은 명령을 다시 보내는 결함이에요.

```java src=ForgetfulStubTests#resend
static Result resend(Device device, String command) throws TimeoutException {
    try { device.send(command); }
    // 결함: 또 보내요
    catch (TimeoutException noReply) { device.send(command); }
    return Result.OPENED;
}
```

![[te-24-3_두_번_움직인_문.svg]]

WireMock에도 처음에는 느리게, 다음에는 빠르게 답하는 기능(시나리오)이 있어요. 하지만 스텁은 **정해 둔 답을 차례로 꺼낼 뿐**이에요. 문이라는 것이 없으니 문이 두 번 움직였다는 사실도 없어요. 그래서 받은 명령을 기억하고 효과를 세는 작은 서버를 직접 만들었어요.

**코드: 문을 움직인 다음에 답을 삼키는 서버**

```java src=LockServer#handle
private void handle(HttpExchange e) throws IOException {
    if (e.getRequestMethod().equals("GET")) { lookup(e); return; }

    synchronized (this) { attempts++; }
    // 장치에 닿기 전에 끊어요
    if (scene == Scene.NOT_DELIVERED) { e.close(); return; }
    String id = new String(e.getRequestBody().readAllBytes())
            .replaceAll(".*\"commandId\":\"([^\"]+)\".*", "$1");
    synchronized (this) { received.add(id); effects++; }        // 문이 움직였어요
    if (scene != Scene.ACK) await(answer);  // 그리고 답을 하지 않아요
    reply(e, 200, "{\"result\":\"OPENED\"}");
}
```

**정확히 말하면** 스텁으로도 받은 횟수는 셀 수 있어요(`verify(2, …)`). 다만 "두 번 받으면 문이 두 번 움직인다"는 장치의 성질을 우리가 알고 있어야 그 숫자가 결함으로 보여요. 기억하는 서버는 그 성질을 서버 안에 적어 둔 거예요. 진짜 장치가 정말 그런지는 **장치 문서와 실제 장비**로 확인해야 하고, 이 실험이 증명하지 않아요.

> [!quote]- 코드와 실행 기록 원본: ForgetfulStubTests
> ```java src=ForgetfulStubTests#stub
> @Test void 정해진_답만_하는_스텁() throws Exception {
>     var slow = okJson("{\"result\":\"OPENED\"}").withFixedDelay(5_000);
>     var fast = okJson("{\"result\":\"OPENED\"}");
>     stub.stubFor(post("/commands").inScenario("답을 잃음")
>             .whenScenarioStateIs(STARTED).willReturn(slow).willSetStateTo("다음"));
>     stub.stubFor(post("/commands").inScenario("답을 잃음")
>             .whenScenarioStateIs("다음").willReturn(fast));
> 
>     assertEquals(Result.OPENED, resend(client(URI.create(stub.baseUrl())), "D1"));
> }
> ```
> ```java src=ForgetfulStubTests#server
> @Test void 기억하는_서버() throws Exception {
>     try (var lock = new LockServer(LockServer.Scene.LOST_KNOWN)) {
>         assertThrows(TimeoutException.class, () -> resend(client(lock.uri()), "D1"));
>         assertEquals(1, lock.effects, "문이 움직인 횟수");
>     }
> }
> ```
> ```text out=contract/24-forget
> ✕ 기억하는_서버
>     AssertionFailedError: 문이 움직인 횟수 ==> expected: <1> but was: <2>
>     at ForgetfulStubTests.java:50
> ✓ 정해진_답만_하는_스텁
> 발견 2, 성공 1, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

> [!warning]- 더 깊이: 우리가 한 번 불러도 라이브러리가 두 번 보내기도 해요
> 미리 열어 둔 연결을 다시 쓰는데 서버가 요청을 읽자마자 끊는 상황이에요. JDK 21의 `HttpClient`로 GET과 POST를 한 번씩 불렀어요.
> ```text out=contract/24-again
> GET: 우리가 부른 횟수 1, 서버가 받은 횟수 2, 답 200
> POST: 우리가 부른 횟수 1, 서버가 받은 횟수 1, 예외 HTTP/1.1 header parser received no bytes
> ```
> GET은 라이브러리가 **말없이 다시 보내** 서버가 두 번 받았고, POST는 다시 보내지 않고 예외를 냈어요. JDK 문서도 효과가 거듭될 수 있는 요청은 기본으로 자동 재시도하지 않는다고 적어요(`jdk.httpclient.enableAllMethodRetry`의 기본값 `false`). 문을 여는 일을 GET으로 만들면 안 되는 까닭이기도 해요. 라이브러리를 바꾸면 이 확인부터 다시 해요.
> ```java src=AutoRetryProbe#call
> // 연결을 하나 만들어 둬요
> client.send(HttpRequest.newBuilder(uri).build(), BodyHandlers.ofString());
> server.seen.clear();
> String told;
> try {
>     var request = HttpRequest.newBuilder(uri).method(method, HttpRequest.BodyPublishers.ofString("D1")).build();
>     // 우리는 한 번 불러요
>     told = "답 " + client.send(request, BodyHandlers.ofString()).statusCode();
> } catch (IOException e) { told = "예외 " + e.getMessage(); }
> System.out.printf("%s: 우리가 부른 횟수 1, 서버가 받은 횟수 %d, %s%n", method, server.seen.size(), told);
> ```

### 테스트를 시험해요: 결함 넷이 서로 다른 테스트를 깨뜨려야 해요

`-Dbug=거절을_성공으로_읽음`처럼 하나씩 켜 보세요. 결함마다 **정확히 한 테스트만** 실패해야 해요. 여러 개가 함께 실패하면 테스트들이 같은 것을 보고 있는 거예요.

`Connection refused`로 모두 실패했다면 결함을 잡은 것이 아니라 스텁이 뜨지 않은 거예요.

### 무엇을 고를까요

| 흉내 내는 자리 | 고를 때 | 못 보는 것 |
|---|---|---|
| 인터페이스 대역 | 서비스의 갈래가 많을 때. 가장 빨라요 | JSON, 상태 코드, 시간 제한 |
| HTTP 스텁 | 어댑터마다 몇 개씩 | 진짜 서버가 정말 그렇게 답하는지 |
| 기억하는 서버 | 재시도와 중복처럼 횟수가 문제일 때 | 내가 모형에 넣지 않은 성질 |
| 상대가 주는 시험 환경 | 배포하기 전 마지막 확인 | 느림과 끊김을 마음대로 만들기 어려워요 |

위에서 아래로 갈수록 느리고 수가 적어요. 스텁이 상대의 실제 답과 어긋나지 않게 지키는 방법이 [[TE-7부_외부_API와_메시지_계약#^te-25|25장]]의 계약이에요.

> [!note]- 실험 카드: 거절당했는데 열렸다고 적기
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 4xx 답은 거절로 알려요 |
> | 잘못될 경우 | 배터리가 없어 못 연 자전거의 요금이 시작돼요 |
> | 실행 범위 | 어댑터와 진짜 HTTP. 로컬 포트 |
> | 준비와 행동 | 스텁이 409와 까닭을 답하게 하고 D1을 보내요 |
> | 기대값의 출처 | 장치 API가 정한 오류 답 |
> | 오류 신호 | `LockRefused`가 나오지 않음 |
> | 놓칠 수 있는 위험 | 장치가 200과 함께 본문에 실패를 적는 경우 |
> | 다음 확인 | 상대가 그 답을 정말 주는지 계약으로 [[TE-7부_외부_API와_메시지_계약#^te-25|25장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 인터페이스 대역은 서비스의 판단만 확인하고, 요청의 모양과 오류 해석은 HTTP 스텁에서만 드러나요.
2. 스텁은 받은 요청을 확인하고 거절, 느림, 끊김을 따로 돌려줘야 결함을 잡아요.
3. 답을 잃고 또 보내는 결함은 받은 것을 기억하고 효과를 세는 서버로 잡아요.

**직접 바꿔 볼 과제**: 장치가 `200`과 함께 `{"result":"JAMMED"}`를 답하게 하고 `LockClient.send`가 어떻게 읽는지 보세요. 무엇을 고쳐야 할까요?

**면접 질문**: "외부 API를 호출하는 코드는 어떻게 테스트합니까?" → [[TE_면접_질문#^iv-24|면접 질문 24]]

문제 풀기는 [[TE_연습문제#^ex-24|연습문제 24]].

**다음 장으로 넘어갈 기준**: 가지고 있는 외부 API 테스트 하나를 골라, 그 테스트가 놓칠 결함을 둘 이상 말하면 넘어가요.

### 출처

- [WireMock 결함 흉내](https://wiremock.org/docs/simulating-faults/): 지연과 네 가지 끊김. `CONNECTION_RESET_BY_PEER`는 Windows에서 다르게 움직일 수 있어요.
- [WireMock 상태 있는 동작](https://wiremock.org/docs/stateful-behaviour/): 시나리오는 상태에 따라 답을 바꾸는 기계예요.
- [JDK 21 네트워킹 안내](https://docs.oracle.com/en/java/javase/21/core/java-networking.html): 자동 재시도에 관한 설정과 기본값.
- 직접 실행: `study.ch24`, WireMock 3.13.3, JDK 21.0.13. **증거의 수준**: 한 컴퓨터 안의 실제 HTTP. 진짜 장치는 없어요.

---

## 25장. 내 API 필드 하나를 바꾸면 누가 깨질까? ^te-25

### 먼저 답부터

**그 필드를 쓰는 쪽만 깨져요. 그래서 쓰는 쪽이 "나는 이것을 써요"라고 적은 계약을, 주는 쪽이 배포하기 전에 돌려 봐요.**

![[te-25-1_누가_무엇을_쓰나.svg]]

- 명세만 봐서는 **누가 쓰는지** 몰라요.
- 계약은 쓰는 쪽의 **테스트가 만들고**, 주는 쪽의 테스트가 지켜요.
- 필드를 더할 때는 주는 쪽을 먼저, 지울 때는 쓰는 쪽을 먼저 배포해요.

### 어떤 일이 있었나요

> 승인 응답의 `heldVersion`을 숫자에서 글자로 바꿨어요. 앱에서 안 쓰는 것을 확인했고, 응답 테스트도 새 모양에 맞춰 고쳤으니 모두 초록색이었어요. 새벽에 정산이 멈췄어요. 정산 서비스가 그 필드를 **숫자로 읽어** 더하고 있었는데, 정산이 이 API를 쓴다는 것을 아는 사람이 없었어요.

이 장을 마치면 API를 바꾸기 전에 깨질 상대를 이름으로 댈 수 있어요. 응답 계약 테스트([[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-17|17장]])를 알면 돼요.

### 지킬 약속: 세 소비자가 쓰는 것을 지켜요

**소비자**는 API를 쓰는 쪽, **공급자**는 주는 쪽이에요.

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | U1이 k1로 B17을 승인하는 요청 |
| 처음 상태 | A 지역에 B17이 있음 |
| 일어나는 일 | 승인 API를 여섯 가지로 바꿔 봄 |
| 기대 결과 | 바꿀 때마다 깨지는 소비자를 배포 전에 앎 |
| 있으면 안 되는 일 | 아무도 모르게 깨지는 소비자 |

### 명세만 비교하면 놓치는 것이 있어요

OpenAPI는 API의 주소와 필드를 적는 명세 형식이에요. 옛 명세와 새 명세를 비교해 주는 도구(openapi-diff)에 여섯 가지 변경을 넣어 봐요.

```java src=SpecDiff#diff
var diff = OpenApiCompare.fromContents(v1, c.spec(v1));
String told = diff.isUnchanged() ? "같음"
        : diff.isCompatible() ? "호환됨" : "깨짐";
```

#### 실행 직전: `approvalId`가 null이 될 수 있다고 바꾸면 뭐라고 할까요?

#### 실행 직후: 호환된다고 했어요

```text out=contract/25-diff
그대로: 같음
필드를_더함: 호환됨
버전을_지움: 깨짐
버전을_글자로: 깨짐
번호가_null: 호환됨
상태_이름을_바꿈: 깨짐
요청에_필수를_더함: 깨짐
```

모바일 앱은 승인 번호를 화면에 보여 줘야 하니 null이 오면 깨져요. 반대로 `heldVersion`을 지운 것은 모두에게 "깨짐"이라고 했지만 모바일 앱은 멀쩡해요. 명세에는 **쓰는 사람의 이름이 없어서**예요.

### 계약에는 쓰는 것만 적어요

| 적은 것 | 누가 만드나 | 답해 주는 질문 | 모르는 것 |
|---|---|---|---|
| OpenAPI 명세 | 주는 쪽 | 어떤 요청과 응답이 가능한가 | 누가 무엇을 쓰는지 |
| JSON 예시 파일 | 양쪽이 함께 | 이 한 장면을 똑같이 읽는가 | 예시에 없는 장면 |
| 소비자 계약 | 쓰는 쪽의 테스트 | 이 상대가 쓰는 것이 그대로인가 | 계약을 안 만든 상대 |

**소비자 주도 계약**(consumer-driven contract)은 쓰는 쪽이 필요한 것을 먼저 적는 방식이에요. 이 책은 Pact를 써요.

![[te-25-2_계약이_오가는_길.svg]]

**코드: 모바일 앱이 적은 계약**

```java src=AppPactTest#pact
@Pact(consumer = "모바일 앱")
V4Pact approves(PactDslWithProvider pact) {
    return pact.given("A 지역에 B17이 있다")
            .uponReceiving("U1이 B17을 빌리는 요청")
            .method("POST").path("/tenants/A/approvals")
            .headers("Authorization", "Bearer test-U1", "Idempotency-Key", "k1",
                    "Content-Type", "application/json")
            .body(new PactDslJsonBody().stringValue("bikeId", "B17"))
            .willRespondWith().status(201)
            .body(new PactDslJsonBody()
                    .stringType("approvalId", "R1")             // 글자면 돼요
                    .stringMatcher("state", "HELD|WAITING", "HELD"))
            .toPact(V4Pact.class);
}
```

`stringType`은 "글자면 된다"는 뜻이라 진짜 승인 번호가 `R1`이 아니어도 돼요. `stringMatcher`는 값의 모양까지 정해요. 앱이 `HELD`와 `WAITING`만 화면으로 바꿀 줄 알기 때문이에요. `bikeId`와 `heldVersion`은 **안 쓰니까 적지 않아요.** 적으면 쓰지도 않는 필드가 바뀔 때 앱이 붙잡게 돼요.

계약을 적는 것만으로는 부족해요. 앱의 통신 코드가 그 답으로 정말 화면을 만드는지 함께 돌려야 계약 파일이 나와요.

```java src=AppPactTest#test
@Test void 승인_번호를_화면에_보여준다(MockServer server) throws Exception {
    var screen = AppClient.approve(server.getUrl(), "B17");
    assertEquals("승인 R1, 잠금을 여는 중", screen);
}
```

> [!quote]- 원본: 다른 두 소비자의 계약과 만들어진 기록
> ```java src=SettlementPactTest#pact
> @Pact(consumer = "정산 서비스")
> V4Pact approves(PactDslWithProvider pact) {
>     return pact.given("A 지역에 B17이 있다")
>             .uponReceiving("정산이 승인을 받아 적는 요청")
>             .method("POST").path("/tenants/A/approvals")
>             .headers("Authorization", "Bearer test-U1", "Idempotency-Key", "k1",
>                     "Content-Type", "application/json")
>             .body(new PactDslJsonBody().stringValue("bikeId", "B17"))
>             .willRespondWith().status(201)
>             .body(new PactDslJsonBody()
>                     .stringType("bikeId", "B17")
>                     .integerType("heldVersion", 8))             // 정수여야 해요
>             .toPact(V4Pact.class);
> }
> ```
> ```java src=NextAppPactTest#pact
> @Pact(consumer = "다음 앱")
> V4Pact approves(PactDslWithProvider pact) {
>     return pact.given("A 지역에 B17이 있다")
>             .uponReceiving("다음 앱이 B17을 빌리는 요청")
>             .method("POST").path("/tenants/A/approvals")
>             .headers("Authorization", "Bearer test-U1", "Idempotency-Key", "k1",
>                     "Content-Type", "application/json")
>             .body(new PactDslJsonBody().stringValue("bikeId", "B17"))
>             .willRespondWith().status(201)
>             .body(new PactDslJsonBody()
>                     .stringType("approvalId", "R1")             // 글자면 돼요
>                     .stringMatcher("state", "HELD|WAITING", "HELD")
>                     .stringType("unlockBy", "12:10"))  // 새로 필요한 필드
>             .toPact(V4Pact.class);
> }
> ```
> ```text out=contract/25-write
> App ✓ 승인_번호를_화면에_보여준다(MockServer)
> NextApp ✓ 승인_번호를_화면에_보여준다(MockServer)
> Settlement ✓ 자전거와_버전을_적는다(MockServer)
> ```

### 주는 쪽은 받은 계약을 모두 돌려요

```java src=ProviderTests#verify
@BeforeEach void target(PactVerificationContext pact) {
    pact.setTarget(new HttpTestTarget("localhost", server.getAddress().getPort()));
}
// 진짜 서버라면 여기서 데이터를 만들어요
@State("A 지역에 B17이 있다") void bikeIsHere() {}

@TestTemplate @ExtendWith(PactVerificationInvocationContextProvider.class)
void 소비자의_요청을_그대로_보내_본다(PactVerificationContext pact) {
    pact.verifyInteraction();
}
```

Pact가 계약 파일의 요청을 하나씩 진짜로 보내고, 돌아온 답에 적힌 것이 **모두 들어 있는지** 봐요. 적히지 않은 필드가 더 있는 것은 괜찮아요.

`@State`는 계약이 말한 **처음 상태**를 만드는 자리예요. 진짜 승인 API로 검증할 때는 여기서 DB를 채워요.

```java src=RealApiPactTests#state
@State("A 지역에 B17이 있다")
void bikeIsHere() { Seed.reset(jdbc); }  // 계약이 말한 처음 상태를 진짜로 만들어요
```

#### 실행 직전: 지금의 진짜 API는 세 계약을 모두 지킬까요?

#### 실행 직후: 다음 앱은 아직 배포하면 안 돼요

```text out=backend/25-real lines=1-4
Verifying a pact between 다음 앱 and 승인 API
      has status code 201 (OK)
      has a matching body (FAILED)
    1.1) body: $ Actual map is missing the following keys: unlockBy
```

다음 앱은 응답에 `unlockBy`가 있어야 하는데 지금 API는 주지 않아요. 모바일 앱과 정산 서비스는 지켜졌어요. 고장이 아니라 **배포 순서를 알려 준 것**이에요.

### 여섯 가지로 바꿔 보면 깨지는 쪽이 갈려요

```java src=Change#changes
그대로(json -> json),
필드를_더함(json -> json.replace("}", ",\"unlockBy\":\"12:10\"}")),
버전을_지움(json -> json.replace(",\"heldVersion\":8", "")),
버전을_글자로(json -> json.replace(":8", ":\"8\"")),
번호가_null(json -> json.replace("\"R1\"", "null")),
상태_이름을_바꿈(json -> json.replace("HELD", "LOCKED")),
요청에_필수를_더함(json -> json);  // phone이 없는 요청은 400으로 거절해요
```

![[te-25-3_바꾼_것과_깨진_쪽.svg]]

앞의 사고를 다시 만들면 정산의 계약이 까닭까지 말해 줘요.

```text out=contract/25-text lines=8-11
Verifying a pact between 정산 서비스 and 승인 API
      has status code 201 (OK)
      has a matching body (FAILED)
    1.1) body: $.heldVersion Expected '8' (String) to be an integer
```

| 하려는 일 | 먼저 배포할 쪽 | 까닭 |
|---|---|---|
| 응답에 필드 더하기 | 주는 쪽 | 새 앱이 먼저 나가면 없는 필드를 찾아요 |
| 응답의 필드 지우기 | 쓰는 쪽 모두 | 아직 쓰는 쪽이 하나라도 있으면 깨져요 |
| 이름이나 타입 바꾸기 | 새 필드를 더하고, 옮기고, 옛 필드를 지움 | DB 칸을 바꿀 때([[TE-6부_저장소와_트랜잭션_테스트#^te-23\|23장]])와 같은 순서예요 |
| 요청에 필수 필드 더하기 | 선택으로 더하고, 모두 보낸 뒤 필수로 | 옛 앱은 그 필드를 보낼 줄 몰라요 |

휴대폰 앱은 사용자가 갱신하지 않으면 **옛 버전이 계속 남아요.** 그래서 지금 버전만이 아니라 아직 쓰이는 버전들의 계약을 모두 돌려야 해요. 어떤 버전이 어디에 배포돼 있는지는 Pact Broker 같은 저장소가 기억해 줘요. 이 책은 폴더 하나로 대신했어요.

> [!quote]- 실행 기록 원본: ContractMatrix
> ```text out=contract/25-matrix
> 그대로: {다음 앱=깨짐, 모바일 앱=지킴, 정산 서비스=지킴}
> 필드를_더함: {다음 앱=지킴, 모바일 앱=지킴, 정산 서비스=지킴}
> 버전을_지움: {다음 앱=깨짐, 모바일 앱=지킴, 정산 서비스=깨짐}
> 버전을_글자로: {다음 앱=깨짐, 모바일 앱=지킴, 정산 서비스=깨짐}
> 번호가_null: {다음 앱=깨짐, 모바일 앱=깨짐, 정산 서비스=지킴}
> 상태_이름을_바꿈: {다음 앱=깨짐, 모바일 앱=깨짐, 정산 서비스=지킴}
> 요청에_필수를_더함: {다음 앱=깨짐, 모바일 앱=깨짐, 정산 서비스=깨짐}
> ```

### 테스트를 시험해요: 계약을 느슨하게 만들어 봐요

모바일 앱 계약의 `stringMatcher("state", …)`를 `stringType("state", "HELD")`로 바꾸고 `ContractMatrix`를 다시 돌려요. `HELD`를 `LOCKED`로 바꿔도 모바일 앱이 "지킴"이 돼요. 돌려 보니 정말 그랬어요. 글자이기만 하면 되니까요. 앱은 모르는 상태를 "기다리는 중"으로 보여 줄 거예요.

`Connection refused`나 계약 파일을 못 찾았다는 오류라면 계약이 깨진 것이 아니라 검증이 시작되지 않은 거예요. 계약이 0개인데 통과하지 않는지도 확인해요.

### 무엇을 고를까요

| 방법 | 고를 때 | 조심할 것 |
|---|---|---|
| 응답 테스트에 필드를 적어 두기 | 소비자가 우리 화면 하나일 때 | 바꾼 사람이 테스트도 함께 바꿔요 |
| 명세 비교 | 누가 쓰는지 모르는 공개 API | 도구마다 판단이 달라요. null은 놓쳤어요 |
| 소비자 계약 | 서로 연락되는 팀끼리 | 계약을 안 만든 상대는 안 보여요 |
| 함께 띄워 보는 시험 | 마지막으로 한두 흐름만 | 느리고, 조합을 다 해 볼 수 없어요 |

계약이 지켜졌다는 것은 **모양이 맞다**는 뜻이에요. 승인이 정말 한 건만 되는지는 말해 주지 않아요.

> [!note]- 실험 카드: 숫자가 글자로 바뀐 버전
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 정산이 쓰는 `heldVersion`은 정수예요 |
> | 잘못될 경우 | 새벽에 정산이 멈춰요 |
> | 실행 범위 | 정산의 통신 코드와 계약 파일, 승인 API의 HTTP 답 |
> | 준비와 행동 | API가 `"8"`을 주게 하고 정산의 계약을 돌려요 |
> | 기대값의 출처 | 정산의 테스트가 만든 계약 |
> | 오류 신호 | `Expected '8' (String) to be an integer` |
> | 놓칠 수 있는 위험 | 값의 뜻이 바뀐 것. 8이 다른 버전을 가리켜도 통과해요 |
> | 다음 확인 | 답을 받지 못했을 때 [[TE-7부_외부_API와_메시지_계약#^te-26|26장]], 메시지의 계약 [[TE-7부_외부_API와_메시지_계약#^te-27|27장]] |

### 스스로 확인하기

**핵심 세 문장**

1. API를 바꿨을 때 깨지는 것은 바뀐 필드를 쓰는 소비자이고, 명세에는 누가 쓰는지가 없어요.
2. 소비자는 자기가 쓰는 것만 계약에 적고, 공급자는 처음 상태를 만든 뒤 모든 계약을 돌려요.
3. 더할 때는 공급자를, 지울 때는 소비자를 먼저 배포하고 옛 버전의 계약도 함께 지켜요.

**직접 바꿔 볼 과제**: `Change`에 "`bikeId`를 `bike_id`로 이름 바꿈"을 더하고, 돌리기 전에 네 칸의 결과를 적어 보세요.

**면접 질문**: "마이크로서비스 사이의 API가 깨지지 않게 어떻게 확인합니까?" → [[TE_면접_질문#^iv-25|면접 질문 25]]

문제 풀기는 [[TE_연습문제#^ex-25|연습문제 25]].

**다음 장으로 넘어갈 기준**: 가지고 있는 API의 필드 하나를 골라 그것을 쓰는 상대를 모두 적고, 모른다면 알아낼 방법을 말하면 넘어가요.

### 출처

- [Pact가 움직이는 방법](https://docs.pact.io/getting_started/how_pact_works): 소비자가 필요한 답만 적고, 공급자의 답에 그것이 들어 있는지 확인해요.
- [Pact의 공급자 상태](https://docs.pact.io/getting_started/provider_states): 요청을 보내기 전에 공급자가 갖춰야 할 상태.
- [openapi-diff](https://github.com/OpenAPITools/openapi-diff/blob/master/README.md): 두 명세가 호환되는지 비교하는 도구.
- 직접 실행: `study.ch25`(Pact JVM 4.7.7, openapi-diff 2.1.8), `bike.ch25`. **증거의 수준**: 로컬 HTTP. 진짜 승인 API는 MySQL 8.4와 함께 확인했어요.

---

## 26장. 타임아웃이면 실패로 기록해도 될까? ^te-26

### 먼저 답부터

**안 돼요. 답이 없다는 것은 실패했다는 뜻이 아니라 모른다는 뜻이에요. 다시 보내지 말고 같은 번호로 물어보고, 정한 시간이 지나도 모르면 "모름"으로 적어요.**

![[te-26-1_똑같이_보이는_세_가지.svg]]

- **여는 일**은 다시 하면 안 되고, **묻는 일**은 다시 해도 돼요.
- 언제 그만둘지는 횟수가 아니라 **모두 합친 시간**으로 정해요.
- 늦게 온 답도 사실이에요. **명령 번호로 찾아** 그 줄에 적어요.

### 어떤 일이 있었나요

> 자물쇠가 3초 동안 답하지 않자 서버는 "실패"로 적고 요금을 돌려줬어요. 그런데 문은 열려 있었고 사용자는 자전거를 타고 갔어요. 이번에는 답이 없으면 한 번 더 보내게 고쳤어요. 그러자 세워 둔 자전거의 문이 **한 번 더 열려** 도난이 났어요.

이 장을 마치면 답을 못 받은 요청을 어떻게 적고, 언제까지 묻고, 누구에게 넘길지 정할 수 있어요. 네 장면([[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12|12장]])과 기억하는 서버([[TE-7부_외부_API와_메시지_계약#^te-24|24장]])를 알면 돼요.

### 지킬 약속: 한 번만 열고, 모르면 모른다고 해요

장치가 같은 명령을 두 번 받으면 두 번 움직인다고 가정해요. 중복을 막아 준다는 약속이 없는 장치예요.

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | D1로 여는 명령 |
| 처음 상태 | 잠겨 있고 D1을 받은 적이 없음 |
| 일어나는 일 | 한 번 보내고, 답이 없으면 D1의 결과를 물음 |
| 기대 결과 | 근거가 있으면 `OPENED`, 없으면 `PENDING` |
| 있으면 안 되는 일 | 문이 두 번 움직임, 모르는데 실패로 적음 |

### 답만 보면 두 번 연 것을 놓쳐요

[[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12|12장]]의 네 장면을 이번에는 진짜 HTTP로 돌려요. 서버는 문을 움직인 **다음에** 답을 삼키거나, 받기 전에 연결을 끊어요.

**코드: 네 장면**

```java src=HttpUnlockTests#four
@Test void B01_응답이_왔다() throws Exception {
    check(Scene.ACK, Result.OPENED, 1, List.of());
}
@Test void B02_답은_잃었지만_기록을_찾았다() throws Exception {
    check(Scene.LOST_KNOWN, Result.OPENED, 1, List.of("D1"));
}
@Test void B03_움직였지만_확인하지_못했다() throws Exception {
    check(Scene.LOST_UNKNOWN, Result.PENDING, 1, List.of("D1"));
}
@Test void B04_도착하지_않았다() throws Exception {
    check(Scene.NOT_DELIVERED, Result.PENDING, 0, List.of("D1"));
}
```

**코드: 장면마다 네 가지를 봐요**

```java src=HttpUnlockTests#check
void check(Scene scene, Result expected, int effects, List<String> asked)
        throws Exception {
    try (var lock = new LockServer(scene)) {
        Device device = new HttpDevice(lock.uri(), limit(scene));
        Result actual = open(device, "D1");

        assertAll(() -> assertEquals(expected, actual, "돌려준 답"),
                () -> assertEquals(1, lock.attempts, "보낸 횟수"),
                () -> assertEquals(effects, lock.effects, "문이 움직인 횟수"),
                () -> assertEquals(asked, lock.asked, "물어본 명령"));
    }
}
```

#### 실행 직전: 답이 없으면 또 보내는 코드는 어디서 걸릴까요?

네 장면 모두에서 돌려준 답은 약속과 같아요. 보낸 횟수와 문이 움직인 횟수를 함께 봐요.

#### 실행 직후: 답은 맞고 횟수가 틀렸어요

![[te-26-2_또_보내면_늘어나는_것.svg]]

닿지 않은 장면에서는 문이 한 번도 움직이지 않았는데도 실패해야 해요. 운이 좋았을 뿐, **보낸 횟수**가 약속을 어겼으니까요. 메모리 대역으로 얻은 [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12|12장]]의 결과와 같아요. 새로 확인한 것은 진짜 직렬화, 진짜 시간 초과, 진짜 끊김을 거쳐도 그렇다는 거예요.

> [!quote]- 실행 기록 원본: 맞는 코드와 또 보내는 결함
> ```text out=contract/26-http
> ✓ B01_응답이_왔다
> ✓ B04_도착하지_않았다
> ✓ B02_답은_잃었지만_기록을_찾았다
> ✓ B03_움직였지만_확인하지_못했다
> ✓ 연결조차_되지_않았다
> 발견 5, 성공 5, 실패 0, 건너뜀 0
> 종료 코드 0
> ```
> ```text out=contract/26-retry
> ✓ B01_응답이_왔다
> ✕ B04_도착하지_않았다
>     MultipleFailuresError: Multiple Failures (1 failure)
>     	org.opentest4j.AssertionFailedError: 보낸 횟수 ==> expected: <1> but was: <2>
>     at HttpUnlockTests.java:39
> ✕ B02_답은_잃었지만_기록을_찾았다
>     MultipleFailuresError: Multiple Failures (2 failures)
>     	org.opentest4j.AssertionFailedError: 보낸 횟수 ==> expected: <1> but was: <2>
>     	org.opentest4j.AssertionFailedError: 문이 움직인 횟수 ==> expected: <1> but was: <2>
>     at HttpUnlockTests.java:39
> ✕ B03_움직였지만_확인하지_못했다
>     MultipleFailuresError: Multiple Failures (2 failures)
>     	org.opentest4j.AssertionFailedError: 보낸 횟수 ==> expected: <1> but was: <2>
>     	org.opentest4j.AssertionFailedError: 문이 움직인 횟수 ==> expected: <1> but was: <2>
>     at HttpUnlockTests.java:39
> ✓ 연결조차_되지_않았다
> 발견 5, 성공 2, 실패 3, 건너뜀 0
> 종료 코드 1
> ```

> [!warning]- 더 깊이: 확실히 안 닿은 것도 있어요
> 아무도 듣지 않는 포트에 보내면 연결 자체가 거절돼요. 이때는 명령이 닿지 않은 것이 확실해요.
> ```java src=HttpUnlockTests#nobody
> @Test void 연결조차_되지_않았다() throws Exception {
>     int closed;
>     // 아무도 듣지 않는 포트
>     try (var socket = new ServerSocket(0)) { closed = socket.getLocalPort(); }
>     var device = new HttpDevice(URI.create("http://localhost:" + closed), Duration.ofSeconds(10));
> 
>     var e = assertThrows(TimeoutException.class, () -> device.send("D1"));
>     assertEquals("연결 실패: ConnectException", e.getMessage());
> }
> ```
> 그래도 이 책의 어댑터는 "모름"으로 똑같이 다뤄요. 연결이 된 **다음에** 끊긴 것과 헷갈리지 않으려면 예외의 종류를 정확히 나눠야 하고, 중간에 게이트웨이가 있으면 게이트웨이와의 연결만 알 수 있어서예요. 나눠서 다룬다면 연결 거절만 다시 보내고 나머지는 물어봐요.

### 그만둘 때는 횟수가 아니라 시간으로 정해요

결과를 묻는 일은 문을 움직이지 않으니 다시 해도 돼요. 문제는 **언제까지**예요. 물음 하나가 답 없이 300ms를 쓴다면 "다섯 번까지"는 3초예요.

![[te-26-3_시간_예산.svg]]

```java src=PatientLookup#ask
/** 많아야 tries번, 모두 합쳐 total 안에서만 물어요. */
public Result ask(Function<Duration, Result> lookup,
                  int tries, long pause, long total) {
    long end = time.millis() + total;
    for (int i = 1; i <= tries; i++) {
        long left = end - time.millis();
        if (left <= 0) break;
        Result told = lookup.apply(Duration.ofMillis(left));
        if (told == Result.OPENED) return told;
        // 100, 200, 400…
        long rest = Math.min(pause << (i - 1), end - time.millis());
        if (i < tries && rest > 0) time.sleep(rest);
    }
    return Result.PENDING;          // 시간을 다 썼어요. 실패가 아니라 모름이에요
}
```

`left`를 물음에 넘기는 것이 핵심이에요. 900ms에 시작한 물음은 300ms가 아니라 **남은 100ms**만 기다려요. 테스트는 시계를 가짜로 바꿔 기다리지 않아요.

```java src=BudgetTests#budget
@Test void 모두_합쳐_1초_안에_포기한다() {
    var lookup = new PatientLookup(time);

    Result r = lookup.ask(left -> {
        askedAt.add(time.now);
        time.now += Math.min(300, left.toMillis());  // 답 없이 시간만 가요
        return Result.PENDING;
    }, 5, 100, 1_000);

    assertEquals(Result.PENDING, r);
    assertEquals(List.of(0L, 400L, 900L), askedAt);             // 물은 때
    assertEquals(1_000, time.now, "포기한 때");
}
```

횟수만 세는 코드는 이렇게 실패해요.

```text out=contract/26-budget lines=3-4
✕ 횟수만_세면
    AssertionFailedError: 포기한 때 3000ms, 물은 때 [0, 400, 900, 1600, 2700] ==> expected: <true> but was: <false>
```

> [!example]- Kotlin: 전체 시간을 바깥에서 한 번만 정해요
> 코루틴은 `withTimeoutOrNull`이 안쪽의 기다림을 모두 끊어 줘서 남은 시간을 넘길 필요가 없어요. `runTest`의 가상 시계([[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-11|11장]])로 같은 시각 0, 400, 900ms를 확인했어요.
> ```kotlin src=BudgetedLookup#ask
> /** 코루틴 판. 전체 시간은 바깥에서 한 번만 정해요. null이면 "모름"이에요. */
> suspend fun askWithin(total: Duration, lookup: suspend () -> String?): String? = withTimeoutOrNull(total) {
>     var pause = 100.milliseconds
>     var told = lookup()
>     while (told == null) {
>         delay(pause)
>         pause *= 2
>         told = lookup()
>     }
>     told
> }
> ```
> ```kotlin src=BudgetedLookupTest#test
> @Test fun `1초가 지나면 묻기를 그만둔다`() = runTest {
>     val askedAt = mutableListOf<Long>()
> 
>     val told = askWithin(1.seconds) {
>         askedAt += currentTime          // 가상 시계의 지금
>         delay(300)                      // 300ms 동안 답이 없어요
>         null
>     }
> 
>     assertNull(told)
>     assertEquals(listOf(0L, 400L, 900L), askedAt)
>     assertEquals(1_000, currentTime)
> }
> ```
> ```text out=unit/26-kotlin
> ✓ 1초가 지나면 묻기를 그만둔다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

> [!warning]- 더 깊이: 층마다 세 번씩 다시 하면 27번이 돼요
> 앱, 서비스, 통신 라이브러리가 각각 "세 번까지"를 갖고 있으면 곱해져요. 아픈 서버에 요청이 27배로 몰려요.
> ```java src=BudgetTests#layers
> @Test void 층마다_세_번씩_다시_하면() {
>     int[] arrived = {0};
>     Runnable server = () -> { arrived[0]++; throw new IllegalStateException("답 없음"); };
>     Runnable client = again(server), service = again(client), gateway = again(service);
> 
>     assertThrows(IllegalStateException.class, gateway::run);
>     assertEquals(27, arrived[0]);                               // 3 × 3 × 3
> }
> static Runnable again(Runnable inner) {
>     return () -> {
>         for (int i = 1; ; i++) try { inner.run(); return; }
>             catch (IllegalStateException e) { if (i == 3) throw e; }
>     };
> }
> ```
> 다시 하는 층은 **하나만** 정하고, 나머지는 남은 시간만 전달해요.

### 늦은 답은 그 명령의 줄에만 적어요

포기한 뒤에 답이 올 수 있어요. 그 사이 자전거를 반납하고 다른 사람이 빌렸다면, 같은 B17에 명령이 둘이에요.

![[te-26-4_늦은_답의_자리.svg]]

**코드: 보낸 명령마다 한 줄**

```java src=UnlockBook#book
public void sent(String command, String approval, String bike, long now) {
    lines.put(command, new Line(command, approval, bike, now));
}
/** 늦었더라도 사실이에요. 명령 번호로 제 줄을 찾아 적어요. */
public void opened(String command) {
    lines.get(command).state = State.OPENED;
}
/** 기한이 지나도 모르면 사람에게 넘겨요. 실패로 바꾸지 않아요. */
public void handOver(long now, long limit) {
    for (Line l : lines.values()) {
        boolean late = now - l.sentAt >= limit;
        if (l.state == State.PENDING && late) l.state = State.NEEDS_HUMAN;
    }
}
```

**코드: 두 명령이 있을 때 늦은 답이 옴**

```java src=LateReplyTests#late
@Test void 늦은_답은_그_명령에만_적힌다() {
    var book = new UnlockBook();
    book.sent("D1", "R1", "B17", 0);                // R1의 명령. 답이 없어요
    book.sent("D2", "R2", "B17", 600);  // 반납하고 다른 사람이 빌렸어요

    late(book, "D1", "B17");                        // 이제야 D1의 답이 와요

    assertAll(() -> assertEquals(State.OPENED, book.state("D1"), "R1의 명령"),
            () -> assertEquals(State.PENDING, book.state("D2"), "R2의 명령"));
}
```

끝내 모르는 명령은 사람에게 넘겨요. **실패로 바꾸지는 않아요.** 넘긴 뒤에 온 답도 받아 적어요.

```java src=LateReplyTests#human
@Test void 기한이_지나면_사람에게_넘긴다() {
    var book = new UnlockBook();
    book.sent("D1", "R1", "B17", 0);

    book.handOver(299, 300);
    assertEquals(State.PENDING, book.state("D1"));
    book.handOver(300, 300);
    assertEquals(State.NEEDS_HUMAN, book.state("D1"));

    late(book, "D1", "B17");                        // 넘긴 뒤에 온 답도 사실이에요
    assertEquals(State.OPENED, book.state("D1"));
}
```

시간이 지났다고 "반납됐을 것"이라고 정해서도 안 돼요. 자전거가 어디 있는지는 시계가 알려 주지 않아요.

> [!quote]- 실행 기록 원본: 자전거 번호로 찾는 결함
> ```text out=contract/26-bike
> ✓ 기한이_지나면_사람에게_넘긴다
> ✕ 늦은_답은_그_명령에만_적힌다
>     MultipleFailuresError: Multiple Failures (2 failures)
>     	org.opentest4j.AssertionFailedError: R1의 명령 ==> expected: <OPENED> but was: <PENDING>
>     	org.opentest4j.AssertionFailedError: R2의 명령 ==> expected: <PENDING> but was: <OPENED>
>     at LateReplyTests.java:21
> 발견 2, 성공 1, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

### 테스트를 시험해요: 세 결함을 하나씩 켜요

| 켜는 것 | 실패해야 하는 테스트 |
|---|---|
| `HttpUnlockTests -Dunlock=retry` | 답을 잃은 두 장면과 닿지 않은 장면 |
| `LateReplyTests -Dbook=bike` | 늦은 답은 그 명령에만 |
| `PatientLookup`에서 `left` 대신 300ms를 넘김 | 1초 안에 포기 |

답이 온 장면까지 실패했다면 재시도 때문이 아니라 서버가 뜨지 않은 거예요.

### 무엇을 고를까요

| 답이 없을 때 | 고를 때 | 조심할 것 |
|---|---|---|
| 물어보고, 모르면 모름 | 장치가 중복을 막아 주지 않을 때 | 조회 API가 있어야 해요 |
| 같은 번호로 다시 보내기 | 상대가 그 번호를 **기억하겠다고 약속**했을 때 | 언제까지 기억하는지, 내용이 다르면 어떻게 하는지 확인해요 |
| 사람에게 넘기기 | 물어볼 수도 없을 때, 기한이 지났을 때 | 넘긴 것을 보는 사람이 정말 있어야 해요 |
| 실패로 적기 | 닿지 않은 것이 **확실할** 때만 | "아마 안 갔을 거야"는 안 돼요 |

우리 승인 API는 같은 멱등 키로 다시 보내도 돼요([[TE-1부_테스트가_알려_주는_것#^te-03|03장]]). 서버가 키를 기억하기로 약속했으니까요. 자물쇠와 다른 점은 그 약속 하나예요.

> [!note]- 실험 카드: 답이 없다고 또 연 문
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | D1은 한 번만 보내요 |
> | 잘못될 경우 | 세워 둔 자전거의 문이 다시 열려요 |
> | 실행 범위 | 서비스, 어댑터, 진짜 HTTP. 장치는 모형 |
> | 준비와 행동 | 서버가 문을 움직인 뒤 답을 삼키게 해요 |
> | 기대값의 출처 | 장치에 중복 방지 약속이 없다는 계약 |
> | 오류 신호 | 보낸 횟수 2, 문이 움직인 횟수 2 |
> | 놓칠 수 있는 위험 | 보내기 직전에 우리 앱이 죽어 기록이 없는 것 |
> | 다음 확인 | 보낼 것을 먼저 저장하기 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 답이 없는 것은 닿지 않은 것, 열리고 답을 잃은 것, 조회도 안 되는 것을 구분하지 못해서 실패로 적으면 안 돼요.
2. 효과가 있는 요청은 다시 보내지 않고 결과를 묻는 일만, 모두 합친 시간 안에서 되풀이해요.
3. 늦은 답은 명령 번호로 제 줄에 적고, 기한이 지나도 모르면 모름인 채로 사람에게 넘겨요.

**직접 바꿔 볼 과제**: 장치가 명령 번호를 10분 동안 기억하기로 했다고 약속을 바꿔 보세요. 같은 번호로 다시 보내기, 10분이 지난 뒤 다시 보내기, 같은 번호로 다른 동작 보내기의 기대 결과를 **새 표**로 적으세요. 앞의 네 장면은 고치지 않아요.

**면접 질문**: "외부 결제나 장치 호출이 타임아웃 나면 어떻게 처리하고 어떻게 테스트합니까?" → [[TE_면접_질문#^iv-26|면접 질문 26]]

문제 풀기는 [[TE_연습문제#^ex-26|연습문제 26]].

**다음 장으로 넘어갈 기준**: 가지고 있는 외부 호출 하나를 골라, 답이 없을 때 적을 상태와 모두 합친 시간을 말하면 넘어가요.

### 출처

- [JDK 21 네트워킹 안내](https://docs.oracle.com/en/java/javase/21/core/java-networking.html): 효과가 거듭될 수 있는 요청은 기본으로 자동 재시도하지 않아요.
- 앞에 나온 네 장면의 기대값은 이 책의 계약([[TE_검증_기록과_참고자료#^b01|B01]]부터 [[TE_검증_기록과_참고자료#^b04|B04]])이에요.
- 직접 실행: `study.ch26`. **증거의 수준**: 한 컴퓨터 안의 실제 HTTP. 시간 예산은 가짜 시계로 확인했고, 장치는 모형이에요.

---

## 27장. 이벤트가 문법상 맞아도 소비자가 틀릴 수 있을까? ^te-27

### 먼저 답부터

**그럴 수 있어요. JSON이 읽혔다는 것은 모양이 맞다는 뜻일 뿐이에요. 같은 이벤트인지, 같은 보상인지, 단위가 맞는지는 받는 쪽이 따로 확인해야 해요.**

![[te-27-1_네_번_온_이벤트.svg]]

- **이벤트 번호**는 "이 소식을 전에 받았나", **업무 키**는 "이 보상을 이미 줬나"를 알려 줘요.
- 번호는 같은데 내용이 다르면 **고르지 말고 따로 적어요.**
- 보내는 쪽과 받는 쪽이 **같은 예시 파일**로 시험해요.

### 어떤 일이 있었나요

> 반납하면 200점을 주는 이벤트를 받아요. 같은 이벤트가 두 번 올 수 있다고 해서 이벤트 번호로 걸렀고, 테스트도 있었어요. 어느 날 반납 서비스가 재시작하면서 같은 반납을 **새 번호**로 다시 보냈어요. 수천 명이 400점을 받았어요.

이 장을 마치면 이벤트를 받는 코드를 보고 어떤 중복을 막고 어떤 중복을 못 막는지 말할 수 있어요. 멱등 키([[TE-1부_테스트가_알려_주는_것#^te-03|03장]])와 소비자 계약([[TE-7부_외부_API와_메시지_계약#^te-25|25장]])을 알면 돼요.

### 지킬 약속: 보상은 대여마다 한 번이에요

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 대여 R1의 반납 보상 이벤트. E1·200점, E1·200점, E2·200점, E1·900점 |
| 처음 상태 | U1의 지갑은 1,000점, 받은 이벤트 없음 |
| 일어나는 일 | 차례로 받아 지갑에 더함 |
| 기대 결과 | 1,200점. 받은 기록 2건, 지급 1건, 충돌 1건 |
| 있으면 안 되는 일 | 1,400점, 조용히 버려진 충돌 |

이벤트는 늦게 와도, 두 번 와도, 순서가 바뀌어 와도 이상하지 않은 소식이에요. 왜 그런지는 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-30|30장]]과 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]]에서 실제 Kafka로 봐요. 이 장은 **받은 다음의 판단**만 봐요.

### 이벤트 번호만 보면 새 번호로 온 같은 보상을 또 줘요

**코드: 결함. 키를 하나만 봐요**

```java src=OneKeyDesk#wrong
public Told receive(RewardEvent e) {
    // 결함: 하나로 둘을 대신해요
    String key = byEvent ? e.eventId() : e.rideId() + e.rule();
    if (!seen.add(key)) return byEvent ? Told.SAME_EVENT : Told.SAME_WORK;
    pay(e);
    return Told.GRANTED;
}
```

#### 실행 직전: 같은 E1을 두 번 보내는 테스트는 이 결함을 잡을까요?

**코드: D01 · 네 번 보내요**

```java src=RewardEventTests#d01
static final List<RewardEvent> FOUR = List.of(
        event("E1", 200), event("E1", 200), event("E2", 200), event("E1", 900));

@Test void 네_번_와도_점수는_한_번_는다() {
    var receive = underTest();

    var told = FOUR.stream().map(receive).toList();

    assertAll(() -> assertEquals(1_200, Seed.points(jdbc), "점수"),
            () -> assertEquals(
                    List.of(GRANTED, SAME_EVENT, SAME_WORK, CONFLICT), told));
}
@Test void 장부에도_알맞게_남는다() {
    FOUR.forEach(desk::receive);

    assertEquals(2, count("inbox"), "받은 이벤트");
    assertEquals(1, count("reward_grant"), "지급");
    assertEquals(1, count("event_conflict"), "사람이 볼 충돌");
}
```

#### 실행 직후: 앞의 두 번까지는 맞았어요

```text out=backend/27-event lines=3-4
    	org.opentest4j.AssertionFailedError: 점수 ==> expected: <1200> but was: <1400>
    	org.opentest4j.AssertionFailedError: expected: <[GRANTED, SAME_EVENT, SAME_WORK, CONFLICT]> but was: <[GRANTED, SAME_EVENT, GRANTED, SAME_EVENT]>
```

이벤트 번호만 보는 결함도 E1을 두 번 받을 때까지는 `GRANTED, SAME_EVENT`로 맞게 답했어요. **E1만 두 번 보내는 테스트는 통과해요.** 번호만 다른 E2에서 200점을 더 줬어요.

![[te-27-2_키가_하나면.svg]]

업무 키만 보는 결함은 점수가 맞아요. 대신 내용이 900점으로 바뀐 E1을 "이미 준 보상"으로 넘겨서, 보내는 쪽에 **결함이 있다는 신호가 사라져요.**

> [!quote]- 실행 기록 원본: 두 키, 이벤트 번호만, 업무 키만
> ```text out=backend/27-d01
> ✓ 네_번_와도_점수는_한_번_는다
> ✓ 장부에도_알맞게_남는다
> ✓ 규칙의_판이_달라도_보상은_한_번이다
> 발견 3, 성공 3, 실패 0, 건너뜀 0
> 종료 코드 0
> ```
> ```text out=backend/27-event
> ✕ 네_번_와도_점수는_한_번_는다
>     MultipleFailuresError: Multiple Failures (2 failures)
>     	org.opentest4j.AssertionFailedError: 점수 ==> expected: <1200> but was: <1400>
>     	org.opentest4j.AssertionFailedError: expected: <[GRANTED, SAME_EVENT, SAME_WORK, CONFLICT]> but was: <[GRANTED, SAME_EVENT, GRANTED, SAME_EVENT]>
>     at RewardEventTests.java:36
> ✓ 장부에도_알맞게_남는다
> ✓ 규칙의_판이_달라도_보상은_한_번이다
> 발견 3, 성공 2, 실패 1, 건너뜀 0
> 종료 코드 1
> ```
> ```text out=backend/27-work
> ✕ 네_번_와도_점수는_한_번_는다
>     MultipleFailuresError: Multiple Failures (1 failure)
>     	org.opentest4j.AssertionFailedError: expected: <[GRANTED, SAME_EVENT, SAME_WORK, CONFLICT]> but was: <[GRANTED, SAME_WORK, SAME_WORK, SAME_WORK]>
>     at RewardEventTests.java:36
> ✓ 장부에도_알맞게_남는다
> ✓ 규칙의_판이_달라도_보상은_한_번이다
> 발견 3, 성공 2, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

### 두 키를 서로 다른 표에 적어요

| 표 | 유일해야 하는 것 | 막아 주는 일 |
|---|---|---|
| 받은 기록 `inbox` | 지역, 받는 쪽 이름, 이벤트 번호 | 같은 소식을 다시 처리하기 |
| 지급 원장 `reward_grant` | 지역, 대여, 규칙 | 같은 보상을 다시 주기 |
| 충돌 `event_conflict` | 없음 | 무엇이 달랐는지 사라지기 |

받는 쪽 이름이 들어가는 까닭은, 같은 이벤트를 보상과 알림이 **각자 한 번씩** 처리해야 하기 때문이에요.

> [!quote]- 코드 원본: 받아서 판정하는 `RewardDesk.receive`
> ```java src=RewardDesk#receive
> @Transactional
> public Told receive(RewardEvent e) {
>     var before = jdbc.sql("SELECT meaning FROM inbox WHERE tenant_id = ? AND consumer_name = ? AND event_id = ?")
>             .params(e.tenant(), ME, e.eventId()).query(String.class).optional();
>     if (before.isPresent()) {
>         // 같은 것이 다시 왔어요
>         if (before.get().equals(e.meaning())) return Told.SAME_EVENT;
>         jdbc.sql("INSERT INTO event_conflict VALUES (?, ?, ?, ?)")
>                 .params(e.tenant(), e.eventId(), before.get(), e.meaning()).update();
>         return Told.CONFLICT;  // 번호만 같고 내용이 달라요
>     }
>     jdbc.sql("INSERT INTO inbox VALUES (?, ?, ?, ?)").params(e.tenant(), ME, e.eventId(), e.meaning()).update();
> 
>     boolean paid = jdbc.sql("SELECT COUNT(*) FROM reward_grant WHERE tenant_id = ? AND ride_id = ? AND rule_code = ?")
>             .params(e.tenant(), e.rideId(), e.rule()).query(Integer.class).single() > 0;
>     if (paid) return Told.SAME_WORK;  // 이벤트는 새것, 보상은 이미 준 것
>     jdbc.sql("INSERT INTO reward_grant VALUES (?, ?, ?, ?, ?)")
>             .params(e.tenant(), e.rideId(), e.rule(), e.rider(), e.points()).update();
>     jdbc.sql("UPDATE wallet SET points = points + ?, version_no = version_no + 1 WHERE tenant_id = ? AND rider_id = ?")
>             .params(e.points(), e.tenant(), e.rider()).update();
>     return Told.GRANTED;
> }
> ```

세 가지를 한 트랜잭션에 넣어요. 지갑만 바뀌고 받은 기록이 없으면 다시 왔을 때 또 줘요. 내용이 같은지는 글자 그대로가 아니라 **뜻**으로 비교해요. 필드의 순서만 달라진 것은 충돌이 아니에요.

```java src=RewardEvent#meaning
/** 뜻이 같은지 비교할 글자. 필드의 순서가 달라도 뜻은 같아요. */
public String meaning() {
    return String.join("|", tenant, rideId, rider, rule, String.valueOf(points));
}
```

**정확히 말하면** 이 코드는 "조회하고 없으면 저장"이라 두 개가 정확히 동시에 오면 둘 다 없다고 볼 수 있어요. 그때는 표의 유일 제약이 하나를 거절해요. 그 장면은 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-28|28장]]과 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]]에서 시험해요.

> [!warning]- 더 깊이: 규칙의 판을 업무 키에 넣으면 또 줘요
> 보상 규칙이 200점에서 300점으로 바뀌었다고 규칙 이름을 `RETURN@2`로 적어 보내면, 업무 키가 달라져 같은 대여에 둘 다 줘요.
> ```java src=RewardEventTests#version
> /** 결함: 규칙의 판을 업무 키에 넣어 보내요. */
> @Test void 규칙의_판이_달라도_보상은_한_번이다() {
>     desk.receive(new RewardEvent("E1", 1, "A", "R1", "U1", "RETURN" + mark(1), 200));
>     desk.receive(new RewardEvent("E2", 1, "A", "R1", "U1", "RETURN" + mark(2), 300));
> 
>     assertEquals(1_200, Seed.points(jdbc));
> }
> static String mark(int version) { return Boolean.getBoolean("version") ? "@" + version : ""; }
> ```
> ```text out=backend/27-version lines=3-4
> ✕ 규칙의_판이_달라도_보상은_한_번이다
>     AssertionFailedError: expected: <1200> but was: <1500>
> ```
> 규칙의 판은 왜 200점이었는지 나중에 설명하는 데 필요해요. 이벤트와 원장의 **일반 칸**에 적고, 유일 제약에는 넣지 않아요.

### 읽혔다고 맞는 이벤트는 아니에요

Jackson은 JSON과 자바 객체를 서로 바꿔 주는 라이브러리예요. 스프링 부트 4는 Jackson 3을 써요. 점수가 이상한 네 가지 JSON을 확인 없이 읽어 봤어요.

![[te-27-3_읽기만_해도_되나.svg]]

- Jackson 2의 기본 설정은 **없는 점수를 0점**으로 읽어요. 예외도 없이 보상이 사라져요.
- 두 버전 모두 글자 `"200"`을 받아 주고 200.5의 **0.5를 버려요.**
- 모르는 필드는 반대로, 받아 주는 편이 나아요. 보내는 쪽이 필드를 더할 때마다 멈추면 안 되니까요.

그래서 받는 쪽이 정말 쓰는 필드만 직접 확인해요.

**코드: 쓰는 필드만 확인하며 읽기**

```java src=RewardReader#read
public RewardEvent read(String text) {
    JsonNode n = parse(text);
    int schema = number(n, "schema");
    // 짐작하지 않아요
    if (schema != 1) throw new BadEvent("모르는 버전 " + schema);
    int points = number(n, "points");
    if (points < 1 || points > 1_000)               // 단위가 바뀌면 여기서 걸려요
        throw new BadEvent("points: 범위 밖 " + points);
    return new RewardEvent(text(n, "eventId"), schema, text(n, "tenant"),
            text(n, "rideId"), text(n, "rider"), text(n, "rule"), points);
}
private static int number(JsonNode n, String name) {
    if (!n.path(name).isInt()) throw new BadEvent(name + ": 정수가 아님");
    return n.get(name).intValue();
}
```

**코드: 예시를 한 곳씩 바꿔 넣기**

```java src=ReadingTests#changed
@ParameterizedTest(name = "{0}")
@CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
        점수가 없음       | "points": 200 | "point": 200    | points: 정수가 아님
        점수가 글자       | "points": 200 | "points": "200" | points: 정수가 아님
        점수가 소수       | "points": 200 | "points": 200.5 | points: 정수가 아님
        받을 사람이 없음  | "rider": "U1" | "rider": null   | rider: 없음
        단위가 바뀜       | "points": 200 | "points": 2000  | points: 범위 밖 2000
        모르는 버전       | "schema": 1   | "schema": 2     | 모르는 버전 2
        """)
void 계약을_어기면_거절한다(String why, String from, String to, String reason)
        throws Exception {
    String changed = sample().replace(from, to);
    assertNotEquals(sample(), changed);             // 정말 바뀌었는지 먼저 봐요
    var bad = assertThrows(BadEvent.class, () -> reader.read(changed));
    assertEquals(reason, bad.getMessage());
}
```

범위 확인은 **단위가 바뀐 것**을 잡으려고 넣었어요. 보내는 쪽이 0.1점 단위로 바꿔 2000을 보내면 모양은 완벽해요. 필드 이름을 `points`, `amountWon`처럼 단위가 드러나게 짓고, 있을 수 없는 값은 거절해요. 그래도 200이 20으로 줄어든 것은 못 잡아요.

> [!quote]- 실행 기록 원본: 이벤트 읽기
> ```text out=contract/27-jackson
> Jackson 2.19.0 / Jackson 3.1.8
> 점수가 없음: 0점으로 읽음 / 거절
> 점수가 글자: 200점으로 읽음 / 200점으로 읽음
> 점수가 소수: 200점으로 읽음 / 200점으로 읽음
> 모르는 필드: 거절 / 200점으로 읽음
> ```
> ```text out=backend/27-reading
> ✓ 모르는_필드는_무시한다
> ✓ 예시_파일을_읽는다
> ✓ 계약을_어기면_거절한다(String, String, String, String) > "점수가 없음"
> ✓ 계약을_어기면_거절한다(String, String, String, String) > "점수가 글자"
> ✓ 계약을_어기면_거절한다(String, String, String, String) > "점수가 소수"
> ✓ 계약을_어기면_거절한다(String, String, String, String) > "받을 사람이 없음"
> ✓ 계약을_어기면_거절한다(String, String, String, String) > "단위가 바뀜"
> ✓ 계약을_어기면_거절한다(String, String, String, String) > "모르는 버전"
> 발견 8, 성공 8, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

> [!example]- Kotlin: 널이 될 수 없는 타입도 0점을 막지 못할 때가 있어요
> `points: Int`는 null을 담을 수 없으니 안전해 보여요. 그런데 Jackson 2의 Kotlin 모듈은 빠진 숫자를 **0으로 채웠어요.** Jackson 3은 거절했어요.
> ```kotlin src=KotlinReadingTest#kotlin
> data class Loose(val eventId: String, val points: Int)
> data class Strict(val eventId: String, val points: Int?) {
>     init { requireNotNull(points) { "points가 없음" } }
> }
> ```
> ```text out=backend/27-kotlin lines=1-3
> 점수 없음, Loose: Jackson 2 Loose(eventId=E1, points=0) / Jackson 3 거절
> 점수 없음, Strict: Jackson 2 거절 / Jackson 3 거절
> 번호 없음, Loose: Jackson 2 거절 / Jackson 3 거절
> ```
> 두 버전을 섞어 쓰는 동안에는 `Int?`로 받고 `requireNotNull`로 확인하면 어느 쪽에서도 0점이 되지 않아요.

### 보내는 쪽도 같은 예시 파일로 시험해요

받는 쪽 테스트만 있으면, 보내는 쪽이 이름을 바꿔도 양쪽 모두 초록색이에요. 예시 파일 하나를 함께 써요.

**예시 파일: 양쪽 저장소가 함께 가진 것**

```json src=ride-returned.v1.json
{
  "eventId": "E1",
  "schema": 1,
  "tenant": "A",
  "rideId": "R1",
  "rider": "U1",
  "rule": "RETURN",
  "points": 200
}
```

**코드: 보내는 쪽의 시험**

```java src=WritingTests#same
@Test void 예시_파일과_같은_JSON을_보낸다() throws Exception {
    var e = new RewardEvent("E1", 1, "A", "R1", "U1", "RETURN", 200);
    assertEquals(json.readTree(ReadingTests.sample()), json.readTree(write(e)));
}
```

보내는 쪽이 `points`를 `point`로 바꾸면 **보내는 쪽의 테스트가** 실패해요. 이벤트가 나가기 전에요. 파일 이름에 붙은 `v1`은 모양의 버전이에요. 모양을 바꾸면 `v2` 파일을 더하고 `v1`은 지우지 않아요. 아직 안 읽힌 옛 이벤트가 남아 있을 수 있어요.

> [!quote]- 실행 기록 원본: 보내는 쪽의 이름이 바뀐 결함
> ```text out=backend/27-renamed
> ✕ 예시_파일과_같은_JSON을_보낸다
>     AssertionFailedError: expected: <{"eventId":"E1","schema":1,"tenant":"A","rideId":"R1","rider":"U1","rule":"RETURN","points":200}> but was: <{"eventId":"E1","schema":1,"tenant":"A","rideId":"R1","rider":"U1","rule":"RETURN","point":200}>
>     at WritingTests.java:16
> 발견 1, 성공 0, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

### 테스트를 시험해요: 키를 하나씩 빼 봐요

`-Dreward=event`와 `-Dreward=work`로 돌려요. 점수만 보는 테스트라면 업무 키만 보는 결함은 **초록색**이에요. 판정 네 개를 함께 확인해야 빨간색이 돼요.

`BadEvent`가 모든 테스트에서 나온다면 결함을 잡은 것이 아니라 예시 파일을 못 읽은 거예요. 글자를 바꿔 넣는 테스트는 정말 바뀌었는지도 확인해요. `assertNotEquals`가 그 줄이에요.

### 무엇을 고를까요

| 방법 | 고를 때 | 조심할 것 |
|---|---|---|
| 이벤트 번호로 거르기 | 다시 해도 결과가 같은 일(상태 덮어쓰기) | 새 번호로 온 같은 일을 못 막아요 |
| 업무 키로 거르기 | 돈과 점수처럼 더하는 일 | 바뀐 내용을 못 알아봐요 |
| 둘 다 | 더하는 일이면서 사고를 찾아내야 할 때 | 표가 둘이고, 한 트랜잭션이어야 해요 |
| 스키마 저장소 | 이벤트 종류와 팀이 많을 때 | 모양만 지켜 줘요. 단위와 뜻은 그대로 우리 몫이에요 |

> [!note]- 실험 카드: 새 번호로 온 같은 보상
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 대여 R1의 반납 보상은 한 번이에요 |
> | 잘못될 경우 | 수천 명에게 두 번 줘요 |
> | 실행 범위 | 보상 서비스와 실제 MySQL. 브로커는 없음 |
> | 준비와 행동 | 지갑을 1,000점으로 놓고 E1, E1, E2, 바뀐 E1을 차례로 넣어요 |
> | 기대값의 출처 | 보상은 대여마다 한 번이라는 요구 |
> | 오류 신호 | 1,400점, 판정 `GRANTED`가 두 번 |
> | 놓칠 수 있는 위험 | 동시에 두 개가 오는 것, 처리 중에 앱이 죽는 것 |
> | 다음 확인 | 진짜 Kafka와 재시작 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 이벤트 번호는 같은 소식을, 업무 키는 같은 보상을 알아봐서 하나로 다른 하나를 대신할 수 없어요.
2. 번호가 같고 뜻이 다르면 어느 쪽도 고르지 않고 충돌로 남겨 사람이 보게 해요.
3. 읽기에 성공한 것은 모양이 맞다는 뜻뿐이라 필요한 필드, 버전, 범위를 직접 확인해요.

**직접 바꿔 볼 과제**: 새 번호 E3이 같은 대여 R1의 보상을 **300점**이라고 말하면 지금 코드는 무엇이라고 답하나요? 그 답이 마음에 드나요?

**면접 질문**: "메시지가 중복으로 올 수 있을 때 소비자를 어떻게 만들고 테스트합니까?" → [[TE_면접_질문#^iv-27|면접 질문 27]]

문제 풀기는 [[TE_연습문제#^ex-27|연습문제 27]].

**다음 장으로 넘어갈 기준**: 가지고 있는 이벤트나 웹훅 하나를 골라 이벤트 번호와 업무 키를 각각 적으면 넘어가요.

### 출처

- [Jackson 3으로 옮기기](https://github.com/FasterXML/jackson/blob/main/jackson3/MIGRATING_TO_JACKSON_3.md): 없는 기본형 값은 거절하고 모르는 필드는 무시하는 쪽으로 기본값이 바뀌었어요.
- D01의 데이터와 기대값은 이 책의 계약([[TE_검증_기록과_참고자료#^d01|D01]])이에요.
- 직접 실행: `bike.ch27`(MySQL 8.4), `study.ch27`(Jackson 2.19.0과 3.1.8). **증거의 수준**: 실제 DB, 메서드를 직접 부름. 브로커의 재전달은 아직 아니에요.

---
