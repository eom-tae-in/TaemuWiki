---
id: "17-06"
title: "Spring for Apache Pulsar"
part: "17 메시징과 이벤트 기반 아키텍처"
track: "메시징·배치"
type: chapter
level: 입문
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring for Apache Pulsar 2.0.8 (Spring 산하 마지막 버전) · Spring Boot 4.2 · Apache Pulsar 4.2 (예제는 Boot 4.2.1 · Pulsar 4.2.0 단독 서버에서 실행 확인)"
tags: [spring, spring/messaging]
---

# 17-06. Spring for Apache Pulsar

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: Pulsar는 Kafka와 무엇이 다를까?
>
> 이 장을 마치면,
> - Pulsar가 **저장과 전달을 나눈** 구조라는 것과 그 덕을 설명할 수 있어요
> - 구독 방식 네 가지를 보고 상황에 맞게 고를 수 있어요
> - `PulsarTemplate`과 `@PulsarListener`로 주고받을 수 있어요
> - 스프링의 Pulsar 지원이 **어디로 이사했는지** 알고 새 프로젝트를 시작할 수 있어요
>
> ⏱ 25분 · 난이도 🟢 입문 · 선수 지식: [[17-04_Kafka_기초|17-04 Kafka 기초]] · 📌 기준 Spring for Apache Pulsar 2.0.8 · Boot 4.2 (확인 2026-12-23)

> [!warning] 🚚 먼저 알아 두세요 — 이사했어요
> 2026년 11월, Spring for Apache Pulsar는 **Apache 재단의 Pulsar 프로젝트로** 옮겨 갔어요. 이제 이름은 "Apache Pulsar support for Spring"(`org.apache.pulsar:pulsar-spring`)이에요.
> - 스프링 쪽의 마지막 버전은 **2.0.8**이고, 더는 고쳐지지 않아요
> - Boot 4.2의 `spring-boot-starter-pulsar`는 **제거 예정**이고, 소스에 "4.4.0에서 제거"라고 적혀 있어요
> - 새 프로젝트는 확인한 날 기준 **3.0.0-M1**(시험 버전)까지 나왔어요
>
> 이 장의 예제는 지금 바로 쓸 수 있는 2.0.8로 실행했어요. 클래스 이름과 `spring.pulsar.*` 설정은 새 프로젝트에서도 그대로고, 패키지와 의존성만 바뀌어요(9장).

> **한 줄 요약**: Pulsar는 메시지를 **받아 주는 서버**와 **저장하는 서버**를 나눈 메시징 시스템이에요. 하나의 토픽을 큐처럼도, 카프카처럼도 읽을 수 있어요. 그 선택이 **구독 방식**이에요.

🗺 **지금 어디쯤?** `메시징·배치` › `17 메시징과 이벤트 기반 아키텍처` › **Pulsar** — RabbitMQ는 큐([[17-03_Spring_AMQP_RabbitMQ|17-03]]), 카프카는 기록([[17-04_Kafka_기초|17-04]])이었어요. Pulsar는 둘을 한 곳에서 하려고 해요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **브로커(broker)** | 메시지를 받고 나눠 주는 서버. **저장은 하지 않아요** |
| **BookKeeper · 부키(bookie)** | 메시지를 실제로 저장하는 별도의 서버들 |
| **구독(subscription)** | 토픽을 읽는 팀 하나. 카프카의 컨슈머 그룹에 해당해요 |
| **구독 방식(subscription type)** | 팀 안에서 메시지를 어떻게 나눌지 정하는 규칙 |
| **테넌트(tenant) · 네임스페이스** | 한 클러스터를 여러 조직이 나눠 쓰기 위한 두 겹의 구역 |
| **nack** | "처리 못 했으니 다시 주세요"라는 신호 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

카프카를 크게 쓰면 이런 부담이 생겨요.

- 브로커가 **저장까지** 해요. 서버를 늘려도 이미 쌓인 파티션을 옮겨야 부담이 나눠져요
- 회사에 팀이 많으면 팀마다 클러스터를 따로 세우게 돼요
- 작업 큐가 필요하면 RabbitMQ를 하나 더 운영해요

