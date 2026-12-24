---
id: "11-16"
title: Stream Gatherers
part: "[[11-00_람다와_스트림_지도]]"
level: 3
since: "24"
checked_jdk: 25
status: review
prereq: ["[[11-10_중간_연산_총정리]]", "[[11-13_Collectors_완전_정복]]", "[[11-12_지연_평가와_파이프라인_내부]]"]
aliases: [Stream Gatherers, Gatherer, Gatherers, gather, 개더러, 나만의 중간 연산, windowFixed, windowSliding, fold, scan, mapConcurrent, Integrator, Greedy, Downstream, push, ofSequential, Gatherer.of, andThen, 이동 평균, 슬라이딩 윈도, 누적 합, takeWhileInclusive, 연속 중복 제거, JEP 485, JEP 461, JEP 473]
tags: [java/stream, level/3]
---

# 11-16. Stream Gatherers — 나만의 중간 연산 만들기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 중간 연산의 목록을 모두 정리했어요(11-10). 그런데 "3개씩 묶기", "최근 3일 이동 평균", "누적 합", "연속으로 같은 값은 하나로"처럼 자주 필요한데 목록에 없는 일들이 있었죠. 최종 연산 쪽에는 `Collector`로 나만의 모으기를 만들 수 있었는데(11-13), 중간 연산 쪽에는 그런 입구가 없었어요.
> **이 노트**는 자바 24에 정식으로 들어온 그 입구, **`Gatherer`** 와 `Stream.gather`를 다뤄요. 먼저 JDK가 미리 만들어 둔 다섯 개(`windowFixed`·`windowSliding`·`fold`·`scan`·`mapConcurrent`)를 써 보고, `Gatherer`가 `Collector`처럼 **초기화·통합·결합·마무리** 네 함수로 이뤄진 구조를 봐요. 그리고 직접 세 개를 만들어요. 키 기준 중복 제거, 조건이 거짓이 된 원소까지 포함하는 `takeWhile`, 연속 중복 제거. 단락(일찍 멈추기)과 병렬에서의 동작, `gather`끼리의 자동 합치기까지 확인해요.
> **다음**은 스트림과 함께 들어온 또 하나의 도구, `Optional`이에요: [[11-17_Optional_제대로_쓰기|11-17 Optional 제대로 쓰기]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · 버전 ☕24+

## 1. 한 문장으로, 그리고 비유

> **`Gatherer`는 "상태 그릇 만들기(초기화) · 원소 하나를 받아 0개 이상을 다음으로 내보내기(통합) · 병렬 조각의 그릇 합치기(결합) · 끝에 남은 것 내보내기(마무리)"를 묶은 '나만의 중간 연산'이고, `stream.gather(gatherer)`로 파이프라인 중간에 꽂아요. `Collector`가 최종 연산의 확장점이라면 `Gatherer`는 중간 연산의 확장점이에요.**

> [!tip] 🏭 자바 공장 비유 — 직접 설계해 끼우는 스테이션
> 지금까지는 공장에서 파는 스테이션(`filter`·`map`·`limit`…)만 라인에 끼울 수 있었어요. `Gatherer`는 **빈 스테이션 틀**이에요. 틀에는 "작업대에 놓을 바구니(상태)", "부품이 오면 할 일(통합: 바구니에 넣거나, 여러 개를 내보내거나, 라인을 멈추거나)", "작업자가 여럿일 때 바구니 합치는 법(결합)", "라인이 끝날 때 바구니에 남은 부품 처리법(마무리)"을 적는 칸이 있어요. "3개씩 상자에 담아 내보내기" 스테이션이라면, 바구니에 부품을 모으다 3개가 되면 상자째 내보내고, 라인이 끝날 때 바구니에 남은 1~2개도 상자에 담아 내보내면 돼요.
>
> **비유가 깨지는 지점**: 바구니(상태)가 있는 스테이션을 여러 작업자가 동시에 쓰려면 "바구니 합치는 법"이 반드시 맞아야 해요. 합칠 방법이 없으면 그 스테이션은 **혼자만** 일해요(`ofSequential`, 5절).

## 2. 미리 만들어 둔 다섯 개 — `Gatherers`

`java.util.stream.Gatherers`에 자주 쓰는 다섯 개가 있어요(실습 ①~④).

```java
Stream.of(1, 2, 3, 4, 5, 6, 7, 8).gather(Gatherers.windowFixed(3)).toList();
// ① [[1, 2, 3], [4, 5, 6], [7, 8]]                       — 고정 크기로 묶기, 마지막은 모자랄 수 있음

sales.stream().gather(Gatherers.windowSliding(3)).toList();
// ② [[10, 20, 30], [20, 30, 40], [30, 40, 50], [40, 50, 60]]   — 한 칸씩 미끄러지는 창
//    → .map(평균) 하면 3일 이동 평균 [20.0, 30.0, 40.0, 50.0]

Stream.of(1, 2, 3, 4).gather(Gatherers.fold(() -> 0, Integer::sum)).toList();   // ③ [10]           — 전부 접어 하나
Stream.of(1, 2, 3, 4).gather(Gatherers.scan(() -> 0, Integer::sum)).toList();   //    [1, 3, 6, 10]  — 접는 중간값을 모두
```

| `Gatherers.` | 하는 일 | 예전에는 |
|---|---|---|
| `windowFixed(n)` | n개씩 묶어 `List`로 | 리스트면 `subList` 인덱스 계산(⑩), 무한 스트림은 불가 |
| `windowSliding(n)` | 한 칸씩 미끄러지는 n개짜리 창 | 반복문으로 직접 |
| `fold(초기값, 접기)` | 전부 접어 원소 **하나**를 내보냄 | `reduce`(최종 연산이라 뒤에 연산을 못 이음) |
| `scan(초기값, 접기)` | 접는 **중간값마다** 내보냄(누적 합) | 반복문, 또는 바깥 상태(11-04) |
| `mapConcurrent(최대 동시 수, f)` | `f`를 가상 스레드로 동시에, **순서는 유지** | `CompletableFuture` 모아 `join` |

`fold`는 `reduce`와 같은 일을 하지만 **중간 연산**이라는 점이 달라요. 접은 결과 하나를 스트림으로 내보내니 뒤에 `map`·`flatMap`을 더 이을 수 있어요. `scan`은 "지금까지의 최댓값", "누적 잔고"처럼 앞 원소들에 기대는 값을 원소마다 내고 싶을 때 써요(퀴즈 1).

**`mapConcurrent`** 는 특히 쓸모가 커요. 11-15에서 "기다리는 일을 병렬 스트림에 넣지 말라"고 했는데, 이게 그 기다리는 일을 위한 도구예요(실습 ④).

```text
④ mapConcurrent(4) 200 ms짜리 8개: 421 ms · 결과 순서 [0:가상, 1:가상, 2:가상, 3:가상, 4:가상, 5:가상, 6:가상, 7:가상]
```

원소마다 **가상 스레드**(14-15)를 하나씩 띄워 최대 4개를 동시에 돌렸어요. 8개 × 200 ms가 두 바퀴(약 400 ms)에 끝났고, 결과는 **원래 순서 그대로**예요. 공용 `ForkJoinPool`을 쓰지 않으니 다른 병렬 작업을 막지 않고, 순차 스트림 안에서도 동작해요. 동시 수 제한이 있어서 외부 API에 한꺼번에 수천 개 요청을 퍼붓지 않게 조절할 수도 있어요.

**핵심 정리** — `Gatherers`: `windowFixed`(n개씩)·`windowSliding`(미끄러지는 창)·`fold`(하나로, 중간 연산판 `reduce`)·`scan`(누적 중간값)·`mapConcurrent`(가상 스레드로 동시에, 순서 유지, 동시 수 제한). 기다리는 일의 동시 처리는 `mapConcurrent`.

## 3. `Gatherer`의 구조 — 네 함수와 `Downstream`

`Gatherer<T, A, R>`는 `T`를 받아 `R`을 내보내고, 상태 타입이 `A`예요. `Collector`(11-13)와 나란히 놓으면 이래요.

| 함수 | `Gatherer` | `Collector` |
|---|---|---|
| 초기화 | `initializer()` — 상태 그릇 만들기 | `supplier()` — 빈 그릇 |
| 원소마다 | **`integrator()`** — 원소를 받아 0개 이상을 **다음으로 밀어 넣고**, 계속할지 `boolean`으로 답함 | `accumulator()` — 그릇에 넣기 |
| 병렬 합치기 | `combiner()` — 상태 둘 합치기(없으면 순차 전용) | `combiner()` |
| 끝 | `finisher()` — 남은 상태로 마지막 원소들을 밀어 넣기 | `finisher()` — 그릇을 결과로 |

차이의 핵심은 **`Downstream`**(다음 단계)이에요. `Collector`는 끝에 결과 하나를 돌려주지만, `Gatherer`의 통합 함수는 받은 `downstream`에 `push(원소)`로 **언제든, 몇 개든** 내보낼 수 있어요. 0개면 거르기, 1개면 바꾸기, 여러 개면 펴기, 모았다가 나중에 내보내면 묶기예요. `filter`·`map`·`flatMap`·`limit`이 모두 `Gatherer`로 표현될 만큼 넓은 틀이에요.

통합 함수의 반환값 `boolean`은 "**더 받을래?**"예요. `false`를 돌려주면 그 뒤로 원소를 보내지 말라는 뜻이라 **단락**이 돼요(11-12의 `cancellationRequested`로 이어져요). `downstream.push`도 `boolean`을 돌려주는데, 뒤 단계가 더 이상 원하지 않으면 `false`예요. 그래서 대부분의 통합 함수는 `return downstream.push(x);`로 끝나요.

**핵심 정리** — `Gatherer` = 초기화·**통합**·결합·마무리. 통합은 `downstream.push`로 0~n개를 언제든 내보내고, `false`를 돌려주면 단락. `Collector`가 "모아서 하나", `Gatherer`는 "받으며 흘려보내기".

## 4. 직접 만들기 — 세 가지 예

**① 키 기준 중복 제거**(11-10의 `distinctBy`를 제대로). 상태는 "본 키 집합"이에요(실습 ⑤).

```java
static <T, K> Gatherer<T, ?, T> distinctBy(Function<? super T, ? extends K> key) {
    return Gatherer.ofSequential(
            HashSet<K>::new,                                         // 초기화: 본 키 집합
            Gatherer.Integrator.ofGreedy((seen, t, down) -> {        // 통합
                if (seen.add(key.apply(t))) return down.push(t);     // 처음 본 키면 내보냄
                return true;                                         // 아니면 버리고 계속
            }));
}
// ⑤ 길이 기준 첫 단어만 [a, bb, eee]
```

11-10에서는 `filter`에 상태 있는 람다를 넣는 요령이었는데, 그 람다는 "순차에서만 안전"이라는 약속을 코드 밖에 적어야 했어요. `Gatherer.ofSequential`은 **"이 연산은 순차 전용"을 타입으로 선언**해서, 병렬 스트림에서도 이 단계만은 한 스레드로 안전하게 돌아요(5절).

**② 조건이 거짓이 된 원소까지 포함해 멈추기**. 표준 `takeWhile`은 조건이 거짓인 첫 원소를 **빼고** 멈춰요. "50을 넘는 첫 값까지 포함"이 필요하면(실습 ⑥),

```java
static <T> Gatherer<T, ?, T> takeWhileInclusive(Predicate<? super T> p) {
    return Gatherer.ofSequential(Gatherer.Integrator.of((Void unused, T t, Gatherer.Downstream<? super T> down) -> {
        boolean more = down.push(t);         // 일단 내보내고
        return more && p.test(t);            // 조건이 거짓이면 false → 그만 받기
    }));
}
// ⑥ takeWhileInclusive(<50) [1, 2, 4, 8, 16, 32, 64] — 무한 스트림에서 만든 원소 7개 · 표준 takeWhile(<50) [1, 2, 4, 8, 16, 32]
```

무한 스트림(`Stream.iterate`)에서도 원소를 7개만 만들고 멈췄어요. 통합 함수가 `false`를 돌려주는 순간 소스까지 멈추는 단락이 제대로 동작한 거예요. 단락할 수 있는 통합 함수는 `Integrator.of`로, **절대 먼저 멈추지 않는** 통합 함수는 `Integrator.ofGreedy`로 만들어요. "탐욕스럽다(greedy)"는 표시를 해 두면 스트림이 단락 확인을 생략하고 더 빠른 경로(11-12의 `forEachRemaining`)를 쓸 수 있어요(🔬).

**③ 연속된 같은 값은 하나로**. `distinct()`는 전체에서 중복을 지우지만, 로그나 센서 값에서는 "**바로 앞과 같으면**" 지우고 싶을 때가 많아요(실습 ⑦).

```java
static <T> Gatherer<T, ?, T> dedupeConsecutive() {
    class Last { T value; boolean has; }
    return Gatherer.ofSequential(Last::new, Gatherer.Integrator.ofGreedy((last, t, down) -> {
        if (last.has && Objects.equals(last.value, t)) return true;   // 앞과 같으면 버림
        last.value = t; last.has = true;
        return down.push(t);
    }));
}
// ⑦ 연속 중복 제거 [1, 2, 3, 1] · distinct()는 [1, 2, 3]
```

이런 "앞 원소를 기억해야 하는" 연산이 바로 기존 중간 연산으로는 쓸 수 없던 일이에요. 바깥 변수에 앞 값을 저장하는 람다(11-04가 막은 바로 그것)를 쓰지 않고도, 상태를 연산 **안에** 가둘 수 있게 됐어요.

> [!warning] ⚠️ 함정: 상태는 반드시 `initializer` 안에서 만드세요
> `Gatherer`를 만드는 메서드에서 `Set<K> seen = new HashSet<>();`을 만든 뒤 통합 함수가 그걸 캡처하게 쓰면, **같은 `Gatherer` 객체를 두 번 쓸 때** 앞의 상태가 남아 있어요. 상수(`static final`)로 저장해 여러 스트림이 함께 쓰면 상태가 섞이고, 병렬에서는 경쟁 조건까지 생겨요. 상태는 `initializer`(`HashSet::new`)로 **실행할 때마다 새로** 만들어지게 하세요. 그래야 `Gatherer` 객체 하나를 안전하게 재사용할 수 있어요. `Collector`의 공급자와 같은 원칙이에요.

> [!example]- 🔮 예측해 보기: 먼저 멈춘 `Gatherer`도 마무리를 할까? (클릭해서 정답 확인)
> ```java
> Gatherer<Integer, int[], Integer> sumUntil10 = Gatherer.ofSequential(
>         () -> new int[1],                                                   // 초기화: 합계
>         Gatherer.Integrator.of((sum, x, down) -> { sum[0] += x; return sum[0] < 10; }),   // 10이 되면 false
>         (sum, down) -> down.push(sum[0]));                                  // 마무리: 합계 내보내기
> System.out.println(Stream.iterate(1, x -> x + 1).gather(sumUntil10).toList());
> ```
> **정답**: `[10]`
> **해설**: 통합 함수가 `false`를 돌려주는 건 "원소를 그만 받겠다"는 뜻이지 "끝났으니 버려라"가 아니에요. 단락해도 **마무리 함수는 꼭 한 번** 불려요. 그래서 1 + 2 + 3 + 4 = 10에서 멈추고, 마무리가 합계 하나를 내보냈어요. 무한 스트림인데도 끝난 건 단락 덕분이에요.
> **흔한 오해**: "중간에 멈추면 결과가 비거나, 무한 스트림이라 안 끝난다." 멈춤과 마무리는 따로 정하는 함수예요.
> **더 생각해 보기**: 통합 함수는 `down.push`를 한 번도 부르지 않았어요. "다 모은 뒤 마지막에 내보내기"는 이렇게 마무리에서 하고, "그때그때 내보내기"는 통합에서 해요. 미리 만들어 둔 `fold`와 `scan`의 차이가 바로 이거예요.

**핵심 정리** — 상태가 있고 순차 전용이면 `Gatherer.ofSequential(초기화, 통합)`. 먼저 멈출 수 있으면 `Integrator.of`(반환 `false` = 단락), 절대 안 멈추면 `Integrator.ofGreedy`. 상태는 `initializer`에서 새로 — 그래야 재사용·병렬에 안전하다.

## 5. 병렬과 합치기

`Gatherer`도 병렬 스트림에서 돌 수 있어요. 갈림길은 **결합 함수가 있느냐**예요(실습 ⑨).

```text
⑨ 병렬 + Gatherer.of(결합 가능) 일한 스레드 2개(결과 200000) · 병렬 + ofSequential 일한 스레드 1개(결과 1000)
```

- **`Gatherer.of(…)`**: 상태가 없거나(`Void`), 결합 함수를 준 `Gatherer`는 병렬로 조각마다 돌고 결합돼요. 일한 스레드가 둘이었어요.
- **`Gatherer.ofSequential(…)`**: 결합 함수가 없다고 선언한 것이라, 병렬 스트림 안에서도 **이 단계는 한 스레드로** 순서대로 처리돼요. 일한 스레드가 하나였고, 결과(중복 제거된 1000개)는 맞았어요. 앞뒤의 다른 단계는 여전히 병렬일 수 있어요.

그리고 `Gatherer`끼리는 `andThen`으로 이어 하나로 만들 수 있어요(실습 ⑧).

```java
Gatherers.<Integer>windowFixed(2).andThen(Gatherer.of((Void s, List<Integer> w, Gatherer.Downstream<? super List<Integer>> d) -> d.push(w.reversed())));
// ⑧ windowFixed(2).andThen(뒤집기) [[2, 1], [4, 3], [5]]
```

사실 `stream.gather(a).gather(b)`처럼 연달아 쓰면 JDK가 **알아서** `a.andThen(b)` 하나로 합쳐요(🔬). 그래서 작은 `Gatherer`를 여러 개 이어 써도 단계 객체가 늘지 않아요.

**핵심 정리** — `Gatherer.of`(상태 없음 또는 결합 함수 있음)는 병렬로, `ofSequential`은 병렬 스트림 안에서도 그 단계만 순차로. `andThen`으로 이어 붙이고, 연달은 `gather`는 JDK가 자동으로 하나로 합친다.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `stream.gather(gatherer)` = 나만의 **중간** 연산(자바 24 정식, JEP 485). `Collector`의 중간 연산판
> 2. 미리 만든 것: `windowFixed`·`windowSliding`·`fold`·`scan`·`mapConcurrent`
> 3. `mapConcurrent(n, f)`: 가상 스레드로 최대 n개 동시, 순서 유지 — 기다리는 일에
> 4. 구조: 초기화(상태) · 통합(`downstream.push`로 0~n개, `false` 반환 = 단락) · 결합 · 마무리
> 5. 순차 전용 상태 연산은 `ofSequential`, 절대 안 멈추면 `Integrator.ofGreedy`
> 6. 상태는 `initializer`에서 새로 — 바깥 변수 캡처 금지
> 7. `andThen`으로 잇기, 연달은 `gather`는 자동으로 합쳐짐

## 7. ✅ 스스로 설명해 보기

- [ ] `Gatherer`와 `Collector`의 공통점과 차이점을 네 함수로 설명할 수 있다
- [ ] `fold`와 `reduce`, `scan`과 `fold`의 차이를 예로 말할 수 있다
- [ ] `mapConcurrent`가 병렬 스트림보다 기다리는 일에 맞는 이유를 말할 수 있다
- [ ] 통합 함수가 `false`를 돌려주면 무슨 일이 일어나는지 말할 수 있다
- [ ] `Integrator.of`와 `ofGreedy`, `Gatherer.of`와 `ofSequential`을 언제 쓰는지 말할 수 있다
- [ ] 연속 중복 제거를 `Gatherer`로 직접 쓸 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> System.out.println(Stream.of(3, 1, 4, 1, 5).gather(Gatherers.scan(() -> 0, Math::max)).toList());
> ```
> **정답**: `[3, 3, 4, 4, 5]`
> **해설**: `scan`은 접는 중간값을 원소마다 내보내요. 접기가 `Math::max`라 "지금까지 본 값 중 최댓값"이 차례로 나와요. `max(0,3)=3`, `max(3,1)=3`, `max(3,4)=4`, `max(4,1)=4`, `max(4,5)=5`. 같은 걸 `fold`로 하면 마지막 값 하나 `[5]`만 나와요.

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> System.out.println(Stream.of(1, 2, 3).gather(Gatherers.windowSliding(5)).toList()
>         + " " + Stream.<Integer>empty().gather(Gatherers.windowSliding(5)).toList());
> ```
> **정답**: `[[1, 2, 3]] []`
> **해설**: 원소 수가 창 크기보다 작으면 `windowSliding`은 **원소 전부를 담은 창 하나**를 내보내요. 빈 스트림이면 창을 하나도 내보내지 않아요. 둘 다 Javadoc에 적힌 규칙이에요. "창이 꽉 찬 경우만" 원한다면 뒤에 `.filter(w -> w.size() == 5)`를 붙이세요.

> [!success] ➡️ 다음 노트
> [[11-17_Optional_제대로_쓰기|11-17 Optional 제대로 쓰기]] — `findFirst`·`max`·`average`가 돌려주던 `Optional`이에요. `orElse`와 `orElseGet`의 결정적 차이, `map`·`flatMap`·`filter`로 이어 쓰기, 그리고 필드·매개변수·컬렉션에 `Optional`을 쓰면 안 되는 이유까지 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`GathererOp`, 탐욕 표시와 플래그, 연달은 `gather`의 합치기와 `gather`+`collect` 합치기, `mapConcurrent`의 구현) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/11-16/` (`GatherDemo.java`, 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/11-16
> javac -d out GatherDemo.java && java -cp out GatherDemo               # ①~⑩ (④의 시간은 실행마다 조금 달라요)
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz         # 퀴즈 1·2
> ```
> **변형 과제**
> 1. `windowFixed`를 `Gatherer.ofSequential`로 직접 만들어 보세요. 상태는 `ArrayList`, 통합에서 n개가 차면 `push`, **마무리**에서 남은 원소를 `push`하는 게 핵심이에요.
> 2. ④의 `mapConcurrent(4, …)`에서 3번째 원소만 예외를 던지게 해 보세요. 예외는 언제, 어떤 타입으로 나오나요? 나머지 작업은 어떻게 되나요?
> 3. ⑥의 `takeWhileInclusive`를 `Integrator.ofGreedy`로 바꾸면 컴파일은 될까요? 실행하면 무한 스트림에서 어떻게 될까요? (탐욕 표시는 "약속"이에요.)

