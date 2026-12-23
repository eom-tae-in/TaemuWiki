---
id: "02-02"
title: "IoC와 DI — 제어의 역전 이해하기"
part: "02 IoC 컨테이너 — 스프링의 심장"
track: "코어"
type: chapter
level: 입문
status: 완료
animation: 완료
star: true
verified: 2026-10-22
versions: "Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/core]
---

# 02-02. IoC와 DI — 제어의 역전 이해하기

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: '제어가 역전된다'는 건 정확히 **무엇이** 누구에게서 누구에게로 넘어간다는 뜻일까?
>
> 이 장을 마치면,
> - IoC(제어의 역전)와 DI(의존성 주입)를 **비전공자에게 한 문장으로 설명할 수 있어요**
> - `new`로 직접 만든 코드와 주입받는 코드를 보고 **어느 쪽이 OCP·DIP를 지키는지 고를 수 있어요**
> - 스프링 없이 순수 Java로 DI를 구현하고, 그 일을 스프링 컨테이너에게 **넘기는 코드를 쓸 수 있어요**
> - 생성자 하나짜리 클래스가 `@Autowired` 없이도 주입되는 이유를 **소스 코드 수준에서 설명할 수 있어요**
>
> ⏱ 35분 · 난이도 🟢 입문 · ⭐ 핵심 · 선수 지식: [[01-01_객체지향과_SOLID|01-01 객체지향과 SOLID]] (몰라도 읽을 수 있어요) · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-10-22)

> **한 줄 요약**: 객체가 자기에게 필요한 객체를 **직접 만들지 않고 밖에서 받도록** 바꾸면(DI), 객체를 만들고 연결하는 **주도권이 내 코드에서 컨테이너로 넘어가요**(IoC).

🗺 **지금 어디쯤?** `스프링 코어` › `02 IoC 컨테이너` › **IoC와 DI** — 앞 장에서 스프링이 어떤 문제를 풀려고 태어났는지 봤어요. 이 장에서는 그 해법의 핵심 아이디어를 잡고, 다음 장에서는 이 일을 실제로 해 주는 **스프링 컨테이너**의 정체를 열어 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **객체** | 데이터와 기능을 묶은 프로그램 부품. `OrderService`, `FixedDiscountPolicy` 같은 것 |
| **의존(dependency)** | A가 일을 하려면 B가 꼭 필요한 관계. "주문 서비스는 할인 정책에 **의존**한다" |
| **인터페이스** | "이런 기능이 있어야 한다"는 약속만 적은 틀. 실제 동작은 구현 클래스가 채워요 |
| **구현체(구현 클래스)** | 인터페이스의 약속을 실제로 채운 클래스. `DiscountPolicy`의 구현체가 `FixedDiscountPolicy` |
| **제어(control)** | 여기서는 "**어떤 객체를, 언제 만들고, 누구와 연결할지 결정하는 권한**" |
| **컨테이너** | 객체를 대신 만들고 연결하고 관리해 주는 프로그램. 스프링에서는 `ApplicationContext` |
| **빈(Bean)** | 스프링 컨테이너가 만들고 관리하는 객체 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**는 VIP 손님에게 할인을 해 줘요. 처음 정책은 "VIP는 무조건 1,000원 할인(정액)"이었어요. 주문을 처리하는 `OrderService`는 이렇게 생겼어요.

```java
public class OrderService {
    private final DiscountPolicy discountPolicy = new FixedDiscountPolicy(); // ① 직접 고름

    public Order createOrder(Member member, Menu menu) {
        int discount = discountPolicy.discount(member, menu.price());
        return new Order(member.name(), menu.name(), menu.price(), discount);
    }
}
```

① `DiscountPolicy`라는 **인터페이스**를 썼으니 잘 만든 것 같아요. 그런데 사장님이 "다음 달부터 VIP는 **10% 할인(정률)**으로 바꿀게요"라고 하면 어떻게 될까요?

```java
    private final DiscountPolicy discountPolicy = new RateDiscountPolicy(); // OrderService를 열어서 고쳐야 함
```

할인 정책만 바뀌었는데 **주문 서비스 코드를 열어서 고쳐야** 해요. 이게 문제인 이유는 세 가지예요.

1. **바뀌지 않아야 할 코드가 바뀐다** — 주문 처리 로직은 그대로인데 파일을 수정해야 해요. 이런 클래스가 50개라면 50개를 고쳐야 해요. (OCP 위반: 확장에는 열려 있고 변경에는 닫혀 있어야 한다)
2. **인터페이스를 썼는데도 구현체에 묶여 있다** — `OrderService`는 `DiscountPolicy`(추상)뿐 아니라 `FixedDiscountPolicy`(구체)까지 알고 있어요. (DIP 위반: 추상에만 의존해야 한다)
3. **테스트가 어렵다** — "할인이 0원일 때 주문이 잘 만들어지나?"를 테스트하려 해도, `OrderService` 안에서 진짜 정책을 직접 만들어 버리니 가짜 정책으로 바꿔 끼울 방법이 없어요.

