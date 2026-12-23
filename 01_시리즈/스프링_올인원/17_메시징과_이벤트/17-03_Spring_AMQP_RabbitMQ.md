---
id: "17-03"
title: "Spring AMQP와 RabbitMQ"
part: "17 메시징과 이벤트 기반 아키텍처"
track: "메시징·배치"
type: chapter
level: 실무
status: 완료
animation: 완료
star: false
verified: 2026-12-23
versions: "Spring AMQP 4.2 · Spring Boot 4.2 · RabbitMQ 4.4 (예제는 Boot 4.2.1 · Spring AMQP 4.2.1 · RabbitMQ 4.4.2 컨테이너에서 실행 확인)"
tags: [spring, spring/messaging]
---

# 17-03. Spring AMQP와 RabbitMQ 🎬

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: RabbitMQ로 작업 큐와 이벤트 분배를 구현하려면?
>
> 이 장을 마치면,
> - 익스체인지, 바인딩, 라우팅 키로 메시지를 **원하는 큐에만** 보낼 수 있어요
> - `RabbitTemplate`과 `@RabbitListener`로 주고받을 수 있어요
> - 실패한 메시지가 **무한 반복**되거나 **사라지는** 두 함정을 피할 수 있어요
> - 보낸 메시지가 정말 큐에 들어갔는지 확인할 수 있어요
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[17-01_메시징_기초|17-01 메시징 기초]], [[17-02_JMS와_메시징_추상화|17-02 메시징 추상화]] · 📌 기준 Spring AMQP 4.2 · RabbitMQ 4.4 (확인 2026-12-23)

> **한 줄 요약**: RabbitMQ에서는 큐에 직접 넣지 않고 **익스체인지에 주소(라우팅 키)를 적어** 보내요. 어느 큐로 갈지는 **바인딩**이 정해요. 그래서 보내는 쪽을 고치지 않고 받는 쪽을 늘릴 수 있어요.

🗺 **지금 어디쯤?** `메시징·배치` › `17 메시징과 이벤트 기반 아키텍처` › **RabbitMQ** — [[17-02_JMS와_메시징_추상화|17-02]]에서 JMS로 공통 모양을 익혔어요. 이번엔 언어를 가리지 않는 프로토콜, AMQP예요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **익스체인지(exchange)** | 메시지를 받아 어느 큐로 보낼지 정하는 **분류대** |
| **바인딩(binding)** | "이런 키면 이 큐로"라는 분류 규칙 |
| **라우팅 키(routing key)** | 메시지에 적힌 주소. 보통 `order.gangnam.placed`처럼 점으로 나눠요 |
| **프리페치(prefetch)** | 소비자가 확인(ack)하기 전에 **미리 받아 두는** 최대 개수 |
| **DLX** | 거부된 메시지가 옮겨 가는 익스체인지 |
| **쿼럼 큐(quorum queue)** | 여러 서버에 복제되는 큐 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

주문 서비스가 큐 이름을 직접 적어 보내면 이렇게 돼요.

```java
queue.send("kitchen", order);
queue.send("stats", order);
if (order.store().equals("강남")) queue.send("gangnam", order);        // 받는 쪽이 늘 때마다 여기를 고침
```

[[17-01_메시징_기초|17-01]]에서 떼어 내려던 결합이 **큐 이름**으로 다시 돌아왔어요.

**해결 아이디어**: 보내는 쪽은 "강남점에서 주문이 들어왔다"는 **사실만** 적고, 누가 받을지는 브로커 안의 규칙에 맡기자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 우체국 **분류대**예요. 편지에는 받는 사람 이름이 아니라 "강남구-음료-신규"라고만 적혀 있어요. 분류대에는 "강남구로 시작하면 이 상자", "신규면 저 상자" 같은 규칙표가 붙어 있고, 맞는 상자**마다 한 부씩 복사해** 넣어요.
>
> **비유와 실제가 다른 점**: 우체국은 주소가 틀리면 반송해 주지만, RabbitMQ는 맞는 상자가 없으면 **말없이 버려요**. 반송을 원하면 따로 신청해야 해요(7장).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 메시지가 갈라지는 길

![[17-03-exchange-routing.svg]]

1. **① 바인딩** — 큐 세 개가 각자 패턴으로 `cafe.orders`에 묶여 있어요.
2. **② `order.gangnam.placed`** — 세 패턴에 모두 맞아 세 큐에 한 부씩 들어가요.
3. **③ `order.busan.placed`** — 강남 큐에는 안 가요.
4. **④ `order.gangnam.cancelled`** — `placed`만 받는 주방에는 안 가요.
5. **⑤ `menu.changed`** — 맞는 큐가 없어 버려져요.

