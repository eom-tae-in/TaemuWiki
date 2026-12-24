---
id: "02-16"
title: "ApplicationContext.refresh() 완전 해부"
part: "02 IoC 컨테이너 — 스프링의 심장"
track: "코어"
type: chapter
level: 심화
status: 완료
animation: 완료
star: true
verified: 2026-10-22
versions: "Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/core]
---

# 02-16. ApplicationContext.refresh() 완전 해부

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 컨테이너가 시작될 때 내부에서는 어떤 단계가 어떤 순서로 실행될까?
>
> 이 장을 마치면,
> - `refresh()`의 12단계를 순서대로 말하고, 단계마다 일어나는 대표 사건을 **설명할 수 있어요**
> - BeanFactoryPostProcessor · BeanPostProcessor · SmartLifecycle · 이벤트 리스너가 **몇 단계에 끼어드는지 고를 수 있어요**
> - 시작 실패 로그와 스택 트레이스를 보고 **어느 단계에서 터졌는지 짚고 원인을 좁힐 수 있어요**
> - 디버거 브레이크포인트를 걸어 `refresh()`를 **직접 따라갈 수 있어요**
> - 실패 경로(`destroyBeans` · `cancelRefresh`)와 `close()` · 종료 훅이 하는 일을 **소스로 설명할 수 있어요**
>
> ⏱ 45분 · 난이도 🔴 심화 · ⭐ 핵심 · 선수 지식: [[02-11_빈_생명주기와_콜백|02-11 빈 생명주기]], [[02-12_컨테이너_확장_포인트|02-12 컨테이너 확장 포인트]] · 📌 기준 Spring Framework 7.0.9 · Boot 4.1.1 (확인 2026-10-22)

> **한 줄 요약**: `refresh()`는 **설계도 모으기(1\~5) → 가공기 설치(6) → 특수 장비 준비(7\~10) → 싱글톤 일괄 생산(11) → 개점 방송(12)을** 고정된 순서로 돌리는 템플릿 메서드이고, 4단계 이후에 하나라도 실패하면 만든 빈을 모두 정리하고 예외를 던져요(전부 아니면 전무).

🗺 **지금 어디쯤?** `스프링 코어` › `02 IoC 컨테이너` › **refresh() 완전 해부** — 앞 장에서 컨테이너가 빈을 만들기 전에 들고 있는 설계도(BeanDefinition)를 봤어요. 이 장에서는 그 설계도가 **실제 빈이 되기까지의 전체 공정**을 처음부터 끝까지 따라가요. 다음 파트에서는 이 공정 곳곳에서 쓰인 설정 값이 어디서 오는지([[03-01_Environment와_프로파일|03-01 Environment]])부터 시작해요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **refresh()** | 컨테이너를 '켜는' 메서드. 설정을 읽고 빈을 만들어 사용 가능한 상태로 만들어요. 이름과 달리 대부분의 컨테이너는 **딱 한 번만** 부를 수 있어요 |
| **템플릿 메서드** | 순서(뼈대)는 부모 클래스가 고정하고, 몇몇 단계의 내용만 자식 클래스가 바꿔 끼우는 설계 방식 |
| **BeanFactory** | 빈 설계도를 보관하고 실제로 빈을 만드는 내부 엔진. 보통 `DefaultListableBeanFactory` |
| **BeanDefinition** | 빈을 만들기 전의 **설계도**(클래스, 스코프, 지연 여부 …) ([[02-15_BeanDefinition과_컨텍스트_계층\|02-15]]) |
| **BFPP** (BeanFactoryPostProcessor) | 빈이 하나도 안 만들어진 상태에서 **설계도를 고치는** 확장 지점 |
| **BPP** (BeanPostProcessor) | 빈 **인스턴스**가 만들어질 때마다 끼어들어 가공하는 확장 지점 (주입, 프록시 …) |
| **싱글톤 사전 생성** | 지연(lazy) 설정이 없는 싱글톤 빈을 시작 시점에 **미리 전부** 만드는 것 |
| **SmartLifecycle** | 컨테이너 시작·종료에 맞춰 `start()`/`stop()`이 불리는 빈. 내장 웹 서버의 포트 열기가 여기서 일어나요 |
| **ContextRefreshedEvent** | `refresh()`가 성공적으로 끝났음을 알리는 마지막 방송(이벤트) |
| **종료 훅** (shutdown hook) | JVM이 꺼질 때 자동으로 실행되는 스레드. 스프링은 여기서 `close()` 절차를 돌려요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**의 개점 준비를 사람이 직접 한다고 해 볼게요. 매니저가 `main()` 메서드 안에서 객체를 하나하나 만들고 연결하는 모습이에요.

```java
OrderService orderService = new OrderService(new FixedDiscountPolicy()); // ① 직원부터 출근
TransactionProxy proxy = new TransactionProxy();                          // ② 그다음 '탈의실' 설치
PaymentClient paymentClient = new PaymentClient(config);                  // ③ 외부 결제 연결을 열고
WebServer server = new WebServer(8080).start();                           // ④ 간판을 켬
Config config = loadConfig("cafe.properties");                            // ⑤ 이제야 설정을 읽음 (?!)
```

순서가 하나라도 어긋나면 이런 일이 생겨요.

1. **설정이 반영되지 않는다** — ⑤의 설정을 ③보다 늦게 읽으면, 결제 클라이언트는 빈 설정으로 이미 만들어져 버려요. "채용 공고를 고쳤는데 이미 뽑힌 직원은 옛 공고대로 일하는" 상황이에요.
2. **가공이 빠진다** — ①의 `OrderService`가 ② 이전에 만들어졌으니 트랜잭션 프록시가 씌워지지 않아요. 유니폼 없이 출근한 직원이에요.
3. **반쯤 켜진 채로 남는다** — ④에서 포트를 열었는데 그 뒤에 무언가 실패하면? 이미 연 결제 연결과 포트를 누가 닫아 줄까요? 손님은 들어오는데 주방은 준비가 안 된 카페예요.

**해결 아이디어**는 세 가지예요. ① 시작 순서를 **한 메서드에 고정**하고, ② 단계마다 **끼어들 수 있는 자리**(확장 지점)를 마련하고, ③ 중간에 실패하면 **만든 것을 전부 되돌린다**. 이 세 가지를 구현한 것이 `AbstractApplicationContext#refresh()`예요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> **카페 매니저(컨테이너)는** 매일 아침 **같은 순서의 개점 체크리스트**를 돌려요.
>
> 1~4. 출근 기록을 남기고 "영업 준비 중" 팻말을 걸어요. 작업장을 확보하고 기본 비품을 비치해요. 지점마다 필요한 추가 비품도 여기서 놓아요.
> 5. 본사 매뉴얼(설정 클래스)을 읽어 **채용 공고(BeanDefinition)를** 확정해요. 공고를 고칠 수 있는 건 이때뿐이에요.
> 6. **탈의실(BeanPostProcessor)을** 설치해요. 이후 출근하는 모든 직원은 여기를 지나요.
> 7~9. 다국어 메뉴판, 매장 방송 장비를 갖추고, 프랜차이즈 매장이면 출입문(웹 서버)을 **잠긴 채로** 달아요.
> 10. 방송을 들을 직원 명단을 적어요.
> 11. 공고대로 **직원을 한꺼번에 채용**해요. 모두 탈의실을 거쳐 유니폼을 입어요.
> 12. 출입문 잠금을 풀고 간판을 켠 뒤, "**영업 시작!**" 방송을 해요.
>
> 중간에 문제가 생기면 이미 출근한 직원을 모두 퇴근시키고, "영업 준비 중" 팻말을 내린 뒤 본사에 보고해요.
>
> **비유와 실제가 다른 점**: 사람 매니저는 상황에 따라 순서를 바꾸지만 `refresh()`의 순서는 **코드로 고정**돼 있어요. 직원 채용(11단계)도 기본적으로 **한 스레드가 등록 순서대로** 하나씩 만들어요(6.2부터 일부 빈만 배경 스레드에서 만드는 선택지가 생겼어요). 그리고 '출입문 달기·간판 켜기'는 순수 스프링이 아니라 **Spring Boot**의 웹 컨텍스트가 추가한 일이에요.