**해결 아이디어**: 전달하는 서버와 저장하는 서버를 나누자. 토픽 이름에 조직을 넣자. 큐로 읽을지 기록으로 읽을지는 **읽는 쪽이** 고르게 하자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 카프카 카페는 바리스타마다 **자기 창고**가 있어요. 새 바리스타가 오면 창고 짐을 나눠 옮겨야 해요.
>
> Pulsar 카페는 **공용 창고**(BookKeeper)가 따로 있어요. 바리스타(브로커)는 짐이 없으니 한 명이 쉬면 다른 사람이 바로 그 자리에 서요. 창고가 좁으면 창고만 늘려요.
>
> **비유와 실제가 다른 점**: 공용 창고도 공짜가 아니에요. 운영할 서버의 **종류가 늘어요**. 브로커, 부키, 그리고 메타데이터 저장소까지 돌봐야 해요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 저장과 전달을 나눈 구조

```mermaid
flowchart LR
    P["프로듀서"] --> B1["브로커 1<br/>상태 없음"]
    B1 --> C["컨슈머"]
    B2["브로커 2<br/>상태 없음"]
    subgraph BK["BookKeeper"]
        K1["부키 1"]
        K2["부키 2"]
        K3["부키 3"]
    end
    B1 --> K1 & K2 & K3
    B2 -.->|"브로커 1이 죽으면<br/>토픽을 이어받음"| BK
```

토픽 하나는 **장부 조각(ledger)** 여러 개로 나뉘어 부키들에 복제돼요. Pulsar 문서는 "브로커는 상태가 없고, 부키를 더하면 용량이 바로 늘어난다"고 설명해요.

### 4.2 토픽 이름에 조직이 들어가요

```text
persistent://cafe/seoul/orders
             ────  ───── ──────
             테넌트 네임스페이스 토픽
```

권한, 보관 기간, 사용량 제한을 네임스페이스마다 정해요. 짧게 `orders`라고 쓰면 `persistent://public/default/orders`예요. 토픽은 저절로 생기지만(개발용 기본 설정) **테넌트와 네임스페이스는 저절로 생기지 않아요.** 없는 테넌트로 보냈더니 `Namespace not found`가 났어요.

### 4.3 구독 방식 네 가지

메시지 12건(키 4종)을 보내고, 구독마다 받은 것을 세었어요. 모든 구독이 12건을 **따로따로** 받았고, 구독 **안에서** 나누는 법만 달랐어요.

| 방식 | 실험 결과 | 순서 | 닮은 것 |
|---|---|---|---|
| **Exclusive** (기본) | 한 명이 12건. 두 번째 컨슈머는 `Exclusive consumer is already connected` | 전체 | 파티션 1개에 컨슈머 1개 |
| **Failover** | 둘이 붙었지만 한 명이 12건, 나머지는 **대기** | 전체 | 카프카 컨슈머 그룹 |
| **Shared** | 둘이 6건씩 | 없음 | RabbitMQ 큐, 카프카 공유 그룹 |
| **Key_Shared** | **같은 키는 같은 컨슈머**에게 | 키마다 | 카프카의 키 + 파티션 |

카프카에서는 병렬 처리를 늘리려면 **토픽을 만들 때** 파티션을 정해야 했어요. Pulsar에서는 Shared와 Key_Shared로 **읽는 쪽에서** 컨슈머를 늘려요.

---

## 5. 🟡 코드로 보기

### 5.1 준비

```groovy
implementation 'org.springframework.boot:spring-boot-starter-pulsar'   // Boot 4.2까지. 9장의 이사 안내를 보세요
```

```yaml
spring:
  pulsar:
    client:
      service-url: pulsar://localhost:6650
```

### 5.2 보내고 받기 (실행 확인)

```java
public record OrderPlaced(long id, String drink) {}

@Service
class OrderEvents {
    private final PulsarTemplate<OrderPlaced> pulsar;
    OrderEvents(PulsarTemplate<OrderPlaced> pulsar) { this.pulsar = pulsar; }

    void placed(OrderPlaced event) {
        pulsar.send("orders", event);                      // 객체면 JSON 스키마를 알아서 골라요
    }
}
```

