---
id: "01-01"
title: "객체지향과 SOLID — 스프링이 풀려는 문제"
part: "01 스프링을 위한 Java·웹 기초"
track: "기초"
type: chapter
level: 입문
status: 완료
animation: 완료
star: true
verified: 2026-10-22
versions: "Java 25 (예제는 21에서 실행 확인)"
tags: [spring, spring/foundation]
---

# 01-01. 객체지향과 SOLID — 스프링이 풀려는 문제

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 좋은 객체지향 설계란 무엇이고, 왜 순수 Java만으로는 OCP·DIP를 지키기 어려울까?
>
> 이 장을 마치면,
> - 캡슐화 · 상속 · 다형성을 Spring Café 코드로 **설명할 수 있어요**
> - SOLID 다섯 원칙을 각각 **카페 예시 하나씩과 함께 말할 수 있어요**
> - 다형성을 써도 `new`로 구현체를 고르는 순간 OCP·DIP가 깨지는 이유를 **코드로 보여 줄 수 있어요**
> - '사용 영역'과 '구성 영역'을 나눠 **조립 책임을 한 곳으로 모을 수 있어요**
> - 결합도와 응집도로 두 설계 중 **더 나은 쪽을 고를 수 있어요**
>
> ⏱ 40분 · 난이도 🟢 입문 · ⭐ 핵심 · 선수 지식: [[00-04_Spring_Café_예제_도메인|00-04 Spring Café]] · 📌 기준 Java 25 (예제는 JDK 21에서 실행 확인, 확인 2026-10-22)

> **한 줄 요약**: 다형성은 **바꿔 끼울 수 있는 구조**를 주지만, 누군가 `new`로 구현체를 **고르는 일**은 남아요. 그 일을 클라이언트 밖 **한 곳(구성 영역)** 으로 빼야 OCP·DIP가 완성되고, 그 '한 곳'을 대신 맡아 주는 게 스프링 컨테이너예요.

🗺 **지금 어디쯤?** `기초` › `01 스프링을 위한 Java·웹 기초` › **객체지향과 SOLID** — 앞 장에서 예제 세계 Spring Café를 만났어요. 이 장에서는 그 카페 코드로 "좋은 설계"의 기준을 세우고 **순수 Java의 한계**를 드러내요. 다음 장에서는 스프링이 이 원칙들을 어떤 디자인 패턴으로 구현했는지 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **객체지향 프로그래밍(OOP)** | 프로그램을 **책임을 가진 객체들의 협력**으로 짜는 방법 |
| **캡슐화** | 객체의 데이터를 숨기고, 정해진 메서드로만 바꾸게 하는 것 |
| **상속** | 부모 클래스의 코드를 물려받아 확장하는 것 (`extends`) |
| **다형성** | 같은 메시지(메서드 호출)에 객체마다 **다르게 반응**하는 성질 |
| **역할 / 구현** | 역할 = 인터페이스(`DiscountPolicy`), 구현 = 그 역할을 맡은 클래스(`FixedDiscountPolicy`) |
| **클라이언트** | 다른 객체를 **가져다 쓰는 쪽**. `OrderService`는 할인 정책의 클라이언트 |
| **SOLID** | 좋은 객체지향 설계의 다섯 원칙 SRP · OCP · LSP · ISP · DIP의 머리글자 |
| **결합도(coupling)** | 한 모듈이 다른 모듈을 **얼마나 많이·깊이 아는지**. 낮을수록 바꾸기 쉬워요 |
| **응집도(cohesion)** | 한 모듈 안의 코드가 **한 목적으로 얼마나 잘 뭉쳐 있는지**. 높을수록 좋아요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ Spring Café에는 할인 정책을 쓰는 곳이 **두 군데** 있어요. 주문을 처리하는 `OrderService`, 그리고 메뉴판에 '회원가'를 보여 주는 `MenuPriceService`예요. 둘 다 `DiscountPolicy` 인터페이스를 쓰니, 잘 만든 객체지향 코드처럼 보여요.

```java
class OrderService {
    private final DiscountPolicy discountPolicy = new FixedDiscountPolicy();
}
class MenuPriceService {
    private final DiscountPolicy discountPolicy = new FixedDiscountPolicy();
}
```

사장님이 "VIP 할인을 10% 정률로 바꿔 주세요"라고 해요. 개발자가 `OrderService`만 고치고 `MenuPriceService`를 깜빡했어요. 태인(VIP)이 메뉴판에서 **3,500원**을 보고 아메리카노를 주문했는데, 결제는 **4,050원**이 됐어요. 손님 항의가 들어와요. (5.2에서 실제로 실행해 봐요.)

이건 개발자의 부주의만이 아니라 **구조**의 문제예요.

1. **바뀔 이유가 없는 코드가 바뀐다** — 할인 규칙만 바뀌었는데 주문 · 메뉴판 코드를 열어야 해요.
2. **빠뜨려도 컴파일러가 모른다** — 두 줄 모두 `DiscountPolicy` 타입이라 문법상 문제가 없어요. 실수는 운영에서 드러나요.
3. **'무엇을 쓸지'가 흩어져 있다** — "지금 할인 정책이 뭐지?"를 알려면 코드를 전부 뒤져야 해요.

**해결 아이디어**: 구현체를 **고르는 일**을 클라이언트에게서 빼앗아 **한 곳에 모으자.** 이 장의 SOLID 원칙들이 왜 그래야 하는지 설명해 주고, [[02-02_IoC와_DI|02-02]]의 스프링 컨테이너가 그 '한 곳'을 대신 맡아 줘요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 바리스타(`OrderService`)와 메뉴판 담당(`MenuPriceService`)이 **각자** 원두 공급업체와 계약하는 카페라면, 업체를 바꿀 때 두 사람 모두에게 알려야 하고 한 명만 놓쳐도 메뉴판과 실제 커피가 달라져요.
>
> 잘 돌아가는 카페는 **계약을 매니저 한 사람이 맡아요.** 직원은 매니저가 고른 원두를 받아 쓰기만 하고, 업체를 바꿀 때 고칠 곳은 **매니저의 계약서 한 장**뿐이에요.
> - 직원이 일하는 공간 = **사용 영역** (어떻게 쓸지)
> - 매니저의 계약서 = **구성 영역** (무엇을 쓸지)
>
> **비유와 실제가 다른 점**: 이 장의 '매니저'는 손으로 짠 `AppConfig` 클래스이고 아직 스프링은 없어요. 그리고 객체는 필요한 것을 **생성자 파라미터**라는 정해진 통로로만 받아요 — 말로 부탁하는 사람과 달라요.

