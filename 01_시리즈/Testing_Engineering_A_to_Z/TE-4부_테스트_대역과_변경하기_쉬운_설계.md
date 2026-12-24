---
tags: [java, kotlin]
---
# 4부. 테스트 대역과 변경하기 쉬운 설계 ^part-4

이전: [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기|3부]] · [[TE_학습_로드맵|학습 로드맵]] · 다음: [[TE-5부_Spring에서_HTTP_요청을_검증하는_법|5부]]

> [!abstract] 4부에서 할 수 있게 되는 일
> 지금까지는 값을 넣으면 값이 나오는 코드였어요. 이제 **밖으로 명령을 보내는 코드**를 다뤄요. 진짜 장치 없이 어디까지 믿을 수 있는지, 무엇을 검사해야 결함은 잡고 정리는 방해하지 않는지, 시험하기 어려운 코드와 이미 돌고 있는 코드를 어떻게 바꾸는지를 배워요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12\|12장]] | DB나 외부 장치 없이 어디까지 믿을 수 있을까? | 대역의 역할을 구분하고, 진짜와 같은 검사를 돌려요 |
| [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-13\|13장]] | Mockito의 verify는 언제 필요한가? | 중복 명령은 잡고 코드 정리에는 안 깨지는 검사를 써요 |
| [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-14\|14장]] | 테스트가 어려운 코드는 어떻게 나눌까? | 시간·정책·저장·외부 명령을 나누고 세 걸음으로 고쳐요 |
| [[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-15\|15장]] | 이미 운영 중인 코드를 안전하게 고치려면? | 지금 동작을 적어 두고, 틀린 줄만 골라 고쳐요 |

---

## 12장. DB나 외부 장치 없이 어디까지 믿을 수 있을까? ^te-12

### 먼저 답부터

**대역이 진짜와 같은 검사를 통과한 만큼만 믿을 수 있어요.**

![[te-12-1_같은_약속_두_구현.svg]]

- **대역**은 진짜 대신 끼우는 가짜예요. 진짜로는 만들기 어려운 상황을 마음대로 만들어요.
- 답만 확인하면 자물쇠를 **두 번 연 것**도 통과해요. 무엇을 몇 번 보냈는지도 봐요.
- 대역이 진짜보다 너그러우면 테스트가 초록색이어도 운영에서 깨져요.

### 어떤 일이 있었나요

> 자전거를 빌리면 서버가 자물쇠 장치에 "열어"라고 보내요. 어느 날 응답이 오지 않았어요. 서버는 실패한 줄 알고 한 번 더 보냈고, 자물쇠는 두 번 움직였어요. 테스트는 "열림이 돌아오는가"만 확인해서 초록색이었어요. 진짜 장치로 시험하고 싶어도 **응답만 사라지는 상황**을 만들 방법이 없었어요.

이 장을 마치면 대역의 역할을 구분하고, 진짜와 어긋난 대역을 찾는 검사를 쓸 수 있어요. 테스트마다 새 객체가 생긴다는 것([[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-09|09장]])을 알면 돼요.

### 지킬 약속: 모르면 다시 보내지 않아요

이 장치는 같은 명령을 두 번 받으면 두 번 움직여요. 그래서 이렇게 정해요.

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 명령 번호 D1 |
| 처음 상태 | 장치가 아직 아무 명령도 받지 않음 |
| 일어나는 일 | D1을 한 번 보내요. 응답이 없으면 **같은 번호로** 결과를 한 번 물어요 |
| 기대 결과 | 열린 것을 확인하면 **열림**(`OPENED`), 확인하지 못하면 **모름**(`PENDING`) |
| 있으면 안 되는 일 | 모르는 채로 다시 보내기 |

**모름은 "안 열렸다"가 아니에요.** 아래 네 장면에서 마지막 둘은 우리의 답이 같지만, 하나는 이미 열렸고 하나는 도착조차 하지 않았어요.

![[te-12-2_네_장면.svg]]

**코드: 약속을 지키는 구현**

```java src=Unlocker#unlocker
/** 한 번만 보내요. 응답을 잃으면 같은 번호로 물어보고, 그래도 모르면 모른다고 답해요. */
public class Unlocker {
    private final Device device;

    public Unlocker(Device device) { this.device = device; }

    public Result open(String command) {
        try {
            device.send(command);
            return Result.OPENED;
        } catch (TimeoutException noReply) {
            return device.lookup(command);
        }
    }
}
```

> [!quote]- 코드 원본: 장치에게 할 수 있는 일
> ```java src=Device#device
> /** 자물쇠 장치에게 할 수 있는 일은 둘뿐이에요. 장치 안에서 정말 열렸는지는 여기로 알 수 없어요. */
> public interface Device {
>     // 응답이 없으면 TimeoutException
>     void send(String command) throws TimeoutException;
>     Result lookup(String command);  // 그 명령의 결과를 물어요
> }
> ```
> 장치 안에서 정말 몇 번 움직였는지를 묻는 메서드는 일부러 두지 않았어요. 있으면 우리 코드가 그 답을 보고 갈라지는데, 진짜 장치에는 그런 것이 없어요.

### 답만 보면 두 번 연 것을 놓쳐요

#### 실행 직전: 응답이 없으면 한 번 더 보내는 구현은 몇 장면에서 걸릴까요?

**코드: 틀린 구현**

```java src=UnlockerUnderTest#retry
static Result blindRetry(Device device, String command) {
    try {
        device.send(command);
        return Result.OPENED;
    } catch (TimeoutException noReply) {
        try {
            device.send(command);  // 도착했는지 모르는 채로 한 번 더 보내요
            return Result.OPENED;
        } catch (TimeoutException again) {
            return device.lookup(command);
        }
    }
}
```

**코드: 네 장면의 테스트**

```java src=UnlockTests#four
@Test void 응답이_오면_열림이다() {
    check(Scene.ACK, Result.OPENED, 1, List.of());
}
@Test void 응답을_잃어도_기록을_찾으면_열림이다() {
    check(Scene.LOST_KNOWN, Result.OPENED, 1, List.of("D1"));
}
@Test void 움직였지만_확인하지_못하면_모름이다() {
    check(Scene.LOST_UNKNOWN, Result.PENDING, 1, List.of("D1"));
}
@Test void 도착하지_않아도_모름이다() {
    check(Scene.NOT_DELIVERED, Result.PENDING, 0, List.of("D1"));
}
```

네 테스트가 함께 쓰는 확인이에요. **답과 함께 보낸 명령, 물어본 명령, 움직인 횟수**를 한꺼번에 물어요.

```java src=UnlockTests#check
void check(Scene scene, Result expected, int effects, List<String> asked) {
    FakeDevice device = new FakeDevice(scene);                  // 매번 새 장치

    Result actual = UnlockerUnderTest.open(device, "D1");

    assertAll(() -> assertEquals(expected, actual, "돌려준 답"),
            () -> assertEquals(List.of("D1"), device.sent, "보낸 명령"),
            () -> assertEquals(asked, device.asked, "물어본 명령"),
            () -> assertEquals(effects, device.effects, "움직인 횟수"));
}
```

#### 실행 직후: 답만 본 테스트는 네 장면 모두 통과해요

![[te-12-4_답만_보면.svg]]

도착하지 않은 장면이 특히 중요해요. 움직인 횟수는 0번이라 **결과만 보면 아무 문제가 없어요.** 그래도 두 번 보냈으니 약속을 어겼고, 다음에는 둘 다 도착할 수 있어요.

> [!quote]- 실행 기록 원본: 맞는 구현과 다시 보내는 구현
> `./show study.ch12.UnlockTests`
> ```text out=unit/12-right
> ✓ 응답이_오면_열림이다
> ✓ 도착하지_않아도_모름이다
> ✓ 움직였지만_확인하지_못하면_모름이다
> ✓ 응답을_잃어도_기록을_찾으면_열림이다
> 발견 4, 성공 4, 실패 0, 건너뜀 0
> 종료 코드 0
> ```
> `./show study.ch12.UnlockTests -Dunlock=retry`
> ```text out=unit/12-retry
> ✓ 응답이_오면_열림이다
> ✕ 도착하지_않아도_모름이다
>     MultipleFailuresError: Multiple Failures (1 failure)
>     	org.opentest4j.AssertionFailedError: 보낸 명령 ==> expected: <[D1]> but was: <[D1, D1]>
>     at UnlockTests.java:36
> ✕ 움직였지만_확인하지_못하면_모름이다
>     MultipleFailuresError: Multiple Failures (2 failures)
>     	org.opentest4j.AssertionFailedError: 보낸 명령 ==> expected: <[D1]> but was: <[D1, D1]>
>     	org.opentest4j.AssertionFailedError: 움직인 횟수 ==> expected: <1> but was: <2>
>     at UnlockTests.java:36
> ✕ 응답을_잃어도_기록을_찾으면_열림이다
>     MultipleFailuresError: Multiple Failures (2 failures)
>     	org.opentest4j.AssertionFailedError: 보낸 명령 ==> expected: <[D1]> but was: <[D1, D1]>
>     	org.opentest4j.AssertionFailedError: 움직인 횟수 ==> expected: <1> but was: <2>
>     at UnlockTests.java:36
> 발견 4, 성공 1, 실패 3, 건너뜀 0
> 종료 코드 1
> ```
> 기록을 찾은 장면을 답만 보고 확인하면 이렇게 통과해요.
> ```java src=OnlyAnswerTests#answer
> @Test void 응답을_잃어도_기록을_찾으면_열림이다() {
>     var device = new FakeDevice(Scene.LOST_KNOWN);
> 
>     // 답만 물어요
>     assertEquals(Result.OPENED, UnlockerUnderTest.open(device, "D1"));
> }
> ```
> ```text out=unit/12-answer
> ✓ 응답을_잃어도_기록을_찾으면_열림이다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

### 대역은 다섯 가지 역할로 나눠 불러요

앞의 테스트가 쓴 `FakeDevice` 하나 안에 역할 셋이 들어 있어요.

![[te-12-3_한_객체의_세_역할.svg]]

| 역할 | 하는 일 | 자물쇠 예 |
|---|---|---|
| **더미**(Dummy) | 자리만 채워요. 불리지 않아요 | 요금 계산만 시험할 때 생성자에 넣는 장치 |
| **스텁**(Stub) | 정해 둔 답을 줘요 | "응답 없음"을 던지는 `send` |
| **스파이**(Spy) | 부른 것을 적어 둬요 | 보낸 명령 목록 `sent` |
| **목**(Mock) | 와야 할 호출을 미리 정하고, 다르면 실패시켜요 | "D1이 정확히 한 번 와야 해요" |
| **페이크**(Fake) | 간단하지만 **진짜로 동작**해요 | 받은 번호를 기억하는 메모리 장치 |

**정확히 말하면** 이 이름은 클래스의 종류가 아니라 **그 테스트에서 맡은 역할**이에요. Mockito의 `mock()`으로 만든 객체도 답만 정해 주면 스텁이고, `verify`로 확인하면 스파이나 목의 역할을 해요. 이름을 맞히는 것보다 "이 테스트는 대역의 무엇을 믿고 있나"를 말할 수 있으면 돼요.

> [!quote]- 코드 원본: FakeDevice.java
> ```java src=FakeDevice#fake
> private final Scene scene;
> // 스파이: 무엇을 보냈나 적어요
> public final List<String> sent = new ArrayList<>();
> // 스파이: 무엇을 물었나 적어요
> public final List<String> asked = new ArrayList<>();
> public int effects;  // 페이크: 장치가 정말 움직인 횟수
> 
> public FakeDevice(Scene scene) { this.scene = scene; }
> 
> @Override public void send(String command) throws TimeoutException {
>     sent.add(command);
>     if (scene != Scene.NOT_DELIVERED) effects++;
>     // 스텁: 정해 둔 답
>     if (scene != Scene.ACK) throw new TimeoutException("응답 없음");
> }
> 
> @Override public Result lookup(String command) {
>     asked.add(command);
>     boolean found = scene == Scene.LOST_KNOWN && sent.contains(command);
>     return found ? Result.OPENED : Result.PENDING;           // 스텁: 정해 둔 답
> }
> ```

### 대역과 진짜에 같은 검사를 돌려요

대역은 우리가 만들어서 **우리의 오해까지 그대로** 담아요. 그래서 약속을 테스트로 적고, 만드는 방법만 바꿔 양쪽에 돌려요. 이것을 **계약 검사**라고 불러요.

**코드: 약속 둘**

```java src=DeviceContract#contract
/** 대역이든 진짜 어댑터든 똑같이 지켜야 하는 약속이에요. 만드는 방법만 각자 채워요. */
public abstract class DeviceContract {
    protected abstract Device device();

