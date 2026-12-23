---
id: "14-03"
title: ThreadPoolExecutor 해부
part: "[[14-00_동시성_심화_지도]]"
level: 3
since: "5"
checked_jdk: 25
status: review
prereq: ["[[14-02_Executor와_ExecutorService]]", "[[13-08_wait·notify]]"]
aliases: [ThreadPoolExecutor, 스레드 풀 실행기, corePoolSize, maximumPoolSize, keepAliveTime, workQueue, RejectedExecutionHandler, 거절 정책, AbortPolicy, CallerRunsPolicy, DiscardPolicy, DiscardOldestPolicy, 스레드 풀 크기, pool sizing, newFixedThreadPool 함정, newCachedThreadPool 함정, 무한 큐, 역압, backpressure, allowCoreThreadTimeOut, prestartAllCoreThreads, ctl, runState, workerCount]
tags: [java/concurrency, level/3, interview]
---

# 14-03. ThreadPoolExecutor 해부 — 작업이 갈 곳을 정하는 네 갈래

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `Executors.newFixedThreadPool()` 같은 팩터리로 실행기를 만들고, 맡기고, 닫았어요(14-02). 그 팩터리들이 돌려주는 진짜 객체가 **`ThreadPoolExecutor`예요**.
> **이 노트**는 그 속을 열어요. 생성자의 숫자 다섯 개(core, max, keepAlive, 큐, 거절 정책)가 어떻게 맞물리는지가 핵심이에요. 직관과 다른 점이 많아요. core 2·max 4·큐 2칸 풀에 작업을 넣자, 나중에 온 작업5·6이 큐에서 기다리던 작업3·4보다 **먼저 시작**했어요. max를 10으로 줘도 큐에 크기 제한이 없으면 스레드는 끝까지 2개였어요. 그 모양 그대로인 `newFixedThreadPool`에 작업을 쉬지 않고 넣자 **421 ms 만에 메모리가 바닥**났고, `newCachedThreadPool`은 막히는 작업 2,000개에 스레드를 2,000개 만들었어요.
> **다음**은 정해진 시각과 주기에 작업을 돌리는 실행기예요: [[14-04_ScheduledExecutorService|14-04 ScheduledExecutorService]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심 노트 · 🎬 애니메이션

## 1. 한 문장으로, 그리고 비유

> **`ThreadPoolExecutor`는 작업이 들어오면 ① 스레드가 core보다 적으면 새 스레드, ② 아니면 큐, ③ 큐가 가득 찼을 때만 max까지 추가 스레드, ④ 그것도 안 되면 거절 정책 순서로 갈 곳을 정해요. 그래서 큐의 크기가 스레드 수와 메모리 사용을 함께 결정하고, 크기 제한 없는 큐나 크기 제한 없는 max는 운영에서 위험해요.**

> [!tip] 🏭 자바 공장 비유 — 정규직, 대기 선반, 임시직, 접수 마감
> 작업 배분 데스크(14-02)의 운영 규칙이에요. 일감이 오면 ① **정규직**(core)이 정원보다 적으면 정규직을 새로 뽑아 바로 맡겨요. ② 정규직이 다 있으면 일감을 **대기 선반**(큐)에 올려요. 정규직은 일을 마치면 선반에서 다음 일감을 집어요. ③ 선반까지 꽉 차면 그제야 **임시직**(max까지)을 불러 **방금 온 일감**을 맡겨요. ④ 임시직까지 정원이 차면 **접수 마감**(거절 정책)이에요. 임시직은 한동안(keepAlive) 할 일이 없으면 퇴근해요.
> 이 규칙 때문에 선반이 무한히 크면 임시직은 영영 부르지 않고 선반만 끝없이 쌓이고(메모리 바닥), 정규직 정원이 0이고 임시직 정원이 무한이면 일감마다 사람을 뽑아 공장이 사람으로 꽉 차요(스레드 폭발).
>
> **비유가 깨지는 지점**: 진짜 공장이면 먼저 온 일감부터 처리하겠지만, 이 규칙에서는 선반이 꽉 찬 뒤에 온 일감이 임시직을 받아 **선반의 일감보다 먼저** 처리돼요. 순서가 뒤집혀요(4절).

## 2. 그림으로 먼저

🎬 그림으로 먼저 봐요.

![[14-03_tpe.svg]]

> [!note] 🎬 장면 해설
> ① `execute()`의 네 갈래예요. core 스레드 → 큐 → 추가 스레드 → 거절 순서로 갈 곳을 정해요.
> ② 작업1·2는 스레드가 core(2)보다 적으니 새 스레드를 만들어 바로 맡겨요.
> ③ 작업3·4는 core가 다 찼으니 큐로 가요.
> ④ 작업5·6이 올 때는 큐도 가득이라, 그제야 추가 스레드를 만들어요. 5·6이 3·4보다 먼저 시작해요.
> ⑤ 작업7은 스레드도 max(4), 큐도 가득이라 거절 정책이 불려요.
> ⑥ 큐에 크기 제한이 없으면 큐가 가득 차는 일이 없어 max는 한 번도 쓰이지 않아요. `newFixedThreadPool`이 이 모양이에요.
> ⑦ 한가해지면 추가 스레드는 keepAlive 뒤 정리되고, core 스레드는 남아요.
> ⑧ `Executors` 팩터리의 실체와 실측이에요.

## 3. 생성자의 일곱 매개변수

```java
public ThreadPoolExecutor(int corePoolSize,                  // 평소 유지할 스레드 수
                          int maximumPoolSize,               // 최대 스레드 수
                          long keepAliveTime, TimeUnit unit, // core를 넘는 스레드가 놀면 정리될 때까지의 시간
                          BlockingQueue<Runnable> workQueue, // 대기 큐
                          ThreadFactory threadFactory,       // 스레드 만드는 법(이름, 데몬 여부…)
                          RejectedExecutionHandler handler)  // 거절 정책
```

| 매개변수 | 뜻 | 기본/흔한 값 |
|---|---|---|
| `corePoolSize` | 평소 유지할 스레드 수. 놀아도 정리되지 않음 | — |
| `maximumPoolSize` | 큐가 가득 찼을 때 늘릴 수 있는 최대 | — |
| `keepAliveTime` | core를 넘는 스레드가 이만큼 놀면 끝남 | 60초(캐시 풀) |
| `workQueue` | 작업이 기다리는 곳 — **스레드 수 증가 규칙을 바꿈** | `LinkedBlockingQueue`, `ArrayBlockingQueue`, `SynchronousQueue` |
| `threadFactory` | 스레드 이름·데몬·예외 처리기 | `Executors.defaultThreadFactory()`(`pool-N-thread-M`, 비데몬) |
| `handler` | 받을 수 없을 때 | `AbortPolicy`(예외) |

처음 만든 풀은 **스레드가 0개**예요. 작업이 들어와야 만들어져요. 미리 만들고 싶으면 `prestartAllCoreThreads()`를 불러요. core 스레드도 놀면 정리되게 하려면 `allowCoreThreadTimeOut(true)`예요.

**핵심 정리** — 일곱 매개변수: core(평소 유지), max(최대), keepAlive(초과 스레드의 유휴 수명), 큐(대기 장소이자 증가 규칙), 스레드 팩터리, 거절 정책. 풀은 스레드 0개로 시작한다.

## 4. `execute()`의 네 갈래 — 직접 넣어 보기

core 2 · max 4 · `ArrayBlockingQueue(2)` 풀에 500 ms짜리 작업을 하나씩 넣어 봤어요(실습 ①).

```
작업1 넣음 → 받음                               스레드 1 · 큐 0      ① core 미만 → 새 스레드
작업2 넣음 → 받음                               스레드 2 · 큐 0      ①
작업3 넣음 → 받음                               스레드 2 · 큐 1      ② 큐로
작업4 넣음 → 받음                               스레드 2 · 큐 2      ②
작업5 넣음 → 받음                               스레드 3 · 큐 2      ③ 큐가 가득 → 추가 스레드
작업6 넣음 → 받음                               스레드 4 · 큐 2      ③
작업7 넣음 → 거절 (RejectedExecutionException)  스레드 4 · 큐 2      ④ 거절
toString(): [Running, pool size = 4, active threads = 4, queued tasks = 2, completed tasks = 0]
시작된 순서: [작업1, 작업2, 작업5, 작업6, 작업3, 작업4]
```

세 가지가 보여요.

1. **스레드는 큐가 가득 찬 뒤에야 core를 넘어요.** "바쁘면 스레드를 늘린다"가 아니라 "큐에 못 넣을 때만 늘린다"예요. JDK 25 소스의 `execute()` 주석도 이 세 단계를 그대로 적어 두었어요(🔬).
2. **나중에 온 작업이 먼저 시작해요.** 추가 스레드는 "방금 온 작업"을 첫 일감으로 받아요. 그래서 작업5·6이 큐에서 기다리던 작업3·4보다 먼저 시작했어요. 넣은 순서대로 실행된다고 기대하면 안 돼요.
3. **거절은 예외로 와요.** 기본 정책(`AbortPolicy`)은 `RejectedExecutionException`을 던져요. `execute()`를 부른 쪽이 처리해야 해요.

**핵심 정리** — `execute()`는 ① core 미만이면 새 스레드 ② 아니면 큐 ③ 큐에 못 넣으면 max까지 새 스레드 ④ 아니면 거절. 스레드는 큐가 가득 찬 뒤에야 늘고, 그때 온 작업이 큐의 작업보다 먼저 시작한다(실측 시작 순서 1, 2, 5, 6, 3, 4).

## 5. 큐가 모든 것을 바꿔요

| 큐 | 특징 | 스레드 증가 | 쓰는 팩터리 |
|---|---|---|---|
| `LinkedBlockingQueue()` | 크기 제한 없음(`Integer.MAX_VALUE`) | **core에서 멈춤**, max는 무의미 | `newFixedThreadPool`, `newSingleThreadExecutor` |
| `ArrayBlockingQueue(n)` | 크기 n | 큐가 차면 max까지 | (직접 만들 때) |
| `SynchronousQueue` | 크기 0 — 받을 스레드가 없으면 바로 실패 | 작업마다 곧장 max까지 | `newCachedThreadPool` |
| `PriorityBlockingQueue` | 우선순위 순, 크기 제한 없음 | core에서 멈춤 | (직접 만들 때) |

#### 크기 제한 없는 큐: max가 무력해져요

core 2 · **max 10** · `LinkedBlockingQueue()`에 100 ms 작업 20개를 넣었어요(실습 ②).

| 큐 | 넣은 직후 | 가장 컸을 때 스레드 | 다 끝나는 시간 |
|---|---|---|---|
| `LinkedBlockingQueue()` | 스레드 2 · 큐 18 | **2** | 1,019 ms |
| `ArrayBlockingQueue(2)` | 스레드 10 · 큐 2 · 거절 8 | 10 | 202 ms |

크기 제한 없는 큐는 가득 차지 않으니 ③으로 갈 일이 없어요. max를 10으로 줘도 2개로만 돌았어요. "max를 늘렸는데 왜 스레드가 안 늘지?"의 답이 이거예요.

#### `newFixedThreadPool`의 함정 — 큐가 메모리를 먹어요

`newFixedThreadPool(n)`은 core = max = n에 크기 제한 없는 큐예요. 처리(10 ms)보다 빠르게 작업(1 KiB 데이터를 붙잡은)을 쉬지 않고 넣었어요. 힙은 128 MiB로 제한했어요(실습 ③).

```
421 ms 만에 OutOfMemoryError — 그때까지 제출 122,322개, 큐에 122,288개 대기 (처리된 건 34개)
```

0.4초 만에 12만 개가 쌓였어요. 넣는 쪽은 아무 신호도 받지 못하고(거절이 없으니까요), 큐만 조용히 자라다 JVM이 죽어요. 운영에서는 응답이 점점 느려지다가(큐에서 기다리는 시간) 메모리가 바닥나요.

#### `newCachedThreadPool`의 함정 — 스레드가 끝없이 늘어요

`newCachedThreadPool()`은 core 0 · max `Integer.MAX_VALUE` · `SynchronousQueue` · keepAlive 60초예요. 큐에 자리가 없으니 노는 스레드가 없으면 매번 새 스레드를 만들어요. 막히는 작업 2,000개를 넣었더니(실습 ③):

```
풀 스레드 2,000개 (JVM 스레드 7 → 2,007개)
```

짧은 작업이 들쭉날쭉할 때는 좋지만, 작업이 막히면(느린 원격 호출) 요청 수만큼 스레드가 생겨요. 플랫폼 스레드는 각각 스택 메모리와 운영체제 자원을 쓰니, 결국 `OutOfMemoryError: unable to create native thread`나 컨텍스트 스위칭 폭주로 이어져요.

**핵심 정리** — 큐가 스레드 증가 규칙을 바꾼다. 크기 제한 없는 큐(`newFixedThreadPool`)는 max를 무력화하고(max 10이어도 스레드 2), 넣는 속도가 빠르면 큐가 메모리를 먹는다(128 MiB에서 421 ms 만에 OOM, 12만 개 대기). `SynchronousQueue` + 무한 max(`newCachedThreadPool`)는 막히는 작업 2,000개에 스레드 2,000개를 만든다.

## 6. 거절 정책 — 넘칠 때 무엇을 할까

core 1 · max 1 · 큐 1칸 풀에 200 ms 작업 5개를 연달아 넣었어요(실습 ④). 스레드 1개 + 큐 1칸이니 3개가 넘쳐요.

| 정책 | 실행된 작업 | 예외 | 넣는 데 걸린 시간 |
|---|---|---|---|
| `AbortPolicy` (기본) | 1, 2 | **3개** | 5 ms |
| `CallerRunsPolicy` | 3·4는 **main이** 직접, 1·2·5는 풀 | 0 | **401 ms** |
| `DiscardPolicy` | 1, 2 | 0 (3개 조용히 사라짐) | 0 ms |
| `DiscardOldestPolicy` | 1, 5 | 0 (큐의 2·3·4가 차례로 밀려남) | 0 ms |

- **`AbortPolicy`**: 넘친 걸 호출자가 알 수 있어요. 호출자가 예외를 처리(재시도, 실패 응답)해야 해요.
- **`CallerRunsPolicy`**: 넣으려던 스레드가 그 작업을 **직접** 실행해요. 그동안 그 스레드는 새 작업을 넣지 못하니 넣는 속도가 저절로 느려져요(401 ms). 별도의 장치 없이 **역압**(백프레셔)이 생기는 거예요. 웹 서버라면 요청 스레드가 직접 일을 하느라 새 요청을 늦게 받게 돼요.
- **`DiscardPolicy`·`DiscardOldestPolicy`**: 작업을 **조용히** 버려요. 로그나 지표 없이 쓰면 데이터 유실을 모른 채 지나가요. 최신 값만 의미 있는 경우(시세 갱신, 상태 보고)에만 쓰고, 버린 개수는 꼭 세세요.

**핵심 정리** — 거절 정책: `AbortPolicy`(예외, 기본), `CallerRunsPolicy`(호출자가 직접 실행 → 자연스러운 역압, 넣는 데 401 ms), `DiscardPolicy`·`DiscardOldestPolicy`(조용히 버림 → 지표 필수).

## 7. keepAlive와 스레드 수 정하기

#### keepAlive

core 1 · max 4 · keepAlive 1초 · `SynchronousQueue` 풀에 작업 4개를 한꺼번에 넣었어요(실습 ⑤).

```
작업 4개 넣은 직후: 스레드 4
0.5초 뒤 (작업은 다 끝남): 스레드 4
1.7초 뒤: 스레드 1 (core까지 줄어듦)
allowCoreThreadTimeOut(true) 후 1.5초 뒤: 스레드 0
```

core를 넘는 스레드는 큐에서 일감을 기다리다 keepAlive 동안 못 받으면 끝나요. core 스레드는 기본적으로 끝까지 기다려요.

#### 스레드 수 정하기

『Java Concurrency in Practice』 8.2의 공식이에요.

> **스레드 수 ≈ CPU 코어 수 × 목표 CPU 사용률 × (1 + 대기 시간 / 계산 시간)**

계산만 하는 작업은 코어 수(또는 +1) 정도, 기다리는 시간이 길수록 더 많이 필요해요. 2코어에서 "90 ms 기다림 + 10 ms 계산" 작업 200개를 스레드 수를 바꿔 가며 돌렸어요(실습 ⑥). 공식으로는 2 × (1 + 90/10) = **20개**예요.

| 스레드 | 1 | 2 | 4 | 8 | 16 | 20 | 32 | 64 |
|---|---|---|---|---|---|---|---|---|
| 처리량(작업/초) | 10 | 20 | 39 | 77 | 131 | 137 | 161 | 186 |

8개까지는 스레드에 비례해 늘다가 16개부터 꺾였어요. 두 코어가 거의 다 차서, 이론 최대(2코어 ÷ 10 ms = 초당 200개)에 다가가기 때문이에요. 공식의 20개에서 137/초였고 64개에서 186/초까지 올랐어요. 작업들이 동시에 깨어나 한꺼번에 계산하려 하면 그 순간 코어가 모자라기 때문에, 실제로는 공식보다 조금 더 필요했어요. **공식은 출발점이고, 최종 값은 측정으로 정해요.** 막히는 시간이 대부분인 작업이라면 플랫폼 스레드 수를 늘리는 대신 가상 스레드(14-15)를 쓰는 것도 방법이에요.

> [!example]- 🔮 예측해 보기: core 10 · max 10 · `LinkedBlockingQueue()` 풀과 `newFixedThreadPool(10)`은 무엇이 다를까? (클릭해서 정답 확인)
> **정답**: 같아요. `newFixedThreadPool(10)`이 바로 `new ThreadPoolExecutor(10, 10, 0L, MILLISECONDS, new LinkedBlockingQueue<Runnable>())`이에요.
> **해설**: JDK 25 `Executors.newFixedThreadPool`의 본문이 정확히 이 한 줄이에요. 그래서 "팩터리를 쓰지 말고 직접 만들라"는 조언은, 생성자를 직접 부르라는 것보다 **큐의 크기와 거절 정책을 의식적으로 정하라**는 뜻이에요. `new ArrayBlockingQueue<>(1000)`처럼 유한한 큐와 `CallerRunsPolicy` 같은 정책을 고르면, 넘칠 때 조용히 메모리를 먹는 대신 눈에 보이는 신호(예외, 느려짐)가 생겨요.

**핵심 정리** — core를 넘는 스레드는 keepAlive 동안 놀면 끝난다(`allowCoreThreadTimeOut(true)`면 core도). 스레드 수 ≈ 코어 × 사용률 × (1 + W/C)는 출발점: 2코어·W/C=9에서 공식 20개, 실측 처리량은 20개 137/초, 64개 186/초(이론 200).

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `execute()`: core 미만 → 새 스레드 / 아니면 큐 / 큐에 못 넣으면 max까지 / 아니면 거절
> 2. 스레드는 큐가 가득 찬 뒤에야 core를 넘음 — 그때 온 작업이 먼저 시작(1, 2, 5, 6, 3, 4)
> 3. 무한 큐면 max는 무의미 — `newFixedThreadPool`은 큐 폭발(421 ms 만에 OOM)
> 4. `newCachedThreadPool`은 막히는 작업마다 스레드(2,000개)
> 5. 거절: Abort(예외) · CallerRuns(역압) · Discard·DiscardOldest(조용히 유실)
> 6. keepAlive는 core 초과 스레드의 유휴 수명
> 7. 크기 ≈ 코어 × (1 + W/C)로 출발, 측정으로 확정

## 9. ✅ 스스로 설명해 보기

- [ ] `execute()`가 작업의 갈 곳을 정하는 네 단계를 순서대로 말할 수 있다
- [ ] 큐가 가득 찬 뒤에 온 작업이 먼저 실행되는 이유를 설명할 수 있다
- [ ] `newFixedThreadPool`과 `newCachedThreadPool`의 실체와 각각의 위험을 말할 수 있다
- [ ] 거절 정책 네 가지의 차이와 `CallerRunsPolicy`가 역압이 되는 이유를 설명할 수 있다
- [ ] 스레드 풀 크기를 정하는 공식과 그 한계를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. core 스레드가 모두 바쁘면 `ThreadPoolExecutor`는 먼저 max까지 스레드를 늘린다
> B. `LinkedBlockingQueue()`를 쓰면 `maximumPoolSize`는 사실상 쓰이지 않는다
> C. `newCachedThreadPool()`은 작업이 막히면 스레드가 계속 늘어날 수 있다
> D. `CallerRunsPolicy`는 넘친 작업을 버린다
> E. 처음 만든 `ThreadPoolExecutor`는 core 수만큼 스레드를 미리 만들어 둔다
> **정답**: B, C
> **해설**: core가 다 차면 먼저 큐에 넣고, 큐에 못 넣을 때만 스레드를 늘려요(A). 크기 제한 없는 큐는 가득 차지 않으니 max까지 갈 일이 없어요(B, max 10이어도 스레드 2). 캐시 풀은 큐 자리가 없어 작업마다 새 스레드를 만들어요(C, 2,000개). `CallerRunsPolicy`는 버리지 않고 호출자가 직접 실행해요(D). 풀은 스레드 0개로 시작해요(E, `prestartAllCoreThreads()`를 불러야 미리 만들어요).

> [!example]- 🧩 퀴즈 2: 계산해 보세요 (클릭해서 정답 확인)
> ```java
> ThreadPoolExecutor p = new ThreadPoolExecutor(3, 6, 10, SECONDS, new ArrayBlockingQueue<>(4));
> // 1초씩 걸리는 작업 1~15를 한꺼번에(거의 동시에) execute()
> ```
> (가) 받아들여진 작업 수와 거절된 작업 수는? (나) 가장 많을 때 스레드 수는? (다) 처음에 바로 시작하는 작업 번호는? (라) 모두 끝나는 데 약 몇 초?
> **정답**: (가) 받음 **10**, 거절 **5** (나) **6** (다) **1, 2, 3, 8, 9, 10** (라) 약 **2초**
> **해설**: 작업 1\~3은 core 스레드 3개를 만들어 바로 시작해요(①). 4\~7은 큐 4칸으로 가요(②). 8\~10은 큐가 가득이라 추가 스레드를 만들어 바로 시작해요(③, 스레드 6 = max). 11\~15는 거절이에요(④). 처음 1초 동안 1, 2, 3, 8, 9, 10이 돌고, 다음 1초 동안 큐의 4\~7이 돌아 약 2초에 끝나요. 세 번 실행해 모두 `10 5 6 [1, 2, 3, 8, 9, 10] 2s`였어요.

> [!success] ➡️ 다음 노트
> [[14-04_ScheduledExecutorService|14-04 ScheduledExecutorService]] — "5초 뒤에", "1분마다"처럼 시각과 주기를 정해 작업을 돌리는 실행기와, 예외 하나가 주기 작업을 조용히 멈추는 함정을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`ctl` 하나에 담긴 상태와 스레드 수, `execute()`의 재확인, `Worker`와 `getTask`, 다섯 가지 상태) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/14-03/` (`TpeDemo.java`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/14-03
> javac -d out TpeDemo.java
> java -Dstdout.encoding=UTF-8 -Xmx256m -cp out TpeDemo      # ①~⑥ (약 1분)
> java -Dstdout.encoding=UTF-8 -cp out TpeDemo 1             # 하나씩 넣어 보기만
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ①의 큐를 `LinkedBlockingQueue<>(2)`(크기 2로 제한)로 바꿔도 결과가 같은지 확인해 보세요. `LinkedBlockingQueue`라는 이름이 아니라 **크기 제한**이 중요한 거예요.
> 2. ③의 `newFixedThreadPool`을 `new ThreadPoolExecutor(2, 2, 0, SECONDS, new ArrayBlockingQueue<>(1000), new CallerRunsPolicy())`로 바꿔 같은 부하를 줘 보세요. OOM이 나나요? 넣는 쪽의 속도는 어떻게 되나요?
> 3. ⑥을 `Executors.newVirtualThreadPerTaskExecutor()`로 돌려 보세요. 스레드 수를 정하지 않아도 되는 이유와, 그래도 처리량이 초당 200개를 넘지 못하는 이유를 설명해 보세요.

### 🔬 내부 동작

#### `ctl` — 상태와 스레드 수를 정수 하나에

JDK 25 `ThreadPoolExecutor`는 풀의 상태와 스레드 수를 `AtomicInteger` 하나에 담아요.

```java
private final AtomicInteger ctl = new AtomicInteger(ctlOf(RUNNING, 0));
private static final int COUNT_BITS = Integer.SIZE - 3;      // 29
private static final int RUNNING    = -1 << COUNT_BITS;      // 위 3비트 111
private static final int SHUTDOWN   =  0 << COUNT_BITS;      // 000
private static final int STOP       =  1 << COUNT_BITS;      // 001
private static final int TIDYING    =  2 << COUNT_BITS;      // 010
private static final int TERMINATED =  3 << COUNT_BITS;      // 011
```

위 3비트가 상태, 아래 29비트가 스레드 수(최대 약 5억 3,600만)예요. 둘을 한 정수에 담으니 "상태가 RUNNING이고 스레드가 core 미만이면 하나 늘린다"를 CAS **한 번**으로 원자적으로 할 수 있어요(14-10). 상태는 숫자 순서로만 바뀌어요.

- `RUNNING` → (`shutdown()`) → `SHUTDOWN`: 새 작업 거절, 큐는 처리
- `RUNNING`/`SHUTDOWN` → (`shutdownNow()`) → `STOP`: 큐도 버리고 실행 중인 작업에 인터럽트
- → `TIDYING`: 스레드 0개, 큐 비었음 → `terminated()` 훅 실행
- → `TERMINATED`: 끝

#### `execute()`의 재확인

```java
int c = ctl.get();
if (workerCountOf(c) < corePoolSize) {               // ① core 미만
    if (addWorker(command, true)) return;
    c = ctl.get();
}
if (isRunning(c) && workQueue.offer(command)) {      // ② 큐에 넣기
    int recheck = ctl.get();
    if (! isRunning(recheck) && remove(command))     //    그 사이 닫혔으면 되돌리고 거절
        reject(command);
    else if (workerCountOf(recheck) == 0)            //    스레드가 하나도 없으면(core 0인 경우 등) 하나 만듦
        addWorker(null, false);
}
else if (!addWorker(command, false))                 // ③ max까지 새 스레드
    reject(command);                                 // ④ 거절
