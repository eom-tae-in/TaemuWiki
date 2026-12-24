---
tags: [java]
---
# 2부. Java 메모리 모델과 동기화 ^part-2

이전: [[CC-1부_눈으로_이해하는_경쟁과_정합성|1부]] · [[CC_학습_로드맵|학습 로드맵]] · 다음: [[CC-3부_스레드가_늘어날_때_생기는_실제_문제|3부]]

> [!abstract] 2부에서 할 수 있게 되는 일
> 한 프로그램 안에서 값을 지키는 도구를 **무엇을 지켜 주는지**로 고르게 돼요. `volatile`은 보이게 하고, 원자적 연산은 한 값을 한 번에 바꾸고, 락은 여러 줄을 한 사람씩 하게 해요. 1부의 "읽기와 쓰기 사이의 틈"([[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-01|01장]])을 그릴 수 있으면 준비가 됐어요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[CC-2부_Java_메모리_모델과_동기화#^cc-04\|04장]] | 한 스레드가 쓴 값을 다른 스레드는 언제 읽을까? | 값을 건네는 코드에 빠진 연결을 찾아 이어요 |
| [[CC-2부_Java_메모리_모델과_동기화#^cc-05\|05장]] | volatile을 붙였는데도 왜 값이 줄어들까? | 세는 도구와 지키는 도구를 구별해요 |
| [[CC-2부_Java_메모리_모델과_동기화#^cc-06\|06장]] | synchronized는 무엇을 잠글까? | 누가 어떤 자물쇠를 쥐는지 짚고, 잘못 건 락을 고쳐요 |
| [[CC-2부_Java_메모리_모델과_동기화#^cc-07\|07장]] | 기다리면 언젠가 진행할 수 있을까? | 기다림에 조건, 한도, 순서를 붙여요 |

---

## 04장. 한 스레드가 쓴 값을 다른 스레드는 언제 읽을까? ^cc-04

### 먼저 답부터

**두 스레드의 일을 앞뒤로 이어 주는 연결이 있을 때만 확실히 보여요. 연결이 없으면 옛 값이 보여도, 순서가 뒤바뀌어 보여도 Java의 잘못이 아니에요.**

![[cc-04-1_깃발과_값.svg]]

- "먼저 실행했으니 보이겠지"는 근거가 아니에요. **연결을 만드는 문법**이 있어야 해요.
- 연결은 네 가지만 기억해요. 락(모니터), `volatile`, 스레드 시작, 스레드가 끝나기를 기다리기(`join`)예요.
- 값을 **다 쓴 다음에** 깃발을 올려요. 순서가 바뀌면 연결이 있어도 소용없어요.

### 어떤 일이 있었나요

> 새 요금표를 불러오는 스레드가 `ready = true`를 쓰면, 요금을 계산하는 스레드가 그걸 보고 시작해요. 몇 달 동안 멀쩡했는데 어느 날 요금이 0원인 이용 내역이 나왔어요. 로그에는 분명히 "요금표 로드 완료"가 먼저 찍혀 있어요.

이 장을 마치면 값을 건네는 코드에서 빠진 연결을 찾아 고칠 수 있어요. [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-03|03장]]까지는 "쓴 값은 다음 사람에게 보인다"고 믿고 순서를 따졌어요. 이제 그 믿음부터 확인해요.

### 스레드가 하나면 순서대로 보여요

같은 스레드에서 `price = 7` 다음에 `price`를 읽으면 늘 7이에요. 컴파일러와 CPU는 빨라지려고 일의 순서를 바꾸지만, **그 스레드 혼자서는 눈치채지 못하게만** 바꿔요. 문제는 옆에서 보는 다른 스레드예요.

### 쓴 값을 끝내 못 볼 수도 있어요

#### 실행 직전: 반복문은 언제 멈출까요?

일꾼 스레드가 `while (!stop) n++;`을 돌고, main이 0.5초 뒤에 `stop = true`를 써요. 일꾼은 언제 멈출까요?

#### 실행 직후: 3초를 기다려도 멈추지 않아요

![[cc-04-2_끝나지_않는_반복.svg]]

main이 다시 읽은 `plainStop`은 `true`였어요. 값은 제대로 쓰였는데 일꾼이 **다시 읽지 않은** 거예요. 최적화를 끄고(`java -Xint`) 돌리면 보통 변수도 멈춰요. 그래서 개발할 때는 안 보이다가 오래 돌린 서버에서만 나타나요.

**정확히 말하면** Java 언어 명세가 이것을 허용해요. `volatile`이 아닌 필드는 컴파일러가 **한 번만 읽고 그 값을 계속 써도 돼요.** 반복문에 `Thread.sleep`을 넣어도 마찬가지예요. `sleep`에는 스레드를 이어 주는 효과가 없다고 명세가 따로 적어 뒀어요.

> [!quote]- 코드와 실행 기록 원본: StopFlag.java
> ```java src=StopFlag#loops
> static void plainLoop()    { long n = 0; while (!plainStop) n++; }
> static void volatileLoop() { long n = 0; while (!volatileStop) n++; }
> ```
> ```text out=java/StopFlag
> 보통 변수: 3초가 지나도 계속 돌아요
> volatile:  멈췄어요
> main이 다시 읽은 값: plainStop=true
> ```
> 최적화를 끈 실행(`java -Xint StopFlag.java`)
> ```text out=java/StopFlag-Xint
> 보통 변수: 멈췄어요
> volatile:  멈췄어요
> main이 다시 읽은 값: plainStop=true
> ```

### 적은 순서대로 보이지 않을 수도 있어요

두 스레드가 각자 자기 변수에 1을 쓰고 상대 변수를 읽어요. 누가 먼저였든 나중에 읽은 쪽은 1을 봐야 할 것 같아요.

![[cc-04-3_둘_다_못_봤어요.svg]]

쓰기와 읽기의 순서가 바뀐 것처럼 보이면 둘 다 0을 읽을 수 있어요. 이것을 **재정렬**(reordering)이라고 해요. 컴파일러가 바꿨을 수도 있고, CPU가 쓰기를 잠깐 미뤄 뒀을 수도 있어요. 명세는 원인을 가리지 않고 **어떤 결과까지 허용되는지**만 정해요.

**정확히 말하면** 이 횟수는 OpenJDK의 시험 도구 jcstress로 이 책의 컴퓨터(인텔 x86, Java 21)에서 센 값이에요. 다른 컴퓨터에서는 달라요. 0번이 나온 것도 증명은 아니에요. `volatile`에서 안 나온다고 말할 수 있는 근거는 관측이 아니라 **명세**예요.

### 앞뒤를 이어 주는 네 가지 길이 있어요

![[cc-04-4_앞뒤를_잇는_길.svg]]

연결은 그 변수 하나만 보여주는 것이 아니에요. **그 앞에 한 일 전부**가 따라와요. 요금 값은 보통 변수여도, 다 쓴 뒤에 `volatile` 깃발을 올렸다면 깃발을 본 쪽에는 요금까지 보여요.

**정확히 말하면** 이 연결을 **happens-before**(앞서 일어남) 관계라고 해요. 한 일이 다른 일보다 happens-before이면, 앞의 일은 뒤의 일에 **보이고 순서도 앞**이에요. 관계는 이어져요. A가 B 앞이고 B가 C 앞이면 A는 C 앞이에요. 시계로 먼저 일어났다는 뜻은 아니에요.

| 자주 쓰는 도구 | 만들어 주는 연결 |
|---|---|
| `executor.submit(작업)` | 맡기기 전에 한 일 → 작업의 시작 |
| `future.get()` | 작업이 한 일 → 결과를 받은 다음 |
| `ConcurrentHashMap`, `BlockingQueue`에 넣고 꺼내기 | 넣기 전에 한 일 → 꺼낸 다음 |
| `CountDownLatch`, `Semaphore` | 내려놓기 전에 한 일 → 통과한 다음 |

그래서 실무 코드에 `volatile`이 거의 없어도 잘 돌아가요. 도구들이 대신 이어 주고 있어요. 조심할 곳은 **도구를 거치지 않고** 필드로 직접 건네는 자리예요.

### 깃발은 값을 다 쓴 뒤에 올려요

![[cc-04-5_깃발을_언제_올리나.svg]]

깃발을 `volatile`로 바꾸고도 값보다 먼저 올리면 오히려 더 자주 틀려요. 연결은 **깃발보다 앞에 한 일**만 실어 나르니까요. 사건의 요금표 코드는 이렇게 고쳐요.

| | 고치기 전 | 고친 뒤 |
|---|---|---|
| 깃발 | `boolean ready` | `volatile boolean ready` |
| 쓰는 순서 | 순서를 신경 쓰지 않음 | 요금을 모두 쓴 **다음 마지막 줄**에서 올림 |
| 읽는 순서 | 요금을 미리 읽어 둠 | **깃발을 먼저** 보고 나서 요금을 읽음 |

값이 여러 개라면 더 단순한 방법이 있어요. 값을 모두 담은 **바뀌지 않는 객체**를 새로 만들고, 그 객체를 가리키는 `volatile` 변수 하나만 바꿔요. 깃발이 따로 필요 없어서 순서를 틀릴 일도 없어요.

> [!quote]- 코드와 실행 기록 원본: jcstress 시험 일곱 개
> ```java src=Publish#plain
> @JCStressTest
> @Outcome(id = "1, 0", expect = ACCEPTABLE_INTERESTING,
>          desc = "깃발은 봤는데 값은 옛것")
> @Outcome(expect = ACCEPTABLE, desc = "말이 되는 결과")
> @State
> public static class Plain {
>     int price, ready;
>     @Actor public void writer()             { price = 7; ready = 1; }
>     @Actor public void reader(II_Result r)  { r.r1 = ready; r.r2 = price; }
> }
> ```
> ```java src=Publish#wrongOrder
> @JCStressTest
> @Outcome(id = "1, 0", expect = ACCEPTABLE_INTERESTING,
>          desc = "깃발은 봤는데 값은 옛것")
> @Outcome(expect = ACCEPTABLE, desc = "말이 되는 결과")
> @State
> public static class FlagFirst {
>     int price; volatile int ready;
>     // 깃발을 먼저 올림
>     @Actor public void writer()             { ready = 1; price = 7; }
>     @Actor public void reader(II_Result r)  { r.r1 = ready; r.r2 = price; }
> }
> ```
> ```java src=Dekker#plain
> @JCStressTest
> @Outcome(id = "0, 0", expect = ACCEPTABLE_INTERESTING,
>          desc = "둘 다 상대를 못 봤어요")
> @Outcome(expect = ACCEPTABLE, desc = "적어도 한쪽은 봤어요")
> @State
> public static class Plain {
>     int a, b;
>     @Actor public void left(II_Result r)  { a = 1; r.r1 = b; }
>     @Actor public void right(II_Result r) { b = 1; r.r2 = a; }
> }
> ```
> ```text out=app/jcstress
> Dekker.Plain: 모두 777,712,148번
>    0, 0         49,647,344번  둘 다 상대를 못 봤어요
>    0, 1        367,722,568번  적어도 한쪽은 봤어요
>    1, 0        360,299,442번  적어도 한쪽은 봤어요
>    1, 1             42,794번  적어도 한쪽은 봤어요
> Dekker.Volatile: 모두 366,780,948번
>    0, 0                  0번  둘 다 상대를 못 봤어요
>    0, 1        211,311,876번  적어도 한쪽은 봤어요
>    1, 0        148,311,812번  적어도 한쪽은 봤어요
>    1, 1          7,157,260번  적어도 한쪽은 봤어요
> HandOver.FinalFields: 모두 611,111,138번
>    -1          429,146,736번  아직 못 받음
>    4           181,964,402번  다 만들어진 객체
> HandOver.PlainFields: 모두 616,186,388번
>    -1          421,693,002번  아직 못 받음
>    3                 7,862번  덜 만들어진 객체
>    4           194,485,524번  다 만들어진 객체
> Publish.FlagFirst: 모두 518,169,108번
>    0, 0        360,935,920번  말이 되는 결과
>    0, 7            167,046번  말이 되는 결과
>    1, 0            633,112번  깃발은 봤는데 값은 옛것
>    1, 7        156,433,030번  말이 되는 결과
> Publish.Plain: 모두 823,607,828번
>    0, 0        423,185,954번  말이 되는 결과
>    0, 7            739,028번  말이 되는 결과
>    1, 0             15,226번  깃발은 봤는데 값은 옛것
>    1, 7        399,667,620번  말이 되는 결과
> Publish.VolatileFlag: 모두 527,917,588번
>    0, 0        350,983,134번  말이 되는 결과
>    0, 7            635,570번  말이 되는 결과
>    1, 0                  0번  깃발은 봤는데 값은 옛것
>    1, 7        176,298,884번  말이 되는 결과
> ```

### 다 만든 객체를 건네도 덜 만들어진 것이 보일 수 있어요

![[cc-04-6_덜_만들어진_객체.svg]]

`p = new Price(1)`은 객체를 만들고, 칸을 채우고, 주소를 `p`에 적는 여러 걸음이에요. 연결 없이 `p`를 읽으면 칸을 다 채우기 전의 모습이 보일 수 있어요.

칸을 `final`로 만들면 이 문제가 사라져요. 생성자가 끝난 다음 건네진 객체라면, **연결이 없어도** `final` 칸은 제대로 보인다고 명세가 약속해요.

**정확히 말하면** 조건이 둘 있어요. 생성자 안에서 `this`를 밖으로 내보내면 약속이 깨져요. 그리고 `final`은 **객체 안**을 지킬 뿐, 새 객체가 **언제 보이기 시작하는지**는 약속하지 않아요. 최신 객체가 보여야 하면 가리키는 변수를 `volatile`로 만들어요. 이렇게 남에게 온전히 보이도록 건네는 것을 **안전한 공개**(safe publication)라고 해요.

> [!note]- 더 깊이: 하나만 만들어 두고 나눠 쓰는 객체(싱글턴)를 늦게 만들 때
> `if (instance == null)`을 락 밖에서 한 번, 안에서 한 번 확인하는 방법을 많이 써요. 이때 `instance`가 `volatile`이 아니면, 락 밖에서 읽은 스레드가 덜 만들어진 객체를 받을 수 있어요. 가장 쉬운 답은 직접 만들지 않는 거예요. 클래스의 `static final` 필드에 두면 JVM이 클래스를 준비하면서 안전하게 만들어 줘요. Spring의 기본 빈도 컨테이너가 다 만든 뒤에 요청 스레드가 쓰기 시작해요.

> [!note]- 더 깊이: long 값이 반쪽만 보일 수도 있어요
> 명세는 `volatile`이 아닌 `long`과 `double`의 쓰기를 32비트 둘로 나눠도 된다고 허용해요. 그러면 앞 절반은 새 값, 뒤 절반은 옛 값인 숫자가 보일 수 있어요. 요즘 64비트 JVM은 대개 한 번에 쓰지만, 약속은 아니에요. 여러 스레드가 쓰는 `long`은 `volatile`이나 `AtomicLong`으로 두세요.

### 무엇을 고를까요

| 보호 카드 | `volatile` 깃발로 값 건네기 |
|---|---|
| 무엇을 지키나 | 깃발을 본 쪽에, 깃발을 올리기 전에 쓴 값이 모두 보이는 것 |
| 어디까지 지키나 | 같은 프로그램 안에서 같은 변수를 쓰는 스레드끼리 |
| 언제 결정되나 | 읽는 쪽이 새 깃발 값을 읽은 순간 |
| 지면 어떻게 하나 | 깃발이 아직이면 기다리거나 옛 값을 쓰기로 정해요 |
| 남는 위험 | 읽고 고쳐 쓰는 일은 지켜 주지 않아요([[CC-2부_Java_메모리_모델과_동기화#^cc-05\|05장]]) |

**상황별로 고르기**

| 상황 | 먼저 고를 것 | 언제 부족해지나 |
|---|---|---|
| 시작할 때 만들고 안 바뀌어요 | `final` 필드, `static final` | 실행 중에 바꿔야 할 때 |
| 통째로 새것으로 바꿔요(설정, 요금표) | 바뀌지 않는 객체 + `volatile` 변수 하나 | 옛 값을 보고 고쳐 써야 할 때 |
| 한 스레드가 쓰고 여럿이 읽는 깃발 | `volatile boolean` | 두 스레드가 함께 쓸 때 |
| 일을 넘겨요 | `BlockingQueue`, `ExecutorService` | 순서와 실패를 따로 관리해야 할 때([[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-09\|09장]]) |

### 스스로 확인하기

**직접 바꿔 볼 과제**: `StopFlag`의 보통 변수 반복문 안에 `System.out.print("")`를 넣으면 멈출까요? 실행해 보고, 그 코드를 해결책으로 써도 되는지 판단하세요. [[CC_연습문제#^ex-04|연습문제 04]] · [[CC_연습문제_해설#^sol-04|해설 04]]

**면접 질문**: "`volatile`은 무엇을 보장하나요?" [[CC_면접_질문#^iv-04|면접 질문 04]]
- 꼬리 질문: happens-before는 시간이 먼저라는 뜻인가요?
- 꼬리 질문: `final` 필드만 있는 객체는 아무렇게나 건네도 안전한가요?

**핵심 세 문장**
1. 스레드 사이에 연결(happens-before)이 없으면 쓴 값이 안 보이거나 순서가 바뀌어 보여도 명세에 맞아요.
2. 연결은 그 앞에 한 일을 모두 실어 나르므로, 값을 다 쓴 다음에 깃발을 올려요.
3. 바뀌지 않는 객체를 만들어 `volatile` 변수로 통째로 바꾸는 것이 가장 틀리기 어려운 방법이에요.

**다음 장으로 넘어갈 기준**: 값을 건네는 코드를 보고 네 가지 길 중 어떤 연결이 있는지 말할 수 있으면 돼요. 그럼 `volatile`만 붙이면 [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-02|02장]]의 마일리지도 맞을까요? 다음 장에서 최신 값을 보고도 틀리는 실행을 만나요.

### 출처

- happens-before의 규칙과 데이터 레이스: [JLS 21 17.4.5절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.4.5)
- 한 번만 읽어도 되는 반복문과 `sleep`: [JLS 21 17.3절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.3) · `final` 필드: [17.5절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.5) · `long`과 `double`: [17.7절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.7)
- 실행기, 큐, 래치가 만드는 연결: [java.util.concurrent 패키지 설명의 Memory Consistency Properties](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/package-summary.html)
- 시험 도구: [OpenJDK jcstress](https://github.com/openjdk/jcstress)
- 직접 실행(단일 JVM, 인텔 x86): `StopFlag`, jcstress 0.16으로 시험 일곱 개. 0번인 결과는 "이 실행에서 안 보였다"는 뜻이에요

---

## 05장. volatile을 붙였는데도 왜 값이 줄어들까? ^cc-05

### 먼저 답부터

**`volatile`은 최신 값을 보여줄 뿐, 읽고 고쳐 쓰는 동안 남이 끼어드는 것은 막지 않기 때문이에요.**

![[cc-05-1_최신_값을_봤는데도.svg]]

- `count++`은 한 줄이지만 읽기, 더하기, 쓰기의 **세 걸음**이에요.
- 한 번에 확인하고 바꾸는 CAS를 쓰면, 진 쪽이 **졌다는 것을 알고** 다시 해요.
- 대략 세는 도구와 마지막 하나를 지키는 도구는 달라요.

### 어떤 일이 있었나요

> 남은 자전거 수가 자꾸 실제보다 적게 나와요. 코드 리뷰에서 "변수에 `volatile`을 붙이면 돼요"라는 말을 듣고 붙였는데, 운영에서는 여전히 어긋나요. `volatile`이 안 먹힌 걸까요?

이 장을 마치면 숫자 하나를 여럿이 고칠 때 어떤 도구를 쓸지 고를 수 있어요. [[CC-2부_Java_메모리_모델과_동기화#^cc-04|04장]]의 "깃발과 값"을 이해했으면 충분해요.

### 한 스레드만 더하면 volatile로도 맞아요

고치는 스레드가 하나뿐이고 나머지는 읽기만 하면 `volatile`이면 충분해요. 읽고 쓰는 사이에 끼어들 사람이 없으니까요. 쓰는 스레드가 **둘**이 되는 순간 이야기가 달라져요.

### 둘이 더하면 매번 모자라요

#### 실행 직전: 20만이 나올까요?

두 스레드가 10만 번씩 1을 더해요. 방법마다 결과를 적어 보세요.

#### 실행 직후: volatile 증가만 모자라요

![[cc-05-2_세_가지_더하기.svg]]

`volatile` 증가의 값은 실행할 때마다 달라요. 가시성은 완벽했어요. 둘 다 최신 값 5를 읽었고, 그래서 둘 다 6을 썼어요.

> [!quote]- 코드와 실행 기록 원본: VolatileCount.java
> ```java src=VolatileCount#cas
> /** 읽고 → 계산하고 → "아직 그대로면" 바꿔요. 그 사이 바뀌었으면 처음부터 다시 해요. */
> static void addOne() {
>     while (true) {
>         int seen = looped.get();
>         int next = seen + 1;
>         if (looped.compareAndSet(seen, next)) return;
>     }
> }
> ```
> ```text out=java/VolatileCount
> volatile++ 170,563 / incrementAndGet 200,000 / 직접 만든 CAS 반복 200,000 (다시 한 횟수 16,584)
> volatile++ 116,142 / incrementAndGet 200,000 / 직접 만든 CAS 반복 200,000 (다시 한 횟수 26,144)
> volatile++ 132,975 / incrementAndGet 200,000 / 직접 만든 CAS 반복 200,000 (다시 한 횟수 20,495)
> ```

### CAS는 진 쪽에게 졌다고 알려 줘요

![[cc-05-3_지면_다시_읽기.svg]]

덮어쓰기는 졌는지도 몰라요. CAS는 "내가 읽은 5가 아직 그대로인가?"를 바꾸는 순간에 함께 묻기 때문에, 그새 바뀌었으면 `false`를 돌려줘요. 그러면 **새 값을 다시 읽고 처음부터 계산해요.**

**코드: 질 때마다 다시 하는 반복**

```java src=VolatileCount#cas
/** 읽고 → 계산하고 → "아직 그대로면" 바꿔요. 그 사이 바뀌었으면 처음부터 다시 해요. */
static void addOne() {
    while (true) {
        int seen = looped.get();
        int next = seen + 1;
        if (looped.compareAndSet(seen, next)) return;
    }
}
```

위의 실행에서는 20만 번을 더하는 동안 1만~3만 번쯤 다시 했어요. `incrementAndGet()`은 이 일을 라이브러리가 대신 해 주는 메서드예요.

**정확히 말하면** 다시 하는 일이 끝나지 않을 수도 있나요? 한 스레드가 계속 지는 것은 막지 못해요. 하지만 누군가 졌다면 **다른 누군가는 이긴 것**이라, 전체로는 늘 앞으로 가요. 이런 방식을 **락 없는**(lock-free) 알고리즘이라고 해요. 반복 안에서는 계산만 하고, 메일 발송처럼 되돌릴 수 없는 일은 하지 않아요. 여러 번 실행되니까요.

### 두 값을 함께 바꾸려면 하나로 묶어요

상태와 번호가 따로인 변수면 CAS도 하나씩밖에 못 바꿔요. 그래서 둘을 **바뀌지 않는 객체 하나**에 담고, `AtomicReference`로 그 객체를 통째로 바꿔요. [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-00|00장]]에서 지각한 요청을 막은 방법이에요.

| 무엇을 비교하나요? | 빌렸다가 반납한 뒤, 지각한 요청은 |
|---|---|
| 상태만(`AVAILABLE`) | **성공해요.** 상태가 돌아와서 구별하지 못해요 |
| 상태와 번호를 담은 객체 | 거절돼요. 번호 7이 아니라 9니까요 |

여기에 함정이 하나 있어요.

![[cc-05-4_같은_내용_다른_객체.svg]]

**정확히 말하면** `AtomicReference`의 비교는 `equals`가 아니라 `==`예요. 그래서 `get()`으로 **읽어 둔 그 객체**를 첫 번째 인자로 넘겨야 해요. `AtomicReference<Integer>`는 더 헷갈려요. 이 책의 실행에서 127은 성공하고 128은 실패했어요. 작은 수는 JVM이 같은 객체를 돌려 쓰고, 큰 수는 새로 만들기 때문이에요. 숫자는 `AtomicInteger`를 써요.

> [!quote]- 코드와 실행 기록 원본: Aba.java
> ```java src=Aba#enumOnly
> var status = new AtomicReference<>(Status.AVAILABLE);
> Status seen = status.get();                  // 늦은 요청이 읽어 두고 멈춤
> status.set(Status.HELD);                     // 다른 사람이 빌림
> status.set(Status.AVAILABLE);                // 반납함
> boolean late = status.compareAndSet(seen, Status.HELD);
> ```
> ```java src=Aba#together
> var bike = new AtomicReference<>(new Bike(Status.AVAILABLE, 7));
> Bike old = bike.get();
> bike.set(new Bike(Status.HELD, 8));
> bike.set(new Bike(Status.AVAILABLE, 9));
> boolean lateBike = bike.compareAndSet(old,
>         new Bike(Status.HELD, old.version() + 1));
> ```
> ```text out=java/Aba
> 상태만 비교: 늦은 요청 성공
> 상태와 번호를 한 객체로: 늦은 요청 거절, 지금 Bike[status=AVAILABLE, version=9]
> 내용은 같지만 새로 만든 객체로 비교: 거절
> Integer 127로 비교: true, 128로 비교: false
> ```

> [!note]- 더 깊이: 번호를 붙여 주는 클래스도 있어요
> `AtomicStampedReference`는 참조와 번호를 함께 비교해요. 번호를 직접 올려야 하고 읽는 법이 조금 번거로워서, 값과 번호를 담은 `record`를 쓰는 편이 읽기 쉬워요. 새 객체를 만들 때마다 주소가 다르니, 읽어 둔 객체를 계속 들고 있는 동안에는 `==` 비교만으로도 돌아온 상태에 속지 않아요. 그래도 번호를 넣어 두면 로그와 DB에서도 같은 번호로 이야기할 수 있어요.

### 세는 도구로 마지막 하나를 지키면 더 팔려요

![[cc-05-5_나눠_세는_카운터.svg]]

`LongAdder`는 스레드마다 다른 칸에 더해서 서로 부딪히지 않아요. 대신 합계는 **어느 한순간의 값이 아니에요.** Java 문서도 통계용이라고 적고, `sum()`은 원자적인 사진이 아니라고 대문자로 강조해요.

재고 10개를 200건이 사려고 할 때 두 도구를 비교했어요. 300번씩 실행한 결과예요.

| 도구 | 파는 방법 | 10개보다 많이 판 실행 |
|---|---|---:|
| `LongAdder` | 합계를 보고, 그다음에 뺌 | 16번 (많게는 12개) |
| `AtomicInteger` | 0보다 클 때만 CAS로 뺌 | 0번 |

**코드: 남아 있을 때만 하나 빼기**

```java src=LastStock#atomic
static boolean buyWithCas(AtomicInteger left) {
    int seen = left.get();
    while (seen > 0) {
        int now = left.compareAndExchange(seen, seen - 1);
        if (now == seen) return true;     // 내가 뺐어요
        seen = now;                       // 그새 바뀐 값으로 다시 판단
    }
    return false;
}
```

`compareAndExchange`는 졌을 때 **지금 값**을 돌려줘요. 다시 읽을 필요 없이 그 값으로 "아직 남았나?"를 판단해요. `decrementAndGet()`만 쓰고 음수면 다시 더하는 방법도 있지만, 잠깐 음수가 보여서 규칙이 깨져요.

> [!quote]- 코드와 실행 기록 원본: LastStock.java
> ```java src=LastStock#adder
> static boolean buyWithAdder(LongAdder left) {
>     if (left.sum() <= 0) return false;    // 보고
>     left.decrement();                     // 그다음에 뺌
>     return true;
> }
> ```
> ```text out=java/LastStock
> 300번 실행, 재고 10개, 요청 200건
> LongAdder로 보고 빼기: 10개보다 많이 판 실행 16번, 가장 많이 판 수 12
> AtomicInteger로 CAS:   300번 모두 정확히 10개
> ```

### 몰릴수록 도구의 차이가 커져요

![[cc-05-6_몰릴_때의_속도.svg]]

스레드가 하나면 셋이 비슷하고, 몰리면 `AtomicLong`과 락은 오히려 느려져요. 값 하나를 차례로 만져야 하니까요. `LongAdder`만 스레드가 늘수록 빨라져요.

**정확히 말하면** 코어 4개에서 0.4초씩 잰 거친 비교예요. 숫자보다 **순서**만 보세요. 그리고 1초에 수백만 번이에요. DB를 한 번 부르는 요청에서는 이 차이가 거의 드러나지 않아요. 빠른 도구보다 **규칙을 지키는 도구**를 먼저 고르세요.

### 무엇을 고를까요

| 보호 카드 | `AtomicInteger`로 남은 수 빼기 |
|---|---|
| 무엇을 지키나 | 숫자 하나가 0보다 작아지지 않는 것, 증감이 사라지지 않는 것 |
| 어디까지 지키나 | 같은 프로그램 안의 같은 객체 |
| 언제 결정되나 | CAS가 성공한 순간 |
| 지면 어떻게 하나 | 새 값으로 다시 판단해요. 0이면 매진이라고 답해요 |
| 남는 위험 | 판매 기록 저장과 묶이지 않아요. 서버가 꺼지면 숫자가 사라져요([[CC-4부_데이터베이스가_보장하는_범위#^cc-12\|12장]]) |

**상황별로 고르기**

| 하려는 일 | 고를 것 | 언제 부족해지나 |
|---|---|---|
| 조회 수, 요청 수 세기 | `LongAdder` | 그 숫자로 돈이나 재고를 정할 때 |
| 번호 발급, 남은 수 지키기 | `AtomicInteger`, `AtomicLong` | 다른 값도 함께 바꿔야 할 때 |
| 두세 값을 함께 바꾸기 | 바뀌지 않는 객체 + `AtomicReference` | 여러 객체에 걸칠 때 |
| 여러 객체, 여러 줄 | 락([[CC-2부_Java_메모리_모델과_동기화#^cc-06\|06장]]) | 서버가 여러 대일 때([[CC-7부_여러_인스턴스와_분산_환경#^cc-24\|24장]]) |
| 저장돼야 하는 재고 | DB의 조건부 UPDATE([[CC-4부_데이터베이스가_보장하는_범위#^cc-12\|12장]]) | |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 최댓값을 기록하는 코드 `if (value > max.get()) max.set(value);`는 `AtomicInteger`를 썼는데도 틀려요. 틀리는 순서를 적고 CAS로 고쳐 보세요. [[CC_연습문제#^ex-05|연습문제 05]] · [[CC_연습문제_해설#^sol-05|해설 05]]

**면접 질문**: "`volatile int`에 `++`을 하면 왜 안전하지 않나요?" [[CC_면접_질문#^iv-05|면접 질문 05]]
- 꼬리 질문: CAS가 계속 실패하면 어떻게 되나요?
- 꼬리 질문: `LongAdder`가 빠르다는데 재고에 쓰면 안 되나요?

**핵심 세 문장**
1. `volatile`은 가시성을, CAS는 한 값의 "확인하고 바꾸기"를 지켜요.
2. CAS에서 지면 옛 계산을 버리고 새 값으로 다시 계산해요. 그래서 반복 안에는 되돌릴 수 없는 일을 넣지 않아요.
3. `LongAdder`의 합계는 한순간의 값이 아니므로, 그 숫자로 승인을 결정하지 않아요.

**다음 장으로 넘어갈 기준**: `count++`이 틀리는 순서와 CAS가 막는 순간을 그릴 수 있으면 돼요. 그런데 지켜야 할 것이 값 하나가 아니라 "자전거와 승인 기록"처럼 여럿이면요? 다음 장에서 여러 줄을 한 사람씩 하게 하는 락을 써요.

### 출처

- `volatile` 읽기와 쓰기의 원자성: [JLS 21 17.7절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.7)
- `==`로 비교하는 `compareAndSet`, 지금 값을 돌려주는 `compareAndExchange`: [Java 21 AtomicReference](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/atomic/AtomicReference.html)
- 통계용이라는 설명과 "NOT an atomic snapshot": [Java 21 LongAdder](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/atomic/LongAdder.html)
- 직접 실행(단일 JVM, 코어 4개): `VolatileCount`, `Aba`, `LastStock` 300번, `Counters`(짧은 측정이라 경향만 봐요)

---

## 06장. synchronized는 무엇을 잠글까? ^cc-06

### 먼저 답부터

**메서드나 코드가 아니라 객체 하나를 잠가요. 두 사람이 서로 다른 객체를 잠그면 아무도 기다리지 않아요.**

![[cc-06-1_자물쇠가_둘.svg]]

- "락을 걸었나요?"가 아니라 **"모두 같은 객체를 잠그나요?"** 를 물어요.
- 지키려는 자료를 만지는 모든 코드가 **같은 약속**을 따라야 해요. 하나만 빠져도 뚫려요.
- 락은 꼭 풀려야 해요. `synchronized`는 저절로, `ReentrantLock`은 우리가 `finally`에서 풀어요.

### 어떤 일이 있었나요

> 대여 메서드에 `synchronized`를 붙였어요. 테스트에서는 한 명만 성공해요. 그런데 운영에서는 또 두 명이 성공했어요. 확인해 보니 관리자 기능이 `new BikeService()`로 서비스를 하나 더 만들어 쓰고 있었어요.

이 장을 마치면 코드를 보고 누가 어떤 자물쇠를 쥐는지 짚고, 기다림에 한도를 붙일 수 있어요. [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-02|02장]]의 임계 구역(남이 끼어들면 안 되는 구간)을 만드는 가장 흔한 도구가 락이에요.

### 락은 한 사람씩 들어가게 하고, 새 값을 보게 해요

![[cc-06-3_기다렸다가_새로_읽기.svg]]

B가 거절된 이유는 기다렸기 때문이 아니라, **기다린 다음에 읽었기** 때문이에요. 락 밖에서 미리 읽은 값을 들고 들어가면 기다려도 옛 값으로 결정해요. 읽기부터 쓰기까지 모두 락 안에 있어야 해요.

**정확히 말하면** Java의 모든 객체에는 **모니터**(monitor)라는 자물쇠가 하나씩 있어요. `synchronized`는 그 자물쇠를 걸고, 블록이 끝나면(예외로 끝나도) 풀어요. 한 번에 한 스레드만 들어가게 하는 것을 **상호 배제**(mutual exclusion)라고 해요. 락을 풀면 그 앞에 한 일이 다음에 같은 락을 거는 스레드에 모두 보여요([[CC-2부_Java_메모리_모델과_동기화#^cc-04|04장]]).

### 자물쇠가 어디에 있는지는 문법이 정해요

| 쓰는 법 | 잠그는 객체 |
|---|---|
| `synchronized void take()` | `this`. 이 메서드를 부른 **그 서비스 객체** |
| `static synchronized void take()` | 클래스를 나타내는 객체 하나(`BikeService.class`) |
| `synchronized (bike) { … }` | 괄호 안의 객체 |

#### 실행 직전: 몇 명이 성공할까요?

두 요청이 같은 자전거를 다퉈요. 잠그는 방법마다 성공한 사람 수를 적어 보세요. 둘이 함께 들어오면 만나도록, 읽은 다음 0.2초 동안 서로를 기다리게 했어요.

#### 실행 직후: 같은 객체를 잠갔을 때만 한 명이에요

![[cc-06-2_무엇을_잠갔나.svg]]

실무에서는 섞어 쓰는 실수가 가장 흔해요. 대여는 자전거를 잠그는데, 나중에 만든 반납 기능은 서비스를 잠그는 식이에요. 각자 락을 걸었으니 리뷰에서도 잘 안 보여요.

> [!quote]- 코드와 실행 기록 원본: TwoServices.java
> ```java src=TwoServices#service
> static class BikeService {
> 
>     synchronized boolean takeWithThis(Bike bike) {      // 이 서비스 객체를 잠가요
>         return checkAndTake(bike);
>     }
>     boolean takeWithBike(Bike bike) {
>         synchronized (bike) { return checkAndTake(bike); }   // 자전거를 잠가요
>     }
>     static synchronized boolean takeWithClass(Bike bike, CyclicBarrier gate) {
>         return checkAndTake(bike, gate);                // 클래스 하나를 잠가요
>     }
> ```
> ```text out=java/TwoServices
> 서비스 객체 하나, this를 잠금:   1명 성공
> 서비스 객체 둘, this를 잠금:     2명 성공
> 서비스 객체 둘, 자전거를 잠금:   1명 성공
> 서비스 객체 둘, 클래스를 잠금:   1명 성공
> 한쪽은 this, 한쪽은 자전거:      2명 성공
> ```

**정확히 말하면** Spring의 `@Service`는 보통 하나만 만들어지니 `synchronized` 메서드도 한 서버 안에서는 동작해요. 하지만 서버를 두 대로 늘리면 객체도 둘이 돼요. 그리고 `@Transactional`과 함께 쓰면 락이 커밋보다 먼저 풀리는 문제도 생겨요([[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-16|16장]]). `synchronized`는 **한 프로그램의 메모리에 있는 자료**에만 믿고 쓰세요.

> [!note]- 더 깊이: 잠그면 안 되는 객체
> - **문자열과 `Integer`**: JVM이 같은 객체를 돌려 쓰기 때문에, 전혀 상관없는 코드와 자물쇠를 나눠 쓸 수 있어요.
> - **바뀔 수 있는 필드**: `synchronized (list)` 뒤에 `list = new ArrayList<>()`를 하면, 다음 스레드는 다른 객체를 잠가요. 락으로 쓸 객체는 `private final Object lock = new Object()`처럼 고정해요.
> - **DB에서 꺼낸 엔티티**: 요청마다 새 객체가 만들어져요. 같은 자전거라도 서로 다른 자물쇠예요.

### 자물쇠를 크게 만들면 안전하지만 줄이 길어져요

![[cc-06-4_자물쇠의_크기.svg]]

`static synchronized`로 모두 한 자물쇠를 쓰면 틀리기는 어려워요. 대신 상관없는 자전거끼리도 기다려요. 자물쇠의 크기는 [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-02|02장]]에서처럼 **규칙이 건드리는 자료**에 맞춰요. 규칙이 자전거 한 대의 이야기면 자전거마다, 대여소 전체의 이야기면 대여소마다예요.

락을 쥐고 있는 시간도 중요해요. 외부 API 호출, 파일 쓰기, 메일 발송은 **락 밖으로** 빼요. 상대가 느려지면 락을 기다리는 모든 요청이 함께 느려져요.

> [!quote]- 코드와 실행 기록 원본: LockScope.java
> ```java src=LockScope#scope
> static void takeWithOneLock(Bike bike) throws Exception {
>     synchronized (ALL) { work(bike); }       // 모든 자전거가 자물쇠 하나
> }
> static void takeWithBikeLock(Bike bike) throws Exception {
>     synchronized (bike) { work(bike); }      // 자전거마다 자물쇠 하나
> }
> ```
> ```text out=java/LockScope
> 자전거 4대, 락 안에서 하는 일 100ms
> 자물쇠 하나로 모두:   약 400ms
> 자전거마다 자물쇠:    약 100ms
> ```

### 이미 가진 락은 다시 걸 수 있어요

`synchronized` 메서드가 같은 객체의 다른 `synchronized` 메서드를 불러도 멈추지 않아요. JVM이 "누가 몇 번 걸었는지"를 세기 때문이에요. 이것을 **재진입**(reentrancy)이라고 해요. 건 만큼 풀려야 다른 스레드가 들어와요.

**정확히 말하면** 재진입은 편리하지만 함정도 돼요. 규칙이 **잠깐 깨진 중간 상태**에서 같은 객체의 메서드를 부르면, 락이 막아 주지 않아서 깨진 상태를 그대로 봐요. 락은 남을 막지, 나를 막지 않아요.

### 기다림에 한도가 필요하면 ReentrantLock을 써요

`synchronized`는 기다리기 시작하면 그만둘 방법이 없어요. `ReentrantLock`은 시간 한도를 정하거나, 밖에서 멈추라고 할 수 있어요.

![[cc-06-5_락을_다루는_책임.svg]]

**코드: 200ms만 기다리고, 얻었으면 반드시 돌려주기**

```java src=LockTools#tryLock
static boolean takeWithin(ReentrantLock lock, long millis)
        throws InterruptedException {
    if (!lock.tryLock(millis, MILLISECONDS)) return false;   // 못 얻으면 포기
    try {
        return true;                    // 여기서 자전거를 바꿔요
    } finally {
        lock.unlock();                  // 예외가 나도 반드시 돌려줘요
    }
}
```

`lock()`이나 `tryLock()`에 **성공한 다음 줄에서** `try`를 시작해요. `lock()`을 `try` 안에 넣으면, 락을 못 얻고 예외가 났는데도 `finally`가 `unlock()`을 불러 다른 예외로 바뀌어요.

실험에서 `finally`를 빠뜨린 스레드는 **끝난 뒤에도** 락을 쥐고 있었어요. 스레드가 죽어도 `ReentrantLock`은 저절로 풀리지 않아요. 다른 스레드의 `tryLock`은 계속 `false`예요.

**정확히 말하면** 시간이 다 된 것은 "자리가 없다"가 아니라 **"모르겠다"** 예요. 자전거가 이미 나갔는지, 앞사람이 느린 건지 알 수 없어요. 사용자에게 "대여된 자전거예요"가 아니라 "잠시 후 다시 시도해 주세요"라고 답해야 해요.

> [!quote]- 코드와 실행 기록 원본: LockTools.java
> ```java src=LockTools#noFinally
> static void careless(ReentrantLock lock) {
>     lock.lock();
>     if (true) throw new IllegalStateException("승인 기록 실패");
>     lock.unlock();                      // 여기까지 오지 못해요
> }
> ```
> ```java src=LockTools#reentrant
> static synchronized int outer() { return inner() + 1; }   // 이미 가진 락이라
> static synchronized int inner() { return 1; }              // 또 들어갈 수 있어요
> ```
> ```text out=java/LockTools
> [재진입] outer() = 2
> [시간 한도] 락을 500ms 동안 쥔 스레드가 있을 때
>    200ms만 기다림: false (200ms대)
>    1000ms까지 기다림: true
> [인터럽트] 락을 기다리는 스레드에 interrupt()를 보냈을 때
>    synchronized:      계속 기다려요 (BLOCKED)
>    lockInterruptibly: 바로 그만뒀어요
> [finally 없음] 예외가 난 스레드가 끝난 뒤
>    예외: 승인 기록 실패
>    스레드는 TERMINATED, 락은 아직 잠김=true, 다른 스레드의 tryLock=false
> ```

### 락을 둘 이상 걸면 순서도 정해야 해요

자전거 두 대를 맞바꾸려면 자물쇠 두 개가 필요해요. 한 사람은 B17부터, 다른 사람은 B18부터 걸면 서로를 영원히 기다릴 수 있어요. 모두가 **같은 순서**로 걸면 돼요. 그 그림과 실험은 [[CC-2부_Java_메모리_모델과_동기화#^cc-07|07장]]에 있어요.

### 무엇을 고를까요

| 보호 카드 | 자전거 객체에 `synchronized` |
|---|---|
| 무엇을 지키나 | 그 객체를 잠근 코드 사이에서, 여러 줄이 한 덩어리로 보이는 것 |
| 어디까지 지키나 | 같은 프로그램, 같은 객체, **약속을 지키는 코드**끼리만 |
| 언제 결정되나 | 락 안에서 읽은 값으로 판단한 순간 |
| 지면 어떻게 하나 | 앞사람이 끝날 때까지 기다렸다가 새 값을 읽어요 |
| 남는 위험 | 한도 없는 기다림, 락 밖에서 읽는 코드, 서버가 여러 대일 때 |

**상황별로 고르기**

| 필요한 것 | 고를 것 | 대가 |
|---|---|---|
| 짧은 구간을 한 사람씩 | `synchronized` | 기다림을 그만둘 수 없어요 |
| 시간 한도, 중단, 순서 보장 | `ReentrantLock` | `finally`를 직접 책임져요 |
| 읽기는 많고 쓰기는 드물어요 | 바뀌지 않는 객체 + `volatile`([[CC-2부_Java_메모리_모델과_동기화#^cc-04\|04장]]) | 쓸 때마다 새로 만들어요 |
| 값 하나만 지켜요 | 원자적 연산([[CC-2부_Java_메모리_모델과_동기화#^cc-05\|05장]]) | 여러 값에는 못 써요 |
| 서버가 여러 대예요 | DB의 조건과 잠금([[CC-4부_데이터베이스가_보장하는_범위#^cc-12\|12장]], [[CC-4부_데이터베이스가_보장하는_범위#^cc-14\|14장]]) | DB까지 다녀와야 해요 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 자전거 번호(`String`)만 받는 메서드에서 자전거마다 락을 걸고 싶어요. `synchronized (bikeId.intern())`과 `ConcurrentHashMap`에 락 객체를 보관하는 방법을 비교하고, 각각의 문제를 적어 보세요. [[CC_연습문제#^ex-06|연습문제 06]] · [[CC_연습문제_해설#^sol-06|해설 06]]

**면접 질문**: "`synchronized` 메서드는 무엇을 잠그나요?" [[CC_면접_질문#^iv-06|면접 질문 06]]
- 꼬리 질문: `static synchronized`와 `synchronized` 메서드를 함께 쓰면 서로 막아 주나요?
- 꼬리 질문: `ReentrantLock`을 쓰는 이유는 무엇인가요?

**핵심 세 문장**
1. 락은 객체에 걸리므로, 같은 자료를 만지는 모든 코드가 같은 객체를 잠가야 해요.
2. 읽기부터 쓰기까지 락 안에 있어야 기다린 다음 새 값으로 판단해요.
3. `ReentrantLock`은 한도와 중단을 주는 대신, 푸는 책임을 우리에게 넘겨요.

**다음 장으로 넘어갈 기준**: 코드를 보고 잠기는 객체를 가리킬 수 있으면 돼요. 그런데 모두 줄을 섰는데 앞사람이 영영 끝나지 않으면요? 다음 장에서는 기다림이 풀리지 않는 모습들을 구별해요.

### 출처

- 모니터와 재진입: [JLS 21 17.1절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.1) · 메서드가 잠그는 객체: [8.4.3.6절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-8.html#jls-8.4.3.6)
- `finally`로 푸는 권장 모양, 한도와 중단: [Java 21 ReentrantLock](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/locks/ReentrantLock.html)
- 직접 실행(단일 JVM): `TwoServices`, `LockScope`, `LockTools`

---

## 07장. 기다리면 언젠가 진행할 수 있을까? ^cc-07

### 먼저 답부터

**아니에요. 서로가 쥔 것을 기다리면 영원히 멈춰요. 그래서 기다림에는 조건, 순서, 시간 한도를 붙여야 해요.**

![[cc-07-1_서로_기다리는_고리.svg]]

- 깨어났다고 조건이 맞은 것은 아니에요. **다시 확인**해요.
- 여러 개를 잠글 때는 모두가 **같은 순서**로 잠가요.
- 원인을 다 못 막아도 **한도와 중단**이 있으면 빠져나올 수 있어요.

### 어떤 일이 있었나요

> 서버가 응답하지 않는데 CPU 사용률은 0%에 가까워요. 오류 로그도 없어요. 다시 켜면 괜찮다가 며칠 뒤 또 멈춰요. 아무 일도 안 하는 서버에서 무슨 일이 벌어진 걸까요?

이 장을 마치면 멈춘 스레드를 보고 누가 누구를 기다리는지 그리고, 풀어낼 방법을 고를 수 있어요. [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-03|03장]]에서 본 "좋은 일이 언젠가 생긴다"(진행성)가 깨진 모습들이에요.

### 기다렸다면, 깨어난 뒤 다시 확인해요

자전거가 없으면 반납될 때까지 기다리는 코드를 만들어요. `wait()`는 락을 **내려놓고** 잠들고, `notifyAll()`은 잠든 스레드를 모두 깨워요.

#### 실행 직전: 한 대가 반납되면 몇 명이 가져갈까요?

자전거 0대에서 A와 B가 기다려요. 한 대가 반납되고 `notifyAll()`이 둘을 깨워요. 깨어난 뒤 바로 가져가면 어떻게 될까요?

#### 실행 직후: 없는 자전거를 가져가서 -1대가 돼요

![[cc-07-2_깨어난_뒤_다시_보기.svg]]

깨어난 두 스레드는 락을 다시 얻어야 움직여요. 그래서 한 명씩 나오는데, B가 나올 때는 A가 이미 가져간 뒤예요. 고치는 데는 단어 하나면 돼요.

| 확인하는 방법 | 가져간 사람 | 남은 자전거 | 계속 기다리는 사람 |
|---|---:|---:|---:|
| `if (bikes == 0) wait();` | 2명 | **-1대** | 0명 |
| `while (bikes == 0) wait();` | 1명 | 0대 | 1명 |

**정확히 말하면** 아무도 깨우지 않았는데 깨어나는 일도 허용돼요. 이것을 **가짜 깨어남**(spurious wakeup)이라고 하고, Java 문서도 `while`로 다시 확인하라고 권해요. 그리고 `notify()`는 하나만 깨우는데 **누구를 깨울지 정할 수 없어요.** 기다리는 이유가 여러 가지면 엉뚱한 스레드를 깨우고 끝날 수 있으니 `notifyAll()`을 기본으로 써요.

> [!quote]- 코드와 실행 기록 원본: WaitForBike.java
> ```java src=WaitForBike#station
> static class Station {
>     private int bikes = 0;
> 
>     synchronized void giveBack() { bikes++; notifyAll(); }
> 
>     synchronized int takeWithIf() throws InterruptedException {
>         if (bikes == 0) wait();         // 깨어나면 있다고 믿어요
>         return --bikes;
>     }
>     synchronized int takeWithWhile() throws InterruptedException {
>         while (bikes == 0) wait();      // 깨어나면 다시 봐요
>         return --bikes;
>     }
> ```
> ```text out=java/WaitForBike
> if로 확인:    가져간 사람 2명, 남은 자전거 -1대, 아직 기다리는 사람 0명
> while로 확인: 가져간 사람 1명, 남은 자전거 0대, 아직 기다리는 사람 1명
> 300ms 한도:   Optional.empty, 걸린 시간 약 300ms
> ```

> [!note]- 더 깊이: Condition은 기다리는 이유마다 방을 나눠요
> `ReentrantLock`의 `newCondition()`을 쓰면 "자전거를 기다리는 방"과 "빈 거치대를 기다리는 방"을 따로 만들 수 있어요. 필요한 방의 사람만 `signal()`로 깨우니 헛되이 깨는 일이 줄어요. 다시 확인하는 `while`은 여기서도 필요해요.

### 기다림에는 남은 시간을 붙여요

**코드: 정한 시각까지만 기다리기**

```java src=WaitForBike#deadline
long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
while (bikes == 0) {
    long left = deadline - System.nanoTime();
    if (left <= 0) return Optional.empty();         // 시간이 다 됐어요
    TimeUnit.NANOSECONDS.timedWait(this, left);     // 남은 만큼만 기다려요
}
return Optional.of(--bikes);
```

깨어날 때마다 처음 한도를 다시 주면 끝없이 늘어나요. 그래서 **끝낼 시각**을 먼저 정하고 남은 만큼만 기다려요. 시각은 `System.nanoTime()`으로 재요. 컴퓨터의 시계(`currentTimeMillis`)는 맞춰지면서 앞뒤로 움직일 수 있어요([[CC-7부_여러_인스턴스와_분산_환경#^cc-25|25장]]).

`InterruptedException`은 "이제 그만 기다려 주세요"라는 부탁이에요. 잡고 무시하면 서버를 끌 때 스레드가 안 끝나요. 위로 던지거나, 던질 수 없으면 `Thread.currentThread().interrupt()`로 표시를 되살려요.

### 순서가 엇갈리면 고리가 생겨요

두 요청이 자전거 B17과 B18을 맞바꾸려고 해요. A는 B17부터, B는 B18부터 잠갔어요. 첫 화면의 그림이 그 상태예요. 누가 누구를 기다리는지 그린 것을 **대기 그래프**(wait-for graph)라고 하고, 화살표가 **고리**를 이루면 **교착**(deadlock, 데드락)이에요.

실제로 만들어서 JVM에게 물어봤어요.

**출력: JVM이 찾아낸 고리와, 풀어 준 방법**

```text out=java/SwapBikes
[받은 순서대로 잠금] JVM이 찾은 교착
   요청A가 기다리는 락의 주인: 요청B
   요청B가 기다리는 락의 주인: 요청A
   요청A를 중단한 뒤: A TERMINATED, B TERMINATED, 중단된 작업 1건
[이름 순서로 잠금] 엇갈린 요청 200,000건 완료, 교착 없음
```

교착은 저절로 풀리지 않아요. 여기서는 `lockInterruptibly`로 기다리던 A를 중단했더니, A가 쥐고 있던 B17을 놓아서 B가 끝났어요. `synchronized`였다면 서버를 끄는 수밖에 없어요.

![[cc-07-3_같은_순서로_잠그기.svg]]

가장 좋은 해결은 고리가 생길 수 없게 하는 거예요. **누가 부르든 번호가 작은 것부터** 잠그면, 기다리는 쪽은 아무것도 쥐지 않은 채 기다려요. 엇갈린 요청 20만 건이 모두 끝났어요.

**코드: 받은 순서가 아니라 이름 순서로 잠그기**

```java src=SwapBikes#ordered
/** 누가 불러도 이름이 앞선 자전거부터 잠가요. */
static void swapOrdered(Bike x, Bike y) throws InterruptedException {
    Bike first = x.id().compareTo(y.id()) < 0 ? x : y;
    Bike second = first == x ? y : x;
    first.lock().lockInterruptibly();
    try {
        second.lock().lockInterruptibly();
        try { /* 두 자전거를 바꿔요 */ } finally { second.lock().unlock(); }
    } finally { first.lock().unlock(); }
}
```

**정확히 말하면** 교착에는 네 조건이 모두 필요해요. 한 명씩만 쓸 수 있고, 하나를 쥔 채 다른 것을 기다리고, 뺏을 수 없고, 기다림이 고리를 이뤄야 해요. 하나만 없애면 돼요. 잠그는 순서를 통일하면 고리가, `tryLock` 한도를 두면 "쥔 채 기다리기"가 사라져요. DB도 똑같은 고리가 생기는데, DB는 고리를 찾아 한쪽을 중단시켜 줘요([[CC-4부_데이터베이스가_보장하는_범위#^cc-14|14장]]).

> [!quote]- 코드 원본: SwapBikes.java에서 교착을 만드는 부분
> ```java src=SwapBikes#naive
> /** 받은 순서대로 잠가요. */
> static void swapNaive(Bike first, Bike second, CyclicBarrier gate)
>         throws Exception {
>     first.lock().lockInterruptibly();
>     try {
>         gate.await(1, TimeUnit.SECONDS);        // 둘 다 하나씩 쥐었어요
>         second.lock().lockInterruptibly();      // 상대가 쥔 것을 기다려요
>         try { /* 두 자전거를 바꿔요 */ } finally { second.lock().unlock(); }
>     } finally { first.lock().unlock(); }
> }
> ```

### 바쁘게 움직이는데 끝나지 않기도 해요

![[cc-07-4_양보만_하는_둘.svg]]

`tryLock`에 실패하면 쥔 것을 놓고 다시 하면 돼요. 그런데 둘이 똑같은 박자로 물러났다 다가오면 계속 부딪혀요. 좁은 복도에서 같은 쪽으로 비키는 두 사람과 같아요. 이것을 **라이브락**(livelock)이라고 해요. 쉬는 길이를 **무작위로** 바꾸면 풀려요. 같은 원리가 재시도의 간격에도 쓰여요([[CC-6부_API와_한_번의_업무_효과#^cc-23|23장]]).

순서 모형으로 세어 보면, 똑같이 쉴 때는 1만 박자가 지나도 안 끝났고 무작위로 쉬면 1,000번 모두 끝났어요(평균 3.4박자, 길 때 15박자).

| 모습 | 스레드는 | CPU | 풀리나요? | 먼저 볼 것 |
|---|---|---|---|---|
| **교착** | 서로를 기다리며 멈춤 | 거의 안 씀 | 안 풀려요 | 스레드 덤프의 "Found one Java-level deadlock" |
| **라이브락** | 물러났다 다시 하기를 반복 | 많이 씀 | 우연히 풀릴 수 있어요 | 재시도 횟수는 느는데 완료는 그대로 |
| **기아**(starvation) | 한 스레드만 계속 밀림 | 남들은 정상 | 몰림이 끝나면 풀려요 | 가장 오래 기다린 시간 |
| 그냥 느림 | 긴 일을 하는 앞사람을 기다림 | 경우마다 달라요 | 풀려요 | 락을 쥔 시간, 락 안의 외부 호출 |

> [!quote]- 코드와 실행 기록 원본: GiveWay.java
> ```java src=GiveWay#model
> /** 박자마다 둘이 움직여요. 부딪히면 정해진 박자만큼 쉬어요. 끝난 박자를 돌려줘요. */
> static int ticks(IntSupplier waitA, IntSupplier waitB, int limit) {
>     int restA = 0, restB = 0;
>     for (int tick = 1; tick <= limit; tick++) {
>         boolean a = restA == 0, b = restB == 0;       // 이번 박자에 시도하나
>         if (a != b) return tick;  // 혼자 시도하면 둘 다 잡고 끝나요
>         if (a) {                                      // 부딪혀서 양보
>             restA = waitA.getAsInt();
>             restB = waitB.getAsInt();
>         } else { restA--; restB--; }
>     }
>     return -1;
> }
> ```
> ```text out=java/GiveWay
> [양보] 둘 다 1박자씩 쉬면: 10,000박자가 지나도 끝나지 않음
> [양보] 0~3박자를 무작위로 쉬면: 1,000번 모두 끝남, 평균 3.4박자, 가장 길 때 15박자
> [차례] 보통 락, 0.3초: 모두 4,507,712번, 가장 적게 얻은 스레드 21%, 가장 많이 얻은 스레드 30%
> [차례] 공정한 락, 0.3초: 모두 19,630번, 가장 적게 얻은 스레드 23%, 가장 많이 얻은 스레드 27%
> ```

> [!note]- 직접 해 보기: 멈춘 서버에서 스레드 덤프 뜨기
> ```bash
> jps                      # 실행 중인 자바 프로그램의 번호를 찾아요
> jcmd 12345 Thread.print  # 12345를 그 번호로 바꾸세요. 모든 스레드가 무엇을 하는지 보여줘요
> ```
> 맨 아래에 "Found one Java-level deadlock"이 있으면 누가 어떤 락을 기다리는지 이름까지 나와요. 5초 간격으로 세 번 떠서 **같은 자리에 계속 있는 스레드**를 찾으세요.

### 온 순서를 지키는 락은 느려요

기아가 걱정되면 `new ReentrantLock(true)`로 오래 기다린 스레드를 먼저 들여보낼 수 있어요. 네 스레드가 0.3초 동안 락을 몇 번 얻었는지 세었어요.

| 락 | 모두 얻은 횟수 | 가장 적게 얻은 스레드의 몫 |
|---|---:|---:|
| 보통 | 4백만 번 남짓 | 20%대 |
| 공정한 락 | 2만 번쯤 | 20%대 |

**약 200배 느려졌는데 몫은 비슷했어요.** 이 실험에서는 애초에 아무도 굶지 않았기 때문이에요. 공정성은 "굶는 스레드가 있다"는 증거가 나온 다음에 켜요. 락을 쥐는 시간을 줄이는 편이 거의 언제나 먼저예요.

**정확히 말하면** 공정한 락도 운영체제가 스레드를 공평하게 실행해 준다는 약속은 아니에요. 한도 없는 `tryLock()`은 공정한 락에서도 줄을 무시하고 들어가요.

### 세마포어, 래치, 배리어는 세는 것이 달라요

![[cc-07-5_세마포어_래치_배리어.svg]]

| 도구 | 쓰는 곳 | 조심할 것 |
|---|---|---|
| **세마포어**(`Semaphore`) | 외부 API를 동시에 3개까지만 부르기 | 얻지 않고 `release()`해도 허가가 **늘어나요.** 얻은 다음에만 `finally`에서 돌려줘요 |
| **래치**(`CountDownLatch`) | 작업 10개가 다 끝나면 다음으로 | 한 번 쓰면 끝이에요. 일이 실패해도 `finally`에서 세어야 안 멈춰요 |
| **배리어**(`CyclicBarrier`) | 시험에서 두 스레드를 동시에 출발시키기 | 한 명이 안 오면 모두 예외를 받고, 배리어가 망가진 상태가 돼요 |

**정확히 말하면** 세마포어 1장은 락과 비슷해 보이지만 **주인이 없어요.** 다른 스레드가 풀 수도 있고, 같은 스레드가 다시 걸면 스스로 막혀요. 자료를 지킬 때는 락을, 수를 제한할 때는 세마포어를 쓰세요.

> [!quote]- 코드와 실행 기록 원본: Gates.java
> ```java src=Gates#extra
> var gate = new Semaphore(1);
> gate.release();                       // 얻지 않은 쪽이 돌려줬어요
> System.out.println("얻지 않고 release: 허가가 "
>         + gate.availablePermits() + "장으로 늘어요");
> ```
> ```text out=java/Gates
> 세마포어(3): 작업 20개, 동시에 들어간 가장 많은 수 3
> 얻지 않고 release: 허가가 2장으로 늘어요
> 래치(2): 세 번 내려도 0, 다시 2로 돌릴 방법은 없어요
> 배리어(2): 둘이 만날 때마다 다시 써서 3번 열림
> 배리어에 혼자 오면: TimeoutException, 망가짐=true
> ```

### 무엇을 고를까요

| 보호 카드 | 이름 순서로 두 락 걸기 |
|---|---|
| 무엇을 지키나 | 두 자전거를 함께 바꾸는 일, 그리고 끝나는 것 |
| 어디까지 지키나 | 이 순서를 지키는 모든 코드. 하나라도 거꾸로 걸면 깨져요 |
| 언제 결정되나 | 두 락을 모두 얻은 뒤 |
| 지면 어떻게 하나 | 첫 락에서 기다려요. 한도를 넘기면 아무것도 안 바꾸고 포기해요 |
| 남는 위험 | 락 안에서 남의 코드를 부르면 그쪽의 락까지 순서에 끼어들어요 |

**상황별로 고르기**

| 막고 싶은 것 | 고를 것 | 언제 부족해지나 |
|---|---|---|
| 여러 락의 교착 | 순서 통일 | 어떤 락을 걸지 미리 모를 때 |
| 순서를 정할 수 없어요 | `tryLock` 한도 + 무작위로 쉬기 | 부딪힘이 잦으면 재시도만 늘어요 |
| 조건을 기다려야 해요 | `BlockingQueue` | 조건이 "비었나, 찼나"보다 복잡할 때 `Condition` |
| 락 자체가 부담이에요 | 한 스레드가 도맡고 나머지는 부탁하기([[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-08\|08장]]) | 그 스레드가 병목이 될 때 |

직접 `wait`를 쓰는 일은 드물어요. `BlockingQueue`, `Semaphore`, `CompletableFuture`에 이미 옳게 들어 있어요. 원리를 아는 까닭은 **멈춘 서버를 읽기 위해서**예요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: 락이 A, B, C 셋이고 요청이 셋이에요. 첫째는 A→B, 둘째는 B→C, 셋째는 C→A 순서로 걸어요. 교착이 되는 대기 그래프를 그리고, 바꿀 요청을 **하나만** 골라 고리를 없애 보세요. [[CC_연습문제#^ex-07|연습문제 07]] · [[CC_연습문제_해설#^sol-07|해설 07]]

**면접 질문**: "교착 상태는 왜 생기고, 어떻게 막나요?" [[CC_면접_질문#^iv-07|면접 질문 07]]
- 꼬리 질문: 서버가 멈췄는데 CPU가 0%예요. 무엇부터 보나요?
- 꼬리 질문: `wait()`를 왜 `if`가 아니라 `while` 안에 쓰나요?

**핵심 세 문장**
1. 깨어남은 조건이 맞았다는 뜻이 아니므로, 락을 다시 얻은 뒤 조건을 또 확인해요.
2. 교착은 기다림의 고리이고, 모두가 같은 순서로 잠그면 고리가 생기지 않아요.
3. 한도와 중단이 없는 기다림은 장애가 됐을 때 빠져나올 길이 없어요.

**다음 장으로 넘어갈 기준**: 스레드 덤프를 보고 대기 그래프를 그릴 수 있으면 돼요. 지금까지는 스레드가 둘이었어요. 실제 서버에는 수백 개가 있고, 자료구조와 풀을 함께 써요. 3부에서는 안전하다는 자료구조를 썼는데도 틀리는 코드부터 봐요.

### 출처

- 가짜 깨어남, `while`로 확인하기, 아무나 깨우는 `notify`: [Java 21 Object.wait, notify](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/Object.html)
- 공정한 락의 처리량과 `tryLock`의 새치기: [Java 21 ReentrantLock](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/locks/ReentrantLock.html)
- 얻지 않고도 돌려줄 수 있는 허가: [Java 21 Semaphore](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/Semaphore.html) · 한 번만 쓰는 래치: [CountDownLatch](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CountDownLatch.html)
- 직접 실행(단일 JVM): `WaitForBike`, `SwapBikes`, `Gates`, `GiveWay`의 공정성 측정(0.3초, 코어 4개). `GiveWay`의 양보 부분은 순서 모형이에요

---

이전: [[CC-1부_눈으로_이해하는_경쟁과_정합성|1부]] · [[CC_학습_로드맵|학습 로드맵]] · 다음: [[CC-3부_스레드가_늘어날_때_생기는_실제_문제|3부]]