---

## 4. 🟢 핵심 개념과 동작 원리

![[02-16-refresh-steps.svg]]

그림의 캡션 번호를 따라가 볼게요. 괄호 안은 `refresh()`의 단계 번호예요.

1. **준비 (1~4단계)** — 시작 시각과 '활성' 플래그를 세팅하고, 빈 엔진(BeanFactory)을 확보하고, 클래스로더·Aware 처리기 같은 기본 장비를 설치해요. 4단계는 자식 컨텍스트(예: Boot 웹 컨텍스트)가 추가 장비를 놓는 빈 자리예요.
2. **설계도 읽기 (5단계)** — BeanFactoryPostProcessor들이 실행돼요. 그중 `ConfigurationClassPostProcessor`가 `@Configuration`, `@ComponentScan`, `@Import`, `@Bean`, `@Conditional`을 해석해 **BeanDefinition을 대량 등록**해요. Boot의 자동 구성도 여기서 들어와요.
3. **가공기 설치 (6단계)** — BeanPostProcessor **빈을 먼저 만들어** 순서대로 줄 세워요. 이후 만들어지는 모든 빈이 이 줄을 통과해요.
4. **특수 빈 준비 (7~9단계)** — `MessageSource`(다국어 메시지), `ApplicationEventMulticaster`(이벤트 방송기)를 준비하고, 9단계 `onRefresh()`에서 Boot 웹 컨텍스트가 **웹 서버를 생성**해요. 아직 포트는 닫혀 있어요.
5. **리스너 등록 (10단계)** — `ApplicationListener` 빈의 **이름**을 방송기 명단에 올려요. 그동안 쌓아 둔 이른 이벤트가 있으면 이때 방송해요.
6. **빈 생산 (11단계)** — 지연 설정이 없는 싱글톤을 **전부** 만들어요. 생성 → 주입 → 초기화 → BPP 가공(프록시)의 생명주기([[02-11_빈_생명주기와_콜백|02-11]])가 빈마다 여기서 돌아요. 대부분의 시작 실패가 이 단계에서 터져요.
7. **완료 (12단계)** — `SmartLifecycle` 빈들을 시작해요(Boot라면 여기서 **포트가 열려요**). 마지막으로 `ContextRefreshedEvent`를 방송해요.

### 4.1 12단계 한눈에 보기

| # | 메서드 | 하는 일 | 끼어드는 확장 지점 · 대표 사건 |
|:-:|---|---|---|
| 1 | `prepareRefresh()` | 시작 시각, `active=true`, 필수 프로퍼티 검증 | `initPropertySources()` 훅 (웹: 서블릿 파라미터 소스 교체) |
| 2 | `obtainFreshBeanFactory()` | 내부 BeanFactory 확보 | XML 컨텍스트는 여기서 XML을 읽어 정의 등록 |
| 3 | `prepareBeanFactory()` | 클래스로더, SpEL 해석기, Aware 처리 BPP, `environment` 빈 등록 | `ApplicationContext`·`ResourceLoader` 등을 주입 가능하게 등록 |
| 4 | `postProcessBeanFactory()` | 자식 컨텍스트용 빈 자리 | Boot 웹: 서블릿 Aware 처리기 · 웹 스코프 등록 |
| 5 | `invokeBeanFactoryPostProcessors()` | **설계도 확정** | `ConfigurationClassPostProcessor`, `PropertySourcesPlaceholderConfigurer`, 조건 평가, 자동 구성 |
| 6 | `registerBeanPostProcessors()` | **BPP 인스턴스 생성·정렬** | `AutowiredAnnotationBeanPostProcessor`, AOP 자동 프록시 생성기 |
| 7 | `initMessageSource()` | `messageSource` 빈 준비 (없으면 빈 껍데기) | [[03-08_국제화_MessageSource\|03-08]] |
| 8 | `initApplicationEventMulticaster()` | 이벤트 방송기 준비 (없으면 `SimpleApplicationEventMulticaster`) | [[03-03_애플리케이션_이벤트\|03-03]] |
| 9 | `onRefresh()` | 자식 컨텍스트용 빈 자리 | Boot 웹: **웹 서버 생성** |
| 10 | `registerListeners()` | 리스너 명단 작성, 이른 이벤트 방송 | |
| 11 | `finishBeanFactoryInitialization()` | 변환 서비스·값 해석기 준비, 설정 동결, **싱글톤 사전 생성** | `@PostConstruct`, `SmartInitializingSingleton`, `@EventListener` 등록 |
| 12 | `finishRefresh()` | 캐시 정리, LifecycleProcessor 시작, `ContextRefreshedEvent` 발행 | `SmartLifecycle.start()` (Boot: **포트 열림**) |

### 4.2 두 겹의 try — 실패하면 무엇을 되돌릴까

`refresh()`에는 **try가 두 겹**이에요. 바깥 try는 시작·종료 잠금(`startupShutdownLock`)을 반드시 풀기 위한 것이고, 안쪽 try는 **4~12단계**를 감싸요. 안쪽에서 예외가 나면 이렇게 해요.

1. 이미 시작된 Lifecycle 빈이 있으면 멈춰요 (`lifecycleProcessor.stop()`).
2. **이미 만든 싱글톤을 모두 소멸**시켜요 (`destroyBeans()` → `@PreDestroy` 등 소멸 콜백 실행).
3. `cancelRefresh(ex)`로 `active` 플래그를 내리고 리플렉션 캐시를 비워요.
4. 예외를 그대로 다시 던져요.

`ConfigurableApplicationContext#refresh()` 자바독은 이 약속을 이렇게 적어요. "after invocation of this method, either all or no singletons at all should be instantiated." — **전부 아니면 전무**예요. 다만 1~3단계는 안쪽 try **밖**이라, 여기서 실패하면 정리 절차 없이 예외만 올라가요(만든 빈이 아직 없으니 정리할 것도 거의 없어요).

### 4.3 Spring Boot에서는 무엇이 더 붙을까

Boot에서 `SpringApplication.run()`은 환경 준비 → 컨텍스트 생성 → 준비(`prepareContext`) 뒤에 `refreshContext()`에서 종료 훅을 등록하고 **`context.refresh()`를 딱 한 번** 불러요. 서블릿 웹 앱이면 컨텍스트는 `ServletWebServerApplicationContext`이고, 세 군데를 바꿔 끼워요.

| 지점 | Boot가 하는 일 |
|---|---|
| 4 `postProcessBeanFactory` | `WebApplicationContextServletContextAwareProcessor` 추가, request·session 스코프 등록 |
| 9 `onRefresh` | `createWebServer()` — Tomcat을 만들고 초기화. 커넥터를 잠시 떼어 내 **포트는 아직 안 열어요**. 그리고 `webServerStartStop`(SmartLifecycle) 빈을 등록 |
| `refresh()` 자체 | 실패하면 웹 서버를 `stop()`·`destroy()` 한 뒤 예외를 다시 던져요 |
| 12 `finishRefresh` | `WebServerStartStopLifecycle.start()` → 커넥터를 다시 붙여 **포트 열림**, 로그 `Tomcat started on ...` |

`refresh()`가 끝난 뒤에야 `Started CafeApplication in … seconds` 로그, `ApplicationStartedEvent`, `ApplicationRunner` 실행, `ApplicationReadyEvent`가 이어져요. 이 바깥 흐름은 [[05-06_SpringApplication_실행_과정|05-06 SpringApplication.run() 해부]]에서 다뤄요.

> [!info]- 💡 잠깐, 템플릿 메서드 패턴이란?
> 알고리즘의 **순서는 부모 클래스의 한 메서드에 고정**하고, 일부 단계만 `protected` 메서드로 열어 자식이 바꾸게 하는 패턴이에요. `refresh()`의 `postProcessBeanFactory()`와 `onRefresh()`는 `AbstractApplicationContext`에서 **비어 있는 메서드**예요. Boot 웹 컨텍스트처럼 필요한 자식만 채워 넣어요. 자식이 순서 자체는 못 바꾸니, 어떤 컨텍스트든 같은 12단계를 지나요. 자세히: [[01-02_스프링_속_디자인_패턴|01-02 스프링 속 디자인 패턴]]

