---
id: "17-04"
title: "Spring for Apache Kafka 1: 프로듀서 · 컨슈머 · 컨슈머 그룹"
part: "17 메시징과 이벤트 기반 아키텍처"
track: "메시징·배치"
type: chapter
level: 실무
status: 완료
animation: 완료
star: true
verified: 2026-12-23
versions: "Spring Kafka 4.2 · Spring Boot 4.2 · Apache Kafka 4.4 (예제는 Boot 4.2.1 · Spring Kafka 4.2.1 · Kafka 4.4.0 컨테이너에서 실행 확인)"
tags: [spring, spring/messaging]
---

# 17-04. Spring for Apache Kafka 1: 프로듀서 · 컨슈머 · 컨슈머 그룹 ⭐ 🎬

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 카프카는 왜 빠르고, 메시지를 어떻게 나눠 처리할까?
>
> 이 장을 마치면,
> - 토픽, 파티션, 오프셋이 무엇인지 그림으로 설명할 수 있어요
> - 컨슈머가 늘고 줄 때 파티션이 **어떻게 다시 나눠지는지** 예측할 수 있어요
> - 메시지 키를 정해 **필요한 만큼만** 순서를 지킬 수 있어요
> - 오프셋을 언제 커밋하느냐에 따라 유실과 중복이 어떻게 갈리는지 알 수 있어요
>
> ⏱ 45분 · 난이도 🟡 실무 · 선수 지식: [[17-01_메시징_기초|17-01 메시징 기초]], [[17-03_Spring_AMQP_RabbitMQ|17-03 RabbitMQ]] · 📌 기준 Spring Kafka 4.2 · Kafka 4.4 (확인 2026-12-23)

> **한 줄 요약**: 카프카는 메시지를 **지우지 않고 뒤에 이어 적는 장부**예요. 장부를 여러 권(파티션)으로 나눠 그룹의 컨슈머들이 한 권씩 맡고, 어디까지 읽었는지(오프셋)만 책갈피로 남겨요.

🗺 **지금 어디쯤?** `메시징·배치` › `17 메시징과 이벤트 기반 아키텍처` › **Kafka 기초** — [[17-03_Spring_AMQP_RabbitMQ|17-03]]의 RabbitMQ는 읽으면 사라지는 큐였어요. 카프카는 읽어도 남는 기록이에요. 이 차이가 이 장의 전부예요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **브로커(broker)** | 카프카 서버 한 대. 여러 대가 모여 클러스터가 돼요 |
| **토픽(topic)** | 메시지 종류별 장부 이름. `orders` 같은 것 |
| **파티션(partition)** | 토픽을 나눈 한 권. 실제로 메시지가 적히는 단위 |
| **오프셋(offset)** | 파티션 안에서 몇 번째 줄인지 나타내는 번호 |
| **컨슈머 그룹(consumer group)** | 일을 나눠 갖는 컨슈머들의 모임. `group.id`가 같으면 한 팀 |
| **리밸런싱(rebalancing)** | 팀원이 바뀌었을 때 파티션을 다시 나누는 일 |
| **오프셋 커밋(commit)** | "여기까지 처리했어요"라고 책갈피를 꽂는 일 |
| **KRaft** | 카프카가 클러스터 정보를 **스스로** 관리하는 방식. 예전에는 ZooKeeper라는 다른 서버가 맡았어요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

카페 앱에 주문이 몰려요. 주문 하나를 주방, 통계, 추천, 정산이 모두 봐야 해요. 큐로 하면 이런 고민이 생겨요.

- 통계팀이 "**지난주 주문부터 다시** 계산하고 싶다"고 해요. 큐에서는 이미 사라졌어요
- 받는 팀이 늘 때마다 **복사본**이 늘어요. 팀이 10개면 큐도 10개예요
- 소비자를 늘리면 빨라지지만 **순서가 섞여요**. "주문됨"보다 "취소됨"이 먼저 처리돼요

**해결 아이디어**: 메시지를 꺼내 주는 대신 **장부에 한 번만 적어 두고**, 읽는 쪽이 각자 책갈피를 들고 읽게 하자. 장부를 여러 권으로 나누면 여럿이 동시에 읽을 수 있고, 한 권 안에서는 순서가 지켜진다.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 주문을 **번호가 매겨진 노트 세 권**에 적는다고 해 봐요. 새 주문은 늘 맨 뒤에 적고, 앞 장은 찢지 않아요.
>
> 주방팀은 세 사람이 **한 권씩** 맡아요. 각자 자기 노트에 책갈피를 꽂아 두니, 한 사람이 쉬러 가도 다른 사람이 그 책갈피부터 이어서 봐요. 통계팀은 **같은 노트를** 자기 책갈피로 따로 읽어요. 두 팀은 서로를 몰라도 돼요.
>
> **비유와 실제가 다른 점**: 진짜 노트는 영원히 남지만, 카프카는 **보관 기간**이 지나면 오래된 장을 버려요(브로커 기본값 7일). 또 책갈피는 사람이 아니라 브로커가 보관해요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 구조: 토픽 › 파티션 › 오프셋

