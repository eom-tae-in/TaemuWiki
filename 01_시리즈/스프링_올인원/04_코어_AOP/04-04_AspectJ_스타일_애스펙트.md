---
id: "04-04"
title: "@AspectJ 스타일로 애스펙트 작성하기"
part: "04 AOP — 관점 지향 프로그래밍"
track: "코어"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-10-22
versions: "Spring Framework 7.0 · Spring Boot 4.1 (순수 Java 예제는 Java 21에서 실행 확인)"
tags: [spring, spring/core]
---

# 04-04. @AspectJ 스타일로 애스펙트 작성하기

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 실무에서 애스펙트는 어떻게 작성할까?
>
> 이 장을 마치면,
> - 어드바이스 5종(`@Before`·`@AfterReturning`·`@AfterThrowing`·`@After`·`@Around`) 중 요구에 맞는 **가장 약한 것을 고를 수 있어요**
> - `ProceedingJoinPoint#proceed()`로 실행 여부·인자·반환값·예외를 다루는 `@Around`를 **안전하게 쓸 수 있어요**
> - 한 애스펙트 안, 그리고 애스펙트 사이의 **실행 순서를 예측하고 `@Order`로 고정할 수 있어요**
> - 인자·반환값·예외·애노테이션을 어드바이스 파라미터로 **바인딩할 수 있어요**
> - 커스텀 애노테이션 `@LogExecutionTime`으로 **재사용 가능한 부가 기능을 만들 수 있어요**
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[04-02_AOP_용어|04-02 AOP 용어]], [[04-03_스프링_AOP_구조|04-03 스프링 AOP 구조]] · 📌 기준 Spring Framework 7.0.9 · Boot 4.1.1 (확인 2026-10-22)

> **한 줄 요약**: 애스펙트는 `@Aspect` + `@Component` 클래스에 **"언제(어드바이스 종류) + 어디에(포인트컷)"를** 메서드마다 선언해 만들어요. 필요한 값은 `Object[]`를 뒤지지 말고 **파라미터로 바인딩**하고, 여러 애스펙트의 순서는 **클래스의 `@Order`로** 정해요.

🗺 **지금 어디쯤?** `스프링 코어` › `04 AOP` › **@AspectJ 스타일로 애스펙트 작성하기** — 앞 장에서 `@Aspect`가 어드바이저로 바뀌어 프록시 체인에 들어가는 **엔진**을 열어 봤어요. 이 장은 그 엔진 위에서 애스펙트를 **실무적으로 쓰는 법**이고, 다음 장에서는 "어디에"를 정하는 **포인트컷 표현식**을 파고들어요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **`@Aspect`** | "이 클래스는 애스펙트(규칙집)"라는 표시. AspectJ 라이브러리(`org.aspectj.lang.annotation`)의 애노테이션이에요 |
| **어드바이스 종류** | 부가 기능이 **언제** 실행되는지. 실행 전·정상 반환 후·예외 후·무조건 후·감싸기 다섯 가지 |
| **`JoinPoint`** | 지금 가로챈 메서드 실행의 정보(메서드 이름, 인자, 프록시, 타깃)를 담은 객체 |
| **`ProceedingJoinPoint`** | `JoinPoint` + **`proceed()`**("이제 원래 메서드를 실행해" 버튼). `@Around`만 받아요 |
| **바인딩(binding)** | 메서드 인자·반환값·예외·애노테이션을 어드바이스 메서드의 **파라미터로 받아 오는 것** |
| **우선순위(precedence)** | 같은 메서드에 어드바이스가 여럿일 때 **누가 바깥에서 감쌀지** 정하는 순서 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

[[04-01_AOP가_필요한_이유|04-01]]의 `TxLogAspect`는 `@Around` 하나로 모든 걸 했어요. ☕ **Spring Café** 사장님이 요구를 더 얹었어요. "주문 **전에** 손님 등급을 기록하고, **성공하면** 결제 금액을, **실패하면** 알림을, 그리고 **무조건** 재고 잠금을 풀어 주세요." 개발자는 익숙한 `@Around`에 전부 넣었어요.

```java
@Around("execution(* cafe.order.OrderService.createOrder(..))")
public void everything(ProceedingJoinPoint pjp) throws Throwable {   // ① 반환 타입 void
    Member member = (Member) pjp.getArgs()[0];   // ② 인덱스로 꺼내 캐스팅
    log.info("등급 {}", member.grade());
    try {
        Order order = (Order) pjp.proceed();
        log.info("결제 금액 {}", order.finalPrice());
    } catch (Exception e) {
        alert(e);   // ③ 예외를 삼킴
    } finally {
        unlockStock();
    }
}
```

동작은 하는 것 같지만 세 군데가 망가져 있어요.

1. **결과가 사라진다** — ① `void`라서 호출자는 언제나 `null`을 받아요.
2. **실패가 성공으로 바뀐다** — ③ 예외를 다시 던지지 않아서, 호출자와 바깥의 `@Transactional`은 **성공**으로 알고 커밋해요.
3. **의도가 안 보이고 깨지기 쉽다** — ② 파라미터 순서가 바뀌면 `ClassCastException`이고, 네 요구가 한 메서드에 엉켜 있어요.

