---
id: "17-05"
title: "Spring for Apache Kafka 2: 에러 처리 · 재시도 · DLT · 트랜잭션"
part: "17 메시징과 이벤트 기반 아키텍처"
track: "메시징·배치"
type: chapter
level: 심화
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Kafka 4.2 · Spring Boot 4.2 · Apache Kafka 4.4 (예제는 Boot 4.2.1 · Spring Kafka 4.2.1 · Kafka 4.4.0 컨테이너에서 실행 확인)"
tags: [spring, spring/messaging]
---

# 17-05. Spring for Apache Kafka 2: 에러 처리 · 재시도 · DLT · 트랜잭션

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 처리에 실패한 메시지는 어떻게 될까? DB와 카프카를 함께 바꿀 때 무엇이 보장될까?
>
> 이 장을 마치면,
> - 리스너가 예외를 던지면 **기본으로 무슨 일이 일어나는지** 정확히 말할 수 있어요
> - 줄을 세워 두는 재시도와 옆으로 빼는 재시도 중 하나를 고를 수 있어요
> - 카프카 트랜잭션이 지켜 주는 범위와 **지켜 주지 않는 범위**를 구별할 수 있어요
> - 설정 한 줄 때문에 DB 롤백이 꺼지는 함정을 피할 수 있어요
>
> ⏱ 45분 · 난이도 🔴 심화 · 선수 지식: [[17-04_Kafka_기초|17-04 Kafka 기초]], [[08-11_트랜잭션_이벤트와_동기화|08-11 트랜잭션 이벤트]] · 📌 기준 Spring Kafka 4.2 · Boot 4.2 (확인 2026-12-23)

> **한 줄 요약**: 책갈피가 하나뿐이라 실패한 메시지는 **그 자리에서 다시** 하거나, **다른 토픽으로 옮겨 놓고** 지나가야 해요. 카프카 트랜잭션은 카프카 안에서만 "정확히 한 번"이고, DB까지 묶어 주지는 않아요.

🗺 **지금 어디쯤?** `메시징·배치` › `17 메시징과 이벤트 기반 아키텍처` › **Kafka 심화** — [[17-04_Kafka_기초|17-04]]에서 잘될 때의 흐름을 봤어요. 이번엔 안될 때예요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **블로킹 재시도** | 실패한 자리에 서서 다시 하기. 뒤의 메시지는 기다려요 |
| **논블로킹 재시도** | 실패한 메시지를 재시도용 토픽에 옮기고 다음으로 넘어가기 |
| **DLT(dead letter topic)** | 끝내 실패한 메시지를 모아 두는 토픽. 스프링의 기본 이름은 `원래토픽-dlt` |
| **백오프(backoff)** | 재시도 사이의 간격. 보통 점점 늘려요 |
| **카프카 트랜잭션** | 여러 토픽에 쓰기와 오프셋 커밋을 **한 덩어리**로 묶는 기능 |
| **read_committed** | 커밋된 트랜잭션의 메시지만 읽겠다는 컨슈머 설정 |
| **exactly-once** | 읽고 → 처리하고 → 쓰는 일이 **결과적으로 한 번**만 반영되는 것 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

RabbitMQ는 실패한 메시지 하나만 돌려보낼 수 있었어요([[17-03_Spring_AMQP_RabbitMQ|17-03]]). 카프카의 일반 그룹은 그럴 수 없어요. "어디까지 읽었다"는 번호 하나뿐이라 2번이 실패하면 고를 수 있는 길이 이것뿐이에요.

- 2번을 **성공할 때까지** 다시 한다 → 3번부터 줄줄이 기다려요
- 2번을 **건너뛴다** → 메시지를 잃어요
- 2번을 **다른 토픽에 적어 두고** 넘어간다 → 순서가 바뀌어요

예전에는 리스너마다 `try-catch`로 셋 중 하나를 직접 짰어요. 카프카의 에러 처리는 결국 **무엇을 포기할지** 고르는 일이에요.

