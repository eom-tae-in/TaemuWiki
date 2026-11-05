---
id: "06-07"
title: multi-catch와 정밀한 재던지기
part: "[[06-00_예외_처리_지도]]"
level: 2
since: "7"
checked_jdk: 25
status: review
prereq: ["[[06-04_checked_vs_unchecked]]", "[[06-05_throw·throws와_예외_전파]]"]
aliases: [multi-catch, 멀티 캐치, catch 여러 개, union catch, 유니온 타입, catch (A | B e), 정밀한 재던지기, precise rethrow, more precise rethrow, final rethrow, Alternatives in a multi-catch statement cannot be related by subclassing, multi-catch parameter may not be assigned, Project Coin]
tags: [java/exception, java/7, level/2]
---

# 06-07. multi-catch와 정밀한 재던지기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** checked 예외는 잡거나 선언해야 하고([[06-04_checked_vs_unchecked|06-04]]), 잡은 예외를 그대로 다시 던질 수 있다는 걸 봤어요([[06-05_throw·throws와_예외_전파|06-05]]).
> **이 노트**에서는 JDK 7(Project Coin)이 이 두 가지를 편하게 만든 작은 문법 둘을 봐요. 서로 다른 예외에 같은 처리를 할 때 **`catch (A | B e)`** 로 한 번에 잡는 multi-catch, 그리고 `catch (Exception e) { throw e; }`처럼 넓게 잡았다 그대로 던져도 `throws`에는 **실제로 날 수 있는 예외만** 쓰면 되게 해 주는 정밀한 재던지기예요. 짧은 노트지만, 둘 다 컴파일러가 예외 타입을 어떻게 "추적"하는지 보여 주는 좋은 예예요.
> **다음**에는 직접 예외 클래스를 만들고 원인을 연결하는 법을 봐요: [[06-08_사용자_정의_예외와_예외_체이닝|06-08 사용자 정의 예외와 예외 체이닝]]
>
> **본편** 약 12분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2 · 🆕 JDK 7

## 1. 한 문장으로, 그리고 비유

> **multi-catch `catch (IOException | SQLException e)`는 여러 예외 타입을 한 `catch`로 같은 방식으로 처리하는 문법이고, 정밀한 재던지기는 `catch (Exception e) { … throw e; }`처럼 넓게 잡았어도 `e`를 바꾸지 않고 그대로 던지면 컴파일러가 "실제로 날 수 있는 타입"만 던진다고 인정해 주는 규칙이에요.**

> [!tip] 🏭 자바 공장 비유 — 통합 대응반과 꼬리표를 떼지 않은 재보고
> **multi-catch**는 "납품 지연"과 "전화 불통"을 같은 대응반이 맡게 하는 **통합 대응반**이에요. 대응 절차가 똑같으면 반을 두 개 둘 이유가 없어요.
> **정밀한 재던지기**는 중간 관리자가 사고 보고서를 "기타 사고" 서랍에 넣었다가(넓게 잡음) **원래 꼬리표를 떼지 않고** 그대로 위로 올리면(그대로 던짐), 위층은 그 보고서가 원래 "납품 지연"이나 "전화 불통"이었다는 걸 그대로 안다는 규칙이에요.
>
> **비유가 깨지는 지점**: 통합 대응반은 두 사고의 **공통된 부분**만 다룰 수 있어요. "전화 불통"에만 있는 서류(`SQLException.getSQLState()`)는 통합 대응반 손에서는 꺼낼 수 없어요(3절).

## 2. 왜 필요할까 — 복사한 `catch`와 넓어진 `throws`

JDK 6까지는 같은 처리를 하려면 `catch`를 복사해야 했어요.

```java
try { load(); }
catch (IOException e)  { log(e); return fallback(); }
catch (SQLException e) { log(e); return fallback(); }     // 똑같은 코드
```

공통 부모인 `Exception`으로 한 번에 잡으면 짧아지지만, 이번엔 **버그(`RuntimeException`)까지** 같이 잡혀요(06-02 함정). 그리고 잡았다가 다시 던질 때 문제가 생겼어요.

```java
void process() throws Exception {          // JDK 6: throw e의 타입이 Exception이니 이렇게 넓혀야 했음
    try { load(); }                        //        (실제로 나는 건 IOException, SQLException뿐인데)
    catch (Exception e) { log(e); throw e; }
}
```

