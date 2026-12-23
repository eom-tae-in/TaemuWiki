---
id: "10-11"
title: "Spring Data Redis"
part: "10 Spring Data"
track: "데이터"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Framework 7.1 · Spring Boot 4.2 · Spring Data 2026.1 (예제는 Boot 4.2.1 · Spring Data Redis 4.2.1 · Lettuce 7.8 · Jedis 8.0 · Redisson 4.9 · Redis 서버 7.0.15 · JDK 21에서 실행 확인)"
tags: [spring, spring/data]
---

# 10-11. Spring Data Redis

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 캐시·세션·랭킹·분산 락에 Redis를 어떻게 쓸까?
>
> 이 장을 마치면,
> - 상황에 맞는 **자료구조**(문자열, 해시, 정렬된 집합, 스트림 등)를 고를 수 있어요
> - `RedisTemplate`의 **직렬화**를 이해하고 읽을 수 있는 JSON으로 저장할 수 있어요
> - Redis 캐시의 **쓰기가 비동기**라는 점과 `sync = true`의 한계를 알고 설정할 수 있어요
> - `@RedisListener`로 메시지를 받고, **스트림**과 무엇이 다른지 설명할 수 있어요
> - 안전하게 잠그고 푸는 **분산 락**을 쓸 수 있어요
>
> ⏱ 45분 · 난이도 🟡 실무 · 선수 지식: [[03-11_캐시_추상화|03-11 캐시 추상화]], [[10-01_Spring_Data_철학과_리포지토리|10-01 리포지토리]] · 📌 기준 Spring Boot 4.2 · Spring Data 2026.1 (확인 2026-12-23)

> **한 줄 요약**: Redis는 **메모리에 있는 공용 자료구조 상자**예요. 서버 여러 대가 함께 쓰는 캐시, 카운터, 순위표, 자물쇠가 돼요. 스프링에서는 `StringRedisTemplate`에 JSON을 담는 것이 기본기이고, 자바 직렬화 기본값과 비동기 캐시 쓰기 같은 **숨은 기본값**을 알아야 사고가 안 나요.

🗺 **지금 어디쯤?** `데이터` › `10 Spring Data` › **Redis** — 지금까지는 관계형 DB였어요. 여기부터 모양이 다른 저장소로 넘어가요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **키-값 저장소** | 이름표(키)를 주면 내용(값)을 돌려주는 저장소 |
| **TTL(Time To Live)** | 이 시간이 지나면 저절로 사라지게 하는 유통기한 |
| **직렬화** | 자바 객체를 저장할 수 있는 바이트로 바꾸는 것 |
| **Lettuce, Jedis** | 자바에서 Redis와 통신하는 라이브러리. Boot의 기본은 Lettuce |
| **Pub/Sub** | 방송. 듣고 있는 사람만 들어요 |
| **스트림(Stream)** | 쌓아 두는 기록장. 나중에 와도 읽을 수 있어요 |
| **분산 락** | 서버가 여러 대일 때 "지금은 나만"을 보장하는 자물쇠 |
| **캐시 스탬피드** | 캐시가 비는 순간 모두가 한꺼번에 DB로 몰려가는 현상 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ 카페 앱 서버가 한 대에서 네 대로 늘었어요. 그러자 이런 일이 생겨요.

```text
서버 A의 캐시: 라떼 4,500원      서버 B의 캐시: 라떼 5,000원      ← 새로고침마다 가격이 달라짐
서버 A의 synchronized           서버 B는 모름                    ← 한 장 남은 쿠폰이 두 번 나감
서버 A의 로그인 세션             서버 B: "누구세요?"               ← 자꾸 로그아웃됨
```

`ConcurrentHashMap`도 `synchronized`도 **한 JVM 안에서만** 통해요. DB에 두자니 초당 수만 번 바뀌는 조회수나 순위에는 무거워요.

**해결 아이디어**: 서버들 **바깥에**, 아주 빠른 공용 메모리를 둬요. 게다가 그냥 문자열만 담는 것이 아니라 카운터, 순위표, 줄 세우기를 **알아서 할 줄 아는** 상자면 더 좋고요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 여러 지점이 함께 보는 **공용 칠판**이에요. 창고(DB)까지 가지 않고 고개만 들면 보여요.
>
> - **문자열** = 칠판 한 칸. "오늘 방문자 128"처럼 쓰고, 숫자면 바로 1을 더해요.
> - **정렬된 집합** = 늘 순서대로 정리되는 인기 메뉴 순위표
> - **TTL** = "오후 3시에 지움"이라고 적힌 칸
> - **Pub/Sub** = 매장 안내 방송. 화장실에 있었다면 못 들어요.
> - **스트림** = 주문 접수 장부. 늦게 온 직원도 밀린 줄부터 읽어요.
> - **분산 락** = 화장실 열쇠 하나. 가져간 사람만 들어가고, 안 돌려주면 정해진 시간 뒤에 새 열쇠를 만들어요.
>
> **비유와 실제가 다른 점**: 칠판은 여러 명이 동시에 쓸 수 있지만, Redis는 명령을 **한 줄로 세워** 하나씩 처리해요. 그래서 `INCR`이 안전하고, 반대로 느린 명령 하나가 **모두를** 기다리게 해요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 자료구조 고르기