### 🔬 내부 동작

#### `GathererOp` — 단계 객체 하나

`stream.gather(g)`는 11-12에서 본 단계 객체처럼 `GathererOp`라는 단계 하나를 붙여요. 이 단계는 실행 때 `Sink`를 만들면서 `initializer`로 상태를 만들고, `accept(원소)`마다 `integrator.integrate(상태, 원소, downstream)`을 부르고, `end()`에서 `finisher`를 불러요. 여기서 `downstream`은 다음 단계의 `Sink`를 감싼 객체라, `push(x)`가 곧 다음 Sink의 `accept(x)`예요. 플래그는 `NOT_SORTED | NOT_DISTINCT | NOT_SIZED`가 기본이에요. 원소를 몇 개 내보낼지 모르니 크기 정보를 지우는 거예요.

#### 탐욕 표시와 플래그

`GathererOp`는 통합 함수가 `Integrator.Greedy`인지 보고 플래그를 골라요(`opFlagsFor`). 탐욕이 아니면 `SHORT_CIRCUIT` 플래그를 켜서, 파이프라인 전체가 11-12의 "하나씩 넘기고 매번 취소를 묻는" 경로로 돌아요. 탐욕이면 이 플래그를 켜지 않아, 다른 단락 연산이 없으면 `forEachRemaining` 한 번으로 쏟는 빠른 경로를 쓸 수 있어요. 그래서 절대 먼저 멈추지 않는 `Gatherer`에 `ofGreedy`를 쓰는 건 성능을 위한 **약속**이에요. 반대로 먼저 멈출 수 있는데 `ofGreedy`라고 거짓 표시를 하면, 무한 스트림에서 멈출 기회를 잃을 수 있어요(변형 과제 3).