**해결 아이디어**: 고르기만 하면 되게 만들자. 재시도 횟수, 간격, 옮겨 놓을 토픽을 설정으로 받는다.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 주문 줄 맨 앞 손님의 카드가 안 돼요.
> - **블로킹 재시도**: "다시 해 볼게요"를 계속해요. 뒤의 손님이 모두 기다려요
> - **논블로킹 재시도**: "옆에서 잠깐 기다려 주시면 1분 뒤에 다시 해 드릴게요." 줄은 계속 가지만 그 손님은 뒷사람보다 늦게 받아요
> - **DLT**: 끝내 안 되면 연락처를 적어 두고 점장이 나중에 봐요
>
> **비유와 실제가 다른 점**: 손님은 한 명이지만 메시지는 **복사본**이 옮겨 가요. 원래 토픽에는 실패한 메시지가 그대로 남아 있어요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 재시도의 두 갈래

```mermaid
flowchart TB
    F["2번 처리 실패"] --> Q{"뒤의 메시지가<br/>기다려도 되나?"}
    Q -->|"된다 · 순서가 중요"| B["블로킹 재시도<br/>DefaultErrorHandler"]
    Q -->|"안 된다 · 순서 상관없음"| N["논블로킹 재시도<br/>@RetryableTopic"]
    B -->|"한도 초과"| D["orders-dlt"]
    N --> R1["orders-retry-500"] --> R2["orders-retry-1000"] --> D
```

| | 블로킹 | 논블로킹 |
|---|---|---|
| 순서 | **지켜져요** | 깨져요 |
| 뒤 메시지 | 기다려요 | 바로 처리돼요 |
| 기다릴 수 있는 시간 | 짧게(몇 초) | 길게(몇 분, 몇 시간) |
| 알맞은 실패 | 잠깐의 네트워크 끊김 | 외부 서비스의 긴 장애 |

### 4.2 다시 해도 소용없는 실패

금액이 음수인 주문은 백 번 해도 실패해요. 이런 예외는 재시도 목록에서 **빼서** 곧장 DLT로 보내요. 재시도는 "시간이 지나면 나아질 실패"에만 써요.

### 4.3 카프카 트랜잭션이 묶어 주는 것

"`in`에서 읽고 → 처리하고 → `out`에 쓴다"를 생각해 봐요. 쓰기와 오프셋 커밋이 따로면 그 사이에 죽었을 때 `out`에 두 번 써요. 카프카 트랜잭션은 **둘을 함께** 커밋해요.

```mermaid
flowchart LR
    I["토픽 in"] --> L["리스너"]
    subgraph TX["카프카 트랜잭션 하나"]
        O["토픽 out에 쓰기"]
        C["in의 오프셋 커밋"]
    end
    L --> O & C
    L -.->|"묶이지 않음"| DB[("DB 저장 · 메일 · 외부 API")]
```

**그림 오른쪽 아래가 핵심이에요.** exactly-once는 **카프카에서 읽어 카프카에 쓸 때만** 성립해요. DB 저장이나 메일 발송은 여전히 두 번 일어날 수 있어요.

### 4.4 DB와 함께라면

DB 트랜잭션과 카프카 트랜잭션은 서로 다른 시스템의 것이라 **동시에** 커밋할 수 없어요. 스프링은 순서를 정해 줄 뿐이에요. DB를 먼저 커밋하고, 이어서 카프카를 커밋해요.

| 언제 잘못되나 | DB | 카프카 | 결과 |
|---|---|---|---|
| 메서드 안에서 예외 | 롤백 | 롤백 | 안전해요 |
| DB 커밋 실패 | 롤백 | 롤백 | 안전해요 |
| **DB 커밋 뒤, 카프카 커밋 전** | **저장됨** | 알 수 없음 | **어긋나요** |

마지막 칸을 없애는 방법이 [[17-09_신뢰성_패턴_아웃박스|17-09]]의 아웃박스예요.

---

## 5. 🟡 코드로 보기

메시지 다섯 건(`1`, `실패2`, `3`, `잘못4`, `5`)을 파티션 하나에 넣고 리스너가 `실패2`와 `잘못4`에서 예외를 던지게 했어요.

### 5.1 아무것도 하지 않으면 (실행 확인)

```text
 197ms 받음 1
 198ms 받음 실패2
 701ms 받음 실패2      ← 두 번째
 …
4768ms 받음 실패2      ← 열 번째. 로그 한 줄 남기고 포기
5277ms 받음 3          ← 3번은 5초를 기다렸어요
5277ms 받음 잘못4
```

기본값은 **모두 10번 시도한 뒤 로그만 남기고 건너뛰기**예요. 메시지는 사라진 셈이에요.