    @Test void 보낸_명령은_열림으로_찾아진다() throws Exception {
        Device device = device();
        device.send("D1");
        assertEquals(Result.OPENED, device.lookup("D1"));
    }
    @Test void 보내지_않은_명령은_모름이다() throws Exception {
        Device device = device();
        device.send("D1");
        assertEquals(Result.PENDING, device.lookup("D2"));
    }
}
```

**코드: 메모리 대역과 HTTP 어댑터에 각각**

```java src=ContractTest#run
@Nested class 메모리_대역 extends DeviceContract {
    @Override protected Device device() { return new MemoryDevice(); }
}

@Nested class HTTP_어댑터 extends DeviceContract {
    DeviceServer server = new DeviceServer(true, "commandId");
    @Override protected Device device() {
        return new HttpDevice(server.uri(), Duration.ofSeconds(1));
    }
    @AfterEach void stop() { server.close(); }
}
```

`abstract` 클래스의 `@Test`는 물려받은 클래스마다 돌아요. 약속 둘이 구현 둘에서 돌아 **네 건**이 돼요. 바깥세상과 이야기하는 코드를 우리 인터페이스에 맞춰 끼우는 `HttpDevice` 같은 클래스를 **어댑터**라고 해요.

> [!quote]- 실행 기록 원본: 네 건과 어댑터의 코드
> ```text out=unit/12-contract
> ✓ 메모리_대역 > 보낸_명령은_열림으로_찾아진다
> ✓ 메모리_대역 > 보내지_않은_명령은_모름이다
> ✓ HTTP_어댑터 > 보낸_명령은_열림으로_찾아진다
> ✓ HTTP_어댑터 > 보내지_않은_명령은_모름이다
> 발견 4, 성공 4, 실패 0, 건너뜀 0
> 종료 코드 0
> ```
> ```java src=HttpDevice#http
> @Override public void send(String command) throws TimeoutException {
>     var body = BodyPublishers.ofString("{\"commandId\":\"" + command + "\",\"action\":\"OPEN\"}");
>     var reply = call(request("/commands").header("Content-Type", "application/json").POST(body));
>     if (reply.statusCode() != 200)
>         throw new IllegalStateException("장치가 거절했어요: " + reply.statusCode() + " " + reply.body());
> }
> 
> @Override public Result lookup(String command) {
>     try {
>         var reply = call(request("/commands/" + command).GET());
>         return reply.statusCode() == 200 && reply.body().contains("\"OPENED\"") ? Result.OPENED : Result.PENDING;
>     } catch (TimeoutException noReply) {
>         return Result.PENDING;  // 물어봐도 답이 없으면 여전히 몰라요
>     }
> }
> ```

### 틀린 대역은 같은 검사가 잡아요

![[te-12-5_틀린_대역_셋.svg]]

셋 다 진짜보다 **너그러워요.** 너그러운 대역을 쓴 테스트는 우리 코드가 틀려도 초록색이에요.

| 틀린 대역 | 운영에서 생기는 일 |
|---|---|
| 무엇을 물어도 열림 | 엉뚱한 번호로 물어도 모두 열린 줄 알아요 |
| 아무 JSON이나 받는 스텁 | 첫 요청부터 `400 command_id is required`로 거절돼요 |
| 중복을 받아 주는 저장소 | 진짜 DB는 유일 제약으로 거절하는데, 그 예외를 다루는 코드가 없어요 |

필드 이름은 **우리가 만든 서버로도 완전히 믿을 수 없어요.** 문서를 잘못 읽었다면 서버도 똑같이 틀려요. 상대가 준 명세나 진짜 장치의 응답으로 확인해야 하고, 그 방법은 [[TE-7부_외부_API와_메시지_계약#^te-25|25장]]에서 다뤄요.

> [!quote]- 코드와 실행 기록 원본: WrongFakeTests.java
> ```java src=WrongFakeTests#anyid
> @Nested class 무엇을_물어도_열림 extends DeviceContract {
>     @Override protected Device device() {
>         return new Device() {
>             @Override public void send(String command) {}
>             // 번호를 안 봐요
>             @Override public Result lookup(String command) { return Result.OPENED; }
>         };
>     }
> }
> ```
> ```java src=WrongFakeTests#json
> /** 장치의 문서에는 필드 이름이 command_id예요. 우리 어댑터는 commandId로 보내요. */
> @Nested class 필드_이름 {
>     @Test void 아무_JSON이나_받는_스텁() { sendTo(new DeviceServer(false, "command_id")); }
>     @Test void 문서대로_확인하는_서버() { sendTo(new DeviceServer(true, "command_id")); }
> 
>     void sendTo(DeviceServer server) {
>         try (server) {
>             assertDoesNotThrow(() -> new HttpDevice(server.uri(), Duration.ofSeconds(1)).send("D1"));
>         }
>     }
> }
> ```
> ```java src=WrongFakeTests#list
> @Nested class 목록에_쌓기만_하는_저장소 extends StoreContract {
>     @Override protected ApprovalStore store() {
>         List<String> keys = new ArrayList<>();
>         return new ApprovalStore() {
>             // 중복을 안 봐요
>             @Override public void save(String key, String bike) { keys.add(key); }
>             @Override public int count(String key) { return (int) keys.stream().filter(key::equals).count(); }
>         };
>     }
> }
> ```
> ```text out=unit/12-wrong
> ✓ 무엇을_물어도_열림 > 보낸_명령은_열림으로_찾아진다
> ✕ 무엇을_물어도_열림 > 보내지_않은_명령은_모름이다
>     AssertionFailedError: expected: <PENDING> but was: <OPENED>
>     at DeviceContract.java:20
> ✕ 목록에_쌓기만_하는_저장소 > 같은_키를_두_번_저장하면_거절하고_한_건만_남긴다
>     AssertionFailedError: Expected study.approval.ApprovalStore.DuplicateKey to be thrown, but nothing was thrown.
>     at StoreContract.java:15
> ✕ 필드_이름 > 문서대로_확인하는_서버
>     AssertionFailedError: Unexpected exception thrown: java.lang.IllegalStateException: 장치가 거절했어요: 400 {"error":"command_id is required"}
>     at WrongFakeTests.java:34
> ✓ 필드_이름 > 아무_JSON이나_받는_스텁
> 발견 5, 성공 2, 실패 3, 건너뜀 0
> 종료 코드 1
> ```

> [!quote]- 코드와 실행 기록 원본: 저장소의 계약을 메모리와 관계형 DB에
> ```java src=StoreContract#contract
> public abstract class StoreContract {
>     protected abstract ApprovalStore store() throws Exception;
> 
>     @Test void 같은_키를_두_번_저장하면_거절하고_한_건만_남긴다() throws Exception {
>         ApprovalStore store = store();
>         store.save("K1", "B17");
> 
>         assertThrows(ApprovalStore.DuplicateKey.class, () -> store.save("K1", "B42"));
>         assertEquals(1, store.count("K1"));
>     }
> }
> ```
> ```text out=unit/12-store
> ✓ 관계형_DB > 같은_키를_두_번_저장하면_거절하고_한_건만_남긴다
> ✓ 메모리_저장소 > 같은_키를_두_번_저장하면_거절하고_한_건만_남긴다
> 발견 2, 성공 2, 실패 0, 건너뜀 0
> 종료 코드 0
> ```
> 여기의 관계형 DB는 메모리에서 도는 H2예요. MySQL·PostgreSQL과 다른 점은 [[TE-6부_저장소와_트랜잭션_테스트#^te-22|22장]]에서 따로 확인해요.

### 테스트를 시험해요: 대역을 일부러 너그럽게

`MemoryDevice`의 `lookup`이 늘 `OPENED`를 돌려주게 바꿔 보세요. `보내지_않은_명령은_모름이다`가 실패하면 계약 검사가 일하고 있는 거예요. 이때 `UnlockTests`는 그대로 초록색이에요. 대역의 잘못은 **대역을 쓰는 테스트로는 보이지 않아요.**

HTTP 쪽이 `Connection refused`로 실패하면 결함이 아니라 준비의 문제예요. 서버를 먼저 띄웠는지 봐요.

### 무엇을 고를까요

| 상황 | 고를 것 | 조심할 것 |
|---|---|---|
| 계산만 하는 객체 | **진짜를 그대로** 써요 | 빠르고 결과가 정해져 있으면 대역이 필요 없어요 |
| 응답이 사라지는 상황 | 장면을 정하는 대역 | 진짜로는 만들기 어려워요 |
| 여러 테스트가 저장하고 다시 읽음 | 메모리 페이크 + 계약 검사 | 계약 검사 없이 쓰면 DB의 거절을 놓쳐요 |
| SQL, 유일 제약, 트랜잭션 | 진짜와 같은 DB([[TE-6부_저장소와_트랜잭션_테스트#^te-22\|22장]]) | 대역으로 확인할 수 없는 자리예요 |
| 상대 회사의 API | 로컬 서버([[TE-7부_외부_API와_메시지_계약#^te-24\|24장]])와 계약([[TE-7부_외부_API와_메시지_계약#^te-25\|25장]]) | 우리가 만든 응답은 우리의 추측이에요 |

> [!note]- 실험 카드: 응답을 잃은 뒤의 재전송
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 결과를 모르면 같은 명령을 다시 보내지 않아요 |
> | 잘못될 경우 | 자물쇠가 두 번 움직여요 |
> | 실행 범위 | `Unlocker`와 메모리 대역, 계약 검사는 로컬 HTTP까지 |
> | 준비와 행동 | 네 장면의 대역마다 D1을 한 번 요청해요 |
> | 기대값의 출처 | "한 번 보내고, 같은 번호로 한 번 묻는다"는 약속 |
> | 오류 신호 | `보낸 명령 ==> expected: <[D1]> but was: <[D1, D1]>` |
> | 놓칠 수 있는 위험 | 진짜 HTTP의 시간 제한, 늦게 온 응답, 라이브러리의 자동 재시도 |
> | 다음 확인 | 실제 HTTP로 같은 네 장면 [[TE-7부_외부_API와_메시지_계약#^te-26|26장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 대역은 진짜로 만들기 어려운 상황을 정해 주지만, 진짜와 다른 점까지 알려주지는 않아요.
2. 밖으로 명령을 보내는 코드는 돌려준 답과 함께 무엇을 몇 번 보냈는지 확인해야 중복을 잡아요.
3. 약속을 계약 검사로 적어 대역과 진짜 어댑터에 똑같이 돌리면 너그러운 대역이 드러나요.

**직접 바꿔 볼 과제**: 장치가 "같은 번호는 10분 동안 한 번만 움직인다"고 약속했다면 무엇이 달라지나요? 기존 네 테스트의 기대값을 고치지 말고, **새 약속의 테스트**를 적어 보세요. 같은 번호를 다시 보낸 경우, 다른 번호를 보낸 경우, 10분이 지난 뒤를 넣어요.

**면접 질문**: "Mock, Stub, Fake의 차이를 설명하고, 대역을 쓴 테스트의 한계를 말해 주세요." → [[TE_면접_질문#^iv-12|면접 질문 12]]

문제 풀기는 [[TE_연습문제#^ex-12|연습문제 12]].

**다음 장으로 넘어갈 기준**: 쓰고 있는 대역 하나를 골라 "진짜와 다를 수 있는 점" 하나를 찾고, 그것을 잡는 계약 검사를 쓰면 넘어가요.

### 출처

- [Martin Fowler, Test Double](https://martinfowler.com/bliki/TestDouble.html): 다섯 역할의 정의. 이름은 Gerard Meszaros의 것이에요.
- [Martin Fowler, Mocks Aren't Stubs](https://martinfowler.com/articles/mocksArentStubs.html): 상태 확인과 행동 확인의 차이.
- "모르면 다시 보내지 않는다"는 이 책이 정한 장치의 약속이에요. 같은 번호를 한 번만 처리하는 장치라면 답이 달라져요.
- 직접 실행: `study.ch12`, `study.approval`. **증거의 수준**: 한 JVM, 대역, 로컬 HTTP, 메모리의 H2.

---

## 13장. Mockito의 verify는 언제 필요한가? ^te-13

### 먼저 답부터

**부른 것 자체가 약속일 때만 써요. 밖으로 나간 명령이 그래요.**

![[te-13-1_검사_셋_구현_셋.svg]]

- 돌려준 값으로 알 수 있으면 `verify`가 필요 없어요.
- 명령의 **번호와 횟수**는 답에 나오지 않으니 `verify`로 봐요.
- 우리 클래스의 **안쪽 메서드**를 `verify`하면 정리할 때마다 깨지고 결함은 놓쳐요.

### 어떤 일이 있었나요

> 모든 테스트에 `verify`가 열 줄씩 있었어요. 메서드 하나를 둘로 나눴을 뿐인데 테스트 마흔 개가 빨간색이 됐어요. 동작은 그대로였어요. 팀은 "테스트가 설계를 못 바꾸게 한다"며 `verify`를 모두 지웠어요. 다음 달, 같은 명령이 두 번 나가는 결함을 아무도 몰랐어요.

이 장을 마치면 `verify`가 필요한 자리와 해로운 자리를 구분하고, 대역의 준비가 결함을 가리는지 확인할 수 있어요. 대역의 역할([[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12|12장]])을 알면 돼요.

### 지킬 약속: 결함에는 깨지고, 정리에는 안 깨져요

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 명령 D1, 응답은 없고 기록은 찾아지는 장면 |
| 처음 상태 | Mockito로 만든 장치. 부르면 무엇을 할지 정해 둬요 |
| 일어나는 일 | 같은 테스트를 맞는 구현, 두 번 보내는 구현, 안쪽만 정리한 구현에 돌려요 |
| 기대 결과 | **두 번 보내는 구현에서만** 실패해요 |
| 있으면 안 되는 일 | 결함이 있는데 초록색, 동작이 같은데 빨간색 |

### 밖으로 나간 명령만 확인해요

#### 실행 직전: 세 구현을 가려내는 검사는 무엇일까요?

Mockito는 인터페이스를 주면 대역을 만들어 주는 도구예요. `@Mock`은 대역을 만들고, `doThrow`와 `when`은 답을 정하고, `verify`는 부른 기록을 확인해요.

**코드: 준비**

```java src=VerifyTests#setup
@Mock Device device;

