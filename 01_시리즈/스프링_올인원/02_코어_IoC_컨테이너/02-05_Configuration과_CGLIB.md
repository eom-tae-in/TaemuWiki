---
id: "02-05"
title: "@Configuration의 비밀: CGLIB과 proxyBeanMethods"
part: "02 IoC 컨테이너 — 스프링의 심장"
track: "코어"
type: chapter
level: 심화
status: 완료
animation: 완료
star: false
verified: 2026-10-22
versions: "Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/core]
---

# 02-05. @Configuration의 비밀: CGLIB과 proxyBeanMethods

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: `@Bean` 메서드를 두 번 호출했는데 왜 같은 객체가 나올까?
>
> 이 장을 마치면,
> - `@Configuration` 클래스가 **언제, 누구에 의해** CGLIB 자식 클래스로 바뀌는지 설명할 수 있어요
> - `BeanMethodInterceptor`가 '컨테이너의 호출'과 '내 코드의 호출'을 **어떻게 구분하는지** 소스 수준으로 말할 수 있어요
> - full 모드와 lite 모드(`proxyBeanMethods = false`, `@Component` 안의 `@Bean`)를 구분하고 **상황에 맞게 고를 수 있어요**
> - `BeanFactoryPostProcessor`를 반환하는 `@Bean`을 왜 `static`으로 선언해야 하는지 **설명하고 고칠 수 있어요**
>
> ⏱ 35분 · 난이도 🔴 심화 · 선수 지식: [[02-02_IoC와_DI|02-02 IoC와 DI]], [[01-04_프록시_기술|01-04 프록시 기술]] (몰라도 읽을 수 있어요) · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-10-22)

> **한 줄 요약**: `@Configuration` 클래스는 컨테이너가 시작될 때 **CGLIB 자식 클래스로 바꿔치기**되고, 그 자식 클래스가 `@Bean` 메서드 호출을 가로채 "컨테이너가 부른 거면 진짜 메서드를, 내 코드가 부른 거면 컨테이너에 이미 있는 빈을" 돌려줘요.

🗺 **지금 어디쯤?** `스프링 코어` › `02 IoC 컨테이너` › **@Configuration의 비밀** — 앞 장에서 빈을 등록하는 여러 방법을 봤어요. 이 장에서는 그중 `@Configuration` + `@Bean`에 숨은 장치를 열어 봐요. 다음 장에서는 `@Bean`을 쓰지 않고 클래스를 자동으로 찾아내는 **컴포넌트 스캔**을 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **`@Bean` 메서드** | "이 메서드가 돌려주는 객체를 빈으로 등록해 줘"라고 표시한 메서드. 컨테이너가 **팩토리 메서드**(객체를 만들어 주는 메서드)로 써요 |
| **CGLIB** | 실행 중에 어떤 클래스의 **자식 클래스(서브클래스)를 바이트코드로 만들어 내는** 라이브러리. 스프링은 `org.springframework.cglib`로 내장해 써요 |
| **프록시(proxy)** | 진짜 객체 앞에 서서 호출을 **대신 받아 주는** 객체. 여기서는 "AppConfig인 척하는 자식 클래스" |
| **인터셉터(interceptor)** | 메서드 호출을 중간에서 **가로채** 다른 일을 하거나 그대로 통과시키는 코드 |
| **빈 메서드 간 참조(inter-bean reference)** | `@Bean` 메서드 안에서 다른 `@Bean` 메서드를 **직접 호출**해 의존성을 연결하는 것 |
| **full 모드 / lite 모드** | `@Bean` 메서드 호출을 가로채는 처리(CGLIB)가 **있는** 설정 / **없는** 설정 |
| **BeanFactoryPostProcessor (BFPP)** | 빈 객체를 만들기 **전에** 빈 설계도(BeanDefinition)를 고치는 확장 지점. 자세히: [[02-12_컨테이너_확장_포인트\|02-12]] |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ [[02-02_IoC와_DI|02-02]]에서 만든 `AppConfig`에, 메뉴판에 VIP 할인가를 보여 주는 `MenuService`가 추가됐어요. `MenuService`도 할인 정책이 필요하니 `discountPolicy()`를 불러요.

```java
public class AppConfig {
    public DiscountPolicy discountPolicy() { return new FixedDiscountPolicy(); }
    public OrderService orderService()     { return new OrderService(discountPolicy()); } // ① 호출
    public MenuService menuService()       { return new MenuService(discountPolicy()); }  // ② 또 호출
}
```

순수 Java라면 `discountPolicy()`를 부를 때마다 `new`가 실행돼요. 컨테이너가 빈으로 등록할 때 한 번, ①에서 한 번, ②에서 한 번 — **할인 정책 객체가 3개** 생겨요. 이게 왜 문제일까요?

1. **싱글톤이 깨진다** — `OrderService`와 `MenuService`가 서로 다른 정책 객체를 들고 있어요. 커넥션 풀을 가진 외부 API 클라이언트였다면 자원이 그만큼 중복돼요.
2. **컨테이너 관리 밖의 객체가 섞인다** — ①②에서 만든 객체는 컨테이너가 모르는 객체예요. 컨테이너 빈에 적용되는 AOP 프록시(`@Transactional` 등)나 생명주기 콜백이 **이 객체들에는 적용되지 않아요**.
3. **티가 안 난다** — 컴파일도 실행도 돼요. 버그는 늦게, 엉뚱한 모습으로 나타나요.