```mermaid
flowchart LR
    P["주문 서비스<br/>(프로듀서)"] -->|"키 order-1"| P1
    P -->|"키 order-2"| P0
    subgraph T["토픽 orders"]
        P0["파티션 0: 0 1 2 3 4 …"]
        P1["파티션 1: 0 1 2 …"]
        P2["파티션 2: 0 1 2 3 …"]
    end
    P0 --> A["주방 그룹 · 컨슈머 A"]
    P1 --> B["주방 그룹 · 컨슈머 B"]
    P2 --> B
    P0 & P1 & P2 --> S["통계 그룹 · 컨슈머 S"]
```

- **파티션이 전부예요.** 순서도, 병렬 처리도, 저장도 파티션 단위예요
- **오프셋은 파티션마다 따로** 0부터 시작해요. "토픽의 100번째 메시지"라는 말은 없어요
- **그룹마다 책갈피가 따로**예요. 통계 그룹이 느려도 주방 그룹은 상관없어요
- **복제**: 파티션마다 원본(리더)과 사본(팔로워)이 다른 브로커에 있어요. 읽고 쓰는 건 보통 리더가 맡고, 리더가 죽으면 사본 하나가 이어받아요

### 4.2 왜 빠른가

카프카 설계 문서가 드는 이유는 이래요.

1. **이어 쓰기만 해요.** 디스크는 순서대로 쓸 때 빨라요. 중간을 고치거나 지우지 않아요
2. **묶어서 보내요.** 프로듀서가 메시지를 모아 한 번에 보내요
3. **복사를 줄여요.** 파일 내용을 운영체제가 네트워크로 바로 넘겨요(`sendfile`, 제로 카피). 단 TLS를 켜면 이 방법은 쓰지 못해요

2번은 직접 재 볼 수 있어요. 같은 브로커에 두 방식으로 보냈어요.

| 방식 | 건수 | 걸린 시간 |
|---|---|---|
| 한 건 보내고 `get()`으로 확인, 반복 | 1,000 | **7,515ms** |
| 모두 보낸 뒤 한꺼번에 확인 | **100,000** | **720ms** |

건수는 100배인데 시간은 10분의 1이에요. 한 건당으로 보면 약 1,000배 차이예요. 하나씩 기다리면 **묶을 메시지가 없어요**. 게다가 프로듀서는 더 모으려고 기본 5ms를 기다려요(`linger.ms`, Kafka 4.0부터 0에서 5로 바뀜).

### 4.3 파티션이 나눠지는 모습

![[17-04-rebalancing.svg]]

1. 파티션 네 개를 컨슈머 한 명이 모두 맡아요
2. 한 명이 더 오면 리밸런싱이 일어나 둘씩 나눠요
3. 다섯 명이 되면 넷은 한 개씩, **한 명은 놀아요**. 파티션 하나를 그룹 안에서 두 명이 맡을 수 없어요
4. 한 명이 나가면 놀던 컨슈머가 그 몫을 이어받아요

그래서 **파티션 수가 병렬 처리의 상한**이에요.

### 4.4 순서와 키

키가 같으면 같은 파티션으로 가요. 그래서 **같은 키끼리만** 순서가 지켜져요.

| 키 | 지켜지는 순서 | 대가 |
|---|---|---|
| 없음 | 보장 없음 | 고르게 퍼지고 가장 잘 묶여요 |
| 주문 번호 | 한 주문의 "주문됨 → 결제됨 → 취소됨" | 대부분의 업무에 알맞아요 |
| 매장 번호 | 한 매장의 모든 주문 | 큰 매장이 한 파티션에 몰려요 |
| 모두 같은 값 | 전체 | 컨슈머를 늘려도 빨라지지 않아요 |

"**무엇끼리** 순서가 지켜져야 하나?"에 답하면 그게 키예요.

### 4.5 오프셋 커밋: 유실이냐 중복이냐

| 커밋 시점 | 처리 중에 죽으면 | 부르는 이름 |
|---|---|---|
| 처리하기 **전** | 그 메시지는 사라져요 | 최대 한 번(at-most-once) |
| 처리한 **뒤** | 다시 와요 | **최소 한 번(at-least-once)** |

