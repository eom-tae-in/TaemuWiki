---
id: "13-06"
title: synchronized와 모니터
part: "[[13-00_동시성_기초_지도]]"
level: 2
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[13-05_경쟁_조건과_임계_영역]]", "[[13-03_스레드_생명주기와_6가지_상태]]", "[[04-05_static_완전_정복]]"]
aliases: [synchronized, 모니터, monitor, 내장 락, intrinsic lock, 모니터 락, 엔트리 셋, entry set, 웨이트 셋, wait set, 재진입, reentrancy, 재진입 락, synchronized 메서드, synchronized 블록, static synchronized, 클래스 락, this 락, monitorenter, monitorexit, ACC_SYNCHRONIZED, holdsLock, 공정 락, fairness, 락 객체 선택, String 리터럴 락, value-based class synchronize, private final Object lock]
tags: [java/concurrency, level/2, interview]
---

# 13-06. synchronized와 모니터 — 객체마다 하나인 방과 열쇠

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 경쟁 조건을 막으려면 공유 상태를 다루는 구간을 임계 영역으로 묶어야 한다는 걸 봤어요(13-05).
> **이 노트**는 자바가 처음부터 갖고 있던 임계 영역 도구 `synchronized`를 봐요. 핵심은 **무엇을 잠그는가**예요. `synchronized`는 코드가 아니라 **객체**를 잠가요. 그래서 서로 다른 객체의 `synchronized` 메서드로 `static` 필드를 고치자 200만 중 189만\~194만이 됐어요. 인스턴스 메서드와 `static` 메서드는 서로를 막지 않았고(200 ms + 200 ms = 202 ms), 관계없는 두 클래스가 `synchronized ("LOCK")`을 쓰자 한쪽이 279 ms를 기다렸어요. 같은 스레드는 같은 락에 다시 들어갈 수 있고(재진입), 예외가 나도 락은 반드시 풀려요. 순서를 지키는 공정한 락은 처리량이 7\~12배 떨어졌어요.
> **다음**은 `synchronized`가 JVM 안에서 실제로 어떻게 구현되는지예요: [[13-07_synchronized의_내부|13-07 synchronized의 내부]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2 · ⭐ 핵심 노트 · 🎬 애니메이션

## 1. 한 문장으로, 그리고 비유

> **자바의 모든 객체에는 모니터(내장 락)가 하나씩 있고, `synchronized`는 지정한 객체의 모니터를 얻어야만 블록에 들어가게 해요. 한 모니터의 주인은 한 번에 한 스레드뿐이라서, 같은 객체로 잠근 코드들은 서로 동시에 실행되지 않아요. 주인은 같은 모니터에 다시 들어갈 수 있고(재진입), 블록을 빠져나가면 정상이든 예외든 모니터를 놓아요.**

> [!tip] 🏭 자바 공장 비유 — 열쇠가 하나뿐인 작업실
> 창고의 물건(객체)마다 **작업실과 열쇠 하나**가 딸려 있어요. `synchronized (장부)`는 "장부의 작업실 열쇠를 받아 들어간다"는 뜻이에요. 열쇠를 가진 직원이 안에 있으면 다른 직원은 문 앞에 줄을 서요(엔트리 셋, `BLOCKED`). 안에 있는 직원이 같은 장부의 다른 작업을 하러 같은 문을 또 열면 열쇠가 이미 손에 있으니 그냥 들어가요(재진입). 나올 때 열쇠를 돌려주고, 쓰러져서 실려 나가도(예외) 열쇠는 경비가 회수해 문에 걸어 둬요.
>
> **비유가 깨지는 지점**: 진짜 작업실이라면 "장부 작업실"과 "재고 작업실"이 다르다는 걸 다들 알지만, 자바에서는 **어떤 객체의 열쇠인지가 코드에 잘 안 보여요**. 인스턴스 메서드의 `synchronized`는 `this`의, `static` 메서드의 `synchronized`는 클래스 객체의 열쇠를 써요. 같은 상태를 서로 다른 열쇠로 지키면 문이 둘이라 아무것도 막지 못해요(3절).

## 2. 그림으로 먼저

🎬 그림으로 먼저 봐요.

![[13-06_monitor.svg]]

> [!note] 🎬 장면 해설
> ① 모든 객체에는 모니터가 하나 있어요. 방 하나, 열쇠 하나, 입구의 줄(엔트리 셋), `wait()` 대기실(웨이트 셋)이에요.
> ② T1이 `synchronized (obj)`로 들어가면(`monitorenter`) 주인이 T1, 재진입 횟수가 1이 돼요.
> ③ T2·T3는 주인이 있으니 엔트리 셋에서 `BLOCKED`로 기다려요.
> ④ T1이 안에서 같은 `obj`로 또 `synchronized`하면 막히지 않고 횟수만 2가 돼요(재진입).
> ⑤ 블록을 나올 때마다 횟수가 줄고, 0이 되면 모니터가 풀려요.
> ⑥ 줄에서 하나가 들어가요. 누가 먼저인지는 명세가 정하지 않아요.
> ⑦ 블록 안에서 예외가 나도 컴파일러가 넣은 처리기가 `monitorexit`를 해서 모니터가 풀려요.
> ⑧ 다른 객체는 다른 방이에요. `this`, 클래스 객체, 문자열 리터럴은 각자의 모니터예요.

## 3. 무엇을 잠그나 — 세 가지 모양

```java
class Account {
    private int balance;
    private static int total;

    synchronized void deposit(int x) { balance += x; }              // this의 모니터
    static synchronized void addTotal(int x) { total += x; }        // Account.class의 모니터
    void withdraw(int x) { synchronized (this) { balance -= x; } }  // 지정한 객체의 모니터
}
```

| 모양 | 잠그는 객체 |
|---|---|
| 인스턴스 `synchronized` 메서드 | 그 메서드가 불린 객체(`this`) |
| `static synchronized` 메서드 | 그 클래스의 `Class` 객체(`Account.class`) |
| `synchronized (expr) { … }` 블록 | `expr`이 가리키는 객체 |

규칙은 하나예요. **같은 객체의 모니터를 잠근 코드끼리만 서로 막아요.** 이 규칙을 놓치면 이런 일이 생겨요(실습 ①②).

```
같은 Counter 객체의 synchronized inc(), 2스레드 × 100만        → 2,000,000
서로 다른 객체 a, b의 synchronized incShared()로 static 필드 증가 → 1,910,753 · 1,892,061 · 1,937,156
인스턴스 synchronized + static synchronized (각 200 ms) 동시 실행  → 202 ms (서로 안 막음)
같은 객체의 인스턴스 synchronized 둘 (각 200 ms) 동시 실행        → 402 ms (차례로)
```

`incShared()`는 `synchronized` 인스턴스 메서드인데 `static` 필드를 고쳤어요. 스레드 A는 `a`의 모니터를, 스레드 B는 `b`의 모니터를 쥐니 둘이 동시에 들어가 갱신을 잃었어요. **지킬 상태가 사는 곳과 락의 범위를 맞춰야** 해요. `static` 상태는 `static synchronized`나 클래스 단위의 락 객체로, 인스턴스 상태는 그 인스턴스로 지켜요. 거꾸로 인스턴스 메서드와 `static` 메서드는 서로 다른 모니터라 동시에 돌았어요. 두 메서드가 같은 상태를 건드린다면 같은 락을 쓰게 맞춰야 해요.

**핵심 정리** — `synchronized`는 코드가 아니라 객체를 잠근다. 인스턴스 메서드는 `this`, `static` 메서드는 클래스 객체, 블록은 지정한 객체. 같은 객체를 잠근 코드끼리만 서로 막으므로(인스턴스+`static`은 동시에 실행) 지킬 상태와 락의 범위를 맞춘다.

## 4. 재진입과 예외 — 락이 자기를 막거나 새지 않게

#### 재진입

```java
class Node {
    synchronized int depth(int n) { return n == 0 ? 0 : 1 + depth(n - 1); }   // 자기 자신을 다시 부름
    synchronized String outer() { return "outer → " + inner(); }             // 같은 객체의 다른 synchronized
    synchronized String inner() { return "inner"; }
}
```

이미 `this`의 모니터를 쥔 스레드가 같은 모니터에 또 들어가면 어떻게 될까요? 자기가 쥔 락을 자기가 기다리면 영원히 멈출 텐데, 실제로는 재귀 1,000단계가 잘 돌았고 `outer`에서 `inner`도 바로 불렸어요(실습 ③). 자바의 모니터는 **재진입 가능**(reentrant)해서, 주인이 다시 들어오면 **재진입 횟수**만 올리고 나갈 때마다 내려요. 횟수가 0이 될 때 비로소 풀려요. `ReentrantLock`도 같아서 세 번 `lock()`하자 `getHoldCount()`가 3이었어요. 덕분에 `synchronized` 메서드끼리 서로 부르거나, 부모 클래스의 `synchronized` 메서드를 `super`로 불러도 막히지 않아요.

#### 예외가 나도 락은 풀려요

`synchronized` 블록 안에서 예외가 난 스레드가 죽은 뒤, `main`은 바로 그 락을 얻었어요(실습 ④). `javap`로 블록의 바이트코드를 보면 이유가 보여요(실습 ⑤).

```text
 3: monitorenter                  ← 들어가기
 4: aload_0 … 11: putfield        ← x++
14: aload_1
15: monitorexit                   ← 정상 경로로 나가기
16: goto 24
19: astore_2                      ← 예외 처리기: 예외를 잠시 보관
20: aload_1
21: monitorexit                   ← 예외 경로로도 나가기
22: aload_2
23: athrow                        ← 예외를 다시 던짐
Exception table:
   4    16    19   any            ← 블록 안의 어떤 예외든 19로
  19    22    19   any            ← 처리기 자체에서 난 예외도
```

`javac`가 `try-finally`처럼 **모든 예외 경로에 `monitorexit`를 넣어요**. `synchronized` 메서드는 바이트코드에 `monitorenter`가 없고 메서드에 `ACC_SYNCHRONIZED` 표시가 붙어서, JVM이 메서드에 들어갈 때 잠그고 정상이든 예외든 나갈 때 풀어요. 그래서 `synchronized`는 락이 새는 일이 없어요. `ReentrantLock`은 `finally`에서 `unlock()`을 직접 해야 해서(14장) 이 점에서는 `synchronized`가 더 안전해요. 다만 락이 풀릴 뿐, 블록 안에서 **반쯤 고친 상태는 그대로 남아요.** 예외에도 불변식이 깨지지 않게 짜는 건 여전히 내 몫이에요.

**핵심 정리** — 모니터는 재진입 가능해서 주인이 다시 들어오면 횟수만 오르고(재귀 1,000단계 정상), 0이 될 때 풀린다. 블록은 예외 경로에도 `monitorexit`가 들어가고(예외 테이블 `any`), 메서드는 `ACC_SYNCHRONIZED`로 JVM이 풀어 주므로 락이 새지 않는다. 반쯤 고친 상태는 남는다.

## 5. 줄 선 순서와 공정함

락이 풀릴 때 줄 서 있던 스레드 중 **누가 먼저** 들어갈까요? 스레드 T0→T4를 차례로 줄 세우고 락을 풀어 들어간 순서를 기록했어요(실습 ⑥, 4번).

```
synchronized             [0,1,2,3,4] [0,1,2,3,4] [0,1,2,3,4] [0,1,2,3,4]
ReentrantLock(true) 공정  [0,1,2,3,4] [0,1,2,3,4] [0,1,2,3,4] [0,1,2,3,4]
```

이번 JDK 25에서는 `synchronized`도 줄 선 순서대로 들어갔어요. 하지만 이건 **구현의 결과**이지 약속이 아니에요. 자바 명세는 모니터를 기다리는 스레드 중 누가 먼저 얻는지 정하지 않아요. 특히 락을 막 놓은 스레드가 곧바로 다시 잠그면, 줄에서 깨어나는 스레드보다 먼저 가로챌 수 있어요(barging). 그래서 `synchronized`는 **공정하지 않은**(nonfair) 락이라고 해요.

공정함에는 값이 있어요. 스레드 4개가 0.3초 동안 락 안에서 아주 짧은 일을 반복한 횟수를 셌어요(실습 ⑦, 두 번 실행).

| 락 | 0.3초 동안 총 횟수 |
|---|---|
| `synchronized` | 176만~210만 번 |
| `ReentrantLock(false)` (기본, 비공정) | 297만~307만 번 |
| `ReentrantLock(true)` (공정) | **24만~25만 번** |

공정 모드는 처리량이 7~12배 떨어졌어요. 공정하려면 락을 놓을 때마다 줄의 맨 앞 스레드를 깨워 넘겨줘야 하는데, 잠든 스레드를 깨우는 데 수십 μs가 걸려요. 비공정 락은 지금 막 실행 중인 스레드가 바로 다시 잡아 그 시간을 아껴요. 그래서 자바의 락은 기본이 비공정이고, 특정 스레드가 오래 굶는 게(기아, 13-12) 실제로 문제가 될 때만 공정 모드를 고려해요.

**핵심 정리** — 명세는 모니터 대기자 중 누가 먼저 들어갈지 정하지 않는다(실측에선 줄 선 순서였지만 약속이 아님). `synchronized`는 비공정 락이고, 공정한 `ReentrantLock(true)`는 처리량이 7~12배 떨어졌다.

## 6. 락 객체를 고르는 법

어떤 객체로 잠글지가 버그를 만들기도 해요(실습 ⑧).

```java
class ModuleA { void work() { synchronized ("LOCK") { … } } }    // ❌
class ModuleB { void work() { synchronized ("LOCK") { … } } }    // ❌ 서로 관계없는 코드
```

```
ModuleA가 "LOCK"을 300 ms 쥔 동안 ModuleB가 279 ms 기다림 — 같은 문자열 리터럴은 같은 객체
Integer 100 두 개도 같은 객체: true
```

문자열 리터럴은 JVM 전체에서 하나로 공유돼요(07-02의 문자열 풀). 관계없는 두 클래스가 같은 글자로 잠그면 서로를 막고, 최악엔 데드락이 돼요. `Integer`·`Long`·`Boolean` 같은 박싱 객체도 캐시 때문에 같은 객체일 수 있어요(07-11). 그래서 자바 16(JEP 390)부터 `javac`는 이런 "값 기반 클래스"를 잠그면 경고해요.

```text
warning: [identity] attempt to synchronize on an instance of a value-based class
```

락 객체 선택 규칙은 이래요.

- **전용 락 객체를 쓰세요**: `private final Object lock = new Object();`. 바깥에서 볼 수 없으니 남이 실수로(또는 고의로) 같은 락을 잡을 수 없어요. `public` 클래스의 `synchronized` 메서드는 `this`를 잠그는데, 바깥 코드도 `synchronized (그 객체)`를 할 수 있어서 의도치 않은 경합이나 데드락이 생길 수 있어요.
- **`final` 필드로**: 락 필드가 바뀌면(`lock = new Object()`) 스레드마다 다른 객체를 잠가 아무것도 막지 못해요.
- **문자열·박싱 값·`getClass()`로 잠그지 마세요**: `getClass()`는 하위 클래스에서 다른 객체가 돼요.

> [!example]- 🔮 예측해 보기: `synchronized` 인스턴스 메서드 안에서 다른 객체 `other`의 `synchronized` 메서드를 부르는 코드를 두 스레드가 서로 반대 방향으로 부르면? (`a.transfer(b)`와 `b.transfer(a)`) (클릭해서 정답 확인)
> **정답**: 데드락이 생길 수 있어요.
> **해설**: 스레드 1은 `a`의 모니터를 쥔 채 `b`의 모니터를 기다리고, 스레드 2는 `b`의 모니터를 쥔 채 `a`의 모니터를 기다려요. 재진입은 **같은 모니터**에만 해당해서 여기선 도움이 안 돼요. 둘 다 `BLOCKED`라 인터럽트로도 못 풀어요(13-04). 락을 여러 개 잡아야 하면 항상 **같은 순서**(예: 계좌 번호 순)로 잡는 게 기본 해법이에요. [[13-12_데드락·라이브락·기아|13-12 데드락·라이브락·기아]]에서 자세히 봐요.

**핵심 정리** — 락은 `private final Object lock = new Object()` 같은 전용 객체로. 문자열 리터럴·박싱 값은 JVM 전체에서 공유될 수 있어(관계없는 코드가 279 ms 대기) 쓰지 않고(`javac` 경고 `[identity]`), 락 필드는 `final`로 둔다.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 모든 객체에 모니터 하나: 주인 한 명 + 엔트리 셋(`BLOCKED`) + 웨이트 셋(`wait`)
> 2. 잠그는 건 객체: 인스턴스 메서드 = `this`, `static` 메서드 = 클래스 객체, 블록 = 지정한 객체
> 3. 같은 객체끼리만 막음 → 다른 객체로 `static` 필드 지키면 189만~194만/200만, 인스턴스+`static`은 동시 실행
> 4. 재진입: 주인은 다시 들어갈 수 있고 횟수가 0이 될 때 풀림
> 5. 예외에도 `monitorexit`(예외 테이블) → 락은 새지 않지만 반쯤 고친 상태는 남음
> 6. 비공정 락: 순서는 약속이 아님, 공정 락은 처리량 7~12배 손해
> 7. 락 객체: `private final Object lock`, 문자열·박싱 값·바뀌는 필드 금지

## 8. ✅ 스스로 설명해 보기

- [ ] `synchronized` 세 가지 모양이 각각 어떤 객체를 잠그는지 말할 수 있다
- [ ] 인스턴스 `synchronized` 메서드로 `static` 필드를 지키면 왜 틀리는지 설명할 수 있다
- [ ] 재진입이 무엇이고 왜 필요한지 예를 들 수 있다
- [ ] 예외가 나도 락이 풀리는 이유를 바이트코드로 설명할 수 있다
- [ ] 공정 락과 비공정 락의 차이와 비용을 말할 수 있다
- [ ] 락 객체로 문자열 리터럴을 쓰면 안 되는 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. 같은 클래스의 `static synchronized` 메서드와 인스턴스 `synchronized` 메서드는 동시에 실행될 수 없다
> B. `synchronized` 메서드 안에서 같은 객체의 다른 `synchronized` 메서드를 부르면 데드락이 난다
> C. `synchronized` 블록 안에서 예외가 나면 락은 자동으로 풀린다
> D. `synchronized`는 먼저 기다린 스레드가 먼저 락을 얻는다고 자바 명세가 보장한다
> E. `private final Object lock = new Object();`로 잠그면 외부 코드가 같은 락을 잡는 일을 막을 수 있다
> **정답**: C, E
> **해설**: 두 메서드는 서로 다른 모니터(`this`와 클래스 객체)라 200 ms씩 동시에 돌아 202 ms에 끝났어요(A, 실습 ②). 재진입 덕분에 같은 객체의 `synchronized` 메서드끼리는 막히지 않아요(B, 실습 ③). 예외 경로에도 `monitorexit`가 있어요(C, 실습 ④⑤). 명세는 순서를 정하지 않아요(D, 5절). 바깥에서 볼 수 없는 전용 객체라 남이 잠글 수 없어요(E).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> public class Quiz {
>     static synchronized boolean inStatic() { return Thread.holdsLock(Quiz.class); }
>
>     public static void main(String[] args) {
>         Object o = new Object();
>         synchronized (o) {
>             System.out.print(Thread.holdsLock(o) + " ");
>             synchronized (o) { System.out.print(Thread.holdsLock(o) + " "); }
>             System.out.print(Thread.holdsLock(o) + " ");
>         }
>         System.out.print(Thread.holdsLock(o) + " ");
>         System.out.println(Thread.holdsLock(Quiz.class) + " " + inStatic());
>     }
> }
> ```
> **정답**: `true true true false false true`
> **해설**: 바깥 블록 안에서 `true`, 재진입한 안쪽 블록에서도 `true`예요. 안쪽 블록을 나와도 재진입 횟수가 2 → 1이 될 뿐 아직 쥐고 있어서 `true`예요. 바깥 블록을 나오면 0이 되어 `false`예요. `main`은 `static`이지만 `synchronized`가 아니라 `Quiz.class`를 잠그지 않아 `false`이고, `static synchronized` 메서드 `inStatic()` 안에서는 `Quiz.class`의 모니터를 쥐고 있어 `true`예요.

> [!success] ➡️ 다음 노트
> [[13-07_synchronized의_내부|13-07 synchronized의 내부]] — 모든 객체에 모니터가 있다면 객체마다 무거운 자료구조가 붙어 있을까요? 객체 헤더의 마크 워드, 경합이 없을 때의 가벼운 잠금, 경합이 생기면 부풀어 오르는 모니터, 그리고 편향 락이 사라지고 새 경량 락이 들어온 HotSpot의 변화를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(명세가 말하는 모니터, 구조적 잠금, `holdsLock`, 블록이 별도 지역 변수를 쓰는 이유, 가상 스레드와 `synchronized`) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/13-06/` (`SyncDemo.java`, 퀴즈 확인 `quiz/Quiz.java`). ⑤는 JDK의 `javap`를 써요.

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/13-06
> javac -d out SyncDemo.java && java -cp out SyncDemo        # ①~⑧ 전부
> java -cp out SyncDemo 7                                    # 공정함의 값만 여러 번
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ①의 `incShared()`를 `static synchronized`로 바꾸거나, `synchronized (Counter.class)` 블록으로 바꿔 보세요. 둘 다 2,000,000이 나오나요?
> 2. `Integer lock = 100;`으로 잠그는 코드를 컴파일해 경고를 보고, `java -XX:+UnlockDiagnosticVMOptions -XX:DiagnoseSyncOnValueBasedClasses=2`로 실행해 보세요. 어떤 로그가 찍히나요?
> 3. ⑦의 락 안에서 하는 일을 `spin(300)`에서 `spin(100_000)`으로 키워 보세요. 공정 모드의 손해가 줄어드나요? 왜일까요?

### 🔬 내부 동작

#### 명세가 말하는 모니터

JLS §17.1은 "모든 객체는 모니터와 연결되어 있고, 스레드는 그 모니터를 잠그거나 풀 수 있다. 한 번에 한 스레드만 잠글 수 있고, 같은 스레드는 여러 번 잠글 수 있으며 풀 때마다 한 번씩 되돌린다"고 정해요. 여기에 `wait`·`notify`가 쓰는 **웨이트 셋**(JLS §17.2)이 더해져 모니터가 돼요. 명세는 모니터를 **어떻게** 구현할지는 정하지 않아요. 그래서 모든 객체에 진짜 자료구조가 붙어 있는 게 아니라, 필요할 때만 만들어지는 영리한 구현이 가능해요(13-07).

#### 구조적 잠금

JVM 명세 §2.11.10은 `monitorenter`·`monitorexit`의 짝이 맞는 **구조적 잠금**(structured locking)을 기대해요. `javac`가 만든 코드는 항상 짝이 맞지만, 바이트코드를 직접 만들면 짝이 안 맞게 짤 수도 있어요. 그때 JVM은 메서드가 끝날 때 남은 잠금이 있으면 `IllegalMonitorStateException`을 던질 수 있어요. 자바 언어로는 "잠근 블록 안에서만 풀린다"는 모양 말고는 쓸 수 없어서, 손에 손을 잡는 식(hand-over-hand)으로 락을 번갈아 잡는 패턴은 `synchronized`로 못 만들어요. 그런 모양이 필요하면 `ReentrantLock`을 써요(14장).

#### `Thread.holdsLock`과 블록의 숨은 지역 변수

`Thread.holdsLock(obj)`(자바 1.4)는 현재 스레드가 `obj`의 모니터를 쥐고 있는지 알려 줘요. `assert Thread.holdsLock(lock);`처럼 "이 메서드는 락을 쥔 채 불려야 한다"는 약속을 확인하는 데 써요. 그리고 실습 ⑤의 블록 바이트코드를 보면 `dup`·`astore_1`로 잠근 객체를 **별도 지역 변수에 복사해 두고** 나갈 때 그 변수로 `monitorexit`를 해요. 블록 안에서 `lock` 필드가 다른 객체로 바뀌어도 들어갈 때 잠근 **그 객체**를 풀기 위해서예요. 반대로 말하면, 필드를 바꾸면 다음에 들어오는 스레드는 다른 객체를 잠가요(6절의 "`final`로" 규칙).

#### 가상 스레드와 `synchronized`

자바 21의 가상 스레드는 `synchronized` 블록 안에서 기다리면(I/O, `sleep`) 캐리어 스레드를 놓지 못하고 붙잡았어요("고정", pinning). 모니터의 주인이 캐리어 스레드 기준으로 기록되었기 때문이에요. 자바 24(JEP 491)부터는 모니터를 가상 스레드 기준으로 기록해서, `synchronized` 안에서 기다리거나 모니터 입구에서 막혀도 캐리어를 놓아줘요. 그래서 자바 21~23에서 가상 스레드를 쓸 때 "`synchronized`를 `ReentrantLock`으로 바꾸라"던 조언은 자바 24+에서는 필요 없어요(14-15).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `synchronized` 메서드·블록, 모든 객체의 모니터, `wait`·`notify` | |
| 1.4 | `Thread.holdsLock` | |
| 5 | `ReentrantLock`(공정·비공정 선택, `tryLock`, `lockInterruptibly`), JMM의 잠금 규칙 재정의 | JSR-166, JSR-133 |
| 16 | 값 기반 클래스를 잠그면 `javac` 경고 + `DiagnoseSyncOnValueBasedClasses` | JEP 390 |
| 24 | 가상 스레드가 `synchronized`에서 캐리어를 고정하지 않음 | JEP 491 |

### 🔁 다른 언어로 치면

- **C#**: `lock (obj) { … }`이 자바의 `synchronized` 블록과 거의 같아요(`Monitor.Enter`/`Exit`, 재진입 가능). `lock (this)`·`lock ("문자열")`을 피하라는 같은 경고가 있어요. C# 13부터는 전용 `System.Threading.Lock` 타입이 생겼어요.
- **C++**: `std::mutex`는 재진입이 **안 돼요**. 같은 스레드가 두 번 잠그면 정의되지 않은 동작이라 `std::recursive_mutex`를 따로 써요. 객체마다 락이 붙어 있지 않고, 필요한 곳에 뮤텍스를 직접 둬요.
- **Python**: `threading.Lock`은 재진입이 안 되고 `threading.RLock`이 재진입 가능해요. `with lock:` 문법이 `synchronized` 블록 역할이에요.
- **Go**: `sync.Mutex`는 재진입이 안 되고, 일부러 그렇게 설계했다고 밝혀요("재진입이 필요하면 설계가 잘못된 것"). 객체마다 락은 없어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`synchronized` 메서드는 그 메서드를 한 번에 한 스레드만 실행하게 한다"
> **사실**: 잠그는 건 메서드가 아니라 **객체**예요. 같은 메서드라도 서로 다른 객체에서 불리면 동시에 실행되고(실습 ①의 189만~194만), 다른 메서드라도 같은 객체를 잠그면 서로 막아요.

> [!bug] 🙅 흔한 오해: "`static synchronized`와 `synchronized` 메서드는 서로 배제한다"
> **사실**: 클래스 객체와 인스턴스는 다른 모니터라 동시에 실행됐어요(202 ms, 실습 ②).

> [!bug] 🙅 흔한 오해: "`synchronized`는 느리니 무조건 피해야 한다"
> **사실**: 경합이 없을 때의 `synchronized`는 매우 가벼워요(13-07에서 측정). 실습 ⑦에서도 `synchronized`는 0.3초에 176만~210만 번 잠겼어요. 문제는 `synchronized` 자체보다 **경합과 긴 임계 영역**이에요.

### 🏭 20년차 실무 노트

- **"어떤 락이 무엇을 지키는가"를 적어 두세요.** 필드 옆에 `// lock으로 보호` 주석이나 `@GuardedBy("lock")`(JCIP 어노테이션, Error Prone이 검사)을 달면, 락 없이 접근하는 코드를 리뷰와 정적 분석으로 잡을 수 있어요.
- **임계 영역은 짧게, 안에서 남을 부르지 마세요.** 락 안에서 외부 메서드(콜백, 리스너, 다른 객체의 `synchronized` 메서드)를 부르면 그쪽이 무엇을 잠글지 몰라 데드락 위험이 생겨요(🔮). 필요한 값을 복사해 락 밖에서 부르세요("열린 호출").
- **`Collections.synchronizedList` 같은 래퍼를 순회할 땐 직접 잠가요.** 래퍼의 메서드 하나하나는 래퍼 객체로 잠기지만, 순회(`for` 반복)는 여러 호출이라 `synchronized (list) { for (…) }`로 감싸야 한다고 API 문서가 명시해요. 13-05의 "조합은 안전하지 않다"와 같은 이야기예요.
- **새 코드는 더 높은 수준의 도구부터.** 카운터는 `LongAdder`, 맵은 `ConcurrentHashMap`, 생산자-소비자는 `BlockingQueue`처럼 이미 올바르게 동기화된 도구를 먼저 찾고, `synchronized`는 그걸로 안 되는 작은 불변식에만 써요.

> [!danger] 🔥 실무 사고 — "두 모듈이 서로를 멈춰 세웠어요"
> **증상**: 결제 모듈의 재시도 작업과 알림 모듈의 발송 작업이 하루에 한두 번 함께 멈췄어요. 스레드 덤프에서 두 모듈의 스레드가 모두 `BLOCKED (on object monitor)`였고, 기다리는 대상은 같은 `<0x…>` 주소의 `java.lang.String`이었어요.
> **원인**: 두 팀이 각자 "중복 실행 방지"를 위해 `synchronized ("JOB_LOCK")`을 썼어요. 문자열 리터럴은 JVM에서 하나뿐이라(실습 ⑧) 두 모듈이 같은 모니터를 나눠 쓰게 됐어요. 게다가 결제 쪽은 그 락을 쥔 채 알림 모듈의 메서드를 불렀고, 알림 쪽은 자기 락을 쥔 채 같은 문자열을 잠그는 순서여서, 가끔 서로 반대 순서로 잡아 데드락이 났어요.
> **해결**: 각 모듈에 `private static final Object JOB_LOCK = new Object();`를 따로 두고, 락 안에서 다른 모듈을 부르지 않게 고쳤어요. 정적 분석 규칙으로 문자열·박싱 값에 대한 `synchronized`를 빌드에서 막았어요.
> **교훈**: 락 객체는 **보이지 않는 공유 상태**예요. 누가 같은 객체를 잠글 수 있는지 통제할 수 없는 객체(문자열 리터럴, 박싱 값, `public` 객체의 `this`)는 락으로 쓰지 마세요.

### 🎤 면접 포인트

> [!question]- Q. `synchronized`는 무엇을 잠그나요? 재진입은 무엇인가요?
> **답변 뼈대**: `synchronized`는 코드가 아니라 객체의 모니터를 잠급니다. 모든 객체에는 모니터가 하나씩 있고, 인스턴스 메서드에 붙이면 `this`, `static` 메서드에 붙이면 그 클래스의 `Class` 객체, 블록은 괄호 안의 객체를 잠급니다. 같은 객체의 모니터를 잠그는 코드끼리만 서로 배제되므로, 인스턴스 메서드와 `static` 메서드는 동시에 실행될 수 있고, 서로 다른 객체의 `synchronized` 메서드로 `static` 필드를 고치면 경쟁 조건이 남습니다. 실험에서 200만 중 189만~194만만 남았습니다. 모니터는 재진입 가능해서, 이미 락을 쥔 스레드가 같은 모니터에 다시 들어가면 막히지 않고 재진입 횟수만 늘고, 나갈 때마다 줄어 0이 되면 풀립니다. 그래서 `synchronized` 메서드끼리 서로 부르거나 재귀해도 데드락이 나지 않습니다.
> **꼬리 질문** → "블록 안에서 예외가 나면 락은 어떻게 되나요?" → `javac`가 예외 테이블에 `any` 처리기를 만들어 예외 경로에서도 `monitorexit`를 실행하고, `synchronized` 메서드는 JVM이 메서드를 빠져나갈 때 풀어 줍니다. 그래서 락은 새지 않습니다. 다만 블록 안에서 반쯤 바뀐 상태는 되돌려지지 않으니 불변식을 깨지 않게 짜야 합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18, 2코어): `SyncDemo.java`(①~⑧, ①은 3번, ⑥은 4번씩, ⑦은 두 번), `javap -c -v`(⑤: `ACC_SYNCHRONIZED`, `monitorenter`·`monitorexit`·예외 테이블), `javac` 경고(`[identity] attempt to synchronize on an instance of a value-based class`), `-XX:DiagnoseSyncOnValueBasedClasses=2` 로그, 퀴즈 2(`true true true false false true`)
- JLS §17.1(모니터, 재진입), §17.2(웨이트 셋), §8.4.3.6(`synchronized` 메서드가 잠그는 객체), §14.19(`synchronized` 문 — 예외로 끝나도 잠금 해제)
- JVMS §2.11.10(동기화, 구조적 잠금), §6.5(`monitorenter`·`monitorexit`)
- API 문서: `Thread.holdsLock`, `ReentrantLock(boolean fair)`(공정 모드는 처리량이 낮을 수 있음), `Collections.synchronizedList`(순회 시 직접 동기화)
- JEP 390 · JEP 491 · Brian Goetz 외, 『Java Concurrency in Practice』 2.3절(내장 락, 재진입)
