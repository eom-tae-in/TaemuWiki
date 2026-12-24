---
tags: [java, spring, kotlin]
---
# 9부. 테스트가 결함을 찾아내는 능력 ^part-9

이전: [[TE-8부_동시_실행과_메시지와_캐시의_재현성|8부]] · [[TE_학습_로드맵|학습 로드맵]] · 다음: [[TE-10부_성능과_지속적_통합|10부]]

> [!abstract] 9부에서 할 수 있게 되는 일
> 지금까지는 코드를 시험했어요. 9부에서는 **테스트를 시험해요.** 생각하지 못한 입력을 찾아내는지, 틀린 코드를 정말 알아보는지, 빨간색을 믿어도 되는지를 차례로 확인해요. 커버리지 100%가 무엇을 말하고 무엇을 말하지 않는지도 숫자로 봐요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[TE-9부_테스트가_결함을_찾아내는_능력#^te-32\|32장]] | 예제에 없는 입력에서도 규칙이 맞을까? | 늘 참인 성질을 적고, 찾은 반례를 고정해요 |
| [[TE-9부_테스트가_결함을_찾아내는_능력#^te-33\|33장]] | 커버리지 100%면 무엇을 알고 있는 걸까? | 무엇의 몇 %인지 묻고, 빠진 확인을 찾아요 |
| [[TE-9부_테스트가_결함을_찾아내는_능력#^te-34\|34장]] | 테스트 하나를 지워도 결과가 같은 이유는? | 코드를 일부러 바꿔 살아남은 결함을 읽어요 |
| [[TE-9부_테스트가_결함을_찾아내는_능력#^te-35\|35장]] | 가끔 실패하는 테스트를 어떻게 고칠까? | 한 번에 하나만 바꿔 까닭을 찾고 되돌아올 날을 정해요 |

> [!note] 실습은 `_실습/quality/`에 있어요
> 도커 없이 돌아가요. 테스트는 `./show quality.ch32.FeeProperties`, 커버리지는 `./cover 테스트 코드`, 코드 바꿔 보기는 `./mutate 코드 테스트`로 돌려요. 요금 코드는 1부의 `FeePolicy`를 그대로 써요. 틀린 요금 식 M1부터 M5까지는 [[TE-2부_입력과_정답을_설계하는_방법#^te-04|04장]]에서 만난 것과 [[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-08|08장]]의 최대 600원 결함이에요.

---

## 32장. 예제에 없는 입력에서도 규칙이 맞을까? ^te-32

### 먼저 답부터

**예제는 우리가 떠올린 곳만 확인해요. 늘 참이어야 하는 성질을 적고, 값은 컴퓨터가 수백 개씩 만들게 해요.**

![[te-32-1_예제가_없는_곳.svg]]

- 성질은 **여러 개를 함께** 써야 해요. 하나만으로는 틀린 식도 통과해요.
- 통과한 횟수보다 **어떤 값이 나왔는지**를 먼저 봐요.
- 찾은 반례는 줄여서 **이름 붙인 테스트로 고정해요.**

### 어떤 일이 있었나요

> 요금 테스트는 0초, 1초, 600초, 601초를 모두 확인했어요. 어느 날 "긴 대여도 최대 600원"이라는 옛 이벤트 코드가 다시 들어왔는데 테스트는 초록색이었어요. 예제가 전부 20분 안쪽이라 그 뒤를 아무도 보지 않았어요.

이 장을 마치면 업무 규칙을 "어떤 값이 와도 참인 문장"으로 바꿔 쓸 수 있어요. 경계값([[TE-2부_입력과_정답을_설계하는_방법#^te-04|04장]])과 정답을 얻는 방법([[TE-2부_입력과_정답을_설계하는_방법#^te-07|07장]])을 알면 돼요.

### 지킬 약속: 시작한 10분마다 200원, 끝없이

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 기본 시간을 넘긴 초. 0부터 100,000까지 아무 정수 |
| 처음 상태 | 없음. 같은 입력이면 늘 같은 답 |
| 일어나는 일 | 요금을 계산함 |
| 기대 결과 | 시작한 10분마다 200원 |
| 있으면 안 되는 일 | 어느 시간부터 요금이 멈추기, 오래 탔는데 싸지기 |

### 정답표 대신 늘 참인 성질을 적어요

**속성 기반 테스트**(property-based testing)는 입력 하나의 정답을 적는 대신, **모든 입력에서 참인 문장**을 적어요. 도구가 입력을 많이 만들어 그 문장이 깨지는 값을 찾아요. 여기서는 자바 도구 **jqwik**을 썼어요.

**코드: 다른 방법으로 센 것과 견주기**

```java src=FeeProperties#count
@Property void 시작한_구간을_하나씩_센_것과_같다(
        @ForAll @LongRange(max = 100_000) long seconds) {
    long counted = 0;
    for (long start = 1; start <= seconds; start += 600) counted += 200;
    assertEquals(counted, fee.price(seconds), "초과 " + seconds + "초");
}
```

**코드: 정답을 몰라도 말할 수 있는 관계**

```java src=FeeProperties#more
@Property void 더_오래_타면_더_싸지지_않는다(
        @ForAll @LongRange(max = 100_000) long seconds,
        @ForAll @LongRange(max = 3_600) long more) {
    assertTrue(fee.price(seconds) <= fee.price(seconds + more));
}
@Property void 십_분을_더_타면_200원이_더_나온다(
        @ForAll @LongRange(max = 100_000) long seconds) {
    assertEquals(fee.price(seconds) + 200, fee.price(seconds + 600));
}
@Property void 요금은_늘_200원의_배수다(
        @ForAll @LongRange(max = 100_000) long seconds) {
    assertEquals(0, fee.price(seconds) % 200);
}
```

`@Property`가 붙은 메서드는 따로 정하지 않으면 **1,000번** 돌아요. `@ForAll`이 붙은 자리에 도구가 값을 넣어요.

#### 실행 직전: 어느 성질이 최대 600원 결함을 잡을까요?

M5는 600원까지만 받아요. "더 오래 타면 더 싸지지 않는다"와 "200원의 배수다"는 M5를 잡을까요? 늘 0원을 주는 코드는 어떨까요?

#### 실행 직후: 그럴듯한 성질 둘은 아무것도 못 잡았어요

![[te-32-2_성질마다_잡는_것.svg]]

싸지지 않는 것도, 200원의 배수인 것도 맞는 말이에요. 그런데 **틀린 식도 지키는 약한 말**이에요. 늘 0원을 주는 코드도 이 둘을 지켜요.

10분을 더 탄 관계로도 못 본 것이 M2예요. M2는 **채운** 10분만 세는 식이라 10분을 더하면 똑같이 200원이 늘거든요. 1초를 탄 사람이 0원인 것은 이 관계로 보이지 않아요.

> [!quote]- 실행 기록 원본: 맞는 코드와 다섯 결함
> ```text out=quality/32-props
> [맞음]
> ✓ 십 분을 더 타면 200원이 더 나온다
> ✓ 시작한 구간을 하나씩 센 것과 같다
> ✓ 더 오래 타면 더 싸지지 않는다
> ✓ 요금은 늘 200원의 배수다
> [M1]
> ✕ 십 분을 더 타면 200원이 더 나온다
>     줄인 반례: seconds: 0
> ✕ 시작한 구간을 하나씩 센 것과 같다
>     줄인 반례: seconds: 3600
> ✓ 더 오래 타면 더 싸지지 않는다
> ✓ 요금은 늘 200원의 배수다
> [M2]
> ✓ 십 분을 더 타면 200원이 더 나온다
> ✕ 시작한 구간을 하나씩 센 것과 같다
>     줄인 반례: seconds: 1
> ✓ 더 오래 타면 더 싸지지 않는다
> ✓ 요금은 늘 200원의 배수다
> [M3]
> ✕ 십 분을 더 타면 200원이 더 나온다
>     줄인 반례: seconds: 1
> ✕ 시작한 구간을 하나씩 센 것과 같다
>     줄인 반례: seconds: 1
> ✓ 더 오래 타면 더 싸지지 않는다
> ✓ 요금은 늘 200원의 배수다
> [M4]
> ✕ 십 분을 더 타면 200원이 더 나온다
>     줄인 반례: seconds: 0
> ✕ 시작한 구간을 하나씩 센 것과 같다
>     줄인 반례: seconds: 0
> ✓ 더 오래 타면 더 싸지지 않는다
> ✓ 요금은 늘 200원의 배수다
> [M5]
> ✕ 십 분을 더 타면 200원이 더 나온다
>     줄인 반례: seconds: 1201
> ✕ 시작한 구간을 하나씩 센 것과 같다
>     줄인 반례: seconds: 1801
> ✓ 더 오래 타면 더 싸지지 않는다
> ✓ 요금은 늘 200원의 배수다
> ```

> [!note]- 더 깊이: 예제 둘을 붙이면 요금이 완전히 정해져요
> 성질 둘과 예제 둘을 모아 볼게요.
>
> - 예제: 0초는 0원, 1초는 200원.
> - 성질: 10분을 더 타면 200원이 더 나와요. 더 오래 타면 더 싸지지 않아요.
>
> 0초가 0원이니 600초는 200원이에요. 1초도 200원이고 그 사이는 싸지지 않으니 **1초부터 600초까지 모두 200원**이에요. 여기에 10분씩 더하면 뒤의 모든 시간이 정해져요. 다른 식이 끼어들 틈이 없어요.
>
> 예제와 성질은 경쟁하지 않아요. 예제는 **출발점**을 박고, 성질은 그것을 **끝까지** 이어요. 다만 무작위 실행은 이 문장들을 증명하지 않아요. 뽑힌 값에서 깨지지 않았다는 것만 말해요.

### 어떤 값이 나왔는지 세어 봐요

1,000번 통과했다는 말은 값이 어디에 떨어졌는지 말해 주지 않아요. 요금은 600초마다 바뀌니 **경계**가 나왔는지가 중요해요.

**코드: 고르게 뽑기**

```java src=quality/ch32/Inputs#even
@Property(edgeCases = EdgeCasesMode.NONE)
void 고르게_뽑기(@ForAll("고르게") long s) {
    Statistics.collect(where(s));
}
@Provide Arbitrary<Long> 고르게() {
    return Arbitraries.longs().between(0, 100_000)
            .withDistribution(RandomDistribution.uniform());
}
```

**코드: 절반은 경계 근처에서 뽑기**

```java src=quality/ch32/Inputs#near
@Property(edgeCases = EdgeCasesMode.NONE)
void 경계_근처도_뽑기(@ForAll("경계_근처도") long s) {
    Statistics.collect(where(s));
}
@Provide static Arbitrary<Long> 경계_근처도() {
    var near = Combinators.combine(Arbitraries.longs().between(0, 166),
                    Arbitraries.longs().between(-1, 1))
            .as((block, d) -> Math.max(0, block * 600 + d));
    return Arbitraries.frequencyOf(Tuple.of(1, near),
            Tuple.of(1, Arbitraries.longs().between(0, 100_000)));
}
```

![[te-32-3_무엇이_뽑혔나.svg]]

M1은 600초, 1,200초처럼 **600의 배수에서만** 틀려요. 고르게 뽑으면 600개에 하나꼴이라 값 100개로는 대부분 놓쳤어요. 뽑는 방법은 업무에서 값이 바뀌는 자리를 보고 정해요.

jqwik은 가장 작은 값과 가장 큰 값 같은 **가장자리 값**을 저절로 섞어요. 하지만 600이 특별하다는 것은 우리만 알아요. 위 실험은 차이를 보려고 가장자리 값을 껐어요(`EdgeCasesMode.NONE`).

> [!warning] 조건에 안 맞는 값을 버리면 통과가 비어 버려요
> `Assume.that(seconds % 600 == 0)`처럼 만든 뒤 버리면 대부분이 버려져요. 출력의 `tries`(만든 수)와 `checks`(실제로 확인한 수)가 크게 다르면 뽑는 방법을 바꿔요.

> [!note]- 더 깊이: 도구 없이 직접 만들어도 돼요
> 그림의 오른쪽 비율은 jqwik이 아니라 자바의 `Random`으로 쟀어요. 시드를 0부터 999까지 바꿔 가며 셌어요.
> ```java src=quality/ch32/Detect#detect
> static LongStream even(Random r, int n) { return r.longs(n, 0, 100_001); }
> static LongStream near(Random r, int n) {
>     return LongStream.generate(() -> r.nextBoolean() ? r.nextLong(100_001)
>             : Math.max(0, r.nextLong(167) * 600 + r.nextInt(3) - 1)).limit(n);
> }
> ```
> ```text out=quality/32-detect
> 값 100개씩, 시드 1,000개: 고르게 뽑으면 137번, 경계 근처도 뽑으면 1,000번 잡음
> 값 1,000개씩, 시드 1,000개: 고르게 뽑으면 809번, 경계 근처도 뽑으면 1,000번 잡음
> ```
> 직접 만든 생성기는 준비가 쉽고 무엇이 뽑히는지 분명해요. 대신 값 줄이기, 가장자리 값, 실패한 값 다시 넣기를 스스로 만들어야 해요.

> [!warning]- 더 깊이: jqwik을 고르기 전에 읽을 조항이 있어요
> jqwik 1.10부터 공식 안내서에 "AI 코딩 에이전트가 쓰라고 만든 것이 아니다"라는 조항이 있고, 실행할 때마다 AI 에이전트에게 쓰지 말고 결과를 무시하라는 문장을 출력해요. 이 책의 기록에서는 그 자리를 `[passage omitted]`로 적었어요. 회사에서 AI 도구로 코드를 쓴다면 [안내서의 조항](https://jqwik.net/docs/current/user-guide)을 먼저 읽고 정하세요. 위의 직접 만든 생성기로도 이 장의 생각은 그대로 쓸 수 있어요.

### 실패한 값을 가장 작게 줄여 줘요

처음 걸린 값은 대개 크고 복잡해요. 도구는 실패가 이어지는 동안 값을 줄여서 **가장 단순한 실패**를 보여줘요. 이것을 **축소**(shrinking)라고 해요.

![[te-32-4_줄여서_1801초.svg]]

**정확히 말하면** 축소는 가장 작은 값을 보장하지 않아요. jqwik은 따로 정하지 않으면 10초까지만 줄이고 그때까지 가장 작은 것을 보여줘요. 여기서는 1,800초가 통과하니 정말 경계였어요.

> [!quote]- 실행 기록 원본: M5에서 실패한 성질
> ```text out=quality/32-m5 lines=25-55
>   --------------
>   org.opentest4j.AssertionFailedError:
>     expected: <800> but was: <600>
> 
> 
> ✕ 십 분을 더 타면 200원이 더 나온다
>     AssertionFailedError: expected: <800> but was: <600>
> [passage omitted] timestamp = 2026-12-24T00:11:55.973032410, FeeProperties:시작한 구간을 하나씩 센 것과 같다 = 
>   org.opentest4j.AssertionFailedError:
>     초과 1801초 ==> expected: <800> but was: <600>
> 
>                               |-----------------------jqwik-----------------------
> tries = 2                     | # of calls to property
> checks = 2                    | # of not rejected calls
> generation = RANDOMIZED       | parameters are randomly generated
> after-failure = SAMPLE_FIRST  | try previously failed sample, then previous seed
> when-fixed-seed = ALLOW       | fixing the random seed is allowed
> edge-cases#mode = MIXIN       | edge cases are mixed in
> edge-cases#total = 5          | # of all combined edge cases
> edge-cases#tried = 0          | # of edge cases tried in current run
> seed = 5882127342532250962    | random seed to reproduce generated values
> 
> Shrunk Sample (5 steps)
> -----------------------
>   seconds: 1801
> 
> Original Sample
> ---------------
>   seconds: 20562
> 
>   Original Error
> ```

### 시드가 같으면 같은 값이 나와요

기록에 `seed = …`라는 긴 숫자가 있었어요. 무작위 값을 만드는 출발점이에요. 이 숫자를 넣으면 **그때의 값**을 다시 만들어요.

```java src=quality/ch32/SeedReplay#seed
@Property(seed = "5882127342532250962", edgeCases = EdgeCasesMode.NONE)
void 그때의_값을_다시_뽑는다(@ForAll("초과") long seconds) {
    assertEquals(Fees.맞음.price(seconds), Fees.M5.price(seconds));
}
@Provide Arbitrary<Long> 초과() {
    return Arbitraries.longs().between(0, Long.getLong("max", 100_000));
}
```

| 뽑는 범위 | 시드 | 처음 걸린 값 |
|---|---|---:|
| 0부터 100,000까지 | 같음 | 3,018초 |
| 0부터 100,000까지, 한 번 더 | 같음 | 3,018초 |
| 0부터 **90,000**까지 | 같음 | **2,723초** |

범위만 바꿔도 같은 시드에서 다른 값이 나와요. 시드는 **뽑는 코드가 그대로일 때만** 기억이에요. 도구의 버전을 올려도 달라질 수 있어요. 그래서 찾은 값은 시드가 아니라 **값 그대로** 남겨요.

**코드: 찾은 반례를 이름 붙여 고정하기**

```java src=FixedCasesTests#fee
@ParameterizedTest(name = "초과 {0}초는 {1}원")
@CsvSource({"1801, 800"})
void 네_번째_구간도_더_받는다(long seconds, long won) {
    assertEquals(won, Fees.chosen().price(seconds));
}
```

이제 M5가 다시 들어오면 운이 없어도 바로 빨간색이에요. 줄이기 전의 20,562초보다 1,801초가 좋아요. **왜 이 값인지**(네 번째 구간의 시작) 이름으로 말할 수 있어요.

> [!quote]- 실행 기록 원본: 같은 시드, 고정한 반례
> ```text out=quality/32-replay
> [0초부터 100,000초까지]
>   줄인 값:1801초
>   처음 걸린 값:3018초
> [0초부터 100,000초까지]
>   줄인 값:1801초
>   처음 걸린 값:3018초
> [0초부터 90,000초까지]
>   줄인 값:1801초
>   처음 걸린 값:2723초
> ```
> ```text out=quality/32-fixed
> ✕ 여섯_번째_승인_뒤에도_처음_키를_기억한다
>     AssertionFailedError: expected: <승인 8> but was: <거절>
> ✕ 네_번째_구간도_더_받는다(long, long) > 초과 "1801"초는 "800"원
>     AssertionFailedError: expected: <800> but was: <600>
> 발견 2, 성공 0, 실패 2, 건너뜀 0
> 종료 코드 1
> ```

### 순서도 만들어 볼 수 있어요

입력이 숫자가 아니라 **명령의 순서**일 때도 같아요. 승인, 반납, 재전송을 아무 순서로나 이어 붙여요. 정답은 누가 알까요? **아주 단순한 모형**에게 물어요.

![[te-32-5_모형과_나란히.svg]]

진짜 장부는 메모리를 아끼려고 최근 키 다섯 개만 기억했어요. 모형은 아무것도 잊지 않아요.

**코드: 모형. 느려도 되고, 맞는 것이 분명하면 돼요**

```java src=BookSequences#model
/** 모형. 잊지 않는 가장 단순한 장부예요. */
static class Model {
    final Map<String, String> answers = new HashMap<>();
    boolean held; int version = 7;
    String approve(String key) {
        if (answers.containsKey(key)) return answers.get(key);
        if (held) return "거절";
        held = true;
        answers.put(key, "승인 " + ++version);
        return answers.get(key);
    }
    String giveBack() {
        if (!held) return "거절";
        held = false;
        return "반납 " + ++version;
    }
}
record Both(ApprovalBook book, Model model) {}
```

**코드: 같은 명령을 둘에 보내고 답을 견주기**

```java src=BookSequences#actions
static Action<Both> approve() {
    Arbitrary<Integer> keys = Arbitraries.integers().between(1, 9);
    return (Action.Independent<Both>) () -> keys.map(k ->
            Transformer.mutate("k" + k + " 승인", s ->
                assertEquals(s.model.approve("k" + k), s.book.approve("k" + k))));
}
static Action<Both> giveBack() {
    return (Action.Independent<Both>) () -> Arbitraries.just(
            Transformer.mutate("반납", s ->
                    assertEquals(s.model.giveBack(), s.book.giveBack())));
}
```

**코드: 순서를 이어 붙이고 돌리기**

```java src=BookSequences#chain
@Property void 어떤_순서로도_모형과_답이_같다(@ForAll("순서") ActionChain<Both> chain) {
    chain.run();
}
@Provide Arbitrary<ActionChain<Both>> 순서() {
    return ActionChain.startWith(BookSequences::start)
            .withAction(2, approve()).withAction(1, giveBack())
            .withMaxTransformations(40);
}
```

40개짜리 순서에서 답이 달라졌고, 도구가 12개로 줄였어요. 줄인 순서를 읽으면 까닭이 보여요. **서로 다른 키 여섯 개**를 쓴 뒤 처음 키를 다시 보냈더니 거절했어요. [[TE-2부_입력과_정답을_설계하는_방법#^te-06|06장]]에서 손으로 찾던 순서를 도구가 찾았어요.

> [!example]- 줄인 순서를 고정한 테스트
> ```java src=FixedCasesTests#book
> @Test void 여섯_번째_승인_뒤에도_처음_키를_기억한다() {
>     var book = new ApprovalBook(Integer.getInteger("remember", 1_000_000));
>     String first = book.approve("k1");
>     for (int i = 2; i <= 6; i++) { book.giveBack(); book.approve("k" + i); }
>     assertEquals(first, book.approve("k1"));        // 같은 키면 처음 답
> }
> ```

> [!quote]- 실행 기록 원본: 12개로 줄인 순서
> ```text out=quality/32-book lines=1-40
> [passage omitted] timestamp = 2026-12-24T00:11:58.035131531, BookSequences:어떤 순서로도 모형과 답이 같다 = 
>   org.opentest4j.AssertionFailedError:
>     Run failed after the following actions: [
>         k5 승인
>         반납
>         k2 승인
>         반납
>         k3 승인
>         반납
>         k4 승인
>         반납
>         k6 승인
>         반납
>         k1 승인
>         k5 승인  
>     ]
>     final state: Both[book=quality.ch32.ApprovalBook@d88c237, model=quality.ch32.BookSequences$Model@679f795e]
>     expected: <승인 8> but was: <거절>
> 
>                               |-----------------------jqwik-----------------------
> tries = 1                     | # of calls to property
> checks = 1                    | # of not rejected calls
> generation = RANDOMIZED       | parameters are randomly generated
> after-failure = SAMPLE_FIRST  | try previously failed sample, then previous seed
> when-fixed-seed = ALLOW       | fixing the random seed is allowed
> edge-cases#mode = MIXIN       | edge cases are mixed in
> edge-cases#total = 0          | # of all combined edge cases
> edge-cases#tried = 0          | # of edge cases tried in current run
> seed = 5508256248532697647    | random seed to reproduce generated values
> 
> Shrunk Sample (31 steps)
> ------------------------
>   chain: ActionChain[NOT_RUN]: 12 max actions
>   
>   After Execution
>   ---------------
>     chain:
>       ActionChain[FAILED]: ["k5 승인", "반납", "k2 승인", "반납", "k3 승인", "반납", "k4 승인", "반납", "k6 승인", "반납", "k1 승인", "k5 승인"]
> 
> Original Sample
> ```

> [!note]- 더 깊이: 모형이 진짜와 똑같으면 소용없어요
> 모형을 진짜 코드에서 복사하면 같은 결함을 함께 가져요. 모형은 **더 단순한 다른 방법**이어야 해요. 여기서는 잊지 않는 `HashMap` 하나와 불린 하나예요.
>
> 이 모형은 한 번에 하나씩 하는 명령만 다뤄요. 두 명령이 겹치는 경우는 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-28|28장]]처럼 순서를 직접 정해야 해요.

### 테스트를 시험해요: 결함 다섯을 모두 켜 봐요

`-Dfee=M1`부터 `-Dfee=M5`까지 켜면 "하나씩 센 것과 같다"가 모두 실패해야 해요. 실패한 까닭이 `expected: <800> but was: <600>`처럼 **값이 달라서**인지 봐요. 값을 만들다가 난 예외라면 결함을 본 것이 아니에요. 순서 쪽은 `-Dremember=5`로 켜요.

### 무엇을 고를까요

| 방법 | 잘하는 것 | 조심할 것 |
|---|---|---|
| 고른 예제 | 요구를 그대로 적어요. 읽기 쉬워요 | 떠올리지 못한 곳은 안 봐요 |
| 모든 값 | 범위가 작으면 가장 확실해요([[TE-2부_입력과_정답을_설계하는_방법#^te-04\|04장]]의 3,601번) | 값이 둘만 돼도 수가 크게 늘어요 |
| 성질과 생성한 값 | 넓은 곳을 봐요. 반례를 줄여 줘요 | 약한 성질, 치우친 값, 달라지는 결과 |
| 모형과 순서 | 긴 순서의 결함을 찾아요 | 모형을 만들고 맞춰 가는 값 |

모든 규칙에 성질을 찾을 필요는 없어요. 되돌리면 처음과 같은 것(저장하고 읽기), 합이 지켜지는 것(나누기), 여러 번 해도 같은 것(재전송)부터 찾으면 쉬워요.

> [!note]- 실험 카드: 20분 뒤의 요금이 멈췄어요
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 시작한 10분마다 200원, 시간이 길어도 같아요 |
> | 잘못될 경우 | 길게 빌린 사람의 요금을 덜 받아요 |
> | 실행 범위 | 자바 객체 하나, 한 JVM |
> | 준비와 행동 | 0부터 100,000초를 1,000개씩 만들어 계산 |
> | 기대값의 출처 | 구간을 하나씩 센 다른 계산, 10분마다 200원이라는 관계 |
> | 오류 신호 | 줄인 반례 1,801초, 800원이어야 하는데 600원 |
> | 놓칠 수 있는 위험 | 100,000초 밖, 뽑히지 않은 드문 값 |
> | 다음 확인 | 이 성질들이 코드의 어디를 지키는지 [[TE-9부_테스트가_결함을_찾아내는_능력#^te-34|34장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 예제는 출발점을 정하고 성질은 그것을 모든 입력으로 이어요.
2. 통과한 횟수가 아니라 뽑힌 값의 분포가 무엇을 확인했는지 말해요.
3. 찾은 반례는 줄여서 값 그대로 고정하고, 시드는 조사할 때만 믿어요.

**직접 바꿔 볼 과제**: 성질 네 개에서 "하나씩 센 것과 같다"를 지우고, 예제를 하나만 더해 M2까지 모두 잡아 보세요. 몇 초를 골라야 하나요?

**면접 질문**: "속성 기반 테스트는 언제 씁니까?" → [[TE_면접_질문#^iv-32|면접 질문 32]]

문제 풀기는 [[TE_연습문제#^ex-32|연습문제 32]].

**다음 장으로 넘어갈 기준**: 여러분의 규칙 하나를 "어떤 값이 와도 …이다"로 적고, 그 문장을 지키는 틀린 코드를 하나 말하면 넘어가요.

### 출처

- [jqwik 사용자 안내서](https://jqwik.net/docs/current/user-guide): 기본 1,000번, 가장자리 값 섞기, 10초까지의 축소, 실패한 값부터 다시 넣는 기본값, AI 사용 조항.
- 직접 실행: `quality.ch32`, jqwik 1.10.2, JUnit 6.0.3, Java 21.0.13. **증거의 수준**: 한 JVM의 계산. 비율은 시드 1,000개로 되풀이한 값이고, 무작위 실행의 통과는 증명이 아니에요.

---

## 33장. 커버리지 100%면 무엇을 알고 있는 걸까? ^te-33

### 먼저 답부터

**그 코드가 한 번은 실행됐다는 것을 알아요. 결과가 맞는지 확인했다는 것은 몰라요.**

![[te-33-1_같은_100퍼센트.svg]]

- 낮은 커버리지는 **안 본 곳이 있다**는 믿을 만한 신호예요.
- 높은 커버리지는 **잘 봤다**는 신호가 아니에요.
- 비율을 들으면 **무엇을, 무엇으로 나눴는지** 먼저 물어요.

### 어떤 일이 있었나요

> 팀에 "커버리지 80% 이상"이라는 규칙이 생겼어요. 비율은 금방 올랐어요. 두 달 뒤 요금이 틀렸고, 그 줄은 커버리지가 100%였어요. 테스트를 열어 보니 요금 메서드를 부르고 **0보다 크거나 같은지**만 보고 있었어요.

이 장을 마치면 커버리지 보고서에서 "그래서 무엇을 모르는지"를 읽을 수 있어요. 무엇을 확인하는지가 테스트라는 것([[TE-1부_테스트가_알려_주는_것#^te-01|01장]])을 알면 돼요.

### 지킬 약속: 요금이 약속과 같다

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 0초, 1초, 600초, 601초, 그리고 −1초 |
| 처음 상태 | 없음 |
| 일어나는 일 | 두 테스트가 똑같은 입력으로 요금을 계산함 |
| 기대 결과 | 0원, 200원, 200원, 400원, 음수는 거절 |
| 있으면 안 되는 일 | 틀린 요금인데 초록색 |

### 부르기만 해도 100%가 돼요

**커버리지**(coverage)는 테스트를 돌리는 동안 코드의 얼마가 실행됐는지 센 비율이에요. 자바에서는 주로 **JaCoCo**라는 도구로 세요. 입력이 똑같은 두 테스트를 만들었어요.

**코드: 요금을 확인하는 테스트**

```java src=StrongFeeTests#strong
class StrongFeeTests {
    @ParameterizedTest @CsvSource({"0, 0", "1, 200", "600, 200", "601, 400"})
    void 요금이_맞다(long seconds, long won) {
        assertEquals(won, FeePolicy.price(seconds));
    }
    @Test void 음수는_거절한다() {
        assertThrows(IllegalArgumentException.class, () -> FeePolicy.price(-1));
    }
}
```

**코드: 돌려주기만 하면 통과하는 테스트**

```java src=WeakFeeTests#weak
class WeakFeeTests {
    @ParameterizedTest @ValueSource(longs = {0, 1, 600, 601})
    void 요금이_음수가_아니다(long seconds) {
        // 무엇을 돌려줘도 거의 참이에요
        assertTrue(FeePolicy.price(seconds) >= 0);
    }
    @Test void 음수도_부르면_끝난다() {
        try { FeePolicy.price(-1); } catch (Exception ignored) { }
    }
}
```

#### 실행 직전: 커버리지가 얼마나 다를까요?

확인하는 문장이 이렇게 달라요. 줄 커버리지와 분기 커버리지는 얼마나 차이가 날까요?

#### 실행 직후: 숫자가 하나도 다르지 않아요

```text out=quality/33-same
[StrongFeeTests]
발견 5, 성공 5, 실패 0, 건너뜀 0
FeePolicy  명령 25/25  분기 4/4  줄 3/3
[WeakFeeTests]
발견 5, 성공 5, 실패 0, 건너뜀 0
FeePolicy  명령 25/25  분기 4/4  줄 3/3
```

JaCoCo는 `assertEquals`를 보지 않아요. **어느 명령이 실행됐는지**만 적어요. 두 테스트는 같은 입력으로 같은 길을 지났으니 같은 숫자예요. 차이는 코드를 일부러 틀리게 바꿨을 때 드러나요. 그 방법은 다음 장([[TE-9부_테스트가_결함을_찾아내는_능력#^te-34|34장]])이에요.

### 줄, 분기, 명령은 다른 것을 세요

| 세는 것 | 뜻 | 놓치는 것 |
|---|---|---|
| **명령** (instruction) | 자바 코드를 컴파일한 가장 작은 단위 | 어느 길로 갔는지 |
| **분기** (branch) | `if`와 `switch`에서 갈라지는 길 | 어떤 값으로 갔는지. 예외로 빠지는 길은 안 세요 |
| **줄** (line) | 그 줄의 명령이 하나라도 실행된 줄 | 한 줄 안의 여러 길 |

환불 코드의 마지막 줄에는 길이 둘 있어요. 멤버는 전액, 아니면 절반이에요.

```java src=quality/ch33/Refund#refund
public static long amount(long paid, boolean member, boolean refunded) {
    if (refunded) throw new IllegalStateException("이미 환불함");
    return member ? paid : paid / 2;
}
```

멤버 한 명만 시험하면 어떻게 될까요?

![[te-33-2_지나간_줄과_갈림길.svg]]

JaCoCo는 이런 줄을 **노란색**으로 칠해요. 전혀 안 지나간 줄은 빨간색, 다 지나간 줄은 초록색이에요. 줄 비율만 보면 노란색도 "지나간 줄"로 들어가요.

> [!quote]- 실행 기록 원본: 멤버 한 명만 시험했을 때
> ```text out=quality/33-refund
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> Refund     명령 7/26  분기 2/4  줄 2/6
> Refund.java 4번째 줄: 빨강 (명령 0/3, 분기 0/0)
> Refund.java 7번째 줄: 노랑 (명령 2/7, 분기 1/2)
> Refund.java 8번째 줄: 노랑 (명령 5/8, 분기 1/2)
> Refund.java 14번째 줄: 빨강 (명령 0/3, 분기 0/0)
> Refund.java 15번째 줄: 빨강 (명령 0/3, 분기 0/0)
> Refund.java 16번째 줄: 빨강 (명령 0/2, 분기 0/0)
> ```
> 빨간 `class Refund` 줄에는 우리가 쓰지 않은 **기본 생성자**가 있어요. 비어 있는 `private` 생성자를 적어 두면 JaCoCo가 세지 않아요. 요금 코드는 그렇게 되어 있어서 빨간 줄이 없었어요.

### 무엇으로 나눴는지에 따라 100%가 11%가 돼요

![[te-33-3_무엇으로_나누나.svg]]

돌린 테스트는 **똑같아요.** 요금 코드만 넣고 나누면 100%, 실습 코드 전체를 넣고 나누면 11%예요. 반대로 어려운 모듈을 빼면 비율은 저절로 올라요.

여러 모듈을 합친 평균도 숨겨요. 숫자를 하나 만들어 볼게요.

| 모듈 | 지나간 분기 | 전체 분기 | 비율 |
|---|---:|---:|---:|
| 화면 문구 | 980 | 1,000 | 98% |
| 보상 지급 | 2 | 20 | **10%** |
| 합계 | 982 | 1,020 | 96% |

합계만 보면 훌륭해요. 돈이 나가는 곳은 거의 안 봤어요. 그래서 기준은 **모듈이나 클래스마다** 걸어요. 기준을 10%로 아주 낮췄을 때 전체로 재면 통과하고, 클래스마다 재면 여섯 곳이 걸려요. 아래 접힌 기록에 이름이 있어요.

> [!example]- Gradle 설정과 네 번의 실행
> ```kotlin src=quality/build.gradle.kts#gate
> tasks.test {
>     useJUnitPlatform()
>     filter { includeTestsMatching("study.*") }  // 일부러 실패하는 실습은 빼요
> }
> tasks.jacocoTestReport { dependsOn(tasks.test); reports { csv.required = true } }
> tasks.jacocoTestCoverageVerification {
>     dependsOn(tasks.jacocoTestReport)
>     violationRules {
>         rule {
>             element = by  // BUNDLE: 전체 한 덩어리, CLASS: 클래스마다
>             limit { counter = "BRANCH"; minimum = least.toBigDecimal() }
>         }
>     }
> }
> ```
> `jacocoTestCoverageVerification`은 `check`에 저절로 붙지 **않아요.** 이 줄을 적고도 CI에서 `./gradlew check`만 부르면 기준은 한 번도 확인되지 않아요. `tasks.check { dependsOn(tasks.jacocoTestCoverageVerification) }`로 이어 줘요.
>
> 전체를 80%로 쟀을 때:
> ```text out=quality/33-gate
> > Task :jacocoTestReport
> > Task :jacocoTestCoverageVerification FAILED
> [ant:jacocoReport] Rule violated for bundle quality: branches covered ratio is 0.11, but expected minimum is 0.80
> BUILD FAILED in 3s
> ```
> 요금 코드만 80%로 쟀을 때:
> ```text out=quality/33-gate-only
> > Task :jacocoTestReport
> > Task :jacocoTestCoverageVerification
> BUILD SUCCESSFUL in 3s
> ```
> 전체를 10%로 쟀을 때:
> ```text out=quality/33-gate-low
> > Task :jacocoTestReport
> > Task :jacocoTestCoverageVerification
> BUILD SUCCESSFUL in 3s
> ```
> 클래스마다 10%로 쟀을 때:
> ```text out=quality/33-gate-each
> > Task :jacocoTestReport
> > Task :jacocoTestCoverageVerification FAILED
> [ant:jacocoReport] Rule violated for class quality.ch34.Counter: branches covered ratio is 0.00, but expected minimum is 0.10
> [ant:jacocoReport] Rule violated for class quality.ch33.Handmade: branches covered ratio is 0.00, but expected minimum is 0.10
> [ant:jacocoReport] Rule violated for class quality.ch33.Refund: branches covered ratio is 0.00, but expected minimum is 0.10
> [ant:jacocoReport] Rule violated for class quality.ch32.ApprovalBook: branches covered ratio is 0.00, but expected minimum is 0.10
> [ant:jacocoReport] Rule violated for class quality.ch32.ApprovalBook.1: branches covered ratio is 0.00, but expected minimum is 0.10
> [ant:jacocoReport] Rule violated for class quality.ch32.Fees: branches covered ratio is 0.00, but expected minimum is 0.10
> BUILD FAILED in 3s
> ```

### 실행했는데 빨간 줄이 있어요

영수증 코드에서 프린터가 예외를 던지는 경우를 시험했어요.

```java src=quality/ch33/Refund#receipt
public static String receipt(long paid, Printer printer) {
    String text = "환불 " + paid + "원";
    printer.print(text);                    // 여기서 예외가 나면
    return text;                            // 이 줄은 돌지 않아요
}
```

![[te-33-4_돌았는데_빨강.svg]]

JaCoCo는 줄마다 표시를 넣지 않아요. 코드의 **군데군데에 표시**(probe)를 두고, 그 표시를 지나면 앞의 명령들이 실행됐다고 봐요. 표시에 닿기 전에 예외가 나면 실행된 줄도 빨간색으로 남아요.

예외 테스트가 있는데 그 줄이 빨간색이면 **테스트가 없는 것이 아닐 수** 있어요. 보고서를 믿고 같은 테스트를 또 쓰기 전에 확인해요.

> [!quote]- 실행 기록 원본: 프린터가 고장 났을 때
> ```text out=quality/33-throws
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> Refund     명령 3/26  분기 0/4  줄 1/6
> Refund.java 4번째 줄: 빨강 (명령 0/3, 분기 0/0)
> Refund.java 7번째 줄: 빨강 (명령 0/7, 분기 0/2)
> Refund.java 8번째 줄: 빨강 (명령 0/8, 분기 0/2)
> Refund.java 14번째 줄: 초록 (명령 3/3, 분기 0/0)
> Refund.java 15번째 줄: 빨강 (명령 0/3, 분기 0/0)
> Refund.java 16번째 줄: 빨강 (명령 0/2, 분기 0/0)
> ```

### 만들어 준 코드가 비율을 흔들어요

`equals`, `hashCode`, `toString`은 도구가 만들어 줘요. 아무도 시험하지 않는데 세기는 세요. 금액만 읽는 같은 테스트로 세 클래스를 재 봤어요.

![[te-33-5_만들어_준_코드.svg]]

자바 record와 Kotlin data class는 컴파일러가 만든 부분을 JaCoCo가 알아보고 빼요. 손으로 가진 코드는 뺄 수 없어요. 이 비율을 올리려고 `toString`을 부르는 테스트를 쓰는 것은 **숫자를 위한 일**이에요. record로 바꾸거나, 까닭을 적고 셈에서 빼요.

**정확히 말하면** 무엇을 빼는지는 JaCoCo와 컴파일러의 버전에 따라 달라요. 이 숫자는 JaCoCo 0.8.16, Java 21, Kotlin 2.3.21의 값이에요. 도구를 올린 날 비율이 변했다면 테스트가 아니라 **세는 방법**이 바뀐 것일 수 있어요.

### 없는 코드는 셀 수 없어요

커버리지는 **써 놓은 코드**만 나눠요. "이미 환불한 것은 거절한다"는 요구를 아예 안 만들었다면 그 줄이 없으니 빨간색도 없어요. 100%는 "코드를 다 지나갔다"이지 "요구를 다 지켰다"가 아니에요. 요구에서 테스트로 이어지는 표는 [[TE-11부_통합_프로젝트와_설계_면접#^te-40|40장]]에서 만들어요.

### 테스트를 시험해요: 확인을 지워도 비율이 그대로인지 봐요

`WeakFeeTests`에서 `assertTrue`를 지우고 부르기만 하게 바꿔 보세요. 여전히 `명령 25/25  분기 4/4  줄 3/3`이에요. 비율이 떨어졌다면 확인을 지운 것이 아니라 **부르는 입력**이 줄어든 거예요.

### 무엇을 고를까요

| 쓰는 법 | 도움이 되는 것 | 망가지는 때 |
|---|---|---|
| 빨간 줄 목록 읽기 | 아무도 안 본 위험을 찾아요 | 빨간 줄을 없애는 것이 목표가 되면 |
| 이번에 바꾼 줄만 보기 | 새 코드의 빈 곳을 리뷰에서 물어요 | 옮기기만 한 줄도 바뀐 줄로 나와요 |
| 전체 비율 기준 | 갑자기 떨어진 것을 알아채요 | 빼는 목록이 늘거나 확인 없는 테스트가 늘 때 |
| 중요한 모듈마다 기준 | 평균 뒤에 숨는 것을 막아요 | 기준의 까닭을 아무도 모를 때 |

모두에게 맞는 숫자는 없어요. 비율은 **질문을 시작하는 숫자**로 쓰고, 믿을지는 결함을 심어서 정해요.

> [!note]- 실험 카드: 100%인데 틀린 요금
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 요금이 약속한 금액과 같아요 |
> | 잘못될 경우 | 모든 줄이 초록인데 고객의 청구 금액이 틀려요 |
> | 실행 범위 | 한 JVM, JaCoCo로 실행한 명령 기록 |
> | 준비와 행동 | 같은 다섯 입력을 두 테스트로 실행 |
> | 기대값의 출처 | 요금표 |
> | 오류 신호 | 커버리지에서는 나오지 않아요. 결함을 심으면 나와요 |
> | 놓칠 수 있는 위험 | 만들지 않은 요구, 다른 값, 여러 요청의 순서 |
> | 다음 확인 | 코드를 바꿔 살아남는 것 찾기 [[TE-9부_테스트가_결함을_찾아내는_능력#^te-34|34장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 커버리지는 실행됐는지를 세고, 맞는지 확인했는지는 세지 않아요.
2. 비율은 분모와 세는 단위와 모듈을 함께 말해야 뜻이 있어요.
3. 낮은 곳은 찾아가서 묻고, 높은 곳은 결함을 심어서 물어요.

**직접 바꿔 볼 과제**: `RefundTests`에 테스트를 두 개 더해 `Refund.amount`의 분기를 4/4로 만들어 보세요. 그다음 `paid / 2`를 `paid / 3`으로 바꿔도 통과하는 테스트로 고쳐 보세요. 비율은 어떻게 되나요?

**면접 질문**: "커버리지 목표를 몇 %로 잡겠습니까?" → [[TE_면접_질문#^iv-33|면접 질문 33]]

문제 풀기는 [[TE_연습문제#^ex-33|연습문제 33]].

**다음 장으로 넘어갈 기준**: 여러분 팀의 커버리지 숫자를 두고 무엇을 세고 무엇을 뺐는지 말하면 넘어가요.

### 출처

- [JaCoCo 측정 단위](https://www.jacoco.org/jacoco/trunk/doc/counters.html): 명령, 분기, 줄의 뜻, 예외는 분기로 세지 않음, 색의 뜻.
- [JaCoCo 자주 묻는 질문](https://www.jacoco.org/jacoco/trunk/doc/faq.html): 예외로 끊기면 실행된 줄도 덮인 것으로 표시되지 않는 까닭.
- [Gradle JaCoCo 플러그인](https://docs.gradle.org/current/userguide/jacoco_plugin.html): 기준 확인 작업은 `check`에 저절로 붙지 않음.
- 직접 실행: `quality.ch33`, JaCoCo 0.8.16, Gradle 8.14.3, Java 21.0.13, Kotlin 2.3.21. **증거의 수준**: 한 JVM의 실행 기록. 모듈별 표는 설명하려고 만든 숫자예요.

---

## 34장. 테스트 하나를 지워도 결과가 같은 이유는? ^te-34

### 먼저 답부터

**그 테스트만 알아보던 결함이 없었기 때문이에요. 코드를 일부러 틀리게 바꿔 보면 어느 테스트가 무엇을 지키는지 보여요.**

![[te-34-1_틀리게_바꾸면.svg]]

- 틀린 코드가 **살아남으면** 입력, 확인, 실행 범위 가운데 하나가 모자라요.
- 바꿔도 뜻이 같은 코드는 **아무도 못 잡아요.** 점수를 100점으로 만들 필요는 없어요.
- 도구는 기호를 바꿔요. **빠진 요구**는 사람이 심어야 해요.

### 어떤 일이 있었나요

> 테스트가 느려서 정리하기로 했어요. 하나를 지우고 돌리니 모두 통과, 하나를 더 지워도 통과였어요. "없어도 되는 테스트였네" 하고 다섯 개를 지웠어요. 맞는 코드에서는 **테스트를 전부 지워도** 통과해요.

이 장을 마치면 테스트를 지우거나 남길 까닭을 결함으로 설명할 수 있어요. 손으로 심은 결함([[TE-2부_입력과_정답을_설계하는_방법#^te-04|04장]])과 커버리지([[TE-9부_테스트가_결함을_찾아내는_능력#^te-33|33장]])를 알면 돼요.

### 지킬 약속: 요금 식을 틀리게 바꾸면 빨간색

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | [[TE-2부_입력과_정답을_설계하는_방법#^te-04\|04장]]의 여덟 예제와 [[TE-9부_테스트가_결함을_찾아내는_능력#^te-33\|33장]]의 두 테스트 |
| 처음 상태 | 맞는 코드에서 모두 통과 |
| 일어나는 일 | 코드의 한 곳을 틀리게 바꾸고 테스트를 다시 돌림 |
| 기대 결과 | 적어도 한 테스트가 실패 |
| 있으면 안 되는 일 | 뜻이 바뀌었는데 모두 통과 |

### 하나씩 빼면 하나뿐인 증인이 보여요

맞는 코드에서는 테스트를 빼도 아무 일이 없어요. **틀린 코드**에서 빼 봐야 해요. 결함 다섯을 두고 여덟 예제가 각각 무엇을 잡는지 적었어요.

#### 실행 직전: 무엇을 지워도 괜찮을까요?

예제는 0, 1, 599, 600, 601, 1,199, 1,200, 1,201초예요. 하나만 지울 수 있다면 어느 것을 지울까요? 절대 지우면 안 되는 것은요?

#### 실행 직후: 두 개는 하나뿐인 증인이었어요

![[te-34-2_예제마다_잡는_것.svg]]

최소 200원을 받는 M4는 **0초만** 알아봐요. 1초까지 무료인 M3은 **1초만** 알아봐요. 나머지는 하나를 빼도 다른 것이 잡아요.

그렇다고 세 개만 남기면 될까요? 이 표는 **우리가 떠올린 다섯 결함**에 대한 답이에요. M5 칸은 모두 비어 있어요. 떠올리지 못한 결함 앞에서는 여덟 개도 부족했어요.

> [!quote]- 실행 기록 원본: 하나씩 뺀 여덟 번
> ```text out=quality/34-hand
> 여덟 개 모두: M1 M2 M3 M4
>     0초를 뺌: M1 M2 M3
>     1초를 뺌: M1 M2 M4
>   599초를 뺌: M1 M2 M3 M4
>   600초를 뺌: M1 M2 M3 M4
>   601초를 뺌: M1 M2 M3 M4
> 1,199초를 뺌: M1 M2 M3 M4
> 1,200초를 뺌: M1 M2 M3 M4
> 1,201초를 뺌: M1 M2 M3 M4
> 같은 결함을 잡는 가장 작은 묶음: 3개짜리 2가지
>   예: 0초, 1초, 600초
> ```

### 도구가 여덟 번 바꿔 봤어요

**변이 테스트**(mutation testing)는 도구가 코드를 한 곳씩 바꾸고 그때마다 테스트를 돌려요. 바뀐 코드를 **변이**(mutant)라고 불러요. 자바에서는 **PIT**를 써요.

| PIT가 바꾸는 것 | 예 |
|---|---|
| 경계 (Conditionals Boundary) | `<`를 `<=`로 |
| 조건 뒤집기 (Negate Conditionals) | `==`를 `!=`로 |
| 계산 (Math) | `+`를 `-`로, `/`를 `*`로 |
| 돌려주는 값 (Primitive Returns) | 계산한 값 대신 0 |

[[TE-9부_테스트가_결함을_찾아내는_능력#^te-33|33장]]의 두 테스트로 요금 코드를 바꿔 봤어요. 커버리지는 둘 다 100%였어요.

확인하는 테스트는 **여덟 개를 모두** 잡았어요. 음수만 아니면 되는 테스트는 **여섯 개를 놓쳤어요.**

```text out=quality/34-weak lines=2-9
price 7번째 줄  NegateConditionals         KILLED
price 8번째 줄  NegateConditionals         SURVIVED
price 9번째 줄  Math                       SURVIVED
price 9번째 줄  Math                       SURVIVED
price 9번째 줄  Math                       SURVIVED
price 9번째 줄  Math                       SURVIVED
price 9번째 줄  PrimitiveReturns           SURVIVED
모두 8개: SURVIVED 6 KILLED 2
```

`KILLED`는 테스트가 실패해서 **잡았다**는 뜻이고, `SURVIVED`는 지나갔는데 **아무도 몰랐다**는 뜻이에요. 요금을 계산하는 줄은 더하기를 빼기로 바꿔도, 답을 0으로 바꿔도 모두 통과했어요.

> [!quote]- 실행 기록 원본: 두 테스트와 여덟 변이
> 요금을 확인하는 테스트:
> ```text out=quality/34-strong
> price 7번째 줄  ConditionalsBoundary       KILLED
> price 7번째 줄  NegateConditionals         KILLED
> price 8번째 줄  NegateConditionals         KILLED
> price 9번째 줄  Math                       KILLED
> price 9번째 줄  Math                       KILLED
> price 9번째 줄  Math                       KILLED
> price 9번째 줄  Math                       KILLED
> price 9번째 줄  PrimitiveReturns           KILLED
> 모두 8개: KILLED 8
> ```
> 음수인지만 보는 테스트:
> ```text out=quality/34-weak
> price 7번째 줄  ConditionalsBoundary       KILLED
> price 7번째 줄  NegateConditionals         KILLED
> price 8번째 줄  NegateConditionals         SURVIVED
> price 9번째 줄  Math                       SURVIVED
> price 9번째 줄  Math                       SURVIVED
> price 9번째 줄  Math                       SURVIVED
> price 9번째 줄  Math                       SURVIVED
> price 9번째 줄  PrimitiveReturns           SURVIVED
> 모두 8개: SURVIVED 6 KILLED 2
> ```

> [!note]- 더 깊이: 점수는 무엇을 무엇으로 나눈 것일까요
> 흔히 "잡은 변이 ÷ 만든 변이"를 변이 점수라고 불러요. 위의 두 테스트는 8/8과 2/8이에요. 커버리지처럼 **분모를 물어야** 해요. 어느 연산자를 켰는지, 아무도 안 부른 코드의 변이를 넣었는지, 시간 초과를 잡은 것으로 치는지에 따라 달라져요.

### 결과 네 가지는 고칠 곳이 달라요

같은 요금을 하나씩 세는 코드로 네 가지 결과를 한자리에 모았어요.

```java src=quality/ch34/Counter#counter
public static long price(long seconds) {
    long won = 0;
    for (long start = 1; start <= seconds; start += 600) won += 200;
    return won;
}
public static long larger(long a, long b) {
    return a > b ? a : b;                   // 같을 때는 어느 쪽을 줘도 같아요
}
public static long members(long won) {      // 아무 테스트도 부르지 않아요
    return won / 2;
}
```

| 결과 | 여기서 바뀐 것 | 까닭 | 다음에 할 일 |
|---|---|---|---|
| `KILLED` | `<=`를 `<`로 | 601초가 400원이 아니라 200원이 됨 | 없음 |
| `TIMED_OUT` | `start`를 늘리는 대신 줄임 | 되풀이가 끝나지 않아요. 알아챈 것으로 봐요 | 너무 많으면 시간 제한을 확인 |
| `NO_COVERAGE` | `members`의 나누기 | 아무 테스트도 부르지 않아요 | **실행 범위**: 부르는 테스트를 더하거나 코드를 지움 |
| `SURVIVED` | `larger`의 `>`를 `>=`로 | 아래에서 설명해요 | 입력이나 확인을 바꾸거나, 까닭을 적고 남김 |

> [!quote]- 실행 기록 원본: 열 변이의 결과
> ```text out=quality/34-counter
> price 8번째 줄  ConditionalsBoundary       KILLED
> price 8번째 줄  Math                       KILLED
> price 8번째 줄  Math                       TIMED_OUT
> price 8번째 줄  NegateConditionals         TIMED_OUT
> price 9번째 줄  PrimitiveReturns           KILLED
> larger 12번째 줄  ConditionalsBoundary       SURVIVED
> larger 12번째 줄  NegateConditionals         KILLED
> larger 12번째 줄  PrimitiveReturns           KILLED
> members 15번째 줄  Math                       NO_COVERAGE
> members 15번째 줄  PrimitiveReturns           NO_COVERAGE
> 모두 10개: TIMED_OUT 2 SURVIVED 1 NO_COVERAGE 2 KILLED 5
> ```

살아남은 변이를 보면 차례로 물어요.

1. 그 줄을 **부르나요?** 아니면 실행 범위를 넓혀요.
2. 두 코드의 답이 **달라지는 입력**이 있나요? 있는데 테스트에 없으면 입력을 더해요.
3. 그 입력이 있는데도 통과했다면 **확인이 약한 거예요.** 음수인지만 보던 테스트가 여기에 해당해요.
4. 어떤 입력에서도 답이 같다면 바뀐 것이 없는 거예요.

### 바꿔도 뜻이 같으면 잡을 수 없어요

![[te-34-4_바꿔도_같은_코드.svg]]

`>`와 `>=`는 두 수가 같을 때만 다른 길로 가요. 그런데 같을 때는 어느 쪽을 줘도 같은 수예요. 이런 것을 **동등 변이**(equivalent mutant)라고 해요. 잡는 테스트를 만들 수 없어요.

**정확히 말하면** 도구는 동등 변이를 완벽하게 가려내지 못해요. 살아남은 것 가운데 무엇이 동등한지는 사람이 까닭을 적어야 해요. 그래서 "변이 점수 100%"를 규칙으로 삼으면 의미 없는 코드 고치기가 시작돼요. `Math.max(a, b)`처럼 **갈림길이 없는 코드**로 바꾸면 이 변이도 사라져요.

### 만점을 받은 테스트가 M5를 놓쳤어요

![[te-34-3_만점인데_놓친_것.svg]]

PIT는 있는 기호를 바꿀 뿐 **새 규칙을 써 넣지 않아요.** 최대 600원이라는 규칙이 잘못 들어온 M5, 환불 거절을 아예 빼먹은 코드, 두 요청이 겹치는 경우는 만들지 않아요.

| | 손으로 심은 결함 | PIT의 변이 |
|---|---|---|
| 출처 | 요구, 실제 사고, 팀의 경험 | 기호 바꾸기 규칙 |
| 잘 찾는 것 | 빠진 규칙, 순서, 중복 | 약한 확인, 빠진 경계 |
| 못 보는 것 | 떠올리지 못한 것 | 여러 곳을 함께 고친 결함, 외부와의 약속 |
| 값 | 사람의 시간 | 컴퓨터의 시간. 변이마다 테스트를 돌려요 |

이 책은 장마다 "테스트를 시험해요"에서 손으로 심었어요. 둘을 함께 쓰는 순서는 이래요. 사고와 요구에서 **먼저 손으로** 심고, 계산과 조건이 많은 작은 코드에 도구를 붙여요.

### 테스트를 시험해요: 살아남은 것 하나를 없애 봐요

`WeakFeeTests`의 `>= 0`을 정확한 금액으로 바꾸면 `SURVIVED 6`이 0이 돼야 해요. 바꿨는데 `NO_COVERAGE`가 늘었다면 확인이 아니라 **대상 테스트의 이름**이 틀린 거예요. PIT는 `-Pcode`와 `-Ptests`로 받은 것만 봐요.

### 무엇을 고를까요

| 상황 | 할 일 |
|---|---|
| 테스트를 지우려고 해요 | 그 테스트만 잡는 결함이 있는지 심어 봐요. 있으면 남겨요 |
| 요금, 할인, 권한처럼 조건이 많아요 | PIT를 그 패키지에만 돌려요 |
| 스프링과 DB가 필요한 테스트예요 | PIT보다 손으로 하나씩 심어요. 변이마다 서버를 켜면 너무 느려요 |
| 매번 돌리기에 오래 걸려요 | 바뀐 코드만, 또는 밤마다 돌려요([[TE-10부_성능과_지속적_통합#^te-38\|38장]]) |

> [!note]- 실험 카드: 지워도 되는 테스트일까요?
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 요금 식이 틀리면 테스트가 알아채요 |
> | 잘못될 경우 | 지운 뒤 같은 결함이 다시 들어와도 초록색 |
> | 실행 범위 | 자바 객체 하나, 변이마다 새로 실행 |
> | 준비와 행동 | 결함 다섯과 변이 여덟을 하나씩 켜고 테스트 실행 |
> | 기대값의 출처 | 요금표 |
> | 오류 신호 | `SURVIVED`와 `NO_COVERAGE` |
> | 놓칠 수 있는 위험 | 빠진 요구, 여러 곳의 결함, 동시 실행 |
> | 다음 확인 | 배포를 막을 기준으로 쓸지 [[TE-10부_성능과_지속적_통합#^te-39|39장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 테스트의 값은 통과한 횟수가 아니라 그 테스트가 있어야 드러나는 결함으로 재요.
2. 살아남은 변이는 부르는지, 달라지는 입력이 있는지, 확인하는지 차례로 물어요.
3. 도구의 만점은 도구가 만든 결함에 대한 만점이라, 요구와 사고에서 온 결함을 따로 심어요.

**직접 바꿔 볼 과제**: `Counter.members`를 부르는 테스트를 하나 써서 `NO_COVERAGE` 두 개를 없애 보세요. 그리고 `larger`를 `Math.max`로 바꾸면 변이가 몇 개 남는지 세어 보세요.

**면접 질문**: "테스트가 충분한지 어떻게 판단합니까?" → [[TE_면접_질문#^iv-34|면접 질문 34]]

문제 풀기는 [[TE_연습문제#^ex-34|연습문제 34]].

**다음 장으로 넘어갈 기준**: 여러분의 테스트 하나를 골라 "이 테스트가 없으면 이런 결함을 몰라요"라고 말하면 넘어가요.

### 출처

- [PIT 기본 개념](https://pitest.org/quickstart/basic_concepts): 잡힘, 살아남음, 미실행, 시간 초과의 뜻과 동등 변이.
- [PIT 변이 연산자](https://pitest.org/quickstart/mutators): 기본으로 켜진 연산자와 바꾸는 규칙.
- 직접 실행: `quality.ch34`, PIT 1.31.1, pitest-junit5-plugin 1.2.3, Gradle 플러그인 1.19.0. **증거의 수준**: 한 JVM의 계산 코드. 같은 테스트도 연산자 설정이 다르면 변이의 수가 달라요.

---

## 35장. 가끔 실패하는 테스트를 어떻게 고칠까? ^te-35

### 먼저 답부터

**다시 돌려 초록색으로 만들지 말고, 처음 실패의 조건을 적은 뒤 한 번에 하나만 바꿔 까닭을 찾아요.**

![[te-35-1_한_번에_하나만.svg]]

- 다시 돌리면 **결함은 그대로고 신호만** 사라져요.
- 실패한 테스트가 범인이 아니라 **피해자**일 때가 많아요.
- 잠깐 빼 두려면 **책임자와 돌아올 날**을 함께 적어요.

### 어떤 일이 있었나요

> CI가 가끔 빨갰어요. 다시 누르면 초록이 되니 "실패하면 세 번까지 다시"를 설정했어요. 조용해졌어요. 한 달 뒤 보상이 두 번 나간 고객이 나왔고, 그 결함을 알리던 테스트는 한 달 내내 **열 번에 세 번** 실패하고 있었어요.

이 장을 마치면 가끔 실패하는 테스트를 받아 까닭을 하나씩 지워 갈 수 있어요. 테스트가 서로 영향을 주는 까닭([[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-09|09장]])과 시간 다루기([[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-11|11장]])를 알면 돼요.

### 지킬 약속: 코드가 같으면 결과도 같다

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | 바뀌지 않은 코드와 테스트 |
| 처음 상태 | 새로 켠 JVM |
| 일어나는 일 | 순서, 시각, 시드, 동시 실행, CPU의 바쁨이 날마다 다름 |
| 기대 결과 | 언제 어디서 돌려도 같은 판정 |
| 있으면 안 되는 일 | 까닭을 모르는 빨간색, 까닭을 모르는 초록색 |

이렇게 코드가 같은데 결과가 달라지는 테스트를 **흔들리는 테스트**(flaky test)라고 불러요.

### 다시 돌리면 결함이 조용해져요

보상이 두 번 나가는 결함 때문에 열 번에 세 번 실패하는 테스트가 있다고 해요. 재시도를 늘리면 어떻게 보일까요?

![[te-35-3_다시_하면_사라진다.svg]]

테스트가 흔들리는 까닭은 **테스트에 있을 수도, 제품에 있을 수도** 있어요. 재시도는 둘을 가리지 않고 숨겨요. 재시도를 쓰더라도 처음 실패를 버리지 말고 "다시 해서 통과함"으로 따로 세요.

반대로 제품과 상관없는 흔들림도 그냥 두면 커져요. 백 번에 한 번 실패하는 테스트가 100개 모이면 전체가 빨간색일 확률이 **63.4%** 예요. 그러면 아무도 빨간색을 믿지 않아요.

> [!note]- 더 깊이: 큰 회사에서는 얼마나 흔할까요
> 구글이 2016년에 낸 글에 따르면 전체 실행의 약 1.5%가 흔들린 결과였고, 테스트의 거의 16%가 어느 정도 흔들렸어요. 통과하다가 실패로 바뀐 것 가운데 약 84%에 흔들리는 테스트가 끼어 있었어요. 한 회사의 오래된 숫자라 여러분의 팀과는 다를 수 있어요.
>
> 같은 글은 빼 두기에도 값이 있다고 적어요. 진짜 경쟁 조건이나 제품의 결함을 쉽게 가릴 수 있어요.

> [!quote]- 실행 기록 원본: 재시도와 확률
> ```text out=quality/35-retry
> 진짜 결함이 있어 열 번에 세 번 실패하는 테스트
>   1번까지 다시 하면 빨간색이 되는 비율: 계산 30.0%, 흉내 29.9%
>   2번까지 다시 하면 빨간색이 되는 비율: 계산 9.0%, 흉내 8.8%
>   3번까지 다시 하면 빨간색이 되는 비율: 계산 2.7%, 흉내 2.7%
>   4번까지 다시 하면 빨간색이 되는 비율: 계산 0.8%, 흉내 0.8%
> 백 번에 한 번 실패하는 테스트가 모이면
>   1개: 전체가 빨간색일 확률 1.0%
>   10개: 전체가 빨간색일 확률 9.6%
>   100개: 전체가 빨간색일 확률 63.4%
>   500개: 전체가 빨간색일 확률 99.3%
> 고친 뒤 열 번 통과했을 때, 아직 안 고쳐졌는데도 그럴 확률
>   원래 50% 실패하던 것: 0.1%
>   원래 30% 실패하던 것: 2.8%
>   원래 10% 실패하던 것: 34.9%
>   원래 1% 실패하던 것: 90.4%
> ```

### 처음 실패의 조건을 적어 둬요

가끔 실패하는 것은 다시 돌리면 사라져요. **그 순간**에 적어야 해요. JUnit의 **확장**(extension, 테스트 앞뒤에 끼워 넣는 코드)으로 실패할 때 저절로 남겼어요.

**코드: 실패한 순간에 남기는 것**

```java src=quality/ch35/Evidence#evidence
@Override public void beforeTestExecution(ExtensionContext c) {
    order.add(c.getDisplayName());
}

@Override public void testFailed(ExtensionContext c, Throwable cause) {
    System.out.println("실패: " + c.getDisplayName() + " / " + cause.getMessage());
    System.out.println("  시드 " + setting(c, "execution.order.random.seed")
            + ", 시간대 " + ZoneId.systemDefault());
    System.out.println("  앞에서 돈 것 " + order.subList(0, order.size() - 1));
    System.out.println("  병렬 " + setting(c, "execution.parallel.enabled")
            + ", 코어 " + Runtime.getRuntime().availableProcessors());
    System.out.println("  살아 있는 스레드 " + liveThreads());
}
```

**남은 기록**

```text out=quality/35-evidence lines=2-6
실패: 장부가_비어_있다() / expected: <[]> but was: <[늦은 보상]>
  시드 1, 시간대 Etc/UTC
  앞에서 돈 것 [끝나지_않은_일을_남긴다()]
  병렬 정하지 않음, 코어 4
  살아 있는 스레드 [보상-일꾼]
```

여기에 커밋 번호, 컨테이너 로그, 마지막 DB 상태를 더하면 다른 사람이 이어서 조사할 수 있어요.

#### 실행 직전: 누가 장부에 넣었을까요?

`장부가_비어_있다`는 시작하자마자 장부를 비워요. 그런데 "늦은 보상"이 들어 있어요. 위의 기록에서 **앞에서 돈 것**과 **살아 있는 스레드**를 보고 범인을 짚어 보세요.

#### 실행 직후: 앞 테스트가 끝나지 않은 일을 남겼어요

![[te-35-2_피해자와_범인.svg]]

```java src=quality/ch35/EvidenceTests#late
@Test void 끝나지_않은_일을_남긴다() {
    Thread.ofPlatform().name("보상-일꾼").start(() -> {     // 기다리지 않고 끝나요
        sleep(30); LEDGER.add("늦은 보상"); sleep(100);
    });
}
@Test void 장부가_비어_있다() {
    LEDGER.clear();
    sleep(60);
    assertEquals(List.of(), LEDGER);
}
```

앞 테스트는 일꾼을 시작만 하고 끝났어요. 초록색이에요. 일꾼은 살아남아 **다음 테스트의 장부**에 썼어요. 순서가 바뀌면 둘 다 통과해요. 실패한 테스트만 고치면 다음에는 다른 테스트가 피해자가 돼요.

**코드: 시작한 일은 시작한 테스트가 끝까지 봐요**

```java src=WaitForWorkTests#join
@Test void 시작한_일이_끝난_것을_본다() throws Exception {
    var worker = Thread.ofPlatform().start(() -> {
        sleep(30); ledger.add("보상");
    });
    assertTrue(worker.join(Duration.ofSeconds(5)), "일꾼이 안 끝남");
    assertEquals(List.of("보상"), ledger);
}
```

> [!quote]- 실행 기록 원본: 순서가 바뀌었을 때와 고친 뒤
> 순서가 바뀌어 결함이 숨은 실행이에요.
> ```text out=quality/35-hidden
> ✓ 장부가_비어_있다
> ✓ 끝나지_않은_일을_남긴다
> 발견 2, 성공 2, 실패 0, 건너뜀 0
> ```
> 고친 뒤에는 어느 쪽이 먼저 돌아도 통과해요.
> ```text out=quality/35-waits
> [시드 1]
> ✓ 시작한_일이_끝난_것을_본다
> ✓ 장부가_비어_있다
> 발견 2, 성공 2, 실패 0, 건너뜀 0
> [시드 20260]
> ✓ 장부가_비어_있다
> ✓ 시작한_일이_끝난_것을_본다
> 발견 2, 성공 2, 실패 0, 건너뜀 0
> ```

### 한 번에 하나만 바꿔서 까닭을 찾아요

흔들리는 테스트 다섯 개를 준비했어요. 조건을 하나만 바꿔 열 번씩, 매번 새 JVM으로 돌렸어요. 결과는 `먼저 답부터`의 그림이에요.

**코드: 바꾼 조건**

```java src=quality/ch35/Trace#factors
results.put("그대로", repeat(i -> List.of()));
results.put("순서만", repeat(i -> List.of(ORDER + "Random",
        "junit.jupiter.execution.order.random.seed=" + i)));
results.put("시각만", repeat(i -> List.of("-Dnow=2026-03-10T23:30:00Z")));
results.put("시드만", repeat(i -> List.of("-Dseed=" + (i + 3))));
results.put("병렬만", repeat(i -> List.of(
        "junit.jupiter.execution.parallel.enabled=true",
        "junit.jupiter.execution.parallel.mode.classes.default=concurrent")));
results.put("CPU만", busy(() -> repeat(i -> List.of())));
```

그대로 열 번 돌리면 **모두 통과**했어요. "내 컴퓨터에서는 되는데요"가 이 줄이에요. 조건을 바꾸자 테스트마다 다른 칸이 빨갛게 됐어요. 바꾼 것이 곧 까닭이에요.

| 흔들리게 하는 것 | 드러내는 방법 | 고치는 방법 |
|---|---|---|
| 남은 상태와 순서 | 순서를 섞고 시드를 적어요 | 테스트마다 새 객체, 필요한 상태는 스스로 준비 |
| 시각, 시간대 | 시계를 자정 앞뒤로 돌려요 | 시각을 테스트가 정해요([[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-11\|11장]]) |
| 무작위 값 | 시드를 바꿔 여러 번 | 찾은 값을 예제로 고정해요([[TE-9부_테스트가_결함을_찾아내는_능력#^te-32\|32장]]) |
| 함께 쓰는 포트, 파일 | 동시에 돌려요 | 빈 포트(`0`)와 임시 폴더를 받아요 |
| 느린 컴퓨터 | CPU를 바쁘게 해요 | 끝난 신호를 기다려요([[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-30\|30장]]) |
| 함께 쓰는 DB | 순서를 섞고 두 번 이어서 돌려요 | 테스트마다 자기 데이터와 자기 id([[TE-6부_저장소와_트랜잭션_테스트#^te-21\|21장]]) |
| 남은 캐시 | 캐시를 비운 것과 남긴 것을 비교 | 키에 테스트 이름을 넣거나 비우고 시작([[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31\|31장]]) |
| 끝나지 않은 일 | 남은 스레드를 적어요 | 시작한 테스트가 기다려요 |

> [!example]- 다섯 테스트의 흔들리는 모습과 고친 모습
> **코드: 앞 테스트가 먼저 돌았다고 믿음**
> ```java src=AShakyTests#state
> static final List<String> LEDGER = Collections.synchronizedList(new ArrayList<>());
> 
> @Test void 가_장부에_한_건을_적는다() {
>     LEDGER.add("R1");
>     assertFalse(LEDGER.isEmpty());
> }
> @Test void 나_장부를_비우고_시작한다() {
>     if (LEDGER.contains("R1")) LEDGER.clear();  // 앞 테스트가 먼저 돌았다고 믿어요
>     else fail("R1이 없음. 앞 테스트가 아직 안 돌았어요");
> }
> ```
> **코드: 고침**
> ```java src=ASteadyTests#state
> final List<String> ledger = new ArrayList<>();      // 테스트마다 새 장부
> 
> @Test void 가_장부에_한_건을_적는다() { ledger.add("R1"); assertEquals(1, ledger.size()); }
> @Test void 나_장부는_비어서_시작한다() { assertEquals(List.of(), ledger); }
> ```
> **코드: 밤 11시 뒤에 실패함**
> ```java src=AShakyTests#time
> @Test void 다_한_시간_뒤도_오늘이다() {
>     var now = LocalDateTime.now(CLOCK);
>     assertEquals(now.toLocalDate(), now.plusHours(1).toLocalDate());
> }
> ```
> **코드: 고침**
> ```java src=ASteadyTests#time
> @Test void 다_자정을_넘기면_다음_날이다() {
>     var now = LocalDateTime.of(2026, 3, 10, 23, 30);    // 시각을 테스트가 정해요
>     assertEquals(LocalDate.of(2026, 3, 11), now.plusHours(1).toLocalDate());
> }
> ```
> **코드: 홀수가 나오면 1원이 사라짐**
> ```java src=AShakyTests#seed
> @Test void 라_둘로_나눠도_합이_같다() {
>     // 가끔 홀수
>     int won = RANDOM.nextInt(1, 10) * 100 + (RANDOM.nextInt(4) == 0 ? 1 : 0);
>     assertEquals(won, won / 2 + won / 2);
> }
> ```
> **코드: 고침**
> ```java src=ASteadyTests#seed
> @ParameterizedTest @ValueSource(ints = {700, 701})      // 찾은 홀수를 고정해요
> void 라_나누고_남은_1원을_더한다(int won) {
>     assertEquals(won, won / 2 + (won - won / 2));
> }
> ```
> **코드: 느리면 실패함**
> ```java src=AShakyTests#slow
> @Test void 마_30ms_안에_끝난다() throws Exception {
>     var done = new CompletableFuture<String>();
>     Thread.ofPlatform().start(() -> { work(); done.complete("끝"); });
>     assertDoesNotThrow(() -> done.get(30, TimeUnit.MILLISECONDS));
> }
> ```
> **코드: 고침**
> ```java src=ASteadyTests#slow
> @Test void 마_끝날_때까지_기다린다() throws Exception {
>     var done = new CompletableFuture<String>();
>     Thread.ofPlatform().start(() -> { work(); done.complete("끝"); });
>     // 제한은 고장 났을 때만 써요
>     assertEquals("끝", done.get(20, TimeUnit.SECONDS));
> }
> ```
> **코드: 정해진 포트**
> ```java src=AShakyTests#port
> @Test void 바_정해진_포트를_연다() throws Exception {
>     try (var server = new ServerSocket(18_099)) { Thread.sleep(50); assertTrue(server.isBound()); }
> }
> ```
> **코드: 고침**
> ```java src=ASteadyTests#port
> @Test void 바_빈_포트를_받는다() throws Exception {
>     try (var server = new ServerSocket(0)) { Thread.sleep(50); assertTrue(server.getLocalPort() > 0); }
> }
> ```
> 고친 것을 같은 여섯 조건에서 열 번씩 다시 돌렸어요.
> ```text out=quality/35-steady
> 테스트마다 10번 가운데 실패한 횟수: 그대로, 순서만, 시각만, 시드만, 병렬만, CPU만
> 가_장부에_한_건을_적는다: 0, 0, 0, 0, 0, 0
> 나_장부는_비어서_시작한다: 0, 0, 0, 0, 0, 0
> 다_자정을_넘기면_다음_날이다: 0, 0, 0, 0, 0, 0
> 라_나누고_남은_1원을_더한다(int) > [1] won = 700: 0, 0, 0, 0, 0, 0
> 라_나누고_남은_1원을_더한다(int) > [2] won = 701: 0, 0, 0, 0, 0, 0
> 마_끝날_때까지_기다린다: 0, 0, 0, 0, 0, 0
> 바_빈_포트를_받는다: 0, 0, 0, 0, 0, 0
> 사_옆에서도_빈_포트를_받는다: 0, 0, 0, 0, 0, 0
> ```

홀수에서 1원이 사라진 것은 **테스트가 아니라 나누는 규칙**의 결함이었어요. 시드를 고정해 초록색으로 만들었다면 그 결함을 묻어 버렸을 거예요.

> [!quote]- 실행 기록 원본: 조건마다 열 번
> ```text out=quality/35-trace
> 테스트마다 10번 가운데 실패한 횟수: 그대로, 순서만, 시각만, 시드만, 병렬만, CPU만
> 가_장부에_한_건을_적는다: 0, 0, 0, 0, 0, 0
> 나_장부를_비우고_시작한다: 0, 6, 0, 0, 0, 0
> 다_한_시간_뒤도_오늘이다: 0, 0, 10, 0, 0, 0
> 라_둘로_나눠도_합이_같다: 0, 0, 0, 2, 0, 0
> 마_30ms_안에_끝난다: 0, 0, 0, 0, 0, 10
> 바_정해진_포트를_연다: 0, 0, 0, 0, 10, 0
> 사_옆에서도_같은_포트를_연다: 0, 0, 0, 0, 0, 0
> ```

> [!note]- 더 깊이: JUnit이 정한 순서는 늘 같아요
> JUnit은 따로 정하지 않으면 **정해져 있지만 일부러 알아보기 어려운 순서**로 돌려요. 그래서 순서에 기대는 결함이 오래 숨어 있어요. `MethodOrderer.Random`을 켜면 섞이고, 시드는 `junit.jupiter.execution.order.random.seed`로 정해요. 정하지 않으면 실행마다 다른 시드를 쓰고 `CONFIG` 수준의 로그에 남겨요. 그 로그를 켜 두지 않으면 다시 만들 수 없어요.
>
> 작은 시드가 다른 순서를 준다는 보장은 없어요. 테스트 두 개를 섞었더니 시드 1부터 8까지 모두 **같은 순서**였어요. 순서를 골고루 보려면 큰 수도 섞어요.

### 고쳤다는 것도 증명해야 해요

고친 뒤 열 번 돌려 모두 통과했어요. 고쳐진 걸까요?

![[te-35-4_열_번_통과의_뜻.svg]]

백 번에 한 번 실패하던 테스트라면 **안 고쳤어도** 열 번 통과하는 일이 흔해요. 그래서 횟수를 늘리는 것보다 까닭을 되살리는 쪽이 확실해요.

1. 까닭이 된 조건(자정, 동시 실행, 순서)을 켜서 **열 번이면 열 번 실패하게** 만들어요.
2. 그 상태에서 고쳐요.
3. 같은 조건에서 통과하는지, 그대로 둔 조건에서도 통과하는지 봐요.

### 빼 두려면 돌아올 날을 적어요

당장 못 고치는 테스트가 모두의 배포를 막을 때가 있어요. 그때는 잠깐 빼 둘 수 있어요. 이것을 **격리**(quarantine)라고 불러요. `@Disabled`만 붙이면 영영 돌아오지 않아요.

![[te-35-5_빼_두는_길.svg]]

```java src=QuarantineTests#use
@Quarantine(owner = "보상 팀 이안", until = "2026-01-31",
        evidence = "시드 7에서 실패")
@Test void 보상이_한_번만_나간다() { fail("아직 안 고쳤어요"); }
```

기한 전에는 건너뛰면서 **누가, 언제까지, 무엇을 보고** 뺐는지 출력해요. 기한 다음 날 저절로 다시 돌아 빨간색이 돼요.

```text out=quality/35-before lines=1-3
- 보상이_한_번만_나간다  (건너뜀: 격리: 보상 팀 이안, 2026-01-31까지, 시드 7에서 실패)
✓ 옆의_테스트는_계속_돈다
발견 2, 성공 1, 실패 0, 건너뜀 1
```

> [!example]- 기한을 확인하는 확장과 기한 뒤의 실행
> ```java src=quality/ch35/Quarantine#quarantine
> @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD)
> @ExtendWith(Quarantine.Rule.class)
> public @interface Quarantine {
>     String owner();
>     String until();
>     String evidence();
> 
>     class Rule implements ExecutionCondition {
>         @Override public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext c) {
>             var q = c.getElement().map(e -> e.getAnnotation(Quarantine.class)).orElse(null);
>             if (q == null) return enabled("격리 안 함");
>             boolean due = today().isAfter(LocalDate.parse(q.until()));
>             String who = q.owner() + ", " + q.until() + "까지, " + q.evidence();
>             return due ? enabled("격리 기한이 지남: " + who) : disabled("격리: " + who);
>         }
> ```
> ```text out=quality/35-after
> ✕ 보상이_한_번만_나간다
>     AssertionFailedError: 아직 안 고쳤어요
> ✓ 옆의_테스트는_계속_돈다
> 발견 2, 성공 1, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

빼 둔 동안 그 테스트가 지키던 위험은 **아무도 보지 않아요.** 돈과 권한을 지키는 테스트라면 빼기 전에 대신할 확인(더 작은 테스트, 배포 뒤 감시)을 정해요. 빼 둔 테스트도 밤마다 따로 돌려 자료를 모아요.

### 테스트를 시험해요: 고친 것이 까닭을 고쳤는지 봐요

`ASteadyTests`를 `Trace steady`로 돌리면 여섯 조건에서 모두 0이 나와야 해요. 한 칸이라도 빨가면 그 조건은 아직 까닭이에요. 거꾸로 **흔들리는 쪽에서 아무것도 안 빨개지면** 조건이 켜지지 않은 거예요. 병렬 실행은 설정 이름이 틀려도 조용히 무시돼요.

### 무엇을 고를까요

| 대처 | 써도 되는 때 | 남겨야 하는 것 |
|---|---|---|
| 까닭을 찾아 고치기 | 늘 첫째 선택 | 까닭을 되살린 조건과 그 조건의 테스트 |
| 격리 | 배포가 막히고 고치는 데 며칠이 걸릴 때 | 책임자, 기한, 처음 실패의 증거, 대신할 확인 |
| 자동 재시도 | 밖의 네트워크처럼 우리가 못 고치는 것 | 다시 해서 통과한 횟수. 늘면 조사 |
| 지우기 | 지키는 위험이 다른 테스트에 있을 때 | 그 결함을 심어 다른 테스트가 잡는 것([[TE-9부_테스트가_결함을_찾아내는_능력#^te-34\|34장]]) |
| 시간 늘리기 | 거의 쓰지 않아요 | 얼마나 걸려야 정상인지의 근거 |

> [!note]- 실험 카드: 다시 누르면 초록색
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 같은 코드는 언제나 같은 판정이에요 |
> | 잘못될 경우 | 진짜 결함의 신호를 재시도가 숨겨요 |
> | 실행 범위 | 매번 새 JVM, 조건마다 열 번 |
> | 준비와 행동 | 순서, 시각, 시드, 병렬, CPU를 하나씩만 바꿈 |
> | 기대값의 출처 | 그대로 돌린 열 번의 결과 |
> | 오류 신호 | 한 조건에서만 늘어난 실패 횟수 |
> | 놓칠 수 있는 위험 | 두 조건이 함께일 때만 나는 실패, 운영체제 차이 |
> | 다음 확인 | CI에서 처음 실패를 버리지 않기 [[TE-10부_성능과_지속적_통합#^te-38|38장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 재시도는 테스트의 흔들림과 제품의 결함을 함께 숨기니, 처음 실패를 적고 조사해요.
2. 조건을 한 번에 하나만 바꾸면 빨갛게 된 칸이 까닭을 가리켜요.
3. 빼 둔 테스트에는 책임자, 기한, 증거가 있고 기한이 지나면 저절로 돌아와요.

**직접 바꿔 볼 과제**: `AShakyTests`를 `-Dnow=2026-03-10T22:59:59Z`와 `-Dnow=2026-03-10T23:00:00Z`로 돌려 보세요. 1초 차이로 무엇이 바뀌나요? 여러분 회사의 CI는 어느 시간대로 돌고 있나요?

**면접 질문**: "가끔 실패하는 테스트를 만나면 어떻게 합니까?" → [[TE_면접_질문#^iv-35|면접 질문 35]]

문제 풀기는 [[TE_연습문제#^ex-35|연습문제 35]].

**다음 장으로 넘어갈 기준**: 여러분 팀에서 다시 눌러 통과시킨 테스트를 하나 떠올려, 바꿔 볼 조건 하나와 적어 둘 증거 하나를 말하면 넘어가요.

### 출처

- [JUnit 6.0.3 실행 순서](https://docs.junit.org/6.0.3/writing-tests/test-execution-order.html): 정해져 있지만 일부러 알아보기 어려운 기본 순서.
- [JUnit 6.0.3 MethodOrderer.Random](https://docs.junit.org/6.0.3/api/org.junit.jupiter.api/org/junit/jupiter/api/MethodOrderer.Random.html): 기본 시드, 정하는 방법, 로그 수준.
- [구글 테스트 블로그, Flaky Tests at Google](https://testing.googleblog.com/2016/05/flaky-tests-at-google-and-how-we.html): 2016년의 비율과 재시도, 격리의 값.
- 직접 실행: `quality.ch35`, 조건마다 새 JVM 열 번, 코어 4개. **증거의 수준**: 일부러 만든 결함이라 까닭이 하나씩이에요. 실제 테스트는 둘 이상이 겹칠 수 있고, 실패한 횟수는 돌릴 때마다 달라요.