**해결 아이디어**: `discountPolicy()`를 부르면 **곧바로 `new`를 실행하지 말고, 먼저 컨테이너에 "이미 만든 거 있어?"라고 물어보게** 하면 돼요. 그런데 남의 메서드 호출에 끼어들려면? 그 클래스를 **상속해서 메서드를 덮어쓰면(override)** 돼요. 스프링은 이 자식 클래스를 CGLIB로 **자동으로** 만들어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 매니저(컨테이너)는 사장님이 써 준 **조립 지시서**(`AppConfig`)대로 직원을 뽑아요. 지시서에는 "할인 담당 직원을 뽑는다"는 줄이 있고, "주문 담당에게 할인 담당을 붙여 준다", "메뉴판 담당에게도 할인 담당을 붙여 준다"는 줄에서 또 "할인 담당을 뽑는다"를 불러요. 글자 그대로 따르면 할인 담당이 세 명 뽑혀요.
>
> 그래서 매니저는 지시서를 그대로 쓰지 않고 **비서가 붙은 지시서**로 바꿔 둬요. 지시서의 "할인 담당을 뽑는다" 줄이 실행될 때마다 비서(인터셉터)가 먼저 확인해요. "**매니저님이 지금 직접 뽑으시는 중이면** 지시대로 뽑으세요. **다른 줄 안에서 부른 거면** 직원 명부에 이미 있는 그 사람을 보내 드릴게요."
>
> 결과적으로 할인 담당은 한 명이고, 주문 담당과 메뉴판 담당은 **같은 사람**과 일해요.
>
> **비유와 실제가 다른 점**: 실제로는 지시서 '사본'이 아니라 바이트코드로 만든 **자식 클래스**(`AppConfig$$SpringCGLIB$$0`)예요. 비서가 "매니저가 직접 부르는 중인지"를 아는 방법은 직감이 아니라 **스레드에 붙여 둔 표시**(`ThreadLocal`)이고, 명부를 찾는 기준은 **빈 이름(= 메서드 이름)이에요**.

---

## 4. 🟢 핵심 개념과 동작 원리

![[02-05-configuration-cglib.svg]]

그림의 순서를 따라가 볼게요.

1. **자식 클래스로 바꿔 등록** — 컨테이너가 시작되면(`refresh()`) 빈을 만들기 전에 `ConfigurationClassPostProcessor`가 `AppConfig` 빈 설계도의 클래스를 CGLIB로 만든 `AppConfig$$SpringCGLIB$$0`으로 **교체**해요. 이 자식 클래스는 모든 `@Bean` 메서드를 덮어쓰고, 호출이 오면 `BeanMethodInterceptor`에게 넘겨요.
2. **컨테이너가 `discountPolicy()`를 호출** — 빈을 만들 차례가 되면 컨테이너가 팩토리 메서드 `discountPolicy()`를 불러요. 인터셉터는 "**컨테이너가 이 빈을 만들려고 부른 호출**"임을 확인하고 부모의 진짜 메서드를 실행해요(`super.discountPolicy()`). `FixedDiscountPolicy` \#1이 만들어져 싱글톤 저장소에 들어가요.
3. **컨테이너가 `orderService()`를 호출** — 이것도 컨테이너의 호출이라 진짜 메서드가 실행돼요. 그런데 진짜 메서드 **안에서** `discountPolicy()`를 다시 불러요.
4. **인터셉터가 가로챔** — 이번 `discountPolicy()` 호출은 컨테이너가 `discountPolicy` 빈을 만들려고 부른 게 아니에요(지금 컨테이너가 만드는 중인 건 `orderService`예요). 그래서 인터셉터는 진짜 메서드를 실행하지 않고 `beanFactory.getBean("discountPolicy")`로 **컨테이너에 물어봐요**.
5. **같은 객체 반환** — 컨테이너에는 이미 \#1이 있으니 그걸 돌려줘요. `new FixedDiscountPolicy()`는 **딱 한 번** 실행되고, `OrderService`와 컨테이너가 **같은 객체**를 공유해요. 이렇게 CGLIB 처리가 적용된 설정을 **full 모드**라고 불러요.

> [!info]- 💡 잠깐, `orderService`가 `discountPolicy`보다 먼저 만들어지면요?
> 결과는 같아요. 4번의 `getBean("discountPolicy")` 시점에 빈이 없으면 컨테이너가 그 자리에서 만들기 시작하고, '지금 `discountPolicy` 팩토리 메서드를 부르는 중'이라고 표시한 뒤 호출하므로 인터셉터는 진짜 메서드를 실행해요. 어느 순서든 **진짜 메서드는 컨테이너가 부를 때만** 실행돼요.

### 4.1 full 모드와 lite 모드

모든 `@Bean`이 이렇게 처리되는 건 아니에요. 스프링은 설정 클래스를 두 종류로 나눠요.

| 구분 | **full 모드** | **lite 모드** |
|---|---|---|
| 어떤 클래스? | `@Configuration` (기본값 `proxyBeanMethods = true`) | `@Configuration(proxyBeanMethods = false)`, `@Component`·`@ComponentScan`·`@Import`·`@ImportResource`가 붙은 클래스나 `@Bean` 메서드만 있는 클래스 |
| CGLIB 자식 클래스 | 만들어요 | 만들지 않아요 (클래스 그대로) |
| `@Bean` 메서드끼리 직접 호출하면 | 가로채서 **컨테이너의 빈**을 돌려줌 | **평범한 자바 호출** — 부를 때마다 새 객체 |
| 클래스·메서드 제약 | 클래스 `final` 금지, 인스턴스 `@Bean` 메서드 `private`·`final` 금지 | 제약 없음 |
| 의존성 연결 방법 | 메서드 호출 또는 `@Bean` 메서드 파라미터 | **`@Bean` 메서드 파라미터**(또는 생성자 주입)만 |

중요한 점은 lite 모드에서도 **컨테이너에 등록된 빈 자체는 똑같이 싱글톤**이라는 거예요. 달라지는 건 오직 "**메서드를 직접 호출했을 때**"뿐이에요. 그래서 lite 모드에서는 의존성을 호출로 가져오지 말고 `orderService(DiscountPolicy discountPolicy)`처럼 **파라미터로 받아야** 해요(5.3). 그러면 컨테이너가 [[02-08_주입_대상_결정_규칙|02-08]]의 규칙대로 같은 싱글톤을 넣어 줘요.

### 4.2 왜 Spring Boot 자동 구성은 lite 모드를 쓸까

Spring Boot의 자동 구성 클래스에 붙는 `@AutoConfiguration`은 이렇게 정의돼 있어요.