게다가 로그 애스펙트와 감사 애스펙트를 따로 만들면 **누가 먼저 실행될지** 정해져 있지 않아요. **해결 아이디어**는 요구마다 **딱 맞는 어드바이스 종류**를 고르고, 값은 **타입 있는 파라미터로 바인딩**하고, 순서는 **선언으로 고정**하는 거예요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면 — 규칙집 안 카드의 다섯 가지 종류
> [[04-02_AOP_용어|04-02]]의 **위생 규칙집(애스펙트)에는** 카드가 다섯 종류 있어요.
> - **업무 전 카드(`@Before`)**: "음료 만들기 **전에** 손 씻기."
> - **성공 후 카드(`@AfterReturning`)**: "음료가 **잘 나가면** 판매 기록." 나간 음료를 바꿔치기할 수는 없어요.
> - **사고 후 카드(`@AfterThrowing`)**: "컵을 **깨뜨리면** 점장에게 보고."
> - **마감 카드(`@After`)**: "성공이든 사고든 **끝나면** 작업대 정리."
> - **동행 카드(`@Around`)**: 처음부터 끝까지 **옆에 붙어서** 업무를 시킬지·몇 번 시킬지·결과를 바꿀지까지 결정해요.
>
> 규칙집이 여러 권이면 표지의 **번호(`@Order`)가** 작은 쪽 담당자가 **바깥쪽**에 서요.
>
> **비유와 실제가 다른 점**: 카드는 시간 순서대로 한 장씩 읽히는 게 아니라, **양파 껍질처럼 겹친 체인**으로 실행돼요(4.3). 그래서 '마감 카드'는 '성공 후 카드'보다 우선순위가 높은데도 **더 늦게** 실행돼요. 번호 없는 규칙집끼리의 순서는 "정해지지 않음"이에요.

---

## 4. 🟢 핵심 개념과 동작 원리

한 애스펙트에 다섯 어드바이스를 모두 걸고 `createOrder()`를 부르면, 체인은 이렇게 실행돼요.

```mermaid
flowchart LR
    C["호출자"] --> AR1["1 Around 진입"]
    AR1 --> BF["2 Before"]
    BF --> T["3 진짜 createOrder"]
    T -->|정상 반환| RT["4a AfterReturning"]
    T -->|예외| TH["4b AfterThrowing"]
    RT --> AF["5 After (finally)"]
    TH --> AF
    AF --> AR2["6 Around 퇴장"]
    AR2 --> C2["호출자에게 결과·예외"]
    classDef ok fill:#EBFBEE,stroke:#2B8A3E,color:#1F2328
    classDef ng fill:#FFF5F5,stroke:#E03131,color:#1F2328
    class RT ok
    class TH ng
```

1. **Around 진입** — 가장 바깥 고리라 `proceed()` 앞의 코드가 먼저 돌아요.
2. **Before** — 진짜 메서드 직전이에요. 여기서 예외를 던지면 메서드는 실행되지 않아요.
3. **진짜 메서드** — 타깃의 `createOrder()`가 실행돼요.
4. **결과에 따라 갈림** — 정상 반환이면 `@AfterReturning`(4a), 예외면 `@AfterThrowing`(4b)만 실행돼요.
5. **After** — `finally`처럼 **어느 쪽이든** 실행돼요.
6. **Around 퇴장** — `proceed()` 뒤의 코드가 돌고, 여기서 돌려준 값(또는 예외)이 호출자에게 가요.

### 4.1 어드바이스 5종 — 할 수 있는 것과 없는 것

| 애노테이션 | 언제 | 할 수 있는 것 | 할 수 없는 것 |
|---|---|---|---|
| `@Before` | 메서드 실행 전 | 인자 읽기, 예외를 던져 **실행 막기** | 인자 교체, 반환값 보기 |
| `@AfterReturning` | 정상 반환 후 | 반환값 **읽기** (`returning`) | 반환값 **교체**, 예외 보기 |
| `@AfterThrowing` | 예외로 끝난 후 | 예외 읽기 (`throwing`), 다른 예외로 바꿔 던지기 | 예외를 **삼키고** 정상 반환으로 바꾸기 |
| `@After` | 끝난 후 무조건 | 자원 정리, 잠금 해제 | 성공/실패 구분, 반환값 보기 |
| `@Around` | 전체를 감쌈 | 위 전부 + 실행 여부 결정, 인자·반환값 교체, 여러 번 실행 | — (그래서 가장 위험해요) |

레퍼런스: "**Always use the least powerful form of advice that meets your requirements.**" 약한 어드바이스는 `proceed()`를 빠뜨리거나 반환값을 잃는 실수를 **구조적으로 할 수 없어요.**

### 4.2 `@Around`와 `ProceedingJoinPoint` — 네 가지 권한

`@Around` 메서드는 반환 타입이 `Object`, 첫 파라미터가 `ProceedingJoinPoint`예요.

- **실행 여부** — `proceed()`를 안 부르면 진짜 메서드가 실행되지 않아요(캐시 히트 시 저장된 값 반환).
- **실행 횟수** — 한 번, 여러 번, 0번 모두 합법이에요. 레퍼런스: "`proceed` may be invoked once, many times, or not at all." 재시도 애스펙트가 이걸 써요([[04-08_실무_AOP_패턴|04-08]]).
- **인자 교체** — `proceed(Object[])`로 바꾼 인자를 넘길 수 있어요. 배열 길이는 원래 인자 개수와 같아야 해요.
- **반환값·예외 교체** — `@Around`가 `return`한 값이 **호출자가 받는 값**이에요. 잡은 예외를 다른 예외로 바꿔 던질 수도 있어요.

### 4.3 실행 순서 — 한 애스펙트 안, 그리고 애스펙트 사이

규칙은 하나예요. **우선순위가 높을수록 바깥 껍질이라 들어갈 땐 먼저, 나올 땐 나중에**([[04-03_스프링_AOP_구조|04-03]] 4.4).

| 범위 | 순서를 정하는 것 | 정하지 않으면 |
|---|---|---|
| **애스펙트 사이** | 애스펙트 **클래스**의 `@Order`(또는 `Ordered` 구현). **값이 작을수록** 우선순위가 높아 바깥 | "undefined" — 정해지지 않아요 |
| **한 애스펙트 안, 종류가 다름** | 종류별 고정 순서: `@Around` > `@Before` > `@After` > `@AfterReturning` > `@AfterThrowing` | — |
| **한 애스펙트 안, 종류가 같음** (예: `@Before` 둘) | 정할 방법이 없어요 | "undefined" — 하나로 합치거나 애스펙트를 나누세요 |