스프링의 기본은 **처리한 뒤**예요. 한 번에 받아 온 묶음을 다 처리하고 커밋하는 `BATCH` 방식이에요. 그러니 중복은 "가끔 생기는 사고"가 아니라 **정상 동작**이고, 컨슈머는 같은 메시지를 두 번 받아도 괜찮게 만들어야 해요([[17-09_신뢰성_패턴_아웃박스|17-09]]).

---

## 5. 🟡 코드로 보기

### 5.1 준비

```groovy
implementation 'org.springframework.boot:spring-boot-starter-kafka'
```

```yaml
spring:
  kafka:
    bootstrap-servers: localhost:9092
    producer:
      value-serializer: org.springframework.kafka.support.serializer.JacksonJsonSerializer
    consumer:
      group-id: kitchen
      auto-offset-reset: earliest                # 책갈피가 없는 그룹은 처음부터
      value-deserializer: org.springframework.kafka.support.serializer.JacksonJsonDeserializer
      properties:
        spring.json.trusted.packages: cafe.order  # 이 패키지의 클래스만 만들어 줌
```

Boot의 기본 직렬화는 **문자열**(`StringSerializer`)이에요. 객체를 보내려면 위처럼 바꿔요. Jackson 2 시절의 `JsonSerializer`, `JsonDeserializer`는 Spring Kafka 4.0에서 제거 예정으로 표시됐고, 이름에 `Jackson`이 붙은 것이 Jackson 3용이에요.

### 5.2 토픽을 코드로 만들기 (실행 확인)

```java
@Bean
KafkaAdmin.NewTopics topics() {
    return new KafkaAdmin.NewTopics(
            TopicBuilder.name("orders").partitions(3).build());
}
```

앱이 뜰 때 토픽이 없으면 만들어요. 운영에서는 `replicas(3)`도 정해요. 파티션 수는 **나중에 늘리기가 까다로우니**(7장) 조금 넉넉하게 잡아요.

### 5.3 보내고 받기 (실행 확인)

```java
@Service
class OrderEvents {
    private final KafkaTemplate<String, Object> kafka;
    OrderEvents(KafkaTemplate<String, Object> kafka) { this.kafka = kafka; }

    void placed(OrderPlaced event) {
        kafka.send("orders", "order-" + event.id(), event)      // 토픽, 키, 값
             .whenComplete((result, ex) -> {                      // 보내기는 비동기. 결과를 꼭 봐요
                 if (ex != null) log.error("발행 실패 {}", event.id(), ex);
             });
    }
}
```

```java
@Component
class Kitchen {
    @KafkaListener(topics = "orders", groupId = "kitchen", concurrency = "3")
    void on(OrderPlaced event,
            @Header(KafkaHeaders.RECEIVED_KEY) String key,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition) {
        brew(event);
    }
}
```

`concurrency = "3"`은 컨슈머를 **세 개** 만들어요. 주문 5건에 단계 1, 2, 3을 차례로 보낸 결과예요.

```text
키별 파티션 = {order-1=1, order-2=0, order-3=0, order-4=2, order-5=2}
키별 받은 순서 = {order-1=[단계1, 단계2, 단계3], order-2=[단계1, 단계2, 단계3], …}   ← 주문마다 순서대로
받은 순서 전체 = [21, 11, 31, 22, 32, 23, 33, 41, 51, 42, 52, 43, 53, 12, 13]          ← 주문끼리는 섞임
```

(`21`은 2번 주문의 1단계예요.) 보낸 순서는 `11 21 31 41 51 12 …`였어요. **주문 안의 순서는 지켜졌고, 주문 사이의 순서는 섞였어요.** 우리가 원한 그대로예요.

### 5.4 컨슈머가 늘고 줄 때 (실행 확인)

파티션 4개인 토픽에 같은 그룹의 리스너를 차례로 켰어요.

```text
소비자 1명 {r1-0=[0, 1, 2, 3]}
2명        {r1-0=[0, 1], r2-0=[2, 3]}
5명        {r1-0=[0], r2-0=[1], r3-0=[2], r3-1=[3], r3-2=[]}      ← 한 명은 빈손
1명 나감    {r2-0=[0], r3-0=[1], r3-1=[2], r3-2=[3]}               ← 빈손이던 컨슈머도 일을 받음
```

애니메이션과 다른 점이 하나 있어요. 마지막에 0번만 옮겨 가지 않고 **모두 한 칸씩 밀렸어요**. 기본 배분 방식(`RangeAssignor`)이 처음부터 다시 나누기 때문이에요. 옮기는 양을 줄이는 방법은 8장에서 봐요.