```java
@Configuration(proxyBeanMethods = false)
@AutoConfigureBefore
@AutoConfigureAfter
public @interface AutoConfiguration { ... }
```

자바독에도 "자동 구성 클래스는 `proxyBeanMethods`가 **항상 `false`인** `@Configuration`"이라고 적혀 있어요. 이유는 세 가지예요.

- **시작 시간과 메모리** — 자동 구성 클래스는 수백 개예요. 그 전부에 자식 클래스를 생성하지 않으면 시작이 빨라지고 메모리를 덜 써요. Boot 2.2 릴리스 노트에 "`proxyBeanMethods=false`를 써서 시작 시간과 메모리 사용을 줄였다"고 적혀 있어요.
- **제약이 사라짐** — CGLIB이 필요 없으니 클래스를 `final`로 선언할 수 있어요. 실제로 Boot 4.1의 `DataSourceAutoConfiguration`, `PropertyPlaceholderAutoConfiguration`은 `public final class`예요.
- **파라미터 주입이 더 명확** — 자동 구성의 `@Bean` 메서드들은 원래 서로 직접 부르지 않고 파라미터로 받도록 짜여 있어요. 가로챌 일이 없으니 CGLIB은 비용만 들어요.

---

## 5. 🟡 코드로 보기

> 아래 예제는 같은 패키지 안에 있다고 가정하고 `package`·`import`는 생략했어요. 도메인(`Member`, `Menu`, `DiscountPolicy` …)은 [[02-02_IoC와_DI|02-02]] 5.1과 같아요.

### 5.1 1단계 — CGLIB이 하는 일을 손으로 흉내 내기 (순수 Java)

CGLIB이 실행 중에 만들어 주는 자식 클래스를 **직접 써 보면** 원리가 바로 보여요. 이 코드는 스프링 없이 `java ConfigProxyDemo.java`로 실행돼요(Java 21에서 실행 확인).

```java
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public class ConfigProxyDemo {
    interface DiscountPolicy { int discount(int price); }

    static class FixedDiscountPolicy implements DiscountPolicy {
        static int created = 0;
        FixedDiscountPolicy() { System.out.println("  FixedDiscountPolicy 생성 #" + (++created)); }
        public int discount(int price) { return 1_000; }
    }

    record OrderService(DiscountPolicy policy) {}
    record MenuService(DiscountPolicy policy) {}

    // ① 우리가 작성한 설정 클래스 — 평범한 자바 메서드 호출
    static class AppConfig {
        DiscountPolicy discountPolicy() { return new FixedDiscountPolicy(); }
        OrderService orderService() { return new OrderService(discountPolicy()); }
        MenuService menuService() { return new MenuService(discountPolicy()); }
    }

    // ② CGLIB가 실행 중에 만들어 주는 '자식 클래스'를 손으로 흉내 낸 것
    static class AppConfigEnhanced extends AppConfig {
        private final Map<String, Object> singletons = new HashMap<>(); // 컨테이너의 싱글톤 저장소 역할

        private Object getOrCreate(String beanName, Supplier<Object> realMethod) {
            Object bean = singletons.get(beanName);       // ③ 먼저 저장소를 본다
            if (bean == null) {
                bean = realMethod.get();                   // ④ 없을 때만 부모(진짜) 메서드 실행
                singletons.put(beanName, bean);
            }
            return bean;
        }

        @Override DiscountPolicy discountPolicy() {
            return (DiscountPolicy) getOrCreate("discountPolicy", super::discountPolicy);
        }
        @Override OrderService orderService() {
            return (OrderService) getOrCreate("orderService", super::orderService);
        }
        @Override MenuService menuService() {
            return (MenuService) getOrCreate("menuService", super::menuService);
        }
    }

    public static void main(String[] args) {
        System.out.println("[가로채기 없음]");
        AppConfig plain = new AppConfig();
        OrderService o1 = plain.orderService();
        MenuService m1 = plain.menuService();
        System.out.println("  같은 정책 객체? " + (o1.policy() == m1.policy()));

        System.out.println("[가로채기 있음]");
        FixedDiscountPolicy.created = 0;
        AppConfig enhanced = new AppConfigEnhanced();             // ⑤ 타입은 AppConfig 그대로
        OrderService o2 = enhanced.orderService();
        MenuService m2 = enhanced.menuService();
        System.out.println("  같은 정책 객체? " + (o2.policy() == m2.policy()));
        System.out.println("  같은 정책 객체? " + (o2.policy() == enhanced.discountPolicy()));
    }
}
```

실제 출력이에요.

```
[가로채기 없음]
  FixedDiscountPolicy 생성 #1
  FixedDiscountPolicy 생성 #2
  같은 정책 객체? false
[가로채기 있음]
  FixedDiscountPolicy 생성 #1
  같은 정책 객체? true
  같은 정책 객체? true
```

① 가로채기가 없으면 부른 횟수만큼 객체가 생겨요. 스프링 lite 모드의 직접 호출과 같은 동작이에요.
② 자식 클래스가 `@Bean` 메서드를 전부 덮어써요. CGLIB은 이런 클래스를 바이트코드로 바로 만들어요.
③ 먼저 저장소를 봐요. 스프링에서는 이 자리가 `beanFactory.getBean(빈 이름)`이에요.
④ 없을 때만 `super`의 진짜 메서드를 실행해요. 진짜 `orderService()` 안의 `discountPolicy()` 호출도 동적 바인딩 때문에 **덮어쓴 버전**으로 가요.
⑤ 쓰는 쪽은 여전히 `AppConfig` 타입이라 바꿔치기가 티 나지 않아요. (진짜 `BeanMethodInterceptor`는 "컨테이너가 부른 호출인지"까지 구분해요 — 8장 🔬 2)

### 5.2 2단계 — 스프링에서 직접 확인하기

