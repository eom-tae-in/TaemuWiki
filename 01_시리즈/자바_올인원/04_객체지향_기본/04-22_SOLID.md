---
id: "04-22"
title: SOLID
part: "[[04-00_객체지향_기본_지도]]"
level: 3
since: ""
checked_jdk: 25
status: review
prereq: ["[[04-11_다형성]]", "[[04-14_추상_클래스_vs_인터페이스]]", "[[04-21_상속보다_합성]]"]
aliases: [SOLID, 단일 책임 원칙, SRP, 개방 폐쇄 원칙, OCP, 리스코프 치환 원칙, LSP, 인터페이스 분리 원칙, ISP, 의존성 역전 원칙, DIP, 의존성 주입, DI, 객체지향 설계 원칙, 로버트 마틴, 정사각형 직사각형 문제]
tags: [java/oop, java/design, level/3]
---

# 04-22. SOLID — 바뀔 때 덜 아픈 코드를 위한 다섯 원칙

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 4장 전체에 걸쳐 캡슐화(04-08), 상속·다형성(04-09\~11), 추상 클래스·인터페이스(04-12\~14), 불변(04-20), 합성(04-21)이라는 **도구**를 배웠어요.
> **이 노트**에서는 그 도구를 **언제, 왜** 쓰는지 묶어 주는 다섯 가지 설계 원칙 **SOLID**를 정리해요. 원칙마다 "지키지 않으면 무엇이 아픈지"를 실행 가능한 코드로 보고, 원칙을 기계적으로 적용할 때의 함정까지 다뤄요. 4장의 마무리예요.
> **다음**에는 5장으로 넘어가 `int` 상수의 문제를 해결하는 `enum`부터 봐요: [[05-01_enum_기초|05-01 enum 기초]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심

## 1. 한 문장으로, 그리고 비유

> **SOLID는 "요구사항이 바뀔 때 고칠 곳이 적고, 고쳐도 다른 곳이 덜 깨지는 코드"를 만들기 위한 다섯 원칙이에요: 클래스는 한 가지 이유로만 바뀌게(SRP), 확장할 땐 기존 코드를 고치지 않게(OCP), 자식은 부모 자리에 그대로 들어갈 수 있게(LSP), 쓰는 쪽이 필요한 것만 의존하게(ISP), 세부가 아니라 추상에 의존하게(DIP).**

> [!tip] 🏭 자바 공장 비유 — 잘 설계된 공장
> - **S**: 도장 담당, 용접 담당, 검수 담당이 **나뉘어** 있어요. 도장 색이 바뀌어도 용접 라인은 멈추지 않아요.
> - **O**: 새 제품이 추가되면 **새 금형을 끼워** 넣어요. 기존 기계를 뜯어고치지 않아요.
> - **L**: "표준 220V 기계" 자리에 들어가는 기계는 **어느 것이든** 220V를 받아 표준대로 동작해요. 꽂았더니 불이 나는 기계는 표준 기계가 아니에요.
> - **I**: 프린터만 필요한 사무실에 **복합기 조작반 전체**를 강요하지 않아요.
> - **D**: 공장은 "한전 몇 번 전봇대"가 아니라 **콘센트 규격**에 의존해요. 그래서 발전기로 바꿔도, 시험용 전원을 꽂아도 돼요.
>
> **비유가 깨지는 지점**: 공장은 처음부터 크게 짓지만, 코드에 원칙을 **미리** 다 적용하면 쓰이지 않을 추상 계층만 늘어나요. SOLID는 "변경이 실제로 생기는 지점"에 적용할 때 가치가 있어요(7절).

## 2. 왜 필요할까 — 기능 하나 바꾸는 데 파일 열 개

프로그램은 처음 만들 때보다 **고칠 때** 훨씬 많은 시간을 써요. 할인 정책 하나 추가하는데 결제·장바구니·영수증·통계 코드를 다 고쳐야 하고, 하나를 고쳤더니 관련 없어 보이던 기능이 깨지는 코드가 있어요. SOLID는 이런 아픔의 **흔한 원인 다섯 가지**에 이름을 붙인 거예요. 2000년대 초 로버트 C. 마틴(Uncle Bob)이 정리하고, 마이클 페더스가 앞 글자를 따 SOLID라고 불렀어요.

## 3. S — 단일 책임 원칙 (Single Responsibility)

> **클래스는 바뀌어야 할 이유가 하나뿐이어야 해요.** 더 정확히는 "한 **액터**(그 변경을 요구하는 이해관계자 집단: 한 부서, 한 역할)에 대해서만 책임져야" 해요.

```java
// ❌ 세 부서의 요구가 한 클래스에 섞임
class SalesReport {
    long calculateTotal(List<Order> orders) { … }      // 재무팀의 규칙
    String toHtml(long total) { … }                     // 디자인팀의 요구
    void emailTo(String address, String html) { … }    // 인프라팀의 세부
}
```

재무팀이 "환불 건 제외"를 요청해도, 디자인팀이 "표 형식 변경"을 요청해도, 인프라팀이 "메일 서버 교체"를 해도 **같은 클래스**를 고쳐요. 한 요청을 처리하다 다른 기능을 깨뜨리기 쉽고, 여러 사람이 동시에 고치면 충돌해요. 나누면 이렇게 돼요.

```java
class SalesCalculator { long total(List<Order> orders) { … } }        // 재무 규칙만
class SalesReportView  { String toHtml(long total) { … } }             // 표현만
class MailSender       { void send(String to, String body) { … } }     // 전송만
```

> [!note] "한 가지 일만 하라"가 아니에요
> 메서드 하나짜리 클래스로 잘게 쪼개라는 뜻이 아니에요. `SalesCalculator`에 합계·평균·환불 제외 메서드가 여러 개 있어도 **같은 이유(재무 규칙)** 로 바뀐다면 한 책임이에요. 판단 질문은 "**누가** 이 코드의 변경을 요청하나?"예요.

## 4. O — 개방-폐쇄 원칙 (Open-Closed)

> **확장에는 열려 있고, 수정에는 닫혀 있어야 해요.** 새 기능을 **새 코드를 추가해서** 넣고, 이미 동작하는 코드는 고치지 않게요.

```java
// ❌ 새 할인이 생길 때마다 이 메서드를 고침
long discount(String type, long price) {
    switch (type) {
        case "RATE"  -> …
        case "FIXED" -> …
        // case "VIP" -> … 를 추가하려면 여기를 열어야 함
    }
}
```

다형성(04-11)으로 바꾸면 계산 코드는 닫혀요(실습 `Solid.java`).

```java
interface DiscountPolicy { long discount(long price); }
record NoDiscount() implements DiscountPolicy { … }
record RateDiscount(int percent) implements DiscountPolicy { … }
record FixedDiscount(long amount) implements DiscountPolicy { … }

static long checkout(long price, DiscountPolicy policy) {    // 새 할인이 생겨도 안 바뀜
    return price - policy.discount(price);
}
// OCP: 20000 / 18000 / 17000
```

VIP 할인이 생기면 `record VipDiscount(…) implements DiscountPolicy`를 **추가**만 하면 돼요. `checkout`은 이미 테스트된 그대로예요.

> [!note] 닫힌 집합이라면 `switch`도 OCP의 적이 아니에요
> 할인 종류가 **우리가 통제하는 닫힌 집합**이고, "종류마다 다른 계산"보다 "같은 데이터를 여러 방식으로 처리"가 자주 추가된다면 `sealed interface` + `switch` 패턴 매칭이 더 나을 수 있어요. 새 종류를 추가하면 **컴파일러가 처리 안 된 `switch`를 전부 찾아 줘요** → [[05-09_데이터_지향_프로그래밍|05-09 데이터 지향 프로그래밍]]

## 5. L — 리스코프 치환 원칙 (Liskov Substitution)

> **부모 타입을 쓰는 코드에 자식 객체를 넣어도, 그 코드가 기대한 대로 동작해야 해요.** 자식은 부모의 **약속(계약)** 을 지켜야 해요.

수학에서는 정사각형이 직사각형의 한 종류예요. 그래서 상속했어요.

```java
static class Rectangle {
    protected int w, h;
    void setWidth(int w) { this.w = w; }
    void setHeight(int h) { this.h = h; }
    int area() { return w * h; }
}
static class Square extends Rectangle {          // 수학적으론 is-a…
    @Override void setWidth(int w)  { this.w = w; this.h = w; }
    @Override void setHeight(int h) { this.w = h; this.h = h; }
}
static String resizeCheck(Rectangle r) {        // 직사각형을 믿고 짠 코드
    r.setWidth(5);
    r.setHeight(4);
    return "넓이 기대 20, 실제 " + r.area();
}
// LSP: Rectangle: 넓이 기대 20, 실제 20  |  Square: 넓이 기대 20, 실제 16
```

`Rectangle`은 "너비와 높이를 **따로** 바꿀 수 있다"고 약속했는데 `Square`는 그 약속을 못 지켜요. 컴파일러는 아무 말 안 하지만, `Rectangle`을 받는 모든 코드가 `Square` 앞에서 틀린 답을 내요. **is-a는 "개념상 그 종류"가 아니라 "그 타입의 약속을 다 지킬 수 있나"** 로 판단해야 해요.

LSP를 지키는 자식의 조건은 04-10의 재정의 규칙을 **의미**까지 넓힌 거예요.
- 받는 것(사전 조건)을 **더 까다롭게** 하지 않기 — 부모가 0을 허락했으면 자식도 허락
- 주는 것(사후 조건)을 **더 약하게** 하지 않기 — 부모가 "`null` 안 돌려줌"이면 자식도
- 부모의 불변식(항상 참인 것) 유지, 부모가 안 던지는 예외 안 던지기

해결은 대개 **상속 관계를 끊는 것**이에요. `Square`와 `Rectangle`을 둘 다 불변 `record`로 만들거나(바꿀 수 없으면 약속 충돌이 없어요, 04-20), 공통 인터페이스 `Shape { double area(); }`만 공유해요.

> [!example]- 🔮 예측해 보기: JDK 안에도 LSP 위반이 있을까? (클릭해서 정답 확인)
> ```java
> java.util.Date d = new java.util.Date(1000);
> java.sql.Timestamp t = new java.sql.Timestamp(1000);     // Timestamp extends Date
> System.out.println(d.equals(t) + " " + t.equals(d));
> ```
> **정답**: `true false`
> **해설**: `Timestamp`는 `Date`를 상속하면서 나노초 필드를 더하고, `equals`를 "상대도 `Timestamp`일 때만 같다"로 바꿨어요. 그래서 `Date`가 약속한 **대칭성**(04-17: `a.equals(b)`면 `b.equals(a)`)이 깨졌어요. `Date`를 믿고 짠 코드에 `Timestamp`를 넣으면 비교 순서에 따라 답이 달라져요.
> **흔한 오해**: "표준 라이브러리니까 상속 관계도 옳다." `Timestamp`의 Javadoc은 이 상속이 **구현을 빌려 온 것**일 뿐이니 `Date`로 다루지 말라고 직접 적어 두었어요.
> **더 생각해 보기**: DB 시각은 `java.time`으로 받으면 이 문제가 없어요(`rs.getObject("created_at", LocalDateTime.class)`). `java.time`의 클래스들은 모두 `final`이라 이런 자식이 생길 수 없어요.

## 6. I — 인터페이스 분리 원칙 (Interface Segregation)

> **쓰는 쪽(클라이언트)이 자기가 쓰지 않는 메서드에 의존하지 않게, 인터페이스를 작게 나눠요.**

```java
interface AllInOne { void print(String d); void scan(); void fax(String to); }
static class CheapPrinter implements AllInOne {
    public void print(String d) { … }
    public void scan() { throw new UnsupportedOperationException("스캔 못 함"); }   // 억지 구현
    public void fax(String to) { throw new UnsupportedOperationException("팩스 못 함"); }
}
// ISP: scan() → 스캔 못 함
```

인쇄만 하는 프린터가 `scan()`과 `fax()`를 "못 함" 예외로 구현했어요. `AllInOne`을 받는 코드는 `scan()`이 될지 안 될지 실행해 봐야 알아요(LSP 위반이기도 해요). 그리고 `fax` 시그니처가 바뀌면 팩스와 상관없는 `CheapPrinter`까지 다시 컴파일해야 해요.

```java
interface Printer { void print(String d); }
interface Scanner { String scan(); }
interface Fax     { void fax(String to); }
class CheapPrinter implements Printer { … }
class Copier implements Printer, Scanner { … }          // 04-13의 다중 구현
```

> [!note] JDK의 "선택적 연산"
> `List.of(1, 2).add(3)`도 `UnsupportedOperationException`을 던져요. JDK 컬렉션은 인터페이스 수를 줄이려고 `add`·`remove` 같은 수정 메서드를 "**선택적 연산**"으로 정하고, 불변 구현은 예외를 던지게 했어요. ISP와 실용성 사이에서 JDK가 고른 절충이에요. 그래서 받은 `List`가 수정 가능한지는 타입만으로 알 수 없고, 문서와 관례(받은 컬렉션은 바꾸지 않기)에 기대요 → [[10-17_불변_컬렉션|10-17 불변 컬렉션]]

## 7. D — 의존성 역전 원칙 (Dependency Inversion)

> **고수준 정책(비즈니스 규칙)이 저수준 세부(DB, 외부 API, 파일)에 의존하지 않고, 둘 다 추상(인터페이스)에 의존하게 해요.** 그 추상은 **정책 쪽이 소유**해요.

```mermaid
flowchart LR
    subgraph Before["❌ 의존이 아래로 흐름"]
        A1["OrderService<br>(고수준 정책)"] --> B1["TossPaySdk<br>(저수준 세부)"]
    end
    subgraph After["✅ 둘 다 추상에 의존"]
        A2["OrderService"] --> I["«interface»<br>PaymentGateway"]
        B2["TossPayGateway"] -.구현.-> I
        F2["FakeGateway<br>(테스트)"] -.구현.-> I
    end
```

```java
interface PaymentGateway { boolean pay(String orderId, long amount); }   // 주문 쪽이 정한 약속
static final class OrderService {
    private final PaymentGateway gateway;                        // 추상에 의존
    OrderService(PaymentGateway gateway) { this.gateway = gateway; }   // 생성자로 주입
    String place(String orderId, long amount) { return gateway.pay(orderId, amount) ? "주문 완료" : "결제 실패"; }
}
// 테스트: 네트워크 없이 가짜 결제
FakeGateway fake = new FakeGateway();
new OrderService(fake).place("A-1", 50_000);
// DIP: 주문 완료, 결제 실패, 호출 기록 [A-1:50000, A-2:500000]
```

"역전"이라는 이름은, 원래 위(정책)에서 아래(세부)로 흐르던 **소스 코드 의존 방향**이 뒤집혀 세부(`TossPayGateway`)가 정책이 정한 인터페이스를 **향하게** 되기 때문이에요. 결제사를 바꿔도, DB를 바꿔도 `OrderService`는 안 바뀌고, 테스트에서는 가짜를 꽂을 수 있어요.

**의존성 주입(DI)** 은 DIP를 실현하는 **방법**이에요. 객체가 필요한 부품을 스스로 `new`하지 않고 **바깥에서 받는 것**(위 예의 생성자 매개변수)이에요. 스프링 같은 DI 컨테이너는 이 "꽂아 주기"를 자동으로 해 줄 뿐, 원리는 생성자 매개변수 하나예요 → [[25-09_계층과_도메인_모델링|25-09 계층과 도메인 모델링]]

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. **SRP**: 바뀔 이유(요청하는 이해관계자)가 하나. "누가 이 변경을 요청하나?"로 나누기
> 2. **OCP**: 새 기능은 **추가**로, 기존 코드는 그대로. 수단은 다형성(인터페이스 + 구현), 닫힌 집합이면 `sealed` + `switch`도 대안
> 3. **LSP**: 자식은 부모의 **약속**(사전 조건·사후 조건·불변식)을 지켜야. 정사각형 ⊄ 가변 직사각형
> 4. **ISP**: 클라이언트가 안 쓰는 메서드에 의존하지 않게 작은 인터페이스로. `UnsupportedOperationException` 억지 구현은 신호
> 5. **DIP**: 정책과 세부가 모두 **추상에 의존**, 추상은 정책 쪽 소유. 수단은 **생성자 주입(DI)**
> 6. 원칙은 **변경이 실제로 생기는 곳**에. 미리 다 적용하면 쓸데없는 추상만 늘어남

## 9. ✅ 스스로 설명해 보기

- [ ] 다섯 원칙을 각각 한 문장과 "지키지 않으면 아픈 점"으로 말할 수 있다
- [ ] 정사각형-직사각형 예가 LSP를 어기는 이유를 "약속"으로 설명할 수 있다
- [ ] DIP와 DI의 관계를 말할 수 있다
- [ ] SOLID를 과하게 적용하면 생기는 문제를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 어느 원칙 위반일까요? (클릭해서 정답 확인)
> ① `class ReadOnlyList extends ArrayList { @Override public boolean add(Object o) { throw new UnsupportedOperationException(); } }`
> ② 결제 수단이 추가될 때마다 `PaymentService.pay()` 안의 `if-else`에 분기를 추가한다
> ③ `UserService`가 `new MySqlUserRepository()`를 직접 만들어 쓴다
> ④ `Employee` 클래스에 급여 계산, 근무 시간 보고서, DB 저장 메서드가 함께 있다
> **정답**: ① LSP(+ISP), ② OCP, ③ DIP, ④ SRP
> **해설**: ①은 `ArrayList`(리스트)의 "추가 가능" 약속을 자식이 깨요. ②는 확장할 때마다 기존 코드를 수정해요. ③은 정책(`UserService`)이 세부(MySQL)에 직접 의존해 테스트·교체가 어려워요. ④는 재무팀(급여)·인사팀(근무 시간)·DBA(저장)라는 세 이해관계자의 변경이 한 클래스에 모여요(로버트 마틴이 SRP를 설명할 때 쓰는 대표 예예요).

> [!example]- 🧩 퀴즈 2: 이 리팩터링은 좋은 걸까요? (클릭해서 정답 확인)
> 구현이 하나뿐이고 바뀔 계획도 없는 `TaxCalculator` 클래스를 "DIP를 지키려고" `TaxCalculator` 인터페이스 + `TaxCalculatorImpl` + `TaxCalculatorFactory`로 나눴어요.
> **정답**: 대개 **과한 설계**예요.
> **해설**: DIP가 가치 있는 건 세부가 **바뀔 수 있거나**(외부 시스템, 저장소), 테스트에서 **바꿔 끼워야** 할 때예요. 순수한 계산 클래스는 그대로 써도 테스트하기 쉬워요. 필요해지면 그때 인터페이스를 뽑아내는 리팩터링은 IDE로 몇 초면 돼요. 원칙은 비용(간접 계층, 읽어야 할 파일)이 있으니 **실제 변경 압력**이 있는 곳에 써요.

> [!success] ➡️ 다음 노트
> [[05-01_enum_기초|05-01 enum 기초]] — 5장 "모던 객체지향"의 시작이에요. `int` 상수의 문제와, 그것을 타입으로 해결한 `enum`의 기본(`values`·`valueOf`·`ordinal`)을 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 원칙들의 관계(LSP ↔ 재정의 규칙, OCP ↔ 다형성, DIP ↔ 모듈 경계) → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/04-22/Solid.java`

> [!todo] 🛠️ 실습 — 다섯 원칙을 코드로
> ```bash
> cd _examples/04-22
> java Solid.java
> ```
> 1) `VipDiscount`를 추가해 `checkout`을 고치지 않고 쓸 수 있는지 확인해 보세요(OCP).
> 2) `Rectangle`·`Square`를 `record Rectangle(int w, int h)`, `record Square(int side)`와 `interface Shape { int area(); }`로 바꿔 `resizeCheck`가 어떻게 사라지는지 보세요(LSP).

### 🔬 원칙들은 서로 연결돼 있어요

- **LSP는 재정의 규칙(04-10)의 "의미 버전"이에요.** 컴파일러는 시그니처(반환 타입·접근 범위·예외)만 검사하고, LSP는 사람이 동작(사전·사후 조건)까지 지키라는 거예요. 둘 다 "부모 타입으로 쓰던 코드가 깨지면 안 된다"는 같은 원리에서 나와요.
- **OCP는 다형성(04-11)과 LSP 위에 서 있어요.** `checkout`이 새 정책에 닫혀 있을 수 있는 건, 모든 `DiscountPolicy` 구현이 약속을 지킨다(LSP)고 믿을 수 있어서예요.
- **ISP와 DIP는 인터페이스(04-13)의 크기와 방향 문제예요.** 인터페이스를 **누가 소유**하고(DIP: 쓰는 쪽), **얼마나 작게** 만들지(ISP: 쓰는 쪽이 필요한 만큼)를 정해요.
- **SRP와 합성(04-21)**: 책임을 나누면 자연히 작은 객체들을 **합성**해 큰 기능을 만들게 돼요.

#### DIP와 모듈 경계

DIP가 진짜 힘을 내는 곳은 **모듈(패키지·빌드 모듈) 경계**예요. `order` 모듈이 `PaymentGateway` 인터페이스를 갖고, `payment-toss` 모듈이 그걸 구현하면, 빌드 의존 방향이 `payment-toss → order`가 돼요. 주문 모듈은 결제사 SDK를 **컴파일 클래스패스에조차** 두지 않아요. 헥사고날 아키텍처의 "포트와 어댑터"가 바로 이 구조예요 → [[25-09_계층과_도메인_모델링|25-09 계층과 도메인 모델링]]

### 🕰️ 버전별 변화

| 시기 | 변화 | 의미 |
|---|---|---|
| 1987·1994 | 바바라 리스코프의 발표(1987), 리스코프·윙의 "행위적 하위 타입" 논문(1994) | LSP의 출처 |
| 1988 | 버트란드 메이어 *Object-Oriented Software Construction*의 개방-폐쇄 원칙 | OCP의 출처(원래는 상속 기반) |
| 2000년대 초 | 로버트 C. 마틴이 다섯 원칙 정리, 마이클 페더스가 "SOLID"로 명명 | |
| 자바 8 | 람다·함수형 인터페이스: 작은 인터페이스(ISP)와 전략 주입(OCP·DIP)이 가벼워짐 | |
| 자바 16~21 | `record`·`sealed`·패턴 매칭: 닫힌 데이터 계층은 다형성 대신 `switch`로 처리하는 선택지 | 데이터 지향 프로그래밍 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "SRP = 클래스는 한 가지 일만, 메서드도 하나만"
> **사실**: SRP의 "책임"은 "변경의 이유", 즉 **누가 그 변경을 요청하느냐**예요. 메서드 수와 무관해요. 잘게 쪼갠 클래스 수십 개가 한 요청마다 함께 바뀐다면 오히려 SRP 위반(책임이 흩어짐)이에요.

> [!bug] 🙅 흔한 오해: "모든 클래스에 인터페이스를 만들어야 DIP다"
> **사실**: DIP는 **고수준 정책이 바뀌기 쉬운 세부에 묶이지 않게** 하는 원칙이에요. 바뀌지 않는 세부(JDK의 `String`, 순수 계산 클래스)까지 인터페이스로 감쌀 필요는 없어요. "`FooService` + `FooServiceImpl` 하나뿐"은 DIP가 아니라 습관이에요(04-14).

### 🏭 20년차 실무 노트

- **원칙은 리팩터링의 나침반으로 써요.** 처음부터 완벽한 구조를 만들려 하지 말고, 같은 곳을 **두 번째로 고칠 때**(또는 같은 `if-else`에 세 번째 분기를 넣을 때) 원칙을 꺼내 구조를 바꿔요. 변경이 어디서 생기는지는 실제로 바뀌어 봐야 알아요.
- **테스트하기 어렵다 = 설계 냄새.** 테스트를 쓰려는데 DB·네트워크·현재 시각을 끊을 방법이 없다면 DIP가, 준비할 객체가 너무 많다면 SRP가 깨진 신호예요. `Clock`, `PaymentGateway`처럼 바뀌는 세부를 생성자로 받게 바꾸는 것만으로 대부분 풀려요.
- **LSP는 리뷰에서 "이 자식을 부모 자리에 넣으면 어디가 깨지나?"로 물어요.** `UnsupportedOperationException`을 던지는 재정의, 부모보다 까다로운 입력 검사, 부모는 안 던지던 예외가 보이면 LSP 위반 후보예요.

> [!danger] 🔥 실무 사고 — "캐시 저장소로 바꿨더니 주문 번호가 중복됐어요"
> **증상**: 주문 저장소 인터페이스 `OrderRepository`에 성능을 위해 Redis 기반 구현을 추가해 교체했더니, 트래픽이 몰릴 때 **같은 주문 번호**가 두 번 발급되는 일이 생겼어요.
> **원인**: `OrderRepository.nextOrderNumber()`의 기존 DB 구현은 시퀀스를 써서 "**호출할 때마다 유일한 번호**"를 보장했어요. 이 보장은 인터페이스 문서에 적혀 있지 않았고, 새 구현은 "현재 최댓값 읽기 → +1 → 저장"을 원자적이지 않게 해서 동시 요청에 같은 번호를 줬어요. 시그니처는 완벽히 같았으니 컴파일러도 테스트(단일 스레드)도 통과했어요. **LSP 위반**이었어요. 새 구현이 부모 타입의 **암묵적 사후 조건**(유일성)을 지키지 않은 거죠.
> **해결**: 번호 발급을 원자적 연산(Redis `INCR`)으로 고치고, 인터페이스 Javadoc에 "스레드 안전하며 매 호출마다 유일한 값을 반환한다"는 계약을 명시했어요. 모든 구현이 통과해야 하는 **계약 테스트**(동시 호출 1만 번에 중복 0)를 공통 테스트로 만들어, 새 구현은 그 테스트를 상속해 돌리게 했어요.
> **교훈**: LSP는 시그니처가 아니라 **약속**의 문제예요. 약속은 문서와 **모든 구현이 공유하는 계약 테스트**로 남겨야 새 구현이 지킬 수 있어요.

### 🎤 면접 포인트

> [!question]- Q. SOLID 원칙을 설명하고, 실무에서 적용한 경험을 말해 주세요.
> **답변 뼈대**: SRP는 클래스가 하나의 변경 이유(이해관계자)만 갖게 하는 것, OCP는 기존 코드를 수정하지 않고 새 코드를 추가해 기능을 확장하는 것, LSP는 하위 타입이 상위 타입의 계약을 지켜 치환 가능해야 한다는 것, ISP는 클라이언트가 쓰지 않는 메서드에 의존하지 않도록 인터페이스를 작게 나누는 것, DIP는 고수준 정책과 저수준 세부가 모두 추상에 의존하게 하는 것입니다. 예를 들어 할인 정책을 `DiscountPolicy` 인터페이스로 분리해 새 정책을 클래스 추가만으로 넣을 수 있게 했고(OCP), 결제 게이트웨이를 인터페이스로 두고 생성자로 주입해 테스트에서 가짜 구현을 사용했습니다(DIP).
> **꼬리 질문** → "정사각형이 직사각형을 상속하면 왜 LSP 위반인가요?" → 가변 직사각형은 너비와 높이를 독립적으로 바꿀 수 있다는 계약을 갖는데, 정사각형은 한 변을 바꾸면 다른 변도 바뀌어 이 계약을 지킬 수 없기 때문입니다. 직사각형을 기대하는 코드가 정사각형을 받으면 잘못된 결과를 냅니다. 불변으로 만들거나 공통 인터페이스만 공유하면 해결됩니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4): `Solid.java` 출력(OCP 20000/18000/17000, LSP `Rectangle` 20 vs `Square` 16, ISP `UnsupportedOperationException`, `List.of(...).add`, DIP 가짜 결제와 호출 기록)
- Robert C. Martin, *Agile Software Development: Principles, Patterns, and Practices*(2002), *Clean Architecture*(2017, SRP의 "액터(actor)" 정의와 `Employee` 예)
- Barbara Liskov & Jeannette Wing, "A Behavioral Notion of Subtyping"(1994), Bertrand Meyer, *Object-Oriented Software Construction*(1988)
- `java.util.Collection` Javadoc("optional operations"), `java.util.List#of`(JDK 25)
