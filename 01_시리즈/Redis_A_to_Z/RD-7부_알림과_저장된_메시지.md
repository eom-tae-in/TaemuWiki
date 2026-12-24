---
tags: [database, spring]
---
# 7부. 알림과 저장된 메시지 ^part-7

이전: [[RD-6부_카운터와_멱등성과_분산_락|6부]] · [[RD_학습_로드맵|학습 로드맵]] · 다음: [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기|8부]]

> [!abstract] 7부에서 할 수 있게 되는 일
> Redis로 소식을 전하는 길은 둘이에요. 지금 듣는 사람에게만 말하는 **방송**과, 적어 두고 나눠 주는 **기록**이에요. 연결을 끊고 작업자를 죽여 보며, 무엇이 사라지고 무엇이 두 번 오는지 직접 봐요. 마지막에는 Kafka와 견줘 골라요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[RD-7부_알림과_저장된_메시지#^rd-24\|24장]] | 잠시 끊긴 구독자는 무엇을 놓칠까? | 다시 이을 때 놓친 상태를 메워요 |
| [[RD-7부_알림과_저장된_메시지#^rd-25\|25장]] | 키 만료 알림으로 정시에 요금을 부과할 수 있을까? | 알림이 빠져도 요금이 빠지지 않게 해요 |
| [[RD-7부_알림과_저장된_메시지#^rd-26\|26장]] | Streams는 누가 어디까지 읽었는지 어떻게 알까? | 그룹의 자리와 확인 목록을 읽어요 |
| [[RD-7부_알림과_저장된_메시지#^rd-27\|27장]] | 작업자가 중단되면 지급을 누가 이어받을까? | 두 번 받아도 한 번만 주고, 빠진 것을 찾아요 |

---

## 24장. 잠시 끊긴 구독자는 무엇을 놓칠까? ^rd-24

### 먼저 답부터

**끊긴 동안 나간 소식을 모두 놓쳐요. 다시 이어도 오지 않고, 놓쳤다는 사실도 알려 주지 않아요.**

![[rd-24-1_끊긴_동안의_방송.svg]]

- 채널에 말하면 **지금 듣는 연결 모두에게** 전하는 기능을 **Pub/Sub**이라고 해요. 라디오 방송과 닮았어요.
- `PUBLISH`의 답은 **보낸 연결의 수**예요. 읽었는지, 처리했는지는 몰라요.
- 다시 이을 때마다 **원본에서 지금 값**을 읽어야 빈틈이 메워져요.

### 어떤 일이 있었나요

> A 지역의 관제 화면은 자전거 상태가 바뀔 때마다 방송을 받아 바로 고쳤어요. 어느 날 화면 한 대만 B17을 "대여 중"으로 계속 보여 줬어요. 새로고침하니 맞게 나왔어요. 그 화면은 반납 소식이 나간 2초 동안 와이파이가 끊겼던 거예요.

이 장을 마치면 끊긴 구독자가 놓치는 범위를 말하고, 다시 이을 때 화면을 맞출 수 있어요.

### 실험 전에 정해요: v9가 나갈 때 끊겨 있어요

| 항목 | 이 장의 내용 |
|---|---|
| 채널 | `lab05:tenant:A`. A 지역의 바뀐 버전을 방송 |
| 듣는 쪽 B | v8을 받고, v9 때 끊기고, 다시 이은 뒤 v10 |
| 보내는 쪽 A | v8, v9, v10을 차례로 발행 |
| 기대 결과 | B가 받은 것은 v8과 v10. 화면은 v9, v10을 거쳐 맞아야 해요 |
| 지킬 것 | 구독했다는 답을 받은 **다음에** 발행하기. 안 그러면 다른 실험이 돼요 |

### 끊긴 동안의 방송은 어디에도 남지 않아요

#### 실행 직전: 다시 구독하면 v9가 올까요?

`SUBSCRIBE`로 듣고 `PUBLISH`로 말해요. `B│`로 시작하는 줄이 B에게 도착한 소식이에요.

#### 실행 직후: v9를 받은 연결은 0개, 다시 이은 뒤에도 오지 않아요

```text out=cli/24-gap lines=10-12
# B의 연결을 끊어요
A> CLIENT KILL TYPE pubsub    → (integer) 1
A> PUBLISH lab05:tenant:A v9  → (integer) 0
```

**다시 구독한 다음: 새로 나온 v10만 와요**

```text out=cli/24-gap lines=18-22
A> PUBLISH lab05:tenant:A v10
(integer) 1
B│ 1) "message"
B│ 2) "lab05:tenant:A"
B│ 3) "v10"
```

발행은 채널에 아무것도 저장하지 않아요. 듣는 연결의 목록을 훑어 그 연결들에 보내고 끝나요. 그래서 문서는 이 전달을 **많아야 한 번**(at-most-once)이라고 해요. 한 번 오거나, 안 와요.

> [!quote]- 구독을 그만두는 것은 끊긴 것과 달라요
> `UNSUBSCRIBE`는 연결을 둔 채 채널 하나만 그만 들어요. A의 소식은 안 오고 B의 소식은 계속 와요. 일부러 그만둔 것이라 앱이 알아요. 연결이 끊긴 것은 앱이 **모르고 지나칠 수** 있어요.
> ```text out=cli/24-leave lines=10-19
> B> UNSUBSCRIBE lab05:tenant:A
> 1) "unsubscribe"
> 2) "lab05:tenant:A"
> 3) (integer) 1
> A> PUBLISH lab05:tenant:A v9  → (integer) 0
> A> PUBLISH lab05:tenant:B v3
> (integer) 1
> B│ 1) "message"
> B│ 2) "lab05:tenant:B"
> B│ 3) "v3"
> ```

> [!note]- 무늬로 여러 채널 듣기
> `PSUBSCRIBE lab05:tenant:*`는 이름이 무늬에 맞는 채널을 모두 들어요. 채널과 무늬를 함께 들으면 **같은 소식이 두 번** 와요. 그래서 `PUBLISH`의 답도 사람 수가 아니라 2예요.
> ```text out=cli/24-pattern lines=10-24
> A> PUBLISH lab05:tenant:A v8
> (integer) 2
> B│ 1) "message"
> B│ 2) "lab05:tenant:A"
> B│ 3) "v8"
> B│ 1) "pmessage"
> B│ 2) "lab05:tenant:*"
> B│ 3) "lab05:tenant:A"
> B│ 4) "v8"
> A> PUBSUB NUMSUB lab05:tenant:A
> 1) "lab05:tenant:A"
> 2) (integer) 1
> A> PUBSUB NUMPAT  → (integer) 1
> A> PUBSUB CHANNELS lab05:*
> 1) "lab05:tenant:A"
> ```
> `PUBSUB NUMSUB`는 채널로 듣는 수, `NUMPAT`은 무늬의 수예요. 무늬가 많으면 발행할 때마다 모두 견줘 보니 발행이 느려져요.

### 답이 1이어도 읽었다는 뜻이 아니에요

![[rd-24-3_받은_연결_1의_뜻.svg]]

Redis는 연결마다 **보낼 줄**(출력 버퍼)을 메모리에 두고, 거기에 넣으면 센 것으로 쳐요. 앱이 느리면 줄이 길어져요. 한계를 넘으면 Redis가 **그 연결을 끊어요.** 다른 손님의 메모리를 지키려는 거예요.

> [!quote]- 실행 기록 원본: 읽지 않는 구독자에게 계속 보내기
> 한계를 1MB로 줄여 시작한 Redis예요. 처음 몇 MB는 양쪽 운영체제의 네트워크 칸에 들어가서 한계를 넘기까지 더 보내야 했어요.
> ```text out=probe/SlowListener
> 1만 글자짜리를 634번 보냈을 때 받는 연결이 0개가 됐어요
> 그전까지 PUBLISH의 답은 줄곧 1이었어요. 읽었다는 뜻이 아니에요
> 서버가 끊은 까닭: client_output_buffer_limit_disconnections:1
> ```
> 따로 정하지 않으면 32MB를 넘거나, 8MB를 넘은 채 60초가 지나면 끊어요(`client-output-buffer-limit pubsub 32mb 8mb 60`).

### 다시 이을 때 원본을 읽어 메워요

![[rd-24-2_다시_이으면_지금_값부터.svg]]

자바 클라이언트 Lettuce는 끊기면 **저절로** 다시 잇고 다시 구독해요. 그래서 오류가 안 보이고, 놓친 것도 안 보여요. 구독됐다는 알림이 올 때마다 지금 값을 읽으면 돼요.

```java src=Resync#resync
var radio = client.connectPubSub();
radio.addListener(new RedisPubSubAdapter<>() {
    @Override public void message(String ch, String v) {
        heard.add(v); screen[0] = v;
    }
    // 다시 이을 때도 불려요
    @Override public void subscribed(String ch, long n) {
        // 원본에서 지금 값을 읽어요
        reader.getStatefulConnection().async().get(NOW)
                .thenAccept(v -> screen[0] = v);
    }
});
radio.sync().subscribe(CH);
```

**결과: 받은 소식에는 v9가 없는데 화면은 v9가 됐어요**

```text out=probe/Resync
받은 소식 [v8], 화면 v8
끊긴 동안 보낸 v9를 받은 연결: 0개
화면은 아직 v8
저절로 다시 이은 뒤: 받은 소식 [v8], 화면 v9
v10 뒤: 받은 소식 [v8, v10], 화면 v10
```

순서가 중요해요. **먼저 구독하고, 그다음 읽어요.** 거꾸로 하면 읽은 뒤 구독하기 전에 바뀐 것을 또 놓쳐요. 먼저 구독하면 같은 소식을 두 번 볼 수 있지만, 버전을 견줘 옛것을 버리면 돼요.

> [!note]- 서버 안 캐시라면: 무엇을 지우고 무엇을 막나요
> 값 하나가 아니라 수천 개를 들고 있다면 다시 읽기보다 **그 채널이 맡은 범위를 통째로 비우는** 편이 단순해요. 끊긴 동안 어느 것이 바뀌었는지 모르니까요. 끊기기 전에 떠난 읽기가 늦게 도착해 옛값을 다시 넣는 일은 연결 세대로 막아요. [[RD-5부_캐시_설계와_데이터_정합성#^rd-19|19장]]에서 만들었어요.

### 일부러 깨 봐요: 채널이 맡은 일이 커질 때

| 채널에 실어 보낸 것 | 끊기면 | 고치는 법 |
|---|---|---|
| "B17이 v9가 됐어요" | 화면이 잠시 옛값 | 다시 이을 때 읽기, 유효기간 |
| "U1에게 200점을 주세요" | **영영 안 줘요** | 남는 곳에 적기. [[RD-7부_알림과_저장된_메시지#^rd-26\|26장]], [[RD-7부_알림과_저장된_메시지#^rd-27\|27장]] |
| "잔고가 +200" 같은 차이 | 뒤의 값이 모두 틀려요 | 차이 대신 지금 값과 버전을 보내기 |

**놓치면 안 되는 일은 방송에 맡기지 않아요.** 다시 읽어서 메울 수 있는 것만 방송해요.

> [!note]- 여러 대로 나눈 Redis(클러스터)에서는
> 보통의 `PUBLISH`는 **모든 노드에** 퍼져요. 아무 노드에서 들어도 되지만, 노드가 늘수록 같은 소식을 나르는 일도 늘어요. 7.0의 **샤드 Pub/Sub**(`SSUBSCRIBE`, `SPUBLISH`)은 채널 이름으로 맡을 노드를 정하고 그 노드와 복제본에만 보내요. 클러스터를 켜 놓고 확인하는 것은 [[RD-10부_Redis_Cluster와_용량_확장#^rd-37|37장]]에서 해요.

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"놓친 소식을<br/>지금 상태로 메울 수 있나?"} -->|네| B["Pub/Sub<br/>+ 이을 때마다 다시 읽기"]
    A -->|아니요| C{"며칠 전 것부터<br/>다시 읽어야 하나?"}
    C -->|아니요, 처리할 때까지만| D["Streams"]
    C -->|네, 여러 팀이 저마다| E["Kafka 같은<br/>기록 저장소"]
```

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `SUBSCRIBE 채널` | 듣기 시작 | O(채널 수) | 이 연결로는 다른 명령을 거의 못 써요(RESP2) |
| `PUBLISH 채널 글` | 지금 듣는 연결에 보내기 | O(듣는 연결 + 모든 무늬) | 답은 처리한 수가 아니에요 |
| `PSUBSCRIBE 무늬` | 이름이 맞는 채널 모두 듣기 | O(무늬 수) | 겹치면 두 번 와요 |
| `PUBSUB NUMSUB 채널` | 채널로 듣는 연결의 수 | O(채널 수) | 무늬로 듣는 수는 빠져요 |

### 스스로 확인하기

**핵심 세 문장**

1. Pub/Sub은 지금 듣는 연결에만 전하고 아무것도 남기지 않아요.
2. `PUBLISH`의 답은 보낼 줄에 넣은 연결의 수이지, 처리한 수가 아니에요.
3. 다시 이을 때마다 먼저 구독하고, 그다음 원본에서 지금 값을 읽어요.

**직접 바꿔 볼 과제**: `Resync.java`의 `subscribed`에서 `GET`을 지워 보세요. v10이 오기 전까지 화면은 무엇이고, v10이 끝내 없다면 언제 맞아지나요? [[RD_연습문제#^ex-24|연습문제 24]] · [[RD_연습문제_해설#^sol-24|해설 24]]

**면접 질문**: "Redis Pub/Sub으로 캐시 무효화를 할 때 주의할 점은 무엇인가요?" [[RD_면접_질문#^iv-24|면접 질문 24]]

- 꼬리 질문: 클라이언트가 자동으로 다시 연결하면 괜찮지 않나요?

**다음 장으로 넘어갈 기준**: "구독 먼저, 읽기 나중"의 까닭을 설명하면 돼요. 다음은 Redis가 **스스로 보내는** 방송, 키가 끝났다는 소식이에요.

### 출처

- 많아야 한 번 전달과 메시지의 모양: [Redis, Pub/Sub](https://redis.io/docs/latest/develop/pubsub/)
- 보낼 줄의 한계: [Redis, Client handling](https://redis.io/docs/latest/develop/reference/clients/)
- 직접 실행: `cli/24-gap`, `cli/24-leave`, `cli/24-pattern`, `ch24.Resync`, `ch24.SlowListener`. 시나리오 [[RD_검증_기록과_참고자료#^d01|D01]]. **증거의 수준**: Redis 8.2.13 한 대. 634번이라는 수는 이 컴퓨터의 네트워크 칸 크기에 따라 달라요.

---

## 25장. 키 만료 알림으로 정시에 요금을 부과할 수 있을까? ^rd-25

### 먼저 답부터

**아니요. 만료 소식은 Redis가 키를 실제로 지울 때 나오고, 그때 듣는 연결이 없으면 사라져요. 요금은 원본에 적힌 시각으로 찾아요.**

![[rd-25-2_소식과_원본_훑기.svg]]

- 키에 일이 생기면 Redis가 채널로 알려 주는 기능이 **키스페이스 알림**이에요. [[RD-7부_알림과_저장된_메시지#^rd-24|24장]]의 방송과 똑같이 사라져요.
- 끝나는 시각과 소식이 오는 시각은 **다른 시각**이에요.
- 소식은 "지금 한번 확인해 봐"라는 **신호**로만 쓰고, 할 일은 원본에서 찾아요.

### 어떤 일이 있었나요

> 첫 10분은 무료예요. 대여할 때 `free:R04`를 10분짜리로 만들고, 만료 소식이 오면 1,000원을 붙였어요. 배포한 날 매출이 조금 줄었어요. 배포하는 40초 동안 무료 시간이 끝난 대여들에는 요금이 하나도 없었어요.

이 장을 마치면 만료 소식이 빠지거나 늦어도 요금이 한 번씩 붙게 만들 수 있어요.

### 실험 전에 정해요: 두 서버가 잠깐 꺼져요

| 항목 | 이 장의 내용 |
|---|---|
| 원본 | `ride` 표의 `free_until`(무료가 끝나는 시각) |
| 원장 | `charge` 표. 대여 번호가 기본 키라 한 대여에 한 줄 |
| 상황 | 대여 10건이 0.15초마다 하나씩 끝나고, 도중에 두 서버가 0.4초 꺼짐 |
| 기대 결과 | 소식만 믿으면 빠져요. 원본을 훑은 뒤에는 10건, 한 번 더 훑어도 10건 |
| 켜는 설정 | `notify-keyspace-events Ex`. 실습용 Redis를 시작할 때만 켜요 |

`E`는 "일의 종류로 알려 줘", `x`는 "만료만"이에요. 평소에는 꺼져 있어요. 켜면 해당하는 일마다 발행이 하나씩 더해져요.

### 소식에는 이름만 오고, 값은 이미 없어요

```text out=cli/25-expired lines=8-14
A> SET lab05:notice ok PX 500
OK
B│ 1) "message"
B│ 2) "__keyevent@0__:expired"
B│ 3) "lab05:notice"
# 값은 오지 않아요. 이미 지워졌어요
A> GET lab05:notice  → (nil)
```

채널은 `__keyevent@0__:expired`, 글은 **키 이름**이에요. 값이 필요하면 이름에 대여 번호를 넣어 두고 원본에서 찾아야 해요. `DEL`로 지우면 만료가 아니라서 이 채널에 안 와요.

### 소식은 끝난 시각이 아니라 지울 때 와요

#### 실행 직전: 40만 개가 같은 시각에 끝나면요?

[[RD-1부_캐시_한_건으로_시작하는_Redis#^rd-03|03장]]에서 봤듯이 Redis는 **누가 읽을 때** 또는 **조금씩 돌아다니며** 끝난 키를 지워요. 소식도 그때 나와요.

#### 실행 직후: 마지막 소식은 3초 가까이 늦었어요

![[rd-25-1_소식은_지울_때_와요.svg]]

> [!quote]- 실행 기록 원본: 개수마다 늦은 시간
> 듣는 프로그램이 받은 시각으로 쟀어요. 지우는 데 걸린 시간과 전해지는 시간이 함께 들어 있어요.
> ```text out=probe/LateNotice
> 같은 시각에 끝나는 키       1개: 첫 소식 123ms 뒤, 절반 123ms, 마지막 123ms, 받은 수 1
> 같은 시각에 끝나는 키 100,000개: 첫 소식 118ms 뒤, 절반 430ms, 마지막 941ms, 받은 수 100,000
> 같은 시각에 끝나는 키 400,000개: 첫 소식 36ms 뒤, 절반 1,337ms, 마지막 2,977ms, 받은 수 400,000
> ```
> 이 컴퓨터에서 잰 값이에요. 남은 키 가운데 끝난 것이 드물면 더 늦을 수도 있어요. 얼마나 늦을지는 약속된 것이 없어요.

정각에 시작해야 하는 일에 이것을 쓰면 **언제 시작할지를 Redis의 청소 속도가 정해요.**

### 듣는 이가 없던 동안의 만료는 원본에서 찾아요

요금 붙이기를 "무료가 끝났는데 요금이 없는 대여를 찾아 넣기"로 바꿔요. 소식이 왔는지는 묻지 않아요.

```java src=ExpiryCharge#scan
static final String DUE = """
        INSERT INTO charge (ride_id, won)
        SELECT r.ride_id, 1000 FROM ride r
        LEFT JOIN charge c ON c.ride_id = r.ride_id
        WHERE r.free_until <= NOW(3) AND c.ride_id IS NULL
        """;
```

**결과: 소식으로 6건, 훑어서 4건, 또 훑으면 0건**

```text out=events/ExpiryCharge
모두 꺼져 있는 동안에도 만료는 계속돼요
만료 소식으로 붙인 요금: 6건 / 10건, 두 서버가 함께 받아 막힌 중복 3건
빠진 것: [R04, R05, R06, R07]
원본을 훑어 더한 것: 4건, 한 번 더 훑으면 0건
요금: 10건
```

서버가 두 대면 **두 대 모두** 같은 소식을 받아요. 3건은 둘이 함께 넣으려다 원장의 기본 키가 막았어요. 소식은 빠지기도 하고 겹치기도 해서, 어느 쪽이든 원장이 정해야 해요.

```mermaid
sequenceDiagram
    participant R as Redis
    participant A as 앱
    participant D as 원본 DB
    R-->>A: 만료 소식 (빠질 수 있음)
    A->>D: 끝났는데 요금 없는 것 찾아 넣기
    Note over A,D: 소식이 없어도 1분마다 같은 일을 해요
    A->>D: 끝났는데 요금 없는 것 찾아 넣기
    D-->>A: 0건 (이미 다 했어요)
```

소식은 **조금 빨리 하려고** 쓰고, 정해진 간격의 훑기가 **빠짐없이 하려고** 있어요. 훑기만으로 충분하면 소식은 없어도 돼요.

### 일부러 깨 봐요: 훑기에도 정할 것이 있어요

| 무슨 일 | 결과 | 정할 것 |
|---|---|---|
| 훑는 조건을 `최근 1분`으로 좁힘 | 10분 꺼졌다 켜지면 9분 치가 빠져요 | "요금이 없는 모든 것"으로 찾기 |
| 대여가 수백만 건 | 훑기가 느려요 | `free_until`에 인덱스, 끝난 것은 표시 |
| 앱 시계로 견줌 | 서버마다 끝난 시각이 달라요 | DB의 `NOW()` 하나로 |
| 무료 시간을 늘려 줌 | Redis 키만 늘리면 원본과 달라요 | 원본의 `free_until`을 고치기 |

> [!note]- 여러 대로 나눈 Redis(클러스터)에서는
> 보통의 방송은 모든 노드에 퍼지지만, 키스페이스 알림은 **그 키를 가진 노드에서만** 나와요. 모두 들으려면 프라이머리마다 따로 구독해야 해요. 노드가 늘거나 바뀌면 구독도 바꿔야 해요. [[RD-10부_Redis_Cluster와_용량_확장#^rd-37|37장]]에서 확인해요.

### 무엇을 고를까요

| 하고 싶은 일 | 만료 소식 | 권하는 방법 |
|---|---|---|
| 화면에서 "예약이 끝났어요" 지우기 | 괜찮아요 | 다음 새로고침이 메워요 |
| 서버 안 캐시 비우기 | 신호로만 | 유효기간을 함께 |
| 요금, 환불, 정산 | **안 돼요** | 원본의 시각을 훑기 |
| 예약 시각에 문자 보내기 | **안 돼요** | 할 일 표나 Sorted Set을 시각 순서로 훑기. [[RD-2부_조회_방식에서_출발하는_자료형_선택#^rd-07\|07장]] |

이 장에서 쓴 명령과 설정이에요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `CONFIG GET notify-keyspace-events` | 지금 켜진 종류 보기 | O(설정 수) | 글자 순서는 바뀌어 보여요(`xE`) |
| `SUBSCRIBE __keyevent@0__:expired` | 만료 소식 듣기 | O(채널 수) | 0은 DB 번호예요 |
| `SET 키 값 PX 밀리초` | 기한과 함께 넣기 | O(1) | 기한은 "이때 지운다"가 아니라 "이때부터 안 보인다"예요 |

### 스스로 확인하기

**핵심 세 문장**

1. 만료 소식은 끝난 시각이 아니라 Redis가 지울 때 나와요.
2. 듣는 연결이 없던 동안의 소식은 다시 오지 않고, 서버가 여럿이면 겹쳐 와요.
3. 꼭 해야 하는 일은 원본의 시각을 훑어 찾고, 원장의 고유 키로 한 번만 해요.

**직접 바꿔 볼 과제**: `ExpiryCharge.java`에서 두 서버가 꺼져 있는 시간을 `400`에서 `50`으로 줄여 보세요. 빠지는 건수는 몇 건이 되고, 0건이 나오면 안전해진 걸까요? [[RD_연습문제#^ex-25|연습문제 25]] · [[RD_연습문제_해설#^sol-25|해설 25]]

**면접 질문**: "Redis 키 만료 이벤트로 예약 작업을 실행하면 어떤 문제가 있나요?" [[RD_면접_질문#^iv-25|면접 질문 25]]

- 꼬리 질문: 그래도 쓴다면 어떤 장치를 함께 두나요?

**다음 장으로 넘어갈 기준**: "늦는 것"과 "빠지는 것"을 나눠 말하면 돼요. 두 장에서 계속 아쉬웠던 것은 **소식이 안 남는다**였어요. 다음은 남는 기록이에요.

### 출처

- 소식이 나오는 때와 설정 글자, 클러스터의 범위: [Redis, Keyspace notifications](https://redis.io/docs/latest/develop/pubsub/keyspace-notifications/)
- 키를 지우는 두 가지 방법: [Redis, EXPIRE](https://redis.io/docs/latest/commands/expire/)
- 직접 실행: `cli/25-expired`, `ch25.LateNotice`, `events.ExpiryCharge`. 시나리오 [[RD_검증_기록과_참고자료#^d02|D02]]. **증거의 수준**: Redis 8.2.13과 MySQL 8.4.13. 10분은 0.15초 간격으로 줄여서 했어요.

---

## 26장. Streams는 누가 어디까지 읽었는지 어떻게 알까? ^rd-26

### 먼저 답부터

**그룹마다 "여기까지 나눠 줬다"는 자리 하나와, "받고 아직 확인하지 않은 것"의 목록을 따로 기억해요.**

![[rd-26-1_기록과_두_가지_자리.svg]]

- **Stream**은 끝에만 덧붙이는 기록장이에요. 읽어도 지워지지 않아요.
- **소비자 그룹**은 함께 일을 나누는 한 팀이에요. 한 건은 팀에서 한 명만 받아요.
- 끝냈다고 알리는 것이 **확인**(`XACK`)이에요. 확인은 목록에서 빼는 것이지 기록을 지우는 것이 아니에요.

### 어떤 일이 있었나요

> 반납 소식을 방송 대신 Streams에 적기로 했어요. 보상 팀과 통계 팀이 같은 기록을 저마다 읽어요. 그런데 통계 팀은 어제 것이 하나도 없다고 하고, 보상 팀은 껐다 켰더니 몇 건이 멈춰 있다고 해요. 기록은 멀쩡히 다 있었어요.

이 장을 마치면 그룹을 어디서 시작할지, 다시 켜진 작업자가 무엇부터 읽을지 정할 수 있어요.

### 실험 전에 정해요: 반납 소식 한 건을 따라가요

| 항목 | 이 장의 내용 |
|---|---|
| 기록장 | `lab05:{A}:events` |
| 한 건 | `1000-0`에 event E1, ride R1, points 200 |
| 그룹과 작업자 | rewards 그룹의 w1, w2 |
| 기대 결과 | 읽은 직후 확인 안 된 것 1건, 확인 뒤 0건, 기록은 그대로 1건 |
| 헷갈리지 말 것 | `1000-0`은 기록의 자리, `E1`은 업무의 번호 |

실제로는 자리 번호를 `*`로 맡겨요. 그러면 `1798115483396-115`처럼 **밀리초 시각과 그 안의 순서**가 붙어요. 이 장은 다시 해도 같게 하려고 작은 번호를 직접 썼어요.

### 번호는 커지기만 하고, 읽어도 남아요

```text out=cli/26-read lines=1-4
> XADD lab05:{A}:log 1000-0 bike B17 state HELD  → "1000-0"
> XADD lab05:{A}:log 1001-0 bike B18 state HELD  → "1001-0"
> XADD lab05:{A}:log 1000-5 bike B19 state HELD
(error) ERR The ID specified in XADD is equal or smaller than the target stream top item
```

이미 1001이 있으면 1000-5는 넣을 수 없어요. 그래서 기록은 늘 번호 순서로 쌓여요. `XRANGE`는 구간을, `XREAD`는 "이 번호 다음부터"를 읽어요. 혼자 읽는다면 마지막 번호를 앱이 기억하면 돼요.

> [!quote]- 실행 기록 원본: 구간 읽기, 이어 읽기, 남은 개수
> ```text out=cli/26-read lines=5-19
> > XRANGE lab05:{A}:log 1000 1000
> 1) 1) "1000-0"
>    2) 1) "bike"
>       2) "B17"
>       3) "state"
>       4) "HELD"
> # 1000-0 다음부터 읽기. 몇 번을 읽어도 그대로 있어요
> > XREAD STREAMS lab05:{A}:log 1000-0
> 1) 1) "lab05:{A}:log"
>    2) 1) 1) "1001-0"
>          2) 1) "bike"
>             2) "B18"
>             3) "state"
>             4) "HELD"
> > XLEN lab05:{A}:log  → (integer) 2
> ```
> `XREAD BLOCK 5000 STREAMS 키 $`처럼 쓰면 새 기록이 올 때까지 5초를 기다려요. 여기서 `$`는 "지금부터 새로 오는 것"이에요. 받은 다음에도 계속 `$`를 쓰면 처리하는 동안 온 것을 건너뛰니, 두 번째부터는 **마지막에 받은 번호**를 써요.

### 받은 것과 끝낸 것을 따로 기억해요

#### 실행 직전: 읽기만 하고 확인하지 않으면요?

```text out=cli/26-group lines=1-3
> XGROUP CREATE lab05:{A}:events rewards 0-0 MKSTREAM     → OK
> XADD lab05:{A}:events 1000-0 event E1 ride R1 points 200  → "1000-0"
> XREADGROUP GROUP rewards w1 COUNT 1 STREAMS lab05:{A}:events >
```

#### 실행 직후: 확인 안 된 것이 1건, 확인하면 0건, 기록은 그대로 1건

```text out=cli/26-group lines=13-19
> XPENDING lab05:{A}:events rewards
1) (integer) 1
2) "1000-0"
3) "1000-0"
4) 1) 1) "w1"
      2) "1"