```java
public class MenuService {
    private final DiscountPolicy discountPolicy;

    public MenuService(DiscountPolicy discountPolicy) {
        this.discountPolicy = discountPolicy;
    }

    // 메뉴판에 보여 줄 VIP 할인가
    public int vipPrice(Menu menu) {
        return menu.price() - discountPolicy.discount(new Member("VIP 손님", Grade.VIP), menu.price());
    }

    DiscountPolicy discountPolicy() { return discountPolicy; }   // 확인용
}

// OrderService에도 확인용 메서드를 하나 추가했다고 가정해요:
//   DiscountPolicy discountPolicy() { return discountPolicy; }

@Configuration
public class AppConfig {
    @Bean
    public DiscountPolicy discountPolicy() {
        System.out.println("discountPolicy() 실행");      // ① 실제로 몇 번 실행되나
        return new FixedDiscountPolicy();
    }

    @Bean
    public OrderService orderService() {
        return new OrderService(discountPolicy());        // ② 직접 호출
    }

    @Bean
    public MenuService menuService() {
        return new MenuService(discountPolicy());         // ③ 또 직접 호출
    }
}

public class CafeApp {
    public static void main(String[] args) {
        try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
            DiscountPolicy policy = context.getBean(DiscountPolicy.class);
            OrderService orderService = context.getBean(OrderService.class);
            MenuService menuService = context.getBean(MenuService.class);

            System.out.println(context.getBean(AppConfig.class).getClass().getSimpleName()); // ④
            System.out.println(policy == orderService.discountPolicy());
            System.out.println(policy == menuService.discountPolicy());
        }
    }
}
// 출력:
// discountPolicy() 실행
// AppConfig$$SpringCGLIB$$0
// true
// true
```

① 컨테이너가 `discountPolicy` 빈을 만들 때 **한 번만** 출력돼요. ②③의 호출은 인터셉터가 가로채 컨테이너의 빈을 돌려줬기 때문이에요.
④ 컨테이너에서 꺼낸 설정 객체의 클래스 이름이 `AppConfig$$SpringCGLIB$$0`이에요. 이름 규칙은 `SpringNamingPolicy`가 정해요: 원래 클래스 이름 + `$$SpringCGLIB$$` + 번호.

이제 `@Configuration`을 `@Configuration(proxyBeanMethods = false)`로 바꾸고 다시 실행하면 출력이 이렇게 바뀌어요.

```
discountPolicy() 실행
discountPolicy() 실행
discountPolicy() 실행
AppConfig
false
false
```

컨테이너가 빈을 만들 때 한 번, ②에서 한 번, ③에서 한 번 — 세 번이에요. 컨테이너의 `discountPolicy` 빈과 서비스들이 들고 있는 정책이 **모두 다른 객체**가 됐어요.

### 5.3 3단계 — 실무 모습: 어느 모드에서도 안전한 설정

실무에서는 **`@Bean` 메서드끼리 직접 호출하지 않고 파라미터로 받는** 습관을 들이면 모드를 신경 쓸 필요가 없어요.

```java
@Configuration(proxyBeanMethods = false)                  // ① CGLIB 없이도 안전
public class DiscountConfig {

    @Bean
    public DiscountPolicy discountPolicy() {
        return new RateDiscountPolicy();
    }

    @Bean
    public OrderService orderService(DiscountPolicy discountPolicy) {   // ② 컨테이너가 넣어 줌
        return new OrderService(discountPolicy);
    }

    // menuService(DiscountPolicy discountPolicy)도 같은 방식 → 같은 싱글톤을 받음
}
```

① 메서드끼리 부르지 않으니 가로챌 필요가 없어요. 자식 클래스를 만들지 않아 시작이 가볍고, 클래스를 `final`로 둘 수도 있어요.
② `@Bean` 메서드 파라미터는 컨테이너가 **의존성 주입 규칙**으로 채워요.

### 5.4 4단계 — `static @Bean`이 필요한 경우

`PropertySourcesPlaceholderConfigurer`처럼 **`BeanFactoryPostProcessor`를 반환하는 `@Bean`은** `static`으로 선언해요.

```java
@Configuration
public class CafePropertyConfig {

    @Value("${cafe.discount.rate:10}")              // ① 이 설정 클래스 자신의 @Value
    private int rate;

    @Bean
    public static PropertySourcesPlaceholderConfigurer placeholderConfigurer() {   // ② static
        return new PropertySourcesPlaceholderConfigurer();
    }

    @Bean
    public DiscountPolicy discountPolicy() {
        System.out.println("정률 할인 " + rate + "%");
        return new RateDiscountPolicy();
    }
}
// 출력: 정률 할인 10%
```

② BFPP는 빈 설계도를 고치는 단계에서 **훨씬 먼저** 만들어져야 해요. `static`이 아니면 이 메서드를 부르려고 `CafePropertyConfig` 객체부터 만드는데, 그때는 `@Value`를 처리하는 `AutowiredAnnotationBeanPostProcessor`가 아직 등록 전이에요. 그래서 ①이 채워지지 않아 "정률 할인 0%"가 출력돼요. `static`이면 객체 없이 바로 부를 수 있어요. 스프링은 이 실수에 INFO 로그("Add the 'static' modifier to this method …")를 남겨요. 단, `static` 메서드는 덮어쓸 수 없어 **가로채기 대상이 아니에요**.

> [!example] 🧪 직접 해보기
> 1. 5.2의 코드를 Spring Boot 4.1 프로젝트에 넣고 설정 객체들의 클래스 이름을 출력해 보세요. 메인 클래스도 `@SpringBootConfiguration` → `@Configuration`이라 `CafeApplication$$SpringCGLIB$$0`으로 나와요.
> 2. `AppConfig`에 `final`을 붙이면 `@Configuration class 'AppConfig' may not be final.`로, `@Bean` 메서드를 `private`으로 바꾸면 `@Bean method 'discountPolicy' must not be private or final`로 시작이 실패해요. 자식 클래스가 덮어쓸 수 없기 때문이에요.
> 3. `proxyBeanMethods = false`로 바꾸면 `final`이어도 잘 떠요. 대신 5.2의 비교가 `false`로 바뀌어요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`@Configuration`이 없으면 `@Bean` 빈은 싱글톤이 아니다"
> **왜 그렇게 생각하기 쉬울까?** "`@Configuration`이 싱글톤을 보장한다"는 설명을 반만 기억해서요.
> ✅ **사실**: lite 모드든 full 모드든 **컨테이너에 등록된 빈은 똑같이 싱글톤**이에요. `getBean()`이나 주입으로 받으면 항상 같은 객체예요. 차이는 **`@Bean` 메서드를 자바 코드로 직접 불렀을 때** 가로채느냐 마느냐뿐이에요. 공식 문서도 lite 모드의 직접 호출을 "평범한 메서드 호출처럼 동작해 매번 새 인스턴스를 만든다"고 설명해요.

