---
id: "10-06"
title: "Auditing과 도메인 이벤트"
part: "10 Spring Data"
track: "데이터"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 · Spring Data 2026.1 (예제는 Boot 4.2.1 · Spring Data JPA 4.2.1 · H2 2.5 · JDK 21에서 실행 확인)"
tags: [spring, spring/data]
---

# 10-06. Auditing과 도메인 이벤트

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 생성일·수정자를 자동으로 채우고, 저장할 때 이벤트를 발행하려면?
>
> 이 장을 마치면,
> - 생성일, 수정일, 만든 사람, 고친 사람을 **한 번의 설정으로** 채울 수 있어요
> - Auditing이 **안 채워지는 경우**를 미리 알 수 있어요
> - 엔티티 안에서 "주문됨" 같은 **도메인 이벤트**를 발행할 수 있어요
> - 이벤트가 **언제 나가고 언제 안 나가는지** 정확히 예측할 수 있어요
> - 리스너가 실패했을 때 저장이 어떻게 되는지 설명할 수 있어요
>
> ⏱ 30분 · 난이도 🟡 실무 · 선수 지식: [[03-03_애플리케이션_이벤트|03-03 이벤트]], [[08-11_트랜잭션_이벤트와_동기화|08-11 트랜잭션 이벤트]], [[10-01_Spring_Data_철학과_리포지토리|10-01 리포지토리 프록시]] · 📌 기준 Spring Boot 4.2 · Spring Data 2026.1 (확인 2026-12-23)

> **한 줄 요약**: Auditing은 **엔티티가 저장되기 직전**에 시각과 사용자를 적어 주는 JPA 리스너예요. 도메인 이벤트는 **리포지토리의 `save`가 끝난 직후**에 엔티티가 모아 둔 이벤트를 꺼내 발행하는 프록시 기능이에요. 그래서 벌크 수정에는 Auditing이 안 되고, 변경 감지만으로 저장하면 이벤트가 안 나가요.

🗺 **지금 어디쯤?** `데이터` › `10 Spring Data` › **Auditing과 도메인 이벤트** — 지금까지는 읽고 쓰는 방법이었어요. 이 장은 저장하는 순간에 **함께 일어나야 할 일**을 다뤄요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **Auditing** | 누가 언제 만들고 고쳤는지 자동으로 남기는 기능 |
| **`AuditorAware`** | "지금 사용자가 누구지?"에 답하는 작은 인터페이스 |
| **엔티티 리스너** | 저장 직전·수정 직전 같은 순간에 불리는 JPA의 약속 |
| **`@MappedSuperclass`** | 공통 필드를 물려주기 위한 부모 클래스. 테이블은 안 생김 |
| **도메인 이벤트** | "주문이 접수됐다"처럼 업무에서 일어난 사실을 담은 객체 |
| **애그리거트 루트** | 함께 바뀌는 객체 묶음의 대표. 이벤트를 모아 두는 곳 |
| **`Persistable`** | 엔티티가 "나 새 거야?"에 직접 답하게 하는 인터페이스 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ "이 메뉴 가격, 누가 언제 바꿨어요?" 사장님이 물었어요. 그래서 모든 서비스에 이런 줄이 생겼어요.

```java
menu.setPrice(4700);
menu.setUpdatedAt(LocalDateTime.now());                       // 😱 한 곳이라도 빠뜨리면 거짓 기록
menu.setUpdatedBy(SecurityContextHolder.getContext().getAuthentication().getName());
```

이벤트도 비슷해요. 주문이 취소되면 재고를 되돌리고, 포인트를 돌려주고, 알림을 보내야 해요.

```java
public void cancel(Long id) {
    order.cancel();
    stockService.restore(order);                              // 주문 서비스가 온 세상을 다 앎
    pointService.refund(order);
    notificationService.send(order);
}
```

