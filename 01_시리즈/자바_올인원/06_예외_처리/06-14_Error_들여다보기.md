---
id: "06-14"
title: Error 들여다보기
part: "[[06-00_예외_처리_지도]]"
level: 2
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[06-02_Throwable_계층]]", "[[03-16_재귀와_호출_스택]]"]
aliases: [Error, OutOfMemoryError, OOM, Java heap space, Metaspace, GC overhead limit exceeded, Requested array size exceeds VM limit, direct buffer memory, unable to create native thread, StackOverflowError, -Xss, NoClassDefFoundError, ClassNotFoundException, Could not initialize class, ExceptionInInitializerError, NoSuchMethodError, UnsupportedClassVersionError, LinkageError, HeapDumpOnOutOfMemoryError, ExitOnOutOfMemoryError]
tags: [java/exception, java/jvm, level/2]
---

# 06-14. Error 들여다보기 — OOM, StackOverflow, 그리고 클래스를 못 찾을 때

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `Error`는 "잡지 말고 원인을 고치는 것"이라고 배웠어요(06-02).
> **이 노트**에서는 실무 로그에서 가장 자주 만나는 `Error` 세 무리를 **직접 일으켜 보며** 이름과 메시지만 보고 원인을 짐작하는 법을 익혀요. ① `OutOfMemoryError`는 메시지마다 **고갈된 메모리 영역**이 달라요. ② `StackOverflowError`가 나는 깊이는 정해진 숫자가 아니에요. ③ `NoClassDefFoundError`와 `ClassNotFoundException`은 이름은 비슷해도 전혀 다른 상황이에요.
> 깊은 진단(힙 덤프 분석, 클래스 로더 내부)은 16·15장에서 다시 해요. 이 노트는 **첫 진단의 지도**예요. 06장의 마지막 노트예요.
>
> **본편** 약 20분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`Error`는 "내 코드의 한 줄"이 아니라 "JVM이라는 실행 환경 자체"가 감당하지 못한 상황이에요. 그래서 메시지가 곧 진단이에요: 어떤 자원이 바닥났는지(OOM), 어떤 한계를 넘었는지(StackOverflow), 무엇을 찾지 못했는지(링크 오류)를 알려 줘요.**

> [!tip] 🏭 자바 공장 비유 — 작업 사고 vs 공장 설비 고장
> `Exception`은 작업 중의 사고예요(부품 불량, 주문 취소). 작업자가 처리할 수 있어요. `Error`는 **공장 설비**의 문제예요. 창고가 꽉 찼다(OOM), 작업대가 끝없이 쌓여 천장에 닿았다(StackOverflow), 설계도에 적힌 부품 서랍이 비어 있다(NoClassDefFoundError). 작업자가 아무리 잘해도 설비를 고치거나 늘리지 않으면 같은 일이 또 일어나요.
>
> **비유가 깨지는 지점**: 진짜 공장에선 "창고 꽉 참"이 창고 하나의 문제지만, JVM에는 **창고가 여러 개**(힙, Metaspace, 다이렉트 메모리, 스레드 스택)라서 "어느 창고가" 찼는지가 먼저예요. 그게 OOM 메시지예요.

## 2. 왜 필요할까 — `Error`는 잡지 않아도, 읽을 줄은 알아야 한다

`Error`를 `catch`로 처리할 일은 거의 없어요. 그래도 장애 대응의 첫 5분은 대부분 **로그에 찍힌 `Error` 한 줄**에서 시작해요.

- `OutOfMemoryError: Java heap space`와 `OutOfMemoryError: Metaspace`는 **조치가 완전히 달라요**(힙 크기·누수 vs 클래스 생성 폭주).
- `NoClassDefFoundError`를 보고 "클래스패스에 jar를 추가하자"고 했는데, 진짜 원인은 **정적 초기화 실패**인 경우가 흔해요.
- `NoSuchMethodError`는 코드 버그가 아니라 **라이브러리 버전 충돌**의 신호예요.

## 3. `OutOfMemoryError` — 메시지가 "어느 창고"인지 알려 준다

실습 `Oom.java`로 하나씩 일으켜 봤어요(JDK 25, 작은 한도를 일부러 줌).

```text
-Xmx64m              heap   → OutOfMemoryError: Java heap space
-Xmx64m              array  → OutOfMemoryError: Requested array size exceeds VM limit
-XX:MaxMetaspaceSize=32m meta → 잡음: Metaspace, 정의한 클래스 수: 16126
-XX:MaxDirectMemorySize=16m direct
   → OutOfMemoryError: Cannot reserve 1048576 bytes of direct buffer memory (allocated: 16777216, limit: 16777216)
```

