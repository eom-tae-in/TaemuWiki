---
tags: [infra, spring]
---
# 8부. Java와 Spring에서 동작을 확인하다 ^part-8

이전: [[KF-7부_DB와_Kafka_사이의_빈틈|7부]] · [[KF_학습_로드맵|학습 로드맵]] · 다음: [[KF-9부_실패한_레코드를_다루다|9부]]

> [!abstract] 8부에서 할 수 있게 되는 일
> 앞의 부에서 손으로 하던 poll, 커밋, 트랜잭션을 Spring이 어디까지 대신하는지 확인해요. `@KafkaListener`가 정상 반환했을 때 저장되는 위치, `@Transactional`이 실제로 연 트랜잭션, 테스트가 잡는 버그와 못 잡는 버그를 직접 재요. 자바 21, Kotlin 2.3.21, Spring Boot 4.1.3, Spring Kafka 4.1.3을 써요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-28\|28장]] | KafkaTemplate과 리스너 컨테이너는 무엇을 대신할까? | 실제로 쓰이는 설정을 앱에서 꺼내 봐요 |
| [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-29\|29장]] | 리스너가 정상 반환하면 어떤 위치가 저장될까? | 저장 방식을 골라 일이 사라지지 않게 해요 |
| [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-30\|30장]] | `@Transactional` 하나로 DB와 Kafka를 묶을 수 있을까? | 어떤 트랜잭션이 열렸는지 확인하고 설계를 골라요 |
| [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-31\|31장]] | 테스트가 통과하면 운영에서도 같을까? | 버그 종류마다 알맞은 시험을 골라요 |

---

## 28장. KafkaTemplate과 리스너 컨테이너는 무엇을 대신할까? ^kf-28

### 먼저 답부터

**되풀이하는 일(poll, 스레드, 위치 저장, 객체 만들기)을 대신해요. Kafka의 규칙은 하나도 바꾸지 않아요. 안에서는 같은 KafkaConsumer가 돌아요.**

![[kf-28-1_세_겹.svg]]

- 사라진 코드는 **어딘가에서 설정으로** 정해져 있어요. 그 값을 꺼내 볼 줄 알아야 해요.
- 빈을 직접 만들면 Boot가 물러나요. yml의 값도 함께 버려질 수 있어요.
- 앱이 켜졌다고 Kafka에 붙은 것은 아니에요.

### 어떤 일이 있었나요

> 리스너에 로그를 하나 끼우려고 컨테이너 팩토리를 빈으로 만들었어요. 테스트도 통과하고 배포도 됐어요. 그런데 그날부터 밀린 양이 줄지 않았어요. yml에는 분명히 `concurrency: 3`이 있는데 스레드는 하나만 일하고 있었어요.

이 장을 마치면 순수 자바, 리스너 컨테이너, Spring Boot가 각각 무엇을 맡는지 말하고, 실행 중인 앱에서 진짜 설정을 확인할 수 있어요.

### 같은 일을 세 겹에서 해 봐요

반납 세 건을 읽고 위치를 저장하는 일을 세 가지로 썼어요. 먼저 [[KF-5부_읽은_위치와_끝낸_위치|5부]]에서 하던 방법이에요.

**코드: 순수 자바. 스레드와 반복문과 커밋을 직접 써요**

```java src=ThreeWays#plain
/** 순수 자바: 스레드, poll, 커밋, 멈추기, 닫기를 모두 직접 적어요. */
static String plain(String topic, String group) throws Exception {
    var consumer = consumer(group);                    // 자동 커밋은 껐어요
    var thread = new Thread(() -> {
        try (consumer) {
            consumer.subscribe(List.of(topic));
            while (true) {
                var records = consumer.poll(Duration.ofSeconds(5));
                for (var r : records) handle(r);
                if (!records.isEmpty()) consumer.commitSync();
            }
        } catch (WakeupException stop) { /* 멈추라는 신호 */ }
    }, "my-loop");
    thread.start();
    await(20, "세 건", () -> Objects.equals(saved(group, topic, 0), 3L));
    consumer.wakeup();
    thread.join();
    return group;
}
```

**코드: 리스너 컨테이너. 한 건을 처리하는 함수만 남아요**

```java src=ThreeWays#container
/** 컨테이너: 반복문이 사라지고, 한 건을 처리하는 함수만 남아요. */
static String container(String topic, String group) throws Exception {
    var consumers = new DefaultKafkaConsumerFactory<String, String>(Map.of(
            "bootstrap.servers", BS, "group.id", group,
            "auto.offset.reset", "earliest",
            "key.deserializer", StringDeserializer.class,
            "value.deserializer", StringDeserializer.class));
    var box = new ContainerProperties(topic);
    box.setMessageListener((MessageListener<String, String>) ThreeWays::handle);
    var container = new KafkaMessageListenerContainer<>(consumers, box);
    container.start();
    await(20, "세 건", () -> Objects.equals(saved(group, topic, 0), 3L));
    container.stop();
    return group;
}
```

**리스너 컨테이너**(listener container)는 소비자를 하나 쥐고, poll을 되풀이하면서, 레코드마다 내 함수를 불러 주고, 정한 때에 위치를 저장하는 객체예요. 여기에 설정과 객체 만들기까지 맡기면 이렇게 돼요.

**코드: Spring Boot. 무엇을 읽을지만 적어요**

```java src=ThreeWays#boot
/** Boot: 팩토리와 컨테이너를 만드는 코드도 사라져요. */
@EnableAutoConfiguration
static class App {
    @KafkaListener(topics = "${topic}", groupId = "${group}")
    void onReturn(ConsumerRecord<String, String> r) { handle(r); }
}
static String boot(String topic, String group) throws Exception {
    try (var app = new SpringApplicationBuilder(App.class)
            .run("--topic=" + topic, "--group=" + group)) {
        await(20, "세 건", () -> Objects.equals(saved(group, topic, 0), 3L));
    }
    return group;
}
```

**실행 결과: 세 겹의 처리 결과는 같아요**

```text out=spring/ThreeWays
순수 자바 (코드 18줄)
  처리 [E1,200, E2,200, E1,900]
  스레드 my-loop
  저장한 위치 3
컨테이너 (코드 14줄)
  처리 [E1,200, E2,200, E1,900]
  스레드 noBeanNameSet-C-1
  저장한 위치 3
@KafkaListener (코드 12줄)
  처리 [E1,200, E2,200, E1,900]
  스레드 org.springframework.kafka.KafkaListenerEndpointContainer#0-0-C-1
  저장한 위치 3
```

셋 다 같은 세 건을 처리하고 3을 저장했어요. 달라진 것은 **누가 반복문을 돌리나**뿐이에요.

| 하는 일 | 순수 자바 | 컨테이너 | Boot |
|---|---|---|---|
| 설정을 읽어 소비자 만들기 | 나 | 나(팩토리) | **Boot** |
| 스레드, poll 되풀이 | 나 | **컨테이너** | 컨테이너 |
| 위치 저장하는 때 | 나 | **컨테이너** | 컨테이너 |
| 실패했을 때 | 나 | **컨테이너**의 오류 처리기 | 컨테이너 |
| 켜고 끄기 | 나 | 나 | **Boot** |
| 한 건을 처리하는 일 | 나 | 나 | 나 |

마지막 줄은 늘 우리 몫이에요. 중복을 거르고, 순서를 보고, 지급을 한 번만 하는 일은 Spring도 대신해 주지 않아요.

### 입력과 기대값: 안쪽 겹부터 한 건을 보내요

지시받은 세 가지를 **따로** 확인해요. 보낸 자리, 받은 내용, 저장된 위치예요.

| 볼 것 | 예상 |
|---|---|
| 보낸 레코드의 자리 | 0번 |
| 리스너가 받은 내용 | A:R1\|E1,200 |
| 그룹이 저장한 위치 | **?** |

**코드: 받을 컨테이너와 보낼 KafkaTemplate을 직접 만들기**

```java src=SpringProbe#listener
var received = new CompletableFuture<String>();
var props = new ContainerProperties(topic);
props.setAckMode(ContainerProperties.AckMode.RECORD);
props.setMessageListener((MessageListener<String,String>) r ->
        received.complete(r.key() + "|" + r.value()));
var listener = new KafkaMessageListenerContainer<>(consumer, props);
var template = new KafkaTemplate<>(producer);
```

**코드: 보낸 자리, 받은 내용, 저장된 위치를 하나씩 확인하기**

```java src=SpringProbe#check
listener.start();
var sent = template.send(topic, 0, "A:R1", "E1,200")
        .get(20, TimeUnit.SECONDS);
String seen = received.get(35, TimeUnit.SECONDS);
if (!"A:R1|E1,200".equals(seen)
        || sent.getRecordMetadata().offset() != 0)
    throw new AssertionError("use an empty single-partition topic");
var tp = new TopicPartition(topic, 0);
long start = System.nanoTime();
long limit = Duration.ofSeconds(15).toNanos();
while (System.nanoTime() - start < limit) {
    var offsets = admin.listConsumerGroupOffsets(group)
            .partitionsToOffsetAndMetadata()
            .get(5, TimeUnit.SECONDS);
    var stored = offsets.get(tp);
    if (stored != null && stored.offset() == 1) {
        System.out.println(
                "sent=0 received=" + seen + " committed=1");
        return;
    }
    Thread.sleep(100);
}
```

> [!quote]- 원본: 연결 설정과 닫기까지 모두
> ```java src=SpringProbe
> public class SpringProbe {
>     public static void main(String[] args) throws Exception {
>         String bs = args[0];
>         if (!bs.matches("127[.]0[.]0[.]1:[0-9]+"))
>             throw new IllegalArgumentException();
>         String topic = "lab06-spring";
>         String group = "lab06-spring-" + UUID.randomUUID();
>         var producer = new DefaultKafkaProducerFactory<String,String>(
>                 Map.of("bootstrap.servers", bs, "acks", "all",
>                        "key.serializer", StringSerializer.class,
>                        "value.serializer", StringSerializer.class));
>         var consumer = new DefaultKafkaConsumerFactory<String,String>(
>                 Map.of("bootstrap.servers", bs, "group.id", group,
>                        "enable.auto.commit", false,
>                        "auto.offset.reset", "earliest",
>                        "key.deserializer", StringDeserializer.class,
>                        "value.deserializer", StringDeserializer.class));
>         var received = new CompletableFuture<String>();
>         var props = new ContainerProperties(topic);
>         props.setAckMode(ContainerProperties.AckMode.RECORD);
>         props.setMessageListener((MessageListener<String,String>) r ->
>                 received.complete(r.key() + "|" + r.value()));
>         var listener = new KafkaMessageListenerContainer<>(consumer, props);
>         var template = new KafkaTemplate<>(producer);
>         try (var admin = Admin.create(Map.of("bootstrap.servers", bs))) {
>             listener.start();
>             var sent = template.send(topic, 0, "A:R1", "E1,200")
>                     .get(20, TimeUnit.SECONDS);
>             String seen = received.get(35, TimeUnit.SECONDS);
>             if (!"A:R1|E1,200".equals(seen)
>                     || sent.getRecordMetadata().offset() != 0)
>                 throw new AssertionError("use an empty single-partition topic");
>             var tp = new TopicPartition(topic, 0);
>             long start = System.nanoTime();
>             long limit = Duration.ofSeconds(15).toNanos();
>             while (System.nanoTime() - start < limit) {
>                 var offsets = admin.listConsumerGroupOffsets(group)
>                         .partitionsToOffsetAndMetadata()
>                         .get(5, TimeUnit.SECONDS);
>                 var stored = offsets.get(tp);
>                 if (stored != null && stored.offset() == 1) {
>                     System.out.println(
>                             "sent=0 received=" + seen + " committed=1");
>                     return;
>                 }
>                 Thread.sleep(100);
>             }
>             throw new AssertionError("group commit not observed");
>         } finally {
>             listener.stop();
>             template.destroy();
>             producer.destroy();
>         }
>     }
> }
> ```

#### 실행 직전: 저장된 위치는 0일까요, 1일까요?

#### 실행 직후: 1이에요. 다음에 읽을 번호니까요

**실행 결과: 배포본의 JAR로 돌린 것과 독립 Gradle 프로젝트로 돌린 것**

```text out=spring/SpringProbe-gradle
org.apache.kafka:kafka-clients:4.2.2 (by constraint)
org.springframework.kafka:spring-kafka:4.1.3 (by constraint)
sent=0 received=A:R1|E1,200 committed=1
```

위의 두 줄은 Gradle이 고른 버전이에요. 버전은 Boot의 목록(BOM) 하나가 정해요. `spring-kafka`에만 다른 버전을 적으면 서로 안 맞는 조합이 될 수 있어요.

> [!note]- 직접 해 보기: 두 가지로 돌리는 명령
> `_실습/spring-probe`는 이 코드 하나만 든 Gradle 프로젝트예요. 새 단일 브로커를 켠 뒤(`./single/start.sh`) `source single/env.sh`를 하고 돌려요.
>
> 1. 빈 토픽 만들기: `kafka-topics.sh --bootstrap-server "$BS" --create --topic lab06-spring --partitions 1`
> 2. 돌리기: `cd spring-probe && ./gradlew -q run --args="$BS"`
>
> 첫 기록의 자리가 0인지 검사하는 코드라서, 다시 돌리려면 새 브로커나 새 토픽이 필요해요.

