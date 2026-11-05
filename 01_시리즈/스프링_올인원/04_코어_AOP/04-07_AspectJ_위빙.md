---
id: "04-07"
title: "AspectJ 위빙: 컴파일 타임 · 로드 타임"
part: "04 AOP — 관점 지향 프로그래밍"
track: "코어"
type: chapter
level: 심화
status: 완료
animation: 없음
star: false
verified: 2026-10-22
versions: "Spring Framework 7.0 · Spring Boot 4.1 · AspectJ 1.9.25 (순수 Java 에이전트 예제는 Java 21에서 실행 확인)"
tags: [spring, spring/core]
---

# 04-07. AspectJ 위빙: 컴파일 타임 · 로드 타임

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 프록시 방식의 한계를 넘으려면?
>
> 이 장을 마치면,
> - 컴파일 타임·포스트 컴파일·로드 타임 위빙이 **바이트코드를 언제, 어떻게 바꾸는지 설명할 수 있어요**
> - `ajc` 빌드 플러그인과 `-javaagent`·`@EnableLoadTimeWeaving`·`META-INF/aop.xml`로 **위빙을 설정할 수 있어요**
> - 생성자·필드 접근 같은 **프록시가 못 잡는 조인 포인트**를 AspectJ로 다룰 수 있어요
> - `@Configurable`로 **`new`로 만든 도메인 객체에 빈을 주입할 수 있어요**
> - 운영 복잡도를 따져 **프록시 AOP와 AspectJ 위빙 중 하나를 고를 수 있어요**
>
> ⏱ 40분 · 난이도 🔴 심화 · 선수 지식: [[04-02_AOP_용어|04-02 위빙 시점]], [[04-06_프록시의_한계와_함정|04-06 프록시의 한계]], [[01-05_클래스로더와_클래스패스|01-05 클래스로더]] · 📌 기준 Spring Framework 7.0.9 · Boot 4.1.1 · AspectJ 1.9.25 (확인 2026-10-22)

> **한 줄 요약**: 프록시는 객체 **앞에** 담당자를 세우지만, AspectJ 위빙은 **클래스 파일 자체를 고쳐** 부가 기능을 코드 안에 꿰매 넣어요. 빌드 때(`ajc`) 하든 클래스를 JVM에 올릴 때(LTW) 하든, 바뀐 클래스로 만든 **모든 객체·모든 호출**에 적용돼요 — 대신 빌드나 JVM 실행 설정이라는 **운영 비용**을 내요.

🗺 **지금 어디쯤?** `스프링 코어` › `04 AOP` › **AspectJ 위빙** — 앞 장에서 내부 호출·`private`·`final`처럼 **프록시라는 구조 때문에** 생기는 한계를 봤어요. 이 장은 그 한계를 근본적으로 넘는 방법이고, 다음 장에서는 프록시든 위빙이든 실무에서 AOP를 **어디에 쓰고 어디에 쓰지 말지** 정리해요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **`ajc`** | AspectJ 컴파일러. `javac` 대신(또는 뒤에) 돌며 애스펙트를 클래스에 엮어요 |
| **컴파일 타임 위빙(CTW)** | `ajc`가 **소스를 컴파일하면서** 엮은 `.class`를 만드는 것 |
| **포스트 컴파일 위빙** | 이미 만들어진 `.class`·JAR를 `ajc`가 **다시 읽어** 엮는 것(바이너리 위빙) |
| **로드 타임 위빙(LTW)** | 클래스 로더가 `.class`를 JVM에 **올리는 순간** 바이트를 고쳐 엮는 것 |
| **자바 에이전트(`-javaagent`)** | JVM 시작 때 `main`보다 먼저 실행돼 **클래스 로딩을 가로챌 권한**(`Instrumentation`)을 받는 JAR |
| **`ClassFileTransformer`** | 클래스 바이트를 받아 **고친 바이트를 돌려주는** 변환기. LTW의 심장이에요 |
| **`META-INF/aop.xml`** | LTW에서 "어떤 애스펙트를, 어떤 클래스에" 엮을지 적는 AspectJ 설정 파일 |
| **`spring-aspects`** | 스프링이 미리 만들어 둔 AspectJ 애스펙트 모음(`@Transactional`·`@Configurable` 등) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**에 프록시로는 풀 수 없는 요구가 쌓였어요.

1. **레거시 정산 코드의 내부 호출 30곳** — `SettlementService` 안에서 `this`로 부르는 `@Transactional(REQUIRES_NEW)` 메서드가 30개인데 쪼갤 여유가 없어요([[04-06_프록시의_한계와_함정|04-06]] 연습 3).
2. **`new`로 만든 도메인 객체** — 재고 `Stock`은 JPA나 `new Stock("라떼", 10)`으로 만들어져 프록시도 없고, 품절 알림용 `NotificationService`도 주입받을 수 없어요.
3. **필드 변경 감시** — "재고 수량 필드가 바뀔 때마다 기록"은 **필드 쓰기**라 메서드 실행만 아는 스프링 AOP로는 못 해요([[04-02_AOP_용어|04-02]] 4.2).

세 경우 모두 **"호출이 프록시를 지나가느냐"**와 상관없이 동작해야 해요. **해결 아이디어**: 담당자를 앞에 세우지 말고, **클래스 자체에** 규칙을 새겨 넣자. 그러면 그 클래스로 만든 객체는 누가, 어떻게 만들고 부르든 규칙을 따라요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면 — 담당자를 세우느냐, 매뉴얼에 새기느냐
> 스프링 AOP는 직원 앞에 **매장 규칙 담당자(프록시)**를 세워요. 하지만 직원이 **혼자** 하는 일(내부 호출), 매니저가 고용하지 않은 **임시 직원**(`new` 객체), **재료를 직접 바꾸는 일**(필드 쓰기)은 담당자가 볼 수 없어요.
>
> AspectJ 위빙은 **업무 매뉴얼 자체에 규칙을 인쇄**해요. **컴파일 타임 위빙**은 매뉴얼을 **인쇄할 때** 찍고(`ajc`), **로드 타임 위빙**은 직원이 **출근해 매뉴얼을 펼치는 순간** 덧붙여요(에이전트). 이제 누구든 **매뉴얼을 보고 일하는 한** 규칙을 지켜요.
>
> **비유와 실제가 다른 점**: 인쇄된 규칙은 **그 매뉴얼을 쓰는 모든 직원**에게 적용돼서 "바리스타 A에게만"(`bean()`) 같은 선택이 안 돼요. 그리고 담당자처럼 **잠깐 빼 두기 어려워요** — 다시 인쇄(빌드)하거나 출근 절차(JVM 옵션)를 바꿔야 해요.

