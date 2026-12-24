---
id: "03-09"
title: switch 표현식과 화살표 문법
part: "[[03-00_기본_문법_지도]]"
level: 2
since: "14"
checked_jdk: 25
status: review
prereq: ["[[03-08_조건문]]"]
aliases: [switch 표현식, switch expression, 화살표 문법, case ->, arrow case, yield, 완전성 검사, exhaustiveness, does not cover all possible input values, MatchException, 여러 case 라벨, switch 규칙]
tags: [java/basics, level/2]
---

# 03-09. switch 표현식과 화살표 문법 — `break` 없이, 값을 돌려주고, 빠짐없이

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 전통적인 `switch` 문과 fall-through의 함정을 봤어요([[03-08_조건문|03-08]]).
> **이 노트**에서는 자바 14에 정식으로 들어온 **새 `switch`** 를 정리해요. `case X ->` 화살표 문법(fall-through 없음), 결과 값을 바로 돌려주는 **`switch` 표현식**, 여러 줄일 때 값을 내는 **`yield`**, 그리고 빠진 경우를 컴파일러가 잡아 주는 **완전성 검사**까지요. 실무에서 새로 쓰는 `switch`는 거의 이 형태예요.
> **다음**에는 같은 일을 반복하는 반복문을 봐요: [[03-10_반복문|03-10 반복문]]
>
> **본편** 약 15분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2

## 1. 한 문장으로, 그리고 비유

> **`case X ->`는 그 갈래만 실행하고 끝나는 화살표 문법이고(fall-through 없음), `switch`를 식으로 쓰면 고른 갈래의 값이 결과가 돼요. 식으로 쓴 `switch`는 모든 경우를 빠짐없이 다뤄야 컴파일돼요.**

> [!tip] 🏭 자바 공장 비유 — 엘리베이터에서 자판기로
> 전통적인 `switch`는 "내려"라고 하지 않으면 아래층까지 다 들르는 **엘리베이터**였어요(03-08).
> 새 `switch`는 **자판기**예요. 버튼(`case`)을 누르면 **그 칸의 물건 하나만** 나오고 끝나요. 그리고 자판기는 결과로 **물건(값)을 내줘요.** 게다가 공장 규칙상, 자판기를 설치할 땐 **모든 버튼에 물건이 있는지** 검사를 통과해야 해요. 빈 버튼이 있으면 설치(컴파일)가 안 돼요.
>
> **비유가 깨지는 지점**: 이 검사는 **설치할 때(컴파일)** 의 버튼 목록 기준이에요. 나중에 버튼(`enum` 값)이 늘었는데 자판기를 다시 설치(재컴파일)하지 않으면, 새 버튼을 누르는 순간 실행 중에 예외가 나요(🔎 더 깊이).

## 2. 왜 필요할까 — 값을 고르는 데 `break`와 변수가 필요했어요

전통적인 `switch`로 "요일에 따라 문자열 하나 고르기"를 하면 이래요.

```java
String kind;                         // ① 먼저 빈 변수를 만들고
switch (day) {
    case SAT:
    case SUN:
        kind = "주말";
        break;                       // ② break를 꼭 쓰고
    case MON: case TUE: case WED: case THU: case FRI:
        kind = "평일";
        break;
    default:
        throw new IllegalStateException();   // ③ 컴파일러를 만족시키려 default도
}
```

값 하나 고르는데 줄이 많고, `break` 하나만 빠져도 버그예요(03-08의 실무 사고). 새 `switch`로는 이렇게 끝나요.

```java
String kind = switch (day) {
    case SAT, SUN -> "주말";
    case MON, TUE, WED, THU, FRI -> "평일";
};
```

`break`도, 미리 만든 빈 변수도, 억지 `default`도 없어요. 그리고 `case`를 하나 빠뜨리면 **컴파일 오류**가 나요.

## 3. 화살표 문법 `case ->` — fall-through 없음

