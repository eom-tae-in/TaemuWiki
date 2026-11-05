---
id: "06-02"
title: Throwable 계층
part: "[[06-00_예외_처리_지도]]"
level: 1
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[06-01_예외란]]", "[[04-09_상속과_super]]"]
aliases: [Throwable, Error, Exception, RuntimeException, 예외 계층, exception hierarchy, checked exception, unchecked exception, VirtualMachineError, OutOfMemoryError, StackOverflowError, LinkageError, getMessage, getCause, getStackTrace, initCause, fillInStackTrace, 예외 원인, cause]
tags: [java/exception, level/1]
---

# 06-02. Throwable 계층 — `Error`, `Exception`, `RuntimeException`

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 예외는 실패를 별도의 통로로 던지는 장치라는 걸 봤어요([[06-01_예외란|06-01]]). 그런데 "파일이 없음", "배열 범위를 벗어남", "메모리가 부족함"은 같은 종류의 실패일까요?
> **이 노트**에서는 자바가 실패를 어떻게 **분류**하는지 봐요. 던질 수 있는 모든 것의 조상 `Throwable`, 그리고 그 아래 세 갈래 `Error`·`RuntimeException`·나머지 `Exception`이 각각 무엇을 뜻하는지, 자주 만나는 예외들이 어디에 속하는지를 실제로 족보를 따라 올라가며 확인해요. 그리고 모든 예외 객체가 담고 있는 네 가지 정보(종류·메시지·스택 트레이스·원인)를 해부해요.
> **다음**에는 이 예외들을 실제로 잡는 문법, `try`-`catch`-`finally`의 실행 흐름을 봐요: [[06-03_try-catch-finally|06-03 try-catch-finally]]
>
> **본편** 약 15분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌱 Lv1

## 1. 한 문장으로, 그리고 비유

> **자바에서 던질 수 있는 모든 것은 `Throwable`의 자손이에요. 그 아래는 세 갈래로 나뉘어요. 프로그램이 감당할 수 없는 심각한 문제 `Error`, 대개 코드의 실수인 `RuntimeException`, 그리고 프로그램 바깥 사정으로 언제든 생길 수 있어서 컴파일러가 처리를 강제하는 나머지 `Exception`이에요.**

> [!tip] 🏭 자바 공장 비유 — 사고 보고서의 세 가지 분류
> 공장의 사고 보고서는 세 칸 중 하나에 표시해요.
> - **설비 붕괴**(`Error`): 정전, 창고가 꽉 참(메모리 부족), 작업대가 무너짐(스택 넘침). 작업자가 현장에서 수습할 수 있는 일이 아니에요.
> - **작업 실수**(`RuntimeException`): 빈 상자를 열려고 함(`null`), 10칸짜리 선반의 11번째 칸(범위 초과). 수습보다 **작업 방법을 고쳐야** 하는 일이에요.
> - **외부 사정**(그 밖의 `Exception`): 납품 트럭이 안 옴(파일 없음), 거래처 전화가 끊김(네트워크). 실수가 아니어도 생기니 **대응 절차를 미리 마련**해 둬야 해요. 그래서 공장장(컴파일러)이 "대응 절차를 적었냐"고 확인해요.
>
> **비유가 깨지는 지점**: 이 분류는 **클래스 상속**으로 정해져 있어서 가끔 직관과 어긋나요. `RuntimeException`은 `Exception`의 **자식**인데 성격은 정반대(unchecked)라서, `catch (Exception e)`는 외부 사정과 작업 실수를 **둘 다** 잡아요(4절).

## 2. 왜 필요할까 — 분류가 있어야 골라서 잡을 수 있어요

실패의 종류에 따라 대응이 달라요.

- 사용자가 입력한 파일이 없으면 → "파일을 다시 선택하세요"라고 **안내하고 계속**
- 코드에 `null` 버그가 있으면 → 잡아서 숨길 게 아니라 **고쳐야** 함
- 메모리가 바닥났으면 → 그 자리에서 할 수 있는 게 거의 없음. **빨리 알리고 재시작**