void 응답을_잃고_기록은_찾아진다() throws Exception {
    doThrow(new TimeoutException("응답 없음")).when(device).send("D1");
    when(device.lookup("D1")).thenReturn(Result.OPENED);
}
```

**코드: 답과 함께 명령을 확인해요**

```java src=VerifyTests#verify
@Test void 한_번_보내고_같은_번호로_묻는다() throws Exception {
    응답을_잃고_기록은_찾아진다();

    assertEquals(Result.OPENED, UnlockerUnderTest.open(device, "D1"));

    verify(device).send("D1");                    // 정확히 한 번
    verify(device).lookup("D1");                  // 같은 번호로
}
```

`verify(device).send("D1")`은 **정확히 한 번**이라는 뜻이에요(`times(1)`이 기본값). 한 번도 안 불러도, 두 번 불러도 실패해요.

**코드: 안쪽 메서드를 확인해요**

```java src=InsideTests#inside
@Test void 응답이_없으면_afterNoReply를_부른다() {
    Opener opener = spy(new Opener(new FakeDevice(Scene.LOST_KNOWN)));

    opener.open("D1");

    verify(opener).afterNoReply("D1");            // 안쪽 메서드를 불렀는지만 봐요
}
```

#### 실행 직후: 안쪽 메서드 검사는 두 번 틀렸어요

첫 화면의 표가 결과예요. 안쪽 메서드 검사는 **두 번 보낸 구현을 통과**시켰고, 동작이 같은 구현을 실패시켰어요. 두 번 보낸 구현에서 `verify`의 메시지는 부른 자리까지 알려줘요.

```text
TooManyActualInvocations: device.send("D1");
Wanted 1 time:
But was 2 times:
-> at study.ch12.UnlockerUnderTest.blindRetry(UnlockerUnderTest.java:21)
-> at study.ch12.UnlockerUnderTest.blindRetry(UnlockerUnderTest.java:25)
```

| 부르는 것 | 확인하는 방법 | 예 |
|---|---|---|
| **명령**: 밖을 바꿔요 | `verify`로 번호와 횟수 | 자물쇠 열기, 결제 요청, 알림 보내기 |
| **조회**: 값만 가져와요 | 결과로 확인. 횟수는 두 번이어도 괜찮아요 | 요금표 읽기, 대여 찾기 |
| **안쪽 메서드**: 우리끼리 나눈 일 | 확인하지 않아요 | `afterNoReply`, `calculate` |

이 장의 `lookup`은 조회인데도 확인했어요. **"같은 번호로 묻는다"가 약속**에 적혀 있고, 틀린 번호로 물으면 남의 결과를 받기 때문이에요. 약속에 있으면 확인하고, 없으면 두세요.

> [!quote]- 실행 기록 원본: 세 구현에 돌린 세 검사
> `./show study.ch13.VerifyTests -Dunlock=…`
> ```text out=unit/13-verify
> [구현 right]
> ✓ 답만_본다
> ✓ 한_번_보내고_같은_번호로_묻는다
> 발견 2, 성공 2, 실패 0, 건너뜀 0
> [구현 retry]
> ✓ 답만_본다
> ✕ 한_번_보내고_같은_번호로_묻는다
>     TooManyActualInvocations: device.send("D1");
>     Wanted 1 time:
>     -> at study.ch13.VerifyTests.한_번_보내고_같은_번호로_묻는다(VerifyTests.java:40)
>     But was 2 times:
>     -> at study.ch12.UnlockerUnderTest.blindRetry(UnlockerUnderTest.java:21)
>     -> at study.ch12.UnlockerUnderTest.blindRetry(UnlockerUnderTest.java:25)
>     at VerifyTests.java:40
> 발견 2, 성공 1, 실패 1, 건너뜀 0
> [구현 helper]
> ✓ 답만_본다
> ✓ 한_번_보내고_같은_번호로_묻는다
> 발견 2, 성공 2, 실패 0, 건너뜀 0
> ```
> `./show study.ch13.InsideTests -Dunlock=…`
> ```text out=unit/13-inside
> [구현 right]
> ✓ 응답이_없으면_afterNoReply를_부른다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> [구현 retry]
> ✓ 응답이_없으면_afterNoReply를_부른다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> [구현 helper]
> ✕ 응답이_없으면_afterNoReply를_부른다
>     WantedButNotInvoked: Wanted but not invoked:
>     opener.afterNoReply("D1");
>     -> at study.ch13.InsideTests$Opener.afterNoReply(InsideTests.java:39)
>     
>     However, there was exactly 1 interaction with this mock:
>     opener.open("D1");
>     -> at study.ch13.InsideTests.응답이_없으면_afterNoReply를_부른다(InsideTests.java:17)
>     at InsideTests.java:39
> 발견 1, 성공 0, 실패 1, 건너뜀 0
> ```
> 안쪽 메서드 검사가 쓴 클래스예요. `spy`는 진짜 객체를 감싸 부른 것을 기록해요.
> ```java src=InsideTests#opener
> /** -Dunlock=retry는 무턱대고 다시 보내고, helper는 안쪽 메서드를 쓰지 않게 정리한 구현이에요. */
> static class Opener {
>     static final String MODE = System.getProperty("unlock", "right");
>     final Device device;
>     Opener(Device device) { this.device = device; }
> 
>     Result open(String command) {
>         try {
>             device.send(command);
>             return Result.OPENED;
>         } catch (TimeoutException noReply) {
>             if (MODE.equals("retry")) sendAgain(command);
>             return MODE.equals("helper") ? device.lookup(command) : afterNoReply(command);
>         }
>     }
>     Result afterNoReply(String command) { return device.lookup(command); }
>     void sendAgain(String command) { try { device.send(command); } catch (TimeoutException again) { } }
> }
> ```

### 부른 횟수는 문이 열린 횟수가 아니에요

![[te-13-2_verify가_보는_자리.svg]]

대역은 아무 일도 하지 않아요. `verify`가 통과했다는 것은 **우리 코드가 부르기까지는 했다**는 뜻이에요.

```java src=CaptorTests#effect
@Test void 한_번_불렀다고_한_번_열린_것은_아니다() throws Exception {
    Device lock = mock(Device.class);  // 아무 일도 하지 않는 대역
    new Unlocker(lock).open("D1");
    verify(lock).send("D1");  // 통과. 열린 문은 하나도 없어요
}
```

반대로 한 번 불렀는데 두 번 열릴 수도 있어요. HTTP 도구가 연결이 끊긴 줄 알고 저절로 다시 보내는 경우예요. 그래서 층마다 다른 증거를 봐요.

| 알고 싶은 것 | 볼 곳 |
|---|---|
| 우리 코드가 한 번 불렀나 | `verify` |
| 요청이 한 번 나갔나 | 로컬 서버가 받은 기록([[TE-7부_외부_API와_메시지_계약#^te-26\|26장]]) |
| 장치가 한 번 움직였나 | 장치의 기록. 테스트가 아니라 운영에서 대조해요([[TE-10부_성능과_지속적_통합#^te-39\|39장]]) |

### `any()`는 틀린 번호를 덮어요

#### 실행 직전: D1이 아니라 대여 번호 R1로 결과를 묻는 결함을 심으면?

```java src=UnlockerUnderTest#wrongid
static Result wrongId(Device device, String command) {
    try {
        device.send(command);
        return Result.OPENED;
    } catch (TimeoutException noReply) {
        return device.lookup("R1");  // 명령 번호가 아니라 대여 번호로 물었어요
    }
}
```

#### 실행 직후: `any()`로 준비한 테스트만 통과해요

![[te-13-3_틀린_번호로_물으면.svg]]

`any()`는 "무엇이 와도"라는 뜻이에요. 편하지만 **인자가 틀려도 괜찮다고 적은 것**과 같아요. 번호가 약속이면 번호를 적어요.

**엄격한 스텁**(strict stubs)은 준비한 것과 다른 인자로 부르면 그 자리에서 멈추고, 준비만 하고 쓰지 않은 것도 알려줘요. `MockitoExtension`을 붙이면 켜져요. `mock()`을 직접 부른 대역에는 켜지지 않아요.

> [!quote]- 코드와 실행 기록 원본: StrictTests.java
> ```java src=StrictTests#loose
> @Test void 아무_번호나_받는_스텁() throws Exception {
>     Device device = mock(Device.class);
>     doThrow(new TimeoutException()).when(device).send(any());
>     // any()가 틀린 번호를 덮어요
>     when(device.lookup(any())).thenReturn(Result.OPENED);
> 
>     assertEquals(Result.OPENED, UnlockerUnderTest.open(device, "D1"));
> }
> @Test void 번호를_정한_느슨한_스텁() throws Exception {
>     Device device = mock(Device.class);
>     doThrow(new TimeoutException()).when(device).send("D1");
>     // R1에는 null을 돌려줘요
>     when(device.lookup("D1")).thenReturn(Result.OPENED);
> 
>     assertEquals(Result.OPENED, UnlockerUnderTest.open(device, "D1"));
> }
> ```
> ```java src=StrictTests#strict
> @Nested @ExtendWith(MockitoExtension.class) class 엄격한_스텁 {
>     @Mock Device device;
> 
>     @Test void 번호가_다르면_바로_멈춘다() throws Exception {
>         doThrow(new TimeoutException()).when(device).send("D1");
>         when(device.lookup("D1")).thenReturn(Result.OPENED);
> 
>         assertEquals(Result.OPENED, UnlockerUnderTest.open(device, "D1"));
>     }
>     @Test void 쓰지_않은_준비도_알려준다() {
>         // send가 성공해서 묻지 않아요
>         when(device.lookup("D1")).thenReturn(Result.OPENED);
> 
>         assertEquals(Result.OPENED, UnlockerUnderTest.open(device, "D1"));
>     }
> }
> ```
> 맞는 구현에서도 `쓰지_않은_준비도_알려준다`는 실패해요. `send`가 성공하면 `lookup`을 부르지 않으니 그 준비는 필요 없었어요.
> ```text out=unit/13-strict
> [구현 right]
> ✓ 아무_번호나_받는_스텁
> ✓ 번호를_정한_느슨한_스텁
> ✓ 엄격한_스텁 > 번호가_다르면_바로_멈춘다
> ✕ 엄격한_스텁 > 쓰지_않은_준비도_알려준다
>     UnnecessaryStubbingException: Unnecessary stubbings detected.
>     Clean & maintainable test code requires zero unnecessary code.
>     Following stubbings are unnecessary (click to navigate to relevant line of code):
>       1. -> at study.ch13.StrictTests$엄격한_스텁.쓰지_않은_준비도_알려준다(StrictTests.java:47)
>     Please remove unnecessary stubbings or use 'lenient' strictness. More info: javadoc for UnnecessaryStubbingException class.
> 발견 4, 성공 3, 실패 1, 건너뜀 0
> [구현 wrongid]
> ✓ 아무_번호나_받는_스텁
> ✕ 번호를_정한_느슨한_스텁
>     AssertionFailedError: expected: <OPENED> but was: <null>
>     at StrictTests.java:32
> ✕ 엄격한_스텁 > 번호가_다르면_바로_멈춘다
>     PotentialStubbingProblem: Strict stubbing argument mismatch. Please check:
>      - this invocation of 'lookup' method:
>         device.lookup("R1");
>         -> at study.ch12.UnlockerUnderTest.wrongId(UnlockerUnderTest.java:40)
>      - has following stubbing(s) with different arguments:
>         1. device.lookup("D1"); stubbed with: [Returns: OPENED]
>           -> at study.ch13.StrictTests$엄격한_스텁.번호가_다르면_바로_멈춘다(StrictTests.java:42)
>     Typically, stubbing argument mismatch indicates user mistake when writing tests.
>     Mockito fails early so that you can debug potential problem easily.
>     However, there are legit scenarios when this exception generates false negative signal:
>       - stubbing the same method multiple times using 'given().will()' or 'when().then()' API
>         Please use 'will().given()' or 'doReturn().when()' API for stubbing.
>       - stubbed method is intentionally invoked with different arguments by code under test
>         Please use default or 'silent' JUnit Rule (equivalent of Strictness.LENIENT).
>     For more information see javadoc for PotentialStubbingProblem class.
>     at UnlockerUnderTest.java:40
> ✕ 엄격한_스텁 > 쓰지_않은_준비도_알려준다
>     UnnecessaryStubbingException: Unnecessary stubbings detected.
>     Clean & maintainable test code requires zero unnecessary code.
>     Following stubbings are unnecessary (click to navigate to relevant line of code):
>       1. -> at study.ch13.StrictTests$엄격한_스텁.쓰지_않은_준비도_알려준다(StrictTests.java:47)
>     Please remove unnecessary stubbings or use 'lenient' strictness. More info: javadoc for UnnecessaryStubbingException class.
> 발견 4, 성공 1, 실패 3, 건너뜀 0
> ```

### 넘긴 객체의 일부만 보려면 붙잡아요

시각이나 임의 번호가 든 객체는 통째로 비교할 수 없어요. `ArgumentCaptor`로 넘긴 객체를 꺼내 **약속한 칸만** 봐요.

```java src=CaptorTests#captor
@Test void 만들어_넘긴_객체를_꺼내_본다() {
    Mail mail = mock(Mail.class);
    tellReturned(mail, "U1", 200);

    ArgumentCaptor<Notice> sent = ArgumentCaptor.forClass(Notice.class);
    verify(mail).send(sent.capture());  // 넘긴 것을 붙잡아요

    assertEquals("U1", sent.getValue().to());
    assertTrue(sent.getValue().text().contains("200원"), sent.getValue().text());
}
```

`verify`가 먼저예요. 부르지 않았다면 여기서 실패해요. 준비(`when`)에는 쓰지 않아요.

### Kotlin에서는 `any()`가 null을 돌려줘요

Kotlin의 `String`은 null을 받지 않아요. 그런데 Mockito의 `any()`는 속으로 null을 돌려줘서, 준비하는 줄에서 바로 터져요.

![[te-13-4_코틀린의_any.svg]]

```kotlin src=KotlinMockTest#lock
interface Lock { fun open(id: String): String }  // null을 받지도 주지도 않아요