---

## 4. 🟢 핵심 개념과 동작 원리

같은 로그 애스펙트가 세 시점에 엮이는 모습이에요.

```mermaid
flowchart LR
    S["OrderService.java"] -->|"javac"| C["OrderService.class<br>(원본)"]
    S -->|"1 ajc 컴파일 타임"| W["위빙된 .class"]
    C -->|"2 ajc 포스트 컴파일"| W
    C -->|"3 클래스 로딩 순간<br>에이전트·변환기"| J["JVM 안의 클래스<br>(위빙됨)"]
    W --> J
    C -->|"4 런타임"| P["원본 클래스 + 프록시 객체<br>(스프링 AOP)"]
    classDef woven fill:#EBFBEE,stroke:#2B8A3E,color:#1F2328
    classDef proxy fill:#E7F0FF,stroke:#2F6FEB,color:#1F2328
    class W,J woven
    class P proxy
```

1. **컴파일 타임 위빙** — `ajc`가 `.java`와 애스펙트를 함께 컴파일해 처음부터 **엮인 `.class`**를 만들어요.
2. **포스트 컴파일 위빙** — `javac`·Kotlin·Lombok이 만든 `.class`나 남의 JAR를 `ajc`가 다시 읽어 엮어요.
3. **로드 타임 위빙** — `.class`는 원본 그대로 배포하고, JVM이 클래스를 처음 올리는 순간 **변환기**가 바이트를 고쳐요(5.1에서 직접 해 봐요).
4. **런타임 프록시(비교용)** — 스프링 AOP는 클래스를 건드리지 않고 객체 앞에 프록시를 세워요([[04-03_스프링_AOP_구조|04-03]]).

1~3은 결과가 같아요. **JVM 안의 클래스 자체가 바뀌어** 있으니 `new`로 만들든 `this`로 부르든 부가 기능이 실행돼요.

### 4.1 AspectJ가 잡는 조인 포인트

| 조인 포인트 | AspectJ 지시자 | 스프링 AOP | Spring Café 예 |
|---|---|:-:|---|
| 메서드 **실행** | `execution` | ✅ | `OrderService.createOrder()` 본문 실행 |
| 메서드 **호출**(호출하는 쪽 코드) | `call` | ❌ | `OrderController`가 `createOrder()`를 부르는 그 줄 |
| 생성자 실행·객체 초기화 | `execution(*.new(..))`, `initialization` | ❌ | `new Stock("라떼", 10)` |
| 필드 읽기·쓰기 | `get`, `set` | ❌ | `stock.quantity = 0` |
| 예외 처리 블록 | `handler` | ❌ | `catch (PaymentException e)` 진입 |
| 실행 흐름·코드 위치 | `cflow`(호출 흐름 안), `withincode`(특정 메서드 코드 안) | ❌ | "결제 처리 흐름 안의 DB 호출만" |

`call`과 `execution`의 차이도 알아 두세요. `call`은 **호출하는 쪽** 바이트코드에 엮이고, `execution`은 **호출되는 메서드** 쪽에 엮여요. 그래서 `call`은 호출자 클래스까지 위빙 대상이어야 효과가 있어요.

### 4.2 컴파일 타임·포스트 컴파일 위빙 — 빌드에서 끝내기

- **도구**: Maven은 `dev.aspectj:aspectj-maven-plugin`(`compile`·`test-compile` 골, MojoHaus 플러그인의 유지보수 포크), Gradle은 freefair의 `io.freefair.aspectj`(`javac` 대신 `ajc`) 또는 `io.freefair.aspectj.post-compile-weaving`(`javac`·Kotlin 뒤에 `ajc`) 플러그인이에요.
- **애스펙트 경로(aspectpath)**: 다른 JAR에 든 애스펙트를 내 코드에 엮을 때. `spring-aspects`를 여기에 넣으면 `@Transactional`·`@Configurable` 애스펙트가 내 클래스에 엮여요.
- **인패스(inpath)**: 남의 JAR를 **엮어서 출력에 포함**할 때.
- **실행 시 필요한 것**: 엮인 코드가 부르는 `aspectjrt`(런타임 라이브러리)뿐이에요. JVM 옵션은 필요 없어요.

### 4.3 로드 타임 위빙 — 두 가지 에이전트

| 방식 | JVM 옵션 | 스프링 설정 | 범위 |
|---|---|---|---|
| **AspectJ 순정 에이전트** | `-javaagent:aspectjweaver.jar` | 필요 없음 | JVM 전체, **JVM 시작부터** |
| **스프링 LTW** | `-javaagent:spring-instrument.jar` (Tomcat·JBoss/WildFly·GlassFish는 생략 가능) | `@EnableLoadTimeWeaving` | **애플리케이션 클래스 로더 단위** |

둘 다 `META-INF/aop.xml`로 엮을 애스펙트와 대상을 정해요. 레퍼런스는 순정 에이전트가 "JVM-wide setting"이라 거칠고 스프링은 "per-`ClassLoader` basis"라 여러 앱이 사는 서버에 맞다고 해요. **JVM 하나에 앱 하나인 부트 앱**이라면 어느 쪽이든 쓸 수 있어요.

### 4.4 `@Configurable` — `new`로 만든 객체에 빈 주입

`@Configurable`은 "**`new`로 만들어져도 스프링이 설정해 줘**"라는 표시예요. `spring-aspects`의 `AnnotationBeanConfigurerAspect`가 이 클래스의 **생성(초기화) 조인 포인트**에 엮여야 동작하니 **위빙이 필수**예요. `@EnableSpringConfigured`로 켜고, 주입은 기본이 생성자 실행 **후**, `preConstruction = true`면 생성자 본문 **전**이에요. 레퍼런스 경고: 일반 빈으로도 등록된 클래스에 붙이면 **두 번 초기화**되고, 애스펙트 설정 **전에** 만든 객체는 주입을 못 받아요.