#### 연달은 `gather`와 `gather`+`collect`의 합치기

JDK 25의 `GathererOp.of`는 앞 단계도 `GathererOp`면 새 단계를 만들지 않고 `앞.gatherer.andThen(새 gatherer)`로 **하나로 합쳐요**(소스 주석: "we can fuse them into one"). 그리고 `gather` 바로 뒤에 `collect`가 오면 둘을 함께 실행해요. 상태 있는 연산은 병렬에서 앞 단계를 다 끝내야 다음으로 갈 수 있는데(11-15 🔬), `gather` 결과를 **곧바로 컬렉터 그릇에 넣도록** 합쳐서 그 장벽을 피하는 거예요. 소스 주석은 이 합치기가 "병렬에서 특히 이득"이라고 설명해요.

#### `mapConcurrent`의 구현

`mapConcurrent`는 순차 전용 `Gatherer`예요. 원소가 오면 `FutureTask`를 감싼 작업을 만들어 `Thread.ofVirtual().unstarted(…)`로 **가상 스레드에서 시작**하고, 작업들을 만든 순서대로 `ArrayDeque`에 넣어 둬요. 진행 중인 작업이 최대 동시 수에 닿으면 가장 앞의 작업이 끝나기를 기다려 그 결과를 `push`해요. 앞에서부터 결과를 꺼내니 **순서가 지켜지고**, 뒤 작업이 먼저 끝나도 앞 작업을 기다려요. 함수가 예외로 끝난 작업의 결과를 내보낼 차례가 되면 그 예외를 `RuntimeException`으로 다시 던지고 남은 작업을 취소해요. 뒤 단계가 더 원하지 않으면(`push`가 `false`) 진행 중인 작업을 최선을 다해 취소해요(Javadoc).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 22 | Stream Gatherers 미리보기(`--enable-preview`) | JEP 461 |
| 23 | 두 번째 미리보기(변경 없이 피드백 수집) | JEP 473 |
| 24 | 정식: `Stream.gather`, `Gatherer`, `Gatherers`(`windowFixed`·`windowSliding`·`fold`·`scan`·`mapConcurrent`) | JEP 485 |