`@After`가 우선순위가 **높은데도** 그림에서 **나중에** 실행된 이유예요. 더 **바깥**에서 `try { proceed() } finally { … }`로 감싸니, 안쪽 `@AfterReturning`이 끝난 뒤에야 `finally`가 돌아요.

### 4.4 바인딩 — 필요한 값을 파라미터로 받기

`pjp.getArgs()[0]`처럼 배열을 뒤지는 대신, **포인트컷 표현식 속 이름과 어드바이스 파라미터 이름을 맞추면** 스프링이 값을 넣어 줘요.

| 받고 싶은 것 | 표현식·속성 | 어드바이스 파라미터 |
|---|---|---|
| 메서드 인자 | `args(member, menu)` 또는 `args(member, ..)` | `Member member, Menu menu` |
| 반환값 | `@AfterReturning(pointcut = "…", returning = "order")` | `Order order` |
| 예외 | `@AfterThrowing(pointcut = "…", throwing = "ex")` | `IllegalStateException ex` |
| 메서드의 애노테이션 | `@annotation(logExecutionTime)` | `LogExecutionTime logExecutionTime` |

바인딩은 **필터 역할도** 해요. `returning` 타입이 `Order`면 `Order`를 반환할 때만, `throwing` 타입이 `IllegalStateException`이면 그 예외일 때만 실행돼요. 이름 매칭에는 클래스 파일에 **파라미터 이름이 남아 있어야** 해요. 부트의 Gradle·Maven 플러그인은 `-parameters` 컴파일 옵션을 자동으로 켜요(🔬 3).

---

## 5. 🟡 코드로 보기

> 5.1은 **순수 Java**(Java 21에서 실행 확인), 5.2~5.4는 Framework 7.0.9 · Boot 4.1.1(`spring-boot-starter-aspectj`) 소스로 API를 대조한 코드예요(출력은 코드 논리로 계산). 도메인은 [[02-02_IoC와_DI|02-02]] 5.1과 같고 `package`·`import`는 생략했어요. `OrderService#createOrder()`는 먼저 `stockService.decrease(menu.name(), 1)`을 부르고, 재고가 없으면 `IllegalStateException("라떼 재고 부족")`이 난다고 가정해요.

### 5.1 다섯 어드바이스의 체인을 손으로 재현 (순수 Java)

스프링이 각 어드바이스를 어떤 모양의 인터셉터로 바꾸는지(🔬 1) 그대로 흉내 냈어요.

```java
import java.util.List;

public class AdviceOrderDemo {
    // ReflectiveMethodInvocation 흉내: 인덱스를 올리며 다음 고리 → 마지막엔 진짜 메서드
    static final class Invocation {
        private final List<Interceptor> chain; private final Target target; private int index = -1;
        Invocation(List<Interceptor> chain, Target target) { this.chain = chain; this.target = target; }
        Object proceed() throws Throwable {
            if (index == chain.size() - 1) return target.run();
            return chain.get(++index).invoke(this);
        }
    }
    interface Interceptor { Object invoke(Invocation inv) throws Throwable; }
    interface Target { Object run() throws Throwable; }

    // 스프링이 정렬하는 순서 그대로: Around, Before, After, AfterReturning, AfterThrowing
    static final List<Interceptor> CHAIN = List.of(
        inv -> {   // ① @Around
            System.out.println("[Around] 진입");
            try {
                Object result = inv.proceed();
                System.out.println("[Around] 정상 퇴장");
                return result;
            } catch (Throwable ex) {
                System.out.println("[Around] 예외 통과");
                throw ex;
            }
        },
        inv -> { System.out.println("[Before] 주문 검증"); return inv.proceed(); },   // ② @Before
        inv -> {   // ③ @After
            try { return inv.proceed(); }
            finally { System.out.println("[After] 정리(성공·실패 무관)"); }
        },
        inv -> {   // ④ @AfterReturning
            Object result = inv.proceed();
            System.out.println("[AfterReturning] 결제 금액 " + result);
            return result;
        },
        inv -> {   // ⑤ @AfterThrowing
            try { return inv.proceed(); }
            catch (IllegalStateException ex) { System.out.println("[AfterThrowing] " + ex.getMessage()); throw ex; }
        });

    public static void main(String[] args) throws Throwable {
        System.out.println("== 성공: 태인(VIP) 아메리카노");
        Object price = new Invocation(CHAIN, () -> {
            System.out.println("    주문 생성: 태인 / 아메리카노");
            return 4_500 - 1_000;
        }).proceed();
        System.out.println("호출자가 받은 값: " + price);

        System.out.println("== 실패: 민지(BASIC) 라떼, 재고 0");
        try {
            new Invocation(CHAIN, () -> { throw new IllegalStateException("라떼 재고 부족"); }).proceed();
        } catch (IllegalStateException ex) {
            System.out.println("호출자가 받은 예외: " + ex.getMessage());
        }
    }
}
// 출력 (java AdviceOrderDemo.java, Java 21):
// == 성공: 태인(VIP) 아메리카노
// [Around] 진입
// [Before] 주문 검증
//     주문 생성: 태인 / 아메리카노
// [AfterReturning] 결제 금액 3500
// [After] 정리(성공·실패 무관)
// [Around] 정상 퇴장
// 호출자가 받은 값: 3500
// == 실패: 민지(BASIC) 라떼, 재고 0
// [Around] 진입
// [Before] 주문 검증
// [AfterThrowing] 라떼 재고 부족
// [After] 정리(성공·실패 무관)
// [Around] 예외 통과
// 호출자가 받은 예외: 라떼 재고 부족
```

① 가장 바깥이고, 예외를 잡아도 **다시 던져요**. ② `before()` 후 바로 `proceed()`예요.
③ `try`-`finally`라 성공·실패 모두 찍히고, `@AfterReturning`보다 바깥이라 **뒤에** 찍혀요.
④ `proceed()`가 **정상으로 돌아와야만** 실행돼요. ⑤ 지정한 예외일 때만 실행하고 **다시 던져요** — 스프링의 `@AfterThrowing`도 예외를 삼키지 못하는 구조예요.

