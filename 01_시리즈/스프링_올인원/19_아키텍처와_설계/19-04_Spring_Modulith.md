---
id: "19-04"
title: "Spring Modulith: 모듈러 모놀리스"
part: "19 아키텍처와 설계"
track: "아키텍처"
type: chapter
level: 심화
status: 완료
animation: 완료
star: false
verified: 2026-12-23
versions: "Spring Modulith 2.2 · Spring Boot 4.2 (예제는 Modulith 2.2.0 · Boot 4.2.1 · H2에서 실행 확인)"
tags: [spring, spring/architecture]
---

# 19-04. Spring Modulith: 모듈러 모놀리스 🎬

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: MSA로 가기 전, 하나의 앱 안에서 모듈 경계를 지키려면?
>
> 이 장을 마치면,
> - 패키지만으로 모듈을 만들고, 경계를 어기면 **테스트가 실패하게** 할 수 있어요
> - 모듈끼리 이벤트로 이야기하게 하고, 실패한 이벤트를 **다시 보낼** 수 있어요
> - 모듈 하나만 띄워 시험할 수 있어요
> - 이벤트가 조용히 사라지는 다섯 가지 길을 막을 수 있어요
>
> ⏱ 50분 · 난이도 🔴 심화 · 선수 지식: [[19-01_계층형_아키텍처와_패키지_구조|19-01 계층형 아키텍처]], [[10-06_Auditing과_도메인_이벤트|10-06 도메인 이벤트]], [[11-10_아키텍처_테스트|11-10 아키텍처 테스트]] · 📌 기준 Spring Modulith 2.2 (확인 2026-12-23)

> **한 줄 요약**: 배포는 하나, 안은 여럿. 모듈은 서로의 **안쪽을 모르고**, 할 말은 **이벤트**로 남겨요. 어기면 빌드가 실패해요.

🗺 **지금 어디쯤?** `아키텍처` › `19 아키텍처와 설계` › **Spring Modulith** — [[19-03_헥사고날_클린_아키텍처|19-03]]은 한 기능의 안과 밖을 나눴어요. 이번엔 **기능과 기능** 사이예요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 | 카페로 치면 |
|---|---|---|
| **모놀리스** | 배포 단위가 하나인 앱 | 한 건물 |
| **모듈러 모놀리스** | 한 앱이지만 안이 기능별로 나뉜 것 | 한 건물, 칸막이가 있는 부서들 |
| **애플리케이션 모듈** | 메인 패키지 바로 아래의 패키지 하나 | 부서 하나 |
| **공개 API** | 모듈의 맨 위 패키지에 있는 `public` 타입 | 부서 창구 |
| **내부** | 그 아래 패키지들 | 직원 전용 |
| **발행 기록장** | 어떤 이벤트를 누구에게 보냈는지 적은 표 | 전달 대장 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

처음엔 깔끔했어요. 2년 뒤 `OrderService`를 열어 보니 생성자에 이런 게 있어요.

```java
OrderService(OrderRepository o, InventoryRepository i, CouponRepository c, PointService p,
             AlarmSender a, SettlementRepository s, CustomerRepository u, …)
```

주문이 재고의 **표를 직접** 고치고, 정산은 주문의 엔티티를 가져다 써요. 재고 표에 열을 하나 더하면 주문과 정산이 깨져요. "이럴 바엔 MSA로 쪼개자"는 말이 나와요. 하지만 엉킨 채로 쪼개면 **네트워크 너머로** 엉켜요.

**해결 아이디어**: 먼저 한 앱 안에서 경계를 지켜 보자. 경계가 맞는지 확인하는 비용이 배포를 나누는 것보다 훨씬 싸요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 주문팀과 재고팀이 한 건물에 있어요. 재고팀이 급하다고 주문팀 서랍을 열어 보기 시작하면, 주문팀은 서랍 정리도 마음대로 못 해요. 그래서 **서랍 대신 창구**만 쓰기로 해요. 주문이 끝나면 전달 대장에 "주문 37 완료 → 재고팀"이라고 적고 자기 일로 돌아가요. 재고팀은 받아서 처리하고 도장을 찍어요. 도장이 없는 줄은 나중에 다시 전해요.
>
> **비유와 실제가 다른 점**: 사람은 도장 없는 줄을 보면 알아서 챙기지만, 여기서는 **누가 언제 다시 볼지**를 설정하지 않으면 아무도 보지 않아요(함정 1).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 그림으로 보기

