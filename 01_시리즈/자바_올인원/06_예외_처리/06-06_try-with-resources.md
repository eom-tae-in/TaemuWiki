---
id: "06-06"
title: try-with-resources
part: "[[06-00_예외_처리_지도]]"
level: 2
since: "7"
checked_jdk: 25
status: review
prereq: ["[[06-03_try-catch-finally]]", "[[06-05_throw·throws와_예외_전파]]"]
aliases: [try-with-resources, try with resources, TWR, AutoCloseable, Closeable, close, 자원 닫기, 자원 누수, resource leak, 억제된 예외, suppressed exception, addSuppressed, getSuppressed, Suppressed, 닫는 순서, 파일 디스크립터 누수, Files.lines 닫기]
tags: [java/exception, java/io, java/7, level/2]
---

# 06-06. try-with-resources — `AutoCloseable`, 닫는 순서, 억제된 예외

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `finally`로 자원을 닫으면, 닫다가 난 예외가 진짜 원인을 **지워 버리는** 함정을 봤어요([[06-03_try-catch-finally|06-03]]). 예외가 프레임을 하나씩 버리며 올라가는 되감기도 봤고요([[06-05_throw·throws와_예외_전파|06-05]]).
> **이 노트**에서는 JDK 7이 그 문제를 언어 차원에서 해결한 문법, `try`-with-resources를 봐요. 자원이 **어떤 순서로** 닫히는지, **언제**(catch보다 먼저) 닫히는지, 닫다가 난 예외가 어떻게 **억제된 예외**로 보존되는지를 애니메이션과 실행 기록으로 확인하고, 닫지 않은 자원이 실제로 파일 디스크립터를 얼마나 새게 하는지 세어 봐요.
> **다음**에는 같은 JDK 7에 들어온 multi-catch와 "정밀한 재던지기"를 봐요: [[06-07_multi-catch와_정밀한_재던지기|06-07 multi-catch와 정밀한 재던지기]]
>
> **본편** 약 20분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2 · ⭐ 핵심 · 🎬 애니메이션 · 🆕 JDK 7

## 1. 한 문장으로, 그리고 비유

> **`try (자원 선언) { … }`은 괄호 안에서 연 `AutoCloseable` 자원들을, 블록을 어떻게 빠져나가든 연 순서의 반대로 `close()`해 줘요. 본문에서 난 예외가 주 예외가 되고, 닫다가 난 예외는 버려지지 않고 주 예외에 "억제된 예외"로 붙어요.**

> [!tip] 🏭 자바 공장 비유 — 빌린 공구는 반납대에서 자동으로
> 작업을 시작할 때 공구를 빌려요(자원 열기). 예전에는 퇴근 정리 당번(`finally`)이 일일이 반납했는데, 반납하다 공구를 떨어뜨리면 그 소동에 묻혀 **원래 사고 보고서가 분실**되곤 했어요(06-03).
> `try`-with-resources는 **자동 반납대**예요. 작업대를 떠나는 순간(정상이든 사고든) 빌린 순서의 **반대로** 반납하고, 반납 중에 문제가 생기면 원래 사고 보고서에 **"추가 사항"으로 덧붙여요.** 원래 보고서는 절대 바뀌지 않아요.
>
> **비유가 깨지는 지점**: 자동 반납은 **괄호 안에서 빌린 공구**만 해 줘요. 본문 안에서 따로 빌린 공구는 여전히 내 책임이에요. 그리고 반납대에 맡긴 공구가 "반납했다"는 표시만 하고 실제로 놓아주지 않는다면(잘못 구현한 `close()`) 반납대도 어쩔 수 없어요.

## 2. 왜 필요할까 — 닫는 코드는 길고, 틀리기 쉬웠어요

JDK 6까지 자원을 "제대로" 닫는 코드는 이랬어요.