`catch`는 **타입**으로 예외를 골라 잡아요. 그래서 예외의 클래스 계층이 곧 "무엇을 어떻게 다룰지"의 분류표예요. 그리고 이 계층은 컴파일러가 "이 실패에 대한 처리를 반드시 적어야 하는가"(checked/unchecked)를 정하는 기준이기도 해요.

## 3. 계층 지도 — 족보를 따라 올라가 보기

```mermaid
flowchart TB
    T["Throwable"] --> E["Error<br>(unchecked)"]
    T --> X["Exception<br>(checked)"]
    X --> R["RuntimeException<br>(unchecked)"]
    E --> VM["VirtualMachineError<br>OutOfMemoryError · StackOverflowError"]
    E --> LE["LinkageError<br>NoClassDefFoundError · ExceptionInInitializerError"]
    E --> AE["AssertionError"]
    R --> R1["NullPointerException · ArithmeticException<br>ClassCastException · IllegalStateException"]
    R --> R2["IllegalArgumentException<br>└ NumberFormatException"]
    R --> R3["IndexOutOfBoundsException<br>└ ArrayIndexOutOfBoundsException"]
    X --> C1["IOException<br>└ FileNotFoundException"]
    X --> C2["InterruptedException · ReflectiveOperationException<br>└ ClassNotFoundException"]
    classDef err fill:#FFE3E3,stroke:#C92A2A,color:#1F2328
    classDef unchecked fill:#FFF3BF,stroke:#F59F00,color:#1F2328
    classDef checked fill:#E7F5FF,stroke:#1971C2,color:#1F2328
    class E,VM,LE,AE err
    class R,R1,R2,R3 unchecked
    class X,C1,C2 checked
```

실습 `Family.java`로 자주 만나는 예외의 부모를 `Throwable`까지 따라 올라가 보면:

```text
unchecked  NullPointerException → RuntimeException → Exception → Throwable
unchecked  ArrayIndexOutOfBoundsException → IndexOutOfBoundsException → RuntimeException → Exception → Throwable
unchecked  NumberFormatException → IllegalArgumentException → RuntimeException → Exception → Throwable
unchecked  UncheckedIOException → RuntimeException → Exception → Throwable
checked    IOException → Exception → Throwable
checked    FileNotFoundException → IOException → Exception → Throwable
checked    InterruptedException → Exception → Throwable
checked    ClassNotFoundException → ReflectiveOperationException → Exception → Throwable
Error      OutOfMemoryError → VirtualMachineError → Error → Throwable
Error      StackOverflowError → VirtualMachineError → Error → Throwable
Error      NoClassDefFoundError → LinkageError → Error → Throwable
Error      AssertionError → Error → Throwable
```

`java.base` 모듈의 공개 예외 클래스를 전부 세어 보면(실습 `Census.java`, JDK 25):

```text
Error 계열 29, RuntimeException 계열(unchecked) 102, 그 밖의 Exception(checked) 121
```

## 4. 세 갈래를 하나씩

### `Error` — 프로그램이 감당할 수 없는 문제

`Error`의 Javadoc은 "**합리적인 애플리케이션이 잡으려 하지 말아야 할** 심각한 문제"라고 정의해요.

| 하위 계열 | 대표 | 보통의 원인 |
|---|---|---|
| `VirtualMachineError` | `OutOfMemoryError`, `StackOverflowError` | 메모리 누수·과도한 사용, 끝없는 재귀(03-16) |
| `LinkageError` | `NoClassDefFoundError`, `ExceptionInInitializerError` | 클래스패스 문제, `static` 초기화 실패(04-05) |
| `AssertionError` | `assert` 실패 | 개발 중 불변식 검사 → [[06-13_assert와_방어적_프로그래밍\|06-13 assert와 방어적 프로그래밍]] |

잡을 **수는** 있어요(실습 `CatchErrors.java`, `-Xmx64m`).

```text
StackOverflowError 잡음: 깊이 약 22173 에서
OutOfMemoryError 잡음: Java heap space
프로그램은 계속 돌아요 — 하지만 이 상태를 믿어도 될까요?
```