```java
@PulsarListener(topics = "orders", subscriptionName = "kitchen",
                subscriptionType = SubscriptionType.Key_Shared,
                schemaType = SchemaType.JSON, concurrency = "3")
void on(OrderPlaced event) { … }
```

카프카와 거의 같은 모양이에요. 프로젝트 설명에도 "Spring for Apache Kafka의 생각을 많이 빌렸다"고 적혀 있어요.

- `subscriptionType`을 안 적으면 **Exclusive**예요. 이때 `concurrency`를 2 이상으로 주면 앱이 뜨다가 멈춰요(8장)
- **스키마**를 브로커가 기억해요. 모양이 맞지 않는 메시지를 받는 쪽이 아니라 보내는 쪽에서 막을 수 있어요

### 5.3 키를 넣고, 나중에 보내기 (실행 확인)

```java
pulsar.newMessage(event)
      .withTopic("orders")
      .withMessageCustomizer(m -> m.key("order-" + event.id())
                                   .deliverAfter(10, TimeUnit.MINUTES))   // 10분 뒤에 배달
      .send();
```

예약 배달이 **기본 기능**이에요. 카프카에서 재시도 토픽까지 만들던 일([[17-05_Kafka_심화|17-05]])이 한 줄로 끝나요. 단, Shared와 Key_Shared 구독에서만 돼요.

3초 뒤로 예약했더니 **약 2.1초 만에** 도착했어요. 버그가 아니에요. 브로커 설정 `isDelayedDeliveryDeliverAtTimeStrict`의 기본값이 `false`라 최대 1초(`delayedDeliveryTickTimeMillis`)까지 **일찍** 줄 수 있어요. "10시 정각 전에는 절대 안 됨" 같은 규칙이면 받는 쪽에서 시각을 한 번 더 확인해요.

### 5.4 실패와 DLT (실행 확인)

```java
@Bean
DeadLetterPolicy deadLetterPolicy() {
    return DeadLetterPolicy.builder().maxRedeliverCount(3).deadLetterTopic("pay-dlt").build();
}
@Bean
RedeliveryBackoff nackBackoff() {
    return MultiplierRedeliveryBackoff.builder().minDelayMs(500).maxDelayMs(5000).multiplier(2).build();
}

@PulsarListener(topics = "pay", subscriptionName = "pay", subscriptionType = SubscriptionType.Shared,
                negativeAckRedeliveryBackoff = "nackBackoff", deadLetterPolicy = "deadLetterPolicy")
void pay(String order) { … }
```

```text
 119ms 받음 1
 121ms 받음 실패2
 236ms 받음 3              ← 실패한 메시지가 뒤를 막지 않아요
 761ms 받음 실패2
1780ms 받음 실패2
3810ms 받음 실패2          ← 처음 1번 + 다시 3번
7880ms DLT  실패2
```

리스너가 예외를 던지면 스프링이 그 메시지만 **nack**해요. 카프카처럼 책갈피 하나로 관리하는 게 아니라 **한 건씩** 확인하기 때문에 가능해요.

> [!example] 🧪 직접 해보기
> 도커로 서버를 띄워요: `docker run -p 6650:6650 -p 8080:8080 apachepulsar/pulsar:4.2.0 bin/pulsar standalone --advertised-address localhost`
> 1. 리스너 두 개를 Failover로 붙이고 일하던 쪽을 꺼 보세요
> 2. `pulsar-admin topics stats persistent://public/default/orders`로 구독마다 밀린 건수를 보세요

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Pulsar는 카프카보다 나중에 나온 상위 호환이다"
> ✅ 기능 목록은 더 길어요. 하지만 운영할 서버의 종류가 많고, 커넥터와 도구, 사람을 구하기가 카프카만큼 쉽지 않아요. 스프링 지원도 막 이사하는 중이에요.

> [!failure] ❌ 오해 2: "Key_Shared면 키별 순서가 저절로 지켜진다"
> ✅ **보내는 쪽 설정이 함께 필요해요.** 7장의 함정 1에서 순서가 깨지는 걸 직접 봐요.