### 5.5 직접 확인하고 커밋하기 (실행 확인)

```java
@Bean
ConcurrentKafkaListenerContainerFactory<Object, Object> manual(
        ConcurrentKafkaListenerContainerFactoryConfigurer configurer, ConsumerFactory<Object, Object> cf) {
    var factory = new ConcurrentKafkaListenerContainerFactory<Object, Object>();
    configurer.configure(factory, cf);                              // Boot 설정을 먼저 입히고
    factory.getContainerProperties().setAckMode(AckMode.MANUAL);     // 하나만 바꿔요
    return factory;
}

@KafkaListener(topics = "ack", groupId = "ack", containerFactory = "manual")
void on(OrderPlaced event, Acknowledgment ack) {
    process(event);
    ack.acknowledge();
}
```

`acknowledge()`를 빼먹으면 어떻게 될까요?

```text
ack 안 함          → 받은 것 [1, 2, 3]
리스너를 껐다 켬    → 받은 것 [1, 2, 3]     ← 책갈피가 없어서 또 받음
ack하고 다시 켬     → 받은 것 []
```

켜져 있는 동안에는 아무 이상이 없어 보여요. **재시작할 때** 한꺼번에 돌아와요.

앱 전체를 바꾸려면 설정 한 줄이면 돼요: `spring.kafka.listener.ack-mode: manual`.

| `AckMode` | 언제 커밋하나 |
|---|---|
| `BATCH` (기본) | 받아 온 묶음을 다 처리한 뒤 |
| `RECORD` | 한 건 처리할 때마다. 중복이 줄지만 커밋이 잦아요 |
| `MANUAL` | `acknowledge()`한 것을 묶음이 끝날 때 |
| `MANUAL_IMMEDIATE` | `acknowledge()`하는 즉시 |
| `TIME` · `COUNT` · `COUNT_TIME` | 시간이나 건수가 찼을 때 |

### 5.6 파티션을 여럿이 나눠 읽기: 공유 그룹 (실행 확인)

"순서는 상관없고, 일꾼만 많이 붙이고 싶다"면 파티션 수가 발목을 잡아요. **공유 컨슈머(share consumer)는** 한 파티션을 여럿이 함께 읽어요. RabbitMQ의 큐처럼 메시지 **한 건씩** 확인하고, 실패하면 그 건만 다시 나눠 줘요. Spring Kafka 4.1부터 운영에서 쓸 수 있다고 문서가 밝혀요.

```java
@Bean
DefaultShareConsumerFactory<String, String> shareConsumerFactory(KafkaConnectionDetails details) {
    return new DefaultShareConsumerFactory<>(Map.of(
            "bootstrap.servers", details.getBootstrapServers(),
            "group.id", "bakers",
            "key.deserializer", StringDeserializer.class,
            "value.deserializer", StringDeserializer.class,
            "max.poll.records", 5,
            "share.acquire.mode", "record_limit"));            // 5건을 넘겨 가져가지 않게
}

@Bean
ShareKafkaListenerContainerFactory<String, String> shareFactory(DefaultShareConsumerFactory<String, String> cf) {
    var factory = new ShareKafkaListenerContainerFactory<>(cf);
    factory.setConcurrency(3);
    return factory;
}

@KafkaListener(topics = "bread", groupId = "bakers", containerFactory = "shareFactory")
void bake(String order) { … }
```

Boot 4.2.1에는 공유 컨슈머 자동 구성이 없어서 빈을 직접 만들어요. **파티션 1개**에 30건을 한꺼번에 넣고 세 명이 처리한 결과예요.

| 방식 | 컨슈머 1 | 컨슈머 2 | 컨슈머 3 |
|---|---|---|---|
| 일반 그룹 | 30 | 0 | 0 |
| 공유 그룹, 기본값 | 1 | 0 | **29** |
| 공유 그룹, `record_limit` | 10 | 10 | 10 |

가운데 줄이 함정이에요. 기본값(`batch_optimized`)은 프로듀서가 묶어 보낸 **묶음을 통째로** 한 컨슈머에게 줘요. `max.poll.records`를 5로 줘도 29건이 한 명에게 갔어요.

> [!example] 🧪 직접 해보기
> 1. 5.3에서 키를 모두 `"same"`으로 바꾸고 컨슈머별 처리 건수를 세어 보세요
> 2. `concurrency`를 파티션 수보다 크게 하고 로그에서 "partitions assigned: []"를 찾아보세요
> 3. `groupId`만 다른 리스너를 하나 더 만들어 같은 메시지가 양쪽에 가는지 보세요

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "카프카는 메시지 순서를 보장한다"
> ✅ **파티션 안에서만** 보장해요. 토픽 전체로는 섞여요. 키를 정하지 않았다면 사실상 순서는 없어요.