| 자료구조 | 이런 일에 | 메서드 |
|---|---|---|
| **String** | 캐시, 카운터, 자물쇠 | `opsForValue()` |
| **Hash** | 필드가 있는 객체 일부만 고칠 때 | `opsForHash()` |
| **List** | 최근 본 상품 N개, 간단한 줄 | `opsForList()` |
| **Set** | 좋아요 누른 사람, 중복 없는 모음 | `opsForSet()` |
| **Sorted Set** | 순위표, 시간순 정리 | `opsForZSet()` |
| **Stream** | 놓치면 안 되는 작업 줄 | `opsForStream()` |

### 4.2 `RedisTemplate`과 직렬화

```mermaid
flowchart LR
    A["자바 객체<br/>Menu(라떼, 4500)"] --> S{"값 직렬화기"}
    S -->|"JDK (기본값)"| J["바이너리<br/>\xac\xed\x00\x05sr…"]
    S -->|"JacksonJson"| K["{&quot;name&quot;:&quot;라떼&quot;,&quot;price&quot;:4500}"]
    S -->|"String"| T["문자열 그대로"]
```

Redis에는 **바이트만** 들어가요. 무엇으로 바꿀지 정하는 것이 직렬화기예요. Boot가 만들어 주는 빈은 둘이에요.

- `RedisTemplate<Object, Object>`: **자바 직렬화**가 기본이에요. 사람이 못 읽고, 다른 언어도 못 읽어요.
- `StringRedisTemplate`: 키도 값도 문자열이에요. **보통 이것을 써요.**

### 4.3 Lettuce와 Jedis

| | Lettuce (기본) | Jedis |
|---|---|---|
| 방식 | 연결 **하나를 여럿이** 나눠 씀, 비동기 | 연결 풀에서 **하나씩 빌려** 씀 |
| 리액티브 | 됨 | 안 됨 |
| 바꾸기 | | 의존성 추가 + `spring.data.redis.client-type=jedis` |

스레드 32개로 4만 번 저장해 보니 Lettuce 971ms, Jedis 923ms로 비슷했어요. 성능보다 **리액티브가 필요한지, 비동기 캐시 쓰기를 원하는지**(4.4)로 갈려요. 특별한 이유가 없으면 기본값을 써요.

### 4.4 Redis 캐시의 숨은 기본값 네 가지

| 기본값 | 결과 | 바꾸기 |
|---|---|---|
| TTL 없음 | 영원히 쌓임 | `spring.cache.redis.time-to-live` |
| 자바 직렬화 | 클래스를 고치면 읽기 실패 | JSON 직렬화기 |
| **쓰기가 비동기** (Lettuce) | 지운 직후에 옛 값이 보일 수 있음 | `immediateWrites()` |
| **잠금 없음** | `sync = true`여도 모두 DB로 감 | `enableLocking()` |

---

## 5. 🟡 코드로 보기

### 5.1 기본 템플릿의 정체 (실행 확인)

```java
redisTemplate.opsForValue().set("menu:1", new Menu("라떼", 4500));      // RedisTemplate<Object, Object>
```

```text
key = \xac\xed\x00\x05t\x00\x06menu:1
val = \xac\xed\x00\x05sr\x00\x10ch111.Ch111$Menu…
```

**키 앞에도** 이상한 바이트가 붙었어요. `redis-cli`에서 `GET menu:1`을 하면 없다고 나와요. 값을 JSON으로 저장하는 템플릿을 따로 만들어요.

```java
@Bean
RedisTemplate<String, Menu> menuRedisTemplate(RedisConnectionFactory factory) {
    RedisTemplate<String, Menu> template = new RedisTemplate<>();
    template.setConnectionFactory(factory);
    template.setKeySerializer(RedisSerializer.string());
    template.setValueSerializer(new JacksonJsonRedisSerializer<>(Menu.class));
    return template;
}
```

```text
{"name":"라떼","price":4500}   ttl=600
```

타입이 여러 가지면 `GenericJacksonJsonRedisSerializer`가 있어요. 다만 타입 정보를 켜지 않으면 `LinkedHashMap`으로 돌아오고, 켜면 `"@class":"…Menu"`가 함께 저장돼요. 켤 때는 허용할 패키지를 **꼭 좁혀요**(함정 6).

### 5.2 자료구조 써 보기 (실행 확인)

