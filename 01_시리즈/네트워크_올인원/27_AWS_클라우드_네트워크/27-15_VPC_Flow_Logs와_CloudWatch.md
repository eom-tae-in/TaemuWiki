---
id: "27-15"
title: "VPC Flow Logs와 CloudWatch"
part: "27 AWS 클라우드 네트워크"
status: 초안
verified: 2026-12-25
lab: "작은 AWS(moto 5.2.7, AWS CLI 1.46), Ubuntu 24.04의 네트워크 공간"
tags: [network]
aliases: [VPC Flow Logs, 흐름 로그, CloudWatch, CloudWatch Alarm, HTTPCode_ELB_5XX_Count, HTTPCode_Target_5XX_Count, TargetResponseTime, ErrorPortAllocation, Reachability Analyzer, Traffic Mirroring, Logs Insights]
---

# 27-15. VPC Flow Logs와 CloudWatch

**앱은 500을 쏟아내는데 흐름 로그는 모두 ACCEPT예요. 로그가 틀린 걸까요?**

> **한 문장 답**: 흐름 로그는 **지나갔는지만** 적고 무슨 답이었는지는 몰라요. 답과 걸린 시간은 **ALB의 지표**가 알려 줘요.

![[네트워크_27-15_대표.svg]]

**기억할 세 줄**

1. 흐름 로그의 REJECT는 "문에서 막혔다", ACCEPT는 **"문은 지났다"까지만** 뜻해요.
2. ALB의 `ELB_5XX`는 로드밸런서가, `Target_5XX`는 **앱이** 만든 오류예요.
3. 응답 시간은 평균 말고 **p99**로 봐요. 경보는 여러 분을 묶어서 울려요.

## 0. 학습 정보

- **목표**
  - 흐름 로그 한 줄을 읽고 무엇을 모르는지도 말해요.
  - 고장의 증상을 보고 어느 지표부터 볼지 골라요.
  - 잠깐 튄 것에는 안 울리고 진짜 장애에는 울리는 경보를 만들어요.
