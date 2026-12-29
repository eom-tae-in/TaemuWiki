---
title: 11. 동시성 및 병렬성
part: "11"
tags: [cs]
aliases: [동시성, 병렬성, 경쟁 상태, 자바 메모리 모델, happens-before, volatile, CAS, 뮤텍스, 세마포어, 스레드 풀, 가상 스레드, 역압, 암달의 법칙]
checked: 2026-12-23
env: JDK 25, PostgreSQL 18
---

# 11 · 동시성 및 병렬성: 한 JVM 안에서 성공한 동기화가 두 인스턴스에서도 충분할까요?

**아니요. `synchronized`는 한 서버 안에서만 줄을 세워서, 서버가 둘이면 둘 다 승인돼요.**

![서버 1과 서버 2가 저마다 자기 잠금을 얻어 U1과 U2가 둘 다 B17을 AVAILABLE로 읽고, DB에는 승인이 2건 생기는 그림](assets/cs11_서버마다_따로인_잠금.svg)

- 잠금의 범위는 지키려는 것의 범위와 맞아야 해요.
- 서버가 여럿이면 모두가 거치는 DB의 조건부 갱신과 유일 제약으로 막아요.
- 많이 돌려 성공한 것은 증명이 아니에요. 나쁜 순서를 직접 만들어 봐요.

**읽고 나면 할 수 있는 것**

- 동시성과 병렬성, 원자성과 가시성과 순서를 구분할 수 있어요.
- 잠들기(`sleep`)에 기대지 않고 경쟁 상태를 언제나 드러내는 테스트를 만들 수 있어요.
- 보호 장치 하나를 보고 두 사람의 경쟁과 겹친 요청 중 무엇을, 어느 범위까지 지키는지 말할 수 있어요.
- 스레드 풀과 가상 스레드를 고르고, 뒤에 있는 DB를 보호할 수 있어요.
- "만 번 돌려도 괜찮았다"가 무엇을 증명하고 무엇을 증명하지 못하는지 설명할 수 있어요.

