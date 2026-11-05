---
id: "02-03"
title: "BeanFactory와 ApplicationContext"
part: "02 IoC 컨테이너 — 스프링의 심장"
track: "코어"
type: chapter
level: 실무
status: 완료
animation: 없음
star: true
verified: 2026-10-22
versions: "Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/core]
---

# 02-03. BeanFactory와 ApplicationContext

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 스프링 컨테이너의 실체는 어떤 인터페이스와 클래스일까?
>
> 이 장을 마치면,
> - `BeanFactory`와 `ApplicationContext`의 차이를 **기능표와 코드로 설명할 수 있어요**
> - `BeanFactory` → `ApplicationContext` → `GenericApplicationContext` → `DefaultListableBeanFactory`로 이어지는 **인터페이스·클래스 지도를 그릴 수 있어요**
> - `getBean` · `getBeanProvider` · `getBeansOfType`을 **상황에 맞게 고르고**, 각 예외의 원인을 **읽을 수 있어요**
> - 컨테이너가 싱글톤을 보장하는 방식(**싱글톤 레지스트리**)을 소스 수준에서 **설명할 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · ⭐ 핵심 · 선수 지식: [[02-02_IoC와_DI|02-02 IoC와 DI]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-10-22)

> **한 줄 요약**: `BeanFactory`는 **빈을 만들고 꺼내 주는 최소 계약**이고, `ApplicationContext`는 그 위에 **메시지·이벤트·환경·리소스·생명주기**를 더한 '완전한 컨테이너'예요. 실제 빈 저장소는 둘 다 **`DefaultListableBeanFactory`**이고, 싱글톤은 그 안의 **이름 → 객체 맵** 하나로 보장돼요.

🗺 **지금 어디쯤?** `스프링 코어` › `02 IoC 컨테이너` › **BeanFactory와 ApplicationContext** — 앞 장에서 `new AnnotationConfigApplicationContext(AppConfig.class)`로 컨테이너를 만들고 `getBean`으로 `OrderService`를 꺼냈어요. 이 장에서는 그 **`context`라는 객체의 정체**를 열어 봐요. 다음 장에서는 이 컨테이너에 빈을 올리는 [[02-04_빈_등록_방법_총정리|다섯 가지 방법]]을 정리해요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **BeanFactory** | 스프링 컨테이너의 **가장 기본 인터페이스**. "이름이나 타입으로 빈을 달라"에 답해요 |
| **ApplicationContext** | `BeanFactory`를 포함하고 메시지·이벤트·환경·리소스 기능을 더한 인터페이스. 실무에서 '스프링 컨테이너'라고 하면 이것 |
| **빈 정의(BeanDefinition)** | 빈을 만들기 전의 **설계도**. 클래스, 스코프, 생성자 인자… ([[02-15_BeanDefinition과_컨텍스트_계층\|02-15]]) |
| **DefaultListableBeanFactory** | 빈 정의와 빈 객체를 실제로 **보관하고 만드는** 핵심 구현 클래스 |
| **싱글톤 레지스트리** | 컨테이너 안에서 **빈 이름 → 완성된 객체**를 기억해 두는 저장소. 같은 이름이면 같은 객체를 돌려줘요 |
| **빈 후처리기(BeanPostProcessor)** | 빈이 만들어질 때 끼어들어 손보는 객체. `@Autowired`·`@PostConstruct` 처리, AOP 프록시가 모두 이걸로 동작 ([[02-12_컨테이너_확장_포인트\|02-12]]) |
| **지연 생성 / 사전 생성** | 처음 요청될 때 만들기 / 컨테이너가 시작될 때 미리 다 만들기 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

[[02-02_IoC와_DI|02-02]]의 5.2에서 우리는 손으로 만든 `AppConfig`로 ☕ **Spring Café**를 조립했어요.

```java
OrderService orderService = new AppConfig().orderService();
```

이 수제 컨테이너를 실무에 쓰려고 하면 금방 벽에 부딪혀요.

1. **같은 객체를 보장 못 해요** — `orderService()`를 두 번 부르면 할인 정책이 두 개 생겨요. 공유하려면 캐시 맵을 직접 만들어야 해요.
2. **찾을 방법이 없어요** — "`DiscountPolicy` 타입은 몇 개 있지?", "`rateDiscountPolicy` 줘"에 답할 수 없어요.
3. **부가 서비스가 없어요** — 주문 완료 알림(이벤트), 다국어 문구(메시지), `application.yml` 값(환경), 메뉴 파일(리소스)을 따로 만들어야 해요.
4. **시작·종료가 없어요** — 종료 때 커넥션 풀을 닫는 **생명주기 관리**도 직접 해야 해요.

**해결 아이디어**: 1·2번(객체를 만들고 이름·타입으로 찾아 주기)을 **최소 계약 `BeanFactory`**로 정의하고, 3·4번(운영에 필요한 부가 서비스)을 **`ApplicationContext`**로 그 위에 쌓아요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 컨테이너는 **카페 매니저**예요([[00-04_Spring_Café_예제_도메인|00-04]] 세계관).
> - **`BeanFactory`**는 매니저의 **인사 기본 업무**예요. 채용 공고(빈 정의)를 보고 직원(빈)을 고용하고, "주문 담당 불러 주세요"라고 하면 데려와요. 매니저는 **직원 명부**(싱글톤 레지스트리)를 갖고 있어서, 이미 고용한 직원이면 같은 사람을 데려오고 없으면 그때 고용해요.
> - **`ApplicationContext`**는 매장 운영 전체를 맡은 매니저예요. 인사 업무에 더해 **매장 방송**(이벤트), **다국어 안내판**(메시지), **매장 환경 설정표**(Environment), **창고 열쇠**(리소스)를 관리하고, 개점 전에 **모든 직원을 미리 출근**시키고(사전 생성) 폐점 때 **퇴근**시켜요(생명주기).
>
> **비유와 실제가 다른 점**: `ApplicationContext`는 `BeanFactory` 인터페이스를 **물려받아** 같은 질문에 답하지만, 실제 인사 업무는 **안에 둔 `DefaultListableBeanFactory`에게 맡겨요**(위임). 매니저가 인사 담당자를 한 명 데리고 있는 구조예요. 그리고 '직원 명부의 한 명'은 **그 컨테이너 안에서만** 한 명이에요 — 컨테이너를 두 개 만들면 같은 클래스의 '한 명'이 둘 생겨요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 두 층 — 최소 계약과 완전한 컨테이너

