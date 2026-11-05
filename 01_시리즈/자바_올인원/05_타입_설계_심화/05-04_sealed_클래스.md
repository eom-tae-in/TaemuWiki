---
id: "05-04"
title: sealed 클래스
part: "[[05-00_타입_설계_심화_지도]]"
level: 2
since: "17"
checked_jdk: 25
status: review
prereq: ["[[04-12_추상_클래스]]", "[[04-13_인터페이스]]", "[[04-15_final_총정리]]", "[[05-03_record]]"]
aliases: [sealed, sealed class, sealed interface, 봉인 클래스, permits, non-sealed, 닫힌 계층, closed hierarchy, PermittedSubclasses, 완전성 검사, exhaustiveness, MatchException, JEP 409]
tags: [java/types, java/sealed, java/17, level/2]
---

# 05-04. sealed 클래스 — 상속할 수 있는 자식을 내가 정한다

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 상속은 `final`(아무도 못 함)이거나 열림(누구나 함) 둘 중 하나였어요([[04-15_final_총정리|04-15]]). `record`로 데이터를 담는 법도 배웠죠([[05-03_record|05-03]]).
> **이 노트**에서 그 사이의 선택지, **"이 자식들만 허락한다"** 는 `sealed`와 `permits`를 배워요. 자식이 지켜야 할 세 가지 수식어, 컴파일러가 닫힌 계층으로 해 주는 일(`default` 없는 `switch`, 불가능한 캐스트 발견), 그리고 JVM이 실행 중에도 이 규칙을 지킨다는 걸 실험으로 봐요.
> **다음**에는 `sealed` 계층을 다룰 때 매일 쓰는 도구, `instanceof` 패턴 매칭을 봐요: [[05-05_instanceof_패턴_매칭|05-05 instanceof 패턴 매칭]]
>
> **본편** 약 20분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2 · 🆕 JDK 17

## 1. 한 문장으로, 그리고 비유

> **`sealed` 클래스(또는 인터페이스)는 `permits`로 적은 타입만 자식이 될 수 있는 타입이에요. 그래서 "`Shape`는 `Circle`, `Square`, `Polygon` 중 하나"라는 사실을 컴파일러와 JVM이 알고, 지켜 줘요.**

> [!tip] 🏭 자바 공장 비유 — 출입 명단이 붙은 문
> 지금까지 공장 문은 두 종류였어요. **잠긴 문**(`final`, 아무도 못 들어옴)과 **열린 문**(누구나 들어옴). `sealed`는 **출입 명단이 붙은 문**이에요. 명단(`permits`)에 이름이 있는 협력업체만 들어올 수 있어요.
> 명단에 있는 업체도 자기 문을 정해야 해요. 문을 **잠그거나**(`final`), 자기 **명단을 다시 붙이거나**(`sealed`), 아예 **열어 두거나**(`non-sealed`). 경비(JVM)는 명단에 없는 업체가 몰래 들어오려 하면 실행 중에도 막아요.
>
> **비유가 깨지는 지점**: 명단은 **업체의 종류(타입)** 를 정할 뿐, 몇 명이 들어오는지(객체 수)는 정하지 않아요. `Circle` 객체는 몇 개든 만들 수 있어요. 객체 자체를 미리 정해 두는 건 `enum`이에요(5절).

## 2. 왜 필요할까 — "이 셋 말고는 없다"를 말할 방법이 없었어요

도형을 다루는 프로그램에서 도형은 원·정사각형·다각형뿐이라고 해 봐요. `sealed` 이전에는 이걸 코드로 말할 수 없었어요.

```java
interface Shape {}          // 누구나 구현 가능 → "셋뿐"이라는 사실을 컴파일러가 모름

static double area(Shape s) {
    if (s instanceof Circle c) return Math.PI * c.r() * c.r();
    if (s instanceof Square q) return q.side() * q.side();
    if (s instanceof Polygon p) return p.area();
    throw new IllegalStateException("모르는 도형: " + s);   // 언젠가 터질지도 모르는 마지막 줄
}
```