**해결 아이디어**는 단순해요. `OrderService`가 할인 정책을 **고르지 말고, 누가 골라서 넣어 주게** 하는 거예요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> **바뀌기 전**: 바리스타(`OrderService`)가 출근할 때마다 원두 공급업체(`FixedDiscountPolicy`)를 **직접** 찾아가 계약해요. 공급업체를 바꾸려면 바리스타의 업무 매뉴얼을 고쳐야 해요.
>
> **바뀐 뒤**: 바리스타는 "원두가 필요하다"고만 말해요. **매니저(컨테이너)**가 공급업체를 골라 계약하고, 바리스타 자리에 원두를 갖다 놔요(**주입**). 공급업체를 바꿔도 매니저의 메모 한 줄만 바뀌고, 바리스타는 하던 대로 커피를 내려요.
>
> 누가 공급업체를 고르는지 — 그 **결정권(제어)**이 바리스타에게서 매니저로 넘어갔어요. 이게 **제어의 역전**이에요.
>
> **비유와 실제가 다른 점**: 진짜 매니저는 직원에게 물어보고 고르지만, 스프링 컨테이너는 직원(객체)의 **생성자 모양(필요한 타입)**을 보고 **기계적으로** 맞는 빈을 찾아 넣어요. 그리고 컨테이너는 직원 자체도 직접 '고용(생성)'해요.

---

## 4. 🟢 핵심 개념과 동작 원리

![[02-02-ioc-di.svg]]

그림의 순서를 따라가 볼게요.

1. **직접 만들기** — `OrderService`가 `new FixedDiscountPolicy()`로 할인 정책을 직접 만들어요. 어떤 객체를 쓸지 결정하는 권한이 **내 코드 안**에 있어요.
2. **정책 교체의 고통** — 정률 할인으로 바꾸려면 `OrderService` 코드를 열어 `new RateDiscountPolicy()`로 고쳐야 해요.
3. **컨테이너가 생성** — 이번엔 스프링 컨테이너가 할인 정책 객체를 만들어요.
4. **생성자로 주입** — 만든 객체를 `OrderService`의 생성자에 넣어 줘요. 이게 **의존성 주입(DI)**이에요.
5. **교체는 설정만** — 정책을 바꿀 땐 컨테이너 설정 한 줄만 바꿔요. `OrderService`는 한 글자도 바뀌지 않아요. 객체 생성·연결의 주도권이 컨테이너로 넘어갔어요 — **제어의 역전(IoC)**.

### 4.1 IoC — 제어의 역전 (Inversion of Control)

보통 프로그램은 **내 코드가 흐름의 주인**이에요. 필요한 객체를 내가 만들고, 내가 메서드를 호출하죠. **IoC**는 이 주인을 바꾸는 설계 원칙이에요. **프레임워크가 흐름의 주인**이 되고, 내 코드는 프레임워크가 **불러 주는 부품**이 돼요.

이걸 **할리우드 원칙**이라고도 불러요. "우리한테 연락하지 마세요, 우리가 연락할게요(Don't call us, we'll call you)."

IoC는 객체 생성에만 쓰이는 말이 아니에요. 여러분이 이미 본 예도 IoC예요.

| 상황 | 흐름의 주인 | 내 코드의 역할 |
|---|---|---|
| 서블릿 | 톰캣이 `service()`를 호출 | 요청이 오면 불릴 메서드를 구현 |
| 스프링 MVC 컨트롤러 | `DispatcherServlet`이 메서드를 호출 | `@GetMapping` 메서드를 구현 |
| JUnit 테스트 | JUnit이 `@Test` 메서드를 호출 | 테스트 메서드를 구현 |
| **스프링 IoC 컨테이너** | 컨테이너가 **객체를 만들고 연결** | 필요한 의존성을 생성자에 **선언** |

> [!info]- 💡 잠깐, 라이브러리와 프레임워크는 뭐가 달라요?
> 둘 다 남이 만든 코드지만, **누가 누구를 부르느냐**가 달라요.
> - **라이브러리**: 내 코드가 라이브러리를 불러요. `Math.max(a, b)`, `LocalDate.now()`. 주도권은 나에게 있어요.
> - **프레임워크**: 프레임워크가 내 코드를 불러요. 나는 정해진 자리에 코드를 끼워 넣을 뿐이에요.
>
> 그래서 "IoC가 있으면 프레임워크, 없으면 라이브러리"라고 구분하기도 해요. 스프링은 프레임워크예요.

### 4.2 DI — 의존성 주입 (Dependency Injection)

**DI**는 IoC를 **객체 의존관계에 적용하는 구체적인 방법**이에요. 객체가 필요한 의존 객체를 스스로 만들거나 찾지 않고, **외부(제3자)가 넣어 주는 것**이에요.

DI가 성립하려면 세 가지가 필요해요.

