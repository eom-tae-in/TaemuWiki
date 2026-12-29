---
id: "05-03"
title: record
part: "[[05-00_타입_설계_심화_지도]]"
level: 2
since: "16"
checked_jdk: 25
status: review
prereq: ["[[04-17_equals와_hashCode]]", "[[04-20_불변_객체]]", "[[04-04_생성자와_this]]"]
aliases: [record, 레코드, record class, 레코드 클래스, 표준 생성자, canonical constructor, 간결 생성자, compact constructor, 레코드 컴포넌트, record component, 접근자, accessor, java.lang.Record, Lombok @Value, 데이터 클래스, DTO, 값 객체, withers, JEP 395, JEP 468]
tags: [java/types, java/record, java/16, level/2]
---

# 05-03. record — 데이터를 담는 클래스를 한 줄로

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 값으로 비교하는 클래스는 `equals`·`hashCode`·`toString`을 정확히 만들어야 하고([[04-17_equals와_hashCode|04-17]]), 그런 클래스는 불변이어야 안전하다는 걸 봤어요([[04-20_불변_객체|04-20]]). 그때마다 "가장 쉬운 정답은 `record`"라고 미뤄 뒀죠.
> **이 노트**에서 그 `record`를 제대로 배워요. 한 줄 선언으로 무엇이 자동으로 생기는지, **간결 생성자**로 검증·정규화하는 법, 할 수 **없는** 것(인스턴스 필드 추가, 상속), 배열 컴포넌트 함정, 그리고 Lombok과 무엇이 다른지 정리해요.
> **다음**에는 "상속할 수 있는 자식을 내가 정한다"는 `sealed` 클래스를 봐요: [[05-04_sealed_클래스|05-04 sealed 클래스]]
>
> **본편** 약 25분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌿 Lv2 · ⭐ 핵심 · 🆕 JDK 16

## 1. 한 문장으로, 그리고 비유

> **`record`는 "이 데이터들의 묶음" 그 자체인 클래스예요. `record Point(int x, int y) {}` 한 줄이면 `private final` 필드, 모든 필드를 받는 생성자, 접근자 `x()`·`y()`, 그리고 모든 필드로 비교하는 `equals`·`hashCode`·`toString`이 자동으로 생겨요. 대신 상태는 선언한 컴포넌트뿐이고, 상속할 수 없어요.**

> [!tip] 🏭 자바 공장 비유 — 규격 서식의 송장
> 공장의 **송장 양식**(`record`)에는 "보내는 곳, 받는 곳, 무게" 칸만 있어요. 양식을 정하면 인쇄소가 **칸 이름표, 작성 규칙, 같은 송장인지 비교하는 법, 사본 출력 형식**을 알아서 맞춰 줘요(자동 생성). 직원은 칸을 채우기만 하면 돼요.
> 송장에는 **칸을 더 그려 넣을 수 없고**(인스턴스 필드 추가 불가), 다른 양식을 **바탕으로 개조할 수도 없어요**(상속 불가). 대신 접수 창구에서 "무게가 음수면 반려"(간결 생성자 검증)는 할 수 있어요.
>
> **비유가 깨지는 지점**: 송장 칸에 **상자**(배열, 리스트)를 넣으면, 송장은 상자의 **위치**만 적어요. 두 송장의 상자 내용이 같아도 "다른 송장"으로 보이고, 상자 안을 누가 바꿀 수도 있어요(5절).

## 2. 왜 필요할까 — 50줄짜리 좌표 클래스

`record` 이전에 "좌표 두 개를 담는 불변 클래스"를 제대로 만들려면 이랬어요.

```java
public final class Point {
    private final int x;
    private final int y;
    public Point(int x, int y) { this.x = x; this.y = y; }
    public int x() { return x; }
    public int y() { return y; }
    @Override public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof Point p && x == p.x && y == p.y;
    }
    @Override public int hashCode() { return Objects.hash(x, y); }
    @Override public String toString() { return "Point[x=" + x + ", y=" + y + "]"; }
}
```