- 누군가 `Hexagon implements Shape`를 추가해도 컴파일은 조용히 통과하고, 실행 중에 마지막 줄이 터져요.
- 그렇다고 `final`로 막으면 원·정사각형조차 만들 수 없어요.
- 추상 클래스의 생성자를 `package-private`으로 두면 같은 패키지에서만 상속하게 만들 수 있었지만(04-08), 인터페이스에는 못 쓰고, 컴파일러는 여전히 "셋뿐"이라는 걸 몰라요.

`sealed`는 이 의도를 **선언**으로 만들어요.

```java
sealed interface Shape permits Circle, Square, Polygon {}
```

## 3. 문법 — `sealed`, `permits`, 그리고 자식의 세 가지 선택

실습 `Sealed.java`의 계층이에요.

```java
sealed interface Shape permits Circle, Square, Polygon {}

record Circle(double r) implements Shape {}            // record는 암묵적 final
record Square(double side) implements Shape {}
sealed abstract class Polygon implements Shape         // 다시 닫기
        permits Triangle, FreePolygon {}
final class Triangle extends Polygon {}                // 끝
non-sealed class FreePolygon extends Polygon {}        // 다시 열기
class Star extends FreePolygon {}                      // non-sealed 아래는 누구나 상속 가능
```

```mermaid
flowchart TB
    S["sealed Shape"] --> C["Circle<br>(record = final)"]
    S --> Q["Square<br>(record = final)"]
    S --> P["sealed Polygon"]
    P --> T["final Triangle"]
    P --> F["non-sealed FreePolygon"]
    F --> X["Star<br>(아무나)"]
    classDef closed fill:#FFF3BF,stroke:#F59F00,color:#1F2328
    classDef open fill:#EBFBEE,stroke:#2B8A3E,color:#1F2328
    class S,P closed
    class F,X open
```

| 허락된 자식의 수식어 | 뜻 | 언제 |
|---|---|---|
| `final` | 여기서 끝. 더 상속 불가 | 대부분의 말단 타입. `record`·`enum`은 이미 `final`이라 따로 안 씀 |
| `sealed` | 내 자식도 내가 정함 | 계층을 한 단계 더 나눌 때 |
| `non-sealed` | 여기서부터는 다시 열림 | 사용자가 확장할 "빈칸"을 일부러 남길 때 |

셋 중 하나를 **반드시** 골라야 해요. 빼먹으면 `sealed, non-sealed or final modifiers expected`.

리플렉션으로 확인하면:

```text
Shape        isSealed=true  permits=[Circle, Square, Polygon]
Polygon      isSealed=true  permits=[Triangle, FreePolygon]
FreePolygon  isSealed=false permits=null
Circle       isSealed=false permits=null
```

### 지켜야 할 규칙 (실습 `rules/`)

| 상황 | javac 메시지(JDK 25) |
|---|---|
| 명단에 없는 클래스가 구현 | `class is not allowed to extend sealed class: Vehicle (as it is not listed in its 'permits' clause)` |
| 명단에 적었는데 실제로는 상속 안 함 | `invalid permits clause (class Apple must extend sealed interface)` |
| 지역 클래스·익명 클래스 | `local classes must not extend sealed classes` / `anonymous classes must not extend sealed classes` |
| 람다로 구현 | `incompatible types: Task is not a functional interface` |
| 자식이 하나도 없음 | `sealed class must have subclasses` |
| 이름 없는 모듈에서 다른 패키지의 자식 | `… in unnamed module cannot extend a sealed class in a different package` |