![[19-04-modulith.svg]]

1. 재고가 주문의 안쪽 클래스를 직접 쓰면 `verify()` 테스트가 실패해요.
2. 대신 주문이 "주문 끝났어요"라는 이벤트를 내보내요.
3. 누구에게 무엇을 보낼지 기록장에 적고, 주문과 **같은 트랜잭션으로** 커밋해요.
4. 커밋 뒤에 다른 스레드가 재고를 줄이고, 기록을 완료로 바꿔요.
5. 재고가 실패해도 주문은 무사해요. 기록이 실패로 남아요.
6. 고친 뒤 다시 보내면 이어져요.

### 4.2 모듈의 규칙은 패키지예요

```text
cafe/
├── CafeApplication.java
├── order/                      ← 모듈 "order"
│   ├── Ordering.java           ← 공개 (밖에서 써도 됨)
│   ├── OrderCompleted.java     ← 공개 이벤트
│   └── internal/               ← 내부 (public이어도 밖에서 쓰면 위반)
│       └── OrderRow.java, OrderRepository.java
├── inventory/                  ← 모듈 "inventory"
└── alarm/                      ← 모듈 "alarm"
```

자바의 `public`은 패키지를 넘으면 **모두에게** 열려요. `internal` 패키지의 `public` 클래스를 옆 모듈이 써도 컴파일러는 말리지 않아요. 그 빈틈을 Modulith가 메워요.

### 4.3 부르기와 알리기

| | 직접 부르기 | 이벤트로 알리기 |
|---|---|---|
| 누가 누구를 아나 | 주문이 재고를 | 재고가 주문의 **이벤트**를 |
| 재고가 느리면 | 주문도 느려짐 | 영향 없음 |
| 재고가 실패하면 | 주문도 취소됨 | 주문은 성공, 나중에 다시 |
| 바로 답이 필요하면 | ✅ | ❌ |

"재고가 없으면 주문을 받으면 안 된다"처럼 **답이 필요한** 일은 직접 불러야 해요. "주문이 끝났으니 통계를 고쳐 줘"는 알리면 돼요. 모두 이벤트로 바꾸는 게 목표가 아니에요.

### 4.4 이벤트의 일생

```mermaid
stateDiagram-v2
    [*] --> PUBLISHED: 주문과 함께 커밋
    PUBLISHED --> PROCESSING: 리스너 시작
    PROCESSING --> COMPLETED: 성공
    PROCESSING --> FAILED: 예외
    FAILED --> RESUBMITTED: 다시 보내기
    RESUBMITTED --> PROCESSING
    PROCESSING --> ABANDONED: 포기 정책 (2.2)
```

이 상태들은 2.0에서 생겼어요. 그전에는 "끝났나, 안 끝났나"만 있어서, **처리 중인 것**과 **실패한 것**을 구별하지 못했어요.

---

## 5. 🟡 코드로 보기

### 5.1 의존성과 검증 (실행 확인)

```groovy
implementation 'org.springframework.modulith:spring-modulith-starter-core'
implementation 'org.springframework.modulith:spring-modulith-starter-jpa'       // 기록장을 JPA로
testImplementation 'org.springframework.modulith:spring-modulith-starter-test'
```

```java
class ModularityTest {
    @Test
    void 모듈_경계를_지킨다() {
        ApplicationModules.of(CafeApplication.class).verify();
    }
}
```

재고가 `cafe.order.internal.OrderRow`를 쓰고, 주문은 재고를 직접 부르게 해 봤어요. **두 가지가** 걸렸어요.

```text
- Cycle detected: Slice inventory -> Slice order -> Slice inventory
- Module 'inventory' depends on non-exposed type cafe.order.internal.OrderRow within module 'order'!
```

### 5.2 알리는 쪽과 듣는 쪽 (실행 확인)

