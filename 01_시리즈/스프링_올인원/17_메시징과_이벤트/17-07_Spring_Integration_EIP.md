---
id: "17-07"
title: "Spring Integration: 엔터프라이즈 통합 패턴"
part: "17 메시징과 이벤트 기반 아키텍처"
track: "메시징·배치"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Integration 7.2 · Spring Boot 4.2 (예제는 Boot 4.2.1 · Spring Integration 7.2.1 · H2에서 실행 확인)"
tags: [spring, spring/messaging]
---

# 17-07. Spring Integration: 엔터프라이즈 통합 패턴

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 파일·SFTP·메일·메시지 큐를 엮는 통합 흐름은 어떻게 만들까?
>
> 이 장을 마치면,
> - 채널, 필터, 변환기, 라우터, 스플리터, 애그리게이터를 그림으로 설명할 수 있어요
> - `IntegrationFlow`로 "폴더에 온 파일을 DB에 넣는" 흐름을 만들 수 있어요
> - 채널 종류에 따라 **누가 예외를 받는지** 예측할 수 있어요
> - 쓰다 만 파일, 다시 읽은 파일, 끝나지 않는 묶음 함정을 피할 수 있어요
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[17-02_JMS와_메시징_추상화|17-02 메시징 추상화]] · 📌 기준 Spring Integration 7.2 (확인 2026-12-23)

> **한 줄 요약**: Spring Integration은 **앱 안에** 작은 컨베이어 벨트를 놓는 도구예요. 바깥 시스템(파일, SFTP, DB, 큐)은 어댑터로 붙이고, 그 사이는 이름 있는 부품을 이어 만들어요.

🗺 **지금 어디쯤?** `메시징·배치` › `17 메시징과 이벤트 기반 아키텍처` › **통합 패턴** — 지금까지는 브로커를 사이에 둔 **앱과 앱**의 대화였어요. 이번엔 브로커가 없는 상대, 파일을 던져 놓고 가는 오래된 시스템과도 이야기해요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **EIP** | Enterprise Integration Patterns. 시스템을 잇는 방법을 65가지로 정리한 2003년 책이자 그 패턴들 |
| **채널(channel)** | 메시지가 지나가는 길. 벨트 한 구간 |
| **엔드포인트(endpoint)** | 벨트 옆에 선 작업대. 거르고, 바꾸고, 나눠요 |
| **어댑터(adapter)** | 바깥 시스템과 벨트를 잇는 **한 방향** 연결 |
| **게이트웨이(gateway)** | 보내고 **답도 받는** 양방향 연결 |
| **폴러(poller)** | "새 것 왔나?" 하고 일정 간격으로 들여다보는 장치 |
| **스플리터 · 애그리게이터** | 하나를 여럿으로 쪼개기 · 여럿을 하나로 모으기 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

우유 납품 회사는 API가 없어요. 매일 폴더에 CSV 파일을 떨어뜨려요. 직접 짜면 이렇게 시작해요.

```java
@Scheduled(fixedDelay = 1000)
void check() {
    for (File f : dir.listFiles()) {                    // 이미 읽은 파일은? 아직 쓰는 중인 파일은?
        for (String line : Files.readAllLines(f.toPath())) {
            if (line.split(",").length != 3) continue;    // 버린 줄은 누가 알지?
            …                                              // 냉장, 상온에 따라 갈라지고, 저장하고,
        }
        f.delete();                                        // 중간에 실패했는데 지워 버리면?
    }
}
```

반복문 하나에 **옮기는 일**(파일, 간격, 중복, 실패)과 **업무**(거르기, 나누기, 저장)가 뒤엉켜요. 상대가 SFTP로 바뀌면 처음부터 다시 봐야 해요.

