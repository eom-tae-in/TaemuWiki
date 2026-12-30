---
id: "23-05"
title: "Kafka의 통신 구조"
part: "23 Redis, Kafka, Database 네트워크"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Kafka 4.4, JDK 25"
tags: [network]
aliases: [Kafka 네트워크, bootstrap.servers, 부트스트랩, advertised.listeners, listeners, Kafka 메타데이터, Kafka Metadata, KAFKA_ADVERTISED_LISTENERS, correlation id, 파티션 리더]
---

# 23-05. Kafka의 통신 구조

**Kafka 주소를 맞게 적었고 연결도 됐어요. 그런데 왜 `localhost`로 보내려다 실패했다고 할까요?**

> **한 문장 답**: 앱이 적은 주소는 주소록을 받는 데만 써요. 글은 Kafka가 알려 준 주소로 보내는데, 그 주소가 틀렸어요.

![[네트워크_23-05_대표.svg]]

**기억할 세 줄**

1. 앱에 적는 `bootstrap.servers`는 **처음 물어볼 곳이에요.** 전부 적지 않아도 돼요.
2. 그 뒤로는 Kafka가 **알려 준 주소로** 가요. 정하는 것은 `advertised.listeners`예요.
3. 글마다 갈 서버가 정해져 있어요. 그래서 **앞에 로드밸런서 하나만 두는 것으로는** 안 돼요.

## 0. 학습 정보

- **목표**
  - 앱이 Kafka에 이어지는 차례와 연결 수를 설명해요.
  - 도커, 쿠버네티스, 밖에서 들어오는 앱에 맞게 주소를 알려요.
  - 오류 글 하나로 어느 단계에서 막혔는지 가려요.
