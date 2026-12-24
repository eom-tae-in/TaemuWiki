---
tags: [java, spring, kotlin]
---
# 8부. 동시 실행과 메시지와 캐시의 재현성 ^part-8

이전: [[TE-7부_외부_API와_메시지_계약|7부]] · [[TE_학습_로드맵|학습 로드맵]] · 다음: [[TE-9부_테스트가_결함을_찾아내는_능력|9부]]

> [!abstract] 8부에서 할 수 있게 되는 일
> "가끔 두 명이 빌려요", "가끔 보상이 두 번 나가요" 같은 사고는 **일이 벌어진 순서** 때문에 생겨요. 8부에서는 그 순서를 테스트가 직접 정해요. 두 요청을 겹치게 하고, 프로세스를 정말 죽였다가 켜고, 메시지를 거꾸로 보내요. 그래서 **돌릴 때마다 같은 결과**가 나와요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-28\|28장]] | 동시 요청을 어떻게 같은 순간에 맞출까? | 두 요청을 원하는 자리에서 만나게 하고 결과를 모두 모아요 |
| [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-29\|29장]] | 두 번의 성공은 중복 승인일까? | 답의 수, 승인 번호, 지금 상태, 이력을 나눠서 확인해요 |
| [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-30\|30장]] | 처리가 끝날 때까지 얼마나 기다릴까? | 자는 대신 끝났다는 증거를 기다려요 |
| [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31\|31장]] | 재시작, 중복, 순서 역전은 어떻게 시험할까? | 죽을 자리와 도착 순서를 골라 되풀이해요 |