> [!failure] ❌ 오해 3: "카프카처럼 며칠 전 메시지를 다시 읽을 수 있다"
> ✅ 기본 설정에서는 모든 구독이 확인한 메시지는 **지워질 대상**이에요. 다시 읽고 싶으면 네임스페이스에 보관(retention) 기간을 정해야 해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: Key_Shared인데 순서가 섞인다
> **증상**: 같은 주문의 이벤트를 두 컨슈머가 나눠 처리해서 "취소됨"이 먼저 반영돼요. 트래픽이 많을 때만 그래요.
> **원인**: 프로듀서는 비동기로 보낼 때 여러 메시지를 한 묶음으로 만들어요. 기본 묶음에는 **서로 다른 키가 섞이고**, 묶음은 통째로 한 컨슈머에게 가요. 키 40개를 다섯 번씩 보낸 결과예요.
>
> | 보내는 방법 | 두 컨슈머로 갈라진 키 | 키별 순서 |
> |---|---|---|
> | 하나씩 `send()` | 0개 | 유지 |
> | `sendAsync()`, 기본 묶음 | **23개** | **깨짐** |
> | `sendAsync()`, 키 기준 묶음 | 0개 | 유지 |
>
> **해결**: 같은 키끼리 묶게 해요. Pulsar 문서도 Key_Shared에는 "묶음을 끄거나 키 기준 묶음을 써야 한다"고 못 박아요.
>
> ```java
> .withProducerCustomizer(p -> p.batcherBuilder(BatcherBuilder.KEY_BASED))
> ```

> [!warning] ⚠️ 함정 2: 실패한 메시지가 1분마다 영원히 돌아온다
> **증상**: 로그에 같은 예외가 1분 간격으로 계속 찍혀요.
> **원인**: nack의 기본 재배달 간격이 **1분**이고, `DeadLetterPolicy`가 없으면 횟수에 끝이 없어요.
> **해결**: 5.4처럼 간격과 한도를 함께 정해요. DLT에는 알림을 걸어요.

> [!warning] ⚠️ 함정 3: 읽지 않는 구독이 디스크를 채운다
> **증상**: 저장 공간이 계속 늘어요.
> **원인**: Pulsar는 **모든 구독이** 확인할 때까지 메시지를 보관해요. 시험 삼아 만든 구독 하나가 방치되면 그 뒤로 쌓인 메시지를 하나도 지우지 못해요.
> **해결**: 안 쓰는 구독을 지우고, 네임스페이스에 밀린 양의 한도(backlog quota)나 유효 기간(TTL)을 정해요.

**언제 무엇을 고를까**

| 상황 | 추천 |
|---|---|
| 작업 큐, 복잡한 라우팅, 작은 팀 | RabbitMQ |
| 이벤트 기록, 스트림 처리, 넓은 생태계 | Kafka |
| 조직이 많은 큰 클러스터, 큐와 스트림을 한 곳에서, 지역 간 복제 | Pulsar |
| 이미 쓰는 것이 있고 불편하지 않음 | **그대로** 써요 |

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — Exclusive에서 concurrency를 늘리면 (펼치기)
> ```java
> // ConcurrentPulsarMessageListenerContainer.doStart()
> if (containerProperties.getSubscriptionType() == SubscriptionType.Exclusive && this.concurrency > 1) {
>     throw new IllegalStateException("concurrency > 1 is not allowed on Exclusive subscription type");
> }
> …
> for (int i = 0; i < this.concurrency; i++) {
>     DefaultPulsarMessageListenerContainer<T> container = constructContainer(containerProperties);
>     …
> }
> ```
>
> 카프카에서는 컨슈머가 남으면 조용히 놀았어요. 여기서는 시작할 때 실패해서 실수를 바로 알려 줘요. 구조는 카프카 때와 같아요. `concurrency`만큼 컨테이너를 만들고, 하나하나가 컨슈머 하나를 가져요.

