---
tags: [infra, java, spring]
---
# 8부. 트래픽, 설정, 데이터와 상태 검사 ^part-08

이전: [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식|7부]] · [[IF_학습_로드맵|학습 로드맵]] · 다음: [[IF-9부_용량_오토스케일링과_EKS|9부]]

> [!abstract] 8부에서 할 수 있게 되는 일
> 켜진 Pod까지 **요청이 가게** 만들어요. 이름과 포트가 어디서 끊겼는지 찾고, 밖으로 문을 내요. 503이 앱의 답인지 게이트웨이의 답인지 갈라요. 고친 설정이 언제 보이는지 알고, 지우면 안 되는 데이터를 지켜요. 상태 검사 셋을 구분해 배포 중에도 요청을 잃지 않게 해요.

![[if-p8_이번_부에서_다룰_곳.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-28\|28장]] | Pod IP가 달라져도 어떻게 같은 서비스에 접근할까? | 라벨과 포트가 끊긴 곳을 명단으로 찾아요 |
| [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-29\|29장]] | Ingress나 Gateway를 만들면 외부에서 바로 접속할 수 있을까? | 문, 길, 인증서를 나눠 보고 404, 500, 503의 주인을 찾아요 |
| [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-30\|30장]] | 실행 중에 설정이 바뀌면 언제 적용될까? | 설정, 비밀, 데이터를 수명에 맞는 곳에 둬요 |
| [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-31\|31장]] | 느리게 시작하는 앱과 고장 난 앱을 어떻게 구분할까? | 검사 셋과 종료 순서를 정해 요청을 잃지 않아요 |

> [!note] 이번 부의 실험
> 모두 **진짜 쿠버네티스 1.35.0**(kind)에서 돌렸어요. 밖으로 내는 문은 **Envoy Gateway 1.6.1**이에요. 내 컴퓨터에는 클라우드의 로드 밸런서가 없어서, 문을 노드의 포트로 열었어요. AWS에서 진짜 로드 밸런서가 생기는 모습은 실행하지 않았어요. 문서로만 다뤄요.

---

## 28장. Pod IP가 달라져도 어떻게 같은 서비스에 접근할까? ^if-28