> XACK lab05:{A}:events rewards 1000-0  → (integer) 1
```

**확인한 다음: 목록은 비고, 기록은 남아요**

```text out=cli/26-group lines=20-25
> XPENDING lab05:{A}:events rewards
1) (integer) 0
2) (nil)
3) (nil)
4) (nil)
> XLEN lab05:{A}:events  → (integer) 1
```

`XPENDING`은 **확인 목록**(PEL, pending entries list)을 보여 줘요. 위에서부터 개수, 가장 작은 번호, 가장 큰 번호, 사람마다 들고 있는 수예요. 마지막 줄의 `XLEN`이 1인 것이 핵심이에요. **확인과 삭제는 다른 일**이에요.

### 같은 0도 자리에 따라 뜻이 달라요

![[rd-26-2_기호_세_개.svg]]

이야기 속 통계 팀은 그룹을 `$`로 만들었어요. 그래서 만들기 전의 기록은 처음부터 자기 몫이 아니었어요. 보상 팀은 다시 켜진 작업자가 `>`만 읽었어요. 자기가 받아 놓고 못 끝낸 것은 `>`로 안 와요.

> [!quote]- 실행 기록 원본: 시작 자리가 다른 두 그룹, 다시 켜진 작업자
> 기록이 하나 있을 때 그룹 둘을 만들고, 하나를 더 넣었어요.
> ```text out=cli/26-start lines=2-28
> > XGROUP CREATE lab05:{A}:events from-now $    → OK
> > XGROUP CREATE lab05:{A}:events from-start 0  → OK
> > XREADGROUP GROUP from-now w1 STREAMS lab05:{A}:events >
> 1) 1) "lab05:{A}:events"
>    2) 1) 1) "1001-0"
>          2) 1) "event"
>             2) "E2"
>             3) "ride"
>             4) "R2"
>             5) "points"
>             6) "200"
> > XREADGROUP GROUP from-start w1 STREAMS lab05:{A}:events >
> 1) 1) "lab05:{A}:events"
>    2) 1) 1) "1000-0"
>          2) 1) "event"
>             2) "E1"
>             3) "ride"
>             4) "R1"
>             5) "points"
>             6) "200"
>       2) 1) "1001-0"
>          2) 1) "event"
>             2) "E2"
>             3) "ride"
>             4) "R2"
>             5) "points"
>             6) "200"
> ```
> 다시 켜진 작업자는 이렇게 읽어요.
> ```text out=cli/26-start lines=29-39
> # 다시 켜진 w1은 > 대신 0으로 자기가 못 끝낸 것부터 읽어요
> > XREADGROUP GROUP from-now w1 STREAMS lab05:{A}:events >  → (nil)
> > XREADGROUP GROUP from-now w1 STREAMS lab05:{A}:events 0
> 1) 1) "lab05:{A}:events"
>    2) 1) 1) "1001-0"
>          2) 1) "event"
>             2) "E2"
>             3) "ride"
>             4) "R2"
>             5) "points"
>             6) "200"
> ```

작업자를 켜는 코드는 **먼저 `0`으로 밀린 것을 다 끝내고, 그다음 `>`로** 넘어가요. 작업자 이름이 켤 때마다 바뀌면 옛 이름의 목록을 아무도 안 봐요. 그 몫은 [[RD-7부_알림과_저장된_메시지#^rd-27|27장]]에서 넘겨받아요.

### 나눠 받으면 끝나는 순서는 달라져요

![[rd-26-3_나누면_순서가_뒤집혀요.svg]]

세 작업자가 3,000건을 나눠 받았어요. 겹친 것은 없었지만, 같은 자전거의 새 버전 다음에 옛 버전을 끝낸 일이 **334번** 있었어요.

> [!quote]- 코드와 실행 기록: 세 명이 나눈 몫과 줄 나누기
> ```text out=probe/ThreeWorkers
> 3,000건을 나눈 몫: {w1=1010, w2=1075, w3=915}, 겹쳐 받은 것 0건
> 같은 자전거인데 새 버전 다음에 옛 버전을 끝낸 것: 334건
> 자전거 번호로 줄을 나누면 B7은 늘 1번 줄이에요
> ```
> 순서가 중요하면 자전거 번호로 **기록장을 여러 개**로 나누고, 기록장마다 한 명만 읽게 해요. Kafka의 파티션과 같은 생각이에요.
> ```java src=ThreeWorkers#split
> int lane = Math.floorMod("B7".hashCode(), 3);  // 자전거마다 늘 같은 줄로
> redis.xadd("lab05:{A}:moves:" + lane, Map.of("bike", "B7", "version", "301"));
> ```

더 간단한 길은 순서를 안 지켜도 되게 하는 거예요. 버전을 견줘 옛것을 버리면([[RD-5부_캐시_설계와_데이터_정합성#^rd-18|18장]]) 누가 언제 끝내든 결과가 같아요.

### 안에서는 백 개씩 묶어 담아요

![[rd-26-4_백_개씩_묶어_담아요.svg]]

기록마다 칸을 따로 만들지 않고 100개나 4KB까지 한 묶음에 붙여 담아요. 묶음 안에서는 첫 기록의 칸 이름을 다시 쓰지 않고, 번호도 차이만 적어요. 묶음은 번호 순서의 나무로 찾아서 가운데부터 읽어도 앞을 훑지 않아요.

> [!quote]- 실행 기록 원본: 1,000건의 속과 메모리
> ```text out=cli/26-inside lines=3-15
> $ docker exec $LAB redis-cli --raw XINFO STREAM 'lab05:{A}:many' | paste - - | grep -E 'length|radix|last'
> length	1000
> radix-tree-keys	10
> radix-tree-nodes	24
> last-generated-id	1798115483396-115
> last-entry	1798115483396-115
> > MEMORY USAGE lab05:{A}:many SAMPLES 0  → (integer) 33304
> > MEMORY USAGE lab05:{A}:list SAMPLES 0  → (integer) 15520
> > CONFIG GET stream-node-max-*
> 1) "stream-node-max-entries"
> 2) "100"
> 3) "stream-node-max-bytes"
> 4) "4096"
> ```
> 같은 내용을 List에 글 하나로 이어 붙여 넣은 것보다 두 배쯤 커요. 번호, 칸 이름, 번호로 찾는 길이 함께 들어 있어서예요. `XREADGROUP`으로 나눠 준 뒤에는 확인 안 된 것만큼 목록이 더해져요.

### 일부러 깨 봐요: Streams도 Redis예요

| 무슨 일 | 결과 | 정할 것 |
|---|---|---|
| 아무도 안 자름 | 메모리가 끝없이 늘어요 | 넣을 때 `MAXLEN ~ 100000`, 넉넉한 여유 |
| Redis가 갑자기 꺼짐 | 최근 기록과 확인이 함께 사라져요 | AOF 설정. [[RD-9부_기록을_보존하고_복원하기#^rd-32\|32장]] |
| 복제 전에 장애 전환 | 넣었다는 답을 받은 기록이 없어요 | `WAIT`, 원본과 대사. [[RD-9부_기록을_보존하고_복원하기#^rd-34\|34장]] |
| 메모리가 가득 차 밀려남 | **기록장 전체**가 사라져요 | 캐시와 다른 Redis에 두기. [[RD-3부_키_설계와_실제_메모리_사용#^rd-11\|11장]] |

### 무엇을 고를까요

```mermaid
flowchart TB
    A{"일을 여러 명이<br/>나눠야 하나?"} -->|아니요, 모두가 다 봐요| B["XREAD<br/>마지막 번호는 앱이 기억"]
    A -->|네| C{"같은 자전거의<br/>순서가 꼭 필요한가?"}
    C -->|아니요, 버전으로 거를 수 있어요| D["소비자 그룹 하나"]
    C -->|네| E["번호로 기록장을 나누고<br/>기록장마다 한 명"]