| | 콜론 `case X:` | 화살표 `case X ->` |
|---|---|---|
| 실행 범위 | 점프한 곳부터 `break`까지 아래로 | **그 갈래 하나만** |
| 오른쪽에 올 수 있는 것 | 문장 여러 개 | **식 하나**, **블록 `{ }`**, 또는 **`throw` 문** |
| 여러 값 | `case 1: case 2:` | `case 1, 2 ->` |
| 섞어 쓰기 | 한 `switch` 안에서 둘을 **섞을 수 없어요** | |

화살표는 `switch` **문**에도 써요. 값을 돌려줄 필요가 없을 때도 fall-through 걱정을 없애 주니까요.

```java
switch (level) {
    case 3 -> System.out.println("삭제 권한");     // 이것만 실행하고 끝
    case 2 -> System.out.println("수정 권한");
    default -> System.out.println("읽기 권한");
}
```

## 4. `switch` 표현식 — 값을 돌려주는 `switch`

`switch`를 **식이 올 자리**(대입의 오른쪽, `return` 뒤, 메서드 인자)에 쓰면 표현식이 돼요. 고른 갈래의 값이 `switch` 전체의 값이에요. 대입문으로 쓸 땐 끝에 **세미콜론**을 잊지 마세요(`};`).

```java
int hours = switch (day) {
    case SAT, SUN -> 0;
    case FRI -> {                    // 여러 줄이 필요하면 블록으로
        int base = 8;
        int earlyLeave = 2;
        yield base - earlyLeave;     // 블록의 결과 값은 yield로
    }
    default -> 8;
};
```

- **`yield`** 는 "이 `switch` 표현식의 값은 이것"이라는 뜻이에요. `return`은 메서드를 끝내는 말이라 `switch` 표현식 안에서는 못 써요(`attempt to return out of a switch expression`).
- 블록에서 `yield`를 빼먹으면 `switch rule completes without providing a value` 오류예요.
- 갈래에서 값을 낼 수 없는 경우는 **`throw`** 로 끝내도 돼요: `default -> throw new IllegalArgumentException("모르는 코드: " + code);`
- 콜론 문법으로도 표현식을 쓸 수 있어요. 이때는 각 `case`에서 `yield`로 값을 내요(`case 200: yield "OK";`). 하지만 fall-through가 다시 가능해지니, 표현식은 **화살표**로 쓰는 게 좋아요.

> [!example]- 🔮 예측해 보기: `Object o = switch (level) { case 1 -> 1; default -> 2.0; };`에서 `level`이 3이면 `o`는 무엇일까요? (생각한 뒤 펼치기)
> **`2.0` (`Double`)** 이에요. 그럼 `level`이 1이면 `1`(`Integer`)일까요? 아니에요, **`1.0` (`Double`)** 이에요. 갈래들의 타입이 숫자끼리 다르면 `switch` 표현식은 삼항 연산자처럼 **타입을 맞춰요**(03-04). `int`와 `double`이 섞였으니 결과 타입은 `double`이고, 그다음에 `Object`에 담느라 `Double`로 박싱돼요. 갈래마다 다른 타입을 내고 싶다면 대입할 타입을 처음부터 맞추는 게 안전해요.

## 5. 완전성 검사 — 빠진 경우를 컴파일러가 잡아요

`switch` **표현식**은 **모든 가능한 입력**에 대해 값이 있어야 해요(📜 JLS §15.28.1).

```java
String s = switch (day) {
    case SAT -> "주말";
};
// ❌ error: the switch expression does not cover all possible input values
```

- `int`·`String` 같은 타입은 가능한 값이 무한하니 **`default`가 필요**해요.
- **`enum`은 모든 상수를 다 쓰면 `default` 없이** 컴파일돼요. 이게 큰 장점이에요. 나중에 `enum`에 값을 추가하면, `default`를 안 쓴 `switch` 표현식들이 **전부 컴파일 오류**로 "여기도 처리하세요"라고 알려 줘요. `default`를 넣으면 이 알림이 사라지니, `enum` `switch`에는 일부러 `default`를 안 쓰는 게 좋아요.
- `switch` **문**(값을 안 돌려주는 쪽)은 화살표를 써도 완전성 검사를 하지 않아요(패턴 매칭 `switch`는 예외 → 05-06).