```java
// order 모듈
public record OrderCompleted(long orderId, String menu, int cups) { }

@Service
public class Ordering {
    @Transactional                                                      // 꼭 필요하다 (함정 2)
    public void complete(long orderId, String menu, int cups) {
        orders.save(new OrderRow(orderId, menu, cups));
        events.publishEvent(new OrderCompleted(orderId, menu, cups));   // ApplicationEventPublisher
    }
}

// inventory 모듈
@Service
public class Inventory {
    @ApplicationModuleListener(id = "inventory.order-completed")        // 이름을 붙인다 (함정 3)
    void on(OrderCompleted event) { beans.use(20 * event.cups()); }
}
```

`@ApplicationModuleListener`는 애노테이션 셋을 합친 거예요: `@Async` + `@Transactional(REQUIRES_NEW)` + `@TransactionalEventListener`. **커밋된 뒤, 다른 스레드에서, 새 트랜잭션으로** 실행돼요.

리스너가 0.3초 걸리게 하고 불렀더니 주문은 **8ms**에 끝났어요. 재고는 `task-3` 스레드가 나중에 줄였고요. 리스너가 예외를 던지게 해도 주문은 저장됐어요.

```text
주문 직후    Inventory.on(OrderCompleted)  PROCESSING  시도 1
실패 뒤      Inventory.on(OrderCompleted)  FAILED      시도 1
다시 보냄    Inventory.on(OrderCompleted)  FAILED      시도 2      ← 아직 고장
고친 뒤      Inventory.on(OrderCompleted)  COMPLETED   시도 3
```

### 5.3 다시 보내기 (실행 확인)

실패한 줄은 **저절로 다시 시도되지 않아요**. 다시 보내는 일은 우리가 걸어 둬야 해요.

```java
@Component
class EventRetry {
    private final FailedEventPublications failed;

    @Scheduled(fixedDelay = 60_000)
    void retry() {
        failed.resubmit(ResubmissionOptions.defaults()
                .withMinAge(Duration.ofSeconds(30))
                .withBatchSize(100));
    }
}
```

```yaml
spring:
  modulith:
    events:
      staleness:
        processing: 10m            # 이보다 오래 "처리 중"이면 실패로 바꾼다. 기본은 꺼짐!
        published: 10m
        resubmitted: 10m
```

두 번째 설정이 왜 필요한지는 함정 1에서 봐요. 서버가 여러 대라면 `retry()`에 ShedLock을 걸어요([[18-08_배치_운영|18-08]]).

### 5.4 모듈 하나만 시험하기 (실행 확인)

```java
@ApplicationModuleTest                       // 이 테스트가 있는 패키지의 모듈만 띄운다
class InventoryModuleTest {
    @Autowired Inventory inventory;

    @Test
    void 주문이_끝나면_원두가_줄어든다(Scenario scenario) {
        int before = inventory.left();
        scenario.publish(new OrderCompleted(1L, "라떼", 2))
                .andWaitForStateChange(inventory::left, left -> left < before)
                .andVerify(left -> assertThat(left).isEqualTo(before - 40));
    }

    @Test
    void 원두가_적으면_알린다(Scenario scenario) {
        scenario.publish(new OrderCompleted(2L, "모카", 8))
                .andWaitForEventOfType(BeansLow.class)
                .toArriveAndVerify(e -> assertThat(e.left()).isLessThan(900));
    }
}
```

주문 모듈 테스트에서 재고 빈을 찾아보니 **없었어요**. 정말 자기 모듈만 떴어요. 다른 모듈의 빈이 꼭 필요하면 `@MockitoBean`으로 대신하고, 그게 셋을 넘으면 경계를 의심해요.

`Scenario`는 커밋·비동기·기다리기를 대신해 줘요. `Thread.sleep`이 필요 없어요. 기다린 이벤트가 오지 않으면 `ConditionTimeoutException`이에요.

### 5.5 문서가 코드에서 나온다 (실행 확인)

```java
new Documenter(ApplicationModules.of(CafeApplication.class)).writeDocumentation();
```

모듈 관계도(C4, PlantUML)와 모듈마다 한 장짜리 표(캔버스)가 만들어졌어요. 세 모듈에 파일 여덟 개였어요. 화살표에는 관계의 종류까지 적혀 있어요.

```text
Rel(Inventory, Order, "listens to")
Rel(Alarm, Inventory, "listens to")
```