- **선행 지식**: [[21-07_메시지_큐_기반_통신|21-07 메시지 큐 기반 통신]], [[23-01_Redis의_통신_구조|23-01 Redis의 통신 구조]]
- **난이도**: 보통
- **관련 장**: [[19-09_다중_서버의_WebSocket|19-09 다중 서버의 WebSocket]], [[20-03_L4와_L7_로드밸런서|20-03 L4와 L7 로드밸런서]], [[22-04_서비스_디스커버리|22-04 서비스 디스커버리]], [[23-03_Redis_복제와_Sentinel과_Cluster|23-03 Redis 복제와 Sentinel과 Cluster]], [[23-06_Kafka_Producer의_전송|23-06 Kafka Producer의 전송]], [[23-07_Kafka_Consumer와_리밸런싱|23-07 Kafka Consumer와 리밸런싱]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 부트스트랩과 메타데이터 | 3 | 5 | 5 | 4 | 5 |
| 알려 주는 주소 | 3 | 5 | 5 | 4 | 5 |
| 연결과 요청 | 4 | 3 | 4 | 3 | 3 |

## 1. 한 문장 정의

- **부트스트랩(Bootstrap)은** 앱이 Kafka 서버 하나에 처음 이어져 나머지 서버의 주소를 알아내는 일이에요.
- **메타데이터(Metadata)는** 어떤 서버들이 있고 파티션마다 누가 맡았는지 적힌 주소록이에요.
- **`advertised.listeners`는** Kafka 서버가 "저에게 오려면 이 주소로 오세요"라고 알려 주는 설정이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 안내 데스크와 담당 창구
> 구청에 가면 안내 데스크에 먼저 물어요. "여권은 2번 창구, 세금은 3번 창구"가 적힌 종이를 받아요. 그다음부터는 데스크를 거치지 않고 창구로 바로 가요.
>
> 종이에 창구의 주소가 "제 자리"라고 적혀 있으면 어떨까요? 쓴 사람에게는 맞는 말이지만, 받은 사람은 자기 자리로 가요. `localhost`가 그런 말이에요.

**비유와 다른 점**: 창구 담당은 바뀔 수 있어요. 앱은 종이를 5분마다 새로 받고, 엉뚱한 창구라는 답을 들으면 **바로** 새로 받아요.

## 3. 등장 배경

웹 서버는 어느 것에 물어도 같은 답을 줘요. 그래서 로드밸런서가 아무 데나 보내도 돼요. Kafka는 달라요. 토픽을 파티션으로 나눠 여러 서버가 맡고, 파티션마다 **쓰고 읽는 일을 하는 서버(리더)가 하나예요.**

가운데 중계 서버를 두면 모든 글이 거기를 지나가야 해요. Kafka는 앱이 주소록을 들고 직접 찾아가게 했어요. Redis Cluster와 같은 선택이에요([[23-03_Redis_복제와_Sentinel과_Cluster|23-03 Redis 복제와 Sentinel과 Cluster]]).

## 4. 핵심 개념

### 4.1 적은 주소는 하나여도 연결은 여러 개예요

`kafka1:9092`만 적고 연결을 세어 봤어요. 조각(파티션)이 셋, 서버도 셋이에요.

| 때 | kafka1 | kafka2 | kafka3 | 모두 |
|---|--:|--:|--:|--:|
| 만든 직후 | 1 | 0 | 0 | 1 |
| 주소록을 받은 뒤 | 2 | 0 | 0 | 2 |
| 조각 1에 보낸 뒤 | 2 | 1 | 0 | 3 |
| 조각 2에 보낸 뒤 | 2 | 1 | 1 | 4 |

kafka1만 둘인 까닭은 **주소록을 받을 때의 연결과 글을 보내는 연결이 따로**라서예요. 앱은 "처음 적어 준 주소"와 "주소록의 1번 서버"가 같은 곳인지 몰라요.

읽는 앱(Consumer)은 5개였어요. 그룹을 돌보는 서버와 하는 이야기도 따로 이어요([[23-07_Kafka_Consumer와_리밸런싱|23-07 Kafka Consumer와 리밸런싱]]).

**계산(Kafka 쪽 연결 수)**: 앱 40대가 저마다 보내는 것 하나, 읽는 것 하나를 가지고 서버가 6대라면 이만큼이에요. 실험에서 본 대로 더하면요.

```text
보내기  40 × (6 + 1)     = 280
읽기    40 × (6 + 1 + 1) = 320
합                         600개 (서버 하나에 100개쯤)
```

보내는 객체(`KafkaProducer`)를 요청마다 새로 만들면 이 수가 요청 수만큼 곱해져요. **앱에 하나만** 두고 여러 스레드가 함께 써요.

### 4.2 알려 준 주소로 못 가면 끝이에요

![[네트워크_23-05_광고.svg]]

바깥에서 오는 문(9094)이 `localhost:9094`라고 알리게 했어요. 앱은 주소록까지 잘 받아요.

```text
bikes-0  리더 1번 = localhost:9094
bikes-1  리더 2번 = localhost:9094
bikes-2  리더 3번 = localhost:9094
```

글을 보내니 **120초를 기다린 뒤에** 실패했어요. "연결은 되는데 안 보내져요"의 대부분이 이 모양이에요.

**정확히 말하면** 주소에는 두 가지 설정이 있어요.

| 설정 | 뜻 | 누가 보나 |
|---|---|---|
| `listeners` | 내 컴퓨터의 어느 주소와 포트에서 기다릴까 | 커널 |
| `advertised.listeners` | 남에게 어느 주소를 알려 줄까 | 앱과 **다른 Kafka 서버** |

`advertised.listeners`를 안 적으면 `listeners`의 값을 알려요. `0.0.0.0`은 "모든 주소에서 기다리기"라는 뜻이라 알려 줄 수 없어요.

### 4.3 문을 여러 개 열면 문마다 다른 주소를 알려요

도커 안의 앱은 `kafka1`이라는 이름을 알지만, 노트북에서 돌리는 앱은 몰라요. 한 주소로는 둘 다 만족할 수 없어요. 그래서 문을 나눠요.

| 들어온 문 | 받는 주소록 | 누가 쓰나 |
|---|---|---|
| `kafka1:9092` | `kafka1:9092`, `kafka2:9092`, `kafka3:9092` | 같은 네트워크의 앱, 서버끼리 |
| `10.0.20.51:9094` | 그 문에 정해 둔 바깥 주소 | 밖에서 오는 앱 |

**들어온 문에 맞는 주소록을** 줘요. 그래서 문은 "보안이 다른 곳"과 "주소가 다르게 보이는 곳"마다 하나씩 둬요.

### 4.4 오류 글로 어느 단계인지 알 수 있어요

같은 코드로 일부러 틀려 봤어요.

| 틀린 것 | 실패까지 | 오류 글 |
|---|--:|---|
| 이름이 없음 | 0.4초 | `No resolvable bootstrap urls given in bootstrap.servers` |
| 문이 닫힘 | 60초 | `Topic bikes not present in metadata after 60000 ms.` |
| 알려 준 주소가 틀림 | 120초 | `Expiring 1 record(s) for bikes-0:120001 ms has passed since batch creation` |

"토픽이 없다"는 글이 나와도 **토픽이 아니라 주소록을 못 받은 것일 수** 있어요. 함께 찍힌 경고를 봐요. 서버 번호가 `node -1`이면 적은 주소로도 못 간 것이고, `node 1`처럼 양수면 알려 준 주소로 못 간 것이에요.

여럿을 적으면 하나가 틀려도 돼요. `kafka9:9092,kafka2:9092`로 적으니 경고 한 줄 뒤에 0.6초 만에 보내졌어요. 두세 개를 적어요.

### 4.5 요청에는 번호가 있어요

![[네트워크_23-05_글자.svg]]

Kafka 서버에게 "어떤 부탁을 들어줄 수 있어요?"를 직접 바이트로 보냈어요. 손님의 이름은 `app`이고, 그림에는 앞의 두 글자까지 보여요.

```text
보냄  00 12 00 00 00 00 00 07 00 03 61 70 70  (앞에 길이 13)
받음  00 00 00 07 00 00 00 00 00 4d …         (앞에 길이 472)
```

답도 **번호 7로** 시작해요. 이 번호로 어느 부탁의 답인지 짝을 맞춰요. 글자가 아니라 정해진 자리의 숫자라서 눈으로 읽기는 어렵고 빨리 읽혀요.

**정확히 말하면** 번호가 있어도 순서를 바꿔 답하지는 않아요. 서버는 한 연결의 부탁을 하나씩 차례로 처리하고 차례로 답해요. 앱은 답을 기다리지 않고 다음 부탁을 이어 보낼 수 있어요(기본 5개까지, [[23-06_Kafka_Producer의_전송|23-06 Kafka Producer의 전송]]).

## 5. 내부 구조

| 앱이 가진 것 | 하는 일 | 기본값 |
|---|---|---|
| `bootstrap.servers` | 처음 물어볼 곳 | 없음(꼭 적어요) |
| `metadata.max.age.ms` | 주소록을 새로 받는 간격 | 5분 |
| `connections.max.idle.ms` | 안 쓰는 연결을 닫는 시간 | 앱 9분, 서버 10분 |
| `metadata.recovery.strategy` | 아는 서버가 모두 안 될 때 | `rebootstrap`(적은 주소로 다시) |
| `client.dns.lookup` | 이름 하나에 주소가 여럿이면 | 되는 것이 나올 때까지 차례로 |

앱이 먼저 닫도록 9분과 10분으로 정했어요. 그 사이에 있는 방화벽이나 로드밸런서가 더 일찍 잊으면 조용히 죽은 연결이 생겨요([[09-15_TCP_Keepalive|09-15 TCP Keepalive]], [[23-04_Redis_장애와_캐시_계층|23-04 Redis 장애와 캐시 계층]]).

> [!note]- 더 깊이: 옛 주소에 다른 서버가 앉아 있으면
> 쿠버네티스에서는 서버를 바꾸는 동안 어떤 주소에 다른 Kafka 서버가 앉을 수 있어요. 앱은 이어졌으니 맞는 줄 알아요.
>
> Kafka 4.4부터는 앱이 "저는 이 클러스터의 2번 서버를 찾아왔어요"라고 함께 말해요. 서버가 자기가 아니면 "다시 처음부터 물어보세요"(`REBOOTSTRAP_REQUIRED`)라고 답해요. 이 장에서는 돌려 보지 않았어요.

## 6. 내부 동작 원리

앱이 켜져서 첫 글을 보내기까지예요.

1. `bootstrap.servers`의 이름을 DNS로 찾아 그중 하나에 TCP로 이어요.
2. 서로 아는 부탁의 판을 맞춰요(`ApiVersions`).
3. `bikes` 토픽의 주소록을 달라고 해요(`Metadata`).
4. 글의 키로 조각을 정하고, 주소록에서 그 조각의 리더를 찾아요.
5. 리더의 주소로 **새로 이어서** 글을 보내요(`Produce`).
6. 리더가 바뀌었으면 "저는 이제 아니에요"(`NOT_LEADER_OR_FOLLOWER`)를 받아요. 주소록을 새로 받아 다시 보내요.

## 7. 시각화

```mermaid
sequenceDiagram
    participant A as 앱
    participant K1 as kafka1(적어 둔 곳)
    participant K2 as kafka2(조각 1의 리더)
    A->>K1: 이어요. bikes의 주소록 주세요
    K1-->>A: 1번 kafka1, 2번 kafka2, 3번 kafka3<br>조각 1의 리더는 2번
    A->>K2: 새로 이어요. 조각 1에 글 하나
    K2-->>A: 0번째로 적었어요
    Note over A,K1: 5분마다, 또는 리더가 바뀌면 주소록을 새로
```

## 8. 실제 데이터 예시

알려 준 주소가 틀렸을 때 앱의 로그예요. 되풀이되는 줄은 한 번만 남기고, 긴 줄은 줄였어요.

```text
WARN Connection to node 1 (localhost/127.0.0.1:9094) could not be established.
WARN Connection to node 2 (localhost/127.0.0.1:9094) could not be established.
120.5초  실패: TimeoutException: Expiring 1 record(s) for bikes-0:120001 ms …
```

적어 둔 주소로도 못 갔을 때예요.

```text
WARN Connection to node -1 (/10.0.20.51:9099) could not be established.
WARN Bootstrap broker 10.0.20.51:9099 (id: -1 …) disconnected
 60.0초  실패: TimeoutException:
         Topic bikes not present in metadata after 60000 ms.
```

## 9. 실제 코드 및 설정 예시

**설정: Kafka 서버. 안쪽 문과 바깥 문을 나눠요.** `kafka1`과 `kafka1.example.com`을 자기 이름으로 바꿔요. 이름이 다른 서버 셋이라면 바깥 이름도 셋이 필요해요.

```text
listeners=INSIDE://0.0.0.0:9092,OUTSIDE://0.0.0.0:9094
advertised.listeners=INSIDE://kafka1:9092,OUTSIDE://kafka1.example.com:9094
listener.security.protocol.map=INSIDE:PLAINTEXT,OUTSIDE:SASL_SSL
inter.broker.listener.name=INSIDE
```

바깥 문은 암호화와 로그인(`SASL_SSL`)을 꼭 켜요. 인증서와 계정 설정은 여기서 뺐고, 이 설정 그대로 돌려 보지는 않았어요. 실습은 같은 모양을 암호화 없이 써요.

**설정: 노트북에서 도커로 한 대만.** 앱도 노트북에서 돌리면 `localhost`가 맞는 주소예요.

```yaml
services:
  kafka:
    image: apache/kafka:4.4.0
    ports: ["9094:9094"]                         # 노트북의 앱이 들어오는 문
    environment:
      KAFKA_NODE_ID: 1
      KAFKA_PROCESS_ROLES: broker,controller
      KAFKA_LISTENERS: IN://:9092,OUT://:9094,CTL://:9093
      KAFKA_ADVERTISED_LISTENERS: IN://kafka:9092,OUT://localhost:9094
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: >-
        IN:PLAINTEXT,OUT:PLAINTEXT,CTL:PLAINTEXT
      KAFKA_INTER_BROKER_LISTENER_NAME: IN
      KAFKA_CONTROLLER_LISTENER_NAMES: CTL
      KAFKA_CONTROLLER_QUORUM_VOTERS: 1@kafka:9093
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1  # 한 대뿐이라 복제도 하나
```

**설정: 스프링 부트의 앱.** 서버를 두세 대 적고, 기다리는 시간을 줄여요. 기본값은 첫 연결 60초, 보내기 120초라서 화면이 그만큼 멈춰요.

```yaml
spring.kafka:
  bootstrap-servers: kafka1:9092,kafka2:9092
  producer.properties:
    max.block.ms: 3000            # 주소록과 빈자리를 기다리는 시간
    delivery.timeout.ms: 30000    # 글 하나를 포기할 때까지
    request.timeout.ms: 10000     # 부탁 한 번의 답을 기다리는 시간
```

## 10. 장점과 단점

| | 좋은 점 | 나쁜 점 |
|---|---|---|
| 주소록을 앱이 들고 감 | 가운데 병목이 없어요 | 앱이 **모든 서버에** 닿아야 해요 |
| 서버가 주소를 알려 줌 | 서버를 늘려도 앱 설정이 그대로예요 | 네트워크마다 문을 나눠야 해요 |
| 연결을 오래 씀 | 여는 값이 안 들어요 | 조용히 죽은 연결을 조심해야 해요 |

## 11. 관련 기술과 비교

| | Kafka | Redis Cluster | HTTP API |
|---|---|---|---|
| 처음 적는 주소 | 몇 대 | 몇 대 | 로드밸런서 하나 |
| 나머지를 아는 법 | 주소록(`Metadata`) | 칸의 지도(`CLUSTER SLOTS`) | 몰라도 됨 |
| 틀린 서버에 물으면 | 오류를 받고 주소록을 새로 | `MOVED`와 맞는 주소 | 아무 데나 돼요 |
| 로드밸런서 | 처음 물을 때만 | 처음 물을 때만 | 늘 |

로드밸런서 뒤에 꼭 두어야 하면 서버마다 포트나 이름을 따로 주고, 그 주소를 알려 줘요.

## 12. 실제 서비스 적용 사례

- **쿠버네티스 안에서만 쓰기**: Pod마다 이름이 있는 Headless Service를 두고 그 이름을 알려요.
- **다른 VPC에서 쓰기**: 두 네트워크를 이어 같은 이름이 같은 주소로 풀리게 해요. 안 되면 문을 하나 더 열어요.
- **관리형 Kafka**: 문이 로그인 방법마다 나뉘어 있어요. 포트마다 다른 주소록을 줘요.
- **개발용 도커**: 앱이 도커 안이면 `kafka:9092`, 노트북이면 `localhost:9094`예요.

## 13. 장애 상황과 해결 방법

### 13.1 연결 확인은 되는데 글이 안 보내져요

**상황**: `nc -zv 10.0.20.51 9094`는 되는데 앱은 2분 뒤에 `TimeoutException`이 나요.

**원인**: 알려 준 주소로 앱이 못 가요.

**확인**: 앱의 경고에서 `node 1 (…)`의 괄호 안을 봐요. 앱이 실제로 가려던 주소예요.

**임시 해결**: 앱의 `/etc/hosts`에 그 이름을 적어요. **근본 해결**: 앱의 자리에 맞는 문과 `advertised.listeners`를 만들어요. **재발 방지**: 배포 전에 **앱이 있는 곳에서** 글 하나를 보내 봐요.

### 13.2 서버를 새로 들인 뒤 어떤 글만 실패해요

**상황**: 글의 3분의 1쯤만 실패하고 나머지는 멀쩡해요.

**원인**: 방화벽이 새 서버를 안 열어 줬어요. 그 서버가 맡은 조각만 막혀요.

**확인**: 실패한 글의 파티션 번호를 모아 리더를 찾아요. 한 서버로 모이면 이것이에요.

**임시 해결**: 그 서버의 리더 역할을 다른 서버로 옮겨요. **근본 해결**: 방화벽을 서버 하나가 아니라 대역으로 열어요. **재발 방지**: 서버를 늘리는 절차에 "모든 앱의 자리에서 연결 확인"을 넣어요.

### 13.3 Kafka의 연결 수가 몇만 개예요

**상황**: 앱은 40대인데 서버의 연결이 계속 늘어요.

**원인**: 요청마다 `KafkaProducer`를 새로 만들어요.

**확인**: 서버의 `connection-creation-rate` 지표와 앱의 코드를 봐요. 앱 로그에 설정 값 목록이 되풀이해서 찍혀요.

**임시 해결**: 앱을 다시 켜요. **근본 해결**: 앱에 하나만 두고 함께 써요. 스프링의 `KafkaTemplate`은 그렇게 해요. **재발 방지**: 연결을 새로 여는 속도에 경보를 걸어요.

## 14. 자주 하는 오해

- **"`bootstrap.servers`에 모든 서버를 적어야 해요."** 두세 대면 돼요. 나머지는 주소록으로 알아요.
- **"연결이 됐으니 주소는 맞아요."** 처음 주소만 맞은 것이에요.
- **"`listeners`를 `0.0.0.0`으로 했으니 어디서든 와요."** 기다리는 자리일 뿐이에요. 알려 주는 주소가 따로예요.
- **"앞에 로드밸런서를 두면 골고루 나눠져요."** 글마다 갈 서버가 정해져 있어서 나눌 수 없어요.
- **"토픽이 없다는 오류니까 토픽을 만들면 돼요."** 주소록을 못 받았을 때도 같은 글이 나와요.

## 15. 실습

**환경**: [[23-01_Redis의_통신_구조|23-01 Redis의 통신 구조]]의 실습망에 Kafka 세 대를 10.0.20.51부터 켜요. 저마다 메모리를 700MB쯤 써요. `outside 주소`는 바깥 문(9094)을 하나 더 열고 그 주소를 알리게 해요.

**준비: 프로그램을 만들고 Kafka 세 대를 켜요.**

```bash
cd _examples/23-05/kk
docker run --rm -v "$PWD:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
cd ../../23-01 && . ./lib.sh && . ../23-05/more.sh && up 1
brokers; topic bikes 3 3
```

**연결 세기: 주소 하나만 적어도 서버마다 이어요.**

```bash
kk Meet conns kafka1:9092
```

**바이트 보기: 보낸 번호 7이 답의 맨 앞에 있어요.**

```bash
kk Meet bytes 10.0.20.51:9092
```

**문마다 다른 주소록: 안쪽 문은 이름을, 바깥 문은 `localhost`를 알려요.**

```bash
outside localhost:9094
kk Meet map kafka1:9092; kk Meet map 10.0.20.51:9094
```

**틀린 주소로 보내기: 0.4초, 60초, 120초 뒤에 실패해요.** `once`는 되풀이되는 줄을 한 번만 보여 줘요.

```bash
kk Meet send kafka9:9092 | once
kk Meet send 10.0.20.51:9099 | once &
kk Meet send 10.0.20.51:9094 | once; wait
```

**고치기: 앱이 갈 수 있는 주소를 알리면 돼요.** `?`는 서버 번호로 바뀌어요.

```bash
outside '10.0.20.5?:9094'
kk Meet map 10.0.20.51:9094; kk Meet send 10.0.20.51:9094
```

**정리**: `down`

## 16. 핵심 요약

- 적은 주소로 주소록을 받고, 글은 주소록의 주소로 보내요.
- 앱은 맡은 서버 모두에 직접 이어져야 해요.
- 문마다 다른 주소를 알릴 수 있어요. 앱의 자리마다 문을 나눠요.
- 경고의 `node -1`은 적은 주소, 양수는 알려 준 주소에서 막힌 것이에요.
- 실무에서 특히: 연결 확인은 서버가 아니라 앱이 있는 곳에서 해요.
- 면접에서 특히: Kafka 앞에 L4 로드밸런서만 두면 왜 안 되는지 설명해요.
- 장애 분석에서 특히: 실패까지 걸린 시간이 60초인지 120초인지 봐요.

## 17. 이해도 검증

1. **(객관식)** 앱이 글을 보낼 때 쓰는 주소를 정하는 것은?
   ① `bootstrap.servers` ② `listeners` ③ `advertised.listeners` ④ `client.id`
2. **(단답형)** 파티션마다 쓰기를 맡는 서버를 무엇이라고 하나요?
3. **(단답형)** 경고에 `node -1`이라고 나오면 어느 주소에서 막힌 것인가요?
4. **(계산)** 앱 50대가 보내기만 하고 Kafka 서버는 4대예요. 연결은 모두 몇 개쯤인가요?
5. **(계산)** 서버 5대 가운데 1대가 막혔고 조각 20개의 리더가 고르게 나뉘어 있어요. 글의 몇 %가 실패하나요?
6. **(서술형)** Kafka 서버 셋 앞에 L4 로드밸런서 하나를 두고 그 주소만 알리면 왜 안 되나요?
7. **(동작 원리)** 리더가 다른 서버로 옮겨 갔을 때 앱은 어떻게 아나요?
8. **(장애 분석)** 노트북의 앱이 도커의 Kafka에 `UnknownHostException: kafka`로 실패해요. 무엇을 고치나요?
9. **(설계)** 쿠버네티스 안의 앱, 다른 VPC의 배치, 협력 회사의 앱이 같은 Kafka를 써요. 문을 어떻게 나눌까요?

> [!success]- 정답과 해설
> 1. **보낼 때 쓰는 주소**: `advertised.listeners`예요.
> 2. **쓰기를 맡는 서버**: 리더(Leader)예요.
> 3. **`node -1`**: `bootstrap.servers`에 적은 주소예요.
> 4. **연결 수**: 50 × (4 + 1) = 250개쯤이에요.
> 5. **실패하는 글**: 5대 중 1대가 맡은 조각은 4개, 20%예요. 글이 조각에 고르게 갈 때의 값이에요.
> 6. **로드밸런서 하나**: 조각 1의 글은 2번 서버로 가야 하는데 로드밸런서는 아무 데나 보내요. 셋 중 둘은 리더가 아니라는 오류를 받아요.
> 7. **리더가 옮겨 갔을 때**: 옛 리더가 `NOT_LEADER_OR_FOLLOWER`로 답하면 주소록을 새로 받아요. 연결이 끊겨도 새로 받아요. 아무 일이 없어도 5분마다 받아요.
> 8. **`kafka`를 못 찾음**: 도커 안에서만 통하는 이름을 알려 줬어요. 노트북용 문을 하나 더 열어 `localhost:9094`를 알리고, 앱은 그 문으로 들어가요.
> 9. **문 나누기**: 쿠버네티스 안은 Pod 이름을 알리는 안쪽 문, 다른 VPC는 사설 DNS 이름을 알리는 문, 협력 회사는 공개 이름과 `SASL_SSL`을 쓰는 문이에요. 협력 회사에는 토픽마다 권한을 정해요.

## 18. 예상 기술 면접 질문

**Q1. bootstrap.servers와 advertised.listeners의 차이는요?**

- 답변: bootstrap.servers는 클라이언트가 처음 메타데이터를 얻으려고 접속하는 주소 목록이에요. 메타데이터에는 각 브로커의 advertised.listeners 주소가 들어 있고, 클라이언트는 그 주소로 파티션 리더에 직접 연결해 produce와 fetch를 해요. 그래서 부트스트랩이 성공해도 advertised 주소가 클라이언트에서 닿지 않으면 실패해요.
- 꼬리 질문: 사내망과 외부에서 함께 쓰려면요? (리스너를 나눠 각각 다른 주소를 광고해요. 클라이언트는 접속한 리스너의 주소를 받아요.)

**Q2. Kafka 클라이언트는 연결을 몇 개 맺나요?**

- 답변: 클라이언트 인스턴스마다 필요한 브로커에 하나씩이에요. 부트스트랩 연결이 하나 더 있고, 컨슈머는 그룹 코디네이터와의 연결이 따로 있어요. 한 연결에서 요청을 이어 보내므로 풀이 필요 없어요. KafkaProducer는 스레드 안전해서 앱에 하나만 둬요.
- 꼬리 질문: 연결이 너무 많으면 무엇을 보나요? (프로듀서를 요청마다 만드는지, 파티션과 컨슈머 수가 지나친지 봐요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 연결 수, 주소록, 실패까지의 시간, 요청의 바이트는 직접 봤어요. `SASL_SSL` 설정과 스프링 설정, 잘못 찾아간 연결의 확인(KIP-1242)은 돌려 보지 않았어요.

- [Kafka 4.4: Protocol](https://raw.githubusercontent.com/apache/kafka/4.4.0/docs/design/protocol.md): 부트스트랩, 서버마다 연결 하나, 차례대로 처리
- [Kafka 4.4: SocketServerConfigs](https://raw.githubusercontent.com/apache/kafka/4.4.0/server/src/main/java/org/apache/kafka/network/SocketServerConfigs.java): `listeners`와 `advertised.listeners`의 설명, 10분
- [Kafka 4.4: CommonClientConfigs](https://raw.githubusercontent.com/apache/kafka/4.4.0/clients/src/main/java/org/apache/kafka/clients/CommonClientConfigs.java): `bootstrap.servers`, `metadata.recovery.strategy`
- [Kafka 4.4: Upgrading](https://kafka.apache.org/44/getting-started/upgrade/): 4.4에서 바뀐 것
- [KIP-1242](https://cwiki.apache.org/confluence/display/KAFKA/KIP-1242:+Detection+and+handling+of+misrouted+connections): 잘못 찾아간 연결을 알아채기
