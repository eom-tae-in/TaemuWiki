---
tags: [database, spring]
---
# 4부. 여러 명령을 정확하게 실행하기 ^part-4

이전: [[RD-3부_키_설계와_실제_메모리_사용|3부]] · [[RD_학습_로드맵|학습 로드맵]] · 다음: [[RD-5부_캐시_설계와_데이터_정합성|5부]]

> [!abstract] 4부에서 할 수 있게 되는 일
> 명령을 묶는 방법 네 가지를 구분해요. 파이프라인은 왕복을 줄이고, `MULTI`는 끼어들기를 막고, `WATCH`는 바뀐 것을 알아채고, 스크립트는 판단까지 서버에서 해요. 무엇이 실패했을 때 무엇이 남는지 손으로 확인해요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[RD-4부_여러_명령을_정확하게_실행하기#^rd-12\|12장]] | 요청을 묶어 보내면 전부 한 번에 적용될까? | 왕복 시간과 끼어들기를 따로 말해요 |
| [[RD-4부_여러_명령을_정확하게_실행하기#^rd-13\|13장]] | MULTI 안에서 하나가 실패하면 앞의 변경도 취소될까? | 답을 하나씩 확인하는 코드를 써요 |
| [[RD-4부_여러_명령을_정확하게_실행하기#^rd-14\|14장]] | 다른 요청이 먼저 바꾸면 어떻게 알까? | 한도가 있는 재시도를 만들어요 |
| [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15\|15장]] | 서버 안에서 조건을 확인하고 바꾸려면? | 검사가 앞에 오는 스크립트를 써요 |

---

## 12장. 요청을 묶어 보내면 전부 한 번에 적용될까? ^rd-12

### 먼저 답부터

**아니요. 파이프라인은 오가는 횟수를 줄일 뿐이라, 명령은 하나씩 따로 실행되고 사이에 남이 끼어들 수 있어요.**

![[rd-12-1_하나씩과_한꺼번에.svg]]

- 느린 것은 Redis가 아니라 **기다리는 왕복**이에요. 왕복 1ms면 천 번에 1초예요.
- 답은 보낸 순서대로 와요. 하나가 오류여도 뒤의 명령은 실행돼요.
- 답을 받기 전에 끊기면 그 명령은 실패가 아니라 **모르는 상태**예요.

### 어떤 일이 있었나요

> 지도 화면이 대여소 천 곳의 남은 대수를 하나씩 읽었어요. 개발 컴퓨터에서는 0.1초였는데, 서버실이 다른 운영에서는 3초가 걸렸어요. 파이프라인으로 바꾸니 빨라졌어요. 누군가 "이제 묶어서 보내니 한꺼번에 적용되겠네"라며 포인트 지급도 같은 방법으로 바꿨고, 연결이 한 번 끊긴 날 포인트가 두 번 지급됐어요.

이 장을 마치면 왕복 시간을 계산해 묶을지 정하고, 끊겼을 때 무엇을 다시 보내도 되는지 가를 수 있어요.

### 실험 전에 정해요: 천 곳을 세 방법으로

| 항목 | 이 장의 내용 |
|---|---|
| 처음 상태 | 대여소 천 곳의 `left` 키. 가는 데 1ms, 오는 데 1ms 걸리는 가짜 길 |
| 견줄 것 | `GET` 천 번, 파이프라인에 `GET` 천 개, `MGET` 한 번 |
| 재는 것 | 전체 시간. 다른 연결이 끼어드는지. 끊긴 뒤 서버의 값 |
| 있으면 안 되는 일 | 답을 못 받은 더하기를 그냥 다시 보내기 |

### 길에서 쓰는 시간이 거의 전부예요

#### 실행 직전: 천 번이면 몇 초일까요?

왕복이 2ms니까 `GET` 천 번은 2초쯤이라고 어림할 수 있어요. 파이프라인은 왕복 한 번이면 돼요.

#### 실행 직후: 3초가 10ms가 됐어요

![[rd-12-2_왕복이_만드는_시간.svg]]

2초가 아니라 3초인 까닭은 왕복 말고도 앱과 운영체제가 한 번 보낼 때마다 쓰는 시간이 있기 때문이에요. 같은 컴퓨터 안에서도 하나씩은 193ms, 파이프라인은 7ms였어요.

**코드: Lettuce로 묶어 보내기**

```java src=RoundTrips#pipe
static List<String> piped(StatefulRedisConnection<String, String> link,
                          List<String> keys) {
    link.setAutoFlushCommands(false);              // 명령을 쌓아 두기만 해요
    try {
        var waiting = new ArrayList<RedisFuture<String>>();
        for (String k : keys) waiting.add(link.async().get(k));
        link.flushCommands();                      // 한꺼번에 보내요
        var all = waiting.toArray(RedisFuture[]::new);
        LettuceFutures.awaitAll(Duration.ofSeconds(5), all);
        return waiting.stream()                    // 답은 하나씩 확인해요
                .map(f -> f.toCompletableFuture().join()).toList();
    } finally { link.setAutoFlushCommands(true); }
}
```

`setAutoFlushCommands(false)`는 **연결 전체**의 설정이에요. 이 연결을 다른 스레드와 함께 쓰면 남의 명령도 멈춰 있게 돼요. 묶어 보낼 때는 전용 연결을 쓰세요. Spring의 `executePipelined`는 [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-28|28장]]에서 봐요.

> [!quote]- 실행 기록 원본: 가까운 길과 먼 길
> 가짜 길은 실습 코드의 `lab/Relay.java`예요. 진짜 네트워크의 흔들림은 흉내 내지 않아요.
> ```text out=probe/RoundTrips
> 같은 컴퓨터 안에서
>   GET을 하나씩                  193.0ms
>   GET 천 개를 파이프라인으로            7.3ms
>   MGET 한 번                    6.9ms
> 가는 데 1ms, 오는 데 1ms 걸리는 길에서
>   GET을 하나씩                3,035.2ms
>   GET 천 개를 파이프라인으로           10.4ms
>   MGET 한 번                    4.1ms
> ```

### 답은 순서대로, 결과는 저마다

네 명령을 한 번에 보내요. `SET p 1`, `INCR p`, 글자에 `INCR`, 다시 `INCR p`예요.

```text out=cli/12-pipe lines=3-6
+OK
:2
-ERR value is not an integer or out of range
:3
```

답이 보낸 순서대로 네 줄 왔어요. 셋째가 오류인데 넷째는 실행돼 3이 됐어요. 그래서 묶음 전체에 "성공"은 없어요. **명령마다** 답을 확인해야 해요.

### 묶음 사이에 남이 끼어들어요

![[rd-12-3_묶음_사이에_끼어드는_남.svg]]

파이프라인으로 보낸 `GET` 2만 개가 서로 다른 값을 19가지나 봤어요. 묶음이 작으면(10~1,000개) 이번에는 한 가지만 보였어요. **작을 때 안 보였다고 약속은 아니에요.** 끼어들면 안 되는 묶음은 `MULTI`([[RD-4부_여러_명령을_정확하게_실행하기#^rd-13|13장]])나 스크립트([[RD-4부_여러_명령을_정확하게_실행하기#^rd-15|15장]])를 써요.

> [!note]- 더 깊이: 왜 작은 묶음에서는 안 끼어들었을까요
> Redis는 연결마다 도착한 바이트를 한 덩이(기본 16KB)씩 읽고, 그 안에 든 명령을 이어서 실행해요. 작은 묶음은 한 덩이에 다 들어가서 우연히 이어졌어요. 네트워크가 묶음을 둘로 나누면 그 사이에 다른 연결의 차례가 와요. 문서가 약속하지 않는 동작이라 기대면 안 돼요.
> ```text out=probe/CutIn
> 파이프라인에 GET     10개: 본 값 1가지
> 파이프라인에 GET    100개: 본 값 1가지
> 파이프라인에 GET  1,000개: 본 값 1가지
> 파이프라인에 GET 20,000개: 본 값 19가지
> MULTI 안에 GET 20,000개: 본 값 1가지
> ```

### 일부러 깨 봐요: 답이 오는 도중에 끊으면

포인트를 1씩 천 번 더하는 묶음을 보내고, 답이 2,000바이트 왔을 때 연결을 끊었어요.

![[rd-12-4_답을_못_받은_명령.svg]]

앱은 351개만 성공인 줄 알고, 서버는 이미 모두 했어요. 그래서 "다시 보내도 되는 명령인가"를 미리 정해 둬요.

| 명령 | 다시 보내도 되나 | 까닭 |
|---|---|---|
| `GET`, `MGET` | 네 | 바꾸는 것이 없어요 |
| `SET 키 값 EX 30`(이미 정해진 값) | 대개 네 | 결과가 같아요. 그사이 남이 바꾼 값을 덮을 수는 있어요 |
| `INCR`, `LPUSH`, `ZINCRBY` | **아니요** | 한 번 더 실행돼요 |
| 스크립트 | 안에 요청 번호를 확인하는 부분이 있을 때만 | [[RD-6부_카운터와_멱등성과_분산_락#^rd-21\|21장]] |

파이프라인에서만 생기는 일이 아니에요. 명령 하나도 답을 잃을 수 있어요. 묶으면 한 번에 모르게 되는 수가 늘 뿐이에요.

### 묶음이 크면 답이 쌓여요

![[rd-12-5_묶음_크기가_옮기는_비용.svg]]

답을 다 읽기 전까지 서버는 남은 답을 메모리에 들고 있어요. 2만 개를 한 번에 보내니 13MB가 쌓였어요. 이 메모리는 `mem_clients_normal`에 잡히고([[RD-3부_키_설계와_실제_메모리_사용#^rd-11|11장]]), 앱에도 답을 담을 자리가 같은 만큼 필요해요. 100~1,000개쯤에서 시간은 이미 거의 다 줄었으니 더 키울 까닭이 없어요.

> [!quote]- 코드와 실행 기록 원본: 묶음 크기와 옆 연결의 기다림
> ```java src=BatchSize#batch
> for (int done = 0; done < n; done += size) {
>     for (int i = 0; i < size; i++) a.put("GET", "lab05:{A:S1}:info");
>     a.flush();
>     // 묶음 하나의 답을 다 받고 다음 묶음으로
>     for (int i = 0; i < size; i++) a.take();
> }
> ```
> `PING`의 최댓값은 한 번 재는 동안의 가장 긴 값이라 흔들림이 커요.
> ```text out=probe/BatchSize
>       한 묶음        모두 읽기       서버에 쌓인 답(최대)     옆 연결의 PING(최대)
>          1     14,801ms              0.0MB              3.7ms   (2천 번을 재서 열 배)
>         10      1,436ms              0.0MB              1.3ms
>        100        200ms              0.1MB              0.8ms
>      1,000         61ms              0.8MB              2.6ms
>     20,000         49ms             13.3MB              5.0ms
> ```

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"명령 하나로<br/>되는 일인가?"} -->|네| M["MGET, HMGET, MSET"]
    A -->|아니요| B{"서로 상관없는<br/>명령들인가?"}
    B -->|네| P["파이프라인<br/>100~1,000개씩"]
    B -->|아니요, 함께 맞아야 해요| C{"읽고 판단하나?"}
    C -->|아니요| T["MULTI / EXEC"]
    C -->|네| L["Lua 스크립트"]
```

| 방법 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `MGET 키 …` | 여러 값을 한 명령으로 | O(N) | 한 명령이라 사이에 남이 못 끼어요. 클러스터에서는 슬롯이 같아야 해요([[RD-10부_Redis_Cluster와_용량_확장#^rd-37\|37장]]) |
| `MSET 키 값 …` | 여러 값을 한 명령으로 | O(N) | 기한을 붙일 수 없어요(8.4부터 `MSETEX`) |
| 파이프라인 | 명령을 모아 보내기 | 명령마다의 합 | 원자성이 없어요. 답을 하나씩 확인하세요 |

**원자성**(atomicity)은 여기서 "하는 도중에 남이 끼어들지 못하고, 중간 모습이 남에게 보이지 않는 것"이에요. 실패하면 되돌린다는 뜻은 들어 있지 않아요. 그 차이가 다음 장의 주제예요.

### 스스로 확인하기

**핵심 세 문장**

1. 파이프라인은 왕복을 줄이는 방법이지 원자성을 주는 방법이 아니에요.
2. 답은 순서대로 오고, 하나가 실패해도 나머지는 실행돼요.
3. 답을 못 받은 명령은 "모름"이라서, 다시 해도 같은 명령만 그냥 다시 보낼 수 있어요.

**직접 바꿔 볼 과제**: `LostReplies`의 `INCR`를 `SET 키 i`로 바꿔 보세요. 못 받은 만큼 다시 보낸 뒤 값은 얼마인가요? 이번에는 왜 괜찮은가요? [[RD_연습문제#^ex-12|연습문제 12]] · [[RD_연습문제_해설#^sol-12|해설 12]]

**면접 질문**: "Redis 파이프라인과 트랜잭션은 어떻게 다른가요?" [[RD_면접_질문#^iv-12|면접 질문 12]]

- 꼬리 질문: 파이프라인으로 보낸 천 개 가운데 500번째에서 연결이 끊기면 어떻게 하나요?

**다음 장으로 넘어갈 기준**: "왕복", "끼어듦", "모름"을 각각 한 문장으로 설명하면 돼요. 이제 남이 못 끼어드는 묶음을 만들어요.

### 출처

- 왕복을 줄이는 원리와 묶음을 나눠 보내라는 권고, 답을 메모리에 쌓는다는 것: [Redis, Pipelining](https://redis.io/docs/latest/develop/using-commands/pipelining/)
- 묶어 보내기 설정이 연결에 붙는다는 것: [Lettuce, Pipelining and command flushing](https://redis.github.io/lettuce/advanced-usage/pipelining/)
- 직접 실행: `cli/12-pipe`, `ch12.RoundTrips`, `ch12.CutIn`, `ch12.LostReplies`, `ch12.BatchSize`. 시나리오 [[RD_검증_기록과_참고자료#^c01|C01]]. **증거의 수준**: 실제 Redis와 일부러 늦춘 길. 문서가 말하는 만 개도 출발점일 뿐, 값의 크기에 따라 다시 재야 해요.

---

## 13장. MULTI 안에서 하나가 실패하면 앞의 변경도 취소될까? ^rd-13

### 먼저 답부터

**아니요. Redis의 트랜잭션은 끼어들기를 막아 줄 뿐, 실패한 것을 되돌려 주지 않아요.**

![[rd-13-1_오류가_난_때에_따라.svg]]

- `MULTI` 뒤의 명령은 **줄만 서요**(`QUEUED`). `EXEC`가 와야 한꺼번에 실행돼요.
- 줄 세울 때 잘못된 명령이 있으면 하나도 실행되지 않아요.
- 실행하다가 난 오류는 그 명령만 실패하고, **앞뒤의 변경은 남아요.**

### 어떤 일이 있었나요

> 대여소 S1에서 한 대를 빼고 S2에 한 대를 더하는 일을 `MULTI`로 묶었어요. S2의 값이 깨져 있던 날, 더하기만 실패했어요. 그런데 앱의 로그에는 "이동 성공"이 남았어요. `EXEC`가 예외를 던지지 않았거든요. 자전거 한 대가 장부에서 사라졌어요.

이 장을 마치면 두 가지 오류를 구분하고, `EXEC`의 답을 하나씩 확인하는 코드를 쓸 수 있어요.

### 실험 전에 정해요: 오류 두 개는 수업의 일부예요

| 항목 | 이 장의 내용 |
|---|---|
| 처음 상태 | `text` 키에 글자 `HELD`. 앞뒤 키는 없음 |
| 첫 묶음 | 저장, **글자에 더하기**, 저장 |
| 둘째 묶음 | 저장, **값을 빠뜨린** 저장 |
| 기대 결과 | 첫 묶음은 앞뒤가 남고, 둘째 묶음은 하나도 없음 |
| 있으면 안 되는 일 | `EXEC`가 답을 줬으니 성공이라고 적기 |

### 줄 세우기와 실행은 다른 때예요

![[rd-13-2_줄_세웠다가_한꺼번에.svg]]

```text out=cli/13-see part=1
A> MULTI                       → OK
A(TX)> DECR lab05:{A:S1}:left  → QUEUED
A(TX)> GET lab05:{A:S1}:left   → QUEUED
B> GET lab05:{A:S1}:left       → "2"
A(TX)> EXEC
1) (integer) 1
2) "1"
```

`DECR`의 답이 새 값이 아니라 `QUEUED`예요. 아직 아무 일도 하지 않았다는 뜻이에요. 그래서 B는 옛값 2를 봤어요.

여기서 `MULTI`의 큰 한계가 나와요. **묶음 안에서 읽은 값으로 판단할 수 없어요.** "남은 대수가 0보다 크면 줄이기"를 `MULTI`만으로는 못 해요. `DISCARD`를 보내면 줄 세운 것을 모두 버려요.

### 하나가 실패해도 나머지는 남아요

#### 실행 직전: 가운데 하나가 실패하면 앞의 저장은 취소될까요?

DB의 트랜잭션을 써 봤다면 "하나가 실패하면 롤백"을 떠올릴 거예요.

#### 실행 직후: 앞의 저장도 뒤의 저장도 남았어요

```text out=cli/13-multi lines=3-9
(TX)> SET lab05:{A:tx}:before 1  → QUEUED
(TX)> INCR lab05:{A:tx}:text     → QUEUED
(TX)> SET lab05:{A:tx}:after 1   → QUEUED
(TX)> EXEC
1) OK
2) (error) ERR value is not an integer or out of range
3) OK
```

답 세 개 가운데 둘째만 오류예요. 값을 확인해요.

```text out=cli/13-multi part=2
> MGET lab05:{A:tx}:before lab05:{A:tx}:text lab05:{A:tx}:after
1) "1"
2) "HELD"
3) "1"
```

둘째 묶음은 달라요. 명령의 **모양**이 틀려서 줄을 세울 때 이미 알았고, `EXEC`가 통째로 거절했어요.

```text out=cli/13-multi part=3-4
# 이번에는 값 하나를 빠뜨린 명령을 넣어요
> MULTI                            → OK
(TX)> SET lab05:{A:tx}:queued yes  → QUEUED
(TX)> SET lab05:{A:tx}:missing
(error) ERR wrong number of arguments for 'set' command
(TX)> EXEC  → (error) EXECABORT Transaction discarded because of previous errors.
> EXISTS lab05:{A:tx}:queued  → (integer) 0
```

**정확히 말하면** 값의 종류가 맞는지는 실행해 봐야 알아요. 줄을 세운 뒤 `EXEC` 전에 남이 그 키를 다른 종류로 바꿀 수도 있으니까요. 그래서 줄 세울 때 검사하지 않아요.

### DB의 트랜잭션과 견줘 봐요

![[rd-13-3_롤백이_있는_곳과_없는_곳.svg]]

| 약속 | Redis `MULTI` | MySQL 트랜잭션(InnoDB) |
|---|---|---|
| 도중에 남이 끼어들지 못함 | 네. 한 줄로 실행하니까요 | 격리 수준에 따라 달라요 |
| 실패하면 되돌림 | **아니요** | 네. 앱이 `ROLLBACK`하면 |
| 도중에 읽고 판단 | 아니요 | 네 |
| 끝난 뒤 전원이 나가도 남음 | 저장 설정에 따라([[RD-9부_기록을_보존하고_복원하기#^rd-32\|32장]]) | 커밋했다면 네(기본 설정) |

이름이 같아도 약속이 달라요. "Redis 트랜잭션을 썼으니 안전해요"라는 말을 들으면 이 가운데 무엇이 안전한지 되물으세요. DB 쪽의 격리는 [[CC-4부_데이터베이스가_보장하는_범위|동시성 교재 4부]]에서 다뤄요.

**코드: 예외가 나지 않는 실패**

```java src=MoveBike#exec
redis.multi();
redis.decr("lab05:{A}:S1");
redis.incr("lab05:{A}:S2");
TransactionResult result = redis.exec();       // 여기서는 예외가 나지 않아요
```

Lettuce의 `exec()`는 실패한 명령의 오류를 **답 목록 안에** 넣어 줘요. 목록을 돌면서 오류가 있는지 확인해야 해요.

> [!quote]- 실행 기록 원본: Redis와 MySQL에서 한 대 옮기기
> ```text out=probe/MoveBike
> Redis: 취소됨=false, 답 2개
>    1
>    오류 ERR value is not an integer or out of range
>    S1=1, S2=고장  → 한 대가 사라졌어요
> MySQL: 둘째 변경이 실패 (Check constraint 'station_chk_1' is violated.)
>    [S1=2, S2=15]  → 롤백해서 처음 그대로예요
> ```

### 일부러 깨 봐요: 되돌리는 명령을 직접 보내면

"오류가 나면 `INCR`로 다시 더해 주면 되지 않나요?" 되돌리는 명령을 보내기 전에 앱이 죽을 수 있어요. 되돌리는 사이에 남이 그 값을 보고 판단했을 수도 있어요.

| 순서 | 앱 | S1 | 남이 보는 것 |
|---|---|---:|---|
| 처음 | | 1 | 한 대 있음 |
| `EXEC` 뒤 | S2의 오류를 확인 | 0 | **없음**으로 보고 발길을 돌려요 |
| 되돌리기 전 | 앱이 죽음 | 0 | 계속 없음 |

그래서 순서를 바꿔요. **쓰기 전에** 모든 값이 맞는지 확인하고, 확인과 쓰기를 떼어 놓지 않아요. 그 도구가 [[RD-4부_여러_명령을_정확하게_실행하기#^rd-15|15장]]의 스크립트예요. 그리고 정말 잃으면 안 되는 이동은 원본인 DB의 트랜잭션에서 해요.

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"중간 모습이<br/>보이면 안 되나?"} -->|상관없어요| P["파이프라인"]
    A -->|네| B{"읽은 값으로<br/>판단하나?"}
    B -->|아니요| M["MULTI / EXEC<br/>답을 하나씩 확인"]
    B -->|네| S["스크립트 또는 WATCH"]
    M --> C{"실패하면<br/>되돌려야 하나?"}
    C -->|네| D["원본 DB의 트랜잭션에서"]
```

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `MULTI` | 줄 세우기 시작 | O(1) | 연결에 붙는 상태예요. 남과 함께 쓰는 연결에서 쓰지 마세요([[RD-4부_여러_명령을_정확하게_실행하기#^rd-14\|14장]]) |
| `EXEC` | 줄 세운 것을 한꺼번에 실행 | 명령들의 합 | 답이 배열이에요. 안에 오류가 있을 수 있어요 |
| `DISCARD` | 줄 세운 것을 버림 | O(줄의 수) | 지켜보기도 함께 풀려요 |

### 스스로 확인하기

**핵심 세 문장**

1. `MULTI` 안의 명령은 줄만 서고 `EXEC`에서 한꺼번에, 남의 끼어듦 없이 실행돼요.
2. 모양이 틀린 명령은 묶음 전체를 막지만, 실행하다 난 오류는 그 하나만 실패해요.
3. 롤백은 없으니 `EXEC`의 답을 하나씩 확인해야 해요.

**직접 바꿔 볼 과제**: `MoveBike`에서 S2의 값을 깨뜨리는 대신, `EXEC` 직전에 S1을 0으로 바꿔 보세요. 결과는 몇 대인가요? `MULTI`가 막아 주지 못한 것은 무엇인가요? [[RD_연습문제#^ex-13|연습문제 13]] · [[RD_연습문제_해설#^sol-13|해설 13]]

**면접 질문**: "Redis 트랜잭션은 DB 트랜잭션과 무엇이 다른가요?" [[RD_면접_질문#^iv-13|면접 질문 13]]

- 꼬리 질문: 그러면 Redis 트랜잭션은 원자적이라고 말해도 되나요?

**다음 장으로 넘어갈 기준**: 두 오류의 차이와 남는 값을 보지 않고 적으면 돼요. 묶음 안에서 판단할 수 없다면, 읽은 뒤에 바뀌었는지는 어떻게 알까요?

### 출처

- 줄 세우기, 두 가지 오류, 롤백을 하지 않는 까닭: [Redis, Transactions](https://redis.io/docs/latest/develop/using-commands/transactions/)
- 답 목록 안의 오류: [Lettuce, Transactions](https://redis.github.io/lettuce/user-guide/transactions-multi/)
- 직접 실행: `cli/13-multi`, `cli/13-see`, `ch13.MoveBike`. 시나리오 [[RD_검증_기록과_참고자료#^c01|C01]]. **증거의 수준**: Redis 8.2.13과 MySQL 8.4.13에서 같은 순서로 실행.

---

## 14장. 다른 요청이 먼저 바꾸면 어떻게 알까? ^rd-14

### 먼저 답부터

**`WATCH`로 지켜보면, 내가 읽은 뒤 누가 바꿨을 때 `EXEC`가 아무것도 하지 않고 `(nil)`을 돌려줘요.**

![[rd-14-1_지켜보고_바뀌었으면_멈추기.svg]]

- 막는 것이 아니라 **알아채는** 방법이에요. 멈췄으면 읽기부터 다시 해요.
- 재시도에는 횟수와 시간의 **한도**, 그리고 끝내 못 했을 때의 답이 필요해요.
- 지켜보기는 **연결에** 붙어요. 연결을 남과 함께 쓰면 깨져요.

### 어떤 일이 있었나요

> 정비 기사가 자전거 상태를 읽고 "이상 없음"을 저장하려는 사이, 다른 기사가 "고장"을 먼저 저장했어요. 나중에 저장한 "이상 없음"이 고장 신고를 덮었어요. 두 저장 모두 성공으로 끝났으니 아무도 몰랐어요.

이런 일을 **잃어버린 갱신**이라고 해요([[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-04|04장]]). 이 장을 마치면 덮어쓰기 전에 알아채고, 한도가 있는 재시도를 만들 수 있어요.

### 실험 전에 정해요: 연결 두 개를 따로 열어요

| 항목 | 이 장의 내용 |
|---|---|
| 처음 상태 | `lab05:watch`에 7 |
| 순서 | A가 지켜보고 읽음, B가 8로 바꿈, A가 9를 넣으려 함 |
| 기대 결과 | A의 `EXEC`는 `(nil)`, 값은 8 |
| 견줄 것 | B가 끼어들지 않으면 9 |
| 있으면 안 되는 일 | 명령마다 새 `redis-cli`를 켜기. 지켜보기가 이어지지 않아요 |

### 읽은 뒤에 바뀌면 멈춰요

#### 실행 직전: A의 9는 들어갈까요?

A는 7을 보고 9로 바꾸기로 했어요. 그런데 이제 값은 8이에요.

#### 실행 직후: (nil)이에요. 8이 지켜졌어요

```text out=cli/14-watch part=1
A> SET lab05:watch 7      → OK
A> WATCH lab05:watch      → OK
A> GET lab05:watch        → "7"
B> SET lab05:watch 8      → OK
A> MULTI                  → OK
A(TX)> SET lab05:watch 9  → QUEUED
A(TX)> EXEC               → (nil)
A> GET lab05:watch        → "8"
```

아무도 끼어들지 않으면 그대로 들어가요. 두 번째에는 **`WATCH`부터** 다시 했어요. `EXEC`가 끝나면 지켜보기도 풀리기 때문이에요.

```text out=cli/14-watch lines=11-17
A> WATCH lab05:watch      → OK
A> GET lab05:watch        → "8"
A> MULTI                  → OK
A(TX)> SET lab05:watch 9  → QUEUED
A(TX)> EXEC
1) OK
A> GET lab05:watch  → "9"
```

이렇게 "대개는 안 부딪힐 거야"라고 보고 마지막에 확인하는 방법을 **낙관적 동시성 제어**라고 해요. DB에서 버전 칸을 조건으로 거는 `UPDATE`와 같은 생각이에요.

### (nil)과 빈 배열은 달라요

| `EXEC`의 답 | 뜻 | 앱이 할 일 |
|---|---|---|
| `(nil)` | 지켜보던 값이 바뀌어 **하나도 안 함** | 읽기부터 다시, 또는 포기 |
| 빈 배열 | 줄 세운 명령이 없었음 | 정상이에요 |
| 답이 든 배열 | 실행했음. 안에 오류가 있을 수 있음 | 하나씩 확인([[RD-4부_여러_명령을_정확하게_실행하기#^rd-13\|13장]]) |

값이 **같은 7로** 다시 저장돼도 멈춰요. 내용이 아니라 "건드렸는지"를 보기 때문이에요. 기한이 끝나 사라지거나 메모리가 모자라 밀려난 것도 바뀐 것으로 쳐요.

> [!quote]- 실행 기록 원본: 같은 값으로 덮어써도, 빈 묶음, 지켜보기 그만두기
> ```text out=cli/14-empty
> # 충돌은 (nil), 할 일이 없던 것은 빈 배열이에요
> A> SET lab05:watch 7      → OK
> A> WATCH lab05:watch      → OK
> B> SET lab05:watch 7      → OK
> A> MULTI                  → OK
> A(TX)> SET lab05:watch 9  → QUEUED
> A(TX)> EXEC               → (nil)
> 
> A> MULTI     → OK
> A(TX)> EXEC  → (empty array)
> 
> # 지켜보기를 그만두면 충돌하지 않아요
> A> WATCH lab05:watch      → OK
> B> SET lab05:watch 8      → OK
> A> UNWATCH                → OK
> A> MULTI                  → OK
> A(TX)> SET lab05:watch 9  → QUEUED
> A(TX)> EXEC
> 1) OK
> ```

### 몰리면 헛수고가 늘어요

![[rd-14-2_몰릴수록_헛수고가_늘어요.svg]]

부딪힌 사람은 처음부터 다시 해요. 사람이 많을수록 다시 하는 사람끼리 또 부딪혀요. 64명이 함께 고치니 한 번 성공하는 데 네 번 가까이 시도했고, 142건은 열 번 만에도 못 했어요.

**코드: 한도가 있는 재시도**

```java src=Retry#retry
/** 지금 값을 읽고 판단해서 고쳐요. 그사이 바뀌었으면 읽기부터 다시 해요. */
static Outcome addOne(RedisCommands<String, String> mine, String key,
                      int limit, long deadline) throws Exception {
    for (int n = 1; n <= limit && System.nanoTime() < deadline; n++) {
        tries.increment();
        mine.watch(key);
        int now = Integer.parseInt(mine.get(key));
        // 여기서 업무 규칙을 판단해요. 결제나 문자는 보내지 않아요
        mine.multi();
        mine.set(key, "" + (now + 1));
        if (!mine.exec().wasDiscarded()) return Outcome.DONE;
        long most = 1L << Math.min(n + 1, 6);                 // 4, 8, 16 … 64ms
        // 저마다 다르게
        Thread.sleep(ThreadLocalRandom.current().nextLong(1, most));
    }
    return Outcome.GAVE_UP;
}
```

| 넣은 것 | 없으면 |
|---|---|
| 횟수 한도와 마감 시각 | 바쁠 때 요청이 끝없이 매달려요 |
| 조금씩 다르게 쉬기 | 함께 쉬고 함께 다시 부딪혀요 |
| `GAVE_UP`이라는 답 | 못 한 것을 성공으로 알아요 |
| 외부 일은 고리 밖에서 | 다시 할 때마다 문자가 또 나가요 |

더하기만 하는 일이라면 이 모든 것이 필요 없어요. `INCR`는 읽기와 쓰기가 한 명령이라 부딪힐 틈이 없어요.

> [!quote]- 실행 기록 원본: 동시에 고치는 사람 수를 늘리며
> ```text out=probe/Retry
>    동시에     고친 수      시도한 수       포기      걸린 시간
>     1명       20         20        0       29ms
>     4명       80        103        0       81ms
>    16명      316        531        4      340ms
>    64명    1,138      4,433      142     1313ms
> 같은 일을 INCR로: 64명, 1280번, 61ms
> ```

### 일부러 깨 봐요: 연결을 함께 쓰면

#### 명령마다 새 연결이면

```text out=cli/14-broken lines=4-10
$ docker exec $LAB redis-cli SET lab05:watch 8
OK
$ printf 'MULTI\nSET lab05:watch 9\nEXEC\n' | docker exec -i $LAB redis-cli
OK
QUEUED
OK
> GET lab05:watch  → "9"
```

`redis-cli WATCH …`를 먼저 불렀지만, 지켜보기를 건 연결은 바로 닫혔어요. 다른 연결의 `MULTI`는 아무것도 모르고 8을 9로 덮었어요.

#### 두 요청이 연결 하나를 나눠 쓰면

![[rd-14-3_연결을_함께_쓰면.svg]]

**코드: 요청 2의 저장이 사라져요**

```java src=SharedLink#shared
var shared = lab.connect().sync();                 // 두 요청이 함께 쓰는 연결
shared.multi();                                    // 요청 1: 묶음을 시작
String answer = shared.set("lab05:{A:S2}:left", "5");   // 요청 2: 상관없는 저장
shared.discard();                                  // 요청 1: 묶음을 취소
```

**결과**

```text out=probe/SharedLink
요청 2가 받은 답: null
요청 2가 저장한 값: null
```

요청 2는 `null`을 받았을 뿐 예외가 없어요. Lettuce의 연결은 보통 명령이라면 여러 스레드가 함께 써도 안전해요. 하지만 `MULTI`, `WATCH`, 구독, 기다리는 명령처럼 **연결의 상태를 바꾸는** 것은 혼자 쓰는 연결이 필요해요([[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-31|31장]]).

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"한 명령으로<br/>되나?"} -->|네| I["INCR, SET NX, HINCRBY"]
    A -->|아니요| B{"판단이 짧고<br/>Redis 값만 보나?"}
    B -->|네| L["Lua 스크립트"]
    B -->|아니요. 앱의 계산이 필요해요| C{"자주 부딪히나?"}
    C -->|아니요| W["WATCH + 한도 있는 재시도"]
    C -->|네| D["한 줄로 세우기<br/>(대기열이나 DB의 잠금)"]
```

8.4부터는 `SET 키 새값 IFEQ 옛값`처럼 "옛값이 이것일 때만"을 명령 하나로 할 수 있어요. 이 책의 8.2에는 없어서 스크립트로 해요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `WATCH 키 …` | 지켜보기 시작 | 키마다 O(1) | `MULTI`보다 먼저. 읽기보다도 먼저 |
| `UNWATCH` | 모두 그만 지켜보기 | O(1) | 판단해 보니 바꿀 것이 없을 때 꼭 |

### 스스로 확인하기

**핵심 세 문장**

1. `WATCH`는 막지 않고 알아채요. 바뀌었으면 `EXEC`가 `(nil)`이고 아무것도 실행되지 않아요.
2. 다시 할 때는 읽기부터 하고, 횟수와 시간의 한도와 포기한 답을 정해요.
3. 지켜보기와 `MULTI`는 혼자 쓰는 연결에서만 해요.

**직접 바꿔 볼 과제**: `Retry`에서 쉬는 줄을 지우고 64명을 다시 재 보세요. 시도한 수와 포기한 수가 어떻게 되나요? [[RD_연습문제#^ex-14|연습문제 14]] · [[RD_연습문제_해설#^sol-14|해설 14]]

**면접 질문**: "`WATCH`는 어떤 문제를 해결하고, 언제 쓰지 않나요?" [[RD_면접_질문#^iv-14|면접 질문 14]]

- 꼬리 질문: `EXEC`가 nil인 것과 빈 배열인 것은 어떻게 다른가요?

**다음 장으로 넘어갈 기준**: 여러분의 재시도 코드에서 한도 두 개와 포기한 답을 찾을 수 있으면 돼요. 판단까지 서버에 맡기면 다시 할 일이 없어요.

### 출처

- 지켜보기의 동작, 만료와 축출도 바뀐 것으로 치는 것(만료는 6.0.9부터), `IFEQ`: [Redis, Transactions](https://redis.io/docs/latest/develop/using-commands/transactions/)
- 여러 스레드가 함께 쓰면 안 되는 연결: [Lettuce, Connection thread-safety](https://redis.github.io/lettuce/user-guide/connecting-redis/)
- 직접 실행: `cli/14-watch`, `cli/14-empty`, `cli/14-broken`, `ch14.Retry`, `ch14.SharedLink`. 시나리오 [[RD_검증_기록과_참고자료#^c02|C02]]. **증거의 수준**: 한 컴퓨터에서 스레드 64개까지. 시도 횟수는 네트워크와 판단 시간이 길수록 더 늘어요.

---

## 15장. 서버 안에서 조건을 확인하고 바꾸려면? ^rd-15

### 먼저 답부터

**읽기와 판단과 쓰기를 작은 프로그램(Lua 스크립트) 하나로 보내면, 도는 동안 아무도 끼어들지 못해요.**

![[rd-15-1_판단까지_서버에서.svg]]

- 끼어들기는 막지만 **되돌리기는 없어요.** 검사를 모두 끝낸 뒤에 쓰기 시작해요.
- 도는 동안 다른 모든 요청이 기다려요. 짧아야 해요.
- 서버의 스크립트 기억은 언제든 비워져요. 없다고 하면 다시 보내요.

### 어떤 일이 있었나요

> 대여소에 한 대가 남았어요. 두 사람이 동시에 "1대 남음"을 읽고 둘 다 하나씩 뺐어요. 남은 대수가 -1이 됐어요. `WATCH`로 바꾸니 -1은 사라졌지만, 출근 시간마다 재시도가 몰려 응답이 느려졌어요.

이 장을 마치면 앞 장의 재시도 없이 "0보다 크면 줄이기"를 하고, 5부에서 쓸 버전 문지기 `guard.lua`를 읽을 수 있어요.

### 실험 전에 정해요: 스크립트가 받는 것과 돌려주는 것

| 항목 | 이 장의 내용 |
|---|---|
| 넘기는 것 | 만질 키는 `KEYS`에, 나머지 값은 `ARGV`에 |
| 돌려받는 것 | 업무 이름이 있는 답(`EMPTY`, `STALE`)이나 숫자 |
| 규칙 | 검사, 읽기, 비교, 쓰기 순서 |
| 있으면 안 되는 일 | 스크립트 글 안에 키 이름이나 사용자 값을 이어 붙이기 |

### 읽고, 판단하고, 쓰기를 한 번에

#### 실행 직전: 한 대 남은 곳에서 두 번 빼면?

**코드: 0보다 크면 한 대 줄이기**

```lua src=rent.lua
local left = tonumber(redis.call("GET", KEYS[1]))
if left > 0 then return redis.call("DECR", KEYS[1]) end
return -1
```

#### 실행 직후: 첫 번째만 줄었고, 값은 0에서 멈췄어요

```text out=cli/15-eval part=2
$ docker exec $LAB redis-cli --eval /tmp/rent.lua 'lab05:{A:S1}:left'
0
$ docker exec $LAB redis-cli --eval /tmp/rent.lua 'lab05:{A:S1}:left'
-1
> GET lab05:{A:S1}:left  → "0"
```

둘째는 -1을 받았고 남은 대수는 그대로 0이에요. `redis-cli --eval 파일 키`는 파일의 글을 `EVAL "글" 1 키`로 바꿔 보내요. `1`은 키가 하나라는 뜻이고, 키 다음부터 값이에요.

**키를 `KEYS`로 넘기는 것은 예의가 아니라 규칙이에요.** 클러스터는 이것을 보고 어느 서버로 보낼지 정해요([[RD-10부_Redis_Cluster와_용량_확장#^rd-37|37장]]).

### 스크립트도 되돌려 주지 않아요

![[rd-15-2_검사를_앞에_두기.svg]]

첫 번째 스크립트는 S1에서 빼고 S2에 더하다가 멈췄어요. S1은 이미 줄었어요.

```text out=cli/15-partial lines=3-6
(error) ERR value is not an integer or out of range script: b92b569b48542ef8432f9c06b65cf4a599b2c161, on @user_script:1.
> MGET lab05:{A:S1}:left lab05:{A:S2}:left
1) "1"
2) "HELD"
```

두 번째는 모든 값이 숫자인지 **먼저** 확인해요. 하나라도 이상하면 아무것도 쓰지 않아요.

```text out=cli/15-partial lines=10-13
"BAD_COUNT"
> MGET lab05:{A:S1}:left lab05:{A:S2}:left
1) "1"
2) "HELD"
```

메모리가 가득 찬 것도 도중에 멈추는 까닭이 될 수 있어요. 기본 스크립트는 첫 쓰기에서 메모리를 확인하니, 쓰기 전에 검사를 끝냈다면 "하나도 안 썼거나 다 썼거나"에 가까워져요. 그래도 서버가 꺼지는 것까지 막지는 못해요.

### guard.lua: 늦게 온 옛 버전을 막는 문지기

[[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-00|00장]]에서 늦게 도착한 7이 8 위에 저장됐던 것을 기억하세요? 그 답이 여기 있어요. 스냅샷 옆에 지금까지 본 **가장 새 버전**을 따로 적어 두고, 저장하기 전에 견줘요.

![[rd-15-3_guard_네_갈래.svg]]

| 부르는 말 | 누가 | 하는 일 |
|---|---|---|
| `seed 7` | 처음 채우거나 복구할 때만 | 기억이 없을 때 버전을 심어요 |
| `advance 8` | 변경이 확정된 뒤 | 기억을 올리고 옛 스냅샷을 지워요 |
| `fill 7 AVAILABLE` | 조회가 원본을 읽은 뒤 | 버전이 기억과 **같을 때만** 저장해요 |

아홉 번을 이어서 불러 봐요. 왼쪽이 부른 말, 오른쪽이 답이에요.

```text out=cli/15-guard part=2 cut=1
seed 7             → SEEDED
fill 7 AVAILABLE   → FILLED
advance 8          → ADVANCED
fill 7 AVAILABLE   → STALE
fill 8 HELD        → FILLED
fill 8 HELD        → UNCHANGED
fill 8 AVAILABLE   → CONFLICT
advance 7          → STALE
fill 9 AVAILABLE   → AHEAD
```

늦은 7은 `STALE`로 막혔고, 마지막 값은 8과 `8:HELD`예요. 같은 버전인데 내용이 다르면 `CONFLICT`예요. 원본의 버전 규칙이 깨졌다는 신호라 조용히 덮지 않아요. 이 문지기의 한계는 [[RD-5부_캐시_설계와_데이터_정합성#^rd-17|17장]]에서 하나씩 깨 봐요.

> [!note]- 코드 읽기: guard.lua 전체
> 순서가 정해져 있어요. 입력 검사, 지금 값 읽기, 비교, 쓰기예요. 모든 `redis.call("SET"…)`은 검사가 끝난 아래쪽에 있어요. 글자끼리 견주면 `"10" < "9"`가 참이 되니 숫자로 바꿔서 견줘요.
> ```lua src=guard.lua
> local op = ARGV[1]
> local raw = ARGV[2]
> local function valid(x)
>   return x and #x <= 10 and string.match(x, "^%d+$")
>     and (#x == 1 or string.sub(x, 1, 1) ~= "0")
>     and tonumber(x) <= 2147483647
> end
> if #KEYS ~= 2 or KEYS[1] == KEYS[2] or not valid(raw) then
>   return "BAD_INPUT"
> end
> if op == "fill" then
>   if #ARGV ~= 3 or (ARGV[3] ~= "AVAILABLE" and ARGV[3] ~= "HELD") then
>     return "BAD_INPUT"
>   end
> elseif (op ~= "seed" and op ~= "advance") or #ARGV ~= 2 then
>   return "BAD_INPUT"
> end
> 
> local current = redis.call("GET", KEYS[1])
> if not current then
>   if op ~= "seed" then return "NEED_REBUILD" end
>   redis.call("SET", KEYS[1], raw)
>   redis.call("DEL", KEYS[2])
>   return "SEEDED"
> end
> if not valid(current) then return "BAD_REV" end
> if op == "seed" then return "ALREADY_SEEDED" end
> if tonumber(raw) < tonumber(current) then return "STALE" end
> 
> if op == "advance" then
>   if raw == current then return "UNCHANGED" end
>   redis.call("SET", KEYS[1], raw)
>   redis.call("DEL", KEYS[2])
>   return "ADVANCED"
> end
> if raw ~= current then return "AHEAD" end
> local candidate = raw .. ":" .. ARGV[3]
> local old = redis.call("GET", KEYS[2])
> if old and old ~= candidate then return "CONFLICT" end
> if old then return "UNCHANGED" end
> redis.call("SET", KEYS[2], candidate, "EX", 30)
> return "FILLED"
> ```

### 이름표로 부르면 덜 보내요

스크립트 글을 매번 보내면 1,284바이트예요. 서버는 한 번 본 글을 기억하니, 글의 지문(SHA1) 40글자로 부를 수 있어요.

![[rd-15-4_이름표로_부르기.svg]]

```text out=cli/15-eval part=3 cut=3
> EVALSHA d3c21d0c2b9ca22f82737626a27bcaf5d288f99f 1 lab05:{A:S1}:left  → "0"
> SCRIPT FLUSH                                            → OK
> EVALSHA d3c21d0c2b9ca22f82737626a27bcaf5d288f99f 1 lab05:{A:S1}:left
(error) NOSCRIPT No matching script. Please use EVAL.
```

이 기억은 **저장되지 않아요.** 서버를 다시 켜거나 복제본으로 바뀌면 비어요. 그래서 `NOSCRIPT`는 고장이 아니라 늘 일어나는 일로 다뤄요.

**코드: 모른다고 하면 글 전체를 다시**

```java src=ByName#run
static String run(RedisCommands<String, String> redis,
                  String script, String[] keys, String... args) {
    String sha = redis.digest(script);                 // 앱에서 계산해요
    try { return redis.evalsha(sha, ScriptOutputType.VALUE, keys, args); }
    catch (RedisNoScriptException forgotten) {         // 다시 켰거나 다른 서버예요
        say("   서버가 모르는 이름표예요. 글 전체를 다시 보내요");
        return redis.eval(script, ScriptOutputType.VALUE, keys, args);
    }
}
```

Spring의 `RedisTemplate.execute(script, …)`는 이 일을 대신해 줘요([[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기#^rd-28|28장]]).

> [!note]- 더 깊이: 이름과 버전을 붙여 서버에 두는 함수(Functions)
> Redis 7부터는 스크립트를 **함수**로 등록해 이름으로 불러요. 데이터처럼 저장되고 복제되니 `NOSCRIPT`가 없어요.
> ```lua src=bike.lua
> #!lua name=bike
> -- 남은 대수를 한 대 줄여요. 0보다 작아지지 않아요
> redis.register_function('rent_one', function(keys, args)
>   local left = redis.call('GET', keys[1])
>   if not left then return 'NEED_REBUILD' end
>   if not string.match(left, '^%d+$') then return 'BAD_COUNT' end
>   if left == '0' then return 'EMPTY' end
>   return redis.call('DECR', keys[1])
> end)
> ```
> ```text out=cli/15-function part=1-2
> $ docker exec -i $LAB redis-cli -x FUNCTION LOAD < standalone/scripts/bike.lua
> bike
> > FCALL rent_one 1 lab05:{A:S1}:left  → (integer) 0
> > FCALL rent_one 1 lab05:{A:S1}:left  → "EMPTY"
> # 같은 이름을 다시 넣으려면 REPLACE가 필요해요
> $ docker exec -i $LAB redis-cli -x FUNCTION LOAD < standalone/scripts/bike.lua
> ERR Library 'bike' already exists
> $ docker exec -i $LAB redis-cli -x FUNCTION LOAD REPLACE < standalone/scripts/bike.lua
> bike
> ```
> | | `EVAL` 스크립트 | 함수 |
> |---|---|---|
> | 어디에 있나 | 앱의 코드 안 | 서버. 배포가 따로 필요해요 |
> | 다시 켜면 | 기억이 비어요 | 저장을 켰다면 남아요 |
> | 버전 관리 | 앱과 함께 | `FUNCTION LOAD REPLACE`를 언제 할지 정해야 해요 |
> | 고르는 때 | 대개 이쪽 | 여러 앱이 같은 규칙을 함께 쓸 때 |

### 일부러 깨 봐요: 끝나지 않는 스크립트

`while true do end`를 보냈어요. 다른 연결은 0.2초를 기다린 뒤 이런 답을 받았어요.

| 스크립트가 한 일 | 다른 요청의 답 | 멈추는 방법 |
|---|---|---|
| 읽기만 | `BUSY Redis is busy running a script` | `SCRIPT KILL`로 멈춰요 |
| 하나라도 씀 | 같은 `BUSY` | `UNKILLABLE`. 끝나기를 기다리거나 **서버를 저장 없이 꺼야** 해요 |

쓴 뒤에 멈추면 반만 바뀐 상태가 남으니 Redis가 거절하는 거예요. 기준 시간은 `busy-reply-threshold`(기본 5초)이고, 이 실험에서는 0.2초로 줄였어요. **5초가 지나도 스크립트를 멈추지는 않아요.** 다른 요청에 `BUSY`를 답하기 시작할 뿐이에요.

> [!quote]- 실행 기록 원본: 읽기만 할 때와 쓴 다음
> ```text out=probe/TooLong
> 읽기만 하며 끝없이 돌면
>    옆 연결의 GET: 181ms 기다린 뒤 -BUSY Redis is busy running a script. You can only call SCRIPT KILL or SHUTDOWN NOSAVE.
>    SCRIPT KILL: OK
>    끊긴 스크립트가 받은 답: -ERR Script killed by user with SCRIPT KILL... script: 694a5fe1ddb97a4c6a1bf299d9537c7d3d0f84e7, on @user_script:1.
>    옆 연결의 GET: null
> 값을 하나 쓴 다음 끝없이 돌면
>    옆 연결의 GET: 181ms 기다린 뒤 -BUSY Redis is busy running a script. You can only call SCRIPT KILL or SHUTDOWN NOSAVE.
>    SCRIPT KILL: -UNKILLABLE Sorry the script already executed write commands against the dataset. You can either wait the script termination or kill the server in a hard way using the SHUTDOWN NOSAVE command.
>    SHUTDOWN NOSAVE 뒤 PING: 오류 ConnectException
> ```

돌려주는 값에도 함정이 있어요.

```text out=cli/15-return lines=2-7
> EVAL "return 3.99" 0  → (integer) 3
> EVAL "return {1, 2, nil, 4}" 0
1) (integer) 1
2) (integer) 2
> EVAL "return false" 0           → (nil)
> EVAL "return tostring(3.99)" 0  → "3.99"
```

소수는 정수로 잘리고, 배열은 `nil`을 만나면 거기서 끝나요. 소수는 글자로 바꿔 돌려주세요.

### 무엇을 고를까요

```mermaid
flowchart TD
    B{"명령 하나로 되나?"}
    B -->|네| C["그 명령"]
    B -->|아니요| D{"Redis의 값만 보고<br/>수십 줄 안에 끝나나?"}
    D -->|네| E["스크립트"]
    D -->|아니요| F["앱이나 DB에서.<br/>긴 계산과 외부 호출은 여기"]
```

4부에서 본 방법을 한 표로 모으면 이래요.

| 방법 | 왕복을 줄이나 | 남이 끼어드나 | 읽은 값으로 판단하나 | 하나가 실패하면 |
|---|---|---|---|---|
| 파이프라인 | 네 | 끼어들 수 있어요 | 앱이 답을 받은 뒤에만 | 나머지는 실행돼요 |
| `MULTI`/`EXEC` | 따로 묶어 보내면 | 못 끼어들어요 | 묶음 안에서는 못 해요 | 나머지는 실행돼요 |
| `WATCH` + `MULTI` | 아니요. 더 늘어요 | 바뀌면 멈춰요 | 앱에서 | 멈췄으면 하나도 실행 안 돼요 |
| Lua 스크립트, 함수 | 네. 한 번 | 못 끼어들어요 | 서버 안에서 | 앞서 쓴 것은 남아요 |

이 장에서 쓴 명령의 비용이에요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `EVAL 글 키수 키… 값…` | 보내서 바로 실행 | 안의 명령들의 합 | 값을 글에 이어 붙이면 매번 다른 스크립트가 쌓여요 |
| `EVALSHA 이름표 …` | 기억한 것을 실행 | 위와 같아요 | `NOSCRIPT`를 늘 준비하세요 |
| `FCALL 이름 키수 …` | 등록한 함수를 실행 | 위와 같아요 | 7.0부터 |
| `SCRIPT KILL` | 읽기만 한 스크립트를 멈춤 | O(1) | 쓴 뒤에는 안 돼요 |

### 스스로 확인하기

**핵심 세 문장**

1. 스크립트는 읽기와 판단과 쓰기를 남의 끼어듦 없이 이어 줘요.
2. 도중에 멈추면 앞서 쓴 것이 남으니, 검사를 모두 끝낸 뒤에 써요.
3. 도는 동안 모두가 기다리고, 서버의 기억은 비워질 수 있어요.

**직접 바꿔 볼 과제**: `guard.lua`에서 `tonumber`를 지우고 글자끼리 견주게 바꾼 뒤 `seed 9`, `advance 10`을 불러 보세요. 무엇이 나오고, 왜 위험한가요? [[RD_연습문제#^ex-15|연습문제 15]] · [[RD_연습문제_해설#^sol-15|해설 15]]

**면접 질문**: "Lua 스크립트는 왜 원자적이고, 무엇을 조심해야 하나요?" [[RD_면접_질문#^iv-15|면접 질문 15]]

- 꼬리 질문: 스크립트가 도중에 오류로 끝나면 앞의 변경은 어떻게 되나요?

**다음 장으로 넘어갈 기준**: `guard.lua`의 네 갈래를 말로 설명하고, 왜 `fill`은 기억이 없을 때 저장하지 않는지 답하면 돼요. 이제 이 문지기를 캐시와 DB 사이에 세워요.

### 출처

- 스크립트의 원자성, `KEYS`와 `ARGV`, 저장되지 않는 기억, 도중에 멈춘 스크립트: [Redis, Scripting with Lua](https://redis.io/docs/latest/develop/programmability/eval-intro/)
- 함수의 등록과 저장, 복제: [Redis, Functions](https://redis.io/docs/latest/develop/programmability/functions-intro/)
- 값의 변환 규칙: [Redis, Lua API reference](https://redis.io/docs/latest/develop/programmability/lua-api/)
- 직접 실행: `cli/15-eval`, `cli/15-partial`, `cli/15-guard`, `cli/15-function`, `cli/15-return`, `ch15.ByName`, `ch15.TooLong`. **증거의 수준**: 실제 Redis. 여러 연결이 함께 `guard.lua`를 부르는 시험은 [[RD-5부_캐시_설계와_데이터_정합성#^rd-17|17장]]에서 해요.

---

이전: [[RD-3부_키_설계와_실제_메모리_사용|3부]] · [[RD_학습_로드맵|학습 로드맵]] · 다음: [[RD-5부_캐시_설계와_데이터_정합성|5부]]
