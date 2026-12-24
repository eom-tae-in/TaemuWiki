---
tags: [infra, spring]
---
# Kafka 버전별 설정표 ^set-top

**적지 않은 설정은 버전을 올릴 때 말없이 바뀔 수 있어요. 이 표는 Kafka 3.8.1과 4.2.2의 배포본에서 기본값을 직접 뽑아 나란히 놓은 거예요.**

```mermaid
flowchart LR
    A["우리가 적은 값"] --> D["실제로 쓰이는 값"]
    B["Spring이 정한 값"] --> D
    C["Kafka의 기본값<br/>버전마다 달라요"] --> D
```

그림의 위쪽이 이겨요. 우리가 적으면 그 값이고, 안 적으면 Spring이 정한 값, 그것도 없으면 그 버전의 Kafka 기본값이에요.

- **굵은 값은 두 버전이 다른 곳이에요.** 올리기 전에 이 줄부터 봐요.
- **기본값은 추천값이 아니에요.** 혼자 켜 볼 때 편한 값이 많아요. 복제본 1개가 그래요.
- **클라이언트와 브로커는 따로 올라가요.** 앱의 라이브러리를 올리면 앞의 두 표가, 브로커를 올리면 뒤의 표가 바뀌어요.

> [!note] "가장 새 버전"의 표가 아니에요
> 이 책은 4.2.2로 돌렸어요. 다른 버전이라면 아래 명령으로 여러분의 배포본에서 다시 뽑아요. 관리형 상품은 기본값을 저마다 바꿔 두니 그 상품의 문서가 먼저예요.

**명령: 우리 배포본의 기본값을 모두 뽑기**

```bash
java -cp "$KAFKA_HOME/libs/*" first/Defaults.java > 우리것.txt
diff 기록/first/Defaults-4.2.2.txt 우리것.txt
```

## 보내는 쪽 ^set-producer

