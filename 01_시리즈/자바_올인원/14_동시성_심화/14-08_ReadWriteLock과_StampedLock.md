---
id: "14-08"
title: ReadWriteLock과 StampedLock
part: "[[14-00_동시성_심화_지도]]"
level: 3
since: "5"
checked_jdk: 25
status: review
prereq: ["[[14-07_Lock과_ReentrantLock]]", "[[13-10_volatile_완전_정복]]"]
aliases: [ReadWriteLock, ReentrantReadWriteLock, 읽기 쓰기 락, 읽기 락, 쓰기 락, StampedLock, 스탬프 락, 낙관적 읽기, optimistic read, tryOptimisticRead, validate, 락 올리기, 락 내리기, lock upgrade, lock downgrade, tryConvertToWriteLock, 쓰기 기아, writer starvation, 읽기 위주 데이터]
tags: [java/concurrency, level/3, interview]
---

# 14-08. ReadWriteLock과 StampedLock — 읽기는 함께, 쓰기는 혼자

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `ReentrantLock`은 읽든 쓰든 한 번에 한 스레드만 들여보냈어요(14-07).
> **이 노트**는 "읽기끼리는 동시에 해도 된다"를 이용하는 두 락이에요. `ReentrantReadWriteLock`은 읽기 락을 여럿이 함께 쥐게 하고, `StampedLock`은 아예 **락 없이 읽은 뒤 그 사이 쓰기가 있었는지 확인**하는 낙관적 읽기를 줘요. 측정해 보니 생각과 달랐어요. 읽기가 짧으면(long 64개 합) `ReentrantReadWriteLock`이 그냥 `ReentrantLock`보다 **4배 느렸고**, 읽기가 길어야(4,096개) 1.8배 빨랐어요. 낙관적 읽기는 짧은 읽기에서 초당 1억 번으로 가장 빨랐지만, 확인을 빼먹자 100만 번 중 61만 번 깨진 값을 읽었어요. `StampedLock`은 읽는 스레드가 쉬지 않으면 쓰는 쪽이 220 ms씩 기다렸어요.
> **다음**은 이 모든 락의 공통 엔진이에요: [[14-09_AQS|14-09 AQS]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **`ReadWriteLock`은 읽기 락은 여러 스레드가 동시에, 쓰기 락은 혼자만 쥐게 해서 읽기가 많은 데이터의 동시성을 높여요. `StampedLock`은 여기에 "락 없이 읽고 나중에 스탬프로 확인하는" 낙관적 읽기를 더한 빠른 락이지만 재진입이 안 되고 `Condition`도 없어요. 둘 다 읽는 구간이 충분히 길고 읽기가 압도적일 때만 이득이고, 짧은 읽기에선 관리 비용 때문에 오히려 느릴 수 있어요.**

> [!tip] 🏭 자바 공장 비유 — 공장 게시판 열람실
> 공장 게시판(공유 데이터)이 있는 방이에요. `ReentrantLock`은 **한 번에 한 명만** 들어가게 했어요. 그런데 게시판을 **읽기만** 하는 사람들은 서로 방해하지 않으니 같이 들어가도 돼요. `ReadWriteLock`은 열람실 규칙을 바꿔요. 읽는 사람은 여럿이 함께, 게시판을 **고쳐 쓰는** 사람은 아무도 없을 때 혼자 들어가요.
> `StampedLock`의 낙관적 읽기는 더 과감해요. 들어가지도 않고 **창문 너머로** 게시판을 읽은 뒤, 입구의 **방문 번호**(스탬프)가 그대로인지 확인해요. 그 사이 누가 고쳐 쓰러 들어왔다면 번호가 바뀌어 있으니, 그때만 정식으로 들어가 다시 읽어요.
>
> **비유가 깨지는 지점**: 진짜 열람실은 출입 기록에 시간이 거의 안 들지만, 읽기 락은 "지금 몇 명이 읽고 있나"를 모든 스레드가 함께 고치는 **공유 계수기**예요. 읽기가 짧으면 이 계수기를 두고 다투는 비용이 읽는 시간보다 커져서, 한 명씩 들어가는 것보다 느려져요(3절).

## 2. `ReentrantReadWriteLock` — 읽기 락과 쓰기 락

```java
private final ReentrantReadWriteLock rw = new ReentrantReadWriteLock();
private final Map<String, Config> cache = new HashMap<>();

Config get(String key) {
    rw.readLock().lock();                  // 여럿이 동시에
    try { return cache.get(key); }
    finally { rw.readLock().unlock(); }
}

void put(String key, Config c) {
    rw.writeLock().lock();                 // 혼자만 (읽기 락도 모두 풀려야 얻음)
    try { cache.put(key, c); }
    finally { rw.writeLock().unlock(); }
}
```

규칙은 이래요.

| 지금 쥐고 있는 것 | 새 읽기 락 | 새 쓰기 락 |
|---|---|---|
| 아무도 없음 | 됨 | 됨 |
| 읽기 락(여럿) | **됨** | 기다림 |
| 쓰기 락 | 기다림(쓰기 락 주인은 됨) | 기다림(주인은 재진입) |

`ReentrantLock`처럼 재진입이 되고, 공정 모드(`new ReentrantReadWriteLock(true)`)가 있고, 쓰기 락에는 `Condition`도 만들 수 있어요(읽기 락은 안 돼요).

#### 올리기는 안 되고, 내리기는 돼요

읽기 락을 쥔 채 쓰기 락을 얻으려 하면(**올리기**) 어떻게 될까요(실습 ③)?

```
읽기 락 쥔 채 writeLock().tryLock(1초) → false (lock()이었다면 영원히 기다림 — 자기 자신과의 데드락)
쓰기 락 쥔 채 readLock().lock() 후 쓰기 락 해제 → 읽기 락만 남음: 읽기 보유 1 · 쓰기 잠김? false
```

쓰기 락은 **모든 읽기 락이 풀려야** 얻을 수 있는데, 그 읽기 락 중 하나를 내가 쥐고 있으니 영원히 못 얻어요. 두 스레드가 동시에 올리기를 시도하면 서로의 읽기 락을 기다리는 진짜 데드락이 되기도 해요. "읽어 보고 없으면 쓰기"를 하려면 읽기 락을 **놓고** 쓰기 락을 잡은 뒤 **다시 확인**해야 해요(그 사이 다른 스레드가 썼을 수 있으니까요).

반대로 쓰기 락을 쥔 채 읽기 락을 잡고 쓰기 락을 놓는 **내리기**는 돼요. 고친 직후의 값을 다른 쓰기에 방해받지 않고 이어서 읽고 싶을 때 써요.

**핵심 정리** — 읽기 락은 여럿이, 쓰기 락은 혼자(읽기 락도 모두 풀려야). 재진입·공정 모드 있음. 읽기 → 쓰기 **올리기는 자기 데드락**(1초 `tryLock`이 `false`), 쓰기 → 읽기 **내리기는 됨**.

## 3. 정말 빨라질까? — 읽는 구간의 길이가 정해요

읽는 스레드 3개가 쉬지 않고 읽고, 쓰는 스레드 1개가 1 ms마다 쓰는 상황을 1초 동안 돌렸어요. 읽기 한 번은 `long` 배열의 합이에요(실습 ①, 2코어).

| 방식 | 읽기 (64개 합) | 읽기 (4,096개 합) |
|---|---|---|
| `synchronized` | 1,027만 번/초 | 59만 번/초 |
| `ReentrantLock` | **3,174만** | 60만 |
| `ReentrantReadWriteLock` | 735만 | **110만** |
| `StampedLock` 비관적 읽기 | 1,993만 | 91만 |
| `StampedLock` 낙관적 읽기 | 1억 112만 | 134만 |
| 불변 스냅숏 + `volatile` (락 없음) | **1억 2,082만** | **135만** |

두 가지가 보여요.

1. **읽기가 짧으면 `ReadWriteLock`이 오히려 느려요.** 64개 합에서 `ReentrantReadWriteLock`은 `ReentrantLock`의 4분의 1이었어요. 읽기 락을 잡고 놓을 때마다 "읽는 사람 수"를 공유 변수에 CAS로 더하고 빼는데, 읽는 스레드가 여럿이면 그 변수의 캐시 줄을 두고 계속 다퉈요. 게다가 스레드마다 몇 번 잡았는지를 `ThreadLocal`로 따로 세요(🔬). 읽기 자체가 몇십 나노초면 이 관리 비용이 더 커요.
2. **읽기가 길어야 이득이에요.** 4,096개 합(읽기 한 번에 수 μs)에서는 읽기끼리 겹칠 수 있는 이점이 관리 비용을 넘어서 `ReentrantLock`의 1.8배가 됐어요.

그리고 두 경우 모두 **락을 아예 안 쓰는 방법**이 가장 빨랐어요. 데이터를 불변 객체(여기선 새 배열)로 만들고, 쓸 때마다 새 객체를 만들어 `volatile` 참조를 바꾸면(13-10의 패턴 2), 읽는 쪽은 그냥 읽기만 하면 돼요. 쓰기가 드물고 데이터를 통째로 바꿀 수 있다면 이게 먼저예요. `StampedLock`의 낙관적 읽기는 데이터를 통째로 바꾸기 어려울 때(필드를 제자리에서 고쳐야 할 때) 거의 같은 속도를 내는 방법이에요.

**핵심 정리** — 짧은 읽기(64개 합)에선 `ReentrantReadWriteLock`(735만/초)이 `ReentrantLock`(3,174만/초)보다 4배 느렸고, 긴 읽기(4,096개)에서야 1.8배 빨랐다. 가장 빠른 건 락 없는 불변 스냅숏 + `volatile`(1억 2천만/초), 그다음이 `StampedLock` 낙관적 읽기. 측정 없이 `ReadWriteLock`을 고르지 말 것.

## 4. `StampedLock` — 낙관적 읽기

`StampedLock`(자바 8)은 락을 잡을 때 `long` **스탬프**를 돌려주고, 풀 때 그 스탬프를 넘겨요. 세 가지 모드가 있어요.

| 모드 | 메서드 | 뜻 |
|---|---|---|
| 쓰기 | `writeLock()` → 스탬프, `unlockWrite(스탬프)` | 혼자 |
| 비관적 읽기 | `readLock()` → 스탬프, `unlockRead(스탬프)` | 여럿이, 쓰기와는 배타 |
| **낙관적 읽기** | `tryOptimisticRead()` → 스탬프, `validate(스탬프)` | **락을 잡지 않음** — 읽은 뒤 그 사이 쓰기가 없었는지 확인 |

낙관적 읽기의 정석 모양이에요.

```java
double distanceFromOrigin() {
    long stamp = sl.tryOptimisticRead();     // 1. 스탬프만 받음 (락 아님)
    double cx = x, cy = y;                   // 2. 필드를 지역 변수로 복사
    if (!sl.validate(stamp)) {               // 3. 그 사이 쓰기가 있었나?
        stamp = sl.readLock();               // 4. 있었으면 비관적 읽기로 다시
        try { cx = x; cy = y; }
        finally { sl.unlockRead(stamp); }
    }
    return Math.hypot(cx, cy);               // 5. 확인된 복사본으로 계산
}
```

`validate`가 왜 필요한지 확인했어요. 쓰는 스레드가 `x = v; …; y = v;`로 늘 `x == y`를 지키며 계속 바꾸는 동안, 낙관적으로 읽기를 100만 번 했어요(실습 ⑤).

| 방식 | `x ≠ y`를 본 횟수 |
|---|---|
| `tryOptimisticRead()`만, `validate` 안 함 | **609,425번** |
| `validate` 실패 시 `readLock`으로 다시 | 0번 |

낙관적 읽기는 락이 아니라서, 쓰기 도중의 **반쯤 바뀐 값**을 읽을 수 있어요. `validate`가 `false`면 읽은 값을 버려야 해요. 그래서 규칙이 엄격해요. ① 읽은 값은 지역 변수로 복사하고, ② `validate` 전에는 그 값으로 **아무 결정도 하지 않고**(반쯤 바뀐 값으로 배열 인덱스를 계산하면 예외가 날 수도 있어요), ③ 읽는 구간에 부작용이 없어야 해요.

#### 스탬프 다루기

퀴즈 2에서 직접 확인할 규칙이에요. 낙관적 스탬프는 그 뒤에 **쓰기 락이 한 번이라도 잡히면** 무효가 돼요. 비관적 읽기 락은 낙관적 스탬프를 무효로 만들지 않아요. 쓰기 락이 잡혀 있는 동안 `tryOptimisticRead()`는 0(무효 스탬프)을 돌려줘요.

`tryConvertToWriteLock(스탬프)`로 모드를 바꿀 수도 있어요. 혼자 읽던 중이면 읽기 스탬프를 쓰기 스탬프로 바꿔 줘요(실습 ③). `ReentrantReadWriteLock`에서 불가능했던 "올리기"를 실패할 수 있는 시도로 제공하는 거예요.

#### 주의: 재진입 안 됨, `Condition` 없음, 인터럽트

```
StampedLock: writeLock 쥔 채 tryWriteLock(500 ms) → 0 (실패) — writeLock()이었다면 자기 자신을 영원히 기다림
ReentrantReadWriteLock: 쓰기 락 두 번 → 보유 2 (재진입 됨)
StampedLock.asReadLock().newCondition() → UnsupportedOperationException (Condition 없음)
```

`StampedLock`은 **재진입이 안 돼요**(실습 ④). 락을 쥔 채 같은 락을 쓰는 다른 메서드를 부르면 자기 자신을 기다리며 멈춰요. 문서도 "내부 도구용으로, 보호하는 데이터와 메서드를 잘 아는 사람이 쓰라"고 적고 있어요. `Condition`도 없고, `readLock()`·`writeLock()`은 인터럽트에 반응하지 않아요(`readLockInterruptibly()` 등이 따로 있어요).

**핵심 정리** — `StampedLock`은 쓰기·비관적 읽기·낙관적 읽기(락 없이 읽고 `validate`). `validate`를 빼면 100만 번 중 61만 번 깨진 값을 읽었다. 읽은 값은 지역 변수로 복사하고 `validate` 전엔 쓰지 않는다. 재진입 안 됨, `Condition` 없음, 기본 잠금은 인터럽트 무시.

## 5. 쓰는 쪽은 굶지 않을까

읽는 스레드 3개가 쉬지 않고 읽기 락(각 50 μs)을 잡는 동안, 쓰는 스레드가 쓰기 락을 얻기까지 기다린 시간을 쟀어요(실습 ②).

| 락 | 쓰기 락 얻음 | 대기 p50 | 최대 대기 |
|---|---|---|---|
| `ReentrantReadWriteLock()` 비공정 | 200/200 | 1,919 μs | 3,114 μs |
| `ReentrantReadWriteLock(true)` 공정 | 200/200 | **77 μs** | 4,122 μs |
| `StampedLock` | 10/10 | **221,357 μs** | 378,787 μs |

읽기 락이 계속 겹치면 "읽는 사람이 0이 되는 순간"이 잘 오지 않아 쓰는 쪽이 굶을 수 있어요. `ReentrantReadWriteLock`은 비공정 모드에서도 "줄 맨 앞에 쓰는 스레드가 기다리면 새 읽기는 양보한다"는 장치가 있어서(🔬) 2 ms 안팎에 얻었고, 공정 모드는 77 μs에 얻었어요. `StampedLock`은 이 상황에서 쓰기 한 번에 **0.2초 이상** 기다렸어요. 문서에도 "읽기와 쓰기 중 어느 쪽을 일관되게 우선하지 않는다"고만 적혀 있어요. 읽기가 쉬지 않는 데이터에 `StampedLock`의 비관적 읽기를 쓰면 쓰기가 크게 늦어질 수 있으니, 그런 곳에서는 낙관적 읽기를 쓰세요. 낙관적 읽기는 락을 잡지 않으니 쓰는 쪽을 막지 않아요.

**핵심 정리** — 읽기 락이 계속 겹치면 쓰기가 굶을 수 있다. `ReentrantReadWriteLock`은 비공정에서도 2 ms 안팎(공정 77 μs), `StampedLock` 비관적 읽기는 쓰기 한 번에 221 ms를 기다렸다. 쓰기 지연이 중요하면 공정 모드나 낙관적 읽기를.

> [!example]- 🔮 예측해 보기: JDK 25에서 한 스레드가 `ReentrantReadWriteLock`의 읽기 락을 몇 번까지 다시 잡을 수 있을까? (클릭해서 정답 확인)
> **정답**: 2,147,483,647번(`Integer.MAX_VALUE`)이에요. 그다음 번에 `Error: Maximum lock count exceeded`가 나요(실습 ⑥).
> **해설**: JDK 24까지는 `int` 하나를 반으로 나눠 위 16비트에 읽기 수, 아래 16비트에 쓰기 수를 담아서 각각 최대 65,535였어요. JDK 25에서는 `AbstractQueuedLongSynchronizer`(`long` 상태)로 바꿔 32비트씩 나눴어요. 소스의 `SHARED_SHIFT`가 16에서 32로 바뀐 게 그 흔적이에요. 재귀 호출 깊이만큼 읽기 락을 잡는 코드에서 65,535 한도에 걸리던 문제가 사라졌어요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `ReadWriteLock`: 읽기 락은 여럿, 쓰기 락은 혼자 — 읽기 → 쓰기 **올리기는 자기 데드락**, 내리기는 됨
> 2. 짧은 읽기에선 오히려 느림(`ReentrantLock`의 1/4), 긴 읽기에서야 이득(1.8배)
> 3. 가장 빠른 건 락 없는 불변 스냅숏 + `volatile`, 그다음 `StampedLock` 낙관적 읽기
> 4. 낙관적 읽기: `tryOptimisticRead` → 지역 변수로 복사 → `validate` → 실패면 `readLock`으로 다시
> 5. `validate`를 빼면 깨진 값(100만 중 61만 번)
> 6. `StampedLock`: 재진입 안 됨, `Condition` 없음, 쉬지 않는 읽기에 쓰기가 220 ms씩 밀림
> 7. JDK 25: `ReentrantReadWriteLock` 보유 한도 65,535 → 약 21억

## 7. ✅ 스스로 설명해 보기

- [ ] 읽기 락과 쓰기 락이 서로를 막는 규칙을 표로 그릴 수 있다
- [ ] 읽기 락을 쥔 채 쓰기 락을 얻으려 하면 왜 멈추는지 설명할 수 있다
- [ ] `ReadWriteLock`이 `ReentrantLock`보다 느릴 수 있는 이유를 설명할 수 있다
- [ ] 낙관적 읽기의 다섯 단계와 각 단계가 필요한 이유를 말할 수 있다
- [ ] `StampedLock`을 쓸 때 주의할 점 세 가지를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `ReentrantReadWriteLock`의 읽기 락을 쥔 스레드는 쓰기 락을 바로 얻을 수 있다
> B. 쓰기 락을 쥔 채 읽기 락을 잡고 쓰기 락을 놓으면 읽기 락만 남는다
> C. 읽기 위주 데이터에는 `ReadWriteLock`이 항상 `ReentrantLock`보다 빠르다
> D. `StampedLock`의 `tryOptimisticRead()`는 락을 잡지 않으므로 `validate`로 확인해야 한다
> E. `StampedLock`은 재진입이 되므로 락을 쥔 채 같은 락을 쓰는 메서드를 불러도 된다
> **정답**: B, D
> **해설**: 올리기는 자기 데드락이에요(A, 1초 `tryLock`이 `false`). 내리기는 돼요(B). 짧은 읽기에선 4배 느렸어요(C). 낙관적 읽기는 락이 아니라 `validate`가 필수예요(D, 안 하면 61만 번 깨진 값). `StampedLock`은 재진입이 안 돼요(E).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> StampedLock sl = new StampedLock();
> long s1 = sl.tryOptimisticRead();
> boolean v1 = sl.validate(s1);
> long w = sl.writeLock();
> boolean v2 = sl.validate(s1);
> long s0 = sl.tryOptimisticRead();          // 쓰기 락이 잡혀 있는 동안
> sl.unlockWrite(w);
> long s2 = sl.tryOptimisticRead();
> long r = sl.readLock();
> boolean v3 = sl.validate(s2);
> sl.unlockRead(r);
> System.out.println(v1 + " " + v2 + " " + (s0 == 0) + " " + v3 + " " + sl.validate(s1));
> ```
> **정답**: `true false true true false`
> **해설**: 아무 일도 없었으니 `s1`은 유효해요(`true`). 쓰기 락이 잡히는 순간 그 전의 낙관적 스탬프는 무효예요(`false`). 쓰기 락이 잡혀 있는 동안 `tryOptimisticRead()`는 0을 돌려줘요(`true`). 비관적 읽기 락은 낙관적 스탬프를 무효로 만들지 않아요(`true`). 쓰기 락을 풀어도 한번 무효가 된 `s1`은 다시 유효해지지 않아요(`false`). 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[14-09_AQS|14-09 AQS]] — `ReentrantLock`, `ReentrantReadWriteLock`, `Semaphore`, `CountDownLatch`가 모두 올라타 있는 공통 엔진 `AbstractQueuedSynchronizer`의 상태 하나와 대기 줄을 열어 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(상태 하나에 읽기·쓰기 수, 스레드별 읽기 횟수, 쓰기 기아를 막는 휴리스틱, 스탬프의 비트) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/14-08/` (`RwDemo.java`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/14-08
> javac -d out RwDemo.java && java -Dstdout.encoding=UTF-8 -cp out RwDemo     # ①~⑥ (약 1분 30초)
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ①의 읽는 스레드를 1개로 줄여 보세요. `ReentrantReadWriteLock`과 `ReentrantLock`의 차이는 어떻게 되나요? 다툼이 없을 때의 순수한 관리 비용이 보여요.
> 2. ①에서 쓰기를 1 ms가 아니라 쉬지 않고 하게 바꿔 보세요. 낙관적 읽기의 `validate` 실패율과 처리량은 어떻게 되나요?
> 3. ③의 "읽고 없으면 쓰기"를 올리기 없이 올바르게 짜 보세요. 읽기 락을 놓고 쓰기 락을 잡은 뒤 무엇을 다시 확인해야 하나요?

### 🔬 내부 동작

#### 상태 하나에 읽기 수와 쓰기 수

`ReentrantReadWriteLock`도 AQS 위에 있어요(14-09). JDK 25의 `Sync`는 `AbstractQueuedLongSynchronizer`를 상속하고, `long` 상태를 반으로 나눠요.

```java
static final int SHARED_SHIFT   = 32;
static final long SHARED_UNIT    = (1L << SHARED_SHIFT);
static final long MAX_COUNT      = Integer.MAX_VALUE;
static final long EXCLUSIVE_MASK = (1L << SHARED_SHIFT) - 1;
static int sharedCount(long c)    { return (int)(c >>> SHARED_SHIFT); }   // 위 32비트: 읽기 락 수
static int exclusiveCount(long c) { return (int)(c & EXCLUSIVE_MASK); }   // 아래 32비트: 쓰기 락 재진입 수
```

읽기 락을 잡는다는 건 이 상태에 `SHARED_UNIT`을 CAS로 더하는 거예요. 모든 읽는 스레드가 **같은 변수**를 CAS로 고치니, 읽기가 짧고 잦으면 그 캐시 줄이 코어 사이를 계속 오가요(14-20). 3절에서 짧은 읽기가 느렸던 핵심 이유예요. JDK 24까지는 `int` 상태를 16비트씩 나눠 한도가 65,535였어요(🔮).

#### 스레드별 읽기 횟수

상태의 읽기 수는 "전체 읽기 락 수"일 뿐이라, 스레드마다 몇 번 잡았는지는 따로 세야 해요(재진입과 `unlock` 검사용). `HoldCounter`를 `ThreadLocal`에 두고, 첫 번째 읽는 스레드(`firstReader`)와 가장 최근 스레드(`cachedHoldCounter`)는 `ThreadLocal`을 거치지 않도록 캐시해요. 그래도 읽는 스레드가 바뀔 때마다 `ThreadLocal` 조회가 끼어들어 비용이 더해져요. `HoldCounter`는 스레드 참조 대신 스레드 id를 들고 있는데, 소스 주석대로 "쓰레기가 남지 않게" 하려는 거예요(13-14의 `ThreadLocal` 누수 걱정과 같은 맥락).

#### 쓰기 기아를 막는 휴리스틱

비공정 모드에서 새 읽기 요청이 양보할지 정하는 코드예요.

```java
final boolean readerShouldBlock() {
    /* As a heuristic to avoid indefinite writer starvation,
     * block if the thread that momentarily appears to be head
     * of queue, if one exists, is a waiting writer. ... */
    return apparentlyFirstQueuedIsExclusive();
}
```

대기 줄 맨 앞이 쓰는 스레드면 새 읽기는 줄을 서요. 그래서 5절에서 비공정인데도 쓰기가 2 ms 안팎에 들어갔어요. "확률적 효과"라고 주석에 적힌 대로 완벽하진 않지만 무한정 굶지는 않게 해 줘요. `StampedLock`은 이런 약속이 없어서 같은 상황에서 220 ms를 기다렸어요.

#### 스탬프의 비트

`StampedLock`의 상태는 `long` 하나예요. 아래쪽 몇 비트가 읽기 락 수, 그 위 한 비트가 쓰기 락 여부, 나머지가 **버전**이에요. 쓰기 락을 잡거나 풀 때마다 버전이 올라가요. `tryOptimisticRead()`는 쓰기 락이 없으면 현재 상태에서 읽기 수를 지운 값을 스탬프로 돌려주고, `validate(스탬프)`는 "지금 상태의 버전·쓰기 비트가 스탬프와 같은가"를 비교해요. 그래서 쓰기가 한 번이라도 있었으면 `false`, 읽기 락만 오갔으면 `true`예요(퀴즈 2). `validate`는 비교하기 전에 로드 펜스(`U.loadFence()`, `VarHandle.acquireFence()`와 같은 효과)부터 쳐서, 그 앞의 필드 읽기들이 상태 확인보다 뒤로 밀리지 않게 해요. 낙관적으로 읽은 평범한 필드 읽기가 `validate`보다 늦게 일어나면 확인이 무의미해지니까요(13-09의 재정렬). 문서에 따르면 스탬프는 1년 이상 쓰지 않고 들고 있으면 재사용될 수 있어요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 5 | `ReadWriteLock`, `ReentrantReadWriteLock` | JSR-166 |
| 8 | `StampedLock` | JSR-166e |
| 10 | `StampedLock`의 `isWriteLockStamp`·`isReadLockStamp`·`isOptimisticReadStamp`·`isLockStamp` | 소스의 `@since 10` |
| 25 | `ReentrantReadWriteLock`이 `long` 상태로 — 읽기·쓰기 보유 한도 65,535 → `Integer.MAX_VALUE` | |

### 🔁 다른 언어로 치면

- **C/C++**: `pthread_rwlock_t`, C++17의 `std::shared_mutex`(`lock_shared`·`lock`)가 읽기 쓰기 락이에요. 리눅스 커널의 `seqlock`이 `StampedLock`의 낙관적 읽기와 같은 원리(쓰기마다 순번을 올리고 읽은 뒤 순번을 비교)예요.
- **Go**: `sync.RWMutex`가 있고, 쓰기 요청이 대기 중이면 새 읽기를 막아 쓰기 기아를 막아요.
- **C#**: `ReaderWriterLockSlim`이 있고, 올리기 가능한 읽기 락(`EnterUpgradeableReadLock`)을 따로 둬서 올리기 데드락을 피해요.
- **Rust**: `std::sync::RwLock`이 있고, 읽기·쓰기 우선순위는 운영체제 구현에 따라 달라요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "읽기가 많으면 무조건 `ReadWriteLock`"
> **사실**: 읽기가 짧으면 공유 계수기 다툼과 `ThreadLocal` 관리 비용 때문에 `ReentrantLock`보다 4배 느렸어요(3절). 읽기 구간이 충분히 길 때, 측정해서 고르세요. 쓰기가 드물면 불변 스냅숏이 먼저예요.

> [!bug] 🙅 흔한 오해: "읽기 락을 쥐고 있으면 쓰기 락으로 바꿀 수 있다"
> **사실**: `ReentrantReadWriteLock`에서 올리기는 자기 데드락이에요(2절). `StampedLock.tryConvertToWriteLock`은 혼자 읽던 중일 때만 성공하는 **시도**예요.

> [!bug] 🙅 흔한 오해: "낙관적 읽기는 `validate`만 하면 안전하다"
> **사실**: `validate` **전에** 읽은 값으로 무언가를 하면(배열 인덱스 계산, 객체 메서드 호출) 반쯤 바뀐 값 때문에 예외나 잘못된 동작이 날 수 있어요. 지역 변수로 복사만 하고, 확인 뒤에 쓰세요.

### 🏭 20년차 실무 노트

- **읽기 위주 캐시는 먼저 `ConcurrentHashMap`이나 불변 스냅숏을.** 직접 `HashMap` + `ReadWriteLock`으로 만든 캐시는 대개 `ConcurrentHashMap`보다 느리고 코드도 길어요(14-11).
- **`ReadWriteLock`을 쓰기 전에 읽기 구간의 길이를 재 보세요.** 몇십 나노초짜리 읽기라면 이득이 없거나 손해예요. 수 마이크로초 이상, 읽기 비율 90% 이상일 때부터 검토하세요.
- **`StampedLock`은 작은 값 객체 안쪽에만.** 좌표, 범위, 통계처럼 필드 몇 개를 함께 읽는 작은 클래스 안에서, 메서드 하나 안에 락 사용이 끝나는 곳에 써요. 재진입이 안 되니 락을 쥔 채 다른 메서드를 부르는 구조에는 쓰지 마세요.
- **쓰기 지연을 지표로 보세요.** 읽기가 쉬지 않는 데이터에서는 쓰기 대기가 길어질 수 있어요(5절의 220 ms). 설정 갱신 같은 쓰기가 늦게 반영되면 장애가 돼요.

> [!danger] 🔥 실무 사고 — "설정을 바꿨는데 몇 분 동안 반영이 안 돼요"
> **증상**: 실시간 요금 설정을 관리자 화면에서 바꾸면, 트래픽이 많은 시간대에는 몇 분 동안 새 요금이 적용되지 않았어요. 한산할 때는 바로 반영됐어요.
> **원인**: 요금표를 `ReentrantReadWriteLock(false)`로 지키며, 요청마다 읽기 락을 잡고 요금표 전체를 순회하는 무거운 계산(수 ms)을 그 안에서 했어요. 요청이 몰리면 읽기 락이 쉬지 않고 겹쳐 쓰기 락이 오래 기다렸고, 기다리는 동안 관리자 요청 스레드와 그 뒤의 요청들까지 줄을 섰어요(5절의 쓰기 기아에 가까운 상황).
> **해결**: 요금표를 불변 객체로 바꾸고, 갱신은 새 요금표를 만들어 `volatile` 참조를 교체하게 했어요(3절의 스냅숏). 읽는 쪽은 락 없이 참조를 한 번 읽어 그 요금표로 계산했어요. 갱신은 즉시 반영됐고 요청 처리량도 늘었어요.
> **교훈**: `ReadWriteLock`은 읽기가 길수록 쓰기를 오래 막아요. 데이터를 통째로 바꿀 수 있다면 락 대신 불변 스냅숏을 교체하세요.

### 🎤 면접 포인트

> [!question]- Q. `ReadWriteLock`과 `StampedLock`은 언제 쓰나요? 낙관적 읽기는 어떻게 동작하나요?
> **답변 뼈대**: `ReadWriteLock`은 읽기 락은 여러 스레드가 함께, 쓰기 락은 혼자 쥐게 해서 읽기가 많은 데이터의 동시성을 높입니다. 읽기 락을 쥔 채 쓰기 락을 얻는 올리기는 자기 데드락이 되고, 쓰기에서 읽기로 내리기는 됩니다. 다만 읽기 락도 공유 계수기를 CAS로 고치기 때문에 읽기 구간이 짧으면 오히려 느립니다. 실험에서 짧은 읽기는 `ReentrantLock`보다 4배 느렸고 긴 읽기에서 1.8배 빨랐습니다. `StampedLock`은 여기에 낙관적 읽기를 더했습니다. `tryOptimisticRead`로 스탬프만 받고 락 없이 필드를 지역 변수로 복사한 뒤, `validate`로 그 사이 쓰기가 없었는지 확인하고, 있었다면 비관적 읽기 락으로 다시 읽습니다. 쓰기가 드물면 거의 락이 없는 속도가 나오지만, `validate`를 빼면 반쯤 바뀐 값을 읽습니다. 재진입이 안 되고 `Condition`도 없어서 작은 클래스 내부에서만 씁니다.
> **꼬리 질문** → "읽기가 대부분인 설정 데이터라면 무엇을 쓰나요?" → 데이터를 통째로 바꿀 수 있다면 불변 객체로 만들고 `volatile` 참조를 교체하는 방식이 가장 빠르고 간단합니다. 측정에서도 락 없는 스냅숏이 모든 락보다 빨랐습니다. 쓰기가 즉시 반영되고 쓰기 기아도 없습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어): `RwDemo.java`(① 6가지 × 읽기 길이 2가지, ② 쓰기 대기 셋, ③ 올리기·내리기·변환, ④ 재진입·`Condition`, ⑤ 낙관적 읽기 100만 번 × 2, ⑥ 읽기 보유 한도), 퀴즈 2(`true false true true false`, 세 번)
- JDK 25 소스: `java/util/concurrent/locks/ReentrantReadWriteLock.java`(`Sync extends AbstractQueuedLongSynchronizer`, `SHARED_SHIFT = 32`, `HoldCounter`, `readerShouldBlock`의 쓰기 기아 주석, "supports a maximum of Integer.MAX_VALUE"), `java/util/concurrent/locks/StampedLock.java`(재진입 불가·"internal utilities" 문서, "does not consistently prefer readers over writers", 스탬프 재사용 주의); jdk24u의 `ReentrantReadWriteLock.java`(`SHARED_SHIFT = 16`)
- Brian Goetz 외, 『Java Concurrency in Practice』 13.5(읽기-쓰기 락)
