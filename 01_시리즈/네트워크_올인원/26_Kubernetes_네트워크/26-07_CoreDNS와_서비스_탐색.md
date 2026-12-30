---
id: "26-07"
title: "CoreDNS와 서비스 탐색"
part: "26 Kubernetes 네트워크"
status: 초안
verified: 2026-12-25
lab: "k3s v1.37.4(Kubernetes 1.37), CoreDNS 1.15.0, Flannel, kube-proxy iptables 모드"
tags: [network]
aliases: [서비스 탐색, Service Discovery, 클러스터 DNS, kube-dns, NodeLocal DNSCache, serve_stale, dnsPolicy, ClusterFirstWithHostNet, lameduck]
---

# 26-07. CoreDNS와 서비스 탐색

**CoreDNS를 두 개 켜 뒀는데 하나가 멈췄어요. 앱은 다시 물어보니까 괜찮을까요?**

> **한 문장 답**: 아니요. 다시 물어도 **같은 곳**으로 가서, 이름 찾기의 절반이 5초에서 20초를 기다리다 실패해요.

![[네트워크_26-07_대표.svg]]

**기억할 세 줄**

1. CoreDNS도 **서비스 뒤의 Pod**이에요. 앞 장의 규칙과 연결 추적을 똑같이 지나요.
2. 노드마다 **저장소**(NodeLocal DNSCache)를 두면 자주 찾는 이름은 노드 안에서 끝나요.
3. **"없다"는 답도 저장**돼요. 서비스를 만들기 전에 물은 앱은 몇 초 더 못 찾아요.

## 0. 학습 정보

- **목표**
  - 이름 찾기 하나가 지나는 길을 그려요.
  - CoreDNS 하나가 멈췄을 때 앱이 겪는 일을 재현해요.
  - 노드마다 저장소를 두고 무엇이 좋아지고 무엇이 그대로인지 재요.