**먼저 알면 좋은 것**: [[IF-2부_요청이_사용자에게_돌아오는_길#^if-05|05장]]의 이름 찾기, [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-25|25장]]의 라벨과 새 Pod · 이전 [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-27|27장]] · 다음 [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-29|29장]]

### 먼저 답부터

**Service가 변하지 않는 이름과 주소를 맡아요. 라벨이 맞고 준비된 Pod의 명단을 쿠버네티스가 계속 고쳐 적고, 노드마다 그 명단대로 요청을 넘겨요.**

![[if-28-1_이름과_명단과_포트.svg]]

- 이용하는 쪽은 `http://ride-api`만 알면 돼요. Pod의 IP는 몰라도 돼요.
- 연결 고리는 둘이에요. **라벨**이 Pod를 고르고, **포트**가 그 안의 앱을 골라요.
- 둘 가운데 하나가 틀려도 쿠버네티스는 **받아 줘요.** 오류 대신 요청이 안 가요.

### 먼저 예상해 보세요

> Service의 selector를 틀리게 적었어요. `kubectl apply`는 뭐라고 할까요? Deployment의 selector를 틀리게 적으면요?

### 바뀌는 IP 앞에 안 바뀌는 이름을 세워요

[[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-25|25장]]에서 Pod가 새로 생길 때마다 IP가 바뀌는 것을 봤어요. 부르는 쪽이 IP를 적어 두면 배포할 때마다 고쳐야 해요.

**Service**는 이름 하나, 가상 IP 하나, 그리고 "어떤 라벨의 Pod인가"를 적은 자원이에요. 이 책의 앱은 이렇게 이어져요.

```yaml src=lab08/deploy/base/service.yaml
apiVersion: v1
kind: Service
metadata:
  name: ride-api
spec:
  selector:
    app.kubernetes.io/name: ride-api
  ports:
    - name: web
      port: 80
      targetPort: http
```

| 어디에 적은 포트 | 값 | 누가 쓰나 |
|---|---|---|
| Service의 `port` | 80 | 부르는 쪽. `http://ride-api`는 80이에요 |
| Service의 `targetPort` | `http` | Service가 Pod에서 찾을 포트의 **이름** |
| Pod의 `containerPort` | 8080, 이름은 `http` | 위의 이름을 번호로 바꿔 주는 표 |
| 앱이 진짜로 듣는 포트 | 8080 | 자바. 쿠버네티스는 **확인하지 않아요** |

고른 Pod의 명단은 **EndpointSlice**라는 자원에 적혀요. 컨트롤러가 Pod의 라벨과 준비 상태를 보고 고쳐 적어요. 준비된 것만 요청을 받아요.

### 노드마다 명단을 옮겨 적어요

Service의 IP를 가진 기계는 어디에도 없어요. 노드마다 도는 **kube-proxy**가 "이 주소로 가는 것은 저 Pod로"라는 규칙을 커널에 적어요.

```text out=scripts/28-types lines=9-13
-A KUBE-SERVICES -d 10.96.148.101/32 --dport 80 -j KUBE-SVC-AAZFADMGC7Z4ORL2
-A KUBE-SVC-AAZFADMGC7Z4ORL2 --probability 0.5 -j KUBE-SEP-E3GV5T3ICLRAPEOT
-A KUBE-SVC-AAZFADMGC7Z4ORL2 -j KUBE-SEP-GJBRBY66YKU2EZZ3
-A KUBE-SEP-E3GV5T3ICLRAPEOT -j DNAT --to-destination 10.244.1.17:8080
-A KUBE-SEP-GJBRBY66YKU2EZZ3 -j DNAT --to-destination 10.244.2.27:8080
```

실제 노드에서 떠 와 설명 글을 덜어 낸 규칙이에요.

- `--dport 80 -j KUBE-SVC-…`: 가상 IP의 80으로 가는 것을 붙잡아요.
- `--probability 0.5`: Pod가 둘이라 반반으로 골라요.
- `DNAT --to-destination 10.244…:8080`: 목적지를 진짜 Pod로 바꿔 써요.

**정확히 말하면** 이것은 `iptables` 방식이에요. `nftables`와 `ipvs`도 있고, `ipvs`는 1.35에서 앞으로 없앨 것으로 표시됐어요. Cilium처럼 kube-proxy 없이 하는 네트워크 도구도 있어요.

### 연결을 맺을 때 한 번 골라요

```mermaid
flowchart LR
    A["앱"] -- "연결 하나" --> P1["Pod 1"]
    A -. "처음에 한 번<br/>고르고 끝" .-> S["Service의 규칙"]
    S -.-> P2["Pod 2"]
```

규칙은 요청이 아니라 **연결**을 보고 골라요. 연결 하나로 보낸 요청은 전부 한 Pod로 가요.

```text out=scripts/28-sticky lines=1-3
부른 방법         답한 Pod  Pod마다 받은 요청
요청마다 새 연결  2         45 + 45
연결 하나로 계속  1         90
```

Pod를 2개에서 6개로 늘려도 **이미 맺은 연결**은 안 옮겨 가요.

```text out=scripts/28-sticky lines=6-8
연결                   답한 Pod  Pod마다 받은 요청
늘리기 전에 맺은 연결  1         22
늘린 뒤에 맺은 연결    6         20 + 19 + 18 + 17 + 15 + 11
```

**정확히 말하면** 톰캣은 기본으로 연결 하나에 100번까지만 답하고 끊어요. 그래서 요청이 잦으면 조금씩 옮겨 가요. 이 실험은 100번이 안 되게 보냈어요.

HTTP 연결을 오래 쓰는 앱, gRPC, 웹소켓에서 "늘렸는데 새 Pod가 놀아요"의 까닭이에요. 연결의 수명을 정해 가끔 새로 맺거나, 요청마다 고르는 L7 프록시([[IF-8부_트래픽_설정_데이터와_상태_검사#^if-29|29장]])를 사이에 둬요.

### 종류마다 이름이 돌려주는 것이 달라요

![[if-28-2_네_가지_Service.svg]]

```text out=scripts/28-types lines=1-6
종류          이름이 돌려준 것         클러스터 안  노드의 주소로          EXTERNAL-IP
ClusterIP     10.96.148.101            닿음         안 닿음                <none>
headless      10.244.1.17 10.244.2.27  닿음         안 닿음                <none>
NodePort      10.96.134.73             닿음         172.18.0.2:32492 닿음  <none>
LoadBalancer  10.96.69.220             닿음         172.18.0.2:31773 닿음  <pending>
ExternalName  → db.example.internal    안 닿음      안 닿음                db.example.internal
```

| 종류 | 무엇을 하나 | 쓰는 때 |
|---|---|---|
| **ClusterIP** (기본) | 안에서만 닿는 가상 IP | 대부분의 앱 |
| **headless** (`clusterIP: None`) | 가상 IP 없이 Pod의 IP를 모두 알려 줘요 | DB처럼 하나하나 골라 불러야 할 때([[IF-8부_트래픽_설정_데이터와_상태_검사#^if-30\|30장]]) |
| **NodePort** | 모든 노드의 같은 번호 포트를 열어요 | 실습, 앞에 직접 만든 로드 밸런서가 있을 때 |
| **LoadBalancer** | 밖의 로드 밸런서를 만들어 달라고 부탁해요 | 클라우드에서 밖으로 낼 때 |
| **ExternalName** | 다른 이름으로 바꿔 알려 줘요 | 밖의 DB에 안쪽 이름을 붙일 때 |

`LoadBalancer`의 `EXTERNAL-IP`가 `<pending>`이에요. 부탁은 적혔는데 **들어줄 이가 없어서**예요. 내 컴퓨터에는 클라우드 컨트롤러가 없어요.

### 짧은 이름은 여러 번 물어요

Pod 안에서 `ride-api`라고만 불러도 되는 것은 뒤에 붙일 말의 목록이 있어서예요.

```text out=scripts/28-names lines=1-3
search name-a-9367.svc.cluster.local svc.cluster.local cluster.local
nameserver 10.96.0.10
options ndots:5
```

```text out=scripts/28-names lines=5-11
부른 이름                         물은 횟수  찾은 이름
ride-api                          1          ride-api.내방.svc.cluster.local
ride-api.옆방                     2          ride-api.옆방.svc.cluster.local
ride-api.옆방.svc.cluster.local   4          ride-api.옆방.svc.cluster.local
ride-api.옆방.svc.cluster.local.  1          ride-api.옆방.svc.cluster.local.
api.example.com                   4          (바깥 이름은 맨 마지막에)
api.example.com.                  1          (바로)
```

`ndots:5`는 "점이 다섯 개보다 적으면 목록을 먼저 붙여 봐"라는 뜻이에요. 그래서 `api.example.com`은 안쪽 이름 셋을 헛되이 물은 뒤에야 찾아요. 밖을 자주 부르는 앱은 이름 끝에 **점**을 붙이거나 `ndots`를 낮춰요.

**정확히 말하면** 표는 풀이기가 물어보는 순서를 그대로 흉내 내 하나씩 물은 수예요. 진짜 풀이기는 IPv4와 IPv6를 함께 물어 두 배가 되곤 해요.

### 일부러 깨 봐요: 한 곳씩 틀리게 적어요

앱 둘과 Service를 올리고 한 곳씩 틀리게 적었어요. `명단`은 "준비된 수/모두"이고, 마지막 칸은 다른 Pod에서 이름으로 불러 본 결과예요. 앞의 번호는 실습 카드예요.

```text out=scripts/28-connect lines=7-14
틀리게 적은 곳             API 서버  명단  포트       안에서 부르면
없음                       받음      2/2   8080       r1 A:B17 AVAILABLE v7
E02 Deployment selector    거절      -     -          does not match template labels
E03 Service selector       받음      0/0   -          Connection refused
E04 targetPort http → web  받음      2/2   -          Connection refused
E04 targetPort 9090        받음      2/2   9090       Connection refused
E04 Service port 8081      받음      2/2   8080       앱에 안 닿음
E04 containerPort 9090     받음      2/3   8080,9090  r1 A:B17 AVAILABLE v7
```

예상 문제의 답이 여기 있어요. **Deployment**의 selector는 자기가 만들 Pod의 라벨과 맞는지 API 서버가 볼 수 있어서 거절해요. **Service**의 selector는 아직 없는 Pod를 가리켜도 되는 글이라 받아 줘요. 요청이 안 갈 뿐이에요.

![[if-28-3_명단을_보면_갈려요.svg]]

- 명단이 **0개**: 라벨이 안 맞거나, 준비된 Pod가 없어요.
- 명단은 찼는데 포트가 **비었어요**: `targetPort`의 이름이 Pod에 없어요.
- 명단도 포트도 찼는데 **거절**: 앱이 그 번호에서 안 듣고 있어요.
- `containerPort`를 틀리면 새 Pod가 준비 검사를 못 넘어요. 옛 Pod가 계속 답해서 이용자는 몰라요.

그러면 올리기 전에 어디까지 잡을 수 있을까요? 잘못 여섯 가지를 검사 넷에 넣어 봤어요.

```text out=scripts/28-layers lines=1-8
잘못                               스키마  서버의 모의 적용  파일끼리 대조  진짜 요청
없음                               통과    통과              통과           통과
replicas를 replica로               잡음    잡음              통과           못 올림
Deployment의 selector가 다른 이름  통과    잡음              통과           못 올림
Service의 selector가 다른 이름     통과    통과              잡음           잡음
없는 ConfigMap을 가리킴            통과    통과              잡음           잡음
앱이 안 듣는 포트 번호             통과    통과              통과           잡음
없는 이미지                        통과    통과              통과           잡음
```

**고친 뒤**: 스키마 검사(kubeconform)와 서버의 모의 적용(`--dry-run=server`)에 더해, **파일끼리 맞물리는지** 보는 검사를 CI에 넣어요. 열 줄 남짓이면 selector, 포트 이름, ConfigMap 이름을 잡아요.

```python src=models/links.py#links
def problems(items):
    pods = [d['spec']['template'] for d in items if d['kind'] == 'Deployment']
    names = {(d['kind'], d['metadata']['name']) for d in items}
    for s in (d for d in items if d['kind'] == 'Service'):
        want, port = s['spec']['selector'].items(), s['spec']['ports'][0]
        mine = [p for p in pods if want <= p['metadata']['labels'].items()]
        if not mine: yield 'Service가 고르는 Pod가 없어요'
        for p in mine:                               # 고른 Pod에 그 이름의 포트가 있나
            ports = [x for c in p['spec']['containers'] for x in c['ports']]
            if port['targetPort'] not in {x.get('name') for x in ports}:
                yield f"targetPort {port['targetPort']}라는 이름이 없어요"
    for p in pods:                                   # 가리키는 ConfigMap이 함께 있나
        for c in p['spec']['containers']:
            for e in c.get('envFrom', []):
                if ('ConfigMap', e['configMapRef']['name']) not in names:
                    yield f"ConfigMap {e['configMapRef']['name']}이 없어요"
```

**그래도 남는 위험**: 앱이 진짜로 듣는 번호와 이미지가 있는지는 **켜 봐야** 알아요. 표의 마지막 두 줄은 파일을 보는 검사 셋을 모두 지나갔어요. 그래서 배포 뒤의 진짜 요청 하나를 빼면 안 돼요([[IF-12부_중단을_줄이는_배포와_복구#^if-45|45장]]).

### 무엇을 고를까요

| 안에서 서로 부르는 방법 | 맞는 때 | 대가 |
|---|---|---|
| **Service 이름** | 거의 모든 때 | 연결 단위로 나눠요. 다시 시도, 요청별 나누기는 없어요 |
| headless와 앱의 나누기 | gRPC, 카프카, DB의 복제본 | 명단이 바뀌는 것을 앱이 따라가야 해요 |
| 서비스 메시(Istio, Linkerd) | 앱이 아주 많고 암호화와 정책을 한곳에서 | 프록시마다 CPU와 메모리, 배울 것이 많아요 |
| 밖으로 나갔다 들어오기 | 다른 회사의 앱 | 느리고, 문이 멈추면 안쪽도 멈춰요 |

> [!example] 실무에서 만나면
> "Pod는 도는데 연결이 안 돼요"는 이름, 명단, 포트, 앱의 차례로 봐요. `ride-api`를 내 이름으로 바꿔요. 모두 읽기만 해요.
> ```bash
> kubectl get svc ride-api -o wide                      # selector와 포트
> kubectl get endpointslice -l kubernetes.io/service-name=ride-api
> kubectl get pod -l app.kubernetes.io/name=ride-api -o wide
> kubectl port-forward pod/POD 18080:8080               # 앱 하나에 곧장
> ```
> `port-forward service/…`는 Service를 지나는 것처럼 보이지만 Pod 하나를 골라 곧장 가요. 이것이 된다고 Service가 맞다는 증거는 아니에요.

### 일곱 질문으로 정리하면

| 질문 | Service와 EndpointSlice |
|---|---|
| **왜 필요한가** | Pod의 IP와 수가 늘 바뀌어서 |
| **푸는 문제** | 변하지 않는 이름, 준비된 것에만 나눠 보내기 |
| **안에서 하는 일** | 라벨로 명단을 만들고, 노드마다 목적지를 바꿔 쓰는 규칙을 적어요 |
| **없으면 생기는 일** | 배포할 때마다 부르는 쪽의 주소를 고쳐요 |
| **쓸 때와 안 쓸 때** | 안에서 불리는 앱은 모두. 아무도 안 부르는 작업(Job)에는 필요 없어요 |
| **대안과 대가** | 메시는 요청마다 나누지만 무거워요. headless는 앱이 할 일이 늘어요 |
| **고장 나면** | 명단의 수, 명단의 포트, 앱이 듣는 번호 차례로 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. Service는 이름을 맡고, 명단은 라벨과 준비 상태가 정해요.
2. 명단이 비었는지, 포트가 비었는지, 앱이 거절하는지로 끊긴 곳이 갈려요.
3. 나누는 단위는 요청이 아니라 연결이에요.

**직접 풀어 보기**: 앱 둘이 같은 네임스페이스에 있고 라벨이 둘 다 `app: web`이에요. Service도 `app: web`을 골라요. 무슨 일이 생길까요? 이어서 [[IF_연습문제#^ex-28|연습문제 28]]. 해설은 [[IF_연습문제_해설#^sol-28|해설 28]].

**면접 질문**: "Pod는 정상인데 Service로 요청이 안 갑니다. 어떻게 확인하시겠습니까?" [[IF_면접_질문#^iv-28|면접 질문 28]]

- 꼬리 질문: Deployment의 selector와 Service의 selector를 틀렸을 때 왜 결과가 다릅니까?

**다음 장으로**: 안에서는 이름으로 부를 수 있어요. 그러면 이용자의 브라우저는 어디로 들어올까요?

### 출처

- Service와 명단: [Service](https://kubernetes.io/docs/concepts/services-networking/service/), [EndpointSlices](https://kubernetes.io/docs/concepts/services-networking/endpoint-slices/), 노드의 규칙: [Virtual IPs and Service Proxies](https://kubernetes.io/docs/reference/networking/virtual-ips/)
- 이름: [DNS for Services and Pods](https://kubernetes.io/docs/concepts/services-networking/dns-pod-service/), 스키마 검사: [kubeconform](https://github.com/yannh/kubeconform)
- 실행한 것: `scripts/28-connect`, `scripts/28-types`, `scripts/28-sticky`, `scripts/28-names`, `scripts/28-layers`. 관련 실습 [[IF_검증_기록과_참고자료#^e01|E01]], [[IF_검증_기록과_참고자료#^e02|E02]], [[IF_검증_기록과_참고자료#^e03|E03]], [[IF_검증_기록과_참고자료#^e04|E04]]. **증거의 수준**: 진짜 쿠버네티스 1.35.0(kind)이에요. 규칙은 `iptables` 방식만 봤어요. 확인한 날 2026-12-25.

---

## 29장. Ingress나 Gateway를 만들면 외부에서 바로 접속할 수 있을까? ^if-29

**먼저 알면 좋은 것**: [[IF-2부_요청이_사용자에게_돌아오는_길#^if-06|06장]]의 location, [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-28|28장]]의 Service · 이전 [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-28|28장]] · 다음 [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-30|30장]]

### 먼저 답부터

**아니에요. Ingress와 Gateway는 "이렇게 열어 주세요"라는 부탁이에요. 읽고 진짜 문을 세울 컨트롤러가 있어야 하고, 그 문까지 오는 주소와 인증서도 있어야 해요.**

![[if-29-1_밖에서_앱까지_다섯_고리.svg]]

- `created`는 부탁이 적혔다는 말이에요. 문이 섰다는 말이 아니에요.
- 문을 세우는 일과 길을 정하는 일이 나뉘어 있어요. **Gateway**가 문, **HTTPRoute**가 길이에요.
- 404, 500, 503이 앱까지 안 가고 **문에서** 나올 수 있어요.

### 먼저 예상해 보세요

> 이용자가 503을 받았어요. 게이트웨이가 "보낼 Pod가 없다"고 한 것과 앱이 "지금 못 한다"고 한 것을 무엇으로 가를까요?

### 하나씩 만들며 밖에서 불러요

[[IF-8부_트래픽_설정_데이터와_상태_검사#^if-28|28장]]의 ClusterIP는 안에서만 닿아요. 밖에서 닿게 하려고 하나씩 만들고 그때마다 불러 봤어요.

```text out=scripts/29-steps lines=1-5
만든 것                       상태가 하는 말                        밖에서 부르면
Ingress (맡을 컨트롤러 없음)  ADDRESS 비어 있음                     연결 거절
HTTPRoute만                   Accepted 아직 없음                    주소 없음
Gateway (맡을 컨트롤러 없음)  Programmed Unknown Pending            주소 없음
맡을 컨트롤러가 있는 Gateway  Programmed True, Route Accepted True  200 r1 A:B17
```

- 맡을 컨트롤러가 없으면 `ADDRESS`가 비어 있어요. 오류도 이벤트도 없어요.
- 길(HTTPRoute)만 만들면 상태가 아예 안 적혀요. 가리킨 문이 없어서예요.
- 컨트롤러가 있는 Gateway를 만들자 **진짜 프록시가 켜졌어요.**

```text out=scripts/29-steps lines=7-9
[Gateway 하나를 만들자 생긴 것]
  deployment.apps/envoy-내방-door-389e2672 1/1
  service/envoy-내방-door-389e2672 NodePort 80:31026/TCP
```

우리가 적은 것은 Gateway 한 장인데 Envoy를 돌리는 Deployment와 그 앞의 Service가 생겼어요. 이것이 컨트롤러가 하는 일이에요.

### 역할마다 적는 종이가 달라요

![[if-29-2_누가_무엇을_적나.svg]]

```yaml src=k8s/door.yaml#gateway lines=1-7
apiVersion: gateway.networking.k8s.io/v1
kind: Gateway                            # 어느 포트로 문을 여나 (플랫폼 담당)
metadata: { name: door }
spec:
  gatewayClassName: lab
  listeners:
    - { name: web, protocol: HTTP, port: 80, hostname: "*.pebble.example" }
```

```yaml src=k8s/door.yaml#route lines=1-9
apiVersion: gateway.networking.k8s.io/v1
kind: HTTPRoute                          # 어떤 요청을 어디로 보내나 (앱 담당)
metadata: { name: ride }
spec:
  parentRefs: [ { name: door } ]
  hostnames: [ api.pebble.example ]
  rules:
    - matches: [ { path: { type: PathPrefix, value: /api/ } } ]
      backendRefs: [ { name: ride-api, port: 80 } ]
```

예전의 **Ingress**는 이 셋이 한 장에 섞여 있어요. 그래서 문을 만지는 사람과 앱을 만지는 사람이 같은 파일을 고쳐야 했어요. 모자란 기능은 컨트롤러마다 다른 주석으로 채웠고요.

| | Ingress | Gateway API |
|---|---|---|
| 지금 상태 | 얼어 있어요. 없애지는 않지만 새 기능은 안 넣어요 | 쿠버네티스 프로젝트가 **권하는** 쪽이에요 |
| 역할 나누기 | 한 장에 모두 | GatewayClass, Gateway, Route |
| 비율로 나누기, 헤더로 고르기 | 컨트롤러마다 다른 주석 | 규격에 있어요 |
| 다른 네임스페이스의 앱으로 | 안 돼요 | 상대가 `ReferenceGrant`로 허락하면 돼요 |

> [!warning] 버전에 따라 달라요
> 많이 쓰던 컨트롤러 **Ingress NGINX**는 2026년 3월로 관리가 끝났어요. 새 버전도 보안 수정도 없어요. 이미 도는 것은 계속 돌아서 더 눈에 안 띄어요. 이름이 비슷한 NGINX 회사의 컨트롤러와는 다른 것이에요.

### 503이 두 군데에서 나와요

문과 길이 다 된 뒤에 한 곳씩 틀리게 적어 봤어요. 마지막 칸은 길(Route)의 상태가 `False`일 때 적힌 까닭이에요.

```text out=scripts/29-faults lines=1-9
틀린 곳                   받은 답                 답한 이  길(Route)에 적힌 까닭
없음                      200 r1 A:B17 …          앱       -
다른 Host로 부름          404                     문       -
Route에 없는 경로         404                     문       -
Gateway에 없는 Host       404                     문       NoMatchingListenerHostname
Service 이름의 오타       500                     문       BackendNotFound
허락 없이 옆 공간으로     500                     문       RefNotPermitted
준비된 Pod가 0개          503                     문       -
지도 기능을 끈 r2를 올림  503 r2 MAP_UNAVAILABLE  앱       -
```

![[if-29-3_코드로_주인_찾기.svg]]

예상 문제의 답은 **본문**이에요. 앱의 503에는 앱이 적은 말(`MAP_UNAVAILABLE`)이 있고, 게이트웨이의 503에는 없어요. 앱의 접근 로그에 그 요청이 **있는지**도 같은 답을 줘요.

**정확히 말하면** 규격은 없는 Service를 가리키면 500을 **반드시** 돌려주라고 하고, 준비된 Pod가 없을 때는 503을 **권해요.** 그래서 503은 구현마다 다를 수 있어요. AWS의 ALB도 자기만의 코드를 돌려줘요([[IF-5부_AWS_네트워크와_클라우드_자원#^if-18|18장]]).

상태를 볼 때는 두 가지를 따로 봐요.

- **Accepted**: 문이 이 길을 받아 줬나. 호스트 이름이 안 맞으면 여기서 `False`가 돼요. 까닭은 `NoMatchingListenerHostname`이에요.
- **ResolvedRefs**: 가리킨 Service와 비밀을 찾았나. 이름의 오타(`BackendNotFound`)와 허락 없는 옆방(`RefNotPermitted`)이 여기서 드러나요.

준비된 Pod가 0개일 때는 둘 다 **True**였어요. 적은 것은 맞으니까요. 상태가 모두 True여도 이용자는 503을 받아요.

### 인증서는 문에서 풀어요

```yaml src=29-cert.sh#tls lines=7-13
- name: secure
  protocol: HTTPS
  port: 443
  hostname: "*.pebble.example"
  tls:
    mode: Terminate                             # 여기서 풀고 안쪽은 평문으로
    certificateRefs: [ { name: door-cert } ]    # TLS 형식의 Secret
```

이용자와 문 사이만 TLS예요. 문이 풀어서 안쪽으로는 평문으로 보내요. 인증서와 열쇠는 `kubernetes.io/tls` 형식의 Secret에 있어요.

```text out=scripts/29-cert lines=1-4
한 일             리스너의 ResolvedRefs        보여 준 인증서  첫 인증서를 믿는 손님
Secret이 없음     False InvalidCertificateRef  없음            문이 없음
첫 인증서를 넣음  True ResolvedRefs            CN first        200
새 인증서로 바꿈  True ResolvedRefs            CN second       인증서를 못 믿음
```

Secret이 없으면 그 리스너는 문을 **안 열어요.** 바꾸면 프록시를 다시 켜지 않아도 곧 새것을 보여 줘요. 갱신은 사람이 하지 않고 cert-manager나 AWS의 ACM에 맡겨요([[IF-2부_요청이_사용자에게_돌아오는_길#^if-06|06장]]).

### 일부러 깨 봐요: 10퍼센트만 보내는데 그쪽이 없어요

길에 무게를 적으면 비율로 나눠요.

```yaml src=29-weight.sh#weight lines=8-10
- backendRefs:
    - { name: ride-r1, port: 80, weight: 90 }
    - { name: ride-r2, port: 80, weight: 10 }
```

2,000번씩 불러 봤어요.

```text out=scripts/29-weight lines=1-4
무게               r1    r2    500
r1 90, r2 10       1801  199   0
r1 50, r2 50       1000  1000  0
r1 50, 없는 r3 50  975   0     1025
```

마지막 줄에서 r3는 없는 Service예요. 남은 r1로 **몰아 주지 않아요.** 그 몫만큼 500이 나와요. 전체 오류율만 보면 "절반이 이상하다"인데 까닭은 이름 하나예요.

**고친 뒤**: 무게를 옮기기 전에 새 버전의 명단이 찼는지, `ResolvedRefs`가 True인지 봐요. 둘 다 확인하고 1퍼센트부터 올려요([[IF-12부_중단을_줄이는_배포와_복구#^if-45|45장]]).

**그래도 남는 위험**: 90대 10은 **요청**의 비율이에요. 사람의 비율이 아니에요. 한 사람이 r1과 r2를 오가요. 같은 사람을 같은 쪽으로 보내려면 쿠키나 헤더로 골라야 해요.

### 무엇을 고를까요

| 밖으로 내는 방법 | 맞는 때 | 대가 |
|---|---|---|
| Service `LoadBalancer` 하나 | 앱 하나, HTTP가 아닌 것 | 앱마다 로드 밸런서 하나씩 요금이 나가요([[IF-9부_용량_오토스케일링과_EKS#^if-35\|35장]]) |
| **Gateway와 클러스터 안의 프록시** | 여러 앱, 클라우드에 안 묶이고 싶을 때 | 프록시를 우리가 늘리고 고쳐요 |
| **Gateway와 AWS Load Balancer Controller** | EKS. ALB를 그대로 쓰고 싶을 때 | ALB가 되는 것만 돼요. AWS에 묶여요 |
| Ingress | 이미 잘 돌고 있을 때 | 새 기능이 없어요. 컨트롤러가 살아 있는지 봐요 |

AWS Load Balancer Controller는 2026년에 Gateway API를 정식으로 지원해요. HTTPRoute는 ALB로, TCP와 UDP의 길은 NLB로 만들어요. 이 책에서는 실행하지 않았어요.

> [!example] 실무에서 만나면
> "Gateway를 만들었는데 안 열려요"는 문, 길, 뒤쪽, 이름의 차례로 봐요. `door`와 `ride`를 내 이름으로 바꿔요.
> ```bash
> kubectl get gatewayclass                         # ACCEPTED가 True인가
> kubectl get gateway door                         # ADDRESS와 PROGRAMMED
> kubectl describe httproute ride | grep -A3 'Type:\|Reason:'
> dig +short api.pebble.example                    # 이름이 그 주소로 가나
> curl -v --resolve api.pebble.example:443:주소 https://api.pebble.example/
> ```
> 마지막 줄은 DNS를 거치지 않고 문에 곧장 물어요. 이것이 되면 남은 것은 DNS예요.

### 일곱 질문으로 정리하면

| 질문 | Gateway API와 컨트롤러 |
|---|---|
| **왜 필요한가** | 앱마다 로드 밸런서와 인증서를 두면 비싸고 제각각이라 |
| **푸는 문제** | 한 문으로 받아 호스트와 경로로 나누기, TLS 풀기, 비율로 나누기 |
| **안에서 하는 일** | 컨트롤러가 자원을 읽어 프록시나 ALB의 설정으로 바꿔요 |
| **없으면 생기는 일** | 자원은 만들어지는데 아무 문도 안 열려요 |
| **쓸 때와 안 쓸 때** | HTTP 앱을 밖으로 낼 때. 안에서만 부르면 필요 없어요 |
| **대안과 대가** | Ingress는 익숙하지만 멈췄고, L4 로드 밸런서는 길을 못 나눠요 |
| **고장 나면** | Accepted와 ResolvedRefs, 뒤쪽의 명단, 앱의 로그 차례로 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. 자원은 부탁이고, 컨트롤러가 문을 세워요.
2. 404는 길이 없음, 500은 가리킨 것이 없음, 503은 받을 Pod가 없음이에요. 앱의 503은 본문이 달라요.
3. 무게를 준 쪽이 없으면 그 몫은 오류가 돼요.

**직접 풀어 보기**: Gateway의 `PROGRAMMED`는 True, 길의 두 상태도 True인데 이용자의 절반이 503을 받아요. 어디를 볼까요? 이어서 [[IF_연습문제#^ex-29|연습문제 29]]. 해설은 [[IF_연습문제_해설#^sol-29|해설 29]].

**면접 질문**: "Ingress 리소스를 만들었는데 외부에서 접속이 안 됩니다. 원인을 어떻게 좁히시겠습니까?" [[IF_면접_질문#^iv-29|면접 질문 29]]

- 꼬리 질문: 사용자가 받은 503이 로드 밸런서의 것인지 애플리케이션의 것인지 어떻게 구분합니까?

**다음 장으로**: r2가 503을 낸 까닭은 `MAP_ENABLED=false`라는 설정 한 줄이었어요. 설정은 언제 앱에 들어갈까요?

### 출처

- 자원과 컨트롤러: [Gateway API](https://kubernetes.io/docs/concepts/services-networking/gateway/), [Ingress](https://kubernetes.io/docs/concepts/services-networking/ingress/), 500과 503의 규칙: [Gateway API 1.4 규격](https://gateway-api.sigs.k8s.io/reference/api-spec/1.4/spec/)
- 관리가 끝난 컨트롤러: [Ingress NGINX Retirement](https://kubernetes.io/blog/2025/11/11/ingress-nginx-retirement/), AWS의 지원: [Load Balancer Controller와 Gateway API](https://aws.amazon.com/blogs/networking-and-content-delivery/aws-load-balancer-controller-adds-general-availability-support-for-kubernetes-gateway-api)
- 실행한 것: `scripts/29-steps`, `scripts/29-faults`, `scripts/29-weight`, `scripts/29-cert`. **증거의 수준**: 진짜 Envoy Gateway 1.6.1이에요. 문은 노드의 포트로 열었고, 인증서는 스스로 만든 것이에요. 진짜 DNS와 클라우드의 로드 밸런서는 **미실행**이에요. 확인한 날 2026-12-25.

---

## 30장. 실행 중에 설정이 바뀌면 언제 적용될까? ^if-30

**먼저 알면 좋은 것**: [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-02|02장]]의 켜질 때의 사본, [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-10|10장]]의 설정 우선순위 · 이전 [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-29|29장]] · 다음 [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-31|31장]]

### 먼저 답부터

**읽는 방법이 정해요. 환경 변수는 다시 켤 때까지 안 바뀌고, 폴더째 붙인 파일은 1분쯤 뒤에 바뀌고, 파일 하나만 붙이면 안 바뀌어요. 바뀐 파일을 앱이 다시 읽는지는 또 다른 문제예요.**

![[if-30-1_읽는_방법이_때를_정해요.svg]]

- 설정을 고치면 **Pod를 새로** 만드는 것이 가장 알기 쉬워요. 이름에 내용의 해시를 붙이면 저절로 돼요.
- Secret은 숨긴 것이 아니라 **따로 둔** 것이에요. 권한과 암호화는 우리가 켜야 해요.
- 데이터는 Pod보다 오래 살아야 해요. 어디에 쓰느냐가 수명을 정해요.

### 먼저 예상해 보세요

> 새벽에 지도 기능을 끄려고 ConfigMap의 `MAP_ENABLED`를 `false`로 바꾸고 `apply`했어요. 앱은 이 값을 환경 변수로 읽어요. 이용자는 언제부터 달라진 화면을 볼까요?

### 같은 값을 세 가지로 읽어 봤어요

[[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-10|10장]]에서 설정을 JAR 밖으로 뺐어요. 쿠버네티스에서는 **ConfigMap**이라는 자원에 적고 Pod에 넣어요. 넣는 방법이 셋이에요.

```yaml src=30-when.sh#ways lines=9-14
env:                                                 # 켜질 때 한 번 받아 적어요
  - name: MAP_ENABLED
    valueFrom: { configMapKeyRef: { name: options, key: MAP_ENABLED } }
volumeMounts:
  - { name: options, mountPath: /etc/options }       # 폴더째 붙여요
  - { name: options, mountPath: /etc/one, subPath: MAP_ENABLED }  # 하나만
```

값을 바꾸고 다시 켜지 않은 채 들여다봤어요.

```text out=scripts/30-when lines=9-12
읽는 방법                 보이는 값  다시 켠 뒤
환경 변수                 true       false
폴더째 붙인 파일          false      false
subPath로 붙인 파일 하나  true       false
```

폴더째 붙인 파일은 저절로 바뀌었어요. 걸린 시간은 이래요.

```text out=scripts/30-when lines=1-6
몇 번째  폴더째 붙인 파일이 바뀌기까지
1        85초
2        62초
3        63초
4        49초
5        48초
```

노드의 kubelet이 가끔 돌며 맞추기 때문이에요. 기본으로는 **1분 남짓**이고 때마다 달라요. 정확한 시각을 약속하지 않아요.

파일 하나만 붙이는 `subPath`는 바뀐 것을 **안 따라가요.** 다른 파일이 있는 폴더에 끼워 넣으려고 자주 쓰는데, 이 점을 모르면 며칠 뒤에 놀라요.

### 파일이 바뀌어도 앱은 모를 수 있어요

![[if-30-2_고친_값이_이용자까지.svg]]

스프링 부트는 켜질 때 설정을 읽어 객체에 넣어요. 파일이 바뀌어도 이미 만든 객체는 그대로예요. 다시 읽게 하려면 코드를 따로 써야 해요. 그리고 Pod마다 바뀌는 때가 달라서 **한동안 둘이 섞여요.**

그래서 이 책은 설정을 바꾸는 일도 **배포로** 다뤄요.

### 이름에 내용을 섞으면 저절로 새로 켜져요

Kustomize의 `configMapGenerator`는 ConfigMap의 이름 뒤에 내용으로 만든 접미사를 붙여요. 내용이 바뀌면 이름이 바뀌고, 그 이름을 가리키는 Pod의 틀도 바뀌니 새로 켜져요.

```yaml src=lab08/deploy/overlays/lab/kustomization.yaml lines=6-10
configMapGenerator:
  - name: ride-options
    literals:
      - RELEASE_ID=r1
      - MAP_ENABLED=true
```

이름이 바뀌는 것과 고정된 것을 견줬어요.

```text out=scripts/30-hash lines=1-3
ConfigMap의 이름      처음           지도를 끄고 apply  rollout undo        남은 ConfigMap
내용으로 만든 접미사  1번째, 200 r1  2번째, 503 r2      3번째, 200 r1       2개
고정된 이름           1번째, 200 r1  1번째, 200 r1      되돌릴 버전이 없음  1개
```

- 이름이 바뀌면: 지도를 끈 버전이 새로 켜졌고, `rollout undo`로 **설정까지** 되돌아갔어요. 옛 ConfigMap이 남아 있어서예요.
- 이름이 고정이면: `apply`는 성공했는데 **아무 일도 안 일어났어요.** 되돌릴 버전도 없어요.

예상 문제의 답은 "다음에 다시 켤 때까지 안 달라져요"예요. 새벽에 끄려던 기능은 그대로고, 며칠 뒤 상관없는 배포에서 **갑자기** 꺼져요.

### 비밀은 따로 두는 것부터예요

**Secret**은 ConfigMap과 모양이 거의 같아요. 값이 base64로 적혀 있을 뿐이에요. 암호가 아니라 **글자를 바꿔 적은 것**이라 누구나 되돌려요. 가짜 비밀번호로 어디서 보이는지 열어 봤어요.

```text out=scripts/30-secret lines=8-15
들여다본 곳                             비밀번호
kubectl describe secret                 안 보임
kubectl describe pod                    안 보임
컨테이너 안의 env                       그대로 보임
etcd에 저장된 바이트                    그대로 보임
view 권한으로 get secret                안 됨
edit 권한으로 get secret                됨
get secret은 막고 Pod 만들기만 준 계정  그대로 보임
```

- `etcd`에 **그대로** 적혀 있어요. 기본값으로는 암호화하지 않아요. 백업 파일에도 그대로 들어가요.
- `get secret`을 막아도 **Pod를 만들 수 있으면** 읽을 수 있어요. 비밀을 붙인 Pod를 만들고 로그를 보면 돼요.
- 기본 역할 `view`는 비밀을 못 보고 `edit`은 봐요.

```bash src=30-secret.sh#leak
leak() {                      # Secret을 붙인 Pod를 만들고, 그 로그를 읽어요
  as="--as=system:serviceaccount:$ns:maker"
  k $as get secret db > /dev/null 2>&1 && return 1      # 직접 읽기는 거절돼요
  k $as create -f - > /dev/null <<'EOF'
apiVersion: v1
kind: Pod
metadata: { name: leak }
spec:
  restartPolicy: Never
  containers:
    - name: leak
      image: busybox:1.37
      command: [ printenv, P ]
      env: [ { name: P, valueFrom: { secretKeyRef: { name: db, key: password } } } ]
EOF
  until_ok 60 "k $as get pod leak -o jsonpath='{.status.phase}' | grep -q Succeeded"
  k $as logs leak | found
}
```

그래서 비밀의 경계는 자원 하나가 아니라 **네임스페이스**예요. etcd 암호화, 외부 비밀 저장소, 돌려 바꾸기는 [[IF-14부_보안과_데이터_복구#^if-53|53장]]에서 해요.

### 어디에 쓰느냐가 수명이에요

```text out=scripts/30-volume lines=8-14
[없앤 것마다]
없앤 것                      컨테이너 안  emptyDir  PVC
컨테이너 (다시 켜짐)         사라짐       있음      있음
Pod                          사라짐       사라짐    있음
PVC (reclaimPolicy: Delete)  사라짐       사라짐    사라짐
  옛 PV: 함께 사라짐
  reclaimPolicy: Retain이었다면: PV는 Released, 파일은 노드에 남아 있음
```

| 쓰는 곳 | 견디는 것 | 두는 것 |
|---|---|---|
| 컨테이너 안 | 아무것도 못 견뎌요 | 없어져도 되는 것도 되도록 안 써요. `readOnlyRootFilesystem` |
| **emptyDir** | 컨테이너가 다시 켜지는 것 | 임시 파일, 두 컨테이너가 나눠 볼 파일 |
| **PVC** | Pod가 새로 생기는 것 | DB의 데이터 |
| 객체 저장소, 관리형 DB | 클러스터가 사라지는 것 | 이용자의 사진, 업무 데이터 |

디스크는 세 장으로 나뉘어요. 앱은 **PVC**에 "100Mi가 필요해요"라고 신청하고, **StorageClass**가 어떤 디스크를 만들지 정하고, 만들어진 진짜 디스크가 **PV**예요. 만들고 붙이는 일은 저장소마다 있는 **CSI 드라이버**가 해요.

```mermaid
flowchart LR
    A["Pod"] --> B["PVC<br/>신청서"]
    B --> C["StorageClass<br/>만드는 규칙"]
    C --> D["PV<br/>진짜 디스크"]
    B -. "묶임" .- D
```

PVC만 만들었더니 `Pending`에 멈춰 있었어요.

```text out=scripts/30-volume lines=5-6
  Pending: WaitForFirstConsumer waiting for first consumer to be created before binding
  Pod를 만든 뒤: Bound
```

고장이 아니에요. `WaitForFirstConsumer`는 Pod가 갈 노드가 정해진 뒤에 디스크를 만들어요. 데이터 센터 하나에만 있는 디스크를 엉뚱한 곳에 만들지 않으려고요.

### 일부러 깨 봐요: DB를 두 개로 늘려요

Postgres를 **StatefulSet**으로 올리고 1,200점을 적은 뒤, 지우고 늘려 봤어요.

```yaml src=30-pg.sh#db lines=24-28
volumeClaimTemplates:
  - metadata: { name: data }
    spec:
      accessModes: [ ReadWriteOnce ]
      resources: { requests: { storage: 200Mi } }
```

```text out=scripts/30-pg lines=1-6
한 일               db-0  db-1       PVC
처음                1200  -          data-db-0
Pod를 지움          1200  -          data-db-0
replicas를 2로      1200  표가 없음  data-db-0 data-db-1
StatefulSet을 지움  -     -          data-db-0 data-db-1
다시 만듦           1200  -          data-db-0 data-db-1
```

- Pod를 지워도 같은 이름이 **같은 디스크**를 다시 물어 1,200점이 남았어요.
- `replicas: 2`로 늘리자 **텅 빈 DB가 하나 더** 생겼어요. 복제가 아니에요. 서비스가 둘로 나눠 보내면 절반은 "그런 표가 없다"고 해요.
- StatefulSet을 지워도 PVC는 남아요. 다시 만들면 이어져요. 데이터를 지키려는 기본값이에요.

**고친 뒤**: 복제가 필요하면 DB의 복제를 아는 **오퍼레이터**(CloudNativePG 등)나 관리형 DB를 써요. 이 책의 돌멩이 서비스는 RDS를 골랐어요([[IF-5부_AWS_네트워크와_클라우드_자원#^if-19|19장]]).

**그래도 남는 위험**: PVC를 지우면 `reclaimPolicy: Delete`인 디스크는 **함께 사라져요.** 앞의 실험에서도 파일이 없어졌어요. 네임스페이스를 지우는 것도 같아요. 그리고 디스크가 남아 있는 것은 백업이 아니에요. 잘못 지운 줄은 잘못 지워진 채로 남아요([[IF-14부_보안과_데이터_복구#^if-55|55장]]).

### 무엇을 고를까요

| 설정을 넣는 방법 | 맞는 때 | 대가 |
|---|---|---|
| **환경 변수와 해시 접미사** | 대부분. 바꾸면 배포가 돼요 | 바꿀 때마다 Pod를 새로 켜요 |
| 폴더째 붙인 파일과 다시 읽기 | 인증서처럼 자주 바뀌고 앱이 다시 읽을 줄 알 때 | 1분 남짓, Pod마다 다른 때 |
| 기능 스위치 서비스 | 몇 초 안에, 이용자마다 다르게 | 하나를 더 믿어야 해요. 멈췄을 때의 기본값도 정해요 |
| 앱 안의 기본값 | 바뀔 일이 없는 것 | 바꾸려면 다시 빌드해요 |

> [!example] 실무에서 만나면
> "설정을 바꿨는데 그대로예요"는 도는 Pod가 **진짜로 가진 값**을 봐요. `ride-api`를 내 이름으로 바꿔요.
> ```bash
> # 가리키는 이름
> kubectl get deploy ride-api -o jsonpath='{..configMapRef.name}{"\n"}'
> # 도는 값
> kubectl exec deploy/ride-api -- printenv MAP_ENABLED
> # AGE가 고친 때보다 오래됐나
> kubectl get pod -l app.kubernetes.io/name=ride-api
> # 이름이 고정이면 손으로
> kubectl rollout restart deploy/ride-api
> ```
> 셸이 없는 이미지라면 `printenv`가 안 돼요. 앱이 켜질 때 설정의 **이름과 버전**을 로그에 남기게 해요. 비밀은 남기지 않아요.

### 일곱 질문으로 정리하면

| 질문 | 설정, 비밀, 저장소 |
|---|---|
| **왜 필요한가** | 같은 이미지를 환경마다 다르게 돌리고, 데이터는 Pod보다 오래 살아야 해서 |
| **푸는 문제** | 이미지와 설정 나누기, 비밀에 권한 따로 주기, 디스크를 Pod에 다시 붙이기 |
| **안에서 하는 일** | kubelet이 값을 넣고 파일을 맞춰요. CSI가 디스크를 만들고 붙여요 |
| **없으면 생기는 일** | 설정 하나에 다시 빌드하고, Pod가 죽으면 데이터가 사라져요 |
| **쓸 때와 안 쓸 때** | 설정은 늘. PVC는 DB를 직접 돌릴 때만. 업무 데이터는 관리형이 먼저예요 |
| **대안과 대가** | 스위치 서비스는 빠르지만 의존이 하나 늘어요 |
| **고장 나면** | 가리키는 이름, 도는 값, Pod의 나이 차례로 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. 환경 변수는 켜질 때 한 번 받아 적은 값이에요.
2. base64는 암호가 아니에요. Pod를 만들 수 있으면 비밀을 읽을 수 있어요.
3. replicas를 늘린다고 DB가 복제되지 않아요.

**직접 풀어 보기**: 인증서 파일을 Secret으로 폴더째 붙였어요. 새 인증서로 바꾼 지 10분이 지났는데 앱은 옛것을 보여 줘요. 볼 곳 둘을 적어 보세요. 이어서 [[IF_연습문제#^ex-30|연습문제 30]]. 해설은 [[IF_연습문제_해설#^sol-30|해설 30]].

**면접 질문**: "ConfigMap을 수정하면 실행 중인 애플리케이션에 바로 반영됩니까?" [[IF_면접_질문#^iv-30|면접 질문 30]]

- 꼬리 질문: Secret을 base64로 저장하는 것은 왜 안전하지 않습니까?

**다음 장으로**: 설정을 바꾸면 Pod가 새로 켜져요. 새 Pod는 언제부터 요청을 받아도 될까요?

### 출처

- 설정과 비밀: [ConfigMaps](https://kubernetes.io/docs/concepts/configuration/configmap/), [Secrets](https://kubernetes.io/docs/concepts/configuration/secret/), 디스크: [Persistent Volumes](https://kubernetes.io/docs/concepts/storage/persistent-volumes/), [Storage Classes](https://kubernetes.io/docs/concepts/storage/storage-classes/)
- 순서가 있는 앱: [StatefulSets](https://kubernetes.io/docs/concepts/workloads/controllers/statefulset/), 접미사: [Kustomize로 관리하기](https://kubernetes.io/docs/tasks/manage-kubernetes-objects/kustomization/)
- 실행한 것: `scripts/30-when`, `scripts/30-hash`, `scripts/30-secret`, `scripts/30-volume`, `scripts/30-pg`. 관련 실습 [[IF_검증_기록과_참고자료#^e01|E01]]. **증거의 수준**: 진짜 쿠버네티스 1.35.0(kind)이에요. 디스크는 노드의 폴더를 쓰는 local-path예요. EBS가 다른 영역의 노드에 못 붙는 모습은 보지 못했어요. 확인한 날 2026-12-25.

---

## 31장. 느리게 시작하는 앱과 고장 난 앱을 어떻게 구분할까? ^if-31

**먼저 알면 좋은 것**: [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-00|00장]]의 생존과 준비, [[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-11|11장]]의 정상 종료, [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-28|28장]]의 준비된 대상 · 이전 [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-30|30장]] · 다음 [[IF-9부_용량_오토스케일링과_EKS#^if-32|32장]]

### 먼저 답부터

**검사를 셋으로 나눠 물어요. 시작 검사는 "다 켜졌나", 준비 검사는 "지금 받아도 되나", 생존 검사는 "다시 켜야 낫나"예요. 실패했을 때 하는 일이 달라서 섞으면 멀쩡한 앱을 죽여요.**

![[if-31-1_세_검사가_묻는_것.svg]]

- 준비 검사는 명단에서 **빼기만** 해요. 나아지면 저절로 돌아와요.
- 생존 검사는 **죽여요.** 다시 켠다고 낫지 않는 고장을 여기 넣으면 안 돼요.
- 끝날 때도 순서가 있어요. 명단에서 빠질 틈을 주고, 하던 요청을 마치고, 꺼요.

### 먼저 예상해 보세요

> DB가 90초 동안 멈췄어요. 앱의 생존 검사가 DB까지 확인해요. 이 90초와 그 뒤에 앱에서 무슨 일이 생길까요?

### 세 가지 고장을 따로 일으켜요

[[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-27|27장]]에서 생존 검사가 느린 앱을 죽이는 것을 봤어요. 이번에는 검사 셋을 모두 두고 고장을 하나씩 일으켰어요.

```yaml src=31-probes.sh#three lines=14-25
startupProbe:                    # 다 켜졌나. 끝날 때까지 아래 둘은 쉬어요
  httpGet: { path: /livez, port: http }
  periodSeconds: 2
  failureThreshold: 30
readinessProbe:                  # 지금 새 요청을 받아도 되나
  httpGet: { path: /readyz, port: http }
  periodSeconds: 2
  failureThreshold: 2
livenessProbe:                   # 다시 켜야 낫는 고장인가
  httpGet: { path: /livez, port: http }
  periodSeconds: 5
  failureThreshold: 3
```

앱 둘에 쉬지 않고 요청을 보내면서 봤어요. `명단에`는 둘 가운데 가장 적게 남았을 때의 수예요.

```text out=scripts/31-probes lines=1-4
일으킨 일                다시 켜짐  명단에  실패한 요청  그다음
켜지는 데 20초 (새 Pod)  0번        1개     0/1740       새것은 켜지면 넣어요
준비 검사 실패           0번        1개     0/3401       준비되면 넣어요 (2개)
생존 검사 실패           1번        1개     80/6288      컨테이너만 다시 켜요 (2개)
```

- **느린 시작**: 새 Pod는 명단에 안 들어가요. 옛 Pod가 답하니 실패가 0이에요.
- **준비 실패**: 하나가 명단에서 빠지고 남은 하나가 다 받아요. 다시 켜지 않아요. 준비되면 돌아와요.
- **생존 실패**: 컨테이너가 다시 켜져요. 그사이 **요청 일부를 잃었어요.** 죽는 순간에는 아직 명단에 있어서예요.

**정확히 말하면** 생존 검사가 실패해도 곧바로 명단에서 빼지는 않아요. 준비 검사가 따로 실패해야 빠져요. 두 검사는 서로를 기다리지 않아요.

| 숫자 | 뜻 | 이 책의 앱 |
|---|---|---|
| `periodSeconds` × `failureThreshold` | 실패라고 정하기까지 걸리는 시간 | 시작 3초 × 40 = 약 120초 |
| `timeoutSeconds` | 답을 기다리는 시간. 기본은 **1초** | 2초. 바쁠 때 1초는 짧아요 |
| `successThreshold` | 몇 번 성공해야 하나. 시작과 생존은 늘 1 | 1 |

### 검사 주소에는 무엇을 넣을까요

스프링 부트는 두 주소를 따로 줘요. `management.endpoint.health.probes.enabled=true`면 `/actuator/health/liveness`와 `/readiness`가 생겨요. 여기에 DB는 **안 들어 있어요.** 모두 더한 `/actuator/health`에는 들어 있어요.

| 상황 | 시작 | 준비 | 생존 |
|---|---|---|---|
| 켜는 중 | 실패 | 쉼 | 쉼 |
| 교착 상태로 아무 답도 못 함 | - | 실패 | **실패** |
| 이 Pod의 캐시를 채우는 중 | - | 실패 | 성공 |
| 모두가 쓰는 DB가 멈춤 | - | 정하기 나름 | **성공** |
| 지도 기능이 꺼짐 (r2) | 성공 | 성공 | 성공 |

마지막 줄이 [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-03|03장]]의 이야기예요. 검사 셋이 모두 초록인데 이용자는 503을 받아요. 검사는 프로세스를 묻지 **업무를** 묻지 않아요. 업무는 배포할 때 진짜 요청을 보내 따로 확인해요([[IF-12부_중단을_줄이는_배포와_복구#^if-45|45장]]).

### 끝낼 때도 순서가 있어요

![[if-31-2_끝나는_순서.svg]]

9초 걸리는 요청을 받은 Pod를 지우고, 무슨 일이 몇 초에 일어나는지 쟀어요.

```text out=scripts/31-order lines=1-10
지운 뒤  일어난 일
0.0초    삭제를 적었어요 (유예 30초 시작)
0.1초    명단: ready false, terminating true
2.3초    Pod로 곧장 새 요청: 받아 줘요
5.1초    앱이 SIGTERM을 받고 새 연결을 닫았어요
6.2초    Pod로 곧장 새 요청: 거절
8.1초    9초짜리 요청: 끝까지 받았어요
8.2초    앱이 하던 요청을 다 마쳤어요
8.5초    명단: 없음
8.8초    Pod가 사라졌어요
```

```mermaid
sequenceDiagram
    participant A as API 서버
    participant K as 그 노드의 kubelet
    participant P as 노드들의 kube-proxy
    participant J as 앱
    A->>K: 지우기로 했어요
    A->>P: 명단에서 빠졌어요
    K->>K: preStop, 5초 쉬기
    P->>P: 규칙을 고쳐 써요
    K->>J: SIGTERM
    J->>J: 새 연결은 거절, 하던 것은 마무리
```

지우는 일과 명단에서 빼는 일은 **동시에** 시작돼요. 어느 쪽이 먼저 끝날지 정해져 있지 않아요. 앱이 먼저 문을 닫으면, 아직 옛 명단을 든 노드가 보낸 요청이 거절당해요. **preStop의 5초**는 명단이 퍼질 틈이에요.

**정확히 말하면** 유예 시간(`terminationGracePeriodSeconds`)은 preStop까지 **합쳐서** 재요. 다 쓰면 하던 일이 남았어도 SIGKILL이에요. 그래서 `쉬는 시간 + 가장 긴 요청 < 유예 시간`이어야 해요.

### 일부러 깨 봐요: 끝내는 방법 넷을 견줘요

Pod 셋을 새것으로 바꾸는 동안 1초에 80번씩 짧은 요청을 보냈어요. 12초 걸리는 요청도 1초에 둘씩 섞었어요.

```yaml src=31-drain.sh#pause lines=1-2
lifecycle:
  preStop: { sleep: { seconds: 5 } }     # 명단이 퍼질 때까지 앱을 그냥 둬요
```

```text out=scripts/31-drain lines=1-5
끝내는 방법                             짧은 요청의 실패  12초짜리 요청의 실패
바로 끝내기                             67/3600           22/76
하던 일은 마치기 (graceful)             87/3600           1/76
5초 있다가 마치기 (preStop + graceful)  0/3600            0/76
같은 방법, 유예 시간만 7초              0/3600            11/76
```

![[if-31-3_끝내는_방법마다_잃은_요청.svg]]

- 바로 끝내면 짧은 것도 긴 것도 잃어요.
- `server.shutdown=graceful`만으로는 짧은 요청을 여전히 잃어요. 앱은 얌전히 끝내는데 **노드가 아직 보내요.**
- 5초를 쉬면 둘 다 안 잃었어요.
- 유예 시간이 짧으면 긴 요청이 끊겨요. 이용자는 됐는지 안 됐는지 몰라요([[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-02|02장]]).

**고친 뒤**: preStop으로 5초 쉬고, graceful로 마치고, 유예는 둘을 더한 것보다 길게 잡아요. `sleep` 동작은 셸이 없는 이미지에서도 돼요. 1.34부터 정식 기능이에요.

**그래도 남는 위험**: 노드가 갑자기 꺼지면 이 순서가 통째로 없어요. 끝내지 못한 일은 남아요. 그래서 다시 보내도 되는 요청([[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-02|02장]])이 여전히 필요해요. 로드 밸런서가 Pod로 곧장 보내면 그쪽의 배출 시간도 맞춰야 해요([[IF-5부_AWS_네트워크와_클라우드_자원#^if-18|18장]]).

### 함께 쓰는 것을 생존 검사에 넣으면 같이 죽어요

돌멩이 서비스의 앱 여섯 개를 둘씩 나눠 DB를 넣는 곳만 다르게 했어요. 그리고 DB를 90초 멈췄어요. 사진 검사는 DB를 안 쓰는 기능이에요.

```text out=scripts/31-shared lines=1-4
DB를 넣은 검사    90초 동안 다시 켜짐  점수 보기 (DB가 필요)  사진 검사 (DB가 필요 없음)
생존 검사         7번                  앱이 500로 답함        87% 됨
준비 검사         0번                  연결 안 됨             0% 됨
어디에도 안 넣음  0번                  앱이 500로 답함        100% 됨
```

예상 문제의 답이에요.

- **생존**에 넣으면 모두 다시 켜지기를 되풀이해요. DB는 앱을 다시 켜도 안 돌아와요. DB가 필요 없는 기능까지 함께 끊겨요.
- **준비**에 넣으면 다시 켜지지는 않지만 **모두 한꺼번에** 명단에서 빠져요. 보낼 곳이 아무 데도 없어요.
- 어디에도 안 넣으면 DB가 필요 없는 기능은 살아 있어요. 필요한 기능은 앱이 까닭을 담아 답할 수 있어요.

그래서 이 책의 기준은 이래요. 생존에는 **이 프로세스만의** 고장을, 준비에는 **이 Pod만의** 사정을 넣어요. 모두가 함께 쓰는 것은 검사가 아니라 지표와 알림으로 봐요([[IF-13부_사용자가_겪는_문제를_관찰한다#^if-50|50장]]).

### 무엇을 고를까요

| 상황 | 이렇게 | 대가 |
|---|---|---|
| 보통의 스프링 부트 앱 | 시작, 준비, 생존 셋과 preStop 5초 | 배포가 Pod마다 몇 초 길어져요 |
| 켜지는 시간이 들쭉날쭉 | 시작 검사를 넉넉히. 생존은 빠르게 | 정말 못 켜질 때 늦게 알아요 |
| 다시 켜도 안 낫는 앱 | 생존 검사를 **안 둬요.** 준비와 알림만 | 멈춘 프로세스를 사람이 알아채야 해요 |
| 몇 분 걸리는 요청 | 큐에 넣고 작업으로 나눠요 | 구조가 바뀌어요. 유예만 늘리면 배포가 몇 분씩 걸려요 |

> [!example] 실무에서 만나면
> "배포할 때마다 502가 몇 개 나와요"는 끝내는 순서를 봐요. `ride-api`를 내 이름으로 바꿔요.
> ```bash
> kubectl get deploy ride-api -o yaml | grep -E 'grace|preStop|sleep|seconds:' -A1
> # 배포하며 지켜봐요
> kubectl get endpointslice -l kubernetes.io/service-name=ride-api -w
> # 마무리를 했나
> kubectl logs POD | grep -i 'graceful'
> # 137이면 시간 초과
> kubectl get pod POD -o jsonpath='{..lastState.terminated.exitCode}'
> ```
> 다시 켜지기가 여러 Pod에서 **같은 때**에 일어나면 앱보다 함께 쓰는 것을 먼저 의심해요.

### 일곱 질문으로 정리하면

| 질문 | 상태 검사와 종료 |
|---|---|
| **왜 필요한가** | 켜진 것과 받을 수 있는 것과 낫지 않는 고장이 서로 달라서 |
| **푸는 문제** | 준비 안 된 Pod로 안 보내기, 멈춘 앱 되살리기, 끝낼 때 요청 지키기 |
| **안에서 하는 일** | kubelet이 주기마다 물어 명단에서 빼거나 다시 켜요. 끝낼 때는 신호와 유예를 줘요 |
| **없으면 생기는 일** | 켜지자마자 요청이 가고, 멈춘 앱이 계속 받고, 배포마다 몇 개씩 끊겨요 |
| **쓸 때와 안 쓸 때** | 준비는 요청을 받는 앱 모두. 생존은 다시 켜면 낫는 고장이 있을 때만 |
| **대안과 대가** | 넓은 검사는 많이 잡지만 함께 죽고, 좁은 검사는 업무 오류를 놓쳐요 |
| **고장 나면** | 다시 켜진 횟수, 종료 코드, 여러 Pod가 같은 때인지 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. 준비 실패는 빼고, 생존 실패는 죽여요.
2. 함께 쓰는 것을 생존 검사에 넣으면 함께 죽어요.
3. 끝낼 때는 쉬고, 마치고, 꺼요. 유예는 그 합보다 길어야 해요.

**직접 풀어 보기**: 유예 30초, preStop 10초, 가장 긴 요청이 25초예요. 배포할 때 무슨 일이 생기고 숫자를 어떻게 바꿀까요? 이어서 [[IF_연습문제#^ex-31|연습문제 31]]. 해설은 [[IF_연습문제_해설#^sol-31|해설 31]].

**면접 질문**: "readiness probe와 liveness probe에 각각 무엇을 넣어야 합니까?" [[IF_면접_질문#^iv-31|면접 질문 31]]

- 꼬리 질문: 무중단 배포인데 배포 순간에만 502가 발생합니다. 무엇을 의심하시겠습니까?

**다음 장으로**: Pod는 이제 켜지고, 받고, 잘 끝나요. 그런데 몇 개를, 얼마나 크게 켜야 할까요?

### 출처

- 검사 셋: [Liveness, Readiness, and Startup Probes](https://kubernetes.io/docs/concepts/workloads/pods/probes/), 종료 순서와 유예: [Pod Lifecycle](https://kubernetes.io/docs/concepts/workloads/pods/pod-lifecycle/#pod-termination), preStop: [Container Lifecycle Hooks](https://kubernetes.io/docs/concepts/containers/container-lifecycle-hooks/)
- 스프링 부트의 두 주소: [Kubernetes Probes](https://docs.spring.io/spring-boot/reference/actuator/endpoints.html#actuator.endpoints.kubernetes-probes), 얌전히 끝내기: [Graceful Shutdown](https://docs.spring.io/spring-boot/reference/web/graceful-shutdown.html)
- 실행한 것: `scripts/31-probes`, `scripts/31-order`, `scripts/31-drain`, `scripts/31-shared`. 관련 실습 [[IF_검증_기록과_참고자료#^e05|E05]], [[IF_검증_기록과_참고자료#^e06|E06]]. **증거의 수준**: 진짜 쿠버네티스 1.35.0(kind)이고 요청은 클러스터 안에서 Service로 보냈어요. 잃은 요청의 수는 돌릴 때마다 달라요. 클라우드 로드 밸런서의 배출은 보지 못했어요. 확인한 날 2026-12-25.