---

## 5. 🟡 코드로 보기

> 예제는 같은 패키지에 있다고 가정하고 `package`·`import`는 생략했어요. 도메인(`OrderService`, `FixedDiscountPolicy`, `Member` …)은 [[02-02_IoC와_DI|02-02]]의 5.1 코드를 그대로 써요. 이 환경에서는 스프링을 실행할 수 없어서 **사용한 API를 v7.0.9 소스와 대조**하고, 출력은 소스의 호출 순서로 계산했어요.

### 5.1 refresh()의 단계를 눈으로 보기

확장 지점마다 한 줄씩 찍어 보면 단계 순서가 그대로 드러나요.

```java
public class RefreshTraceDemo {

    @Configuration
    static class CafeConfig {

        @Bean
        static BeanFactoryPostProcessor recipeChecker() {                         // ① BFPP: static!
            return beanFactory -> System.out.println("[5단계] BFPP: orderService 설계도 있음? "
                    + beanFactory.containsBeanDefinition("orderService")
                    + " / 인스턴스 있음? " + beanFactory.containsSingleton("orderService"));
        }

        @Bean
        static BeanPostProcessor uniformRoom() {                                   // ② BPP: static!
            return new BeanPostProcessor() {
                @Override
                public Object postProcessAfterInitialization(Object bean, String beanName) {
                    if (bean instanceof OrderService) {
                        System.out.println("[11단계] BPP: " + beanName + " 가공");
                    }
                    return bean;
                }
            };
        }

        @Bean
        OrderService orderService() {
            System.out.println("[11단계] 싱글톤 생성: orderService");             // ③
            return new OrderService(new FixedDiscountPolicy());
        }

        @Bean
        OpenSign openSign() { return new OpenSign(); }                             // ④

        @Bean
        RefreshedListener refreshedListener() { return new RefreshedListener(); }  // ⑤
    }

    // 간판: 컨테이너 시작·종료에 맞춰 켜지고 꺼지는 SmartLifecycle
    static class OpenSign implements SmartLifecycle {
        private volatile boolean running;
        @Override public void start() { running = true;  System.out.println("[12단계] SmartLifecycle.start(): 간판 ON"); }
        @Override public void stop()  { running = false; System.out.println("[close] SmartLifecycle.stop(): 간판 OFF"); }
        @Override public boolean isRunning() { return running; }
    }

    static class RefreshedListener implements ApplicationListener<ContextRefreshedEvent> {
        @Override
        public void onApplicationEvent(ContextRefreshedEvent event) {
            System.out.println("[12단계] ContextRefreshedEvent 수신: 영업 시작!");
        }
    }

    public static void main(String[] args) {
        try (var context = new AnnotationConfigApplicationContext(CafeConfig.class)) {  // ⑥
            int price = context.getBean(OrderService.class)
                    .createOrder(new Member("태인", Grade.VIP), new Menu("아메리카노", 4_500)).finalPrice();
            System.out.println("refresh() 끝 → 주문 처리: " + price);
        }
    }
}
// 출력:
// [5단계] BFPP: orderService 설계도 있음? true / 인스턴스 있음? false
// [11단계] 싱글톤 생성: orderService
// [11단계] BPP: orderService 가공
// [12단계] SmartLifecycle.start(): 간판 ON
// [12단계] ContextRefreshedEvent 수신: 영업 시작!
// refresh() 끝 → 주문 처리: 3500
// [close] SmartLifecycle.stop(): 간판 OFF
```

① 5단계의 BFPP가 실행될 때는 `ConfigurationClassPostProcessor`가 먼저 돌아서 `orderService` **설계도는 이미 있지만**, 인스턴스는 **아직 없어요**(`true / false`). BFPP를 `static`으로 선언한 이유는 7장 함정 1에서 봐요.
② BPP는 6단계에서 먼저 만들어지고, 11단계에서 빈이 생길 때마다 불려요.
③ 싱글톤 생성 → BPP 가공 순서로 찍혀요. 11단계 안의 순서는 [[02-11_빈_생명주기와_콜백|02-11]]에서 자세히 다뤄요.
④ `SmartLifecycle`은 `isAutoStartup()`의 기본값이 `true`라서 12단계에서 자동으로 `start()`돼요. 이벤트 방송보다 **먼저**예요.
⑤ 12단계의 **마지막 일**이 `ContextRefreshedEvent` 발행이에요.
⑥ 이 생성자는 `register()` + `refresh()`를 한 번에 해요. `try`가 끝나면 `close()` → Lifecycle `stop()` → 빈 소멸 순서로 정리돼요.

### 5.2 refresh()를 직접 부를 때의 규칙

```java
var context = new AnnotationConfigApplicationContext();     // ① 아직 refresh 전
context.getEnvironment().setActiveProfiles("local");        // ② 시작 전에 해야 하는 설정
context.register(CafeConfig.class);
context.refresh();                                           // ③ 여기서 12단계가 돈다
context.refresh();                                           // ④ IllegalStateException!
// GenericApplicationContext does not support multiple refresh attempts: just call 'refresh' once
```

① 인자 없는 생성자는 컨테이너만 만들고 `refresh()`는 하지 않아요.
② 프로파일 활성화나 `setApplicationStartup()`처럼 **refresh 전에만 의미가 있는 설정**은 이 사이에 해요.
③ 12단계 공정이 돌아요.
④ `AnnotationConfigApplicationContext`의 부모 `GenericApplicationContext`는 2단계 `refreshBeanFactory()`에서 `refreshed` 플래그를 검사해 **두 번째 refresh를 거부**해요. 다시 읽을 수 있는 건 `AbstractRefreshableApplicationContext` 계열(XML 기반 옛 컨텍스트)뿐이고, 그것도 기존 BeanFactory를 **통째로 버리고** 새로 만드는 방식이에요.

### 5.3 Spring Café 실무 — 시작 작업은 어느 단계에 걸어야 할까

"앱이 뜰 때 메뉴 캐시를 미리 채우고 싶다"처럼 **시작 시점 작업**을 넣을 자리는 여러 개예요. 단계가 다르면 쓸 수 있는 것도 달라요.

| 훅 | 실행 시점 | 이 시점에 보장되는 것 | 어울리는 일 |
|---|---|---|---|
| `@PostConstruct` | 11단계, **그 빈의** 초기화 중 | 자기 의존성 주입 완료. 프록시는 **아직 안 씌워짐** | 자기 필드 검증 |
| `SmartInitializingSingleton` | 11단계 끝, 모든 싱글톤 생성 후 | 모든 싱글톤 존재 | 다른 빈 목록을 훑어 등록 |
| `SmartLifecycle.start()` | 12단계, 이벤트 전 | 컨테이너 완성. phase로 순서 조절 | 메시지 리스너·스케줄러 시작/정지 |
| `ContextRefreshedEvent` | 12단계 마지막 | refresh 성공 (Boot면 포트도 열림) | 순수 스프링의 시작 후 작업 |
| `ApplicationReadyEvent` (Boot) | refresh·Runner 이후 | 앱 전체 준비 완료 | 캐시 워밍업, 외부 알림 |

```java
@Component
public class MenuCacheWarmer {
    private final MenuService menuService;

    public MenuCacheWarmer(MenuService menuService) { this.menuService = menuService; }

    @EventListener(ApplicationReadyEvent.class)     // ① refresh와 Runner가 모두 끝난 뒤
    public void warmUp() {
        menuService.findAll();                       // ② 트랜잭션·캐시 프록시가 적용된 상태로 호출
    }
}
```

① `@PostConstruct`에서 하면 11단계 한가운데라 다른 빈의 프록시가 덜 준비됐을 수 있고, 시간이 걸리면 **시작 자체가 그만큼 늦어져요**. Boot라면 `ApplicationReadyEvent`가 가장 안전해요.
② 이 시점의 `menuService`는 BPP 가공이 끝난 **프록시**라서 `@Transactional`·`@Cacheable`이 정상 동작해요.