```

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `XADD 키 * 칸 값 …` | 끝에 기록 붙이기 | O(1) | 자르기를 함께 하면 지운 수만큼 더 |
| `XRANGE 키 시작 끝` | 구간 읽기 | O(돌려준 수) | `COUNT` 없이 `- +`는 전부예요 |
| `XREADGROUP GROUP 그룹 이름 … >` | 새것을 나눠 받기 | O(돌려준 수) | 받는 순간 확인 목록에 들어가요 |
| `XACK 키 그룹 번호` | 끝냈다고 알리기 | 번호마다 O(1) | 기록은 안 지워요 |
| `XPENDING 키 그룹` | 확인 안 된 것 요약 | 작업자가 적으면 O(1) | 자세히 보기는 돌려준 수만큼 |
| `XGROUP CREATE 키 그룹 자리` | 그룹 만들기 | O(1) | `$`면 지난 기록은 안 줘요 |

### 스스로 확인하기

**핵심 세 문장**

1. Streams는 기록을 남기고, 그룹마다 나눠 준 자리와 확인 목록을 따로 기억해요.
2. `XACK`은 목록에서 뺄 뿐 기록을 지우지 않고, 다시 켜지면 `0`으로 밀린 것부터 읽어요.
3. 여러 명이 나눠 받으면 끝나는 순서는 보장되지 않아요.

**직접 바꿔 볼 과제**: `ThreeWorkers.java`에서 한 번에 받는 수를 `count(5)`에서 `count(1)`로 바꿔 보세요. 뒤집힌 횟수가 0이 될까요? [[RD_연습문제#^ex-26|연습문제 26]] · [[RD_연습문제_해설#^sol-26|해설 26]]

**면접 질문**: "Redis Streams의 소비자 그룹은 메시지를 어떻게 나누고 추적하나요?" [[RD_면접_질문#^iv-26|면접 질문 26]]

- 꼬리 질문: `XACK`한 메시지는 언제 지워지나요?

**다음 장으로 넘어갈 기준**: `>`와 `0`, 그룹의 `$`와 `0`을 헷갈리지 않으면 돼요. 이제 받은 작업자가 **죽었을 때**를 봐요.

### 출처

- 기록, 그룹, 확인 목록: [Redis, Streams](https://redis.io/docs/latest/develop/data-types/streams/)
- 시작 자리와 읽는 기호: [XGROUP CREATE](https://redis.io/docs/latest/commands/xgroup-create/), [XREADGROUP](https://redis.io/docs/latest/commands/xreadgroup/)
- 직접 실행: `cli/26-read`, `cli/26-group`, `cli/26-start`, `cli/26-inside`, `ch26.ThreeWorkers`. 시나리오 [[RD_검증_기록과_참고자료#^d03|D03]]. **증거의 수준**: Redis 8.2.13 한 대. 뒤집힌 횟수는 돌릴 때마다 달라요.

---

## 27장. 작업자가 중단되면 지급을 누가 이어받을까? ^rd-27

### 먼저 답부터

**오래 확인되지 않은 것을 다른 작업자가 `XAUTOCLAIM`으로 넘겨받아요. 그러면 같은 일이 두 번 올 수 있어서, 지급 원장이 한 번만 주게 막아야 해요.**

![[rd-27-1_죽은_작업자의_일_이어받기.svg]]

- 저절로 넘어가지 않아요. **누군가 주기적으로** 넘겨받는 코드를 돌려야 해요.
- 원장에 **먼저 커밋하고, 그다음 확인**해요. 거꾸로 하면 죽었을 때 지급이 사라져요.
- 다 확인됐다고 다 지급된 것은 아니에요. **반납과 원장을 견줘** 빠진 것을 찾아요.

### 어떤 일이 있었나요

> 반납 보상 200점이 안 들어왔다는 문의가 왔어요. 기록장에는 반납 소식이 있었고, 받은 작업자는 어제 메모리가 모자라 죽은 서버였어요. 다른 작업자들은 새 소식만 기다리고 있었어요. 손으로 다시 넣었더니 이번에는 400점이 된 손님이 나왔어요.

이 장을 마치면 죽은 작업자의 일을 이어받고, 두 번 와도 한 번만 주고, 빠진 지급을 찾아낼 수 있어요.

### 실험 전에 정해요: 하나의 반납에는 200점을 한 번만

| 항목 | 이 장의 내용 |
|---|---|
| 시작 | A 지역의 U1, 잔액 1,000점, 반납 R1 |
| 기록 | `1000-0`에 event E1, ride R1, points 200 |
| 죽이는 자리 | 읽은 직후, 원장에 커밋한 직후. 자바 프로세스를 정말로 없애요 |
| 기대 결과 | 어디서 죽어도 이어받은 뒤 잔액 1,200점, 지급 1건 |
| 있으면 안 되는 일 | 1,000점(빠짐), 1,400점(두 번) |

### 넘겨받으면 배달 횟수가 하나 늘어요

```text out=cli/27-claim lines=18-21
# w1이 멈췄어요. w2가 넘겨받아요
> XAUTOCLAIM lab05:{A}:events rewards w2 0 0-0 COUNT 10
1) "0-0"
2) 1) 1) "1000-0"
```

**넘겨받은 뒤의 목록: 맡은 사람은 w2, 배달은 두 번째예요**

```text out=cli/27-claim lines=29-33
> XPENDING lab05:{A}:events rewards - + 10
1) 1) "1000-0"
   2) "w2"
   3) (integer) 52
   4) (integer) 2