> [!example] 🧪 직접 해보기
> 1. 지금 프로젝트에 `ApplicationModules.of(…).forEach(System.out::println)`만 실행해 보세요. 내 앱의 모듈이 몇 개로 보이나요?
> 2. `verify()`를 돌려 위반 수를 세고, 순환부터 하나 끊어 보세요
> 3. 리스너에서 예외를 던지고 `event_publication` 표를 들여다보세요

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Modulith는 MSA로 가는 중간 단계다"
> ✅ 도착지일 수도 있어요. 팀이 하나이고 부하가 고르다면 배포를 나눌 이유가 없어요. 나중에 떼게 되더라도, 경계가 이미 있으니 훨씬 쉬워요.

> [!failure] ❌ 오해 2: "이벤트로 바꾸면 결합이 사라진다"
> ✅ 방향이 바뀔 뿐이에요. 재고는 `OrderCompleted`의 필드를 알아요. 필드를 바꾸면 재고가 깨져요. 그리고 **기록장에 남은 옛 JSON도** 깨져요.

> [!failure] ❌ 오해 3: "기록장이 있으니 자동으로 재시도된다"
> ✅ 기록만 해 줘요. 다시 보내는 건 5.3처럼 우리가 걸어야 해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 배포할 때마다 이벤트가 몇 개씩 사라진다
> **증상**: 재시작 뒤 재고가 조금씩 안 맞아요. 실패 목록은 비어 있어요.
> **원인**: 리스너가 도는 중에 서버가 죽으면 상태가 `PROCESSING`인 채 남아요. 실패가 아니니 `FailedEventPublications`에도 안 잡혀요. 실행 중에 JVM을 강제로 죽이고 다시 띄워 봤어요.
>
> | 설정 | 재시작 뒤 |
> |---|---|
> | 기본 | `PROCESSING` 그대로, 다시 보내기를 불러도 **그대로** ❌ |
> | `staleness.processing` 켬 | `FAILED`로 바뀜 → 다시 보내니 `COMPLETED` ✅ |
> | `republish-outstanding-events-on-restart=true` | 뜨자마자 `COMPLETED` ✅ |
>
> **해결**: `staleness`를 켜요. `republish-…-on-restart`는 간단하지만 문서가 **서버 여러 대에서는 권하지 않아요**. 옆 서버가 처리 중인 것까지 다시 보내거든요. 어느 쪽이든 같은 이벤트가 두 번 올 수 있으니 리스너는 멱등하게 만들어요([[17-09_신뢰성_패턴_아웃박스|17-09]]).

> [!warning] ⚠️ 함정 2: 이벤트를 발행했는데 기록장에도 없다
> **증상**: 주문은 저장됐는데 재고가 그대로예요. 예외도, 기록도 없어요.
> **원인**: 발행한 메서드에 `@Transactional`이 없어요. 커밋을 기다리는 리스너인데 기다릴 트랜잭션이 없으니 **부르지 않고 지나가요**. `@Transactional`을 떼고 실행하니 주문은 늘고 기록 수는 그대로였어요.
> **해결**: 발행하는 곳을 트랜잭션 안에 둬요. 5.4의 `Scenario`로 "이벤트가 나간다"를 테스트해 두면 잡혀요. 단, `scenario.stimulate(…)`는 **스스로 트랜잭션을 열어 주기** 때문에 이 실수를 가려요. 이것만은 `@SpringBootTest`에서 직접 불러 확인해요.

> [!warning] ⚠️ 함정 3: 메서드 이름을 바꾸고 배포했더니 밀린 이벤트가 영영 실패한다
> **증상**: 다시 보내기를 하면 시도 횟수만 늘고 리스너는 불리지 않아요. 로그도 없어요.
> **원인**: 기록장에는 받는 사람이 `cafe.inventory.Inventory.on(cafe.order.OrderCompleted)`처럼 **메서드 서명으로** 적혀요. 이름을 바꾸면 그 사람은 없는 사람이 돼요. 실행하니 `FAILED 시도 1 → FAILED 시도 2`로 숫자만 올랐어요.
> **해결**: 처음부터 `id`를 붙여요. 기록장에 `inventory.order-completed`로 적히는 걸 확인했어요. 이벤트 클래스의 이름과 패키지도 함부로 바꾸지 않아요.