그런데 기본 간격은 **0ms**인데 왜 0.5초씩 걸릴까요? 다시 읽으려고 위치를 되돌리면, 이미 브로커에 보내 둔 읽기 요청이 돌아올 때까지 기다리기 때문이에요. 그 요청의 최대 대기 시간이 `fetch.max.wait.ms`, 기본 500ms예요. 50ms로 줄이니 간격도 57ms쯤으로 줄었어요.

### 5.2 블로킹 재시도와 DLT (실행 확인)

```java
@Bean
DefaultErrorHandler errorHandler(KafkaTemplate<Object, Object> template) {
    var backOff = new ExponentialBackOff(300, 2);        // 300ms, 600ms, 1200ms
    backOff.setMaxAttempts(3);                            // 다시 하기 3번 (처음까지 모두 4번)
    var handler = new DefaultErrorHandler(new DeadLetterPublishingRecoverer(template), backOff);
    handler.addNotRetryableExceptions(IllegalArgumentException.class);   // 해도 소용없는 실패
    return handler;
}
```

빈으로 등록하면 Boot가 리스너에 끼워 줘요.

```text
 218ms 받음 실패2
 722ms 받음 실패2
1331ms 받음 실패2
2543ms 받음 실패2
3076ms DLT 실패2         ← 네 번 만에 orders-dlt로
3082ms 받음 3             ← 역시 3초를 기다림
3082ms 받음 잘못4
3602ms DLT 잘못4         ← 재시도 없이 바로
```

DLT로 간 메시지에는 **사연이 헤더로** 붙어요.

| 헤더 | 값 |
|---|---|
| `kafka_dlt-original-topic` · `-partition` · `-offset` | 원래 있던 자리 |
| `kafka_dlt-original-consumer-group` | 실패한 그룹 |
| `kafka_dlt-exception-cause-fqcn` | `cafe.App$PayErr` |
| `kafka_dlt-exception-message` | `… threw exception; 결제 실패` |

`exception-fqcn`은 늘 `ListenerExecutionFailedException`이에요. 진짜 원인은 `cause-fqcn`에서 봐요.

### 5.3 논블로킹 재시도 (실행 확인)

```java
@RetryableTopic(attempts = "4", backOff = @BackOff(delay = 500, multiplier = 2),
                exclude = IllegalArgumentException.class)
@KafkaListener(topics = "orders", groupId = "kitchen")
void on(String order) { … }

@DltHandler
void dead(String order, @Header(KafkaHeaders.RECEIVED_TOPIC) String topic) {
    alert.send("처리 실패", order);
}
```

`@BackOff`는 `org.springframework.kafka.annotation`의 것이에요. Spring Kafka 4.0에서 Spring Retry 의존을 없애면서 새로 만들었어요.

```text
 215ms 받음 실패2 @orders
 740ms 받음 실패2 @orders-retry-500
 748ms 받음 3     @orders               ← 0.5초 만에. 재시도가 끝나기를 기다리지 않음
 748ms 받음 잘못4 @orders
1270ms DLT  잘못4 @orders-dlt
1273ms 받음 5     @orders
1768ms 받음 실패2 @orders-retry-1000
3774ms 받음 실패2 @orders-retry-2000
4297ms DLT  실패2 @orders-dlt
```

토픽 네 개(`orders-retry-500`, `-1000`, `-2000`, `orders-dlt`)가 **저절로** 생겼어요. 대신 `실패2`의 재시도가 `3`과 `5`보다 늦어요. "주문됨"이 재시도 토픽에 있는 동안 "취소됨"이 먼저 처리될 수 있다는 뜻이에요.

### 5.4 읽고 처리하고 쓰기를 한 덩어리로 (실행 확인)

```yaml
spring.kafka:
  producer.transaction-id-prefix: cafe-      # 이 한 줄로 카프카 트랜잭션이 켜져요
  consumer.isolation-level: read_committed   # 받는 쪽도 바꿔야 의미가 있어요
```

```java
@KafkaListener(topics = "in", groupId = "relay")
void relay(String order) {
    kafka.send("out", order + "!");            // 리스너가 끝나면 오프셋과 함께 커밋
    audit(order);                               // 여기서 예외가 나면 send도 없던 일
}
```

`b`를 보낸 뒤 두 번 실패하고 세 번째에 성공하게 했어요.

| `out`을 읽는 쪽 | 본 것 |
|---|---|
| `read_uncommitted` (기본값) | `a!` `b!` `b!` `b!` |
| `read_committed` | `a!` `b!` |