@Test fun `Java용 any는 null을 돌려준다`() {
    val lock = Mockito.mock(Lock::class.java)
    whenever(lock.open(ArgumentMatchers.any())).thenReturn("열림")
    assertEquals("열림", lock.open("D1"))
}

@Test fun `mockito-kotlin의 any는 쓸 수 있다`() {
    val lock = mock<Lock> { on { open(any()) } doReturn "열림" }
    assertEquals("열림", lock.open("D1"))
}

@Test fun `준비를 잊은 대역은 null을 돌려준다`() {
    val lock = mock<Lock>()
    assertEquals("열림", lock.open("D1").trim())
}
```

`testImplementation("org.mockito.kotlin:mockito-kotlin:6.4.0")`을 더하고 `org.mockito.kotlin.any`를 가져와요.

준비하다 터진 `any()`는 흔적을 남겨 **다음 테스트**에서 `InvalidUseOfMatchersException`을 낼 수 있어요. 이상한 자리에서 이 예외를 보면 앞에서 돈 테스트를 봐요.

> [!quote]- 실행 기록 원본: KotlinMockTest.kt
> ```text out=unit/13-kotlin
> ✓ mockito-kotlin의 any는 쓸 수 있다
> ✕ Java용 any는 null을 돌려준다
>     NullPointerException: any(...) must not be null
>     at KotlinMockTest.kt:16
> ✕ 준비를 잊은 대역은 null을 돌려준다
>     NullPointerException: Parameter specified as non-null is null: method kotlin.text.StringsKt__StringsKt.trim, parameter <this>
>     at KotlinMockTest.kt:27
> 발견 3, 성공 1, 실패 2, 건너뜀 0
> 종료 코드 1
> ```

### 테스트를 시험해요: 두 방향으로

`verify`를 쓴 테스트는 두 번 시험해요. 하나, 명령을 두 번 보내게 바꿔요. **실패해야** 해요. 둘, 메서드를 하나 뽑거나 이름을 바꿔요. **통과해야** 해요. 둘째에서 실패하면 그 `verify`는 약속이 아니라 코드의 모양을 적은 거예요.

`UnfinishedStubbingException`이나 `InvalidUseOfMatchersException`이 보이면 결함이 아니라 대역을 잘못 준비한 거예요.

### 무엇을 고를까요

| 방법 | 어울리는 자리 | 어울리지 않는 자리 |
|---|---|---|
| 결과만 확인 | 계산, 조회, 저장한 뒤 다시 읽을 수 있을 때 | 명령의 중복 |
| Mockito `verify` | 명령이 나갔는지, 번호와 횟수 | 안쪽 메서드, 조회의 횟수 |
| 직접 만든 대역의 목록 | 여러 테스트가 같은 장치를 쓸 때, 상태가 있을 때 | 메서드가 스무 개인 인터페이스 |
| `verifyNoMoreInteractions` | "이 밖에는 아무것도 안 나간다"가 약속일 때 | 습관처럼 모든 테스트 끝에 |
| `@Spy`로 진짜 객체 감싸기 | 바꿀 수 없는 옛 코드를 잠시 | 새로 쓰는 코드. 나누는 것이 먼저예요([[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-14\|14장]]) |

Mockito는 자바에 **에이전트**(실행 중에 클래스를 바꾸는 도우미)로 붙어요. JDK 21부터는 몰래 붙으면 경고가 나와요. Mockito 5 문서는 테스트를 켤 때 `-javaagent:`로 직접 붙이라고 해요. 이 책의 `show`도 그렇게 붙였어요.

> [!note]- 실험 카드: 답에는 안 보이는 중복 명령
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | D1을 한 번 보내고 같은 번호로 물어요 |
> | 잘못될 경우 | 답은 같은데 명령이 두 번 나가요 |
> | 실행 범위 | `Unlocker`와 Mockito 대역 |
> | 준비와 행동 | 응답은 없고 기록은 찾아지게 정한 뒤 세 구현에 돌려요 |
> | 기대값의 출처 | 12장에서 정한 장치의 약속 |
> | 오류 신호 | `TooManyActualInvocations … But was 2 times` |
> | 놓칠 수 있는 위험 | 본문의 필드 이름, 실제 도착, HTTP 도구의 자동 재시도 |
> | 다음 확인 | 서버가 받은 기록 [[TE-7부_외부_API와_메시지_계약#^te-26|26장]] |

### 스스로 확인하기

**핵심 세 문장**

1. `verify`는 결과로 드러나지 않는 명령의 내용과 횟수를 확인할 때 쓰고, 안쪽 메서드에는 쓰지 않아요.
2. `any()`와 느슨한 스텁은 틀린 인자를 가리므로, 약속한 값은 적고 엄격한 스텁을 켜요.
3. 부른 횟수는 우리 코드의 증거일 뿐이라 실제 도착과 효과는 다른 층에서 확인해요.

**직접 바꿔 볼 과제**: `VerifyTests`에서 `verify(device).lookup("D1")` 한 줄을 지우고 `-Dunlock=wrongid`로 돌려 보세요. 엄격한 스텁이 이미 잡아 주나요? 그렇다면 그 줄은 남길까요, 지울까요?

**면접 질문**: "Mock의 호출 검증이 테스트를 깨지기 쉽게 만든다는 말에 동의하십니까?" → [[TE_면접_질문#^iv-13|면접 질문 13]]

문제 풀기는 [[TE_연습문제#^ex-13|연습문제 13]].

**다음 장으로 넘어갈 기준**: 기존 테스트의 `verify` 하나를 골라 명령인지 조회인지 안쪽 메서드인지 말하고, 남길지 지울지 정하면 넘어가요.

### 출처

- Mockito 5.23.0 소스의 설명: [Strictness](https://github.com/mockito/mockito/blob/v5.23.0/mockito-core/src/main/java/org/mockito/quality/Strictness.java), [MockitoExtension](https://github.com/mockito/mockito/blob/v5.23.0/mockito-extensions/mockito-junit-jupiter/src/main/java/org/mockito/junit/jupiter/MockitoExtension.java)(기본값이 엄격한 스텁), [에이전트 붙이기](https://github.com/mockito/mockito/blob/v5.23.0/mockito-core/src/main/java/org/mockito/Mockito.java).
- [mockito-kotlin](https://github.com/mockito/mockito-kotlin), [Martin Fowler, Mocks Aren't Stubs](https://martinfowler.com/articles/mocksArentStubs.html): 호출 검사는 구현에 더 묶인다는 설명.
- "명령은 확인하고 조회는 결과로 본다"는 도구의 규칙이 아니라 이 책의 권장이에요.
- 직접 실행: `study.ch13`. **증거의 수준**: 한 JVM, 대역. Mockito 5.23.0, mockito-kotlin 6.4.0.

---

## 14장. 테스트가 어려운 코드는 어떻게 나눌까? ^te-14

### 먼저 답부터

**테스트하기 어려운 까닭은 대개 하나예요. 계산과 바깥일이 한 메서드에 섞여 있어요.**

![[te-14-1_한_덩어리와_네_조각.svg]]

- 시간, 정책, 저장, 외부 명령을 나누고 **밖에서 받아요.**
- 진짜를 써도 빠르고 결과가 정해진 조각(요금 계산)은 바꾸지 않아요.
- 고칠 때는 실패를 먼저 보고, 최소로 고치고, 그다음에 다듬어요.

### 어떤 일이 있었나요

> 반납 요금 200원을 확인하려고 테스트를 썼어요. 돌려 보니 `/var/lib/bike/ledger.csv`가 없다고 실패해요. 폴더를 만들었더니 이번에는 장치 서버를 찾아요. 요금 하나를 확인하는 데 파일과 서버가 필요했고, 시각까지 매번 달라져요. 결국 "이 코드는 테스트할 수 없다"는 주석이 남았어요.

이 장을 마치면 무엇을 나누고 무엇을 그대로 둘지 정하고, 결함을 세 걸음으로 고칠 수 있어요. 시계를 밖에서 받는 방법([[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-11|11장]])과 대역([[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12|12장]])을 알면 돼요.

### 지킬 약속: 200원을 적고, 그다음 잠가요

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 무료 시간이 끝나고 **딱 600초** 뒤에 반납한 대여 |
| 처음 상태 | 원장은 비어 있고 자물쇠는 열려 있음 |
| 일어나는 일 | 반납을 처리해요 |
| 기대 결과 | 200원을 적고 나서 잠가요 |
| 있으면 안 되는 일 | 원장에 적지 못했는데 잠그기 |

### 한 메서드에 다 있으면 요금조차 확인하지 못해요

#### 실행 직전: 이 메서드의 요금을 시험하려면 무엇이 있어야 할까요?

```java src=AllInOneReturn#all
public long giveBack(String rentalId, Instant startedAt) throws Exception {
    Instant now = Instant.now();  // 시간
    Instant freeUntil = startedAt.plusSeconds(3600);
    // 정책 계산
    long over = Math.max(0, Duration.between(freeUntil, now).toSeconds());
    long won = over == 0 ? 0 : 200 * (1 + (over - 1) / 600);

    // 저장
    try (var ledger = new FileWriter("/var/lib/bike/ledger.csv", true)) {
        ledger.write(rentalId + "," + won + "\n");
    }
    // 외부 명령
    URI lock = URI.create("http://device.internal/lock/" + rentalId);
    var request = HttpRequest.newBuilder(lock).build();
    HttpClient.newHttpClient().send(request, BodyHandlers.discarding());
    return won;
}
```

**코드: 요금만 확인하는 테스트**

```java src=AllInOneTests#all
@Test void 정각에_반납하면_200원이다() throws Exception {
    // 지금을 못 멈추니 거꾸로 맞춰요
    Instant startedAt = Instant.now().minusSeconds(3600 + 600);

    assertEquals(200, new AllInOneReturn().giveBack("R1", startedAt));
}
```

#### 실행 직후: 요금까지 가 보지도 못했어요

```text
FileNotFoundException: /var/lib/bike/ledger.csv (No such file or directory)
```

이 실패는 결함이 아니라 **환경**의 문제예요. 파일을 만들어 줘도 끝이 아니에요. `Instant.now()`를 테스트와 코드가 따로 불러서, 그 사이에 1초가 지나면 601초가 되어 400원이 나와요. 다른 컴퓨터, 다른 순간에 다른 답이 나오는 테스트는 믿을 수 없어요.

> [!quote]- 실행 기록 원본: AllInOneTests
> ```text out=unit/14-allinone
> ✕ 정각에_반납하면_200원이다
>     FileNotFoundException: /var/lib/bike/ledger.csv (No such file or directory)
>     at AllInOneReturn.java:18
> 발견 1, 성공 0, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