> [!warning] ⚠️ 함정 4: 세 번 실패하면 포기하게 했더니 흔적도 없이 사라졌다
> **증상**: `abandon-after-attempts: 3`을 켰는데 `ABANDONED` 줄이 하나도 없어요.
> **원인**: `completion-mode: delete`를 함께 썼어요. 이 설정은 끝난 줄뿐 아니라 **포기한 줄도** 지워요. 실행하니 표가 텅 비었어요. 기본인 `update`에서는 `ABANDONED`로 남았고요.
> **해결**: 포기 정책을 쓴다면 `update`나 `archive`를 써요. 그리고 `AbandonedEventPublications`로 하루에 한 번은 들여다봐요. 참고로 3으로 두었더니 세 번째가 아니라 **네 번째** 실패에서 포기했어요.

> [!warning] ⚠️ 함정 5: 테스트가 따로 돌리면 통과, 함께 돌리면 실패
> **증상**: 원두가 960이어야 하는데 800이에요.
> **원인**: `Scenario`는 진짜로 커밋해요. 문서도 "상태 변화는 **절대** 롤백되지 않는다"고 적어요. 이 장의 첫 테스트도 `960`을 박아 뒀다가 다른 테스트와 섞여 실패했어요.
> **해결**: 5.4처럼 **이전 값과의 차이**로 확인하거나, `andCleanup(…)`으로 치워요.

**베스트 프랙티스**

- 오래된 앱에 들일 때는 `@ApplicationModule(type = Type.OPEN)`으로 열어 두고 하나씩 닫아요
- `@ApplicationModule(allowedDependencies = "order")`로 "이 모듈은 주문만 알아도 된다"를 적어요
- 이벤트에는 엔티티가 아니라 값을 담아요. JSON으로 저장된다는 걸 잊지 마세요
- 완료된 줄은 쌓여요. `CompletedEventPublications.deletePublicationsOlderThan(…)`을 걸거나 `completion-mode`를 골라요

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 기록은 어떻게 주문과 함께 커밋되나 (펼치기)
> 스프링은 이벤트를 `ApplicationEventMulticaster`로 나눠 줘요. Modulith는 이걸 자기 것으로 바꿔 끼워요. 이벤트가 발행되면 **커밋 뒤에 들을 리스너**를 먼저 찾아, 리스너마다 한 줄씩 지금 트랜잭션 안에서 `event_publication`에 넣어요. 그다음 원래대로 나눠 줘요.
>
> 리스너 쪽에는 어드바이스가 하나 더 감싸져서, 시작하면 `PROCESSING`, 성공하면 `COMPLETED`, 예외면 `FAILED`로 바꿔요. 그래서 이벤트 하나에 리스너가 셋이면 **줄도 셋**이고, 하나만 실패하면 하나만 다시 보내요. [[17-09_신뢰성_패턴_아웃박스|17-09]]에서 손으로 만든 아웃박스와 같은 생각이에요.

> [!info]- 🔬 소스 코드로 확인 2 — `verify()`를 두 번 부르면 (펼치기)
> ```java
> // ApplicationModules
> public ApplicationModules verify(VerificationOptions options) {
>     if (verified) { return this; }
>     Violations violations = detectViolations(options);
>     this.verified = true;
>     violations.throwIfPresent();
>     return this;
> }
> ```
>
> 실패한 뒤에도 `verified`가 `true`예요. 게다가 `ApplicationModules.of(…)`는 결과를 기억해 둬요. 그래서 같은 JVM에서 **두 번째 `verify()`는 위반이 있어도 통과해요**. 이 장을 준비하며 실제로 속았어요. 한 번 실패를 확인한 뒤 앱을 띄웠더니 "검증 성공"이라는 로그가 나왔거든요. 매번 확인하려면 `detectViolations().throwIfPresent()`를 써요.