```java
BufferedReader r = null;
try {
    r = new BufferedReader(new FileReader(path));
    return r.readLine();
} finally {
    if (r != null) {
        try { r.close(); }
        catch (IOException ignore) { }      // 닫기 실패를 삼키지 않으면 원래 예외가 지워지고(06-03),
    }                                        // 삼키면 닫기 실패를 영영 모름
}
```

자원이 두 개면 `finally` 안에 `try`가 중첩되고, 하나를 빼먹거나 순서를 틀리기 쉬웠어요. JDK 7의 `try`-with-resources는 이걸 이렇게 줄여요.

```java
try (BufferedReader r = Files.newBufferedReader(path)) {
    return r.readLine();
}
```

그리고 위 코드의 딜레마(닫기 실패를 삼킬 것인가, 원래 예외를 잃을 것인가)를 **억제된 예외**로 해결해요. 둘 다 남겨요.

## 3. 규칙 — 여는 순서, 닫는 순서, 닫는 시점

![[06-06_try-with-resources.svg]]

> [!note] 🎬 장면 해설
> ①② 괄호 안의 자원을 **선언 순서대로** 열어요. A를 열고, A를 이용해 B를 열어요.
> ③ 본문에서 예외 E1이 나면 본문은 그 자리에서 멈춰요.
> ④ **`catch`로 가기 전에** 자원부터 닫아요. 순서는 연 순서의 **반대**(B → A). B를 닫다가 E2가 나도 멈추지 않고, E2는 E1의 억제된 예외로 붙어요.
> ⑤ 이어서 A를 닫아요. 하나가 실패해도 나머지는 계속 닫아요.
> ⑥ 이제야 `catch`가 E1을 받아요. `e.getSuppressed()`에 E2도 들어 있어요.
> ⑦ 마지막으로 `finally`.
> ⑧ 옛 `try`-`finally`였다면 E2가 E1을 덮어써서 진짜 원인이 사라졌어요(06-03 함정 ③).

실습 `Twr.java`로 다섯 가지 상황의 실행 순서를 찍어 보면:

```text
① 정상: 닫기는 연 순서의 반대
    A 열림 → B 열림 → B 사용 → 본문 끝 → B 닫힘 → A 닫힘 → finally
② 본문 실패: 닫기가 catch보다 먼저
    A 열림 → B 열림 → B 사용 → B 닫힘 → A 닫힘 → catch(B 사용 중 실패, 억제 []) → finally
③ 본문 실패 + 닫기 둘 다 실패: 주 예외는 본문, 닫기 예외는 억제됨
    … → B 닫힘 → A 닫힘 → catch(B 사용 중 실패, 억제 [B 닫기 실패, A 닫기 실패]) → finally
④ 본문 정상 + 닫기 둘 다 실패: 먼저 닫힌 B의 예외가 주 예외
    … → 본문 끝 → B 닫힘 → A 닫힘 → catch(B 닫기 실패, 억제 [A 닫기 실패]) → finally
⑤ B 열기 실패: 이미 열린 A만 닫힘
    A 열림 → B 열기 실패 → A 닫힘 → catch(B 열기 실패, 억제 []) → finally
```

| 규칙 | 내용 |
|---|---|
| 여는 순서 | 선언 순서대로. 뒤의 자원이 앞의 자원을 쓸 수 있어요(`a.prepare(…)`) |
| 닫는 순서 | **반대 순서**(나중에 연 것부터). 의존하는 쪽을 먼저 닫아야 하니까요 |
| 닫는 시점 | `catch`·`finally`보다 **먼저**. `catch`에서는 자원이 이미 닫혀 있어요 |
| 주 예외 | 본문의 예외가 있으면 그것. 없으면 처음 실패한 `close()`의 예외 |
| 억제된 예외 | 그 밖의 `close()` 예외들이 **닫힌 순서대로** `getSuppressed()`에 |
| 열기 실패 | 이미 열린 자원만 닫아요(⑤). 열리지 않은 B는 닫지 않아요 |
| `null` 자원 | `close()`를 부르지 않아요(NPE 없음) |
| JDK 9+ | 바깥에서 만든 **effectively final** 변수를 그대로 쓸 수 있어요: `try (outside) { … }` |

