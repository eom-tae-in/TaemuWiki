---
id: "23-08"
title: "Kafka 장애와 재시도"
part: "23 Redis, Kafka, Database 네트워크"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Kafka 4.4, 스프링 부트 4.2.1, JDK 25"
tags: [network]
aliases: [max.block.ms, buffer.memory, BufferExhaustedException, DefaultErrorHandler, Dead Letter Topic, DLT, RetryableTopic, Poison Pill, 독약 메시지, Controlled Shutdown, 얌전히 끄기]
---

# 23-08. Kafka 장애와 재시도

**Kafka가 멈췄을 뿐인데, 왜 Kafka를 안 쓰는 요금표까지 안 열릴까요?**

> **한 문장 답**: 알림을 맡기려던 요청들이 자리가 나길 기다리며 웹 서버의 일손을 모두 차지해서예요.

![[네트워크_23-08_대표.svg]]

**기억할 세 줄**

1. `send()`는 보통 바로 돌아오지만, 모으는 자리가 차면 **60초까지** 멈춰요. 끝을 짧게 정해요.
2. 읽는 쪽의 스프링 기본 설정은 10번 실패하면 **로그만 남기고 버려요.**
3. 잠깐의 고장은 기다렸다 다시 하고, 늘 실패할 글은 따로 모아요. **둘을 나눠요.**

## 0. 학습 정보

- **목표**
  - Kafka 서버 하나가 죽을 때와 모두 멈출 때를 나눠 설명해요.
  - Kafka의 장애가 웹 요청으로 번지지 않게 해요.
  - 실패한 글을 다루는 방법을 고르고 잃는 것과 막히는 것을 견줘요.