스프링 레퍼런스의 기능표예요.

| 기능 | `BeanFactory` | `ApplicationContext` |
|---|:-:|:-:|
| 빈 생성 · 연결 | ✅ | ✅ |
| 통합 생명주기 관리 (`start`·`stop`·`close`) | ❌ | ✅ |
| `BeanPostProcessor` **자동** 등록 | ❌ | ✅ |
| `BeanFactoryPostProcessor` **자동** 등록 | ❌ | ✅ |
| `MessageSource` 편의 접근 (국제화) | ❌ | ✅ |
| 내장 `ApplicationEvent` 발행 | ❌ | ✅ |

레퍼런스의 결론도 분명해요. "You should use an `ApplicationContext` unless you have a good reason for not doing so." 특히 세 번째 줄이 중요해요. `@Autowired`·`@PostConstruct` 처리와 AOP 프록시는 모두 **빈 후처리기**로 동작하는데, 맨 `BeanFactory`는 이걸 자동으로 찾지 않아요. 레퍼런스 표현으로는 "This situation could be confusing, because nothing is actually wrong with your bean configuration."(5.1에서 직접 확인해요)

### 4.2 인터페이스와 클래스 지도

```mermaid
classDiagram
    direction BT
    class BeanFactory {
        <<interface>>
        getBean()
        getBeanProvider()
        containsBean()
    }
    class ListableBeanFactory {
        <<interface>>
        getBeansOfType()
        getBeanDefinitionNames()
    }
    class HierarchicalBeanFactory {
        <<interface>>
        getParentBeanFactory()
    }
    class ApplicationContext {
        <<interface>>
    }
    class ConfigurableApplicationContext {
        <<interface>>
        refresh()
        close()
        getBeanFactory()
    }
    class AbstractApplicationContext {
        <<abstract>>
    }
    class GenericApplicationContext
    class AnnotationConfigApplicationContext
    class GenericWebApplicationContext
    class ServletWebServerApplicationContext
    class DefaultListableBeanFactory
    ListableBeanFactory --|> BeanFactory
    HierarchicalBeanFactory --|> BeanFactory
    ApplicationContext --|> ListableBeanFactory
    ApplicationContext --|> HierarchicalBeanFactory
    ApplicationContext --|> MessageSource
    ApplicationContext --|> ApplicationEventPublisher
    ApplicationContext --|> EnvironmentCapable
    ApplicationContext --|> ResourcePatternResolver
    ConfigurableApplicationContext --|> ApplicationContext
    AbstractApplicationContext ..|> ConfigurableApplicationContext
    GenericApplicationContext --|> AbstractApplicationContext
    AnnotationConfigApplicationContext --|> GenericApplicationContext
    GenericWebApplicationContext --|> GenericApplicationContext
    ServletWebServerApplicationContext --|> GenericWebApplicationContext
    DefaultListableBeanFactory ..|> ListableBeanFactory
    GenericApplicationContext *-- DefaultListableBeanFactory : beanFactory (위임)
```

그림을 위에서 아래로 읽어 볼게요.

1. **`BeanFactory`** — 뿌리. `getBean`, `getBeanProvider`, `containsBean`, `isSingleton`… 자바독에 `@since 13 April 2001`이 적힌 가장 오래된 인터페이스 중 하나예요.
2. **`ListableBeanFactory`** · **`HierarchicalBeanFactory`** — "목록으로 다 보여 줘"(`getBeansOfType`)와 "부모 컨테이너"(`getParentBeanFactory`)를 더해요.
3. **`ApplicationContext`** — 위 둘에 `MessageSource` · `ApplicationEventPublisher` · `EnvironmentCapable` · `ResourcePatternResolver`를 **모두 상속**해요. 그래서 `context.publishEvent(…)`가 바로 돼요.
4. **`ConfigurableApplicationContext`** — `refresh()`, `close()`, `getBeanFactory()`처럼 **컨테이너를 조작하는** 메서드. 쓰는 쪽과 조작하는 쪽을 나눴어요.
5. **`GenericApplicationContext`** — `DefaultListableBeanFactory`를 필드로 갖고 빈 관련 호출을 **위임**해요. 02-02의 `AnnotationConfigApplicationContext`가 이걸 상속해요.
6. **Boot의 웹 컨텍스트** — `ServletWebServerApplicationContext`가 `GenericWebApplicationContext`를 상속하고, `refresh()` 도중 내장 톰캣을 만들어요.

### 4.3 `getBean` 한 번의 여정

`context.getBean(OrderService.class)`가 불리면 이렇게 흘러가요.

```mermaid
flowchart TB
    a["① context.getBean(OrderService.class)<br>AbstractApplicationContext"] --> b["② 컨테이너 활성 확인<br>assertBeanFactoryActive()"]
    b --> c["③ 위임: getBeanFactory().getBean(...)<br>DefaultListableBeanFactory"]
    c --> d["④ 타입 → 이름<br>getBeanNamesForType → 'orderService'"]
    d --> e["⑤ doGetBean: 싱글톤 레지스트리 조회<br>getSingleton('orderService')"]
    e -->|있다| f["⑥ 같은 객체 반환"]
    e -->|없다| g["⑦ 설계도로 생성 → 레지스트리에 등록<br>getSingleton(name, () -> createBean(...))"]
    g --> f
```