> [!failure] ❌ 오해 2: "컨슈머를 늘리면 늘린 만큼 빨라진다"
> ✅ 파티션 수까지만이에요. 파티션 4개에 컨슈머 5개면 한 개는 놀아요. 더 필요하면 파티션을 늘리거나 공유 그룹을 써요.

> [!failure] ❌ 오해 3: "읽으면 메시지가 사라진다"
> ✅ 남아 있어요. 사라지는 기준은 읽었느냐가 아니라 **보관 기간**이에요. 책갈피만 되돌리면 다시 읽을 수 있어요.

> [!failure] ❌ 오해 4: "새 그룹은 처음부터 다 읽는다"
> ✅ 카프카의 기본값은 `latest`, 즉 **지금부터**예요. 먼저 한 건을 넣고 새 그룹을 켠 뒤 한 건을 더 넣었더니 "나중 것"만 받았어요. 처음부터 읽으려면 `earliest`로 해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 깨진 메시지 하나가 컨슈머를 영원히 멈춘다
> **증상**: JSON이 아닌 값 하나가 들어온 뒤로 처리가 멈추고, 로그가 폭발해요. 실험에서는 6초 만에 같은 예외가 **58,391번** 찍혔어요. 뒤의 정상 메시지는 하나도 처리되지 않았어요.
> **원인**: 역직렬화는 리스너에 닿기 **전에**, `poll()` 안에서 일어나요. 스프링의 에러 처리기가 손쓸 수 없고, 책갈피도 못 넘겨서 같은 자리에서 계속 넘어져요. 이런 메시지를 **포이즌 필**이라고 불러요.
> **해결**: `ErrorHandlingDeserializer`로 감싸요. 실패를 붙잡아 에러 처리기에 넘겨주니 그 건만 건너뛰어요. 같은 토픽에서 1번과 3번을 정상으로 받았어요.
>
> ```yaml
> spring.kafka.consumer:
>   value-deserializer: org.springframework.kafka.support.serializer.ErrorHandlingDeserializer
>   properties:
>     spring.deserializer.value.delegate.class: org.springframework.kafka.support.serializer.JacksonJsonDeserializer
> ```
>
> **JSON을 쓰는 컨슈머라면 처음부터** 이렇게 해요. 건너뛴 메시지를 어디에 모을지는 [[17-05_Kafka_심화|17-05]]에서 정해요.

> [!warning] ⚠️ 함정 2: 느린 처리가 끝없는 중복을 부른다
> **증상**: 처리는 잘되는데 같은 메시지가 계속 다시 와요.
> **원인**: 다음 `poll()`까지 `max.poll.interval.ms`(기본 5분)를 넘기면 브로커가 "죽었다"고 보고 파티션을 거둬 가요. 커밋도 실패해서 **처음부터** 다시 와요. 한도를 3초로 줄이고 건당 2초씩 네 건을 처리했더니 `0 1 2 3`이 세 바퀴 돌았어요.
> **해결**: 계산해 보면 돼요. **건당 최대 시간 × `max.poll.records`(기본 500) < 5분**. 건당 1초면 500초라 이미 넘어요. `max.poll.records`를 줄이는 게 먼저예요.

> [!warning] ⚠️ 함정 3: 파티션을 늘렸더니 순서가 깨졌다
> **증상**: 처리량을 늘리려고 파티션을 3개에서 5개로 바꾼 날, "취소됨"이 "주문됨"보다 먼저 처리됐어요.
> **원인**: 키의 해시를 **파티션 수로 나눈 나머지**로 자리를 정해요. 개수가 바뀌면 자리도 바뀌어요. 키 8개로 재 보니 6개가 옮겨 갔어요(`order-2`: 0 → 3, `order-4`: 2 → 4 …). 앞 메시지는 옛 파티션에, 뒤 메시지는 새 파티션에 있어요.
> **해결**: 처음에 넉넉하게 잡아요. 꼭 늘려야 하면 옛 메시지를 다 처리한 뒤에 하거나, 새 토픽을 만들어 옮겨요.

> [!warning] ⚠️ 함정 4: `send()`가 성공했다고 믿는다
> **증상**: 브로커가 멈춘 동안 보낸 주문이 사라졌는데 앱에는 예외가 없어요.
> **원인**: `send()`는 메모리에 담고 바로 돌아와요. 실패는 `CompletableFuture`에 담겨 나중에 와요(기본 최대 2분, `delivery.timeout.ms`).
> **해결**: `whenComplete`로 실패를 기록해요. 절대 잃으면 안 되면 DB에 먼저 적는 아웃박스를 써요([[17-09_신뢰성_패턴_아웃박스|17-09]]). 스프링은 기본으로 실패를 로그에 남기는 `LoggingProducerListener`를 달아 줘요.