### 4.5 스프링 기능을 AspectJ 모드로 — 프록시 대신 위빙

`@EnableTransactionManagement`·`@EnableCaching`·`@EnableAsync`의 `mode`를 `AdviceMode.ASPECTJ`로 바꾸면 프록시 대신 `spring-aspects`의 애스펙트(`AnnotationTransactionAspect` 등)를 써요. 레퍼런스: "Methods of any visibility may be annotated, including private methods" — 내부 호출·`private`에도 트랜잭션이 걸려요. 단, 클래스가 **실제로 위빙돼 있어야** 해요(7장 함정 2).

### 4.6 선택 기준 — 운영 복잡도까지 포함해서

| 기준 | 스프링 AOP(프록시) | CTW / 포스트 컴파일 | LTW |
|---|---|---|---|
| 빌드 변경 | 없음 | **`ajc` 플러그인 필요** | 없음 (`aop.xml` 추가) |
| 실행 변경 | 없음 | 없음 (`aspectjrt`만) | **`-javaagent`** (서버에 따라 생략) |
| 기동 비용 | 프록시 생성 | 없음 | **클래스 로딩마다 위빙** |
| 호출 비용 | 프록시 + 인터셉터 체인 | 엮인 코드 직접 실행 | 엮인 코드 직접 실행 |
| 잡는 범위 | 빈의 메서드 실행 | 엮인 클래스의 거의 모든 조인 포인트 | 로드 후 엮인 클래스 전부 |

레퍼런스의 원칙은 "**동작하는 것 중 가장 단순한 것**"이에요([[04-02_AOP_용어|04-02]] 4.5). 스프링 빈의 메서드면 프록시, 도메인 객체·필드·생성자·대량의 내부 호출이 **반드시** 필요할 때만 위빙이에요.

---

## 5. 🟡 코드로 보기

> 5.1은 **순수 Java**(Java 21에서 실제로 빌드·실행)예요. 5.2~5.5는 Spring Framework 7.0.9 · Boot 4.1.1 · AspectJ 1.9.25 기준으로 API를 대조한 설정이고(이 환경에선 `ajc`·스프링을 실행하지 않았어요), 출력은 코드 논리로 계산했어요. `package`·`import`는 생략했어요.

### 5.1 로드 타임 위빙을 손으로 — 자바 에이전트 + 변환기 (순수 Java)

LTW의 핵심은 "클래스가 JVM에 올라가기 **직전에** 바이트를 바꿔치기"예요. AspectJ 위버가 만들어 낼 결과를 손으로 써 둔 클래스(`woven/`)를 준비하고, 에이전트가 로딩 순간 바꿔치기하게 했어요.

```java
// src/cafe/OrderService.java — 원본: 로그 코드가 한 줄도 없다
public class OrderService {
    public String order(String member, String menu) {
        return createOrder(member, menu);                // ① 내부 호출(this.createOrder)
    }
    public String createOrder(String member, String menu) {
        System.out.println("  주문 생성: " + member + " / " + menu);
        return "A-001";
    }
}

// woven/cafe/OrderService.java — ajc가 '로그 애스펙트'를 엮어 만들어 낼 클래스를 흉내 낸 것
//   (createOrder 첫 줄에 System.out.println("[LOG] createOrder 시작"); 한 줄만 다르다)

// src/cafe/CafeMain.java
public class CafeMain {
    public static void main(String[] args) {
        System.out.println("main 시작");
        OrderService service = new OrderService();       // ② 스프링 빈이 아니라 new
        System.out.println("결과: " + service.order("태인", "아메리카노"));
    }
}

// agent/CafeWeavingAgent.java — 매니페스트에 Premain-Class: CafeWeavingAgent
public class CafeWeavingAgent {
    public static void premain(String wovenDir, Instrumentation inst) {          // ③ main보다 먼저
        System.out.println("[agent] premain — 변환기 등록");
        inst.addTransformer(new ClassFileTransformer() {
            @Override
            public byte[] transform(ClassLoader loader, String className, Class<?> redefined,
                                    ProtectionDomain domain, byte[] original) {
                if (!"cafe/OrderService".equals(className)) {
                    return null;                                                  // ④ null = 손대지 않음
                }
                try {
                    System.out.println("[weaver] " + className + " 로딩 직전 → 위빙된 바이트코드로 교체");
                    return Files.readAllBytes(Path.of(wovenDir, className + ".class"));
                } catch (Exception e) {
                    return null;
                }
            }
        });
    }
}
```

```
$ java -cp out cafe.CafeMain
main 시작
  주문 생성: 태인 / 아메리카노
결과: A-001

$ java -javaagent:cafe-agent.jar=wovenout -cp out cafe.CafeMain
[agent] premain — 변환기 등록
main 시작
[weaver] cafe/OrderService 로딩 직전 → 위빙된 바이트코드로 교체
[LOG] createOrder 시작
  주문 생성: 태인 / 아메리카노
결과: A-001
```

① **내부 호출**인데도 `[LOG]`가 찍혔어요. 클래스 자체가 바뀌었으니까요([[04-06_프록시의_한계와_함정|04-06]]과 정반대). ② 컨테이너도 빈도 없이 `new`로 만든 객체예요.
③ `-javaagent` JAR의 `premain`이 `main`보다 먼저 `Instrumentation`을 받아요. `spring-instrument.jar`는 이걸 **저장만** 하고, 변환기 등록은 나중에 스프링이 해요(🔬 2).
④ `[weaver]`가 `main 시작` **뒤에** 찍혔어요. 클래스는 **처음 쓰일 때** 로드되고 변환기는 그 순간에만 끼어들어요(7장 함정 1의 원리).

진짜 AspectJ 위버는 `woven/`을 손으로 만들 필요 없이 `aop.xml`의 애스펙트를 읽어 **바이트를 직접 고쳐요**. 이 예제는 "언제·어디서 바뀌는가"만 보여 줘요.

### 5.2 필드 쓰기를 감시하는 AspectJ 애스펙트 + 스프링 빈 연결