### 바깥일은 밖에서 받아요

필요한 것을 안에서 만들지 않고 생성자로 받는 것을 **의존성 주입**이라고 해요. Spring이 해 주는 일도 이것이지만, `new`로도 충분해요.

**코드: 나눈 뒤**

```java src=desk/ReturnDesk#desk
public ReturnDesk(Clock clock, Ledger ledger, Lock lock) {
    this.fee = new UsageFee(clock);
    this.ledger = ledger;
    this.lock = lock;
}

public long giveBack(Rental rental) {
    long won = fee.won(rental);
    ledger.write(rental.id(), won);        // 먼저 적고
    lock.close(rental.id());               // 그다음 잠가요
    return won;
}
```

**코드: 대역은 람다 한 줄씩이에요**

```java src=ReturnDeskTest#desk
final List<String> did = new ArrayList<>();  // 한 일을 차례로 적어요

@Test void 정각에_반납하면_200원을_적고_잠근다() {
    Rental rental = aRental().returnedAfterFree(600).build();
    var desk = new ReturnDesk(stoppedAt(rental),
            (id, won) -> did.add("원장 " + won),
            id -> did.add("잠금"));

    assertEquals(200, desk.giveBack(rental));

    assertEquals(List.of("원장 200", "잠금"), did);
}
```