- **`permits` 생략**: 부모와 자식이 **같은 파일**에 있으면 생략할 수 있어요. 컴파일러가 그 파일 안의 자식들로 명단을 채워요(`R6`).
- **위치 제한**: 허락된 자식은 부모와 **같은 모듈**에 있어야 하고, 모듈을 쓰지 않는(이름 없는 모듈) 프로젝트라면 **같은 패키지**에 있어야 해요 → [[20-03_모듈_시스템_JPMS|20-03 모듈 시스템 JPMS]]. "명단 관리는 한 팀이 한곳에서"라는 뜻이에요.

## 4. 닫힌 계층이 주는 힘

### ① `default` 없는 완전한 `switch`

```java
static double area(Shape s) {
    return switch (s) {
        case Circle c  -> Math.PI * c.r() * c.r();
        case Square q  -> q.side() * q.side();
        case Polygon p -> p.area();
    };   // default가 없어도 컴파일 OK — 세 경우가 전부라는 걸 컴파일러가 알아요
}
```

2절의 `throw` 줄이 사라졌어요. 그리고 나중에 `Shape`에 `Hexagon`을 추가하면, 이 `switch`가 **컴파일 오류**가 나요(`the switch expression does not cover all possible input values`). 오류 목록이 곧 "새 도형을 처리해야 할 곳"의 할 일 목록이 돼요. `when` 가드, `null`, 지배 관계까지 포함한 자세한 규칙은 [[05-06_switch_패턴_매칭|05-06 switch 패턴 매칭]]에서 봐요.

> [!example]- 🔮 예측해 보기: `Star`는 위 `switch`의 어느 줄로 갈까? (클릭해서 정답 확인)
> `Star`는 `non-sealed FreePolygon`의 자식이라 명단 밖에서 자유롭게 만들어진 타입이에요. 그래도 `switch`가 완전할까요?
>
> **정답**: `case Polygon p`로 가요. `Star`도 결국 `Polygon`이니까요. 열린 부분(`non-sealed`) 아래에 무엇이 생기든 **위쪽의 닫힌 타입**(`Polygon`)이 받아 주니 완전성은 깨지지 않아요. 대신 `Star`만 따로 처리하는 `case`를 컴파일러가 강제해 주지는 못해요.

### ② 컴파일러가 "불가능한 캐스트"를 찾아요

```java
interface Open {}
class Plain {}
sealed interface Closed permits Impl {}
final class Impl implements Closed {}

Plain a(Open o)   { return (Plain) o; }   // 컴파일 OK: Plain의 어떤 자식이 Open을 구현할 수도 있으니
Plain b(Closed c) { return (Plain) c; }   // 오류: Closed cannot be converted to Plain
```

열린 인터페이스는 "혹시 모르니" 캐스트를 허용하지만, `Closed`는 `Impl`뿐이고 `Impl`은 `Plain`이 아니니 컴파일러가 **절대 성공할 수 없는 캐스트**를 미리 잡아요(`R5`).

### ③ 실행 중에도 JVM이 지켜요

명단은 컴파일러만의 약속이 아니에요. 열린 `Shape`에 대고 컴파일한 `Evil.class`를 몰래 끼워 넣으면(실습 `runtime/run.sh`):

```text
java.lang.IncompatibleClassChangeError: Failed listed permitted subclass check: class Evil is not a permitted subclass of Shape
```

JVM이 `Evil`을 불러올 때 `Shape`의 클래스 파일에 적힌 명단을 확인하고 거부해요.

### ④ 설계 의도가 코드에 남아요

"이 계층은 우리가 관리한다, 바깥에서 구현하지 말라"를 주석이 아니라 타입으로 말해요. JDK 자신도 그렇게 써요.

| JDK 속 `sealed` | 명단 |
|---|---|
| `java.util.EnumSet` | `RegularEnumSet`, `JumboEnumSet` (05-02에서 본 두 구현) |
| `java.lang.reflect.Executable` | `Constructor`, `Method` |
| `java.nio.Buffer` | `ByteBuffer`, `CharBuffer`, `IntBuffer` … |
| `java.lang.constant.ConstantDesc` | 상수 풀 항목을 나타내는 타입들 |
| `java.lang.classfile` API(JDK 24 정식) | 거의 모든 인터페이스가 `sealed` |

