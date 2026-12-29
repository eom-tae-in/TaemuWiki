---
id: "04-07"
title: 패키지와 import
part: "[[04-00_객체지향_기본_지도]]"
level: 1
since: ""
checked_jdk: 25
status: review
prereq: ["[[04-02_클래스와_객체]]", "[[02-07_javac와_java]]"]
aliases: [패키지, package, import, FQCN, 정규화된 이름, fully qualified name, 와일드카드 import, static import, 정적 import, 모듈 import, import module, JEP 511, 기본 패키지, default package, package-info, 이름 충돌, reference is ambiguous]
tags: [java/oop, java/25, level/1]
---

# 04-07. 패키지와 import — 클래스의 주소, 그리고 이름 붙이기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 클래스를 만들고, 객체가 어떻게 태어나는지 끝까지 봤어요([[04-06_객체_초기화_순서|04-06]]).
> **이 노트**에서는 클래스가 수백, 수천 개가 될 때 **어떻게 묶고(패키지), 어떻게 이름으로 찾는지(import)** 를 봐요. 같은 이름의 클래스가 부딪힐 때의 규칙, `static import`, 그리고 JDK 25에서 정식이 된 **모듈 import 선언**까지 다뤄요.
> **다음**에는 패키지를 경계로 "누가 무엇을 볼 수 있는지" 정하는 접근 제어자와 캡슐화를 봐요: [[04-08_접근_제어자와_캡슐화|04-08 접근 제어자와 캡슐화]]
>
> **본편** 약 20분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌱 Lv1 · 🆕 JDK 25

## 1. 한 문장으로, 그리고 비유

> **패키지는 클래스의 주소(이름 공간)이고, 클래스의 진짜 이름은 `패키지.클래스`(FQCN)예요. `import`는 "이 파일에서 `Order`라고 쓰면 `com.example.shop.order.Order`를 말하는 거야"라고 컴파일러에게 알려 주는 이름표일 뿐, 아무것도 불러오지 않아요.**

> [!tip] 🏭 자바 공장 비유 — 공장 단지의 동·호수
> 거대한 공장 단지에 "김 반장"이 여러 명 있어요. 그래서 공식 이름은 **"3동 2층 조립실 김 반장"**(FQCN)이에요. 3동 2층(패키지) 안에서는 그냥 "김 반장"이라 불러도 되고요.
> 다른 동에서 자주 부르는 사람은 **연락처에 등록**(import)해 두면 "김 반장"이라고만 해도 연결돼요. 등록은 이름과 주소를 이어 줄 뿐, 그 사람을 내 사무실로 **데려오지는 않아요.**
> 연락처에 "김 반장"을 두 명 등록하면? 누구인지 모르니 거부당해요(이름 충돌). 그땐 한 명은 공식 이름으로 불러야 해요.
>
> **비유가 깨지는 지점**: 동과 호수는 위아래 관계지만, 자바 패키지는 **계층이 아니에요.** `com.example`과 `com.example.shop`은 이름만 비슷한 **완전히 다른 두 동**이에요(🔎 더 깊이).

## 2. 왜 필요할까 — `Date`가 두 개

JDK 안에만 `Date`라는 클래스가 둘 있어요. `java.util.Date`와 `java.sql.Date`예요. `List`도 `java.util.List`(목록)와 `java.awt.List`(화면의 목록 상자)가 있어요. 수많은 라이브러리를 함께 쓰는 실무 프로젝트에서 클래스 이름이 겹치는 건 당연한 일이에요.

패키지가 이 문제를 풀어요.
- **이름 충돌 방지**: 단순 이름(`Date`)이 같아도 전체 이름(`java.util.Date`)이 달라요.
- **정리**: 관련 클래스를 한 폴더(패키지)에 묶어요(`order`, `payment`, `user`).
- **접근 경계**: 같은 패키지끼리만 볼 수 있는 멤버를 만들 수 있어요 → [[04-08_접근_제어자와_캡슐화|04-08 접근 제어자와 캡슐화]]

