---
id: "06-03"
title: try-catch-finally
part: "[[06-00_예외_처리_지도]]"
level: 1
since: "1.0"
checked_jdk: 25
status: review
prereq: ["[[06-02_Throwable_계층]]"]
aliases: [try, catch, finally, try-catch, try-finally, 예외 잡기, finally return, finally 함정, 예외 삼키기, 예외 덮어쓰기, System.exit finally, 셧다운 훅, shutdown hook, 예외 표, exception table, jsr ret]
tags: [java/exception, level/1]
---

# 06-03. try-catch-finally — 실행 흐름, 그리고 `finally`와 `return`의 함정

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 예외의 종류와 계층을 봤어요([[06-02_Throwable_계층|06-02]]). 이제 예외를 실제로 **잡는** 문법을 볼 차례예요.
> **이 노트**에서는 `try`-`catch`-`finally`가 정상일 때, 예외가 잡힐 때, 잡히지 않을 때, `return`이 끼어 있을 때 각각 **어떤 순서로** 실행되는지를 실행 기록으로 확인해요. 그리고 `finally` 안의 `return`이 결과를 덮어쓰고 예외를 **삼키는** 함정, `finally`에서 난 예외가 원래 예외를 **지워 버리는** 함정, `finally`가 실행되지 않는 경우까지 정리해요.
> **다음**에는 자바만의 독특한 선택, 컴파일러가 처리를 강제하는 checked 예외와 그 논쟁을 봐요: [[06-04_checked_vs_unchecked|06-04 checked vs unchecked]]
>
> **본편** 약 15분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌱 Lv1

## 1. 한 문장으로, 그리고 비유

> **`try`는 예외가 날 수 있는 코드를 감싸고, `catch`는 지정한 타입의 예외가 나면 실행되고, `finally`는 `try`를 어떻게 빠져나가든(정상 종료, `return`, 예외) 메서드를 떠나기 직전에 반드시 실행돼요.**

> [!tip] 🏭 자바 공장 비유 — 작업대와 퇴근 전 정리 당번
> `try`는 작업대에서 하는 **본 작업**, `catch`는 사고가 났을 때 출동하는 **사고 대응반**이에요(대응반마다 맡는 사고 종류가 정해져 있어요). `finally`는 **퇴근 전 정리 당번**이에요. 작업이 잘 끝나든, 사고가 나서 대응반이 왔든, 대응반도 못 막은 사고가 위층으로 보고되든, 정리 당번은 **반드시** 공구를 치우고 전원을 꺼요.
>
> **비유가 깨지는 지점**: 공장 전체가 **정전**되면(`System.exit`, 프로세스 강제 종료) 정리 당번도 움직이지 못해요. 그리고 정리 당번이 "오늘은 아무 일 없었음"이라고 보고서를 **고쳐 써 버리면**(`finally`의 `return`) 진짜 사고 기록이 사라져요(5절).

## 2. 왜 필요할까 — 빠져나가는 길이 여러 개일 때의 정리

파일을 열었으면 닫아야 하고, 잠금을 걸었으면 풀어야 해요. 그런데 메서드를 빠져나가는 길은 여러 개예요.

```java
Lock lock = …;
lock.lock();
if (cart.isEmpty()) { lock.unlock(); return; }          // 길 ①
if (!stock.reserve(cart)) { lock.unlock(); throw …; }    // 길 ②
pay(cart);                                               // 길 ③: 여기서 예외가 나면 unlock을 못 함!
lock.unlock();
```

길마다 정리 코드를 넣으면 하나를 빼먹기 쉽고, **예상하지 못한 예외**(길 ③)에서는 정리할 방법이 없어요. `finally`는 "어느 길로 나가든 마지막에 이것을"을 한 번만 쓰게 해 줘요.

```java
lock.lock();
try {
    if (cart.isEmpty()) return;
    if (!stock.reserve(cart)) throw …;
    pay(cart);
} finally {
    lock.unlock();             // 모든 길에서 실행
}
```

## 3. 실행 흐름 — 네 가지 경우

실습 `Flow.java`는 각 단계에서 기록을 남겨요.

