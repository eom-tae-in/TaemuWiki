---
id: "06-04"
title: checked vs unchecked
part: "[[06-00_예외_처리_지도]]"
level: 2
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[06-02_Throwable_계층]]", "[[06-03_try-catch-finally]]"]
aliases: [checked exception, unchecked exception, 검사 예외, 비검사 예외, throws, catch or declare, unreported exception, must be caught or declared to be thrown, 예외 선언, 예외 변환, exception translation, UncheckedIOException, sneaky throw, 람다와 checked 예외, ThrowingFunction, checked 예외 논쟁]
tags: [java/exception, java/design, level/2]
---

# 06-04. checked vs unchecked — 자바만의 선택과 25년의 논쟁

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 예외는 세 갈래로 나뉘고, 그중 `RuntimeException`과 `Error`를 뺀 나머지 `Exception`은 "checked"라고 했어요([[06-02_Throwable_계층|06-02]]). `try`-`catch`로 잡는 법도 봤죠([[06-03_try-catch-finally|06-03]]).
> **이 노트**에서는 "checked"가 정확히 무엇을 뜻하는지, 즉 **컴파일러가 처리를 강제하는 규칙**을 봐요. 이 규칙이 왜 생겼는지, 왜 C#·Kotlin 같은 후배 언어들은 따라 하지 않았는지, 자바 8의 람다와 어떻게 부딪히는지를 실험으로 확인하고, 실무에서 둘 중 무엇을 고를지 기준을 세워요. 마지막으로 checked 예외가 "컴파일러만의 약속"이라 JVM은 전혀 검사하지 않는다는 사실도 직접 보여 줘요.
> **다음**에는 예외가 호출 스택을 따라 위로 올라가는 과정, `throw`·`throws`와 스택 되감기를 그림으로 봐요: [[06-05_throw·throws와_예외_전파|06-05 throw·throws와 예외 전파]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2 · ⭐ 핵심

## 1. 한 문장으로, 그리고 비유

> **checked 예외는 "이 메서드를 부르는 쪽은 이 실패에 대비해야 한다"를 메서드 선언(`throws`)에 적고, 호출하는 쪽이 잡거나(`catch`) 다시 선언(`throws`)하지 않으면 컴파일러가 거부하는 예외예요. unchecked 예외(`RuntimeException`·`Error`)는 이 검사를 받지 않아요.**

> [!tip] 🏭 자바 공장 비유 — 공장장의 서류 검사
> 공장장(컴파일러)은 작업 지시서를 승인하기 전에 서류를 검사해요. "납품 트럭이 안 올 수 있음" 같은 **외부 사정**(checked)이 적힌 작업이라면, 지시서에 **대응 절차**(`catch`)가 있거나 "이 문제는 윗선에 보고함"(`throws`)이 적혀 있어야 승인해요. "작업자가 실수할 수 있음"(unchecked)까지 매번 적으라고 하진 않아요. 그건 대응 절차가 아니라 교육과 점검으로 막을 일이니까요.
>
> **비유가 깨지는 지점**: 공장장의 검사는 **서류 검사일 뿐**이에요. 현장(JVM)은 지시서에 뭐가 적혔는지 확인하지 않아요. 서류를 우회해 들어온 작업은 선언되지 않은 checked 예외를 그대로 던질 수 있어요(🔎 더 깊이의 "sneaky throw").

## 2. 왜 자바는 이런 규칙을 만들었을까

1990년대 중반 자바 설계자들의 생각은 이랬어요. **"실패할 수 있다는 사실도 메서드 계약의 일부다."**

```java
public static String readString(Path path) throws IOException
```

이 선언만 보고도 알 수 있어요. 파일 읽기는 **실패할 수 있고**, 그건 버그가 아니라 환경 탓(파일 없음, 권한, 디스크)이니, 부르는 쪽은 **반드시 대책을 세워야** 한다. 리턴 코드처럼 확인을 잊으면 조용히 넘어가는 대신(06-01), 확인을 잊으면 **컴파일이 안 돼요.**

```text
error: unreported exception IOException; must be caught or declared to be thrown
        return Files.readAllLines(p).get(0);
```

## 3. 규칙 — "잡거나, 선언하거나"

JLS §11.2의 규칙은 한 줄이에요. **메서드 본문에서 checked 예외가 날 수 있으면, 그 메서드는 그것을 잡거나(`catch`) `throws`로 선언해야 한다.**

```java
// 선택 ① 여기서 처리
String firstLineOrEmpty(Path p) {
    try { return Files.readAllLines(p).get(0); }
    catch (IOException e) { return ""; }
}
// 선택 ② 위로 넘김 — 이제 부르는 쪽이 같은 선택을 해야 함
String firstLine(Path p) throws IOException {
    return Files.readAllLines(p).get(0);
}
```

| 규칙 | checked | unchecked |
|---|---|---|
| 잡거나 선언해야 함 | ✅ 강제 | ❌ 자유(선언해도 됨) |
| 재정의 메서드가 더 **넓은** 예외를 선언 | ❌ `overridden method does not throw IOException` | 자유 |
| `try` 안에서 날 수 없는데 `catch` | ❌ `is never thrown in body of corresponding try statement` | 자유 |
| 람다 안에서 던짐(`Function` 등) | ❌ 표준 함수형 인터페이스는 `throws`가 없음 | 자유 |

재정의 규칙은 다형성의 약속(04-10, 04-22의 LSP) 때문이에요. 부모 타입으로 부르는 코드는 부모의 `throws`만 보고 대비했는데, 자식이 새로운 checked 예외를 던지면 그 대비가 무너지니까요.

> [!example]- 🔮 예측해 보기: `catch (Exception e)`로 잡아 그대로 다시 던지면 `throws Exception`이 필요할까? (클릭해서 정답 확인)
> ```java
> static String read(Path p) throws IOException {      // Exception이 아니라 IOException만 선언
>     try {
>         return Files.readString(p);
>     } catch (Exception e) {
>         System.out.println("기록: " + e.getClass().getSimpleName());
>         throw e;                                     // e의 타입은 Exception인데?
>     }
> }
> try { read(Path.of("missing.txt")); }
> catch (IOException e) { System.out.println("받음: " + e.getClass().getSimpleName()); }
> ```
> **정답**:
> ```text
> 기록: NoSuchFileException
> 받음: NoSuchFileException
> ```
> **해설**: `throws IOException`만으로 컴파일돼요. 컴파일러는 `e`의 선언 타입만 보지 않고 **`try` 안에서 실제로 날 수 있는 checked 예외**를 따져요. 여기서는 `IOException`뿐이라 충분해요. 자바 7부터 되는 **정확한 다시 던지기**(precise rethrow)예요.
> **흔한 오해**: "`Exception`으로 잡았으니 `Exception`을 던지는 셈이다." 단, 이 분석은 `e`에 **다른 값을 대입하지 않았을 때만** 해요. `catch` 안에서 `e = new Exception(…)`처럼 바꾸면 `throws Exception`이 필요해져요.
> **더 생각해 보기**: 반대로 `throw new RuntimeException(e)`로 감싸면 선언은 필요 없지만, 부르는 쪽은 `getCause()`로 풀어야 원래 이유를 알 수 있어요.

## 4. 논쟁 — 왜 후배 언어들은 따라 하지 않았을까

| 찬성 쪽 | 반대 쪽 |
|---|---|
| 실패 가능성이 **시그니처에 드러나** 문서 역할을 해요 | 계층을 지날 때마다 `throws`가 쌓여서 결국 `throws Exception`이 돼요(**확장성** 문제) |
| 확인을 잊으면 컴파일 오류 → 실수 방지 | 라이브러리가 새 checked 예외를 추가하면 모든 호출자가 깨져요(**버전 관리** 문제) |
| 복구 가능한 실패를 호출자가 의식하게 만들어요 | 처리할 방법이 없는데 강제당하니 **빈 `catch {}`로 삼키는** 코드가 늘어요 |
| | 하위 계층의 세부(`SQLException`)가 상위 API로 새어 나와요 |
| | 자바 8의 **람다·스트림과 잘 맞지 않아요**(5절) |

C#의 설계자 앤더스 헤일스버그는 2003년 인터뷰 "The Trouble with Checked Exceptions"에서 바로 이 확장성·버전 관리 문제를 이유로 C#에 checked 예외를 넣지 않았다고 설명했어요. 이후 등장한 **Kotlin·Scala·C#** 모두 checked 예외가 없어요(Kotlin은 자바와 함께 쓸 때를 위해 `@Throws` 어노테이션만 있어요). 자바 진영에서도 스프링은 JDBC의 checked `SQLException`을 unchecked `DataAccessException` 계층으로 **바꿔서** 던져요.

그래도 자바는 checked 예외를 버리지 않았어요. 대신 **새 API는 unchecked를 더 많이** 써요. `java.time`의 `DateTimeException`, JDK 8의 `UncheckedIOException`이 그 예예요. 지금의 대체적인 합의는 『이펙티브 자바』의 기준이에요.

> **"복구할 수 있는 상황에는 checked 예외를, 프로그래밍 오류에는 unchecked 예외를 쓰라. 그리고 불필요한 checked 예외는 피하라."**

## 5. 람다와 checked 예외 — 정면 충돌

```java
paths.stream().map(p -> Files.readString(p)).toList();
// error: unreported exception IOException; must be caught or declared to be thrown
```

`Stream.map`이 받는 `Function.apply`에는 `throws`가 없어서, 람다 안에서 checked 예외를 던질 수 없어요. 실습 `Lambdas.java`의 세 가지 우회법이에요.

```java
// ① unchecked로 감싸기 — JDK가 이 용도로 UncheckedIOException을 줘요
static String readOrWrap(Path p) {
    try { return Files.readString(p); }
    catch (IOException e) { throw new UncheckedIOException(e); }
}

// ② 예외를 던질 수 있는 함수형 인터페이스 + 예외 타입 매개변수
interface ThrowingFunction<T, R, E extends Exception> { R apply(T t) throws E; }
static <T, R, E extends Exception> List<R> mapAll(List<T> in, ThrowingFunction<T, R, E> f) throws E { … }

// ③ 실패를 데이터로 — 05-09의 Result
static Result<String> tryRead(Path p) {
    try { return new Ok<>(Files.readString(p)); } catch (IOException e) { return new Err<>(e); }
}
```

```text
① 감싼 예외 → 원인: NoSuchFileException
② 제네릭 throws로 원래 타입 유지 → NoSuchFileException
② 예외 없는 람다면 catch 없이도 OK → [2, 3]
③ 성공: 에이
③ 실패: NoSuchFileException
```

②의 두 번째 줄이 흥미로워요. `mapAll(List.of("ab", "cde"), String::length)`처럼 예외를 던지지 않는 람다를 넘기면, 컴파일러가 `E`를 **`RuntimeException`으로 추론**해서 `catch`가 필요 없어요(🔎 더 깊이).

| 방법 | 장점 | 단점 |
|---|---|---|
| ① 감싸기 | 간단, 스트림 그대로 | 받는 쪽에서 `getCause()`로 풀어야 함 |
| ② 던지는 인터페이스 | 원래 타입 유지 | 표준 스트림에는 못 씀, 직접 만든 메서드에만 |
| ③ 결과 타입 | 실패한 것만 골라 처리, 하나 실패해도 나머지 계속 | 코드가 길어짐 |

**핵심 정리** — checked = "잡거나 선언하라"를 **컴파일러가 강제**하는 예외. 실패를 계약에 드러내는 장점과, 계층·버전·람다에서의 불편함이 공존해요. 복구 가능한 외부 실패에는 checked, 프로그래밍 오류와 "어차피 처리 못 하는" 실패에는 unchecked.

## 6. 실무 기준 — 무엇을 고를까

| 상황 | 추천 | 예 |
|---|---|---|
| 호출자가 **합리적으로 복구**할 수 있는 외부 실패 | checked(또는 `Result`) | 사용자가 고른 파일이 없음 → 다시 고르게 |
| 잘못된 인자, 잘못된 호출 순서 등 **호출자의 버그** | unchecked | `IllegalArgumentException`, `IllegalStateException` |
| 복구할 방법이 없는 하위 계층 실패 | unchecked로 **변환**(원인 포함) | 설정 DB 연결 실패 → `ConfigLoadException(… , cause)` |
| 업무상 예상되는 실패(잔액 부족, 재고 없음) | 결과 타입 또는 도메인 예외 | `Result<Payment>`, `InsufficientBalanceException` |

**계층을 넘을 때는 번역해요(exception translation).** 저장소 계층의 `SQLException`을 서비스 계층까지 그대로 올리면, 서비스의 모든 호출자가 JDBC를 알아야 해요. 그 계층의 언어로 바꾸되, **원래 예외는 원인으로 붙여** 디버깅 단서를 남겨요 → [[06-08_사용자_정의_예외와_예외_체이닝|06-08 사용자 정의 예외와 예외 체이닝]]

> [!warning] ⚠️ 함정: 컴파일러를 달래려고 삼키지 마세요
> ```java
> try { config = Files.readString(path); }
> catch (IOException e) { }               // "컴파일만 되면 되지"
> ```
> checked 예외의 최악의 결과는 이 **빈 `catch`** 예요. 실패가 리턴 코드보다 더 조용히 사라져요(06-01). 처리할 수 없으면 `throws`로 넘기거나, 원인을 담아 unchecked로 감싸서 던지세요. `InterruptedException`은 특히 삼키면 안 돼요. 최소한 `Thread.currentThread().interrupt()`로 중단 요청을 되살려야 해요 → [[13-04_스레드_제어|13-04 스레드 제어]]

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. checked = `RuntimeException`·`Error` 계열이 아닌 예외. **잡거나(`catch`) 선언(`throws`)** 해야 컴파일됨
> 2. 목적: 실패 가능성을 메서드 계약에 드러내고, 대비를 잊지 않게
> 3. 재정의 메서드는 더 넓은 checked 예외를 선언 못 함 / 날 수 없는 checked 예외는 `catch` 못 함
> 4. 논쟁: 시그니처 문서화·실수 방지 vs 확장성·버전 관리·빈 `catch`·람다 충돌. C#·Kotlin·Scala엔 없음
> 5. 기준(『이펙티브 자바』): 복구 가능한 상황 → checked, 프로그래밍 오류 → unchecked, 불필요한 checked는 피하기
> 6. 람다: ① `UncheckedIOException`으로 감싸기 ② `ThrowingFunction<T, R, E>` ③ 결과 타입
> 7. 계층을 넘을 땐 원인을 붙여 번역. 빈 `catch`는 최악
> 8. checked는 **컴파일러만의 규칙** — JVM은 `throws`를 검사하지 않음

## 8. ✅ 스스로 설명해 보기

- [ ] "잡거나 선언하라" 규칙과 그 목적을 설명할 수 있다
- [ ] checked 예외 반대론의 근거 세 가지를 말할 수 있다
- [ ] 람다 안에서 checked 예외를 다루는 방법 세 가지와 장단점을 말할 수 있다
- [ ] 새 예외를 만들 때 checked/unchecked를 고르는 기준을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 컴파일되는 것은? (클릭해서 정답 확인)
> ```java
> // (가)
> void a() { Thread.sleep(100); }
> // (나)
> void b() { Integer.parseInt("x"); }
> // (다)
> void c() throws Exception { Files.readString(Path.of("x")); }
> // (라)
> void d() { try { System.out.println(); } catch (InterruptedException e) {} }
> // (마)
> interface Loader { String load(); }
> Loader e = () -> Files.readString(Path.of("x"));
> ```
> **정답**: (나)와 (다)만 컴파일돼요.
> **해설**: (가) `Thread.sleep`은 checked `InterruptedException`을 던지니 잡거나 선언해야 해요. (나) `NumberFormatException`은 unchecked라 자유예요(실행하면 예외). (다) `throws Exception`은 `IOException`을 포함하니 OK(하지만 너무 넓은 선언). (라) `try` 안에서 `InterruptedException`이 날 수 없으니 "never thrown" 오류. (마) `Loader.load()`에 `throws`가 없으니 람다 안의 `IOException`은 오류예요.

> [!example]- 🧩 퀴즈 2: 설정 파일을 읽는 라이브러리 메서드 `Config load(Path path)`를 설계해요. 다음 세 실패에 어떤 예외가 맞을까요? (클릭해서 정답 확인)
> ① `path`가 `null`로 들어옴 ② 파일이 없음 ③ 파일은 있는데 형식이 잘못됨(12번째 줄 문법 오류)
>
> **정답 예시**: ① `NullPointerException`(`Objects.requireNonNull`, unchecked) ② `IOException`(또는 그 하위, checked)을 그대로 선언 ③ 직접 만든 `ConfigFormatException`(줄 번호 포함)
> **해설**: ①은 **호출자의 버그**라 unchecked가 맞아요. ②는 호출자가 "기본 설정으로 계속" 또는 "다른 경로 시도"로 **복구할 수 있는** 외부 실패라 checked가 자연스러워요. ③은 의견이 갈려요. 사람이 파일을 고쳐야 하는 실패라 호출자가 코드로 복구하긴 어렵다고 보면 unchecked, "형식 오류를 사용자에게 보여 주고 다시 받기"가 흔하다면 checked예요. 어느 쪽이든 **줄 번호와 원인**을 담는 게 핵심이에요 → [[06-08_사용자_정의_예외와_예외_체이닝|06-08 사용자 정의 예외와 예외 체이닝]]

> [!success] ➡️ 다음 노트
> [[06-05_throw·throws와_예외_전파|06-05 throw·throws와 예외 전파]] — 예외가 던져진 뒤 호출 스택을 한 칸씩 거슬러 올라가며 `catch`를 찾는 "스택 되감기"를 애니메이션으로 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(checked는 컴파일러만의 규칙: `Exceptions` 속성과 sneaky throw, `Class.newInstance`가 폐기된 이유, 제네릭 `throws`의 추론 규칙) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/06-04/` (`Lambdas.java`, `Sneaky.java`, `rules/`)

> [!todo] 🛠️ 실습 1 — 규칙 위반 모음
> ```bash
> cd _examples/06-04/rules && for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
> ```

> [!todo] 🛠️ 실습 2 — 람다 우회법 세 가지
> ```bash
> cd .. && java Lambdas.java
> ```

> [!todo] 🛠️ 실습 3 — JVM은 checked를 모른다
> ```bash
> java Sneaky.java
> javac -d out Sneaky.java && javap -v -cp out Sneaky | grep -B2 -A3 "Exceptions:"
> ```

### 🔬 내부 동작

#### checked는 컴파일러만의 규칙 — `Exceptions` 속성과 sneaky throw

메서드의 `throws` 절은 클래스 파일의 **`Exceptions` 속성**(JVMS §4.7.5)에 기록돼요. 리플렉션의 `getExceptionTypes()`가 이걸 읽어요. 하지만 JVM은 메서드가 **실제로 무엇을 던지는지** 이 속성과 비교하지 않아요. `athrow`는 아무 `Throwable`이나 던져요. 그래서 컴파일러만 속이면 선언되지 않은 checked 예외를 던질 수 있어요(실습 `Sneaky.java`).

```java
@SuppressWarnings("unchecked")
static <E extends Throwable> RuntimeException sneakyThrow(Throwable t) throws E {
    throw (E) t;                       // 소거 후에는 그냥 (Throwable) t
}
static void looksSafe() {              // throws 없음
    throw Sneaky.<RuntimeException>sneakyThrow(new IOException("선언 없이 날아온 IOException"));
}
```

```text
잡힌 예외: java.io.IOException — checked인데 선언 없이 전파됨
looksSafe의 throws 선언: []
sneakyThrow의 throws 선언: [class java.lang.Throwable]
```

`E`를 `RuntimeException`으로 지정했으니 컴파일러는 "unchecked를 던진다"고 믿고, 실행 중에는 `(E)` 캐스트가 소거되어 `IOException`이 그대로 날아가요. 호출자는 `catch (IOException e)`라고 쓸 수도 없어요. 컴파일러가 "never thrown" 오류를 내니까요(`rules/R5`). Lombok의 `@SneakyThrows`, Kotlin 같은 다른 JVM 언어가 자바에 checked 예외를 선언 없이 던질 수 있는 것도 같은 원리예요.

#### `Class.newInstance()`가 폐기된 이유

JDK 9에서 `Class.newInstance()`가 `@Deprecated(since="9")`가 된 이유가 바로 이거예요. Javadoc은 "이 메서드는 생성자가 던진 예외를 **checked 예외까지 그대로** 전파해서, 컴파일러의 예외 검사를 사실상 **우회**한다"고 설명해요. 대신 쓰라는 `Constructor.newInstance(...)`는 생성자의 예외를 (checked인) `InvocationTargetException`으로 **감싸서** 이 문제를 피해요. 05-10의 `MiniTest`에서 `m.invoke(...)`의 예외를 `InvocationTargetException`으로 받아 `getCause()`로 꺼낸 것도 같은 설계예요 → [[19-02_리플렉션_API|19-02 리플렉션 API]]

#### 제네릭 `throws`의 추론 — 아무것도 안 던지면 `RuntimeException`

`<E extends Exception> … throws E`에서 `E`를 무엇으로 정할지는 컴파일러가 람다를 보고 추론해요. 명세(JLS §18.1.3, §18.4)에는 `throws`에 쓰인 추론 변수를 위한 특별한 규칙이 있어요. **다른 제약이 없으면 `E`는 `RuntimeException`으로 추론**돼요. 그래서 `mapAll(…, String::length)`는 `throws RuntimeException`인 셈이 되어 `catch`가 필요 없어요. 이 규칙 덕분에 "예외를 던질 수도, 안 던질 수도 있는 람다"를 받는 API를 깔끔하게 만들 수 있어요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | checked 예외와 "잡거나 선언하라" 규칙 | JLS 1판 §11.2 |
| 1.4 | 예외 연결(원인) → 계층 간 "번역"이 쉬워짐 | JDK 1.4 |
| 7 | multi-catch, 정밀한 재던지기(재던질 때 실제 타입 추적) | JSR 334 → [[06-07_multi-catch와_정밀한_재던지기\|06-07 multi-catch와 정밀한 재던지기]] |
| 8 | 람다·스트림 도입 → checked 예외와의 충돌이 커짐, `UncheckedIOException` 추가, `throws` 추론 변수 규칙 | JSR 335 |
| 9 | `Class.newInstance()` 폐기 예정(checked 검사 우회 때문) | JDK 9 |
| (초안) | `switch`에서 예외를 `case`로 처리하는 제안(JDK-8323658, 2024 공개) — 2026년 10월 기준 목표 버전 없음 | JEP 초안 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "checked 예외는 중요한 예외, unchecked는 사소한 예외다"
> **사실**: 구분 기준은 중요도가 아니라 "**호출자가 대비할 수 있고, 대비해야 하는가**"예요. `NullPointerException` 하나로 서비스가 멈출 수 있고, `FileNotFoundException`은 "다시 고르세요"로 끝날 수 있어요(06-02).

> [!bug] 🙅 흔한 오해: "`throws Exception`을 붙이면 깔끔하게 해결된다"
> **사실**: 컴파일러는 조용해지지만 정보가 사라져요. 호출자는 무엇이 날지 모르니 `catch (Exception e)`로 받게 되고, 거기에 버그(`RuntimeException`)까지 섞여 들어와요(06-02 함정). 테스트 메서드처럼 예외가 나면 그냥 실패하면 되는 곳 말고는 구체적인 타입을 선언하세요.

### 🏭 20년차 실무 노트

- **도메인 예외는 대부분 unchecked로.** 서비스 계층의 `OrderNotFoundException`, `InsufficientStockException` 같은 예외는 `RuntimeException`을 상속하고, 웹 계층의 전역 처리기(스프링의 `@ControllerAdvice` 등)에서 응답 코드로 바꾸는 구조가 흔해요. "호출자가 반드시 분기해야 하는" 업무 실패라면 `Result` 타입이 더 명확할 때가 많아요(05-09).
- **checked를 쓸 땐 "호출자가 실제로 무엇을 할 수 있는지" 물어보세요.** 답이 "로그 찍고 위로 던지기"뿐이라면 unchecked가 맞아요.
- **라이브러리를 만든다면 checked 예외 추가는 깨는 변경이에요.** 공개 메서드에 새 checked 예외를 선언하면 모든 호출자가 컴파일 오류가 나요. 기존 checked 예외의 **하위 타입**을 던지는 건 괜찮아요.

> [!danger] 🔥 실무 사고 — "할인 정책이 몇 주째 적용되지 않았어요"
> **증상**: 새 할인 정책을 설정 파일로 배포했는데, 운영에서만 할인이 전혀 적용되지 않았어요. 오류 로그도 없었어요.
> **원인**: 설정을 읽는 코드가 `try { rules = parse(Files.readString(path)); } catch (IOException e) { rules = DiscountRules.NONE; }`였어요. checked 예외를 "컴파일만 되게" 처리하면서 **기본값으로 조용히 대체**한 거예요. 운영 서버의 설정 경로가 배포 스크립트 오타로 달라서 `NoSuchFileException`이 났지만, 아무 흔적 없이 "할인 없음"으로 돌아갔어요.
> **해결**: 설정 파일이 없거나 읽을 수 없으면 애플리케이션이 **시작하지 못하게**(fail fast) 바꿨어요. 원인을 담아 `IllegalStateException("할인 설정을 읽을 수 없음: " + path, e)`로 던지고, 시작 시 설정 검증 로그를 남겼어요.
> **교훈**: checked 예외는 "대비하라"는 요구이지 "삼켜라"가 아니에요. 대비할 방법이 없으면 원인을 담아 **크게 실패**하세요. 기본값으로 대체하려면, 적어도 **경고 로그**와 함께 의도적으로 하세요.

### 🎤 면접 포인트

> [!question]- Q. checked 예외와 unchecked 예외의 차이는 무엇이고, 언제 무엇을 쓰나요?
> **답변 뼈대**: checked 예외는 `RuntimeException`과 `Error` 계열이 아닌 예외로, 메서드 안에서 발생할 수 있으면 `catch`로 처리하거나 `throws`로 선언해야 컴파일됩니다. 실패 가능성을 메서드 계약에 드러내 호출자가 대비하도록 강제하는 장치입니다. unchecked 예외는 이런 검사를 받지 않으며 주로 프로그래밍 오류를 나타냅니다. 『이펙티브 자바』의 기준처럼 호출자가 복구할 수 있는 외부 실패에는 checked, 잘못된 인자나 상태 같은 프로그래밍 오류에는 unchecked를 쓰고, 불필요한 checked 예외는 피합니다. checked 예외는 계층이 깊어질수록 `throws`가 누적되고, 람다와 잘 맞지 않으며, 빈 `catch`를 유발한다는 비판이 있어 C#이나 Kotlin에는 없고, 스프링처럼 unchecked로 변환하는 프레임워크도 많습니다.
> **꼬리 질문** → "JVM도 checked 예외를 검사하나요?" → 아니요. `throws`는 클래스 파일의 `Exceptions` 속성에 기록될 뿐이고 실행 중에는 검사하지 않습니다. 그래서 제네릭 캐스트 트릭이나 다른 JVM 언어로 선언되지 않은 checked 예외를 던질 수 있습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `rules/R1~R5` 오류 메시지, `Lambdas.java`(감싸기·`ThrowingFunction`과 `E` 추론·결과 타입), `Sneaky.java`(선언 없는 `IOException` 전파, `getExceptionTypes()`)
- JDK 25 소스: `java/lang/Class.java#newInstance`의 `@deprecated` 설명(`@Deprecated(since="9")`)
- JLS 25 §11.1.1 (The Kinds of Exceptions), §11.2 (Compile-Time Checking of Exceptions), §11.2.3 (Exception Checking), §8.4.8.3 (재정의 메서드의 `throws` 제한), §18.1.3 · §18.4 (`throws` 추론 변수 → `RuntimeException`) · JVMS 25 §4.7.5 (`Exceptions` 속성)
- Bill Venners & Bruce Eckel, "The Trouble with Checked Exceptions: A Conversation with Anders Hejlsberg"(Artima, 2003) · Joshua Bloch, 『Effective Java』 3판 아이템 70·71 · Kotlin 문서 "Exceptions"(checked 예외 없음, `@Throws`) · JDK-8323658 (JEP 초안 "Exception handling in switch")