### 🔁 다른 언어로 치면

- **Kotlin**: 컬렉션·`Sequence`에 `windowed(size, step, partialWindows)`·`chunked(n)`·`runningFold`·`runningReduce`(=`scan`)·`zipWithNext`가 기본으로 있어요. 자바는 이걸 `Gatherers`로 일부 따라잡았고, 나머지는 직접 만들어요.
- **Scala**: `grouped(n)`(=`windowFixed`), `sliding(n)`(=`windowSliding`), `scanLeft`(=`scan`)가 표준이에요.
- **Rust**: `chunks`·`windows`(슬라이스), 반복자의 `scan`·`take_while`·`map_while`, 그리고 `itertools` 크레이트의 `dedup`(=연속 중복 제거)·`tuple_windows`가 있어요.
- **Python**: `itertools.batched(n)`(3.12, =`windowFixed`), `itertools.accumulate`(=`scan`), `itertools.groupby`로 연속 중복 제거, `pairwise`(3.10)가 있어요. 제너레이터 함수로 어떤 중간 연산이든 쉽게 만들 수 있는 게 강점이에요.
- **C# LINQ**: `Chunk(n)`(.NET 6, =`windowFixed`)이 있고, `scan`에 해당하는 표준 연산은 없어서 직접 `yield return`으로 만들어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`Gatherer`는 최종 연산이다"
> **사실**: `gather`는 **중간** 연산이에요. 스트림을 돌려주니 뒤에 `map`·`filter`·`collect`를 더 이을 수 있어요. 최종 연산의 확장점은 `Collector`예요.

