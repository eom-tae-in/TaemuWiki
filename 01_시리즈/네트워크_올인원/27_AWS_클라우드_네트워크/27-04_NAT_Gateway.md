---
id: "27-04"
title: "NAT Gateway"
part: "27 AWS 클라우드 네트워크"
status: 초안
verified: 2026-12-25
lab: "작은 AWS(moto 5.2.7, AWS CLI 1.46), Ubuntu 24.04의 네트워크 공간"
tags: [network]
aliases: [NAT 게이트웨이, NAT Instance, NAT 인스턴스, Regional NAT Gateway, 리전 단위 NAT Gateway, private NAT gateway]
---

# 27-04. NAT Gateway

**공인 주소가 없는 서버가 어떻게 결제사를 부르고, 밖에서는 왜 못 들어올까요?**

> **한 문장 답**: 나갈 때만 열리는 문이 있어요. 그 문이 자기 주소로 바꿔 내보내고, **답만** 돌려줘요.

![[네트워크_27-04_대표.svg]]

**기억할 세 줄**

1. NAT Gateway는 **퍼블릭 서브넷에** 놓고, 프라이빗 서브넷의 길이 그것을 가리켜요.
2. 존 단위 NAT Gateway는 **AZ마다 하나씩** 둬요. 같이 쓰면 함께 멈춰요.
3. **350초** 동안 말이 없는 연결은 잊어요. 다시 말을 걸면 RST가 와요.

## 0. 학습 정보

- **목표**
  - 프라이빗 서버의 요청이 밖으로 나가는 길을 주소까지 따라가요.
  - 존 단위, 리전 단위, NAT Instance 가운데 고르고 까닭을 말해요.
  - "가끔 첫 요청만 실패"하는 연결을 NAT의 기억 시간으로 설명해요.