1. **클라이언트는 필요한 것을 '선언'만 한다** — `OrderService`는 생성자에 "`DiscountPolicy`가 필요해요"라고 적을 뿐이에요. 선언한 타입이 인터페이스면 무엇이든 끼울 수 있어 교체가 자유로워져요.
2. **실제로 쓸 객체는 실행 시점에 결정된다** — `OrderService` 코드에는 `FixedDiscountPolicy`라는 이름이 없어요.
3. **제3자가 둘을 연결해 준다** — 그 제3자를 **DI 컨테이너**(또는 IoC 컨테이너)라고 불러요.

주입 방법은 생성자 주입, 세터 주입, 필드 주입이 있어요. 지금은 **생성자 주입**만 기억하세요. 셋의 차이는 [[02-07_의존성_주입_방식|02-07 의존성 주입 방식]]에서 다뤄요.

### 4.3 두 가지 의존관계: 코드에 적힌 것 vs 실행 중의 것

DI를 이해하는 결정적인 열쇠예요. 의존관계는 두 층으로 나눠 봐야 해요.

| 구분 | 언제 정해지나 | 어떻게 보나 | `OrderService`의 경우 |
|---|---|---|---|
| **정적 의존관계** | 코드를 쓸 때 | `import`, 클래스 다이어그램 | `DiscountPolicy` (인터페이스)만 |
| **동적 의존관계** | 프로그램이 실행될 때 | 실제로 연결된 객체 | `FixedDiscountPolicy` 인스턴스 또는 `RateDiscountPolicy` 인스턴스 |

DI의 핵심은 **정적 의존관계는 그대로 두고, 동적 의존관계만 바꾸는 것**이에요. 코드(정적)를 한 글자도 안 고치고, 실행 시점의 연결(동적)만 바꿔 정책을 교체하는 거죠.

---

## 5. 🟡 코드로 보기

> 아래 예제는 같은 패키지 안에 있다고 가정하고 `package`·`import`는 생략했어요. 출력은 `// 출력:` 주석에 적었어요.

### 5.1 공통 도메인 — ☕ Spring Café

```java
// 등급: 일반 / VIP
public enum Grade { BASIC, VIP }

public record Member(String name, Grade grade) {}
public record Menu(String name, int price) {}

public record Order(String memberName, String menuName, int price, int discount) {
    public int finalPrice() { return price - discount; }
}

// 할인 정책 '역할' — 인터페이스
public interface DiscountPolicy {
    int discount(Member member, int price);
}

// 할인 정책 '구현' 1 — VIP 정액 1,000원
public class FixedDiscountPolicy implements DiscountPolicy {
    @Override
    public int discount(Member member, int price) {
        return member.grade() == Grade.VIP ? 1_000 : 0;
    }
}

// 할인 정책 '구현' 2 — VIP 정률 10%
public class RateDiscountPolicy implements DiscountPolicy {
    @Override
    public int discount(Member member, int price) {
        return member.grade() == Grade.VIP ? price * 10 / 100 : 0;
    }
}
```

### 5.2 1단계 — 스프링 없이 DI 하기 (순수 Java)

DI는 **스프링이 없어도 할 수 있어요.** 생성자로 받으면 그게 DI예요.

```java
public class OrderService {
    private final DiscountPolicy discountPolicy;           // ① 인터페이스에만 의존

    public OrderService(DiscountPolicy discountPolicy) {   // ② 밖에서 받는다 = 주입
        this.discountPolicy = discountPolicy;
    }

    public Order createOrder(Member member, Menu menu) {
        int discount = discountPolicy.discount(member, menu.price());
        return new Order(member.name(), menu.name(), menu.price(), discount);
    }
}

// 조립 담당 — '누구를 누구와 연결할지'는 여기서만 결정한다
public class AppConfig {
    public DiscountPolicy discountPolicy() {
        return new FixedDiscountPolicy();                   // ③ 정책 교체는 이 한 줄만
    }
    public OrderService orderService() {
        return new OrderService(discountPolicy());          // ④ 생성자로 연결
    }
}

public class CafeApp {
    public static void main(String[] args) {
        OrderService orderService = new AppConfig().orderService();
        Order order = orderService.createOrder(new Member("태인", Grade.VIP), new Menu("아메리카노", 4_500));
        System.out.println(order.discount() + " / " + order.finalPrice());
        // 출력: 1000 / 3500
    }
}
```

① `OrderService`에는 이제 `FixedDiscountPolicy`라는 이름이 **어디에도** 없어요.
② 필요한 것을 생성자 파라미터로 **선언**만 해요.
③ 정률로 바꾸려면 `AppConfig`의 이 줄만 `new RateDiscountPolicy()`로 바꾸면 돼요. 출력은 `450 / 4050`이 돼요.
④ 객체를 **만들고 연결하는 책임**이 `OrderService`에서 `AppConfig`로 옮겨 갔어요. 이미 작은 IoC 컨테이너를 만든 셈이에요.

### 5.3 2단계 — 그 일을 스프링 컨테이너에게 맡기기

`AppConfig`가 하던 일을 스프링이 하게 해 볼게요. 바뀌는 건 애노테이션 몇 개뿐이에요.

