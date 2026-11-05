---
id: "14-07"
title: Lock과 ReentrantLock
part: "[[14-00_동시성_심화_지도]]"
level: 3
since: "5"
checked_jdk: 25
status: review
prereq: ["[[13-06_synchronized와_모니터]]", "[[13-08_wait·notify]]", "[[13-12_데드락·라이브락·기아]]"]
aliases: [Lock, ReentrantLock, 재진입 락, 명시적 락, explicit lock, tryLock, lockInterruptibly, 공정 락, fair lock, 비공정 락, Condition, await, signal, signalAll, newCondition, 꼬리 지연, synchronized vs ReentrantLock, lock unlock finally, getHoldCount, getQueueLength]
tags: [java/concurrency, level/3, interview]
---

# 14-07. Lock과 ReentrantLock — synchronized가 못 하는 네 가지

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 실행과 결과 묶음(14-02~06)을 마쳤어요. 이제 **락** 묶음이에요. 13장에서 `synchronized`로 임계 영역을 지켰고(13-06), 데드락을 피하려면 기다림에 한계를 두라고 했어요(13-12).
> **이 노트**는 그 한계를 주는 `ReentrantLock`이에요. `synchronized`와 같은 재진입 배타 락이지만, 시간 제한(`tryLock`), 인터럽트로 중단(`lockInterruptibly`), 공정성, 조건 여러 개(`Condition`)를 줘요. 대가도 있어요. `finally`에서 `unlock()`을 빼먹자 **스레드가 죽은 뒤에도 락이 계속 잠겨** 다른 스레드가 1초를 기다려도 못 얻었어요. 공정 락은 획득 횟수가 13분의 1로 줄었지만 최악의 대기는 절반으로 줄었어요. `Condition` 둘로 만든 버퍼는 생산자·소비자 한 쌍일 때 5.7배 빨랐지만, 스레드 8개가 칸 4개를 다툴 때는 오히려 느렸어요.
> **다음**은 읽기가 많을 때 쓰는 락이에요: [[14-08_ReadWriteLock과_StampedLock|14-08 ReadWriteLock과 StampedLock]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **`ReentrantLock`은 `synchronized`처럼 한 번에 한 스레드만 들어가게 하는 재진입 락이에요. 대신 `lock()`·`unlock()`을 직접 부르고, 기다리지 않거나 정해진 시간만 기다리는 `tryLock`, 인터럽트로 기다림을 그만두는 `lockInterruptibly`, 오래 기다린 순서를 지키는 공정 모드, 조건별 대기실인 `Condition`을 쓸 수 있어요. 직접 풀어야 하니 반드시 `try`/`finally`에서 `unlock()`해요.**

> [!tip] 🏭 자바 공장 비유 — 자동문 열쇠 vs 관리인이 있는 출입문
> `synchronized`는 **자동문**이에요. 들어가면 잠기고, 어떤 이유로든(정상 퇴장이든 사고든) 나가면 자동으로 열려요. 그 대신 문 앞에서 기다리는 사람은 "10분만 기다리고 갈게요"도, "급한 일이 생겼으니 그만 기다릴게요"도 못 해요.
> `ReentrantLock`은 **관리인이 있는 출입문**이에요. 관리인에게 "지금 비었으면 들어갈게요, 아니면 그냥 갈게요"(`tryLock()`), "5분만 기다려 볼게요"(`tryLock(5분)`), "호출이 오면 그만 기다릴게요"(`lockInterruptibly`)라고 말할 수 있어요. "먼저 온 사람부터"(공정)도 정할 수 있고, 안쪽에 **용도별 대기실**(`Condition`)을 여러 개 둘 수도 있어요.
> 대신 이 문은 **자동으로 열리지 않아요.** 나갈 때 직접 열쇠를 돌려놔야 해요(`unlock()`). 사고로 쓰러진 채 열쇠를 들고 있으면 문은 영원히 잠겨요.
>
> **비유가 깨지는 지점**: 진짜 관리인은 문 안의 사람이 쓰러지면 알아채지만, `ReentrantLock`은 주인 스레드가 **죽어도** 락을 풀어 주지 않아요(실습 ①의 `TERMINATED`인데 `Locked by thread worker`).

## 2. 기본 모양 — `lock`은 `try` 밖, `unlock`은 `finally`

```java
private final ReentrantLock lock = new ReentrantLock();

void transfer(...) {
    lock.lock();                 // try 밖에서 — lock()이 실패하면 unlock()하면 안 되니까
    try {
        // 임계 영역
    } finally {
        lock.unlock();           // 예외가 나도 반드시
    }
}
```

`synchronized` 블록은 예외로 빠져나가도 바이트코드의 예외 처리기가 `monitorexit`을 해 줘요(13-06). `ReentrantLock`은 그런 장치가 없어요. 예외가 났는데 `unlock()`을 못 부르면 어떻게 될까요(실습 ①)?

```
worker 예외: ArrayIndexOutOfBoundsException
worker는 TERMINATED · 락은? isLocked=true · 다른 스레드가 1초 tryLock → false
toString: java.util.concurrent.locks.ReentrantLock@2a139a55[Locked by thread worker]
```

스레드는 끝났는데 락은 **죽은 스레드의 이름으로** 계속 잠겨 있어요. 이 락을 쓰는 모든 스레드가 영원히 기다려요. 그래서 `lock()` 바로 다음 줄은 반드시 `try`, `unlock()`은 반드시 `finally`예요. `lock()`을 `try` 안에 넣지 않는 건, `lock()` 자체가 실패했을 때 `finally`가 쥐지도 않은 락을 풀려다 `IllegalMonitorStateException`을 내지 않게 하려는 거예요.

재진입은 `synchronized`와 같아요. 같은 스레드가 다시 `lock()`하면 보유 횟수가 늘고, 그만큼 `unlock()`해야 풀려요(`getHoldCount()`, 13-06의 퀴즈와 같은 규칙).

**핵심 정리** — `lock()`은 `try` 밖에서, `unlock()`은 `finally`에서. 안 그러면 예외 한 번에 락이 영원히 잠긴다(스레드가 `TERMINATED`여도 `Locked by thread worker`). 재진입 규칙은 `synchronized`와 같다.

## 3. `synchronized`가 못 하는 네 가지

#### ① 기다리지 않거나, 정한 만큼만 기다리기 — `tryLock`

다른 스레드가 300 ms 쥐고 있는 락에 시도해 봤어요(실습 ②).

```
tryLock()            → false (0.006 ms)
tryLock(100 ms)      → false (100 ms 기다림)
tryLock(500 ms)      → true (200 ms 만에 얻음 — 주인이 놓자마자)
```

`tryLock()`은 바로 답해요. `tryLock(시간)`은 그 시간까지만 기다리고, 그 안에 풀리면 바로 얻어요. 13-12에서 본 것처럼 데드락의 "점유 대기"를 깨는 도구예요. 못 얻으면 쥔 것을 놓고 물러날 수 있으니까요(무작위 백오프와 함께, 13-12의 라이브락 주의).

> 참고: `tryLock()`(시간 없는 버전)은 공정 모드여도 **줄을 무시하고** 비어 있으면 바로 가져가요. 공정성을 지키려면 `tryLock(0, SECONDS)`를 쓰세요(API 문서).

#### ② 인터럽트로 기다림을 그만두기 — `lockInterruptibly`

락을 기다리는 스레드에 인터럽트를 보냈어요(실습 ③).

| 기다리는 방법 | 기다리는 상태 | 인터럽트 100 ms 뒤 |
|---|---|---|
| `lock()` | `WAITING` | **아직 기다리는 중** |
| `lockInterruptibly()` | `WAITING` | `InterruptedException`으로 빠져나옴 |
| `synchronized` | `BLOCKED` | **아직 기다리는 중** |

`lock()`과 `synchronized`는 인터럽트를 받아도 표시만 켜고 계속 기다려요. `lockInterruptibly()`로 기다리면 빠져나와 정리할 수 있어요. 취소 가능한 작업(14-05의 `cancel(true)`, 14-02의 `shutdownNow()`)이 락을 기다리다 멈추게 하려면 이걸 써야 해요. 상태도 다르게 보여요. `ReentrantLock`으로 기다리는 스레드는 `BLOCKED`가 아니라 `WAITING`(`LockSupport.park`)이에요(13-03).

#### ③ 공정성 — 처리량과 꼬리 지연의 맞바꿈

`new ReentrantLock(true)`는 공정 락이에요. 오래 기다린 스레드부터 차례로 줘요. 13-06과 13-12에서는 처리량이 크게 줄고 독차지가 줄어드는 걸 봤어요. 이번에는 **기다린 시간의 분포**를 쟀어요. 스레드 4개가 1초 동안 락을 잡았다 놓았어요(실습 ④).

| 락 | 획득 횟수 | 대기 p50 | 대기 p99 | 최대 대기 |
|---|---|---|---|---|
| 비공정 (기본) | **1,627,721** | 0.0 μs | 0.1 μs | **12,007 μs** |
| 공정 | 126,928 | 29.2 μs | 78.7 μs | 5,213 μs |

비공정 락은 거의 모든 획득이 기다림 없이 일어났어요. 막 풀린 락을 그 자리에 있던 스레드가 바로 가져가니까요(끼어들기). 그 대신 운 나쁜 스레드는 12 ms까지 밀렸어요. 공정 락은 매번 줄을 선 다음 스레드를 깨워 넘겨주느라 모두가 조금씩(30 μs쯤) 기다리고 처리량이 13분의 1이 됐지만, 최악의 대기는 절반 이하였어요.

그래서 기본값은 비공정이에요. 대부분은 처리량이 중요하고, 기아는 드물어요. 기아가 실제로 문제가 되는 곳(오래 기다리면 시간 초과가 나는 요청 처리 등)에서만 공정 락을 측정해 보고 고르세요.

#### ④ 조건별 대기실 — `Condition`

`synchronized`의 대기실(웨이트 셋)은 객체당 하나라, 생산자와 소비자가 같은 대기실에서 기다리고 `notifyAll()`로 모두를 깨워야 했어요(13-08). `ReentrantLock.newCondition()`은 같은 락에 대기실을 여러 개 만들어요.

```java
final ReentrantLock lock = new ReentrantLock();
final Condition notFull  = lock.newCondition();    // 생산자가 기다리는 곳
final Condition notEmpty = lock.newCondition();    // 소비자가 기다리는 곳

void put(int x) throws InterruptedException {
    lock.lock();
    try {
        while (count == items.length) notFull.await();     // wait()에 해당
        items[tail] = x; tail = (tail + 1) % items.length; count++;
        notEmpty.signal();                                  // 소비자 하나만 깨움
    } finally { lock.unlock(); }
}
```

`await()`·`signal()`·`signalAll()`이 `wait()`·`notify()`·`notifyAll()`이에요. 규칙도 같아요. 락을 쥐고 불러야 하고(안 그러면 `IllegalMonitorStateException`, 실습 ⑤), `while`로 조건을 다시 확인하고, 가짜 깨움이 있을 수 있어요. 조건별로 대기실이 나뉘어 있으니, 같은 조건의 스레드만 모여 있어 `signal()` 하나로도 안전해요(13-08의 "`notify()`가 안전한 두 조건").

두 방식의 버퍼를 비교했어요(실습 ⑤).

| 상황 | `synchronized` + `notifyAll` | `Lock` + `Condition` 둘 + `signal` |
|---|---|---|
| 생산자 1 · 소비자 1 · 칸 1,024 · 200만 개 | 950 ms | **168 ms** |
| 생산자 4 · 소비자 4 · 칸 4 · 20만 개 | **2,165 ms** | 3,599 ms |

한 쌍이 큰 버퍼를 쓸 때는 `Condition` 쪽이 5.7배 빨랐어요(`ArrayBlockingQueue`가 바로 이 구조예요). 하지만 2코어에서 스레드 8개가 칸 4개를 다툴 때는 오히려 느렸어요. 스레드가 코어보다 훨씬 많으면 거의 모든 동작이 "잠들고 깨우기"가 되는데, `synchronized`의 모니터는 잠들기 전에 잠깐 기다려 보는(적응형 스핀) 반면 `Condition`의 `await`는 곧바로 잠들고 깨우는 비용을 내기 때문이에요. **"`Condition`이 늘 빠르다"가 아니라, 상황마다 측정해야 해요.**

**핵심 정리** — `synchronized`가 못 하는 넷: `tryLock`(즉시 0.006 ms / 시간 제한), `lockInterruptibly`(인터럽트로 탈출, `lock()`·`synchronized`는 계속 기다림), 공정성(처리량 13분의 1, 최악 대기 12 ms → 5 ms), `Condition`(조건별 대기실: 1:1 큰 버퍼에서 5.7배 빠름, 8스레드·칸 4에선 느림).

## 4. `ReentrantLock`이 알려 주는 것

`synchronized`는 "누가 쥐고 있나", "몇 명이 기다리나"를 코드에서 알 수 없어요. `ReentrantLock`은 알려 줘요(실습 ⑥).

```
getHoldCount=2 · isHeldByCurrentThread=true · getQueueLength=3 · hasQueuedThread(waiter-0)=true · isFair=false
waiter-0의 ThreadInfo: 상태 WAITING · 기다리는 것 java.util.concurrent.locks.ReentrantLock$NonfairSync@87aac27 · 주인 main
toString: java.util.concurrent.locks.ReentrantLock@65ab7765[Locked by thread main]
```

`isHeldByCurrentThread()`는 "이 메서드는 락을 쥔 채로 불려야 한다"를 확인하는 단정문(`assert lock.isHeldByCurrentThread();`)에 좋아요. `getQueueLength()`는 대략적인 대기자 수라 지표나 경보에 써요(정확한 값이 아니라 추정치예요). 스레드 덤프에서도 `- parking to wait for <0x…> (a java.util.concurrent.locks.ReentrantLock$NonfairSync)`로 보여서, `findDeadlockedThreads()`가 `synchronized`와 마찬가지로 데드락을 찾아 줘요(13-12).

## 5. 무엇을 쓸까

| 필요한 것 | 선택 |
|---|---|
| 짧은 임계 영역, 특별한 기능 필요 없음 | **`synchronized`** — 간단하고, 풀기를 잊을 일이 없고, 경합 세기에선 더 빨랐어요(14-01: 560 vs 1,763 ms) |
| 시간 제한·중단 가능한 대기 | `ReentrantLock` + `tryLock(시간)`·`lockInterruptibly()` |
| 기아를 줄여야 함 | `ReentrantLock(true)` — 처리량을 내주고 꼬리 지연을 얻음 |
| 조건이 여럿인 대기 | `ReentrantLock` + `Condition` 여러 개 (또는 `BlockingQueue` 등 완성품) |
| 락 상태를 지표·단정문으로 | `ReentrantLock`의 조회 메서드 |
| 읽기가 대부분 | `ReadWriteLock`·`StampedLock`(14-08) |

"`ReentrantLock`이 더 고급이니 더 빠르다"는 자바 5 시절의 이야기예요. 지금은 **기능이 필요할 때** 고르세요. 자바 24부터는 `synchronized`도 가상 스레드를 캐리어에 고정하지 않아서(JEP 491, 14-16), 그 이유로 `ReentrantLock`으로 바꿀 필요도 사라졌어요.

> [!example]- 🔮 예측해 보기: `Condition.signal()`을 받은 스레드는 곧바로 실행될까? `signal()` 직후 `hasWaiters(c)`와 `hasQueuedThread(t)`는? (클릭해서 정답 확인)
> **정답**: 곧바로 실행되지 않아요. `signal()`은 그 스레드를 조건 대기실에서 **락의 대기 줄로 옮길 뿐**이라, `hasWaiters(c)`는 `false`, `hasQueuedThread(t)`는 `true`가 돼요.
> **해설**: `synchronized`의 `notify()`가 웨이트 셋에서 엔트리 셋으로 옮기기만 하는 것과 같아요(13-08). 깨운 스레드가 `unlock()`해야 옮겨진 스레드가 락을 얻고 `await()`에서 돌아와요. 퀴즈 2에서 직접 확인해요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `lock()` → `try` → `finally { unlock(); }` — 빼먹으면 죽은 스레드 이름으로 영원히 잠김
> 2. `tryLock()`·`tryLock(시간)`: 기다리지 않거나 정한 만큼만 (데드락의 점유 대기를 깸)
> 3. `lockInterruptibly()`: 인터럽트로 기다림을 그만둠 (`lock()`·`synchronized`는 계속 기다림)
> 4. 공정 락: 처리량 1/13, 최악 대기 12 ms → 5 ms — 기본은 비공정
> 5. `Condition`: 조건별 대기실 — `await`·`signal`·`signalAll`, 규칙은 `wait`·`notify`와 같음
> 6. `Condition`이 늘 빠른 건 아님(1:1 큰 버퍼 5.7배 빠름, 8스레드·칸 4에선 느림)
> 7. 기능이 필요할 때 `ReentrantLock`, 아니면 `synchronized`

## 7. ✅ 스스로 설명해 보기

- [ ] `lock()`을 `try` 밖에, `unlock()`을 `finally`에 두는 이유를 설명할 수 있다
- [ ] `synchronized`로는 못 하고 `ReentrantLock`으로는 되는 것 네 가지를 말할 수 있다
- [ ] 공정 락과 비공정 락의 처리량·대기 시간 차이를 설명할 수 있다
- [ ] `Condition`을 여러 개 두면 좋은 점과 `wait`/`notify`와 같은 규칙을 말할 수 있다
- [ ] `synchronized`와 `ReentrantLock` 중 무엇을 고를지 기준을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `ReentrantLock`을 쥔 스레드가 예외로 끝나면 락은 자동으로 풀린다
> B. `lock()`으로 기다리는 스레드는 인터럽트를 받으면 `InterruptedException`으로 빠져나온다
> C. 공정 락은 비공정 락보다 처리량이 낮지만 최악의 대기 시간을 줄일 수 있다
> D. `Condition.await()`는 해당 락을 쥐지 않은 상태에서 부르면 `IllegalMonitorStateException`이 난다
> E. 공정 모드의 `ReentrantLock`에서 `tryLock()`(시간 없는 버전)도 줄 선 순서를 지킨다
> **정답**: C, D
> **해설**: `unlock()`을 안 부르면 스레드가 죽어도 잠겨 있어요(A, `Locked by thread worker`). 그건 `lockInterruptibly()`이고 `lock()`은 계속 기다려요(B). 공정 락은 처리량 1/13, 최악 대기 12 ms → 5 ms였어요(C). 락 없이 `await()`하면 예외예요(D). 시간 없는 `tryLock()`은 공정 모드여도 끼어들어요(E, `tryLock(0, …)`을 쓰면 순서를 지켜요).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> ReentrantLock lock = new ReentrantLock();
> Condition c = lock.newCondition();
> StringBuilder sb = new StringBuilder();
> Thread t = new Thread(() -> {
>     lock.lock();
>     try { sb.append("A"); c.await(); sb.append("C"); }
>     catch (InterruptedException e) { }
>     finally { lock.unlock(); }
> });
> t.start();
> Thread.sleep(100);
> lock.lock();
> try {
>     sb.append("B");
>     System.out.print(lock.hasWaiters(c) + " ");
>     c.signal();
>     sb.append("D");
>     System.out.print(lock.getHoldCount() + " " + lock.hasWaiters(c) + " " + lock.hasQueuedThread(t) + " ");
> } finally { lock.unlock(); }
> t.join();
> System.out.println(sb + " " + lock.isLocked());
> ```
> **정답**: `true 1 false true ABDC false`
> **해설**: `t`가 `await()`로 락을 놓고 조건 대기실에 들어가니 `main`이 락을 얻고, 그때 `hasWaiters(c)`는 `true`예요. `signal()`은 `t`를 조건 대기실에서 락의 대기 줄로 옮기기만 해서, 직후엔 `hasWaiters(c)`가 `false`, `hasQueuedThread(t)`가 `true`예요. `main`이 `D`를 쓰고 `unlock()`해야 `t`가 락을 얻어 `C`를 써요(13-08 퀴즈의 `ABDC`와 같은 원리). 마지막엔 아무도 안 쥐고 있어 `false`예요. 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[14-08_ReadWriteLock과_StampedLock|14-08 ReadWriteLock과 StampedLock]] — 읽기는 여럿이 동시에, 쓰기만 혼자 하게 하는 락과, 아예 락 없이 읽고 나중에 확인하는 낙관적 읽기를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`ReentrantLock` = AQS 위의 얇은 껍데기, 비공정 끼어들기의 코드, `Condition`의 두 줄) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/14-07/` (`LockDemo.java`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/14-07
> javac -d out LockDemo.java && java -Dstdout.encoding=UTF-8 -Xmx1g -cp out LockDemo     # ①~⑥ (약 30초)
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ①을 `synchronized`로 바꿔 같은 예외를 내 보세요. 다른 스레드가 곧바로 들어갈 수 있나요? 바이트코드(`javap -c`)에서 그 이유를 찾아 보세요.
> 2. ④의 임계 영역 안 작업(20번 스핀)을 2,000번으로 늘리면 공정·비공정의 차이가 어떻게 바뀌나요?
> 3. ⑤의 4·4·칸 4 경우를 `ArrayBlockingQueue(4)`로 돌려 보세요. 직접 만든 `Condition` 버퍼보다 빠른가요?

### 🔬 내부 동작

#### `ReentrantLock` = AQS 위의 얇은 껍데기

`ReentrantLock`의 거의 모든 일은 안쪽의 `Sync`(`AbstractQueuedSynchronizer`를 상속)가 해요. AQS는 `int state` 하나와 대기 스레드 줄을 관리하는 엔진이에요(14-09). `ReentrantLock`에서 `state`는 **보유 횟수**예요. 0이면 비어 있고, 주인이 다시 잡으면 1씩 늘어요. `getHoldCount()`가 그 값이고, 주인은 `exclusiveOwnerThread` 필드에 있어요(`toString`의 `Locked by thread …`). 13-12에서 `findDeadlockedThreads()`가 `ReentrantLock` 데드락을 찾을 수 있었던 건, 기다리는 스레드의 "블로커"(이 `Sync` 객체)에서 주인 스레드를 알아낼 수 있기 때문이에요.

#### 비공정 끼어들기의 코드

JDK 25의 `NonfairSync`는 `lock()`에서 줄을 보기 전에 먼저 `state`를 0에서 1로 CAS해 봐요(`initialTryLock`). 성공하면 줄에 누가 있든 바로 가져가요. 실패하면 그때 AQS의 줄에 서요. `FairSync`의 `initialTryLock`은 CAS하기 전에 `hasQueuedThreads()`로 "줄에 기다리는 스레드가 있나"를 확인하고, 있으면 줄 뒤에 서요(줄에 선 뒤의 획득 시도는 `hasQueuedPredecessors()`로 "내 앞에 누가 있나"를 봐요). 이 한 번의 확인이 실습 ④의 13배 차이를 만들어요. 비공정은 막 락을 놓은 스레드가 캐시에 남은 상태 그대로 다시 잡을 수 있지만, 공정은 매번 잠든 스레드를 깨워 넘겨줘야 하니까요(깨우기 + 캐시 이동).

#### `Condition`의 두 줄

`newCondition()`이 돌려주는 `ConditionObject`는 자기만의 대기 줄(조건 줄)을 가져요. `await()`는 ① 현재 스레드를 조건 줄에 넣고, ② 락을 **완전히** 놓고(보유 횟수를 기억해 둔 채), ③ 잠들어요. `signal()`은 조건 줄의 첫 스레드를 꺼내 **락의 대기 줄**로 옮겨요. 그 스레드는 락을 다시 얻으면 기억해 둔 보유 횟수를 되돌리고 `await()`에서 돌아와요. 퀴즈 2에서 `signal()` 직후 `hasWaiters(c)`가 `false`, `hasQueuedThread(t)`가 `true`였던 게 이 "줄 옮기기"예요. `synchronized`의 웨이트 셋 → 엔트리 셋(13-08)과 구조가 똑같고, 다만 조건 줄을 여러 개 둘 수 있을 뿐이에요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 5 | `Lock`, `ReentrantLock`, `Condition`, `ReadWriteLock`, AQS | JSR-166 |
| 6 | HotSpot의 `synchronized` 최적화(적응형 스핀, 락 굵게 하기 등)로 성능 차이가 크게 줄어듦 | |
| 21 | 가상 스레드 — `synchronized` 안에서 막히면 캐리어를 고정, `ReentrantLock`은 고정 안 함 | JEP 444 |
| 24 | `synchronized`도 가상 스레드를 고정하지 않음 — `ReentrantLock`으로 바꿀 이유 하나가 사라짐 | JEP 491 |

### 🔁 다른 언어로 치면

- **C/C++(POSIX)**: `pthread_mutex_t`가 `Lock`, `pthread_mutex_trylock`·`pthread_mutex_timedlock`이 `tryLock`, `pthread_cond_t`가 `Condition`이에요. 기본 뮤텍스는 재진입이 안 되고 `PTHREAD_MUTEX_RECURSIVE`로 바꿔야 해요. C++의 `std::unique_lock`은 소멸자에서 풀어 줘서(RAII) `finally`를 잊을 일이 없어요.
- **C#**: `lock` 문이 `synchronized`, `Monitor.TryEnter(obj, 시간)`이 `tryLock`이에요. 자바의 `Condition`처럼 조건을 여러 개 두는 표준 도구는 없어요.
- **Go**: `sync.Mutex`는 재진입이 안 되고(같은 고루틴이 두 번 잡으면 데드락), `TryLock`은 1.18에 들어왔지만 "쓸 일이 드물다"고 문서에 적혀 있어요. 조건은 `sync.Cond`예요.
- **Python**: `threading.RLock`이 재진입 락, `acquire(timeout=…)`이 `tryLock`, `threading.Condition`이 `Condition`이에요. `with lock:`으로 쓰면 자동으로 풀려요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`ReentrantLock`이 `synchronized`보다 빠르다"
> **사실**: 지금 HotSpot에서는 비슷하거나 `synchronized`가 빠른 경우가 많아요. 경합 세기에서 `ReentrantLock` 1,763 ms, `synchronized` 560 ms였어요(14-01). 기능이 필요할 때 고르세요.

> [!bug] 🙅 흔한 오해: "공정 락이면 모든 스레드가 공평하게 빨리 처리된다"
> **사실**: 공평하게 **조금씩 기다릴** 뿐, 전체 처리량은 13분의 1로 줄었어요. 최악의 대기만 줄었어요(12 ms → 5 ms).

> [!bug] 🙅 흔한 오해: "스레드가 죽으면 그 스레드가 쥔 락도 풀린다"
> **사실**: `synchronized`는 블록을 빠져나갈 때 풀리지만, `ReentrantLock`은 `unlock()`을 불러야만 풀려요. 죽은 스레드의 이름으로 영원히 잠겨 있었어요(2절).

### 🏭 20년차 실무 노트

- **`lock()` 다음 줄이 `try`가 아니면 리뷰에서 막으세요.** 사이에 다른 코드가 끼면(로그 한 줄이라도) 그 코드에서 예외가 날 때 락이 새요. 정적 분석 도구들이 이 패턴을 검사해 줘요.
- **잠금과 해제를 한 메서드 안에.** 한 메서드에서 `lock()`하고 다른 메서드에서 `unlock()`하는 설계는 반드시 어디선가 새요. 꼭 필요하면 `AutoCloseable`로 감싸 `try-with-resources`를 쓰세요.
- **기다림에는 늘 상한을.** 외부 요청을 처리하는 코드에서 락을 기다린다면 `tryLock(시간)`으로 상한을 두고, 못 얻으면 빠르게 실패하세요. 무한 대기는 장애를 퍼뜨려요.
- **락 대기를 지표로.** `getQueueLength()`를 주기적으로 기록하면 "락 경합이 늘고 있다"는 신호를 미리 볼 수 있어요. 공정성은 그 지표의 꼬리를 보고 결정하세요.

> [!danger] 🔥 실무 사고 — "특정 상품만 주문이 영원히 멈춰요"
> **증상**: 상품별 재고 락(`ConcurrentHashMap<Long, ReentrantLock>`)을 쓰는 주문 서비스에서, 어느 날부터 특정 상품 몇 개의 주문 요청만 응답 없이 쌓였어요. 다른 상품은 정상이었고, 재시작하면 풀렸다가 며칠 뒤 다시 생겼어요.
> **원인**: 재고 차감 메서드가 `lock.lock()` 다음에 `log.debug("차감 시작 {}", item.getName())`을 하고 그다음에 `try`가 있었어요. 상품 이름이 `null`인 데이터가 들어온 날, 로그 포맷팅에서 예외가 났고(커스텀 포매터의 버그), `try`에 들어가기 전이라 `finally`의 `unlock()`이 불리지 않았어요(2절). 그 상품의 락이 요청 스레드의 이름으로 영원히 잠겼어요.
> **해결**: `lock()` 바로 다음 줄을 `try`로 바꾸고, 락 획득을 `tryLock(2, SECONDS)`로 바꿔 못 얻으면 "잠시 후 다시" 응답을 주게 했어요. 락별 `getQueueLength()`가 일정 수를 넘으면 경보가 울리게 했어요.
> **교훈**: `ReentrantLock`은 `synchronized`처럼 알아서 풀리지 않아요. `lock()`과 `try` 사이에는 **아무것도** 두지 마세요.

### 🎤 면접 포인트

> [!question]- Q. `synchronized`와 `ReentrantLock`의 차이는 무엇이고, 언제 `ReentrantLock`을 쓰나요?
> **답변 뼈대**: 둘 다 재진입 가능한 배타 락이고 같은 메모리 가시성을 보장합니다. `synchronized`는 언어 기능이라 블록을 벗어나면 예외가 나도 자동으로 풀리고 코드가 간단합니다. `ReentrantLock`은 `lock()`·`unlock()`을 직접 부르는 대신 네 가지 기능을 더 줍니다. 기다리지 않거나 시간 제한을 두는 `tryLock`, 인터럽트로 기다림을 그만두는 `lockInterruptibly`, 오래 기다린 순서대로 주는 공정 모드, 같은 락에 조건별 대기실을 여러 개 두는 `Condition`입니다. 그래서 데드락을 피하려 기다림에 한계를 두거나, 취소 가능한 작업이 락을 기다리거나, 조건이 여럿인 대기가 필요할 때 씁니다. 대신 `unlock()`을 반드시 `finally`에서 불러야 하고, 빼먹으면 스레드가 죽어도 락이 영원히 잠깁니다. 성능은 요즘 HotSpot에서 비슷하거나 `synchronized`가 나은 경우가 많아서, 기능이 필요할 때만 고릅니다.
> **꼬리 질문** → "공정 락은 언제 쓰나요?" → 처리량을 내주고 최악의 대기 시간을 줄이고 싶을 때입니다. 측정해 보니 스레드 4개에서 공정 락은 획득 횟수가 13분의 1로 줄었지만, 최악의 대기는 12 ms에서 5 ms로 줄었습니다. 기본은 비공정이고, 기아가 실제 문제로 확인될 때만 씁니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어): `LockDemo.java`(① `unlock` 누락, ② `tryLock` 셋, ③ 인터럽트 셋, ④ 공정성 4스레드 1초, ⑤ 버퍼 두 설정 × 3회, ⑥ 조회 메서드), 퀴즈 2(`true 1 false true ABDC false`, 세 번)
- JDK 25 소스: `java/util/concurrent/locks/ReentrantLock.java`(`Sync`, `NonfairSync.initialTryLock`의 "first attempt is unguarded", `FairSync.initialTryLock`의 `hasQueuedThreads`), `java/util/concurrent/locks/AbstractQueuedSynchronizer.java`(`ConditionObject`의 `await`·`signal`)
- API 문서: `ReentrantLock`(`tryLock()`이 공정 설정을 따르지 않는다는 설명과 `tryLock(0, TimeUnit.SECONDS)` 권고), `Lock`(권장 사용 관용구), `Condition`
- Brian Goetz 외, 『Java Concurrency in Practice』 13장(명시적 락: 13.1 `Lock`과 `ReentrantLock`, 13.3 공정성, 13.4 `synchronized`와 `ReentrantLock` 중 고르기), 14.3(명시적 조건 객체)