---

## 4. 🟢 핵심 개념과 동작 원리

![[01-01-ocp-dip.svg]]

그림의 순서를 따라가 볼게요.

1. **각자 고르기** — `OrderService`와 `MenuPriceService`가 할인 정책을 각자 `new FixedDiscountPolicy()`로 직접 골라요. 인터페이스 타입을 쓰지만, **어떤 구현을 쓸지는 클라이언트가 정하고 있어요.**
2. **교체의 고통** — 정률로 바꾸려면 정책을 쓰는 클래스를 **모두** 고쳐야 해요. 하나라도 빠뜨리면 메뉴판 3,500원과 결제 4,050원이 어긋나요(OCP 위반).
3. **고르는 일을 한 곳으로** — 구현체를 고르는 코드를 `AppConfig` 한 곳에 모으고, 클라이언트는 **생성자로 받기만** 해요. 클라이언트 코드에서 구현체 이름이 사라져요(DIP 충족).
4. **교체는 한 줄** — 정률로 바꿀 때 `AppConfig`의 한 줄만 고쳐요. 클라이언트 코드는 한 글자도 안 바뀌어요.
5. **사용 영역과 구성 영역의 분리** — 위쪽(무엇을 쓸지)과 아래쪽(어떻게 쓸지)이 나뉘었어요. 이 '조립'을 대신해 주는 프로그램이 바로 **스프링 컨테이너**예요.

### 4.1 객체지향의 기둥 — 짧은 복습

| 기둥 | 한 문장 | ☕ Spring Café |
|---|---|---|
| **캡슐화** | 데이터는 숨기고, 바꾸는 길은 메서드로만 | `Stock`의 수량은 `private`. `decrease()`만 바꿀 수 있고 0 미만이면 거절 (5.1) |
| **추상화** | 공통 역할만 뽑아 이름 붙이기 | 정액 · 정률의 공통점 "할인액을 계산한다"를 `DiscountPolicy`로 |
| **상속** | 부모의 코드를 물려받아 확장 | 결합이 가장 강한 관계라 부모가 바뀌면 자식이 깨지기 쉬워요. 『이펙티브 자바』의 권고대로 **상속보다 합성**(필드로 갖고 일을 맡기기)을 먼저 써요 — `OrderService`가 `DiscountPolicy`를 필드로 갖듯이요 |
| **다형성** | 같은 호출, 다른 동작 | `discountPolicy.discount(member, price)` 한 줄이 정액이면 1,000, 정률이면 450을 돌려줘요 |

**다형성이 객체지향의 핵심 무기**예요. 클라이언트는 역할(인터페이스)만 알고, 실행 중에 구현을 바꿔 끼울 수 있어요. 그런데 2장의 사고가 보여 주듯, **바꿔 끼울 수 있는 것**과 **바꿔 끼우는 일을 누가 하느냐**는 다른 문제예요. 다형성은 앞의 것만 해결해 줘요.

### 4.2 SOLID 다섯 원칙 — 카페 예시로

| 원칙 | 한 문장 | ☕ 지키는 모습 | ❌ 어기는 모습 |
|---|---|---|---|
| **SRP** 단일 책임 | 바뀌는 이유가 같은 것끼리 모으고, 다른 것은 나눈다 | 할인 계산은 `DiscountPolicy`, 주문 생성은 `OrderService` | `OrderService`가 할인 계산 · 영수증 서식 · 카카오 알림까지 |
| **OCP** 개방-폐쇄 | 확장에는 열려 있고 변경에는 닫혀 있다 | 새 정책 `EventDiscountPolicy`를 **추가**해도 클라이언트는 그대로 | 정책을 바꿀 때마다 클라이언트를 **수정** |
| **LSP** 리스코프 치환 | 구현을 바꿔 끼워도 클라이언트가 **혼란스럽지 않아야** 한다 | 모든 정책이 "할인액은 0 이상, 가격 이하" 약속을 지킴 | 5,000원 할인 → 4,500원 메뉴의 결제액이 **-500원** (5.4) |
| **ISP** 인터페이스 분리 | 인터페이스를 작게 — 쓰지 않는 기능에 의존하지 않게 | `Barista` · `Cashier`처럼 역할별 인터페이스 | `CafeStaff` 하나에 커피 · 계산 · 정산을 몰아넣기 |
| **DIP** 의존 역전 | 추상에 의존하라. 상위 정책이 하위 세부에 의존하면 안 된다 | `OrderService`는 `DiscountPolicy`만 앎 | `OrderService` 안에 `FixedDiscountPolicy` 이름이 있음 |

SOLID라는 이름을 대중화한 로버트 C. 마틴은 2020년 글에서 SRP를 "같은 이유로 바뀌는 것을 모으고, 다른 이유로 바뀌는 것을 나눠라", LSP를 "인터페이스를 쓰는 프로그램이 그 구현 때문에 혼란스러워져서는 안 된다"로 다시 정리했어요. SRP의 '책임'이 기능 개수가 아니라는 점은 6장 오해 1에서 다뤄요.

**ISP — 작은 인터페이스**. 계산원에게 `makeCoffee()`까지 구현하라고 강요하면, 계산원 클래스에는 `throw new UnsupportedOperationException()` 같은 빈 껍데기가 생겨요.