1. **호출** — 인터페이스는 `ApplicationContext`, 실제 객체는 `AbstractApplicationContext`의 자식이에요.
2. **활성 확인** — `refresh()` 전이거나 `close()` 뒤면 `IllegalStateException`("has not been refreshed yet" / "has been closed already").
3. **위임** — `getBeanFactory().getBean(requiredType)`. 진짜 일은 `DefaultListableBeanFactory`가 해요.
4. **타입 → 이름** — 후보가 둘 이상이면 `@Primary` → 우선순위로 고르고, 못 고르면 `NoUniqueBeanDefinitionException`.
5. **레지스트리 조회** — `AbstractBeanFactory#doGetBean`이 먼저 **싱글톤 레지스트리**를 봐요.
6. **있으면 그대로** — `ApplicationContext`는 시작할 때 싱글톤을 미리 다 만들어 두므로(`preInstantiateSingletons`), 실행 중 `getBean`은 대부분 여기서 끝나요.
7. **없으면 생성 후 등록** — 미리 만들지 않은 경우(맨 `BeanFactory`, `@Lazy`) 이때 만들어 레지스트리에 넣어요.

### 4.4 구현체 지도 — 어떤 컨텍스트를 언제 만나나

| 구현체 | 설정 방식 | 만나는 곳 |
|---|---|---|
| `AnnotationConfigApplicationContext` | `@Configuration`, 컴포넌트 스캔 | 02-02 예제, Boot의 비웹 앱(`WebApplicationType.NONE`) |
| `GenericApplicationContext` | 코드로 빈 정의 등록(`registerBean`) | 테스트·라이브러리, AOT 실행 시 Boot의 비웹 앱 |
| `ClassPathXmlApplicationContext` | XML `<bean>` | 레거시 코드 읽기 ([[02-04_빈_등록_방법_총정리\|02-04]]) |
| `AnnotationConfigServletWebServerApplicationContext` | Boot + 서블릿(MVC) | Spring Café 주문 API (`WebApplicationType.SERVLET`) |
| `AnnotationConfigReactiveWebServerApplicationContext` | Boot + WebFlux | 리액티브 앱 ([[15-01_왜_리액티브인가\|15]]) |

Spring Boot의 `SpringApplication`은 클래스패스로 앱 종류(`NONE`/`SERVLET`/`REACTIVE`)를 정한 뒤 `ApplicationContextFactory`로 위 중 하나를 만들어요. 자세한 과정은 [[05-06_SpringApplication_실행_과정|05-06]]에서 봐요.

---

## 5. 🟡 코드로 보기

> 아래 예제는 02-02 5.1의 도메인(`Member`, `Menu`, `Order`, `DiscountPolicy`, `FixedDiscountPolicy`, `RateDiscountPolicy`)을 그대로 쓰고 `package`·`import`는 생략했어요. 스프링 예제는 이 환경에서 실행할 수 없어 v7.0.9 소스로 API와 동작 경로를 대조했고, 출력은 그 동작 규칙대로 적었어요. `@PostConstruct`를 쓰려면 `jakarta.annotation-api`가 클래스패스에 있어야 해요(Boot 스타터에는 포함, [[01-12_Jakarta_EE와_자바_표준|01-12]]).

### 5.1 맨 `BeanFactory`로 조립해 보기 — 무엇이 '안' 되는지

```java
public class OrderService {
    private final DiscountPolicy discountPolicy;
    public OrderService(DiscountPolicy discountPolicy) { this.discountPolicy = discountPolicy; }

    @PostConstruct
    public void init() { System.out.println("OrderService 준비 완료"); }   // 초기화 콜백
    // createOrder(...) 는 02-02와 동일
}
```

```java
DefaultListableBeanFactory factory = new DefaultListableBeanFactory();               // ①
factory.registerBeanDefinition("discountPolicy", new RootBeanDefinition(FixedDiscountPolicy.class));

RootBeanDefinition orderDef = new RootBeanDefinition(OrderService.class);
orderDef.setAutowireMode(AbstractBeanDefinition.AUTOWIRE_CONSTRUCTOR);             // ②
factory.registerBeanDefinition("orderService", orderDef);

System.out.println("등록 직후 싱글톤 수: " + factory.getSingletonCount());          // ③
OrderService orderService = factory.getBean(OrderService.class);
System.out.println("getBean 후 싱글톤 수: " + factory.getSingletonCount());
// 출력:
// 등록 직후 싱글톤 수: 0
// getBean 후 싱글톤 수: 2
// ('OrderService 준비 완료'는 출력되지 않아요)                                     // ④
```

① 컨테이너의 심장만 꺼내 썼어요. 빈 정의를 등록하는 `registerBeanDefinition`은 `BeanDefinitionRegistry` 인터페이스의 메서드예요.
② `AUTOWIRE_CONSTRUCTOR`를 지우면 `getBean`이 `BeanCreationException`(… "No default constructor found")으로 실패해요. 02-02에서 본 "생성자가 하나면 그걸로 주입" 규칙은 **빈 후처리기**(`AutowiredAnnotationBeanPostProcessor`)가 만드는 동작인데, 맨 `BeanFactory`에는 그 후처리기가 등록돼 있지 않기 때문이에요.
③ 등록만 하고 **아무것도 만들지 않았어요**. `getBean`을 부르는 순간 `orderService`와, 그 생성자에 필요한 `discountPolicy`까지 2개가 만들어져요(**지연 생성**).
④ `@PostConstruct`도 후처리기(`CommonAnnotationBeanPostProcessor`)가 처리해요. 등록하지 않았으니 조용히 무시돼요 — 레퍼런스가 말한 "nothing is actually wrong with your bean configuration"한 상황이에요.

### 5.2 같은 일을 `ApplicationContext`로 — 더해지는 것들

```java
@Configuration
public class AppConfig {
    @Bean DiscountPolicy discountPolicy() { return new FixedDiscountPolicy(); }
    @Bean OrderService orderService() { return new OrderService(discountPolicy()); }
    @Bean OrderNotifier orderNotifier() { return new OrderNotifier(); }
}

public record OrderCompletedEvent(String memberName, int finalPrice) {}

public class OrderNotifier {
    @EventListener                                                    // 이벤트 수신 (03-03)
    public void on(OrderCompletedEvent event) {
        System.out.println("알림: " + event.memberName() + " 님 주문 " + event.finalPrice() + "원");
    }
}
```

