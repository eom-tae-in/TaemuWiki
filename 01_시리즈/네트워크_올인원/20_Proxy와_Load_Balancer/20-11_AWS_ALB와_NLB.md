---
id: "20-11"
title: "AWS ALB와 NLB"
part: "20 Proxy와 Load Balancer"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, nginx 1.30, nftables(AWS가 아닌 흉내)"
tags: [network]
aliases: [ALB, NLB, Application Load Balancer, Network Load Balancer, ELB, Elastic Load Balancing, 교차 영역 분산, cross-zone load balancing, LCU, 대상 그룹, target group, fail open]
---

# 20-11. AWS ALB와 NLB

**앱이 꺼졌을 때 ALB는 502를 주는데, NLB는 왜 아무 번호도 주지 않을까요?**

> **한 문장 답**: ALB는 요청을 읽고 **대신 답하는 프로그램**이고, NLB는 연결을 서버까지 **그대로 이어 주는 길**이기 때문이에요.

![[네트워크_20-11_대표.svg]]

**기억할 세 줄**

1. HTTP를 읽어야 하면 ALB, HTTP가 아니거나 **고정 주소**가 필요하면 NLB예요.
2. NLB는 기본으로 **같은 가용 영역의** 서버에만 나눠요. 서버 수가 다르면 쏠려요.
3. 오래 조용한 연결을 ALB는 60초에 닫고, NLB는 350초에 잊어요.

## 0. 학습 정보

- **목표**
  - 두 로드밸런서의 동작 차이를 고장 난 모습으로 구분해요.
  - 교차 분산, 유휴 시간, 손님 주소 보존의 기본값을 알아요.
  - 요구 사항을 듣고 하나를 고르거나 둘을 겹쳐요.