**베스트 프랙티스**

- 키는 "무엇끼리 순서가 중요한가"로 정하고, 이름표처럼 문서에 남겨요
- 파티션 수는 "목표로 하는 동시 처리 수"보다 넉넉하게 잡아요
- 컨슈머는 **중복을 견디게** 만들어요. 카프카에서 중복은 예외가 아니에요
- `groupId`는 서비스 이름으로 고정해요. 바꾸는 순간 책갈피가 사라져요
- 한 건마다 `get()`으로 기다리지 않아요. 4.2에서 본 차이가 거기서 나요

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 리스너 뒤에서 도는 반복문 (펼치기)
> `@KafkaListener` 하나는 `ConcurrentMessageListenerContainer`가 되고, `doStart()`가 `concurrency`만큼 `KafkaMessageListenerContainer`를 만들어요. 하나하나가 **스레드 하나와 컨슈머 하나**를 가져요. 각 스레드는 `pollAndInvoke()`를 되풀이해요.
>
> ```java
> protected void pollAndInvoke() {
>     doProcessCommits();                 // ① 지난 묶음을 커밋하고
>     …
>     ConsumerRecords<K, V> records = doPoll();   // ② 다음 묶음을 받아 와서
>     …
>     invokeIfHaveRecords(records);        // ③ 한 건씩 리스너를 부른다
>     …
> }
> ```
>
> 받아 오기와 처리가 **같은 스레드**라는 게 핵심이에요. 처리가 늦으면 다음 `poll()`도 늦고, 그게 함정 2예요.

> [!info]- 🔬 소스 코드로 확인 2 — 스프링이 자동 커밋을 끄는 자리 (펼치기)
> 카프카 클라이언트의 기본값은 `enable.auto.commit=true`예요. 처리와 상관없이 시간마다 커밋하니 유실이 생길 수 있어요. 스프링은 사용자가 따로 정하지 않았으면 이걸 꺼요.
>
> ```java
> private boolean determineAutoCommit(Properties consumerProperties) {
>     …
>     if (!consumerFactory.getConfigurationProperties().containsKey(ENABLE_AUTO_COMMIT_CONFIG)
>             && autoCommitOverride == null) {
>         consumerProperties.setProperty(ENABLE_AUTO_COMMIT_CONFIG, "false");
>         isAutoCommit = false;
>     }
> ```
>
> 그리고 `ackCurrent()`가 방식을 갈라요. `RECORD`면 그 자리에서 커밋하고, `BATCH`면 `acks`에 모아 두었다가 다음 반복의 ①에서 커밋해요.

> [!info]- 🔬 실행으로 확인 3 — 클라이언트 4.4.0의 기본값 (펼치기)
> `ConsumerConfig.configDef().defaultValues()`와 `ProducerConfig`의 같은 메서드로 출력했어요.
>
> | 컨슈머 | 기본값 | 프로듀서 | 기본값 |
> |---|---|---|---|
> | `max.poll.records` | 500 | `acks` | all |
> | `max.poll.interval.ms` | 300000 (5분) | `enable.idempotence` | true |
> | `session.timeout.ms` | 45000 | `retries` | 2147483647 |
> | `heartbeat.interval.ms` | 3000 | `linger.ms` | 5 |
> | `auto.offset.reset` | latest | `batch.size` | 16384 |
> | `isolation.level` | read_uncommitted | `compression.type` | none |
> | `group.protocol` | classic | `delivery.timeout.ms` | 120000 (2분) |
>
> `acks=all`과 `enable.idempotence=true`가 기본이라, 프로듀서의 **재전송 때문에 생기는 중복**은 브로커가 걸러 줘요. 컨슈머 쪽 중복은 여전히 우리 몫이에요.

**살았는지 확인하는 신호는 둘이에요.** 하트비트는 별도 스레드가 3초마다 보내고, 45초 동안 없으면 프로세스가 죽었다고 봐요. `max.poll.interval.ms`는 프로세스는 살아 있지만 **처리가 멈춘** 경우를 잡아요.

**리밸런싱을 덜 아프게.** 5.4에서 한 명이 나가자 나머지까지 자리를 옮겼어요. 두 가지 방법이 있어요.

