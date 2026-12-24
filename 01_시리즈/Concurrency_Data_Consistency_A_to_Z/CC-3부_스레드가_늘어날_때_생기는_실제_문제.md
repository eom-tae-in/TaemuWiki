---
tags: [java, kotlin]
---
# 3부. 스레드가 늘어날 때 생기는 실제 문제 ^part-3

이전: [[CC-2부_Java_메모리_모델과_동기화|2부]] · [[CC_학습_로드맵|학습 로드맵]] · 다음: [[CC-4부_데이터베이스가_보장하는_범위|4부]]

> [!abstract] 3부에서 할 수 있게 되는 일
> 라이브러리가 스레드와 자료구조를 대신 다뤄 줄 때, **어디까지 맡길 수 있고 어디부터 내 책임인지** 나누게 돼요. 마지막에는 가상 스레드와 코루틴을 써도 그대로 남는 문제를 직접 봐요. 락이 무엇을 잠그는지([[CC-2부_Java_메모리_모델과_동기화#^cc-06|06장]])와 교착의 고리([[CC-2부_Java_메모리_모델과_동기화#^cc-07|07장]])를 그릴 수 있으면 준비가 됐어요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-08\|08장]] | 동시성 컬렉션을 쓰면 여러 줄의 로직도 안전할까? | 확인과 변경을 메서드 하나로 합치거나, 만지는 스레드를 하나로 정해요 |
| [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-09\|09장]] | 스레드 풀 크기는 무엇을 기준으로 잡을까? | 가장 좁은 곳에서 거꾸로 스레드 수와 줄 길이를 계산해요 |
| [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-10\|10장]] | 타임아웃이 뜨면 작업도 멈췄을까? | 포기, 취소, 완료를 나눠서 다뤄요 |
| [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-11\|11장]] | 가상 스레드나 코루틴을 쓰면 경쟁이 없어질까? | 기다림의 비용과 경쟁을 구별하고, 한도를 따로 둬요 |

---

## 08장. 동시성 컬렉션을 쓰면 여러 줄의 로직도 안전할까? ^cc-08

### 먼저 답부터

**메서드 하나하나는 안전하지만, 두 번 나눠 부르면 그 사이는 아무도 지켜 주지 않아요.**

![[cc-08-1_안전한_지도의_틈.svg]]

- 확인과 변경은 `putIfAbsent`, `compute`, `merge`처럼 **메서드 하나**에 맡겨요.
- 지도가 지키는 것은 "어떤 객체를 가리키나"까지예요. 그 객체의 **속**은 따로 지켜야 해요.
- 만지는 스레드를 하나로 정하면 락도, 동시성 컬렉션도 필요 없어요.

### 어떤 일이 있었나요

> 대여 현황을 `HashMap`에 담았다가 리뷰에서 "스레드에 안전하지 않다"는 말을 듣고 `ConcurrentHashMap`으로 바꿨어요. 오류는 사라졌는데, 한 자전거에 두 명이 배정되는 일은 그대로예요.