## 3. 패키지 선언과 폴더 구조

실습 `_examples/04-07/src`의 구조예요.

```text
src/com/example/shop/Main.java              ← package com.example.shop;
src/com/example/shop/order/Order.java       ← package com.example.shop.order;
src/com/example/shop/util/Money.java        ← package com.example.shop.util;
```

```java
package com.example.shop.order;                 // 파일의 첫 문장(주석 제외)

import java.util.ArrayList;
import java.util.List;
import static com.example.shop.util.Money.won;

public class Order { … }
```

- `package` 선언은 파일 맨 위(주석 다음)에 **한 번** 써요. 없으면 **이름 없는 기본 패키지**에 속해요(작은 실습에서만 쓰고, 실무에서는 금지예요).
- 패키지 이름의 점(`.`)은 **폴더 구분**이 돼요. `com.example.shop.order.Order`의 클래스 파일은 `com/example/shop/order/Order.class`에 있어야 JVM이 찾아요.
- 이름은 회사 도메인을 뒤집어 시작해요(`example.com` → `com.example`). 전 세계에서 겹치지 않게 하려는 관례예요. 모두 **소문자**로 써요.
- `java.`로 시작하는 패키지는 JDK 전용이에요. 직접 만들면 실행할 때 `SecurityException: Prohibited package name: java.foo`가 나요.

컴파일과 실행은 이렇게 해요([[02-07_javac와_java|02-07]]).

```bash
javac -d out $(find src -name '*.java')      # out/ 아래에 패키지 폴더 구조로 .class 생성
java -cp out com.example.shop.Main           # 실행할 땐 FQCN으로!
```

```text
[키보드, 마우스] 합계 124,000원
java.util.Date / java.sql.Date
```

> [!warning] ⚠️ 함정: 실행할 땐 클래스의 "전체 이름"
> ```text
> $ java -cp out Main
> Error: Could not find or load main class Main
> Caused by: java.lang.ClassNotFoundException: Main
>
> $ cd out/com/example/shop && java -cp . Main
> Caused by: java.lang.NoClassDefFoundError: Main (wrong name: com/example/shop/Main)
> ```
> 클래스의 이름은 `Main`이 아니라 `com.example.shop.Main`이에요. 그리고 클래스패스(`-cp`)는 **패키지 폴더가 시작되는 곳**(`out`)을 가리켜야 해요. 두 번째 오류는 "파일은 찾았는데 안에 적힌 이름이 다르다"는 뜻이에요.

## 4. import의 종류와 규칙

| 형태 | 예 | 의미 |
|---|---|---|
| 단일 타입 import | `import java.util.List;` | `List` = `java.util.List` |
| 와일드카드 import | `import java.util.*;` | `java.util`의 타입 중 **필요한 것**을 이름으로 찾음 |
| 자동 import | (안 써도 됨) | `java.lang`의 모든 타입(`String`, `Math`, `System`…)과 **같은 패키지**의 타입 |
| 전체 이름 직접 사용 | `new java.sql.Date(0)` | import 없이 그 자리에서만 |
| `static import` | `import static java.lang.Math.max;` | 클래스 이름 없이 `max(…)` (5절) |
| 모듈 import (25) | `import module java.base;` | 그 모듈이 내보내는 **모든 패키지** (6절) |

### 이름이 부딪히면

```java
import java.util.Date;
import java.sql.Date;
// error: a type with the same simple name is already defined by the single-type-import of Date
```

```java
import java.util.*;
import java.awt.*;
class A2 { List xs; }
// error: reference to List is ambiguous
```

첫 번째는 같은 이름을 **두 번 등록**해서, 두 번째는 와일드카드 두 개가 **같은 이름을 들고 와서** 오류예요. 해결은 두 가지예요.
- 하나를 **단일 타입 import**로 콕 집어요. 단일 import가 와일드카드보다 **우선**이라 `import java.util.List;`를 추가하면 `List`는 `java.util.List`가 돼요(`imports/A3.java`).
- 둘 다 써야 하면 하나는 **전체 이름**으로 써요(`Main.java`의 두 `Date`처럼).