### 4.2 익스체인지 네 가지

| 타입 | 고르는 기준 | 어울리는 곳 |
|---|---|---|
| **direct** | 키가 **똑같을** 때 | 작업 종류별 큐 |
| **topic** | 키가 **패턴**에 맞을 때. `*`는 한 단어, `#`는 0개 이상 | 도메인 이벤트. 기본 추천 |
| **fanout** | 묻지 않고 **모두에게** | 캐시 비우기, 공지 |
| **headers** | 키 대신 **헤더 값** | 드물어요 |

이름이 빈 문자열인 **기본 익스체인지**도 있어요. 라우팅 키에 큐 이름을 적으면 그 큐로 가요. "큐에 바로 보내기"처럼 보이는 코드의 정체예요.

`*`와 `#`의 차이를 확인해 봤어요. `order.gangnam.vip.placed`(네 단어)는 `order.*.placed`에도 `order.gangnam.*`에도 안 맞고, `order.#`만 받았어요.

---

## 5. 🟡 코드로 보기

### 5.1 준비 — 4.2에서 스타터 이름이 바뀌었어요 (실행 확인)

```xml
<dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-rabbitmq</artifactId></dependency>
```

> [!warning] ⚠️ Boot 4.1까지 쓰던 `spring-boot-starter-amqp`는 뜻이 바뀌었어요
> | 스타터 | 4.1까지 | **4.2부터** |
> |---|---|---|
> | `spring-boot-starter-amqp` | RabbitMQ | 브로커를 가리지 않는 **AMQP 1.0** |
> | `spring-boot-starter-rabbitmq` | 없음 | **RabbitMQ** (이 장에서 쓰는 것) |
> | `spring-boot-starter-amqp-rabbitmq` | 없음 | RabbitMQ를 AMQP 1.0으로 |
>
> 이름이 그대로라 의존성은 문제없이 받아지는데 `RabbitTemplate`이 없다는 **컴파일 오류**가 나요. 인터넷 예제를 볼 때도 버전을 확인해요.

### 5.2 구조를 코드로 선언하기 (실행 확인)

```java
@Configuration
class RabbitTopology {
    @Bean TopicExchange orders() { return new TopicExchange("cafe.orders"); }

    @Bean Queue kitchen() {
        return QueueBuilder.durable("kitchen").quorum()
                .deadLetterExchange("cafe.dlx").deadLetterRoutingKey("kitchen").build();
    }
    @Bean Binding kitchenBinding(Queue kitchen, TopicExchange orders) {
        return BindingBuilder.bind(kitchen).to(orders).with("order.*.placed");
    }

    @Bean JacksonJsonMessageConverter converter() { return new JacksonJsonMessageConverter(); }
}
```

앱이 처음 연결할 때 Boot의 `RabbitAdmin`이 없는 것을 만들어요.

### 5.3 보내고 받기 (실행 확인)

```java
rabbitTemplate.convertAndSend("cafe.orders", "order.gangnam.placed", new Placed(1, "라떼"));
//                             익스체인지      라우팅 키                본문
```

```java
@RabbitListener(queues = "kitchen", concurrency = "2")
void cook(Placed event) { … }                             // 정상 반환 → ack, 예외 → 아래 7장
```

실제로 오간 모습이에요. 기본이 **디스크에 저장되는 메시지**(PERSISTENT)예요.

```text
본문 {"id":9,"menu":"…"}   헤더 {__TypeId__=cafe.Placed}   application/json   PERSISTENT
```

### 5.4 정말 들어갔나 — 발행자 확인 (실행 확인)

```yaml
spring.rabbitmq:
  publisher-confirm-type: correlated
  publisher-returns: true
  template.mandatory: true
```

```java
var correlation = new CorrelationData(orderId);
rabbitTemplate.convertAndSend("cafe.orders", key, event, correlation);
Confirm confirm = correlation.getFuture().get(3, TimeUnit.SECONDS);
```

| 상황 | `confirm.ack()` | `correlation.getReturned()` |
|---|---|---|
| 큐에 들어감 | `true` | `null` |
| 맞는 큐가 없음 | **`true`** | 반송된 메시지 (`NO_ROUTE`) |
| 익스체인지가 없음 | `false` | `null` |

가운데 줄을 보세요. 브로커는 "익스체인지까지는 잘 받았다"고 답해요. **ack만 보면 안 되고 반송도 봐야** 해요.

