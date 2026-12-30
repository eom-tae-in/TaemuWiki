---
id: "27-05"
title: "ENI와 Elastic IP와 EC2 네트워크"
part: "27 AWS 클라우드 네트워크"
status: 초안
verified: 2026-12-25
lab: "작은 AWS(moto 5.2.7, AWS CLI 1.46), Ubuntu 24.04의 네트워크 공간"
tags: [network]
aliases: [ENI, Elastic Network Interface, 탄력적 네트워크 인터페이스, Elastic IP, EIP, 탄력적 IP, 인스턴스 대역폭, 네트워크 크레딧, ENA]
---

# 27-05. ENI와 Elastic IP와 EC2 네트워크

**서버를 껐다 켰을 뿐인데 왜 아무도 접속하지 못할까요?**

> **한 문장 답**: 서버가 쓰던 바깥 주소는 **빌린 것**이라, 끌 때 돌려주고 켤 때 다른 것을 받았어요.

![[네트워크_27-05_대표.svg]]

**기억할 세 줄**

1. 주소와 보안 그룹은 서버가 아니라 **네트워크 카드(ENI)** 에 붙어요.
2. 바깥 주소가 안 바뀌어야 하면 **Elastic IP**를 쓰거나, 로드밸런서와 DNS 이름을 써요.
3. 서버의 속도에는 한도가 여럿 있어요. **연결 하나의 한도, 잠깐의 속도, DNS로 묻는 수**예요.

## 0. 학습 정보

- **목표**
  - EC2의 주소 가운데 무엇이 언제 바뀌는지 말해요.
  - 고장 난 서버 대신 예비 서버가 같은 주소를 받게 해요.
  - "CPU는 한가한데 느린" 서버에서 어느 네트워크 한도에 걸렸는지 찾아요.