```java
redis.opsForValue().increment("view:1");                                      // 1, 2, 3 …

redis.opsForHash().putAll("member:7", Map.of("name", "민지", "grade", "GOLD"));
redis.opsForHash().increment("member:7", "point", 100);                       // {grade=GOLD, name=민지, point=100}

redis.opsForList().rightPushAll("recent", "a", "b", "c", "d");
redis.opsForList().trim("recent", -3, -1);                                    // [b, c, d]  최근 3개만

redis.opsForSet().add("like:1", "u1", "u2", "u1");                            // 2 (중복은 안 들어감)

redis.opsForZSet().incrementScore("rank", "모카", 5);
redis.opsForZSet().reverseRangeWithScores("rank", 0, 2);                       // [모카=12.0, 라떼=10.0]
redis.opsForZSet().reverseRank("rank", "라떼");                                 // 1 (0부터 셈)
```

순위표를 DB로 만들면 `order by`와 `count`가 필요해요. 여기서는 점수를 더하는 순간 **자리가 정해져요**.

### 5.3 많이 보낼 때는 파이프라인 (실행 확인)

```java
redis.executePipelined(new SessionCallback<Object>() {
    @Override public Object execute(RedisOperations operations) {
        for (int i = 0; i < 10_000; i++) operations.opsForValue().set("p:" + i, "v" + i);
        return null;                                       // 결과는 바깥에서 목록으로 받음
    }
});
```

| 1만 건 저장 (같은 컴퓨터) | 시간 |
|---|---|
| 하나씩 | 644~788 ms |
| **파이프라인** | **37~57 ms** |
| 1만 건 읽기 `multiGet` | 7~11 ms |

Redis가 느린 게 아니라 **오가는 시간**이 느린 거예요. 네트워크를 건너면 차이가 더 벌어져요.

### 5.4 캐시 매니저로 쓰기 (실행 확인)

`spring-boot-starter-cache`와 함께 넣으면 `@Cacheable`의 저장소가 Redis가 돼요([[03-11_캐시_추상화|03-11]]). 기본값 그대로 실행하면 이래요.

```text
menus::1     ttl=-1   …sr…ch111b.Ch111b$Menu…        ← 유통기한 없음, 자바 직렬화
menus::404   ttl=-1   …NullValue…                    ← null도 저장 (없는 번호 조회도 캐시)
```

실무 설정은 이렇게 해요.

```java
@Bean
RedisCacheManagerBuilderCustomizer cacheCustomizer(RedisConnectionFactory factory) {
    return builder -> builder
        .cacheWriter(RedisCacheWriter.create(factory, writer -> writer
            .immediateWrites()                                               // 지우면 바로 지워지게
            .enableLocking(lock -> { })                                      // sync = true일 때 한 명만 DB로
            .batchStrategy(BatchStrategies.scan(1000))))                     // 비울 때 KEYS 대신 SCAN
        .withCacheConfiguration("menus", RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofMinutes(10))
            .computePrefixWith(name -> "cafe:v1:" + name + ":")              // 모양이 바뀌면 v2로
            .serializeValuesWith(SerializationPair.fromSerializer(new JacksonJsonRedisSerializer<>(Menu.class))));
}
```

이 설정으로 다시 돌리니 비운 직후 옛 값은 0번, 동시 20명의 DB 조회는 1번이었어요. `writer` 설정에 따른 차이를 하나씩 재 보면 이래요(300번씩, Lettuce).

| 설정 | `put` 직후 못 읽음 | `evict` 직후 남아 있음 | 동시 20명이 빈 캐시를 조회 (`sync`) |
|---|---|---|---|
| 기본값 | 47번 | 30번 | DB 조회 **20번** |
| `immediateWrites()` | **0번** | **0번** | 20번 |
| `lockingRedisCacheWriter` | 71번 | 66번 | DB 조회 **1번** |

두 가지는 **따로** 해결해야 해요. 방금 고친 가격이 바로 보여야 하면 `immediateWrites()`를, 스탬피드가 걱정이면 `enableLocking(…)`을 켜요. 전부 비우는 `allEntries = true`는 더 심해서 200번 가운데 176번이나 옛 값이 보였어요. Jedis는 비동기를 지원하지 않아 처음부터 0번이었어요.

### 5.5 Redis 리포지토리 (실행 확인)

```java
@RedisHash("cart")
public class Cart {
    @Id String id;
    @Indexed String memberId;              // 이 값으로 찾을 수 있게 색인을 만듦
    List<String> items;
    @TimeToLive Long ttl;                  // 초
}
interface CartRepository extends CrudRepository<Cart, String> {
    List<Cart> findByMemberId(String memberId);
}
```

하나를 저장하면 키가 **네 개** 생겨요.

