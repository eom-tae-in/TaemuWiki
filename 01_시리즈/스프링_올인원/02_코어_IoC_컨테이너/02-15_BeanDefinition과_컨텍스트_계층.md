---
id: "02-15"
title: "BeanDefinition과 컨텍스트 계층"
part: "02 IoC 컨테이너 — 스프링의 심장"
track: "코어"
type: chapter
level: 심화
status: 완료
animation: 없음
star: false
verified: 2026-10-22
versions: "Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/core]
---

# 02-15. BeanDefinition과 컨텍스트 계층

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 컨테이너는 빈을 만들기 전에 무엇을 '설계도'로 들고 있을까?
>
> 이 장을 마치면,
> - `BeanDefinition`의 핵심 속성(class · scope · lazy · primary · dependsOn · factoryMethod)이 빈의 **무엇을 정하는지 설명할 수 있어요**
> - 스캔 · `@Bean` · XML이 만든 설계도를 꺼내 보고 **'생성자로 만드는 빈'과 '팩토리 메서드로 만드는 빈'을 구분할 수 있어요**
> - 부모 빈 정의와 **병합 정의(merged bean definition)**의 규칙을 설명하고, `abstract` 템플릿을 **읽고 쓸 수 있어요**
> - 부모·자식 `ApplicationContext`에서 빈이 보이는 방향을 설명하고, 옛 MVC root/servlet 구조의 **이중 스캔 함정을 진단할 수 있어요**
>
> ⏱ 40분 · 난이도 🔴 심화 · 선수 지식: [[02-04_빈_등록_방법_총정리|02-04 빈 등록 방법]], [[02-12_컨테이너_확장_포인트|02-12 확장 포인트]] · 📌 기준 Spring Framework 7.0.9 · Boot 4.1.1 (확인 2026-10-22)

> **한 줄 요약**: 컨테이너는 빈마다 **`BeanDefinition`(설계도)**을 먼저 모아 두고, 만들기 직전에 부모 정의까지 합친 **병합 정의(`RootBeanDefinition`)**를 보고 객체를 만들어요. 컨테이너끼리도 부모·자식으로 이을 수 있는데, **자식은 부모의 빈을 보지만 부모는 자식을 못 봐요.**

🗺 **지금 어디쯤?** `스프링 코어` › `02 IoC 컨테이너` › **BeanDefinition과 컨텍스트 계층** — 앞 장에서 `@Conditional`로 설계도를 '등록할지 말지' 정하는 법을 봤어요. 이 장에서는 등록된 **설계도 자체**를 열어 보고, **컨테이너 여러 개를 잇는 계층**을 봐요. 다음 장에서는 이 설계도가 실제 빈이 되기까지의 [[02-16_refresh_완전_해부|refresh() 전체 공정]]을 따라가요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **BeanDefinition (빈 정의)** | 빈을 만들기 전의 **설계도 객체**. 어떤 클래스로, 어떤 스코프로, 언제, 무엇을 먼저 만들지 적혀 있어요 |
| **원본 정의** | 스캔·`@Bean`·XML이 등록한 그대로의 설계도. `getBeanDefinition(이름)`으로 꺼내요 |
| **병합 정의 (merged bean definition)** | 원본에 **부모 정의**를 합치고 기본값을 채운 최종본. 실제 생성은 이걸 보고 해요. 클래스는 `RootBeanDefinition` |
| **부모 빈 정의 / abstract 정의** | 여러 설계도가 공통 설정을 물려받는 **템플릿**. `abstract`면 그 자체로는 객체를 만들지 않아요 |
| **팩토리 메서드** | "이 메서드를 불러서 객체를 얻어라". `@Bean` 메서드가 대표 예 |
| **컨텍스트 계층 (context hierarchy)** | `ApplicationContext`끼리 **부모·자식**으로 이은 구조. 자식이 못 찾은 빈은 부모에게 물어요. 옛 MVC의 root(서비스)/servlet(컨트롤러) 2층이 대표 예 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

[[02-02_IoC와_DI|02-02]]의 수제 `AppConfig`는 메서드가 불리는 순간 **바로 객체를 만들었어요**. ☕ **Spring Café**가 커지자 이 방식이 막혀요.

1. **만들기 전에 고칠 수 없어요** — 타임아웃을 `${payment.timeout}` 설정 값으로 바꾸거나 테스트에서만 지연 생성하려면, 객체가 생기기 **전에** 손댈 틈이 필요해요.
2. **만들어 보기 전엔 알 수 없어요** — "`DiscountPolicy` 타입은 몇 개지?", "무엇부터 만들지?"에 답하려면 객체를 다 만들어 봐야 해요.
3. **같은 설정을 반복해요** — 카카오페이·토스페이 클라이언트는 주소만 다르고 타임아웃은 같은데 매번 다 적어요.
4. **나눠 쓸 수 없어요** — 손님 API와 점주 화면을 서블릿 두 개로 나누면 각자 `OrderService`와 커넥션 풀을 **한 벌씩 따로** 만들어요.

**해결 아이디어**: 객체 대신 **설계도를 먼저 모으고**(1·2), 설계도끼리 **템플릿을 물려받게** 하고(3), 컨테이너끼리 **부모·자식으로 이어** 공용 빈을 위층에 둬요(4).

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> **BeanDefinition은 채용 공고(직무 기술서)**예요([[00-04_Spring_Café_예제_도메인|00-04]] 세계관). 매니저(컨테이너)는 공고를 먼저 다 모은 뒤 사람(빈)을 뽑아요.
> - 공고 칸: 직무(**class**), 점장처럼 한 명 vs 일회용 컵처럼 매번(**scope**), 개점 때 출근 vs 부를 때 출근(**lazy**), 우선 배치(**primary**), "선배 ○○가 먼저 출근"(**dependsOn**), "이 담당자가 사람을 보내 줌"(**팩토리 메서드** — `@Bean`).
> - **본사 표준 공고 양식(부모 정의)**: 매장 공고는 다른 칸만 채워요. 매니저는 채용 직전에 둘을 합친 **최종 공고(병합 정의)**를 봐요. 양식만으로는 아무도 뽑지 않아요(**abstract**).
> - **본사와 매장(컨텍스트 계층)**: 매장 매니저는 자기 직원 명부에 없으면 **본사 공용 인력**(회계·물류)을 불러요. 본사는 매장 직원을 몰라요. 탈의실(BPP)과 매장 규칙 담당자(AOP)는 **건물마다 따로**라서, 본사의 규칙 담당자가 매장 직원에게 붙지 않아요.
>
> **비유와 실제가 다른 점**: 설계도는 컨테이너가 기계적으로 읽는 **자바 객체**이고 병합본은 **캐시**돼요. '부모 정의'(공고 양식)와 '부모 컨텍스트'(본사)는 이름만 비슷한 **다른 개념**이에요(6장 오해 1).

