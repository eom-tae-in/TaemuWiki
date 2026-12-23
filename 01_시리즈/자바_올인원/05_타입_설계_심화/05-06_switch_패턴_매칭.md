---
id: "05-06"
title: switch 패턴 매칭
part: "[[05-00_타입_설계_심화_지도]]"
level: 3
since: "21"
checked_jdk: 25
status: review
prereq: ["[[03-09_switch_표현식과_화살표_문법]]", "[[05-04_sealed_클래스]]", "[[05-05_instanceof_패턴_매칭]]"]
aliases: [switch 패턴 매칭, pattern matching for switch, case 패턴, when 가드, guard, case null, case null default, 완전성 검사, exhaustiveness, 지배, dominance, dominated by a preceding case label, MatchException, typeSwitch, SwitchBootstraps, 향상된 switch, enhanced switch, 방문자 패턴, visitor pattern, JEP 441]
tags: [java/types, java/pattern, java/switch, java/21, level/3]
---

# 05-06. switch 패턴 매칭 — `when` 가드, `null`, 완전성, 지배

> [!abstract] 🧭 이 노트의 자리
> **앞에서** `switch` 표현식과 화살표 문법([[03-09_switch_표현식과_화살표_문법|03-09]]), 닫힌 계층 `sealed`([[05-04_sealed_클래스|05-04]]), 그리고 `o instanceof String s` 타입 패턴([[05-05_instanceof_패턴_매칭|05-05]])을 배웠어요.
> **이 노트**에서 세 가지가 합쳐져요. `case Circle c ->`처럼 **패턴을 `case`에 넣고**, `when`으로 조건을 더하고, `case null`로 `null`까지 갈래로 다뤄요. 그리고 패턴 `switch`를 쓸 때 꼭 알아야 할 두 가지 컴파일러 규칙, **완전성**(빠진 경우가 없는가)과 **지배**(절대 실행될 수 없는 `case`가 있는가)를 정리해요.
> **다음**에는 패턴 안에 패턴을 넣어 `record`를 한 번에 분해하는 레코드 패턴을 봐요: [[05-07_레코드_패턴과_이름_없는_변수|05-07 레코드 패턴과 이름 없는 변수 _]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심 · 🆕 JDK 21

## 1. 한 문장으로, 그리고 비유

> **패턴 `switch`는 값을 상수와 비교하는 대신 "어떤 모양(타입·구조)인가"로 갈래를 나눠요. 위에서부터 차례로 패턴과 `when` 조건을 맞춰 보고 처음 맞는 `case`를 실행하며, 컴파일러는 모든 경우를 다뤘는지(완전성)와 쓸모없는 `case`가 없는지(지배)를 확인해 줘요.**

> [!tip] 🏭 자바 공장 비유 — 분류 컨베이어
> 상자가 컨베이어를 따라 **위에서부터** 분류 게이트를 하나씩 지나요. 각 게이트에는 "원형 부품이면"(타입 패턴)과 "그중 지름이 0이면"(`when` 가드) 같은 조건이 붙어 있고, **처음 맞는 게이트**로 빠져요.
> 설계 검토관(컴파일러)이 두 가지를 미리 봐 줘요. **"어느 게이트에도 안 걸리는 상자가 있나?"**(완전성)와 **"앞 게이트가 다 가져가서 절대 아무것도 안 오는 게이트가 있나?"**(지배). 그리고 빈 컨베이어(`null`)가 오면 기본은 비상 정지(NPE)인데, `case null` 게이트를 달아 둘 수 있어요.
>
> **비유가 깨지는 지점**: 검토관은 **가드의 내용은 보지 않아요.** "지름이 1 이상" 게이트 뒤에 "지름이 5 이상" 게이트를 두면, 뒤 게이트에 아무것도 안 오는데도 알려 주지 않아요(🔎 실무 사고). 검토관이 판단하는 건 타입과 상수뿐이에요.

## 2. 왜 필요할까 — `instanceof` 사다리와 방문자 패턴

닫힌 계층의 도형을 처리할 때, 지금까지의 방법은 둘이었어요.

**① `instanceof` 사다리** — 05-05에서 봤듯이 짧아졌어도 빠진 경우를 컴파일러가 못 잡아요.

**② 방문자(Visitor) 패턴** — 객체지향에서 "연산을 밖에 두면서도 빠짐을 컴파일러가 잡게" 하는 고전적인 방법이에요.

```java
interface ShapeVisitor<R> { R visitCircle(Circle c); R visitRect(Rect r); R visitTri(Tri t); }
interface Shape { <R> R accept(ShapeVisitor<R> v); }
record Circle(double r) implements Shape { public <R> R accept(ShapeVisitor<R> v) { return v.visitCircle(this); } }
// … Rect, Tri도 똑같이 accept를 구현
// 연산마다 Visitor 구현 클래스 하나
```

안전하지만 의식(儀式)이 많아요. 패턴 `switch`는 이걸 이렇게 줄여요.

```java
static String describe(Shape s) {
    return switch (s) {
        case Circle c when c.r() == 0   -> "점";
        case Circle c                   -> "원 (넓이 %.1f)".formatted(Math.PI * c.r() * c.r());
        case Rect r when r.w() == r.h() -> "정사각형 " + r.w();
        case Rect r                     -> "직사각형 " + r.w() + "x" + r.h();
        case Tri t                      -> "삼각형";
    };   // default 없음: Shape가 sealed라 Circle·Rect·Tri로 완전
}
```

```text
① 점 / 원 (넓이 3.1) / 정사각형 2.0 / 직사각형 2.0x3.0 / 삼각형
```

`Shape`에 새 도형을 추가하면 이 `switch`가 컴파일 오류가 나요. 방문자 패턴의 안전성은 그대로, 코드는 연산 하나에 함수 하나예요.

## 3. 패턴 `switch`의 문법

### 아무 타입이나 `switch`할 수 있어요

옛 `switch`는 정수 계열·`String`·`enum`만 받았지만, 패턴 `switch`는 **모든 참조 타입**을 받아요.

```java
static String format(Object o) {
    return switch (o) {
        case null                      -> "(없음)";
        case Integer i when i < 0      -> "음수 " + i;
        case Integer i                 -> "정수 " + i;
        case Long l                    -> "롱 " + l + "L";
        case String s when s.isBlank() -> "(빈 문자열)";
        case String s                  -> "문자열 \"" + s + "\"";
        case int[] arr                 -> "int 배열 길이 " + arr.length;
        case List<?> list              -> "리스트 " + list.size() + "개";
        default                        -> "기타 " + o.getClass().getSimpleName();
    };
}
```

```text
(없음) / 음수 -5 / 정수 7 / 롱 9L / (빈 문자열) / 문자열 "자바" / int 배열 길이 3 / 리스트 2개 / 기타 Double
```

| `case` 모양 | 뜻 |
|---|---|
| `case Circle c` | 타입 패턴. 맞으면 `c`에 담김 |
| `case Circle c when 조건` | 가드. 패턴이 맞고 **조건도 참**이어야 선택 |
| `case null` | 선택 값이 `null`일 때 |
| `case null, default` | `null`과 나머지 전부를 한 갈래로 |
| `case Fiat.KRW` | `enum` 상수를 **한정 이름**으로(선택 값이 `sealed` 인터페이스여도 됨, JDK 21+) |
| `case Crypto(String t)` | 레코드 패턴(05-07) |
| `case A _, B _` | 이름 없는 변수로 여러 패턴 묶기(JDK 22+, 05-07) |

### `null` — 기본은 여전히 NPE

`case null`이 없으면 패턴 `switch`도 `null`에 `NullPointerException`을 던져요. **`default`도 `null`은 받지 않아요.**

```java
switch (o) { case String s -> "문자열"; default -> "기타"; }   // o == null → NPE
switch (o) { case String s -> "문자열"; case null, default -> "문자열 아님(또는 null)"; }   // OK
```

`null`이 "값이 없음"이라는 정상적인 경우라면 `case null`로 드러내고, 와서는 안 되는 값이라면 일부러 빼서 NPE로 빨리 실패하게 둬요. 둘 다 **의도를 코드로 말하는** 선택이에요.

### `when` 가드 — 위에서부터, 실패하면 다음 `case`로

가드가 거짓이면 그 `case`를 건너뛰고 **바로 다음 `case`부터** 다시 맞춰 봐요. 실습 `GuardOrder.java`로 가드가 불리는 순서를 찍어 보면:

```text
hello world  → 긴문자열?✓                    = 긴 문자열
""           → 긴문자열?✗ 빈문자열?✓          = 빈 문자열
hi           → 긴문자열?✗ 빈문자열?✗ 글자들?✓  = 짧은 글자들
5            → 양수?✓                         = 양수
-5           → 양수?✗                         = 기타
3.0          →                                = 기타
```

타입이 안 맞는 `case`의 가드는 **아예 불리지 않아요**(`5`는 `String` 가드를 건너뜀). 가드에서 쓰는 지역 변수는 람다처럼 effectively final이어야 해요(`rules/R8`).

> [!example]- 🔮 예측해 보기: 무엇이 출력될까? (클릭해서 정답 확인)
> ```java
> sealed interface Currency permits Fiat, Crypto {}
> enum Fiat implements Currency { KRW, USD }
> record Crypto(String ticker) implements Currency {}
>
> static String symbol(Currency c) {
>     return switch (c) {
>         case Fiat.KRW         -> "₩";
>         case Fiat.USD         -> "$";
>         case Crypto(String t) -> t;
>     };
> }
> symbol(Fiat.USD) + symbol(new Crypto("BTC"))
> ```
> 컴파일될까요? `default`가 없는데요.
>
> **정답**: 컴파일되고 `$BTC`가 나와요.
> **해설**: `Currency`는 `Fiat`과 `Crypto`뿐이고, `Fiat`은 `KRW`·`USD`뿐이에요. 컴파일러는 `enum` 상수를 전부 나열한 것을 "`Fiat` 전체를 다뤘다"로 인정해요. 그래서 "상수 몇 개 + 데이터를 가진 경우"를 섞은 타입도 `default` 없이 완전해요(05-04의 `Command`와 같은 구조).

## 4. 완전성 — 빠진 경우가 없어야 해요

**`switch` 표현식**과 **향상된 `switch` 문**은 반드시 **완전**해야 해요. 향상된 `switch` 문은 ① 패턴이나 `case null`을 쓰거나 ② 선택 값의 타입이 옛 타입(`char`·`byte`·`short`·`int`와 그 박싱 타입, `String`, `enum`)이 **아닌**(예: `Object`, `sealed` 인터페이스) `switch` 문이에요. 그래서 `sealed` 인터페이스 `Currency`에 `case Fiat.KRW ->`만 쓴 `switch` 문은 패턴이 없어도 완전해야 해요. 옛 모양의 `switch` 문(옛 타입 + 상수만)은 호환성 때문에 예외예요(03-09).

```java
switch (o) {                                      // Object에 패턴을 쓴 switch "문"
    case String s  -> System.out.println("문자열");
    case Integer i -> System.out.println("정수");
}   // error: the switch statement does not cover all possible input values
```

완전하게 만드는 방법:

| 방법 | 예 | 새 경우가 생기면 |
|---|---|---|
| `sealed` 계층의 자식을 모두 나열 | `case Circle c`, `case Rect r`, `case Tri t` | **컴파일 오류** ✅ |
| `enum` 상수를 모두 나열 | `case Fiat.KRW`, `case Fiat.USD` | **컴파일 오류** ✅ |
| 무조건 패턴 | `case Object x`, `case Shape s` | 조용히 그 갈래로 |
| `default` | `default ->` | 조용히 그 갈래로 |

위 두 줄이 패턴 `switch`의 진짜 가치예요. 아래 두 줄은 완전성을 "빈칸 메우기"로 만들어 버려요. 그래서 **내 `sealed` 계층에는 `default`를 쓰지 않는** 게 원칙이에요(05-04의 흔한 오해).

> [!warning] ⚠️ 함정: 가드가 붙은 `case`는 완전성에 "반만" 들어가요
> ```java
> return switch (s) {
>     case Circle c when c.r() > 0 -> "원";
>     case Rect r -> "사각형";
>     case Tri t -> "삼각형";
> };   // error: does not cover all possible input values
> ```
> 컴파일러는 가드가 언제 참인지 모르니, 가드 있는 `case`는 "그 타입을 다뤘다"로 치지 않아요. `r() <= 0`인 `Circle`이 갈 곳이 없어요. 가드 없는 `case Circle c`를 뒤에 하나 더 둬야 해요.

## 5. 지배 — 절대 실행될 수 없는 `case`는 오류예요

`case`는 위에서부터 맞춰 보니, **앞의 `case`가 뒤의 `case`가 받을 것을 전부 가져가면** 뒤의 `case`는 죽은 코드예요. 컴파일러는 이걸 오류로 막아요.

```java
case CharSequence cs -> "글자들";
case String s        -> "문자열";        // error: this case label is dominated by a preceding case label
```

| 앞 | 뒤 | 결과 |
|---|---|---|
| `case CharSequence cs` | `case String s` | ❌ 지배당함(`String`은 `CharSequence`) |
| `case String s` | `case String s when …` | ❌ 가드 없는 쪽이 다 가져감 |
| `case String s when …` | `case String s` | ✅ 좁은 것 먼저 |
| `case Integer i` | `case 1` | ❌ 상수도 지배당함 |
| `case Integer i when i > 100` | `case 1` | ✅ 가드 있는 패턴은 상수를 지배하지 않음 |
| `default` | `case String s`, `case null` | ❌ `default`는 맨 뒤에 |

**규칙 하나로 기억하세요: 좁은 것(구체적인 타입, 가드 있는 것, 상수)이 위, 넓은 것이 아래.** 그리고 `case Object x` 같은 무조건 패턴과 `default`는 함께 쓸 수 없어요(`switch has both an unconditional pattern and a default label`).

**핵심 정리** — 패턴 `switch` = 모든 참조 타입 + 타입 패턴 + `when` 가드 + `case null`. 위에서부터 처음 맞는 `case`. 컴파일러가 **완전성**(표현식·향상된 `switch` 문)과 **지배**(죽은 `case`)를 검사하지만, 가드의 내용은 판단하지 않아요.

## 6. 그 밖의 규칙

- **패턴 변수를 가진 패턴은 묶을 수 없어요**: `case A a, B b ->`는 `illegal fall-through from a pattern`. 어느 쪽이 맞았는지에 따라 `a`나 `b` 중 하나가 없으니까요. 변수가 필요 없으면 `case A _, B _ ->`(JDK 22+).
- **콜론(`:`) 문법도 되지만 패턴으로 흘러 들어갈 수 없어요**: `illegal fall-through to a pattern`. 패턴 `switch`는 화살표로 쓰는 게 자연스러워요.
- **항상 거짓인 가드는 오류**: `case String s when false` → `this case label has a guard that is a constant expression with value 'false'`.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `switch (obj) { case Circle c -> …; case Rect r when r.w() == r.h() -> …; }` — 모든 참조 타입 가능
> 2. 위에서부터 차례로. 가드가 거짓이면 **다음 `case`부터** 다시. 타입이 안 맞으면 가드는 안 불림
> 3. `null`: `case null`이 없으면 NPE(`default`도 `null`은 안 받음). `case null, default ->`로 합칠 수 있음
> 4. **완전성**: 표현식, 그리고 향상된 `switch` 문(패턴·`case null`을 쓰거나 선택 값이 옛 타입이 아닌 것)은 필수. `sealed` 자식·`enum` 상수 전부 나열이면 `default` 불필요 → 새 경우 추가 시 컴파일 오류
> 5. 가드 있는 `case`는 완전성에 안 들어감 → 가드 없는 `case`로 마무리
> 6. **지배**: 좁은 것 위, 넓은 것 아래. 무조건 패턴 + `default` 동시 사용 불가
> 7. 컴파일러는 **가드끼리의 겹침은 모름** → 가드 순서는 직접 책임지고 테스트

## 8. ✅ 스스로 설명해 보기

- [ ] 패턴 `switch`가 방문자 패턴을 대신할 수 있는 이유를 말할 수 있다
- [ ] `case null`이 없을 때와 `case null, default`를 쓸 때의 차이를 설명할 수 있다
- [ ] 가드 있는 `case`가 완전성 검사에서 어떻게 취급되는지 말할 수 있다
- [ ] "지배당한다"는 오류가 나는 경우 세 가지를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 컴파일 오류는 몇 개, 어디? (클릭해서 정답 확인)
> ```java
> static String t(Object o) {
>     return switch (o) {
>         case Number n               -> "숫자";
>         case Integer i when i > 0   -> "양의 정수";
>         case String s when s.isEmpty() -> "빈 문자열";
>         case String s               -> "문자열";
>         case null                   -> "null";
>     };
> }
> ```
> **정답**: 문제는 두 개예요. ① `case Integer i when i > 0` — `Number`가 이미 모든 `Integer`를 가져가서 **지배당함** ② `switch` 전체 — `Object`인데 `Number`·`String`·`null`만 다뤄서 **완전하지 않음**(`LocalDate` 같은 것이 오면 갈 곳이 없음). 단, `javac`는 ①만 먼저 보고해요. ①을 고치고 다시 컴파일해야 ② `the switch expression does not cover all possible input values`가 나와요(지배는 앞 단계, 완전성은 뒤 단계에서 검사).
> **해설**: `Integer` `case`를 `Number` 위로 올리고, 마지막에 `default ->`(또는 `case Object x ->`)를 두면 돼요. `String`의 두 `case` 순서(가드 있는 쪽이 위)는 올바르고, `case null`은 어디에 둬도 되지만 `default` **뒤**에 두면 그것도 지배당한다는 오류가 나요.

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> sealed interface Animal permits Dog, Cat {}
> record Dog(String name, int age) implements Animal {}
> record Cat(String name) implements Animal {}
>
> static String greet(Animal a) {
>     return switch (a) {
>         case Dog d when d.age() < 1 -> d.name() + ": 강아지";
>         case Dog d                  -> d.name() + ": 개";
>         case Cat c                  -> c.name() + ": 고양이";
>     };
> }
> greet(new Dog("초코", 0)) + " / " + greet(new Dog("보리", 5)) + " / " + greet(null)
> ```
> **정답**: `greet(null)`에서 `NullPointerException`이 나서 아무것도 출력되지 않아요(앞의 두 호출 결과는 `초코: 강아지`, `보리: 개`).
> **해설**: 완전성(`Dog`·`Cat`)과 지배(가드 있는 `Dog`이 위)는 모두 올바르지만, **완전성은 `null`을 포함하지 않아요.** `null`을 정상 입력으로 받으려면 `case null -> "없음"`을 추가해야 해요.

> [!success] ➡️ 다음 노트
> [[05-07_레코드_패턴과_이름_없는_변수|05-07 레코드 패턴과 이름 없는 변수 _]] — `case Circle(double r)`처럼 패턴 안에서 컴포넌트를 바로 꺼내고, 패턴을 중첩하고, 필요 없는 부분은 `_`로 버리는 법을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`typeSwitch`와 "다시 시작 번호", `case null`은 `-1`번, JDK 25가 실행 중에 만드는 숨은 클래스, 완전성과 "나머지(remainder)", 제네릭 `sealed`의 완전성) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/05-06/` (`PatternSwitch.java`, `GuardOrder.java`, `Exhaustive.java`, `rules/`)

> [!todo] 🛠️ 실습 1 — 패턴 `switch`의 모든 모양
> ```bash
> cd _examples/05-06
> java PatternSwitch.java
> java GuardOrder.java
> java Exhaustive.java
> ```

> [!todo] 🛠️ 실습 2 — 지배·완전성 위반 모음
> ```bash
> cd rules && for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
> ```
> 예상 메시지는 `rules/README.txt`에 있어요.

> [!todo] 🛠️ 실습 3 — 바이트코드로 보기
> ```bash
> javac -d out PatternSwitch.java
> javap -c -p -cp out PatternSwitch | sed -n '/String describe/,/areturn/p'
> javap -v -cp out PatternSwitch | grep -A7 "^BootstrapMethods"
> ```

### 🔬 내부 동작

#### `typeSwitch` 한 번 + 정수 `switch` 한 번

`describe`를 `javap -c`로 보면 패턴 `switch`는 두 단계예요.

```text
 2: invokestatic  Objects.requireNonNull           ← case null이 없으니 null이면 NPE
 7: iconst_0
 8: istore_2                                       ← "다시 시작 번호" restart = 0
 9: aload_1
10: iload_2
11: invokedynamic typeSwitch:(LShape;I)I           ← 몇 번 case가 맞는지 계산
16: tableswitch { 0: 62, 1: 86, 2: 125, 3: 163, 4: 187, default: 52 }
52: new MatchException … athrow                    ← 숨은 default (05-04)
62: checkcast Circle                               ← case 0: Circle c when c.r() == 0
68: invokevirtual Circle.r()
72: dcmpl
73: ifeq 81                                        ← 가드 참 → "점"
76: iconst_1
77: istore_2                                       ← 가드 거짓 → restart = 1
78: goto 9                                         ← typeSwitch를 1번 case부터 다시!
```

`invokedynamic typeSwitch`의 부트스트랩 인자에는 `case` 순서대로 타입 목록이 들어 있어요(`Circle, Circle, Rect, Rect, Tri`). `typeSwitch(값, 시작 번호)`는 "시작 번호부터 보면서 처음 맞는 타입의 번호"를 돌려주고, 그 번호로 평범한 `tableswitch`가 점프해요. **가드가 거짓이면 시작 번호를 다음 칸으로 바꿔 `typeSwitch`를 다시 불러요.** 실습 `GuardOrder`에서 본 "실패하면 다음 `case`부터"가 바로 이 루프예요.

`case null`이 있으면 `requireNonNull`이 사라지고, `typeSwitch`가 `null`에 **`-1`** 을 돌려줘요. `format`의 바이트코드는 `tableswitch { -1: …, 0: …, … }`로 시작해요. `case null`이 "번호 -1번 `case`"인 셈이에요.

#### JDK 25의 `typeSwitch`는 실행 중에 클래스를 만들어요

`java.lang.runtime.SwitchBootstraps.typeSwitch`는 처음 호출될 때(`invokedynamic` 연결 시) `case` 목록을 보고 **`instanceof` 검사를 차례로 늘어놓은 바이트코드**를 Class-File API(`java.lang.classfile`)로 만들어, 호출한 클래스의 숨은(hidden) 중첩 클래스로 정의해요(JDK 25 소스 `generateTypeSwitch`). 만들어진 코드는 시작 번호로 `tableswitch`해서 해당 칸으로 뛴 뒤 **위에서부터 순서대로** 타입을 검사해요. 그래서:

- 정수 `switch`의 점프 표(O(1), 03-08)와 달리, 패턴 `switch`는 최악의 경우 `case` 수만큼 타입 검사를 해요. 보통은 JIT이 인라인하고 타입 프로파일로 최적화해서 신경 쓸 일이 거의 없지만, 아주 뜨거운 경로에 `case`가 수십 개라면 측정해 볼 만해요 → [[17-09_마이크로벤치마크와_JMH|17-09 마이크로벤치마크와 JMH]]
- 이 방식은 `invokedynamic`의 장점 그대로예요. **컴파일러는 "무엇을"(`case` 목록)만 정하고, "어떻게"는 JDK가 버전마다 더 좋게 바꿀 수 있어요.** 클래스 파일을 다시 컴파일하지 않아도 새 JDK에서 더 빨라질 수 있어요 → [[15-07_invokedynamic과_MethodHandle|15-07 invokedynamic과 MethodHandle]]

#### 완전성과 "나머지(remainder)"

명세(JLS §14.11.1.1)에서 "완전하다"는 **컴파일 시점에 아는 경우를 모두 다뤘다**는 뜻이에요. 그래도 실행 중에 어느 `case`에도 안 맞는 값이 있을 수 있고, 명세는 이를 **나머지(remainder)** 라고 불러요.

| 나머지 | 언제 생기나 | 실행 중 결과 |
|---|---|---|
| `null` | `case null`이 없을 때 | `NullPointerException` |
| 새 `sealed` 자식 | 라이브러리만 다시 컴파일(05-04 실습 3) | `MatchException` |
| 새 `enum` 상수 | `enum`만 다시 컴파일(03-09) | `MatchException` |
| 레코드 패턴의 `null` 컴포넌트 등 | 05-07에서 | `MatchException` |

그래서 컴파일러가 넣는 숨은 `default`가 필요해요. "소스 수준에서는 빠짐없음, 실행 수준에서는 안전장치"라는 두 겹 설계예요.

#### 제네릭 `sealed`의 완전성은 타입 인자까지 봐요

```java
sealed interface I<T> permits A, B {}
final class A implements I<String> {}
final class B<T> implements I<T> {}

static int f(I<Integer> i) {
    return switch (i) { case B<Integer> b -> 1; };   // 이것만으로 완전!
}
```

`A`는 `I<String>`만 될 수 있으니 `I<Integer>`일 수 없어요. 컴파일러는 이걸 계산해서 `B`만으로 완전하다고 인정해요(실습 `Exhaustive.java`). 완전성 검사가 단순한 "자식 이름 목록 대조"가 아니라 **타입 시스템 위의 계산**이라는 걸 보여 주는 예예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 17 | 패턴 `switch` 1차 Preview. 가드는 `case String s && s.isEmpty()` 문법 | JEP 406 |
| 18 | 2차 Preview(지배 검사 정교화 등) | JEP 420 |
| 19 | 3차 Preview. 가드가 **`when`** 으로 바뀜 | JEP 427 |
| 20 | 4차 Preview. 완전성 실패 시 `IncompatibleClassChangeError` 대신 `MatchException`(19부터 Preview API) | JEP 433 |
| 21 | **정식**. 괄호 패턴 제거, `case`에 한정된 `enum` 상수, `MatchException` 정식 API(`@since 21`) | JEP 441 |
| 22 | 이름 없는 변수·패턴 `_` 정식 → `case A _, B _` | JEP 456 → [[05-07_레코드_패턴과_이름_없는_변수\|05-07 레코드 패턴과 이름 없는 변수 _]] |
| 23~27 | 기본형 패턴 `case int i when …` (Preview, 28에서 철회) | JEP 455 … 532 → [[05-08_기본형_패턴\|05-08 기본형 패턴]] |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`default`가 있으면 `null`도 처리된다"
> **사실**: `default`는 `null`을 받지 않아요. `null`을 받으려면 `case null`이 따로 있어야 하고, 같은 처리를 원하면 `case null, default ->`로 써요. `null`을 갈래로 받을 수 있게 된 건 JDK 21의 패턴 `switch`부터예요. 옛 `switch`에서는 언제나 NPE였어요(03-08).

> [!bug] 🙅 흔한 오해: "컴파일러가 순서 문제를 다 잡아 준다"
> **사실**: 지배 검사는 **타입과 상수**만 봐요. `case Vip v when v.years() > 1` 뒤에 `case Vip v when v.years() > 5`를 두면, 뒤의 `case`는 절대 실행되지 않는데도 컴파일러는 아무 말도 하지 않아요. 가드는 임의의 식이라 컴파일러가 포함 관계를 판단할 수 없거든요(아래 실무 사고).

> [!bug] 🙅 흔한 오해: "패턴 `switch`는 다형성보다 나쁜 설계다"
> **사실**: 상황이 다를 뿐이에요. **종류가 자주 늘면** 다형성(클래스 하나 추가로 끝), **연산이 자주 늘고 종류는 닫혀 있으면** `sealed` + 패턴 `switch`(함수 하나 추가로 끝, 빠진 종류는 컴파일러가 알려 줌)가 나아요(04-22, 05-04의 표현 문제). 데이터와 연산을 분리하는 설계는 [[05-09_데이터_지향_프로그래밍|05-09 데이터 지향 프로그래밍]]에서 이어져요.

### 🏭 20년차 실무 노트

- **가드는 "구체적인 것 위로"를 습관으로.** 같은 타입에 가드가 여러 개면 범위가 좁은 조건(`years > 5`)을 위에 둬요. 경계값 테스트(정확히 1년, 5년)를 꼭 써요.
- **가드가 길어지면 메서드로 뽑아요.** `case Order o when isRefundable(o)`처럼 이름을 붙이면 `switch`가 "분류표"로 읽혀요. 가드 안에서 부수 효과(로그 외)를 내지 마세요. 가드가 몇 번 불릴지는 앞 `case`들에 달려 있어요.
- **`case null`은 경계에서만.** 외부 입력을 받는 곳에서 `case null`로 명시하고, 안쪽 도메인 코드에서는 `null`이 오지 않게 만들어 `case null`이 퍼지지 않게 해요.
- **`switch` 결과를 바로 `return`하는 작은 함수로.** 패턴 `switch` 하나가 함수 하나가 되면, 새 경우를 추가할 때 컴파일 오류 목록이 정확히 "고칠 함수 목록"이 돼요.

> [!danger] 🔥 실무 사고 — "5년 이상 VIP 할인이 한 번도 적용되지 않았어요"
> **증상**: 장기 VIP 고객에게 20% 할인을 주는 정책을 배포했는데, 몇 달 뒤 정산에서 20% 할인이 **단 한 건도** 없다는 걸 발견했어요. 오류도 경고도 없었어요.
> **원인**: 할인 계산 `switch`에 가드가 이렇게 쌓여 있었어요.
> ```java
> case Vip v when v.years() >= 1 -> 0.10;
> case Vip v when v.years() >= 5 -> 0.20;   // 5년 이상도 위에서 이미 걸림
> case Vip v                     -> 0.05;
> ```
> 5년 이상 고객도 첫 번째 가드(`>= 1`)에 먼저 걸려 10%를 받았어요. 컴파일러의 지배 검사는 가드끼리의 포함 관계를 판단하지 않아서 통과했고, 테스트는 "1년 고객 10%"와 "신규 고객 5%"만 확인했어요.
> **해결**: 가드를 좁은 조건부터 정렬했어요(`>= 5` → `>= 1` → 나머지). 그리고 등급 구간을 `enum VipTier { BASIC, GOLD, PLATINUM }`으로 먼저 계산해 두고 `switch`는 그 `enum`으로 하게 바꿔, 겹침 자체가 생길 수 없게 만들었어요.
> **교훈**: 가드의 순서는 컴파일러가 지켜 주지 않아요. 같은 타입에 겹칠 수 있는 가드가 여러 개면 ① 좁은 것부터 ② 경계값 테스트 ③ 가능하면 구간을 먼저 `enum`/`sealed` 값으로 바꿔 **컴파일러가 검사할 수 있는 형태**로 옮기세요.

### 🎤 면접 포인트

> [!question]- Q. Java 21의 `switch` 패턴 매칭에서 완전성 검사와 지배 검사를 설명해 주세요.
> **답변 뼈대**: 패턴 `switch`는 위에서부터 순서대로 패턴과 `when` 가드를 평가해 처음 맞는 `case`를 실행합니다. 완전성 검사는 `switch` 표현식과 향상된 `switch` 문(패턴이나 `case null`을 쓰거나, 선택 값이 정수 계열·`String`·`enum`이 아닌 `switch` 문)이 가능한 모든 입력을 다루는지 확인하는 것으로, `sealed` 계층의 하위 타입이나 `enum` 상수를 모두 나열하면 `default` 없이도 완전하다고 인정되고, 새 하위 타입이 추가되면 컴파일 오류가 납니다. 가드가 있는 `case`는 완전성에 포함되지 않습니다. 지배 검사는 앞의 `case`가 뒤의 `case`가 받을 값을 모두 가져가 뒤의 `case`가 실행될 수 없을 때 오류를 내는 것으로, 넓은 타입이 좁은 타입보다 먼저 오거나 가드 없는 패턴이 같은 타입의 가드 있는 패턴보다 먼저 오면 발생합니다. 다만 가드끼리의 포함 관계는 검사하지 않습니다.
> **꼬리 질문** → "`null`은 어떻게 처리되나요?" → `case null`이 없으면 `NullPointerException`이고, `default`는 `null`을 받지 않습니다. `case null` 또는 `case null, default`로 명시적으로 처리합니다. → "새 하위 타입이 추가됐는데 재컴파일하지 않으면?" → 컴파일러가 넣은 합성 `default`에서 `MatchException`이 발생합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `PatternSwitch.java`(타입 패턴·가드·`case null`·`case null, default`·한정 `enum` 상수·패턴 `switch` 문), `GuardOrder.java`(가드 평가 순서), `Exhaustive.java`(제네릭 `sealed` 완전성, 옛 `enum` `switch` 문), `rules/R1~R9` 오류 메시지, `case null` 없는 `switch`의 NPE(`Objects.requireNonNull`에서 발생), `javap -c`(`typeSwitch`, 다시 시작 번호 루프, `case null` = `-1`, 합성 `MatchException`), `javap -v`의 부트스트랩 인자
- JDK 25 소스: `java/lang/runtime/SwitchBootstraps.java`(`typeSwitch` → `generateTypeSwitch`: Class-File API로 숨은 중첩 클래스 생성, `null`이면 `-1`), `java/lang/MatchException.java`(`@since 21`)
- JLS 25 §14.11 (The `switch` Statement), §14.11.1 (Switch Blocks: 지배 규칙), §14.11.1.1 (Exhaustive Switch Blocks), §14.11.1.2 (Determining which Switch Label Applies at Run Time), §14.30 (Patterns), §15.28 (`switch` Expressions)
- JEP 406, JEP 420, JEP 427, JEP 433, JEP 441, JEP 456
