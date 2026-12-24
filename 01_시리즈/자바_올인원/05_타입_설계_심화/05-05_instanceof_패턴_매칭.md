---
id: "05-05"
title: instanceof 패턴 매칭
part: "[[05-00_타입_설계_심화_지도]]"
level: 2
since: "16"
checked_jdk: 25
status: review
prereq: ["[[04-11_다형성]]", "[[05-04_sealed_클래스]]"]
aliases: [instanceof, 패턴 매칭, pattern matching for instanceof, 타입 패턴, type pattern, 패턴 변수, pattern variable, binding variable, 흐름 범위, flow scoping, 다운캐스팅, JEP 394]
tags: [java/types, java/pattern, java/16, level/2]
---

# 05-05. instanceof 패턴 매칭 — 검사와 캐스트를 한 번에

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 부모 타입으로 받은 객체를 자식 타입으로 꺼내려면 `instanceof`로 검사하고 `(Dog)`로 캐스트해야 했어요([[04-11_다형성|04-11]]). 그리고 `sealed`로 "자식은 이 셋뿐"인 닫힌 계층을 만들었죠([[05-04_sealed_클래스|05-04]]).
> **이 노트**에서는 검사·캐스트·변수 선언을 한 번에 하는 **타입 패턴** `o instanceof String s`를 배워요. 핵심은 **패턴 변수가 어디서 살아 있는가**(흐름 범위)예요. `&&`·`||`·`!`·조기 반환과 섞일 때의 규칙, 함정, 그리고 바이트코드까지 봐요.
> **다음**에는 이 패턴들을 `switch`에 넣어 `instanceof` 사다리를 한 번에 정리하는 법을 봐요: [[05-06_switch_패턴_매칭|05-06 switch 패턴 매칭]]
>
> **본편** 약 15분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2 · 🆕 JDK 16

## 1. 한 문장으로, 그리고 비유

> **`o instanceof String s`는 "`o`가 `String`이면 참, 그리고 그때만 `String` 타입 변수 `s`에 담아 준다"는 뜻이에요. 검사·캐스트·변수 선언 세 줄이 한 줄이 되고, `s`는 검사가 참인 게 확실한 곳에서만 쓸 수 있어요.**

> [!tip] 🏭 자바 공장 비유 — 검수대의 "확인 후 바로 분류"
> 예전 검수대에서는 상자를 보고 "이거 유리 제품이네"(검사), 다시 "유리 제품으로 취급하자"(캐스트), "유리 바구니에 담자"(변수 선언)를 따로 했어요. 패턴 매칭은 **"유리 제품이면 유리 바구니 `s`에 바로 담기"** 를 한 동작으로 해요.
> 그리고 유리 바구니 `s`는 **검사를 통과한 통로에만** 놓여 있어요. "유리가 아니면" 쪽 통로에는 바구니가 없어요.
>
> **비유가 깨지는 지점**: 바구니가 어느 통로에 있는지는 사람이 아니라 **컴파일러가 코드의 흐름(`&&`, `||`, `!`, `return`)을 보고 계산**해요. 그래서 "`if`가 끝나면 사라진다" 같은 단순한 블록 규칙이 아니에요(3절).

## 2. 왜 필요할까 — 같은 타입 이름을 세 번 쓰던 시절

```java
if (o instanceof String) {      // ① 검사
    String s = (String) o;      // ② 캐스트 ③ 변수 선언 — String을 또 두 번
    return s.length();
}
```

`String`을 세 번 썼고, 검사와 캐스트가 떨어져 있어서 실수할 틈이 있어요. 복사·붙여 넣기로 검사는 `Integer`로 바꾸고 캐스트는 `String`으로 남겨 두면, 컴파일은 되고 실행 중에 `ClassCastException`이 나요.

```java
if (o instanceof String s) {    // 검사 + 캐스트 + 선언
    return s.length();
}
```