메서드가 하나뿐인 인터페이스는 이름 없는 함수(람다)로 바로 만들 수 있어요. 두 대역이 같은 목록 `did`에 적으니 **순서**까지 확인돼요.

원장이 실패하면 어떻게 되는지도 물어요.

![[te-14-3_저장이_실패하면.svg]]

```java src=ReturnDeskTest#fail
@Test void 원장에_적지_못하면_잠그지_않는다() {
    Rental rental = aRental().returnedAfterFree(600).build();
    var desk = new ReturnDesk(stoppedAt(rental),
            (id, won) -> { throw new IllegalStateException("저장 실패"); },
            id -> did.add("잠금"));

    assertThrows(IllegalStateException.class, () -> desk.giveBack(rental));

    assertEquals(List.of(), did);
}
```

진짜 파일이라면 "저장 실패"를 만들려고 디스크를 채우거나 권한을 바꿔야 해요. 나누고 나면 `throw` 한 줄이에요. **나누기의 진짜 이득은 실패를 만들 수 있게 되는 것**이에요.

**정확히 말하면** 순서를 지켜도 "적었는데 잠그지 못한" 상태는 남아요. 저장과 외부 명령은 한꺼번에 되돌릴 수 없어요. 그 틈을 다루는 방법은 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]]에서 배워요.