### 5.2 Spring Café — 다섯 어드바이스를 한 애스펙트에

```java
@Aspect
@Component
public class OrderFlowAspect {
    private static final Logger log = LoggerFactory.getLogger(OrderFlowAspect.class);

    @Pointcut("execution(* cafe.order.OrderService.createOrder(..))")   // ① 이름 붙인 포인트컷
    void orderCreation() {}

    @Around("orderCreation()")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {   // ② 반환 타입 Object
        log.info("[Around] 진입 {}", pjp.getSignature().toShortString());
        Object result = pjp.proceed();
        log.info("[Around] 정상 퇴장");
        return result;   // ③ 꼭 돌려준다
    }

    @Before("orderCreation() && args(member, ..)")   // ④ 첫 인자 바인딩
    public void before(Member member) {
        log.info("[Before] 손님 등급 {}", member.grade());
    }

    @AfterReturning(pointcut = "orderCreation()", returning = "order")   // ⑤ 반환값 바인딩
    public void afterReturning(Order order) {
        log.info("[AfterReturning] 결제 금액 {}", order.finalPrice());
    }

    @AfterThrowing(pointcut = "orderCreation()", throwing = "ex")   // ⑥ 예외 바인딩 + 타입 필터
    public void afterThrowing(IllegalStateException ex) {
        log.warn("[AfterThrowing] {}", ex.getMessage());
    }

    @After("orderCreation()")
    public void after() {
        log.info("[After] 재고 잠금 해제");
    }
}
// orderService.createOrder(new Member("태인", Grade.VIP), new Menu("아메리카노", 4_500)) — 정액 할인일 때 로그 메시지:
// [Around] 진입 OrderService.createOrder(..)
// [Before] 손님 등급 VIP
// [AfterReturning] 결제 금액 3500
// [After] 재고 잠금 해제
// [Around] 정상 퇴장
```

① `@Pointcut`으로 표현식에 **이름**을 붙여 공유해요(조합·재사용은 [[04-05_포인트컷_표현식|04-05]]). ② `toShortString()`은 `타입.메서드(..)` 모양이에요. ③ 돌려주지 않으면 호출자가 `null`을 받아요(7장 함정 1).
④ `args(member, ..)`의 `member`가 파라미터 이름과 짝이에요. 첫 인자가 `Member`가 아닌 메서드는 **제외**돼요.
⑤ `returning = "order"`와 파라미터 `order`가 짝이에요(`pointcut`은 `value`와 같은 뜻). ⑥ `IllegalStateException`일 때만 실행돼요. 모든 예외면 `Throwable`로 선언해요.

민지의 라떼처럼 재고 예외가 나면 `[Around] 진입` → `[Before] 손님 등급 BASIC` → `[AfterThrowing] 라떼 재고 부족` → `[After] 재고 잠금 해제`로 끝나요. 인자를 **바꿔** 넘기려면 `@Around`에서 `pjp.proceed(new Object[] {member, new Menu(menu.name().strip(), menu.price())})`처럼 원래 인자 개수와 같은 배열을 넘겨요.

### 5.3 커스텀 애노테이션 `@LogExecutionTime` — 붙인 곳만 측정

패키지 전체 대신 **애노테이션을 붙인 메서드만** 측정해요.

```java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)   // ① 실행 중에 보여야 한다
public @interface LogExecutionTime {
    long warnOverMillis() default 500;   // ② 이보다 느리면 WARN
}

@Aspect
@Component
public class ExecutionTimeAspect {
    private static final Logger log = LoggerFactory.getLogger(ExecutionTimeAspect.class);

    @Around("@annotation(logExecutionTime)")   // ③ 애노테이션 바인딩
    public Object measure(ProceedingJoinPoint pjp, LogExecutionTime logExecutionTime) throws Throwable {
        long start = System.nanoTime();   // ④ 지역 변수에
        try {
            return pjp.proceed();
        } finally {   // ⑤ 실패해도 측정
            long tookMs = (System.nanoTime() - start) / 1_000_000;
            String method = pjp.getSignature().toShortString();
            if (tookMs >= logExecutionTime.warnOverMillis()) log.warn("{} {}ms (기준 초과)", method, tookMs);
            else log.info("{} {}ms", method, tookMs);
        }
    }
}

@Service
public class OrderService {
    @LogExecutionTime(warnOverMillis = 300)   // ⑥ 여기만 측정
    public Order createOrder(Member member, Menu menu) { /* ... */ }
}
// 로그 예: OrderService.createOrder(..) 12ms   /   느릴 때: OrderService.createOrder(..) 412ms (기준 초과)
```

① `RUNTIME`이 아니면 실행 중에 애노테이션이 안 보여요. ② 속성으로 **메서드마다 다른 기준**을 줘요.
③ `@annotation(logExecutionTime)`의 이름이 파라미터와 짝이라 **애노테이션 인스턴스**가 들어와요. 속성이 필요 없으면 `@annotation(cafe.aop.LogExecutionTime)`처럼 타입 이름을 써도 돼요.
④ 애스펙트는 싱글톤이라 시작 시각을 필드에 두면 동시 요청끼리 덮어써요(7장 함정 2).
⑤ 예외로 끝나도 시간이 찍히고, 예외는 그대로 올라가요. ⑥ 측정할 메서드에만 붙여요. 메트릭·관측성과의 관계는 [[04-08_실무_AOP_패턴|04-08]]에서 이어 가요.

### 5.4 애스펙트 사이의 순서 — `@Order`

