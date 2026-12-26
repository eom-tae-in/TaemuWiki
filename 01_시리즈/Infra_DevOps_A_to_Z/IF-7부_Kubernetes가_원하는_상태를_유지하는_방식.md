---
tags: [infra, java, spring]
---
# 7부. Kubernetes가 원하는 상태를 유지하는 방식 ^part-07

이전: [[IF-6부_클라우드_자원을_코드로_관리한다|6부]] · [[IF_학습_로드맵|학습 로드맵]] · 다음: [[IF-8부_트래픽_설정_데이터와_상태_검사|8부]]

> [!abstract] 7부에서 할 수 있게 되는 일
> YAML 한 장이 도는 컨테이너가 되기까지 **누가 무엇을 하는지** 말할 수 있어요. 지웠는데 다시 생기는 까닭과, 다시 켜진 것과 새로 생긴 것의 차이를 알아요. 일의 성질에 맞는 종류를 고르고, 안 켜지는 Pod의 까닭을 몇 분 안에 찾아요.

![[if-p7_이번_부에서_다룰_곳.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-24\|24장]] | kubectl로 제출한 YAML은 어디로 갈까? | 부품마다 책임을 말하고, 거절당한 문을 찾아요 |
| [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-25\|25장]] | Pod 하나를 지웠더니 왜 다시 생길까? | 주인을 따라가 무엇을 고쳐야 하는지 찾아요 |
| [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-26\|26장]] | 매분 실행하는 작업을 Deployment로 만들까? | 다섯 종류 가운데 고르고, 두 번 돌아도 괜찮게 만들어요 |
| [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-27\|27장]] | Pod가 계속 Pending이거나 재시작하면 어디를 볼까? | 멈춘 걸음을 찾아 볼 곳을 좁혀요 |

> [!note] 이번 부의 실험
> 모두 **진짜 쿠버네티스 1.35.0**에서 돌렸어요. 다만 노드가 진짜 서버가 아니라 도커 컨테이너인 **kind**예요. 관리 노드 하나와 일하는 노드 둘이에요. 노드가 정말로 꺼지는 고장과 여러 데이터 센터에 걸친 동작은 여기서 볼 수 없어요. 켜는 법은 `_실습` 폴더에서 `./cluster up`이에요. 내 `~/.kube/config`는 건드리지 않아요.

---

## 24장. kubectl로 제출한 YAML은 어디로 갈까? ^if-24