- **선행 지식**: [[07-02_NAPT와_NAT_테이블|07-02 NAPT와 NAT 테이블]], [[07-08_클라우드_NAT와_포트_고갈|07-08 클라우드 NAT와 포트 고갈]], [[27-03_라우팅_테이블과_Internet_Gateway|27-03 라우팅 테이블과 Internet Gateway]]
- **난이도**: 보통
- **관련 장**: [[09-15_TCP_Keepalive|09-15 TCP Keepalive]], [[18-08_HTTP_커넥션_풀|18-08 HTTP 커넥션 풀]], [[27-08_VPC_Endpoint와_PrivateLink|27-08 VPC Endpoint와 PrivateLink]], [[27-16_Multi-AZ와_고가용성|27-16 Multi-AZ와 고가용성]], [[27-17_네트워크_비용|27-17 네트워크 비용]], [[30-44_장애_NAT_Gateway_포트_고갈|30-44 장애 NAT Gateway 포트 고갈]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 나가기만 되는 까닭 | 4 | 4 | 5 | 5 | 3 |
| AZ마다 두기 | 2 | 2 | 5 | 5 | 5 |
| 350초와 RST | 4 | 5 | 4 | 4 | 5 |
| 리전 단위 NAT Gateway | 1 | 1 | 4 | 3 | 3 |
| NAT Instance | 3 | 1 | 3 | 3 | 2 |

포트가 바닥나는 문제는 [[07-08_클라우드_NAT와_포트_고갈|07-08 클라우드 NAT와 포트 고갈]]에서 다뤘어요. 이 장은 **어디에 몇 개를 놓을지**와 **연결이 언제 끊기는지**를 봐요.

## 1. 한 문장 정의

- **NAT Gateway는** 프라이빗 서버들이 공인 주소 하나를 나눠 쓰며 **밖으로 나가게만** 해 주는 AWS의 관리형 장비예요.
- **NAT Instance는** 같은 일을 내가 띄운 EC2 한 대로 하는 방식이에요.

## 2. 쉽게 이해하기

> [!tip] 비유: 회사의 우편실
> 직원이 편지를 우편실에 맡기면, 우편실은 보내는 사람을 **회사 주소**로 바꿔 부쳐요. 답장이 오면 장부를 보고 그 직원에게 줘요. 장부에 없는 편지가 갑자기 오면 버려요.

**비유와 다른 점**: 우편실의 장부는 오래 남지만, NAT Gateway는 **350초 동안 편지가 안 오가면 그 줄을 지워요.** 직원은 지워진 줄 모르고 계속 편지를 보내요.

## 3. 등장 배경

처음에는 EC2 한 대를 띄워 NAT를 맡겼어요(NAT Instance). 그 한 대가 죽으면 모두 못 나갔고, 커지면 직접 더 큰 것으로 바꿔야 했어요.

2015년 12월에 AWS가 **NAT Gateway**를 내놨어요. 고장과 크기를 AWS가 맡아요. 다만 한 AZ 안에 놓여서, AZ마다 하나씩 두고 테이블도 나눠야 했어요.

2025년 11월에는 **리전 단위 NAT Gateway**가 나왔어요. 하나만 만들면 서버가 있는 AZ로 알아서 넓어져요.

## 4. 핵심 개념

### 4.1 보낸 곳의 주소가 두 번 바뀌어요

![[네트워크_27-04_두_번_바뀜.svg]]

NAT Gateway가 가진 것도 **사설 주소**예요. 공인 주소로 바꾸는 일은 인터넷 게이트웨이가 해요([[27-03_라우팅_테이블과_Internet_Gateway|27-03 라우팅 테이블과 Internet Gateway]]). 그래서 NAT Gateway는 인터넷 게이트웨이로 가는 길이 있는 **퍼블릭 서브넷**에 놓아야 해요. 프라이빗에 놓으면 만들어지기는 하는데 밖에 못 나가요.

결제사가 "허락할 주소를 알려 달라"고 하면 NAT Gateway의 Elastic IP를 줘요. 서버가 늘거나 바뀌어도 그대로예요.

### 4.2 밖에서 먼저 열 수는 없어요

손님이 `198.51.100.30`으로 접속해 보니 **1초 동안 아무 답이 없었어요.** 장부에 없는 연결이라 버린 거예요.

이때 흐름 로그에는 `ACCEPT`가 남아요. 흐름 로그는 **보안 그룹과 ACL의 판단**만 적거든요. NAT Gateway의 로그에 낯선 주소의 `ACCEPT`가 보여도 뚫린 것이 아니에요.

### 4.3 AZ마다 하나가 기본이에요

![[네트워크_27-04_놓는_방법.svg]]

존 단위 NAT Gateway는 **한 AZ 안에서만** 여벌이 있어요. 앱 c가 AZ a의 것을 쓰면 두 가지를 잃어요.

- **AZ a가 멈추면 멀쩡한 앱 c도** 결제사를 못 불러요.
- 평소에도 AZ를 건너는 **전송 요금**을 내요([[27-17_네트워크_비용|27-17 네트워크 비용]]).

그래서 앱 서브넷의 라우팅 테이블을 AZ마다 나누고, 저마다 자기 AZ의 NAT Gateway를 가리키게 해요.

### 4.4 리전 단위는 아이디 하나로 AZ를 따라가요

| | 존 단위 | 리전 단위 |
|---|---|---|
| 만드는 수 | AZ마다 하나 | VPC에 하나 |
| 퍼블릭 서브넷 | 필요해요 | 필요 없어요 |
| 앱의 라우팅 테이블 | AZ마다 나눠요 | 하나로 돼요 |
| 공인 주소 | 최대 8개 | AZ마다 최대 32개 |
| 사설 NAT | 돼요 | 안 돼요 |
| 시간 요금 | 하나마다 | 넓어진 AZ마다 |

**조심할 것**: 새 AZ에 서버를 띄운 뒤 거기로 넓어지기까지 **최대 60분**이 걸려요. 그동안은 다른 AZ를 거쳐 나가요. 끊기지는 않지만, 그 사이에 거치던 AZ가 멈추면 함께 멈춰요.

자동 모드는 공인 주소도 AWS가 고르고 늘려요. 결제사에 주소를 미리 등록해야 한다면 **수동 모드**로 내 Elastic IP를 AZ마다 정해요.

### 4.5 쉬는 연결은 350초 뒤에 잊혀요

![[네트워크_27-04_쉬는_연결.svg]]

350초 동안 한 바이트도 안 오가면 장부에서 지워져요. 이때 **아무에게도 알리지 않아요.** 서버의 커넥션 풀에는 그 연결이 살아 있는 것으로 남아요.

다음 요청이 그 연결을 꺼내 쓰면 NAT Gateway가 RST를 보내고, 자바에서는 `Connection reset`이 나요. 한가한 새벽 뒤의 **첫 요청만 실패**하는 까닭이에요.

막는 방법은 둘이에요. 풀에서 쉬는 연결을 350초보다 **먼저 버리거나**([[18-08_HTTP_커넥션_풀|18-08 HTTP 커넥션 풀]]), TCP keepalive를 350초보다 짧게 켜요([[09-15_TCP_Keepalive|09-15 TCP Keepalive]]).

### 4.6 NAT Instance는 라우터가 된 EC2예요

EC2 한 대에 세 가지를 하면 NAT Gateway처럼 움직여요. 하나씩 해 보며 어디서 막히는지 봤어요.

| 한 일 | 결과 |
|---|---|
| 길만 돌리기 | 출발지·목적지 검사에 막혀요 |
| 검사도 끄기 | `10.0.10.87` 그대로 나가서 인터넷 게이트웨이에 막혀요 |
| 주소 바꾸기(masquerade)까지 | 돼요 |

값이 싸고, 포트 포워딩이나 패킷 뜨기처럼 **마음대로 고칠 수 있어요.** 대신 고장, 패치, 대역폭을 내가 책임져요. 개발 환경처럼 잠깐 끊겨도 되는 곳에 어울려요.

> [!note]- 더 깊이: 공인 주소 없는 NAT Gateway(private NAT gateway)
> 회사와 이으려는데 주소가 겹칠 때 써요. 겹치는 서브넷은 그대로 두고, VPC에 `100.64.1.0/24` 같은 안 겹치는 대역을 더해 거기에 사설 NAT Gateway를 놓아요. 상대는 `100.64.1.x`만 봐요. 받는 쪽은 안 겹치는 대역에 로드밸런서를 놓아요. 길은 Transit Gateway나 VPN으로 이어요([[27-07_VPC_Peering과_Transit_Gateway|27-07 VPC Peering과 Transit Gateway]]).

## 5. 내부 구조

| 항목 | 값 | 넘으면 |
|---|---|---|
| 대역폭 | 5 Gbps에서 100 Gbps까지 저절로 | 서브넷을 나눠 여럿 |
| 초당 패킷 | 100만에서 1,000만까지 | 버려져요 |
| 같은 목적지로 가는 연결 | 주소 하나에 55,000개 | 새 연결 실패 |
| 쉬는 시간 | 350초(못 바꿔요) | RST |
| MTU | 8,500바이트 | 버리거나 쪼개요 |
| 프로토콜 | TCP, UDP, ICMP | 나머지는 안 돼요 |

**목적지는** 주소, 포트, 프로토콜의 묶음이에요. 결제사 한 곳으로 몰리면 55,000개가 빨리 차요([[07-08_클라우드_NAT와_포트_고갈|07-08 클라우드 NAT와 포트 고갈]]).

**보안 그룹을 붙일 수 없어요.** 누가 나갈 수 있는지는 앱 서버의 보안 그룹과 NAT Gateway 서브넷의 네트워크 ACL로 정해요. ACL을 좁힌다면 NAT Gateway가 쓰는 1024에서 65535번 포트를 열어 둬야 해요.

**쪼개진 TCP와 ICMP는 버려요.** UDP의 조각만 넘겨요.

## 6. 내부 동작 원리

앱 `10.0.10.87`이 결제사 `192.0.2.80:80`을 부를 때예요.

1. 앱 서브넷의 테이블에서 `0.0.0.0/0`이 NAT Gateway라 그리로 가요.
2. NAT Gateway가 빈 포트를 하나 골라 `10.0.0.4:55604`로 바꾸고 장부에 적어요. 이미 장부에 있으면 같은 줄을 써요.
3. 퍼블릭 서브넷의 테이블에서 `0.0.0.0/0`이 인터넷 게이트웨이라 그리로 가요.
4. 인터넷 게이트웨이가 `198.51.100.30`으로 바꿔 내보내요.
5. 답이 거꾸로 와요. NAT Gateway는 장부에서 `55604`의 주인을 찾아 `10.0.10.87`로 되돌려요.
6. 양쪽이 FIN으로 닫거나 350초가 지나면 줄을 지워요.

빈 포트가 없으면 새 연결을 버리고 `ErrorPortAllocation`을 올려요. 앱에는 연결 타임아웃으로 보여요.

## 7. 시각화

무엇을 놓을지 고르는 순서예요.

```mermaid
flowchart TB
    A{"밖으로 나가는 것이<br>대부분 S3인가요?"}
    A -->|"네"| A1["게이트웨이 엔드포인트를<br>먼저 놓아요"]
    A -->|"아니요"| B{"상대가 사설 주소로<br>이은 곳인가요?"}
    B -->|"네"| B1["사설 NAT Gateway<br>(존 단위)"]
    B -->|"아니요"| C{"잠깐 끊겨도 되는<br>개발 환경인가요?"}
    C -->|"네"| C1["하나를 같이 쓰거나<br>NAT Instance"]
    C -->|"아니요"| D["리전 단위 하나<br>또는 AZ마다 하나"]
```

## 8. 실제 데이터 예시

앱이 결제사를 한 번 부른 뒤 **NAT Gateway의 흐름 로그**예요. 주소와 포트만 남겼어요.

| 보낸 곳 | 받는 곳 | 어느 구간 |
|---|---|---|
| `10.0.10.87:55604` | `192.0.2.80:80` | 앱에서 NAT Gateway로 |
| `10.0.0.4:55604` | `192.0.2.80:80` | NAT Gateway에서 밖으로 |
| `192.0.2.80:80` | `10.0.0.4:55604` | 밖에서 NAT Gateway로 |
| `192.0.2.80:80` | `10.0.10.87:55604` | NAT Gateway에서 앱으로 |

한 번 부른 것이 네 줄이에요. **누가 많이 쓰는지** 보려면 보낸 곳이 앱인 줄만 세요. 넷을 다 더하면 크기가 두 배로 보여요.

**계산(한 달 요금)**: AZ가 둘이고 밖과 한 달에 1,000GB를 주고받아요. 오하이오 리전의 값으로 시간당 0.045달러, GB마다 0.045달러예요. 한 달은 730시간으로 봐요.

```text
시간 요금     0.045 × 730시간 × 2개   =  65.70달러
처리 요금     0.045 × 1,000GB        =  45.00달러
합계                                  110.70달러
```

인터넷으로 나가는 전송 요금은 따로예요. 리전마다 값이 달라서 서울은 요금표에서 다시 봐야 해요. 리전 단위도 **넓어진 AZ마다** 시간 요금을 내니 AZ 둘이면 시간 요금이 같아요.

여기서 S3로 가는 것이 700GB라면 게이트웨이 엔드포인트로 빼서 처리 요금 31.50달러를 없앨 수 있어요([[27-08_VPC_Endpoint와_PrivateLink|27-08 VPC Endpoint와 PrivateLink]]).

## 9. 실제 코드 및 설정 예시

**명령: 존 단위 NAT Gateway를 만들고 앱의 길을 돌려요.** 만들어지기까지 몇 분 걸려서 `wait`로 기다려요.

```bash
aws ec2 create-nat-gateway --subnet-id subnet-퍼블릭a \
  --allocation-id eipalloc-…
aws ec2 wait nat-gateway-available --nat-gateway-ids nat-…
aws ec2 create-route --route-table-id rtb-앱a \
  --destination-cidr-block 0.0.0.0/0 --nat-gateway-id nat-…
```

**명령: 리전 단위는 서브넷 대신 VPC를 적어요.** 실행하지 않은 예시예요.

```bash
aws ec2 create-nat-gateway --vpc-id vpc-… --availability-mode regional
```

**설정: JDK의 `HttpClient`가 쉬는 연결을 20초 뒤에 버리게 해요.** 350초보다 짧고, 상대 서버가 먼저 끊는 시간보다도 짧게 골라요. Apache와 Reactor Netty의 설정은 [[18-08_HTTP_커넥션_풀|18-08 HTTP 커넥션 풀]]에 있어요.

```bash
java -Djdk.httpclient.keepalive.timeout=20 -jar shop.jar
```

**설정: 리눅스의 TCP keepalive는 기본이 2시간이에요.** 프로그램이 keepalive를 켜더라도 이 값이 350초보다 길면 소용없어요.

```bash
sysctl -w net.ipv4.tcp_keepalive_time=200
```

## 10. 장점과 단점

| | 좋은 점 | 나쁜 점 |
|---|---|---|
| 존 단위 | AZ마다 따로라 고장이 안 번져요 | 서브넷과 테이블이 늘어요 |
| 리전 단위 | 하나만 만들면 돼요 | 새 AZ로 넓어지기까지 최대 60분, 사설 NAT 안 됨 |
| NAT Instance | 싸고 마음대로 고쳐요 | 한 대가 죽으면 끊기고 내가 돌봐요 |

## 11. 관련 기술과 비교

| | NAT Gateway | NAT Instance |
|---|---|---|
| 돌보는 사람 | AWS | 나 |
| 대역폭 | 100 Gbps까지 저절로 | EC2 종류만큼 |
| 보안 그룹 | 못 붙여요 | 붙여요 |
| 포트 포워딩 | 안 돼요 | 돼요 |
| 쉬는 연결을 잊을 때 | 다시 쓰면 RST | FIN으로 닫아요 |
| 쪼개진 TCP | 버려요 | 합쳐서 넘겨요 |

**NAT가 아예 필요 없는 길**도 있어요. S3와 DynamoDB는 게이트웨이 엔드포인트로, ECR이나 SQS는 인터페이스 엔드포인트로 가면 돼요. IPv6라면 NAT 대신 송신 전용 인터넷 게이트웨이를 써요.

## 12. 실제 서비스 적용 사례

- **결제사 연동**: NAT Gateway의 Elastic IP를 결제사의 허용 목록에 올려요. AZ가 둘이면 **주소도 둘 다** 올려야 해요.
- **EKS**: 노드가 이미지를 받을 때 NAT Gateway를 지나요. 이미지가 크고 자주 배포하면 처리 요금이 불어나서 ECR용 엔드포인트를 놓아요.
- **개발 계정**: NAT Gateway 하나를 같이 써요. AZ가 멈추면 개발도 멈추지만 한 달 요금이 절반이에요.

## 13. 장애 상황과 해결 방법

### 13.1 한가한 뒤의 첫 결제만 실패해요

**상황**: 낮에는 멀쩡한데, 새벽에 10분쯤 요청이 없다가 온 결제가 `Connection reset`으로 실패해요. 다시 누르면 돼요.

**원인**: 풀의 연결이 350초 넘게 쉬어서 NAT Gateway가 잊었어요.

**확인**: `IdleTimeoutCount`가 실패한 때와 함께 늘어요. 앱에서 뜬 패킷에 RST가 바로 돌아와요.

**임시 해결**: 연결에 실패했을 때만 한 번 다시 보내요. **근본 해결**: 풀에서 쉬는 연결을 1분 안에 버리게 해요. **재발 방지**: 풀의 유휴 시간이 길 위의 모든 장비보다 짧은지 점검표에 넣어요([[18-09_타임아웃의_종류|18-09 타임아웃의 종류]]).

> [!warning]- 조심할 것: 결제를 다시 보낼 때
> 요청이 상대에게 닿았는데 답만 못 받은 것일 수도 있어요. 멱등 키를 넣은 요청만 다시 보내요([[21-10_API_멱등성과_Idempotency_Key|21-10 API 멱등성과 Idempotency Key]]).

### 13.2 AZ 하나가 멈췄는데 전체 결제가 실패해요

**상황**: AZ c에 문제가 생겼어요. 로드밸런서는 AZ a로만 보내는데도 결제가 모두 실패해요.

**원인**: 비용을 줄이려고 NAT Gateway를 AZ c의 것 하나로 합쳐 뒀어요.

**확인**: AZ a 앱 서브넷의 테이블이 어느 NAT Gateway를 가리키는지, 그것이 어느 서브넷에 있는지 봐요.

**임시 해결**: AZ a에 NAT Gateway를 새로 만들고 길을 바꿔요. 결제사가 허락한 주소가 아니면 여전히 막히니 **새 주소도 등록해야** 해요. **근본 해결**: AZ마다 두거나 리전 단위로 바꾸고, 주소를 미리 모두 등록해요. **재발 방지**: AZ 하나를 멈추는 연습을 해요([[27-16_Multi-AZ와_고가용성|27-16 Multi-AZ와 고가용성]]).

### 13.3 NAT Gateway 요금이 갑자기 세 배예요

**상황**: 배포 방식을 바꾼 달부터 처리 요금이 뛰었어요.

**원인**: 로그를 S3에 바로 올리게 바꿨는데 게이트웨이 엔드포인트가 없었어요. S3로 가는 것도 NAT Gateway를 지났어요.

**확인**: NAT Gateway의 흐름 로그에서 받는 곳별로 바이트를 더해요. S3의 대역이 맨 위에 있어요.

**임시 해결과 근본 해결**: S3 게이트웨이 엔드포인트를 놓아요. 요금이 없고 테이블에 줄만 더하면 돼요. **재발 방지**: `BytesOutToDestination`에 알람을 걸고, VPC를 만드는 코드에 엔드포인트를 넣어 둬요.

## 14. 자주 하는 오해

- **"NAT Gateway가 있으니 방화벽은 됐어요."** 들어오는 것만 막아요. 감염된 서버가 **나가는 것**은 그대로 통과해요([[07-07_NAT와_방화벽의_차이|07-07 NAT와 방화벽의 차이]]).
- **"관리형이라 AZ가 멈춰도 괜찮아요."** 존 단위는 그 AZ와 함께 멈춰요.
- **"프라이빗 서브넷에 놓아야 안전해요."** 거기서는 밖으로 못 나가요.
- **"흐름 로그에 `ACCEPT`가 있으니 뚫렸어요."** 보안 그룹과 ACL을 통과했다는 뜻이에요. NAT Gateway가 그 뒤에 버려요.
- **"VPC 안의 통신도 NAT Gateway를 지나요."** `local`이 더 좁아서 바로 가요.

## 15. 실습

**환경**: [[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]]의 작은 AWS예요.

**준비: 우리 VPC를 켜요.** 앱 `app-a`와 `app-c`는 저마다 자기 AZ의 NAT Gateway를 써요.

```bash
cd _examples/27-01 && . ./lib.sh && up && shop
```

**나가기: 결제사는 NAT Gateway의 공인 주소를 봐요.** 흐름 로그에는 한 번 부른 것이 네 줄로 남아요.

```bash
on app-a curl -s pay.example.net; on app-c curl -s pay.example.net
flows nat-a
```

**들어오기: 답이 없고, 흐름 로그에는 `ACCEPT`가 남아요.**

```bash
clear_logs; on guest curl -s -m 1 198.51.100.30; flows nat-a; why
```

**쉬는 연결: 그냥 둔 연결은 RST를 받고, keepalive를 켠 연결은 살아 있어요.** 350초를 기다리지 않으려고 기억 시간을 3초로 줄였어요. 진짜 AWS에서는 이 값을 못 바꿔요.

```bash
on nat-a sysctl -w net.netfilter.nf_conntrack_tcp_timeout_established=3
on app-a python3 /ex/27-01/twice.py 5
on app-a python3 /ex/27-01/twice.py 5 keep
```

**NAT Instance: 검사를 꺼도, 주소를 바꾸지 않으면 인터넷 게이트웨이에 막혀요.**

```bash
AMI=$(aws ec2 describe-images --query 'Images[0].ImageId' --output text)
VM=$(aws ec2 run-instances --image-id $AMI --instance-type t4g.nano \
  --subnet-id $(of pub-a) --security-group-ids $(of lb-sg) \
  $(tagged instance nat-vm) --output text --query Instances[].InstanceId)
EIP=$(aws ec2 allocate-address --query AllocationId --output text)
aws ec2 associate-address --instance-id $VM --allocation-id $EIP \
  --query AssociationId
aws ec2 replace-route --route-table-id $(of app-a-rt) \
  --destination-cidr-block 0.0.0.0/0 --instance-id $VM
clear_logs; on app-a curl -s -m 1 pay.example.net; why
aws ec2 modify-instance-attribute --instance-id $VM --no-source-dest-check
clear_logs; on app-a curl -s -m 1 pay.example.net; why
```

**주소 바꾸기: 이제 결제사가 NAT Instance의 공인 주소를 봐요.**

```bash
on nat-vm nft -f - <<'N'
table ip n {
  chain post { type nat hook postrouting priority 100; masquerade; }
}
N
on app-a curl -s -m 1 pay.example.net
```

**인스턴스가 사라지면: 길이 `blackhole`이 돼요.** 대신할 것이 저절로 생기지 않아요.

```bash
aws ec2 terminate-instances --instance-ids $VM \
  --query 'TerminatingInstances[0].CurrentState.Name'
aws ec2 describe-route-tables --route-table-ids $(of app-a-rt) \
  --query 'RouteTables[0].Routes[].[DestinationCidrBlock,State]' \
  --output text
```

**남의 AZ에 기대기: AZ c가 멈추면 AZ a의 앱도 못 나가요. 자기 것으로 돌리면 나가요.**

```bash
aws ec2 replace-route --route-table-id $(of app-a-rt) \
  --destination-cidr-block 0.0.0.0/0 --nat-gateway-id $(of nat-c)
on app-a curl -s -m 1 pay.example.net
az c down; on app-a curl -s -m 1 pay.example.net || echo "못 나가요"
aws ec2 replace-route --route-table-id $(of app-a-rt) \
  --destination-cidr-block 0.0.0.0/0 --nat-gateway-id $(of nat-a)
on app-a curl -s -m 1 pay.example.net
```

**정리**: `down`

## 16. 핵심 요약

- NAT Gateway는 프라이빗 서버가 밖으로 나가게만 해요. 공인 주소로 바꾸는 것은 인터넷 게이트웨이예요.
- 존 단위는 AZ마다 하나씩, 라우팅 테이블도 나눠요. 리전 단위는 하나로 AZ를 따라가요.
- 350초 쉰 연결은 소리 없이 잊히고, 다시 쓰면 RST가 와요.
- 실무에서 특히: 커넥션 풀의 유휴 시간을 350초보다 짧게 해요. S3는 엔드포인트로 빼요.
- 면접에서 특히: 왜 퍼블릭 서브넷에 놓는지, 왜 AZ마다 두는지 말해요.
- 장애 분석에서 특히: `IdleTimeoutCount`는 쉬는 연결, `ErrorPortAllocation`은 포트 고갈이에요.

## 17. 이해도 검증

1. **(객관식)** 존 단위 NAT Gateway를 놓는 곳은 어디인가요?
   ① 앱의 프라이빗 서브넷 ② 데이터 서브넷 ③ 인터넷 게이트웨이로 가는 길이 있는 퍼블릭 서브넷 ④ 서브넷이 필요 없음
2. **(단답형)** 350초 넘게 쉰 연결에 다시 데이터를 보내면 NAT Gateway는 무엇을 보내나요?
3. **(단답형)** 리전 단위 NAT Gateway가 못 하는 것 하나를 적어 보세요.
4. **(계산)** AZ가 셋이고 NAT Gateway가 AZ마다 하나예요. 한 달 처리량은 2,000GB, 시간당 0.045달러, GB마다 0.045달러예요. 한 달(730시간) 요금은?
5. **(계산)** 결제사 한 곳(주소와 포트 하나)으로 동시에 12만 개를 연결해야 해요. NAT Gateway 하나에 공인 주소가 적어도 몇 개 필요한가요?
6. **(서술형)** NAT Gateway의 흐름 로그에 낯선 공인 주소의 `ACCEPT`가 많아요. 침입인가요?
7. **(동작 원리)** NAT Gateway가 있는데도 인터넷 게이트웨이가 필요한 까닭은요?
8. **(장애 분석)** 새 AZ를 더한 뒤 그 AZ의 앱만 결제사에서 403을 받아요. 다른 AZ는 멀쩡해요. 무엇을 의심하나요?
9. **(설계)** AZ 셋, 결제사 허용 목록 있음, 대부분의 전송은 S3인 서비스의 나가는 길을 설계해 보세요.

> [!success]- 정답과 해설
> 1. **놓는 곳**: 인터넷 게이트웨이로 가는 길이 있는 퍼블릭 서브넷이에요. 서브넷이 필요 없는 것은 리전 단위예요.
> 2. **쉰 연결에 보내면**: RST예요. FIN은 보내지 않아요.
> 3. **리전 단위가 못 하는 것**: 사설 NAT예요.
> 4. **한 달 요금**: 시간 요금은 0.045 × 730 × 3 = 98.55달러, 처리 요금은 0.045 × 2,000 = 90달러예요. 합쳐서 188.55달러예요.
> 5. **필요한 공인 주소**: 120,000 ÷ 55,000 = 2.18이라 3개예요.
> 6. **낯선 `ACCEPT`**: 흐름 로그는 보안 그룹과 ACL의 판단만 적어요. NAT Gateway는 안에서 먼저 연 연결의 답만 받으니 그 패킷은 버려졌어요. 앱으로 간 줄이 있는지 보면 확인돼요.
> 7. **인터넷 게이트웨이가 필요한 까닭**: NAT Gateway의 카드에는 사설 주소만 있어요. 그것을 공인 주소로 바꾸고 인터넷과 잇는 일은 인터넷 게이트웨이가 해요.
> 8. **새 AZ만 받는 403**: 새 NAT Gateway의 공인 주소가 결제사의 허용 목록에 없을 거예요.
> 9. **나가는 길 설계**: S3는 게이트웨이 엔드포인트로 빼요. 나머지는 AZ마다 NAT Gateway를 두거나 수동 모드의 리전 단위 NAT Gateway를 두고, Elastic IP를 미리 잡아 결제사에 모두 등록해요. 풀의 유휴 시간은 350초보다 짧게, `ErrorPortAllocation`에 알람을 걸어요.

## 18. 예상 기술 면접 질문

**Q1. 프라이빗 서브넷의 서버가 외부 API를 호출하는 경로를 설명해 주세요.**

- 답변: 서버가 속한 서브넷의 라우팅 테이블에서 기본 경로가 NAT Gateway를 가리켜요. NAT Gateway는 퍼블릭 서브넷에 있고, 출발지 주소와 포트를 자기 사설 주소와 빈 포트로 바꾼 뒤 상태를 기록해요. 그 패킷은 퍼블릭 서브넷의 기본 경로를 따라 인터넷 게이트웨이로 가고, 거기서 Elastic IP로 1:1 변환돼요. 응답은 역순으로 돌아와요. 외부에서 시작한 연결은 기록이 없어 버려져요.
- 꼬리 질문: 서버의 보안 그룹에 응답을 위한 인바운드 규칙이 필요한가요? (아니요. 보안 그룹은 상태를 기억해서 나간 연결의 응답을 허용해요.)

**Q2. 간헐적으로 외부 API의 첫 호출만 Connection reset이 나요. 원인을 어떻게 좁히나요?**

- 답변: 실패 직전에 그 연결이 얼마나 쉬었는지를 봐요. NAT Gateway의 유휴 시간인 350초를 넘긴 연결에서만 나면 풀에 남은 낡은 연결이 원인이에요. `IdleTimeoutCount` 지표와 패킷의 RST로 확인해요. 클라이언트 풀의 유휴 제거 시간을 줄이거나 keepalive를 켜고, 멱등한 요청만 한 번 재시도해요.
- 꼬리 질문: 상대 서버의 keep-alive 시간이 더 짧으면요? (상대가 먼저 닫으니 풀의 유휴 시간을 그보다도 짧게 잡아야 해요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 주소가 바뀌는 자리, 흐름 로그의 네 줄, 쉬는 연결의 RST, NAT Instance를 만드는 차례는 작은 AWS에서 직접 봤어요. 그 안의 NAT Gateway는 리눅스의 NAT에 AWS 문서의 규칙(350초, RST, 밖에서 온 것은 버림)을 넣은 흉내예요. **리전 단위 NAT Gateway, 대역폭, 한도는 문서로만 확인했고, 진짜 계정에서는 실행하지 않았어요.** 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Amazon VPC: NAT gateway basics](https://docs.aws.amazon.com/vpc/latest/userguide/nat-gateway-basics.html): 대역폭, 55,000개, MTU, 보안 그룹과 ACL
- [Amazon VPC: Regional NAT gateways](https://docs.aws.amazon.com/vpc/latest/userguide/nat-gateways-regional.html): 자동과 수동 모드, 최대 60분, AZ마다 주소 32개
- [Introducing Amazon VPC NAT Gateway](https://aws.amazon.com/about-aws/whats-new/2015/12/introducing-amazon-vpc-nat-gateway-a-managed-nat-service): 2015년 12월 17일
- [AWS NAT Gateway now supports regional availability](https://aws.amazon.com/about-aws/whats-new/2025/11/aws-nat-gateway-regional-availability): 나온 때
- [Amazon VPC: Troubleshoot NAT gateways](https://docs.aws.amazon.com/vpc/latest/userguide/nat-gateway-troubleshooting.html): 350초와 RST, 조각난 패킷
- [Amazon VPC: Compare NAT gateways and NAT instances](https://docs.aws.amazon.com/vpc/latest/userguide/vpc-nat-comparison.html): 둘의 차이
- [Amazon VPC: NAT gateway metrics](https://docs.aws.amazon.com/vpc/latest/userguide/metrics-dimensions-nat-gateway.html): `IdleTimeoutCount`, `ErrorPortAllocation`
- [Amazon VPC: Work with NAT instances](https://docs.aws.amazon.com/vpc/latest/userguide/work-with-nat-instances.html): masquerade와 검사 끄기
- [Amazon VPC: NAT gateway use cases](https://docs.aws.amazon.com/vpc/latest/userguide/nat-gateway-scenarios.html): 사설 NAT Gateway로 겹친 주소 잇기
- [AWS re:Post: Analyze inbound traffic to NAT gateways](https://repost.aws/knowledge-center/vpc-analyze-inbound-traffic-nat-gateway): 흐름 로그의 `ACCEPT`가 뜻하는 것
- [Amazon VPC pricing](https://aws.amazon.com/vpc/pricing/): 오하이오의 요금 예시, 리전 단위의 AZ별 계산
