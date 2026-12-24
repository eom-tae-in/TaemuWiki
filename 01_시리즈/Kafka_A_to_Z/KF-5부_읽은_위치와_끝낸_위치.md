---
tags: [infra, spring]
---
# 5부. 읽은 위치와 끝낸 위치 ^part-5

이전: [[KF-4부_누구에게_어떤_순서로_보일까|4부]] · [[KF_학습_로드맵|학습 로드맵]] · 다음: [[KF-6부_한_번_처리했다는_말의_범위|6부]]

> [!abstract] 5부에서 할 수 있게 되는 일
> 받은 것, 건네받은 것, 끝낸 것, 저장한 것을 따로 세요. 자동 커밋이 언제 레코드를 버리는지 보고, 서버가 바뀌는 순간에 무엇을 해도 되는지 가려요. 마지막에는 여러 스레드로 일하면서도 빠뜨리지 않는 소비자를 직접 만들어요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[KF-5부_읽은_위치와_끝낸_위치#^kf-16\|16장]] | poll 한 번에 어디까지 읽을까? | 밀린 양이 어디에 쌓여 있는지 찾고, 넘치기 전에 멈춰요 |
| [[KF-5부_읽은_위치와_끝낸_위치#^kf-17\|17장]] | 다시 켜면 몇 번부터 읽을까? | 저장하는 때를 골라 "빠짐"과 "두 번" 중 하나를 정해요 |
| [[KF-5부_읽은_위치와_끝낸_위치#^kf-18\|18장]] | 처리 중에 파티션을 다른 소비자에게 넘기면 어떻게 될까? | 늦게 깨어난 서버의 쓰기를 막아요 |
| [[KF-5부_읽은_위치와_끝낸_위치#^kf-19\|19장]] | 병렬 작업이 순서대로 끝나지 않아도 커밋해도 될까? | 이어서 끝난 데까지만 저장하는 코드를 써요 |

---

## 16장. poll 한 번에 어디까지 읽을까? ^kf-16

### 먼저 답부터

**`poll`은 소비자가 미리 받아 둔 통에서 정한 건수만큼만 꺼내 줘요. 받아 둔 것, 건네받은 것, 끝낸 것은 서로 다른 숫자예요.**

![[kf-16-1_세_개의_진도.svg]]

- 브로커에 다녀오는 일(fetch)과 `poll`은 **따로** 움직여요. 한 번 다녀와서 열 번 나눠 받기도 해요.
- `position`은 "다음에 **건네줄** 번호"예요. 끝냈다는 뜻도, 저장했다는 뜻도 아니에요.
- 일이 느리면 `poll`을 멈추지 말고 `pause`로 **받는 것만** 멈춰요.

### 어떤 일이 있었나요

> 보상 서비스가 새벽마다 메모리 부족으로 꺼졌어요. 밀린 반납이 2만 건 있는 날에만 그랬어요. 코드는 단순했어요. `poll`로 받은 것을 큐에 넣고, 다른 스레드가 꺼내서 처리했어요.

이 장을 마치면 밀린 일이 브로커, 소비자의 통, 우리 큐 중 어디에 쌓였는지 말할 수 있어요.

### 입력과 기대값: 1,000건을 100건씩

반납 1,000건이 있고 `max.poll.records=100`이에요. `poll`을 열 번 부르면 브로커에는 몇 번 다녀올까요? 다섯 번째 `poll` 뒤에만 오프셋을 커밋해요.

| `poll` | 받은 건수 | `position` | 저장한 위치 | 브로커에 다녀온 횟수 |
|---:|---:|---:|---:|---:|
| 1 | 100 | 예상: 100 | 예상: 없음 | **?** |
| 10 | 100 | 예상: 1,000 | **?** | **?** |

### 한 번 다녀와서 열 번 나눠 받아요

**코드: poll 열 번**

```java src=PollSizes#poll
try (var c = consumer(group, "max.poll.records", 100)) {
    c.assign(List.of(tp));
    for (int n = 1; n <= 10; n++) {
        var records = c.poll(Duration.ofSeconds(5));
        show(n, records.count(), c.position(tp),
                saved(group, topic, 0), trips(c));
        if (n == 5) c.commitSync();
    }
}
```

#### 실행 직전: 브로커에는 몇 번 다녀올까요?

`poll`마다 한 번이면 열 번이에요.

#### 실행 직후: 한 번이에요

**실행 결과: 네 숫자가 따로 움직여요**

```text out=java/PollSizes lines=1-6
poll  받은 건수  position  저장한 위치  브로커에 다녀온 횟수
   1        100       100           없음  1
   2        100       200           없음  1
   3        100       300           없음  1
   6        100       600          500  1
  10        100      1000          500  1
```

첫 요청에서 1,000건이 모두 왔어요. 소비자는 그것을 **안에 있는 통**(버퍼)에 두고 100건씩 꺼내 줬어요. `position`은 `poll`마다 100씩 나아가지만, 저장한 위치는 커밋한 500에 그대로 있어요.

| 숫자 | 누가 알고 있나 | 꺼지면 |
|---|---|---|
| 받아 둔 것 | 소비자의 메모리 | 사라져요. 다시 받으면 돼요 |
| `position` | 소비자의 메모리 | 사라져요 |
| 끝낸 것 | **우리 코드만** 알아요 | 어딘가에 적지 않았다면 사라져요 |
| 저장한 위치 | 브로커(`__consumer_offsets`) | 남아요. 여기서 다시 시작해요 |

**정확히 말하면** `max.poll.records`(기본 500)는 `poll`이 돌려줄 건수만 정하고, 네트워크로 받는 양은 바꾸지 않아요. 받는 양은 바이트로 정해요. 파티션마다 `max.partition.fetch.bytes`(기본 1MB), 한 번의 답 전체는 `fetch.max.bytes`(기본 50MB)예요. 그런데 이 값도 **딱 자르는 선은 아니에요.** 첫 묶음 하나가 더 크면 그것은 그대로 보내요. 안 그러면 큰 레코드 하나 앞에서 영영 못 나아가니까요.

**실행 결과: 1,000바이트까지라고 했지만**

```text out=java/PollSizes lines=7
한 번에 1,000바이트까지라고 정함 → 받은 한 건의 크기 120,000바이트
```

### 모아 받으면 덜 다녀오지만 늦어요

1초에 20건쯤 오는 한산한 토픽에서 "이만큼 모일 때까지 기다렸다가 주세요"를 바꿔 봤어요.

![[kf-16-3_모아_받기.svg]]

`fetch.min.bytes`는 모일 양, `fetch.max.wait.ms`는 기다릴 시간이에요. **둘 중 먼저 채워지는 쪽**에서 답이 와요. 기본값은 1바이트와 500ms라 한 건만 있어도 바로 와요. 손님이 기다리는 일이면 그대로 두고, 통계처럼 늦어도 되는 일이면 모아서 브로커의 일을 줄여요. [[KF-3부_보내는_쪽의_성공_조건#^kf-10|10장]]에서 본 `linger.ms`의 받는 쪽 짝이에요.

### 일부러 깨 봐요: 받는 대로 큐에 쌓아요

일은 한 건에 0.3ms쯤 걸리고 `poll`은 훨씬 빨라요. 2만 건을 앞에 두고 3초 동안 돌렸어요.

![[kf-16-2_쌓기와_멈추기.svg]]

**실행 결과: 3초 뒤의 position과 끝낸 것**

```text out=java/Backlog
그냥 쌓기 → 3초 뒤 position 20,000, 끝낸 것 9,643
  큐에 쌓인 가장 많은 건수 19,740
1,000건이 넘으면 pause → 3초 뒤 position 11,240, 끝낸 것 10,325
  큐에 쌓인 가장 많은 건수 1,335, 멈춘 횟수 11
```

그냥 쌓으면 `position`은 20,000인데 끝낸 것은 그 절반쯤이에요. 나머지는 **우리 메모리**에 있어요. 밖에서 보면 더 헷갈려요. 이때 `position`을 커밋해 두었다면 감시 화면의 밀린 양은 0이에요. 그런데 아직 1만 건이 남았고, 꺼지면 사라져요.

### 고치고 다시 재요: poll은 부르되 받지는 않아요

**코드: 넘치면 멈추고, 줄면 다시**

```java src=Backlog#pause
for (var r : c.poll(Duration.ofMillis(100))) queue.add(r);
if (limited && queue.size() > 1000 && c.paused().isEmpty()) {
    c.pause(c.assignment());                  // 그만 주세요. poll은 계속 불러요
    pauses++;
}
if (queue.size() < 500) c.resume(c.paused()); // 다시 주세요
```

`pause`는 "이 파티션은 당분간 주지 마세요"예요. `poll`은 계속 불러요. `poll`을 아예 안 부르면 그룹에서 쫓겨나거든요([[KF-5부_읽은_위치와_끝낸_위치#^kf-18|18장]]). 쌓인 건수가 1,400건을 넘지 않았고 끝낸 양은 비슷해요. **빨라진 것이 아니라 안전해진 거예요.**

멈춘 동안 놓치는 것도 없어요. 한 파티션만 멈췄다가 이어 받아 봤어요.

**실행 결과: 0번만 멈췄다가 다시 받기**

```text out=java/PauseOne
첫 poll: [A0, A1]
파티션 0을 멈추고 1초: [B0, B1, B2, B3, B4, B5], 멈춘 쪽 position 2
다시 받기: [A2, A3, A4, A5]
```

```mermaid
stateDiagram-v2
    direction LR
    받는중 --> 멈춤: 쌓인 것이 1,000건 넘음, pause
    멈춤 --> 받는중: 500건 아래로 줄어듦, resume
    멈춤 --> 멈춤: poll은 계속 부름(빈손)
```

**남는 위험**: 멈추는 기준보다 조금 더 쌓여요. `poll` 한 번에 500건씩 오니 1,000건을 넘긴 순간 1,500건 가까이 될 수 있어요. 메모리는 `기준 + max.poll.records`로 잡아요. 그리고 `pause`한 파티션은 재할당으로 떠났다 돌아오면 다시 받는 상태로 시작해요.

### 무엇을 고를까요

| 상황 | 고를 것 | 까닭 |
|---|---|---|
| 한 건이 빠르고 순서대로 | `poll` 반복 안에서 그대로 처리 | 큐도 `pause`도 필요 없어요. 가장 단순해요 |
| 한 건이 느려서 한 묶음이 몇 분 | `max.poll.records`를 줄여요 | 다음 `poll`을 제때 불러요 |
| 여러 스레드로 나눠 해요 | 제한된 큐와 `pause` | 넘치지 않고 그룹에 남아요 |
| 한산하고 급하지 않아요 | `fetch.min.bytes`를 올려요 | 요청 수가 60번에서 7번으로 줄었어요 |

> [!note]- 더 깊이: 밀린 양을 세는 세 가지 방법
> 감시 도구가 보여 주는 **밀린 양**(lag)은 보통 `끝 번호 - 저장한 위치`예요. 커밋을 늦게 하면 실제보다 크게, 처리 전에 커밋하면 실제보다 작게 보여요. 소비자 안의 지표 `records-lag`는 `끝 번호 - position`이라 큐에 쌓인 것을 못 봐요. "진짜 남은 일"은 `끝 번호 - 끝낸 것`인데, 끝낸 것은 앱만 알아요. 그래서 큐 길이를 앱의 지표로 따로 내보내요([[KF-12부_지연과_비용과_접근_권한과_복구#^kf-44|44장]]).

> [!note]- 더 깊이: 한 파티션을 다 비우고 다음으로 가기도 해요
> 파티션 둘을 맡은 소비자가 번갈아 읽을 것 같지만, 통에 받아 둔 한 파티션의 묶음을 다 꺼낸 뒤에 다음 파티션으로 넘어가요. [[KF-5부_읽은_위치와_끝낸_위치#^kf-18|18장]]의 실험을 만들 때 실제로 만났어요. 0번 파티션 1,500건을 다 처리할 때까지 1번은 한 건도 오지 않았어요. "파티션 하나만 밀려요"의 까닭이 이것일 때도 있어요. 새로 받는 요청에서는 파티션의 차례를 돌려 가며 맞춰요.

### 스스로 확인하기

**핵심 세 문장**

1. `poll`은 받아 둔 통에서 꺼내 주는 일이라, 브로커에 다녀오는 횟수와 달라요.
2. `position`은 건네준 데까지, 저장한 위치는 커밋한 데까지이고, 끝낸 것은 앱만 알아요.
3. 느릴 때는 `poll`을 멈추지 말고 `pause`로 받는 것만 멈춰요.

**직접 바꿔 볼 과제**: `Backlog`에서 멈추는 기준을 100으로 낮추면 끝낸 건수가 줄까요? 큐가 비는 순간이 생기는지 재 보세요. [[KF_연습문제#^ex-16|연습문제 16]] · [[KF_연습문제_해설#^sol-16|해설 16]]

**면접 질문**: "컨슈머 랙이 0인데 처리가 밀렸다고 합니다. 가능합니까?" [[KF_면접_질문#^iv-16|면접 질문 16]]

- 꼬리 질문: `max.poll.records`를 줄이면 네트워크 요청이 늘어나나요?

**다음 장으로 넘어갈 기준**: 어느 순간의 `position`, 끝낸 것, 저장한 위치를 따로 말할 수 있으면 돼요. 그럼 꺼졌다 켜면 어느 숫자에서 다시 시작할까요?

### 출처

- 받는 양과 기다림: [Kafka 4.2, Consumer Configs](https://kafka.apache.org/42/configuration/consumer-configs/)의 `max.poll.records`, `fetch.min.bytes`, `fetch.max.wait.ms`, `max.partition.fetch.bytes`, `fetch.max.bytes`
- `pause`, `resume`, `position`: [KafkaConsumer 4.2](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/consumer/KafkaConsumer.html)의 Consumption Flow Control
- 직접 실행: `java/PollSizes`, `java/WaitForMore`, `java/Backlog`, `java/PauseOne`. **증거의 수준**: 실제 브로커 한 대. 다녀온 횟수는 소비자의 지표 `fetch-total`로 셌어요. 시간과 끝낸 건수는 이 컴퓨터의 값이에요. 확인한 날 2026-12-24.

---

## 17장. 다시 켜면 몇 번부터 읽을까? ^kf-17

### 먼저 답부터

**그룹이 저장한 위치가 있으면 거기서부터, 없으면 `auto.offset.reset`이 정한 곳부터 읽어요. 빠뜨릴지 두 번 할지는 저장하는 때가 정해요.**

![[kf-17-1_어디서_시작하나.svg]]

- `earliest`는 "처음부터 읽어라"가 아니에요. **저장한 위치가 없을 때만** 써요.
- 일을 끝낸 **뒤에** 저장하면 두 번 할 수 있고, **전에** 저장하면 빠뜨릴 수 있어요.
- 자동 커밋은 우리가 일을 끝냈는지 몰라요. `poll`이 **건네준 데까지**를 저장해요.

### 어떤 일이 있었나요

> DB가 30초쯤 멈춘 날, 보상 서비스는 예외를 내고 스스로 다시 켜졌어요. 오류 기록에는 반납 한 건만 남았어요. 그런데 월말에 맞춰 보니 **세 건**의 보상이 없었어요. 설정은 처음 만들 때 그대로였고, `enable.auto.commit`은 적혀 있지도 않았어요.

이 장을 마치면 적혀 있지 않은 설정 하나가 어떻게 보상을 없앴는지 재현할 수 있어요.

### 입력과 기대값: 기준 세 건과 그룹 넷

토픽에는 `E1,200`, `E2,200`, `E1,900`이 있어요. 보상 그룹은 한 건만 끝내고 위치 1을 저장한 뒤 꺼졌어요.

| 켜는 그룹 | `auto.offset.reset` | 예상: 처음 읽는 번호 |
|---|---|---:|
| 보상 그룹 | `earliest` | **?** |
| 보상 그룹 | `latest` | **?** |
| 새 그룹 | `earliest` | **?** |
| 새 그룹 | `latest` | **?** |

#### 실행 직전: 보상 그룹을 earliest로 켜면 0번일까요?

#### 실행 직후: 1번이에요. latest로 켜도 1번이에요

**실행 결과: 그룹마다 처음 받은 번호**

```text out=java/Restart lines=1-6
보상 그룹(저장한 위치 1), earliest → 1번부터, 받은 번호 [1, 2]
보상 그룹(저장한 위치 1), latest → 1번부터, 받은 번호 [1, 2]
새 그룹, earliest → 0번부터, 받은 번호 [0, 1, 2]
새 그룹, latest → 3번부터, 받은 번호 []
  이제 새 반납을 보내면 → 받은 번호 [3]
새 그룹, none → NoOffsetForPartitionException로 멈춤
```

저장한 위치가 있는 그룹에는 `auto.offset.reset`이 **아무 일도 하지 않아요.** 새 그룹이거나, 저장한 위치가 이미 지워진 번호일 때([[KF-2부_저장된_로그를_직접_읽다#^kf-06|06장]])만 나서요.

| 값 | 저장한 위치가 없으면 | 어울리는 일 | 조심할 것 |
|---|---|---|---|
| `earliest` | 남아 있는 가장 앞부터 | 보상, 집계 | 첫 배포 때 지난 7일이 한꺼번에 와요 |
| `latest`(기본값) | 지금부터 새로 오는 것만 | 화면 알림 | 처음 켜기 전에 온 것은 못 봐요 |
| `none` | 예외를 내고 멈춰요 | 돈이 걸린 일 | 사람이 시작 위치를 정해 줘야 해요 |

### 옮기는 것과 저장하는 것은 달라요

`seek`은 이 소비자의 책갈피만 옮겨요.

**코드: 처음으로 옮겨서 다시 읽기**

```java src=Restart#seek
try (var c = consumer(reward)) {
    c.assign(List.of(tp));
    c.seek(tp, 0);                       // 이 소비자의 책갈피만 옮겨요
    take(c, 4);
}                                        // 커밋하지 않고 닫았어요
```

**실행 결과: 저장한 위치는 그대로예요**

```text out=java/Restart lines=7
보상 그룹에서 seek(0)으로 모두 다시 읽고, 커밋 없이 닫음 → 저장한 위치 1
```

그룹 전체를 과거로 돌리고 싶으면 **소비자를 모두 끈 뒤** 명령으로 저장한 위치를 바꿔요. `--dry-run`으로 먼저 보고 `--execute`로 실행해요.

**명령: 그룹의 위치를 2번으로 되돌리기**

```text out=cli/17-reset part=2-3
# 먼저 --dry-run으로 어떻게 될지만 봐요
$ kafka-consumer-groups.sh --bootstrap-server $BS --group reward \
    --topic lab06-reset --reset-offsets --to-offset 2 --dry-run |
    awk 'NF {print $2, $3, $4}'
TOPIC PARTITION NEW-OFFSET
lab06-reset 0 2

# 마음에 들면 --execute
$ kafka-consumer-groups.sh --bootstrap-server $BS --group reward \
    --topic lab06-reset --reset-offsets --to-offset 2 --execute |
    awk 'NF {print $2, $3, $4}'
TOPIC PARTITION NEW-OFFSET
lab06-reset 0 2
```

> [!quote]- 원본: 지금 위치 보기부터, 켜진 그룹에서 거절당하기까지
> ```text out=cli/17-reset
> # 보상 그룹의 지금 위치
> $ kafka-consumer-groups.sh --bootstrap-server $BS --group reward --describe --offsets \
>     2> /dev/null | awk 'NF {print $2, $3, $4, $5, $6}'
> TOPIC PARTITION CURRENT-OFFSET LOG-END-OFFSET LAG
> lab06-reset 0 6 6 0
> # 먼저 --dry-run으로 어떻게 될지만 봐요
> $ kafka-consumer-groups.sh --bootstrap-server $BS --group reward \
>     --topic lab06-reset --reset-offsets --to-offset 2 --dry-run |
>     awk 'NF {print $2, $3, $4}'
> TOPIC PARTITION NEW-OFFSET
> lab06-reset 0 2
> # 마음에 들면 --execute
> $ kafka-consumer-groups.sh --bootstrap-server $BS --group reward \
>     --topic lab06-reset --reset-offsets --to-offset 2 --execute |
>     awk 'NF {print $2, $3, $4}'
> TOPIC PARTITION NEW-OFFSET
> lab06-reset 0 2
> # 소비자가 켜져 있으면 거절해요
> $ kafka-consumer-groups.sh --bootstrap-server $BS --group reward \
>     --topic lab06-reset --reset-offsets --to-offset 0 --execute 2>&1 | grep -v '^$' | cut -c1-84 | head -3
> Error: Assignments can only be reset if the group 'reward' is inactive, but the curr
> GROUP           TOPIC           PARTITION  NEW-OFFSET
> ```

`--to-offset` 자리에 `--to-datetime 2026-12-24T01:00:00.000`을 쓰면 시각으로, `--shift-by -100`을 쓰면 지금보다 100칸 앞으로 가요. 시각은 표준시(UTC)로 읽으니, 한국 시각 오전 10시면 01시예요. 시각으로 자리를 찾는 원리와 늦게 온 레코드의 함정은 [[KF-2부_저장된_로그를_직접_읽다#^kf-05|05장]]에서 봤어요.

### 일부러 깨 봐요: 자동 커밋을 켠 세 코드

`enable.auto.commit`의 기본값은 `true`예요. 저장은 뒤에서 몰래 도는 것이 아니라 **`poll`을 부를 때와 닫을 때** 일어나요. 그래서 코드의 모양에 따라 결말이 달라져요. 반납 10건을 5건씩 받으며 진짜 프로세스를 끝내 봤어요.

![[kf-17-2_자동_커밋의_세_결말.svg]]

사고의 코드는 가운데 줄이었어요.

**코드: 예외가 나면 닫히는 평범한 코드**

```java src=AutoCommit#close
try (var c = consumer(group, auto)) {
    c.assign(List.of(new TopicPartition(topic, 0)));
    for (var r : c.poll(Duration.ofSeconds(10))) {      // E0~E4를 받아요
        if (r.offset() == 2) throw new IllegalStateException("DB 오류");
        out.println(r.value());
    }
}                                                       // 여기서 close()가 불려요
```

E2에서 예외가 나자 `try`가 `close()`를 불렀고, `close()`는 **건네준 데까지**, 즉 5를 저장했어요. E2만 실패했는데 손도 안 댄 E3와 E4까지 함께 사라졌어요. 오류 기록 한 줄, 없어진 보상 세 건. 사고와 똑같아요.

> [!quote]- 원본: 세 경우에 저장한 위치와 다시 받은 것
> ```text out=java/AutoCommit
> poll 반복 안에서 처리하다 죽음
>   저장한 위치 5, 꺼지기 전에 끝낸 것 E0~E6, 다시 켠 뒤 받은 것 E5~E9
>   두 번 처리 E5~E6, 아무도 처리하지 않음 없음
> 처리 중 예외가 나서 닫음
>   저장한 위치 5, 꺼지기 전에 끝낸 것 E0~E1, 다시 켠 뒤 받은 것 E5~E9
>   두 번 처리 없음, 아무도 처리하지 않음 E2~E4
> 다른 스레드에 넘기고 계속 poll하다 죽음
>   저장한 위치 10, 꺼지기 전에 끝낸 것 E0~E2, 다시 켠 뒤 받은 것 없음
>   두 번 처리 없음, 아무도 처리하지 않음 E3~E9
> ```

**정확히 말하면** 자동 커밋이 나쁜 것은 아니에요. 첫째 줄처럼 `poll` 반복 안에서 **차례로 끝내고** 예외가 나면 닫지 않고 프로세스째 죽는다면, 두 번 할 수는 있어도 빠뜨리지는 않아요. 문제는 "건네받음"을 "끝냄"으로 여기는 순간이에요. 닫기, 다른 스레드로 넘기기, 예외를 삼키고 넘어가기가 그런 순간이에요.

### 고치고 다시 재요: 끝낸 뒤에 직접 저장해요

자동 커밋을 끄고, 일을 끝낸 뒤 저장해요. 저장하는 방법이 둘이에요.

**실행 결과: 2,000건을 읽으며 저장하는 때만 바꾸기**

```text out=java/CommitCost
한 건마다 commitSync → 1,247ms, 꺼지면 다시 할 것 최대 1건
한 건마다 commitAsync → 19ms, 꺼지면 다시 할 것 답을 못 받은 커밋만큼
poll마다 commitSync → 23ms, 꺼지면 다시 할 것 최대 500건
```

| | `commitSync` | `commitAsync` |
|---|---|---|
| 답을 | 기다려요 | 기다리지 않아요. 결과는 나중에 콜백으로 |
| 실패하면 | 다시 해 볼 만한 오류는 알아서 되풀이하고, 안 되면 예외 | **되풀이하지 않아요** |
| 알맞은 때 | 한 묶음 뒤, 닫기 직전, 파티션을 내려놓을 때 | 자주 저장하고 싶을 때 |

`commitAsync`가 되풀이하지 않는 데는 까닭이 있어요. 콜백에서 직접 다시 보내 봤어요. 첫 커밋만 중계기(`lab.Proxy`)가 "지금은 안 돼요"라고 답하게 했어요.

![[kf-17-3_뒤로_간_위치.svg]]

5를 저장하는 데 실패하는 사이 10이 저장됐어요. 뒤늦게 다시 보낸 5가 성공하자 **저장한 위치가 10에서 5로 뒤로 갔어요.** 브로커는 "뒤로 가는 커밋"을 막지 않아요. 일부러 되돌리는 일도 정상적인 쓰임이니까요.

**코드: 더 나중 커밋이 나갔으면 다시 보내지 않기**

```java src=LateRetry#retry
static void commit(KafkaConsumer<?, ?> c, TopicPartition tp, long next,
                   boolean careful, AtomicInteger latest, List<String> diary) {
    int mine = latest.incrementAndGet();                    // 이 커밋의 순번
    c.commitAsync(Map.of(tp, new OffsetAndMetadata(next)), (offsets, error) -> {
        diary.add(next + (error == null ? " 저장됨" : " 실패: " + name(error)));
        if (!(error instanceof RetriableCommitFailedException)) return;
        // 더 나중 커밋이 이미 나갔어요
        if (careful && mine != latest.get()) return;
        commit(c, tp, next, careful, latest, diary);
    });
}
```

**실행 결과: 무조건 다시 보내기와 순번 보기**

```text out=java/LateRetry
실패하면 무조건 다시 보내기
  5 실패: RetriableCommitFailedException
  10 저장됨
  5 저장됨
  마지막에 저장한 위치 5, 다시 켜면 또 처리할 것 5건
더 나중 커밋이 없을 때만 다시 보내기
  5 실패: RetriableCommitFailedException
  10 저장됨
  마지막에 저장한 위치 10, 다시 켜면 또 처리할 것 0건
```

대개는 다시 보낼 필요도 없어요. 다음 커밋이 앞의 것을 덮으니까요. 평소에는 `commitAsync`, 닫거나 내려놓을 때만 `commitSync`가 흔한 짝이에요.

**남는 위험**: 끝낸 뒤 저장하기 **직전에** 꺼지면 두 번 해요. 이 창문은 어떤 커밋 방법으로도 닫히지 않아요. 두 번 해도 괜찮게 만드는 일은 [[KF-6부_한_번_처리했다는_말의_범위#^kf-20|20장]]과 [[KF-7부_DB와_Kafka_사이의_빈틈#^kf-25|25장]]에서 해요.

### 무엇을 고를까요

```mermaid
flowchart TD
    A[저장하는 때를 골라요] --> B{빠뜨려도 되나?}
    B -->|"네. 화면 알림, 표본 통계"| C[자동 커밋으로 충분해요]
    B -->|아니요| D{두 번 하면 탈이 나나?}
    D -->|아니요. 덮어쓰는 일| E[끝낸 뒤 묶음마다 커밋]
    D -->|네. 지급, 집계| F[끝낸 뒤 커밋하고, 받는 쪽에서 중복을 막아요]
```

한 건마다 `commitSync`를 부르면 다시 할 일이 한 건으로 줄지만 이 컴퓨터에서 50배쯤 느렸어요. 중복을 받는 쪽에서 막으면 500건을 다시 해도 되니, 묶음마다 저장하는 편이 나아요.

> [!note]- 더 깊이: 저장한 위치도 지워져요
> 그룹에 아무도 없으면 저장한 위치는 `offsets.retention.minutes`(기본 7일) 뒤에 지워져요. 열흘 쉰 배치를 `latest`로 다시 켜면 열흘 치가 말없이 사라져요. [[KF-2부_저장된_로그를_직접_읽다#^kf-06|06장]]의 `java/GroupExpired`에서 봤어요.

> [!note]- 더 깊이: 위치를 DB에 함께 적는 방법
> 저장한 위치를 Kafka가 아니라 **업무 DB의 같은 트랜잭션**에 적을 수도 있어요. 다시 켤 때 DB에서 읽어 `seek`해요. 지급과 위치가 함께 커밋되니 그 DB 안에서는 정확히 한 번이 돼요. 대신 위치를 읽고 옮기는 코드를 재할당 콜백에 직접 넣어야 하고, 감시 도구가 보는 밀린 양도 따로 맞춰야 해요. 이 책은 수신 기록으로 막는 쪽을 기본으로 삼아요([[KF-7부_DB와_Kafka_사이의_빈틈#^kf-25|25장]]).

### 스스로 확인하기

**핵심 세 문장**

1. `auto.offset.reset`은 저장한 위치가 없거나 못 쓰게 됐을 때만 나서요.
2. 자동 커밋은 건네준 데까지를 저장해요. 끝냈는지는 몰라요.
3. 실패한 예전 비동기 커밋을 뒤늦게 다시 보내면 위치가 뒤로 갈 수 있어요.

**직접 바꿔 볼 과제**: `AutoCommit#close`에서 `enable.auto.commit`만 `false`로 바꾸면 다시 켰을 때 몇 번부터 받을까요? 예상하고 돌려 보세요. [[KF_연습문제#^ex-17|연습문제 17]] · [[KF_연습문제_해설#^sol-17|해설 17]]

**면접 질문**: "auto commit을 쓰면 메시지가 유실될 수 있습니까?" [[KF_면접_질문#^iv-17|면접 질문 17]]

- 꼬리 질문: `commitAsync`가 실패했을 때 재시도하지 않는 까닭은 무엇인가요?

**다음 장으로 넘어갈 기준**: 우리 서비스의 커밋이 일의 앞인지 뒤인지, 예외가 나면 무엇이 저장되는지 말할 수 있으면 돼요. 지금까지는 같은 서버가 다시 켜졌어요. 그 사이 **다른 서버가** 이어받으면 어떨까요?

### 출처

- 저장한 위치와 `position`, 자동 커밋의 뜻: [KafkaConsumer 4.2](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/consumer/KafkaConsumer.html)의 Offsets and Consumer Position, `close()`의 "If auto-commit is enabled, this will commit the current offsets"
- `auto.offset.reset`, `enable.auto.commit`, `auto.commit.interval.ms`(5초)의 기본값: [Kafka 4.2, Consumer Configs](https://kafka.apache.org/42/configuration/consumer-configs/)
- 위치 되돌리기: [Kafka 4.2, Basic Kafka Operations](https://kafka.apache.org/42/operations/basic-kafka-operations/)의 Managing groups
- 직접 실행: `java/Restart`(시나리오 [[KF_검증_기록과_참고자료#^a05|A05]]), `java/AutoCommit`, `java/LateRetry`, `java/CommitCost`, `cli/17-reset`. **증거의 수준**: 실제 브로커 한 대. 꺼짐은 따로 켠 프로세스를 `halt`로 끝냈고, 커밋 실패는 중계기가 대신 답했어요. 자동 커밋 간격은 0.1초로 줄였어요. 확인한 날 2026-12-24.

---

## 18장. 처리 중에 파티션을 다른 소비자에게 넘기면 어떻게 될까? ^kf-18

### 먼저 답부터

**새 주인은 저장한 위치부터 다시 하고, 옛 주인은 자기가 쫓겨난 줄 모른 채 하던 일을 마저 써요. Kafka는 늦은 커밋은 막지만 늦은 DB 쓰기는 못 막아요.**

![[kf-18-1_늦은_주인.svg]]

- 쫓겨나는 길은 둘이에요. **`poll`을 오래 안 부르거나**, **하트비트가 끊기거나**.
- 내려놓기 **직전**에는 저장해도 되고, **이미 잃은 뒤**에는 저장하면 안 돼요.
- 늦은 쓰기를 막는 것은 DB의 몫이에요. 고유 키나 세대 번호로 막아요.

### 어떤 일이 있었나요

> 한 손님에게 200점이 두 번 들어갔어요. 기록을 보니 서버 A가 "지급 완료"를 남긴 시각이 서버 B보다 0.4초 **늦었어요.** A는 그 3초 전에 이미 그룹에서 빠진 서버였어요.

이 장을 마치면 쫓겨난 서버가 왜 지급할 수 있었는지, 어디서 막아야 하는지 말할 수 있어요.

### 입력과 기대값: 반납 한 건, 느린 A

`A:R1|E1` 한 건이에요. A가 받아서 처리하다 오래 멈춰요. `poll` 간격의 제한은 3초로 줄였어요(기본 5분).

| 확인할 것 | 예상 |
|---|---|
| B가 처음 받는 번호 | 저장한 위치가 없으니 0번 |
| A의 늦은 커밋 | **?** |
| A의 늦은 지급 | **?** |
| 손님의 잔액 | **?** |

#### 실행 직전: A의 지급은 어디서 막힐까요?

Kafka가 막을까요, DB가 막을까요, 아무도 안 막을까요?

#### 실행 직후: 커밋만 막혔고, 지급은 됐어요

**실행 결과: 막는 키가 없는 원장**

```text out=java/LateOwner lines=1-7
막는 키가 없는 원장
   0.2초  A가 0번을 받음. 그룹이 저장한 위치 없음
   3.3초  B가 0번을 받음. 그룹이 저장한 위치 없음
   3.3초  B가 200점을 지급함
   3.7초  A가 200점을 지급함
   3.7초  A의 커밋 → CommitFailedException
  저장한 위치 1, 원장 [A:R1←B, A:R1←A], 잔액 1,400점
```

A의 오프셋 커밋은 `CommitFailedException`으로 거절됐어요. 하지만 그건 **지급한 다음**이었어요. 원장에는 두 줄, 잔액은 1,400점이에요. Kafka가 아는 것은 "그룹의 명단과 위치"뿐이라, A가 DB에 무엇을 쓰는지는 볼 수도 막을 수도 없어요.

### 쫓겨나는 두 가지 길

| | `poll` 간격 제한 | 세션 제한 |
|---|---|---|
| 무엇을 보나 | 일이 나아가고 있나 | 프로세스가 살아 있나 |
| 누가 재나 | 소비자 안의 뒷 스레드 | 코디네이터 |
| 넘으면 | 소비자가 **스스로** 나간다고 알려요 | 코디네이터가 명단에서 지워요 |
| 기본값 | `max.poll.interval.ms` 5분 | `session.timeout.ms` 45초 |
| 흔한 원인 | 느린 DB, 긴 외부 호출, 너무 큰 묶음 | 서버 꺼짐, 네트워크 끊김, 긴 GC |

첫째 길은 그냥 느린 데서 끝나지 않고 **영영 안 끝나기도** 해요. 제한 2초에 한 묶음이 3초 걸리면 이렇게 돼요.

![[kf-18-3_끝없는_되풀이.svg]]

**실행 결과: 같은 다섯 건을 되풀이해요**

```text out=java/NeverEnding
한 번에 5건씩, 한 건에 0.6초 → 한 묶음에 3.0초
  0번부터 5건 거절됨, 0번부터 5건 거절됨, 0번부터 5건 거절됨
  처리한 횟수 15, 저장한 위치 없음
한 번에 2건씩, 한 건에 0.6초 → 한 묶음에 1.2초
  0번부터 2건 저장됨, 2번부터 2건 저장됨, 4번부터 2건 저장됨
  6번부터 2건 저장됨, 8번부터 2건 저장됨
  처리한 횟수 10, 저장한 위치 10
```

5건씩 받은 쪽은 15번 일하고 **한 건도 저장하지 못했어요.** 겉으로는 CPU도 돌고 DB에도 쓰니 "열심히 일하는데 밀린 양이 안 줄어요"로 보여요. 먼저 `max.poll.records`를 줄이고, 그래도 안 되면 제한을 늘려요.

### 내려놓을 때 할 일은 이름마다 달라요

소비자는 파티션이 들고 날 때 우리 함수를 불러 줘요. `ConsumerRebalanceListener`예요.

![[kf-18-2_내려놓을_때.svg]]

**코드: 내려놓기 직전에만 저장하기**

```java src=HandOver#listener
c.subscribe(List.of(topic), new ConsumerRebalanceListener() {
    public void onPartitionsRevoked(Collection<TopicPartition> parts) {
        if (polite) c.commitSync(done);   // 아직 내 것이에요. 끝낸 데까지 저장해요
        done.keySet().removeAll(parts);
    }
    public void onPartitionsLost(Collection<TopicPartition> parts) {
        done.keySet().removeAll(parts);   // 이미 남의 것이에요. 저장하지 않아요
    }
    public void onPartitionsAssigned(Collection<TopicPartition> parts) { }
});
```

평소에는 5초에 한 번만 저장하는 소비자에게, 도중에 한 명을 더 붙여 봤어요.

**실행 결과: 내려놓기 직전의 한 줄 차이**

```text out=java/HandOver
그냥 내려놓기 → 반납 3,000건, 두 번 처리한 것 231건
내려놓기 직전에 저장 → 반납 3,000건, 두 번 처리한 것 0건
```

**정확히 말하면** `onPartitionsRevoked`가 불리는 동안 새 주인은 아직 시작하지 않았어요. 그래서 여기서 하는 커밋은 안전해요. 대신 여기서 오래 머물면 **그룹 전체의 재할당이 그만큼 늦어져요.** `onPartitionsLost`는 이미 남이 읽고 있을 수 있어서 저장하면 안 돼요. 직접 만들지 않으면 `onPartitionsLost`는 기본으로 `onPartitionsRevoked`를 불러요. 저장 코드를 넣었다면 꼭 따로 만들어요.

협력형 재할당에서는 하나 더 있어요. 재할당이 진행되는 **중간에** 부른 커밋은 `RebalanceInProgressException`으로 거절될 수 있어요. 쫓겨난 것이 아니라 "지금은 바빠요"라는 뜻이에요.

**코드: 재할당 중의 거절은 다음에 다시**

```java src=HandOver#during
try { c.commitSync(done); last = System.nanoTime(); }
catch (RebalanceInProgressException e) {
    // 재할당 중이에요. poll을 더 부른 뒤 다시 저장해요
}
```

이 실험을 처음 만들 때 이 예외를 안 잡아서 소비자가 죽었고, 절반을 두 번 처리했어요.

### 일부러 깨 봐요: 서버를 통째로 얼려요

"세션 제한이 지나면 옛 서버는 죽은 것"이라고 믿기 쉬워요. 프로세스를 얼렸다가(`kill -STOP`) 녹여 봤어요. 긴 GC나 가상 머신의 멈춤이 이래요.

```mermaid
sequenceDiagram
    participant A as 서버 A
    participant K as 코디네이터
    participant B as 서버 B
    participant D as 원장
    A->>K: 하트비트
    Note over A: 지급 직전에 얼어붙음
    Note over K: 6초 동안 소식이 없음
    K->>B: 0번 파티션을 맡으세요
    B->>D: 200점 지급
    Note over A: 녹음. 시간이 흐른 줄 몰라요
    A->>D: 200점 또 지급
```

**실행 결과: 녹은 서버의 다음 행동**

```text out=java/Frozen lines=1-3
그냥 쓰기
  A가 받음 → 얼림 → 6초 뒤 B가 이어받아 지급 → 녹임 → A가 또 지급함
  원장 [A:R1←B, A:R1←A]
```

A에게는 바로 다음 줄이었을 뿐이에요. 쓰기 전에 "내가 아직 주인인가?"를 확인하는 코드를 넣어도 소용없어요. **확인과 쓰기 사이에서** 얼 수 있으니까요. 확인은 쓰는 쪽, 즉 DB가 해야 해요.

### 고치고 다시 재요: DB가 늦은 쓰기를 거절해요

**방법 하나: 업무의 고유 키.** 대여 하나에 지급 하나라는 규칙을 원장의 기본키로 적어요.

**실행 결과: 대여 번호가 기본키인 원장**

```text out=java/LateOwner lines=8-14
대여 번호가 기본키인 원장
   0.0초  A가 0번을 받음. 그룹이 저장한 위치 없음
   3.1초  B가 0번을 받음. 그룹이 저장한 위치 없음
   3.1초  B가 200점을 지급함
   3.4초  A의 지급은 이미 있는 대여라 막힘
   3.4초  A의 커밋 → CommitFailedException
  저장한 위치 1, 원장 [A:R1←B], 잔액 1,200점
```

A의 지급은 이미 있는 대여라 막혔고 잔액은 1,200점이에요. 누가 먼저 쓰든 결과가 같아요. [[KF-7부_DB와_Kafka_사이의_빈틈#^kf-25|25장]]에서 수신 기록까지 더해 완성해요.

**방법 둘: 세대 번호.** 그룹은 재할당할 때마다 **세대**(generation)를 하나씩 올려요. 파티션마다 "지금까지 본 가장 큰 세대"를 DB에 두고, 더 작은 세대의 쓰기를 거절해요. 이렇게 옛 주인을 막는 번호를 **펜싱 토큰**(fencing token)이라고 해요.

**코드: 더 새 주인이 다녀갔으면 쓰지 않기**

```java src=Frozen#fence
var mine = db.prepareStatement(
        "UPDATE owner SET generation = ? WHERE part = 0 AND generation <= ?");
mine.setInt(1, generation); mine.setInt(2, generation);
// 더 새 주인이 다녀갔어요
if (mine.executeUpdate() == 0) { db.rollback(); return false; }
```

**실행 결과: 세대 번호로 막기**

```text out=java/Frozen lines=4-6
세대 번호를 확인하고 쓰기
  A가 받음 → 얼림 → 6초 뒤 B가 이어받아 지급 → 녹임 → A가 쓰려다 막힘
  원장 [A:R1←B]
```

| | 업무의 고유 키 | 세대 번호 |
|---|---|---|
| 막는 것 | 같은 업무의 두 번째 쓰기 | 옛 주인의 모든 쓰기 |
| 알맞은 일 | 지급, 주문처럼 이름이 있는 일 | 합계 고치기처럼 고유 키를 잡기 어려운 일 |
| 비용 | 고유 색인 하나 | 쓸 때마다 파티션의 줄 하나를 잠가요 |

**남는 위험**: 세대 번호는 파티션 번호와 묶여 있어서 파티션을 늘리거나 토픽을 바꾸면 다시 설계해야 해요. 고유 키로 되는 일이면 고유 키를 먼저 써요. 외부 결제사나 자전거 잠금장치처럼 DB가 아닌 곳에 쓰는 일은 둘 다 안 통해요. 상대가 중복 방지 키를 받아 줘야 해요([[KF-6부_한_번_처리했다는_말의_범위#^kf-23|23장]]).

### 무엇을 고를까요

| 상황 | 할 일 |
|---|---|
| 묶음이 제한 시간에 가까워요 | `max.poll.records`를 줄여요. 한 건이 느리면 [[KF-5부_읽은_위치와_끝낸_위치#^kf-19\|19장]]처럼 일을 넘기고 `poll`은 계속해요 |
| 배포 때 겹쳐서 처리돼요 | `onPartitionsRevoked`에서 저장하고, 끌 때 `close()`를 꼭 불러요 |
| 한 번만 돼야 하는 쓰기 | DB의 고유 키. 커밋 방법으로 해결하려 하지 않아요 |
| 세션 제한을 줄일까 | 죽은 서버를 빨리 알지만 짧은 멈춤에도 쫓겨나요. 기본 45초에서 시작해요 |

> [!note]- 더 깊이: consumer 프로토콜에서는
> 세대 대신 **구성원 세대**(member epoch)를 써요. 파티션을 하나씩 넘기기 때문에, 코디네이터는 옛 주인이 내려놓았다고 알릴 때까지 새 주인에게 주지 않아요. 옛 주인의 답이 없으면 세션이나 재할당 제한 시간 뒤에 넘겨요. 늦은 쓰기가 DB에 도착할 수 있다는 점은 똑같아요.

### 스스로 확인하기

**핵심 세 문장**

1. `poll` 간격을 넘기면 스스로 나가고, 하트비트가 끊기면 코디네이터가 지워요.
2. Kafka는 옛 주인의 오프셋 커밋을 거절하지만 DB 쓰기는 못 막아요.
3. 내려놓기 직전에는 저장하고, 잃은 뒤에는 버려요.

**직접 바꿔 볼 과제**: `LateOwner`에서 A가 지급을 끝낸 뒤 커밋 직전에 멈추게 바꿔 보세요. 막는 키가 없는 원장의 잔액은 달라질까요? [[KF_연습문제#^ex-18|연습문제 18]] · [[KF_연습문제_해설#^sol-18|해설 18]]

**면접 질문**: "리밸런싱 중에 같은 메시지가 두 번 처리되는 과정을 설명해 주세요." [[KF_면접_질문#^iv-18|면접 질문 18]]

- 꼬리 질문: 분산 락을 잡고 처리하면 막을 수 있나요?

**다음 장으로 넘어갈 기준**: 늦은 커밋과 늦은 쓰기를 각각 누가 막는지 말할 수 있으면 돼요. 이제 한 건이 느린 일을 여러 스레드로 나눠 볼 차례예요.

### 출처

- 두 제한 시간과 되풀이: [KafkaConsumer 4.2](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/consumer/KafkaConsumer.html)의 Detecting Consumer Failures
- 세 콜백에서 해도 되는 일: [ConsumerRebalanceListener 4.2](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/consumer/ConsumerRebalanceListener.html)
- 직접 실행: `java/LateOwner`(시나리오 [[KF_검증_기록과_참고자료#^c03|C03]]), `java/NeverEnding`, `java/HandOver`, `java/Frozen`. **증거의 수준**: 실제 브로커 한 대와 SQLite 원장. `Frozen`은 따로 켠 두 프로세스를 신호로 얼리고 녹였어요. 제한 시간은 짧게 줄였어요. 확인한 날 2026-12-24.

---

## 19장. 병렬 작업이 순서대로 끝나지 않아도 커밋해도 될까? ^kf-19

### 먼저 답부터

**끝난 것 중 가장 큰 번호가 아니라, 앞에서부터 이어서 끝난 데까지만 커밋해요.**

![[kf-19-1_이어서_끝난_데까지.svg]]

- 저장한 위치는 숫자 하나예요. "101만 빼고 끝났어요"는 적을 수 없어요.
- Kafka와 말하는 것은 **`poll` 스레드 하나**예요. 일꾼은 끝났다는 쪽지만 건네요.
- 같은 키를 같은 줄로 보내면 빨라지면서도 키 안의 순서를 지켜요.

### 어떤 일이 있었나요

> 반납 한 건마다 외부 영수증 서비스를 부르느라 0.2초가 걸렸어요. 스레드 여덟에 나눠 맡기니 여덟 배 빨라졌어요. 석 달 뒤, 배포한 날마다 영수증 몇 건이 비는 것을 찾았어요. 커밋은 "방금 끝난 것의 번호 + 1"이었어요.

이 장을 마치면 어떤 순서로 끝나도 비지 않는 커밋을 만들 수 있어요.

### 입력과 기대값: 101번만 늦게 끝나요

100, 101, 102, 103번을 받아 네 스레드에 나눠 줬어요. 끝나는 순서는 100, 103, 102, 101이에요.

| 방금 끝난 것 | 아직 안 끝난 것 | 저장해도 되는 다음 위치 |
|---:|---|---:|
| 100 | 101, 102, 103 | 101 |
| 103 | 101, 102 | **?** |
| 102 | 101 | **?** |
| 101 | 없음 | **?** |

#### 실행 직전: 103이 끝났으니 104일까요?

#### 실행 직후: 101이 끝날 때까지 101이에요

**실행 결과: 끝날 때마다 저장해도 되는 위치**

```text out=java/OutOfOrder lines=1-5
받은 것 100, 101, 102, 103
  100 끝남 → 저장해도 되는 다음 위치 101
  103 끝남 → 저장해도 되는 다음 위치 101
  102 끝남 → 저장해도 되는 다음 위치 101
  101 끝남 → 저장해도 되는 다음 위치 104
```

104를 저장하고 꺼지면 101은 영영 사라져요. 진짜 그룹으로 확인했어요. 100, 102, 103은 지급을 마쳤고 101은 못 끝낸 채 꺼진 상황이에요.

**실행 결과: 두 위치로 다시 켜기**

```text out=java/OutOfOrder lines=6-9
가장 큰 번호로 저장(104) → 다시 받은 것 []
  이미 지급해서 막힌 것 0건, 지급된 대여 3건
이어서 끝난 데까지 저장(101) → 다시 받은 것 [101, 102, 103]
  이미 지급해서 막힌 것 2건, 지급된 대여 4건
```

101을 저장하면 102와 103을 **또** 받아요. 이미 지급한 대여라 원장이 두 건을 막았고, 결국 네 건이 모두 지급됐어요. 빠뜨리면 되찾을 길이 없지만 두 번 온 것은 막을 수 있어요. 그래서 이쪽을 골라요.

### 미완료 목록은 스무 줄이면 돼요

**코드: 파티션 하나의 미완료 목록**

```java src=Tracker#tracker
public class Tracker {
    // 받은 번호를 받은 순서대로
    private final Deque<Long> waiting = new ArrayDeque<>();
    private final Set<Long> done = new HashSet<>();  // 끝났지만 앞이 막힌 번호
    private long next = -1;  // 저장해도 되는 다음 위치

    public void received(long offset) {
        if (waiting.isEmpty() && next < 0) next = offset;
        waiting.add(offset);
    }

    public long finished(long offset) {
        done.add(offset);
        while (!waiting.isEmpty() && done.remove(waiting.peek()))
            next = waiting.poll() + 1;  // 맨 앞이 끝났을 때만 나아가요
        return next;
    }

    public long next() { return next; }
    public int open() { return waiting.size(); }
}
```

번호를 1씩 세지 않고 **받은 번호의 목록**으로 세는 것이 요점이에요. 오프셋은 이어지지 않을 수 있어요. 압축으로 지워지거나([[KF-2부_저장된_로그를_직접_읽다#^kf-07|07장]]), 취소된 트랜잭션의 레코드가 자리를 차지하면([[KF-6부_한_번_처리했다는_말의_범위#^kf-22|22장]]) 번호가 건너뛰어요.

**실행 결과: 101과 102가 없는 토픽**

```text out=java/OutOfOrder lines=10-11
받은 것 [100, 103], 모두 끝남
  번호를 1씩 세면 101에서 멈춤, 받은 목록으로 세면 104, nextOffsets() 104
```

1씩 세는 코드는 오지 않을 101을 영원히 기다려요. `nextOffsets()`는 "이번에 받은 묶음의 다음 위치"를 소비자가 직접 알려 주는 메서드예요. **묶음 전체**가 끝났고 앞 묶음도 남은 것이 없을 때는 이것이 가장 간단해요.

### poll 스레드 하나, 일꾼 여럿

![[kf-19-2_일꾼과_poll_스레드.svg]]

**코드: 받고, 넘기고, 모으고, 멈추기**

```java src=Workers#loop
private void loop() {
    while (!stop) {
        for (var r : consumer.poll(Duration.ofMillis(50))) {
            var tp = new TopicPartition(r.topic(), r.partition());
            var list = trackers.computeIfAbsent(tp, x -> new Tracker());
            list.received(r.offset());
            laneOf(r.key()).execute(() -> handle(list, r));    // 일은 넘기고
        }
        collect();                                             // 끝난 것을 모으고
        int open = trackers.values().stream().mapToInt(Tracker::open).sum();
        if (open >= limit) consumer.pause(consumer.assignment());
        else consumer.resume(consumer.paused());
        most = Math.max(most, open);
    }
}

private void collect() {
    for (Done d; (d = finished.poll()) != null; ) d.list().finished(d.offset());
    var next = new HashMap<TopicPartition, OffsetAndMetadata>();
    trackers.forEach((tp, list) -> {
        if (sent.getOrDefault(tp, -1L) != list.next())
            next.put(tp, new OffsetAndMetadata(list.next()));
    });
    if (next.isEmpty()) return;
    next.forEach((tp, o) -> sent.put(tp, o.offset()));
    // 실패하면 다음 바퀴에 그때의 위치로
    consumer.commitAsync(next, (o, error) -> {
        if (error != null) sent.keySet().removeAll(o.keySet());
    });
}
```

- 일꾼은 `KafkaConsumer`를 **만지지 않아요.** 여러 스레드에서 부르면 `ConcurrentModificationException`이 나요.
- 완료 쪽지(`finished`)는 여러 스레드가 함께 쓰는 유일한 자리예요. 목록과 커밋은 `poll` 스레드만 만져요.
- 맡은 일이 `limit`을 넘으면 `pause`해요. [[KF-5부_읽은_위치와_끝낸_위치#^kf-16|16장]]에서 본 넘침을 막아요.
- 일이 실패하면 완료 쪽지를 안 줘요. 커밋이 그 앞에서 멈추고, 다시 켜면 거기서부터 와요. 실패한 한 건을 비켜 가는 방법은 [[KF-9부_실패한_레코드를_다루다#^kf-33|33장]]에서 정해요.

### 일부러 깨 봐요: 여덟이 아무거나 집어요

자전거 40대의 상태가 열 번씩, 400건이에요. 한 건에 2~8ms가 걸려요.

![[kf-19-3_빠르기와_순서.svg]]

여덟이 아무거나 집으면 세 배쯤 빨라지지만 **마흔 대 모두** 상태가 거꾸로 갔어요. 9번(반납됨)을 쓴 뒤에 8번(대여 중)을 덮어쓴 거예요. Kafka가 지켜 준 순서를 우리가 흩뜨렸어요.

### 고치고 다시 재요: 키마다 한 줄, 내려놓기 전에 기다리기

키를 섞은 값으로 줄(lane)을 정하면 같은 자전거는 늘 같은 일꾼이 차례로 해요. 빠르기는 거의 그대로이고 거꾸로 간 자전거는 0대예요.

남은 것은 **넘겨줄 때**예요. 파티션을 내려놓으라는 말을 들었을 때 일꾼들은 아직 일하고 있어요.

**코드: 정한 시간까지만 기다렸다가 넘기기**

```java src=Workers#revoke
private void letGo(Collection<TopicPartition> parts) {
    long until = System.nanoTime() + drainMs * 1_000_000;
    var mine = new HashMap<>(trackers); mine.keySet().retainAll(parts);
    while (mine.values().stream().anyMatch(list -> list.open() > 0)
            && System.nanoTime() < until) {
        collect(); sleep(5);  // 정한 시간까지만 기다려요
    }
    var last = new HashMap<TopicPartition, OffsetAndMetadata>();
    mine.forEach((p, list) -> last.put(p, new OffsetAndMetadata(list.next())));
    if (!last.isEmpty()) consumer.commitSync(last);  // 이어서 끝난 데까지
    forget(parts);  // 늦은 완료는 버려진 목록으로 가요
}
```

**실행 결과: 처리 도중에 한 명이 더 왔을 때**

```text out=java/InParallel lines=4-5
도중에 한 명이 더 옴, 기다리지 않음 → 2,400건 중 두 번 처리 142건
도중에 한 명이 더 옴, 맡은 일이 끝나길 기다림 → 2,400건 중 두 번 처리 0건
```

기다리지 않으면 하던 일 142건을 새 주인이 또 했어요. 기다리면 0건이에요. 하지만 **무한정 기다리면 안 돼요.** 그동안 그룹의 재할당이 멈춰 있고, 제한 시간을 넘기면 쫓겨나요. 정한 시간이 지나면 이어서 끝난 데까지만 저장하고 놓아줘요.

내려놓은 뒤에 끝난 일의 쪽지도 도착해요. 쪽지에는 파티션 번호가 아니라 **그때의 목록 자체**를 적었어요. 버려진 목록에 표시될 뿐, 돌아온 파티션의 새 목록은 건드리지 못해요.

**남는 위험**: 기다리는 시간을 넘긴 일은 새 주인도 하고 옛 일꾼도 마저 해요. 앞 장의 늦은 쓰기 그대로예요. 병렬 처리는 **중복이 늘어나는 선택**이라 받는 쪽의 고유 키가 먼저 있어야 해요. 그리고 바쁜 키 하나는 여전히 한 줄이에요. 일꾼을 늘려도 그 자전거는 빨라지지 않아요.

### 무엇을 고를까요

| 방법 | 순서 | 만들 것 | 알맞은 때 |
|---|---|---|---|
| 파티션과 소비자를 늘려요 | 파티션 안에서 | 없음 | 먼저 볼 것. 파티션 수가 넉넉하면 이것으로 끝나요 |
| 묶음을 통째로 나눠 하고 다 끝나면 커밋 | 묶음 안에서 흩어져요 | `invokeAll`과 `nextOffsets()` | 순서가 상관없고 걸리는 시간이 비슷해요 |
| 키마다 한 줄 + 미완료 목록 | 키 안에서 | 이 장의 코드 | 느린 외부 호출, 키마다 순서 필요 |
| Share Group([[KF-4부_누구에게_어떤_순서로_보일까#^kf-15\|15장]]) | 약속 안 해요 | 한 건씩 답하기 | 순서가 필요 없는 긴 작업 |

일꾼을 늘리면 그 뒤의 DB 연결 수와 외부 서비스가 다음 병목이 돼요. 일꾼 32명에 DB 연결 10개면 22명은 연결을 기다려요. 큐 길이, 연결 대기, 쓰기 충돌을 함께 재면서 늘려요([[KF-12부_지연과_비용과_접근_권한과_복구#^kf-44|44장]]).

> [!note]- 더 깊이: 이미 만들어진 것을 쓴다면
> 같은 생각을 구현한 공개 라이브러리로 Confluent의 Parallel Consumer가 있어요. 키마다 순서를 지키는 방식과, 이어지지 않게 끝난 번호를 커밋의 메타데이터 칸에 적어 두는 기능이 있어요. 이 책에서는 **실행해 보지 않았어요.** 스프링에서는 리스너가 돌아오면 끝난 것으로 여기므로, 리스너 안에서 `@Async`로 넘기면 이 장의 사고가 그대로 나요([[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-29|29장]]).

> [!note]- 더 깊이: 이 장의 코드에 없는 것
> 실패한 한 건의 재시도, 줄마다 다른 우선순위, 오래 걸리는 일의 취소, 지표 내보내기는 넣지 않았어요. `Workers`는 원리를 보이려고 만든 150줄 안쪽의 코드예요. 제품에 넣기 전에 이 넷을 어떻게 할지 정해요.

### 스스로 확인하기

**핵심 세 문장**

1. 앞에서부터 이어서 끝난 데까지만 저장해요.
2. 번호를 1씩 세지 말고 실제로 받은 번호로 세요.
3. 키마다 한 줄로 보내면 순서를 지키면서 빨라져요.

**직접 바꿔 볼 과제**: `InParallel`에서 자전거를 40대에서 1대로 바꾸면 "여덟이 키마다 한 줄"은 몇 초가 걸릴까요? 먼저 계산해 보세요. [[KF_연습문제#^ex-19|연습문제 19]] · [[KF_연습문제_해설#^sol-19|해설 19]]

**면접 질문**: "한 파티션을 여러 스레드로 처리하면서 오프셋을 어떻게 커밋하겠습니까?" [[KF_면접_질문#^iv-19|면접 질문 19]]

- 꼬리 질문: 101번이 끝내 실패하면 102번부터는 어떻게 하나요?

**다음 장으로 넘어갈 기준**: 끝난 순서를 아무렇게나 줘도 저장할 위치를 계산할 수 있으면 돼요. 5부 내내 "빠뜨리느니 두 번 한다"를 골랐어요. 정말 **딱 한 번**은 안 되는 걸까요? 6부에서 그 말의 범위를 재요.

### 출처

- 읽는 스레드와 일하는 스레드 나누기, 스레드 안전: [KafkaConsumer 4.2](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/consumer/KafkaConsumer.html)의 Multi-threaded Processing
- 묶음의 다음 위치: [ConsumerRecords 4.2](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/consumer/ConsumerRecords.html)의 `nextOffsets()`
- 직접 실행: `java/OutOfOrder`(시나리오 [[KF_검증_기록과_참고자료#^c06|C06]]), `java/InParallel`. **증거의 수준**: 실제 브로커 한 대. 일은 `Thread.sleep`으로 흉내 냈어요. 빠르기는 이 컴퓨터의 값이에요. Parallel Consumer에 관한 내용은 그 저장소의 설명을 옮긴 것이고 실행하지 않았어요. 확인한 날 2026-12-24.

---