> [!quote]- 코드와 실행 기록 원본: 받은 조각 둘과 ReturnDeskTest
> ```java src=desk/ReturnDesk#parts
> public interface Ledger { void write(String rentalId, long won); }
> public interface Lock { void close(String rentalId); }
> ```
> ```text out=unit/14-desk
> ✓ 원장에_적지_못하면_잠그지_않는다
> ✓ 정각에_반납하면_200원을_적고_잠근다
> 발견 2, 성공 2, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

### 나눌 것과 그대로 둘 것

모든 클래스에 인터페이스를 만들면 읽기만 어려워져요. **결과를 정할 수 없는 것**만 밖에서 받아요.

| 조각 | 밖에서 받나요? | 까닭 |
|---|---|---|
| 지금 시각, 임의 값 | 받아요 | 부를 때마다 달라요 |
| 파일, DB, 외부 장치 | 받아요 | 느리고, 실패를 만들기 어려워요 |
| 요금 계산 | **그대로 써요** | 빠르고 늘 같은 답이에요. 대역으로 바꾸면 정작 요금을 확인하지 못해요 |
| `ReturnDesk`의 안쪽 순서 | 그대로 | 여기가 시험하려는 자리예요 |

### 테스트를 위해 문을 더 열지 않았나요?

나누기 전에는 누구나 부를 수 있는 메서드(공개 API)가 하나였어요. 나눈 뒤에도 하나예요.

| 방법 | 새로 열린 것 | 판단 |
|---|---|---|
| 생성자로 받기 | 생성자의 인자 셋 | 필요한 것이 드러나요. 권해요 |
| 테스트가 부르게 `private`을 `public`으로 | 안쪽 메서드 | 다른 코드도 부르기 시작해 바꿀 수 없게 돼요 |
| `setClock`, `resetForTest` 추가 | 운영 중에도 바꿀 수 있는 문 | 실수로 불리면 운영의 시계가 바뀌어요 |
| 안쪽 계산이 커서 따로 시험하고 싶음 | 새 클래스 하나 | `UsageFee`처럼 **이름을 줄 만한 일**이면 나눠요 |

안쪽 메서드를 직접 시험하고 싶어질 때는 대개 클래스 안에 다른 클래스가 숨어 있는 거예요.

### 결함은 세 걸음으로 고쳐요

[[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12|12장]]의 재전송 결함을 고쳐 볼게요. **TDD**(테스트 주도 개발)는 실패하는 테스트(Red), 통과시키는 가장 작은 수정(Green), 동작을 그대로 둔 정리(Refactor)를 되풀이하는 방법이에요.

**코드: 먼저 쓰는 테스트**

```java src=TddSteps#test
@Test void 결과를_모르면_다시_보내지_않는다() {
    var device = new FakeDevice(Scene.LOST_UNKNOWN);

    Result result = open(device, "D1");

    assertEquals(List.of("D1"), device.sent, "보낸 명령");
    assertEquals(Result.PENDING, result);
}
```

![[te-14-2_세_걸음.svg]]

- **Red**를 건너뛰면 그 테스트가 실패할 수 있는지 몰라요. 실패한 **까닭**이 `[D1, D1]`인지도 확인해요. 준비 오류로 난 빨간색은 Red가 아니에요.
- **Green**의 코드는 볼품없어도 돼요. 한 번만 도는 반복문이 남았지만, 고친 곳이 하나라 무엇이 고쳤는지 분명해요.
- **Refactor**는 초록색일 때만 해요. 실패하면 방금 한 정리만 되돌리면 돼요.

> [!quote]- 코드와 실행 기록 원본: 세 걸음
> ```java src=TddSteps#step1
> static Result step1(Device device, String id) {
>     for (int tries = 0; tries < 2; tries++) {
>         try { device.send(id); return Result.OPENED; }
>         catch (TimeoutException noReply) { /* 다시 보내요 */ }
>     }
>     return device.lookup(id);
> }
> ```
> ```java src=TddSteps#step2
> static Result step2(Device device, String id) {
>     for (int tries = 0; tries < 1; tries++) {  // 2를 1로. 볼품없지만 통과해요
>         try { device.send(id); return Result.OPENED; }
>         catch (TimeoutException noReply) { /* 다시 보내지 않아요 */ }
>     }
>     return device.lookup(id);
> }
> ```
> 다듬은 뒤의 코드예요.
> ```java src=Unlocker#unlocker
> /** 한 번만 보내요. 응답을 잃으면 같은 번호로 물어보고, 그래도 모르면 모른다고 답해요. */
> public class Unlocker {
>     private final Device device;
> 
>     public Unlocker(Device device) { this.device = device; }
> 
>     public Result open(String command) {
>         try {
>             device.send(command);
>             return Result.OPENED;
>         } catch (TimeoutException noReply) {
>             return device.lookup(command);
>         }
>     }
> }
> ```
> ```text out=unit/14-steps
> [Red]
> ✕ 결과를_모르면_다시_보내지_않는다
>     AssertionFailedError: 보낸 명령 ==> expected: <[D1]> but was: <[D1, D1]>
>     at TddSteps.java:20
> 발견 1, 성공 0, 실패 1, 건너뜀 0
> [Green]
> ✓ 결과를_모르면_다시_보내지_않는다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> [Refactor]
> ✓ 결과를_모르면_다시_보내지_않는다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> ```

### 테스트를 시험해요: 순서를 뒤집어 보세요

`ReturnDesk`에서 `lock.close`를 `ledger.write` 앞으로 옮겨요. 첫 테스트는 `[잠금, 원장 200]`으로, 저장 실패 테스트는 `[잠금]`으로 실패해야 해요. 둘 다 통과하면 목록을 따로 쓰고 있거나 순서를 비교하지 않는 거예요.

### 무엇을 고를까요

| 상황 | 고를 것 | 트레이드오프 |
|---|---|---|
| 계산이 섞여 있음 | 계산만 순수한 함수로 뽑기 | 가장 싸고 효과가 커요. 여기부터 해요 |
| 외부 장치를 부름 | 작은 인터페이스를 생성자로 | 진짜 어댑터는 따로 확인해야 해요([[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12\|12장]]) |
| 클래스가 `static`으로 외부를 부름 | 한 겹 감싼 뒤 주입 | Mockito의 `mockStatic`은 급할 때만. 구조는 그대로 남아요 |
| 단순히 저장하고 끝나는 코드 | 나누지 말고 진짜 DB로([[TE-6부_저장소와_트랜잭션_테스트#^te-20\|20장]]) | 대역으로 확인할 규칙이 없어요 |

> [!note]- 실험 카드: 원장에 못 적었는데 잠그는 반납
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 요금을 적은 뒤에만 잠가요 |
> | 잘못될 경우 | 자전거는 잠겼는데 받을 돈의 기록이 없어요 |
> | 실행 범위 | `ReturnDesk`와 진짜 요금 계산, 람다 대역 둘 |
> | 준비와 행동 | 시계를 600초에 멈추고, 원장이 예외를 던지게 해요 |
> | 기대값의 출처 | "먼저 적고 그다음 잠근다"는 약속 |
> | 오류 신호 | `expected: <[]> but was: <[잠금]>` |
> | 놓칠 수 있는 위험 | 적고 나서 잠그지 못한 상태, 동시에 두 번 반납 |
> | 다음 확인 | 저장과 외부 명령 사이의 틈 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 시험하기 어려운 코드는 시간·정책·저장·외부 명령이 섞여 있는 경우가 많고, 결과를 정할 수 없는 것만 밖에서 받아요.
2. 나누면 저장 실패 같은 상황을 한 줄로 만들어 정상일 때와 실패할 때의 순서를 확인할 수 있어요.
3. 결함은 의도한 이유로 실패하는 테스트를 먼저 보고, 최소로 고친 뒤, 초록색에서만 정리해요.

**직접 바꿔 볼 과제**: `ReturnDesk`에 "반납 알림 보내기"를 더해 보세요. 알림이 실패해도 반납은 성공해야 한다면, 어떤 테스트를 먼저 써야 하나요?

**면접 질문**: "테스트하기 어려운 코드를 만나면 어떤 순서로 고칩니까?" → [[TE_면접_질문#^iv-14|면접 질문 14]]

문제 풀기는 [[TE_연습문제#^ex-14|연습문제 14]].

**다음 장으로 넘어갈 기준**: 가지고 있는 메서드 하나에서 시간·정책·저장·외부 명령에 해당하는 줄을 표시하고, 밖에서 받을 것을 고르면 넘어가요.

### 출처

- [Java 21 Clock](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/time/Clock.html): 시계를 바꿔 끼워 시험하라는 설명.
- [Martin Fowler, Test Driven Development](https://martinfowler.com/bliki/TestDrivenDevelopment.html): Red, Green, Refactor의 순서.
- 어디까지 나눌지는 도구가 정해 주지 않아요. "결과를 정할 수 없는 것만 받는다"는 이 책의 권장이에요.
- 직접 실행: `study.ch14`. **증거의 수준**: 한 JVM, 대역. 저장과 외부 명령이 실제로 어긋나는 경우는 확인하지 않았어요.

---

## 15장. 이미 운영 중인 코드를 안전하게 고치려면? ^te-15

### 먼저 답부터

**지금 나오는 글을 먼저 적어 두고, 약속과 다른 줄만 골라 고쳐요.**

![[te-15-1_두_줄만_고쳐요.svg]]

- 적어 둔 글은 **무엇이 바뀌었는지** 알려줘요. 맞는지는 말해 주지 않아요.
- 맞는지는 **약속**과 비교해서 정해요.
- "모두 갱신"을 누르면 새로 생긴 결함도 정답이 돼요.

### 어떤 일이 있었나요

> 3년 된 영수증 코드에서 600초 요금이 400원으로 나온다는 신고가 왔어요. 테스트가 없어서 조심조심 고쳤고, 영수증 글을 통째로 비교하는 테스트가 빨간색이 됐어요. 바뀐 줄이 많지 않아 "모두 갱신"을 눌렀고 초록색이 됐어요. 다음 날부터 **제시간에 반납한 사람도 200원**이 찍혔어요. 바뀐 세 줄 중 하나는 새 결함이었어요.

이 장을 마치면 테스트가 없는 코드에 안전망을 치고, 바뀐 줄 중 무엇을 받아들일지 정할 수 있어요. 경계값([[TE-2부_입력과_정답을_설계하는_방법#^te-04|04장]])과 정답의 출처([[TE-2부_입력과_정답을_설계하는_방법#^te-07|07장]])를 알면 돼요.

### 지킬 약속: 정각까지는 한 구간이에요

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 초과 시간 여덟 개: 0, 1, 599, 600, 601, 1,199, 1,200, 1,201초 |
| 처음 상태 | 운영 중인 옛 코드. 600초와 1,200초에서 200원씩 더 받아요 |
| 일어나는 일 | 정리하고, 고치고, 적어 둔 글을 갱신해요 |
| 기대 결과 | 600초는 200원, 1,200초는 400원. **나머지 여섯 줄은 그대로** |
| 있으면 안 되는 일 | 고치다가 다른 줄이 바뀌기, 바뀐 것을 모르고 넘어가기 |

### 먼저 지금 동작을 적어 둬요

이미 돌고 있는 코드가 **실제로 하는 일**을 그대로 적은 테스트를 **특성화 테스트**(characterization test)라고 해요. 옳은지는 아직 따지지 않아요. 긴 글이나 화면을 파일에 적어 비교하는 방법은 **스냅샷** 또는 **승인 테스트**라고 불러요.

**코드: 옛 코드**

```java src=Receipt#legacy
static String legacy(long s) {
    String r = "초과 " + s + "초: ";
    long n = 0;
    if (s != 0) { n = s / 600; n = n + 1; }
    if (n == 0) r = r + "무료";
    else { r = r + n + "구간 "; r = r + (n * 200) + "원"; }
    return r;
}
```

**코드: 여덟 줄을 파일과 비교해요**

```java src=SnapshotTests#snapshot
@Test void 영수증_글이_적어_둔_것과_같다() throws Exception {
    List<String> approved = Files.readAllLines(APPROVED);
    List<String> changed = new ArrayList<>();
    long[] over = {0, 1, 599, 600, 601, 1199, 1200, 1201};

    for (int i = 0; i < over.length; i++) {
        String now = Receipt.line(over[i]);
        if (!now.equals(approved.get(i)))
            changed.add("- " + approved.get(i) + "\n+ " + now);
    }

    assertEquals("", String.join("\n", changed), changed.size() + "줄이 달라요");
}
```

달라진 줄만 모아 `-`와 `+`로 보여주게 했어요. 여덟 줄을 통째로 비교하면 어디가 바뀌었는지 눈으로 찾아야 해요.

틀린 600초와 1,200초도 **지금은 그대로** 적어 둬요. 누군가 그 값에 맞춰 환불이나 정산을 하고 있을 수 있어요. 고칠지는 약속과 대조한 다음에 정해요.

### 모양을 고치는 일과 값을 고치는 일을 나눠요

#### 실행 직전: 옛 코드를 세 가지로 바꾸면 두 검사는 각각 무엇을 말할까요?

**코드: 모양만 정리**

```java src=Receipt#tidy
static String tidy(long over) {
    long blocks = over == 0 ? 0 : 1 + over / 600;  // 이상해도 그대로 옮겨요
    return "초과 " + over + "초: " + words(blocks);
}
```

세 코드가 함께 쓰는 `words(구간 수)`는 "무료"나 "2구간 400원"을 만들어요.

**코드: 제대로 고침**

```java src=Receipt#fixed
static String fixed(long over) {
    long blocks = over == 0 ? 0 : 1 + (over - 1) / 600;
    return "초과 " + over + "초: " + words(blocks);
}
```

**코드: 급하게 고침**

```java src=Receipt#sloppy
static String sloppy(long over) {
    long blocks = 1 + (over - 1) / 600;  // "0은 따로 볼 필요 없겠지"
    return "초과 " + over + "초: " + words(blocks);
}
```

**코드: 약속과 비교하는 테스트**

```java src=ReceiptPolicyTests#policy
@ParameterizedTest(name = "{0}초는 {1}")
@CsvSource({"0, 무료", "1, 200원", "600, 200원",
        "601, 400원", "1200, 400원", "1201, 600원"})
