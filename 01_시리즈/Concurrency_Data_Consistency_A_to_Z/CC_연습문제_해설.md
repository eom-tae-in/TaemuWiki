---
tags: [java, spring, database]
---
# 동시성 & 데이터 정합성 연습문제 해설 ^sol-top

[[CC_학습_로드맵|학습 로드맵]] · 문제: [[CC_연습문제|연습문제]]

> [!abstract] 채점하는 방법
> 정답이 맞았는지보다 **이유를 설명했는지**를 봐요. 문항마다 점수표가 있어요. 이유가 빠진 정답은 절반만 주세요.

## 1부. 눈으로 이해하는 경쟁과 정합성

### 00. 요청이 셋이면 잘못될 순서는 몇 가지일까요? ^sol-00

**정답**: 순서는 90가지, 두 명 이상 성공하는 순서는 72가지예요.

| 성공한 사람 | 순서의 수 |
|---|---:|
| 1명 | 18 |
| 2명 | 36 |
| 3명 | 36 |

**풀이**: 여섯 단계를 늘어놓는 방법은 720가지예요. 요청마다 읽기가 결정보다 앞이어야 하니 셋이 각각 반으로 줄어 720 ÷ 8 = 90이에요. 한 명만 성공하려면, 첫 성공자가 결정한 **뒤에** 나머지 둘이 읽어야 해요. 첫 사람을 고르는 방법 3가지에, 남은 두 사람의 네 단계를 섞는 방법 6가지를 곱해서 18이에요.

**틀리기 쉬운 답**: "72/90이니 사고 확률은 80%"가 아니에요. 순서를 센 것이지, 각 순서가 얼마나 자주 일어나는지는 몰라요. 실제로는 읽기와 결정이 바로 붙어 있어서 섞이는 일이 훨씬 드물어요.

| 채점 | 점수 |
|---|---:|
| 90과 72를 구했어요 | 4 |
| 한 명만 성공하는 조건을 말로 설명했어요 | 3 |
| 경우의 수와 확률이 다르다고 말했어요 | 3 |

### 01. 계산을 쓰기 뒤로 옮기면 사라지는 증가가 줄어들까요? ^sol-01

**정답**: **그대로일 수 있어요.** 이 책의 실행에서는 여전히 24만~30만 번이 사라졌어요.

| 코어 하나, 60만 번 중 사라진 수 | 계산이 사이에 | 계산이 뒤에 | 뒤에 + `volatile` |
|---|---:|---:|---:|
| 보통 실행 | 약 30만 | **약 25만~30만** | 0 |
| 최적화를 덜 하게(`-XX:TieredStopAtLevel=1`) | 약 30만 | 0 | 0 |