> [!example] 🧪 직접 해보기 — 시작 단계별 소요 시간 재기
> 1. Boot 앱의 `main`을 이렇게 바꿔요. `BufferingApplicationStartup`이 refresh 단계별 `StartupStep`을 모아요.
> ```java
> SpringApplication app = new SpringApplication(CafeApplication.class);
> app.setApplicationStartup(new BufferingApplicationStartup(2048));
> app.run(args);
> ```
> 2. `spring-boot-starter-actuator`를 넣고 `management.endpoints.web.exposure.include=startup`을 설정한 뒤 `POST /actuator/startup`을 호출해요.
> 3. 응답에서 `spring.context.refresh` 아래에 `spring.context.beans.post-process`(5·6단계), `spring.context.config-classes.parse`, `spring.beans.instantiate`(빈마다) 단계가 시간과 함께 보여요. 가장 오래 걸린 `spring.beans.instantiate`의 `beanName` 태그가 시작을 늦추는 범인 후보예요.

### 5.4 디버거로 따라가기 — 브레이크포인트 지도

IntelliJ에서 스프링 소스를 내려받은 뒤(Download Sources) 아래 위치에 걸어요. 줄 번호는 **7.0.9 기준**이에요.

| 보고 싶은 것 | 브레이크포인트 | 조건·팁 |
|---|---|---|
| 12단계 전체 흐름 | `AbstractApplicationContext#refresh` 첫 줄 (581행) | Step Over로 한 단계씩. 2단계 이후엔 Evaluate로 `beanFactory.getBeanDefinitionCount()`, `beanFactory.getSingletonCount()`를 보면 설계도·인스턴스 수가 언제 늘어나는지 보여요 |
| 이 빈 정의는 누가 등록했나 | `DefaultListableBeanFactory#registerBeanDefinition` | 조건 `beanName.equals("orderService")` → 호출 스택에 스캐너가 있나, `@Bean` 리더가 있나, 자동 구성인가 |
| 설정 클래스 해석 | `ConfigurationClassParser#processConfigurationClass` | 조건 `configClass.getMetadata().getClassName().startsWith("cafe")` |
| 조건 평가 결과 | `ConditionEvaluator#shouldSkip(AnnotatedTypeMetadata, ConfigurationPhase)` | 반환값 `true`면 등록 안 됨 ([[02-14_Conditional과_조건부_빈\|02-14]]) |
| 특정 빈의 생성 | `AbstractAutowireCapableBeanFactory#doCreateBean` | 조건 `beanName.equals("orderService")`, 호출 스택을 보면 **누가 이 빈을 먼저 요구했는지**도 보여요 |
| BPP 가공(프록시) | `AbstractAutowireCapableBeanFactory#applyBeanPostProcessorsAfterInitialization` | 반환 객체 클래스 이름에 `$$SpringCGLIB$$`가 붙는지 확인 |
| 실패 지점 | `refresh()`의 catch 블록 첫 줄 (628행, `logger.warn`) | `ex`를 펼쳐 `getMostSpecificCause()`. 또는 `BeanCreationException` 예외 브레이크포인트 |
| Boot 웹 서버 | `ServletWebServerApplicationContext#createWebServer`, `WebServerStartStopLifecycle#start` | 생성(9단계)과 포트 열기(12단계)가 따로 일어나는 걸 확인 |

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Boot에서는 9단계 onRefresh()에서 웹 서버가 요청을 받기 시작한다"
> **왜 그렇게 생각하기 쉬울까?** `onRefresh()` 안에 `createWebServer()`가 있고, 로그에 `Tomcat initialized with port …`가 그때 찍혀요.
> ✅ **사실**: 9단계에서는 Tomcat을 만들고 초기화만 해요. `TomcatWebServer`는 초기화할 때 서비스 커넥터를 **떼어 내서** 포트 바인딩을 미루고, 12단계에서 `WebServerStartStopLifecycle.start()`가 커넥터를 다시 붙여요(`Tomcat started on …` 로그). 그래서 **포트 충돌 예외는 12단계**에서 나고, 11단계의 빈 생성이 오래 걸려도 그동안 손님(요청)은 들어오지 못해요.

> [!failure] ❌ 오해 2: "ContextRefreshedEvent는 앱이 뜰 때 딱 한 번 온다"
> **왜 그렇게 생각하기 쉬울까?** Boot 단일 컨텍스트 앱에서는 실제로 한 번만 오니까요.
> ✅ **사실**: 이 이벤트는 **refresh가 성공할 때마다** 와요. 그리고 컨텍스트는 이벤트를 **부모 컨텍스트에도 전달**해서(`publishEvent`가 `parent.publishEvent` 호출), 부모·자식 구조(옛 MVC root/servlet 컨텍스트)에서는 부모의 리스너가 **두 번** 받아요. `event.getApplicationContext()`가 내 컨텍스트인지 확인하거나, Boot라면 `ApplicationReadyEvent`를 쓰세요. ([[02-15_BeanDefinition과_컨텍스트_계층|02-15]])

> [!failure] ❌ 오해 3: "시작이 실패해도 이미 만든 빈은 그냥 버려질 뿐이다"
> **왜 그렇게 생각하기 쉬울까?** 어차피 프로세스가 끝날 테니 정리할 필요가 없어 보여요.
> ✅ **사실**: 4~12단계에서 실패하면 `destroyBeans()`가 **이미 만든 싱글톤의 소멸 콜백을 실제로 실행**해요(`@PreDestroy`, `close()` 추론 등). 커넥션 풀, 스레드 풀이 깔끔히 닫히는 이유예요. 반대로 말하면, 시작 실패 로그 직후에 보이는 `HikariPool shutdown` 같은 로그는 **원인이 아니라 정리 결과**예요. 진짜 원인은 그 위의 첫 예외예요.

> [!failure] ❌ 오해 4: "BeanPostProcessor 빈도 다른 빈을 마음대로 주입받아 써도 된다"
> **왜 그렇게 생각하기 쉬울까?** BPP도 그냥 빈처럼 생겼으니까요.
> ✅ **사실**: BPP는 6단계에서 **다른 빈보다 먼저** 만들어져요. BPP가 `OrderService`를 주입받으면 `OrderService`도 6단계에 끌려 나와 만들어지는데, 이때는 아직 BPP 줄이 다 서지 않아서 **AOP 프록시 같은 가공을 못 받아요**. 스프링은 이 상황을 `BeanPostProcessorChecker`가 감지해 "`Bean 'orderService' … is not eligible for getting processed by all BeanPostProcessors (for example: not eligible for auto-proxying)`" 경고를 남겨요. 이 경고가 보이면 `@Transactional`이 조용히 빠진 거예요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: BFPP를 non-static `@Bean`으로 선언
> **증상**: 설정 클래스의 `@Autowired` 필드가 `null`이거나 `@Value`가 안 먹어요. 로그에 INFO로 "`@Bean method CafeConfig.xxx is non-static and returns an object assignable to Spring's BeanFactoryPostProcessor interface.`"
> **원인**: BFPP는 5단계에 만들어야 해요. 인스턴스 메서드면 그걸 부르려고 **설정 클래스 인스턴스를 5단계에 먼저 만들어야** 하는데, 그때는 `@Autowired` 처리 BPP(6단계)가 없어요.
> **해결**: BFPP(`PropertySourcesPlaceholderConfigurer` 포함)와 BPP를 반환하는 `@Bean` 메서드는 **`static`으로** 선언해요.