> [!info]- 🔬 소스 코드로 확인 2 — 확인(ack) 방식은 셋 (펼치기)
> `AckMode`는 `BATCH`(기본), `RECORD`, `MANUAL`이에요. 카프카의 이름을 빌렸지만 뜻이 조금 달라요. 카프카의 커밋은 "여기까지 다"지만, Pulsar의 확인은 **메시지 하나하나**에 걸려요. 그래서 `MANUAL`이면 `Acknowledgement`의 `acknowledge()`와 `nack()`을 메시지마다 고를 수 있어요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 이사할 때 바꿀 것
> | 지금까지 | 새 이름 |
> |---|---|
> | `org.springframework.boot:spring-boot-starter-pulsar` | `org.apache.pulsar:pulsar-spring-boot-starter` |
> | `org.springframework.pulsar:spring-pulsar` | `org.apache.pulsar:pulsar-spring` |
> | 패키지 `org.springframework.pulsar` | `org.apache.pulsar.spring` |
> | 패키지 `org.springframework.boot.pulsar` | `org.apache.pulsar.spring.boot` |
> | `spring-cloud-stream-binder-pulsar` | `pulsar-spring-cloud-stream-binder` |
> | `spring.pulsar.*` 설정 | **그대로** |
>
> 옛 의존성은 지우고 새것으로 **바꿔요**. 둘을 함께 두면 자동 구성이 겹쳐요. 버전은 Boot가 더 관리해 주지 않으니 `pulsar-spring-bom`을 직접 가져오고, `pulsar.version`도 정해야 해요(Pulsar 5.0 클라이언트가 필요해요).