> [!bug] 🙅 흔한 오해: "`mapConcurrent`는 병렬 스트림처럼 공용 풀을 쓴다"
> **사실**: 원소마다 **가상 스레드**를 띄우고 공용 `ForkJoinPool`은 쓰지 않아요. 순차 스트림에서도 동작하고, 결과 순서도 지켜요(④).

> [!bug] 🙅 흔한 오해: "상태 있는 `Gatherer`는 병렬 스트림에서 틀린다"
> **사실**: `ofSequential`로 만들면 그 단계는 병렬 스트림 안에서도 순차로 돌아서 맞아요(⑨). 틀리는 건 상태를 바깥 변수에 두거나, 결합 함수를 잘못 만든 경우예요.

### 🏭 20년차 실무 노트

- **팀 공용 `Gatherer` 유틸을 만드세요.** `distinctBy`, `dedupeConsecutive`, `takeWhileInclusive`, `batch(n)` 같은 건 프로젝트마다 반복해서 필요해요. 바깥 상태를 쓰는 람다 요령 대신 테스트된 `Gatherer` 하나를 공유하면, "병렬에서 깨지는 상태 람다" 문제가 코드베이스에서 사라져요.
- **대량 외부 호출은 `mapConcurrent`로 흐름 제어.** `ids.stream().gather(Gatherers.mapConcurrent(16, api::fetch)).toList()`는 동시 16개로 제한된 호출을 순서대로 모아 줘요. 병렬 스트림(공용 풀 고갈, 11-15 🔥)이나 제한 없는 `CompletableFuture` 폭주보다 안전해요. 단, 예외가 하나 나면 전체가 그 예외로 끝나니 개별 실패를 견뎌야 하면 함수 안에서 결과 객체로 감싸세요.
- **배치 처리의 "n개씩 묶어 저장"은 `windowFixed`.** `rows.stream().gather(Gatherers.windowFixed(500)).forEach(repo::saveAll)`처럼 쓰면 마지막 모자란 묶음까지 자동으로 처리돼요. 묶음 크기만큼 메모리를 미리 잡으니(Javadoc의 API Note) 너무 큰 n은 피하세요.

