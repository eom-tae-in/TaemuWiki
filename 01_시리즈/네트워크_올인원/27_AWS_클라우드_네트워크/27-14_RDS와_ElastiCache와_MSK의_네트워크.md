---
id: "27-14"
title: "RDS와 ElastiCache와 MSK의 네트워크"
part: "27 AWS 클라우드 네트워크"
status: 초안
verified: 2026-12-25
lab: "작은 AWS(moto 5.2.7, AWS CLI 1.46), Ubuntu 24.04의 네트워크 공간"
tags: [network]
aliases: [RDS 엔드포인트, RDS 장애 조치, Multi-AZ failover, RDS Proxy, DB 서브넷 그룹, DB subnet group, ElastiCache primary endpoint, reader endpoint, MSK bootstrap brokers, Publicly accessible]
---

# 27-14. RDS와 ElastiCache와 MSK의 네트워크

**DB 서버가 죽고 6초 만에 새 서버가 섰어요. 그런데 왜 어떤 앱은 28초 동안 못 썼을까요?**

> **한 문장 답**: AWS는 **이름의 주소만** 새 서버로 바꿔 줘요. 옛 연결을 버리고 이름을 다시 묻는 일은 **앱의 몫**이기 때문이에요.

![[네트워크_27-14_대표.svg]]

**기억할 세 줄**

1. 주소를 적지 말고 AWS가 준 **이름**으로 접속해요. 주소는 장애 조치 때 바뀌어요.
2. 앱에는 **답을 기다리는 제한 시간**과 **짧은 이름 기억**이 둘 다 있어야 해요.
3. MSK는 이름 하나로 끝나지 않아요. **브로커 모두에** 닿는 길이 있어야 해요.

## 0. 학습 정보

- **목표**
  - 세 서비스가 주는 이름이 어느 서버를 가리키는지 구분해요.
  - 장애 조치 때 앱이 다시 쓰기까지의 시간을 계산해요.
  - 다른 VPC에서 접속할 때 무엇을 열어야 하는지 정해요.