**핵심 정리** — `sealed` + `permits` = 자식 명단. 자식은 `final`/`sealed`/`non-sealed` 중 하나. 컴파일러는 완전한 `switch`와 불가능한 캐스트로, JVM은 클래스 로딩 때 명단 검사로 이 닫힘을 지켜요.

## 5. `enum` vs `sealed` vs 열린 상속

| | `enum` | `sealed` 계층 | 열린 인터페이스 |
|---|---|---|---|
| 고정되는 것 | **객체**(상수 몇 개) | **타입**(자식 종류) | 없음 |
| 경우마다 다른 데이터 | ❌ 모든 상수가 같은 필드 | ✅ `Circle(r)`, `Square(side)` | ✅ |
| 객체 수 | 상수 개수만큼 | 제한 없음 | 제한 없음 |
| 완전한 `switch` | ✅ | ✅ | ❌ `default` 필요 |
| 바깥에서 추가 | ❌ | ❌ (`non-sealed` 지점만) | ✅ |
| 예 | 요일, 상태 코드 | 결제 수단, 명령, 응답 결과 | 플러그인, `Comparator` |

두 개를 섞을 수도 있어요. `enum`이 `sealed` 인터페이스를 구현하면, "내장 명령 몇 개(상수) + 사용자 명령(데이터)"을 한 타입으로 묶을 수 있어요.

```java
sealed interface Command permits Builtin, Custom {}
enum Builtin implements Command { HELP, EXIT }
record Custom(String name) implements Command {}

return switch (c) {
    case Builtin b when b == Builtin.EXIT -> "종료";
    case Builtin b -> "내장: " + b;
    case Custom(String name) -> "사용자 명령: " + name;      // 레코드 패턴(05-07)
};
// 내장: HELP / 종료 / 사용자 명령: deploy
```

> [!warning] ⚠️ 함정: `sealed` 계층에 자식을 추가하는 건 "깨는 변경"이에요
> 내 코드 안에서는 장점이에요. 새 자식을 추가하면 처리 안 한 `switch`가 전부 컴파일 오류로 드러나니까요.
> 하지만 **라이브러리**가 공개한 `sealed` 타입에 자식을 추가하면, 그 라이브러리를 쓰는 쪽의 완전한 `switch`가 깨져요. 다시 컴파일하면 컴파일 오류, **다시 컴파일하지 않고 jar만 바꾸면 실행 중 `MatchException`** 이에요(실습 `runtime/run.sh` ③, 🔎 더 깊이). 공개 API의 `sealed` 명단은 메이저 버전에서만 늘린다고 생각하세요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `sealed interface Shape permits A, B, C {}` → 자식은 명단에 있는 타입뿐
> 2. 허락된 자식은 `final`·`sealed`·`non-sealed` 중 하나 필수(`record`·`enum`은 이미 `final`)
> 3. 같은 파일이면 `permits` 생략 가능. 자식은 같은 모듈(모듈이 없으면 같은 패키지)에
> 4. 지역·익명 클래스, 람다로는 구현 불가
> 5. 닫힌 계층의 힘: `default` 없는 완전한 `switch`, 불가능한 캐스트 컴파일 오류, JVM의 로딩 시 명단 검사
> 6. `enum`은 **객체**를, `sealed`는 **타입**을 고정. `enum`이 `sealed` 인터페이스를 구현할 수도 있어요
> 7. 공개 `sealed` 타입에 자식 추가 = 사용자 `switch`를 깨는 변경(재컴파일 시 오류, 아니면 `MatchException`)

## 7. ✅ 스스로 설명해 보기