> [!quote] 📜 설계 이야기
> Pulsar는 Yahoo에서 메일, 금융, 광고 같은 여러 서비스가 메시징을 **함께 쓰려고** 만들었어요. 그래서 테넌트가 처음부터 토픽 이름에 들어 있어요. 구조가 문제를 그대로 닮은 예예요.
>
> 스프링이 손을 뗀 건 기술이 나빠서가 아니라 **누가 돌보느냐**의 문제예요. Pulsar를 가장 잘 아는 사람들 곁으로 옮긴 거죠. 비슷한 일이 Spring Cloud Contract에도 있었어요([[11-09_계약_테스트와_문서|11-09]]). 라이브러리를 고를 때는 기능과 함께 **관리하는 곳**도 봐요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 브로커는 전달, BookKeeper는 저장. 따로 늘려요.
> - 구독이 다르면 모두 받고, 구독 방식이 팀 안의 나누는 법을 정해요.
> - 한 건씩 확인하고 돌려보낼 수 있어요. 예약 배달도 기본이에요.
> - Key_Shared로 순서를 지키려면 **키 기준 묶음**을 켜요.
> - 스프링 지원은 Apache로 이사했어요. 새 이름은 `pulsar-spring`이에요.
> - 🔑 **한 문장 암기**: "**카프카는 토픽을 만들 때 정하고, Pulsar는 구독할 때 정한다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[17-03_Spring_AMQP_RabbitMQ|17-03 RabbitMQ]], [[17-04_Kafka_기초|17-04 Kafka 기초]]
- 이 장과 이어지는 개념: [[17-08_Spring_Cloud_Stream_Function|17-08 Spring Cloud Stream]], [[17-09_신뢰성_패턴_아웃박스|17-09 아웃박스와 멱등 컨슈머]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** 토픽 하나에 구독 A(Shared, 컨슈머 3명)와 구독 B(Failover, 컨슈머 2명)가 있어요. 메시지 30건을 보내면 각 구독과 컨슈머는 몇 건씩 받을까요?

> [!success]- 정답과 해설
> 두 구독 모두 30건을 받아요. A 안에서는 세 명이 대략 10건씩 나누고, B 안에서는 한 명이 30건을 다 받고 다른 한 명은 기다려요.

**문제 2. (설계)** 예약 주문을 픽업 10분 전에 주방에 알리고 싶어요. Pulsar로 하면 구독 방식과 보내는 코드를 어떻게 정할까요? 주의할 점은요?

> [!success]- 정답과 해설
> `deliverAt`이나 `deliverAfter`로 보내고 구독은 **Shared**(또는 Key_Shared)로 해요. 예약 배달은 이 둘에서만 돼요. 기본 설정에서는 최대 1초 일찍 올 수 있어요. 그리고 주문이 **취소될 수 있으니** 받는 쪽에서 주문 상태를 다시 확인해요.

**문제 3. (디버깅)** 개발 서버에서는 키별 순서가 늘 맞는데 부하 시험을 하면 깨져요. 구독은 Key_Shared예요. 어디부터 볼까요?

> [!success]- 정답과 해설
> 프로듀서의 묶음 설정이에요. 메시지가 드물면 묶음에 한 건만 들어가 문제가 없지만, 몰리면 서로 다른 키가 한 묶음에 섞여 한 컨슈머로 가요. `BatcherBuilder.KEY_BASED`로 바꾸거나 묶음을 꺼요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Pulsar와 Kafka의 가장 큰 구조적 차이는 무엇인가요?
> Pulsar는 메시지를 전달하는 브로커와 저장하는 BookKeeper를 분리합니다. 브로커에 상태가 없어 장애 시 다른 브로커가 바로 토픽을 이어받고, 저장 용량을 따로 늘릴 수 있습니다. 대신 운영해야 하는 구성 요소가 많습니다.

> [!question]- Q. Pulsar의 구독 방식을 설명해 주세요.
> Exclusive는 컨슈머 하나만 허용하고, Failover는 하나가 처리하고 나머지는 대기합니다. Shared는 메시지를 나누어 처리해 순서가 보장되지 않고, Key_Shared는 같은 키를 같은 컨슈머에게 전달해 키 단위로 순서를 유지합니다.
> ↳ **꼬리 질문**: Key_Shared에서 주의할 점은? → 프로듀서가 배치를 끄거나 키 기준 배치를 사용해야 합니다. 기본 배치에는 여러 키가 섞여 순서가 깨질 수 있습니다.

> [!question]- Q. 메시징 시스템을 선택할 때 무엇을 보나요?
> 필요한 전달 방식이 작업 큐인지 재생 가능한 기록인지, 순서와 처리량, 운영할 수 있는 인력과 생태계를 봅니다. 사용할 프레임워크의 지원 주체와 유지 보수 계획도 확인합니다.

---

## ✅ 셀프 체크

- [ ] 네 가지 구독 방식을 실험 결과와 함께 설명할 수 있다
- [ ] 브로커와 BookKeeper를 나눈 장점과 대가를 하나씩 말할 수 있다
- [ ] Key_Shared의 순서가 깨지는 조건을 안다
- [ ] 새 프로젝트에서 쓸 의존성 이름을 안다

## 📚 참고 자료

- [Spring 블로그: Spring for Apache Pulsar의 새집](https://spring.io/blog/2026/11/10/spring-pulsar-new-home-asf) · [apache/pulsar-spring](https://github.com/apache/pulsar-spring)과 저장소의 이전 안내 · [Pulsar 구조](https://pulsar.apache.org/docs/next/concepts-architecture-overview/) · [Pulsar 메시징 개념 4.2](https://pulsar.apache.org/docs/4.2.x/concepts-messaging/)
- 소스 대조: `spring-pulsar` 2.0.8 — `ConcurrentPulsarMessageListenerContainer`, `AckMode` · `spring-boot-pulsar` 4.2.1 — `PulsarAutoConfiguration`(제거 예정 표시) · Pulsar 4.2.0의 `standalone.conf`
- 실행 확인(Pulsar 4.2.0 단독 서버, 클라이언트 4.2.5): `u1`(구독 방식, 없는 테넌트, JSON, 예약 배달, DLT), `u2`(Key_Shared와 묶음)
- 새 프로젝트 3.0.0-M1, 브로커 장애와 지역 간 복제, 함정 2의 1분 간격, 함정 3은 실행하지 않고 문서로 확인했어요

---

⬅️ 이전: [[17-05_Kafka_심화|17-05 Spring for Apache Kafka 2]] · 🗺 [[17-00_메시징과_이벤트_개요|파트 지도]] · ➡️ 다음: [[17-07_Spring_Integration_EIP|17-07 Spring Integration]]