> [!example]- 🔮 예측해 보기: `catch`에서 자원을 쓰면? (클릭해서 정답 확인)
> ```java
> try (BufferedReader r = Files.newBufferedReader(path)) {
>     parse(r.readLine());
> } catch (ParseException e) {
>     log.warn("잘못된 줄, 다음 줄로 재시도");
>     parse(r.readLine());          // ?
> }
> ```
> **정답**: 컴파일 오류예요. `r`은 `try` 괄호 안에서 선언한 변수라 `catch`에서 보이지 않아요(`cannot find symbol`). 설령 바깥 변수(`try (r)`)로 바꿔서 보이게 하더라도, `catch`에 들어온 시점에는 이미 **닫혀 있어서** `IOException: Stream closed`가 나요.
> **해설**: 자원은 `catch`보다 먼저 닫혀요. 자원을 계속 써야 하는 처리는 `try` **본문 안에서**(안쪽 `try`-`catch`로) 해야 해요.

**핵심 정리** — 괄호 안 자원은 선언 순서로 열리고 **반대 순서로**, **`catch`보다 먼저** 닫혀요. 본문 예외가 주 예외, `close()` 예외들은 억제된 예외로 붙어요. 열기에 실패한 자원은 닫지 않고, `null` 자원은 건너뛰어요.

## 4. 억제된 예외 읽기

실습 `Compare.java`는 같은 상황(본문에서 "결제 실패", `close()`에서 "연결 닫기 실패")을 두 방식으로 비교해요.

```text
try-finally        → 잡힌 예외: 연결 닫기 실패 / 억제: 0
try-with-resources → 잡힌 예외: 결제 실패: PG 시간 초과 / 억제: 연결 닫기 실패
```

`printStackTrace()`로 출력하면 억제된 예외는 **`Suppressed:`** 로 들여쓰기되어 나와요.

```text
java.lang.RuntimeException: 결제 실패: PG 시간 초과
	at Compare.newStyle(Compare.java:12)
	at Compare.main(Compare.java:16)
	…
	Suppressed: java.lang.IllegalStateException: 연결 닫기 실패
		at Compare$Conn.close(Compare.java:4)
		... 7 more
```

`Caused by:`(원인, 06-08)와 헷갈리지 마세요. `Caused by:`는 "이 예외를 **일으킨** 예외"이고, `Suppressed:`는 "이 예외를 처리하는 **도중에 추가로** 난 예외"예요 → [[06-09_스택_트레이스_읽는_법|06-09 스택 트레이스 읽는 법]]

## 5. `AutoCloseable`과 `Closeable`, 그리고 자원이 되는 것들

| | `java.lang.AutoCloseable`(7) | `java.io.Closeable`(5) |
|---|---|---|
| `close()`의 `throws` | `Exception` | `IOException` |
| 여러 번 호출 | 부작용 허용(하지만 **멱등을 강력히 권장**) | **멱등이어야 함**(두 번째 호출은 아무 효과 없음) |
| 관계 | — | JDK 7부터 `AutoCloseable`을 상속 |

`AutoCloseable.close()`가 `throws Exception`이라, 직접 `AutoCloseable` 타입으로 선언하면 숨은 `close()` 호출의 예외도 처리해야 해요(`exception thrown from implicit call to close() on resource variable 'r'`, `rules/R4`). 구현할 때는 **구체적인 예외만, 가능하면 예외 없이** 선언하라는 게 Javadoc의 권고예요. 그리고 `close()`에서 **`InterruptedException`을 던지지 말라**고 해요. 억제되면 스레드의 인터럽트 상태와 꼬이니까요.