문제는 **잡은 뒤**예요. 메모리가 바닥난 순간 다른 스레드도 할당에 실패하고 있었을 수 있고, 반쯤 실행된 코드가 객체를 망가진 상태로 남겼을 수도 있어요. 그래서 `Error`는 "잡아서 계속"이 아니라 "**기록하고, 빨리 끝내고, 다시 시작**"이 원칙이에요 → [[06-14_Error_들여다보기|06-14 Error 들여다보기]]

### `RuntimeException` — 대개 코드의 실수 (unchecked)

`NullPointerException`, `ArrayIndexOutOfBoundsException`, `ArithmeticException`, `ClassCastException`, `IllegalArgumentException`(잘못된 인자), `IllegalStateException`(지금 상태에서는 할 수 없는 호출), `UnsupportedOperationException`(불변 리스트에 `add`, 04-20), `ConcurrentModificationException`.

대부분 **코드를 고치면 생기지 않는** 실패예요. 그래서 컴파일러가 처리를 강제하지 않아요(unchecked). 매 줄마다 `NullPointerException`을 잡으라고 하면 코드가 쓸 수 없게 되니까요. 단, `NumberFormatException`처럼 **외부 입력을 해석할 때** 나는 것은 경계에서 잡아 안내 메시지로 바꾸는 게 맞아요.

### 그 밖의 `Exception` — 바깥 사정 (checked)

`IOException`(파일·네트워크), `InterruptedException`(스레드 중단 요청 → [[13-04_스레드_제어|13-04 스레드 제어]]), `SQLException`, `ClassNotFoundException`. 코드가 완벽해도 **환경 때문에** 생길 수 있는 실패예요. 그래서 컴파일러가 "처리하거나(`catch`), 위로 넘긴다고 선언하라(`throws`)"고 **강제**해요. 이 선택이 맞았는지는 자바의 오랜 논쟁거리예요 → [[06-04_checked_vs_unchecked|06-04 checked vs unchecked]]

> [!warning] ⚠️ 함정: `catch (Exception e)`는 버그까지 잡아요
> `RuntimeException`은 `Exception`의 자식이라, "파일 읽기 실패를 처리하려고" 쓴 `catch (Exception e)`가 `NullPointerException` 같은 **버그도 함께 삼켜요.** 그러면 버그가 "파일 읽기 실패" 메시지 뒤에 숨어요. 처리하려는 예외만 **구체적인 타입**으로 잡으세요(`catch (IOException e)`). 반대로 `catch (Exception e)`로는 `Error`가 잡히지 않아요. 모든 것을 잡는 건 `catch (Throwable t)`뿐이고, 그건 더 위험해요(🔎 실무 사고).

## 5. 예외 객체 해부 — 무엇을 담고 있나

모든 `Throwable`은 네 가지를 담아요(실습 `Anatomy.java`).

```java
static void level3() { throw new IllegalStateException("재고가 음수예요: -3"); }
static void level1() {
    try { level2(); }
    catch (IllegalStateException e) { throw new RuntimeException("주문 처리 실패", e); }   // 원인으로 감싸기
}
```

```text
toString()      : java.lang.RuntimeException: 주문 처리 실패
getMessage()    : 주문 처리 실패
getCause()      : java.lang.IllegalStateException: 재고가 음수예요: -3
스택 트레이스   : [level1:7, main:21]
원인의 맨 위    : Anatomy.level3(Anatomy.java:3)
메시지 없는 예외: toString=java.lang.Exception, getMessage=null
```

| 정보 | 메서드 | 내용 |
|---|---|---|
| **종류** | `getClass()` | 예외 클래스. `catch`가 고르는 기준 |
| **메시지** | `getMessage()` | 사람이 읽을 설명. 없으면 `null`. `toString()`은 `클래스명: 메시지` |
| **스택 트레이스** | `getStackTrace()` | 예외 객체가 **만들어진** 순간의 호출 스택 |
| **원인** | `getCause()` | 이 예외를 일으킨 다른 예외(예외 연결) → [[06-08_사용자_정의_예외와_예외_체이닝\|06-08 사용자 정의 예외와 예외 체이닝]] |
| (억제된 예외) | `getSuppressed()` | 정리 중에 난 추가 예외 → [[06-06_try-with-resources\|06-06 try-with-resources]] |