> [!note] 실습은 `_실습/backend/`와 `_실습/messaging/`에 있어요
> 모두 도커가 필요해요. [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-28|28장]]과 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-29|29장]], [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]]의 캐시는 backend에서 `./show bike.ch28.LuckTests`처럼, Kafka를 쓰는 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-30|30장]]과 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]]은 messaging에서 `./show message.ch30.WaitingTests`처럼 돌려요. 승인 코드는 5부와 6부에서, 보상 코드는 [[TE-7부_외부_API와_메시지_계약#^te-27|27장]]에서 만든 것을 그대로 써요.

---

## 28장. 동시 요청을 어떻게 같은 순간에 맞출까? ^te-28

### 먼저 답부터

**두 요청이 같은 값을 읽은 자리에서 서로를 기다리게 해요. 잠깐 자면서 시간이 맞기를 바라지 않고, 순서를 정해 줘요.**

![[te-28-1_읽은_뒤_만난다.svg]]

- 겹치지 않은 시험은 결함이 있어도 **그냥 통과해요.**
- 먼저 잠그는 코드에는 이 방법을 쓸 수 없어요. **둘째가 기다리는 것**을 확인해요.
- 두 요청의 답과 오류를 **하나도 버리지 말고** 모아요.

### 어떤 일이 있었나요

> B17을 두 명이 빌렸어요. 동시에 빌리는 테스트가 있었고 늘 초록색이었어요. 열어 보니 스레드를 두 개 만들어 하나씩 부르고 있었어요. 둘째가 시작할 때 첫째는 이미 끝나 있었고, 둘은 **한 번도 겹친 적이 없었어요.**

이 장을 마치면 동시성 테스트를 보고 "이 둘은 정말 여기서 겹쳐요"라고 짚을 수 있어요. 트랜잭션([[TE-6부_저장소와_트랜잭션_테스트#^te-21|21장]])과 진짜 DB([[TE-6부_저장소와_트랜잭션_테스트#^te-22|22장]])를 알면 돼요.

### 지킬 약속: 자전거 한 대는 한 명만 빌려요

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | U1의 k1과 U2의 k2가 모두 A 지역의 B17을 요청 |
| 처음 상태 | B17은 빌릴 수 있음, 버전 7 |
| 일어나는 일 | 두 요청이 모두 버전 7을 읽은 다음에 바꾸기 시작함 |
| 기대 결과 | 한 명은 승인, 한 명은 `BIKE_UNAVAILABLE`, B17은 `HELD` 8, 승인 1건 |
| 있으면 안 되는 일 | 두 명 모두 승인, 두 명 모두 실패, 끝나지 않는 테스트 |

### 겹치지 않으면 결함도 안 나와요

이 코드는 **읽을 때만** 비었는지 확인하고, 바꿀 때는 묻지 않아요. 둘이 함께 읽으면 둘 다 빌려요.

```java src=UncheckedDesk#wrong
@Transactional
public Approval approve(ApproveCommand c) {
    Bike bike = bikes.findById(c.bikeId()).orElseThrow();
    if (bike.state() == Bike.State.HELD) throw new Refused(Code.BIKE_UNAVAILABLE);

    jdbc.sql("""
            UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
            WHERE tenant_id = ? AND bike_id = ?""")  // 결함: 조건이 없어요
            .params(c.tenant(), c.bikeNumber()).update();
    return save(c);
}
```

#### 실행 직전: 네 방법으로 100번씩 돌리면 몇 번이나 드러날까요?

차례로 부르기, 5ms 늦게 보내기, 함께 출발하기, 읽은 뒤 만나기예요.

#### 실행 직후: 5ms 차이로도 거의 다 놓쳤어요

![[te-28-2_몇_번_드러나나.svg]]

함께 출발만 해도 거의 다 드러났어요. 읽고 쓰는 사이에 DB를 몇 번 오가느라 틈이 넓었기 때문이에요. 하지만 같은 실험을 두 번 했더니 한 번은 100번 모두, 다른 한 번은 99번이었어요. **결함이 있는데도 통과한 한 번**이 있었다는 뜻이에요. 읽은 뒤에 만나게 하면 둘 다 읽었다는 것이 정해지니 운에 기대지 않아요. 두 번 다 100번이었어요.

> [!quote]- 코드와 실행 기록 원본: 네 가지 방법
> ```java src=LuckTests#ways
> count("5ms 늦게 보내기", () -> Two.run(
>         () -> desk.approve(U1),
>         () -> { Thread.sleep(5); return desk.approve(U2); }));
> 
> var line = new CyclicBarrier(2);                    // 출발선에서만 만나요
> count("함께 출발하기", () -> Two.run(
>         () -> { line.await(); return desk.approve(U1); },
>         () -> { line.await(); return desk.approve(U2); }));
> 
> count("읽은 뒤 만나기", () -> {
>     Meeting.bothAfter("findById");                  // 둘 다 읽은 자리에서 만나요
>     return Two.run(() -> desk.approve(U1), () -> desk.approve(U2));
> });
> ```
> ```text out=backend/28-luck
>   차례로 부르기: 100번 중 0번 드러남
>   5ms 늦게 보내기: 100번 중 3번 드러남
>   함께 출발하기: 100번 중 99번 드러남
>   읽은 뒤 만나기: 100번 중 100번 드러남
> ✓ 백_번_가운데_몇_번
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> ```

### 배리어는 둘이 모여야 열리는 문이에요

**배리어**(`CyclicBarrier`)는 정한 수가 모두 올 때까지 먼저 온 쪽을 세워 둬요. 저장소에서 자전거를 읽고 돌아오는 자리에 이 문을 놓았어요.

**코드: 읽기를 마친 둘을 만나게 해요**

```java src=Meeting#meet
/** 처음 온 둘만 서로 기다려요. 진 쪽이 다시 읽을 때는 그냥 지나가요. */
public static void bothAfter(String name) {
    var barrier = new CyclicBarrier(2);
    var turn = new AtomicInteger();
    after(name, () -> {
        if (turn.getAndIncrement() < 2) barrier.await(5, SECONDS);
    });
}
```

**코드: 두 사람을 보내고 네 가지를 확인해요**

```java src=MeetAfterReadTests#c03
@RepeatedTest(5) void 둘_다_비었다고_읽어도_한_명만_빌린다() throws Exception {
    Meeting.bothAfter("findById");

    var told = Two.run(() -> approve("U1", "k1"), () -> approve("U2", "k2"));

    assertAll(told.toString(),
            () -> assertEquals(1, Two.count(told, "승인"), "승인"),
            () -> assertEquals(1, Two.count(told, "거절 BIKE_UNAVAILABLE"), "거절"),
            () -> assertEquals("HELD 8", Seed.bike(jdbc, "A", "B17")),
            () -> assertEquals(1, Seed.approvals(jdbc), "저장된 승인"));
}
```

- `findById`는 자전거를 읽는 메서드예요. 이 메서드를 **마친 자리**에서 만나니, 만났다면 둘 다 버전 7을 본 거예요.
- 진 쪽은 다시 읽으러 와요. 그때는 상대가 없으니 처음 온 둘만 기다리게 해요.
- `await`에는 5초 제한을 둬요. 제한이 없으면 한쪽이 못 왔을 때 테스트가 영영 서 있어요.

> [!note]- 더 깊이: 제품 코드를 고치지 않고 끼어드는 방법
> 스프링이 저장소를 만들어 건네기 직전에 얇은 껍데기로 감싸요. `BeanPostProcessor`가 그 자리를 주는 스프링의 기능이에요. 제품 코드에는 테스트를 위한 줄이 한 줄도 없어요.
> ```java src=Meeting#wrap
> @TestConfiguration(proxyBeanMethods = false)
> public static class Config {
>     @Bean static BeanPostProcessor meetingPoint() {
>         return new BeanPostProcessor() {
>             @Override public Object postProcessAfterInitialization(Object bean, String name) {
>                 return bean instanceof BikeRepository real ? wrap(real) : bean;
>             }
>         };
>     }
> }
> private static Object wrap(BikeRepository real) {
>     InvocationHandler then = (proxy, m, args) -> {
>         Object result;
>         try { result = m.invoke(real, args); }
>         catch (InvocationTargetException e) { throw e.getCause(); }
>         if (m.getName().equals(method)) stop.here();            // 여기서 만나요
>         return result;
>     };
>     return Proxy.newProxyInstance(real.getClass().getClassLoader(), new Class<?>[]{BikeRepository.class}, then);
> }
> ```
> 감쌀 수 있는 것은 메서드의 **앞과 뒤**뿐이에요. 메서드 한가운데에서 만나게 하려면 코드를 나누거나 끼어들 자리를 따로 만들어야 해요.

### 먼저 잠그는 코드는 만날 수 없어요

`SELECT … FOR UPDATE`는 읽으면서 그 줄을 잠가요. 다른 쪽은 **읽지도 못하고** 기다려요.

```java src=LockFirst#lock
@Transactional(rollbackFor = Exception.class)
public Approval approve(ApproveCommand c) throws Exception {
    var bike = jdbc.sql("""
            SELECT bike_state, version_no FROM bike
            WHERE tenant_id = ? AND bike_id = ? FOR UPDATE""")  // 읽으면서 잠가요
            .params(c.tenant(), c.bikeNumber()).query().singleRow();
    hook.locked();
    if (bike.get("bike_state").equals("HELD"))
        throw new Refused(Code.BIKE_UNAVAILABLE);
    return hold(c, (int) bike.get("version_no") + 1);
}
```

![[te-28-3_잠그면_못_만난다.svg]]

여기에 "둘 다 잠근 뒤에 만나자"는 배리어를 놓으면 첫째는 둘째를, 둘째는 첫째의 잠금을 기다려요. 제한 시간이 지나 둘 다 오류로 끝나요. **제품 코드는 멀쩡한데 테스트가 만든 막힘**이에요.

그래서 확인하는 것을 바꿔요. 첫째가 잠근 것을 보고, 둘째를 보내고, 둘째가 **정말 기다리는지** DB에 물어본 다음 첫째를 놓아줘요.

**코드: 기다리는 것을 확인하고 놓아줘요**

```java src=LockFirstTests#wait
@Test void 첫째가_잠근_뒤_둘째를_보내고_기다리는지_본다() throws Exception {
    var firstLocked = new CountDownLatch(1);
    var go = new CountDownLatch(1);
    desk.whenLocked(() -> { firstLocked.countDown(); go.await(5, SECONDS); });

    try (var workers = Executors.newFixedThreadPool(2)) {
        var first = workers.submit(() -> Two.run1(() -> desk.approve(U1)));
        assertTrue(firstLocked.await(5, SECONDS), "첫째가 잠그지 못함");
        var second = workers.submit(() -> Two.run1(() -> desk.approve(U2)));
        DbWatch.untilWaiting(1);  // 둘째가 정말 줄 앞에서 기다려요
        go.countDown();

        assertEquals(List.of("승인 R-k1 B17@8", "거절 BIKE_UNAVAILABLE"),
                List.of(first.get(5, SECONDS), second.get(5, SECONDS)));
    }
}
```

**래치**(`CountDownLatch`)는 한 번 열리면 닫히지 않는 문이에요. 여기서는 "첫째가 잠갔다"와 "이제 가도 된다"를 알리는 데 하나씩 썼어요.

> [!quote]- 코드와 실행 기록 원본: 기다리는 트랜잭션 세기와 막힌 배리어
> MySQL은 누가 누구의 잠금을 기다리는지 `performance_schema.data_lock_waits`에 보여 줘요.
> ```java src=DbWatch#watch
> /** 기다리는 쪽이 n개가 될 때까지 많아야 5초를 봐요. */
> static void untilWaiting(int n) throws Exception {
>     var end = Instant.now().plusSeconds(5);
>     while (Instant.now().isBefore(end)) {
>         int waiting = MySqlConfig.root().sql("SELECT COUNT(*) FROM performance_schema.data_lock_waits")
>                 .query(Integer.class).single();
>         if (waiting == n) return;
>         Thread.sleep(20);
>     }
>     throw new AssertionError("5초 안에 기다리는 트랜잭션이 " + n + "개가 되지 않음");
> }
> ```
> ```java src=LockFirstTests#never
> @Test void 잠근_뒤에_만나자고_하면_아무도_못_온다() throws Exception {
>     var barrier = new CyclicBarrier(2);
>     // 둘 다 잠가야 열리는 배리어
>     desk.whenLocked(() -> barrier.await(2, SECONDS));
> 
>     var told = Two.run(() -> desk.approve(U1), () -> desk.approve(U2));
> 
>     assertEquals(1, Two.count(told, "승인"), told.toString());
> }
> ```
> ```text out=backend/28-lock
> ✕ 잠근_뒤에_만나자고_하면_아무도_못_온다
>     AssertionFailedError: [오류 TimeoutException, 오류 BrokenBarrierException] ==> expected: <1> but was: <0>
>     at LockFirstTests.java:33
> ✓ 첫째가_잠근_뒤_둘째를_보내고_기다리는지_본다
> 발견 2, 성공 1, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

### 결과를 버리면 아무도 못 빌려도 통과해요

연결 풀의 크기를 하나로 줄였어요. 첫째가 연결을 쥐고 만남을 기다리는 동안 둘째는 연결을 얻지 못해요.

![[te-28-4_버린_결과.svg]]

**코드: 허술한 검사. 돌려받은 것을 버려요**

```java src=PoolTests#ignore
@Test void 결과를_버리는_테스트() {
    try (var workers = Executors.newFixedThreadPool(2)) {
        workers.submit(() -> ask("U1", "k1"));  // 결함: 돌려받은 Future를 버려요
        workers.submit(() -> ask("U2", "k2"));
    }
    assertTrue(Seed.approvals(jdbc) <= 1, "두 명이 빌렸어요");
}
```

**코드: 두 작업의 끝을 모두 글자로 모아요**

```java src=Two#run
/** 둘 다 끝나야 돌아와요. 승인도, 거절도, 뜻밖의 오류도 글자로 모아요. */
public static List<String> run(Work first, Work second) throws Exception {
    try (var workers = Executors.newFixedThreadPool(2)) {
        var a = workers.submit(() -> told(first));
        var b = workers.submit(() -> told(second));
        return List.of(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS));
    }
}
public static String run1(Work work) { return told(work); }
static String told(Work work) {
    try {
        Approval a = work.call();
        return "승인 " + a.number() + " " + a.bikeNumber() + "@" + a.heldVersion();
    } catch (Refused r) {
        return "거절 " + r.code;
    } catch (Throwable t) {
        return "오류 " + root(t).getClass().getSimpleName();
    }
}
```

다른 스레드에서 난 예외는 `Future` 안에 들어 있어요. `get()`을 부르지 않으면 **아무도 알려 주지 않아요.** 승인도 거절도 오류도 글자로 바꿔 모으면 실패 메시지에 둘의 끝이 함께 나와요.

```text out=backend/28-pool lines=2-4
✕ 결과를_모두_모으는_테스트
    AssertionFailedError: [오류 TimeoutException, 오류 SQLTransientConnectionException] ==> expected: <1> but was: <0>
    at PoolTests.java:37
```

기다리는 일마다 제한을 따로 둬요. 어디서 멈췄는지가 오류 이름으로 드러나요.

| 기다리는 것 | 제한 | 넘으면 나오는 것 |
|---|---|---|
| 상대를 만나기 | `await(5, SECONDS)` | `TimeoutException`, 함께 기다리던 쪽은 `BrokenBarrierException` |
| DB 연결 얻기 | Hikari `connection-timeout` | `SQLTransientConnectionException` |
| 줄 잠금 얻기 | MySQL `innodb_lock_wait_timeout` | 잠금 대기 시간 초과 오류 |
| 두 작업이 끝나기 | `get(20, SECONDS)` | `TimeoutException` |

> [!warning]- 더 깊이: 연결은 작업자 수보다 많아야 해요
> 작업자 둘이면 연결도 둘일 것 같지만, 요청 하나가 연결을 둘 쓰기도 해요. 실패해도 남는 기록을 `REQUIRES_NEW`로 따로 적으면([[TE-6부_저장소와_트랜잭션_테스트#^te-21|21장]]) 바깥 트랜잭션이 연결을 쥔 채 하나를 더 빌려요. 테스트가 중간에 상태를 조회하는 연결도 있어요. 풀이 모자라서 난 실패는 제품의 결함이 아닐 수 있지만, 운영의 풀 크기가 비슷하다면 **진짜 사고의 예고**이기도 해요.
>
> 테스트 메서드에 `@Transactional`을 붙이면 준비한 데이터가 커밋되지 않아서 다른 스레드에는 보이지 않아요([[TE-6부_저장소와_트랜잭션_테스트#^te-21|21장]]). 동시성 테스트의 준비는 커밋해 두고, 끝난 뒤 새 연결로 읽어요.

> [!warning]- Kotlin이라면: runTest만으로는 스레드가 겹치지 않아요
> `runTest` 안에서 띄운 코루틴은 **한 스레드에서 번갈아** 돌아요. 점수를 80만 번 더해도 하나도 잃지 않아요. 진짜 스레드 여러 개(`Dispatchers.Default`)에 나누면 잃기도 하는데, 그것도 돌릴 때마다 달라요.
> ```kotlin src=RunTestIsOneThread#points
> // 결함: 스레드 둘이 함께 쓰면 잃어요
> class Points { var total = 0; fun add() { total++ } }
> 
> private suspend fun addMany(points: Points, where: CoroutineDispatcher?) = coroutineScope {
>     repeat(8) { launch(where ?: coroutineContext) { repeat(100_000) { points.add() } } }
> }
> @Test fun a_runTest_안에서만() = runTest {
>     val points = Points()
>     addMany(points, null)
>     assertEquals(800_000, points.total)
> }
> @Test fun b_진짜_여러_스레드에서() = runTest {
>     val points = Points()
>     addMany(points, Dispatchers.Default)  // 스레드 여러 개에 나눠요
>     assertEquals(800_000, points.total)
> }
> ```
> ```text out=unit/28-kotlin
> 5번 ✓ a_runTest_안에서만
> 4번 ✓ b_진짜_여러_스레드에서
> 1번 ✕ b_진짜_여러_스레드에서
> ```
> `runTest`는 시간을 건너뛰는 도구예요([[TE-7부_외부_API와_메시지_계약#^te-26|26장]]). 스레드 사이의 순서를 시험할 때는 진짜 스레드에 배리어를 놓아요.

### 테스트를 시험해요: 다섯 번 모두 실패해야 해요

`-Ddesk=unchecked`로 결함을 켜고 같은 시험을 다섯 번 되풀이한 것을 다섯 판 돌렸어요. **25번 모두** 실패했고, 맞는 코드는 25번 모두 통과했어요. 가끔만 실패한다면 만나는 자리가 틀린 거예요.

```text out=backend/28-unchecked lines=1-5
✕ 둘_다_비었다고_읽어도_한_명만_빌린다 > repetition 1 of 5
    MultipleFailuresError: [승인 R0ea17ff1 B17@8, 승인 R9196fd61 B17@9] (4 failures)
    	org.opentest4j.AssertionFailedError: 승인 ==> expected: <1> but was: <2>
    	org.opentest4j.AssertionFailedError: 거절 ==> expected: <1> but was: <0>
    	org.opentest4j.AssertionFailedError: expected: <HELD 8> but was: <HELD 9>
```

`TimeoutException`으로 실패했다면 결함을 잡은 것이 아니라 둘이 만나지 못한 거예요.

> [!quote]- 실행 기록 원본: 다섯 판씩
> 맞는 코드예요.
> ```text out=backend/28-five
> 5번 ✓ 둘_다_비었다고_읽어도_한_명만_빌린다 > repetition 1 of 5
> 5번 ✓ 둘_다_비었다고_읽어도_한_명만_빌린다 > repetition 2 of 5
> 5번 ✓ 둘_다_비었다고_읽어도_한_명만_빌린다 > repetition 3 of 5
> 5번 ✓ 둘_다_비었다고_읽어도_한_명만_빌린다 > repetition 4 of 5
> 5번 ✓ 둘_다_비었다고_읽어도_한_명만_빌린다 > repetition 5 of 5
> ```
> 확인하지 않는 결함이에요.
> ```text out=backend/28-five-bad
> 5번 ✕ 둘_다_비었다고_읽어도_한_명만_빌린다 > repetition 1 of 5
> 5번 ✕ 둘_다_비었다고_읽어도_한_명만_빌린다 > repetition 2 of 5
> 5번 ✕ 둘_다_비었다고_읽어도_한_명만_빌린다 > repetition 3 of 5
> 5번 ✕ 둘_다_비었다고_읽어도_한_명만_빌린다 > repetition 4 of 5
> 5번 ✕ 둘_다_비었다고_읽어도_한_명만_빌린다 > repetition 5 of 5
> ```

### 무엇을 고를까요

| 코드의 모양 | 테스트가 정할 순서 | 확인할 것 |
|---|---|---|
| 읽고 나서 조건을 달아 바꿈 | 둘 다 **읽은 뒤** 만남 | 한쪽은 0행, 한 명만 승인 |
| 먼저 잠그고 읽음 | 첫째가 **잠근 뒤** 둘째를 보냄 | 둘째가 기다리다 새 값을 봄 |
| 유일 제약에 맡김 | 둘 다 **저장하기 직전** 만남 | 한쪽은 제약 위반, 앞에서 바꾼 것도 되돌아감 |
| 어디서 겹칠지 모름 | 많이 되풀이하기 | 통과가 "없다"는 뜻은 아님. 찾으면 자리를 정해 다시 씀 |

순서를 정하는 시험은 **내가 떠올린 순서**만 확인해요. 떠올리지 못한 순서는 되풀이하는 시험이나 도구(jcstress 같은)가 찾을 수 있어요.

> [!note]- 실험 카드: 같은 자전거를 둘이 빌리기
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | B17은 한 명만 빌려요 |
> | 잘못될 경우 | 두 명이 같은 자전거 앞에서 만나요 |
> | 실행 범위 | 서비스와 진짜 MySQL, 스레드 둘 |
> | 준비와 행동 | 커밋해 둔 데이터로 시작하고, 둘 다 읽은 자리에서 만나요 |
> | 기대값의 출처 | "자전거마다 한 명"이라는 업무 약속 |
> | 오류 신호 | 승인 2, 또는 `HELD` 9 |
> | 놓칠 수 있는 위험 | 서버가 둘일 때. 배리어를 놓지 않은 자리의 겹침 |
> | 다음 확인 | 같은 요청이 겹칠 때와 서버 둘은 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-29|29장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 동시성 테스트는 두 요청이 같은 값을 읽은 자리에서 만나게 해서 순서를 정해요.
2. 먼저 잠그는 코드에는 배리어 대신, 첫째가 잠근 뒤 둘째가 기다리는 것을 확인해요.
3. 모든 기다림에 제한을 두고, 두 작업의 답과 오류를 모두 모아 함께 보여 줘요.

**직접 바꿔 볼 과제**: `Meeting.bothAfter("findById")`를 `bothAfter("hold")`로 바꾸고 돌려 보세요. 왜 `TimeoutException`이 나올까요?

**면접 질문**: "동시성 테스트를 어떻게 재현 가능하게 만듭니까?" → [[TE_면접_질문#^iv-28|면접 질문 28]]

문제 풀기는 [[TE_연습문제#^ex-28|연습문제 28]].

**다음 장으로 넘어갈 기준**: 여러분의 코드에서 두 요청이 만나야 할 자리를 한 곳 짚고, 배리어를 쓸 수 있는지 없는지 말하면 넘어가요.

### 출처

- [JDK 21 CyclicBarrier](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CyclicBarrier.html): 하나가 시간 초과로 떠나면 함께 기다리던 쪽은 `BrokenBarrierException`을 받아요.
- [MySQL 8.4 data_lock_waits 표](https://dev.mysql.com/doc/refman/8.4/en/performance-schema-data-lock-waits-table.html): 어떤 잠금 요청이 누구의 잠금에 막혔는지 보여 주는 표예요.
- 직접 실행: `bike.ch28`, `study.ch28`, MySQL 8.4.13, Spring Boot 4.1.3, JDK 21.0.13. **증거의 수준**: 한 자바 프로세스와 진짜 DB. 방법마다 드러난 횟수는 이 컴퓨터의 값이에요.

---

## 29장. 두 번의 성공은 중복 승인일까? ^te-29

### 먼저 답부터

**성공한 답의 수로는 알 수 없어요. 승인 번호가 서로 다르면 중복이고, 같은 번호가 두 번이면 같은 답을 다시 준 거예요.**

![[te-29-1_성공_두_번의_뜻.svg]]

- 답, 승인 번호, 지금 상태, 지난 기록은 **서로 다른 질문**에 답해요.
- 진 쪽은 거절만 받으면 끝이 아니에요. **바꾼 것이 모두 되돌아갔는지** 봐요.
- 커밋했는지 모르면 실패로 적지 않고 **같은 키로 다시** 물어요.

### 어떤 일이 있었나요

> "승인 성공이 두 번 떴다"는 알림이 하루에 수십 번 왔어요. 대부분은 화면이 느려서 사용자가 버튼을 두 번 누른 것이었고, 두 답의 승인 번호가 같았어요. 그 사이에 번호가 **다른** 두 건이 섞여 있었는데 아무도 열어 보지 않았어요. 알림이 답의 수만 세고 있었어요.

이 장을 마치면 "두 번 됐어요"라는 말을 듣고 무엇부터 조회할지 정할 수 있어요. 멱등 키([[TE-1부_테스트가_알려_주는_것#^te-03|03장]])와 배리어([[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-28|28장]])를 알면 돼요.

### 지킬 약속: 같은 요청에는 같은 답, 다른 요청은 하나만

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 지역, 사용자, 멱등 키, 자전거 번호 |
| 처음 상태 | A의 B17과 B18, B의 B17이 모두 버전 7 |
| 일어나는 일 | 같은 요청 또는 다른 요청이 끝나기 전에 겹침 |
| 기대 결과 | 같은 요청은 같은 승인 번호, 다른 사람은 한 명만, 같은 키의 다른 자전거는 `KEY_REUSED` |
| 있으면 안 되는 일 | 번호가 다른 승인 두 건, 진 쪽이 잡은 채 남은 자전거 |

### 성공한 답이 아니라 서로 다른 승인을 세요

U1이 k1로 B17을 두 번 눌렀고 두 요청이 겹쳤어요. 같은 장면을 두 가지로 세 봐요.

**코드: 허술한 검사와 맞는 검사**

```java src=TwoOkTests#count
@Test void 성공한_답의_수를_센다() throws Exception {
    var told = Two.run(() -> approve(k1), () -> approve(k1));
    assertEquals(1, Two.count(told, "승인"), told.toString());
}
@Test void 서로_다른_승인의_수를_센다() throws Exception {
    var told = Two.run(() -> approve(k1), () -> approve(k1));
    assertEquals(2, Two.count(told, "승인"), told.toString());  // 둘 다 답을 받고
    assertEquals(1, Set.copyOf(told).size(), told.toString());  // 같은 승인이에요
    assertEquals(1, Seed.approvals(jdbc));
}
```

그리고 결함도 하나 준비했어요. 졌을 때 **다시 보지 않고** 바로 거절하는 코드예요.

```java src=TwoOkTests#once
Approval approve(ApproveCommand c) {
    if (!"once".equals(System.getProperty("desk"))) return desk.approve(c);
    return attempt.tryOnce(c);                  // 결함: 져도 다시 보지 않아요
}
```

#### 실행 직전: 두 검사는 맞는 코드와 결함에서 어떻게 될까요?

"성공은 하나여야 한다"는 검사가 맞는 코드를 통과시킬지 먼저 적어 보세요.

#### 실행 직후: 허술한 검사는 거꾸로 답했어요

| 세는 것 | 맞는 코드 | 다시 보지 않는 결함 |
|---|---|---|
| 성공한 답의 수 | ✕ 실패 (헛경보) | ✓ 통과 (놓침) |
| 서로 다른 승인의 수 | ✓ 통과 | ✕ 실패로 잡음 |

결함에서는 첫 요청이 승인됐는데 같은 사람의 둘째 요청이 "이미 빌린 자전거"라는 답을 받아요. 사용자는 **빌리고도 실패한 화면**을 봐요. 맞는 코드에서 진 쪽은 새 트랜잭션에서 다시 읽고, 자기 키의 승인이 있으면 그것을 돌려줘요.

> [!quote]- 실행 기록 원본: 맞는 코드와 결함
> ```text out=backend/29-ok
> ✓ 서로_다른_승인의_수를_센다
> ✕ 성공한_답의_수를_센다
>     AssertionFailedError: [승인 R1de81d05fb8845b4870b B17@8, 승인 R1de81d05fb8845b4870b B17@8] ==> expected: <1> but was: <2>
>     at TwoOkTests.java:37
> 발견 2, 성공 1, 실패 1, 건너뜀 0
> 종료 코드 1
> ```
> ```text out=backend/29-once
> ✕ 서로_다른_승인의_수를_센다
>     AssertionFailedError: [거절 BIKE_UNAVAILABLE, 승인 R66ded021cd384a79a280 B17@8] ==> expected: <2> but was: <1>
>     at TwoOkTests.java:41
> ✓ 성공한_답의_수를_센다
> 발견 2, 성공 1, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

### 진 쪽이 잡은 자전거까지 풀려야 해요

U1이 같은 k1로 B17과 B18을 동시에 요청했어요(C08). 자전거가 달라서 **둘 다 잡는 데 성공해요.** 부딪히는 것은 승인을 적을 때예요. 한 키로 승인 두 건을 적을 수 없다는 유일 제약이 하나를 막아요.

![[te-29-2_진_쪽도_풀린다.svg]]

```java src=CasesC#c08
@Test @DisplayName("C08 같은 키로 두 자전거를 동시에") void c08() throws Exception {
    Meeting.bothAfter("hold");  // 둘 다 자기 자전거를 잡은 다음에 만나요

    var told = Two.run(() -> ask("U1", "k1", "B17"), () -> ask("U1", "k1", "B18"));

    assertEquals(1, Two.count(told, "거절 KEY_REUSED"), told.toString());
    boolean first = told.get(0).startsWith("승인");
    // 진 쪽은 풀렸어요
    state(first ? "HELD 8" : FREE, first ? FREE : "HELD 8", 1);
}
```

만나는 자리가 `hold`(자전거를 바꾼 뒤)라서 **둘 다 정말 잡았다는 것**이 정해져요. 만나지 않으면 한쪽이 먼저 끝나고, 둘째는 "이미 쓴 키"라는 답만 받고 자전거를 잡아 보지도 않아요. 그러면 풀리는지는 시험하지 않은 거예요. 키를 먼저 예약하는 구현이라면 부딪히는 자리가 앞으로 옮겨 가니 만나는 자리도 바꿔야 해요.

### 열두 장면을 두 DB에서 똑같이 돌려요

시나리오는 한 클래스에 쓰고, 어느 DB에 붙을지만 자식 클래스가 정해요.

```java src=PostgresCasesTest
@Import(PostgresConfig.class) class PostgresCasesTest extends CasesC {}
```

| 장면 | 끝난 뒤 | MySQL | PostgreSQL |
|---|---|---|---|
| C01 처음 승인 | 201, B17만 `HELD` 8 | ✓ | ✓ |
| C02 답을 잃고 다시 보냄 | 같은 승인 번호 | ✓ | ✓ |
| C03 다른 두 사람이 같은 자전거 | 한 명 승인, 한 명 거절 | ✓ | ✓ |
| C04 같은 키로 다른 자전거 | `KEY_REUSED`, B18 그대로 | ✓ | ✓ |
| C05 다른 지역 | 403, 바뀐 것 없음 | ✓ | ✓ |
| C06 저장 전에 실패하고 다시 | 처음으로 돌아갔다가 1건 | ✓ | ✓ |
| C07 같은 요청 둘이 겹침 | 두 답의 번호가 같음 | ✓ | ✓ |
| C08 같은 키로 두 자전거를 동시에 | 하나만 승인, 다른 자전거는 풀림 | ✓ | ✓ |
| C09 두 사람이 같은 키 | 둘 다 승인 | ✓ | ✓ |
| C10 늦은 작업 | 0행, 버전 9 그대로 | ✓ | ✓ |
| C11 반납하고 다른 사람이 빌린 뒤 옛 요청 | 옛 승인 8을 돌려주고 `HELD` 10 유지 | ✓ | ✓ |
| C12 커밋했는지 모름 | 두 경우 모두 1건 | ✓ | ✓ |

장면마다 데이터를 새로 만들고, 끝나면 **세 자전거와 승인 수를 모두** 봐요. 바뀌면 안 되는 옆의 B18과 B 지역까지 함께 보는 거예요.

```java src=CasesC#helpers
Approval ask(String rider, String key, String bike) {
    return desk.approve(new ApproveCommand("A", rider, key, bike));
}
void state(String b17, String b18, int approvals) {
    assertAll(() -> assertEquals(b17, Seed.bike(jdbc, "A", "B17"), "A의 B17"),
            () -> assertEquals(b18, Seed.bike(jdbc, "A", "B18"), "A의 B18"),
            () -> assertEquals(FREE, Seed.bike(jdbc, "B", "B17"), "B의 B17"),
            () -> assertEquals(approvals, Seed.approvals(jdbc), "승인"));
}
static final String FREE = "AVAILABLE 7";       // 아무도 안 빌린 처음 상태
```

**답을 정말 잃는 장면**(C02)은 소켓을 직접 열어 요청만 보내고, 커밋된 것을 본 뒤 답을 읽지 않고 끊었어요.

```java src=CasesC#c02
@Test @DisplayName("C02 답을 잃고 다시 보냄") void c02() throws Exception {
    try (var socket = new Socket("localhost", port)) {
        socket.getOutputStream().write(rawRequest("k1"));
        until(() -> Seed.approvals(jdbc) == 1);         // 커밋된 것을 보고
    }                                                   // 답을 읽지 않고 끊어요
    String first = jdbc.sql("SELECT approval_id FROM approval")
            .query(String.class).single();

    assertEquals(first, ask("U1", "k1", "B17").number());
    state("HELD 8", FREE, 1);
}
```

**늦은 작업**(C10)은 7을 읽은 자리에 세워 두고 그 사이에 빌리고 반납했어요. 상태만 보면 다시 `AVAILABLE`이라 빌려도 될 것 같지만, 그 7은 **지난 번 대여의 이야기**예요.

![[te-29-5_늦은_7.svg]]

> [!quote]- 코드와 실행 기록 원본: 나머지 장면
> ```java src=CasesC#c07
> @Test @DisplayName("C07 같은 요청 둘이 겹침") void c07() throws Exception {
>     Meeting.bothAfter("findById");
> 
>     var told = Two.run(() -> ask("U1", "k1", "B17"), () -> ask("U1", "k1", "B17"));
> 
>     // 둘이 같은 답이에요
>     assertEquals(1, Set.copyOf(told).size(), told.toString());
>     assertTrue(told.get(0).startsWith("승인"), told.toString());
>     state("HELD 8", FREE, 1);
> }
> ```
> ```java src=CasesC#c10
> @Test @DisplayName("C10 늦은 작업") void c10() throws Exception {
>     var read = new CountDownLatch(1); var go = new CountDownLatch(1);
>     try (var worker = Executors.newSingleThreadExecutor()) {
>         Meeting.after("findById", () -> { read.countDown(); go.await(5, SECONDS); });
>         var late = worker.submit(() -> Two.run1(() -> ask("U1", "k1", "B17")));
>         assertTrue(read.await(5, SECONDS));             // 7을 읽고 멈췄어요
>         Meeting.none();
>         // 그 사이 8, 9가 됐어요
>         desk.giveBack("A", ask("U2", "k2", "B17").number());
>         go.countDown();
> 
>         assertEquals("거절 BIKE_CHANGED", late.get(5, SECONDS));
>         state("AVAILABLE 9", FREE, 1);
>     }
>     // 새 명령은 9에서 시작해요
>     assertEquals(10, ask("U1", "k3", "B17").heldVersion());
> }
> ```
> ```java src=CasesC#c11
> @Test @DisplayName("C11 반납하고 다른 사람이 빌린 뒤 옛 요청") void c11() {
>     Approval old = ask("U1", "k1", "B17");
>     desk.giveBack("A", old.number());
>     ask("U2", "k2", "B17");
> 
>     Approval again = ask("U1", "k1", "B17");
>     assertEquals(old.number() + " 8", again.number() + " " + again.heldVersion());
>     assertFalse(desk.giveBack("A", old.number()));      // 옛 승인으로는 못 풀어요
>     state("HELD 10", FREE, 2);
> }
> ```
> MySQL 8.4예요.
> ```text out=backend/29-mysql
> ✓ C01 처음 승인
> ✓ C02 답을 잃고 다시 보냄
> ✓ C03 다른 두 사람이 같은 자전거
> ✓ C04 같은 키로 다른 자전거
> ✓ C05 다른 지역
> ✓ C06 저장 전에 실패하고 다시
> ✓ C07 같은 요청 둘이 겹침
> ✓ C08 같은 키로 두 자전거를 동시에
> ✓ C09 두 사람이 같은 키
> ✓ C10 늦은 작업
> ✓ C11 반납하고 다른 사람이 빌린 뒤 옛 요청
> ✓ C12 아직 안 보인다고 실패는 아님
>   커밋하고_답을_잃음: 바로 본 승인 1건, 다시 한 뒤 1건, 여는 명령 0번
> ✓ C12 커밋했는지 모름 > C12 커밋하고_답을_잃음
>   커밋하지_못하고_답을_잃음: 바로 본 승인 0건, 다시 한 뒤 1건, 여는 명령 1번
> ✓ C12 커밋했는지 모름 > C12 커밋하지_못하고_답을_잃음
> 발견 14, 성공 14, 실패 0, 건너뜀 0
> 종료 코드 0
> ```
> PostgreSQL 17이에요.
> ```text out=backend/29-postgres
> ✓ C01 처음 승인
> ✓ C02 답을 잃고 다시 보냄
> ✓ C03 다른 두 사람이 같은 자전거
> ✓ C04 같은 키로 다른 자전거
> ✓ C05 다른 지역
> ✓ C06 저장 전에 실패하고 다시
> ✓ C07 같은 요청 둘이 겹침
> ✓ C08 같은 키로 두 자전거를 동시에
> ✓ C09 두 사람이 같은 키
> ✓ C10 늦은 작업
> ✓ C11 반납하고 다른 사람이 빌린 뒤 옛 요청
> ✓ C12 아직 안 보인다고 실패는 아님
>   커밋하고_답을_잃음: 바로 본 승인 1건, 다시 한 뒤 1건, 여는 명령 0번
> ✓ C12 커밋했는지 모름 > C12 커밋하고_답을_잃음
>   커밋하지_못하고_답을_잃음: 바로 본 승인 0건, 다시 한 뒤 1건, 여는 명령 1번
> ✓ C12 커밋했는지 모름 > C12 커밋하지_못하고_답을_잃음
> 발견 14, 성공 14, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

### 커밋했는지 모르면 같은 키로 다시 물어요

커밋을 보냈는데 답이 없어요. DB가 커밋했을 수도, 못 했을 수도 있어요. 우리 쪽에서 보이는 것은 **똑같은 오류 하나**예요(C12).

![[te-29-4_모르면_같은_키로.svg]]

```java src=UnsureCommit#commit
@Override protected void doCommit(DefaultTransactionStatus status) {
    How how = next;
    next = How.잘_됨;
    if (how == How.커밋하지_못하고_답을_잃음) super.doRollback(status);
    else super.doCommit(status);
    if (how != How.잘_됨) throw new TransactionSystemException("커밋했는지 모름");
}
```

트랜잭션 관리자를 감싸서 커밋된 것과 안 된 것을 따로 만들었어요. 어느 쪽이든 같은 키로 다시 요청하면 승인은 한 건이에요.

**정확히 말하면** 이것은 모형이에요. DB와의 연결을 정말 끊은 것은 아니고, "커밋은 했는데 답만 잃음"과 "커밋하지 못하고 답을 잃음"이라는 두 결과를 골라서 만든 거예요.

> [!warning]- 더 깊이: 한 번 조회해서 없다고 실패는 아니에요
> 처리가 아직 진행 중일 수도 있어요. 앞의 작업이 끝났는지 모르는 채 조회해서 0건이면, 답은 "없음"이 아니라 **"아직 모름"** 이에요([[TE-7부_외부_API와_메시지_계약#^te-26|26장]]).
> ```java src=CasesC#yet
> @Test @DisplayName("C12 아직 안 보인다고 실패는 아님") void notYet() throws Exception {
>     var held = new CountDownLatch(1); var go = new CountDownLatch(1);
>     try (var worker = Executors.newSingleThreadExecutor()) {
>         Meeting.after("hold", () -> { held.countDown(); go.await(5, SECONDS); });
>         var slow = worker.submit(() -> Two.run1(() -> ask("U1", "k1", "B17")));
>         assertTrue(held.await(5, SECONDS));
> 
>         assertEquals(0, Seed.approvals(jdbc));          // 지금은 없어요
>         go.countDown();
>         slow.get(5, SECONDS);
>         assertEquals(1, Seed.approvals(jdbc));          // 조금 뒤에 생겼어요
>     }
> }
> ```
> 조회만으로 실패를 정하려면 앞의 작업이 끝났다는 증거(제한 시간이 지나 DB가 되돌림, 연결이 닫힘)가 먼저 있어야 해요. 정해 둔 횟수를 넘으면 사람이 보는 목록으로 넘겨요.
>
> 장면을 돌릴 때 문을 여는 명령도 세어 봤어요. 커밋은 됐는데 답을 잃은 경우에는 **0번**이에요. 커밋한 뒤에 실행될 일([[TE-6부_저장소와_트랜잭션_테스트#^te-21|21장]])이 오류 때문에 돌지 않았고, 다시 요청하면 전의 승인을 돌려줄 뿐이라 또 돌지 않아요. 승인은 맞는데 문은 안 열려요. 보낼 일을 DB에 함께 적어 두는 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]]의 방법이 필요한 까닭이에요.

### 서버가 둘이면 자바의 잠금은 소용이 없어요

결함이 있는 승인을 `synchronized`로 감쌌어요. 한 명씩 들어가니 안전해 보여요.

```java src=OneJvmDesk#wrong
@Override public synchronized Approval approve(ApproveCommand c) {
    return tx.execute(status -> inner.approve(c));  // 확인하고 바꾸는 일을 한 명씩
}
```

같은 앱을 자바 프로세스로 **두 개** 띄우고 같은 MySQL에 붙였어요. 두 서버에 동시에 요청을 보내요.

![[te-29-3_서버가_둘이면.svg]]

잠금은 자바 프로세스마다 하나씩 있어서 서버가 둘이면 잠금도 둘이에요. **스레드 두 개로 한 앱 안에서만 시험하면 이 결함은 통과해요.** 맞는 코드는 DB의 한 줄에서 확인하니 서버 수와 상관없어요.

> [!quote]- 코드와 실행 기록 원본: 서버 둘에 동시에 보내기
> ```java src=TwoServers#race
> static int race(JdbcClient jdbc, int first, int second) throws Exception {
>     int both = 0;
>     for (int i = 0; i < ROUNDS; i++) {
>         Seed.reset(jdbc);
>         var u1 = send(first, "U1", "k" + i);
>         var u2 = send(second, "U2", "k" + i);
>         var status = List.of(u1.get(10, TimeUnit.SECONDS), u2.get(10, TimeUnit.SECONDS));
>         if (status.equals(List.of(201, 201))) both++;
>         else if (!Set.copyOf(status).equals(Set.of(201, 409))) throw new AssertionError(status);
>     }
>     return both;
> }
> ```
> ```text out=backend/29-servers
> synchronized 결함, 서버 하나: 100번 중 0번 두 명이 빌림
> synchronized 결함, 서버 둘: 100번 중 92번 두 명이 빌림
> DB가 확인하는 코드, 서버 하나: 100번 중 0번 두 명이 빌림
> DB가 확인하는 코드, 서버 둘: 100번 중 0번 두 명이 빌림
> ```

### 저장된 것끼리 맞는지 묻는 쿼리도 시험해요

지금 빌려 간 자전거에는 그 버전의 승인이 정확히 하나 있어야 해요. 어긋난 자전거만 나오게 물어요.

```java src=InvariantTests#query
/** 지금 빌려 간 자전거에는 그 버전의 승인이 꼭 하나 있어야 해요. */
static final String BROKEN = """
        SELECT CONCAT(b.tenant_id, ' ', b.bike_id, ' ', b.version_no,
                      ' 승인 ', COUNT(a.approval_id))
        FROM bike b LEFT JOIN approval a
          ON a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
         AND a.held_version = b.version_no
        WHERE b.bike_state = 'HELD'
        GROUP BY b.tenant_id, b.bike_id, b.version_no
        HAVING COUNT(a.approval_id) <> 1""";
```

이 쿼리가 비어 있다고 바로 믿지 않아요. **일부러 틀린 데이터**를 넣어 그 자전거를 정확히 찾는지 먼저 봐요.

```java src=InvariantTests#tests
@Test void 정상이면_아무것도_없다() {
    desk.approve(new ApproveCommand("A", "U1", "k1", "B17"));
    assertEquals(List.of(), broken());
}
@Test void 승인_없이_잡힌_자전거를_정확히_찾는다() {
    jdbc.sql("""
            UPDATE bike SET bike_state = 'HELD', version_no = 8
            WHERE tenant_id = 'A' AND bike_id = 'B17'""").update();
    assertEquals(List.of("A B17 8 승인 0"), broken());
}
@Test void 모두_거절하는_코드도_이_쿼리는_통과한다() {
    assertEquals(List.of(), broken());              // 아무것도 하지 않았어요
    assertEquals(0, Seed.approvals(jdbc));
}
```

마지막 테스트가 이 쿼리의 한계예요. 요청을 **모두 거절하는 코드**도 어긋난 것이 없어요. 그래서 C01처럼 "정말 빌려졌다"는 확인이 따로 있어야 해요.

> [!quote]- 실행 기록 원본: 검사 쿼리
> ```text out=backend/29-query
> ✓ 모두_거절하는_코드도_이_쿼리는_통과한다
> ✓ 정상이면_아무것도_없다
> ✓ 승인_없이_잡힌_자전거를_정확히_찾는다
> 발견 3, 성공 3, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

### 테스트를 시험해요: 다시 보지 않는 코드로 바꿔 봐요

`-Ddesk=once`를 켜면 `서로_다른_승인의_수를_센다`가 `expected: <2> but was: <1>`로 실패해야 해요. 둘째의 답이 `거절 BIKE_UNAVAILABLE`로 나와요. 승인이 두 건 저장돼서 실패했다면 다른 결함이에요.

### 무엇을 고를까요

| 알고 싶은 것 | 볼 곳 | 이것만 보면 놓치는 것 |
|---|---|---|
| 사용자가 받은 것 | 두 요청의 답 | 답을 잃은 요청 |
| 몇 번 승인됐나 | **서로 다른** 승인 번호 | 자전거가 풀리지 않은 것 |
| 지금 누구의 것인가 | 자전거의 상태와 버전 | 지난 대여의 중복 |
| 지난 일까지 맞나 | 버전마다 승인 한 건 | "자전거마다 한 건"으로 세면 반납 뒤의 정상 대여가 걸려요 |
| 서버가 여럿이어도 되나 | 프로세스 둘과 DB 하나 | 한 앱 안의 스레드 시험 |

> [!note]- 실험 카드: 같은 키로 두 자전거
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 한 키로는 한 번만 승인하고, 진 요청은 흔적이 없어요 |
> | 잘못될 경우 | 아무도 안 탄 B18이 계속 빌려 간 것으로 남아요 |
> | 실행 범위 | 서비스와 진짜 DB 둘(MySQL, PostgreSQL) |
> | 준비와 행동 | 둘 다 자기 자전거를 잡은 뒤에 만나요 |
> | 기대값의 출처 | 멱등 키의 약속과 "실패하면 처음으로" |
> | 오류 신호 | 두 자전거가 모두 `HELD`, 또는 답이 `KEY_REUSED`가 아님 |
> | 놓칠 수 있는 위험 | 키를 먼저 예약하는 구현의 다른 순서 |
> | 다음 확인 | 승인 뒤의 메시지까지 이어지는지 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 성공한 답이 둘이어도 승인 번호가 같으면 정상이고, 번호가 다르면 중복이에요.
2. 진 요청은 거절당한 것뿐 아니라 바꾼 것이 모두 되돌아갔는지까지 확인해요.
3. 자바의 잠금은 서버 하나 안에서만 통하니, 서버가 둘인 시험이나 DB의 조건으로 확인해요.

**직접 바꿔 볼 과제**: `CasesC`의 C08에서 `Meeting.bothAfter("hold")` 줄을 지우고 돌려 보세요. 통과한다면, 그 통과가 "진 쪽의 자전거가 풀린다"는 증거가 될까요?

**면접 질문**: "같은 요청이 동시에 두 번 들어오면 어떻게 처리하고 어떻게 검증합니까?" → [[TE_면접_질문#^iv-29|면접 질문 29]]

문제 풀기는 [[TE_연습문제#^ex-29|연습문제 29]].

**다음 장으로 넘어갈 기준**: "성공이 두 번 떴어요"라는 말을 듣고 조회할 것 세 가지를 순서대로 말하면 넘어가요.

### 출처

- [MySQL 8.4 InnoDB 잠금과 트랜잭션](https://dev.mysql.com/doc/refman/8.4/en/innodb-information-schema-understanding-innodb-locking.html): 같은 줄을 바꾸려는 둘째 트랜잭션은 첫째가 커밋하거나 되돌릴 때까지 기다려요.
- [Spring의 트랜잭션 관리자](https://docs.spring.io/spring-framework/reference/data-access/transaction/strategies.html): `commit`이 실패하면 `TransactionException`이 나온다는 설명.
- 직접 실행: `bike.ch29`, MySQL 8.4.13, PostgreSQL 17.12, Spring Boot 4.1.3, JDK 21.0.13. **증거의 수준**: C01~C12는 한 프로세스와 진짜 DB, 서버 둘은 진짜 프로세스 둘. C12의 답 유실은 모형이에요.

---

## 30장. 처리가 끝날 때까지 얼마나 기다릴까? ^te-30

### 먼저 답부터

**시간을 정해서 기다리지 않아요. 보낸 것을 모두 처리했다는 증거가 나올 때까지 기다리고, 그다음에 한 번 확인해요.**

![[te-30-1_맞았다가_틀려진다.svg]]

- 정해진 시간을 자는 테스트는 **느리거나, 가끔 실패하거나**, 둘 다예요.
- 원하는 값이 나올 때까지 기다리면 **지나가는 순간**에 통과해요.
- 어디까지 읽었다는 표시는 **일을 끝낸 다음에** 적어야 증거가 돼요.

### 어떤 일이 있었나요

> 반납하면 보상이 들어오는지 보는 테스트가 있었어요. 가끔 실패해서 잠을 1초에서 3초로, 다시 5초로 늘렸어요. 느려서 "1,200점이 될 때까지 기다리기"로 바꾸자 빨라지고 실패도 사라졌어요. 그 주에 보상이 **두 번씩** 나갔는데 테스트는 초록색이었어요. 처음 1,200점이 된 순간에 확인을 끝내고 있었어요.

이 장을 마치면 비동기 테스트에서 "무엇이 끝났다는 증거인가"를 정할 수 있어요. 보상 이벤트([[TE-7부_외부_API와_메시지_계약#^te-27|27장]])를 알면 돼요.

### 지킬 약속: 모두 처리한 뒤에도 1,200점

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 대여 R1의 보상 200점, 이벤트 E1과 번호만 다른 E2 |
| 처음 상태 | U1은 1,000점, 받은 이벤트 없음 |
| 일어나는 일 | 두 이벤트가 진짜 Kafka를 지나 소비자에게 감. 일 하나에 0.4초 |
| 기대 결과 | 둘 다 처리한 뒤 1,200점, 받은 기록 2건 |
| 있으면 안 되는 일 | 1,400점, 아직 남았는데 확인 끝내기 |

### Kafka는 어디까지 읽었는지를 숫자로 적어 둬요

**Kafka**는 메시지를 순서대로 쌓아 두고 지우지 않는 우편함 같은 서버예요. 받는 쪽은 "나는 여기까지 끝냈어요"를 숫자로 적어 둬요.

| 말 | 뜻 | 이 장의 값 |
|---|---|---|
| **토픽** (topic) | 메시지를 쌓는 줄의 이름 | 테스트마다 새 이름 |
| 파티션 (partition) | 토픽을 나눈 줄. 순서는 한 줄 안에서만 지켜져요 | 1개 |
| **오프셋** (offset) | 줄에서 몇 번째인지. 0부터 | E1은 0, E2는 1 |
| 소비자 그룹 (consumer group) | 읽은 위치를 함께 쓰는 받는 쪽의 묶음 | 테스트마다 새 이름 |
| **적은 위치** (committed offset) | 다음에 읽을 자리 | 둘 다 끝내면 2 |

우편함과 다른 점이 있어요. 꺼내도 **메시지는 그대로 남아요.** 위치를 적지 않고 죽으면 같은 것을 다시 받아요.

### 네 가지로 기다려 봐요

**코드: 정해진 시간을 자기**

```java src=WaitingTests#sleep
@Test void a_고정된_시간을_잔다() throws Exception {
    Thread.sleep(Integer.getInteger("sleep", 500));
    assertEquals(1_200, Wallet.points(jdbc));
}
```

**코드: 원하는 값이 될 때까지**

```java src=WaitingTests#once
@Test void b_점수가_맞을_때까지_기다린다() {
    await().atMost(FAR).until(() -> Wallet.points(jdbc) == 1_200);
}
```

**코드: 그 값이 잠깐 이어지는지까지**

```java src=WaitingTests#stay
@Test void c_맞은_점수가_잠깐_이어지는지_본다() {
    await().atMost(FAR).during(Duration.ofMillis(200))
            .until(() -> Wallet.points(jdbc) == 1_200);
}
```

**코드: 보낸 것이 모두 끝날 때까지**

```java src=WaitingTests#done
@Test void d_끝까지_처리한_뒤에_본다() {
    await().atMost(FAR).until(lane::done);              // 적은 위치가 끝과 같아요
    assertEquals(1_200, Wallet.points(jdbc));
    assertEquals(2, Wallet.rows(jdbc, "inbox"));        // 둘 다 받았어요
}
```

`await()`는 **Awaitility**라는 도구예요. 조건이 참이 될 때까지 짧게 되풀이해서 묻고, 제한 시간이 지나면 실패해요. 따로 정하지 않으면 100ms마다 물어요.

#### 실행 직전: 보상을 두 번 주는 결함을 누가 잡을까요?

이벤트 번호만 보는 결함([[TE-7부_외부_API와_메시지_계약#^te-27|27장]])은 E1에 200점, E2에 또 200점을 줘요. 넷 가운데 1,400점을 볼 테스트를 골라 보세요.

#### 실행 직후: 끝까지 기다린 하나만 잡았어요

![[te-30-2_기다림_넷.svg]]

0.5초를 잔 테스트는 맞는 코드에서도 실패했어요. 아직 1,000점이었거든요. 결함에서 실패한 것도 **같은 까닭**(1,000점)이라 결함을 본 것이 아니에요.

0.2초 이어지는지 본 테스트도 놓쳤어요. 둘째 이벤트가 0.4초 뒤에 왔으니까요. 이어지는 시간을 늘리면 이번에는 잡겠지만, 얼마나 늘려야 할지는 **또 짐작**이에요.

> [!quote]- 실행 기록 원본: 맞는 코드와 두 번 주는 결함
> ```text out=messaging/30-right
> 위치 0의 E1: GRANTED
> 위치 1의 E2: SAME_WORK
> ✕ a_고정된_시간을_잔다
>     AssertionFailedError: expected: <1200> but was: <1000>
> 위치 0의 E1: GRANTED
> 위치 1의 E2: SAME_WORK
> ✓ b_점수가_맞을_때까지_기다린다
> 위치 0의 E1: GRANTED
> 위치 1의 E2: SAME_WORK
> ✓ c_맞은_점수가_잠깐_이어지는지_본다
> 위치 0의 E1: GRANTED
> 위치 1의 E2: SAME_WORK
> ✓ d_끝까지_처리한_뒤에_본다
> 발견 4, 성공 3, 실패 1, 건너뜀 0
> 종료 코드 1
> ```
> ```text out=messaging/30-event
> 위치 0의 E1: GRANTED
> 위치 1의 E2: GRANTED
> ✕ a_고정된_시간을_잔다
>     AssertionFailedError: expected: <1200> but was: <1000>
> 위치 0의 E1: GRANTED
> 위치 1의 E2: GRANTED
> ✓ b_점수가_맞을_때까지_기다린다
> 위치 0의 E1: GRANTED
> 위치 1의 E2: GRANTED
> ✓ c_맞은_점수가_잠깐_이어지는지_본다
> 위치 0의 E1: GRANTED
> 위치 1의 E2: GRANTED
> ✕ d_끝까지_처리한_뒤에_본다
>     AssertionFailedError: expected: <1200> but was: <1400>
> 발견 4, 성공 2, 실패 2, 건너뜀 0
> 종료 코드 1
> ```

### 끝났다는 증거는 두 숫자가 같은 것이에요

줄의 끝과 그룹이 적은 위치가 같으면 보낸 것을 모두 처리한 거예요. 둘 다 Kafka에게 물어볼 수 있어요.

```java src=Lane#done
/** 보낸 것이 어디까지 있고, 그룹이 어디까지 끝냈다고 적었는지 물어요. */
public long end() throws Exception {
    return admin.listOffsets(Map.of(part, OffsetSpec.latest()))
            .partitionResult(part).get(5, TimeUnit.SECONDS).offset();
}
public long committed() throws Exception {
    var at = admin.listConsumerGroupOffsets(group)
            .partitionsToOffsetAndMetadata().get(5, TimeUnit.SECONDS).get(part);
    return at == null ? 0 : at.offset();
}
public boolean done() throws Exception { return committed() == end(); }
```

조건을 셋 지켜야 이 말이 맞아요.

- 확인하기 전에 **더 보낼 것이 없어야** 해요. 이 장은 두 개를 모두 보내고 시작했어요.
- 테스트마다 **토픽과 그룹이 달라야** 해요. 앞 테스트가 남긴 메시지가 이번 숫자를 채우면 안 돼요.
- 소비자가 **일을 끝낸 뒤에** 위치를 적어야 해요. 다음 실험이 그것이에요.

### 위치를 먼저 적으면 일을 잃어요

위치를 적는 일과 DB에 저장하는 일은 한 번에 묶을 수 없어요. 둘 사이에서 프로세스가 죽으면 무엇을 먼저 했느냐에 따라 결과가 달라요. 소비자를 자바 프로세스로 따로 띄우고 **그 자리에서 정말 죽였어요.**

![[te-30-4_무엇을_먼저_적나.svg]]

**코드: DB와 위치를 적는 순서를 고를 수 있는 소비자**

```java src=RewardWorker#once
/** 한 번 가져와서 받은 것을 모두 처리해요. */
public int pollOnce() {
    var records = kafka.poll(Duration.ofMillis(200));
    for (var r : records) {
        if (order == Order.오프셋_먼저) { commit(r); crash.at("오프셋_적고_DB_전"); }
        var event = reader.read(r.value());
        var told = tx.execute(status -> desk.apply(event));  // DB에 커밋해요
        System.out.printf("위치 %d의 %s: %s%n", r.offset(), event.eventId(), told);
        if (order == Order.DB_먼저) { crash.at("DB_커밋하고_오프셋_전"); commit(r); }
    }
    return records.count();
}
/** 다음에 읽을 자리를 적어요. */
private void commit(ConsumerRecord<String, String> r) {
    kafka.commitSync(Map.of(new TopicPartition(r.topic(), r.partition()),
            new OffsetAndMetadata(r.offset() + 1)));
}
```

**코드: 두 일 사이에서 죽이고 다시 켜기**

```java src=OffsetOrderTests#order
@Test void a_DB를_먼저_커밋하면_다시_받는다() throws Exception {
    die("DB_먼저", "DB_커밋하고_오프셋_전");
    again("DB_먼저");
    assertEquals(1_200, Wallet.points(jdbc));  // 두 번 받았지만 한 번 줬어요
}
@Test void b_위치를_먼저_적으면_잃는다() throws Exception {
    die("오프셋_먼저", "오프셋_적고_DB_전");
    again("오프셋_먼저");
    assertTrue(lane.done());                            // 위치는 끝까지 갔는데
    assertEquals(1_000, Wallet.points(jdbc));           // 보상은 없어요
}
```

DB를 먼저 적으면 다시 받을 수 있으니 [[TE-7부_외부_API와_메시지_계약#^te-27|27장]]의 받은 기록이 꼭 필요해요. 위치를 먼저 적으면 다시 받지 못해요. 두 숫자가 같으니 **밀린 것이 없다고 보이는데** 보상은 없어요. 그래서 마지막에 받은 기록의 수도 함께 확인해요.

```text out=messaging/30-offset lines=1-7
  죽은 뒤: 적은 위치 0, 끝 1, 1,200점
  위치 0의 E1: SAME_EVENT
  다시 켠 뒤: 적은 위치 1, 끝 1, 1,200점
✓ a_DB를_먼저_커밋하면_다시_받는다
  죽은 뒤: 적은 위치 1, 끝 1, 1,000점
  다시 켠 뒤: 적은 위치 1, 끝 1, 1,000점
✓ b_위치를_먼저_적으면_잃는다
```

> [!warning]- 더 깊이: 위치를 먼저 적는 소비자에서는 증거도 거짓말을 해요
> 같은 `WaitingTests`를 위치를 먼저 적는 소비자로 돌렸어요. 끝까지 기다린 테스트가 받은 기록이 1건이라며 실패해요. 둘째 일을 하는 중인데 위치는 이미 끝에 가 있었어요.
> ```text out=messaging/30-early lines=9-14
> 위치 1의 E2: SAME_WORK
> ✓ c_맞은_점수가_잠깐_이어지는지_본다
> 위치 0의 E1: GRANTED
> 위치 1의 E2: SAME_WORK
> ✕ d_끝까지_처리한_뒤에_본다
>     AssertionFailedError: expected: <2> but was: <1>
> ```
> 메시지를 받자마자 다른 스레드에 넘기고 위치를 적는 코드도 같은 모양이에요. 이럴 때는 위치 말고 **업무 결과**(받은 기록의 수, 완료 신호)로 끝을 정해요.

> [!note]- 더 깊이: Spring Kafka는 언제 위치를 적나요
> `@KafkaListener`를 쓰면 위치 적기는 스프링이 해요. 따로 정하지 않으면 자동 커밋(`enable.auto.commit`)을 끄고, 한 번에 가져온 묶음을 **모두 처리한 다음** 적어요(`AckMode.BATCH`). 하나씩 적게 하려면 `RECORD`로 바꿔요. 묶음의 중간에서 죽으면 앞에서 끝낸 것까지 다시 와요.
>
> 이 책의 실습은 순서를 눈으로 보려고 Kafka 클라이언트를 직접 썼어요. Kafka 문서도 DB에 저장한 뒤 위치를 적기 전에 죽으면 마지막 묶음이 다시 저장될 수 있다고 적어요. 이것을 **적어도 한 번**(at-least-once)이라고 불러요.

### 잠은 컴퓨터가 바쁘면 모자라요

메시지 하나가 끝까지 처리되는 시간을 20번씩 쟀어요. CPU를 일부러 바쁘게 만들고 한 번 더 쟀어요.

![[te-30-3_잠의_값.svg]]

조용한 컴퓨터에서 재고 "100ms면 넉넉하다"고 정했다면 바쁜 CI에서 대부분 실패해요. 3초로 정하면 실패는 줄지만 **테스트마다 3초**를 늘 내요. 조건을 기다리면 빨리 끝난 날은 빨리 끝나고, 제한 시간(20초)은 정말 고장 났을 때만 써요.

> [!quote]- 실행 기록 원본: 조용할 때와 바쁠 때
> ```text out=messaging/30-cost
> 조용할 때:     가장 빠름   33ms, 가운데   43ms, 가장 느림   64ms
>     100ms를 자면 20번 중  0번 너무 일찍 봄
>     300ms를 자면 20번 중  0번 너무 일찍 봄
>   1,000ms를 자면 20번 중  0번 너무 일찍 봄
>   3,000ms를 자면 20번 중  0번 너무 일찍 봄
> CPU가 바쁠 때: 가장 빠름   96ms, 가운데  156ms, 가장 느림  224ms
>     100ms를 자면 20번 중 19번 너무 일찍 봄
>     300ms를 자면 20번 중  0번 너무 일찍 봄
>   1,000ms를 자면 20번 중  0번 너무 일찍 봄
>   3,000ms를 자면 20번 중  0번 너무 일찍 봄
> ```

### 테스트를 시험해요: 두 번 주는 코드로 바꿔 봐요

`-Ddesk=event`를 켜면 `d_끝까지_처리한_뒤에_본다`가 `expected: <1200> but was: <1400>`으로 실패해야 해요. `ConditionTimeoutException`으로 실패했다면 결함을 본 것이 아니라 **소비자가 멈춘 것**이에요. 그때는 줄의 끝, 적은 위치, 받은 기록의 수를 함께 찍어 봐요.

### 무엇을 고를까요

| 끝났다는 증거 | 고를 때 | 조심할 것 |
|---|---|---|
| 완료 신호 (래치, `Future`) | 같은 프로세스에서 끝을 알려 줄 수 있을 때. 가장 빨라요 | 신호를 못 받을 때의 제한 시간 |
| 줄의 끝과 적은 위치 | 진짜 Kafka를 쓰고, 일을 끝낸 뒤 위치를 적을 때 | 토픽과 그룹을 테스트마다 따로 |
| 업무 결과의 수 | 위치를 믿을 수 없을 때 | "몇 개 이상"이 아니라 정확한 수 |
| 값이 될 때까지 | 값이 되돌아가거나 더 바뀔 수 없을 때 | 지나가는 순간의 통과 |
| 정해진 시간 자기 | "아무 일도 없음"을 짧게 볼 때, 그것도 마지막 수단 | 통과가 약한 증거라고 적어 두기 |

되풀이해서 실패를 지우는 것(재시도)은 기다림이 아니에요. 세 번 가운데 한 번 통과했다면 **두 번의 실패를 설명해야** 해요([[TE-9부_테스트가_결함을_찾아내는_능력#^te-35|35장]]).

> [!note]- 실험 카드: 1,200점이 됐다가 1,400점이 되기
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 번호만 다른 이벤트가 와도 보상은 한 번이에요 |
> | 잘못될 경우 | 고객마다 200점씩 더 나가요 |
> | 실행 범위 | 진짜 Kafka와 MySQL, 소비자 스레드 하나 |
> | 준비와 행동 | 토픽에 두 이벤트를 모두 넣고 소비자를 켜요 |
> | 기대값의 출처 | "대여마다 한 번"이라는 요구 |
> | 오류 신호 | 처리가 끝난 뒤 1,400점 |
> | 놓칠 수 있는 위험 | 파티션이 여럿일 때의 순서, 실패해서 다시 넣는 토픽 |
> | 다음 확인 | 길의 다른 자리에서 죽었을 때 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 원하는 값이 나왔다는 것과 일이 끝났다는 것은 달라서, 끝난 증거를 기다린 뒤에 값을 확인해요.
2. 적은 위치는 일을 끝낸 뒤에 적을 때만 끝났다는 증거가 돼요.
3. DB를 먼저 적으면 다시 받고 위치를 먼저 적으면 잃으니, DB를 먼저 적고 중복을 막아요.

**직접 바꿔 볼 과제**: `during`의 200ms를 600ms로 늘리고 `-Ddesk=event`로 돌려 보세요. 무엇이 나오나요? 그리고 일 하나가 0.7초가 되면 어떻게 될까요?

**면접 질문**: "비동기로 처리되는 기능을 어떻게 테스트합니까?" → [[TE_면접_질문#^iv-30|면접 질문 30]]

문제 풀기는 [[TE_연습문제#^ex-30|연습문제 30]].

**다음 장으로 넘어갈 기준**: 여러분의 테스트에서 `sleep`이나 "값이 될 때까지"를 하나 찾아, 끝났다는 증거로 바꿀 것을 말하면 넘어가요.

### 출처

- [Kafka 4.1 KafkaConsumer](https://kafka.apache.org/41/javadoc/org/apache/kafka/clients/consumer/KafkaConsumer.html): 적는 위치는 다음에 읽을 자리이고, 저장한 뒤 적기 전에 죽으면 다시 받는다는 설명.
- [Spring Kafka 메시지 리스너 컨테이너](https://docs.spring.io/spring-kafka/reference/kafka/receiving-messages/message-listener-container.html): 자동 커밋을 끄는 기본값과 `AckMode`.
- [Awaitility 사용법](https://github.com/jayway/awaitility/wiki/Usage): 기본 제한 10초, 기본 간격 100ms, `during`.
- 직접 실행: `message.ch30`, Kafka 4.1.1(브로커), kafka-clients 4.2.2, Awaitility 4.3.0, MySQL 8.4.13. **증거의 수준**: 진짜 브로커 하나와 파티션 하나, 죽은 것은 진짜 프로세스. 걸린 시간은 이 컴퓨터의 값이에요.

---

## 31장. 재시작, 중복, 순서 역전은 어떻게 시험할까? ^te-31

### 먼저 답부터

**죽을 자리와 도착 순서를 테스트가 골라요. 죽였다가 다시 켠 다음, 잔액이 아니라 반납 하나하나에 보상이 하나씩 있는지 맞춰 봐요.**

![[te-31-1_죽을_수_있는_세_자리.svg]]

- 다시 켜면 **또 보내고 또 받아요.** 그래도 한 번만 반영되게 해요.
- 더하고 빼는 메시지는 **빈 번호를 기다려야** 하고, 큰 번호만 받으면 값을 잃어요.
- 캐시에는 지웠다는 사실만이 아니라 **어느 버전까지 봤는지**를 남겨요.

### 어떤 일이 있었나요

> 배포하느라 서버를 껐다 켠 날, 반납은 됐는데 보상을 못 받았다는 문의가 셋 왔어요. 반납을 저장하고 메시지를 보내기 **바로 전에** 꺼진 것이었어요. 테스트에서는 저장과 보내기가 늘 이어졌고, 그 사이에서 꺼 본 적이 없었어요.

이 장을 마치면 메시지가 지나가는 길을 그리고 "여기서 죽으면"을 자리마다 시험할 수 있어요. 끝났다는 증거([[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-30|30장]])와 두 키([[TE-7부_외부_API와_메시지_계약#^te-27|27장]])를 알면 돼요.

### 지킬 약속: 반납 하나에 보상 하나

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | R1의 반납, 보상 200점 |
| 처음 상태 | U1은 1,000점, 버전 7 |
| 일어나는 일 | 정한 자리에서 프로세스가 죽고, 다시 켜짐 |
| 기대 결과 | 반납마다 지급이 정확히 하나, 1,200점, 못 보낸 것 0건 |
| 있으면 안 되는 일 | 보상 없는 반납, 두 번 준 보상, 영원히 못 보낸 줄 |

### 보낼 것을 반납과 함께 저장해요

DB와 Kafka는 한 번에 커밋할 수 없어요. 그래서 보낼 메시지를 **같은 DB의 표에 먼저** 적어요. 이 표가 **Outbox**(보낼 편지함)이고, 거기서 꺼내 Kafka로 옮기는 프로그램이 **릴레이**예요.

**코드: 반납과 보낼 것을 한 트랜잭션에**

```java src=ReturnService#return
/** 둘 다 저장되거나 둘 다 없어요. 아직 아무것도 보내지 않아요. */
@Transactional
public void giveBack(String ride, String rider, String eventId) {
    jdbc.sql("INSERT INTO ride_return VALUES ('A', ?, ?)")
            .params(ride, rider).update();
    var event = new RewardEvent(eventId, 1, "A", ride, rider, "RETURN", 200);
    jdbc.sql("""
            INSERT INTO outbox (event_id, rider_id, body, sent)
            VALUES (?, ?, ?, FALSE)""")
            .params(eventId, rider, writer.write(event)).update();
}
```

**코드: 보내고, 확인받고, 보냈다고 적기**

```java src=Relay#publish
public int publish() throws Exception {
    var rows = jdbc.sql("""
            SELECT seq, rider_id, body FROM outbox
            WHERE sent = FALSE ORDER BY seq""").query(Row.class).list();
    for (Row r : rows) {
        crash.at("보내기_전");
        kafka.send(new ProducerRecord<>(topic, r.riderId(), r.body()))
                .get(10, TimeUnit.SECONDS);  // 브로커의 확인을 받아요
        crash.at("확인받고_적기_전");
        jdbc.sql("UPDATE outbox SET sent = TRUE WHERE seq = ?")
                .param(r.seq()).update();
    }
    return rows.size();
}
```

릴레이도 두 일(보내기, 적기) 사이에서 죽을 수 있어요. 보내고 나서 적으니 **또 보낼 수는 있어도 잃지는 않아요.** [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-30|30장]]의 소비자와 같은 선택이에요.

### 정한 자리에서 정말 죽여요

`crash.at("보내기_전")` 같은 자리에 오면 프로세스를 끝내요. `Runtime.halt`는 `finally`도 종료 훅도 부르지 않아서 전원이 나간 것과 비슷해요.

```java src=Crash#halt
static Crash halt(String chosen) {
    return place -> {
        if (!place.equals(chosen)) return;
        System.out.println("여기서 죽음: " + place);
        System.out.flush();
        Runtime.getRuntime().halt(137);
    };
}
```

예외를 던져서 흉내 내면 **정리하는 코드가 돌아요.** 연결이 얌전히 닫히고 소비자가 그룹에 나간다고 알려요. 진짜로 죽으면 아무 말도 못 하고, 브로커는 6초(`session.timeout.ms`)가 지나서야 알아채요. 다시 켠 소비자는 그동안 기다려요.

#### 실행 직전: 세 자리에서 죽으면 Kafka에는 메시지가 몇 개 있을까요?

보내기 전, 확인받고 적기 전, 소비자가 DB에 저장하고 위치를 적기 전. 자리마다 다시 켠 뒤의 메시지 수와 점수를 적어 보세요.

#### 실행 직후: 메시지는 늘어도 보상은 한 번이에요

![[te-31-2_죽은_뒤와_켠_뒤.svg]]

```java src=RestartTests#d02
@ParameterizedTest(name = "릴레이: {0}, 소비자: {1}") @CsvSource(textBlock = """
        보내기_전,             없음
        확인받고_적기_전,      없음
        없음,                 DB_커밋하고_오프셋_전""")
@DisplayName("a_죽었다가_다시_켜도_한_번만_준다")
void a_restart(String relayDies, String workerDies) throws Exception {
    desk.giveBack("R1", "U1", "E1");
    relay(relayDies);
    if (!workerDies.equals("없음")) worker(workerDies);
    show("죽은 뒤");

    relay("없음");
    worker("없음");
    show("다시 켠 뒤");

    assertEquals(List.of(), unpaid());
    assertEquals(0, unsent());
    assertEquals(1_200, Wallet.points(jdbc));
}
```

세 자리 모두 마지막은 1,200점이라 **잔액만 보면 구분이 안 돼요.** 그래서 어디를 지나왔는지(못 보낸 것, Kafka, 받은 기록)를 함께 찍고, 끝은 반납마다 맞춰 봐요.

```java src=RestartTests#orphan
/** 보상이 정확히 하나가 아닌 반납을 찾아요. 비어 있어야 해요. */
List<String> unpaid() {
    return jdbc.sql("""
            SELECT r.ride_id FROM ride_return r LEFT JOIN reward_grant g
              ON g.tenant_id = r.tenant_id AND g.ride_id = r.ride_id
             AND g.rider_id = r.rider_id AND g.rule_code = 'RETURN'
             AND g.points = 200
            GROUP BY r.tenant_id, r.ride_id HAVING COUNT(g.ride_id) <> 1""")
            .query(String.class).list();
}
```

맨 아래 줄은 보낼 것을 적어 두지 않고 저장한 뒤 바로 보내는 결함이에요. 죽고 나면 **보낼 것이 있었다는 사실도** 사라져서 다시 켜도 아무 일이 없어요. 반납과 맞춰 보는 쿼리만 R1을 찾아내요.

> [!quote]- 코드와 실행 기록 원본: 적어 두지 않는 결함과 자식 프로세스
> ```java src=DirectReturn#wrong
> static void giveBack(JdbcClient jdbc, TransactionTemplate tx, RewardWriter writer,
>                      Producer<String, String> kafka, String topic, Crash crash) throws Exception {
>     tx.executeWithoutResult(s ->
>             jdbc.sql("INSERT INTO ride_return VALUES ('A', 'R1', 'U1')").update());
>     crash.at("보내기_전");  // 여기서 죽으면 보낼 것이 있었다는 사실도 사라져요
>     var event = new RewardEvent("E1", 1, "A", "R1", "U1", "RETURN", 200);
>     kafka.send(new ProducerRecord<>(topic, "U1", writer.write(event))).get();
> }
> ```
> ```java src=Child#run
> public static End run(Class<?> main, String... words) throws Exception {
>     var command = new ArrayList<>(List.of("java", "-Xmx256m", "-XX:TieredStopAtLevel=1",
>             "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"),
>             main.getName()));
>     command.addAll(List.of(words));
>     command.addAll(connection());                       // 같은 DB와 같은 Kafka
>     Path out = Files.createTempFile("child", ".txt");
>     var child = new ProcessBuilder(command)
>             .redirectErrorStream(true).redirectOutput(out.toFile()).start();
>     if (!child.waitFor(60, TimeUnit.SECONDS)) {
>         child.destroyForcibly();
>         throw new AssertionError("60초 안에 끝나지 않음: " + Files.readString(out));
>     }
>     return new End(child.exitValue(), Files.readAllLines(out));
> }
> ```
> ```text out=messaging/31-restart
>   죽은 뒤    못 보낸 것 1, Kafka에 0, 받은 기록 0, 지급 0, 1,000점
>   다시 켠 뒤  못 보낸 것 0, Kafka에 1, 받은 기록 1, 지급 1, 1,200점
> ✓ a_죽었다가_다시_켜도_한_번만_준다 > 릴레이: "보내기_전", 소비자: "없음"
>   죽은 뒤    못 보낸 것 1, Kafka에 1, 받은 기록 0, 지급 0, 1,000점
>   다시 켠 뒤  못 보낸 것 0, Kafka에 2, 받은 기록 1, 지급 1, 1,200점
> ✓ a_죽었다가_다시_켜도_한_번만_준다 > 릴레이: "확인받고_적기_전", 소비자: "없음"
>   죽은 뒤    못 보낸 것 0, Kafka에 1, 받은 기록 1, 지급 1, 1,200점
>   다시 켠 뒤  못 보낸 것 0, Kafka에 1, 받은 기록 1, 지급 1, 1,200점
> ✓ a_죽었다가_다시_켜도_한_번만_준다 > 릴레이: "없음", 소비자: "DB_커밋하고_오프셋_전"
>   다시 켠 뒤  못 보낸 것 0, Kafka에 0, 받은 기록 0, 지급 0, 1,000점
> ✓ b_적어_두지_않고_보내면_찾을_수_없다
> 발견 4, 성공 4, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

### 9가 8보다 먼저 오면 9는 기다려야 해요

이번에는 지갑을 바꾸는 메시지에 번호가 있어요. 버전 7에서 9번(−50점), 8번(+200점), 다시 9번의 순서로 왔어요(D03).

![[te-31-3_9가_먼저_왔다.svg]]

받은 것을 먼저 적어 두고, **바로 다음 번호**가 있는 동안만 더해요.

```java src=WalletVersions#receive
/** 받은 것을 먼저 적고, 바로 다음 번호가 있는 동안 하나씩 더해요. */
@Transactional
public void receive(String rider, int version, int delta) {
    jdbc.sql("""
            SELECT points FROM wallet
            WHERE tenant_id = 'A' AND rider_id = ? FOR UPDATE""")
            .param(rider).query().singleValue();        // 한 지갑은 한 번에 하나만
    jdbc.sql("INSERT IGNORE INTO wallet_change VALUES ('A', ?, ?, ?)")
            .params(rider, version, delta).update();    // 같은 번호는 한 줄만
    while (addNext(rider) == 1) { }
}
private int addNext(String rider) {
    return jdbc.sql("""
            UPDATE wallet w JOIN wallet_change c
              ON c.tenant_id = w.tenant_id AND c.rider_id = w.rider_id
             AND c.version_no = w.version_no + 1
            SET w.points = w.points + c.delta, w.version_no = c.version_no
            WHERE w.tenant_id = 'A' AND w.rider_id = ?""").param(rider).update();
}
```

"큰 번호만 받기"가 늘 틀린 것은 아니에요. 메시지에 **결과 전체**(1,150점)가 들어 있다면 앞 번호를 버려도 돼요. **바뀐 만큼**(+200점)만 들어 있으면 버릴 수 없어요.

| 메시지에 든 것 | 앞 번호가 늦게 오면 | 빈 번호가 있으면 |
|---|---|---|
| 결과 전체 | 버려도 돼요 | 다음 것이 덮으니 괜찮아요 |
| 바뀐 만큼 | 버리면 값이 틀려요 | 채워질 때까지 더할 수 없어요 |

8이 **끝내 오지 않을 수도** 있어요. 계속 기다리지 않고, 어느 번호가 비었는지 알려서 보낸 쪽의 원장에서 채워요.

```java src=OrderTests#never
@Test void b_8이_끝내_안_오면_원본을_다시_읽는다() {
    var source = Map.of(8, +200, 9, -50);                // 보낸 쪽의 원장
    receive(9, -50);
    int missing = right.missing("U1").orElseThrow();     // 기다리지 않고 물어요
    receive(missing, source.get(missing));
    assertEquals("1150점, 버전 9", wallet());
}
```

> [!quote]- 코드와 실행 기록 원본: 뒤집힌 순서와 큰 번호만 받는 결함
> ```java src=OrderTests#d03
> @Test void a_순서가_뒤집혀도_모두_한_번씩_더한다() {
>     receive(9, -50);
>     assertEquals("1000점, 버전 7", wallet());             // 아직 못 더해요
>     assertEquals(Optional.of(8), right.missing("U1"));   // 8을 기다린다고 알려요
>     receive(8, +200);
>     receive(9, -50);                                     // 9가 한 번 더 왔어요
>     assertEquals("1150점, 버전 9", wallet());
>     assertEquals(Optional.empty(), right.missing("U1"));
> }
> ```
> ```java src=WalletVersions#waiting
> /** 앞 번호가 안 와서 기다리는 것. 가장 앞의 빈 번호를 돌려줘요. */
> public java.util.Optional<Integer> missing(String rider) {
>     return jdbc.sql("""
>             SELECT w.version_no + 1 FROM wallet w WHERE w.tenant_id = 'A' AND w.rider_id = ?
>             AND EXISTS (SELECT 1 FROM wallet_change c WHERE c.tenant_id = w.tenant_id
>                         AND c.rider_id = w.rider_id AND c.version_no > w.version_no)""")
>             .param(rider).query(Integer.class).optional();
> }
> ```
> ```java src=LatestWins#wrong
> public void receive(String rider, int version, int delta) {
>     jdbc.sql("""
>             UPDATE wallet SET points = points + ?, version_no = ?
>             WHERE tenant_id = 'A' AND rider_id = ? AND version_no < ?""")
>             .params(delta, version, rider, version).update();
> }
> ```
> 번호 순서대로 더하는 코드예요.
> ```text out=messaging/31-order
>   9번 -50점을 받은 뒤: 1000점, 버전 7
>   8번 +200점을 받은 뒤: 1150점, 버전 9
>   9번 -50점을 받은 뒤: 1150점, 버전 9
> ✓ a_순서가_뒤집혀도_모두_한_번씩_더한다
>   9번 -50점을 받은 뒤: 1000점, 버전 7
>   8번 +200점을 받은 뒤: 1150점, 버전 9
> ✓ b_8이_끝내_안_오면_원본을_다시_읽는다
> 발견 2, 성공 2, 실패 0, 건너뜀 0
> 종료 코드 0
> ```
> 큰 번호만 받는 결함이에요.
> ```text out=messaging/31-latest
>   9번 -50점을 받은 뒤: 950점, 버전 9
> ✕ a_순서가_뒤집혀도_모두_한_번씩_더한다
>     AssertionFailedError: expected: <1000점, 버전 7> but was: <950점, 버전 9>
>   9번 -50점을 받은 뒤: 950점, 버전 9
> ✕ b_8이_끝내_안_오면_원본을_다시_읽는다
>     NoSuchElementException: No value present
> 발견 2, 성공 0, 실패 2, 건너뜀 0
> 종료 코드 1
> ```

### 캐시를 지운 자리에 늦은 값이 들어와요

화면에 보여 줄 자전거 상태를 Redis에 담아요. 조회가 DB에서 7을 읽고 잠깐 멈춘 사이, 승인이 8로 바꾸고 캐시를 비웠어요. 그다음 멈췄던 조회가 **7을 넣어요**(D04).

![[te-31-4_늦게_온_7.svg]]

캐시를 비울 때 "8까지 봤다"는 것을 남겨 두면 늦은 7을 거절할 수 있어요. 비교와 저장은 Redis 안에서 스크립트로 **한 번에** 해요.

```java src=BikeCache#put
/** 더 새 버전을 기억하고 있으면 넣지 않아요. 비교와 저장을 Redis가 한 번에 해요. */
private static final String PUT = """
        local known = tonumber(redis.call('HGET', KEYS[1], 'version') or '-1')
        if known > tonumber(ARGV[1]) then return 0 end
        redis.call('HSET', KEYS[1], 'version', ARGV[1], 'state', ARGV[2])
        redis.call('PEXPIRE', KEYS[1], ARGV[3])
        return 1""";

public boolean put(String bike, Seen seen) {
    Long done = redis.eval(PUT, ScriptOutputType.INTEGER,
            new String[]{prefix + bike},
            "" + seen.version(), seen.state(), "" + TTL.toMillis());
    return done == 1;
}
/** 지우는 대신 새 버전만 적어 둬요. 값은 비어 있어요. */
public void invalidate(String bike, int version) {
    put(bike, new Seen("", version));
}
```

**코드: 지운 직후에 한 번 보는 허술한 검사**

```java src=LateCacheTests#once
@Test void a_지운_직후에_한_번_본다() {
    cache.put("B17", fromDb());
    approve("U1");
    cache.invalidate("B17", 8);
    assertEquals(Optional.empty(), cache.get("B17"));
}
```

**코드: 늦은 저장을 정말 해 보는 검사**

```java src=LateCacheTests#late
@Test void b_늦게_온_7은_들어가지_못한다() {
    Seen late = fromDb();  // 7을 읽고 여기서 멈춘 작업이 있어요
    approve("U1");
    cache.invalidate("B17", 8);

    boolean stored = cache.put("B17", late);    // 멈췄던 작업이 이제야 넣어요

    assertFalse(stored, "7이 들어감");
    assertEquals(Optional.empty(), cache.get("B17"));
}
```

지우기만 하는 결함에서 허술한 검사는 통과해요. 지운 순간에는 정말 비어 있으니까요. 틀려지는 것은 **그다음**이에요.

멈춘 작업을 스레드로 만들지 않고 변수 `late`에 들고 있었어요. 순서만 중요하고 두 일이 겹칠 필요는 없는 장면이라서, 한 스레드에서 차례로 부르는 것이 가장 단순하고 확실해요.

### 캐시가 낡아도 두 번 빌려주지는 않아요

8을 기억하던 것까지 사라질 수 있어요(Redis를 비움, 메모리가 모자라 밀려남). 그러면 늦은 7이 들어가 화면이 낡아요. 그때도 승인은 DB에서 확인하니 둘째 사람은 거절당해요.

```java src=LateCacheTests#stale
@Test void c_캐시가_낡아도_두_번_빌려주지_않는다() {
    Seen late = fromDb();
    approve("U1");
    redis.del(cache.key("B17"));                // 8을 기억하던 것까지 사라졌어요
    cache.put("B17", late);
    // 낡은 화면
    assertEquals(Optional.of(new Seen("AVAILABLE", 7)), cache.get("B17"));

    assertEquals("거절 BIKE_UNAVAILABLE", Two.run1(() -> desk.approve(
            new ApproveCommand("A", "U2", "k2", "B17"))));
    assertEquals(1, Seed.approvals(jdbc));
    long left = cache.ttlMillis("B17");
    // 낡은 채로 영원하지 않아요
    assertTrue(0 < left && left <= 30_000, "남은 시간 " + left);
}
```

캐시는 **보여 주기만** 하고 결정은 DB가 해요. 낡은 화면이 언제까지 남는지는 유효 시간(TTL) 30초가 정해요. 테스트에서는 30초를 기다리지 않고 남은 시간이 정해져 있는지만 봐요.

> [!warning]- 더 깊이: "바뀌었다"는 알림을 놓치면
> 서버 메모리에도 사본을 두고 Redis의 발행·구독(Pub/Sub)으로 "바뀌었다"를 알리기도 해요. Redis는 이 알림을 **많아야 한 번** 보내요. 듣는 연결이 끊겨 있으면 그 알림은 다시 오지 않아요.
> ```java src=MissedNewsTests#missed
> @Test void b_알림을_놓치면_5초까지_낡은_것을_본다() {
>     ear.close();                                            // 연결이 끊긴 사이
>     db = new Seen("HELD", 8);
>     assertEquals(0, tell());                                // 들은 연결이 없어요
>     clock.pass(4);
>     assertEquals(7, local.get("B17", () -> db).version());  // 아직 낡았어요
>     clock.pass(1);
>     // 5초가 지나면 다시 읽어요
>     assertEquals(8, local.get("B17", () -> db).version());
> }
> ```
> `publish`가 돌려준 0은 들은 연결이 하나도 없었다는 뜻이에요. 그래서 알림과 별개로 짧은 유효 시간이 필요해요. 5초를 정말 기다리지 않도록 시계를 바꿔 끼웠어요([[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-11|11장]]). Redis가 정말 시간이 지나면 지우는지는 이 테스트가 확인하지 않아요.
> ```java src=LocalBikes#local
> public Seen get(String bike, Supplier<Seen> origin) {
>     Kept k = kept.get(bike);
>     if (k == null || !clock.instant().isBefore(k.until())) {
>         k = new Kept(origin.get(), clock.instant().plusSeconds(5));
>         kept.put(bike, k);
>     }
>     return k.seen();
> }
> public void changed(String bike) { kept.remove(bike); }  // 알림을 받으면 버려요
> ```
> ```text out=backend/31-missed
> ✓ a_알림을_받으면_바로_새것을_본다
> ✓ b_알림을_놓치면_5초까지_낡은_것을_본다
> 발견 2, 성공 2, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

> [!quote]- 코드와 실행 기록 원본: 캐시
> ```java src=DeleteOnly#wrong
> @Override public void invalidate(String bike, int version) { redis.del(key(bike)); }
> @Override public boolean put(String bike, Seen seen) {
>     redis.hset(key(bike), Map.of("version", "" + seen.version(), "state", seen.state()));
>     return redis.pexpire(key(bike), 30_000);
> }
> ```
> 8을 기억하는 코드예요.
> ```text out=backend/31-cache
> ✓ a_지운_직후에_한_번_본다
> ✓ b_늦게_온_7은_들어가지_못한다
> ✓ c_캐시가_낡아도_두_번_빌려주지_않는다
> 발견 3, 성공 3, 실패 0, 건너뜀 0
> 종료 코드 0
> ```
> 지우기만 하는 결함이에요.
> ```text out=backend/31-delete
> ✓ a_지운_직후에_한_번_본다
> ✕ b_늦게_온_7은_들어가지_못한다
>     AssertionFailedError: 7이 들어감 ==> expected: <false> but was: <true>
>     at LateCacheTests.java:73
> ✓ c_캐시가_낡아도_두_번_빌려주지_않는다
> 발견 3, 성공 2, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

### 테스트를 시험해요: 결함마다 다른 숫자가 틀려야 해요

| 켜는 결함 | 실패할 테스트 | 보여야 할 신호 |
|---|---|---|
| `OrderTests -Ddesk=latest` | 순서가 뒤집힌 장면 | 950점 |
| `LateCacheTests -Dcache=delete` | 늦게 온 7 | `7이 들어감` |
| `Relay`가 보냈다고 먼저 적음 | 릴레이가 죽는 장면 | 보상 없는 반납 R1 |

마지막 것은 켜는 스위치가 없으니 아래 과제에서 직접 바꿔 보세요. 보내기 전에 보냈다고 적으면 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-30|30장]]의 "위치를 먼저 적기"와 같은 결함이 돼요.

### 무엇을 고를까요

| 시험하고 싶은 것 | 방법 | 증명하지 못하는 것 |
|---|---|---|
| 같은 메시지가 두 번 | 메서드를 두 번 부르기. 빨라요 | 브로커가 언제 다시 보내는지 |
| 정한 자리의 죽음 | 자식 프로세스를 `halt`로 끝내기 | 디스크가 망가지는 일, 네트워크가 갈라지는 일 |
| 도착 순서 | 원하는 순서로 직접 넣기 | 떠올리지 못한 순서 |
| 늦은 저장 | 읽은 값을 들고 있다가 나중에 넣기 | 실제로 얼마나 자주 생기는지 |

빠른 방법으로 많은 순서를 시험하고, 진짜 프로세스를 죽이는 시험은 **길의 자리마다 하나씩**만 둬요. 이 장의 네 장면을 돌리는 데도 1분 넘게 걸려요.

> [!note]- 실험 카드: 보내기 바로 전에 죽기
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 저장된 반납에는 보상이 정확히 하나 따라와요 |
> | 잘못될 경우 | 배포할 때마다 몇 명이 보상을 못 받아요 |
> | 실행 범위 | MySQL, Kafka, 릴레이와 소비자 프로세스 |
> | 준비와 행동 | 반납을 저장하고 릴레이를 정한 자리에서 죽인 뒤 다시 켜요 |
> | 기대값의 출처 | 반납 표와 지급 표를 대여마다 맞춘 것 |
> | 오류 신호 | 보상이 하나가 아닌 대여 번호 |
> | 놓칠 수 있는 위험 | 릴레이 둘이 동시에 도는 경우, 브로커가 여럿일 때 |
> | 다음 확인 | 합계는 같은데 짝이 틀린 자료 [[TE-10부_성능과_지속적_통합#^te-37|37장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 보낼 것을 업무와 한 트랜잭션에 적어 두면 어느 자리에서 죽어도 다시 보낼 수 있어요.
2. 바뀐 만큼을 담은 메시지는 빈 번호가 채워질 때까지 기다리고, 끝내 안 오면 원장에서 채워요.
3. 캐시는 어느 버전까지 봤는지 기억해 늦은 값을 거절하고, 결정은 언제나 DB가 해요.

**직접 바꿔 볼 과제**: `Relay`에서 `sent = TRUE`로 적는 일을 `crash.at("보내기_전")`보다 앞으로 옮기고 `RestartTests`를 돌려 보세요. 어느 장면이 실패하고, 어느 대여가 나오나요?

**면접 질문**: "메시지 기반 시스템에서 장애 후 복구를 어떻게 검증합니까?" → [[TE_면접_질문#^iv-31|면접 질문 31]]

문제 풀기는 [[TE_연습문제#^ex-31|연습문제 31]].

**다음 장으로 넘어갈 기준**: 여러분의 시스템에서 "저장"과 "보내기" 사이를 한 곳 짚고, 거기서 죽으면 무엇으로 찾아낼지 말하면 넘어가요.

### 출처

- [JDK 21 Runtime](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/Runtime.html): `halt`는 종료 절차 없이 자바 가상 머신을 끝내요.
- [Redis 스크립트](https://redis.io/docs/latest/develop/programmability/eval-intro/): 스크립트가 도는 동안 다른 명령이 끼어들지 못해요.
- [Redis Pub/Sub](https://redis.io/docs/latest/develop/pubsub/): 많아야 한 번 전달하고, 끊긴 동안의 메시지는 잃어요.
- [Kafka 4.1 KafkaConsumer](https://kafka.apache.org/41/javadoc/org/apache/kafka/clients/consumer/KafkaConsumer.html): 정한 시간 동안 소식이 없는 소비자의 줄을 다른 소비자에게 넘겨요.
- 직접 실행: `message.ch31`, `bike.ch31`, Kafka 4.1.1, MySQL 8.4.13, Redis 8. **증거의 수준**: 진짜 브로커와 진짜 프로세스 종료. 브로커와 DB가 죽는 것, 브로커 여럿은 시험하지 않았어요.