```text
cart:1            HASH  ttl=1   {_class=…Cart, id=1, items.[0]=라떼, items.[1]=모카, memberId=7}
cart              SET           [1]                         모든 번호 목록
cart:memberId:7   SET           [1]                         색인
cart:1:idx        SET           [cart:memberId:7]           이 장바구니가 쓰는 색인 목록
```

유통기한은 **본체에만** 붙어요. 1초 뒤에 보니 본체는 사라졌는데 나머지 셋은 남아 있고, `count()`는 여전히 1이었어요. 정리하려면 `@EnableRedisRepositories(enableKeyspaceEvents = ON_STARTUP)`으로 만료 이벤트를 받아야 해요. 켜고 다시 해 보니 색인까지 모두 지워지고 `count()`가 0이 됐어요. 대신 만료를 알아채려고 `cart:1:phantom`이라는 사본 키가 하나 더 생겨요. 이런 부담 때문에 단순한 저장이라면 **템플릿에 JSON 하나**가 더 나을 때가 많아요.

### 5.6 방송 듣기: `@RedisListener` (실행 확인)

Spring Data Redis 4.1에서 생겼고, Boot가 자동으로 켜 줘요. 예전에는 컨테이너와 어댑터를 손으로 엮어야 했어요.

```java
@RedisListener("orders")
void onOrder(String message) { … }

@RedisListener(topic = "menu", consumes = "application/json")
void onMenu(Menu menu) { … }

redis.convertAndSend("menu", "{\"name\":\"모카\",\"price\":5000}");
```

```text
[listener] redisMessageListenerContainer-1 got 주문 1
[listener json] Menu[name=모카, price=5000]
```

듣는 사람이 없으면 메시지는 **그냥 사라져요**. 서버를 재시작하는 동안 온 것도 못 받아요. "로컬 캐시를 비워라"처럼 **놓쳐도 큰일 나지 않는 신호**에 써요.

### 5.7 놓치면 안 되면 스트림 (실행 확인)

```java
redis.opsForStream().add("order-stream", Map.of("orderId", "1"));
redis.opsForStream().createGroup("order-stream", ReadOffset.from("0"), "kitchen");

List<MapRecord<String, Object, Object>> records = redis.opsForStream().read(
    Consumer.from("kitchen", "c1"), StreamReadOptions.empty().count(10),
    StreamOffset.create("order-stream", ReadOffset.lastConsumed()));
records.forEach(record -> { handle(record); redis.opsForStream().acknowledge("kitchen", record); });
```

읽었지만 확인(`acknowledge`)하지 않은 것은 **대기 목록**에 남아요. 두 개를 읽고 하나만 확인하니 `pending 1`이 나왔어요. 처리하다 서버가 죽어도 다시 가져올 수 있어요. 양이 많고 오래 보관해야 하면 Kafka를 봐요([[17-04_Kafka_기초|17-04]]).

### 5.8 분산 락 (실행 확인)

```java
String token = UUID.randomUUID().toString();                                          // 내 열쇠라는 표시
Boolean locked = redis.opsForValue().setIfAbsent("lock:coupon", token, Duration.ofSeconds(3));   // SET NX PX
if (Boolean.TRUE.equals(locked)) {
    try { issueCoupon(); }
    finally { redis.execute(UNLOCK, List.of("lock:coupon"), token); }                 // 내 것일 때만 풀기
}

static final RedisScript<Long> UNLOCK = RedisScript.of(
    "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end", Long.class);
```

```text
lock1 true   lock2 false      다른 사람이 풀기 0   주인이 풀기 1
```

세 가지가 모두 필요해요. **유통기한**(죽어도 풀리게), **내 표시**(남의 것을 풀지 않게), **확인과 삭제를 한 번에**(Lua 스크립트).

Spring Data Redis 4.1의 `compareAndDelete(key, token)`이 이 스크립트를 대신해 줘요. 다만 Redis 서버가 **새 명령(`DELEX`)을 알아야** 해요. 7.0 서버에서는 `ERR unknown command 'DELEX'`가 났고, 8.12 서버에서는 `true`로 잘 됐어요. 서버 버전을 먼저 확인해요.

일이 길어질 수 있으면 **Redisson**이 편해요.

```java
RLock lock = redisson.getLock("lock:coupon");
if (lock.tryLock(300, TimeUnit.MILLISECONDS)) {          // 최대 0.3초 기다림
    try { issueCoupon(); } finally { lock.unlock(); }
}
```

유통기한을 안 적으면 30초로 잡고, 내가 살아 있는 동안 **저절로 늘려 줘요**. 10초가 지난 뒤에 보니 남은 시간이 19초가 아니라 29초였어요. 기다리는 쪽은 303ms 뒤에 `false`를 받았어요.