**해결 아이디어**: ① 기록은 사람이 아니라 **저장하는 순간의 갈고리**가 남기게 하자. ② 엔티티는 "취소됐다"는 **사실만 말하고**, 관심 있는 쪽이 알아서 듣게 하자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 카페 창고 입구에 **출입 기록기**와 **게시판**이 있어요.
>
> - **Auditing** = 문을 지날 때마다 시각과 사원증을 자동으로 찍는 기록기. 직원이 따로 적을 필요가 없어요.
> - **벌크 수정** = 지게차로 뒷문을 통해 한꺼번에 옮기기. 빠르지만 **기록기를 안 지나요**.
> - **도메인 이벤트** = 주문서에 붙인 쪽지. "이 주문 취소됨." 창구(`save`)에 제출하면 직원이 쪽지를 떼어 **게시판에 붙여요**.
> - **변경 감지** = 창구에 안 가고 주문서만 고쳐 둔 것. 장부에는 반영되지만 **쪽지는 아무도 안 떼어 가요**.
>
> **비유와 실제가 다른 점**: 게시판에 붙은 쪽지는 나중에 봐도 되지만, 스프링의 이벤트는 기본이 **그 자리에서 바로** 처리돼요. 듣는 쪽이 넘어지면 저장까지 함께 취소돼요(5.5).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 두 갈고리는 걸리는 곳이 달라요

```mermaid
sequenceDiagram
    participant S as 서비스
    participant P as 리포지토리 프록시
    participant H as Hibernate
    participant L as AuditingEntityListener
    participant E as 이벤트 리스너
    S->>P: save(order)
    P->>H: persist(order)
    H->>L: @PrePersist
    L-->>H: createdAt, createdBy 채움
    H->>H: insert
    P->>P: order.domainEvents() 꺼내기
    P->>E: publishEvent(주문됨)
    P->>P: 이벤트 비우기
    P-->>S: 저장된 order
```

| | Auditing | 도메인 이벤트 |
|---|---|---|
| 걸리는 곳 | JPA 엔티티 리스너 (`@PrePersist`, `@PreUpdate`) | 리포지토리 프록시의 `save…`, `delete…` |
| 변경 감지로 수정 | ⭕ 채워짐 | ❌ 안 나감 |
| `em.persist` | ⭕ | ❌ |
| `@Modifying` 벌크 | ❌ | ❌ |
| `deleteById` | – | ❌ |

### 4.2 네 가지 애노테이션

| 애노테이션 | 채우는 때 | 채우는 값 |
|---|---|---|
| `@CreatedDate` | 처음 저장할 때 | 지금 시각 |
| `@CreatedBy` | 처음 저장할 때 | `AuditorAware`의 답 |
| `@LastModifiedDate` | 처음 저장할 때 + **바뀐 것이 있을 때** | 지금 시각 |
| `@LastModifiedBy` | 위와 같음 | `AuditorAware`의 답 |

"바뀐 것이 있을 때"가 중요해요. 같은 값을 다시 넣으면 `update`도 안 나가고 수정일도 그대로예요.

---

## 5. 🟡 코드로 보기

### 5.1 Auditing 설정 (실행 확인)

```java
@Configuration
@EnableJpaAuditing
class JpaAuditingConfig {
    @Bean
    AuditorAware<String> auditorAware() {                                 // 시큐리티와 연결
        return () -> Optional.ofNullable(SecurityContextHolder.getContext().getAuthentication())
                .filter(Authentication::isAuthenticated)
                .filter(auth -> !(auth instanceof AnonymousAuthenticationToken))
                .map(Authentication::getName);
    }
}

@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)                            // 이 줄이 없으면 조용히 안 채워짐
public abstract class BaseEntity {
    @CreatedDate       @Column(updatable = false) private Instant createdAt;
    @LastModifiedDate                             private Instant updatedAt;
    @CreatedBy         @Column(updatable = false) private String createdBy;
    @LastModifiedBy                               private String updatedBy;
}

@Entity
public class Menu extends BaseEntity { … }
```

실험에서는 사용자와 시각을 손으로 바꿔 가며 확인했어요.