> [!example] 🧪 직접 해보기
> 1. `rabbitmq:4-management` 컨테이너를 켜고 관리 화면(15672)에서 익스체인지와 바인딩 그림을 보세요.
> 2. 리스너에서 예외를 던지고 1초 동안 몇 번 불리는지 세어 보세요.
> 3. `spring.rabbitmq.listener.simple.prefetch=1`로 바꿔 처리 시간을 비교해 보세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "큐에 보낸다"
> ✅ 언제나 **익스체인지**에 보내요. 큐 이름으로 보내는 코드도 기본 익스체인지를 거쳐요.

> [!failure] ❌ 오해 2: "소비자를 늘리면 순서대로 더 빨리 처리된다"
> ✅ 빨라지지만 **순서는 깨져요**. 순서가 필요하면 큐에 활성 소비자를 하나만 두는 `x-single-active-consumer`를 쓰거나, 처음부터 [[17-04_Kafka_기초|17-04]]의 Kafka를 검토해요.

> [!failure] ❌ 오해 3: "RabbitMQ는 읽으면 사라지니 다시 읽을 수 없다"
> ✅ 보통의 큐는 그래요. **스트림** 큐(`QueueBuilder.durable("order-log").stream()`)는 지워지지 않아요. 소비자 둘이 `x-stream-offset=first`로 읽자 **둘 다 처음부터 전부** 받았어요. 아주 많은 양을 다룬다면 전용 프로토콜의 `RabbitStreamTemplate`이 있어요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 예외 하나가 CPU를 태운다
> **증상**: 잘못된 메시지 하나에 로그가 초당 수백 줄씩 쌓여요.
> **원인**: 기본 동작이 **거부하고 다시 큐에 넣기**예요. 넣자마자 다시 받아서 또 실패해요. 1초에 **986번** 시도했어요.
> **해결**: 세 가지를 조합해요.
>
> | 방법 | 실험 결과 |
> |---|---|
> | 고칠 수 없는 오류는 `AmqpRejectAndDontRequeueException` | 1번 시도하고 DLQ로 |
> | 쿼럼 큐의 `deliveryLimit(3)` | 4번 시도하고 DLQ로 |
> | `listener.simple.retry.enabled=true` | 17, 219, 620, 1421ms에 간격을 두고 4번 |
>
> RabbitMQ 4의 쿼럼 큐는 따로 정하지 않아도 한도가 있어요. 그냥 두었더니 21번 만에 멈췄어요. 클래식 큐에는 없어요.

> [!warning] ⚠️ 함정 2: 재시도를 켰더니 메시지가 사라졌다
> **증상**: 재시도를 다 쓴 메시지가 큐에도 DLQ에도 없어요.
> **원인**: 재시도가 끝나면 Boot는 "거부하고 다시 넣지 말라"고 해요. 큐에 **DLX가 없으면 그대로 버려져요**. 실험에서도 남은 수가 0이었어요.
> **해결**: 재시도와 DLX는 **한 쌍**이에요. 큐를 만들 때 DLX부터 정해요.

> [!warning] ⚠️ 함정 3: 재시도가 소비자를 붙잡는다
> **증상**: 실패가 몰리면 멀쩡한 메시지까지 밀려요.
> **원인**: 위의 재시도는 **리스너 스레드가 자면서** 기다려요.
> **해결**: 재시도는 몇 초 안으로 짧게 하고, 길게 기다릴 것은 지연 큐로 보내요. 4.4의 쿼럼 큐는 배달 시각을 정할 수 있어요: `m.getMessageProperties().setDeliveryTime(Instant.now().plusSeconds(30))`. 1초 뒤로 예약했더니 1,006ms에 왔어요. 예전의 지연 메시지 플러그인용 API는 4.2에서 제거 예정이 됐어요.

> [!warning] ⚠️ 함정 4: 한 소비자만 바쁘다
> **증상**: 소비자가 둘인데 하나는 놀고 있어요.
> **원인**: 프리페치 기본값이 **250**이에요. 20개쯤은 도착하자마자 둘에게 번갈아 나눠져요. 느린 일이 한쪽에 몰려도 이미 받은 것은 넘겨줄 수 없어요.
> **해결**: 오래 걸리는 작업이면 프리페치를 작게 해요. 200ms짜리와 5ms짜리를 번갈아 20개 넣자 **250일 때 1.8초, 1일 때 1.05초**였어요. 반대로 아주 짧은 작업에는 큰 값이 유리해요.

> [!warning] ⚠️ 함정 5: 큐 설정을 바꿨더니 앱이 못 뜬다
> **증상**: `PRECONDITION_FAILED - inequivalent arg 'x-dead-letter-exchange'`
> **원인**: 이미 있는 큐와 **속성이 다르게** 선언하면 거절당해요. 큐의 속성은 나중에 못 바꿔요.
> **해결**: 새 이름의 큐를 만들어 옮기거나, 바뀔 수 있는 설정은 브로커의 **정책(policy)**으로 관리해요.