- **선행 지식**: [[11-04_DNS_캐시의_층|11-04 DNS 캐시의 층]], [[23-05_Kafka의_통신_구조|23-05 Kafka의 통신 구조]], [[23-10_DB_Proxy와_Read_Replica|23-10 DB Proxy와 Read Replica]], [[27-02_VPC와_서브넷_설계|27-02 VPC와 서브넷 설계]], [[27-06_Security_Group과_Network_ACL|27-06 Security Group과 Network ACL]]
- **난이도**: 어려움
- **관련 장**: [[09-14_RST와_Broken_Pipe와_타임아웃|09-14 RST와 Broken Pipe와 타임아웃]], [[18-10_HikariCP와_네트워크_연결|18-10 HikariCP와 네트워크 연결]], [[23-03_Redis_복제와_Sentinel과_Cluster|23-03 Redis 복제와 Sentinel과 Cluster]], [[23-08_Kafka_장애와_재시도|23-08 Kafka 장애와 재시도]], [[27-07_VPC_Peering과_Transit_Gateway|27-07 VPC Peering과 Transit Gateway]], [[27-16_Multi-AZ와_고가용성|27-16 Multi-AZ와 고가용성]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| RDS의 장애 조치와 DNS | 3 | 5 | 5 | 5 | 5 |
| RDS Proxy | 2 | 4 | 4 | 4 | 4 |
| ElastiCache의 이름들 | 2 | 4 | 4 | 3 | 4 |
| MSK의 접속 경로 | 3 | 4 | 5 | 3 | 5 |
| 서브넷 그룹과 공개 접근 | 2 | 3 | 5 | 3 | 4 |

복제와 풀이 하는 일은 [[23-10_DB_Proxy와_Read_Replica|23-10 DB Proxy와 Read Replica]]과 [[23-03_Redis_복제와_Sentinel과_Cluster|23-03 Redis 복제와 Sentinel과 Cluster]]에서 다뤘어요. 여기서는 **AWS가 주는 이름과 길**을 봐요.

## 1. 한 문장 정의

- **RDS**는 AWS가 관리해 주는 관계형 DB예요.
- **ElastiCache**는 관리해 주는 Redis(Valkey)와 Memcached예요.
- **MSK**는 관리해 주는 Kafka예요.

셋 다 **우리 VPC의 서브넷 안에 카드로** 나타나요. 서버에 들어갈 수는 없고 **엔드포인트**(endpoint, 접속용 이름)만 받아요.

## 2. 쉽게 이해하기

> [!tip] 비유: 가게의 대표 번호
> 점장이 바뀌면 가게는 대표 번호를 **새 점장의 전화로** 돌려놔요. 손님은 같은 번호로 다시 걸면 돼요. 옛 점장과 통화하던 손님은 끊고 다시 걸어야 하고, 옛 점장의 직통 번호를 외운 손님은 새 점장을 못 만나요.

**비유와 다른 점**: 전화는 상대가 사라지면 뚜뚜 소리가 나지만, TCP는 **아무 소리도 안 나요.** 앱이 시간을 재다가 스스로 끊어야 해요.

## 3. 등장 배경

DB를 직접 두 대 운영하면 주 서버가 죽었을 때 누가 새 주 서버인지 정하고, 앱의 설정에 적힌 주소를 모두 고쳐야 했어요.

RDS의 Multi-AZ는 다른 AZ에 대기 서버를 두고, 주 서버가 죽으면 대기 서버를 올린 뒤 **이름의 주소를 바꿔요.** 앱의 설정은 그대로예요. 남은 문제는 이미 맺은 연결과 앱이 외워 둔 주소예요.

## 4. 핵심 개념

### 4.1 이름이 가리키는 서버가 서비스마다 달라요

![[네트워크_27-14_이름.svg]]

| 이름 | 따라가는 것 | 쓰는 곳 |
|---|---|---|
| RDS 인스턴스 | 지금의 주 서버 | 읽기와 쓰기 |
| ElastiCache primary | 지금의 주 노드 | 쓰기 |
| ElastiCache reader | 복제본들을 돌아가며 | 읽기 |
| ElastiCache configuration | 클러스터 모드의 주소록 | 클러스터를 아는 클라이언트 |
| MSK 브로커 | 늘 같은 브로커 | 처음 적는 목록과 그 뒤의 연결 |

RDS Multi-AZ 인스턴스의 대기 서버는 **읽지도 못해요.** 이름도 없어요. 읽기를 나누려면 복제본(Read Replica)을 따로 만들고 그 이름을 써요.

> [!note]- 더 깊이: Aurora의 이름들
> Aurora는 서버 여러 대가 한 저장소를 함께 써요. 이름도 여럿이에요.
>
> - **cluster**: 지금 쓰기를 맡은 서버
> - **reader**: 읽기 서버들. 연결을 나눠 줘요
> - **custom**: 골라 둔 서버들. 분석용 큰 서버만 묶을 때 써요
> - **instance**: 정해진 서버 한 대. 원인을 찾을 때만 써요
>
> 이름이 많아도 연결 하나는 서버 한 대가 맡아요.

### 4.2 장애 조치는 이름의 주소만 바꿔요

실습에서는 db가 말없이 사라지고, 6초 뒤에 이름이 db-2를 가리켰어요. 앱은 0.2초마다 DB를 써요.

| 앱 | 제한 시간 | 이름 기억 | 답이 없던 시간 |
|---|--:|--:|--:|
| 둘 다 짧음 | 1초 | 5초 | 8.2초 |
| 기억이 김 | 1초 | 30초 | 28.2초 |
| 제한 없음 | 없음 | 5초 | 38초가 지나도 멈춤 |

- **제한 시간이 없으면** 옛 연결에서 답을 계속 기다려요. Linux가 스스로 포기하는 데 **15분쯤** 걸려요([[09-09_재전송과_RTO|09-09 재전송과 RTO]]).
- **이름을 오래 기억하면** 새 서버가 준비돼도 옛 주소로 다시 가요. 30초는 자바의 기본값이에요([[11-04_DNS_캐시의_층|11-04 DNS 캐시의 층]]).

**정확히 말하면** 다시 쓰기까지의 시간은 길어도 이만큼이에요.

```text
전환에 걸린 시간 + 이름을 기억하는 시간 + 연결의 제한 시간
```

실습의 전환은 6초였지만, RDS Multi-AZ 인스턴스는 보통 **60~120초**예요. 큰 거래를 되돌리는 중이면 더 걸려요. AWS는 자바의 이름 기억을 60초 이하로, 이름을 저장하는 앱은 30초 미만으로 두라고 해요.

사라지지 않고 **정상으로 꺼진** 서버라면 연결이 바로 끊겨서 제한 시간 없이도 금방 알아요. 전원이나 망이 나간 때가 문제예요.

### 4.3 RDS Proxy는 요청을 줄 세워 기다려 줘요

**RDS Proxy**는 앱과 DB 사이에 두는 관리형 프록시예요. 앱의 연결은 프록시와 맺어져서, DB가 바뀌어도 **안 끊겨요.**

실습에서 프록시를 쓴 앱은 6.2초 동안 기다렸을 뿐 **실패가 한 번도 없었어요.** DB에 바로 붙은 앱은 8번 실패했어요.

- 프록시는 새 주 서버를 DNS로 찾지 않아요. 앱이 외운 주소도 프록시의 것이라 그대로 맞아요.
- **거래를 하던 연결**은 끊겨요. 앱이 그 거래를 처음부터 다시 해야 해요.
- 앱의 제한 시간이 전환보다 짧으면 앱이 먼저 포기해요. 실습에서는 10초를 줬어요.

프록시는 DB와 **같은 VPC에** 있어야 하고 인터넷에 열 수 없어요. 인스턴스용 프록시는 주 서버에만 붙고 복제본에는 못 붙여요.

### 4.4 읽기용 이름은 로드밸런서가 아니에요

![[네트워크_27-14_읽기.svg]]

ElastiCache의 reader 이름은 **물을 때마다 다른 복제본의 주소를** 답하는 DNS예요. 연결을 맺은 뒤에는 나누지 않아요.

커넥션 풀은 연결을 오래 쓰니 한쪽으로 쏠릴 수 있어요. 복제본을 새로 붙여도 옛 연결은 옮겨 가지 않아요. 복제본의 주소를 모두 아는 클라이언트를 쓰거나, 연결을 가끔 새로 맺게 해요.

### 4.5 MSK는 브로커 모두에 닿아야 해요

![[네트워크_27-14_주소록.svg]]

Kafka의 앱은 처음 닿은 브로커에게 **주소록**을 받고, 글을 가진 브로커에 직접 연결해요([[23-05_Kafka의_통신_구조|23-05 Kafka의 통신 구조]]). MSK의 `get-bootstrap-brokers`가 주는 목록은 브로커의 **일부일 수** 있어요.

그래서 다른 VPC에서 쓸 때는 목록의 주소만 열면 모자라요. 실습에서는 브로커가 둘인데 한 서브넷으로 가는 길만 적었더니, 주소록은 받고 나머지 브로커는 시간 초과였어요.

| 문의 종류 | AWS 안 | 인터넷 |
|---|--:|--:|
| 암호화 없음 | 9092 | 없음 |
| TLS | 9094 | 9194 |
| 이름과 비밀번호(SASL/SCRAM) | 9096 | 9196 |
| IAM | 9098 | 9198 |

보안 그룹에는 **쓰는 문의 포트만** 열어요. VPC의 대역이 겹쳐 피어링을 못 하면 MSK의 여러 VPC 접속(multi-VPC private connectivity)을 써요. PrivateLink 위에서 브로커의 문을 14001~14100번으로 나눠 열어 줘요.

### 4.6 서브넷 그룹에는 AZ가 둘 이상 있어야 해요

RDS와 ElastiCache는 "이 서브넷들 가운데에 놓아 주세요"라는 목록을 받아요. **서브넷 그룹**(subnet group)이라고 해요.

- RDS의 그룹에는 **두 AZ 이상의** 서브넷이 있어야 해요. 지금 한 대만 써도 그래요.
- 서브넷마다 **빈 주소를 하나 이상** 남겨요. 장애 조치와 크기 변경 때 새 서버가 써요.
- RDS Proxy는 DB가 클수록 주소를 더 써요. `db.*.xlarge` 이하는 10개, `db.*.24xlarge`는 110개를 비워 두라고 해요.

**공개 접근**(Public access)을 켜면 RDS가 공인 주소도 받아요. 이름은 **VPC 안에서는 사설 주소, 밖에서는 공인 주소**로 풀려요. 문을 지키는 것은 보안 그룹뿐이니, 끄고 사설 서브넷에 두는 것이 안전해요.

## 5. 내부 구조

**RDS Multi-AZ 인스턴스**

- 주 서버와 대기 서버가 서로 다른 AZ의 서브넷에 카드를 하나씩 가져요. 주소도 서로 달라요.
- 주 서버에 쓴 것은 대기 서버에도 적힌 뒤에 끝나요. 그래서 바뀌어도 끝난 거래를 잃지 않아요.
- 이름은 주 서버의 주소를 답하는 DNS 레코드예요.

**ElastiCache와 MSK**

- ElastiCache의 복제는 나중에 따라가요. 바뀔 때 **마지막 몇 개의 쓰기를 잃을 수** 있어요([[23-03_Redis_복제와_Sentinel과_Cluster|23-03 Redis 복제와 Sentinel과 Cluster]]).
- MSK는 브로커의 이름을 바꾸지 않아요. 브로커가 죽으면 조각의 리더가 다른 브로커로 넘어가고, 앱이 주소록을 다시 받아요([[23-08_Kafka_장애와_재시도|23-08 Kafka 장애와 재시도]]).

## 6. 내부 동작 원리

**RDS의 주 서버가 사라졌을 때**

1. RDS가 주 서버의 고장을 알아채고 대기 서버를 주 서버로 올려요.
2. DNS 레코드를 새 주 서버의 주소로 바꿔요.
3. 앱의 연결은 옛 서버를 향해 있어요. 제한 시간이 지나면 앱이 버려요.
4. 앱이 새로 연결하려고 이름을 찾아요. 외운 주소가 남아 있으면 **옛 서버로 가서 또 실패해요.**
5. 기억이 끝나면 새 주소를 받아 연결해요.

**ElastiCache의 주 노드가 사라졌을 때**: 가장 덜 늦은 복제본이 주 노드가 되고, primary 이름이 그 노드를 가리켜요. 보통 몇 초면 다시 쓸 수 있어요. **앱에서 할 일은 RDS와 같아요.**

## 7. 시각화

이름을 5초 기억하는 앱이 장애 조치를 지나는 모습이에요.

```mermaid
sequenceDiagram
    participant A as 앱
    participant N as VPC의 DNS
    participant O as db
    participant B as db-2
    A->>O: 쿼리 (맺어 둔 연결)
    Note over O: 말없이 사라짐
    Note over A: 1초 뒤 포기하고 연결을 버림
    A->>N: shop-db의 주소는?
    N-->>A: 10.0.20.40 (아직 db)
    A->>O: 새 연결 시도, 실패
    Note over N,B: db-2가 주 서버가 되고 이름의 주소가 바뀜
    A->>N: 기억이 끝나 다시 물음
    N-->>A: 10.0.21.40 (db-2)
    A->>B: 새 연결, 쿼리 성공
```

## 8. 실제 데이터 예시

**이름은 그대로, 주소만 바뀌었어요.** 장애 조치 앞과 뒤에 같은 이름을 찾은 답이에요. 이름은 보기 좋게 앞부분만 남겼어요.

```text
앞  10.0.20.40   shop-db
뒤  10.0.21.40   shop-db
```

**네 앱의 끝이에요.** 답한 곳이 db에서 db-2로 넘어갔어요. "제한 시간 없음"의 실패 하나는 실험을 끝내며 끊은 것이에요.

```text
이름을 5초 기억: 답이 없던 시간 8.2초, 실패 8번, 답한 곳 db 다음 db-2
이름을 30초 기억: 답이 없던 시간 28.2초, 실패 28번, 답한 곳 db 다음 db-2
RDS Proxy: 답이 없던 시간 6.2초, 실패 0번, 답한 곳 db 다음 db-2
제한 시간 없음: 38초째 답이 없음, 실패 1번, 답한 곳 db
```

**다른 VPC의 앱이 본 MSK예요.** 주소록을 받았다고 끝난 것이 아니에요.

```text
주소록 받기: b-1 성공, 브로커 2 대
  b-1 10.0.20.51  연결됨
  b-2 10.0.21.51  실패 (timed out)
```

**계산(다시 쓰기까지)**: 전환 90초, 이름 기억 30초, 연결 제한 시간 2초라면 길어도 `90 + 30 + 2 = 122초`예요. 이름 기억을 5초로 줄이면 `90 + 5 + 2 = 97초`예요.

## 9. 실제 코드 및 설정 예시

**설정: 스프링 앱의 DB 접속.** 실행하지 않은 예시예요. 주소의 두 제한 시간은 [[23-09_JDBC와_DB_연결|23-09 JDBC와 DB 연결]], 풀은 [[18-10_HikariCP와_네트워크_연결|18-10 HikariCP와 네트워크 연결]]에서 봤어요.

```yaml
spring.datasource:
  url: "jdbc:mariadb://shop-db.c1a2b3.ap-northeast-2.rds.amazonaws.com\
    :3306/shop?connectTimeout=2000&socketTimeout=10000"
  hikari:
    max-lifetime: 600000   # 10분마다 연결을 새로 맺어요
```

바꿀 값은 RDS가 준 이름과 DB 이름, `socketTimeout`이에요. `socketTimeout`은 **가장 오래 걸리는 쿼리보다 길게** 잡아요. 짧으면 멀쩡한 쿼리가 끊겨요.

**설정: 자바의 이름 기억을 줄여요.** 앱이 켜지는 맨 처음에 적어요.

```java
Security.setProperty("networkaddress.cache.ttl", "5");
```

**명령: 장애 조치를 일부러 일으켜 봐요.** 실행하지 않은 예시예요. 운영 DB라면 그동안 쓰기가 멈춰요.

```bash
aws rds reboot-db-instance --db-instance-identifier shop-db \
  --force-failover
aws rds describe-events --source-type db-instance \
  --source-identifier shop-db --duration 60
```

뒤의 명령은 최근 60분의 일을 보여 줘요. `Multi-AZ instance failover started`와 `completed`의 시각을 빼면 전환에 걸린 시간이에요.

**명령: MSK에 처음 적을 주소를 받아요.** 실행하지 않은 예시예요. 클러스터의 ARN을 바꿔요.

```bash
aws kafka get-bootstrap-brokers --cluster-arn arn:aws:kafka:…
```

문의 종류마다 목록이 따로 나와요. `BootstrapBrokerStringTls`는 AWS 안, `BootstrapBrokerStringPublicTls`는 인터넷에서 쓰는 목록이에요.

## 10. 장점과 단점

**이름으로 하는 장애 조치**

- 좋은 점: 앱의 설정을 안 고쳐도 돼요. 돈이 더 드는 부품도 없어요.
- 나쁜 점: 앱마다 제한 시간과 이름 기억을 맞춰야 해요. 하나라도 빠지면 그 앱만 오래 멈춰요.

**RDS Proxy**

- 좋은 점: 이름 기억의 영향을 안 받고, DB의 연결 수도 줄여요. AWS는 Multi-AZ 인스턴스에서 멈춘 시간이 **많게는 66% 줄었다**고 해요.
- 나쁜 점: 요금과 지나는 곳이 하나씩 늘어요. 연결을 묶는 SQL을 쓰면 나눠 쓰는 이득이 사라져요([[23-10_DB_Proxy와_Read_Replica|23-10 DB Proxy와 Read Replica]]).

## 11. 관련 기술과 비교

| 기준 | 바뀌는 데 걸리는 시간 | 앱에 바뀌어 보이는 것 |
|---|---|---|
| RDS Multi-AZ 인스턴스 | 보통 60~120초 | 이름의 주소 |
| RDS Multi-AZ 클러스터 | 보통 35초 안쪽 | 이름의 주소 |
| Multi-AZ 앞의 RDS Proxy | DB의 전환과 비슷 | 없음(하던 거래만 취소) |
| ElastiCache | 보통 몇 초 | primary 이름의 주소 |
| MSK | 리더가 바뀌는 시간 | 주소록의 리더 |

시간은 AWS의 문서에 적힌 값이에요. MSK의 시간은 문서에서 찾지 못했어요. **Multi-AZ 클러스터**는 읽을 수 있는 대기 서버 둘을 둔 다른 상품이에요.

## 12. 실제 서비스 적용 사례

- **주문 API**: Multi-AZ 인스턴스에 이름으로 접속해요. 제한 시간과 이름 기억을 줄이고, 멱등한 요청만 다시 해요([[21-10_API_멱등성과_Idempotency_Key|21-10 API 멱등성과 Idempotency Key]]).
- **Lambda가 많은 서비스**: 함수마다 연결을 맺어 DB의 연결이 모자라요. RDS Proxy가 연결을 모아 줘요.
- **통계 팀의 VPC에서 Kafka 읽기**: 피어링하고 브로커가 있는 **모든 서브넷**의 길과 보안 그룹을 열어요.

## 13. 장애 상황과 해결 방법

### 13.1 장애 조치가 끝났는데 몇 대만 계속 멈춰 있어요

**상황**: RDS의 이벤트에는 완료가 찍혔는데, 앱 20대 가운데 3대가 10분 넘게 응답이 없어요.

**원인**: 그 앱들은 `socketTimeout`이 없는 옛 설정이에요. 사라진 서버의 답을 계속 기다려요.

**확인**: `ss -tno`로 봐요. 옛 주소로 향한 `ESTAB`에 보내지 못한 데이터(`Send-Q`)가 남고 재전송 타이머가 돌아요.

**임시 해결**: 앱을 다시 켜요. **근본 해결**: 모든 앱의 주소에 `connectTimeout`과 `socketTimeout`을 적어요. **재발 방지**: 시험 환경에서 `--force-failover`를 정기적으로 해 봐요.

### 13.2 통계 팀의 Kafka 앱이 조각의 절반만 읽어요

**상황**: 다른 VPC의 앱이 연결은 되는데 일부 조각만 계속 시간 초과예요.

**원인**: 피어링의 길이나 보안 그룹이 브로커가 있는 서브넷 하나만 열려 있어요. 처음 적은 주소는 통하니 다 된 줄 알아요.

**확인**: 앱이 있는 서버에서 **브로커의 이름마다** `nc -zv 이름 9094`를 해 봐요.

**임시 해결**: 빠진 서브넷의 길을 적어요. **근본 해결**: 브로커의 서브넷을 한 묶음의 큰 대역으로 잡고 그 대역으로 길을 적어요. **재발 방지**: 브로커를 늘릴 때 이웃 VPC에서 새 이름까지 시험해요.

### 13.3 이름 대신 주소를 적은 배치가 며칠 뒤 멈췄어요

**상황**: 새벽 배치가 DB에 접속하지 못해요. API는 멀쩡해요.

**원인**: 배치의 설정에 RDS의 사설 주소가 적혀 있어요. 지난 장애 조치 때 주소가 바뀌었어요.

**확인**: `dig +short`로 이름의 지금 주소를 찾아 설정의 주소와 견줘요.

**임시 해결**: 배치의 설정에 이름을 적어요. **근본 해결**: 접속 정보를 한곳에서 관리해요([[28-11_비밀_정보와_서비스_신뢰_경계|28-11 비밀 정보와 서비스 신뢰 경계]]). **재발 방지**: 설정에 사설 주소가 적혀 있으면 배포를 막는 검사를 더해요.

## 14. 자주 하는 오해

- **"Multi-AZ면 장애가 나도 앱은 모르고 지나가요."** 1~2분 멈추고, 연결은 모두 다시 맺어야 해요.
- **"Multi-AZ의 대기 서버로 읽기를 나눌 수 있어요."** 인스턴스 방식에서는 못 읽어요. 클러스터 방식이나 복제본이어야 해요.
- **"reader 이름을 쓰면 요청이 고르게 나뉘어요."** 연결을 맺는 순간에만 나뉘어요.
- **"부트스트랩 주소의 포트만 열면 Kafka를 쓸 수 있어요."** 브로커 모두에 닿아야 해요.
- **"공개 접근을 켜야 VPC 밖에서 접속돼요."** 피어링, Transit Gateway, VPN으로 이으면 사설 주소로 접속해요.

## 15. 실습

**환경**: [[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]]의 작은 AWS예요. RDS, ElastiCache, MSK는 띄우지 않아요. **서버의 카드와 보안 그룹, 피어링은 진짜 aws 명령으로** 만들고, 관리형 서비스가 하는 일(이름의 주소 바꾸기, 프록시, 주소록)은 `more.sh`가 흉내 내요. DB 대신 이름을 답하는 작은 서버예요.

**준비: 이름이 db를 가리키게 하고, 프록시를 하나 세워요.**

```bash
. _examples/27-01/lib.sh; . _examples/27-14/more.sh
up; shop
primary db; rds_proxy
on app-a getent hosts $DB
```

**장애 조치: 네 앱이 쓰는 도중에 db가 사라지고 6초 뒤 이름이 바뀌어요.** `use`의 숫자는 차례로 돌리는 시간, 이름 기억, 제한 시간(초)이에요. 40초 걸려요.

```bash
use "이름을 5초 기억"  $DB:3306   38 5  1  &
use "이름을 30초 기억" $DB:3306   38 30 1  &
use "제한 시간 없음"   $DB:3306   38 5  0  &
use "RDS Proxy"        proxy:3306 38 5  10 &
failover db db-2 6
on app-a getent hosts $DB
wait
```

**읽기용 이름: 새로 연결할 때만 복제본이 나뉘어요.** `keep`은 연결 하나로 20번 물어요.

```bash
back db; replicas
on app-a python3 /ex/27-14/readers.py $RO:6379
on app-a python3 /ex/27-14/readers.py $RO:6379 keep
```

**MSK의 길: 브로커가 있는 서브넷 하나만 열면 절반만 돼요.** 나머지 서브넷의 길을 적으면 둘 다 돼요.

```bash
team stats 10.1.0.0/16; brokers; peer
way() { aws ec2 create-route --route-table-id $(of stats-rt) \
  --destination-cidr-block $1 --vpc-peering-connection-id $P \
  --query Return; }
way 10.0.20.0/24
on stats-1 python3 /ex/27-14/broker.py use b-1.$MSK:9092
way 10.0.21.0/24
on stats-1 python3 /ex/27-14/broker.py use b-1.$MSK:9092
```

**정리**: `down`

## 16. 핵심 요약

- 관리형 서비스는 이름을 줘요. 장애 조치는 그 이름의 주소를 바꾸는 일이에요.
- 앱은 옛 연결을 버리고(제한 시간) 이름을 다시 물어야(짧은 기억) 새 서버로 가요.
- RDS Proxy를 두면 앱의 연결이 안 끊기고 요청이 기다려요. 하던 거래는 다시 해야 해요.
- reader 이름은 연결을 맺을 때만 나눠요.
- MSK는 브로커마다 이름이 있고, 그 모두에 길과 보안 그룹이 열려야 해요.

**실무에서 특히**: 장애 조치를 일부러 일으켜 앱마다 몇 초 만에 돌아오는지 재요.
**면접에서 특히**: Multi-AZ 장애 조치 때 앱에서 생기는 일을 DNS와 연결로 나눠 말해요.
**장애 분석에서 특히**: 멈춘 앱의 연결이 옛 주소를 향하는지부터 봐요.

## 17. 이해도 검증

1. **(객관식)** RDS Multi-AZ 인스턴스의 장애 조치 때 바뀌는 것은? ① 엔드포인트의 이름 ② 이름이 답하는 주소 ③ DB의 포트 ④ 보안 그룹
2. **(단답형)** ElastiCache에서 늘 지금의 주 노드를 가리키는 이름은요?
3. **(단답형)** MSK에서 AWS 안의 앱이 IAM으로 접속할 때의 포트는요?
4. **(계산)** 전환 70초, 이름 기억 60초, 연결 제한 시간 3초예요. 다시 쓰기까지 길어도 몇 초인가요?
5. **(계산)** 앱 30대가 저마다 풀에 연결 10개씩 가져요. 읽기용 이름으로 복제본 2대에 고르게 맺었어요. 복제본을 한 대 더 붙인 직후 새 복제본의 연결은 몇 개인가요?
6. **(서술형)** 제한 시간은 짧은데 이름을 오래 기억하는 앱은 장애 조치 때 어떻게 되나요?
7. **(동작 원리)** RDS Proxy를 쓰면 왜 자바의 이름 기억이 길어도 괜찮나요?
8. **(장애 분석)** 다른 VPC에서 Kafka의 토픽 목록은 나오는데 글을 보내면 일부만 시간 초과예요. 무엇을 확인하나요?
9. **(설계)** 1분 넘게 멈추면 안 되는 주문 DB예요. 망과 앱에서 무엇을 정하나요?

> [!success]- 정답과 해설
> 1. **바뀌는 것**: 이름이 답하는 주소예요. 이름과 포트는 그대로예요.
> 2. **주 노드의 이름**: primary endpoint예요.
> 3. **IAM의 포트**: 9098이에요. 인터넷에서는 9198이에요.
> 4. **다시 쓰기까지**: `70 + 60 + 3 = 133초`예요.
> 5. **새 복제본의 연결**: 0개예요. 300개는 이미 두 대에 150개씩 맺어져 있고, 연결이 새로 맺어질 때만 나뉘어요.
> 6. **짧은 제한, 긴 기억**: 옛 연결은 금방 버리지만 외운 옛 주소로 다시 가요. 실패를 되풀이하다가 기억이 끝나야 새 서버로 가요.
> 7. **프록시의 주소**: 앱이 외운 것은 프록시의 주소이고 장애 조치 때 안 바뀌어요. 새 주 서버를 찾는 일은 프록시가 해요.
> 8. **일부만 시간 초과**: 처음 닿은 브로커에게 주소록은 받았어요. 주소록의 브로커 이름마다 접속해 보고, 안 되는 브로커가 있는 서브넷의 길과 보안 그룹을 봐요.
> 9. **1분 안에 돌아오기**: 인스턴스 방식은 보통 60~120초라 목표를 넘겨요. 35초 안쪽인 Multi-AZ 클러스터나 Aurora를 고르고, 앞에 RDS Proxy를 두거나 이름 기억을 5초쯤으로 줄여요. 두 제한 시간을 적고, 주문은 멱등하게 만들어 다시 해요. 장애 조치를 직접 일으켜 재요.

## 18. 예상 기술 면접 질문

**Q1. RDS Multi-AZ에서 장애 조치가 일어나면 애플리케이션에서는 무슨 일이 생기나요?**

- 답변: RDS가 다른 AZ의 대기 서버를 주 서버로 올리고 엔드포인트의 DNS가 새 주소를 답하게 해요. 이름은 그대로라 설정은 안 고쳐요. 하지만 맺어 둔 연결은 옛 서버를 향해 있어서 다시 맺어야 해요. 서버가 말없이 사라졌다면 앱의 제한 시간이 지나야 알아채고, 그다음 이름을 물을 때 JVM이 외운 옛 주소가 남아 있으면 또 실패해요. 그래서 소켓 제한 시간과 짧은 DNS 저장 시간이 둘 다 필요해요.
- 꼬리 질문: 하던 거래는 어떻게 되나요? (취소돼요. 끝났는지 모르는 요청이 남으니 멱등 키로 다시 해요.)

**Q2. 다른 VPC에서 MSK에 접속하려면 무엇이 필요한가요?**

- 답변: Kafka 클라이언트는 부트스트랩 브로커에게 메타데이터를 받은 뒤 파티션의 리더에게 직접 연결해요. 그래서 모든 브로커에 닿아야 해요. 피어링이나 Transit Gateway로 잇고, 브로커가 있는 모든 서브넷으로 가는 길과 돌아오는 길, 보안 그룹의 포트를 열어요. 대역이 겹치거나 계정이 다르면 PrivateLink를 쓰는 MSK의 여러 VPC 접속을 써요.
- 꼬리 질문: 앞에 NLB 하나를 두면 안 되나요? (브로커가 알려 주는 주소가 그대로면 앱이 NLB를 지나지 않고 브로커로 바로 가려고 해요. 브로커마다 문과 알려 줄 주소를 따로 정해야 해요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 장애 조치 때의 네 앱, 읽기용 이름, 이웃 VPC에서 본 주소록은 작은 AWS에서 직접 봤어요. **RDS, RDS Proxy, ElastiCache, MSK는 띄우지 않았고 하는 일을 작은 프로그램으로 흉내 냈어요.** 전환에 걸리는 시간과 프록시의 동작, 포트는 문서로 확인했어요. 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Amazon RDS: Multi-AZ 인스턴스의 장애 조치](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/Concepts.MultiAZ.Failover.html): 60~120초, DNS 레코드, JVM의 TTL, 이벤트
- [Amazon RDS: Multi-AZ 클러스터의 장애 조치](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/multi-az-db-clusters-concepts-failover.html): 35초 안쪽
- [Amazon RDS: 모범 사례](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/CHAP_BestPractices.html): 이름 저장 30초 미만, 장애 조치 시험
- [Amazon RDS: VPC 안의 DB 인스턴스](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_VPC.WorkingWithRDSInstanceinaVPC.html): 서브넷 그룹, 빈 주소, 공개 접근과 이름
- [Amazon RDS Proxy: 개념과 용어](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/rds-proxy.howitworks.html): 장애 조치 때 줄 세우기와 하던 거래의 취소
- [Amazon RDS Proxy: 한도와 제한](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/rds-proxy.html): 같은 VPC, 공개 불가, 주 서버에만
- [Amazon RDS Proxy: 망의 준비](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/rds-proxy-network-prereqs.html): 비워 둘 주소의 수
- [Amazon RDS Proxy: 쓸 곳 정하기](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/rds-proxy-planning.html): 많게는 66%
- [Amazon Aurora: 엔드포인트](https://docs.aws.amazon.com/AmazonRDS/latest/AuroraUserGuide/Aurora.Overview.Endpoints.html): 이름의 종류
- [Amazon ElastiCache: 엔드포인트 찾기](https://docs.aws.amazon.com/AmazonElastiCache/latest/dg/Endpoints.html): primary, reader, configuration
- [Amazon ElastiCache: 자동 장애 조치](https://docs.aws.amazon.com/AmazonElastiCache/latest/dg/AutoFailover.html): 가장 덜 늦은 복제본, 몇 초
- [Amazon MSK: 포트](https://docs.aws.amazon.com/msk/latest/developerguide/port-info.html): 문의 종류마다의 포트
- [Amazon MSK: 문제 해결](https://docs.aws.amazon.com/msk/latest/developerguide/troubleshooting.html): 다른 VPC에서 안 될 때 볼 것
- [Amazon MSK: 여러 VPC 접속](https://docs.aws.amazon.com/msk/latest/developerguide/mvpc-cross-account-user-action.html): 14001~14100번
