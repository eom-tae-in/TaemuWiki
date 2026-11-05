---
id: "08-06"
title: "@Transactional 동작 원리"
part: "08 JDBC와 트랜잭션"
track: "데이터"
type: chapter
level: 실무
status: 완료
animation: 계획
star: true
verified: 2026-11-05
versions: "Spring Framework 7.0 · Spring Boot 4.1 (예제는 Boot 4.1.1 · H2 2.4 · JDK 21에서 실행 확인)"
tags: [spring, spring/data]
---

# 08-06. @Transactional 동작 원리

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 애노테이션 하나로 begin·commit·rollback이 어떻게 자동으로 될까?
>
> 이 장을 마치면,
> - `@Transactional` 메서드 호출이 **프록시 → `TransactionInterceptor` → 트랜잭션 매니저 → 커넥션**으로 흐르는 과정을 **설명할 수 있어요**
> - 트랜잭션 AOP의 세 부품(어드바이저 · 속성 소스 · 인터셉터)이 어떻게 등록되는지 **설명할 수 있어요**
> - 속성 조회 우선순위(메서드 > 클래스 > 인터페이스)로 실제 적용될 설정을 **예측할 수 있어요**
> - `@Transactional`을 클래스·메서드·인터페이스 중 어디에 붙일지 **근거를 들어 고를 수 있어요**
> - DEBUG·TRACE 로그로 트랜잭션의 시작·참여·커밋·롤백을 **확인할 수 있어요**
>
> ⏱ 40분 · 난이도 🟡 실무 · ⭐ 핵심 · 선수 지식: [[08-05_스프링_트랜잭션_추상화|08-05 트랜잭션 추상화]], [[04-03_스프링_AOP_구조|04-03 스프링 AOP 구조]], [[04-06_프록시의_한계와_함정|04-06 프록시의 한계]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: `@Transactional`은 스스로 아무것도 하지 않는 **메모**예요. 스프링이 그 메모가 붙은 빈을 **프록시**로 감싸고, 프록시 안의 `TransactionInterceptor`가 메서드 앞뒤에서 08-05의 `getTransaction` → `commit`/`rollback`을 **대신 불러요**.

🗺 **지금 어디쯤?** `데이터` › `08 JDBC와 트랜잭션` › **@Transactional 동작 원리** — 앞 장에서 트랜잭션 매니저와 ThreadLocal 보관함을 봤어요. 이 장에서는 그 매니저를 **애노테이션 한 줄로** 부르게 해 주는 AOP 장치를 해부하고, 다음 장에서는 트랜잭션 메서드가 또 트랜잭션 메서드를 부를 때의 규칙인 **전파**를 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **선언적 트랜잭션(declarative)** | 코드로 begin/commit을 쓰지 않고 **"여기는 트랜잭션"이라고 선언만** 하는 방식 |
| **프록시(proxy)** | 진짜 객체 앞에서 호출을 먼저 받는 대리 객체. 스프링 부트는 기본으로 **CGLIB**(상속) 프록시를 만들어요 |
| **어드바이저(advisor)** | "어디에(포인트컷) + 무엇을(어드바이스)"을 묶은 AOP 부품 |
| **트랜잭션 속성(transaction attribute)** | 전파 · 격리 · 타임아웃 · readOnly · 롤백 규칙 · 트랜잭션 매니저 이름 묶음 |
| **`TransactionAttributeSource`** | 메서드를 주면 그 메서드의 **트랜잭션 속성을 찾아 주는** 부품. 애노테이션용은 `AnnotationTransactionAttributeSource` |
| **`TransactionInterceptor`** | 메서드 앞뒤에서 트랜잭션을 시작·종료하는 **어드바이스** |
| **조인포인트 식별자** | 로그에 찍히는 `클래스.메서드` 이름. 트랜잭션 이름으로도 쓰여요 |
| **`@EnableTransactionManagement`** | 위 부품들을 등록하는 스위치. Boot는 자동으로 켜요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**의 서비스가 08-05의 트랜잭션 매니저를 직접 쓰면 이래요.

```java
@Service
public class OrderService {
    private final PlatformTransactionManager tm;
    // 생성자 생략: StockRepository stockRepository, OrderRepository orderRepository

    public long order(long memberId, String menu) {
        TransactionStatus status = tm.getTransaction(TransactionDefinition.withDefaults());   // ①
        try {
            stockRepository.decrease(menu);                       // ② 진짜 일
            long id = orderRepository.save(memberId, menu);
            tm.commit(status);                                    // ③
            return id;
        } catch (RuntimeException | Error e) {
            tm.rollback(status);                                  // ④
            throw e;
        }
    }

    public void cancel(long orderId) {
        TransactionStatus status = tm.getTransaction(TransactionDefinition.withDefaults());   // ① 또
        try { ...; tm.commit(status); }
        catch (RuntimeException | Error e) { tm.rollback(status); throw e; }              // ③④ 또
    }
}
```

기술 독립은 얻었지만(08-05), 새 고통이 생겼어요.

1. **같은 틀의 반복** — ①③④가 트랜잭션 메서드마다 복사돼요. 메서드가 30개면 30번이에요.
2. **실수하기 쉽다** — `catch`에서 체크 예외를 빼먹거나, `commit` 전에 `return`하면 트랜잭션이 끝나지 않아요.
3. **진짜 일이 묻힌다** — ② 두 줄을 찾으려면 틀을 걷어 내고 읽어야 해요.
4. **정책이 흩어진다** — "읽기 전용", "5초 타임아웃", "이 예외는 커밋" 같은 정책이 메서드마다 코드로 박혀요.

**해결 아이디어**: 이 틀은 [[04-01_AOP가_필요한_이유|횡단 관심사]] 그 자체예요. 비즈니스 메서드에는 **"트랜잭션 필요, 정책은 이것"이라는 선언**만 두고, 틀은 AOP 프록시가 메서드 앞뒤에 끼워 넣게 하자. 이게 `@Transactional`이에요. 정책은 애노테이션 속성으로 **한눈에** 보여요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 바리스타(서비스 빈) 앞에는 **매장 규칙 담당자**(프록시)가 서 있어요. 주문서(메서드 호출)가 오면 담당자가 먼저 받아서 바리스타의 **업무 메모**(`@Transactional`)를 확인해요. "영수증 필요"라고 적혀 있으면 **영수증 담당자**(트랜잭션 매니저)에게 영수증을 열게 하고, 바리스타에게 주문을 넘겨요. 바리스타가 무사히 음료를 내면 영수증에 도장(커밋), 도중에 컵을 깨면(예외) 영수증을 찢어요(롤백).
>
> 메모는 여러 곳에 붙을 수 있어요. **바리스타 개인 메모**(메서드)가 **매장 공통 메모**(클래스)보다 우선이고, 둘 다 없으면 **본사 직무 기술서**(인터페이스)를 봐요.
>
> **비유와 실제가 다른 점**: 규칙 담당자는 **바깥에서 온 주문만** 받아요. 바리스타가 자기 일 도중에 스스로 다른 일을 하면(`this.method()`, 내부 호출) 담당자를 거치지 않아서 메모가 무시돼요([[04-06_프록시의_한계와_함정|04-06]]). 그리고 메모는 **매니저가 고용한 직원**(스프링 빈)에게만 의미가 있어요. `new`로 만든 객체에는 담당자가 없어요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 호출 한 번의 여정

> [!todo] 🎬 애니메이션 예정 — `08-06-transactional-proxy.svg`
> 호출이 트랜잭션 프록시로 들어가 begin → 실제 메서드 → commit(또는 예외 시 rollback)으로 빠져나오는 장면. 아래 단계 설명이 같은 내용을 글로 담고 있어요.

1. **프록시가 받기** — 컨트롤러가 주입받은 `OrderService`는 사실 `OrderService$$SpringCGLIB$$0`(프록시)예요. `order()` 호출이 프록시로 들어와요.
2. **속성 찾기** — 프록시의 `TransactionInterceptor`가 `AnnotationTransactionAttributeSource`에게 "이 메서드의 트랜잭션 속성은?"을 물어요. `@Transactional`을 찾아 `PROPAGATION_REQUIRED, ISOLATION_DEFAULT` 같은 속성을 돌려받아요(캐시돼요).
3. **트랜잭션 시작** — 속성에 맞는 트랜잭션 매니저를 골라 `getTransaction(속성)`을 불러요. 08-05대로 커넥션이 보관함에 묶여요.
4. **진짜 메서드 실행** — `invocation.proceed()`로 원본 객체의 `order()`를 실행해요. 안의 리포지토리는 보관함의 커넥션을 써요.
5. **정상 종료 → 커밋** — 예외 없이 돌아오면 `commit(status)`. (rollback-only 표시가 있으면 커밋 대신 롤백.)
6. **예외 → 롤백 판단** — 예외가 나면 롤백 규칙을 봐요. 기본은 **`RuntimeException`·`Error`면 롤백, 체크 예외면 커밋**이에요([[08-08_롤백_규칙과_옵션|08-08]]). 그리고 예외를 **그대로 다시 던져요**.

```mermaid
sequenceDiagram
    participant C as OrderController
    participant P as OrderService 프록시<br>(CGLIB)
    participant TI as TransactionInterceptor
    participant TAS as AnnotationTransactionAttributeSource
    participant TM as 트랜잭션 매니저
    participant T as OrderService 원본
    C->>P: order(…)
    P->>TI: invoke(MethodInvocation)
    TI->>TAS: getTransactionAttribute(method, targetClass)
    TAS-->>TI: PROPAGATION_REQUIRED, ISOLATION_DEFAULT
    TI->>TM: getTransaction(attr)  ← begin
    TI->>T: invocation.proceed()
    alt 정상 반환
        T-->>TI: 결과
        TI->>TM: commit(status)
    else RuntimeException / Error
        T-->>TI: 예외
        TI->>TM: rollback(status)
        TI-->>P: 예외 다시 던짐
    end
    TI-->>C: 결과
```

### 4.2 세 개의 부품 — 누가 등록할까

`@EnableTransactionManagement`(Boot는 `TransactionAutoConfiguration`이 대신 붙여요)는 기본 **PROXY 모드**에서 두 가지를 가져와요.

| 부품 | 역할 | AOP 용어 |
|---|---|---|
| `AutoProxyRegistrar` | 공용 **자동 프록시 생성기**를 등록 — 빈이 만들어질 때 어드바이저가 맞으면 프록시로 감싸요 | 빈 후처리기([[04-03_스프링_AOP_구조\|04-03]]) |
| `BeanFactoryTransactionAttributeSourceAdvisor` | "트랜잭션 속성이 있는 메서드"를 고르는 포인트컷 + 아래 인터셉터 | 어드바이저 |
| `AnnotationTransactionAttributeSource` | `@Transactional`(과 JTA `jakarta.transaction.Transactional`, EJB `@TransactionAttribute`)을 읽어 속성으로 변환 | 포인트컷의 판단 근거 |
| `TransactionInterceptor` | 메서드 앞뒤에서 시작·커밋·롤백 | 어라운드 어드바이스 |

포인트컷이 "트랜잭션 속성이 있는가?"이기 때문에, **속성 소스가 `null`을 돌려주는 메서드는 프록시가 있어도 그냥 통과**해요. `@Transactional`이 없는 메서드, `private` 메서드가 그래요.

### 4.3 속성 조회 우선순위 — 메서드 > 클래스 > 인터페이스

같은 메서드에 대해 여러 곳에 `@Transactional`이 있으면, 스프링은 아래 순서로 찾다가 **처음 찾은 것**을 써요.

1. **구현 클래스의 그 메서드**
2. **구현 클래스** (클래스 레벨 애노테이션)
3. **인터페이스의 그 메서드**
4. **인터페이스** (인터페이스 레벨 애노테이션)

```java
@Service
@Transactional(readOnly = true)          // ② 클래스 기본값: 읽기 전용
public class MenuService {
    public List<Menu> menus() { ... }    //   → readOnly=true  (클래스 값)

    @Transactional                       // ① 메서드가 우선
    public void changePrice(...) { ... } //   → readOnly=false (메서드 값, 기본 속성으로 '덮어써요')
}
```

> [!info]- 💡 잠깐, 속성은 '합쳐지지' 않아요
> 메서드에 `@Transactional(timeout = 5)`만 쓰고 클래스에 `@Transactional(readOnly = true)`가 있으면, 결과는 "readOnly + timeout 5"가 **아니에요**. 메서드의 애노테이션이 **통째로** 이겨서 `readOnly=false, timeout=5`예요. 클래스 값을 유지하려면 메서드에도 `readOnly = true`를 다시 써야 해요. 이 규칙은 [[04-05_포인트컷_표현식|AOP 애노테이션 매칭]]과 같은 "가장 구체적인 하나" 원칙이에요.

그리고 클래스 레벨 애노테이션은 **그 클래스와 하위 클래스가 선언한 메서드**에 적용돼요. 상위 클래스에서 **상속받은** 메서드에는 적용되지 않아요(자바독: "it does not apply to ancestor classes up the class hierarchy").

### 4.4 어디에 붙일까 — 클래스 · 메서드 · 인터페이스

| 위치 | 장점 | 주의 | 추천 |
|---|---|---|---|
| **메서드** | 정책이 메서드 옆에 보여요 | 빠뜨리기 쉬워요 | 쓰기 메서드, 특별한 정책이 있는 메서드 |
| **클래스** | 모든 public(·protected·package) 메서드의 기본값 | 트랜잭션이 필요 없는 메서드까지 커넥션을 잡아요 | `@Transactional(readOnly = true)`를 클래스에 두고, 쓰기 메서드에만 `@Transactional`을 덮어쓰는 패턴이 흔해요 |
| **인터페이스** | 계약에 트랜잭션 정책이 드러나요 | AspectJ 위빙 모드에서는 무시돼요. 구현이 여러 개면 정책이 구현과 떨어져요 | 레퍼런스는 **구체 클래스(의 메서드)**에 붙이기를 권해요 |

**가시성 규칙** — 프록시 모드에서 트랜잭션이 걸리는 메서드는 이래요.

| 가시성 | CGLIB 프록시 (Boot 기본) | JDK 인터페이스 프록시 |
|---|---|---|
| `public` | ✅ | ✅ (인터페이스 메서드만) |
| `protected` · package-private | ✅ **6.0부터** (실행 확인) | — (인터페이스에 없음) |
| `private` | ❌ 오버라이드 불가 | ❌ |
| `final` | ❌ 오버라이드 불가 | 인터페이스 메서드라면 원본 위임이라 상관없음 |

`private`·`final` 메서드에 붙인 `@Transactional`은 **경고 없이** 무시돼요. 그 이유는 [[04-06_프록시의_한계와_함정|04-06]]에서 자세히 봤어요.

---

## 5. 🟡 코드로 보기

### 5.1 최소 예제 — 애노테이션 한 줄

```java
@Service
public class OrderService {
    private final JdbcClient jdbc;
    public OrderService(JdbcClient jdbc) { this.jdbc = jdbc; }

    @Transactional                                                         // ① 이것만
    public long order(long memberId, String menu, int price) {
        int changed = jdbc.sql("update stock set qty = qty - 1 where menu = :menu and qty > 0")
                .param("menu", menu).update();
        if (changed == 0) throw new SoldOutException(menu);                // ② RuntimeException → 롤백
        var key = new GeneratedKeyHolder();
        jdbc.sql("insert into orders(member_id, menu, price) values (:m, :menu, :p)")
                .param("m", memberId).param("menu", menu).param("p", price)
                .update(key, "id");
        return key.getKeyAs(Long.class);                                   // ③ 정상 반환 → 커밋
    }
}
```

① 2장의 ①③④가 모두 사라졌어요. 트랜잭션 매니저 주입도 필요 없어요.
② `SoldOutException extends RuntimeException`이면 롤백, 예외는 컨트롤러까지 그대로 올라가요.
③ 반환하면 커밋. 커밋이 실패하면(예: 지연된 제약 조건 위반) 그 예외가 호출자에게 가요.

### 5.2 프록시와 로그로 확인하기

> 이하 5.2~5.4는 하나의 Boot 앱(`spring-boot-starter-jdbc` + H2)에서 실행한 결과예요. 로그 설정은 아래와 같아요.

```properties
logging.level.org.springframework.transaction.interceptor=TRACE
logging.level.org.springframework.jdbc.support.JdbcTransactionManager=DEBUG
# JPA라면: logging.level.org.springframework.orm.jpa.JpaTransactionManager=DEBUG
```

```java
MenuService menu = ctx.getBean(MenuService.class);
System.out.println("주입된 객체: " + menu.getClass().getSimpleName() + ", 프록시? " + AopUtils.isAopProxy(menu));
menu.order();
// 출력 (Boot 4.1.1, 커넥션 문자열 일부 생략):
// 주입된 객체: TxProxyApp$MenuService$$SpringCGLIB$$0, 프록시? true
// DEBUG JdbcTransactionManager - Creating new transaction with name [cafe.TxProxyApp$MenuService.order]: PROPAGATION_REQUIRED,ISOLATION_DEFAULT
// DEBUG JdbcTransactionManager - Acquired Connection [HikariProxyConnection@935552520 wrapping conn0: ...] for JDBC transaction
// DEBUG JdbcTransactionManager - Switching JDBC Connection [HikariProxyConnection@...] to manual commit
// TRACE TransactionInterceptor - Getting transaction for [cafe.TxProxyApp$MenuService.order]
// TRACE TransactionInterceptor - Completing transaction for [cafe.TxProxyApp$MenuService.order]
// DEBUG JdbcTransactionManager - Initiating transaction commit
// DEBUG JdbcTransactionManager - Committing JDBC transaction on Connection [HikariProxyConnection@...]
// DEBUG JdbcTransactionManager - Releasing JDBC Connection [HikariProxyConnection@...] after transaction
```

로그를 한 줄씩 읽으면 4.1의 여정이 그대로 보여요.

| 로그 | 뜻 | 4.1 단계 |
|---|---|---|
| `Creating new transaction with name [...]: PROPAGATION_REQUIRED,...` | 새 트랜잭션 시작, 이름과 속성 | ③ |
| `Acquired Connection ... for JDBC transaction` | 풀에서 커넥션 획득 | ③ |
| `Switching JDBC Connection ... to manual commit` | `setAutoCommit(false)` | ③ |
| `Getting transaction for [...]` | 인터셉터가 트랜잭션 정보를 준비 완료 | ③→④ |
| `Completing transaction for [...]` | 메서드가 끝나 마무리 시작 (예외면 `... after exception: ...`) | ⑤/⑥ |
| `Initiating transaction commit` / `rollback` | 커밋 또는 롤백 결정 | ⑤/⑥ |
| `Releasing JDBC Connection ... after transaction` | 보관함에서 빼고 풀에 반납 | 끝 |

같은 트랜잭션 안에서 다른 `@Transactional` 메서드를 부르면 `Participating in existing transaction`이 찍혀요. 이건 다음 장의 주제예요.

### 5.3 우선순위와 인터페이스 — 실제로 적용된 값 보기

```java
static String tx() {
    return TransactionSynchronizationManager.isActualTransactionActive()
            ? "트랜잭션 O(" + TransactionSynchronizationManager.getCurrentTransactionName() + ", readOnly="
              + TransactionSynchronizationManager.isCurrentTransactionReadOnly() + ")"
            : "트랜잭션 X";
}

@Service
@Transactional(readOnly = true)                        // 클래스 기본값
public static class MenuService {
    public void read() { System.out.println("read(): " + tx()); }
    @Transactional                                     // 메서드가 우선
    public void change() { System.out.println("change(): " + tx()); }
}

public interface PriceService {
    @Transactional                                     // 인터페이스에만
    String discount();
}
@Service
public static class DefaultPriceService implements PriceService {
    public String discount() { return tx(); }
}
// 출력:
// read(): 트랜잭션 O(cafe.TxProxyApp$MenuService.read, readOnly=true)
// change(): 트랜잭션 O(cafe.TxProxyApp$MenuService.change, readOnly=false)
// 인터페이스에만 @Transactional → 트랜잭션 O(cafe.TxProxyApp$DefaultPriceService.discount, readOnly=false)
```

- `read()`는 클래스의 `readOnly = true`를, `change()`는 메서드의 기본값(`readOnly = false`)을 받았어요. **합쳐지지 않고 덮어써요.**
- 인터페이스에만 붙인 애노테이션도 CGLIB 프록시에서 동작했어요(4.3의 ③). 트랜잭션 이름은 **구현 클래스** 기준이에요.

### 5.4 protected · package-private — 6.0부터 된다

```java
@Service
public static class Helper {
    @Transactional
    protected void protectedWork() { System.out.println("protected 메서드: " + tx()); }
    @Transactional
    void packagePrivateWork() { System.out.println("package-private 메서드: " + tx()); }
}

@Service
public static class Caller {                            // 같은 패키지의 다른 빈에서 호출
    private final Helper helper;
    Caller(Helper helper) { this.helper = helper; }
    public void call() { helper.protectedWork(); helper.packagePrivateWork(); }
}
// 출력:
// protected 메서드: 트랜잭션 O(cafe.TxProxyApp$Helper.protectedWork, readOnly=false)
// package-private 메서드: 트랜잭션 O(cafe.TxProxyApp$Helper.packagePrivateWork, readOnly=false)
```

CGLIB 프록시는 하위 클래스라서 `protected`·package-private 메서드도 오버라이드할 수 있어요. 스프링 6.0부터 프록시 모드의 기본 속성 소스가 이걸 허용해요. 하지만 **다른 빈에서 호출할 때만** 프록시를 지나간다는 점은 같아요.

### 5.5 실무 예제 — Spring Café 서비스의 표준 모양

```java
@Service
@Transactional(readOnly = true)                                  // ① 기본은 읽기 전용
public class OrderQueryAndCommandService {
    private final OrderRepository orders;
    private final StockRepository stocks;
    private final PaymentClient paymentClient;                   // 외부 결제 API

    public OrderQueryAndCommandService(OrderRepository orders, StockRepository stocks, PaymentClient paymentClient) {
        this.orders = orders; this.stocks = stocks; this.paymentClient = paymentClient;
    }

    public OrderView find(long id) {                             // ② 조회: 클래스 값(readOnly)
        return orders.findView(id).orElseThrow(() -> new OrderNotFoundException(id));
    }

    @Transactional                                               // ③ 쓰기만 덮어쓰기
    public long place(PlaceOrder cmd) {
        stocks.decrease(cmd.menu(), cmd.qty());
        return orders.save(cmd);
    }

    @Transactional(timeout = 3)                                  // ④ 정책이 다른 메서드는 명시
    public void cancel(long id) {
        orders.markCanceled(id);
        stocks.restore(id);
    }
}

@Component
public class OrderFacade {                                       // ⑤ 트랜잭션 '밖'에서 외부 호출 조율
    private final OrderQueryAndCommandService service;
    private final PaymentClient paymentClient;
    // 생성자 생략

    public long placeAndPay(PlaceOrder cmd) {
        long id = service.place(cmd);                            // 트랜잭션 1: 짧게 커밋
        paymentClient.pay(id, cmd.amount());                     // 외부 호출: 커넥션 안 잡음
        return id;
    }
}
```

① 조회가 많은 서비스는 클래스에 `readOnly = true`를 두면 실수로 쓰기 메서드에 트랜잭션을 빠뜨려도 **쓰기가 막혀서**(JPA는 플러시 생략, DB에 따라 쓰기 거부) 빨리 드러나요. `readOnly`의 실제 효과는 [[08-08_롤백_규칙과_옵션|08-08]]에서 봐요.
② 클래스 값을 그대로 받아요.
③ 쓰기 메서드는 `@Transactional`로 **통째로 덮어써요**(readOnly=false).
④ 클래스 값과 다른 정책은 메서드에 전부 적어요. 여기서도 readOnly는 false예요(합쳐지지 않으니까요).
⑤ 외부 결제 호출은 트랜잭션 메서드 **밖**에서 해요. 트랜잭션 안에서 부르면 응답을 기다리는 동안 커넥션을 쥐고 있어요([[08-01_JDBC와_커넥션_풀|08-01 함정 2]]). 결제 실패 시 주문을 되돌리는 보상은 [[08-13_분산_트랜잭션_개념|08-13]]·[[20-10_Saga_패턴|20-10]]의 주제예요.

> [!example] 🧪 직접 해보기
> 1. 5.2의 `order()` 안에서 `throw new IllegalStateException()`을 던지면 로그가 어떻게 바뀔까요? `Completing transaction for [...] after exception: java.lang.IllegalStateException` → `Initiating transaction rollback` → `Rolling back JDBC transaction on Connection [...]`이 찍혀요.
> 2. `spring.aop.proxy-target-class=false`로 실행해 보세요. `PriceService`처럼 인터페이스가 있는 빈은 `$Proxy` 이름의 **JDK 프록시**가 되고, `ctx.getBean(DefaultPriceService.class)`는 실패해요(인터페이스 타입으로만 찾을 수 있어요).
> 3. `MenuService`의 `@Transactional`을 `private` 메서드에 붙이고 같은 클래스의 public 메서드에서 부르면? 로그에 `Creating new transaction`이 **없어요**. 경고도 없어요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`@Transactional`이 붙은 메서드는 언제나 트랜잭션 안에서 돈다"
> **왜 그렇게 생각하기 쉬울까?** 애노테이션이 메서드에 **붙어 있으니까요**.
> ✅ **사실**: 트랜잭션을 거는 건 애노테이션이 아니라 **프록시의 인터셉터**예요. 호출이 프록시를 지나가지 않으면(내부 호출, `new`로 만든 객체, 빈 생성 중 `@PostConstruct`), 또는 프록시가 가로챌 수 없는 메서드면(`private`, `final`) 애노테이션은 그냥 메모예요. 5.2의 로그(`Creating new transaction`)나 `TransactionSynchronizationManager.isActualTransactionActive()`로 **확인하는 습관**이 필요해요. 함정 모음은 [[08-10_트랜잭션_함정_모음|08-10]]이에요.

> [!failure] ❌ 오해 2: "클래스와 메서드의 `@Transactional` 속성은 합쳐진다"
> **왜 그렇게 생각하기 쉬울까?** CSS처럼 "기본값 + 개별 설정"을 떠올리기 쉬워서요.
> ✅ **사실**: 속성 소스는 우선순위대로 찾다가 **처음 찾은 애노테이션 하나**를 통째로 써요(`AbstractFallbackTransactionAttributeSource#computeTransactionAttribute`). 메서드에 `@Transactional(timeout = 5)`만 있으면 클래스의 `readOnly = true`는 사라지고 readOnly=false가 돼요(5.3 실행 확인).

> [!failure] ❌ 오해 3: "`@Transactional`은 public 메서드에만 된다"
> **왜 그렇게 생각하기 쉬울까?** 스프링 5.x까지는 정말 그랬고, 오래된 글이 많아서요.
> ✅ **사실**: 6.0부터 프록시 모드의 기본 `AnnotationTransactionAttributeSource`가 `publicMethodsOnly = false`로 만들어져, CGLIB 프록시에서 **`protected`·package-private** 메서드도 트랜잭션이 걸려요(5.4 실행 확인, 소스 주석 "Accept protected @Transactional methods on CGLIB proxies, as of 6.0"). JDK 인터페이스 프록시는 여전히 인터페이스의 public 메서드만이고, `private`은 어느 쪽도 안 돼요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 클래스에 `@Transactional`을 붙여 모든 메서드가 커넥션을 잡는다
> **증상**: 캐시에서 바로 답하는 조회 API까지 풀의 `active`가 올라가요. 트래픽이 늘자 커넥션 대기가 생겨요.
> **원인**: 클래스 레벨 `@Transactional`은 **모든 메서드**에서 트랜잭션을 시작하고, JDBC 매니저는 시작하자마자 커넥션을 빌려요. SQL이 없어도요.
> **해결**: 트랜잭션이 필요 없는 메서드는 다른 빈으로 분리하거나 `@Transactional(propagation = Propagation.NOT_SUPPORTED)`로 빼요([[08-07_트랜잭션_전파|08-07]]). Boot 4.1이라면 `spring.datasource.connection-fetch=lazy`로 SQL 직전까지 커넥션 획득을 미룰 수 있어요([[08-01_JDBC와_커넥션_풀|08-01]]).

> [!warning] ⚠️ 함정 2: 컨트롤러에 `@Transactional`
> **증상**: 응답 직렬화(JSON 변환) 중에 지연 로딩 쿼리가 나가고, 요청 하나가 커넥션을 수백 ms 쥐어요.
> **원인**: 트랜잭션 경계가 웹 계층까지 넓어져 **요청 전체**가 하나의 트랜잭션이 됐어요. 외부 호출·뷰 렌더링까지 포함돼요.
> **해결**: 트랜잭션은 **서비스 계층의 유스케이스 단위**로 둬요. 컨트롤러는 서비스의 트랜잭션 메서드를 부르기만 해요. JPA의 OSIV와 함께 생각할 문제예요([[09-16_OSIV|09-16]]).

> [!warning] ⚠️ 함정 3: 같은 클래스 안 호출로 정책이 사라진다
> **증상**: `placeAll()`이 반복문에서 `this.place()`를 부르는데, `place()`의 `@Transactional(timeout = 3)`이 적용되지 않아요. 로그에도 `place`라는 트랜잭션 이름이 없어요.
> **원인**: 내부 호출은 프록시를 지나지 않아 `place()`의 속성이 **조회조차 안 돼요**. `placeAll()`에 트랜잭션이 있다면 그 트랜잭션에 그냥 포함되고, 없다면 트랜잭션 없이 돌아요.
> **해결**: 정책이 다른 메서드는 **다른 빈**으로 분리해요. 해결책 비교는 [[04-06_프록시의_한계와_함정|04-06]]에 있어요.

> [!warning] ⚠️ 함정 4: 프록시가 아닌 객체를 쓰기
> **증상**: 테스트에서 `new OrderService(repo)`로 만들어 호출하니 롤백이 안 돼요. 또는 `@Bean` 메서드에서 `new`로 만든 객체를 다른 빈에 직접 넘겼어요.
> **원인**: 프록시는 **컨테이너가 빈을 만들 때** 씌워요. `new`로 만든 객체에는 인터셉터가 없어요.
> **해결**: 트랜잭션 동작을 검증하는 테스트는 스프링 컨텍스트에서 주입받은 빈으로 해요([[11-07_데이터_계층_테스트|11-07]]). 단위 테스트에서는 트랜잭션을 검증 대상에서 빼고 로직만 봐요.

**베스트 프랙티스**

- **서비스 계층, 구체 클래스에** — 레퍼런스 권장대로 구현 클래스(의 메서드)에 붙여요. 인터페이스 애노테이션은 AspectJ 모드에서 무시돼요.
- **클래스는 `readOnly = true`, 쓰기 메서드는 `@Transactional`** — 조회 중심 서비스의 흔한 기본 패턴. 단, 속성이 **덮어써진다**는 점을 기억해요.
- **트랜잭션 메서드는 짧게, 외부 호출은 밖에서** — 파사드나 애플리케이션 서비스에서 조율해요.
- **의심되면 로그부터** — `TransactionInterceptor` TRACE + 매니저 DEBUG 두 줄이면 "걸렸는지, 참여했는지, 롤백됐는지"가 다 보여요.
- **`final` 클래스·메서드 금지** — 코틀린은 `kotlin-spring`(all-open) 플러그인으로 열어 둬요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Framework 7.0.9 · Boot 4.1.1 소스**로 등록부터 호출까지 따라가 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — 등록: `@EnableTransactionManagement` → 세 개의 빈 (펼치기)
> - `TransactionManagementConfigurationSelector#selectImports(AdviceMode)`:
>   ```java
>   case PROXY -> new String[] {AutoProxyRegistrar.class.getName(),
>           ProxyTransactionManagementConfiguration.class.getName()};
>   case ASPECTJ -> new String[] {determineTransactionAspectClass()};
>   ```
> - `ProxyTransactionManagementConfiguration`(+ 부모 `AbstractTransactionManagementConfiguration`)이 만드는 빈:
>   ```java
>   @Bean TransactionAttributeSource transactionAttributeSource() {
>       // Accept protected @Transactional methods on CGLIB proxies, as of 6.0
>       AnnotationTransactionAttributeSource tas = new AnnotationTransactionAttributeSource(false);
>       // Apply default rollback rule, as of 6.2
>       if (... enableTx.getEnum("rollbackOn") == RollbackOn.ALL_EXCEPTIONS) tas.addDefaultRollbackRule(...);
>       return tas;
>   }
>   @Bean BeanFactoryTransactionAttributeSourceAdvisor transactionAdvisor(tas, interceptor) { ... advisor.setOrder(enableTx order) }
>   @Bean TransactionInterceptor transactionInterceptor(tas) { ... }
>   ```
> - Boot `TransactionAutoConfiguration`(모듈 `spring-boot-transaction`)의 `EnableTransactionManagementConfiguration`은 `spring.aop.proxy-target-class`가 `false`면 `@EnableTransactionManagement(proxyTargetClass = false)`, 없거나 `true`면 `(proxyTargetClass = true)` — **Boot의 기본이 CGLIB인 이유**예요. 같은 자동 구성이 `TransactionTemplate` 빈도 만들어요.
> - 자동 프록시 생성기는 `@Async` 같은 전용 후처리기가 아니라 **공용 생성기**(`InfrastructureAdvisorAutoProxyCreator`, `@EnableAspectJAutoProxy`가 있으면 `AnnotationAwareAspectJAutoProxyCreator`로 승격)예요. 그래서 트랜잭션·캐시·사용자 애스펙트가 **한 프록시의 어드바이저 체인**에 함께 들어가요([[04-03_스프링_AOP_구조|04-03]]).
>
> 📁 `spring-tx/.../annotation/TransactionManagementConfigurationSelector.java`, `.../ProxyTransactionManagementConfiguration.java`, `.../AbstractTransactionManagementConfiguration.java`, `spring-boot-transaction/.../autoconfigure/TransactionAutoConfiguration.java`

> [!info]- 🔬 소스 코드로 확인 2 — 속성 찾기: `AbstractFallbackTransactionAttributeSource#computeTransactionAttribute` (펼치기)
> ```java
> if (allowPublicMethodsOnly() && !Modifier.isPublic(method.getModifiers())) return null;
> Method specificMethod = AopUtils.getMostSpecificMethod(method, targetClass);
> TransactionAttribute txAttr = findTransactionAttribute(specificMethod);           // ① 구현 클래스의 메서드
> if (txAttr != null) return txAttr;
> txAttr = findTransactionAttribute(specificMethod.getDeclaringClass());            // ② 구현 클래스
> if (txAttr != null && ClassUtils.isUserLevelMethod(method)) return txAttr;
> if (specificMethod != method) {
>     txAttr = findTransactionAttribute(method);                                    // ③ 원래 메서드(인터페이스)
>     if (txAttr != null) return txAttr;
>     txAttr = findTransactionAttribute(method.getDeclaringClass());                // ④ 원래 메서드의 클래스
>     if (txAttr != null && ClassUtils.isUserLevelMethod(method)) return txAttr;
> }
> return null;
> ```
> - 결과는 `getTransactionAttribute()`가 `(메서드, 대상 클래스)` 키로 **캐시**해요(없음도 `NULL_TRANSACTION_ATTRIBUTE`로 캐시). 그래서 매 호출마다 리플렉션을 반복하지 않아요.
> - `findTransactionAttribute(...)`는 `SpringTransactionAnnotationParser`가 `AnnotatedElementUtils.findMergedAnnotationAttributes(element, Transactional.class, false, false)`로 찾는데, 'find' 의미론이라 **메타 애노테이션**(`@Transactional`을 붙인 사용자 정의 애노테이션)과 **인터페이스 메서드**까지 탐색해요. 5.3의 인터페이스 사례가 CGLIB에서도 동작한 근거예요.
> - 파싱 결과는 `RuleBasedTransactionAttribute`예요. 애노테이션 → 속성 객체로 바뀌므로 그 뒤의 코드는 애노테이션을 몰라요.
>
> 📁 `spring-tx/.../interceptor/AbstractFallbackTransactionAttributeSource.java`, `.../annotation/AnnotationTransactionAttributeSource.java`, `.../annotation/SpringTransactionAnnotationParser.java`, `.../interceptor/RuleBasedTransactionAttribute.java`

> [!info]- 🔬 소스 코드로 확인 3 — 호출: `TransactionInterceptor#invoke` → `TransactionAspectSupport#invokeWithinTransaction` (펼치기)
> ```java
> TransactionAttributeSource tas = getTransactionAttributeSource();
> final TransactionAttribute txAttr = (tas != null ? tas.getTransactionAttribute(method, targetClass) : null);
> final TransactionManager tm = determineTransactionManager(txAttr, targetClass);   // 한정자 → 이름 → 기본 빈
>
> if (this.reactiveAdapterRegistry != null && tm instanceof ReactiveTransactionManager rtm) {
>     ... // Mono/Flux/코루틴 반환이면 리액티브 경로 (08-05 4번 상자)
> }
> PlatformTransactionManager ptm = asPlatformTransactionManager(tm);
> final String joinpointIdentification = methodIdentification(method, targetClass, txAttr);
>
> TransactionInfo txInfo = createTransactionIfNecessary(ptm, txAttr, joinpointIdentification);  // getTransaction
> Object retVal;
> try {
>     // This is an around advice: Invoke the next interceptor in the chain.
>     retVal = invocation.proceedWithInvocation();
> }
> catch (Throwable ex) {
>     completeTransactionAfterThrowing(txInfo, invocation, ex);   // rollbackOn(ex)? rollback : commit
>     throw ex;
> }
> finally {
>     cleanupTransactionInfo(txInfo);                              // ThreadLocal의 이전 TransactionInfo 복원
> }
> ... // 반환값이 완료된 Future인데 실패했거나 Vavr Try가 Failure면 rollbackOn 규칙으로 setRollbackOnly
> commitTransactionAfterReturning(txInfo);                        // commit
> return retVal;
> ```
> - `createTransactionIfNecessary()`는 `txAttr`이 있으면 `tm.getTransaction(txAttr)`을 부르고, `TransactionInfo`를 만들어 `transactionInfoHolder`(ThreadLocal)에 **이전 값을 기억한 채** 넣어요(`bindToThread`). 그래서 `TransactionAspectSupport.currentTransactionStatus().setRollbackOnly()`로 코드에서 롤백만 표시할 수 있어요.
> - `completeTransactionAfterThrowing()`의 핵심은 `txInfo.transactionAttribute.rollbackOn(ex)`예요. 참이면 `rollback`, 거짓이면 **`commit`**(체크 예외의 기본 동작). 어느 쪽이든 예외는 **그대로 다시 던져요**.
> - `determineTransactionManager()`는 `@Transactional("txManagerName")`·`transactionManager` 속성이 있으면 그 이름의 빈을, 없으면 인터셉터에 설정된 매니저나 **타입이 `TransactionManager`인 기본 빈**을 찾아 캐시해요([[08-12_멀티_데이터소스와_읽기쓰기_분리|08-12]]).
>
> 📁 `spring-tx/.../interceptor/TransactionInterceptor.java`, `.../TransactionAspectSupport.java#invokeWithinTransaction`·`createTransactionIfNecessary`·`completeTransactionAfterThrowing`·`determineTransactionManager`

> [!info]- 🔬 설계 의도 — 왜 애노테이션이고, 왜 프록시일까 (펼치기)
> - 스프링 1.x의 선언적 트랜잭션은 XML의 `TransactionProxyFactoryBean`으로 빈마다 프록시를 정의했어요. 1.2에서 자바 5 애노테이션 `@Transactional`이 생겼고(자바독 `@since 1.2`), 2.0에서 `<tx:advice>` + AspectJ 포인트컷과 `<tx:annotation-driven/>`이 설정을 크게 줄였어요. 3.1에서는 `@EnableTransactionManagement`로 XML 없이 켤 수 있게 됐어요. **선언 위치가 XML → 코드 옆으로** 이동한 역사예요.
> - 프록시 방식을 기본으로 둔 이유는 **빌드·런타임 도구 없이** 동작하기 때문이에요. 대가가 내부 호출·`private` 한계이고, 이를 원하지 않으면 `@EnableTransactionManagement(mode = AdviceMode.ASPECTJ)` + AspectJ 위빙으로 바꿀 수 있어요([[04-07_AspectJ_위빙|04-07]]). 이때는 `AnnotationTransactionAspect`가 `private` 메서드와 내부 호출까지 다뤄요.
> - 애노테이션은 속성 소스를 거쳐 **즉시 `TransactionAttribute` 객체로 바뀌어요**. 트랜잭션 코드가 애노테이션을 모르게 한 설계라서, 같은 인터셉터가 XML `<tx:method>`·JTA `@jakarta.transaction.Transactional`·EJB `@TransactionAttribute`를 모두 다룰 수 있어요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Spring 1.x | `TransactionProxyFactoryBean`, `TransactionInterceptor` | XML로 빈마다 트랜잭션 프록시 |
> | Spring 1.2 (2005) | `@Transactional`, `AnnotationTransactionAttributeSource` | 자바 5 애노테이션으로 선언 |
> | Spring 2.0 (2006) | `<tx:annotation-driven/>`, `<tx:advice>` + AspectJ 포인트컷 | 설정 간소화 |
> | Spring 3.1 | `@EnableTransactionManagement` | 자바 설정으로 켜기 |
> | Spring 4.x | JTA 1.2 `@jakarta.transaction.Transactional`(당시 `javax`) 지원 | 표준 애노테이션 |
> | Spring Boot 2.0 | `spring.aop.proxy-target-class=true` 기본(CGLIB) | 인터페이스 유무와 관계없이 같은 프록시 |
> | Spring 5.2 | 리액티브 반환 타입(`Mono`/`Flux`)의 `@Transactional` | `ReactiveTransactionManager` 연동 |
> | **Spring 6.0** | CGLIB 프록시에서 **`protected`·package-private** 메서드 허용 | 가시성 제한 완화 |
> | Spring 6.1 | `TransactionExecutionListener` | 시작·완료 관찰 |
> | Spring 6.2 | `@EnableTransactionManagement(rollbackOn = RollbackOn.ALL_EXCEPTIONS)` | 체크 예외도 롤백하는 전역 기본 규칙([[08-08_롤백_규칙과_옵션\|08-08]]) |
> | Spring 7.0 | JSpecify 널 계약, 코루틴·리액티브 경로 정리 | — |
>
> 인터셉터의 **핵심 흐름(시작 → 진행 → 예외면 규칙 판단 → 커밋)**은 1.x부터 같아요. 바뀐 건 "어떻게 선언하느냐"와 "어떤 메서드까지 받아 주느냐"예요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - `@Transactional`은 메모, 일은 **프록시 안의 `TransactionInterceptor`**가 해요: 속성 조회 → `getTransaction` → `proceed` → `commit` / 규칙에 따라 `rollback`.
> - 부품 셋: `BeanFactoryTransactionAttributeSourceAdvisor`(어디에) · `AnnotationTransactionAttributeSource`(무슨 속성) · `TransactionInterceptor`(무엇을). Boot가 CGLIB 모드로 켜요.
> - 우선순위: **메서드 > 클래스 > 인터페이스 메서드 > 인터페이스**, 처음 찾은 하나를 **통째로**(합쳐지지 않음).
> - CGLIB 프록시는 6.0부터 `protected`·package-private도 OK, `private`·`final`·내부 호출은 ❌.
> - 로그: `Creating new transaction` · `Participating in existing transaction` · `Initiating transaction commit/rollback`.
> - 🔑 **한 문장 암기**: "**메모는 바리스타에게, 일은 규칙 담당자가 — 바깥 주문만 받는다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[08-05_스프링_트랜잭션_추상화|08-05 트랜잭션 매니저와 보관함]], [[04-03_스프링_AOP_구조|04-03 자동 프록시 생성기]], [[04-06_프록시의_한계와_함정|04-06 내부 호출]]
- 이 장을 기반으로 하는 개념: [[08-07_트랜잭션_전파|08-07 전파]] → [[08-08_롤백_규칙과_옵션|08-08 롤백 규칙과 옵션]] → [[08-09_프로그래매틱_트랜잭션|08-09 프로그래매틱 트랜잭션]] → [[08-10_트랜잭션_함정_모음|08-10 함정 모음]] → [[11-07_데이터_계층_테스트|11-07 테스트의 @Transactional]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 아래 각 메서드를 **다른 빈에서** 호출했을 때 적용되는 `readOnly`와 `timeout`은?

```java
@Service
@Transactional(readOnly = true, timeout = 10)
public class SettlementService implements SettlementApi {
    public void a() { }                                  // (a)
    @Transactional(timeout = 3)
    public void b() { }                                  // (b)
    @Override public void c() { }                        // (c)  인터페이스: @Transactional(timeout = 1) void c();
}
```

> [!success]- 정답과 해설
> - (a) **readOnly=true, timeout=10** — 메서드에 애노테이션이 없으니 ② 클래스 값이에요.
> - (b) **readOnly=false, timeout=3** — ① 메서드 애노테이션이 통째로 이겨요. 클래스의 readOnly는 합쳐지지 않아요.
> - (c) **readOnly=true, timeout=10** — 찾는 순서가 ① 구현 메서드(없음) → ② **구현 클래스(있음)**라서 인터페이스 메서드(③)까지 가지 않아요. 인터페이스의 `timeout = 1`은 무시돼요.

**문제 2. (버그 찾기)** 정산 마감 시 `close()`가 중간에 실패하면 이미 처리된 날짜가 롤백되지 않아요. 원인은?

```java
@Service
public class SettlementService {
    public void close(List<LocalDate> days) {
        for (LocalDate day : days) {
            settle(day);
        }
    }

    @Transactional
    private void settle(LocalDate day) {
        settlementRepository.sum(day);
        settlementRepository.markClosed(day);
    }
}
```

> [!success]- 정답과 해설
> 두 가지가 겹쳤어요. ① `settle()`이 **`private`**이라 CGLIB 프록시가 가로챌 수 없어요(6.0의 완화도 `private`은 제외). ② 설령 public이어도 `close()`가 `this.settle()`로 **내부 호출**하니 프록시를 지나지 않아요. 결과적으로 트랜잭션이 전혀 없어서 각 SQL이 자동 커밋돼요.
> 의도에 따라 고쳐요.
> - "모든 날짜를 한 번에 성공/실패": `close()`에 `@Transactional`을 붙여요.
> - "날짜별로 독립 커밋": `settle()`을 **다른 빈**(`DailySettlementService`)의 public 메서드로 옮기고 `@Transactional`을 붙여요. 대량이라면 Spring Batch의 청크가 더 맞아요([[18-00_Spring_Batch_개요|18]]).

**문제 3. (설계 선택)** 팀에서 "`@Transactional`을 인터페이스에 붙이자"는 의견과 "구현 클래스에 붙이자"는 의견이 나왔어요. 프로젝트는 Boot 기본 설정(CGLIB)이고, 앞으로 AspectJ 위빙을 검토 중이에요. 어느 쪽을 고르겠어요?

> [!success]- 정답과 해설
> **구현 클래스(의 메서드)**에 붙여요. 지금(CGLIB)은 인터페이스 애노테이션도 동작하지만(5.3), ① AspectJ 위빙 모드는 인터페이스의 애노테이션을 상속하지 않아 **무시돼요**(자바 애노테이션은 인터페이스에서 상속되지 않음). ② 트랜잭션 정책은 **구현의 성질**(어떤 저장소를 쓰는지, 얼마나 오래 걸리는지)이라 구현 옆에 있는 편이 정확해요. ③ 구현이 여러 개면 각자 다른 정책이 필요할 수 있어요. 레퍼런스도 구체 클래스에 붙이기를 권해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. `@Transactional`은 어떻게 동작하나요?
> `@EnableTransactionManagement`(Boot는 자동)가 트랜잭션 어드바이저·속성 소스·`TransactionInterceptor`를 등록하고, 자동 프록시 생성기가 `@Transactional`이 있는 빈을 프록시로 감쌉니다. 호출이 프록시로 오면 인터셉터가 `AnnotationTransactionAttributeSource`로 속성을 찾고, `PlatformTransactionManager#getTransaction`으로 트랜잭션을 시작한 뒤 원본 메서드를 실행합니다. 정상 반환이면 커밋하고, 예외면 롤백 규칙(기본: 언체크 예외·Error 롤백)에 따라 롤백 또는 커밋한 뒤 예외를 다시 던집니다.
>
> ↳ **꼬리 질문**: 같은 클래스 안에서 호출하면? → 프록시를 거치지 않아 속성 조회조차 안 되므로 트랜잭션이 적용되지 않습니다. 빈을 분리하는 것이 정석입니다.

> [!question]- Q. 클래스와 메서드에 모두 `@Transactional`이 있으면 어떻게 되나요?
> 구현 클래스의 메서드 → 구현 클래스 → 인터페이스 메서드 → 인터페이스 순서로 찾아 처음 찾은 애노테이션 하나를 씁니다. 속성은 합쳐지지 않으므로 클래스에 `readOnly = true`가 있어도 메서드에 `@Transactional(timeout = 3)`만 있으면 readOnly는 false입니다. 그래서 조회 서비스는 클래스에 readOnly를 두고 쓰기 메서드에 `@Transactional`을 덮어쓰는 패턴을 씁니다.

> [!question]- Q. `@Transactional`을 `private` 메서드에 붙이면?
> 프록시가 오버라이드하거나 인터페이스로 노출할 수 없어 가로채지 못하므로, 경고 없이 무시됩니다. 스프링 6.0부터 CGLIB 프록시에서 `protected`와 package-private은 허용되지만 `private`과 `final`은 여전히 안 됩니다. AspectJ 위빙 모드에서는 `private`도 적용할 수 있습니다.
>
> ↳ **꼬리 질문**: 트랜잭션이 실제로 걸렸는지 어떻게 확인하나요? → `TransactionInterceptor` TRACE와 트랜잭션 매니저 DEBUG 로그에서 `Creating new transaction`·`Initiating transaction commit`을 보거나, 코드에서 `TransactionSynchronizationManager.isActualTransactionActive()`를 확인합니다.

> [!question]- Q. `@Transactional`은 어느 계층에 두는 게 좋나요?
> 유스케이스 단위인 서비스 계층의 구현 클래스에 둡니다. 컨트롤러에 두면 직렬화·뷰 렌더링·외부 호출까지 트랜잭션에 포함돼 커넥션 점유가 길어지고, 리포지토리에만 두면 여러 리포지토리 작업을 하나로 묶지 못합니다. 외부 API 호출은 트랜잭션 메서드 밖에서 조율합니다.

---

## ✅ 셀프 체크

- [ ] 프록시 → `TransactionInterceptor` → 트랜잭션 매니저 → 커넥션의 6단계 흐름을 그림 없이 설명할 수 있다
- [ ] 어드바이저 · 속성 소스 · 인터셉터의 역할과 등록 경로(`@EnableTransactionManagement` → `ProxyTransactionManagementConfiguration`)를 말할 수 있다
- [ ] 메서드 > 클래스 > 인터페이스 우선순위와 "합쳐지지 않음" 규칙으로 실제 속성을 예측할 수 있다
- [ ] 클래스·메서드·인터페이스 중 붙일 위치와 가시성 제약(6.0의 protected 허용, private·final 불가)을 근거로 고를 수 있다
- [ ] TRACE·DEBUG 로그로 트랜잭션의 시작·참여·커밋·롤백을 읽을 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Declarative Transaction Management · Using @Transactional · Method visibility](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/annotations.html) — 확인 2026-11-05
- [Spring Framework Reference — Understanding the Spring Framework's Declarative Transaction Implementation](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/tx-decl-explained.html) — 확인 2026-11-05
- [Spring Boot Reference — Transactions (Auto-configuration)](https://docs.spring.io/spring-boot/reference/data/sql.html) — 확인 2026-11-05
- 소스 대조: `spring-framework` v7.0.9 — `Transactional`(자바독), `TransactionManagementConfigurationSelector`, `ProxyTransactionManagementConfiguration`, `AbstractTransactionManagementConfiguration#transactionAttributeSource`, `AbstractFallbackTransactionAttributeSource#computeTransactionAttribute`, `AnnotationTransactionAttributeSource`, `SpringTransactionAnnotationParser`, `TransactionAspectSupport#invokeWithinTransaction`·`createTransactionIfNecessary`·`completeTransactionAfterThrowing`·`determineTransactionManager`, `DataSourceTransactionManager` 로그 메시지 / `spring-boot` v4.1.1 — `TransactionAutoConfiguration`
- 실행 확인: `TxProxyApp` (Spring Boot 4.1.1 · H2 2.4.240 · JDK 21) — 프록시 클래스, 트랜잭션 로그, 클래스·메서드 우선순위, 인터페이스 애노테이션, protected·package-private 적용

---

⬅️ 이전: [[08-05_스프링_트랜잭션_추상화|08-05 스프링 트랜잭션 추상화]] · 🗺 [[08-00_JDBC와_트랜잭션_개요|파트 지도]] · ➡️ 다음: [[08-07_트랜잭션_전파|08-07 트랜잭션 전파 완전 정복]]