실패한 두 번의 `b!`도 **토픽에는 적혀 있어요.** 읽는 쪽이 걸러 줄 뿐이에요. 생산자만 트랜잭션을 켜고 소비자를 그대로 두면 아무 효과가 없어요.

이 설정을 켜면 트랜잭션 **밖에서** 부른 `send()`는 `No transaction is in process` 예외가 나요. `executeInTransaction(ops -> …)`으로 감싸거나 `@Transactional` 안에서 불러요.

### 5.5 DB와 함께 쓰기 (실행 확인)

카프카 트랜잭션을 켜지 않으면 `send()`는 DB 롤백과 상관없이 날아가요.

```java
@Transactional
public void place(String name) {
    db.sql("insert into orders values(?)").param(name).update();
    kafka.send("orders", name);
    if (name.equals("fail")) throw new IllegalStateException("포인트 부족");
}
```

| 설정 | DB에 남은 것 | `read_committed`가 받은 것 |
|---|---|---|
| 카프카 트랜잭션 없음 | ok | ok, **fail** ← 없는 주문이 방송됨 |
| 카프카 트랜잭션 + 트랜잭션 관리자 두 개 | ok | ok |

두 번째 줄을 얻으려면 관리자를 직접 정해야 해요(이유는 7장 함정 1).

```java
@Bean @Primary
JdbcTransactionManager transactionManager(DataSource dataSource) {          // @Transactional의 기본
    return new JdbcTransactionManager(dataSource);
}
@Bean
KafkaTransactionManager<?, ?> kafkaTransactionManager(ProducerFactory<?, ?> pf) {   // 리스너 컨테이너용
    return new KafkaTransactionManager<>(pf);
}
```

그럼 4.4의 마지막 칸은 정말 일어날까요? `send()` 직후 브로커를 멈추고 커밋하게 했어요.

```text
stop → TimeoutException: Timeout expired after 3000ms while awaiting EndTxn(true) …
DB = [ok, stop]                      ← 호출한 쪽은 예외를 받았는데 주문은 저장됨
read_committed 받음 stop             ← 브로커를 다시 켜니 메시지도 결국 커밋됨
```

손님은 "실패했습니다"를 보고 **다시 주문해요.** 그럼 주문이 두 개예요. 반대로 커밋 요청이 브로커에 닿기 전에 앱이 죽었다면 저장된 주문의 메시지가 영영 안 가요(이 경우는 실행해 보지 않았어요). 어느 쪽이든 카프카 트랜잭션으로는 막을 수 없어요.

### 5.6 테스트 (실행 확인)

```java
@SpringBootTest(properties = "spring.kafka.consumer.auto-offset-reset=earliest")
@EmbeddedKafka(topics = "orders", partitions = 1,
               bootstrapServersProperty = "spring.kafka.bootstrap-servers")
class OrderKafkaTest {
    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired Kitchen kitchen;

    @Test
    void 주문이_주방에_닿는다() {
        kafka.send("orders", "order-1", "라떼");
        await().atMost(Duration.ofSeconds(10))
               .untilAsserted(() -> assertThat(kitchen.got).containsExactly("라떼"));
    }
}
```

컴파일부터 끝까지 6.5초 걸렸어요. 도커가 필요 없어요.

| | `@EmbeddedKafka` | Testcontainers |
|---|---|---|
| 도커 | 필요 없어요 | 필요해요 |
| 브로커 버전 | 테스트 라이브러리의 버전 | 운영과 **같은 버전**을 골라요 |
| 연결 | `bootstrapServersProperty` | `@ServiceConnection`([[11-08_Testcontainers\|11-08]]) |
| 알맞은 때 | 리스너 배선, 재시도 규칙 | 트랜잭션, 브로커 설정, 배포 전 점검 |

메시지는 비동기로 오니 `Thread.sleep` 대신 **Awaitility**로 기다려요. `auto-offset-reset=earliest`를 빼면 리스너가 붙기 전에 보낸 메시지를 놓쳐 가끔 실패하는 테스트가 돼요.

### 5.7 관측성 (실행 확인)

```yaml
spring.kafka:
  template.observation-enabled: true
  listener.observation-enabled: true
```

기본은 **꺼져 있어요.** 켜면 보내기와 받기가 각각 관측 하나씩을 남겨요.

