---
tags: [database, spring]
---
# 8부. Java와 Kotlin과 Spring에서 실제로 연결하기 ^part-8

이전: [[RD-7부_알림과_저장된_메시지|7부]] · [[RD_학습_로드맵|학습 로드맵]] · 다음: [[RD-9부_기록을_보존하고_복원하기|9부]]

> [!abstract] 8부에서 할 수 있게 되는 일
> 지금까지 CLI로 본 것을 스프링 앱에 붙여요. 값의 모양, 캐시의 기본값, 커밋과의 순서, 끊긴 연결을 하나씩 열어 봐요. 앱이 "됐다"고 하면 CLI로 진짜인지 확인해요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-28\|28장]] | Java에서 보낸 값이 CLI에서 다르게 보이는 이유는? | 키와 값의 모양을 정하고, 배포 중에도 읽히게 해요 |
| [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-29\|29장]] | @Cacheable이 붙었는데도 왜 매번 DB를 조회할까? | 캐시가 안 먹는 까닭을 찾고, 위험한 기본값을 바꿔요 |
| [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-30\|30장]] | 트랜잭션 안에서 Redis에 쓰면 DB와 함께 취소될까? | 커밋과 알리기 사이의 틈을 메워요 |
| [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-31\|31장]] | 연결 풀과 비동기 처리는 언제 필요할까? | 연결 수와 시간 제한을 정하고, 답을 못 받은 일을 다뤄요 |

---

## 28장. Java에서 보낸 값이 CLI에서 다르게 보이는 이유는? ^rd-28

### 먼저 답부터

**Redis는 바이트만 저장해요. 자바 객체를 바이트로 바꾸는 규칙이 템플릿마다 달라서, 이름이 같아 보여도 다른 키가 돼요.**

![[rd-28-1_같은_값의_네_가지_모양.svg]]

- 객체를 바이트로 바꾸는 일이 **직렬화**, 되돌리는 일이 **역직렬화**예요.
- 아무것도 정하지 않은 `RedisTemplate`은 자바 전용 모양으로 바꿔요. 키 앞에도 표시가 붙어요.
- 키는 언제나 **글자**로, 값은 **글자나 JSON**으로 정해 둬요.

### 어떤 일이 있었나요

> 새 서버가 B17의 상태를 Redis에 넣었어요. 로그에는 저장했다고 나와요. 그런데 운영자가 CLI에서 `GET bike:B17`을 치면 아무것도 없어요. 다른 서버도 못 읽어요. 메모리는 분명히 늘고 있었어요.

이 장을 마치면 앱이 실제로 넣은 바이트를 확인하고, 다른 서버와 다음 배포가 읽을 수 있는 모양을 고를 수 있어요.

### 실험 전에 정해요: 같은 이름, 같은 값

| 항목 | 이 장의 내용 |
|---|---|
| 키 | 자바에서 `"bike:B17"` |
| 값 | 버전 8, 상태 HELD |
| 바꾸는 것 | 템플릿의 직렬화 규칙 네 가지 |
| 보는 곳 | CLI의 `--no-raw`. 안 보이는 바이트도 `\xac`처럼 보여 줘요 |
| 기대 결과 | 키가 글자 그대로 `bike:B17`이어야 다른 프로그램도 찾아요 |

### 바이트로 바꾸는 규칙은 템플릿에 있어요

![[rd-28-2_객체가_바이트가_되는_자리.svg]]

**Lettuce**는 Redis와 바이트를 주고받는 자바 라이브러리예요. **Spring Data Redis**는 그 위에서 객체를 바꿔 주고 연결을 빌려줘요. 연결을 만드는 것이 연결 팩토리, 명령을 부르는 창구가 **템플릿**이에요.

> [!note]- 코드: 스프링 부트 없이 한 번 다녀오기
> 다른 설정 없이 혼자 도는 작은 프로젝트 `app/roundtrip`이에요. 넣기, 읽기, 남은 시간, "내 값일 때만 지우기"를 한 번에 확인해요.
> ```java src=RedisRoundTrip lines=11-24
>             var values = redis.opsForValue();
>             values.set(a, "8:HELD", Duration.ofSeconds(30));
>             values.set(b, "7:AVAILABLE", Duration.ofSeconds(30));
>             var read = values.multiGet(List.of(a, b));
>             if (!List.of("8:HELD", "7:AVAILABLE").equals(read)) {
>                 throw new AssertionError("bad values " + read);
>             }
>             long ttl = redis.getExpire(a, TimeUnit.MILLISECONDS);
>             if (ttl <= 0 || ttl > 30000) throw new AssertionError("ttl=" + ttl);
>             var compare = new DefaultRedisScript<Long>(
>                 "if redis.call('GET', KEYS[1]) == ARGV[1] then " +
>                 "return redis.call('DEL', KEYS[1]) end return 0", Long.class);
>             Long stale = redis.execute(compare, List.of(a), "7:AVAILABLE");
>             Long same = redis.execute(compare, List.of(a), "8:HELD");
> ```
> **결과: 자바의 답과 CLI의 답**
> ```text out=spring/roundtrip lines=7-10
> # 자바로 넣고 읽기
> read=[8:HELD, 7:AVAILABLE] ttl=positive delete=0,1
> # CLI로 확인. B 지역의 값만 남아 있어요
> 7:AVAILABLE
> ```
> 실제로 실행된 라이브러리의 버전도 함께 확인했어요. `netty`는 여러 라이브러리가 요구한 것 가운데 새 버전이 뽑혔어요.
> ```text out=spring/roundtrip lines=2-6
> lettuce-core:7.5.2.RELEASE
> netty-transport:4.2.13.Final -> 4.2.20.Final
> netty-transport:4.2.20.Final
> spring-core:7.0.11
> spring-data-redis:4.1.3
> ```

### 아무것도 안 정하면 자바만 읽을 수 있어요

#### 실행 직전: 둘 다 "bike:B17"로 넣었어요

```java src=FourShapes#typed
var t = new RedisTemplate<String, Object>();
t.setConnectionFactory(f);
t.setKeySerializer(RedisSerializer.string());       // 키는 언제나 글자로
t.setHashKeySerializer(RedisSerializer.string());
t.setValueSerializer(value);                        // 값은 정한 모양 하나로
t.setHashValueSerializer(value);
t.afterPropertiesSet();
```

이 코드는 직접 정한 쪽이에요. 맞은편은 `new RedisTemplate<>()`에 연결만 넣고 그대로 썼어요. 스프링 부트가 만들어 주는 기본 `redisTemplate`도 이쪽이에요.

#### 실행 직후: 키부터 달라요

```text out=spring/FourShapes lines=1-6
StringRedisTemplate
   키 "bike:B17"
   값 6바이트 "8:HELD"
RedisTemplate 그대로
   키 "\xac\xed\x00\x05t\x00\bbike:B17"
   값 84바이트 "\xac\xed\x00\x05sr\x00\rch28.BikeView\x00\x00\x00\x00\x00\x00\x00\x00…
```

`\xac\xed\x00\x05`는 "자바 직렬화로 쓴 것"이라는 표시예요. 바로 뒤의 `t\x00\b`는 "길이 8인 글자"라는 뜻이고요. Redis에게는 이것도 키의 일부라서, `bike:B17`과는 **완전히 다른 키**예요.

**결과: 글자로 읽는 쪽은 못 찾고, 숫자 더하기도 안 돼요**

```text out=spring/FourShapes lines=13-16
RedisTemplate 그대로 넣은 것을 StringRedisTemplate으로 읽기: null
그대로 넣은 Hash의 칸 이름: 1) "\xac\xed\x00\x05t\x00\x05count"
그 칸에 1 더하기: 오류 RedisCommandExecutionException
글자로 넣은 칸에 1 더하기: 8
```

Hash의 칸 이름과 값도 같은 규칙을 거쳐요. 자바 모양의 7은 Redis가 숫자로 못 읽어서 `HINCRBY`가 오류예요. 카운터는 꼭 `StringRedisTemplate`으로 넣어요.

> [!quote]- 실행 기록 원본: JSON으로 넣은 두 가지
> ```text out=spring/FourShapes lines=7-12
> JSON, 종류를 정해 둠
>    키 "bike:B17"
>    값 28바이트 "{\"version\":8,\"state\":\"HELD\"}"
> JSON, 클래스 이름 포함
>    키 "bike:B17"
>    값 53바이트 "{\"@class\":\"ch28.BikeView\",\"version\":8,\"state\":\"HELD\"}"
> ```
> 종류를 정해 둔 쪽은 값만 있어요. 다른 쪽은 되돌릴 클래스의 이름을 값 안에 함께 적어요. 한 템플릿으로 여러 종류를 담을 수 있는 대신, 값이 클래스 이름에 묶여요.

### 배포하는 동안 두 버전이 같은 값을 읽어요

서버를 한 대씩 바꾸면, 잠시 옛 코드와 새 코드가 같은 캐시를 써요.

![[rd-28-3_옛_서버와_새_서버가_함께.svg]]