**`try`-with-resources로 닫아야 하는 대표적인 것들**: 파일·소켓 스트림, `Files.lines`·`Files.list`·`Files.walk`가 돌려준 `Stream`(내부에 열린 파일이 있어요), JDBC `Connection`·`Statement`·`ResultSet`, `ExecutorService`(JDK 19+, 05장 실습에서 써 봤어요), `HttpClient`(JDK 21+), FFM API의 `Arena`.

> [!warning] ⚠️ 함정: `Files.lines()`도 자원이에요
> 보통의 컬렉션 `stream()`은 닫을 필요가 없지만, `Files.lines(path)`는 **열린 파일을 쥔** 스트림이에요. 실습 `Leak.java`로 열린 파일 디스크립터(fd)를 세어 보면:
> ```text
> 시작: 열린 fd 8개
> Files.lines를 닫지 않고 500번 → 열린 fd 508개
> System.gc() 후            → 열린 fd 8개  (GC 전까지는 새고 있었음)
> try-with-resources로 500번 → 열린 fd 8개
> ```
> 닫지 않은 500개가 그대로 쌓였어요. GC가 돌면 JDK 내부의 정리 장치(`Cleaner`)가 **언젠가** 닫아 주지만, 그게 언제일지는 아무도 몰라요. 그 전에 운영체제의 fd 한도(보통 1024~수만 개)에 닿으면 `Too many open files`로 새 파일도, 새 소켓도 못 열어요 → [[16-12_finalize의_문제와_Cleaner|16-12 finalize의 문제와 Cleaner]]

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `try (A a = …; B b = …) { … }` — 블록을 어떻게 나가든 `close()` 자동 호출
> 2. 열기는 선언 순서, 닫기는 **반대 순서**, 그리고 **`catch`·`finally`보다 먼저**
> 3. 주 예외 = 본문 예외(없으면 첫 `close()` 예외), 나머지 `close()` 예외 = `getSuppressed()`
> 4. 열기 실패 → 이미 연 것만 닫음 / `null` 자원 → 건너뜀 / JDK 9+ `try (바깥_effectively_final_변수)`
> 5. `AutoCloseable.close() throws Exception`(멱등 권장), `Closeable.close() throws IOException`(멱등 필수)
> 6. 스택 트레이스의 `Suppressed:`(처리 중 추가 예외) ≠ `Caused by:`(원인)
> 7. `Files.lines`·`Files.list` 스트림, JDBC 객체, `ExecutorService`(19+)도 자원 — 안 닫으면 fd 누수(스트림·JDBC) 또는 스레드 누수(`ExecutorService`, JVM이 안 끝날 수도)

## 7. ✅ 스스로 설명해 보기

- [ ] 자원이 두 개일 때 여는 순서와 닫는 순서, 그 이유를 말할 수 있다
- [ ] 본문과 `close()`가 모두 예외를 던지면 무엇이 주 예외가 되는지 말할 수 있다
- [ ] `catch` 블록에서 자원이 이미 닫혀 있는 이유를 설명할 수 있다
- [ ] `Files.lines()`를 `try`-with-resources로 감싸야 하는 이유를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력은? (클릭해서 정답 확인)
> ```java
> record R(String n) implements AutoCloseable {
>     R { System.out.print("open-" + n + " "); }
>     public void close() { System.out.print("close-" + n + " "); }
> }
> try (R a = new R("a"); R b = new R("b"); R c = new R("c")) {
>     System.out.print("body ");
>     throw new IllegalStateException();
> } catch (IllegalStateException e) {
>     System.out.print("catch ");
> } finally {
>     System.out.println("finally");
> }
> ```
> **정답**: `open-a open-b open-c body close-c close-b close-a catch finally`
> **해설**: 선언 순서로 열고, 반대 순서로 닫고, 닫은 **뒤에** `catch`, 마지막에 `finally`. `record`도 `AutoCloseable`을 구현할 수 있어요(05-03).