**해결 아이디어**: 옮기는 일은 모두 비슷하다. 자주 나오는 부품에 **이름을 붙여** 미리 만들어 두고, 업무 코드는 부품 사이에 끼워 넣자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 원두 공장의 **컨베이어 벨트**예요. 트럭이 자루를 내려놓으면(어댑터), 자루를 뜯어 낱개로 만들고(스플리터), 돌을 골라내고(필터), 볶고(변환기), 종류별 벨트로 보내고(라우터), 다시 상자에 담아요(애그리게이터). 볶는 사람은 트럭을 몰라도 돼요.
>
> **비유와 실제가 다른 점**: 공장 벨트는 전기가 나가도 물건이 그 자리에 남지만, 이 벨트는 대부분 **메모리 위**에 있어요. 앱이 꺼지면 벨트 위의 메시지는 사라져요. 남겨야 하면 저장소를 따로 달거나 진짜 브로커를 써요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 부품을 이어 붙인 모습

```mermaid
flowchart LR
    F[/"납품 폴더<br/>*.csv"/] -->|"어댑터 + 폴러"| S["스플리터<br/>한 줄씩"]
    S --> FI{"필터<br/>칸이 셋인가?"}
    FI -->|"아니요"| D["버린 줄 기록"]
    FI -->|"예"| T["변환기<br/>문자열 → Item"]
    T --> R{"라우터<br/>보관 온도"}
    R -->|"냉장"| C["냉장고 안내"]
    R -->|"상온"| W["창고 안내"]
    C & W --> H[("DB 저장")]
```

상자마다 하는 일이 **하나**예요. 폴더가 SFTP로 바뀌면 맨 왼쪽만 갈아 끼워요.

### 4.2 채널의 종류가 성격을 정해요

부품은 그대로 두고 **사이의 채널만** 바꿔 봤어요. 처리하는 쪽은 늘 예외를 던져요.

| 채널 | 처리한 스레드 | `send()` 한 쪽 | 예외가 간 곳 |
|---|---|---|---|
| **직접**(DirectChannel, 기본) | 보낸 스레드 `main` | **예외를 받음** | 보낸 쪽 |
| **실행기**(ExecutorChannel) | `pool` | 정상 반환 | `errorChannel` |
| **큐**(QueueChannel) + 폴러 | `scheduling-1` | 정상 반환 | `errorChannel` |

직접 채널은 그냥 **메서드 호출**이나 다름없어요. 트랜잭션도 이어져요. 나머지 둘은 스레드가 갈라지는 순간 **보낸 쪽은 결과를 모르고**, 트랜잭션도 끊겨요. `.channel(c -> c.executor(…))` 한 줄이 성격을 통째로 바꾸는 셈이에요.

`errorChannel`에 아무도 없으면 기본으로 로그만 남아요. 운영에서는 여기에 알림을 달아요.

### 4.3 바깥과 잇는 어댑터

| 바깥 시스템 | 들어올 때 | 나갈 때 | 모듈 |
|---|---|---|---|
| 파일 | `Files.inboundAdapter` | `Files.outboundAdapter` | `-file` |
| SFTP | `Sftp.inboundAdapter`(내려받아 둠) | `Sftp.outboundAdapter` | `-sftp` |
| HTTP | `Http.inboundGateway` | `Http.outboundGateway` | `-http` |
| DB | `JdbcPollingChannelAdapter` | `JdbcMessageHandler` | `-jdbc` |
| Kafka | `Kafka.messageDrivenChannelAdapter` | `Kafka.outboundChannelAdapter` | `-kafka` |
| 메일 | `Mail.imapIdleAdapter` | `Mail.outboundAdapter` | `-mail` |

---

## 5. 🟡 코드로 보기

### 5.1 납품 파일을 DB로 (실행 확인)

```groovy
implementation 'org.springframework.boot:spring-boot-starter-integration'
implementation 'org.springframework.integration:spring-integration-file'
```

```java
@Bean
IntegrationFlow supply(JdbcClient db) {
    return IntegrationFlow
            .from(Files.inboundAdapter(new File("/data/supply")).patternFilter("*.csv"),
                  e -> e.poller(Pollers.fixedDelay(300)))
            .split(Files.splitter())                                        // 파일 → 줄
            .filter(String.class, line -> line.split(",").length == 3,
                    f -> f.discardFlow(d -> d.handle(m -> log.warn("버림 {}", m.getPayload()))))
            .transform(String.class, Item::parse)                           // 줄 → Item
            .<Item, String>route(Item::zone, r -> r
                    .subFlowMapping("냉장", sf -> sf.handle(Item.class, (item, h) -> toFridge(item)))
                    .subFlowMapping("상온", sf -> sf.handle(Item.class, (item, h) -> toShelf(item))))
            .handle(Item.class, (item, h) -> { save(db, item); return null; })
            .get();
}
```