> [!example]- 🔮 예측해 보기: 스택 트레이스의 맨 위는 어디일까? (클릭해서 정답 확인)
> ```java
> static final IllegalStateException PREMADE = make();
> static IllegalStateException make() { return new IllegalStateException("미리 만든 예외"); }
> static void throwPremade() { throw PREMADE; }
> // throwPremade()를 호출해 잡은 뒤 e.getStackTrace()[0].getMethodName()은?
> ```
> **정답**: `make`예요. `throwPremade`가 아니에요.
> **해설**: 스택 트레이스는 `throw`할 때가 아니라 **예외 객체를 만들 때**(생성자 안의 `fillInStackTrace()`) 찍혀요. 그래서 예외를 미리 만들어 두고 여기저기서 던지면, 스택 트레이스가 엉뚱한 곳을 가리켜요. 예외는 **던지는 자리에서 새로 만드는** 게 원칙이에요.

**핵심 정리** — `Throwable` 아래 세 갈래: `Error`(잡지 말고 기록·재시작), `RuntimeException`(코드를 고칠 실수, unchecked), 그 밖의 `Exception`(바깥 사정, checked — 컴파일러가 처리 강제). 예외 객체는 종류·메시지·스택 트레이스(만든 곳)·원인을 담아요.

## 6. 계층에 관한 컴파일 규칙 (실습 `rules/`)

| 상황 | javac 메시지(JDK 25) |
|---|---|
| `Throwable`이 아닌 값을 던짐 | `incompatible types: String cannot be converted to Throwable` |
| 제네릭 클래스가 예외를 상속 | `a generic class may not extend java.lang.Throwable` |
| 부모 타입 `catch` 뒤에 자식 타입 `catch` | `exception FileNotFoundException has already been caught` |
| `try` 안에서 날 수 없는 checked 예외를 `catch` | `exception IOException is never thrown in body of corresponding try statement` |

마지막 규칙은 checked 예외에만 적용돼요. `RuntimeException` 계열과 `Exception`·`Throwable` 자체는 `try` 안에서 던지는 코드가 없어도 잡을 수 있어요(`R5`). 언제든 날 수 있는 것들이니까요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 던질 수 있는 모든 것 = `Throwable`의 자손. `throw`는 `Throwable`만
> 2. `Error`: JVM·환경의 심각한 문제(OOM, StackOverflow, 링크 오류). 잡을 수는 있지만 **기록하고 재시작**
> 3. `RuntimeException`: 대개 코드의 실수(NPE, IAE, ISE, 범위 초과). unchecked — 컴파일러가 강제 안 함
> 4. 그 밖의 `Exception`: 바깥 사정(I/O, 인터럽트, DB). checked — 잡거나 `throws`로 넘기라고 컴파일러가 강제
> 5. `RuntimeException`은 `Exception`의 자식 → `catch (Exception e)`는 버그도 잡음. 구체적인 타입으로 잡기
> 6. 예외 객체 = 종류 + 메시지 + 스택 트레이스(**만든** 곳) + 원인(+ 억제된 예외)
> 7. 제네릭 예외 클래스 불가, 부모 `catch`가 먼저면 자식 `catch`는 오류

## 8. ✅ 스스로 설명해 보기

- [ ] `Error`·`RuntimeException`·그 밖의 `Exception`의 차이를 공장 비유로 설명할 수 있다
- [ ] `catch (Exception e)`가 위험한 이유를 계층 구조로 설명할 수 있다
- [ ] 예외 객체가 담는 네 가지 정보를 말할 수 있다
- [ ] 스택 트레이스가 "만든 곳"에서 찍힌다는 게 무슨 뜻인지 말할 수 있다