- `partition.assignment.strategy`를 `CooperativeStickyAssignor`로: 맡던 것은 되도록 그대로 두고 필요한 것만 옮겨요
- `group.protocol=consumer`(KIP-848): 배분을 브로커가 계산하는 새 방식이에요. Spring Kafka 4.0부터 지원하지만 클라이언트 기본값은 아직 `classic`이에요

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 달라진 점 | 왜 |
> |---|---|---|
> | **Kafka 4.0** | ZooKeeper 방식 제거, KRaft만 지원 | 서버를 두 종류 운영하지 않으려고 |
> | **Kafka 4.0** | `linger.ms` 기본값 0 → 5 | 묶음이 커져 지연이 비슷하거나 오히려 줄어서 |
> | **Spring Kafka 4.0** | Jackson 3용 `JacksonJson…` 직렬화, 기존 `Json…`은 제거 예정 | Jackson 3 이전 |
> | **Spring Kafka 4.0** | 새 리밸런싱 규약(KIP-848), 공유 컨슈머 첫 지원 | Kafka 4.0에 맞춤 |
> | **Spring Kafka 4.1** | 공유 컨슈머 정식 지원 | Kafka 4.2 기반 |
> | **Spring Kafka 4.2** | 공유 컨슈머의 잠금 자동 연장과 메시지 변환기 | 처리가 30초를 넘는 작업 |