```java
// ❌ 하나에 몰아넣기
interface CafeStaff { void makeCoffee(); void takeOrder(); void settleDaily(); }

// ✅ 역할별로 나누기 — 한 클래스가 여러 개를 구현해도 돼요
interface Barista  { void makeCoffee(); }
interface Cashier  { void takeOrder(); }
interface Settler  { void settleDaily(); }
```

스프링 자신도 ISP를 꼼꼼히 지켜요. 이벤트를 발행만 하는 객체는 거대한 `ApplicationContext` 대신 메서드가 사실상 하나뿐인 `ApplicationEventPublisher`만 받아요(8장 🔬 3).

**DIP — '역전'은 무엇이 뒤집혔다는 걸까?** 상식적인 흐름은 "주문 서비스(상위 정책) → 정액 할인 클래스(하위 세부)"처럼 위가 아래에 의존하는 거예요. DIP를 지키면 **하위 세부(`FixedDiscountPolicy`)가 상위가 정한 추상(`DiscountPolicy`)을 구현하는 쪽으로 의존**해요. 화살표 방향이 뒤집혀요.

### 4.3 다형성만으로는 왜 부족할까

```java
private final DiscountPolicy discountPolicy = new FixedDiscountPolicy();
//            └ 추상에 의존 ✅                └ 구체에도 의존 ❌
```

한 줄 안에 의존이 **두 개** 있어요. 타입은 추상이지만 오른쪽 `new`가 구체 클래스를 **직접 지목**해요. 구체 클래스를 아니 **DIP 위반**, 정책을 바꾸려면 이 줄을 고쳐야 하니 **OCP 위반**이에요.

**객체는 누군가 `new`로 만들어야 해요.** 순수 Java에는 "누군가 대신 만들어 넣어 주는" 장치가 기본으로 없어서, 클라이언트가 직접 만들게 되고 원칙이 깨져요. 우리가 할 수 있는 최선은 그 `new`를 **한 곳으로 몰아넣는 것**이에요.

### 4.4 조립 책임 분리 — 사용 영역과 구성 영역

| | 사용 영역 | 구성 영역 |
|---|---|---|
| 하는 일 | 받은 객체로 **비즈니스 로직 실행** | 어떤 구현을 쓸지 **고르고 연결** |
| Spring Café | `OrderService`, `MenuPriceService` | `AppConfig` |
| 정책이 바뀌면 | 그대로 | 한 줄 수정 |
| 아는 것 | 인터페이스(`DiscountPolicy`)만 | 구현 클래스 이름까지 전부 |

구성 영역은 구현 클래스를 **전부 아는 게 정상**이에요. 그 지식이 **한 곳에만** 있다는 게 핵심이에요. 이 `AppConfig`가 바로 **작은 IoC 컨테이너**예요. 객체가 수백 개가 되면 싱글톤 관리 · 생성 순서 · 생명주기 · 부가 기능까지 손으로 챙기기 버거워지고, 그걸 자동화한 게 스프링 컨테이너예요([[02-02_IoC와_DI|02-02]]).

### 4.5 결합도와 응집도 — 설계를 재는 두 개의 자

**결합도**는 "이 모듈을 고치면 **다른 모듈**이 얼마나 따라 바뀌나", **응집도**는 "이 모듈 **안의** 코드가 같은 목적을 위해 모여 있나"예요. 목표는 **낮은 결합도 · 높은 응집도**예요.

| 단계 | `OrderService`가 할인 정책을 아는 방식 | 결합 |
|---|---|---|
| ① | `FixedDiscountPolicy policy = new FixedDiscountPolicy();` | 가장 강함 — 타입도 생성도 구체 |
| ② | `DiscountPolicy policy = new FixedDiscountPolicy();` | 타입은 추상, **생성이 구체** |
| ③ | `OrderService(DiscountPolicy policy)` + `AppConfig`가 연결 | 추상에만 결합 |
| ④ | ③ + 스프링 컨테이너가 연결 | ③과 같음. 연결을 **자동화** |

응집도의 예: 할인 정책과 그 테스트가 `discount/` 패키지에 모여 있으면 "할인 규칙은 이 폴더만 본다"가 성립해요. 할인 계산이 `order/` · `menu/` · `coupon/`에 흩어져 있으면 응집도가 낮은 거예요.

---

## 5. 🟡 코드로 보기

> 모든 예제는 `java 파일이름.java`로 바로 실행되는 **단일 파일 프로그램**이에요([[00-03_개발_환경_준비|00-03]] 1.5절). 도메인 클래스(`Grade`, `Member`, `Menu`, `Order`, `DiscountPolicy`, `FixedDiscountPolicy`, `RateDiscountPolicy`)는 [[00-04_Spring_Café_예제_도메인|00-04]]의 코드를 **같은 파일 맨 아래에** 붙여 넣었다고 가정하고 생략했어요. 출력은 JDK 21에서 실제로 실행한 결과예요.

### 5.1 캡슐화 — 재고는 메서드로만 줄어든다

```java
class Stock {
    private final String menuName;
    private int quantity;                         // ① 밖에서 직접 못 바꿈

    Stock(String menuName, int quantity) { this.menuName = menuName; this.quantity = quantity; }

    void decrease(int amount) {                   // ② 바꾸는 길은 이 메서드 하나
        if (quantity - amount < 0) {
            throw new IllegalStateException(menuName + " 재고 부족 (남은 " + quantity + "개)");
        }
        quantity -= amount;
    }
}
// new Stock("아메리카노", 2)에 decrease(2) 후 decrease(1)을 부르면:
// java.lang.IllegalStateException: 아메리카노 재고 부족 (남은 0개)
```

① 필드가 `private`이라 `stock.quantity = -5` 같은 코드는 컴파일조차 안 돼요.
② "재고는 0 미만이 될 수 없다"는 [[00-04_Spring_Café_예제_도메인|00-04]]의 규칙이 **이 메서드 한 곳**에서 지켜져요. 규칙을 지키는 책임이 데이터와 같은 클래스에 있으니 응집도도 높아요.