```

`0`은 "0밀리초 넘게 멈춘 것", 즉 모두예요. 시험이라 이렇게 했어요. `XAUTOCLAIM`의 답은 `0-0`으로 시작해요. **한 바퀴를 다 봤다**는 뜻이고, 다른 번호가 오면 거기서부터 또 불러야 해요. `XPENDING`은 번호, 지금 맡은 사람, 멈춘 시간(ms), 배달 횟수를 차례로 보여 줘요.

```java src=Worker#takeover
static final int MOST = 3;                             // 이만큼 실패하면 따로 빼요
/** 오래 확인되지 않은 것을 넘겨받아요. 자꾸 실패하는 것은 격리해요. */
int takeOver(long idleMs) {
    String cursor = "0-0"; int done = 0;
    do {
        var claimed = redis.xautoclaim(STREAM, new XAutoClaimArgs<String>()
                .consumer(Consumer.from(GROUP, me))
                .minIdleTime(idleMs).startId(cursor).count(10));
        for (var m : claimed.getMessages()) {
            try { handle(m); done++; }
            catch (Exception failed) {
                if (deliveries(m.getId()) >= MOST) setAside(m, failed);
            }
        }
        cursor = claimed.getId();  // 0-0이 돌아오면 한 바퀴를 다 봤어요
    } while (!cursor.equals("0-0"));
    return done;
}
```

### 어디서 죽어도 1,200점이에요

#### 실행 직전: 커밋한 뒤 죽었으면, 이어받은 사람이 또 주지 않나요?

```java src=Worker#work
/** 새 메시지를 읽어 처리해요. 처리한 결과를 돌려줘요. */
String next() throws Exception {
    var got = redis.xreadgroup(Consumer.from(GROUP, me),
            XReadArgs.Builder.count(1).block(200),
            XReadArgs.StreamOffset.lastConsumed(STREAM));    // >와 같아요
    return got.isEmpty() ? null : handle(got.getFirst());
}
String handle(StreamMessage<String, String> m) throws Exception {
    var b = m.getBody();
    String result = rewards.handle("A", b.get("event"), b.get("ride"), "U1",
            Integer.parseInt(b.get("points")));        // 1. 원장에 커밋하고
    afterCommit.run();
    redis.xack(STREAM, GROUP, m.getId());              // 2. 그다음 확인해요
    return result;
}
```

#### 실행 직후: 두 자리 모두 지급 1건, 잔액 1,200점이에요

```text out=events/Takeover
w1이 읽은 직후 죽음(코드 137): 지급 0건, 잔액 1000, 확인 안 된 것 1건 {w1=1}
   새 메시지를 기다리는 w2: null
   0.3초 넘게 멈춘 것을 넘겨받으면: 처리 1건, 지급 1건, 잔액 1200, 확인 안 된 것 0건 {}