---

## 4. 🟢 핵심 개념과 동작 원리

```mermaid
flowchart LR
    A["① 입구<br>스캔 · @Bean · XML<br>registerBean · BeanRegistrar"] --> B["② 원본 등록<br>beanDefinitionMap"]
    B --> C["③ BFPP가 원본 수정<br>refresh 5단계"]
    C --> D["④ 병합<br>부모 정의 + 자식 정의<br>→ RootBeanDefinition"]
    D --> E["⑤ 검사<br>abstract? dependsOn 먼저"]
    E --> F["⑥ 생성<br>공급자 · 팩토리 메서드 · 생성자"]
```

1. **입구** — 다섯 가지 등록 방법 모두 설계도를 만들어요([[02-04_빈_등록_방법_총정리|02-04]]).
2. **원본 등록** — `beanDefinitionMap`(이름 → 설계도)에 들어가요. 객체는 아직 **하나도 없어요**.
3. **원본 수정** — BFPP가 설계도를 고쳐요. `${…}` 치환, Boot 전역 지연 초기화가 여기서 일어나요([[02-12_컨테이너_확장_포인트|02-12]]).
4. **병합** — 생성 직전, 원본에 부모 정의를 합치고 빈 스코프를 `singleton`으로 채운 **병합 정의**를 만들어 캐시해요.
5. **검사** — 병합본이 `abstract`면 거부하고, `dependsOn`의 빈을 **먼저** 만들어요.
6. **생성** — 병합본의 '만드는 법'(공급자 → 팩토리 메서드 → 생성자)대로 만들어요.

### 4.1 설계도에 적히는 것 — 핵심 속성

| 속성 (getter) | 기본값 | 애노테이션 · XML | 정하는 것 |
|---|---|---|---|
| class (`getBeanClassName`) | — | 스캔된 클래스 · `class=` | 생성자로 만들 클래스. **`@Bean` 인스턴스 메서드면 비어 있어요** |
| scope (`getScope`) | `""` (싱글톤 취급) | `@Scope` · `scope=` | 몇 개, 얼마나 오래 ([[02-10_빈_스코프\|02-10]]) |
| lazyInit (`isLazyInit`) | `false` | `@Lazy` · `lazy-init=` | 시작할 때 미리 만들지 |
| primary · fallback | `false` | `@Primary` · `@Fallback` | 같은 타입 후보 중 고르기 ([[02-08_주입_대상_결정_규칙\|02-08]]) |
| dependsOn | 없음 | `@DependsOn` · `depends-on=` | **먼저 만들 빈**. 싱글톤이면 그 빈은 **나중에** 소멸 |
| factoryBeanName + factoryMethodName | 없음 | `@Bean` · `factory-bean=`·`factory-method=` | "이 빈의 이 메서드를 불러 얻어라" |
| 생성자 인자 · propertyValues | 비어 있음 | XML `<constructor-arg>` · `<property>` | 생성자 · 세터로 넣을 값 |
| init · destroy 메서드 | 없음 / `@Bean`은 `(inferred)` | `@Bean(initMethod, destroyMethod)` | 콜백 ([[02-11_빈_생명주기와_콜백\|02-11]]) |
| abstract · parentName | `false` · 없음 | XML `abstract=` · `parent=` | 템플릿 여부, 물려받을 부모 정의 |

`@DependsOn`은 다른 빈의 **초기화 부수 효과**에 기대는 드문 경우용이에요. 자바독 표현으로는 "statics (*ugh*) or database preparation on startup" 같은 경우예요. 이 밖에 `role`(내 빈 0 · 프레임워크 내부 빈 2), `autowireCandidate` 같은 속성도 있어요.

### 4.2 입구마다 다른 설계도 — 생성자형 vs 팩토리 메서드형

- **스캔**(`ScannedGenericBeanDefinition`): class가 있고 **생성자**로 만들어요. 스캐너가 scope에 `"singleton"`을 적어요.
- **`@Bean`**(`ConfigurationClassBeanDefinition`): class가 **비어 있고**, `설정빈.메서드()`(팩토리 메서드)로 만들어요. `@Scope`가 없으면 scope는 `""`예요. `static @Bean`이면 class에 설정 클래스가 적혀요.
- **XML**(`GenericBeanDefinition`): `class=`·`factory-method=` 그대로이고, 유일하게 `parent=`(부모 정의)를 적을 수 있어요(코드로는 `BeanDefinitionBuilder`).

`@Bean` 설계도엔 class가 없어서 컨테이너는 객체를 만들기 전까지 타입을 **메서드 반환 타입**으로 **예측**해요(7장 함정 2).

### 4.3 병합 정의 — 부모 정의 + 자식 정의

병합 규칙이에요(레퍼런스 "Bean Definition Inheritance"와 `AbstractBeanDefinition#overrideFrom` 기준).

- **물려받고 덧붙임**: 생성자 인자, 프로퍼티 값, 메서드 오버라이드. 같은 프로퍼티 이름이면 **자식 값이 이겨요**.
- **자식이 적었으면 자식 것**: class, scope, init·destroy 메서드, 팩토리 메서드.
- **항상 자식 것**: dependsOn, autowire 모드, lazy-init, abstract.
- **병합 후 마무리**: 스코프가 여전히 비어 있으면 `singleton`으로 채워요.

부모 정의에 class가 없으면 `abstract="true"`가 필수예요. class가 있는 템플릿에 `abstract`를 빠뜨리면, `ApplicationContext`는 그 템플릿까지 **싱글톤으로 미리 만들어요**(11장 문제 2).