### Boot 앱으로 옮겨요: 자바와 코틀린

**코드: 가장 작은 Boot 앱(자바)**

```java src=FirstApp#app
@SpringBootApplication
public class FirstApp {
    static final String TOPIC = "lab06-boot-first";

    @Bean NewTopic returns() {                     // 켤 때 토픽이 없으면 만들어요
        return TopicBuilder.name(TOPIC).partitions(1).replicas(1).build();
    }

    final KafkaTemplate<String, String> template;
    FirstApp(KafkaTemplate<String, String> template) {      // Boot가 넣어 줘요
        this.template = template;
    }

    static final CompletableFuture<String> got = new CompletableFuture<>();

    @KafkaListener(topics = TOPIC, groupId = "rewards-first")
    void onReturn(ConsumerRecord<String, String> r) {
        got.complete(r.key() + "|" + r.value() + "  (스레드 "
                + Thread.currentThread().getName() + ")");
    }

    public static void main(String[] args) throws Exception {
        try (var app = SpringApplication.run(FirstApp.class, args)) {
            var template = app.getBean(FirstApp.class).template;
            var sent = template.send(TOPIC, "A:R1", "E1,200")
                    .get(20, TimeUnit.SECONDS);
            say("보냄   %s", sent.getRecordMetadata());
            say("받음   %s", got.get(35, TimeUnit.SECONDS));
            await(15, "위치 저장",
                    () -> saved("rewards-first", TOPIC, 0) != null);
            say("저장한 위치   %d", saved("rewards-first", TOPIC, 0));
        }
    }
}
```

**코드: 같은 앱을 코틀린으로**

```kotlin src=KotlinFirst#app
const val TOPIC = "lab06-boot-kotlin"
val got = CompletableFuture<String>()

@SpringBootApplication
// Boot가 넣어 줘요
class KotlinFirst(val template: KafkaTemplate<String, String>) {
    @Bean
    fun returns() = TopicBuilder.name(TOPIC).partitions(1).replicas(1).build()

    @KafkaListener(topics = [TOPIC], groupId = "rewards-kotlin")
    fun onReturn(r: ConsumerRecord<String, String>) {
        got.complete("${r.key()}|${r.value()}")
    }
}

fun main(args: Array<String>) {
    runApplication<KotlinFirst>(*args).use { app ->
        val sent = app.getBean<KotlinFirst>()
            .template.send(TOPIC, "A:R1", "E1,200").get(20, SECONDS)
        say("보냄   ${sent.recordMetadata}")
        say("받음   ${got.get(35, SECONDS)}")
        await(15, "위치 저장") { saved("rewards-kotlin", TOPIC, 0) != null }
        say("저장한 위치   ${saved("rewards-kotlin", TOPIC, 0)}")
    }
}
```

**실행 결과: 코틀린 앱**

```text out=spring/KotlinFirstKt
보냄   lab06-boot-kotlin-0@0
받음   A:R1|E1,200
저장한 위치   1
```

`KafkaTemplate`도 `ConsumerFactory`도 만든 적이 없는데 있어요. Boot가 켜질 때 만들어 넣었어요. 이것을 **자동 구성**(auto-configuration)이라고 해요.

![[kf-28-2_설정이_가는_길.svg]]