> [!example] 🧪 직접 해보기
> 1. `redis-cli MONITOR`를 켜고 `@Cacheable` 메서드를 불러 보세요. 어떤 명령이 오가나요? (운영 서버에서는 하지 마세요)
> 2. `redis-cli --scan --pattern '*'`과 `TTL 키`로 유통기한이 없는 키를 찾아보세요.
> 3. 순위표를 `ZSet`으로 만들고 `reverseRank`로 내 순위를 구해 보세요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Redis는 단일 스레드라 동시성 문제가 없다"
> ✅ **명령 하나하나**가 안전할 뿐이에요. `get` 해서 판단하고 `set` 하는 사이에는 다른 명령이 끼어들어요. `increment`, `setIfAbsent`처럼 한 명령으로 끝내거나 Lua 스크립트로 묶어요.

> [!failure] ❌ 오해 2: "`@Cacheable(sync = true)`면 스탬피드가 막힌다"
> ✅ 메모리 캐시에서는 맞지만, Redis 캐시는 기본 설정이면 **20명 모두 DB로** 갔어요. `enableLocking`을 켜야 해요.

> [!failure] ❌ 오해 3: "Redis 트랜잭션 안에서 읽은 값으로 판단하면 된다"
> ✅ `multi()` 뒤의 명령은 **줄만 서고** 실행은 `exec()` 때 돼요. 안에서 `get`을 하면 `null`이에요(실행 확인). 되돌리기(롤백)도 없어요.

> [!failure] ❌ 오해 4: "분산 락이면 중복이 절대로 없다"
> ✅ 락이 풀린 줄 모르고 계속 일하는 경우(긴 멈춤, 서버 장애 전환)가 있어요. 돈이나 재고처럼 틀리면 안 되는 것은 **DB의 유니크 제약이나 버전 검사**를 마지막 방어선으로 둬요([[19-06_동시성_제어_실전|19-06]]).

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 가격을 고쳤는데 옛 가격이 잠깐 보인다
> **증상**: `@CacheEvict`가 붙은 수정 직후 새로고침하면 가끔 옛 값이에요.
> **원인**: Lettuce를 쓰면 캐시 쓰기와 비우기를 **보내 놓고 기다리지 않아요**. Spring Data Redis 4.0부터 설정할 수 있게 된 부분이에요.
> **해결**: `immediateWrites()`를 켜요. 그래도 DB 커밋보다 먼저 지워지는 문제는 따로 있으니 `transactionAware()`나 커밋 뒤 이벤트를 써요([[08-11_트랜잭션_이벤트와_동기화|08-11]]).

> [!warning] ⚠️ 함정 2: Redis가 죽자 서비스 전체가 죽는다
> **증상**: 캐시일 뿐인데 모든 화면이 `RedisConnectionFailureException`이에요. 더 나쁜 경우 요청이 60초씩 매달려요.
> **원인**: 캐시 오류는 기본으로 **그대로 던져져요**. Lettuce의 기본 대기 시간은 60초예요.
> **해결**: 오류를 기록만 하고 DB로 가게 하고, 대기 시간을 짧게 둬요. 둘 다 켜니 Redis 없이도 값이 나왔고(17ms), 멈춘 서버에는 305ms 만에 포기했어요.
>
> ```java
> @Configuration
> class CacheConfig implements CachingConfigurer {
>     @Override public CacheErrorHandler errorHandler() { return new LoggingCacheErrorHandler(); }
> }
> ```
> ```properties
> spring.data.redis.timeout=300ms
> spring.data.redis.connect-timeout=300ms
> ```

> [!warning] ⚠️ 함정 3: Redisson을 넣었더니 캐시가 안 된다
> **증상**: 의존성 하나 추가했는데 `Cannot find cache named 'menus'`.
> **원인**: Redisson에 JCache 구현이 들어 있어요. Boot는 JCache를 Redis보다 **먼저** 골라서 캐시 매니저가 `JCacheCacheManager`로 바뀌었어요(실행하다 직접 걸렸어요).
> **해결**: `spring.cache.type=redis`로 못 박아요.

> [!warning] ⚠️ 함정 4: 운영 서버에서 `KEYS *`
> **증상**: 몇 초 동안 모든 요청이 멈춰요.
> **원인**: 한 줄로 처리하는 Redis가 키 전체를 훑는 동안 다른 명령이 못 들어가요. 캐시를 통째로 비우는 기능도 기본이 `KEYS`예요.
> **해결**: `SCAN`을 써요. 캐시는 `BatchStrategies.scan(1000)`으로 바꿔요. 큰 자료를 지울 때는 `delete` 대신 `unlink`를 써요.