### 4.4 컨텍스트 계층 — 자식은 위를 보고, 부모는 아래를 못 본다

```mermaid
flowchart BT
    A["servlet 컨텍스트 A (자식)<br>OrderController · 손님 API"] -->|"없으면 부모에게"| R
    B["servlet 컨텍스트 B (자식)<br>AdminController · 점주 화면"] -->|"없으면 부모에게"| R
    R["root 컨텍스트 (부모)<br>OrderService · DataSource · 트랜잭션"]
```

`setParent(부모)`로 이은 두 컨텍스트는 이렇게 행동해요.

| 동작 | 자식에서 호출 | 부모에서 호출 |
|---|---|---|
| `getBean` · 생성자 주입 | 로컬에 정의가 없으면 **부모에게 위임** | 로컬만 (자식을 몰라요) |
| `getBeansOfType` · `getBeanNamesForType` | **로컬만**. 위까지 보려면 `BeanFactoryUtils.beansOfTypeIncludingAncestors` | 로컬만 |
| 같은 이름의 빈 | 자식 것이 부모 것을 **가려요(hide)** — 타입으로 찾을 때도 부모 것은 안 보여요 | — |
| BFPP · BPP (`${}`, `@Autowired`, AOP, `@Transactional`) | **자기 컨테이너의 빈에만** 적용 | 자기 빈에만 |
| 이벤트 발행 | 부모에게도 **전달** | 자식에게는 안 감 |
| `Environment` | `setParent` 때 부모 `Environment`를 자식에 **합쳐요**(`merge`) | — |

### 4.5 Spring Boot에서는?

Boot 앱은 기본적으로 **컨텍스트가 하나**예요. `DispatcherServlet`도 그 안의 빈이에요. 계층은 두 경우에 생겨요.

- **`SpringApplicationBuilder`의 `parent()` · `child()`** — Boot 문서: "Web components **must** be contained within the child context, and the same `Environment` is used for both parent and child contexts."
- **Actuator 관리 포트 분리** — `management.server.port`가 앱 포트와 다르면 관리 엔드포인트용 **자식 컨텍스트**를 만들어요(`ChildManagementContextInitializer`, [[16-01_Actuator|16-01]]).

Boot의 빈 덮어쓰기 금지([[02-04_빈_등록_방법_총정리|02-04]] 4.2)는 **한 컨테이너 안**의 규칙이라, 자식이 부모와 같은 이름을 쓰는 '가리기'는 막지 않아요(6장 오해 2).

---

## 5. 🟡 코드로 보기

> 도메인은 [[02-02_IoC와_DI|02-02]] 5.1, `ReceiptPrinter`(애노테이션 없는 클래스)는 [[02-04_빈_등록_방법_총정리|02-04]] 5.1과 같고 `import`는 생략했어요. 이 환경에서는 컨텍스트를 띄울 수 없어 **API를 v7.0.9 소스와 대조**했어요. 단, 5.2의 병합 결과와 5.3의 조회·가리기 규칙(문제 1 포함)은 `spring-beans` 소스로 컴파일한 `DefaultListableBeanFactory`에 같은 설계도를 등록해 **실제로 확인**했어요(컨텍스트도 빈 조회는 이 팩토리에 위임해요).

### 5.1 설계도 꺼내 보기 — 스캔 vs `@Bean`

```java
@Configuration
@ComponentScan("cafe.order")                       // OrderService(@Service)를 스캔
public class AppConfig {                           // 패키지 cafe.config
    @Bean
    @Primary
    public DiscountPolicy rateDiscountPolicy() { return new RateDiscountPolicy(); }

    @Bean
    @Lazy
    @DependsOn("rateDiscountPolicy")
    public ReceiptPrinter receiptPrinter() { return new ReceiptPrinter(); }
}

public class BeanDefinitionPeek {
    public static void main(String[] args) {
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            ConfigurableListableBeanFactory bf = context.getBeanFactory();
            for (String name : List.of("orderService", "rateDiscountPolicy", "receiptPrinter")) {
                BeanDefinition bd = bf.getBeanDefinition(name);              // ① 원본
                BeanDefinition merged = bf.getMergedBeanDefinition(name);    // ② 병합본
                System.out.println(name + " | " + bd.getClass().getSimpleName()
                        + " | class=" + bd.getBeanClassName()
                        + " | factory=" + bd.getFactoryBeanName() + "#" + bd.getFactoryMethodName());
                System.out.println("   scope='" + bd.getScope() + "'→'" + merged.getScope() + "'"
                        + " lazy=" + bd.isLazyInit() + " primary=" + bd.isPrimary()
                        + " dependsOn=" + Arrays.toString(bd.getDependsOn()));
            }
            System.out.println("receiptPrinter 생성됨? " + bf.containsSingleton("receiptPrinter")); // ③
        }
    }
}
// 출력:
// orderService | ScannedGenericBeanDefinition | class=cafe.order.OrderService | factory=null#null
//    scope='singleton'→'singleton' lazy=false primary=false dependsOn=null
// rateDiscountPolicy | ConfigurationClassBeanDefinition | class=null | factory=appConfig#rateDiscountPolicy
//    scope=''→'singleton' lazy=false primary=true dependsOn=null
// receiptPrinter | ConfigurationClassBeanDefinition | class=null | factory=appConfig#receiptPrinter
//    scope=''→'singleton' lazy=true primary=false dependsOn=[rateDiscountPolicy]
// receiptPrinter 생성됨? false
```

① **등록된 원본**이에요. 스캔 빈은 클래스가, `@Bean` 빈은 **설정 빈 이름 + 메서드 이름**이 적혀 있어요(`ConfigurationClassBeanDefinition`은 private 클래스).
② `@Bean` 원본의 scope는 빈 문자열이고, 병합본에서 `singleton`으로 채워져요. 스캔 빈은 스캐너가 처음부터 `singleton`을 적어요.
③ `@Lazy`라서 시작 때 만들지 않았어요. 처음 요청될 때 `rateDiscountPolicy`를 먼저 확인한 뒤 만들어요.

### 5.2 부모 정의와 `abstract` 템플릿 — 결제 클라이언트 두 개

카카오페이·토스페이 클라이언트는 타임아웃만 같고 주소가 달라요. 레거시 XML에서는 이렇게 템플릿을 물려받아요.