```java
try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {        // ①
    System.out.println(Arrays.stream(context.getBeanDefinitionNames())
            .filter(name -> !name.startsWith("org.springframework")).toList());    // ②

    OrderService orderService = context.getBean(OrderService.class);                 // ③
    Order order = orderService.createOrder(new Member("태인", Grade.VIP), new Menu("아메리카노", 4_500));

    context.publishEvent(new OrderCompletedEvent("태인", order.finalPrice()));       // ④
    System.out.println(context.getMessage("order.completed", null,
            "주문이 완료됐어요", Locale.KOREA));                                      // ⑤
    System.out.println(context.getEnvironment().containsProperty("java.version"));  // ⑥
}
// 출력:
// OrderService 준비 완료
// [appConfig, discountPolicy, orderService, orderNotifier]
// 알림: 태인 님 주문 3500원
// 주문이 완료됐어요
// true
```

① 생성자 안에서 `refresh()`까지 끝나요. 이때 **모든 싱글톤이 미리 만들어지고** `@PostConstruct`도 실행돼서, 첫 줄 출력은 `getBean`보다 **먼저** 나와요(**사전 생성**).
② 내가 등록한 빈 외에 `org.springframework.context.annotation.internal…` 같은 **내부 빈**이 먼저 등록돼 있어서 걸러 냈어요. `@Configuration`·`@Autowired`·`@PostConstruct`·`@EventListener`를 처리하는 후처리기들이에요. 5.1에서 빠져 있던 바로 그것들이에요.
③ 레지스트리에 이미 있는 객체를 꺼내기만 해요(4.3의 ⑥).
④ `ApplicationEventPublisher` 기능이에요. 일반 객체를 넘기면 스프링이 감싸서 보내고, `@EventListener` 메서드가 받아요. 자세히: [[03-03_애플리케이션_이벤트|03-03]]
⑤ `MessageSource` 기능이에요. `messageSource`라는 빈이 없으면 빈 위임 객체가 쓰여 **기본 메시지**를 돌려줘요. 다국어 파일 연결은 [[03-08_국제화_MessageSource|03-08]]에서 해요.
⑥ `Environment` 기능이에요. 시스템 프로퍼티·환경 변수·`application.yml`이 여기로 모여요([[03-01_Environment와_프로파일|03-01]]). 리소스는 `context.getResource("classpath:menu.csv")`처럼 꺼내요([[03-02_Resource_추상화|03-02]]).

### 5.3 빈 조회 API — 무엇을 언제 쓰나

Spring Café에 할인 정책 빈이 **둘**(`fixedDiscountPolicy`, `rateDiscountPolicy`) 있다고 해 볼게요.

```java
context.getBean("rateDiscountPolicy");                          // ① 이름 → Object
context.getBean("rateDiscountPolicy", DiscountPolicy.class);    // ② 이름 + 타입 검사
context.getBean(DiscountPolicy.class);                          // ③ 타입 → 후보가 둘이라 예외!

Map<String, DiscountPolicy> all = context.getBeansOfType(DiscountPolicy.class);   // ④
// {fixedDiscountPolicy=FixedDiscountPolicy@…, rateDiscountPolicy=RateDiscountPolicy@…}

ObjectProvider<CouponIssueService> coupons = context.getBeanProvider(CouponIssueService.class);
CouponIssueService service = coupons.getIfAvailable();          // ⑤ 없으면 null
context.getBeanProvider(DiscountPolicy.class).orderedStream().toList();   // ⑥ 여러 개를 순서대로
```

| 메서드 | 결과 | 실패할 때 |
|---|---|---|
| ① `getBean(String)` | `Object` (캐스팅 필요) | 없으면 `NoSuchBeanDefinitionException` |
| ② `getBean(String, Class)` | 타입이 맞는 객체 | 타입이 다르면 `BeanNotOfRequiredTypeException` |
| ③ `getBean(Class)` | 유일한 후보 | 후보가 여럿이고 `@Primary`·우선순위로도 못 고르면 `NoUniqueBeanDefinitionException`: "No qualifying bean of type '…DiscountPolicy' available: expected single matching bean but found 2: fixedDiscountPolicy,rateDiscountPolicy" |
| ④ `getBeansOfType(Class)` | 이름 → 객체 **맵** (없으면 빈 맵) | 예외 없음 |
| ⑤ `getBeanProvider(Class)` (5.1+) | `ObjectProvider` — **꺼내는 시점과 방법을 미룸** | `getIfAvailable()`·`getIfUnique()`는 `null`로 답함 |
| ⑥ `ObjectProvider#orderedStream()` | `@Order`/`Ordered` 순서의 스트림 | 예외 없음 |

`ObjectProvider`는 **선택적 의존성**("쿠폰 서비스가 있으면 쓴다")이나 **매번 새 객체가 필요한 프로토타입**([[02-10_빈_스코프|02-10]])에 써요. 생성자 파라미터로 `ObjectProvider<CouponIssueService>`를 받아도 돼요. 후보가 여럿일 때의 선택 규칙은 [[02-08_주입_대상_결정_규칙|02-08]]의 주제예요.

> [!example] 🧪 직접 해보기
> 1. 5.2의 `AppConfig`에 `@Bean DiscountPolicy rateDiscountPolicy() { return new RateDiscountPolicy(); }`를 추가해 보세요. 시작은 **성공**해요 — `orderService()`가 `discountPolicy()`를 직접 부르니 주입에는 문제가 없어요. 그런데 `context.getBean(DiscountPolicy.class)` 한 줄을 추가하면 ③의 예외가 나요.
> 2. `context.getBeansOfType(DiscountPolicy.class).keySet()`을 출력해 두 이름을 확인해요.
> 3. 맨 `BeanFactory`(5.1)에서 `factory.getBean(...)`을 **두 번** 불러 `==`로 비교해 보세요. `true`예요 — 레지스트리가 같은 객체를 돌려줘요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`ApplicationContext`는 `BeanFactory`를 상속한 클래스라서, 자기가 직접 빈을 만든다"
> **왜 그렇게 생각하기 쉬울까?** 인터페이스 계층에서 `ApplicationContext extends ListableBeanFactory`이니까요.
> ✅ **사실**: **인터페이스**는 상속하지만, **구현**은 위임이에요. `AbstractApplicationContext#getBean`은 `assertBeanFactoryActive()` 뒤에 `getBeanFactory().getBean(name)`을 부를 뿐이고, `GenericApplicationContext`는 내부에 `DefaultListableBeanFactory`를 한 개 들고 있어요. 레퍼런스도 `DefaultListableBeanFactory`를 "a key delegate within the higher-level `GenericApplicationContext` container"라고 불러요. 그래서 `context.getBeanFactory()`나 `context.getAutowireCapableBeanFactory()`로 그 내부 객체를 꺼낼 수 있어요.