```java
@Aspect @Component @Order(1)   // ① 값이 작을수록 바깥
public class TimingAspect {
    @Around("execution(* cafe.order.OrderService.createOrder(..))")
    public Object time(ProceedingJoinPoint pjp) throws Throwable {
        System.out.println("[시간] 시작");
        try { return pjp.proceed(); } finally { System.out.println("[시간] 끝"); }
    }
}

@Aspect @Component @Order(2)
public class AuditAspect {
    @Before("execution(* cafe.order.OrderService.createOrder(..))")
    public void record() { System.out.println("[감사] 요청 기록"); }

    @AfterReturning("execution(* cafe.order.OrderService.createOrder(..))")
    public void success() { System.out.println("[감사] 성공 기록"); }
}
// createOrder 호출 시 출력: [시간] 시작 → [감사] 요청 기록 → (주문 생성) → [감사] 성공 기록 → [시간] 끝
```

① `@Order`는 **애스펙트 클래스**에 붙여요. `TimingAspect`(1)가 바깥이라 감사 기록 시간까지 측정에 포함돼요. 둘 다 `@Order`가 없으면 둘 다 `Ordered.LOWEST_PRECEDENCE`라 순서가 **정해지지 않아요.**

> [!example] 🧪 직접 해보기
> 1. 5.1을 `java AdviceOrderDemo.java`로 실행하고, `CHAIN`에서 ③과 ④의 위치를 바꿔 보세요. `[After]`가 `[AfterReturning]`보다 **먼저** 찍혀요 — 순서는 "누가 바깥이냐"로 정해져요.
> 2. ①의 `catch`에서 `throw ex;`를 `return null;`로 바꿔 보세요. 실패 경로의 "호출자가 받은 예외" 줄이 사라져요. `@Around`가 실패를 **성공으로 둔갑**시킨 거예요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`@After`는 메서드가 성공했을 때 실행된다"
> **왜 그렇게 생각하기 쉬울까?** 이름이 '후(after)'라서 "정상 종료 후"로 읽혀요.
> ✅ **사실**: `@After`는 AspectJ의 **after finally** 어드바이스예요. 레퍼런스: "It will be invoked for any outcome, normal return or exception thrown from the join point." 성공일 때만 필요하면 `@AfterReturning`, 실패일 때만이면 `@AfterThrowing`을 써요.

> [!failure] ❌ 오해 2: "`pjp.getArgs()[0] = 새값`으로 인자를 바꿀 수 있다"
> **왜 그렇게 생각하기 쉬울까?** 배열을 돌려주니 그 배열이 원본인 것처럼 보여요.
> ✅ **사실**: 스프링의 `MethodInvocationProceedingJoinPoint#getArgs()`는 인자 배열의 **복사본**(`clone()`)을 돌려줘요. 그 배열을 고쳐도 `proceed()`는 원래 인자로 실행돼요. 인자를 바꾸려면 `proceed(Object[])`를 써야 해요(5.2 끝).

> [!failure] ❌ 오해 3: "어드바이스 메서드에 `@Order`를 붙이면 그 순서로 실행된다"
> **왜 그렇게 생각하기 쉬울까?** `@Order`는 메서드에도 붙일 수 있어요(`@Bean` 메서드처럼).
> ✅ **사실**: 스프링은 애스펙트의 순서를 **애스펙트 빈 클래스**에서만 읽어요(`BeanFactoryAspectInstanceFactory#getOrder()` → `OrderUtils.getOrder(type, …)`). 메서드의 `@Order`는 무시돼요. 같은 종류 둘의 순서가 필요하면 **하나로 합치거나 애스펙트를 나눠요.**

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `@Around`가 결과를 삼킨다 — `void` 반환, `return` 누락
> **증상**: 컨트롤러가 `null`을 응답하거나, `int`를 반환하는 메서드에서 `AopInvocationException: Null return value from advice does not match primitive return type`.
> **원인**: `@Around`가 돌려준 값이 곧 호출자가 받는 값이에요. 레퍼런스: "If you declare the return type of your around advice method as `void`, `null` will always be returned to the caller." 프록시는 `null`을 기본형으로 바꿀 수 없어 예외를 던져요.
> **해결**: 반환 타입은 항상 `Object`, 마지막은 `return pjp.proceed();`(또는 그 결과). 반환값이 필요 없는 요구면 `@Before`·`@After`로 바꿔요.

> [!warning] ⚠️ 함정 2: 애스펙트 필드에 호출별 상태를 저장한다
> **증상**: 실행 시간이 가끔 음수로 찍히거나 다른 요청의 값이 섞여요.
> **원인**: `@Aspect` 빈은 기본이 **싱글톤**이라 `private long start;` 같은 필드는 동시 요청끼리 덮어써요.
> **해결**: 호출별 값은 `@Around`의 **지역 변수**에 둬요(5.3 ④). 레퍼런스도 전후 상태를 스레드 안전하게 공유하려면 `@Around`를 쓰라고 해요.

> [!warning] ⚠️ 함정 3: `@Around`가 예외를 삼켜 트랜잭션이 커밋된다
> **증상**: 재고 차감이 실패했는데 주문 행이 커밋돼 남아 있어요.
> **원인**: 커스텀 애스펙트가 `catch`에서 로그만 남기고 `return null`했어요. `@Order`가 없는 애스펙트와 `@Transactional`(기본 `Ordered.LOWEST_PRECEDENCE`)의 순서는 정해지지 않아서, 이 애스펙트가 트랜잭션 **안쪽**에 놓이면 `TransactionInterceptor`는 정상 반환을 보고 커밋해요.
> **해결**: `catch`했으면 **다시 던지거나** 의도한 예외로 바꿔 던져요. 순서가 중요하면 애스펙트에 `@Order`, 트랜잭션엔 `@EnableTransactionManagement(order = …)`를 명시해요([[04-08_실무_AOP_패턴|04-08]], [[08-08_롤백_규칙과_옵션|08-08]]).

**베스트 프랙티스**