- **선행 지식**: [[07-01_NAT의_등장_배경과_종류|07-01 NAT의 등장 배경과 종류]], [[27-02_VPC와_서브넷_설계|27-02 VPC와 서브넷 설계]], [[27-03_라우팅_테이블과_Internet_Gateway|27-03 라우팅 테이블과 Internet Gateway]]
- **난이도**: 보통
- **관련 장**: [[04-11_MTU와_Jumbo_Frame|04-11 MTU와 Jumbo Frame]], [[11-04_DNS_캐시의_층|11-04 DNS 캐시의 층]], [[24-12_sysctl과_ethtool|24-12 sysctl과 ethtool]], [[27-06_Security_Group과_Network_ACL|27-06 Security Group과 Network ACL]], [[27-13_EC2와_ECS와_EKS의_네트워크|27-13 EC2와 ECS와 EKS의 네트워크]], [[27-17_네트워크_비용|27-17 네트워크 비용]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| ENI에 붙는 것 | 2 | 2 | 5 | 3 | 3 |
| 빌린 공인 주소와 Elastic IP | 2 | 3 | 4 | 4 | 4 |
| 인스턴스 대역폭 | 3 | 3 | 5 | 2 | 5 |
| DNS 초당 1,024개 | 2 | 5 | 4 | 2 | 5 |

## 1. 한 문장 정의

- **ENI(Elastic Network Interface)는** VPC 안의 가상 네트워크 카드예요. 주소와 보안 그룹을 들고 있어요.
- **Elastic IP는** 내가 놓아줄 때까지 내 계정에 남아 있는 공인 IPv4 주소예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 회사의 책상과 전화
> 책상(ENI)에는 내선 번호(사설 주소)와 출입 권한(보안 그룹)이 붙어 있어요. 직원(서버)이 아파서 못 나오면 다른 직원이 그 책상에 앉아 같은 번호로 전화를 받아요. 바깥 번호는 매일 아침 **공용 전화**를 빌려 쓸 수도 있고(빌린 공인 주소), 내 이름으로 **번호를 사 둘** 수도 있어요(Elastic IP).

**비유와 다른 점**: 처음부터 붙어 있는 책상(기본 ENI)은 직원에게서 **떼어 낼 수 없어요.** 옮길 수 있는 것은 따로 만들어 붙인 책상이에요.

## 3. 등장 배경

물리 서버는 랜카드를 꽂고 주소를 손으로 적었어요. 서버가 고장 나면 새 서버에 같은 주소를 적고, 주변 장비가 옛 MAC 주소를 잊을 때까지 기다려야 했어요([[04-06_ARP의_동작_원리|04-06 ARP의 동작 원리]]).

클라우드에서는 카드를 **서버와 따로 있는 자원**으로 만들었어요. 카드를 옮기면 주소, MAC, 보안 그룹이 함께 따라가요. 라우팅 테이블이나 DNS를 고칠 필요가 없어요.

공인 IPv4 주소는 세계에서 모자라요. 그래서 2024년 2월부터 AWS는 **모든 공인 IPv4 주소**에 요금을 받아요. 쓰고 있든 놀고 있든 시간당 0.005달러예요.

## 4. 핵심 개념

### 4.1 주소는 카드에 붙어요

![[네트워크_27-05_카드.svg]]

EC2만 카드를 갖는 것이 아니에요. **VPC 안에 주소가 있는 것은 모두** 카드가 있어요. RDS, 로드밸런서, NAT Gateway, 인터페이스 엔드포인트도 그래요. 그래서 "이 `10.0.0.50`이 누구지?"는 카드를 찾으면 풀려요.

- 카드는 **한 서브넷, 한 AZ**에 속해요. 다른 AZ의 서버에는 못 붙여요.
- 카드 하나에 사설 주소를 여러 개 넣을 수 있어요. 더한 주소는 **운영체제에도 알려 줘야** 써져요.
- AWS 서비스가 만든 카드는 볼 수는 있지만 고치거나 지울 수 없어요.

### 4.2 빌린 주소와 내 주소

| | 빌린 공인 주소 | Elastic IP | 사설 주소 |
|---|---|---|---|
| 다시 부팅(reboot) | 그대로 | 그대로 | 그대로 |
| 껐다 켜기(stop, start) | **바뀌어요** | 그대로 | 그대로 |
| 없애기(terminate) | 돌려줘요 | 계정에 남아요 | 카드와 함께 사라져요 |
| 남에게 옮기기 | 못 해요 | 돼요 | 카드나 보조 주소로 돼요 |
| 요금 | 시간당 0.005달러 | 시간당 0.005달러 | 없음 |

서버를 없앤 뒤에도 Elastic IP는 남아서 **요금이 계속 나와요.** 한 달(730시간)에 하나마다 3.65달러예요. 안 쓰면 `release-address`로 놓아줘요.

### 4.3 고장 나면 주소를 예비 서버로 옮겨요

![[네트워크_27-05_옮기기.svg]]

`198.51.100.20`을 예비 서버로 옮기자 손님은 같은 주소로 바로 예비 서버를 만났어요. DNS를 안 고치니 캐시가 비기를 기다리지 않아요.

- **이미 이어진 연결은 끊겨요.** 새 서버는 그 연결을 모르니까요.
- Elastic IP는 **다른 AZ로도** 옮길 수 있어요. 카드를 통째로 옮기는 것은 같은 AZ 안에서만 돼요.
- 다른 카드에 붙어 있던 것을 가져올 때는 `--allow-reassociation`이 필요해요. 없으면 거절당해요.

웹 서비스라면 이렇게 옮기기보다 **로드밸런서**를 앞에 두는 편이 나아요([[27-11_ALB와_NLB의_Target_Group|27-11 ALB와 NLB의 Target Group]]). 주소를 옮기는 방법은 로드밸런서를 못 쓰는 프로그램이나 NAT Instance에 어울려요.

### 4.4 연결 하나는 서버보다 먼저 막혀요

EC2의 연결 하나는 **5 Gbps**가 한도예요. 100 Gbps짜리 서버를 사도 파일 하나를 연결 하나로 보내면 그대로예요.

![[네트워크_27-05_연결_수.svg]]

1초에 5MB와 12MB로 줄여서 흉내 낸 거예요. 연결을 둘로 나누면 두 배가 되지만, **서버 전체의 한도**에 닿으면 더 나눠도 안 빨라져요. 그래서 S3의 멀티파트 업로드처럼 큰 파일은 조각을 나눠 함께 보내요([[21-09_대용량_파일과_스트리밍|21-09 대용량 파일과 스트리밍]]).

| 두 서버가 | 연결 하나의 한도 |
|---|---|
| 보통 | 5 Gbps |
| 같은 클러스터 배치 그룹 | 10 Gbps |
| 같은 AZ에서 ENA Express를 켬 | 25 Gbps |

인터넷 게이트웨이로 나가는 것은 더 좁아요. 32개보다 적은 vCPU의 서버는 **모두 더해 5 Gbps**예요.

### 4.5 "최대 10 Gbps"는 잠깐이에요

![[네트워크_27-05_크레딧.svg]]

vCPU가 16개 이하인 서버의 이름표에는 "최대(Up to)"가 붙어요. 평소에 덜 쓴 만큼 **네트워크 크레딧**이 쌓이고, 그것을 쓰는 동안만 빨라요. 보통 5분에서 60분이에요.

막 켠 서버는 크레딧이 가득해요. 그래서 **10분짜리 부하 시험은 통과하고, 두 시간짜리 백업은 중간에 느려져요.**

### 4.6 DNS로는 1초에 1,024개까지만 물어요

카드 하나가 VPC의 DNS 서버로 보낼 수 있는 패킷은 **1초에 1,024개**예요. 늘려 달라고 할 수도 없어요. 1초 동안 물어본 결과예요.

| 물은 수 | 답 | 사라진 것 |
|---|---|---|
| 1,000 | 1,000 | 0 |
| 3,000 | 1,087 | **1,913** |

넘친 것은 **소리 없이 사라져요.** 프로그램은 몇 초 기다렸다가 `UnknownHostException`을 내요. DB도 DNS도 멀쩡해서 찾기 어려워요.

이름을 기억하지 않고 요청마다 묻는 프로그램, 짧은 TTL, 여러 컨테이너가 한 카드를 쓰는 노드가 만나면 쉽게 넘어요. **서버 안에 DNS 캐시**를 두면 돼요([[11-04_DNS_캐시의_층|11-04 DNS 캐시의 층]]).

> [!note]- 더 깊이: 같은 한도를 함께 쓰는 것들
> 이 1,024개는 DNS만의 몫이 아니에요. 인스턴스의 정보를 알려 주는 `169.254.169.254`, 시계를 맞추는 `169.254.169.123`으로 가는 것까지 **모두 더한 수**예요. 내가 따로 띄운 DNS 서버로 가는 것은 세지 않아요.

## 5. 내부 구조

서버의 네트워크 한도는 따로따로 있어요. **ENA**(EC2의 네트워크 드라이버)가 어느 것에 걸렸는지 세어 줘요.

| 한도 | 걸리면 늘어나는 수 | 흔한 까닭 |
|---|---|---|
| 들어오는 대역폭 | `bw_in_allowance_exceeded` | 큰 파일 받기 |
| 나가는 대역폭 | `bw_out_allowance_exceeded` | 백업, 큰 응답 |
| 초당 패킷 수 | `pps_allowance_exceeded` | 작은 메시지가 아주 많음 |
| 기억하는 연결 수 | `conntrack_allowance_exceeded` | 연결을 재사용하지 않음 |
| DNS와 메타데이터 | `linklocal_allowance_exceeded` | DNS 캐시가 없음 |

모두 **드라이버가 켜진 뒤로 쌓인 수**예요. 값이 아니라 늘어나는지를 봐요.

보안 그룹은 연결을 기억해요([[27-06_Security_Group과_Network_ACL|27-06 Security Group과 Network ACL]]). 그래서 기억할 수 있는 연결 수에도 끝이 있어요. Nitro v6부터는 쉬는 TCP 연결을 기본 **350초** 뒤에 잊어요. 그 전 세대의 432,000초(5일)와 크게 달라서, 서버를 새 세대로 바꾼 뒤 쉬던 연결이 끊길 수 있어요.

**MTU**는 VPC 안에서 9,001바이트까지예요. 인터넷 게이트웨이와 VPN을 지나는 것은 1,500바이트예요([[04-11_MTU와_Jumbo_Frame|04-11 MTU와 Jumbo Frame]]).

## 6. 내부 동작 원리

Elastic IP를 옮길 때 일어나는 일이에요.

1. `associate-address`가 인터넷 게이트웨이의 짝을 `198.51.100.20 ↔ 10.0.1.60`으로 바꿔요.
2. 손님이 보낸 새 SYN은 받는 곳이 `10.0.1.60`으로 바뀌어 예비 서버로 가요.
3. 옛 연결의 패킷도 예비 서버로 가요. 예비 서버에는 그런 연결이 없어서 버려지거나 RST가 돌아와요.
4. 옛 서버가 먼저 거는 연결은 이제 공인 주소가 없어 밖으로 못 나가요.

서버 안의 설정은 하나도 안 바뀌어요. 짝은 게이트웨이에만 있으니까요([[27-03_라우팅_테이블과_Internet_Gateway|27-03 라우팅 테이블과 Internet Gateway]]).

## 7. 시각화

느린 서버에서 어느 한도인지 찾는 순서예요.

```mermaid
flowchart TB
    A{"ethtool -S에서<br>늘어나는 것이 있나요?"}
    A -->|"linklocal"| B["DNS 캐시를 둬요"]
    A -->|"conntrack"| C["연결을 재사용하고<br>쉬는 시간을 줄여요"]
    A -->|"bw 또는 pps"| D{"켠 지 얼마 뒤부터<br>느려졌나요?"}
    D -->|"네"| D1["크레딧이 다했어요<br>더 큰 서버로 바꿔요"]
    D -->|"처음부터"| D2["한도가 작아요<br>서버를 늘려요"]
    A -->|"없음"| E["연결 하나의 한도나<br>서버 밖을 봐요"]
```

## 8. 실제 데이터 예시

`describe-instance-types`로 본 서버 종류별 한도예요.

| 종류 | 이름표 | 계속 낼 수 있는 속도 | 카드 수 | 카드마다 IPv4 |
|---|---|---|---|---|
| `c5.large` | 최대 10 Gbps | 0.75 Gbps | 3 | 10 |
| `c5.4xlarge` | 최대 10 Gbps | 5 Gbps | 8 | 30 |
| `c5.9xlarge` | 12 Gbps | 12 Gbps | 8 | 30 |

이름표가 같은 `c5.large`와 `c5.4xlarge`의 **계속 낼 수 있는 속도는 6.7배** 차이예요. 콘솔에는 이 값이 안 보여요.

**계산(백업은 얼마나 걸릴까요)**: `c5.large`에서 500GB를 내보내요. 크레딧으로 처음 10분은 5 Gbps(연결 하나의 한도)를 내고, 그 뒤 0.75 Gbps로 떨어진다고 해요.

```text
전체             500GB × 8비트            = 4,000기가비트
처음 10분         5 Gbps × 600초           = 3,000기가비트
남은 것           1,000기가비트 ÷ 0.75     = 약 1,333초
합계              600초 + 1,333초          = 약 32분
```

크레딧이 하나도 없었다면 4,000 ÷ 0.75 = 약 89분이에요. 같은 백업이 날마다 다르게 걸리는 까닭이에요.

## 9. 실제 코드 및 설정 예시

**명령: 이 주소가 누구의 것인지 찾아요.** 흐름 로그에서 모르는 주소를 봤을 때 써요.

```bash
aws ec2 describe-network-interfaces \
  --filters Name=addresses.private-ip-address,Values=10.0.0.50 --query \
  'NetworkInterfaces[].[Description,InterfaceType,Attachment.InstanceId]'
```

**명령: Elastic IP를 예비 서버로 옮겨요.** `eipalloc-…`은 주소의 할당 아이디, `eni-…`는 예비 서버의 카드예요.

```bash
aws ec2 associate-address --allocation-id eipalloc-… \
  --network-interface-id eni-… --allow-reassociation
```

**명령: 놀고 있는 Elastic IP를 찾아요.** 요금만 나가는 주소예요.

```bash
aws ec2 describe-addresses \
  --query 'Addresses[?AssociationId==null].[PublicIp,AllocationId]'
```

**명령: 서버 안에서 한도에 걸린 수를 봐요.** EC2의 리눅스에서만 나와요. 여기서는 실행하지 않았어요.

```bash
ethtool -S eth0 | grep allowance
```

**설정: 리눅스에 DNS 캐시를 둬요.** `systemd-resolved`를 쓰는 서버는 이미 켜져 있기도 해요. `/etc/resolv.conf`가 `127.0.0.53`을 가리키면 캐시를 거치는 거예요.

```bash
resolvectl statistics | grep -A3 Cache
```

## 10. 장점과 단점

| 바깥에서 부르는 방법 | 좋은 점 | 나쁜 점 |
|---|---|---|
| 빌린 공인 주소 | 바로 써요 | 껐다 켜면 바뀌어요 |
| Elastic IP | 고정이고 옮길 수 있어요 | 리전마다 기본 5개, 안 써도 요금 |
| 로드밸런서와 DNS 이름 | 여러 서버로 나누고 저절로 피해요 | 로드밸런서 요금, 주소가 바뀔 수 있음 |

## 11. 관련 기술과 비교

| | ENI 옮기기 | 보조 사설 주소 옮기기 | Elastic IP 옮기기 |
|---|---|---|---|
| 따라가는 것 | 모든 주소, MAC, 보안 그룹 | 그 주소 하나 | 공인 주소 |
| AZ를 넘기 | 못 해요 | 못 해요 | 돼요 |
| 서버 안의 설정 | 새 카드로 보여요 | 주소를 적어야 해요 | 안 바꿔요 |

회사 안의 이중화 도구인 keepalived는 주소를 옮긴 뒤 **ARP로 알려요**([[04-07_ARP의_변형과_보안|04-07 ARP의 변형과 보안]]). VPC에서는 ARP로 알려도 소용이 없고 **AWS의 API**로 옮겨야 해요.

## 12. 실제 서비스 적용 사례

- **메일 서버**: 상대가 주소의 평판을 봐서 Elastic IP를 써요.
- **대용량 전송**: 연결을 여러 개로 나누거나, 같은 배치 그룹에 두거나, ENA Express를 켜요.
- **쿠버네티스 노드**: 노드 하나의 Pod들이 카드의 DNS 한도를 나눠 써요. 그래서 노드마다 캐시(NodeLocal DNSCache)를 둬요([[26-07_CoreDNS와_서비스_탐색|26-07 CoreDNS와 서비스 탐색]]).

## 13. 장애 상황과 해결 방법

### 13.1 서버를 껐다 켠 뒤 접속이 안 돼요

**상황**: 서버 종류를 바꾸려고 잠깐 껐다 켰어요. 서버 안은 멀쩡한데 도메인으로 접속이 안 돼요.

**원인**: 도메인의 A 레코드가 **옛 공인 주소**를 가리켜요. 그 주소는 이미 돌려줬어요.

**확인**: `dig`가 알려 주는 주소와 `describe-instances`의 공인 주소를 견줘요.

**임시 해결**: A 레코드를 새 주소로 고쳐요. TTL만큼은 옛 주소로 가는 손님이 남아요. **근본 해결**: 로드밸런서를 앞에 두고 별칭 레코드로 가리켜요([[27-10_Route_53과_CloudFront와_Global_Accelerator|27-10 Route 53과 CloudFront와 Global Accelerator]]). **재발 방지**: 인스턴스의 공인 주소를 적은 DNS 레코드와 허용 목록을 찾아 없애요.

> [!warning]- 조심할 것: 돌려준 주소는 남이 받아요
> 옛 주소를 가리키는 DNS 레코드를 남겨 두면, 그 주소를 받은 **다른 사람의 서버**로 내 손님이 가요. 서버를 없앨 때 레코드도 함께 지워요.

### 13.2 바쁠 때만 `UnknownHostException`이 나요

**상황**: 점심에 요청이 몰리면 몇몇 요청이 5초쯤 멈췄다가 DB의 이름을 못 찾았다고 실패해요.

**원인**: 연결을 요청마다 새로 맺으면서 그때마다 이름을 물었어요. 카드의 1초 1,024개를 넘었어요.

**확인**: `linklocal_allowance_exceeded`가 그 시간에 늘어요.

**임시 해결**: 서버를 늘려 카드마다 묻는 수를 줄여요. **근본 해결**: 연결을 재사용하고 DNS 캐시를 켜요. **재발 방지**: 이 수를 수집해서 0보다 커지면 알려요.

### 13.3 부하 시험은 통과했는데 행사 30분 뒤부터 느려요

**상황**: 이미지 서버가 처음에는 빨랐는데 30분 뒤부터 응답이 다섯 배 느려요. CPU는 20%예요.

**원인**: "최대 10 Gbps"를 믿고 작은 서버를 썼어요. 크레딧이 다해서 0.75 Gbps로 돌아왔어요.

**확인**: `NetworkOut`이 어느 순간부터 **평평한 선**이 되고, `bw_out_allowance_exceeded`가 늘어요.

**임시 해결**: 서버를 더 띄워 나눠요. **근본 해결**: 계속 낼 수 있는 속도로 크기를 정하고, 이미지는 CDN으로 옮겨요([[16-07_CDN의_구조|16-07 CDN의 구조]]). **재발 방지**: 부하 시험을 크레딧이 다할 만큼, 한 시간 넘게 돌려요.

## 14. 자주 하는 오해

- **"Elastic IP는 쓰고 있으면 공짜예요."** 2024년 2월부터는 써도 요금이 나와요.
- **"다시 부팅하면 공인 주소가 바뀌어요."** 다시 부팅은 그대로예요. 껐다 켤 때 바뀌어요.
- **"큰 서버면 파일 하나도 빨리 가요."** 연결 하나의 한도는 그대로예요.
- **"보안 그룹은 서버에 붙어요."** 카드에 붙어요. 카드가 둘이면 서로 다를 수 있어요.
- **"CloudWatch에 여유가 있으니 한도에 안 걸렸어요."** 1분 평균이라 짧은 순간의 폭주는 안 보여요. ENA의 수를 봐요.

## 15. 실습

**환경**: [[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]]의 작은 AWS예요.

**준비: 우리 VPC를 켜고, 공인 주소를 빌리는 서버 `blog`를 띄워요.**

```bash
cd _examples/27-01 && . ./lib.sh && up && shop
AMI=$(aws ec2 describe-images --query 'Images[0].ImageId' --output text)
VM=$(aws ec2 run-instances --image-id $AMI --instance-type t4g.nano \
  --subnet-id $(of pub-a) --security-group-ids $(of lb-sg) \
  --associate-public-ip-address $(tagged instance blog) \
  --output text --query Instances[].InstanceId)
seen() { aws ec2 describe-instances --instance-ids $VM --output text \
  --query 'Reservations[].Instances[].[PrivateIpAddress,PublicIpAddress]'; }
```

**껐다 켜기: 사설 주소는 그대로고 공인 주소만 바뀌어요.** 결제사가 보는 주소도 바뀌어요.

```bash
seen; on blog curl -s pay.example.net
aws ec2 stop-instances --instance-ids $VM \
  --query StoppingInstances[].InstanceId
seen
aws ec2 start-instances --instance-ids $VM \
  --query StartingInstances[].InstanceId
seen; on blog curl -s pay.example.net
```

**예비 서버: 다른 AZ에 `spare`를 만들고 Elastic IP를 옮겨요.** 그냥 옮기면 거절당하고, 허락을 붙이면 옮겨져요.

```bash
aws ec2 create-network-interface --subnet-id $(of pub-c) \
  --groups $(of lb-sg) --private-ip-address 10.0.1.60 \
  $(tagged network-interface spare) --query NetworkInterface.PrivateIpAddress
aws ec2 create-tags --resources $(of spare) --tags Key=Serve,Value=80
A=$(aws ec2 describe-addresses --public-ips 198.51.100.20 --output text \
  --query Addresses[].AllocationId)
on guest curl -s 198.51.100.20
aws ec2 associate-address --allocation-id $A \
  --network-interface-id $(of spare)
aws ec2 associate-address --allocation-id $A --query AssociationId \
  --network-interface-id $(of spare) --allow-reassociation
on guest curl -s 198.51.100.20
```

**DNS 한도: 1초에 1,000번은 모두 답이 오고, 3,000번은 3분의 1만 와요.** `ena`는 진짜 서버의 `ethtool -S` 대신이에요.

```bash
on app-a python3 /ex/27-01/ask.py 1000; ena app-a
sleep 1; on app-a python3 /ex/27-01/ask.py 3000; ena app-a
```

**연결 하나의 한도: DB가 보내는 속도를 연결마다 5MB, 모두 더해 12MB로 막아요.** 연결을 늘리면 빨라지다가 멈춰요.

```bash
speed db 5 12
for n in 1 2 4 8; do on app-a python3 /ex/27-01/many.py 24 $n; done
```

**서버 종류: "최대 10 Gbps"의 계속 낼 수 있는 속도를 봐요.**

```bash
aws ec2 describe-instance-types --instance-types c5.large c5.4xlarge \
  --output text --query 'InstanceTypes[].[InstanceType,
  NetworkInfo.NetworkPerformance,
  NetworkInfo.NetworkCards[0].BaselineBandwidthInGbps]'
```

**정리**: `down`

## 16. 핵심 요약

- 주소, 보안 그룹, MAC은 ENI에 붙어요. ENI는 한 AZ에 속해요.
- 빌린 공인 주소는 껐다 켜면 바뀌어요. Elastic IP는 내가 놓아줄 때까지 그대로예요.
- 한도는 연결 하나, 서버 전체, 크레딧, 초당 패킷, 기억하는 연결, DNS로 나뉘어요.
- 실무에서 특히: 서버 크기를 "최대" 속도가 아니라 계속 낼 수 있는 속도로 골라요.
- 면접에서 특히: 껐다 켤 때 무엇이 바뀌는지와 Elastic IP의 요금을 말해요.
- 장애 분석에서 특히: `ethtool -S`의 `allowance_exceeded`가 늘어나는지 봐요.

## 17. 이해도 검증

1. **(객관식)** EC2를 껐다 켰을 때 바뀌는 것은 무엇인가요?
   ① 사설 주소 ② Elastic IP ③ 자동으로 받은 공인 주소 ④ 보안 그룹
2. **(단답형)** 카드 하나가 VPC의 DNS 서버로 보낼 수 있는 초당 패킷 수는?
3. **(단답형)** 다른 카드에 붙은 Elastic IP를 가져올 때 필요한 옵션은?
4. **(계산)** 계정에 Elastic IP가 12개 있고 그중 5개가 놀고 있어요. 한 달(730시간)에 놀고 있는 주소가 내는 요금은?
5. **(계산)** 노드 하나에 Pod 40개가 있고, Pod마다 1초에 요청 10개를 처리하며 요청마다 이름을 4번 물어요. DNS 한도를 넘나요?
6. **(서술형)** 100 Gbps 서버 두 대 사이에서 파일 하나를 복사했더니 5 Gbps밖에 안 나와요. 까닭과 해결을 적어 보세요.
7. **(동작 원리)** Elastic IP를 옮긴 뒤 이미 이어진 연결이 끊기는 까닭은요?
8. **(장애 분석)** 서버를 Nitro v6 세대로 바꾼 뒤, 10분에 한 번 말하는 연결이 자꾸 끊겨요. 무엇을 의심하나요?
9. **(설계)** 상대 회사가 주소 두 개만 허락해 줘요. 서버가 늘었다 줄었다 하는 서비스는 나가는 길과 들어오는 길을 어떻게 만들까요?

> [!success]- 정답과 해설
> 1. **껐다 켤 때 바뀌는 것**: 자동으로 받은 공인 주소예요.
> 2. **DNS 한도**: 1,024개예요. 메타데이터와 시간 서버로 가는 것까지 더한 수예요.
> 3. **가져오는 옵션**: `--allow-reassociation`이에요.
> 4. **노는 주소의 요금**: 5 × 0.005 × 730 = 18.25달러예요. 쓰고 있는 7개도 같은 값을 따로 내요.
> 5. **노드의 DNS**: 40 × 10 × 4 = 1,600번이라 1,024를 넘어요. 노드에 DNS 캐시를 둬요.
> 6. **파일 하나의 5 Gbps**: 연결 하나의 한도가 5 Gbps예요. 여러 연결로 나누거나, 같은 클러스터 배치 그룹에 두거나, 같은 AZ라면 ENA Express를 켜요.
> 7. **끊기는 옛 연결**: 옛 연결의 상태는 옛 서버의 메모리에 있어요. 패킷은 새 서버로 가는데 거기에는 그 연결이 없어요.
> 8. **새 세대에서 끊김**: Nitro v6는 쉬는 TCP 연결을 기본 350초 뒤에 잊어요. 10분은 600초라 넘어요. keepalive를 5분보다 짧게 켜거나 이 시간을 늘려요.
> 9. **주소 두 개로**: 나가는 길은 AZ 둘의 NAT Gateway에 Elastic IP를 하나씩 붙여요. 들어오는 길은 고정 주소를 가질 수 있는 NLB에 붙여요. 서버의 수는 주소와 상관없어져요.

## 18. 예상 기술 면접 질문

**Q1. EC2의 퍼블릭 IP와 Elastic IP의 차이를 설명해 주세요.**

- 답변: 자동 할당된 퍼블릭 IP는 Amazon의 풀에서 빌린 것이라 인스턴스를 중지하면 반환되고 시작할 때 새로 받아요. Elastic IP는 계정에 할당된 고정 주소라 연결을 풀어도 남고 다른 인스턴스로 옮길 수 있어요. 둘 다 인터넷 게이트웨이의 1:1 NAT으로 사설 주소에 매핑되고, 2024년 2월부터 사용 여부와 상관없이 요금이 나와요. 웹 서비스라면 Elastic IP보다 로드밸런서의 DNS 이름을 쓰는 편이 좋아요.
- 꼬리 질문: 허용 목록 때문에 들어오는 주소를 고정해야 한다면요? (NLB에 AZ마다 Elastic IP를 붙이거나 Global Accelerator의 고정 주소를 써요.)

**Q2. CPU와 메모리는 여유가 있는데 EC2의 응답이 느려요. 네트워크 쪽에서 무엇을 보나요?**

- 답변: ENA 드라이버의 `allowance_exceeded` 지표부터 봐요. 대역폭, 초당 패킷, 연결 추적, 링크 로컬 가운데 무엇이 늘어나는지로 갈려요. 작은 인스턴스라면 크레딧이 소진돼 기준 대역폭으로 돌아왔는지 `NetworkOut` 그래프가 평평해진 때를 봐요. 지표가 모두 0인데 큰 전송만 느리면 단일 흐름 5 Gbps 한도예요.
- 꼬리 질문: 링크 로컬 지표가 늘면요? (DNS 질의가 초당 1,024패킷을 넘은 것이니 로컬 캐시를 두고 연결을 재사용해요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 껐다 켤 때 바뀌는 주소, Elastic IP를 옮긴 결과, 1초 1,024개를 넘긴 DNS, 연결 수에 따른 속도는 작은 AWS에서 직접 봤어요. **DNS와 속도의 한도는 AWS 문서의 규칙을 그대로 넣은 흉내**이고, 속도는 문서의 값을 크게 줄여 썼어요. 크레딧과 ENA의 수는 문서로만 확인했고 **진짜 계정에서는 실행하지 않았어요.** 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Amazon EC2: Elastic network interfaces](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/using-eni.html): 카드에 붙는 것, 기본 카드는 못 뗌
- [Amazon EC2: Scenarios for network interfaces](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/scenarios-enis.html): 예비 서버로 카드 옮기기
- [Amazon EC2: IP addressing](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/using-instance-addressing.html): 끌 때 돌려주고 켤 때 새로 받는 주소
- [Amazon EC2: Elastic IP addresses](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/elastic-ip-addresses-eip.html): 요금, 기본 5개
- [New AWS public IPv4 address charge](https://aws.amazon.com/blogs/aws/new-aws-public-ipv4-address-charge-public-ip-insights/): 2024년 2월, 시간당 0.005달러
- [Amazon EC2: Instance network bandwidth](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/ec2-instance-network-bandwidth.html): 연결 하나의 한도, 크레딧, `c5`의 표
- [Amazon EC2: Monitor network performance for ENA](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/monitoring-network-performance-ena.html): `allowance_exceeded`의 뜻
- [Amazon EC2: Security group connection tracking](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/security-group-connection-tracking.html): Nitro v6의 350초
- [Amazon EC2: Network MTU](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/network_mtu.html): 9,001과 1,500바이트
- [Amazon VPC: DNS concepts](https://docs.aws.amazon.com/vpc/latest/userguide/AmazonDNS-concepts.html): 1초 1,024개