> [!warning] ⚠️ 함정: 와일드카드는 하위 패키지를 안 데려와요
> `import java.util.*;`를 써도 `java.util.function.Function`은 안 보여요(`cannot find symbol`). `java.util`과 `java.util.function`은 **서로 다른 패키지**라서, `import java.util.function.*;`를 따로 써야 해요.

## 5. static import — 클래스 이름 생략하기

```java
import static com.example.shop.util.Money.won;   // 메서드 하나
import static java.lang.Math.*;                   // Math의 모든 static 멤버

String s = won(124_000);                           // Money.won(...) 대신
double d = sqrt(pow(3, 2) + pow(4, 2));            // Math.sqrt(Math.pow(...))
```

`static` 멤버(04-05)를 클래스 이름 없이 쓰게 해 줘요. 잘 쓰면 읽기 좋아지는 곳이 분명히 있어요.
- 테스트의 단언문: `assertEquals(5, result)`, `assertThat(x).isEqualTo(5)`
- 자주 쓰는 상수·팩터리: `TimeUnit.SECONDS` → `SECONDS`, `Collectors.toList()` → `toList()`

하지만 남용하면 `max(...)`가 **어느 클래스의 것인지** 코드만 보고 알 수 없어요. "이 이름만 봐도 출처가 뻔한가?"를 기준으로 써요.

## 6. 🆕 모듈 import 선언 (JDK 25)

JDK 9부터 JDK는 **모듈**로 나뉘어 있어요. 모듈은 패키지 여러 개를 묶은 더 큰 단위예요(`java.base` 모듈에 `java.lang`, `java.util`, `java.io`, `java.time`, `java.nio.file` 등). JDK 25(JEP 511)부터 **모듈 단위로 import**할 수 있어요.

```java
import module java.base;        // java.base가 내보내는 모든 패키지

List<String> xs = List.of("b", "a");                  // java.util
Map<String, Integer> m = new HashMap<>();              // java.util
Path p = Path.of("x.txt");                             // java.nio.file
LocalDate.of(2025, 9, 16);                             // java.time
```

```text
[a, b] {} x.txt 2025-09-16
```

JDK 21로 컴파일하면 `error: '.' expected`예요. 25부터의 문법이에요.

모듈 import는 와일드카드 import 수십 개를 한 줄로 쓰는 셈이라 **이름 충돌이 더 잘 나요.**

```java
import module java.base;
import module java.desktop;     // java.awt.List도 들어옴
class M2 { List<String> xs; }   // error: reference to List is ambiguous
```

우선순위는 **단일 타입 import > 와일드카드 import > 모듈 import**예요. 그래서 `import java.util.List;`나 `import java.util.*;`를 하나 더 쓰면 모호함이 풀려요(`imports/M3.java`, `M4.java`).

### 간결한 소스 파일은 java.base를 자동으로

JDK 25의 **간결한 소스 파일**(클래스 선언 없이 `void main()`만 쓴 파일, [[02-06_Hello_World_해부|02-06]])은 `import module java.base;`가 **자동으로** 들어간 것처럼 동작해요(JEP 512). 그래서 import 한 줄 없이 이렇게 쓸 수 있어요(`Compact.java`).

```java
void main() {
    List<String> xs = List.of("자바", "25");     // import 없이 List
    IO.println(xs + " " + LocalDate.of(2025, 9, 16).getDayOfWeek());
}
// [자바, 25] TUESDAY
```

`IO`는 JDK 25에 `java.lang`으로 들어온 간단한 콘솔 입출력 클래스예요([[03-18_표준_입출력|03-18]]). 초보자가 처음부터 `import`와 `System.out`을 몰라도 시작할 수 있게 한 변화예요. 실무 코드(이름 있는 클래스)에는 자동 import가 없어요.