- **가장 약한 어드바이스부터** — 기록은 `@Before`·`@AfterReturning`, 정리는 `@After`, 실행 통제가 필요할 때만 `@Around`.
- **바인딩은 타입으로** — `getArgs()[i]` 캐스팅 대신 `args(…)`·`returning`·`throwing`·`@annotation(…)`. 바인딩이 어긋난 어드바이스는 **조용히 버려지니**(🔬 3) 통합 테스트로 적용 여부를 확인해요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Framework 7.0.9** 소스로 따라가요. 애스펙트가 어드바이저로 바뀌는 큰 흐름은 [[04-03_스프링_AOP_구조|04-03]] 🔬 3에 있어요.

> [!info]- 🔬 소스 코드로 확인 1 — 어드바이스 5종은 이런 인터셉터가 된다 (펼치기)
> `ReflectiveAspectJAdvisorFactory#getAdvice()`의 `switch`가 종류별 어드바이스를 만들고, 체인에서는 모두 `MethodInterceptor` 모양이 돼요. 5.1과 같은 구조예요.
> ```java
> // AspectJAfterAdvice (@After)
> try { return mi.proceed(); }
> finally { invokeAdviceMethod(getJoinPointMatch(), null, null); }
>
> // AspectJAfterThrowingAdvice (@AfterThrowing)
> try { return mi.proceed(); }
> catch (Throwable ex) {
>     if (shouldInvokeOnThrowing(ex)) { invokeAdviceMethod(getJoinPointMatch(), null, ex); }
>     throw ex;   // 항상 다시 던진다
> }
>
> // AfterReturningAdviceInterceptor (AspectJAfterReturningAdvice용 어댑터)
> Object retVal = mi.proceed();
> this.advice.afterReturning(retVal, mi.getMethod(), mi.getArguments(), mi.getThis());
> return retVal;   // 어드바이스 반환값이 아니라 원래 값
> ```
> `@Before`는 `MethodBeforeAdviceInterceptor`가 `advice.before(…)` 뒤 `mi.proceed()`를 불러요. 바인딩 타입 필터는 `shouldInvokeOnThrowing()`(`isAssignableFrom`)과 `shouldInvokeOnReturnValueOf()`(대입 가능 여부, `void`여도 타입이 `Object`면 실행)가 담당해요.
>
> 📁 `spring-aop/.../aop/aspectj/AspectJAfterAdvice.java`, `.../AspectJAfterThrowingAdvice.java`, `.../AspectJAfterReturningAdvice.java`, `.../framework/adapter/AfterReturningAdviceInterceptor.java`, `.../framework/adapter/MethodBeforeAdviceInterceptor.java`

> [!info]- 🔬 소스 코드로 확인 2 — 순서를 정하는 장치 (펼치기)
> 1. **애스펙트 안**: `ReflectiveAspectJAdvisorFactory`의 `adviceMethodComparator`가 `Around, Before, After, AfterReturning, AfterThrowing` → 메서드 이름 순으로 정렬해요. 소스 주석도 `@After`가 늦은 이유를 "invokes proceed() in a `try` block and only invokes the @After advice method in a corresponding `finally` block"이라고 적어요.
> 2. **선언 순서 0**: 5.2.7부터 `getAdvisor(method, …, 0, aspectName)`로 선언 순서를 모두 0으로 고정해요. `getDeclaredMethods()` 순서가 JVM마다 달라 생기던 비결정성을 없앤 거예요.
> 3. **애스펙트 사이**: `InstantiationModelAwarePointcutAdvisorImpl#getOrder()` → `BeanFactoryAspectInstanceFactory#getOrder()`는 빈이 `Ordered`면 그 값, 아니면 `OrderUtils.getOrder(type, Ordered.LOWEST_PRECEDENCE)` — **클래스 레벨**만 봐요.
>
> 최종 정렬은 `AspectJPrecedenceComparator`가 하는데, 같은 애스펙트끼리는 선언 순서(모두 0)를 보므로 1번의 정렬이 유지돼요.
>
> 📁 `.../aspectj/annotation/ReflectiveAspectJAdvisorFactory.java`, `.../annotation/BeanFactoryAspectInstanceFactory.java`, `.../aspectj/autoproxy/AspectJPrecedenceComparator.java`

> [!info]- 🔬 소스 코드로 확인 3 — `ProceedingJoinPoint`의 정체와 바인딩 (펼치기)
> `AspectJAroundAdvice#invoke()`는 체인의 `ProxyMethodInvocation`을 `MethodInvocationProceedingJoinPoint`로 감싸 넘겨요.
> ```java
> public @Nullable Object proceed() throws Throwable {
>     return this.methodInvocation.invocableClone().proceed();   // 현재 위치를 복제 → 여러 번 호출 가능
> }
> public @Nullable Object proceed(Object[] arguments) throws Throwable {
>     if (arguments.length != this.methodInvocation.getArguments().length) { throw new IllegalArgumentException(…); }
>     this.methodInvocation.setArguments(arguments);
>     return this.methodInvocation.invocableClone(arguments).proceed();
> }
> ```
> - `getArgs()`는 `getArguments().clone()`을 돌려줘요(오해 2). `getThis()`는 프록시, `getTarget()`은 타깃이에요([[04-02_AOP_용어|04-02]] 함정 2).
> - `@Before` 등의 `JoinPoint`는 `ExposeInvocationInterceptor.currentInvocation()`에서 꺼내요. `@Aspect` 체인 맨 앞에 이 인터셉터가 붙는 이유예요.
> - **바인딩**: `calculateArgumentBindings()`가 기동 때 한 번 계산해요. 첫 파라미터가 `JoinPoint`·`ProceedingJoinPoint`·`JoinPoint.StaticPart`면 자동으로 채우고, 나머지는 **이름**으로 매칭해요. 이름은 `argNames` 속성(`AspectJAnnotationParameterNameDiscoverer`) → `DefaultParameterNameDiscoverer`(`-parameters`) → `AspectJAdviceParameterNameDiscoverer`(표현식에서 추론) 순으로 찾아요. 끝내 못 찾으면 `IllegalStateException`("…requires N arguments to be bound by name, but the argument names were not specified and could not be discovered.")이 나지만, 7.0.9의 `ReflectiveAspectJAdvisorFactory#getAdvisor()`가 이를 잡아 DEBUG 로그("Ignoring incompatible advice method")만 남기고 **그 어드바이스를 버려요.** 기동은 성공하고 어드바이스만 빠지는 거예요(`returning`·`throwing` 이름 불일치도 같아요).
>
> 📁 `.../aspectj/AspectJAroundAdvice.java`, `.../aspectj/MethodInvocationProceedingJoinPoint.java`, `.../aspectj/AbstractAspectJAdvice.java`, `.../interceptor/ExposeInvocationInterceptor.java`

