---
id: "23-04"
title: "Redis 장애와 캐시 계층"
part: "23 Redis, Kafka, Database 네트워크"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Redis 8.4, Lettuce 7.8, Caffeine 3.3, JDK 25"
tags: [network]
aliases: [Redis 재연결, Lettuce 재연결, commandTimeout, REJECT_COMMANDS, TCP_USER_TIMEOUT, Client-side Caching, 클라이언트 측 캐싱, CLIENT TRACKING, 2단계 캐시, 캐시 무효화 유실, CacheErrorHandler]
---

# 23-04. Redis 장애와 캐시 계층

**Redis는 없어도 되는 캐시로만 썼어요. 그런데 Redis가 멈추자 왜 앱 전체가 멈출까요?**

> **한 문장 답**: 앱이 멈춘 Redis의 답을 60초씩 기다리기 때문이에요. 짧게 기다리고, 안 되면 돌아갈 길이 있어야 해요.

![[네트워크_23-04_대표.svg]]

**기억할 세 줄**

1. 기다리는 시간을 직접 정해요. Lettuce의 기본은 **60초예요.**
2. Redis가 돌아와도 앱은 **늦게** 알아요. 다시 잇는 간격의 끝도 정해요.
3. 앱 안 캐시는 알림을 놓칠 수 있어요. 다시 이어지면 **비우고,** 만료 시간을 꼭 둬요.

## 0. 학습 정보

- **목표**
  - Redis가 멈췄을 때 앱이 버티게 하는 설정을 골라요.
  - 앱 안 캐시, Redis, DB가 서로를 어떻게 지켜 주는지 설명해요.
  - 어떤 서버만 옛 값을 보여 주는 사고의 원인을 찾아요.