> [!example]- 🔮 예측해 보기: 같은 패키지에 `String`이라는 클래스를 만들면? (클릭해서 정답 확인)
> ```java
> // shop/String.java
> package shop;
> class String { }
>
> // shop/Main.java
> package shop;
> public class Main {
>     public static void main(String[] args) {
>         System.out.println("영업 시작");
>     }
> }
> ```
> **정답**: 컴파일은 되지만, 실행하면 `Error: Main method not found in class shop.Main`이 나와요.
> **해설**: `Main` 안의 단순 이름 `String`은 이제 **`shop.String`** 이에요. **같은 패키지의 타입**이 자동 `import`(`java.lang.*`)나 와일드카드 `import`보다 우선이거든요. 그래서 이 메서드는 `main(shop.String[])`이고, JVM이 찾는 `main(java.lang.String[])`이 아니에요. 문법에는 문제가 없으니 컴파일러는 아무 말도 안 해요.
> **흔한 오해**: "`import`를 하나도 안 썼으니 `String`은 당연히 자바의 `String`이다." 자동 `import`는 우선순위가 가장 낮은 편이에요.
> **더 생각해 보기**: `main(java.lang.String[] args)`로 고치면 실행돼요. 더 좋은 해결은 `String`·`Object`·`List`처럼 널리 쓰는 이름을 내 클래스에 붙이지 않는 거예요.

**핵심 정리** — `import`는 단순 이름 → 전체 이름 대응표. 단일 > 와일드카드 > 모듈 순으로 이기고, `java.lang`과 같은 패키지는 자동이에요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 패키지 = 클래스의 주소. 진짜 이름 = **FQCN**(`com.example.shop.Main`). 실행도 FQCN으로
> 2. `package` 선언은 파일 첫 문장, 점 = 폴더. 이름은 역도메인 + 소문자, `java.*`는 금지
> 3. 자동으로 보이는 것: `java.lang`, **같은 패키지**
> 4. 단일 import > 와일드카드 > 모듈 import. 같은 이름 둘 → 단일 import로 하나 고르거나 FQCN
> 5. `import a.b.*`는 하위 패키지(`a.b.c`)를 **안** 데려옴
> 6. `static import`로 `static` 멤버를 클래스 이름 없이. 출처가 뻔할 때만
> 7. JDK 25 `import module java.base;` = 모듈의 모든 패키지. 간결한 소스 파일은 자동
> 8. import는 **컴파일 때만** 쓰이는 이름표. 클래스를 불러오지도, 성능에 영향을 주지도 않음

## 8. ✅ 스스로 설명해 보기

- [ ] FQCN이 무엇이고, 실행할 때 왜 FQCN을 써야 하는지 말할 수 있다
- [ ] `reference to List is ambiguous`를 두 가지 방법으로 해결할 수 있다
- [ ] 와일드카드 import가 하위 패키지를 포함하지 않는다는 걸 예로 설명할 수 있다
- [ ] 모듈 import와 와일드카드 import의 차이와 우선순위를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 아래 파일은 컴파일될까요? (클릭해서 정답 확인)
> ```java
> package com.example.app;
>
> import java.util.*;
> import java.util.function.*;
>
> public class App {
>     Function<String, Integer> len = String::length;
>     List<Date> dates = new ArrayList<>();
>     java.sql.Date sqlDate;
> }
> ```
> **정답**: 컴파일돼요.
> **해설**: `Function`은 `java.util.function.*`, `List`·`ArrayList`·`Date`는 `java.util.*`에서 와요. `Date`는 와일드카드로 `java.util.Date` 하나만 보이니 모호하지 않고, `java.sql.Date`는 **전체 이름**으로 썼으니 import와 부딪히지 않아요. `String`은 `java.lang`이라 자동이에요.