> [!failure] ❌ 오해 2: "CGLIB 프록시는 `@Bean`이 반환한 빈을 감싸는 것이다"
> **왜 그렇게 생각하기 쉬울까?** '프록시'라는 말을 들으면 `@Transactional`처럼 빈을 감싸는 AOP 프록시가 먼저 떠올라서요.
> ✅ **사실**: 이 장의 CGLIB 자식 클래스는 **설정 클래스(`AppConfig`) 자신**을 대신해요. `@Bean`이 반환한 `FixedDiscountPolicy`는 감싸지지 않은 그대로예요. 빈을 감싸는 AOP 프록시는 완전히 다른 장치(`BeanPostProcessor`)가 만들어요. 자세히: [[04-03_스프링_AOP_구조|04-03]]

> [!failure] ❌ 오해 3: "`proxyBeanMethods = false`가 항상 더 좋다(빠르니까)"
> **왜 그렇게 생각하기 쉬울까?** Boot가 전부 `false`로 쓰고, 성능 이점이 강조되니까요.
> ✅ **사실**: `false`는 "**`@Bean` 메서드끼리 직접 부르지 않는다**"는 약속을 지킬 때만 안전해요. 기존 설정 클래스에 직접 호출이 남아 있는데 `false`로 바꾸면, 컴파일 오류도 시작 오류도 없이 **객체가 조용히 중복**돼요(5.2). 바꾸기 전에 직접 호출을 파라미터 주입으로 먼저 고치세요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: lite 모드에서 `@Bean` 메서드를 직접 호출
> **증상**: `@Component` 클래스 안에 `@Bean`을 두거나 `proxyBeanMethods = false`로 바꾼 뒤, 외부 결제 API 클라이언트가 두 개 생기고 그중 하나에는 재시도·로깅 같은 AOP가 적용되지 않아요.
> **원인**: lite 모드에서는 `paymentClient()` 호출이 평범한 자바 호출이라, 컨테이너 밖에서 `new`된 객체가 다른 빈에 들어가요.
> **해결**: 필요한 빈은 **`@Bean` 메서드 파라미터로 받으세요**. 직접 호출이 꼭 필요하면 그 클래스는 `@Configuration`(full 모드)으로 두세요.

> [!warning] ⚠️ 함정 2: BFPP를 반환하는 `@Bean`을 `static`으로 안 함
> **증상**: 그 설정 클래스의 `@Value`·`@Autowired` 필드가 `null`/`0`이에요. 로그에 "is non-static and returns an object assignable to Spring's BeanFactoryPostProcessor interface"라는 INFO가 있어요.
> **원인**: BFPP를 만들기 위해 설정 클래스 객체가 너무 일찍 생성돼, 애노테이션 처리기가 적용되지 않았어요(5.4).
> **해결**: 메서드에 `static`을 붙이세요. `BeanPostProcessor`를 반환하는 `@Bean`도 같은 이유로 `static`이 권장돼요.

**베스트 프랙티스**

- **의존성은 `@Bean` 메서드 파라미터로** — full이든 lite든 똑같이 정확하고, 어떤 빈이 필요한지 시그니처에 드러나요.
- **내 애플리케이션 설정**: 기본 `@Configuration`을 그대로 써도 괜찮아요. 시작 시간이 중요하고 직접 호출이 없다면 `proxyBeanMethods = false`로.
- **라이브러리·자동 구성**: `@AutoConfiguration` 또는 `@Configuration(proxyBeanMethods = false)` + 파라미터 주입이 표준이에요.
- **BFPP·BPP를 반환하는 `@Bean`은 `static`** — Boot의 `PropertyPlaceholderAutoConfiguration`도 `static` `@Bean`으로 `PropertySourcesPlaceholderConfigurer`를 등록해요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Framework 7.0.9 소스**로 "언제 바꾸고, 어떻게 가로채는지"를 따라가 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — 언제, 누가 자식 클래스로 바꾸나 (펼치기)
> `ConfigurationClassPostProcessor`는 `BeanDefinitionRegistryPostProcessor`(BFPP의 한 종류)이자 `PriorityOrdered`예요. `AnnotationConfigApplicationContext`를 만들 때 `AnnotationConfigUtils.registerAnnotationConfigProcessors()`가 등록해 두고, `refresh()`의 `invokeBeanFactoryPostProcessors` 단계에서 두 번 불려요.
>
> 1. `postProcessBeanDefinitionRegistry()` → `processConfigBeanDefinitions()` — 설정 클래스를 파싱해 `@Bean`·`@ComponentScan`·`@Import`로부터 빈 설계도를 등록하고, 각 설정 클래스에 `full`/`lite` 표시를 붙여요.
> 2. `postProcessBeanFactory()` → **`enhanceConfigurationClasses()`** — `full` 표시가 붙은 설계도만 골라 클래스를 바꿔요.
>
> ```java
> ConfigurationClassEnhancer enhancer = new ConfigurationClassEnhancer();
> for (Map.Entry<String, AbstractBeanDefinition> entry : configBeanDefs.entrySet()) {
>     AbstractBeanDefinition beanDef = entry.getValue();
>     Class<?> configClass = beanDef.getBeanClass();
>     Class<?> enhancedClass = enhancer.enhance(configClass, this.beanClassLoader);
>     if (configClass != enhancedClass) {
>         beanDef.setBeanClass(enhancedClass);   // 설계도의 클래스를 자식 클래스로 교체
>     }
> }
> ```
>
> 핵심은 **객체가 아니라 설계도(BeanDefinition)의 클래스를 바꾼다**는 점이에요. 빈 객체는 아직 없고, 나중에 컨테이너가 이 설계도로 `AppConfig$$SpringCGLIB$$0` 인스턴스를 평범하게 만들어요. 그 전에 싱글톤이 이미 만들어졌다면 "Cannot enhance @Configuration bean definition … created too early" WARN을 남기고 건너뛰어요.
>
> 📁 `spring-context/.../annotation/ConfigurationClassPostProcessor.java`, `.../annotation/AnnotationConfigUtils.java`

