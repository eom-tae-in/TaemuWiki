---
id: "27-10"
title: "Route 53과 CloudFront와 Global Accelerator"
part: "27 AWS 클라우드 네트워크"
status: 초안
verified: 2026-12-25
lab: "Ubuntu 24.04의 네트워크 공간 다섯 곳(왕복 시간은 정해 둔 값)"
tags: [network]
aliases: [Route 53, CloudFront, Global Accelerator, 글로벌 액셀러레이터, 진입 경로]
---

# 27-10. Route 53과 CloudFront와 Global Accelerator

**서버는 멀쩡한데 프랑크푸르트의 손님은 왜 첫 화면을 0.7초나 기다릴까요?**

> **한 문장 답**: 서울까지 한 번 오가는 데 0.24초이고 첫 요청은 **세 번** 오가요. 앞의 두 번을 **손님 가까이에서** 끝내면 확 줄어요.

![[네트워크_27-10_대표.svg]]

**기억할 세 줄**

1. Route 53은 **주소만 알려 줘요.** 데이터는 지나가지 않아요.
2. CloudFront는 **HTTP를 대신 받아요.** 손님 가까이에서 연결을 맺고, 저장해 둔 답은 바로 줘요.
3. Global Accelerator는 **TCP와 UDP를 이어 줘요.** 주소가 안 바뀌고, 고장 나면 뒤에서 바꿔요.

## 0. 학습 정보

- **목표**
  - 세 서비스가 요청의 어디에 서는지 구분해요.
  - 첫 요청의 왕복을 세어서 무엇이 빨라지는지 계산해요.
  - 리전이 멈췄을 때 손님이 돌아오는 데 걸리는 시간을 견줘요.