> [!warning] ⚠️ 함정 5: 배포했더니 캐시를 못 읽는다
> **증상**: 필드 하나 추가한 뒤 `SerializationException`이 쏟아져요.
> **원인**: 옛 모양으로 저장된 값을 새 클래스로 읽으려 해요. 두 버전이 함께 도는 무중단 배포에서 특히 잘 나요.
> **해결**: JSON으로 저장하고 키에 **버전**을 넣어요(`cafe:v2:menus:`). 자바 직렬화는 쓰지 않아요.

> [!warning] ⚠️ 함정 6: 아무 클래스나 만들어 주는 JSON
> **증상**: 보안 점검에서 지적돼요.
> **원인**: `enableUnsafeDefaultTyping()`은 데이터에 적힌 **모든 클래스**를 만들어요. Redis에 쓸 수 있는 공격자가 위험한 클래스를 적어 넣을 수 있어요.
> **해결**: `enableDefaultTyping(…)`에 허용할 패키지를 적은 검증기를 주거나, 타입마다 `JacksonJsonRedisSerializer<>(Menu.class)`를 써요.

**베스트 프랙티스 정리**
- 키는 `서비스:버전:종류:번호`로. 모든 키에 **유통기한**을 둬요.
- 값은 사람이 읽을 수 있는 JSON. 한 값은 작게(수십 KB 아래).
- Redis가 없어도 서비스가 **느려질 뿐 멈추지 않게** 해요. 진짜 원본은 DB예요.
- `maxmemory`와 비우기 정책을 정해 둬요. 캐시 전용이면 `allkeys-lru`가 흔해요.
- 캐시, 세션, 락처럼 **성격이 다른 용도**는 서버를 나눠요. 캐시가 차서 세션이 밀려나면 곤란해요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 캐시 쓰기가 비동기인 이유: `DefaultRedisCacheWriter` (펼치기)
> ```java
> if (REACTIVE_REDIS_CONNECTION_FACTORY_PRESENT
>         && this.connectionFactory instanceof ReactiveRedisConnectionFactory) {
>     this.asyncCacheWriter = new AsynchronousCacheWriterDelegate();
>     this.asynchronousWrites = asynchronousWrites;           // 기본 true
> } else {
>     asyncCacheWriter = UnsupportedAsyncCacheWriter.INSTANCE;
>     this.asynchronousWrites = false;
> }
> ```
> `LettuceConnectionFactory`는 리액티브도 지원하고, Reactor는 Boot의 Redis 스타터에 딸려 와요. 그래서 평범한 MVC 앱에서도 비동기가 돼요. Javadoc은 "Cache writes must be visible immediately"일 때 `immediateWrites`를 켜라고 적어 둬요. 읽기는 다른 연결로 바로 가니 순서가 뒤집힐 수 있어요.
>
> 📁 `org/springframework/data/redis/cache/DefaultRedisCacheWriter.java`, `RedisCacheWriter.java`

> [!info]- 🔬 소스 코드로 확인 2 — `sync = true`가 안 막아 주는 이유 (펼치기)
> `@Cacheable(sync = true)`는 `cache.get(key, valueLoader)`를 불러요. Redis 쪽 구현이에요.
> ```java
> // double-checked locking optimization
> if (isLockingCacheWriter()) { … 먼저 한 번 읽어 봄 … }
>
> return execute(name, connection -> {
>     if (isLockingCacheWriter()) {
>         doLock(name, key, null, connection);
>     }
>     …
>     byte[] value = valueLoader.get();                       // 잠금이 없으면 모두가 여기로
>     doPut(connection, name, key, value, ttl);
>     return value;
> ```
> 잠금은 **잠그는 writer일 때만** 해요. 그 잠금도 키가 아니라 **캐시 이름 단위**예요. 켜면 한 메뉴를 채우는 동안 다른 메뉴도 기다리니, 스탬피드가 실제 문제인 캐시에만 켜요. 다른 방법은 [[19-07_캐싱_전략_실전|19-07 캐싱 전략]]에서 비교해요.