- **선행 지식**: [[11-10_Route_53과_CoreDNS|11-10 Route 53과 CoreDNS]], [[26-05_Service의_종류|26-05 Service의 종류]], [[26-06_kube-proxy의_동작_방식|26-06 kube-proxy의 동작 방식]]
- **난이도**: 보통
- **관련 장**: [[11-04_DNS_캐시의_층|11-04 DNS 캐시의 층]], [[11-11_DNS_장애_분석|11-11 DNS 장애 분석]], [[22-12_서비스_메시|22-12 서비스 메시]], [[26-11_Probe와_롤링_업데이트의_연결_처리|26-11 Probe와 롤링 업데이트의 연결 처리]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 서비스 탐색 | 4 | 5 | 5 | 5 | 4 |
| CoreDNS로 가는 길 | 3 | 4 | 5 | 4 | 5 |
| NodeLocal DNSCache | 3 | 2 | 5 | 3 | 4 |
| 없다는 답의 저장 | 3 | 4 | 4 | 3 | 4 |

이름의 모양과 `ndots`는 [[11-10_Route_53과_CoreDNS|11-10 Route 53과 CoreDNS]]에서 다뤘어요. 여기서는 **길과 고장**을 봐요.

## 1. 한 문장 정의

**서비스 탐색**(Service Discovery)은 "대여"라는 이름만 아는 앱이 지금 연결할 주소를 알아내는 일이에요. 쿠버네티스에서는 **CoreDNS**라는 DNS 서버가 그 답을 줘요.

## 2. 쉽게 이해하기

> [!tip] 비유: 건물의 안내 데스크
> 안내 데스크에 "대여 창구가 어디예요?"라고 물으면 번호를 알려 줘요. 데스크가 둘이면 줄도 둘로 나뉘어요. 자주 묻는 것은 층마다 붙인 메모에서 바로 봐요.

**비유와 다른 점**: 사람은 데스크가 비었으면 옆 데스크로 가요. DNS 질문은 어느 데스크로 갈지 커널이 정하고, 앱은 빈 데스크인지도 몰라요.

## 3. 등장 배경

Pod의 주소는 배포할 때마다 바뀌어서 설정 파일에 적을 수 없어요. 처음에는 서비스의 주소를 **환경 변수**로 넣어 줬어요. 그런데 앱보다 나중에 만든 서비스는 알 길이 없었어요.

DNS는 물을 때마다 지금의 답을 줘요. 앱을 고칠 필요도 없고, 어떤 언어든 이미 쓸 줄 알아요.

## 4. 핵심 개념

### 4.1 CoreDNS를 찾는 주소도 서비스예요

Pod이 켜질 때 kubelet이 `/etc/resolv.conf`를 적어 줘요.

```text
search default.svc.cluster.local svc.cluster.local cluster.local
nameserver 10.43.0.10
options ndots:5
```

`10.43.0.10`은 `kube-dns`라는 서비스의 주소예요. 뒤에 CoreDNS Pod들이 있어요. 옛 DNS 서버의 이름을 그대로 써서 이름이 달라요.

그래서 DNS 질문도 [[26-06_kube-proxy의_동작_방식|26-06 kube-proxy의 동작 방식]]의 길을 지나요. 노드의 규칙이 CoreDNS Pod 하나를 고르고, 짝을 연결 추적에 적어요.

### 4.2 하나가 말없이 멈추면 다시 물어도 같은 곳으로 가요

노드 2가 갑자기 꺼진 것처럼, 노드 2의 CoreDNS로 가는 질문을 말없이 버렸어요.

![[네트워크_26-07_같은_곳.svg]]

첫 질문이 운 나쁘게 노드 2로 갔어요. 5초 뒤 **같은 포트로** 다시 물으니 연결 추적에 적힌 짝대로 또 노드 2로 갔어요. 그다음에는 다른 이름(`bikes`)으로 새로 물었고, 이번에도 노드 2가 걸렸어요.

| 이름을 찾은 앱 | 바로 찾음 | 실패 |
|---|---|---|
| Alpine(musl)의 앱, 20번 | 11번 | 9번, 5초 뒤에 |
| Ubuntu(glibc)의 앱, 20번 | 6번 | 9번은 10초, 5번은 20초 뒤에 |

glibc에서 10초 뒤에 실패한 것은 까닭도 틀리게 말해요. 앞의 이름은 답을 못 받고, 마지막에 물은 `bikes`만 산 CoreDNS로 가서 "그런 이름은 없어요"를 받았거든요. 그래서 앱의 로그에는 **`Name or service not known`**, 곧 이름이 없다고 남아요.

**언제까지 이런가**: 노드가 꺼진 것을 컨트롤 플레인이 알아채는 데 기본 50초가 걸려요. 그 뒤에야 목록에서 빠져요.

### 4.3 노드마다 저장소를 두면 길이 짧아져요

![[네트워크_26-07_두_길.svg]]

**NodeLocal DNSCache**는 노드마다 하나씩 도는 작은 DNS 저장소예요. 앱의 설정은 안 고쳐요. 노드가 `10.43.0.10`을 **자기 주소로 가져와서** 직접 받아요.

| | 없을 때 | 있을 때 |
|---|---|---|
| 질문 하나 | 123부터 136마이크로초 | 84부터 100마이크로초 |
| 연결 추적의 자리 | 질문마다 하나, 30초 | 안 써요 |
| CoreDNS 하나가 멈췄을 때 이어서 40번 | 절반쯤 실패 | 모두 바로 |

**왜 연결 추적을 안 쓰나**: 저장소를 켤 때 "이 주소의 53번은 추적하지 마요"라는 규칙을 함께 넣어요. 추적하지 않으면 주소를 바꿀 필요도 없어요.

**한계**: 저장소에 없는 이름은 CoreDNS까지 가야 해요. 11초에 한 번씩만 새 이름을 물으면 매번 새 TCP 연결이 필요해서, 16번 중 **8번이 5초 뒤에 실패**했어요. 3번은 2.5초 걸려 답을 받았어요. 질문이 잦으면 산 CoreDNS와 맺은 연결을 계속 써서 괜찮아요.

### 4.4 저장소의 답도 5초면 끝나요

CoreDNS를 모두 껐더니 저장소가 있는 앱도 **5초 안에** 이름을 못 찾기 시작했어요. 클러스터 이름의 수명이 5초였거든요. kubeadm으로 만든 클러스터는 30초예요.

저장소에 `serve_stale`을 켜면 달라요. 새 답을 못 받을 때 **수명이 지난 답이라도** 줘요. 똑같이 모두 껐는데 재는 동안(30초) 한 번도 실패하지 않았어요.

보통 서비스의 주소는 거의 안 바뀌니 옛 답이어도 맞아요. Headless Service는 Pod의 주소라 **이미 없는 곳**을 알려 줄 수 있어요.

### 4.5 "없다"는 답도 저장돼요

![[네트워크_26-07_먼저_묻기.svg]]

앱이 먼저 `soon`을 물었고, 3초 뒤에 서비스를 만들었어요. 앱은 5.3초가 되어서야 찾았어요. CoreDNS가 "없다"를 5초 저장했기 때문이에요.

**묻기 전에** 만든 서비스는 바로 찾아요. 배포할 때 서비스를 앱보다 먼저 만들면 이 기다림이 없어요.

### 4.6 서비스를 찾는 다른 방법들

| 방법 | 누가 답을 주나 | 알아 둘 점 |
|---|---|---|
| 환경 변수 `BIKES_SERVICE_HOST` | kubelet이 Pod을 켤 때 | 나중에 만든 서비스는 없어요 |
| DNS | CoreDNS | 저장된 동안 옛 답이에요 |
| 쿠버네티스 API를 지켜보기 | API 서버 | 바로 알아요. 권한과 전용 라이브러리가 필요해요 |
| 등록소(Eureka, Consul) | 앱이 스스로 등록해요 | 클러스터 밖의 앱도 넣을 수 있어요 |

쿠버네티스 안의 앱끼리라면 DNS로 충분해요. 서비스의 주소가 안 바뀌니 등록소를 따로 둘 까닭이 거의 없어요.

> [!note]- 더 깊이: `hostNetwork`를 쓰는 Pod은 `bikes`를 못 찾아요
> 노드의 네트워크를 그대로 쓰는 Pod은 DNS 설정도 **노드의 것**을 물려받아요. 실습에서는 `nameserver 8.8.8.8`이 적혀 있었고, `bikes`를 물으니 이름이 없다고 했어요.
>
> `dnsPolicy: ClusterFirstWithHostNet`을 적으면 `10.43.0.10`으로 바뀌어 바로 찾았어요. 보통 Pod의 기본값은 `ClusterFirst`인데, 이름이 `Default`인 값은 기본값이 아니라 "노드의 것을 물려받기"예요.

## 5. 내부 구조

- **CoreDNS Pod**: 서비스와 EndpointSlice를 API 서버에서 지켜보며 메모리에 담아 둬요. 질문이 올 때마다 API 서버에 묻지 않아요.
- **`kube-dns` 서비스**: CoreDNS Pod들 앞의 주소예요. UDP 53과 TCP 53을 함께 열어요.
- **kubelet**: `--cluster-dns`에 적힌 주소를 Pod의 `resolv.conf`에 적어요.
- **NodeLocal DNSCache**: 모든 노드에 하나씩 도는 DaemonSet이에요. 그것도 CoreDNS로 만들었어요. 노드의 주소 `169.254.20.10`과 `10.43.0.10`에서 듣고, 모르는 것은 `kube-dns-upstream`이라는 다른 서비스로 물어요.

## 6. 내부 동작 원리

정산이 `http://bikes/`를 부를 때예요. 저장소가 없는 클러스터예요.

1. 앱의 C 라이브러리가 `bikes`에 검색 도메인을 붙여 `bikes.default.svc.cluster.local`을 만들어요.
2. 새 UDP 포트로 `10.43.0.10:53`에 A와 AAAA를 물어요.
3. 노드의 규칙이 CoreDNS Pod 하나를 골라 주소를 바꾸고, 포트의 짝을 적어요.
4. CoreDNS가 메모리에서 서비스의 주소를 찾아 답해요.
5. 앱이 받은 주소로 연결해요. 이때 규칙이 한 번 더 Pod을 골라요.

이름을 찾는 일과 연결하는 일은 **따로따로 고장 나요.** 앱의 로그에서 어느 쪽 오류인지부터 나눠요.

## 7. 시각화

```mermaid
flowchart TB
    A["앱이 bikes를 찾아요"] --> B{"노드에<br>저장소가 있나요?"}
    B -->|"네"| C{"저장된 답이<br>있나요?"}
    C -->|"네"| D["노드 안에서<br>바로 답해요"]
    C -->|"아니요"| E["TCP로<br>CoreDNS에 물어요"]
    B -->|"아니요"| F["규칙이 CoreDNS<br>Pod 하나를 골라요"]
    F --> G{"그 Pod이<br>답하나요?"}
    G -->|"네"| H["서비스의 주소를<br>받아요"]
    G -->|"아니요"| I["같은 Pod에 다시 묻고<br>5초부터 20초 뒤 실패해요"]
    E --> H
```

## 8. 실제 데이터 예시

노드 2의 CoreDNS가 멈췄을 때, glibc가 이름 하나를 찾으며 보낸 질문이에요. A 질문만 남겼어요. 규칙이 주소를 바꾼 뒤의 모습이라 받는 곳이 CoreDNS Pod이에요.

```text
02:40:23.806  10.42.0.3.40048 > 10.42.2.4.53: A? bikes.default.svc.cluster.local.
02:40:28.807  10.42.0.3.40048 > 10.42.2.4.53: A? bikes.default.svc.cluster.local.
02:40:33.813  10.42.0.3.49277 > 10.42.2.4.53: A? bikes.
02:40:38.816  10.42.0.3.49277 > 10.42.2.4.53: A? bikes.
```

| 보이는 것 | 뜻 |
|---|---|
| 5초 간격 | glibc가 답을 기다리는 기본 시간이에요 |
| 포트 40048이 두 번 | 같은 소켓으로 다시 물었어요. 그래서 짝도 그대로예요 |
| 포트가 49277로 바뀜 | 다음 이름은 새 소켓이라 CoreDNS를 새로 골라요 |

## 9. 실제 코드 및 설정 예시

**명령: 클러스터의 DNS가 건강한지 봐요.** 차례로 CoreDNS의 Pod, 그 뒤의 주소, 실제 답이에요. `pay`를 내 Pod으로 바꿔요.

```bash
kubectl -n kube-system get pods -l k8s-app=kube-dns -o wide
kubectl -n kube-system get endpointslices -l k8s-app=kube-dns
kubectl exec pay -- nslookup kubernetes.default.svc.cluster.local
```

**설정: CoreDNS가 꺼질 때 천천히 꺼지게 해요.** `Corefile`의 `health` 줄이에요. 30초는 AWS가 EKS에 권하는 값이에요.

```text
health {
    lameduck 30s        # 끄라는 말을 들은 뒤 30초 더 답해요
}
```

**설정: 자바가 옛 답이라도 쓰게 해요.** JVM 옵션이 아니라 보안 속성이라 코드의 맨 앞이나 `java.security` 파일에 적어요([[11-04_DNS_캐시의_층|11-04 DNS 캐시의 층]]).

```java
// 새로 못 찾으면 옛 답을 60초 더 써요
Security.setProperty("networkaddress.cache.stale.ttl", "60");
```

**설정: 노드의 네트워크를 쓰는 Pod이 서비스의 이름을 찾게 해요.**

```yaml
spec:
  hostNetwork: true
  dnsPolicy: ClusterFirstWithHostNet
```

## 10. 장점과 단점

| DNS로 서비스를 찾는 것의 좋은 점 | 나쁜 점 |
|---|---|
| 어떤 언어와 라이브러리든 돼요 | 저장된 동안 옛 답을 써요 |
| 앱이 쿠버네티스를 몰라도 돼요 | 모든 앱이 CoreDNS에 기대요 |
| 서비스의 주소가 안 바뀌어 저장해도 안전해요 | UDP라 멈춘 것을 알아채기 어려워요 |

## 11. 관련 기술과 비교

| | CoreDNS만 | NodeLocal DNSCache를 더함 | CoreDNS의 수만 늘림 |
|---|---|---|---|
| 자주 찾는 이름 | 매번 노드 밖으로 갈 수 있어요 | 노드 안에서 끝나요 | 매번 노드 밖으로 갈 수 있어요 |
| CoreDNS 하나가 멈추면 | 둘 중 하나면 절반 실패 | 저장된 것은 괜찮아요 | 열 중 하나면 10분의 1 실패 |
| 드는 것 | 적어요 | 노드마다 메모리 조금 | CoreDNS마다 메모리 |
| 저장소가 멈추면 | 해당 없어요 | **그 노드의 모든 이름 찾기가 멈춰요** | 해당 없어요 |

## 12. 실제 서비스 적용 사례

- **EKS**: AWS의 모범 사례는 CoreDNS를 늘릴 때 NodeLocal DNSCache나 자동 조절을 함께 쓰라고 해요. 노드 16대나 코어 256개마다 하나가 흔한 기준이에요.
- **스프링 앱**: 서비스 이름을 설정에 적고 커넥션 풀을 써요. 연결을 다시 쓰는 동안은 이름을 안 찾아서 CoreDNS가 잠깐 멈춰도 요청이 돼요.
- **배포 순서**: 서비스를 먼저, 앱을 나중에 만들어요. 한 파일에 적을 때도 서비스를 위에 둬요.

## 13. 장애 상황과 해결 방법

### 13.1 노드 하나가 죽은 뒤 1분 동안 여러 서비스가 함께 느려졌어요

**상황**: 서로 상관없는 서비스들의 로그에 `Temporary failure in name resolution`과 `Name or service not known`이 섞여 나와요. 1분쯤 뒤에 저절로 나았어요.

**원인**: 죽은 노드에 CoreDNS가 있었어요. 목록에서 빠질 때까지 이름 찾기의 절반이 그쪽으로 갔어요.

**확인**: 노드의 `Ready`가 바뀐 시각과 오류의 시각을 견줘요. 오류가 5초의 배수에 모여 있어요.

**임시 해결**: 기다리면 빠져요. 급하면 죽은 노드의 CoreDNS Pod을 지워요. **근본 해결**: CoreDNS를 노드와 가용 영역에 퍼뜨리고 수를 늘려 하나의 몫을 줄여요. 노드 저장소와 커넥션 풀을 함께 써요. **재발 방지**: 노드 하나를 갑자기 끄는 연습을 해요.

### 13.2 새로 만든 서비스를 앱이 못 찾다가 저절로 찾아요

**상황**: 배포 직후 30초쯤 `UnknownHostException`이 나와요. 사람이 확인할 때는 늘 멀쩡해요.

**원인**: 앱이 서비스보다 먼저 떠서 이름을 물었어요. "없다"는 답이 CoreDNS에 저장됐고, JVM도 실패를 10초 저장해요.

**확인**: 서비스의 `creationTimestamp`와 첫 오류의 시각을 견줘요.

**임시 해결**: 저절로 나아요. **근본 해결**: 서비스를 먼저 만들어요. **재발 방지**: 앱이 처음 연결에 실패해도 꺼지지 않고 다시 해 보게 해요.

### 13.3 한 노드의 Pod만 어떤 이름도 못 찾아요

**상황**: NodeLocal DNSCache를 켠 클러스터예요. 노드 7의 Pod만 모든 이름 찾기가 시간 초과예요.

**원인**: 노드 7의 저장소가 메모리 한도를 넘어 강제로 꺼졌어요. 주소는 노드에 남아 있어서 질문이 CoreDNS로도 못 가요.

**확인**: `kubectl -n kube-system get pods -o wide`에서 노드 7의 `node-local-dns`가 다시 켜지는 중이에요. 다른 노드의 Pod은 멀쩡해요.

**임시 해결**: 저장소 Pod을 지워 새로 켜요. **근본 해결**: 메모리 한도를 넉넉히 줘요. **재발 방지**: 저장소가 다시 켜진 횟수에 알림을 걸어요.

## 14. 자주 하는 오해

- **"CoreDNS가 둘이면 하나가 멈춰도 괜찮아요."** 목록에서 빠질 때까지 절반이 실패해요. 앱은 다른 쪽으로 다시 묻지 못해요.
- **"NodeLocal DNSCache가 있으면 CoreDNS가 없어도 돼요."** 저장된 답은 몇 초면 끝나요.
- **"`Name or service not known`이면 이름이 틀린 거예요."** 답을 못 받은 것이 이렇게 보일 때도 있어요.
- **"`dnsPolicy: Default`가 기본값이에요."** 기본값은 `ClusterFirst`예요.
- **"쿠버네티스에도 Eureka가 있어야 해요."** 서비스와 DNS가 그 일을 해요.

## 15. 실습

**환경**: [[26-01_Kubernetes_네트워크_모델|26-01 Kubernetes 네트워크 모델]]의 클러스터예요. 노드의 저장소는 진짜 제품의 이미지를 받을 수 없는 곳에서도 되도록, 같은 CoreDNS로 구조를 흉내 냈어요(`cache.yaml`).

**준비: CoreDNS를 노드마다 하나씩, 둘로 늘려요.**

```bash
cd _examples/26-07 && . ./more.sh && up && two
```

**받은 설정 보기: 이름은 `10.43.0.10`에 물어요.** 환경 변수로 받은 대여의 주소도 함께 봐요.

```bash
call pay http://bikes/; k exec pay -- cat /etc/resolv.conf
k exec pay -- env | grep SERVICE_HOST
```

**하나를 말없이 멈추기: Alpine의 앱은 절반쯤이 5초 뒤에 실패해요.**

```bash
hush; find_name bikes 10
```

**Ubuntu의 앱으로 되풀이하기: 실패가 10초나 20초로 길어져요.**

```bash
find_glibc bikes 5; unhush
```

**만들기 전에 묻기: 서비스를 만들고 나서도 2초쯤 더 못 찾아요.**

```bash
early soon
```

**노드마다 저장소 두기: 질문이 빨라지고 연결 추적에 안 남아요.**

```bash
rtt 10.43.0.10; cached
node 1 conntrack -D -p udp --dport 53 > /dev/null 2>&1; rtt 10.43.0.10
node 1 conntrack -L -p udp --dport 53 2> /dev/null | wc -l
```

**CoreDNS를 모두 끄기: 저장된 답은 5초 안에 끝나요.**

```bash
allgone 12
```

**정리**: `down`

**더 해 보기**: `cache.yaml`의 `success` 줄 아래에 `serve_stale 1h`를 더하고 되풀이해 봐요. 30초를 재도 실패가 없어요.

## 16. 핵심 요약

- CoreDNS도 서비스 뒤의 Pod이라 규칙과 연결 추적을 지나요.
- 하나가 말없이 멈추면 다시 묻는 질문도 같은 곳으로 가서, 5초부터 20초 뒤에 실패해요.
- 노드의 저장소는 잦은 질문을 노드 안에서 끝내요. 드문 질문과 CoreDNS가 모두 멈춘 때는 못 막아요.
- 실무에서 특히: 서비스를 앱보다 먼저 만들고, 커넥션 풀로 이름 찾기를 줄여요.
- 면접에서 특히: 이름을 찾는 단계와 연결하는 단계를 나눠서 설명해요.
- 장애 분석에서 특히: 5초의 배수로 실패하면 CoreDNS 가운데 하나가 멈췄는지 봐요.

## 17. 이해도 검증

1. **(객관식)** CoreDNS 둘 중 하나가 말없이 멈췄을 때 다시 물은 질문이 가는 곳은?
   ① 산 CoreDNS ② 같은 포트라면 멈춘 CoreDNS ③ API 서버 ④ 노드의 `resolv.conf`에 적힌 곳
2. **(단답형)** `resolv.conf`의 `10.43.0.10`은 무엇의 주소인가요?
3. **(단답형)** 노드의 네트워크를 쓰는 Pod이 서비스의 이름을 찾게 하는 `dnsPolicy`는?
4. **(계산)** CoreDNS가 4개이고 그중 하나가 말없이 멈췄어요. 이름 찾기의 몇 %가 첫 질문에서 답을 못 받나요?
5. **(계산)** "없다"의 저장이 30초인 클러스터예요. 앱이 0초에 묻고 서비스가 12초에 생겼다면, 몇 초를 더 기다려야 찾나요?
6. **(서술형)** NodeLocal DNSCache가 있으면 DNS 질문이 연결 추적에 안 남는 까닭은요?
7. **(동작 원리)** 답을 못 받았을 뿐인데 `Name or service not known`이 나올 수 있는 까닭은요?
8. **(장애 분석)** 어떤 서비스는 CoreDNS가 1분 멈춘 동안 아무 일이 없었고, 옆 서비스는 요청이 모두 실패했어요. 무엇이 달랐을까요?
9. **(설계)** 노드 40대에서 초당 이름 찾기가 많은 클러스터예요. DNS가 하나의 약점이 되지 않게 하려면 무엇을 하겠어요?

> [!success]- 정답과 해설
> 1. **다시 물은 질문**: 같은 포트라면 멈춘 CoreDNS예요. 연결 추적에 적힌 짝대로 가요.
> 2. **`10.43.0.10`**: `kube-dns` 서비스예요. 뒤에 CoreDNS Pod들이 있어요.
> 3. **노드의 네트워크를 쓰는 Pod**: `ClusterFirstWithHostNet`이에요.
> 4. **넷 중 하나**: 25%예요. 수를 늘릴수록 하나의 몫이 줄어요.
> 5. **더 기다릴 시간**: 30 - 12 = 18초예요.
> 6. **추적하지 않는 까닭**: 노드가 그 주소를 직접 가져서 주소를 바꿀 필요가 없고, 그 주소의 53번을 추적하지 말라는 규칙을 함께 넣어요.
> 7. **틀린 까닭**: 라이브러리가 검색 도메인을 붙인 이름에서 답을 못 받으면 다음 이름을 물어요. 마지막에 물은 짧은 이름이 산 서버로 가서 "없다"를 받으면 그것이 결론이 돼요.
> 8. **이름을 찾은 횟수**: 아무 일이 없던 서비스는 커넥션 풀로 맺은 연결을 계속 썼을 거예요. 옆 서비스는 요청마다 새로 연결하며 이름을 찾았을 거예요. JVM이 저장한 답이 남아 있었는지도 봐요.
> 9. **약점 줄이기**: CoreDNS를 셋 이상으로 늘려 노드와 가용 영역에 퍼뜨려요. 노드마다 저장소를 두고 메모리 한도와 다시 켜진 횟수를 지켜봐요. 앱은 커넥션 풀을 쓰고 바깥 이름의 `ndots`를 낮춰요. `lameduck`으로 천천히 꺼지게 하고, 하나를 갑자기 끄는 연습으로 확인해요.

## 18. 예상 기술 면접 질문

**Q1. 쿠버네티스에서 서비스 탐색은 어떻게 이루어지나요?**

- 답변: Service를 만들면 CoreDNS가 API 서버를 감시하다가 `서비스.네임스페이스.svc.cluster.local` 레코드로 응답해요. Pod의 resolv.conf에는 kube-dns Service의 ClusterIP와 검색 도메인이 있어 짧은 이름으로 조회할 수 있어요. 응답은 보통 ClusterIP이고 Headless Service면 Pod IP 목록이에요. 그 뒤의 분산은 kube-proxy의 규칙이 맡아요.
- 꼬리 질문: 환경 변수 방식의 한계는요? (Pod이 시작할 때 존재하던 Service만 주입돼서 생성 순서에 의존해요.)

**Q2. NodeLocal DNSCache를 도입하는 이유와 주의할 점은 무엇인가요?**

- 답변: 각 노드의 캐시가 조회를 로컬에서 처리해 지연과 CoreDNS 부하를 줄이고, NOTRACK으로 conntrack 사용과 UDP 관련 경합을 피해요. 캐시 미스는 TCP로 CoreDNS에 전달해요. 주의할 점은 노드마다 단일 장애점이 생기는 것과, 캐시 미스나 TTL이 만료된 뒤에는 여전히 CoreDNS에 의존한다는 것이에요.
- 꼬리 질문: CoreDNS가 전부 중단될 때를 대비하려면요? (serve_stale로 만료된 응답을 제공하고, 커넥션 풀과 JVM의 stale 캐시로 조회 의존을 줄여요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 이름 찾기의 실패 시간, 다시 물은 질문의 포트, 저장소가 있을 때와 없을 때의 차이, 없다는 답의 저장, `serve_stale`은 상자에서 직접 봤어요. 노드의 저장소는 진짜 NodeLocal DNSCache가 아니라 **구조를 흉내 낸 것**이에요. 진짜는 `dummy` 장치에 주소를 붙이는데 이 커널에 없어서 `lo`에 붙였어요. `lameduck`과 자바의 설정은 이 장에서 돌려 보지 않았어요. 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Kubernetes: DNS for Services and Pods](https://kubernetes.io/docs/concepts/services-networking/dns-pod-service/): 이름의 모양, `dnsPolicy`의 네 가지 값
- [Kubernetes: Using NodeLocal DNSCache](https://kubernetes.io/docs/tasks/administer-cluster/nodelocaldns/): 두는 까닭, TCP로 묻는 것, 듣는 주소
- [Kubernetes: nodelocaldns.yaml](https://github.com/kubernetes/kubernetes/blob/master/cluster/addons/dns/nodelocaldns/nodelocaldns.yaml): 진짜 저장소의 설정. 흉내 낼 때 견줬어요
- [Kubernetes: Customizing DNS Service](https://kubernetes.io/docs/tasks/administer-cluster/dns-custom-nameservers/): `kube-dns`라는 이름의 까닭, 기본 `Corefile`의 `ttl 30`과 `lameduck 5s`
- [Kubernetes: Service](https://kubernetes.io/docs/concepts/services-networking/service/): 환경 변수와 만드는 순서
- [Kubernetes: kube-controller-manager](https://kubernetes.io/docs/reference/command-line-tools-reference/kube-controller-manager/): `--node-monitor-grace-period`의 기본값 50초
- [CoreDNS: cache](https://coredns.io/plugins/cache/): `success`, `denial`, `serve_stale`
- [Amazon EKS: Cluster Services](https://docs.aws.amazon.com/eks/latest/best-practices/scale-cluster-services.html): `lameduck` 30초, CoreDNS의 수를 정하는 기준