### 5.2 문제 재현 — 다형성을 썼는데도 가격이 어긋난다

```java
public class TwoClients {
    public static void main(String[] args) {
        Member taein = new Member("태인", Grade.VIP);
        Menu americano = new Menu("아메리카노", 4_500);

        int shown = new MenuPriceService().priceFor(taein, americano);
        int paid = new OrderService().createOrder(taein, americano).finalPrice();
        System.out.println("메뉴판: " + shown + "원 / 결제: " + paid + "원");
    }
}

class OrderService {
    private final DiscountPolicy discountPolicy = new RateDiscountPolicy();   // ① 정률로 고침

    Order createOrder(Member member, Menu menu) {
        int discount = discountPolicy.discount(member, menu.price());
        return new Order(member.name(), menu.name(), menu.price(), discount);
    }
}

class MenuPriceService {                                                      // 메뉴판에 '회원가'를 보여 줌
    private final DiscountPolicy discountPolicy = new FixedDiscountPolicy();  // ② 깜빡하고 안 고침

    int priceFor(Member member, Menu menu) {
        return menu.price() - discountPolicy.discount(member, menu.price());
    }
}
// 출력: 메뉴판: 3500원 / 결제: 4050원
```

① 사장님 요청대로 `OrderService`는 정률로 고쳤어요.
② `MenuPriceService`는 그대로예요. 두 줄 모두 `DiscountPolicy` 타입이라 **컴파일러는 아무 경고도 하지 않아요.** 정책이 클라이언트 수만큼 흩어져 있다는 것 자체가 버그의 씨앗이에요.

### 5.3 해결 — 고르는 일을 `AppConfig` 한 곳으로

```java
public class Assembled {
    public static void main(String[] args) {
        AppConfig config = new AppConfig();
        Member taein = new Member("태인", Grade.VIP);
        Menu americano = new Menu("아메리카노", 4_500);

        int shown = config.menuPriceService().priceFor(taein, americano);
        int paid = config.orderService().createOrder(taein, americano).finalPrice();
        System.out.println("메뉴판: " + shown + "원 / 결제: " + paid + "원");
    }
}

class AppConfig {                                       // 구성 영역: '무엇을 쓸지'는 여기서만
    private final DiscountPolicy discountPolicy = new RateDiscountPolicy();   // ① 교체 지점은 여기 한 곳

    OrderService orderService()         { return new OrderService(discountPolicy); }      // ②
    MenuPriceService menuPriceService() { return new MenuPriceService(discountPolicy); }
}

class OrderService {                                    // 사용 영역: '어떻게 쓸지'만
    private final DiscountPolicy discountPolicy;
    OrderService(DiscountPolicy discountPolicy) { this.discountPolicy = discountPolicy; }   // ③
    // createOrder(...)는 5.2와 같음
}

class MenuPriceService {
    private final DiscountPolicy discountPolicy;
    MenuPriceService(DiscountPolicy discountPolicy) { this.discountPolicy = discountPolicy; }
    // priceFor(...)는 5.2와 같음
}
// 출력: 메뉴판: 4050원 / 결제: 4050원
```

① 할인 정책을 **고르는 코드가 딱 한 줄**이에요. 정액으로 되돌리면 두 서비스가 함께 `3500원`으로 바뀌어요.
② 두 클라이언트에게 **같은 정책 객체**를 넣어요. 그래서 둘이 어긋날 수가 없어요.
③ 클라이언트에는 구현 클래스 이름이 **어디에도 없어요.** 받기만 해요.

이 `AppConfig`를 스프링이 대신하게 만드는 방법(`@Configuration` · `@Bean` → 컴포넌트 스캔)은 [[02-02_IoC와_DI|02-02]]의 5.3~5.4에서 바로 이어져요.

### 5.4 LSP와 테스트 — 바꿔 끼울 수 있다는 것의 양면

```java
public class Substitution {
    public static void main(String[] args) {
        Member taein = new Member("태인", Grade.VIP);
        Menu americano = new Menu("아메리카노", 4_500);

        OrderService event = new OrderService(new EventDiscountPolicy());          // ①
        System.out.println("이벤트 결제: " + event.createOrder(taein, americano).finalPrice() + "원");

        OrderService noDiscount = new OrderService((member, price) -> 0);          // ②
        System.out.println("할인 없음 결제: " + noDiscount.createOrder(taein, americano).finalPrice() + "원");
    }
}

// VIP 감사 이벤트: 5,000원 할인 쿠폰
class EventDiscountPolicy implements DiscountPolicy {
    public int discount(Member member, int price) {
        return member.grade() == Grade.VIP ? 5_000 : 0;                          // ③ 가격보다 큰 할인
    }
}
// (OrderService는 5.3과 같음)
// 출력:
// 이벤트 결제: -500원
// 할인 없음 결제: 4500원
```

① 새 정책을 **추가**했을 뿐 `OrderService`는 고치지 않았어요. OCP는 잘 지켜졌어요.
② 메서드가 하나뿐인 인터페이스라 **람다로 가짜 정책**을 즉석에서 만들어요. DIP 덕분에 테스트 상황을 쉽게 꾸며요.
③ 그런데 결제 금액이 **-500원**이에요. "할인액은 가격을 넘지 않는다"는 `OrderService`의 믿음을 새 구현이 깼어요. 컴파일은 되지만 클라이언트가 **혼란스러워진** 것 — **LSP 위반**이에요. 정책 안에서 `Math.min(5_000, price)`로 약속을 지키게 고쳐요(7장 함정 2).