| 메시지 | 바닥난 곳 | 흔한 원인 | 첫 조치 |
|---|---|---|---|
| `Java heap space` | **힙**(객체가 사는 곳) | 메모리 누수(컬렉션·캐시에 계속 쌓임), 한 번에 너무 큰 데이터 로딩, 힙이 너무 작음 | 힙 덤프로 "누가 붙잡고 있나" 확인 → [[16-16_힙_덤프_분석\|16-16 힙 덤프 분석]] |
| `GC overhead limit exceeded` | 힙(사실상 꽉 참) | GC가 시간의 98%를 쓰는데 2%도 못 비움 → "곧 터질" 걸 미리 알림 | 위와 같음 |
| `Requested array size exceeds VM limit` | 힙과 무관 | 배열 길이가 JVM 한계(약 `Integer.MAX_VALUE`)를 넘음 — 보통 크기 계산 버그 | 크기 계산 확인 |
| `Metaspace` | **Metaspace**(클래스 정보) | 클래스를 계속 만들어 냄(프록시·스크립트·숨은 클래스), 재배포 때 클래스 로더 누수 | 클래스 로딩 수 확인 → [[15-13_Metaspace와_PermGen의_역사\|15-13 Metaspace와 PermGen의 역사]] |
| `Cannot reserve … direct buffer memory` | **힙 밖** 다이렉트 버퍼 | NIO·Netty 버퍼 누수, `MaxDirectMemorySize`가 작음 | [[16-18_오프힙과_네이티브_메모리\|16-18 오프힙과 네이티브 메모리]] |
| `unable to create native thread` | **운영체제**(스레드 수·프로세스 메모리) | 스레드를 끝없이 만듦(풀 없이 `new Thread`), OS 한도(`ulimit -u`, 컨테이너 pids 제한) | 스레드 덤프로 스레드 수 확인 → [[18-04_스레드_덤프_읽는_법\|18-04 스레드 덤프 읽는 법]] |

`Metaspace` 실험에서는 같은 바이트코드로 **숨은 클래스**를 16,126개 만들어 붙잡아 두니 32MB가 찼어요. 객체가 아니라 **클래스**가 쌓여도 메모리가 바닥나요.

> [!example]- 🔮 예측해 보기: `OutOfMemoryError`를 잡으면 프로그램은 살아날까? (클릭해서 정답 확인)
> ```java
> List<long[]> keep = new ArrayList<>();
> try {
>     while (true) keep.add(new long[1024 * 1024]);      // 8MB씩 붙잡기
> } catch (OutOfMemoryError e) {
>     int held = keep.size();
>     keep = null;                                         // ← 이 줄이 핵심
>     System.out.println("잡음: " + e.getMessage() + " (붙잡은 블록 " + held + "개)");
> }
> long[] again = new long[1024 * 1024];
> System.out.println("놓은 뒤 다시 할당: " + again.length);
> ```
> **정답**(`-Xmx64m`): `잡음: Java heap space (붙잡은 블록 6개)` → `놓은 뒤 다시 할당: 1048576`
> **해설**: 이번엔 살아났어요. **붙잡고 있던 원인을 놓았기 때문**이에요. 실무에서는 대부분 이렇게 운이 좋지 않아요. ① 누수의 주인(캐시, 정적 컬렉션)은 `catch`한 코드가 놓을 수 없는 곳에 있고 ② OOM은 **아무 스레드**에서나 터져서, 메모리를 먹은 스레드가 아닌 엉뚱한 스레드가 맞을 수 있고 ③ 터지는 순간 하던 일(락 해제, 상태 갱신)이 중간에 끊겨 객체들이 **어정쩡한 상태**로 남을 수 있어요. 그래서 운영에서는 "OOM이면 증거(힙 덤프)를 남기고 **깔끔하게 죽고 재시작**"을 표준으로 써요(아래 실무 노트).

> [!warning] ⚠️ 함정: `catch (Throwable t)`가 OOM을 삼키고 있지는 않나요?
> 06-11의 "넓게 잡기"가 가장 위험해지는 곳이 여기예요. 작업 루프의 `catch (Throwable t) { log.warn(...); }`가 OOM을 잡고 계속 돌면, JVM은 GC만 하다 거의 멈춘 채 **죽지도 살지도 않는 상태**로 남아요. 헬스 체크는 통과하는데 응답은 없는, 가장 진단하기 어려운 장애가 돼요. `Throwable`을 꼭 잡아야 하는 최상위 코드라면 `VirtualMachineError`(OOM·StackOverflow의 부모)는 다시 던지세요.