정작 하고 싶은 말은 "**`Point`는 `int x`와 `int y`다**" 한 줄인데, 나머지는 반복 코드예요. 그리고 필드를 하나 추가할 때 `equals`나 `hashCode`에 넣는 걸 빼먹으면 04-17의 버그가 생겨요. `record`는 이 한 줄만 쓰게 해 줘요.

```java
record Point(int x, int y) {}
```

## 3. 무엇이 자동으로 생길까

실습 `Records.java`를 컴파일해 `javap -p`로 보면:

```text
final class Records$Point extends java.lang.Record {
  private final int x;                         ← 컴포넌트마다 private final 필드
  private final int y;
  static final Records$Point ORIGIN;           ← 내가 쓴 static 필드
  Records$Point(int, int);                     ← 표준(canonical) 생성자
  Records$Point moveBy(int, int);              ← 내가 쓴 메서드
  double distance();
  public final java.lang.String toString();    ← 자동
  public final int hashCode();                 ← 자동
  public final boolean equals(java.lang.Object);  ← 자동
  public int x();                              ← 접근자 (getX()가 아님!)
  public int y();
  static {};
}
```

```text
Point[x=3, y=4] x()=3 distance=5.0 moveBy → Point[x=4, y=5]
equals: true, hashCode 같음: true
```

| 자동으로 생기는 것 | 설명 |
|---|---|
| `private final` 필드 | 컴포넌트마다 하나 |
| **표준 생성자** | 모든 컴포넌트를 선언 순서대로 받음 |
| **접근자** `x()` | `get` 접두어 없이 컴포넌트 이름 그대로, `public` |
| `equals`·`hashCode` | **모든 컴포넌트**로 비교·계산(04-17) |
| `toString` | `Point[x=3, y=4]` 형식 |
| 클래스 자체 | `final`, 부모는 `java.lang.Record` |

`record`에 **쓸 수 있는 것**: `static` 필드·메서드, 인스턴스 메서드(`moveBy`, `distance`), 생성자 추가(단, 위임), 인터페이스 구현, 중첩 타입, 자동 생성 메서드 재정의(규칙을 지키며). 불변이니 "바꾸기"는 `moveBy`처럼 **새 객체**를 돌려줘요(04-20).

## 4. 간결 생성자 — 검증과 정규화

표준 생성자를 직접 쓸 수도 있지만, 보통은 **간결(compact) 생성자**를 써요. 매개변수 목록을 생략하고, 필드 대입도 생략해요.

```java
record Email(String value) {
    Email {                                                  // 매개변수 목록 없음
        Objects.requireNonNull(value, "이메일은 필수");
        value = value.strip().toLowerCase(Locale.ROOT);      // 정규화: 필드가 아니라 "매개변수"를 바꿈
        if (!value.contains("@")) throw new IllegalArgumentException("형식 오류: " + value);
    }                                                        // 끝에서 this.value = value 가 자동으로
}
```

```text
Email[value=taein@example.com]
Email 검증 → 형식 오류: no-at-sign
```

- 간결 생성자 안의 `value`는 **매개변수**예요. 바꾸면 그 바뀐 값이 마지막에 필드로 들어가요.
- `this.value = …`라고 직접 쓰면 오류예요(`cannot assign a value to final variable value`). 대입은 컴파일러가 마지막에 한 번 해요.
- 검증(불변식)은 **반드시 여기서** 해요. 모든 생성 경로(추가 생성자, 역직렬화까지)가 이 생성자를 지나가요(🔎 더 깊이).

### 추가 생성자는 반드시 위임

```java
record Range(int lo, int hi) {
    Range { if (lo > hi) throw new IllegalArgumentException(lo + " > " + hi); }
    Range(int single) { this(single, single); }        // 표준 생성자로 위임해야 함
}
// Range[lo=5, hi=5], Range[lo=1, hi=3]
```

위임하지 않는 추가 생성자는 `constructor is not canonical, so it must invoke another constructor`로 막혀요. 모든 객체가 표준 생성자의 검증을 거치게 하려는 규칙이에요.