```text
01시 kim이 저장           created 01:00 by kim / updated 01:00 by kim
02시 lee가 가격 변경       created 01:00 by kim / updated 02:00 by lee
03시 같은 가격을 다시 넣음  update 쿼리 없음, 그대로
03시 @Modifying 벌크       price만 바뀌고 updated는 02:00 by lee 그대로 😱
03시 로그인 없이 변경       updated 03:00 by lee  ← 시각은 새것, 사람은 옛것!
```

마지막 줄을 잘 보세요. `AuditorAware`가 "모름"(`Optional.empty`)이라고 답하면 수정한 사람을 **비우지 않고 건드리지 않아요**. 그래서 배치가 고친 것이 마치 `lee`가 고친 것처럼 남아요.

```java
.map(Authentication::getName)
.or(() -> Optional.of("system"))       // 모르면 "system"이라고 적기
```

### 5.2 `updatable = false`를 꼭 붙이는 이유 (실행 확인)

화면에서 받은 값으로 `id`만 채운 새 객체를 만들어 `save`하는 코드가 있어요.

```java
Menu m = new Menu("라떼2", 5);
m.setId(1L);                    // 이미 있는 메뉴
menuRepository.save(m);         // merge
```

```text
update menu set name=?, price=?, updated_at=?, updated_by=? where id=?      ← created_*가 없음
DB:       created 01:00 by kim  ← 지켜졌음
반환 객체:  created null by null
```

`updatable = false`가 없었다면 생성일과 만든 사람이 `null`로 **덮였을** 거예요. 이 옵션이 마지막 안전장치예요.

### 5.3 직접 정한 ID와 `isNew` (실행 확인)

쿠폰 코드처럼 ID를 직접 넣는 엔티티는 `save`가 "새것인지" 몰라 조회부터 해요([[09-04_엔티티_생명주기와_플러시|09-04]]). `createdAt`이 비었는지로 답해 주면 깔끔해요.

```java
@Entity
public class Coupon extends BaseEntity implements Persistable<String> {
    @Id private String code;
    @Override public String getId() { return code; }
    @Override public boolean isNew() { return getCreatedAt() == null; }     // 아직 안 찍혔으면 새것
}
```

```text
couponRepository.save(new Coupon("A", 1000))  →  insert 한 번. 앞에 select가 없음
```

### 5.4 도메인 이벤트 — 엔티티가 사실을 말하기 (실행 확인)

```java
@Entity
@Table(name = "orders")
public class Order extends AbstractAggregateRoot<Order> {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private OrderStatus status;

    public void cancel() {
        this.status = OrderStatus.CANCELLED;
        registerEvent(new OrderCancelled(id));          // 모아 두기만 함
    }
}

@Transactional
public void cancel(Long id) {
    Order order = orderRepository.findById(id).orElseThrow();
    order.cancel();
    orderRepository.save(order);                        // 이 줄이 이벤트를 꺼내 발행함
}

@TransactionalEventListener                              // 커밋된 뒤에
void on(OrderCancelled event) { notificationSender.cancelled(event.orderId()); }
```

어떤 호출에서 이벤트가 나가는지 하나씩 불러 봤어요.

| 호출 | 이벤트 |
|---|---|
| `save(order)`, `saveAll(orders)` | ⭕ |
| `delete(order)` | ⭕ |
| 변경 감지만 (`save` 없음) | ❌ **조용히 사라짐** |
| `em.persist(order)` | ❌ |
| `deleteById(id)` | ❌ |

JPA에서는 `save`를 안 불러도 저장된다고 배웠죠([[09-03_영속성_컨텍스트|09-03]]). 도메인 이벤트를 쓰는 순간 **그 습관이 함정**이 돼요. 이벤트를 쓰는 엔티티는 늘 `save`를 부르기로 팀에서 정해요.

발행 순서도 확인했어요.

```text
insert into orders …
  [즉시]      @EventListener               ← save()가 돌아오기 전, 트랜잭션 안
saved 2, before commit
  [커밋 후]   @TransactionalEventListener   ← 트랜잭션이 커밋된 다음
```

### 5.5 리스너가 실패하면 (실행 확인)

