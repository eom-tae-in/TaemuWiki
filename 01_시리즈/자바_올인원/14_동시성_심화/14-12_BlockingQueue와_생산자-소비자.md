---
id: "14-12"
title: BlockingQueue와 생산자-소비자
part: "[[14-00_동시성_심화_지도]]"
level: 3
since: "5"
checked_jdk: 25
status: review
prereq: ["[[14-07_Lock과_ReentrantLock]]", "[[14-11_동시성_컬렉션]]", "[[10-14_Queue·Deque]]"]
aliases: [BlockingQueue, 블로킹 큐, 생산자-소비자, producer-consumer, ArrayBlockingQueue, LinkedBlockingQueue, LinkedBlockingDeque, PriorityBlockingQueue, DelayQueue, SynchronousQueue, LinkedTransferQueue, TransferQueue, put, take, offer, poll, drainTo, 독약, poison pill, 역압, backpressure, 유한 큐]
tags: [java/concurrency, level/3, interview]
---

# 14-12. BlockingQueue와 생산자-소비자 — 기다려 주는 큐

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 여러 스레드가 함께 쓰는 맵과 리스트를 봤어요(14-11). 14-07에서는 `Lock`과 `Condition` 둘로 "가득 차면 기다리고, 비면 기다리는" 버퍼를 직접 만들었어요.
> **이 노트**는 그 버퍼를 JDK가 완성품으로 준 `BlockingQueue`예요. 일을 만드는 스레드(생산자)와 처리하는 스레드(소비자)를 큐 하나로 떼어 놓는 **생산자-소비자** 구조의 표준 부품이에요. 생산자가 소비자보다 10배 빠를 때 크기 제한이 있는 큐는 100개에서 생산자를 멈춰 세웠고, 제한 없는 큐는 2초 만에 17,707개(약 17 MiB)가 쌓였어요. 소비자를 끝낼 때 "독약"을 소비자 수보다 적게 넣으면 남은 소비자는 영원히 기다렸어요.
> **다음**은 큐 말고 스레드끼리 박자를 맞추는 도구들이에요: [[14-13_동기화_도구|14-13 동기화 도구]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **`BlockingQueue`는 비어 있으면 꺼내려는 스레드를, 가득 차 있으면 넣으려는 스레드를 기다리게 하는 스레드 안전한 큐예요. 생산자와 소비자가 서로를 몰라도 큐만 사이에 두면 속도 차이를 흡수하고, 크기 제한이 있는 큐는 소비자가 밀리면 생산자를 자연스럽게 늦춰서(역압) 메모리가 터지는 걸 막아요.**

> [!tip] 🏭 자바 공장 비유 — 공정 사이의 컨베이어 벨트
> 조립 라인(생산자)과 포장 라인(소비자) 사이에 **컨베이어 벨트**(큐)가 있어요. 조립이 빨라도 포장 직원이 벨트에서 집어 가기만 하면 되니, 두 라인은 서로의 속도를 몰라도 돼요.
> 벨트가 비면 포장 직원은 다음 물건이 올 때까지 쉬어요(`take()`). 벨트에 칸이 꽉 차면 조립 직원은 손을 멈추고 자리가 나길 기다려요(`put()`). 칸 수가 정해진 벨트 덕분에 창고가 넘치는 일이 없어요.
> 벨트 길이가 **무한**하면? 조립 라인은 멈추지 않고 계속 올려놓아서, 결국 공장 바닥이 물건으로 뒤덮여요(OOM).
>
> **비유가 깨지는 지점**: 진짜 벨트는 칸이 0개일 수 없지만, `SynchronousQueue`는 **칸이 0개인** 벨트예요. 조립 직원이 물건을 들고 서서 포장 직원이 손을 내밀 때까지 기다리다가 손에서 손으로 넘겨줘요(6절).

## 2. 네 가지 메서드 묶음

`BlockingQueue`는 넣기·꺼내기마다 **실패했을 때의 반응**이 다른 네 묶음을 줘요. 크기 2인 `ArrayBlockingQueue`로 직접 확인했어요(실습 ①).

| 상황 | 예외를 던짐 | 특별한 값 | **기다림** | 시간 제한 |
|---|---|---|---|---|
| 가득 찬 큐에 넣기 | `add` → `IllegalStateException` | `offer` → `false` | `put` → 자리가 날 때까지 | `offer(e, 200 ms)` → 200 ms 뒤 `false` |
| 빈 큐에서 꺼내기 | `remove` → `NoSuchElementException` | `poll` → `null` | `take` → 들어올 때까지 | `poll(200 ms)` → 200 ms 뒤 `null` |
| 맨 앞 보기 | `element` → `NoSuchElementException` | `peek` → `null` | — | — |

`put`과 `take`가 이 인터페이스의 핵심이에요. 기다리는 스레드는 `WAITING` 상태예요(AQS의 `Condition`으로 `park` 중 — 14-09). 둘 다 `InterruptedException`을 던져서, 기다리는 중에 인터럽트로 깨울 수 있어요.

`null`은 넣을 수 없어요(`NullPointerException`). `poll`이 `null`을 "비었음"이라는 뜻으로 돌려주니까요. `ConcurrentHashMap`이 `null`을 막은 이유(14-11)와 같아요.

**핵심 정리** — 실패 반응별 네 묶음: 예외(`add`/`remove`), 특별한 값(`offer`/`poll`), 기다림(`put`/`take`), 시간 제한(`offer`/`poll` + 시간). 생산자-소비자의 핵심은 `put`/`take`. `null` 금지.

## 3. 구현체 고르기

| 구현 | 크기 | 구조 | 특징 |
|---|---|---|---|
| `ArrayBlockingQueue` | **반드시 지정** | 원형 배열 + 락 하나 + `Condition` 둘 | 가장 단순·예측 가능, 공정 모드 선택 |
| `LinkedBlockingQueue` | 지정 안 하면 **`Integer.MAX_VALUE`** | 연결 노드 + 넣기 락·꺼내기 락 따로 | 넣기와 꺼내기가 서로 안 막음, 노드마다 할당 |
| `LinkedBlockingDeque` | 선택 | 양쪽 끝 큐 | 작업 훔치기 같은 양방향용 |
| `PriorityBlockingQueue` | 무제한 | 힙 | 우선순위 순으로 꺼냄 |
| `DelayQueue` | 무제한 | 힙 + 지연 시각 | 정한 시각이 지난 것만 꺼냄 |
| `SynchronousQueue` | **0칸** | 손에서 손으로 | 받는 사람이 있어야 넘겨짐 |
| `LinkedTransferQueue` | 무제한 | 락 없는 연결 큐 | `transfer`: 가져갈 때까지 기다리는 넣기 |

**`LinkedBlockingQueue`의 기본 크기가 사실상 무제한**이라는 게 가장 큰 함정이에요. `Executors.newFixedThreadPool`이 쓰는 큐가 바로 이거라서 14-03에서 OOM을 냈어요.

**핵심 정리** — 기본은 `ArrayBlockingQueue(크기)`. `LinkedBlockingQueue()`는 크기를 안 주면 무제한. 우선순위는 `PriorityBlockingQueue`, 예약은 `DelayQueue`, 직접 넘기기는 `SynchronousQueue`/`LinkedTransferQueue`.

## 4. 크기 제한이 지켜 주는 것 — 역압

생산자는 0.1 ms마다, 소비자는 1 ms마다 하나씩 처리하게 2초 동안 돌렸어요(실습 ②, 원소 하나 1 KiB).

| 큐 | 생산 | 소비 | 2초 시점 큐 | |
|---|---|---|---|---|
| `ArrayBlockingQueue(100)` | 1,894 | 1,794 | **100개** (≈ 100 KiB) | 생산자가 `put`에서 기다림 |
| `LinkedBlockingQueue()` | 19,487 | 1,780 | **17,707개** (≈ 17 MiB) | 계속 쌓임 |

크기 제한이 있는 큐에서 생산자는 소비 속도에 맞춰 **저절로 느려졌어요**(생산 1,894 ≈ 소비 1,794 + 100). 소비자가 밀리면 그 압력이 큐를 거슬러 생산자에게 전해지는 거예요. 이걸 **역압**(backpressure)이라고 해요. 제한 없는 큐에서는 생산자가 원래 속도로 계속 만들었고, 큐는 2초에 17 MiB씩 자랐어요. 몇 시간 돌면 OOM이에요. 게다가 큐 맨 뒤의 일은 17,707번째라 처리되기까지 17초 넘게 기다려요. 메모리뿐 아니라 **지연**도 무한히 늘어나요.

"넣다가 막히면 곤란한" 생산자(웹 요청 스레드 등)라면 `put` 대신 `offer(e, 시간)`으로 잠깐만 기다리고, 실패하면 "지금은 바쁩니다"(HTTP 503 등)로 빨리 거절하는 게 좋아요(14-22).

**핵심 정리** — 크기 제한은 역압: 생산자가 소비 속도로 저절로 늦춰짐(큐 100개 유지). 무제한 큐는 2초에 17 MiB씩 쌓이고 지연도 무한히 늘어남. 막히면 안 되는 생산자는 `offer(시간)` 후 거절.

## 5. 소비자를 끝내는 법

`take()`는 큐가 비면 영원히 기다려요. 그래서 소비자를 끝내는 방법을 미리 정해 둬야 해요.

#### 독약(poison pill)

"이걸 받으면 그만두라"는 약속된 특별한 원소를 넣어요.

```java
record Job(int id) { static final Job POISON = new Job(-1); }

// 소비자
while (true) {
    Job j = queue.take();
    if (j == Job.POISON) break;     // == 비교: 그 객체 하나만 독약
    handle(j);
}

// 끝낼 때 (생산자 쪽)
for (int i = 0; i < consumerCount; i++) queue.put(Job.POISON);   // 소비자 수만큼!
```

```
일 1,000개 + 독약 3개 → 처리 1000개 · 종료 [소비자0:221개, 소비자1:144개, 소비자2:635개] · 남은 큐 0
독약을 1개만 넣으면 → 200 ms 뒤에도 살아 있는 소비자 2명 (take()에서 영원히 기다림)
```

독약은 큐 **맨 뒤**에 들어가니, 앞에 있던 일을 모두 처리한 뒤에 끝나요(실습 ④). 대신 **소비자 수만큼** 넣어야 해요. 하나만 넣으면 그걸 먹은 소비자만 끝나고 나머지는 영원히 기다려요. 생산자가 여럿이면 "모든 생산자가 끝났다"를 먼저 알아야 하니 `CountDownLatch`(14-13) 같은 도구와 함께 써요.

#### 인터럽트

소비자를 `ExecutorService`로 돌리고 있다면 `shutdownNow()`가 모든 일꾼을 인터럽트해요. `take()`가 `InterruptedException`을 던지며 빠져나와요(실습 ⑧).

```
shutdownNow → 1 ms 만에 종료 true · InterruptedException으로 빠져나온 소비자 2명
```

빠르지만 큐에 남은 일은 처리되지 않아요. "남은 일까지 다 하고 끝내기"는 독약, "지금 당장 멈추기"는 인터럽트예요.

**핵심 정리** — 독약: 남은 일을 다 처리하고 끝남, 소비자 수만큼 넣기(1개면 2명이 영원히 대기). 인터럽트(`shutdownNow`): 1 ms 만에 끝나지만 남은 일은 버림.

## 6. 칸이 0인 큐 — `SynchronousQueue`와 `transfer`

```
받는 사람 없이 offer("x") → false · size() 0 · peek() null
put("y")는 받는 스레드가 take()할 때까지 기다림 → 300 ms 뒤 돌아옴
LinkedTransferQueue(소비자는 200 ms·400 ms에 take): put("a")는 0 ms 만에 돌아옴(넣고 끝) · transfer("b")는 401 ms 뒤(누가 가져갈 때까지)
```

`SynchronousQueue`는 저장 공간이 없어요. `put`은 누군가 `take`할 때까지 기다리고, 받을 사람이 없으면 `offer`는 바로 `false`예요(실습 ⑤). `size()`는 항상 0이에요. 쌓아 두지 않고 **직접 넘겨주는**(handoff) 곳에 써요. 대표적인 게 `Executors.newCachedThreadPool`이에요. 놀고 있는 스레드가 없으면 `offer`가 실패하니, 풀은 그때 새 스레드를 만들어요(14-03).

`LinkedTransferQueue`의 `transfer`는 그 둘의 중간이에요. 큐에 넣되, **소비자가 가져갈 때까지** 돌아오지 않아요. 같은 큐에서 `put`은 넣자마자(0 ms), `transfer`는 소비자가 가져간 401 ms 뒤에 돌아왔어요. "확실히 넘겨졌다"를 알아야 할 때 써요.

**핵심 정리** — `SynchronousQueue`: 0칸, `put`은 받는 사람이 올 때까지, 받을 사람 없으면 `offer` 실패(캐시 스레드 풀의 원리). `LinkedTransferQueue.transfer`: 넣고 가져갈 때까지 기다림.

## 7. 우선순위와 지연

```
넣은 순서 보통(5)·긴급(1)·낮음(9)·높음(3) → 꺼낸 순서 [긴급, 높음, 보통, 낮음]
DelayQueue: 바로 poll() → null (아직 아무도 안 익음)
take() 세 번 → 100ms@100ms 200ms@200ms 300ms@300ms
```

`PriorityBlockingQueue`는 `Comparable`(또는 `Comparator`) 순서로 꺼내요. 크기 제한이 없어서 `put`은 기다리지 않아요. 같은 우선순위끼리의 순서는 보장하지 않으니, 넣은 순서가 중요하면 일련번호를 비교 기준에 넣어야 해요.

`DelayQueue`는 원소가 `Delayed`(`getDelay`)를 구현해야 하고, 지연 시간이 지난 것만 꺼내요(실습 ⑥). 100·200·300 ms에 정확히 하나씩 나왔어요. 세션 만료, 재시도 예약처럼 "이 시각 이후에 처리"할 일을 담아요. `ScheduledThreadPoolExecutor`의 `DelayedWorkQueue`(14-04)가 같은 생각의 전용판이에요.

**핵심 정리** — `PriorityBlockingQueue`: 우선순위 순, 무제한, 같은 순위끼리는 순서 보장 없음. `DelayQueue`: 시각이 지난 것만(100·200·300 ms 정확).

> [!example]- 🔮 예측해 보기: 소비자가 `take()`로 하나씩 꺼내는 것과, `take()`로 하나를 꺼낸 뒤 `drainTo(buf, 255)`로 있는 만큼 한꺼번에 가져가는 것 중 어느 쪽이 얼마나 빠를까요? (클릭해서 정답 확인)
> **정답**: `drainTo`가 1.6배 빨랐어요(실습 ⑦, 200만 개).
> ```
> take() 하나씩                       213 ms
> take() 하나 + drainTo(buf, 255)    133 ms (한 번에 평균 163.7개)
> ```
> **해설**: `take()`는 원소 하나마다 락을 잡고 놓아요. `drainTo`는 락을 **한 번** 잡고 있는 만큼(최대 255개) 옮겨요. 평균 164개씩 가져갔으니 락 횟수가 약 160분의 1로 줄었어요. 처음의 `take()`는 큐가 비었을 때 기다리기 위한 것이에요. DB에 여러 건을 한 번에 쓰는 배치 소비자에 딱 맞는 모양이에요.

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 네 묶음: `add`/`remove`(예외) · `offer`/`poll`(값) · `put`/`take`(기다림) · `offer`/`poll`+시간
> 2. 기본은 `ArrayBlockingQueue(크기)` — `LinkedBlockingQueue()`는 무제한이라 위험
> 3. 크기 제한 = 역압: 생산자가 저절로 늦춰짐. 무제한이면 2초에 17 MiB씩 쌓임
> 4. 끝내기: 독약은 소비자 수만큼(남은 일 처리), 인터럽트는 즉시(남은 일 버림)
> 5. `SynchronousQueue` 0칸 handoff, `transfer`는 가져갈 때까지 기다리는 넣기
> 6. `PriorityBlockingQueue` 우선순위, `DelayQueue` 예약 시각
> 7. 배치 소비는 `take()` + `drainTo` (1.6배)

## 9. ✅ 스스로 설명해 보기

- [ ] `put`/`take`, `offer`/`poll`, `add`/`remove`의 차이를 가득 찬 큐·빈 큐 기준으로 말할 수 있다
- [ ] 크기 제한 없는 큐가 위험한 두 가지 이유(메모리, 지연)를 설명할 수 있다
- [ ] 독약으로 소비자 여럿을 끝낼 때 주의할 점을 말할 수 있다
- [ ] `SynchronousQueue`가 어디에 쓰이는지 예를 들 수 있다
- [ ] `drainTo`가 빠른 이유를 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `new LinkedBlockingQueue<>()`는 기본 크기 16으로 만들어진다
> B. 가득 찬 `ArrayBlockingQueue`에 `offer(e)`를 부르면 자리가 날 때까지 기다린다
> C. 소비자 4명을 독약으로 끝내려면 독약 4개를 넣어야 한다
> D. `SynchronousQueue`의 `size()`는 언제나 0이다
> E. `PriorityBlockingQueue`는 우선순위가 같은 원소를 넣은 순서대로 꺼낸다
> **정답**: C, D
> **해설**: 기본 크기는 `Integer.MAX_VALUE`예요(A). `offer`는 바로 `false`예요. 기다리는 건 `put`(B). 독약은 먹은 소비자 하나만 끝내요(C). 저장 공간이 없어요(D). 같은 우선순위의 순서는 보장하지 않아요(E).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> ArrayBlockingQueue<Integer> q = new ArrayBlockingQueue<>(2);
> boolean a = q.offer(1);
> q.add(2);
> boolean b = q.offer(3);
> String c;
> try { q.add(4); c = "ok"; } catch (IllegalStateException e) { c = "ISE"; }
> Integer d = q.poll();
> Integer e = q.peek();
> boolean f = q.offer(5, 10, TimeUnit.MILLISECONDS);
> System.out.println(a + " " + b + " " + c + " " + d + " " + e + " " + f + " " + q + " " + q.remainingCapacity());
> ```
> **정답**: `true false ISE 1 2 true [2, 5] 0`
> **해설**: 크기 2에 1, 2를 넣으면 가득 차요. `offer(3)`은 `false`, `add(4)`는 `IllegalStateException`. `poll()`은 맨 앞 1을 꺼내고, `peek()`은 다음 맨 앞 2를 보기만 해요. 자리가 하나 났으니 `offer(5, 10 ms)`는 바로 성공해요. 큐는 `[2, 5]`, 남은 자리 0이에요. 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[14-13_동기화_도구|14-13 동기화 도구]] — `CountDownLatch`, `CyclicBarrier`, `Semaphore`, `Phaser`, `Exchanger`로 "다 모이면 출발", "동시에 N명까지만" 같은 박자를 맞춰요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(락 하나 vs 락 둘, 처리량 측정, 자바 21의 `SynchronousQueue` 재작성) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/14-12/` (`BqDemo.java`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/14-12
> javac -d out BqDemo.java && java -Dstdout.encoding=UTF-8 -cp out BqDemo     # ①~⑧ (약 1분)
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ②의 `LinkedBlockingQueue()`를 `-Xmx64m`으로 10분 돌려 보세요. 몇 분 만에 OOM이 나나요? 같은 코드를 `new LinkedBlockingQueue<>(100)`으로 바꾸면요?
> 2. ④에서 생산자를 3명으로 늘려 보세요. 각 생산자가 끝날 때 독약을 넣으면 무엇이 틀어지나요? `CountDownLatch`로 "모든 생산자 끝"을 기다린 뒤 독약을 넣게 고쳐 보세요.
> 3. ⑦의 `drainTo` 최대 개수를 255에서 15, 1023으로 바꿔 보세요. 평균 몇 개씩 가져가고 시간은 어떻게 변하나요?

### 🔬 내부 동작

#### 락 하나 vs 락 둘

`ArrayBlockingQueue`는 14-07에서 직접 만든 버퍼와 똑같아요. `ReentrantLock` 하나와 `Condition` 둘(`notEmpty`, `notFull`)이고, 넣기와 꺼내기가 같은 락을 써요. 배열을 미리 잡아 두니 넣을 때 할당이 없어요. 생성자의 `fair` 인자로 공정 락(14-07)을 고를 수 있어요.

`LinkedBlockingQueue`는 소스 주석대로 **"두 락 큐"**(two lock queue) 알고리즘의 변형이에요. 넣기는 `putLock`, 꺼내기는 `takeLock`으로 따로 잠가서 생산자와 소비자가 서로를 막지 않아요. 개수는 `AtomicInteger count`로 함께 세요. 대신 넣을 때마다 노드를 할당하고, 한쪽이 다른 쪽의 `Condition`을 깨우려면 그 락을 잡아야 해서, 깨우기를 연쇄시키는(cascading notifies) 요령을 써요.

#### 처리량은 2코어에서 흔들려요

100만 개를 넘긴 시간(실습 ③, 3번 중 가장 빠른 값, 두 번 실행)이에요.

| 큐 | 1생산·1소비 | 4생산·4소비 |
|---|---|---|
| `ArrayBlockingQueue(1024)` | 229\~231 ms | 100\~106 ms |
| `LinkedBlockingQueue(1024)` | 209\~243 ms | 213\~276 ms |
| `LinkedTransferQueue` | 154\~173 ms | 137\~145 ms |
| `SynchronousQueue` | 588\~647 ms | 360\~395 ms |

락이 둘인 `LinkedBlockingQueue`가 이론상 유리해 보이지만, 2코어에서는 큐 구현보다 **스레드가 언제 잠들고 깨느냐**가 시간을 좌우했어요(재우고 깨우기 한 번이 수십 μs — 14-09). 락 없는 `LinkedTransferQueue`가 꾸준히 빨랐고, 매번 생산자와 소비자가 만나야 하는 `SynchronousQueue`가 가장 느렸어요. 큐를 고를 때 처리량 차이는 대개 두 배 안쪽이니, **크기 제한과 의미**(무제한인가, 직접 넘기는가)로 먼저 고르고, 필요하면 실제 부하로 재세요.

#### 자바 21의 `SynchronousQueue` 재작성

JDK 20까지의 `SynchronousQueue`는 1,168줄짜리 독자 구현(Scherer·Lea·Scott의 이중 스택·이중 큐)이었어요. JDK 21에서 Doug Lea가 `LinkedTransferQueue`를 정비하면서 `SynchronousQueue`를 그 위에 다시 지었어요. JDK 25 소스는 590줄이고, 안쪽의 `Transferer`가 `LinkedTransferQueue`를 상속해 공정(FIFO) 모드는 그대로, 비공정(LIFO) 모드만 추가로 구현해요(jdk20u·jdk21u 소스 비교). 둘 다 가상 스레드에서 운반 스레드를 붙잡지 않도록 `park` 기반으로 기다려요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 5 | `BlockingQueue`, `ArrayBlockingQueue`, `LinkedBlockingQueue`, `PriorityBlockingQueue`, `DelayQueue`, `SynchronousQueue` | JSR-166 |
| 6 | `BlockingDeque`, `LinkedBlockingDeque` | |
| 7 | `TransferQueue`, `LinkedTransferQueue` | 소스 `@since 1.7` |
| 21 | `SynchronousQueue`를 `LinkedTransferQueue` 위에 재작성; `DelayQueue.remove()` 등 "익은 맨 앞" 의미를 문서에 명시 | jdk20u·jdk21u 비교, 소스 `@since 21` |

### 🔁 다른 언어로 치면

- **Go**: 채널(`make(chan T, 100)`)이 바로 크기 제한 있는 블로킹 큐예요. `make(chan T)`(버퍼 0)는 `SynchronousQueue`와 같아요. 끝내기는 독약 대신 `close(ch)`로 하고, 받는 쪽은 `for v := range ch`가 자연스럽게 끝나요.
- **Python**: `queue.Queue(maxsize=100)`의 `put`/`get`, 끝내기용 `task_done`/`join`.
- **C#**: `BlockingCollection<T>`(크기 제한, `CompleteAdding`으로 끝내기), 최신에는 `System.Threading.Channels`.
- **Kotlin**: 코루틴의 `Channel(capacity = 100)`.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`LinkedBlockingQueue`는 크기 제한이 있는 큐다"
> **사실**: 크기를 안 주면 `Integer.MAX_VALUE`라 사실상 무제한이에요. 실습 ②에서 2초 만에 17,707개가 쌓였어요. 항상 크기를 명시하세요.

> [!bug] 🙅 흔한 오해: "`size()`가 0이면 다음 `take()`는 기다린다"
> **사실**: `size()`를 본 직후 다른 생산자가 넣을 수 있어요. `if (q.isEmpty()) … else q.take()` 같은 확인 후 행동은 깨져요. `poll(시간)`처럼 한 번에 하는 메서드를 쓰세요.

> [!bug] 🙅 흔한 오해: "`InterruptedException`은 잡아서 무시하면 된다"
> **사실**: `take()`가 인터럽트로 깨어났다는 건 "그만두라"는 신호예요. 무시하고 다시 `take()`하면 `shutdownNow()`로도 끝나지 않는 스레드가 돼요. 루프를 빠져나오거나, 최소한 `Thread.currentThread().interrupt()`로 상태를 되살려 두세요(13-04).

### 🏭 20년차 실무 노트

- **비동기 로깅·이벤트 발행은 크기 제한 + 넘칠 때 정책.** 로그 큐가 가득 찼을 때 요청 스레드가 `put`에서 막히면 서비스 전체가 느려져요. `offer`로 넣고 실패하면 버리고 버린 개수를 지표로 남기는 게 일반적이에요(Logback의 `AsyncAppender`도 큐가 차면 낮은 레벨 로그를 버리는 옵션이 있어요).
- **배치 소비자 = `take()` + `drainTo` + 최대 대기 시간.** "100건이 모이거나 50 ms가 지나면 한 번에 쓰기"는 `poll(50 ms)`로 첫 건을 기다리고 `drainTo(buf, 99)`로 나머지를 모아요.
- **큐 길이와 대기 시간을 지표로.** `size()`는 추정치지만 추세를 보기에는 충분해요. 큐 길이가 계속 늘면 소비자가 못 따라가는 거예요. 원소에 넣은 시각을 담아 두면 "큐에서 기다린 시간"을 잴 수 있어요.

> [!danger] 🔥 실무 사고 — "배포할 때마다 마지막 몇 초의 주문 알림이 사라져요"
> **증상**: 주문이 들어오면 알림 작업을 `LinkedBlockingQueue`에 넣고, 소비자 4개가 메일·푸시를 보냈어요. 배포로 서버를 내릴 때마다 직전 주문 몇십 건의 알림이 가지 않았어요.
> **원인**: 종료 훅에서 `executor.shutdownNow()`를 불렀어요. 소비자들은 `InterruptedException`으로 즉시 빠져나왔고, 큐에 남아 있던 알림은 그대로 버려졌어요. 큐가 무제한이라 바쁜 시간에는 수백 건이 쌓여 있기도 했어요.
> **해결**: 종료 순서를 ① 새 주문 받기 중단 → ② 큐에 소비자 수만큼 독약 → ③ `awaitTermination(30초)` → ④ 그래도 안 끝나면 `shutdownNow()`와 남은 큐를 `drainTo`로 꺼내 DB의 "재발송 대기"에 저장으로 바꿨어요. 큐에도 크기 제한(1,000)을 걸어, 넘치면 바로 재발송 대기 테이블로 보내게 했어요.
> **교훈**: 메모리 큐는 프로세스와 함께 사라져요. 끝낼 때는 남은 일을 처리하거나 어딘가에 옮겨 둬야 하고, 잃으면 안 되는 일은 애초에 메시지 브로커나 DB 같은 지속되는 큐에 두세요.

### 🎤 면접 포인트

> [!question]- Q. 생산자-소비자 패턴을 `BlockingQueue`로 어떻게 구현하고, 어떤 점을 주의하나요?
> **답변 뼈대**: 생산자는 `put`, 소비자는 `take`로 큐를 사이에 두면, 큐가 가득 차면 생산자가, 비면 소비자가 기다려 속도 차이를 흡수합니다. 큐는 반드시 크기 제한이 있는 것을 씁니다. `ArrayBlockingQueue(n)`이나 크기를 준 `LinkedBlockingQueue(n)`이요. 크기 제한이 생산자를 소비 속도로 늦추는 역압 역할을 하고, 무제한 큐는 메모리와 대기 시간이 끝없이 늘어 OOM으로 이어집니다. 실험에서 무제한 큐는 2초 만에 17 MiB가 쌓였습니다. 종료는 남은 일을 처리하려면 소비자 수만큼 독약을 넣고, 즉시 멈추려면 인터럽트를 씁니다. 막히면 안 되는 생산자는 `offer`에 시간 제한을 주고 실패 시 거절합니다.
> **꼬리 질문** → "`ArrayBlockingQueue`와 `LinkedBlockingQueue`의 차이는요?" → `ArrayBlockingQueue`는 미리 잡은 배열과 락 하나로 넣기·꺼내기를 함께 잠그고 크기가 필수입니다. `LinkedBlockingQueue`는 노드를 할당하고 넣기 락과 꺼내기 락을 분리해 생산자와 소비자가 서로를 덜 막지만, 크기를 안 주면 무제한입니다. 처리량 차이는 환경에 따라 다르니 측정해서 정하고, 우선은 크기 제한 여부로 고릅니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어): `BqDemo.java`(① 메서드 묶음, ② 역압 2초, ③ 처리량 4종 × 2조건, 두 번 실행, ④ 독약, ⑤ `SynchronousQueue`·`transfer`, ⑥ 우선순위·지연, ⑦ `drainTo`, ⑧ `shutdownNow`), 퀴즈 2(`true false ISE 1 2 true [2, 5] 0`, 세 번)
- JDK 25 소스: `java/util/concurrent/ArrayBlockingQueue.java`(락 하나, `notEmpty`/`notFull`), `LinkedBlockingQueue.java`("two lock queue", `putLock`/`takeLock`), `SynchronousQueue.java`(`Transferer extends LinkedTransferQueue`), `DelayQueue.java`(`@since 21`), `LinkedTransferQueue.java`(`@since 1.7`)
- jdk20u·jdk21u의 `SynchronousQueue.java` 비교(1,168줄 → 590줄)
- Maged Michael, Michael Scott, 「Simple, Fast, and Practical Non-Blocking and Blocking Concurrent Queue Algorithms」, PODC 1996(두 락 큐)
- Brian Goetz 외, 『Java Concurrency in Practice』 5.3(생산자-소비자), 7.2.3(독약)