실습 `Patterns.java`에서 두 방식을 컴파일해 비교하면 **바이트코드가 완전히 같아요**(🔎 더 깊이). 성능 차이 없이 실수할 틈만 없앤 문법이에요.

## 3. 패턴 변수는 어디서 살아 있을까 — 흐름 범위

규칙은 하나예요. **"검사가 참이라는 게 확실한 곳에서만"** 패턴 변수를 쓸 수 있어요. 컴파일러가 이걸 코드 흐름으로 계산해요(흐름 범위, flow scoping).

### ① `&&` 오른쪽 — 쓸 수 있어요

```java
return o instanceof String s && s.length() > 5;
// "hi" → false, "hello world" → true, null → false
```

`&&`는 왼쪽이 참일 때만 오른쪽을 실행하니, 오른쪽에서는 `s`가 확실히 있어요.

### ② `||` 오른쪽 — 못 써요

```java
return o instanceof String s || s.isEmpty();   // error: cannot find symbol
```

`||`는 왼쪽이 **거짓**일 때 오른쪽을 실행해요. 그때 `o`는 `String`이 아니니 `s`가 없어요(`rules/R1`).

### ③ 부정 + 조기 반환 — `if` **뒤에서** 쓸 수 있어요

```java
if (!(o instanceof String s)) {
    return "문자열 아님";
}
return s.toUpperCase() + "!";     // 여기서 s가 살아 있어요
// "hey" → HEY!, 3.14 → 문자열 아님
```

`if` 블록이 **반드시 빠져나가니**(`return`·`throw`), `if` 뒤에 도착했다면 검사가 참이었다는 뜻이에요. 메서드 맨 앞에서 "아니면 돌려보내기"(guard clause)를 쓰는 흔한 모양이에요. 단, `return`을 빼먹으면 `if` 뒤에서 `s`를 못 써요(`rules/R5`).

### ④ 부정 + `||` — 오른쪽에서 쓸 수 있어요

```java
if (!(o instanceof String s) || s.isBlank()) return "빈 값";
return "값: " + s.strip();
// null → 빈 값, "   " → 빈 값, " hi " → 값: hi, 42 → 빈 값
```

`||` 오른쪽은 왼쪽 `!(…)`이 거짓일 때, 즉 `o`가 `String`일 때 실행돼요. 그래서 `s`를 쓸 수 있고, `if`를 지나친 뒤에도 써요(실습 `Negation.java`).

| 자리 | `s` 사용 | 이유 |
|---|---|---|
| `x instanceof T s && 여기` | ✅ | 왼쪽이 참일 때만 실행 |
| `x instanceof T s \|\| 여기` | ❌ | 왼쪽이 거짓일 때 실행 |
| `x instanceof T s ? 여기 : 저기` | 여기만 ✅ | 조건 연산자도 같은 원리 |
| `if (x instanceof T s) {여기} else {저기}` | 여기만 ✅ | `else`는 거짓인 쪽(`R2`) |
| `if (!(x instanceof T s)) return; 여기` | ✅ | 거짓이면 이미 빠져나감 |

> [!example]- 🔮 예측해 보기: 출력은? (클릭해서 정답 확인)
> ```java
> static String name = "필드";
> static String which(Object o) {
>     if (o instanceof String name) return "패턴 변수 → " + name;
>     return "필드 → " + name;
> }
> which("인자");  which(7);
> ```
> **정답**: `패턴 변수 → 인자`, `필드 → 필드`
> **해설**: 패턴 변수는 **필드를 가릴 수(shadowing)** 있어요. `if` 안에서는 패턴 변수 `name`, 밖에서는 다시 필드 `name`이에요. 같은 이름이 코드 흐름에 따라 다른 것을 가리키니 헷갈리기 쉬워요. 반면 이미 있는 **지역 변수**와 같은 이름은 오류예요(`variable s is already defined`, `rules/R6`). 필드와 같은 이름은 피하는 게 좋아요.

## 4. 그 밖의 규칙