`@EventListener`에서 예외를 던져 봤어요.

```text
insert into orders …
  [즉시] OrderPlaced …
InvalidDataAccessApiUsageException: 알림 실패
  Caused by: IllegalStateException: 알림 실패
→ 주문도 저장되지 않음 (롤백)
```

- 이벤트 발행은 `save`의 트랜잭션 **안**이에요. 듣는 쪽의 실패가 주문까지 되돌려요. "알림이 실패해도 주문은 남아야" 한다면 `@TransactionalEventListener`로 커밋 뒤에 처리해요.
- 예외 이름도 헷갈려요. 알림 코드의 `IllegalStateException`이 리포지토리의 예외 번역기를 지나며 **데이터 접근 예외**로 바뀌어 보여요. 원인(`Caused by`)을 꼭 확인해요.

### 5.6 새 엔티티의 ID는 아직 없다 (실행 확인)

```java
public static Order place(int total) {
    Order order = new Order(total);
    order.registerEvent(new OrderPlaced(order.id, total));       // id는 아직 null 😱
    return order;
}
```

```text
OrderPlaced[orderId=null, total=100]
```

ID를 DB가 정해 주는 방식이라면 이벤트를 만드는 순간에는 번호가 없어요. 고치는 방법은 셋이에요.

```java
order.registerEvent(new OrderPlaced(order));                     // ① 엔티티를 담고, 듣는 쪽에서 getId() (실행하니 id=1)
new Order(OrderId.next(), total);                                 // ② ID를 앱에서 먼저 정하기 (UUID v7, TSID)
applicationEventPublisher.publishEvent(new OrderPlaced(saved.getId(), total));   // ③ 서비스에서 저장 뒤 발행
```

①은 간단하지만 엔티티를 밖으로 넘기게 돼요. 다른 시스템으로 나갈 이벤트라면 ②가 가장 깔끔해요.

### 5.7 실무 예제 — 주문 취소

```java
@Service
@RequiredArgsConstructor
public class OrderService {
    private final OrderRepository orderRepository;

    @Transactional
    public void cancel(Long orderId) {
        Order order = orderRepository.findById(orderId).orElseThrow();
        order.cancel();
        orderRepository.save(order);
    }
}

@Component
@RequiredArgsConstructor
class StockEventHandler {
    private final StockService stockService;

    @EventListener                                        // 함께 성공하거나 함께 실패해야 하는 일
    void on(OrderCancelled event) { stockService.restore(event.orderId()); }
}

@Component
@RequiredArgsConstructor
class NotificationEventHandler {
    private final NotificationSender sender;

    @Async
    @TransactionalEventListener                           // 실패해도 주문에 영향이 없어야 하는 일
    void on(OrderCancelled event) { sender.orderCancelled(event.orderId()); }
}
```

"**같이 되돌려야 하면 `@EventListener`, 아니면 커밋 뒤**"로 나누면 돼요.

> [!example] 🧪 직접 해보기
> 1. `@EntityListeners` 줄을 지우고 저장해 보세요. 오류가 날까요, 조용히 `null`이 들어갈까요?
> 2. 5.7의 `save(order)`를 지우고 이벤트가 오는지 확인해 보세요.
> 3. `AuditorAware`가 `Optional.empty()`를 돌려줄 때 `updatedBy`가 어떻게 되는지 직접 보세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Auditing을 켜면 모든 변경이 기록된다"
> ✅ **마지막 한 번**만 남아요. 그리고 벌크 수정과 직접 실행한 SQL은 지나쳐요. "누가 언제 무엇을 얼마에서 얼마로"라는 **이력**이 필요하면 Hibernate Envers나 이력 테이블을 써요.

> [!failure] ❌ 오해 2: "`registerEvent`를 부르면 이벤트가 발행된다"
> ✅ 목록에 담기만 해요. 꺼내서 발행하는 건 리포지토리 프록시고, 그것도 `save…`와 `delete…` 이름의 메서드를 지날 때뿐이에요.