**핵심 정리** — OOM 메시지 = 어느 메모리 영역이 바닥났나. 힙(`Java heap space`·`GC overhead`), 클래스(`Metaspace`), 힙 밖(`direct buffer`), OS(`native thread`), 계산 버그(`array size`). 잡아서 버티지 말고 증거를 남기고 재시작.

## 4. `StackOverflowError` — 깊이는 정해진 숫자가 아니다

03-16에서 재귀가 너무 깊으면 `StackOverflowError`가 난다고 했어요. 실습 `Stack.java`로 "몇 번까지 들어가나"를 재 봤어요.

| 실행 옵션 | 작은 프레임 | 큰 프레임(지역 변수 많음) |
|---|---|---|
| 기본(`-Xss` 1MB, 리눅스 x64) | 23,300 | 9,515 |
| `-Xss256k` | 3,640 | 1,323 |
| `-Xss4m` | 약 10만\~21만 | 약 4만\~23만 |
| `-Xint`(JIT 끔) | 10,730 | 4,371 |

- **스택 크기**(`-Xss`, 스레드마다)와 **프레임 크기**(매개변수·지역 변수·임시 값)가 깊이를 정해요.
- 같은 코드라도 **JIT 컴파일 여부**에 따라 프레임 크기가 달라져서 깊이가 달라져요(`-Xint`로 끄면 절반 이하). 재귀 **도중에** JIT 컴파일이 언제 끼어드느냐에 따라 실행할 때마다 달라지기도 해요. 기본 크기에서는 23,300 → 다시 재면 23,608 정도지만, `-Xss4m`에서는 다섯 번 재는 동안 몇 배씩 흔들렸고 큰 프레임이 작은 프레임보다 깊게 들어간 적도 있어요.
- `new Thread(group, task, name, stackSize)`로 **그 스레드만** 큰 스택을 줄 수 있어요(64MB 스레드는 260만 단계). 다만 이 값은 힌트라서 플랫폼이 무시할 수도 있어요.
- `StackOverflowError`를 잡은 시점에는 스택이 이미 되감겨 있어서 계속 실행할 수 있었어요(`다시 한 번: 23608`). 하지만 06-05의 되감기처럼 **중간에 끊긴 작업들**의 상태는 보장되지 않아요.

### 재귀를 쓴 적이 없는데 `StackOverflowError`가?

```text
순환 toString: StackOverflowError
자기 포함 리스트 toString: [(this Collection)]
자기 포함 리스트 hashCode: StackOverflowError
```

`Member`가 `Team`을, `Team`이 다시 `Member`를 가리키고 둘 다 `toString()`에서 상대를 출력하면 **서로를 끝없이 부르는 재귀**가 돼요. JPA 엔티티의 양방향 관계, 롬복 `@ToString`·`@EqualsAndHashCode`, 순환 참조가 있는 객체를 JSON으로 직렬화할 때 실무에서 정말 자주 만나요. 리스트에 자기 자신을 넣으면 `toString()`은 JDK가 `(this Collection)`으로 특별 처리하지만, `hashCode()`는 그렇지 않아요. 스택 트레이스에 **같은 두세 줄이 반복**되면 이 패턴을 의심하세요(트레이스는 최대 1024줄만 기록돼요, 06-09).

> [!warning] ⚠️ 함정: `-Xss`를 키우는 건 마지막 수단
> 깊은 재귀가 진짜 필요한 알고리즘이 아니라면, `-Xss`를 키우는 건 버그를 덮는 일이에요. 게다가 `-Xss`는 **모든 스레드**에 적용돼서 스레드가 수천 개면 예약 메모리도 함께 커져요. 재귀를 반복문이나 명시적 스택(`ArrayDeque`)으로 바꾸는 게 정석이에요 → [[15-12_스택_프레임_해부|15-12 스택 프레임 해부]]

## 5. `NoClassDefFoundError` vs `ClassNotFoundException` — 이름은 닮았지만

실습 `linkage/`에서 `App`은 `Price` 클래스를 써요. 컴파일은 정상으로 한 뒤, 실행할 때 상황을 바꿔 봤어요.

```text
=== 정상
① java.lang.ClassNotFoundException: Nope          ← Class.forName("Nope")
② 1000원

=== 실행할 때 Price.class가 없음
Exception in thread "main" java.lang.NoClassDefFoundError: Price
	at App.main(App.java:8)
Caused by: java.lang.ClassNotFoundException: Price
	at java.base/jdk.internal.loader.BuiltinClassLoader.loadClass(BuiltinClassLoader.java:580)
	...
```

