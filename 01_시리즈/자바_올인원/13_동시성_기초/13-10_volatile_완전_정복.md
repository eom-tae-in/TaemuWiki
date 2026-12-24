---
id: "13-10"
title: volatile 완전 정복
part: "[[13-00_동시성_기초_지도]]"
level: 3
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[13-09_자바_메모리_모델(JMM)]]", "[[13-05_경쟁_조건과_임계_영역]]"]
aliases: [volatile, 볼러틸, 휘발성 변수, volatile 키워드, 가시성 보장, 해제 울타리, 획득 울타리, release, acquire, DCL, double-checked locking, 이중 검사 잠금, 더블 체크 락킹, 싱글톤, singleton, 지연 초기화, lazy initialization, 홀더 관용구, holder idiom, Initialization-on-demand holder, enum 싱글톤, 상태 깃발, 안전한 공개, volatile 배열, AtomicIntegerArray, 값싼 읽기-쓰기 락]
tags: [java/concurrency, level/3, interview]
---

# 13-10. volatile 완전 정복 — 보이게는 하지만 묶어 주지는 않아요

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `volatile` 쓰기는 그 앞의 모든 쓰기를 함께 넘기고(13-09), `volatile` 접근끼리는 하나의 전체 순서가 있어 "둘 다 0"이 0번이 된다는 걸 봤어요.
> **이 노트**는 `volatile`을 언제 쓰고 언제 쓰면 안 되는지 정리해요. 읽기는 `volatile`로, 쓰기만 `synchronized`로 하자 읽기 비용이 25.5 ns에서 0.49 ns로 줄었어요. 반대로 `count++`는 `volatile`로도 안전하지 않아요. 검사 없는 지연 초기화는 1,000번 중 616번 객체를 두 개 만들었어요. 마지막으로 `volatile`이 반드시 필요한 이중 검사 잠금(DCL)과, 그보다 더 빠르고 간단한 홀더 클래스(0.03 ns)를 봐요.
> **다음**은 `volatile` 없이도 안전하게 공개되는 특별한 필드예요: [[13-11_final_필드와_안전한_공개|13-11 final 필드와 안전한 공개]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심 노트 · 🎬 애니메이션

## 1. 한 문장으로, 그리고 비유

> **`volatile` 필드의 읽기와 쓰기는 다른 스레드에 곧바로 보이고 순서가 지켜지며(쓰기 앞의 모든 쓰기가 그 값을 읽은 스레드에 보임), 컴파일러가 없애거나 반복 밖으로 빼지 못해요. 하지만 `count++`처럼 읽고 계산하고 쓰는 여러 단계를 하나로 묶어 주지는 않아요.**

> [!tip] 🏭 자바 공장 비유 — 빨간 게시판
> 공장 복도의 **빨간 게시판**(`volatile` 필드)에는 규칙이 있어요. 쓰기 전에 주머니 속 쪽지를 모두 장부에 반영해야 하고(해제), 게시판을 읽은 직원은 그다음부터 장부를 새로 봐야 해요(획득). 그래서 "준비 끝"이라고 빨간 게시판에 쓰면, 그걸 읽은 직원은 그 전에 준비된 모든 것을 볼 수 있어요. 숙련된 직원도 빨간 게시판만큼은 기억에 의존하지 않고 매번 가서 읽어요.
>
> 하지만 빨간 게시판의 숫자를 "읽고, 머릿속으로 1을 더하고, 다시 쓰는" 사이에 다른 직원이 같은 일을 하면 하나가 사라져요. 게시판은 **한 번의 읽기, 한 번의 쓰기**만 책임져요.
>
> **비유가 깨지는 지점**: 진짜 게시판은 직원들이 줄을 서서 쓰지만, `volatile`에는 줄(락)이 없어요. 여럿이 동시에 쓰면 마지막 쓰기만 남아요. 그리고 빨간 게시판에 **배열**을 걸면 빨간 건 "어느 배열인지 가리키는 쪽지"뿐이고, 배열 안의 칸들은 여전히 평범한 칸이에요(5절).

## 2. 그림으로 먼저

🎬 그림으로 먼저 봐요.

![[13-10_volatile.svg]]

> [!note] 🎬 장면 해설
> ① `volatile` 쓰기는 **해제 울타리**예요. 그 위의 읽기·쓰기는 아래로 내려갈 수 없어요. 아래의 동작이 위로 올라오는 건 허용돼요.
> ② `volatile` 읽기는 **획득 울타리**예요. 그 아래의 읽기·쓰기는 위로 올라갈 수 없어요.
> ③ 짝이 맞으면(B가 A의 `volatile` 쓰기 값을 읽으면) A가 그 전에 쓴 `a`, `b`가 B에게 보장돼요. 울타리 뒤에 쓴 `c`는 보장이 없어요.
> ④ 하지만 `count++`는 읽기·더하기·쓰기 세 단계라서 그 사이에 다른 스레드가 끼어들어요.
> ⑤ DCL에서 `inst = new Single()`은 할당·생성자·참조 대입 세 단계예요. `volatile`이 없으면 대입이 생성자보다 먼저 보일 수 있어요.
> ⑥ `volatile`이면 대입이 해제 울타리라 생성자가 그 뒤로 넘어가지 못해요. 홀더 클래스와 `enum`은 더 간단하고 빨라요.
> ⑦ 실측 정리예요.

## 3. `volatile`이 보장하는 것

| 보장 | 뜻 | 확인한 실험 |
|---|---|---|
| **가시성** | 쓰면 다른 스레드의 다음 읽기에 보임. 컴파일러가 읽기를 반복 밖으로 빼거나 쓰기를 없애지 못함 | `while (!stop)`: 평범하면 영원히, `volatile`이면 0.091 ms 만에 멈춤(13-09) |
| **순서(해제)** | `volatile` 쓰기 앞의 읽기·쓰기는 그 뒤로 못 감 | 메시지 전달 "깃발 1, 데이터 0": 평범 3번 → `volatile` 깃발 0번(13-09) |
| **순서(획득)** | `volatile` 읽기 뒤의 읽기·쓰기는 그 앞으로 못 옴 | 같은 실험 |
| **전체 순서** | 모든 `volatile` 접근에 모든 스레드가 동의하는 하나의 순서 | 저장 버퍼 "둘 다 0": 평범 13만 번 → `volatile` 0번(13-09) |
| **`long`·`double` 원자성** | 64비트 값이 쪼개지지 않음(JLS §17.7) | 64비트 HotSpot은 평범한 필드도 0번이었지만 명세상 보장은 `volatile`만 |

순서 규칙은 이렇게 기억하면 쉬워요. **해제는 "그 전까지 한 일을 공개"하는** 것이라 앞의 일이 뒤로 밀리면 안 되고, **획득은 "공개된 것을 받아 오기"라** 뒤의 일이 앞당겨지면 안 돼요. 반대 방향(울타리 바깥의 동작이 안으로 들어오는 것)은 허용돼요. 그래서 이런 규칙을 "바퀴벌레 모텔"(들어갈 수는 있지만 나올 수는 없는)이라고 부르기도 해요.

**핵심 정리** — `volatile`은 가시성, 해제·획득 순서, 모든 `volatile` 접근의 전체 순서, `long`·`double` 원자성을 보장한다. 해제(쓰기)는 앞의 동작을 뒤로 못 보내고, 획득(읽기)은 뒤의 동작을 앞으로 못 당긴다.

## 4. `volatile`을 써도 되는 곳

`volatile`이 올바른 경우는 세 조건을 모두 만족할 때예요(『Java Concurrency in Practice』 3.1.4).

1. 쓰는 값이 **현재 값에 의존하지 않거나**, 쓰는 스레드가 **하나뿐**이다
2. 그 변수가 **다른 변수와 함께 지켜야 하는 조건**(불변식)에 들어가지 않는다
3. 그 변수에 접근하는 동안 **다른 이유로 락이 필요하지 않다**

이 조건을 만족하는 대표적인 쓰임이에요.

#### 패턴 1: 상태 깃발

```java
private volatile boolean shutdown;
public void shutdown() { shutdown = true; }          // 누가 쓰든 true로만 바꿈 — 현재 값과 무관
public void run() { while (!shutdown) doWork(); }
```

가장 흔한 쓰임이에요. 다만 스레드를 멈추는 용도라면 13-04에서 본 것처럼 **인터럽트**가 더 나을 때가 많아요. 깃발은 `sleep`·`wait`로 잠든 스레드를 깨우지 못하니까요.

#### 패턴 2: 불변 객체를 한 번에 공개하기

```java
private volatile Config current;                      // 참조만 통째로 바꿈
void reload() { current = Config.load(); }            // 새 객체를 다 만든 뒤 대입
Config config() { return current; }                   // 락 없이 읽음
```

새 `Config`의 필드를 모두 채운 **뒤에** `volatile` 대입을 하므로, 참조를 본 스레드는 채워진 필드도 반드시 봐요(해제-획득). 여러 값을 하나의 불변 객체로 묶어 참조 하나로 바꾸면, 2번 조건(다른 변수와의 불변식)도 피할 수 있어요. 13-09 실무 사고의 해결책이 이거였어요.

#### 패턴 3: 한 스레드만 쓰는 값을 여럿이 읽기

센서 값, 마지막 처리 시각, 진행률처럼 한 스레드가 계속 갱신하고 다른 스레드들이 가끔 읽는 값이에요. 쓰는 쪽이 하나면 `count++`도 안전해요(1번 조건의 "쓰는 스레드가 하나뿐").

#### 패턴 4: 값싼 읽기-쓰기 락

```java
final class Counter {
    private volatile int value;
    public synchronized void increment() { value++; }   // 쓰기는 락으로 원자적으로
    public int get() { return value; }                  // 읽기는 volatile만
}
```

쓰기는 락이 원자성을 지키고, 읽기는 `volatile`이 가시성을 지켜요. 읽는 스레드 2개가 각 5천만 번 `get()`하는 동안 쓰는 스레드가 계속 `increment()`하게 했어요(실습 ④, 3번 중 가장 빠른 값).

| `get()` | 읽기 한 번 |
|---|---|
| `synchronized int get()` | 25.48 ns |
| `volatile` 읽기만 | **0.49 ns** |

읽기가 훨씬 많은 값이라면 50배 차이가 나요. 읽는 스레드끼리도 락을 다투지 않으니까요.

**핵심 정리** — `volatile`은 ① 현재 값과 무관하게 쓰거나 쓰는 스레드가 하나, ② 다른 변수와의 불변식이 없음, ③ 다른 이유의 락이 필요 없음, 세 조건에서 올바르다. 대표 패턴은 상태 깃발, 불변 객체 참조 교체, 단일 작성자 값, 읽기는 `volatile`·쓰기는 `synchronized`(읽기 25.48 → 0.49 ns).

## 5. `volatile`로는 안 되는 곳

#### 읽고 계산해서 쓰기

`count++`, `x += 5`, `if (x == null) x = …`처럼 **현재 값을 보고 새 값을 쓰는** 연산은 `volatile`로 안전해지지 않아요. 13-05에서 `volatile int`로 두 스레드가 200만 번씩 `count++`하자 400만 중 180만~283만만 남았어요. 각각의 읽기와 쓰기는 원자적이지만 그 사이가 비어 있어요. `AtomicInteger.incrementAndGet()`이나 `synchronized`를 쓰세요.

#### 여러 변수를 함께 지켜야 할 때

```java
private volatile int lower = 0, upper = 10;          // 조건: lower <= upper
void setLower(int v) { if (v > upper) throw …; lower = v; }
void setUpper(int v) { if (v < lower) throw …; upper = v; }
```

`(0, 10)`에서 한 스레드가 `setLower(8)`, 다른 스레드가 `setUpper(5)`를 동시에 하면 둘 다 검사를 통과해 `(8, 5)`가 될 수 있어요. 각 필드가 `volatile`이어도 두 필드를 함께 보는 검사는 보호되지 않아요. 락으로 묶거나, 두 값을 불변 객체 하나로 만들어 `AtomicReference`로 바꾸세요.

#### 배열 원소

`volatile int[] arr`는 **참조 `arr`만** `volatile`이에요. `arr[0] = 1`은 `volatile` 필드를 읽고 평범한 원소에 쓰는 동작이라 happens-before를 만들지 않아요. `while (arr[0] == 0)` 반복을 새 JVM에서 돌려 봤어요(실습 ⑤).

| 선언 | 결과 |
|---|---|
| `final int[] arr` | 3초 뒤에도 돌고 있음 |
| `volatile int[] arr` | 0.073 ms 만에 멈춤 (구현 덕분, 보장 아님) |
| `AtomicIntegerArray` | 1.2 ms 만에 멈춤 (보장) |

`volatile` 배열이 멈춘 건 매번 `volatile` 읽기를 하니 원소 읽기를 끌어올릴 수 없어서예요. 하지만 쓰는 쪽의 원소 쓰기는 `volatile` 쓰기가 아니라 JMM상 보이는 시점의 약속이 없어요. 원소마다 `volatile`이 필요하면 `AtomicIntegerArray`·`AtomicReferenceArray`나 `MethodHandles.arrayElementVarHandle`을 쓰세요. `AtomicIntegerArray.get(i)`는 내부에서 `VarHandle.getVolatile`을 불러요.

**핵심 정리** — `volatile`로 안 되는 것: 현재 값에 의존하는 쓰기(`count++`: 400만 중 180만~283만), 여러 변수에 걸친 불변식(`lower <= upper`), 배열 원소(참조만 `volatile`). 각각 Atomic 클래스나 락, 불변 객체 + `AtomicReference`, `AtomicIntegerArray`로.

## 6. 이중 검사 잠금(DCL)과 싱글톤

객체를 처음 필요할 때 한 번만 만들고 싶을 때(지연 초기화) 흔히 이렇게 써요.

```java
// ❌ 검사 없이
static Single inst;
static Single get() { if (inst == null) inst = new Single(); return inst; }
```

두 스레드가 동시에 `get()`하게 1,000번 해 봤어요(생성자에 20 μs가 걸리게 함, 실습 ①). **616번** 객체가 두 개 이상 만들어졌고, 615번은 두 스레드가 서로 다른 객체를 받았어요. 13-05의 "확인 후 행동"이에요.

메서드 전체를 `synchronized`로 감싸면 0번이 되지만, 이미 만들어진 뒤에도 **매번** 락을 잡아요. 1억 번 호출에 스레드 하나일 때 15.68 ns, 두 스레드가 동시에 부르면 141.54 ns였어요(실습 ③).

그래서 나온 게 **이중 검사 잠금**이에요. 이미 만들어졌으면 락 없이 돌려주고, 처음 한 번만 락을 잡아요.

```java
private static volatile Single inst;                 // ← volatile이 꼭 필요
static Single get() {
    Single s = inst;                                 // volatile 읽기 한 번
    if (s == null) {                                 // 1차 검사 (락 없이)
        synchronized (Single.class) {
            s = inst;
            if (s == null) inst = s = new Single();  // 2차 검사 (락 안에서)
        }
    }
    return s;
}
```

#### 왜 `volatile`이 필요한가

`inst = new Single()`은 바이트코드로 보면 순서가 맞아요.

```
new           #13   // ① 메모리 할당 (필드는 모두 0)
dup
invokespecial #15   // ② 생성자 실행 (value = 7)
putfield      #7    // ③ 참조 대입 (inst = 그 객체)
```

하지만 같은 스레드에서 결과만 같으면 JIT과 CPU는 ②의 필드 쓰기와 ③의 참조 쓰기 순서를 바꿀 수 있어요. 그러면 1차 검사에서 **락 없이** `inst`를 읽은 다른 스레드가 `null`이 아닌 참조를 보고 그대로 쓰는데, 그 객체의 `value`는 아직 0일 수 있어요. 2차 검사의 락은 만드는 스레드끼리만 보호하고, 락 밖에서 읽는 스레드와는 happens-before가 없어요.

`inst`가 `volatile`이면 ③이 해제 동작이 되어 ②가 그 뒤로 넘어가지 못하고, 1차 검사의 읽기는 획득 동작이 돼요. 그래서 참조를 본 스레드는 다 만들어진 객체를 봐요.

한 스레드가 객체를 만들어 평범한 필드로 공개하고 다른 스레드가 그 필드를 읽어 네 필드의 합을 확인하는 실험을 500만 번씩 두 번 했어요(실습 ②). 이 x86 기계에서는 평범한 필드로 공개해도 **덜 만들어진 객체를 본 횟수가 0번**이었어요. x86은 쓰기끼리 순서를 바꾸지 않고, C2도 이 경우엔 바꾸지 않았어요. 그래도 JMM은 허용하므로, 쓰기 순서를 바꾸는 ARM 같은 프로세서나 다른 컴파일러에서는 나올 수 있어요. "이 기계에서 0번"은 안전의 증거가 아니에요(13-09 실무 노트).

지역 변수 `s`를 쓰는 이유도 있어요. `inst`를 직접 두 번 읽으면(`if (inst == null) … return inst;`) `volatile` 읽기가 두 번이 되고, 이미 만들어진 경우에도 매번 그 비용을 내요. 한 번 읽어 지역 변수에 담아 쓰는 게 관례예요.

#### 더 간단한 방법: 홀더 클래스와 `enum`

```java
// 지연 로딩 홀더 (Initialization-on-demand holder)
final class Single {
    private Single() { }
    private static final class Holder { static final Single INSTANCE = new Single(); }
    static Single get() { return Holder.INSTANCE; }
}

// enum 싱글톤
enum Registry { INSTANCE; /* 필드와 메서드 */ }
```

`Holder` 클래스는 `get()`이 처음 `Holder.INSTANCE`를 건드릴 때 초기화돼요(→ [[04-06_객체_초기화_순서]], [[15-08_클래스_로딩_과정|15-08 클래스 로딩 과정]]). JVM은 클래스 초기화를 **락으로 한 번만** 실행하고, 초기화 중에 쓴 값이 그 클래스를 사용하는 모든 스레드에 보이도록 보장해요. 그래서 `volatile`도 `synchronized`도 필요 없어요.

| 방법 | 스레드 1개 | 스레드 2개 동시 |
|---|---|---|
| `synchronized` 메서드 | 15.68 ns | 141.54 ns |
| DCL + `volatile` | 0.55 ns | 0.58 ns |
| 홀더 클래스 | **0.03 ns** | 0.05 ns |
| `enum` | **0.03 ns** | 0.03 ns |

(1억 번 호출, 5번 중 가장 빠른 값, 실습 ③)

홀더와 `enum`이 거의 0인 건, 초기화가 끝난 뒤 JIT이 `Holder.INSTANCE`를 **상수처럼 접기** 때문이에요. 반복문 안의 읽기 자체가 사라져요. DCL은 매번 `volatile` 읽기를 하니 0.55 ns가 들어요. 그러니 **싱글톤이 필요하면 `enum`이나 홀더**를 먼저 쓰세요. DCL은 인스턴스 필드를 지연 초기화할 때처럼 홀더를 쓸 수 없는 경우에 남겨 두세요. 그리고 스프링 같은 DI 컨테이너를 쓴다면 대부분 싱글톤을 직접 만들 필요가 없어요.

> [!example]- 🔮 예측해 보기: DCL에서 `volatile`을 빼고 대신 `Single`의 모든 필드를 `final`로 만들면 안전할까? (클릭해서 정답 확인)
> **정답**: `Single`의 `final` 필드에 한해서는 안전해요. 다른 스레드는 `null`이 아닌 참조를 보면 생성자에서 쓴 `final` 필드 값을 반드시 봐요.
> **해설**: JMM은 `final` 필드에 특별한 규칙을 둬요. 생성자가 끝날 때 `final` 필드 쓰기가 "얼어붙고", 그 객체의 참조를 얻은 스레드는 경쟁이 있어도 언 값을 봐요. 다만 `final`이 아닌 필드, 그리고 `final` 필드가 가리키는 가변 객체의 **내부 상태 중 생성자 이후에 바뀐 것**은 보장되지 않아요. 생성자 안에서 `this`가 새어 나가면 이 보장도 깨져요. 이 규칙이 다음 노트의 주제예요(→ [[13-11_final_필드와_안전한_공개|13-11 final 필드와 안전한 공개]]).

**핵심 정리** — 검사 없는 지연 초기화는 1,000번 중 616번 객체를 2개 이상 만들었다. `synchronized` 메서드는 안전하지만 매번 락(15.68 ns, 경합 시 141.54 ns). DCL은 `volatile`이 있어야 덜 만들어진 객체를 피한다(대입 = 해제, 1차 검사 = 획득). 싱글톤은 `enum`이나 홀더 클래스가 가장 간단하고 빠르다(0.03 ns).

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `volatile` = 가시성 + 순서(쓰기는 해제, 읽기는 획득) + 전체 순서 + `long`·`double` 원자성
> 2. 원자성은 아님: `count++`·확인 후 대입·여러 변수 불변식은 Atomic이나 락
> 3. 올바른 조건: 현재 값과 무관하게 쓰거나 쓰는 스레드가 하나 · 다른 변수와 불변식 없음 · 다른 락 불필요
> 4. 패턴: 상태 깃발, 불변 객체 참조 교체, 읽기 `volatile` + 쓰기 `synchronized`(읽기 25.48 → 0.49 ns)
> 5. `volatile` 배열은 참조만 — 원소는 `AtomicIntegerArray`
> 6. DCL엔 `volatile` 필수 — 하지만 싱글톤은 `enum`·홀더 클래스(0.03 ns)가 먼저

## 8. ✅ 스스로 설명해 보기

- [ ] `volatile` 쓰기와 읽기가 각각 어떤 방향의 재정렬을 막는지 말할 수 있다
- [ ] `volatile`이 올바르게 쓰이는 세 조건을 말하고, 상태 깃발이 왜 조건을 만족하는지 설명할 수 있다
- [ ] `volatile int count`의 `count++`가 왜 안전하지 않은지 설명할 수 있다
- [ ] DCL에서 `volatile`을 빼면 무엇이 잘못될 수 있는지 `new`의 세 단계로 설명할 수 있다
- [ ] 홀더 클래스 싱글톤이 락 없이 안전하고 빠른 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `volatile int count`에 두 스레드가 `count++`를 해도 결과는 정확하다
> B. `volatile` 쓰기 앞에서 쓴 평범한 필드 값은, 그 `volatile` 값을 읽은 스레드에게 보인다
> C. `volatile int[] arr`이면 `arr[i] = v`도 `volatile` 쓰기다
> D. 한 스레드만 값을 쓰고 여러 스레드가 읽는다면 `volatile`로 충분하다
> E. DCL에서 `inst`를 `volatile`로 두면 2차 검사의 `synchronized`는 없어도 된다
> **정답**: B, D
> **해설**: `count++`는 읽기·더하기·쓰기 세 동작이라 사이에 끼어들 수 있어요(A, 13-05에서 400만 중 180만~283만). `volatile` 쓰기는 해제 동작이라 앞의 쓰기를 함께 넘겨요(B). 배열은 참조만 `volatile`이에요(C, 원소는 `AtomicIntegerArray`). 쓰는 스레드가 하나면 "현재 값에 의존하는 쓰기" 문제가 없어요(D). 락이 없으면 두 스레드가 모두 `null`을 보고 각자 만들어요(E). `volatile`은 가시성을, 락은 "한 번만 만들기"를 맡아요.

> [!example]- 🧩 퀴즈 2: `a`는 평범한 `int`, `ready`는 `volatile boolean`이고 처음엔 `0`, `false`예요. 읽는 스레드가 `ready`를 `true`로 봤다면 `a`로 읽을 수 있는 값은? (클릭해서 정답 확인)
> ```java
> // 쓰는 스레드              // 읽는 스레드
> a = 1;                      if (ready) {
> ready = true;                   int r = a;   // r = ?
> a = 2;                      }
> ```
> **정답**: `1` 또는 `2`. `0`은 나올 수 없어요.
> **해설**: `a = 1`은 `ready = true`(해제) 앞에 있어서, `ready`를 `true`로 본 읽는 스레드에게 반드시 보여요. 그래서 0은 불가능해요. 하지만 `a = 2`는 울타리 뒤의 쓰기라 보일 수도, 아직 안 보일 수도 있어요(1과 2 모두 가능). 500만 번씩 두 번 돌려 보니 `ready`를 본 경우 `a`는 `2`가 51만·33만 번, `1`이 2번·49번이었고 `0`은 한 번도 없었어요.

> [!success] ➡️ 다음 노트
> [[13-11_final_필드와_안전한_공개|13-11 final 필드와 안전한 공개]] — 퀴즈의 🔮에서 본 `final` 필드의 특별한 규칙과, 생성자에서 `this`가 새어 나가면 그 규칙마저 깨지는 이유를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`volatile`이 기계어가 되는 법, 홀더가 공짜인 이유, JDK 안의 `volatile` 사용법, 의도된 데이터 경쟁) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/13-10/` (`VolatileDemo.java`, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/13-10
> javac -d out VolatileDemo.java
> java -Dstdout.encoding=UTF-8 -cp out VolatileDemo       # ①~⑤ 전부 (약 1분 30초)
> java -Dstdout.encoding=UTF-8 -cp out VolatileDemo 3     # 싱글톤 비용만
> javap -c -p -cp out 'VolatileDemo$Dcl'                  # DCL의 바이트코드
> javac -d quiz/qout quiz/Quiz.java && java -Dstdout.encoding=UTF-8 -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. ③에서 DCL의 지역 변수 `s`를 없애고 `inst`를 직접 두 번 읽게 바꿔 보세요. 비용이 얼마나 늘어나나요?
> 2. 5절의 `lower`/`upper` 예를 두 스레드로 돌려 `lower > upper`가 되는 순간을 잡아 보세요. 그다음 두 값을 `record Range(int lower, int upper)`로 묶고 `AtomicReference<Range>`와 `compareAndSet`으로 고쳐 보세요.
> 3. ④의 `CheapCounter`에서 `increment()`의 `synchronized`를 빼면 어떻게 되나요? 쓰는 스레드를 2개로 늘려 확인해 보세요.

### 🔬 내부 동작

#### `volatile`이 기계어가 되는 법

JSR-133 시절 Doug Lea가 정리한 "JSR-133 Cookbook"은 `volatile`을 장벽으로 이렇게 옮겨요.

```
[StoreStore]            ← 앞의 쓰기가 volatile 쓰기 뒤로 못 감
volatile 쓰기
[StoreLoad]             ← volatile 쓰기가 뒤의 volatile 읽기 뒤로 못 감 (가장 비쌈)