> [!example] 🧪 직접 해보기
> 1. 5.3의 `AppConfig`에서 정책을 `new FixedDiscountPolicy()`로 바꿔 실행해 보세요. 두 서비스가 **함께** `3500원`이 돼요.
> 2. 5.2와 5.3의 `OrderService`를 따로 컴파일해 `javap -v OrderService | grep "= Class"`로 비교해 보세요. 5.2에만 `RateDiscountPolicy`가 보여요. 이유는 8장 🔬 1에서 풀어요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "SRP는 클래스가 메서드 하나, 기능 하나만 가져야 한다는 뜻이다"
> **왜 그렇게 생각하기 쉬울까?** 이름이 '단일 책임'이라서 '단일 기능'으로 읽혀요.
> ✅ **사실**: 기준은 기능 개수가 아니라 **바뀌는 이유**예요. 마틴은 SRP를 "같은 이유로 바뀌는 것은 모으고, 다른 이유로 바뀌는 것은 나눠라"로 다시 정리했어요. `OrderService`에 `createOrder()` · `cancelOrder()` · `findOrder()`가 함께 있어도 모두 '주문 규칙'이 바뀔 때 함께 바뀐다면 한 책임이에요. 반대로 메서드가 하나여도 그 안에 할인 계산과 영수증 서식이 섞여 있다면 SRP를 어긴 거예요.

> [!failure] ❌ 오해 2: "LSP는 상속(`extends`)할 때만 신경 쓰면 된다"
> **왜 그렇게 생각하기 쉬울까?** 교과서 예제가 대부분 '직사각형-정사각형' 같은 상속 예제라서요.
> ✅ **사실**: 인터페이스 구현도 똑같아요. 5.4의 `EventDiscountPolicy`는 `extends` 없이 `implements`만 했지만 LSP를 어겼어요. 그리고 **컴파일러는 메서드 모양(시그니처)만 검사하고 약속(동작)은 검사하지 않아요.** 그래서 LSP는 자바독에 계약을 적고, 테스트로 지켜야 해요. 리스코프와 윙의 1994년 논문도 하위 타입의 조건을 **동작(behavior)** 으로 정의해요.

> [!failure] ❌ 오해 3: "결합도는 0일수록 좋다"
> **왜 그렇게 생각하기 쉬울까?** '느슨한 결합'이 늘 칭찬받으니까요.
> ✅ **사실**: 객체는 협력해야 일을 하니 **결합이 0일 수는 없어요.** `OrderService`도 `DiscountPolicy`에는 결합돼 있어요. 목표는 **잘 바뀌지 않는 것(추상)** 에 결합하는 거예요. 지나치게 쪼개면 코드를 따라가기 어려워지고 응집도가 떨어져요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `XxxService` + `XxxServiceImpl` 쌍 남발
> **증상**: 모든 서비스가 인터페이스와 `Impl` 한 쌍이에요. 파일은 두 배인데 구현은 늘 하나라서, IDE에서 '정의로 이동'을 누르면 매번 인터페이스로 가요.
> **원인**: "SOLID를 지키려면 모든 클래스에 인터페이스가 있어야 한다"는 오해예요. 예전에는 스프링 AOP의 JDK 동적 프록시가 인터페이스를 요구했던 영향도 있어요 — 지금 Spring Boot는 기본이 클래스 기반 프록시예요([[01-04_프록시_기술|01-04]]).
> **해결**: 원칙은 **바뀔 가능성이 있는 곳**에 적용할 때 값을 해요. 구현이 하나뿐이면 클래스에 바로 의존하고(스프링은 그래도 잘 주입해요), 교체 가능성이 **실제로 생겼을 때** IntelliJ `Refactor` › `Extract Interface`로 추출해요.

> [!warning] ⚠️ 함정 2: 계약 없이 구현만 늘리기 (LSP 위반)
> **증상**: 새 할인 정책을 넣었더니 결제 금액이 음수가 되거나, 특정 등급에서 예외가 터져요.
> **원인**: `DiscountPolicy`의 **약속**("0 이상, 가격 이하")이 어디에도 적혀 있지 않아, 구현자가 몰랐어요.
> **해결**: 인터페이스 자바독에 계약을 적고, **모든 구현에 같은 테스트**를 돌리세요. 추상 테스트 클래스 하나에 계약 검사를 두고 구현마다 상속받는 **계약 테스트**가 실무에서 많이 쓰는 방법이에요([[11-01_테스트_전략|11-01]]).
> ```java
> /** 할인액을 돌려준다. 반환값은 항상 0 이상, price 이하여야 한다. */
> int discount(Member member, int price);
> ```

> [!warning] ⚠️ 함정 3: 모든 길이 통하는 '만능 서비스' (SRP 위반)
> **증상**: `OrderService`가 할인 · 재고 · 결제 · 알림 · 영수증을 다 해서, 두 사람이 동시에 고치면 늘 충돌해요.
> **원인**: "주문이랑 관련 있으니까" 계속 붙였어요. 바뀌는 이유가 다섯 개예요.
> **해결**: 바뀌는 이유별로 나눠요 — `DiscountPolicy`, `StockService`, `PaymentClient`, 알림은 이벤트로([[03-03_애플리케이션_이벤트|03-03]]). `OrderService`는 이들을 **조율**만 해요.

**베스트 프랙티스**

- **원칙보다 변경을 먼저 보세요** — "앞으로 무엇 때문에, 얼마나 자주 바뀔까?"를 묻고, 자주 바뀌는 쪽을 인터페이스 뒤로 숨겨요.
- **`new`는 구성 영역에서만** — 비즈니스 코드가 서비스 · 정책 객체를 `new`하면 옮길 신호예요. (`Order`, `Member` 같은 값 객체는 어디서 `new`해도 괜찮아요.)
- **계약은 글로, 지키는 건 테스트로** — LSP는 컴파일러가 못 잡아요.
- **상속보다 합성** — 기능 재사용이 목적이라면 부모 클래스 대신 필드로 갖고 위임해요.

---

## 8. 🔴 깊이 파기 — 내부 구현

"구체 클래스에 의존한다"는 말이 **바이트코드 수준에서 실제로 무엇인지**, 다형성 호출을 JVM이 어떻게 처리하는지, 그리고 스프링 자신은 SOLID를 어떻게 지키는지 확인해 볼게요.