> [!example]- 🧩 퀴즈 1: 분류해 보세요 (클릭해서 정답 확인)
> `UncheckedIOException`, `FileNotFoundException`, `NumberFormatException`, `ExceptionInInitializerError`, `InterruptedException`, `ConcurrentModificationException` — 각각 `Error` / unchecked / checked 중 무엇일까요?
>
> **정답**: `UncheckedIOException` unchecked · `FileNotFoundException` checked · `NumberFormatException` unchecked · `ExceptionInInitializerError` `Error` · `InterruptedException` checked · `ConcurrentModificationException` unchecked
> **해설**: 이름에 속지 마세요. `UncheckedIOException`은 I/O 실패지만 이름 그대로 `RuntimeException`의 자식이에요(람다 안에서 checked 예외를 감쌀 때 써요 → [[06-04_checked_vs_unchecked|06-04 checked vs unchecked]]). `ExceptionInInitializerError`는 "Exception"이 들어가지만 `Error`예요. 분류는 이름이 아니라 **부모 클래스**가 정해요.

> [!example]- 🧩 퀴즈 2: 무엇이 출력될까? (클릭해서 정답 확인)
> ```java
> try {
>     Object o = "자바";
>     Integer n = (Integer) o;
> } catch (IllegalArgumentException e) {
>     System.out.println("A");
> } catch (RuntimeException e) {
>     System.out.println("B " + e.getClass().getSimpleName());
> } catch (Exception e) {
>     System.out.println("C");
> }
> ```
> **정답**: `B ClassCastException`
> **해설**: `catch`는 위에서부터 **타입이 맞는 첫 번째**가 실행돼요. `ClassCastException`은 `IllegalArgumentException`의 자식이 아니니 A는 건너뛰고, `RuntimeException`의 자식이니 B에서 잡혀요. 순서를 바꿔 `Exception`을 맨 위에 두면 아래 두 `catch`가 "이미 잡혔다"는 컴파일 오류가 나요(6절).

> [!success] ➡️ 다음 노트
> [[06-03_try-catch-finally|06-03 try-catch-finally]] — `try`·`catch`·`finally`가 어떤 순서로 실행되는지, 그리고 `finally` 안의 `return`이 예외를 삼키는 함정을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`Throwable`의 필드와 "자기 자신이 원인"이라는 표시, 스택 트레이스는 처음엔 JVM 내부 형식으로, 가벼운 예외를 위한 보호 생성자, 제네릭 예외가 금지된 이유) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/06-02/` (`Family.java`, `Census.java`, `Anatomy.java`, `CatchErrors.java`, `rules/`)

> [!todo] 🛠️ 실습 1 — 족보와 개수
> ```bash
> cd _examples/06-02
> java Family.java
> java Census.java
> ```

> [!todo] 🛠️ 실습 2 — 예외 객체 해부와 `Error` 잡아 보기
> ```bash
> java Anatomy.java
> java -Xmx64m CatchErrors.java
> ```

> [!todo] 🛠️ 실습 3 — 컴파일 규칙
> ```bash
> cd rules && for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
> ```

### 🔬 내부 동작

#### `Throwable`의 필드 — JDK 25 소스

```java
private transient Object backtrace;                               // JVM이 채우는 내부 형식의 스택 정보
private String detailMessage;                                     // 메시지
private Throwable cause = this;                                   // "아직 정해지지 않음" 표시 = 자기 자신
private StackTraceElement[] stackTrace = UNASSIGNED_STACK;        // 필요할 때 backtrace에서 변환
private List<Throwable> suppressedExceptions = SUPPRESSED_SENTINEL;
```

- **`cause = this`**: `null`은 "원인 없음"이라는 **정해진 값**으로 쓰고, "아직 아무도 정하지 않음"은 자기 자신으로 표시해요. 그래서 `initCause`는 한 번만 성공해요. 실습에서 두 번째 호출은 `Can't overwrite cause with java.lang.Error: 또`, `initCause(null)`로 "원인 없음"을 확정한 뒤에도 더 바꿀 수 없어요.
- **`backtrace`와 `stackTrace`**: 생성자가 부르는 `fillInStackTrace()`는 내부의 네이티브 메서드 `fillInStackTrace(int)`를 불러, 스택을 **JVM 내부 형식**(`backtrace`)으로만 빠르게 기록해요. `StackTraceElement` 객체 배열은 `getStackTrace()`나 `printStackTrace()`를 처음 부를 때 만들어져요. 그래도 스택을 훑는 비용은 생성 시점에 들어서, 깊은 스택에서 예외를 대량으로 만들면 비싸요 → [[06-12_예외의_내부_동작과_비용|06-12 예외의 내부 동작과 비용]]

