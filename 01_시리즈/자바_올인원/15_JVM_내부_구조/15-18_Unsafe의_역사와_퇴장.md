---
id: "15-18"
title: Unsafe의 역사와 퇴장
part: "[[15-00_JVM_내부_구조_지도]]"
level: 4
since: "1.4"
checked_jdk: 25
status: review
prereq: ["[[15-17_Foreign_Function_&_Memory_API]]", "[[14-10_원자적_연산과_CAS]]", "[[15-14_객체의_메모리_레이아웃]]"]
aliases: [Unsafe, sun.misc.Unsafe, jdk.internal.misc.Unsafe, theUnsafe, allocateInstance, objectFieldOffset, compareAndSwapInt, allocateMemory, freeMemory, VarHandle, jdk.unsupported, JEP 260, JEP 193, JEP 471, JEP 498, sun-misc-unsafe-memory-access, terminally deprecated, 무결성, integrity by default]
tags: [java/jvm, level/4]
---

# 15-18. Unsafe의 역사와 퇴장 — 20년 쓰인 뒷문이 닫히기까지

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 객체 헤더를 읽고(15-14) 필드 오프셋을 볼 때 `sun.misc.Unsafe`를 "관찰용"으로 잠깐 썼어요. JNI(15-16)와 FFM(15-17)으로 JVM 밖의 메모리를 다루는 법도 봤어요.
> **이 노트**에서는 그 `Unsafe`가 무엇이었고 왜 사라지는지 봐요. 실험해 보니 `Unsafe`로 **생성자 없이** 객체를 만들 수 있었고(필드 초기값도 안 들어갔어요), 필드를 오프셋 숫자로 직접 읽고 썼고, 힙 밖 메모리를 범위 검사 없이 읽었고, 해제한 메모리도 막는 장치 없이 읽혔어요. 자바 25에서 공개 메서드 87개 중 83개가 "제거 예정"이었고, 처음 쓰면 경고가, `deny`로 두면 예외가 났어요. 같은 일을 하는 `VarHandle`과 FFM은 속도가 거의 같았어요.
> **다음**은 15장을 마치고 16장 메모리와 GC예요: [[16-01_메모리_관리의_기초|16-01 메모리 관리의 기초]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🔥 Lv4

## 1. 한 문장으로, 그리고 비유

> **`sun.misc.Unsafe`는 JDK 내부용으로 만든, 자바의 안전 규칙(생성자, 범위 검사, 타입 검사, GC 관리)을 건너뛰는 저수준 기능 모음이에요. 라이브러리들이 성능을 위해 20년 가까이 빌려 썼지만, 자바 9의 `VarHandle`과 22의 FFM이 안전한 대체품이 되면서 자바 23부터 단계적으로 제거되고 있어요.**

> [!tip] 🏭 자바 공장 비유 — 정비 기사 전용 만능 열쇠
> 공장에는 정비 기사(JDK 내부 코드)만 쓰라고 만든 **만능 열쇠**(`Unsafe`)가 있었어요. 이 열쇠로는 조립 절차(생성자)를 건너뛰고 빈 껍데기 물건을 바로 꺼낼 수 있고, 물건의 몇 번째 칸(오프셋)이든 바로 열 수 있고, 공장 밖 임대 창고(힙 밖 메모리)도 경비 없이 드나들 수 있었어요.
> 너무 편해서 외부 업체들(라이브러리)이 몰래 복사해 쓰기 시작했고, 공장은 수십 년 동안 그 열쇠를 함부로 바꿀 수 없게 됐어요. 그래서 공장은 **안전한 전용 도구**를 하나씩 만들었어요. 칸을 여는 도구(`VarHandle`), 임대 창고 출입증(FFM의 `MemorySegment`). 도구가 갖춰지자 "만능 열쇠는 곧 폐기합니다"라는 공고(경고)를 붙였어요.
>
> **비유가 깨지는 지점**: 진짜 만능 열쇠를 없애면 문이 안 열려 곤란할 뿐이지만, `Unsafe`를 쓰는 코드는 이미 수많은 라이브러리 깊숙이 있어서 **내가 직접 쓰지 않아도** 영향을 받아요(🔥). 그리고 이 열쇠는 잘못 쓰면 문만 망가지는 게 아니라 공장(JVM) 전체가 멈춰요.

## 2. `Unsafe`가 하던 일

`Unsafe`는 원래 JDK 내부(NIO, `java.util.concurrent`, 리플렉션)를 위해 만들었어요. `Unsafe.getUnsafe()`는 JDK 코드가 아니면 쓰지 못하게 막혀 있었지만, 라이브러리들은 리플렉션으로 `theUnsafe`라는 `private static` 필드를 꺼내 썼어요. 그 방식으로 네 가지를 해 봤어요(실습 ①, `--sun-misc-unsafe-memory-access=allow`).

```java
Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); f.setAccessible(true);
sun.misc.Unsafe u = (sun.misc.Unsafe) f.get(null);
```

```
allocateInstance(Account.class) — 생성자 없이 객체 만들기
  → owner=null balance=0  (필드 초기값도 안 들어감)
objectFieldOffset(balance)=12 → putInt로 1000 쓰기 → balance=1000
compareAndSwapInt(1000→900) true · 다시(1000→800) false → balance=900
allocateMemory(16) → 0x7fdb6c0f86b0 · getLong = 42, 7
범위 밖 getLong(addr+16) → 예외 없음(어떤 값이든 읽힘)
freeMemory 뒤에도 getLong(addr) 호출 가능 — 해제된 메모리를 읽어도 막는 장치 없음
```

| 기능 | 무엇을 건너뛰나 | 누가 썼나 |
|---|---|---|
| `allocateInstance` | 생성자(15-15의 ⑥단계)와 필드 초기값 | 직렬화·목(mock) 라이브러리 |
| `objectFieldOffset` + `getInt`/`putInt` | 접근 제한, 타입 검사 — 오프셋(15-14) 숫자로 직접 | 직렬화, 고성능 자료구조 |
| `compareAndSwapInt` 등 | — (원자적 연산 그 자체) | `java.util.concurrent`(자바 5), 락 없는 큐 |
| `allocateMemory`/`getLong`/`freeMemory` | 범위 검사, 수명 관리, GC | 네트워크 버퍼, 캐시, 빅데이터 엔진 |

`Account()` 생성자는 실행되지 않았고, `owner = "기본"`이라는 필드 초기값조차 안 들어가서 `null`이었어요. 15-15에서 본 `new`의 ①~⑤단계만 하고 ⑥(생성자)을 건너뛴 거예요. 힙 밖 메모리는 범위 밖을 읽어도, 해제한 뒤 읽어도 예외가 없었어요. 운이 나쁘면 엉뚱한 값, 더 나쁘면 JVM이 `SIGSEGV`로 죽어요(15-16).

이렇게 위험한데도 널리 쓰인 이유는 **대체품이 없었기** 때문이에요. 자바 8까지는 필드에 원자적 연산을 하려면 `AtomicXxxFieldUpdater`(리플렉션 기반이라 느렸음)뿐이었고, 힙 밖 메모리는 `ByteBuffer.allocateDirect`(최대 2 GiB, 해제를 GC에 맡김)뿐이었어요. 그래서 Netty, Cassandra, Hazelcast, Kryo, Disruptor 같은 고성능 라이브러리가 `Unsafe`에 기댔어요.

**핵심 정리** — `Unsafe` = JDK 내부용 저수준 기능, 라이브러리는 리플렉션으로 `theUnsafe`를 꺼내 씀. 실측: 생성자·초기값 없이 객체(`owner=null`), 오프셋으로 필드 쓰기, CAS, 범위·수명 검사 없는 힙 밖 메모리. 널리 쓰인 이유 = 대체품 부재.

## 3. 대체품이 생기기까지

2015년 무렵 오라클이 자바 9에서 내부 API를 감추면서 `Unsafe`도 막겠다고 하자, 커뮤니티가 크게 반발했어요. "자바 생태계의 절반이 `Unsafe` 위에 서 있다"는 거였어요. 그래서 자바 9(JEP 260)는 타협했어요.

- 대부분의 내부 API(`sun.*`, `com.sun.*` 내부)는 모듈 시스템으로 감춘다.
- 하지만 **대체품이 아직 없는 핵심 내부 API**(`sun.misc.Unsafe`, `sun.misc.Signal` 등)는 `jdk.unsupported` 모듈에 남겨 계속 쓸 수 있게 한다.
- JDK 자신은 새로 만든 `jdk.internal.misc.Unsafe`를 쓰고, 이건 바깥에 열지 않는다.

실습 ④에서 내부용을 꺼내려 하자 막혔어요.

```
IllegalAccessException: class UnsafeDemo cannot access class jdk.internal.misc.Unsafe (in module java.base)
  because module java.base does not export jdk.internal.misc to unnamed module @1f32e575
```

그리고 대체품을 하나씩 만들었어요.

| `Unsafe`로 하던 일 | 대체품 | 버전 |
|---|---|---|
| 필드·배열 원소의 원자적 연산, 메모리 순서 지정 | **`VarHandle`** | 9(JEP 193) |
| 실행 중 클래스 정의(`defineClass`, `defineAnonymousClass`) | `Lookup.defineClass`, 숨은 클래스 | 9, 15(15-10) |
| 힙 밖 메모리 할당·접근 | **FFM `MemorySegment`·`Arena`** | 22(JEP 454) |
| 스레드 멈추기(`park`) | `LockSupport` | 5 |

대체품이 갖춰지자 제거가 시작됐어요. 자바 23은 `Unsafe`의 메모리 접근 메서드를 **제거 예정**으로 표시했고(JEP 471, 컴파일 경고), 자바 24부터는 **실행 중 처음 쓸 때** 경고해요(JEP 498). 다음 단계는 기본으로 막고(예외), 그다음 지우는 거예요.

**핵심 정리** — 자바 9 JEP 260: 내부 API는 감추되 `sun.misc.Unsafe`는 `jdk.unsupported`에 임시로 남김, JDK는 `jdk.internal.misc.Unsafe`(외부 접근 불가). 대체품: `VarHandle`(9), 숨은 클래스(15), FFM(22). 제거: 23 제거 예정 표시 → 24 실행 중 경고 → 기본 차단 → 삭제.

## 4. 지금(자바 25) 쓰면 — 경고, 그리고 `deny`

아무 옵션 없이 `allocateMemory`를 처음 부르자 이런 경고가 나왔어요(실습 ②).

```
WARNING: A terminally deprecated method in sun.misc.Unsafe has been called
WARNING: sun.misc.Unsafe::allocateMemory has been called by UnsafeDemo (file:/…/out/)
WARNING: Please consider reporting this to the maintainers of class UnsafeDemo
WARNING: sun.misc.Unsafe::allocateMemory will be removed in a future release
putLong 결과 = 1
```

경고는 프로세스에서 **한 번**만, 처음 쓰는 곳을 알려 주고 동작은 그대로예요. `--sun-misc-unsafe-memory-access`로 바꿀 수 있어요.

| 값 | 동작 |
|---|---|
| `allow` | 경고 없이 허용(자바 23까지의 동작) |
| `warn` | 처음 쓸 때 한 번 경고(자바 24·25 기본) |
| `debug` | 쓸 때마다 경고와 스택 트레이스 — 어디서 쓰는지 찾을 때 |
| `deny` | 메모리 접근 메서드를 부르면 예외 |

`deny`로 두자 바로 막혔어요(실습 ③).

```
Exception in thread "main" java.lang.UnsupportedOperationException: allocateMemory
	at jdk.unsupported/sun.misc.Unsafe.beforeMemoryAccessSlow(Unsafe.java:1822)
```

`sun.misc.Unsafe`의 공개 메서드를 세어 보니(실습 ⑤) **87개 중 83개**가 `@Deprecated(forRemoval = true)`였어요. 남은 건 `allocateInstance`, `getUnsafe`, `pageSize`, `throwException` 넷뿐이에요. 앞의 셋 중 `allocateInstance`는 직렬화 라이브러리가 아직 기대는 기능이라 대체품 논의가 진행 중이에요.

> [!example]- 🔮 예측해 보기: 내 코드는 `Unsafe`를 한 줄도 안 쓰는데, 자바 25로 올리자 시작 로그에 위의 경고가 찍혔어요. `has been called by` 뒤에는 무엇이 적혀 있을까요? 경고를 없애려면 무엇을 해야 할까요? (클릭해서 정답 확인)
> **정답**: `Unsafe`를 부른 **라이브러리의 클래스**가 적혀 있어요(예: 어떤 네트워크·캐시·직렬화 라이브러리의 내부 클래스). 근본 해결은 그 라이브러리를 `Unsafe` 대신 `VarHandle`·FFM을 쓰는 버전으로 올리는 거예요.
> **해설**: 경고는 "누가 처음 불렀나"를 알려 주려고 호출자 클래스와 그 위치(JAR 경로)를 찍어요. 실습에서는 `called by UnsafeDemo (file:/…/out/)`였어요. 대부분의 유명 라이브러리는 이미 대체 구현이 있는 새 버전을 냈어요. 당장 올릴 수 없다면 `--sun-misc-unsafe-memory-access=allow`로 경고를 끌 수 있지만, 이건 문제를 미루는 것이고 기본값이 `deny`가 되는 날 같은 코드가 예외를 낼 거예요. `debug`로 한 번 돌려 **모든** 사용처를 찾아 두는 게 좋아요.

**핵심 정리** — 자바 24·25 기본 `warn`: 처음 쓸 때 한 번, 호출자 클래스와 JAR을 알려 줌. `deny`면 `UnsupportedOperationException`(실측). 87개 중 83개 제거 예정, 남은 넷: `allocateInstance`·`getUnsafe`·`pageSize`·`throwException`.

## 5. 대체품은 느릴까

"안전하면 느리겠지"가 `Unsafe`를 버리지 못한 이유였어요. 같은 JVM에서 재 봤어요(실습 ⑥, 5,000만 번).

```
원자적 더하기: Unsafe.getAndAddInt 4.50 ns · VarHandle.getAndAdd 4.47 ns · AtomicInteger 6.38 ns
힙 밖 long 100만 개 쓰고 읽기: Unsafe 753 µs · MemorySegment 740 µs
```

**똑같았어요.** `VarHandle`은 `static final`에 두면 JIT이 같은 CPU 원자 명령(x86의 `lock xadd`)으로 바꾸고(15-07), `MemorySegment`의 범위 검사는 반복문 밖으로 빠지거나 합쳐져서 거의 비용이 없어요. 대체품은 같은 속도에 **안전**(타입 검사, 범위 검사, 수명 검사)이 더해진 거예요. 그래서 JDK 팀이 "이제는 `Unsafe`를 쓸 이유가 없다"며 제거를 시작할 수 있었어요.

필드에 원자적 연산을 하는 `VarHandle` 사용법이에요(14-10).

```java
static final VarHandle BALANCE = MethodHandles.lookup().findVarHandle(Account.class, "balance", int.class);
BALANCE.compareAndSet(acc, 1000, 900);    // Unsafe.compareAndSwapInt(acc, offset, 1000, 900) 대신
BALANCE.getAndAdd(acc, 1);                // Unsafe.getAndAddInt 대신
```

오프셋 숫자 대신 **이름과 타입**으로 필드를 찾고, 접근 제한(`private`이면 그 클래스 안의 `Lookup`만)을 지켜요. 타입이 틀리면 오프셋 때처럼 엉뚱한 메모리를 쓰는 게 아니라 `WrongMethodTypeException`이 나요.

**핵심 정리** — 대체품도 같은 속도(실측 CAS 4.50 vs 4.47 ns, 힙 밖 753 vs 740 µs) + 안전. `VarHandle`은 이름·타입·접근 제한을 지키는 필드 핸들 — `static final`에 둘 것.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `sun.misc.Unsafe` = JDK 내부용 만능 열쇠, 라이브러리는 리플렉션으로 `theUnsafe`를 꺼내 씀
> 2. 생성자 없이 객체(`allocateInstance`), 오프셋으로 필드, CAS, 검사 없는 힙 밖 메모리
> 3. 자바 9 JEP 260: `jdk.unsupported`에 임시 존치, JDK 자신은 `jdk.internal.misc.Unsafe`
> 4. 대체품: `VarHandle`(9) · 숨은 클래스(15) · FFM(22)
> 5. 23 제거 예정(JEP 471) → 24 실행 중 경고(JEP 498) → 기본 차단 → 삭제
> 6. `--sun-misc-unsafe-memory-access=allow|warn|debug|deny`, 87개 중 83개 제거 예정
> 7. 대체품도 같은 속도 — 남은 건 이주뿐

## 7. ✅ 스스로 설명해 보기

- [ ] `Unsafe`로 할 수 있던 일 네 가지와 각각이 건너뛰는 안전장치를 말할 수 있다
- [ ] 자바 9에서 `Unsafe`를 바로 막지 못한 이유를 말할 수 있다
- [ ] `Unsafe`의 각 기능을 대체하는 API를 짝지을 수 있다
- [ ] 자바 25에서 `Unsafe` 경고를 만났을 때 원인을 찾고 해결하는 순서를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `Unsafe.allocateInstance`로 만든 객체는 생성자는 건너뛰지만 필드 초기값은 들어간다
> B. 자바 9 이후 `sun.misc.Unsafe`는 `jdk.unsupported` 모듈에 있어서 리플렉션으로 계속 쓸 수 있었다
> C. 자바 25에서 `Unsafe.allocateMemory`를 부르면 기본적으로 예외가 난다
> D. `VarHandle.compareAndSet`은 `Unsafe.compareAndSwapInt`보다 훨씬 느리다
> E. 자바 25의 `sun.misc.Unsafe` 공개 메서드는 대부분 제거 예정으로 표시돼 있다
> **정답**: B, E
> **해설**: 필드 초기값도 생성자 안에서 실행되는 코드라 함께 건너뛰어요(A, 실측 `owner=null`). 기본은 경고이고 예외는 `deny`일 때예요(C). 실측 4.47 vs 4.50 ns로 같았어요(D). 87개 중 83개였어요(E).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> import java.lang.invoke.*;
>
> public class Quiz {
>     static class Counter { volatile int n; }
>
>     static final VarHandle N;
>     static {
>         try { N = MethodHandles.lookup().findVarHandle(Counter.class, "n", int.class); }
>         catch (ReflectiveOperationException e) { throw new ExceptionInInitializerError(e); }
>     }
>
>     public static void main(String[] args) {
>         Counter c = new Counter();
>         boolean a = N.compareAndSet(c, 0, 10);
>         boolean b = N.compareAndSet(c, 0, 20);
>         int old = (int) N.getAndAdd(c, 5);
>         int witness = (int) N.compareAndExchange(c, 15, 1);
>         System.out.println(a + " " + b + " " + old + " " + witness + " " + c.n);
>     }
> }
> ```
> **정답**: `true false 10 15 1`
> **해설**: 처음 `n`은 0이라 `compareAndSet(0 → 10)`은 성공(`true`), 두 번째는 이미 10이라 실패(`false`)예요. `getAndAdd(5)`는 **더하기 전 값** 10을 돌려주고 `n`은 15가 돼요. `compareAndExchange(15 → 1)`은 성공 여부 대신 **비교에 쓴 실제 값**(witness) 15를 돌려주고 `n`을 1로 바꿔요. 실패했다면 그때의 실제 값을 돌려줘서, 재시도 반복문에서 값을 다시 읽지 않아도 돼요(14-10). 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> 15장 JVM 내부 구조를 마쳤어요. 이제 힙에 쌓인 객체를 누가, 언제, 어떻게 치우는지 봐요: [[16-01_메모리_관리의_기초|16-01 메모리 관리의 기초]]

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`sun.misc.Unsafe`가 경고를 내는 방법, JIT의 특별 취급, `allocateInstance`가 아직 남은 이유, 무결성 정책) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/15-18/` (`UnsafeDemo.java` — ① 네 기능, ② 경고, ③ `deny`, ④ 내부용 접근, ⑤ 메서드 수, ⑥ 대체품 비용, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/15-18
> javac -d out UnsafeDemo.java && java -Dstdout.encoding=UTF-8 -cp out UnsafeDemo
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> java --sun-misc-unsafe-memory-access=debug -cp out UnsafeDemo offheap     # 쓸 때마다 스택 트레이스
> ```
> **변형 과제**
> 1. 여러분 프로젝트를 `--sun-misc-unsafe-memory-access=debug`로 띄우고 테스트를 돌려, 어떤 라이브러리가 `Unsafe`를 쓰는지 목록을 만들어 보세요.
> 2. `VarHandle`로 배열 원소에 CAS를 해 보세요(`MethodHandles.arrayElementVarHandle(int[].class)`). 범위 밖 인덱스를 주면 무슨 일이 생기나요?
> 3. `VarHandle`의 `getOpaque`, `getAcquire`, `getVolatile`은 무엇이 다를까요(13-09의 메모리 모델)?

### 🔬 내부 동작

#### `sun.misc.Unsafe`가 경고를 내는 방법

자바 9 이후 `sun.misc.Unsafe`(`jdk.unsupported` 모듈)는 내부의 `jdk.internal.misc.Unsafe`에 일을 넘기는 얇은 껍데기예요. 자바 24부터 메모리 접근 메서드마다 맨 앞에 `beforeMemoryAccess()` 검사가 붙었어요. 기본(`warn`)이면 처음 한 번만 느린 경로(`beforeMemoryAccessSlow`)로 가서 호출자를 찾아 경고를 찍고, 이후로는 빠른 경로로 지나가요. `deny`면 그 느린 경로에서 `UnsupportedOperationException`을 던져요. 실습 ③ 스택 트레이스의 `Unsafe.beforeMemoryAccessSlow(Unsafe.java:1822)`가 그 자리예요. 검사는 JIT이 상수로 접어서 실행 속도에 거의 영향이 없어요.

#### JIT의 특별 취급

`Unsafe`가 빨랐던 이유는 C2가 `getInt`, `compareAndSwapInt` 같은 메서드를 **intrinsic**으로 알고 있어서, 메서드 호출 대신 기계어 한두 줄로 바꿨기 때문이에요. `VarHandle`도 결국 내부의 `jdk.internal.misc.Unsafe`로 구현돼 있고, 같은 intrinsic을 써요. 차이는 그 앞에 타입·접근·범위 검사가 있다는 것인데, 핸들이 `static final`이면 JIT이 그 검사를 대부분 상수로 접어 없애요. 실습 ⑥에서 속도가 같았던 이유예요. 15-16에서 본 `java.base`의 `native` 메서드 699개 중 `jdk.internal.misc.Unsafe`가 68개로 가장 많았던 것도 같은 이유예요. 이름만 `native`이고 실제로는 JIT이 처리해요.

#### `allocateInstance`가 아직 남은 이유

직렬화 라이브러리와 목 라이브러리는 "생성자를 부르지 않고 객체 만들기"가 꼭 필요해요. 자바 직렬화도 내부적으로 같은 일을 해요(15-15의 역직렬화가 `Box()`를 안 부른 것). 아직 이 기능의 공식 대체 API는 없고, 내부 API인 `sun.reflect.ReflectionFactory`를 쓰는 방법 정도가 있어요. 그래서 `allocateInstance`는 제거 예정 목록에서 빠졌어요. 하지만 이것도 "생성자가 지키는 불변식을 건너뛴다"는 점에서 무결성 정책의 다음 대상이에요.

#### 무결성 정책 — integrity by default

`Unsafe` 제거, JNI·FFM의 네이티브 접근 제한(15-16, 15-17), 모듈의 강한 캡슐화(`--add-opens` 없이는 내부 리플렉션 금지, 자바 17), 에이전트 동적 로딩 경고(자바 21), `final` 필드를 리플렉션으로 바꾸는 것에 대한 경고(자바 26, JEP 500)는 모두 한 방향이에요. "자바 코드가 지키라고 쓴 규칙(접근 제한, `final`, 생성자, 범위)은 기본적으로 지켜진다. 깨려면 실행하는 사람이 명시적으로 허락해야 한다." 이걸 **기본 무결성**(integrity by default)이라고 불러요. 덕분에 JIT은 `final` 필드를 상수로 믿고 최적화할 수 있고, 보안 점검은 "누가 규칙을 깨도 되는지"를 시작 옵션에서 확인할 수 있어요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.4 | `sun.misc.Unsafe`(NIO·리플렉션용 내부 클래스) | |
| 5 | `java.util.concurrent`가 `Unsafe`의 CAS 위에 만들어짐 | JSR 166 |
| 9 | 내부 API 캡슐화, `Unsafe`는 `jdk.unsupported`에 존치 / `VarHandle` | JEP 260, 193 |
| 11 | `Unsafe.defineClass` 제거 | |
| 15·17 | 숨은 클래스 → `defineAnonymousClass` 폐기·제거 | JEP 371 |
| 22 | FFM 정식 — 힙 밖 메모리 대체품 | JEP 454 |
| 23 | 메모리 접근 메서드 제거 예정 표시 | JEP 471 |
| 24 | 실행 중 첫 사용 시 경고, `--sun-misc-unsafe-memory-access` | JEP 498 |
| 이후 | 기본 `deny` → 메서드 삭제 (예정) | JEP 471의 단계 |

### 🔁 다른 언어로 치면

- **C#(.NET)**: `unsafe` 키워드와 포인터, `System.Runtime.CompilerServices.Unsafe` 클래스가 있어요. 차이는 언어가 **공식으로** 제공하고 `unsafe` 블록과 컴파일 옵션으로 범위를 표시한다는 거예요. 자바는 비공식 내부 클래스가 사실상 표준이 됐다가 정리되는 길을 걸었어요.
- **Rust**: 안전하지 않은 연산은 `unsafe` 블록 안에서만 쓸 수 있고, 그 블록을 감싼 안전한 API를 만드는 게 관례예요. 자바의 `VarHandle`·FFM이 바로 "`Unsafe`를 감싼 안전한 API"예요.
- **Go**: `unsafe` 패키지가 공식으로 있고 포인터 변환을 허용해요. 대신 "Go 1 호환성 보장 대상이 아님"이라고 명시해서, 쓰는 사람이 위험을 지게 해요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`Unsafe`는 빠르고 대체품은 느리다"
> **사실**: 실측으로 CAS도 힙 밖 메모리 접근도 같았어요(4.50 vs 4.47 ns, 753 vs 740 µs). 대체품은 같은 JIT intrinsic 위에 검사를 얹고, 그 검사를 JIT이 지워요.

> [!bug] 🙅 흔한 오해: "내 코드에 `Unsafe`가 없으니 상관없다"
> **사실**: 의존하는 라이브러리가 쓰면 경고도, 나중의 `deny`도 내 애플리케이션에서 일어나요. 경고의 `called by` 뒤 클래스와 JAR 경로로 범인을 찾으세요.

> [!bug] 🙅 흔한 오해: "경고는 `allow`로 끄면 끝이다"
> **사실**: `allow`는 지금 경고를 끌 뿐, 기본값이 `deny`로 바뀌거나 메서드가 삭제되면 같은 코드가 깨져요. 라이브러리 업그레이드 계획을 세우는 신호로 받아들이세요.

### 🏭 20년차 실무 노트

- **업그레이드 점검표에 넣으세요.** 자바 24+로 올릴 때 ① 시작 로그의 `sun.misc.Unsafe` 경고, ② 15-16·15-17의 네이티브 접근 경고, ③ `--add-opens`가 필요한 리플렉션을 한꺼번에 모아, 각각 "라이브러리 업그레이드로 해결 / 옵션으로 명시 / 코드 수정"으로 나누세요.
- **`debug`로 전수 조사, `deny`로 리허설.** 테스트 환경을 `--sun-misc-unsafe-memory-access=debug`로 한 번 돌려 사용처를 모두 찾고, 다음엔 `deny`로 돌려 미래의 기본값에서도 동작하는지 확인하세요. 드문 코드 경로에서만 쓰는 라이브러리는 `deny` 리허설에서야 드러나요.
- **새 코드에서 `Unsafe`는 금지.** 필드 CAS는 `VarHandle`이나 `Atomic*`, 힙 밖 메모리는 FFM, 런타임 클래스는 숨은 클래스나 ClassFile API(자바 24)를 쓰세요. 이 노트들의 실습처럼 **관찰**에만 쓰세요.

> [!danger] 🔥 실무 사고 — 보안 기준 이미지로 바꾼 뒤 사흘 만에 터진 정산 배치
> **증상**: 보안팀이 모든 서비스의 기본 컨테이너 이미지에 "무결성 강화" 옵션으로 `--sun-misc-unsafe-memory-access=deny`를 넣었어요. 배포 직후에는 모든 서비스가 정상이었는데, 사흘 뒤 월말 정산 배치가 `java.lang.UnsupportedOperationException: allocateMemory`로 실패했어요.
> **원인**: 정산 배치만 쓰는 대용량 정렬 단계에서, 오래된 버전의 오프힙 캐시 라이브러리가 `Unsafe.allocateMemory`로 버퍼를 잡고 있었어요. 평소 작은 데이터에서는 힙 안에서 처리하다가, 월말처럼 데이터가 클 때만 그 경로로 들어갔어요. 배포 후 스모크 테스트는 작은 데이터로만 돌았어요.
> **해결**: 해당 배치에만 `allow`를 임시로 주고 정산을 다시 돌렸어요. 그 라이브러리를 FFM 기반 버전으로 올린 뒤 `deny`로 되돌렸어요. 이미지 기준을 바꿀 때는 `debug` 모드로 전 서비스의 통합 테스트를 먼저 돌려 사용처 목록을 받는 절차를 만들었어요.
> **교훈**: `Unsafe` 사용처는 내 코드가 아니라 라이브러리 깊숙이, 그것도 드문 경로에 숨어 있어요. 막기 전에 `debug`로 찾고, 큰 데이터·드문 경로까지 포함한 테스트로 확인하세요.

### 🎤 면접 포인트

> [!question]- Q. `sun.misc.Unsafe`는 무엇이고, 왜 사라지고 있나요? 대신 무엇을 쓰나요?
> **답변 뼈대**: `sun.misc.Unsafe`는 JDK 내부용으로 만든 저수준 API로, 생성자 없이 객체를 만들고, 필드를 오프셋으로 직접 읽고 쓰고, CAS 같은 원자적 연산을 하고, 범위 검사 없이 힙 밖 메모리를 할당·접근할 수 있게 해 줍니다. 공식 API가 아니었지만 대체품이 없어서 Netty, 직렬화, 고성능 자료구조 같은 많은 라이브러리가 리플렉션으로 꺼내 썼습니다. 자바 9에서는 대체품이 없어 `jdk.unsupported` 모듈에 남겨 두었고, 이후 필드·배열 원자 연산은 `VarHandle`(9), 런타임 클래스 정의는 숨은 클래스(15), 힙 밖 메모리는 FFM API(22)라는 안전한 대체품이 생겼습니다. 대체품이 같은 성능에 타입·범위·수명 검사를 더해 주므로, 자바 23에서 메모리 접근 메서드를 제거 예정으로 표시했고 자바 24부터 처음 쓸 때 경고하며, 앞으로 기본 차단 후 삭제될 예정입니다.
> **꼬리 질문** → "자바 25에서 `Unsafe` 경고가 뜨면 어떻게 대응하나요?" → 경고의 호출자 클래스로 어떤 라이브러리인지 찾고, `--sun-misc-unsafe-memory-access=debug`로 모든 사용처를 확인한 뒤, 대체 구현을 쓰는 버전으로 올립니다. 당장 어렵다면 `allow`로 임시로 끄되 `deny`에서도 동작하는지 테스트 계획을 세웁니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18 x86_64): `UnsafeDemo.java`(① `allocateInstance` → `owner=null`, `objectFieldOffset(balance)=12`, CAS true/false, `allocateMemory(16)`·범위 밖·해제 후 읽기, ② 기본 경고 4줄, ③ `deny` → `UnsupportedOperationException: allocateMemory`·`beforeMemoryAccessSlow`, ④ `jdk.internal.misc.Unsafe` → `IllegalAccessException`, ⑤ 공개 메서드 87개 중 `forRemoval` 83개·남은 넷, ⑥ 5,000만 번 — `getAndAddInt` 4.50·`VarHandle` 4.47·`AtomicInteger` 6.38 ns, 힙 밖 100만 개 753·740 µs), 퀴즈 2(`true false 10 15 1`, 세 번)
- JEP 260(Encapsulate Most Internal APIs, JDK 9), JEP 193(Variable Handles, JDK 9), JEP 371, 454, JEP 471(Deprecate the Memory-Access Methods in sun.misc.Unsafe for Removal, JDK 23), JEP 498(Warn upon Use of Memory-Access Methods in sun.misc.Unsafe, JDK 24), JEP 500(Prepare to Make Final Mean Final, JDK 26)
- `java.lang.invoke.VarHandle`, `MethodHandles.Lookup.findVarHandle` API 문서(JDK 25)