```xml
<!-- classpath:payment.xml  (<beans> 루트와 스키마 선언은 생략) -->
<bean id="basePaymentClient" class="cafe.payment.PaymentClient" abstract="true">  <!-- ① 템플릿 -->
    <property name="timeoutMillis" value="3000"/>
</bean>
<bean id="kakaoPayClient" parent="basePaymentClient">                              <!-- ② 부모 이름 -->
    <property name="baseUrl" value="https://kakaopay.example"/>
</bean>
<bean id="tossPayClient" parent="basePaymentClient">
    <property name="baseUrl" value="https://tosspay.example"/>
    <property name="timeoutMillis" value="5000"/>                                  <!-- ③ 자식 값이 이김 -->
</bean>
```

```java
public class PaymentClient {                       // 세터로 설정하는 옛 라이브러리라고 가정
    private String baseUrl;
    private int timeoutMillis;
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public void setTimeoutMillis(int timeoutMillis) { this.timeoutMillis = timeoutMillis; }
    @Override public String toString() { return baseUrl + " (timeout " + timeoutMillis + "ms)"; }
}

try (var ctx = new GenericXmlApplicationContext("classpath:payment.xml")) {
    System.out.println(ctx.getBean("kakaoPayClient"));
    System.out.println(ctx.getBean("tossPayClient"));
    BeanDefinition merged = ctx.getBeanFactory().getMergedBeanDefinition("kakaoPayClient");
    System.out.println(merged.getClass().getSimpleName() + " / " + merged.getBeanClassName()
            + " / " + merged.getScope());                              // ④
    ctx.getBean("basePaymentClient");                                  // ⑤
}
// 출력:
// https://kakaopay.example (timeout 3000ms)
// https://tosspay.example (timeout 5000ms)
// RootBeanDefinition / cafe.payment.PaymentClient / singleton
// 예외: BeanIsAbstractException: Error creating bean with name 'basePaymentClient': Bean definition is abstract
```

① 템플릿 — `preInstantiateSingletons()`가 `abstract` 정의를 건너뛰어요.
② 자식에는 부모 이름만 있어요. 코드로는 `BeanDefinitionBuilder.childBeanDefinition("basePaymentClient")`예요.
③ 같은 프로퍼티면 자식 값(5000)이 이기고, `baseUrl`은 덧붙여져요.
④ 병합본은 언제나 `RootBeanDefinition`. class는 부모에게서, scope는 기본값 `singleton`으로 채워졌어요.
⑤ 템플릿을 직접 달라고 하면 `checkMergedBeanDefinition`에서 거절돼요.

`@Bean`·스캔에는 `parent`를 적을 방법이 없어서, 자바 설정은 공통 설정을 `private` 메서드나 `@ConfigurationProperties`([[05-08_ConfigurationProperties|05-08]])로 묶어요. 부모 정의는 이제 **레거시 XML**과 프레임워크 내부(병합)에서 주로 만나요.

### 5.3 부모·자식 컨텍스트 — 본사와 매장

```java
@Configuration
public class HeadOfficeConfig {                                    // 본사(부모) — 공용 빈
    @Bean
    public DiscountPolicy fixedDiscountPolicy() { return new FixedDiscountPolicy(); }
}

@Configuration
public class StoreConfig {                                         // 매장(자식) — 매장 전용 빈
    @Bean
    public OrderService orderService(DiscountPolicy discountPolicy) {   // ① 부모의 빈이 주입됨
        return new OrderService(discountPolicy);
    }
}

public class CafeApp {
    public static void main(String[] args) {
        try (var headOffice = new AnnotationConfigApplicationContext(HeadOfficeConfig.class);
             var store = new AnnotationConfigApplicationContext()) {
            store.setParent(headOffice);                               // ② refresh 전에 연결
            store.register(StoreConfig.class);
            store.refresh();

            Order order = store.getBean(OrderService.class)
                    .createOrder(new Member("태인", Grade.VIP), new Menu("아메리카노", 4_500));
            System.out.println(order.finalPrice());
            System.out.println(store.containsBean("fixedDiscountPolicy")
                    + " / " + store.containsLocalBean("fixedDiscountPolicy"));       // ③
            System.out.println(headOffice.containsBean("orderService"));            // ④
            System.out.println(store.getBeansOfType(DiscountPolicy.class).size() + " / "
                    + BeanFactoryUtils.beansOfTypeIncludingAncestors(store, DiscountPolicy.class).size()); // ⑤
        }                                                              // ⑥
    }
}
// 출력:
// 3500
// true / false
// false
// 0 / 1
```

① 매장에는 할인 정책이 없지만, 주입 후보를 **부모까지** 훑어(`beanNamesForTypeIncludingAncestors`) 찾아요.
② `setParent`는 `refresh()` 전에 불러야 해요. 이때 부모의 `Environment`도 자식에 합쳐져요.
③ `containsBean`은 부모까지, `containsLocalBean`은 자기만 봐요.
④ 부모는 자식을 몰라요.
⑤ `getBeansOfType`은 **로컬만** 봐요(`ListableBeanFactory` 자바독: "will *not* take any BeanFactory hierarchy into account").
⑥ try-with-resources는 자식(`store`)부터 닫아요. 순수 스프링은 부모를 닫아도 자식을 자동으로 닫지 않아요(Boot의 `SpringApplicationBuilder` 계층은 `ParentContextCloserApplicationListener`가 닫아 줘요).

> [!example] 🧪 직접 해보기
> 1. 5.3의 `StoreConfig`에 `RateDiscountPolicy`를 돌려주는 `@Bean DiscountPolicy rateDiscountPolicy()`를 추가해 보세요. 후보가 로컬 1개 + 부모 1개라 `NoUniqueBeanDefinitionException`이 나고, `@Primary`를 붙이면 해결돼요([[02-08_주입_대상_결정_규칙|02-08]]). 메서드 이름을 `fixedDiscountPolicy`로 바꾸면? → 11장 문제 1.
> 2. Boot 앱의 `ApplicationRunner`에서 `context.getParent()`를 출력해 보세요. `SpringApplication.run()`만 썼다면 `null` — 컨텍스트가 하나라는 증거예요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "부모 빈 정의 = 클래스 상속, 또는 부모 컨텍스트"
> **왜 그렇게 생각하기 쉬울까?** 셋 다 '부모'라는 말을 써요.
> ✅ **사실**: 부모 빈 정의는 **설정 값의 템플릿**일 뿐이에요. 자식이 class를 안 적어도 되고(5.2), 부모의 프로퍼티 값을 받을 수만 있으면 다른 class여도 돼요(레퍼런스). 부모 컨텍스트는 **컨테이너끼리의** 관계예요. 둘이 만나는 곳은 하나, 부모 이름이 자기 이름과 같으면 **부모 컨텍스트**에서 정의를 찾는 경우뿐이에요(8장 🔬 2).

