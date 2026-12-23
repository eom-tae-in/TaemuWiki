---
id: "17-08"
title: "Spring Cloud Stream과 Spring Cloud Function"
part: "17 메시징과 이벤트 기반 아키텍처"
track: "메시징·배치"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Cloud 2026.0 (Stream 5.1 · Function 5.1) · Spring Boot 4.2 (예제는 Cloud 2026.0.1 · Boot 4.2.1 · Kafka 4.4.0 · RabbitMQ 4.4 컨테이너에서 실행 확인)"
tags: [spring, spring/messaging]
---

# 17-08. Spring Cloud Stream과 Spring Cloud Function

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 브로커 종류와 상관없이 메시지 처리 코드를 작성할 수 있을까?
>
> 이 장을 마치면,
> - `Supplier`, `Function`, `Consumer` 빈으로 메시지 처리기를 만들 수 있어요
> - 의존성 하나만 바꿔 카프카와 RabbitMQ를 오갈 수 있어요
> - 그룹, 파티션, DLQ를 설정으로 정하고 **기본값의 함정**을 피할 수 있어요
> - 같은 함수를 HTTP와 AWS Lambda로도 내보낼 수 있어요
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[17-03_Spring_AMQP_RabbitMQ|17-03 RabbitMQ]], [[17-04_Kafka_기초|17-04 Kafka 기초]] · 📌 기준 Spring Cloud 2026.0 · Boot 4.2 (확인 2026-12-23)

> **한 줄 요약**: 업무는 **평범한 함수**로 쓰고, 어느 브로커의 어느 토픽과 잇는지는 **설정**으로 정해요. 코드는 브로커를 모르지만, **사람은 여전히 브로커를 알아야** 해요.

🗺 **지금 어디쯤?** `메시징·배치` › `17 메시징과 이벤트 기반 아키텍처` › **Cloud Stream** — [[17-03_Spring_AMQP_RabbitMQ|17-03]]부터 브로커마다 템플릿과 리스너가 따로 있었어요. 이번엔 그 위에 한 겹을 더 씌워요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **바인더(binder)** | 브로커마다 하나씩 있는 연결 부품. 콘센트 변환 플러그예요 |
| **바인딩(binding)** | 함수의 입구나 출구를 토픽 하나에 이은 것 |
| **목적지(destination)** | 카프카의 토픽, RabbitMQ의 익스체인지를 함께 부르는 말 |
| **그룹(group)** | 일을 나눠 갖는 인스턴스들의 이름 |
| **StreamBridge** | 함수 밖(컨트롤러 같은 곳)에서 메시지를 보낼 때 쓰는 도구 |
| **함수 합성** | `cook|stamp`처럼 두 함수를 이어 하나로 만드는 것 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

같은 일을 하는 리스너인데 모양이 달라요.

```java
@KafkaListener(topics = "orders", groupId = "kitchen")
@SendTo("receipts")
Receipt cook(OrderPlaced o) { … }

@RabbitListener(queues = "orders.kitchen")
@SendTo("receipts/done")
Receipt cook(OrderPlaced o) { … }
```

안쪽의 `…`는 똑같아요. 그런데 테스트하려면 브로커를 띄워야 하고, 브로커를 바꾸면 모든 리스너를 고쳐야 해요.

**해결 아이디어**: `cook`은 원래 `OrderPlaced`를 받아 `Receipt`를 돌려주는 **함수**다. 자바에는 이미 `Function<OrderPlaced, Receipt>`라는 이름이 있다. 나머지는 모두 바깥으로 빼자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 바리스타는 "주문서를 받아 음료를 낸다"만 알아요. 주문서가 종이로 오든, 키오스크로 오든, 전화로 오든 **받아 적는 사람**(바인더)이 같은 모양의 주문서로 바꿔 줘요.
>
> **비유와 실제가 다른 점**: 주문 방법이 바뀌면 손님의 행동도 달라져요. 전화 주문은 줄을 서지 않죠. 마찬가지로 브로커를 바꾸면 **순서와 나누는 방식이 달라져요.** 코드가 그대로라고 동작까지 그대로는 아니에요(4.3).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 함수 셋이면 충분해요

| 자바 타입 | 하는 일 | 바인딩 |
|---|---|---|
| `Supplier<T>` | 만들어 내보내기 | 출구만 (`이름-out-0`) |
| `Function<T, R>` | 받아서 바꿔 내보내기 | 입구와 출구 |
| `Consumer<T>` | 받아서 끝내기 | 입구만 (`이름-in-0`) |

