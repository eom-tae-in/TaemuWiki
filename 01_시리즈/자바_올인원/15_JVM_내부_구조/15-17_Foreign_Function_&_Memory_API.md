---
id: "15-17"
title: Foreign Function & Memory API
part: "[[15-00_JVM_내부_구조_지도]]"
level: 4
since: "22"
checked_jdk: 25
status: review
prereq: ["[[15-16_JNI와_네이티브_메서드]]", "[[15-07_invokedynamic과_MethodHandle]]", "[[15-14_객체의_메모리_레이아웃]]"]
aliases: [FFM, FFM API, Foreign Function & Memory API, Panama, 프로젝트 파나마, java.lang.foreign, Arena, MemorySegment, ValueLayout, MemoryLayout, StructLayout, Linker, downcallHandle, upcallStub, FunctionDescriptor, SymbolLookup, Linker.Option.critical, jextract, 힙 밖 메모리, off-heap memory, JEP 454, WrongThreadException]
tags: [java/jvm, level/4]
---

# 15-17. Foreign Function & Memory API — C 코드 없이 C를 부르고, 힙 밖 메모리를 안전하게

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(15-16) JNI로 C를 불렀어요. C 쪽에 이름 규칙을 맞춘 함수를 따로 짜고 빌드해야 했고, 호출 한 번이 7.48 ns였고, C의 실수 하나에 JVM이 죽었어요.
> **이 노트**에서는 자바 22에서 정식이 된 **FFM API**(`java.lang.foreign`)를 써요. C 코드를 한 줄도 쓰지 않고 운영체제 C 라이브러리(libc)의 `strlen`, `getpid`, `div`, `qsort`를 자바에서 바로 불렀어요. `qsort`에는 자바 메서드를 비교 함수로 넘겼어요. 힙 밖 메모리는 범위를 넘으면 예외, 닫은 뒤 읽으면 예외, 다른 스레드가 만지면 예외로 막혔어요. 호출 비용은 JNI와 비슷한 7.35 ns였고, "짧은 함수" 옵션을 주자 2.21 ns가 됐어요.
> **다음**은 JNI·FFM 이전에 자바가 몰래 쓰던 뒷문, `Unsafe`의 이야기예요: [[15-18_Unsafe의_역사와_퇴장|15-18 Unsafe의 역사와 퇴장]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🔥 Lv4

## 1. 한 문장으로, 그리고 비유

> **FFM API는 `Linker`로 C 함수를 자바의 `MethodHandle`로 바꿔 부르고(downcall), 자바 메서드를 C 함수 포인터로 넘기며(upcall), 힙 밖 메모리를 `Arena`가 수명을 관리하는 `MemorySegment`로 다루게 하는 자바 22 표준 API예요. 범위·수명·스레드를 검사해서, JNI와 달리 대부분의 실수가 JVM을 죽이지 않고 예외가 돼요.**

> [!tip] 🏭 자바 공장 비유 — 외부 장비용 표준 어댑터와 임대 창고
> JNI(15-16)는 외부 장비마다 **맞춤 배선**(C 접착 코드)을 새로 깔아야 했어요. FFM은 공장에 **표준 어댑터**(`Linker`)를 놓아요. 장비의 규격표(`FunctionDescriptor`: 무엇을 넣고 무엇이 나오나)만 주면 어댑터가 알아서 연결해 줘요.
> 외부 장비와 주고받을 물건은 공용 창고(힙)가 아니라 **임대 창고**(힙 밖 메모리, `MemorySegment`)에 둬요. 임대 계약서(`Arena`)에 "누가, 언제까지" 쓸지 적혀 있어서, 계약이 끝난 창고에 들어가려 하거나(닫은 뒤 접근), 남의 계약 창고를 쓰거나(다른 스레드), 창고 벽 밖을 만지면(범위 밖) 경비가 막아요.
>
> **비유가 깨지는 지점**: 어댑터에 **틀린 규격표**를 주면 경비도 못 막아요. C 함수가 실제로 `long`을 받는데 `int`라고 적거나, 이미 해제된 C 포인터를 다시 쓰면 JNI처럼 JVM이 죽을 수 있어요. 그래서 FFM의 연결 기능은 여전히 "제한된 기능"이고, 허락(`--enable-native-access`)이 필요해요(5절).

## 2. C 함수 부르기 — downcall

#### 세 가지 재료

```java
Linker linker = Linker.nativeLinker();                              // 이 플랫폼(리눅스 x64 등)의 호출 규약을 아는 어댑터
SymbolLookup libc = linker.defaultLookup();                         // 운영체제 기본 라이브러리(libc)에서 함수 찾기
MethodHandle strlen = linker.downcallHandle(
        libc.find("strlen").orElseThrow(),                          // ① 함수 주소
        FunctionDescriptor.of(JAVA_LONG, ADDRESS));                 // ② 규격표: size_t strlen(const char*)
try (Arena arena = Arena.ofConfined()) {
    MemorySegment s = arena.allocateFrom("자바 FFM");                 // ③ 자바 String → 힙 밖 C 문자열(UTF-8 + 끝의 0)
    long n = (long) strlen.invokeExact(s);
}
```

`downcallHandle`이 C 함수를 **`MethodHandle`**(15-07)로 만들어 줘요. 자바에서는 보통 메서드 핸들 부르듯 `invokeExact`하면 돼요. JNI처럼 C 쪽에 `Java_클래스_메서드`라는 접착 함수를 짤 필요가 없어요. 실행 결과예요(실습 ①).

```
strlen("자바 FFM") = 10 바이트 · 세그먼트 크기 11
getpid() = 6912 · ProcessHandle.current().pid() = 6912
qsort(자바 비교 함수) → [1, 2, 3, 5, 7, 9] · 비교 함수가 불린 횟수 10
```

- `"자바 FFM"`은 UTF-8로 한글 두 글자 6바이트 + 공백·FFM 4바이트 = 10바이트이고, 끝의 0까지 세그먼트는 11바이트예요.
- `getpid()`가 자바의 `ProcessHandle`과 같은 값을 돌려줬어요. 운영체제 함수를 바로 부른 거예요.

#### 자바 메서드를 C에 넘기기 — upcall

C 표준 정렬 함수 `qsort`는 비교 함수의 **포인터**를 받아요. `upcallStub`이 자바 메서드를 C가 부를 수 있는 함수 포인터로 만들어 줘요.

```java
static int compare(MemorySegment x, MemorySegment y) { return Integer.compare(x.get(JAVA_INT, 0), y.get(JAVA_INT, 0)); }

MemorySegment fp = linker.upcallStub(COMPARE_HANDLE,
        FunctionDescriptor.of(JAVA_INT, ADDRESS.withTargetLayout(JAVA_INT), ADDRESS.withTargetLayout(JAVA_INT)), arena);
qsort.invokeExact(arr, 6L, 4L, fp);          // void qsort(void *base, size_t n, size_t size, int (*cmp)(const void*, const void*))
```

C의 `qsort`가 자바 `compare`를 10번 불러 `[5, 3, 9, 1, 7, 2]`를 정렬했어요. JNI의 콜백(15-16)과 같은 일을 C 코드 없이 했어요. 함수 포인터는 `arena`가 닫힐 때 함께 무효가 돼요.

#### 구조체 — 레이아웃으로 모양을 알려 주기

C 구조체는 `MemoryLayout`으로 모양을 설명해요. `div_t div(int, int)`는 구조체 `{ int quot; int rem; }`를 **값으로** 돌려줘요(실습 ③).

```java
StructLayout DIV_T = MemoryLayout.structLayout(JAVA_INT.withName("quot"), JAVA_INT.withName("rem"));
VarHandle QUOT = DIV_T.varHandle(MemoryLayout.PathElement.groupElement("quot"));
MethodHandle div = linker.downcallHandle(libc.find("div").orElseThrow(), FunctionDescriptor.of(DIV_T, JAVA_INT, JAVA_INT));
MemorySegment r = (MemorySegment) div.invokeExact((SegmentAllocator) arena, 17, 5);   // 돌려받을 구조체 자리를 arena에서
```

```
div(17, 5) → quot=3 rem=2 · 레이아웃 [i4(quot)i4(rem)] (8 B)
```

레이아웃은 필드 이름, 크기, 정렬을 알고 있어서, `VarHandle`로 이름을 붙여 읽고 쓸 수 있어요. 큰 C 헤더를 손으로 옮기기는 힘드니, 실무에서는 **jextract** 도구가 C 헤더를 읽어 이런 레이아웃과 핸들을 자바 코드로 만들어 줘요.

**핵심 정리** — `Linker` + `SymbolLookup`(함수 주소) + `FunctionDescriptor`(규격표) → `downcallHandle`이 C 함수를 `MethodHandle`로. `upcallStub`은 자바 메서드를 C 함수 포인터로(실측 `qsort` 콜백 10번). 구조체는 `StructLayout` + `VarHandle`(실측 `div` → 3, 2). C 코드·접착 함수 없음, 큰 헤더는 jextract.

## 3. 힙 밖 메모리 — `Arena`와 `MemorySegment`

C와 주고받는 데이터는 GC가 옮기지 않는 **힙 밖 메모리**에 둬야 해요. 예전에는 `ByteBuffer.allocateDirect`(최대 2 GiB, 해제 시점을 GC에 맡김)나 `Unsafe.allocateMemory`(검사 없음, 15-18)를 썼어요. FFM은 이걸 `MemorySegment`와 `Arena`로 바꿨어요.

- **`MemorySegment`**: 메모리 한 덩어리(시작 주소 + 크기)예요. 읽고 쓸 때마다 **범위**를 검사해요.
- **`Arena`**: 세그먼트들의 **수명**과 **소유 스레드**를 정해요. 닫으면 그 안의 세그먼트가 모두 한꺼번에 해제되고 무효가 돼요.

| `Arena` | 해제 | 접근 스레드 |
|---|---|---|
| `Arena.ofConfined()` | `close()` 할 때(보통 `try`-with-resources) | 만든 스레드만 |
| `Arena.ofShared()` | `close()` 할 때 | 모든 스레드 |
| `Arena.ofAuto()` | 더 이상 닿지 않으면 GC가 | 모든 스레드 |
| `Arena.global()` | 해제 안 함 | 모든 스레드 |

안전장치가 실제로 막는지 해 봤어요(실습 ②).

```
400 B 할당 · [99] = 9801 · 주소 0x7f4220274850
범위 밖 [100] → IndexOutOfBoundsException
다른 스레드에서 읽기 → WrongThreadException
Arena를 닫은 뒤 읽기 → IllegalStateException: Already closed
Arena.ofShared()면 다른 스레드도 OK → 42
자바 배열도 세그먼트로: heap.isNative() = false · [2] = 30
```

C였다면 범위 밖 쓰기는 다른 데이터를 망가뜨리고, 해제 뒤 접근(use-after-free)은 엉뚱한 값을 읽거나 프로세스를 죽였을 거예요. FFM은 셋 다 **자바 예외**로 바꿨어요. 수명 검사는 매번 비싸게 하지 않아요. 한정(confined) 아레나는 소유 스레드만 닫을 수 있어서 검사가 싸고, 공유 아레나는 닫을 때 모든 스레드를 잠깐 멈추게 해서(핸드셰이크) 읽는 쪽 비용을 줄여요(🔎). 같은 API로 자바 배열(`MemorySegment.ofArray`)도 다룰 수 있어서, 힙 안이든 밖이든 코드를 하나로 쓸 수 있어요.

> [!example]- 🔮 예측해 보기: 퀴즈 2처럼 `try (Arena arena = Arena.ofConfined())` 안에서 만든 세그먼트를 바깥 변수에 담아 두면, 블록이 끝난 뒤 그 세그먼트의 메모리는 어떻게 될까요? 자바 객체(`MemorySegment`)는 아직 살아 있는데요. (클릭해서 정답 확인)
> **정답**: 메모리는 해제됐고, 세그먼트 객체는 "죽은 세그먼트"가 돼요. 읽으면 `IllegalStateException: Already closed`예요.
> **해설**: `MemorySegment` 자바 객체와 그것이 가리키는 힙 밖 메모리는 수명이 따로예요. 객체는 참조가 있는 한 GC가 안 치우지만, 메모리는 `Arena`가 닫히는 순간 운영체제에 돌려줘요. 그래서 FFM은 접근할 때마다 "이 세그먼트의 아레나가 살아 있나(`scope().isAlive()`)"를 확인해요. C의 매달린 포인터(dangling pointer)가 자바에서는 예외가 되는 이유예요. 실측에서 닫은 뒤 읽기가 그 예외였어요.

**핵심 정리** — `MemorySegment` = 힙 밖(또는 배열) 메모리 + 범위 검사. `Arena` = 수명·스레드 규칙(confined·shared·auto·global). 실측: 범위 밖 → `IndexOutOfBoundsException`, 다른 스레드 → `WrongThreadException`, 닫은 뒤 → `IllegalStateException`. C의 메모리 실수를 예외로.

## 4. 비용 — JNI와 비교

직접 빌드한 평범한 C 함수(`int add(int, int)`, `long sum(const int*, int)` — JNI 이름 규칙 없음)를 5,000만 번 불렀어요(실습 ④, 같은 기계에서 15-16의 JNI는 7.48 ns).

```
add 1번: 자바 0.25 ns · FFM(static final 핸들) 7.35 ns · FFM critical 2.21 ns · FFM(지역 변수 핸들) 8.14 ns
int 100만 개 합: 자바 배열 루프 159 µs · C sum(힙 밖) 298 µs · C sum(자바 배열 직접, critical) 309 µs · 자바로 힙 밖 읽기 148 µs
```

- **기본 downcall은 JNI와 비슷해요**(7.35 ns vs 7.48 ns). 둘 다 스레드 상태를 "자바"에서 "네이티브"로 바꾸고 돌아올 때 세이프포인트를 확인하니까요.
- **`Linker.Option.critical(…)`을** 주면 2.21 ns로 3배 빨라졌어요. "이 함수는 아주 짧고, 막히지 않고, 자바로 다시 부르지 않는다"고 약속하면 상태 전환을 생략해요. `critical(true)`면 자바 배열(힙 세그먼트)을 **복사 없이** 넘길 수도 있어요. JNI의 `GetPrimitiveArrayCritical`(15-16)을 안전하게 쓰는 셈이에요. 대신 약속을 어기면(오래 걸리면) 그동안 GC가 기다려야 해요.
- **핸들은 `static final`에** 두세요. JIT이 상수로 보고 호출을 최적화해요(15-07). 지역 변수에 둔 핸들은 조금 더 느렸어요(8.14 ns). 처음 측정에서 핸들을 지역 변수로만 쓰자 19 ns가 나오기도 했어요.
- **배열 계산은 여전히 자바가 빨라요.** 자바 루프(159 µs)와 자바로 힙 밖 세그먼트를 읽기(148 µs)가 C `sum`(약 300 µs)보다 빨랐어요. FFM의 목적도 속도가 아니라 **자바로 할 수 없는 일을, 안전하고 쉽게** 하는 거예요.

**핵심 정리** — FFM downcall ≈ JNI(7.35 vs 7.48 ns), `critical` 옵션이면 2.21 ns + 자바 배열 무복사(짧은 함수만). 핸들은 `static final`. 배열 계산은 자바 루프·세그먼트 읽기가 C보다 빨랐음.

## 5. 왜 여전히 "제한된 기능"인가

FFM의 메모리 API(`Arena`, `MemorySegment`)는 누구나 쓸 수 있지만, C 함수를 연결하는 기능(`Linker.downcallHandle`, `upcallStub`, `SymbolLookup.libraryLookup`, 그리고 임의 주소의 세그먼트 크기를 바꾸는 `reinterpret`)은 **제한된 메서드**예요. 허락 없이 부르면 JNI와 같은 경고가 나와요(실습 ⑤).

```
WARNING: A restricted method in java.lang.foreign.Linker has been called
WARNING: java.lang.foreign.Linker::downcallHandle has been called by FfmDemo in an unnamed module (file:/…/out/)
WARNING: Use --enable-native-access=ALL-UNNAMED to avoid a warning for callers in this module
WARNING: Restricted methods will be blocked in a future release unless native access is enabled
```

이유는 1절의 "비유가 깨지는 지점"이에요. 규격표가 실제 C 함수와 다르면 JVM이 알아챌 방법이 없어요. C 함수가 받은 포인터 너머를 쓰거나, 이미 해제한 메모리를 C가 붙잡고 있다가 쓰는 것도 막을 수 없어요. FFM은 **자바 쪽의 실수**(범위, 수명, 스레드)를 막아 주지만, **C 쪽과의 약속**은 여전히 프로그래머 책임이에요. 그래서 "이 모듈은 네이티브 코드를 쓴다"를 `--enable-native-access`로 밝히게 해요. JNI와 같은 무결성 정책이에요(15-16의 JEP 472).

**핵심 정리** — 메모리 API는 자유, 연결 기능(`downcallHandle`·`upcallStub`·`libraryLookup`·`reinterpret`)은 제한된 메서드 → 허락 없으면 경고(실측). FFM이 막는 건 자바 쪽 실수, C와의 약속(규격표·포인터 수명)은 여전히 프로그래머 책임.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `Linker` + `SymbolLookup` + `FunctionDescriptor` → `downcallHandle` = C 함수를 `MethodHandle`로(C 접착 코드 없음)
> 2. `upcallStub` = 자바 메서드를 C 함수 포인터로(실측 `qsort` 콜백)
> 3. 구조체 = `StructLayout` + `VarHandle`, 큰 헤더는 jextract
> 4. `MemorySegment`(범위 검사) + `Arena`(수명·스레드) → 범위 밖·다른 스레드·닫은 뒤 = 예외
> 5. 비용: downcall ≈ JNI(7.35 ns), `critical`이면 2.21 ns·배열 무복사 — 핸들은 `static final`
> 6. 연결 기능은 제한된 메서드 → `--enable-native-access`
> 7. 자바 22 정식(JEP 454) — 새로 만든다면 JNI보다 FFM

## 7. ✅ 스스로 설명해 보기

- [ ] FFM으로 C 함수를 부르는 데 필요한 세 가지 재료를 말할 수 있다
- [ ] JNI와 비교해 FFM에서 필요 없어진 것을 말할 수 있다
- [ ] `Arena` 네 종류의 차이를 수명과 스레드로 설명할 수 있다
- [ ] FFM이 막아 주는 실수와 막아 주지 못하는 실수를 구별할 수 있다
- [ ] `Linker.Option.critical`이 무엇을 줄이고 어떤 조건에서만 써야 하는지 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. FFM으로 C 함수를 부르려면 JNI처럼 `Java_클래스_메서드` 이름의 C 접착 함수를 만들어야 한다
> B. `Arena.ofConfined()`로 만든 세그먼트를 다른 스레드에서 읽으면 `WrongThreadException`이 난다
> C. `Arena`를 닫은 뒤에도 세그먼트 자바 객체를 붙잡고 있으면 메모리도 해제되지 않는다
> D. `Linker.downcallHandle`은 허락 없이 부르면 자바 25에서 경고가 나는 제한된 메서드다
> E. FFM의 범위·수명 검사 덕분에 규격표를 틀리게 적어도 JVM은 절대 죽지 않는다
> **정답**: B, D
> **해설**: FFM은 평범한 C 함수를 그대로 불러요(A). 메모리는 `Arena`가 닫힐 때 해제되고, 남은 세그먼트 객체는 접근하면 예외예요(C). 규격표가 틀리면 C 쪽에서 잘못된 메모리를 만질 수 있어 JVM이 죽을 수 있어요. 그래서 제한된 기능이에요(E).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> import java.lang.foreign.*;
>
> import static java.lang.foreign.ValueLayout.JAVA_INT;
>
> public class Quiz {
>     public static void main(String[] args) {
>         MemorySegment kept;
>         try (Arena arena = Arena.ofConfined()) {
>             MemorySegment s = arena.allocate(JAVA_INT, 4);      // int 4개
>             s.setAtIndex(JAVA_INT, 3, 7);
>             MemorySegment tail = s.asSlice(8);                  // 8바이트째부터 끝까지
>             tail.set(JAVA_INT, 0, 5);
>             System.out.print(s.byteSize() + " " + tail.byteSize() + " "
>                     + s.getAtIndex(JAVA_INT, 2) + " " + s.getAtIndex(JAVA_INT, 3) + " ");
>             kept = tail;
>         }
>         System.out.println(kept.scope().isAlive());
>     }
> }
> ```
> **정답**: `16 8 5 7 false`
> **해설**: `int` 4개 = 16바이트예요. `asSlice(8)`은 **복사가 아니라** 같은 메모리의 8바이트째부터 끝까지(8바이트)를 가리키는 창이에요. 그래서 `tail`의 0번째에 쓴 5는 `s`의 인덱스 2(바이트 8)에 보이고, 인덱스 3의 7은 그대로예요. 조각도 원래 세그먼트와 같은 아레나에 속해서, 블록이 끝나 아레나가 닫히면 `tail`도 죽어요(`isAlive()` = `false`). 메모리 API만 썼으니 `--enable-native-access` 없이도 경고가 없어요. 세 번 실행해 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[15-18_Unsafe의_역사와_퇴장|15-18 Unsafe의 역사와 퇴장]] — JDK 안팎에서 20년 넘게 쓰인 `sun.misc.Unsafe`가 무엇을 했고, `VarHandle`과 FFM이 그 자리를 어떻게 대신해서 이제 퇴장하게 됐는지 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(downcall이 만들어지는 과정, 공유 아레나를 닫는 방법, `reinterpret`과 크기 0 세그먼트, jextract) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/15-17/` (`FfmDemo.java` — ① libc 호출·`qsort` 콜백, ② 세그먼트 안전장치, ③ `div` 구조체, ④ 비용(`native/plain.c`를 gcc로 빌드), ⑤ 경고, 퀴즈 확인 `quiz/Quiz.java`).

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/15-17
> javac -d out FfmDemo.java && java --enable-native-access=ALL-UNNAMED -Dstdout.encoding=UTF-8 -cp out FfmDemo
> javac -d quiz/qout quiz/Quiz.java && java -cp quiz/qout Quiz
> ```
> **변형 과제**
> 1. `strlen`의 규격표를 일부러 `FunctionDescriptor.of(JAVA_INT, ADDRESS)`로 바꿔 보세요. 결과가 맞나요? 반환형이 `long`인 함수를 `int`로 받으면 언제 틀릴까요?
> 2. libc의 `gettimeofday`나 `clock_gettime`을 불러 보세요. 구조체를 **포인터로** 넘겨 채워 받는 함수예요. `StructLayout`을 어떻게 만들어야 할까요?
> 3. `Arena.ofAuto()`로 큰 세그먼트를 계속 만들고 참조를 버리면 메모리가 언제 돌아오나요? `ofConfined`와 비교해 보세요.

### 🔬 내부 동작

#### downcall이 만들어지는 과정

`downcallHandle`을 부르면 FFM은 규격표를 보고 그 플랫폼의 호출 규약(리눅스 x64는 System V AMD64 ABI — 정수 인자는 `rdi`, `rsi`, …, 실수는 `xmm0`…, 작은 구조체는 레지스터 둘로)에 맞춰 인자를 어디에 둘지 계산해요. 그다음 그 배치대로 인자를 옮기고, 스레드 상태를 바꾸고, C 함수를 부르는 작은 기계어 조각(**다운콜 스텁**)을 JVM이 만들어요. `MethodHandle`은 이 스텁을 부르는 체인이고, 핸들이 `static final`이면 C2가 체인 전체를 인라인해서 결국 스텁 호출 하나만 남아요. JNI처럼 C 쪽에 따로 컴파일한 접착 코드가 필요 없는 이유예요. `div`처럼 구조체를 값으로 돌려받으면 스텁이 레지스터의 값을 `SegmentAllocator`가 준 자리에 써 줘요.

#### 공유 아레나를 닫는 방법

한정 아레나는 소유 스레드만 접근·종료하니, 접근할 때 "닫혔나"를 보는 것만으로 충분해요. 공유 아레나는 스레드 A가 읽는 도중 스레드 B가 닫으면 A가 해제된 메모리를 읽을 수 있어요. 매 접근마다 잠금을 걸면 너무 느리니, FFM은 반대로 **닫는 쪽**이 비싸게 해요. 닫을 때 JVM이 모든 스레드와 핸드셰이크(잠깐 멈추게 해 상태 확인)를 해서, 지금 그 세그먼트에 접근하는 중인 스레드가 있으면 닫기를 실패시키거나 기다려요. 그래서 공유 아레나는 "자주 닫지 않는" 용도에 맞아요.

#### `reinterpret`과 크기 0 세그먼트

C 함수가 포인터를 돌려주면 FFM은 그 크기를 알 수 없어서 **크기 0** 세그먼트로 받아요. 읽으려고 하면 범위 밖이라 예외예요. 크기를 아는 프로그래머가 `segment.reinterpret(크기)`로 늘려야 하는데, 이게 C와의 약속을 믿는 일이라 **제한된 메서드**예요. 아레나를 붙여 `reinterpret(크기, arena, 해제함수)`로 "이 C 메모리는 이 아레나가 닫힐 때 `free`하라"고 정할 수도 있어요. 이게 FFM이 C 라이브러리가 할당한 메모리의 수명을 자바 쪽으로 끌어오는 방법이에요.

#### jextract

C 헤더가 크면(OpenSSL, SQLite, 그래픽 라이브러리) 함수마다 규격표를 손으로 쓰기 어려워요. 오픈JDK 프로젝트의 **jextract** 도구는 C 헤더를 읽어 함수마다 `MethodHandle`, 구조체마다 레이아웃과 접근자를 담은 자바 소스를 만들어 줘요. JDK에 들어 있지 않고 따로 받아요. 손으로 쓴 규격표가 틀리는 실수(5절)를 크게 줄여 줘요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 14~16 | Foreign-Memory Access API(인큐베이터) | JEP 370, 383, 393 |
| 16 | Foreign Linker API(인큐베이터) | JEP 389 |
| 17~18 | 둘을 합친 FFM API(인큐베이터) | JEP 412, 419 |
| 19\~21 | 프리뷰 1\~3차 — `Arena` 중심으로 정리 | JEP 424, 434, 442 |
| 22 | **정식** | JEP 454 |
| 24 | 네이티브 접근 경고가 JNI까지 확대 | JEP 472 |

### 🔁 다른 언어로 치면

- **파이썬**: `ctypes`가 가장 가까워요. C 코드 없이 라이브러리를 열고 함수의 인자·반환 형을 적어 부르고(`argtypes`, `restype`), `CFUNCTYPE`으로 파이썬 함수를 콜백으로 넘겨요. 다만 메모리 수명·스레드 검사는 FFM만큼 엄격하지 않아요.
- **C#(.NET)**: P/Invoke(`[DllImport]`/`[LibraryImport]`)로 선언만 하면 런타임이 연결해요. `Span<T>`와 `NativeMemory`가 `MemorySegment`와 비슷한 역할이에요. 자바의 FFM은 이 편리함을 따라잡으면서 수명 관리(`Arena`)를 더 명시적으로 만들었어요.
- **Rust**: `extern "C"` 블록으로 C 함수를 선언하고 `unsafe` 블록 안에서 불러요. "C와의 약속은 프로그래머 책임"을 `unsafe` 키워드로 코드에 드러내는 게, FFM이 `--enable-native-access`로 모듈 단위에서 드러내는 것과 같은 생각이에요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "FFM은 JNI보다 훨씬 빠르다"
> **사실**: 기본 downcall은 JNI와 비슷해요(실측 7.35 vs 7.48 ns). FFM의 장점은 C 접착 코드가 필요 없고, 메모리를 안전하게 다루고, `critical` 같은 선택지가 있다는 거예요. 속도만 보고 옮길 일은 아니에요.

> [!bug] 🙅 흔한 오해: "FFM을 쓰면 네이티브 코드도 안전해진다"
> **사실**: FFM이 막는 건 **자바 쪽**에서 세그먼트를 잘못 쓰는 실수예요. C 함수 안의 버그, 틀린 규격표, C가 붙잡은 포인터의 수명은 막지 못해요. 그래서 연결 기능은 여전히 허락이 필요한 제한된 기능이에요.

> [!bug] 🙅 흔한 오해: "힙 밖 메모리는 GC와 무관하니 신경 쓸 필요 없다"
> **사실**: GC가 치워 주지 않는다는 뜻이라 **직접** 수명을 관리해야 해요. `Arena.global()`이나 닫지 않은 아레나는 새요. 그리고 힙 밖 메모리도 프로세스 메모리라 컨테이너 한도에 포함돼요(15-11). NMT의 `Other` 항목이나 `Internal`로 확인하세요.

### 🏭 20년차 실무 노트

- **JNI 코드를 새로 짜야 할 일이 생기면 FFM으로 시작하세요.** 자바 22 이상이 기준이라면 C 접착 코드, 플랫폼별 빌드, `javac -h` 단계가 모두 사라져요. 운영체제 API(예: `mmap`, `ioctl`, `sendfile` 변형), 하드웨어 SDK, 성숙한 C 라이브러리를 감싸는 일에 잘 맞아요.
- **아레나는 작업 단위로.** 요청 하나, 파일 하나, 배치 하나처럼 끝이 분명한 단위마다 `try (Arena arena = Arena.ofConfined())`로 열고 닫으면, 그 안에서 만든 C 메모리가 한 번에 정리돼요. `Arena.global()`은 프로그램 내내 쓰는 상수 데이터에만.
- **규격표는 사람이 쓰지 말고 jextract로**, 또는 최소한 C 헤더와 나란히 두고 리뷰하세요. `size_t`, `long`의 크기는 플랫폼마다 달라요(윈도에서 `long`은 32비트).
- **경고를 미리 정리하세요.** 네이티브 접근을 하는 모듈을 `--enable-native-access=모듈1,모듈2`로 명시해 두면, 어떤 라이브러리가 몰래 네이티브 코드를 쓰기 시작했을 때 바로 보여요.

> [!danger] 🔥 실무 사고 — 개발 PC에선 되는데 윈도 서버에서 값이 이상했어요
> **증상**: 하드웨어 장비의 C SDK를 FFM으로 감쌌어요. 리눅스 개발 환경의 테스트는 모두 통과했는데, 고객사 윈도 서버에서 장비 일련번호가 가끔 엉뚱한 큰 수로 나오고, 드물게 JVM이 `EXCEPTION_ACCESS_VIOLATION`으로 죽었어요.
> **원인**: SDK 헤더의 `unsigned long serial;` 필드를 레이아웃에 `JAVA_LONG`(8바이트)으로 적었어요. 리눅스 x64에서 C `long`은 8바이트라 맞았지만, 윈도 x64에서는 **4바이트**예요. 윈도에서는 구조체의 필드 오프셋이 모두 어긋나 뒤 필드를 읽었고, 구조체 크기도 달라 SDK가 우리가 잡은 메모리 너머에 썼어요. 범위 검사는 자바 쪽 접근만 막아 주니, C SDK의 쓰기는 막지 못했어요.
> **해결**: 레이아웃을 손으로 쓰지 않고 플랫폼별로 jextract가 만든 코드를 쓰게 바꿨어요. CI에 윈도 빌드·테스트를 추가했어요.
> **교훈**: FFM의 안전장치는 "자바가 아는 범위" 안에서만 동작해요. C와의 규격표가 틀리면 JNI와 똑같이 위험해요. C 타입의 크기는 플랫폼에 따라 다르다는 걸 잊지 마세요.

### 🎤 면접 포인트

> [!question]- Q. FFM API는 무엇이고 JNI와 어떻게 다른가요?
> **답변 뼈대**: FFM API는 자바 22에서 정식이 된 `java.lang.foreign` 패키지로, 네이티브 함수 호출과 힙 밖 메모리 접근을 표준화한 API입니다. `Linker`에 함수 주소와 인자·반환 형을 적은 `FunctionDescriptor`를 주면 C 함수를 `MethodHandle`로 만들어 주고, `upcallStub`으로 자바 메서드를 C 함수 포인터로 넘길 수 있습니다. JNI는 C 쪽에 이름 규칙을 맞춘 접착 함수를 따로 작성하고 빌드해야 했지만, FFM은 평범한 C 라이브러리를 자바 코드만으로 부릅니다. 메모리는 `MemorySegment`와 `Arena`로 다루는데, 범위 검사와 아레나 기반의 수명·스레드 검사 덕분에 범위 밖 접근, 해제 후 접근, 다른 스레드 접근이 JVM 충돌이 아니라 예외가 됩니다. 호출 비용은 기본적으로 JNI와 비슷하고, 짧은 함수에는 `critical` 옵션으로 더 줄일 수 있습니다. 다만 규격표가 틀리거나 C 코드에 버그가 있으면 여전히 위험해서 연결 기능은 `--enable-native-access`가 필요한 제한된 기능입니다.
> **꼬리 질문** → "`Arena`를 닫으면 무슨 일이 일어나나요?" → 그 아레나로 할당한 모든 세그먼트의 메모리가 한꺼번에 해제되고, 세그먼트 객체는 남아 있어도 접근하면 `IllegalStateException`이 납니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18 x86_64, glibc, gcc 13.3): `FfmDemo.java`(① `strlen`·`getpid`·`qsort` upcall 10번, ② 범위·스레드·수명 예외와 `ofShared`·`ofArray`, ③ `div(17, 5)` → 3·2와 `[i4(quot)i4(rem)]`, ④ 5,000만 번 — 자바 0.25, FFM 7.35, critical 2.21, 지역 핸들 8.14 ns, 100만 개 합 159·298·309·148 µs, ⑤ `Linker::downcallHandle` 경고 4줄), 퀴즈 2(`16 8 5 7 false`, 세 번)
- `java.lang.foreign` API 문서(JDK 25 — `Linker`, `Linker.Option.critical`, `Arena`, `MemorySegment.reinterpret`, 제한된 메서드 목록)
- JEP 454(Foreign Function & Memory API, JDK 22), JEP 370, 383, 389, 393, 412, 419, 424, 434, 442, 472
- 15-16의 JNI 측정(같은 기계, `add` 7.48 ns)