| 관측 이름 | 스팬 이름 | 주요 태그 |
|---|---|---|
| `spring.kafka.template` | `orders send` | `messaging.destination.name=orders`, `messaging.operation=publish` |
| `spring.kafka.listener` | `orders process` | `messaging.source.name=orders`, `messaging.kafka.consumer.group=kitchen` |

파티션과 오프셋은 값의 종류가 너무 많아 메트릭 태그가 아니라 **추적에만** 남는 값(high cardinality)으로 나가요. 4.2부터는 배치 리스너도 같은 태그를 써요. 예전 태그(`name`, `result`)로 만든 대시보드가 있다면 고쳐야 해요.

> [!example] 🧪 직접 해보기
> 1. 5.2에서 파티션을 3개로 늘리고, 실패한 메시지가 **다른 파티션**도 기다리게 하는지 보세요
> 2. 5.3의 `attempts`를 바꾸며 생기는 토픽 이름을 살펴보세요
> 3. 5.4에서 받는 쪽의 `isolation-level`을 지우고 `b!`가 몇 번 오는지 세어 보세요

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "예외를 던지면 카프카가 알아서 다시 준다"
> ✅ 다시 읽는 건 **스프링의 에러 처리기**예요. 그것도 모두 10번까지예요. 그 뒤엔 로그 한 줄만 남기고 지나가요.

> [!failure] ❌ 오해 2: "exactly-once를 켜면 중복 처리 걱정이 없다"
> ✅ 카프카에서 카프카로 갈 때만이에요. 리스너 안의 DB 저장, 메일, 외부 API는 재시도마다 다시 실행돼요. 멱등 처리는 여전히 필요해요.

> [!failure] ❌ 오해 3: "`@Transactional`이면 `send()`도 롤백된다"
> ✅ `transaction-id-prefix`가 없으면 아무 상관이 없어요. 5.5의 첫 줄처럼 없는 주문이 방송돼요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 카프카 설정 한 줄에 DB 롤백이 꺼졌다
> **증상**: `spring.kafka.producer.transaction-id-prefix`를 넣은 뒤로, 예외가 났는데도 DB에 주문이 남아요. 앱은 멀쩡히 뜨고 경고도 없어요.
> **원인**: 이 설정은 `KafkaTransactionManager` 빈을 만들어요. JDBC 자동 구성은 "트랜잭션 관리자가 **하나도 없을 때만**" DB용을 만들어서, 카프카 것을 보고 물러나요. 이제 `@Transactional`은 **카프카 트랜잭션만** 열고 닫아요.
>
> ```text
> 트랜잭션 관리자 = [kafkaTransactionManager]
> DB = [ok, fail]        ← fail은 예외로 끝난 주문
> ```
>
> JPA를 쓰면 다르게 나타나요. 관리자가 **둘 다** 생겨서 `NoUniqueBeanDefinitionException`이 나요. 시끄러운 만큼 차라리 나아요.
> **해결**: DB용 관리자를 직접 빈으로 등록하고 `@Primary`를 붙여요(5.5). "롤백되는지" 확인하는 테스트를 하나 두면 이런 사고를 바로 잡아요.

> [!warning] ⚠️ 함정 2: 블로킹 재시도로 긴 장애를 버틴다
> **증상**: 결제사가 10분 멈췄는데, 결제와 상관없는 주문까지 모두 멈추고 리밸런싱이 반복돼요.
> **원인**: 블로킹 재시도는 뒤의 메시지를 전부 세워요. 재시도 한 번의 간격이 `max.poll.interval.ms`(5분)를 넘으면 파티션까지 빼앗겨요.
> **해결**: 블로킹은 몇 초 안에 끝나게 하고, 더 긴 기다림은 `@RetryableTopic`으로 옮겨요. 순서가 꼭 필요하면 차라리 리스너를 **멈춰요**(`KafkaListenerEndpointRegistry`로 `pause()`).

> [!warning] ⚠️ 함정 3: DLT에 쌓이기만 한다
> **증상**: 몇 달 뒤 DLT에 수만 건이 있어요. 보관 기간이 지난 것은 이미 사라졌어요.
> **원인**: 옮겨 놓기만 하고 보는 사람이 없어요. 건너뛰는 것과 다를 게 없어요.
> **해결**: 한 건이라도 들어오면 알림을 울려요. DLT의 보관 기간은 원래 토픽보다 길게 잡고, 고친 뒤 원래 토픽으로 다시 보내는 도구를 **미리** 만들어요.