> [!example]- 🧩 퀴즈 2: 이 코드에서 새는 자원은? (클릭해서 정답 확인)
> ```java
> try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(path), "UTF-8"))) {
>     return r.readLine();
> }
> ```
> **정답**: 평소에는 안 새요. `r.close()`가 감싼 스트림들을 차례로 닫으니까요. 하지만 `FileInputStream`이 열린 **뒤** `InputStreamReader`나 `BufferedReader`의 생성자가 예외를 던지면(예: 지원하지 않는 문자셋 이름), `r`에 대입되지 못해 아무도 `FileInputStream`을 닫지 않아요.
> **해설**: 자원을 **따로 선언**하면 안전해요. `try (var in = new FileInputStream(path); var r = new BufferedReader(new InputStreamReader(in, UTF_8))) { … }`. 이러면 `in`은 열리자마자 관리 대상이 돼요(3절 ⑤). 더 간단히는 `Files.newBufferedReader(path)`처럼 한 번에 만들어 주는 API를 써요.

> [!success] ➡️ 다음 노트
> [[06-07_multi-catch와_정밀한_재던지기|06-07 multi-catch와 정밀한 재던지기]] — `catch (IOException | SQLException e)`로 여러 예외를 한 번에 잡는 법, 그리고 `catch (Exception e) { throw e; }`가 실제로 날 수 있는 예외만 선언해도 되게 만든 "정밀한 재던지기"를 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(컴파일러가 만드는 코드: 숨은 `close()`와 `addSuppressed`, `null` 검사는 필요할 때만, 자기 억제 금지, 억제를 끈 예외) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/06-06/` (`Twr.java`, `Compare.java`, `Leak.java`, `rules/`)

> [!todo] 🛠️ 실습 1 — 순서와 억제된 예외
> ```bash
> cd _examples/06-06
> java Twr.java
> java Compare.java
> ```

> [!todo] 🛠️ 실습 2 — 파일 디스크립터 누수 세기 (리눅스·macOS)
> ```bash
> java Leak.java
> ```

> [!todo] 🛠️ 실습 3 — 규칙과 컴파일된 모습
> ```bash
> cd rules && for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
> cd .. && javac -d out Compare.java && javap -c -p -cp out Compare | sed -n '/newStyle/,/Exception table/p'
> ```

### 🔬 내부 동작

#### 컴파일러가 대신 써 주는 코드

`newStyle()`의 `try (Conn c = new Conn()) { throw … }`는 이렇게 컴파일돼요(JDK 25 `javac`).

```text
 0: new Compare$Conn … astore_0          ← 자원 c
 8: new RuntimeException("결제 실패…")
17: athrow                                ← 본문의 예외
18: astore_1                              ← (본문 예외를 잡아 t에 보관)
19: aload_0
20: invokevirtual Compare$Conn.close      ← 숨은 close()
23: goto 32
26: astore_2                              ← close()의 예외
27: aload_1
28: aload_2
29: invokevirtual Throwable.addSuppressed ← t.addSuppressed(closeEx)
32: aload_1
33: athrow                                ← 원래 예외 t를 다시 던짐
Exception table:
   8   18   18   Class java/lang/Throwable   ← 본문의 모든 예외
  19   23   26   Class java/lang/Throwable   ← close() 중의 예외