`KafkaTemplate` 하나는 프로듀서 하나를 모든 스레드가 함께 써요. 소비자는 거꾸로 스레드마다 하나씩이에요. `KafkaConsumer`는 여러 스레드가 함께 쓰면 안 되니까요([[KF-5부_읽은_위치와_끝낸_위치#^kf-19|19장]]).

**실행 결과: 요청 스레드 8개로 보내고, 리스너 셋으로 받을 때**

```text out=spring/OneProducer
스레드 8개에서 800건을 보냄: 프로듀서 1개
concurrency=3 리스너: 소비자 3개
```

### 실제로 쓰이는 값을 꺼내 봐요

이름만 보고 짐작하지 말고 앱에게 물어요.

**코드: 켜진 앱에서 컨테이너와 클라이언트의 설정을 꺼내기**

```java src=MadeForYou#effective
/** 이름표만 보지 않고, 실제 컨테이너와 클라이언트에서 값을 꺼내요. */
static Map<String, String> effective(ConfigurableApplicationContext app) {
    var container = (ConcurrentMessageListenerContainer<?, ?>)
            app.getBean(KafkaListenerEndpointRegistry.class)
               .getListenerContainer("rewards");
    var props = container.getContainerProperties();
    var consumer = new ConsumerConfig(settings(
            app.getBean(ConsumerFactory.class).getConfigurationProperties()));
    var producer = new ProducerConfig(settings(
            app.getBean(ProducerFactory.class).getConfigurationProperties()));
```

**실행 결과: 아무것도 안 정했을 때와 yml에 정했을 때**

```text out=spring/MadeForYou lines=9-19
[실제로 쓰이는 값]        안 정함     yml에 정함
  그룹                    rewards     
  ack-mode                BATCH       RECORD
  concurrency             1           3
  poll 한 번의 최대 대기  5000ms      
  토픽이 없으면 멈춤      false       
  max.poll.records        500         100
  max.poll.interval.ms    300000      
  acks                    -1          1
  enable.idempotence      true        false
  linger.ms               5           20
```

세 줄을 눈여겨봐요.

- **그룹**: yml에 `group-id: moduta`를 적었는데도 그룹은 `rewards`예요. 리스너에 적은 `id`가 그룹 이름을 이겨요. [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-29|29장]]에서 다시 봐요.
- **ack-mode는 BATCH**: 한 건마다가 아니라 poll 한 번에 온 묶음을 다 처리한 뒤 저장해요.
- **enable.idempotence**: `acks=1`로 바꿨더니 중복 방지가 **조용히 꺼졌어요.** 브로커 클라이언트의 규칙([[KF-3부_보내는_쪽의_성공_조건#^kf-11|11장]])이 그대로 살아 있는 거예요. `acks`의 -1은 `all`과 같은 뜻이에요.

같은 설정을 여러 곳에 적으면 **좁은 곳**이 이겨요. 이름을 틀리면 아무 말 없이 기본값이에요.

**실행 결과: max.poll.records를 세 곳에 적었을 때 소비자가 받은 값**

```text out=spring/WhichWins
아무 데도 안 적음                      설정 없음(기본값 500)
spring.kafka.properties 에 100         100
 + spring.kafka.consumer 에 50         50
 + @KafkaListener(properties) 에 10    10
이름을 틀림 (max-pol-records)          설정 없음(기본값 500)
```

### 일부러 깨 봐요: 팩토리를 직접 만들어요

처음의 사고예요. 기록 하나를 끼우려고 `kafkaListenerContainerFactory`라는 이름의 빈을 만들었어요.

**코드: yml을 읽지 않는 팩토리**

```java src=MyOwnFactory#wrong
static class Wrong extends Listener {
    @Bean ConcurrentKafkaListenerContainerFactory<Object, Object>
            kafkaListenerContainerFactory(
                    ConsumerFactory<Object, Object> consumers) {
        var factory =
                new ConcurrentKafkaListenerContainerFactory<Object, Object>();
        factory.setConsumerFactory(consumers);
        factory.setRecordInterceptor((r, c) -> r);          // 이것 하나 넣으려고
        return factory;
    }
}
```

Boot는 같은 이름의 빈이 있으면 자기 것을 만들지 않아요. 그 자리에서 `spring.kafka.listener.*`를 옮겨 적는 일도 함께 사라져요.

![[kf-28-3_내_팩토리.svg]]

### 고치고 다시 재요: 필요한 빈만 더해요

**코드: 끼울 것 하나만 빈으로**

```java src=MyOwnFactory#simplest
static class Simplest extends Listener {
    @Bean RecordInterceptor<Object, Object> interceptor() {
        return (r, c) -> r;          // 빈 하나만 있으면 Boot가 알아서 끼워요
    }
}
```

팩토리까지 꼭 만들어야 하면, Boot의 설정 도우미에게 먼저 채우게 해요.

**코드: Boot의 값을 채운 뒤 내 것을 더하기**

```java src=MyOwnFactory#right
static class Right extends Listener {
    @Bean ConcurrentKafkaListenerContainerFactory<Object, Object>
            kafkaListenerContainerFactory(
                    ConsumerFactory<Object, Object> consumers,
                    ConcurrentKafkaListenerContainerFactoryConfigurer boot) {
        var factory =
                new ConcurrentKafkaListenerContainerFactory<Object, Object>();
        boot.configure(factory, consumers);  // yml의 값을 먼저 채워요
        factory.setRecordInterceptor((r, c) -> r);
        return factory;
    }
}
```

오류 처리기(`CommonErrorHandler`), 레코드 거르개(`RecordFilterStrategy`), 재할당 듣는 이도 빈으로 두면 Boot가 알아서 끼워요.

**남는 위험**: 팩토리를 둘 이상 두면(예: 묶음용 하나 더) 두 번째는 여전히 내가 채워야 해요. 도우미를 쓰고, 테스트에서 `ack-mode`와 `concurrency`를 단언해 두면 조용히 바뀌지 않아요.

### 앱은 켜졌는데 Kafka에는 못 붙었어요

**실행 결과: 브로커나 토픽이 없을 때 앱 켜기**

```text out=spring/StartsAnyway
브로커 없음                       켜짐 (3.9초) 리스너 켜짐=true, 맡은 파티션 0개
브로커 없음 + admin.fail-fast     안 켜짐
    Timed out waiting for a node assignment. Call: listNodes
토픽 없음                         켜짐 (0.1초) 리스너 켜짐=true, 맡은 파티션 0개
토픽 없음 + missing-topics-fatal  안 켜짐
    Topic(s) [lab06-typo] is/are not present and missingTopicsFatal is true
```

기본값에서는 **둘 다 켜져요.** 맡은 파티션이 0개라는 것만 달라요. 배포 도구는 "성공"이라고 하고, 리스너는 조용히 놀아요. 그래서 배포 확인에는 "프로세스가 떴나"가 아니라 **맡은 파티션 수**나 밀린 양을 넣어요([[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-43|43장]]).

켤 때 멈추게 하는 설정도 있어요. 다만 브로커가 잠깐 끊긴 사이에 앱까지 못 켜지게 되니, 토픽 이름이 틀린 것을 잡는 `missing-topics-fatal`부터 고려해요.

토픽을 만들어 주는 `NewTopic` 빈에는 숨은 힘이 하나 있어요. 이미 있는 토픽의 파티션이 적으면 **늘려요.**

**실행 결과: 코드의 파티션 수를 3에서 6으로 고치고 앱을 켰을 때**

```text out=spring/GrowsByItself
배포 전: 파티션 3개, A:R1→1번  A:R2→0번  A:R3→1번  A:R4→1번  
배포 후: 파티션 6개, A:R1→1번  A:R2→0번  A:R3→4번  A:R4→4번  
```

숫자 하나를 고쳐 배포했을 뿐인데 같은 대여가 다른 파티션으로 가기 시작해요. 순서가 깨지는 그 사고예요([[KF-4부_누구에게_어떤_순서로_보일까#^kf-13|13장]]). 운영에서는 `spring.kafka.admin.auto-create: false`로 두고, 토픽은 따로 관리하는 편이 안전해요.

### 보내기의 실패는 두 군데로 와요

**코드: 브로커에 닿기 전의 실패와 닿은 뒤의 실패**

```java src=TwoWaysToFail#later
say("%n[2KB: 브로커가 받은 뒤 거절]");
var future = template.send(topic, "A:R1", "x".repeat(2_000));
say("send() 다음 줄로 넘어왔어요");
template.flush();                       // 결과가 정해질 때까지 기다려요
say("결과: 실패=%s", future.isCompletedExceptionally());
```

| 실패 | `send()` 줄에서 | 나중에 |
|---|---|---|
| 프로듀서가 거절(1.5MB, 상한 1MB) | `KafkaException`을 던져요 | |
| 브로커가 거절(토픽 상한 1,000바이트) | **아무 일도 없어요** | `CompletableFuture`가 실패. 로그 한 줄 |

`send()`의 결과를 버리면 둘째 실패는 `LoggingProducerListener`의 로그 한 줄로만 남아요. 업무는 성공으로 끝나요. 결과를 기다리거나 콜백을 달아요([[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-31|31장]]에서 코틀린의 방법도 봐요).

> [!warning] 이 로그에는 값이 찍혀요
> 실습의 로그에는 보낸 값의 앞 100자가 그대로 있었어요. 값에 개인 정보가 있다면 `ProducerListener` 빈을 직접 두고 `setIncludeContents(false)`로 끄세요.

### 무엇을 고를까요

| 상황 | 고르기 | 까닭 |
|---|---|---|
| Boot 앱에서 토픽을 읽고 쓰기 | `@KafkaListener`와 `KafkaTemplate` | 켜고 끄기, 실패 처리, 측정까지 이어져요 |
| 실행 중에 리스너를 만들고 지우기 | 컨테이너를 직접 | 토픽 이름이 켤 때 정해지지 않아요 |
| 파티션마다 다른 속도, 특이한 멈춤 | 순수 `KafkaConsumer` | 반복문을 내가 쥐어야 해요 |
| 짧은 도구, Spring이 없는 곳 | 순수 클라이언트 | 라이브러리 하나면 돼요 |
| 상태와 집계 | Kafka Streams | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-36\|36장]]부터 |

> [!note]- 버전 차이: Boot 3에서 4로 올렸더니 KafkaTemplate이 없어요
> Boot 4부터 자동 구성이 기능마다 다른 모듈로 나뉘었어요. Boot 3에서는 `spring-kafka`만 넣어도 됐지만, 4에서는 `spring-boot-starter-kafka`가 필요해요. 4.1.3에서 Boot의 kafka 모듈만 빼고 리스너가 있는 앱을 돌려 봤어요.
>
> ```text out=spring/OnlyTheLibrary
> 앱은 켜졌어요. 오류도 경고도 없어요.
> KafkaTemplate 빈 0개, ConsumerFactory 빈 0개
> 리스너 등록소 0개
> ```
>
> 오류가 없어서 더 위험해요. 리스너는 **영영 불리지 않아요.** 빈을 주입받는 코드가 있어야 그제야 "빈이 없다"고 알려 줘요. 테스트용은 `spring-boot-starter-kafka-test`예요.

> [!note]- 더 깊이: 리스너가 멈추고 켜지는 차례
> 컨테이너는 다른 빈이 모두 준비된 뒤 거의 마지막에 켜지고, 앱을 끌 때는 먼저 멈춰요. 그래서 리스너가 쓰는 DB 연결은 리스너보다 오래 살아요. 특정 리스너만 켜고 끄려면 `KafkaListenerEndpointRegistry`에서 `id`로 꺼내 `start()`, `stop()`을 불러요. `id`를 안 적으면 이름이 `org.springframework.kafka.KafkaListenerEndpointContainer#0`처럼 되어 스레드 이름과 로그에서 구분하기 어려워요. **id는 늘 적어요.**

### 스스로 확인하기

**핵심 세 문장**

1. 컨테이너는 반복문과 위치 저장을, Boot는 설정과 객체 만들기를 대신해요.
2. 빈을 직접 만들면 Boot가 물러나요. 실제 값을 앱에서 꺼내 확인해요.
3. 켜진 앱과 일하는 앱은 달라요. 맡은 파티션을 봐요.

**직접 바꿔 볼 과제**: `ThreeWays`의 Boot 앱에 `--spring.kafka.listener.ack-mode=record`를 더해도 처리 결과가 같을까요? 무엇이 달라질까요? [[KF_연습문제#^ex-28|연습문제 28]] · [[KF_연습문제_해설#^sol-28|해설 28]]

**면접 질문**: "`@KafkaListener`를 붙이면 내부에서 어떤 일이 일어납니까?" [[KF_면접_질문#^iv-28|면접 질문 28]]

- 꼬리 질문: 컨테이너 팩토리를 직접 등록했더니 yml의 값이 사라졌어요. 왜 그럴까요?

**다음 장으로 넘어갈 기준**: 실행 중인 앱의 `ack-mode`를 꺼내는 방법을 말할 수 있으면 돼요. 그런데 그 값이 BATCH라면, 세 건 중 두 번째에서 실패했을 때 어디부터 다시 올까요?

### 출처

- 자동 구성되는 빈과 물러나는 조건: [Spring Boot 4.1, Apache Kafka Support](https://docs.spring.io/spring-boot/4.1/reference/messaging/kafka.html), 소스 `KafkaAutoConfiguration`, `KafkaAnnotationDrivenConfiguration`(v4.1.3)
- 컨테이너와 `enable.auto.commit`을 끄는 규칙: [Spring Kafka, Message Listener Containers](https://docs.spring.io/spring-kafka/reference/kafka/receiving-messages/message-listener-container.html)
- `NewTopic`이 파티션을 늘린다는 설명, 브로커가 없어도 켜지는 까닭: [Spring Kafka, Configuring Topics](https://docs.spring.io/spring-kafka/reference/kafka/configuring-topics.html)
- Boot 4의 모듈 나누기: [Modularizing Spring Boot](https://spring.io/blog/2025/10/28/modularizing-spring-boot), `spring-kafka`만 넣어 자동 구성이 안 된 사례: [spring-kafka #4278](https://github.com/spring-projects/spring-kafka/issues/4278)
- 직접 실행: `spring/SpringProbe`, `spring/SpringProbe-gradle`(시나리오 [[KF_검증_기록과_참고자료#^e01|E01]]), `spring/ThreeWays`, `spring/FirstApp`, `spring/KotlinFirstKt`, `spring/MadeForYou`, `spring/MyOwnFactory`, `spring/WhichWins`, `spring/OneProducer`, `spring/TwoWaysToFail`, `spring/StartsAnyway`, `spring/GrowsByItself`, `spring/OnlyTheLibrary`. **증거의 수준**: 앱에서 꺼낸 값과 소스. Boot 3에서는 돌려 보지 않았어요. 확인한 날 2026-12-24.

---

## 29장. 리스너가 정상 반환하면 어떤 위치가 저장될까? ^kf-29

### 먼저 답부터

**"이 레코드까지 끝났다"고 저장돼요. 컨테이너는 내 메서드가 반환한 것을 일이 끝난 것으로 봐요. 다른 스레드에 넘긴 일은 몰라요.**

![[kf-29-1_언제_저장되나.svg]]

- 기본값(BATCH)은 한 번에 받은 묶음을 **모두** 처리한 뒤 저장해요.
- 일을 넘기고 반환하면 저장이 일보다 앞서가요. 죽으면 **사라져요.**
- 결과(`CompletableFuture`)를 돌려주면 컨테이너가 끝날 때까지 기다려 줘요.

### 어떤 일이 있었나요

> 지급이 느려서 리스너 안의 일을 스레드 풀로 넘겼어요. 처리량이 열 배가 됐어요. 일주일 뒤 배포할 때마다 마일리지가 안 들어왔다는 문의가 몇 건씩 왔어요. 밀린 양은 늘 0이었고, 오류 로그도 없었어요.

이 장을 마치면 저장 방식(ack mode)을 고르고, 비동기 처리에서도 일이 사라지지 않게 하고, 저장된 위치를 믿어도 되는지 판단할 수 있어요.

### 입력과 기대값: 세 건 중 두 번째에서만 실패

반납 세 건(R1, R2, R3)을 받아요. R2를 처음 처리할 때만 실패해요. 실패하는 방법은 둘이에요. **예외를 던지기**와 **프로세스가 그 자리에서 죽기**예요.

| | 다시 올 때 첫 레코드 |
|---|---|
| RECORD, 예외 | R2 |
| BATCH, 예외 | **?** |
| RECORD, 죽음 | R2 |
| BATCH, 죽음 | **?** |

**코드: 받을 때마다 지금 저장된 위치를 물어보는 리스너**

```java src=SecondFails#listener
@EnableAutoConfiguration
static class App {
    @KafkaListener(id = "rewards", topics = "${topic}")
    void onReturn(ConsumerRecord<String, String> r) throws Exception {
        say("  %s 받음 (지금 저장된 위치 %s)", r.key(), saved(group, topic, 0));
        if (r.key().equals("A:R2") && !failed) {
            failed = true;
            if (how.equals("throw"))
                throw new IllegalStateException("처음 한 번만 실패");
            // 그 자리에서 죽어요
            if (how.equals("die")) Runtime.getRuntime().halt(1);
        }
        say("     지급 %s", Rewards.apply(pg, Rewards.Event.of(r)));
    }
}
```

#### 실행 직전: BATCH는 묶음이 끝나야 저장해요. 그러면 둘 다 R1부터일까요?

#### 실행 직후: 예외는 R2부터, 죽음은 R1부터예요

![[kf-29-4_다시_오는_범위.svg]]

**실행 결과: BATCH에서 예외를 던졌을 때**

```text out=spring/SecondFails lines=11-19
[두 번째에서 예외, ack-mode=batch]
  A:R1 받음 (지금 저장된 위치 null)
     지급 APPLIED
  A:R2 받음 (지금 저장된 위치 null)
  A:R2 받음 (지금 저장된 위치 1)
     지급 APPLIED
  A:R3 받음 (지금 저장된 위치 1)
     지급 APPLIED
  끝: 저장된 위치 3, 지급 3건, 잔액 600점
```

`null`은 저장한 적이 없다는 뜻이에요. R2가 다시 왔을 때 저장된 위치는 1이었어요. 예외가 나면 컨테이너는 **그때까지 끝난 것을 먼저 저장**하고, 실패한 것부터 다시 읽도록 자리를 되돌려요.

**실행 결과: BATCH에서 프로세스가 죽었을 때**

```text out=spring/SecondFails lines=32-43
[두 번째에서 프로세스가 죽음, ack-mode=batch]
  A:R1 받음 (지금 저장된 위치 null)
     지급 APPLIED
  A:R2 받음 (지금 저장된 위치 null)
  -- 다시 켬 --
  A:R1 받음 (지금 저장된 위치 null)
     지급 REPLAY
  A:R2 받음 (지금 저장된 위치 null)
     지급 APPLIED
  A:R3 받음 (지금 저장된 위치 null)
     지급 APPLIED
  끝: 저장된 위치 3, 지급 3건, 잔액 600점
```

죽으면 저장할 틈이 없어요. 이미 지급한 R1이 다시 왔고, 수신 기록이 걸러서(REPLAY) 잔액은 600점으로 맞아요. 중복을 거르는 표가 없었다면 800점이에요.

> [!quote]- 원본: 네 가지 모두
> ```text out=spring/SecondFails
> [두 번째에서 예외, ack-mode=record]
>   A:R1 받음 (지금 저장된 위치 null)
>      지급 APPLIED
>   A:R2 받음 (지금 저장된 위치 1)
>   A:R2 받음 (지금 저장된 위치 1)
>      지급 APPLIED
>   A:R3 받음 (지금 저장된 위치 2)
>      지급 APPLIED
>   끝: 저장된 위치 3, 지급 3건, 잔액 600점
> 
> [두 번째에서 예외, ack-mode=batch]
>   A:R1 받음 (지금 저장된 위치 null)
>      지급 APPLIED
>   A:R2 받음 (지금 저장된 위치 null)
>   A:R2 받음 (지금 저장된 위치 1)
>      지급 APPLIED
>   A:R3 받음 (지금 저장된 위치 1)
>      지급 APPLIED
>   끝: 저장된 위치 3, 지급 3건, 잔액 600점
> 
> [두 번째에서 프로세스가 죽음, ack-mode=record]
>   A:R1 받음 (지금 저장된 위치 null)
>      지급 APPLIED
>   A:R2 받음 (지금 저장된 위치 1)
>   -- 다시 켬 --
>   A:R2 받음 (지금 저장된 위치 1)
>      지급 APPLIED
>   A:R3 받음 (지금 저장된 위치 2)
>      지급 APPLIED
>   끝: 저장된 위치 3, 지급 3건, 잔액 600점
> 
> [두 번째에서 프로세스가 죽음, ack-mode=batch]
>   A:R1 받음 (지금 저장된 위치 null)
>      지급 APPLIED
>   A:R2 받음 (지금 저장된 위치 null)
>   -- 다시 켬 --
>   A:R1 받음 (지금 저장된 위치 null)
>      지급 REPLAY
>   A:R2 받음 (지금 저장된 위치 null)
>      지급 APPLIED
>   A:R3 받음 (지금 저장된 위치 null)
>      지급 APPLIED
>   끝: 저장된 위치 3, 지급 3건, 잔액 600점
> ```

그러니 RECORD로 바꾸는 것은 중복을 **줄일** 뿐이에요. 지급은 됐고 저장은 안 된 한 건은 여전히 남아요([[KF-6부_한_번_처리했다는_말의_범위#^kf-20|20장]]).

### 저장하는 때를 고르는 다섯 가지

**실행 결과: 한 번에 받은 네 건을 처리할 때, 각 레코드를 시작하는 순간의 저장된 위치**

```text out=spring/WhenSaved
                     1건째  2건째  3건째  4건째  다 끝난 뒤
record               없음   1      2      3      4
batch (기본값)       없음   없음   없음   없음   4
manual               없음   없음   없음   없음   4
manual_immediate     없음   1      2      3      4
자동 커밋 (0.1초)    없음   없음   없음   없음   4
```

| 방식 | 저장하는 때 | 주의할 것 |
|---|---|---|
| RECORD | 한 건을 처리할 때마다 | 건마다 브로커를 다녀와요 |
| BATCH(기본값) | 받은 묶음을 모두 처리한 뒤 | 죽으면 최대 `max.poll.records`(500)건이 다시 와요 |
| MANUAL | 내가 `acknowledge()`한 것을 모아 묶음 끝에 | BATCH와 때가 같아요 |
| MANUAL_IMMEDIATE | `acknowledge()`하는 그 순간 | 리스너 스레드에서 불러야 바로 저장돼요 |
| 자동 커밋 | 다음 poll 때 시간이 됐으면 | 컨테이너가 아니라 클라이언트가 저장해요 |

이 밖에 정한 건수나 시간마다 저장하는 COUNT, TIME, COUNT_TIME이 있어요. 넷 다 **묶음을 처리한 뒤에** 조건을 봐요.

**정확히 말하면**, `enable.auto.commit`의 Kafka 기본값은 true예요. 그런데 Spring Kafka 2.3부터는 따로 적지 않으면 false로 바꿔요. 순수 자바 코드를 옮길 때 이 차이로 동작이 달라져요. 건마다 저장하는 비용은 [[KF-5부_읽은_위치와_끝낸_위치#^kf-17|17장]]에서 쟀어요.

### acknowledge()를 안 부르면 다시 올까요?

실패했으니 ack를 안 하고 반환했어요. "안 끝났다고 했으니 다시 오겠지"라고 생각하기 쉬워요.

**코드: 실패하면 ack하지 않고 반환**

```java src=NotAcked#listener
@EnableAutoConfiguration
static class App {
    @KafkaListener(topics = "${topic}", groupId = "${group}")
    void on(String value, Acknowledgment ack) {
        got.add(value);
        if (value.equals("E3") && !allow) return;    // 실패했으니 ack를 안 해요
        ack.acknowledge();
    }
}
```

**실행 결과: ack하지 않은 E3의 운명**

```text out=spring/NotAcked
E3까지 받고 3초 기다림: 받은 것 [E1, E2, E3], 저장된 위치 2
앱을 다시 켬:           받은 것 [E3], 저장된 위치 2
E4가 오고 ack함:        받은 것 [E4], 저장된 위치 4
한 번 더 다시 켬:       받은 것 []
```

- 앱이 켜져 있는 동안에는 **다시 안 와요.** 소비자의 읽는 자리는 이미 지나갔으니까요.
- 다시 켜면 와요. 저장된 위치가 2였거든요.
- 그런데 뒤에 온 E4를 ack하는 순간 위치가 4가 됐어요. E3은 **영영** 안 와요.

저장된 위치는 "어디까지"라는 숫자 하나예요. "3번만 빼고"라고 말할 방법이 없어요. 실패를 알리려면 **예외를 던지거나** `ack.nack(대기 시간)`을 불러요. 둘 다 그 레코드부터 다시 읽게 해요. 몇 번 되풀이하고 어디로 치울지는 [[KF-9부_실패한_레코드를_다루다#^kf-32|32장]]에서 정해요.

### 일부러 깨 봐요: 일을 넘기고 바로 반환해요

한 건에 0.3초 걸리는 지급 10건을 스레드 둘에 넘겨요. 4건을 지급했을 때 프로세스를 죽이고 다시 켜요.

**코드: 넘기고 바로 반환**

```java src=HandOff#forget
@EnableAutoConfiguration
static class Forget {
    @KafkaListener(topics = "${topic}", groupId = "${group}")
    void on(ConsumerRecord<String, String> r) {
        workers.submit(() -> pay(r));          // 넘기고 바로 반환해요
    }
}
```

![[kf-29-2_넘기고_반환.svg]]

**실행 결과: 죽이고 다시 켰을 때**

```text out=spring/HandOff lines=1-4
[넘기고 반환]
  죽기 직전: 저장된 위치 10, 지급 4건
  다시 켠 뒤 6초: 새로 받은 것 0건, 저장된 위치 10, 지급 4건
  반납 10건 중 지급 안 된 것 6건
```

리스너는 10번 모두 "정상 반환"했어요. 컨테이너는 10까지 저장했고요. 남은 6건은 죽은 프로세스의 메모리에만 있었어요. `@Async`를 붙인 메서드를 부르는 것도 똑같아요.

### 고치고 다시 재요: 결과를 돌려줘요

**코드: 끝나면 알려 줄 약속(Future)을 돌려주기**

```java src=HandOff#track
@EnableAutoConfiguration
static class Track {
    @KafkaListener(topics = "${topic}", groupId = "${group}")
    CompletableFuture<Void> on(ConsumerRecord<String, String> r) {
        // 결과를 돌려줘요
        return CompletableFuture.runAsync(() -> pay(r), workers);
    }
}
```

**실행 결과: 같은 순간에 죽이고 다시 켰을 때**

```text out=spring/HandOff lines=6-9
[결과(Future)를 돌려줌]
  죽기 직전: 저장된 위치 4, 지급 4건
  다시 켠 뒤 6초: 새로 받은 것 6건, 저장된 위치 10, 지급 10건
  반납 10건 중 지급 안 된 것 0건
```

Spring Kafka는 리스너가 `CompletableFuture`(코틀린은 `suspend`)를 돌려주면 저장 방식을 저절로 MANUAL로 바꾸고, 일이 끝난 것만 저장해요. 끝나는 순서가 뒤섞여도 괜찮을까요?

**코드: ack를 모아 뒀다가 E3, E2, E1 차례로 부르기**

```java src=OutOfOrderAck#order
for (String done : List.of("E3", "E2", "E1")) {        // 끝난 순서
    held.get(done).acknowledge();
    Thread.sleep(1000);
    say("  %s 끝남 → 저장된 위치 %s", done, saved(group, topic, 0));
```

![[kf-29-3_거꾸로_간_위치.svg]]

그냥 MANUAL이면 3, 2, 1로 저장됐어요. 처음에는 **앞질러** 갔고(이때 죽으면 E1, E2가 사라져요), 나중에는 **거꾸로** 갔어요. `async-acks: true`를 켜면 컨테이너가 앞의 것이 끝날 때까지 참았다가 한 번에 3을 저장해요. `CompletableFuture`나 `suspend`를 돌려주면 이것이 저절로 켜져요.

공짜는 아니에요. 빈칸이 있는 동안 컨테이너는 새 레코드를 받지 않아요. 가장 느린 한 건이 다음 묶음을 붙잡아요.

> [!quote]- 원본: asyncAcks를 끄고 켰을 때
> ```text out=spring/OutOfOrderAck
> [async-acks=false]
>   E3 끝남 → 저장된 위치 3
>      그 사이 온 E4를 받음
>   E2 끝남 → 저장된 위치 2
>   E1 끝남 → 저장된 위치 1
>   모두 끝난 뒤 받은 것 [E1, E2, E3, E4]
> [async-acks=true]
>   E3 끝남 → 저장된 위치 null
>      그 사이 온 E4를 아직 안 받음(일부러 쉬는 중)
>   E2 끝남 → 저장된 위치 null
>   E1 끝남 → 저장된 위치 3
>   모두 끝난 뒤 받은 것 [E1, E2, E3, E4]
> ```

**남는 위험**: 순서는 지켜지지 않아요. 같은 자전거의 사건 둘이 함께 돌면 뒤의 것이 먼저 끝날 수 있어요. 순서가 필요하면 보통 리스너로 하나씩 하거나, 열쇠마다 줄을 세워요([[KF-5부_읽은_위치와_끝낸_위치#^kf-19|19장]]). `CompletableFuture`를 만들기도 전에 예외가 나는 경우(예: 풀이 가득 참)도 잡아서 실패한 Future로 돌려줘야 해요.

### 묶음으로 받을 때

DB에 한 번에 넣으려고 `List`로 받기도 해요(batch listener). 다섯 건 중 E3이 처음 한 번만 실패해요.

**코드: 어느 것에서 실패했는지 알려 주기**

```java src=WholeBatch#listener
@KafkaListener(topics = "${topic}", groupId = "${group}", batch = "true")
void on(List<ConsumerRecord<String, String>> records) throws Exception {
    calls.add(records.stream().map(r -> r.value()).toList()
            + ", 저장된 위치 " + saved(group, topic, 0));
    for (var r : records)
        try { work(r); }
        catch (IllegalStateException e) {
            if (how.equals("그냥 던짐")) throw e;
            // 어느 것인지 알려요
            throw new BatchListenerFailedException("실패", e, r);
        }
}
```

**실행 결과: 다시 온 범위**

```text out=spring/WholeBatch
[그냥 던짐]
  1번째 호출 [E1, E2, E3, E4, E5], 저장된 위치 null
  2번째 호출 [E1, E2, E3, E4, E5], 저장된 위치 null
[어느 것인지 알려 줌]
  1번째 호출 [E1, E2, E3, E4, E5], 저장된 위치 null
  2번째 호출 [E3, E4, E5], 저장된 위치 2
```

그냥 예외를 던지면 컨테이너는 어느 것이 문제인지 몰라서 **묶음 전체**를 다시 줘요. `BatchListenerFailedException`에 실패한 레코드를 담아 던지면 그 앞까지 저장하고 E3부터 다시 줘요. 묶음 전체를 DB 트랜잭션 하나로 넣었다면 앞의 E1, E2도 되돌려졌을 테니, 그때는 그냥 던지는 쪽이 맞아요. **트랜잭션의 범위와 알려 주는 자리를 맞춰요.**

### id, groupId, concurrency

**코드: 그룹 이름을 정하는 네 가지 모양**

```java src=IdIsGroup#listeners
@EnableAutoConfiguration
static class App {
    @KafkaListener(topics = "${topic}")
    void a(String v) {}

    @KafkaListener(id = "push", topics = "${topic}")
    void b(String v) {}

    @KafkaListener(id = "mail", idIsGroup = false, topics = "${topic}")
    void c(String v) {}

    @KafkaListener(id = "stat", groupId = "stats", topics = "${topic}")
    void d(String v) {}
}
```

**실행 결과: 실제 그룹 이름**

```text out=spring/IdIsGroup
yml의 group-id=moduta
리스너의 id             그룹
(자동 이름)#0           moduta
mail                    moduta
push                    push
stat                    stats
```

`id`만 적으면 **id가 그룹 이름**이 돼요. yml의 그룹보다 세요. 로그에 이름을 붙이려고 `id`를 더했다가 그룹이 바뀌면, 저장된 위치가 없는 새 그룹이라 처음부터 다시 읽거나(earliest) 그동안의 것을 건너뛰어요(latest). `groupId`를 함께 적거나 `idIsGroup = false`로 막아요.

**concurrency**는 컨테이너 안의 소비자 수예요. 3이면 같은 그룹의 소비자 셋이 생겨요.

**실행 결과: 스레드 셋이 파티션을 나눠 가진 모습**

```text out=spring/Hands
[토픽 하나, 파티션 6개]
  hands-0-C-1   [six-0, six-1]
  hands-1-C-1   [six-2, six-3]
  hands-2-C-1   [six-4, six-5]
[토픽 하나, 파티션 2개]
  hands-0-C-1   [two-0]
  hands-1-C-1   [two-1]
  hands-2-C-1   없음(놀고 있음)
[토픽 셋, 파티션 1개씩]
  hands-0-C-1   [a-0, b-0, c-0]
  hands-1-C-1   없음(놀고 있음)
  hands-2-C-1   없음(놀고 있음)
[토픽 셋, 파티션 1개씩 + RoundRobinAssignor]
  hands-0-C-1   [a-0]
  hands-1-C-1   [b-0]
  hands-2-C-1   [c-0]
```

파티션이 두 개면 하나는 놀아요. 뜻밖인 것은 세 번째예요. 토픽 셋을 함께 읽게 하고 스레드를 셋 뒀는데 **한 스레드가 다 가졌어요.** 기본 분배 방법(RangeAssignor)이 토픽마다 따로 앞사람부터 나눠 주기 때문이에요. 토픽마다 리스너를 나누거나 분배 방법을 바꿔요.

> [!warning] 리스너 객체는 하나예요
> 스레드 셋이 같은 빈의 같은 메서드를 불러요. 빈의 필드에 "지금 처리 중인 반납"을 담아 두면 서로 덮어써요. 필드에는 바뀌지 않는 것만 두세요.

### 무엇을 고를까요

| 상황 | 고르기 |
|---|---|
| 대부분 | BATCH + 받는 쪽의 중복 방지 키 |
| 한 건이 오래 걸리고 다시 하기가 비쌈 | RECORD + 중복 방지 키 |
| 외부 응답을 기다리는 일을 여럿 함께 | `CompletableFuture`나 `suspend` 돌려주기. 순서는 포기 |
| 한 묶음을 DB에 한 번에 | 묶음 리스너 + 트랜잭션 하나 |
| 레코드 하나 안에서 저장할 때를 골라야 함 | MANUAL_IMMEDIATE. 부르지 않는 길이 없는지 확인 |

> [!note]- 버전 차이
> - 리스너마다 저장 방식을 다르게 하는 `@KafkaListener(ackMode = …)`는 Spring Kafka 4.1에서 생겼어요. 그 전에는 팩토리를 따로 만들어야 했어요.
> - 비동기 반환(`CompletableFuture`, `Mono`, `suspend`)은 3.2부터예요. `asyncAcks`는 2.8부터고요.
> - 비동기 리스너에서 실패가 되풀이되면, 막는 리스너보다 한 번 더 불릴 수 있다고 문서가 알려 줘요. 다시 불려도 되는 일이어야 해요.

### 스스로 확인하기

**핵심 세 문장**

1. 컨테이너는 "반환"을 "끝"으로 봐요. 일이 끝나기 전에 반환하면 안 돼요.
2. ack하지 않는 것은 다시 달라는 말이 아니에요. 예외나 `nack`으로 말해요.
3. 어떤 방식이든 "일은 끝났고 저장은 안 된" 한 건이 남아요. 중복 방지 키는 늘 필요해요.

**직접 바꿔 볼 과제**: `HandOff`의 `Track`에서 스레드 풀을 2개에서 10개로 늘리면, 죽기 직전의 저장된 위치와 지급 건수는 어떻게 달라질까요? [[KF_연습문제#^ex-29|연습문제 29]] · [[KF_연습문제_해설#^sol-29|해설 29]]

**면접 질문**: "리스너에서 `@Async` 메서드를 호출하면 어떤 문제가 생깁니까?" [[KF_면접_질문#^iv-29|면접 질문 29]]

- 꼬리 질문: `CompletableFuture`를 반환하면 순서는 어떻게 됩니까?

**다음 장으로 넘어갈 기준**: "밀린 양이 0인데 일이 사라졌다"가 어떻게 가능한지 설명할 수 있으면 돼요. 이제 리스너 안에서 DB도 쓰고 Kafka로도 보내요. `@Transactional` 하나면 될까요?

### 출처

- 저장 방식과 자동 커밋의 기본값 변경, `nack`: [Spring Kafka, Message Listener Containers](https://docs.spring.io/spring-kafka/reference/kafka/receiving-messages/message-listener-container.html)의 Committing Offsets
- 순서가 뒤섞인 ack: [Spring Kafka, Manually Committing Offsets](https://docs.spring.io/spring-kafka/reference/kafka/receiving-messages/ooo-commits.html), 비동기 반환: [Asynchronous @KafkaListener Return Types](https://docs.spring.io/spring-kafka/reference/kafka/receiving-messages/async-returns.html)
- 예외가 나면 끝난 것을 먼저 저장하는 줄: 소스 `KafkaMessageListenerContainer.invokeErrorHandler`(v4.1.3)
- 직접 실행: `spring/SecondFails`(시나리오 [[KF_검증_기록과_참고자료#^e02|E02]]), `spring/HandOff`, `spring/OutOfOrderAck`([[KF_검증_기록과_참고자료#^e03|E03]]), `spring/WhenSaved`, `spring/NotAcked`, `spring/WholeBatch`, `spring/IdIsGroup`, `spring/Hands`. **증거의 수준**: 저장된 위치는 리스너가 아니라 따로 연 Admin 연결로 물었어요. 앱은 따로 띄운 프로세스를 진짜로 죽였어요. 확인한 날 2026-12-24.

---

## 30장. @Transactional 하나로 DB와 Kafka를 묶을 수 있을까? ^kf-30

### 먼저 답부터

**없어요. `@Transactional`은 둘을 나란히 열고 차례로 커밋할 뿐이에요. 첫 번째가 되고 두 번째가 실패하면 하나만 남아요.**

![[kf-30-1_두_커밋_사이.svg]]

- 먼저 **어떤 트랜잭션이 열렸는지** 확인해요. 이름이 같아도 DB가 아닐 수 있어요.
- DB 커밋이 먼저, Kafka 커밋이 나중이에요. 틈은 줄지만 없어지지 않아요.
- 빠지면 안 되는 사건은 편지함으로 보내요. 읽고 쓰는 리스너에는 수신 기록을 둬요.

### 어떤 일이 있었나요

> 사건이 두 번 나가지 않게 하려고 yml에 `transaction-id-prefix` 한 줄을 넣었어요. Kafka 쪽은 잘 됐어요. 그런데 며칠 뒤, 예외가 난 요청의 DB 기록이 **지워지지 않고** 남아 있었어요. `@Transactional`은 그대로 붙어 있었는데요.

이 장을 마치면 지금 열린 트랜잭션이 무엇인지 확인하고, 두 커밋 사이의 사고를 재현하고, 업무마다 알맞은 설계를 고를 수 있어요.

### 먼저 확인해요: 지금 열린 것이 무엇인가요

**트랜잭션 관리자**(transaction manager)는 `@Transactional`을 보고 실제로 시작과 커밋을 해 주는 객체예요. DB용과 Kafka용이 따로 있어요. 이름을 믿지 않고, 메서드 안에서 진짜로 열린 자원을 물었어요.

**코드: 지금 스레드에 묶인 트랜잭션을 확인하는 서비스**

```java src=WhichManager#service
static class Service {
    final DataSource db; final ProducerFactory<?, ?> kafka;
    Service(DataSource db, ProducerFactory<?, ?> kafka) {
        this.db = db; this.kafka = kafka;
    }

    /** 지금 스레드에 묶인 자원을 봐요. 이름이 아니라 실제로 열린 것을 물어요. */
    String open() {
        var out = new ArrayList<String>();
        if (hasResource(db)) out.add("DB");      // 스프링이 묶어 둔 것이 있나
        if (hasResource(kafka)) out.add("Kafka");
        return out.isEmpty() ? "열린 트랜잭션 없음" : String.join(" + ", out);
    }

    public String none() { return open(); }
    @Transactional public String plain() { return open(); }
    public String self() { return plain(); }  // 내 메서드를 직접 불러요
    @Transactional("transactionManager") public String db() { return open(); }
    @Transactional("kafkaTransactionManager")
    public String kafka() { return open(); }

    @Transactional public void writeThenFail(JdbcTemplate jdbc) {
        jdbc.update("INSERT INTO note VALUES ('지워져야 하는 줄')");
        throw new IllegalStateException("업무 오류");
    }
}
```

**실행 결과: yml 한 줄이 바꾼 것**

```text out=spring/WhichManager lines=1-17
[transaction-id-prefix 없음]
  관리자 빈: transactionManager
  표시 없음                                   열린 트랜잭션 없음
  @Transactional                              DB
  같은 클래스 안에서 부름                     열린 트랜잭션 없음
  @Transactional("transactionManager")        DB
  @Transactional("kafkaTransactionManager")   NoSuchBeanDefinitionException
  DB에 쓰고 예외를 던진 뒤 남은 줄 0개

[transaction-id-prefix 있음]
  관리자 빈: kafkaTransactionManager
  표시 없음                                   열린 트랜잭션 없음
  @Transactional                              Kafka
  같은 클래스 안에서 부름                     열린 트랜잭션 없음
  @Transactional("transactionManager")        NoSuchBeanDefinitionException
  @Transactional("kafkaTransactionManager")   Kafka
  DB에 쓰고 예외를 던진 뒤 남은 줄 1개
```

`transaction-id-prefix`를 넣자 **DB 관리자가 사라졌어요.** Boot는 트랜잭션 관리자가 하나라도 있으면 DB용을 만들지 않아요. 이 설정 때문에 Kafka용이 먼저 생겼고, 이름 없는 `@Transactional`은 Kafka만 묶었어요. DB의 `INSERT`는 그 자리에서 커밋됐고, 예외가 나도 한 줄이 남았어요. 이게 처음의 사고예요.

**코드: DB 관리자를 직접 만들고 기본으로 정하기**

```java src=WhichManager#both
static class Both extends App {
    @Bean @Primary JdbcTransactionManager transactionManager(DataSource db) {
        // 이름 없는 @Transactional은 DB로
        return new JdbcTransactionManager(db);
    }
}
```

**실행 결과: 둘 다 있을 때**

```text out=spring/WhichManager lines=19-26
[transaction-id-prefix 있음 + DB 관리자를 직접 만듦]
  관리자 빈: transactionManager, kafkaTransactionManager
  표시 없음                                   열린 트랜잭션 없음
  @Transactional                              DB
  같은 클래스 안에서 부름                     열린 트랜잭션 없음
  @Transactional("transactionManager")        DB
  @Transactional("kafkaTransactionManager")   Kafka
  DB에 쓰고 예외를 던진 뒤 남은 줄 0개
```

`@Primary`가 있으니 이름 없는 `@Transactional`은 다시 DB예요. 그래도 관리자가 둘인 앱에서는 **늘 이름을 적는 편**이 읽는 사람에게 안전해요.

가운데 줄도 봐요. 같은 클래스 안에서 부른 메서드는 `@Transactional`이 있어도 아무것도 안 열려요. 스프링이 바깥에 씌운 대리인을 거치지 않기 때문이에요. Kafka와 상관없는 규칙이지만, 여기서도 똑같이 속아요.

> [!note]- 확인한 범위
> Boot 4.1.3과 `spring-boot-starter-jdbc`로 확인했어요. DB용 자동 구성에 `@ConditionalOnMissingBean(TransactionManager.class)`이 붙어 있어요. JPA를 쓰는 앱에서는 돌려 보지 않았어요. 쓰는 조합에서 위 서비스의 `open()`을 한 번 불러 보는 것이 가장 확실해요.

### 입력과 기대값: 두 커밋이 갈라지는 다섯 순간

DB용 `@Transactional` 메서드 안에서 반납을 적고 `kafka.send()`를 불러요. Kafka 쪽도 `transaction-id-prefix`가 있어서, 스프링이 Kafka 트랜잭션을 **DB 트랜잭션에 맞춰** 함께 열고 닫아 줘요. 이것을 트랜잭션 동기화(synchronization)라고 해요.

**코드: DB와 Kafka를 함께 쓰는 메서드**

```java src=TwoCommits#service
static class ReturnService {
    final JdbcTemplate jdbc; final KafkaTemplate<String, String> kafka;
    ReturnService(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka) {
        this.jdbc = jdbc; this.kafka = kafka;
    }

    @Transactional("transactionManager")               // DB 쪽 관리자를 골라요
    public void giveBack(String topic, String ride, Runnable trouble) {
        jdbc.update("UPDATE ride SET state = 'RETURNED' WHERE ride_id = ?",
                ride);
        kafka.send(topic, "A:" + ride, "E1,200");  // Kafka 트랜잭션도 따라 열려요
        trouble.run();
    }
}
```

| 실패하는 곳 | DB의 반납 | 토픽의 사건 |
|---|---|---|
| 없음 | 됨 | 1건 |
| 메서드 안에서 예외 | 안 됨 | 0건 |
| DB 커밋이 실패 | 안 됨 | 0건 |
| DB 커밋 뒤 Kafka 커밋이 실패 | **?** | **?** |

#### 실행 직전: 마지막 줄에서 스프링이 DB를 되돌려 줄까요?

#### 실행 직후: 못 되돌려요. DB는 이미 커밋했어요

![[kf-30-2_어디서_실패했나.svg]]

> [!quote]- 원본: 다섯 결말과 부른 쪽이 본 것
> ```text out=spring/TwoCommits
>                                 DB        토픽    부른 쪽이 본 것
> 정상                            RETURNED  1건     성공
> 메서드 안에서 예외              RIDING    0건     IllegalStateException
> DB 커밋이 실패                  RIDING    0건     DuplicateKeyException
> DB 커밋 뒤 Kafka 커밋이 실패    RETURNED  0건     ProducerFencedException
> 두 커밋 사이에서 죽음           RETURNED  0건     프로세스가 죽음
> ```

위의 세 줄은 좋아졌어요. 메서드의 예외와 DB 커밋 실패에서는 Kafka로 간 것도 취소돼서 [[KF-7부_DB와_Kafka_사이의_빈틈#^kf-24|24장]]의 "헛소문"이 사라졌어요. 남은 것은 **두 커밋 사이**예요.

더 까다로운 것은 넷째 줄의 "부른 쪽이 본 것"이에요. 예외가 났으니 손님은 "반납 실패"를 봤는데 DB에는 반납이 있어요. 부른 쪽이 다시 시도하면 두 번 일어나도 되는 메서드여야 해요.

> [!note]- 어떻게 Kafka 커밋만 실패하게 했나요
> DB 커밋 직전에 같은 `transactional.id`를 가진 프로듀서를 새로 켰어요. 브로커는 옛 프로듀서의 커밋을 거절해요(펜싱, [[KF-6부_한_번_처리했다는_말의_범위#^kf-22|22장]]). 실제로는 브로커가 멈추거나, 트랜잭션이 시간을 넘기거나, 서버 두 대의 이름이 겹칠 때 일어나요. 순서를 뒤집어 Kafka를 먼저 커밋하면 이번에는 DB만 실패하는 틈이 생겨요.

### 일부러 깨 봐요: 읽고, 지급하고, 다시 보내는 리스너

이번에는 리스너예요. 반납을 읽어 지급하고, "지급함" 사건을 다른 토픽에 보내요. 컨테이너가 Kafka 트랜잭션을 열고 그 안에서 DB 트랜잭션을 열어요.

**코드: 트랜잭션 두 개가 겹친 리스너**

```java src=ListenerTx#app
@EnableAutoConfiguration
static class App {
    final DataSource db; final KafkaTemplate<String, String> kafka;
    App(DataSource db, KafkaTemplate<String, String> kafka) {
        this.db = db; this.kafka = kafka;
    }

    // 1. 컨테이너가 Kafka 트랜잭션을 열고
    @KafkaListener(topics = "${topic}", groupId = "${group}")
    @Transactional("transactionManager")  // 2. 그 안에서 DB 트랜잭션을 열어요
    public void on(ConsumerRecord<String, String> r) throws Exception {
        calls.incrementAndGet();
        pay(r);
        kafka.send(out, r.key(), "지급함");  // 결과도 컨테이너의 트랜잭션에 들어가요
        trouble();
    }  // 3. DB 커밋, 4. 오프셋과 결과를 Kafka 커밋
```

```mermaid
sequenceDiagram
    participant C as 컨테이너
    participant L as 리스너(@Transactional)
    participant D as DB
    participant K as Kafka
    C->>K: Kafka 트랜잭션 시작
    C->>L: 레코드
    L->>D: 지급, 수신 기록
    L->>K: "지급함" 사건(아직 확정 전)
    L->>D: DB 커밋
    Note over D,K: 여기서 죽으면 DB만 끝남
    C->>K: 읽은 위치와 "지급함"을 함께 확정
```

읽은 위치와 결과 토픽은 **한 Kafka 트랜잭션**이라 갈라지지 않아요([[KF-6부_한_번_처리했다는_말의_범위#^kf-23|23장]]). DB만 바깥에 있어요.

**실행 결과: 어디서 실패했나에 따라 남은 것**

```text out=spring/ListenerTx lines=1-4
                                        호출    잔액    결과 토픽  저장된 위치
리스너가 예외                           2번     200     1건        1 / 끝 1
두 커밋 사이에서 죽음, 그냥 더하기      2번     400     1건        1 / 끝 1
두 커밋 사이에서 죽음, 수신 기록 있음   2번     200     1건        1 / 끝 1
```

- 리스너가 예외를 던지면 셋 다 없던 일이 되고 다시 와요. 결과는 정확히 한 번이에요.
- 두 커밋 사이에서 죽으면 DB는 끝났는데 위치는 그대로라 **다시 와요.** 잔액을 그냥 더하는 코드는 400점을 줬고, 수신 기록이 있는 코드는 200점을 지켰어요.

공식 문서도 같은 말을 해요. Kafka 커밋이 실패하면 레코드가 다시 오니 DB의 변경은 두 번 해도 되는 것이어야 한다고요.

### 고치고 다시 재요: 막힌 프로듀서와 건너뛴 두 건

세 건을 받았는데 첫 건의 Kafka 커밋이 펜싱으로 막혔어요. 나머지 두 건은 어떻게 됐을까요?

![[kf-30-3_막힌_프로듀서.svg]]

**실행 결과: 기본 설정과 멈췄다 다시 켜는 설정**

```text out=spring/ListenerTx lines=5-6
Kafka 커밋이 막힘(펜싱), 반납 3건       1번     200     0건        null / 끝 3
펜싱 때 멈추고 다시 켜게 함, 반납 3건   4번     600     3건        3 / 끝 3
```

기본 설정에서는 **한 번만 불리고 끝났어요.** 저장된 위치도 없어요. 컨테이너는 살아서 계속 poll하지만, 읽는 자리는 이미 세 건을 지나갔어요. 다시 켜거나 재할당이 일어날 때까지 두 건은 안 와요. 스프링은 펜싱이 보통 재할당 때문이라고 보고(그러면 다른 서버가 이어받아요) 자리를 되돌리지 않거든요.

**코드: 막히면 멈추고 저장된 위치부터 다시 켜기**

```java src=ListenerTx#restart
static class Restarting extends App {
    Restarting(DataSource db, KafkaTemplate<String, String> kafka) {
        super(db, kafka);
    }

    @Bean ContainerCustomizer<Object, Object,
            ConcurrentMessageListenerContainer<Object, Object>>
            stopWhenFenced() {
        return c -> c.getContainerProperties().setStopContainerWhenFenced(true);
    }
    @EventListener void stopped(ConsumerStoppedEvent e) {
        if (e.getReason() == ConsumerStoppedEvent.Reason.FENCED)
            e.getSource(MessageListenerContainer.class).start();
    }
}
```

이번에는 네 번 불리고(첫 건은 REPLAY) 세 건 모두 지급되고, 결과도 세 건이에요.

막히는 가장 흔한 까닭 하나는 **서버 두 대가 같은 이름을 쓰는 것**이에요.

**실행 결과: 두 서버가 번갈아 20번 보냈을 때**

```text out=spring/SamePrefix
서버 두 대가 같은 이름    {InvalidProducerEpochException=1, 성공=19}
  토픽에 확정된 것 19건
서버마다 다른 이름        {성공=20}
  토픽에 확정된 것 20건
```

`transaction-id-prefix`는 서버마다 달라야 해요. 앱 인스턴스 번호나 호스트 이름을 넣어요. yml에 고정된 글자를 적고 서버를 두 대로 늘리면 서로를 막아요.

**남는 위험**: 컨테이너가 스스로 멈추고 켜지는 동안 처리가 비어요. 되풀이되면 원인(이름 겹침, 너무 긴 처리)을 고쳐야 해요. 멈춤 사건(`ConsumerStoppedEvent`)은 알림에 넣어요.

### 커밋한 뒤에 보내면 되지 않나요

`@TransactionalEventListener(AFTER_COMMIT)`은 DB 커밋이 끝난 뒤에만 불려요. 헛소문은 확실히 막아요. 편지함과 같은 고장으로 견줬어요. 이번에는 코틀린이에요.

**코드: 커밋 뒤에 보내기(코틀린)**

```kotlin src=AfterCommit#after
open class ReturnAndNotify(
    private val jdbc: JdbcTemplate,
    private val events: ApplicationEventPublisher,
) : ReturnRides {
    @Transactional
    override fun giveBack(ride: String, trouble: () -> Unit) {
        jdbc.update("UPDATE ride SET state = 'RETURNED' WHERE ride_id = ?", ride)
        events.publishEvent(Returned(ride))
        trouble()
    }
}

open class SendAfterCommit(
    private val kafka: KafkaTemplate<String, String>,
    @param:Value("\${topic}") private val topic: String,
) {
    // DB 커밋이 끝난 뒤에만 불려요
    @TransactionalEventListener(phase = AFTER_COMMIT)
    open fun on(e: Returned) {
        kafka.send(topic, "A:${e.ride}", "E-${e.ride},200").get()
    }
}
```

**코드: 편지함에 넣고 릴레이가 보내기(코틀린)**

```kotlin src=AfterCommit#outbox
open class ReturnWithOutbox(
    private val jdbc: JdbcTemplate,
    @param:Value("\${topic}") private val topic: String,
) : ReturnRides {
    @Transactional
    override fun giveBack(ride: String, trouble: () -> Unit) {
        jdbc.update("UPDATE ride SET state = 'RETURNED' WHERE ride_id = ?", ride)
        jdbc.update(
            """INSERT INTO outbox(event_id, topic, record_key, body)
               VALUES (?, ?, ?, ?)""",
            "E-$ride", topic, "A:$ride", "E-$ride,200",
        )
        trouble()
    }
}

open class Relay(
    private val jdbc: JdbcTemplate,
    private val kafka: KafkaTemplate<String, String>,
) {
    @Scheduled(fixedDelay = 200)
    @Transactional  // 고른 줄을 잡고 있는 동안만
    open fun carry() {
        val letters = jdbc.queryForList(
            """SELECT seq, topic, record_key, body FROM outbox
               WHERE sent_at IS NULL ORDER BY seq LIMIT 100
               FOR UPDATE SKIP LOCKED""",
        )
        for (l in letters) {
            fun text(name: String) = l[name] as String
            kafka.send(text("topic"), text("record_key"), text("body")).get()
            jdbc.update(
                "UPDATE outbox SET sent_at = now() WHERE seq = ?", l["seq"])
        }
    }
}
```

![[kf-30-4_커밋_뒤와_편지함.svg]]

**실행 결과: 브로커가 거절했을 때와 커밋 뒤에 죽었을 때**

```text out=spring/AfterCommitKt
[커밋 뒤에 보내기]
  R1 정상                         부른 쪽이 본 것: 성공
  R2 메서드 안에서 예외           부른 쪽이 본 것: IllegalStateException
  R3 브로커가 받지 않음           부른 쪽이 본 것: 성공
  R4 DB 커밋 바로 뒤에 죽음       프로세스가 죽음
  DB에서 반납됨 [R1, R3, R4]
  토픽에 있음   [R1]   빠진 것 [R3, R4]

[보낼 편지함]
  R1 정상                         부른 쪽이 본 것: 성공
  R2 메서드 안에서 예외           부른 쪽이 본 것: IllegalStateException
  R3 브로커가 받지 않음           부른 쪽이 본 것: 성공
  R4 DB 커밋 바로 뒤에 죽음       프로세스가 죽음
  DB에서 반납됨 [R1, R3, R4]
  토픽에 있음   [R1, R3, R4]   빠진 것 []
```

R3이 무서운 줄이에요. 커밋 뒤에 부른 리스너에서 예외가 났는데 **부른 쪽은 "성공"을 봤어요.** DB는 이미 커밋했으니 되돌릴 수도, 실패라고 할 수도 없어서 스프링이 로그만 남기고 넘어가요. R4는 보내기 전에 죽어서 빠졌어요. 편지함은 둘 다 나중에 보냈어요.

### 무엇을 고를까요

| 업무 | 설계 | 남는 것 |
|---|---|---|
| Kafka에서 읽어 Kafka로만 쓰기 | 컨테이너의 Kafka 트랜잭션 | 없음. 읽는 쪽은 확정된 것만 읽기 |
| Kafka에서 읽어 DB에 쓰기 | DB 트랜잭션 + 수신 기록 | 다시 오면 REPLAY |
| Kafka에서 읽어 DB에 쓰고 Kafka로도 보내기 | 위 둘을 겹치거나, 결과를 **편지함**에 | 겹치면 수신 기록이 꼭 필요해요 |
| 요청을 받아 DB를 바꾸고 알리기 | **편지함** | 두 번 갈 수 있음 |
| 빠져도 되는 알림(화면 새로 고침) | `AFTER_COMMIT` | 가끔 빠짐 |

리스너에서 결과를 편지함에 넣으면 트랜잭션은 DB 하나로 충분해요. Kafka 트랜잭션도, 이름 관리도, 펜싱도 없어요. 받는 곳이 여러 언어라면 이쪽이 단순해요.

> [!note]- 버전 차이: ChainedKafkaTransactionManager
> 두 관리자를 묶어 주던 `ChainedKafkaTransactionManager`는 2.7부터 쓰지 말라고 되어 있어요(4.1.3에도 클래스는 남아 있어요). 이것도 차례로 커밋할 뿐 하나로 만들지는 못했어요. 지금 권하는 모양이 위의 리스너처럼 컨테이너에는 Kafka 관리자, 메서드에는 DB 관리자를 두는 거예요.
>
> 또 하나, `@RetryableTopic`(실패한 것을 다른 토픽으로 옮겨 다시 하기)은 컨테이너의 Kafka 트랜잭션과 함께 쓸 수 없어요. [[KF-9부_실패한_레코드를_다루다#^kf-32|32장]]에서 골라요.

### 스스로 확인하기

**핵심 세 문장**

1. `transaction-id-prefix`를 넣으면 이름 없는 `@Transactional`이 Kafka 트랜잭션이 될 수 있어요. 열린 것을 확인해요.
2. DB와 Kafka의 커밋은 두 번이에요. 사이에서 실패하면 하나만 남아요.
3. 컨테이너 트랜잭션도 DB 쪽은 두 번 될 수 있어요. 수신 기록이 있어야 해요.

**직접 바꿔 볼 과제**: `ListenerTx`에서 `"지급함"`을 Kafka로 바로 보내지 않고 편지함에 넣으면, 두 커밋 사이에서 죽었을 때 결과 토픽에는 몇 건이 갈까요? [[KF_연습문제#^ex-30|연습문제 30]] · [[KF_연습문제_해설#^sol-30|해설 30]]

**면접 질문**: "`@Transactional` 메서드 안에서 `KafkaTemplate.send()`를 부르면 원자적으로 처리됩니까?" [[KF_면접_질문#^iv-30|면접 질문 30]]

- 꼬리 질문: `AFTER_COMMIT`에서 보내면 해결됩니까?

**다음 장으로 넘어갈 기준**: 내 앱에서 `@Transactional`이 연 트랜잭션이 무엇인지 확인하는 방법을 말할 수 있으면 돼요. 그런데 이 장의 사고들은 단위 테스트로 잡혔을까요?

### 출처

- 트랜잭션 동기화의 커밋 순서, 이름은 인스턴스마다 달라야 한다는 규칙, `ChainedKafkaTransactionManager`: [Spring Kafka, Transactions](https://docs.spring.io/spring-kafka/reference/kafka/transactions.html)
- Kafka 커밋이 실패하면 다시 오니 DB 변경은 멱등이어야 한다는 설명: [Spring Kafka, Tips](https://docs.spring.io/spring-kafka/reference/tips.html)의 Examples of Kafka Transactions with Other Transaction Managers
- 펜싱 때 자리를 되돌리지 않는 까닭과 `stopContainerWhenFenced`: [Spring Kafka, Handling Exceptions](https://docs.spring.io/spring-kafka/reference/kafka/annotation-error-handling.html)의 After-rollback Processor
- DB 관리자가 물러나는 조건: 소스 `DataSourceTransactionManagerAutoConfiguration`(Spring Boot v4.1.3)
- 직접 실행: `spring/WhichManager`, `spring/TwoCommits`(시나리오 [[KF_검증_기록과_참고자료#^d06|D06]]의 커밋 순서를 스프링에서), `spring/ListenerTx`, `spring/SamePrefix`, `spring/AfterCommitKt`. **증거의 수준**: 토픽은 확정된 것만 읽기로 셌고, 두 커밋 사이의 죽음은 진짜로 프로세스를 끝냈어요. 확인한 날 2026-12-24.

---

## 31장. 테스트가 통과하면 운영에서도 같을까? ^kf-31

### 먼저 답부터

**그 테스트가 본 것만 같아요. 버그 다섯 개를 심고 여섯 가지 시험을 돌렸더니, 다섯 개를 모두 잡은 시험은 하나도 없었어요.**

![[kf-31-1_누가_잡나.svg]]

- 빠른 시험일수록 **본 척하는 것**이 많아요. 무엇을 흉내 냈는지 알아야 해요.
- 진짜 브로커를 켜도 **설정이 운영과 다르면** 못 잡아요.
- "두 일 사이에서 죽기"는 프로세스를 진짜로 죽여야 보여요.

### 어떤 일이 있었나요

> 테스트는 412개가 모두 초록색이었어요. 배포하고 5분 뒤, 받는 쪽이 `Size of data received by IntegerDeserializer is not 4`라는 오류를 쏟아 냈어요. 보내는 쪽을 고친 사람은 점수를 `int`에서 `long`으로 바꿨을 뿐이에요. 테스트는 왜 가만히 있었을까요?

이 장을 마치면 버그 종류를 보고 어떤 시험이 필요한지 고르고, 코틀린에서 결과 기다리기와 널과 취소를 틀리지 않게 쓸 수 있어요.

### 입력과 기대값: 심어 둔 버그 다섯 개

반납을 받아 점수를 보내는 작은 코드에 스위치 다섯 개를 달았어요.

| 버그 | 틀린 것 |
|---|---|
| 계산 실수 | 세 시간 정각을 "넘었다"고 봄 |
| 변환기 어긋남 | 보내는 쪽은 8바이트(long), 읽는 쪽은 4바이트(int) |
| 파티션 수 다름 | 합치려는 두 토픽이 3개와 2개 |
| 토픽 안 만듦 | 배포 목록에서 결과 토픽이 빠짐 |
| 저장 먼저 | 지급하기 전에 위치를 저장 |

**코드: 두 번째와 다섯 번째 버그**

```java src=Granting#serde
/** 2. 보내는 쪽과 읽는 쪽의 변환기 */
static Class<?> writes() {
    return bug("변환기") ? LongSerializer.class : IntegerSerializer.class;
}
static Class<?> reads() { return IntegerDeserializer.class; }

static ProducerRecord<String, Number> grant(String ride, long minutes) {
    int points = points(minutes);
    return new ProducerRecord<>("granted", ride,
            bug("변환기") ? (Number) (long) points : (Number) points);
}
```

```java src=Granting#order
/** 5. 지급과 위치 저장의 순서 */
static void handle(KafkaConsumer<String, String> c, String ride, Ledger ledger)
        throws Exception {
    if (bug("저장 먼저")) {
        c.commitSync();
        stopHere();
        ledger.pay(ride, "app");
    } else {
        ledger.pay(ride, "app");
        stopHere();
        c.commitSync();
    }
}
```

시험은 여섯 가지예요. **단위**는 코드만, **Topology**는 `TopologyTestDriver`(브로커 없이 스트림의 계산을 돌리는 도구), **내장**은 테스트 프로세스 안에서 켠 브로커(Embedded Kafka), **컨테이너**는 도커로 켠 브로커(Testcontainers), **실습**은 우리가 쓰던 브로커, **죽이기**는 프로세스를 끝냈다 켜는 시험이에요. 내장, 컨테이너, 실습은 **똑같은 시험 코드**를 돌려요. 붙는 브로커만 달라요.

#### 실행 직전: 컨테이너 시험은 몇 개를 잡을까요?

#### 실행 직후: 두 개예요

첫 그림이 그 결과예요. 컨테이너 시험은 변환기와 파티션 수만 잡았어요.

> [!quote]- 원본: 버그마다 어느 시험이 왜 실패했나
> ```text out=spring/WhoCatches
> 켠 버그       단위       Topology   내장       컨테이너   실습       죽이기     
> 없음          통과       통과       통과       통과       통과       통과       
> 계산          잡음       통과       통과       통과       통과       통과       
>     단위       expected: <200> but was: <0>
> 변환기        통과       통과       잡음       잡음       잡음       통과       
>     내장       SerializationException
>                Size of data received by IntegerDeserializer is not 4
>     컨테이너   SerializationException
>                Size of data received by IntegerDeserializer is not 4
>     실습       SerializationException
>                Size of data received by IntegerDeserializer is not 4
> 파티션 수     통과       통과       잡음       잡음       잡음       통과       
>     내장       이름이 붙어 나온 반납 ==> expected: <12> but was: <4>
>     컨테이너   이름이 붙어 나온 반납 ==> expected: <12> but was: <4>
>     실습       이름이 붙어 나온 반납 ==> expected: <12> but was: <4>
> 빠진 토픽     통과       통과       통과       통과       잡음       통과       
>     실습       UnknownTopicOrPartitionException
>                This server does not host this topic-partition.
> 저장 먼저     통과       통과       통과       통과       통과       잡음       
>     죽이기     expected: <1> but was: <0>
> ```

### 시험마다 무엇을 진짜로 돌리나요

**코드: 단위 시험. MockProducer는 보내려던 객체를 목록에 담아 둬요**

```java src=UnitTest#unit
@Test void 세_시간_정각까지_200점() {
    assertEquals(200, Granting.points(180));
    assertEquals(0, Granting.points(181));
}

@Test void 지급_사건을_보낸다() {
    var producer = new MockProducer<String, Number>(true, null,
            // 바이트로 바꾸지 않아요
            new StringSerializer(), (topic, n) -> new byte[0]);
    producer.send(Granting.grant("A:R1", 30));
    var sent = producer.history().get(0);
    assertEquals("granted", sent.topic());
    assertEquals(200, sent.value().intValue());
}
```

`MockProducer`에 담긴 것은 바이트가 아니라 **객체**예요. 변환기가 어긋나도 200은 200이라 통과했어요. 처음 사고의 답이에요. 대신 1초도 안 걸리고, 경계값(180분과 181분)을 잔뜩 확인하기에는 가장 좋아요.

**코드: TopologyTestDriver. 파티션이 하나뿐인 세상**

```java src=TopologyTest#topology
@Test void 반납에_손님_이름을_붙인다() {
    var config = new Properties();
    config.put("application.id", "test");
    config.put("bootstrap.servers", "none:0");                  // 붙지 않아요
    config.put("default.key.serde", Serdes.StringSerde.class);
    config.put("default.value.serde", Serdes.StringSerde.class);
    try (var driver = new TopologyTestDriver(Granting.join(), config)) {
        var s = new StringSerializer(); var d = new StringDeserializer();
        driver.createInputTopic("riders", s, s).pipeInput("U1", "민지");
        driver.createInputTopic("returns", s, s).pipeInput("U1", "R1");
        var out = driver.createOutputTopic("named", d, d);
        assertEquals("R1 민지", out.readValue());
    }
}
```

손님과 반납을 합치는(join) 스트림은 두 토픽에서 **같은 열쇠가 같은 번호의 파티션**에 있어야 짝을 만나요. 이 도구에는 파티션이 하나뿐이라 늘 만나요.

진짜 브로커에서는 12건 중 **4건만** 나왔어요. 오류는 없었어요.

> [!warning] 두 토픽의 파티션 수가 다른데 Streams가 왜 말이 없었을까요
> 파티션 수를 맞춰 보는 검사가 있긴 해요. 그런데 4.2.2의 소스를 보면, 중간에 **다시 나누는 토픽**(repartition topic)이 하나도 없는 토폴로지에서는 이 검사를 건너뛰어요(`Skipping the repartition topic validation`). 그래서 바로 합치는 단순한 코드일수록 조용히 틀려요. [[KF-10부_사건에서_상태와_통계를_만들다#^kf-36|36장]]에서 다시 다뤄요.

**코드: 내장 브로커와 컨테이너 브로커**

```java src=EmbeddedTest#embedded
static final EmbeddedKafkaKraftBroker broker =
        new EmbeddedKafkaKraftBroker(1, 1);
static {                                       // 한 번 켜서 모든 시험이 함께 써요
    if (Boolean.getBoolean("strict"))  // 운영과 같게: 토픽을 저절로 만들지 않기
        broker.brokerProperty("auto.create.topics.enable", "false");
    broker.brokerProperty("group.initial.rebalance.delay.ms", "0");
    broker.afterPropertiesSet();
}
@Override String bs() { return broker.getBrokersAsString(); }
```

```java src=ContainerTest#container
static final KafkaContainer broker = new KafkaContainer("apache/kafka:4.2.2")
        .withEnv("KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS", "0");
static { broker.start(); }                     // 한 번 켜서 모든 시험이 함께 써요
@Override String bs() { return broker.getBootstrapServers(); }
```

둘은 바이트로 바꾸기, 그룹, 커밋을 진짜로 해요. 그래서 변환기와 파티션 수를 잡았어요. 그런데 **토픽을 안 만든 것**은 못 잡았어요. 두 브로커 모두 없는 토픽에 보내면 저절로 만들어 주거든요(`auto.create.topics.enable`의 기본값 true). 운영에서는 대개 끄죠.

### 일부러 깨 봐요: 버그를 켜고 모두 초록색으로 만들어요

위의 표에서 "저장 먼저" 줄을 다시 봐요. 브로커에 붙는 시험 셋이 모두 통과했어요. 지급도 1건, 저장된 위치도 1이었으니까요. **끝까지 살아 있는 프로세스에서는 순서가 틀려도 결과가 같아요.**

**코드: 두 일 사이에서 끝냈다가 다시 켜는 시험**

```java src=KillTest#kill
@Test void 사이에서_죽어도_한_번_지급된다() throws Exception {
    String topic = topic("kill", 1), group = group("kill");
    try (var p = producer(); var ledger = new Ledger(true)) {
        send(p, topic, 0, "A:R1", "E1");
        for (boolean halt : List.of(true, false))
            child(halt, topic, group, ledger.file.toString()).waitFor();
        assertEquals(1, ledger.rows().size());
    }
}
```

이 시험만 0건을 봤어요. [[KF-6부_한_번_처리했다는_말의_범위#^kf-20|20장]]에서 손으로 하던 일을 시험으로 옮긴 것이에요.

### 고치고 다시 재요: 시험용 브로커를 운영과 맞춰요

내장 브로커에 `auto.create.topics.enable=false`를 넣고 토픽 버그를 다시 켰어요.

**실행 결과: 설정 한 줄을 맞춘 뒤**

```text out=spring/WhoCatches-strict
켠 버그       내장       
없음          통과       
빠진 토픽     잡음       
    내장       UnknownTopicOrPartitionException
               This server does not host this topic-partition.
```

이제 잡아요. 시험이 부족했던 게 아니라 **시험하는 환경이 운영과 달랐던** 거예요. 맞출 것의 목록은 토픽 저절로 만들기, 파티션 수, 브로커 버전, `max.message.bytes`, 권한이에요.

**남는 위험**: 브로커 한 대로는 복제와 리더 교체([[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-41|41장]]), 진짜 트래픽의 밀림([[KF-12부_지연과_비용과_접근_권한과_복구#^kf-44|44장]]), 권한과 망([[KF-12부_지연과_비용과_접근_권한과_복구#^kf-46|46장]])을 못 봐요. 이것은 시험이 아니라 연습용 환경과 운영의 지표로 확인해요.

### Boot 앱을 통째로 시험해요

**코드: 28장의 앱을 컨테이너 브로커에 붙이기**

```java src=BootAppTest#test
@SpringBootTest(classes = FirstApp.class)
@Testcontainers
class BootAppTest {
    @Container @ServiceConnection            // yml의 주소 대신 이 브로커를 써요
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.2.2");

    @Autowired FirstApp app;

    @Test void 보낸_반납을_리스너가_받는다() throws Exception {
        app.template.send(FirstApp.TOPIC, "A:R1", "E1,200").get(20, SECONDS);
        var got = FirstApp.got.get(20, SECONDS);      // 정한 시간까지만 기다려요
        assertTrue(got.startsWith("A:R1|E1,200"), got);
    }
}
```

**실행 결과: 앱을 켜고, 보내고, 받기까지**

```text out=spring/BootAppTest
BootAppTest > 보낸_반납을_리스너가_받는다() PASSED
BUILD SUCCESSFUL
```

`@ServiceConnection`이 컨테이너의 주소를 `spring.kafka.bootstrap-servers` 자리에 넣어 줘요. 기다릴 때는 `Thread.sleep(3000)` 대신 **정한 시간 안에 조건이 맞을 때까지** 기다려요. 고정된 잠은 느린 날에 실패하고 빠른 날에 시간을 버려요. 아무것도 **안 온다**는 것을 확인할 때는 "표시용 레코드를 하나 더 보내고, 그것이 올 때까지 앞에 온 것이 없었다"로 바꾸면 기다리는 시간이 정해져요.

기다리는 법과 재시작 시험은 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-30|테스트 교재 30장]]과 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]]이 더 넓게 다뤄요.

> [!note]- 더 깊이: 가끔만 실패하던 이 장의 시험
> 버그 표를 처음부터 다시 돌리던 날, 컨테이너의 합치기 시험이 12건 가운데 3건만 받았어요. 까닭은 시험 데이터에 있었어요. 합칠 순서를 정하려고 레코드의 시각을 1과 2로 적어 뒀거든요. 브로커에게 1은 **1970년**이에요. 보관 기간 7일이 한참 지났으니, 첫 정리가 돌 때 지워요. 첫 정리는 브로커를 켜고 30초 뒤, 그다음은 5분마다예요(`log.retention.check.interval.ms`). 시험이 마침 그 순간에 걸린 날만 실패한 거예요.
>
> **실행 결과: 시각만 다른 열두 건씩**
>
> ```text out=spring/OldClock
> 보낸 직후          시각이 1인 것 12건, 지금인 것 12건
> 정리가 돈 뒤        시각이 1인 것 0건, 지금인 것 12건
> ```
>
> **코드: 고친 시험 데이터. 순서는 1ms 차이로 정해요**
>
> ```java src=BrokerTest#now
> // 1970년의 시각을 적으면 보관 기간이 지난 것으로 보고 지워요
> long now = System.currentTimeMillis();
> for (int i = 1; i <= 12; i++) {              // 손님 열두 명, 반납 열두 건
>     p.send(new ProducerRecord<>("riders", null, now, "U" + i, "손님" + i));
>     p.send(new ProducerRecord<>("returns", null, now + 1, "U" + i, "R" + i));
> }
> ```
>
> 시각을 고친 뒤에도 드물게 12건 가운데 7건이나 11건만 왔어요. 이번 까닭은 **토픽을 만들자마자 보낸 것**이었어요. 리더가 파티션을 아직 여는 틈에 앞 묶음이 거절되고 뒤 묶음이 먼저 들어가면, 앞 묶음은 기본 2분 동안 거절되다 사라져요([[KF-3부_보내는_쪽의_성공_조건#^kf-11|11장]]에서 서른 번씩 재 본 일이에요). `flush()`는 이 실패를 예외로 알리지 않으니, 시험에는 "덜 왔다"로만 보였어요. 그래서 준비 단계가 토픽을 만든 뒤 리더의 답까지 듣고 끝나게 했어요.
>
> **코드: 고친 준비 단계. 파티션마다 리더가 끝 번호를 답할 때까지 기다려요**
>
> ```java src=BrokerTest#ready
> admin.createTopics(Granting.topics()).all().get();
> var ends = new HashMap<TopicPartition, OffsetSpec>();
> for (var topic : Granting.topics())
>     for (int i = 0; i < topic.numPartitions(); i++)
>         ends.put(new TopicPartition(topic.name(), i), OffsetSpec.latest());
> await(20, "파티션마다 리더의 답", () -> {
>     try { admin.listOffsets(ends).all().get(); return true; }
>     catch (ExecutionException notYet) { return false; }
> });
> ```
>
> 가끔 실패하는 시험을 "다시 돌리니 되네요"로 넘기면 이런 까닭을 못 찾아요. 시각은 보관([[KF-2부_저장된_로그를_직접_읽다#^kf-06|06장]])과 창([[KF-10부_사건에서_상태와_통계를_만들다#^kf-37|37장]])에 모두 쓰이니, 시험에서도 지금에 가까운 값을 적어요.

### 자바와 코틀린: 결과를 기다리는 방법

브로커가 거절할 레코드를 보내고 세 가지로 기다렸어요.

**코드: get, join, await**

```kotlin src=WaitForSend#wait
val waits: List<Pair<String, suspend () -> Unit>> = listOf(
    "자바   future.get()" to { send().get() },
    "자바   future.join()" to { send().join() },
    "코틀린 future.await()" to { send().await() },
)
runBlocking {
    for ((how, wait) in waits)
        try { wait() } catch (e: Exception) {
            say("%s%s  원인 %s", wide(how, 26), wide(e.javaClass.simpleName, 26),
                e.cause?.javaClass?.simpleName)
        }
}
```

**실행 결과: 같은 실패, 다른 예외**

```text out=spring/WaitForSendKt
자바   future.get()       ExecutionException          원인 KafkaProducerException
자바   future.join()      CompletionException         원인 KafkaProducerException
코틀린 future.await()     KafkaProducerException      원인 RecordTooLargeException
```

`get()`과 `join()`은 원인을 한 겹 싸서 던져요. 코루틴의 `await()`는 벗겨서 던져요. 자바에서 코틀린으로 옮기면서 `catch (e: ExecutionException)`을 그대로 두면 **아무것도 안 잡혀요.**

코루틴에서는 기다리기를 취소할 수 있어요. 그러면 보내기도 취소될까요?

**코드: 0.05초만 기다리고 포기하기**

```kotlin src=Cancelled#cancel
try {
    withTimeout(50) {                              // 0.05초만 기다리고 포기해요
        kafka.send(topic, "A:R1", "E1,200").await()
    }
} catch (e: TimeoutCancellationException) {
    say("기다리기를 포기함: %s", e.javaClass.simpleName)
}
```

![[kf-31-2_기다리기만_취소.svg]]

**실행 결과: 포기한 뒤 토픽을 들여다보면**

```text out=spring/CancelledKt
기다리기를 포기함: TimeoutCancellationException
그때 토픽에 있는 것 0건
1초 뒤 토픽에 있는 것 1건
runCatching이 삼킴    취소한 뒤 더 돈 횟수 5
취소는 다시 던짐      취소한 뒤 더 돈 횟수 0
```

시간 초과는 "실패"가 아니라 **"모름"이라는 뜻이에요.** 자바의 `get(시간)`도 똑같아요([[KF-3부_보내는_쪽의_성공_조건#^kf-11|11장]]). 다시 보낼 때는 같은 사건 ID로 보내요.

아래 두 줄은 또 다른 함정이에요. `runCatching`은 취소 신호(`CancellationException`)까지 삼켜서, 멈추라는데 다섯 바퀴를 더 돌았어요. 앱을 끌 때 리스너가 안 멈추는 까닭이 돼요. `suspend` 안에서는 취소를 **다시 던지거나** `try`로 필요한 예외만 잡아요.

### 널과 suspend 리스너

삭제 표시(tombstone)는 값이 없는 레코드예요([[KF-2부_저장된_로그를_직접_읽다#^kf-07|7장]]). 코틀린의 타입에 `?`를 안 적으면 어떻게 될까요?

**코드: 같은 레코드를 받는 다섯 가지 모양**

```kotlin src=NullValue#listeners
@KafkaListener(id = "record", topics = ["\${topic}"])
fun record(r: ConsumerRecord<String, String>) =
    ok("ConsumerRecord<String, String>", r.value().length)      // 컴파일은 돼요

@KafkaListener(id = "record-null", topics = ["\${topic}"])
fun recordNull(r: ConsumerRecord<String, String?>) =
    ok("ConsumerRecord<String, String?>", r.value()?.length ?: 0)

@KafkaListener(id = "value", topics = ["\${topic}"])
fun value(v: String) = ok("String", v.length)

@KafkaListener(id = "value-null", topics = ["\${topic}"])
fun valueNull(v: String?) = ok("String?", v?.length ?: 0)

@KafkaListener(id = "value-optional", topics = ["\${topic}"])
fun valueOptional(@Payload(required = false) v: String?) =
    ok("@Payload(required=false) String?", v?.length ?: 0)
```

**실행 결과: 값이 없는 레코드가 왔을 때**

```text out=spring/NullValueKt
ConsumerRecord<String, String>    실패  NullPointerException
ConsumerRecord<String, String?>   받음, 길이 0
String                            실패  MethodArgumentNotValidException
String?                           실패  MethodArgumentNotValidException
@Payload(required=false) String?  받음, 길이 0
```

- 첫 줄은 **컴파일이 됐는데** 실행 중에 `NullPointerException`이에요. 자바에서 온 `value()`는 코틀린이 널인지 모르는 타입이라 막아 주지 않아요. `ConsumerRecord<String, String?>`라고 내가 적어야 해요.
- 넷째 줄이 뜻밖이에요. `String?`이라고 적었는데도 실패했어요. 스프링은 `@Payload(required = false)`가 있어야 "없어도 되는 값"으로 봐요.

삭제 표시 한 건에 리스너가 되풀이해 실패하면 그 파티션이 멈춰요([[KF-9부_실패한_레코드를_다루다#^kf-32|32장]]). 압축 토픽을 읽는 리스너는 널을 꼭 시험해요.

`suspend` 리스너는 [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-29|29장]]의 `CompletableFuture`와 같은 규칙이에요.

![[kf-31-3_suspend의_순서.svg]]

**실행 결과: 같은 대여의 사건 셋이 끝난 순서**

```text out=spring/SuspendOrderKt
fun on(v)           끝난 순서 [E1, E2, E3], 하나 끝났을 때 저장된 위치 없음, 마지막 3
suspend fun on(v)   끝난 순서 [E3, E2, E1], 하나 끝났을 때 저장된 위치 없음, 마지막 3
```

문법은 순서대로 읽히는데 실제로는 셋이 함께 돌았어요. 같은 대여의 "반납"과 "반납 취소"라면 뒤집혀요. 위치는 E1이 끝난 뒤에야 저장돼서 **빠지지는 않아요.** 순서가 필요하면 보통 함수로 받아요.

### 무엇을 고를까요

| 알고 싶은 것 | 시험 | 못 보는 것 |
|---|---|---|
| 계산과 경계값, 분기 | 단위 | 바이트, 브로커 |
| 스트림의 계산과 시간([[KF-10부_사건에서_상태와_통계를_만들다\|10부]]) | `TopologyTestDriver` | 파티션, 되살리기 |
| 변환기, 그룹, 커밋, 재시도 설정 | 컨테이너(운영과 같은 버전) | 복제, 진짜 부하 |
| 도커를 쓸 수 없는 CI | 내장 | 위와 같음 + 브로커 버전을 따로 못 고름 |
| 두 일 사이의 사고 | 죽이기 | 드문 순간은 여전히 놓쳐요 |
| 토픽, 권한, 용량 | 연습용 환경 + 배포 뒤 확인 | 되풀이하기 어려운 드문 순간 |

아래로 갈수록 느리고 적게 둬요. 단위 시험 수백 개, 브로커 시험 수십 개, 죽이기는 **돈이 오가는 길**에 몇 개면 돼요.

> [!note]- 버전 차이와 내장 브로커의 버전
> Kafka 4.0부터 ZooKeeper 방식이 없어져서 Spring Kafka 4의 내장 브로커는 `EmbeddedKafkaKraftBroker` 하나뿐이에요. 이 브로커의 버전은 테스트에 들어 있는 `kafka-clients` 쪽 JAR의 버전을 따라가요. 돌려 보니 저장소를 아직 나오지 않은 메타데이터 버전(4.3-IV0)으로 준비했어요. 시험용 기능까지 켜진 상태라는 뜻이라, 운영과 **같은 버전**인지 보려면 컨테이너가 맞아요. Testcontainers 2에서는 `org.testcontainers.kafka.KafkaContainer`가 `apache/kafka` 이미지를 받아요.

### 스스로 확인하기

**핵심 세 문장**

1. 시험의 결과는 그 시험이 진짜로 돌린 것에만 해당해요.
2. 진짜 브로커라도 설정이 다르면 다른 시험이에요.
3. 기다리기를 멈춘 것과 보내기를 멈춘 것은 달라요.

**직접 바꿔 볼 과제**: `UnitTest`의 `MockProducer`에 진짜 변환기를 넣으면 "변환기 어긋남"을 단위 시험에서 잡을 수 있을까요? [[KF_연습문제#^ex-31|연습문제 31]] · [[KF_연습문제_해설#^sol-31|해설 31]]

**면접 질문**: "Kafka를 쓰는 코드를 어떻게 테스트합니까?" [[KF_면접_질문#^iv-31|면접 질문 31]]

- 꼬리 질문: Embedded Kafka와 Testcontainers의 차이는 무엇입니까?

**다음 장으로 넘어갈 기준**: 내 프로젝트의 Kafka 시험이 위 표의 어디를 못 보는지 하나 말할 수 있으면 돼요. 이제 통과한 코드도 실패하는 날이 와요. 한 건이 계속 실패하면 어디까지 멈출까요?

### 출처

- 시험 도구와 내장 브로커: [Spring Kafka, Testing Applications](https://docs.spring.io/spring-kafka/reference/testing.html), [Spring Boot 4.1, Testcontainers](https://docs.spring.io/spring-boot/4.1/reference/testing/testcontainers.html)
- `TopologyTestDriver`: [Kafka 4.2, Testing a Streams Application](https://kafka.apache.org/42/streams/developer-guide/testing/)
- 파티션 수 검사를 건너뛰는 조건: 소스 `RepartitionTopics.setup`(Kafka 4.2.2)
- 코루틴의 취소와 `CancellationException`: [Kotlin, Cancellation and timeouts](https://kotlinlang.org/docs/cancellation-and-timeouts.html)
- 직접 실행: `spring/WhoCatches`, `spring/WhoCatches-strict`, `spring/BootAppTest`, `spring/OldClock`, `spring/WaitForSendKt`, `spring/CancelledKt`, `spring/NullValueKt`, `spring/SuspendOrderKt`. **증거의 수준**: 버그마다 시험 여섯 묶음을 실제로 돌린 결과예요. 시험을 더 쓰면 표의 칸은 바뀔 수 있어요. 확인한 날 2026-12-24.