w1이 커밋 직후 죽음(코드 137): 지급 1건, 잔액 1200, 확인 안 된 것 1건 {w1=1}
   새 메시지를 기다리는 w2: null
   0.3초 넘게 멈춘 것을 넘겨받으면: 처리 1건, 지급 1건, 잔액 1200, 확인 안 된 것 0건 {}
```

`null`이 중요해요. 새것을 기다리는 w2에게는 **아무것도 오지 않았어요.** w1이 받은 것은 w1의 목록에 있으니까요.

확인을 먼저 하고 지급하면 두 번 줄 일은 없지만, 그 사이에 죽으면 목록에서도 빠져서 **아무도 다시 안 봐요.** 두 번 오는 것은 막을 수 있고, 사라진 것은 못 찾아요. 그래서 이 순서를 골라요.

### 받은 기록과 지급 기록, 고유 키가 두 개예요

![[rd-27-2_네_번_받고_한_번_지급.svg]]

**수신 기록**(inbox)은 "이 이벤트를 처리했나"를, **지급 원장**은 "이 반납에 이미 줬나"를 막아요. 발행하는 쪽이 같은 반납을 새 번호로 다시 보내면 수신 기록은 못 막고, 원장이 막아요.

```java src=Rewards#pay
public String handle(String tenant, String event, String ride, String rider,
                     int points) throws SQLException {
    try (var c = db.source.getConnection()) {
        c.setAutoCommit(false); String result;
        if (!insert(c, "INSERT INTO inbox VALUES (?,'rewards',?,?,?)",
                tenant, event, ride, points))
            result = sameBody(c, tenant, event, ride, points)
                    ? "이미 받은 이벤트" : conflict(c, tenant, event, points);
        else if (!insert(c, "INSERT INTO reward VALUES (?,?,'RETURN',?,?)",
                tenant, ride, rider, points))
            result = "이미 준 보상";  // 다른 이벤트가 같은 반납을 가리켜요
        else {
            addPoints(c, tenant, rider, points);
            result = "지급";
        }
        c.commit();  // 받은 기록, 지급, 잔액이 함께 남아요
        return result;
    }
}
```

> [!note]- 코드 읽기: 네 개의 표
> ```java src=Rewards#tables
> public static final String TABLES = """
>         CREATE TABLE inbox (                 -- 이 소비자가 받아서 처리한 이벤트
>             tenant_id VARCHAR(8), consumer_name VARCHAR(24), event_id VARCHAR(24),
>             ride_id VARCHAR(24) NOT NULL, points INT NOT NULL,
>             PRIMARY KEY (tenant_id, consumer_name, event_id)
>         );
>         CREATE TABLE reward (                -- 지급 원장. 반납과 규칙마다 한 줄
>             tenant_id VARCHAR(8), ride_id VARCHAR(24), rule_name VARCHAR(16),
>             rider_id VARCHAR(24) NOT NULL, points INT NOT NULL,
>             PRIMARY KEY (tenant_id, ride_id, rule_name)
>         );
>         CREATE TABLE balance (tenant_id VARCHAR(8), rider_id VARCHAR(24), points INT NOT NULL,
>             PRIMARY KEY (tenant_id, rider_id)
>         );
>         CREATE TABLE conflict (event_id VARCHAR(24), seen_points INT, came_points INT);
>         """;
> ```
> 표와 이름은 동시성 교재의 [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-29|29장]]과 같은 생각이에요. 그쪽은 Kafka로 받았고, 원장이 막는 방법은 똑같아요. **무엇으로 전하든 한 번만 주는 일은 원장이 해요.**

> [!quote]- 실행 기록 원본: 네 번 받기와 작업자 20명
> ```text out=events/SameReward
> E1, 200점 → 지급                 인정한 이벤트 1, 지급 1건, 잔액 1200
> E1, 200점 → 이미 받은 이벤트     인정한 이벤트 1, 지급 1건, 잔액 1200
> E2, 200점 → 이미 준 보상         인정한 이벤트 2, 지급 1건, 잔액 1200
> E1, 900점 → 본문 충돌, 격리      인정한 이벤트 2, 지급 1건, 잔액 1200
> 격리한 것: [E1 200 900]
> 작업자 20명이 반납 R2를 함께 처리: {이미 받은 이벤트=15, 이미 준 보상=4, 지급=1}, 지급 1건
> ```

같은 번호 E1에 900점이 온 것은 재전달이 아니라 **보낸 쪽의 오류**예요. 조용히 버리면 아무도 모르니 따로 적어 둬요.

### 살아 있는데 느린 작업자의 일도 넘어가요

기다리는 시간을 0.1초로 줄이고, 처리에 0.6초 걸리는 w1을 뒀어요. w2가 넘겨받아 먼저 지급했고, 늦게 끝난 w1은 `이미 받은 이벤트`를 받았어요. 잔액은 1,200점이에요.

> [!quote]- 실행 기록 원본: 느린 w1과 급한 w2
> ```text out=events/StillAlive
> 0.1초만 기다리고 넘겨받은 w2: 1건 처리, 인정한 이벤트 1, 지급 1건, 잔액 1200
> 늦게 끝난 w1: 이미 받은 이벤트, 인정한 이벤트 1, 지급 1건, 잔액 1200
> ```

[[RD-6부_카운터와_멱등성과_분산_락#^rd-22|22장]]의 임대와 같아요. Redis는 죽은 것과 느린 것을 구별하지 못해요. 기다리는 시간은 **가장 오래 걸리는 정상 처리보다 넉넉히** 잡되, 틀려도 괜찮게 원장을 두는 것이 먼저예요.

### 자꾸 실패하는 한 건은 따로 빼요

점수 칸에 `이백`이라고 적힌 메시지는 몇 번을 넘겨받아도 실패해요. 배달 횟수를 보고 세 번째에 다른 기록장으로 옮겨요. **격리**(dead letter)라고 해요.

```java src=Worker#aside
void setAside(StreamMessage<String, String> m, Exception why) {
    var body = new java.util.LinkedHashMap<>(m.getBody());
    body.put("from", m.getId()); body.put("why", why.getClass().getSimpleName());
    redis.multi();
    redis.xadd(DEAD, body);                            // 따로 모아 사람이 보고
    redis.xack(STREAM, GROUP, m.getId());              // 원래 줄은 이어 가게 해요
    redis.exec();
}
```

**결과: 뒤의 메시지는 막히지 않고, 깨진 것만 빠졌어요**

```text out=events/Poison
읽어서 처리: 지급
읽어서 처리: 오류 NumberFormatException
읽어서 처리: 지급
2번째 배달 뒤: 확인 안 된 것 1건, 배달 횟수 2, 격리된 것 0건
3번째 배달 뒤: 확인 안 된 것 0건, 격리된 것 1건
격리된 메시지: {event=E2, from=2-0, points=이백, ride=R2, why=NumberFormatException}
인정한 이벤트 2, 지급 2건, 잔액 1400
```

격리한 것은 끝난 것이 아니에요. 개수에 알림을 걸고, 고친 뒤 다시 넣는 사람을 정해 두세요. DB가 잠깐 꺼진 것 같은 **모두가 겪는 실패**까지 세면 멀쩡한 것이 줄줄이 격리돼요. 그때는 횟수를 세지 말고 읽기를 멈춰요.

### 일부러 깨 봐요: 확인 전에 본문이 잘리면

메모리를 아끼려고 기록장을 짧게 유지했어요. w1이 R2를 받고 멈춘 사이, 본문이 잘려 나갔어요.

```text out=cli/27-trim lines=11-16
# w1이 확인하기 전에 본문을 모두 잘라내요
> XTRIM lab05:{A}:events MAXLEN = 0  → (integer) 2
> XPENDING lab05:{A}:events rewards
1) (integer) 1
2) "1001-0"
3) "1001-0"
```

**w2가 넘겨받으려 하면: 줄 본문이 없어요**

```text out=cli/27-trim lines=19-24
> XAUTOCLAIM lab05:{A}:events rewards w2 0 0-0 COUNT 10
1) "0-0"
2) (empty array)
3) 1) "1001-0"
> XPENDING lab05:{A}:events rewards
1) (integer) 0
```

목록에는 번호가 남았는데 본문이 없어요. `XAUTOCLAIM`은 넘겨줄 것이 없어 빈 목록을 주고, 마지막 줄에 **지워진 번호** `1001-0`을 알려 주며 목록에서도 빼요. 이제 확인 안 된 것은 0건이에요.

![[rd-27-3_본문이_먼저_잘리면.svg]]

원본의 반납 표와 원장을 견주면 드러나요. 이것이 **대사**예요.

```java src=Reconcile#lost
static final String MISSING = """
        SELECT r.ride_id FROM returned_ride r
        LEFT JOIN reward w
          ON w.tenant_id = r.tenant_id AND w.ride_id = r.ride_id
         AND w.rule_name = 'RETURN'
        WHERE r.tenant_id = 'A' AND w.ride_id IS NULL
        ORDER BY r.ride_id
        """;