**풀이**: 코드만 보면 틈이 사라졌어요. 그런데 최적화를 덜 하게 하면 0이 되고, 값을 `volatile`로 바꿔도 0이 돼요. 컴파일러가 "방금 내가 쓴 값이니 다시 읽을 필요 없다"고 보고 메모리를 다시 읽지 않은 거예요. 그러면 계산하는 동안에도 옛 값을 들고 있는 셈이라 틈이 되살아나요. 이 권한을 준 규칙이 [[CC-2부_Java_메모리_모델과_동기화#^cc-04|04장]]의 주제예요.

`volatile`도 답은 아니에요. 코어 네 개에서는 수십에서 백여 번이 사라졌어요. 읽기와 쓰기가 여전히 두 동작이기 때문이에요([[CC-2부_Java_메모리_모델과_동기화#^cc-05|05장]]).

**틀리기 쉬운 답**: "틈이 줄었으니 거의 0이 된다." 소스 코드의 순서로만 생각한 답이에요. 실행되는 것은 컴파일러가 바꾼 코드예요.

| 채점 | 점수 |
|---|---:|
| 예상을 적고 실제로 실행해 비교했어요 | 4 |
| 틈이 있으면 여전히 사라질 수 있다고 말했어요 | 3 |
| 컴파일러가 값을 다시 읽지 않을 수 있다고 의심했어요 | 3 |

> [!quote]- 코드와 실행 기록 원본: Answers1.java
> ```java src=Answers1#moved
> static void before() {   // 계산이 읽기와 쓰기 사이
>     for (int i = 0; i < 300_000; i++) {
>         int seen = plain;
>         slowWork(seen);
>         plain = seen + 1;
>     }
> }
> static void after() {    // 계산이 쓰기 뒤
>     for (int i = 0; i < 300_000; i++) {
>         int seen = plain;
>         plain = seen + 1;
>         slowWork(seen);
>     }
> }
> static void afterVolatile() {   // 위와 같고, 값만 volatile
>     for (int i = 0; i < 300_000; i++) {
>         int seen = visible;
>         visible = seen + 1;
>         slowWork(seen);
>     }
> }
> ```
> ```text out=java/Answers1-1
> 요청 2명: 순서 6가지, 성공자 수별 {1=2, 2=4}, 두 명 이상 성공 4가지
> 요청 3명: 순서 90가지, 성공자 수별 {1=18, 2=36, 3=36}, 두 명 이상 성공 72가지
> 코어 1개, 사라진 수: 계산이 사이에 296,112 / 계산이 뒤에 247,684 / 뒤에 + volatile 0
> 코어 1개, 사라진 수: 계산이 사이에 294,681 / 계산이 뒤에 269,316 / 뒤에 + volatile 0
> 코어 1개, 사라진 수: 계산이 사이에 300,000 / 계산이 뒤에 299,066 / 뒤에 + volatile 0
> [R1: 승인은 9번인데 자전거는 7번]
> 반납 뒤의 옛 승인: []
> ```
> ```text out=java/Answers1-1-C1
> 요청 2명: 순서 6가지, 성공자 수별 {1=2, 2=4}, 두 명 이상 성공 4가지
> 요청 3명: 순서 90가지, 성공자 수별 {1=18, 2=36, 3=36}, 두 명 이상 성공 72가지
> 코어 1개, 사라진 수: 계산이 사이에 299,898 / 계산이 뒤에 0 / 뒤에 + volatile 0
> 코어 1개, 사라진 수: 계산이 사이에 297,139 / 계산이 뒤에 0 / 뒤에 + volatile 0
> 코어 1개, 사라진 수: 계산이 사이에 297,470 / 계산이 뒤에 0 / 뒤에 + volatile 0
> [R1: 승인은 9번인데 자전거는 7번]
> 반납 뒤의 옛 승인: []
> ```

### 02. 검사가 놓치는 오류를 잡아 보세요 ^sol-02

**정답**: "승인의 번호까지 자전거가 가지 못했으면 틀렸다"를 검사해요.

**코드: 승인 쪽에서 자전거를 바라보는 검사**

```java src=Answers1#orphan
record Bike(String id, boolean held, int version) {}
record Approval(String id, String bikeId, int heldVersion) {}
/** 승인이 있는데 자전거가 그 번호까지 가지 못했으면 어긴 거예요. */
static List<String> orphans(List<Bike> bikes, List<Approval> approvals) {
    var version = bikes.stream()
            .collect(Collectors.toMap(Bike::id, Bike::version));
    return approvals.stream()
            .filter(a -> version.getOrDefault(a.bikeId(), -1) < a.heldVersion())
            .map(a -> a.id() + ": 승인은 " + a.heldVersion() + "번인데 자전거는 "
                    + version.get(a.bikeId()) + "번")
            .toList();
}
```

**풀이**: 자전거의 번호는 커지기만 해요. 그래서 승인 번호 9가 있으려면 자전거의 번호가 적어도 9여야 해요. 반납이 끝난 자료는 자전거가 9, 승인이 8이라 통과해요.

**틀리기 쉬운 답**: "승인이 있으면 자전거가 사용 불가여야 한다"고 쓰면 반납한 모든 옛 승인이 오류로 신고돼요. 지금의 상태와 **과거의 기록**을 섞어서 생긴 실수예요.

| 채점 | 점수 |
|---|---:|
| 문제의 자료를 잡아요 | 4 |
| 반납이 끝난 자료를 통과시켜요 | 4 |
| 이 검사도 못 잡는 오류를 하나 들었어요(예: 옛 승인이 통째로 사라짐) | 2 |

### 03. 아무도 피해를 보지 않았는데 왜 틀렸나요? ^sol-03

**정답**: 혼자 거절된 기록이 틀렸어요. 겹쳐서 거절된 기록은 B 대여 → A 대여 → C 조회로 줄을 세울 수 있어요.

**풀이**: 거절도 **답**이에요. "이미 누가 빌렸다"는 뜻이니, 그 앞에 성공한 대여가 하나 있어야 해요. 혼자 거절된 기록에는 그런 일이 없어서 A를 어디에 놓아도 말이 안 돼요. "한 대가 비어 있으면 요청은 성공한다"는 규칙을 어겼어요.

**틀리기 쉬운 답**: "바뀐 자료가 없으니 안전하다." 자료만 보고 답을 안 본 거예요. 모두 거절하는 서버를 합격시키는 것과 같은 실수예요.

| 채점 | 점수 |
|---|---:|
| 틀린 기록과 맞는 기록을 구분했어요 | 4 |
| 거절도 앞의 일을 필요로 하는 답이라고 설명했어요 | 4 |
| 맞는 기록의 순서를 적었어요 | 2 |

> [!quote]- 실행 기록 원본: Judge.java
> ```text out=java/Judge
> 한 명 성공, 한 명 거절
>    실제 시간을 지키는 순서: A대여 → B대여
>    시간을 따지지 않는 순서: A대여 → B대여
> 두 명 모두 성공
>    실제 시간을 지키는 순서: 없음
>    시간을 따지지 않는 순서: 없음
> 대여가 끝난 뒤에 '가능'을 봄
>    실제 시간을 지키는 순서: 없음
>    시간을 따지지 않는 순서: B조회 → A대여
> 대여와 겹친 조회가 '가능'을 봄
>    실제 시간을 지키는 순서: B조회 → A대여
>    시간을 따지지 않는 순서: B조회 → A대여
> 대여 중에 '불가'를 본 다음 '가능'을 봄
>    실제 시간을 지키는 순서: 없음
>    시간을 따지지 않는 순서: C조회 → A대여 → B조회
> 둘 다 '두 곳 열림'을 보고 하나씩 닫음
>    실제 시간을 지키는 순서: 없음
>    시간을 따지지 않는 순서: 없음
> [연습문제]
> 자전거가 내내 비어 있는데 A가 거절됨
>    실제 시간을 지키는 순서: 없음
>    시간을 따지지 않는 순서: 없음
> A가 거절되고 겹친 B가 성공, 그 뒤 '불가'를 봄
>    실제 시간을 지키는 순서: B대여 → A대여 → C조회
>    시간을 따지지 않는 순서: B대여 → A대여 → C조회
> ```

## 2부. Java 메모리 모델과 동기화

### 04. 출력 한 줄을 넣었더니 멈췄어요. 고친 걸까요? ^sol-04

**정답**: 멈추지만 고친 것이 아니에요. 약속이 아니라 **우연히** 다시 읽게 된 거예요.

**풀이**: 이 책의 실행에서도 출력을 넣으면 멈췄어요. `System.out`의 출력은 안에서 락을 걸고 풀어서, 컴파일러가 반복문 밖으로 읽기를 옮기지 못하게 된 것으로 보여요. 하지만 `stop`을 쓰는 쪽과 읽는 쪽은 **같은 락을 쓰지 않으니** 명세가 말하는 연결은 없어요. JVM의 버전이나 옵션이 바뀌면 다시 멈추지 않을 수 있어요.

`Thread.sleep`도 마찬가지예요. 명세는 `sleep`에 스레드를 이어 주는 효과가 없다고 적고, 바로 이 모양의 반복문을 틀린 예로 들어요. 고치는 방법은 `volatile`이에요.

**틀리기 쉬운 답**: "실행해 보니 되니까 됐다." 메모리 모델의 문제는 실행으로 통과를 증명할 수 없어요. **연결을 만드는 문법이 있는지**를 봐요.

| 채점 | 점수 |
|---|---:|
| 실행 결과를 확인했어요 | 2 |
| happens-before 연결이 없다고 짚었어요 | 5 |
| `sleep`도 답이 아니라고 설명했어요 | 3 |

### 05. 최댓값을 기록하는 코드가 왜 작은 값을 남기나요? ^sol-05

**정답**

| 순서 | 5를 기록하는 쪽 | 9를 기록하는 쪽 | `max` |
|---|---|---|---:|
| 1 | 5 > 0, 바꿔야지 | | 0 |
| 2 | | 9 > 0, 바꿔야지 | 0 |
| 3 | | 9를 써요 | 9 |
| 4 | **5를 써요** | | **5** |

**코드: 지면 새 최댓값과 다시 비교하기**

```java src=Answers2#max
static void wrongMax(AtomicInteger max, int value) {
    if (value > max.get()) max.set(value);  // 그 사이 더 큰 값이 들어올 수 있어요
}
static void rightMax(AtomicInteger max, int value) {
    int seen = max.get();
    while (value > seen) {
        int now = max.compareAndExchange(seen, value);
        if (now == seen) return;                    // 바꿨어요
        seen = now;                                 // 새 최댓값과 다시 비교해요
    }
}
```

**풀이**: 비교할 때의 0과 쓸 때의 9가 다른 값인데, 쓰는 쪽은 몰라요. CAS는 "아직 0이면"이라는 조건을 붙여서, 5가 졌을 때 9를 알게 되고 그만둬요. `max.accumulateAndGet(value, Math::max)`도 같은 일을 해요.

`synchronized`도 맞아요. 차이는 기다리는 방식이에요. 락은 앞사람을 기다리고, CAS는 기다리지 않고 다시 계산해요.

**틀리기 쉬운 답**: "`AtomicInteger`니까 안전하다." `get`과 `set`이 각각 원자적일 뿐이에요. 실행해 보니 2만 번 중 한 번이나 몇 번만 틀렸어요. 드물어서 더 늦게 발견돼요.

| 채점 | 점수 |
|---|---:|
| 틀리는 순서를 적었어요 | 4 |
| 졌을 때 새 값과 **다시 비교**하게 고쳤어요(무조건 다시 쓰기는 0점) | 4 |
| 락과의 차이를 말했어요 | 2 |

### 06. 자전거 번호만 있을 때 자전거마다 락을 걸려면? ^sol-06

**정답**: 내용이 같은 문자열도 서로 다른 객체일 수 있어서 `synchronized (bikeId)`는 막아 주지 못해요. 요청마다 새로 만들어진 문자열이니까요.

| 방법 | 되나요? | 문제 |
|---|---|---|
| `intern()` | 같은 번호면 같은 객체라 막아요 | 프로그램 전체가 나눠 쓰는 객체예요. 다른 라이브러리가 같은 문자열을 잠그면 서로 막아요 |
| 락 객체 보관 | 막아요. 남과 섞이지도 않아요 | 지우지 않으면 번호마다 계속 쌓여요. 아무 때나 지우면 두 사람이 다른 락을 쥐어요 |

**코드: 쓰는 사람을 세어 아무도 없을 때만 지우기**

```java src=Answers2#keyed
/** 번호마다 자물쇠 하나. 쓰는 사람이 없으면 지워서 메모리가 늘지 않아요. */
static class KeyedLock {
    private static class Entry { int users; }
    private final ConcurrentHashMap<String, Entry> locks =
            new ConcurrentHashMap<>();
    void run(String key, Runnable work) {
        Entry e = locks.compute(key, (k, old) -> {
            Entry x = old == null ? new Entry() : old;
            x.users++;
            return x;
        });
        try { synchronized (e) { work.run(); } }
        finally { locks.compute(key, (k, x) -> --x.users == 0 ? null : x); }
    }
    int size() { return locks.size(); }
}
```

**풀이**: 지워도 되는 때는 아무도 그 락을 쥐거나 기다리지 않을 때예요. `compute`는 번호 하나에 대해 한 스레드씩 실행하니([[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-08|08장]]) 세는 일과 지우는 일이 엇갈리지 않아요. 8개 스레드로 16만 번 더해도 맞았고, 끝난 뒤 남은 락은 0개였어요.

서버가 두 대면 어느 방법도 소용없어요. 메모리가 따로라서 자물쇠도 두 개예요([[CC-7부_여러_인스턴스와_분산_환경#^cc-24|24장]]).

**틀리기 쉬운 답**: 락을 쓰고 나서 바로 `map.remove(bikeId)`를 부르는 것. A가 지운 직후 C가 새 락을 만들면, 옛 락을 기다리던 B와 C가 함께 들어가요.

| 채점 | 점수 |
|---|---:|
| 문자열의 객체가 다를 수 있다고 설명했어요 | 3 |
| `intern()`과 락 보관의 문제를 하나씩 찾았어요 | 4 |
| 지우는 때의 위험이나 서버 두 대의 한계를 말했어요 | 3 |

### 07. 고리를 끊으려면 누구를 바꿔야 할까요? ^sol-07

**정답**: 어느 하나를 바꿔도 돼요. 중요한 것은 바꾼 뒤에 **모두가 지키는 순서 한 줄**이 생기는 거예요.

| 바꾼 요청 | 모두가 지키게 되는 순서 |
|---|---|
| 대여를 B → A로 | B → C → A |
| 반납을 C → B로 | C → A → B |
| 점검을 A → C로 | A → B → C |

이미 "이름 순서로 잠근다"는 약속이 있다면 그 약속을 어긴 점검을 고쳐요. 바꾸기 전의 고리는 이래요.

```mermaid
flowchart LR
    r["대여<br/>A를 쥠"] -->|B를 기다림| t["반납<br/>B를 쥠"]
    t -->|C를 기다림| c["점검<br/>C를 쥠"]
    c -->|A를 기다림| r
```

**풀이**: 락에 순서를 매기고 모두가 작은 것에서 큰 것으로만 가면, 화살표는 언제나 더 큰 락을 쥔 쪽을 향해요. 가장 큰 락을 쥔 요청은 기다릴 것이 없으니 끝나고, 차례로 풀려요. 고리가 되려면 어딘가에서 큰 것을 쥐고 작은 것을 기다려야 하는데 그런 요청이 없어요.

시험이 1만 번 통과해도 고쳐졌다고 말할 수 없어요. 교착은 순서가 맞아떨어져야 나와요. **순서 규칙이 모든 코드에서 지켜지는지**가 근거예요. 시험은 배리어로 "하나씩 쥔 순간"을 강제로 만들어서 확인해요([[CC-9부_서비스_간_복구와_검증_방법#^cc-34|34장]]).

**틀리기 쉬운 답**: "점검을 하루 한 번만 돌리면 된다." 고리가 드물어질 뿐 그대로 있어요. 요청 하나만 고치고 순서를 적어 두지 않는 것도 위험해요. 다음에 추가되는 코드가 반대로 걸면 고리가 다시 생겨요.

| 채점 | 점수 |
|---|---:|
| 고리를 그렸어요 | 3 |
| 하나를 바꾸고, 모두가 지키는 순서를 적었어요 | 5 |
| 시험 통과가 증명이 아니라고 말했어요 | 2 |

> [!quote]- 실행 기록 원본: Answers2.java
> ```text out=java/Answers2
> 04장. 반복문만: 안 멈춤, 출력을 넣으면: 멈춤
> 05장. 5와 9를 동시에 기록, 20,000번 중 최댓값이 5로 남음: 확인 후 쓰기 1번, CAS 0번
> 06장. 같은 번호의 문자열 두 개가 같은 객체인가: false, intern() 뒤에는: true
> 06장. 번호별 락으로 더하기: 160,000 (기대 160,000), 끝난 뒤 남은 락 0개
> ```

## 3부. 스레드가 늘어날 때 생기는 실제 문제

### 08. 마지막 헬멧을 두 명이 샀어요 ^sol-08

**정답**: 틈은 두 군데예요. 확인과 `put` 사이, 그리고 다시 읽은 `get`과 `put` 사이예요.

**코드: 정한 결과를 밖으로 꺼내기**

```java src=Answers3#stock
static boolean sell(ConcurrentHashMap<String, Integer> stock, String item) {
    boolean[] sold = {false};  // compute 안에서 정한 결과를 밖으로 꺼내요
    stock.computeIfPresent(item, (k, left) -> {
        if (left <= 0) return left;
        sold[0] = true;
        return left - 1;
    });
    return sold[0];
}
```

**풀이**: `computeIfPresent`는 키 하나에 대해 한 번에 하나씩 실행돼요. 재고가 0이면 값을 그대로 돌려줘서 아무것도 바꾸지 않아요. 돌려준 새 값만으로는 "내가 팔았는지"를 알 수 없어서, 안에서 정한 결과를 배열에 담아 꺼냈어요. 없는 상품이면 함수가 불리지 않아 `false`예요. 원래 코드는 `NullPointerException`이 나요.

실행해 보니 세 걸음 코드는 200번 중 가장 많을 때 10개보다 더 팔았고, 고친 코드는 늘 10개였어요.

**틀리기 쉬운 답**: `merge("헬멧", -1, Integer::sum)`. 더하기는 정확하지만 **0보다 작아지는 것을 막지 않아요.**

| 채점 | 점수 |
|---|---:|
| 틈을 두 군데 찾았어요 | 3 |
| 확인과 차감을 한 메서드로 합쳤어요 | 4 |
| 팔렸는지를 정확히 돌려줘요 | 3 |

### 09. 결제사 앞에 풀과 줄을 몇으로 둘까요? ^sol-09

**정답**

| 정할 것 | 계산 | 값 |
|---|---|---:|
| 스레드 | 상대의 한도 | 20 |
| 1초에 끝내는 수 | 20 ÷ 0.2초 | 100건 |
| 줄에서 기다려도 되는 시간 | 1초 − 결제 0.2초 | 0.8초 |
| 줄의 자리 | 0.8초 × 100건 | 80 |
| 150건이 한꺼번에 오면 | 150 − 20 − 80 | 50건 거절 |

실행 결과도 50건 거절, 받은 요청은 가장 늦은 것이 약 1.0초였어요. 여유가 하나도 없으니 실제로는 줄을 더 짧게 잡아요.

**서버가 두 대면** 결제사가 보는 동시 호출이 40건이 돼요. 서버마다 10건으로 나누거나, 모든 서버가 함께 보는 한도를 둬야 해요.

**코드: 계산을 그대로 옮긴 풀**

```java src=Answers3#pool
static ThreadPoolExecutor forPartner() {
    int together = 20;                 // 상대가 허락한 동시 호출 수
    int perSecond = together * 5;      // 한 번에 200ms → 스레드 하나가 1초에 5건
    // 1초 약속에서 호출 200ms를 뺀 800ms 동안 처리할 수
    int waiting = perSecond * 8 / 10;
    return new ThreadPoolExecutor(together, together, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(waiting),
            new ThreadPoolExecutor.AbortPolicy());
}
```

**틀리기 쉬운 답**: "손님이 150명이니 스레드도 150개." 결제사가 130건을 거절하거나 느려져서 모두 늦어져요.

| 채점 | 점수 |
|---|---:|
| 스레드를 상대의 한도에서 정했어요 | 3 |
| 줄을 기다려도 되는 시간에서 계산했어요 | 4 |
| 서버가 늘면 한도의 합이 늘어난다고 했어요 | 3 |

### 10. 다시 눌러도 결제는 한 번만 ^sol-10

**정답**: 요청 번호마다 진행 중인 결제를 하나만 두고, 같은 번호로 온 요청에는 그 결제를 돌려줘요.

**코드: 같은 번호면 같은 결과 상자**

```java src=Answers3#once
static final ConcurrentHashMap<String, CompletableFuture<String>> payments =
        new ConcurrentHashMap<>();
static CompletableFuture<String> payOnce(String requestId, ExecutorService pool) {
    // 같은 번호면 앞의 일을 함께 기다려요
    return payments.computeIfAbsent(requestId, id ->
            CompletableFuture.supplyAsync(() -> charge(id), pool));
}
```

**풀이**: 첫 시도는 0.1초 만에 시간 초과가 났고, 같은 번호로 다시 묻자 새로 결제하지 않고 "결제 1번째"를 받았어요. `computeIfAbsent`는 번호가 없을 때만 함수를 한 번 불러요. 안에서 오래 걸리는 결제를 직접 하지 않고 풀에 **맡기기만** 하니, 지도의 자물쇠도 짧게 쥐어요.

막지 못하는 경우예요.
- 서버가 두 대면 지도가 따로라서 두 번 결제돼요.
- 서버가 다시 켜지면 지도가 비어서 두 번 결제돼요.
- 실패한 결과도 그대로 남아서, 다시 시도해도 계속 실패를 돌려줘요.
- 번호를 지우지 않으면 지도가 계속 커져요.

그래서 진짜 서비스에서는 번호를 **DB**에 저장해요([[CC-6부_API와_한_번의_업무_효과#^cc-20|20장]]).

**틀리기 쉬운 답**: 버튼을 비활성화하기. 도움은 되지만 새로고침, 앱의 자동 재시도, 네트워크의 재전송은 막지 못해요.

| 채점 | 점수 |
|---|---:|
| 같은 번호가 같은 결과를 기다리게 했어요 | 5 |
| 새 요청마다 번호를 새로 만들지 않는다고 했어요 | 2 |
| 막지 못하는 경우를 두 가지 적었어요 | 3 |

### 11. 한 번에 하나씩 도는데 왜 2가 됐나요? ^sol-11

**정답**: `delay`에서 멈추는 동안 다른 코루틴이 들어와 같은 옛 값을 읽었어요. 읽기부터 쓰기까지를 `Mutex`로 묶어요.

**코드: 멈춰도 놓지 않는 잠금**

```kotlin src=Answers11#fixed
var stock = 0
val mutex = Mutex()
coroutineScope {
    repeat(100) {
        launch {
            mutex.withLock { val seen = stock; delay(1); stock = seen + 1 }
        }
    }
}
```

**풀이**: `synchronized`로 감싸면 컴파일되지 않아요. 멈췄다가 다른 스레드에서 이어질 수 있는데, 자물쇠는 스레드가 주인이기 때문이에요. 쥔 `Mutex`를 또 잠그면 자기 자신을 기다려요. 0.3초 한도를 두고 실행하니 끝내 들어가지 못했어요. 재진입이 되는 `synchronized`와 다른 점이에요.

`delay`가 진짜 외부 호출이라면 `Mutex`를 쥔 채 부르는 것도 좋지 않아요. 그동안 모두 기다리니까요. 외부 호출은 밖에서 먼저 하고, **읽고 쓰는 줄만** 안에 두세요.

**틀리기 쉬운 답**: `stock`에 `@Volatile` 붙이기. 최신 값을 읽는 것과 끼어들지 못하게 하는 것은 달라요.

| 채점 | 점수 |
|---|---:|
| 멈추는 곳이 틈이라고 설명했어요 | 4 |
| 읽기부터 쓰기까지 묶었어요 | 3 |
| 재진입이 안 된다는 것을 확인했어요 | 3 |

> [!quote]- 실행 기록 원본: Answers3.java, Answers11.kt
> ```text out=java/Answers3
> 08 헬멧 10개, 200번 중 가장 많이 판 수: 세 걸음 18개, computeIfPresent 10개
> 09 한꺼번에 150건: 스레드 20개, 줄 80자리, 거절 50건, 받은 요청이 끝나기까지 최대 약 1.0초
> 10 첫 시도 시간 초과, 같은 번호로 다시 물음 결제 1번째, 모두 1번 결제
> ```
> ```text out=app/kotlin-Answers11
> 읽기부터 쓰기까지 Mutex로 묶으면: 100
> 쥔 Mutex를 또 잠그면: 0.3초가 지나도 못 들어감
> 코루틴 200개, 허가 5개: 동시에 부른 최대 수 5
> ```

### 12. 늦게 도착한 반납이 남의 자전거를 풀어요 ^sol-12

**정답**: 원래 SQL은 "지금 누가 빌렸는지"를 보지 않아서 U2의 확보를 풀어 버려요. 반납할 **확보 번호**와 **빌린 사람**을 함께 확인해요.

**SQL: 8번 확보를, 그것을 빌린 U1만 반납하기**

```sql
UPDATE bike
SET bike_state = 'AVAILABLE', version_no = version_no + 1
WHERE tenant_id = 'A' AND bike_id = 'B17'
  AND bike_state = 'HELD' AND version_no = 8
  AND EXISTS (
    SELECT 1 FROM approval AS a
    WHERE a.tenant_id = bike.tenant_id AND a.bike_id = bike.bike_id
      AND a.held_version = 8 AND a.rider_id = 'U1');
```

| 차례 | 자전거 | 결과 |
|---|---|---|
| U1의 첫 반납 | `사용 불가·8` → `사용 가능·9` | 1행 |
| U2가 다시 빌림 | `사용 가능·9` → `사용 불가·10` | 1행 |
| U1의 늦은 반납 | `사용 불가·10` 그대로 | **0행** |

**풀이**: 번호가 U1의 확보와 U2의 확보를 갈라요. 사람까지 확인하는 이유는 권한 때문이에요. 번호만 알면 남의 자전거를 반납할 수 있으면 안 돼요. 0행이면 새 트랜잭션에서 살펴봐요. 8번 확보가 이미 끝났다면 U1이 원한 일은 이뤄진 것이니 "반납됐어요"라고 답하는 편이 자연스러워요. 남의 확보라면 거절해요.

**틀리기 쉬운 답**: `WHERE`에 `rider_id = 'U1'`만 넣기. U1이 같은 자전거를 또 빌렸다면 늦은 반납이 새 대여를 끝내요.

| 채점 | 점수 |
|---|---:|
| U2의 확보가 풀린다고 설명했어요 | 3 |
| 확보 번호를 조건에 넣었어요 | 4 |
| 0행을 이유에 따라 나눠 답했어요 | 3 |

> [!quote]- 실행 기록 원본: 12-답-반납
> ```text out=db/12-답-반납
> [MySQL 8.4]
>   A  UPDATE bike SET bike_state='AVAILABLE', version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='HELD' AND version_no=8 AND EXISTS (SELECT 1 FROM approval a WHERE a.tenant_id=bike.tenant_id AND a.bike_id=bike.bike_id AND a.held_version=8 AND a.rider_id='U1')  →  1행
>   B  BEGIN
>   B  UPDATE bike SET bike_state='HELD', version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE' AND version_no=9  →  1행
>   B  INSERT INTO approval VALUES ('A','R2','U2','APPROVE','k2','B17',10)  →  1행
>   B  COMMIT
>   A  UPDATE bike SET bike_state='AVAILABLE', version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='HELD' AND version_no=8 AND EXISTS (SELECT 1 FROM approval a WHERE a.tenant_id=bike.tenant_id AND a.bike_id=bike.bike_id AND a.held_version=8 AND a.rider_id='U1')  →  0행
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 10
>   끝 SELECT approval_id, held_version FROM approval ORDER BY approval_id  →  R1 8 / R2 10
> [PostgreSQL 17]
>   A  UPDATE bike SET bike_state='AVAILABLE', version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='HELD' AND version_no=8 AND EXISTS (SELECT 1 FROM approval a WHERE a.tenant_id=bike.tenant_id AND a.bike_id=bike.bike_id AND a.held_version=8 AND a.rider_id='U1')  →  1행
>   B  BEGIN
>   B  UPDATE bike SET bike_state='HELD', version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='AVAILABLE' AND version_no=9  →  1행
>   B  INSERT INTO approval VALUES ('A','R2','U2','APPROVE','k2','B17',10)  →  1행
>   B  COMMIT
>   A  UPDATE bike SET bike_state='AVAILABLE', version_no=version_no+1 WHERE tenant_id='A' AND bike_id='B17' AND bike_state='HELD' AND version_no=8 AND EXISTS (SELECT 1 FROM approval a WHERE a.tenant_id=bike.tenant_id AND a.bike_id=bike.bike_id AND a.held_version=8 AND a.rider_id='U1')  →  0행
>   끝 SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  HELD 10
>   끝 SELECT approval_id, held_version FROM approval ORDER BY approval_id  →  R1 8 / R2 10
> ```

### 13. 자전거 두 대의 번호가 서로 다른 때의 것이에요 ^sol-13

**정답**

| 격리 수준 | B17 | B18 | 두 값의 시점 |
|---|---:|---:|---|
| `READ COMMITTED` | 7 | **8** | 달라요 |
| `REPEATABLE READ` | 7 | 7 | 같아요 |

두 DB의 결과가 같았어요.

**풀이**: 격리 수준을 그대로 두려면 **SELECT 하나로** 두 행을 읽어요. 사진은 문장마다 찍히니 한 문장 안에서는 시점이 같아요.

```sql
SELECT bike_id, version_no FROM bike
WHERE tenant_id = 'A' AND bike_id IN ('B17', 'B18');
```

바꿀 거라면 충분하지 않아요. 같은 시점을 봤다는 것이 **지금도 그 값**이라는 뜻은 아니에요. 읽은 번호를 UPDATE의 조건에 넣거나, 처음부터 `FOR UPDATE`로 읽으세요.

**틀리기 쉬운 답**: "트랜잭션으로 묶었으니 둘 다 7". `READ COMMITTED`에서는 묶어도 문장마다 새로 봐요.

| 채점 | 점수 |
|---|---:|
| 격리 수준마다 값을 맞혔어요 | 4 |
| 한 문장으로 읽게 고쳤어요 | 3 |
| 쓸 때는 조건이나 잠금이 더 필요하다고 답했어요 | 3 |

> [!quote]- 실행 기록 원본: 13-답-두번나눠읽기
> ```text out=db/13-답-두번나눠읽기
> [MySQL 8.4 · READ COMMITTED]
>   A  BEGIN
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  UPDATE bike SET version_no=8 WHERE tenant_id='A'  →  2행
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B18'  →  8
>   A  COMMIT
> [MySQL 8.4 · REPEATABLE READ]
>   A  BEGIN
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  UPDATE bike SET version_no=8 WHERE tenant_id='A'  →  2행
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B18'  →  7
>   A  COMMIT
> [PostgreSQL 17 · READ COMMITTED]
>   A  BEGIN ISOLATION LEVEL READ COMMITTED
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  UPDATE bike SET version_no=8 WHERE tenant_id='A'  →  2행
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B18'  →  8
>   A  COMMIT
> [PostgreSQL 17 · REPEATABLE READ]
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17'  →  7
>   B  UPDATE bike SET version_no=8 WHERE tenant_id='A'  →  2행
>   A  SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B18'  →  7
>   A  COMMIT
> ```

### 14. "없으면 넣기"가 가끔 교착 오류를 내요 ^sol-14

**정답**: 행이 없으니 둘 다 **빈틈**을 잠가요. 빈틈 잠금은 함께 쥘 수 있어서 둘 다 통과하고, 서로의 INSERT를 막아 고리가 돼요. 조회를 빼고 **바로 넣은 뒤**, 중복 오류를 "이미 처리됨"으로 다뤄요.

| 차례 | 두 번째 요청이 하는 일 | 결과 |
|---|---|---|
| 바로 INSERT | 첫 요청이 끝나길 기다려요 | 중복 오류(1062 / 23505) |
| 롤백 | 실패한 트랜잭션을 끝내요 | |
| 새로 SELECT | 같은 회원, 명령, 키로 찾아요 | `R1`, B17 |

**풀이**: `READ COMMITTED`로 내리면 교착은 사라지지만, 없는 행을 물은 조회는 **아무것도 지키지 않아요.** 둘째를 막은 것은 유일 제약이에요. 그러면 조회는 없어도 되는 일이에요. PostgreSQL에서도 결과가 같았어요.

롤백하지 않고 다시 읽으면 안 되는 이유는 DB마다 달라요. PostgreSQL은 오류 뒤의 모든 문장을 거절하고, MySQL `REPEATABLE READ`에서는 앞서 찍은 옛 사진에 `R1`이 없을 수 있어요.

**틀리기 쉬운 답**: 교착이 나면 다시 시도하게만 하기. 결과는 맞지만 동시 요청마다 한쪽이 버려져요.

| 채점 | 점수 |
|---|---:|
| 빈틈 잠금을 둘이 함께 쥔다고 설명했어요 | 4 |
| 바로 INSERT로 고쳤어요 | 3 |
| 롤백하고 새 트랜잭션에서 읽었어요 | 3 |

> [!quote]- 실행 기록 원본: 14-답-바로넣기
> ```text out=db/14-답-바로넣기
> [MySQL 8.4 · READ COMMITTED]
>   A  BEGIN
>   B  BEGIN
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  1행
>   B  INSERT INTO approval VALUES ('A','R2','U1','APPROVE','k1','B18',8)  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 23000 (1062): Duplicate entry 'A-U1-APPROVE-k1' for key 'approval.uk_approval_command'
>   B  ROLLBACK
>   B  SELECT approval_id, bike_id FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1'  →  R1 B17
> [MySQL 8.4 · REPEATABLE READ]
>   A  BEGIN
>   B  BEGIN
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  1행
>   B  INSERT INTO approval VALUES ('A','R2','U1','APPROVE','k1','B18',8)  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 23000 (1062): Duplicate entry 'A-U1-APPROVE-k1' for key 'approval.uk_approval_command'
>   B  ROLLBACK
>   B  SELECT approval_id, bike_id FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1'  →  R1 B17
> [PostgreSQL 17 · READ COMMITTED]
>   A  BEGIN ISOLATION LEVEL READ COMMITTED
>   B  BEGIN ISOLATION LEVEL READ COMMITTED
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  1행
>   B  INSERT INTO approval VALUES ('A','R2','U1','APPROVE','k1','B18',8)  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 23505: duplicate key value violates unique constraint "uk_approval_command"
>   B  ROLLBACK
>   B  SELECT approval_id, bike_id FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1'  →  R1 B17
> [PostgreSQL 17 · REPEATABLE READ]
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   B  BEGIN ISOLATION LEVEL REPEATABLE READ
>   A  INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B17',8)  →  1행
>   B  INSERT INTO approval VALUES ('A','R2','U1','APPROVE','k1','B18',8)  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 23505: duplicate key value violates unique constraint "uk_approval_command"
>   B  ROLLBACK
>   B  SELECT approval_id, bike_id FROM approval WHERE tenant_id='A' AND rider_id='U1' AND operation_name='APPROVE' AND idem_key='k1'  →  R1 B17
> ```

### 15. 두 대까지만 빌릴 수 있어요 ^sol-15

**정답**: 두 화면이 모두 1을 세고, 둘 다 "2보다 작다"고 판단해 서로 다른 행을 넣어요. 부딪힐 행이 없는 쓰기 편향이에요. **자리**를 행으로 만들면 넣을 곳이 두 개뿐이에요.

**SQL: 자리 번호가 1과 2뿐인 표**

```sql src=limit.sql
-- 한 회원은 동시에 두 대까지만 빌려요
DROP TABLE IF EXISTS rental_slot;
CREATE TABLE rental_slot (
    rider_id VARCHAR(24) NOT NULL,
    slot_no INTEGER NOT NULL CHECK (slot_no IN (1, 2)),
    bike_id VARCHAR(24) NOT NULL,
    PRIMARY KEY (rider_id, slot_no)
);
INSERT INTO rental_slot VALUES ('U1', 1, 'B17');
```

| 화면 | 센 수 | 넣은 자리 | 결과 |
|---|---:|---:|---|
| 첫째 | 1 | 2 | 1행 |
| 둘째 | 1 | 2 | 중복 오류(1062 / 23505) |

**풀이**: 기본키가 같은 자리를 두 번 쓰지 못하게 하고, CHECK가 3번 자리를 막아요. 앱이 잘못 세더라도 세 대가 될 수 없어요. 반납하면 그 자리의 행을 지워요. 중복 오류를 받으면 새 트랜잭션에서 빈자리를 다시 찾고, 없으면 "두 대까지예요"라고 답해요.

상한이 100이면 빈자리를 찾는 일과 같은 자리를 두고 부딪히는 일이 늘어요. 그때는 회원마다 `빌린 수` 한 행을 두고 `UPDATE … SET cnt = cnt + 1 WHERE cnt < 100`으로 바꾸는 편이 단순해요.

**틀리기 쉬운 답**: 빌린 자전거의 `@Version`을 확인하기. 두 화면은 서로 다른 자전거를 골랐으니 버전이 부딪히지 않아요.

| 채점 | 점수 |
|---|---:|
| 둘 다 1을 세는 순서를 적었어요 | 3 |
| 유일 제약이 막는 모양으로 바꿨어요 | 4 |
| 상한이 커질 때의 대안을 골랐어요 | 3 |

> [!quote]- 실행 기록 원본: 15-답-자리번호
> ```text out=db/15-답-자리번호
> [MySQL 8.4 · READ COMMITTED]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT COUNT(*) FROM rental_slot WHERE rider_id='U1'  →  1
>   B  SELECT COUNT(*) FROM rental_slot WHERE rider_id='U1'  →  1
>   A  INSERT INTO rental_slot VALUES ('U1', 2, 'B18')  →  1행
>   B  INSERT INTO rental_slot VALUES ('U1', 2, 'B19')  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 23000 (1062): Duplicate entry 'U1-2' for key 'rental_slot.PRIMARY'
>   B  ROLLBACK
>   끝 SELECT slot_no, bike_id FROM rental_slot WHERE rider_id='U1' ORDER BY slot_no  →  1 B17 / 2 B18
> [MySQL 8.4 · REPEATABLE READ]
>   A  BEGIN
>   B  BEGIN
>   A  SELECT COUNT(*) FROM rental_slot WHERE rider_id='U1'  →  1
>   B  SELECT COUNT(*) FROM rental_slot WHERE rider_id='U1'  →  1
>   A  INSERT INTO rental_slot VALUES ('U1', 2, 'B18')  →  1행
>   B  INSERT INTO rental_slot VALUES ('U1', 2, 'B19')  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 23000 (1062): Duplicate entry 'U1-2' for key 'rental_slot.PRIMARY'
>   B  ROLLBACK
>   끝 SELECT slot_no, bike_id FROM rental_slot WHERE rider_id='U1' ORDER BY slot_no  →  1 B17 / 2 B18
> [PostgreSQL 17 · READ COMMITTED]
>   A  BEGIN ISOLATION LEVEL READ COMMITTED
>   B  BEGIN ISOLATION LEVEL READ COMMITTED
>   A  SELECT COUNT(*) FROM rental_slot WHERE rider_id='U1'  →  1
>   B  SELECT COUNT(*) FROM rental_slot WHERE rider_id='U1'  →  1
>   A  INSERT INTO rental_slot VALUES ('U1', 2, 'B18')  →  1행
>   B  INSERT INTO rental_slot VALUES ('U1', 2, 'B19')  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 23505: duplicate key value violates unique constraint "rental_slot_pkey"
>   B  ROLLBACK
>   끝 SELECT slot_no, bike_id FROM rental_slot WHERE rider_id='U1' ORDER BY slot_no  →  1 B17 / 2 B18
> [PostgreSQL 17 · REPEATABLE READ]
>   A  BEGIN ISOLATION LEVEL REPEATABLE READ
>   B  BEGIN ISOLATION LEVEL REPEATABLE READ
>   A  SELECT COUNT(*) FROM rental_slot WHERE rider_id='U1'  →  1
>   B  SELECT COUNT(*) FROM rental_slot WHERE rider_id='U1'  →  1
>   A  INSERT INTO rental_slot VALUES ('U1', 2, 'B18')  →  1행
>   B  INSERT INTO rental_slot VALUES ('U1', 2, 'B19')  →  기다림: A의 잠금
>   A  COMMIT
>   B  (기다림이 끝남)  →  오류 23505: duplicate key value violates unique constraint "rental_slot_pkey"
>   B  ROLLBACK
>   끝 SELECT slot_no, bike_id FROM rental_slot WHERE rider_id='U1' ORDER BY slot_no  →  1 B17 / 2 B18
> ```

### 16. 연결 20개, 요청 20개인데 멈췄어요 ^sol-16

**정답**: 요청 20개가 바깥 트랜잭션으로 연결을 하나씩 쥐면 풀이 비어요. 모두 감사 기록용 연결을 하나 더 기다리고, 아무도 놓지 않아요.

| 연결 수 | 가장 나쁜 순간 | 결과 |
|---:|---|---|
| 20 | 20개를 모두 쥐고 20건이 더 기다림 | 모두 시간 초과 |
| 21 | 하나가 남아 한 건씩 감사 기록을 끝냄 | 느리지만 끝나요 |

**풀이**: 멈추지 않으려면 적어도 21개예요. 하지만 연결을 늘리는 것보다 **둘을 동시에 쥐지 않게** 하는 편이 나아요. 감사 기록을 승인 트랜잭션이 열리기 **전에** 따로 저장하면 돼요.

```java
public Approved approve(Approve c) {   // @Transactional 없음
    audit.write("승인 시작", c);        // 연결을 빌렸다가 돌려줘요
    return approver.attempt(c, seen);  // 그다음 새로 빌려요
}
```

요청 하나가 한 번에 연결 하나만 쓰니 승인이 실패해도 기록은 남고, 20개로도 멈추지 않아요. 실습에서는 연결 2개와 요청 2건으로 줄여 확인했어요. 연결이 3개면 둘 다 끝났어요.

**틀리기 쉬운 답**: 연결을 기다리는 시간을 늘리기. 놓을 사람이 없으니 더 오래 멈출 뿐이에요.

| 채점 | 점수 |
|---|---:|
| 쥔 채로 하나를 더 기다린다고 설명했어요 | 4 |
| 21개를 계산했어요 | 2 |
| 두 연결을 동시에 쥐지 않게 고쳤어요 | 4 |

> [!quote]- 실행 기록 원본: NeedTwo
> ```text out=app/spring-NeedTwo
> 연결 2개, 동시 요청 2건
> [MySQL 8.4]
>   요청 하나: CannotCreateTransactionException (2.1초)
>   다른 하나: CannotCreateTransactionException (2.1초)
> [PostgreSQL 17]
>   요청 하나: CannotCreateTransactionException (2.0초)
>   다른 하나: CannotCreateTransactionException (2.0초)
> 연결 3개, 동시 요청 2건
> [MySQL 8.4]
>   요청 하나: 성공 (0.1초)
>   다른 하나: 성공 (0.1초)
> [PostgreSQL 17]
>   요청 하나: 성공 (0.1초)
>   다른 하나: 성공 (0.1초)
> ```

### 17. 락을 밖으로 옮겼는데도 사라져요 ^sol-17

**정답**: 부르는 쪽에 이미 트랜잭션이 열려 있을 때예요. `TransactionTemplate`은 있는 트랜잭션에 **함께 타기만** 해요. 진짜 커밋은 바깥에서, 자물쇠를 놓은 뒤에 일어나요.

| 부른 방법 | 200번 중 한 대가 사라진 적 |
|---|---:|
| 트랜잭션 없이 부름 | 0번 |
| 이미 열린 트랜잭션 안에서 부름 | 190번 넘게 |

**풀이**: 안쪽 트랜잭션의 전파를 `NEVER`로 두면 열린 트랜잭션이 있을 때 `IllegalTransactionStateException`으로 바로 실패해요. 조용히 틀리는 것보다 나아요. `REQUIRES_NEW`로 두면 커밋이 락 안으로 들어오지만 연결을 둘 쓰고, 바깥이 실패해도 안쪽은 남아요.

서버가 두 대가 되면 자물쇠 자체가 소용없어요. `UPDATE dock SET bikes = bikes - 1 WHERE id = 1 AND bikes > 0`으로 DB에 맡기고 바뀐 행 수를 확인해요.

**틀리기 쉬운 답**: 메서드 안에서 `flush()` 부르기. SQL은 일찍 나가지만 확정은 여전히 바깥이 끝날 때예요.

| 채점 | 점수 |
|---|---:|
| 바깥에 열린 트랜잭션을 찾았어요 | 4 |
| 잘못된 호출을 바로 실패하게 했어요 | 3 |
| 여러 서버에서는 DB의 조건으로 바꿨어요 | 3 |

> [!quote]- 실행 기록 원본: Answers5
> ```text out=app/spring-Answers5
> [MySQL 8.4]
>   락: 그대로 부르면 200번 중 한 대가 사라진 적 0번
>   락: 이미 열린 트랜잭션 안에서 부르면 200번 중 198번
>   락: NEVER로 막아 두면: IllegalTransactionStateException
>   화면 번호: 엔티티의 번호를 7로 바꿔 둠             결과 성공                       DB 사용 불가·9
>   화면 번호: 읽은 번호를 직접 견줌                 결과 OptimisticLockException  DB 사용 가능·8
> [PostgreSQL 17]
>   락: 그대로 부르면 200번 중 한 대가 사라진 적 0번
>   락: 이미 열린 트랜잭션 안에서 부르면 200번 중 196번
>   락: NEVER로 막아 두면: IllegalTransactionStateException
>   화면 번호: 엔티티의 번호를 7로 바꿔 둠             결과 성공                       DB 사용 불가·9
>   화면 번호: 읽은 번호를 직접 견줌                 결과 OptimisticLockException  DB 사용 가능·8
> ```

### 18. 10분 전 화면에서 온 번호 ^sol-18

**정답**: 막히지 않아요. 실험에서 그대로 커밋돼 `사용 불가·9`가 됐어요. JPA는 필드에 넣은 7이 아니라 **방금 읽은 8**로 비교해요.

**풀이**: 화면이 본 번호와의 비교는 우리가 직접 해요.

```java
var bike = em.find(Bike.class, id);
if (bike.version() != request.version())
    throw new Refused(Reason.BIKE_CHANGED);   // 화면을 새로 보여 줘요
bike.hold();
```

이 비교와 커밋 사이에 또 바뀌는 경우는 `@Version`이 막아요. 화면이 열려 있던 10분은 우리가, 마지막 짧은 순간은 JPA가 지키는 셈이에요.

화면을 열 때 잠그는 것은 안 돼요. 잠금은 트랜잭션이 끝나면 풀려서 10분 동안 트랜잭션과 연결을 쥐고 있어야 하고, 손님이 창을 닫아도 알 수 없어요.

**틀리기 쉬운 답**: "`@Version`이 있으니 화면의 번호도 저절로 확인된다."

| 채점 | 점수 |
|---|---:|
| 그대로 커밋된다고 답했어요 | 3 |
| 직접 비교하게 고쳤어요 | 4 |
| 오래 잠그면 안 되는 이유를 말했어요 | 3 |

> [!quote]- 실행 기록 원본: Answers5
> ```text out=app/spring-Answers5
> [MySQL 8.4]
>   락: 그대로 부르면 200번 중 한 대가 사라진 적 0번
>   락: 이미 열린 트랜잭션 안에서 부르면 200번 중 198번
>   락: NEVER로 막아 두면: IllegalTransactionStateException
>   화면 번호: 엔티티의 번호를 7로 바꿔 둠             결과 성공                       DB 사용 불가·9
>   화면 번호: 읽은 번호를 직접 견줌                 결과 OptimisticLockException  DB 사용 가능·8
> [PostgreSQL 17]
>   락: 그대로 부르면 200번 중 한 대가 사라진 적 0번
>   락: 이미 열린 트랜잭션 안에서 부르면 200번 중 196번
>   락: NEVER로 막아 두면: IllegalTransactionStateException
>   화면 번호: 엔티티의 번호를 7로 바꿔 둠             결과 성공                       DB 사용 불가·9
>   화면 번호: 읽은 번호를 직접 견줌                 결과 OptimisticLockException  DB 사용 가능·8
> ```

### 19. 중복이면 이전 승인을 돌려줘요 ^sol-19

**정답**

| 일어난 일 | 이 코드의 답 | 맞는 답 |
|---|---|---|
| 다른 회원이 먼저 승인돼 번호 제약에 걸림 | 그 회원의 승인을 **내 성공으로** | `BIKE_UNAVAILABLE` |
| 없는 자전거라 외래키에 걸림 | 엉뚱한 이전 승인이나 오류 | 멈추고 알리기. 코드나 데이터의 오류예요 |
| 같은 키로 다른 자전거를 요청 | 다른 자전거의 승인 | `KEY_REUSED` |

**풀이**: 같은 트랜잭션 안에서 잡으면 PostgreSQL은 다음 조회부터 `25P02`로 거절해요. MySQL은 조회가 되지만, 앞서 바꾼 자전거가 되돌려지지 않은 채 커밋될 수 있어요. 그래서 순서는 이래요.

1. 트랜잭션을 롤백하고 나와요.
2. 새 트랜잭션에서 **회원, 명령, 키**로 내 승인을 찾아요. 있고 자전거도 같으면 그것이 답이에요.
3. 없으면 자전거의 지금 상태를 읽어 거절 이유를 정해요.
4. 어느 쪽도 아니면 원래 예외를 그대로 던져요.

실습 앱의 `ApprovalService`가 이 순서예요. [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-19|19장]]에 있어요.

**틀리기 쉬운 답**: 오류 메시지에 `uk_approval_command`가 있는지만 보기. 도움은 되지만, 같은 키에 다른 자전거인지는 다시 읽어야 알 수 있어요.

| 채점 | 점수 |
|---|---:|
| 남의 승인을 돌려주는 경우를 찾았어요 | 3 |
| 중복이 아닌 위반을 구분했어요 | 3 |
| 롤백 뒤 새 트랜잭션에서 판정했어요 | 4 |

### 20. 다시 보낼 때마다 새 손님이 돼요 ^sol-20

**정답**: 첫 요청이 승인됐다면, 다시 보낸 요청은 새 명령이라 자기 자전거에 막혀 "이미 나간 자전거"를 봐요. 서버의 비교는 **앱을 업데이트한 손님**의 재전송을 거절해요.

**풀이**: 키는 되풀이 밖에서 만들고, 보내기 전에 저장해요.

```kotlin
suspend fun rentWithRetry(rental: Rental): Reply {
    repeat(3) {
        val reply = api.approve(rental.key, rental.bikeId)   // 저장해 둔 키
        if (reply !is Reply.TryLater) return reply
    }
    return Reply.TryLater
}
```

서버는 업무의 뜻만 남겨 비교해요. 필드 순서와 앱 버전이 달라진 두 요청이 "글자 그대로"는 다르고 "뜻만"은 같았어요.

```java src=Answers6#normalize
record Input(String bikeId) { }
static Input normalize(String body) {
    var json = new ObjectMapper().readTree(body);
    return new Input(json.path("bikeId").asString().strip());   // 뜻만 남겨요
}
```

요청 ID는 **보낼 때마다** 새로 생겨요. 되풀이를 하나로 묶는 것이 멱등 키의 일인데, 요청 ID는 오히려 하나하나를 구분하려고 만든 번호예요.

**틀리기 쉬운 답**: 서버가 "같은 회원, 같은 자전거, 1분 안"이면 같은 요청으로 보기. 반납하고 바로 다시 빌린 손님을 막고, 1분을 넘긴 재전송은 못 막아요.

| 채점 | 점수 |
|---|---:|
| 자기 요청에 지는 상황을 설명했어요 | 3 |
| 키를 되풀이 밖으로 옮기고 저장했어요 | 3 |
| 뜻만 비교하게 고쳤어요 | 2 |
| 요청 ID와의 차이를 말했어요 | 2 |

### 21. 밤사이 "확인 중"으로 남은 네 건 ^sol-21

**정답**

| 손님 | 결론 | 이유 |
|---|---|---|
| 민서 | 자동. 승인됐다고 알려요 | 커밋된 사실이 있어요 |
| 지우 | 자동. 기다리며 같은 키로 물어요 | 30초 한도 안이라 첫 요청이 아직 돌고 있을 수 있어요 |
| 하준 | 자동. 손님이 아직 원하면 같은 키로 한 번 더 보내고, 그 답이 결론이에요 | 한도를 훨씬 넘겨 첫 요청은 끝났어요. 되돌려진 거예요 |
| 서연 | 사람, 또는 정해 둔 취소 규칙 | 둘 다 정상 승인이에요. 어느 쪽을 탔는지는 DB에 없어요 |

**풀이**: 지우와 하준은 조회 결과가 같아도 **첫 요청이 끝났는지**가 달라요. 하준에게도 "없으니 실패"라고 바로 알리기보다 같은 키로 보내는 편이 안전해요. 혹시 뒤늦게 온 요청이 있어도 한 건으로 모이니까요. 20분이 지났으니 손님에게 먼저 물어보는 것도 잊지 마세요.

서연의 앱은 결과를 모르는 채 **새 대여를 시작하게** 뒀어요. 확인 중인 대여가 있으면 그 결과부터 보여 주고, 다른 자전거를 누르면 "먼저 요청한 B17을 확인하고 있어요"라고 알려야 해요.

**틀리기 쉬운 답**: 8분이 지난 것은 모두 취소하기. 서연이 실제로 타고 있는 자전거가 취소될 수 있어요.

| 채점 | 점수 |
|---|---:|
| 네 건을 이유와 함께 나눴어요 | 4 |
| 첫 요청이 끝났는지를 구분했어요 | 3 |
| 확인 중에 새 키를 막았어요 | 3 |

### 22. 한도를 줄였더니 아무도 못 끝내요 ^sol-22

**정답**: 시도 1이 일을 마쳤을 때 기록의 시도 번호는 이미 2였어요. "성공" 표시가 0행이라 승인까지 되돌려졌어요. 앱이 **그만 보낸 뒤에야** 마지막 시도가 방해받지 않고 끝나 승인 1건이 생겼어요.

**풀이**: 넘겨받기는 옳게 동작했어요. 한도가 정상 처리보다 짧은 것이 문제예요.

| 고치는 방법 | 아쉬운 점 |
|---|---|
| 한도를 가장 오래 걸리는 정상 처리보다 길게 | 진짜로 죽었을 때 그만큼 늦게 이어받아요 |
| 처리하는 동안 주기적으로 시작 시각을 늘려요 | 멈춘 작업과 느린 작업을 가려 주지만, 늘리는 일이 멈추는 경우도 따로 생각해야 해요 |
| 처리 자체에 시간 한도(DB 문장 한도 등)를 둬요 | 느린 날에는 승인이 실패해요. 그래도 한도 안에 끝난다는 것을 알 수 있어요 |

가장 단단한 것은 **처리 한도 < 넘겨받는 한도**로 둘을 함께 정하는 거예요.

**틀리기 쉬운 답**: 시도 번호 조건을 빼기. 이번에는 끝나겠지만, 늦게 깨어난 시도가 새 시도의 기록을 덮을 수 있어요.

| 채점 | 점수 |
|---|---:|
| 번호가 달라 되돌려졌다고 설명했어요 | 4 |
| 처리 시간과 한도를 비교했어요 | 3 |
| 방법마다 아쉬운 점을 적었어요 | 3 |

> [!quote]- 실행 기록 원본: Answers6
> ```text out=app/request-Answers6
>   글자 그대로 비교: 다름, 뜻만 비교: 같음
> [MySQL 8.4]
>   1.1초: 시도 1, 승인 0건
>   2.2초: 시도 2, 승인 0건
>   3.3초: 시도 3, 승인 0건
>   4.4초: 시도 4, 승인 0건
>   5.5초: 시도 5, 승인 0건
>   손님이 그만 보낸 뒤: 시도 5, 승인 1건
> [PostgreSQL 17]
>   1.1초: 시도 1, 승인 0건
>   2.2초: 시도 2, 승인 0건
>   3.3초: 시도 3, 승인 0건
>   4.4초: 시도 4, 승인 0건
>   5.5초: 시도 5, 승인 0건
>   손님이 그만 보낸 뒤: 시도 5, 승인 1건
> [층마다 다시 부르기]
>   앱 3번 × 문지기 2번 × 승인 서비스 4번: 문지기 3, 승인 서비스 6, 자물쇠 서비스 24번 불림. 손님이 본 것 503
> ```

### 23. 최악에는 몇 번, 몇 초일까요 ^sol-23

**정답**: 3 × 2 × 4 = **24번**, 24 × 2초 = **48초**예요. 실제로 불러 보니 문지기 3번, 승인 서비스 6번, 자물쇠 서비스 24번이었어요.

**풀이**: 5초에서 거꾸로 나눠요.

| 층 | 횟수 | 시간 |
|---|---:|---|
| 앱 | 2번 | 모두 합쳐 5초, 한 번에 2.2초 |
| 문지기 | 1번 | 앱이 준 남은 시간 |
| 승인 서비스 | 1번 | 남은 시간에서 0.2초를 뺀 만큼 |

최악의 호출은 2번이에요. 앱의 두 번째 시도가 첫 번째와 같은 키를 쓰는 것이 조건이에요.

10분 동안 멈췄다면 재시도로 풀 일이 아니에요. 차단기를 열어 바로 답하고, 승인 앞에서 "지금은 자물쇠를 열 수 없어요"라고 알려요. 지도와 반납 안내처럼 상관없는 기능은 계속 보여 줘요.

**틀리기 쉬운 답**: 3 + 2 + 4 = 9번. 위층이 다시 부를 때마다 아래층은 처음부터 다시 세요.

| 채점 | 점수 |
|---|---:|
| 24번과 48초를 계산했어요 | 3 |
| 전체 시간부터 나눴어요 | 3 |
| 다시 하는 층을 하나로 줄였어요 | 2 |
| 오래 멈췄을 때의 화면을 정했어요 | 2 |

> [!quote]- 실행 기록 원본: Answers6
> 자물쇠 서비스가 24번 불린 기록이 이 문제의 호출이에요.
> ```text out=app/request-Answers6
>   글자 그대로 비교: 다름, 뜻만 비교: 같음
> [MySQL 8.4]
>   1.1초: 시도 1, 승인 0건
>   2.2초: 시도 2, 승인 0건
>   3.3초: 시도 3, 승인 0건
>   4.4초: 시도 4, 승인 0건
>   5.5초: 시도 5, 승인 0건
>   손님이 그만 보낸 뒤: 시도 5, 승인 1건
> [PostgreSQL 17]
>   1.1초: 시도 1, 승인 0건
>   2.2초: 시도 2, 승인 0건
>   3.3초: 시도 3, 승인 0건
>   4.4초: 시도 4, 승인 0건
>   5.5초: 시도 5, 승인 0건
>   손님이 그만 보낸 뒤: 시도 5, 승인 1건
> [층마다 다시 부르기]
>   앱 3번 × 문지기 2번 × 승인 서비스 4번: 문지기 3, 승인 서비스 6, 자물쇠 서비스 24번 불림. 손님이 본 것 503
> ```

## 7부. 여러 인스턴스와 분산 환경

### 24. 쿠폰 10장이 20장 나갔어요 ^sol-24

**정답**: `AtomicInteger`는 멀쩡해요. **서버마다 하나씩, 둘이 있었어요.** 셈을 DB의 조건으로 옮겨요.

```sql
UPDATE coupon SET left_count = left_count - 1
WHERE coupon_id = 1 AND left_count > 0;
```

**풀이**: 바뀐 행이 1이면 한 장을 받은 것이고, 0이면 다 나간 거예요. 실행해 보니 메모리로는 20장, 이 조건으로는 10장이 나갔어요. 누가 받았는지 적는 행은 같은 트랜잭션에 넣어요.

네 대는 과반이 셋이라 **한 대**까지만 견뎌요. 세 대와 같아요. 더 견디려면 다섯 대가 필요해요.

"내 쿠폰"이 비었다면 그 조회가 복제본으로 갔는지부터 봐요. 방금 받은 것만 원본에서 읽거나, 복제본이 따라올 때까지 기다려요.

**틀리기 쉬운 답**: "서버마다 5장씩 나눠 세요." 한쪽이 먼저 떨어지면 남은 쿠폰이 있는데도 거절해요. 몰림이 아주 심할 때 일부러 고를 수는 있지만, 그때는 남은 몫을 옮기는 규칙이 필요해요.

| 채점 | 점수 |
|---|---:|
| 메모리가 서버마다 따로인 것을 말했어요 | 3 |
| 조건이 든 UPDATE 하나로 고치고 0행을 다뤘어요 | 3 |
| 네 대의 과반을 계산했어요 | 2 |
| 복제 지연을 의심했어요 | 2 |

### 25. 락 코드 리뷰 ^sol-25

**정답**: 잡기와 기한을 한 번에, 잡은 사람만 놓기, 내 값일 때만 지우기로 고쳐요.

```java
String me = UUID.randomUUID().toString();
if (!lock.take("lock:settle", me, 30_000)) return;
try {
    settle();
} finally {
    lock.free("lock:settle", me);     // 값이 me일 때만 지워요
}
```

**풀이**:

| 상황 | 고치기 전 | 고친 뒤 |
|---|---|---|
| 잡은 직후 서버가 죽음 | 기한 없는 락이 남아 정산이 영원히 멈춤 | 30초 뒤 저절로 풀림 |
| 못 잡은 요청 | `finally`가 남의 락을 지움 | 지우는 줄까지 가지 않음 |
| 정산이 40초 걸림 | 내 락은 끝났고, 다음 사람의 락을 지움 | 지우지는 않음. **둘이 함께 정산하는 것은 그대로** |

정산이 기한보다 길어져 둘이 함께 정산하는 일은 락으로 못 없애요. 그래서 정산 결과를 저장할 때 막아요. 구간마다 유일 키를 두거나([[CC-7부_여러_인스턴스와_분산_환경#^cc-27|27장]]) 번호를 견줘요([[CC-7부_여러_인스턴스와_분산_환경#^cc-26|26장]]).

**틀리기 쉬운 답**: "기한을 5분으로 늘리면 끝." 겹칠 일은 줄지만, 서버가 죽은 날 정산이 5분 멈추고 6분 걸리는 날에는 똑같이 겹쳐요.

| 채점 | 점수 |
|---|---:|
| 기한 없는 락을 찾았어요 | 3 |
| 못 잡은 요청이 지우는 것을 찾았어요 | 3 |
| 내 값인지 확인하며 지우게 고쳤어요 | 2 |
| 겹쳐도 맞게 하는 곳이 따로 필요하다고 적었어요 | 2 |

### 26. 번호를 모르는 파일 저장소 ^sol-26

**정답**: 파일은 `report-42.csv`처럼 **번호를 넣은 이름으로** 올리고, "지금 볼 파일"은 DB가 번호를 견줘 가리켜요.

```java src=Answers7#point
int rows = db.jdbc.sql("""
        UPDATE report SET file_name = ?, last_fence = ?
        WHERE report_id = 'R' AND last_fence < ?
        """).params(name, w[0], w[0]).update();
```

**풀이**: 확인한 뒤 올리기 전에 멈출 수 있어서, 올리기 직전의 확인만으로는 부족해요. 이름을 나누면 A와 B가 서로 덮을 수 없어요. A도 `report-41.csv`를 올리지만 가리키는 UPDATE가 0행이라 손님은 42번을 계속 봐요. **판정을 번호를 견줄 줄 아는 자리로 옮긴** 거예요.

순서는 파일이 먼저, 가리키기가 나중이에요. 거꾸로 하면 아직 없는 파일을 가리켜요.

옛 파일은 가리키는 번호보다 작고, 그 파일을 읽던 손님이 끝날 만큼 지난 뒤에 지워요. 번호가 더 **큰** 파일은 지금 막 올린 것일 수 있으니 지우지 않아요.

**틀리기 쉬운 답**: "이름에 날짜를 넣어요." 같은 날 두 작업자가 만들면 또 덮어써요.

| 채점 | 점수 |
|---|---:|
| 확인과 올리기 사이의 틈을 말했어요 | 3 |
| 이름에 번호를 넣고 DB가 견주게 했어요 | 4 |
| 올린 다음에 가리키는 순서를 지켰어요 | 1 |
| 지워도 되는 파일을 구별했어요 | 2 |

### 27. 요금 규칙이 바뀐 날 ^sol-27

**정답**: 0원, 600원, 900원이에요. 무료는 13:50:10에 끝나요.

| 판정 시각 | 초과 | 시작된 구간 | 요금 |
|---|---:|---:|---:|
| 13:50:10 | 0초 | 0 | 0원 |
| 14:20:10 | 1,800초 | 2 | 600원 |
| 14:20:11 | 1,801초 | 3 | 900원 |

**풀이**: 정각은 앞 구간에 들어가요. 1,800초를 900초로 나누면 딱 2라서 셋째 구간은 아직 시작되지 않았어요.

14:05:10 반납이면 초과 900초, 1구간 300원이에요. 이미 적은 2구간과 3구간에 각각 −300원을 한 번씩 적어 순액 300원으로 맞춰요. 원래 부과는 지우지 않아요.

12시 50분에 빌린 자전거는 **빌릴 때의 규칙**을 끝까지 써요. 손님이 동의한 값이 그것이니까요. 그래서 대여 행에 규칙 버전을 적어 둬요. 언제부터 새 규칙인지는 사업이 정할 수 있지만, 한 대여 안에서 섞이면 안 돼요.

실행은 5 × 4 = **20번**이에요. 부과는 실행 횟수와 상관없이, 그 사이에 새로 시작된 구간 수만큼만 늘어요.

**틀리기 쉬운 답**: 14:20:10에 900원. "30분 지났으니 셋째 구간"이라고 세면 정각을 두 번 세요.

| 채점 | 점수 |
|---|---:|
| 세 경계를 모두 맞혔어요 | 3 |
| 두 구간을 반대로 적고 300원을 만들었어요 | 3 |
| 규칙 버전을 대여에 고정했어요 | 2 |
| 실행 수와 부과 수를 나눴어요 | 2 |

> [!quote]- 실행 기록 원본: Answers7 (24~27번)
> ```text out=app/cluster-Answers7
> 24. 쿠폰 10장, 서버 두 대에 요청 15개씩
>   서버마다 메모리에서 세면: 20장 나감
> [MySQL 8.4]
>   DB의 조건으로 세면: 10장 나감
> [PostgreSQL 17]
>   DB의 조건으로 세면: 10장 나감
> 25. 고치기 전의 락
>   잡고 나서 기한을 걸기 전에 죽으면: 남은 시간 -1 (−1은 기한 없음)
>   못 잡은 요청의 finally: 잡음 false, 그런데 락은 없음
>   한 번에 잡으면: 기한 있음, 못 잡은 B가 놓기 실패, 락의 주인 A-1
> 26. 번호를 비교하지 못하는 파일 저장소
>   같은 이름에 쓰면 늦은 A가: A의 값
> [MySQL 8.4]
>   report-42.csv 올리고 가리키기: 1행
>   report-41.csv 올리고 가리키기: 0행
>   손님이 보는 파일: report-42.csv, 내용 B의 값
> [PostgreSQL 17]
>   report-42.csv 올리고 가리키기: 1행
>   report-41.csv 올리고 가리키기: 0행
>   손님이 보는 파일: report-42.csv, 내용 B의 값
> 27. 30분 무료, 15분마다 300원
>   판정 13:50:10, 반납 모름: 0구간 0원
>   판정 14:20:10, 반납 모름: 2구간 600원
>   판정 14:20:11, 반납 모름: 3구간 900원
>   판정 14:20:11, 반납 14:05:10: 1구간 300원
> ```

## 8부. 메시지와 캐시에서 정합성 지키기

### 28. 어제 못 받은 점수 ^sol-28

**정답**: R1과 R2는 **같은 번호**로 다시 보내고, R3은 소식이 만들어진 적이 없으니 **새 번호**로 만들어요.

| 대여 | 할 일 | 왜 |
|---|---|---|
| R1 | E1을 그대로 다시 보내요 | 보냈다고 적혀 있어요. 받는 쪽에서 사라졌는지 확인할 겸 같은 소식이어야 해요 |
| R2 | 릴레이를 고쳐 켜면 E2가 나가요 | 안 보낸 표시가 남아 있어요 |
| R3 | 새 이벤트를 Outbox에 넣어요 | 반납과 소식을 따로 커밋하던 코드의 흔적이에요. 그 코드부터 고쳐요 |

**풀이**: R1의 점수가 이미 있었다면 같은 번호는 `REPLAY`, 새 번호는 `SAME_GRANT`예요. 잔액은 둘 다 1,200점 그대로예요. 결과는 같지만, 새 번호는 **지급 원장의 키가 있을 때만** 안전해요. 수신 기록만 있는 소비자라면 1,400점이 돼요.

재야 할 것은 **가장 오래된 안 보낸 기록의 나이**예요. 지금은 E2가 26시간이에요. "1분 넘으면 알림"이었다면 어제 08:01에 알았어요. 안 보낸 건수는 1건이라 바쁜 때의 평소 값과 구별되지 않아요.

표시를 먼저 하면 두 번 가지는 않지만, 표시한 뒤 보내기 전에 꺼진 소식이 **보낸 것으로 남아 영영 안 가요.** 두 번 온 것은 번호로 거를 수 있고, 안 온 것은 받는 쪽이 알 수 없어요.

**틀리기 쉬운 답**: "셋 다 새 번호로 다시 만들어 보내요." 업무 키가 없는 소비자에게는 중복 지급이 돼요.

| 채점 | 점수 |
|---|---:|
| 세 대여를 각각 맞게 다시 보냈어요 | 3 |
| 두 판정과 1,200점을 맞혔어요 | 3 |
| 나이를 재고 26시간을 구했어요 | 2 |
| 유실과 중복 가운데 왜 중복을 고르는지 말했어요 | 2 |

### 29. 줬던 200점을 거둬들이기 ^sol-29

**정답**: 마지막 잔액은 1,000점이에요.

| 온 것 | 판정 | 수신 기록 | 지급 원장 | 잔액 |
|---|---|---:|---:|---:|
| E1 | APPLIED | 1 | 1 | 1,200 |
| (수신 기록을 지움) | | 0 | 1 | 1,200 |
| E5 | APPLIED | 1 | 2 | 1,000 |
| E5 | REPLAY | 1 | 2 | 1,000 |
| E1 | SAME_GRANT | 2 | 2 | 1,000 |

**풀이**: 마지막 E1은 받은 기록이 없어 처음 온 소식처럼 보여요. 하지만 원장에 `R1, RETURN`이 있어서 다시 주지 않아요. 취소하면서 원래 지급을 **지웠다면** 여기서 200점이 되살아났을 거예요.

취소를 `RETURN`으로 보내면 같은 업무 키에 다른 금액이라 `CONFLICT`예요. 취소가 안 돼요. 취소는 다른 규칙 이름을 쓰고, 원래 지급의 이벤트 번호를 함께 적어 짝을 찾게 해요.

취소가 먼저 오면 **원래 지급이 있는지 확인하고, 없으면 받아 두고 기다려요.** 그대로 빼면 800점이 되고, 원래 지급이 끝내 안 오면 손님이 200점을 잃어요. 한도를 넘기면 사람이 봐요.

수신 기록은 **30일보다 오래** 둬요. 가장 늦게 다시 올 수 있는 길이 백업이에요. 원장은 지우지 않아요.

**틀리기 쉬운 답**: "원장에서 R1 지급을 지우면 끝." 늦은 중복이 다시 200점을 주고, 왜 바뀌었는지도 남지 않아요.

| 채점 | 점수 |
|---|---:|
| 네 판정을 모두 맞혔어요 | 4 |
| 반대 기록과 다른 규칙 이름을 썼어요 | 2 |
| 먼저 온 취소를 보류했어요 | 2 |
| 가장 긴 기간을 골랐어요 | 2 |

### 30. 골라 받는 구독의 지갑이 멈췄어요 ^sol-30

**정답**: 버전 8, 1,100점에서 멈추고 11번 하나가 기다려요. **바로 앞 이벤트의 번호**를 함께 실으면 버전 11, 1,070점이 돼요.

| 이벤트 | 앞 번호 | 내 번호 | 결과 |
|---|---:|---:|---|
| 8번, +100 | 7 | 7 | 더함. 1,100점 |
| 11번, −30 | 8 | 8 | 더함. 1,070점 |
| 17번, +20 | 14 | 11 | 안 맞음. 받아 두고 기다림 |

**풀이**: 빈 번호가 정상인지 유실인지는 **받는 쪽 혼자서는 알 수 없어요.** 무엇을 골라 보냈는지 아는 쪽이 "이것 앞은 몇 번"이라고 말해 줘야 해요. 14번이 유실되면 17번의 앞 번호 14가 내 번호 11과 달라서 0행이 돼요. 한도까지 기다렸다가 11번 다음부터 다시 달라고 하거나, 기준 잔액을 받아요.

전체 잔액을 실으면 **중간 것이 빠져도** 마지막 하나로 맞아요. 대신 "100점이 쌓였어요"처럼 **변화마다 하던 일**을 못 하고, 원장도 만들 수 없어요. 화면에 잔액만 보여 준다면 이쪽이 더 단순해요.

**틀리기 쉬운 답**: "번호가 비어도 큰 번호면 그냥 더해요." 지금은 맞지만 14번이 유실된 날에도 조용히 넘어가요.

| 채점 | 점수 |
|---|---:|
| 멈춘 상태를 맞혔어요 | 2 |
| 앞 번호로 1,070점을 만들었어요 | 3 |
| 유실을 알아채고 다시 받게 했어요 | 3 |
| 전체 잔액의 득과 실을 말했어요 | 2 |

### 31. 어떤 손님에게만 보인 옛 가격 ^sol-31

**정답**: 가격을 바꾸기 **전에** 원본을 읽은 요청이, 캐시를 지운 **뒤에** 옛값을 넣었어요.

| 조회 A | 가격 변경 B | 캐시 |
|---|---|---|
| 원본에서 4번 1,000원을 읽음 | | 비었음 |
| 잠깐 느려짐 | 5번 1,500원 커밋 | 비었음 |
| | 캐시를 지움 | 비었음 |
| 1,000원을 60초 동안 넣음 | | 4번 1,000원 |

**풀이**: 번호를 견주면 5번이 먼저 들어 있어 4번은 거절돼요.

누른 손님에게 **화면의 1,000원을 그대로 받거나, 말없이 1,500원을 받으면 안 돼요.** 요청에 "가격 4번을 보고 눌렀어요"를 실어요. 원본이 지금 5번이면 멈추고 새 가격을 보여 주며 다시 물어요. "본 가격을 5분 동안 지켜 준다"는 정책을 골라도 되지만, 그때도 4번이 정말 있었던 가격인지 원본으로 확인해요. 요청에 금액 자체를 싣고 믿으면 손님이 가격을 정하게 돼요.

원본은 **4번** 읽혀요. 서버마다 첫 요청 하나만 읽고 나머지는 기다리니까, 초당 몇 명이 보는지와 상관없이 서버 수만큼이에요. 하나만 읽는 장치가 없으면, 원본을 읽는 데 걸리는 시간 동안 들어온 모든 요청이 원본으로 가요.

**틀리기 쉬운 답**: "캐시를 한 번 더 지우면 돼요." 조회 A가 그보다 더 늦으면 똑같아요.

| 채점 | 점수 |
|---|---:|
| 읽기, 커밋, 지우기, 넣기의 순서를 그렸어요 | 3 |
| 번호로 거절했어요 | 2 |
| 본 가격의 번호를 싣고 원본으로 정했어요 | 3 |
| 원본 읽기가 서버 수만큼임을 말했어요 | 2 |

> [!quote]- 실행 기록 원본: Answers8 (28~31번)
> ```text out=app/events-Answers8
> [MySQL 8.4]
>   28. 같은 이벤트를 다시 발행: REPLAY, 새 번호로 다시 만든 것: SAME_GRANT, 잔액 1,200
>   29. 취소: APPLIED, 취소를 또: REPLAY, 잔액 1,000
>   29. 취소를 원래 규칙 이름(RETURN)으로 보내면: CONFLICT, 잔액 1,000
>   29. 수신 기록을 지운 뒤 아주 늦게 온 E1: SAME_GRANT, 잔액 1,000
>   30. 8번과 11번만 오는 구독: 버전 8, 1,100점, 기다리는 것 1개
>   30. 앞 번호를 함께 실으면(7→8, 8→11): 버전 11, 1,070점
>   30. 11→14가 빠진 채 14→17이 오면: 0행, 버전 11, 1,070점
> [PostgreSQL 17]
>   28. 같은 이벤트를 다시 발행: REPLAY, 새 번호로 다시 만든 것: SAME_GRANT, 잔액 1,200
>   29. 취소: APPLIED, 취소를 또: REPLAY, 잔액 1,000
>   29. 취소를 원래 규칙 이름(RETURN)으로 보내면: CONFLICT, 잔액 1,000
>   29. 수신 기록을 지운 뒤 아주 늦게 온 E1: SAME_GRANT, 잔액 1,000
>   30. 8번과 11번만 오는 구독: 버전 8, 1,100점, 기다리는 것 1개
>   30. 앞 번호를 함께 실으면(7→8, 8→11): 버전 11, 1,070점
>   30. 11→14가 빠진 채 14→17이 오면: 0행, 버전 11, 1,070점
> 31. 5번 가격 1,500원 들어감, 늦게 온 4번 1,000원 막힘, 캐시 5:1500
> 31. 가격 4번을 보고 누름: 원본과 다름, 새 가격을 보여 주고 다시 물어요
> 31. 가격 5번을 보고 누름: 원본과 같음, 진행
> ```

## 9부. 서비스 간 복구와 검증 방법

### 32. 답이 없는 결제 네 건 ^sol-32

**정답**: "했어요"는 진행하고, 기억이 남은 "받은 적 없어요"는 **막아서 끝내고**, 기억이 지워진 것은 **사람이 거래 기록으로** 확인하고, 답이 없는 환불은 모름인 채로 다시 해요.

| 명령 | 다음에 할 일 | 까닭 |
|---|---|---|
| P-1 | 결제됨으로 옮기고 다음 단계로 | 결제사가 직접 한 말이에요 |
| P-2 | "이 번호는 하지 마"라고 막고, 막았다는 답을 들으면 자전거를 풀어요. "이미 했어요"라면 결제됨으로 | 늦은 명령이 아직 길에 있을 수 있어요 |
| P-3 | 다시 보내지 않아요. 결제사의 거래 파일에서 대여 번호와 금액으로 찾아요 | 24시간이 지나 "받은 적 없어요"가 "잊었어요"일 수 있어요 |
| R-4 | 환불 중으로 두고 같은 번호로 다시 보내요. 한도를 넘으면 사람에게 | 환불도 모름이에요. 끝났다고 적으면 아무도 안 봐요 |

**풀이**: P-3을 같은 번호로 보내면 결제사에는 **새 결제**예요. 실험에서 30분 뒤에 또 보냈을 때는 결제가 1번이었고, 기억을 지운 뒤에는 2번이 됐어요.

P-2를 바로 실패로 끝내면, 손님이 새 번호로 결제한 다음 늦은 P-2가 닿아 두 번 결제돼요.

기억이 지워지기 **전에** 끝내야 해요. 예를 들어 모름이 12시간을 넘으면 담당자에게 알리고, 표에는 처음 보낸 시각과 기억이 끝나는 시각을 적어요.

**틀리기 쉬운 답**: "받은 적 없다고 했으니 둘 다 실패예요." 같은 답이어도 30분 된 것과 26시간 된 것은 뜻이 달라요.

| 채점 | 점수 |
|---|---:|
| 네 건을 다르게 처리했어요 | 4 |
| 막은 뒤에 끝낸다고 했어요 | 2 |
| 지워진 번호의 재전송이 새 결제임을 알았어요 | 2 |
| 기억이 끝나기 전에 알리게 했어요 | 2 |

### 33. 한국의 5월 18일을 마감하세요 ^sol-33

**정답**: 17일 15시부터 18일 15시 전까지예요. 마감은 R1과 R4, **2건 5,000원**이에요. UTC 날짜로 자르면 R4만 남아 **1건 4,000원**이 돼요.

| 18일의 줄 | 금액 | 까닭 |
|---|---:|---|
| 마감 | 5,000원 | 19일 0시 5분까지 알게 된 것, 2건 |
| 보정: R2 | +2,000원 | 23시 50분에 반납, 0시 20분에 도착 |
| 보정: R4 | −1,000원 | 20일에 할인 |
| 지금 | 6,000원 | 3건 |

**풀이**: R1은 한국 시각 18일 8시 30분이라 18일이에요. R3은 한국 시각 19일 0시 10분이라 19일이에요. UTC 날짜로 자르면 R1은 17일로 가고 R3은 18일로 와요. R3은 마감할 때 아직 없어서 그날은 안 보이다가, 나중에 다시 세면 슬그머니 들어와요.

"18일은 5,000원으로 마감했고, 뒤늦게 온 반납과 할인을 더해 지금은 6,000원이에요"라고 답해요.

합계가 같아도 끝내지 않아요. 한 건이 빠지고 같은 금액이 두 번 결제됐으면 합계는 같아요. **거래 번호마다** 맞춰요.

**틀리기 쉬운 답**: "마감 행을 6,000원으로 고쳐요." 그러면 19일에 낸 보고서가 왜 5,000원이었는지 설명할 수 없어요.

| 채점 | 점수 |
|---|---:|
| UTC 범위와 2건 5,000원을 맞혔어요 | 3 |
| UTC 날짜의 1건 4,000원을 설명했어요 | 2 |
| 마감은 두고 R2와 R4의 보정을 더했어요 | 3 |
| 건별 확인이 더 필요하다고 했어요 | 2 |

### 34. 반례가 없다는 보고서 ^sol-34

**정답**: "확인하고 지급한 뒤 받음을 적음"만 반례가 나오고 나머지 셋은 안 나와요. 셋 가운데 **둘은 꺼지는 순간 틀려요.**

| 방법 | 안 꺼지는 모형 | 두 번까지 꺼지는 모형 |
|---|---|---|
| 받음을 적고, 따로 지급 | 반례 없음 | 받음만 적고 꺼짐. 0번 지급 |
| 확인하고 지급한 뒤, 받음을 적음 | 둘이 함께 확인. 2번 지급 | 반례 있음 |
| 읽은 위치부터 적음 | 반례 없음 | 위치만 적고 꺼짐. 0번 지급 |
| 받음과 지급을 한 트랜잭션에 | 반례 없음 | 반례 없음 |

**풀이**: 모형은 **넣은 일만** 봐 줘요. 꺼지는 일을 빼면 꺼져서 생기는 사고는 존재하지 않는 것이 돼요.

3,000번에 한 번도 실패하지 않았다면 "실패할 확률이 0.1%보다 작다고 95%쯤 믿을 수 있다"예요. 하루 30만 건이면 300건까지 숨어 있을 수 있어요. 그 3,000번에서 한 번도 끄지 않았다면 꺼지는 사고에 대해서는 **아무 말도 할 수 없어요.**

다시 쓴 문장이에요. "소비자 둘이 겹치는 모든 순서에서 셋은 반례가 없었습니다. 프로세스가 꺼지는 경우는 확인하지 않았고, 배포할 때마다 생기는 일이라 다음에 확인하겠습니다."

**틀리기 쉬운 답**: "3만 번 돌리면 돼요." 넣지 않은 고장은 몇 번을 돌려도 안 나와요.

| 채점 | 점수 |
|---|---:|
| 반례가 없는 셋을 맞혔어요 | 2 |
| 꺼지면 틀리는 둘과 그 순서를 적었어요 | 3 |
| 3,000번의 뜻을 숫자로 썼어요 | 2 |
| 확인한 것과 못 한 것을 나눠 썼어요 | 3 |

### 35. 축제 날의 서버 ^sol-35

**정답**: 1초에 250건까지예요. 200건이면 늘 8개가 일해요. 300건이 오면 10초 뒤 줄은 500건, 그때 온 손님은 2초를 기다리고, **15초 뒤부터** 포기하는 손님이 나와요.

| 물음 | 셈 |
|---|---|
| 하는 양 | 10 ÷ 0.04 = 250건 |
| 200건일 때 일하는 연결 | 200 × 0.04 = 8개 |
| 10초 뒤의 줄 | (300 − 250) × 10 = 500건 |
| 그때의 기다림 | 500 ÷ 250 = 2초 |
| 3초를 기다리게 되는 때 | 3 × 250 ÷ 50 = 15초 뒤 |

**풀이**: 연결 9개가 같은 행을 기다린다면 **막힌 곳은 연결이 아니라 B17 한 줄**이에요. 40개로 늘리면 39개가 그 줄에 서고, 다른 자전거를 빌리는 손님까지 연결을 못 얻어요. 막은 연결이 하고 있는 일부터 찾아요. 트랜잭션을 열어 둔 채 외부 응답을 기다렸다면 그 호출을 밖으로 옮겨요. 이미 "대여 중"인 자전거는 줄 서기 전에 답해요.

스레드 10개로 답을 받고 다시 보내면 동시에 10건을 넘지 않아요. 연결도 10개라서 **줄이 생길 수가 없는 시험**이에요. 1초에 300건씩 정해진 속도로 보내고, 보내려던 때부터 재야 해요.

**틀리기 쉬운 답**: "p99가 45ms니까 축제도 괜찮아요." 몰린 적이 없는 시험의 숫자예요.

| 채점 | 점수 |
|---|---:|
| 250건과 8개를 구했어요 | 2 |
| 500건, 2초, 15초를 구했어요 | 3 |
| 한 행의 줄임을 알고 막은 트랜잭션을 찾게 했어요 | 3 |
| 시험이 몰림을 만들지 못함을 말했어요 | 2 |

> [!quote]- 실행 기록 원본: Answers9 (32~35번)
> ```text out=app/recovery-Answers9
> 32. 30분 뒤 같은 번호로 또: DONE, 결제 1번. 26시간 뒤 물으면 NOT_SEEN, 같은 번호로 또 보내면 결제 2번
> [MySQL 8.4]
>   33. 한국 날짜로 마감: 2건 5,000원, UTC 날짜 그대로 마감: 1건 4,000원
>   33. 21일에 보는 18일: 마감 5,000원 + 바뀐 것 1,000원 = 6,000원
> [PostgreSQL 17]
>   33. 한국 날짜로 마감: 2건 5,000원, UTC 날짜 그대로 마감: 1건 4,000원
>   33. 21일에 보는 18일: 마감 5,000원 + 바뀐 것 1,000원 = 6,000원
> 34. 받음을 적고, 따로 지급: 안 꺼지는 모형 반례 없음, 두 번까지 꺼지는 모형 반례 있음
> 34. 확인하고 지급한 뒤, 받음을 적음: 안 꺼지는 모형 반례 있음, 두 번까지 꺼지는 모형 반례 있음
> 34. 위치부터 적음: 안 꺼지는 모형 반례 없음, 두 번까지 꺼지는 모형 반례 있음
> 34. 받음과 지급을 한 트랜잭션에: 안 꺼지는 모형 반례 없음, 두 번까지 꺼지는 모형 반례 없음
> 34. 100번 모두 통과: 실패할 확률이 2.95% 아래라고 95%쯤 믿을 수 있어요(3/n은 3.00%)
> 34. 3,000번 모두 통과: 실패할 확률이 0.10% 아래라고 95%쯤 믿을 수 있어요(3/n은 0.10%)
> 34. 10,000번 모두 통과: 실패할 확률이 0.03% 아래라고 95%쯤 믿을 수 있어요(3/n은 0.03%)
> 35. 1초에 가장 많이 250건. 200건이면 연결 8개가 일하고, 300건이면 10초 뒤 500건이 줄 서고 그때 온 손님은 2초 기다려요. 기다림이 3초가 되는 것은 15초 뒤예요
> 35. 저마다 100번에 1번 느린 호출 10개를 부르는 화면은 100번에 9.6번 느려요
> 35. 열 건의 평균 222ms, p50 24ms, p90 28ms, 최대 2000ms
> ```

## 10부. 하나의 서비스를 끝까지 검증하기

### 36. "번호 조건은 지워도 되겠어요" ^sol-36

**정답**: 필요해요. 시험이 통과한 것은 `(자전거, 번호)` **유일 제약이 대신 막고 있기 때문**이에요. 둘 다 빼면 늦게 돌아온 작업이 남의 자전거를 바꿔요.

| 차례 | 늦은 작업(U2) | 자전거 B17 | 남은 지킴이 |
|---|---|---|---|
| 처음 | 가능·7을 읽고 멈춤 | 가능·7 | |
| 그사이 | 멈춰 있음 | U1이 빌려 8번, 반납해 9번 | |
| 돌아와서 | "가능이면" UPDATE | 가능이라 **1행**, 10번 | 번호 조건이 있었다면 0행 |
| 승인 저장 | 읽어 둔 7에 1을 더해 8번 승인 | | 유일 제약이 있었다면 U1의 8번과 겹쳐 오류 |

**풀이**: 상태 조건만으로는 "내가 본 뒤로 한 바퀴 돌았는지"를 몰라요. 그래서 하나는 코드에, 하나는 표에 두고 **서로 대신하게** 해요. 지킴이를 뺄 때는 하나씩이 아니라 **대신할 수 있는 것과 함께** 빼 봐야 해요.

점검 상태는 `bike_state = 'AVAILABLE'`이면 0행이라 저절로 막혀요. `<> 'HELD'`이면 1행, 점검 중인 자전거가 나가요. **막을 것을 적지 말고, 허락할 것을 적어요.** 나중에 생길 상태까지 막아 주니까요.

세 대로 늘리는 날에는 서로 다른 서버에 동시에 보내는 시험을 돌려요. 서버 한 대에서는 서버 안 자물쇠도 13개를 모두 통과했어요. 통과 기록은 **시험한 구성까지만** 말해 줘요.

**틀리기 쉬운 답**: "시험이 통과하면 필요 없는 코드예요." 시험이 모자란 것과 필요 없는 것은 달라요. 어느 쪽인지 설명한 다음 지워요.

| 채점 | 점수 |
|---|---:|
| 유일 제약이 대신 막고 있음을 말했어요 | 3 |
| 7을 들고 돌아온 작업의 순서를 그렸어요 | 3 |
| 허락할 상태를 적는 까닭을 말했어요 | 2 |
| 서버를 나눠 보내는 시험을 골랐어요 | 2 |

### 37. 합계는 맞는데요? ^sol-37

**정답**: 부과한 합은 200 + 600 + 400 = 1,200원, 규칙대로도 400원씩 1,200원이에요. **합계는 같은데 두 손님의 요금이 틀렸어요.** 덜 받은 200원과 더 받은 200원이 서로 가렸어요.

| 대여 | 있었던 일 | 맞는 끝 |
|---|---|---|
| A | 둘째 구간을 넣기 전에 요금 작업이 멈춤. 릴레이는 보내고 **표시하기 전에** 꺼짐 | 구간 2를 채움. 소식은 또 나가지만 보상은 그대로 |
| B | 반납을 늦게 알아서 구간 3까지 부과함. 보정이 없음 | 구간 3을 반대로 적음 |
| C | 반납 시각만 적힘 | 소식을 넣어 보상 200점 |

**풀이**: 우리 코드는 반납 시각과 소식을 **한 트랜잭션**에 적어요. 하나만 남을 수 없으니, C는 이 코드가 만든 기록이 아니에요. 누가 관리 SQL로 반납 시각을 적었거나, 반납을 적는 다른 코드가 있어요. 고치고 끝내지 말고 **그 길을 찾아 막아요.**

고치는 방법은 셋 다 같아요. **같은 반납을 한 번 더 불러요.** 없는 구간은 채우고, 넘친 구간은 반대로 적고, 소식이 없으면 넣어요. 이미 맞는 것은 그대로라서 고치다 꺼져도 처음부터 다시 부르면 돼요. 실제로 불러 보니 셋 다 400원이 되고, 릴레이와 보상까지 돌린 뒤의 대사 문제는 0건이었어요.

**틀리기 쉬운 답**: "A의 보상이 두 번 나가지 않게 소식의 표시를 손으로 고쳐요." 그냥 두면 돼요. 또 받아도 보상 소비자는 `REPLAY`로 넘겼어요.

| 채점 | 점수 |
|---|---:|
| 합은 같지만 건별로 틀림을 찾았어요 | 3 |
| A와 B의 까닭을 말했어요 | 2 |
| C가 나올 수 없는 까닭과 의심할 것을 말했어요 | 3 |
| 여러 번 불러도 되는 방법 하나로 고쳤어요 | 2 |

### 38. 새 기능 넷에 답을 정하세요 ^sol-38

**정답**: 원본 DB가 없으면 정기권 사기와 쿠폰 등록은 **거절**, 고장 신고는 **보류**, 이력 보기는 **제한**이에요.

| 기능 | 틀려도 바로잡나 | 받아 뒀다 해도 되나 | 답 | 손님에게 |
|---|---|---|---|---|
| 정기권 사기 | 아니요. 돈이 나가요 | 아니요. 결제만 되고 정기권이 없을 수 있어요 | 거절 | 지금은 살 수 없어요. 돈은 나가지 않았어요 |
| 대여 이력 보기 | 네. 다시 보면 돼요 | | 제한 | 오전 9시까지의 이력이에요 |
| 고장 신고 | | 네. 신고 번호를 붙여요 | 보류 | 신고를 받아 뒀어요. 연결되면 접수돼요 |
| 쿠폰 등록 | 아니요. 남은 수가 정해져 있어요 | 아니요. 나중에 "다 나갔어요"가 될 수 있어요 | 거절 | 잠시 뒤에 다시 등록해 주세요 |

소식이 밀렸을 때는 사본에서 읽는 **이력 보기만** 제한으로 바뀌어요. 나머지는 원본을 봐요.

**풀이**: 몰릴 때 승인과 반납에 필요한 연결은 80 × 3 × 0.025 = 6개예요. 남는 4개를 지도에 주면 1초에 4 ÷ 0.02 = 200건, 700건의 29%가 새 값을 봐요. 나머지는 조금 전 모습과 그 시각을 봐요. 6개는 평균이라서, 더 짧은 순간의 몰림은 재 보고 정해요.

순서는 **원본 DB 확인 → 밀린 소식 보내기 → 지도의 틀린 칸 확인 → 답을 모르는 자물쇠 확인 → 승인과 열림을 건별로 견주기**예요. 소식을 보내기 전에 지도를 세면 저절로 고쳐질 칸까지 틀렸다고 나와요.

**틀리기 쉬운 답**: "정기권은 결제만 받아 두고 나중에 만들어요." 만들지 못하면 환불까지 해야 해요. 받아 두려면 결제와 정기권을 잇는 번호를 **우리 쪽에 적을 곳**이 살아 있어야 해요.

| 채점 | 점수 |
|---|---:|
| 네 기능의 답을 까닭과 함께 골랐어요 | 4 |
| 소식이 밀리면 이력만 달라짐을 말했어요 | 1 |
| 자리 4개와 29%를 구했어요 | 3 |
| 복구 순서를 맞췄어요 | 2 |

### 39. 병원 예약을 다섯 칸으로 ^sol-39

**정답**: 이만큼이면 돼요. 말은 달라도 **깨지는 순서와 지킴이가 이어지면** 맞아요.

| 칸 | 병원 예약 |
|---|---|
| 약속 | 한 시간에 환자 한 명 |
| 깨지는 순서 | 둘 다 10시가 빈 것을 보고, 둘 다 예약을 씀 |
| 지킴이 | 시간마다 한 줄. `patient_id IS NULL`일 때만 바꾸는 UPDATE |
| 시험 | 10시 하나에 50명이 동시에. 예약 1건, 문자 1건 |
| 남는 위험 | 문자 회사가 답이 없으면 같은 문자가 두 번 갈 수 있음. 전화로 받은 예약을 종이에만 적으면 못 막음 |

**풀이**: 옮기지 못해도 **10시 예약은 그대로** 있어야 해요. 새 시간을 먼저 잡고, 잡혔을 때만 옛 시간을 비우고, 둘을 한 트랜잭션에 넣어요. 먼저 비우고 따로 커밋하면, 새 시간이 찼을 때 10시까지 잃어요.

취소한 줄이 표에 남아 있으면 **유일 제약이 다음 환자를 막아요.** 시간표 한 줄에 "지금 환자"만 두고 취소 이력은 다른 표에 남기면 돼요. PostgreSQL은 취소하지 않은 줄에만 거는 부분 유일 인덱스도 있지만, MySQL 8.4에는 그 문법이 없어요.

예약 안에서 문자를 보내면, 문자는 갔는데 예약이 되돌려질 수 있어요. 문자가 느리면 그동안 그 시간의 행도 잠겨 있어요. **보낼 문자를 예약과 함께 적고** 커밋한 뒤에 보내요([[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-28|28장]]).

**틀리기 쉬운 답**: "예약하기 전에 그 시간이 비었는지 조회해요." 그 조회와 쓰기 사이가 바로 깨지는 순서예요.

| 채점 | 점수 |
|---|---:|
| 깨지는 순서와 그것을 막는 한 줄을 이어 적었어요 | 4 |
| 옮기지 못하면 원래 예약이 남게 했어요 | 2 |
| 취소한 줄이 막는 것을 찾았어요 | 2 |
| 문자를 커밋 뒤로 옮겼어요 | 1 |
| 확인 못 한 위험을 하나 넘게 적었어요 | 1 |

### 40. 종합: 늦게 끝난 결제 ^sol-40

**정답**: A02는 M2의 것이라 **A01과 A03만** 결제돼요. M1은 세 자리 값을 내고 떨어진 두 자리를 받아요.

**풀이**: 바뀐 행 수를 세서 3이 아니면 모두 되돌리고 환불로 보내요([[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-39|39장]]의 `pay`). 고친 뒤에는 결제된 자리가 0개로 돌아갔어요.

아무도 안 잡았다면 `booking_id`가 아직 M1의 것이고 3행이 바뀌니 **받아도 돼요.** 기한은 "이때부터 남이 가져갈 수 있다"는 뜻이지, "이때 없어진다"는 뜻이 아니에요. 손님에게도 좋아요. 다만 화면에 "5분이 지나면 취소"라고 약속했다면 그 약속에 맞춰요.

푸는 작업과 겹쳐도 반만 풀리지 않아요. 두 UPDATE가 저마다 **한 문장이고 같은 행을 다퉈서**, 뒤에 온 쪽은 기다렸다가 바뀐 값을 봐요. 40번 겹쳐 보니 결제가 이기거나 푸는 작업이 이겼고, 섞인 것은 0번이었어요. 다만 푸는 쪽도 `paid = 0`과 기한을 **UPDATE의 조건에** 넣어야 해요. 목록을 먼저 읽고 나중에 풀면 그사이 결제된 자리를 풀어요.

**틀리기 쉬운 답**: "결제창을 열 때 자리를 확인했으니 괜찮아요." 결제하는 몇 분 사이에 바뀌었어요. 확인은 **확정하는 순간**에 해요.

| 채점 | 점수 |
|---|---:|
| 두 자리만 결제됨을 찾았어요 | 2 |
| 행 수를 보고 모두 되돌린 뒤 환불로 보냈어요 | 3 |
| 기한이 지났어도 받을 수 있는 까닭을 말했어요 | 2 |
| 푸는 작업의 조건이 UPDATE 안에 있어야 함을 말했어요 | 3 |

### 41. 종합: Redis 문지기 ^sol-41

**정답**: 97장 나갔는데 Redis는 "다 나갔어요"라고 해요. 옛 값으로 돌아가도 **DB가 막아서 100장을 넘지 않아요.** 50장만 나간 것은 한 사람이 두 자리씩 써 버려서예요.

| 일어난 일 | Redis만 보면 | DB까지 보면 |
|---|---|---|
| 통과한 셋이 DB 전에 사라짐 | 0장 남음 | 3장 남음 |
| 옛 값 30으로 돌아감 | 30명 더 통과 | 30명 모두 "다 나갔어요" |
| 두 번씩 누름 | 100번 통과 | 50명, 50장 |

**풀이**: 덜 나간 것은 DB의 남은 수로 Redis를 다시 맞추면 돼요. 맞춘 뒤 꼭 100장이 됐어요. 통과하고 아직 DB에 닿지 않은 사람이 있을 수 있으니, 몰림이 가라앉은 뒤에 맞춰요. 조금 넉넉히 맞춰도 DB가 막아 줘요.

두 번 누른 사람은 **수를 줄이기 전에** 걸러요. 이름을 모음(Set)에 넣어 보고, 처음일 때만 수를 줄이니 100장이 나갔어요. 이름을 넣은 뒤 수를 줄이기 전에 꺼지면 그 사람은 다시 못 와요. Lua 스크립트로 둘을 한 번에 해요([[CC-7부_여러_인스턴스와_분산_환경#^cc-26|26장]]).

DB의 조건은 빼면 안 돼요. Redis의 수는 **틀릴 수 있는 어림**이고, 넘지 않는다는 약속은 DB의 조건과 유일 키가 지켜요.

**틀리기 쉬운 답**: "Redis는 한 번에 하나씩 처리하니 정확해요." 수를 줄이는 일은 정확해요. 틀어지는 것은 **Redis와 DB 사이**예요.

| 채점 | 점수 |
|---|---:|
| 97장과 다시 맞추는 방법을 적었어요 | 3 |
| 옛 값이어도 DB가 막음을 말했어요 | 2 |
| 사람을 먼저 거르고, 둘을 한 번에 하게 했어요 | 3 |
| DB의 조건을 남긴 까닭을 말했어요 | 2 |

### 42. 종합: 셋에게 나눠 보내기 ^sol-42

**정답**: 원장에는 M4의 −150점 하나와 M1, M2, M3의 +50점 하나씩, 모두 넷이 적히고 **합은 0**이에요. 관계된 네 사람을 모두 **이름 순으로** 잠근 뒤에 잔액을 봐요.

```java src=Answers10#share
/** 보내는 사람 한 줄, 받는 사람마다 한 줄. 모두 이름 순으로 잠가요. */
static Transfer.Said share(Db db, Transfer t, String id, String from, int each) {
    var all = List.of("M1", "M2", "M3", "M4");
    return db.tx.execute(s -> {
        all.forEach(t::lock);                                // 늘 이름 순
        if (t.entry(id, from) != null) return Transfer.Said.REPLAY;
        int total = each * (all.size() - 1);
        if (t.balance(from) < total) return Transfer.Said.NOT_ENOUGH;
        for (String who : all)
            t.move(id, who, who.equals(from) ? -total : each);
        return Transfer.Said.SENT;
    });
}
```

**풀이**: 보내는 사람만 잠그면 받는 사람의 행은 UPDATE할 때 잠겨요. M4는 M1을, M1은 M4를 기다리는 원이 생길 수 있어요. 모두가 같은 순서로 잠그면 원이 생기지 않아요. 서로 스무 건을 두 번씩 보내 보니 교착 0번, 합 4,000점이었어요.

잔액은 **옮기기 전에, 잠근 다음에, 전부 합쳐서** 한 번 확인해요. 모자라면 한 줄도 적지 않아요. 도중에 알았다면 트랜잭션이 되돌리게 해요. 한 명에게 보낸 것만 남기면 "나눠 보내기"라는 약속이 깨져요.

100점의 차이는 **원장을 믿어요.** 원장에는 언제 누구에게서 왔는지가 있고, 잔액은 그 합을 빨리 보려고 둔 값이에요. 다만 바로 덮어쓰지 않고, 원장 없이 잔액을 바꾼 길부터 찾아요. 정말 줘야 했던 100점이라면 원장에 이유와 함께 한 줄을 더해요.

**틀리기 쉬운 답**: "세 번의 송금으로 나눠 부르면 돼요." 두 번째에서 꺼지면 어디까지 갔는지 앱이 알아야 하고, 같은 번호로 다시 보낼 수도 없어요.

| 채점 | 점수 |
|---|---:|
| 네 줄과 합 0을 적었어요 | 2 |
| 네 사람을 같은 순서로 잠갔어요 | 3 |
| 잠근 다음 전부 합쳐서 확인했어요 | 2 |
| 원장을 믿고, 잔액이 바뀐 길을 찾았어요 | 3 |

> [!quote]- 실행 기록 원본: Answers10 (36~42번)
> ```text out=app/capstone-Answers10
> [MySQL 8.4]
>   36. 점검 중인 B17에 승인 UPDATE: bike_state = 'AVAILABLE'이면 0행, bike_state <> 'HELD'이면 1행
>   37. 요금 합 1,200원, 규칙대로면 1,200원. 대사: {반납했는데 보낼 소식이 없음=[C], 소식이 아직 안 나감=[A], 반납했는데 보상이 없음=[C], 요금이 규칙과 다름=[A 200원, B 600원]}
>   37. 같은 반납을 다시 부른 뒤: A 부과 [1, 2] 순액 400원 / B 부과 [1, 2, 3] 보정 [3] 순액 400원 / C 부과 [1, 2] 순액 400원
>   37. 릴레이가 보낸 소식 2건, 보상 소비자의 답 A REPLAY, C APPLIED. 대사 문제 0건
>   39. 10:00에 50명: 예약 1건, 문자 1건. 찬 시간으로 옮기기 안 됨(10:00은 그대로), 빈 시간으로 옮기기 됨(10:00은 비었음)
>   39. 취소한 줄을 남겨 둔 표에서 같은 시간 다시 예약: 유일 제약에 걸림
>   40. 행 수를 안 보면 결제된 자리 2개. 행 수를 보면 결제 안 됨, 결제된 자리 0개. 기한은 지났지만 아무도 안 잡았으면 결제 됨
>   40. 결제와 푸는 작업을 40번 겹침: 결제가 이김 7번, 푸는 작업이 이김 33번, 반씩 섞임 0번
>   41. Redis를 100명이 통과했는데 나간 쿠폰 97장. DB의 남은 수로 다시 맞춘 뒤 100장
>   41. Redis가 옛 값 30으로 돌아감: 통과했지만 DB에서 "다 나갔어요" 30명, 나간 쿠폰 100장
>   41. 저마다 이어서 두 번 누름: 수만 세면 50장, 처음 온 사람인지 먼저 보면 100장
>   42. 셋에게 50점씩 20건을 두 번씩: {SENT=20, REPLAY=20}, 교착 0번, 네 사람의 합 4,000점, 원장 80줄, 합이 0이 아니거나 네 줄이 아닌 송금 0건
>   42. 1,200점이 필요한데 모자람: NOT_ENOUGH, 원장 80줄 그대로
>   42. 원장 없이 M2의 잔액만 100점 올린 뒤 대사: [M1 0, M2 100, M3 0, M4 0]
> [PostgreSQL 17]
>   36. 점검 중인 B17에 승인 UPDATE: bike_state = 'AVAILABLE'이면 0행, bike_state <> 'HELD'이면 1행
>   37. 요금 합 1,200원, 규칙대로면 1,200원. 대사: {반납했는데 보낼 소식이 없음=[C], 소식이 아직 안 나감=[A], 반납했는데 보상이 없음=[C], 요금이 규칙과 다름=[A 200원, B 600원]}
>   37. 같은 반납을 다시 부른 뒤: A 부과 [1, 2] 순액 400원 / B 부과 [1, 2, 3] 보정 [3] 순액 400원 / C 부과 [1, 2] 순액 400원
>   37. 릴레이가 보낸 소식 2건, 보상 소비자의 답 A REPLAY, C APPLIED. 대사 문제 0건
>   39. 10:00에 50명: 예약 1건, 문자 1건. 찬 시간으로 옮기기 안 됨(10:00은 그대로), 빈 시간으로 옮기기 됨(10:00은 비었음)
>   39. 취소한 줄을 남겨 둔 표에서 같은 시간 다시 예약: 유일 제약에 걸림
>   40. 행 수를 안 보면 결제된 자리 2개. 행 수를 보면 결제 안 됨, 결제된 자리 0개. 기한은 지났지만 아무도 안 잡았으면 결제 됨
>   40. 결제와 푸는 작업을 40번 겹침: 결제가 이김 8번, 푸는 작업이 이김 32번, 반씩 섞임 0번
>   41. Redis를 100명이 통과했는데 나간 쿠폰 97장. DB의 남은 수로 다시 맞춘 뒤 100장
>   41. Redis가 옛 값 30으로 돌아감: 통과했지만 DB에서 "다 나갔어요" 30명, 나간 쿠폰 100장
>   41. 저마다 이어서 두 번 누름: 수만 세면 50장, 처음 온 사람인지 먼저 보면 100장
>   42. 셋에게 50점씩 20건을 두 번씩: {SENT=20, REPLAY=20}, 교착 0번, 네 사람의 합 4,000점, 원장 80줄, 합이 0이 아니거나 네 줄이 아닌 송금 0건
>   42. 1,200점이 필요한데 모자람: NOT_ENOUGH, 원장 80줄 그대로
>   42. 원장 없이 M2의 잔액만 100점 올린 뒤 대사: [M1 0, M2 100, M3 0, M4 0]
> 38. 승인과 반납이 세 배로 몰리면 연결 6개, 지도에 줄 자리 4개, 지도는 1초에 200건(700건의 29%)
> ```