### 값 하나만 바꾸고 싶을 때 — `withX` 메서드

`record`엔 setter가 없으니, 수량만 1에서 3으로 바꾸려면 **나머지를 그대로 넘긴 새 객체**를 만들어요. 매번 생성자를 길게 부르는 대신 `withX`라는 메서드로 이름을 붙여 둬요(04-20의 wither).

```java
record Order(String id, int qty, String memo) {
    Order { if (qty <= 0) throw new IllegalArgumentException("수량은 1 이상: " + qty); }
    Order withQty(int newQty) { return new Order(id, newQty, memo); }     // 나머지는 그대로
}
```

```text
o.withQty(3) → Order[id=A-17, qty=3, memo=문 앞에]  원본 Order[id=A-17, qty=1, memo=문 앞에]
o.withQty(0) → 수량은 1 이상: 0
```

원본은 그대로고, 새 객체도 간결 생성자의 검증을 거쳐요(실측). 컴포넌트마다 직접 써야 하는 게 단점이라, `order with { qty = 3; }` 문법이 JEP 468로 제안돼 있어요.

## 5. `record`가 할 수 없는 것, 그리고 함정

| 제약 | 오류 메시지(JDK 25) | 이유 |
|---|---|---|
| 인스턴스 필드 추가 | `field declaration must be static` | 상태는 컴포넌트로만 → `equals` 등이 상태 전체를 반영 |
| 다른 클래스 상속 | `'{' expected`(문법이 없음) | 부모는 항상 `java.lang.Record` |
| `record`를 상속 | (암묵적 `final`) | 값의 의미를 자식이 바꾸지 못하게 |
| 접근자를 `public`이 아니게 | `invalid accessor method in record` | 컴포넌트는 공개 API |
| 간결 생성자에서 `this.x =` | `cannot assign a value to final variable x` | 대입은 컴파일러 몫 |
| 지역 `record`가 바깥 지역 변수 사용 | `non-static variable … cannot be referenced from a static context` | 지역·중첩 `record`는 암묵적 `static` |

(실습 `rules/R1~R6.java`)

> [!warning] ⚠️ 함정: 배열 컴포넌트는 내용으로 비교되지 않아요
> ```java
> record Bag(String name, int[] items) {}
> new Bag("가방", new int[] {1, 2}).equals(new Bag("가방", new int[] {1, 2}))   // false!
> // toString = Bag[name=가방, items=[I@459e9125]
> ```
> 자동 `equals`는 기본형 컴포넌트는 값으로, 참조형 컴포넌트는 `Objects.equals`로 비교하는데, 배열은 `equals`를 재정의하지 않아서 **같은 배열 객체인지**만 봐요(04-16). `toString`도 `[I@…`로 나와요. 게다가 배열은 가변이라 불변도 깨져요(04-20). **배열 대신 `List.copyOf(...)`** 를 컴포넌트로 쓰는 게 정답이에요. 꼭 배열이어야 하면 간결 생성자에서 `clone()`하고 `equals`·`hashCode`·`toString`·접근자를 직접 재정의해야 해요.

> [!example]- 🔮 예측해 보기: 이 `record`는 불변일까? (클릭해서 정답 확인)
> ```java
> record Team(String name, List<String> members) {}
> ```
> **정답**: **얕은** 불변이에요. `members` 리스트의 위치는 못 바꾸지만, 넘겨준 원본 리스트나 `members()`로 받은 리스트를 통해 **내용은 바뀌어요**(04-20의 예측 퀴즈). 간결 생성자에 `members = List.copyOf(members);`를 넣으면 깊이까지 불변이 돼요.

**핵심 정리** — `record` = 투명한 불변 데이터 묶음. 검증·정규화는 간결 생성자에서, 추가 생성자는 위임, 상태는 컴포넌트뿐. 컴포넌트는 불변 타입으로(배열 ❌, `List.copyOf` ✅).

## 6. 언제 `record`를 쓸까 — 그리고 Lombok과 비교