> [!failure] ❌ 오해 2: "자식 컨텍스트에 부모와 같은 이름의 빈을 두면 '오버라이딩'이라 Boot가 막는다"
> **왜 그렇게 생각하기 쉬울까?** Boot는 같은 이름 빈 덮어쓰기를 `BeanDefinitionOverrideException`으로 막는다고 배웠어요.
> ✅ **사실**: 그 검사는 `registerBeanDefinition`이 **자기 `beanDefinitionMap`**만 보고 해요. 자식의 같은 이름 빈은 덮어쓰기가 아니라 **가리기(hide)**예요. `BeanFactoryUtils` 자바독도 "allows for 'replacing' beans by explicitly choosing the same bean name in a child factory"라고 설명해요. 이름 실수로 부모 빈이 조용히 가려질 수 있어요.

> [!failure] ❌ 오해 3: "Spring Boot 앱도 root·servlet 두 컨텍스트로 동작한다"
> **왜 그렇게 생각하기 쉬울까?** 오래된 강의와 책은 `ContextLoaderListener` + `DispatcherServlet` 2층 구조로 설명해요.
> ✅ **사실**: Boot는 `DispatcherServlet`을 **메인 컨텍스트의 빈**으로 만들고, `FrameworkServlet#setApplicationContext`가 그 컨텍스트를 그대로 받아 써요. 계층은 4.5의 경우에만 생겨요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: root와 servlet이 같은 패키지를 둘 다 스캔 → `@Transactional`이 조용히 꺼짐 (레거시 MVC)
> **증상**: 주문 중 예외가 나도 재고 차감이 롤백되지 않아요. 시작 로그에 `OrderService`가 **두 번** 만들어져요.
> **원인**: `@EnableTransactionManagement`는 root 설정에 있는데 servlet 설정도 `@ComponentScan("cafe")`로 서비스까지 스캔했어요. 컨트롤러는 **로컬(자식)의 `OrderService`**를 주입받는데, 레퍼런스 말대로 BPP는 "scoped per-container"라서 root의 트랜잭션 프록시 생성기가 자식 빈을 감싸지 않아요.
> **해결**: servlet 쪽은 컨트롤러만, root 쪽은 컨트롤러를 빼고 스캔해요.
> ```java
> @ComponentScan(basePackages = "cafe", useDefaultFilters = false,
>         includeFilters = @ComponentScan.Filter(Controller.class))     // servlet: 컨트롤러만
> @ComponentScan(basePackages = "cafe",
>         excludeFilters = @ComponentScan.Filter(Controller.class))     // root: 컨트롤러 제외
> ```
> 계층이 꼭 필요하지 않다면 레퍼런스 TIP대로 `getRootConfigClasses()`에 모두 두고 `getServletConfigClasses()`는 `null`을 돌려줘요.

> [!warning] ⚠️ 함정 2: `@Bean` 반환 타입을 인터페이스로 적었더니 구현 타입 주입이 '가끔' 실패
> **증상**: `@Bean DiscountPolicy rateDiscountPolicy()`를 두고 다른 빈이 `RateDiscountPolicy` 타입으로 주입받으면, 실패할 때도 성공할 때도 있어요.
> **원인**: 설계도에 class가 없어 타입을 반환 타입(`DiscountPolicy`)으로만 예측해요. 실제 타입은 객체가 **만들어진 뒤**에야 알려져서 생성 순서에 따라 결과가 달라져요. 레퍼런스: "you may see different type matching results depending on when another component tries to match by a non-declared type".
> **해결**: 주입 지점이 요구하는 만큼 **구체적인 반환 타입**을 적어요. 모든 곳이 인터페이스로만 받는다면 인터페이스 반환도 괜찮아요.

부모 컨텍스트의 `ContextRefreshedEvent` 리스너가 **두 번** 불리는 함정은 [[02-16_refresh_완전_해부|02-16]] 6장에서 다뤄요(4.4 표의 '이벤트는 부모에게도 전달').

**베스트 프랙티스**

- **설계도는 BFPP에서만 고쳐요** — 그것도 `getBeanDefinition()`처럼 인스턴스를 만들지 않는 API로만요([[02-12_컨테이너_확장_포인트|02-12]]).
- **계층은 '공유'가 진짜 필요할 때만** — 새 프로젝트는 Boot의 단일 컨텍스트로 시작해요. 계층을 쓰면 "어느 컨테이너의 BPP가 이 빈을 처리했나"를 늘 따져야 해요.
- **디버깅은 병합본으로** — "왜 lazy지?", "스코프가 뭐지?"는 `getMergedBeanDefinition(이름)`이 진실이에요. 원본은 기본값이 비어 있을 수 있어요(5.1의 `''`).
- **실행 중에 설계도를 등록하지 않아요** — 레퍼런스: "the registration of new beans at runtime (concurrently with live access to the factory) is not officially supported". 동적인 '여러 개'는 시작 시점의 `BeanRegistrar`([[02-04_빈_등록_방법_총정리|02-04]])나 빈 내부의 `Map`으로 풀어요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Framework 7.0.9 소스**로 설계도의 클래스 계층, 병합, 계층 간 조회를 따라가요.