**먼저 알면 좋은 것**: [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-01|01장]]의 노드와 Pod · 이전 [[IF-6부_클라우드_자원을_코드로_관리한다#^if-23|23장]] · 다음 [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-25|25장]]

### 먼저 답부터

**API 서버가 받아 검사하고 etcd에 적어요. 그다음은 저마다 지켜보던 이들이 자기 몫만 해요. 컨트롤러가 Pod를 만들고, 스케줄러가 자리를 정하고, 그 노드의 kubelet이 컨테이너를 켜요.**

![[if-24-1_모두가_API_서버만_봐요.svg]]

- `kubectl apply`가 성공했다는 말은 **적혔다**는 뜻이에요. 켜졌다는 뜻이 아니에요.
- 부품끼리는 서로 부르지 않아요. 모두 API 서버의 기록만 봐요.
- 그래서 컨트롤 플레인이 멈춰도 **이미 도는 앱은 계속 답해요.**

### 먼저 예상해 보세요

> 새벽에 쿠버네티스의 API 서버가 한 시간 동안 죽었어요. 자전거를 빌리려는 이용자는 무엇을 볼까요?

### 여럿의 컴퓨터를 하나처럼 쓰고 싶어요

[[IF-4부_Docker와_실행_환경#^if-15|15장]]의 Compose는 컴퓨터 한 대에서 컨테이너들을 켰어요. 컴퓨터가 열 대가 되면 사람이 정할 것이 생겨요. 어느 컴퓨터에 켤까, 한 대가 꺼지면 누가 옮길까, 이용자는 어디로 보낼까. **쿠버네티스**는 "이 앱을 세 개 켜 둬"라고 적어 내면 그렇게 유지해 주는 프로그램이에요.

컴퓨터 하나를 **노드**, 함께 켜지는 컨테이너의 가장 작은 묶음을 **Pod**라고 해요. 대개 Pod 하나에 앱 컨테이너 하나예요. 결정하는 쪽을 **컨트롤 플레인**이라고 해요.

| 부품 | 하는 일 하나 |
|---|---|
| **API 서버** | 읽고 쓰는 유일한 창구. 누구인지, 해도 되는지, 모양이 맞는지 검사해요 |
| **etcd** | 모든 것을 적어 두는 저장소. API 서버만 만져요 |
| **컨트롤러 매니저** | 원하는 수와 지금 수를 견줘 만들고 지워 달라고 적어요 |
| **스케줄러** | 자리가 안 정해진 Pod를 찾아 노드를 골라 적어요 |
| **kubelet** | 노드마다 하나. 자기 노드에 배정된 Pod를 켜고 지켜봐요 |
| **컨테이너 런타임** | containerd. 이미지를 받아 진짜로 컨테이너를 켜요([[IF-4부_Docker와_실행_환경#^if-12\|12장]]) |
| **CNI 플러그인** | Pod에 IP를 주고 노드 사이에 길을 놓아요 |
| **kube-proxy** | 서비스의 주소로 온 것을 Pod로 보내는 규칙을 노드에 적어요([[IF-8부_트래픽_설정_데이터와_상태_검사#^if-28\|28장]]) |

### 한 장이 여섯 걸음을 지나 켜져요

```yaml src=24-journey.sh#yaml
apiVersion: apps/v1
kind: Deployment
metadata: { name: ride }
spec:
  replicas: 2
  selector: { matchLabels: { app: ride } }
  template:
    metadata: { labels: { app: ride } }
    spec:
      containers:
        - { name: app, image: busybox:1.37, command: [sleep, "600"] }
```

이 한 장을 내고 API 서버에 남은 기록을 읽었어요. 누가 무엇을 했는지 이름이 적혀 있어요.

```text out=scripts/24-journey lines=3-9
누가                   무엇에      한 일              남긴 말
deployment-controller  Deployment  ScalingReplicaSet  Scaled up replica set ride-7b769dcb9c from 0 to 2
replicaset-controller  ReplicaSet  SuccessfulCreate   Created pod: ride-7b769dcb9c-m7lbq
default-scheduler      Pod         Scheduled          ride-7b769dcb9c-m7lbq to if-lab-worker2
kubelet                Pod         Pulled             Container image "busybox:1.37"
kubelet                Pod         Created            Container created
kubelet                Pod         Started            Container started
```

내가 낸 것은 Deployment 하나인데 etcd에는 네 개가 적혔어요. ReplicaSet과 Pod는 컨트롤러가 대신 적었어요.

```text out=scripts/24-journey lines=12-15
/registry/deployments/way-30689/ride
/registry/pods/way-30689/ride-7b769dcb9c-m7lbq
/registry/pods/way-30689/ride-7b769dcb9c-nc859
/registry/replicasets/way-30689/ride-7b769dcb9c
```

```mermaid
sequenceDiagram
    participant A as API 서버
    participant C as 컨트롤러
    participant S as 스케줄러
    participant K as kubelet
    Note over A: Deployment가 적혔어요
    C->>A: 보니 Pod가 없네. 둘 적기
    S->>A: 자리가 빈 Pod네. 노드 적기
    K->>A: 내 노드 것이네. 켜고 상태 적기
```

**정확히 말하면** 부품들은 1초마다 묻지 않아요. API 서버에 "바뀌면 알려 달라"고 연결을 열어 둬요(watch). 알림을 놓칠 수 있으니 가끔 전부 다시 읽어요.

### 적히기 전에 문을 네 개 지나요

![[if-24-2_문이_네_개예요.svg]]

문마다 일부러 걸려 봤어요.

```text out=scripts/24-gates lines=1-8
보낸 것                              답   까닭
틀린 토큰으로 조회                   401  Unauthorized
이름표 없이 조회                     403  User system:anonymous
읽기 권한만 있는 계정으로 조회       200  (목록을 줬어요)
같은 계정으로 만들기                 403  cannot create resource pods
관리자가 root로 도는 Pod             403  violates PodSecurity restricted:latest
관리자가 규칙에 맞는 둘째 Pod        403  exceeded quota: small, requested: pods=1, used: pods=1, limited: pods=1
containers를 containerz로 잘못 적음  400  unknown field spec.containerz
```

같은 403이 두 가지예요. "이 사람은 못 해요"(인가)와 "누구든 이런 것은 못 해요"(admission)예요. 앞의 것은 권한을 받아야 하고([[IF-14부_보안과_데이터_복구#^if-52|52장]]), 뒤의 것은 **YAML을 고쳐야** 해요. 관리자도 막혔어요.

**admission**은 적기 바로 앞에서 규칙을 보는 단계예요. root로 도는 것을 막고, 네임스페이스의 개수를 세고, 빠진 기본값을 채워 넣기도 해요. 회사의 규칙(이미지는 우리 저장소에서만)을 여기에 더할 수 있어요.

표에 없는 문이 하나 더 있어요. 칸은 맞는데 **값이 앞뒤가 안 맞으면** 422예요. [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-28|28장]]에서 만나요.

### 일부러 깨 봐요: 부품을 하나씩 멈춰요

앱 둘을 켜 두고 컨트롤 플레인의 부품을 하나씩 멈췄어요. 그때마다 네 가지를 해 봤어요.

```text out=scripts/24-stop lines=1-6
멈춘 부품                앱에 보낸 요청  조회     새 Pod                개수 늘리기
없음                     20/20           돼요     Running (이벤트 4개)  늘어요
kube-scheduler           20/20           돼요     Pending (이벤트 0개)  늘어요
kube-controller-manager  20/20           돼요     Running (이벤트 4개)  안 늘어요
kube-apiserver           20/20           안 돼요  못 만들어요           안 늘어요
etcd                     20/20           안 돼요  못 만들어요           안 늘어요
```

![[if-24-3_멈춰도_앱은_돌아요.svg]]

- 앱에 보낸 요청은 **언제나** 답이 왔어요. 요청은 API 서버를 지나지 않아요. 예상 문제의 답은 "대부분 아무것도 못 느껴요"예요.
- 스케줄러가 없으면 새 Pod는 `Pending`이에요. 이벤트가 **0개**예요. 자리가 모자라면 `FailedScheduling`이라도 남아요. 아무 말도 없는 Pending은 스케줄러를 의심해요.
- 컨트롤러 매니저가 없으면 개수를 늘려도 **적히기만** 하고 아무도 안 만들어요.

**고친 뒤**: 부품을 되살리면 밀린 일을 스스로 해요. "지금 모습"을 다시 보니까요. 관리형 쿠버네티스(EKS)는 컨트롤 플레인을 여러 영역에 두고 AWS가 돌봐요([[IF-9부_용량_오토스케일링과_EKS#^if-35|35장]]).

**그래도 남는 위험**: 컨트롤 플레인이 없는 동안 **앱이나 노드가 하나라도 죽으면** 아무도 다시 만들지 않아요. 배포도, 자동으로 늘리기도 멈춰요. 앱이 멀쩡하다고 미뤄도 되는 고장이 아니에요.

### 무엇을 고를까요

| | 맞는 때 | 대가 |
|---|---|---|
| **서버 한 대와 Compose** | 앱이 두세 개, 잠깐 멈춰도 돼요 | 서버가 죽으면 사람이 옮겨요 |
| **ECS, Cloud Run 같은 관리형 컨테이너** | 컨테이너는 쓰고 싶고 클러스터는 돌보기 싫어요 | 그 회사의 방식에 묶여요 |
| **관리형 쿠버네티스**(EKS, GKE) | 앱이 여럿이고 배포가 잦고 맡을 사람이 있어요 | 넉 달마다 새 버전이 나와요. 애드온, 권한, 네트워크를 배워야 해요 |
| **직접 세운 쿠버네티스** | 데이터 센터 안에서만 돌려야 해요 | etcd 백업과 인증서 교체까지 우리 일이에요 |

이 책의 돌멩이 서비스는 앱 하나로는 쿠버네티스가 필요 없어요. **배우려고** 써요. 앱이 셋도 안 되는 팀이라면 둘째 줄부터 봐요.

> [!example] 실무에서 만나면
> "apply는 됐는데 안 떠요"는 걸음을 거꾸로 따라가요. `ride`를 내 앱으로 바꿔요. 모두 읽기만 해요.
> ```bash
> # 어디까지 생겼나
> kubectl get deploy,rs,pod -l app=ride
> # Pod를 못 만든 까닭(할당량, 정책)
> kubectl describe rs -l app=ride | tail -5
> kubectl get events --sort-by=.lastTimestamp | tail # 스케줄러와 kubelet의 말
> # 내 권한
> kubectl auth can-i create deployments
> ```
> Deployment는 있는데 Pod가 하나도 없으면 **ReplicaSet의 이벤트**에 까닭이 있어요. admission이 Pod를 거절한 경우예요. Deployment만 보면 아무 말이 없어요.

### 일곱 질문으로 정리하면

| 질문 | 쿠버네티스의 컨트롤 플레인 |
|---|---|
| **왜 필요한가** | 여러 컴퓨터에 앱을 놓고 고장 때 옮기는 일을 사람이 못 해서 |
| **푸는 문제** | 자리 정하기, 개수 지키기, 한 창구에서 권한과 규칙 검사하기 |
| **안에서 하는 일** | 원하는 모습을 etcd에 적고, 컨트롤러들이 지금과 견줘 맞춰요 |
| **없으면 생기는 일** | 서버가 죽은 새벽에 사람이 일어나 다른 서버에 켜요 |
| **쓸 때와 안 쓸 때** | 앱과 배포가 많고 돌볼 사람이 있을 때. 앱 한둘이면 과해요 |
| **대안과 대가** | ECS나 Cloud Run은 쉽지만 옮기기 어렵고 고를 것이 적어요 |
| **고장 나면** | 도는 앱은 두고, 어느 부품이 멈췄는지 이벤트의 이름으로 찾아요 |

### 스스로 확인하기

**핵심 세 문장**

1. API 서버에 적히는 것과 앱이 켜지는 것은 다른 일이에요.
2. 부품은 서로 부르지 않고, 적힌 것을 보고 자기 몫만 해요.
3. 컨트롤 플레인이 멈춰도 앱은 답하지만, 고치고 늘리는 일은 멈춰요.

**직접 풀어 보기**: Deployment를 냈더니 `created`라고 나왔어요. 그런데 `kubectl get pods`는 비어 있고, `kubectl describe deploy`에도 오류가 없어요. 어디를 볼까요? 까닭 두 가지를 적어 보세요. 이어서 [[IF_연습문제#^ex-24|연습문제 24]]. 해설은 [[IF_연습문제_해설#^sol-24|해설 24]].

**면접 질문**: "kubectl apply를 실행하면 Pod가 뜨기까지 무슨 일이 일어납니까?" [[IF_면접_질문#^iv-24|면접 질문 24]]

- 꼬리 질문: 그 과정에서 스케줄러만 멈춰 있다면 무엇이 보입니까?

**다음 장으로**: 컨트롤러는 "지금 모습"을 보고 맞춘대요. 그러면 내가 일부러 지운 Pod도 다시 만들까요?

### 출처

- 부품과 책임: [Kubernetes Components](https://kubernetes.io/docs/concepts/overview/components/), 문을 지나는 순서: [Controlling Access to the Kubernetes API](https://kubernetes.io/docs/concepts/security/controlling-access/)
- 바뀐 것을 지켜보기: [API Concepts, watches](https://kubernetes.io/docs/reference/using-api/api-concepts/#efficient-detection-of-changes), Pod의 안전 규칙: [Pod Security Standards](https://kubernetes.io/docs/concepts/security/pod-security-standards/)
- 실행한 것: `scripts/24-journey`, `scripts/24-gates`, `scripts/24-stop`. **증거의 수준**: 진짜 쿠버네티스 1.35.0(kind)이에요. 관리 노드가 하나라 컨트롤 플레인을 여러 개 둔 경우는 보지 못했어요. 확인한 날 2026-12-25.

---

## 25장. Pod 하나를 지웠더니 왜 다시 생길까? ^if-25

**먼저 알면 좋은 것**: [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-24|24장]]의 쓴 글을 지켜보는 컨트롤러 · 이전 [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-24|24장]] · 다음 [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-26|26장]]

### 먼저 답부터

**Pod의 주인인 ReplicaSet이 "둘이어야 하는데 하나네" 하고 새로 만들어요. 지운 까닭은 묻지 않아요. 지금 수(observed)만 봐요. 정말 없애려면 맨 위의 주인에게 원하는 수(desired)를 바꿔 말해야 해요.**

![[if-25-1_주인을_따라가요.svg]]

- **다시 켜짐**과 **새로 생김**은 달라요. 앞은 kubelet이, 뒤는 ReplicaSet이 해요.
- 새로 생긴 Pod는 이름도 IP도 달라요. 안에 쓴 파일은 없어요.
- 주인 없이 만든 Pod는 지우면 끝이에요.

### 먼저 예상해 보세요

> Pod 하나가 이상해서 라벨 `app=ride`를 `app=mine`으로 바꿨어요. 지우지는 않았어요. 잠시 뒤 `kubectl get pods`에는 몇 개가 보일까요? 원래는 둘이었어요.

### 일어난 일이 아니라 지금 모습을 봐요

컨트롤러는 "Pod가 지워졌다"라는 소식에 "하나 만들기"로 답하지 않아요. 소식은 놓칠 수 있어요. 대신 **지금 몇 개인지** 세어 모자란 만큼 만들어요. 이 고리를 **조정**(reconcile)이라고 해요.

```python src=models/loop.py#loop
def reconcile(world, want):       # 무슨 일이 있었는지는 안 물어요. 지금 수만 봐요
    have = len(world.pods)
    for _ in range(want - have): world.create()
    if have > want:
        for name in sorted(world.pods)[want:]: world.delete(name)
```

소식대로 움직이는 방식과 나란히 200바퀴를 돌려 봤어요. 소식을 열에 하나쯤 잃게 했어요.

![[if-25-3_소식이_아니라_지금을_봐요.svg]]

소식대로 하면 한 번 놓친 뒤로 영영 어긋나요. 지금을 보고 맞추면 다음 바퀴에 돌아와요. 컨트롤러가 꺼졌다 켜져도 밀린 소식이 필요 없는 까닭이에요.

```mermaid
flowchart TD
    A["원하는 수를 읽어요<br/>(spec)"] --> C{"지금 수와<br/>같나요?"}
    B["지금 수를 세요<br/>(status)"] --> C
    C -- "모자라요" --> D["만들어요"]
    C -- "남아요" --> E["지워요"]
    C -- "같아요" --> F["기다려요"]
```

### 주인 이름이 적혀 있어요

Pod에는 자기 주인이 누구인지 적혀 있어요. **소유 참조**(ownerReferences)예요.

```bash src=25-delete.sh#owners
owner() { k get $1 $2 -o jsonpath='{.metadata.ownerReferences[0].name}'; }
p=$(pods | head -1); rs=$(owner pod $p)
say "$p ← $rs ← Deployment $(owner rs $rs)"
say "alone ← $(owner pod alone | grep . || echo '주인 없음')"
```

```text out=scripts/25-delete lines=3-4
ride-5857d9969-5ltp4 ← ride-5857d9969 ← Deployment ride
alone ← 주인 없음
```

Deployment는 Pod를 직접 만들지 않아요. 버전마다 ReplicaSet을 하나 두고, 그 수를 조절해요. 그래서 새 버전으로 바꿀 때 옛 ReplicaSet을 줄이고 새것을 늘릴 수 있어요([[IF-12부_중단을_줄이는_배포와_복구#^if-44|44장]]). 되돌릴 때는 거꾸로 해요.

이제 여섯 가지로 건드려 봤어요.

```text out=scripts/25-delete lines=6-12
한 일                        새 이름의 Pod  재시작 횟수   까닭
컨테이너 안의 프로세스를 끔  0개            …5ltp4가 1번  kubelet이 같은 Pod에서 다시 켜요
Pod를 지움                   1개            …p6nvq가 0번  ReplicaSet이 모자란 수를 채워요
주인 없는 Pod를 지움         0개            -             채워 줄 주인이 없어요
Pod의 라벨을 바꿈            1개            -             하나를 더 만들어요 (옛것도 1개 살아요)
ReplicaSet을 지움            2개            -             Deployment가 다시 만들어요
Deployment만 지움 (orphan)   0개            -             아래 것 2개는 남아요
```

라벨을 바꾼 줄이 예상 문제의 답이에요. ReplicaSet은 **라벨로** 자기 Pod를 세요. 하나가 명단에서 빠지니 하나를 더 만들었어요. 모두 셋이 보여요. 이것을 일부러 써요. 이상한 Pod를 지우지 않고 **서비스에서 떼어 놓고** 들여다볼 수 있어요.

**정확히 말하면** 주인을 지우면 아래 것도 지워지는 것이 기본이에요. 가비지 컬렉터가 주인 없는 것을 찾아 지워요. `--cascade=orphan`을 주면 아래 것을 남기고 주인만 지워요.

### 다시 켜진 것과 새로 생긴 것은 남는 것이 달라요

![[if-25-2_다시_켜짐과_새로_생김.svg]]

```text out=scripts/25-keeps lines=1-4
때                       Pod의 이름  IP            컨테이너 안에 쓴 파일  emptyDir에 쓴 파일
처음                     …rwg94      10.244.2.119  있음                   있음
컨테이너가 다시 켜진 뒤  …rwg94      10.244.2.119  사라짐                 있음
Pod가 새로 생긴 뒤       …7h4gh      10.244.1.101  사라짐                 사라짐
```

| 보이는 것 | 일어난 일 | 볼 곳 |
|---|---|---|
| `RESTARTS`가 올라요. 이름은 그대로 | 컨테이너가 죽어 kubelet이 다시 켰어요 | `kubectl logs --previous`, 종료 코드 |
| 이름이 바뀌고 `AGE`가 짧아요 | Pod가 지워져 새로 생겼어요 | ReplicaSet과 노드의 이벤트. 옛 로그는 **이미 없어요** |
| 노드 이름도 바뀌었어요 | 노드가 꺼졌거나 쫓겨났어요 | `kubectl get events`, 노드의 상태 |

Pod는 다른 노드로 **옮겨 가지 않아요.** 죽고, 다른 노드에 새것이 생겨요. 그래서 로그와 파일을 Pod 안에 두면 안 돼요([[IF-13부_사용자가_겪는_문제를_관찰한다#^if-49|49장]], [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-30|30장]]).

### 일부러 깨 봐요: 지웠는데 `Terminating`에서 멈춰요

지우라고 했는데 며칠째 남아 있는 자원이 있어요. **finalizer**가 붙어 있어서예요. "이것을 지우기 전에 할 일이 있다"는 표시예요. 할 일을 맡은 컨트롤러가 표시를 떼야 지워져요.

```bash src=25-keeps.sh#stuck
k create configmap held > /dev/null
k patch configmap held --type=merge \
  -p '{"metadata":{"finalizers":["lab.example/wait"]}}' > /dev/null
k delete configmap held --timeout=4s 2>&1 | tail -1
```

```text out=scripts/25-keeps lines=7-9
error: timed out waiting for the condition on configmaps/held
남아 있나: held, 지우기 시작한 때 2026-12-25T01:29:12Z, 기다리는 일 lab.example/wait
기다리는 일을 없앤 뒤: 0개
```

지우기 시작한 때는 적혔는데 자원은 남아 있어요. 표시를 뗄 이가 없어서요. 클라우드의 로드 밸런서를 함께 지워야 하는 Service나 Ingress에서 자주 만나요. 컨트롤러를 먼저 지워 버리면 이렇게 돼요.

**고친 뒤**: 표시를 맡은 컨트롤러를 되살려 할 일을 끝내게 해요. 실습에서는 맡은 이가 없으니 표시를 손으로 뗐어요.

**그래도 남는 위험**: 운영에서 표시를 손으로 떼면 자원은 사라지지만 **할 일은 안 끝나요.** 클라우드에 로드 밸런서나 디스크가 남아 요금이 나가요. 떼기 전에 무엇을 지우려던 표시인지 이름을 보고, 진짜 자원이 남았는지 확인해요.

### 이름공간이 안 지워지면 답 없는 API부터 봐요

이름공간을 지우려면 그 안의 자원을 **종류마다** 세야 해요. metrics-server처럼 API를 보태는 앱이 답을 못 하면 다 셀 수 없어 멈춰요.

![[if-25-4_하나라도_답이_없으면.svg]]

답 없는 API를 하나 등록하고 이름공간을 지워 봤어요.

```bash src=25-stuck.sh#look
kubectl delete namespace old --timeout=8s 2>&1 | tail -1
bad='.status.conditions[?(@.status=="True")]'
kubectl get namespace old -o jsonpath="{$bad.type}: {$bad.message}{'\n'}" |
  fold -sw 78
kubectl get apiservice | grep -E 'NAME|False' | tr -s ' '
```

```text out=scripts/25-stuck
error: timed out waiting for the condition on namespaces/old
NamespaceDeletionDiscoveryFailure: Discovery failed for some groups, 1 
failing: unable to retrieve the complete list of server APIs: 
nobody.lab.example/v1: stale GroupVersion discovery: nobody.lab.example/v1
NAME SERVICE AVAILABLE AGE
v1.nobody.lab.example stuck-11375/nobody False (ServiceNotFound) 9s
답 없는 등록을 지우자 2초 안에 이름공간도 사라졌어요
```

이름공간 안은 깨끗했는데도 멈췄어요. 까닭은 **바깥**에 있어요. 그 앱을 되살리거나, 안 쓰는 앱이면 등록을 지워요.

이 책의 실습을 다시 돌릴 때도 만났어요. metrics-server가 `Running`이라 괜찮아 보였는데 `kubectl get apiservice`에는 `False`가 있었어요.

### 무엇을 고를까요

없애거나 다시 켜고 싶을 때 하는 일이에요.

| 하고 싶은 것 | 할 일 | 하지 말 것 |
|---|---|---|
| 앱을 잠깐 멈춰요 | `kubectl scale deploy ride --replicas=0`, HPA가 있으면 그것부터 | Pod를 하나씩 지우기 |
| 모두 새로 켜요 | `kubectl rollout restart deploy ride`. 하나씩 바꿔요 | 한꺼번에 지우기. 그동안 받을 Pod가 없어요 |
| 하나만 떼어 조사해요 | 그 Pod의 라벨을 바꿔요 | 지우기. 증거가 사라져요 |
| 앱을 없애요 | Git에서 지워요. Argo CD가 있으면 손으로 지운 것은 돌아와요([[IF-11부_GitOps와_Argo_CD#^if-42\|42장]]) | Pod나 ReplicaSet만 지우기 |

> [!example] 실무에서 만나면
> "Pod를 지워도 계속 생겨요"는 주인을 끝까지 따라가요.
> ```bash
> kubectl get pod POD \
>   -o jsonpath='{range .metadata.ownerReferences[*]}{.kind}/{.name}{"\n"}{end}'
> kubectl get pod POD -o jsonpath='{.metadata.finalizers} {.metadata.deletionTimestamp}'
> kubectl rollout history deploy/ride  # 버전마다 ReplicaSet 하나
> ```
> 주인이 `Job`이면 Job을, `Node`면 노드의 파일로 켜는 **정적 Pod**라 그 노드의 `/etc/kubernetes/manifests`를 봐요.

### 일곱 질문으로 정리하면

| 질문 | 조정 고리와 소유 관계 |
|---|---|
| **왜 필요한가** | 고장은 언제든 나고, 사람이 하나하나 되살릴 수 없어서 |
| **푸는 문제** | 정한 수를 유지하기, 버전을 나란히 두고 바꾸기, 딸린 것을 함께 지우기 |
| **안에서 하는 일** | 라벨로 자기 것을 세고, 원하는 수와 견줘 만들거나 지워요 |
| **없으면 생기는 일** | Pod 하나가 죽으면 그대로 하나가 모자라요 |
| **쓸 때와 안 쓸 때** | 앱은 늘 Deployment로. 주인 없는 Pod는 잠깐의 조사에만 써요 |
| **대안과 대가** | systemd의 재시작은 한 컴퓨터 안에서만 살려요([[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-03\|03장]]) |
| **고장 나면** | 주인을 따라가고, 지워지지 않으면 finalizer를 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. 컨트롤러는 일어난 일이 아니라 지금 수를 보고 맞춰요.
2. 이름이 같으면 다시 켜진 것, 다르면 새로 생긴 것이에요.
3. 없애고 싶으면 Pod가 아니라 맨 위 주인을 바꿔요.

**직접 풀어 보기**: 팀원이 `app=ride`라는 라벨을 가진 Pod를 손으로 하나 만들었어요. 이미 `app=ride` 둘을 지키는 ReplicaSet이 있어요. 새 Pod는 어떻게 될까요? 까닭도 적어 보세요. 이어서 [[IF_연습문제#^ex-25|연습문제 25]]. 해설은 [[IF_연습문제_해설#^sol-25|해설 25]].

**면접 질문**: "컨테이너 재시작과 Pod 재생성은 어떻게 다릅니까?" [[IF_면접_질문#^iv-25|면접 질문 25]]

- 꼬리 질문: 재시작 횟수는 0인데 로그가 사라졌다면 무엇을 의심하시겠습니까?

**다음 장으로**: 계속 켜 두는 일은 알겠어요. 그런데 매분 한 번 하고 **끝나는** 일도 이렇게 맡기면 될까요?

### 출처

- 조정 고리: [Controllers](https://kubernetes.io/docs/concepts/architecture/controller/), 주인과 함께 지우기: [Garbage Collection](https://kubernetes.io/docs/concepts/architecture/garbage-collection/)
- 다시 켜기와 Pod의 수명: [Pod Lifecycle](https://kubernetes.io/docs/concepts/workloads/pods/pod-lifecycle/), 버전마다 ReplicaSet: [Deployments](https://kubernetes.io/docs/concepts/workloads/controllers/deployment/), 표시가 붙은 자원: [Finalizers](https://kubernetes.io/docs/concepts/overview/working-with-objects/finalizers/), API를 보태는 앱: [Kubernetes API Aggregation Layer](https://kubernetes.io/docs/concepts/extend-kubernetes/api-extension/apiserver-aggregation/)
- 실행한 것: `models/loop`, `scripts/25-delete`, `scripts/25-keeps`, `scripts/25-stuck`. **증거의 수준**: 조정 고리의 비교는 흉내 낸 모델이고, 나머지는 진짜 쿠버네티스 1.35.0(kind)이에요. 확인한 날 2026-12-25.

---

## 26장. 매분 실행하는 작업을 Deployment로 만들까? ^if-26

**먼저 알면 좋은 것**: [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-25|25장]]의 원하는 수를 맞추기 · 이전 [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-25|25장]] · 다음 [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-27|27장]]

### 먼저 답부터

**끝나는 일은 Job, 정해진 때마다 하는 일은 CronJob이에요. Deployment는 끝나는 것을 고장으로 보고 계속 다시 켜요. 그리고 Job은 "꼭 한 번"을 지켜 주지 않아요. 두 번 돌아도 괜찮게 만드는 것은 작업의 몫이에요.**

![[if-26-1_끝이_있나_자리가_있나.svg]]

- 고르는 질문은 둘이에요. **끝이 있나요? 저마다 이름이나 자리가 있어야 하나요?**
- CronJob은 앞의 것이 안 끝나도 새로 시작해요. **기본이 겹침 허용**이에요.
- 실패한 작업은 다시 돌아요. 이미 한 일까지 다시 해요.

### 먼저 예상해 보세요

> 이용자에게 200점을 주는 작업이 있어요. DB에 더하고 커밋한 **바로 뒤에** 죽었어요. 쿠버네티스가 다시 돌려 세 번째에 성공했어요. 1,000점이던 이용자는 몇 점일까요?

### 같은 컨테이너도 종류마다 다르게 다뤄요

같은 이미지를 네 종류로 켰어요.

```text out=scripts/26-kinds lines=1-5
종류         Pod의 이름                                 노드마다  하나를 지우면
Deployment   web-bdfd496b-79rn7, web-bdfd496b-qkr6w, …  2+1       다른 이름
StatefulSet  db-0, db-1, …                              2+1       같은 이름 db-1
DaemonSet    agent-7slgx, agent-clvxf                   1+1       다른 이름
Job          once-5g2js                                 1         끝났으니 0개
```

| 종류 | 지켜 주는 것 | 돌멩이 서비스에서 |
|---|---|---|
| **Deployment** | 개수. 서로 똑같아 누가 죽어도 상관없어요 | 대여 API, 보상을 처리하는 앱 |
| **StatefulSet** | 이름, 순서, 저마다의 디스크. `db-1`이 죽으면 `db-1`이 돌아와요 | 클러스터 안에 DB를 둔다면 |
| **DaemonSet** | 노드마다 하나. 노드가 늘면 저절로 늘어요 | 로그 모으는 프로그램 |
| **Job** | 성공할 때까지. 끝나면 다시 안 켜요 | DB 표 바꾸기([[IF-12부_중단을_줄이는_배포와_복구#^if-46\|46장]]) |
| **CronJob** | 때가 되면 Job을 하나 만들어요 | 밤마다 정산 견주기 |

실험의 DaemonSet은 노드가 셋인데 둘만 떴어요. 관리 노드에는 "보통 앱은 오지 마세요"라는 표시가 있어서예요([[IF-9부_용량_오토스케일링과_EKS#^if-34|34장]]).

**정확히 말하면** StatefulSet이 DB의 복제나 자동 전환을 해 주지는 않아요. 이름과 디스크를 지켜 줄 뿐이에요. 원본이 죽었을 때 대기를 올리는 일은 DB나 오퍼레이터가 해요([[IF-8부_트래픽_설정_데이터와_상태_검사#^if-30|30장]]).

### 매분 하는 일이 100초 걸리면 규칙이 필요해요

`sleep 60`을 도는 Deployment로 만들면 무엇이 나쁠까요? 정각에 맞지 않고, 배포할 때마다 처음부터 세고, 지난번이 성공했는지 기록이 없어요. CronJob은 때마다 Job을 남겨요.

대신 겹칠 때의 규칙을 정해야 해요. 매분 시작하고 100초가 걸리는 작업으로 4분을 봤어요.

```yaml src=26-cron.sh#cron
apiVersion: batch/v1
kind: CronJob
metadata: { name: ${p,,} }
spec:
  schedule: "* * * * *"             # 매분
  concurrencyPolicy: $p             # Allow, Forbid, Replace를 하나씩
  jobTemplate:
    spec:
      template:
        spec:
          restartPolicy: Never
          terminationGracePeriodSeconds: 1
          containers:
            - { name: a, image: busybox:1.37, command: [sleep, "100"] }
```

```text out=scripts/26-cron lines=1-4
겹치면   4분 동안 만든 Job  함께 돈 최대  마친 것  남은 이벤트
Allow    4개                2개           3개      SuccessfulCreate
Forbid   3개                1개           2개      JobAlreadyActive SuccessfulCreate
Replace  4개                2개           0개      SuccessfulCreate SuccessfulDelete
```

![[if-26-2_겹칠_때의_규칙_셋.svg]]

- `Allow`(기본값)는 겹쳐요. 작업이 점점 느려지면 **끝없이 쌓여요.** DB 연결도 함께 늘어요.
- `Forbid`는 건너뛰어요. 돈이나 정산에는 대개 이것이에요.
- `Replace`는 앞의 것을 죽여요. 100초짜리는 **영영 못 끝내요.** 최신 것만 중요하고 금방 끝날 때만 써요. 죽는 동안에는 잠깐 **둘이 함께** 돌았어요. 겹침을 막는 규칙이 아니에요.

놓친 때도 규칙이 있어요. 컨트롤러가 멈췄다 돌아오면 밀린 것 가운데 하나만 돌려요. 그런데 놓친 수가 **100번을 넘으면** 시작하지 않고 오류를 남겨요. 매분 하는 작업이면 한 시간 40분이에요. `startingDeadlineSeconds`를 적으면 그 시간 안의 것만 세요.

| 칸 | 기본값 | 모르면 겪는 일 |
|---|---|---|
| `concurrencyPolicy` | `Allow` | 느린 날 작업이 겹쳐요 |
| `timeZone` | 컨트롤 플레인의 시각(대개 UTC) | "새벽 3시"가 한국의 낮 12시에 돌아요. `Asia/Seoul`을 적어요 |
| `backoffLimit` | 6 | 영영 실패할 작업을 여섯 번 더 해요 |
| `activeDeadlineSeconds` | 없음 | 멈춘 작업이 며칠째 돌아요 |
| `successfulJobsHistoryLimit` | 3 | 어제의 로그가 없어요. 로그는 따로 모아요 |

### 작업은 두 번 돌 수 있어요

작업이 커밋한 뒤 죽게 만들었어요. Job은 실패로 보고 새 Pod로 다시 해요. 한 이용자에게는 그냥 더하고, 다른 이용자에게는 **지급 번호를 먼저** 적었어요.

```bash src=26-twice.sh#plain
plain="update wallet set points = points + 200 where who = 'U1'"
```

```bash src=26-twice.sh#once
once="with new as (
        insert into ledger values ('E1', 200)      -- 지급 번호를 먼저 적어요
        on conflict do nothing returning points)  -- 이미 있으면 아무것도 안 나와요
      update wallet set points = wallet.points + new.points
      from new where who = 'U2'"
```

```text out=scripts/26-twice lines=1-3
작업                   시작한 Pod  실패한 Pod  남은 점수
그냥 더하기            3           2           1600
지급 번호를 먼저 적기  3           2           1200
```

![[if-26-3_다시_돌면_또_더해요.svg]]

그냥 더하면 1,600점이에요. 예상 문제의 답이에요. 번호를 먼저 적으면 두 번째부터 그 번호가 이미 있어서 더할 것이 없어요. 몇 번을 돌아도 1,200점이에요. 이런 성질을 **멱등**이라고 해요. 번호 적기와 더하기가 **한 문장, 한 트랜잭션**이라 둘 중 하나만 되는 일도 없어요.

이것은 실패할 때만의 이야기가 아니에요. 공식 문서가 "정해진 때에 Job이 **두 개 생기거나 하나도 안 생길 수 있다**"고 적어요. 그러니 작업은 다시 돌아도 괜찮아야 해요.

### 일부러 깨 봐요: 끝나는 일을 Deployment로 돌려요

`busybox`에게 날짜만 찍고 끝나라고 했어요. Deployment로요.

```text out=scripts/26-kinds lines=8
상태 Completed, 다시 켜짐 3번, 종료 코드 0 (Completed)
```

종료 코드는 0, 성공이에요. 그런데도 계속 다시 켜고, 기다리는 시간은 두 배씩 늘어요. Deployment에게는 **끝난 것 자체가** 고장이에요.

```mermaid
flowchart TD
    A["작업이 끝나요 (종료 코드 0)"] --> B{"종류는?"}
    B -- "Deployment" --> C["다시 켜요<br/>기다리는 시간이 두 배씩"]
    C --> A
    B -- "Job" --> D["성공으로 적고 끝"]
    A2["작업이 실패해요 (0이 아님)"] --> E{"종류는?"}
    E -- "Job" --> F["새로 켜요<br/>backoffLimit번까지"]
    F -- "다 썼어요" --> G["실패로 적고 끝<br/>알림이 없으면 아무도 몰라요"]
```

**고친 뒤**: Job으로 옮기고 `backoffLimit`과 `activeDeadlineSeconds`를 적어요. 다시 해도 소용없는 실패(틀린 입력)는 `podFailurePolicy`로 종료 코드를 보고 바로 끝내요.

**그래도 남는 위험**: CronJob이 **조용히 안 도는 것**은 아무도 안 알려 줘요. 실패한 것이 아니라 시작도 안 했으니까요. "마지막으로 성공한 지 몇 시간"을 재고 알려요([[IF-13부_사용자가_겪는_문제를_관찰한다#^if-50|50장]]).

### 무엇을 고를까요

| 정기 작업을 두는 곳 | 맞는 때 | 대가 |
|---|---|---|
| **CronJob** | 짧고, 놓치면 다음에 해도 되는 일 | 때를 꼭 지키지는 않아요. 겹침과 두 번을 작업이 견뎌야 해요 |
| 앱 안의 `@Scheduled` | 앱 하나만 돌 때 | Pod가 셋이면 **세 번** 돌아요. DB로 자물쇠를 걸어야 해요 |
| 외부 예약 서비스(EventBridge 등) | 클러스터와 상관없이 돌아야 해요 | 하나를 더 관리해요 |
| 작업 흐름 도구(Airflow, Argo Workflows) | 앞뒤가 있는 여러 단계, 지난 날짜 다시 돌리기 | 배울 것과 돌볼 것이 많아요 |

> [!example] 실무에서 만나면
> "어젯밤 정산이 안 됐어요"는 때, 시작, 결과를 차례로 봐요. `settle`을 바꿔요.
> ```bash
> kubectl get cronjob settle \
>   -o jsonpath='{.status}{"\n"}멈춰 뒀나: {.spec.suspend}{"\n"}'
> kubectl get jobs --sort-by=.metadata.creationTimestamp | tail -5
> # MissSchedule, JobAlreadyActive
> kubectl get events --field-selector involvedObject.name=settle
> # 손으로 한 번. 두 번 돌아도 되나 먼저
> kubectl create job settle-manual --from=cronjob/settle
> ```

### 일곱 질문으로 정리하면

| 질문 | Job과 CronJob |
|---|---|
| **왜 필요한가** | 끝나는 일을 끝난 것으로 알아 줄 이가 필요해서 |
| **푸는 문제** | 실패하면 다시 하기, 때 맞춰 시작하기, 성공과 실패를 기록하기 |
| **안에서 하는 일** | 성공한 Pod의 수를 세고, 모자라면 새 Pod를 만들어요. CronJob은 때마다 Job을 만들어요 |
| **없으면 생기는 일** | 어느 서버의 crontab에 있는지 아무도 모르고, 그 서버가 죽으면 안 돌아요 |
| **쓸 때와 안 쓸 때** | 분 단위의 끝나는 일에. 1초마다 하는 일이나 바로 해야 하는 일은 메시지 큐로 |
| **대안과 대가** | 앱 안의 예약은 간단하지만 Pod 수만큼 돌아요 |
| **고장 나면** | 시작했는지, 겹쳤는지, 두 번 했는지를 차례로 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. 끝이 있으면 Job, 이름과 디스크가 저마다면 StatefulSet, 나머지는 Deployment예요.
2. CronJob의 기본은 겹침 허용이에요. 정산에는 `Forbid`를 적어요.
3. 작업은 두 번 돌 수 있으니 번호를 먼저 적어 결과를 하나로 만들어요.

**직접 풀어 보기**: 밤 정산이 `Forbid`이고 매일 03:00에 시작해 보통 20분이에요. 어느 날 DB가 느려 25시간이 걸렸어요. 다음 날 03:00의 정산은 어떻게 될까요? 무엇을 적어 두면 나을까요? 이어서 [[IF_연습문제#^ex-26|연습문제 26]]. 해설은 [[IF_연습문제_해설#^sol-26|해설 26]].

**면접 질문**: "쿠버네티스에서 정산 배치를 돌린다면 무엇을 주의하시겠습니까?" [[IF_면접_질문#^iv-26|면접 질문 26]]

- 꼬리 질문: 스프링의 `@Scheduled`를 Pod 세 개에서 쓰면 어떻게 됩니까?

**다음 장으로**: 종류를 잘 골랐는데도 Pod가 안 켜져요. `Pending`, `CrashLoopBackOff`, `OOMKilled`. 이름마다 볼 곳이 달라요.

### 출처

- 고르기: [Workload Management](https://kubernetes.io/docs/concepts/workloads/controllers/), 두 번 시작될 수 있음과 다시 하기: [Jobs](https://kubernetes.io/docs/concepts/workloads/controllers/job/)
- 겹침, 놓친 때 100번, 시간대: [CronJob](https://kubernetes.io/docs/concepts/workloads/controllers/cron-jobs/), 이름과 디스크: [StatefulSets](https://kubernetes.io/docs/concepts/workloads/controllers/statefulset/)
- 실행한 것: `scripts/26-kinds`, `scripts/26-cron`, `scripts/26-twice`. **증거의 수준**: 진짜 쿠버네티스 1.35.0(kind)과 PostgreSQL 17이에요. 놓친 때가 100번을 넘는 경우는 문서로만 확인했어요. 확인한 날 2026-12-25.

---

## 27장. Pod가 계속 Pending이거나 재시작하면 어디를 볼까? ^if-27

**먼저 알면 좋은 것**: [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-03|03장]]의 종료 코드와 OOM, [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-24|24장]]의 자리 정하기와 켜기 · 이전 [[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-26|26장]] · 다음 [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-28|28장]]

### 먼저 답부터

**Pod는 자리, 이미지, 설정, 실행, 준비의 다섯 걸음을 차례로 지나요. 상태의 이름이 멈춘 걸음을 알려 줘요. 앞의 세 걸음은 이벤트를, 뒤의 두 걸음은 로그와 종료 코드와 검사 주소를 봐요.**

![[if-27-1_어느_걸음에서_멈췄나.svg]]

- `Pending`이면 앱의 로그가 없어요. **아직 안 켜졌으니까요.**
- `CrashLoopBackOff`는 까닭이 아니에요. "또 죽어서 기다리는 중"이라는 뜻이에요.
- `Running`이어도 `0/1`이면 요청을 못 받아요.

### 먼저 예상해 보세요

> 앱이 켜지는 데 20초가 걸려요. 생존 검사를 3초마다, 세 번 실패하면 다시 켜도록 적었어요. 앱의 코드에는 아무 문제가 없어요. 1분 뒤 이 Pod는 어떤 상태일까요?

### 상태의 이름이 볼 곳을 알려 줘요

Pod 아홉을 저마다 다르게 망가뜨리고 55초 뒤에 봤어요.

```text out=scripts/27-zoo lines=3-12
NAME        READY  STATUS                      RESTARTS
a-image     0/1    ErrImagePull                0
b-config    0/1    CreateContainerConfigError  0
c-cpu       0/1    Pending                     0
d-label     0/1    Pending                     0
e-volume    0/1    Pending                     0
f-crash     0/1    Error                       3
g-memory    0/1    OOMKilled                   3
h-liveness  1/1    Running                     4
i-ready     0/1    Running                     0
```

까닭이 적힌 자리는 이렇게 갈려요.

```text out=scripts/27-zoo lines=15-24
Pod         어디서       적힌 말
a-image     이벤트       Failed to pull image "lab/ride-api:no-such-tag"
b-config    이벤트       configmap "ride-options" not found
c-cpu       이벤트       Insufficient cpu
d-label     이벤트       didn't match Pod's node affinity/selector
e-volume    이벤트       persistentvolumeclaim "nothing" not found
f-crash     로그         DB_URL is required (종료 코드 1)
g-memory    마지막 종료  OOMKilled 137
h-liveness  이벤트       Liveness probe failed connection refused
i-ready     이벤트       Readiness probe failed statuscode: 404
```

`c-cpu`, `d-label`, `e-volume`은 화면에서 똑같이 `Pending`이에요. 까닭은 셋 다 달라요. `FailedScheduling` 이벤트를 안 보면 못 갈라요.

```mermaid
flowchart LR
    B{"STATUS는?"}
    B -- "Pending" --> C["describe의 이벤트<br/>자리, 디스크"]
    B -- "ErrImagePull" --> D["이벤트의 끝줄<br/>이름, 권한, 네트워크"]
    B -- "Create…ConfigError" --> E["이벤트<br/>없는 ConfigMap, Secret"]
    B -- "Error, CrashLoop" --> F["logs와 종료 코드"]
    B -- "Running 0/1" --> G["준비 검사의 주소와 답"]
```

### 앞의 세 걸음은 이벤트에 답이 있어요

| 이벤트의 말 | 뜻 | 고치는 법 |
|---|---|---|
| `Insufficient cpu` | **요청한** CPU가 남은 자리보다 커요. 노드가 한가해도 그래요 | 요청을 줄이거나 노드를 늘려요([[IF-9부_용량_오토스케일링과_EKS#^if-34\|34장]]) |
| `didn't match … node affinity/selector` | 조건에 맞는 노드가 없어요 | 라벨의 철자와 노드를 견줘요 |
| `persistentvolumeclaim … not found` | 디스크 신청이 없거나 이름이 달라요 | 같은 네임스페이스에 있는지 봐요([[IF-8부_트래픽_설정_데이터와_상태_검사#^if-30\|30장]]) |
| `Failed to pull image` … `not found` | 태그가 없어요 | CI가 정말 올렸는지, 주소의 철자 |
| 같은 줄의 끝이 `denied`, `401` | 권한이 없어요 | 이미지 비밀, 노드의 역할 |
| 같은 줄의 끝이 `timeout`, `refused` | 저장소에 못 닿아요 | NAT, 방화벽, 프록시([[IF-5부_AWS_네트워크와_클라우드_자원#^if-17\|17장]]) |
| `configmap … not found` | 설정이 아직 없어요 | 만들면 저절로 켜져요 |

이미지 오류는 **끝줄**이 중요해요. 같은 `ErrImagePull`인데 이름이 틀린 것과 네트워크가 막힌 것은 고칠 사람이 달라요.

### 뒤의 걸음은 종료 코드부터 봐요

```bash
kubectl logs POD --previous  # 다시 켜진 뒤라면 앞의 것을 봐요
kubectl get pod POD -o jsonpath='{.status.containerStatuses[0].lastState.terminated}'
```

| 종료 코드 | 뜻 | 흔한 까닭 |
|---|---|---|
| 0 | 스스로 끝났어요 | 끝나는 일을 Deployment로 돌렸어요([[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-26\|26장]]) |
| 1 | 앱이 오류로 끝났어요 | 빠진 설정, DB에 못 붙음. **로그의 마지막 줄** |
| 137 | 강제로 죽었어요 | `OOMKilled`면 메모리 한도, 아니면 종료 시간 초과([[IF-4부_Docker와_실행_환경#^if-12\|12장]]) |
| 143 | 끄라는 신호를 받고 끝났어요 | 배포, 생존 검사 실패, 노드 비우기 |
| 126, 127 | 실행할 파일을 못 돌리거나 못 찾았어요 | 명령의 철자, CPU 종류가 다른 이미지([[IF-4부_Docker와_실행_환경#^if-13\|13장]]) |

`f-crash`의 까닭은 로그 한 줄에 다 있었어요. `DB_URL is required`. 앱이 **켜지면서 확인하고 까닭을 말하고 죽게** 만들어 두면([[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-10|10장]]) 이 표를 볼 일이 줄어요.

![[if-27-2_기다리는_시간이_두_배씩.svg]]

죽을 때마다 기다리는 시간이 두 배가 돼요. 10초에서 시작해 5분에서 멈춰요. 10분 동안 잘 돌면 처음으로 돌아가요. 설정을 고쳤는데도 안 켜지면 아직 **기다리는 중**일 수 있어요. 새 Pod로 바꾸면 바로 켜요.

**정확히 말하면** `--previous`는 늘 되지 않아요. kubelet은 죽은 컨테이너를 하나만 남겨 둬요. 기다리는 중에는 방금 죽은 것이 "지금 것"이라 `kubectl logs POD`로 봐요. 실험에서도 이 순간의 `--previous`는 로그를 못 찾았어요.

### 일부러 깨 봐요: 검사가 앱을 죽여요

`h-liveness`는 앱에 문제가 없어요. 켜지는 데 20초가 걸릴 뿐이에요. 생존 검사는 9초쯤에 "죽었네" 하고 다시 켜요. 다시 20초가 필요해요. 영영 못 켜져요.

```bash src=27-slow.sh#probes
live='
      livenessProbe:                               # 3초마다, 세 번 틀리면 다시 켜요
        httpGet: { path: /livez, port: 8080 }
        periodSeconds: 3
        failureThreshold: 3'
start='
      startupProbe:                                # 60초까지는 기다려 줘요
        httpGet: { path: /livez, port: 8080 }
        periodSeconds: 3
        failureThreshold: 20'
```

```text out=scripts/27-slow lines=1-5
지난 시간  생존 검사만               시작 검사도 함께
15초       1번 다시 켜짐, 요청 받음  0번 다시 켜짐, 아직
30초       2번 다시 켜짐, 아직       0번 다시 켜짐, 요청 받음
45초       3번 다시 켜짐, 요청 받음  0번 다시 켜짐, 요청 받음
60초       4번 다시 켜짐, 아직       0번 다시 켜짐, 요청 받음
```

![[if-27-3_시작_검사가_시간을_벌어요.svg]]

예상 문제의 답은 "계속 다시 켜지는 중"이에요. 화면에는 잠깐씩 `1/1 Running`으로도 보여요. 준비 검사가 없으면 **켜지자마자 준비된 것으로** 치거든요. 그 순간 들어온 요청은 거절당해요.

**고친 뒤**: 시작 검사를 함께 두면 그것이 끝날 때까지 생존 검사를 미뤄요. 다시 켜지는 횟수가 0이에요.

**그래도 남는 위험**: 시작 검사에 준 시간(3초 × 20번 = 60초)보다 더 걸리는 날이 있어요. 배포한 노드가 바쁘거나 CPU 한도가 낮으면 자바는 몇 배 느려져요. [[IF-4부_Docker와_실행_환경#^if-12|12장]]에서 5초가 41초가 된 것처럼요. 가장 느린 환경에서 재고 정해요. 세 검사는 [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-31|31장]]에서 하나씩 뜯어요.

### 무엇을 고를까요

다시 켜지는 앱을 만났을 때의 첫 행동이에요.

| 할 일 | 맞는 때 | 조심할 것 |
|---|---|---|
| **되돌리기** | 방금 배포했고 그 전에는 됐어요 | 증거(로그, 이벤트)를 먼저 떠 둬요 |
| 한도 늘리기 | `OOMKilled`이고 급해요 | 새는 메모리라면 늦출 뿐이에요([[IF-9부_용량_오토스케일링과_EKS#^if-32\|32장]]) |
| 검사 느슨하게 하기 | 검사가 앱을 죽이고 있어요 | 정말 고장 난 앱도 늦게 살려요 |
| 안에 들어가 보기 | 켜져 있기는 해요 | 배포판 없는 이미지에는 셸이 없어요. `kubectl debug`로 도구를 붙여요 |

> [!example] 실무에서 만나면
> 이 네 줄이면 대부분 갈려요. `POD`를 바꿔요. 이벤트는 **한 시간쯤** 뒤에 사라지니 먼저 떠요.
> ```bash
> kubectl get pod POD -o wide
> kubectl describe pod POD | sed -n '/State:/,/Restart/p;/Events:/,$p'
> kubectl logs POD --all-containers --tail=50; kubectl logs POD --previous --tail=50
> # 셸이 없는 이미지에
> kubectl debug -it POD --image=busybox:1.37 --target=app
> ```

### 일곱 질문으로 정리하면

| 질문 | Pod의 상태와 이벤트 |
|---|---|
| **왜 필요한가** | "안 켜져요"의 까닭이 여러 걸음, 여러 부품에 흩어져 있어서 |
| **푸는 문제** | 멈춘 걸음을 찾아 고칠 사람과 볼 곳을 좁히기 |
| **안에서 하는 일** | 부품마다 한 일을 이벤트로 남기고, kubelet이 종료 코드와 재시작 횟수를 적어요 |
| **없으면 생기는 일** | 모두가 앱의 코드부터 뒤져요 |
| **쓸 때와 안 쓸 때** | 켜지지 않거나 다시 켜질 때. 켜진 뒤 느린 것은 지표와 추적으로([[IF-13부_사용자가_겪는_문제를_관찰한다#^if-48\|48장]]) |
| **대안과 대가** | 모니터링 도구가 이벤트를 모아 주면 오래 볼 수 있지만 저장 요금이 들어요 |
| **고장 나면** | 상태의 이름, 이벤트, 종료 코드, 로그의 차례로 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. 상태의 이름이 멈춘 걸음을 알려 주고, 걸음이 볼 곳을 정해요.
2. `CrashLoopBackOff`는 기다리는 중이라는 말이고 까닭은 종료 코드와 로그에 있어요.
3. 느리게 켜지는 앱에 생존 검사만 두면 검사가 앱을 죽여요.

**직접 풀어 보기**: 배포한 뒤 Pod 셋 가운데 하나만 `Pending`이고 둘은 잘 돌아요. 코드도 설정도 같아요. 무엇을 의심하고 어느 명령으로 확인하겠어요? 이어서 [[IF_연습문제#^ex-27|연습문제 27]]. 해설은 [[IF_연습문제_해설#^sol-27|해설 27]].

**면접 질문**: "운영 중인 Pod가 CrashLoopBackOff입니다. 어떤 순서로 확인하시겠습니까?" [[IF_면접_질문#^iv-27|면접 질문 27]]

- 꼬리 질문: 종료 코드가 137인데 OOMKilled가 아니라면 무엇을 보시겠습니까?

**다음 장으로**: 이제 Pod는 켜졌어요. 그런데 Pod는 지워질 때마다 IP가 바뀌어요. 이용자는 어떻게 늘 같은 곳으로 찾아올까요?

### 출처

- 상태와 다시 켜기, 기다리는 시간: [Pod Lifecycle](https://kubernetes.io/docs/concepts/workloads/pods/pod-lifecycle/), 볼 곳: [Debug Pods](https://kubernetes.io/docs/tasks/debug/debug-application/debug-pods/), [Debug Running Pods](https://kubernetes.io/docs/tasks/debug/debug-application/debug-running-pod/)
- 이미지 받기: [Images](https://kubernetes.io/docs/concepts/containers/images/), 검사 셋: [Probes](https://kubernetes.io/docs/concepts/workloads/pods/probes/)
- 실행한 것: `scripts/27-zoo`, `scripts/27-slow`. **증거의 수준**: 진짜 쿠버네티스 1.35.0(kind)이에요. 실습 환경의 노드는 바깥 저장소에 못 닿아서, 이미지 오류의 끝줄 가운데 직접 본 것은 `refused`뿐이에요. 저장소를 세워 `not found`를 보는 실험은 [[IF-10부_CI와_소프트웨어_공급망#^if-36|36장]]에 있어요. 기다리는 시간의 그림은 문서의 값이에요. 확인한 날 2026-12-25.

---