## 3. multi-catch — `catch (A | B e)`

```java
try { load(mode); return "성공"; }
catch (IOException | SQLException e) {
    return "실패(공통 처리): " + e.getClass().getSimpleName() + " " + e.getMessage();
}
```

```text
②1 실패(공통 처리): FileNotFoundException config.yml
②2 실패(공통 처리): SQLTimeoutException DB 응답 없음
```

세 가지 규칙이 있어요(실습 `rules/`).

| 규칙 | 오류 메시지(JDK 25) | 이유 |
|---|---|---|
| 대안끼리 **상속 관계면 안 됨** | `Alternatives in a multi-catch statement cannot be related by subclassing` | `FileNotFoundException \| IOException`은 `IOException` 하나로 충분 |
| 변수 `e`는 **암묵적으로 `final`** | `multi-catch parameter e may not be assigned` | `e`의 타입이 "A 또는 B"라서 무엇을 대입해야 할지 모호 |
| `e`의 타입은 **공통 부모** | 한쪽에만 있는 메서드: `cannot find symbol` | 컴파일러는 둘 중 무엇인지 모름 |

마지막 규칙을 보면, `NumberFormatException | ArithmeticException e`의 `e`는 두 타입의 가장 가까운 공통 부모인 `RuntimeException`처럼 다뤄져요.

```java
catch (NumberFormatException | ArithmeticException e) {
    RuntimeException asParent = e;            // OK
    return "잘못된 입력: " + asParent.getClass().getSimpleName();
}
// 값 25 / 잘못된 입력: NumberFormatException / 잘못된 입력: ArithmeticException
```

`IOException | SQLException e`라면 공통 부모가 `Exception`이라 `e.getSQLState()`는 부를 수 없어요. 한쪽 타입에만 맞는 처리가 필요하면 그건 **같은 처리가 아니니** `catch`를 나누는 게 맞아요.

## 4. 정밀한 재던지기 — 넓게 잡고, 정확하게 던지기

```java
static void precise(int mode) throws IOException, SQLException {   // Exception이 아님!
    try {
        load(mode);                         // IOException, SQLException을 던질 수 있음
    } catch (Exception e) {
        System.out.println("    로그: " + e);
        throw e;                            // e는 Exception 타입인데도 OK
    }
}
```

```text
    로그: java.io.FileNotFoundException: config.yml
④ IOException으로 잡힘: config.yml
    로그: java.sql.SQLTimeoutException: DB 응답 없음
④ SQLException으로 잡힘: DB 응답 없음
```

JDK 7부터 컴파일러는 `throw e`가 던질 수 있는 타입을 `e`의 **선언 타입**(`Exception`)이 아니라 "`try` 블록이 실제로 던질 수 있는 예외 중 이 `catch`에 걸리는 것"(`IOException`, `SQLException`, 그리고 unchecked들)으로 계산해요. 그래서 `throws`를 넓힐 필요가 없어요.

조건은 하나예요. **`catch` 변수를 다시 대입하지 않아야** 해요(effectively final). 대입하는 순간 컴파일러는 추적을 포기하고 `Exception`으로 취급해요.

```java
catch (Exception e) {
    e = new IOException("바꿈");
    throw e;                 // error: unreported exception Exception; must be caught or declared to be thrown
}
```

> [!example]- 🔮 예측해 보기: 컴파일될까? (클릭해서 정답 확인)
> ```java
> void run() throws IOException {
>     try {
>         Files.readString(Path.of("a.txt"));
>         Integer.parseInt("x");
>     } catch (Exception e) {
>         log(e);
>         throw e;
>     }
> }
> ```
> **정답**: 컴파일돼요.
> **해설**: `try` 안에서 날 수 있는 checked 예외는 `IOException`뿐이고, `NumberFormatException`은 unchecked라 선언할 필요가 없어요. 정밀한 재던지기 덕분에 `throw e`는 "`IOException` 또는 unchecked 예외"로 계산되니 `throws IOException`이면 충분해요. 다만 이 패턴은 **로그를 찍고 다시 던지는** 것이라, 06-05의 "로그 폭발" 함정을 조심해야 해요.

**핵심 정리** — multi-catch는 **같은 처리**를 한 번만 쓰게 해 주고(대안끼리 상속 관계 ❌, `e`는 `final`, 타입은 공통 부모), 정밀한 재던지기는 넓게 잡은 예외를 **바꾸지 않고** 던지면 `throws`를 실제 타입으로 좁게 유지하게 해 줘요.