위험한 것은 오류보다 **조용한 null**이에요. 칸 이름을 `state`에서 `status`로 바꾸자, 오류 없이 상태가 비어 버렸어요.

**결과: 옛값과 새 값을 서로 읽어요**

```text out=spring/Rolling lines=3-6
새 값을 옛 서버가 읽기:            Old[version=8, state=HELD]
옛값을 새 서버가 읽기(Integer):    Added[version=8, state=HELD, battery=null]
옛값을 새 서버가 읽기(int):        오류 MismatchedInputException
이름을 바꾼 새 서버가 옛값 읽기:   Renamed[version=8, status=null]
```

그래서 키에 **모양 번호**를 넣어요. `lab05:v2:…`를 쓰다가 읽을 수 없게 바꾸면 `v3`으로 올려요. 새 서버는 빈 캐시에서 시작하고, 옛 서버는 쓰던 것을 계속 써요. 옛 키는 유효기간이 지나면 사라져요.

> [!quote]- 실행 기록 원본: 클래스 이름을 함께 쓴 값
> ```text out=spring/Rolling lines=7-9
> 클래스 이름을 함께 쓴 값  {"@class":"ch28.BikeView","version":8,"state":"HELD"}
> 클래스를 다른 패키지로 옮긴 뒤 읽기: 오류 IllegalArgumentException
> 자바 직렬화 값의 클래스 이름이 바뀌면: 오류 ClassNotFoundException
> ```
> 패키지만 옮겨도 그 전에 쓴 값을 못 읽어요. 캐시라면 비우면 되지만, 세션이나 작업 기록이라면 잃어버려요.

### 일부러 깨 봐요: 값이 만들 객체를 고르게 하면

클래스 이름을 값에 적는 방식은, 뒤집으면 **값을 쓴 사람이 우리 서버에서 만들 클래스를 고르는** 것이에요. 누가 Redis에 값을 심을 수 있다면 위험해요.

```java src=Untrusted#allow
var trusting = GenericJacksonJsonRedisSerializer.builder()
        .enableUnsafeDefaultTyping().build();            // 적힌 대로 만들어요
var only = BasicPolymorphicTypeValidator.builder()
        .allowIfSubType(BikeView.class).build();         // 허락한 종류만
var careful = GenericJacksonJsonRedisSerializer.builder()
        .enableDefaultTyping(only).build();
```

**결과: 심은 값에 적힌 클래스가 만들어졌나요?**

```text out=spring/Untrusted
적힌 대로 만들면:   RunsWhenMade, 생성자가 돌았나: true
허락한 종류만:      오류 InvalidTypeIdException, 생성자가 돌았나: false
```

적힌 대로 만들면 생성자가 바로 돌았어요. 실제 공격은 만들어지기만 해도 명령을 실행하는 라이브러리 클래스를 노려요. 자바 직렬화에도 같은 위험이 있어, 스프링 문서도 믿을 수 없는 환경에서는 쓰지 말라고 해요. 종류를 하나로 정하는 `JacksonJsonRedisSerializer`가 가장 안전해요.

### Kotlin에서는 없는 키와 새 칸이 타입에 드러나요

```kotlin src=KotlinRead#kotlin
data class Bike(
    val version: Int,
    val state: String,
    val battery: Int = 100,          // 새로 더한 칸에 기본값
)

class BikeCache(
    private val redis: StringRedisTemplate,
    private val json: JsonMapper,
) {
    private fun key(tenant: String, bike: String) = "lab05:v2:{$tenant:$bike}:view"

    fun put(tenant: String, bike: String, value: Bike) {
        val text = json.writeValueAsString(value)
        redis.opsForValue().set(key(tenant, bike), text, Duration.ofSeconds(30))
    }

    fun find(tenant: String, bike: String): Bike? =   // 없으면 null
        redis.opsForValue().get(key(tenant, bike))?.let { json.readValue<Bike>(it) }
}
```

**결과: 없는 키는 null, 옛값의 빈 칸은 기본값**

```text out=spring/KotlinReadKt
없는 키: null
CLI로 본 값: {"version":8,"state":"HELD","battery":90}
읽은 값: Bike(version=8, state=HELD, battery=90)
battery 칸이 없던 옛값: Bike(version=7, state=AVAILABLE, battery=100)
```

돌려주는 타입이 `Bike?`라서 없을 때를 안 다루면 컴파일이 안 돼요. 기본값 100이 채워지려면 Jackson의 **Kotlin 모듈**을 넣어야 해요. 다만 "모름"을 100으로 보여도 되는지는 따로 정할 일이에요.

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"값이 글자나<br/>숫자 하나인가?"} -->|네| B["StringRedisTemplate"]
    A -->|아니요| C{"한 캐시에 한 종류만<br/>담나?"}
    C -->|네| D["JSON, 종류를 정해 둠<br/>JacksonJsonRedisSerializer"]
    C -->|여러 종류| E["JSON에 클래스 이름<br/>허락한 종류만"]
    D --> F["키에 모양 번호 v2"]
    E --> F