- **선행 지식**: [[11-08_DNS_기반_부하_분산과_장애_조치|11-08 DNS 기반 부하 분산과 장애 조치]], [[13-06_TLS_1.3_핸드셰이크|13-06 TLS 1.3 핸드셰이크]], [[16-07_CDN의_구조|16-07 CDN의 구조]], [[27-01_Region과_AZ와_Edge|27-01 Region과 AZ와 Edge]]
- **난이도**: 보통
- **관련 장**: [[06-11_Anycast의_실제_활용|06-11 Anycast의 실제 활용]], [[11-10_Route_53과_CoreDNS|11-10 Route 53과 CoreDNS]], [[27-11_ALB와_NLB의_Target_Group|27-11 ALB와 NLB의 Target Group]], [[27-12_WAF와_Shield와_ACM|27-12 WAF와 Shield와 ACM]], [[27-16_Multi-AZ와_고가용성|27-16 Multi-AZ와 고가용성]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 세 문의 자리 | 3 | 4 | 5 | 4 | 3 |
| 첫 요청의 왕복 | 5 | 4 | 4 | 5 | 3 |
| 리전 장애의 전환 | 3 | 3 | 5 | 4 | 5 |

## 1. 한 문장 정의

- **Route 53은** 이름을 물으면 상황에 맞는 주소를 답하는 AWS의 DNS예요.
- **CloudFront는** 세계 곳곳의 엣지에서 HTTP 요청을 받아, 저장해 둔 답을 주거나 원본에 대신 물어보는 CDN이에요.
- **Global Accelerator는** 고정된 주소 두 개로 TCP와 UDP를 엣지에서 받아 AWS의 망으로 리전까지 나르는 서비스예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 서울 본사에 볼일이 있는 외국 손님
> Route 53은 **전화번호 안내**예요. "지금은 이 번호로 거세요"만 말해요. CloudFront는 그 도시의 **지점**이에요. 자주 찾는 서류는 지점에 있고, 없으면 지점 직원이 본사에 대신 물어요. Global Accelerator는 그 도시에 있는 **본사 직통 창구**예요. 직원은 내용을 모르고, 전용선으로 본사와 이어 주기만 해요.

**비유와 다른 점**: 지점 직원은 봉투를 **열어서** 읽어요. CloudFront가 TLS를 풀기 때문이에요. 직통 창구는 봉투를 못 열어요.

## 3. 등장 배경

빛의 속도는 못 바꿔요([[01-09_지연시간과_패킷_손실|01-09 지연시간과 패킷 손실]]). 서버를 아무리 늘려도 먼 손님의 왕복은 그대로예요. 할 수 있는 일은 **오가는 횟수를 줄이는 것**, **가까운 곳에 답을 두는 것**, **더 고른 길로 보내는 것**이에요. 세 서비스는 이 가운데 서로 다른 것을 해요.

## 4. 핵심 개념

### 4.1 첫 요청은 세 번 오가요

![[네트워크_27-10_왕복.svg]]

새 연결로 HTTPS를 한 번 부르면 TCP를 맺는 데 한 번, TLS 1.3에 한 번, 요청과 답에 한 번이에요. 손님과 서울 사이의 왕복이 240ms이면 셋을 더해 727ms예요.

- **CloudFront**: TCP와 TLS를 10ms 거리의 엣지에서 끝내요. 엣지는 서울과 **미리 맺어 둔 연결**을 다시 써요. 그래서 긴 왕복은 한 번뿐이에요.
- **Global Accelerator**: TCP만 엣지에서 끝나요. TLS는 서울까지 가야 해요. 긴 왕복의 횟수는 별로 안 줄고, 왕복 **하나가** 240ms에서 AWS 망의 220ms로 짧아졌어요.

왕복 시간은 실습에서 정한 값이에요. 진짜 값은 손님의 통신사와 시간대에 따라 달라요.

### 4.2 저장할 수 있으면 CloudFront가 압도해요

같은 그림을 두 번째 손님이 부르면 엣지가 바로 답해서 36ms예요. 서울은 요청이 온 줄도 몰라요. 무엇을 얼마나 저장할지는 `Cache-Control`이 정해요([[16-07_CDN의_구조|16-07 CDN의 구조]]).

**저장하지 못하는 API도 빨라져요.** 실습의 257ms가 그 경우예요. "CDN은 그림 파일에만 쓴다"가 아니에요.

> [!note]- 더 깊이: 손님이 적으면 이득이 사라질 수 있어요
> CloudFront가 원본과의 연결을 붙들고 있는 시간은 기본 **5초**예요. 그 사이에 다음 요청이 없으면 연결을 닫고, 다음 손님은 엣지에서 서울까지의 TCP와 TLS를 다시 기다려요. 원본 설정의 keep-alive timeout을 늘리고, 원본 서버의 유휴 시간을 그보다 길게 둬요([[12-09_HTTP_연결_관리|12-09 HTTP 연결 관리]]).

### 4.3 Global Accelerator는 HTTP가 아닌 것과 고정 주소를 위한 것이에요

- 게임, 음성처럼 **UDP나 그냥 TCP**를 쓰는 서비스예요. CloudFront는 HTTP와 WebSocket만 받아요.
- 거래처의 방화벽에 **주소를 적어 줘야** 할 때예요. 주소 두 개가 지울 때까지 안 바뀌어요.
- 두 주소는 세계의 엣지가 함께 알리는 애니캐스트예요([[06-11_Anycast의_실제_활용|06-11 Anycast의 실제 활용]]). 손님마다 가까운 엣지로 가요.

### 4.4 고장 났을 때 돌아오는 시간이 달라요

![[네트워크_27-10_전환.svg]]

서울을 멈추고 0.5초마다 새로 접속했어요. 둘 다 1초마다 세 번 실패하면 고장으로 보고 도쿄로 바꿔요.

Route 53이 더 늦은 까닭은 **이미 받은 답** 때문이에요. 새 답은 도쿄인데, 손님은 TTL 5초 동안 서울의 주소를 기억하고 계속 두드렸어요. Global Accelerator는 주소가 그대로라 손님이 기억할 것도 잊을 것도 없어요.

진짜 설정으로 셈하면 차이가 더 커요. 상태 확인이 30초마다 세 번, TTL이 60초면 `90 + 60 = 150초`까지 걸려요. AWS는 Global Accelerator의 전환을 1분 안쪽이라고 말해요.

### 4.5 셋은 함께 써요

`api.example.com`을 찾으면 Route 53이 CloudFront의 주소를 답하고, CloudFront가 ALB에 물어요. 이때 **ALB가 인터넷에 그대로 열려 있으면** 공격하는 쪽은 CloudFront를 건너뛰고 바로 두드려요.

- **VPC 원본**(VPC origins): ALB를 사설 서브넷에 두고 CloudFront만 들어와요. 새로 만들면 이것이 좋아요.
- **공개 ALB라면**: 보안 그룹에 CloudFront의 접두사 목록만 허락하고, CloudFront가 붙이는 **비밀 머리**를 ALB가 검사해요. 접두사 목록만으로는 다른 사람의 CloudFront도 들어와요.

## 5. 내부 구조

| | Route 53 | CloudFront | Global Accelerator |
|---|---|---|---|
| 하는 층 | DNS | HTTP(7계층) | TCP, UDP(4계층) |
| 데이터가 지나가나 | 안 지나요 | 지나요 | 지나요 |
| TLS를 푸나 | 해당 없음 | 엣지에서 풀어요 | 안 풀어요 |
| 저장 | 답을 TTL 동안 | 돼요 | 안 돼요 |
| 손님이 보는 주소 | 서비스의 주소 | 엣지의 주소(바뀌어요) | 고정 IPv4 두 개 |
| 서버가 보는 손님 | 손님 그대로 | CloudFront. 진짜는 `X-Forwarded-For`에 | ALB, EC2면 손님 그대로 |
| 요금 | 질문 수 | 나간 양과 요청 수 | 시간과 나간 양 |

## 6. 내부 동작 원리

저장하지 않는 API를 CloudFront로 부를 때예요.

1. 손님이 이름을 물어요. 답은 손님에게 가까운 엣지의 주소예요.
2. 엣지와 TCP, TLS를 맺어요. 인증서는 엣지에 있어요.
3. 요청이 엣지에 닿아요. 저장된 답이 있는지 봐요. 없어요.
4. 엣지가 원본과 맺어 둔 연결로 요청을 보내요. `X-Forwarded-For`에 손님의 주소를 적어요.
5. 원본의 답이 엣지를 거쳐 손님에게 가요.

Global Accelerator에서는 엣지가 TCP를 받는 것과 거의 동시에 서비스 쪽으로 새 TCP를 맺고, 그 뒤로는 글자를 그대로 옮겨요. 340초 동안 데이터가 없으면 잊어요. **TCP keepalive로는 늘릴 수 없고** 1바이트라도 보내야 해요.

## 7. 시각화

어느 문을 둘지 고르는 순서예요.

```mermaid
flowchart TB
    A{"HTTP인가요?"}
    A -->|"네"| B{"손님이 멀리 있거나<br>저장할 것이 있나요?"}
    B -->|"네"| C["CloudFront"]
    B -->|"아니요"| D["Route 53과 ALB로<br>충분해요"]
    A -->|"아니요"| E{"먼 손님, 고정 주소,<br>빠른 전환이 필요한가요?"}
    E -->|"네"| F["Global Accelerator"]
    E -->|"아니요"| G["Route 53과 NLB로<br>충분해요"]
```

## 8. 실제 데이터 예시

새 연결로 한 번씩 물은 기록이에요. `TCP`, `TLS`, `답`은 시작부터 거기까지 걸린 초예요.

```text
바로 서울로              TCP 0.240542  TLS 0.485145  답 0.725956
Global Accelerator      TCP 0.010468  TLS 0.465021  답 0.696733
CloudFront              TCP 0.010414  TLS 0.024275  답 0.257225
CloudFront(저장됨)       TCP 0.010738  TLS 0.025303  답 0.035985
```

**계산(왕복으로 맞춰 보기)**: 왕복은 손님과 서울 240ms, 손님과 엣지 10ms, 엣지와 서울 220ms예요.

```text
바로 서울로     240 × 3              =  720ms    (본 값 726ms)
CloudFront     10 × 3 + 220         =  250ms    (본 값 257ms)
저장됨          10 × 3               =   30ms    (본 값  36ms)
```

남는 6ms쯤은 서버가 TLS를 계산하고 답을 만드는 시간이에요.

**계산(요금)**: 한국 손님에게 한 달에 5,000GB를 CloudFront로 보내요. 처음 1TB는 무료이고 그 뒤 9TB까지 GB마다 0.120달러예요. AWS 안의 원본에서 CloudFront로 가는 전송은 무료예요.

```text
(5,000 - 1,000)GB × 0.120  =  480달러
```

Global Accelerator는 켜 둔 요금이 시간당 0.025달러라 730시간이면 18.25달러이고, 보내는 방향과 지역에 따라 GB마다 더 붙어요.

## 9. 실제 코드 및 설정 예시

**설정: 이름의 꼭대기를 CloudFront로 보내는 별칭 레코드예요.** AWS 계정이 필요해서 실행하지 않은 예시예요. CloudFront를 가리킬 때 `HostedZoneId`는 늘 이 값이에요.

```json
{ "Name": "example.com", "Type": "A",
  "AliasTarget": {
    "DNSName": "d111111abcdef8.cloudfront.net",
    "HostedZoneId": "Z2FDTNDATAQYW2",
    "EvaluateTargetHealth": false } }
```

**설정: ALB가 CloudFront에서 온 것만 받게 해요.** 실행하지 않은 예시예요. 비밀 머리의 이름과 값은 비밀번호처럼 다뤄요.

```hcl
data "aws_ec2_managed_prefix_list" "cloudfront" {
  name = "com.amazonaws.global.cloudfront.origin-facing"
}
resource "aws_vpc_security_group_ingress_rule" "from_cloudfront" {
  security_group_id = aws_security_group.alb.id
  prefix_list_id    = data.aws_ec2_managed_prefix_list.cloudfront.id
  ip_protocol       = "tcp"
  from_port         = 443
  to_port           = 443
}
```

**코드: 스프링에서 진짜 손님의 주소를 읽어요.** 앞에 믿는 대리인이 CloudFront와 ALB 둘이라 `X-Forwarded-For`의 **맨 왼쪽을 그냥 믿으면** 속아요. 믿는 대리인을 정하는 법은 [[20-07_실제_클라이언트_IP_식별|20-07 실제 클라이언트 IP 식별]]에서 다뤘어요.

## 10. 장점과 단점

| | 좋은 점 | 나쁜 점 |
|---|---|---|
| Route 53 | 싸고 가장 단순해요 | 이미 받은 답은 못 거둬들여요 |
| CloudFront | 저장, 빠른 첫 연결, 공격을 앞에서 받아요 | 잘못 저장하면 사고예요. HTTP만 돼요 |
| Global Accelerator | 고정 주소, 빠른 전환, UDP | 저장이 없어요. 늘 켜 둔 요금이 있어요 |

## 11. 관련 기술과 비교

| 하고 싶은 일 | 알맞은 것 | 까닭 |
|---|---|---|
| 웹 화면과 API를 세계에 | CloudFront | TCP와 TLS를 가까이에서 끝내요 |
| 실시간 대전 게임(UDP) | Global Accelerator | HTTP가 아니에요 |
| 거래처 방화벽에 주소 등록 | Global Accelerator, 또는 NLB와 Elastic IP | 주소가 고정이에요 |
| 새 버전에 손님 5%만 | Route 53 가중치, ALB 가중치 | ALB가 더 정확해요. DNS는 저장돼요 |
| 큰 파일 올리기 | S3 Transfer Acceleration | 엣지로 올리고 AWS 망으로 옮겨요 |

## 12. 실제 서비스 적용 사례

- **국내 서비스**: 손님도 서버도 서울이면 왕복이 짧아서 Global Accelerator의 이득은 작아요. CloudFront는 저장과 전송 요금, 공격 방어 때문에 써요.
- **해외로 넓힐 때**: 리전을 늘리기 전에 CloudFront를 먼저 앞에 둬요. 서버는 그대로인데 첫 화면이 빨라져요.
- **두 리전**: 읽기는 가까운 리전, 쓰기는 한 리전으로 두고, 진입은 Global Accelerator나 Route 53의 지연 시간 정책으로 나눠요.

## 13. 장애 상황과 해결 방법

### 13.1 도쿄로 넘겼는데 몇몇 손님만 10분 넘게 접속이 안 돼요

**상황**: 서울 리전에 문제가 생겨 Route 53이 도쿄로 바꿨어요. 대부분 돌아왔는데 거래처의 서버 몇 대는 계속 실패해요.

**원인**: 그 서버의 프로그램이나 중간 리졸버가 TTL보다 오래 주소를 기억해요. 커넥션 풀에 남은 옛 연결을 계속 쓰는 경우도 있어요.

**확인**: 거래처에서 `dig`는 도쿄인데 프로그램의 접속 기록은 서울의 주소예요([[11-04_DNS_캐시의_층|11-04 DNS 캐시의 층]]).

**임시 해결**: 그 프로그램을 다시 켜요. **근본 해결**: 주소가 안 바뀌는 문(Global Accelerator)을 앞에 둬요. **재발 방지**: 전환 훈련 때 거래처의 서버도 함께 확인해요.

### 13.2 CloudFront에 방어를 걸었는데 서버의 CPU가 가득 찼어요

**상황**: CloudFront에 요청 제한을 걸었는데 ALB로 요청이 쏟아져요. CloudFront의 지표는 조용해요.

**원인**: ALB의 DNS 이름을 알아낸 쪽이 CloudFront를 건너뛰고 ALB를 바로 불렀어요.

**확인**: ALB 접근 기록의 손님 주소가 CloudFront의 대역이 아니에요.

**임시 해결**: ALB의 보안 그룹을 CloudFront의 접두사 목록만 허락하게 바꿔요. **근본 해결**: ALB를 사설로 옮기고 VPC 원본으로 이어요. **재발 방지**: 밖에서 ALB를 바로 불러 막히는지 확인하는 시험을 배포에 넣어요.

### 13.3 엑셀 내려받기만 정확히 30초 뒤에 504예요

**상황**: 큰 보고서를 만드는 요청만 30초에 `504`가 나와요. ALB에 바로 부르면 45초 뒤에 돼요.

**원인**: CloudFront가 원본의 답을 기다리는 시간이 기본 30초예요.

**확인**: 오류 화면에 CloudFront의 이름이 있고, 걸린 시간이 늘 30초 언저리예요.

**임시 해결**: 원본의 response timeout을 늘려요. **근본 해결**: 보고서는 뒤에서 만들고 다 되면 S3의 주소를 알려 줘요. **재발 방지**: 바깥부터 안쪽까지 타임아웃을 한 표로 관리해요([[18-09_타임아웃의_종류|18-09 타임아웃의 종류]]).

## 14. 자주 하는 오해

- **"Route 53이 트래픽을 나눠 보내요."** 주소를 답할 뿐이에요. 그 뒤로 데이터는 Route 53을 지나지 않아요.
- **"API는 저장이 안 되니 CloudFront가 필요 없어요."** 첫 연결의 왕복 두 번이 줄어요. 실습에서 727ms가 257ms가 됐어요.
- **"Global Accelerator를 켜면 HTTPS가 몇 배 빨라져요."** TLS는 여전히 리전까지 가요. 실습에서는 4%였어요. 인터넷 구간의 손실이 큰 곳일수록 이득이 커요.
- **"TTL을 0으로 하면 바로 바뀌어요."** 프로그램과 중간 리졸버의 기억은 내가 못 정해요.

## 15. 실습

**환경**: Docker. 컨테이너 하나 안에 손님, 엣지, 서울, 도쿄를 만들고 사이의 왕복 시간을 정해 뒀어요. 인터넷에는 아무것도 안 보내요.

**준비: 다섯 곳을 켜요.** `door 주소`는 새 연결로 한 번 묻고 TCP, TLS, 답까지의 시간을 적는 짧은 이름이에요.

```bash
cd _examples/27-10 && . ./lib.sh && up
```

**바로 서울로, 그리고 Global Accelerator로.** TCP는 24배 빨라졌는데 답까지는 비슷해요.

```bash
door 198.51.100.20
door 192.0.2.20
```

**CloudFront로: 저장할 수 없는 API와 저장되는 그림.** 그림은 두 번째부터 엣지가 답해요.

```bash
door 192.0.2.10
door 192.0.2.10 /img/a.jpg; door 192.0.2.10 /img/a.jpg
on user curl -skI -X GET https://192.0.2.10/img/a.jpg | grep X-Cache
```

**서울이 멈추면: 두 가지 전환을 나란히 재요.** `서`는 서울, `도`는 도쿄의 답이고 점은 실패예요. 4초쯤 뒤에 서울을 멈춰요.

```bash
on user python3 /ex/27-10/switch.py dns > /tmp/dns.txt &
on user python3 /ex/27-10/switch.py ga > /tmp/ga.txt &
sleep 4; dead; sleep 13; cat /tmp/dns.txt /tmp/ga.txt
```

**더 해 보기**: `doors.py`에서 엣지와 서울 사이의 220을 120으로 줄이면 어느 문이 가장 많이 빨라질까요? 먼저 왕복으로 셈해 보고 재요.

**정리**: `down`

## 16. 핵심 요약

- Route 53은 주소, CloudFront는 HTTP, Global Accelerator는 TCP와 UDP예요.
- 첫 HTTPS 요청은 세 번 오가요. CloudFront는 그 가운데 둘을 엣지에서 끝내요.
- DNS로 바꾸는 전환은 상태 확인에 TTL을 더한 만큼 걸려요.
- 실무에서 특히: CloudFront를 앞에 뒀으면 원본을 바로 못 부르게 막아요.
- 면접에서 특히: 왕복의 수로 왜 빨라지는지 말해요.
- 장애 분석에서 특히: 일부 손님만 안 되면 DNS의 기억, 딱 30초면 CloudFront의 타임아웃을 봐요.

## 17. 이해도 검증

1. **(객관식)** 데이터가 지나가지 **않는** 서비스는 무엇인가요?
   ① CloudFront ② Global Accelerator ③ Route 53 ④ ALB
2. **(단답형)** 세계 여러 곳이 같은 주소를 알려서 가까운 곳으로 가게 하는 방식은 무엇인가요?
3. **(단답형)** ALB를 사설 서브넷에 두고 CloudFront만 들어오게 하는 기능은 무엇인가요?
4. **(계산)** 손님과 리전 180ms, 손님과 엣지 20ms, 엣지와 리전 170ms예요. 저장하지 않는 API의 첫 요청은 바로 갈 때와 CloudFront로 갈 때 각각 몇 ms인가요? TLS 1.3이고 서버의 시간은 0으로 봐요.
5. **(계산)** 상태 확인이 10초마다, 세 번 실패하면 고장, TTL이 60초예요. DNS 전환은 길면 몇 초인가요?
6. **(서술형)** Global Accelerator가 HTTPS 첫 요청의 왕복 수를 많이 못 줄이는 까닭은 무엇인가요?
7. **(동작 원리)** CloudFront를 켰는데 손님이 뜸한 새벽에만 API가 느려요. 왜일까요?
8. **(장애 분석)** 접속 기록의 손님 주소가 모두 CloudFront의 주소로 찍혀요. 진짜 주소는 어디서 보나요?
9. **(설계)** 주 손님이 한국이고 동남아로 넓히는 쇼핑몰이에요. 화면은 정적 파일, API는 서울에 있어요. 진입을 어떻게 만들까요?

> [!success]- 정답과 해설
> 1. **데이터가 안 지나는 것**: Route 53이에요.
> 2. **같은 주소를 여러 곳에서**: 애니캐스트예요.
> 3. **CloudFront만 들어오게**: VPC 원본(VPC origins)이에요.
> 4. **첫 요청의 시간**: 바로 가면 180 × 3 = 540ms, CloudFront는 20 × 3 + 170 = 230ms예요.
> 5. **DNS 전환**: 10 × 3 + 60 = 90초예요. TTL을 안 지키는 손님은 더 걸려요.
> 6. **왕복 수가 그대로인 까닭**: 안의 글자를 풀지 않으니 TLS와 요청은 리전까지 가야 해요. 엣지에서 끝나는 것은 TCP뿐이에요.
> 7. **새벽에만 느린 까닭**: 엣지와 원본의 연결이 기본 5초 뒤에 닫혀요. 손님이 뜸하면 매번 TCP와 TLS를 다시 맺어요. keep-alive timeout을 늘려요.
> 8. **진짜 손님 주소**: `X-Forwarded-For`에 있어요. 믿는 대리인의 수만큼 오른쪽에서 세어요.
> 9. **쇼핑몰의 진입**: CloudFront 하나에 정적 파일은 S3 원본, `/api/*`는 서울의 ALB 원본으로 나눠요. ALB는 사설로 두고 VPC 원본으로 이어요. 이름은 Route 53의 별칭으로 가리켜요. 두 번째 리전은 API의 지연이 실제로 문제일 때 늘려요.

## 18. 예상 기술 면접 질문

**Q1. CloudFront와 Global Accelerator의 차이는 무엇인가요?**

- 답변: 둘 다 엣지에서 트래픽을 받지만 층이 달라요. CloudFront는 HTTP를 이해하는 L7 프록시라서 엣지에서 TLS를 종료하고 응답을 캐시해요. Global Accelerator는 L4에서 TCP와 UDP를 중계하고, 고정 애니캐스트 IP 두 개를 제공해요. 웹과 API는 CloudFront, HTTP가 아니거나 고정 IP와 빠른 리전 장애 조치가 필요하면 Global Accelerator를 골라요.
- 꼬리 질문: 캐시할 수 없는 API에도 CloudFront가 의미가 있나요? (있어요. TCP와 TLS 핸드셰이크를 가까운 엣지에서 끝내고 원본과의 연결은 재사용해서 왕복이 줄어요.)

**Q2. DNS 기반 장애 조치의 한계는 무엇인가요?**

- 답변: 전환 시간이 헬스 체크 감지 시간과 TTL의 합이고, 이미 응답을 캐시한 클라이언트는 제가 제어할 수 없어요. TTL을 무시하는 리졸버나 JVM의 DNS 캐시, 커넥션 풀에 남은 연결 때문에 일부 손님은 더 늦어요. 더 빨라야 하면 IP가 바뀌지 않는 애니캐스트 방식이나 리전 안의 로드밸런서에서 해결해요.
- 꼬리 질문: 그럼 TTL을 5초로 두면 되나요? (질문이 많아지고, 그래도 TTL을 안 지키는 쪽은 그대로예요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 걸린 시간과 전환 시간은 실습에서 직접 쟀어요. **엣지는 CloudFront와 Global Accelerator의 동작을 옮긴 작은 프로그램이고, 왕복 시간은 견주려고 정한 값이에요.** 진짜 서비스의 속도가 아니에요. 요금과 기본값은 문서로만 확인했고, **진짜 계정에서는 실행하지 않았어요.** 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Amazon Route 53: Choosing a routing policy](https://docs.aws.amazon.com/Route53/latest/DeveloperGuide/routing-policy.html): 지연 시간, 장애 조치, 가중치 정책
- [Amazon Route 53: Values for health checks](https://docs.aws.amazon.com/Route53/latest/DeveloperGuide/health-checks-creating-values.html), [How Route 53 determines whether a health check is healthy](https://docs.aws.amazon.com/Route53/latest/DeveloperGuide/dns-failover-determining-health-of-endpoints.html): 30초와 10초, 이어서 실패한 횟수
- [Amazon Route 53: Alias and non-alias records](https://docs.aws.amazon.com/Route53/latest/DeveloperGuide/resource-record-sets-choosing-alias-non-alias.html): 꼭대기의 별칭
- [Amazon Route 53 API: AliasTarget](https://docs.aws.amazon.com/Route53/latest/APIReference/API_AliasTarget.html): CloudFront의 `HostedZoneId`
- [Amazon CloudFront: How CloudFront delivers content](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/HowCloudFrontWorks.html): 엣지와 원본, 다시 쓰는 연결
- [Amazon CloudFront: Origin settings](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/DownloadDistValuesOrigin.html): 답을 기다리는 30초, 연결을 붙드는 5초
- [Amazon CloudFront: VPC origins](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/private-content-vpc-origins.html): 사설 ALB, NLB, EC2
- [Amazon CloudFront: Restrict access to Application Load Balancers](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/restrict-access-to-load-balancer.html): 비밀 머리와 접두사 목록
- [AWS Global Accelerator: How it works](https://docs.aws.amazon.com/global-accelerator/latest/dg/introduction-how-it-works.html): 엣지에서 끝나는 TCP, 340초, 고정 주소
- [AWS Global Accelerator: Client IP address preservation](https://docs.aws.amazon.com/global-accelerator/latest/dg/preserve-client-ip-address.html): 손님의 주소가 남는 대상
- [AWS Global Accelerator FAQs](https://aws.amazon.com/global-accelerator/faqs/), [pricing](https://aws.amazon.com/global-accelerator/pricing/): 1분 안쪽의 전환, 시간당 0.025달러
- [Amazon CloudFront pricing](https://aws.amazon.com/cloudfront/pricing/pay-as-you-go/): 한국의 GB 요금, 원본에서 오는 전송은 무료