> [!warning] ⚠️ 함정: multi-catch를 "넓게 잡기"의 핑계로 쓰지 마세요
> `catch (IOException | RuntimeException e)`는 문법적으로는 되지만, 결국 버그(`RuntimeException`)를 외부 실패와 **같은 방식으로** 처리하겠다는 뜻이에요. multi-catch는 "이 실패들은 **정말 같은 대응**이 맞다"고 판단될 때만 써요. 대응이 다르다면 `catch`를 나누세요.

## 5. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `catch (A | B e)` — 서로 다른 예외에 **같은 처리**를 한 번만 (JDK 7)
> 2. 대안끼리 상속 관계 금지, `e`는 암묵적 `final`, `e`의 타입은 대안들의 **공통 부모**
> 3. 한쪽에만 있는 메서드가 필요하면 → 같은 처리가 아니니 `catch`를 나누기
> 4. 정밀한 재던지기: `catch (Exception e) { throw e; }`여도 `throws`에는 **실제로 날 수 있는** checked 예외만 (JDK 7)
> 5. 조건: `e`를 재대입하지 않기(effectively final). 재대입하면 `Exception`으로 계산
> 6. 바이트코드: multi-catch는 처리 코드 **한 벌**에 예외 표 항목만 여러 개

## 6. ✅ 스스로 설명해 보기

- [ ] multi-catch의 세 가지 규칙과 각각의 이유를 말할 수 있다
- [ ] 정밀한 재던지기가 없었다면 어떤 `throws`를 써야 했는지 설명할 수 있다
- [ ] 정밀한 재던지기가 동작하지 않게 되는 조건을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 어떤 것이 컴파일될까? (클릭해서 정답 확인)
> ```java
> // (가)
> catch (IllegalArgumentException | NumberFormatException e) { }
> // (나)
> catch (IOException | InterruptedException e) { Thread.currentThread().interrupt(); }
> // (다)
> catch (IOException | SQLException e) { e = null; }
> // (라)
> catch (UncheckedIOException | IllegalStateException e) { throw new RuntimeException(e); }
> ```
> **정답**: (나)와 (라)만 컴파일돼요(각 `try` 안에서 해당 checked 예외가 날 수 있다고 가정).
> **해설**: (가) `NumberFormatException`은 `IllegalArgumentException`의 자식이라 상속 관계 오류. (다) multi-catch 변수는 `final`이라 대입 불가. (나)는 문법상 맞지만 `IOException`일 때도 인터럽트 상태를 세우니 **같은 처리가 맞는지** 의심해 봐야 하는 코드예요. (라)는 둘 다 unchecked이고 상속 관계가 아니라 OK.

> [!example]- 🧩 퀴즈 2: `throws`에 무엇을 써야 할까? (클릭해서 정답 확인)
> ```java
> void sync() throws ??? {
>     try {
>         fetchRemote();      // throws IOException
>         saveLocal();        // throws SQLException
>         Thread.sleep(10);   // throws InterruptedException
>     } catch (Exception e) {
>         metrics.increment("sync.fail");
>         throw e;
>     }
> }
> ```
> **정답**: `throws IOException, SQLException, InterruptedException`
> **해설**: 정밀한 재던지기로 `throw e`가 던질 수 있는 checked 예외는 `try` 안에서 날 수 있는 세 가지로 계산돼요. `throws Exception`도 컴파일은 되지만 호출자에게 정보를 잃게 해요(06-04). 그리고 `InterruptedException`을 이렇게 그대로 다시 던지는 건 괜찮지만, 삼키는 경우라면 인터럽트 상태를 복원해야 해요 → [[13-04_스레드_제어|13-04 스레드 제어]]