```java
@Aspect                                                                     // ① @Component 아님
public class StockChangeAspect {
    private NotificationService notificationService;
    public void setNotificationService(NotificationService ns) { this.notificationService = ns; }

    @Before("set(int cafe.stock.Stock.quantity) && args(newQuantity) && target(stock)")   // ② 필드 쓰기
    public void watch(Stock stock, int newQuantity) {
        System.out.println("[재고 감시] " + stock.getMenuName() + ": " + stock.getQuantity() + " → " + newQuantity);
        if (newQuantity == 0) notificationService.send(stock.getMenuName() + " 품절");
    }
}

public class Stock {                                                        // 빈 아님, JPA·new로 생성
    private final String menuName;
    private int quantity;
    public Stock(String menuName, int quantity) { this.menuName = menuName; this.quantity = quantity; }   // ③
    public void decrease(int amount) { this.quantity -= amount; }
    public String getMenuName() { return menuName; }
    public int getQuantity() { return quantity; }
}

@Configuration
public class AspectWiringConfig {
    @Bean
    StockChangeAspect stockChangeAspect(NotificationService notificationService) {
        StockChangeAspect aspect = Aspects.aspectOf(StockChangeAspect.class);   // ④ AspectJ가 만든 싱글톤
        aspect.setNotificationService(notificationService);
        return aspect;
    }
}
// Stock latte = new Stock("라떼", 1); latte.decrease(1);  — ajc로 위빙된 경우 출력:
// [재고 감시] 라떼: 0 → 1
// [재고 감시] 라떼: 1 → 0
// (그리고 notificationService.send("라떼 품절"))
```

① 인스턴스는 **AspectJ 런타임**이 만들어요. `@Component`로 스프링이 따로 만들면 위빙된 코드가 쓰는 것과 다른 객체가 돼요.
② `set`은 필드 대입 지점, `args(newQuantity)`는 **대입될 새 값**, `target(stock)`은 그 필드의 주인이에요. 스프링 AOP에선 쓸 수 없는 식이에요([[04-05_포인트컷_표현식|04-05]] 오해 3).
③ **생성자 안의 대입도 필드 쓰기**라서 첫 줄 `라떼: 0 → 1`이 찍혀요. 위빙은 "생각보다 많이" 잡는다는 걸 보여 줘요.
④ 레퍼런스가 안내하는 `factory-method="aspectOf"` 방식을 자바 설정으로 쓴 거예요. `org.aspectj.lang.Aspects.aspectOf()`가 AspectJ가 만든 싱글톤을 돌려주고, 스프링은 거기에 의존성만 넣어요.

### 5.3 빌드에 `ajc` 넣기 — Gradle · Maven

```groovy
// build.gradle — javac 뒤에 ajc를 돌리는 포스트 컴파일 위빙
plugins {
    id 'java'
    id 'io.freefair.aspectj.post-compile-weaving' version '<최신 버전>'
}
dependencies {
    implementation 'org.aspectj:aspectjrt'                 // ① 부트 4.1.1이 1.9.25.1로 관리
    aspect 'org.springframework:spring-aspects'            // ② 스프링 애스펙트를 내 클래스에 엮기
}
```

```xml
<!-- pom.xml -->
<plugin>
    <groupId>dev.aspectj</groupId>
    <artifactId>aspectj-maven-plugin</artifactId>
    <version>1.14.1</version>
    <configuration>
        <complianceLevel>21</complianceLevel>
        <aspectLibraries>   <!-- ② ajc -aspectpath -->
            <aspectLibrary><groupId>org.springframework</groupId><artifactId>spring-aspects</artifactId></aspectLibrary>
        </aspectLibraries>
    </configuration>
    <executions><execution><goals><goal>compile</goal><goal>test-compile</goal></goals></execution></executions>
</plugin>
```

① 엮인 코드는 실행 때 `aspectjrt`를 불러요(버전은 부트 의존성 관리가 맞춰 줘요). ② `aspect`(Gradle)·`aspectLibraries`(Maven)는 `ajc`의 **aspectpath**예요. 남의 JAR **자체를** 엮으려면 Gradle `inpath`·Maven `weaveDependencies`예요.

### 5.4 로드 타임 위빙 — `@EnableLoadTimeWeaving` + `aop.xml`

```java
@Configuration
@EnableLoadTimeWeaving                                   // ① 기본 aspectjWeaving = AUTODETECT
@EnableSpringConfigured                                  // 5.5의 @Configurable도 쓸 때
public class WeavingConfig {
}
```

```xml
<!-- src/main/resources/META-INF/aop.xml -->
<aspectj>
    <weaver>
        <include within="cafe..*"/>                      <!-- ② 내 패키지만 엮는다 -->
    </weaver>
    <aspects>
        <aspect name="cafe.stock.StockChangeAspect"/>
    </aspects>
</aspectj>
```

```
java -javaagent:/path/to/spring-instrument-7.0.9.jar -jar cafe.jar        # ③ 스프링 LTW
java -javaagent:/path/to/aspectjweaver-1.9.25.1.jar -jar cafe.jar         #    또는 AspectJ 순정 에이전트(@EnableLoadTimeWeaving 불필요)
```

① `AUTODETECT`는 클래스패스에 `META-INF/aop.xml`이 **있을 때만** AspectJ 위빙을 켜요. `ENABLED`·`DISABLED`로 강제할 수도 있어요.
② 레퍼런스 권고: 애플리케이션 패키지만 엮어야 AspectJ 덤프 파일·경고 같은 부작용이 없고 효율적이에요.
③ 부트의 실행 JAR는 Tomcat처럼 **스스로 변환기를 받는 클래스 로더**가 아니라서 에이전트가 필요해요. 없으면 `DefaultContextLoadTimeWeaver`가 "Specify a custom LoadTimeWeaver or start your Java virtual machine with Spring's agent: -javaagent:spring-instrument-{version}.jar"로 기동을 멈춰요(🔬 1).

### 5.5 `@Configurable` — 도메인 객체에 서비스 주입

```java
@Configurable(preConstruction = true)                     // ① 생성자 본문 전에 주입
public class Stock {
    @Autowired private transient NotificationService notificationService;  // ② new로 만들어도 채워진다
    private final String menuName;
    private int quantity;

    public Stock(String menuName, int quantity) { this.menuName = menuName; this.quantity = quantity; }

    public void decrease(int amount) {
        this.quantity -= amount;
        if (quantity == 0) notificationService.send(menuName + " 품절");      // ③ 도메인이 직접 알림
    }
}
// new Stock("라떼", 1).decrease(1);  → notificationService.send("라떼 품절") 호출
```