**베스트 프랙티스 정리**
- 이벤트는 토픽 익스체인지에 `무엇.어디.어떻게` 순서의 키로. 이름 규칙을 팀에서 먼저 정해요.
- 중요한 큐는 **쿼럼 + DLX + 배달 한도** 세트로 만들어요.
- 받는 쪽은 언제나 멱등하게. 재배달은 정상 동작이에요([[17-01_메시징_기초|17-01]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 재시도가 끝나면 (펼치기)
> ```java
> // AbstractRabbitListenerContainerFactoryConfigurer
> MessageRecoverer recoverer = (this.messageRecoverer != null) ? this.messageRecoverer
>         : new RejectAndDontRequeueRecoverer();
> ```
> `MessageRecoverer` 빈을 등록하면 마지막 처리를 바꿀 수 있어요. `RepublishMessageRecoverer`를 쓰면 예외 내용까지 헤더에 담아 다른 익스체인지로 다시 보내요. DLQ에서 "왜 실패했는지"를 바로 볼 수 있어 편해요.
>
> 📁 `org/springframework/boot/rabbitmq/autoconfigure/AbstractRabbitListenerContainerFactoryConfigurer.java`

> [!info]- 🔬 실행으로 확인 2 — 죽은 메시지의 이력서 (펼치기)
> DLQ에서 꺼낸 메시지에는 `x-death` 헤더가 붙어 있었어요.
>
> ```text
> [{reason=rejected, count=1, exchange=, routing-keys=[work], queue=work, time=…}]
> ```
> 어느 큐에서, 무슨 이유로, 몇 번째인지가 적혀 있어요. 이유는 `rejected` 말고도 시간이 지난 `expired`, 큐가 가득 찬 `maxlen`, 한도를 넘긴 `delivery_limit`이 있어요. DLQ를 원래 큐로 되돌리는 도구를 만들 때 이 값을 써요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | RabbitMQ 3.8 | 쿼럼 큐 | 복제되는 큐의 표준 |
> | RabbitMQ 4.0 | 클래식 큐의 미러링 제거, AMQP 1.0이 핵심 프로토콜로 | 복제가 필요하면 쿼럼 큐로 |
> | Spring AMQP 4.0 | `spring-rabbitmq-client` 모듈, Jackson 3 변환기 | RabbitMQ 전용 AMQP 1.0 클라이언트 |
> | **Spring AMQP 4.2** | 배달 시각 지정, `@RabbitListener`의 `batchSize` | RabbitMQ 4.4의 지연 배달 |
> | **Boot 4.2** | 스타터가 셋으로 나뉨 | 5.1의 표 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 익스체인지에 보내고, 바인딩이 나누고, 큐에서 꺼내요.
> - `*`는 한 단어, `#`는 여러 단어.
> - 예외의 기본 동작은 무한 재입력. 한도와 DLX를 꼭 정해요.
> - ack는 "익스체인지까지 왔다"는 뜻. 반송도 봐요.
> - 느린 작업이면 프리페치를 줄여요.
> - 🔑 **한 문장 암기**: "**보내는 쪽은 사실을 적고, 받는 쪽이 규칙을 건다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[17-01_메시징_기초|17-01 메시징 기초]], [[17-02_JMS와_메시징_추상화|17-02 메시징 추상화]]
- 이 장과 이어지는 개념: [[17-04_Kafka_기초|17-04 Kafka]], [[17-08_Spring_Cloud_Stream_Function|17-08 Spring Cloud Stream]], [[17-09_신뢰성_패턴_아웃박스|17-09 아웃박스]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** 바인딩 패턴이 `order.*.placed`와 `order.#`인 큐가 있어요. 키 `order.placed`는 어디로 갈까요?

> [!success]- 정답과 해설
> `order.#`에만 가요. `*`는 **정확히 한 단어**라서 가운데가 비면 맞지 않아요. `#`는 0개도 되니 `order`만 있어도 맞아요.

**문제 2. (설계)** 쿠폰 발급이 새로 생겼어요. 주문이 들어오면 쿠폰 서비스도 알아야 해요. 주문 서비스는 무엇을 고칠까요?

> [!success]- 정답과 해설
> 아무것도 고치지 않아요. 쿠폰 서비스가 자기 큐를 만들고 `cafe.orders`에 `order.*.placed`로 바인딩하면 끝이에요. 이게 2장에서 바라던 모습이에요.

**문제 3. (디버깅)** 외부 결제사가 10분 동안 멈췄어요. 그동안의 결제 메시지가 전부 DLQ에 있어요. 설정은 재시도 4번, 간격 200ms부터 2배예요. 무엇이 문제였고 어떻게 바꿀까요?

> [!success]- 정답과 해설
> 재시도 전체가 1.4초면 끝나니 10분 장애를 견딜 수 없어요. 리스너 재시도 시간을 늘리면 소비자가 묶여 버려요. 짧은 재시도 뒤에 배달 시각을 1분, 5분, 15분으로 늘려 가며 지연 큐에 다시 보내고, 그래도 안 되면 DLQ로 보내요. 장애가 길면 서킷 브레이커로 소비 자체를 멈추는 방법도 있어요([[20-07_서킷_브레이커|20-07]]).

---

## 12. 🎤 면접 질문

> [!question]- Q. RabbitMQ의 익스체인지 종류를 설명해 주세요.
> direct는 라우팅 키가 일치하는 큐로, topic은 와일드카드 패턴에 맞는 큐로, fanout은 바인딩된 모든 큐로, headers는 헤더 값이 맞는 큐로 메시지를 보냅니다. 생산자는 익스체인지에만 의존하므로 소비자가 늘어나도 바뀌지 않습니다.

> [!question]- Q. 메시지 유실을 막으려면 무엇을 해야 하나요?
> 생산자는 발행자 확인과 반송 처리로 큐에 도달했는지 확인합니다. 브로커에서는 영속 메시지와 쿼럼 큐로 장애에 대비합니다. 소비자는 처리를 마친 뒤 확인하고, 반복해서 실패한 메시지는 DLX로 보내 보존합니다.
> ↳ **꼬리 질문**: 발행자 확인이 성공이면 큐에 들어간 건가요? → 아닙니다. 맞는 바인딩이 없어도 확인은 성공이므로 mandatory와 반송 콜백을 함께 써야 합니다.

> [!question]- Q. 프리페치는 무엇이고 어떻게 정하나요?
> 확인되지 않은 채로 소비자에게 미리 전달할 수 있는 메시지 수입니다. 크면 네트워크 왕복이 줄어 처리량이 높아지지만 작업이 한 소비자에 몰릴 수 있습니다. 처리 시간이 길거나 들쭉날쭉하면 작게, 짧고 일정하면 크게 설정합니다.

> [!question]- Q. 리스너에서 예외가 계속 발생하면 어떻게 되나요?
> 기본 설정에서는 큐로 되돌아가 즉시 재전달되므로 무한 반복됩니다. 쿼럼 큐의 배달 한도나 리스너 재시도로 횟수를 제한하고, 한도를 넘긴 메시지는 DLQ로 보냅니다. DLX가 없는 상태에서 재시도만 켜면 메시지가 버려집니다.

---

## ✅ 셀프 체크

- [ ] 라우팅 키와 패턴을 보고 어느 큐로 갈지 맞힐 수 있다
- [ ] 무한 재입력을 막는 방법 세 가지를 안다
- [ ] ack와 반송의 차이를 설명할 수 있다
- [ ] Boot 4.2의 스타터 셋을 구별할 수 있다

## 📚 참고 자료

- [Spring AMQP 레퍼런스](https://docs.spring.io/spring-amqp/reference/) · [What's New in 4.2](https://docs.spring.io/spring-amqp/reference/whats-new.html) · [RabbitMQ: Quorum Queues](https://www.rabbitmq.com/docs/quorum-queues)
- 스타터의 변화는 Maven 저장소의 4.0.5, 4.1.1, 4.2.0 설명을 비교해 확인했어요
- 소스 대조: `spring-boot-rabbitmq` 4.2.1 — `AbstractRabbitListenerContainerFactoryConfigurer`, `RabbitProperties`
- 실행 확인(RabbitMQ 4.4.2 컨테이너): `r1`(네 익스체인지, 확인과 반송, 재입력, DLX, 배달 한도, 예약 배달, 프리페치), `r2`(재시도 간격, 스트림), `r3`(기본 배달 한도)
- `x-single-active-consumer`, 함정 5, `RepublishMessageRecoverer`, 스트림 전용 프로토콜, AMQP 1.0 스타터는 실행하지 않았어요

---

⬅️ 이전: [[17-02_JMS와_메시징_추상화|17-02 Spring Messaging 추상화와 JMS]] · 🗺 [[17-00_메시징과_이벤트_개요|파트 지도]] · ➡️ 다음: [[17-04_Kafka_기초|17-04 Spring for Apache Kafka 1]]