> [!failure] ❌ 오해 3: "도메인 이벤트는 비동기다"
> ✅ 기본은 **같은 스레드, 같은 트랜잭션**이에요. 느린 리스너가 있으면 `save`가 느려지고, 실패하면 함께 롤백돼요.

> [!failure] ❌ 오해 4: "`@TransactionalEventListener`면 알림이 꼭 나간다"
> ✅ 커밋된 직후 서버가 죽으면 **영영 안 나가요**. 잃어버리면 안 되는 이벤트는 같은 트랜잭션에서 테이블에 적어 두는 Outbox([[08-13_분산_트랜잭션_개념|08-13]])나 Spring Modulith의 이벤트 저장([[19-04_Spring_Modulith|19-04]])을 써요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 날짜가 `null`로 들어감
> **증상**: `createdAt`에 `null`이 저장되거나 `not null` 제약에 걸려요. 오류 설명은 없어요.
> **원인**: `@EnableJpaAuditing`이나 `@EntityListeners(AuditingEntityListener.class)` 가운데 하나가 빠졌어요. 설정이 없으면 리스너는 **조용히 아무 일도 안 해요**(8절).
> **해결**: 공통 부모 클래스에 리스너를 달고, 저장 뒤 `createdAt`이 있는지 보는 테스트를 하나 둬요.

> [!warning] ⚠️ 함정 2: 메인 클래스에 `@EnableJpaAuditing`
> **증상**: 웹 계층만 띄우는 `@WebMvcTest`가 `JPA metamodel must not be empty` 같은 오류로 실패해요.
> **원인**: 메인 클래스에 붙은 설정은 슬라이스 테스트에도 따라가요. JPA가 없는데 Auditing을 켜려고 해요.
> **해결**: 5.1처럼 **별도 `@Configuration`에** 둬요. `@DataJpaTest`에서는 `@Import(JpaAuditingConfig.class)`로 불러요([[11-04_SpringBootTest와_슬라이스_테스트|11-04]]).

> [!warning] ⚠️ 함정 3: 비동기 스레드에서 사용자를 잃음
> **증상**: `@Async` 메서드에서 저장하면 `createdBy`가 비어요.
> **원인**: `SecurityContext`는 스레드마다 따로예요. 새 스레드는 누구인지 몰라요.
> **해결**: `DelegatingSecurityContextAsyncTaskExecutor`로 넘기거나, 요청한 사람을 파라미터로 전달해요.

> [!warning] ⚠️ 함정 4: 커밋 뒤 리스너에서 저장이 안 됨
> **증상**: `@TransactionalEventListener` 안에서 `save`했는데 DB에 없어요.
> **원인**: 원래 트랜잭션은 이미 커밋됐어요. 거기에 묻어가려니 다시 커밋할 기회가 없어요.
> **해결**: 리스너에 `@Transactional(propagation = REQUIRES_NEW)`를 붙여요. 자세한 이유는 [[08-11_트랜잭션_이벤트와_동기화|08-11]]에 있어요.

> [!warning] ⚠️ 함정 5: 리스너가 같은 엔티티에 이벤트를 더 담음
> **증상**: `IllegalStateException: Aggregate's events were modified during event publication`
> **원인**: 발행하는 도중에 목록이 늘어났어요. Spring Data가 잃어버릴 이벤트를 막으려고 멈춘 거예요.
> **해결**: 리스너에서는 그 엔티티를 새로 읽어서 다루거나, 이어지는 일은 다른 이벤트로 나눠요.