volatile 읽기
[LoadLoad][LoadStore]   ← 뒤의 읽기·쓰기가 volatile 읽기 앞으로 못 옴
```

x86은 StoreLoad 말고는 하드웨어가 이미 지키므로 `volatile` 쓰기 뒤의 `lock addl [rsp], 0` 하나만 실제 명령이 돼요(13-09). 그래서 x86에서 `volatile` 읽기는 평범한 `mov`이고, 4절의 0.49 ns가 그 값이에요. ARM64에서는 `volatile` 읽기가 `ldar`, 쓰기가 `stlr`(획득·해제 전용 명령)이 돼요. 이 장벽들은 C2에게도 장벽이라 읽기를 반복 밖으로 빼거나 쓰기를 합치지 못해요.

#### 홀더 클래스가 공짜인 이유

`Holder.INSTANCE`를 처음 읽는 바이트코드(`getstatic`)는 클래스가 초기화됐는지 확인해야 해요. 초기화 중이면 다른 스레드는 기다리고(JVMS §5.5의 초기화 락), 끝나면 모두 같은 값을 봐요. 그런데 C2가 메서드를 컴파일할 때 이미 `Holder`가 초기화돼 있으면, 확인 코드를 아예 넣지 않고 `static final` 필드를 **상수**로 취급해요. 반복문에서 `Holder.INSTANCE.value`를 1억 번 읽는 코드가 "상수 7을 1억 번 더하기"가 되니, 반복 자체가 거의 사라질 만큼 최적화돼요. 0.03 ns의 정체예요. 같은 이유로 `static final`로 바로 만드는 즉시 초기화 싱글톤도 공짜예요. 지연 로딩이 정말 필요한지 먼저 따져 보세요. 클래스는 어차피 처음 쓸 때 로딩되니까요.

#### JDK 안에서 `volatile`을 쓰는 법

JDK 25의 `ConcurrentHashMap`은 테이블 참조를 `volatile`로 두고(`transient volatile Node<K,V>[] table;`), 배열 칸은 `Unsafe`의 획득·해제 접근으로 읽고 써요.

```java
static final <K,V> Node<K,V> tabAt(Node<K,V>[] tab, int i) {
    return (Node<K,V>)U.getReferenceAcquire(tab, ((long)i << ASHIFT) + ABASE);
}
static final <K,V> void setTabAt(Node<K,V>[] tab, int i, Node<K,V> v) {
    U.putReferenceRelease(tab, ((long)i << ASHIFT) + ABASE, v);
}
```

5절의 "배열 원소는 `volatile`이 아니다" 문제를 칸 단위의 획득·해제로 푼 거예요. 메시지 전달(새 노드를 공개하고 읽기)에는 `volatile`보다 약한 획득·해제로 충분하다는 13-09의 결과와 같은 판단이에요.

#### 의도된 데이터 경쟁 — `String.hashCode()`

반대로 `volatile` 없이 경쟁을 **일부러** 허용하는 코드도 있어요. JDK 25 `String`의 해시 캐시예요.

```java
private int hash;            // 기본값 0
private boolean hashIsZero;
public int hashCode() {
    // The hash or hashIsZero fields are subject to a benign data race, ...
    int h = hash;
    if (h == 0 && !hashIsZero) {
        h = isLatin1() ? StringLatin1.hashCode(value) : StringUTF16.hashCode(value);
        if (h == 0) hashIsZero = true; else hash = h;
    }
    return h;
}
```

여러 스레드가 동시에 처음 부르면 각자 해시를 계산해 같은 값을 써요. 다른 스레드의 쓰기를 못 보면 다시 계산할 뿐이에요. ① 계산 결과가 항상 같고(불변 상태에서 계산), ② `int` 쓰기는 쪼개지지 않고, ③ 필드를 한 번만 읽어 지역 변수로 쓰기 때문에 안전해요. "단일 검사 관용구"(single-check idiom)라고 해요. 이 세 조건을 정확히 따지지 못하겠다면 따라 하지 마세요. 주석에 적힌 것처럼 JDK 개발자들도 조심스럽게 쓰는 기법이에요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `volatile` 키워드 — 그러나 옛 메모리 모델에선 평범한 접근과의 재정렬을 막지 못해 DCL이 `volatile`로도 깨짐 | |
| 5 | `volatile`에 해제·획득 의미 부여 → `volatile` DCL이 올바르게 동작 | JSR-133 |
| 5 | `AtomicInteger`·`AtomicIntegerArray`·`AtomicReference` | JSR-166 |
| 9 | `VarHandle`로 배열 원소·필드에 `getVolatile`·`getAcquire` 등 접근 모드, Atomic 클래스 내부도 `VarHandle`로 | JEP 193 |
| 25 | 변화 없음 | |

### 🔁 다른 언어로 치면

- **C/C++**: `volatile`은 **이름만 같고 전혀 달라요.** 하드웨어 레지스터처럼 "컴파일러가 접근을 없애지 말 것"만 뜻하고 스레드 간 순서나 가시성을 보장하지 않아요. 자바의 `volatile`에 해당하는 건 `std::atomic<T>`(기본 `memory_order_seq_cst`)예요. C++ 코드를 읽을 때 가장 헷갈리는 지점이에요.
- **C#**: `volatile`이 있지만 읽기는 획득, 쓰기는 해제만 보장해요. 자바처럼 저장 버퍼 "둘 다 0"(13-09 SB)을 막지는 않아요. 전체 순서가 필요하면 `Interlocked`나 `Thread.MemoryBarrier()`를 써요.
- **Go**: `volatile`이 없어요. `sync/atomic`의 `Load`·`Store`(순차적 일관성)를 써요.
- **Kotlin**: `@Volatile` 애노테이션이 JVM에서 그대로 `volatile` 필드가 돼요. 싱글톤은 `object` 선언이 홀더 방식처럼 클래스 초기화로 만들어져요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`volatile`이면 스레드 안전하다"
> **사실**: `volatile`은 한 번의 읽기·쓰기를 보이게 할 뿐이에요. `count++`, 확인 후 대입, 여러 필드의 불변식은 여전히 깨져요(5절). 13-05에서 `volatile int`의 `count++`는 400만 번 중 180만~283만만 셌어요.

> [!bug] 🙅 흔한 오해: "DCL은 깨진 패턴이니 쓰면 안 된다"
> **사실**: 자바 5 이전엔 `volatile`로도 고칠 수 없어 "깨진 패턴"으로 유명했어요. 자바 5(JSR-133)부터 `volatile`을 붙이면 올바르게 동작해요. 다만 싱글톤 용도라면 홀더나 `enum`이 더 간단하고 빨라요(0.55 vs 0.03 ns).

> [!bug] 🙅 흔한 오해: "`volatile`은 비싸니 피해야 한다"
> **사실**: x86에서 `volatile` 읽기는 평범한 읽기와 같은 명령이에요(0.49 ns). 비용은 쓰기 쪽에 있고(약 2.5 ns, 13-09), 그마저 락(경합 없이 15~25 ns, 경합 시 141 ns)보다 훨씬 싸요. 정말 비싼 건 여러 코어가 같은 `volatile` 변수에 계속 쓰는 경우예요(캐시 줄 핑퐁, 14장).

### 🏭 20년차 실무 노트

- **`volatile`을 볼 때마다 "쓰는 스레드가 몇 개인가"를 물어보세요.** 하나면 대부분 괜찮고, 여럿이면서 현재 값에 의존한다면 버그예요. 코드 리뷰에서 가장 빨리 찾는 동시성 버그가 `volatile` 필드에 대한 `++`·`+=`예요.
- **설정·라우팅 테이블·캐시 스냅숏은 "불변 객체 + `volatile` 참조 교체"가 정석이에요.** 읽는 쪽은 락 없이 일관된 스냅숏을 얻고, 쓰는 쪽은 새 객체를 만들어 한 번에 바꿔요. 쓰는 쪽이 여럿이면 `AtomicReference.updateAndGet`으로 바꾸세요.
- **싱글톤을 손으로 만들 일이 있으면 `enum`부터.** 직렬화·리플렉션 공격으로 두 번째 인스턴스가 생기는 문제까지 JVM이 막아 줘요. 지연 로딩이 필요하면 홀더. DCL은 인스턴스 필드의 지연 초기화처럼 홀더를 못 쓸 때만이에요.
- **`volatile` 필드는 `private`으로 두고 접근을 메서드로 감싸세요.** 바깥에서 `obj.flag++`를 하는 순간 원자성 문제가 새어 나가요.

> [!danger] 🔥 실무 사고 — "요청 수 통계가 실제보다 적게 나와요"
> **증상**: API 서버의 대시보드에 보이는 초당 요청 수가 로드 밸런서 로그보다 꾸준히 10~30% 적었어요. 트래픽이 적은 새벽에는 거의 일치했어요.
> **원인**: 통계 클래스가 `private volatile long requests;`를 두고 요청 스레드마다 `requests++`를 했어요. 작성자는 "`volatile`이면 모든 스레드가 최신 값을 보니 안전하다"고 생각했어요. 하지만 `++`는 읽기·더하기·쓰기라서 동시에 들어온 요청끼리 증가분이 사라졌어요. 동시 요청이 많을수록 더 많이 사라졌어요.
> **해결**: `LongAdder`로 바꿨어요. 여러 스레드가 자주 더하고 가끔 합계를 읽는 통계에 가장 맞는 도구예요(14장). 함께 쓰던 `volatile long lastRequestAt`(마지막 요청 시각)은 현재 값과 무관한 단순 대입이라 그대로 뒀어요.
> **교훈**: `volatile`은 "보이게"만 해요. "빠뜨리지 않게"는 원자적 연산의 몫이에요. 부하가 낮을 때 맞는 숫자는 동시성 코드의 증명이 아니에요.

### 🎤 면접 포인트

> [!question]- Q. `volatile`은 무엇을 보장하고 무엇을 보장하지 않나요? DCL에 왜 `volatile`이 필요한가요?
> **답변 뼈대**: `volatile`은 가시성과 순서를 보장합니다. 한 스레드가 `volatile` 필드에 쓰면 이후 그 필드를 읽는 스레드가 그 값을 보고, `volatile` 쓰기 앞에서 한 모든 쓰기도 함께 보입니다. 컴파일러가 읽기를 반복 밖으로 빼거나 쓰기를 없애지도 못합니다. 또 64비트 `long`·`double`의 읽기·쓰기를 원자적으로 만듭니다. 하지만 `count++` 같은 읽기-수정-쓰기는 원자적으로 만들지 못해서, 여러 스레드가 쓰면 Atomic 클래스나 락이 필요합니다. DCL에서는 `inst = new Single()`이 할당, 생성자 실행, 참조 대입으로 나뉘는데, `volatile`이 없으면 JIT이나 CPU가 생성자의 필드 쓰기보다 참조 대입을 먼저 보이게 할 수 있습니다. 그러면 1차 검사에서 락 없이 읽은 스레드가 덜 만들어진 객체를 받습니다. `volatile`이면 참조 대입이 해제 동작이라 그 앞의 생성자 쓰기가 함께 보장됩니다.
> **꼬리 질문** → "그럼 싱글톤은 어떻게 만드는 게 좋나요?" → `enum` 싱글톤이나 지연 로딩 홀더 클래스를 씁니다. 클래스 초기화는 JVM이 한 번만, 스레드 안전하게 실행하고, 초기화 뒤에는 JIT이 상수처럼 다룹니다. 측정해 보니 호출 한 번에 홀더와 `enum`은 0.03 ns, `volatile` DCL은 0.55 ns, `synchronized` 메서드는 15.68 ns였고 두 스레드가 동시에 부르면 141 ns까지 늘었습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, x86-64 리눅스 6.18, 2코어): `VolatileDemo.java`(① 1,000번, ② 500만 번 × 2회, ③ 1억 번 × 5회, ④ 3회, ⑤ 새 JVM 3개), `javap -c`(DCL 바이트코드), 퀴즈 2(500만 번 × 2회: `{-1=4480560, 1=2, 2=519438}`, `{-1=4665749, 1=49, 2=334202}`)
- JLS §8.3.1.4(`volatile` 필드), §17.4.4~17.4.5(동기화 순서·happens-before), §17.7(`long`·`double`), §12.4.2(클래스 초기화 절차); JVMS §5.5(초기화)
- JDK 25 소스: `java/util/concurrent/ConcurrentHashMap.java`(`table`, `tabAt`·`setTabAt`), `java/lang/String.java`(`hashCode`의 benign data race 주석), `java/util/concurrent/atomic/AtomicIntegerArray.java`(`get` → `getVolatile`)
- Doug Lea, "The JSR-133 Cookbook for Compiler Writers"; Bill Pugh 외, "The 'Double-Checked Locking is Broken' Declaration"
- Brian Goetz 외, 『Java Concurrency in Practice』 3.1.4(`volatile` 변수), 16.2.4(DCL), 16.2.3(지연 초기화 홀더); Joshua Bloch, 『Effective Java』 3판 아이템 3(`enum` 싱글톤), 83(지연 초기화)