```java
try {
    step("try시작");
    if (mode == 1) throw new IllegalStateException("잡히는 예외");
    if (mode == 2) throw new UnsupportedOperationException("안 잡히는 예외");
    step("try끝");
} catch (IllegalStateException e) {
    step("catch");
} finally {
    step("finally");
}
step("다음줄");
```

```text
① 정상           try시작 try끝 finally 다음줄
② 잡힘           try시작 catch finally 다음줄
③ 안 잡힘         try시작 finally  → 예외는 밖으로: 안 잡히는 예외
④ return       try finally  → 결과 = try의 return
```

| 경우 | 흐름 | 메서드 다음 줄 |
|---|---|---|
| ① 예외 없음 | `try` 전부 → `finally` | 실행 |
| ② 맞는 `catch`가 있음 | `try`가 그 자리에서 끊김 → `catch` → `finally` | 실행 |
| ③ 맞는 `catch`가 없음 | `try`가 끊김 → `finally` → **예외가 계속 위로** | 실행 안 됨 |
| ④ `try`에서 `return` | 반환값이 정해짐 → `finally` → 메서드 종료 | — |

- `catch`는 위에서부터 **타입이 맞는 첫 번째 하나만** 실행돼요(06-02 퀴즈 2). 그래서 자식 타입을 위에, 부모 타입을 아래에 써요.
- `catch` 없이 `try`-`finally`만 쓸 수도 있어요. "처리는 위에서 하되 정리는 여기서"라는 뜻이에요. 반대로 `catch`도 `finally`도 없는 `try`는 오류예요(`'try' without 'catch', 'finally' or resource declarations`).
- `try` 블록 안에서 선언한 변수는 `catch`·`finally`에서 **보이지 않아요**(`cannot find symbol`). 정리할 자원 변수는 `try` 밖에 선언하거나, 더 좋게는 `try`-with-resources를 써요 → [[06-06_try-with-resources|06-06 try-with-resources]]

## 4. `return`과 `finally` — 값은 언제 정해질까

```java
static int primitiveValue() {
    int x = 1;
    try { return x; }
    finally { x = 2; }
}
static List<String> referenceValue() {
    List<String> list = new ArrayList<>(List.of("a"));
    try { return list; }
    finally { list.add("finally에서 추가"); }
}
```

```text
③ 1 / [a, finally에서 추가]
```

`return x;`를 만나면 **돌려줄 값을 먼저 따로 저장**하고, 그다음 `finally`를 실행해요. 그래서 `finally`에서 변수 `x`를 바꿔도 이미 저장된 `1`은 그대로예요. 참조형도 똑같이 "참조 값"이 저장되지만, `finally`가 **같은 객체의 내용**을 바꾸면 그건 보여요(03-14의 "자바는 항상 값으로 전달한다"와 같은 원리).

> [!example]- 🔮 예측해 보기: 출력과 반환값은? (클릭해서 정답 확인)
> ```java
> static int count() {
>     int i = 0;
>     try {
>         i++;
>         return i;
>     } finally {
>         i += 10;
>         System.out.println("finally: i = " + i);
>     }
> }
> System.out.println("반환: " + count());
> ```
> **정답**: `finally: i = 11`이 먼저 나오고, 그다음 `반환: 1`
> **해설**: `return i;`에서 그 순간의 값 `1`이 저장되고, `finally`가 `i`를 11로 바꾸고 출력해요. 메서드는 저장해 둔 `1`을 돌려줘요. 실제 바이트코드에서 이 "따로 저장"이 지역 변수 슬롯 하나로 보여요(🔎 더 깊이).

## 5. `finally`의 함정 세 가지

실습 `Traps.java`예요.

### 함정 ① `finally`의 `return`이 결과를 덮어써요

```java
try { return "try"; }
finally { return "finally"; }       // → "finally"
```

### 함정 ② `finally`의 `return`이 예외를 삼켜요

```java
try { throw new IllegalStateException("중요한 오류"); }
finally { return "아무 일 없었던 척"; }
```

```text
② 아무 일 없었던 척   ← 예외가 사라졌어요
```

`finally`가 `return`으로 끝나면, 진행 중이던 예외는 **흔적도 없이 버려져요.** 호출한 쪽은 정상 결과를 받아요. 기본 컴파일에서는 경고도 없고, `javac -Xlint:finally`로 컴파일해야 `finally clause cannot complete normally` 경고를 볼 수 있어요. **`finally`에는 `return`·`break`·`continue`를 쓰지 마세요.**