> [!example]- 🧩 퀴즈 2: `import java.util.*;`를 `import java.util.List; import java.util.ArrayList;`로 바꾸면 프로그램이 빨라질까요? (클릭해서 정답 확인)
> **정답**: 아니요, 실행 속도는 **똑같아요.**
> **해설**: import는 컴파일러가 이름을 찾을 때만 쓰고, 클래스 파일에는 import가 **남지 않아요.** 바이트코드에는 항상 `java/util/ArrayList` 같은 전체 이름이 들어가요(🔎 더 깊이). 실무에서 와일드카드를 피하는 이유는 성능이 아니라 **가독성과 충돌 방지**예요.

> [!success] ➡️ 다음 노트
> [[04-08_접근_제어자와_캡슐화|04-08 접근 제어자와 캡슐화]] — `public`, `protected`, (아무것도 안 씀), `private`로 누가 무엇을 볼지 정하고, "getter/setter만 만들면 캡슐화일까?"를 따져 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(클래스 파일 속 이름, 패키지는 계층이 아니다, package-info) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/04-07/` (`src/…`, `ModuleImport.java`, `Compact.java`, `imports/`, `subpackage/`)

> [!todo] 🛠️ 실습 1 — 패키지 컴파일·실행과 오류 두 가지
> ```bash
> cd _examples/04-07
> javac -d out $(find src -name '*.java')
> java -cp out com.example.shop.Main
> java -cp out Main                                  # ClassNotFoundException
> (cd out/com/example/shop && java -cp . Main)       # wrong name
> ```

> [!todo] 🛠️ 실습 2 — import 충돌과 모듈 import (JDK 25)
> ```bash
> java ModuleImport.java
> java Compact.java
> for f in imports/*.java; do echo "== $f"; javac -d /tmp/x "$f"; done   # README.txt에 예상 결과
> ```

> [!todo] 🛠️ 실습 3 — import는 클래스 파일에 남지 않는다
> ```bash
> javap -v -cp out com.example.shop.order.Order | grep "= Class"
> # #7 = Class  // java/util/ArrayList
> # #17 = Class // java/util/List
> # #33 = Class // com/example/shop/util/Money       ← static import한 won()의 주인
> ```

### 🔬 내부 동작

#### 클래스 파일에는 import가 없어요

컴파일러는 import를 보고 단순 이름을 **전체 이름으로 바꿔서** 클래스 파일에 적어요. 상수 풀(15-03)에는 `java/util/ArrayList`, `com/example/shop/util/Money`처럼 슬래시로 쓴 **내부 이름**만 있어요. `static import`한 `won(...)`도 `Money.won` 호출(`invokestatic`)로 바뀌어 있어요. 그래서
- import를 몇 개 쓰든 실행 성능과 무관하고,
- import한 클래스가 **실행 중에 로딩되는 시점**은 그 클래스를 실제로 쓸 때예요(04-05). import만 하고 안 쓰면 로딩조차 안 돼요.

#### 클래스 로더는 FQCN을 경로로 바꿔 찾아요

`com.example.shop.Main`을 찾으라고 하면, 애플리케이션 클래스 로더는 클래스패스의 각 항목(폴더 또는 JAR)에서 `com/example/shop/Main.class`를 찾아요. 그래서 폴더 구조가 패키지와 맞아야 해요. 엄밀히 말해 **`javac`는 소스 파일의 폴더 위치를 강제하지 않지만**(어디 있든 `-d out`이 올바른 폴더에 출력), IDE·Maven·Gradle은 `src/main/java/com/example/…`처럼 맞춰 두는 것을 전제로 동작해요 → [[20-02_클래스패스와_의존성_지옥|20-02 클래스패스와 의존성 지옥]]

#### 패키지는 계층이 아니에요

`com.example`과 `com.example.shop`은 이름이 포함 관계처럼 보일 뿐, 언어 입장에서는 **아무 관계 없는 두 패키지**예요. 그래서
- `import com.example.*;`는 `com.example.shop`의 클래스를 데려오지 않고,
- `com.example`의 **패키지 전용**(접근 제어자를 안 쓴) 멤버를 `com.example.shop`에서 쓸 수 없어요.

```text
subpackage/com/example/shop/Use.java:3: error: secret is not public in Base; cannot be accessed from outside package
```

"하위 패키지에서는 상위 패키지 것을 볼 수 있겠지"라는 기대는 틀려요. 모듈 시스템(JPMS)에서도 `exports com.example`은 `com.example.shop`을 내보내지 않아요 → [[20-03_모듈_시스템_JPMS|20-03 모듈 시스템 JPMS]]

#### 기본 패키지의 클래스는 import할 수 없어요

`package` 선언이 없는 클래스(기본 패키지)는 이름 있는 패키지에서 **import할 방법이 없어요**(JDK 1.4부터 막힘). 실습용 한 파일 프로그램에서만 쓰고, 코드가 두 파일을 넘어가면 바로 패키지를 만들어요.

#### `package-info.java`

패키지 폴더에 `package-info.java`를 두면 **패키지 자체에** Javadoc과 어노테이션을 붙일 수 있어요. 예를 들어 "이 패키지의 모든 타입은 기본적으로 `null`이 아님"을 선언하는 JSpecify의 `@NullMarked`를 여기 붙여요([[06-10_NullPointerException_정복|06-10]]).

```java
/** 주문 도메인: 주문 생성, 취소, 합계 계산. */
@NullMarked
package com.example.shop.order;