```java
@Configuration                                  // ① "이 클래스는 조립 설정이에요"
public class AppConfig {
    @Bean                                       // ② 이 메서드가 반환하는 객체를 빈으로 등록
    public DiscountPolicy discountPolicy() {
        return new FixedDiscountPolicy();
    }

    @Bean
    public OrderService orderService() {
        return new OrderService(discountPolicy());
    }
}

public class CafeApp {
    public static void main(String[] args) {
        // ③ 스프링 컨테이너 생성 — 설정을 읽고 빈을 만들어 연결까지 끝낸다
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            OrderService orderService = context.getBean(OrderService.class);  // ④ 꺼내 쓰기
            Order order = orderService.createOrder(new Member("태인", Grade.VIP), new Menu("아메리카노", 4_500));
            System.out.println(order.discount() + " / " + order.finalPrice());
            // 출력: 1000 / 3500
        }
    }
}
```

① `@Configuration`은 이 클래스가 빈 설정 정보라고 알려요.
② `@Bean` 메서드의 반환 객체가 컨테이너에 **빈**으로 등록돼요. 빈 이름은 기본적으로 메서드 이름(`discountPolicy`, `orderService`)이에요.
③ `AnnotationConfigApplicationContext`가 **스프링 컨테이너**예요. 생성되는 순간 설정을 읽고, 빈을 만들고, 연결까지 끝내요. `try`로 감싸면 끝날 때 컨테이너가 깔끔하게 닫혀요.
④ `getBean`으로 완성된 객체를 꺼내요. 실무에서는 이렇게 직접 꺼낼 일이 거의 없어요(아래 5.4).

> [!info]- 💡 잠깐, `orderService()` 안에서 `discountPolicy()`를 부르면 객체가 두 번 생기지 않나요?
> 좋은 질문이에요. 순수 Java라면 부를 때마다 새 객체가 생겨요. 하지만 `@Configuration` 클래스는 스프링이 **CGLIB로 감싼 프록시**로 바꿔 두기 때문에, 두 번째 호출부터는 컨테이너에 이미 있는 빈을 돌려줘요. 자세히: [[02-05_Configuration과_CGLIB|02-05 @Configuration의 비밀]]

### 5.4 3단계 — 실무 모습: 컴포넌트 스캔 + 생성자 주입 (Spring Boot)

실무에서는 `@Bean`을 일일이 쓰지 않고, 클래스에 `@Component` 계열 애노테이션을 붙여 **자동으로 등록**해요.

```java
@Component                                  // ① 빈으로 자동 등록
public class RateDiscountPolicy implements DiscountPolicy { /* 5.1과 동일 */ }

@Service                                    // ② @Component의 한 종류 (서비스 계층 표시)
public class OrderService {
    private final DiscountPolicy discountPolicy;

    public OrderService(DiscountPolicy discountPolicy) {   // ③ @Autowired 없이도 주입된다
        this.discountPolicy = discountPolicy;
    }
    // createOrder(...) 동일
}

@SpringBootApplication                      // ④ 스캔 + 자동 구성 + 설정
public class CafeApplication {
    public static void main(String[] args) {
        SpringApplication.run(CafeApplication.class, args);
    }
}
```

① 스프링이 패키지를 훑어(**컴포넌트 스캔**) `@Component`가 붙은 클래스를 찾아 빈으로 만들어요. 자세히: [[02-06_컴포넌트_스캔|02-06 컴포넌트 스캔]]
② `@Service`는 `@Component`를 품은 애노테이션이라 똑같이 등록돼요.
③ **생성자가 하나뿐이면 `@Autowired`를 생략**해도 그 생성자로 주입해요. 이유는 8장(🔴)에서 소스로 확인해요.
④ Spring Boot에서는 이 한 줄로 컨테이너 생성까지 끝나요. 자세히: [[05-04_SpringBootApplication_해부|05-04 @SpringBootApplication 해부]]

