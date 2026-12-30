---
id: "11-10"
title: "Route 53과 CoreDNS"
part: "11 DNS와 도메인"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, k3s v1.37.4(Kubernetes 1.37), CoreDNS 1.15.0, dig 9.20, JDK 25"
tags: [network]
aliases: [Route 53, CoreDNS, ndots, 검색 도메인, search domain, Alias 레코드, 별칭 레코드, 라우팅 정책, 사설 호스팅 영역, split DNS, 헤드리스 서비스 DNS, NodeLocal DNSCache]
---

# 11-10. Route 53과 CoreDNS

**쿠버네티스 안의 앱이 `api.example.com`을 한 번 찾는데, DNS 서버에는 왜 질문이 네 번 올까요?**

> **한 문장 답**: 쿠버네티스는 짧은 이름도 통하게 하려고, 점이 적은 이름은 뒤에 클러스터의 이름을 차례로 붙여 먼저 찾아봐요.

![[네트워크_11-10_대표.svg]]

**기억할 세 줄**

1. 클러스터 안의 이름은 **CoreDNS가** 답하고, 모르는 이름은 바깥 리졸버에 넘겨요.
2. 바깥 이름을 자주 찾는 앱은 **`ndots`를 2로** 낮춰요. 질문이 4분의 1로 줄어요.
3. 클라우드에서 **내 도메인의 꼭대기를 로드 밸런서로** 보내려면 CNAME이 아니라 Route 53의 별칭(Alias)을 써요.

## 0. 학습 정보

- **목표**
  - 클러스터 안의 이름과 바깥의 이름을 누가 답하는지 설명해요.
  - `ndots`와 검색 도메인 때문에 늘어나는 질문을 세고 줄여요.
  - 별칭과 라우팅 정책, 사설 구역을 알맞게 골라요.