> [!info]- 🔬 소스 코드로 확인 3 — `compareAndDelete`는 새 서버 명령 그대로 (펼치기)
> ```java
> public @Nullable Boolean compareAndDelete(K key, V expectedValue) {
>     byte[] rawKey = rawKey(key);
>     byte[] rawValue = rawValue(expectedValue);
>     return doWithKeys(connection -> connection.delex(rawKey, CompareCondition.ifEquals(rawValue)));
> }
> ```
> Lua로 흉내 내지 않고 `DELEX key IFEQ value`를 그대로 보내요. 서버가 모르면 오류예요. `compareAndSet`도 `SET … IFEQ`라 7.0에서는 `ERR syntax error`였어요. 라이브러리 버전만 보고 쓸 수 있다고 판단하면 안 되는 예예요.
>
> 📁 `org/springframework/data/redis/core/RedisTemplate.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Spring Boot 2.0 | 기본 클라이언트가 Jedis에서 Lettuce로 | 연결 하나를 나눠 쓰는 비동기 방식 |
> | Spring Boot 3.0 | 속성 이름이 `spring.redis.*`에서 `spring.data.redis.*`로 | 옛 이름은 무시됨 |
> | Spring Data Redis 4.0 | Jackson 3용 직렬화기, `Jackson2…` 이름은 deprecated | `GenericJackson2Json…` 대신 `GenericJacksonJson…` |
> | Spring Data Redis 4.0 | `RedisCacheWriter.create(…)`와 `immediateWrites` | 캐시 쓰기 방식을 고를 수 있음 |
> | Spring Data Redis 4.1 | `@RedisListener`, `compareAndSet`/`compareAndDelete` | 애노테이션 리스너, 새 서버 명령 |
> | Spring Data Redis 4.2 | `RedisJsonTemplate` | JSON 문서를 일부만 읽고 고치기 |

- **Valkey**는 Redis가 2024년에 라이선스를 바꾸자 7.2.4에서 갈라져 나온 오픈소스예요. 명령과 통신 방식이 이어져 있어 같은 클라이언트로 붙어요. 다만 갈라진 **뒤에** 나온 명령(`DELEX` 등)은 서로 다를 수 있으니, 새 기능을 쓸 때는 그 서버의 문서를 확인해요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - Redis = 서버들 바깥의 **공용 자료구조 상자**. 명령은 한 줄로 처리돼요.
> - 기본 `RedisTemplate`은 자바 직렬화. `StringRedisTemplate`이나 JSON으로 바꿔요.
> - 많이 보낼 땐 파이프라인(약 15배 빨랐어요).
> - 캐시 기본값 네 가지: TTL 없음, 자바 직렬화, 비동기 쓰기, 잠금 없음.
> - 방송(Pub/Sub)은 놓치면 끝, 스트림은 다시 읽기 가능.
> - 락 = 유통기한 + 내 표시 + 확인하며 풀기.
> - 대기 시간을 짧게, 캐시 오류는 삼키고 DB로.
> - 🔑 **한 문장 암기**: "**Redis는 없어도 되는 것만 맡긴다. 그리고 모든 키에 유통기한을.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[03-11_캐시_추상화|03-11 캐시 추상화]], [[01-07_동시성_기초와_ThreadLocal|01-07 동시성 기초]]
- 이 장을 기반으로 하는 개념: [[13-05_Spring_Session|13-05 Spring Session]], [[19-06_동시성_제어_실전|19-06 동시성 제어 실전]], [[19-07_캐싱_전략_실전|19-07 캐싱 전략 실전]]

---

## 11. 🏋️ 연습 문제

**문제 1. (자료구조 고르기)** 알맞은 자료구조를 골라 보세요. ⓐ 문자 인증번호(3분) ⓑ 실시간 인기 검색어 10개 ⓒ 오늘 출석한 회원 수(중복 제외) ⓓ 결제 완료 뒤 영수증 발송 작업

> [!success]- 정답과 해설
> ⓐ String + TTL 180초. ⓑ Sorted Set. 검색할 때마다 `incrementScore`, 보여 줄 때 `reverseRange(0, 9)`. ⓒ Set의 `size()`, 회원이 수천만이면 오차를 조금 받아들이는 HyperLogLog. ⓓ Stream. Pub/Sub이면 서버를 재시작하는 순간의 영수증이 사라져요. 결제와 함께 꼭 보내야 한다면 아웃박스를 함께 생각해요([[17-09_신뢰성_패턴_아웃박스|17-09]]).

**문제 2. (버그 찾기)** 무엇이 잘못됐을까요?

```java
if (redis.opsForValue().get("lock:coupon") == null) {
    redis.opsForValue().set("lock:coupon", "1");
    issueCoupon();
    redis.delete("lock:coupon");
}
```

> [!success]- 정답과 해설
> 네 가지예요. ① 확인과 설정 사이에 다른 서버가 끼어들어요. `setIfAbsent`로 한 번에 해요. ② 유통기한이 없어 중간에 죽으면 영원히 잠겨요. ③ `finally`가 없어 예외가 나도 안 풀려요. ④ 유통기한을 넣어도 값이 모두 "1"이면 내 락이 만료된 뒤 **남이 잡은 락**을 지울 수 있어요. 토큰을 비교하고 지워요.

**문제 3. (설계 선택)** 메뉴 조회가 초당 5천 번, 메뉴 수정은 하루 열 번이에요. 수정하면 1초 안에 모든 서버에 반영돼야 해요. 캐시를 어떻게 구성할까요?

> [!success]- 정답과 해설
> 서버마다 메모리 캐시(Caffeine)를 앞에, Redis를 뒤에 두는 두 단계 구성이 잘 맞아요. 수정하면 커밋한 뒤 Redis를 지우고 Pub/Sub으로 "메뉴 7번을 비워라"를 방송해요. 방송은 놓칠 수 있으니 메모리 캐시의 유통기한을 짧게(예: 30초) 둬서 최악에도 곧 맞춰지게 해요. "1초 안에"가 절대 조건이면 메모리 캐시를 빼고 Redis만 쓰면서 `immediateWrites()`를 켜는 편이 단순해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Redis로 분산 락을 구현할 때 주의할 점은 무엇인가요?
> 키가 없을 때만 설정하는 명령에 만료 시간을 함께 지정해 획득과 만료 설정을 원자적으로 처리해야 합니다. 값에는 소유자를 식별하는 토큰을 저장하고, 해제할 때 토큰이 일치하는 경우에만 삭제하도록 Lua 스크립트 등으로 묶어야 합니다. 작업 시간이 만료 시간보다 길어질 수 있으면 연장이 필요하고, 정확성이 중요한 데이터는 데이터베이스 제약으로 한 번 더 보호합니다.
> ↳ **꼬리 질문**: Redisson은 무엇을 더 해 주나요? → 만료 시간을 지정하지 않으면 락을 가진 동안 주기적으로 만료를 연장하고, Pub/Sub으로 해제를 기다리며, 재진입을 지원합니다.

> [!question]- Q. Redis의 Pub/Sub과 Stream의 차이는 무엇인가요?
> Pub/Sub은 메시지를 저장하지 않고 현재 구독 중인 클라이언트에게만 전달합니다. Stream은 메시지를 저장하며 컨슈머 그룹과 확인 응답을 지원해 처리하지 못한 메시지를 다시 가져올 수 있습니다. 유실되어도 되는 알림에는 Pub/Sub, 반드시 처리해야 하는 작업에는 Stream을 사용합니다.

> [!question]- Q. `@Cacheable`에 Redis를 사용할 때 점검할 설정은 무엇인가요?
> 만료 시간, 직렬화 방식, 키 접두사, 쓰기 방식을 점검합니다. 기본값은 만료가 없고 자바 직렬화를 사용하며, Lettuce에서는 쓰기와 삭제가 비동기라 직후 조회에서 이전 값이 보일 수 있습니다. 또 기본 구성은 잠금을 하지 않으므로 sync 옵션만으로는 캐시 스탬피드를 막지 못합니다. 장애에 대비해 타임아웃과 오류 처리기도 설정합니다.

> [!question]- Q. Redis가 단일 스레드로 명령을 처리하는데도 빠른 이유는 무엇인가요?
> 데이터가 메모리에 있고 자료구조 연산이 단순해 명령 하나의 처리 시간이 매우 짧습니다. 잠금 경쟁과 문맥 교환이 없고, 하나의 스레드가 다중화된 입출력으로 많은 연결을 처리합니다. 대신 전체 키를 훑는 명령이나 큰 값을 다루는 명령은 다른 모든 요청을 지연시키므로 피해야 합니다.

---

## ✅ 셀프 체크

- [ ] 자료구조 여섯 가지의 쓰임을 하나씩 말할 수 있다
- [ ] 기본 `RedisTemplate`으로 저장하면 무엇이 문제인지 설명할 수 있다
- [ ] Redis 캐시의 숨은 기본값 네 가지를 안다
- [ ] 분산 락에 꼭 필요한 세 가지를 말할 수 있다
- [ ] Redis가 죽었을 때 내 서비스가 어떻게 되는지 답할 수 있다

## 📚 참고 자료

- 소스 대조: `spring-data-redis` 4.2.1 — `cache/DefaultRedisCacheWriter`, `cache/RedisCache`, `cache/BatchStrategies`, `core/RedisTemplate`, `annotation/RedisListener`, `serializer/GenericJacksonJsonRedisSerializer` · Spring Data 2025.1·2026.0·2026.1 릴리스 노트
- 실행 확인: `Ch111`(자료구조, 직렬화, 리포지토리, Pub/Sub, 스트림, 락, 파이프라인), `Ch111b`(캐시 매니저, Jedis, Redisson), `Ch111c`(Redis가 없을 때), `Ch111d`(멈춘 서버와 대기 시간), `Ch111e`(캐시 쓰기 방식 비교), `Ch111f`(5.4의 설정 전체와 만료 이벤트 정리) — Redis 7.0.15. `compareAndDelete`는 Redis 8.12.2에서도 실행
- 실행하지 않은 것: Valkey 서버, 클러스터와 센티널, `RedisJsonTemplate`, `transactionAware()`

---

⬅️ 이전: [[10-10_Spring_Data_JDBC|10-10 Spring Data JDBC]] · 🗺 [[10-00_Spring_Data_개요|파트 지도]] · ➡️ 다음: [[10-12_Spring_Data_MongoDB|10-12 Spring Data MongoDB]]