```mermaid
flowchart LR
    T1[["토픽 orders"]] -->|"cook-in-0"| F["Function cook<br/>주문 → 영수증"]
    F -->|"cook-out-0"| T2[["토픽 receipts"]]
    T2 -->|"bell-in-0"| C["Consumer bell"]
```

바인딩 이름은 **함수 이름 + 방향 + 번호**예요. 번호는 입구나 출구가 여럿일 때만 의미가 있고 보통 0이에요.

### 4.2 코드는 그대로, 바인더만 교체

아래 5장의 앱을 `spring-cloud-starter-stream-kafka`로 한 번, `-rabbit`으로 한 번 실행했어요. **자바 코드는 한 글자도 다르지 않아요.**

| 실험 | 카프카 | RabbitMQ |
|---|---|---|
| 주문 → 영수증 → 벨 | 같은 결과 | 같은 결과 |
| 실패 시 시도 횟수 | 3번 | 3번 |
| 시도 간격 | 1초, 2초 | 1초, 2초 |
| 매장별로 나눠 처리(파티션) | 강남·부산 / 홍대·제주 | 강남·부산 / 홍대·제주 |

RabbitMQ에는 원래 파티션이 없는데도 바인더가 큐 여러 개로 **흉내 내 줘요**.

### 4.3 그래도 달라지는 것

그룹 이름을 같게 하고 인스턴스 두 개에 10건을 보냈어요.

| | 인스턴스 0 | 인스턴스 1 |
|---|---|---|
| RabbitMQ | 0 2 4 5 6 8 | 1 3 7 9 |
| 카프카 | **전부** | 없음 |

바인더가 만든 카프카 토픽은 파티션이 **하나**였고, 파티션 하나는 한 명만 읽으니까요([[17-04_Kafka_기초|17-04]]). 추상화는 코드의 모양을 맞춰 줄 뿐 브로커의 성질까지 바꾸지는 못해요.

---

## 5. 🟡 코드로 보기

### 5.1 준비

```groovy
dependencyManagement {
    imports { mavenBom 'org.springframework.cloud:spring-cloud-dependencies:2026.0.1' }
}
dependencies {
    implementation 'org.springframework.cloud:spring-cloud-starter-stream-kafka'   // 또는 -rabbit
    testImplementation 'org.springframework.cloud:spring-cloud-stream-test-binder'
}
```

### 5.2 함수와 바인딩 (실행 확인)

```java
@Bean
Function<OrderPlaced, Receipt> cook() {
    return order -> new Receipt(order.id(), order.drink() + " 완성");
}

@Bean
Function<Receipt, Receipt> stamp() {
    return receipt -> new Receipt(receipt.id(), receipt.text() + " ✔");
}

@Bean
Consumer<Receipt> bell() {
    return receipt -> screen.show(receipt);
}
```

```yaml
spring:
  cloud:
    function:
      definition: cook|stamp;bell            # | 는 이어 붙이기, ; 는 따로따로
    stream:
      bindings:
        cookstamp-in-0:                      # 합성하면 이름도 이어 붙어요
          destination: orders
          group: kitchen
        cookstamp-out-0:
          destination: receipts
        bell-in-0:
          destination: receipts
          group: bell
```

```text
bell = [Receipt[id=1, text=라떼 완성 ✔], Receipt[id=2, text=모카 완성 ✔]]
```

함수 빈이 하나뿐이면 `definition`을 생략해도 돼요. 둘 이상이면 **꼭** 적어요.

### 5.3 함수 밖에서 보내기 (실행 확인)

웹 요청처럼 "누가 부를 때" 보내야 하면 `StreamBridge`를 써요.

```java
@PostMapping("/orders")
ResponseEntity<Void> place(@RequestBody OrderPlaced order) {
    streamBridge.send("orders", order);          // 바인딩 이름, 없으면 목적지 이름으로 봐요
    return ResponseEntity.accepted().build();
}
```

반대로 `Supplier` 빈은 **아무도 부르지 않아도 1초마다** 저절로 불려요. 실험에서도 0초, 1.1초, 2.1초, 3.2초에 불렸어요. 요청에 답하는 용도가 아니라 "주기적으로 재고를 알리기" 같은 데 써요.

### 5.4 실패와 DLQ (실행 확인)

늘 예외를 던지는 `Consumer`로 두 가지를 비교했어요.