- [ ] `final`, `sealed`, `non-sealed`의 차이를 공장 문 비유로 설명할 수 있다
- [ ] `sealed` 계층에서 `switch`에 `default`가 필요 없는 이유를 말할 수 있다
- [ ] `enum`과 `sealed`가 각각 무엇을 고정하는지 말할 수 있다
- [ ] 라이브러리의 `sealed` 타입에 자식을 추가하면 어떤 일이 생기는지 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 컴파일될까? (클릭해서 정답 확인)
> ```java
> // 파일 하나: Payment.java
> sealed interface Payment {}
> record Card(String number) implements Payment {}
> record Cash(long amount) implements Payment {}
> class Point implements Payment {}
> ```
> **정답**: 마지막 줄이 오류예요. `sealed, non-sealed or final modifiers expected`
> **해설**: `permits`가 없으니 같은 파일의 `Card`, `Cash`, `Point`가 모두 명단으로 추론돼요. `record` 둘은 암묵적 `final`이라 괜찮지만, 일반 클래스 `Point`는 세 수식어 중 하나를 골라야 해요. `final class Point`로 고치면 돼요.

> [!example]- 🧩 퀴즈 2: 어떤 설계가 맞을까? (클릭해서 정답 확인)
> 다음 두 가지를 각각 `enum`, `sealed` + `record`, 열린 인터페이스 중 무엇으로 만들까요?
> ① 주문 상태: 결제 대기, 결제 완료(결제 시각 필요), 배송 중(송장 번호 필요), 취소(사유 필요)
> ② 사용자가 직접 만들어 등록하는 리포트 내보내기 형식(CSV, PDF, 회사별 커스텀 형식…)
>
> **정답**: ① `sealed interface OrderState` + `record`들 ② 열린 인터페이스
> **해설**: ①은 경우가 정해져 있지만 **경우마다 데이터가 달라서** `enum`으로는 "배송 중일 때만 송장 번호가 있다"를 표현할 수 없어요. `sealed` + `record`면 잘못된 조합(취소인데 송장 번호가 있음)을 아예 만들 수 없어요 → [[05-09_데이터_지향_프로그래밍|05-09 데이터 지향 프로그래밍]]. ②는 **바깥에서 추가되는 게 목적**이라 닫으면 안 돼요. 확장 지점은 열어 두는 게 맞아요 → [[19-09_ServiceLoader와_SPI|19-09 ServiceLoader와 SPI]]