① 기본은 생성자 실행 **후** 주입이라 생성자 안에서는 `null`이에요. ② 레퍼런스는 `autowire` 속성보다 **명시적 `@Autowired`**를 권해요(`transient`는 직렬화 제외).
③ 도메인 객체가 협력 객체를 직접 쓰는 **풍부한 도메인 모델** 스타일이에요. 숨은 의존이 생기니 신중히(6장 오해 3).

> [!example] 🧪 직접 해보기
> 1. 5.1을 따라 해 보세요: `out/`·`wovenout/`에 각각 컴파일하고, 에이전트를 `Premain-Class: CafeWeavingAgent` 매니페스트로 JAR로 묶어 두 명령을 실행해요(한글이 `??`면 `-Dstdout.encoding=UTF-8`).
> 2. `CafeMain`의 `main` 첫 줄에 `OrderService.class.getName();`을 넣고 다시 실행해 보세요. 클래스 로딩 시점이 앞당겨져 `[weaver]` 줄이 `main 시작` **앞으로** 와요 — 변환기는 "로딩 순간"에만 일한다는 증거예요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`@EnableLoadTimeWeaving`만 붙이면 로드 타임 위빙이 된다"
> **왜 그렇게 생각하기 쉬울까?** 다른 `@Enable…`은 붙이기만 하면 동작하니까요.
> ✅ **사실**: ① 변환기를 받을 환경(스프링 에이전트 또는 Tomcat·JBoss/WildFly·GlassFish 로더), ② `META-INF/aop.xml`(기본 `AUTODETECT`는 이 파일이 없으면 위빙을 **끄고** 넘어가요), ③ `aspectjweaver`가 모두 있어야 해요. ②가 빠지면 에러도 없이 아무 일도 안 일어나요.

> [!failure] ❌ 오해 2: "AspectJ를 도입하면 스프링 AOP는 버려야 한다"
> **왜 그렇게 생각하기 쉬울까?** 둘 다 `@Aspect`를 쓰니 하나만 골라야 할 것 같아요.
> ✅ **사실**: 같이 써요. 빈의 메서드는 프록시로, 도메인 객체·필드는 위빙으로 나누는 게 레퍼런스의 혼용 방식이에요. 다만 **같은 애스펙트가 양쪽에 노출되면** 두 번 실행될 수 있어, 레퍼런스는 `<aop:include>`(자바 설정: `AnnotationAwareAspectJAutoProxyCreator#setIncludePatterns`)로 프록시용 애스펙트를 제한하라고 해요. 6.1.15부터는 `ajc` 컴파일 애스펙트를 프록시에서 빼는 `spring.aop.ajc.ignore` 시스템 속성도 있어요.

> [!failure] ❌ 오해 3: "`@Configurable`이면 엔티티에 서비스를 넣는 게 정석이다"
> **왜 그렇게 생각하기 쉬울까?** DDD의 '풍부한 도메인 모델'과 잘 맞아 보여요.
> ✅ **사실**: 동작은 하지만 위빙이 필수이고, 테스트에서 `new Stock()`이 컨테이너 상태에 따라 다르게 동작하며, 애스펙트 설정 **전에** 만든 객체는 주입을 못 받아요. 대부분은 **도메인 이벤트**([[10-06_Auditing과_도메인_이벤트|10-06]])나 파라미터로 협력 객체를 넘기는 쪽이 단순해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 위빙 전에 로드된 클래스는 영영 안 엮인다
> **증상**: LTW를 켰는데 어떤 클래스는 엮이고 어떤 클래스는 안 엮여요. 재시작 순서에 따라 달라지기도 해요.
> **원인**: 변환기는 클래스가 **로드되는 순간**에만 일해요(5.1 ④, 🧪 2). 스프링 LTW는 빈 팩터리 후처리 단계에서 `AspectJWeavingEnabler`가 변환기를 등록하므로, 그 **전에** 로드된 클래스(설정 클래스가 직접 참조한 도메인 타입 등)는 원본 그대로예요.
> **해결**: JVM 시작부터 엮는 **AspectJ 순정 에이전트**(`-javaagent:aspectjweaver.jar`)나 빌드 때 끝내는 **CTW**로 바꿔요.

> [!warning] ⚠️ 함정 2: `mode = AdviceMode.ASPECTJ`로 바꿨더니 트랜잭션이 사라졌다
> **증상**: 내부 호출 문제를 풀려고 `@EnableTransactionManagement(mode = AdviceMode.ASPECTJ)`로 바꿨는데, 이제 **어디에도** 트랜잭션이 안 걸려요.
> **원인**: ASPECTJ 모드는 프록시를 만들지 않고 `AnnotationTransactionAspect`가 클래스에 **엮여 있기를 기대**해요. 위빙 설정(`spring-aspects`를 aspectpath에 넣은 CTW, 또는 LTW)이 없으면 아무도 트랜잭션을 시작하지 않아요.
> **해결**: 5.3·5.4의 위빙을 먼저 구성하고, 통합 테스트에서 `TransactionSynchronizationManager.isActualTransactionActive()`로 확인해요.

> [!warning] ⚠️ 함정 3: 다른 컴파일러·도구와의 궁합
> **증상**: Lombok 게터가 사라지거나, Kotlin 클래스가 안 엮이거나, IDE와 CLI 빌드 결과가 달라요.
> **원인**: CTW는 `javac` 대신 `ajc`가 컴파일해서 다른 애노테이션 프로세서·컴파일러와 단계가 엉킬 수 있어요.
> **해결**: `javac`·`kotlinc` 뒤에 엮는 **포스트 컴파일 위빙**(freefair `post-compile-weaving`)을 써요(`.aj` 소스는 CTW 필요).

**베스트 프랙티스**

- **위빙 범위는 내 패키지로** — `aop.xml`의 `<include within="cafe..*"/>`, 포인트컷엔 `within(cafe..*)`.
- **`-showWeaveInfo`(Maven `showWeaveInfo`)로 무엇이 엮였는지 빌드 로그에 남기기** — "어디에 들어갔는지 모르는 코드"를 줄여요.
- **도입 전 질문** — "클래스 분리·도메인 이벤트로 안 되나?" 위빙은 팀 전체의 빌드·배포·디버깅 방식을 바꾸는 결정이에요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Framework 7.0.9** 소스로 스프링 LTW와 `@Configurable`이 엮이는 과정을 따라가요.