**이동** [← 10 소프트웨어 공학](10-software-engineering.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [12 정보보안 →](12-security.md)

## 이 파트의 목차

> [!note]- 펼치면 항목과 소절로 바로 갈 수 있어요
> - [01 정의와 등장 배경: 한 번에 하나씩 하면 안 되나요?](#^p11-s01)
> - [02 선수 지식](#^p11-s02)
> - [03 기초 개념: CPU가 하나여도 두 사람이 함께 빌릴 수 있을까요?](#^p11-s03)
>   - [3.1 겹쳐 진행하는 것과 같은 순간에 하는 것은 달라요](#^p11-s03-1) · 동시성과 병렬성
>   - [3.2 끼어들기, 안 보임, 뒤바뀐 순서는 다른 문제예요](#^p11-s03-2) · 원자성·가시성·순서
>   - [3.3 잠금은 몇 명까지 들여보내는지로 골라요](#^p11-s03-3) · 뮤텍스·세마포어·모니터
> - [04 핵심 개념: 어떤 장치로 막아야 서버가 둘이어도 한 건일까요?](#^p11-s04)
>   - [4.1 약속이 있어야 먼저 쓴 것이 보여요](#^p11-s04-1) · Java 메모리 모델과 happens-before
>   - [4.2 volatile은 보이게만 하고, 끼어드는 것은 못 막아요](#^p11-s04-2)
>   - [4.3 내가 본 값 그대로일 때만 바꾸고, 아니면 다시 해요](#^p11-s04-3) · CAS와 원자 변수
>   - [4.4 잠그는 순서를 통일하면 교착이 안 생겨요](#^p11-s04-4) · 교착·기아·라이브락
>   - [4.5 다툼과 겹침을 모두 막으려면 장치 둘을 합쳐요 (완료 과제)](#^p11-s04-5) · 보호 장치마다 다른 범위
> - [05 내부 동작 원리: 가끔만 나오는 버그를 언제나 나오게 할 수 있을까요?](#^p11-s05)
>   - [5.1 갱신은 둘째가 덮어쓸 때 사라져요](#^p11-s05-1) · 갱신이 사라지는 순서
>   - [5.2 시간이 아니라 신호로 나쁜 순서를 만들어요 (완료 과제)](#^p11-s05-2) · 실행 순서를 제어하기
>   - [5.3 두 사람의 경쟁과 겹친 요청은 옳은 답이 달라요](#^p11-s05-3) · 두 사람의 경쟁과 같은 요청의 겹침
> - [06 심화 개념: 가상 스레드로 바꾸니 0.07초에 끝났어요. 빨라진 걸까요?](#^p11-s06)
>   - [6.1 줄이 가득 차야 스레드가 늘어나요](#^p11-s06-1) · 스레드 풀
>   - [6.2 가상 스레드는 더 빨리가 아니라 더 많이 겹쳐요](#^p11-s06-2)
>   - [6.3 밀릴 때 어떻게 할지 미리 골라요](#^p11-s06-3) · 비동기 작업과 역압
>   - [6.4 나눌 수 없는 부분이 한계를 정해요](#^p11-s06-4) · 암달의 법칙
> - [07 대안과 트레이드오프](#^p11-s07)
> - [08 코드와 실습](#^p11-s08)
> - [09 실무 적용](#^p11-s09)
> - [10 장애와 해결: 서버를 두 대로 늘린 날부터 같은 자전거가 두 번 나가요](#^p11-s10)
> - [11 다른 CS 분야와의 연결](#^p11-s11)
> - [12 흔한 오해](#^p11-s12)
> - [13 면접과 꼬리 질문](#^p11-s13)
> - [14 복습 문제와 해설](#^p11-s14)
> - [15 핵심 요약과 근거](#^p11-s15)

<a id="^p11-s01"></a>

## 01 정의와 등장 배경: 한 번에 하나씩 하면 안 되나요? ^p11-s01

### 기다리는 동안 놀지 않으려고 겹쳐요

![한 번에 하나씩 하면 DB를 기다리는 50ms 동안 CPU가 쉬고, 겹치면 같은 시간에 세 요청의 기다림이 겹쳐 진행되는 시간표](assets/cs11_겹쳐서_기다리기.svg)

요청 하나가 DB를 50ms 기다리면, 한 번에 하나씩으로는 1초에 20건이에요. 기다리는 동안 다른 요청을 받으면 같은 컴퓨터로 수백 건을 처리할 수 있어요.

### 겹치면 두 흐름이 같은 것을 만져요

각각은 맞는 코드인데 섞이면 틀려요. 더 곤란한 것은 **거의 언제나 맞는다**는 거예요. 내 컴퓨터에서 천 번 돌려도 멀쩡하다가, 손님이 몰린 토요일 저녁에 한 번 틀려요.

| 흔한 버그 | 동시성 버그 |
|---|---|
| 같은 입력이면 늘 틀려요 | 같은 입력인데 가끔 틀려요 |
| 한 줄씩 따라가면 보여요 | 따라가려고 멈추면 순서가 바뀌어 사라져요 |
| 테스트가 잡아요 | 테스트가 대개 통과해요 |

그래서 많이 돌려 보는 것으로는 부족해요. **나쁜 순서를 상상하고, 그 순서를 직접 만들어 확인하고, 그 순서가 아예 불가능하게 만드는 것**이에요.

<a id="^p11-s02"></a>

## 02 선수 지식 ^p11-s02

| 필요한 것 | 짧은 복습 | 돌아갈 곳 |
|---|---|---|
| 스레드와 프로세스 | 스레드는 힙을 함께 쓰고, 프로세스는 따로 써요 | [03번 3.2 프로세스와 스레드](03-operating-systems.md#^p03-s03-2) |
| 한 줄은 여러 명령 | `version + 1`은 읽기, 더하기, 쓰기예요 | [08번 5.1 한 줄이 바이트코드로 실행되기까지](08-programming-languages.md#^p08-s05-1) |
| 캐시와 메모리 순서 | 코어마다 캐시가 있고 쓰기가 늦게 보일 수 있어요 | [02번 6.3 거짓 공유와 메모리 순서](02-architecture.md#^p02-s06-3) |
| 조건부 갱신과 유일 제약 | DB가 줄을 세우고 하나만 통과시켜요 | [07번 4.3 조건부 갱신](07-databases.md#^p07-s04-3) |

**진단 질문**

- `volatile int count`에 여러 스레드가 `count++`를 하면 안전할까요? 그렇다고 생각했다면 [11번 4.2 volatile](11-concurrency.md#^p11-s04-2)에서 결과를 확인해요.
- 가상 스레드를 쓰면 DB가 더 많은 요청을 처리할 수 있을까요? [11번 6.2 가상 스레드](11-concurrency.md#^p11-s06-2)에서 확인해요.

<a id="^p11-s03"></a>

## 03 기초 개념: CPU가 하나여도 두 사람이 함께 빌릴 수 있을까요? ^p11-s03

**네. 읽고 쓰는 사이에 순서가 바뀌면 CPU가 하나여도 둘 다 빌려요.**

![CPU 하나가 U1의 읽기, U2의 읽기, U1의 쓰기, U2의 쓰기를 차례로 실행해 둘 다 AVAILABLE을 읽고 승인하는 시간표](assets/cs11_CPU가_하나여도.svg)

- 동시성은 겹쳐 진행하는 구조, 병렬성은 같은 순간의 실행이에요.
- 끼어들기, 안 보임, 뒤바뀐 순서는 서로 다른 문제라 약도 달라요.
- 읽는 쪽과 쓰는 쪽이 같은 잠금을 써야 막혀요.

<a id="^p11-s03-1"></a>

### 3.1 겹쳐 진행하는 것과 같은 순간에 하는 것은 달라요 ^p11-s03-1

![동시성은 CPU 하나가 두 일을 조각내 번갈아 하고, 병렬성은 CPU 둘이 두 일을 같은 순간에 하는 비교](assets/cs11_번갈아와_동시에.svg)

- **동시성(concurrency)**: 여러 일이 **겹쳐서 진행 중**인 것. 구조의 이야기예요.
- **병렬성(parallelism)**: 여러 일이 **정말 같은 순간에** 실행되는 것. 실행의 이야기예요.

그림에서 한 요리사가 국과 채소를 번갈아 맡으면 동시성, 두 요리사가 나눠 맡으면 병렬성이에요. **요리와 다른 점**은, 요리사는 자기가 언제 손을 바꿀지 정하지만 스레드는 **운영체제가 아무 때나** 바꾼다는 거예요. 채소를 반쯤 썰다가도 바뀌어요.

| | CPU 하나 | CPU 넷 |
|---|---|---|
| 기다리는 일이 많은 서버 | 동시성만으로 크게 좋아져요 | 더 좋아져요 |
| 계산만 하는 일 | 겹쳐도 빨라지지 않아요 | 네 배 가까이 빨라질 수 있어요 |

**CPU가 여럿인 것은 경쟁 상태의 조건이 아니에요.** 문제를 더 자주 보이게 할 뿐이에요.

<a id="^p11-s03-2"></a>

### 3.2 끼어들기, 안 보임, 뒤바뀐 순서는 다른 문제예요 ^p11-s03-2

![평범한 필드를 보며 도는 반복은 다른 스레드가 값을 바꾼 지 1.5초가 지나도 멈추지 않고, volatile 필드는 바로 멈춘 결과](assets/cs11_보이지_않는_값.svg)

동시성 문제는 세 가지로 나뉘어요. 섞어서 부르면 엉뚱한 약을 써요.

| 문제 | 묻는 것 | 대여 예 |
|---|---|---|
| **원자성** | 중간에 남이 끼어들 수 있나? | 상태를 보고 나서 바꾸기 전에 다른 사람도 봄 |
| **가시성** | 내가 쓴 것을 남이 보게 되나? | "점검 중" 표시를 켰는데 다른 스레드가 계속 못 봄 |
| **순서** | 내가 쓴 순서대로 남에게 보이나? | 자료를 채우고 "준비됨"을 켰는데, 남은 "준비됨"을 보고도 빈 자료를 봄 |

> [!quote]- 코드와 실제 출력 전체: 다른 스레드가 바꾼 값을 보는지
> ```java title="labs/11/Visible.java"
> import java.util.concurrent.TimeUnit;
>
> /** 다른 스레드가 바꾼 값을 언제까지나 못 볼 수 있어요. */
> public class Visible {
>     static boolean plainStop; static volatile boolean volatileStop;
>
>     static String watch(Thread reader, Runnable stop) throws InterruptedException {
>         reader.setDaemon(true); reader.start();
>         Thread.sleep(300);                                        // 읽는 쪽이 충분히 돌아 최적화되게
>         stop.run();
>         reader.join(1_500);
>         return reader.isAlive() ? "1.5초가 지나도 못 봄" : "바로 멈춤";
>     }
>
>     public static void main(String[] args) throws Exception {
>         long[] spins = new long[2];
>         System.out.println("평범한 필드  " + watch(new Thread(() -> { while (!plainStop) spins[0]++; }), () -> plainStop = true));
>         System.out.println("volatile     " + watch(new Thread(() -> { while (!volatileStop) spins[1]++; }), () -> volatileStop = true));
>         System.exit(0);
>     }
> }
> ```
>
> ```text title="labs/11/Visible_xint.out"
> 평범한 필드  바로 멈춤
> volatile     바로 멈춤
> ```
>
> ```text title="labs/11/Visible.out"
> 평범한 필드  1.5초가 지나도 못 봄
> volatile     바로 멈춤
> ```

**못 본 이유는 대개 CPU 캐시가 아니라 컴파일러예요.** JIT가 "이 반복 안에서 값을 바꾸는 코드가 없네"라고 보고 **한 번만 읽도록** 바꾼 거예요. 해석만 하게(`-Xint`) 하니 둘 다 바로 멈췄어요. 혼자 도는 코드라면 완전히 옳은 최적화예요. 다른 스레드가 있다는 것을 **우리가 알려 주지 않았을 뿐**이에요.

<a id="^p11-s03-3"></a>

### 3.3 잠금은 몇 명까지 들여보내는지로 골라요 ^p11-s03-3

![뮤텍스는 한 명만, 모니터는 한 명과 조건을 기다리는 대기실, 세마포어는 정한 수만큼 들여보내는 비교](assets/cs11_몇_명까지_들어가나.svg)

| 도구 | 하는 일 | Java | 쓰는 때 |
|---|---|---|---|
| 뮤텍스(mutex) | 한 번에 하나만. 쥔 쪽이 풀어요 | `ReentrantLock` | 불변 조건을 지키며 고치기 |
| 모니터(monitor) | 뮤텍스 + "조건이 될 때까지 기다리기" | `synchronized`, `wait`/`notify` | 객체 하나를 통째로 보호 |
| 세마포어(semaphore) | 한 번에 **N개까지.** 누가 풀어도 돼요 | `Semaphore` | DB에 동시에 20개까지만 |

**임계 구역(critical section)은** 한 번에 하나만 들어가야 하는 코드예요. 크기를 정하는 기준은 **불변 조건**이에요. "상태가 `HELD`면 승인이 있다"를 지키려면 상태와 승인을 **함께** 감싸야 해요. 둘을 따로 잠그면 그 사이가 틈이에요. 반대로 문자 보내기까지 넣으면 모두가 문자 업체를 기다려요.

**읽는 쪽과 쓰는 쪽이 같은 잠금을 써야 해요.** 쓰는 쪽만 `synchronized`로 감싸면 아무것도 막지 못해요.

<a id="^p11-s04"></a>

## 04 핵심 개념: 어떤 장치로 막아야 서버가 둘이어도 한 건일까요? ^p11-s04

**두 서버가 함께 쓰는 DB에 둔 장치로 막아야 해요.**

![JVM 락은 서버 1 안에서만 통하고, 조건부 갱신과 유일 제약과 멱등 기록은 서버 1과 서버 2 모두에 통하는 범위 비교](assets/cs11_장치가_닿는_범위.svg)

- `volatile`은 보이게는 하지만 끼어드는 것은 못 막아요.
- 잠그는 순서를 통일하면 교착이 안 생겨요.
- 다툼은 조건부 갱신이, 같은 요청의 겹침은 멱등 기록이 막아요.

<a id="^p11-s04-1"></a>

### 4.1 약속이 있어야 먼저 쓴 것이 보여요 ^p11-s04-1

![스레드 1이 data를 쓰고 volatile인 ready를 쓴 뒤, 스레드 2가 ready에서 true를 읽으면 그 앞의 data도 보이는 순서](assets/cs11_앞에_쓴_것까지.svg)

"내가 쓴 것을 남이 언제 보는가"에 대한 **언어의 약속**이 Java 메모리 모델이에요. 핵심 낱말은 **happens-before**예요. 이 일이 저 일보다 **먼저 일어났고, 그 결과가 보인다**는 보장이에요. 시계로 먼저라는 뜻이 아니에요. 0.3초 먼저 썼는데도 안 보인 평범한 필드([원자성·가시성·순서](#^p11-s03-2))가 그 증거예요.

약속을 만드는 방법은 정해져 있어요.

| 앞의 일 | 뒤의 일 |
|---|---|
| 잠금을 푼다 | 같은 잠금을 그 뒤에 얻는다 |
| `volatile` 필드에 쓴다 | 그 필드를 그 뒤에 읽는다 |
| `thread.start()`를 부른다 | 그 스레드가 하는 모든 일 |
| 스레드가 하는 모든 일 | 다른 스레드가 `join()`에서 돌아온다 |
| 같은 스레드의 앞 문장 | 같은 스레드의 뒤 문장 |

그리고 **이어져요.** A가 B보다, B가 C보다 먼저면 A가 C보다 먼저예요. 그래서 `volatile` 하나로 그 앞에 쓴 것들까지 함께 보이게 할 수 있어요.

**코드: 자료를 채우고 준비됨을 켜기**

```java
data = load();        // 평범한 쓰기
ready = true;         // volatile 쓰기
// ---- 다른 스레드 ----
if (ready)            // volatile 읽기
    use(data);        // true를 봤다면 data도 보여요
```

`ready`가 평범한 필드라면 `true`를 보고도 옛 `data`를 볼 수 있어요.

**데이터 경쟁(data race)은** 두 스레드가 같은 변수를 만지고, 하나 이상이 쓰기인데, 둘 사이에 happens-before가 없는 거예요. 명세의 약속은 이래요. **데이터 경쟁이 없게 짜면, 모든 실행이 한 줄로 세운 것처럼 보인다.** 이 약속 덕분에 우리는 캐시와 재배치를 몰라도 돼요. 경쟁이 있으면 이상한 결과를 각오해야 해요.

![두 스레드가 저마다 자기 것에 1을 쓰고 남의 것을 읽었을 때 평범한 필드는 약 300만 판 중 9,054판에서 둘 다 0을 읽고 volatile은 한 번도 없었던 결과](assets/cs11_둘_다_0을_읽음.svg)

두 스레드가 저마다 자기 것에 1을 쓰고 남의 것을 읽었어요. 먼저 쓴 쪽이 있으니 적어도 하나는 1을 읽어야 할 것 같지만, 약 300만 판 중 9,054판에서 **둘 다 0을 읽었어요.**

> [!quote]- 코드와 실제 출력 전체: 둘 다 0을 읽은 판의 수
> ```java title="labs/11/Reorder.java"
> import java.util.concurrent.atomic.AtomicInteger;
>
> /** 두 스레드가 저마다 "내 것을 쓰고, 남의 것을 읽어요". 둘 다 0을 읽는 일은 한 줄로 세운 어떤 순서로도 불가능해요. */
> public class Reorder {
>     static class Plain    { int x, y, r1, r2; }
>     static class Volatile { volatile int x, y; int r1, r2; }
>
>     static final int N = 1_000, BATCHES = 3_000;                    // 천 판씩 3천 번
>     static final AtomicInteger turn = new AtomicInteger();
>
>     static void meet(int target) { turn.incrementAndGet(); while (turn.get() < target) Thread.onSpinWait(); }
>
>     static int plain() throws Exception {
>         turn.set(0); int[] both = {0};
>         var s = new Plain[N]; for (int i = 0; i < N; i++) s[i] = new Plain();
>         var other = new Thread(() -> { for (int b = 0; b < BATCHES; b++) { meet(4 * b + 2); for (var c : s) { c.y = 1; c.r2 = c.x; } meet(4 * b + 4); } });
>         other.start();
>         for (int b = 0; b < BATCHES; b++) {
>             if (b > 0) for (var c : s) { if (c.r1 == 0 && c.r2 == 0) both[0]++; c.x = c.y = c.r1 = c.r2 = 0; }
>             meet(4 * b + 2); for (var c : s) { c.x = 1; c.r1 = c.y; } meet(4 * b + 4);
>         }
>         other.join(); return both[0];
>     }
>
>     static int vol() throws Exception {
>         turn.set(0); int[] both = {0};
>         var s = new Volatile[N]; for (int i = 0; i < N; i++) s[i] = new Volatile();
>         var other = new Thread(() -> { for (int b = 0; b < BATCHES; b++) { meet(4 * b + 2); for (var c : s) { c.y = 1; c.r2 = c.x; } meet(4 * b + 4); } });
>         other.start();
>         for (int b = 0; b < BATCHES; b++) {
>             if (b > 0) for (var c : s) { if (c.r1 == 0 && c.r2 == 0) both[0]++; c.x = c.y = c.r1 = c.r2 = 0; }
>             meet(4 * b + 2); for (var c : s) { c.x = 1; c.r1 = c.y; } meet(4 * b + 4);
>         }
>         other.join(); return both[0];
>     }
>
>     public static void main(String[] args) throws Exception {
>         System.out.printf("%,d판 가운데 둘 다 0을 읽은 판:  평범한 필드 %,d,  volatile %,d%n", N * (BATCHES - 1), plain(), vol());
>     }
> }
> ```
>
> ```text title="labs/11/Reorder.out"
> 2,999,000판 가운데 둘 다 0을 읽은 판:  평범한 필드 9,054,  volatile 0
> ```

어떤 순서로 줄을 세워도 나올 수 없는 결과예요. CPU가 쓰기를 잠시 옆에 두고 읽기를 먼저 했거나 컴파일러가 순서를 바꾼 거예요. 세 번 돌렸을 때 7,965에서 60,921까지 크게 달라졌고, `volatile`은 언제나 0이었어요.

<a id="^p11-s04-2"></a>

### 4.2 volatile은 보이게만 하고, 끼어드는 것은 못 막아요 ^p11-s04-2

![스레드 넷이 200만 번씩 더해, 그냥 더하기와 volatile은 800만에 못 미치고 synchronized와 AtomicInteger와 LongAdder는 정확히 800만이 나온 결과](assets/cs11_더하기_다섯_가지.svg)

`volatile`은 **가시성과 순서**를 줘요. **원자성은 주지 않아요.**

> [!quote]- 코드와 실제 출력 전체: 다섯 가지 방법으로 더하기
> ```java title="labs/11/Counters.java"
> import java.util.concurrent.*;
> import java.util.concurrent.atomic.*;
>
> /** 스레드 넷이 저마다 2백만 번 더해요. 맞는 답은 8,000,000이에요. */
> public class Counters {
>     static int plain; static volatile int vol; static int locked; static final Object LOCK = new Object();
>     static final AtomicInteger atomic = new AtomicInteger(); static final LongAdder adder = new LongAdder();
>
>     static void run(String name, Runnable one, java.util.function.LongSupplier result) throws Exception {
>         for (int warm = 0; warm < 20_000; warm++) one.run();
>         long before = result.getAsLong(), t = System.nanoTime();
>         var ts = new Thread[4];
>         for (int i = 0; i < 4; i++) { ts[i] = new Thread(() -> { for (int k = 0; k < 2_000_000; k++) one.run(); }); ts[i].start(); }
>         for (var th : ts) th.join();
>         System.out.printf("%-14s 결과 %,10d   %4d ms%n", name, result.getAsLong() - before, (System.nanoTime() - t) / 1_000_000);
>     }
>
>     public static void main(String[] args) throws Exception {
>         run("그냥 ++", () -> plain++, () -> plain);
>         run("volatile ++", () -> vol++, () -> vol);
>         run("synchronized", () -> { synchronized (LOCK) { locked++; } }, () -> locked);
>         run("AtomicInteger", atomic::incrementAndGet, atomic::get);
>         run("LongAdder", adder::increment, adder::sum);
>     }
> }
> ```
>
> ```text title="labs/11/Counters.out"
> 그냥 ++          결과  5,627,559     39 ms
> volatile ++    결과  3,117,261    281 ms
> synchronized   결과  8,000,000   2635 ms
> AtomicInteger  결과  8,000,000    283 ms
> LongAdder      결과  8,000,000     31 ms
> ```

**`volatile ++`가 그냥 `++`보다 더 많이 잃었어요.** 읽기, 더하기, 쓰기가 여전히 셋이고, 셋 다 진짜 메모리를 거치느라 겹칠 틈이 길어졌어요.

**그냥 `++`의 짧은 시간에 속지 마세요.** 틀린 답을 빨리 낸 거예요.

**정확한 셋의 시간 차이는 실제 요청에서는 거의 안 보여요.** 네 스레드가 다른 일은 안 하고 한 칸만 두드리는 극단적인 시험이라 이만큼 벌어졌어요.

**`volatile`이 맞는 곳**: 한 스레드가 쓰고 나머지가 읽는 표시(`stop`), 다 만든 불변 객체를 갈아 끼우기. **안 맞는 곳**: 읽은 값을 바탕으로 쓰기.

<a id="^p11-s04-3"></a>

### 4.3 내가 본 값 그대로일 때만 바꾸고, 아니면 다시 해요 ^p11-s04-3

![두 스레드가 7을 읽고 스레드 1이 7을 8로 바꾸는 데 성공하자 스레드 2의 7에서 8로는 실패하고, 8을 다시 읽어 9로 바꾸는 데 성공하는 차례](assets/cs11_진_쪽이_다시_해요.svg)

**CAS(compare-and-set)는** "지금도 내가 본 값이면 바꿔라, 아니면 실패를 알려라"를 CPU 명령 하나로 하는 거예요. [07번의 조건부 갱신](07-databases.md#^p07-s04-3)과 **같은 생각**이에요.

잠들지 않고 다시 하니 짧은 일에 빨라요. 부딪히는 스레드가 많으면 다시 하느라 바빠져요. `LongAdder`는 칸을 여럿 두고 나눠 더한 뒤 읽을 때 합쳐서 이 문제를 줄여요. 대신 **읽는 순간의 값이 정확한 한 시점의 값은 아니에요.** 통계에는 좋고 한도 검사에는 안 맞아요.

**값이 되돌아오면 CAS는 안 바뀐 줄 알아요(ABA 문제).** 값이 A에서 B로 갔다가 다시 A가 되는 경우예요. 자전거가 `AVAILABLE`, `HELD`를 거쳐 다시 `AVAILABLE`이 된 것과 같아요. 그사이의 일이 중요하다면 되돌아가지 않는 **버전 번호**를 함께 비교해요. 우리 `version` 열이 하는 일이에요.

**원자 변수 둘은 원자적이지 않아요.** `state`와 `approvals`를 둘 다 `Atomic`으로 만들어도 둘 사이의 약속은 못 지켜요. 함께 바뀌는 것은 불변 객체 하나로 묶어 통째로 갈아 끼우거나, 잠금을 써요.

<a id="^p11-s04-4"></a>

### 4.4 잠그는 순서를 통일하면 교착이 안 생겨요 ^p11-s04-4

![대여-1은 B17을 쥐고 B18을 기다리고, 대여-2는 B18을 쥐고 B17을 기다려 둘 다 멈춘 그림](assets/cs11_서로_쥐고_기다림.svg)

셋 다 "멈춘 것처럼 보이는" 고장이지만 속이 달라요.

| 이름 | 무슨 일 | CPU | 푸는 방법 |
|---|---|---|---|
| 교착(deadlock) | 서로가 쥔 것을 영원히 기다림 | 놀아요 | 잠그는 순서를 통일, 기다리는 한도 |
| 기아(starvation) | 누군가 계속 순서를 못 얻음 | 남들은 잘 돌아요 | 공정한 잠금, 우선순위 재검토 |
| 라이브락(livelock) | 서로 양보하느라 계속 움직이는데 진전이 없음 | 바빠요 | 다시 하기 전에 **무작위로** 쉬기 |

![두 스레드가 B17과 B18을 서로 다른 순서로 잠그면 실패하고, 같은 순서로 잠그면 둘 다 성공한 결과](assets/cs11_잠그는_순서.svg)

> [!quote]- 코드와 실제 출력 전체: 교착을 만들고 없애기
> ```java title="labs/11/Dead.java"
> import java.util.concurrent.*;
> import java.util.concurrent.locks.*;
>
> /** 교착을 일부러 만들고, 순서를 맞춰서 없애요. */
> public class Dead {
>     static final ReentrantLock B17 = new ReentrantLock(), B18 = new ReentrantLock();
>
>     static boolean both(ReentrantLock first, ReentrantLock second, CyclicBarrier meet) {
>         first.lock();
>         try {
>             try { meet.await(300, TimeUnit.MILLISECONDS); } catch (Exception e) { }          // 둘 다 하나씩 쥔 순간을 만들어요
>             if (!second.tryLock(700, TimeUnit.MILLISECONDS)) return false;                   // lock()이었다면 영원히 기다려요
>             try { return true; } finally { second.unlock(); }
>         } catch (InterruptedException e) { return false; } finally { first.unlock(); }
>     }
>
>     public static void main(String[] args) throws Exception {
>         try (var pool = Executors.newFixedThreadPool(2)) {
>             var m1 = new CyclicBarrier(2);
>             var a = pool.submit(() -> both(B17, B18, m1)); var b = pool.submit(() -> both(B18, B17, m1));
>             System.out.println("서로 다른 순서로 잠그면  둘 다 성공? " + (a.get() && b.get()));
>             var m2 = new CyclicBarrier(2);
>             var c = pool.submit(() -> both(B17, B18, m2)); var d = pool.submit(() -> both(B17, B18, m2));
>             System.out.println("같은 순서로 잠그면      둘 다 성공? " + (c.get() && d.get()));
>         }
>         // synchronized로 진짜 교착을 만들고 JVM에게 물어요
>         Object p = new Object(), q = new Object(); var meet = new CountDownLatch(2);
>         for (var pair : new Object[][]{{p, q}, {q, p}}) {
>             var t = new Thread(() -> { synchronized (pair[0]) { meet.countDown(); try { meet.await(); } catch (InterruptedException e) { } synchronized (pair[1]) { } } }, "대여-" + (pair[0] == p ? 1 : 2));
>             t.setDaemon(true); t.start();
>         }
>         var bean = java.lang.management.ManagementFactory.getThreadMXBean();
>         long[] ids; while ((ids = bean.findDeadlockedThreads()) == null) Thread.onSpinWait();
>         for (var info : bean.getThreadInfo(ids)) System.out.println("JVM이 찾은 교착: " + info.getThreadName() + "이(가) 기다리는 것을 쥔 스레드는 " + info.getLockOwnerName());
>     }
> }
> ```
>
> ```text title="labs/11/Dead.out"
> 서로 다른 순서로 잠그면  둘 다 성공? false
> 같은 순서로 잠그면      둘 다 성공? true
> JVM이 찾은 교착: 대여-1이(가) 기다리는 것을 쥔 스레드는 대여-2
> JVM이 찾은 교착: 대여-2이(가) 기다리는 것을 쥔 스레드는 대여-1
> ```

**JVM은 교착을 스스로 찾아 알려 줘요.** 멈춘 서버에서 `jcmd <pid> Thread.print`를 하면 같은 정보와 함께 "Found one Java-level deadlock"이 나와요. 다시 켜기 전에 꼭 떠 두세요.

**하지만 JVM은 풀어 주지 않아요.** PostgreSQL은 하나를 골라 끝내 주지만, JVM의 `synchronized`는 영원히 멈춰 있어요.

<a id="^p11-s04-5"></a>

### 4.5 다툼과 겹침을 모두 막으려면 장치 둘을 합쳐요 (완료 과제) ^p11-s04-5

![보호 장치 여섯 가지를 두 사람의 경쟁과 같은 요청의 겹침에서, 한 JVM과 두 JVM으로 시험한 결과 표. 조건부 갱신과 멱등 기록을 합쳤을 때만 네 칸이 모두 맞음](assets/cs11_장치마다_네_칸.svg)

두 사람의 경쟁(T3)과 같은 요청의 겹침(T7)을 시험한 결과예요. 우연에 맡기지 않고 **"둘 다 읽은 뒤에야 쓰는" 나쁜 순서를 일부러 만들었어요.**

> [!quote]- 코드와 실제 출력 전체: 보호 장치 여섯 가지의 승인 수와 답
> ```java title="labs/11/Guard.java"
> import java.sql.*;
> import java.util.*;
> import java.util.concurrent.*;
>
> /** 보호 장치마다 T3와 T7을 지키는지 봐요. "둘 다 읽은 뒤에야 쓰는" 나쁜 순서를 DB에 둔 문(gate)으로 만들어요. */
> public class Guard {
>     static final String URL = System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/lab");
>     static final Object LOCK = new Object();
>     static String schema, mode;
>
>     static Connection open() throws SQLException {
>         var c = DriverManager.getConnection(URL, "postgres", System.getenv().getOrDefault("DB_PASSWORD", "lab"));
>         try (var s = c.createStatement()) { s.execute("set search_path = " + schema); }
>         return c;
>     }
>
>     static void setup() throws SQLException {
>         try (var c = DriverManager.getConnection(URL, "postgres", System.getenv().getOrDefault("DB_PASSWORD", "lab")); var s = c.createStatement()) {
>             s.execute("drop schema if exists " + schema + " cascade; create schema " + schema + "; set search_path = " + schema
>                     + "; create table bike (bike_id text primary key, status text not null); insert into bike values ('B17', 'AVAILABLE')"
>                     + "; create table approval (id int generated always as identity primary key, bike_id text not null, user_id text not null)"
>                     + "; create table idem (user_id text, key text, approval_id int, primary key (user_id, key)); create table gate (n int); insert into gate values (0)");
>             if (mode.contains("유일")) s.execute("create unique index one on approval (bike_id)");
>         }
>     }
>
>     /** 두 요청이 모두 여기 도착하면 함께 떠나요. 상대가 못 오면 0.4초 뒤에 혼자 가요. */
>     static void gate() throws Exception {
>         try (var c = open(); var s = c.createStatement()) {
>             s.execute("update gate set n = n + 1");
>             for (long end = System.nanoTime() + 400_000_000L; System.nanoTime() < end; Thread.sleep(5))
>                 try (var r = s.executeQuery("select n from gate")) { r.next(); if (r.getInt(1) >= 2) return; }
>         }
>     }
>
>     static String approve(String user, String key) throws Exception {
>         if (mode.contains("JVM")) synchronized (LOCK) { return transaction(user, key); }
>         return transaction(user, key);
>     }
>
>     static String transaction(String user, String key) throws Exception {
>         try (var c = open(); var s = c.createStatement()) {
>             c.setAutoCommit(false);
>             try {
>                 if (mode.contains("멱등") && s.executeUpdate("insert into idem values ('" + user + "', '" + key + "') on conflict do nothing") == 0)
>                     try (var r = s.executeQuery("select approval_id from idem where user_id = '" + user + "' and key = '" + key + "'")) {
>                         r.next(); String again = "201 R" + r.getInt(1); c.commit(); return again;      // 저장된 결과
>                     }
>                 if (mode.contains("조건부")) {
>                     gate();
>                     if (s.executeUpdate("update bike set status = 'HELD' where bike_id = 'B17' and status = 'AVAILABLE'") == 0) { c.rollback(); return "409"; }
>                 } else {
>                     try (var r = s.executeQuery("select status from bike where bike_id = 'B17'")) { r.next(); if (!r.getString(1).equals("AVAILABLE")) { c.rollback(); return "409"; } }
>                     gate();                                                                            // 읽기와 쓰기 사이의 틈
>                     s.executeUpdate("update bike set status = 'HELD' where bike_id = 'B17'");
>                 }
>                 int id;
>                 try (var r = s.executeQuery("insert into approval (bike_id, user_id) values ('B17', '" + user + "') returning id")) { r.next(); id = r.getInt(1); }
>                 if (mode.contains("멱등")) s.executeUpdate("update idem set approval_id = " + id + " where user_id = '" + user + "' and key = '" + key + "'");
>                 c.commit();
>                 return "201 R" + id;
>             } catch (SQLException e) {
>                 c.rollback();
>                 if ("23505".equals(e.getSQLState())) return "409";                                     // 유일 제약 위반
>                 throw e;
>             }
>         }
>     }
>
>     static int approvals() throws SQLException {
>         try (var c = open(); var s = c.createStatement(); var r = s.executeQuery("select count(*) from approval")) { r.next(); return r.getInt(1); }
>     }
>
>     /** 인자 세 개면 전체 시험, 다섯 개면 "다른 JVM" 역할로 요청 하나만 보내요. */
>     public static void main(String[] args) throws Exception {
>         if (args.length == 4) { schema = args[0]; mode = args[1]; System.out.println(approve(args[2], args[3])); return; }
>         String[] modes = {"아무것도 없음", "JVM 락", "유일 제약", "조건부 갱신", "멱등 기록만", "조건부 갱신 + 멱등 기록"};
>         System.out.println("                          T3: 두 사람이 다툼                        T7: 같은 요청이 겹침");
>         System.out.println("보호 장치                 한 JVM              두 JVM               한 JVM              두 JVM");
>         int n = 0;
>         for (String m : modes) {
>             mode = m;
>             var line = new StringBuilder(m + " ".repeat(26 - m.chars().map(ch -> ch > 127 ? 2 : 1).sum()));
>             for (String[][] who : new String[][][]{{{"U1", "k1"}, {"U2", "k2"}}, {{"U1", "k1"}, {"U1", "k1"}}})
>                 for (boolean twoJvms : new boolean[]{false, true}) {
>                     schema = "guard" + n++;
>                     setup();
>                     var answers = new ArrayList<String>();
>                     if (twoJvms) {
>                         var ps = new ArrayList<Process>();
>                         for (var w : who) ps.add(new ProcessBuilder("java", "-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "Guard", schema, mode, w[0], w[1]).redirectError(ProcessBuilder.Redirect.INHERIT).start());
>                         for (var p : ps) answers.add(new String(p.getInputStream().readAllBytes(), "UTF-8").strip());
>                     } else try (var pool = Executors.newFixedThreadPool(2)) {
>                         var fs = new ArrayList<Future<String>>();
>                         for (var w : who) fs.add(pool.submit(() -> approve(w[0], w[1])));
>                         for (var f : fs) answers.add(f.get());
>                     }
>                     Collections.sort(answers);
>                     String cell = approvals() + "건 " + answers;
>                     line.append(cell).append(" ".repeat(Math.max(1, 20 - cell.length())));
>                 }
>             System.out.println(line);
>         }
>         try (var c = DriverManager.getConnection(URL, "postgres", System.getenv().getOrDefault("DB_PASSWORD", "lab")); var s = c.createStatement()) { for (int i = 0; i < n; i++) s.execute("drop schema guard" + i + " cascade"); }
>     }
> }
> ```
>
> ```text title="labs/11/Guard.out"
>                           T3: 두 사람이 다툼                        T7: 같은 요청이 겹침
> 보호 장치                 한 JVM              두 JVM               한 JVM              두 JVM
> 아무것도 없음             2건 [201 R1, 201 R2] 2건 [201 R1, 201 R2] 2건 [201 R1, 201 R2] 2건 [201 R1, 201 R2]
> JVM 락                    1건 [201 R1, 409]    2건 [201 R1, 201 R2] 1건 [201 R1, 409]    2건 [201 R1, 201 R2]
> 유일 제약                 1건 [201 R1, 409]    1건 [201 R1, 409]    1건 [201 R1, 409]    1건 [201 R1, 409]
> 조건부 갱신               1건 [201 R1, 409]    1건 [201 R1, 409]    1건 [201 R1, 409]    1건 [201 R1, 409]
> 멱등 기록만               2건 [201 R1, 201 R2] 2건 [201 R1, 201 R2] 1건 [201 R1, 201 R1] 1건 [201 R1, 201 R1]
> 조건부 갱신 + 멱등 기록   1건 [201 R1, 409]    1건 [201 R1, 409]    1건 [201 R1, 201 R1] 1건 [201 R1, 201 R1]
> ```

**조건부 갱신만으로는 겹친 요청에 거짓말을 해요.** 승인은 1건이지만, 자기가 확보한 자전거인데 "이미 나갔어요"(409)라고 들어요.

**멱등 기록만으로는 다툼을 못 막아요.** 키가 다른 두 사람은 서로 다른 요청이니까요.

| 보호 장치 | 줄을 세우는 대상 | 통하는 범위 | 남는 문제 |
|---|---|---|---|
| JVM 락 | 같은 JVM의 스레드 | 프로세스 하나 | 인스턴스를 늘리는 순간 조용히 깨져요 |
| 조건부 갱신 | 같은 행을 고치는 트랜잭션 | DB 하나 | 같은 요청인지 몰라요 |
| 유일 제약 | 같은 값을 넣는 트랜잭션 | DB 하나 | 오류로만 알려 줘요 |
| 멱등 기록 | 같은 키를 쓴 요청 | DB 하나 | 다른 키끼리의 다툼 |

**JVM 락은 그 JVM만의 자원을 지킬 때 꼭 필요해요.** 메모리에 있는 캐시나 연결 풀이 그래요.

<a id="^p11-s05"></a>

## 05 내부 동작 원리: 가끔만 나오는 버그를 언제나 나오게 할 수 있을까요? ^p11-s05

**시간을 기다리지 말고, 둘 다 읽은 순간에 함께 출발시키면 돼요.**

![그냥 동시에 돌리면 1,000번 가운데 29번만 승인이 2건이었고, 둘 다 읽은 뒤 쓰게 순서를 정하면 한 번에 2건이 드러난 비교](assets/cs11_29번과_언제나.svg)

- 갱신은 둘째가 첫째의 값을 덮어쓸 때 사라져요.
- 반복 성공은 증명이 아니에요. 나쁜 순서가 불가능한 이유를 말해야 해요.
- 두 사람의 경쟁과 겹친 요청은 옳은 답이 달라요.

<a id="^p11-s05-1"></a>

### 5.1 갱신은 둘째가 덮어쓸 때 사라져요 ^p11-s05-1

![두 스레드가 7을 읽고 저마다 8을 계산해 차례로 8을 써서, 두 번 더했는데 1만 늘어난 차례](assets/cs11_덮어쓴_갱신.svg)

`count++`를 스레드 넷이 800만 번 했을 때([volatile](#^p11-s04-2)) 237만 번이 이렇게 사라졌어요. 마지막에 쓰기 전에 "아까 7이었는데 지금은 8이네"를 확인했다면 막을 수 있었어요. 그 확인이 CAS이고 조건부 갱신이에요.

**섞는 방법 20가지 중 안전한 것은 2가지뿐이에요**([01번의 조합](01-foundations.md#^p01-s06-2) `6! / (3! × 3!)`). 한쪽이 완전히 끝난 뒤 다른 쪽이 시작하는 경우만 맞아요. 그런데도 대개 맞게 나오는 것은, 여섯 걸음이 워낙 짧아 섞일 기회가 적기 때문이에요. **드문 것이지 안전한 것이 아니에요.**

<a id="^p11-s05-2"></a>

### 5.2 시간이 아니라 신호로 나쁜 순서를 만들어요 (완료 과제) ^p11-s05-2

![U1과 U2가 AVAILABLE을 읽고 틈의 약속 장소에 모인 뒤 함께 출발해, 둘 다 HELD로 쓰고 승인이 2건이 되는 그림](assets/cs11_둘_다_읽고_출발.svg)

`Thread.sleep(10)`으로 순서를 맞추면 느리고, 컴퓨터가 바쁘면 틀려요. 대신 위험한 틈에 **신호를 끼울 자리**를 하나 만들어요.

**코드: 읽기와 쓰기 사이에 신호를 끼울 자리를 둔 대여**

```java title="labs/11/Interleave.java#code"
/** "읽고, 판단하고, 쓰기" 사이에 신호를 끼울 자리를 둔 대여 코드예요. */
static class Rental {
    String state = "AVAILABLE";
    final List<String> approvals = Collections.synchronizedList(new ArrayList<>());
    final Runnable betweenReadAndWrite;                       // 평소에는 아무 일도 안 해요
    Rental(Runnable r) { betweenReadAndWrite = r; }

    String rent(String user) {
        if (!state.equals("AVAILABLE")) return "409";         // 읽고 판단
        betweenReadAndWrite.run();                            // ← 위험한 틈
        state = "HELD";                                       // 쓰기
        approvals.add(user);
        return "201";
    }
    synchronized String rentLocked(String user) { return rent(user); }
}
```

시험에서는 그 자리에 `CyclicBarrier(2)`를 넣어요. 둘 다 도착해야 함께 떠나니, 두 사람 모두 `AVAILABLE`을 읽은 상태가 반드시 만들어져요.

**실제 결과: 그냥 동시에 돌린 것과 순서를 정한 것**

```text title="labs/11/Interleave.out"
[1] 그냥 동시에 1,000번 돌리면    승인이 2건인 때 29번
[2] 순서를 정하면, 잠금 없음  응답 [201, 201], 승인 2건
[3] 순서를 정하면, synchronized 응답 [201, 409], 승인 1건
```

**열 번만 돌리는 테스트였다면 네 번 중 세 번은 통과했을 거예요**(`0.971¹⁰ ≈ 0.75`).

**잠그면 둘째는 틈에 들어올 수가 없어요.** 첫째가 0.3초를 혼자 기다리다 떠나고, 둘째는 그다음에 `HELD`를 읽어 409를 받아요.

**반복 시험의 성공은 모든 순서가 맞다는 증명이 아니에요.** 971번 성공한 코드도 틀린 코드였어요. 나쁜 순서를 만들어 확인한 것도 **그 순서 하나**에 대한 증거예요.

**"모든 순서에서 맞다"는 나쁜 순서가 왜 불가능한지로 말해요.** "상태를 읽고 쓰는 코드는 모두 같은 잠금 안에 있다. 그러므로 읽기와 쓰기 사이에 다른 스레드의 읽기가 들어올 수 없다." 두 JVM에서 결론이 깨지는 것은 "모두 같은 잠금 안에"라는 전제가 거짓이 되기 때문이에요.

<a id="^p11-s05-3"></a>

### 5.3 두 사람의 경쟁과 겹친 요청은 옳은 답이 달라요 ^p11-s05-3

![두 사람의 경쟁은 서로 다른 두 부탁이라 201 하나와 409 하나가 옳고, 같은 요청의 겹침은 같은 부탁이라 둘 다 201 R1이 옳은 비교](assets/cs11_다른_두_부탁과_같은_부탁.svg)

| | 두 사람의 경쟁(T3) | 같은 요청의 겹침(T7) |
|---|---|---|
| 왜 생기나 | 두 사람이 같은 자전거를 원함 | 네트워크와 앱의 재시도 |
| 구분하는 단서 | 자원(자전거) | 멱등 키 |
| 막는 장치 | 조건부 갱신, 유일 제약 | 멱등 기록 |

**겹친 요청을 다툼으로 보면** 자기 자전거를 확보한 사용자에게 "이미 나갔어요"라고 거짓말을 해요.

**다툼을 재전송으로 보면** 남의 정보가 새요. 멱등 키를 자전거 번호로 만들면 U2가 **U1의 승인 번호**를 받아요. 그래서 키의 범위에 사용자를 넣었어요.

<a id="^p11-s06"></a>

## 06 심화 개념: 가상 스레드로 바꾸니 0.07초에 끝났어요. 빨라진 걸까요? ^p11-s06

**아니에요. 1,000개 중 980개를 DB가 거절해서 일찍 끝난 거예요.**

![세마포어를 둔 가상 스레드는 2,532ms에 1,000개를 모두 처리하고, 제한 없는 가상 스레드는 66ms에 끝났지만 980개를 DB가 거절한 비교](assets/cs11_빨리_끝난_이유.svg)

- 줄에 끝이 없으면 스레드의 최대 수는 뜻이 없어요.
- 가상 스레드를 쓰면 DB로 가는 수를 직접 제한해요.
- 나눌 수 없는 부분이 빨라지는 한계를 정해요.

서버를 운영한다면 스레드 풀, [가상 스레드](#^p11-s06-2), [역압](#^p11-s06-3)을 이어서 읽으세요. [암달의 법칙](#^p11-s06-4)은 계산을 나눠 빠르게 하고 싶을 때 봐요.

<a id="^p11-s06-1"></a>

### 6.1 줄이 가득 차야 스레드가 늘어나요 ^p11-s06-1

![일이 들어오면 기본 수까지 스레드를 만들고, 다음은 줄에 세우고, 줄이 차면 최대 수까지 늘리고, 그것도 차면 거절하는 차례](assets/cs11_줄이_차야_늘어요.svg)

플랫폼 스레드는 만드는 데 비용이 들고 저마다 스택 메모리를 써요. **스레드 풀(thread pool)은** 정해진 수를 만들어 두고 돌려 써요. 일이 더 많으면 **줄(큐)에** 세워요.

**`ThreadPoolExecutor`는 기본 수가 다 차도 스레드를 바로 늘리지 않아요.** 먼저 줄에 세우고, 줄이 가득 차야 최대 수까지 늘려요. 그래서 줄에 끝이 없으면(`LinkedBlockingQueue`를 그냥 쓰면) **최대 수는 아무 뜻이 없어요.** 밀리는 일은 메모리가 찰 때까지 쌓여요. `Executors.newFixedThreadPool`이 이런 풀이에요.

**크기는 무엇을 기다리느냐로 정해요.** 계산만 하면 CPU 개수 근처가 좋아요. 기다림이 많으면 더 많아야 하는데, 진짜 한도는 대개 **뒤에 있는 것**(DB 연결 수)이에요.

<a id="^p11-s06-2"></a>

### 6.2 가상 스레드는 더 빨리가 아니라 더 많이 겹쳐요 ^p11-s06-2

![요청 1,000개를 다섯 방법으로 처리한 결과. 플랫폼 스레드 20개와 세마포어를 둔 가상 스레드는 약 2.5초에 모두 처리하고, 나머지는 빨리 끝난 대신 DB나 풀이 거절한 수가 많은 표](assets/cs11_다섯_가지_풀.svg)

**가상 스레드(virtual thread)는** JVM이 관리하는 아주 가벼운 스레드예요. DB를 기다리는 동안 진짜 스레드를 내려놓고, 답이 오면 다시 올라타요. 그래서 수만 개를 만들어도 괜찮아요. 평범한 "기다리는 코드"를 그대로 쓰면서 많은 요청을 겹칠 수 있어요.

- **빠른 스레드가 아니에요.** 같은 코드가 더 빨리 돌지 않아요. 계산이 많은 일에는 도움이 안 돼요.
- **풀에 담지 마세요.** 풀은 귀한 것을 나눠 쓰는 장치인데 가상 스레드는 귀하지 않아요. 일마다 하나씩 만들고 버려요.

그림은 DB를 50ms 기다리는 요청 1,000개를 처리한 결과예요. DB는 동시에 20개까지만 받아요.

> [!quote]- 코드와 실제 출력 전체: 다섯 가지 풀로 요청 1,000개 처리하기
> ```java title="labs/11/Pools.java"
> import java.util.concurrent.*;
> import java.util.concurrent.atomic.*;
>
> /** DB를 50ms 기다리는 요청을 여러 방법으로 처리해요. DB는 동시에 20개만 받을 수 있다고 해요. */
> public class Pools {
>     static final int DB_LIMIT = 20;
>     static final AtomicInteger inDb = new AtomicInteger(), peak = new AtomicInteger(), rejectedByDb = new AtomicInteger();
>
>     static void db() {                                                 // 한도를 넘으면 DB가 거절해요
>         int now = inDb.incrementAndGet();
>         peak.accumulateAndGet(now, Math::max);
>         try { if (now > DB_LIMIT) { rejectedByDb.incrementAndGet(); return; } Thread.sleep(50); }
>         catch (InterruptedException e) { Thread.currentThread().interrupt(); }
>         finally { inDb.decrementAndGet(); }
>     }
>
>     static void run(String name, ExecutorService pool, int requests, Runnable job) throws Exception {
>         peak.set(0); rejectedByDb.set(0);
>         var full = new AtomicInteger(); long t = System.nanoTime();
>         try (pool) { for (int i = 0; i < requests; i++) try { pool.submit(job); } catch (RejectedExecutionException e) { full.incrementAndGet(); } }
>         System.out.printf("%-26s %5d ms   DB에 동시에 %4d개   DB가 거절 %4d   줄이 차서 거절 %4d%n", name, (System.nanoTime() - t) / 1_000_000, peak.get(), rejectedByDb.get(), full.get());
>     }
>
>     public static void main(String[] args) throws Exception {
>         int n = 1_000;
>         run("플랫폼 스레드 20개", Executors.newFixedThreadPool(20), n, Pools::db);
>         run("플랫폼 스레드 200개", Executors.newFixedThreadPool(200), n, Pools::db);
>         run("가상 스레드, 제한 없음", Executors.newVirtualThreadPerTaskExecutor(), n, Pools::db);
>         var permits = new Semaphore(DB_LIMIT);
>         run("가상 스레드 + 세마포어 20", Executors.newVirtualThreadPerTaskExecutor(), n, () -> {
>             try { permits.acquire(); } catch (InterruptedException e) { return; }
>             try { db(); } finally { permits.release(); }
>         });
>         run("스레드 20 + 줄 100 + 거절", new ThreadPoolExecutor(20, 20, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(100)), n, Pools::db);
>     }
> }
> ```
>
> ```text title="labs/11/Pools.out"
> 플랫폼 스레드 20개                 2523 ms   DB에 동시에   20개   DB가 거절    0   줄이 차서 거절    0
> 플랫폼 스레드 200개                  60 ms   DB에 동시에   21개   DB가 거절  980   줄이 차서 거절    0
> 가상 스레드, 제한 없음                 66 ms   DB에 동시에   23개   DB가 거절  980   줄이 차서 거절    0
> 가상 스레드 + 세마포어 20            2532 ms   DB에 동시에   20개   DB가 거절    0   줄이 차서 거절    0
> 스레드 20 + 줄 100 + 거절          305 ms   DB에 동시에   20개   DB가 거절    0   줄이 차서 거절  880
> ```

**전에는 스레드 풀의 크기 20이 우연히 DB를 지켜 주고 있었던 거예요.** 가상 스레드로 바꾸면 그 보호가 사라지니, 세마포어로 한도를 직접 적어야 해요.

**제대로 처리하는 데 걸리는 시간은 DB가 정해요.** `1,000 ÷ 20 × 50ms = 2.5초`예요.

**버전에 따라 달라요.** JDK 21에서는 `synchronized` 안에서 기다리면 진짜 스레드를 못 내려놓는(pinning) 문제가 있었고, 뒤에 [JEP 491](https://openjdk.org/jeps/491)로 해결됐어요. JDK 25에서는 네이티브 코드 같은 일부 경우만 남았어요. 옛 글의 "가상 스레드에서는 `synchronized`를 쓰지 마라"는 버전을 확인하고 읽으세요.

<a id="^p11-s06-3"></a>

### 6.3 밀릴 때 어떻게 할지 미리 골라요 ^p11-s06-3

![일이 들어오는 속도가 나가는 속도보다 빠를 때 기다리게 하기, 거절하기, 버리기를 고를 수 있고 아무것도 안 고르면 메모리가 찰 때까지 쌓이는 그림](assets/cs11_밀리면_셋_중_하나.svg)

**비동기(asynchronous)로** 맡기면 부른 쪽은 결과를 기다리지 않고 다음 일을 해요. 승인 응답을 먼저 주고 통계는 나중에 보내는 식이에요. 먼저 정할 것이 있어요.

- **실패를 누가 알까요?** `pool.submit(...)`의 결과를 아무도 안 보면 예외가 **조용히** 사라져요.
- **앱이 꺼지면요?** 메모리의 줄에 있던 일은 사라져요. 잃으면 안 되는 일은 DB에 적어 둬요([13번 4.6 아웃박스와 소비자 중복 제거](13-distributed-systems.md#^p13-s04-6)).
- **밀리면요?** 들어오는 것이 나가는 것보다 빠르면 줄이 끝없이 길어져요.

**역압(backpressure)은** 뒤가 밀리면 **앞에 알려서 천천히 보내게** 하는 거예요.

**거절이 매정해 보여도 나을 때가 많아요.** 줄을 100으로 둔 풀은 120개(처리 중 20 + 줄 100)만 받고 880개를 바로 거절했어요([가상 스레드](#^p11-s06-2)). 받아 놓고 10초 뒤에 실패하면, 이미 떠난 손님의 일을 하느라 지금 온 손님을 놓쳐요. 대여 승인이라면 `503`과 `Retry-After`로 답해요. 통계라면 버려도 되는지, 나중에 다시 계산할 수 있는지 보고 정해요.

<a id="^p11-s06-4"></a>

### 6.4 나눌 수 없는 부분이 한계를 정해요 ^p11-s06-4

![20퍼센트를 나눌 수 없는 일은 일꾼이 2명이면 1.67배, 4명이면 2.5배, 8명이면 3.33배, 1000명이어도 4.98배이고, 잰 값은 2명 1.65배, 4명 2.39배인 막대그래프](assets/cs11_다섯_배의_벽.svg)

일의 일부는 나눌 수 없어요. **암달의 법칙(Amdahl's law)은** 그 부분이 전체의 한계를 정한다고 말해요.

```text
빨라지는 배수 = 1 ÷ (나눌 수 없는 비율 + 나눌 수 있는 비율 ÷ 일꾼 수)
```

> [!quote]- 코드와 실제 출력 전체: 20%를 나눌 수 없는 일
> ```java title="labs/11/Amdahl.java"
> import java.util.concurrent.*;
>
> /** 일의 20%는 나눌 수 없고 80%는 나눌 수 있어요. 스레드를 늘리면 얼마나 빨라질까요? */
> public class Amdahl {
>     static volatile long sink;
>     static long burn(long units) { long h = 17; for (long i = 0; i < units; i++) h = h * 31 + (i ^ (h >>> 7)); return h; }
>
>     static double once(int threads) throws Exception {
>         long all = 400_000_000L, serial = all / 5, part = (all - serial) / threads;
>         long t = System.nanoTime();
>         sink += burn(serial);
>         var ts = new Thread[threads];
>         for (int i = 0; i < threads; i++) { ts[i] = new Thread(() -> sink += burn(part)); ts[i].start(); }
>         for (var th : ts) th.join();
>         return (System.nanoTime() - t) / 1e6;
>     }
>
>     public static void main(String[] args) throws Exception {
>         once(1);
>         double[] best = new double[5];
>         for (int n : new int[]{1, 2, 4}) { best[n] = 1e9; for (int k = 0; k < 5; k++) best[n] = Math.min(best[n], once(n)); }
>         System.out.println("CPU " + Runtime.getRuntime().availableProcessors() + "개");
>         for (int n : new int[]{1, 2, 4, 8, 1000}) {
>             double law = 1 / (0.2 + 0.8 / n);
>             System.out.printf("스레드 %4d개   법칙 %.2f배   %s%n", n, law, n <= 4 ? String.format("측정 %.2f배 (%.0f ms)", best[1] / best[n], best[n]) : "측정 안 함");
>         }
>     }
> }
> ```
>
> ```text title="labs/11/Amdahl.out"
> CPU 4개
> 스레드    1개   법칙 1.00배   측정 1.00배 (422 ms)
> 스레드    2개   법칙 1.67배   측정 1.65배 (256 ms)
> 스레드    4개   법칙 2.50배   측정 2.39배 (176 ms)
> 스레드    8개   법칙 3.33배   측정 안 함
> 스레드 1000개   법칙 4.98배   측정 안 함
> ```

그림은 20%를 나눌 수 없는 일이에요. `1 ÷ 0.2 = 5`가 벽이에요. 그래서 일꾼을 늘리기 전에 나눌 수 없는 20%를 줄이는 편이 나아요.

서버에서는 잠금 하나, DB의 한 행, 합계 하나가 그 20%예요. [15번의 질문](15-infrastructure.md#^p15-s01) "Pod를 늘리면 처리량도 같은 비율로 늘까요?"의 답이 여기서 시작돼요. 실제로는 서로 맞추는 비용까지 더해져서, 어느 지점부터는 늘릴수록 **느려지기도** 해요.

<a id="^p11-s07"></a>

## 07 대안과 트레이드오프 ^p11-s07

| 방법 | 생각 | 좋은 점 | 대가 | 대여에서 |
|---|---|---|---|---|
| 공유하지 않기 | 불변 객체, 스레드마다 따로 | 가장 안전하고 단순 | 복사 비용 | 정책, 요청 내용 |
| 한 명에게 맡기기 | 한 스레드나 한 파티션이 순서대로 | 잠금이 필요 없음 | 그 한 명이 한계 | 자전거별 이벤트 처리 |
| 잠그기 | 한 번에 하나 | 여러 값을 함께 고치기 쉬움 | 기다림, 교착 | JVM 안의 캐시 |
| 확인하고 다시 하기 | CAS, 조건부 갱신, 버전 | 안 부딪히면 빠름 | 부딪히면 반복 | **승인** |

**공유하지 않을 방법부터 찾으세요.** 잠그기나 다시 하기로 갈수록 조심할 것이 늘어요.

**잠금은 큰 것으로 시작하세요.** 전체를 하나로 잠그면 단순하고 느려요. 자전거마다 잠그면 겹치지 않는 요청이 함께 가지만, 두 대를 잠글 때 교착을 걱정해야 해요. 맞는 코드를 빠르게 만드는 것이, 빠른 코드를 맞게 만드는 것보다 쉬워요.

<a id="^p11-s08"></a>

## 08 코드와 실습 ^p11-s08

**준비.** JDK 25가 필요하고, 보호 장치의 범위를 재는 실습은 PostgreSQL 컨테이너([07번 데이터베이스](07-databases.md#^p07-s08)의 `cs-pg`)와 JDBC 드라이버가 필요해요. `labs/11` 폴더에서 실행해요.

### 실습 1. 나쁜 순서를 직접 만들어요 (완료 과제)

```bash
java Interleave.java
```

결과는 [신호로 순서 정하기](#^p11-s05-2)에 있어요. **바꿔 보기.** `rentLocked`에서 `synchronized`를 `new Object()`를 잠그는 것으로 바꿔 보세요. 부를 때마다 다른 잠금이라 아무것도 막지 못하고 다시 2건이 돼요. "잠금을 썼다"와 "**같은** 잠금을 썼다"의 차이예요.

### 실습 2. 안 보이는 값, 뒤바뀐 순서, 사라진 덧셈을 봐요

```bash
java Visible.java; java -Xint Visible.java
java Reorder.java; java Counters.java; java Dead.java
```

**이 실습의 한계.** `Reorder`의 횟수는 CPU와 실행마다 크게 달라요. 0이 나와도 안전하다는 뜻이 아니에요. x86보다 순서 약속이 느슨한 Arm(Apple Silicon 등)에서는 다른 종류의 뒤바뀜도 볼 수 있어요. 여기서는 x86_64에서만 확인했어요.

### 실습 3. 보호 장치가 어디까지 통하는지 재요 (완료 과제)

```bash
curl -sSLO https://repo1.maven.org/maven2/org/postgresql/postgresql/42.7.15/postgresql-42.7.15.jar
javac -d out Guard.java
java -cp out:postgresql-42.7.15.jar Guard          # Windows는 : 대신 ;
```

DB 주소가 다르면 `DB_URL`, `DB_PASSWORD` 환경 변수로 바꿔요. 실습용 스키마 `guard0`, `guard1`, …을 만들고 끝나면 지워요. "두 JVM" 칸은 정말로 `java` 프로세스를 두 개 띄운 결과예요.

**예측해 보세요.** 실행하기 전에 보호 장치 여섯 가지의 네 칸을 종이에 적어 보세요. 틀린 칸이 여러분이 가장 많이 배울 곳이에요.

### 실습 4. 풀, 역압, 암달의 법칙을 재요

`java Pools.java`와 `java Amdahl.java`의 결과는 [가상 스레드](#^p11-s06-2)와 [암달의 법칙](#^p11-s06-4)에 있어요.

**바꿔 보기.** `Pools`의 줄 길이를 100에서 980으로 바꾸면 거절이 사라지지만, 마지막 요청은 얼마나 기다릴까요? `980 ÷ 20 × 50ms`, 약 2.4초예요. 사용자의 앱이 2초에 포기한다면 뒤의 200개는 **아무도 안 받을 답**을 만드는 거예요.

<a id="^p11-s09"></a>

## 09 실무 적용 ^p11-s09

- **공유되고 바뀌는 것의 목록을 만들어요.** Spring의 서비스 객체는 하나를 모든 요청이 함께 써요. 필드에 요청의 정보를 담으면 **남의 정보가 섞여요.** 가장 흔하고 가장 위험한 동시성 버그예요.
- **공유 자원마다 "누가 지키나, 범위는 어디까지인가"를 적어요.** 인스턴스를 둘로 늘리기 전에 그 표에서 "JVM"이라고 적힌 줄을 모두 다시 봐요.
- **모든 기다림에 한도를 둬요.** `tryLock(시간)`, 연결 빌리기, `future.get(시간)`. 한도가 없으면 하나가 멈췄을 때 모두 멈춰요.
- **풀을 나눠요(격벽).** 느린 통계가 스레드를 다 차지해도 승인은 살아 있어야 해요.
- **스레드에 이름을 붙여요.** `pool-3-thread-7`보다 `승인-7`이 새벽 3시에 훨씬 고마워요.

**잠금을 기다리는 시간이 일하는 시간보다 길어지면 구조를 바꿀 때예요.** 잠금을 더 똑똑하게 만들기보다 왜 모두가 같은 것을 만져야 하는지를 다시 물어요.

<a id="^p11-s10"></a>

## 10 장애와 해결: 서버를 두 대로 늘린 날부터 같은 자전거가 두 번 나가요 ^p11-s10

**증상.** 승인 서버를 한 대에서 두 대로 늘렸어요. 그날부터 하루 한두 건, 같은 자전거에 진행 중인 승인이 둘 생겨요. 코드는 석 달째 그대로예요. 테스트도 모두 통과해요.

| 원인 후보 | 그렇다면 보여야 할 것 | 구분하는 관측값 |
|---|---|---|
| **같은 사용자의 재전송** | 두 승인의 사용자와 키가 같아요 | 승인 기록 |
| **JVM 락에 기댄 코드** | 사용자가 다르고, 두 승인이 **다른 인스턴스**에서 몇 ms 차이로 처리됐어요 | 인스턴스 이름이 든 로그 |
| **반납 처리의 버그** | 앞의 승인이 이미 반납됐어야 해요 | 반납 시각 |

**확인.** 로그를 보니 사용자는 U1과 U2, 인스턴스는 `rental-0`과 `rental-1`, 차이는 8ms예요. 코드를 여니 이런 줄이 있어요.

```java
private final Map<String, Object> locks = new ConcurrentHashMap<>();
synchronized (locks.computeIfAbsent(bikeId, k -> new Object())) { … }
```

![rental-0의 맵과 rental-1의 맵에 저마다 B17의 잠금이 있어, 8ms 차이로 들어온 U1과 U2가 둘 다 승인된 그림](assets/cs11_서버마다_하나인_맵.svg)

**자전거마다 잠그지만 그 맵이 인스턴스마다 하나씩 있어요.** [보호 장치 실험](#^p11-s04-5)에서 JVM 락이 두 JVM에서 깨진 그대로예요.

**긴급 완화.** 인스턴스를 다시 한 대로 줄여요. 처리량은 줄지만 정확해져요. 배포하는 동안 잠깐 두 대가 되는 것도 막아야 해요. 이미 생긴 중복은 목록을 뽑아 담당자가 이용자에게 확인해요. 자동으로 하나를 지우면 실제로 타고 있는 사람의 대여가 사라질 수 있어요.

**근본 해결.** 조건부 갱신으로 바꾸고, 진행 중인 승인의 유일 인덱스를 더해요. 인덱스를 만들기 전에 **이미 있는 중복을 먼저 정리**해야 만들어져요. JVM 락은 지워요. 남겨 두면 다음 사람이 그것을 믿어요.

**재검증.** 보호 장치 실습처럼 **프로세스 두 개로** 나쁜 순서를 만들어 돌려요. 고치기 전 코드에서 이 시험이 실패하는 것부터 확인해요. 스레드 두 개로만 하면 고치기 전에도 통과해요.

<a id="^p11-s11"></a>

## 11 다른 CS 분야와의 연결 ^p11-s11

- **[02번 컴퓨터 구조](02-architecture.md#^p02-s06-3)**: 뒤바뀐 순서는 CPU의 쓰기 버퍼와 컴파일러가 만들어요.
- **[03번 운영체제](03-operating-systems.md#^p03-s04-6)**: 잠들고 깨우는 일은 커널이 하고, 교착의 네 조건은 여기서도 같아요.
- **[07번 데이터베이스](07-databases.md#^p07-s05-2)**: 조건부 갱신은 여러 컴퓨터가 함께 쓰는 CAS예요.
- **[10번 소프트웨어 공학](10-software-engineering.md#^p10-s06-2)**: 통과한 반복 시험은 증명이 아니라 예시예요.
- **[13번 분산 시스템](13-distributed-systems.md#^p13-s06-1)**: 락을 여러 컴퓨터로 넓히면 "쥔 쪽이 죽으면?"이라는 새 질문이 생겨요.

"B17이 확보됐다"를 두 층에서 보면, 업무의 눈으로는 **한 명이 이겼다**이고, 동시성의 눈으로는 **두 흐름 중 하나의 쓰기만 조건을 만족했다**예요.

<a id="^p11-s12"></a>

## 12 흔한 오해 ^p11-s12

**"`volatile`을 붙이면 스레드에 안전해요."**

- 그럴듯한 이유: "늘 최신 값을 읽는다"고 배워서요.
- 반례: `volatile ++`는 800만 중 488만을 잃었어요.
- 정확한 표현: "보이게는 하지만, 읽고 쓰는 사이에 끼어드는 것은 못 막아요."

**"만 번 돌려도 괜찮았으니 안전해요."**

- 그럴듯한 이유: 숫자가 커 보여서요.
- 반례: [그냥 동시에 돌린 실험](#^p11-s05-2)에서 971번 성공한 코드가 틀린 코드였어요.
- 정확한 표현: "그 순서들에서는 괜찮았어요. 나쁜 순서가 왜 불가능한지 말할 수 있어야 해요."

**"가상 스레드로 바꾸면 빨라져요."**

- 그럴듯한 이유: 실습의 시간이 2.5초에서 0.07초로 줄어서요.
- 반례: 1,000개 중 980개가 거절됐어요. 제대로 처리하게 하니 다시 2.5초예요.
- 정확한 표현: "더 많이 겹칠 수 있게 해요. 뒤의 병목이 그대로면 처리량도 그대로이고, 한도를 직접 둬야 해요."

**"`ConcurrentHashMap`을 쓰니 안전해요."**

- 그럴듯한 이유: 이름에 Concurrent가 있어서요.
- 반례: `if (!map.containsKey(k)) map.put(k, v)`는 두 번의 호출 사이가 틈이에요.
- 정확한 표현: "호출 하나하나는 안전해요. 묶은 것은 `putIfAbsent`나 `compute`처럼 한 번에 하는 메서드를 써요."

**"잠금은 느리니 피해야 해요."**

- 그럴듯한 이유: 실습에서 `synchronized`가 가장 느려서요.
- 반례: 800만 번에 2.6초, 한 번에 0.3마이크로초예요. DB 왕복 1ms의 3천분의 1이에요.
- 정확한 표현: "잠금 자체보다 **쥐고 오래 있는 것**이 느려요."

<a id="^p11-s13"></a>

## 13 면접과 꼬리 질문 ^p11-s13

### Q11-01 synchronized를 붙였는데 두 건이 생겨요 (개념형)

대여 승인 메서드에 `synchronized`를 붙이고 스레드 100개로 시험해서 승인이 1건인 것을 확인했어요. 이제 서버를 두 대로 늘려도 될까요?

> [!success]- 30초 답변
> 안 됩니다. `synchronized`는 한 JVM 안에서 같은 객체를 잠그는 스레드끼리만 줄을 세웁니다. 서버가 두 대면 잠금도 두 개라 서로를 모르고, 둘 다 AVAILABLE을 읽고 승인할 수 있습니다. 두 서버가 함께 거치는 DB에서 조건부 갱신과 유일 제약으로 막아야 합니다. 그리고 시험도 스레드가 아니라 프로세스 두 개로, 둘 다 읽은 뒤에 쓰는 순서를 만들어 확인하겠습니다.

이어서 물을 만한 질문이에요.

- Redis로 분산 락을 걸면요?
- 조건부 갱신만으로 충분한가요?

심화 설명과 채점 기준은 [문제집의 Q11-01](../INTERVIEW.md#^q11-01)에 있어요.

### Q11-02 두 스레드를 섞어 보기 (추적형)

`stock`은 1이에요. 두 스레드가 아래 코드를 한 번씩 실행해요. 끝난 뒤 가능한 `stock`의 값과 성공 횟수를 모두 말하고, 가장 나쁜 결과가 나오는 순서를 적어 보세요. 잠들기 없이 그 순서를 언제나 만들려면요?

```java
volatile int stock = 1;
boolean sell() { if (stock > 0) { stock = stock - 1; return true; } return false; }
```

> [!success]- 30초 답변
> 가능한 결과는 셋입니다. 하나가 끝난 뒤 다른 쪽이 읽으면 재고 0, 성공 한 번입니다. 둘 다 1을 확인하고 둘 다 1을 읽어 0을 쓰면 재고 0, 성공 두 번입니다. 둘 다 확인한 뒤 한쪽이 0을 쓰고 다른 쪽이 그 0을 읽어 빼면 재고 -1, 성공 두 번입니다. `if`와 대입 사이에 신호를 끼울 자리를 두고 `CyclicBarrier(2)`로 둘이 만나게 하면 잘못된 순서를 언제나 만들 수 있습니다.

이어서 물을 만한 질문이에요.

- `AtomicInteger`로 바꾸고 `get`과 `decrementAndGet`을 쓰면요?
- `volatile`을 빼면요?

심화 설명과 채점 기준은 [문제집의 Q11-02](../INTERVIEW.md#^q11-02)에 있어요.

### Q11-03 가상 스레드로 바꾼 뒤 DB가 죽었어요 (장애·설계형)

톰캣 스레드 200개가 모자라 가상 스레드로 바꿨어요. 처음에는 좋아 보였는데 저녁에 요청이 몰리자 DB 연결을 못 얻는 오류가 쏟아지고 응답이 10초씩 걸려요. 무슨 일이고 어떻게 고치겠어요?

> [!success]- 30초 답변
> 전에는 스레드 200개가 동시에 들어오는 일의 양을 제한해 DB를 간접적으로 지켜 줬습니다. 가상 스레드로 그 제한이 사라져 수천 개의 요청이 한꺼번에 연결 풀 앞에 줄을 섭니다. DB의 처리량은 그대로라 줄만 길어진 것입니다. 우선 동시에 받는 요청 수를 제한하고 넘치면 503으로 빨리 거절하겠습니다. 그다음 DB를 쓰는 구간을 세마포어로 제한하고, 연결을 쥔 채 외부 API를 기다리는 코드를 없애겠습니다.

이어서 물을 만한 질문이에요.

- 연결 풀을 200으로 늘리면요?
- 가상 스레드를 쓰는 게 좋은 경우는요?
- `ThreadLocal`은 괜찮나요?

심화 설명과 채점 기준은 [문제집의 Q11-03](../INTERVIEW.md#^q11-03)에 있어요.

<a id="^p11-s14"></a>

## 14 복습 문제와 해설 ^p11-s14

답을 먼저 적어 본 뒤에 풀이를 펼쳐요.

**1. 개념 설명.** 원자성, 가시성, 순서를 `synchronized`, `volatile`, `AtomicInteger`가 각각 무엇까지 주는지 표로 정리하세요.

> [!success]- 풀이
> | | 원자성 | 가시성 | 순서 |
> |---|---|---|---|
> | `synchronized` | 감싼 구역 전체 | ✓ (같은 잠금끼리) | ✓ (같은 잠금끼리) |
> | `volatile` | 읽기 한 번, 쓰기 한 번만 | ✓ | ✓ |
> | `AtomicInteger` | 메서드 호출 하나 | ✓ | ✓ |
>
> 셋 다 **여러 변수에 걸친 약속**은 저절로 지켜 주지 않아요. `synchronized`만 구역을 넓혀서 지킬 수 있어요.

**2. 결과 예측.** 아래 코드를 두 스레드가 함께 실행하면 재고가 음수가 될 수 있을까요? `stock`은 `AtomicInteger`, 처음 값은 1이에요.

```java
if (stock.get() > 0) stock.decrementAndGet();
```

> [!success]- 풀이
> **돼요.** 둘 다 1을 읽고 통과한 뒤 하나씩 줄여 −1이 돼요. 각 호출은 원자적이지만 "보고 나서 줄이기"는 아니에요. `stock.getAndUpdate(n -> n > 0 ? n - 1 : n)`처럼 판단을 안에 넣고, **돌려받은 옛 값이 0보다 컸는지**로 성공을 판단해요. DB라면 `update … set stock = stock - 1 where stock > 0`이에요.

**3. 보호 범위.** 회원마다 "동시에 진행 중인 대여는 두 대까지"예요. 동료가 `ConcurrentHashMap<String, Semaphore>`로 회원마다 세마포어 2를 두자고 해요. 통하는 경우와 안 통하는 경우를 말하세요.

> [!success]- 풀이
> 인스턴스가 하나이고 꺼지지 않는다면 통해요. 둘이면 회원이 네 대까지 빌릴 수 있어요. 하나여도 서버를 다시 켜면 세마포어가 가득 찬 새것이 되어, 이미 두 대를 빌린 회원이 또 빌려요. **대여는 며칠 갈 수 있는 상태인데 메모리는 그만큼 안 살아요.** 원본이 DB에 있으니 DB에서 세어야 해요. [07번 복습 4번](07-databases.md#^p07-s14)의 방법을 써요.

**4. 진단.** 서버가 응답을 안 해요. CPU는 2%예요. 스레드 200개가 모두 `HikariPool.getConnection`에서 기다려요. 연결 20개는 모두 사용 중인데 DB에서 보면 `idle in transaction`이에요. 무슨 일일까요?

> [!success]- 풀이
> 스레드들이 연결을 쥔 채 **다른 것을 기다리고** 있어요. 트랜잭션을 연 상태로 외부 API를 부르거나, **연결 하나를 쥔 채 두 번째 연결을 빌리려는** 코드일 수 있어요. 두 번째 연결까지 빌리는 코드는 연결 20개를 20개의 스레드가 하나씩 쥐고 모두 하나씩 더 기다리는 **풀 교착**이에요. JVM의 교착 감지에는 안 잡혀요. 연결은 자바의 잠금이 아니니까요. 스레드 덤프에서 연결을 **쥔** 스레드가 무엇을 하는지 보고, 트랜잭션 안의 외부 호출과 중첩된 트랜잭션을 없애요. 기다리는 한도를 두면 적어도 스스로 풀려요.

<a id="^p11-s15"></a>

## 15 핵심 요약과 근거 ^p11-s15

**내 말로 설명할 수 있어야 할 문장**

- 동시성은 겹쳐 진행하는 구조이고 병렬성은 같은 순간의 실행이에요.
- 원자성, 가시성, 순서는 서로 다른 문제라 약도 달라요.
- happens-before가 없으면 먼저 쓴 것도 안 보일 수 있어요.
- 잠금의 범위는 자원의 범위와 맞아야 해요.
- 두 사람의 경쟁은 다른 두 부탁의 다툼이고, 겹친 요청은 같은 부탁의 반복이에요.
- 경쟁 상태는 시간이 아니라 신호로 드러내요.
- 반복 성공은 증명이 아니에요. 나쁜 순서가 불가능한 이유를 말해야 해요.
- 가상 스레드는 뒤의 병목을 없애 주지 않아요. 한도를 직접 둬요.

**확인한 자료** (모두 2026-12-23에 확인)

| 자료 | 뒷받침하는 내용 |
|---|---|
| [Java 언어 명세 SE 25, 17장](https://docs.oracle.com/javase/specs/jls/se25/html/jls-17.html) | happens-before의 규칙, 데이터 경쟁의 정의, 경쟁이 없으면 한 줄로 보인다는 약속 |
| [Java 25 가상 스레드 안내](https://docs.oracle.com/en/java/javase/25/core/virtual-threads.html) | 빠르지 않고 많이 겹친다는 것, 풀에 담지 말 것, 세마포어로 제한할 것 |
| [Java 25 API, ThreadPoolExecutor](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/util/concurrent/ThreadPoolExecutor.html) | 스레드를 늘리고 줄에 세우는 순서, 끝없는 줄의 위험, 거절 방법 |
| [JEP 491](https://openjdk.org/jeps/491) | `synchronized` 안에서도 가상 스레드가 진짜 스레드를 내려놓게 된 변경 |
| [PostgreSQL 18, 트랜잭션 격리](https://www.postgresql.org/docs/18/transaction-iso.html) | 두 JVM 실험의 DB 쪽 동작 |

**직접 확인한 것.** 모든 출력은 JDK 25.0.5와 PostgreSQL 18에서 실행했어요. 두 JVM의 결과는 실제 프로세스 두 개예요. **확인하지 않은 것.** Arm CPU에서의 뒤바뀜, 스레드가 수백 개일 때의 잠금 비용, `Pools`의 DB는 흉내(50ms 잠들기)예요. 시간 값은 CPU 4개짜리 가상 머신의 값이에요.

**다음 파트로 이어지는 질문.** 여기까지는 모두 "좋은 사용자"였어요. 로그인한 사용자가 주소의 `A`를 `B`로 바꿔 보내면, 다른 지역의 자전거도 빌릴 수 있을까요? [12번 정보보안](12-security.md#^p12-s01)으로 이어져요.

**이동** [← 10 소프트웨어 공학](10-software-engineering.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [12 정보보안 →](12-security.md)