> [!warning] ⚠️ 함정: `null`은 여전히 NPE예요
> 새 `switch`도 선택 값이 `null`이면 `NullPointerException`이에요. `null`을 갈래로 다루고 싶으면 자바 21의 **`case null ->`** 을 써요(패턴 매칭 `switch`의 일부) → [[05-06_switch_패턴_매칭|05-06 switch 패턴 매칭]]

**핵심 정리** — 화살표 `case ->`는 fall-through가 없어요. `switch` 표현식은 값을 돌려주고(`yield`로 블록 값), **모든 경우를 다뤄야** 해요. `enum`은 `default` 없이 전부 나열하면 새 값이 추가될 때 컴파일러가 알려 줘요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. **`case X ->`**: 그 갈래만 실행(fall-through 없음). 오른쪽은 식 하나·블록·`throw`
> 2. 여러 값은 **`case A, B ->`**. 한 `switch` 안에서 `:`와 `->`는 섞을 수 없음
> 3. **`switch` 표현식**: 식 자리에 쓰면 고른 갈래의 값이 결과. 대입문 끝에 `;`
> 4. 블록 갈래의 값은 **`yield`**(`return` 불가). 빠뜨리면 컴파일 오류
> 5. **완전성 검사**: 표현식은 모든 입력을 다뤄야 함. `int`·`String`은 `default` 필수, **`enum`은 전부 나열하면 `default` 불필요**(새 상수 추가 시 컴파일 오류로 알려 줌)
> 6. 갈래 타입이 숫자끼리 다르면 맞춰짐(`1`과 `2.0` → `double`)
> 7. `null`은 NPE → 21+ `case null`
> 8. 새 코드의 `switch`는 **화살표 + (가능하면) 표현식**

## 7. ✅ 스스로 설명해 보기

- [ ] 전통적인 `switch`를 화살표 `switch` 표현식으로 바꿔 쓸 수 있다
- [ ] `yield`와 `return`의 차이를 말할 수 있다
- [ ] `enum`의 `switch` 표현식에 `default`를 일부러 쓰지 않는 이유를 설명할 수 있다
- [ ] `switch` 표현식에서 나는 컴파일 오류 세 가지(완전성, `yield` 누락, `return`)를 말할 수 있다

> [!example]- 🧩 퀴즈 1: HTTP 상태 코드로 메시지를 고르는 `switch` 표현식을 `int code`에 대해 썼는데 `case 200`, `case 404`만 있어요. 컴파일될까요? (클릭해서 정답 확인)
> **정답**: **안 돼요.** `the switch expression does not cover all possible input values`
> **해설**: `int`는 가능한 값이 약 43억 개라 두 개만 나열해서는 모든 경우를 다룰 수 없어요. `default -> "기타"`나 `default -> throw new IllegalArgumentException(…)`을 넣어야 해요. `enum`이라면 모든 상수를 나열해서 `default` 없이 끝낼 수 있어요. 그래서 상태 코드처럼 **정해진 값 몇 개**는 `int`보다 `enum`이 `switch`와 궁합이 좋아요.

> [!example]- 🧩 퀴즈 2: 아래 코드의 출력은? (클릭해서 정답 확인)
> ```java
> int level = 2;
> switch (level) {
>     case 1 -> System.out.print("A");
>     case 2 -> System.out.print("B");
>     case 3 -> System.out.print("C");
> }
> ```
> **정답**: `B`
> **해설**: 화살표 문법은 fall-through가 없어서 `case 2`의 문장 하나만 실행하고 끝나요. 같은 코드를 콜론과 `break` 없이 썼다면 `BC`가 찍혔을 거예요(03-08). 그리고 이건 `switch` **문**이라 `default`가 없어도 컴파일돼요(값을 돌려주지 않으니까요).