- **선행 지식**: [[23-01_Redis의_통신_구조|23-01 Redis의 통신 구조]], [[16-09_여러_캐시가_함께_있을_때|16-09 여러 캐시가 함께 있을 때]], [[22-06_타임아웃과_데드라인|22-06 타임아웃과 데드라인]]
- **난이도**: 보통
- **관련 장**: [[09-09_재전송과_RTO|09-09 재전송과 RTO]], [[16-06_캐시_스탬피드|16-06 캐시 스탬피드]], [[22-08_Circuit_Breaker와_Bulkhead|22-08 Circuit Breaker와 Bulkhead]], [[23-02_Redis_파이프라이닝과_메시징|23-02 Redis 파이프라이닝과 메시징]], [[23-03_Redis_복제와_Sentinel과_Cluster|23-03 Redis 복제와 Sentinel과 Cluster]], [[29-02_Little의_법칙|29-02 Little의 법칙]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 제한 시간과 재연결 | 3 | 5 | 4 | 4 | 5 |
| 앱 안 캐시 | 3 | 5 | 2 | 4 | 4 |
| 무효화 유실 | 3 | 5 | 3 | 4 | 5 |

## 1. 한 문장 정의

- **재연결은** 끊긴 연결을 라이브러리가 스스로 다시 여는 일이에요.
- **앱 안 캐시(Local Cache)는** 앱이 자기 메모리에 두는 사본이에요. Redis보다 앞에 둬요.
- **무효화 유실은** "이 값은 이제 옛것이에요"라는 알림을 앱이 못 받은 일이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 가게 안 메모지, 옆 창고, 먼 본사
> 자주 묻는 가격은 계산대의 메모지(앱 안 캐시)에 적어 둬요. 없으면 옆 창고(Redis)에 전화하고, 창고도 모르면 먼 본사(DB)에 물어요.
>
> 창고가 전화를 안 받아요. 직원 여덟 명이 모두 수화기를 들고 1분씩 기다리면 계산대가 비어요. "두 번 울려도 안 받으면 본사에 묻기"로 정해 두면 가게는 돌아가요.

**비유와 다른 점**: 본사는 전화를 무한히 받지 못해요. 창고가 막아 주던 전화가 **한꺼번에** 가면 본사도 멈춰요. 그래서 메모지가 필요해요.

## 3. 등장 배경

캐시는 원래 "없으면 조금 느린 것"이에요. 그런데 잘 쓸수록 DB는 캐시가 있다고 믿고 작게 준비돼요. 어느 순간 **캐시가 없으면 못 버티는** 구조가 돼요.

Redis는 옆 컴퓨터에 있어요. 네트워크 건너편이라 멈추고, 끊기고, 늦을 수 있어요. 이 장은 그때 앱이 할 일을 다뤄요.

## 4. 핵심 개념

### 4.1 기다리는 시간이 앱의 자리를 채워요

초마다 20건이 들어오고 일하는 스레드가 8개인 앱이에요. 3초쯤에 Redis를 껐어요. Redis가 안 되면 DB에서 20ms에 읽어요.

| 제한 시간 | 멈춘 뒤 1초에 답한 수 | 6초 뒤 밀린 요청 |
|---|--:|--:|
| 60초(Lettuce의 기본) | 0 | 126 |
| 0.2초 | 20(모두 DB에서) | 4 |
| 끊긴 줄 알면 바로 포기 | 20(모두 DB에서) | 0 |

60초일 때는 스레드 8개가 모두 Redis를 기다려요. **DB는 멀쩡한데 거기까지 가지도 못해요.** Redis를 안 쓰는 화면도 함께 멈춰요.

**계산(필요한 스레드)**: 초당 요청 × 붙들려 있는 시간이에요([[29-02_Little의_법칙|29-02 Little의 법칙]]).

```text
20건/초 × 60초  = 1,200개
20건/초 × 0.2초 =     4개      ← 실험에서 밀린 4건
```

스프링 부트의 `spring.data.redis.timeout`은 기본값이 비어 있어서 Lettuce의 60초가 그대로 쓰여요.

### 4.2 Redis가 돌아와도 앱은 늦게 알아요

![[네트워크_23-04_복귀.svg]]

Lettuce는 끊기면 1ms, 2ms, 4ms처럼 **쉬는 시간을 두 배씩** 늘리며 다시 이어요. 끝은 30초예요. 40초 멈췄다면 앱은 이미 30초씩 쉬는 중이에요. 그 사이에 돌아온 Redis를 23.6초 동안 몰랐어요.

끝을 1초로 줄이니 0.7초 만에 알았어요. 대신 앱이 많으면 **돌아온 순간에 몰려요.** 쉬는 시간에 무작위를 섞어요(`Delay.fullJitter`, [[22-07_재시도와_Retry_Storm|22-07 재시도와 Retry Storm]]).

### 4.3 연결만 조용히 죽으면 15분을 몰라요

Redis는 멀쩡한데 이 연결만 죽을 때가 있어요. 방화벽이나 NAT가 오래된 연결을 잊었거나, 서버가 "끊어요"라는 말 없이 사라졌을 때예요.

| 설정 | 다시 읽기까지 |
|---|--:|
| 기본 | **939초(15분 39초)** |
| `TCP_USER_TIMEOUT` 5초 | 5.4초 |

앱은 명령마다 0.2초에 포기했지만 **연결은 버리지 않았어요.** 커널이 아직 다시 보내는 중이라서예요. 커널이 포기할 때까지 약 15분이 걸려요([[09-09_재전송과_RTO|09-09 재전송과 RTO]]).

`TCP_USER_TIMEOUT`은 "보낸 것의 확인이 이만큼 안 오면 끊어요"라는 커널 설정이에요. keepalive는 여기서 돕지 못해요. **보낼 것이 남아 있는 동안에는 keepalive가 쉬거든요.**

> [!note]- 더 깊이: Lettuce에서 켤 때 걸리는 것
> 자바의 기본 네트워크 부품(NIO)으로는 이 설정을 못 해요. 켜 두고 실행하니 앱이 시작하다 멈췄어요.
>
> ```text
> IllegalStateException: TCP User Timeout options could not be applied.
> Native transports (io_uring or epoll) are required.
> ```
>
> `netty-transport-native-epoll`을 의존성에 더해야 해요. 인텔 서버는 `linux-x86_64`, ARM 서버는 `linux-aarch_64`예요. 맥에서 바로 실행하는 앱에는 안 걸려요.

### 4.4 앱 안의 1초가 DB를 지켜요

![[네트워크_23-04_몰림.svg]]

Redis가 없는 5초 동안 초마다 800건을 읽었어요. 인기 있는 자전거 20대를 돌아가며 봐요. DB는 한 번에 10건, 한 건에 20ms라서 초마다 500건까지만 답해요.

| | DB로 간 조회 | 가장 느린 1% |
|---|--:|--:|
| 앱 안 캐시 없음 | 4,000번 | 3,158ms 넘게 |
| 1초짜리 캐시 | 100번 | 21ms 넘게 |

자전거 20대 × 5초 = 100번이에요. **요청이 열 배가 돼도 100번이에요.** 대신 최대 1초 옛 값을 보여 줘요.

빠르기도 달라요. Redis에서 읽기는 2.6ms쯤, 앱 안은 1만분의 1ms보다 짧았어요. 왕복이 없으니까요.

### 4.5 알림을 놓치면 옛 값이 끝까지 남아요

앱이 여러 대면 앱마다 사본이 있어요. 값이 바뀌면 Redis의 Pub/Sub으로 "지워요"라고 알려요. 이 알림은 **끊긴 동안의 것을 다시 주지 않아요**([[23-02_Redis_파이프라이닝과_메시징|23-02 Redis 파이프라이닝과 메시징]]).

![[네트워크_23-04_놓침.svg]]

끊긴 것은 2초인데 옛 가격은 다음 알림이 올 때까지 남아요. 연결이 다시 이어졌으니 로그도 조용해요.

| 막는 방법 | 옛 값이 남는 시간 |
|---|---|
| 다시 이어질 때 앱 안 캐시를 비워요 | 끊긴 동안 |
| 만료 시간을 짧게 둬요 | 길어도 만료 시간만큼 |

**둘 다 해요.** 비우는 코드는 놓치는 길을 하나 막고, 만료 시간은 생각하지 못한 길까지 막아요.

### 4.6 Redis가 직접 알려 주는 기능도 끊기면 잊어요

Redis 6부터는 "내가 읽은 키가 바뀌면 알려 줘요"(`CLIENT TRACKING ON`)를 켤 수 있어요. 누가 무엇을 읽었는지 Redis가 연결마다 기억해요.

**연결이 끊기면 이 기억도 사라져요.** Lettuce로 시험하니 다시 이어진 뒤에는 추적이 꺼져 있었어요. 그 뒤에 바뀐 값도 알림이 안 왔어요. Pub/Sub보다 나쁜 결과예요.

| 가격을 바꾼 때 | Redis | 앱 안(그냥 둠) | 앱 안(다시 켜고 비움) |
|---|--:|--:|--:|
| 끊긴 사이 | 15,900 | **12,900** | 15,900 |
| 다시 이어진 뒤 | 17,900 | **12,900** | 17,900 |

Lettuce의 이 기능(`ClientSideCaching`)은 7.8에서 "완성되지 않았고 없앨 예정"이라고 표시됐어요. Jedis의 것은 끊기면 캐시를 비워요(코드로 확인했고 돌려 보지 않았어요).

## 5. 내부 구조

층마다 무엇을 막아 주고 무엇을 잃는지예요.

| 층 | 막아 주는 것 | 틀릴 수 있는 시간 | 함께 쓰나 |
|---|---|---|---|
| 앱 안 캐시 | Redis가 멈춘 동안의 DB | 만료 시간만큼 | 앱마다 따로 |
| Redis | 평소의 DB | 지우기를 빠뜨린 만큼 | 모든 앱이 함께 |
| DB | 없음(원본) | 없음 | 모두 |

> [!note]- 더 깊이: Redis가 빈 채로 돌아오면
> 저장을 안 켠 Redis는 다시 켜질 때 비어 있어요. 돌아왔는데도 모든 읽기가 DB로 가요. 앱 안 캐시가 있으면 키마다 앱의 수만큼만 가요. 앱이 10대면 10번이에요. 같은 키를 한 번만 만드는 방법은 [[16-06_캐시_스탬피드|16-06 캐시 스탬피드]]에 있어요.

## 6. 내부 동작 원리

Redis가 멈춘 동안 `GET /bikes/7` 하나가 가는 길이에요.

1. 앱 안 캐시를 봐요. 1초 안에 읽은 것이면 바로 답해요.
2. 없으면 Redis에 물어요. 끊긴 줄 알면 바로, 모르면 0.2초 뒤에 포기해요.
3. DB로 가요. 같은 키를 찾는 다른 요청은 앞사람의 답을 함께 기다려요.
4. 답을 앱 안에 두고, Redis에도 쓰려다 실패하면 넘어가요.
5. 뒤에서는 라이브러리가 1초 안팎으로 다시 이어 봐요. 이어지면 알림을 다시 구독하고 앱 안 캐시를 비워요.

실패가 이어지면 Redis에 **물어보지도 않고** 바로 DB로 가게 해요. Circuit Breaker가 하는 일이에요([[22-08_Circuit_Breaker와_Bulkhead|22-08 Circuit Breaker와 Bulkhead]]).

## 7. 시각화

```mermaid
flowchart TB
    Q["읽기 요청"] --> N{"앱 안에<br>있나요"}
    N -->|"있음"| A["답"]
    N -->|"없음"| R{"Redis가<br>0.2초 안에<br>답하나요"}
    R -->|"값이 있음"| A
    R -->|"못 받음, 없음"| D["DB<br>같은 키는 한 번만"]
    D --> A
    P["값이 바뀜"] -.->|"알림"| N
    L["알림 연결이 다시 이어짐"] -.->|"모두 비움"| N
```

## 8. 실제 데이터 예시

알림을 놓친 앱이 본 가격이에요. 연결이 끊기면 2초 뒤에 다시 이어요.

```text
  0.4초  앱 안 12900원, Redis 12900원
  0.4초  알림을 받던 연결이 끊겼어요
  0.9초  가격을 15900원으로 바꿨어요
  4.7초  앱 안 12900원, Redis 15900원
 10.7초  앱 안 12900원, Redis 15900원
```

다시 이어질 때 비우게 한 앱이에요.

```text
  2.5초  구독이 이어져 앱 안 캐시를 모두 비웠어요
  4.6초  앱 안 15900원, Redis 15900원
```

## 9. 실제 코드 및 설정 예시

**설정: 짧게 기다리기.** 평소 가장 느린 1%보다 조금 길게 잡아요. 0.2초는 이 실습망(왕복 2ms쯤)의 값이에요.

```yaml
spring.data.redis:
  timeout: 200ms              # 명령 하나를 기다리는 시간. 안 적으면 60초
  connect-timeout: 500ms      # 연결을 여는 시간. 안 적으면 10초
```

**코드: 끊긴 줄 알면 바로 포기하고, 죽은 연결은 5초에 버려요.** 여기서 `socketOptions`를 정하면 `connect-timeout`은 덮여요. 그래서 함께 적어요.

```java
@Bean LettuceClientOptionsBuilderCustomizer giveUpFast() {
    return o -> o.disconnectedBehavior(DisconnectedBehavior.REJECT_COMMANDS)
        .socketOptions(SocketOptions.builder()
            .connectTimeout(Duration.ofMillis(500))
            .tcpUserTimeout(TcpUserTimeoutOptions.builder().enable()
                .tcpUserTimeout(Duration.ofSeconds(5)).build())
            .build());
}
@Bean ClientResourcesBuilderCustomizer comeBackFast() {
    return r -> r.reconnectDelay(Delay.fullJitter(
        Duration.ofMillis(100), Duration.ofSeconds(1),   // 가장 짧게, 가장 길게
        100, TimeUnit.MILLISECONDS));
}
```

**코드: `@Cacheable`이 Redis 오류를 던지지 않게.** 기본은 오류를 그대로 던져서 화면이 실패해요. 이 처리기는 로그만 남기고 원래 메서드를 불러요.

```java
@Configuration @EnableCaching
class CacheConfig implements CachingConfigurer {
    @Override public CacheErrorHandler errorHandler() {
        return new LoggingCacheErrorHandler();
    }
}
```

스프링 코드 셋은 스프링 부트 4.2.1로 컴파일까지만 했어요. 같은 설정의 효과는 Lettuce를 직접 쓰는 실습 코드로 봤어요.

**코드: 앱 안 캐시와 알림.** 실습의 `Near.java`에서 핵심만 옮겼어요.

```java
Cache<Integer, String> near = Caffeine.newBuilder()
    .maximumSize(10_000)                       // 메모리의 끝
    .expireAfterWrite(Duration.ofSeconds(1))   // 놓친 알림의 끝
    .build();
near.get(7, id -> readFromRedisOrDb(id));      // 같은 키는 한 번만 만들어요

public void message(String ch, String key) { near.invalidate(key); }
// 처음 구독할 때와 다시 이어질 때 불려요
public void subscribed(String ch, long n)  { near.invalidateAll(); }
```

## 10. 장점과 단점

| 방법 | 좋은 점 | 나쁜 점 |
|---|---|---|
| 짧은 제한 시간 | 자리가 안 막혀요 | 잠깐 느린 것도 실패로 봐요 |
| 끊기면 바로 포기 | 가장 빨리 돌아가요 | 짧은 끊김에도 DB로 가요 |
| 앱 안 캐시 | 빠르고 DB를 지켜요 | 앱마다 값이 다르고 메모리를 써요 |
| 알림으로 지우기 | 옛 값이 거의 안 보여요 | 놓칠 수 있어요 |

## 11. 관련 기술과 비교

| | Lettuce | Jedis |
|---|---|---|
| 제한 시간의 기본 | 명령 60초, 연결 10초 | 둘 다 2초 |
| 끊겼을 때 | 뒤에서 스스로 이어요 | 다음에 빌릴 때 새로 열어요 |
| 끊긴 동안의 명령 | 줄 세워 두었다가 보내요 | 바로 예외 |

줄 세운 명령은 이어진 뒤 실행돼요. `INCR` 같은 명령은 앱이 포기한 뒤에 **두 번 더해질** 수 있어요. 바로 포기하는 설정이면 줄을 안 세워요.

## 12. 실제 서비스 적용 사례

- **상품 정보, 설정값**: 앱 안 1초 + Redis 10분이에요. 잠깐 옛 값이어도 괜찮아요.
- **재고, 잔액**: 앱 안에 두지 않아요. 보여 주는 값은 캐시여도 결정은 DB에서 해요.
- **로그인 세션**: Redis가 원본이면 돌아갈 곳이 없어요. 캐시와 **다른 Redis에** 두고 복제해요([[23-03_Redis_복제와_Sentinel과_Cluster|23-03 Redis 복제와 Sentinel과 Cluster]]).
- **기능 켜고 끄기**: 앱 안에 두고, Redis가 멈추면 마지막 값을 계속 써요.

## 13. 장애 상황과 해결 방법

### 13.1 Redis가 멈추자 Redis를 안 쓰는 화면도 멈췄어요

**상황**: 모든 API가 느리고 DB는 한가해요.

**원인**: 톰캣 스레드가 모두 Redis를 60초씩 기다려요.

**확인**: 스레드 덤프에서 `LettuceFutures.awaitOrCancel`에 선 스레드를 세요.

**임시 해결**: 캐시를 끄는 스위치를 켜거나 Redis를 살려요. **근본 해결**: 제한 시간을 줄이고 끊기면 바로 포기하게 해요. **재발 방지**: 배포 전 시험에서 Redis를 꺼 봐요.

### 13.2 Redis는 살아 있는데 서버 한 대만 15분 동안 실패해요

**상황**: `Command timed out`이 한 서버에서만 나고, 다시 켜면 나아요.

**원인**: 그 서버의 연결만 조용히 죽었어요.

**확인**: 그 서버에서 `ss -tno`를 봐요. 보낼 것(Send-Q)이 쌓이고 `timer:(on,…)`의 쉬는 시간이 길어지면 이것이에요.

**임시 해결**: 그 서버를 다시 켜요. **근본 해결**: `TCP_USER_TIMEOUT`을 켜요. **재발 방지**: 방화벽의 유휴 시간보다 keepalive를 짧게 해요([[09-15_TCP_Keepalive|09-15 TCP Keepalive]]).

### 13.3 서버 열 대 중 한 대만 옛 가격을 보여 줘요

**상황**: 새로 고칠 때마다 가격이 바뀌어요. 그 서버를 다시 켜면 나아요.

**원인**: 알림을 놓쳤고, 앱 안 캐시에 만료 시간이 없어요.

**확인**: 그 서버의 재연결 로그 시각과 가격을 바꾼 시각을 견줘요.

**임시 해결**: 그 서버의 캐시를 비워요. **근본 해결**: 다시 이어질 때 비우고 만료 시간을 둬요. **재발 방지**: 서버마다 앱 안 캐시의 나이를 지표로 남겨요.

## 14. 자주 하는 오해

- **"캐시니까 없어도 괜찮아요."** 기다리는 시간과 DB의 여유를 정해 두었을 때만 맞아요.
- **"자동으로 다시 이어 주니 안전해요."** 끊긴 줄을 알아야 이어요. 조용히 죽으면 15분을 몰라요.
- **"제한 시간이 있으니 죽은 연결도 버려져요."** 명령만 포기해요. 연결은 그대로예요.
- **"알림을 보냈으니 모두 지웠어요."** Pub/Sub은 받은 수를 답해 주지만 놓친 앱은 안 알려 줘요.
- **"Redis를 다시 켰으니 끝났어요."** 비어 있으면 그때부터 DB가 가장 바빠요.

## 15. 실습

**환경**: [[23-01_Redis의_통신_구조|23-01 Redis의 통신 구조]]의 실습망이에요. DB는 진짜가 아니라 20ms를 쉬는 코드예요. `mute`는 지금 열린 연결만 조용히 죽이고, `unmute`는 되돌려요.

**준비: 프로그램을 만들고 실습망과 Redis를 켜요.**

```bash
cd _examples/23-01/kv
docker run --rm -v "$PWD:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
cd .. && . ./lib.sh && . ../23-04/more.sh && up 1 && redis_on
```

**빠르기: 앱 안은 Redis보다 1만 배 넘게 빨라요.**

```bash
kv Near speed
```

**Redis가 멈추면: 60초를 기다리면 답이 하나도 안 나가요.** 마지막 값은 제한 시간(ms)이고, `reject`는 바로 포기해요.

```bash
for how in 60000 200 reject; do
  redis_on
  (sleep 4; docker kill net2301-redis > /dev/null) &
  kv Down serve 9 $how; wait
done
```

**돌아오면: 기본 설정은 20초 넘게 더 몰라요.**

```bash
redis_on
(sleep 5; docker kill net2301-redis > /dev/null
 sleep 40; docker start net2301-redis > /dev/null) &
kv Down back 78; wait
```

**끝을 1초로 줄이면: 돌아온 지 1초 안에 알아요.**

```bash
redis_on
(sleep 5; docker kill net2301-redis > /dev/null
 sleep 40; docker start net2301-redis > /dev/null) &
kv Down back 60 1s; wait
```

**연결만 죽으면: 5초로 정하면 5초 뒤에 새 연결로 바꿔요.** `kv Down mute 1000`으로 바꾸면 기본 설정을 볼 수 있어요. 15분 넘게 걸려요.

```bash
redis_on; (sleep 6; mute) &
kv Down mute 20 5s; wait; unmute
```

**DB를 지키기: 4,000번이 100번으로 줄어요.**

```bash
kv Down flood 5 none; kv Down flood 5 local
```

**알림을 놓치면: 옛 가격이 남아요. `clear`를 붙이면 다시 이어질 때 비워요.** `track`은 Redis의 추적 기능이에요.

```bash
kv Near pubsub; kv Near pubsub clear
kv Near track; kv Near track clear
```

**정리**: `down`

## 16. 핵심 요약

- Lettuce는 기본으로 60초를 기다려요. `timeout`을 꼭 적어요.
- 다시 잇는 간격은 30초까지 늘어요. 끝을 줄이고 무작위를 섞어요.
- 조용히 죽은 연결은 `TCP_USER_TIMEOUT`이 없으면 15분쯤 남아요.
- 앱 안의 1초짜리 캐시가 Redis가 없는 동안 DB를 지켜요.
- 실무에서 특히: Redis를 꺼 보는 시험을 배포 전에 해요.
- 면접에서 특히: "캐시가 죽으면?"에 제한 시간, 돌아갈 길, DB 보호를 차례로 말해요.
- 장애 분석에서 특히: 한 서버만 다르면 그 서버의 재연결 시각부터 봐요.

## 17. 이해도 검증

1. **(객관식)** Redis가 멈췄을 때 톰캣 스레드가 모두 막히는 가장 흔한 까닭은?
   ① DB가 느려서 ② 제한 시간이 길어서 ③ 캐시가 비어서 ④ 연결이 많아서
2. **(단답형)** 보낸 것의 확인이 정한 시간 안에 안 오면 연결을 끊는 TCP 설정은?
3. **(단답형)** `@Cacheable`의 Redis 오류를 로그로만 남기는 스프링 클래스는?
4. **(계산)** 초당 300건이 오고 제한 시간이 0.5초예요. Redis가 멈추면 스레드 몇 개가 붙들리나요?
5. **(계산)** 앱이 12대, 인기 있는 키가 50개, 앱 안 캐시가 2초예요. Redis가 없는 동안 DB는 초마다 몇 번 불리나요?
6. **(서술형)** 다시 이어질 때 비우는 코드가 있는데도 만료 시간을 두는 까닭은요?
7. **(동작 원리)** keepalive를 켜도 조용히 죽은 연결을 15분 동안 모르는 때는 언제인가요?
8. **(장애 분석)** 3분 멈췄던 Redis가 돌아왔는데 앱들이 20초쯤 더 실패했어요. Redis 로그는 깨끗해요. 무엇을 의심하나요?
9. **(설계)** 상품 상세 화면의 캐시를 설계해요. 가격은 5초 안에 바뀌어 보여야 하고, Redis가 10분 멈춰도 화면은 떠야 해요.

> [!success]- 정답과 해설
> 1. **막히는 까닭**: 제한 시간이 길어서예요. DB까지 가지도 못해요.
> 2. **확인이 안 올 때 끊기**: `TCP_USER_TIMEOUT`.
> 3. **로그로만 남기기**: `LoggingCacheErrorHandler`.
> 4. **붙들리는 스레드**: 300 × 0.5 = 150개예요. 톰캣 기본 200개의 4분의 3이라 조금만 더 몰리면 막혀요. 바로 포기하는 설정을 더해요.
> 5. **DB 조회**: 앱마다 키 하나를 2초에 한 번 읽어요. 12 × 50 ÷ 2 = 300번이에요.
> 6. **만료 시간도 두는 까닭**: 놓치는 길이 끊김만은 아니에요. 알리는 코드가 빠지거나, 읽는 중에 지워지고 그 뒤에 옛 값이 들어갈 수도 있어요. 만료 시간은 까닭과 상관없이 끝을 정해요.
> 7. **keepalive가 못 돕는 때**: 보낸 것의 확인을 못 받고 다시 보내는 중일 때예요. keepalive는 연결이 한가할 때만 움직여요.
> 8. **더 실패한 20초**: 다시 잇는 간격이 30초까지 늘어난 상태예요. 재연결 시도의 로그 간격을 보고 끝을 1초 안팎으로 줄여요.
> 9. **상품 상세**: 앱 안 캐시 2초, Redis 10분, 바뀔 때 알림으로 지워요. Redis의 제한 시간은 0.1~0.2초이고 끊기면 바로 DB로 가요. DB로 가는 동시 조회 수를 정하고, 넘치면 앱 안의 지난 값을 보여 줘요. 그래서 지난 값을 10분 넘게 남겨 둬요.

## 18. 예상 기술 면접 질문

**Q1. Redis가 죽으면 서비스는 어떻게 되나요?**

- 답변: 두 가지가 위험해요. 하나는 앱이 Redis를 기다리다 스레드가 고갈되는 것이고, 다른 하나는 캐시가 막던 읽기가 DB로 몰리는 것이에요. 앞은 짧은 타임아웃과 Circuit Breaker로 막고, 뒤는 짧은 TTL의 로컬 캐시, 같은 키 요청 병합, DB 동시 요청 제한으로 막아요.
- 꼬리 질문: 복구된 뒤에는 안전한가요? (비어 있으면 DB가 다시 몰려요. 천천히 채우거나 요청을 나눠 받아요.)

**Q2. 로컬 캐시와 Redis를 함께 쓸 때 일관성은 어떻게 맞추나요?**

- 답변: 원본을 바꾼 뒤 Redis를 지우고, Pub/Sub이나 client tracking으로 각 서버의 로컬 캐시를 지워요. 알림은 유실될 수 있으니 재연결 때 전체를 비우고 짧은 TTL을 둬요. 그래도 잠깐의 불일치는 남으니, 결정에 쓰는 값은 원본에서 읽어요.
- 꼬리 질문: Kafka로 알리면 유실이 없나요? (연결이 끊겨도 이어 읽을 수 있어요. 서버마다 다른 그룹이어야 모두 받아요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 밀린 요청, 돌아온 뒤의 시간, 조용히 죽은 연결, 놓친 알림은 직접 봤어요. 스프링 코드는 컴파일만 했고, Jedis의 캐시 비우기는 코드로만 확인했어요.

- [Redis: Lettuce 운영에서 쓰기](https://redis.io/docs/latest/develop/clients/lettuce/produsage/): 60초의 기본값, `TCP_USER_TIMEOUT`과 epoll
- [Redis: Client-side caching](https://redis.io/docs/latest/develop/reference/client-side-caching/): 추적, 끊기면 비우기, 만료 시간의 권고
- [Lettuce 7.8.0: Delay](https://raw.githubusercontent.com/redis/lettuce/7.8.0.RELEASE/src/main/java/io/lettuce/core/resource/Delay.java): 두 배씩, 끝은 30초
- [Lettuce 7.8.0: ClientSideCaching](https://raw.githubusercontent.com/redis/lettuce/7.8.0.RELEASE/src/main/java/io/lettuce/core/support/caching/ClientSideCaching.java): 없앨 예정이라는 표시
- [Jedis 8.0.2: CacheConnection](https://raw.githubusercontent.com/redis/jedis/v8.0.2/src/main/java/redis/clients/jedis/csc/CacheConnection.java): 끊기면 캐시를 비움
- [Spring Framework 7.1.1: LoggingCacheErrorHandler](https://raw.githubusercontent.com/spring-projects/spring-framework/v7.1.1/spring-context/src/main/java/org/springframework/cache/interceptor/LoggingCacheErrorHandler.java)
- [AWS: Lettuce client configuration](https://docs.aws.amazon.com/AmazonElastiCache/latest/dg/BestPractices.Clients-lettuce.html): 명령의 종류마다 다른 제한 시간