> [!failure] ❌ 오해 2: "스프링 싱글톤 = GoF 싱글톤 패턴(private 생성자 + static getInstance)"
> **왜 그렇게 생각하기 쉬울까?** 둘 다 '하나만'이라는 이름이 붙어 있어요.
> ✅ **사실**: 스프링 클래스는 public 생성자를 가진 평범한 클래스예요. '하나'를 보장하는 건 클래스가 아니라 **컨테이너의 레지스트리**(이름 → 객체 맵)예요. `BeanFactory` 자바독은 이것을 "a superior alternative to the Singleton design pattern, in which the instance is a singleton in the scope of the factory"라고 설명해요. 그래서 테스트에서 `new`로 얼마든지 만들 수 있고, 컨테이너가 둘이면 '싱글톤'도 둘이에요.

> [!failure] ❌ 오해 3: "`BeanFactory`가 더 가벼우니 성능을 위해 `BeanFactory`를 쓰는 게 낫다"
> **왜 그렇게 생각하기 쉬울까?** 옛 자료에 "BeanFactory는 지연 생성이라 가볍다"는 설명이 많아요.
> ✅ **사실**: 레퍼런스는 "full control over bean processing"이 필요할 때가 아니면 `ApplicationContext`를 권해요. 맨 `BeanFactory`는 후처리기를 **스스로 등록하지 않아** 5.1처럼 조용히 다르게 동작해요. 지연 생성이 필요하면 `@Lazy`를 쓰면 돼요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 컨테이너를 두 번 만들어 '싱글톤'이 둘이 된다
> **증상**: 테스트 유틸이나 `main`에서 `new AnnotationConfigApplicationContext(...)`를 또 만들었더니, 캐시 빈의 데이터가 서로 안 보이고 DB 커넥션 풀이 두 개 떠요.
> **원인**: 싱글톤은 **컨테이너 범위**예요. 컨테이너가 둘이면 레지스트리도 둘이에요.
> **해결**: 애플리케이션에는 컨테이너를 하나만 만들고(Boot에서는 `SpringApplication.run` 한 번), 다른 곳에서 필요한 빈은 **주입**받아요. 테스트는 스프링 테스트의 컨텍스트 캐시를 써요([[11-03_TestContext_프레임워크|11-03]]).

> [!warning] ⚠️ 함정 2: `close()`를 잊어 종료 콜백이 안 돈다
> **증상**: 순수 스프링(Boot 아님)으로 만든 배치 프로그램이 끝났는데 `@PreDestroy`가 호출되지 않고, 파일 버퍼가 비워지지 않아요.
> **원인**: 종료 콜백은 `ConfigurableApplicationContext#close()`(또는 JVM 종료 훅)에서 실행돼요. 변수 타입을 `ApplicationContext`로 받으면 `close()`가 보이지도 않아요.
> **해결**: 5.2처럼 `try`-with-resources로 감싸거나 `registerShutdownHook()`을 불러요. Boot는 기본으로 종료 훅을 등록해요. 종료 순서는 [[02-11_빈_생명주기와_콜백|02-11]], [[02-16_refresh_완전_해부|02-16]]에서 다뤄요.

> [!warning] ⚠️ 함정 3: 비즈니스 코드에 `ApplicationContext`를 통째로 주입한다
> **증상**: 서비스가 `ApplicationContext`를 주입받아 `getBean`·`publishEvent`·`getEnvironment`를 섞어 써요.
> **원인**: 주입은 되지만 [[02-02_IoC와_DI|02-02]]의 **Service Locator** 함정이에요. 무엇에 의존하는지 생성자에 드러나지 않아요.
> **해결**: **좁은 인터페이스**만 받아요 — 이벤트면 `ApplicationEventPublisher`, 설정이면 `Environment`나 `@ConfigurationProperties`, 선택적 빈이면 `ObjectProvider<T>`.

**베스트 프랙티스**