**베스트 프랙티스 정리**
- 시각은 `Instant`로 저장하고 화면에서 시간대를 바꿔요.
- `created*`에는 `updatable = false`, 모르는 사용자는 `"system"`.
- 벌크 수정 쿼리에는 `m.updatedAt = :now`를 **직접** 넣어요.
- 이벤트 이름은 과거형(`OrderCancelled`), 내용은 ID와 꼭 필요한 값만.
- 이벤트를 쓰는 엔티티는 항상 `save`를 부르기로 약속해요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 조용히 넘어가는 이유: `AuditingEntityListener` (펼치기)
> ```java
> public class AuditingEntityListener {
>     private @Nullable ObjectFactory<AuditingHandler> handler;
>
>     @PrePersist
>     public void touchForCreate(Object target) {
>         if (handler != null) {                             // @EnableJpaAuditing이 없으면 여기서 끝
>             AuditingHandler object = handler.getObject();
>             if (object != null) {
>                 object.markCreated(target);
>             }
>         }
>     }
>     @PreUpdate
>     public void touchForUpdate(Object target) { … object.markModified(target); … }
> }
> ```
> `@EnableJpaAuditing`은 `handler`를 채워 주는 역할이에요. 없으면 `null`이고, 예외도 로그도 없이 지나가요. JPA의 `@PreUpdate`는 **실제로 update가 나갈 때만** 불려서 같은 값을 넣었을 때 수정일이 안 바뀌었어요.
>
> 📁 `org/springframework/data/jpa/domain/support/AuditingEntityListener.java`

> [!info]- 🔬 소스 코드로 확인 2 — 모르는 사용자를 건너뛰는 곳: `AuditingHandlerSupport` (펼치기)
> ```java
> private void touchAuditor(Auditor<?> auditor, AuditableBeanWrapper<?> wrapper, boolean isNew) {
>     if (!auditor.isPresent()) {
>         return;                                             // 지우지 않고 그냥 돌아감
>     }
>     if (isNew) {
>         wrapper.setCreatedBy(auditor.getValue());
>     }
>     if (!isNew || modifyOnCreation) {
>         wrapper.setLastModifiedBy(auditor.getValue());
>     }
> }
> ```
> 5.1에서 "시각은 새것, 사람은 옛것"이 된 이유예요. `modifyOnCreation`은 `@EnableJpaAuditing(modifyOnCreate = false)`로 끌 수 있어요. 끄면 처음 저장할 때 수정일이 `null`이라 "한 번도 안 고침"을 구분할 수 있어요.
>
> 📁 `org/springframework/data/auditing/AuditingHandlerSupport.java`