#### 스택 트레이스를 끄는 보호 생성자 (JDK 7)

```java
protected Throwable(String message, Throwable cause,
                    boolean enableSuppression, boolean writableStackTrace)
```

`writableStackTrace = false`면 스택 트레이스를 아예 기록하지 않아요(실습: `깊이 = 0`). `enableSuppression = false`면 `addSuppressed`가 무시돼요(`getSuppressed 개수 = 0`). 흐름 제어용으로 아주 자주 던지는 내부 예외나, JVM이 미리 만들어 두는 예외처럼 "스택 정보가 필요 없는" 경우를 위한 장치예요. 일반 애플리케이션 예외에 쓰면 디버깅할 단서를 잃으니 신중해야 해요.

#### 제네릭 예외가 금지된 이유

`class R2<T> extends Exception`이 금지된 건 **타입 소거** 때문이에요(JLS §8.1.2). 실행 중에는 `MyEx<String>`과 `MyEx<Integer>`가 같은 클래스라서, `catch (MyEx<String> e)`와 `catch (MyEx<Integer> e)`를 JVM이 구별할 방법이 없어요. `catch`는 실행 중 타입 검사로 동작하니, 구별할 수 없는 타입을 아예 못 만들게 막은 거예요 → [[09-06_타입_소거|09-06 타입 소거]]

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `Throwable`·`Error`·`Exception`·`RuntimeException` 세 갈래 | JLS 1판 §11 |
| 1.4 | 원인(`getCause`·`initCause`, 원인을 받는 생성자), `StackTraceElement`와 `getStackTrace()` | JDK 1.4 |
| 7 | 억제된 예외(`addSuppressed`)와 스택 트레이스를 끄는 보호 생성자 | JSR 334 |
| 7 | `ReflectiveOperationException`(리플렉션 예외들의 공통 부모, 핵심 라이브러리 추가) | JDK 7 |
| 8 | `UncheckedIOException` | JDK 8 |
| 9 | `StackWalker`: 예외 없이 현재 스택을 효율적으로 훑기 | JEP 259 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`Error`는 JVM의 버그다"
> **사실**: 대부분은 **애플리케이션이나 환경** 때문이에요. `OutOfMemoryError`는 우리 코드의 메모리 누수, `StackOverflowError`는 끝없는 재귀, `NoClassDefFoundError`는 잘못된 클래스패스나 `static` 초기화 실패(04-05)가 원인인 경우가 대부분이에요. "잡지 말라"는 건 "우리 잘못이 아니다"가 아니라 "**그 자리에서 수습할 수 없다**"는 뜻이에요.

> [!bug] 🙅 흔한 오해: "unchecked 예외는 덜 심각하다"
> **사실**: checked/unchecked는 심각도가 아니라 "**컴파일러가 처리를 강제하는가**"의 구분이에요. `NullPointerException` 하나로 결제가 멈출 수 있고, `FileNotFoundException`은 "파일을 다시 고르세요"로 끝날 수 있어요.

### 🏭 20년차 실무 노트

- **애플리케이션 예외는 `RuntimeException`이나 `Exception`을 상속해요.** `Error`나 `Throwable`을 직접 상속하는 사용자 정의 예외는 만들지 마세요. 프레임워크와 동료의 `catch`가 예상하지 못해요.
- **`OutOfMemoryError`가 나면 프로세스를 끝내는 게 나아요.** `-XX:+ExitOnOutOfMemoryError`(또는 `-XX:+CrashOnOutOfMemoryError`)로 JVM을 바로 종료시키고, 컨테이너·서비스 관리자가 다시 띄우게 하는 게 망가진 상태로 계속 도는 것보다 안전해요. 원인 분석용으로 `-XX:+HeapDumpOnOutOfMemoryError`도 함께 켜요 → [[16-14_OutOfMemoryError_종류별_진단|16-14 OutOfMemoryError 종류별 진단]]
- **최상위에서만 넓게 잡아요.** 요청 처리 루프·메시지 소비 루프의 맨 바깥에서만 `Exception`을 잡아 기록하고 "이 요청 하나"를 실패 처리해요. 안쪽 코드는 처리할 수 있는 구체적인 예외만 잡아요.