> [!info]- 🔬 소스 코드로 확인 3 — 앱이 뜰 때 검증하기 (펼치기)
> 2.0부터 `spring-modulith-runtime`을 넣고 `spring.modulith.runtime.verification-enabled=true`로 두면, 위반이 있을 때 서버가 뜨지 않아요. 실행하니 `CompletionException: … Violations: - Cycle detected`로 멈췄어요. 테스트를 건너뛴 배포를 막는 마지막 문이지만, 보통은 테스트로 충분해요. ArchUnit이 실행 클래스패스에 필요하고 뜨는 시간이 늘어나요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 흐름
> | 버전 | 바뀐 것 | 우리에게 |
> |---|---|---|
> | **Modulith 1.0** (2023-08) | 검증, 이벤트 기록장, `Scenario`, 문서화 | — |
> | **1.3** | 중첩 모듈, `completion-mode` | 끝난 줄을 지우거나 옮기기 |
> | **2.0** | 이벤트 상태(`PROCESSING`·`FAILED` …), 오래된 것 감시, 시작 시 검증 | 1.x의 표에는 **열을 더해야** 해요 |
> | **2.1** | Namastack Outbox·JobRunr로 바깥 발행 | 본격 아웃박스는 전문 도구에 |
> | **2.2** | `ABANDONED` 상태와 `AbandonPolicy` | 가망 없는 이벤트 그만두기 |