```

| 고르는 것 | 좋은 점 | 잃는 것 |
|---|---|---|
| 글자 | CLI로 바로 읽고, `INCR`도 돼요 | 칸이 많으면 직접 나눠야 해요 |
| JSON, 종류 고정 | 다른 언어도 읽어요 | 캐시마다 설정이 필요해요 |
| JSON, 클래스 이름 포함 | 한 설정으로 여러 종류 | 클래스를 못 옮겨요. 목록을 관리해요 |
| 자바 직렬화 | 설정이 없어요 | 크고, 자바만 읽고, 위험해요 |

Spring Data Redis 4는 Jackson 3을 써요. 3.x에서 쓰던 `Jackson2JsonRedisSerializer`와 `GenericJackson2JsonRedisSerializer`는 4.0부터 지워질 예정이라, 이름에서 `2`가 빠진 새 클래스로 바꿔요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `GET 키` / `SET 키 값` | 읽기와 쓰기 | O(1) | 값이 크면 보내는 시간이 더 들어요 |
| `STRLEN 키` | 값의 바이트 수 | O(1) | 직렬화 크기를 견줄 때 |
| `HINCRBY 키 칸 수` | 칸의 숫자 더하기 | O(1) | 글자로 쓴 정수여야 해요 |
| `KEYS '*'` | 키 전부 나열 | O(전체 키) | 실습에서만. 운영에서는 `SCAN` |

### 스스로 확인하기

**핵심 세 문장**

1. Redis는 바이트만 알고, 뜻은 템플릿의 직렬화 규칙이 정해요.
2. 기본 `RedisTemplate`은 키까지 자바 직렬화로 바꿔서 CLI와 다른 프로그램이 못 찾아요.
3. 캐시의 값은 배포 중에 옛 코드와 새 코드가 함께 읽으니, 못 읽게 바꿀 때는 키의 모양 번호를 올려요.

**직접 바꿔 볼 과제**: `Untrusted.java`에서 허락하는 종류를 `BikeView.class` 대신 `"ch28."`로 시작하는 모든 클래스로 넓혀 보세요. 심은 값은 막힐까요? [[RD_연습문제#^ex-28|연습문제 28]] · [[RD_연습문제_해설#^sol-28|해설 28]]

**면접 질문**: "`RedisTemplate`과 `StringRedisTemplate`은 무엇이 다르고, 캐시 값의 직렬화는 어떻게 고르나요?" [[RD_면접_질문#^iv-28|면접 질문 28]]

- 꼬리 질문: 무중단 배포 중에 캐시에 담는 클래스의 칸 이름을 바꾸면 어떤 일이 생기나요?

**다음 장으로 넘어갈 기준**: 앱이 넣은 키를 CLI로 정확히 찾을 수 있으면 돼요. 이제 스프링이 키를 **대신 만들어 주는** `@Cacheable`을 봐요.

### 출처

- 템플릿, 직렬화 도구, 자바 직렬화의 위험: [Spring Data Redis, Working with Objects through RedisTemplate](https://docs.spring.io/spring-data/redis/reference/redis/template.html)
- 숫자로 읽을 수 없는 칸: [Redis, HINCRBY](https://redis.io/docs/latest/commands/hincrby/)
- 직접 실행: `app/roundtrip`, `ch28.FourShapes`, `ch28.Rolling`, `ch28.Untrusted`, `ch28.KotlinReadKt`. 시나리오 [[RD_검증_기록과_참고자료#^e01|E01]]. **증거의 수준**: Redis 8.2.13, Spring Data Redis 4.1.3, Lettuce 7.5.2, Jackson 3.1.8.

---

## 29장. @Cacheable이 붙었는데도 왜 매번 DB를 조회할까? ^rd-29

### 먼저 답부터

**캐시를 보는 것은 메서드가 아니라 그 앞에 선 대리 객체예요. 같은 객체 안에서 부르면 대리 객체를 거치지 않아서 캐시도 안 봐요.**

![[rd-29-1_대리인을_거쳐야_캐시를_봐요.svg]]

- 스프링은 `@Cacheable`이 붙은 빈 앞에 **대리 객체**(프록시)를 세워요. 캐시를 먼저 보고, 없을 때만 진짜 메서드를 불러요.
- 기본 설정은 **유효기간이 없고**, 지우기의 실패도 알려 주지 않아요.
- 실제로 쓴 키와 남은 시간은 CLI로 확인해요.

### 어떤 일이 있었나요

> 대여소 화면이 자전거 목록을 보여 주려고 `findAll`에서 `find`를 여러 번 불렀어요. `find`에는 `@Cacheable`이 붙어 있어요. 그런데 DB 조회 수가 하나도 줄지 않았어요. Redis에는 키가 아예 없었어요.

이 장을 마치면 캐시가 안 먹는 까닭을 순서대로 찾고, 위험한 기본값 다섯 가지를 바꿀 수 있어요.

### 실험 전에 정해요: 원본을 몇 번 불렀나

| 항목 | 이 장의 내용 |
|---|---|
| 메서드 | `find("A", "B17")`. 불릴 때마다 원본 횟수를 세요 |
| 바꾸는 것 | 부르는 자리: 같은 객체 안, 밖, 다른 빈 |
| 기대 결과 | 같은 것을 세 번 물으면 원본은 1번 |
| CLI로 볼 것 | 키의 정확한 글자, 남은 시간, 값의 모양 |

### 같은 객체 안의 호출은 캐시를 안 봐요

#### 실행 직전: findAll은 같은 객체의 find를 불러요

```java src=WhyEveryTime#self
@Component
public static class BikeQuery {
    @Cacheable(cacheNames = "bikes", key = "'{' + #tenant + ':' + #bike + '}'")
    public BikeView find(String tenant, String bike) {
        DB.incrementAndGet();                       // 원본을 부른 횟수
        return new BikeView(8, "HELD");
    }
    public List<BikeView> findAll(String tenant, List<String> bikes) {
        return bikes.stream().map(b -> find(tenant, b)).toList();   // this.find
    }
}
```

#### 실행 직후: 안에서 3번, 밖에서 1번

```text out=spring/WhyEveryTime
고른 CacheManager: RedisCacheManager
주입받은 BikeQuery의 진짜 종류: WhyEveryTime$BikeQuery$$...
같은 객체 안에서 세 번:  원본 3번, Redis의 키 없음
밖에서 세 번:            원본 1번, Redis의 키 lab05:v2:bikes::{A:B17}
다른 빈을 거쳐 세 번:    원본 0번
값 {"version":8,"state":"HELD"}, 남은 시간 30초
```

주입받은 빈의 진짜 종류가 `BikeQuery$$…`예요. 스프링이 상속해서 만든 대리 객체예요. `findAll` 안의 `find(…)`는 `this.find(…)`라서 이 대리 객체를 지나지 않아요. 진짜 객체는 자기 앞에 대리 객체가 있는 줄도 몰라요.

고치는 가장 쉬운 길은 **부르는 쪽을 다른 빈으로** 옮기는 거예요.

```java src=WhyEveryTime#apart
@Component
public static class StationQuery {
    final BikeQuery bikes;                          // 스프링이 넣어 준 것
    StationQuery(BikeQuery bikes) { this.bikes = bikes; }
    public List<BikeView> findAll(String tenant, List<String> ids) {
        return ids.stream().map(b -> bikes.find(tenant, b)).toList();
    }
}
```

> [!note]- 캐시가 안 먹을 때 보는 순서
> 1. `@EnableCaching`이 있나요? 없으면 표시는 아무 일도 안 해요.
> 2. `private`나 `final` 메서드인가요? 상속으로 만든 대리 객체가 끼어들 수 없어요.
> 3. 같은 객체 안에서 불렀나요?
> 4. `condition`이나 `unless`가 막았나요?
> 5. 키에 매번 달라지는 것(시각, 객체 주소)이 들어갔나요? CLI로 키를 봐요.
> 6. 고른 `CacheManager`가 정말 `RedisCacheManager`인가요? Redis 의존성이 빠지면 메모리 맵이 대신 들어와요.

### 실제 키는 네 조각이에요

![[rd-29-2_키가_만들어지는_순서.svg]]

`key`를 안 적으면 인자로 키를 만들어요. 인자가 같고 캐시 이름도 같으면, **다른 메서드의 값**이 나와요.

```java src=DefaultTraps#names
@Cacheable("names")
public String bikeName(String id)    { return "자전거 " + id; }
@Cacheable("names")                              // 같은 캐시 이름, 같은 인자
public String stationName(String id) { return "대여소 " + id; }
```

**결과: 대여소 이름을 물었는데 자전거 이름이 나왔어요**

```text out=spring/DefaultTraps lines=1-3
키 bikes::SimpleKey [A, B17], 남은 시간 -1
17번 자전거의 이름은 자전거 17, 17번 대여소의 이름도 자전거 17
없는 자전거를 두 번: 원본 1번, 저장된 값 64바이트
```

캐시 이름을 나누거나 `key`를 직접 적어요. 지역(테넌트)처럼 **답을 바꾸는 것은 모두** 키에 들어가야 해요. `{A:B17}`의 중괄호는 [[RD-10부_Redis_Cluster와_용량_확장#^rd-36|36장]]에서 쓰는 같은 자리 표시예요.

> [!quote]- 실행 기록 원본: 없는 값, unless, condition
> ```text out=spring/DefaultTraps lines=3-5
> 없는 자전거를 두 번: 원본 1번, 저장된 값 64바이트
> unless로 null을 안 담으면: 원본 2번
> condition이 거짓이면: 원본 2번
> ```
> 기본은 null도 저장해요. 없는 자전거를 거듭 물을 때 원본을 지켜 주지만([[RD-5부_캐시_설계와_데이터_정합성#^rd-19|19장]]), 유효기간이 없으면 나중에 생긴 자전거가 영영 "없음"이에요. `unless`는 메서드를 부른 **뒤에** 결과를 보고, `condition`은 부르기 **전에** 인자를 봐요.

### 기본값 다섯 가지를 바꿔요

```java src=CacheConfig#config
@Bean
RedisCacheManager cacheManager(RedisConnectionFactory redis) {
    var writer = RedisCacheWriter.create(redis, w -> w
            .immediateWrites()  // 쓰고 지우는 것을 기다려요
            .batchStrategy(BatchStrategies.scan(500)));  // 비울 때 나눠 훑어요
    var bikes = RedisCacheConfiguration.defaultCacheConfig()
            .prefixCacheNameWith("lab05:v2:")  // 우리 앱, 값의 모양 번호
            .entryTtl(Duration.ofSeconds(30))
            .serializeValuesWith(fromSerializer(
                    new JacksonJsonRedisSerializer<>(BikeView.class)));
    return RedisCacheManager.builder(writer)
            .withCacheConfiguration("bikes", bikes)
            .disableCreateOnMissingCache()  // 모르는 이름은 오류로
            .build();
}
```

| 정하는 것 | 기본값 | 이 책의 선택과 까닭 |
|---|---|---|
| 유효기간 | 없음(-1) | 30초. 지우기에 실패해도 언젠가 고쳐져요 |
| 값의 모양 | 자바 직렬화 | JSON, 종류 고정. [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-28\|28장]] |
| 쓰기와 지우기 | 기다리지 않음 | `immediateWrites()`. 실패가 보여요 |
| 통째로 비우기 | `KEYS` 한 번 | `scan(500)`. 다른 요청을 덜 막아요 |
| 모르는 캐시 이름 | 새로 만듦 | 오류. 오타를 켤 때 찾아요 |

> [!quote]- 실행 기록 원본: 유효기간이 늘어나는 설정, 비우는 두 방법
> ```java src=IdleAndClear#idle
> var thirty = RedisCacheConfiguration.defaultCacheConfig()
>         .entryTtl(Duration.ofSeconds(30));          // 넣은 때부터 30초
> var idle = thirty.enableTimeToIdle();               // 읽을 때마다 다시 30초
> ```
> ```text out=spring/IdleAndClear
> 넣은 때부터 (TTL): 1.5초 뒤 읽고 나서 남은 시간 28.5초쯤
> 읽을 때마다 (TTI): 1.5초 뒤 읽고 나서 남은 시간 30초 가까이
> 통째로 비우기, 기본값: [keys 1번, unlink 32번], 남은 키 0
> 통째로 비우기, scan(500): [scan 4번, unlink 4번], 남은 키 0
> ```
> `enableTimeToIdle()`은 읽을 때마다 시간을 다시 30초로 늘려요. 자주 읽히는 옛값은 영영 안 사라질 수 있어서, 캐시에는 보통 안 켜요. "통째로 비우기"는 키 2,000개를 비울 때 실제로 나간 명령이에요. 어느 쪽이든 키를 전부 훑으니 요청마다 `allEntries = true`를 쓰지 않아요.

### 일부러 깨 봐요: Redis가 꺼진 동안 지웠어요

![[rd-29-3_꺼졌을_때_읽기와_지우기.svg]]

기본 설정에서 `@CacheEvict`는 답을 기다리지 않아요. Redis가 꺼져 있어도 **아무 오류 없이** 끝났어요. 지우기 명령은 앱의 메모리에서 기다리다가, 앱이 재시작하자 함께 사라졌어요. 옛값은 그대로였고요.

**결과: 그사이 앱이 재시작한 경우**

```text out=spring/RedisDown lines=5-7
아무 설정 없이, 그사이 앱이 재시작
   지우기: 오류 없이 끝남
   Redis가 돌아온 뒤 남은 값: 그대로 있음