| | `ClassNotFoundException` | `NoClassDefFoundError` |
|---|---|---|
| 종류 | **checked 예외**(`ReflectiveOperationException`) | **`Error`**(`LinkageError`) |
| 언제 | 코드가 **이름(문자열)으로** 클래스를 찾을 때: `Class.forName`, `ClassLoader.loadClass` | 컴파일할 땐 있던 클래스를 **실행 중에 쓰려는데** 없거나 쓸 수 없을 때 |
| 뜻 | "그런 이름의 클래스가 없어요" — 예상 가능한 실패 | "**컴파일 때와 실행 때의 환경이 다르다**" |
| 흔한 원인 | 플러그인·JDBC 드라이버 이름 오타, jar 누락 | ① 실행 클래스패스에 jar 누락 ② **정적 초기화 실패**(아래) |

이름으로 찾는 쪽은 "없을 수도 있다"는 걸 알고 부르는 거라 checked 예외이고, `NoClassDefFoundError`는 "있어야 할 게 없다"는 환경 문제라 `Error`예요. 그리고 위 출력처럼 **`NoClassDefFoundError`의 원인으로 `ClassNotFoundException`이 붙는** 경우가 많아요. 로딩 단계에서 못 찾은 거예요.

### 가장 헷갈리는 경우: "Could not initialize class"

```java
static class Config {
    static final int PORT = Integer.parseInt(System.getProperty("port", "eighty"));   // 실패!
}
// Config.PORT를 두 번 읽으면
```

```text
1번째: java.lang.ExceptionInInitializerError
    원인: java.lang.NumberFormatException: For input string: "eighty"
2번째: java.lang.NoClassDefFoundError: Could not initialize class InitFail$Config
    원인: java.lang.ExceptionInInitializerError: Exception java.lang.NumberFormatException: For input string: "eighty" [in thread "main"]
```

- **처음** 클래스를 쓸 때 정적 초기화(04-05)가 예외를 던지면 `ExceptionInInitializerError`가 나요.
- 그 클래스는 "초기화 실패" 상태로 굳어서, **그 뒤로 쓸 때마다** `NoClassDefFoundError: Could not initialize class …`가 나요. 클래스 파일은 멀쩡히 있는데도요.
- 로그가 많은 서버에서는 첫 번째 `ExceptionInInitializerError`가 한참 앞에 묻혀 있고, 눈에 띄는 건 수천 번 반복되는 두 번째 오류예요. 다행히 요즘 JDK는 두 번째 오류의 **원인**에 첫 실패를 적어 줘요(`[in thread "main"]`까지). "**Could not initialize class**"를 보면 클래스패스가 아니라 **정적 초기화**를 보세요.

### 버전이 안 맞을 때의 두 얼굴

```text
=== Price를 버전 2로 교체(format(int) → format(long))
Exception in thread "main" java.lang.NoSuchMethodError: 'java.lang.String Price.format(int)'

=== JDK 25로 컴파일한 클래스를 JDK 21로 실행
java.lang.UnsupportedClassVersionError: App has been compiled by a more recent version of the Java Runtime
(class file version 69.0), this version of the Java Runtime only recognizes class file versions up to 65.0
```

- `NoSuchMethodError`: 소스로 보면 `format(1000)`은 `long` 버전에도 잘 맞아요(**소스 호환**). 그런데 이미 컴파일된 `App`은 `format(int)`라는 **정확한 시그니처**를 찾아요(**바이너리 비호환**). 라이브러리 A와 B가 같은 라이브러리의 다른 버전을 원할 때 생기는 전형적인 "의존성 지옥"이에요 → [[20-02_클래스패스와_의존성_지옥|20-02 클래스패스와 의존성 지옥]]
- `UnsupportedClassVersionError`: 클래스 파일 버전 = **JDK 버전 + 44**예요(69 = 25, 65 = 21). 빌드한 JDK보다 낮은 JDK로 실행했다는 뜻이니 실행 JDK를 올리거나, `javac --release 21`처럼 낮은 버전을 목표로 컴파일해요 → [[15-03_클래스_파일_구조|15-03 클래스 파일 구조]]