> [!danger] 🔥 실무 사고 — "어제 처리한 데이터가 오늘 결과에 섞였어요"
> **증상**: 매일 도는 정산 배치가 첫날은 맞았는데, 둘째 날부터 일부 거래가 결과에서 **빠지기** 시작했어요. 재시작하면 다시 첫 번째 실행만 맞았어요.
> **원인**: 거래 ID 기준 중복 제거 `Gatherer`를 공용 상수로 만들면서 상태를 `initializer`가 아니라 **바깥에서 한 번** 만들어 캡처했어요(`static final Set<String> SEEN = new HashSet<>(); static final Gatherer<Tx, ?, Tx> DEDUP = Gatherer.of((Void v, Tx t, …) -> SEEN.add(t.id()) ? d.push(t) : true);`). 첫 실행이 본 ID가 `SEEN`에 그대로 남아, 다음 날 같은 ID 형식(날짜 없는 일련번호)의 거래를 "이미 봤다"며 버렸어요. 게다가 `Gatherer.of`라 병렬 스트림에서는 `HashSet` 경쟁까지 있었어요.
> **해결**: `Gatherer.ofSequential(HashSet::new, (seen, t, d) -> …)`로 상태를 실행마다 새로 만들게 바꿨어요. 재사용되는 `Gatherer`·`Collector` 상수는 리뷰에서 "상태가 공급자 안에서 만들어지는가"를 확인하는 항목에 넣었어요.
> **교훈**: `Gatherer` 객체는 **설계도**이고 상태는 **실행할 때마다** 새로 만들어져야 해요. 설계도에 상태를 박아 두면 실행끼리 섞여요(4절 ⚠️).