> [!info]- 🔬 소스 코드로 확인 3 — 이벤트를 꺼내는 메서드의 조건: `EventPublishingRepositoryProxyPostProcessor` (펼치기)
> ```java
> public @Nullable Object invoke(MethodInvocation invocation) throws Throwable {
>     Object result = invocation.proceed();                            // 저장 먼저
>     if (!isEventPublishingMethod(invocation.getMethod())) {
>         return result;
>     }
>     Iterable<?> arguments = asIterable(invocation.getArguments()[0], invocation.getMethod());
>     eventMethod.publishEventsFrom(arguments, publisher);              // 넘겨받은 인자에서 이벤트를 꺼냄
>     return result;
> }
>
> private static boolean isEventPublishingMethod(Method method) {
>     return method.getParameterCount() == 1
>             && (isSaveMethod(method.getName()) || isDeleteMethod(method.getName()));   // save… / delete, deleteAll, …
> }
> ```
> - 이름이 `save`로 시작하고 파라미터가 하나인 메서드면 돼요. `deleteById`는 목록에 없어요.
> - 이벤트는 **반환값이 아니라 인자**에서 꺼내요. `merge`가 일어나는 `save`라면 두 객체가 다르다는 점을 기억해요.
> - 이 기능은 `@DomainEvents`가 붙은 메서드가 있는 엔티티에만 걸려요. `AbstractAggregateRoot`를 상속하기 싫으면 `@DomainEvents`와 `@AfterDomainEventPublication`을 직접 붙여도 돼요.
>
> 📁 `org/springframework/data/repository/core/support/EventPublishingRepositoryProxyPostProcessor.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Spring Data JPA 초기 | `Auditable` 인터페이스, XML 설정 | 엔티티가 인터페이스를 구현해야 했음 |
> | Spring Data 1.5 무렵 | `@CreatedDate` 등 애노테이션, `@EnableJpaAuditing` | 엔티티가 가벼워짐 |
> | Spring Data Ingalls (2017) | `@DomainEvents`, `AbstractAggregateRoot` | DDD의 도메인 이벤트를 리포지토리에서 지원 |
> | Spring Data 4.x | 소스 전체에 null 안전성 표시(JSpecify) | 5.1의 `AuditorAware`는 여전히 `Optional`로 답함 |

- **왜 `save`에서 발행할까?** Spring Data는 JPA만을 위한 것이 아니에요. MongoDB나 JDBC에는 변경 감지가 없어서 **저장 = `save` 호출**이에요. 모든 저장소에서 똑같이 동작하는 지점이 `save`뿐이었어요. JPA 사용자에게만 함정처럼 느껴지는 이유예요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - Auditing = JPA 리스너. 설정 두 개(`@EnableJpaAuditing`, `@EntityListeners`)가 다 있어야 해요.
> - 벌크 수정은 기록 안 됨, 바뀐 게 없으면 안 찍힘, 모르는 사용자는 **안 비움**.
> - `created*` = `updatable = false`.
> - 도메인 이벤트 = `save`·`delete` 프록시가 꺼내서 발행. 변경 감지만으로는 안 나가요.
> - 기본은 같은 트랜잭션. 실패하면 함께 롤백.
> - 새 엔티티는 ID가 아직 `null`.
> - 🔑 **한 문장 암기**: "**기록은 문에서, 이벤트는 창구에서.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[03-03_애플리케이션_이벤트|03-03 이벤트]], [[08-11_트랜잭션_이벤트와_동기화|08-11 트랜잭션 이벤트]], [[09-04_엔티티_생명주기와_플러시|09-04 엔티티 생명주기]]
- 이 장을 기반으로 하는 개념: [[19-02_DDD와_스프링|19-02 도메인 주도 설계]] → [[19-04_Spring_Modulith|19-04 Spring Modulith]] → [[08-13_분산_트랜잭션_개념|08-13 Outbox]]

---

## 11. 🏋️ 연습 문제

**문제 1. (결과 예측)** 아래 코드가 끝나면 리스너는 몇 번 불릴까요?

```java
@Transactional
public void run() {
    Order a = orderRepository.save(Order.place(100));     // OrderPlaced 등록
    a.cancel();                                           // OrderCancelled 등록
    Order b = orderRepository.findById(2L).orElseThrow();
    b.cancel();
    orderRepository.save(b);
}
```

> [!success]- 정답과 해설
> **두 번**이에요. `a`의 `OrderPlaced`는 첫 `save`에서 나가고 목록이 비워져요. 그 뒤에 담긴 `a`의 `OrderCancelled`는 `save`를 다시 안 불러서 사라져요. `b`의 `OrderCancelled`는 나가요. DB에는 `a`도 취소로 저장되니, **데이터와 이벤트가 어긋난** 상태예요.

**문제 2. (버그 찾기)** 밤마다 도는 배치가 상품 가격을 고쳐요. 그런데 화면에는 "마지막 수정: 김직원"으로 나와요. 김직원은 억울해요. 왜일까요?

> [!success]- 정답과 해설
> 배치에는 로그인한 사용자가 없어서 `AuditorAware`가 `Optional.empty()`를 돌려줬어요. Spring Data는 이때 수정자를 비우지 않고 그냥 두니, 며칠 전 마지막으로 고친 김직원의 이름이 남았어요. 사용자가 없으면 `"system"`이나 배치 이름을 돌려주게 고쳐요. 배치를 시작할 때 이름을 담은 인증 객체를 넣어 두는 방법도 있어요.

**문제 3. (설계 선택)** 결제가 끝나면 ① 주문 상태 변경 ② 포인트 적립 ③ 영수증 메일 ④ 외부 정산 시스템 통보가 필요해요. 각각 어떤 방식으로 이을까요?

> [!success]- 정답과 해설
> ① 같은 트랜잭션에서 직접. ② 틀어지면 안 되고 같은 DB라면 `@EventListener`로 **함께 커밋**. ③ 실패해도 결제는 남아야 하니 `@TransactionalEventListener` + `@Async`, 가끔 못 보내도 다시 보낼 버튼이 있으면 충분해요. ④ **절대 잃으면 안 되니** 메모리의 이벤트로는 부족해요. 같은 트랜잭션에서 Outbox 테이블에 적고 별도 프로세스가 보내며 재시도해요. 판단 기준은 "실패하면 되돌릴까"와 "잃어버려도 될까" 두 가지예요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring Data JPA의 Auditing은 어떻게 동작하나요?
> JPA의 엔티티 리스너를 이용합니다. `AuditingEntityListener`가 `@PrePersist`와 `@PreUpdate` 시점에 호출되어 생성일, 수정일, 생성자, 수정자를 채웁니다. 사용자는 `AuditorAware` 빈에서 얻습니다. 영속성 컨텍스트를 거치는 변경에만 적용되므로 벌크 수정 쿼리에서는 동작하지 않아 수정일을 직접 지정해야 합니다.
> ↳ **꼬리 질문**: `createdAt`에 `updatable = false`를 붙이는 이유는요? → 준영속 객체를 merge할 때 생성일이 null로 덮이는 것을 막기 위해서입니다.

> [!question]- Q. `@DomainEvents`로 등록한 이벤트는 언제 발행되나요?
> 리포지토리의 `save`나 `delete` 계열 메서드가 실행된 직후 프록시가 엔티티에서 이벤트를 꺼내 발행합니다. 아직 트랜잭션은 커밋되지 않은 상태입니다. 변경 감지만으로 수정하고 `save`를 호출하지 않으면 데이터는 저장되지만 이벤트는 발행되지 않습니다.
> ↳ **꼬리 질문**: 커밋된 뒤에 처리하려면요? → `@TransactionalEventListener`를 사용합니다. 다만 커밋 직후 장애가 나면 유실될 수 있으므로 중요한 이벤트는 Outbox 패턴을 사용합니다.

> [!question]- Q. 도메인 이벤트를 사용하면 무엇이 좋아지나요?
> 주문 서비스가 재고, 포인트, 알림 서비스를 직접 알 필요가 없어 결합도가 낮아집니다. 새 후속 작업이 생겨도 리스너만 추가하면 됩니다. 반면 흐름이 코드에서 바로 보이지 않고, 실패 처리와 순서를 신중히 설계해야 하므로 반드시 함께 성공해야 하는 핵심 로직은 직접 호출하는 편이 나을 수 있습니다.

---

## ✅ 셀프 체크

- [ ] Auditing에 필요한 설정 두 가지를 말할 수 있다
- [ ] Auditing이 안 되는 경우와 사용자가 없을 때의 동작을 설명할 수 있다
- [ ] 어떤 호출이 도메인 이벤트를 발행하는지 구분할 수 있다
- [ ] `@EventListener`와 `@TransactionalEventListener`를 상황에 맞게 고를 수 있다
- [ ] 이벤트에 `null` ID가 들어가는 문제를 고칠 수 있다

## 📚 참고 자료

- 소스 대조: `spring-data-jpa` 4.2.1 — `domain/support/AuditingEntityListener`, `repository/config/EnableJpaAuditing` · `spring-data-commons` 4.2.1 — `auditing/AuditingHandlerSupport`, `domain/AbstractAggregateRoot`, `repository/core/support/EventPublishingRepositoryProxyPostProcessor`
- 실행 확인: `Ch106`(생성·수정·벌크·사용자 없음·merge·`Persistable`, 이벤트가 나가는 호출과 순서, 리스너 실패) — Boot 4.2.1 · H2. 실험의 `AuditorAware`는 시큐리티 대신 `ThreadLocal`로 만들었고, 5.1의 시큐리티 연결 코드와 5.7, 함정 2·3은 실행하지 않았어요

---

⬅️ 이전: [[10-05_동적_쿼리_Specification|10-05 동적 쿼리]] · 🗺 [[10-00_Spring_Data_개요|파트 지도]] · ➡️ 다음: [[10-07_커스텀_리포지토리|10-07 커스텀 리포지토리와 Fragment]]