```text
307ms [scheduling-1] 냉장고로 Item[name=우유, zone=냉장, qty=10]
316ms [scheduling-1] 창고로 Item[name=원두, zone=상온, qty=5]
317ms [scheduling-1] 버림 깨진줄
317ms [scheduling-1] 냉장고로 Item[name=크림, zone=냉장, qty=3]
DB = 우유, 원두, 크림
```

- `discardFlow`가 없으면 걸러진 메시지는 **아무 말 없이** 사라져요
- `handle`이 `null`을 돌려주면 흐름이 거기서 끝나요
- 라우터에 없는 값(`"냉동"`)이 올 수 있으면 `defaultSubFlowMapping`을 정해요

### 5.2 메서드처럼 부르기: 게이트웨이 (실행 확인)

주문 하나를 음료별로 쪼개 동시에 만들고, 다 되면 합쳐요.

```java
@MessagingGateway(defaultReplyTimeout = "1000")
public interface Kitchen {
    @Gateway(requestChannel = "orders.input")
    String order(Order order);                                // 부르는 쪽은 메시징을 몰라요
}

@Bean
IntegrationFlow orders() {
    return f -> f
            .split(Order.class, Order::items)
            .channel(c -> c.executor(pool))                    // 여기서부터 여럿이 동시에
            .handle(String.class, (item, h) -> make(item))      // 하나에 300ms
            .aggregate()                                        // 다 모일 때까지 기다림
            .<List<String>, String>transform(done -> "완성 " + done);
}
```

```text
307ms [cook] 만듦 라떼
307ms [cook] 만듦 케이크
308ms [cook] 만듦 쿠키
316ms [main] 응답 = 완성 [라떼, 케이크, 쿠키]          ← 900ms가 아니라 316ms
```

애그리게이터는 몇 개를 모아야 하는지 어떻게 알까요? 스플리터가 쪼갤 때 헤더에 **묶음 번호와 전체 개수**(`correlationId`, `sequenceNumber`, `sequenceSize`)를 적어 줘요.

### 5.3 실패한 파일을 옆으로 치우기 (실행 확인)

폴러에 트랜잭션을 걸고, 끝난 결과에 따라 파일을 옮겨요.

```java
@Bean
TransactionSynchronizationFactory moves(BeanFactory beanFactory) {
    var parser = new SpelExpressionParser();
    var processor = new ExpressionEvaluatingTransactionSynchronizationProcessor();
    processor.setBeanFactory(beanFactory);
    processor.setAfterCommitExpression(parser.parseExpression(
            "payload.renameTo(new java.io.File('/data/done/' + payload.name))"));
    processor.setAfterRollbackExpression(parser.parseExpression(
            "payload.renameTo(new java.io.File('/data/failed/' + payload.name))"));
    return new DefaultTransactionSynchronizationFactory(processor);
}
```

```java
e -> e.poller(Pollers.fixedDelay(300)
        .transactional(transactionManager)
        .transactionSynchronizationFactory(moves))
```

`ok.csv`와 `bad.csv`를 넣었더니 하나는 `done`, 하나는 `failed`로 갔고 원래 폴더는 비었어요. 잠깐의 장애라면 그 전에 몇 번 더 해 보게 할 수 있어요.

```java
@Bean
RequestHandlerRetryAdvice again() {
    var advice = new RequestHandlerRetryAdvice();
    advice.setRetryPolicy(RetryPolicy.builder().maxRetries(3).delay(Duration.ofMillis(200)).multiplier(2).build());
    return advice;
}
// .handle(…, e -> e.advice(again))   → 시도 301ms, 506ms, 906ms에 성공
```

`RetryPolicy`는 [[03-10_회복탄력성_Retryable|03-10]]에서 본 스프링 프레임워크의 것이에요.

### 5.4 테스트 (실행 확인)

흐름은 `<빈 이름>.input` 채널로 **중간부터** 넣을 수 있고, 끝의 저장은 가짜로 바꿔 끼울 수 있어요.