import org.jspecify.annotations.NullMarked;
```

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.0 | 패키지, `import`, `java.lang` 자동 import | JLS 1판 |
| 1.4 | 기본 패키지의 타입을 이름 있는 패키지에서 import 불가로 정리 | JLS 2판 |
| 5 | `static import` | JSR 201 |
| 9 | 모듈 시스템: JDK가 `java.base` 등 모듈로 나뉨, `exports`로 공개 패키지 지정 | JEP 261 |
| 23 | 모듈 import 선언 Preview | JEP 476 |
| 24 | 2차 Preview: 와일드카드 import가 모듈 import를 가리게 됨 | JEP 494 |
| 25 | 모듈 import **정식**. 간결한 소스 파일은 `java.base` 자동 import, `java.lang.IO` | JEP 511, JEP 512 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "import는 C의 \#include처럼 코드를 가져온다"
> **사실**: `#include`는 파일 내용을 그 자리에 붙여 넣지만, 자바의 `import`는 **이름만** 연결해요. 클래스 파일에 아무 흔적도 남지 않아요. 그래서 import를 지워도 전체 이름으로 쓰면 결과는 바이트 단위까지 같아요.

> [!bug] 🙅 흔한 오해: "와일드카드 import는 느리고 메모리를 더 쓴다"
> **사실**: 실행에는 아무 영향이 없고, 컴파일 속도 차이도 의미 없는 수준이에요. 실무에서 와일드카드를 피하는 진짜 이유는 ① 어떤 클래스를 쓰는지 import만 보고 알 수 없고 ② 라이브러리가 업데이트되며 같은 이름의 클래스가 추가되면 **멀쩡하던 코드가 `ambiguous` 오류로 깨질 수 있어서**예요.

### 🏭 20년차 실무 노트

- **import는 IDE에게 맡기되, 고르는 순간은 사람이 봐요.** 자동 import가 이름만 같은 엉뚱한 클래스를 고르는 사고가 흔해요(아래). 팀 스타일은 보통 "와일드카드 금지, 사용하지 않는 import 금지"이고, 포매터·린터가 강제해요(Google Java Style도 와일드카드 import를 금지해요).
- **패키지는 기능별로.** `controller`/`service`/`repository`처럼 계층별로 나누면 기능 하나를 고칠 때 패키지 세 개를 오가야 하고, 모든 클래스가 `public`이 돼요. `order`/`payment`/`member`처럼 **기능별**로 나누고 그 안에서 패키지 전용 접근을 활용하면 캡슐화가 쉬워요 → [[25-09_계층과_도메인_모델링|25-09 계층과 도메인 모델링]]