void 약속한_요금이_적힌다(long over, String price) {
    String line = Receipt.line(over);
    assertEquals(price, line.substring(line.lastIndexOf(' ') + 1), line);
}
```

#### 실행 직후: 하나는 변화를, 하나는 정답을 말해요

![[te-15-2_두_검사가_보는_것.svg]]

모양만 정리한 코드에서는 적어 둔 글이 **한 줄도 바뀌지 않았어요.** 정리는 이렇게 확인해요. 급하게 고친 코드는 달라진 줄이 셋이에요. 고치려던 것은 둘이니 **개수부터 이상해요.**

```text
3줄이 달라요 ==> …
- 초과 0초: 무료
+ 초과 0초: 1구간 200원
- 초과 600초: 2구간 400원
+ 초과 600초: 1구간 200원
```

자바에서 `(0 - 1) / 600`은 −1이 아니라 **0**이에요. 정수 나눗셈은 0 쪽으로 버려서, 0초도 한 구간이 됐어요.

> [!quote]- 실행 기록 원본: 네 코드에 돌린 두 검사
> `./show study.ch15.SnapshotTests -Dreceipt=…`
> ```text out=unit/15-snapshot
> [구현 legacy]
> ✓ 영수증_글이_적어_둔_것과_같다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> [구현 tidy]
> ✓ 영수증_글이_적어_둔_것과_같다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> [구현 fixed]
> ✕ 영수증_글이_적어_둔_것과_같다
>     AssertionFailedError: 2줄이 달라요 ==> expected: <> but was: <- 초과 600초: 2구간 400원
>     + 초과 600초: 1구간 200원
>     - 초과 1200초: 3구간 600원
>     + 초과 1200초: 2구간 400원>
>     at SnapshotTests.java:27
> 발견 1, 성공 0, 실패 1, 건너뜀 0
> [구현 sloppy]
> ✕ 영수증_글이_적어_둔_것과_같다
>     AssertionFailedError: 3줄이 달라요 ==> expected: <> but was: <- 초과 0초: 무료
>     + 초과 0초: 1구간 200원
>     - 초과 600초: 2구간 400원
>     + 초과 600초: 1구간 200원
>     - 초과 1200초: 3구간 600원
>     + 초과 1200초: 2구간 400원>
>     at SnapshotTests.java:27
> 발견 1, 성공 0, 실패 1, 건너뜀 0
> ```
> `./show study.ch15.ReceiptPolicyTests -Dreceipt=…`
> ```text out=unit/15-policy
> [구현 legacy]
> ✓ 약속한_요금이_적힌다(long, String) > "0"초는 "무료"
> ✓ 약속한_요금이_적힌다(long, String) > "1"초는 "200원"
> ✕ 약속한_요금이_적힌다(long, String) > "600"초는 "200원"
>     AssertionFailedError: 초과 600초: 2구간 400원 ==> expected: <200원> but was: <400원>
>     at ReceiptPolicyTests.java:16
> ✓ 약속한_요금이_적힌다(long, String) > "601"초는 "400원"
> ✕ 약속한_요금이_적힌다(long, String) > "1200"초는 "400원"
>     AssertionFailedError: 초과 1200초: 3구간 600원 ==> expected: <400원> but was: <600원>
>     at ReceiptPolicyTests.java:16
> ✓ 약속한_요금이_적힌다(long, String) > "1201"초는 "600원"
> 발견 6, 성공 4, 실패 2, 건너뜀 0
> [구현 tidy]
> ✓ 약속한_요금이_적힌다(long, String) > "0"초는 "무료"
> ✓ 약속한_요금이_적힌다(long, String) > "1"초는 "200원"
> ✕ 약속한_요금이_적힌다(long, String) > "600"초는 "200원"
>     AssertionFailedError: 초과 600초: 2구간 400원 ==> expected: <200원> but was: <400원>
>     at ReceiptPolicyTests.java:16
> ✓ 약속한_요금이_적힌다(long, String) > "601"초는 "400원"
> ✕ 약속한_요금이_적힌다(long, String) > "1200"초는 "400원"
>     AssertionFailedError: 초과 1200초: 3구간 600원 ==> expected: <400원> but was: <600원>
>     at ReceiptPolicyTests.java:16
> ✓ 약속한_요금이_적힌다(long, String) > "1201"초는 "600원"
> 발견 6, 성공 4, 실패 2, 건너뜀 0
> [구현 fixed]
> ✓ 약속한_요금이_적힌다(long, String) > "0"초는 "무료"
> ✓ 약속한_요금이_적힌다(long, String) > "1"초는 "200원"
> ✓ 약속한_요금이_적힌다(long, String) > "600"초는 "200원"
> ✓ 약속한_요금이_적힌다(long, String) > "601"초는 "400원"
> ✓ 약속한_요금이_적힌다(long, String) > "1200"초는 "400원"
> ✓ 약속한_요금이_적힌다(long, String) > "1201"초는 "600원"
> 발견 6, 성공 6, 실패 0, 건너뜀 0
> [구현 sloppy]
> ✕ 약속한_요금이_적힌다(long, String) > "0"초는 "무료"
>     AssertionFailedError: 초과 0초: 1구간 200원 ==> expected: <무료> but was: <200원>
>     at ReceiptPolicyTests.java:16
> ✓ 약속한_요금이_적힌다(long, String) > "1"초는 "200원"
> ✓ 약속한_요금이_적힌다(long, String) > "600"초는 "200원"
> ✓ 약속한_요금이_적힌다(long, String) > "601"초는 "400원"
> ✓ 약속한_요금이_적힌다(long, String) > "1200"초는 "400원"
> ✓ 약속한_요금이_적힌다(long, String) > "1201"초는 "600원"
> 발견 6, 성공 5, 실패 1, 건너뜀 0
> ```

### 약속과 맞는 줄만 갱신해요

![[te-15-3_모두_갱신.svg]]

모두 갱신한 뒤에는 **제대로 고친 코드가 오히려 실패**해요. 결함이 정답 자리에 앉았으니까요. 갱신하기 전에 달라진 줄마다 물어요.

| 물음 | 이 장의 답 |
|---|---|
| 약속에 적힌 값인가요? | 600초는 200원, 1,200초는 400원. 맞아요. 0초는 무료여야 하니 틀려요 |
| 고치려던 줄인가요? | 두 줄만이에요. 나머지가 바뀌면 멈춰요 |
| 이미 나간 결과는요? | 더 받은 200원은 코드만 고쳐서 돌아오지 않아요. 따로 보정해요([[TE-11부_통합_프로젝트와_설계_면접#^te-42\|42장]]) |

> [!quote]- 실행 기록 원본: 갱신한 두 파일로 급하게 고친 코드를 확인
> ```text out=unit/15-update
> [두 줄만 고친 파일로 sloppy를 확인]
> ✕ 영수증_글이_적어_둔_것과_같다
>     AssertionFailedError: 1줄이 달라요 ==> expected: <> but was: <- 초과 0초: 무료
>     + 초과 0초: 1구간 200원>
>     at SnapshotTests.java:27
> 발견 1, 성공 0, 실패 1, 건너뜀 0
> [모두 갱신한 파일로 sloppy를 확인]
> ✓ 영수증_글이_적어_둔_것과_같다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> ```

### 글이 바뀌는 걸음은 한 번이어야 해요

![[te-15-4_고치는_차례.svg]]

걸음마다 따로 커밋해요. 정리와 수정을 한 커밋에 섞으면, 문제가 생겼을 때 무엇을 되돌릴지 알 수 없어요.

| 이름 | 정답을 어디서 얻나요 | 언제 써요 |
|---|---|---|
| **특성화 테스트** | 지금 코드가 내는 값 | 약속을 아직 모르는 옛 코드를 건드리기 전 |
| **회귀 테스트** | 약속, 그리고 실제로 났던 결함 | 고친 결함이 돌아오지 않게 |
| **TDD의 테스트** | 약속 | 아직 없는 동작을 만들기 전([[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-14\|14장]]) |

**정확히 말하면** 특성화 테스트는 임시 안전망이에요. 약속을 확인한 값은 회귀 테스트로 옮기고, 끝까지 약속을 찾지 못한 값은 "까닭 모름"이라고 적어 남겨요.

### 테스트를 시험해요: 고치기 전의 코드로 되돌려요

약속 테스트를 `-Dreceipt=legacy`로 돌려 600초와 1,200초가 실패하는지 확인해요. 통과하면 그 테스트는 결함을 지키지 못해요. 스냅샷은 파일의 한 줄을 일부러 바꿔 `1줄이 달라요`가 나오는지 봐요. 늘 초록색이면 파일을 읽지 않거나, 돌 때마다 파일을 새로 쓰고 있는 거예요.

### 무엇을 고를까요

| 상황 | 고를 것 | 조심할 것 |
|---|---|---|
| 출력이 긴 글이나 JSON | 승인 테스트(ApprovalTests 같은 도구) | 시각, 번호, 순서처럼 매번 바뀌는 것은 고정하거나 가려요 |
| 규칙이 몇 개로 정리됨 | 약속 테스트 | 경계값과 정답의 출처를 적어요 |
| 출력이 자주 바뀌는 화면 | 스냅샷을 쓰지 않아요 | 습관처럼 갱신하게 돼요 |
| 조금씩 옮기는 큰 코드 | 옛 코드와 새 코드를 같은 입력으로 비교 | 옛 결함까지 같아야 "같음"이에요. 고치는 것은 그다음이에요 |

> [!note]- 실험 카드: 스냅샷 갱신으로 숨은 새 결함
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 600초와 1,200초만 바뀌어요 |
> | 잘못될 경우 | 제시간에 반납한 사람에게 200원이 찍혀요 |
> | 실행 범위 | 영수증 함수와 승인 파일 |
> | 준비와 행동 | 네 가지 코드를 옛 글, 약속, 갱신한 글과 비교해요 |
> | 기대값의 출처 | 초과 요금의 약속. 옛 출력은 비교 기준일 뿐 정답이 아니에요 |
> | 오류 신호 | `3줄이 달라요`, `초과 0초: 1구간 200원 ==> expected: <무료>` |
> | 놓칠 수 있는 위험 | 여덟 개에 없는 시간, 이미 나간 영수증과 결제 |
> | 다음 확인 | 이미 더 받은 돈의 보정 [[TE-11부_통합_프로젝트와_설계_면접#^te-42|42장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 특성화 테스트는 지금 동작을 적어 변화를 알려주지만, 그 동작이 옳다고 말해 주지는 않아요.
2. 모양을 고칠 때는 적어 둔 글이 한 줄도 바뀌지 않아야 하고, 값을 고칠 때는 약속과 맞는 줄만 바뀌어야 해요.
3. 스냅샷은 달라진 줄을 하나씩 약속과 대조해 갱신해야 새 결함이 정답이 되지 않아요.

**직접 바꿔 볼 과제**: 여덟 개의 시간에 1,800초와 1,801초를 더해 옛 코드의 글을 적어 두세요. 두 줄 중 고쳐야 할 줄은 무엇이고, 약속한 값은 얼마인가요?

**면접 질문**: "테스트가 하나도 없는 레거시 코드를 수정해야 한다면 어떻게 시작합니까?" → [[TE_면접_질문#^iv-15|면접 질문 15]]

문제 풀기는 [[TE_연습문제#^ex-15|연습문제 15]].

**다음 장으로 넘어갈 기준**: 가지고 있는 옛 메서드 하나의 지금 출력을 파일로 적고, 그중 약속을 아는 줄과 모르는 줄을 나눌 수 있으면 넘어가요.

### 출처

- 특성화 테스트는 Michael Feathers의 『Working Effectively with Legacy Code』에서 나온 이름이에요. 정리한 글: [Characterization test](https://en.wikipedia.org/wiki/Characterization_test).
- [ApprovalTests.Java](https://github.com/approvals/ApprovalTests.Java): 출력을 파일로 승인하는 도구. 이 장의 실습은 도구 없이 `Files.readAllLines`만 썼어요.
- [Java 21 언어 명세, 정수 나눗셈](https://docs.oracle.com/javase/specs/jls/se21/html/jls-15.html#jls-15.17.2): 0 쪽으로 버려요.
- 직접 실행: `study.ch15`. **증거의 수준**: 한 JVM. 옛 코드는 이 책이 만든 예제예요.

---