> [!info]- 🔬 소스 코드로 확인 1 — `@EnableLoadTimeWeaving`에서 변환기 등록까지 (펼치기)
> 1. `@EnableLoadTimeWeaving` = `@Import(LoadTimeWeavingConfiguration.class)`. 이 설정이 `"loadTimeWeaver"`(`ConfigurableApplicationContext.LOAD_TIME_WEAVER_BEAN_NAME`) 빈을 만들어요. `LoadTimeWeavingConfigurer`가 있으면 그 위버, 없으면 `DefaultContextLoadTimeWeaver`예요.
> 2. `DefaultContextLoadTimeWeaver#setBeanClassLoader()`의 선택 순서: 클래스 로더 이름이 `org.apache.catalina`·`org.glassfish`·`org.jboss.modules`로 시작하면 `TomcatLoadTimeWeaver`·`GlassFishLoadTimeWeaver`·`JBossLoadTimeWeaver` → 에이전트가 있으면 `InstrumentationLoadTimeWeaver` → 아니면 `ReflectiveLoadTimeWeaver`(로더에 `addTransformer` 메서드가 있어야 함). 마지막도 실패하면 "Specify a custom LoadTimeWeaver or start your Java virtual machine with Spring's agent: -javaagent:spring-instrument-{version}.jar"예요.
> 3. `aspectjWeaving`이 `ENABLED`이거나 `AUTODETECT` + `META-INF/aop.xml` 존재면 `AspectJWeavingEnabler.enableAspectJWeaving()`이 AspectJ의 `ClassPreProcessorAgentAdapter`를 `AspectJClassBypassingClassFileTransformer`(`org.aspectj` 클래스는 건너뜀)로 감싸 위버에 등록해요.
> 4. `AbstractApplicationContext`는 `loadTimeWeaver` 빈을 발견하면 `LoadTimeWeaverAwareProcessor`와 타입 확인용 임시 로더(`ContextTypeMatchClassLoader`)를 설정해, 빈 정의를 훑는 동안 진짜 클래스가 미리 로드되는 걸 줄여요. `finishBeanFactoryInitialization()`에서 임시 로더를 해제해요.
>
> 📁 `spring-context/.../context/annotation/LoadTimeWeavingConfiguration.java`, `.../context/weaving/DefaultContextLoadTimeWeaver.java`, `.../context/weaving/AspectJWeavingEnabler.java`, `.../context/support/AbstractApplicationContext.java`

> [!info]- 🔬 소스 코드로 확인 2 — 스프링 에이전트는 '저장'만 한다 (펼치기)
> `InstrumentationSavingAgent`의 `premain()`·`agentmain()`은 받은 `Instrumentation`을 `static volatile` 필드에 넣는 게 전부예요(`spring-instrument` 매니페스트의 `Premain-Class`·`Agent-Class`). 등록은 `InstrumentationLoadTimeWeaver#addTransformer()`가 하는데, 변환기를 `FilteringClassFileTransformer`로 감싸 **지정한 클래스 로더의 클래스만** 변환해요. JVM 전역 에이전트로도 '클래스 로더 단위' 위빙이 되는 이유예요. 5.1의 `CafeWeavingAgent`는 저장과 등록을 한곳에서 한 셈이에요.
>
> 📁 `spring-instrument/.../instrument/InstrumentationSavingAgent.java`, `spring-context/.../instrument/classloading/InstrumentationLoadTimeWeaver.java`

> [!info]- 🔬 소스 코드로 확인 3 — `@Configurable`은 '생성' 조인 포인트에 엮인다 (펼치기)
> `spring-aspects`의 AspectJ 코드(`.aj`)예요.
> ```java
> // AnnotationBeanConfigurerAspect.aj
> declare parents: @Configurable * implements ConfigurableObject;          // 표시 인터페이스를 '덧붙임'
> private pointcut preConstructionConfigurationSupport(Configurable c) : @this(c) && if (c.preConstruction());
>
> // AbstractInterfaceDrivenDependencyInjectionAspect.aj
> public pointcut beanConstruction(Object bean) :
>         initialization(ConfigurableObject+.new(..)) && this(bean);         // 객체 '초기화' 조인 포인트
> ```
> `declare parents`는 인트로덕션([[04-02_AOP_용어|04-02]] 4.1), `initialization`은 프록시로는 절대 못 잡는 생성 조인 포인트예요. 잡히면 `BeanConfigurerSupport#configureBean()`이 빈 팩터리로 의존성을 채워요. `@EnableSpringConfigured` → `SpringConfiguredConfiguration`이 `AnnotationBeanConfigurerAspect.aspectOf()`를 빈으로 등록해 `BeanFactory`를 넣어 줘요(5.2 ④와 같은 패턴).
>
> 📁 `spring-aspects/.../beans/factory/aspectj/AnnotationBeanConfigurerAspect.aj`, `.../AbstractInterfaceDrivenDependencyInjectionAspect.aj`, `spring-aspects/.../context/annotation/aspectj/SpringConfiguredConfiguration.java`

> [!info]- 🔬 소스 코드로 확인 4 — ASPECTJ 모드와 '이중 적용' 방지 (펼치기)
> - `TransactionManagementConfigurationSelector`는 `ASPECTJ`면 `AspectJTransactionManagementConfiguration`을 골라 `AnnotationTransactionAspect.aspectOf()`를 빈으로 꺼내요. 이 애스펙트의 포인트컷은 `execution(public * ((@Transactional *)+).*(..)) && within(@Transactional *)`(클래스 레벨이면 public만) 또는 `execution(@Transactional * *(..))`(메서드면 접근제어자 무관)예요.
> - `AspectJExpressionPointcut#matches(Class)`는 애스펙트와 타깃이 **둘 다 `ajc`로 컴파일됐으면**(`ajc$` 필드) "이미 위빙됨"으로 보고 `false`를 돌려줘요. `AbstractAspectJAdvisorFactory#isAspect()`는 `spring.aop.ajc.ignore=true`(`@since 6.1.15`)면 `ajc` 컴파일 애스펙트를 프록시용으로 쓰지 않아요.
>
> 📁 `spring-tx/.../annotation/TransactionManagementConfigurationSelector.java`, `spring-aspects/.../transaction/aspectj/AnnotationTransactionAspect.aj`, `spring-aop/.../aspectj/annotation/AbstractAspectJAdvisorFactory.java`