- **`null`은 항상 거짓**: `null instanceof String s`는 `false`라서 `NullPointerException` 걱정 없이 써요.
- **절대 성공할 수 없는 검사는 컴파일 오류**: `Integer i`에 `i instanceof String s` → `incompatible types: Integer cannot be converted to String`(`R3`). `sealed` 계층에서는 이 판단이 더 정확해져요(05-04).
- **제네릭은 안전할 때만**: `Collection<String> c`에서 `c instanceof List<String> list`는 OK. 하지만 `Object o`에서 `o instanceof List<String>`은 `Object cannot be safely cast to List<String>`(`R4`). 실행 중에는 `<String>`이 지워져서 확인할 방법이 없거든요 → [[09-06_타입_소거|09-06 타입 소거]]
- **항상 참인 패턴도 OK(JDK 21+)**: `String str`에 `str instanceof CharSequence cs`는 JDK 20까지 오류였고, 21부터 허용돼요(`R7`).
- **패턴 변수는 `final`이 아니에요**: 재대입할 수 있어요(`s = s + "def"`). 막고 싶으면 `instanceof final String s`라고 써요. 하지만 재대입은 읽는 사람을 헷갈리게 하니 피하세요.

### `equals`가 한 줄이 돼요

```java
@Override public boolean equals(Object o) {
    return o instanceof Point p && x == p.x && y == p.y;
}
```

04-17에서 본 모양이에요. `null` 검사, 타입 검사, 캐스트, 필드 비교가 한 식에 들어가요.

> [!warning] ⚠️ 함정: `instanceof` 사다리는 패턴이 생겨도 여전히 냄새예요
> ```java
> if (shape instanceof Circle c) { … }
> else if (shape instanceof Square q) { … }
> else if (shape instanceof Triangle t) { … }
> else throw new IllegalStateException();
> ```
> 패턴 덕분에 짧아졌을 뿐, 04-11에서 본 문제는 그대로예요. 새 도형이 생기면 조용히 마지막 `throw`로 가요. 열린 계층이면 각 클래스의 메서드로 옮기고(다형성), 닫힌 계층이면 `sealed` + **`switch`** 로 바꿔 컴파일러가 빠진 경우를 잡게 하세요 → [[05-06_switch_패턴_매칭|05-06 switch 패턴 매칭]]

**핵심 정리** — `x instanceof T v` = 검사 + 캐스트 + 선언. `v`는 검사가 참인 게 확실한 곳(`&&` 오른쪽, 참 쪽 블록, 부정 + 조기 반환 뒤)에서만 살아 있어요. `null`은 거짓, 불가능한 검사는 컴파일 오류.

## 5. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `if (o instanceof String s)` → 참이면 `s`가 `String`으로 준비됨. 바이트코드는 옛 방식과 동일
> 2. 흐름 범위: `&&` 오른쪽 ✅, `||` 오른쪽 ❌, `else` ❌, `!(… instanceof T v)` + `return` 뒤 ✅
> 3. `!(o instanceof T v) || 조건` → 오른쪽과 `if` 뒤에서 `v` 사용 가능
> 4. `null instanceof …`는 항상 `false`
> 5. 불가능한 검사·안전하지 않은 제네릭은 컴파일 오류. 항상 참인 패턴은 JDK 21부터 OK
> 6. 패턴 변수는 필드를 가릴 수 있지만 같은 범위의 지역 변수와는 충돌
> 7. 사다리가 길어지면 → 다형성(열린 계층) 또는 `sealed` + `switch`(닫힌 계층)

## 6. ✅ 스스로 설명해 보기

- [ ] `o instanceof String s && s.isEmpty()`는 되고 `||`는 안 되는 이유를 설명할 수 있다
- [ ] 메서드 앞부분의 `if (!(o instanceof T t)) return …;` 뒤에서 `t`를 쓸 수 있는 이유를 말할 수 있다
- [ ] `Object`를 `List<String>`으로 패턴 매칭할 수 없는 이유를 말할 수 있다
- [ ] `instanceof` 사다리를 무엇으로 바꿔야 하는지 열린/닫힌 계층으로 나눠 말할 수 있다