```

읽기와 지우기의 실패는 다르게 다뤄요. 읽기는 원본이 대신 답하면 되지만, 지우기를 삼키면 옛값이 남은 줄 몰라요.

```java src=RedisDown#onerror lines=5-15
    @Override public CacheErrorHandler errorHandler() {
        return new SimpleCacheErrorHandler() {
            // 읽기와 넣기의 실패는 "캐시에 없음"으로 쳐요. 원본이 대신 답해요
            @Override public void handleCacheGetError(
                    RuntimeException e, Cache c, Object key) { }
            @Override public void handleCachePutError(
                    RuntimeException e, Cache c, Object key, Object v) { }
            // 지우기의 실패는 그대로 던져요. 삼키면 옛값이 남은 줄 몰라요
        };
    }
}
```

지우기 오류를 드러내도 옛값은 여전히 남아 있어요. 다시 지우는 일은 [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-30|30장]]의 Outbox가 맡아요. 원본으로 몰리는 양의 한도는 [[RD-11부_관측과_성능과_보호와_운영#^rd-42|42장]]에서 정해요.

> [!quote]- 실행 기록 원본: 설정 네 가지
> ```text out=spring/RedisDown
> 아무 설정 없이
>    읽기:   오류 RedisCommandTimeoutException, 원본 0번
>    지우기: 오류 없이 끝남
>    Redis가 돌아온 뒤 남은 값: 없음
> 아무 설정 없이, 그사이 앱이 재시작
>    지우기: 오류 없이 끝남
>    Redis가 돌아온 뒤 남은 값: 그대로 있음
> 쓰기를 기다리게 (immediateWrites)
>    읽기:   오류 RedisCommandTimeoutException, 원본 0번
>    지우기: 오류 RedisCommandTimeoutException
>    Redis가 돌아온 뒤 남은 값: 그대로 있음
> 읽기 오류는 넘기기
>    읽기:   BikeView[version=8, state=HELD], 원본 1번
>    지우기: 오류 RedisCommandTimeoutException
>    Redis가 돌아온 뒤 남은 값: 그대로 있음
> ```

### sync = true는 Redis 캐시에서 혼자 못 합쳐요

![[rd-29-4_sync만으로는_안_합쳐져요.svg]]

[[RD-6부_카운터와_멱등성과_분산_락#^rd-20|20장]]에서 몰린 요청을 하나로 합쳤어요. `sync = true`가 그 일을 해 줄 것 같지만, 이 버전의 Redis 캐시는 **캐시 잠금을 켰을 때만** 합쳐요. 그 잠금은 키마다가 아니라 캐시 이름마다 하나예요.

> [!quote]- 코드와 실행 기록: 캐시 잠금의 값
> ```java src=SyncTrue#lock
> @Bean
> RedisCacheManager cacheManager(RedisConnectionFactory redis) {
>     var writer = RedisCacheWriter.create(redis, w -> w.enableLocking());
>     return RedisCacheManager.builder(writer).build();
> }
> ```
> ```text out=spring/SyncTrue lines=5-7
> 서로 다른 자전거 다섯 대를 함께
>    잠금 없이: 0.5초 안,  캐시 잠금: 1.0초
> 잠금 키 [bikes~lock], 남은 시간 -1 (-1은 기한 없음)
> ```
> 서로 다른 자전거 다섯 대도 차례로 읽느라 1초를 넘겼어요. 잠금에는 유효기간도 없어서, 잡은 앱이 죽으면 `bikes~lock`이 남아 모두 기다려요. 자전거마다 합치려면 [[RD-6부_카운터와_멱등성과_분산_락#^rd-20|20장]]처럼 직접 만들거나, Caffeine을 앞에 둬요([[RD-12부_공공자전거_서비스_통합_설계#^rd-46|46장]]).

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"읽기만 하고<br/>몇 초 늦어도 되나?"} -->|네| B["@Cacheable<br/>TTL, JSON, 키를 정함"]
    A -->|아니요| C["원본을 읽어요"]
    B --> D{"바꿀 때<br/>바로 보여야 하나?"}
    D -->|TTL이면 충분| E["그대로"]
    D -->|네| F["커밋 뒤 지우기<br/>30장"]
```