### 함정 ③ `finally`에서 난 예외가 원래 예외를 지워요

```java
try { throw new IllegalStateException("원래 예외: 결제 실패"); }
finally { throw new RuntimeException("정리 중 예외: 연결 닫기 실패"); }
```

```text
④ 잡힌 예외: 정리 중 예외: 연결 닫기 실패, 억제된 예외 수: 0   ← 원래 예외는 흔적도 없음
```

정리(`close()` 등) 도중에 예외가 나면 그 예외가 원래 예외를 **대신해요.** 진짜 원인("결제 실패")이 사라지고 부차적인 문제("연결 닫기 실패")만 남아서 원인 분석이 엉뚱한 곳으로 가요. 이 문제를 언어 차원에서 고친 게 JDK 7의 `try`-with-resources예요. 정리 중 예외를 원래 예외의 **억제된 예외(suppressed)** 로 붙여 둘 다 남겨요 → [[06-06_try-with-resources|06-06 try-with-resources]]

> [!warning] ⚠️ 함정: `finally`가 실행되지 않는 경우도 있어요
> `finally`는 "메서드를 떠날 때" 실행돼요. 메서드를 떠나지 않고 **JVM이 멈추면** 실행되지 않아요(실습 `NoFinally.java`).
> ```text
> main: System.exit(0) 호출
> 셧다운 훅은 실행돼요
> ```
> `System.exit()`·`Runtime.halt()`, 프로세스 강제 종료(`kill -9`), JVM 충돌, 그리고 JVM이 끝날 때 아직 돌던 **데몬 스레드**의 `finally`는 실행되지 않아요. `try` 안에서 무한 루프나 교착 상태에 빠져도 당연히 `finally`에 도달하지 못해요. 프로세스 종료 시 꼭 해야 할 정리는 셧다운 훅(`Runtime.addShutdownHook`)으로 하는데, 이것도 `kill -9`에는 실행되지 않아요.

**핵심 정리** — `finally`는 어느 길로 나가든 메서드를 떠나기 직전에 실행돼요. `return` 값은 `finally` **전에** 저장돼요. `finally`에서 `return`하면 결과를 덮고 예외를 삼키고, `finally`에서 예외가 나면 원래 예외가 지워져요. JVM이 멈추면 `finally`도 없어요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `try` → (예외 시) 타입이 맞는 **첫** `catch` → `finally`. 맞는 `catch`가 없으면 `finally` 후 예외가 위로
> 2. `catch`는 자식 타입을 위에. `try`-`finally`만도 가능, `try`만은 불가
> 3. `try` 안의 변수는 `catch`·`finally`에서 안 보임
> 4. `return`의 값은 `finally` 전에 저장 → `finally`에서 변수를 바꿔도 결과는 그대로(객체 내용 변경은 보임)
> 5. `finally`에 `return`·`break`·`continue` 금지: 결과를 덮고 **예외를 삼킴**(`-Xlint:finally`로 경고)
> 6. `finally`의 예외는 원래 예외를 지움 → 자원 정리는 `try`-with-resources(억제된 예외로 둘 다 남김)
> 7. `System.exit`·`kill -9`·JVM 충돌·데몬 스레드 → `finally` 미실행

## 7. ✅ 스스로 설명해 보기