**핵심 정리** — 이름으로 찾다 실패 = `ClassNotFoundException`(checked). 컴파일 땐 있었는데 실행 때 문제 = `NoClassDefFoundError`(Error). "Could not initialize class"는 **정적 초기화 실패**의 후속 증상. `NoSuchMethodError`는 버전 충돌, `UnsupportedClassVersionError`는 실행 JDK가 낮음.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. OOM 메시지 = 바닥난 영역: `Java heap space`·`GC overhead`(힙) / `Metaspace`(클래스) / `direct buffer`(힙 밖) / `native thread`(OS) / `array size`(크기 계산 버그)
> 2. OOM은 잡아서 버티지 말 것 — 아무 스레드나 맞고, 상태가 어정쩡해짐. `HeapDumpOnOutOfMemoryError` + `ExitOnOutOfMemoryError` + 재시작
> 3. `catch (Throwable)`이 OOM을 삼키면 "좀비 JVM" — `VirtualMachineError`는 다시 던지기
> 4. `StackOverflowError` 깊이 = 스택 크기(`-Xss`) ÷ 프레임 크기, JIT 여부로도 달라짐. 순환 `toString`/`hashCode`도 원인
> 5. `ClassNotFoundException`(checked, 이름으로 찾기 실패) vs `NoClassDefFoundError`(Error, 컴파일 때와 실행 환경이 다름)
> 6. "Could not initialize class" → 정적 초기화 실패(첫 오류는 `ExceptionInInitializerError`)
> 7. `NoSuchMethodError` = 바이너리 비호환(버전 충돌), `UnsupportedClassVersionError` = 실행 JDK가 낮음(버전 − 44 = JDK)

## 7. ✅ 스스로 설명해 보기

- [ ] OOM 메시지 네 가지를 보고 각각 어느 메모리 영역 문제인지 말할 수 있다
- [ ] OOM을 잡아서 계속 실행하는 게 위험한 이유를 두 가지 말할 수 있다
- [ ] `StackOverflowError`가 나는 깊이가 실행마다 다를 수 있는 이유를 말할 수 있다
- [ ] `ClassNotFoundException`과 `NoClassDefFoundError`의 차이를 말할 수 있다
- [ ] "Could not initialize class"를 보면 무엇부터 확인할지 말할 수 있다

> [!example]- 🧩 퀴즈 1: 로그 진단 (클릭해서 정답 확인)
> 배포 직후 로그에 아래 줄이 초당 수백 번 찍혀요. jar는 모두 정상적으로 들어 있다는 걸 확인했어요.
> ```text
> java.lang.NoClassDefFoundError: Could not initialize class com.shop.PaymentConfig
> ```
> 무엇을 찾아야 할까요?
>
> **정답**: 배포 직후 **처음 나온** `ExceptionInInitializerError`(또는 이 오류의 `Caused by:`)를 찾아 `PaymentConfig`의 **정적 초기화**가 왜 실패했는지 봐야 해요.
> **해설**: 클래스 파일이 있는데도 `NoClassDefFoundError`가 나는 대표적인 경우예요. 정적 필드 초기화(설정값 파싱, 환경 변수 읽기, 외부 연결)가 한 번 실패하면 그 클래스는 JVM이 끝날 때까지 쓸 수 없어요. 설정 파일 누락이나 새 환경 변수 미설정이 흔한 원인이에요. 재시작 없이는 회복되지 않으니, 정적 초기화에서 실패할 수 있는 일(외부 연결 등)은 피하는 게 좋아요.

> [!example]- 🧩 퀴즈 2: 이 코드의 출력은? (`-Xmx64m`) (클릭해서 정답 확인)
> ```java
> try { int[] a = new int[Integer.MAX_VALUE];     } catch (OutOfMemoryError e) { System.out.println(e.getMessage()); }
> try { int[] b = new int[Integer.MAX_VALUE - 8]; } catch (OutOfMemoryError e) { System.out.println(e.getMessage()); }
> ```
> **정답**:
> ```text
> Requested array size exceeds VM limit
> Java heap space
> ```
> **해설**: 첫 번째는 HotSpot이 만들 수 있는 배열 길이의 한계(`Integer.MAX_VALUE`보다 살짝 작음)를 넘어서, 힙 크기와 상관없이 거절돼요. 두 번째는 길이는 허용되지만 약 8GB가 필요한데 힙이 64MB라 `Java heap space`예요. 실습에서 확인하면 `MAX_VALUE`와 `MAX_VALUE - 1`은 "VM limit", `MAX_VALUE - 2`부터는 "heap space"였어요. 그래서 JDK의 `ArrayList` 등은 배열을 키울 때 `Integer.MAX_VALUE - 8`을 "안전한 최대 길이"로 써요.