> [!success] ➡️ 다음 노트
> [[03-10_반복문|03-10 반복문]] — `for`, `while`, `do-while`, 향상된 `for`, 그리고 여러 겹의 반복을 한 번에 빠져나오는 레이블 `break`까지 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작 → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/03-09/` (`Day.java`, `SwitchExpr.java`)

> [!todo] 🛠️ 실습 1 — 표현식·yield·화살표 문
> ```bash
> cd _examples/03-09
> javac -d out Day.java SwitchExpr.java && java -cp out SwitchExpr
> ```
> ```text
> MON=평일/8h … FRI=평일/6h SAT=주말/0h SUN=주말/0h
> OK, Not Found, 기타 500
> 삭제 권한
> 결과 = 2.0 (Double)
> ```

> [!todo] 🛠️ 실습 2 — 재컴파일하지 않은 `switch`에 새 `enum` 값이 오면
> ```bash
> # Day.java에 HOLIDAY를 추가하고 Day.java만 다시 컴파일
> javac -d out Day.java
> # SwitchExpr.kind(Day.HOLIDAY)를 부르는 작은 프로그램을 만들어 실행해 보면
> → java.lang.MatchException
> ```
> `default`가 있는 `workHours(HOLIDAY)`는 예외 없이 `8`을 돌려줘요(이 노트를 쓰며 확인).

### 🔬 내부 동작

#### 컴파일러가 몰래 넣는 `default`

`enum`의 모든 상수를 나열해 `default` 없이 쓴 `switch` 표현식도, 바이트코드에는 **`default`가 있어요.** `javac`가 "컴파일할 때는 없던 값이 실행 중에 들어오면 예외를 던져라"라는 갈래를 넣어 두거든요. 위 실습 2처럼 `enum`만 다시 컴파일해서 새 상수가 생기면 그 갈래로 가요. 자바 21부터는 이때 **`MatchException`**, 그 전에는 `IncompatibleClassChangeError`를 던져요(📜 JLS §15.28.2). "컴파일할 때 완전했으니 실행 중에도 완전하다"는 보장이 **함께 컴파일된 코드끼리만** 성립한다는 뜻이에요. 라이브러리의 `enum`에 대해 `switch`할 땐 이 점을 기억해요.

#### `enum` `switch`와 `SwitchExpr$1.class`

실습을 컴파일하면 `SwitchExpr$1.class`라는 낯선 파일이 생겨요. `enum` 상수의 순번(`ordinal()`)은 `enum` 쪽 코드가 바뀌면 달라질 수 있어서, `javac`는 `switch`가 순번을 직접 쓰지 않고 **"이 `enum` 값 → 내 `case` 번호" 표**(`$SwitchMap$Day` 배열)를 담은 작은 클래스를 만들어요. 이 표는 실행 중에 `enum`의 실제 값들로 채워지기 때문에, `enum` 상수의 순서가 바뀌어도 `switch`가 틀리지 않아요. 새 상수가 추가되면 표에 그 값이 없으니 위의 `default` 갈래로 가는 거예요. 그 밖의 부분은 03-08의 `tableswitch`·`lookupswitch`와 같아요. 문법은 새것이지만 **바이트코드는 거의 그대로**예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 12 | `switch` 표현식·화살표 프리뷰(값은 `break 값;`으로) | JEP 325 |
| 13 | 프리뷰 2차: `break 값` → **`yield 값`** | JEP 354 |
| 14 | **정식**: 화살표 `case ->`, 여러 라벨, `switch` 표현식, `yield` | JEP 361 |
| 21 | 패턴 매칭 `switch`(정식), `case null`, 완전성 실패 시 `MatchException` | JEP 441 → [[05-06_switch_패턴_매칭\|05-06 switch 패턴 매칭]] |
| 23~27 | 기본형 패턴(`case int i when …`) 프리뷰, 28에서 철회 | JEP 532 → [[05-08_기본형_패턴\|05-08 기본형 패턴]] |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "화살표 `switch`는 무조건 `default`가 필요하다"
> **사실**: `default`가 필요한 건 **표현식**이면서 입력이 모두 나열되지 않을 때예요. `switch` **문**은 화살표라도 `default`가 없어도 되고, `enum` 표현식은 모든 상수를 나열하면 `default`가 필요 없어요.

> [!bug] 🙅 흔한 오해: "`yield`는 `return`과 같은 키워드다"
> **사실**: `yield`는 **`switch` 표현식의 값**을 내는 말이고, 메서드를 끝내지 않아요. 또 `yield`는 `var`처럼 문맥 키워드라서, 다른 곳에서는 변수 이름으로도 쓸 수 있어요(권하진 않아요) → [[03-20_키워드·식별자_총정리|03-20 키워드·식별자 총정리]]

### 🏭 20년차 실무 노트

- **`enum` + `switch` 표현식 + `default` 없음**은 실무의 강력한 안전장치예요. 상태·종류·등급처럼 나중에 값이 늘어나는 `enum`이라면, 새 값을 추가하는 순간 처리해야 할 모든 곳이 컴파일 오류로 드러나요. 코드 리뷰에서 "이 `default`, 정말 필요해요?"를 물어볼 가치가 있어요.
- **IDE의 변환 기능을 써요.** IntelliJ는 전통적인 `switch`에서 `Alt+Enter` → "Replace with enhanced 'switch' statement/expression"으로 바꿔 줘요. 옛 코드를 고칠 때 손으로 바꾸다 `break` 의미를 잘못 옮기는 실수를 줄여요.

> [!danger] 🔥 실무 사고 — "새 결제 수단을 추가했더니 일부 기능이 조용히 무시했어요"
> **증상**: 결제 수단 `enum`에 `KAKAO_PAY`를 추가해 배포했는데, 정산 리포트에서 카카오페이 거래만 **빠져** 있었어요. 오류 로그는 없었어요.
> **원인**: 리포트 코드의 전통적인 `switch` 문에 `default: break;`가 있었어요. 새 값은 아무 `case`에도 맞지 않아 `default`로 가서 **조용히 건너뛰었어요.** 컴파일러는 문제를 알릴 방법이 없었어요.
> **해결**: 결제 수단별 분기를 모두 `default` 없는 `switch` 표현식으로 바꿨어요. 그다음부터는 결제 수단을 추가하면 처리하지 않은 곳이 **컴파일 오류**로 드러났어요.
> **교훈**: "모르는 값이면 아무것도 안 한다"는 `default`는 새 값이 생길 때 **버그를 숨기는 자리**예요. 처리 누락은 컴파일러가 잡게 하고, 정말 무시해도 되는 값만 명시적으로 나열해요.

### 🎤 면접 포인트

> [!question]- Q. 자바 14의 `switch` 표현식은 기존 `switch` 문과 무엇이 다른가요?
> **답변 뼈대**: 세 가지가 다릅니다. 첫째, 화살표 `case ->` 라벨은 fall-through가 없어 `break`가 필요 없습니다. 둘째, `switch`를 식으로 써서 값을 돌려줄 수 있고, 블록에서는 `yield`로 값을 냅니다. 셋째, 표현식은 완전성 검사를 받아 모든 입력을 다루지 않으면 컴파일 오류가 납니다. 특히 `enum`은 모든 상수를 나열하면 `default`가 필요 없고, 새 상수를 추가하면 컴파일러가 처리 누락을 알려 줍니다. 단, 분리 컴파일로 새 상수가 들어오면 실행 중에 `MatchException`(21+)이 납니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `SwitchExpr.java` 출력, `SwitchExpr$1.class` 생성, `Day`만 재컴파일 후 `kind(HOLIDAY)` → `java.lang.MatchException`, `workHours(HOLIDAY)` → 8, 컴파일 오류 3종(`the switch expression does not cover all possible input values`, `switch rule completes without providing a value`, `attempt to return out of a switch expression`)
- JLS 25 §14.11 (The `switch` Statement), §15.28 (`switch` Expressions: 완전성, `yield`, 실행 중 일치 실패)
- JEP 325, JEP 354, JEP 361, JEP 441
