---
id: 30-41
title: 장애 Kubernetes DNS
part: "30 네트워크 장애 분석과 트러블슈팅"
status: 초안
verified: 2026-12-25
lab: true
tags: [network]
aliases: [CoreDNS 부하, CoreDNS 과부하, Temporary failure in name resolution, Try again, EAI_AGAIN, NXDOMAIN 비율]
---

# 30-41. 장애 Kubernetes DNS

**앱 하나가 결제사를 자주 불렀을 뿐인데, 왜 다른 앱들까지 서로를 못 찾을까요?**

> **한 문장 답**: 바깥 이름 하나에 질문이 **여덟 번** 나가서, 모두가 함께 쓰는 이름 안내소가 밀렸기 때문이에요.

![[네트워크_30-41_대표.svg]]

**기억할 세 줄**

1. 바깥 이름을 그냥 쓰면 여섯 번은 헛걸음이에요.
2. 이름 안내소가 밀리면 **상관없는 앱의 이름 찾기**도 실패해요.
3. 안내소를 늘리기 전에 **질문을 줄여요.**

## 0. 학습 정보

- **목표**: CoreDNS가 밀린 것을 알아보고, 누가 무엇을 많이 묻는지 찾아 줄여요.
- **선행 지식**: [[11-10_Route_53과_CoreDNS|11-10 Route 53과 CoreDNS]], [[26-07_CoreDNS와_서비스_탐색|26-07 CoreDNS와 서비스 탐색]]
- **난이도**: 보통
- **관련 장**: [[30-02_장애_DNS_조회_실패|30-02 장애 DNS 조회 실패]], [[30-03_장애_UnknownHostException|30-03 장애 UnknownHostException]], [[18-08_HTTP_커넥션_풀|18-08 HTTP 커넥션 풀]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:---:|:---:|:---:|:---:|:---:|
| CoreDNS 부하 | 2 | 4 | 5 | 3 | 5 |

## 1. 한 문장 정의

**CoreDNS 과부하는** 클러스터의 이름을 답하는 CoreDNS가 받을 수 있는 것보다 많은 질문을 받아, 답이 늦거나 안 오는 상태예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 건물에 하나뿐인 안내 데스크
> 한 손님이 바깥 식당을 물을 때마다 "1층에 있나요? 2층에 있나요? 3층에 있나요?"부터 물어요. 줄이 길어져서, 화장실만 물으려던 사람도 한참 서 있어요.

**비유와 다른 점**: 사람은 줄이 길면 돌아가요. 프로그램은 답이 안 오면 **같은 질문을 또 보내서** 줄을 더 늘려요.

## 4. 핵심 개념

### 4.1 발생 상황

할인 행사 첫날 정오예요. 정산 앱이 결제사 `pay.example.com`을 1초에 200번 불러요. 부를 때마다 새 연결을 열어서 이름도 매번 새로 찾아요. 몇 초 뒤, 결제와 상관없는 앱들도 대여 서비스 `bikes`를 못 찾기 시작해요.

### 4.2 누가 무엇을 보나요

| 누가 | 보는 것 |
|---|---|
| 손님 | 결제도, 자전거 목록도 한참 돌다 실패 |
| 정산 앱 | 이름 찾기가 3초, 14초로 늘다가 모두 실패 |
| 다른 앱 | 평소처럼 `bikes`를 부르는데 열에 넷에서 아홉은 실패 |
| `kubectl get pods` | CoreDNS는 `1/1 Running` |

### 4.3 예상 로그

부르는 앱의 기록이에요. Alpine 이미지는 `Try again`, Debian이나 Ubuntu 이미지는 `Temporary failure in name resolution`이라고 써요. 둘 다 "없다"가 아니라 **"답을 못 받았다"예요.**

```text
[Errno -3] Try again
```

CoreDNS의 기록이에요. 1초마다 자기 자신을 불러 보는데, 그것마저 1초 넘게 걸렸어요.

```text
[WARNING] plugin/health: Local health request to
"http://:8080/health" took more than 1s: 2.100770816s
```

### 4.4 한 앱의 질문이 모두의 줄을 막아요

![[네트워크_30-41_함께_무너짐.svg]]

Pod의 설정에는 검색 도메인이 셋 있고 `ndots:5`예요. 점이 5개보다 적은 이름은 검색 도메인부터 붙여 봐요. 이름 넷에 IPv4와 IPv6를 따로 물으니 여덟 번이에요. 규칙은 [[11-10_Route_53과_CoreDNS|11-10 Route 53과 CoreDNS]]에서 다뤘어요.

1초에 200번이면 질문은 1,600번이에요. CoreDNS가 쓸 CPU를 0.03으로 묶어 두니 그만큼 답하지 못했어요. 끝에 점을 찍으면 같은 200번이 질문 400번이라 버텼어요.

밀리기 시작하면 스스로 잘 못 돌아와요. 앱은 기다리다 **다시 묻고**, CoreDNS는 앱이 이미 포기한 질문에도 답해요.

### 4.5 원인은 하나가 아니에요

| 못 찾는 모양 | 원인 |
|---|---|
| 바쁠 때, 모든 앱이, 점점 심해짐 | 질문이 많아 CoreDNS가 밀림 |
| 늘 일정한 비율로 5초쯤 멈춤 | CoreDNS 하나나 그 노드가 말없이 죽음([[26-07_CoreDNS와_서비스_탐색\|26-07 CoreDNS와 서비스 탐색]]) |
| 한 노드의 Pod만 | 그 노드의 길이나 kube-proxy([[26-14_Kubernetes_네트워크_장애_분석\|26-14 Kubernetes 네트워크 장애 분석]]) |
| 바깥 이름만 | CoreDNS가 물어보는 바깥 리졸버([[30-02_장애_DNS_조회_실패\|30-02 장애 DNS 조회 실패]]) |
| 한 앱의 모든 이름이 시간 초과 | 네트워크 정책이 53번을 막음([[26-09_NetworkPolicy와_Egress\|26-09 NetworkPolicy와 Egress]]) |
| 한 이름만 바로 "없음" | 이름이나 이름공간을 틀림([[30-03_장애_UnknownHostException\|30-03 장애 UnknownHostException]]) |

## 6. 내부 동작 원리

### 6.1 먼저 볼 것

1. "없다"인지 "답을 못 받았다"인지 오류의 글로 나눠요.
2. 안쪽 이름과 바깥 이름, 여러 앱에서 함께 실패하는지 봐요. 함께면 CoreDNS예요.
3. CoreDNS가 쓰는 CPU가 **한도(limit)에** 닿았는지 봐요.
4. 질문의 수가 평소의 몇 배인지 봐요.

### 6.2 명령과 지표

**명령: 누가 무엇을 많이 묻는지 세기.** CoreDNS가 있는 노드에서 3초 동안 잡아 세요. `10.42.0.9`는 CoreDNS Pod의 주소로, `cni0`은 노드의 Pod 다리 이름으로 바꿔요.

```bash
timeout 3 tcpdump -lnn -i cni0 "udp dst port 53 and dst host 10.42.0.9" \
  | awk '{ for (i = 6; i < NF; i++) if ($i ~ /^A+\?$/) print $3, $(i + 1) }' \
  | sed -E 's/\.[0-9]+ / /' | sort | uniq -c | sort -rn | head -5
```

**답**: 한 Pod이 결제사 이름에 검색 도메인을 붙여 묻고 있어요.

```text
1242 10.42.0.3 pay.example.com.default.svc.cluster.local.
 783 10.42.0.3 pay.example.com.svc.cluster.local.
 317 10.42.0.3 pay.example.com.cluster.local.
 248 10.42.0.3 pay.example.com.
  28 10.42.0.3 bikes.default.svc.cluster.local.
```

수가 아래로 갈수록 적은 것도 단서예요. 앞 질문의 답이 안 와서 **다음 이름까지 가지도 못했어요.**

주소의 주인은 `kubectl get pods -A -o wide`에서, CPU 한도는 `kubectl -n kube-system describe deploy coredns`의 `Limits`에서 봐요.

**지표**: 노드에 들어가지 않아도 볼 수 있어요.

| 지표 | 읽는 법 |
|---|---|
| `coredns_dns_requests_total` | 1초에 받은 질문. 갑자기 몇 배면 의심해요 |
| `coredns_dns_responses_total`의 `rcode="NXDOMAIN"` | "없음"의 비율. 이 사고에서는 넷 중 셋 |
| `coredns_health_request_duration_seconds` | 자기 검사의 시간. 늘면 **밀리는 중** |
| `container_cpu_cfs_throttled_periods_total` | CPU 한도에 걸려 멈춘 횟수 |

### 6.3 좁혀 가기

1. 오류가 `Try again`이에요. 이름이 틀린 게 아니라 답이 안 와요.
2. 여러 앱이 안쪽 이름도 못 찾아요. 함께 쓰는 CoreDNS를 의심해요.
3. CoreDNS는 `Running`이고 다시 켜진 적도 없어요. 그런데 CPU가 한도에 붙어 있어요.
4. 질문을 세니 Pod 하나가 대부분이고 넷 중 셋이 "없음"이에요. 결제사 이름에 검색 도메인이 붙었어요.

## 7. 시각화

**클러스터 안에서 이름을 못 찾을 때**

```mermaid
flowchart TB
    A{"오류가<br/>없음인가요?"}
    A -- 없음 --> B["이름과<br/>이름공간 확인"]
    A -- 답이 안 옴 --> C{"여러 앱이<br/>함께인가요?"}
    C -- 한 앱만 --> D["네트워크 정책<br/>그 노드의 길"]
    C -- 함께 --> E["CoreDNS의 CPU<br/>질문의 수"]
```

## 13. 장애 상황과 해결 방법

### 13.1 지금 할 일

CoreDNS를 늘려요. 여섯으로 늘리니 0.2초로 돌아왔어요. 넷으로는 모자라서 1초가 넘게 걸렸어요.

```bash
kubectl -n kube-system scale deploy coredns --replicas 6
```

관리형 쿠버네티스는 CoreDNS의 수를 스스로 맞추기도 해요. 손으로 바꾼 수가 되돌아가면 그 설정에서 최소 수를 올려요.

### 13.2 근본 해결

질문을 줄여요. 같은 CPU, 같은 1초 200번에서 견준 거예요.

![[네트워크_30-41_고치기.svg]]

**설정: 바깥 이름을 자주 부르는 Pod만 `ndots`를 2로.** 점이 2개 이상인 이름은 적은 그대로 먼저 찾아요.

```yaml
spec:
  dnsConfig:
    options: [{ name: ndots, value: "2" }]
```

`bikes`나 `bikes.default`는 그대로 돼요. `bikes.default.svc`처럼 점이 2개인 안쪽 이름은 바깥에 먼저 물으니, 끝까지 적거나 짧게 적어요.

그다음은 **연결 재사용**이에요. 커넥션 풀이 연결을 다시 쓰면 이름을 찾을 일도 줄어요([[18-08_HTTP_커넥션_풀|18-08 HTTP 커넥션 풀]]).

### 13.3 다시 안 나게

- 앱의 부하 테스트에서 **1초에 나가는 DNS 질문**도 세요.
- CoreDNS가 노드 수나 부하에 맞춰 늘게 해요.
- 노드마다 저장소를 두면(NodeLocal DNSCache) 되풀이한 질문이 노드 안에서 끝나요([[26-07_CoreDNS와_서비스_탐색|26-07 CoreDNS와 서비스 탐색]]).
- "없음"의 비율과 자기 검사의 시간에 알림을 걸어요.

### 13.4 하면 안 되는 것

| 하기 쉬운 것 | 왜 안 되나 |
|---|---|
| 이름을 못 찾으면 바로 다시 찾게 해요 | 질문이 더 늘어 더 밀려요 |
| CoreDNS를 모두 다시 켜요 | 저장해 둔 답이 사라지고, 질문의 수는 그대로예요 |
| 결제사의 IP를 앱에 적어요 | 결제사가 주소를 바꾸는 날 멈춰요 |
| 늘리고 끝내요 | 다음 행사에서 같은 일이 나요 |

## 14. 자주 하는 오해

- **"CoreDNS가 `Running`이니 DNS는 정상이에요."** 켜져 있어도 밀릴 수 있어요. 살아 있는지 보는 검사는 이번에도 CoreDNS를 다시 켜지 않았어요.
- **"답을 저장하니 같은 이름은 부담이 없어요."** CoreDNS는 답을 저장하지만, 질문을 **받아서 답하는 일**은 매번 해요. 앱 쪽에 저장하는 곳이 없으면 질문은 그대로 와요.

## 15. 실습

**환경**: [[26-01_Kubernetes_네트워크_모델|26-01 Kubernetes 네트워크 모델]]의 클러스터를 켜요. `outside`는 바깥 이름 `pay.example.com`을 흉내 내요. `both 이름`은 그 이름을 1초에 200번 찾으면서, 1초에 5번 `bikes`도 찾아 결과를 보여 줘요.

**준비**

```bash
cd _examples/30-41 && . ./more.sh && up && outside
```

**질문 세기: 이름 20번에 그냥은 160번, 점을 찍으면 40번이에요.**

```bash
per pay.example.com; per pay.example.com.
```

**CPU를 0.03으로 묶고 부르면: 결제사는 몇 초 뒤부터 거의 모두, `bikes`도 함께 실패해요.** `bikes`의 실패는 돌릴 때마다 열에 넷에서 아홉까지 달랐어요. `찾음`과 `못 찾음`을 더해 400이 안 되면, 나머지는 아직 기다리는 중이에요.

```bash
small 30; ( both pay.example.com 12 & sleep 3; who; wait )
```

**점을 찍으면: 같은 CPU에서 모두 찾아요.**

```bash
sleep 5; both pay.example.com.
```

**`ndots`를 2로 둔 Pod: 점 없이도 모두 찾아요.**

```bash
k apply -f /ex/30-41/pay2.yaml; k wait --for=condition=Ready pod/pay2
load pay.example.com 200 8 pay2
```

**CoreDNS를 여섯으로 늘리면: 그냥 불러도 다시 돼요.**

```bash
grow 6 30; load pay.example.com 200 8
```

**정리**: `down`

## 16. 핵심 요약

- "없다"와 "답을 못 받았다"는 다른 사고예요.
- 바깥 이름은 `ndots: 2`나 끝의 점으로 질문을 넷 중 하나로 줄여요.
- 급하면 늘리고, 그날 안에 줄여요.

**장애 분석에서 특히**: 실패한 앱이 아니라 **많이 묻는 앱**이 범인이에요.

## 17. 이해도 검증

1. **(객관식)** 여러 앱에서 안쪽 이름까지 `Temporary failure in name resolution`이 나요. 가장 먼저 볼 것은? ① 이름의 철자 ② CoreDNS의 CPU와 질문 수 ③ 인증서 ④ 데이터베이스
2. **(단답형)** `ndots:5`인 Pod에서 점이 2개인 바깥 이름을 찾아요. 검색 도메인이 셋이고 IPv4와 IPv6를 함께 물으면 질문은 몇 번인가요?
3. **(동작 원리)** 결제사 이름을 많이 찾았는데 `bikes`도 실패한 까닭을 쓰세요.
4. **(서술형)** CoreDNS가 밀리기 시작하면 왜 저절로 잘 안 돌아오나요?
5. **(장애 분석)** CoreDNS가 받은 질문의 75%가 "없음"이에요. 무엇을 의심하고 어떻게 확인하나요?
6. **(응용)** `ndots`를 1로 낮추면 `bikes.default`는 어떻게 되나요?

> [!success]- 정답과 해설
> 1. **먼저 볼 것**: CoreDNS의 CPU와 질문 수예요. 여러 앱이 안쪽 이름까지 답을 못 받으면 함께 쓰는 곳이 밀린 거예요.
> 2. **질문의 수**: (검색 도메인 3 + 그대로 1) × 2 = 8번이에요.
> 3. **`bikes`도 실패한 까닭**: 모든 Pod이 같은 CoreDNS에 물어요. 결제사 질문이 CPU를 다 써서 `bikes`의 질문도 줄에서 기다리다 시간이 지났어요.
> 4. **안 돌아오는 까닭**: 답을 못 받은 앱이 다시 물어 질문이 늘고, CoreDNS는 이미 포기한 질문에도 답하느라 CPU를 써요.
> 5. **"없음"이 75%**: 바깥 이름에 검색 도메인이 붙은 거예요. 질문을 잡아 `pay.example.com.default.svc.cluster.local`처럼 붙은 이름과 보낸 Pod을 찾아요.
> 6. **`ndots`가 1일 때**: 점이 1개라 적은 그대로 먼저 바깥에 묻고, 없다는 답을 받은 뒤 검색 도메인을 붙여 찾아요. 되기는 하지만 헛걸음이 안쪽 이름으로 옮겨 가요.

## 18. 예상 기술 면접 질문

**Q1. 쿠버네티스에서 갑자기 여러 서비스가 이름을 못 찾아요. 어떻게 하나요?**

- 답변: "없음"인지 답이 안 온 것인지부터 나눠요. 여러 앱이 안쪽 이름까지 답을 못 받으면 CoreDNS의 CPU 한도와 질문 수, NXDOMAIN 비율을 봐요. 급하면 CoreDNS를 늘리고, 질문을 많이 보내는 Pod을 찾아 `ndots`를 낮추고 연결을 재사용하게 해요. 그 뒤에 자동으로 늘리는 설정과 노드의 저장소를 검토해요.
- 꼬리 질문: 왜 처음부터 `ndots`가 5인가요? (`이름.이름공간.svc`처럼 줄여 쓴 안쪽 이름을 검색 도메인으로 찾게 하려는 값이에요)

## 19. 참고 자료

2026-12-25에 확인했어요. 시간과 수는 k3s 1.37에서 CoreDNS의 CPU를 0.03으로 묶고 잰 것이라, 실제 클러스터가 버티는 수와는 달라요. `container_cpu_cfs_throttled_periods_total`은 문서로만 봤어요. 할인 행사 이야기는 설명을 위해 만든 것이에요.

- [Kubernetes: DNS for Services and Pods](https://kubernetes.io/docs/concepts/services-networking/dns-pod-service/): 검색 도메인과 `ndots:5`, `dnsConfig`로 바꾸는 법
- [Kubernetes: Debugging DNS Resolution](https://kubernetes.io/docs/tasks/administer-cluster/dns-debugging-resolution/): CoreDNS와 Pod의 설정을 보는 차례
- [Kubernetes: Autoscale the DNS Service in a Cluster](https://kubernetes.io/docs/tasks/administer-cluster/dns-horizontal-autoscaling/): 노드와 CPU 수에 맞춰 늘리는 법
- [CoreDNS: health 플러그인](https://coredns.io/plugins/health/): 자기 검사의 시간이 늘면 밀리는 중이라는 설명
- [CoreDNS: prometheus 플러그인](https://coredns.io/plugins/metrics/): 질문과 답의 지표
- [cAdvisor: Prometheus metrics](https://github.com/google/cadvisor/blob/master/docs/storage/prometheus.md): CPU 한도에 걸린 횟수의 지표