- **선행 지식**: [[23-06_Kafka_Producer의_전송|23-06 Kafka Producer의 전송]], [[23-07_Kafka_Consumer와_리밸런싱|23-07 Kafka Consumer와 리밸런싱]]
- **난이도**: 어려움
- **관련 장**: [[21-07_메시지_큐_기반_통신|21-07 메시지 큐 기반 통신]], [[22-07_재시도와_Retry_Storm|22-07 재시도와 Retry Storm]], [[22-08_Circuit_Breaker와_Bulkhead|22-08 Circuit Breaker와 Bulkhead]], [[22-10_Saga와_Transactional_Outbox|22-10 Saga와 Transactional Outbox]], [[22-11_전달_보장과_순서|22-11 전달 보장과 순서]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 서버 하나의 죽음 | 3 | 3 | 5 | 4 | 4 |
| 보내는 앱으로 번지기 | 3 | 5 | 3 | 4 | 5 |
| 읽는 쪽의 재시도 | 3 | 5 | 3 | 5 | 5 |

## 1. 한 문장 정의

- **DLT(Dead Letter Topic)는** 몇 번을 해도 실패한 글을 따로 모으는 토픽이에요.
- **독약 메시지(Poison Pill)는** 언제 해도 실패해서 뒤의 글까지 막는 글이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 택배를 맡기는 동네 가게
> 가게 주인은 손님의 택배를 뒷방에 쌓고, 트럭이 와서 가져가요. 트럭이 안 오면 뒷방이 차요. 뒷방이 꽉 차면 주인은 **택배를 든 채 문 앞에서** 기다려요. 그동안 우유를 사러 온 손님도 계산을 못 해요.
>
> 받는 쪽에서는 주소가 찢어진 택배가 문제예요. 그것만 붙들고 있으면 뒤의 택배가 모두 늦어요.

**비유와 다른 점**: 가게 주인은 "오늘은 그만"이라고 정할 수 있어요. 앱은 **정해 준 시간만큼 꼭** 기다려요. 안 정해 주면 60초예요.

## 3. 등장 배경

Kafka를 넣는 까닭 하나는 "알림 서비스가 죽어도 주문은 되게"예요. 그런데 Kafka도 죽어요. 서버를 셋 두어도 회선, 인증서, 잘못된 설정은 한꺼번에 셋을 멈춰요.

그래서 "Kafka가 없을 때 우리 서비스는 어떻게 되나"를 따로 정해야 해요.

## 4. 핵심 개념

### 4.1 하나가 죽으면 9초쯤, 얌전히 끄면 0.5초예요

10ms마다 글을 보내면서 리더가 있는 서버를 껐어요.

| 끄는 방법 | 답이 끊긴 시간 | 잃은 글 |
|---|--:|--:|
| 얌전히(`docker stop`) | **0.5초** | 0 |
| 갑자기(`docker kill`) | 9.3초 | 0 |

얌전히 끄면 서버가 떠나기 전에 **리더를 먼저 넘겨요**(Controlled Shutdown). 갑자기 죽으면 남은 서버들이 신호가 9초 끊긴 것을 보고 나서야 새 리더를 정해요(`broker.session.timeout.ms`).

보내는 앱은 두 경우 모두 스스로 다시 보내서 오류를 못 느껴요. 화면은 그대로이고 알림만 늦어요.

### 4.2 모두 멈추면 웹 스레드가 차례로 붙잡혀요

`send()`는 글을 모으는 자리에 넣고 바로 돌아와요. Kafka가 안 가져가면 자리가 차요. 그 뒤의 `send()`는 **자리가 날 때까지** 돌아오지 않아요. 기본 끝은 60초(`max.block.ms`)예요.

웹 스레드가 하나씩 여기에 붙잡혀요. 스레드가 바닥나면 요금표를 볼 스레드도 없어요.

**계산(얼마 만에 차나)**: 기본 32MB이고, 2KB짜리 글이 초마다 1,000개 와요.

```text
32MB ÷ (2KB × 1,000개) = 16초
```

16초 뒤부터 초마다 1,000개의 요청이 붙잡혀요. 톰캣의 스레드 200개는 **0.2초 만에** 바닥나요. 모두 합쳐 Kafka가 멈춘 지 16초쯤이면 서비스가 멈춰요.

### 4.3 끝을 줄이고, 못 맡긴 글은 따로 적어요

`max.block.ms`를 0.1초로 두니 요금표는 내내 열렸어요. 대신 `send()`가 예외를 던져요.

```text
BufferExhaustedException: Failed to allocate 16384 bytes
within the configured max blocking time 100 ms.
```

이 예외를 그대로 두면 **대여까지 실패해요.** 알림 때문에 대여를 못 할 까닭이 없으니 잡아서 넘겨요. 넘긴 글이 사라지면 안 되니, 대여와 **함께 DB에 적어 두고** 나중에 보내요([[22-10_Saga와_Transactional_Outbox|22-10 Saga와 Transactional Outbox]]).

> [!note]- 더 깊이: 앱을 켤 때 Kafka가 없으면
> 자리가 비어 있어도 첫 `send()`가 멈춰요. 글이 갈 조각을 정하려면 주소록이 먼저 있어야 해서예요. 60.0초 뒤에 이런 오류를 봤어요.
>
> ```text
> TimeoutException: Topic rentals not present in metadata after 60000 ms.
> ```
>
> 토픽 이름을 틀렸고 서버가 토픽을 저절로 만들지 않을 때도 같은 오류예요. `max.block.ms`는 이 기다림도 함께 끊어요.

> [!note]- 더 깊이: 왜 16,384바이트를 달라고 하나요
> 글이 작아도 자리는 `batch.size`(16KB)씩 잡아요. 조각이 많고 조각마다 글이 드물면 상자가 덜 찬 채로 자리를 차지해요. 위의 계산보다 빨리 차요.

### 4.4 읽는 쪽의 기본은 "10번 해 보고 버리기"예요

스프링에서 `@KafkaListener`가 예외를 던지면 같은 글을 다시 줘요. 아무것도 안 정했으면 모두 10번이고, 그 뒤에는 **오류 로그 한 줄을 남기고** 다음으로 가요.

DB가 10초 끊긴 동안 글이 초마다 100개씩 왔어요.

![[네트워크_23-08_버림.svg]]

기본 설정은 **사이를 두지 않고** 10번을 해요. 10초 끊긴 DB에는 너무 빨라요. 1초, 2초, 4초로 늘려 가며 기다리니 하나도 안 버렸어요.

### 4.5 끝없이 다시 하면 뒤가 막혀요

기다리는 것이 늘 답은 아니에요. 자전거 번호가 없는 글은 내일도 실패해요. 이런 글 하나가 조각의 맨 앞에 있으면 뒤의 멀쩡한 글이 못 가요.

![[네트워크_23-08_막힘.svg]]

| 방법 | 고장 난 글은 | 잃는 것 |
|---|---|---|
| 끝없이 다시 | 맨 앞에 그대로 | 뒤의 글이 모두 늦어요 |
| 기본 설정 | 로그에만 | **글이 사라져요** |
| 따로 모으기(DLT) | `jobs-dlt` 토픽에 | 다시 하는 동안만 막혀요 |
| 다른 토픽에서 다시 | `jobs-dead` 토픽에 | **순서가 바뀌어요** |

### 4.6 고장의 종류를 먼저 나눠요

| 고장 | 보기 | 할 일 |
|---|---|---|
| 잠깐의 고장 | DB 연결 끊김, 제한 시간 초과 | 사이를 늘리며 다시. **건너뛰지 않아요** |
| 늘 실패 | 형식이 틀림, 없는 번호 | 바로 DLT로. 다시 해도 소용없어요 |

DB가 죽었는데 DLT로 보내면 **멀쩡한 글이 모두** DLT로 가요. 예외의 종류로 나누는 것이 재시도 횟수보다 먼저예요.

## 5. 내부 구조

| 자리 | 언제 문제가 되나 | 끝을 정하는 설정 | 기본값 |
|---|---|---|---|
| 모으는 자리 | Kafka가 안 가져감 | `buffer.memory` | 32MB |
| 자리 기다리기 | 자리가 참, 주소록이 없음 | `max.block.ms` | 60초 |
| 맡긴 글의 끝 | 답이 안 옴 | `delivery.timeout.ms` | 120초 |
| 다시 읽기 | 리스너가 예외를 던짐 | 스프링의 `BackOff` | 9번 더, 사이 0초 |
| 다음 글을 달라고 올 때까지 | 다시 하기가 길어짐 | `max.poll.interval.ms` | 5분 |

DLT로 옮긴 글에는 원래 자리와 까닭이 머리말로 붙어요. 원래 토픽, 조각, 번호, 시각, 예외의 이름과 말이에요.

## 6. 내부 동작 원리

실패한 글이 다시 오는 순서예요. 스프링의 `DefaultErrorHandler`를 기준으로 해요.

1. 앱이 글 다섯을 한 번에 받아 하나씩 처리해요. 세 번째에서 예외가 나요.
2. 앞의 둘은 "했다"고 적어요.
3. 읽을 자리를 세 번째로 **되돌리고,** 정한 만큼 기다려요. 이 기다림은 읽는 스레드가 직접 해요.
4. 다시 가져와요. 세 번째, 네 번째, 다섯 번째가 다시 와요.
5. 정한 횟수를 넘으면 맡긴 처리기(로그, DLT)를 불러요. 성공하면 세 번째도 "했다"고 적어요.

기다리는 동안 읽는 스레드는 `poll()`을 못 불러요. **사이 하나가** 5분을 넘으면 묶음에서 쫓겨나요([[23-07_Kafka_Consumer와_리밸런싱|23-07 Kafka Consumer와 리밸런싱]]). 사이마다 다시 `poll()`을 부르니 모두 합친 시간은 넘어도 돼요. 더 긴 사이가 필요하면 쉬는 동안에도 `poll()`을 부르는 `ContainerPausingBackOffHandler`를 써요.

> [!note]- 더 깊이: 사이가 0초인데 왜 0.5초씩 걸렸나요
> 뒤에 새 글이 없으면 다시 가져오는 요청을 서버가 0.5초까지 붙들어요(`fetch.max.wait.ms`). 이 값을 0.1초로 줄이니 10번이 5초에서 1초로 줄었어요.
>
> 글이 계속 오는 토픽에서는 붙들지 않으니 10번이 훨씬 빨리 끝나요. **바쁜 토픽일수록 더 빨리 버려요.**

## 7. 시각화

```mermaid
flowchart TB
    A["글을 읽음"] --> B{"됐나"}
    B -->|"됨"| C["했다고 적음"]
    B -->|"안 됨"| D{"다시 하면<br>될 고장인가"}
    D -->|"DB가 끊김"| E["1초, 2초, 4초<br>기다렸다 다시"]
    E --> A
    D -->|"번호가 없음"| F["DLT로 옮김"]
    F --> C
    F --> G["알림 받고 고친 뒤<br>다시 넣음"]
```

## 8. 실제 데이터 예시

기본 설정에서 고장 난 글 하나가 지나간 기록이에요. 두 번째부터 아홉 번째는 줄였어요.

```text
  0.0초  대여2 1번째: 됨
  0.0초  대여3(고장) 1번째: 실패
  4.6초  대여3(고장) 10번째: 실패
  5.1초  대여4 1번째: 됨
12초 뒤: 처리한 글 4개, 못 한 글 1
```

DLT로 간 글의 머리말이에요. 긴 것은 줄였어요.

```text
kafka_dlt-original-topic:jobs
kafka_dlt-original-consumer-group:g20086
kafka_dlt-exception-message: ... 자전거 번호가 없음
```

## 9. 실제 코드 및 설정 예시

**설정: Kafka의 장애가 웹으로 번지지 않게.**

```yaml
spring.kafka.producer.properties:
  max.block.ms: 100              # 바꿀 값: 웹 요청이 참을 수 있는 시간
  delivery.timeout.ms: 30000
```

**코드: 못 맡겨도 대여는 돼요.** `event`는 대여와 같은 거래로 DB에 이미 적혀 있어요.

```java
try {
    kafka.send("rentals", event.bikeId(), event.body())
         .whenComplete((ok, e) -> { if (e == null) outbox.done(event.id()); });
} catch (KafkaException e) {
    // 자리가 꽉 찼어요. outbox에 남아 있으니 따로 도는 일이 나중에 보내요
}
```

**코드: 고장의 종류에 따라 나눠요.** 실습 앱의 두 방법을 합친 모양이에요. 이대로 돌려 보지는 않았어요.

```java
@Bean
CommonErrorHandler errors(KafkaTemplate<?, ?> kafka) {
    // 1초부터 두 배씩, 사이는 30초까지. 횟수는 끝없이
    var retry = new ExponentialBackOff(1000, 2);
    retry.setMaxInterval(30_000);
    var toDlt = new DeadLetterPublishingRecoverer(kafka);
    var h = new DefaultErrorHandler(toDlt, retry);
    // 이 예외는 다시 하지 않고 바로 DLT로
    h.addNotRetryableExceptions(BadRentalException.class);
    return h;
}
```

DLT의 이름은 원래 토픽 뒤에 `-dlt`를 붙인 것이고, 같은 번호의 조각으로 가요. 그래서 **DLT의 조각 수가 원래 토픽보다 적으면 안 돼요.**

**코드: 다른 토픽에서 다시.** 순서가 상관없는 일에만 써요.

```java
@RetryableTopic(attempts = "3",
    backOff = @BackOff(delay = 1000, multiplier = 2))
@KafkaListener(topics = "mails", groupId = "mail")
void send(String mail) { ... }
```

## 10. 장점과 단점

| 방법 | 좋은 점 | 나쁜 점 |
|---|---|---|
| 그 자리에서 기다렸다 다시 | 순서를 지키고 안 잃어요 | 조각의 뒤가 모두 기다려요 |
| DLT | 뒤가 안 막히고 글이 남아요 | 아무도 안 보면 버린 것과 같아요 |
| 다른 토픽에서 다시 | 뒤가 바로 가요 | 순서가 바뀌고 토픽이 여러 개 늘어요 |

## 11. 관련 기술과 비교

| | HTTP 호출의 재시도 | Kafka 읽기의 재시도 |
|---|---|---|
| 누가 기다리나 | 손님 | 뒤의 글들 |
| 끝 | 몇 초 | 몇 분, 며칠도 돼요 |
| 끝까지 안 되면 | 오류를 보여 줘요 | DLT에 남겨요 |
| 몰림 | 사이를 흩뜨려요([[22-07_재시도와_Retry_Storm\|22-07 재시도와 Retry Storm]]) | 조각의 수만큼만 함께 하니 덜 몰려요 |

`max.block.ms`를 줄이는 것은 [[22-08_Circuit_Breaker와_Bulkhead|22-08 Circuit Breaker와 Bulkhead]]에서 본 격벽과 같은 생각이에요. 하나가 막혀도 나머지의 일손을 못 가져가게 해요.

## 12. 실제 서비스 적용 사례

- **Kafka 서버 바꾸기**: 한 대씩 얌전히 꺼요. 명단(ISR)이 다 돌아온 뒤 다음 서버로 가요. 이러면 0.5초씩만 늦어요.
- **메일과 알림**: 순서가 상관없으니 다른 토픽에서 다시 해요. 메일 서버가 1시간 죽어도 되게 사이를 길게 해요.
- **재고와 잔액**: 순서가 중요하니 그 자리에서 기다려요. 막히면 바로 사람을 불러요.

## 13. 장애 상황과 해결 방법

### 13.1 모든 화면이 멈췄는데 DB와 CPU는 한가해요

**상황**: Kafka 점검을 시작한 지 몇십 초 뒤 전체 서비스가 멈췄어요.

**원인**: 웹 스레드가 모두 `send()`에서 자리를 기다려요.

**확인**: 스레드 덤프에서 `BufferPool.allocate`나 `waitOnMetadata`에 멈춘 스레드를 세요. `buffer-available-bytes` 지표가 0이에요.

**임시 해결**: Kafka를 되살리거나 알림을 끄는 스위치를 내려요. **근본 해결**: `max.block.ms`를 줄이고 Outbox로 보내요. **재발 방지**: 시험 환경에서 Kafka를 멈추고 다른 화면이 열리는지 봐요.

### 13.2 DB 점검 뒤에 포인트가 빠진 손님이 있어요

**상황**: DB를 다시 켠 10초 동안의 대여에만 포인트가 없어요. LAG는 0이에요.

**원인**: 기본 처리기가 10번 실패한 글을 버리고 "했다"고 적었어요.

**확인**: 로그에서 `Backoff`와 `exhausted`를 찾아요. 버린 글의 토픽, 조각, 번호가 적혀 있어요.

**임시 해결**: 글은 토픽에 아직 있어요. **다른 묶음 이름으로** 그 시각부터 다시 읽어 빠진 것만 채워요. **근본 해결**: 사이를 늘리며 기다리게 해요. **재발 방지**: 처리기를 안 정한 리스너를 코드 검사로 막아요.

### 13.3 한 조각의 LAG만 끝없이 늘어요

**상황**: 조각 여섯 가운데 하나만 밀려요. 같은 오류가 되풀이돼요.

**원인**: 독약 메시지 하나를 끝없이 다시 해요.

**확인**: 그 조각의 "여기까지 했어요" 번호가 안 움직여요. 그 번호의 글을 `kafka-console-consumer.sh --partition --offset`으로 읽어 봐요.

**임시 해결**: 글을 따로 저장하고, 앱을 멈춘 뒤 `kafka-consumer-groups.sh --reset-offsets`로 한 칸 넘겨요. **근본 해결**: 늘 실패하는 예외는 바로 DLT로 보내요. **재발 방지**: DLT에 글이 하나라도 오면 알려요.

## 14. 자주 하는 오해

- **"`send()`는 비동기라 안 멈춰요."** 자리가 차거나 주소록이 없으면 멈춰요.
- **"Kafka를 셋 두었으니 안 멈춰요."** 서버의 죽음만 막아요. 회선과 설정의 고장은 함께 와요.
- **"읽다가 실패하면 Kafka가 다시 줘요."** 다시 읽는 것은 앱이 정해요. 기본은 10번 뒤에 버려요.
- **"DLT로 보내면 해결이에요."** 옮겨 놓았을 뿐이에요. 보고, 고치고, 다시 넣어야 끝나요.

## 15. 실습

**환경**: [[23-05_Kafka의_통신_구조|23-05 Kafka의 통신 구조]]의 Kafka 세 대와 스프링 앱이에요. 빨리 차게 모으는 자리를 512KB로, 톰캣 스레드를 20개로 줄였어요. 웹 요청은 5초 안에 답이 와야 됐다고 세요.

**준비: 두 프로그램을 만들어요.**

```bash
cd _examples/23-05/kk
docker run --rm -v "$PWD:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
cd ../../23-08/rent
docker run --rm -v "$PWD:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
```

**준비: Kafka와 토픽을 켜요.**

```bash
cd ../../23-01 && . ./lib.sh && . ../23-05/more.sh && . ../23-08/more.sh
up 1; brokers; topic rentals 3 3; topic jobs 1 3
```

**하나를 끄기: 얌전히 끄면 0.5초, 갑자기 죽이면 9초쯤 끊겨요.**

```bash
fresh; (sleep 6; docker stop -t 60 net2301-kafka1 > /dev/null) &
kk Load safe 20 | grep -v WARN; wait
fresh; (sleep 6; docker kill net2301-kafka1 > /dev/null) &
kk Load safe 25 | grep -v WARN; wait
docker start net2301-kafka1 > /dev/null; ready 1; sleep 5
```

**모두 멈추기: 기본 설정은 요금표까지 멈춰요.** `rush`가 켜지는 데 1.5초쯤 걸려서 6초쯤에 멈춰요.

```bash
rent; (sleep 7.5; kafka pause) & rush 16; kafka unpause; sleep 5
```

**끝을 0.1초로: 요금표도 대여도 계속 돼요.** 못 맡긴 글은 이 앱에서는 버려요.

```bash
rent --spring.kafka.producer.properties.max.block.ms=100
(sleep 7.5; kafka pause) & rush 16; kafka unpause; sleep 5
app pkill -f app.jar
```

**고장 난 글 하나: 방법마다 뒤의 글이 가는 때가 달라요.**

```bash
printf '대여1\n대여2\n대여3(고장)\n대여4\n대여5\n' | put jobs
for how in plain wait dlt topic; do echo "== $how"; reader $how; done
```

**DLT에 간 글: 원래 자리와 까닭이 머리말에 있어요.**

```bash
k console-consumer --topic jobs-dlt --from-beginning --max-messages 1 \
  --formatter-property print.headers=true 2> /dev/null | tr ',' '\n' \
  | grep -a 'original-topic\|consumer-group\|dlt-exception-message'
```

**DB가 10초 끊김: 기본은 글을 버리고, 기다리면 안 버려요.** 버리는 수는 돌릴 때마다 달라요.

```bash
for how in plain wait; do topic live-$how 1 3
  k producer-perf-test --topic live-$how --num-records 2000 \
    --throughput 100 --payload-monotonic > /dev/null 2>&1 &
  sleep 3; reader $how --from=live-$how --down=10 --secs=30; wait
done
```

**정리**: `down`

## 16. 핵심 요약

- 서버 하나의 죽음은 앱이 스스로 넘겨요. 얌전히 끄면 거의 안 끊겨요.
- 모두 멈추면 모으는 자리가 차고, `send()`가 웹 스레드를 붙잡아요. `max.block.ms`를 줄여요.
- 스프링의 기본 재시도는 사이 없이 10번이고 그 뒤에는 버려요.
- 잠깐의 고장은 기다리고, 늘 실패할 글은 DLT로 보내요.
- 실무에서 특히: Kafka를 멈춘 채 다른 화면이 열리는지 시험해요.
- 면접에서 특히: 재시도가 순서와 부딪히는 점을 말해요.
- 장애 분석에서 특히: LAG가 0이어도 버린 글이 있는지 봐요.

## 17. 이해도 검증

1. **(객관식)** Kafka가 모두 멈춘 뒤 `send()`가 돌아오지 않아요. 가장 먼저 끊는 설정은?
   ① `delivery.timeout.ms` ② `max.block.ms` ③ `session.timeout.ms` ④ `linger.ms`
2. **(단답형)** 언제 해도 실패해서 뒤를 막는 글을 부르는 이름은?
3. **(단답형)** 스프링의 DLT 이름은 원래 토픽 이름에 무엇을 붙이나요?
4. **(계산)** 글이 4KB이고 초마다 500개예요. 모으는 자리가 32MB면 Kafka가 멈춘 지 몇 초 뒤에 차나요?
5. **(계산)** 웹 요청이 초마다 300개, 스레드가 200개예요. 모든 요청이 `send()`에서 0.1초를 기다리면 스레드는 몇 개가 쓰이나요? 60초를 기다리면요?
6. **(서술형)** 다른 토픽에서 다시 하면 왜 순서가 바뀌나요?
7. **(동작 원리)** 바쁜 토픽일수록 기본 설정이 글을 더 빨리 버리는 까닭은요?
8. **(장애 분석)** DB가 5분 죽은 뒤 DLT에 3만 건이 쌓였어요. 무엇이 잘못됐고 어떻게 되돌리나요?
9. **(설계)** 결제 완료를 읽어 포인트를 쌓고 메일도 보내요. 실패를 어떻게 나눠 다루나요?

> [!success]- 정답과 해설
> 1. **가장 먼저 끊는 설정**: `max.block.ms`예요. `delivery.timeout.ms`는 이미 맡긴 글에만 걸려요.
> 2. **뒤를 막는 글**: 독약 메시지(Poison Pill)예요.
> 3. **DLT의 이름**: `-dlt`예요.
> 4. **차는 시간**: 4KB × 500 = 초마다 2MB예요. 32 ÷ 2 = 16초예요.
> 5. **쓰이는 스레드**: 300 × 0.1 = 30개예요. 60초면 300 × 60 = 18,000개가 필요하니 200개는 0.7초 만에 바닥나요.
> 6. **바뀌는 순서**: 실패한 글이 옆 토픽에서 기다리는 동안 뒤의 글이 먼저 끝나요. 같은 자전거의 "빌림"보다 "반납"이 먼저 될 수 있어요.
> 7. **바쁜 토픽**: 사이가 0초라서요. 새 글이 있으면 서버가 요청을 붙들지 않으니 10번이 금방 끝나요. 고장이 이어지는 동안 버리는 수가 늘어요.
> 8. **DLT의 3만 건**: 잠깐의 고장을 늘 실패할 글처럼 다뤘어요. DB 예외는 기다리게 고친 뒤, DLT의 글을 원래 토픽으로 다시 넣어요. 순서가 바뀌고 두 번 갈 수 있으니 받는 쪽이 번호로 걸러야 해요.
> 9. **포인트와 메일**: 읽는 묶음을 둘로 나눠요. 포인트는 순서대로, DB 고장에는 기다리고, 형식이 틀리면 DLT로 보내요. 메일은 다른 토픽에서 다시 해요. 묶음이 다르니 메일 서버가 죽어도 포인트는 안 밀려요.

## 18. 예상 기술 면접 질문

**Q1. Kafka 클러스터 전체가 다운되면 프로듀서 애플리케이션에 무슨 일이 생기나요?**

- 답변: `send()`는 레코드를 버퍼에 넣고 반환하므로 처음에는 이상이 없어요. 버퍼(기본 32MB)가 차면 `send()`가 `max.block.ms`(기본 60초)까지 블로킹되고, 요청 스레드가 고갈돼 Kafka와 무관한 API까지 멈춰요. `max.block.ms`를 줄이고, 유실되면 안 되는 이벤트는 Transactional Outbox로 DB에 먼저 저장해요.
- 꼬리 질문: `@Async`로 보내면 되지 않나요? (블로킹이 다른 스레드 풀로 옮겨 갈 뿐이에요. 큐 크기와 거절 정책이 필요해요.)

**Q2. 컨슈머에서 처리에 실패한 메시지는 어떻게 다루나요?**

- 답변: 일시적 오류와 영구적 오류를 구분해요. 일시적 오류는 지수 백오프로 제자리에서 재시도해 순서를 지켜요. 역직렬화 실패나 검증 실패는 바로 DLT로 보내 파티션이 막히지 않게 해요. 순서가 필요 없으면 재시도 토픽으로 논블로킹 재시도를 해요. DLT에는 알림과 재처리 절차를 함께 둬요.
- 꼬리 질문: Spring Kafka의 기본 동작은요? (`FixedBackOff(0, 9)`로 모두 10번 시도하고 로그만 남긴 뒤 넘어가요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 끊긴 시간, 요금표가 멈춘 것, 버린 글의 수, 네 방법의 차이는 직접 봤어요. 9절의 합친 처리기와 Outbox 코드는 돌려 보지 않았어요.

- [Kafka 4.4: ProducerConfig](https://raw.githubusercontent.com/apache/kafka/4.4.0/clients/src/main/java/org/apache/kafka/clients/producer/ProducerConfig.java): `buffer.memory`, `max.block.ms`, `delivery.timeout.ms`
- [Kafka 4.4: Basic Kafka Operations](https://raw.githubusercontent.com/apache/kafka/4.4.0/docs/operations/basic-kafka-operations.md): 얌전히 끄면 리더를 먼저 옮김
- [Spring Kafka 4.2: Handling Exceptions](https://raw.githubusercontent.com/spring-projects/spring-kafka/v4.2.1/spring-kafka-docs/src/main/antora/modules/ROOT/pages/kafka/annotation-error-handling.adoc): 10번 뒤 로그, `-dlt`, 머리말, 바로 넘기는 예외
- [Spring Kafka 4.2: How the Pattern Works](https://raw.githubusercontent.com/spring-projects/spring-kafka/v4.2.1/spring-kafka-docs/src/main/antora/modules/ROOT/pages/retrytopic/how-the-pattern-works.adoc): 재시도 토픽과 순서
