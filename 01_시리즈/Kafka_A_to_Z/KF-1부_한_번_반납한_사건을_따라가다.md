---
tags: [infra, spring]
---
# 1부. 한 번 반납한 사건을 따라가다 ^part-1

이전: [[KF_실습_안내|실습 안내]] · [[KF_학습_로드맵|학습 로드맵]] · 다음: [[KF-2부_저장된_로그를_직접_읽다|2부]]

> [!abstract] 1부에서 할 수 있게 되는 일
> 반납 한 건을 Kafka에 적고, 두 번 읽고, 마일리지가 두 번 들어가는 사고를 손으로 다시 만들어요. 그다음 Kafka가 정말 필요한 일인지, 레코드에 무엇을 적을지, 주소가 맞는데도 왜 못 붙는지를 설명할 수 있게 돼요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[KF-1부_한_번_반납한_사건을_따라가다#^kf-00\|00장]] | 한 번 반납했는데 왜 두 번 지급됐을까? | 또 읽은 것과 또 보낸 것을 증거로 구분해요 |
| [[KF-1부_한_번_반납한_사건을_따라가다#^kf-01\|01장]] | API에서 바로 처리하면 안 될까? | 지금 끝낼 일과 나중에 할 일을 나누고 도구를 골라요 |
| [[KF-1부_한_번_반납한_사건을_따라가다#^kf-02\|02장]] | 레코드에는 어떤 정보를 넣을까? | 자리의 번호와 사건의 이름을 섞지 않아요 |
| [[KF-1부_한_번_반납한_사건을_따라가다#^kf-03\|03장]] | 한 주소로 붙었는데 왜 다른 주소로 연결할까? | 접속 문제를 앞에서부터 차례로 좁혀요 |

> [!note] 준비는 터미널 하나면 돼요
> `_실습/setup.sh`를 한 번 실행하면 Kafka 4.2.2와 필요한 것을 받아요. 켜고 끄는 방법은 [[KF_실습_안내|실습 안내]]에 있어요. [[KF-1부_한_번_반납한_사건을_따라가다#^kf-03|03장]]의 실험만 도커가 더 필요해요.

---

## 00장. 한 번 반납했는데 왜 두 번 지급됐을까? ^kf-00

### 먼저 답부터

**200점을 준 다음 "여기까지 읽었어요"를 적기 전에 서버가 꺼져서, 다시 켠 서버가 같은 반납을 또 읽었기 때문이에요.**

![[kf-00-1_지급하고_적기_전에_꺼짐.svg]]

- Kafka에 적힌 반납은 **한 줄**이에요. 한 줄을 두 번 읽었어요.
- 점수는 DB에, 읽은 위치는 Kafka에 있어요. **둘은 함께 저장되지 않아요.**
- "두 번 들어왔다"는 말 속에는 서로 다른 문제가 셋 있어요. 알아보는 값도 저마다 달라요.

### 어떤 일이 있었나요

> 자전거를 한 번 반납하면 200점을 줘요. 손님의 잔액은 1,000점이었는데 반납하고 나니 1,400점이 됐어요. 담당자는 "Kafka에 메시지가 두 개 들어간 것 같다"고 했어요. 그런데 Kafka를 열어 보니 반납은 한 줄뿐이었어요.

이 장을 마치면 "두 번 들어왔다"는 말을 들었을 때 **몇 줄이 적혔고, 몇 번 읽혔고, 몇 번 지급됐는지**를 따로 셀 수 있어요. 낱말 여섯 개만 먼저 맞춰 둘게요.

| 낱말 | 이 책에서의 뜻 |
|---|---|
| **Kafka** | 일어난 일을 순서대로 적어 두는 서버. 읽어도 지워지지 않아요 |
| **레코드**(record) | 적힌 한 줄. 여기서는 "A 지역의 R1을 반납했다"예요 |
| **토픽**(topic)과 **파티션**(partition) | 공책의 이름과, 그 공책을 나눈 묶음. 이 장에서는 묶음이 하나예요 |
| **오프셋**(offset) | 파티션 안에서 몇 번째 줄인지. **0부터** 세요 |
| **소비자 그룹**(consumer group) | 일을 나눠 맡은 프로그램들의 이름. "보상 담당", "통계 담당"처럼요 |
| **저장한 위치**(committed offset) | 그 그룹이 **다음에 읽을** 번호. 마지막으로 읽은 번호가 아니에요 |

반납 기록을 공책에 적었다고 생각해 보세요. 보상 담당과 통계 담당은 같은 공책을 보면서, 책갈피는 따로 꽂아요. 실제 Kafka가 공책과 다른 점도 있어요. 번호는 파티션마다 따로 붙고, 오래된 줄은 정책에 따라 지워지고, 중간 번호가 비어 있을 수도 있어요([[KF-2부_저장된_로그를_직접_읽다#^kf-05|05장]]).

### 입력과 기대값: 반납 한 번에 200점 한 번

| 항목 | 이 장의 내용 |
|---|---|
| 처음 상태 | 손님 U1의 잔액 1,000점. A 지역 대여 R1이 정상으로 반납됐어요 |
| 규칙 | 한 반납에 한 사람에게 200점 **한 번** |
| 기대 결과 | 몇 번을 읽든 1,200점 |
| 있으면 안 되는 일 | 1,400점(두 번 지급), 1,000점(지급 빠짐) |

마지막 줄을 가리고 잔액을 먼저 예상해 보세요.

| 일어난 일 | DB 잔액 | 저장한 위치 |
|---|---:|---:|
| 파티션 0의 0번에 반납 E1이 적혀 있어요 | 1,000 | 0 |
| 보상 서버가 E1을 읽어요 | 1,000 | 0 |
| 200점을 지급하고 **DB 커밋**을 해요 | 1,200 | 0 |
| 위치를 저장하기 전에 서버가 꺼져요 | 1,200 | 0 |
| 새 서버가 0번부터 다시 읽고, 확인 없이 지급해요 | **?** | 1 |

이 표는 시작하기 전에 위치 0을 **일부러 저장해 뒀어요.** 처음 만든 그룹에는 저장한 위치가 아예 없어요. 그때 어디서부터 읽는지는 따로 정해요([[KF-5부_읽은_위치와_끝낸_위치#^kf-17|17장]]).

### 세 줄을 적고 두 번 읽어 봐요

실습용 브로커를 켜요. **브로커**(broker)는 레코드를 받아 저장하고 돌려주는 Kafka 서버예요. 내 컴퓨터에서만 붙을 수 있고, 끄면 데이터까지 지워지는 연습용이에요.

**명령: 브로커를 켜고 토픽 만들기** (`_실습` 폴더에서, 터미널 하나로 이어서)

```bash
./single/start.sh            # 새 브로커를 켜요. "켜짐: 127.0.0.1:…"이 나오면 준비 끝
source single/env.sh         # 이 터미널에 주소($BS)와 명령을 알려 줘요
kafka-topics.sh --bootstrap-server $BS --create \
  --topic lab06-returns --partitions 1 --replication-factor 1
```

| 조각 | 하는 일 |
|---|---|
| `$BS` | 켜진 브로커의 주소. 켤 때마다 비어 있는 포트를 골라서 달라져요 |
| `--partitions 1` | 묶음을 하나만 만들어요. 번호가 한 줄로 이어져서 보기 쉬워요 |
| `--replication-factor 1` | 사본 없이 한 벌만 둬요. **실서비스에서는 쓰지 않아요**([[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-41\|41장]]) |

**명령: 세 줄을 딱 한 번 적기**

```bash src=00-three.sh
printf '%s\n' 'A:R1|E1,200' 'A:R1|E2,200' 'A:R1|E1,900' |
  kafka-console-producer.sh --bootstrap-server $BS --topic lab06-returns \
    --reader-property parse.key=true --reader-property 'key.separator=|' \
    --command-property acks=all
```

`|` 앞이 **키**(key), 뒤가 **값**(value)이에요. 키는 어떤 대여의 일인지, 값은 사건 이름과 점수예요. 성공하면 아무 말 없이 끝나요.

#### 실행 직전: 같은 자리를 두 번 읽으면 줄 수가 늘까요?

읽기 명령을 한 번 치고, 똑같이 한 번 더 쳐요. 공책의 줄은 몇 개일까요?

#### 실행 직후: 여섯 번 봤지만 세 줄 그대로예요

![[kf-00-2_여섯_번_봐도_세_줄.svg]]

**명령: 처음부터 세 줄 읽기** (두 번 쳐요)

```bash src=00-read.sh
kafka-console-consumer.sh --bootstrap-server $BS --topic lab06-returns \
  --partition 0 --offset earliest --max-messages 3 --timeout-ms 15000 \
  --formatter-property print.partition=true \
  --formatter-property print.offset=true \
  --formatter-property print.key=true
```

**실행 결과: 두 번 모두 같아요**

```text out=cli/00-read lines=6-9
Partition:0	Offset:0	A:R1	E1,200
Partition:0	Offset:1	A:R1	E2,200
Partition:0	Offset:2	A:R1	E1,900
Processed a total of 3 messages
```

**명령: 끝 번호 물어보기**

```text out=cli/00-end
$ kafka-get-offsets.sh --bootstrap-server $BS --topic lab06-returns --time latest
lab06-returns:0:3
```

앞의 `0`은 파티션, 뒤의 `3`은 **다음에 적힐 번호**예요. 마지막 줄은 2번이고, 끝 번호는 3이에요. 읽어도 지워지지 않고, 읽어도 늘지 않아요.

**정확히 말하면** 이 명령은 `--partition 0 --offset earliest`로 자리를 직접 골랐어요. 그룹의 책갈피를 쓰지 않았으니, 서버가 꺼졌다 켜질 때 어디서 시작하는지는 아직 보여 주지 못해요. 그것은 바로 다음 실험이 보여 줘요.

> [!quote]- 원본: 토픽을 만든 직후의 상태
> 리더와 복제본, 비어 있는 파티션의 처음과 끝 번호예요.
> ```text out=cli/00-create
> $ kafka-topics.sh --bootstrap-server $BS --create \
>     --topic lab06-returns --partitions 1 --replication-factor 1
> Created topic lab06-returns.
> $ kafka-topics.sh --bootstrap-server $BS --describe --topic lab06-returns
> Topic: lab06-returns	TopicId: Rm8fXriKTHaFvexNOXClvQ	PartitionCount: 1	ReplicationFactor: 1	Configs: min.insync.replicas=1
> 	Topic: lab06-returns	Partition: 0	Leader: 1	Replicas: 1	Isr: 1	Elr: 	LastKnownElr: 
> $ kafka-get-offsets.sh --bootstrap-server $BS --topic lab06-returns --time earliest
> lab06-returns:0:0
> $ kafka-get-offsets.sh --bootstrap-server $BS --topic lab06-returns --time latest
> lab06-returns:0:0
> ```

### 꺼지는 순간을 골라서 1,400점을 만들어요

서버가 꺼질 때를 기다릴 수는 없으니, 프로그램으로 그 자리를 정확히 만들어요. 지급을 저장한 뒤 위치 저장을 **건너뛰고** 소비자를 닫아요. 같은 그룹 이름으로 새 소비자를 열면 저장한 위치에서 시작해요.

**코드: 어느 쪽을 먼저 저장할지 갈리는 두 줄** (`first/LedgerProbe.java`의 일부. `early`면 위치만, 아니면 지급만 해요)

```java src=LedgerProbe#boundary
if (early) c.commitSync(first.nextOffsets());
else results.add(apply(url, first.iterator().next(), safe));
```

**명령: 세 가지 경로를 차례로 돌리기**

```bash
SQLITE=$(tr ':' '\n' < java/build/run.path | grep sqlite)     # 원장으로 쓸 작은 DB
java -cp "$KAFKA_HOME/libs/*:$SQLITE" first/LedgerProbe.java $BS
```

**실행 결과: 경로마다 다른 잔액**

```text out=first/LedgerProbe
early resume=1 next=1 balance=1000 []
naive resume=0 next=1 balance=1400 [PAID_WITHOUT_GUARD, PAID_WITHOUT_GUARD]
safe resume=0 next=3 balance=1200 [APPLIED, REPLAY, SAME_GRANT, CONFLICT]
```

`resume`은 새 소비자가 시작한 번호, `next`는 관찰을 멈췄을 때의 저장한 위치예요.

| 경로 | 먼저 끝낸 일 | 다시 켠 뒤 시작 | 잔액 |
|---|---|---:|---:|
| `early` | 위치만 저장 | 1 | 1,000. E1의 지급이 빠졌어요 |
| `naive` | 지급만 저장 | 0 | **1,400.** E1을 또 지급했어요 |
| `safe` | 지급과 "E1을 받았음"을 함께 저장 | 0 | 1,200 |

`naive`가 이 장의 사고예요. `safe`가 무엇을 더 했는지는 이 장의 끝에서 보고, 코드는 [[KF-6부_한_번_처리했다는_말의_범위#^kf-20|20장]]과 [[KF-7부_DB와_Kafka_사이의_빈틈#^kf-25|25장]]에서 한 줄씩 봐요.

**정확히 말하면** 세 경로는 **관찰을 멈춘 때가 달라요.** `early`는 E2를 처리하기 전에, `naive`는 E1을 한 번 더 처리한 직후에 멈췄어요. "세 경로 모두 세 줄을 끝까지 처리했더니 이렇게 됐다"고 읽으면 안 돼요. 소비자를 닫아서 흉내 낸 것이라, 전원이 나가거나 디스크가 고장 난 상황도 아니에요.

### 일부러 깨 봐요: 정말로 두 번 보냈다면 무엇이 다를까요

담당자의 짐작처럼 메시지가 두 번 들어간 경우도 만들어 봐요. 새 토픽에 같은 내용을 두 번 보내요.

![[kf-00-3_또_읽기와_또_보내기.svg]]

**실행 결과: 또 읽었을 때와 또 보냈을 때의 끝 번호**

```text out=cli/00-again lines=13-20
$ kafka-get-offsets.sh --bootstrap-server $BS --topic lab06-again
lab06-again:0:1
# 이번에는 똑같은 내용을 한 번 더 보내요
$ echo 'A:R1|E1,200' | kafka-console-producer.sh --bootstrap-server $BS \
    --topic lab06-again --reader-property parse.key=true \
    --reader-property 'key.separator=|'
$ kafka-get-offsets.sh --bootstrap-server $BS --topic lab06-again
lab06-again:0:2
```

Kafka는 내용이 같다고 합쳐 주지 않아요. **적으라고 한 번 할 때마다 한 줄**이에요. 그래서 끝 번호가 1에서 2로 늘었어요.

두 경우를 가르는 증거는 이것이에요.

| 물어볼 것 | 또 읽음 | 또 보냄 |
|---|---|---|
| 끝 번호 | 그대로 | 늘어요 |
| 두 번 처리한 로그의 오프셋 | **같은** 번호 | **다른** 번호 |
| 의심할 곳 | 소비자의 재시작, 위치 저장 | 보내는 쪽의 재시도 |

> [!quote]- 원본: 보내고 읽은 명령과 결과 전체
> ```text out=cli/00-again
> $ kafka-topics.sh --bootstrap-server $BS --create --topic lab06-again --partitions 1 --replication-factor 1
> Created topic lab06-again.
> # 한 번 보내고, 같은 자리를 두 번 읽어요
> $ echo 'A:R1|E1,200' | kafka-console-producer.sh --bootstrap-server $BS \
>     --topic lab06-again --reader-property parse.key=true \
>     --reader-property 'key.separator=|'
> $ kafka-console-consumer.sh --bootstrap-server $BS --topic lab06-again --partition 0 --offset 0 \
>     --max-messages 1 --formatter-property print.offset=true 2> /dev/null
> Offset:0	E1,200
> $ kafka-console-consumer.sh --bootstrap-server $BS --topic lab06-again --partition 0 --offset 0 \
>     --max-messages 1 --formatter-property print.offset=true 2> /dev/null
> Offset:0	E1,200
> $ kafka-get-offsets.sh --bootstrap-server $BS --topic lab06-again
> lab06-again:0:1
> # 이번에는 똑같은 내용을 한 번 더 보내요
> $ echo 'A:R1|E1,200' | kafka-console-producer.sh --bootstrap-server $BS \
>     --topic lab06-again --reader-property parse.key=true \
>     --reader-property 'key.separator=|'
> $ kafka-get-offsets.sh --bootstrap-server $BS --topic lab06-again
> lab06-again:0:2
> ```

### 고치고 다시 재요: 세 문제에는 세 가지 확인이 필요해요

맨 처음 적은 세 줄에는 일부러 세 가지 문제를 넣어 뒀어요.

![[kf-00-4_세_문제_세_열쇠.svg]]

`safe` 경로는 소비자를 다시 켜서 모두 **네 번** 처리했고, 네 번의 판정이 저마다 달랐어요.

| 처리한 차례 | 오프셋 | 입력 | 판정 | 받은 사건 | 지급 | 충돌 |
|---|---:|---|---|---:|---:|---:|
| 처음 | 0 | E1, 200 | `APPLIED` 지급함 | 1 | 1 | 0 |
| 다시 켠 뒤 | 0 | E1, 200 | `REPLAY` 이미 받은 사건 | 1 | 1 | 0 |
| 이어서 | 1 | E2, 200 | `SAME_GRANT` 이미 준 보상 | 2 | 1 | 0 |
| 끝으로 | 2 | E1, 900 | `CONFLICT` 이름은 같은데 내용이 다름 | 2 | 1 | 1 |

사건 이름만 확인하면 E2에 또 200점을 줘요. 대여 번호만 확인하면 900점짜리 이상한 E1을 조용히 넘겨요. 그래서 **받은 사건, 지급, 본문**을 따로 봐요.

**남는 위험**: 충돌로 빼 둔 한 건은 저절로 풀리지 않아요. 사람이 원인을 찾아야 끝나요.

> [!note]- 더 깊이: 이 규칙은 앞선 책과 같아요
> 동시성 책과 테스트 책에서도 반납 한 번에 200점, 처음 잔액 1,000점, 판정 이름 `APPLIED`, `REPLAY`, `SAME_GRANT`, `CONFLICT`를 써요. 이 책은 거기에 Kafka 쪽에서 벌어지는 일(누가 언제 위치를 저장하고, 왜 또 읽는지)을 더해요. 앞선 책을 읽지 않았어도 괜찮아요. 가상의 공공자전거 서비스이고, 실제 지자체의 정책이 아니에요.

### 무엇을 고를까요

"두 번 지급됐다"는 신고를 받았을 때 떠오르는 처방들이에요.

| 처방 | 막는 것 | 못 막는 것 | 고를 때 |
|---|---|---|---|
| 위치를 먼저 저장하기 | 또 읽어서 생기는 중복 | **지급이 빠져요** | 빠져도 되는 일(예: 화면 새로고침 알림) |
| 받은 사건을 DB에 함께 적기 | 같은 사건의 재처리 | 새 이름으로 온 같은 반납 | 거의 언제나 |
| 지급에 유일 키 두기 | 같은 반납에 두 번 지급 | 같은 이름의 다른 금액 | 돈이나 점수를 다룰 때 |
| Kafka의 `exactly-once` 켜기 | Kafka 안에서 읽고 쓰는 일의 중복 | **우리 DB의 지급** | Kafka에서 읽어 Kafka로 쓸 때([[KF-6부_한_번_처리했다는_말의_범위#^kf-23\|23장]]) |

처음 두 줄을 견줘 보세요. 위치를 먼저 저장하면 간단하지만 1,000점이 될 수 있어요. 받은 사건을 함께 적으면 표가 하나 늘지만 1,200점을 지켜요. 점수라면 뒤의 것이 맞아요.

### 스스로 확인하기

**핵심 세 문장**

1. Kafka의 한 줄은 여러 번 읽힐 수 있고, 읽은 횟수와 적힌 줄 수는 따로 세요.
2. 저장한 위치는 "다음에 읽을 번호"이고, 업무가 끝났다는 증거가 아니에요.
3. 같은 줄의 재독, 새 이름의 같은 반납, 같은 이름의 다른 내용은 서로 다른 값으로 알아봐요.

**직접 바꿔 볼 과제**: 사건표에서 "꺼져요" 줄을 두 군데로 옮겨 보세요. E1을 읽은 직후에 꺼지면 다시 켠 뒤의 잔액은 얼마인가요? 위치 1을 저장한 직후에 꺼지면요? 표를 새로 그려 본 다음 [[KF_연습문제#^ex-00|연습문제 00]]을 풀어 보세요. 답은 [[KF_연습문제_해설#^sol-00|해설 00]]에 있어요.

**면접 질문**: "Kafka 소비자가 같은 메시지를 두 번 처리했습니다. 무엇부터 확인하시겠습니까?" [[KF_면접_질문#^iv-00|면접 질문 00]]

- 꼬리 질문: 끝 번호가 늘지 않았는데도 두 번 지급됐다면, 어디를 의심하나요?

**다음 장으로 넘어갈 기준**: 1,400점이 된 까닭을 "Kafka에 두 줄"이라는 말 없이 설명할 수 있으면 돼요. 브로커는 켜 둔 채로 이어서 써도 되고, 끝내려면 `./single/stop.sh`를 실행하면 데이터까지 지워져요. 그런데 이렇게 번거로운 Kafka를 왜 가운데에 둘까요? 다음 장에서 Kafka 없이 처리하는 방법들과 견줘요.

### 출처

- 읽은 뒤에도 지우지 않고, 필요한 만큼 다시 읽을 수 있다는 것: [Kafka 4.2, Introduction](https://kafka.apache.org/42/getting-started/introduction/)의 "Main Concepts and Terminology"
- 저장한 위치가 다음에 읽을 번호라는 것: [KafkaConsumer 4.2, Offsets and Consumer Position](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/consumer/KafkaConsumer.html)
- 위치를 먼저 저장할 때와 나중에 저장할 때의 차이: [Kafka 4.2, Design](https://kafka.apache.org/42/design/design/)의 "Message Delivery Semantics"
- 직접 실행: `cli/00-create`, `cli/00-three`, `cli/00-read`, `cli/00-end`, `cli/00-again`, `first/LedgerProbe`. 시나리오 [[KF_검증_기록과_참고자료#^a01|A01]], [[KF_검증_기록과_참고자료#^a02|A02]], [[KF_검증_기록과_참고자료#^a03|A03]], [[KF_검증_기록과_참고자료#^b02|B02]]. **증거의 수준**: 실제 브로커 한 대와 SQLite 파일. 꺼짐은 소비자를 닫아서 흉내 냈어요. 확인한 날 2026-12-24.

---

## 01장. API에서 바로 처리하면 안 될까? ^kf-01

### 먼저 답부터

**손님이 기다려야 하는 일은 바로 처리하고, 나중에 해도 되는 일은 적어 두고 따로 처리해요. Kafka는 그 적어 두는 곳의 하나일 뿐이에요.**

![[kf-01-1_손님이_기다린_시간.svg]]

- 반납 버튼을 누른 사람은 **반납이 저장됐는지**만 알면 돼요. 푸시까지 기다릴 까닭이 없어요.
- 작은 서비스라면 **DB의 작업 테이블**이 Kafka보다 간단하고 빨라요.
- 여러 서비스가 저마다 읽고, 지난 일을 **다시 읽어야** 할 때 Kafka가 값을 해요.

### 어떤 일이 있었나요

> 반납 API가 보상 서비스와 푸시 서버를 차례로 불렀어요. 어느 날 푸시 서버가 느려지자 반납 버튼이 멈췄고, 푸시가 실패하자 "반납 실패"가 떴어요. 그런데 DB에는 반납이 이미 저장돼 있었어요. 손님은 반납 버튼을 세 번 더 눌렀어요.

이 장을 마치면 업무마다 "언제까지, 누가 책임지고, 실패하면 누가 다시 하나"를 적고, 거기에 맞는 가장 간단한 도구를 고를 수 있어요.

### 입력과 기대값: 푸시가 실패해도 반납은 성공이에요

| 업무 | 언제까지 | 실패하면 | 다시 할 사람 |
|---|---|---|---|
| 반납 확정 | **지금.** 손님이 기다려요 | 손님에게 실패라고 알려요 | 손님 |
| 보상 200점 | 몇 초에서 몇 분 | 숨기면 안 돼요. 꼭 지급해야 해요 | 보상 서비스 |
| 통계 | 오늘 안 | 다시 세면 돼요 | 통계 서비스 |
| 푸시 알림 | 되도록 빨리 | 못 보내도 괜찮아요 | 알림 서비스. 오래된 것은 버려요 |

실험은 반납 세 건(R1, R2, R3)이에요. 보상은 30ms, 푸시는 300ms가 걸리고, **R2의 푸시는 실패**하도록 흉내 냈어요. 기대 결과는 "세 건 모두 반납 완료, 보상 세 건"이에요.

### 모두 끝내고 답하면 가장 약한 곳을 따라가요

![[kf-01-2_지금과_나중.svg]]

#### 실행 직전: R2의 손님은 어떤 답을 볼까요?

반납을 DB에 저장하고, 보상을 주고, 푸시를 보내다 실패했어요. 손님의 화면에는 무엇이 뜰까요? DB의 반납은요?

#### 실행 직후: 저장은 됐는데 손님은 오류를 봤어요

**실행 결과: 응답 전에 모두 처리하기**

```text out=java/FourWays lines=1-4
[응답 전에 모두 처리]
  A:R1 응답 332 ms, 손님이 본 답: 반납 완료, DB의 반납: 1건
  A:R2 응답 330 ms, 손님이 본 답: 오류: 푸시 서버 오류, DB의 반납: 1건
  A:R3 응답 330 ms, 손님이 본 답: 반납 완료, DB의 반납: 1건
```

푸시는 못 보내도 되는 일이었는데, 순서대로 부르는 바람에 **가장 중요한 일의 답을 바꿨어요.** 시간도 세 가지 일을 모두 더한 만큼 걸려요.

할 일을 적어 두고 바로 답하면 이렇게 돼요.

**코드: 반납과 할 일을 한 트랜잭션에** (DB 작업 테이블)

```java src=FourWays#jobs
var jobs = open();
jobs.setAutoCommit(false);
measure("DB 작업 테이블", jobs, ride -> {
    run(jobs, "INSERT INTO ride VALUES ('" + ride + "')");
    // 할 일도 같은 트랜잭션에
    run(jobs, "INSERT INTO job VALUES ('" + ride + "')");
    jobs.commit();
});
```

**실행 결과: 적어 두고 바로 답하기**

```text out=java/FourWays lines=5-9
[DB 작업 테이블]
  A:R1 응답   0 ms, 손님이 본 답: 반납 완료, DB의 반납: 1건
  A:R2 응답   0 ms, 손님이 본 답: 반납 완료, DB의 반납: 1건
  A:R3 응답   0 ms, 손님이 본 답: 반납 완료, DB의 반납: 1건
  일꾼이 끝낸 보상 3건, 작업 테이블에 남은 줄 0개
```

**정확히 말하면** 1ms도 안 걸린 것은 DB가 이 프로그램 안의 메모리에 있어서예요. 실제 DB라면 몇 ms가 걸려요. 여기서 볼 것은 크기가 아니라 **푸시의 300ms가 응답에서 빠졌다**는 점이에요. 푸시와 보상을 동시에 부르는 방법도 있지만, 그래도 가장 느린 것만큼은 기다리고, 실패의 책임도 그대로예요.

### 끝낸 줄을 지우면 나중에 온 서비스는 못 봐요

같은 반납을 Kafka에도 적어 봤어요.

**코드: 저장됐다는 답까지만 기다리기**

```java src=FourWays#log
measure("Kafka에 적기", log, ride -> {
    run(log, "INSERT INTO ride VALUES ('" + ride + "')");
    send(producer, topic, 0, ride, "반납");  // 저장됐다는 답까지만 기다려요
});
```

**실행 결과: 나중에 온 통계 서비스가 본 것**

```text out=java/FourWays lines=10-17
[Kafka에 적기]
  A:R1 응답   8 ms, 손님이 본 답: 반납 완료, DB의 반납: 1건
  A:R2 응답   7 ms, 손님이 본 답: 반납 완료, DB의 반납: 1건
  A:R3 응답   7 ms, 손님이 본 답: 반납 완료, DB의 반납: 1건
  보상 서비스가 읽은 반납 3건, 토픽에 남은 레코드 3개
[나중에 통계 서비스를 새로 붙이면]
  작업 테이블에서 볼 수 있는 지난 반납 0건
  Kafka에서 볼 수 있는 지난 반납 3건
```

작업 테이블은 **할 일 목록**이라, 일꾼이 끝낸 줄을 지웠어요. Kafka는 **일어난 일의 기록**이라, 보상 서비스가 읽은 뒤에도 남아 있어요. 그래서 나중에 생긴 통계 서비스가 지난 반납을 처음부터 읽을 수 있어요.

![[kf-01-3_끝낸_뒤에_남는_것.svg]]

**정확히 말하면** Kafka에도 영원히 남지는 않아요. 기본값은 7일이고, 토픽마다 바꿀 수 있어요([[KF-2부_저장된_로그를_직접_읽다#^kf-06|06장]]). 작업 테이블도 줄을 지우지 않고 "끝남" 표시를 하면 남길 수 있어요. 다만 그때는 새 서비스가 어디까지 읽었는지를 직접 만들어 관리해야 해요. **그룹마다 책갈피를 따로 두는 일**을 Kafka는 처음부터 해 줘요.

> [!note]- 더 깊이: 작업 큐와 이벤트 로그는 무엇이 다를까요?
> 작업 큐(예: RabbitMQ의 기본 큐)는 메시지를 일꾼 한 명에게 건네고, 끝났다는 확인을 받으면 지워요. "이 일을 누군가 한 번 해 주세요"에 잘 맞아요. 이벤트 로그는 지우지 않고, 읽는 쪽이 자기 위치를 기억해요. "이런 일이 있었어요"를 여럿이 듣는 데 맞아요.
>
> 경계가 딱 나뉘지는 않아요. RabbitMQ에도 지우지 않는 스트림이 있고, Kafka 4.2에는 큐처럼 하나씩 나눠 갖는 Share Group이 있어요([[KF-4부_누구에게_어떤_순서로_보일까#^kf-15|15장]]).

### 일부러 깨 봐요: Kafka에 적으면 정말 안전할까요

방금 코드에서 DB에 저장하는 줄과 Kafka에 보내는 줄은 **따로** 실행돼요. 그 사이에 서버가 꺼지면 어떻게 될까요?

| 꺼진 자리 | DB의 반납 | Kafka의 기록 | 보상 |
|---|---|---|---|
| DB 저장 전 | 없음 | 없음 | 없음. 손님이 다시 눌러요 |
| **DB 저장 뒤, 보내기 전** | 있음 | **없음** | 영영 안 와요 |
| 보낸 뒤 | 있음 | 있음 | 곧 와요 |

작업 테이블은 반납과 할 일을 **한 트랜잭션**에 넣어서 이 구멍이 없어요. Kafka로 바꾸면서 새로 생긴 약점이에요.

### 고치고 다시 재요: 두 장점을 합쳐요

반납과 "보낼 소식"을 한 트랜잭션으로 DB에 적고, 따로 도는 프로그램이 그것을 Kafka로 옮기면 돼요. 이 표를 **Outbox**(보낼 편지함)라고 해요. 앞 표의 가운데 줄에서 꺼져도, 다시 켜진 프로그램이 DB에 남은 소식을 보내요. 실제로 꺼 보는 실험은 [[KF-7부_DB와_Kafka_사이의_빈틈#^kf-24|24장]]와 [[KF-7부_DB와_Kafka_사이의_빈틈#^kf-26|26장]]에서 해요.

**남는 위험**: 같은 소식을 **두 번 보낼 수 있어요.** 받는 쪽의 중복 확인([[KF-1부_한_번_반납한_사건을_따라가다#^kf-00|00장]])이 여전히 필요해요.

여기까지 오면 필요한 것이 늘었어요. 표 하나, 옮기는 프로그램 하나, Kafka, 중복 확인. 그래서 다음 질문을 먼저 해야 해요.

### 무엇을 고를까요

| 상황 | 첫 설계 | 다시 생각할 때 |
|---|---|---|
| 지금 빌릴 수 있는지 정하기 | DB의 조건으로 바로 판정 | 손님을 기다리게 해도 되면 |
| 지도에 최신 상태를 잠깐 보여 주기 | Redis 캐시, 원본은 DB | 얼마나 늦어도 되는지가 바뀌면 |
| 켜져 있는 화면에 바로 알리기 | Redis Pub/Sub, 다시 붙으면 원본에서 새로 읽기 | 끊긴 동안의 변경을 **모두** 다시 봐야 하면 |
| 우리 서비스 안의 뒷일 몇 가지 | **DB 작업 테이블** | 읽는 서비스가 늘거나 DB가 버거워지면 |
| 이미 Redis를 쓰고, 확인 안 된 일을 추적 | Redis Streams | 오래 보관하거나 그룹이 많아지면 |
| 보상, 통계, 알림이 **저마다** 읽고 다시 처리 | DB의 Outbox와 Kafka | 읽는 쪽이 하나로 줄면 |

| 견줄 것 | DB 작업 테이블 | Kafka |
|---|---|---|
| 새로 돌릴 서버 | 없음 | 브로커(보통 세 대 이상)와 감시 |
| 반납과 함께 저장 | **한 트랜잭션** | 따로. Outbox가 필요해요 |
| 읽는 서비스 추가 | 표와 코드를 고쳐요 | 그룹 이름만 새로 정해요 |
| 지난 일 다시 처리 | 직접 만들어요 | 위치를 옮기면 돼요 |
| 순서와 병렬 | 직접 정해요 | 파티션이 정해요([[KF-4부_누구에게_어떤_순서로_보일까#^kf-13\|13장]]) |

도구를 들이는 것이 목표가 아니에요. 언제까지 무엇이 확정돼야 하고, 실패하면 누가 무엇으로 되살리는지에 답하면 도구가 정해져요. 서비스 하나에 뒷일 하나라면 작업 테이블로 시작하세요.

> [!note]- 더 깊이: "느슨하게 이어진다"는 말의 값
> 반납 서비스가 보상 서비스를 직접 부르지 않으니, 보상 서비스가 꺼져 있어도 반납은 돼요. 대신 반납이 끝났는데 점수는 아직인 시간이 생겨요. 손님에게 "적립 예정"이라고 보여 줄지, 언제부터 이상하다고 볼지를 정해야 해요. 이 약속이 없으면 느슨함은 "아무도 모르는 실패"가 돼요([[KF-12부_지연과_비용과_접근_권한과_복구#^kf-44|44장]]).

### 스스로 확인하기

**핵심 세 문장**

1. 응답 전에 끝낼 일은 손님이 결과를 알아야 하는 일뿐이에요.
2. 작업 테이블은 할 일 목록이라 끝내면 지우고, Kafka는 일어난 일의 기록이라 여럿이 다시 읽어요.
3. DB 저장과 Kafka 발행은 따로 성공하므로, 그 사이의 구멍을 메울 방법을 함께 골라야 해요.

**직접 바꿔 볼 과제**: 지금 만드는 서비스에서 응답 전에 하는 일을 모두 적고, "입력과 기대값"의 표처럼 네 칸을 채워 보세요. "실패해도 손님에게 실패라고 하면 안 되는 일"이 응답 전에 들어 있나요? [[KF_연습문제#^ex-01|연습문제 01]] · [[KF_연습문제_해설#^sol-01|해설 01]]

**면접 질문**: "반납 API에서 마일리지 적립을 왜 비동기로 분리했습니까? DB 테이블로는 안 됩니까?" [[KF_면접_질문#^iv-01|면접 질문 01]]

- 꼬리 질문: 분리한 뒤 손님이 "점수가 안 들어왔다"고 하면 어떻게 확인하나요?

**다음 장으로 넘어갈 기준**: Kafka를 쓰지 않아도 되는 상황을 둘 이상 말할 수 있으면 돼요. 쓰기로 했다면, 이제 한 줄에 무엇을 적을지 정해야 해요.

### 출처

- 로그가 읽은 뒤에도 남고 토픽마다 보존을 정한다는 것: [Kafka 4.2, Introduction](https://kafka.apache.org/42/getting-started/introduction/)
- 메시지 큐, 활동 추적 같은 쓰임새: [Kafka 4.2, Use Cases](https://kafka.apache.org/42/getting-started/uses/)
- 확인받은 메시지를 지우는 작업 큐: [RabbitMQ, Consumer Acknowledgements](https://www.rabbitmq.com/docs/confirms) (이 책에서 직접 돌려 보지는 않았어요)
- DB 저장과 발행을 묶는 방법: [AWS, Transactional outbox pattern](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/transactional-outbox.html)
- 직접 실행: `java/FourWays`. **증거의 수준**: 실제 브로커 한 대, DB는 메모리 안의 SQLite, 보상과 푸시는 정해진 시간만큼 멈추는 흉내예요. "꺼진 자리" 표는 손으로 따진 것이고 [[KF-7부_DB와_Kafka_사이의_빈틈#^kf-24|24장]]에서 직접 꺼 봐요. 확인한 날 2026-12-24.

---

## 02장. 레코드에는 어떤 정보를 넣을까? ^kf-02

### 먼저 답부터

**무슨 일이 있었는지와 그 사건의 이름을 직접 적어요. 몇 번째 줄인지는 Kafka가 붙여 주지만, 그 번호를 사건의 이름으로 쓰면 안 돼요.**

![[kf-02-1_레코드의_칸.svg]]

- **키**는 어느 줄로 갈지 정하고, **값**은 무슨 일이 있었는지 말해요.
- 사건 이름(ID)은 **보내는 쪽이 처음에 한 번** 정하고, 다시 보낼 때도 바꾸지 않아요.
- 토픽, 파티션, 오프셋은 자리의 번호예요. 토픽을 새로 만들면 같은 번호에 **다른 사건**이 앉아요.

### 어떤 일이 있었나요

> 중복을 막으려고 "토픽, 파티션, 오프셋"을 처리한 목록에 적어 뒀어요. 겹칠 리 없는 번호니까요. 몇 달 뒤 테스트하던 토픽을 지우고 같은 이름으로 다시 만들었어요. 그날부터 새 반납 몇 건이 "이미 처리함"으로 버려졌어요.

이 장을 마치면 레코드의 칸마다 누가 적고, 언제까지 믿어도 되는지 말할 수 있어요.

### 입력과 기대값: 이름표마다 수명이 달라요

A 지역의 대여 R1을 반납한 사건 E1을 보내요. 파티션이 세 개인 토픽이에요.

| 이름표 | 이 장의 값 | 무엇을 가리키나 |
|---|---|---|
| 대여 식별자 | A, R1 | 어떤 대여의 반납인가 |
| 사건 ID | A, E1 | 어떤 사건인가. 재전송을 알아보는 이름 |
| 추적 ID | `demo-return-1` | 어떤 요청에서 시작됐나. 로그를 잇는 실 |
| 물리 위치 | 토픽, 1, 0 | 지금 이 토픽의 몇 번째 줄인가 |

기대 결과는 "보낸 쪽이 받은 자리와 받은 쪽이 본 자리가 같다"예요.

### 한 줄을 보내고 모든 칸을 꺼내 봐요

#### 실행 직전: 보내지 않았는데 붙는 칸은 무엇일까요?

코드에는 토픽, 키, 값, 헤더만 있어요. 받은 쪽에서는 몇 칸이 보일까요?

**코드: 레코드 하나 만들어 보내기**

```java src=OneRecord#send
var record = new ProducerRecord<>(topic, "A:R1", "E1,200");   // 토픽, 키, 값
record.headers().add("correlation-id", "demo-return-1".getBytes(UTF_8));
var where = producer.send(record).get(20, TimeUnit.SECONDS);
```

#### 실행 직후: 파티션, 오프셋, 시각이 붙었어요

**실행 결과: 받은 쪽에서 꺼낸 칸들**

```text out=java/OneRecord
보낸 쪽이 받은 답: 파티션 1, 오프셋 0
받은 쪽이 본 레코드
  topic      lab06-record
  partition  1
  offset     0
  timestamp  방금 (CreateTime)
  key        A:R1 (4바이트)
  value      E1,200 (6바이트)
  header     correlation-id = demo-return-1
```

| 칸 | 누가 정하나 | 조심할 것 |
|---|---|---|
| `key` | 보낸 쪽 | 같은 키는 같은 파티션으로 가요. 조건이 있어요([[KF-4부_누구에게_어떤_순서로_보일까#^kf-13\|13장]]) |
| `value` | 보낸 쪽 | Kafka는 내용을 몰라요. 바이트로만 봐요 |
| `headers` | 보낸 쪽 | 추적 ID처럼 업무가 아닌 쪽지. 같은 이름을 여러 번 넣을 수도 있어요 |
| `timestamp` | 보낸 쪽이나 브로커 | 토픽 설정이 정해요 |
| `partition` | 보낸 쪽의 라이브러리 | 키의 바이트로 계산하거나 직접 골라요 |
| `offset` | **브로커** | 파티션마다 따로 세요 |

**정확히 말하면** Kafka에 저장되는 것은 글자가 아니라 **바이트**예요. `StringSerializer`가 글자를 UTF-8 바이트로 바꿔 보내고, 받는 쪽의 `StringDeserializer`가 되돌려요. 양쪽이 다르게 바꾸면 못 읽어요([[KF-9부_실패한_레코드를_다루다#^kf-34|34장]]). 키와 값은 비워 둘 수도 있어요. 값이 비면 어떤 토픽에서는 "지워 주세요"라는 뜻이 돼요([[KF-2부_저장된_로그를_직접_읽다#^kf-07|07장]]).

> [!quote]- 원본: 자바 없이 명령만으로 모든 칸 보기
> 헤더는 `이름:값`, 키 앞까지는 탭으로 나눠요.
> ```text out=cli/02-fields
> $ kafka-topics.sh --bootstrap-server $BS --create --topic lab06-fields --partitions 1 --replication-factor 1
> Created topic lab06-fields.
> $ printf 'correlation-id:demo-return-1\tA:R1|E1,200\n' |
>     kafka-console-producer.sh --bootstrap-server $BS --topic lab06-fields \
>       --reader-property parse.headers=true \
>       --reader-property parse.key=true --reader-property 'key.separator=|'
> $ kafka-console-consumer.sh --bootstrap-server $BS --topic lab06-fields --from-beginning --max-messages 1 \
>     --formatter-property print.timestamp=true --formatter-property print.partition=true \
>     --formatter-property print.offset=true --formatter-property print.headers=true \
>     --formatter-property print.key=true 2> /dev/null
> CreateTime:1798113060514	Partition:0	Offset:0	correlation-id:demo-return-1	A:R1	E1,200
> ```

### timestamp에는 반납한 때가 적힐 수도, 도착한 때가 적힐 수도 있어요

세 시간 전에 반납한 자전거의 소식이 지금 도착했어요. 레코드의 시각은 언제일까요?

**실행 결과: 토픽 설정에 따라 달라지는 시각**

```text out=java/WhoseTime
CreateTime     레코드의 시각: 3시간 전 (보낸 쪽이 적은 때)
LogAppendTime  레코드의 시각: 방금 (브로커가 받은 때)
```

토픽의 `message.timestamp.type`이 정해요. 기본값은 보낸 쪽이 적는 `CreateTime`이에요. 아무것도 적지 않으면 라이브러리가 **보내는 순간**을 넣어요. 반납한 순간이 아니에요.

그래서 시각은 이름을 붙여 나눠요.

| 시각 | 어디에 적나 |
|---|---|
| 실제로 반납한 때 | 값 안의 `occurredAt`. 업무가 믿는 시각이에요 |
| 레코드를 만든 때, 또는 브로커가 적은 때 | `timestamp` |
| 소비자가 처리한 때 | 우리 DB의 원장 |

**정확히 말하면** `CreateTime`에서는 브로커의 시계보다 너무 앞선 시각을 거절해요. 허용하는 차이는 `message.timestamp.after.max.ms`이고 4.2의 기본값은 1시간이에요. 단말기 시계가 하루 빠르면 레코드가 아예 저장되지 않을 수 있어요.

### 일부러 깨 봐요: 자리의 번호로 중복을 걸러요

처리한 목록을 두 벌 만들었어요. 하나는 물리 위치로, 하나는 지역과 사건 ID로 걸러요.

**코드: 두 가지 이름으로 거르기**

```java src=SameAddress#dedupe
String address = topic + ":" + r.partition() + ":" + r.offset();
// 지역과 사건 ID
String eventId = r.key().split(":")[0] + ":" + r.value().split(",")[0];
boolean newAddress = byAddress.add(address), newEvent = byEvent.add(eventId);
```

E1을 처리한 뒤 토픽을 지우고 같은 이름으로 다시 만들어, 전혀 다른 반납 E7을 보내요.

![[kf-02-3_같은_자리_다른_사건.svg]]

**실행 결과: 새 토픽의 E7을 두 소비자가 어떻게 했나**

```text out=java/SameAddress
E1,200  위치 (토픽, 0, 0)  위치로 거르면: 처리  사건 ID로 거르면: 처리
-- 같은 이름으로 다시 만듦. 토픽 ID가 달라짐
E7,200  위치 (토픽, 0, 0)  위치로 거르면: 이미 했다며 버림  사건 ID로 거르면: 처리
```

새 토픽의 첫 줄도 0번이에요. 위치로 거르는 소비자는 E7을 E1로 착각하고 버렸어요. 오류도 나지 않아요. 토픽 이름은 같아도 Kafka 안에서는 다른 **토픽 ID**를 받았는데, 우리 목록에는 이름만 적혀 있었어요.

### 고치고 다시 재요: 사건의 이름을 함께 보내요

같은 실행의 마지막 칸이 고친 쪽이에요. 지역과 사건 ID로 거른 소비자는 E7을 **처리**했어요. 이름표마다 언제 살아남는지 정리하면 이래요.

![[kf-02-2_이름표의_수명.svg]]

"다시 발행" 칸의 "같아야 함"은 저절로 되지 않아요. 재시도할 때마다 새 ID를 만들면, 같은 반납이 다른 사건으로 보여요. **사건 ID는 반납을 저장할 때 함께 만들어 두고** 그 값을 다시 보내야 해요([[KF-7부_DB와_Kafka_사이의_빈틈#^kf-24|24장]]).

고쳐도 남는 위험이 있어요. 보내는 쪽이 실수로 E1과 E2를 만들면 사건 ID로는 못 막아요. 그때는 대여 식별자로 지급을 막아요([[KF-7부_DB와_Kafka_사이의_빈틈#^kf-25|25장]]).

> [!note]- 더 깊이: 그래도 물리 위치를 적어 두는 까닭
> 중복을 거르는 열쇠로는 약하지만, **원본을 다시 찾아가는 주소**로는 가장 좋아요. 이상한 레코드를 빼 둘 때 토픽, 파티션, 오프셋을 함께 적으면 나중에 그 줄을 그대로 읽을 수 있어요. 다른 클러스터와 섞일 수 있으면 클러스터 ID와 토픽 ID까지 적어요([[KF-9부_실패한_레코드를_다루다#^kf-33|33장]]).

### 무엇을 고를까요

값에 무엇까지 담을지는 두 갈래예요.

| 담는 것 | 좋은 점 | 대가 | 고를 때 |
|---|---|---|---|
| **번호만**: "A의 R1이 반납됨" | 작고, 비밀이 새지 않고, 늘 최신을 읽어요 | 읽는 쪽이 원본 서비스에 다시 물어요. 원본이 꺼지면 멈춰요 | 읽는 쪽이 적고 원본 조회가 싸면 |
| **필요한 사실까지**: 자전거, 버전, 반납 시각 | 다시 묻지 않아도 돼요. 그때의 값이 남아요 | 커지고, 모양이 바뀔 때 조심해야 해요([[KF-9부_실패한_레코드를_다루다#^kf-35\|35장]]) | 읽는 쪽이 여럿이면. 이 책의 선택이에요 |

이 책의 뒤쪽에서 쓰는 반납 사건은 이런 모양이에요. 처음 몇 장은 읽기 쉽게 `E1,200`만 써요.

```json
{
  "eventId": "E1",
  "eventType": "RideReturned",
  "schemaVersion": 1,
  "tenantId": "A",
  "rideId": "R1",
  "bikeId": "B17",
  "bikeVersion": 9,
  "occurredAt": "2026-12-01T10:00:00+09:00",
  "correlationId": "demo-return-1"
}
```

여기에는 **200점이 없어요.** 반납 서비스는 "반납했다"는 사실만 알고, 몇 점을 줄지는 보상 서비스가 정해요. 전화번호나 카드 번호처럼 읽는 쪽이 꼭 필요하지 않은 개인 정보도 넣지 않아요. 한 번 적으면 보존 기간 동안 골라 지우기 어려워요.

### 스스로 확인하기

**핵심 세 문장**

1. 키와 값, 헤더는 보내는 쪽이 적고 오프셋은 브로커가 매겨요.
2. 물리 위치는 원본을 찾아가는 주소이고, 사건의 이름은 사건 ID예요.
3. 반납한 시각, 적힌 시각, 처리한 시각은 서로 다른 칸에 이름을 붙여 적어요.

**직접 바꿔 볼 과제**: `OneRecord`의 키를 `A:R2`로 바꿔 여러 번 돌려 보세요. 파티션은 늘 같나요? 키를 `null`로 바꾸면요? 결과를 적어 두면 [[KF-4부_누구에게_어떤_순서로_보일까#^kf-13|13장]]에서 까닭을 확인할 수 있어요. [[KF_연습문제#^ex-02|연습문제 02]] · [[KF_연습문제_해설#^sol-02|해설 02]]

**면접 질문**: "메시지의 중복을 토픽, 파티션, 오프셋으로 거르면 안 됩니까?" [[KF_면접_질문#^iv-02|면접 질문 02]]

- 꼬리 질문: 보내는 쪽이 재시도할 때마다 새 이벤트 ID를 만든다면 무엇으로 막나요?

**다음 장으로 넘어갈 기준**: 레코드의 여섯 칸을 "누가 적나"로 나눌 수 있으면 돼요. 이제 이 레코드를 보내러 갈 차례인데, 주소를 맞게 적어도 못 붙는 일이 있어요.

### 출처

- 사건에 키, 값, 시각, 선택적인 헤더가 있다는 것: [Kafka 4.2, Introduction](https://kafka.apache.org/42/getting-started/introduction/)
- 레코드가 저장되는 모양: [Kafka 4.2, Message Format](https://kafka.apache.org/42/implementation/message-format/)
- `message.timestamp.type`, `message.timestamp.after.max.ms`: [Kafka 4.2, Topic Configs](https://kafka.apache.org/42/configuration/topic-configs/). 기본값은 4.2.2 소스의 `ServerLogConfigs`에서 확인했어요
- 시각을 비워 두면 보내는 순간을 넣는다는 것: [ProducerRecord 4.2](https://kafka.apache.org/42/javadoc/org/apache/kafka/clients/producer/ProducerRecord.html)
- 직접 실행: `java/OneRecord`, `java/WhoseTime`, `java/SameAddress`, `cli/02-fields`. 시나리오 [[KF_검증_기록과_참고자료#^a02|A02]]. **증거의 수준**: 실제 브로커 한 대. 처리한 목록은 메모리 안의 집합이에요. 확인한 날 2026-12-24.

---

## 03장. 한 주소로 붙었는데 왜 다른 주소로 연결할까? ^kf-03

### 먼저 답부터

**처음 적은 주소는 안내 데스크일 뿐이고, 실제로 일할 브로커의 주소는 그 데스크가 알려 줘요. 알려 준 주소가 내 자리에서 닿지 않으면 실패해요.**

![[kf-03-1_안내_데스크.svg]]

- 처음 연결이 됐다고 끝난 게 아니에요. **두 번째 주소**로 다시 붙어요.
- 두 번째 주소는 브로커의 `advertised.listeners` 설정이 정해요. 클라이언트가 정하지 못해요.
- 같은 주소도 **어디서 보느냐**에 따라 다른 곳이에요. 컨테이너 안의 `localhost`는 그 컨테이너 자신이에요.

### 어떤 일이 있었나요

> 내 컴퓨터에서는 잘 됐어요. 컨테이너로 옮기자 `Connection to node 1 (localhost/127.0.0.1:9092) could not be established`가 끝없이 떴어요. 설정 파일에는 분명히 `broker:9092`라고 적었는데, 로그에는 적은 적 없는 `localhost`가 나왔어요.

이 장을 마치면 이 로그의 `localhost`가 어디서 왔는지 설명하고, 어디를 고쳐야 할지 좁힐 수 있어요.

| 낱말 | 뜻 |
|---|---|
| **초기 접속 주소**(bootstrap servers) | 클러스터를 처음 찾을 때 쓰는 주소. 하나만 살아 있어도 돼요 |
| **메타데이터**(metadata) | 브로커들의 주소와, 파티션마다 누가 맡는지 적은 안내장 |
| **리더**(leader) | 그 파티션의 읽기와 쓰기를 맡은 브로커 |
| **리스너**(listener) | 브로커가 손님을 맞는 문. 이름과 포트가 있어요 |

### 입력과 기대값: 같은 브로커를 두 자리에서 불러요

공식 이미지 `apache/kafka:4.2.2`를 켜고, 컨테이너의 9092번을 내 컴퓨터의 19092번에 이어 붙였어요.

| 부르는 자리 | 처음 적은 주소 | 그 주소로 연결 | 한 건 보내기 |
|---|---|---|---|
| 내 컴퓨터 | `127.0.0.1:19092` | 될 거예요 | **?** |
| 이웃 컨테이너 | `broker:9092` | 될 거예요 | **?** |

### 브로커에게 직접 물어보면 답이 보여요

라이브러리가 뒤에서 하는 첫 질문을 직접 해 봐요. 연결해서 "브로커가 누구누구 있나요?"라고 묻는 요청 하나예요.

**코드: 안내장만 받아 보기**

```java src=AskMetadata#ask
var request = MetadataRequest.Builder.allTopics().build((short) 12);
var answer = ask(address, request);
for (var b : answer.brokers())
    say("돌려받은 주소     %s:%d (브로커 %d)", b.host(), b.port(), b.id());
for (var topic : answer.topicMetadata())
    for (var p : topic.partitionMetadata())
        say("%s 파티션 %d의 리더  브로커 %d",
                topic.topic(), p.partition(), p.leaderId.orElse(-1));
```

#### 실행 직전: 돌려받을 주소는 무엇일까요?

`127.0.0.1:19092`로 물었어요. 브로커도 같은 주소를 돌려줄까요?

#### 실행 직후: 적은 적 없는 localhost:9092가 왔어요

**실행 결과: 내 컴퓨터에서 물어본 답과 보낸 결과**

```text out=docker/listeners lines=2-7
[내 컴퓨터에서 127.0.0.1:19092로]
처음 적은 주소    127.0.0.1:19092
돌려받은 주소     localhost:9092 (브로커 1)
lab06-door 파티션 0의 리더  브로커 1
WARN NetworkClient - [Producer clientId=producer-1] Connection to node 1 (localhost/127.0.0.1:9092) could not be established. Node may not be available.
못 보냄: TimeoutException: Expiring 1 record(s) for lab06-door-0:4001 ms has passed since batch creation
```

이웃 컨테이너에서도 `broker:9092`로 붙었는데 같은 경고가 나왔어요.

**실행 결과: 이웃 컨테이너에서 토픽 목록을 물었을 때**

```text out=docker/listeners lines=8-10
[이웃 컨테이너에서 broker:9092로]
WARN [AdminClient clientId=adminclient-1] Connection to node 1 (localhost/127.0.0.1:9092) could not be established. Node may not be available.
ERROR org.apache.kafka.common.errors.TimeoutException: Timed out waiting for a node assignment. Call: listTopics
```

처음 연결은 **성공했어요.** 안내장까지 받았어요. 그런데 안내장에 적힌 `localhost:9092`는 내 컴퓨터에서는 아무도 없는 포트이고, 이웃 컨테이너에서는 자기 자신이에요. 그래서 둘 다 두 번째 연결에서 막혔어요.

**정확히 말하면** 브로커는 손님이 어떤 주소로 왔는지 모르고, 자기 설정에 적힌 주소를 그대로 알려 줘요. 이 이미지의 기본 설정이 `advertised.listeners=PLAINTEXT://localhost:9092`였어요. 설정하지 않으면 `listeners`의 값을 써요. 문을 연 주소(`listeners`)와 알려 줄 주소(`advertised.listeners`)가 따로 있는 까닭은, 컨테이너나 클라우드에서는 **밖에서 부르는 이름이 다르기** 때문이에요.

왜 두 번이나 연결할까요? 파티션마다 맡은 브로커가 달라서예요. 주소를 하나만 알려 주면 그 브로커로 모든 데이터가 몰려요. 안내장을 받아 **리더에게 직접** 가면 가운데서 옮겨 주는 서버가 필요 없어요.

```mermaid
sequenceDiagram
    participant P as 내 프로그램
    participant A as 처음 적은 주소
    participant L as 파티션의 리더
    P->>A: 브로커와 리더를 알려 주세요
    A-->>P: 브로커 1은 localhost:9092, 파티션 0의 리더는 1
    P->>L: localhost:9092로 새로 연결
    Note over L: 닿지 않으면 여기서 멈춰요
```

### 일부러 깨 봐요: 포트를 9092로 맞추면 될까요?

"그러면 내 컴퓨터의 9092번에 이어 붙이면 되겠네요." 맞아요. 내 컴퓨터에서는 돼요. `localhost:9092`가 마침 닿으니까요. 그래서 흔한 튜토리얼은 `-p 9092:9092`를 써요.

하지만 이웃 컨테이너의 `localhost`는 여전히 자기 자신이에요. 거꾸로 `broker:9092`를 알려 주게 바꾸면 이웃은 되고, 내 컴퓨터는 `broker`라는 이름을 몰라서 안 돼요. **주소 하나로는 두 자리를 모두 만족시킬 수 없어요.**

`/etc/hosts`에 `127.0.0.1 broker`를 적는 방법도 많이 보여요. 그 컴퓨터 한 대에서만 통하고, 새 동료와 새 서버에서 똑같이 깨져요.

### 고치고 다시 재요: 오는 곳마다 문을 나눠요

![[kf-03-2_문을_둘로.svg]]

**설정: 문 둘과, 문마다 알려 줄 주소** (`docker/listeners.sh`의 일부)

```bash
KAFKA_LISTENERS=DOCKER://:9092,HOST://:19092,CONTROLLER://:9093
KAFKA_ADVERTISED_LISTENERS=DOCKER://broker:9092,HOST://127.0.0.1:19092
KAFKA_INTER_BROKER_LISTENER_NAME=DOCKER
KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=DOCKER:PLAINTEXT,HOST:PLAINTEXT,CONTROLLER:PLAINTEXT
```

| 조각 | 하는 일 | 바꿔야 할 값 |
|---|---|---|
| `DOCKER`, `HOST` | 내가 붙인 문의 이름 | 마음대로. 네 줄에서 같게만 쓰면 돼요 |
| `LISTENERS` | 실제로 여는 포트 | 겹치지 않는 포트 |
| `ADVERTISED_LISTENERS` | 그 문으로 온 손님에게 알려 줄 주소 | 손님이 **자기 자리에서** 부를 수 있는 주소 |
| `SECURITY_PROTOCOL_MAP` | 문마다 암호화와 로그인 방식 | 실서비스는 `PLAINTEXT`를 쓰지 않아요([[KF-12부_지연과_비용과_접근_권한과_복구#^kf-46\|46장]]) |

브로커는 손님이 **들어온 문**을 보고, 그 문에 적힌 주소를 돌려줘요.

**실행 결과: 문을 나눈 뒤 두 자리에서**

```text out=docker/listeners lines=13-19
[내 컴퓨터에서 127.0.0.1:19092로]
처음 적은 주소    127.0.0.1:19092
돌려받은 주소     127.0.0.1:19092 (브로커 1)
lab06-door 파티션 0의 리더  브로커 1
보냄: 파티션 0, 오프셋 0
[이웃 컨테이너에서 broker:9092로]
lab06-door
```

이제 두 자리 모두 돼요.

**남는 위험**: 다른 컴퓨터에서는 아직 못 붙어요. `127.0.0.1`은 그 컴퓨터 자신이거든요. 그 자리에서 닿는 주소로 문을 하나 더 내야 해요.

### 무엇을 고를까요

![[kf-03-3_어디서_막혔나.svg]]

접속이 안 될 때는 앞에서부터 하나씩 확인해요. **어디까지 성공했는지**를 알면 고칠 곳이 하나로 줄어요.

| 보이는 것 | 막힌 곳 | 확인할 것 |
|---|---|---|
| `Bootstrap broker … disconnected`, 이름을 못 찾음 | 처음 주소 | 오타, 이름 풀이, 포트, 방화벽 |
| `Connection to node 1 (낯선 주소)` | **두 번째 주소** | 브로커의 `advertised.listeners` |
| `Connection to node -1` | 처음 주소. 음수는 아직 이름을 모르는 브로커예요 | 처음 주소 |
| `LEADER_NOT_AVAILABLE`, 리더 없음 | 브로커는 닿음 | 토픽의 리더와 ISR([[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-41\|41장]]) |
| 연결됐다 바로 끊김을 되풀이 | 문의 방식 | 암호화하는 문에 평문으로 왔거나, 그 반대([[KF-12부_지연과_비용과_접근_권한과_복구#^kf-46\|46장]]) |

| 고치는 방법 | 좋은 점 | 대가 | 고를 때 |
|---|---|---|---|
| 문 하나, 모두가 닿는 이름 | 설정이 짧아요 | 모든 자리에서 같은 이름이 풀려야 해요 | 사내 DNS가 있는 서버들 |
| 오는 곳마다 문 나누기 | 자리마다 맞는 주소 | 문마다 보안과 감시를 챙겨야 해요 | 컨테이너, 클라우드의 안과 밖 |

### 스스로 확인하기

**핵심 세 문장**

1. 초기 접속 주소는 안내장을 받는 데만 쓰고, 일은 안내장에 적힌 주소와 해요.
2. 안내장의 주소는 브로커의 `advertised.listeners`가 정하니, 클라이언트 설정만 고쳐서는 안 풀려요.
3. 주소는 **프로그램이 실제로 도는 자리**에서 닿는지 확인해요.

**직접 바꿔 볼 과제**: `docker/listeners.sh`에서 `HOST://127.0.0.1:19092`를 `HOST://127.0.0.1:19093`으로 바꿔 돌려 보세요. 어느 줄까지 성공하나요? 고친 뒤에는 꼭 되돌려 두세요. [[KF_연습문제#^ex-03|연습문제 03]] · [[KF_연습문제_해설#^sol-03|해설 03]]

**면접 질문**: "로컬에서는 붙던 Kafka가 쿠버네티스에 올리니 안 붙습니다. 어떻게 진단하시겠습니까?" [[KF_면접_질문#^iv-03|면접 질문 03]]

- 꼬리 질문: 앞에 로드 밸런서 하나를 두고 그 주소만 알려 주면 안 되나요?

**다음 장으로 넘어갈 기준**: `Connection to node 1 (localhost…)`를 보고 어느 쪽 설정을 고칠지 말할 수 있으면 돼요. 이제 붙었으니, 브로커 안에 레코드가 어떤 모양으로 쌓이는지 열어 볼게요.

### 출처

- 초기 접속 주소의 뜻: [Kafka 4.2, Producer Configs](https://kafka.apache.org/42/configuration/producer-configs/)의 `bootstrap.servers`
- 알려 줄 주소와 문의 이름: [Kafka 4.2, Broker Configs](https://kafka.apache.org/42/configuration/broker-configs/)의 `listeners`, `advertised.listeners`, [Listener Configuration](https://kafka.apache.org/42/security/listener-configuration/)
- 리더에게 직접 보내는 까닭: [Kafka 4.2, Design](https://kafka.apache.org/42/design/design/)의 "Load balancing"
- 이미지의 기본값: `apache/kafka:4.2.2`의 `/opt/kafka/config/server.properties`를 직접 열어 봤어요
- 직접 실행: `docker/listeners`. **증거의 수준**: 한 컴퓨터의 도커 네트워크. 쿠버네티스와 클라우드의 로드 밸런서에서는 돌려 보지 않았어요. 확인한 날 2026-12-24.