> [!info]- 🔬 소스 코드로 확인 1 — 설계도 클래스 계층 (펼치기)
> ```
> BeanDefinition (인터페이스, @since 19.03.2004)
> └─ AbstractBeanDefinition (공통 필드: scope, lazyInit, dependsOn, propertyValues …)
>    ├─ GenericBeanDefinition (2.5) — parentName을 바꿀 수 있는 범용 설계도 (XML)
>    │  ├─ AnnotatedGenericBeanDefinition (2.5) — register(AppConfig.class)
>    │  └─ ScannedGenericBeanDefinition (2.5) — 컴포넌트 스캔
>    ├─ RootBeanDefinition — 런타임 병합본 + @Bean·공급자 설계도
>    │  ├─ ConfigurationClassBeanDefinition (private) — @Bean
>    │  ├─ ClassDerivedBeanDefinition (private) — registerBean()
>    │  └─ BeanRegistrarBeanDefinition (private) — BeanRegistrar (7.0)
>    └─ ChildBeanDefinition — 부모가 고정된 자식 설계도
> ```
> `RootBeanDefinition` 자바독: "A root bean definition represents the **merged bean definition at runtime** that backs a specific bean". 타입 정보(`setTargetType`, `setResolvedFactoryMethod`)가 붙는 `@Bean`·공급자 설계도의 등록용으로도 쓰지만, 부모 이름은 가질 수 없어요("Root bean cannot be changed into a child bean with parent reference").
>
> 📁 `spring-beans/.../config/BeanDefinition.java`, `.../support/RootBeanDefinition.java`, `.../support/GenericBeanDefinition.java`, `.../support/ChildBeanDefinition.java`

> [!info]- 🔬 소스 코드로 확인 2 — `getMergedBeanDefinition`: 병합과 캐시 (펼치기)
> `AbstractBeanFactory`는 `mergedBeanDefinitions`(이름 → `RootBeanDefinition`) 맵을 캐시로 들고 있어요. 핵심 분기만 줄이면 이래요(실제 소스엔 `synchronized`, 예외 변환, 내부 빈 처리가 더 있어요).
> ```java
> if (mbd == null || mbd.stale) {
>     if (bd.getParentName() == null) {
>         mbd = (bd instanceof RootBeanDefinition rootBeanDef ?
>                 rootBeanDef.cloneBeanDefinition() : new RootBeanDefinition(bd)); // 복사본
>     }
>     else {
>         // 부모 이름 ≠ 내 이름 → getMergedBeanDefinition(parentBeanName) 재귀
>         // 부모 이름 = 내 이름 → 부모 '팩토리'의 getMergedBeanDefinition
>         mbd = new RootBeanDefinition(pbd);   // 부모 병합본의 깊은 복사
>         mbd.overrideFrom(bd);                // 자식 값으로 덮기
>     }
>     if (!StringUtils.hasLength(mbd.getScope())) mbd.setScope(SCOPE_SINGLETON);
> }
> ```
> 병합본은 **언제나 새 객체**라 원본은 깨끗하게 남고, 병합본이 **생성 경험의 캐시**가 돼요. `factoryMethodReturnType`(타입 예측, 함정 2의 근원), `resolvedConstructorOrFactoryMethod`(고른 생성자), `postProcessed`(`@Autowired` 자리 수집 완료), `stale`(재병합 필요) 필드가 그 흔적이에요. BFPP 단계 뒤 `clearMetadataCache()`가 미생성 빈의 병합본을 `stale`로 표시하고, `freezeConfiguration()`도 같은 정리 후 설계도를 굳혀요.
>
> 📁 `spring-beans/.../support/AbstractBeanFactory.java`, `.../support/RootBeanDefinition.java`, `.../support/DefaultListableBeanFactory.java`

> [!info]- 🔬 소스 코드로 확인 3 — `doGetBean`: 부모 위임 → 병합 → 검사 → dependsOn (펼치기)
> 1. `getSingleton(beanName)` — 이미 만든 싱글톤이면 바로 반환.
> 2. **부모 위임**: `parentBeanFactory != null && !containsBeanDefinition(beanName)`일 때만 부모로 넘겨요 — '가리기'의 근원이에요.
> 3. `markBeanAsCreated()` → `getMergedLocalBeanDefinition()` → `checkMergedBeanDefinition()`: `abstract`면 `BeanIsAbstractException`.
> 4. `getDependsOn()`을 돌며 `registerDependentBean(dep, beanName)` 후 `getBean(dep)`. 서로 걸려 있으면 "Circular depends-on relationship" 예외예요. 이 기록 덕분에 **소멸은 의존하는 쪽이 먼저**예요.
> 5. 스코프별 생성(`createBean`) — [[02-11_빈_생명주기와_콜백|02-11]]의 공정.
>
> 주입은 `DefaultListableBeanFactory#findAutowireCandidates()`가 `BeanFactoryUtils.beanNamesForTypeIncludingAncestors()`로 후보 이름을 모아요. 그 안의 `mergeNamesWithParent()`는 `!hbf.containsLocalBean(beanName)`일 때만 부모 이름을 더해서, 같은 이름의 부모 빈을 빼요.
>
> 📁 `spring-beans/.../support/AbstractBeanFactory.java`, `.../support/DefaultListableBeanFactory.java`, `spring-beans/.../BeanFactoryUtils.java`

> [!info]- 🔬 소스 코드로 확인 4 — MVC root/servlet 컨텍스트가 이어지는 곳 (펼치기)
> 1. `ContextLoader#initWebApplicationContext()`가 root 컨텍스트를 만들어 `ServletContext` 속성 `ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE`에 넣어요.
> 2. `FrameworkServlet#initWebApplicationContext()`가 그 속성에서 root를 꺼내, refresh 전인 자기 컨텍스트에 `cwac.setParent(rootContext)`하거나 `createWebApplicationContext(rootContext)`로 새로 만들어요. 자바 설정의 `getRootConfigClasses()`·`getServletConfigClasses()`(3.2)가 각 층이에요.
> 3. **Boot**: `DispatcherServlet`이 빈이라 `FrameworkServlet#setApplicationContext()`로 이미 활성인 메인 컨텍스트를 받아요. `setParent`도 새 컨텍스트 생성도 없어요.
>
> 📁 `spring-web/.../context/ContextLoader.java`, `spring-webmvc/.../servlet/FrameworkServlet.java`, `spring-boot-webmvc/.../autoconfigure/DispatcherServletAutoConfiguration.java`