> [!warning] ⚠️ 함정 4: DLT로 보내는 것마저 실패한다
> **증상**: DLT 토픽이 없거나 권한이 없으면 같은 메시지를 끝없이 다시 받아요.
> **원인**: 옮기지 못했으니 넘어갈 수도 없어요. 기본은 한도가 없어요.
> **해결**: DLT를 배포 전에 만들고 권한을 확인해요. 4.2에는 이 실패의 상한을 정하는 `setMaxRecoveryFailures(int)`가 생겼어요. 단, 상한에 닿으면 `ERROR` 로그만 남기고 넘어가요.

**베스트 프랙티스**

- 예외를 두 무리로 나눠요. "기다리면 나을 것"과 "고쳐야 나을 것"
- 짧은 블로킹 재시도 → 긴 논블로킹 재시도 → DLT 순으로 겹쳐요. 순서가 필요한 토픽이면 가운데를 빼요
- 역직렬화 실패는 여기까지 오지도 못해요. `ErrorHandlingDeserializer`가 먼저예요([[17-04_Kafka_기초|17-04]])
- DB와 카프카를 함께 바꿔야 하면 트랜잭션을 겹치지 말고 **아웃박스**를 써요([[17-09_신뢰성_패턴_아웃박스|17-09]])

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 10번이라는 숫자 (펼치기)
> ```java
> // SeekUtils
> public static final int DEFAULT_MAX_FAILURES = 10;
> public static final FixedBackOff DEFAULT_BACK_OFF = new FixedBackOff(0, DEFAULT_MAX_FAILURES - 1);
> ```
>
> 다시 하기 9번에 처음 1번을 더해 10번이에요. `DefaultErrorHandler`의 기본 생성자는 옮겨 놓을 곳 없이(`recoverer = null`) 이 백오프만 써요. DLT는 `DeadLetterPublishingRecoverer`를 **직접 줄 때만** 생겨요.
>
> 목적지 이름은 `(cr, e) -> new TopicPartition(cr.topic() + "-dlt", cr.partition())`로 정해요. **원래와 같은 파티션 번호**로 보내니, DLT의 파티션 수를 원래 토픽과 같게 만드는 편이 좋아요.

> [!info]- 🔬 소스 코드로 확인 2 — 트랜잭션이면 에러 처리기가 빠진다 (펼치기)
> ```java
> private @Nullable CommonErrorHandler determineCommonErrorHandler() {
>     CommonErrorHandler common = getCommonErrorHandler();
>     if (common == null && this.transactionManager == null) {
>         common = new DefaultErrorHandler();
>     }
>     return common;
> }
> ```
>
> 카프카 트랜잭션을 켜면 기본 에러 처리기가 **없어요**. 에러 처리기가 예외를 삼키면 트랜잭션이 커밋돼 버리니까요. 대신 롤백한 뒤 `DefaultAfterRollbackProcessor`가 같은 10번 규칙으로 다시 읽게 해요. 트랜잭션 리스너에서 DLT를 쓰려면 이쪽에 `DeadLetterPublishingRecoverer`를 달아요.

> [!info]- 🔬 소스 코드로 확인 3 — DB 다음에 카프카 (펼치기)
> DB 트랜잭션 안에서 `send()`를 부르면 스프링은 카프카 트랜잭션을 열고 **동기화 콜백**으로 걸어 둬요([[08-11_트랜잭션_이벤트와_동기화|08-11]]에서 본 그 장치예요).
>
> ```java
> // ProducerFactoryUtils.KafkaResourceSynchronization
> protected void processResourceAfterCommit(KafkaResourceHolder<K, V> resourceHolder) {
>     resourceHolder.commit();                       // DB 커밋이 끝난 뒤에야 불려요
> }
> public void afterCompletion(int status) {
>     if (status == TransactionSynchronization.STATUS_COMMITTED) this.resourceHolder.commit();
>     else this.resourceHolder.rollback();
> }
> ```
>
> 이름이 `AfterCommit`이에요. 여기서 실패해도 DB는 되돌릴 수 없어요. 5.5의 결과가 이 두 줄에서 나와요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | Spring Kafka | 달라진 점 | 왜 |
> |---|---|---|
> | **4.0** | Spring Retry 의존 제거, `@Backoff` → `@BackOff` | Framework 7이 재시도를 품음([[03-10_회복탄력성_Retryable\|03-10]]) |
> | **4.0** | `EmbeddedKafkaRule`(JUnit 4)과 ZooKeeper 설정 제거 | 카프카가 KRaft만 지원 |
> | **4.1** | `RetryTopicConfigurationBuilder`의 기본이 `SINGLE_TOPIC` | `@RetryableTopic`과 맞춤 |
> | **4.2** | `setMaxRecoveryFailures` | DLT가 죽었을 때의 무한 반복 방지 |
> | **4.2** | 다른 파티션의 성공이 재시도 횟수를 지우던 버그 수정 | 실패가 DLT에 영영 못 가던 문제 |
> | **4.2** | 배치 리스너의 관측 태그 통일 | Prometheus 등록 오류 방지 |