- **쓰는 쪽은 좁게, 만드는 쪽은 넓게** — 사용하는 코드는 `ApplicationContext`(또는 더 좁은 인터페이스)로 받고, 컨테이너를 만들고 닫는 진입점만 `ConfigurableApplicationContext`를 다뤄요.
- **조회보다 주입** — `getBean`은 `main`·테스트·프레임워크 코드에서만. 여러 구현을 다 써야 하면 `List<DiscountPolicy>`나 `Map<String, DiscountPolicy>`를 생성자로 받아요.
- **선택적 의존성은 `ObjectProvider`** — `getBean` + `try/catch`보다 의도가 분명하고 실패 지점이 미뤄져요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 싱글톤 레지스트리의 실체 (펼치기)
> 싱글톤을 보관하는 곳은 `DefaultSingletonBeanRegistry`의 필드예요(v7.0.9, 일부).
> ```java
> final Lock singletonLock = new ReentrantLock();
> private final Map<String, Object> singletonObjects = new ConcurrentHashMap<>(256);       // 완성된 빈
> private final Map<String, ObjectFactory<?>> singletonFactories = new ConcurrentHashMap<>(16);
> private final Map<String, Object> earlySingletonObjects = new ConcurrentHashMap<>(16);
> private final Set<String> singletonsCurrentlyInCreation = ConcurrentHashMap.newKeySet(16);
> ```
> **싱글톤 보장의 핵심은 `singletonObjects` 맵 하나**예요. `getSingleton(beanName, singletonFactory)`의 뼈대만 남기면 이래요(여러 스레드가 동시에 시작할 때를 위한 '관대한 잠금' 분기는 생략).
> ```java
> Object singletonObject = this.singletonObjects.get(beanName);   // 1. 이미 있으면 끝
> if (singletonObject == null) {
>     // 2. singletonLock 획득 후 다시 확인 (다른 스레드가 먼저 만들었을 수 있음)
>     beforeSingletonCreation(beanName);                             // 3. '생성 중' 표시
>     singletonObject = singletonFactory.getObject();                // 4. createBean(...) 실행
>     afterSingletonCreation(beanName);
>     addSingleton(beanName, singletonObject);                       // 5. 맵에 putIfAbsent
> }
> return singletonObject;
> ```
> `addSingleton`은 `singletonObjects.putIfAbsent(...)`로 넣고, 이미 다른 객체가 있으면 `IllegalStateException`을 던져요. 나머지 두 맵(`singletonFactories`, `earlySingletonObjects`)과 '생성 중' 집합은 **순환 참조** 처리용이라 [[02-09_순환_참조|02-09]]에서 이어서 봐요.
>
> 상속 사슬도 기억해 두세요. `SimpleAliasRegistry` → `DefaultSingletonBeanRegistry`(싱글톤 맵) → `FactoryBeanRegistrySupport`(FactoryBean) → `AbstractBeanFactory`(`doGetBean`, 스코프 분기) → `AbstractAutowireCapableBeanFactory`(`createBean`, 주입) → **`DefaultListableBeanFactory`**(빈 정의 저장, 타입 조회). 한 클래스가 층층이 책임을 쌓은 구조예요.
>
> 📁 `spring-beans/.../factory/support/DefaultSingletonBeanRegistry.java`, `AbstractBeanFactory.java`, `DefaultListableBeanFactory.java` (v7.0.9)

> [!info]- 🔬 소스 코드로 확인 2 — 위임과 '한 번만 refresh' (펼치기)
> `GenericApplicationContext`는 생성자에서 빈 팩토리를 만들고, 끝까지 **같은 객체**를 써요.
> ```java
> private final DefaultListableBeanFactory beanFactory;
>
> public GenericApplicationContext() {
>     this.beanFactory = new DefaultListableBeanFactory();
> }
>
> protected final void refreshBeanFactory() throws IllegalStateException {
>     if (!this.refreshed.compareAndSet(false, true)) {
>         throw new IllegalStateException(
>                 "GenericApplicationContext does not support multiple refresh attempts: just call 'refresh' once");
>     }
>     ...
> }
> ```
> 반대로 XML용 `AbstractRefreshableApplicationContext` 계열(`ClassPathXmlApplicationContext`)은 `refresh()`마다 **새 빈 팩토리**를 만들어요. 레퍼런스가 사용자 정의 부트스트랩에 `GenericApplicationContext`·`AnnotationConfigApplicationContext`를 "common implementations"로 권하는 이유 중 하나예요 — 빈 팩토리가 처음부터 있으니 `refresh()` **전에** `registerBean`으로 빈을 넣을 수 있어요([[02-04_빈_등록_방법_총정리|02-04]]). `getBean` 위임은 `AbstractApplicationContext`에서 `assertBeanFactoryActive(); return getBeanFactory().getBean(requiredType);` 두 줄이에요.
>
> 📁 `spring-context/.../context/support/GenericApplicationContext.java`, `AbstractApplicationContext.java` (v7.0.9)

> [!info]- 🔬 소스 코드로 확인 3 — 타입 조회와 Boot의 컨텍스트 선택 (펼치기)
> `DefaultListableBeanFactory#getBean(Class)`는 `resolveBean` → `resolveNamedBean`으로 가요. `resolveNamedBean`은 `getBeanNamesForType`으로 후보 이름을 모으고, 하나면 바로, 여럿이면 `determinePrimaryCandidate` → `determineHighestPriorityCandidate` 순으로 고르고, 그래도 못 고르면 `throw new NoUniqueBeanDefinitionException(requiredType, candidates.keySet())`이에요. 로컬에 없으면 부모 팩토리(`HierarchicalBeanFactory`)에 다시 물어요.
>
> Spring Boot 4.1.1에서 서블릿 앱의 컨텍스트를 만드는 곳은 `ServletWebServerApplicationContextFactory`예요.
> ```java
> private ConfigurableApplicationContext createContext() {
>     if (!AotDetector.useGeneratedArtifacts()) {
>         return new AnnotationConfigServletWebServerApplicationContext();
>     }
>     return new ServletWebServerApplicationContext();
> }
> ```
> AOT로 미리 생성된 코드를 쓸 때는 애노테이션 처리 기능이 없는 부모 클래스를 써요 — 빈 정의를 **빌드 때 코드로** 만들어 두었으니 스캔·파싱이 필요 없어요([[16-07_AOT와_네이티브_이미지|16-07]]). 비웹 앱의 `DefaultApplicationContextFactory`도 같은 이유로 `AnnotationConfigApplicationContext` / `GenericApplicationContext`를 나눠 골라요. 웹 서버는 `onRefresh()` → `createWebServer()`에서 만들어져요([[02-16_refresh_완전_해부|02-16]]).
>
> 📁 `spring-beans/.../support/DefaultListableBeanFactory.java` (v7.0.9), `spring-boot/module/spring-boot-web-server/.../servlet/context/ServletWebServerApplicationContextFactory.java`, `core/spring-boot/.../DefaultApplicationContextFactory.java` (v4.1.1)