> [!info]- 🔬 바이트코드로 확인 1 — '정적 의존'은 상수 풀에 박힌 클래스 이름이다 (펼치기)
> 5.2의 `OrderService`를 컴파일해 `javap -c -p`로 보면, 생성자에 이런 명령이 있어요 (JDK 21 실제 출력, 일부).
> ```text
>   OrderService();
>     Code:
>        5: new           #7     // class RateDiscountPolicy
>        8: dup
>        9: invokespecial #9     // Method RateDiscountPolicy."<init>":()V
>       12: putfield      #10    // Field discountPolicy:LDiscountPolicy;
> ```
> `new #7`은 **상수 풀(constant pool)** — 클래스 파일 안의 '참조하는 이름 목록' — 7번 항목 `class RateDiscountPolicy`를 가리켜요. 구체 클래스 이름이 **컴파일 결과물에 문자 그대로 박혀** 있어요. 이 클래스가 클래스패스에 없으면 생성자 실행 시점에 `NoClassDefFoundError`가 나요([[01-05_클래스로더와_클래스패스|01-05]]).
>
> 5.3처럼 생성자로 받도록 바꾼 `OrderService`의 상수 풀 클래스 항목은 이게 전부예요.
> ```text
>    #2 = Class   // java/lang/Object
>    #8 = Class   // OrderService
>   #14 = Class   // Menu
>   #20 = Class   // DiscountPolicy
>   #25 = Class   // Order
>   #28 = Class   // Member
> ```
> `FixedDiscountPolicy`도 `RateDiscountPolicy`도 **없어요.** [[02-02_IoC와_DI|02-02]]에서 말하는 '정적 의존관계'가 바로 이 목록이에요. DI는 이 목록에서 구현 클래스를 지우고, 연결을 실행 시점(동적 의존관계)으로 미뤄요.

> [!info]- 🔬 바이트코드로 확인 2 — 다형성 호출 `invokeinterface` (펼치기)
> 같은 `OrderService`의 `createOrder`에서 할인 정책을 부르는 줄이에요.
> ```text
>        9: invokeinterface #22,  3   // InterfaceMethod DiscountPolicy.discount:(LMember;I)I
> ```
> 호출 지점에는 **인터페이스 메서드 이름만** 있어요. 어떤 구현의 `discount`를 실행할지는 JVM이 실행 시점에 **받는 객체(receiver)의 실제 클래스**를 보고 정해요. 이게 다형성의 실체예요. 5.3 버전의 `createOrder`도 상수 풀 번호(`#19`)만 다를 뿐 명령 순서가 똑같아요 — 차이는 오직 **생성자(누가 고르느냐)** 에 있어요. 한 호출 지점에 들어오는 구현 클래스가 하나뿐이면 HotSpot JIT가 인라인할 수 있어서, 인터페이스를 거친다는 이유만으로 느려지지도 않아요.

> [!info]- 🔬 소스 코드로 확인 3 — 스프링 자신의 ISP: 거대한 구현, 작은 얼굴 (펼치기)
> 스프링 컨테이너의 실제 구현 `DefaultListableBeanFactory`(7.0.9 기준 약 2,800줄)는 바깥에 **작은 인터페이스들로 나눠서** 보여 줘요. 빈 하나 꺼내기는 `BeanFactory`, 목록 조회는 `ListableBeanFactory`, 부모 컨테이너는 `HierarchicalBeanFactory`, 외부 객체 주입은 `AutowireCapableBeanFactory` — 이들을 묶은 `ConfigurableListableBeanFactory`를 이 클래스가 구현해요. 쓰는 쪽은 필요한 얼굴만 의존해요(계층 전체는 [[02-03_BeanFactory와_ApplicationContext|02-03]]). 더 극적인 예는 이벤트예요. `AbstractApplicationContext#prepareBeanFactory()`는 컨텍스트 **자기 자신**을 여러 타입으로 주입 가능하게 등록해요.
> ```java
> beanFactory.registerResolvableDependency(BeanFactory.class, beanFactory);
> beanFactory.registerResolvableDependency(ResourceLoader.class, this);
> beanFactory.registerResolvableDependency(ApplicationEventPublisher.class, this);
> beanFactory.registerResolvableDependency(ApplicationContext.class, this);
> ```
> 그래서 `OrderService(ApplicationEventPublisher publisher)`라고 선언하면 실제로는 **`ApplicationContext` 객체 전체**가 들어오지만, `OrderService`가 볼 수 있는 건 `publishEvent(...)`뿐이에요. 같은 객체를 **역할별로 좁혀 보여 주는 것** — ISP가 실제로 동작하는 모습이에요.
>
> 📁 `spring-beans/.../factory/support/DefaultListableBeanFactory.java`, `spring-context/.../context/support/AbstractApplicationContext.java`