> [!quote] 📜 설계 이야기
> 카프카는 LinkedIn에서 활동 기록을 여러 시스템에 나르려고 만들었어요. 받는 곳이 제각각 속도가 달라서, 브로커가 "누구에게 어디까지 줬나"를 일일이 기억하는 대신 **읽는 쪽이 위치를 갖게** 했어요. 브로커가 할 일이 "뒤에 적기"와 "여기서부터 읽어 주기"뿐이라 단순하고 빨라요.
>
> 대신 한 건만 콕 집어 다시 처리하는 일이 어려워졌어요. 책갈피는 하나뿐이니까요. 그 빈자리를 채우는 것이 다음 장의 재시도 토픽과, 4.x에서 들어온 공유 그룹이에요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 토픽은 장부, 파티션은 권, 오프셋은 줄 번호, 커밋은 책갈피예요.
> - 그룹이 다르면 모두 받고, 그룹이 같으면 파티션을 나눠 가져요.
> - 파티션 수가 병렬 처리의 상한이에요.
> - 순서는 같은 키끼리만. 파티션을 늘리면 키의 자리가 바뀌어요.
> - 기본은 "처리한 뒤 커밋"이라 중복은 정상이에요.
> - JSON을 받으면 `ErrorHandlingDeserializer`로 감싸요.
> - 🔑 **한 문장 암기**: "**키는 순서를 정하고, 파티션은 속도를 정하고, 커밋은 유실과 중복을 정한다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[17-01_메시징_기초|17-01 메시징 기초]], [[17-03_Spring_AMQP_RabbitMQ|17-03 RabbitMQ]], [[11-08_Testcontainers|11-08 Testcontainers]]
- 이 장과 이어지는 개념: [[17-05_Kafka_심화|17-05 Kafka 심화]], [[17-08_Spring_Cloud_Stream_Function|17-08 Spring Cloud Stream]], [[17-09_신뢰성_패턴_아웃박스|17-09 아웃박스와 멱등 컨슈머]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** 파티션 6개인 토픽을 읽는 앱이 `concurrency = "3"`이에요. 이 앱을 3대 띄우면 컨슈머마다 파티션을 몇 개 맡을까요?

> [!success]- 정답과 해설
> 컨슈머는 3 × 3 = 9개예요. 파티션이 6개니 **6개는 한 개씩, 3개는 놀아요**. 두 대만 띄우거나 `concurrency`를 2로 하면 딱 맞아요.

**문제 2. (설계)** 배달 앱이 라이더 위치를 초당 수천 건 보내요. 한 라이더의 위치는 시간 순서대로 처리해야 해요. 키를 무엇으로 할까요? 주문 번호로 하면 어떤 문제가 있을까요?

> [!success]- 정답과 해설
> **라이더 번호**예요. 순서가 필요한 단위가 라이더니까요. 주문 번호로 하면 한 라이더가 주문 두 개를 묶어 배달할 때 위치가 두 파티션으로 갈라져 순서가 섞여요.

**문제 3. (디버깅)** 정산 컨슈머가 외부 API를 부르느라 건당 평균 0.8초가 걸려요. 평소엔 괜찮은데 메시지가 밀린 날이면 같은 정산이 여러 번 실행돼요. 왜 밀린 날에만 그럴까요?

> [!success]- 정답과 해설
> 평소엔 한 번에 몇 건만 받아 오지만, 밀린 날엔 `max.poll.records`의 상한인 **500건**을 받아요. 500 × 0.8초 = 400초라 5분(300초)을 넘겨 파티션을 빼앗기고, 커밋하지 못한 묶음이 통째로 다시 와요. `max.poll.records`를 100으로 줄이면 80초예요. 그리고 정산은 같은 번호가 두 번 와도 한 번만 실행되게 만들어요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 카프카가 빠른 이유를 설명해 주세요.
> 메시지를 파일 끝에 순차적으로 기록하고, 프로듀서와 브로커가 묶음 단위로 주고받으며, 소비할 때는 운영체제의 페이지 캐시에서 네트워크로 바로 전송하는 제로 카피를 사용합니다. 또한 토픽을 파티션으로 나누어 여러 브로커와 컨슈머가 병렬로 처리합니다.
> ↳ **꼬리 질문**: TLS를 켜도 제로 카피가 되나요? → 카프카 문서에 따르면 TLS는 사용자 영역에서 암호화하므로 sendfile을 사용하지 못합니다.

> [!question]- Q. 컨슈머 그룹과 파티션의 관계를 설명해 주세요.
> 그룹 안에서 파티션 하나는 컨슈머 하나에만 할당됩니다. 그래서 파티션 수가 그룹의 최대 병렬도이며, 컨슈머가 더 많으면 남는 컨슈머는 할당을 받지 못합니다. 서로 다른 그룹은 각자의 오프셋으로 같은 메시지를 모두 읽습니다.
> ↳ **꼬리 질문**: 컨슈머가 파티션보다 많아야 한다면? → 순서가 필요 없다면 공유 그룹을 사용해 한 파티션을 여러 컨슈머가 처리하게 할 수 있습니다.

> [!question]- Q. 카프카에서 메시지 순서를 어떻게 보장하나요?
> 순서는 파티션 안에서만 보장되므로, 순서가 필요한 단위를 메시지 키로 정해 같은 파티션으로 보냅니다. 파티션 수를 바꾸면 키와 파티션의 대응이 달라지므로 처음에 충분히 잡아야 합니다.

> [!question]- Q. 같은 메시지가 두 번 처리되는 경우는 언제인가요?
> 처리한 뒤 커밋하기 전에 컨슈머가 죽거나, 처리가 max.poll.interval.ms를 넘겨 리밸런싱이 일어나면 다시 전달됩니다. 최소 한 번 전달에서는 정상 동작이므로 컨슈머를 멱등하게 구현합니다.

---

## ✅ 셀프 체크

- [ ] 파티션과 컨슈머 수를 보고 누가 몇 개를 맡을지 계산할 수 있다
- [ ] 키를 정하는 기준을 한 문장으로 말할 수 있다
- [ ] `max.poll.records`와 `max.poll.interval.ms`로 안전한 처리 시간을 계산할 수 있다
- [ ] 포이즌 필이 왜 에러 처리기에 닿지 않는지 설명할 수 있다

## 📚 참고 자료

- [Spring for Apache Kafka 레퍼런스](https://docs.spring.io/spring-kafka/reference/) · [Kafka Queues (Share Consumer)](https://docs.spring.io/spring-kafka/reference/kafka/kafka-queues.html) · [Kafka 설계 문서](https://kafka.apache.org/documentation/#design) · [Kafka 업그레이드 안내](https://kafka.apache.org/documentation/#upgrade)
- 소스 대조: `spring-kafka` 4.2.1 — `KafkaMessageListenerContainer`(`pollAndInvoke`, `determineAutoCommit`, `ackCurrent`), `ConcurrentMessageListenerContainer`, `ContainerProperties.AckMode` · `spring-boot-kafka` 4.2.1 — `KafkaAutoConfiguration`
- 실행 확인(Kafka 4.4.0 컨테이너, 브로커 한 대): `k1`(키와 순서, 리밸런싱, 수동 커밋, 전송 속도, 공유 그룹), `k3`(기본값, 포이즌 필, 느린 처리), `k4`(파티션 증가)
- 전송 속도는 같은 컴퓨터의 브로커에 한 번씩 잰 값이에요. 비율만 참고하세요
- 복제와 리더 교체, `CooperativeStickyAssignor`, `group.protocol=consumer`, 보관 기간, 함정 4의 브로커 중단은 실행하지 않고 문서로 확인했어요

---

⬅️ 이전: [[17-03_Spring_AMQP_RabbitMQ|17-03 Spring AMQP와 RabbitMQ]] · 🗺 [[17-00_메시징과_이벤트_개요|파트 지도]] · ➡️ 다음: [[17-05_Kafka_심화|17-05 Spring for Apache Kafka 2]]