```

**결과: R2가 드러나고, 다시 지급하니 누락이 0건이에요**

```text out=events/Reconcile lines=1-6
잘린 뒤: 확인 안 된 것 1건, 본문 0건
w2가 넘겨받아 처리한 것: 0건, 이제 확인 안 된 것 0건
Streams만 보면 다 끝났어요. 원장은: 인정한 이벤트 1, 지급 1건, 잔액 1200
반납했는데 지급이 없는 것: [R2]
   R2 다시 지급: 지급
남은 누락: [], 인정한 이벤트 2, 지급 2건, 잔액 1400
```

**합계만 견주면: 틀린 것도 맞아 보여요**

```text out=events/Reconcile lines=8-9
   반납 2건 × 200 = 400점, 느슨한 원장의 합계 400점. 같아 보여요
   반납마다 견주면: [R1 2건, R2 0건]
```

반납 두 건에 지급 합계 400점으로 **합은 맞는데** R1에 두 번, R2에 0번이었어요. 합계가 아니라 **하나하나** 견줘야 해요.

> [!quote]- 8.2부터: 모두가 확인한 것만 자르기
> `XTRIM … ACKED`는 모든 그룹이 확인한 것만 지워요. 처리 중인 E2와 아직 안 읽은 E3은 남았어요. `XACKDEL`은 확인하면서 지울 수 있으면 지워요.
> ```text out=cli/27-keep lines=1-23
> # 셋 가운데 E1만 확인했어요. E2는 처리 중, E3은 아직 안 읽었어요
> > XACK lab05:{A}:events rewards 1000-0  → (integer) 1
> # 모든 그룹이 확인한 것만 잘라요 (8.2부터)
> > XTRIM lab05:{A}:events MAXLEN = 0 ACKED  → (integer) 1
> > XRANGE lab05:{A}:events - +
> 1) 1) "1001-0"
>    2) 1) "event"
>       2) "E2"
>       3) "ride"
>       4) "R2"
>       5) "points"
>       6) "200"
> 2) 1) "1002-0"
>    2) 1) "event"
>       2) "E3"
>       3) "ride"
>       4) "R3"
>       5) "points"
>       6) "200"
> # 확인하면서 바로 지우기 (8.2부터)
> > XACKDEL lab05:{A}:events rewards ACKED IDS 1 1001-0
> 1) (integer) 1
> > XLEN lab05:{A}:events  → (integer) 1
> ```
> 대신 멈춘 그룹 하나가 있으면 **영영 안 지워져요.** 메모리를 잃는 쪽과 메시지를 잃는 쪽 가운데 고르는 일이에요. 기본값은 예전처럼 본문만 지우고 목록은 남기는 `KEEPREF`예요.

### 무엇을 고를까요: Pub/Sub, Streams, Kafka

![[rd-27-4_세_가지_전달_방법.svg]]

**Kafka**는 기록을 디스크에 정해 둔 기간만큼 두는 전용 저장소예요. 그룹마다 **다음에 읽을 자리 하나**만 기억해요. 그래서 자리를 되돌리면 지난 것을 통째로 다시 읽을 수 있어요.

> [!quote]- 실행 기록 원본: Kafka에서 두 그룹이 읽고, 자리를 되돌려 다시 읽기
> Kafka 4.1.1을 한 대 켜서 같은 일을 했어요.
> ```text out=events/kafka
> # 파티션 하나짜리 토픽에 세 건을 보내요. 자전거 번호가 키예요
> Created topic rides.
> # 그룹 rewards가 읽어요
> Partition:0	Offset:0	B17	E1
> Partition:0	Offset:1	B17	E2
> Partition:0	Offset:2	B18	E3
>    파티션 0, 다음에 읽을 자리 3, 끝 3, 남은 것 0
> # 그룹 stats도 처음부터 모두 읽어요. 읽었다고 지워지지 않아요
> Partition:0	Offset:0	B17	E1
> Partition:0	Offset:1	B17	E2
> Partition:0	Offset:2	B18	E3
> # rewards를 E2부터 다시 읽게 되돌려요
>    파티션 0, 다음에 읽을 자리 1, 끝 3, 남은 것 2
> Partition:0	Offset:1	B17	E2
> Partition:0	Offset:2	B18	E3
> ```

| 견줄 것 | Pub/Sub | Streams | Kafka |
|---|---|---|---|
| 보존 | 없음 | 자르기 전까지, Redis의 메모리만큼 | 정한 기간이나 크기까지 디스크에 |
| 재생 | 못 해요 | 남은 범위에서 번호로 | 자리를 되돌려 처음부터라도 |
| 소비 위치 | 없음 | 나눠 준 자리 + 확인 목록 | 파티션마다 자리 하나 |
| 한 건만 실패했을 때 | 사라짐 | 그 한 건만 목록에 남아요 | 자리를 못 옮기거나, 따로 빼고 넘어가야 해요 |
| 같은 업무의 순서 | 한 연결이 듣는 동안 | 나눠 받으면 끝나는 순서는 깨짐 | 키가 같으면 한 파티션, 한 소비자가 순서대로 |
| 작업자가 죽으면 | 놓침 | 남이 직접 넘겨받는 코드가 필요 | 남은 소비자에게 파티션이 저절로 넘어가요 |
| 서버가 죽으면 | 놓침 | 복제 전이면 최근 것을 잃을 수 있어요 | 복제본 여럿이 받은 뒤 답하게 정할 수 있어요 |
| 늘리는 방법 | 듣는 연결만큼 일이 늘어요 | 기록장을 앱이 여러 개로 나누기 | 파티션을 늘리기 |
| 팀이 더 돌볼 것 | 없음 | Redis의 메모리와 자르기 | 브로커 여러 대, 디스크, 버전 올리기 |

Kafka의 순서, 장애 복구, 늘리는 방법은 공식 문서로 확인한 것이고, 여기서 돌려 보지는 않았어요.

```mermaid
flowchart TB
    A{"다시 이은 사람에게<br/>지난 소식이 꼭 필요한가?"} -->|아니요| B["Pub/Sub<br/>+ 지금 값 다시 읽기"]
    A -->|네| C{"며칠 치를 두고<br/>여러 팀이 다시 읽나?"}
    C -->|아니요, 처리하면 끝| D["Streams<br/>이미 Redis를 돌보고 있다면"]
    C -->|네| E["Kafka<br/>돌볼 사람이 있다면"]
    B & D & E --> F["한 번만 주기: 원장의 고유 키<br/>빠진 것 찾기: 원본과 대사"]