```java
@SpringBootTest
@SpringIntegrationTest(noAutoStartup = "inbound")           // 진짜 폴더는 들여다보지 않게
class SupplyFlowTest {
    @Autowired MockIntegrationContext mocks;
    @Autowired @Qualifier("supply.input") MessageChannel input;

    @AfterEach void reset() { mocks.resetBeans(); }

    @Test
    void 음수_수량은_저장하지_않는다() {
        var captor = MockIntegration.messageArgumentCaptor();
        mocks.substituteMessageHandlerFor("save",
                MockIntegration.mockMessageHandler(captor).handleNext(m -> {}).handleNext(m -> {}));

        for (int qty : List.of(10, -1, 3)) input.send(new GenericMessage<>(qty));

        assertThat(captor.getAllValues()).extracting(m -> (Object) m.getPayload())
                .containsExactly("수량 10", "수량 3");
    }
}
```

`"save"`는 `.handle(…, e -> e.id("save"))`로 붙인 이름이에요. **바꿔 끼울 부품에는 id를 붙이는** 습관이 테스트를 쉽게 만들어요.

> [!example] 🧪 직접 해보기
> 1. 5.2에서 `.channel(c -> c.executor(pool))`을 지우고 걸린 시간을 재 보세요
> 2. 5.1에서 `discardFlow`를 지우고 깨진 줄이 어디로 가는지 보세요
> 3. `errorChannel`을 듣는 흐름을 만들어 실패를 한곳에 모아 보세요

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Spring Integration은 메시지 브로커다"
> ✅ 앱 **안의** 배선이에요. 서버가 아니에요. 기본 채널은 메모리에 있고 앱과 함께 사라져요. 브로커와는 어댑터로 이어요.

> [!failure] ❌ 오해 2: "메시징이니까 비동기다"
> ✅ 기본은 **같은 스레드에서 차례대로** 부르는 동기 호출이에요. 비동기는 채널을 바꿨을 때만이에요.

> [!failure] ❌ 오해 3: "트랜잭션을 걸었으니 실패한 파일은 다음에 다시 읽는다"
> ✅ DB는 롤백되지만 파일은 **다시 오지 않아요**. 실험에서도 시도는 한 번뿐이었어요. 폴러의 필터가 "이미 본 파일"로 기억하기 때문이에요. 다시 하려면 5.3의 재시도나 파일 이동을 써요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 쓰다 만 파일을 읽는다
> **증상**: 가끔 납품이 몇 줄씩 빠져요. 파일을 열어 보면 멀쩡해요.
> **원인**: 상대가 파일을 **쓰는 도중에** 읽었어요. 앞 절반을 쓰고 0.8초 뒤에 나머지를 쓰게 했더니 첫 줄만 읽고 끝났어요.
> **해결**: 가장 좋은 방법은 **다 쓴 뒤 이름을 바꾸는** 약속이에요. `b.csv.writing`으로 쓰고 `b.csv`로 바꾸면 `*.csv` 필터에는 완성된 파일만 걸려요. 두 줄 모두 정상으로 읽었어요.
>
> 상대를 바꿀 수 없으면 "한동안 안 바뀐 파일만" 읽는 `LastModifiedFileListFilter`를 쓰는데, 두 가지를 조심해요.
> - 수정 시각을 **초 단위로 버림**해요. 1초로 정했더니 0.6초 만에 읽어 버렸어요. 넉넉하게(기본 60초) 잡아요
> - `.filter(…)`는 기본 필터를 **갈아 치워요**. "한 번만 읽기"가 사라져서 0.2초마다 같은 파일을 또 읽었어요. `ChainFileListFilter`로 둘을 함께 걸어요

> [!warning] ⚠️ 함정 2: 재시작하면 옛날 파일을 모두 다시 읽는다
> **증상**: 배포할 때마다 지난 납품이 또 들어와요.
> **원인**: "이미 본 파일" 목록이 **메모리에만** 있어요.
> **해결**: 처리한 파일을 다른 폴더로 옮기거나(5.3), 목록을 DB에 남겨요. 앱을 두 번 켜 보니 기본 필터는 두 번 읽고, 아래 방식은 한 번만 읽었어요.
>
> ```java
> .filter(new FileSystemPersistentAcceptOnceFileListFilter(new JdbcMetadataStore(dataSource), "supply:"))
> ```