> [!success] ➡️ 다음 노트
> [[05-05_instanceof_패턴_매칭|05-05 instanceof 패턴 매칭]] — `if (s instanceof Circle c)`처럼 검사와 캐스트를 한 번에 하는 문법, 변수의 유효 범위(흐름 범위), 그리고 `instanceof` 사다리가 `switch`로 바뀌어 가는 과정을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`PermittedSubclasses` 속성, `non-sealed`는 클래스 파일에 흔적이 없다, JVM의 명단 검사, 완전한 `switch`의 숨은 `default`) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/05-04/` (`Sealed.java`, `rules/`, `runtime/`)

> [!todo] 🛠️ 실습 1 — 계층, 리플렉션, 명단 속성
> ```bash
> cd _examples/05-04
> java Sealed.java
> javac -d out Sealed.java
> javap -v -cp out 'Sealed$Shape' | grep -A4 "^PermittedSubclasses"
> javap -p -cp out 'Sealed$FreePolygon'        # non-sealed는 어디에 표시될까?
> ```

> [!todo] 🛠️ 실습 2 — 규칙 위반 모음
> ```bash
> cd rules && for f in R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
> ```
> 예상 메시지는 `rules/README.txt`에 있어요.

> [!todo] 🛠️ 실습 3 — 실행 중의 명단 검사와 `MatchException`
> ```bash
> cd runtime && ./run.sh
> ```
> ```text
> == ① 정상 실행
> 원 r=1.0
> == ② 허락받지 않은 Evil
> Exception in thread "main" java.lang.IncompatibleClassChangeError: Failed listed permitted subclass check: class Evil is not a permitted subclass of Shape
> == ③ 새 자식 Triangle + 옛 Main
> 원 r=1.0
> Exception in thread "main" java.lang.MatchException
> ```
> ③은 `Shape`에 `Triangle`을 추가하고 `Shape`·`Triangle`만 다시 컴파일한 뒤, 옛 `Main`(`Circle`·`Square`만 아는 `switch`)에 `Triangle`을 넘긴 결과예요.

### 🔬 내부 동작

#### `PermittedSubclasses` 속성, 그리고 흔적 없는 `non-sealed`

`sealed` 타입의 클래스 파일에는 **`PermittedSubclasses` 속성**(명단)이 붙어요(실습 1). `Class.isSealed()`와 `getPermittedSubclasses()`가 이걸 읽어요. 반면 `non-sealed`는 클래스 파일에 **아무 표시도 없어요**. `javap`로 보면 `FreePolygon`은 그냥 `class Sealed$FreePolygon extends Sealed$Polygon`이에요. `final` 플래그도 없고 명단도 없으면 그게 곧 "열림"이라서, `non-sealed`는 "실수로 열어 두지 않았다, **일부러** 열었다"는 걸 소스에 쓰게 하는 **컴파일러용 키워드**예요.

`getPermittedSubclasses()`는 명단의 클래스를 실제로 불러와서 돌려주는데, 불러올 수 없는 항목은 **조용히 빼고** 돌려줘요(Javadoc). 명단 개수를 그대로 믿으면 안 되는 이유예요.

#### JVM은 언제 명단을 확인할까

명단 검사는 **자식 클래스를 불러올 때** 일어나요. JVM이 `Evil`을 정의하면서 부모(또는 구현하는 인터페이스)를 확인하고, 그 부모에 `PermittedSubclasses`가 있으면 세 가지를 봐요. ① `Evil`이 명단에 있는가 ② 부모와 같은 실행 시점 모듈인가 ③ `Evil`이 `public`이 아니라면 부모와 같은 패키지인가. 하나라도 어기면 `IncompatibleClassChangeError`예요(JVMS §5.3.5). "이름 없는 모듈이면 같은 패키지"(3절)는 **컴파일러**(JLS)의 규칙이고, JVM은 이보다 조금 느슨해서 같은 모듈의 `public` 자식이면 패키지가 달라도 통과시켜요. 그래서 클래스 파일을 끼워 넣는 식으로는 명단을 우회할 수 없어요 → [[15-08_클래스_로딩_과정|15-08 클래스 로딩 과정]]

#### 완전한 `switch`에는 숨은 `default`가 있어요

`default`를 안 썼는데 실습 3의 ③에서 `MatchException`이 나온 이유를 `javap -c`로 보면 알 수 있어요.

```text
 2: invokestatic  Objects.requireNonNull       ← null이면 NPE