> [!danger] 🔥 실무 사고 — "메시지 소비자가 '살아 있는데' 아무것도 처리하지 않아요"
> **증상**: 주문 메시지를 처리하는 소비자 서버의 상태 확인(헬스 체크)은 정상인데, 큐에 메시지가 몇 시간째 쌓이기만 했어요. CPU는 100% 근처였어요.
> **원인**: 소비 루프가 "절대 죽지 않게" `while (true) { try { handle(poll()); } catch (Throwable t) { log.error("처리 실패", t); } }`로 짜여 있었어요. 큰 메시지가 몰리며 `OutOfMemoryError`가 났는데, `catch (Throwable t)`가 그것까지 잡고 루프를 계속 돌렸어요. 힙이 거의 찬 상태라 GC가 쉬지 않고 돌며 CPU를 썼고(GC 폭주), 메시지마다 다시 `OutOfMemoryError`가 나서 로그만 쌓였어요. 헬스 체크용 스레드는 할당이 거의 없어 계속 "정상"이라고 답했어요.
> **해결**: 루프의 `catch`를 `Exception`으로 좁혀 `Error`는 위로 올라가게 했고, `-XX:+ExitOnOutOfMemoryError`와 `-XX:+HeapDumpOnOutOfMemoryError`를 켜서 OOM이 나면 즉시 종료 → 자동 재시작 → 힙 덤프로 원인 분석이 되게 했어요. 큰 메시지는 크기 제한과 스트리밍 처리로 바꿨어요.
> **교훈**: "죽지 않는 프로세스"보다 "**제대로 죽고 다시 사는** 프로세스"가 안전해요. `catch (Throwable)`은 `Error`까지 삼켜 프로세스를 좀비로 만들어요. 넓게 잡더라도 `Exception`까지만.

### 🎤 면접 포인트

> [!question]- Q. 자바의 예외 계층 구조를 설명해 주세요. `Error`와 `Exception`은 어떻게 다른가요?
> **답변 뼈대**: 모든 예외의 최상위는 `Throwable`이고, 그 아래 `Error`와 `Exception`이 있습니다. `Error`는 `OutOfMemoryError`·`StackOverflowError`·`NoClassDefFoundError`처럼 애플리케이션이 그 자리에서 복구하기 어려운 심각한 문제를 나타내며, 일반적으로 잡지 않고 기록 후 프로세스를 재시작하는 쪽으로 대응합니다. `Exception`은 애플리케이션이 처리할 수 있는 문제로, 그중 `RuntimeException`과 그 하위는 대개 프로그래밍 오류를 나타내는 unchecked 예외이고, 나머지 `Exception` 하위는 I/O 실패처럼 외부 요인으로 발생할 수 있는 checked 예외라서 컴파일러가 `catch`나 `throws`로 처리를 강제합니다. `Error`도 unchecked입니다.
> **꼬리 질문** → "`catch (Exception e)`를 쓰면 어떤 문제가 있나요?" → `RuntimeException`이 `Exception`의 하위라서 처리하려던 checked 예외뿐 아니라 NPE 같은 버그까지 함께 잡혀 숨겨질 수 있습니다. 처리할 예외만 구체적인 타입으로 잡는 것이 좋습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `Family.java`(족보), `Census.java`(`java.base` 공개 예외: Error 29 · unchecked 102 · checked 121), `Anatomy.java`(메시지·원인·스택 트레이스, 만든 곳에서 찍히는 스택, `initCause` 한 번, 보호 생성자), `CatchErrors.java`(`-Xmx64m`에서 SOE·OOM 잡기), `rules/R1~R5` 오류 메시지
- JDK 25 소스: `java/lang/Throwable.java`(필드, `cause = this`, 생성자의 `fillInStackTrace()`, 네이티브 `fillInStackTrace(int)`, 보호 생성자), `java/lang/Error.java` Javadoc
- JLS 25 §11.1.1 (The Kinds of Exceptions), §11.2 (Compile-Time Checking of Exceptions), §14.20 (`try` 문: `catch` 순서), §8.1.2 (Generic Classes: `Throwable` 상속 금지)