> [!info]- 🔬 소스 코드로 확인 2 — `BeanMethodInterceptor`는 호출자를 어떻게 구분할까 (펼치기)
> `ConfigurationClassEnhancer.enhance()`는 CGLIB `Enhancer`로 자식 클래스를 만들며 세 개의 콜백을 걸어요.
> ```java
> static final Callback[] CALLBACKS = new Callback[] {
>         new BeanMethodInterceptor(),            // @Bean 메서드 가로채기
>         new BeanFactoryAwareMethodInterceptor(), // setBeanFactory() 가로채기 → $$beanFactory 필드에 저장
>         NoOp.INSTANCE                           // 나머지 메서드는 그대로
> };
> ```
> 자식 클래스는 `EnhancedConfiguration`(= `BeanFactoryAware`) 인터페이스를 구현하고 `$$beanFactory`라는 public 필드를 가져요. 컨테이너가 `setBeanFactory()`를 부르면 그 필드에 `BeanFactory`가 저장되고, 인터셉터는 이 필드로 컨테이너에 접근해요.
>
> `BeanMethodInterceptor.intercept()`의 핵심 분기예요.
> ```java
> if (isCurrentlyInvokedFactoryMethod(beanMethod)) {
>     // 컨테이너가 이 빈을 만들려고 부름 → 진짜 메서드 실행
>     return cglibMethodProxy.invokeSuper(enhancedConfigInstance, beanMethodArgs);
> }
> // 사용자 코드의 호출 → 컨테이너에서 꺼내기
> return resolveBeanReference(beanMethod, beanMethodArgs, beanFactory, beanName);
> ```
> `isCurrentlyInvokedFactoryMethod()`는 `SimpleInstantiationStrategy.getCurrentlyInvokedFactoryMethod()`와 메서드 이름·파라미터 타입을 비교해요. 이 값은 `ThreadLocal<Method>`이고, 컨테이너가 팩토리 메서드를 실행할 때 `instantiateWithFactoryMethod()`가 "지금 이 메서드를 부르는 중"이라고 표시했다가 끝나면 이전 값으로 되돌려요. 그래서 `orderService()` 실행 중 안쪽에서 불린 `discountPolicy()`는 표시와 이름이 달라 **사용자 호출**로 판정돼요.
>
> `resolveBeanReference()`는 `beanFactory.getBean(beanName)`으로 빈을 꺼내고, 바깥 팩토리 메서드(`orderService`)가 이 빈(`discountPolicy`)에 의존한다고 `registerDependentBean()`으로 기록해요. 이 기록 덕분에 종료할 때 의존하는 빈이 먼저 정리돼요. 반환값이 `FactoryBean`이면 `getObject()`를 가로채는 별도 프록시를 만드는 분기도 있어요.
>
> 📁 `spring-context/.../annotation/ConfigurationClassEnhancer.java`, `spring-beans/.../support/SimpleInstantiationStrategy.java`

> [!info]- 🔬 소스 코드로 확인 3 — full과 lite는 어디서 판정할까 (펼치기)
> `ConfigurationClassUtils.checkConfigurationClassCandidate()`가 설계도에 속성을 붙여요.
> ```java
> Map<String, @Nullable Object> config = metadata.getAnnotationAttributes(Configuration.class.getName());
> if (config != null && !Boolean.FALSE.equals(config.get("proxyBeanMethods"))) {
>     beanDef.setAttribute(CONFIGURATION_CLASS_ATTRIBUTE, CONFIGURATION_CLASS_FULL);   // "full"
> }
> else if (config != null || Boolean.TRUE.equals(beanDef.getAttribute(CANDIDATE_ATTRIBUTE)) ||
>         isConfigurationCandidate(metadata)) {
>     beanDef.setAttribute(CONFIGURATION_CLASS_ATTRIBUTE, CONFIGURATION_CLASS_LITE);   // "lite"
> }
> ```
> `isConfigurationCandidate()`는 인터페이스가 아니면서 `@Component`·`@ComponentScan`·`@Import`·`@ImportResource` 중 하나가 붙었거나 `@Bean` 메서드가 있는 클래스를 lite 후보로 봐요. `@Service`·`@Repository`도 `@Component`를 메타 애노테이션으로 가지므로 lite예요.
>
> 검증도 같은 기준이에요. `ConfigurationClass.validate()`는 full인데 `final`인 클래스에 `FinalConfigurationProblem`을, `BeanMethod.validate()`는 `private`·`final` 인스턴스 `@Bean` 메서드에 `NonOverridableMethodError`를 보고해요. `static` `@Bean`은 검증에서 빠져요.
>
> 📁 `spring-context/.../annotation/ConfigurationClassUtils.java`, `.../annotation/ConfigurationClass.java`, `.../annotation/BeanMethod.java`