**잘 맞는 곳**: 값 객체(금액, 좌표, 기간, 이메일), DTO·API 요청/응답, 메서드에서 여러 값 돌려주기(`record MinMax(int min, int max)`), 맵의 복합 키(04-17의 `ProductKey`), `sealed` 계층의 데이터 케이스(05-09).

**맞지 않는 곳**: 생명주기 동안 상태가 바뀌는 **엔티티**(JPA 엔티티는 기본 생성자·가변 필드·프록시 상속이 필요해서 `record`로 못 만들어요), 내부 표현을 숨기고 싶은 클래스(`record`는 컴포넌트를 공개 API로 드러내는 **투명한** 클래스예요), 필드가 아주 많아 생성자 인자 순서가 헷갈리는 경우(04-04의 실무 사고).

| | `record` | Lombok `@Value` | Lombok `@Data` |
|---|---|---|---|
| 정체 | **언어 기능**(JDK 16+) | 컴파일 때 코드 생성(라이브러리) | 컴파일 때 코드 생성 |
| 불변 | ✅(얕은) | ✅(얕은) | ❌ setter 있음 |
| 접근자 이름 | `x()` | `getX()` | `getX()`/`setX()` |
| 상속 | ❌ | ❌(`final`) | ✅ |
| 추가 인스턴스 필드 | ❌ | ✅ | ✅ |
| 빌더·`with` | ❌ (`with`는 JEP 468 제안 단계) | `@Builder`·`@With`로 가능 | `@Builder` |
| 도구 지원 | 리플렉션 `isRecord()`, 패턴 매칭(05-07), 직렬화 안전 | IDE 플러그인 필요, 컴파일러 내부 API 의존 | 〃 |

새 코드의 값 객체·DTO는 `record`가 기본이에요. Jackson(2.12+)·스프링 설정 바인딩 같은 주요 라이브러리도 `record`를 지원해요. 필드가 많아 이름 붙은 생성이 필요하면 `record` 안에 정적 빌더를 직접 두거나, 그때만 Lombok `@Builder`를 써요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. `record Point(int x, int y) {}` → `private final` 필드 · 표준 생성자 · 접근자 `x()` · `equals`/`hashCode`/`toString`(모든 컴포넌트) 자동
> 2. `final` 클래스, 부모는 `java.lang.Record`. 상속·인스턴스 필드 추가 불가, `static`·메서드·인터페이스 구현 가능
> 3. **간결 생성자** `Email { … }`: 검증·정규화(매개변수를 바꾸면 그 값이 필드로), `this.x =` 금지
> 4. 추가 생성자는 **표준 생성자로 위임** 필수
> 5. 컴포넌트는 불변 타입으로: 배열은 `equals`·`toString`·불변 모두 깨짐 → `List.copyOf`
> 6. 지역·중첩 `record`는 암묵적 `static`
> 7. 값 객체·DTO·복합 키·다중 반환은 `record`, 가변 엔티티·숨길 내부가 있는 클래스는 일반 클래스

## 8. ✅ 스스로 설명해 보기

- [ ] `record Point(int x, int y) {}`가 자동으로 만드는 것 다섯 가지를 말할 수 있다
- [ ] 간결 생성자에서 정규화가 어떻게 필드에 반영되는지 설명할 수 있다
- [ ] 배열 컴포넌트가 문제인 이유 세 가지를 말할 수 있다
- [ ] `record`와 Lombok `@Value`의 차이를 두 가지 이상 말할 수 있다

> [!example]- 🧩 퀴즈 1: 출력 또는 오류는? (클릭해서 정답 확인)
> ```java
> record Money(long amount, String currency) {
>     Money {
>         if (amount < 0) throw new IllegalArgumentException("음수");
>         currency = currency.toUpperCase();
>     }
>     Money(long amount) { this(amount, "krw"); }
> }
> System.out.println(new Money(1000));
> System.out.println(new Money(500, "usd").equals(new Money(500, "USD")));
> ```
> **정답**:
> ```text
> Money[amount=1000, currency=KRW]
> true
> ```
> **해설**: 추가 생성자 `Money(long)`이 표준 생성자로 위임하니 간결 생성자의 정규화(`toUpperCase`)를 거쳐 `"KRW"`가 돼요. 두 번째도 정규화 후 둘 다 `"USD"`라 `equals`가 `true`예요. 정규화를 생성자에 두면 "같은 값"의 정의가 한곳에서 정해져요.