- [ ] 예외가 잡히는 경우와 잡히지 않는 경우의 실행 순서를 말할 수 있다
- [ ] `try`의 `return` 값이 `finally`에서 바뀌지 않는 이유를 설명할 수 있다
- [ ] `finally`의 `return`이 위험한 이유 두 가지를 말할 수 있다
- [ ] `finally`가 실행되지 않는 경우 세 가지를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> static void inner() {
>     try {
>         System.out.print("A ");
>         throw new IllegalArgumentException();
>     } catch (IllegalStateException e) {
>         System.out.print("B ");
>     } finally {
>         System.out.print("C ");
>     }
>     System.out.print("D ");
> }
> public static void main(String[] args) {
>     try { inner(); }
>     catch (RuntimeException e) { System.out.print("E "); }
>     finally { System.out.print("F "); }
>     System.out.println("G");
> }
> ```
> **정답**: `A C E F G`
> **해설**: `IllegalArgumentException`은 `IllegalStateException`이 아니니 `inner`의 `catch`(B)는 건너뛰어요. `inner`의 `finally`(C)는 실행되고, 예외는 `inner` 밖으로 나가니 D는 실행되지 않아요. `main`의 `catch (RuntimeException)`이 잡고(E), `finally`(F), 그리고 정상 흐름으로 돌아와 G.

> [!example]- 🧩 퀴즈 2: 이 잠금 코드의 문제는? (클릭해서 정답 확인)
> ```java
> try {
>     lock.lockInterruptibly();          // 기다리는 중에 인터럽트되면 InterruptedException
>     transfer(from, to, amount);
> } finally {
>     lock.unlock();
> }
> ```
> **정답**: 잠금을 얻는 호출이 `try` **안**에 있어서, 잠금을 얻기 **전에** 실패하면(여기서는 인터럽트) **얻지도 않은 잠금을 `finally`에서 풀려고** 해요. `ReentrantLock`은 이때 `IllegalMonitorStateException`을 던지고, 이 예외가 원래의 `InterruptedException`을 덮어써요(5절 함정 ③, 이 노트를 쓰며 JDK 25에서 확인).
> **해설**: 관용구는 "**`lock()`은 `try` 바로 앞**, `unlock()`은 `finally`"예요. `lock.lock(); try { … } finally { lock.unlock(); }`. 잠금을 얻는 데 성공한 경우에만 `try`에 들어가니, `finally`의 `unlock()`은 항상 얻은 잠금을 풀어요 → [[14-07_Lock과_ReentrantLock|14-07 Lock과 ReentrantLock]]

> [!success] ➡️ 다음 노트
> [[06-04_checked_vs_unchecked|06-04 checked vs unchecked]] — `IOException`은 왜 `catch`나 `throws` 없이는 컴파일이 안 되는지, 그리고 이 자바만의 선택을 두고 25년 넘게 이어진 논쟁을 정리해요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`finally`는 바이트코드에서 경로마다 복사된다, 예외 표의 `any`, 반환값이 저장되는 슬롯, 명세의 "갑작스러운 완료") → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/06-03/` (`Flow.java`, `Traps.java`, `NoFinally.java`, `FinallyBytecode.java`, `rules/`)

> [!todo] 🛠️ 실습 1 — 흐름과 함정
> ```bash
> cd _examples/06-03
> java Flow.java
> java Traps.java
> java NoFinally.java
> ```

> [!todo] 🛠️ 실습 2 — `finally`의 바이트코드
> ```bash
> javac -d out FinallyBytecode.java
> javap -c -p -cp out FinallyBytecode | sed -n '/static int f/,/^$/p'
> ```

> [!todo] 🛠️ 실습 3 — 규칙과 경고
> ```bash
> cd rules && for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
> ```
> `Traps.java`에서 `@SuppressWarnings("finally")`를 지우고 `javac -Xlint:finally`로 컴파일하면 경고 세 개가 나와요(`rules/README.txt`).

### 🔬 내부 동작

#### `finally`는 빠져나가는 길마다 **복사**돼요

`FinallyBytecode.f`는 `return` 세 군데(`try`의 두 곳, `catch`의 한 곳)와 예상하지 못한 예외, 이렇게 **네 가지 길**로 빠져나갈 수 있어요. `javap -c`로 보면 `finally`의 `cleanup()` 호출이 정확히 **네 번** 들어 있어요.

```text
 4: iconst_1
 5: istore_1                     ← 반환값 1을 슬롯 1에 먼저 저장
 6: invokestatic  cleanup        ← finally 복사본 ①
 9: iload_1
10: ireturn                      ← 저장해 둔 값을 반환
…
16: invokestatic  cleanup        ← 복사본 ② (return 2)
24: invokestatic  cleanup        ← 복사본 ③ (catch의 return 3)
29: astore_3                     ← 그 밖의 모든 예외를 받아서
30: invokestatic  cleanup        ← 복사본 ④
33: aload_3
34: athrow                       ← 다시 던짐
Exception table:
   from  to  target  type
     0    6    21    Class java/lang/IllegalStateException
    11   16    21    Class java/lang/IllegalStateException
     0    6    29    any                ← "어떤 예외든" = finally용
    11   16    29    any
    21   24    29    any                ← catch 블록 안의 예외도 finally로
```