- **선행 지식**: [[12-04_HTTP_상태_코드|12-04 HTTP 상태 코드]], [[27-04_NAT_Gateway|27-04 NAT Gateway]], [[27-06_Security_Group과_Network_ACL|27-06 Security Group과 Network ACL]], [[27-11_ALB와_NLB의_Target_Group|27-11 ALB와 NLB의 Target Group]]
- **난이도**: 보통
- **관련 장**: [[24-08_tcpdump와_Wireshark|24-08 tcpdump와 Wireshark]], [[24-13_종합_진단_실습|24-13 종합 진단 실습]], [[27-05_ENI와_Elastic_IP와_EC2_네트워크|27-05 ENI와 Elastic IP와 EC2 네트워크]], [[27-16_Multi-AZ와_고가용성|27-16 Multi-AZ와 고가용성]], [[28-12_보안_로그와_대응_절차|28-12 보안 로그와 대응 절차]], [[29-01_성능_지표와_백분위수|29-01 성능 지표와 백분위수]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 흐름 로그 읽기 | 3 | 3 | 5 | 3 | 5 |
| ALB의 지표 | 2 | 5 | 5 | 4 | 5 |
| 백분위수 | 4 | 5 | 4 | 5 | 4 |
| 경보 만들기 | 2 | 3 | 5 | 3 | 4 |
| 길 검사와 패킷 복사 | 2 | 2 | 4 | 2 | 4 |

## 1. 한 문장 정의

- **VPC Flow Logs**(흐름 로그)는 네트워크 카드마다 "누가 누구와 얼마나 주고받았고 허락됐는지"를 모아 적는 기록이에요.
- **CloudWatch**는 AWS 서비스들이 보내는 숫자를 시간별로 모으고, 기준을 넘으면 알려 주는 서비스예요. 그 숫자를 **지표**(metric)라고 해요.

## 2. 쉽게 이해하기

> [!tip] 비유: 건물의 출입 기록과 민원 집계
> **흐름 로그**는 출입문의 기록이에요. 누가 몇 시에 들어왔는지는 있지만 안에서 무슨 말을 했는지는 없어요. **지표**는 창구의 집계예요. 오늘 온 사람, 거절한 사람, 기다린 시간이 숫자로 있어요.

**비유와 다른 점**: 출입 기록은 한 사람에 한 줄이지만, 흐름 로그는 **1분에서 10분을 묶어** 한 줄로 적어요. 그 사이의 순서와 간격은 사라져요.

## 3. 등장 배경

우리 서버라면 `tcpdump`로 직접 봐요([[24-08_tcpdump와_Wireshark|24-08 tcpdump와 Wireshark]]). 클라우드에서는 보안 그룹, NAT Gateway, 로드밸런서가 **우리가 들어갈 수 없는 곳**에 있어요. 서버에 안 온 패킷은 서버에서 볼 수도 없어요.

그래서 AWS가 대신 적어 주는 기록이 필요해졌어요. 흐름 로그는 길 밖에서 모으기 때문에 켜도 **속도나 지연에 영향이 없어요.**

## 4. 핵심 개념

### 4.1 한 줄은 한 방향의 요약이에요

![[네트워크_27-15_한_줄.svg]]

실습의 앱 카드에 남은 줄이에요.

```text
2 123456789012 eni-5c20c83b 10.0.0.5 10.0.10.87 53656 8080
  6 6 568 1798180927 1798180987 ACCEPT OK
```

그림에 없는 칸은 이런 뜻이에요.

- 맨 앞의 `2`는 기록의 판, 다음은 계정과 카드의 아이디예요.
- 포트 뒤의 `6`은 TCP예요. UDP는 17, ICMP는 1이에요.
- 큰 숫자 둘은 첫 패킷과 마지막 패킷의 시각이에요.
- 끝의 `OK`는 기록이 잘 됐다는 뜻이에요. `SKIPDATA`면 **빠진 줄이 있어요.**

답은 반대 방향이라 **따로 한 줄**이에요. 그래서 요청 20번에 40줄이 남았어요.

### 4.2 ACCEPT는 문을 지났다는 뜻일 뿐이에요

앱이 500을 주든, 3초가 걸리든, 꺼져 있든 모두 ACCEPT였어요. 보안 그룹과 ACL은 지났으니까요.

그래도 **패킷 수**에 흔적이 남아요. 실습에서 잰 값이에요.

| 앱의 상태 | 앱으로 간 패킷 | 바이트 |
|---|--:|--:|
| 정상 | 6 | 568 |
| 꺼짐 | 1 | 60 |

꺼진 앱에는 인사(SYN) 하나만 가고 바로 거절당해요. 기본 형식 대신 `tcp-flags` 칸을 넣으면 더 분명해요. 연결 시작은 2, 거절(RST)은 4로 적혀요.

**정확히 말하면** REJECT도 "규칙이 틀렸다"와 같지 않아요. **이미 닫힌 연결에 늦게 온 패킷**도 REJECT로 남아요. 들어오는 줄은 ACCEPT인데 나가는 답이 REJECT면 ACL이에요([[27-06_Security_Group과_Network_ACL|27-06 Security Group과 Network ACL]]).

### 4.3 흐름 로그에 아예 안 적히는 것이 있어요

- **Amazon DNS에 묻는 것**: 이름을 못 찾는 장애는 여기 없어요.
- 인스턴스 메타데이터(`169.254.169.254`), 시각 맞추기, DHCP, ARP
- 인터페이스 엔드포인트와 NLB 사이의 트래픽
- 한 카드를 함께 쓰는 **Pod끼리의 대화**: 카드 밖으로 안 나가요.

또 **실시간이 아니에요.** 묶는 시간은 기본이 길게 10분이고 1분으로 줄일 수 있어요. Nitro 인스턴스의 카드는 늘 1분 안쪽이에요. 그 뒤에 기록이 도착하는 시간이 더 걸려요.

> [!note]- 더 깊이: 중간에 누가 있으면 어느 주소가 적히나요
> 기본 칸의 주소는 **그 카드에서 본** 주소예요. NAT Gateway의 카드에서는 앱이 보낸 줄의 받는 곳이 NAT Gateway로 적혀요.
>
> 원래의 상대를 알려면 `pkt-srcaddr`와 `pkt-dstaddr` 칸을 넣어요. 패킷에 적힌 처음 주소예요. 만든 뒤에는 칸을 못 바꿔서, 지우고 새로 만들어야 해요.

### 4.4 5XX는 누가 만들었는지부터 봐요

| ALB의 지표 | 뜻 | 볼 곳 |
|---|---|---|
| `HTTPCode_Target_5XX_Count` | 앱이 5XX로 답함 | 앱의 로그 |
| `HTTPCode_ELB_5XX_Count` | ALB가 앱의 답을 못 받아 스스로 만듦 | 연결, 보안 그룹, 앱이 떠 있는지 |
| `TargetConnectionErrorCount` | 앱과 연결을 못 맺음 | 포트와 보안 그룹 |
| `TargetResponseTime` | 요청을 넘긴 뒤 답이 시작될 때까지 | 앱과 DB |
| `RejectedConnectionCount` | ALB가 가득 차서 거절 | ALB의 한도 |

이름 뒤에 `502`, `503`, `504`가 붙은 지표로 더 나눌 수 있어요. ALB는 1분마다 보내고, **요청이 없거나 값이 0이면 아예 안 보내요.** 오류가 없는 날에는 오류 지표가 0이 아니라 "없음"이에요.

### 4.5 평균은 느린 소수를 숨겨요

![[네트워크_27-15_평균.svg]]

100번 가운데 2번을 5초 걸리게 했어요. 평균은 0.11초라 멀쩡해 보여요.

**p99**는 빠른 것부터 줄 세웠을 때 99번째의 값이에요. "100명 중 1명은 이만큼 이상 기다렸다"로 읽어요([[29-01_성능_지표와_백분위수|29-01 성능 지표와 백분위수]]).

**정확히 말하면** 묶는 시간도 숫자를 뭉개요. EC2의 기본 지표는 **5분**마다예요. 1분 동안 대역폭을 다 쓰고 4분을 쉬면 20%로 보여요. 자세한 모니터링을 켜면 1분마다예요.

### 4.6 경보는 여러 분을 묶어서 울려요

![[네트워크_27-15_경보.svg]]

기준은 1분에 10개보다 많을 때예요.

- **1분 중 1분**: 3분에 잠깐 튄 것에도 울려요. 새벽에 깨는 사람이 경보를 안 믿게 돼요.
- **3분 중 2분**: 진짜 장애가 시작된 이듬분에 울려요. 끝난 뒤 1분 더 울려요.
- **5분 중 5분**: 4분짜리 장애를 통째로 놓쳐요.

CloudWatch에서는 뒤의 수가 `EvaluationPeriods`, 앞의 수가 `DatapointsToAlarm`이에요.

오류 지표는 오류가 없으면 값이 없어요. 기본 설정이면 경보가 `INSUFFICIENT_DATA`로 빠져요. **값이 없으면 괜찮은 것으로 보라**(`notBreaching`)고 적어요.

### 4.7 모자란 자원마다 지표가 달라요

| 모자란 것 | 지표 | 어디서 |
|---|---|---|
| NAT Gateway의 포트 | `ErrorPortAllocation`이 0보다 큼 | CloudWatch |
| 살아 있는 줄 알고 다시 쓴 연결 | `IdleTimeoutCount`가 늘어남 | CloudWatch, NAT Gateway |
| 인스턴스의 대역폭 | `bw_out_allowance_exceeded` | `ethtool -S` |
| 연결 추적의 자리 | `conntrack_allowance_exceeded` | `ethtool -S` |
| DNS에 묻는 속도 | `linklocal_allowance_exceeded` | `ethtool -S` |

`ethtool`의 세 가지는 서버 안의 값이라 **저절로 CloudWatch에 안 가요.** CloudWatch 에이전트에 이름을 적어 보내게 해요([[27-05_ENI와_Elastic_IP와_EC2_네트워크|27-05 ENI와 Elastic IP와 EC2 네트워크]]).

## 5. 내부 구조

**흐름 로그**

- 카드 하나, 서브넷, VPC, Transit Gateway 단위로 켜요. VPC에 켜면 그 안의 **모든 카드**가 돼요.
- 보내는 곳은 CloudWatch Logs, S3, Amazon Data Firehose 가운데 골라요. 바로 찾아볼 것은 Logs, 오래 둘 것은 S3가 맞아요.

**CloudWatch의 지표**

- 이름 공간(`AWS/ApplicationELB`), 지표의 이름, 차원(어느 ALB인지)이 모여 하나의 지표가 돼요.
- 볼 때 묶는 시간과 셈하는 법(`Sum`, `Average`, `p99`)을 골라요. **개수는 `Sum`, 시간은 백분위수**예요. 5XX의 개수를 `Average`로 보면 늘 1이에요.

## 6. 내부 동작 원리

**요청 하나가 기록이 될 때까지**

1. 손님의 요청이 ALB에 닿고, ALB가 앱에 넘겨요.
2. ALB의 카드와 앱의 카드에서 저마다 방향별로 패킷을 세요.
3. 묶는 시간이 끝나면 카드마다 줄을 만들어 보내요.
4. ALB는 따로 답의 번호와 걸린 시간을 세어 1분마다 CloudWatch로 보내요.
5. CloudWatch가 경보의 규칙대로 최근 몇 분을 견줘요.

흐름 로그와 지표는 **서로를 몰라요.** 같은 요청을 잇는 것은 시각과 주소, 포트예요. 요청 하나를 끝까지 따라가려면 ALB의 접근 기록과 추적 아이디가 필요해요([[22-13_분산_추적|22-13 분산 추적]]).

## 7. 시각화

"느리거나 안 돼요"를 들었을 때 보는 차례예요.

```mermaid
flowchart TB
    A{"ALB의 지표에<br>무엇이 늘었나요?"}
    A -->|"Target_5XX"| B["앱의 로그"]
    A -->|"응답 시간 p99"| C["앱과 DB의 시간"]
    A -->|"ELB_5XX"| D{"앱 카드의<br>흐름 로그는?"}
    A -->|"요청 수가 줄어듦"| E["ALB 앞쪽<br>DNS, 인증서, CDN"]
    D -->|"REJECT"| F["보안 그룹과 ACL"]
    D -->|"ACCEPT, 패킷 1개"| G["앱이 꺼졌거나<br>포트가 다름"]
    D -->|"줄이 없음"| H["라우팅, 대상의 주소"]
```

## 8. 실제 데이터 예시

**고장 넷을 차례로 일으키고 두 기록을 함께 본 값이에요.** 요청은 20번씩이에요. 막힌 때의 24줄에는 ALB의 상태 확인도 들어 있어요.

| 상태 | ACCEPT | REJECT | ELB_5XX | Target_5XX | 응답 시간 평균 |
|---|--:|--:|--:|--:|--:|
| 정상 | 40줄 | 0줄 | 0 | 0 | 0.01초 |
| 앱이 500 | 40줄 | 0줄 | 0 | 20 | 0.01초 |
| 앱이 느림 | 40줄 | 0줄 | 0 | 0 | 3.01초 |
| 앱이 꺼짐 | 40줄 | 0줄 | 20 | 0 | 없음 |
| 보안 그룹이 막음 | 0줄 | 24줄 | 20 | 0 | 없음 |

**인터넷의 손님이 ALB의 여러 포트를 두드린 기록이에요.** 80번만 열려 있어요. 인터넷에 놓인 주소에는 이런 REJECT가 늘 있어요. 이것만으로 침입은 아니에요.

```text
203.0.113.10 10.0.0.50 22   REJECT
203.0.113.10 10.0.0.50 3306 REJECT
203.0.113.10 10.0.0.50 3389 REJECT
203.0.113.10 10.0.0.50 80   ACCEPT
```

**계산(흐름 로그의 양)**: 앱 카드 하나에 초마다 새 연결이 500개 와요. 한 줄은 110바이트쯤이에요.

```text
1분의 줄    500개 × 60초 × 2방향          = 60,000줄
1분의 양    60,000 × 110바이트            = 6.6MB
30일의 양   6.6MB × 60 × 24 × 30          = 285GB
요금        285GB × 0.50달러              = 143달러쯤
```

요금은 버지니아 북부에서 CloudWatch Logs로 보낼 때 처음 10TB의 값이에요. 저장하는 값은 뺐어요. ALB가 연결을 **다시 쓰면** 줄이 연결 수만큼으로 줄어요.

## 9. 실제 코드 및 설정 예시

**명령: VPC 전체의 흐름 로그를 S3에 남겨요.** 실행하지 않은 예시예요. VPC의 아이디와 버킷 이름을 바꿔요.

```bash
aws ec2 create-flow-logs --resource-type VPC --resource-ids vpc-아이디 \
  --traffic-type ALL --max-aggregation-interval 60 \
  --log-destination-type s3 --log-destination arn:aws:s3:::버킷 \
  --log-format '${interface-id} ${srcaddr} ${dstaddr} ${srcport}
    ${dstport} ${pkt-srcaddr} ${pkt-dstaddr} ${packets} ${bytes}
    ${tcp-flags} ${start} ${action} ${log-status}'
```

`--traffic-type`을 `REJECT`로 하면 막힌 것만 남아 양이 줄어요. 대신 "왔는데 막힌 것인지, 아예 안 온 것인지"를 못 가려요.

**명령: 막힌 상대를 많은 순서로 봐요.** CloudWatch Logs Insights에 넣는 글이에요. 실행하지 않은 예시예요.

```text
filter action = "REJECT"
| stats count(*) as n by srcAddr, dstPort
| sort n desc
| limit 15
```

**명령: 5XX의 경보를 만들어요.** 작은 AWS에서 받아들여지는 것까지만 봤어요. 진짜로는 차원에 ALB 아이디의 뒷부분(`app/…`)을, 알림에 SNS 주제를 적어요.

```bash
aws cloudwatch put-metric-alarm --alarm-name shop-elb-5xx \
  --namespace AWS/ApplicationELB \
  --metric-name HTTPCode_ELB_5XX_Count --statistic Sum \
  --dimensions Name=LoadBalancer,Value=app/shop-alb/아이디 \
  --period 60 --evaluation-periods 3 --datapoints-to-alarm 2 \
  --threshold 10 --comparison-operator GreaterThanThreshold \
  --treat-missing-data notBreaching
```

**명령: 응답 시간은 백분위수로 봐요.** 경보에서는 `--statistic` 대신 `--extended-statistic p99`를 적어요. 둘을 함께 쓸 수는 없어요.

## 10. 장점과 단점

**흐름 로그**

- 좋은 점: 서버에 들어가지 않고 막힌 자리를 찾아요. 켜도 느려지지 않아요.
- 나쁜 점: 내용과 지연을 몰라요. 몇 분 늦고, 양이 많으면 돈이 들어요.

**지표와 경보**

- 좋은 점: 켜지 않아도 AWS의 서비스들이 보내요. 숫자라 싸고 빨라요.
- 나쁜 점: "몇 개"만 있고 **"누가"가 없어요.** 어느 손님이 실패했는지는 접근 기록을 봐야 해요.

## 11. 관련 기술과 비교

| 도구 | 보는 것 | 이럴 때 |
|---|---|---|
| 흐름 로그 | 카드를 지난 트래픽의 요약 | 막혔는지, 누가 많이 쓰는지 |
| ALB의 접근 기록 | 요청 하나하나 | 어느 주소의 어떤 요청이 실패했는지 |
| CloudWatch 지표 | 1분마다의 숫자 | 언제부터, 얼마나 |
| Reachability Analyzer | **설정만** 보고 길을 계산 | 배포 전후에 길이 열렸는지 |
| Traffic Mirroring | 패킷의 복사본 | 내용까지 봐야 할 때 |

Reachability Analyzer는 **패킷을 안 보내요.** 어느 규칙이 막는지 알려 주지만 앱이 떠 있는지는 몰라요. 돌릴 때마다 돈이 들어요. Traffic Mirroring은 켜 둔 시간만큼 들어요.

## 12. 실제 서비스 적용 사례

- **쇼핑몰의 첫 화면판**: ALB의 요청 수, `ELB_5XX`, `Target_5XX`, 응답 시간의 p50과 p99를 한 줄에 놓아요.
- **NAT Gateway의 요금이 뛴 달**: NAT Gateway 카드의 흐름 로그에서 받는 곳별로 바이트를 더해 S3로 가는 것을 찾아요([[27-08_VPC_Endpoint와_PrivateLink|27-08 VPC Endpoint와 PrivateLink]]).
- **보안 점검**: 데이터 서브넷에서 인터넷 주소로 나가려다 막힌 줄이 있으면 알려요([[28-12_보안_로그와_대응_절차|28-12 보안 로그와 대응 절차]]).

## 13. 장애 상황과 해결 방법

### 13.1 경보가 울리지 않았는데 손님이 먼저 알려 줬어요

**상황**: 결제가 느리다는 문의가 쏟아졌는데 경보는 조용했어요.

**원인**: 경보가 응답 시간의 `Average`를 봤어요. 결제는 전체 요청의 1%라 평균이 거의 안 움직였어요.

**확인**: 같은 시간의 p99를 겹쳐 봐요. 평균은 그대로인데 p99만 올랐으면 이 경우예요.

**임시 해결**: p99로 경보를 하나 더 만들어요. **근본 해결**: 결제는 대상 그룹을 나눠 따로 재요. **재발 방지**: 경보를 만들 때 일부러 느리게 해서 울리는지 봐요.

### 13.2 흐름 로그에 ACCEPT만 있어서 네트워크는 정상이라고 했어요

**상황**: ALB는 502인데 앱 카드의 흐름 로그는 모두 ACCEPT예요. 두 팀이 서로 상대의 문제라고 해요.

**원인**: 앱이 다시 켜지는 동안 포트가 닫혀 있었어요. 문은 지났고 앱이 없었어요.

**확인**: 그 줄들의 패킷 수를 봐요. 1개뿐이면 인사하자마자 거절당한 것이에요.

**임시 해결**: 앱의 상태를 보고 다시 켜요. **근본 해결**: 끄기 전에 명단에서 먼저 빼요([[27-11_ALB와_NLB의_Target_Group|27-11 ALB와 NLB의 Target Group]]). **재발 방지**: 흐름 로그에 `tcp-flags` 칸을 넣어 거절을 바로 보이게 해요.

### 13.3 이름을 못 찾는 오류인데 흐름 로그에는 아무것도 없어요

**상황**: 앱의 로그에 이름을 못 찾았다는 오류가 띄엄띄엄 있어요. 흐름 로그에서 53번 포트를 찾으니 한 줄도 없어요.

**원인**: Amazon DNS로 가는 것은 흐름 로그에 안 적혀요. 진짜 원인은 카드마다의 DNS 속도 한도였어요.

**확인**: 서버에서 `ethtool -S eth0`의 `linklocal_allowance_exceeded`가 늘고 있는지 봐요.

**임시 해결**: 앱의 이름 저장 시간을 늘려요. **근본 해결**: 서버마다 이름을 저장하는 프로그램을 둬요. **재발 방지**: 그 값을 CloudWatch 에이전트로 보내고 경보를 달아요. 질문을 남기려면 Route 53 Resolver의 질문 기록을 켜요.

## 14. 자주 하는 오해

- **"흐름 로그를 켜면 패킷의 내용을 볼 수 있어요."** 주소, 포트, 양, 판단만 있어요.
- **"REJECT가 있으면 우리 설정이 틀린 거예요."** 인터넷에서 두드리는 것과 닫힌 연결에 늦게 온 것도 REJECT예요.
- **"지표가 없으면 0이에요."** 안 보낸 것일 수 있어요. 요청이 아예 안 온 장애도 "없음"으로 보여요.
- **"CloudWatch가 서버 안의 값도 다 모아요."** 메모리와 `ethtool`의 값은 에이전트를 깔아야 가요.

## 15. 실습

**환경**: [[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]]의 작은 AWS예요. CloudWatch는 띄우지 않고, ALB의 접근 기록을 1분마다의 지표처럼 세는 `metrics.py`와 경보의 규칙을 셈하는 `alarm.py`를 써요.

**준비: 앱 하나를 뒤에 둔 ALB를 만들어요.** `look`은 요청을 보내고 두 기록을 함께 보여 줘요.

```bash
. _examples/27-01/lib.sh; . _examples/27-11/more.sh
. _examples/27-15/more.sh
up; shop; alb
```

**문은 지난 고장: 정상, 500, 느림, 꺼짐의 흐름 로그가 모두 ACCEPT예요.** 지표에서만 갈려요. 상태 확인이 겹치면 줄이 몇 개 더 나와요.

```bash
look / 20
look /status/500 20
look /sleep/3 20
app app-a down; look / 20; flows app-a | head -2
app app-a up; sleep 6
```

**문에서 막힌 고장: 보안 그룹의 규칙을 지우면 REJECT가 남아요.** ALB가 10초씩 기다려서 오래 걸려요.

```bash
rule() { echo --group-id $(of app-sg) --protocol tcp --port 8080 \
  --source-group $(of lb-sg) --query Return; }
aws ec2 revoke-security-group-ingress $(rule); look / 20
aws ec2 authorize-security-group-ingress $(rule); sleep 11
```

**평균과 p99: 100번 가운데 2번만 5초예요.**

```bash
clear_logs; docker exec net27 sh -c 'rm -f /run/lb/shop-alb-?.log'
send / 98; send /sleep/5 2
alb_log shop-alb | docker exec -i net27 python3 /ex/27-15/metrics.py
```

**안 적히는 것과 두드리는 것: 이름을 찾은 기록은 없고, 닫힌 포트는 REJECT예요.**

```bash
clear_logs; on app-a curl -s db:3306; flows app-a
clear_logs; for p in 22 3306 3389 80; do
  on guest curl -s -o /dev/null -m 0.3 198.51.100.20:$p; done
flows lb-a | awk '$4 == "203.0.113.10" {print $4, $5, $7, $13}' | sort
```

**경보의 규칙: 같은 값인데 규칙마다 울리는 때가 달라요.** 앞의 세 수는 기준, 넘어야 할 분, 보는 분이에요.

```bash
for r in "1 1" "2 3" "5 5"; do
  python3 _examples/27-15/alarm.py 10 ${r% *} ${r#* } \
    0 0 14 0 0 40 55 60 52 0 0 0; done
```

**정리**: `down`

## 16. 핵심 요약

- 흐름 로그 한 줄은 한 카드, 한 방향, 1분에서 10분의 요약이에요.
- ACCEPT는 문을 지났다는 뜻이에요. 앱의 오류와 지연은 지표에서 봐요.
- `ELB_5XX`는 연결부터, `Target_5XX`는 앱의 로그부터 봐요.
- 시간은 p99로, 개수는 합으로 봐요. 값이 없는 것과 0은 달라요.
- Amazon DNS에 묻는 것은 흐름 로그에 없어요.

**실무에서 특히**: 경보마다 일부러 울려 보고, 3분 중 2분처럼 묶어요.
**면접에서 특히**: 502가 났을 때 지표와 흐름 로그로 원인을 좁히는 차례를 말해요.
**장애 분석에서 특히**: REJECT만 찾지 말고 패킷이 1개뿐인 ACCEPT도 찾아요.

## 17. 이해도 검증

1. **(객관식)** VPC 흐름 로그에서 알 수 **없는** 것은? ① 보낸 주소 ② 주고받은 바이트 ③ HTTP 상태 코드 ④ 보안 그룹이 막았는지
2. **(단답형)** 앱이 스스로 500을 답했을 때 늘어나는 ALB의 지표는요?
3. **(단답형)** NAT Gateway의 포트가 모자라면 0보다 커지는 지표는요?
4. **(계산)** 요청 200번 가운데 196번은 0.1초, 4번은 6초예요. 평균은 몇 초이고, p99는 몇 초인가요?
5. **(계산)** 1분마다의 오류가 `0, 12, 0, 15, 20, 0`이에요. 기준은 10보다 많음, 3분 중 2분 규칙이에요. 처음 울리는 것은 몇 분인가요?
6. **(서술형)** 흐름 로그에 ACCEPT가 있는데 접속이 안 될 수 있는 까닭을 두 가지 적어 보세요.
7. **(동작 원리)** 오류 지표의 경보에서 값이 없는 때를 `notBreaching`으로 두는 까닭은요?
8. **(장애 분석)** `ELB_5XX`가 늘고 앱 카드의 흐름 로그에는 ALB에서 온 줄이 하나도 없어요. 어디를 의심하나요?
9. **(설계)** 주문 API에 달 경보 셋을 골라 보세요. 지표, 셈하는 법, 규칙을 함께 적어요.

> [!success]- 정답과 해설
> 1. **흐름 로그에 없는 것**: HTTP 상태 코드예요. 내용은 안 적어요.
> 2. **앱의 500**: `HTTPCode_Target_5XX_Count`예요.
> 3. **포트가 모자람**: `ErrorPortAllocation`이에요.
> 4. **평균과 p99**: 평균은 `(196 × 0.1 + 4 × 6) / 200 = 0.218초`예요. p99는 198번째 값이라 6초예요. 느린 넷이 197번째부터 200번째까지예요.
> 5. **처음 울리는 때**: 4분이에요. 최근 3분인 2분, 3분, 4분 가운데 12와 15가 기준을 넘었어요.
> 6. **ACCEPT인데 안 되는 까닭**: 앱이 꺼져 거절했거나, 답이 돌아오는 길이 없거나, 서버 안의 방화벽이 버렸을 수 있어요. 흐름 로그는 보안 그룹과 ACL의 판단만 적어요.
> 7. **값이 없는 때**: ALB는 오류가 없으면 오류 지표를 안 보내요. 없는 것이 정상이라서 괜찮은 것으로 봐야 해요.
> 8. **줄이 없음**: 막힌 것이 아니라 안 온 것이에요. 대상 그룹에 적힌 주소와 포트, ALB의 보안 그룹에서 나가는 규칙, ALB 서브넷의 길을 봐요.
> 9. **주문 API의 경보**: `ELB_5XX`의 합이 3분 중 2분 넘으면, `Target_5XX`의 비율이 3분 중 2분 넘으면, `TargetResponseTime`의 p99가 5분 중 3분 넘으면 알려요. 오류 둘은 값이 없으면 괜찮은 것으로 봐요. 요청 수가 평소보다 크게 줄 때의 경보도 좋아요.

## 18. 예상 기술 면접 질문

**Q1. ALB에서 5XX가 늘었어요. 어떤 순서로 원인을 좁히나요?**

- 답변: 먼저 `HTTPCode_ELB_5XX_Count`와 `HTTPCode_Target_5XX_Count` 중 어느 쪽인지 봐요. 앱이 만든 것이면 앱의 로그로 가요. ALB가 만든 것이면 앱의 답을 못 받은 것이라 502, 503, 504로 나눠요. 502는 연결이 거절되거나 끊긴 것, 504는 시간 초과, 503은 보낼 대상이 없는 것이 흔해요. 그다음 앱 카드의 흐름 로그에서 REJECT인지, 패킷 1개짜리 ACCEPT인지, 줄이 아예 없는지로 보안 그룹, 앱, 길을 갈라요.
- 꼬리 질문: 흐름 로그가 모두 ACCEPT면 네트워크는 정상인가요? (보안 그룹과 ACL만 정상이에요. 돌아오는 길이나 서버 안의 방화벽은 몰라요.)

**Q2. 응답 시간의 경보를 평균으로 걸면 무엇이 문제인가요?**

- 답변: 느린 소수가 묻혀요. 100번 중 2번이 5초여도 평균은 0.1초쯤이에요. 그래서 p99 같은 백분위수로 걸어요. 요청이 아주 적은 시간에는 한 번만 느려도 p99가 튀니까 여러 분 중 몇 분으로 묶어요.
- 꼬리 질문: 서버마다의 p99를 평균 내면 전체의 p99인가요? (아니에요. 백분위수는 더하거나 평균 낼 수 없어서 원래 값이나 분포를 모아 다시 셈해야 해요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 고장마다의 흐름 로그와 ALB의 접근 기록은 작은 AWS에서 직접 봤어요. **CloudWatch는 띄우지 않았고, 지표와 경보는 문서의 규칙대로 셈하는 작은 프로그램으로 봤어요.** `tcp-flags`, 안 적히는 트래픽, 요금은 문서로 확인했어요. **진짜 계정에서는 실행하지 않았어요.** 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Amazon VPC: 흐름 로그](https://docs.aws.amazon.com/vpc/latest/userguide/flow-logs.html): 길 밖에서 모으기, 보내는 곳
- [Amazon VPC: 흐름 로그의 칸](https://docs.aws.amazon.com/vpc/latest/userguide/flow-log-records.html): 칸의 뜻, 묶는 시간, `tcp-flags`, REJECT의 뜻
- [Amazon VPC: 흐름 로그의 예](https://docs.aws.amazon.com/vpc/latest/userguide/flow-logs-records-examples.html): ACL에서 답이 막힌 줄, NAT Gateway의 네 줄
- [Amazon VPC: 흐름 로그의 한계](https://docs.aws.amazon.com/vpc/latest/userguide/flow-logs-limitations.html): 안 적히는 트래픽, 만든 뒤 못 바꾸는 것
- [Amazon VPC: NAT gateway의 지표](https://docs.aws.amazon.com/vpc/latest/userguide/metrics-dimensions-nat-gateway.html): `ErrorPortAllocation`, `IdleTimeoutCount`
- [Elastic Load Balancing: ALB의 지표](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/load-balancer-cloudwatch-metrics.html): 지표의 뜻, 60초마다, 값이 없을 때
- [Amazon EC2: ENA의 네트워크 지표](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/monitoring-network-performance-ena.html): `ethtool -S`의 이름들
- [Amazon CloudWatch: 기본과 자세한 모니터링](https://docs.aws.amazon.com/AmazonCloudWatch/latest/monitoring/cloudwatch-metrics-basic-detailed.html): EC2의 5분과 1분
- [Amazon CloudWatch: 경보의 평가](https://docs.aws.amazon.com/AmazonCloudWatch/latest/monitoring/alarm-evaluation.html): N분 중 M분
- [Amazon CloudWatch: 없는 값 다루기](https://docs.aws.amazon.com/AmazonCloudWatch/latest/monitoring/alarms-and-missing-data.html): `notBreaching`과 기본값
- [CloudWatch Logs: 질의의 예](https://docs.aws.amazon.com/AmazonCloudWatch/latest/logs/CWL_QuerySyntax-examples.html): 흐름 로그의 질의와 칸 이름
- [CloudWatch 요금](https://aws.amazon.com/cloudwatch/pricing/): 흐름 로그를 받는 값(버지니아 북부의 예)
- [Reachability Analyzer가 일하는 방법](https://docs.aws.amazon.com/vpc/latest/reachability/how-reachability-analyzer-works.html): 패킷을 안 보내기
- [Reachability Analyzer란](https://docs.aws.amazon.com/vpc/latest/reachability/what-is-reachability-analyzer.html): 돌릴 때마다의 요금
- [Traffic Mirroring이란](https://docs.aws.amazon.com/vpc/latest/mirroring/what-is-traffic-mirroring.html): 복사할 곳과 요금