> [!warning] ⚠️ 함정 2: 시작 중 무거운 작업과 `System.exit()`
> **증상**: 배포 후 헬스 체크 타임아웃, 또는 종료 신호를 보내도 앱이 한참 안 꺼져요.
> **원인**: `@PostConstruct`나 `ContextRefreshedEvent` 리스너에서 외부 API 호출·대량 조회를 하면 refresh가 그만큼 길어져요. 특히 refresh 도중 빈 안에서 `System.exit()`를 부르면, 종료 훅이 refresh가 쥔 `startupShutdownLock`을 기다리게 돼요. 스프링은 `tryLockForShutdown()`에서 100ms마다 다시 시도하며 **시작 스레드가 멈춰 있는지**(`isStartupShutdownThreadStuck()`) 검사해 빠져나오지만, 이런 코드는 애초에 피해야 해요.
> **해결**: 무거운 워밍업은 `ApplicationReadyEvent` 이후 비동기로, 실패해도 앱이 죽지 않게 처리해요. 시작을 중단하고 싶으면 `System.exit()` 대신 **예외를 던져** refresh의 실패 경로를 타게 해요.

> [!warning] ⚠️ 함정 3: 진짜 원인 대신 마지막 예외를 본다
> **증상**: "`Unable to start web server`"나 "`Error creating bean with name 'entityManagerFactory'`"만 보고 엉뚱한 곳을 고쳐요.
> **원인**: 스프링 예외는 **원인을 여러 겹 감싸요**(`BeanCreationException` → `UnsatisfiedDependencyException` → …). 맨 위 메시지는 '어디서' 터졌는지, 맨 아래 `Caused by:`는 '왜' 터졌는지를 말해요.
> **해결**: 스택 트레이스를 **맨 아래 `Caused by:`부터** 거꾸로 읽고, 아래 7.1 표로 단계를 짚어요. Boot라면 `APPLICATION FAILED TO START` 박스(FailureAnalyzer)를 먼저 읽어요.

### 7.1 실패 단계로 원인 좁히기

스택 트레이스에서 `at org.springframework.context.support.AbstractApplicationContext.refresh(AbstractApplicationContext.java:NNN)` 줄을 찾으면, **NNN이 어느 단계를 부르던 중이었는지** 알려 줘요(7.0.9 기준: 603=5단계, 605=6단계, 615=9단계, 621=11단계, 624=12단계).

| 터진 단계 | 대표 예외 · 로그 | 흔한 원인 |
|---|---|---|
| 1 `prepareRefresh` | `MissingRequiredPropertiesException` | `setRequiredProperties()`로 지정한 키 누락 |
| 2 `obtainFreshBeanFactory` | `IllegalStateException: … does not support multiple refresh attempts` / XML이면 `BeanDefinitionStoreException` | refresh 두 번 호출, XML 오타 |
| 5 `invokeBeanFactoryPostProcessors` | `BeanDefinitionStoreException: Failed to parse configuration class`, `ConflictingBeanDefinitionException`, `BeanDefinitionOverrideException`, `IllegalStateException: Error processing condition on …` | 설정 클래스 오류, 스캔한 빈 이름 충돌, Boot의 오버라이딩 금지([[02-15_BeanDefinition과_컨텍스트_계층\|02-15]]), 조건이 참조하는 클래스 없음 |
| 6 `registerBeanPostProcessors` | `BeanCreationException`(BPP 생성 실패), "not eligible for getting processed" 경고 | BPP가 일반 빈에 의존 |
| 9 `onRefresh` (Boot) | `ApplicationContextException: Unable to start web server` | 웹 서버 생성·설정 실패 |
| 11 `finishBeanFactoryInitialization` | `BeanCreationException: Error creating bean with name '…'`, `UnsatisfiedDependencyException` + `No qualifying bean of type '…' available`, `BeanCurrentlyInCreationException`, `Could not resolve placeholder` | **대부분의 실패**: 주입 후보 없음/여럿([[02-08_주입_대상_결정_규칙\|02-08]]), 순환 참조([[02-09_순환_참조\|02-09]]), `@Value` 키 누락, 초기화 콜백 예외 |
| 12 `finishRefresh` | Boot Tomcat: "`The Tomcat connector configured to listen on port 8080 failed to start. The port may already be in use …`", `SmartLifecycle.start()` 예외, 리스너 예외 | 포트 충돌, 메시지 리스너 컨테이너 시작 실패 |

**베스트 프랙티스**

- **시작 작업은 늦게, 가볍게** — 5.3 표에서 필요한 보장이 생기는 **가장 늦은 훅**을 고르세요. Boot라면 `ApplicationReadyEvent`.
- **BFPP·BPP는 `static @Bean` + 의존성 최소화** — 함정 1과 오해 4를 동시에 막아요.
- **refresh는 한 번** — 설정을 바꿔 다시 띄우고 싶으면 새 컨텍스트를 만드세요. 테스트에서는 컨텍스트 캐시가 이 일을 대신해요([[11-03_TestContext_프레임워크|11-03]]).
- **시작 시간은 측정부터** — 감으로 `lazy-initialization`을 켜지 말고 5.3 🧪처럼 `StartupStep`으로 범인을 찾아요. 지연 초기화는 설정 오류 발견을 **시작 이후로 미루는** 대가가 있어요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — refresh() 본문 (펼치기)
> 실제 메서드를 단계 호출 위주로 줄였어요(`…`는 생략). 지역 변수 이름과 호출 순서는 원문 그대로예요.
> ```java
> public void refresh() throws BeansException, IllegalStateException {
>     this.startupShutdownLock.lock();
>     try {
>         this.startupShutdownThread = Thread.currentThread();
>         StartupStep contextRefresh = this.applicationStartup.start("spring.context.refresh");
>         prepareRefresh();                                                          // 1
>         ConfigurableListableBeanFactory beanFactory = obtainFreshBeanFactory();    // 2
>         prepareBeanFactory(beanFactory);                                           // 3
>         try {
>             postProcessBeanFactory(beanFactory);                                   // 4
>             StartupStep beanPostProcess = this.applicationStartup.start("spring.context.beans.post-process");
>             invokeBeanFactoryPostProcessors(beanFactory);                          // 5
>             registerBeanPostProcessors(beanFactory);                               // 6
>             beanPostProcess.end();
>             initMessageSource(); initApplicationEventMulticaster(); onRefresh();   // 7·8·9
>             registerListeners(); finishBeanFactoryInitialization(beanFactory);     // 10·11
>             finishRefresh();                                                       // 12
>         } catch (RuntimeException | Error ex) { … }   // 아래 확인 2
>         finally { contextRefresh.end(); }
>     } finally { this.startupShutdownThread = null; this.startupShutdownLock.unlock(); }
> }
> ```
> - **잠금**: `refresh()`와 `close()`는 같은 `ReentrantLock`(`startupShutdownLock`)을 써요. 그래서 시작 도중에 다른 스레드가 `close()`를 불러도 시작이 끝날 때까지 기다려요. `startupShutdownThread`에 현재 스레드를 기록해 두는 건, 종료 훅이 "시작 스레드가 멈췄나"를 판단하기 위해서예요(확인 3).
> - **StartupStep**: `spring.context.refresh`가 전체를, `spring.context.beans.post-process`가 5·6단계를 감싸요. 기본 `ApplicationStartup`은 아무것도 안 하는(no-op) 구현이라 비용이 거의 없어요.
>
> 📁 `spring-context/.../context/support/AbstractApplicationContext.java`

> [!info]- 🔬 소스 코드로 확인 2 — 실패 경로 (펼치기)
> ```java
> catch (RuntimeException | Error ex) {
>     logger.warn("Exception encountered during context initialization - cancelling refresh attempt: " + ex);
>     if (this.lifecycleProcessor != null && this.lifecycleProcessor.isRunning()) {
>         this.lifecycleProcessor.stop();   // 이미 시작된 Lifecycle 빈 정지
>     }
>     destroyBeans();                       // getBeanFactory().destroySingletons()
>     cancelRefresh(ex);                    // active=false, resetCommonCaches()
>     throw ex;
> }
> ```
> - `destroyBeans()`는 `ConfigurableBeanFactory#destroySingletons()`로 등록된 `DisposableBean`·소멸 메서드를 **등록 역순**으로 호출해요(그 빈에 의존하는 빈을 먼저 소멸). `ConfigurableListableBeanFactory#preInstantiateSingletons()` 자바독도 "This may have left the factory with some beans already initialized! Call destroySingletons() for full cleanup in this case."라고 적어 두었어요.
> - `cancelRefresh()`는 컨텍스트마다 덧붙여요. `GenericApplicationContext`는 BeanFactory의 직렬화 ID를 지우고, `AbstractRefreshableApplicationContext`도 같은 일을 해요.
> - Boot의 `ServletWebServerApplicationContext#refresh()`는 `super.refresh()`를 감싸 `RuntimeException`이 나면 `webServer.stop()`·`destroy()`를 한 뒤 다시 던져요. 그 위의 `SpringApplication#handleRunFailure()`가 FailureAnalyzer 보고서와 `Application run failed` 로그를 남겨요.
>
> 📁 `spring-context/.../support/AbstractApplicationContext.java`, `spring-boot-web-server/.../servlet/context/ServletWebServerApplicationContext.java`