> [!info]- 🔬 설계 의도 — 왜 '상속'으로 풀었고, AOT에서는 어떻게 할까 (펼치기)
> - **JavaConfig의 약속**: `@Bean` 자바독은 빈 메서드 간 참조가 `getBean()`처럼 "스코프와 AOP 의미를 존중하도록 보장된다"고 해요. 인터페이스 없는 클래스의 메서드 호출을 가로채는 방법이 **상속(CGLIB)이고**, 그 대가가 `final`·`private` 금지예요.
> - **내부 호출도 잡힘**: 일반 AOP 프록시는 `this.method()` 내부 호출을 못 잡지만([[04-06_프록시의_한계와_함정|04-06]]), 여기서는 객체 자체가 자식 클래스 인스턴스라 내부 호출도 덮어쓴 메서드로 가요.
> - **AOT**: `ConfigurationClassPostProcessor.processAheadOfTime()`이 full 설정 클래스용 코드를 빌드 시점에 만들어요. `SpringNamingPolicy` 자바독은 6.0부터 해시 대신 카운터(`$$SpringCGLIB$$0`)를 쓰는 이유를 "미리 생성된 프록시 클래스를 클래스패스에서 확실히 찾기 위해"라고 설명해요. 자세히: [[16-07_AOT와_네이티브_이미지|16-07]]

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Spring 3.0 | `@Configuration`·`@Bean`, `ConfigurationClassPostProcessor`·`ConfigurationClassEnhancer` 도입 | 별도 프로젝트였던 Spring JavaConfig가 코어로 들어옴. 처음부터 CGLIB 방식 |
> | Spring 3.2 | CGLIB 3.0·ASM 4.0을 스프링 안에 내장(inline) — 지금은 `spring-core`의 `org.springframework.cglib` 패키지 | CGLIB 의존성을 따로 추가할 필요가 없어짐 |
> | Spring 5.2 | **`proxyBeanMethods` 속성** 추가 | lite 모드를 `@Configuration`에서도 선택 가능 |
> | Boot 2.2 | Boot 자신의 `@Configuration` 클래스에 `proxyBeanMethods=false` 적용, `@SpringBootApplication`에도 같은 속성 | 시작 시간·메모리 절감 |
> | Boot 2.7 | `@AutoConfiguration` 도입 (항상 `proxyBeanMethods = false`) | 자동 구성 = lite가 규칙이 됨 |
> | Spring 6.0 | CGLIB 클래스 이름이 `$$EnhancerBySpringCGLIB$$해시` → `$$SpringCGLIB$$0`, AOT 지원, `enforceUniqueMethods` 속성 | 미리 생성한 프록시 클래스를 찾기 쉬워짐 |
> | Spring 7.0 | `enforceUniqueMethods` deprecated — `@Bean` 메서드는 항상 이름이 유일해야 함 | 오버로딩된 `@Bean` 메서드 대신 `Optional`/`ObjectProvider` 파라미터 권장 |
>
> 흐름은 "직접 호출을 마법으로 지켜 주던 시대" → "파라미터 주입으로 마법 없이도 정확한 시대"예요. full은 지금도 기본값이지만 라이브러리 코드는 lite가 표준이에요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - `@Configuration` 클래스는 `refresh()` 초반에 `ConfigurationClassPostProcessor`가 **설계도의 클래스를 CGLIB 자식 클래스로 교체**해요.
> - 자식 클래스의 `BeanMethodInterceptor`는 **컨테이너가 부른 호출이면 진짜 메서드, 내 코드가 부른 호출이면 `getBean()`으로** 처리해요. 그래서 두 번 불러도 같은 객체예요.
> - **lite 모드**(`proxyBeanMethods = false`, `@Component` 안의 `@Bean`)는 가로채기가 없어요. 빈은 여전히 싱글톤이지만 직접 호출은 새 객체를 만들어요 → **파라미터로 받으세요**.
> - BFPP·BPP를 반환하는 `@Bean`은 **`static`**.
> - 🔑 **한 문장 암기**: "**@Bean을 직접 부르면 full은 컨테이너에 묻고, lite는 new 한다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[02-02_IoC와_DI|02-02 IoC와 DI]] (5.3의 💡 질문이 이 장의 출발점), [[01-04_프록시_기술|01-04 프록시 기술(CGLIB)]], [[02-04_빈_등록_방법_총정리|02-04 빈 등록 방법]]
- 이 장을 기반으로 하는 개념: [[02-08_주입_대상_결정_규칙|02-08 파라미터 주입 규칙]] → [[02-12_컨테이너_확장_포인트|02-12 BFPP·BPP]] → [[02-16_refresh_완전_해부|02-16 refresh() 해부]] → [[05-05_자동_구성의_원리|05-05 자동 구성의 원리]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 아래 코드의 출력은? (`Counter`는 생성될 때마다 `"new"`를 출력해요.)

```java
@Component
public class CafeBeans {
    @Bean public Counter counter() { return new Counter(); }
    @Bean public Register register() { return new Register(counter()); }
}
// 컨테이너 시작 후 context.getBean(Register.class).counter() == context.getBean(Counter.class) 를 출력
```

> [!success]- 정답과 해설
> `new`가 **두 번** 출력되고, 마지막 비교는 **`false`예요**. `@Component` 클래스 안의 `@Bean`은 **lite 모드**라 가로채기가 없어요. 컨테이너가 `counter` 빈을 만들 때 한 번, `register()` 안의 직접 호출에서 한 번 `new`가 실행되고, `Register`는 컨테이너의 `counter` 빈이 아닌 다른 객체를 들고 있어요. 고치려면 `register(Counter counter)`처럼 파라미터로 받거나, 클래스를 `@Configuration`으로 바꾸세요.

**문제 2. (버그 찾기)** 아래 설정에서 `cafe.discount.rate=20`을 줬는데 로그에 `정률 할인 0%`가 찍혀요. 원인과 해결은?

```java
@Configuration
public class CafePropertyConfig {
    @Value("${cafe.discount.rate}") private int rate;

    @Bean
    public PropertySourcesPlaceholderConfigurer placeholderConfigurer() {
        return new PropertySourcesPlaceholderConfigurer();
    }

    @Bean
    public DiscountPolicy discountPolicy() {
        System.out.println("정률 할인 " + rate + "%");
        return new RateDiscountPolicy();
    }
}
```

> [!success]- 정답과 해설
> `placeholderConfigurer()`가 BFPP를 반환하는데 `static`이 아니에요. BFPP를 만들려고 `CafePropertyConfig` 인스턴스가 BFPP 단계에서 너무 일찍 생성됐고, 그때는 `@Value`를 처리할 `AutowiredAnnotationBeanPostProcessor`가 아직 등록 전이라 `rate`가 `0`으로 남았어요. 메서드를 **`public static`으로** 바꾸면 돼요. (Boot를 쓴다면 이 빈은 `PropertyPlaceholderAutoConfiguration`이 이미 등록해 주므로 지워도 돼요.)

---

## 12. 🎤 면접 질문

> [!question]- Q. `@Configuration` 안의 `@Bean` 메서드를 여러 번 호출해도 같은 객체가 나오는 이유는?
> `@Configuration` 클래스는 컨테이너 시작 시 `ConfigurationClassPostProcessor`가 빈 설계도의 클래스를 **CGLIB 자식 클래스**로 교체하기 때문입니다. 자식 클래스는 모든 `@Bean` 메서드를 덮어쓰고, `BeanMethodInterceptor`가 호출을 가로챕니다. 컨테이너가 빈을 생성하려고 부른 호출이면 원래 메서드를 실행하고, 사용자 코드에서 부른 호출이면 `beanFactory.getBean(빈 이름)`으로 이미 등록된 빈을 반환합니다. 예를 들어 `orderService()` 안에서 `discountPolicy()`를 불러도 컨테이너의 `discountPolicy` 싱글톤이 들어갑니다.
>
> ↳ **꼬리 질문**: 인터셉터는 '컨테이너의 호출'을 어떻게 아나요? → 컨테이너가 팩토리 메서드를 실행할 때 `SimpleInstantiationStrategy`의 `ThreadLocal`에 현재 메서드를 기록합니다. 인터셉터는 가로챈 메서드가 그 메서드와 같은지(이름·파라미터 타입) 비교합니다.

> [!question]- Q. `@Configuration`과 `@Component`에 `@Bean`을 선언하는 것의 차이는?
> `@Configuration`(기본)은 **full 모드**로 CGLIB 자식 클래스가 만들어져 `@Bean` 메서드 간 직접 호출이 컨테이너를 거칩니다. `@Component`에 선언한 `@Bean`은 **lite 모드**로, 클래스가 그대로이고 직접 호출은 평범한 자바 호출이라 매번 새 객체가 생깁니다. 두 경우 모두 컨테이너에 등록된 빈 자체는 싱글톤입니다. 그래서 lite 모드에서는 의존성을 `@Bean` 메서드 파라미터로 받아야 합니다.
>
> ↳ **꼬리 질문**: `@Configuration(proxyBeanMethods = false)`는 어느 쪽인가요? → lite입니다. 자바독도 "`@Configuration`을 지운 것과 동작상 같다"고 설명합니다.

> [!question]- Q. Spring Boot 자동 구성은 왜 `proxyBeanMethods = false`를 쓰나요?
> 자동 구성 클래스는 수가 많아 CGLIB 자식 클래스 생성 비용이 시작 시간과 메모리에 누적되기 때문입니다. 자동 구성의 `@Bean` 메서드는 서로 직접 호출하지 않고 파라미터로 의존성을 받도록 작성되어 있어 가로채기가 필요 없습니다. Boot 2.7부터는 `@AutoConfiguration`이 `@Configuration(proxyBeanMethods = false)`를 메타 애노테이션으로 가집니다. 부수 효과로 클래스를 `final`로 선언할 수도 있습니다.

---

## ✅ 셀프 체크

- [ ] `@Configuration` 클래스가 `refresh()`의 어느 단계에서, 어떤 클래스에 의해 CGLIB 자식 클래스로 바뀌는지 말할 수 있다
- [ ] `BeanMethodInterceptor`가 진짜 메서드를 실행할지 `getBean()`을 할지 정하는 기준을 설명할 수 있다
- [ ] full 모드와 lite 모드의 차이를 표로 정리하고, lite 모드에서 의존성을 안전하게 연결하는 코드를 쓸 수 있다
- [ ] BFPP를 반환하는 `@Bean`이 `static`이 아니면 생기는 증상과 해결책을 말할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Basic Concepts: @Bean and @Configuration](https://docs.spring.io/spring-framework/reference/core/beans/java/basic-concepts.html) — lite 모드 설명, 확인 2026-10-22
- [Spring Framework Reference — Using the @Configuration annotation](https://docs.spring.io/spring-framework/reference/core/beans/java/configuration-annotation.html) — CGLIB 서브클래싱과 제약, 확인 2026-10-22
- [Spring Boot 2.2 Release Notes](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-2.2-Release-Notes) — `proxyBeanMethods=false`로 시작 시간·메모리 절감, 확인 2026-10-22
- 소스 대조: `spring-framework` v7.0.9 — `ConfigurationClassPostProcessor#enhanceConfigurationClasses`, `ConfigurationClassEnhancer`(`BeanMethodInterceptor`, `BeanFactoryAwareMethodInterceptor`, `EnhancedConfiguration`), `ConfigurationClassUtils#checkConfigurationClassCandidate`, `ConfigurationClass#validate`, `BeanMethod#validate`, `SimpleInstantiationStrategy#instantiateWithFactoryMethod`, `SpringNamingPolicy`, `@Configuration`·`@Bean` 자바독 / `spring-boot` v4.1.1 — `@AutoConfiguration`, `@SpringBootConfiguration`, `PropertyPlaceholderAutoConfiguration`, `DataSourceAutoConfiguration`
- 5.1 예제는 Java 21에서 `java ConfigProxyDemo.java`로 실행해 출력을 확인했어요.

---

⬅️ 이전: [[02-04_빈_등록_방법_총정리|02-04 빈 등록 방법 총정리]] · 🗺 [[02-00_IoC_컨테이너_개요|파트 지도]] · ➡️ 다음: [[02-06_컴포넌트_스캔|02-06 컴포넌트 스캔과 스테레오타입 애노테이션]]