### 🎤 면접 포인트

> [!question]- Q. 자바 24의 Stream Gatherers는 무엇이고, 기존 중간 연산과 무엇이 다른가요?
> **답변 뼈대**: Gatherer는 사용자가 직접 정의하는 중간 연산으로, `stream.gather(gatherer)`로 파이프라인에 넣습니다. 상태를 만드는 초기화 함수, 원소를 받아 다음 단계로 0개 이상을 내보내고 계속할지를 boolean으로 답하는 통합 함수, 병렬 조각의 상태를 합치는 결합 함수, 끝에 남은 상태를 처리하는 마무리 함수로 이뤄져 있어 `Collector`의 중간 연산판이라고 볼 수 있습니다. 기존에는 앞 원소를 기억해야 하는 묶기·슬라이딩 창·누적·연속 중복 제거 같은 연산을 바깥 상태를 쓰는 람다로 흉내 내야 했는데, 이제 상태를 연산 안에 가두고 순차 전용인지 병렬 가능한지를 명시할 수 있습니다. JDK는 `windowFixed`·`windowSliding`·`fold`·`scan`·`mapConcurrent`를 기본 제공하고, 특히 `mapConcurrent`는 가상 스레드로 동시 수를 제한해 실행하면서 순서를 유지해 I/O 작업에 유용합니다.
> **꼬리 질문** → "통합 함수가 `false`를 돌려주면?" → 더 이상 원소를 받지 않겠다는 뜻이라 스트림이 단락돼 소스에서 원소를 더 꺼내지 않습니다. 절대 먼저 멈추지 않는 통합 함수는 `Integrator.ofGreedy`로 표시해 단락 확인 비용을 줄일 수 있습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `GatherDemo.java`(①~⑩, ④ 약 421 ms·가상 스레드·순서 유지, ⑥ 무한 스트림에서 7개만 생성, ⑨ `of` 2개 스레드 / `ofSequential` 1개 스레드), 퀴즈 1(`[3, 3, 4, 4, 5]`), 퀴즈 2(`[[1, 2, 3]] []`)
- JDK 25 소스: `java/util/stream/Gatherer.java`(`Integrator.of`·`ofGreedy`, `Downstream.push`·`isRejecting`, `of`의 상태 없는 결합자 vs `defaultCombiner`="must only be evaluated sequentially"), `Gatherers.java`(`windowFixed`·`windowSliding` 규칙, `mapConcurrent`의 `Thread.ofVirtual()`·`ArrayDeque`·예외/취소 Javadoc), `GathererOp.java`(`opFlagsFor`, 연달은 `gather`의 `andThen` 합치기, `gather`+`collect` 합치기)
- JEP 461·473·485(Stream Gatherers)