```yaml
spring.cloud.stream:
  bindings.pay-in-0: { destination: pay, group: pay }
  kafka.bindings.pay-in-0.consumer.enable-dlq: true          # 카프카
  # rabbit.bindings.pay-in-0.consumer.auto-bind-dlq: true     # RabbitMQ
  # rabbit.bindings.pay-in-0.consumer.republish-to-dlq: true   # 예외 정보도 헤더로
```

| | DLQ 켬 | DLQ 없음(기본) |
|---|---|---|
| 시도 | 3번(1초, 2초 간격) | 3번 |
| 그 뒤 | DLQ로 | **버려짐**. 앱을 다시 켜도 오지 않았어요 |

DLQ의 이름과 헤더는 브로커마다 달라요.

| | 카프카 | RabbitMQ |
|---|---|---|
| 이름 | `error.<목적지>.<그룹>` | `<목적지>.<그룹>.dlq` |
| 원래 자리 | `x-original-topic`, `-partition`, `-offset` | `x-original-exchange`, `x-original-routingKey` |
| 예외 | `x-exception-message`, `-fqcn` | `x-exception-message` |

**설정의 앞부분도 달라요.** `bindings.…`는 공통이고, `kafka.bindings.…`와 `rabbit.bindings.…`는 브로커 전용이에요. 전용 설정이 늘어날수록 "바꿔 끼울 수 있다"는 말은 희미해져요.

### 5.5 같은 매장은 같은 인스턴스로 (실행 확인)

```yaml
spring.cloud.stream.bindings:
  order-out:
    destination: orders
    producer: { partition-key-expression: payload.store, partition-count: 2 }
  part-in-0:
    destination: orders
    group: kitchen
    consumer: { partitioned: true, instance-count: 2, instance-index: 0 }   # 둘째 인스턴스는 1
```

`instance-index`를 인스턴스마다 다르게 줘야 해요. RabbitMQ 바인더에서는 이 번호로 어느 큐를 읽을지 정하니 **빠뜨리거나 겹치면** 어떤 파티션은 아무도 읽지 않아요. 카프카는 브로커가 알아서 나눠 주는 기본 방식이면 필요 없어요.

### 5.6 브로커 없이 테스트하기 (실행 확인)

```java
@SpringBootTest
@EnableTestBinder
class KitchenTest {
    @Autowired InputDestination input;
    @Autowired OutputDestination output;

    @Test
    void 주문을_만들어_영수증으로_내보낸다() {
        input.send(new GenericMessage<>("""
                {"id":1,"drink":"라떼"}""".getBytes()), "orders");

        Message<byte[]> receipt = output.receive(1000, "receipts");
        assertThat(new String(receipt.getPayload())).contains("라떼 완성");
    }
}
```

바인딩과 JSON 변환까지 확인하면서 도커도 브로커도 필요 없어요. 업무 규칙만 볼 거면 더 간단해요. `cook().apply(order)`를 바로 불러요. **함수니까요.**

### 5.7 같은 함수를 HTTP와 Lambda로 (실행 확인)

Spring Cloud Function은 이 함수 모델의 **뿌리**예요. 메시지 말고 다른 입구도 붙일 수 있어요.

`spring-cloud-starter-function-web`만 넣으면 컨트롤러 없이 이렇게 돼요.

```text
POST /cook        {"id":1,"drink":"라떼"}  → 200 {"id":1,"text":"라떼 완성"}
POST /cook,text   {"id":1,"drink":"라떼"}  → 200 1번 라떼 완성              ← 쉼표로 합성
GET  /menu                                  → 200 라떼, 모카                 ← Supplier
```

`spring-cloud-function-adapter-aws`를 넣으면 `FunctionInvoker`가 Lambda의 입구가 돼요. 로컬에서 직접 불러 봤어요.

```java
var invoker = new FunctionInvoker("cook");
invoker.handleRequest(input, output, null);      // {"id":1,"text":"라떼 완성"}
```

> [!example] 🧪 직접 해보기
> 1. 5.2의 앱에서 의존성만 `-rabbit`으로 바꿔 실행해 보세요
> 2. `group`을 지우고 앱 두 개를 띄워 보세요. 벨이 몇 번 울리나요?
> 3. `definition`을 지우고 어떤 오류나 경고가 나는지 보세요

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Cloud Stream을 쓰면 브로커를 몰라도 된다"
> ✅ 순서, 파티션, 재전송, 보관 기간은 브로커의 성질 그대로예요. 4.3처럼 같은 코드가 다르게 나눠져요. 몰라도 되는 건 **API**뿐이에요.