| 표시 | 하는 일 | 조심할 것 |
|---|---|---|
| `@Cacheable` | 있으면 돌려주고, 없으면 불러서 넣어요 | 메서드가 안 불릴 수 있어요. 다른 일을 하면 안 돼요 |
| `@CachePut` | 언제나 부르고 결과를 넣어요 | 동시에 바꾸면 옛값이 이길 수 있어요. [[RD-5부_캐시_설계와_데이터_정합성#^rd-18\|18장]] |
| `@CacheEvict` | 부른 뒤 지워요 | 메서드가 오류로 끝나면 안 지워요 |

버전으로 옛값을 막는 [[RD-5부_캐시_설계와_데이터_정합성#^rd-18|18장]]의 방법은 이 표시들로 표현할 수 없어요. 옛값이 문제가 되는 자리는 `StringRedisTemplate`과 Lua로 직접 써요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `SET 키 값 PX 밀리초` | 캐시에 넣기 | O(1) | TTL이 없으면 `PX`가 빠져요 |
| `DEL 키` / `UNLINK 키` | 지우기 | 키마다 O(1), 큰 값의 `DEL`은 O(원소 수) | 통째로 비울 때는 `UNLINK`가 나갔어요 |
| `SCAN 자리 MATCH 모양 COUNT 500` | 나눠 훑기 | 한 번에 O(1), 다 훑으면 O(전체 키) | 다른 앱의 키도 훑어요 |
| `TTL 키` | 남은 시간 | O(1) | -1은 기한 없음, -2는 키 없음 |

### 스스로 확인하기

**핵심 세 문장**

1. `@Cacheable`은 대리 객체가 하는 일이라, 같은 객체 안에서 부르면 캐시를 안 봐요.
2. 기본값은 기한 없음, 자바 직렬화, 기다리지 않는 지우기라서 바꿔야 해요.
3. 읽기 실패는 원본으로 넘기고, 지우기 실패는 꼭 드러내요.

**직접 바꿔 볼 과제**: `CacheConfig.java`에서 `.immediateWrites()`를 빼고 `WhyEveryTime`을 여러 번 돌려 보세요. "밖에서 세 번"의 원본 횟수가 늘 1일까요? [[RD_연습문제#^ex-29|연습문제 29]] · [[RD_연습문제_해설#^sol-29|해설 29]]

**면접 질문**: "`@Cacheable`을 붙였는데 캐시가 동작하지 않을 때 무엇을 확인하나요?" [[RD_면접_질문#^iv-29|면접 질문 29]]

- 꼬리 질문: Redis가 꺼졌을 때 `@CacheEvict`가 실패하면 앱은 어떻게 알 수 있나요?

**다음 장으로 넘어갈 기준**: CLI에서 자기 캐시의 키, 모양, 남은 시간을 말할 수 있으면 돼요. 이제 DB의 **트랜잭션**과 함께 써요.

### 출처

- 대리 객체와 같은 객체 안의 호출: [Spring Framework, Declarative Annotation-based Caching](https://docs.spring.io/spring-framework/reference/integration/cache/annotations.html)
- Redis 캐시의 기본값, 캐시 단위의 잠금, 비우는 방법: [Spring Data Redis, Redis Cache](https://docs.spring.io/spring-data/redis/reference/redis/redis-cache.html)
- 기다리지 않는 쓰기와 `sync`의 동작은 Spring Data Redis 4.1.3의 `DefaultRedisCacheWriter`와 `RedisCache` 소스에서도 확인했어요.
- 직접 실행: `ch29.WhyEveryTime`, `ch29.DefaultTraps`, `ch29.IdleAndClear`, `ch29.RedisDown`, `ch29.SyncTrue`. 시나리오 [[RD_검증_기록과_참고자료#^e02|E02]]. **증거의 수준**: 스프링 부트 4.1.3 한 버전. 다른 버전에서는 같은 실험을 다시 돌려 봐요.

---

## 30장. 트랜잭션 안에서 Redis에 쓰면 DB와 함께 취소될까? ^rd-30

### 먼저 답부터

**아니요. Redis에 쓴 것은 그 자리에서 끝나요. DB가 되돌아가도 Redis는 되돌아가지 않아요.**

![[rd-30-1_Redis는_함께_취소되지_않아요.svg]]

- DB의 **커밋**이 "정말 바뀌었다"를 정해요. Redis에는 커밋이 **끝난 다음** 알려요.
- 커밋과 알리기 사이에 앱이 죽으면 알림이 빠져요. 그래서 할 일을 **DB에 함께 적어 둬요**.
- 적어 둔 일은 두 번 알려질 수 있어서, 버전으로 옛것을 막아요.

### 어떤 일이 있었나요

> U1이 B17을 빌리려다 결제에 실패했어요. DB의 승인은 깨끗이 취소됐어요. 그런데 앱 화면에는 B17이 계속 "대여 중"이에요. 코드를 보니 `@Transactional` 메서드 안에서 Redis에 상태를 쓰고 있었어요. 함께 취소될 줄 알았던 거예요.

이 장을 마치면 커밋과 Redis 쓰기의 순서를 정하고, 그 틈에서 앱이나 Redis가 멈춰도 결국 맞춰지게 할 수 있어요.

### 실험 전에 정해요: B17을 v7에서 v8로

| 항목 | 이 장의 내용 |
|---|---|
| 원본 | MySQL의 `bike`, 버전 7 AVAILABLE |
| 사본 | Redis의 `7:AVAILABLE` |
| 하는 일 | B17을 v8 HELD로 바꾸고 결제 |
| 깨는 자리 | 결제 실패, 커밋 직후 앱 종료, Redis 멈춤 |
| 지켜야 할 것 | Redis가 원본보다 앞서지 않고, 결국 같아져요 |

### 안에서 쓰면 없던 대여가 남아요

#### 실행 직전: 쓰는 자리만 달라요

```java src=RolledBack#inside
@Transactional
public void inside(boolean fail) {
    hold();
    redis.opsForValue().set(KEY, "8:HELD");  // 트랜잭션 안에서 바로 써요
    if (fail) throw new IllegalStateException("결제 실패");
}
```

**커밋되면 하라고 맡기는 쪽**

```java src=RolledBack#after
@Transactional
public void after(boolean fail) {
    hold();
    events.publishEvent(new Changed("8:HELD"));         // 커밋되면 하라고 맡겨요
    if (fail) throw new IllegalStateException("결제 실패");
}
```

**커밋된 다음 불리는 리스너**

```java src=RolledBack#listener
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
public void write(Changed e) { redis.opsForValue().set(KEY, e.view()); }
```

#### 실행 직후: 결제가 실패했을 때 Redis가 달라요

```text out=spring/RolledBack lines=1-4
트랜잭션 안에서 쓰기,  뒤에서 실패:  원본 7:AVAILABLE   Redis 8:HELD
트랜잭션 안에서 쓰기,  끝까지 성공:  원본 8:HELD        Redis 8:HELD
커밋 뒤에 쓰기,        뒤에서 실패:  원본 7:AVAILABLE   Redis 7:AVAILABLE
커밋 뒤에 쓰기,        끝까지 성공:  원본 8:HELD        Redis 8:HELD
```

`@TransactionalEventListener`는 커밋이 된 다음에 불려요. 되돌아가면 불리지 않아요. 그래서 없던 일이 Redis에 남지 않아요.

그런데 이번에는 Redis가 끊기면 어떨까요?

**결과: 커밋 뒤에 쓰기가 실패해도 부른 쪽은 성공으로 알아요**

```text out=spring/RolledBack lines=5-6
트랜잭션 안에서 쓰기, Redis 끊김: 원본 7:AVAILABLE  Redis 7:AVAILABLE  답은 오류
커밋 뒤에 쓰기,       Redis 끊김: 원본 8:HELD       Redis 7:AVAILABLE  답은 성공
```

안에서 쓰는 쪽은 캐시 때문에 **대여까지 실패**했어요. 커밋 뒤에 쓰는 쪽은 대여는 됐지만, Redis가 v7에 머물렀는데 아무도 몰라요. 리스너의 오류는 로그에만 남아요.

![[rd-30-2_실패하는_자리마다.svg]]

### @CacheEvict도 커밋보다 먼저 지울 수 있어요

`@Transactional` 메서드가 `@CacheEvict`가 붙은 메서드를 부르면, 지우기는 **안쪽 메서드가 끝날 때** 일어나요. 바깥 트랜잭션은 아직 커밋 전이에요. 그 사이에 누가 물으면 원본의 옛값을 읽어 캐시에 다시 넣어요([[RD-5부_캐시_설계와_데이터_정합성#^rd-18|18장]]).

**결과: 커밋 직전에 캐시가 이미 비어 있었어요**

```text out=spring/EvictOrder
그냥
   커밋하기 직전: 캐시에 값이 없음
   커밋한 뒤:     캐시에 값이 없음
transactionAware()
   커밋하기 직전: 캐시에 옛값이 남아 있음
   커밋한 뒤:     캐시에 값이 없음
```

> [!note]- 코드: 커밋 뒤로 미루는 설정
> ```java src=EvictOrder#aware
> var writer = RedisCacheWriter.create(redis, w -> w.immediateWrites());
> var builder = RedisCacheManager.builder(writer);
> if (env.matchesProfiles("aware"))
>     builder.transactionAware();             // 넣기와 지우기를 커밋 뒤로 미뤄요
> ```
> `transactionAware()`는 넣기와 지우기를 커밋 뒤로 미뤄요. 되돌아가면 하지 않아요. 커밋 뒤에 실패하면 다시 해 주지는 않으니, 위 표의 "커밋 뒤에"와 같은 틈이 남아요.

### Redis의 트랜잭션은 DB의 트랜잭션이 아니에요

[[RD-4부_여러_명령을_정확하게_실행하기#^rd-13|13장]]의 `MULTI`와 `EXEC`를 스프링에서 쓸 때는 **같은 연결**이 필요해요. 템플릿은 부를 때마다 연결을 새로 빌리니, 따로 부르면 `EXEC` 혼자 다른 연결로 가요.

![[rd-30-4_답을_아는_때.svg]]

> [!quote]- 코드와 실행 기록: SessionCallback과 DB 트랜잭션에 묶기
> ```java src=RedisTransaction#session
> List<Object> all = redis.execute(new SessionCallback<>() {
>     @Override
>     public <K, V> List<Object> execute(RedisOperations<K, V> same) {
>         @SuppressWarnings("unchecked") var ops = (StringRedisTemplate) same;
>         ops.multi();                                       // 한 연결에 묶여요
>         Long now = ops.opsForValue().increment(A);  // 아직 답이 없어서 null
>         ops.opsForValue().decrement(B);
>         say("   exec 전에 받은 값: %s", now);
>         return ops.exec();                                 // 답이 여기서 한꺼번에
>     }
> });
> ```
> ```text out=spring/RedisTransaction
> 템플릿에서 multi, exec를 따로 부르기: 오류 RedisCommandExecutionException
> SessionCallback 안에서
>    exec 전에 받은 값: null
>    exec의 답 목록: [1, -1]
> DB 트랜잭션에 묶으면
>    increment의 답 null, 이어서 읽으면 7
>    커밋한 뒤 8
>    되돌린 뒤 8
> ERROR TransactionSynchronizationUtils TransactionSynchronization.afterCompletion threw exception
>    커밋 직전에 Redis가 끊기면: DB 커밋됨, 원본은 8, Redis는 그대로 7
> ```
> `setEnableTransactionSupport(true)`를 켜면 쓰기를 모았다가 DB 커밋 뒤에 `EXEC`를 보내요. 되돌리면 `DISCARD`예요. 읽기는 따로 나가서, 방금 더한 값이 아니라 7이 보여요. 마지막 줄은 DB가 커밋된 **뒤에** `EXEC`가 실패한 경우예요. 묶는다고 해서 둘이 함께 성공하거나 함께 실패하지는 않아요.

### 할 일을 같은 커밋에 적어 둬요

![[rd-30-3_적어_둔_줄이_이어서_알려요.svg]]

알릴 일을 **같은 트랜잭션**에서 표에 한 줄 적어요. 이 표를 **Outbox**(보낼 편지함)라고 해요. 승인이 커밋되면 줄도 반드시 있고, 되돌아가면 줄도 없어요. 다른 일꾼이 줄을 읽어 Redis에 알리고, 알린 다음 표시해요. 동시성 교재의 [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-28|28장]]에서 Kafka로 보낼 때 쓴 방법과 같아요.

```java src=Outbox#add
/** 업무를 바꾼 트랜잭션 안에서만 부를 수 있어요. 밖에서 부르면 오류예요. */
@Transactional(propagation = Propagation.MANDATORY)
public void add(Bike b) {
    db.sql("""
            INSERT INTO outbox (tenant_id, bike_id, version_no, bike_state)
            VALUES (?, ?, ?, ?)
            """).params(b.tenant(), b.id(), b.version(), b.state()).update();
}
```

**적어 둔 줄을 옮기는 일꾼**

```java src=OutboxRelay#relay
/** 한 묶음을 옮기고, 옮긴 수를 돌려줘요. */
public int once() {
    Integer moved = tx.execute(status -> {
        int done = 0;
        for (var row : outbox.waiting(MOST)) {
            try { cache.changed(row.bike()); }  // 1. Redis에 새 버전을 알리고
            //    안 되면 표시하지 않고 멈춰요
            catch (DataAccessException redisDown) {
                log.warn("남겨 두고 다음에 다시 해요: {}", redisDown.getMessage());
                break;
            }
            outbox.published(row.id());                 // 2. 그다음 표시해요
            done++;
        }
        return done;
    });
    return moved;
}
```

> [!note]- 코드: 줄을 집는 SQL과 Redis에 알리는 부분
> ```java src=Outbox#take
> /** 아직 안 알린 것을 오래된 순서로 집어요. 다른 서버가 쥔 줄은 건너뛰어요. */
> List<Row> waiting(int most) {
>     return db.sql("""
>             SELECT id, tenant_id, bike_id, version_no, bike_state FROM outbox
>             WHERE published_at IS NULL ORDER BY id LIMIT ?
>             FOR UPDATE SKIP LOCKED
>             """).param(most).query((r, n) -> new Row(r.getLong(1),
>                 new Bike(r.getString(2), r.getString(3), r.getInt(4), r.getString(5)))).list();
> }
> ```
> `SKIP LOCKED`는 다른 서버가 쥔 줄을 건너뛰어, 서버가 여러 대여도 같은 줄을 동시에 집지 않게 해요.
> ```java src=SharedCache#changed
> /** 원본이 바뀐 것이 확정된 뒤에 불러요. 여러 번, 뒤섞여 불러도 옛 버전은 못 이겨요. */
> public String changed(Bike b) {
>     String said = call(b, "advance");
>     if (said.equals("NEED_REBUILD")) said = call(b, "seed");
>     call(b, "fill", b.state());
>     redis.convertAndSend(channel(b.tenant()), b.id() + " " + b.version());
>     return said;
> }
> ```
> `guard.lua`는 [[RD-5부_캐시_설계와_데이터_정합성#^rd-18|18장]]에서 만든 스크립트예요. 더 새 버전이 이미 있으면 옛것을 버려요.

### 일부러 깨 봐요: 커밋 직후에 앱을 죽여요

**결과: 앱이 죽어도 줄이 남아서 새 앱이 이어 가요**

```text out=spring/OutboxCrash lines=1-3
처음                       원본 7:AVAILABLE, 안 알린 일 0건, Redis 7:AVAILABLE
커밋 직후 앱이 죽음(137)   원본 8:HELD, 안 알린 일 1건, Redis 7:AVAILABLE
새 앱이 남은 줄을 알림     원본 8:HELD, 안 알린 일 0건, Redis 8:HELD
```

이번에는 Redis를 멈춰 놓고 반납과 다음 승인을 했어요. 둘 다 성공해요. 원본만 보고 정하기 때문이에요.

**결과: Redis가 돌아오면 밀린 v9와 v10을 알리고, 옛것을 또 알려도 v10이 남아요**

```text out=spring/OutboxCrash lines=4-8
Redis가 멈춘 동안: 반납해서 버전 9, U2의 승인 201 R2 버전 10, 알린 일 0건
Redis가 돌아온 직후        원본 10:HELD, 안 알린 일 2건, Redis null
다시 알린 뒤               원본 10:HELD, 안 알린 일 0건, Redis 10:HELD
이미 알린 8과 9를 또 알리면: 2건 보냄
또 알린 뒤                 원본 10:HELD, 안 알린 일 0건, Redis 10:HELD
```

`Redis가 돌아온 직후`에 값이 비어 있는 것이 재미있어요. 알리기는 제한 시간을 넘겨 실패로 끝났지만, 명령은 멈춰 있던 Redis에 **이미 도착해** 있었어요. 풀리자마자 버전을 9로 올리고 옛 사본을 지운 거예요. 앱은 실패로 알고 줄을 남겨 뒀고, 다시 알려도 버전이 지켜 줘서 괜찮아요. "답을 못 받음"은 [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-31|31장]]에서 더 봐요.

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"Redis의 값이 잠시<br/>틀려도 되나?"} -->|TTL까지 괜찮아요| B["커밋 뒤에 지우기<br/>transactionAware 또는 리스너"]
    A -->|꼭 알려야 해요| C["Outbox<br/>+ 버전으로 막기"]
    A -->|한순간도 안 돼요| D["Redis에 두지 말고<br/>원본에서 판정"]
```

| 방법 | 얻는 것 | 비용 |
|---|---|---|
| 커밋 뒤에 지우기 | 코드 몇 줄 | 실패하면 TTL까지 옛값 |
| Outbox | 빠지지 않아요 | 표 하나, 일꾼 하나, 조금 늦음, 중복을 견디는 코드 |
| DB 변경 기록 읽기(CDC) | 앱 코드가 안 바뀌어요 | 따로 돌릴 시스템 |

이 장에서 스프링이 대신 보낸 명령이에요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `MULTI` … `EXEC` | 모아서 한 번에 | 안의 명령들의 합 | 답은 `EXEC` 뒤에 와요 |
| `DISCARD` | 모은 것을 버림 | O(모은 명령 수) | 이미 실행된 것을 되돌리지는 못해요 |
| `EVALSHA 지문 키 수 …` | 버전 확인과 쓰기를 함께 | 스크립트에 따라 | 이 책의 `guard.lua`는 키 두 개, O(1) |
| `PUBLISH 채널 글` | 바뀌었다고 방송 | O(구독 연결 수) | 안 들은 서버가 있을 수 있어요. [[RD-7부_알림과_저장된_메시지#^rd-24\|24장]] |

### 스스로 확인하기

**핵심 세 문장**

1. DB 트랜잭션이 되돌아가도 Redis에 쓴 것은 남으니, 커밋 뒤에 써요.
2. 커밋 뒤의 쓰기는 앱이 죽거나 Redis가 꺼지면 조용히 빠져요.
3. 할 일을 같은 커밋에 적어 두면 빠지지 않고, 두 번 알려지는 것은 버전이 막아요.

**직접 바꿔 볼 과제**: `OutboxRelay.java`에서 "표시하기"를 "알리기"보다 먼저 하도록 순서를 바꿔 보세요. Redis가 멈춘 동안의 v9와 v10은 어떻게 될까요? [[RD_연습문제#^ex-30|연습문제 30]] · [[RD_연습문제_해설#^sol-30|해설 30]]

**면접 질문**: "DB와 Redis를 함께 바꿀 때 둘을 어떻게 맞추나요?" [[RD_면접_질문#^iv-30|면접 질문 30]]

- 꼬리 질문: `@TransactionalEventListener`로 충분하지 않은 때는 언제인가요?

**다음 장으로 넘어갈 기준**: 커밋 전, 커밋 직후, 알린 뒤에 각각 죽으면 무엇이 남는지 말할 수 있으면 돼요. 이제 그 모든 명령이 지나가는 **연결**을 봐요.

### 출처

- 커밋에 맞춘 이벤트: [Spring Framework, Transaction-bound Events](https://docs.spring.io/spring-framework/reference/data-access/transaction/event.html)
- 템플릿의 트랜잭션 지원과 읽기가 따로 나가는 것: [Spring Data Redis, Redis Transactions](https://docs.spring.io/spring-data/redis/reference/redis/transactions.html)
- 직접 실행: `ch30.RolledBack`, `ch30.EvictOrder`, `ch30.RedisTransaction`, `ch30.OutboxCrash`, `app/service`. 시나리오 [[RD_검증_기록과_참고자료#^e04|E04]]. **증거의 수준**: MySQL 8.4.13과 Redis 8.2.13, 앱 프로세스를 실제로 강제 종료했어요. CDC는 이 책에서 돌려 보지 않았어요.

---

## 31장. 연결 풀과 비동기 처리는 언제 필요할까? ^rd-31

### 먼저 답부터

**짧은 명령은 연결 하나를 모두가 함께 써도 돼요. 기다리는 명령, 트랜잭션, 구독처럼 연결을 붙잡는 일에만 풀이 필요해요.**

![[rd-31-1_함께_쓰는_연결과_따로_쓰는_연결.svg]]

- Lettuce는 답을 기다리지 않고 다음 명령을 보낼 수 있어서, 연결 하나로 여러 스레드의 일을 나를 수 있어요.
- 시간 제한은 **기다림을 멈추는 것**이지, 보낸 명령을 거두는 것이 아니에요.
- 연결이 끊기면 Lettuce는 답을 못 받은 명령을 **저절로 다시 보내요**.

### 어떤 일이 있었나요

> 트래픽이 늘자 누군가 Redis 연결 풀을 8에서 200으로 키웠어요. 빨라지지 않았어요. 며칠 뒤 네트워크가 잠깐 흔들렸는데, 대여 횟수를 세는 카운터가 실제보다 많아졌어요. 앱은 한 번씩만 불렀다고 해요.

이 장을 마치면 연결이 몇 개 필요한지 까닭을 대고, 답을 못 받은 명령을 안전하게 다룰 수 있어요.

### 실험 전에 정해요: 스레드 200개가 한 연결로

| 항목 | 이 장의 내용 |
|---|---|
| 하는 일 | 스레드 200개가 `GET`을 50번씩, 모두 10,000번 |
| 세는 것 | `CLIENT LIST`에 보이는 앱의 연결 수 |
| 섞어 볼 것 | 1초를 기다리는 `BLPOP` |
| 끊어 볼 것 | 요청은 가고 답만 사라지는 길 |
| 기대 결과 | 짧은 명령은 연결 1개로 충분해요 |

### 짧은 명령에는 연결 하나면 돼요

#### 실행 직전: 풀을 켜지 않았어요

스프링의 `RedisConnection`은 부를 때마다 빌리는 **겉옷**이고, 그 안에서 Lettuce의 **진짜 연결** 하나를 함께 써요. 겉옷이 200개여도 Redis에는 연결이 하나예요.

#### 실행 직후: 10,000번에 연결 1개

```text out=spring/OneConnection lines=1-3
스레드 200개가 GET 10,000번: Redis에 열린 연결 1개
Lettuce의 한 연결에서 BLPOP 1초와 GET을 함께: GET이 1.0초 걸림
스프링 템플릿으로 BLPOP 10개와 GET을 함께: GET은 0.1초 안, 열린 연결 11개
```

한 연결에 `BLPOP`을 섞으면 위험해요. Redis는 한 연결의 명령을 **순서대로** 답해서, 뒤에 보낸 `GET`이 1초를 기다렸어요. 스프링 템플릿은 이것을 알고, 기다리는 명령에 연결을 따로 열어 줬어요.

> [!note]- 무엇이 연결을 따로 쓰나요
> | 하는 일 | 까닭 |
> |---|---|
> | `BLPOP`, `XREAD BLOCK` | 답이 올 때까지 뒤의 명령이 막혀요 |
> | `MULTI`, `WATCH` | 남의 명령이 사이에 끼어들어요 |
> | 구독 | 그 연결은 소식을 받는 데만 써요 |
> | 스프링의 `executePipelined` | 묶는 동안 답을 모아 둬야 해요 |
>
> 연결 하나로 부족해지는 때도 있어요. 큰 값을 받는 동안에는 작은 답도 뒤에서 기다려요. 그때는 큰 값을 줄이는 것이 먼저예요([[RD-10부_Redis_Cluster와_용량_확장#^rd-39|39장]]).

### 풀은 따로 쓰는 연결의 개수를 정해요

```java src=OneConnection#pool
var four = new GenericObjectPoolConfig<StatefulConnection<?, ?>>();
four.setMaxTotal(4);                                  // 따로 쓰는 연결은 넷까지
four.setMaxWait(Duration.ofMillis(300));              // 빌리려고 기다리는 한도
var pooled = LettucePoolingClientConfiguration.builder().poolConfig(four).build();
```

**결과: 넷까지 열 수 있는데 BLPOP은 셋만 됐어요**

```text out=spring/OneConnection lines=4-5
풀이 4개일 때 BLPOP 10개: {끝까지 기다림=3, 오류 NoSuchElementException=7}
풀이 4개여도 함께 쓰는 연결의 GET 10개: [GET 성공]
```

함께 쓰는 연결도 풀에서 하나를 빌려 계속 쥐고 있어서예요. 나머지 일곱은 0.3초를 기다리다 못 빌렸어요. 짧은 `GET`은 풀이 꽉 차도 문제없어요.

스프링 부트는 `commons-pool2`가 있으면 풀을 저절로 켜요. 기본은 **최대 8개, 빌리기는 끝없이 기다림**(-1)이에요. 그래서 기다리는 한도를 꼭 정해요.

### Java 21의 가상 스레드는 풀 앞에서 모두 멈출 수 있어요

채팅방 14개가 가상 스레드로 저마다 1초씩 `BLPOP`을 기다리게 했어요. 풀은 스프링 부트의 기본값처럼 8개, 빌리는 한도는 없어요.

**결과: 가상 스레드로 바꾸자 하나도 끝나지 않았어요**

```text out=spring/Pinned
보통 스레드:                       5초 뒤 끝난 방 14개, 못 빌린 방 0개, 소식 없는 방 0개
가상 스레드:                       5초 뒤 끝난 방 0개, 못 빌린 방 0개, 소식 없는 방 14개
가상 스레드, 빌리기 0.3초까지:     5초 뒤 끝난 방 7개, 못 빌린 방 7개, 소식 없는 방 0개
가상 스레드, 7개씩만 들여보냄:     5초 뒤 끝난 방 14개, 못 빌린 방 0개, 소식 없는 방 0개
```

![[rd-31-5_서로_기다려서_모두_멈춰요.svg]]

가상 스레드는 코어 수만큼의 **진짜 스레드**에 번갈아 올라타요. 보통은 기다릴 때 내려와요. 그런데 `commons-pool2`는 `synchronized`로 줄을 세우고, Java 21에서는 그 안에서 기다리면 **내려오지 못해요**. 네 자리가 모두 "연결을 기다리는 방"으로 찼고, 연결을 만들던 일곱 방은 다시 올라탈 자리가 없었어요.

오류도 로그도 없이 멈춰요. 빌리는 한도를 두거나, 풀에서 빌릴 수 있는 수만큼만 들여보내요. 이 묶임은 Java 24에서 없어졌다고 해요(JEP 491). 이 책은 21에서만 돌려 봤어요.

> [!note]- 코드: 풀보다 적게만 들여보내기
> ```java src=Pinned#rooms
> // 풀보다 적게만 들여보내기
> var gate = new Semaphore(how.equals("gate") ? 7 : 1_000);
> var done = new AtomicInteger(); var refused = new AtomicInteger();
> for (int i = 0; i < 14; i++) {
>     String room = "room:" + i;
>     threads.submit(() -> {
>         gate.acquireUninterruptibly();
>         try { redis.opsForList().leftPop(room, Duration.ofSeconds(1)); done.incrementAndGet(); }
>         catch (Exception full) { refused.incrementAndGet(); }
>         finally { gate.release(); }
>     });
> }
> ```
> 코어 4개인 서버와 같게 하려고, 가상 스레드가 쓸 진짜 스레드를 4개로 정하고 돌렸어요. 코어가 더 많으면 기다리는 방이 그만큼 많아질 때 멈춰요.

### 시간 제한을 넘어도 명령은 실행돼요

![[rd-31-4_시간_제한은_세_곳.svg]]

답만 사라지게 하고 `INCR`을 불렀어요. 앱은 오류를 받았으니 한 번 더 불렀고요.

**결과: 두 번 다 오류인데 값은 2예요**

```text out=spring/UnknownResult lines=1-2
답이 사라진 INCR: 오류 RedisCommandTimeoutException, Redis의 값 1
앱이 한 번 더:     오류 RedisCommandTimeoutException, Redis의 값 2
```

제한 시간을 넘긴 것은 **실패가 아니라 모름**이에요. 두 번 해도 괜찮은 명령(`SET`, `DEL`, 버전을 견주는 Lua)은 다시 보내고, 더하기처럼 쌓이는 명령은 요청 번호로 한 번만 되게 해요([[RD-6부_카운터와_멱등성과_분산_락#^rd-21|21장]], [[RD-6부_카운터와_멱등성과_분산_락#^rd-22|22장]]).

Lettuce의 기본 명령 시간 제한은 **60초**예요. 그대로 두면 Redis가 멈췄을 때 요청이 모두 1분씩 매달려요. 앱의 응답 목표보다 짧게 정해요([[RD-11부_관측과_성능과_보호와_운영#^rd-42|42장]]).

### 일부러 깨 봐요: 한 번 불렀는데 두 번 실행됐어요

![[rd-31-2_다시_이으면_한_번_더.svg]]

앱은 `INCR`을 한 번 불렀어요. Redis가 실행한 다음, 답이 오기 전에 연결을 끊었어요.

**결과: 설정에 따라 값이 2이거나 1이에요**

```text out=spring/UnknownResult lines=3-4
기본값: 한 번 부른 INCR의 답 2, Redis의 값 2
INCR은 다시 안 보내기: 한 번 부른 INCR의 답 오류 RedisException, Redis의 값 1
```

Lettuce는 기본으로 "적어도 한 번"을 지키려고 답을 못 받은 명령을 다시 보내요. 읽기에는 고맙지만 카운터에는 위험해요. 바꾸려면 이렇게 해요.

```java src=UnknownResult#options
var careful = ClientOptions.builder()
        // 다시 보내지 않아요
        .replayFilter(cmd -> cmd.getType().toString().equals("INCR"))
        .disconnectedBehavior(
                // 끊겨 있으면 바로 오류
                ClientOptions.DisconnectedBehavior.REJECT_COMMANDS)
        .build();
```

대신 이제는 실행됐는지 모르는 채로 오류를 받아요. 어느 쪽도 "정확히 한 번"은 아니에요.

**결과: 끊겨 있는 동안 새로 부른 명령**

```text out=spring/UnknownResult lines=5-6
끊겨 있는 동안의 GET, 기본값: 오류 RedisCommandTimeoutException, 0.3초를 기다림
끊겨 있는 동안의 GET, 바로 거절: 오류 RedisException, 바로
```

기본은 다시 이어질 때를 기다리며 앱의 메모리에 쌓아 둬요. 오래 끊기면 쌓인 만큼 메모리를 쓰고, 이어지는 순간 한꺼번에 쏟아져요. 캐시라면 바로 거절하고 원본으로 가는 편이 나아요.

### 신호 없이 끊긴 구독은 물어봐야 알아요

가운데 장비가 조용히 길을 막으면 앱은 연결이 살아 있는 줄 알아요. 구독은 듣기만 하니 더 늦게 알아채요.

```java src=SilentCut#heartbeat
clock.scheduleWithFixedDelay(() -> {
    // 살아 있나 물어요
    try { radio.async().ping().get(500, TimeUnit.MILLISECONDS); }
    catch (Exception silent) { road.cut(); }  // 답이 없으면 끊고 다시 이어요
}, 0, 1, TimeUnit.SECONDS);
```

**결과: 안부를 묻기 전과 후**

```text out=spring/SilentCut
막힌 뒤 보낸 2: PUBLISH의 답 1, 구독자가 받은 것 [1], 구독자의 연결 상태 열려 있음
안부를 물은 뒤 보낸 3: 구독자가 받은 것 [1, 3]
```

막힌 동안 보낸 2는 Redis가 "1명에게 보냈다"고 답했지만 오지 않았어요. 안부를 물어 연결을 새로 이은 뒤에야 3을 받았어요. 놓친 2는 [[RD-7부_알림과_저장된_메시지#^rd-24|24장]]처럼 원본에서 지금 값을 읽어 메워요.

### 비동기는 스레드를 아낄 뿐, Redis를 빠르게 하지 않아요

기다리는 동안 스레드를 붙잡지 않는 것이 **비동기**예요. 코틀린의 코루틴과 Reactor가 이 방식이에요. 제한 시간이 지나면 어떻게 되는지, 답이 0.6초 걸리는 길에서 봤어요.

![[rd-31-3_그만_기다려도_일은_끝나요.svg]]

```kotlin src=Cancel#suspend
val a = timed {
    runBlocking {
        withTimeout(100) { redis.opsForValue().increment("a").awaitSingle() }
    }
}
```

> [!quote]- 코드와 실행 기록: 스레드를 막는 호출과 Reactor
> ```kotlin src=Cancel#blocking
> val b = timed {
>     runBlocking {
>         withTimeout(100) {
>             withContext(Dispatchers.IO) { blocking.opsForValue().increment("b") }
>         }
>     }
> }
> ```
> ```text out=spring/CancelKt lines=1-3
> 코루틴, 기다릴 수 있는 호출:  0.1초쯤에 오류 TimeoutCancellationException, Redis의 값 1
> 코루틴, 스레드를 막는 호출:   0.6초쯤에 오류 TimeoutCancellationException, Redis의 값 1
> Reactor의 timeout:            0.1초쯤에 오류 TimeoutException, Redis의 값 1
> ```
> 스레드를 막는 `StringRedisTemplate`은 `withTimeout`으로 감싸도 답이 올 때까지 못 풀려나요. 코루틴에서는 `ReactiveStringRedisTemplate`을 쓰거나, 명령 시간 제한 자체를 짧게 해요.

코틀린에는 함정이 하나 더 있어요. `runCatching`은 **취소 신호까지** 잡아서 삼켜요.

> [!quote]- 코드와 실행 기록: 취소를 삼킨 반복과 다시 던진 반복
> ```kotlin src=Cancel#swallow
> var tries = 0
> val job = launch {
>     repeat(5) { tries++; runCatching { redis.opsForValue().get("warm").awaitSingle() } }
> }
> delay(100); job.cancelAndJoin()                 // 그만하라고 했는데
> println("runCatching으로 감싼 반복: 취소한 뒤에도 ${tries}번째까지 돌아요")
> var honest = 0
> val good = launch {
>     repeat(5) {
>         honest++
>         try { redis.opsForValue().get("warm").awaitSingle() }
>         catch (stop: CancellationException) { throw stop }   // 취소는 다시 던져요
>         catch (e: Exception) { /* Redis 오류만 여기서 다뤄요 */ }
>     }
> }
> delay(100); good.cancelAndJoin()
> println("취소를 다시 던지는 반복:   ${honest}번째에서 멈춰요")
> ```
> ```text out=spring/CancelKt lines=4-5
> runCatching으로 감싼 반복: 취소한 뒤에도 5번째까지 돌아요
> 취소를 다시 던지는 반복:   1번째에서 멈춰요
> ```
> 취소를 삼킨 쪽은 그만하라는 말을 듣고도 다섯 번을 끝까지 돌았어요. `CancellationException`은 언제나 다시 던져요.

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"명령이 연결을<br/>붙잡나?"} -->|아니요, 짧은 GET과 SET| B["함께 쓰는 연결 1개<br/>풀이 필요 없어요"]
    A -->|BLPOP, MULTI| C["풀<br/>동시에 붙잡는 수 + 1"]
    A -->|구독| D["전용 연결 + 안부 묻기"]
```

| 설정 | 기본값 | 이 책의 선택 |
|---|---|---|
| `spring.data.redis.connect-timeout` | Lettuce의 10초 | 1초보다 짧게 |
| `spring.data.redis.timeout` | Lettuce의 60초 | 캐시 읽기는 수십~수백 밀리초 |
| `spring.data.redis.lettuce.pool.max-wait` | 끝없이 기다림 | 명령 시간 제한과 비슷하게 |
| 끊겼을 때 | 쌓아 두고 다시 보냄 | 캐시는 바로 거절, 더하기는 다시 안 보냄 |

앱이 이미 스프링 MVC를 잘 쓰고 있다면, Redis만을 위해 비동기로 바꿀 까닭은 적어요. WebFlux나 코루틴으로 만든 앱에서 막는 호출을 섞지 않으려고 고르는 거예요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `CLIENT LIST` | 이어진 연결 보기 | O(연결 수) | 수천 개면 답이 커요 |
| `BLPOP 키 초` | 올 때까지 기다려 꺼내기 | O(키 수) | 0은 끝없이. 연결을 붙잡아요 |
| `PING` | 살아 있는지 묻기 | O(1) | 안부 확인에 써요 |
| `INCR 키` | 1 더하기 | O(1) | 다시 보내면 또 더해져요 |

### 스스로 확인하기

**핵심 세 문장**

1. 짧은 명령은 연결 하나를 함께 쓰고, 연결을 붙잡는 일만 따로 써요.
2. 제한 시간을 넘긴 명령은 실행됐을 수 있고, Lettuce는 끊긴 뒤 저절로 다시 보내요.
3. 취소는 기다림을 멈출 뿐이고, 코틀린에서는 취소 신호를 삼키지 않아야 해요.

**직접 바꿔 볼 과제**: `OneConnection.java`에서 풀을 `setMaxTotal(8)`로 키워 보세요. BLPOP 열 개 가운데 몇 개가 끝까지 기다릴까요? [[RD_연습문제#^ex-31|연습문제 31]] · [[RD_연습문제_해설#^sol-31|해설 31]]

**면접 질문**: "Lettuce를 쓸 때 연결 풀이 필요한가요? 명령이 시간 초과되면 어떻게 하나요?" [[RD_면접_질문#^iv-31|면접 질문 31]]

- 꼬리 질문: 시간 초과된 `INCR`을 그대로 재시도하면 왜 위험한가요?

**다음 장으로 넘어갈 기준**: 답을 못 받은 명령을 "실패"가 아니라 "모름"으로 다룰 수 있으면 돼요. 9부에서는 반대쪽, **Redis 자신이 꺼졌을 때** 기록이 어디까지 남는지 봐요.

### 출처

- 함께 쓰는 연결과 풀이 필요한 때: [Spring Data Redis, Drivers](https://docs.spring.io/spring-data/redis/reference/redis/drivers.html), [Lettuce, Connection Pooling](https://redis.github.io/lettuce/advanced-usage/connection-pooling/)
- 다시 보내기와 끊겼을 때의 동작: [Lettuce, Command Execution Reliability](https://redis.github.io/lettuce/advanced-usage/command-execution-reliability/), [Client Options](https://redis.github.io/lettuce/advanced-usage/client-options/)
- Java 21에서 가상 스레드가 묶이는 것과 그 해결: [OpenJDK, JEP 491](https://openjdk.org/jeps/491)
- 직접 실행: `ch31.OneConnection`, `ch31.Pinned`, `ch31.UnknownResult`, `ch31.SilentCut`, `ch31.CancelKt`. **증거의 수준**: Lettuce 7.5.2, 스프링 부트 4.1.3. 길이 막히고 끊기는 것은 앱과 Redis 사이에 둔 작은 중계 프로그램으로 만들었어요.

---

이전: [[RD-7부_알림과_저장된_메시지|7부]] · [[RD_학습_로드맵|학습 로드맵]] · 다음: [[RD-9부_기록을_보존하고_복원하기|9부]]