> [!danger] 🔥 실무 사고 — "테스트가 전부 통과했는데, 사실 한 개도 안 돌았어요"
> **증상**: 결제 모듈에 버그가 배포됐는데, 그 부분의 테스트는 CI에서 매번 "성공"이었어요. 확인해 보니 그 테스트 클래스의 테스트는 **실행된 적이 없었어요.**
> **원인**: 프로젝트는 JUnit 5(`org.junit.jupiter.api.Test`)를 쓰는데, 새로 만든 테스트 파일에서 IDE 자동 import가 클래스패스에 남아 있던 JUnit 4의 `org.junit.Test`를 골랐어요. JUnit 5 실행기(Jupiter 엔진)는 JUnit 4의 `@Test`를 **모르기 때문에** 그 메서드들을 테스트로 인식하지 않았고, "실패 0건"이니 빌드는 초록색이었어요(JUnit 4를 함께 돌려 주는 vintage 엔진이 없는 설정).
> **해결**: 의존성에서 JUnit 4를 완전히 제거해 잘못된 import가 **컴파일 오류**가 되게 했어요. CI에서 "실행된 테스트 수"가 갑자기 줄면 경고하게 했어요.
> **교훈**: `@Test`, `List`, `Date`, `StringUtils`, `Transactional`처럼 **흔한 이름은 여러 패키지에 있어요.** import 줄은 "아무 의미 없는 상용구"가 아니라 **어느 것을 쓰는지 결정하는 코드**예요. 리뷰에서 import 변경도 읽으세요.

### 🎤 면접 포인트

> [!question]- Q. 패키지와 import의 역할은 무엇이고, import가 실행 성능에 영향을 주나요?
> **답변 뼈대**: 패키지는 클래스의 이름 공간으로 이름 충돌을 막고, 관련 클래스를 묶고, 패키지 전용 접근 제어의 경계가 됩니다. 클래스의 실제 이름은 패키지를 포함한 FQCN입니다. import는 소스 코드에서 단순 이름을 FQCN에 대응시키는 컴파일 시점의 선언이라, 클래스 파일에는 남지 않고 바이트코드에는 항상 전체 이름이 기록됩니다. 따라서 와일드카드든 단일 import든 실행 성능에는 영향이 없고, 클래스 로딩은 실제로 사용하는 시점에 일어납니다.
> **꼬리 질문** → "`import java.util.*`와 `import java.awt.*`를 함께 쓰고 `List`를 쓰면?" → 모호하다는 컴파일 오류가 나며, `import java.util.List;`처럼 단일 타입 import를 추가하면 단일 import가 우선해 해결됩니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, JDK 21): `src/` 컴파일·실행 결과, `java -cp out Main`의 `ClassNotFoundException`, 패키지 폴더 안 실행의 `wrong name: com/example/shop/Main`, `imports/` 오류 메시지 3종(`a type with the same simple name …`, `reference to List is ambiguous`×2)과 A3·M3·M4 성공, `ModuleImport.java` 출력과 JDK 21의 `'.' expected`, `Compact.java` 출력, `java.util.*`로 `Function` 못 찾음(`cannot find symbol`), `Prohibited package name: java.foo`, 하위 패키지에서 패키지 전용 접근 오류, `javap -v` 상수 풀의 `Class` 항목
- JLS 25 §6.4.1 (Shadowing), §7.4 (Package Declarations), §7.4.2 (Unnamed Packages), §7.5 (Import Declarations: §7.5.1 단일, §7.5.2 on-demand, §7.5.3·§7.5.4 static, §7.5.5 모듈 import), §7.3 (Compilation Units, 자동 import), §7.1 (Package Members)
- JEP 261 (Module System), JEP 476·494·511 (Module Import Declarations), JEP 512 (Compact Source Files and Instance Main Methods), JSR 201