> [!warning] ⚠️ 함정 3: 모이지 않는 묶음이 메모리에 쌓인다
> **증상**: 게이트웨이가 가끔 `null`을 돌려주고, 며칠 지나면 메모리가 모자라요.
> **원인**: 스플리터가 쪼갠 조각 하나가 중간에 사라지면(필터에 걸리거나 `null` 반환) 애그리게이터는 **영원히** 기다려요. 메뉴 하나가 품절인 주문을 넣었더니 응답은 `null`이고 묶음이 그대로 남았어요. 게다가 **완성된 묶음도** 빈 껍데기가 남아요(기본값).
> **해결**: 시간 제한과 뒷정리를 늘 함께 정해요.
>
> ```java
> .aggregate(a -> a.groupTimeout(1500)                 // 이만큼 기다리고 포기
>                  .expireGroupsUponTimeout(true)
>                  .expireGroupsUponCompletion(true))   // 끝난 묶음도 치움
> ```

> [!warning] ⚠️ 함정 4: 폴러가 너무 느리다
> **증상**: 파일이 1,000개 왔는데 처리에 몇 분이 걸려요.
> **원인**: 들어오는 어댑터는 한 번 들여다볼 때 **하나만** 가져와요(소스의 기본값 1). 300ms 간격이면 1,000개에 5분이에요.
> **해결**: `Pollers.fixedDelay(300).maxMessagesPerPoll(100)`

**언제 쓸까**

| 상황 | 추천 |
|---|---|
| 파일, SFTP, 메일처럼 **브로커가 없는 상대**와 잇기 | Spring Integration |
| 쪼개고 모으고 갈라지는 흐름이 3단계 이상 | Spring Integration |
| 큰 파일을 정해진 시간에, 재시작 지점까지 관리 | Spring Batch([[18-01_배치_처리와_Spring_Batch\|18-01]]) |
| 카프카에서 읽어 DB에 저장 | `@KafkaListener`로 충분해요 |
| 두 서비스 호출을 순서대로 | 그냥 메서드로 짜요 |

흐름이 두세 단계면 배우는 값이 더 커요. **상대가 여럿이거나 흐름이 자주 바뀔 때** 값을 해요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 직접 채널은 반복문 하나 (펼치기)
> 기본 채널의 배달은 `UnicastingDispatcher.doDispatch()`가 맡아요. 줄이면 이래요.
>
> ```java
> while (!success && handlerIterator.hasNext()) {
>     MessageHandler handler = handlerIterator.next();
>     try {
>         handler.handleMessage(message);        // 같은 스레드에서 바로 호출
>         success = true;
>     }
>     catch (Exception ex) {
>         …                                       // 구독자가 더 있으면 다음 사람에게
>         if (isLast || !failover) handleExceptions(exceptions, message);   // 보낸 쪽으로 던짐
>     }
> }
> ```
>
> 알 수 있는 것이 둘이에요. 한 채널에 구독자가 여럿이면 **모두가 아니라 한 명만** 받아요(차례로 돌아가며). 그리고 한 명이 실패하면 **다음 구독자에게 다시** 줘요. 모두에게 주려면 `publishSubscribe` 채널을 써요.

> [!info]- 🔬 소스 코드로 확인 2 — 초 단위로 버리는 필터 (펼치기)
> ```java
> // LastModifiedFileListFilter
> protected Instant getLastModified(File file) {
>     return Instant.ofEpochSecond(file.lastModified() / ONE_SECOND);
> }
> // AbstractLastModifiedFileListFilter
> private boolean fileIsAged(F file, Instant now) {
>     return getLastModified(file).plus(this.age).isBefore(now);
> }
> ```
>
> 10.9초에 고친 파일은 10초에 고친 것으로 쳐요. 나이를 1초로 하면 11초가 되자마자, 실제로는 **0.1초 만에** 통과할 수 있어요.