> [!example]- 🧩 퀴즈 1: 컴파일될까? (클릭해서 정답 확인)
> ```java
> String a(Object o) {
>     while (!(o instanceof String s)) {
>         o = String.valueOf(o);
>     }
>     return s;
> }
> ```
> **정답**: 컴파일돼요.
> **해설**: `while` 조건이 거짓이 되어야 반복을 빠져나오는데, `!(…)`이 거짓이라는 건 `o`가 `String`이라는 뜻이에요. 그리고 반복 안에 `break`가 없으니 `while` 뒤에 도착했다면 반드시 그 상태예요. 컴파일러는 이렇게 **빠져나오는 길이 모두 "참"을 거치는지**로 범위를 계산해요. 반복 안에 `break`를 넣으면 `return s`가 오류로 바뀌어요.

> [!example]- 🧩 퀴즈 2: 무엇이 출력될까? (클릭해서 정답 확인)
> ```java
> Object o = 42;
> if (o instanceof Integer i && i > 40 || o instanceof String) {
>     System.out.println("통과");
> }
> ```
> **정답**: `통과`
> **해설**: `&&`가 `||`보다 먼저 묶여서 `(o instanceof Integer i && i > 40) || (o instanceof String)`이에요. `i`는 괄호 안 `&&` 오른쪽에서만 쓰니 문제없고, `42 > 40`이라 참이에요. 단, `if` 블록 안에서는 `i`를 쓸 수 **없어요**. `||` 때문에 `String`이라서 들어왔을 수도 있으니까요.

> [!success] ➡️ 다음 노트
> [[05-06_switch_패턴_매칭|05-06 switch 패턴 매칭]] — `case Circle c ->`처럼 패턴을 `switch`에 넣고, `when` 가드, `case null`, 완전성 검사, "지배(dominance)" 규칙까지 정리해요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(옛 방식과 같은 바이트코드, 흐름 범위를 정하는 명세의 규칙, `instanceof`의 실제 비용) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/05-05/` (`Patterns.java`, `Negation.java`, `rules/`)

> [!todo] 🛠️ 실습 1 — 패턴의 여러 모양
> ```bash
> cd _examples/05-05
> java Patterns.java
> java Negation.java
> ```
> ```text
> ① 5 5 -1
> ② false true false
> ③ HEY! / 문자열 아님
> ④ true false
> ⑤ 패턴 변수 → 인자 / 필드 → 필드
> ⑥ 4 -1
> null instanceof String s → false
> ⑦ 재대입 가능: abcdef
> ```

> [!todo] 🛠️ 실습 2 — 옛 방식과 바이트코드 비교
> ```bash
> javac -d out Patterns.java && javap -c -p -cp out Patterns | sed -n '/lengthOld/,/isLongString/p'
> ```
> `lengthOld`와 `lengthNew`가 한 글자도 다르지 않아요.

> [!todo] 🛠️ 실습 3 — 범위 규칙 위반 모음
> ```bash
> cd rules && for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
> javac --release 20 -d /tmp/x R7.java     # 항상 참인 패턴: 20에서는 오류
> ```

### 🔬 내부 동작

#### 바이트코드는 옛날 그대로

```text
static int lengthNew(java.lang.Object);
   1: instanceof    java/lang/String
   4: ifeq          17
   8: checkcast     java/lang/String     ← 컴파일러가 대신 써 준 캐스트
  11: astore_1                           ← 패턴 변수 s = 지역 변수 슬롯 1