> [!info]- 🔬 설계 의도 — 인터페이스는 누구의 것인가 (펼치기)
> DIP의 원형에서는 **추상을 상위 모듈이 소유**해요. 주문 쪽이 "필요한 할인 계산 능력"을 정의하고 구현들이 그걸 따라오게 하면, 하위 패키지가 상위 패키지를 의존하게 되어 방향이 완전히 뒤집혀요. Spring Café는 `DiscountPolicy`를 주문 · 메뉴판 · 쿠폰이 **함께 쓰기** 때문에 어느 클라이언트에도 속하지 않는 `discount/` 패키지에 둬요([[00-04_Spring_Café_예제_도메인|00-04]]). 정답은 '누가 그 추상을 가장 안정적으로 소유하느냐'의 판단이고, [[19-03_헥사고날_클린_아키텍처|19-03]]의 포트 · 어댑터에서 다시 만나요.
>
> 반대로 **일부러 닫는** 선택도 있어요. Java 17의 `sealed` 인터페이스(JEP 409)는 구현을 정해진 몇 개로 제한해서, 결제 상태처럼 경우의 수가 고정된 모델에서 `switch`의 빠진 경우를 컴파일러가 잡게 해요. OCP는 **확장이 예상되는 축**에만 적용하는 원칙이에요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 원칙의 탄생과 언어 · 프레임워크의 변화
> | 시기 | 사건 | 의미 |
> |---|---|---|
> | 1987 | Barbara Liskov, OOPSLA '87 기조연설 "Data Abstraction and Hierarchy" | LSP의 출발점 |
> | 1988 | Bertrand Meyer, 『Object-Oriented Software Construction』 | '개방-폐쇄 원칙'이라는 용어 |
> | 1994 | Liskov · Wing 논문 (ACM TOPLAS) | 하위 타입을 **동작**으로 정의 |
> | 1996 | Robert C. Martin, C++ Report 연재 "The Open-Closed Principle", "The Dependency Inversion Principle" | OCP를 **추상 인터페이스 + 다형성**으로 재해석 |
> | 2000 | Martin, 논문 "Design Principles and Design Patterns" | 다섯 원칙의 바탕을 정리 |
> | 2004 무렵 | Michael Feathers가 **SOLID** 약어를 만듦 | 오늘의 이름 |
> | 2014 · Java 8 | 인터페이스 `default` 메서드 (예: `Iterable.forEach`, `@since 1.8`) | 인터페이스에 메서드를 **추가해도 기존 구현이 안 깨짐** — 인터페이스 자체의 OCP |
> | 2016 · Spring 4.3 | 생성자가 하나면 `@Autowired` 생략 가능 | DIP를 지킨 클래스가 **스프링 API 없이** 주입받음 ([[02-02_IoC와_DI\|02-02]]) |
> | 2021 · Java 17 | `sealed` 클래스 · 인터페이스 (JEP 409) | 확장을 **의도적으로 닫는** 도구 |
>
> 원칙은 2000년 전후에 정리됐고, **지키기 쉽게 만드는 도구**는 그 뒤에 나왔어요. 스프링 DI 컨테이너가 그 대표예요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **객체지향의 핵심 무기는 다형성** — 같은 호출, 다른 동작. 역할(인터페이스)과 구현을 나눠요.
> - **SOLID**: 바뀌는 이유로 나누고(SRP), 추가로 확장하고(OCP), 약속을 지키고(LSP), 작게 보여 주고(ISP), 추상에 의존해요(DIP).
> - **다형성만으론 부족** — `new 구현체()`가 클라이언트에 있는 한 OCP · DIP가 깨져요. 구체 이름이 바이트코드 상수 풀에 박혀요.
> - **사용 영역 / 구성 영역 분리** — 고르는 일은 한 곳(`AppConfig`)에서만. 그 한 곳을 자동화한 게 스프링 컨테이너예요.
> - 🔑 **한 문장 암기**: "**쓰는 코드는 고르지 않는다.** 고르는 코드는 한 곳에만 있다."

🔗 **연결 고리**
- 이 장이 기대는 개념: [[00-04_Spring_Café_예제_도메인|00-04 Spring Café 도메인]]
- 이 장을 기반으로 하는 개념: [[01-02_스프링_속_디자인_패턴|01-02 디자인 패턴(전략 · 템플릿)]] → [[02-02_IoC와_DI|02-02 IoC와 DI]] → [[02-07_의존성_주입_방식|02-07 주입 방식]] → [[04-01_AOP가_필요한_이유|04-01 AOP]] (SRP로 나누고 남은 '공통 관심사'를 다루는 법)

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.2의 `TwoClients`에서 손님을 `new Member("민지", Grade.BASIC)`로, 메뉴를 `new Menu("라떼", 5_000)`으로 바꾸면 출력은?

> [!success]- 정답과 해설
> **`메뉴판: 5000원 / 결제: 5000원`** 이에요. 두 정책 모두 BASIC에게는 0원을 할인해서, 버그가 있는데도 **결과가 맞아 보여요.** 흩어진 `new`가 만드는 버그는 VIP에게서만 드러나요. 테스트에 두 등급을 모두 넣어야 하는 이유예요.

**문제 2. (버그 찾기)** 새 정책을 추가했더니 주문이 가끔 터져요. 어떤 원칙을 어겼고, 어떻게 고칠까요?

```java
class NewbieDiscountPolicy implements DiscountPolicy {
    public int discount(Member member, int price) {
        if (member.grade() == Grade.VIP) {
            throw new IllegalArgumentException("VIP는 신규 할인 대상이 아님");
        }
        return 500;
    }
}
```

> [!success]- 정답과 해설
> **LSP 위반**이에요. `OrderService`는 "어떤 손님이든 할인액은 숫자로 돌아온다"고 믿는데, 이 구현은 VIP에게 예외를 던져요. "대상이 아니면 0원"으로 약속을 지켜야 해요.
> ```java
> return member.grade() == Grade.VIP ? 0 : Math.min(500, price);
> ```
> `Math.min`으로 "가격 이하" 약속까지 함께 지켰어요(7장 함정 2).

**문제 3. (설계 선택)** 아래 `OrderService`에서 SRP 관점으로 **가장 먼저** 떼어 낼 것은 무엇이고, 그 이유는?

```java
class OrderService {
    Order createOrder(Member member, Menu menu) { /* 할인 적용 후 주문 생성 */ }
    String formatReceipt(Order order) { /* 영수증 글자 배치 · 로고 · 줄바꿈 */ }
    void cancelOrder(Order order) { /* 주문 취소 규칙 */ }
}
```

> [!success]- 정답과 해설
> **`formatReceipt`** 예요. `createOrder`와 `cancelOrder`는 '주문 규칙'이 바뀔 때 함께 바뀌지만, 영수증 서식은 디자인이 바뀔 때 바뀌어요. **바뀌는 이유가 달라요.** `ReceiptFormatter`로 나누면 영수증을 고칠 때 주문 코드를 건드리지 않아요.

---

## 12. 🎤 면접 질문