> [!info]- 🔬 소스 코드로 확인 3 — 폴러의 기본값 1 (펼치기)
> `SourcePollingChannelAdapterFactoryBean`에 이유가 주석으로 적혀 있어요. 정하지 않았으면 `maxMessagesPerPoll = 1`로 바꾸는데, 소스가 부를 때마다 값을 돌려주는 것이면 **끝없이 돌 수 있어서**예요. `fromSupplier(() -> 1)` 같은 것을 떠올리면 돼요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전 7.2에서 달라진 점
> | 분야 | 달라진 점 | 할 일 |
> |---|---|---|
> | Kafka | 공유 그룹용 `KafkaShareMessageDrivenChannelAdapter` | 필요할 때 |
> | MQTT | Paho 기반 모듈 제거 예정, HiveMQ 기반 `spring-integration-mqtt-client` | 옮길 계획 |
> | HTTP | `RestTemplate` 설정 제거 예정, `RestClient`로 | 새 코드는 `RestClient` |
> | 보안 | 자바 역직렬화의 기본 허용 목록이 좁아짐 | 내 클래스는 `addAllowedPatterns()` |
> | JDBC | `JdbcMetadataStore`의 값 칸이 `NOT NULL` | 옛 표를 고쳐요 |
> | 검증 | `PayloadValidatingMessageSelector` | 필터에서 Bean Validation |