- **선행 지식**: [[11-05_DNS_레코드|11-05 DNS 레코드]], [[11-08_DNS_기반_부하_분산과_장애_조치|11-08 DNS 기반 부하 분산과 장애 조치]]
- **난이도**: 어려움
- **관련 장**: [[11-04_DNS_캐시의_층|11-04 DNS 캐시의 층]], [[11-11_DNS_장애_분석|11-11 DNS 장애 분석]], [[26-05_Service의_종류|26-05 Service의 종류]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 별칭과 라우팅 정책 | 2 | 3 | 5 | 3 | 3 |
| CoreDNS와 서비스 이름 | 3 | 5 | 5 | 4 | 5 |
| ndots와 검색 도메인 | 3 | 5 | 5 | 3 | 5 |
| 안과 밖이 다른 DNS | 2 | 4 | 5 | 3 | 5 |

## 1. 한 문장 정의

- **Route 53**은 AWS의 DNS 서비스예요. 도메인의 원본을 갖고 답하는 **권한 서버**(호스팅 영역)와, VPC 안의 서버가 묻는 **리졸버**가 따로 있어요.
- **CoreDNS**는 쿠버네티스 클러스터 안에서 도는 DNS 서버예요. 서비스가 생기고 사라지는 것을 지켜보다가 그 이름을 답해요.

## 2. 쉽게 이해하기

> [!tip] 비유: 회사 안의 내선 전화
> 회사 안에서는 "배송팀"이라고만 해도 연결돼요. 교환원이 먼저 우리 층, 우리 건물, 우리 회사의 순서로 찾아보니까요. 그런데 바깥 식당의 이름을 말해도 교환원은 **똑같이 안쪽부터** 찾아요. 세 번 "없어요"를 겪은 다음에야 바깥 전화번호부를 펴요.

**비유와 다른 점**이 있어요. 교환원은 식당 이름을 한 번 들으면 다음부터 바로 바깥을 찾지만, 앱의 컴퓨터는 **매번 처음부터** 되풀이해요. 그리고 이름 끝에 점(`.`)을 찍으면 "이게 전부예요"라는 뜻이 되어 바로 바깥으로 가요.

## 3. 등장 배경

서버 몇 대의 이름은 DNS 구역 파일에 손으로 적으면 됐어요. 클라우드와 컨테이너에서는 두 가지가 달라졌어요.

- **주소가 수시로 바뀌어요.** 로드 밸런서의 주소는 AWS가 바꾸고, Pod의 주소는 새로 뜰 때마다 달라요. 사람이 적을 수 없으니 **플랫폼이 DNS에 직접 적어요.**
- **안과 밖이 나뉘어요.** 같은 `api.example.com`이라도 VPC 안에서는 사설 주소로 바로 가는 것이 빠르고 안전해요.

## 4. 핵심 개념

### 4.1 앱의 질문은 가까운 곳부터 차례로 넘어가요

![[네트워크_11-10_세곳.svg]]

그림의 아래에 적은 이름은 그곳에서 답이 끝나는 이름이에요. 쿠버네티스가 없는 서버라면 VPC 리졸버부터 시작해요.

**정확히 말하면** VPC 리졸버는 권한 서버가 아니라 대신 찾아 주는 리졸버예요. 주소는 VPC의 첫 주소에 2를 더한 것이라, `10.0.0.0/16`이면 `10.0.0.2`예요. `169.254.169.253`으로도 불러요.

### 4.2 별칭은 이름 대신 주소로 답해요

![[네트워크_11-10_별칭.svg]]

구역의 꼭대기(`example.com`)에는 CNAME을 달 수 없어요([[11-05_DNS_레코드|11-05 DNS 레코드]]). 별칭(Alias)은 묻는 쪽에 평범한 `A`로만 보여서 꼭대기에도 쓸 수 있어요.

| 기준 | CNAME | 별칭 |
|---|---|---|
| 꼭대기에 달기 | 안 돼요 | 돼요 |
| 가리킬 수 있는 곳 | 아무 이름 | 로드 밸런서, CloudFront 같은 AWS 자원과 같은 구역의 레코드 |
| TTL | 내가 정해요 | AWS 자원이면 못 정해요 |
| 질문 요금 | 받아요 | AWS 자원이면 안 받아요 |
| 대상이 멈추면 | 그대로 답해요 | 상태를 보고 다른 레코드로 넘길 수 있어요 |

### 4.3 라우팅 정책은 누구에게 어떤 답을 줄지 정해요

같은 이름에 레코드를 여러 개 두고, 무엇을 보고 고를지 정해요. 2026년 12월 현재 아홉 가지예요.

| 정책 | 무엇을 보고 고르나요 | 알맞은 때 |
|---|---|---|
| 단순(Simple) | 안 골라요 | 한 곳으로 보낼 때 |
| 가중치(Weighted) | 내가 정한 비율 | 새 버전에 5%만 보낼 때 |
| 장애 조치(Failover) | 상태 확인 | 주 서버와 예비 서버 |
| 지연 시간(Latency) | 가장 빠른 리전 | 여러 리전의 같은 서비스 |
| 위치(Geolocation) | 사용자가 있는 나라 | 나라마다 내용이 다를 때 |
| 지리 근접(Geoproximity) | 자원과의 거리 | 거리로 나누되 조절하고 싶을 때 |
| IP 기반(IP-based) | 내가 정한 주소 범위 | 특정 통신사만 따로 보낼 때 |
| 다중값(Multivalue) | 살아 있는 것 중 무작위로 8개까지 | 로드 밸런서 없이 여러 대일 때 |
| 가용 영역 선호(AZ-affinity) | 질문한 곳과 같은 가용 영역 | VPC 안에서 영역을 넘는 통신을 줄일 때 |

어떤 정책이든 **DNS의 한계는 그대로**예요. 저장된 동안은 안 바뀌고, 비율은 사용자 수가 아니라 질문의 수로 나뉘어요([[11-08_DNS_기반_부하_분산과_장애_조치|11-08 DNS 기반 부하 분산과 장애 조치]]).

## 5. 내부 구조

### 5.1 서비스의 이름은 규칙대로 만들어져요

```text
web.shop.svc.cluster.local
 │   │    │   └ 클러스터의 이름 (바꿀 수 있어요)
 │   │    └ 서비스라는 표시
 │   └ 이름 공간
 └ 서비스 이름
```

![[네트워크_11-10_서비스.svg]]

- **보통 서비스**: 가상 주소 하나를 줘요. Pod이 바뀌어도 이 주소는 그대로라, DNS가 저장되어 있어도 괜찮아요.
- **헤드리스 서비스**(`clusterIP: None`): Pod의 주소를 모두 줘요. 앱이 직접 골라 접속하고 싶을 때, 예를 들어 DB나 Kafka에 써요. Pod이 바뀌면 **답도 바뀌어요.**

실습에서 Pod을 셋에서 하나로 줄였더니, 헤드리스 이름의 답은 3초쯤 뒤에 하나로 줄었고 보통 서비스의 답은 그대로였어요.

**정확히 말하면** 이 이름의 TTL은 CoreDNS의 기본값이 5초이고, `kubeadm`으로 만든 클러스터는 30초로 적어 둬요. 앱이 더 오래 저장하면 사라진 Pod으로 계속 접속해요.

### 5.2 CoreDNS는 작은 기능을 줄 세운 서버예요

`Corefile`에 적은 기능(플러그인)이 질문을 처리해요. 클러스터의 것에서 중요한 줄만 뽑았어요.

```text
.:53 {
    kubernetes cluster.local in-addr.arpa ip6.arpa {
      pods insecure
      fallthrough in-addr.arpa ip6.arpa
    }                             # 클러스터의 이름은 여기서 답해요
    cache 30                      # 답을 길어야 30초 저장해요
    loadbalance                   # 주소가 여럿이면 순서를 섞어요
    forward . /etc/resolv.conf    # 나머지는 바깥 리졸버로
}
```

`cache 30`은 **상한**이에요. 바깥 레코드의 TTL이 300이어도 클러스터 안에서는 30초까지만 저장해요. 반대로 TTL이 10초인 것을 30초로 늘리지는 않아요.

## 6. 내부 동작 원리

### 6.1 점의 개수가 `ndots`보다 적으면 검색 도메인부터 붙여요

Pod 안의 `/etc/resolv.conf`는 쿠버네티스가 적어 줘요. 이름 공간이 `shop`인 Pod의 것이에요.

```text
search shop.svc.cluster.local svc.cluster.local cluster.local
nameserver 10.43.0.10
options ndots:5
```

`ndots:5`는 "점이 5개보다 적으면 덜 적은 이름으로 보고, `search`의 이름을 붙여 먼저 찾아라"예요. 덕분에 `web`이라고만 해도 통해요. 대신 바깥 이름은 거의 모두 점이 5개보다 적어서 헛걸음을 해요.

| 앱이 적은 이름 | 점 | CoreDNS가 받은 질문 |
|---|--:|---|
| `web` (같은 이름 공간) | 0 | 1개 |
| `web.shop` | 1 | 2개 |
| `web.shop.svc.cluster.local` (전부 적음) | 4 | **4개** |
| `api.example.com` | 2 | **4개** |
| `api.example.com.` (끝에 점) | | 1개 |

**전부 적었는데도 네 번**인 것이 의외예요. 점이 4개라 역시 5개보다 적으니까요. 줄이려면 짧게 `web.shop`으로 적거나 끝에 점을 찍어요.

**정확히 말하면** 이 표는 `A`만 묻는 경우예요. IPv6 주소(`AAAA`)도 함께 묻는 프로그램이면 두 배예요. Alpine의 `wget`은 `api.example.com` 하나에 8개를 보냈어요. 노드에 검색 도메인이 있으면 그것도 뒤에 붙어요. AWS처럼 노드에 `ap-northeast-2.compute.internal`이 적혀 있으면 한 번이 더 늘고, 이 질문은 **클러스터 밖까지** 나가요.

![[네트워크_11-10_질문수.svg]]

| 줄이는 방법 | 걸린 시간(한 번) | 조심할 것 |
|---|--:|---|
| 그대로 둠 | 0.58ms | |
| 이름 끝에 점 | 0.17ms | HTTP의 `Host`에도 점이 들어가요 |
| `ndots`를 2로 | 0.17ms | `web.shop.svc`는 바깥에 먼저 물어요 |

같은 컴퓨터 안이라 시간의 차이는 작아요. 문제는 **질문의 수**예요. CoreDNS의 일이 네 배가 되고, 패킷이 하나라도 사라질 기회도 네 배가 돼요. DNS 패킷 하나를 잃으면 보통 5초를 기다려요([[11-11_DNS_장애_분석|11-11 DNS 장애 분석]]).

> [!note]- 더 깊이: 줄이는 방법마다의 함정
> - **끝에 점 찍기**: `http://api.example.com./`로 요청하면 자바의 `HttpClient`와 curl 모두 `Host: api.example.com.`을 보냈어요. 서버가 점이 있는 이름을 모르면 404가 나올 수 있고, HTTPS는 인증서의 이름과 견줄 때 문제가 되기도 해요. 그래서 HTTP 주소에는 점 대신 `ndots`를 낮춰요.
> - **`ndots:2`**: 점이 2개 이상이면 적은 그대로 **먼저** 찾아요. `web.shop.svc`는 점이 2개라 바깥 리졸버에 먼저 물었고, 없다는 답을 받은 뒤에 안쪽을 찾아 모두 4개가 됐어요. 안쪽 이름은 `web`이나 `web.shop`으로 적어요.
> - **autopath**: CoreDNS가 첫 질문만 보고 나머지를 대신 찾아 주는 기능이에요. 앱을 안 고쳐도 되지만, 모든 Pod을 지켜봐야 해서 CoreDNS의 메모리를 더 써요.

### 6.2 안쪽 구역이 있으면 바깥의 같은 이름을 가려요

![[네트워크_11-10_안팎.svg]]

같은 이름에 안팎이 다르게 답하는 것을 **분할 DNS**(split DNS, split-view)라고 해요. VPC에 `example.com`이라는 **사설 호스팅 영역**(private hosted zone)을 만들면, VPC 안에서는 그쪽만 봐요.

함정은 **전부 가려진다**는 점이에요. 사설 구역에 `api`만 적었다면, 공개 구역에 멀쩡히 있는 `www`도 VPC 안에서는 `NXDOMAIN`이에요. 실습의 CoreDNS도, Route 53의 기본 동작도 똑같아요.

피하는 방법은 셋이에요.

- 사설 구역의 이름을 `internal.example.com`처럼 **따로** 정해요. 가장 덜 헷갈려요.
- 공개 구역의 레코드를 사설 구역에도 모두 적어요. 한쪽만 고치는 실수가 생겨요.
- Route 53의 **공개 DNS로 넘기기**(public DNS fallback)를 켜요. 사설 구역에 없을 때만 바깥에 물어요.

## 7. 시각화

`shop` 이름 공간의 앱이 바깥 이름을 찾는 전체 순서예요.

```mermaid
sequenceDiagram
    participant A as 앱 (Pod)
    participant C as CoreDNS
    participant V as VPC 리졸버
    participant R as Route 53
    Note over A: 점 2개, ndots는 5
    A->>C: 클러스터 이름을 붙여 3번
    C->>A: 3번 모두 NXDOMAIN
    A->>C: api.example.com
    Note over C: 저장된 답이 없음
    C->>V: api.example.com
    V->>R: api.example.com
    R->>V: 정책으로 고른 주소
    V->>C: 주소
    Note over C: 길어야 30초 저장
    C->>A: 주소
```

## 8. 실제 데이터 예시

앱이 `web.shop`을 찾을 때 CoreDNS의 로그예요. 이름 공간을 두 번 붙인 이름은 없었고, 한 번 붙인 이름이 맞았어요.

```text
[INFO] 10.42.0.4:42828 - 7 "A IN web.shop.shop.svc.cluster.local.
       udp 49 false 512" NXDOMAIN qr,aa,rd 142 0.000297254s
[INFO] 10.42.0.4:52852 - 35112 "A IN web.shop.svc.cluster.local.
       udp 44 false 512" NOERROR qr,aa,rd 86 0.000106004s
```

| 칸 | 값 | 뜻 |
|---|---|---|
| 물은 곳 | `10.42.0.4:42828` | 어느 Pod인지 찾을 때 봐요 |
| 질문 | `A IN web.shop.shop.svc…` | 무엇을 붙였는지 보여요 |
| 결과 | `NXDOMAIN` | 검색 도메인 때문이면 **정상**이에요 |
| 걸린 시간 | `0.000297254s` | 바깥으로 넘긴 질문은 훨씬 길어요 |

헤드리스 서비스에 `SRV`를 물으면 포트까지 줘요.

```text
$ dig _http._tcp.web-each.shop.svc.cluster.local SRV +short
0 33 80 10-42-0-7.web-each.shop.svc.cluster.local.
0 33 80 10-42-0-6.web-each.shop.svc.cluster.local.
0 33 80 10-42-0-8.web-each.shop.svc.cluster.local.
```

## 9. 실제 코드 및 설정 예시

**설정: 바깥 이름을 자주 찾는 앱의 `ndots` 낮추기.** `web.shop`처럼 점이 1개인 이름은 그대로 통해요.

```yaml
spec:
  template:
    spec:
      dnsConfig:
        options:
          - { name: ndots, value: "2" }
      containers: # 앱의 설정은 그대로
```

**설정: 스프링에서 안쪽과 바깥쪽 이름 적기.** DB처럼 HTTP가 아닌 곳은 끝에 점을 찍을 수 있지만, TLS로 접속하면 인증서의 이름과 맞는지 먼저 확인해요.

```yaml
shop:
  stock-url: http://stock          # 같은 이름 공간: 질문 1개
  user-url: http://user.account    # 다른 이름 공간: 질문 2개
  pay-url: https://api.pay.example # 바깥: ndots 2면 1개, 5면 4개
```

**설정: 안쪽 도메인만 다른 DNS로 넘기기.** 사내 DNS가 `corp.example`을 답하는 경우예요. 주소를 사내 DNS로 바꿔요. AWS에서는 같은 일을 리졸버 규칙(Resolver rule)으로 해요.

```text
corp.example:53 {
    cache 30
    forward . 10.9.0.53
}
```

**설정: 꼭대기를 로드 밸런서로 보내는 별칭(AWS CLI에 넘길 JSON).** AWS 계정이 필요해서 실행해 보지는 않았고, 공식 문서의 형식대로 적었어요.

```json
{ "Changes": [{ "Action": "UPSERT", "ResourceRecordSet": {
    "Name": "example.com", "Type": "A",
    "AliasTarget": {
      "HostedZoneId": "로드 밸런서의 CanonicalHostedZoneId",
      "DNSName": "my-lb-123.ap-northeast-2.elb.amazonaws.com",
      "EvaluateTargetHealth": true } } }] }
```

`HostedZoneId`는 **내 구역의 번호가 아니라 로드 밸런서가 속한 구역의 번호**예요. 내 구역의 번호를 넣기 쉬운 곳이에요.

## 10. 장점과 단점

| 장점 | 이유 | 단점 | 줄이는 방법 |
|---|---|---|---|
| 서비스를 이름만으로 불러요 | 검색 도메인을 붙여 줘요 | 바깥 이름에 헛걸음이 생겨요 | `ndots` 2 |
| 주소가 바뀌어도 앱을 안 고쳐요 | CoreDNS가 지켜보고 답을 바꿔요 | CoreDNS가 멈추면 모두 멈춰요 | 두 개 이상, 다른 노드에 |
| 안에서는 사설 주소로 가요 | 구역을 나눠요 | 사설 구역이 바깥 이름을 가려요 | 이름을 따로 정해요 |
| 꼭대기도 로드 밸런서로 보내요 | 별칭이 대신 찾아요 | AWS에서만 통해요 | 다른 회사에도 비슷한 기능이 있어요 |

## 11. 관련 기술과 비교

| 기준 | CoreDNS | VPC 리졸버 | Route 53 호스팅 영역 |
|---|---|---|---|
| 역할 | 클러스터 이름의 원본 + 넘기기 | 대신 찾기 | 내 도메인의 원본 |
| 누가 묻나요 | Pod | VPC 안의 서버와 CoreDNS | 전 세계의 리졸버 |
| 내가 관리하나요 | 네. 개수와 설정 | 아니요 | 레코드만 |
| 멈추면 | 클러스터 안의 모든 이름 | 바깥과 사설 구역의 이름 | 내 도메인 |

**NodeLocal DNSCache**는 노드마다 작은 DNS 저장소를 하나씩 두는 방법이에요. Pod은 자기 노드에 묻고, 그 뒤의 CoreDNS까지는 TCP로 가요. 질문이 많은 클러스터에서 패킷을 잃어 생기는 긴 기다림을 줄여요.

## 12. 실제 서비스 적용 사례

- **EKS**: AWS의 모범 사례는 바깥 서비스를 부르는 앱의 `ndots`를 2로 낮추고, CoreDNS를 끌 때 기다리는 시간(`lameduck`)을 30초로 두라고 해요. CoreDNS를 줄일 때 노드들이 옛 주소를 잊는 데 1~10초가 걸리기 때문이에요.
- **CoreDNS 개수 정하기**: 흔한 자동 조절은 노드 16대나 코어 256개마다 하나씩 늘려요. 질문의 수가 아니라 크기로 정하는 어림값이라, 질문이 많은 서비스는 지표를 보고 더 늘려요.
- **RDS 이름**: `mydb.abc123.ap-northeast-2.rds.amazonaws.com`은 점이 5개라 `ndots:5`에서도 헛걸음이 없어요. 점이 4개인 `my-bucket.s3.ap-northeast-2.amazonaws.com`은 네 번 물어요.

## 13. 장애 상황과 해결 방법

### 13.1 트래픽이 늘자 모든 서비스의 응답이 함께 느려져요

**상황**: CoreDNS의 CPU가 가득 찼고, 서로 상관없는 서비스들의 느린 요청이 같은 때에 늘었어요.

**원인**: 바깥 API를 매번 새로 찾는 앱이 질문을 네 배로 부풀렸어요. 커넥션을 다시 쓰지 않아 요청마다 이름을 찾는 앱이 흔한 범인이에요.

**확인**: CoreDNS의 지표 `coredns_dns_responses_total`에서 `NXDOMAIN`의 비율을 봐요. 절반이 넘으면 검색 도메인의 헛걸음이에요. 로그를 잠깐 켜서 어느 Pod이 많이 묻는지 찾아요.

**임시 해결**: CoreDNS의 개수를 늘려요. **근본 해결**: 그 앱의 `ndots`를 낮추고 커넥션 풀을 써요. **재발 방지**: 질문 수와 `NXDOMAIN` 비율, 응답 시간에 알림을 걸어요.

### 13.2 사설 구역을 만든 뒤 VPC 안에서 홈페이지가 안 열려요

**상황**: `api.example.com`을 안에서만 다르게 하려고 `example.com` 사설 구역을 만들었더니, 안의 서버에서 `www.example.com`이 없는 이름이 됐어요. 밖에서는 멀쩡해요.

**원인**: 사설 구역이 같은 이름의 공개 구역을 통째로 가려요.

**확인**: 안과 밖에서 같은 이름을 물어 견줘요. 안에서만 `NXDOMAIN`이고 `SOA`가 사설 구역의 것이면 맞아요.

**임시 해결**: 사설 구역에 `www`를 적거나 공개 DNS로 넘기기를 켜요. **근본 해결**: 사설 이름을 `internal.example.com` 아래로 옮겨요. **재발 방지**: 사설 구역을 만들 때 공개 구역의 레코드 목록과 견주는 단계를 넣어요.

### 13.3 노드 몇 대에서만 바깥 이름 찾기가 가끔 실패해요

**상황**: CoreDNS가 뜬 노드에서 바깥 이름만 가끔 시간 초과예요. 클러스터 안의 이름은 괜찮아요.

**원인**: AWS는 네트워크 인터페이스 하나가 VPC 리졸버로 보내는 패킷을 **초당 1,024개**로 막고, 이 한도는 늘릴 수 없어요. 인스턴스 메타데이터와 시간 맞추기도 같은 한도를 나눠 써요. CoreDNS가 한 노드에 몰리면 금방 닿아요.

**확인**: 그 노드에서 넘친 패킷의 수를 봐요. 숫자가 늘고 있으면 맞아요.

```bash
ethtool -S eth0 | grep linklocal_allowance_exceeded
```

**임시 해결**: CoreDNS를 늘리고 서로 다른 노드에 퍼뜨려요. **근본 해결**: 노드마다 저장소를 두고(NodeLocal DNSCache) 앱의 `ndots`를 낮춰요. **재발 방지**: 이 숫자를 지표로 모아요.

## 14. 자주 하는 오해

- **"전체 이름을 적으면 한 번만 찾는다."** `web.shop.svc.cluster.local`은 점이 4개라 네 번 찾아요. 끝에 점을 찍어야 전체 이름이에요.
- **"`NXDOMAIN`이 많으면 장애다."** 검색 도메인의 헛걸음은 정상적인 `NXDOMAIN`이에요. 마지막 질문의 결과를 봐요.
- **"별칭은 CNAME의 다른 이름이다."** CNAME은 묻는 쪽이 다시 찾고, 별칭은 Route 53이 찾아 주소를 줘요.
- **"가중치 10%면 사용자의 10%가 간다."** 질문의 10%예요. 사용자 천 명이 쓰는 리졸버도 한 번만 물어요.
- **"Route 53은 하나의 서버다."** 원본을 가진 호스팅 영역과 VPC의 리졸버는 역할이 달라요. 도메인 등록도 별개예요.

## 15. 실습

**환경**: Docker, 메모리 4GB 이상. [[11-02_DNS_계층과_서버의_역할|11-02 DNS 계층과 서버의 역할]]의 실습망에 진짜 쿠버네티스(k3s) 노드를 한 대 더해요. 바깥 이름은 실습망의 리졸버가 답하니 인터넷의 DNS는 쓰지 않아요.

**준비: 클러스터를 켜고 Pod과 서비스를 만들어요.** 처음에는 이미지를 받느라 몇 분 걸려요. 노드 컨테이너는 안에서 컨테이너를 만들어야 해서 `privileged`로 켜요. **내 컴퓨터의 실습에서만** 쓰는 설정이에요.

```bash
cd _examples/11-02 && . ./lib.sh && . ../11-10/kube.sh
$DC up -d && ready
k apply -f /lab/pods.yaml -f /lab/tools.yaml
k -n shop wait --for=condition=Ready pod --all --timeout=300s
coredns log.yaml
```

**Pod의 DNS 설정: `ndots:5`와 검색 도메인 셋이 있어요.**

```bash
in_pod app cat /etc/resolv.conf
```

**이름마다 질문 세기: 바깥 이름은 4개, 끝에 점을 찍으면 1개, 짧은 안쪽 이름은 1개예요.**

```bash
for name in api.example.com api.example.com. web web.shop \
            web.shop.svc.cluster.local; do
  echo "[$name]"; asked app "$name"
done
```

> [!quote]- 원본: 바깥 이름과 짧은 이름의 출력
> ```text
> [api.example.com]
> A    api.example.com.shop.svc.cluster.local.       NXDOMAIN
> A    api.example.com.svc.cluster.local.            NXDOMAIN
> A    api.example.com.cluster.local.                NXDOMAIN
> A    api.example.com.                              NOERROR
> [api.example.com.]
> A    api.example.com.                              NOERROR
> [web]
> A    web.shop.svc.cluster.local.                   NOERROR
> ```

**많이 찾아 보기: 기본값은 4,004개, `ndots`가 2인 Pod(`app2`)은 1,001개예요.** 준비로 한 번 더 찾아서 1,001번이에요. 다른 곳에서 온 질문이 몇 개 섞일 수 있어요.

```bash
many app api.example.com
many app2 api.example.com
```

**서비스 두 가지: 보통 서비스는 주소 1개, 헤드리스는 3개예요. Pod을 1개로 줄이면 몇 초 뒤 헤드리스만 1개로 줄어요.**

```bash
each() { in_pod tool dig +short web-each.shop.svc.cluster.local; }
in_pod tool dig +short web.shop.svc.cluster.local; each
k -n shop scale deploy/web --replicas=1; sleep 7
in_pod tool dig +short web.shop.svc.cluster.local; each
```

**안팎이 다르게: 클러스터 안에만 `example.com` 구역을 만들면 `api`는 `10.0.5.20`이 되고 `www`는 사라져요.** `pc`는 클러스터 밖의 컴퓨터예요.

```bash
coredns private.yaml
for name in api www; do
  echo "[$name] 밖: $(pc dig +short $name.example.com | tail -1)"
  echo "[$name] 안: $(in_pod tool dig $name.example.com |
    grep -E "status|^$name" | grep -oE "NXDOMAIN|NOERROR|10[.0-9]+" | tail -1)"
done
```

**더 해 보기**: `private.yaml`의 `file` 줄을 지우고 `forward . 172.28.62.53`을 넣으면 `www`는 돌아오고 `api`는 바깥 주소가 돼요. 둘 다 얻으려면 어떻게 해야 할까요? CoreDNS의 `hosts` 기능과 `fallthrough`를 찾아보세요.

**정리**: `$DC down -v`

**실패할 때 확인할 것**

- `ready`가 끝나지 않아요: `$DC logs node | tail`을 봐요. `cgroup v1`이라는 말이 있으면 오래된 Linux예요. `kube.yaml`의 `command`에 `--kubelet-arg=fail-cgroupv1=false`를 더해요.
- Pod이 `ErrImagePull`이에요: 노드가 Docker Hub에 닿지 못했어요. `docker save 이미지 | docker compose … exec -T node ctr -n k8s.io images import -`로 넣을 수 있어요.
- `asked`가 아무것도 안 보여 줘요: `coredns log.yaml`을 다시 해요.

## 16. 핵심 요약

- Pod의 질문은 CoreDNS, VPC 리졸버, 권한 서버의 순서로 넘어가요.
- 점이 `ndots`보다 적으면 검색 도메인을 먼저 붙이고, 같거나 많으면 그대로 먼저 찾아요.
- 헤드리스 서비스는 Pod의 주소를 모두 주고, Pod이 바뀌면 답도 바뀌어요.
- 사설 구역은 같은 이름의 공개 구역을 통째로 가려요.
- CoreDNS의 `cache`는 상한일 뿐, 짧은 TTL을 늘리지 않아요.

- 실무에서 특히: 바깥 API를 부르는 앱의 `ndots`를 확인해요.
- 면접에서 특히: 질문이 네 번 가는 순서를 `resolv.conf`로 설명해요.
- 장애 분석에서 특히: 안에서만 안 되는지, 밖에서만 안 되는지, 노드 몇 대만 그런지로 나눠요.

## 17. 이해도 검증

1. **(객관식)** 클러스터의 `ndots`가 5예요. 바깥 이름 중 헛걸음이 없는 것은?
   ① `api.pay.example` ② `my-bucket.s3.ap-northeast-2.amazonaws.com` ③ `mydb.abc123.ap-northeast-2.rds.amazonaws.com` ④ `example.com`
2. **(단답형)** `clusterIP: None`으로 만든, Pod의 주소를 모두 주는 서비스의 이름은?
3. **(단답형)** 구역의 꼭대기를 로드 밸런서로 보낼 때 쓰는 Route 53의 기능은?
4. **(계산)** 앱이 초당 300번 바깥 이름을 찾고, `A`와 `AAAA`를 함께 물어요. 검색 도메인이 셋이고 `ndots`가 5면 CoreDNS는 초당 몇 개를 받나요? `ndots`를 2로 낮추면요?
5. **(계산)** VPC가 `10.20.0.0/16`이면 VPC 리졸버의 주소는?
6. **(서술형)** 별칭을 쓰면 `dig`의 결과가 CNAME일 때와 어떻게 다른가요?
7. **(동작 원리)** `ndots`가 2인 Pod에서 `web.shop.svc`를 찾으면 왜 바깥으로 질문이 나가나요?
8. **(장애 분석)** VPC 안에서만 `docs.example.com`이 `NXDOMAIN`이에요. 공개 구역에는 있어요. 원인과 해결은?
9. **(설계)** 바깥 결제 API를 초당 수백 번 부르는 서비스를 클러스터에 올려요. DNS 쪽에서 무엇을 준비하나요?

> [!success]- 정답과 해설
> 1. **헛걸음이 없는 이름**: RDS의 이름(`mydb.abc123.…`)이에요. 점이 5개라 `ndots`보다 적지 않아서 그대로 먼저 찾아요. S3의 이름은 점이 4개예요.
> 2. **주소를 모두 주는 서비스**: 헤드리스 서비스예요.
> 3. **꼭대기의 레코드**: 별칭(Alias)이에요.
> 4. **질문의 수**: 300 × (검색 도메인 3 + 그대로 1) × 2종류 = 2,400개예요. `ndots`가 2면 300 × 1 × 2 = 600개예요. 이름의 점이 2개 이상일 때의 값이에요.
> 5. **리졸버의 주소**: 첫 주소 `10.20.0.0`에 2를 더한 `10.20.0.2`예요.
> 6. **`dig`의 차이**: 별칭은 `A` 한 줄만 보여요. CNAME은 가리키는 이름과 그 이름의 `A`가 함께 보여요.
> 7. **바깥으로 나감**: 점이 2개라 `ndots`보다 적지 않아서 적은 그대로 먼저 찾아요. CoreDNS는 `svc`라는 최상위 도메인을 모르니 바깥 리졸버에 넘겨요.
> 8. **안에서만 없음**: VPC에 `example.com` 사설 구역이 있고 `docs`가 거기 없어요. 사설 구역에 `docs`를 적거나 공개 DNS로 넘기기를 켜고, 길게는 사설 이름을 따로 나눠요.
> 9. **미리 준비할 것**: 앱의 `ndots`를 2로 낮추고, 커넥션 풀로 이름 찾기의 횟수를 줄여요. CoreDNS를 여러 노드에 퍼뜨리고 NodeLocal DNSCache를 검토해요. `NXDOMAIN` 비율과 응답 시간, 인터페이스 한도의 초과 수를 지표로 봐요.

## 18. 예상 기술 면접 질문

**Q1. 쿠버네티스에서 서비스 이름으로 통신이 되는 과정을 설명해 주세요.**

- 답변: Pod의 resolv.conf에 CoreDNS의 주소와 검색 도메인이 있어요. 앱이 짧은 이름을 찾으면 검색 도메인을 붙여 CoreDNS에 묻고, CoreDNS는 쿠버네티스의 서비스 정보를 보고 가상 주소를 답해요. 그 주소로 보낸 패킷은 노드의 규칙이 Pod 하나로 바꿔 보내요.
- 꼬리 질문: 헤드리스 서비스라면? (가상 주소 없이 Pod의 주소를 모두 답하고 앱이 골라요.)

**Q2. ndots가 무엇이고 왜 문제가 되나요?**

- 답변: 이름의 점이 이 수보다 적으면 검색 도메인을 먼저 붙여 찾게 하는 값이에요. 쿠버네티스는 5라서 바깥 이름 대부분이 세 번 헛걸음을 해요. CoreDNS의 부하와 지연이 커져서, 바깥을 많이 부르는 앱은 2로 낮춰요.
- 꼬리 질문: 1로 낮추면 안 되나요? (점이 1개인 `web.shop` 같은 이름이 바깥에 먼저 나가요.)

**Q3. Route 53의 별칭과 CNAME은 어떻게 다른가요?**

- 답변: 별칭은 Route 53이 대상을 대신 찾아 A나 AAAA로 답해요. 그래서 구역의 꼭대기에도 쓸 수 있고, AWS 자원을 가리키면 질문 요금이 없고 상태에 따라 넘길 수 있어요. CNAME은 표준 레코드이고 어떤 이름이든 가리켜요.
- 꼬리 질문: 별칭의 TTL은? (AWS 자원을 가리키면 내가 정할 수 없어요.)

**Q4. 같은 도메인이 사내와 사외에서 다르게 풀리게 하려면 어떻게 하나요? 주의할 점은?**

- 답변: VPC에 같은 이름의 사설 호스팅 영역을 만들어요. 사설 구역이 공개 구역을 통째로 가리기 때문에, 사설 쪽에 없는 이름은 NXDOMAIN이 돼요. 그래서 사설 이름을 하위 도메인으로 나누거나 공개 DNS로 넘기는 설정을 켜요.
- 꼬리 질문: 사외 재택근무자는? (VPN을 켰을 때 사내 도메인만 사내 DNS로 보내게 설정해요.)

**Q5. CoreDNS가 멈추면 어떤 일이 생기나요? 어떻게 대비하나요?**

- 답변: 이미 맺은 연결은 그대로지만, 새로 이름을 찾는 모든 요청이 실패하거나 오래 기다려요. 두 개 이상을 다른 노드에 두고, 끌 때 잠시 기다리게 하고, 노드마다 저장소를 둬요. 앱에서는 커넥션을 다시 써서 이름 찾기를 줄여요.
- 꼬리 질문: 어떤 지표를 보나요? (질문 수, SERVFAIL과 NXDOMAIN의 비율, 응답 시간이에요.)

## 19. 참고 자료

2026-12-24에 확인했어요.

- [Kubernetes: DNS for Services and Pods](https://kubernetes.io/docs/concepts/services-networking/dns-pod-service/)
- [Kubernetes: Using NodeLocal DNSCache in Kubernetes Clusters](https://kubernetes.io/docs/tasks/administer-cluster/nodelocaldns/)
- [CoreDNS 1.15.0: kubernetes 플러그인](https://github.com/coredns/coredns/blob/v1.15.0/plugin/kubernetes/README.md) (TTL의 기본값)
- [CoreDNS 1.15.0: cache 플러그인](https://github.com/coredns/coredns/blob/v1.15.0/plugin/cache/README.md)
- [CoreDNS 1.15.0: autopath 플러그인](https://github.com/coredns/coredns/blob/v1.15.0/plugin/autopath/README.md)
- [kubeadm 1.37의 기본 Corefile](https://github.com/kubernetes/kubernetes/blob/release-1.37/cmd/kubeadm/app/phases/addons/dns/manifests.go)
- [Amazon Route 53: Choosing between alias and non-alias records](https://docs.aws.amazon.com/Route53/latest/DeveloperGuide/resource-record-sets-choosing-alias-non-alias.html)
- [Amazon Route 53: Choosing a routing policy](https://docs.aws.amazon.com/Route53/latest/DeveloperGuide/routing-policy.html)
- [Amazon Route 53: Considerations when working with a private hosted zone](https://docs.aws.amazon.com/Route53/latest/DeveloperGuide/hosted-zone-private-considerations.html)
- [Amazon Route 53: VPC Resolver availability and scaling](https://docs.aws.amazon.com/Route53/latest/DeveloperGuide/resolver-availability-scaling.html) (초당 1,024개)
- [AWS CloudFormation: Route 53 RecordSet AliasTarget](https://docs.aws.amazon.com/AWSCloudFormation/latest/TemplateReference/aws-properties-route53-recordset-aliastarget.html)
- [Amazon VPC: Understanding Amazon DNS](https://docs.aws.amazon.com/vpc/latest/userguide/AmazonDNS-concepts.html)
- [Amazon EKS Best Practices: Cluster Services](https://docs.aws.amazon.com/eks/latest/best-practices/scale-cluster-services.html)