- **선행 지식**: [[20-03_L4와_L7_로드밸런서|20-03 L4와 L7 로드밸런서]], [[20-05_Health_Check와_Failover|20-05 Health Check와 Failover]], [[20-07_실제_클라이언트_IP_식별|20-07 실제 클라이언트 IP 식별]]
- **난이도**: 보통
- **관련 장**: [[20-06_Sticky_Session과_Connection_Draining|20-06 Sticky Session과 Connection Draining]], [[20-08_TCP_연결이_끝나고_다시_시작되는_지점|20-08 TCP 연결이 끝나고 다시 시작되는 지점]], [[20-10_API_Gateway_제품_비교|20-10 API Gateway 제품 비교]], [[07-08_클라우드_NAT와_포트_고갈|07-08 클라우드 NAT와 포트 고갈]], [[11-08_DNS_기반_부하_분산과_장애_조치|11-08 DNS 기반 부하 분산과 장애 조치]], [[26-08_Ingress와_Gateway_API|26-08 Ingress와 Gateway API]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| ALB와 NLB의 선택 | 2 | 4 | 5 | 5 | 3 |
| 교차 분산과 유휴 시간 | 2 | 3 | 5 | 3 | 5 |
| 값을 셈하는 방법 | 1 | 2 | 4 | 2 | 2 |

## 1. 한 문장 정의

- **ALB(Application Load Balancer)는** HTTP 요청을 읽고 나누는 AWS의 L7 로드밸런서예요.
- **NLB(Network Load Balancer)는** TCP와 UDP의 연결을 나누는 AWS의 L4 로드밸런서예요.
- **대상 그룹(target group)은** 로드밸런서가 보낼 서버의 목록과 검사 방법을 묶은 거예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 안내 데스크와 교환기
> ALB는 안내 데스크예요. 용건을 듣고 부서를 골라 대신 물어봐 줘요. 부서가 비었으면 "지금 답할 수 없어요"라고 **직접 말해 줘요.**
> NLB는 전화 교환기예요. 용건은 안 듣고 선만 이어요. 받는 사람이 없으면 손님은 **끊긴 소리만** 들어요.

**비유와 다른 점**은 교환기도 선을 기억한다는 거예요. 350초 동안 양쪽이 조용하면 그 선을 잊고, 나중에 말한 쪽에게 끊으라는 신호를 보내요.

## 3. 등장 배경

AWS의 첫 로드밸런서(지금의 Classic Load Balancer)는 L4와 L7을 한 제품에 담았어요. 서비스를 잘게 나누자 **경로마다** 다른 서버로 보낼 일이 생겼고, 게임과 센서는 몇 달씩 끊기지 않는 연결과 고정 주소를 바랐어요.

2016년 8월에 HTTP를 깊이 읽는 ALB가, 2017년 9월에 연결만 넘기는 NLB가 따로 나왔어요.

## 4. 핵심 개념

### 4.1 읽는 만큼 할 수 있는 일이 달라요

| 하고 싶은 일 | ALB | NLB |
|---|:-:|:-:|
| 경로, 호스트, 헤더로 나누기 | 돼요 | 안 돼요 |
| 리다이렉트, 정해 둔 답 주기 | 돼요 | 안 돼요 |
| 로그인, JWT 확인 | 돼요 | 안 돼요 |
| AWS WAF 붙이기 | 돼요 | 안 돼요 |
| MySQL, MQTT, 게임의 UDP | 안 돼요 | 돼요 |
| TLS를 풀지 않고 넘기기 | 안 돼요 | 돼요 |
| 고정 IP | 안 돼요 | 돼요 |
| 다른 VPC에 서비스로 열기(PrivateLink) | 안 돼요 | 돼요 |

**정확히 말하면** ALB의 주소는 늘고 줄 때 **바뀌어요.** 그래서 IP가 아니라 이름으로 불러야 해요. NLB는 가용 영역마다 주소 하나가 고정이에요.

> [!note]- 더 깊이: NLB도 TLS를 풀 수 있어요
> 리스너를 TLS로 만들면 NLB가 인증서를 들고 암호를 풀어요. 이때는 연결이 NLB에서 끝나요([[20-08_TCP_연결이_끝나고_다시_시작되는_지점|20-08 TCP 연결이 끝나고 다시 시작되는 지점]]). 내용을 읽어 나누지는 않아요.
>
> QUIC도 받아요. NLB는 QUIC을 풀지 않고 서버까지 넘겨요. ALB 문서가 손님 쪽에서 받는다고 적은 것은 HTTP/0.9부터 HTTP/2까지예요.

### 4.2 고장이 다르게 보여요

실습에서 앱만 끄고 물었어요. 문은 AWS가 아니라 흉내 낸 것이에요.

| | 손님이 본 것 | 어디서 만든 답 |
|---|---|---|
| ALB 흉내(요청을 읽는 문) | `502` | 문 |
| NLB 흉내(주소만 바꾸는 문) | `Couldn't connect to server` | 서버의 운영체제 |

그래서 모니터링도 달라요. ALB는 `HTTPCode_ELB_5XX_Count`처럼 **번호를** 세고, NLB는 `TCP_Target_Reset_Count`처럼 **끊긴 수를** 세요. NLB의 지표에는 오류율이 없어요. 500이 쏟아져도 NLB에게는 잘 흐르는 바이트예요.

**모두 죽으면 모두에게 보내요.** 검사에 하나도 통과하지 못하면 둘 다 문을 닫지 않고 **모든** 서버로 보내요(fail open). 검사 설정이 잘못됐을 때 서비스를 통째로 잃지 않으려는 거예요.

### 4.3 NLB는 자기 가용 영역 안에서만 나눠요

![[네트워크_20-11_교차_분산.svg]]

로드밸런서는 가용 영역(AZ, 떨어진 데이터 센터)마다 입구를 하나씩 둬요. DNS가 손님을 입구 둘에 반씩 나누면, A의 입구는 받은 절반을 **A의 서버 2대에만** 줘요.

입구가 다른 영역의 서버에도 나누는 것이 **교차 분산(cross-zone load balancing)이에요**.

| | 기본 | 영역 사이로 오간 데이터의 값 |
|---|---|---|
| ALB | 켜짐 | 안 내요 |
| NLB | **꺼짐** | 내요 |

NLB에서 켜면 고르게 나뉘지만 값이 붙어요. 끈 채로 쓰려면 **영역마다 서버 수를 같게** 둬요. 서버가 없는 영역에는 입구도 두지 않아요.

### 4.4 조용한 연결을 다르게 잊어요

![[네트워크_20-11_유휴.svg]]

ALB는 60초가 되면 스스로 닫아서 손님이 알아채요. NLB는 **아무에게도 알리지 않아요.** 연결이 살아 있다고 믿은 손님이 다음 말을 하는 순간 RST를 받아요.

- 커넥션 풀을 쓰는 앱이라면 새벽에 쉬던 연결이 **아침 첫 요청에서** 끊겨요.
- 350초보다 자주 TCP Keepalive를 보내면 연결이 살아 있어요([[09-15_TCP_Keepalive|09-15 TCP Keepalive]]). 리눅스의 기본은 7,200초라 그대로는 소용없어요.
- NLB의 TCP 리스너는 60초에서 6,000초까지 바꿀 수 있어요. TLS 리스너는 못 바꿔요.

### 4.5 자기를 다시 부르면 멈춰요

![[네트워크_20-11_자기에게.svg]]

손님의 주소를 보존하면 서버는 진짜 손님을 봐요([[20-07_실제_클라이언트_IP_식별|20-07 실제 클라이언트 IP 식별]]). 그런데 손님이 **그 서버 자신**이면 보낸 주소와 받는 주소가 같아져요. 운영체제는 자기 주소에서 온 패킷이 밖에서 들어오면 버려요.

서버가 두 대면 절반은 되고 절반은 시간 초과예요. "가끔 안 돼요"로 보여 찾기 어려워요. 같은 노드에 있는 **쿠버네티스 Pod끼리도** 그래요.

피하려면 안쪽 통신은 로드밸런서 대신 서비스 이름으로 불러요. 꼭 거쳐야 하면 주소 보존을 끄고 PROXY 프로토콜로 손님을 알아내요.

### 4.6 둘을 겹쳐 쓰기도 해요

HTTP로 나누고 싶은데 거래처가 **고정 IP를** 방화벽에 적어야 한대요. 이럴 때 NLB의 타깃으로 ALB를 넣어요.

NLB가 고정 주소로 받아 ALB로 넘기고, ALB가 경로를 보고 나눠요. 값은 둘 다 내요. PrivateLink로 다른 회사에 열 때도 이 모양을 써요.

## 5. 내부 구조

| 부품 | ALB | NLB |
|---|---|---|
| 리스너 | HTTP, HTTPS | TCP, UDP, TCP_UDP, TLS, QUIC, TCP_QUIC |
| 고르는 규칙 | 조건을 우선순위대로 | 리스너마다 하나(가중치로 나누기는 돼요) |
| 서버 고르기 | 요청마다. 돌아가며, 또는 덜 바쁜 곳 | 연결마다. 주소와 포트 등의 해시 |
| 서버로 가는 연결 | 새로 열고 이어 써요 | 손님의 연결이 그대로 |
| 타깃 | 인스턴스, IP, Lambda | 인스턴스, IP, **ALB** |
| 보안 그룹 | 늘 있어요 | 만들 때 붙여야 해요 |

**NLB의 보안 그룹은 처음에 붙여요.** 없이 만들면 나중에 붙일 수 없어 다시 만들어야 해요.

> [!note]- 더 깊이: NLB가 서버를 고르는 값
> TCP는 규약, 양쪽의 주소와 포트, 그리고 **TCP 순서 번호**까지 해시해요. 손님이 같은 포트를 다시 써도 순서 번호가 달라 다른 서버로 갈 수 있어요. UDP는 순서 번호가 없어 다섯 가지 값만 써요.
>
> 한 번 고른 서버는 연결이 끝날 때까지 바뀌지 않아요. gRPC처럼 연결 하나로 계속 말하면 쏠려요([[20-03_L4와_L7_로드밸런서|20-03 L4와 L7 로드밸런서]]).

## 6. 내부 동작 원리

**ALB에 요청이 올 때**

1. 손님이 이름을 물어 입구들의 주소를 받아요. TTL은 60초예요.
2. 입구가 TLS를 풀고 요청을 읽어요.
3. 규칙을 우선순위의 작은 수부터 맞춰 대상 그룹을 골라요.
4. 그룹에서 서버를 골라, 열어 둔 연결로 `X-Forwarded-For`를 붙여 보내요.
5. 답을 받아 손님에게 넘겨요. 서버가 이상하면 502나 504를 만들어요.

**NLB에 연결이 올 때**

1. 손님이 고정 주소로 SYN을 보내요.
2. 입구가 해시로 서버를 고르고 표에 적어요.
3. 뒤의 패킷은 표를 보고 같은 서버로 넘겨요. 내용은 보지 않아요.
4. 양쪽이 끊거나 350초 동안 조용하면 표에서 지워요.

## 7. 시각화

```mermaid
flowchart TB
    A{"HTTP인가요?"}
    A -->|"아니요"| N["NLB"]
    A -->|"예"| B{"TLS를 서버까지<br/>안 풀고 보내야 하나요?"}
    B -->|"예"| N
    B -->|"아니요"| C{"고정 IP나<br/>PrivateLink가<br/>필요한가요?"}
    C -->|"아니요"| D["ALB"]
    C -->|"예"| E["NLB 뒤에 ALB"]
```

## 8. 실제 데이터 예시

입구 둘에 500번씩 물은 뒤 서버마다 받은 수예요. A에 2대, B에 8대예요. 흉내 낸 문이에요.

```text
교차 분산 끔
A의 서버 2대: 250 250
B의 서버 8대: 63 63 63 63 62 62 62 62
교차 분산 켬
A의 서버 2대: 100 100
B의 서버 8대: 100 100 100 100 100 100 100 100
```

**계산(어느 쪽이 싼가)**: 두 제품은 시간마다 0.0225달러에, 쓴 만큼의 단위(LCU, NLCU)를 더해요. 여러 항목 가운데 **가장 큰 것 하나로만** 셈해요. 미국 동부의 값이에요.

| 단위 하나가 담는 양 | ALB(0.008달러) | NLB의 TCP(0.006달러) |
|---|---|---|
| 새 연결 | 1초 25개 | 1초 800개 |
| 열린 연결 | 3,000개 | 100,000개 |
| 바이트 | 1시간 1GB | 1시간 1GB |

센서 2,000대가 1초마다 새로 연결해 2KB를 보내고 끊어요.

- 바이트: 2,000 × 2KB × 3,600초 = 14.4GB, 두 제품 모두 14.4단위
- ALB의 새 연결: 2,000 ÷ 25 = **80단위**. 80 × 0.008 + 0.0225 = 1시간 0.6625달러
- NLB의 새 연결: 2,000 ÷ 800 = 2.5단위라 바이트가 이겨요. 14.4 × 0.006 + 0.0225 = 0.1089달러
- 한 달(720시간): **약 477달러와 약 78달러**

![[네트워크_20-11_값.svg]]

반대로 파일을 많이 내보내는 사이트는 둘 다 바이트로 셈해서 차이가 25%쯤이에요. **작은 연결이 많을 때만** 크게 벌어져요.

## 9. 실제 코드 및 설정 예시

모두 실행하지 않은 예시예요. `$LB`, `$TG`, `$LISTENER`를 우리 것의 ARN으로 바꿔요.

**명령: ALB의 유휴 시간을 120초로.** WebSocket이나 오래 걸리는 답이 있을 때 늘려요. 서버의 Keep-Alive 시간은 **이보다 길게** 둬요.

```bash
aws elbv2 modify-load-balancer-attributes --load-balancer-arn "$LB" \
  --attributes Key=idle_timeout.timeout_seconds,Value=120
```

**명령: NLB에서 교차 분산을 켜고, TCP의 유휴 시간을 늘려요.**

```bash
aws elbv2 modify-target-group-attributes --target-group-arn "$TG" \
  --attributes Key=load_balancing.cross_zone.enabled,Value=true
aws elbv2 modify-listener-attributes --listener-arn "$LISTENER" \
  --attributes Key=tcp.idle_timeout.seconds,Value=900
```

350초를 넘기려면 서버 쪽 네트워크 인터페이스의 연결 추적 시간도 그 이상이어야 해요.

**설정: 쿠버네티스에서 ALB 만들기.** AWS Load Balancer Controller가 `Ingress`를 보고 ALB를 만들어요.

```yaml
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: shop
  annotations:
    alb.ingress.kubernetes.io/scheme: internet-facing
    alb.ingress.kubernetes.io/target-type: ip      # 노드를 거치지 않고 Pod로 바로
spec:
  ingressClassName: alb
  rules:
    - host: api.example.com
      http:
        paths:
          - path: /orders
            pathType: Prefix
            backend: { service: { name: orders, port: { number: 80 } } }
```

**설정: 쿠버네티스에서 NLB 만들기.** 같은 컨트롤러가 `loadBalancerClass`를 보고 `Service`마다 NLB를 만들어요.

```yaml
apiVersion: v1
kind: Service
metadata:
  name: mqtt
  annotations:
    service.beta.kubernetes.io/aws-load-balancer-scheme: internet-facing
    service.beta.kubernetes.io/aws-load-balancer-nlb-target-type: ip
spec:
  type: LoadBalancer
  loadBalancerClass: service.k8s.aws/nlb
  selector: { app: mqtt }
  ports: [{ port: 8883, targetPort: 8883 }]
```

`target-type: ip`인 NLB는 손님의 주소를 보존하지 않는 것이 기본이에요. 필요하면 `preserve_client_ip.enabled=true`를 더해요.

**코드: 커넥션 풀이 NLB보다 먼저 쉬는 연결을 버리게.** HikariCP의 설정이에요([[18-10_HikariCP와_네트워크_연결|18-10 HikariCP와 네트워크 연결]]).

```yaml
spring:
  datasource:
    hikari:
      keepalive-time: 120000      # 120초마다 확인해 350초를 넘기지 않아요
      max-lifetime: 1800000
```

## 10. 장점과 단점

| | 장점 | 단점 |
|---|---|---|
| ALB | 경로로 나누기, 인증서, WAF를 한곳에서 | 주소가 바뀌고, HTTP만 돼요 |
| NLB | 어떤 TCP와 UDP든, 고정 주소, 갑자기 몰려도 버팀 | 내용을 몰라 오류를 못 봐요 |
| 둘 겹치기 | 고정 주소와 경로 규칙을 함께 | 값이 둘, 볼 곳도 둘 |

## 11. 관련 기술과 비교

- **Classic Load Balancer**: 앞 세대예요. 새로 만들 까닭이 없어요.
- **Gateway Load Balancer**: 방화벽 같은 검사 장비로 패킷을 돌려 보내는 L3의 로드밸런서예요.
- **API Gateway**: 요청의 수로 값을 내요. 손님별 횟수와 API 키가 필요할 때예요([[20-10_API_Gateway_제품_비교|20-10 API Gateway 제품 비교]]).
- **Global Accelerator**: 고정 주소 둘을 세계 여러 곳에서 알려요([[06-11_Anycast의_실제_활용|06-11 Anycast의 실제 활용]]). ALB 앞에 두면 NLB 없이도 고정 주소를 얻어요.
- **직접 돌리는 HAProxy, nginx**: 세밀하지만 이중화와 늘리기를 우리가 해요([[20-05_Health_Check와_Failover|20-05 Health Check와 Failover]]).

## 12. 실제 서비스 적용 사례

- **스프링 부트 API와 웹**: ALB 하나로 `/api`와 `/`를 나누고 인증서를 맡겨요.
- **MQTT를 쓰는 센서 수만 대**: NLB로 받아요. 연결은 오래 살고 내용은 HTTP가 아니에요.
- **은행에 여는 API**: 은행의 방화벽에 고정 주소를 적어야 해서 NLB 뒤에 ALB를 둬요.

## 13. 장애 상황과 해결 방법

### 13.1 서버 두 대만 CPU가 90%예요

**상황**: 서버를 8대에서 10대로 늘렸는데, 새로 넣은 두 대만 힘들어해요.

**원인**: 새 두 대가 비어 있던 가용 영역에 들어갔어요. NLB의 교차 분산이 꺼져 있어 그 영역의 몫 절반을 둘이 받아요.

**확인**: 영역별 서버 수와 서버별 요청 수를 견줘요. 4배 차이가 나면 이 경우예요.

**임시 해결**: 교차 분산을 켜요. **근본 해결**: 영역마다 같은 수로 늘리게 자동 확장을 정해요. **재발 방지**: 서버별 요청 수의 가장 큰 값과 작은 값의 비를 알림으로 둬요.

### 13.2 아침 첫 요청만 연결이 끊겨요

**상황**: DB 앞에 NLB를 둔 앱이 매일 아침 `Connection reset`을 몇 개 남겨요.

**원인**: 밤새 쉰 연결을 NLB가 350초 만에 잊었어요. 앱의 풀은 살아 있다고 믿었어요.

**확인**: NLB의 `TCP_ELB_Reset_Count`가 같은 때 늘어요. 앱의 풀이 연결을 쉬게 두는 시간이 350초보다 길어요.

**임시 해결**: 끊긴 요청을 한 번 다시 해요. **근본 해결**: 풀의 `keepalive-time`을 350초보다 짧게 둬요. **재발 방지**: 로드밸런서를 새로 끼울 때마다 유휴 시간을 앱, 풀, 문의 순서로 적어 견줘요.

### 13.3 같은 요청이 절반만 시간 초과예요

**상황**: Pod가 안쪽 NLB로 다른 Pod를 부르는데 셋 중 하나가 멈춰요. 밖에서 부르면 늘 돼요.

**원인**: 부른 Pod와 고른 Pod가 **같은 노드**에 있어요. 손님 주소 보존이 켜져 있어 되돌아온 패킷이 버려져요.

**확인**: 실패한 요청의 보낸 노드와 받을 노드를 견줘요. 같을 때만 실패하면 이 경우예요.

**임시 해결**: 대상 그룹에서 손님 주소 보존을 꺼요. **근본 해결**: 안쪽 통신은 쿠버네티스 서비스 이름으로 불러요. **재발 방지**: 안에서 로드밸런서의 이름을 부르는 설정을 찾아 목록으로 관리해요.

## 14. 자주 하는 오해

- **"NLB가 ALB보다 빠르니 늘 좋다."** 앱이 50ms 걸린다면 로드밸런서의 차이는 티가 안 나요. 읽을 필요가 있는지로 골라요.
- **"NLB가 늘 싸다."** 바이트로 셈하는 서비스라면 차이가 작아요.
- **"NLB는 손님의 주소를 늘 보여 준다."** IP로 등록한 TCP 타깃은 꺼진 것이 기본이에요.
- **"ALB의 IP를 방화벽에 적어 두면 된다."** 바뀌어요. 이름으로 부르거나 고정 주소를 앞에 둬요.
- **"검사에 다 떨어지면 503이 나간다."** 둘 다 모든 서버로 보내요. 503은 등록된 서버가 없을 때 봐요.

## 15. 실습

**환경**: Docker. [[20-01_Proxy의_종류|20-01 Proxy의 종류]]의 실습 망이에요. AWS 대신 요청을 읽는 문(80번, nginx)과 주소만 바꾸는 문(81번, 커널)으로 흉내 내요.

**준비: 망과 두 문, web2의 앱을 켜요.**

```bash
cd _examples/20-01
. ./lib.sh && . ../20-11/more.sh && up; app
front 20-11/alb.conf; rule 20-11/nlb.nft
```

**서버가 보는 상대: 80번은 문의 주소(79.2), 81번은 손님의 주소(78.10)예요.**

```bash
mina curl -s $A
mina curl -s $A:81
```

**앱만 끄면: 80번은 502, 81번은 연결 거절이에요.**

```bash
app off
mina curl -s -o /dev/null -w '%{http_code}\n' $A
mina curl -sS $A:81
app
```

**교차 분산: 끄면 250과 63, 켜면 모두 100이에요.**

```bash
zones
split 9001 9002
split 9101 9102
```

**자기에게 돌아오기: web2가 81번을 부르면 3초 뒤 시간 초과, 80번은 돼요.**

```bash
on web2 curl -sS -m 3 http://172.28.79.2:81/name
on web2 curl -sS -m 3 http://172.28.79.2/name
```

**조용한 연결: 문이 3초만 기억하게 하면, 2초 쉬면 되고 6초 쉬면 RST예요.**

```bash
memory 3
box python3 /ex/20-11/quiet.py 81 2
box python3 /ex/20-11/quiet.py 81 6
```

**정리**: `down`

## 16. 핵심 요약

- ALB는 요청을 읽고 대신 답해요. NLB는 연결을 서버까지 이어요.
- NLB는 교차 분산이 꺼진 것이 기본이라 영역마다 서버 수를 맞춰요.
- NLB는 350초 조용하면 알리지 않고 잊어요. Keepalive를 더 자주 보내요.
- 손님 주소를 보존하면 자기를 다시 부르는 연결이 멈춰요.
- 실무에서 특히: NLB의 보안 그룹은 만들 때 붙이고, 유휴 시간을 앱의 풀과 맞춰요.
- 면접에서 특히: "L4와 L7"에 그치지 말고 고정 주소, 교차 분산, 오류가 보이는 모습까지 말해요.
- 장애 분석에서 특히: 502는 ALB가, 연결 거절과 RST는 NLB 뒤의 누군가가 만들었어요.

## 17. 이해도 검증

1. **(객관식)** 경로에 따라 다른 서비스로 보내려면? ① NLB의 TCP 리스너 ② NLB의 TLS 리스너 ③ ALB ④ Gateway Load Balancer
2. **(단답형)** 검사에 모든 서버가 떨어졌을 때 모두에게 보내는 동작의 이름은?
3. **(단답형)** NLB에서 TCP 연결의 유휴 시간 기본값은?
4. **(계산)** A 영역에 1대, B 영역에 4대예요. NLB의 교차 분산이 꺼져 있고 DNS가 반씩 나눠요. A의 한 대는 B의 한 대의 몇 배를 받나요?
5. **(계산)** 1초에 새 연결 500개, 1시간에 2GB예요. ALB와 NLB(TCP)는 각각 몇 단위로 셈하나요?
6. **(서술형)** NLB의 지표만 보고는 서비스의 오류율을 알 수 없는 까닭을 설명해 보세요.
7. **(동작 원리)** NLB가 연결을 잊은 뒤, 손님이 다음 데이터를 보낼 때까지 모르는 까닭은 무엇인가요?
8. **(장애 분석)** ALB에서 NLB로 바꾸자 WAF가 막던 요청이 앱까지 와요. 무엇을 놓쳤나요?
9. **(설계)** HTTPS API를 거래처에 열어요. 거래처는 고정 IP를 요구하고, 우리는 경로로 서비스 셋을 나눠요. 구성을 말해 보세요.

> [!success]- 정답과 해설
> 1. **경로로 나누기**: ALB예요. NLB의 TLS 리스너는 암호를 풀지만 경로를 보고 나누지는 않아요.
> 2. **모두에게 보내기**: fail open.
> 3. **조용한 시간**: 350초.
> 4. **쏠린 정도**: A의 한 대는 50%, B의 한 대는 50 ÷ 4 = 12.5%예요. **4배**예요.
> 5. **셈하는 단위**: ALB는 500 ÷ 25 = 20단위(바이트 2단위보다 커요). NLB는 500 ÷ 800 = 0.625단위보다 바이트가 커서 2단위예요.
> 6. **오류율이 안 보이는 까닭**: NLB는 HTTP를 읽지 않아요. 500이라는 답도 잘 오간 바이트로 세요. 오류율은 앱이나 L7에서 재요.
> 7. **모르는 까닭**: NLB는 잊을 때 아무 신호도 보내지 않아요. TCP는 조용한 동안 상대가 있는지 스스로 묻지 않으니, 다음 패킷에 RST가 와야 알아요.
> 8. **WAF**: WAF는 HTTP를 읽는 곳에 붙어요. NLB에는 못 붙이니 뒤에 ALB를 두거나 앞의 CDN에 붙여요.
> 9. **거래처의 API**: NLB(고정 주소) 뒤에 ALB(인증서, 경로 규칙), 그 뒤에 서비스 셋이에요. NLB에는 만들 때 보안 그룹을 붙여 거래처의 주소만 받아요.

## 18. 예상 기술 면접 질문

**Q1. ALB와 NLB의 차이를 말해 보세요.**

- 답변: ALB는 HTTP 요청을 읽어 경로로 나누고, 서버가 이상하면 502 같은 답을 스스로 만들어요. NLB는 연결을 해시로 서버에 이어 주고 내용은 보지 않아요. 대신 고정 주소가 있고 HTTP가 아닌 것도 받아요.
- 꼬리 질문: gRPC 서비스 앞에는 무엇을 두나요? (요청마다 나눠야 하니 ALB예요. NLB를 두면 연결 하나에 몰려요.)

**Q2. NLB 뒤의 서버 몇 대에만 부하가 몰려요. 무엇을 보나요?**

- 답변: 먼저 가용 영역마다 서버 수가 같은지 봐요. 교차 분산이 꺼진 것이 기본이라 서버가 적은 영역에 쏠려요. 수가 같다면 오래 사는 연결이 몇 서버에 몰렸는지 봐요.
- 꼬리 질문: 교차 분산을 켜면 되지 않나요? (고르게 되지만 영역 사이로 오가는 데이터의 값과 약간의 지연이 붙어요.)

## 19. 참고 자료

2026-12-24에 확인했어요. ALB와 NLB의 동작, 기본값, 값은 **AWS 문서로만** 봤어요. 502와 연결 거절, 250과 63, 자기에게 돌아온 연결, 쉬었다 받은 RST는 nginx와 커널로 흉내 내 직접 봤어요. AWS의 값은 바뀔 수 있어요.

- [AWS: How Elastic Load Balancing works](https://docs.aws.amazon.com/elasticloadbalancing/latest/userguide/how-elastic-load-balancing-works.html): 교차 분산, 해시, TTL 60초
- [AWS: What is an Application Load Balancer?](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/introduction.html)
- [AWS: Listener rules for your ALB](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/listener-rules.html), [ALB의 바뀐 기록](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/doc-history.html): JWT 확인(2025-11)
- [AWS: ALB의 검사](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/target-group-health-checks.html): 모두 떨어졌을 때
- [AWS: Network Load Balancers](https://docs.aws.amazon.com/elasticloadbalancing/latest/network/network-load-balancers.html): 유휴 시간, 고정 주소
- [AWS: NLB의 리스너](https://docs.aws.amazon.com/elasticloadbalancing/latest/network/load-balancer-listeners.html), [NLB 유휴 시간 바꾸기](https://docs.aws.amazon.com/elasticloadbalancing/latest/network/update-idle-timeout.html)
- [AWS: NLB 문제 해결](https://docs.aws.amazon.com/elasticloadbalancing/latest/network/load-balancer-troubleshooting.html): 자기에게 돌아온 연결, 모두 떨어졌을 때
- [AWS: NLB 대상 그룹의 속성](https://docs.aws.amazon.com/elasticloadbalancing/latest/network/edit-target-group-attributes.html): 손님 주소 보존
- [AWS: NLB의 CloudWatch 지표](https://docs.aws.amazon.com/elasticloadbalancing/latest/network/load-balancer-cloudwatch-metrics.html): 연결이 NLB에서 끝나지 않는다는 말
- [AWS: Elastic Load Balancing FAQs](https://aws.amazon.com/elasticloadbalancing/faqs/): 영역 사이 데이터의 값
- [AWS: New – AWS Application Load Balancer](https://aws.amazon.com/blogs/aws/new-aws-application-load-balancer/)(2016-08-11), [New Network Load Balancer](https://aws.amazon.com/ru/blogs/aws/new-network-load-balancer-effortless-scaling-to-millions-of-requests-per-second/)(2017-09-07)
- [AWS: NLB의 보안 그룹](https://docs.aws.amazon.com/elasticloadbalancing/latest/network/load-balancer-security-groups.html)
- [AWS: NLB의 타깃으로 ALB 쓰기](https://docs.aws.amazon.com/elasticloadbalancing/latest/network/application-load-balancer-target.html)
- [AWS: Elastic Load Balancing pricing](https://aws.amazon.com/elasticloadbalancing/pricing/)
- [AWS Load Balancer Controller: How it works](https://github.com/kubernetes-sigs/aws-load-balancer-controller/blob/main/docs/how-it-works.md)