> [!example]- 🧩 퀴즈 2: 이 `record`의 문제는? (클릭해서 정답 확인)
> ```java
> record Matrix(double[][] cells) {
>     double get(int r, int c) { return cells[r][c]; }
> }
> ```
> **정답**: ① 내용이 같은 두 행렬이 `equals`로 다르게 나오고 해시 키로 못 써요. ② `toString`이 `[[D@…` ③ 넘긴 배열이나 `cells()`로 받은 배열을 통해 내용이 바뀌어요(불변 아님).
> **해설**: 2차원 배열은 깊은 복사·비교가 필요해서 `record`의 자동 기능과 잘 안 맞아요. 이런 경우 내부 표현을 숨기는 **일반 클래스**로 만들고 `Arrays.deepEquals`·`deepHashCode`·방어적 복사를 직접 구현하는 게 나아요. `record`는 "투명한 데이터"일 때 빛나요.

> [!success] ➡️ 다음 노트
> [[05-04_sealed_클래스|05-04 sealed 클래스]] — "이 인터페이스를 구현할 수 있는 건 이 세 클래스뿐"이라고 선언하는 `sealed`와 `permits`, 그리고 닫힌 계층이 컴파일러에게 주는 힘을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(`Record` 속성과 `invokedynamic`, 역직렬화도 표준 생성자를 거친다, 리플렉션으로도 못 바꾸는 필드) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/05-03/` (`Records.java`, `RecordSerial.java`, `Wither.java`, `rules/`)

> [!todo] 🛠️ 실습 1 — 자동 생성, 간결 생성자, 배열 함정
> ```bash
> cd _examples/05-03
> java Records.java
> java Wither.java                 # withQty: 원본은 그대로, 검증은 다시
> javac -d out Records.java && javap -p -cp out 'Records$Point'
> javap -v -cp out 'Records$Point' | grep -A6 "^Record:"
> ```

> [!todo] 🛠️ 실습 2 — 제약 모음
> ```bash
> for f in rules/R*.java; do echo "== $f"; javac -d /tmp/x "$f"; done
> ```

> [!todo] 🛠️ 실습 3 — 역직렬화도 생성자를 거친다
> ```bash
> java RecordSerial.java
> ```
> ```text
> record 역직렬화:
>     record 표준 생성자 실행: 25
> 일반 클래스 역직렬화:
>   → celsius=25   ← 생성자(검증)가 안 불림
> ```

### 🔬 내부 동작

#### 클래스 파일의 `Record` 속성과 `invokedynamic`

`record`는 클래스 파일에 **`Record` 속성**(컴포넌트 이름·타입·제네릭 서명·어노테이션 목록)이 붙어요. 리플렉션의 `Class.isRecord()`, `getRecordComponents()`가 이걸 읽어요(실습 1의 `컴포넌트 x : int (접근자 x())`). 자동 생성되는 `equals`·`hashCode`·`toString`의 본문은 `invokedynamic` 한 줄이고, 실행 중에 `java.lang.runtime.ObjectMethods`가 컴포넌트 목록을 보고 코드를 만들어 연결해요(04-17). 그래서 `hashCode` 계산 방식은 명세되지 않은 구현 세부예요.

#### 역직렬화도 표준 생성자를 거쳐요 — 더 안전한 직렬화

일반 `Serializable` 클래스는 역직렬화할 때 **생성자를 건너뛰고** 바이트에서 필드를 바로 채워요(실습 3: 일반 클래스는 생성자 출력이 없어요). 그래서 조작된 바이트로 생성자의 검증을 우회한 객체를 만드는 공격이 가능했어요. `record`는 스트림에서 컴포넌트 값을 읽은 뒤 **표준 생성자를 호출**해서 객체를 만들어요. 간결 생성자의 검증이 역직렬화에도 그대로 적용되니, 직렬화가 필요한 데이터라면 `record`가 훨씬 안전해요 → [[12-07_직렬화|12-07 직렬화]]

#### 리플렉션으로도 못 바꾸는 필드

일반 클래스의 `final` 필드는 리플렉션으로 바꿀 수 있지만(JDK 25, 04-15), `record`의 필드는 `IllegalAccessException: Can not set final … field`로 막혀요. JVM과 JIT도 `record` 필드를 "진짜 final"로 믿고 최적화할 수 있어요(04-15의 `TrustFinalNonStaticFields` 예외 목록).

#### 접근자 재정의와 "투명성"

`record`는 **투명한 데이터 운반자**(transparent carrier)를 목표로 설계됐어요. 컴포넌트 목록이 곧 공개 API이고, `new Point(p.x(), p.y())`가 `p`와 `equals`로 같아야 한다는 약속이 있어요(`java.lang.Record` Javadoc). 그래서 접근자를 재정의해 다른 값을 돌려주거나, 간결 생성자에서 정규화한 값과 다른 값을 내놓으면 이 약속이 깨져요. 이 약속 덕분에 레코드 패턴(05-07)이 `record`를 안전하게 분해할 수 있어요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 14 | `record` Preview | JEP 359 |
| 15 | 2차 Preview(지역 `record`·`enum`·인터페이스 허용 등) | JEP 384 |
| 16 | **정식**, 내부 클래스도 `static` 멤버(중첩 `record`) 선언 가능 | JEP 395 |
| 16 | `record`의 직렬화: 표준 생성자 경유 역직렬화 | 직렬화 명세 |
| 21 | **레코드 패턴**: `if (o instanceof Point(int x, int y))`로 분해 | JEP 440 → [[05-07_레코드_패턴과_이름_없는_변수\|05-07 레코드 패턴과 이름 없는 변수 _]] |
| (제안) | 파생 생성 `p with { x = 5; }` — 2026년 10월 기준 아직 후보 단계 | JEP 468 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`record`는 그냥 Lombok `@Value`의 언어 버전이다"
> **사실**: 비슷해 보이지만 `record`는 "**상태 = 컴포넌트**"라는 의미론적 약속을 가진 타입이에요. 그래서 인스턴스 필드를 추가할 수 없고, 리플렉션 API·직렬화·패턴 매칭이 그 약속에 기대요. `@Value`는 코드 생성일 뿐 그런 약속이 없어 자유롭지만, 언어 기능의 혜택(레코드 패턴, 안전한 역직렬화)도 없어요.

> [!bug] 🙅 흔한 오해: "`record`면 완전한 불변이다"
> **사실**: 필드 재대입이 막힐 뿐, 컴포넌트가 가변 객체(배열, `ArrayList`, `Date`)면 그 내용은 바뀌어요. 깊은 불변이 필요하면 간결 생성자에서 불변 복사(`List.copyOf`)를 해야 해요(04-20).

### 🏭 20년차 실무 노트

- **API 경계의 DTO는 `record`로.** 요청·응답 객체가 불변이고 `equals`·`toString`이 정확하면 테스트 비교와 로그가 쉬워져요. 단, 민감 정보가 든 컴포넌트가 있으면 `toString`을 재정의해 가려야 해요(04-18의 사고).
- **"메서드에서 값 두 개 돌려주기"에 배열이나 `Map.Entry`를 쓰지 마세요.** 그 메서드가 있는 클래스 안에 중첩 `record MinMax(int min, int max)`를 두세요. 이름이 붙으니 읽기 쉽고 실수가 없어요. (메서드 **안의** 지역 `record`는 그 메서드 밖에서 보이지 않아 반환 타입으로는 못 써요. 지역 `record`는 스트림 중간값처럼 메서드 안에서만 쓰는 묶음에 좋아요.)
- **컴포넌트가 7~8개를 넘으면 의심해요.** 생성자 인자 순서 실수(04-04)가 생기기 쉽고, 대개 여러 개념이 섞인 신호예요. 의미 있는 작은 `record`들로 묶어 계층을 만들어요(`Address`, `Contact`…).

> [!danger] 🔥 실무 사고 — "같은 상품인데 장바구니에 두 줄로 들어가요"
> **증상**: 장바구니를 `Set<CartItem>`으로 관리하는데, 같은 상품·같은 옵션을 두 번 담으면 한 줄로 합쳐지지 않고 두 줄이 됐어요.
> **원인**: `record CartItem(long productId, String[] optionIds)`처럼 옵션을 **배열** 컴포넌트로 받았어요. `record`의 자동 `equals`는 배열을 참조로 비교하니, 요청마다 새로 만든 배열은 항상 "다른 옵션"이었어요(5절의 함정). 테스트는 같은 배열 객체를 재사용해서 통과했어요.
> **해결**: 컴포넌트를 `List<String> optionIds`로 바꾸고 간결 생성자에서 `optionIds = List.copyOf(optionIds);`로 굳혔어요. 옵션 순서가 의미 없다면 `Set.copyOf`로 바꿔 순서 차이도 같은 것으로 보게 했어요.
> **교훈**: `record`의 `equals`는 **컴포넌트 타입의 `equals`를 그대로 따라요.** 컴포넌트 타입이 값 비교를 못 하면(`배열`, 일부 레거시 클래스) `record`도 못 해요. 컴포넌트는 값 의미가 정확한 불변 타입으로.

### 🎤 면접 포인트

> [!question]- Q. Java의 `record`는 무엇이고, 일반 클래스와 어떻게 다른가요?
> **답변 뼈대**: `record`는 JDK 16에서 정식이 된, 불변 데이터 묶음을 위한 클래스입니다. 컴포넌트 선언만으로 `private final` 필드, 표준 생성자, 컴포넌트 이름의 접근자, 모든 컴포넌트를 기반으로 한 `equals`·`hashCode`·`toString`이 자동 생성됩니다. 암묵적으로 `final`이고 `java.lang.Record`를 상속해 다른 클래스를 상속할 수 없으며, 컴포넌트 외의 인스턴스 필드를 선언할 수 없습니다. 검증과 정규화는 간결 생성자에서 하며, 추가 생성자는 표준 생성자로 위임해야 합니다. 역직렬화도 표준 생성자를 거쳐 안전하고, 레코드 패턴으로 분해할 수 있습니다.
> **꼬리 질문** → "`record`를 JPA 엔티티로 쓸 수 있나요?" → 아니요. JPA 엔티티는 기본 생성자, 변경 가능한 상태, 지연 로딩을 위한 프록시 하위 클래스가 필요한데 `record`는 불변이고 `final`이라 맞지 않습니다. DTO나 값 객체로 쓰는 것이 적합합니다.

### 🔗 근거

- 실행 확인(2026-12-30, JDK 25.0.5.1): `Wither.java`(`withQty`의 새 객체와 재검증)
- 실행 확인(JDK 25.0.4): `Records.java` 출력(자동 생성 메서드, `Email` 정규화·검증, `Range` 위임, 배열 컴포넌트 `equals` → `false`·`[I@…`, `isRecord`·`getRecordComponents`), `javap -p` 구조와 `Record` 속성, `rules/R1~R6` 오류 메시지, `RecordSerial.java`(역직렬화 시 표준 생성자 실행 여부)
- JLS 25 §8.10 (Record Classes), §8.10.3 (Record Members), §8.10.4 (Record Constructor Declarations: 간결 생성자, 위임 규칙)
- `java.lang.Record`·`java.lang.runtime.ObjectMethods`·`java.lang.Class#isRecord` Javadoc(JDK 25), Java Object Serialization Specification §1.13 (Serialization of Records)
- JEP 359, JEP 384, JEP 395, JEP 440, JEP 468(Candidate, happycoders.eu 2026-10-06 갱신 기준)