> [!question]- Q. SOLID 원칙을 각각 한 문장으로 설명해 주세요.
> SRP는 바뀌는 이유가 같은 것끼리 모으고 다른 것은 나누는 원칙, OCP는 기존 코드를 고치지 않고 새 코드를 추가해 확장하는 원칙, LSP는 하위 타입으로 바꿔도 클라이언트의 기대가 깨지지 않아야 한다는 원칙, ISP는 쓰지 않는 메서드에 의존하지 않도록 인터페이스를 작게 나누는 원칙, DIP는 구체가 아니라 추상에 의존하라는 원칙입니다. 할인 정책을 `DiscountPolicy`로 두고 정액 · 정률을 바꿔 끼우는 구조가 OCP · DIP의 대표 예입니다.
>
> ↳ **꼬리 질문**: 스프링은 어떤 원칙을 돕나요? → 주로 **OCP와 DIP**입니다. 컨테이너가 구현체를 골라 생성자로 주입하므로, 구현을 바꿔도 클라이언트 코드는 바뀌지 않습니다.

> [!question]- Q. 인터페이스와 다형성을 쓰면 OCP를 지킨 것 아닌가요?
> 아닙니다. 다형성은 **바꿔 끼울 수 있는 구조**를 줄 뿐입니다. 클라이언트 안에서 `new FixedDiscountPolicy()`로 구현체를 **직접 고르면** 정책 교체 때 클라이언트를 고쳐야 하니 OCP를, 구체 클래스를 아니 DIP를 어깁니다. 고르고 연결하는 책임을 클라이언트 밖 구성 영역으로 분리해야 두 원칙이 완성됩니다.
>
> ↳ **꼬리 질문**: 구성 영역은 누가 맡나요? → 작으면 `AppConfig` 같은 조립 클래스를 직접 만들고, 커지면 생성 · 연결 · 생명주기를 자동화한 **DI 컨테이너(스프링)** 가 맡습니다.

> [!question]- Q. LSP를 위반한 예를 들어 주세요.
> 할인 정책의 약속이 "할인액은 0 이상, 가격 이하"인데, 5,000원 이벤트 구현이 4,500원 메뉴에 5,000원을 돌려주면 결제 금액이 음수가 됩니다. 컴파일은 되지만 클라이언트의 기대를 깨므로 LSP 위반입니다. 고전적인 예는 직사각형을 상속한 정사각형이 '너비만 바꾸기'를 지키지 못하는 경우입니다.
>
> ↳ **꼬리 질문**: `List.of()`로 만든 리스트에 `add()`하면 `UnsupportedOperationException`이 나는데, LSP 위반인가요? → `List` 인터페이스 자바독이 `add`를 **선택적 연산(optional operation)** 으로 정의하고 예외를 허용하므로 계약 위반은 아닙니다. 다만 쓰는 쪽이 구현을 알아야 하는 불편이 있어, 인터페이스를 더 쪼개는 대신 편의를 택한 설계 트레이드오프로 봅니다.

> [!question]- Q. 결합도와 응집도를 설명하고, DI가 이것에 어떤 영향을 주는지 말해 주세요.
> 결합도는 한 모듈이 다른 모듈을 얼마나 알고 의존하는지, 응집도는 한 모듈 안의 요소가 한 목적으로 얼마나 모여 있는지입니다. 낮은 결합도 · 높은 응집도가 목표입니다. DI는 클라이언트가 인터페이스에만 결합하게 해 결합도를 낮추고, 생성 · 연결 코드를 구성 영역으로 모아 비즈니스 클래스가 자기 책임에 집중하게 해 응집도를 높입니다.

---

## ✅ 셀프 체크

- [ ] 캡슐화 · 상속 · 다형성을 `Stock`과 `DiscountPolicy` 예로 설명할 수 있다
- [ ] SOLID 다섯 원칙을 각각 카페 예시 하나씩과 함께 말할 수 있다
- [ ] `DiscountPolicy p = new FixedDiscountPolicy();`가 왜 OCP · DIP 위반인지 코드로 보여 줄 수 있다
- [ ] 사용 영역과 구성 영역을 나눈 `AppConfig`를 직접 짤 수 있다
- [ ] 결합도 · 응집도 기준으로 두 설계 중 나은 쪽을 고르고 이유를 말할 수 있다

## 📚 참고 자료

- [Robert C. Martin — Solid Relevance (2020-10-18)](http://blog.cleancoder.com/uncle-bob/2020/10/18/Solid-Relevance.html) — 다섯 원칙의 재정리, 확인 2026-10-22
- [Wikipedia — SOLID](https://en.wikipedia.org/wiki/SOLID) · [Open–closed principle](https://en.wikipedia.org/wiki/Open%E2%80%93closed_principle) · [Liskov substitution principle](https://en.wikipedia.org/wiki/Liskov_substitution_principle) · [Dependency inversion principle](https://en.wikipedia.org/wiki/Dependency_inversion_principle) — 연도 · 출처 대조, 확인 2026-10-22
- [JEP 409: Sealed Classes](https://openjdk.org/jeps/409) — 확인 2026-10-22
- 소스 대조: `spring-framework` v7.0.9 — `BeanFactory`, `ListableBeanFactory`, `HierarchicalBeanFactory`, `AutowireCapableBeanFactory`, `ConfigurableListableBeanFactory`, `DefaultListableBeanFactory`, `ApplicationEventPublisher`, `AbstractApplicationContext#prepareBeanFactory`; JDK 21 소스 `java/lang/Iterable.java`(`forEach`, `@since 1.8`)
- 실행 확인: `StockDemo`, `TwoClients`, `Assembled`, `Substitution` (OpenJDK 21.0.12), `javap -c -p` / `javap -v` 출력

---

⬅️ 이전: [[00-04_Spring_Café_예제_도메인|00-04 ☕ Spring Café]] · 🗺 [[01-00_Java와_웹_기초_개요|파트 지도]] · ➡️ 다음: [[01-02_스프링_속_디자인_패턴|01-02 스프링 속 디자인 패턴]]