```

자바 코드로 풀면 대략 이래요(JLS §14.20.3.1).

```java
Conn c = new Conn();
Throwable primary = null;
try {
    /* 본문 */
} catch (Throwable t) {
    primary = t;
    throw t;
} finally {
    if (c != null) {                       // ← 자원이 null일 수 있을 때만
        if (primary != null) {
            try { c.close(); } catch (Throwable s) { primary.addSuppressed(s); }
        } else {
            c.close();
        }
    }
}
```

자원 식이 `new …`처럼 **절대 `null`이 될 수 없으면** `javac`는 `null` 검사를 생략해요(위 바이트코드에 `ifnull`이 없어요). 메서드 호출 결과처럼 `null`일 수 있으면 `ifnull` 검사가 들어가요(실습에서 확인). 그리고 이 모든 게 `catch`·`finally`보다 **안쪽**에 만들어져서, 사용자가 쓴 `catch`·`finally`는 자원이 닫힌 뒤에 실행돼요.

#### 억제에 관한 두 가지 안전장치

- **자기 억제 금지**: `t.addSuppressed(t)`는 `IllegalArgumentException("Self-suppression not permitted")`이에요. 본문과 `close()`가 **같은 예외 객체**를 던지는 경우(예: 미리 만들어 둔 예외를 재사용하는 자원)에 이 예외가 날 수 있어요. 06-02의 "예외는 던지는 자리에서 새로 만들라"가 여기서도 중요해요.
- **억제를 끈 예외**: 06-02에서 본 보호 생성자로 `enableSuppression = false`인 예외는 `addSuppressed`를 무시해요. JVM이 메모리가 부족할 때 쓰려고 미리 만들어 둔 `OutOfMemoryError`처럼, 공유되는 예외 객체에 억제 목록이 쌓이지 않게 하는 장치예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 5 | `java.io.Closeable` | JDK 5 |
| 7 | `try`-with-resources, `AutoCloseable`, `Throwable.addSuppressed`·`getSuppressed`, `Closeable extends AutoCloseable` | JSR 334 (Project Coin) |
| 8 | `Stream`이 `AutoCloseable`(`BaseStream`), `Files.lines` 등 자원을 쥔 스트림 | JDK 8 |
| 9 | 바깥의 effectively final 변수를 자원으로: `try (r) { … }` | JEP 213 |
| 19 | `ExecutorService`가 `AutoCloseable`(`close()`는 작업이 끝날 때까지 기다림) | JDK 19 |
| 21 | `HttpClient`가 `AutoCloseable` | JDK 21 |
| 22 | FFM API 정식, `Arena`(네이티브 메모리 수명)를 `try`-with-resources로 | JEP 454 → [[15-17_Foreign_Function_&_Memory_API\|15-17 Foreign Function & Memory API]] |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`try`-with-resources를 쓰면 예외가 자동으로 처리된다"
> **사실**: 자동으로 되는 건 **닫기**뿐이에요. 본문의 예외는 그대로 전파되고, `catch`가 없으면 위로 올라가요. 예외 처리는 여전히 `catch`나 호출자의 몫이에요.

> [!bug] 🙅 흔한 오해: "GC가 언젠가 닫아 주니 자원을 안 닫아도 된다"
> **사실**: `Leak.java`처럼 `Cleaner`가 결국 닫아 주는 경우도 있지만, **언제** 닫을지 보장이 없어요. GC는 메모리가 부족할 때 돌지 fd가 부족할 때 돌지 않아요. 힙이 넉넉한 서버에서는 GC가 한참 안 돌아서 fd가 먼저 바닥나요. 그리고 모든 자원이 `Cleaner`를 갖고 있지도 않아요(04-18, [[16-12_finalize의_문제와_Cleaner|16-12 finalize의 문제와 Cleaner]]).

### 🏭 20년차 실무 노트

- **자원을 돌려주는 메서드를 만들면 이름이나 문서로 알려요.** `Stream<Order> streamAll()`이 DB 커서를 쥐고 있다면, 호출자가 닫아야 한다는 걸 Javadoc과 반환 타입(`AutoCloseable`을 구현한 래퍼)으로 드러내요. 스프링 데이터의 `Stream` 반환 쿼리도 `try`-with-resources로 써야 해요.
- **`close()`를 구현할 땐 멱등하게, 먼저 "닫힘" 표시를.** Javadoc의 권고대로, 실제 해제 작업이 실패할 수 있다면 내부 상태를 먼저 "닫힘"으로 바꾸고 자원을 놓은 뒤 예외를 던져요. 두 번 불려도 안전하게.
- **`lsof -p <pid> | wc -l`로 fd를 세요.** "Too many open files"가 나기 전에 모니터링 지표(프로세스의 열린 fd 수)를 두면 누수를 조기에 잡아요 → [[18-01_JDK_도구_지도|18-01 JDK 도구 지도]]

> [!danger] 🔥 실무 사고 — "새벽마다 'Too many open files'로 서버가 멈춰요"
> **증상**: 리포트 생성 서버가 며칠에 한 번, 주로 새벽 배치 시간에 `java.io.IOException: Too many open files`를 내며 새 요청을 받지 못했어요. 재시작하면 한동안 멀쩡했어요.
> **원인**: 리포트 템플릿을 읽는 코드가 `Files.lines(template).filter(…).collect(…)`였어요. 스트림을 닫지 않아서 호출마다 fd가 하나씩 남았어요. 낮에는 요청이 드물어 GC 때 `Cleaner`가 정리했지만, 새벽 배치가 짧은 시간에 수만 번 호출하면서 GC가 돌기 전에 fd 한도(이 서버 기준 4096)를 넘었어요. 힙에는 여유가 많아 GC가 거의 돌지 않은 것도 한몫했어요(실습 `Leak.java`와 같은 현상).
> **해결**: `try (Stream<String> lines = Files.lines(template))`로 바꾸고, 템플릿은 시작할 때 한 번 읽어 캐시하게 했어요. 프로세스의 열린 fd 수를 모니터링 지표에 추가해 경고를 걸었어요.
> **교훈**: 자원 누수는 **부하가 몰릴 때만** 드러나서 재현이 어려워요. 정적 분석(IntelliJ의 "AutoCloseable used without 'try'-with-resources", ErrorProne의 `StreamResourceLeak`)으로 미리 잡고, fd 수를 지표로 지켜보세요.

### 🎤 면접 포인트

> [!question]- Q. `try`-with-resources는 `try`-`finally`로 자원을 닫는 것과 비교해 무엇이 좋은가요?
> **답변 뼈대**: 괄호 안에 선언한 `AutoCloseable` 자원을 블록을 어떻게 빠져나가든 자동으로 닫아 주어 코드가 짧고 빠뜨릴 위험이 없습니다. 여러 자원은 선언의 역순으로, `catch`와 `finally`보다 먼저 닫힙니다. 가장 큰 차이는 예외 처리입니다. `try`-`finally`에서 `close()`가 예외를 던지면 본문에서 난 원래 예외가 사라지지만, `try`-with-resources는 본문의 예외를 주 예외로 유지하고 `close()`에서 난 예외를 `addSuppressed`로 붙여 둘 다 보존합니다. 스택 트레이스에서는 `Suppressed:`로 보입니다.
> **꼬리 질문** → "`Closeable`과 `AutoCloseable`의 차이는?" → `Closeable`은 JDK 5의 I/O용 인터페이스로 `close()`가 `IOException`을 던지고 멱등이어야 합니다. `AutoCloseable`은 JDK 7에 `try`-with-resources를 위해 추가된 상위 인터페이스로 `close()`가 `Exception`을 던지며 멱등이 권장 사항입니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `Twr.java`(다섯 가지 순서, `null` 자원, JDK 9 바깥 변수), `Compare.java`(`try`-`finally` vs `try`-with-resources, `Suppressed:` 출력), `Leak.java`(fd 8 → 508 → GC 후 8 → 8), `rules/R1~R4` 오류 메시지, `javap -c`(숨은 `close()`·`addSuppressed`, `null`일 수 있는 자원에만 `ifnull`)
- JDK 25 소스: `java/lang/AutoCloseable.java`(`@since 1.7`, `close()` 권고: 구체적인 예외, `InterruptedException` 금지, 멱등 권장), `java/lang/Throwable.java`(`addSuppressed`, `"Self-suppression not permitted"`)
- JLS 25 §14.20.3 (try-with-resources), §14.20.3.1 (Basic try-with-resources: 변환 규칙), §14.20.3.2 (Extended try-with-resources)
- JSR 334, JEP 213
- 그림: `_설계문서/tools/scenes/s06_06_try_with_resources.py`
