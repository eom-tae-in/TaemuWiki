---
id: "14-14"
title: Fork/Join과 작업 훔치기
part: "[[14-00_동시성_심화_지도]]"
level: 3
since: "7"
checked_jdk: 25
status: review
prereq: ["[[14-02_Executor와_ExecutorService]]", "[[03-16_재귀와_호출_스택]]", "[[11-15_병렬_스트림]]"]
aliases: [Fork/Join, ForkJoinPool, 포크 조인, 작업 훔치기, work stealing, RecursiveTask, RecursiveAction, CountedCompleter, ForkJoinTask, fork, join, invokeAll, 분할 정복, divide and conquer, commonPool, 공용 풀, ManagedBlocker, managedBlock, 문턱값, threshold, WorkQueue, 덱]
tags: [java/concurrency, level/3, interview]
---

# 14-14. Fork/Join과 작업 훔치기 — 쪼개고, 나누고, 훔치기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `ThreadPoolExecutor`는 모든 일꾼이 큐 하나에서 일을 꺼냈어요(14-03). 박자를 맞추는 도구도 봤죠(14-13).
> **이 노트**는 큰 계산을 반으로, 또 반으로 쪼개 코어들에 나눠 주는 `ForkJoinPool`이에요. 일꾼마다 자기 덱(양쪽 끝 큐)이 있고, 일이 떨어진 일꾼은 **남의 덱에서 일을 훔쳐** 와요. 5천만 개의 합을 2코어에서 쪼개자 96 ms가 51 ms가 됐지만, 너무 잘게(작업 104만 개) 쪼개면 95 ms로 이득이 사라졌어요. 크기가 고르지 않은 일 64개는 반씩 미리 나눠 주면 450 ms, 훔치기로는 이론 최적(256 ms)에 가까운 265 ms였고, 그동안 훔친 횟수는 단 2번이었어요.
> **다음**은 스레드 자체를 아주 싸게 만든 자바 21의 답이에요: [[14-15_가상_스레드|14-15 가상 스레드]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · 🎬 애니메이션

## 1. 한 문장으로, 그리고 비유

> **Fork/Join은 큰 일을 문턱값보다 작아질 때까지 재귀적으로 쪼개(fork) 여러 일꾼이 나눠 하고 결과를 합치는(join) 분할 정복 프레임워크예요. `ForkJoinPool`의 일꾼마다 자기 덱이 있어 쪼갠 일을 덱 위쪽에 쌓고 위쪽에서 꺼내며, 할 일이 없는 일꾼은 다른 일꾼 덱의 아래쪽에서 가장 오래된(가장 큰) 일을 훔쳐 와 일을 저절로 고르게 나눠요.**

> [!tip] 🏭 자바 공장 비유 — 서류 더미를 나눠 처리하는 사무실
> 1만 장짜리 서류 검토를 맡은 팀장이 있어요. 팀장은 더미를 반으로 나눠 한쪽을 **자기 책상의 서류함**에 넣고(fork), 다른 쪽을 또 반으로 나눠요. 100장 이하가 되면 직접 검토해요. 서류함에는 일찍 나눈 큰 묶음이 아래에, 방금 나눈 작은 묶음이 위에 쌓여요. 팀장은 늘 맨 위의 작은 묶음부터 처리해요.
> 옆자리 직원이 할 일이 없으면? 팀장 서류함의 **맨 아래**에서 가장 큰 묶음을 몰래 가져가요(훔치기). 큰 묶음이라 한 번 가져가면 한참 바빠요. 팀장은 위에서, 직원은 아래에서 꺼내니 둘이 손이 부딪칠 일도 거의 없어요.
>
> **비유가 깨지는 지점**: 사무실 직원은 서류가 안 오면 커피를 마시러 가도 되지만, `ForkJoinPool`의 일꾼 수는 코어 수만큼만 있어요. 일꾼 하나가 전화를 기다리며(I/O, `sleep`) 서 있으면 그 자리는 통째로 놀아요. 그래서 Fork/Join에는 **막히지 않는 계산**만 넣어야 해요(6절).

## 2. 그림으로 먼저

🎬 그림으로 먼저 봐요.

![[14-14_fj.svg]]

> [!note] 🎬 장면 해설
> ① 문턱값보다 크면 반으로, 작으면 직접 계산하고 결과를 위로 합쳐요.
> ② 일꾼마다 자기 덱이 있어서, 쪼갠 일은 위(top)에 넣고 위에서 꺼내요(LIFO).
> ③ 덱이 빈 일꾼은 남의 덱 아래(base)에서 가장 오래된 일을 훔쳐 와 다시 쪼개요.
> ④ 주인과 도둑이 반대쪽 끝을 쓰니 덜 부딪치고, 오래된 일이 커서 몇 번만 훔쳐도 고르게 나뉘어요.
> ⑤ `join()`은 그냥 쉬지 않고, 기다리는 동안 남은 일을 거들어요.
> ⑥ 크기가 고르지 않은 일에서 고정 분할은 450 ms, 훔치기는 265 ms였어요.
> ⑦ 공용 풀은 코어 수 − 1개 일꾼이라, 막히는 일은 `managedBlock`으로 알려 보충 일꾼을 받아야 해요.

## 3. `RecursiveTask` — 쪼개고 합치기

```java
final class Sum extends RecursiveTask<Long> {          // 결과가 있으면 RecursiveTask, 없으면 RecursiveAction
    final long[] arr; final int lo, hi;
    static final int THRESHOLD = 10_000;

    @Override protected Long compute() {
        if (hi - lo <= THRESHOLD) {                     // 1. 충분히 작으면 직접
            long s = 0;
            for (int i = lo; i < hi; i++) s += arr[i];
            return s;
        }
        int mid = (lo + hi) >>> 1;                      // 2. 아니면 반으로
        Sum left = new Sum(arr, lo, mid), right = new Sum(arr, mid, hi);
        left.fork();                                    // 왼쪽은 내 덱에 (남이 훔쳐 갈 수 있게)
        long r = right.compute();                       // 오른쪽은 내가 바로
        return left.join() + r;                         // 3. 합치기
    }
}
long total = ForkJoinPool.commonPool().invoke(new Sum(arr, 0, arr.length));
```

`fork()`는 일을 현재 일꾼의 덱에 넣고 바로 돌아와요. `join()`은 그 일의 결과를 기다려요. `invoke()`는 풀에 맡기고 결과를 받을 때까지 기다리는 입구예요.

#### 문턱값이 성패를 정해요

5천만 개의 (x² mod 7)을 더했어요(실습 ①, 일꾼 2명, 3번 중 가장 빠른 값).

| 방법 | 시간 | 만들어진 작업 수 |
|---|---|---|
| 순차 `for` 문 | 96 ms | — |
| 문턱값 100 | **95 ms** | 1,048,575 |
| 문턱값 1,000 | 61 ms | 131,071 |
| 문턱값 10,000 | 51 ms | 16,383 |
| 문턱값 100,000 | 52 ms | 1,023 |
| 문턱값 1,000,000 | 51 ms | 127 |
| 문턱값 25,000,000 (반으로 한 번) | 49 ms | 3 |
| `Arrays.stream(arr).parallel()` | 51 ms | — |

2코어라 최대 2배인데, 문턱값이 적당하면 1.9배가 나왔어요. 하지만 문턱값을 100으로 잡자 작업이 100만 개 넘게 생겨 쪼개고 합치는 비용이 계산을 다 잡아먹었어요. 반대로 아주 크게 잡아도(작업 3개) 여기서는 괜찮았는데, 일이 **고르게** 나뉘는 계산이었기 때문이에요. 일의 크기가 고르지 않으면 작업이 너무 적을 때 한 일꾼만 바빠져요(5절). 흔히 쓰는 기준은 "작업 하나가 수십 μs\~수 ms 걸리고, 작업 수가 일꾼 수의 수십\~수백 배"예요. 결국 **재 보고 정하세요.** 병렬 스트림(11-15)도 속은 이 구조라 같은 결과가 나왔어요.

**핵심 정리** — `compute()`에서 작으면 직접, 크면 반으로 쪼개 `fork`/`compute`/`join`. 문턱값이 너무 작으면 관리 비용이 이김(작업 104만 개 → 이득 없음). 적당하면 2코어에서 1.9배.

## 4. 일꾼마다의 덱과 작업 훔치기

`ThreadPoolExecutor`(14-03)는 모든 일꾼이 **큐 하나**를 두고 일을 꺼내요. 일이 아주 잘게 쪼개지면 그 큐 하나가 병목이 돼요. `ForkJoinPool`은 일꾼마다 **자기 덱**(`WorkQueue`)을 줘요.

- **주인은 위(top)에서**: `fork()`한 일은 자기 덱 위에 넣고(push), 다음 일도 위에서 꺼내요(pop, LIFO). 방금 쪼갠 일이라 그 데이터가 캐시에 남아 있어요.
- **도둑은 아래(base)에서**: 자기 덱이 빈 일꾼은 무작위로 고른 다른 일꾼 덱의 **아래**에서 꺼내 와요(poll, FIFO). 아래에 있는 건 가장 일찍 넣은, 즉 재귀의 위쪽 단계에서 쪼갠 **가장 큰** 일이에요.
- **덜 부딪쳐요**: 주인과 도둑이 반대쪽 끝을 만지니, 덱에 하나 남았을 때만 다퉈요.

큰 덩어리를 훔치면 그 안의 쪼개기는 훔친 일꾼이 자기 덱에서 해요. 그래서 훔치는 횟수 자체가 아주 적어요. 크기가 고르지 않은 일 64개(앞 32개 2 ms, 뒤 32개 14 ms)로 확인했어요(실습 ③).

| 방법 | 시간 | |
|---|---|---|
| 고정 분할: 앞 절반·뒤 절반을 한 명씩 | 450 ms | 앞 절반을 맡은 일꾼은 64 ms 만에 끝나고 놀아요 |
| `ForkJoinPool(2)` + 반씩 쪼개기 | **265 ms** | 훔친 횟수 **2번**, 일꾼별 처리량 130 : 126 |

이론상 최적(512 ms ÷ 2 = 256 ms)에 거의 붙었어요. 누가 무엇을 할지 **미리 정하지 않아도** 일이 남은 곳으로 일꾼이 가는 거예요.

**핵심 정리** — 일꾼마다 자기 덱: 주인은 top에서 LIFO, 도둑은 남의 base에서 FIFO(가장 큰 일). 양 끝을 나눠 써서 덜 부딪치고 훔치는 횟수가 적다(2번). 고르지 않은 일에서 450 → 265 ms(최적 256).

## 5. `join()`은 쉬지 않아요

`left.join()`을 부를 때 `left`가 아직 안 끝났다면 일꾼은 그냥 잠들지 않아요. ① `left`가 아직 내 덱에 있으면 꺼내서 직접 하고, ② 누가 훔쳐 갔으면 그 도둑의 덱에서 거들 일을 찾아 하고(`helpJoin`), ③ 정말 할 일이 없을 때만 잠들어요. 필요하면 잠든 동안 대신 일할 일꾼을 보충하기도 해요(`tryCompensate`).

그래서 `fork`/`join`의 모양은 지금의 JDK에서 크게 중요하지 않았어요. fib(36)을 문턱 20까지 쪼개며 모양만 바꿨어요(실습 ②, 모양마다 새 JVM 2번).

| 모양 | 시간 |
|---|---|
| `f1.fork(); f2.compute() + f1.join()` | 40 · 48 ms |
| `f1.fork(); f2.fork(); f1.join() + f2.join()` | 42 · 41 ms |
| `f1.fork(); f2.fork(); f2.join() + f1.join()` | 43 · 42 ms |
| `invokeAll(f1, f2)` | 41 · 49 ms |
| fork 안 함: `f1.compute() + f2.compute()` | 80 · 82 ms |

"하나는 `fork`, 하나는 직접 `compute`, `join`은 나중에 `fork`한 것부터"는 `join`이 일꾼을 묶어 두던 자바 7 시절의 중요한 조언이었어요. 지금은 차이가 측정 오차 안이었어요. 그래도 하나를 직접 `compute`하면 작업 객체 하나를 덱에 넣고 빼는 비용을 아끼니 여전히 좋은 기본형이에요. 중요한 건 **쪼개느냐**예요(80 ms → 41 ms).

> [!warning] 같은 JVM에서 이어 재면 틀려요
> 처음에는 한 JVM 안에서 다섯 모양을 이어 쟀는데, 처음 잰 모양만 77 ms로 튀었어요. JIT가 `switch`의 모든 갈래를 섞어 컴파일한 영향이었어요. 모양마다 새 JVM에서 재자 차이가 사라졌어요. 짧은 마이크로벤치마크는 JIT 순서에 크게 흔들려요(17장, JMH).

**핵심 정리** — `join()`은 기다리는 동안 자기 덱의 일이나 도둑의 일을 거든다. 그래서 지금은 `fork`/`join` 모양의 차이가 작다(40~49 ms). 쪼개는 것 자체가 핵심(80 → 41 ms).

## 6. 공용 풀과 막히는 일

#### 공용 풀

```
ForkJoinPool.commonPool().getParallelism() = 1 (코어 2 - 1)
병렬 스트림이 쓴 스레드: [ForkJoinPool.commonPool-worker-1, main] — 부른 스레드(main)도 함께 일함
전용 ForkJoinPool(4) 안에서 실행한 병렬 스트림: 스레드 4개 [ForkJoinPool-N-worker-1, …, ForkJoinPool-N-worker-4]
```

`ForkJoinPool.commonPool()`은 JVM에 하나 있는 공용 풀이에요(자바 8). 일꾼 수는 **코어 수 − 1**이에요. 병렬 스트림이나 `invoke`를 부른 스레드도 함께 일하니 합쳐서 코어 수가 되도록요(실습 ④). 병렬 스트림, `CompletableFuture`의 `…Async` 메서드(실행기를 안 주면, 14-06), `Arrays.parallelSort`가 모두 이 풀을 써요. 일꾼 수는 `-Djava.util.concurrent.ForkJoinPool.common.parallelism=N`으로 바꿀 수 있어요.

병렬 스트림을 다른 풀에서 돌리고 싶으면 그 풀 안에서 스트림을 시작하면 돼요. 실습 ④에서 `ForkJoinPool(4)`에 맡긴 병렬 스트림은 그 풀의 일꾼 4명을 썼어요. 공식 API로 보장된 동작은 아니지만, 스트림이 "현재 스레드가 속한 풀"을 쓰기 때문에 널리 쓰이는 요령이에요.

#### 막히는 일은 넣지 마세요

`ForkJoinPool(2)`에 100 ms씩 막히는 일 8개를 넣었어요(실습 ⑤).

| 방법 | 시간 | 풀의 스레드 수 최대 |
|---|---|---|
| `Thread.sleep(100)` 그대로 | 405 ms | 2 |
| `ForkJoinPool.managedBlock(…)`으로 감싸기 | **102 ms** | 9 |

일꾼 2명이 `sleep`으로 막히는 동안 나머지 일은 줄을 섰어요(100 ms × 4번). Fork/Join의 일꾼 수는 "CPU를 쓰는 일"을 기준으로 정해져 있어서, 막히는 일이 들어가면 바로 굶어요. 공용 풀이라면 앱 전체의 병렬 스트림과 `CompletableFuture`가 함께 느려져요(14-06의 실측 2,009 ms).

꼭 막히는 일을 넣어야 하면 `ForkJoinPool.ManagedBlocker`로 "지금 막힐 거예요"를 풀에 알려요. 그러면 풀이 막힌 동안 대신 일할 **보충 일꾼**을 만들어 줘요(공용 풀은 기본 최대 256명까지 — `DEFAULT_COMMON_MAX_SPARES`). JDK 내부의 `CompletableFuture.get()`, AQS의 `Condition.await()`(14-09) 등이 이렇게 알리고 있어요. 하지만 이건 응급 처치예요. 막히는 일은 **전용 스레드 풀**이나 **가상 스레드**(14-15)로 보내세요.

**핵심 정리** — 공용 풀 = 코어 − 1 일꾼 + 부른 스레드, 병렬 스트림·`CompletableFuture`가 함께 씀. 막히는 일은 일꾼을 묶어 405 ms. `managedBlock`으로 알리면 보충 일꾼으로 102 ms. 근본 해결은 전용 풀·가상 스레드.

> [!example]- 🔮 예측해 보기: `RecursiveTask` 안의 자식 작업이 `IllegalStateException("자식에서 터짐")`을 던지면, 바깥의 `pool.invoke(부모)`는 어떤 예외를 받을까요? (클릭해서 정답 확인)
> **정답**: 같은 타입인 `IllegalStateException`을 받아요. 다만 원래 예외 그 자체가 아니라, 원래 예외를 `cause`로 품은 **새** `IllegalStateException`이에요(실습 ⑥).
> ```
> invoke → IllegalStateException: java.lang.IllegalStateException: 자식에서 터짐 · cause=IllegalStateException
> isCompletedAbnormally=true · getException()=IllegalStateException
> ```
> **해설**: 예외는 자식 작업을 실행한 **다른 스레드**에서 났을 수 있어요. JDK 25의 `ForkJoinTask.getException`은 예외를 던진 스레드가 지금 스레드와 다르면, 그 예외 클래스의 `(Throwable)` 생성자(없으면 인자 없는 생성자 + `initCause`)로 **새 객체**를 만들어 원래 예외를 `cause`로 붙여요. 그래야 "어디서 `join`했는지"(현재 스택)와 "어디서 터졌는지"(원래 스택)를 둘 다 볼 수 있으니까요. 메시지에 원래 예외의 `toString()`이 들어간 게 그 흔적이에요. 확인 예외(checked exception)도 감싸지 않고 그대로 던져요. `join()`에 `throws`가 없는데도 제네릭 요령(sneaky throw)으로 컴파일러 몰래 던지니, `catch`할 때 주의하세요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `RecursiveTask`(결과 있음)/`RecursiveAction`(없음)의 `compute()`: 작으면 직접, 크면 쪼개 `fork`/`compute`/`join`
> 2. 문턱값: 너무 작으면 관리 비용이 이김(작업 104만 개 → 이득 0), 재 보고 정하기
> 3. 일꾼마다 덱: 주인 top LIFO, 도둑 base FIFO(가장 큰 일) → 덜 부딪치고 적게 훔침
> 4. 고르지 않은 일: 고정 분할 450 ms vs 훔치기 265 ms(최적 256)
> 5. `join()`은 기다리며 거든다 → 지금은 fork/join 모양 차이 작음, 쪼개는 게 핵심
> 6. 공용 풀 = 코어 − 1 + 부른 스레드, 병렬 스트림·`CompletableFuture` 공유
> 7. 막히는 일 금지(405 ms), 꼭 필요하면 `managedBlock`(102 ms), 근본은 전용 풀·가상 스레드

## 8. ✅ 스스로 설명해 보기

- [ ] `RecursiveTask`로 배열 합계를 쪼개 구하는 코드를 쓸 수 있다
- [ ] 문턱값이 너무 작거나 클 때 각각 무슨 문제가 생기는지 말할 수 있다
- [ ] 작업 훔치기에서 주인과 도둑이 덱의 반대쪽 끝을 쓰는 이유 두 가지를 말할 수 있다
- [ ] 공용 풀에 막히는 일을 넣으면 왜 앱 전체가 느려지는지 설명할 수 있다
- [ ] `ForkJoinPool`과 `ThreadPoolExecutor` 중 무엇을 쓸지 일의 성격으로 고를 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `ForkJoinPool`의 모든 일꾼은 큐 하나를 함께 쓴다
> B. 일이 떨어진 일꾼은 다른 일꾼 덱의 가장 오래된 일을 가져간다
> C. 문턱값은 작을수록 병렬성이 높아 항상 빠르다
> D. 공용 풀의 기본 일꾼 수는 코어 수보다 하나 적다
> E. Fork/Join 작업 안에서 DB 조회처럼 오래 막히는 일을 해도 다른 일꾼이 알아서 메워 준다
> **정답**: B, D
> **해설**: 일꾼마다 자기 덱이 있어요(A). 도둑은 base에서 가장 오래된(가장 큰) 일을 가져가요(B). 문턱 100이면 작업 104만 개로 순차와 같은 속도였어요(C). 코어 − 1이고 부른 스레드가 함께 일해요(D). 막힌 일꾼은 그냥 묶여요. `managedBlock`으로 알릴 때만 보충돼요(E, 405 ms).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> static final class Count extends RecursiveTask<Integer> {
>     final int lo, hi;
>     Count(int lo, int hi) { this.lo = lo; this.hi = hi; }
>     @Override protected Integer compute() {
>         if (hi - lo <= 3) return 1;                 // 잎 작업 하나
>         int mid = (lo + hi) >>> 1;
>         Count left = new Count(lo, mid), right = new Count(mid, hi);
>         left.fork();
>         int r = right.compute();
>         return left.join() + r;
>     }
> }
>
> ForkJoinPool pool = new ForkJoinPool(3);
> Count c = new Count(0, 20);
> int leaves = pool.invoke(c);
> ForkJoinTask<Integer> f = pool.submit(new RecursiveTask<Integer>() {
>     @Override protected Integer compute() { return 1 / (leaves - 8); }
> });
> f.quietlyJoin();
> System.out.println(leaves + " " + c.isDone() + " " + pool.getParallelism() + " "
>         + f.isCompletedAbnormally() + " " + f.getException().getClass().getSimpleName());
> ```
> **정답**: `8 true 3 true ArithmeticException`
> **해설**: 길이 20 → 10, 10 → 각각 5, 5 → 5는 2와 3으로 나뉘고 둘 다 3 이하라 잎이에요. 5 하나에 잎 2개, 10에 4개, 20에 8개예요. 실행 순서나 누가 훔쳤는지와 상관없이 쪼개는 모양은 같아서 항상 8이에요. `invoke`가 끝났으니 `isDone()`은 `true`, 일꾼 수는 생성자에 준 3이에요. 두 번째 작업은 `1 / 0`으로 `ArithmeticException`이 나고, `quietlyJoin()`은 예외를 던지지 않고 기다리기만 해서 `isCompletedAbnormally()`와 `getException()`으로 확인해요. 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[14-15_가상_스레드|14-15 가상 스레드]] — 막히는 일을 위해 스레드를 수백만 개 만들어도 되게 한 자바 21의 가상 스레드를 봐요. 가상 스레드를 실어 나르는 것도 사실 `ForkJoinPool`이에요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`WorkQueue`의 모양, `fork()`의 정체, 비동기 모드, `CountedCompleter`) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/14-14/` (`FjDemo.java`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/14-14
> javac -d out FjDemo.java && java -Dstdout.encoding=UTF-8 -Xmx1g -cp out FjDemo     # ①~⑥ (약 1분)
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ①의 계산을 `s += arr[i]`(덧셈만)로 바꿔 보세요. 계산이 가벼우면 메모리 대역폭이 병목이 되어 병렬의 이득이 줄어드는지 확인해 보세요.
> 2. ③의 일 크기 분포를 "64개 중 하나만 300 ms"로 바꿔 보세요. 훔치기로도 줄일 수 없는 시간은 얼마일까요?
> 3. ④를 `-Djava.util.concurrent.ForkJoinPool.common.parallelism=4`로 돌려 보세요. 병렬 스트림이 쓰는 스레드는 몇 개가 되나요?

### 🔬 내부 동작

#### `WorkQueue`의 모양

JDK 25의 `ForkJoinPool.WorkQueue`는 `ForkJoinTask<?>[] array`(2의 거듭제곱 크기 원형 배열), `int base`(꺼내 갈 다음 칸), `int top`(넣을 다음 칸)을 가져요. 주인만 `top`을 고치니 `push`/`pop`은 대부분 CAS 없이 하고, 도둑은 `base` 쪽 칸을 CAS로 `null`로 바꿔 가져가요. `top`과 그 주변 필드에는 `@Contended("w")`가 붙어 있어, 도둑들이 자주 읽는 `base`와 다른 캐시 줄에 놓여요(14-20). 덱은 일꾼 소유 덱 외에, 바깥 스레드가 제출한 일을 받는 **공유 제출 큐**들이 따로 있어요.

#### `fork()`의 정체

```java
public final ForkJoinTask<V> fork() {
    if (Thread.currentThread() instanceof ForkJoinWorkerThread wt)   // 일꾼이면
        q = wt.workQueue;                                             //   자기 덱에
    else
        q = ForkJoinPool.common.externalSubmissionQueue(false);      // 아니면 공용 풀의 제출 큐에
    q.push(this, p, internal);
    return this;
}
```

`fork()`는 "현재 일꾼의 덱에 넣기"일 뿐, 새 스레드를 만들지 않아요. 일꾼이 아닌 스레드(예: `main`)에서 `fork()`하면 **공용 풀**로 가요. 전용 풀을 만들어 놓고 `main`에서 `task.fork()`를 부르면 엉뚱하게 공용 풀에서 돈다는 뜻이에요. 전용 풀에는 `pool.invoke(task)`나 `pool.submit(task)`로 넣으세요.

#### 비동기 모드 — 가상 스레드의 운반 풀

`new ForkJoinPool(n, factory, handler, asyncMode = true)`로 만들면 주인도 자기 덱을 **FIFO**로 꺼내요. 쪼개지 않고 `join`하지 않는 짧은 이벤트형 작업에 맞는 모드예요. 자바 21의 가상 스레드(14-15)를 실어 나르는 기본 스케줄러가 바로 이 비동기 모드의 전용 `ForkJoinPool`이에요. 그래서 가상 스레드들 사이에서도 작업 훔치기가 일어나요.

#### `CountedCompleter` — 기다리지 않는 Fork/Join

`RecursiveTask`는 `join()`으로 자식의 결과를 기다려요. 자바 8의 `CountedCompleter`는 "아직 안 끝난 자식 수"를 세다가, 마지막 자식이 끝나는 순간 부모의 `onCompletion`이 불리는 방식이에요. 아무도 기다리지 않으니 일꾼이 묶이지 않아요. 병렬 스트림의 `forEach`, `reduce` 같은 연산 다수가 내부에서 `CountedCompleter`로 구현돼 있어요(11-15). 직접 쓰기는 까다로워서 라이브러리 작성자용이에요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 7 | `ForkJoinPool`, `ForkJoinTask`, `RecursiveTask`, `RecursiveAction` (JSR-166y) | 소스 `@since 1.7` |
| 8 | `commonPool()`, `CountedCompleter`; 병렬 스트림·`CompletableFuture`의 기본 실행기 | 소스 `@since 1.8` |
| 9 | `minimumRunnable`·`maximumPoolSize`·`saturate`를 받는 생성자 | 소스 `@since 9` |
| 19 | `close()`(`AutoCloseable`), `setParallelism`, `lazySubmit` | 소스 `@since 19` |
| 21 | 가상 스레드의 기본 스케줄러가 비동기 모드 `ForkJoinPool` | JEP 444 |
| 22 | `invokeAllUninterruptibly` | 소스 `@since 22` |
| 25 | `ForkJoinPool`이 `ScheduledExecutorService` 구현(`schedule`, `submitWithTimeout` 등) | 소스 `@since 25` |

### 🔁 다른 언어로 치면

- **Go**: 런타임 스케줄러가 P(프로세서)마다 실행 큐를 두고, 빈 P가 다른 P의 큐 절반을 훔쳐 와요. 고루틴 전체가 작업 훔치기 위에서 돌아요.
- **Rust**: `rayon` 크레이트의 `join(a, b)`와 `par_iter()`가 Fork/Join과 거의 같은 모델이에요. 비동기 런타임 `tokio`도 작업 훔치기 스케줄러예요.
- **C#**: .NET 스레드 풀이 스레드별 로컬 큐 + 훔치기를 쓰고, `Parallel.For`, PLINQ가 그 위에 있어요.
- **C/C++**: Cilk의 `spawn`/`sync`가 작업 훔치기의 원조이고, Intel TBB의 `parallel_for`도 같은 방식이에요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "병렬로 하면 코어 수만큼 빨라진다"
> **사실**: 2코어에서 최대 1.9배였고(실습 ①), 문턱값을 잘못 잡으면 순차와 같았어요. 쪼개고 합치는 비용, 메모리 대역폭, 일의 불균형이 모두 깎아 먹어요. 데이터가 작거나(수천 개) 계산이 가벼우면 순차가 더 빨라요(11-15).

> [!bug] 🙅 흔한 오해: "`fork()`는 새 스레드를 만든다"
> **사실**: 현재 일꾼의 덱에 넣을 뿐이에요. 스레드 수는 풀의 일꾼 수로 고정이고, 일꾼이 아닌 스레드에서 부르면 공용 풀로 가요.

> [!bug] 🙅 흔한 오해: "병렬 스트림 안에서 HTTP를 호출하면 병렬로 빨리 끝난다"
> **사실**: 공용 풀의 일꾼은 코어 수 − 1개라, 막히는 호출을 넣으면 그만큼만 동시에 돌고, 그동안 앱의 다른 병렬 작업도 멈춰요(실습 ⑤ 405 ms). I/O 병렬화는 가상 스레드나 전용 풀 + `CompletableFuture`로 하세요.

### 🏭 20년차 실무 노트

- **직접 `RecursiveTask`를 쓸 일은 줄었어요.** 대부분의 데이터 병렬은 병렬 스트림이나 `Arrays.parallelSort`/`parallelPrefix`로 충분해요. 직접 쓰는 건 트리 순회, 그래프 탐색처럼 스트림으로 표현하기 어려운 재귀적 계산이에요.
- **공용 풀을 오염시키지 마세요.** 웹 서버에서 요청마다 병렬 스트림을 쓰면 요청들이 공용 풀 일꾼(코어 − 1개)을 나눠 써요. 동시 요청이 많은 서버에서는 오히려 지연이 늘 수 있어요. 요청 처리에는 순차 스트림이 기본이에요.
- **모니터링.** `pool.getStealCount()`, `getQueuedTaskCount()`, `getActiveThreadCount()`, `getPoolSize()`를 지표로 보면, 일이 잘게 쪼개지는지(훔치기 수), 막히는 일이 있는지(풀 크기가 일꾼 수보다 커짐)를 알 수 있어요.

> [!danger] 🔥 실무 사고 — "리포트 하나 때문에 전체 API가 느려졌어요"
> **증상**: 매시 정각에 리포트 생성 배치가 돌 때마다 같은 서버의 일반 API 응답 시간이 10배로 늘었어요. CPU는 30%밖에 안 썼어요.
> **원인**: 리포트 코드가 `customerIds.parallelStream().map(id -> restClient.fetchOrders(id))`로 고객 수천 명의 주문을 원격 호출했어요. 공용 풀 일꾼(8코어 서버라 7명)이 모두 HTTP 응답을 기다리며 막혔고, 같은 풀을 쓰던 일반 API의 병렬 스트림과 `CompletableFuture.supplyAsync`(실행기 지정 없음)가 줄을 섰어요. CPU는 놀고 있는데 일꾼이 없었던 거예요.
> **해결**: 리포트의 원격 호출을 가상 스레드 실행기(`Executors.newVirtualThreadPerTaskExecutor()`)로 옮기고 동시 호출 수는 `Semaphore(50)`으로 제한했어요(14-13). 일반 API의 `supplyAsync`에는 전용 실행기를 명시했어요. 리포트 시간도 줄고 API 영향도 사라졌어요.
> **교훈**: 공용 풀은 모두의 것이에요. 막히는 일은 절대 넣지 말고, 비동기 API에는 실행기를 명시하세요.

### 🎤 면접 포인트

> [!question]- Q. Fork/Join 프레임워크와 작업 훔치기를 설명해 주세요. `ThreadPoolExecutor`와 무엇이 다른가요?
> **답변 뼈대**: 큰 일을 문턱값 이하가 될 때까지 재귀적으로 쪼개 `fork`하고, 결과를 `join`으로 합치는 분할 정복 프레임워크입니다. `ForkJoinPool`은 일꾼마다 자기 덱을 둬서, 쪼갠 일은 자기 덱의 top에 넣고 top에서 꺼내 최근 일을 캐시가 따뜻할 때 처리합니다. 덱이 빈 일꾼은 다른 일꾼 덱의 base, 즉 가장 오래되고 큰 일을 훔쳐 갑니다. 양 끝을 나눠 써서 경쟁이 적고, 큰 일을 훔치니 훔치는 횟수도 적어 일이 저절로 고르게 나뉩니다. 실험에서 고르지 않은 일 64개를 고정 분할하면 450 ms, 훔치기로는 이론 최적 256 ms에 가까운 265 ms였습니다. `join`도 그냥 기다리지 않고 남은 일을 거듭니다. `ThreadPoolExecutor`는 모든 일꾼이 큐 하나를 공유해 독립적인 작업, 특히 I/O가 섞인 작업에 맞고, Fork/Join은 CPU 위주의 재귀적 계산에 맞습니다.
> **꼬리 질문** → "공용 풀에 막히는 작업을 넣으면 왜 문제인가요?" → 공용 풀은 코어 수 − 1개의 일꾼으로 병렬 스트림과 `CompletableFuture`의 기본 실행을 모두 맡습니다. 막히는 작업이 일꾼을 붙잡으면 CPU가 놀아도 다른 작업이 실행되지 못합니다. 실험에서 100 ms 막히는 일 8개가 405 ms 걸렸고, `ManagedBlocker`로 알리면 보충 일꾼이 생겨 102 ms였지만, 근본적으로는 전용 풀이나 가상 스레드로 보내야 합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어): `FjDemo.java`(① 문턱값 6가지 + 순차 + 병렬 스트림, ② fork 모양 5가지 × 새 JVM 2번, ③ 고르지 않은 일 64개, ④ 공용 풀, ⑤ 막히는 일 · `managedBlock`, ⑥ 예외), 퀴즈 2(`8 true 3 true ArithmeticException`, 세 번)
- JDK 25 소스: `java/util/concurrent/ForkJoinPool.java`(`WorkQueue`의 `array`·`base`·`top`·`@Contended("w")`, `poll`, `helpJoin`, `tryCompensate`, `DEFAULT_COMMON_MAX_SPARES = 256`, 공용 풀 일꾼 수 `availableProcessors() - 1`, `@since` 9·19·20·22·25), `ForkJoinTask.java`(`fork()`), `CountedCompleter.java`(`@since 1.8`)
- Doug Lea, 「A Java Fork/Join Framework」, ACM Java Grande 2000
- JEP 444(Virtual Threads)