> [!success] ➡️ 다음 노트
> [[06-08_사용자_정의_예외와_예외_체이닝|06-08 사용자 정의 예외와 예외 체이닝]] — 도메인에 맞는 예외 클래스를 직접 만드는 법, 원인을 연결해 `Caused by:` 사슬을 만드는 법, 그리고 좋은 예외 메시지의 조건을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(multi-catch의 바이트코드는 처리 코드 한 벌, 공통 부모 계산(lub), `throw` 문이 던질 수 있는 타입의 명세 규칙) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/06-07/` (`MultiCatch.java`, `rules/`)

> [!todo] 🛠️ 실습 1 — multi-catch와 정밀한 재던지기
> ```bash
> cd _examples/06-07
> java MultiCatch.java
> ```

> [!todo] 🛠️ 실습 2 — 규칙 위반 모음
> ```bash
> cd rules && for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
> ```

> [!todo] 🛠️ 실습 3 — 바이트코드 비교
> ```bash
> javac -d out MultiCatch.java
> javap -c -p -cp out MultiCatch | sed -n '/String oldStyle/,/^$/p'
> javap -c -p -cp out MultiCatch | sed -n '/String multi/,/^$/p'
> ```

### 🔬 내부 동작

#### multi-catch는 처리 코드 한 벌, 예외 표 항목 여러 개

`oldStyle`과 `multi`의 예외 표를 비교하면:

```text
oldStyle:                                  multi:
  0   6    7   Class java/io/IOException     0   6    7   Class java/io/IOException
  0   6   18   Class java/sql/SQLException   0   6    7   Class java/sql/SQLException   ← 같은 target