> [!info]- 🔬 설계 의도 — 왜 '약한 어드바이스'와 '타입 있는 바인딩'일까 (펼치기)
> `@AfterThrowing`이 항상 다시 던지고 `@AfterReturning`이 원래 값을 돌려주는 건 **구조적 안전장치**예요 — 할 수 있는 일이 적을수록 실수할 일도 적어요. 바인딩은 기동 때 이름을 대조하니, 잘못된 바인딩이 런타임에 엉뚱한 값을 넣는 일은 없어요(대신 그 어드바이스가 빠져요). 의미론을 AspectJ에서 그대로 가져와 같은 애스펙트를 `ajc`로 위빙해도([[04-07_AspectJ_위빙|04-07]]) 대부분 그대로 동작해요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Spring 2.0 | `@AspectJ` 애노테이션 스타일 (`ReflectiveAspectJAdvisorFactory` `@since 2.0`) | XML 없이 클래스 하나로 애스펙트 작성 |
> | Spring 3.1 | `@EnableAspectJAutoProxy` | 자바 설정으로 `@AspectJ` 켜기 |
> | Spring 5.2.7 | 애스펙트 안 선언 순서 0 고정, 종류 → 이름 순 정렬 | 실행마다 순서가 달라지던 문제 해소 |
> | Spring 6.1 | `LocalVariableTableParameterNameDiscoverer` 제거 | 이름 바인딩에 **`-parameters`** 또는 `argNames` 필요 (부트 플러그인은 자동) |
> | Boot 4.0 | `spring-boot-starter-aop` → `spring-boot-starter-aspectj` | 스타터 이름을 실제 역할에 맞춤 |
> | Spring 7.0 | `@Retryable`·`@ConcurrencyLimit` | 기존 프록시 체인 **맨 앞**에 끼어듦(`setBeforeExistingAdvisors(true)`) → 커스텀 애스펙트는 재시도마다 실행 ([[03-10_회복탄력성_Retryable\|03-10]]) |
>
> 5종과 우선순위 규칙은 AspectJ에서 가져와 그대로이고, 바뀐 건 **결정성**(5.2.7)과 **이름 정보**(6.1)예요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 5종: `@Before`(전) · `@AfterReturning`(성공 후) · `@AfterThrowing`(실패 후) · `@After`(finally) · `@Around`(전부). **가장 약한 것**을 고르세요.
> - `@Around`는 `Object` 반환 + 첫 파라미터 `ProceedingJoinPoint`. `proceed()`는 0~N번, 인자 교체는 `proceed(Object[])`, 결과는 반드시 `return`.
> - 우선순위가 높을수록 **들어갈 땐 먼저, 나올 땐 나중**. 애스펙트 사이는 **클래스의 `@Order`**, 한 애스펙트 안은 Around > Before > After > AfterReturning > AfterThrowing.
> - 값은 **이름으로 바인딩**(`args`·`returning`·`throwing`·`@annotation`)하고, 바인딩은 필터도 겸해요.
> - 🔑 **한 문장 암기**: "**약한 어드바이스로, 타입으로 받고, 순서는 클래스에 적는다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[04-02_AOP_용어|04-02 AOP 용어]], [[04-03_스프링_AOP_구조|04-03 체인과 어드바이저]], [[01-03_애노테이션과_리플렉션|01-03 애노테이션]]
- 이 장을 기반으로 하는 개념: [[04-05_포인트컷_표현식|04-05 포인트컷 표현식]] → [[04-06_프록시의_한계와_함정|04-06 프록시의 한계]] → [[04-08_실무_AOP_패턴|04-08 실무 AOP 패턴]], [[08-06_Transactional_동작_원리|08-06 @Transactional]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.4에서 `TimingAspect`를 `@Order(2)`, `AuditAspect`를 `@Order(1)`로 바꿨어요. 출력 순서는?

> [!success]- 정답과 해설
> `[감사] 요청 기록` → `[시간] 시작` → (주문 생성) → `[시간] 끝` → `[감사] 성공 기록`. 이제 `AuditAspect`가 바깥이라 그 `@Before`가 가장 먼저, `@AfterReturning`이 가장 나중이에요. 측정 시간에서 감사 기록 시간이 빠지는 차이도 생겨요.

**문제 2. (버그 찾기)** 아래 애스펙트를 넣은 뒤 `StockService#remain(String)`(반환 타입 `int`)을 부르면 예외가 나요. 무슨 예외이고, 어떻게 고칠까요?

```java
@Around("execution(* cafe.stock.StockService.*(..))")
public void logStock(ProceedingJoinPoint pjp) throws Throwable {
    log.info("재고 조회 {}", pjp.getArgs()[0]);
    pjp.proceed();
}
```

> [!success]- 정답과 해설
> `void`라 프록시가 받는 값이 `null`이고 `int`로 바꿀 수 없어 `AopInvocationException: Null return value from advice does not match primitive return type for: public int cafe.stock.StockService.remain(java.lang.String)`이 나요. `Object` 반환 + `return pjp.proceed();`로 고칠 수 있지만, 더 나은 답은 **`@Before`로 바꾸는 것**이에요 — 기록만 하니까요. 인자 없는 메서드에선 `getArgs()[0]`도 터지니 `args(menuName, ..)` 바인딩이 안전해요.

**문제 3. (설계 선택)** 가장 알맞은 어드바이스는?
(가) 쿠폰 발급 전에 요청 회원 이름을 감사 로그에 (나) 결제 호출이 `PaymentTimeoutException`이면 메트릭 카운터 증가 (다) 메뉴 가격이 캐시에 있으면 메서드를 실행하지 않고 반환 (라) 분산 락을 잡은 메서드가 끝나면 무조건 락 해제

> [!success]- 정답과 해설
> (가) `@Before` + `args(member, ..)`. (나) `@AfterThrowing(throwing = "ex")`, 파라미터 타입 `PaymentTimeoutException` — 타입이 곧 필터예요. (다) `@Around` — 실행 여부와 반환값을 정하는 건 `@Around`뿐이에요. (라) 해제만 보면 `@After`지만 **획득과 해제가 짝**이라 `@Around` 하나의 `try`-`finally`로 써요. 획득한 락을 지역 변수로 들고 있어야 하니까요([[04-08_실무_AOP_패턴|04-08]]).

---

## 12. 🎤 면접 질문

> [!question]- Q. 스프링 AOP의 어드바이스 종류와 각각의 쓰임을 설명해 주세요.
> `@Before`는 실행 전, `@AfterReturning`은 정상 반환 후(반환값 읽기), `@AfterThrowing`은 예외 후(예외 읽기), `@After`는 결과와 무관한 finally, `@Around`는 전후를 감싸 실행 여부·인자·반환값·예외까지 통제합니다. 레퍼런스는 요구를 만족하는 가장 약한 어드바이스를 권합니다. 예를 들어 감사 로그는 `@Before`, 실행 시간 측정은 시작 시각을 지역 변수로 들고 있어야 하므로 `@Around`입니다.
>
> ↳ **꼬리 질문**: `@After`와 `@AfterReturning`의 차이는요? → `@After`는 예외가 나도 실행되는 finally, `@AfterReturning`은 정상 반환일 때만 실행되고 반환값을 바인딩할 수 있습니다.

> [!question]- Q. 여러 어드바이스가 같은 메서드에 걸리면 실행 순서는?
> 우선순위가 높은 어드바이스가 들어갈 때 먼저, 나올 때 나중에 실행됩니다. 애스펙트 사이는 애스펙트 클래스의 `@Order`(또는 `Ordered`) 값이 작을수록 우선이고, 지정하지 않으면 정해지지 않습니다. 같은 애스펙트 안에서는 `@Around`, `@Before`, `@After`, `@AfterReturning`, `@AfterThrowing` 순입니다.
>
> ↳ **꼬리 질문**: 왜 `@After`가 `@AfterReturning`보다 늦게 실행되나요? → 더 바깥에서 `try { proceed } finally { advice }`로 감싸서, 안쪽 `@AfterReturning`이 끝난 뒤 `finally`가 돌기 때문입니다.

> [!question]- Q. `proceed()`를 쓸 때 주의할 점은?
> `@Around`는 반환 타입을 `Object`로 두고 `proceed()` 결과를 반드시 돌려줘야 합니다. `void`면 호출자는 항상 `null`을 받고, 기본형 반환 메서드에선 `AopInvocationException`이 납니다. 예외를 잡았다면 다시 던져야 바깥 트랜잭션이 실패를 압니다. 인자를 바꾸려면 `getArgs()` 배열이 아니라 `proceed(Object[])`를 씁니다.
>
> ↳ **꼬리 질문**: `proceed()`를 두 번 부르면요? → 합법입니다. `invocableClone()`으로 체인의 현재 위치를 복제해 진행하므로 매번 다음 고리부터 다시 실행됩니다. 재시도 애스펙트가 이 성질을 씁니다.

---

## ✅ 셀프 체크

- [ ] 요구를 보고 어드바이스 5종 중 가장 약한 것을 고를 수 있다
- [ ] `@Around`에서 `Object` 반환, `proceed()` 결과 반환, 예외 재던지기, `proceed(Object[])`를 올바르게 쓸 수 있다
- [ ] 한 애스펙트 안의 종류별 순서와 애스펙트 사이의 `@Order` 규칙으로 출력 순서를 예측할 수 있다
- [ ] `args`·`returning`·`throwing`·`@annotation` 바인딩을 쓰고, 바인딩이 필터 역할도 한다는 걸 설명할 수 있다
- [ ] `@LogExecutionTime` 같은 커스텀 애노테이션 기반 애스펙트를 작성할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Declaring Advice](https://docs.spring.io/spring-framework/reference/core/aop/ataspectj/advice.html) (Advice Ordering, Advice Parameters) — 확인 2026-10-22
- [Spring Framework Reference — Declaring a Pointcut](https://docs.spring.io/spring-framework/reference/core/aop/ataspectj/pointcuts.html) — 확인 2026-10-22
- [Spring Framework 6.1 Release Notes](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-6.1-Release-Notes) (`-parameters`) — 확인 2026-10-22
- 소스 대조: `spring-framework` v7.0.9 — `ReflectiveAspectJAdvisorFactory`, `AspectJAroundAdvice`, `AspectJAfterAdvice`, `AspectJAfterReturningAdvice`, `AspectJAfterThrowingAdvice`, `AfterReturningAdviceInterceptor`, `MethodBeforeAdviceInterceptor`, `MethodInvocationProceedingJoinPoint`, `AbstractAspectJAdvice`, `BeanFactoryAspectInstanceFactory`, `AspectJPrecedenceComparator`, `CglibAopProxy`, `RetryAnnotationBeanPostProcessor` · `spring-boot` v4.1.1 — `AopAutoConfiguration`, `JavaPluginAction`
- 실행 확인: 5.1 `AdviceOrderDemo.java` (OpenJDK 21.0.12)

---

⬅️ 이전: [[04-03_스프링_AOP_구조|04-03 스프링 AOP 구조]] · 🗺 [[04-00_AOP_개요|파트 지도]] · ➡️ 다음: [[04-05_포인트컷_표현식|04-05 포인트컷 표현식 완전 정복]]