> [!info]- 🔬 설계 의도 — 왜 인터페이스를 이렇게 잘게 나눴을까 (펼치기)
> - **인터페이스 분리** — 이벤트만 필요하면 `ApplicationEventPublisher`, 리소스만 필요하면 `ResourceLoader`를 받게 해요. `ApplicationContext`는 작은 역할들을 **모아 놓은 이름**이에요.
> - **사용과 설정의 분리** — `ApplicationContext`(사용) vs `ConfigurableApplicationContext`(refresh·close). 쓰는 코드가 실수로 컨테이너를 닫지 못하게 해요.
> - **상속보다 위임** — 컨텍스트는 '운영', 빈 팩토리는 '빈'. 레퍼런스 말대로 `BeanFactory` 수준은 설정 형식을 가정하지 않고, XML·애노테이션 지원은 `XmlBeanDefinitionReader`·`AutowiredAnnotationBeanPostProcessor` 같은 **확장**으로 들어와요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | 1.0 이전 (2001) | `BeanFactory`(`@since 13 April 2001`), `ListableBeanFactory`·`DefaultListableBeanFactory`(`@since 16 April 2001`) | 책 시절부터 이어진 뿌리 |
> | 1.1.2 | `GenericApplicationContext` | 빈 팩토리를 한 번 만들어 계속 쓰는 컨텍스트 |
> | 2.0 | `DefaultSingletonBeanRegistry` 분리 | 싱글톤 저장 책임을 독립 클래스로 |
> | 3.0 | `AnnotationConfigApplicationContext`, `getBean(Class)` | 자바 설정 시대, 타입 조회 |
> | 4.3 · 5.1 | `ObjectProvider`(4.3), `BeanFactory#getBeanProvider`(5.1) | 지연·선택적 조회의 표준 수단 |
> | 5.0 | 함수형 빈 등록 `registerBean` (레퍼런스: "as of 5.0") | 리플렉션 없이 빈 등록 |
> | **7.0** | `getBeanProvider(ParameterizedTypeReference)`, `ConfigurableApplicationContext#pause()`·`restart()` | 제네릭 타입 조회, 생명주기 일시 정지 |
> | **Boot 4.0** | `ServletWebServerApplicationContext` 등이 `spring-boot-web-server` 모듈의 `org.springframework.boot.web.server.servlet.context` 패키지로 (`@since 4.0.0`) | Boot 3 시절 글과 import 경로가 달라요 |
>
> 레거시 자료에 나오는 `XmlBeanFactory`는 7.0.9 소스에 **없어요**. 지금은 `DefaultListableBeanFactory` + `XmlBeanDefinitionReader` 조합(레퍼런스 예제)이나 `GenericXmlApplicationContext`를 써요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - `BeanFactory` = 빈 **생성·조회의 최소 계약**. `ApplicationContext` = 그 위에 **메시지·이벤트·환경·리소스·생명주기·후처리기 자동 등록·싱글톤 사전 생성**.
> - 컨텍스트는 `BeanFactory`를 **인터페이스로 상속**하고 **구현은 내부 `DefaultListableBeanFactory`에 위임**해요.
> - 싱글톤 보장 = 레지스트리의 `singletonObjects` 맵(이름 → 객체) + 잠금 후 재확인. **컨테이너 범위의 싱글톤**이에요.
> - 조회는 `getBean`(하나) · `getBeansOfType`(전부, 맵) · `getBeanProvider`(나중에·선택적으로).
> - 🔑 **한 문장 암기**: "**인터페이스는 상속, 일은 위임, 싱글톤은 맵 하나.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[02-02_IoC와_DI|02-02 IoC와 DI]], [[01-02_스프링_속_디자인_패턴|01-02 디자인 패턴(템플릿 메서드·싱글톤)]]
- 이 장을 기반으로 하는 개념: [[02-04_빈_등록_방법_총정리|02-04 빈 등록]] → [[02-09_순환_참조|02-09 순환 참조(나머지 캐시)]] → [[02-10_빈_스코프|02-10 스코프]] → [[02-12_컨테이너_확장_포인트|02-12 후처리기]] → [[02-15_BeanDefinition과_컨텍스트_계층|02-15 부모·자식 컨텍스트]] → [[02-16_refresh_완전_해부|02-16 refresh()]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.1의 맨 `BeanFactory` 코드에서 `getBean`을 부르기 **전에** `factory.containsBean("orderService")`와 `factory.containsSingleton("orderService")`를 출력하면?

> [!success]- 정답과 해설
> **`true`, `false`**예요. `containsBean`은 **빈 정의**가 있는지(또는 이미 등록된 싱글톤이 있는지)를 보고, `containsSingleton`은 **레지스트리에 완성된 객체**가 있는지를 봐요. 맨 `BeanFactory`는 지연 생성이라 정의만 있고 객체는 아직 없어요. `ApplicationContext`였다면 `refresh()`에서 미리 만들어 둬서 둘 다 `true`예요.

**문제 2. (버그 찾기)** 아래 코드는 `NoUniqueBeanDefinitionException`으로 실패해요. 원인과 고치는 방법 두 가지를 말해 보세요.

```java
@Configuration
class AppConfig {
    @Bean DiscountPolicy fixedDiscountPolicy() { return new FixedDiscountPolicy(); }
    @Bean DiscountPolicy rateDiscountPolicy() { return new RateDiscountPolicy(); }
}
// main
DiscountPolicy policy = context.getBean(DiscountPolicy.class);
```

> [!success]- 정답과 해설
> `getBean(Class)`는 **유일한 후보**를 기대하는데 `DiscountPolicy` 타입 빈이 둘이고, `@Primary`도 우선순위도 없어 고를 수 없어요. 고치는 방법: ① 이름으로 꺼내기 — `context.getBean("rateDiscountPolicy", DiscountPolicy.class)` ② 기본값 지정 — 한쪽 `@Bean`에 `@Primary`를 붙이기. 둘 다 필요하면 `getBeansOfType`이나 `getBeanProvider(...).orderedStream()`을 써요. 주입 시의 선택 규칙은 [[02-08_주입_대상_결정_규칙|02-08]].

**문제 3. (설계 선택)** 주문 서비스가 "쿠폰 서비스가 **있으면** 쿠폰을 적용하고, 없으면 그냥 진행"해야 해요. 쿠폰 모듈은 일부 매장에만 배포돼요. `ApplicationContext` 주입, `@Autowired(required = false)` 필드, `ObjectProvider<CouponIssueService>` 생성자 파라미터 중 무엇이 가장 나을까요?

> [!success]- 정답과 해설
> **`ObjectProvider<CouponIssueService>` 생성자 파라미터**예요. `ApplicationContext` 주입은 의존성을 숨기고(7장 함정 3), 필드 주입은 `final`·테스트 용이성을 잃어요([[02-07_의존성_주입_방식|02-07]]). `ObjectProvider`는 '선택적 의존'을 시그니처에 드러내고 `ifAvailable(...)`로 처리해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. BeanFactory와 ApplicationContext의 차이는 무엇인가요?
> `BeanFactory`는 빈을 생성·연결·조회하는 스프링 IoC의 최소 인터페이스이고, `ApplicationContext`는 이를 상속하면서 `MessageSource`(국제화), `ApplicationEventPublisher`(이벤트), `EnvironmentCapable`(환경), `ResourcePatternResolver`(리소스)를 더한 인터페이스입니다. 구현 면에서는 `ApplicationContext`가 `BeanPostProcessor`·`BeanFactoryPostProcessor`를 자동 등록하고 생명주기를 관리하며 싱글톤을 시작 시점에 미리 생성합니다. 맨 `BeanFactory`는 후처리기를 자동 등록하지 않아 `@Autowired`·`@PostConstruct`·AOP가 동작하지 않을 수 있어, 레퍼런스는 특별한 이유가 없으면 `ApplicationContext`를 권합니다.
>
> ↳ **꼬리 질문**: `ApplicationContext`는 빈을 직접 만드나요? → 인터페이스는 `BeanFactory`를 상속하지만, 실제로는 내부의 `DefaultListableBeanFactory`에 위임합니다(`getBeanFactory().getBean(...)`).

> [!question]- Q. 스프링은 싱글톤을 어떻게 보장하나요? GoF 싱글톤과 무엇이 다른가요?
> `DefaultSingletonBeanRegistry`의 `singletonObjects`(이름 → 객체 `ConcurrentHashMap`)에 완성된 빈을 저장하고, `getBean` 때 이 맵을 먼저 조회합니다. 없을 때만 잠금을 잡고 다시 확인한 뒤 생성해 `putIfAbsent`로 등록합니다. GoF 싱글톤은 클래스가 private 생성자와 static 인스턴스로 스스로 하나를 보장하지만, 스프링은 **컨테이너가 이름 단위로** 보장하므로 클래스는 평범한 POJO이고 테스트에서 `new`로 만들 수 있습니다. 대신 범위는 컨테이너 하나입니다.
>
> ↳ **꼬리 질문**: 싱글톤 빈이 상태를 가지면? → 여러 요청 스레드가 같은 객체를 공유하므로 동시성 문제가 생깁니다([[01-07_동시성_기초와_ThreadLocal|01-07]]).

> [!question]- Q. `getBean`, `getBeansOfType`, `getBeanProvider`는 언제 각각 쓰나요?
> `getBean`은 하나의 빈을 즉시 꺼낼 때(후보가 여럿이면 `NoUniqueBeanDefinitionException`), `getBeansOfType`은 해당 타입의 모든 빈을 이름-객체 맵으로 받을 때, `getBeanProvider`는 꺼내는 시점을 미루거나 선택적으로(`getIfAvailable`) 또는 순서대로 여러 개(`orderedStream`) 다룰 때 씁니다. 애플리케이션 코드에서는 직접 조회보다 생성자 주입을 우선하고, 선택적 의존은 `ObjectProvider`를 주입받습니다.

---

## ✅ 셀프 체크

- [ ] `BeanFactory`와 `ApplicationContext`의 차이를 레퍼런스 기능표(후처리기 자동 등록·이벤트·메시지·생명주기)로 설명할 수 있다
- [ ] `BeanFactory` → `ListableBeanFactory`/`HierarchicalBeanFactory` → `ApplicationContext` → `ConfigurableApplicationContext` → `GenericApplicationContext` ⟶(위임) `DefaultListableBeanFactory` 지도를 그릴 수 있다
- [ ] `getBean`·`getBeansOfType`·`getBeanProvider`를 상황에 맞게 고르고 `NoUniqueBeanDefinitionException`의 원인을 읽을 수 있다
- [ ] 싱글톤 레지스트리(`singletonObjects`)로 컨테이너가 싱글톤을 보장하는 과정을 말할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — The BeanFactory API (BeanFactory or ApplicationContext? · Feature Matrix)](https://docs.spring.io/spring-framework/reference/core/beans/beanfactory.html) — 확인 2026-10-22
- [Spring Framework Reference — Introduction to the Spring IoC Container and Beans](https://docs.spring.io/spring-framework/reference/core/beans/introduction.html) — 확인 2026-10-22
- [Spring Framework Reference — Additional Capabilities of the ApplicationContext](https://docs.spring.io/spring-framework/reference/core/beans/context-introduction.html) — 확인 2026-10-22
- 소스 대조: `spring-framework` v7.0.9 — `BeanFactory`, `ListableBeanFactory`, `HierarchicalBeanFactory`, `ObjectProvider`, `ApplicationContext`, `ConfigurableApplicationContext`, `AbstractApplicationContext#getBean`·`assertBeanFactoryActive`, `GenericApplicationContext#refreshBeanFactory`, `AnnotationConfigUtils`, `DefaultListableBeanFactory#resolveNamedBean`, `AbstractBeanFactory#doGetBean`, `AbstractAutowireCapableBeanFactory#createBeanInstance`·`instantiateBean`, `SimpleInstantiationStrategy`, `DefaultSingletonBeanRegistry#getSingleton`·`addSingleton`, `NoUniqueBeanDefinitionException`, `framework-docs/.../core/beans/beanfactory.adoc` · `spring-boot` v4.1.1 — `ServletWebServerApplicationContext`, `ServletWebServerApplicationContextFactory`, `AnnotationConfigReactiveWebServerApplicationContext`, `DefaultApplicationContextFactory`, `WebApplicationType`, `spring-boot-web-server`의 `META-INF/spring.factories`

---

⬅️ 이전: [[02-02_IoC와_DI|02-02 IoC와 DI]] · 🗺 [[02-00_IoC_컨테이너_개요|파트 지도]] · ➡️ 다음: [[02-04_빈_등록_방법_총정리|02-04 빈 등록 방법 총정리]]