- **`istore_1` → `cleanup` → `iload_1; ireturn`**: 4절의 "반환값을 먼저 따로 저장"이 바로 이 슬롯이에요. `finally`가 원래 변수를 바꿔도 이 슬롯은 그대로예요.
- **`any`**: 예외 표에서 타입 대신 `any`는 "무엇이든"이에요. `catch` 블록 안에서 난 예외(21~24)도 `finally`(29)로 가요.
- **복사하는 이유**: 예전 `javac`는 `jsr`/`ret`라는 "서브루틴 호출" 명령으로 `finally`를 한 벌만 두고 불렀어요. 하지만 이 방식은 검증을 어렵게 만들어서, 지금의 `javac`는 경로마다 복사하고, 클래스 파일 버전 51(Java 7) 이상에서는 `jsr`/`ret` 자체가 금지돼요(JVMS §4.9.1). 그래서 `finally`가 **길면** 메서드 바이트코드가 그만큼 여러 번 커져요. `finally`는 짧게, 긴 정리는 메서드로 빼세요 → [[15-05_바이트코드로_보는_자바_문법|15-05 바이트코드로 보는 자바 문법]]

#### 명세의 "갑작스러운 완료"

JLS §14.20.2는 `try`-`finally`를 **완료 이유**로 설명해요. 문장은 "정상적으로" 끝나거나, `return`·`break`·`continue`·`throw` 때문에 "**갑작스럽게**(abruptly)" 끝나요. 규칙은 이래요.

- `try`가 어떤 이유로 끝나든 `finally`를 실행한다.
- `finally`가 정상적으로 끝나면 → `try`의 원래 완료 이유(값 반환, 예외 등)가 유지된다.
- `finally`가 **갑작스럽게** 끝나면 → `try`의 원래 이유는 **버려지고** `finally`의 이유가 이긴다.

5절의 함정 ①②③은 모두 이 마지막 규칙 하나에서 나와요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | `try`-`catch`-`finally` | JLS 1판 §14.18 |
| 1.4.2 | `javac`가 `finally`를 경로마다 복사하기 시작(큰 `finally`나 옛 목표 버전에서는 여전히 `jsr` 사용) | JDK-4381996 |
| 6~7 | 목표 버전 6부터는 항상 복사. 클래스 파일 51(Java 7)부터 `jsr`·`jsr_w` 명령 금지 → `ret`도 쓸 일이 없어짐(타입 검사 검증기) | JVMS §4.9.1, §4.10.1 |
| 7 | `try`-with-resources, 억제된 예외, multi-catch | JSR 334 → [[06-06_try-with-resources\|06-06 try-with-resources]], [[06-07_multi-catch와_정밀한_재던지기\|06-07 multi-catch와 정밀한 재던지기]] |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`finally`는 무조건 실행된다"
> **사실**: "메서드(블록)를 떠날 때" 무조건이에요. `System.exit`, 프로세스 강제 종료, JVM 충돌, 종료 시점의 데몬 스레드처럼 **떠나지 않고 멈추는** 경우엔 실행되지 않아요(5절).

> [!bug] 🙅 흔한 오해: "`finally`에서 반환값을 바꿀 수 있다"
> **사실**: 이미 저장된 반환값은 바꿀 수 없어요(바이트코드의 별도 슬롯). 바꿀 수 있는 건 `finally`의 `return`으로 **덮어쓰기**(나쁜 코드)이거나, 반환될 객체의 **내용**을 고치는 것(헷갈리는 코드)뿐이에요.

### 🏭 20년차 실무 노트