11: invokedynamic typeSwitch                   ← 어느 case인지 번호를 계산
16: lookupswitch { 0: 54, 1: 71, default: 44 }
44: new           java/lang/MatchException     ← 컴파일러가 몰래 넣은 default
50: invokespecial MatchException.<init>(null, null)
53: athrow
```

컴파일 시점에는 "`Circle`·`Square`가 전부"였으니 문법상 `default`는 필요 없지만, 컴파일러는 **분리 컴파일**(라이브러리만 바뀌는 경우)에 대비해 `MatchException`을 던지는 `default`를 직접 넣어요. 소스는 완전하다고 믿고, 바이트코드는 만약을 대비하는 거예요. `typeSwitch`의 동작은 [[05-06_switch_패턴_매칭|05-06 switch 패턴 매칭]]과 [[15-07_invokedynamic과_MethodHandle|15-07 invokedynamic과 MethodHandle]]에서 봐요.

#### 표현 문제(expression problem)와 `sealed`

04-22에서 "새 **종류** 추가가 잦으면 다형성(인터페이스 + 구현), 새 **연산** 추가가 잦으면 `sealed` + `switch`"를 봤어요. 다형성은 종류 추가가 쉽고(클래스 하나 추가) 연산 추가가 어려워요(모든 클래스 수정). `sealed` + `switch`는 반대로 연산 추가가 쉽고(함수 하나 추가) 종류 추가가 어려워요(모든 `switch` 수정 — 대신 컴파일러가 전부 찾아 줌). 어느 쪽이 더 자주 바뀌는지가 선택 기준이에요 → [[05-09_데이터_지향_프로그래밍|05-09 데이터 지향 프로그래밍]]

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 15 | `sealed` 클래스 Preview | JEP 360 |
| 16 | 2차 Preview | JEP 397 |
| 17 | **정식**. 상수별 몸체가 있는 `enum`도 암묵적 `sealed`(05-02) | JEP 409 |
| 21 | `switch` 패턴 매칭 정식 → `sealed` 계층의 완전성 검사, `MatchException` | JEP 441 → [[05-06_switch_패턴_매칭\|05-06 switch 패턴 매칭]] |
| 21 | 레코드 패턴 정식 → `case Custom(String name)` | JEP 440 |
| 24 | Class-File API 정식, 인터페이스 대부분이 `sealed` | JEP 484 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`sealed`는 상속을 막는 키워드다"
> **사실**: 막는 건 `final`이에요. `sealed`는 상속을 **명단으로 제한**해요. 게다가 자식이 `non-sealed`를 고르면 그 아래는 다시 누구나 상속할 수 있어요. "어디까지 닫고 어디서 열지"를 설계하는 도구예요.

> [!bug] 🙅 흔한 오해: "`sealed`를 쓰면 `switch`에 `default`를 꼭 넣는 게 안전하다"
> **사실**: 내 코드 안의 `sealed` 계층이라면 `default`를 **넣지 않는 게** 안전해요. `default`가 있으면 새 자식이 추가돼도 컴파일러가 침묵하고, 새 경우가 `default`로 흘러가 버려요. 완전성 검사라는 가장 큰 장점을 스스로 끄는 셈이에요. 예외는 바깥 라이브러리의 `sealed` 타입처럼 내가 통제하지 못하는 명단이에요(아래 실무 사고).

### 🏭 20년차 실무 노트

- **결과 타입에 `sealed`를 써요.** `sealed interface Result<T> permits Ok, Err`로 만들면 호출자가 실패 경우를 빼먹을 수 없어요. 예외를 던질지 결과로 돌려줄지는 [[06-01_예외란|06-01 예외란?]]부터 다시 봐요.
- **상태 기계(state machine)는 `enum`보다 `sealed` + `record`가 나은 경우가 많아요.** 상태마다 필요한 데이터가 다르면(배송 중 → 송장 번호) `enum` + nullable 필드 조합은 "잘못된 상태"를 허용해요.
- **확장 지점은 닫지 마세요.** 플러그인, 전략, 사용자가 구현하는 콜백은 열린 인터페이스여야 해요. `sealed`는 "종류를 **우리가** 관리할 때"만.
- **명단이 길어지면(10개 이상) 계층을 나눠요.** 중간에 `sealed` 하위 계층을 두면 `switch`도 "큰 분류 → 세부"로 나눠 쓸 수 있어요.

> [!danger] 🔥 실무 사고 — "SDK 마이너 업데이트 후 결제 화면에서 `MatchException`"
> **증상**: 외부 결제 SDK를 1.4 → 1.5로 올리고 배포한 뒤, 일부 사용자의 결제 내역 화면에서 `java.lang.MatchException`이 발생했어요. 스택 트레이스는 우리 코드의 `switch (payment.method())`를 가리켰어요.
> **원인**: SDK의 `sealed interface PaymentMethod`에 1.5에서 `EasyPay`가 추가됐어요. 우리 코드는 `Card`, `Bank`, `Point` 세 경우를 `default` 없이 처리했고, 의존성만 올리면서 그 모듈을 **다시 컴파일하지 않은** 상태로 배포됐어요(컴파일 캐시). 새 결제 수단으로 결제한 사용자의 데이터가 들어오자 숨은 `default`가 `MatchException`을 던졌어요(실습 3의 ③).
> **해결**: 전체를 다시 컴파일하니 컴파일 오류로 해당 `switch`들이 드러났고, `EasyPay` 처리를 추가했어요. 또 **우리가 통제하지 못하는** 외부 `sealed` 타입을 받는 화면용 `switch`에는 "알 수 없는 결제 수단" 표시로 가는 `default`를 일부러 두기로 했어요.
> **교훈**: `sealed` 계층에 자식 추가는 사용자 코드를 깨는 변경이에요. 라이브러리 쪽은 메이저 버전에서만 명단을 늘리고 릴리스 노트에 적어야 해요. 사용하는 쪽은 의존성을 올릴 때 **반드시 전체를 다시 컴파일**하고, 외부 `sealed` 타입에는 `default`를 둘지 의식적으로 정해요.

### 🎤 면접 포인트

> [!question]- Q. `sealed` 클래스는 무엇이고 언제 쓰나요?
> **답변 뼈대**: Java 17에서 정식이 된 기능으로, `permits` 절로 직접 상속할 수 있는 클래스를 제한합니다. 허락된 자식은 `final`, `sealed`, `non-sealed` 중 하나를 선언해야 하고, 같은 모듈(모듈이 없으면 같은 패키지)에 있어야 합니다. 닫힌 계층 덕분에 컴파일러가 `switch` 패턴 매칭의 완전성을 검사해 `default` 없이도 모든 경우를 처리했는지 확인해 주고, 불가능한 캐스트를 컴파일 오류로 잡습니다. JVM도 클래스 로딩 시 `PermittedSubclasses` 속성으로 명단을 검사합니다. 경우의 종류는 정해져 있지만 경우마다 데이터가 다른 도메인, 예를 들어 결제 수단이나 결과 타입을 `sealed interface` + `record`로 표현할 때 씁니다.
> **꼬리 질문** → "`enum`과는 어떻게 다른가요?" → `enum`은 인스턴스 집합을 고정하고 모든 상수가 같은 필드 구조를 갖습니다. `sealed`는 타입의 종류를 고정하고, 각 하위 타입이 서로 다른 데이터를 가지며 인스턴스는 얼마든지 만들 수 있습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `Sealed.java` 출력(완전한 `switch`, `enum` + `record` 혼합, `isSealed`·`getPermittedSubclasses`), `javap -v`의 `PermittedSubclasses` 속성, `non-sealed` 클래스의 `javap -p` 결과, `rules/R1~R6`·`pkgtest` 오류 메시지, `runtime/run.sh`(`IncompatibleClassChangeError`, `MatchException`), `javap -c`의 합성 `default`
- JDK 25 소스: `java/util/EnumSet.java`(`sealed … permits JumboEnumSet, RegularEnumSet`), `java/lang/reflect/Executable.java`, `java/nio/Buffer.java`, `java/lang/constant/ConstantDesc.java`, `java/lang/Class.java#getPermittedSubclasses` Javadoc
- JLS 25 §8.1.1.2 (`sealed`, `non-sealed`, and `final` Classes), §8.1.6 (Permitted Direct Subclasses), §9.1.1.4, §5.1.6.1 (Allowed Narrowing Reference Conversion), §14.11.1.1 (Exhaustive Switch Blocks)
- JVMS 25 §4.7.31 (`PermittedSubclasses` 속성), §5.3.5 (클래스 파일로부터 클래스 만들기: 명단 검사)
- JEP 360, JEP 397, JEP 409, JEP 440, JEP 441, JEP 484