```

패턴 매칭은 **순수한 컴파일러 기능**이에요. 새 바이트코드 명령도, JVM 변경도 없어요. `checkcast`가 중복처럼 보이지만, JIT은 바로 앞의 `instanceof` 결과를 알기 때문에 실제 기계어에서는 타입 검사를 한 번만 해요 → [[15-05_바이트코드로_보는_자바_문법|15-05 바이트코드로 보는 자바 문법]]

#### 흐름 범위는 "참일 때 도입 / 거짓일 때 도입"의 계산이에요

JLS §6.3.1은 식마다 "**참일 때** 도입되는 패턴 변수"와 "**거짓일 때** 도입되는 패턴 변수"를 정해요.

| 식 | 참일 때 도입 | 거짓일 때 도입 |
|---|---|---|
| `x instanceof T v` | `v` | 없음 |
| `!a` | `a`의 거짓일 때 | `a`의 참일 때 |
| `a && b` | `a`·`b`의 참일 때 모두 | 없음 |
| `a \|\| b` | 없음 | `a`·`b`의 거짓일 때 모두 |

그리고 문장 규칙(§6.3.2)이 이걸 이어 붙여요. `if (e) S`에서 `S`가 **정상적으로 끝날 수 없으면**(`return`·`throw`·`break`…), `e`의 거짓일 때 변수가 `if` 다음 문장들로 넘어가요. 3절 ③과 퀴즈 1의 `while`이 이 규칙이에요. 표로 보면 ④ `!(o instanceof String s) || s.isBlank()`도 계산할 수 있어요. `||`의 오른쪽은 왼쪽의 거짓일 때 변수(`!`을 뒤집은 `s`)를 받고, 전체가 거짓일 때 `s`가 도입되니 `if (…) return;` 뒤로 넘어가요.

#### `instanceof`의 실제 비용

`instanceof`와 `checkcast`는 대부분 아주 싸요. 검사 대상이 **클래스**면 객체의 클래스가 가진 "조상 목록"의 정해진 칸 하나만 비교하고, **인터페이스**면 보조 목록을 찾아요(04-11). JDK 22까지는 이 보조 목록에 "최근 찾은 것 하나" 캐시를 두었는데, 여러 스레드가 서로 다른 인터페이스로 같은 클래스를 번갈아 검사하면 이 캐시를 계속 덮어써서 심한 성능 저하가 생겼어요(04-11의 Netflix 사례, JDK-8180450). JDK 23에서 해시 기반 구조로 바뀌었고 21.0.8에도 반영됐어요. 평소에는 신경 쓸 필요가 없지만, "인터페이스로 `instanceof`를 아주 많이 하는 핫 루프"가 이상하게 느리면 떠올릴 만한 지점이에요 → [[17-05_JIT_관찰하기|17-05 JIT 관찰하기]]

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 14 | `instanceof` 패턴 Preview | JEP 305 |
| 15 | 2차 Preview | JEP 375 |
| 16 | **정식**. 패턴 변수가 암묵적 `final`이 아니게 됨, 안전한 제네릭 `instanceof` 허용 | JEP 394 |
| 19~20 | 항상 참인 패턴 허용(Preview, 패턴 매칭 Preview들과 함께) | JEP 427·432 시기 |
| 21 | 레코드 패턴 `o instanceof Point(int x, int y)` 정식, 항상 참인 패턴도 정식으로 허용 | JEP 440·441 → [[05-07_레코드_패턴과_이름_없는_변수\|05-07 레코드 패턴과 이름 없는 변수 _]] |
| 23~27 | 기본형 패턴 `o instanceof int i` (Preview, 28에서 철회) | JEP 455 … 532 → [[05-08_기본형_패턴\|05-08 기본형 패턴]] |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "패턴 변수의 범위는 `if` 블록 안이다"
> **사실**: 범위는 블록이 아니라 **흐름**으로 정해져요. 부정 + 조기 반환이면 `if` 블록 **밖**에서 살고, `&&` 오른쪽처럼 식 안에서만 살기도 해요. 반대로 `if` 블록 안이어도 `||`로 들어왔다면 못 써요(퀴즈 2).

> [!bug] 🙅 흔한 오해: "패턴 매칭이 캐스트보다 느리다(또는 빠르다)"
> **사실**: 같은 바이트코드로 컴파일돼요(실습 2). 차이는 성능이 아니라 실수할 틈이에요.

### 🏭 20년차 실무 노트

- **"아니면 돌려보내기"를 메서드 앞에 둬요.** `if (!(event instanceof OrderPaid paid)) return;` 다음에 본문을 들여쓰기 없이 쓰면 읽기 쉬워요.
- **`equals`는 `instanceof` 패턴 한 줄이 표준이 됐어요.** 단, 상속 관계에서 대칭성이 깨지는 문제(04-17)는 패턴이 해결해 주지 않아요. 값 클래스는 `final`이나 `record`로.
- **사다리를 패턴으로 짧게 만들고 만족하지 마세요.** 짧아진 사다리는 오히려 더 오래 살아남아요. 계층이 우리 것이면 `sealed` + `switch`로, 아니면 다형성으로 옮겨요.

> [!danger] 🔥 실무 사고 — "새 이벤트 타입을 추가했더니 알림이 조용히 끊겼어요"
> **증상**: 주문 이벤트를 처리하는 알림 서비스가, 새 이벤트 `OrderPartiallyRefunded`를 도입한 뒤 그 이벤트에 대해 아무 알림도 보내지 않았어요. 오류 로그도 없었어요.
> **원인**: 처리기가 `if (e instanceof OrderPaid p) … else if (e instanceof OrderShipped s) … else if (e instanceof OrderRefunded r) …` 사다리였고, 마지막에 `else`가 아예 없었어요. 새 이벤트는 어느 가지에도 걸리지 않고 그냥 지나갔어요. 이벤트 인터페이스가 열려 있어서 컴파일러도 알려 주지 않았어요.
> **해결**: 이벤트 인터페이스를 `sealed`로 닫고, 처리기를 `default` 없는 `switch` 패턴 매칭으로 바꿨어요. 이후 이벤트를 추가할 때마다 처리하지 않은 서비스들이 컴파일 오류로 드러났어요.
> **교훈**: `instanceof` 사다리는 "모르는 타입"을 조용히 흘려보내요. 종류가 정해진 계층이면 컴파일러가 빠짐을 잡을 수 있는 구조(`sealed` + `switch`)로 바꾸세요.

### 🎤 면접 포인트

> [!question]- Q. `instanceof` 패턴 매칭의 패턴 변수는 어디서 사용할 수 있나요?
> **답변 뼈대**: 패턴 변수는 블록이 아니라 흐름 범위를 가집니다. 컴파일러가 검사가 참인 것이 확실한 위치에서만 사용을 허용합니다. 예를 들어 `&&`의 오른쪽, `if`의 참 쪽 블록, 그리고 `if (!(o instanceof T t)) return;`처럼 거짓인 경우 반드시 빠져나가는 문장 뒤에서 쓸 수 있습니다. 반대로 `||`의 오른쪽이나 `else` 블록에서는 쓸 수 없습니다. 바이트코드는 기존의 `instanceof`와 `checkcast`와 동일해 성능 차이는 없습니다.
> **꼬리 질문** → "`instanceof` 사다리는 어떻게 개선하나요?" → 열린 계층이면 분기 로직을 각 클래스의 메서드로 옮겨 다형성을 쓰고, 닫힌 계층이면 `sealed`로 선언한 뒤 `switch` 패턴 매칭을 써서 컴파일러의 완전성 검사를 받습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `Patterns.java`·`Negation.java` 출력, `javap -c`로 옛 방식과 패턴의 바이트코드 비교, `rules/R1~R7` 오류 메시지, `javac --release 20`(항상 참인 패턴 오류)·`--release 15`(`reifiable types in instanceof are not supported in -source 15`)
- JLS 25 §15.20.2 (The `instanceof` Operator), §14.30.1 (Kinds of Patterns), §6.3.1 (Scope for Pattern Variables in Expressions), §6.3.2 (Scope for Pattern Variables in Statements)
- JEP 305, JEP 375, JEP 394, JEP 440, JEP 455 · JDK-8180450 (보조 상위 타입 캐시 확장성)