```

이 장에서 쓴 명령의 비용이에요.

| 명령 | 하는 일 | 시간 복잡도 | 조심할 것 |
|---|---|---|---|
| `XAUTOCLAIM 키 그룹 이름 ms 자리` | 오래 멈춘 것 넘겨받기(6.2부터) | `COUNT`가 작으면 O(1) | 답의 첫 번호가 `0-0`일 때까지 불러요 |
| `XPENDING 키 그룹 IDLE ms - + 10` | 오래 멈춘 것 자세히 보기 | 훑은 수만큼 | 배달 횟수로 격리를 정해요 |
| `XTRIM 키 MAXLEN ~ 수` | 오래된 것 자르기 | O(지운 수) | 확인 안 된 것도 잘려요 |
| `XTRIM … ACKED`, `XACKDEL` | 모두 확인한 것만 지우기(8.2부터) | O(지운 수), 번호마다 O(1) | 멈춘 그룹이 있으면 쌓여요 |

### 스스로 확인하기

**핵심 세 문장**

1. 확인되지 않은 일은 저절로 넘어가지 않아서, 오래된 것을 넘겨받는 코드를 돌려야 해요.
2. 원장에 커밋한 다음 확인하고, 수신 기록과 지급 원장의 고유 키로 한 번만 줘요.
3. 확인 안 된 것이 0건이어도 지급이 빠졌을 수 있어, 원본과 하나하나 견줘요.

**직접 바꿔 볼 과제**: `Worker.java`의 `handle`에서 확인(`xack`)을 지급보다 앞으로 옮겨 보세요. "커밋 직후"가 아니라 **지급 직전**에 죽으면 잔액은 얼마이고, 누가 찾아내나요? [[RD_연습문제#^ex-27|연습문제 27]] · [[RD_연습문제_해설#^sol-27|해설 27]]

**면접 질문**: "메시지를 정확히 한 번만 처리하려면 어떻게 설계하나요?" [[RD_면접_질문#^iv-27|면접 질문 27]]

- 꼬리 질문: Streams 대신 Kafka를 고르는 기준은 무엇인가요?

**다음 장으로 넘어갈 기준**: 여러분의 메시지 하나를 골라 "두 번 오면", "안 오면"을 누가 알아채는지 말하면 돼요. 8부에서는 지금까지의 코드를 **Java, Kotlin, Spring**에 제대로 연결해요.

### 출처

- 넘겨받기와 지워진 번호, 배달 횟수: [XAUTOCLAIM](https://redis.io/docs/latest/commands/xautoclaim/), [Redis, Streams](https://redis.io/docs/latest/develop/data-types/streams/)
- 확인한 것만 자르기: [XTRIM](https://redis.io/docs/latest/commands/xtrim/), [XACKDEL](https://redis.io/docs/latest/commands/xackdel/)
- Kafka의 보존, 자리, 전달의 의미: [Apache Kafka, Design](https://kafka.apache.org/documentation/#design)
- 직접 실행: `cli/27-claim`, `cli/27-trim`, `cli/27-keep`, `events.Takeover`, `events.SameReward`, `events.StillAlive`, `events.Poison`, `events.Reconcile`, `events/kafka.sh`. 시나리오 [[RD_검증_기록과_참고자료#^d04|D04]], [[RD_검증_기록과_참고자료#^d05|D05]], [[RD_검증_기록과_참고자료#^d06|D06]]. **증거의 수준**: Redis 8.2.13, MySQL 8.4.13, Kafka 4.1.1 모두 한 대씩. Kafka의 복제와 장애 전환은 돌려 보지 않았어요.

---

이전: [[RD-6부_카운터와_멱등성과_분산_락|6부]] · [[RD_학습_로드맵|학습 로드맵]] · 다음: [[RD-8부_Java와_Kotlin과_Spring에서_실제로_연결하기|8부]]