> [!quote] 📜 설계 이야기
> 기본 규칙이 "메인 패키지 바로 아래가 모듈"이라는 건 의견이 강한 선택이에요. 애노테이션도 설정도 없이 **폴더만으로** 시작하게 하려는 거예요. 문서도 "스프링 부트가 기술 구성에 의견을 갖듯, Modulith는 기능 구성에 의견을 갖는다"고 소개해요.
>
> 바깥으로 이벤트를 보내는 기능에 대해서는 문서가 스스로 "실용적이고 단순하지만 본격적인 아웃박스에 기대할 중요한 기능이 빠져 있다"고 적어 두었어요. **앱 안의 전달**이 본업이라는 뜻이에요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 메인 패키지 바로 아래가 모듈, 그 아래 패키지는 모두 내부예요.
> - 답이 필요하면 부르고, 아니면 알려요.
> - 이벤트는 주문과 함께 기록되지만, 다시 보내는 건 우리 몫이에요.
> - `staleness`를 켜고, 리스너에 `id`를 붙여요.
> - `Scenario`의 결과는 롤백되지 않아요.
> - 🔑 **한 문장 암기**: "**서랍 대신 창구, 부르기 대신 알리기.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[11-10_아키텍처_테스트|11-10 아키텍처 테스트]], [[17-09_신뢰성_패턴_아웃박스|17-09 아웃박스]], [[19-02_DDD와_스프링|19-02 DDD]]
- 이 장과 이어지는 개념: [[19-05_CQRS|19-05 CQRS]], [[20-01_모놀리스_vs_마이크로서비스|20-01 마이크로서비스]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** `OrderCompleted`를 `cafe.order.event` 패키지로 옮겼어요. 재고 모듈은 그대로 `import`만 고쳤어요. `verify()`는 통과할까요?

> [!success]- 정답과 해설
> **실패해요.** `order` 아래의 패키지는 이름과 상관없이 모두 내부예요. 공개하려면 그 패키지의 `package-info.java`에 `@NamedInterface("event")`를 붙여 창구를 하나 더 열어요. 상위 패키지로 되돌리는 게 더 간단하고요.

**문제 2. (설계)** 주문할 때 쿠폰을 검사하고, 끝나면 포인트를 쌓고, 사장님에게 알림을 보내요. 무엇을 부르고 무엇을 알릴까요?

> [!success]- 정답과 해설
> 쿠폰은 **불러요**. 못 쓰는 쿠폰이면 주문을 거절해야 하니 답이 필요해요. 포인트와 알림은 **알려요**. 잠깐 늦어도 되고, 실패했다고 주문을 취소할 일이 아니에요. 두 리스너는 각자 기록이 남으니 알림이 실패해도 포인트가 두 번 쌓이지 않아요.

**문제 3. (디버깅)** 주문 → 재고는 직접 부르고, 재고 → 주문은 이벤트로 바꿨어요. 순환을 끊었다고 생각했는데 `Cycle detected`가 그대로예요. 왜죠?

> [!success]- 정답과 해설
> 재고가 듣는 `OrderCompleted`가 **주문 모듈의 타입**이에요. 재고 → 주문 의존이 남아 있어요. 주문이 재고를 부르는 쪽까지 없애거나(재고가 이벤트를 듣고 스스로 줄이기), 주문이 필요한 것을 자기 인터페이스로 정의하고 재고가 구현하게 해 방향을 하나로 맞춰요([[19-03_헥사고날_클린_아키텍처|19-03]]).

---

## 12. 🎤 면접 질문

> [!question]- Q. 모듈러 모놀리스란 무엇이고 언제 선택하나요?
> 하나의 배포 단위 안에서 기능별 모듈의 경계를 강제하는 구조입니다. 분산 시스템의 운영 비용 없이 결합도를 낮출 수 있어, 팀 규모가 작거나 도메인 경계가 아직 확실하지 않을 때 적합합니다. 경계가 검증되면 필요한 모듈만 서비스로 분리하기도 쉽습니다.

> [!question]- Q. @ApplicationModuleListener는 어떻게 동작하나요?
> 비동기, 새 트랜잭션, 커밋 후 실행을 합친 애노테이션입니다. 이벤트를 발행한 트랜잭션이 커밋된 뒤 별도 스레드에서 실행되며, 발행 기록이 원래 트랜잭션과 함께 저장되므로 리스너가 실패해도 재전송할 수 있습니다.
> ↳ **꼬리 질문**: 자동으로 재시도되나요? → 아닙니다. 실패한 발행을 재전송하는 작업을 직접 구성해야 하고, 처리 중 종료된 이벤트를 위해 staleness 설정도 필요합니다.

> [!question]- Q. 모듈 경계는 어떻게 강제하나요?
> ApplicationModules.verify를 테스트로 실행합니다. 내부 ArchUnit 분석으로 모듈 간 순환과 다른 모듈의 내부 패키지 참조, 허용되지 않은 의존을 찾아 실패시킵니다.

> [!question]- Q. 모듈 간 통신을 모두 이벤트로 바꾸는 것이 좋은가요?
> 아닙니다. 결과가 즉시 필요한 검증은 직접 호출이 적합합니다. 이벤트는 후속 작업처럼 최종적 일관성이 허용되는 경우에 사용하며, 흐름을 추적하기 어려워지고 중복 수신을 처리해야 하는 비용이 있습니다.

---

## ✅ 셀프 체크

- [ ] 내 앱의 모듈 목록을 뽑아 봤다
- [ ] `verify()`가 CI에서 돈다
- [ ] 실패한 이벤트를 누가 언제 다시 보내는지 안다
- [ ] 리스너마다 `id`가 있다

## 📚 참고 자료

- [Fundamentals](https://docs.spring.io/spring-modulith/reference/fundamentals.html) · [Working with Application Events](https://docs.spring.io/spring-modulith/reference/events.html) · [Integration Testing](https://docs.spring.io/spring-modulith/reference/testing.html) · [Appendix: 설정 목록](https://docs.spring.io/spring-modulith/reference/appendix.html)
- 소스 대조: `spring-modulith` 2.2.0 — `ApplicationModules.verify`, `ApplicationModuleListener`, `ResubmissionProperties`, `SpringModulithRuntimeAutoConfiguration`
- 실행 확인: `b1`(위반 두 가지, 시작 시 검증), `g1`(비동기 리스너, 실패와 다시 보내기, 트랜잭션 없는 발행, 포기 정책과 완료 방식, 강제 종료 뒤 재시작 네 가지, 문서 생성), `g3`(리스너 `id`), `t1`(모듈 테스트와 `Scenario`)
- 5.3의 `@Scheduled` 작업은 같은 API를 직접 불러 확인했고, `@Externalized`로 바깥에 보내기는 [[17-09_신뢰성_패턴_아웃박스|17-09]]에서 실행했어요

---

⬅️ 이전: [[19-03_헥사고날_클린_아키텍처|19-03 헥사고날 · 클린 아키텍처를 스프링으로]] · 🗺 [[19-00_아키텍처와_설계_개요|파트 지도]] · ➡️ 다음: [[19-05_CQRS|19-05 CQRS와 읽기 모델]]