> [!failure] ❌ 오해 2: "Cloud라는 이름이 붙었으니 클라우드가 필요하다"
> ✅ 노트북에서 카프카 하나만 띄워도 돼요. MSA가 아니어도 써요.

> [!failure] ❌ 오해 3: "예외를 던지면 메시지가 큐에 남는다"
> ✅ 기본은 세 번 해 보고 **버려요**. 카프카든 RabbitMQ든 같았어요. DLQ는 직접 켜야 해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 그룹을 안 적었더니 모두가 받고, 꺼지면 잃는다
> **증상**: 인스턴스를 두 대로 늘린 날부터 벨이 두 번 울려요. 배포 중에 온 주문은 아예 사라졌어요.
> **원인**: 그룹이 없으면 인스턴스마다 **이름 없는 임시 그룹**이 돼요. 실험 결과예요.
>
> | | 인스턴스 0 | 인스턴스 1 | 꺼진 동안 온 메시지 |
> |---|---|---|---|
> | 그룹 없음 | 10건 전부 | 10건 전부 | **못 받음** |
> | 그룹 있음(RabbitMQ) | 6건 | 4건 | 받음 |
>
> **해결**: 입구 바인딩에는 **언제나** `group`을 적어요. 일부러 모두에게 알릴 때(캐시 비우기 같은)만 비워요. 그룹이 없으면 DLQ도 켤 수 없어요.

> [!warning] ⚠️ 함정 2: 새 그룹이 옛날 메시지를 모두 읽는다
> **증상**: 그룹 이름을 바꿨더니 지난주 주문까지 다시 처리됐어요.
> **원인**: 카프카 바인더는 **이름 있는 새 그룹**이면 처음부터 읽어요. 카프카 자체의 기본값(`latest`)과 반대예요. 실험에서도 새로 만든 `kitchen` 그룹이 앞 실험의 10건까지 받았어요.
> **해결**: 원치 않으면 `kafka.bindings.<이름>.consumer.start-offset: latest`를 정하고, 그룹 이름은 함부로 바꾸지 않아요.

> [!warning] ⚠️ 함정 3: 재시도하는 동안 줄이 멈춘다
> **증상**: 한 건이 실패할 때마다 3초씩 처리가 멎어요.
> **원인**: 기본 재시도는 리스너 스레드에서 기다리는 **블로킹** 방식이에요(1초 + 2초).
> **해결**: 해도 소용없는 예외는 `retryable-exceptions`로 빼고, 긴 재시도는 DLQ로 보낸 뒤 따로 처리해요. `max-attempts: 1`이면 재시도 없이 바로 DLQ로 가요.

> [!warning] ⚠️ 함정 4: 사라질 부품에 기댄다
> **증상**: 업그레이드하니 제거 예정 경고가 쏟아져요.
> **원인**: Spring Cloud 2026.0에서 **리액티브 카프카 바인더**, **스키마 레지스트리**, Function의 **RSocket·gRPC 모듈**이 제거 예정이 됐어요. Pulsar 바인더도 Apache로 옮겨 갔어요([[17-06_Spring_for_Apache_Pulsar|17-06]]).
> **해결**: 새 코드에는 쓰지 않아요. 스키마는 브로커 쪽 레지스트리를 직접 써요.

**쓸까, 말까**

| 상황 | 추천 |
|---|---|
| 처리기 대부분이 "받아서 바꿔 내보내기" | Cloud Stream |
| 회사에 브로커가 둘 이상이고 팀이 여럿 | Cloud Stream |
| 같은 함수를 HTTP, Lambda로도 | Cloud Function |
| 카프카 트랜잭션, 수동 커밋, 재시도 토픽을 세밀하게 | `@KafkaListener` |
| 브로커가 하나고 바뀔 일이 없음 | 전용 라이브러리가 더 단순해요 |

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 재시도 기본값이 있는 곳 (펼치기)
> ```java
> // ConsumerProperties
> private int maxAttempts = 3;
> private int backOffInitialInterval = 1000;
> private int backOffMaxInterval = 10000;
> private double backOffMultiplier = 2.0;
> ```
>
> 브로커와 상관없는 공통 클래스에 있어요. 그래서 두 바인더의 간격이 똑같았어요. 메시지를 되돌려 받는 게 아니라 **앱 안에서** 다시 부르는 방식이에요.