> [!quote] 📜 설계 이야기
> 2003년 그레고어 호프와 바비 울프의 책이 "시스템을 잇는 사람들이 늘 만드는 것"에 이름과 그림을 붙였어요. Spring Integration은 그 책의 부품을 스프링 빈으로 옮긴 프로젝트예요. 여기서 만든 `Message`와 `MessageChannel`이 너무 쓸모 있어서 나중에 **스프링 프레임워크 본체로** 옮겨 갔고, 그게 [[17-02_JMS와_메시징_추상화|17-02]]에서 본 `spring-messaging`이에요.
>
> 그래서 이 장의 이름들은 낯설지 않아요. 다음 장의 Spring Cloud Stream도 바로 이 부품 위에 서 있어요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 앱 안의 컨베이어 벨트예요. 바깥은 어댑터, 사이는 부품이에요.
> - 기본 채널은 메서드 호출과 같아요. 채널을 바꾸면 스레드와 예외의 갈 곳이 바뀌어요.
> - 쓰다 만 파일은 "다 쓰고 이름 바꾸기"로 막아요.
> - "이미 읽음" 목록은 메모리에만 있어요. 옮기거나 DB에 적어요.
> - 모으는 곳에는 늘 시간 제한을 둬요.
> - 🔑 **한 문장 암기**: "**부품은 업무를, 채널은 성격을 정한다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[17-02_JMS와_메시징_추상화|17-02 메시징 추상화]], [[03-10_회복탄력성_Retryable|03-10 재시도]]
- 이 장과 이어지는 개념: [[17-08_Spring_Cloud_Stream_Function|17-08 Spring Cloud Stream]], [[18-01_배치_처리와_Spring_Batch|18-01 Spring Batch 구조]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** 직접 채널 하나에 `.handle()` 흐름 둘이 구독하고 있어요. 메시지 네 건을 보내면 각 흐름은 몇 건씩 받을까요?

> [!success]- 정답과 해설
> 두 건씩이에요. 직접 채널은 구독자 **한 명에게만**, 차례로 돌아가며 줘요. 두 곳 모두 네 건씩 받아야 하면 `publishSubscribe` 채널로 바꿔요. 실무에서 "메시지가 절반만 와요"의 흔한 원인이에요.

**문제 2. (설계)** 본사가 SFTP에 하루 한 번 가격표를 올려요. 파일이 반쯤 올라온 상태로 읽히면 안 되고, 앱을 두 대 띄워도 한 번만 처리해야 해요. 어떻게 할까요?

> [!success]- 정답과 해설
> 본사에 "임시 이름으로 올리고 다 되면 이름 바꾸기"를 부탁하고 패턴을 `*.csv`로 해요. 두 대가 함께 볼 때는 `JdbcMetadataStore`를 **같은 DB에** 두고 `FileSystemPersistentAcceptOnceFileListFilter`(SFTP는 `SftpPersistentAcceptOnceFileListFilter`)를 써요. 먼저 적은 쪽만 처리해요. 혹시 몰라 저장은 (가격표 날짜, 상품)으로 덮어쓰게 만들어 두 번 돌아도 같게 해요.

**문제 3. (디버깅)** 흐름에 `.channel(c -> c.executor(pool))`을 넣은 뒤로, 저장에 실패해도 앞 단계의 DB 변경이 롤백되지 않아요. 왜일까요?

> [!success]- 정답과 해설
> 스레드가 바뀌면 트랜잭션이 이어지지 않아요. 앞 단계는 메시지를 넘기자마자 성공으로 끝나 커밋했고, 뒤의 실패는 `errorChannel`로 갔어요. 함께 묶여야 하는 단계는 **같은 직접 채널 구간**에 두고, 실행기 채널은 그 바깥에 놓아요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring Integration은 무엇이고 메시지 브로커와 어떻게 다른가요?
> 엔터프라이즈 통합 패턴을 구현한 프레임워크로, 애플리케이션 안에서 채널과 엔드포인트를 연결해 통합 흐름을 만듭니다. 브로커는 애플리케이션 사이에서 메시지를 보관하고 전달하는 서버입니다. Spring Integration은 어댑터로 브로커뿐 아니라 파일, SFTP, 메일과도 연결합니다.

> [!question]- Q. DirectChannel과 ExecutorChannel의 차이는 무엇인가요?
> DirectChannel은 보낸 스레드에서 구독자를 직접 호출하므로 트랜잭션과 예외가 호출자에게 이어집니다. ExecutorChannel은 다른 스레드에서 처리하므로 호출자는 바로 반환되고, 예외는 에러 채널로 전달되며 트랜잭션은 이어지지 않습니다.

> [!question]- Q. 애그리게이터를 사용할 때 주의할 점은 무엇인가요?
> 묶음을 완성하는 조건이 충족되지 않으면 메시지가 저장소에 계속 남습니다. 그룹 타임아웃을 정하고 만료와 완료 시 그룹을 제거해야 합니다. 메모리 저장소는 재시작하면 사라지므로 필요하면 JDBC 같은 영속 저장소를 사용합니다.
> ↳ **꼬리 질문**: 묶음을 어떻게 구분하나요? → 기본적으로 스플리터가 넣은 correlationId와 sequenceSize 헤더를 사용하며, 직접 정할 수도 있습니다.

---

## ✅ 셀프 체크

- [ ] 여섯 가지 부품을 납품 파일 예로 설명할 수 있다
- [ ] 채널을 바꿨을 때 예외가 어디로 가는지 말할 수 있다
- [ ] 파일 함정 두 가지(쓰다 만 파일, 재시작)를 막을 수 있다
- [ ] 이 도구를 쓰지 **않을** 상황을 두 가지 말할 수 있다

## 📚 참고 자료

- [Spring Integration 레퍼런스](https://docs.spring.io/spring-integration/reference/) · [What's New in 7.2](https://docs.spring.io/spring-integration/reference/whats-new.html) · [Enterprise Integration Patterns](https://www.enterpriseintegrationpatterns.com/)
- 소스 대조: `spring-integration-core` 7.2.1 — `UnicastingDispatcher`, `AggregatingMessageHandler`, `SourcePollingChannelAdapterFactoryBean` · `spring-integration-file` 7.2.1 — `LastModifiedFileListFilter`
- 실행 확인: `i1`(납품 흐름, 채널별 스레드와 예외, 묶음과 시간 제한, 쓰다 만 파일), `i2`(이름 바꾸기, 파일 이동, 재시도, 재시작), `i3`(흐름 테스트)
- SFTP, HTTP, Kafka, 메일 어댑터, `ChainFileListFilter`, `expireGroupsUponCompletion`, `maxMessagesPerPoll(100)`, 두 대가 함께 보는 경우는 실행하지 않았어요

---

⬅️ 이전: [[17-06_Spring_for_Apache_Pulsar|17-06 Spring for Apache Pulsar]] · 🗺 [[17-00_메시징과_이벤트_개요|파트 지도]] · ➡️ 다음: [[17-08_Spring_Cloud_Stream_Function|17-08 Spring Cloud Stream과 Spring Cloud Function]]