> [!quote] 📜 설계 이야기
> 논블로킹 재시도는 카프카의 기능이 아니라 **토픽을 여러 개 쓰는 관습**이에요. 카프카에는 "나중에 줘"가 없으니, 기다림의 길이만큼 토픽을 따로 만들고 컨슈머가 시간이 될 때까지 멈춰 있어요. 사람들이 손으로 만들던 구조를 스프링이 `@RetryableTopic` 한 줄로 감쌌어요.
>
> 그래서 이 방식의 약점도 구조에서 그대로 나와요. 토픽이 늘고, 순서가 깨져요. 도구가 간단해졌다고 대가까지 사라진 건 아니에요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 기본은 10번 시도하고 로그만 남긴 뒤 건너뛰기예요. DLT는 직접 달아요.
> - 블로킹은 순서를, 논블로킹은 흐름을 지켜요. 둘 다는 안 돼요.
> - 카프카 트랜잭션은 "읽기 → 쓰기"만 묶고, 받는 쪽도 `read_committed`여야 해요.
> - DB 커밋이 먼저, 카프카 커밋이 나중. 그 사이는 비어 있어요.
> - `transaction-id-prefix`를 넣으면 DB용 트랜잭션 관리자부터 확인해요.
> - 🔑 **한 문장 암기**: "**순서를 지키려면 줄을 세우고, 흐름을 지키려면 옆으로 뺀다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[17-04_Kafka_기초|17-04 Kafka 기초]], [[08-11_트랜잭션_이벤트와_동기화|08-11 트랜잭션 이벤트]], [[03-10_회복탄력성_Retryable|03-10 재시도와 동시 실행 제한]]
- 이 장과 이어지는 개념: [[17-09_신뢰성_패턴_아웃박스|17-09 아웃박스와 멱등 컨슈머]], [[08-13_분산_트랜잭션_개념|08-13 분산 트랜잭션]], [[20-09_MSA_관측성|20-09 분산 추적]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** `new ExponentialBackOff(1000, 2)`에 `setMaxAttempts(4)`예요. 한 메시지가 끝내 실패하면 리스너는 몇 번 불리고, 뒤의 메시지는 적어도 몇 초를 기다릴까요?

> [!success]- 정답과 해설
> 다시 하기 4번에 처음 1번, **모두 5번**이에요. 간격은 1 + 2 + 4 + 8 = **15초** 이상이에요. 초당 한 건씩 깨진 메시지가 오면 컨슈머는 영영 따라잡지 못해요.

**문제 2. (설계)** 재고 이벤트는 순서가 중요하고, 영수증 메일은 중요하지 않아요. 두 컨슈머의 실패 처리를 각각 어떻게 할까요?

> [!success]- 정답과 해설
> 재고는 **짧은 블로킹 재시도 뒤 DLT**예요. DLT에 한 건 빠지면 그 상품의 뒷이야기가 어긋나니 곧바로 알림을 울려요. 메일은 `@RetryableTopic`으로 1분, 10분, 1시간처럼 길게 재시도해요. 둘이 같은 토픽을 읽더라도 그룹이 다르니 따로 정할 수 있어요.

**문제 3. (디버깅)** 카프카 트랜잭션을 켠 뒤 DLT로 가던 메시지가 더는 가지 않고 로그만 남아요. `DefaultErrorHandler` 빈은 없고, 예전엔 팩토리 커스터마이저로 기본 처리기를 쓰고 있었어요. 무엇을 봐야 할까요?

> [!success]- 정답과 해설
> 트랜잭션이 켜지면 기본 에러 처리기 대신 `DefaultAfterRollbackProcessor`가 재시도를 맡아요(8장 2번). 그쪽의 기본 동작은 로그만 남기기예요. `new DefaultAfterRollbackProcessor<>(new DeadLetterPublishingRecoverer(template), backOff)`를 빈으로 등록해요. 그리고 DLT로 보내는 것도 트랜잭션 안에서 일어나는지 확인해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 카프카 컨슈머에서 처리에 실패한 메시지는 어떻게 다루나요?
> 일시적인 실패는 짧은 간격으로 제자리에서 재시도하고, 오래 걸리는 장애는 재시도 토픽으로 옮겨 뒤의 메시지를 막지 않게 합니다. 재시도해도 소용없는 예외는 바로 DLT로 보냅니다. DLT에는 알림을 걸고 재처리 수단을 마련합니다.
> ↳ **꼬리 질문**: 재시도 토픽의 단점은? → 같은 키의 뒤 메시지가 먼저 처리되어 순서가 깨집니다. 순서가 중요하면 블로킹 재시도를 사용합니다.

> [!question]- Q. 카프카의 exactly-once는 무엇을 보장하나요?
> 카프카에서 읽고 처리해 카프카에 쓰는 과정에서, 결과 메시지와 오프셋 커밋을 하나의 트랜잭션으로 묶어 한 번만 반영되게 합니다. 읽는 쪽이 read_committed여야 합니다. DB나 외부 API 호출은 범위 밖이므로 멱등하게 구현해야 합니다.

> [!question]- Q. DB 저장과 카프카 발행을 원자적으로 처리할 수 있나요?
> 카프카 트랜잭션을 DB 트랜잭션에 동기화하면 메서드 안의 실패는 함께 롤백됩니다. 하지만 DB를 커밋한 뒤 카프카를 커밋하므로 그 사이에 장애가 나면 어긋납니다. 원자성이 필요하면 같은 DB 트랜잭션에 이벤트를 저장하고 나중에 발행하는 아웃박스 패턴을 사용합니다.
> ↳ **꼬리 질문**: 아웃박스를 쓰면 중복은 없나요? → 발행 후 표시 전에 죽으면 다시 발행하므로 중복이 가능합니다. 컨슈머가 멱등해야 합니다.

---

## ✅ 셀프 체크

- [ ] 아무 설정이 없을 때 실패한 메시지의 운명을 순서대로 말할 수 있다
- [ ] 블로킹과 논블로킹 재시도를 고르는 기준을 설명할 수 있다
- [ ] 카프카 트랜잭션을 켠 앱에서 DB용 트랜잭션 관리자를 확인했다
- [ ] DB 커밋과 카프카 커밋 사이에 생기는 일을 그릴 수 있다

## 📚 참고 자료

- [Spring for Apache Kafka: Handling Exceptions](https://docs.spring.io/spring-kafka/reference/kafka/annotation-error-handling.html) · [Non-Blocking Retries](https://docs.spring.io/spring-kafka/reference/retrytopic.html) · [Transactions](https://docs.spring.io/spring-kafka/reference/kafka/transactions.html) · [What's New](https://docs.spring.io/spring-kafka/reference/whats-new.html)
- 소스 대조: `spring-kafka` 4.2.1 — `SeekUtils`, `DefaultErrorHandler`, `DeadLetterPublishingRecoverer`, `KafkaMessageListenerContainer`, `ProducerFactoryUtils` · Boot 4.2.1 — `KafkaAutoConfiguration`, `DataSourceTransactionManagerAutoConfiguration`
- 실행 확인(Kafka 4.4.0 컨테이너, H2): `k5`(기본 처리, DLT, 재시도 토픽, 트랜잭션), `k6`(읽기 대기 시간, 브로커 멈춤, 관측), `k7`(`@EmbeddedKafka`), `j1`(JPA와 함께 쓸 때의 관리자)
- 함정 2의 리스너 멈춤, 함정 4, `DefaultAfterRollbackProcessor`에 DLT 달기, 커밋 전에 앱이 죽는 경우는 실행하지 않고 문서와 소스로 확인했어요

---

⬅️ 이전: [[17-04_Kafka_기초|17-04 Spring for Apache Kafka 1]] · 🗺 [[17-00_메시징과_이벤트_개요|파트 지도]] · ➡️ 다음: [[17-06_Spring_for_Apache_Pulsar|17-06 Spring for Apache Pulsar]]