> [!info]- 🔬 소스 코드로 확인 2 — 그룹이 없으면 DLQ도 없다 (펼치기)
> ```java
> // KafkaTopicProvisioner
> boolean anonymous = !StringUtils.hasText(group);
> Assert.isTrue(!anonymous || !properties.getExtension().isEnableDlq(),
>         "DLQ support is not available for anonymous subscriptions");
> ```
>
> 임시 그룹은 앱이 꺼지면 사라지니, 실패한 메시지를 "누구의 것"으로 남길 수 없어요. 조용히 무시하지 않고 **시작할 때** 멈춰 줘서 다행이에요.

> [!info]- 🔬 실행으로 확인 3 — 깨진 JSON이 줄을 막지 않는 이유 (펼치기)
> [[17-04_Kafka_기초|17-04]]에서는 깨진 메시지 하나가 컨슈머를 영원히 멈췄어요. 여기서는 깨진 값 다음에 온 정상 메시지를 잘 받았어요.
>
> 카프카 바인더는 카프카에서 값을 **바이트 그대로** 꺼내고, JSON 변환은 그 뒤에 프레임워크가 해요. 변환 실패도 함수의 예외처럼 재시도와 DLQ를 거치니 앞으로 나아갈 수 있어요. `use-native-decoding: true`로 바꾸면 이 보호가 사라지니 `ErrorHandlingDeserializer`가 다시 필요해요.

이 모두의 바닥에는 [[17-07_Spring_Integration_EIP|17-07]]의 Spring Integration이 있어요. 바인딩 하나는 채널 하나고, 바인더는 어댑터 두 개(들어오는 것과 나가는 것)를 만들어 주는 공장이에요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 달라진 점 | 왜 |
> |---|---|---|
> | **예전 (3.x까지)** | `@EnableBinding`, `@StreamListener`, `@Input`, `@Output` | 지금은 없어요. 블로그 글에 아직 많아요 |
> | **함수 방식** | `Function` 빈과 이름 규칙 | 업무 코드에서 스프링을 지우려고 |
> | **Cloud 2026.0** | Spring Cloud Bus가 Stream 프로젝트로 합쳐짐 | Bus는 Stream 위의 얇은 한 겹이라 |
> | **Cloud 2026.0** | 리액티브 카프카 바인더, 스키마 레지스트리 제거 예정 | 가상 스레드와 브로커별 도구로 대체 |