```

`oldStyle`은 처리 코드가 두 벌(target 7과 18)이고, `multi`는 **한 벌**(target 7)에 예외 표 항목만 두 개예요. 문자열 연결 `invokedynamic`도 `oldStyle`에는 두 번, `multi`에는 한 번 나와요. 그래서 multi-catch는 소스만 짧아지는 게 아니라 **바이트코드도** 작아져요. 반면 06-03에서 본 `finally`는 경로마다 **복사**되니, 둘의 컴파일 전략은 반대예요.

#### 공통 부모(lub)의 계산

JLS §14.20은 multi-catch 변수의 선언 타입을 "대안 타입들의 **최소 상한**(least upper bound, lub)"으로 정해요(§4.10.4). `IOException | SQLException`의 lub는 `Exception`이에요. 대안들이 같은 인터페이스를 구현하면 lub가 "부모 클래스 & 인터페이스" 같은 **교집합 타입**이 될 수도 있어서, 그 인터페이스의 메서드도 부를 수 있어요. 예를 들어 두 예외가 모두 직접 만든 `Retryable` 인터페이스를 구현한다면 `e.retryAfter()`를 부를 수 있어요.

#### `throw` 문이 "던질 수 있는" 타입 — 명세의 규칙

JLS §11.2.2는 `throw` 문이 던질 수 있는 예외를 정해요. 보통은 `throw` 식의 **정적 타입**이지만, 그 식이 `catch` 매개변수이고 그 매개변수가 **final이거나 effectively final**이면 이렇게 계산해요.

1. 그 `try` 블록이 던질 수 있는 예외 중에서,
2. 이 `catch`가 잡을 수 있는(할당 가능한) 것이면서,
3. 이 `catch`보다 **앞의 `catch`들이 이미 잡은 것은 뺀** 것.

3번 덕분에 `catch (FileNotFoundException e) { … } catch (Exception e) { throw e; }`라면 두 번째 `throw e`는 `FileNotFoundException`을 빼고 계산해요. 컴파일러가 `try`의 예외 흐름을 꽤 정교하게 추적한다는 걸 보여 주는 규칙이에요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 7 | multi-catch, 정밀한 재던지기(더 정확한 재던지기) — `try`-with-resources·다이아몬드·문자열 `switch` 등과 함께 Project Coin | JSR 334 |
| 8 | 람다·익명/내부 클래스가 **캡처하는 지역 변수**에 "effectively final"이면 충분하게 되면서 이 개념이 널리 쓰이게 됨(재던지기 규칙도 같은 개념) | JLS 8 §4.12.4, §15.27.2 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "multi-catch의 `e`는 실제 예외 타입으로 다룰 수 있다"
> **사실**: 실행 중에는 실제 타입(`FileNotFoundException` 등)이지만, **컴파일러가 보는 타입**은 공통 부모예요. 한쪽에만 있는 메서드를 부르려면 `instanceof` 패턴으로 다시 나눠야 하는데(05-05), 그렇게 해야 한다면 애초에 `catch`를 나누는 게 맞아요.

> [!bug] 🙅 흔한 오해: "`catch (Exception e) { throw e; }`를 쓰면 `throws Exception`이 필요하다"
> **사실**: JDK 7부터는 `e`를 바꾸지 않으면 필요 없어요. 오래된 코드나 블로그 글에서 습관적으로 남아 있는 `throws Exception`은 정밀한 재던지기로 좁힐 수 있는 경우가 많아요.

### 🏭 20년차 실무 노트

- **multi-catch는 "같은 대응"일 때만.** 리뷰할 때 "이 두 실패에 대한 대응이 정말 같아야 하나?"를 물어보세요. 재시도할 실패(일시적인 네트워크 오류)와 재시도하면 안 되는 실패(인증 실패)를 한데 묶는 실수가 흔해요.
- **정밀한 재던지기는 "공통 사전 처리 + 그대로 전파"에 좋아요.** 메트릭 증가, 트랜잭션 표시, 컨텍스트 정리처럼 예외 종류와 상관없이 해야 하는 일을 한 `catch`에서 하고 그대로 던져요. 단 로그는 최종 처리하는 곳에서 한 번만(06-05).

> [!danger] 🔥 실무 사고 — "인증 실패가 재시도 폭풍을 일으켰어요"
> **증상**: 외부 결제 API의 인증서가 만료된 날, 우리 서버가 그 API에 초당 수천 건의 요청을 쏟아부어 상대 쪽에서 IP를 차단했어요.
> **원인**: 호출 코드가 `catch (SocketTimeoutException | AuthenticationException e) { retryWithBackoff(); }`처럼 "**일시적 실패**"와 "**영구적 실패**"를 multi-catch로 묶어 같은 재시도 정책을 적용했어요. 시간 초과는 재시도로 회복되지만 인증 실패는 몇 번을 다시 해도 실패해요. 게다가 백오프의 최대 대기 시간 설정이 잘못돼 사실상 즉시 재시도했어요.
> **해결**: `catch`를 나눠 인증 실패는 **재시도 없이** 즉시 실패하고 경보를 울리게 했어요. 재시도 가능한 예외는 공통 인터페이스(`Retryable`)나 별도 상위 타입으로 묶어 "재시도해도 되는가"를 타입으로 표현했어요.
> **교훈**: multi-catch는 "**같은 대응**"이라는 판단을 코드에 새기는 문법이에요. 그 판단이 틀리면 버그도 한꺼번에 묶여요. 묶기 전에 "이 실패들은 재시도·사용자 메시지·경보 수준이 정말 같은가?"를 확인하세요.

### 🎤 면접 포인트

> [!question]- Q. multi-catch와 정밀한 재던지기에 대해 설명해 주세요.
> **답변 뼈대**: 둘 다 Java 7의 Project Coin으로 추가됐습니다. multi-catch는 `catch (IOException | SQLException e)`처럼 여러 예외 타입을 하나의 `catch`로 같은 방식으로 처리하는 문법으로, 대안들은 서로 상속 관계일 수 없고, 변수는 암묵적으로 `final`이며, 변수의 정적 타입은 대안들의 공통 상위 타입입니다. 바이트코드에서도 처리 코드는 한 벌이고 예외 표 항목만 여러 개 생깁니다. 정밀한 재던지기는 `catch (Exception e) { throw e; }`처럼 넓은 타입으로 잡았더라도 `e`가 effectively final이면 컴파일러가 `try` 블록에서 실제로 던질 수 있는 예외 타입만으로 `throw`의 타입을 계산해, `throws`에 `Exception` 대신 구체적인 예외만 선언할 수 있게 해 주는 규칙입니다.
> **꼬리 질문** → "multi-catch를 쓰면 안 되는 경우는?" → 묶인 예외들에 대한 올바른 대응이 다를 때입니다. 예를 들어 재시도할 일시적 오류와 재시도하면 안 되는 영구적 오류를 묶으면 잘못된 정책이 적용됩니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `MultiCatch.java`(복사한 `catch` vs multi-catch, 공통 부모, 정밀한 재던지기), `rules/R1~R5` 오류 메시지, `javap -c`(multi-catch: 같은 target의 예외 표 항목 2개, 처리 코드 한 벌)
- JLS 25 §14.20 (multi-catch: 대안 규칙, 암묵적 `final`, lub 타입), §11.2.2 (Exception Analysis of Statements: `catch` 매개변수 재던지기), §4.10.4 (Least Upper Bound), §4.12.4 (effectively final)
- JSR 334 (Project Coin)