> [!info]- 🔬 소스 코드로 확인 3 — close()와 종료 훅 (펼치기)
> `registerShutdownHook()`은 이름이 `SpringContextShutdownHook`인 스레드를 `Runtime.addShutdownHook()`에 등록해요. Boot는 `SpringApplication#refreshContext()`에서 refresh 직전에 자체 종료 훅(`SpringApplicationShutdownHook`)에 컨텍스트를 등록해요.
>
> `close()`와 종료 훅은 모두 `tryLockForShutdown()`으로 잠금을 얻어요. 100ms마다 `tryLock`을 다시 시도하면서, 그 사이 컨텍스트가 비활성이거나 이미 닫혔으면 포기하고, **시작 스레드가 `WAITING` 상태로 멈춰 있으면** 인터럽트를 걸어 본 뒤에도 그대로면(`System.exit()` 호출 중일 가능성) 포기해요.
>
> 잠금을 얻으면 `doClose()`가 이 순서로 정리해요.
> 1. `active`이고 `closed`를 `false→true`로 바꾸는 데 성공했을 때만 진행 (중복 종료 방지)
> 2. `ContextClosedEvent` 발행
> 3. `lifecycleProcessor.onClose()` — SmartLifecycle을 phase 역순으로 정지 (Boot: graceful shutdown → 웹 서버 정지)
> 4. `destroyBeans()` → `closeBeanFactory()` → `onClose()` 훅 → `resetCommonCaches()`
> 5. 리스너 목록을 refresh 이전 상태로 되돌리고 `active=false`
>
> 📁 `spring-context/.../support/AbstractApplicationContext.java`, `spring-boot/.../SpringApplication.java`

> [!info]- 🔬 소스 코드로 확인 4 — 5·6단계 안의 순서 (펼치기)
> 두 단계 모두 `PostProcessorRegistrationDelegate`라는 정적 도우미에 위임해요.
>
> **5단계 `invokeBeanFactoryPostProcessors`**
> 1. 컨텍스트에 직접 추가된(`addBeanFactoryPostProcessor`) 것 중 `BeanDefinitionRegistryPostProcessor`부터 실행
> 2. 빈으로 등록된 BDRPP를 `PriorityOrdered` → `Ordered` → 나머지 순으로 실행. 나머지는 **새 BDRPP가 더 안 나올 때까지 반복**(`reiterate`) — 설정 클래스가 또 다른 BDRPP를 등록할 수 있으니까요
> 3. 모든 BDRPP의 `postProcessBeanFactory()` → 일반 BFPP를 `PriorityOrdered` → `Ordered` → 나머지 순으로 실행
> 4. 마지막에 `beanFactory.clearMetadataCache()` — 병합된 정의를 stale로 표시해, 고친 설계도가 다시 병합되게 해요
>
> `ConfigurationClassPostProcessor`는 `PriorityOrdered` BDRPP라서 **가장 먼저** 돌아요. `postProcessBeanDefinitionRegistry()`에서 설정 클래스를 파싱(`spring.context.config-classes.parse`)하고, `postProcessBeanFactory()`에서 `@Configuration` 클래스를 CGLIB으로 강화해요(`spring.context.config-classes.enhance`, [[02-05_Configuration과_CGLIB|02-05]]). `PropertySourcesPlaceholderConfigurer`는 `PriorityOrdered` BFPP라 3번의 `PriorityOrdered` 묶음에서 정의 안의 `${…}`를 풀어요.
>
> **6단계 `registerBeanPostProcessors`**
> 1. `BeanPostProcessorChecker`를 맨 먼저 추가 (오해 4의 경고를 남기는 감시자)
> 2. BPP 빈을 `PriorityOrdered`(예: `AutowiredAnnotationBeanPostProcessor`) → `Ordered`(예: AOP 자동 프록시 생성기의 부모 `ProxyProcessorSupport`가 `Ordered`) → 나머지 순으로 생성·등록
> 3. `MergedBeanDefinitionPostProcessor`(내부용)를 정렬해 **다시** 등록 → 맨 뒤로 이동
> 4. `ApplicationListenerDetector`를 다시 추가해 **체인의 맨 끝**에 둬요 — 프록시가 씌워진 최종 객체를 리스너로 등록하기 위해서예요
>
> 📁 `spring-context/.../support/PostProcessorRegistrationDelegate.java`, `.../annotation/ConfigurationClassPostProcessor.java`

> [!info]- 🔬 소스 코드로 확인 5 — 11단계 finishBeanFactoryInitialization (펼치기)
> 1. `beanFactory.prepareSingletonBootstrap()` — 현재 스레드를 '메인 부트스트랩 스레드'로 표시 (6.2.12)
> 2. `bootstrapExecutor` 빈이 있으면 배경 초기화용 Executor로 설정 (6.2)
> 3. `conversionService` 빈이 있으면 BeanFactory의 `ConversionService`로 설정 ([[03-04_타입_변환|03-04]])
> 4. 등록된 임베디드 값 해석기가 없으면 `strVal -> getEnvironment().resolvePlaceholders(strVal)`를 등록 — **관대한** 해석기라 못 푼 `${…}`를 그대로 둬요 ([[03-01_Environment와_프로파일|03-01]])
> 5. `BeanFactoryInitializer` 빈 실행 (6.2), `LoadTimeWeaverAware` 빈을 일찍 생성
> 6. 임시 클래스로더 해제 → `freezeConfiguration()`(설계도 메타데이터 캐시 허용) → **`preInstantiateSingletons()`**
>
> `DefaultListableBeanFactory#preInstantiateSingletons()`는 `beanDefinitionNames`의 **복사본**을 등록 순서대로 돌며, 추상이 아닌 싱글톤을 만들어요. 병합 정의의 `isBackgroundInit()`이 `true`(`@Bean(bootstrap = BACKGROUND)`)이고 Executor가 있으면 `CompletableFuture`로 배경 스레드에서 만들고 마지막에 `join()`해요. 그다음 모든 싱글톤을 다시 돌며 `SmartInitializingSingleton#afterSingletonsInstantiated()`를 불러요. `@EventListener` 메서드를 리스너로 등록하는 `EventListenerMethodProcessor`가 바로 이 인터페이스를 구현해요.
>
> 12단계 `finishRefresh()`는 `resetCommonCaches()` → `clearResourceCaches()`(스캔용 ASM 메타데이터 캐시 등) → `initLifecycleProcessor()`(기본 `DefaultLifecycleProcessor`) → `getLifecycleProcessor().onRefresh()` → `publishEvent(new ContextRefreshedEvent(this))` 순서예요.
>
> 📁 `spring-context/.../support/AbstractApplicationContext.java`, `spring-beans/.../support/DefaultListableBeanFactory.java`