> [!success] ➡️ 다음 노트
> 06장 예외 처리를 마쳤어요. 정리 문제는 [[06-00_예외_처리_지도|06장 지도]] 맨 아래 "🧩 파트 종합 문제"에 있어요.
> 다음 장은 매일 쓰는 핵심 클래스예요: [[07-01_String_기초와_불변성|07-01 String 기초와 불변성]] — 자바는 왜 `String`을 바꿀 수 없게 만들었을까요?

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(JVM이 OOM을 결정하는 순간, 스택 가드 페이지, 클래스 해석 실패가 `Error`가 되는 과정) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/06-14/` (`Oom.java`, `Stack.java`, `InitFail.java`, `linkage/`, `README.txt`에 전체 명령)

> [!todo] 🛠️ 실습 1 — OOM 다섯 얼굴
> ```bash
> cd _examples/06-14
> javac -d out Oom.java Stack.java InitFail.java
> java -Xmx64m -cp out Oom heap
> java -XX:MaxMetaspaceSize=32m -cp out Oom meta
> java -XX:MaxDirectMemorySize=16m -cp out Oom direct
> java -Xmx64m -XX:+ExitOnOutOfMemoryError -cp out Oom recover ; echo $?
> ```
> 마지막 줄은 `catch`가 있는데도 `Terminating due to java.lang.OutOfMemoryError: Java heap space`를 찍고 **종료 코드 3**으로 끝나요. 이 옵션은 `catch`보다 먼저 JVM을 끝내요.

> [!todo] 🛠️ 실습 2 — 스택 깊이와 링크 오류
> ```bash
> java -cp out Stack ; java -Xss256k -cp out Stack ; java -Xint -cp out Stack
> java -cp out InitFail
> # linkage/는 README.txt 순서대로: Price 없이, v2로 바꿔서 실행
> ```

### 🔬 내부 동작

#### JVM이 "OOM"을 결정하는 순간

`new`가 힙에서 자리를 못 찾으면 JVM은 바로 포기하지 않아요. GC를 돌리고, 그래도 안 되면 **더 강한 GC**(소프트 참조까지 비우는 전체 GC)를 한 번 더 시도한 뒤에야 `OutOfMemoryError`를 던져요(16-11의 SoftReference가 "OOM 직전에 비워진다"는 게 이 단계예요). `GC overhead limit exceeded`는 반대로 **아직 터지지 않았지만** 최근 GC들이 시간의 98%(`GCTimeLimit`)를 쓰고도 힙의 2%(`GCHeapFreeLimit`) 미만만 비운 상태가 이어지면 미리 던지는 거예요. 오랫동안 Parallel GC의 기능이었고, G1에도 최근 추가되어 25.0.3 등에 백포트됐어요(JDK-8212084). 실습처럼 작은 힙에서는 조건이 맞기 전에 `Java heap space`로 끝나는 경우가 대부분이에요.

또 하나: OOM이 났다는 건 **새 객체를 만들 여유가 없다**는 뜻이라, 예외 객체 자체를 만들 수도 없을 수 있어요. 그래서 HotSpot은 시작할 때 OOM 객체를 **미리 만들어 두고** 재사용해요. 실습의 `meta` 모드에서 `catch` 안에서 문자열을 연결하기 전에 `keep = null`을 한 이유도 비슷해요. Metaspace가 꽉 찬 상태에서는 문자열 연결(`invokedynamic`이 클래스를 만들어요, 07-05)조차 또 OOM을 일으켜서, 처음 실험에서는 `finally`의 `println`이 원래 OOM을 덮어 버렸어요.

#### 스택 가드 페이지 — `StackOverflowError`는 어떻게 "안전하게" 나나

각 스레드 스택의 끝에는 접근 금지로 설정된 **가드 페이지**가 있어요(HotSpot 리눅스 x64 기본: 예약 1·노랑 2·빨강 1 페이지). 메서드에 들어갈 때 JVM은 필요한 만큼 아래쪽 스택을 미리 건드려 보고(stack banging, `StackShadowPages`=20), 노란 영역을 건드리면 그 페이지를 잠시 열어 `StackOverflowError`를 만들 공간을 확보한 뒤 던져요. 빨간 영역까지 가면 회복할 수 없어 JVM이 크래시해요. JDK 9의 **예약 영역**(JEP 270)은 `ReentrantLock` 같은 중요한 코드가 락 상태를 바꾸는 도중에 `StackOverflowError`로 끊겨 락이 망가지는 일을 막으려고 추가됐어요.

#### 클래스 해석 실패가 `Error`가 되는 과정

`App`의 바이트코드에는 `Price.format(I)Ljava/lang/String;`이라는 **기호 참조**가 들어 있어요. 이 줄을 처음 실행할 때 JVM이 참조를 해석(resolution)하면서 클래스 로더에게 `Price`를 달라고 해요. 로더가 못 찾으면(`ClassNotFoundException`) JVM이 이를 `NoClassDefFoundError`로 감싸고, 클래스는 찾았는데 그 시그니처의 메서드가 없으면 `NoSuchMethodError`가 돼요. 둘 다 `LinkageError`의 자식이에요(`NoClassDefFoundError`는 바로 아래, `NoSuchMethodError`는 `IncompatibleClassChangeError`를 거쳐서). 정적 초기화가 실패한 클래스는 JVMS의 초기화 절차에서 **"오류 상태"** 로 표시되고, 이후 초기화 시도는 모두 `NoClassDefFoundError`가 돼요 → [[15-08_클래스_로딩_과정|15-08 클래스 로딩 과정]]

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `OutOfMemoryError`, `StackOverflowError`, `NoClassDefFoundError`, `ClassNotFoundException` | JDK 1.0 |
| 6 | `GC overhead limit exceeded`(Parallel GC, `UseGCOverheadLimit`) | HotSpot |
| 7 | `ClassNotFoundException`이 `ReflectiveOperationException`의 하위로 | JDK 7 |
| 8 | PermGen 제거 → `OutOfMemoryError: Metaspace`(이전엔 `PermGen space`) | JEP 122 |
| 8u92 | `-XX:+ExitOnOutOfMemoryError`, `-XX:+CrashOnOutOfMemoryError` | JDK 8u92 |
| 9 | 스택 예약 영역(중요 코드의 `StackOverflowError` 방지) | JEP 270 |
| 18 | "Could not initialize class" 오류에 최초 실패(`ExceptionInInitializerError`)를 원인으로 기록(17.0.7·11.0.19·8u371에 백포트) | JDK-8048190 |
| 25.0.3 | G1에 `UseGCOverheadLimit` 지원(백포트) | JDK-8212084 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "OOM이 나면 힙(`-Xmx`)을 늘리면 된다"
> **사실**: `Java heap space`라도 **누수**라면 힙을 늘리면 터지는 시점만 늦어져요. 그리고 `Metaspace`·`direct buffer`·`native thread`는 `-Xmx`와 **관계없는 영역**이라 늘려도 소용없어요. 오히려 컨테이너에서는 힙을 늘리면 힙 밖 메모리가 부족해져 OS가 프로세스를 강제 종료(OOM Killer)할 수 있어요 → [[17-13_컨테이너_환경의_JVM|17-13 컨테이너 환경의 JVM]]

> [!bug] 🙅 흔한 오해: "`NoClassDefFoundError`는 jar가 빠진 것이다"
> **사실**: jar 누락도 원인이지만, 메시지가 `Could not initialize class …`라면 클래스는 **있어요.** 정적 초기화 실패예요. 둘을 메시지로 구분하세요.

### 🏭 20년차 실무 노트

- **운영 JVM의 기본 세 줄**: `-XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/덤프/경로/ -XX:+ExitOnOutOfMemoryError`. OOM이면 증거를 남기고 죽어서 오케스트레이터(쿠버네티스 등)가 새로 띄우게 해요. 덤프는 힙 크기만큼 크니 디스크 공간을 확인하세요(실습에서는 16MB 힙에 약 12MB 파일).
- **OOM 직전의 신호를 먼저 잡으세요.** GC 로그(16-15)에서 전체 GC가 잦아지고 GC 후 힙 사용량이 계속 올라가는 패턴, 메트릭의 "GC 후 Old 영역 사용량" 상승이 누수의 조기 경보예요.
- **`StackOverflowError`가 나면 반복되는 프레임부터.** 트레이스 1024줄이 같은 두세 줄의 반복이면 순환 참조(`toString`·`equals`·`hashCode`·JSON 직렬화), 다양한 프레임이 길게 이어지면 너무 깊은 프레임워크 호출 체인이나 진짜 깊은 재귀예요.
- **`NoSuchMethodError`·`NoClassDefFoundError`는 빌드 도구에게 물어보세요.** `mvn dependency:tree`, `gradle dependencies`로 같은 라이브러리가 두 버전 들어와 있지 않은지 확인해요 → [[20-08_의존성_관리와_공급망_보안|20-08 의존성 관리와 공급망 보안]]

> [!danger] 🔥 실무 사고 — "헬스 체크는 초록불인데 주문이 안 들어가요"
> **증상**: 주문 서버가 응답하지 않는데 헬스 체크(`/health`)는 정상이고 프로세스도 살아 있었어요. CPU는 계속 100%였어요.
> **원인**: 메시지 처리 루프가 `catch (Throwable t) { log.error("처리 실패", t); }`로 모든 것을 잡고 있었어요. 대용량 엑셀 업로드로 힙이 꽉 차 OOM이 났는데, 루프가 OOM을 잡고 다음 메시지를 계속 처리하려 했어요. GC가 CPU를 다 쓰는 동안 가벼운 헬스 체크만 가끔 통과했어요. 정작 로그에는 `OutOfMemoryError`가 수천 번 찍혀 있었지만, 경보는 "프로세스 죽음"에만 걸려 있었어요.
> **해결**: `ExitOnOutOfMemoryError`와 힙 덤프 옵션을 켜고, 루프의 `catch`를 `Exception`으로 좁혔어요(`Error`는 위로 전파). 덤프 분석으로 업로드 파일을 통째로 메모리에 올리는 코드를 찾아 스트리밍 방식으로 바꿨어요.
> **교훈**: OOM 뒤의 JVM은 "살아 있지만 건강하지 않은" 상태예요. **빨리 죽게 하고, 증거를 남기고, 자동으로 다시 띄우는 것**이 가장 안전한 OOM 처리예요.

### 🎤 면접 포인트

> [!question]- Q. `ClassNotFoundException`과 `NoClassDefFoundError`의 차이는?
> **답변 뼈대**: `ClassNotFoundException`은 `Class.forName`이나 `ClassLoader.loadClass`처럼 문자열 이름으로 클래스를 동적으로 찾다가 실패할 때 나는 checked 예외로, 호출자가 실패 가능성을 알고 처리할 수 있습니다. `NoClassDefFoundError`는 컴파일 시점에는 존재했던 클래스를 실행 중에 사용하려 할 때 JVM이 그 정의를 얻지 못하면 나는 `LinkageError`로, 실행 클래스패스에 클래스가 없거나 그 클래스의 정적 초기화가 이전에 실패한 경우가 대표적입니다. 전자는 원인으로 후자에 감싸져 나오기도 합니다.
> **꼬리 질문** → "클래스 파일이 있는데 `NoClassDefFoundError`가 날 수 있나요?" → 네. 정적 초기화 중 예외가 나면 처음엔 `ExceptionInInitializerError`가 나고, 그 클래스는 오류 상태가 되어 이후 사용 시마다 `Could not initialize class` 메시지의 `NoClassDefFoundError`가 납니다.

> [!question]- Q. 운영 중 `OutOfMemoryError`가 났습니다. 어떻게 대응하나요?
> **답변 뼈대**: 먼저 메시지로 어느 영역이 고갈됐는지 구분합니다. `Java heap space`면 힙 덤프로 큰 객체와 그것을 붙잡는 GC 루트를 찾아 누수인지 일시적 대량 할당인지 판단하고, `Metaspace`면 클래스 로딩 수와 클래스 로더 누수를, `direct buffer memory`나 `unable to create native thread`면 힙 밖 메모리와 스레드 수를 봅니다. 운영 설정으로는 `HeapDumpOnOutOfMemoryError`로 증거를 남기고 `ExitOnOutOfMemoryError`로 즉시 종료해 재시작되게 하며, 코드에서 `Throwable`을 넓게 잡아 OOM을 삼키지 않게 합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 x64, G1): `Oom.java`(heap/array/meta/direct/recover, `ExitOnOutOfMemoryError` 종료 코드 3, 힙 덤프 생성), 배열 길이 경계(`MAX_VALUE`·`-1`은 VM limit, `-2`부터 heap space), `Stack.java`(`-Xss` 256k/1m/4m·`-Xint` 깊이, 64MB 스레드, 순환 `toString`·자기 포함 리스트 `hashCode`, 트레이스 1024), `InitFail.java`(JDK 25·21 동일 출력), `linkage/`(NoClassDefFoundError+ClassNotFoundException, NoSuchMethodError, JDK 21의 UnsupportedClassVersionError 69.0/65.0), `-XX:+PrintFlagsFinal`(`GCTimeLimit=98`, `GCHeapFreeLimit=2`, `ThreadStackSize=1024`, `StackReservedPages=1`·`Yellow=2`·`Red=1`·`Shadow=20`)
- JVMS 25 §5.3 (클래스 생성과 로딩), §5.4.3 (해석), §5.5 (초기화: 오류 상태와 `NoClassDefFoundError`), §2.5.2 (JVM 스택과 `StackOverflowError`)
- Javadoc: `OutOfMemoryError`, `StackOverflowError`, `NoClassDefFoundError`, `ClassNotFoundException`, `ExceptionInInitializerError`, `Thread(ThreadGroup, Runnable, String, long)` · `jdk.internal.util.ArraysSupport.SOFT_MAX_ARRAY_LENGTH`
- JEP 122 (Remove the Permanent Generation), JEP 270 (Reserved Stack Areas for Critical Sections) · JDK-8048190 · JDK-8212084 · Oracle "Troubleshooting Guide: Understand the OutOfMemoryError Exception"