이 장을 마치면 `ConcurrentHashMap`을 쓴 코드에서 틈이 남은 줄을 찾아 고칠 수 있어요. 한 번에 확인하고 바꾸기([[CC-2부_Java_메모리_모델과_동기화#^cc-05|05장]])를 알면 충분해요.

### 컬렉션의 안전은 "호출 한 번"의 안전이에요

| 자료구조 | 혼자 쓸 때 | 여럿이 쓸 때 | 여러 번 부른 로직 |
|---|---|---|---|
| `HashMap` | 맞아요 | 값이 사라지거나 구조가 망가질 수 있어요 | 안 지켜요 |
| `Collections.synchronizedMap` | 맞아요 | 호출마다 락 하나로 지켜요 | 안 지켜요. 같은 락을 직접 걸면 돼요 |
| `ConcurrentHashMap` | 맞아요 | 호출마다 지키고, 키가 다르면 대개 함께 진행해요 | 안 지켜요. **합친 메서드**가 있어요 |

`HashMap`을 바꾼 것은 옳았어요. 다만 고친 것은 지도가 망가지는 문제였고, 두 명이 배정되는 문제는 **우리가 쓴 두 줄** 사이에 있어요.

### 확인과 변경을 메서드 하나로 합쳐요

#### 실행 직전: 두 요청이 모두 확인을 마쳤어요

배리어로 두 요청을 확인과 `put` 사이에 세웠어요. 1,000번 중 몇 번이나 두 명이 성공할까요? `putIfAbsent`로 바꾸면요?

#### 실행 직후: 합친 메서드에서는 0번이에요

![[cc-08-2_한_줄로_합치기.svg]]

1,000번이 모두 틀린 것은 일부러 같은 자리에 세웠기 때문이에요. 운영에서는 가끔 틀리고, 그래서 늦게 발견돼요.

**코드: 넣은 사람만 `null`을 받아요**

```java src=MapSteps#claim
static boolean claimInTwoSteps(
        ConcurrentHashMap<String, String> holder, String bike, String user,
        CyclicBarrier gate) throws Exception {
    boolean empty = !holder.containsKey(bike);   // 비었나?
    if (empty) holder.put(bike, user);           // 그럼 내가
    return empty;
}
static boolean claimAtOnce(
        ConcurrentHashMap<String, String> holder, String bike, String user,
        CyclicBarrier gate) throws Exception {
    return holder.putIfAbsent(bike, user) == null;
}
```

`putIfAbsent`는 **원래 있던 값**을 돌려줘요. `null`이면 비어 있었고 내가 넣은 거예요. 돌려준 값을 버리면 졌는지 모르는 채로 성공했다고 답하게 돼요.

| 하려는 일 | 메서드 | 진 것을 아는 방법 |
|---|---|---|
| 없을 때만 넣기 | `putIfAbsent(k, v)` | `null`이 아니면 졌어요 |
| 없으면 만들어 넣기 | `computeIfAbsent(k, f)` | 만든 값과 받은 값이 다르면 남이 먼저예요 |
| 읽고 계산해서 넣기 | `compute`, `merge` | 지지 않고 차례로 해요 |
| 예상한 값일 때만 바꾸기 | `replace(k, old, new)`, `remove(k, old)` | `false`면 졌어요 |

> [!quote]- 코드와 실행 기록 원본: MapSteps.java
> ```java src=MapSteps#mutable
> var logs = new ConcurrentHashMap<String, List<Integer>>();
> logs.put("B17", new ArrayList<>());                    // 지도는 안전, 목록은 아님
> together(pool, 4, 5_000, () -> logs.get("B17").add(1));
> ```
> ```java src=MapSteps#immutable
> var safe = new ConcurrentHashMap<String, List<Integer>>();
> together(pool, 4, 500, () -> safe.compute("B17", (k, old) -> {
>     var next = new ArrayList<>(old == null ? List.<Integer>of() : old);
>     next.add(1);
>     return List.copyOf(next);                        // 새 목록으로 갈아 끼워요
> }));
> ```
> ```text out=java/MapSteps
> containsKey 다음 put: 1,000번 중 두 명 성공 1,000번
> putIfAbsent:          1,000번 중 두 명 성공 0번
> 10만 번 세기: get 다음 put 51,211 / merge 100,000
> 값이 ArrayList: 20,000개를 넣어 10,948개 남음, 도중에 난 예외 {}
> compute + 불변 목록: 2,000개를 넣어 2,000개 남음
> compute 안에서 300ms 쉬면, 같은 키를 바꾸려던 쪽도 약 300ms 기다림, 결과 {B17=2}
> ```

### 꺼낸 객체를 고치는 것은 지도 밖의 일이에요

![[cc-08-3_지도_안의_값.svg]]

`logs.get("B17").add(1)`에서 지도가 하는 일은 `get`까지예요. `add`는 `ArrayList`의 일이고, `ArrayList`는 여럿이 만지면 값을 잃어요. 이 실행에서는 예외 하나 없이 절반 가까이 사라졌어요. 다시 돌리면 가끔 `ArrayIndexOutOfBoundsException`도 나와요.

고치는 길은 셋이에요. 값을 **바뀌지 않는 객체**로 두고 새것으로 갈아 끼우기, 값 자체를 동시성 도구로 바꾸기(`ConcurrentLinkedQueue`, `AtomicInteger`), 값을 고치는 일도 `compute` **안에서만** 하기예요. 마지막 방법은 누군가 밖에서 `get`으로 꺼내 고치는 순간 깨지니, 바뀌지 않는 객체를 먼저 고르세요.

### compute 안에서는 짧게 계산만 해요

![[cc-08-4_계산하는_동안의_기다림.svg]]

`compute`는 그 키의 자물쇠를 쥔 채로 함수를 불러요. 안에서 DB나 외부 API를 부르면 같은 키를 바꾸려는 요청이 모두 그만큼 기다려요.

**정확히 말하면** 다른 키도 기다릴 수 있어요. Java 문서는 "다른 스레드의 일부 갱신이 막힐 수 있으니 계산은 짧고 단순해야 한다"고 적어요. 안에서 **같은 지도를 다시 고치는 것**도 금지예요. 끝나지 않을 재귀를 알아채면 `IllegalStateException`을 던져요. 그냥 읽는 `get`은 막히지 않아요.

### 여러 키를 함께 바꾸면 중간 모습이 보여요

자전거를 한 대여소에서 다른 곳으로 옮기면 합계는 늘 100대여야 해요. 옮기는 동안 다른 스레드가 0.5초 동안 계속 세어 봤어요.

| 지도를 바꾸는 방법 | 보인 합계 |
|---|---|
| 대여소마다 따로 `merge` | 99, 100, 101 |
| 새 지도를 다 만든 뒤 통째로 갈아 끼움 | 100만 |

**코드: 읽는 쪽은 늘 완성된 지도를 봐요**

```java src=Snapshot#whole
static volatile Map<String, Integer> photo = Map.of("가람역", 50, "누리공원", 50);
static synchronized void movePhoto(int n) {        // 바꾸는 쪽끼리는 한 번에 하나
    var next = new HashMap<>(photo);
    next.merge("가람역", -n, Integer::sum);
    next.merge("누리공원", n, Integer::sum);
    photo = Map.copyOf(next);                      // 다 만든 뒤 통째로 갈아 끼워요
}
static int countPhoto() {
    return photo.values().stream().mapToInt(i -> i).sum();
}
```

이렇게 한 시점의 모습을 바뀌지 않게 담아 둔 것을 **스냅샷**(snapshot)이라고 해요. 읽는 일이 많고 바꾸는 일이 드문 설정이나 요금표에 잘 맞아요. 바꿀 때마다 전부 복사하니 자주 바뀌는 큰 자료에는 맞지 않아요.

**정확히 말하면** `ConcurrentHashMap`의 `size()`와 순회는 도는 동안의 변화를 볼 수도, 못 볼 수도 있어요. 문서는 이런 값을 살펴보는 데는 써도 **프로그램의 판단에는 쓰지 말라**고 해요. "`size() < 10`이면 넣기"는 틀린 코드예요.

> [!quote]- 코드와 실행 기록 원본: Snapshot.java
> ```java src=Snapshot#parts
> static final ConcurrentHashMap<String, Integer> live =
>         new ConcurrentHashMap<>(Map.of("가람역", 50, "누리공원", 50));
> static void moveLive(int n) {
>     live.merge("가람역", -n, Integer::sum);
>     live.merge("누리공원", n, Integer::sum);       // 이 사이에 세면 합이 달라요
> }
> static int countLive() { return live.values().stream().mapToInt(i -> i).sum(); }
> ```
> ```text out=java/Snapshot
> 칸마다 바꾸는 지도를 세면: [99, 100, 101]대로 보임
> 통째로 갈아 끼우는 지도를 세면: [100]대로 보임
> ```

### 만지는 스레드가 하나면 틈이 생길 수 없어요

![[cc-08-5_한_명만_만지기.svg]]

요청은 지도를 직접 만지지 않고 부탁을 줄에 넣어요. 스레드 하나가 순서대로 처리하니, 안에서 `HashMap`을 써도 되고 규칙이 여러 줄이어도 돼요. 이 구조를 **단일 작성자**(single writer)라고 해요.

**코드: 대여소 스레드가 하는 일 전부**

```java src=OneWriter#work
private void work() {
    try {
        while (true) {
            var ask = asks.take();                 // 온 순서대로 하나씩
            var before = holder.putIfAbsent(ask.bike(), ask.user());
            ask.answer().complete(before == null);
        }
    } catch (InterruptedException stop) { /* 문을 닫아요 */ }
}
```

자전거 10대에 요청 5,000건을 보냈더니 10건만 성공했어요. 대신 한 스레드의 속도가 전체의 한계가 되고, 그 스레드가 멈추면 모두 멈춰요. 줄은 100자리로 정했고, 꽉 차면 0.2초만 기다려 보고 거절해요. 일이 몰릴 때 메모리를 지키려는 거예요([[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-09|09장]]).

`BlockingQueue`는 비었을 때 `take`가 기다리고, 꽉 찼을 때 `put`이 기다리는 줄이에요. 꽉 찼을 때 어떻게 할지는 고르는 메서드가 달라요.

| 꽉 찼을 때 | 넣는 메서드 |
|---|---|
| 자리가 날 때까지 기다림 | `put` |
| 정한 시간만 기다림 | `offer(값, 시간, 단위)` |
| 바로 `false` | `offer(값)` |
| 바로 예외 | `add` |

> [!quote]- 코드와 실행 기록 원본: OneWriter.java
> ```java src=OneWriter#fields
> private final Map<String, String> holder = new HashMap<>();   // work()만 만져요
> private final BlockingQueue<Ask> asks = new ArrayBlockingQueue<>(100);
> private final Thread owner = new Thread(this::work, "대여소");
> ```
> ```java src=OneWriter#take
> CompletableFuture<Boolean> take(String bike, String user)
>         throws InterruptedException {
>     var answer = new CompletableFuture<Boolean>();
>     if (!asks.offer(new Ask(bike, user, answer), 200, TimeUnit.MILLISECONDS))
>         answer.completeExceptionally(new RejectedExecutionException("혼잡"));
>     return answer;
> }
> ```
> ```text out=java/OneWriter
> 자전거 10대, 요청 5,000건: 성공 10, 이미 나감 4,990, 혼잡 0
> ```

### 무엇을 고를까요

| 보호 카드 | `putIfAbsent`로 자전거 차지하기 |
|---|---|
| 무엇을 지키나 | 키 하나에 주인 한 명 |
| 어디까지 지키나 | 같은 프로그램 안의 같은 지도 객체 |
| 언제 결정되나 | `putIfAbsent`가 `null`을 돌려준 순간 |
| 지면 어떻게 하나 | 돌려받은 값이 지금 주인이에요. "이미 나갔어요"라고 답해요 |
| 남는 위험 | 다른 키나 다른 저장소와 함께 바꾸는 일, 서버가 꺼지면 사라지는 것([[CC-4부_데이터베이스가_보장하는_범위#^cc-12\|12장]]), 서버가 두 대인 것([[CC-7부_여러_인스턴스와_분산_환경#^cc-24\|24장]]) |

**상황별로 고르기**

| 하려는 일 | 고를 것 | 언제 부족해지나 |
|---|---|---|
| 키 하나를 확인하고 바꾸기 | `putIfAbsent`, `compute`, `merge` | 여러 키를 함께 바꿔야 할 때 |
| 자주 읽고 가끔 통째로 바꾸기 | `volatile` + `Map.copyOf` | 자주 바뀌고 클 때 |
| 규칙이 여러 줄이고 순서가 중요 | 단일 작성자 + 제한된 줄 | 한 스레드로 처리량이 모자랄 때 |
| 여러 키를 함께 바꾸기 | 락([[CC-2부_Java_메모리_모델과_동기화#^cc-06\|06장]]) | 저장돼야 할 때는 DB로 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 헬멧 재고를 `if (stock.get(k) > 0) stock.put(k, stock.get(k) - 1);`로 팔아요. 메서드 하나로 합치고, **팔렸는지도** 호출한 쪽에 알려 주게 고쳐 보세요. [[CC_연습문제#^ex-08|연습문제 08]] · [[CC_연습문제_해설#^sol-08|해설 08]]

**면접 질문**: "`ConcurrentHashMap`을 쓰면 `containsKey` 다음에 `put`해도 되나요?" [[CC_면접_질문#^iv-08|면접 질문 08]]
- 꼬리 질문: `compute` 안에서 외부 API를 부르면 무슨 일이 생기나요?
- 꼬리 질문: 값이 `ArrayList`이면 안전한가요?

**핵심 세 문장**
1. 동시성 컬렉션은 호출 한 번을 지켜요. 호출과 호출 사이의 틈은 내 코드의 것이에요.
2. 확인과 변경을 메서드 하나로 합치고, 돌려준 값으로 이겼는지 확인해요.
3. 지도에서 꺼낸 객체를 고치는 일은 지도가 지켜 주지 않으니, 값은 바뀌지 않는 객체로 둬요.

**다음 장으로 넘어갈 기준**: 여러 번 부른 지도 코드에서 틈을 짚고 합친 메서드로 바꿀 수 있으면 돼요. 그런데 줄과 스레드가 나왔으니 궁금해져요. 스레드는 몇 개, 줄은 몇 자리여야 할까요?

### 출처

- `compute`의 원자성, 짧아야 하는 계산, 지도를 다시 고치지 말라는 규칙, `size`의 쓰임: [Java 21 ConcurrentHashMap](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/ConcurrentHashMap.html)
- 꽉 찼을 때의 메서드 비교: [Java 21 BlockingQueue](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/BlockingQueue.html)
- 직접 실행(단일 JVM, 코어 4개): `MapSteps`, `Snapshot`, `OneWriter`

---

## 09장. 스레드 풀 크기는 무엇을 기준으로 잡을까? ^cc-09

### 먼저 답부터

**요청 수가 아니라 가장 좁은 곳(코어, DB 연결, 상대의 한도)이 감당하는 만큼만 잡고, 넘치는 일은 짧은 줄과 빠른 거절로 받아요.**

![[cc-09-1_작업이_가는_곳.svg]]

- 자바의 풀은 스레드를 늘리기 전에 **줄부터** 채워요.
- 끝없는 줄은 실패를 없애지 않아요. **늦게, 한꺼번에** 터지게 해요.
- 풀 안의 작업이 같은 풀의 작업을 기다리면, 일할 사람이 남지 않을 수 있어요.

### 어떤 일이 있었나요

> 무료 이용 행사 날 응답이 느려졌어요. 스레드 풀을 200개에서 800개로 늘렸는데 더 느려졌고, 30분 뒤에는 메모리가 모자라 서버가 꺼졌어요. 느릴 뿐 실패는 없다고 생각했는데, 줄에 서 있던 요청 수만 건이 한꺼번에 사라졌어요.

이 장을 마치면 스레드 수와 줄 길이를 숫자로 계산하고, 넘칠 때 무엇을 할지 정할 수 있어요.

### 줄이 꽉 차야 스레드가 늘어요

**스레드 풀**(thread pool)은 스레드를 미리 만들어 두고 작업을 나눠 주는 도구예요. 작업마다 스레드를 새로 만들면 만드는 비용이 들고, 몰리면 스레드가 끝없이 늘어나니까요.

**코드: 평소 2명, 바쁘면 4명, 줄은 두 자리**

```java src=PoolOrder#pool
var pool = new ThreadPoolExecutor(
        2, 4,                               // 평소 2명, 바쁘면 4명까지
        1, TimeUnit.SECONDS,                // 늘어난 사람은 1초 놀면 퇴근
        new ArrayBlockingQueue<>(2),        // 줄은 두 자리
        new ThreadPoolExecutor.AbortPolicy());   // 자리가 없으면 거절
```

많은 사람이 "바빠지면 먼저 4명까지 늘고, 그다음에 줄을 선다"고 생각하는데 반대예요. 그래서 늦게 온 작업 5와 6이 먼저 줄을 선 작업 3과 4보다 **먼저 시작해요.**

**정확히 말하면** 줄에 끝이 없으면 줄이 꽉 찰 일이 없어서 **최대 크기는 아무 뜻이 없어요.** `Executors.newFixedThreadPool`이 그런 줄을 써요. 반대로 `newCachedThreadPool`은 줄이 없고 스레드가 끝없이 늘 수 있어요. 양쪽 다 어딘가에 끝이 없으니, 서버에서는 `ThreadPoolExecutor`로 두 숫자를 직접 정해요.

> [!quote]- 실행 기록 원본: PoolOrder.java
> ```text out=java/PoolOrder
> 작업 1: 기본 스레드가 바로 시작  (스레드 1, 줄 0)
> 작업 2: 기본 스레드가 바로 시작  (스레드 2, 줄 0)
> 작업 3: 줄에서 대기         (스레드 2, 줄 1)
> 작업 4: 줄에서 대기         (스레드 2, 줄 2)
> 작업 5: 스레드를 늘려서 시작    (스레드 3, 줄 2)
> 작업 6: 스레드를 늘려서 시작    (스레드 4, 줄 2)
> 작업 7: 거절             (스레드 4, 줄 2)
> 작업 8: 거절             (스레드 4, 줄 2)
> ```

### 끝없는 줄은 실패를 늦출 뿐이에요

#### 실행 직전: 처리할 수 있는 양의 두 배가 와요

스레드 2개가 40ms짜리 일을 하니 1초에 50건을 처리해요. 요청은 1초에 100건이 와요. 1.2초 뒤 줄은 몇 건일까요?

#### 실행 직후: 줄도, 기다림도 계속 자라요

![[cc-09-2_끝없이_길어지는_줄.svg]]

끝없는 줄에서는 거절이 0건이라 멀쩡해 보여요. 하지만 뒤에 온 사람일수록 오래 기다리고, 손님은 이미 떠났는데 서버는 떠난 사람의 일을 해요. 줄을 5자리로 줄이면 절반을 거절하는 대신, 받은 요청은 0.1초 안에 시작해요.

넘칠 때 하는 일을 **거부 정책**이라고 해요.

| 정책 | 넘치면 | 언제 |
|---|---|---|
| `AbortPolicy`(기본) | 예외를 던져요 | "잠시 뒤 다시"라고 바로 답할 때 |
| `CallerRunsPolicy` | 부탁한 스레드가 직접 해요 | 부탁하는 쪽을 저절로 느리게 하고 싶을 때 |
| `DiscardPolicy`, `DiscardOldestPolicy` | 조용히 버려요 | 없어져도 되는 일에만. 버린 수는 꼭 세요 |

부탁한 쪽이 직접 하게 하면 같은 요청 120건을 하나도 버리지 않았고, 기다림도 0.1초쯤이었어요. 그동안 새 부탁을 넣지 못해서 들어오는 속도가 줄었기 때문이에요. 이렇게 뒤가 밀리면 앞을 늦추는 것을 **역압**(backpressure)이라고 해요. 단, 부탁하는 쪽이 웹 요청을 받는 스레드라면 그 스레드가 묶여서 다른 요청까지 느려져요.

> [!quote]- 실행 기록 원본: EndlessQueue.java
> ```text out=java/EndlessQueue
> 끝없는 줄 (newFixedThreadPool이 쓰는 줄)
>     40건 도착: 줄에 선 요청 20건
>     80건 도착: 줄에 선 요청 40건
>    120건 도착: 줄에 선 요청 60건
>    시작한 요청 120건, 거절 0건, 시작까지 가장 오래 기다린 시간 1,199ms
> 줄 5자리, 넘치면 거절
>     40건 도착: 줄에 선 요청 5건
>     80건 도착: 줄에 선 요청 5건
>    120건 도착: 줄에 선 요청 5건
>    시작한 요청 65건, 거절 55건, 시작까지 가장 오래 기다린 시간 108ms
> 줄 5자리, 넘치면 부탁한 쪽이 직접
>     40건 도착: 줄에 선 요청 4건
>     80건 도착: 줄에 선 요청 5건
>    120건 도착: 줄에 선 요청 3건
>    시작한 요청 120건, 거절 0건, 시작까지 가장 오래 기다린 시간 101ms
> ```

### 같은 풀에 맡기고 기다리면 아무도 남지 않아요

![[cc-09-3_자기_줄을_기다리는_작업.svg]]

**코드: 풀 안에서 같은 풀에 맡기고 기다리기**

```java src=PoolInPool#rent
static String rent(ExecutorService own, ExecutorService helper,
                   CyclicBarrier both) throws Exception {
    Future<String> price = helper.submit(() -> "1,500원");   // 요금 계산을 맡기고
    return "대여 " + price.get(1, TimeUnit.SECONDS);         // 여기서 기다려요
}
```

`own`과 `helper`가 같은 풀이면 1초를 기다려도 요금 계산이 시작되지 못했고, 다른 풀이면 둘 다 끝났어요. 교착의 고리([[CC-2부_Java_메모리_모델과_동기화#^cc-07|07장]])인데 락이 없어서 JVM이 찾아 주지 않아요. 한두 건일 때는 멀쩡하다가 **풀이 꽉 찬 순간에만** 나타나요.

고치는 방법은 기다리지 않기(결과가 나오면 이어서 하기, [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-10|10장]]), 다른 풀에 맡기기, 모든 기다림에 시간 한도 두기예요.

> [!quote]- 실행 기록 원본: PoolInPool.java
> ```text out=java/PoolInPool
> 같은 풀(2명)에 맡김: 1초를 기다려도 요금 계산이 시작되지 못함 (TimeoutException)
> 다른 풀에 맡김     : 대여 1,500원, 대여 1,500원
> ```

### 스레드를 늘려도 뒤가 좁으면 그대로예요

![[cc-09-4_늘려도_빨라지지_않는_때.svg]]

| 하는 일 | 스레드 수의 출발점 | 왜 |
|---|---|---|
| 계산만 함(CPU) | 코어 수쯤 | 코어보다 많으면 번갈아 하는 비용만 늘어요 |
| 외부 응답을 기다림(I/O) | 코어 수 × (1 + 기다리는 시간 ÷ 계산하는 시간) | 기다리는 동안 다른 스레드가 코어를 써요 |
| 한도가 있는 곳을 씀 | **그 한도** | 나머지는 문 앞에서 줄만 서요 |

20ms짜리 DB 작업을 연결 10개로 하면 1초에 500건이 한계예요. 스레드를 160개로 늘려도 490건쯤이었어요. 행사 날의 서버가 이 경우예요. 풀을 네 배로 늘려도 연결은 그대로였고, 기다리는 스레드가 메모리만 더 썼어요.

**정확히 말하면** 출발점이지 정답이 아니에요. 실제 부하로 재면서 고쳐요. DB 연결 수도 많을수록 좋지 않아요. HikariCP 문서는 `코어 수 × 2 + 디스크 수`에서 시작해 재 보라고 하고, **작은 풀에 스레드가 줄을 서는 쪽**이 낫다고 해요. 이때의 코어는 우리 서버가 아니라 **DB 서버**의 코어예요. 서버를 늘리면 연결도 서버 수만큼 곱해지는 것을 잊지 마세요.

> [!quote]- 실행 기록 원본: PoolSize.java
> ```text out=java/PoolSize
> 코어 4개, 1초에 끝낸 작업 수
> 스레드   계산만    20ms 기다림   20ms 기다림(연결 10개)
>    1      371         49         49
>    4     1468        197        197
>   10     1485        490        482
>   40     1442       1904        490
>  160     1341       6964        491
> ```

### 가장 좁은 곳에서 거꾸로 정해요

![[cc-09-5_가장_좁은_곳에서_거꾸로.svg]]

계산에는 식 하나면 돼요. **동시에 진행 중인 수 = 1초에 들어오는 수 × 한 건에 걸리는 시간**(초)이에요. 리틀의 법칙(Little's law)이라고 해요.

| 정할 것 | 계산 | 값 |
|---|---|---:|
| DB가 1초에 끝내는 수 | 연결 10 ÷ 0.02초 | 500건 |
| 스레드 | DB 연결을 오래 쥐는 일이면 연결 수와 같게 | 10 |
| 줄의 자리 | 기다려도 되는 시간 0.1초 × 500건 | 50 |
| 넘친 요청 | 바로 503과 `Retry-After` | |

줄의 길이는 메모리가 아니라 **손님이 기다려 줄 시간**으로 정해요. 외부 결제처럼 느린 곳은 풀을 따로 둬요. 결제가 느려져도 조회까지 멈추지 않게요. 배의 칸막이에서 이름을 따 **벌크헤드**(bulkhead)라고 해요.

### 무엇을 고를까요

| 보호 카드 | 크기를 정한 풀과 줄 |
|---|---|
| 무엇을 지키나 | 메모리, DB 연결, 상대의 한도, 받은 요청의 응답 시간 |
| 어디까지 지키나 | 이 서버 한 대. 서버가 늘면 합계도 늘어요([[CC-7부_여러_인스턴스와_분산_환경#^cc-24\|24장]]) |
| 언제 결정되나 | 줄에 넣는 순간 받거나 거절해요 |
| 지면 어떻게 하나 | 503으로 바로 답하고, 언제 다시 오면 되는지 알려 줘요 |
| 남는 위험 | 거절은 정합성을 지키지 않아요. 중복과 유실은 따로 막아야 해요 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 계산이 무거운 일 | 코어 수만큼의 작은 풀 |
| DB 작업 | 스레드보다 **연결 수**를 먼저 정하기 |
| 느린 외부 호출 | 따로 둔 풀이나 세마포어, 짧은 시간 한도 |
| 서버가 꺼져도 해야 하는 일 | 메모리의 줄이 아니라 DB의 작업 표([[CC-7부_여러_인스턴스와_분산_환경#^cc-26\|26장]]) |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 결제사는 한 번에 200ms가 걸리고, 동시에 20건까지만 받아 줘요. 손님에게는 1초 안에 답해야 해요. 스레드 수와 줄의 자리를 계산하고, 150건이 한꺼번에 오면 몇 건을 거절하는지 적으세요. [[CC_연습문제#^ex-09|연습문제 09]] · [[CC_연습문제_해설#^sol-09|해설 09]]

**면접 질문**: "스레드 풀 크기는 어떻게 정하나요?" [[CC_면접_질문#^iv-09|면접 질문 09]]
- 꼬리 질문: `corePoolSize` 2, `maximumPoolSize` 100, 줄은 무제한이에요. 스레드는 몇 개까지 늘까요?
- 꼬리 질문: 풀을 두 배로 늘렸는데 더 느려졌어요. 어디를 보나요?

**핵심 세 문장**
1. 풀은 줄부터 채우고 스레드를 늘려요. 줄에 끝이 없으면 최대 크기는 쓰이지 않아요.
2. 스레드 수는 가장 좁은 곳의 한도에서, 줄의 길이는 손님이 기다려 줄 시간에서 나와요.
3. 같은 풀에 맡긴 일을 기다리지 말고, 모든 기다림에 시간 한도를 둬요.

**다음 장으로 넘어갈 기준**: 한도와 걸리는 시간을 보고 스레드 수와 줄의 자리를 계산할 수 있으면 돼요. 그런데 시간 한도가 지나 포기한 일은, 정말 멈춘 걸까요?

### 출처

- 줄이 먼저이고 스레드가 나중인 규칙, 줄의 세 종류, 거부 정책: [Java 21 ThreadPoolExecutor](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/ThreadPoolExecutor.html)
- 작은 연결 풀과 시작점 공식: [HikariCP About Pool Sizing](https://github.com/brettwooldridge/HikariCP/wiki/About-Pool-Sizing)
- 기다림과 계산의 비율로 정하는 식은 『Java Concurrency in Practice』 8.2절에서 널리 알려진 추정식이에요. 이 책에서 원문을 다시 확인하지는 않았어요
- 직접 실행(단일 JVM, 코어 4개): `PoolOrder`, `EndlessQueue`, `PoolInPool`, `PoolSize`(연결 10개는 세마포어로 흉내 냈어요)

---

## 10장. 타임아웃이 뜨면 작업도 멈췄을까? ^cc-10

### 먼저 답부터

**아니요. 기다리던 쪽이 그만뒀을 뿐이고, 맡긴 일은 대개 끝까지 가요.**

![[cc-10-1_실패라고_했는데_결제됨.svg]]

- 시간 초과의 답은 "실패"가 아니라 **"결과를 모름"** 이에요.
- 취소는 멈추라는 명령이 아니라 **부탁**이에요. 받는 코드가 들어줘야 멈춰요.
- 스레드에 붙여 둔 정보(로그인한 회원, 트랜잭션)는 다른 스레드로 **따라가지 않아요.**

### 어떤 일이 있었나요

> 결제사가 느려서 1초 만에 "결제에 실패했어요"라고 답하게 했어요. 손님은 다시 눌렀고, 다음 날 두 번 결제됐다는 문의가 들어왔어요. 서버 로그에는 첫 결제도 성공으로 남아 있어요.

이 장을 마치면 시간 초과 뒤에 무슨 일이 남아 있는지 말할 수 있고, 멈출 수 있는 일과 없는 일을 나눠 답을 정할 수 있어요. 스레드 풀([[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-09|09장]])을 알면 충분해요.

### 포기한 뒤에도 일은 이어져요

#### 실행 직전: 다섯 번 포기해요

1초 걸리는 결제를 맡기고 0.1초 만에 포기해요. 포기하는 코드는 모두 달라요. 1.5초 뒤 장부에는 누가 있을까요?

#### 실행 직후: 멈춘 것은 하나뿐이에요

![[cc-10-2_포기하는_방법과_장부.svg]]

`get`의 시간 한도는 **기다리는 시간**의 한도예요. 일하는 스레드는 누가 포기했는지 몰라요.

`Future`의 `cancel(true)`는 일하는 스레드에 **인터럽트**(interrupt) 신호를 보내요. `sleep`이나 락 기다림 같은 곳에서는 `InterruptedException`이 나와서 알 수 있어요. 그 예외를 잡고 아무것도 하지 않으면 신호가 사라져요.

**코드: 신호를 받으면 돌려놓고 끝내기**

```java src=StillRunning#pay
static String pay(String who) {
    try { Thread.sleep(1_000); }                    // 결제사가 느려요
    catch (InterruptedException e) {                // 멈춰 달라는 신호를 받으면
        Thread.currentThread().interrupt();
        return "그만둠";
    }
    paid.add(who);                                  // 장부에 적어요
    return "결제됨";
}
static String payIgnoring(String who) {
    try { Thread.sleep(1_000); }
    catch (InterruptedException e) { /* 신호를 삼켜요 */ }
    paid.add(who);
    return "결제됨";
}
```

`Thread.currentThread().interrupt()`는 예외가 나오면서 지워진 신호를 다시 켜 두는 줄이에요. 이 메서드를 부른 바깥 코드도 멈춰야 하는지 알 수 있게요.

**정확히 말하면** `CompletableFuture`의 `cancel(true)`는 이름만 같아요. 문서에 "`mayInterruptIfRunning`은 아무 효과가 없다. 인터럽트로 처리를 다루지 않는다"고 적혀 있어요. 결과 상자를 "취소됨"으로 바꿀 뿐이에요. `orTimeout`도 상자를 "시간 초과"로 바꿀 뿐이고요.

그리고 신호가 먹혀도 되돌릴 수 없는 일이 있어요. 결제사에 요청이 이미 도착했다면, 우리 스레드를 멈춰도 저쪽의 결제는 진행돼요. 그래서 바깥에 효과를 남기는 일은 취소가 아니라 **같은 번호로 다시 묻기**로 다뤄요([[CC-6부_API와_한_번의_업무_효과#^cc-20|20장]], [[CC-9부_서비스_간_복구와_검증_방법#^cc-33|33장]]).

> [!quote]- 코드와 실행 기록 원본: StillRunning.java
> ```java src=StillRunning#giveup
> var a = pool.submit(() -> pay("A"));
> try { a.get(100, TimeUnit.MILLISECONDS); }
> catch (TimeoutException e) { }              // 기다리기만 그만둬요
> 
> var b = pool.submit(() -> pay("B"));
> try { b.get(100, TimeUnit.MILLISECONDS); }
> catch (TimeoutException e) { b.cancel(true); }   // 멈춰 달라고 신호해요
> 
> var c = CompletableFuture.supplyAsync(() -> pay("C"), pool);
> try { c.get(100, TimeUnit.MILLISECONDS); }
> catch (TimeoutException e) { c.cancel(true); }   // 같은 이름, 다른 뜻
> 
> var d = CompletableFuture.supplyAsync(() -> pay("D"), pool)
>         .orTimeout(100, TimeUnit.MILLISECONDS);
> ```
> ```text out=java/StillRunning
> 포기한 직후의 장부: []
> 호출자가 본 것: A 시간 초과, B 취소=true, C 취소=true, D 시간 초과, E 취소=true
> 1.5초 뒤의 장부: [A, C, D, E]
> ```

### 이어 붙인 일은 붙인 때에 따라 다른 스레드가 해요

`CompletableFuture`는 결과가 나오면 할 일을 미리 붙여 두는 상자예요. 기다리지 않으니 같은 풀을 기다리다 막히는 일([[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-09|09장]])도 줄어요. 그런데 붙인 일을 **누가** 할까요?

![[cc-10-3_이어진_일은_누가.svg]]

이미 끝난 상자에 붙이면 붙인 스레드가 그 자리에서 해요. 웹 요청을 받는 스레드가 무거운 일을 떠안을 수 있어요. 실행기를 적지 않은 `Async`는 프로그램 전체가 나눠 쓰는 공용 풀(`ForkJoinPool.commonPool`)에서 돌아요. 스레드가 코어 수쯤이라, 여기서 DB나 외부 응답을 기다리면 상관없는 기능까지 느려져요. **기다리는 일은 이름 붙인 내 풀을 적어 주세요.**

> [!quote]- 코드와 실행 기록 원본: WhoRuns.java
> ```java src=WhoRuns#who
> var slow = CompletableFuture.supplyAsync(
>         () -> { sleep(200); return "주문"; }, orders);
> var late = slow.thenApply(x -> me());                 // 아직 안 끝난 일에 붙임
> var done = CompletableFuture.supplyAsync(() -> "주문", orders);
> done.join(); sleep(50);
> var now = done.thenApply(x -> me());                  // 이미 끝난 일에 붙임
> var common = done.thenApplyAsync(x -> me());          // 실행기를 안 적음
> var chosen = done.thenApplyAsync(x -> me(), notices); // 실행기를 적음
> ```
> ```text out=java/WhoRuns
> 끝나기 전에 thenApply        : 주문 풀
> 끝난 뒤에 thenApply          : main
> thenApplyAsync, 실행기 없이  : ForkJoinPool.commonPool
> thenApplyAsync, 알림 풀 지정 : 알림 풀
> ```

### 하나가 실패해도 나머지는 알아서 멈추지 않아요

회원, 자전거, 요금을 함께 조회하는데 자전거가 0.05초 만에 실패했어요.

![[cc-10-4_실패를_언제_아나.svg]]

`allOf`는 **모두 끝나야** 끝나요. 0.05초에 이미 틀렸는데 0.4초를 다 기다려요. 끝난 순서대로 꺼내면 첫 실패를 바로 알고 나머지에 취소를 보낼 수 있어요.

**코드: 끝난 순서대로 꺼내고, 실패하면 나머지를 취소하기**

```java src=AllTogether#failfast
var jobs = new ExecutorCompletionService<String>(pool);
var all = List.of(jobs.submit(() -> call("회원", 100, false)),
                  jobs.submit(() -> call("자전거", 50, true)),
                  jobs.submit(() -> call("요금", 400, false)));
t = System.nanoTime();
try { for (int i = 0; i < 3; i++) jobs.take().get(); }  // 끝난 순서대로 꺼내요
catch (ExecutionException e) {
    report("끝난 순서대로", t, e.getCause());
    all.forEach(f -> f.cancel(true));                        // 나머지도 멈춰요
}
```

없어도 되는 값(광고, 추천)이라면 실패를 기본값으로 바꾸는 `exceptionally`를 그 일에만 붙여요. 결제 결과에 붙이면 안 돼요. "모름"이 "실패"나 "0원"으로 바뀌어 버리니까요.

**정확히 말하면** 붙여 둔 일에서 난 예외는 `CompletionException`에 싸여 나와요. 진짜 원인은 `getCause()`에 있어요.

> [!quote]- 코드와 실행 기록 원본: AllTogether.java
> ```java src=AllTogether#allof
> var user = async(() -> call("회원", 100, false), pool);
> var bike = async(() -> call("자전거", 50, true), pool);
> var fee = async(() -> call("요금", 400, false), pool);
> long t = System.nanoTime();
> try { CompletableFuture.allOf(user, bike, fee).join(); }
> catch (CompletionException e) { report("allOf", t, e.getCause()); }
> ```
> ```text out=java/AllTogether
> allOf: 약 400ms 뒤에 '자전거 실패'를 앎, 그때까지 끝난 일 [요금, 회원]
> 끝난 순서대로: 약 50ms 뒤에 '자전거 실패'를 앎, 그때까지 끝난 일 []
> 0.5초 뒤에 끝까지 한 일: []
> ```

### 시간 한도는 호출마다가 아니라 요청 하나에 둬요

![[cc-10-5_시간_예산.svg]]

호출마다 1초를 주면 어느 것도 한도를 넘지 않는데 손님은 2.1초를 기다려요. 요청이 들어온 순간 끝나야 할 시각을 정하고, 부를 때마다 **남은 시간**만 줘요. 남은 시간이 모자라면 부르지도 않아요. 이것을 **시간 예산**이라고 할게요.

**코드: 남은 만큼만 기다리기**

```java src=TimeBudget#budget
record Budget(long endAt) {
    static Budget of(long ms) {
        return new Budget(System.nanoTime() + ms * 1_000_000);
    }
    long left() { return Math.max(0, (endAt - System.nanoTime()) / 1_000_000); }
}
static String withBudget(ExecutorService pool, List<Callable<String>> calls,
                         long total) throws Exception {
    var budget = Budget.of(total);
    for (int i = 0; i < calls.size(); i++) {
        if (budget.left() < 50) return (i + 1) + "번째는 부르지 않고 끝냄";
        var call = pool.submit(calls.get(i));
        try { call.get(budget.left(), TimeUnit.MILLISECONDS); }   // 남은 만큼만
        catch (TimeoutException e) {
            call.cancel(true);
            return (i + 1) + "번째에서 시간을 다 씀";
        }
    }
    return "모두 끝남";
}
```

예산은 안쪽으로 갈수록 짧아야 해요. DB 잠금 대기는 5초인데 손님이 1초에 떠난다면, 떠난 손님의 일이 4초 동안 연결을 쥐고 있어요. 다시 시도할 횟수도 이 예산 안에서 나눠요([[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-28|28장]]).

> [!quote]- 실행 기록 원본: TimeBudget.java
> ```text out=java/TimeBudget
> 부를 때마다 1초 한도: 모두 끝남, 모두 2.1초
> 모두 합쳐 1초 예산  : 2번째에서 시간을 다 씀, 모두 1.0초
> ```

### 스레드에 붙인 이름표는 남고, 따라가지 않아요

**ThreadLocal**은 스레드마다 따로 갖는 변수예요. 지금 로그인한 회원처럼 모든 메서드에 넘기기 번거로운 값을 담아요. 풀에서는 스레드를 돌려 쓰니 문제가 둘 생겨요.

![[cc-10-6_떼지_않은_이름표.svg]]

| 문제 | 실행 결과 | 고치는 법 |
|---|---|---|
| 떼지 않으면 다음 요청에 남아요 | 로그인 안 한 요청이 "회원 A" | `finally`에서 `remove()` |
| 다른 스레드로 안 따라가요 | B가 맡긴 일의 회원이 `null` | 맡기는 쪽에서 읽어 직접 넘기기 |

**코드: 맡기는 쪽에서 읽고, 일하는 쪽에 달고, 끝나면 떼기**

```java src=WhoAmI#carry
static <T> Callable<T> carrying(Callable<T> task) {
    String user = USER.get();  // 맡기는 쪽 스레드에서 읽어 두고
    return () -> {
        USER.set(user);                            // 일하는 스레드에 달아 줘요
        try { return task.call(); } finally { USER.remove(); }
    };
}
```

이름표를 옮기는 것보다 **필요한 값을 인자로 넘기는 것**이 더 안전해요. Spring의 트랜잭션도 ThreadLocal에 매여 있어요. `@Transactional` 메서드 안에서 다른 스레드에 저장을 맡기면 그 저장은 같은 트랜잭션이 아니에요([[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-18|18장]]).

> [!quote]- 코드와 실행 기록 원본: WhoAmI.java
> ```java src=WhoAmI#leak
> static String handleLeaky(String user) {
>     if (user != null) USER.set(user);  // 로그인한 요청이면 이름표를 달아요
>     return "지금 회원: " + USER.get();             // 떼지 않아요
> }
> static String handleClean(String user) {
>     try {
>         if (user != null) USER.set(user);
>         return "지금 회원: " + USER.get();
>     } finally {
>         USER.remove();                             // 끝나면 꼭 떼요
>     }
> }
> ```
> ```text out=java/WhoAmI
> A 다음에 온 로그인 안 한 요청, 떼지 않음: 지금 회원: A
> A 다음에 온 로그인 안 한 요청, 끝나면 뗌: 지금 회원: null
> B가 다른 스레드에 일을 맡김: 회원 null
> B가 이름표를 옮겨 달고 맡김: 회원 B
> ```

### 무엇을 고를까요

| 보호 카드 | 시간 한도와 취소 |
|---|---|
| 무엇을 지키나 | 기다리는 스레드와 손님의 시간 |
| 어디까지 지키나 | 이 프로그램의 기다림. 이미 보낸 외부 요청은 못 지켜요 |
| 언제 결정되나 | 한도가 지난 순간 **기다림만** 끝나요 |
| 지면 어떻게 하나 | "확인 중"이라고 답하고, 같은 번호로 결과를 다시 물어요 |
| 남는 위험 | 늦게 성공한 일이 다음 상태를 덮어쓸 수 있어요. 번호로 막아요([[CC-2부_Java_메모리_모델과_동기화#^cc-05\|05장]], [[CC-7부_여러_인스턴스와_분산_환경#^cc-25\|25장]]) |

**상황별로 고르기**

| 하는 일 | 시간 초과 뒤 |
|---|---|
| 조회처럼 여러 번 해도 같은 일 | 취소하고 다시 시도 |
| 우리 DB에만 쓰는 일 | 트랜잭션에도 시간 한도를 두고, 결과를 다시 조회([[CC-6부_API와_한_번의_업무_효과#^cc-21\|21장]]) |
| 결제, 장치 잠금 해제 | 실패로 단정하지 않기. 상태를 "확인 중"으로 두고 대조([[CC-9부_서비스_간_복구와_검증_방법#^cc-33\|33장]]) |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 손님이 시간 초과를 보고 다시 눌러도 결제가 한 번만 되게, 같은 요청 번호면 앞의 결제를 함께 기다리도록 고쳐 보세요. [[CC_연습문제#^ex-10|연습문제 10]] · [[CC_연습문제_해설#^sol-10|해설 10]]

**면접 질문**: "`future.get(1, SECONDS)`에서 `TimeoutException`이 났어요. 작업은 어떻게 됐나요?" [[CC_면접_질문#^iv-10|면접 질문 10]]
- 꼬리 질문: `cancel(true)`를 부르면 확실히 멈추나요?
- 꼬리 질문: 결제 API가 시간 초과됐을 때 손님에게 무엇이라고 답하나요?

**핵심 세 문장**
1. 시간 초과는 기다림의 끝이지 일의 끝이 아니에요. 결과는 "모름"이에요.
2. 취소는 신호를 듣는 코드에만 먹히고, 이미 보낸 외부 요청은 되돌리지 못해요.
3. 스레드에 매인 정보는 끝나면 떼고, 다른 스레드에는 값으로 넘겨요.

**다음 장으로 넘어갈 기준**: 시간 초과가 난 요청에서 "아직 일하고 있을 수 있는 것"을 모두 짚을 수 있으면 돼요. 스레드를 아끼느라 이렇게 복잡했는데, 스레드를 마음껏 쓰면 다 풀릴까요?

### 출처

- 시작한 작업을 멈추려는 "시도"로서의 취소: [Java 21 Future.cancel](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/Future.html)
- 붙인 일을 실행하는 스레드, 공용 풀, `cancel`의 인자가 효과 없음, `allOf`: [Java 21 CompletableFuture](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CompletableFuture.html)
- 직접 실행(단일 JVM): `StillRunning`, `WhoRuns`, `AllTogether`, `TimeBudget`, `WhoAmI`. 결제사는 `sleep`으로 흉내 냈어요

---

## 11장. 가상 스레드나 코루틴을 쓰면 경쟁이 없어질까? ^cc-11

### 먼저 답부터

**아니요. 기다리는 비용이 싸졌을 뿐, 함께 쓰는 값의 틈도 DB 연결의 수도 그대로예요.**

![[cc-11-1_문은_그대로_열_개.svg]]

- 가상 스레드와 코루틴은 **기다리는 일**을 많이 할 때 이득이에요. 계산은 빨라지지 않아요.
- 스레드 수라는 한도가 사라지니, DB와 외부 호출의 한도를 **따로** 둬야 해요.
- 코루틴이 하나의 스레드에서 돌아도, **멈추는 곳마다** 다른 코루틴이 끼어들 수 있어요.

### 어떤 일이 있었나요

> 스레드 풀 크기를 고민하기 싫어서 요청마다 가상 스레드를 쓰게 바꿨어요. 평소에는 좋아졌는데, 행사가 시작되자 "DB 연결을 얻지 못했어요" 오류가 쏟아졌어요. 재고가 어긋나는 일도 여전히 있어요.

이 장을 마치면 실행 단위를 바꿔서 풀리는 문제와 안 풀리는 문제를 나눌 수 있어요. 풀의 한도([[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-09|09장]])와 취소([[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-10|10장]])를 알면 충분해요.

### 기다리는 동안 진짜 스레드를 돌려줘요

지금까지의 스레드는 운영체제의 스레드와 하나씩 짝이었어요. 이것을 **플랫폼 스레드**라고 해요. 비싸서 수천 개를 두기 어려워요. **가상 스레드**(virtual thread, Java 21부터)는 JVM이 관리하는 가벼운 스레드예요. 실행할 때만 진짜 스레드에 올라타요. 태워 주는 스레드를 **운반 스레드**(carrier)라고 불러요.

![[cc-11-2_내려놓고_기다리기.svg]]

0.1초 기다리는 일 1만 개를 해 봤어요.

| 실행 방법 | 끝나기까지 |
|---|---:|
| 스레드 200개짜리 풀 | 5.1초 |
| 일마다 가상 스레드 하나 | 0.2초 |

Java 문서의 말대로 가상 스레드는 **더 빠른 스레드가 아니에요.** 한 건은 여전히 0.1초 걸려요. 많은 일이 함께 기다릴 수 있을 뿐이에요. 그래서 계산만 하는 일에는 코어 수만큼의 풀([[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-09|09장]])이 그대로 답이에요. 싸니까 풀에 담아 돌려 쓰지도 않아요. 일마다 새로 만들어요.

### 끼어듦은 하나도 줄지 않아요

#### 실행 직전: 1만 개가 1씩 더해요

가상 스레드 1만 개가 저마다 읽고, 0.001초 쉬고, 1을 더해 써요. 얼마가 될까요?

#### 실행 직후: 한 자리 수가 됐어요

![[cc-11-3_경쟁은_그대로.svg]]

더 많은 실행 단위가 함께 기다리니 **같은 옛 값을 본 쪽도 그만큼 늘었어요.** 락([[CC-2부_Java_메모리_모델과_동기화#^cc-06|06장]]), 원자적 연산([[CC-2부_Java_메모리_모델과_동기화#^cc-05|05장]]), DB의 조건부 갱신([[CC-4부_데이터베이스가_보장하는_범위#^cc-12|12장]])처럼 지키는 방법은 하나도 바뀌지 않아요.

> [!quote]- 코드와 실행 기록 원본: ManyVirtual.java, Counting.kt
> ```java src=ManyVirtual#race
> Callable<?> bad = () -> {
>     int seen = plain; Thread.sleep(1);
>     plain = seen + 1;
>     return null;
> };
> Callable<?> good = () -> {
>     LOCK.lock();
>     try { int seen = locked; locked = seen + 1; } finally { LOCK.unlock(); }
>     return null;
> };
> ```
> ```text out=java/ManyVirtual
> 100ms 기다리는 일 1만 개: 스레드 200개 풀 5.1초, 가상 스레드 0.2초
> 가상 스레드 1만 개가 1씩 더함: 그냥 2, 락 10,000
> 연결 10개, 300ms까지 대기, 가상 스레드 100개: {조회함=100}
> 연결 10개, 300ms까지 대기, 가상 스레드 1,000개: {연결을 못 얻음=849, 조회함=151}
> ```
> ```kotlin src=Counting#count
> var plain = 0
> hundredTimes(Dispatchers.Default) { plain++ }            // 여러 스레드에서 함께
> 
> var guarded = 0
> val mutex = Mutex()
> hundredTimes(Dispatchers.Default) { mutex.withLock { guarded++ } }
> 
> var confined = 0
> val oneAtATime = Dispatchers.Default.limitedParallelism(1)
> hundredTimes(oneAtATime) { confined++ }                  // 한 번에 하나만
> 
> val atomic = AtomicInteger()
> hundredTimes(Dispatchers.Default) { atomic.incrementAndGet() }
> ```
> ```text out=app/kotlin-Counting
> 그냥 더하기 75,021 / Mutex 100,000 / limitedParallelism(1) 100,000 / AtomicInteger 100,000
> 한 번에 하나여도 읽기와 쓰기 사이에서 멈추면: 100번 더해 2
> ```

### 사라진 한도를 직접 만들어요

스레드 풀 200개는 사실 두 가지 일을 했어요. 스레드를 아끼는 일, 그리고 **DB에 200건 넘게 몰려가지 않게 하는 일**이에요. 가상 스레드로 바꾸면 뒤의 일을 해 줄 것이 없어져요.

연결 10개를 두고 0.3초까지만 기다리게 했더니, 100개일 때는 모두 조회했고 1,000개일 때는 열에 여덟이 연결을 얻지 못했어요.

**코드: 한도가 있는 곳 앞에 세마포어 두기**

```java src=ManyVirtual#pool
var connections = new Semaphore(10);             // DB 연결 10개
Callable<String> query = () -> {
    if (!connections.tryAcquire(300, TimeUnit.MILLISECONDS))
        return "연결을 못 얻음";
    try { Thread.sleep(20); return "조회함"; } finally { connections.release(); }
};
```

DB는 연결 풀이 이미 한도 역할을 해요. 그래서 더 필요한 것은 **풀 앞에서 빨리 거절하는 문**이에요. 외부 호출에는 연결 풀 같은 것이 없는 때가 많으니, 상대가 받아 주는 수만큼 세마포어를 따로 둬요. DB와 외부 호출의 한도는 숫자가 달라서 하나로 합치지 않아요.

### synchronized 안에서 기다리면 운반 스레드를 붙잡아요

![[cc-11-4_붙잡힌_운반_스레드.svg]]

40개가 **서로 다른 락**을 써서 경쟁은 전혀 없었어요. 그런데도 Java 21에서는 `synchronized` 안에서 쉬는 가상 스레드가 운반 스레드에서 내려오지 못해요. 운반 스레드가 코어 수인 4개뿐이라 4개씩 열 번에 나눠 했어요. 이것을 **고정**(pinning)이라고 해요.

| | Java 21~23 | Java 24부터 |
|---|---|---|
| `synchronized` 안에서 기다림 | 고정돼요 | 내려와요(JEP 491) |
| 네이티브 코드 안에서 기다림 | 고정돼요 | 여전히 고정될 수 있어요 |

Java 21을 쓴다면 **안에서 오래 기다리는** `synchronized`만 `ReentrantLock`으로 바꿔요. 짧게 값만 바꾸는 `synchronized`는 그대로 둬도 괜찮아요. 고정은 느려지는 문제이지, 틀린 값이 나오는 문제가 아니에요.

> [!quote]- 코드와 실행 기록 원본: Pinned.java (Java 21과 25)
> ```java src=Pinned#pinned
> Callable<?> insideSync = () -> {
>     synchronized (new Object()) { Thread.sleep(100); }
>     return null;
> };
> Callable<?> insideLock = () -> {
>     var lock = new ReentrantLock();
>     lock.lock();
>     try { Thread.sleep(100); } finally { lock.unlock(); }
>     return null;
> };
> ```
> ```text out=java/Pinned-21
> Java 21, 코어 4개, 100ms씩 쉬는 가상 스레드 40개: synchronized 안 1.0초, ReentrantLock 안 0.1초
> ```
> ```text out=java/Pinned-25
> Java 25, 코어 4개, 100ms씩 쉬는 가상 스레드 40개: synchronized 안 0.1초, ReentrantLock 안 0.1초
> ```

### 코루틴은 멈추는 곳에서 끼어들어요

**코루틴**(coroutine)은 Kotlin이 제공하는 "멈췄다가 이어서 할 수 있는 일"이에요. `suspend`가 붙은 함수에서 멈추고, 멈춘 동안 스레드를 다른 코루틴에 넘겨요. `limitedParallelism(1)`을 쓰면 한 번에 하나만 돌게 할 수 있어요. 그러면 안전할까요?

![[cc-11-5_멈추는_곳이_틈.svg]]

100번을 더했는데 2가 됐어요. "한 번에 하나"는 **멈추지 않는 동안**만 지켜져요. 읽기와 쓰기 사이에 `delay`나 DB 조회가 있으면 그 사이로 다른 코루틴이 들어와요.

읽기부터 쓰기까지 통째로 지키려면 `Mutex`를 써요. 멈춘 동안에도 풀리지 않아요.

| | `synchronized` | `Mutex` |
|---|---|---|
| 기다리는 동안 | 스레드를 붙잡아요 | 코루틴만 멈추고 스레드는 돌려줘요 |
| 안에서 `suspend` 함수 부르기 | 컴파일 오류가 나요 | 돼요 |
| 이미 쥔 것을 또 잠그기 | 돼요(재진입) | **영원히 기다려요** |
| 지키는 범위 | 한 프로그램 | 한 프로그램 |

컴파일러는 `synchronized` 안의 `delay`를 "The 'delay' suspension point is inside a critical section"이라며 막아 줘요. 하지만 `ReentrantLock`은 막아 주지 않아요. 멈췄다가 다른 스레드에서 이어지면 락의 주인이 달라져 풀 수 없으니, 코루틴에서는 `Mutex`를 써요.

### 취소는 여기서도 부탁이에요

![[cc-11-6_취소는_부탁.svg]]

코루틴은 `delay` 같은 멈추는 함수나 `ensureActive()`에서 취소를 확인해요. 확인할 곳이 없으면 끝까지 돌아요. 취소는 `CancellationException`으로 전해지는데, `catch (e: Exception)`이 이것까지 잡아 삼키는 실수가 흔해요. 잡았다면 **다시 던져요.**

취소된 뒤의 정리에도 함정이 있어요. `finally` 안에서 멈추는 함수를 부르면 그 자리에서 다시 취소돼요. 장치 잠금을 되돌리는 일처럼 꼭 끝내야 하면 `withContext(NonCancellable)`로 감싸요. 1.12부터는 `nonCancellable { }`이 그 자리를 대신해요. 이 책의 1.10.2에는 아직 없어요.

> [!quote]- 코드와 실행 기록 원본: Stopping.kt
> ```kotlin src=Stopping#stop
> stopAfter100ms("계산만 하는 반복문      ") { repeat(10) { spin(100) } }
> stopAfter100ms("ensureActive()를 넣음   ") {
>     repeat(10) { ensureActive(); spin(100) }
> }
> stopAfter100ms("delay()로 쉬는 반복문   ") { repeat(10) { delay(100) } }
> stopAfter100ms("예외를 모두 삼킴        ") {
>     repeat(10) {
>         try { delay(100) }
>         catch (e: Exception) { spin(100) }          // 취소 신호까지 잡아요
>     }
> }
> ```
> ```kotlin src=Stopping#cleanup
> val log = mutableListOf<String>()
> val rent = launch {
>     try { log += "잠금 열기"; delay(1_000) }
>     finally {
>         // 취소된 뒤라 여기서 바로 끝나요
>         runCatching { delay(10); log += "그냥 정리" }
>         withContext(NonCancellable) { delay(10); log += "NonCancellable로 정리" }
>     }
> }
> delay(50); rent.cancelAndJoin()
> ```
> ```text out=app/kotlin-Stopping
> 계산만 하는 반복문      : 취소한 뒤 약 0.9초 만에 끝남
> ensureActive()를 넣음   : 취소한 뒤 0.1초 안에 끝남
> delay()로 쉬는 반복문   : 취소한 뒤 0.1초 안에 끝남
> 예외를 모두 삼킴        : 취소한 뒤 약 1.0초 만에 끝남
> 취소된 뒤의 정리: [잠금 열기, NonCancellable로 정리]
> withTimeoutOrNull(100ms): null
> ```

### 함께 시작한 일은 함께 끝내요

![[cc-11-7_함께_끝나는_가족.svg]]

`allOf`에서는 나머지를 직접 취소해야 했어요([[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-10|10장]]). `coroutineScope`는 자식이 모두 끝나야 끝나고, 하나가 실패하면 나머지를 취소해요. 버려진 채 혼자 도는 일이 남지 않아요. 이것을 **구조화된 동시성**(structured concurrency)이라고 해요. 하나가 실패해도 나머지를 살리고 싶으면 `supervisorScope`를 써요.

**코드: 자식 하나가 실패하면 모두 멈추는 묶음**

```kotlin src=Family#family
suspend fun screen() = coroutineScope {
    val user = async { call("회원", 100) }
    val bike = async { call("자전거", 50, fail = true) }
    val fee = async { call("요금", 400) }
    "${user.await()} ${bike.await()} ${fee.await()}"
}
```

Java의 `StructuredTaskScope`도 같은 일을 해요. 다만 Java 21부터 27까지는 **미리보기** 기능이고, 2027년 3월에 나올 예정인 28에서 정식이 돼요. 이 책은 정식 기능만 쓰느라 Java 쪽 예제는 넣지 않았어요.

> [!quote]- 코드와 실행 기록 원본: Family.kt
> ```kotlin src=Family#alone
> val shown = supervisorScope {
>     val user = async { call("회원", 100) }
>     val ad = async { call("광고", 50, fail = true) }
>     user.await() + ", 광고는 " + runCatching { ad.await() }.getOrDefault("비워 둠")
> }
> ```
> ```text out=app/kotlin-Family
> coroutineScope: 자전거 실패
> 약 50ms 뒤에 앎, 0.5초 더 기다린 뒤 끝까지 한 일: []
> supervisorScope: 회원, 광고는 비워 둠
> ```

### 무엇을 고를까요

| 보호 카드 | 가상 스레드 + 자원마다 둔 한도 |
|---|---|
| 무엇을 지키나 | 스레드 부족으로 멈추는 것. 세마포어는 뒤쪽 자원을 지켜요 |
| 어디까지 지키나 | 이 프로그램 안. 서버가 늘면 한도의 합도 늘어요 |
| 언제 결정되나 | 허가를 얻은 순간 |
| 지면 어떻게 하나 | 정한 시간 안에 못 얻으면 바로 거절해요 |
| 남는 위험 | **함께 쓰는 값의 경쟁은 하나도 막지 않아요** |

**상황별로 고르기**

| 상황 | 고를 것 | 조심할 것 |
|---|---|---|
| 기다림이 대부분인 Java 서버 | 가상 스레드 | DB와 외부 호출의 한도, Java 21의 고정 |
| Kotlin으로 된 비동기 코드 | 코루틴 + `coroutineScope` | 멈추는 곳의 끼어듦, 삼킨 취소 |
| 계산이 무거움 | 코어 수만큼의 플랫폼 스레드 풀 | |
| 멈춘 동안에도 지켜야 하는 값 | `Mutex` 또는 DB | 안에서 오래 걸리는 외부 호출 하지 않기 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 이 장에서 2가 나온 코루틴 코드를 100이 나오게 고치고, `Mutex`를 쥔 채 같은 `Mutex`를 또 잠그면 어떻게 되는지 확인해 보세요. [[CC_연습문제#^ex-11|연습문제 11]] · [[CC_연습문제_해설#^sol-11|해설 11]]

**면접 질문**: "가상 스레드를 쓰면 스레드 풀과 락이 필요 없어지나요?" [[CC_면접_질문#^iv-11|면접 질문 11]]
- 꼬리 질문: 가상 스레드로 바꿨더니 DB 연결 오류가 늘었어요. 왜죠?
- 꼬리 질문: 코루틴이 스레드 하나에서만 돌면 경쟁이 없나요?

**핵심 세 문장**
1. 가상 스레드와 코루틴은 기다림을 싸게 만들 뿐, 값의 틈은 그대로 둬요.
2. 스레드 수가 해 주던 한도를 자원마다 따로 만들어야 해요.
3. 코루틴은 멈추는 곳마다 남이 끼어들 수 있고, 취소를 확인하는 곳에서만 멈춰요.

**다음 장으로 넘어갈 기준**: 실행 단위를 바꿔도 남는 문제를 말할 수 있으면 돼요. 지금까지 지킨 것은 모두 메모리 속 값이었어요. 서버가 꺼지면 사라지고, 서버가 두 대면 따로예요. 이제 모든 서버가 함께 보는 곳, 데이터베이스로 가요.

### 출처

- 더 빠른 스레드가 아니라는 설명, 고정되는 경우, 풀에 담지 않기, 세마포어로 한도 두기: [Java 21 Virtual Threads](https://docs.oracle.com/en/java/javase/21/core/virtual-threads.html)
- `synchronized`의 고정이 없어진 변경: [JEP 491](https://openjdk.org/jeps/491), 대상 버전 [JDK 24 제안 메일](https://mail.openjdk.org/pipermail/jdk-dev/2024-November/009632.html)
- 미리보기와 정식 일정: [JEP 525](https://openjdk.org/jeps/525), [InfoQ의 JDK 28 소식](https://www.infoq.com/news/2026/10/jep-543-jdk-28/)
- 코루틴의 취소와 다시 던지기: [Kotlin Cancellation](https://kotlinlang.org/docs/coroutines-cancellation.html) · 공유 상태: [Shared mutable state](https://kotlinlang.org/docs/shared-mutable-state-and-concurrency.html) · 재진입하지 않는 `Mutex`: [Mutex API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.sync/-mutex/) · `nonCancellable`: [kotlinx.coroutines 변경 기록](https://github.com/Kotlin/kotlinx.coroutines/blob/master/CHANGES.md)
- 직접 실행(단일 JVM, 코어 4개): `ManyVirtual`, `Pinned`(Java 21.0.13과 컨테이너의 Java 25), Kotlin 2.3.21과 kotlinx.coroutines 1.10.2의 `Counting`, `Family`, `Stopping`. DB 연결은 세마포어로 흉내 냈어요

---

이전: [[CC-2부_Java_메모리_모델과_동기화|2부]] · [[CC_학습_로드맵|학습 로드맵]] · 다음: [[CC-4부_데이터베이스가_보장하는_범위|4부]]