```

큐에 넣은 뒤 상태를 다시 확인하는 게 눈여겨볼 부분이에요. 큐에 넣는 순간 다른 스레드가 `shutdown()`했을 수도, 마지막 스레드가 죽었을 수도 있어요. core가 0인 풀(캐시 풀이 아닌데 core 0으로 만든 경우)에서는 이 재확인이 없으면 작업이 큐에 들어간 채 아무도 처리하지 않게 돼요.

#### `Worker`와 `getTask()`

각 스레드는 `Worker` 객체에 감싸져 있어요. `Worker`는 `AbstractQueuedSynchronizer`(14-09)를 상속한 **재진입 불가 락**이기도 해요. 작업을 실행하는 동안 이 락을 쥐고 있어서, `shutdown()`은 락을 잡을 수 있는(=노는) 스레드에만 인터럽트를 보내 실행 중인 작업을 방해하지 않아요. 재진입이 안 되게 만든 건, 작업 안에서 `setCorePoolSize()` 같은 메서드가 자기 스레드를 인터럽트하는 걸 막기 위해서예요.

스레드는 `runWorker()` 반복문에서 `getTask()`로 큐에서 일감을 꺼내요. 스레드 수가 core를 넘거나 `allowCoreThreadTimeOut`이면 `workQueue.poll(keepAliveTime)`, 아니면 `workQueue.take()`로 기다려요. `poll`이 시간 초과로 `null`을 돌려주면 스레드가 끝나요. 이게 keepAlive의 정체예요(실습 ⑤).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 5 | `ThreadPoolExecutor`, 거절 정책 4종, `Executors` 팩터리 | JSR-166 |
| 6 | `allowCoreThreadTimeOut` | |
| 19 | `close()` (`ExecutorService` 기본 메서드) | |
| 21 | 가상 스레드 — 막히는 작업을 위해 플랫폼 스레드 풀 크기를 고민할 필요가 줄어듦 | JEP 444 |

### 🔁 다른 언어로 치면

- **C#/.NET**: 런타임의 `ThreadPool`이 하나뿐이고, 스레드 수를 "언덕 오르기" 알고리즘으로 자동 조절해요. 직접 core·max를 정하는 대신 `SetMinThreads`로 최소치만 주는 경우가 많아요.
- **Python**: `ThreadPoolExecutor(max_workers=n)`는 고정 크기 + 크기 제한 없는 큐라서 자바의 `newFixedThreadPool`과 같은 함정이 있어요.
- **Go**: 스레드 풀 대신 고루틴을 쓰고, 동시 실행 수를 제한하려면 "작업자 고루틴 n개 + 버퍼 있는 채널"을 직접 만들어요. 채널의 버퍼 크기가 자바의 유한 큐와 같은 역할을 해요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "max를 늘리면 바쁠 때 스레드가 늘어난다"
> **사실**: 스레드는 **큐에 못 넣을 때만** core를 넘어요. 크기 제한 없는 큐면 max 10을 줘도 스레드는 core(2)에서 멈췄어요(5절).

> [!bug] 🙅 흔한 오해: "스레드 풀에 넣은 작업은 넣은 순서대로 시작한다"
> **사실**: 큐가 가득 찬 뒤 온 작업은 새 추가 스레드를 받아 큐의 작업보다 먼저 시작해요(1, 2, 5, 6, 3, 4). 순서가 중요하면 단일 스레드 실행기나 순서를 보장하는 설계를 쓰세요.

> [!bug] 🙅 흔한 오해: "`newFixedThreadPool`은 크기가 고정이라 안전하다"
> **사실**: 스레드 수는 고정이지만 **큐는 무한**이에요. 넣는 쪽이 빠르면 큐가 메모리를 먹어 128 MiB 힙이 421 ms 만에 바닥났어요.

### 🏭 20년차 실무 노트

- **운영 코드에서 `Executors.newFixedThreadPool`·`newCachedThreadPool`을 보면 큐와 max를 확인하세요.** 알리바바 자바 코딩 가이드처럼 이 팩터리 사용을 금지하는 규칙을 둔 조직도 많아요. 유한한 큐, 명시적인 max, 의도한 거절 정책, 이름 있는 스레드 팩터리를 갖춘 `ThreadPoolExecutor`를 직접 만드세요.
- **풀의 지표를 노출하세요.** `getPoolSize()`, `getActiveCount()`, `getQueue().size()`, `getCompletedTaskCount()`, 거절 횟수(정책을 감싸 세기)를 주기적으로 기록하면, "큐가 차오른다"는 신호를 장애 전에 볼 수 있어요. 마이크로미터 같은 지표 라이브러리가 `ExecutorService` 계측을 제공해요.
- **용도별로 풀을 나누세요(벌크헤드, 14-22).** 느린 외부 API 호출과 빠른 내부 계산이 같은 풀을 쓰면, 느린 쪽이 풀을 다 차지해 빠른 쪽까지 멈춰요.
- **`CallerRunsPolicy`는 강력하지만 호출자를 확인하세요.** 넣는 스레드가 이벤트 루프(네티)나 스케줄러 스레드라면, 그 스레드가 작업을 직접 실행하느라 더 중요한 일을 못 해요.

> [!danger] 🔥 실무 사고 — "트래픽이 몰린 날 서버가 응답 없이 죽었어요"
> **증상**: 대규모 할인 행사 날, 주문 서버의 응답 시간이 수 초에서 수십 초로 늘더니 결국 `OutOfMemoryError`로 죽었어요. 재시작해도 몇 분 뒤 같은 일이 반복됐어요. CPU는 여유가 있었어요.
> **원인**: 주문마다 외부 결제 확인을 `Executors.newFixedThreadPool(20)`에 맡기고 있었어요. 결제사 응답이 평소 50 ms에서 2초로 느려지자 스레드 20개로는 초당 10건밖에 처리하지 못했고, 초당 수백 건씩 들어오는 작업이 **크기 제한 없는 큐**에 쌓였어요(5절). 큐가 수십만 건으로 자라는 동안 응답은 점점 느려졌고, 각 작업이 붙잡은 주문 객체 때문에 힙이 바닥났어요. max를 늘려도 소용없었어요.
> **해결**: `new ThreadPoolExecutor(20, 50, 60, SECONDS, new ArrayBlockingQueue<>(500), 이름 있는 팩터리, 거절 시 "잠시 후 다시" 응답)`으로 바꿨어요. 결제 호출에는 타임아웃(1초)을 걸고, 큐 길이와 거절 횟수를 대시보드에 올렸어요. 이후 같은 상황에서 일부 요청은 빠르게 실패했지만 서버는 살아 있었어요.
> **교훈**: 크기 제한 없는 큐는 과부하를 **늦게, 그리고 치명적으로** 드러내요. 유한한 큐와 거절 정책으로 과부하를 **일찍, 부분적으로** 드러내세요.

### 🎤 면접 포인트

> [!question]- Q. `ThreadPoolExecutor`의 core, max, 큐는 어떻게 동작하나요? `Executors.newFixedThreadPool`을 운영에서 조심해야 하는 이유는?
> **답변 뼈대**: 작업이 들어오면 스레드 수가 core보다 적을 때 새 스레드를 만들어 맡기고, core가 다 차 있으면 큐에 넣고, 큐에 넣을 수 없을 때만 max까지 스레드를 늘리고, 그것도 안 되면 거절 정책을 실행합니다. 그래서 큐가 가득 찬 뒤에 온 작업이 큐에서 기다리던 작업보다 먼저 시작할 수 있습니다. 큐에 크기 제한이 없으면 큐가 가득 차지 않으니 max는 의미가 없고, 처리보다 넣는 속도가 빠르면 큐가 메모리를 계속 먹습니다. `newFixedThreadPool`이 바로 core = max에 크기 제한 없는 `LinkedBlockingQueue`라서, 실험에서 128 MiB 힙이 0.4초 만에 12만 개의 대기 작업으로 가득 차 `OutOfMemoryError`가 났습니다. 반대로 `newCachedThreadPool`은 max가 무한이라 막히는 작업마다 스레드를 만듭니다. 그래서 운영에서는 유한한 큐, 명시적인 max, 의도한 거절 정책을 가진 `ThreadPoolExecutor`를 직접 만듭니다.
> **꼬리 질문** → "스레드 풀 크기는 어떻게 정하나요?" → CPU 계산 위주면 코어 수 정도, 기다림이 많으면 코어 수 × (1 + 대기 시간/계산 시간)을 출발점으로 잡습니다. 2코어에서 대기 90 ms, 계산 10 ms 작업이면 20개인데, 실측해 보니 20개에서 초당 137개, 64개에서 186개로 이론 최대 200에 다가갔습니다. 공식으로 출발하고 부하 테스트로 맞추며, 막히는 작업이 대부분이면 가상 스레드도 검토합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어): `TpeDemo.java`(① 하나씩 7개, ② 무한 큐 vs 유한 큐, ③ 새 JVM `-Xmx128m` 고정 풀 + 캐시 풀 2,000개, ④ 거절 정책 4종, ⑤ keepAlive, ⑥ 스레드 수 8가지), 퀴즈 2(`10 5 6 [1, 2, 3, 8, 9, 10] 2s`, 세 번)
- JDK 25 소스: `java/util/concurrent/ThreadPoolExecutor.java`(`ctl`·상태 상수, `execute()`의 3단계 주석과 재확인, `Worker extends AbstractQueuedSynchronizer`, `getTask`, `processWorkerExit`), `java/util/concurrent/Executors.java`(`newFixedThreadPool`·`newCachedThreadPool`의 본문)
- API 문서: `ThreadPoolExecutor`(Core and maximum pool sizes, Queuing, Rejected tasks 절)
- Brian Goetz 외, 『Java Concurrency in Practice』 8장(스레드 풀 사용: 8.2 크기 정하기, 8.3 설정, 8.3.3 포화 정책)