> [!quote] 📜 설계 이야기
> 처음의 Cloud Stream은 애노테이션으로 가득했어요. `@EnableBinding`을 붙이는 순간 업무 클래스가 스프링에 묶였죠. 함수 방식은 거꾸로 생각했어요. "**프레임워크를 알아야 하는 코드를 0줄로** 만들 수 없을까?" 자바 8의 `java.util.function`이 답이었어요.
>
> 덕분에 함수는 어디든 갈 수 있게 됐어요. 대신 연결 정보가 전부 설정으로 옮겨 가서, `cookstamp-in-0` 같은 **이름을 틀려도 컴파일러가 알려 주지 않아요.** 얻은 자유의 대가예요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 업무는 `Supplier`, `Function`, `Consumer`. 연결은 설정.
> - 바인딩 이름은 `함수이름-in-0`, `함수이름-out-0`.
> - 의존성만 바꾸면 브로커가 바뀌어요. 성질까지 같아지지는 않아요.
> - `group`은 늘 적어요. 없으면 모두가 받고, 꺼지면 잃어요.
> - 기본은 세 번 하고 버리기. DLQ를 켜요.
> - 🔑 **한 문장 암기**: "**코드는 브로커를 몰라도, 나는 알아야 한다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[17-03_Spring_AMQP_RabbitMQ|17-03 RabbitMQ]], [[17-05_Kafka_심화|17-05 Kafka 심화]], [[17-07_Spring_Integration_EIP|17-07 Spring Integration]]
- 이 장과 이어지는 개념: [[17-09_신뢰성_패턴_아웃박스|17-09 아웃박스와 멱등 컨슈머]], [[20-13_서버리스와_Spring_Cloud_Function|20-13 Spring Cloud Function]], [[20-03_Spring_Cloud_Config|20-03 Config와 Bus]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** `definition: a|b;c`일 때 바인딩 이름을 모두 적어 보세요. `a`와 `b`는 `Function`, `c`는 `Consumer`예요.

> [!success]- 정답과 해설
> `ab-in-0`, `ab-out-0`, `c-in-0`이에요. 합성한 함수는 **하나의 함수**라서 사이에 토픽이 생기지 않아요.

**문제 2. (설계)** 메뉴 가격이 바뀌면 **모든** 인스턴스가 캐시를 비워야 해요. 주문은 한 인스턴스만 처리해야 해요. 바인딩을 어떻게 정할까요?

> [!success]- 정답과 해설
> 가격 바인딩에는 `group`을 **적지 않아서** 모두가 받게 해요. 꺼져 있던 인스턴스는 메시지를 놓치지만 켜질 때 캐시가 비어 있으니 괜찮아요. 주문 바인딩에는 `group: kitchen`을 적어요.

**문제 3. (디버깅)** 카프카로 옮긴 뒤 인스턴스를 4대로 늘려도 처리 속도가 그대로예요. RabbitMQ에서는 늘리는 만큼 빨라졌어요. 무엇을 볼까요?

> [!success]- 정답과 해설
> 토픽의 파티션 수예요. 바인더가 저절로 만든 토픽은 파티션이 하나라 한 대만 일해요. 토픽을 미리 넉넉한 파티션으로 만들거나 프로듀서의 `partition-count`를 정하고, 순서가 필요한 단위로 키를 정해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring Cloud Stream은 무엇을 해결하나요?
> 메시지 처리 로직과 브로커 연결을 분리합니다. 로직은 Function 같은 자바 표준 함수로 작성하고, 바인더와 바인딩 설정으로 카프카나 RabbitMQ에 연결합니다. 덕분에 브로커 없이 테스트할 수 있고 같은 프로그래밍 모델을 여러 브로커에 적용할 수 있습니다.
> ↳ **꼬리 질문**: 브로커를 자유롭게 바꿀 수 있나요? → 코드는 유지되지만 순서, 파티셔닝, 재전송 특성은 달라지므로 설정과 동작을 다시 검증해야 합니다.

> [!question]- Q. 컨슈머 그룹을 지정하지 않으면 어떻게 되나요?
> 인스턴스마다 익명 그룹으로 구독해 모든 인스턴스가 같은 메시지를 받습니다. 구독이 영속적이지 않아 중단된 동안의 메시지는 받지 못하고 DLQ도 사용할 수 없습니다.

> [!question]- Q. 처리 중 예외가 발생하면 기본적으로 어떻게 동작하나요?
> 애플리케이션 안에서 1초부터 두 배씩 늘려 가며 총 세 번 시도하고, 그래도 실패하면 로그를 남기고 메시지를 버립니다. 유실을 막으려면 바인더별 DLQ 설정을 켜야 합니다.

---

## ✅ 셀프 체크

- [ ] 함수 이름만 보고 바인딩 이름을 적을 수 있다
- [ ] 그룹이 없을 때의 두 가지 문제를 말할 수 있다
- [ ] 카프카와 RabbitMQ의 DLQ 설정 이름을 구별할 수 있다
- [ ] 이 도구가 과한 상황을 하나 말할 수 있다

## 📚 참고 자료

- [Spring Cloud Stream 레퍼런스](https://docs.spring.io/spring-cloud-stream/reference/) · [Spring Cloud Function 레퍼런스](https://docs.spring.io/spring-cloud-function/reference/) · [Spring Cloud 2026.0 릴리스 노트](https://github.com/spring-cloud/spring-cloud-release/wiki/Spring-Cloud-2026.0-Release-Notes)
- 소스 대조: `spring-cloud-stream` 5.1.1 — `ConsumerProperties`, `StreamBridge` · `spring-cloud-stream-binder-kafka-core` 5.1.1 — `KafkaTopicProvisioner`
- 실행 확인(카프카와 RabbitMQ에서 같은 코드): `s1`(합성, 그룹, 파티션, 재시도와 DLQ, 깨진 JSON은 카프카만), `t1`(테스트 바인더), `w1`(HTTP, `FunctionInvoker`를 로컬에서 호출)
- 실제 AWS Lambda 배포, `use-native-decoding`, `retryable-exceptions`, `instance-index` 누락은 실행하지 않았어요

---

⬅️ 이전: [[17-07_Spring_Integration_EIP|17-07 Spring Integration]] · 🗺 [[17-00_메시징과_이벤트_개요|파트 지도]] · ➡️ 다음: [[17-09_신뢰성_패턴_아웃박스|17-09 신뢰성 패턴]]