<!-- 기본값: producer -->
| 설정과 뜻 | 3.8.1 | 4.2.2 | 장 |
|---|---|---|---|
| `acks`<br/>몇 곳에 적힌 뒤 답을 받나 | `all` | `all` | [[KF-3부_보내는_쪽의_성공_조건#^kf-09\|09장]] |
| `enable.idempotence`<br/>라이브러리가 다시 보낼 때 겹침과 순서를 지키기 | `true` | `true` | [[KF-3부_보내는_쪽의_성공_조건#^kf-11\|11장]] |
| `retries`<br/>다시 보내는 횟수. 끝내는 것은 아래의 전체 한도예요 | 거의 끝없이 | 거의 끝없이 | [[KF-3부_보내는_쪽의_성공_조건#^kf-11\|11장]] |
| `delivery.timeout.ms`<br/>`send`부터 성공이나 실패를 알기까지의 전체 한도 | 2분 | 2분 | [[KF-3부_보내는_쪽의_성공_조건#^kf-08\|08장]], [[KF-3부_보내는_쪽의_성공_조건#^kf-11\|11장]] |
| `request.timeout.ms`<br/>요청 한 번의 답을 기다리는 시간 | 30초 | 30초 | [[KF-3부_보내는_쪽의_성공_조건#^kf-11\|11장]] |
| `max.block.ms`<br/>안내장이나 빈자리를 기다리며 `send`가 멈추는 한도 | 1분 | 1분 | [[KF-3부_보내는_쪽의_성공_조건#^kf-08\|08장]], [[KF-3부_보내는_쪽의_성공_조건#^kf-10\|10장]] |
| `linger.ms`<br/>묶음을 채우려고 기다리는 시간 | `0` | **5ms** | [[KF-3부_보내는_쪽의_성공_조건#^kf-10\|10장]] |
| `batch.size`<br/>파티션마다 묶음 하나의 크기 | 16KB | 16KB | [[KF-3부_보내는_쪽의_성공_조건#^kf-10\|10장]] |
| `buffer.memory`<br/>아직 못 보낸 것을 담아 두는 자리 | 32MB | 32MB | [[KF-3부_보내는_쪽의_성공_조건#^kf-10\|10장]] |
| `compression.type`<br/>묶음을 줄이는 방법 | `none` | `none` | [[KF-3부_보내는_쪽의_성공_조건#^kf-10\|10장]] |
| `max.request.size`<br/>요청 하나의 가장 큰 크기 | 1MB | 1MB | [[KF-3부_보내는_쪽의_성공_조건#^kf-08\|08장]] |
| `max.in.flight.requests.per.connection`<br/>답을 안 받고 이어 보내는 요청 수 | 5 | 5 | [[KF-3부_보내는_쪽의_성공_조건#^kf-11\|11장]] |
| `transaction.timeout.ms`<br/>열린 트랜잭션을 브로커가 끊기까지 | 1분 | 1분 | [[KF-6부_한_번_처리했다는_말의_범위#^kf-22\|22장]] |
| `metadata.max.age.ms`<br/>안내장을 새로 받는 간격 | 5분 | 5분 | [[KF-1부_한_번_반납한_사건을_따라가다#^kf-03\|03장]] |
| `metadata.recovery.strategy`<br/>아는 브로커가 모두 안 보이면 처음 주소부터 다시 | `none` | **`rebootstrap`** | [[KF-1부_한_번_반납한_사건을_따라가다#^kf-03\|03장]] |

**4.0에서 `linger.ms`가 0에서 5로 바뀌었어요.** 묶음이 커져 얻는 것이 더 크다는 까닭이에요. 한 건씩 보내고 답을 기다리는 코드는 5ms가 더 걸릴 수 있어요([[KF-3부_보내는_쪽의_성공_조건#^kf-10|10장]]).

**멱등은 다른 설정 때문에 말없이 꺼질 수 있어요.** `enable.idempotence`를 직접 적지 않은 채 `acks=1`이나 `retries=0`을 적으면, 4.2.2에서도 INFO 로그 한 줄만 남기고 꺼져요. 4.0부터 달라진 것은 하나예요. `max.in.flight.requests.per.connection`이 5를 넘으면 이제 꺼지지 않고 **오류**가 나요([[KF-3부_보내는_쪽의_성공_조건#^kf-11|11장]]).

## 받는 쪽 ^set-consumer

<!-- 기본값: consumer -->
| 설정과 뜻 | 3.8.1 | 4.2.2 | 장 |
|---|---|---|---|
| `group.protocol`<br/>재할당을 정하는 방식 | `classic` | `classic` | [[KF-4부_누구에게_어떤_순서로_보일까#^kf-14\|14장]] |
| `auto.offset.reset`<br/>저장한 위치가 없을 때 시작할 곳 | `latest` | `latest` | [[KF-5부_읽은_위치와_끝낸_위치#^kf-17\|17장]] |
| `enable.auto.commit`<br/>읽은 위치를 알아서 저장하기 | `true` | `true` | [[KF-6부_한_번_처리했다는_말의_범위#^kf-20\|20장]], [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-29\|29장]] |
| `auto.commit.interval.ms`<br/>알아서 저장하는 간격 | 5초 | 5초 | [[KF-6부_한_번_처리했다는_말의_범위#^kf-20\|20장]] |
| `isolation.level`<br/>취소됐거나 안 끝난 트랜잭션을 거를지 | `read_uncommitted` | `read_uncommitted` | [[KF-6부_한_번_처리했다는_말의_범위#^kf-22\|22장]] |
| `max.poll.records`<br/>`poll` 한 번에 받는 가장 많은 건수 | 500 | 500 | [[KF-5부_읽은_위치와_끝낸_위치#^kf-16\|16장]] |
| `max.poll.interval.ms`<br/>`poll`과 `poll` 사이의 한도 | 5분 | 5분 | [[KF-5부_읽은_위치와_끝낸_위치#^kf-16\|16장]] |
| `session.timeout.ms`<br/>소식이 끊긴 소비자를 죽었다고 볼 때까지 | 45초 | 45초 | [[KF-4부_누구에게_어떤_순서로_보일까#^kf-14\|14장]] |
| `heartbeat.interval.ms`<br/>살아 있다고 알리는 간격 | 3초 | 3초 | [[KF-4부_누구에게_어떤_순서로_보일까#^kf-14\|14장]] |
| `partition.assignment.strategy`<br/>classic 그룹에서 나누는 방법 | `Range, CooperativeSticky` | `Range, CooperativeSticky` | [[KF-4부_누구에게_어떤_순서로_보일까#^kf-14\|14장]] |
| `group.instance.id`<br/>고정 이름. 잠깐 나갔다 와도 자리를 지켜 줘요 | 없음 | 없음 | [[KF-4부_누구에게_어떤_순서로_보일까#^kf-14\|14장]] |
| `fetch.min.bytes`<br/>브로커가 모아서 주는 가장 적은 양 | 1 | 1 | [[KF-5부_읽은_위치와_끝낸_위치#^kf-16\|16장]] |
| `fetch.max.wait.ms`<br/>그 양을 기다리는 한도 | 500ms | 500ms | [[KF-5부_읽은_위치와_끝낸_위치#^kf-16\|16장]] |
| `max.partition.fetch.bytes`<br/>한 번에 파티션 하나에서 받는 양 | 1MB | 1MB | [[KF-5부_읽은_위치와_끝낸_위치#^kf-16\|16장]] |
| `client.rack`<br/>내가 있는 방. 가까운 사본에서 읽을 때 | 빈 값 | 빈 값 | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-41\|41장]] |
| `allow.auto.create.topics`<br/>없는 토픽을 구독하면 만들기 | `true` | `true` | [[KF-1부_한_번_반납한_사건을_따라가다#^kf-03\|03장]] |

**가장 자주 사고를 내는 둘**은 `enable.auto.commit`과 `auto.offset.reset`이에요. 처음 켠 그룹이 지난 반납을 안 읽는 것은 `latest`가 기본값이기 때문이에요. Spring의 컨테이너는 `enable.auto.commit`을 적지 않으면 `false`로 바꿔요.

**`group.protocol`은 4.2.2에서도 `classic`이에요.** 새 방식은 브로커가 받아 줄 뿐, 앱이 `consumer`라고 적어야 써요. 그러면 `session.timeout.ms`, `heartbeat.interval.ms`, `partition.assignment.strategy`는 앱에 적을 수 없고 브로커의 설정으로 옮겨 가요([[KF-4부_누구에게_어떤_순서로_보일까#^kf-14|14장]]).

## 브로커와 컨트롤러 ^set-broker

<!-- 기본값: broker -->
| 설정과 뜻 | 3.8.1 | 4.2.2 | 장 |
|---|---|---|---|
| `process.roles`<br/>브로커인지 컨트롤러인지 | 빈 값 | **꼭 적어야 함** | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-40\|40장]] |
| `listeners`<br/>브로커가 여는 문 | `PLAINTEXT://:9092` | `PLAINTEXT://:9092` | [[KF-1부_한_번_반납한_사건을_따라가다#^kf-03\|03장]] |
| `auto.create.topics.enable`<br/>없는 토픽에 쓰거나 물으면 만들기 | `true` | `true` | [[KF-1부_한_번_반납한_사건을_따라가다#^kf-03\|03장]] |
| `num.partitions`<br/>저절로 만들 때의 파티션 수 | 1 | 1 | [[KF-4부_누구에게_어떤_순서로_보일까#^kf-13\|13장]] |
| `default.replication.factor`<br/>저절로 만들 때의 복제본 수 | 1 | 1 | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-41\|41장]] |
| `min.insync.replicas`<br/>`acks=all`이 성공하려면 따라와 있어야 할 복제본 수 | 1 | 1 | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-42\|42장]] |
| `unclean.leader.election.enable`<br/>뒤처진 복제본을 리더로 세울지 | `false` | `false` | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-42\|42장]] |
| `replica.lag.time.max.ms`<br/>이만큼 못 따라오면 ISR에서 빼기 | 30초 | 30초 | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-41\|41장]] |
| `broker.session.timeout.ms`<br/>소식이 끊긴 브로커를 죽었다고 볼 때까지 | 9초 | 9초 | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-40\|40장]], [[KF-13부_돌멩이_서비스_통합_프로젝트#^kf-50\|50장]] |
| `broker.heartbeat.interval.ms`<br/>브로커가 살아 있다고 알리는 간격 | 2초 | 2초 | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-40\|40장]] |
| `auto.leader.rebalance.enable`<br/>리더를 원래 자리로 돌려놓기 | `true` | `true` | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-43\|43장]] |
| `leader.imbalance.check.interval.seconds`<br/>그 검사를 하는 간격(초) | 300 | 300 | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-43\|43장]] |
| `controlled.shutdown.enable`<br/>끄기 전에 리더를 넘기기 | `true` | `true` | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-43\|43장]] |
| `num.recovery.threads.per.data.dir`<br/>켤 때 로그를 살피는 일꾼 | 1 | **2** | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-43\|43장]] |
| `offsets.retention.minutes`<br/>빈 그룹의 위치를 지키는 시간 | 7일 | 7일 | [[KF-2부_저장된_로그를_직접_읽다#^kf-06\|06장]] |
| `offsets.topic.replication.factor`<br/>위치를 저장하는 토픽의 복제본 수 | 3 | 3 | [[KF-5부_읽은_위치와_끝낸_위치#^kf-17\|17장]] |
| `transaction.state.log.min.isr`<br/>트랜잭션 기록 토픽의 최소 ISR | 2 | 2 | [[KF-6부_한_번_처리했다는_말의_범위#^kf-22\|22장]] |
| `transaction.max.timeout.ms`<br/>프로듀서가 부를 수 있는 트랜잭션 한도의 끝 | 15분 | 15분 | [[KF-6부_한_번_처리했다는_말의_범위#^kf-22\|22장]] |
| `group.initial.rebalance.delay.ms`<br/>새 그룹의 첫 재할당을 늦추기(classic) | 3초 | 3초 | [[KF-4부_누구에게_어떤_순서로_보일까#^kf-14\|14장]] |
| `group.coordinator.rebalance.protocols`<br/>브로커가 받아 주는 재할당 방식 | `classic` | **`classic, consumer, streams`** | [[KF-4부_누구에게_어떤_순서로_보일까#^kf-14\|14장]] |
| `group.consumer.session.timeout.ms`<br/>consumer 방식의 세션 한도. 브로커가 정해요 | 45초 | 45초 | [[KF-4부_누구에게_어떤_순서로_보일까#^kf-14\|14장]] |
| `group.share.record.lock.duration.ms`<br/>Share Group에서 한 건을 맡는 시간 | 없는 설정 | **30초** | [[KF-4부_누구에게_어떤_순서로_보일까#^kf-15\|15장]] |
| `connections.max.reauth.ms`<br/>다시 로그인하게 하는 간격 | `0` | `0` | [[KF-12부_지연과_비용과_접근_권한과_복구#^kf-46\|46장]] |
| `controller.quorum.auto.join.enable`<br/>새 컨트롤러가 스스로 투표자가 되기 | 없는 설정 | **`false`** | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-40\|40장]] |
| `inter.broker.protocol.version`<br/>브로커끼리 쓰는 판. 이제 `kafka-features.sh`가 맡아요 | `3.8-IV0` | **없는 설정** | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-43\|43장]] |
| `zookeeper.connect`<br/>ZooKeeper의 주소 | 없음 | **없는 설정** | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-40\|40장]] |

`min.insync.replicas` 1과 `default.replication.factor` 1은 **한 대로 켜 볼 때의 값**이에요. 운영에서는 토픽마다 3과 2를 적어요([[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-42|42장]]).

**새로 만든 4.1 이후 클러스터에서는** ELR(뒤처진 복제본 가운데 믿을 만한 것을 기억하는 기능)이 켜져 있어요. 그러면 브로커마다 적은 `min.insync.replicas`는 지워지고 클러스터 전체의 값 하나만 남아요([[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-42|42장]]).

## 토픽 ^set-topic

<!-- 기본값: topic -->
| 설정과 뜻 | 3.8.1 | 4.2.2 | 장 |
|---|---|---|---|
| `retention.ms`<br/>이만큼 지난 조각을 지워요 | 7일 | 7일 | [[KF-2부_저장된_로그를_직접_읽다#^kf-06\|06장]] |
| `retention.bytes`<br/>파티션이 이 크기를 넘으면 지워요 | `-1` | `-1` | [[KF-2부_저장된_로그를_직접_읽다#^kf-06\|06장]] |
| `segment.ms`<br/>이만큼 지나면 새 조각을 열어요 | 7일 | 7일 | [[KF-2부_저장된_로그를_직접_읽다#^kf-06\|06장]] |
| `segment.bytes`<br/>조각 하나의 크기 | 1GB | 1GB | [[KF-2부_저장된_로그를_직접_읽다#^kf-05\|05장]], [[KF-2부_저장된_로그를_직접_읽다#^kf-06\|06장]] |
| `cleanup.policy`<br/>지우기인가, 키마다 마지막만 남기기인가 | `delete` | `delete` | [[KF-2부_저장된_로그를_직접_읽다#^kf-07\|07장]] |
| `min.cleanable.dirty.ratio`<br/>정리를 시작할 옛것의 비율 | `0.5` | `0.5` | [[KF-2부_저장된_로그를_직접_읽다#^kf-07\|07장]] |
| `delete.retention.ms`<br/>지웠다는 표시를 남겨 두는 시간 | 1일 | 1일 | [[KF-2부_저장된_로그를_직접_읽다#^kf-07\|07장]] |
| `max.message.bytes`<br/>묶음 하나의 가장 큰 크기 | 1MB쯤 | 1MB쯤 | [[KF-9부_실패한_레코드를_다루다#^kf-33\|33장]] |
| `min.insync.replicas`<br/>이 토픽의 최소 ISR | 1 | 1 | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-42\|42장]] |
| `compression.type`<br/>브로커가 다시 압축할지 | `producer` | `producer` | [[KF-3부_보내는_쪽의_성공_조건#^kf-10\|10장]] |
| `message.timestamp.type`<br/>시각을 보낸 쪽이 적나, 브로커가 적나 | `CreateTime` | `CreateTime` | [[KF-1부_한_번_반납한_사건을_따라가다#^kf-02\|02장]] |
| `message.timestamp.after.max.ms`<br/>브로커의 시계보다 이만큼 앞선 시각은 거절 | 한도 없음 | **1시간** | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-37\|37장]] |
| `remote.storage.enable`<br/>오래된 조각을 다른 저장소로 옮기기 | `false` | `false` | [[KF-12부_지연과_비용과_접근_권한과_복구#^kf-45\|45장]] |

`retention.bytes`의 `-1`은 한도가 없다는 뜻이에요. `max.message.bytes`는 1,048,588바이트예요. 1MB에 묶음 앞에 붙는 번호와 길이 12바이트를 더한 값이에요.

**4.0부터 브로커의 시계보다 1시간 넘게 앞선 시각의 레코드는 거절돼요.** 시계가 틀린 기기가 있다면 올린 날부터 보내기가 실패할 수 있어요([[KF-10부_사건에서_상태와_통계를_만들다#^kf-37|37장]]).

## 흐름을 계산하는 쪽 ^set-streams

<!-- 기본값: streams -->
| 설정과 뜻 | 3.8.1 | 4.2.2 | 장 |
|---|---|---|---|
| `processing.guarantee`<br/>읽은 위치, 상태, 결과를 함께 확정할지 | `at_least_once` | `at_least_once` | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-38\|38장]] |
| `commit.interval.ms`<br/>상태와 위치를 저장하는 간격 | 30초 | 30초 | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-38\|38장]] |
| `num.stream.threads`<br/>한 앱의 일꾼 수 | 1 | 1 | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-36\|36장]] |
| `num.standby.replicas`<br/>미리 따라 적는 대기 사본 | `0` | `0` | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-38\|38장]] |
| `statestore.cache.max.bytes`<br/>중간 결과를 모아 내보내는 자리 | 10MB | 10MB | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-36\|36장]] |
| `state.dir`<br/>상태를 두는 폴더. 운영에서는 꼭 바꿔요 | `/tmp/kafka-streams` | `/tmp/kafka-streams` | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-38\|38장]] |
| `replication.factor`<br/>안에서 쓰는 토픽의 복제본 수 | `-1` | `-1` | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-38\|38장]] |
| `acceptable.recovery.lag`<br/>이만큼 뒤처진 곳에는 바로 맡겨도 된다 | 10,000 | 10,000 | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-38\|38장]] |
| `default.timestamp.extractor`<br/>레코드의 시각을 꺼내는 방법 | `FailOnInvalidTimestamp` | `FailOnInvalidTimestamp` | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-37\|37장]] |
| `max.task.idle.ms`<br/>다른 쪽 입력을 기다려 주는 시간 | `0` | `0` | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-37\|37장]] |
| `group.protocol`<br/>재할당을 정하는 방식 | 없는 설정 | **`classic`** | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-38\|38장]] |

`replication.factor`의 `-1`은 브로커의 `default.replication.factor`를 따른다는 뜻이에요. 브로커가 1이면 상태의 백업도 한 벌뿐이에요. `processing.guarantee`를 `exactly_once_v2`로 바꾸면 `commit.interval.ms`의 기본값이 30초에서 0.1초로 바뀌어요([[KF-10부_사건에서_상태와_통계를_만들다#^kf-38|38장]]).

## 옮기는 쪽 (Connect) ^set-connect

<!-- 기본값: connect -->
| 설정과 뜻 | 3.8.1 | 4.2.2 | 장 |
|---|---|---|---|
| `offset.flush.interval.ms`<br/>소스의 위치를 저장하는 간격 | 1분 | 1분 | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-39\|39장]] |
| `scheduled.rebalance.max.delay.ms`<br/>사라진 일꾼을 기다려 주는 시간 | 5분 | 5분 | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-39\|39장]] |
| `exactly.once.source.support`<br/>소스가 정확히 한 번 쓰게 하기 | `disabled` | `disabled` | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-39\|39장]] |
| `connector.client.config.override.policy`<br/>커넥터가 클라이언트 설정을 바꿔도 되나 | `All` | `All` | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-39\|39장]] |
| `session.timeout.ms`<br/>일꾼의 세션 한도 | 10초 | 10초 | [[KF-10부_사건에서_상태와_통계를_만들다#^kf-39\|39장]] |

`connector.client.config.override.policy`의 `All`은 커넥터가 자기 클라이언트 설정을 마음대로 바꿀 수 있다는 뜻이에요. 4.2에 허락한 것만 받는 `Allowlist`가 생겼고, 공식 문서는 5.0에서 그것을 기본값으로 삼겠다고 적었어요.

## Spring이 대신 정하는 값 ^set-spring

Spring Boot 4.1.3과 Spring Kafka 4.1.3의 소스에서 옮겼어요.

| 값 | 기본값 | 뜻 | 장 |
|---|---|---|---|
| `enable.auto.commit` | 적지 않으면 `false` | 위치 저장을 컨테이너가 맡아요 | [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-29\|29장]] |
| `spring.kafka.listener.ack-mode` | `BATCH` | 받은 묶음을 다 처리한 뒤 저장 | [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-29\|29장]] |
| `spring.kafka.listener.concurrency` | 1 | 소비자(스레드) 수 | [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-28\|28장]] |
| `syncCommits` | `true` | 저장했다는 답까지 기다리기 | [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-29\|29장]] |
| `DefaultErrorHandler`의 되풀이 | 쉬지 않고 9번 더, 모두 10번 | 그 뒤에는 **로그만 남기고 넘어가요** | [[KF-9부_실패한_레코드를_다루다#^kf-32\|32장]] |
| `shutdownTimeout` | 10초 | 끌 때 하던 일을 기다리는 시간 | [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-28\|28장]] |
| `spring.kafka.listener.immediate-stop` | `false` | 받아 둔 묶음을 마저 하고 꺼요 | [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-28\|28장]] |
| `spring.kafka.listener.missing-topics-fatal` | `false` | 토픽이 없어도 앱은 켜져요 | [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-28\|28장]] |
| `spring.kafka.admin.auto-create` | `true` | `NewTopic` 빈을 켤 때 만들기 | [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-28\|28장]] |
| `spring.kafka.admin.modify-topic-configs` | `false` | 이미 있는 토픽의 설정은 안 고쳐요 | [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-28\|28장]] |
| `spring.kafka.admin.fail-fast` | `false` | 브로커가 없어도 앱은 켜져요 | [[KF-8부_Java와_Spring에서_동작을_확인하다#^kf-28\|28장]] |
| `spring.kafka.listener.observation-enabled` | `false` | 추적은 켜야 나와요 | [[KF-13부_돌멩이_서비스_통합_프로젝트#^kf-49\|49장]] |

## 통합 프로젝트가 바꾼 값과 까닭 ^set-pebble

이 책의 통합 프로젝트에서 기본값과 다르게 적은 것들이에요. **까닭을 한 줄로 못 적으면 바꾸지 않는 것**이 원칙이에요.

| 어디 | 설정 | 기본값 | 우리 값 | 까닭 |
|---|---|---|---|---|
| 프로듀서 | `delivery.timeout.ms` | 2분 | 20초 | 릴레이는 실패해도 편지함에서 다시 보내요. 오래 붙들 까닭이 없어요 |
| 프로듀서 | `request.timeout.ms` | 30초 | 5초 | 죽은 브로커를 빨리 포기하고 새 리더에게 가요 |
| 프로듀서 | `max.block.ms` | 1분 | 5초 | 브로커가 모두 없을 때 스레드를 1분씩 붙들지 않아요 |
| 소비자 | `auto.offset.reset` | `latest` | `earliest` | 새 서비스가 지난 반납부터 읽어야 해요 |
| 소비자 | `max.poll.records` | 500 | 50 | 한 건이 느려져도 `poll` 사이의 한도를 안 넘어요 |
| 소비자 | `session.timeout.ms` | 45초 | 10초 | 죽은 서버의 일을 빨리 이어받아요. 대신 잠깐 멈칫해도 쫓겨날 수 있어요 |
| Spring | `ack-mode` | `BATCH` | `RECORD` | 한 건을 끝낼 때마다 저장해 다시 하는 양을 줄여요 |
| Spring | 실패의 되풀이 | 10번 뒤 넘김 | 3번 더 하고 격리, DB가 없으면 끝까지 | 로그만 남기고 넘어가면 점수가 빠져요 |
| 토픽 | 파티션, 복제본, 최소 ISR | 1, 1, 1 | 3, 3, 2 | 한 대가 죽어도 쓰고 읽어요 |
| `returns-dlt` | `retention.ms` | 7일 | 14일 | 사람이 볼 시간을 벌어요 |
| `bikes` | `cleanup.policy` | `delete` | `compact` | 자전거마다 마지막 상태만 있으면 돼요 |
| 브로커 | `auto.create.topics.enable` | `true` | `false` | 이름을 잘못 적으면 새 토픽이 생기지 않고 오류가 나요 |
| DB 연결 | `connection-timeout`(HikariCP) | 30초 | 3초 | 우리 DB가 없는 것을 빨리 알아채요 |

## 버전마다 바뀐 것 ^set-history

공식 업그레이드 문서에서 이 책과 닿는 것만 골랐어요.

| 버전 | 바뀐 것 | 우리에게 |
|---|---|---|
| 2.1 | 4.x와 말이 통하는 가장 낮은 버전 | 이보다 옛 앱과 브로커는 먼저 올려요 |
| 3.0 | `acks=all`과 멱등이 기본값. 3.0.0과 3.1.0에는 멱등이 안 켜지는 오류가 있었어요 | 그 전 앱은 `acks=1`일 수 있어요 |
| 3.3 | KRaft를 운영에 쓸 수 있게 됨 | 4.x로 가려면 여기부터예요 |
| 3.7 | 새 소비자 재할당(KIP-848)을 먼저 써 보기로 공개 | 3.8.1에서도 기본은 꺼져 있어요 |
| 3.7 | ISR이 최소보다 적으면 하이 워터마크를 올리지 않음 | `acks=1`로 쓴 레코드도 최소가 찰 때까지 안 읽혀요([[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-42\|42장]]) |
| 3.9 | 오래된 조각을 다른 저장소로 옮기기를 운영에 쓸 수 있게 됨. 컨트롤러 명단을 켠 채로 바꾸기 | ZooKeeper를 쓸 수 있는 마지막 갈래. 옮기고 나서 4.x로 |
| 4.0 | **ZooKeeper 제거.** 새 재할당 정식. 트랜잭션 방어 강화(KIP-890). 클라이언트는 자바 11, 브로커는 자바 17부터 | `linger.ms`, 앞선 시각의 한도, 로그 살피는 일꾼 수가 바뀌어요 |
| 4.1 | Share Group 미리보기. 새 클러스터에서 ELR이 기본으로 켜짐 | 브로커마다 적은 `min.insync.replicas`를 확인해요 |
| 4.2 | Share Group과 Streams의 새 재할당을 운영에 쓸 수 있게 됨. 도구의 옵션 이름 정리 | 스크립트의 옵션을 고쳐요. 옛 이름은 5.0에서 사라져요 |
| 4.2.1 | Share Group의 멈춤, 트랜잭션을 쓰는 클러스터를 차례로 올릴 때의 오류, Streams 그룹 옮기기의 오류를 고침 | 4.2.0에 머물지 않아요 |
| 4.2.2 | 정확히 한 번을 켠 Streams가 갑자기 죽은 뒤 상태를 비우지 않고 이어 쓰던 오류(KAFKA-20685), 다시 로그인에 실패한 소비자가 CPU를 계속 쓰던 오류(KAFKA-20253)를 고침 | 이 책의 기준이에요 |

## 3.8.1로 이 책을 따라 한다면 ^set-old

| 이 책의 명령(4.2.2) | 3.8.1에서는 |
|---|---|
| 콘솔 소비자의 `--formatter-property print.key=true` | `--property print.key=true` |
| 콘솔 프로듀서의 `--reader-property parse.key=true` | `--property parse.key=true` |
| 콘솔 도구의 `--command-config 파일` | `--consumer.config 파일`, `--producer.config 파일` |
| 콘솔 도구의 `--command-property 이름=값` | `--consumer-property`, `--producer-property` |
| `kafka-producer-perf-test.sh --bootstrap-server 주소` | `--producer-props bootstrap.servers=주소` |
| `kafka-acls.sh --bootstrap-controller 주소` | 없어요. 브로커의 주소로 해요 |

아직 없거나 꺼져 있어서 결과가 달라지는 실험도 있어요.

| 없는 것 | 어느 장이 달라지나 |
|---|---|
| Share Group | [[KF-4부_누구에게_어떤_순서로_보일까#^kf-15\|15장]]의 뒤 절반은 기록으로 읽어요 |
| 새 재할당은 있지만 꺼져 있음 | [[KF-4부_누구에게_어떤_순서로_보일까#^kf-14\|14장]]의 `consumer` 쪽 실험은 브로커에 `group.coordinator.rebalance.protocols=classic,consumer`를 적어야 하고, 그 버전에서는 운영용이 아니에요 |
| 트랜잭션의 새 방어(`transaction.version` 2) | [[KF-6부_한_번_처리했다는_말의_범위#^kf-22\|22장]]의 펜싱은 되지만, 멈췄다 늦게 온 쓰기를 막는 힘이 약해요 |
| ELR, 컨트롤러 명단을 켠 채로 바꾸기 | [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-40\|40장]]과 [[KF-11부_브로커와_컨트롤러가_고장_났을_때#^kf-42\|42장]]의 그 부분은 기록으로 읽어요 |

**자바 코드는 대부분 그대로 돼요.** 이 책의 자바 실험을 모두 3.8.1의 라이브러리로 컴파일해서 없는 이름을 모았어요. 실행까지 해 본 것은 아니에요.

**명령: 옛 라이브러리에 없는 이름 찾기**

```bash
./setup.sh upgrade                # 3.8.1 배포본
./java/with-old-client.sh
```

**실행 결과: 3.8.1에 없는 이름과 그것을 쓰는 실험**

```text out=java/with-old-client
자바 파일 199개 가운데 3.8.1로 컴파일되지 않는 것 14개
  CloseOptions              ch37/AfterRestart, ch46/CutOff, ch47/Failover, lab/Crew
  nextOffsets()             ch19/OutOfOrder, ch22/LagOne, ch23/DbInside, ch23/Transform
  ByteBufferAccessor        ch03/AskMetadata, lab/Proxy
  ConfigResource.Type.GROUP ch15/Share, ch38/NewProtocol
  groupState()              ch14/AssignAlone, lab/Crew
  AcknowledgeType           ch15/Share
  KafkaShareConsumer        ch15/Share
  deliveryCount()           ch15/Share
  listGroups()              ch38/NewProtocol
  memberEpoch()             ch14/WhoDecides
```

| 3.8.1에 없는 것 | 대신 |
|---|---|
| `records.nextOffsets()` | `poll` 뒤에 `consumer.position(파티션)`을 물어요 |
| `consumer.close(CloseOptions.…)` | `consumer.close(Duration)`. 시간만 정할 수 있고 "그룹에 남은 채 닫기"는 없어요 |
| `groupState()`, `listGroups()` | `state()`, `listConsumerGroups()` |
| `KafkaShareConsumer`와 그 주변 | 없어요 |
| `ByteBufferAccessor` | 실습용 중계기가 쓰는 Kafka의 안쪽 코드예요. 우리 앱에서는 쓸 일이 없어요 |

## 출처 ^set-sources

- 직접 실행: `first/Defaults.java`를 두 배포본(`kafka_2.13-3.8.1`, `kafka_2.13-4.2.2`)에서 돌린 기록. `도구/settings.py check`가 위 표의 값과 기록이 같은지 확인해요
- [Kafka 4.2, 업그레이드](https://kafka.apache.org/42/getting-started/upgrade/), [Kafka 4.0, 업그레이드](https://kafka.apache.org/40/getting-started/upgrade/), [Kafka 3.9, 업그레이드](https://kafka.apache.org/39/getting-started/upgrade/): 버전마다 바뀐 것
- [Kafka 4.2, 설정](https://kafka.apache.org/42/configuration/): 설정마다의 뜻
- [KIP-1147](https://cwiki.apache.org/confluence/x/DguWF): 도구의 옵션 이름 정리
- [Spring Kafka, 컨테이너 속성](https://docs.spring.io/spring-kafka/reference/kafka/container-props.html): 컨테이너의 기본값
- **증거의 수준**: 기본값은 배포본에서 뽑았고, 버전마다 바뀐 것은 공식 문서에서 옮겼어요. 관리형 상품의 기본값은 확인하지 않았어요
- 확인한 날: 2026-12-25
