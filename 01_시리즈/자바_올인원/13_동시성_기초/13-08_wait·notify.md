---
id: "13-08"
title: wait·notify
part: "[[13-00_동시성_기초_지도]]"
level: 3
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[13-06_synchronized와_모니터]]", "[[13-03_스레드_생명주기와_6가지_상태]]", "[[13-04_스레드_제어]]"]
aliases: [wait, notify, notifyAll, Object.wait, 조건 대기, guarded block, 가드 블록, 웨이트 셋, wait set, 가짜 깨움, spurious wakeup, IllegalMonitorStateException, 생산자-소비자, producer-consumer, bounded buffer, 유한 버퍼, notify vs notifyAll, 신호 놓침, missed signal, lost wakeup, Condition, await, signal, signalAll, wait 반복문]
tags: [java/concurrency, level/3, interview]
---

# 13-08. wait·notify — 조건이 맞을 때까지 기다리기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 모니터에는 입구의 줄(엔트리 셋) 말고도 `wait()` 대기실(웨이트 셋)이 있다고 했어요(13-06). 13-07의 퀴즈에서는 `wait()` 한 번에 모니터가 부풀려지는 것도 봤어요.
> **이 노트**는 그 대기실을 써서 "큐에 원소가 생길 때까지", "자리가 날 때까지"처럼 **조건을 기다리는** 법을 봐요. 규칙은 세 가지예요. 락을 쥐고 부르고, `while`로 다시 확인하고, 특별한 이유가 없으면 `notifyAll()`을 쓰세요. 이 규칙을 하나씩 어겨 봤어요. `if`로 확인하자 20번 중 20번 `NoSuchElementException`이 났어요. `notify()`로 하나만 깨우자 생산자 2·소비자 2짜리 상자가 10번 중 10번 멈췄어요. 신호를 먼저 보내고 조건 없이 `wait()`하면 영원히 기다렸어요. 그리고 직접 만든 버퍼는 `ArrayBlockingQueue`보다 3.7배 느렸어요.
> **다음**은 이 장의 핵심, 스레드 사이에서 값이 보이는 규칙인 자바 메모리 모델이에요: [[13-09_자바_메모리_모델(JMM)|13-09 자바 메모리 모델(JMM)]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · 🎬 애니메이션

## 1. 한 문장으로, 그리고 비유

> **`wait()`는 쥐고 있던 모니터를 내려놓고 그 객체의 대기실에서 잠드는 것이고, `notify()`·`notifyAll()`은 대기실의 스레드를 깨워 입구의 줄로 돌려보내는 거예요. 깨어난 스레드는 락을 다시 얻은 뒤 기다리던 조건을 다시 확인해야 해서, `wait()`는 늘 `synchronized` 안의 `while` 반복 속에서 불러요.**

> [!tip] 🏭 자바 공장 비유 — 작업실 옆 휴게실과 호출 벨
> 포장 작업실(모니터)에 들어갔는데 포장할 물건이 없어요. 작업실을 계속 차지하고 기다리면 물건을 가져올 사람도 못 들어오죠. 그래서 **열쇠를 문에 걸어 두고 옆 휴게실(웨이트 셋)에서 쉬어요**(`wait`). 물건을 가져온 직원이 작업실에서 물건을 놓고 **호출 벨**(`notifyAll`)을 누르면, 휴게실의 직원들은 다시 작업실 **입구 줄**에 서요. 벨을 누른 직원이 나가야 차례로 들어갈 수 있어요. 들어가서는 **물건이 정말 있는지 다시 확인**해요. 먼저 들어간 동료가 이미 가져갔을 수도 있으니까요.
>
> **비유가 깨지는 지점**: 진짜 호출 벨은 누른 사람만 울리지만, 자바의 대기실에서는 **아무도 벨을 안 눌렀는데 깨는 일**(가짜 깨움)도 명세상 허용돼요. 그리고 벨을 휴게실에 아무도 없을 때 누르면 그 소리는 사라져요. 나중에 휴게실에 들어간 직원은 그 벨을 못 들어요(5절).

## 2. 그림으로 먼저

🎬 그림으로 먼저 봐요.

![[13-08_waitnotify.svg]]

> [!note] 🎬 장면 해설
> ① 소비자 C가 `synchronized (q)`로 들어왔는데 큐가 비었어요. `while (q.isEmpty()) q.wait();`예요.
> ② `wait()`는 락을 내려놓고 웨이트 셋으로 가서 잠들어요(`WAITING`).
> ③ 생산자 P가 들어와 원소를 넣고 `notifyAll()`을 해요. C는 대기실에서 입구 줄로 옮겨져 `BLOCKED`가 돼요.
> ④ P가 블록을 나가 락을 놓아야 C가 락을 다시 얻고 `wait()`에서 돌아와요.
> ⑤ C는 `while`로 조건을 다시 확인하고, 원소가 있으니 꺼내요.
> ⑥ `if`로 확인했다면, 둘이 함께 깨어났을 때 둘째는 빈 큐에서 꺼내다 실패해요.
> ⑦ `notify()`는 하나만 깨워요. 엉뚱한 쪽을 깨우면 네 스레드가 모두 대기실에서 잠들 수 있어요.
> ⑧ 실측 정리예요.

## 3. 기본 모양 — 락을 쥐고, `while`로 기다리고, 바꾼 뒤 깨우기

```java
// 기다리는 쪽
synchronized (q) {
    while (q.isEmpty())        // ① 조건이 맞지 않는 동안
        q.wait();              // ② 락을 놓고 잠들기 — 깨어나면 락을 다시 쥔 채 여기서 돌아옴
    Item it = q.removeFirst(); // ③ 조건이 맞으니 행동
}

// 조건을 바꾸는 쪽
synchronized (q) {
    q.add(item);               // 상태를 바꾸고
    q.notifyAll();             // 기다리는 쪽에 알림
}
```

이 모양을 **가드 블록**(guarded block)이라고 해요. 세 부분이 다 필요해요.

**락을 쥐고 불러요.** `wait`·`notify`·`notifyAll`은 그 객체의 모니터를 쥔 스레드만 부를 수 있어요. 밖에서 부르면 둘 다 `IllegalMonitorStateException`이었어요(실습 ①). 이유가 있어요. "조건 확인 → 잠들기" 사이에 다른 스레드가 조건을 바꾸고 신호를 보내면, 신호를 놓친 채 잠들 수 있어요(13-05의 확인 후 행동). 확인과 잠들기를 같은 락 안에서 하고, `wait()`가 **락을 놓는 것과 잠드는 것을 한 번에** 해 주기 때문에 그 틈이 없어요.

**`wait()`는 락을 놓고, `notify()`는 놓지 않아요.** C가 `wait()` 중일 때 `main`은 같은 락에 4 μs 만에 들어갔어요. 반대로 `main`이 `notify()`한 뒤 락을 200 ms 더 쥐자, C는 201 ms 뒤에야 깨어났어요(실습 ②). `notify`는 대기실의 스레드를 입구 줄로 옮길 뿐이고(`WAITING` → `BLOCKED`, 13-03), 락은 `synchronized` 블록이 끝날 때 풀려요. 그래서 상태를 바꾸고 알린 뒤에는 블록을 빨리 빠져나와요.

**`while`로 다시 확인해요.** 깨어났다고 조건이 맞는다는 보장이 없어요. 다음 절에서 볼게요.

**핵심 정리** — 가드 블록 = `synchronized` 안에서 `while (!조건) wait();` 후 행동, 조건을 바꾼 쪽은 같은 락 안에서 `notifyAll()`. 락 없이 부르면 `IllegalMonitorStateException`. `wait()`는 락을 놓고(다른 스레드가 4 μs 만에 진입) 잠들며, `notify()`는 락을 놓지 않아 깨어난 스레드는 블록이 끝날 때까지 기다린다(201 ms).

## 4. 왜 `while`인가

깨어난 스레드가 조건을 다시 확인해야 하는 이유는 세 가지예요.

1. **다른 스레드가 먼저 가져가요.** `notifyAll()`은 대기실의 모두를 깨우고, 그들은 하나씩 들어와요. 먼저 들어간 스레드가 원소를 가져가면 뒤에 들어온 스레드에게는 조건이 다시 거짓이에요.
2. **같은 대기실을 다른 조건이 함께 써요.** 생산자는 "자리가 남"을, 소비자는 "원소가 있음"을 같은 객체의 대기실에서 기다려요. 소비자를 깨우려던 `notifyAll()`이 생산자도 깨워요.
3. **가짜 깨움.** 자바 명세와 `Object.wait` 문서는 `notify`도 인터럽트도 시간 초과도 없이 깨어나는 **가짜 깨움**(spurious wakeup)을 허용해요. 운영체제의 조건 변수가 그렇게 동작할 수 있기 때문이에요.

소비자 둘이 기다리는데 원소 하나만 넣고 `notifyAll()`을 해 봤어요(실습 ③, 20번).

```
if (q.isEmpty()) wait();     → NoSuchElementException 20번
while (q.isEmpty()) wait();  → NoSuchElementException 0번
```

`if`는 깨어난 뒤 조건을 다시 보지 않으니, 첫 소비자가 원소를 가져간 뒤 들어온 둘째가 빈 큐에서 꺼내다 예외가 났어요. 20번 모두요. `while`이면 둘째는 다시 비었음을 보고 대기실로 돌아가요.

**핵심 정리** — 깨어나도 조건이 맞는다는 보장이 없다(먼저 가져감, 다른 조건의 대기자, 가짜 깨움). `if`로 확인하자 20번 중 20번 `NoSuchElementException`, `while`이면 0번. `wait()`는 언제나 `while` 안에서.

## 5. `notify`와 `notifyAll`, 그리고 신호 놓침

#### `notify()`는 하나만 — 엉뚱한 쪽을 깨우면

`notify()`는 대기실에서 **아무나 하나**만 깨워요. 누구를 깨울지는 정해져 있지 않아요. 생산자 2·소비자 2가 칸 하나짜리 상자로 4만 개를 옮기게 했어요(실습 ④, 10번).

```java
synchronized void put(int v) throws InterruptedException {
    while (item != null) wait();
    item = v;
    notify();                  // ← notifyAll()과 비교
}
synchronized int take() throws InterruptedException {
    while (item == null) wait();
    int v = item; item = null;
    notify();
    return v;
}
```

```
notify()    → 10번 중 10번 멈춤 (멈춘 예: 3개 옮긴 뒤 4스레드 중 4개가 WAITING)
notifyAll() → 10번 중 0번 멈춤
```

이런 순서로 멈춰요. 상자가 차 있어 두 생산자가 대기실에 있을 때, 소비자 C1이 꺼내고 `notify()`로 **생산자 하나**를 깨우면 괜찮아요. 그런데 C1이 꺼낸 뒤 C2도 와서 빈 상자에 대기실로 가고, 생산자 P1이 채운 뒤 `notify()`로 깨운 게 생산자 P2라면, P2는 상자가 차 있으니 다시 잠들어요. 이제 C1·C2·P1·P2가 모두 대기실에 있고, 아무도 벨을 누를 사람이 없어요. 대기자들이 **서로 다른 조건**을 기다리는데 하나만 깨우면 이렇게 신호가 엉뚱한 곳에서 사라져요.

`notify()`가 안전한 건 두 조건이 다 맞을 때뿐이에요. ① 기다리는 스레드가 모두 **같은 조건**을 기다리고, ② 신호 하나로 **딱 한 스레드**만 진행하면 될 때예요. 확신이 없으면 `notifyAll()`을 쓰세요. 불필요하게 깨우는 비용은 있지만 멈추지는 않아요. 조건이 여럿이라면 `ReentrantLock`의 `Condition`으로 대기실을 조건별로 나누는 게 깔끔해요(`notFull`·`notEmpty`, 14장). `ArrayBlockingQueue`가 그렇게 해서 `signal()` 하나로도 안전해요.

#### 신호 놓침 — 먼저 울린 벨은 사라져요

신호를 먼저 보낸 뒤에 기다리기 시작하면 어떻게 될까요(실습 ⑤)?

```
notify를 먼저 보낸 뒤 → 조건 없이 wait()       : 0.5초 뒤에도 WAITING
                     → while (!ready) wait()  : 바로 끝남
```

`notify`는 그 순간 대기실에 있는 스레드에게만 가요. **기억되지 않아요.** 조건(상태 변수) 없이 `wait()`만 하면, 이미 지나간 신호를 영원히 기다려요. 가드 블록이 "조건 확인 → 필요할 때만 `wait`"인 이유예요. 신호가 아니라 **상태**(`ready = true`, 큐의 원소)를 기준으로 기다려야 해요.

**핵심 정리** — `notify()`는 아무나 하나를 깨워, 다른 조건의 대기자를 깨우면 모두 잠들 수 있다(생산자 2·소비자 2에서 10번 중 10번 멈춤, `notifyAll()`은 0번). 같은 조건·한 명만 진행일 때만 `notify()`. 신호는 기억되지 않으므로 신호가 아니라 상태를 기준으로 기다린다(조건 없이 `wait()`하면 놓친 신호를 영원히 기다림).

## 6. 생산자-소비자 — 직접 만들기 vs `BlockingQueue`

가드 블록으로 크기가 정해진 버퍼를 만들어 봤어요.

```java
final class BoundedBuffer<T> {
    private final Object[] items; private int head, tail, count;
    synchronized void put(T x) throws InterruptedException {
        while (count == items.length) wait();           // 가득 차면 기다림
        items[tail] = x; tail = (tail + 1) % items.length; count++;
        notifyAll();
    }
    synchronized T take() throws InterruptedException {
        while (count == 0) wait();                      // 비면 기다림
        T x = (T) items[head]; items[head] = null; head = (head + 1) % items.length; count--;
        notifyAll();
        return x;
    }
}
```

생산자 1·소비자 1이 200만 개를 주고받았어요(실습 ⑥, 용량 1,024, 3번 중 가장 빠른 값).

| 구현 | 시간 |
|---|---|
| 직접 만든 `wait`/`notifyAll` 버퍼 | 939 ms |
| `ArrayBlockingQueue` | **252 ms** |
| `LinkedBlockingQueue` | 515 ms |

직접 만든 버퍼는 맞게 동작하지만 3.7배 느렸어요. 넣을 때마다, 꺼낼 때마다 `notifyAll()`로 대기 중인 상대를 깨우고, 모든 대기자가 같은 대기실을 쓰기 때문이에요. `ArrayBlockingQueue`는 `ReentrantLock` 하나에 `notEmpty`·`notFull` 두 `Condition`을 두고, 실제로 기다리는 쪽이 있을 때만 그 조건의 스레드 하나를 `signal()`해요. 생산자-소비자가 필요하면 **`BlockingQueue`를 쓰세요**. 더 빠르고, 시간 제한(`offer(시간)`·`poll(시간)`)과 인터럽트 처리까지 들어 있어요(14-12).

그래도 가드 블록을 이해하는 건 중요해요. `BlockingQueue`, `CountDownLatch`, `Semaphore`가 모두 같은 원리(상태 확인 → 기다리기 → 상태 바꾼 쪽이 깨우기)로 만들어져 있고, 그 도구로 안 되는 조건(예: "잔액이 x 이상이 될 때까지")은 직접 가드 블록을 써야 하니까요.

> [!example]- 🔮 예측해 보기: `wait()` 중인 스레드에 `interrupt()`를 보내면, 그 스레드는 락을 쥔 채로 `InterruptedException`을 받을까, 락 없이 받을까? (클릭해서 정답 확인)
> **정답**: 락을 다시 얻은 **뒤에** 예외를 받아요.
> **해설**: `wait()`는 어떤 이유로 돌아오든(알림, 시간 초과, 인터럽트) 반드시 모니터를 다시 얻은 뒤에 돌아와요. 인터럽트도 마찬가지라서, 다른 스레드가 그 락을 쥐고 있으면 그동안 `BLOCKED`로 기다렸다가 락을 얻고 나서 `InterruptedException`을 던져요. 그래서 `catch` 블록이 `synchronized` 안에 있다면 그 안의 코드는 락을 쥔 채 실행돼요. 13-04의 인터럽트 규약대로 표시를 되살리거나 위로 던지는 것도 잊지 마세요.

**핵심 정리** — 가드 블록으로 만든 유한 버퍼는 맞지만 `ArrayBlockingQueue`보다 3.7배 느렸다(939 vs 252 ms). 실무에선 `BlockingQueue`를 쓰고, 가드 블록은 그 도구로 표현 못 하는 조건에 쓴다.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 가드 블록: `synchronized (lock) { while (!조건) lock.wait(); 행동 }` + 바꾼 쪽은 `notifyAll()`
> 2. 락 없이 `wait`·`notify` → `IllegalMonitorStateException`
> 3. `wait()`는 락을 놓고 잠들며, 돌아올 땐 락을 다시 쥔 상태 / `notify()`는 락을 안 놓음
> 4. `while`로 다시 확인: 먼저 가져감 · 다른 조건의 대기자 · 가짜 깨움 (`if`면 20번 중 20번 예외)
> 5. `notify()`는 아무나 하나 → 서로 다른 조건이면 모두 잠듦(10번 중 10번), 확신 없으면 `notifyAll()`
> 6. 신호는 기억되지 않음 → 상태 변수를 기준으로 기다리기
> 7. 실무: `BlockingQueue`(3.7배 빠름), 조건이 여럿이면 `Condition`

## 8. ✅ 스스로 설명해 보기

- [ ] 가드 블록의 모양을 쓰고 각 부분이 필요한 이유를 말할 수 있다
- [ ] `wait()`가 락을 놓아야 하는 이유와, `notify()`가 락을 놓지 않는다는 것의 의미를 설명할 수 있다
- [ ] `wait()`를 `while` 안에서 불러야 하는 세 가지 이유를 말할 수 있다
- [ ] `notify()`가 데드락처럼 멈추는 경우를 생산자-소비자 예로 설명할 수 있다
- [ ] 신호 놓침이 무엇이고 어떻게 막는지 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `wait()`는 `synchronized` 블록 밖에서도 부를 수 있다
> B. `notify()`를 부르면 깨어난 스레드가 즉시 실행을 이어 간다
> C. `wait()`에서 돌아온 스레드는 그 객체의 모니터를 다시 쥐고 있다
> D. 기다리는 스레드가 모두 같은 조건을 기다리고 한 명만 진행하면 될 때는 `notify()`를 써도 된다
> E. `notify()`를 기다리는 스레드가 없을 때 부르면, 신호가 저장되었다가 다음에 `wait()`하는 스레드를 바로 깨운다
> **정답**: C, D
> **해설**: 락 없이 부르면 `IllegalMonitorStateException`이에요(A, 실습 ①). `notify()`한 쪽이 블록을 나갈 때까지 깨어난 스레드는 `BLOCKED`로 기다려 201 ms가 걸렸어요(B, 실습 ②). `wait()`는 모니터를 다시 얻은 뒤 돌아와요(C). 같은 조건·한 명 진행이면 `notify()`가 안전해요(D, 5절). 신호는 기억되지 않아 나중의 `wait()`는 영원히 기다렸어요(E, 실습 ⑤).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> Object lock = new Object();
> StringBuffer log = new StringBuffer();
> Thread t = new Thread(() -> {
>     synchronized (lock) {
>         log.append("A");
>         try { lock.wait(); } catch (InterruptedException e) { }
>         log.append("C");
>     }
> });
> t.start();
> Thread.sleep(100);
> synchronized (lock) {
>     log.append("B");
>     lock.notify();
>     log.append("D");
> }
> t.join();
> System.out.println(log);
> ```
> **정답**: `ABDC`
> **해설**: `t`가 먼저 락을 쥐고 `A`를 쓴 뒤 `wait()`로 락을 놓아요. 그래서 `main`이 들어가 `B`를 쓰고 `notify()`해요. 하지만 `notify()`는 락을 놓지 않으니 `main`이 계속 `D`를 쓰고, 블록을 나가 락을 놓은 뒤에야 `t`가 락을 다시 얻어 `C`를 써요. 세 번 실행해 모두 `ABDC`였어요.

> [!success] ➡️ 다음 노트
> [[13-09_자바_메모리_모델(JMM)|13-09 자바 메모리 모델(JMM)]] — 지금까지 "락을 놓은 쪽이 쓴 값이 다음에 잡은 쪽에게 보인다", "`join()` 뒤엔 다 보인다"고만 했어요. 그 약속의 정체인 happens-before를, CPU 캐시와 명령어 재정렬에서부터 차근차근 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`wait`가 하는 일, 웨이트 셋에서 엔트리 셋으로, 가짜 깨움은 왜 허용되나, `wait(시간)`의 함정, `Condition`) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/13-08/` (`WaitDemo.java`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/13-08
> javac -d out WaitDemo.java && java -cp out WaitDemo      # ①~⑥ 전부
> java -cp out WaitDemo 4                                 # notify vs notifyAll만 여러 번
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ④의 상자를 `ReentrantLock` + `notFull`·`notEmpty` 두 `Condition`으로 바꾸고 `signal()`(하나만 깨우기)을 써 보세요. 멈추나요? 왜 이번엔 하나만 깨워도 될까요?
> 2. ⑥의 직접 만든 버퍼에서 `notifyAll()`을 "상태가 비었다 → 찼다, 찼다 → 비었다로 바뀔 때만" 부르도록 고쳐 보세요. 얼마나 빨라지나요? 그 최적화에 함정은 없을까요?
> 3. `wait(100)`이 시간 초과로 돌아왔는지 알림으로 돌아왔는지 구분하는 코드를 써 보세요. (`wait`는 아무것도 돌려주지 않아요)

### 🔬 내부 동작

#### `wait`가 하는 일

`Object.wait()`를 부르면 HotSpot은 ① 그 객체의 모니터를 쥐고 있는지 확인하고(아니면 `IllegalMonitorStateException`), ② 모니터가 아직 경량 잠금이면 `ObjectMonitor`로 부풀리고(13-07 퀴즈 2), ③ 현재 스레드를 웨이트 셋에 넣고, ④ **재진입 횟수를 기억해 둔 채** 모니터를 완전히 놓은 뒤, ⑤ `park`로 잠들어요. 알림·시간 초과·인터럽트로 깨어나면 웨이트 셋에서 빠져나와 일반 입구 경쟁에 참여하고, 모니터를 다시 얻으면 기억해 둔 재진입 횟수를 되돌린 뒤 `wait()`에서 돌아와요. 재진입 횟수가 3인 채로 `wait()`해도 락이 완전히 풀리는 이유예요.

#### 웨이트 셋에서 엔트리 셋으로

`notify()`는 웨이트 셋에서 스레드 하나를 꺼내 모니터의 입구 줄로 옮겨요(깨우지는 않고 옮기기만 하는 구현이에요). `notifyAll()`은 모두를 옮겨요. 실제로 깨어나는 건 `notify`한 스레드가 모니터를 놓을 때, 입구 줄에서 차례가 왔을 때예요. 실습 ②의 201 ms가 이 동작을 보여 줘요. 명세(JLS §17.2.2)는 `notify`가 웨이트 셋에서 "임의의" 스레드를 고른다고만 정해요. HotSpot의 실제 순서는 구현 세부라서 기대면 안 돼요.

#### 가짜 깨움은 왜 허용되나

JLS §17.2.1은 "구현은 알림 없이도 스레드를 웨이트 셋에서 내보낼 수 있다"고 명시해요. 운영체제의 조건 변수(POSIX `pthread_cond_wait`)가 신호 처리나 여러 프로세서 사이의 경합 때문에 드물게 그냥 깨어날 수 있고, 이를 완전히 막으려면 구현이 비싸지기 때문이에요. 실제로 자주 일어나지는 않지만, "가끔"이 동시성 버그의 단골이라는 걸 생각하면 `while`은 선택이 아니에요. 같은 이유로 `Condition.await()`와 `LockSupport.park()`도 가짜로 돌아올 수 있다고 문서에 적혀 있어요.

#### `wait(시간)`의 함정

`wait(100)`은 아무것도 돌려주지 않아서, 시간이 다 돼서 돌아왔는지 알림 때문인지 알 수 없어요. 그래서 시간 제한이 있는 가드 블록은 남은 시간을 직접 계산해요.

```java
long deadline = System.nanoTime() + timeoutNanos;
synchronized (lock) {
    while (!ready) {
        long left = deadline - System.nanoTime();
        if (left <= 0) return false;                       // 시간 초과
        TimeUnit.NANOSECONDS.timedWait(lock, left);         // lock.wait(ms, ns)
    }
    return true;
}
```

`Condition.awaitNanos(시간)`은 남은 시간을 돌려줘서 이 계산이 더 쉬워요. `java.util.concurrent`의 도구들이 대부분 이 방식을 써요.

#### `Condition` — 대기실을 조건별로

`ReentrantLock.newCondition()`은 같은 락에 **대기실을 여러 개** 만들어 줘요. `await()`·`signal()`·`signalAll()`이 `wait()`·`notify()`·`notifyAll()`에 대응해요. `ArrayBlockingQueue`는 `notEmpty`(소비자가 기다림)와 `notFull`(생산자가 기다림)을 따로 두어, 넣은 뒤엔 `notEmpty.signal()`로 **소비자 하나만** 깨워요. 대기실에 같은 조건의 스레드만 있으니 `signal()` 하나로 충분하고(5절의 두 조건), 쓸데없이 생산자를 깨우지 않아요. 실습 ⑥의 3.7배 차이가 여기서 와요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `Object.wait`·`notify`·`notifyAll` | |
| 5 | `Lock`·`Condition`, `BlockingQueue`(`ArrayBlockingQueue`·`LinkedBlockingQueue`), `LockSupport` | JSR-166 |
| 5 | JMM 재정의 — `wait`·`notify`와 인터럽트의 순서 규칙(JLS §17.2) | JSR-133 |
| 24 | 가상 스레드가 `Object.wait()` 중에도 캐리어를 놓아줌 | JEP 491 |

### 🔁 다른 언어로 치면

- **C(POSIX)**: `pthread_cond_wait(&cond, &mutex)`가 `wait()`이에요. 뮤텍스를 쥔 채 부르고, 기다리는 동안 놓고, 돌아올 때 다시 쥐어요. POSIX 문서도 "가짜 깨움이 있으니 조건을 반복해서 확인하라"고 해요. 조건 변수가 따로 있어서 자바의 `Condition`과 더 닮았어요.
- **C#**: `Monitor.Wait`·`Monitor.Pulse`·`Monitor.PulseAll`이 자바와 거의 같아요. 같은 규칙(락을 쥐고, 반복문 안에서)이 적용돼요.
- **Python**: `threading.Condition`의 `wait()`·`notify()`·`notify_all()`이고, `wait_for(predicate)`가 `while` 반복을 대신해 줘요.
- **Go**: 대개 조건 변수 대신 **채널**로 기다려요(`<-ch`). 채널은 값을 버퍼에 담아 두니 "신호 놓침"이 덜해요. `sync.Cond`도 있지만 잘 안 써요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`notify()`가 `notifyAll()`보다 효율적이니 늘 `notify()`를 쓴다"
> **사실**: 대기자들이 서로 다른 조건을 기다리면 `notify()`는 엉뚱한 쪽을 깨워 모두를 잠재워요. 생산자 2·소비자 2 상자가 10번 중 10번 멈췄어요(실습 ④). 효율이 필요하면 `Condition`으로 대기실을 나누세요.

> [!bug] 🙅 흔한 오해: "`notify()` 직후 기다리던 스레드가 실행된다"
> **사실**: `notify()`한 쪽이 `synchronized` 블록을 나가야 해요. 그 전까지 깨어난 스레드는 `BLOCKED`로 기다렸어요(201 ms, 실습 ②).

> [!bug] 🙅 흔한 오해: "깨어났다는 건 조건이 맞았다는 뜻이다"
> **사실**: 다른 스레드가 먼저 가져갔거나, 다른 조건의 신호였거나, 가짜 깨움일 수 있어요. `if`로 확인한 코드는 20번 중 20번 실패했어요(실습 ③).

### 🏭 20년차 실무 노트

- **`wait`·`notify`를 직접 쓰는 코드는 대부분 바꿀 수 있어요.** 작업 넘기기는 `BlockingQueue`, "N개가 끝날 때까지"는 `CountDownLatch`, "동시에 최대 N개"는 `Semaphore`, 결과 기다리기는 `CompletableFuture`가 있어요(14장). 직접 쓰는 가드 블록은 리뷰에서 "왜 표준 도구로 안 되는지"를 설명할 수 있어야 해요.
- **상태와 대기를 한 객체에 두세요.** 조건(큐, 플래그)이 사는 객체와 `wait`·`notify`하는 객체가 같아야 해요. 다르면 확인과 잠들기 사이에 틈이 생겨요.
- **시간 제한을 두세요.** 무한 `wait()`는 상대가 죽으면 영원히 기다려요. 운영 코드라면 `wait(시간)`이나 `await(시간)`에 남은 시간 계산을 더하고, 시간이 다 되면 오류로 처리하세요.
- **멈춘 서비스의 덤프에 `WAITING (on object monitor)`가 많다면**, `wait()`를 부른 코드에서 "누가 이 조건을 바꾸고 알리는가"를 찾으세요. 알려 줄 스레드가 이미 죽었거나 `notify()`가 엉뚱한 스레드를 깨운 경우가 많아요.

> [!danger] 🔥 실무 사고 — "부하가 높을 때만 작업 큐가 멈춰요"
> **증상**: 사내에서 직접 만든 작업 큐(크기 제한 있음)가 평소엔 잘 돌다가, 대량 배치가 몰리는 날 가끔 완전히 멈췄어요. 스레드 덤프에서는 생산자 스레드와 작업자 스레드가 **모두** `WAITING (on object monitor)`였고, 같은 큐 객체를 기다리고 있었어요.
> **원인**: 큐의 `put`과 `take`가 성능을 이유로 `notify()`를 쓰고 있었어요. 큐가 꽉 찼다 비었다를 빠르게 오가는 부하에서, 작업자가 꺼낸 뒤 깨운 것이 생산자가 아니라 다른 작업자였고, 생산자가 넣은 뒤 깨운 것이 작업자가 아니라 다른 생산자인 상황이 겹쳐 모두 대기실에 갇혔어요(실습 ④). 평소 부하에서는 대기실에 한 종류만 있어서 드러나지 않았어요.
> **해결**: 직접 만든 큐를 `ArrayBlockingQueue`로 바꿨어요. 생산자의 `put`은 시간 제한이 있는 `offer(시간)`으로 바꿔, 큐가 오래 차 있으면 배치를 늦추고 경보를 보내게 했어요.
> **교훈**: `notify()`의 문제는 "대기실에 서로 다른 조건의 스레드가 함께 있을 때"만 드러나고, 그런 순간은 부하가 높을 때 와요. 대기실을 나눌 수 없는 `wait`·`notify`라면 `notifyAll()`이 기본이에요.

### 🎤 면접 포인트

> [!question]- Q. `wait()`와 `notify()`는 어떻게 써야 하나요? 왜 `while` 안에서 `wait()`를 부르나요?
> **답변 뼈대**: `wait()`와 `notify()`는 객체의 모니터를 쥔 상태, 즉 그 객체로 `synchronized`한 블록 안에서만 부를 수 있고, 아니면 `IllegalMonitorStateException`이 납니다. `wait()`는 모니터를 내려놓고 그 객체의 웨이트 셋에서 잠들었다가, 깨어나면 모니터를 다시 얻은 뒤 돌아옵니다. `notify()`는 웨이트 셋의 스레드 하나를, `notifyAll()`은 모두를 입구로 옮기지만 락을 놓지는 않아서, 알린 쪽이 블록을 나가야 깨어난 스레드가 진행합니다. 깨어났다고 조건이 맞는다는 보장이 없어서 `while (!조건) wait();`로 다시 확인해야 합니다. 다른 스레드가 먼저 조건을 소비했을 수 있고, 같은 객체에서 다른 조건을 기다리는 스레드가 깨어났을 수도 있고, 명세가 가짜 깨움도 허용하기 때문입니다. 실험에서 `if`로 확인한 소비자는 20번 중 20번 빈 큐에서 꺼내다 예외가 났습니다.
> **꼬리 질문** → "`notify()`와 `notifyAll()` 중 무엇을 쓰나요?" → 기다리는 스레드가 모두 같은 조건을 기다리고 한 명만 진행하면 될 때만 `notify()`가 안전하고, 그 외에는 `notifyAll()`을 씁니다. 생산자와 소비자가 같은 객체에서 기다리는데 `notify()`를 쓰면 같은 쪽을 깨워 모두가 잠드는 상황이 생기고, 실험에서 10번 중 10번 멈췄습니다. 조건별로 나누고 싶으면 `ReentrantLock`의 `Condition`을 쓰고, 생산자-소비자 자체는 `BlockingQueue`를 쓰는 게 실무 표준입니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어): `WaitDemo.java`(①~⑥, ③은 20번씩, ④는 10번씩, ⑥은 3번 중 최솟값), 퀴즈 2(`ABDC`, 세 번)
- JLS §17.2(웨이트 셋과 알림: §17.2.1 `wait`와 가짜 깨움, §17.2.2 `notify`의 임의 선택, §17.2.3 인터럽트)
- API 문서: `Object.wait`("가짜 깨움이 일어날 수 있으니 반복문 안에서"), `Object.notify`(선택은 임의), `IllegalMonitorStateException`, `java.util.concurrent.locks.Condition`(`awaitNanos`), `ArrayBlockingQueue`(`notEmpty`·`notFull`)
- JDK 25 소스: `java/util/concurrent/ArrayBlockingQueue.java`(두 `Condition`과 `signal`)
- Brian Goetz 외, 『Java Concurrency in Practice』 14장(상태 의존 클래스, 조건 큐, `notify`를 써도 되는 조건)