- **`finally`의 일은 "정리"만.** 잠금 해제, 상태 플래그 복원, 타이머 측정 종료처럼 짧고 실패하지 않는 일만 두세요. 자원 닫기는 `try`-with-resources가 기본이에요.
- **잠금 관용구는 외워 두세요.** `lock.lock(); try { … } finally { lock.unlock(); }` — `lock()`은 `try` 바깥(퀴즈 2).
- **`finally`에서 예외가 날 수 있다면 감싸요.** `try`-with-resources를 쓸 수 없는 오래된 코드라면 `finally` 안에서 정리 예외를 잡아 로그로 남기고, 원래 예외는 그대로 전파되게 해요. 아니면 정리 예외를 원래 예외에 `addSuppressed`로 붙여요.
- **정적 분석으로 막아요.** `finally`의 `return`은 `-Xlint:finally`, ErrorProne의 `Finally` 검사, IntelliJ의 "return inside finally block" 경고로 잡혀요. 빌드에서 경고를 오류로 다루면 좋아요.

> [!danger] 🔥 실무 사고 — "결제 실패 원인이 로그에 없어요"
> **증상**: 간헐적인 결제 실패를 조사하는데, 로그에는 `SQLException: Connection is closed`만 남아 있었어요. 팀은 며칠 동안 커넥션 풀 설정만 들여다봤어요.
> **원인**: 결제 코드가 `try { … 결제 … } finally { conn.close(); }` 형태였어요. 실제로는 결제 중 PG(결제 대행사) 응답 시간 초과로 `SocketTimeoutException`이 났고, 그 처리 과정에서 커넥션이 이미 무효화된 상태였어요. 그래서 `finally`의 `conn.close()`가 다시 예외를 던졌고, 그 예외가 **원래의 시간 초과 예외를 대신해서**(5절 함정 ③) 위로 올라갔어요. 진짜 원인은 어디에도 기록되지 않았어요.
> **해결**: 자원 정리를 `try (Connection conn = …)` 형태의 `try`-with-resources로 바꿨어요. 이제 시간 초과 예외가 주 예외로 올라가고, `close()` 실패는 `Suppressed:`로 함께 찍혀요. PG 시간 초과에 대한 재시도·알림도 추가했어요.
> **교훈**: `finally`의 예외는 원래 예외를 **조용히 지워요.** 로그에 찍힌 예외가 "정리 중 예외"처럼 보이면, 그 앞에 사라진 진짜 원인이 있었는지 의심하세요. 자원 정리는 `try`-with-resources로.

### 🎤 면접 포인트

> [!question]- Q. `try`에서 `return`했는데 `finally`가 있으면 어떻게 되나요? `finally`에서 `return`하면요?
> **답변 뼈대**: `try`에서 `return`을 만나면 반환할 값이 먼저 저장되고, 그다음 `finally`가 실행된 뒤 저장된 값이 반환됩니다. 그래서 `finally`에서 반환하려던 지역 변수를 바꿔도 결과는 바뀌지 않지만, 반환할 객체의 내부 상태를 바꾸면 그 변경은 보입니다. `finally`에서 `return`하면 `try`나 `catch`의 반환값을 덮어쓰고, 진행 중이던 예외까지 버려서 예외가 사라집니다. 명세상 `finally`가 갑작스럽게 완료되면 `try`의 원래 완료 이유가 무시되기 때문입니다. 그래서 `finally`에는 `return`을 쓰지 않아야 합니다.
> **꼬리 질문** → "`finally`가 실행되지 않는 경우는?" → `System.exit`이나 `Runtime.halt`, 프로세스 강제 종료, JVM 충돌, JVM 종료 시점에 실행 중인 데몬 스레드 등 메서드를 떠나지 않고 JVM이 멈추는 경우입니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `Flow.java`(네 가지 흐름), `Traps.java`(`finally`의 `return` 덮어쓰기·예외 삼키기, 반환값 저장 시점, `finally` 예외의 덮어쓰기), `NoFinally.java`(`System.exit`·데몬 스레드에서 `finally` 미실행, 셧다운 훅 실행), `FinallyBytecode.java`의 `javap -c`(`finally` 4벌 복사, `any` 예외 표, 반환값 슬롯), `javac -Xlint:finally` 경고, `rules/R1~R3` 오류 메시지
- JLS 25 §14.20 (The `try` statement), §14.20.1 (Execution of `try`-`catch`), §14.20.2 (Execution of `try`-`finally` and `try`-`catch`-`finally`), §14.1 (Normal and Abrupt Completion of Statements)
- JVMS 25 §3.13 (Compiling `finally`), §4.9.1 (`jsr`/`ret` 금지 조건), §4.10.1 (Verification by Type Checking)