> [!info]- 🔬 설계 의도 — 왜 '설계도'와 '병합본'을 나눴을까 (펼치기)
> - **수정 가능한 메타데이터 + 원본 보존**: 자바독이 밝힌 목적은 "to allow a `BeanFactoryPostProcessor` to introspect and modify property values and other bean metadata"예요. 객체가 없을 때 고칠 수 있어야 `${}` 치환·전역 lazy·AOT가 가능하고, 상속 계산과 캐시는 병합본에 몰아 원본은 그대로 둬요.
> - **계층은 '읽기 전용 공유'**: 자식은 부모의 빈을 쓰되 부모의 후처리기·설계도는 건드리지 않아, 서블릿마다 독립된 MVC 설정을 두면서 서비스는 한 벌만 둘 수 있었어요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | 2003 (1.0 이전) | `HierarchicalBeanFactory`, `ContextLoaderListener` | 컨테이너 계층과 웹 root 컨텍스트는 처음부터 있었어요 |
> | 2004 · Spring 1.0 | `BeanDefinition` (`@since 19.03.2004`) | XML 설계도의 시대 |
> | Spring 2.0 · 2.5 | `BeanDefinitionBuilder`(2.0), `GenericBeanDefinition`·`ScannedGenericBeanDefinition`·`@Scope`(2.5) | 코드·스캔으로 설계도 만들기. `ChildBeanDefinition` 대신 `setParentName` 권장 |
> | Spring 3.0 · 3.1 · 3.2 | `@Primary`·`@Lazy`·`@DependsOn`(3.0), `@Role`(3.1), `AbstractAnnotationConfigDispatcherServletInitializer`(3.2) | XML 속성을 애노테이션으로, root/servlet 계층을 `web.xml` 없이 |
> | Spring 4.2 · 5.0 | `clearMetadataCache()`(4.2), `setInstanceSupplier`(5.0) | 병합본 재계산, 리플렉션 없는 생성 |
> | Spring 6.0 · 6.2 | `setInitMethodNames`(6.0), `setFallback`·`setDefaultCandidate`·`setBackgroundInit`(6.2) | 콜백 여러 개, `@Fallback`·배경 초기화 |
> | Spring 7.0 | `BeanRegistrar`의 설계도 | 프로그래매틱 다중 등록 ([[02-04_빈_등록_방법_총정리\|02-04]]) |
> | Boot 1.0 (2014) | `SpringApplicationBuilder`의 `parent`·`child` | 계층은 선택, 기본은 **컨텍스트 하나** |
>
> 흐름은 "**XML 상속으로 재사용 → 애노테이션이 설계도를 씀 → 코드(공급자)로 설계도를 만듦**"이에요. 부모 정의와 root/servlet 계층은 새 코드에서 드물지만, **병합 정의는 모든 빈 생성의 기반**으로 남아 있어요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **BeanDefinition** = 빈의 설계도(class · scope · lazy · primary · dependsOn · 팩토리 메서드 · 값). 객체보다 **먼저** 모이고 BFPP가 고칠 수 있어요.
> - 스캔 빈은 **생성자형**(class 있음), `@Bean`은 **팩토리 메서드형**(class 없음, 타입은 반환 타입으로 예측).
> - 생성은 **병합본(`RootBeanDefinition`)**으로: 부모 정의 + 자식 값 + 기본 스코프 `singleton`. `abstract`는 템플릿 전용.
> - **컨텍스트 계층**: 자식 → 부모로만 조회, 같은 이름은 자식이 가림, BPP·AOP는 컨테이너별. Boot는 기본 하나.
> - 🔑 **한 문장 암기**: "**공고를 다 모아 합친 최종본으로 뽑는다. 매장은 본사를 보지만 본사는 매장을 모른다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[02-03_BeanFactory와_ApplicationContext|02-03 컨테이너의 정체]], [[02-04_빈_등록_방법_총정리|02-04 등록 입구와 오버라이딩]], [[02-12_컨테이너_확장_포인트|02-12 BFPP·BPP]]
- 이 장을 기반으로 하는 개념: [[02-16_refresh_완전_해부|02-16 refresh() 공정]], [[16-07_AOT와_네이티브_이미지|16-07 AOT]](설계도를 빌드 때 코드로), [[06-02_DispatcherServlet_흐름|06-02 DispatcherServlet]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.3의 `StoreConfig`에 아래 메서드를 추가하고, Boot처럼 `store.setAllowBeanDefinitionOverriding(false)`도 `refresh()` 전에 불렀어요. 첫 줄 출력은? 예외가 날까요?

```java
@Bean
public DiscountPolicy fixedDiscountPolicy() { return new RateDiscountPolicy(); }
```

> [!success]- 정답과 해설
> **`4050`**, 예외는 **없어요**. 오버라이딩 검사는 자식의 `beanDefinitionMap`만 보는데 거기엔 `fixedDiscountPolicy`가 하나뿐이에요. 후보를 모을 때 `mergeNamesWithParent()`가 같은 이름의 부모 빈을 빼고, `getBean`도 로컬 정의를 먼저 찾아 `RateDiscountPolicy`(10%)가 들어가요. 이름은 '정액'인데 내용은 '정률'인 빈이 부모를 조용히 가렸어요(오해 2).

**문제 2. (버그 찾기)** 5.2의 XML에서 `abstract="true"`를 실수로 지웠어요. 시작은 성공했는데, `getBeansOfType(PaymentClient.class)`로 모든 결제 클라이언트에 상태 점검을 보내는 코드가 이상하게 동작해요. 왜일까요?

> [!success]- 정답과 해설
> class가 있는 템플릿은 `abstract`가 없으면 **평범한 싱글톤**이에요. `preInstantiateSingletons()`가 `!mbd.isAbstract() && mbd.isSingleton()`인 정의를 모두 만들어서, `baseUrl`이 빈 세 번째 클라이언트(`null (timeout 3000ms)`)가 생기고 맵 크기는 **3**이에요. 레퍼런스 NOTE도 "you must make sure to set the *abstract* attribute to *true*"라고 강조해요. 템플릿에 class를 빼 두면 `abstract`를 빠뜨렸을 때 시작 단계에서 바로 실패해 실수를 일찍 알 수 있어요.

**문제 3. (설계 선택)** 레거시 MVC 앱(root + servlet 두 개)을 Boot로 옮겨요. (가) `SpringApplicationBuilder`로 3층 계층을 그대로 재현 (나) 하나의 Boot 컨텍스트로 합치고 점주 화면은 URL 경로와 보안 규칙으로 구분 — 어느 쪽일까요?

> [!success]- 정답과 해설
> 특별한 이유가 없다면 **(나)**예요. 계층을 유지하면 함정 1(이중 스캔·BPP 범위)과 부모 이벤트 중복을 계속 신경 써야 해요. 서비스 한 벌 공유는 단일 컨텍스트면 저절로 돼요. Boot 전환 문서도 "you might be able to combine all your context sources into a single `SpringApplication`"이라며 합치기를 먼저 권해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. BeanDefinition이란 무엇이고, 왜 객체보다 먼저 모으나요?
> 빈을 어떻게 만들지 적은 **메타데이터 객체**입니다. 클래스나 팩토리 메서드, 스코프, 지연 여부, primary, dependsOn, 생성자 인자·프로퍼티 값이 담깁니다. 컨테이너는 설정을 모두 설계도로 모은 뒤 `BeanFactoryPostProcessor`에게 수정할 기회를 주고 그다음 객체를 만듭니다. 그래서 `${}` 치환이나 전역 지연 초기화를 생성 전에 적용하고, 타입·의존 관계를 객체 없이 판단할 수 있습니다.
>
> ↳ **꼬리 질문**: `@Component`와 `@Bean`의 설계도 차이는? → 스캔 빈은 class가 있고 생성자로 만듭니다. `@Bean`은 class가 비어 있고 `factoryBeanName`·`factoryMethodName`으로 만들며, 타입은 반환 타입으로 예측합니다.

> [!question]- Q. 병합된 빈 정의(merged bean definition)란?
> 원본에 부모 정의를 합치고 기본값을 채운 **최종 설계도**(`RootBeanDefinition`)입니다. `AbstractBeanFactory#getMergedBeanDefinition`이 `new RootBeanDefinition(부모)` 후 `overrideFrom(자식)`으로 만들고, 빈 스코프를 singleton으로 채워 캐시합니다. 생성, `abstract` 검사, dependsOn, 생성자 해석 캐시는 모두 병합본 기준입니다.
>
> ↳ **꼬리 질문**: BFPP가 원본을 고치면? → BFPP 단계 뒤 `clearMetadataCache()`가 아직 생성되지 않은 빈의 병합본을 stale로 표시해 다시 병합합니다.

> [!question]- Q. 부모·자식 ApplicationContext에서 빈 조회와 후처리는 어떻게 동작하나요?
> 자식은 로컬에 정의가 없으면 부모로 위임하고, 부모는 자식을 보지 못합니다. `getBeansOfType`은 로컬만 보므로 계층 전체는 `BeanFactoryUtils.beansOfTypeIncludingAncestors`로 찾습니다. 같은 이름이면 자식 빈이 부모 빈을 가립니다. BPP·BFPP는 컨테이너별이라 부모의 AOP·트랜잭션 설정이 자식 빈에 적용되지 않습니다.
>
> ↳ **꼬리 질문**: 레거시 MVC에서 `@Transactional`이 안 먹는 대표 원인은? → root와 servlet이 같은 패키지를 둘 다 스캔해 서비스가 두 벌 생기고, 컨트롤러가 프록시 없는 자식 쪽 서비스를 받는 경우입니다.
> ↳ **꼬리 질문**: Spring Boot 앱의 컨텍스트는 몇 개죠? → 기본 하나입니다. `SpringApplicationBuilder`로 parent·child를 만들거나 `management.server.port`가 달라 Actuator 관리용 자식이 생길 때만 계층이 됩니다.

---

## ✅ 셀프 체크

- [ ] class · scope · lazy · primary · dependsOn · factoryMethod가 빈의 무엇을 정하는지 말할 수 있다
- [ ] 스캔 빈과 `@Bean` 빈의 설계도를 꺼내 생성자형·팩토리 메서드형을 구분할 수 있다
- [ ] 부모 정의의 병합 규칙과 `abstract`가 필요한 이유를 설명하고, 템플릿을 읽고 쓸 수 있다
- [ ] 부모·자식 컨텍스트의 조회 방향, 가리기, BPP 범위를 설명하고 이중 스캔 함정을 고칠 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Bean Overview](https://docs.spring.io/spring-framework/reference/core/beans/definition.html) — 확인 2026-10-22
- [Spring Framework Reference — Bean Definition Inheritance](https://docs.spring.io/spring-framework/reference/core/beans/child-bean-definitions.html) — 확인 2026-10-22
- [Spring Framework Reference — Using the @Bean Annotation](https://docs.spring.io/spring-framework/reference/core/beans/java/bean-annotation.html) — 확인 2026-10-22
- [Spring Framework Reference — Context Hierarchy (Web MVC)](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-servlet/context-hierarchy.html) — 확인 2026-10-22
- [Spring Boot Reference — SpringApplication (Fluent Builder API)](https://docs.spring.io/spring-boot/reference/features/spring-application.html) — 확인 2026-10-22
- [Spring Boot How-to — Traditional Deployment](https://docs.spring.io/spring-boot/how-to/deployment/traditional-deployment.html) — 확인 2026-10-22
- 소스 대조 · 실행: `spring-framework` v7.0.9 — `AbstractBeanDefinition#overrideFrom`, `RootBeanDefinition`, `AbstractBeanFactory`(`doGetBean`, `getMergedBeanDefinition`), `DefaultListableBeanFactory`, `BeanFactoryUtils`, `ConfigurationClassBeanDefinitionReader`, `ClassPathBeanDefinitionScanner`, `AbstractApplicationContext#setParent`, `FrameworkServlet` / `spring-boot` v4.1.1 — `SpringApplicationBuilder`, `ChildManagementContextInitializer`, `ManagementContextFactory`

---

⬅️ 이전: [[02-14_Conditional과_조건부_빈|02-14 @Conditional과 조건부 빈 등록]] · 🗺 [[02-00_IoC_컨테이너_개요|파트 지도]] · ➡️ 다음: [[02-16_refresh_완전_해부|02-16 ApplicationContext.refresh() 완전 해부]]