> [!example] 🧪 직접 해보기
> 1. [start.spring.io](https://start.spring.io)에서 Java 25 · Spring Boot 4.1 · 의존성 없이 프로젝트를 만들어요.
> 2. 5.1의 도메인과 5.4의 코드를 넣고, `CafeApplication`에 아래 빈을 추가해 실행 결과를 확인해요.
> ```java
> @Bean
> ApplicationRunner demo(OrderService orderService) {
>     return args -> System.out.println(
>         orderService.createOrder(new Member("태인", Grade.VIP), new Menu("아메리카노", 4_500)).finalPrice());
> }
> // 출력: 4050   (RateDiscountPolicy만 @Component이므로)
> ```
> 3. `RateDiscountPolicy`의 `@Component`를 지우고 `FixedDiscountPolicy`에 붙여 다시 실행해 보세요. `OrderService`는 그대로인데 결과가 `3500`으로 바뀌어요.
> 4. 두 클래스 **모두에** `@Component`를 붙이면? 시작이 실패해요. 왜 그런지, 어떻게 고치는지는 [[02-08_주입_대상_결정_규칙|02-08]]의 주제예요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "IoC와 DI는 같은 말이다"
> **왜 그렇게 생각하기 쉬울까?** 스프링 문서와 책에서 'IoC 컨테이너'와 'DI 컨테이너'를 섞어 쓰기 때문이에요.
> ✅ **사실**: **IoC는 넓은 원칙**(흐름의 주도권을 프레임워크에 넘긴다)이고, **DI는 그 원칙을 '의존 객체 연결'에 적용한 한 가지 방법**이에요. 서블릿의 `service()` 호출, JUnit의 `@Test` 실행도 IoC지만 DI는 아니에요. 마틴 파울러가 2004년 글에서 "IoC라는 말은 너무 넓으니, 이 패턴은 **Dependency Injection**이라고 부르자"고 제안한 것이 DI라는 이름의 시작이에요.

> [!failure] ❌ 오해 2: "DI를 하려면 스프링 같은 프레임워크가 꼭 필요하다"
> **왜 그렇게 생각하기 쉬울까?** 스프링을 배우면서 DI를 처음 접하니까요.
> ✅ **사실**: 5.2처럼 **생성자로 받기만 하면 DI**예요. 스프링은 DI를 '가능하게' 하는 게 아니라, 수백 개 객체의 조립·생명주기·부가 기능(AOP)을 **자동화**해 주는 도구예요.

> [!failure] ❌ 오해 3: "`@Autowired`를 붙여야만 주입된다"
> **왜 그렇게 생각하기 쉬울까?** 옛날 예제 코드에는 생성자마다 `@Autowired`가 붙어 있었어요.
> ✅ **사실**: 클래스에 **생성자가 하나뿐이면** 애노테이션이 없어도 그 생성자를 써요(Spring 4.3부터). `@Autowired` 자바독에도 "If a class only declares a single constructor to begin with, it will always be used, even if not annotated."라고 적혀 있어요.

> [!failure] ❌ 오해 4: "인터페이스만 쓰면 DIP를 지킨 것이다"
> **왜 그렇게 생각하기 쉬울까?** 변수 타입이 인터페이스(`DiscountPolicy policy`)라서요.
> ✅ **사실**: `= new FixedDiscountPolicy()`처럼 **구현체를 직접 고르는 순간** 그 클래스는 구현체에도 의존해요(2장의 첫 코드). 타입만이 아니라 **'누가 고르느냐'**까지 밖으로 빼야 DIP가 완성돼요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `new`로 만든 객체에는 아무것도 주입되지 않는다
> **증상**: 컨트롤러에서 `new OrderService(...)`나 `new SomeService()`로 직접 만들었더니, 그 안의 다른 의존성이 `null`이라 `NullPointerException`.
> **원인**: 주입은 **컨테이너가 만든 빈**에만 일어나요. `new`로 만든 객체는 컨테이너가 모르는 객체예요.
> **해결**: 직접 만들지 말고 생성자로 **주입받으세요**. 스프링 애플리케이션 안에서 서비스·리포지토리를 `new` 하는 코드는 대부분 설계 실수예요.

> [!warning] ⚠️ 함정 2: `getBean()`을 여기저기서 부르기 (Service Locator화)
> **증상**: 비즈니스 코드 곳곳에서 `context.getBean(...)`으로 필요한 객체를 꺼내요.
> **원인**: 이건 "필요한 걸 **내가 찾아가는**" 방식이라 IoC를 거꾸로 되돌린 거예요. 어떤 의존성이 필요한지 생성자만 봐서는 알 수 없고, 테스트할 때 컨테이너 없이는 객체를 만들 수 없어요.
> **해결**: 의존성은 **생성자 파라미터로 드러내세요**. `getBean`은 `main` 같은 진입점이나 프레임워크 코드에서만 써요.

**베스트 프랙티스**

- **역할(인터페이스)과 구현을 나누되, 필요할 때만** — 구현체가 하나뿐이고 바뀔 가능성이 낮다면 처음부터 인터페이스를 만들 필요는 없어요. 클래스에 바로 의존해도 스프링은 잘 주입해 줘요. 교체·테스트 필요가 생기면 그때 인터페이스를 추출해요.
- **필드는 `final` + 생성자 주입** — 한 번 정해진 의존성이 바뀌지 않고, 빠뜨리면 컴파일 단계에서 드러나요. 근거는 [[02-07_의존성_주입_방식|02-07]]에서.
- **생성자 파라미터가 5~6개를 넘어가면 신호** — 그 클래스가 너무 많은 일을 하고 있을 가능성이 커요. DI는 이런 '설계 냄새'를 드러내 주는 장점도 있어요.

---

## 8. 🔴 깊이 파기 — 내부 구현

5.3의 `new AnnotationConfigApplicationContext(AppConfig.class)` 한 줄, 그리고 5.4의 "생성자가 하나면 `@Autowired`가 없어도 된다"가 실제로 어떻게 돌아가는지 **Spring Framework 7.0.9 소스**로 따라가 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — 컨테이너가 만들어지는 순간 (펼치기)
> `AnnotationConfigApplicationContext`의 생성자는 단 세 줄이에요.
> ```java
> public AnnotationConfigApplicationContext(Class<?>... componentClasses) {
>     this();                     // 리더·스캐너 준비 (애노테이션 처리용 내부 빈 등록)
>     register(componentClasses); // AppConfig를 '설계도(BeanDefinition)'로 등록
>     refresh();                  // 설계도를 읽어 실제 빈을 만들고 연결
> }
> ```
> 핵심은 `refresh()`예요. 이 메서드의 여러 단계 중 거의 끝에서 `finishBeanFactoryInitialization()`이 `beanFactory.preInstantiateSingletons()`를 호출하고, 여기서 **모든 싱글톤 빈이 미리 생성**돼요. 그래서 `getBean`을 부르기 전에 이미 객체가 다 만들어져 있어요. refresh의 전 단계는 [[02-16_refresh_완전_해부|02-16]]에서 해부해요.
>
> 📁 `spring-context/.../annotation/AnnotationConfigApplicationContext.java`, `.../support/AbstractApplicationContext.java`

> [!info]- 🔬 소스 코드로 확인 2 — 생성자 주입은 어디서 일어날까 (펼치기)
> `OrderService` 빈 하나가 만들어지는 경로예요 (`@Component` 스캔으로 등록된 경우).
>
> 1. `DefaultListableBeanFactory#preInstantiateSingletons()` → `getBean("orderService")`
> 2. `AbstractAutowireCapableBeanFactory#createBean()` → `doCreateBean()` → **`createBeanInstance()`**
> 3. `createBeanInstance()`가 **`determineConstructorsFromBeanPostProcessors()`**로 "어느 생성자를 쓸까?"를 빈 후처리기에게 물어봐요.
> 4. 대답하는 건 `AutowiredAnnotationBeanPostProcessor#determineCandidateConstructors()`예요. 여기에 이런 조건이 있어요.
>    ```java
>    else if (rawCandidates.length == 1 && rawCandidates[0].getParameterCount() > 0) {
>        candidateConstructors = new Constructor<?>[] {rawCandidates[0]};
>    }
>    ```
>    **"생성자가 딱 하나이고 파라미터가 있으면, 그게 후보다."** — `@Autowired` 없이도 주입되는 이유가 바로 이 줄이에요.
> 5. 후보가 정해지면 `autowireConstructor()` → `ConstructorResolver#autowireConstructor()` → `createArgumentArray()`가 파라미터마다 `resolveAutowiredArgument()`를 호출해요.
> 6. 결국 `DefaultListableBeanFactory#resolveDependency()` → `doResolveDependency()`가 **`DiscountPolicy` 타입의 빈을 찾고**, 아직 안 만들어졌으면 그 빈부터 `getBean()`으로 먼저 만들어요. (의존 대상이 먼저 생성되는 이유)
> 7. 인자가 다 모이면 `BeanUtils.instantiateClass(ctor, args)`가 리플렉션으로 `new OrderService(policy)`를 실행해요.
>
> 같은 타입 후보가 여러 개일 때 고르는 규칙(`@Primary`, `@Qualifier` …)은 6번 `doResolveDependency()` 안의 이야기이고, [[02-08_주입_대상_결정_규칙|02-08]]에서 이어서 봐요.
>
> 📁 `spring-beans/.../support/AbstractAutowireCapableBeanFactory.java`, `.../support/ConstructorResolver.java`, `.../support/DefaultListableBeanFactory.java`, `.../annotation/AutowiredAnnotationBeanPostProcessor.java`

> [!info]- 🔬 설계 의도 — 왜 스프링은 '생성자를 보고' 주입할까 (펼치기)
> - **비침투성(non-invasive)**: `OrderService`는 스프링 API를 하나도 import하지 않아요(5.4에서 `@Service`조차 빼고 `@Bean`으로 등록할 수 있어요). 스프링을 걷어내도 순수 Java로 그대로 쓸 수 있고, 테스트에서는 `new OrderService(new FakePolicy())`로 바로 만들 수 있어요.
> - **의존성이 타입 시그니처에 드러남**: 생성자만 보면 이 객체가 무엇을 필요로 하는지 다 보여요. 컨테이너는 그 '선언'을 읽어 기계적으로 맞춰 줄 뿐이에요.
> - **리플렉션 비용은 시작 시점에 한 번**: 생성자 후보는 `candidateConstructorsCache`에 캐시돼요. 그리고 AOT(사전 컴파일) 모드에서는 이 판단 자체를 빌드 시점에 코드로 바꿔 버려요 ([[16-07_AOT와_네이티브_이미지|16-07]]).

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | 2002 | Rod Johnson, 『Expert One-on-One J2EE Design and Development』 | 책 예제 코드(interface21)가 스프링의 씨앗 |
> | 2004.01 | Martin Fowler, "Inversion of Control Containers and the Dependency Injection pattern" | **DI**라는 이름이 자리 잡음 |
> | 2004.03 | Spring 1.0 | XML `<bean>`과 `<property>`(세터 주입) 중심 |
> | 2007 | Spring 2.5 | `@Autowired`, `@Component` 스캔 — 애노테이션 시대 |
> | 2009 | Spring 3.0 | `@Configuration` + `@Bean` (Java Config) |
> | 2016 | Spring 4.3 | **생성자가 하나면 `@Autowired` 생략 가능** |
> | 2017 | Spring 5.0 | 함수형 빈 등록(`registerBean`) |
> | 2025 | Spring 7.0 | `BeanRegistrar`로 프로그래매틱 다중 빈 등록 ([[02-04_빈_등록_방법_총정리\|02-04]]) |
>
> 흐름을 보면 스프링은 **"설정은 점점 줄이고, 코드는 점점 순수하게"** 방향으로 진화해 왔어요. 초기에는 세터 주입이 권장됐지만, 지금 스프링 팀은 필수 의존성에 **생성자 주입**을 권장해요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **의존**: A가 일하려면 B가 필요한 관계. 문제는 A가 B를 **직접 고를 때** 생겨요(OCP·DIP 위반, 테스트 불가).
> - **DI**: 필요한 객체를 **밖에서 받는** 것. 생성자로 받으면 스프링 없이도 DI예요.
> - **IoC**: 객체를 만들고 연결하는 **주도권**이 내 코드 → 컨테이너로 넘어간 것. 더 넓게는 '프레임워크가 내 코드를 부르는' 모든 구조.
> - **스프링 컨테이너**: 설계도(설정)를 읽고, 빈을 만들고, 생성자를 보고 연결해 주는 자동 조립기.
> - 🔑 **한 문장 암기**: "**고르지 말고 받아라.** 고르는 건 컨테이너가 한다."

🔗 **연결 고리**
- 이 장이 기대는 개념: [[01-01_객체지향과_SOLID|01-01 SOLID(OCP·DIP)]], [[01-03_애노테이션과_리플렉션|01-03 리플렉션]]
- 이 장을 기반으로 하는 개념: [[02-03_BeanFactory와_ApplicationContext|02-03 컨테이너의 정체]] → [[02-07_의존성_주입_방식|02-07 주입 방식]] → [[02-08_주입_대상_결정_규칙|02-08 후보가 여럿일 때]] → [[04-01_AOP가_필요한_이유|04-01 AOP]] (DI가 있어야 프록시를 끼워 넣을 수 있어요)

---

## 11. 🏋️ 연습 문제

**문제 1. (설계 판단)** 아래 두 코드 중 '정률 할인으로 교체'할 때 `OrderService` 파일을 **고치지 않아도 되는** 것은? 그 이유를 '정적 의존관계' 용어로 설명해 보세요.

```java
// (A)
public class OrderService {
    private final DiscountPolicy policy = new FixedDiscountPolicy();
}
// (B)
public class OrderService {
    private final DiscountPolicy policy;
    public OrderService(DiscountPolicy policy) { this.policy = policy; }
}
```

> [!success]- 정답과 해설
> **(B)** 예요. (A)는 정적 의존관계(코드에 적힌 의존)에 `FixedDiscountPolicy`라는 **구현체 이름**이 들어 있어서, 교체하려면 코드를 고쳐야 해요. (B)의 정적 의존관계는 `DiscountPolicy` 인터페이스뿐이고, 어떤 구현체가 연결될지는 **동적 의존관계**(실행 시점)로 밀려나 있어서 조립 쪽만 바꾸면 돼요.

**문제 2. (출력 예측)** 5.3의 `AppConfig`에서 `discountPolicy()`가 `new RateDiscountPolicy()`를 반환하도록 바꾸고, 일반 등급 손님 `new Member("민지", Grade.BASIC)`가 4,500원 메뉴를 주문했어요. 출력 `order.discount() + " / " + order.finalPrice()`는?

> [!success]- 정답과 해설
> **`0 / 4500`** 이에요. 두 정책 모두 VIP에게만 할인해요. 정책이 바뀌어도 '누구에게 할인하느냐'는 정책 클래스 안의 규칙이 정하고, `OrderService`는 그 결과만 받아 써요 — 이게 역할과 구현을 나눈 효과예요.

**문제 3. (버그 찾기)** 아래 컨트롤러는 `/orders` 호출 때 `NullPointerException`이 나요. 원인과 고친 코드를 말해 보세요.

```java
@RestController
public class OrderController {
    @PostMapping("/orders")
    public Order order() {
        OrderService orderService = new OrderService(null);
        return orderService.createOrder(new Member("태인", Grade.VIP), new Menu("라떼", 5_000));
    }
}
```

> [!success]- 정답과 해설
> `OrderService`를 **직접 `new`** 했고 할인 정책으로 `null`을 넣었어요. 컨테이너가 만든 빈이 아니니 주입도 일어나지 않아요(7장 함정 1). 컨트롤러가 `OrderService`를 **생성자로 주입받아야** 해요.
> ```java
> @RestController
> public class OrderController {
>     private final OrderService orderService;
>     public OrderController(OrderService orderService) { this.orderService = orderService; }
>
>     @PostMapping("/orders")
>     public Order order() {
>         return orderService.createOrder(new Member("태인", Grade.VIP), new Menu("라떼", 5_000));
>     }
> }
> ```

---

## 12. 🎤 면접 질문

> [!question]- Q. IoC(제어의 역전)란 무엇인가요?
> 프로그램의 제어 흐름 — 특히 **객체를 생성하고 연결하고 호출하는 주도권** — 을 개발자 코드가 아닌 프레임워크나 컨테이너가 갖는 설계 원칙입니다. 스프링에서는 개발자가 `new`로 의존 객체를 만들지 않고, 컨테이너가 빈을 생성·연결·관리하며 필요한 시점에 개발자 코드를 호출합니다. 예를 들어 `OrderService`가 할인 정책을 직접 고르지 않고 컨테이너가 골라 넣어 주면, 정책 교체 시 `OrderService`를 고칠 필요가 없습니다.
>
> ↳ **꼬리 질문**: 라이브러리와 프레임워크의 차이를 IoC로 설명해 보세요. → 라이브러리는 내 코드가 호출하고(주도권이 나에게), 프레임워크는 프레임워크가 내 코드를 호출합니다(주도권이 프레임워크에).

> [!question]- Q. DI(의존성 주입)란 무엇이고, IoC와는 어떤 관계인가요?
> 객체가 필요한 의존 객체를 스스로 만들거나 찾지 않고 **외부에서 생성자·세터·필드를 통해 전달받는 것**입니다. IoC는 '주도권을 넘긴다'는 넓은 원칙이고, DI는 그 원칙을 **의존관계 연결**에 적용한 구체적 구현 방법입니다. 그 결과 클라이언트는 인터페이스에만 의존하게 되어 OCP·DIP를 지킬 수 있고, 테스트에서 가짜 구현을 쉽게 넣을 수 있습니다.
>
> ↳ **꼬리 질문**: DI를 하려면 스프링이 꼭 필요한가요? → 아닙니다. 생성자로 받기만 해도 DI입니다. 스프링은 대규모 조립과 생명주기, AOP 적용을 자동화해 줍니다.

> [!question]- Q. 정적 의존관계와 동적 의존관계의 차이는요?
> 정적 의존관계는 코드(import, 클래스 다이어그램)만 보고 알 수 있는 의존이고, 동적 의존관계는 실행 시점에 실제로 연결되는 객체 인스턴스 간의 관계입니다. DI는 정적 의존관계(인터페이스)를 그대로 둔 채 동적 의존관계만 바꿀 수 있게 해 줍니다.

> [!question]- Q. 스프링은 `@Autowired`가 없는 생성자에 어떻게 주입하나요?
> 클래스에 생성자가 하나뿐이면 스프링 4.3부터 그 생성자를 자동으로 주입 대상으로 사용합니다. 내부적으로는 빈 생성 시 `AutowiredAnnotationBeanPostProcessor`가 후보 생성자를 결정하는데, 생성자가 하나이고 파라미터가 있으면 그것을 후보로 반환하고, 각 파라미터는 `DefaultListableBeanFactory#resolveDependency`로 타입에 맞는 빈을 찾아 채웁니다.
>
> ↳ **꼬리 질문**: 생성자가 두 개라면? → 하나에 `@Autowired`를 붙여 지정해야 하고, 아무것도 없으면 기본 생성자를 씁니다. 기본 생성자도 없으면 빈 생성이 실패합니다.

---

## ✅ 셀프 체크

- [ ] IoC와 DI를 비전공자에게 카페 비유로 설명할 수 있다
- [ ] `new`로 구현체를 고르는 코드가 왜 OCP·DIP 위반인지 말할 수 있다
- [ ] 스프링 없이 생성자 + `AppConfig`로 DI를 구현할 수 있다
- [ ] 같은 일을 `@Configuration`/`@Bean`과 컴포넌트 스캔으로 스프링에 맡길 수 있다
- [ ] 생성자 하나짜리 클래스에 `@Autowired`가 필요 없는 이유를 소스 근거로 말할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Introduction to the Spring IoC Container and Beans](https://docs.spring.io/spring-framework/reference/core/beans/introduction.html) — 확인 2026-10-22
- [Spring Framework Reference — Dependency Injection](https://docs.spring.io/spring-framework/reference/core/beans/dependencies/factory-collaborators.html) — 확인 2026-10-22
- [Martin Fowler — Inversion of Control Containers and the Dependency Injection pattern (2004)](https://martinfowler.com/articles/injection.html)
- 소스 대조: `spring-framework` v7.0.9 — `AnnotationConfigApplicationContext`, `AbstractApplicationContext#refresh`, `AbstractAutowireCapableBeanFactory#createBeanInstance`, `AutowiredAnnotationBeanPostProcessor#determineCandidateConstructors`, `ConstructorResolver`, `DefaultListableBeanFactory#resolveDependency`, `@Autowired` 자바독

---

⬅️ 이전: [[02-01_스프링의_탄생과_철학|02-01 스프링의 탄생과 철학]] · 🗺 [[02-00_IoC_컨테이너_개요|파트 지도]] · ➡️ 다음: [[02-03_BeanFactory와_ApplicationContext|02-03 BeanFactory와 ApplicationContext]]