> [!info]- 🔬 설계 의도 — 왜 위빙은 '선택 사항'일까 (펼치기)
> 기본은 프록시로 두어 평범한 `javac`·`java -jar`로 대부분을 풀고, 같은 애노테이션을 둔 채 **모드만 바꿔** 위빙으로 넘어갈 탈출구를 열어 뒀어요. 클래스 로더 단위 LTW는 한 서버에 여러 앱을 올리던 시절의 요구였고, JVM 하나에 앱 하나인 부트 앱이라면 AspectJ 순정 에이전트나 CTW가 더 단순할 수 있어요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | 2001 | AspectJ 첫 공개 (Xerox PARC) | 전용 컴파일러·위버를 가진 완전한 AOP |
> | Spring 2.0 | `@Configurable`, `InstrumentationLoadTimeWeaver`·`InstrumentationSavingAgent` (`@since 2.0`) | 도메인 객체 DI와 스프링 LTW의 시작 |
> | Spring 2.5 | `AspectJWeavingEnabler`, `DefaultContextLoadTimeWeaver`, `<context:load-time-weaver/>` (`@since 2.5`) | 서버별 위버 자동 선택 |
> | Spring 3.1 | `@EnableLoadTimeWeaving`, `@EnableSpringConfigured` (`@since 3.1`) | 자바 설정으로 위빙 켜기 |
> | Spring 6.1.15 | `spring.aop.ajc.ignore` 시스템 속성 | `ajc` 위빙 + 자동 프록시를 함께 쓸 때 이중 실행 방지 |
> | 2025-10 | AspectJ 1.9.25 — Java 25 지원 (컴파일러는 JDK 17+, `aspectjrt`·`aspectjweaver`는 JRE 8+) | Framework 7.0.9는 1.9.25, Boot 4.1.1은 1.9.25.1을 관리 |
>
> 원리(바이트코드 변환·자바 에이전트)는 그대로이고, 바뀐 건 **빌드 도구**와 **새 자바를 따라가는 AspectJ 릴리스**예요. JDK를 올릴 땐 AspectJ 버전부터 확인하세요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 위빙 = **클래스 자체를 고치기**. CTW(`ajc` 컴파일) · 포스트 컴파일(`.class`·JAR 재처리) · LTW(로딩 순간 변환기).
> - 그래서 `new` 객체·내부 호출·`private`·생성자·필드 쓰기까지 잡아요. 대신 빈 단위 선택(`bean()`)은 못 해요.
> - LTW = **에이전트**(`spring-instrument` 또는 `aspectjweaver`) + **`META-INF/aop.xml`** (+ 스프링 LTW면 `@EnableLoadTimeWeaving`). 로드 전에만 엮을 수 있어요.
> - `@Configurable`·`AdviceMode.ASPECTJ`는 `spring-aspects` 애스펙트가 **엮여 있어야** 동작해요.
> - 🔑 **한 문장 암기**: "**프록시는 문 앞에 서고, 위빙은 매뉴얼에 새긴다 — 새기려면 인쇄(빌드)나 출근 절차(에이전트)를 바꿔야 한다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[04-02_AOP_용어|04-02 위빙 시점]], [[04-06_프록시의_한계와_함정|04-06 프록시의 한계]], [[01-05_클래스로더와_클래스패스|01-05 클래스로더]]
- 이 장을 기반으로 하는 개념: [[04-08_실무_AOP_패턴|04-08 실무 AOP 패턴]], [[08-06_Transactional_동작_원리|08-06 @Transactional 동작 원리]], [[16-07_AOT와_네이티브_이미지|16-07 AOT와 네이티브 이미지]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.2의 애스펙트가 위빙된 상태에서 아래 코드를 실행하면 `[재고 감시]` 줄은 몇 번, 어떤 내용으로 찍힐까요?

```java
Stock latte = new Stock("라떼", 3);
latte.decrease(1);
latte.decrease(2);
```

> [!success]- 정답과 해설
> **세 번**이에요. `라떼: 0 → 3`(생성자 안의 대입), `라떼: 3 → 2`, `라떼: 2 → 0`. `-=`도 필드 쓰기라 매번 잡히고, 마지막에 `newQuantity == 0`이라 품절 알림도 보내요. 생성자 대입이 잡힌다는 걸 놓치기 쉬워요 — 생성자를 빼고 싶으면 `&& !withincode(cafe.stock.Stock.new(..))`를 붙여요.

**문제 2. (버그 찾기)** 부트 앱에 아래를 추가하고 `java -jar cafe.jar`로 실행했더니 기동이 실패했어요. 원인과 해결은?

```java
@Configuration
@EnableLoadTimeWeaving(aspectjWeaving = EnableLoadTimeWeaving.AspectJWeaving.ENABLED)
public class WeavingConfig { }
```

> [!success]- 정답과 해설
> 부트 실행 JAR의 클래스 로더는 변환기 등록 메서드가 없고 에이전트도 없어서, `DefaultContextLoadTimeWeaver`가 `ReflectiveLoadTimeWeaver`를 만들지 못하고 "…start your Java virtual machine with Spring's agent: -javaagent:spring-instrument-{version}.jar" 예외를 던져요. `java -javaagent:spring-instrument-7.0.9.jar -jar cafe.jar`로 실행하거나, 스프링 LTW 대신 AspectJ 순정 에이전트나 CTW를 써요. `META-INF/aop.xml`도 있어야 엮을 애스펙트를 알 수 있어요.

**문제 3. (설계 선택)** 다음 중 AspectJ 위빙이 **꼭 필요한** 것과, 더 단순한 대안이 있는 것을 나눠 보세요.
(가) 모든 `@Service` 빈의 public 메서드 실행 시간 측정 (나) 레거시 `SettlementService`의 내부 호출 30곳에 `REQUIRES_NEW` 트랜잭션 (다) JPA 엔티티 `Stock`의 `quantity` 필드 변경 감사 (라) `new`로 만드는 `Coupon` 객체에 `CouponPolicy` 빈 주입

> [!success]- 정답과 해설
> **꼭 필요**: (다) 필드 쓰기 조인 포인트는 위빙만 가능해요(설계를 바꿔 도메인 메서드에서 이벤트를 발행하는 대안은 있어요). **대안 있음**: (가) 스프링 AOP로 충분. (나) 단기엔 ASPECTJ 모드 + 위빙이 빠를 수 있지만 근본 해결은 클래스 분리([[04-06_프록시의_한계와_함정|04-06]] 5.3). (라) `@Configurable`로 되지만 `CouponPolicy`를 팩터리·서비스에서 넘기는 설계가 더 단순해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 스프링 AOP와 AspectJ 위빙의 차이를 설명하고, 언제 AspectJ를 쓰나요?
> 스프링 AOP는 런타임에 빈 앞에 프록시를 세워 메서드 실행만 가로채고, AspectJ는 컴파일 타임·포스트 컴파일·로드 타임에 바이트코드 자체를 수정해 생성자·필드 접근·내부 호출·`new`로 만든 객체까지 적용합니다. 그래서 내부 호출이 구조적으로 많거나, 도메인 객체·필드 변경을 다뤄야 할 때 AspectJ를 고려합니다. 대신 `ajc` 빌드나 `-javaagent` 같은 운영 비용이 따르므로, 스프링 빈의 메서드라면 프록시가 우선입니다.
>
> ↳ **꼬리 질문**: 함께 쓰면요? → 같은 애스펙트가 양쪽에 노출되면 이중 실행될 수 있어 `includePatterns`로 제한하거나 6.1.15+의 `spring.aop.ajc.ignore`를 씁니다.

> [!question]- Q. 로드 타임 위빙은 어떻게 동작하나요?
> `-javaagent`로 지정한 에이전트가 `Instrumentation`을 받아 `ClassFileTransformer`를 등록하고, 클래스가 처음 정의되기 직전 변환기가 `META-INF/aop.xml`의 애스펙트를 엮은 바이트를 돌려줍니다. 스프링 LTW에서는 `@EnableLoadTimeWeaving`이 `LoadTimeWeaver` 빈(서버 로더, `spring-instrument` 에이전트, 리플렉티브 순)을 고르고 `AspectJWeavingEnabler`가 AspectJ 변환기를 등록합니다.
>
> ↳ **꼬리 질문**: 그 방식의 약점은요? → 변환기 등록 전에 이미 로드된 클래스는 엮이지 않습니다. 그래서 확실성이 중요하면 JVM 시작부터 동작하는 AspectJ 에이전트나 컴파일 타임 위빙을 씁니다.

> [!question]- Q. `@Configurable`은 무엇이고 어떻게 동작하나요?
> 스프링 컨테이너가 만들지 않은 객체, 예컨대 `new`나 ORM이 만든 도메인 객체에 의존성을 주입하게 하는 애노테이션입니다. `spring-aspects`의 `AnnotationBeanConfigurerAspect`가 `@Configurable` 클래스의 초기화 조인 포인트에 위빙되어, 객체가 생성될 때 `BeanConfigurerSupport`로 빈 팩터리에서 의존성을 채웁니다. 생성자 조인 포인트라 프록시로는 불가능하고 CTW나 LTW가 필수입니다.

---

## ✅ 셀프 체크

- [ ] CTW·포스트 컴파일·LTW가 바이트코드를 언제, 어떻게 바꾸는지 설명할 수 있다
- [ ] Gradle·Maven `ajc` 플러그인과 `-javaagent`·`@EnableLoadTimeWeaving`·`aop.xml`로 위빙을 설정할 수 있다
- [ ] `set`·`initialization`·`call` 같은 프록시가 못 잡는 조인 포인트를 예로 들 수 있다
- [ ] `@Configurable`과 `@EnableSpringConfigured`로 `new` 객체에 주입하는 원리와 주의점을 말할 수 있다
- [ ] 운영 복잡도를 포함해 프록시 AOP와 위빙 중 하나를 고르고 근거를 댈 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Using AspectJ with Spring Applications](https://docs.spring.io/spring-framework/reference/core/aop/using-aspectj.html) (`@Configurable`, Other Spring aspects, Configuring AspectJ Aspects by Using Spring IoC, Load-time Weaving) — 확인 2026-10-22
- [AspectJ 1.9.25 Release Notes](https://github.com/eclipse-aspectj/aspectj/blob/master/docs/release/README-1.9.25.adoc) — 확인 2026-10-22
- [dev.aspectj — AspectJ Maven Plugin](https://github.com/dev-aspectj/aspectj-maven-plugin), [compile goal 파라미터](https://dev-aspectj.github.io/aspectj-maven-plugin/compile-mojo.html) — 확인 2026-10-22
- [FreeFair Gradle Plugins — AspectJ](https://docs.freefair.io/gradle-plugins/current/reference/) — 확인 2026-10-22
- 소스 대조: `spring-framework` v7.0.9 — `LoadTimeWeavingConfiguration`, `DefaultContextLoadTimeWeaver`, `InstrumentationLoadTimeWeaver`, `ReflectiveLoadTimeWeaver`, `AspectJWeavingEnabler`, `InstrumentationSavingAgent`, `Configurable`, `BeanConfigurerSupport`, `SpringConfiguredConfiguration`, `AnnotationBeanConfigurerAspect.aj`, `AnnotationTransactionAspect.aj`, `TransactionManagementConfigurationSelector`, `AbstractAspectJAdvisorFactory`, `AnnotationAwareAspectJAutoProxyCreator` · `spring-boot` v4.1.1 — `spring-boot-dependencies`(AspectJ 1.9.25.1)
- 실행 확인: 5.1 `CafeWeavingAgent` + `CafeMain` (OpenJDK 21.0.12)

---

⬅️ 이전: [[04-06_프록시의_한계와_함정|04-06 프록시의 한계와 함정]] · 🗺 [[04-00_AOP_개요|파트 지도]] · ➡️ 다음: [[04-08_실무_AOP_패턴|04-08 실무 AOP 패턴 모음]]