> [!info]- 🔬 설계 의도 — 왜 이 순서일까 (펼치기)
> - **설계도는 인스턴스보다 먼저 확정**: BFPP(5) → BPP(6) → 싱글톤(11) 순서는 "공고를 다 고친 다음 채용하고, 탈의실을 다 지은 다음 출근시킨다"는 원칙이에요. BFPP가 인스턴스를 만들면 그 빈은 설계도 수정과 BPP 가공을 모두 놓쳐요. 그래서 BFPP 안에서 `getBean()`을 부르는 것은 금기예요.
> - **이벤트 방송기(8)와 리스너 등록(10)이 싱글톤 생성(11)보다 먼저**: 11단계에서 빈이 발행한 이벤트도 받을 수 있어야 하니까요. 방송기 준비 전에 나온 이벤트는 `earlyApplicationEvents`에 모아 두었다가 10단계에서 방송해요.
> - **리스너는 '이름'으로 등록(10)**: `getBeanNamesForType(ApplicationListener.class, true, false)`로 **인스턴스를 만들지 않고** 이름만 모아요. 원문 주석이 이유를 말해요. "We need to leave all regular beans uninitialized to let post-processors apply to them!"
> - **포트는 맨 마지막(12)**: 모든 빈이 준비된 뒤에야 요청을 받아야 하니, Boot는 웹 서버 시작을 `SmartLifecycle`로 옮겨 12단계에 붙였어요. 종료 때는 phase 역순이라 웹 서버가 **먼저** 멈추고 빈이 나중에 소멸돼요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | 1.x | `AbstractApplicationContext`와 템플릿 메서드 `refresh()` | 클래스 자바독의 `@since January 21, 2001` — 스프링 이전 interface21 시절부터의 뼈대 |
> | 3.0 | `LifecycleProcessor`, `SmartLifecycle`, `initLifecycleProcessor()` | 12단계에서 phase 순서로 시작·정지 |
> | 3.1 | `Environment` 추상화 | 1단계 `initPropertySources()`, 3단계 `environment` 빈 등록 |
> | 4.1 | `SmartInitializingSingleton` | 11단계 끝의 "모든 싱글톤 생성 후" 콜백 |
> | 4.2 | `resetCommonCaches()` | 12단계·실패·종료 때 리플렉션 캐시 정리 |
> | 5.3 | `ApplicationStartup` · `StartupStep` | refresh 단계별 계측(JFR, Boot `BufferingApplicationStartup`) |
> | 6.2 | `bootstrapExecutor`, `@Bean(bootstrap = BACKGROUND)`, `BeanFactoryInitializer`, `isClosed()` | 11단계 일부를 배경 스레드에서 초기화하는 선택지 |
> | 6.2.12 | `prepareSingletonBootstrap()` | 메인 부트스트랩 스레드 표시(배경 초기화의 잠금 완화와 짝) |
> | 7.0 | `ConfigurableApplicationContext#pause()` · `restart()`, `SmartLifecycle#isPauseable()` | refresh를 다시 하지 않고 Lifecycle만 멈췄다 재시작 — 테스트 컨텍스트 캐시의 일시 정지에 쓰여요 |
>
> 잠금 방식도 바뀌었어요. 예전 구현은 `startupShutdownMonitor` 객체에 `synchronized`를 걸었는데(GitHub 이슈 \#31811의 논의 참고), 7.0.9는 `ReentrantLock`인 `startupShutdownLock`과 `tryLockForShutdown()`의 '멈춘 시작 스레드 감지'를 써요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - `refresh()` = 고정 순서의 템플릿 메서드. **설계도(1\~5) → 가공기(6) → 장비(7\~10) → 생산(11) → 개점(12)**.
> - 5단계 BFPP가 설계도를 확정하고(설정 클래스·조건·자동 구성), 6단계에서 BPP가 먼저 만들어지고, 11단계에서 남은 싱글톤이 전부 만들어져요.
> - Boot 웹: 9단계는 웹 서버 **생성**, 12단계 SmartLifecycle이 **포트 열기**. 그다음 `ContextRefreshedEvent`.
> - 4~12단계 실패 → Lifecycle 정지 → `destroyBeans()` → `cancelRefresh()` → 예외 재던짐. 전부 아니면 전무.
> - 🔑 **한 문장 암기**: "**공고 확정 → 탈의실 설치 → 일괄 채용 → 간판 ON, 실패하면 전원 퇴근.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[02-03_BeanFactory와_ApplicationContext|02-03 컨테이너의 정체]], [[02-11_빈_생명주기와_콜백|02-11 빈 생명주기]](11단계 안쪽), [[02-12_컨테이너_확장_포인트|02-12 BFPP·BPP]] (5·6단계), [[02-14_Conditional과_조건부_빈|02-14 조건 평가]](5단계 안쪽), [[02-15_BeanDefinition과_컨텍스트_계층|02-15 BeanDefinition]]
- 이 장을 기반으로 하는 개념: [[03-01_Environment와_프로파일|03-01 Environment]] → [[05-05_자동_구성의_원리|05-05 자동 구성]] (5단계) → [[05-06_SpringApplication_실행_과정|05-06 SpringApplication.run()]](refresh의 바깥) → [[05-10_내장_웹_서버|05-10 내장 웹 서버]] (9·12단계) → [[16-07_AOT와_네이티브_이미지|16-07 AOT]](5단계를 빌드 시점으로 당기기) → [[22-07_무중단_배포|22-07 Graceful Shutdown]](close 경로)

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.1의 `RefreshTraceDemo`에서 `orderService()` 메서드에 `@Lazy`를 붙이고 `main`은 그대로 두었어요. 출력 순서는 어떻게 바뀔까요?

> [!success]- 정답과 해설
> ```
> [5단계] BFPP: orderService 설계도 있음? true / 인스턴스 있음? false
> [12단계] SmartLifecycle.start(): 간판 ON
> [12단계] ContextRefreshedEvent 수신: 영업 시작!
> [11단계] 싱글톤 생성: orderService
> [11단계] BPP: orderService 가공
> refresh() 끝 → 주문 처리: 3500
> [close] SmartLifecycle.stop(): 간판 OFF
> ```
> `@Lazy`면 11단계의 `preInstantiateSingletons()`가 건너뛰어요(`!mbd.isLazyInit()` 조건). refresh가 다 끝난 뒤 `main`의 `getBean()` 순간에 만들어지고, 그때도 BPP는 이미 설치돼 있으니 가공은 똑같이 받아요. 로그의 "[11단계]" 라벨이 사실과 달라진다는 점이 핵심이에요 — **지연 빈은 refresh 바깥에서 생성**돼요.

**문제 2. (버그 찾기)** 아래 설정에서 `OrderService`의 `@Transactional`이 동작하지 않고, 시작 로그에 "`… is not eligible for getting processed by all BeanPostProcessors`" 경고가 보여요. 원인과 해결책은?

```java
@Component
public class OrderAuditPostProcessor implements BeanPostProcessor {
    private final OrderService orderService;               // 감사 로그용으로 주입

    public OrderAuditPostProcessor(OrderService orderService) {
        this.orderService = orderService;
    }
    // postProcessAfterInitialization(...) 생략
}
```

> [!success]- 정답과 해설
> BPP는 6단계에서 만들어지는데, 생성자 주입 때문에 `OrderService`도 **6단계에 함께 끌려 나와** 만들어졌어요. 이 시점에는 트랜잭션 프록시를 만드는 자동 프록시 생성기가 아직 줄에 없어서 `OrderService`는 프록시 없이 완성돼요. `BeanPostProcessorChecker`가 이를 감지해 경고를 남긴 거예요.
> 해결: BPP는 **다른 애플리케이션 빈에 의존하지 않게** 만들어요. 꼭 필요하면 `ObjectProvider<OrderService>`를 주입받아 **실제 사용 시점에** `getObject()`로 꺼내면, `OrderService`는 11단계에 정상적으로 만들어져요.

**문제 3. (설계 선택)** Spring Café 앱이 뜰 때 ① 결제 대행사에 "가맹점 온라인" 신호를 보내고, 종료할 때 "오프라인" 신호를 보내야 해요. ② 이 작업은 웹 서버가 요청을 받기 **직전에** 끝나 있어야 해요. 5.3의 표에서 어떤 훅이 가장 알맞을까요?

> [!success]- 정답과 해설
> **`SmartLifecycle`이에요**. 시작(`start()`)과 종료(`stop()`)를 한 빈에서 짝지어 관리할 수 있고, `getPhase()`로 순서를 정할 수 있어요. 12단계에서 Lifecycle은 phase **오름차순**으로 시작하고 종료 때는 **내림차순**으로 멈춰요. Boot의 웹 서버 시작 빈(`WebServerStartStopLifecycle`)보다 **작은 phase**를 주면 웹 서버보다 먼저 시작하고, 종료 때는 웹 서버가 먼저 멈춘 뒤에 오프라인 신호를 보내요. `ApplicationReadyEvent`는 포트가 열린 **뒤**라서 ②를 만족하지 못해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. ApplicationContext의 refresh()는 어떤 순서로 동작하나요?
> `AbstractApplicationContext#refresh()`는 템플릿 메서드로, prepareRefresh → obtainFreshBeanFactory → prepareBeanFactory → postProcessBeanFactory → **invokeBeanFactoryPostProcessors** → **registerBeanPostProcessors** → initMessageSource → initApplicationEventMulticaster → onRefresh → registerListeners → **finishBeanFactoryInitialization** → finishRefresh 순서로 실행됩니다. 핵심은 BFPP로 설계도를 먼저 확정하고, BPP를 먼저 설치한 다음, 남은 싱글톤을 한꺼번에 만든다는 것입니다. 예를 들어 `@Configuration` 해석은 5단계의 `ConfigurationClassPostProcessor`가, 프록시 생성은 6단계에 설치된 자동 프록시 생성기가 11단계에서 수행합니다.
>
> ↳ **꼬리 질문**: Spring Boot에서 내장 톰캣은 언제 포트를 여나요? → 9단계 `onRefresh()`에서 웹 서버를 생성하지만 커넥터를 떼어 두고, 12단계 `finishRefresh()`의 LifecycleProcessor가 `WebServerStartStopLifecycle.start()`를 부를 때 포트를 엽니다. 그래서 모든 싱글톤이 준비된 뒤에만 요청을 받습니다.

> [!question]- Q. refresh() 도중 예외가 나면 어떻게 되나요?
> 4~12단계를 감싼 catch 블록이 WARN 로그를 남기고, 실행 중인 Lifecycle 빈을 멈추고, `destroyBeans()`로 이미 생성된 싱글톤의 소멸 콜백을 실행한 뒤, `cancelRefresh()`로 active 플래그를 내리고 예외를 다시 던집니다. 자바독의 표현대로 "전부 아니면 전무"를 지키려는 설계입니다. Boot에서는 추가로 웹 서버를 정지하고, FailureAnalyzer가 원인 보고서를 출력합니다.
>
> ↳ **꼬리 질문**: 시작 실패 로그에서 커넥션 풀 종료 로그가 보이면 그게 원인인가요? → 아닙니다. destroyBeans가 실행한 정리 결과이고, 원인은 그 앞의 첫 예외의 가장 안쪽 `Caused by`입니다.

> [!question]- Q. BeanFactoryPostProcessor와 BeanPostProcessor는 refresh()의 어디서 실행되나요?
> BFPP는 5단계에서 **빈 인스턴스가 없는 상태로** 설계도(BeanDefinition)를 수정하고, BPP는 6단계에서 인스턴스로 만들어져 등록된 뒤 11단계에서 **빈이 생성될 때마다** 호출됩니다. 그래서 BFPP를 반환하는 `@Bean` 메서드는 static이어야 하고, BPP가 일반 빈에 의존하면 그 빈이 일찍 생성되어 AOP 같은 후처리를 받지 못합니다.
>
> ↳ **꼬리 질문**: BFPP끼리, BPP끼리의 순서는? → `PriorityOrdered` → `Ordered` → 나머지 순입니다. BDRPP가 일반 BFPP보다 먼저이고, `ConfigurationClassPostProcessor`는 PriorityOrdered BDRPP라 가장 먼저 실행됩니다.

> [!question]- Q. ContextRefreshedEvent와 ApplicationReadyEvent의 차이는?
> `ContextRefreshedEvent`는 스프링 프레임워크 이벤트로 `finishRefresh()`의 마지막에, refresh가 성공할 때마다 발행됩니다. `ApplicationReadyEvent`는 Boot 이벤트로 refresh, `ApplicationStartedEvent`, Runner 실행까지 끝난 뒤 발행됩니다. 앱이 완전히 준비된 뒤의 작업(캐시 워밍업 등)은 ApplicationReadyEvent가 안전하고, 부모-자식 컨텍스트에서는 ContextRefreshedEvent가 부모에 중복 전달될 수 있다는 점도 차이입니다.

> [!question]- Q. close()를 호출하거나 JVM이 종료될 때 컨텍스트는 무엇을 하나요?
> `close()`와 종료 훅 모두 시작·종료 공용 잠금을 얻은 뒤 `doClose()`를 실행합니다. `ContextClosedEvent` 발행 → LifecycleProcessor의 `onClose()`로 SmartLifecycle을 phase 역순 정지 → `destroyBeans()`로 싱글톤 소멸 콜백 → BeanFactory 닫기 → 캐시 정리 → active=false 순서입니다. Boot는 이 정지 단계에서 graceful shutdown으로 진행 중 요청을 마무리합니다.

---

## ✅ 셀프 체크

- [ ] `refresh()`의 12단계를 순서대로 말하고, 단계마다 대표 사건을 하나씩 댈 수 있다
- [ ] BFPP · BPP · SmartLifecycle · 리스너가 각각 몇 단계에 끼어드는지 고를 수 있다
- [ ] 스택 트레이스의 `refresh(AbstractApplicationContext.java:NNN)` 줄과 예외 종류로 실패 단계를 짚을 수 있다
- [ ] `refresh`·`doCreateBean`·`registerBeanDefinition`에 조건부 브레이크포인트를 걸어 흐름을 따라갈 수 있다
- [ ] 실패 경로(`destroyBeans` → `cancelRefresh`)와 `doClose()`의 정리 순서를 소스 근거로 설명할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Additional Capabilities of the ApplicationContext (표준 이벤트, Application Startup Tracking)](https://docs.spring.io/spring-framework/reference/core/beans/context-introduction.html) — 확인 2026-10-22
- [Spring Framework Reference — Application Startup Steps](https://docs.spring.io/spring-framework/reference/core/appendix/application-startup-steps.html) — 확인 2026-10-22
- [Spring Framework Reference — Container Extension Points](https://docs.spring.io/spring-framework/reference/core/beans/factory-extension.html) — 확인 2026-10-22
- [Spring Framework 7.0.9 Javadoc — ConfigurableApplicationContext](https://docs.spring.io/spring-framework/docs/7.0.9/javadoc-api/org/springframework/context/ConfigurableApplicationContext.html) — 확인 2026-10-22
- [Spring Boot Reference — SpringApplication (Startup Failure, Application Startup tracking)](https://docs.spring.io/spring-boot/reference/features/spring-application.html) — 확인 2026-10-22
- [GitHub 이슈 #31811 — Avoid potential refresh deadlock with registerShutdownHook](https://github.com/spring-projects/spring-framework/issues/31811) — 확인 2026-10-22
- 소스 대조: `spring-framework` v7.0.9 — `AbstractApplicationContext#refresh`·`doClose`·`tryLockForShutdown`, `PostProcessorRegistrationDelegate`, `ConfigurationClassPostProcessor`, `ConfigurationClassEnhancer`(non-static BFPP 로그), `DefaultListableBeanFactory#preInstantiateSingletons`, `GenericApplicationContext#refreshBeanFactory`, `DefaultLifecycleProcessor`, `SmartLifecycle` / `spring-boot` v4.1.1 — `ServletWebServerApplicationContext`, `WebServerStartStopLifecycle`, `TomcatWebServer`, `ConnectorStartFailureAnalyzer`, `SpringApplication#run`

---

⬅️ 이전: [[02-15_BeanDefinition과_컨텍스트_계층|02-15 BeanDefinition과 컨텍스트 계층]] · 🗺 [[02-00_IoC_컨테이너_개요|파트 지도]] · ➡️ 다음: [[03-01_Environment와_프로파일|03-01 Environment · Profile · PropertySource · @Value]]
