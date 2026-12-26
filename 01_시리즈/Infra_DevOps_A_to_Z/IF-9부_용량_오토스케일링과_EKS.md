---
tags: [infra, java, spring]
---
# 9부. 용량, 오토스케일링과 EKS ^part-09

이전: [[IF-8부_트래픽_설정_데이터와_상태_검사|8부]] · [[IF_학습_로드맵|학습 로드맵]] · 다음: [[IF-10부_CI와_소프트웨어_공급망|10부]]

> [!abstract] 9부에서 할 수 있게 되는 일
> Pod 하나의 크기를 **재서** 정하고, 노드에 몇 개가 들어가는지 셈해요. 요청이 몰릴 때 몇 초 뒤에 몇 개가 되는지 말하고, 늘려도 안 빨라지는 곳을 찾아요. 자리가 모자랄 때 노드를 늘리면 풀리는 것과 안 풀리는 것을 갈라요. AI와 대여를 다른 노드에 나눠도 함께 멈추는 길을 알아요.

![[if-p9_이번_부에서_다룰_곳.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[IF-9부_용량_오토스케일링과_EKS#^if-32\|32장]] | CPU 250m와 메모리 320Mi는 무엇을 뜻할까? | 요청과 한도를 재서 정하고, 노드의 자리를 셈해요 |
| [[IF-9부_용량_오토스케일링과_EKS#^if-33\|33장]] | HPA가 Pod를 늘리면 DB도 빨라질까? | HPA의 셈을 손으로 하고, DB의 연결까지 함께 봐요 |
| [[IF-9부_용량_오토스케일링과_EKS#^if-34\|34장]] | Pod가 더 필요하지만 노드에 자리가 없다면? | Pending을 다섯으로 가르고, 기다리는 시간을 줄여요 |
| [[IF-9부_용량_오토스케일링과_EKS#^if-35\|35장]] | AI와 플랫폼 노드를 나누면 장애가 완전히 격리될까? | 나눌 것과 남는 공유 자원을 찾아 상한을 둬요 |

> [!note] 이번 부의 실험
> 모두 **진짜 쿠버네티스 1.35.0**(kind)에서 돌렸어요. 노드 셋이 컴퓨터 한 대의 CPU 네 개를 **나눠 써요.** 그래서 초와 처리량은 비율로만 읽으세요. AWS의 EKS와 진짜 노드 오토스케일러는 돈이 들어 돌리지 않았어요. 문서와 공개 가격표로 다뤄요.

---

## 32장. CPU 250m와 메모리 320Mi는 무엇을 뜻할까? ^if-32

**먼저 알면 좋은 것**: [[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-03|03장]]의 메모리의 몫, [[IF-4부_Docker와_실행_환경#^if-12|12장]]의 cgroup · 이전 [[IF-8부_트래픽_설정_데이터와_상태_검사#^if-31|31장]] · 다음 [[IF-9부_용량_오토스케일링과_EKS#^if-33|33장]]

### 먼저 답부터

**요청(requests)은 자리를 잡는 숫자이고, 한도(limits)는 넘지 못하는 천장이에요. CPU는 천장에 닿으면 느려지고, 메모리는 천장을 넘으면 죽어요.**

![[if-32-1_요청과_한도가_하는_일.svg]]

- 스케줄러는 요청만 봐요. 노드가 한가해도 **요청이 다 찼으면** 못 들어가요.
- 250m는 CPU 하나의 **4분의 1**, 320Mi는 약 335MB예요.
- 숫자는 짐작이 아니라 재서 정해요. 앱이 바뀌면 다시 재요.

### 먼저 예상해 보세요

> 노드의 CPU 사용률이 5퍼센트예요. 그런데 새 Pod가 `Insufficient cpu`로 Pending이에요. 노드가 고장 난 걸까요?

### 요청은 식당의 예약석이에요

[[IF-4부_Docker와_실행_환경#^if-12|12장]]에서 컨테이너의 CPU와 메모리에 천장을 씌웠어요. 쿠버네티스에서는 숫자를 **둘** 적어요.

```yaml src=lab08/deploy/base/workload.yaml lines=42-48
resources:
  requests:
    cpu: 250m
    memory: 320Mi
  limits:
    cpu: "1"
    memory: 512Mi
```

| | 요청 | 한도 |
|---|---|---|
| 누가 보나 | 스케줄러가 자리를 정할 때, 커널이 CPU를 나눌 때 | 커널이 실행 중에 |
| CPU | 모자랄 때 이 비율로 나눠 가져요 | 넘으면 잠깐씩 세워요(throttling). 느려질 뿐 안 죽어요 |
| 메모리 | 자리 셈에만 써요 | 넘으면 죽여요. `OOMKilled`, 종료 코드 137 |
| 안 적으면 | 한도만 적었으면 한도와 같아져요 | 노드에 남은 만큼 써요 |

예약석에 비유하면 요청은 비워 둔 자리예요. 손님이 안 와도 다른 이를 못 앉혀요. **실제와 다른 점**도 있어요. 식당과 달리 CPU는 빈 만큼 옆에서 빌려 쓸 수 있어요. 요청은 바쁠 때 돌려받을 권리예요.

### 노드의 자리를 직접 세요

노드 하나에 이 책의 앱(250m, 320Mi)이 몇 개나 들어가는지 셈했어요.

```text out=scripts/32-room lines=1-3
줄 수 있는 것   CPU 4000m, 메모리 16087Mi, Pod 110개
이미 요청한 것  CPU 200m, 메모리 250Mi
250m과 320Mi가 몇 번 들어가나  CPU로 15개, 메모리로 49개 → 15개
```

그리고 **아무 일도 안 하는** Pod를 그보다 둘 많이 올렸어요.

```text out=scripts/32-room lines=5-8
[아무 일도 안 하는 Pod 17개를 올리면]
Running 15개, Pending 2개
까닭: 1 Insufficient cpu
노드가 진짜로 쓰는 CPU: 541m (13%)
```

![[if-32-2_예약은_찼는데_노드는_한가해요.svg]]

예상 문제의 답이에요. 고장이 아니에요. 자리는 **예약**으로 차요. 요청을 실제보다 크게 적으면 빈 노드에 돈을 내고, 작게 적으면 바쁠 때 서로 밀어내요.

**정확히 말하면** 노드의 전부를 쓸 수는 없어요. 운영체제와 kubelet의 몫을 뺀 것이 **allocatable**(줄 수 있는 것)이에요. 그리고 노드마다 도는 DaemonSet이 먼저 자리를 잡아요. 작은 노드 여럿이면 이 몫이 노드 수만큼 되풀이돼요.

### 바쁠 때는 요청의 비율로 나눠요

같은 노드에서 CPU를 있는 대로 쓰는 Pod 둘을 돌렸어요.

```text out=scripts/32-share lines=1-3
적은 것                 A가 쓴 CPU  B가 쓴 CPU  A : B
요청만: A 100m, B 400m  0.80개      3.12개      1 : 3.9
B에 한도 500m을 더함    3.37개      0.53개      1 : 0.2
```

- 요청만 적으면 비율대로 나눴어요. 100m과 400m이라 1 대 4쯤이에요. 100m을 요청한 쪽도 남는 만큼 **더** 썼어요.
- 한도를 적은 쪽은 CPU가 남아도 천장에서 멈췄어요. 나머지는 옆이 가져갔어요.

그래서 CPU의 한도는 의견이 갈려요. 한도를 빼면 남는 CPU를 써서 빨라지고, 옆이 요청한 몫은 비율로 지켜져요. 대신 옆 앱이 바쁜지에 따라 **빨라졌다 느려졌다** 해요. 이 책은 자바가 켜질 때 여유를 주려고 요청의 네 배인 1을 한도로 뒀어요.

### 재서 정해요

앱 하나를 쉬게 두었다가 1초에 100번씩 불렀어요. 일부러 한도를 요청과 같은 250m으로 뒀어요.

```text out=scripts/32-usage lines=1-3
때                   CPU   메모리
쉬는 중              14m   139Mi
1초에 100번 받는 중  249m  159Mi
```

CPU가 **250m에 붙어 있어요.** 천장이라는 뜻이에요. 더 필요한지는 이 숫자만으로 모르고 멈춰 세운 횟수를 봐야 해요([[IF-4부_Docker와_실행_환경#^if-12|12장]]). 메모리는 160Mi쯤이라 320Mi 요청에 여유가 있어요.

```mermaid
flowchart TD
    A["평소와 가장 바쁠 때를 재요"] --> B{"무엇을?"}
    B -- "CPU" --> C["요청 = 바쁠 때의 보통 값<br/>한도 = 켜질 때 필요한 만큼"]
    B -- "메모리" --> D["요청 = 가장 많이 쓴 값<br/>한도 = 요청에 여유를 더해"]
    D --> E["자바 힙은 한도보다 작게<br/>힙 밖의 몫을 남겨요"]
```

자바의 메모리는 힙만이 아니에요([[IF-3부_코드를_실행_가능한_산출물로_만든다#^if-11|11장]]). 512Mi 한도에 힙을 512MB로 주면 힙 밖의 몫 때문에 죽어요. 이 책은 힙의 상한을 한도의 절반쯤으로 두고 남긴 자리(비힙)를 메타스페이스, 스레드, 버퍼에 써요.

### 일부러 깨 봐요: 천장이 낮으면 느려져요

CPU를 0.5초 쓰는 일을 시켰어요. 그리고 **앱을 끄지 않고** 천장을 올렸어요.

```bash src=32-usage.sh#resize lines=1-2
k patch pod ride --subresource resize \
  -p '{"spec":{"containers":[{"name":"app","resources":{"limits":{"cpu":"1"}}}]}}' > /dev/null
```

```text out=scripts/32-usage lines=5-8
[CPU 0.5초짜리 일]
한도 250m: 2691ms
도는 채로 한도를 1로: 504ms, 다시 켜진 횟수 0
종류(QoS): Burstable
```

0.5초짜리 일이 천장 때문에 네다섯 배 걸렸어요. 다른 때 두 번 재니 저마다 2.0초였어요. 오류도 로그도 없이 느리기만 해요. 천장을 1로 올리자 제 속도가 됐고, 다시 켜지지 않았어요. 도는 채로 크기를 바꾸는 기능은 1.35부터 정식이에요.

**고친 뒤**: 급하면 이렇게 바로 올리고, 같은 값을 **배포 파일에도** 적어요. Pod만 고친 값은 새 Pod가 생기면 사라져요([[IF-7부_Kubernetes가_원하는_상태를_유지하는_방식#^if-25|25장]]).

**그래도 남는 위험**: 자바는 켜질 때 본 CPU 수로 스레드와 수집기를 정해요([[IF-4부_Docker와_실행_환경#^if-12|12장]]). 도는 채로 늘려도 이미 정한 것은 안 바뀔 수 있어요. 메모리를 올려도 `-Xmx`는 그대로예요.

### 무엇을 고를까요

숫자를 어떻게 적느냐로 종류(QoS)가 정해지고, 노드의 메모리가 모자랄 때 쫓겨나는 차례가 달라져요.

| 적는 법 | 종류 | 맞는 때 | 대가 |
|---|---|---|---|
| 요청 = 한도 (CPU, 메모리 모두) | Guaranteed | 늘 같은 속도가 중요한 앱, DB | 남는 CPU를 못 써요 |
| **요청 < 한도** | Burstable | 보통의 웹 앱 | 옆이 바쁘면 느려질 수 있어요 |
| 아무것도 안 적음 | BestEffort | 언제 죽어도 되는 일 | 가장 먼저 쫓겨나고, 자리 셈이 엉망이 돼요 |

> [!example] 실무에서 만나면
> 요청과 진짜 사용량을 나란히 봐요. `ride`를 내 이름으로 바꿔요. `kubectl top`은 metrics-server가 있어야 해요.
> ```bash
> kubectl top pod -l app=ride --containers
> kubectl describe node NODE | sed -n '/Allocated/,/Events/p'   # 예약된 몫
> kubectl get pod POD -o jsonpath='{.status.qosClass}'
> kubectl get events --field-selector reason=FailedScheduling
> ```
> `top`은 **지금**의 값이에요. 정할 때는 한 주 치를 모아 가장 바쁜 때를 봐요([[IF-13부_사용자가_겪는_문제를_관찰한다#^if-48|48장]]).

### 일곱 질문으로 정리하면

| 질문 | 요청과 한도 |
|---|---|
| **왜 필요한가** | 여러 앱이 한 노드를 나눠 쓰니 자리와 몫을 정해야 해서 |
| **푸는 문제** | 어디에 켤지 셈하기, 바쁠 때 나누기, 하나가 다 먹는 것 막기 |
| **안에서 하는 일** | 스케줄러가 요청을 더하고, 커널이 비율과 천장을 지켜요 |
| **없으면 생기는 일** | 한 앱의 메모리 누수가 옆 앱까지 죽여요. 오토스케일링도 셈을 못 해요 |
| **쓸 때와 안 쓸 때** | 요청과 메모리 한도는 늘. CPU 한도는 재 보고 정해요 |
| **대안과 대가** | 크기를 추천해 주는 VPA가 있어요. 바꿀 때 다시 켤 수 있고 HPA와 같은 지표를 쓰면 다퉈요 |
| **고장 나면** | 느리면 천장에 붙었는지, 죽으면 137인지, 안 뜨면 예약의 합을 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. 요청은 자리, 한도는 천장이에요.
2. CPU는 넘으면 느려지고 메모리는 넘으면 죽어요.
3. 노드가 한가해도 예약이 차면 못 들어가요.

**직접 풀어 보기**: 노드가 줄 수 있는 것이 CPU 1,930m, 메모리 3,300Mi이고 DaemonSet이 350m, 400Mi를 써요. 이 책의 앱은 몇 개 들어가고, 무엇이 먼저 모자랄까요? 이어서 [[IF_연습문제#^ex-32|연습문제 32]]. 해설은 [[IF_연습문제_해설#^sol-32|해설 32]].

**면접 질문**: "requests와 limits의 차이를 설명하고, 자바 애플리케이션에는 어떻게 정하시겠습니까?" [[IF_면접_질문#^iv-32|면접 질문 32]]

- 꼬리 질문: 노드의 CPU 사용률이 낮은데 Pod가 Pending인 이유는 무엇입니까?

**다음 장으로**: 하나의 크기를 정했어요. 요청이 몰리면 몇 개로 늘릴지는 누가 정할까요?

### 출처

- 요청과 한도: [Resource Management for Pods and Containers](https://kubernetes.io/docs/concepts/configuration/manage-resources-containers/), 종류와 쫓겨나는 차례: [Pod QoS Classes](https://kubernetes.io/docs/concepts/workloads/pods/pod-qos/), 줄 수 있는 것: [Reserve Compute Resources](https://kubernetes.io/docs/tasks/administer-cluster/reserve-compute-resources/)
- 도는 채로 바꾸기: [Resize CPU and Memory Resources](https://kubernetes.io/docs/tasks/configure-pod-container/resize-container-resources/)
- 실행한 것: `scripts/32-room`, `scripts/32-share`, `scripts/32-usage`. **증거의 수준**: 진짜 쿠버네티스 1.35.0(kind)이에요. 노드들이 CPU 네 개를 나눠 써서 처리량의 크기는 뜻이 없고 비율만 봐요. 노드의 메모리가 모자라 쫓겨나는 모습은 실행하지 않았어요. 확인한 날 2026-12-25.

---

## 33장. HPA가 Pod를 늘리면 DB도 빨라질까? ^if-33

**먼저 알면 좋은 것**: [[IF-9부_용량_오토스케일링과_EKS#^if-32|32장]]의 요청량 · 이전 [[IF-9부_용량_오토스케일링과_EKS#^if-32|32장]] · 다음 [[IF-9부_용량_오토스케일링과_EKS#^if-34|34장]]

### 먼저 답부터

**HPA는 앱의 개수만 늘려요. DB는 그대로예요. 병목이 DB에 있으면 앱을 늘려도 안 빨라지고, 연결만 늘어 더 나빠질 수 있어요.**

![[if-33-1_비율로_한_번에_셈해요.svg]]

- 비율의 분모는 **요청**이에요. 요청을 안 적으면 셈을 못 해요.
- 목표에서 10퍼센트 안쪽이면 그대로 둬요. 줄일 때는 5분을 지켜봐요.
- 최대 개수는 앱이 아니라 **DB가 견디는 연결**에서 거꾸로 정해요.

### 먼저 예상해 보세요

> Pod 4개의 CPU 사용률이 평균 70퍼센트, 목표는 65퍼센트예요. HPA는 몇 개로 바꿀까요?

### HPA는 15초마다 곱셈 하나를 해요

**HPA**(Horizontal Pod Autoscaler)는 지표를 보고 Deployment의 `replicas`를 바꾸는 컨트롤러예요. 셈은 한 줄이에요.

> 원하는 수 = 올림(지금 수 × 지금 비율 ÷ 목표 비율)

이 셈을 파이썬으로 옮겨 여러 값을 넣어 봤어요.

```text out=models/hpa
지금 Pod  평균 사용률  목표  원하는 Pod  까닭
4개        78%         65%   5개        4.8을 올림
4개        70%         65%   4개        허용 범위 안이라 그대로
4개        72%         65%   5개        4.4를 올림
5개        62%         65%   5개        허용 범위 안이라 그대로
4개       300%         65%   10개       19개가 필요하지만 최대가 10개
4개        20%         65%   2개        1.2를 올림

요청을 바꾸면 같은 사용량도 사용률이 달라져요 (Pod 4개, 평균 195m, 목표 65%)
요청 125m: 사용률 156% → 10개 (9.6을 올림)
요청 250m: 사용률 78% → 5개 (4.8을 올림)
요청 500m: 사용률 39% → 3개 (2.4를 올림)
```

예상 문제의 답은 **그대로 4개**예요. 70 ÷ 65 = 1.08이라 허용 범위 10퍼센트 안이에요. 조금 넘을 때마다 바꾸면 개수가 계속 흔들려서 그래요.

아래쪽 표도 보세요. 앱이 쓰는 CPU는 같은데 **요청만 바꿔도** 개수가 달라져요. 요청을 작게 적으면 비율이 부풀어요.

```yaml src=33-hpa.sh#hpa
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata: { name: ride }
spec:
  scaleTargetRef: { apiVersion: apps/v1, kind: Deployment, name: ride }
  minReplicas: 2
  maxReplicas: 6
  metrics:
    - type: Resource
      resource: { name: cpu, target: { type: Utilization, averageUtilization: 65 } }
  behavior:
    scaleDown:
      stabilizationWindowSeconds: 60      # 1분 동안의 가장 큰 값을 따라요. 기본은 300초
```

**정확히 말하면** 진짜 HPA는 이 한 줄보다 조심스러워요.

| 다를 수 있는 조건 | 하는 일 |
|---|---|
| 지표를 못 읽은 Pod가 있음 | 늘릴 때는 0으로, 줄일 때는 목표만큼 쓴다고 쳐요. 덜 움직이는 쪽이에요 |
| 막 켜져 준비 안 된 Pod | CPU 셈에서 일단 빼요. 자바는 켜질 때 CPU를 많이 써서 속기 쉬워요 |
| 줄여야 할 때 | 최근 300초 동안의 셈 가운데 **가장 큰 값**을 따라요 |
| 최소와 최대 | 셈이 넘어도 그 안에서 멈춰요 |

### 메트릭이 없는 것은 0이 아니에요

`kubectl get hpa`의 TARGETS에 `<unknown>`이 보일 때가 있어요. 일부러 세 가지를 만들었어요.

```text out=scripts/33-metrics
무엇이                 TARGETS        Pod  상태가 하는 말
쉬는 앱 (요청 250m)    0%/65%         1    재고 있어요
요청을 안 적음         <unknown>/65%  1    missing request for cpu
이름이 틀림            <unknown>/65%       "nobody" not found
metrics-server가 없음  <unknown>/65%  1    unable to get metrics
```

`<unknown>`은 **못 쟀다**는 말이에요. 이때 HPA는 개수를 바꾸지 않아요. 0%는 잰 결과가 0이라 최소로 줄여요. 둘을 헷갈리면 "한가한가 보다" 하고 지나쳐요. 그 사이 요청이 몰려도 하나도 안 늘어요.

```mermaid
flowchart TD
    K["컨테이너의 CPU"] --> L["노드의 kubelet"]
    L --> M["metrics-server<br/>15초마다 모아요"]
    M --> H["HPA<br/>요청으로 나눠 셈해요"]
    H --> D["Deployment의 replicas"]
    D --> R["ReplicaSet이 Pod를 켜요"]
```

이 줄의 어디가 끊겨도 안 늘어요. metrics-server는 **지금 값만** 가지고 있어요. 지난 값을 보려면 프로메테우스가 있어야 해요([[IF-13부_사용자가_겪는_문제를_관찰한다#^if-48|48장]]).

### 늘어나는 데에도 시간이 걸려요

1초에 14번, 한 번에 CPU를 50ms 쓰는 요청을 몰아넣고 15초마다 봤어요.

```text out=scripts/33-hpa lines=1-13
지난 시간  평균 사용률  원하는 수  준비된 Pod
0초        6%           2개        2개         요청이 몰려요
15초       5%           2개        2개
30초       5%           2개        2개
45초       94%          3개        3개
60초       159%         5개        5개
75초       152%         5개        5개
90초       75%          6개        5개
102초      75%          6개        6개         요청이 끊겨요
130초      62%          6개        6개
160초      4%           6개        6개
190초      3%           2개        2개
220초      3%           2개        2개
```

![[if-33-2_몰린_뒤_몇_초에_몇_개.svg]]

몰린 순간부터 Pod가 준비될 때까지 **수십 초**가 비어요. 재는 데, 셈하는 데, 앱이 켜지는 데 걸려요. 여기에 노드까지 없으면 분 단위로 늘어요([[IF-9부_용량_오토스케일링과_EKS#^if-34|34장]]). 그래서 목표를 65퍼센트로 둬요. 남은 35퍼센트가 그동안 버틸 여유예요.

### 누가 개수의 주인인지 하나로 정해요

배포 파일에 `replicas: 2`를 적어 둔 채 HPA를 쓰면 무슨 일이 생길까요?

```text out=scripts/33-overlay
overlay  자원                                                  적힌 replicas
lab      ConfigMap Deployment Service                          2
scale    ConfigMap Deployment HorizontalPodAutoscaler Service  없음 (HPA의 몫)

[HPA가 4개로 늘린 뒤 다시 apply]
다시 올린 것            바로 뒤  30초 뒤
replicas가 없는 scale   4개      4개
replicas: 2가 적힌 lab  2개      4개
```

다시 올리는 순간 **2개로 줄었다가** HPA가 도로 늘렸어요. 가장 바쁜 시간에 배포하면 그 순간 이용자가 503을 받아요. 그래서 `scale` 쪽에서는 그 줄을 지웠어요.

```yaml src=lab08/deploy/overlays/scale/kustomization.yaml
apiVersion: kustomize.config.k8s.io/v1beta1
kind: Kustomization
namespace: infra08-lab
resources:
  - ../lab
  - hpa.yaml
patches:
  - target:
      kind: Deployment
      name: ride-api
    patch: |-
      - op: remove
        path: /spec/replicas
```

이미 도는 서비스를 옮길 때는 차례가 있어요. 그 줄만 지우고 바로 올리면 기본값 1로 줄어들 수 있어요. HPA가 먼저 돌게 한 뒤, 적용한 필드의 주인을 확인하고 지워요.

### 일부러 깨 봐요: 앱만 늘리면

찾아보기(인덱스)가 없는 표를 만들었어요. 자전거 한 대를 찾으려고 DB가 10만 줄을 다 읽어요. 24명이 답을 받자마자 다시 물어요.

```text out=scripts/33-pool lines=1-4
앱 Pod  적어 둔 연결 (Pod × 12)  열린 연결  1초에 처리  95%가 받은 시간
1개     12                       12         55번        701ms
2개     24                       24         59번        768ms
4개     48                       48         57번        803ms
```

![[if-33-3_앱을_늘려도_DB는_하나예요.svg]]

앱을 네 배로 늘려도 처리량은 **그대로**예요. DB가 이미 온 힘을 다하고 있어요. 앱은 답을 **기다리는** 중이라 CPU가 낮아요. 여기서 6개로 더 늘렸어요.

```text out=scripts/33-pool lines=6-8
[6개로 늘리면 연결 72개가 필요한데 DB는 60개까지예요]
준비된 Pod 6개, 열린 연결 60개, 1초에 처리 60번, 실패 0번
DB의 말: 28번 FATAL:  sorry, too many clients already
```

Pod는 모두 준비됐는데 DB가 연결을 **거절하기 시작했어요.** 여섯 앱이 있는 연결을 나눠 써서 요청은 아직 안 실패했어요. 하지만 이때 배포를 하거나 다른 앱이 연결을 청하면 못 받아요.

고칠 것은 앱의 수가 아니라 DB의 질의였어요.

```text out=scripts/33-pool lines=10-12
[앱은 다시 1개로 줄이고 DB에 인덱스를 만들었어요]
앱 Pod  적어 둔 연결 (Pod × 12)  열린 연결  1초에 처리  95%가 받은 시간
1개     12                       12         715번       64ms
```

앱은 한 개로 줄였는데 열 배 넘게 처리해요. **병목을 먼저 찾아야** 해요.

**고친 뒤**: 질의를 고친 다음, 최대 개수를 DB에서 거꾸로 셈해요. 이 책의 DB는 200개 가운데 관리용 32개와 다른 앱 24개를 빼고 144개를 대여에 줘요. Pod마다 연결 12개면 12개까지예요. 배포 때 하나 더 켜지고 하나가 끝나는 중이니 평시는 **10개**가 끝이에요. 그래서 `maxReplicas: 10`이에요.

배포하는 동안 진짜로 몇 개가 열리는지도 셌어요. 연결은 Pod마다 4개, Pod는 평시 3개예요. 끝나는 데 오래 걸릴수록 더 열려요.

```text out=scripts/33-peak
끝나는 시간  평시  배포 중 최대  그때 Pod  셈: (평시 + 추가 + 종료 중) × 4
2초쯤        12    16            5개       (3 + 1 + 1) × 4 = 20
25초쯤       12    24            6개       (3 + 1 + 2) × 4 = 24
```

**그래도 남는 위험**: 끝나는 데 오래 걸리는 Pod가 쌓이면 셈보다 더 열려요. 종료를 짧게 하거나, 앞에 연결을 모아 쓰는 PgBouncer를 둬요. 그래도 DB의 CPU가 모자라면 읽기를 캐시로 돌리거나 DB를 키워야 해요.

### 무엇을 고를까요

무엇을 보고 늘릴지는 앱이 **무엇에 바쁜지**로 정해요.

| 지표 | 맞는 앱 | 대가 |
|---|---|---|
| CPU 비율 | 계산이 많은 앱. 사진 검사 | 기다리는 앱에는 안 맞아요 |
| Pod마다 동시 요청 수 | DB나 AI를 기다리는 앱 | 지표를 HPA에 이어 줄 어댑터가 더 필요해요 |
| 큐의 길이 (KEDA) | 뒤에서 일하는 소비자 | 0개까지 줄일 수 있지만 첫 일은 기다려요 |
| 메모리 | 거의 없음 | 자바는 받은 메모리를 잘 안 돌려줘서 안 줄어들어요 |
| 시간표 | 날마다 같은 때 몰림 | 뜻밖의 증가는 못 막아요. 다른 것과 함께 써요 |

> [!example] 실무에서 만나면
> 늘지 않으면 HPA의 조건과 말부터 봐요. `ride`를 바꿔요.
> ```bash
> kubectl get hpa ride                       # TARGETS가 <unknown>인지
> kubectl describe hpa ride | sed -n '/Conditions/,$p'
> kubectl top pod -l app=ride                # metrics-server가 도는지
> kubectl get apiservice v1beta1.metrics.k8s.io  # 위가 안 되면. AVAILABLE이 True인지
> kubectl get deploy ride -o yaml | grep -A6 resources
> ```
> `ScalingLimited`가 `True`면 최소나 최대에 걸린 것이에요. 최대를 올리기 전에 DB의 연결부터 세요.

### 일곱 질문으로 정리하면

| 질문 | HPA |
|---|---|
| **왜 필요한가** | 바쁜 때와 한가한 때의 차이가 커서 |
| **푸는 문제** | 사람이 지켜보지 않아도 개수를 맞추기 |
| **안에서 하는 일** | 15초마다 비율로 셈해 `replicas`를 바꿔요 |
| **없으면 생기는 일** | 바쁘면 느려지고, 한가하면 돈을 버려요 |
| **쓸 때와 안 쓸 때** | 늘리면 빨라지는 앱에만. DB나 하나만 돌아야 하는 일에는 안 써요 |
| **대안과 대가** | 고정한 수, 시간표, KEDA. 자동일수록 최대와 여유를 더 잘 정해야 해요 |
| **고장 나면** | TARGETS → 조건 → 요청이 적혔나 → 최대 → 뒤의 DB 차례로 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. 원하는 수는 지금 수에 비율을 곱해 올림해요. 분모는 요청이에요.
2. 못 잰 것과 0은 달라요. 못 재면 안 움직여요.
3. 최대 개수는 DB의 연결에서 배포 때까지 셈해 정해요.

**직접 풀어 보기**: `kubectl get hpa`의 TARGETS가 `<unknown>/65%`예요. 부하는 몰리는데 개수가 안 늘어요. 볼 것 셋을 적으세요. 이어서 [[IF_연습문제#^ex-33|연습문제 33]]. 해설은 [[IF_연습문제_해설#^sol-33|해설 33]].

**면접 질문**: "HPA의 동작 원리를 설명하고, 늘려도 빨라지지 않는 경우를 말씀해 주십시오." [[IF_면접_질문#^iv-33|면접 질문 33]]

- 꼬리 질문: 지표를 못 읽으면 0으로 봅니까?

**다음 장으로**: HPA가 10개를 원하는데 노드에 자리가 없으면 어떻게 될까요?

### 출처

- 셈과 허용 범위, 안정화: [Horizontal Pod Autoscaling](https://kubernetes.io/docs/concepts/workloads/autoscaling/horizontal-pod-autoscale/), 지표를 모으는 길: [Resource metrics pipeline](https://kubernetes.io/docs/tasks/debug/debug-cluster/resource-metrics-pipeline/)
- 큐를 보고 늘리기: [KEDA](https://keda.sh/docs/latest/concepts/), 연결의 상한: [PostgreSQL Connections](https://www.postgresql.org/docs/17/runtime-config-connection.html)
- 실행한 것: `models/hpa`, `scripts/33-overlay`, `scripts/33-metrics`, `scripts/33-hpa`, `scripts/33-pool`, `scripts/33-peak`. 관련 실습: [[IF_검증_기록과_참고자료#^f01|F01]], [[IF_검증_기록과_참고자료#^f02|F02]], [[IF_검증_기록과_참고자료#^f03|F03]]. **증거의 수준**: 진짜 쿠버네티스 1.35.0과 metrics-server 0.8.0이에요. 줄이는 안정화 시간은 기다림을 줄이려고 300초 대신 60초로 돌렸어요. KEDA와 PgBouncer는 **미실행**이에요. 확인한 날 2026-12-25.

---

## 34장. Pod가 더 필요하지만 노드에 자리가 없다면? ^if-34

**먼저 알면 좋은 것**: [[IF-9부_용량_오토스케일링과_EKS#^if-32|32장]]의 요청량, [[IF-9부_용량_오토스케일링과_EKS#^if-33|33장]]의 늘어난 Pod · 이전 [[IF-9부_용량_오토스케일링과_EKS#^if-33|33장]] · 다음 [[IF-9부_용량_오토스케일링과_EKS#^if-35|35장]]

### 먼저 답부터

**Pending은 "갈 곳이 없다"는 말이에요. 요청이 모자란 것이면 노드를 늘려 풀리고, 조건이 안 맞는 것이면 몇 대를 늘려도 그대로예요.**

![[if-34-1_Pending을_다섯으로_갈라요.svg]]

- 고치기 전에 **이벤트의 말**부터 읽어요. 까닭이 한 줄로 적혀 있어요.
- 새 노드는 분 단위예요. 그동안 버틸 여유를 **미리** 둬요.
- 노드를 늘리는 것도 돈, 비워 두는 것도 돈이에요. 둘을 재서 골라요.

### 먼저 예상해 보세요

> HPA가 Pod를 10개로 정했는데 6개만 돌고 4개가 Pending이에요. 노드를 두 대 더 붙였는데도 1개가 그대로 Pending이에요. 무엇을 볼까요?

### 두 가지 늘리기가 이어져요

HPA는 Pod의 **개수**만 정해요. 켤 자리는 다른 컨트롤러가 마련해요.

```mermaid
sequenceDiagram
    participant H as HPA
    participant S as 스케줄러
    participant A as 노드 오토스케일러
    participant C as 클라우드
    H->>S: Pod 10개로
    S->>S: 6개는 자리 있음, 4개는 Pending
    A->>S: 못 앉은 Pod가 있나 봐요
    A->>C: 이 요청이 들어갈 노드 주세요
    C-->>S: 새 노드가 Ready
    S->>S: 4개를 새 노드에
```

노드 오토스케일러는 CPU 사용률을 안 봐요. **못 앉은 Pod의 요청**을 더해서 맞는 노드를 주문해요. 그래서 요청이 엉터리면 노드의 수도 엉터리가 돼요([[IF-9부_용량_오토스케일링과_EKS#^if-32|32장]]).

AWS에서는 보통 셋 가운데 하나를 써요.

| | 하는 일 | 맞는 때 |
|---|---|---|
| Cluster Autoscaler | 미리 만든 노드 그룹의 **개수**를 바꿔요 | 기종이 몇 가지로 정해져 있을 때 |
| Karpenter | 못 앉은 Pod에 맞는 **기종을 골라** 바로 켜요 | 크기가 여러 가지이고 비용을 줄이고 싶을 때 |
| EKS Auto Mode | Karpenter 방식을 AWS가 맡아 돌려요 | 노드의 관리까지 맡기고 싶을 때. 값이 더 붙어요 |

**정확히 말하면** 줄이는 일도 이들이 해요. 빈 노드를 없애고 흩어진 Pod를 한데 모아요. 그때 도는 Pod가 옮겨지니 종료 처리([[IF-8부_트래픽_설정_데이터와_상태_검사#^if-31|31장]])와 PDB([[IF-15부_실제_운영과_사고_대응#^if-56|56장]])가 있어야 해요.

### 까닭마다 푸는 방법이 달라요

실험실에서 일부러 못 앉는 Pod 다섯을 만들었어요. 저마다 까닭이 달라요.

```text out=scripts/34-why lines=1-6
Pod    상태         이벤트의 말                                    노드를 더하면
busy   Pending      Insufficient cpu                               풀려요
huge   Pending      Insufficient cpu                               안 풀려요 (더 큰 기종)
gpu    Pending      didn't match Pod's node affinity/selector      안 풀려요 (라벨)
disk   Pending      didn't match PersistentVolume's node affinity  zone-c면 풀려요
quota  안 만들어짐  exceeded quota                                 안 풀려요 (할당량)
```

예상 문제의 답이 여기 있어요. 남은 하나는 자리가 아니라 **조건**이 문제일 수 있어요.

- **너무 큰 요청**: 노드 하나보다 크면 몇 대를 늘려도 못 앉아요. 큰 기종이 필요해요.
- **라벨 조건**: GPU가 있는 노드만 원하는데 그런 노드 그룹이 없어요.
- **디스크의 영역**: 디스크가 zone-c에 있으면 Pod도 zone-c로 가야 해요([[IF-5부_AWS_네트워크와_클라우드_자원#^if-17|17장]]).
- **할당량**: Pod가 **안 만들어졌어요.** Pending도 안 보여요. ReplicaSet의 이벤트를 봐요.

클라우드에는 쿠버네티스가 모르는 벽도 있어요.

| 벽 | 보이는 것 | 푸는 법 |
|---|---|---|
| 서브넷의 IP가 떨어짐 | 노드에 앉았는데 `ContainerCreating`에 멈춤 | 서브넷을 크게, 또는 IP 묶음(prefix) 방식 |
| 계정의 vCPU 할당량(쿼터) | 오토스케일러의 로그에 거절 | 미리 할당량을 올려 달라고 해요 |
| 그 영역에 그 기종이 없음 | 용량 부족 오류 | 기종과 영역을 여러 개 허락해요 |
| 노드마다 붙는 Pod의 수 | CPU가 남는데 `Too many pods` | 기종을 바꾸거나 IP 묶음 방식 |

EKS의 기본 네트워크는 Pod마다 서브넷의 IP를 하나씩 써요. 노드의 상한은 `네트워크 카드 수 × (카드마다 IP - 1) + 2`예요. t3.medium은 3 × 5 + 2 = 17개예요. 거기에 시스템 Pod도 들어가요.

### 새 노드는 걸음마다 시간이 걸려요

진짜 노드를 하나 새로 붙이고 걸음마다 시각을 쟀어요. 여기서 노드는 가상 머신이 아니라 **컨테이너**라 훨씬 빨라요.

```text out=scripts/34-join
지난 시간  일어난 일
0초        Pending: 2 node(s) didn't match Pod's node affinity/selector
5초        새 노드를 켜기 시작 (여기서는 컨테이너, 클라우드에서는 가상 머신)
16초       노드가 클러스터에 들어옴 (NotReady)
29초       노드가 Ready (네트워크 부품까지 켜짐)
29초       Pod에 자리가 정해짐
38초       이미지를 노드에 넣음
45초       앱 둘이 모두 준비됨
```

![[if-34-2_자리가_날_때까지_걸음마다.svg]]

클라우드에서는 여기에 가상 머신을 켜는 시간이 더해져요. 보통 1분을 넘겨요. 이 책은 재지 않았으니 **내 환경에서 재세요.** 그래서 갑자기 몰리는 요청은 노드를 늘려서는 못 막아요.

### 일부러 깨 봐요: 꽉 찬 노드에 급한 Pod

노드를 거의 다 채워 놓고 새 앱을 켰어요. 자리를 차지한 것만 달리했어요.

```yaml src=34-spare.sh#spare lines=1
try "우선순위가 낮은 지킴이" "  priorityClassName: spare-$ns"
```

```text out=scripts/34-spare lines=1-3
자리를 차지한 것        새 앱 Pod            차지하던 것
보통의 Pod              20초 뒤에도 Pending  Running
우선순위가 낮은 지킴이  4초 만에 준비됨      밀려남
```

자리를 보통 Pod가 차지하면 새 앱은 기다려요. **우선순위가 낮은 지킴이**가 차지하면 바로 밀어내고 앉아요.

**고친 뒤**: 급할 때 쓸 만큼 지킴이 Pod를 둬요. 아무 일도 안 하고 `pause`만 해요. 밀려난 지킴이가 Pending이 되면 노드 오토스케일러가 그것을 보고 새 노드를 미리 주문해요. 이용자가 기다리는 동안이 아니라 **그 뒤에** 노드가 와요.

**그래도 남는 위험**: 지킴이가 차지한 만큼 돈을 내요. 그리고 지킴이보다 많이 필요하면 그다음은 똑같이 기다려요. 우선순위를 일반 앱에 함부로 쓰면 급하지 않은 앱이 중요한 앱을 밀어내요.

### 무엇을 고를까요

| 방법 | 새 Pod가 기다리는 시간 | 드는 값 | 맞는 때 |
|---|---|---|---|
| 자리가 없으면 노드를 주문 | 분 단위 | 가장 쌈 | 몇 분 늦어도 되는 일, 배치 |
| 지킴이 Pod를 둠 | 초 단위 | 지킴이만큼 늘 냄 | 갑자기 몰리는 서비스 |
| 시간을 알면 미리 늘림 | 없음 | 그 시간만큼 | 날마다 같은 때 몰릴 때 |
| 서버리스 노드(Fargate) | 켤 때마다 기다림 | Pod마다 냄 | 노드를 아예 안 보고 싶을 때. DaemonSet을 못 써요 |

세 번째가 가장 싸고 확실해요. 따릉이의 출근 시간처럼 **날마다 같은 때**라면 시간표로 최소 개수를 올려요.

> [!example] 실무에서 만나면
> Pending이 보이면 까닭부터 모아요. `POD`와 `NODE`를 바꿔요.
> ```bash
> kubectl get pod -A --field-selector status.phase=Pending
> kubectl get events -A --field-selector reason=FailedScheduling | tail
> kubectl describe pod POD | sed -n '/Events/,$p'
> kubectl get rs -o wide                 # Pod가 안 생기면 여기의 이벤트
> kubectl describe node NODE | sed -n '/Allocated/,/Events/p'
> ```
> Karpenter를 쓰면 `kubectl get nodeclaim`에 주문한 노드와 그 상태가 나와요.

### 일곱 질문으로 정리하면

| 질문 | 노드를 늘리는 것 |
|---|---|
| **왜 필요한가** | Pod를 늘려도 켤 자리가 없으면 소용이 없어서 |
| **푸는 문제** | 못 앉은 Pod의 요청을 보고 노드를 늘리고, 비면 줄이기 |
| **안에서 하는 일** | Pending을 모아 조건을 맞춰 본 뒤 노드를 주문하고, 빈 것을 정리해요 |
| **없으면 생기는 일** | 사람이 새벽에 노드를 늘리거나, 늘 가장 바쁜 때만큼 돈을 내요 |
| **쓸 때와 안 쓸 때** | 요청이 들쑥날쑥하면 켜요. 늘 비슷하면 고정한 수가 더 단순해요 |
| **대안과 대가** | 지킴이, 미리 늘리기, 서버리스. 빈자리의 값과 기다림을 맞바꿔요 |
| **고장 나면** | 이벤트 → 조건 → 오토스케일러의 로그와 최대 수 → 할당량과 IP 차례로 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. Pending의 까닭은 요청, 크기, 조건, 디스크, 할당량이에요.
2. 노드 오토스케일러는 사용률이 아니라 못 앉은 Pod를 봐요.
3. 새 노드는 분 단위라 여유나 시간표로 미리 채워요.

**직접 풀어 보기**: 노드가 두 대 더 붙었는데도 Pod 하나가 그대로 Pending이에요. 볼 것 셋을 차례로 적으세요. 이어서 [[IF_연습문제#^ex-34|연습문제 34]]. 해설은 [[IF_연습문제_해설#^sol-34|해설 34]].

**면접 질문**: "Pod가 Pending일 때 노드를 늘리면 해결됩니까?" [[IF_면접_질문#^iv-34|면접 질문 34]]

- 꼬리 질문: HPA와 노드 오토스케일러는 어떻게 이어집니까?

**다음 장으로**: 자리는 마련했어요. AI와 대여가 같은 노드에 있어도 괜찮을까요?

### 출처

- 노드를 늘리고 줄이기: [Node Autoscaling](https://kubernetes.io/docs/concepts/cluster-administration/node-autoscaling/), 우선순위: [Pod Priority and Preemption](https://kubernetes.io/docs/concepts/scheduling-eviction/pod-priority-preemption/), 지킴이: [Overprovision Node Capacity](https://kubernetes.io/docs/tasks/administer-cluster/node-overprovisioning/)
- EKS: [Karpenter와 Cluster Autoscaler](https://docs.aws.amazon.com/eks/latest/userguide/autoscaling.html), [노드마다 Pod의 상한](https://docs.aws.amazon.com/eks/latest/userguide/choosing-instance-type.html)
- 실행한 것: `scripts/34-why`, `scripts/34-spare`, `scripts/34-join`. 관련 실습: [[IF_검증_기록과_참고자료#^f04|F04]]. **증거의 수준**: 진짜 쿠버네티스 1.35.0(kind)이에요. 34-join의 새 노드는 컨테이너라 가상 머신을 켜는 시간이 없어요. Karpenter와 Cluster Autoscaler는 클라우드가 있어야 해서 **미실행**이에요. IP, 할당량, 기종 부족은 문서로만 다뤘어요. 확인한 날 2026-12-25.

---

## 35장. AI와 플랫폼 노드를 나누면 장애가 완전히 격리될까? ^if-35

**먼저 알면 좋은 것**: [[IF-5부_AWS_네트워크와_클라우드_자원#^if-16|16장]]의 가용 영역, [[IF-9부_용량_오토스케일링과_EKS#^if-34|34장]]의 노드 그룹 · 이전 [[IF-9부_용량_오토스케일링과_EKS#^if-34|34장]] · 다음 [[IF-10부_CI와_소프트웨어_공급망#^if-36|36장]]

### 먼저 답부터

**노드를 나누면 CPU와 메모리의 다툼은 막아요. 하지만 서로 부르거나 같은 DB를 쓰면 함께 멈춰요. 그래서 기다리는 시간과 자리에도 상한을 둬요.**

![[if-35-1_나눠도_남는_길.svg]]

- **toleration은 허락**이고 **nodeSelector는 명령**이에요. 둘을 함께 적어요.
- 나눈 것의 목록과 **안 나눈 것의 목록**을 둘 다 적어요.
- 막히면 다 멈추는 대신 AI만 "나중에"로 답해요.

### 먼저 예상해 보세요

> AI Pod에 "AI 노드에 들어가도 돼요"라고 적었어요. 이 Pod 여섯 개는 모두 AI 노드에 갈까요?

### 네 가지를 겹쳐 적어요

돌멩이 서비스의 반납 사진 검사는 CPU를 많이 써요([[IF-1부_내_컴퓨터에서_실행_중인_서버#^if-01|01장]]). 같은 노드에 두면 지도까지 느려질 수 있어서 노드를 나누려고 해요.

```bash src=35-taint.sh#mark lines=1-2
k label node $ai workload=ai > /dev/null; k label node $web workload=platform > /dev/null
k taint node $ai workload=ai:NoSchedule > /dev/null
```

| | 적는 곳 | 하는 말 |
|---|---|---|
| 라벨 | 노드 | 나는 AI 노드예요 |
| taint | 노드 | 견디는 Pod만 들어오세요 |
| toleration | Pod | 나는 그 표시를 견뎌요 |
| nodeSelector, affinity | Pod | 이런 노드로만 갈래요 |

여섯 개씩 네 가지로 올려 봤어요.

```text out=scripts/35-taint lines=1-5
Pod에 적은 것 (6개씩)       AI 노드  플랫폼 노드  Pending
아무것도 안 적은 플랫폼 앱  0        6            0
AI 앱: toleration만         3        3            0
AI 앱: nodeSelector만       0        0            6
AI 앱: 둘 다                6        0            0
```

예상 문제의 답이에요. toleration만 적으면 **절반이 플랫폼 노드로** 갔어요. nodeSelector만 적으면 taint를 못 견뎌 하나도 못 켜졌어요. 둘 다 적어야 원하는 곳으로만 가요.

```mermaid
flowchart TD
    P["AI Pod"] --> T{"taint를 견디나?<br/>toleration"}
    T -- "아니요" --> X["AI 노드에 못 감"]
    T -- "예" --> S{"AI 노드만 고르나?<br/>nodeSelector"}
    S -- "아니요" --> B["플랫폼 노드에도 가요"]
    S -- "예" --> G["AI 노드에만 가요"]
```

**정확히 말하면** taint의 효과는 셋이에요. `NoSchedule`은 새로 오는 것만 막아요. `PreferNoSchedule`은 되도록 막아요. `NoExecute`는 이미 도는 것도 내보내요. 노드의 로그 수집기 같은 DaemonSet도 견딘다고 적어야 AI 노드에서 돌아요.

### EKS에서는 노드 그룹으로 나눠요

EKS에서는 **관리형 노드 그룹**을 둘 만들고 그룹마다 라벨과 taint를 적어요. 새 노드가 생길 때마다 저절로 붙어요. `kubectl`로 직접 붙인 것은 노드가 바뀌면 사라져요.

```hcl
resource "aws_eks_node_group" "ai" {
  cluster_name   = aws_eks_cluster.main.name
  node_role_arn  = aws_iam_role.node.arn
  subnet_ids     = var.private_subnet_ids      # 영역 둘 이상
  instance_types = ["c7i.xlarge", "c6i.xlarge"] # 하나가 모자랄 때를 위해 둘
  labels         = { workload = "ai" }
  taint {
    key    = "workload"
    value  = "ai"
    effect = "NO_SCHEDULE"
  }
  scaling_config {
    min_size     = 0
    desired_size = 1
    max_size     = 4                           # 비용의 상한이에요
  }
}
```

이 코드는 **실행하지 않은 예**예요. 클라우드 계정이 있어야 해요. 속성의 이름은 Terraform의 AWS 제공자 문서에서 확인했어요.

| | 누가 노드의 OS를 고치나 | 맞는 때 |
|---|---|---|
| EKS Auto Mode | AWS가 고치고 바꿔요 | 노드를 거의 안 보고 싶을 때 |
| 관리형 노드 그룹 | 새 이미지는 AWS가, **올리는 것은 내가** | 기종과 시점을 정하고 싶을 때 |
| 직접 만든 노드 | 모두 내가 | 특별한 OS나 설정이 필요할 때 |

### 한 곳에 몰리면 한꺼번에 꺼져요

네 개를 켰는데 한 영역에 셋이 몰리면 그 영역이 꺼질 때 하나만 남아요. 고르게 흩어 두라는 말이 **분산 제약**(`topologySpreadConstraints`)이에요. 한쪽 노드가 바쁜 상태에서 두 가지로 올렸어요.

```yaml src=35-spread.sh#spread lines=2-5
- topologyKey: topology.kubernetes.io/zone    # 영역마다 고르게
  maxSkew: 1                                  # 많은 곳과 적은 곳의 차이는 1까지
  whenUnsatisfiable: DoNotSchedule            # 못 지키면 안 켜요
  labelSelector: { matchLabels: { app: with } }
```

```text out=scripts/35-spread lines=1-3
적은 것           zone-a  zone-b  zone-a가 꺼지면 남는 수
아무것도 안 적음  3       1       1
영역마다 고르게   2       2       2
```

`whenUnsatisfiable`이 갈림길이에요. `DoNotSchedule`은 고르게 못 두면 **안 켜요.** 영역 하나가 꺼졌을 때 남은 곳에 더 못 켤 수 있어요. 대여처럼 멈추면 안 되는 앱은 `ScheduleAnyway`로 되도록만 지키는 쪽이 나아요.

### 일부러 깨 봐요: 노드를 나눴는데 옆 지역이 느려요

AI를 다른 Pod로 떼어 놓고 A 지역의 사진 검사를 몰아넣었어요. 그 가운데 **배포까지** 했어요. B 지역은 지도와 점수만 봐요.

```text out=scripts/35-region
AI를 부르는 방법             B 절반  B 95%   B 실패   A: 됨 / 나중에 / 실패  DB 연결 최대
자리 제한 없음, 10초 기다림  5007ms  5019ms  741/875  22 / 0 / 1478          30
Pod마다 자리 넷, 1초         13ms    64ms    0/875    6 / 1494 / 0           24
```

![[if-35-2_상한이_옆_지역을_지켜요.svg]]

자리 제한이 없으면 대여 앱의 스레드가 모두 AI의 답을 기다려요. B 지역의 지도를 그릴 스레드가 남지 않아요. 5초는 시험이 포기한 시간이라, 진짜로는 더 오래 걸렸을 거예요. **AI가 어느 노드에 있는지는 상관없어요.**

**고친 뒤**: AI를 부르는 자리를 Pod마다 넷으로, 기다림을 1초로 막았어요. 넘치면 "나중에 알려 드릴게요"로 답하고 반납은 그대로 끝나요. A의 사진은 거의 모두 "나중에"가 됐어요. AI가 빨라진 것이 아니라 **옆이 안 다치게** 한 거예요.

**그래도 남는 위험**: 자리를 지역마다 나누지 않았어요. A가 넷을 다 쓰면 B의 사진도 "나중에"가 돼요. 급하면 지역마다 자리를 따로 두거나, 사진을 큐에 넣고 뒤에서 처리해요.

### 무엇을 고를까요

| 나누는 깊이 | 막아 주는 것 | 못 막는 것 | 값 |
|---|---|---|---|
| 요청과 한도만 | CPU와 메모리 독차지 | 노드가 통째로 꺼짐 | 거의 없음 |
| **노드 그룹** | 이웃의 부하, 기종이 다름 | 같은 DB와 캐시, 서로 부르기 | 그룹마다 남는 자리 |
| 네임스페이스와 할당량 | 한 팀이 다 쓰는 것 | 노드의 장애 | 거의 없음 |
| 클러스터를 따로 | 컨트롤 플레인의 장애, 업그레이드 | 같은 계정의 할당량, 같은 DB | 클러스터 값, 두 배의 관리 |

이 책은 노드 그룹을 나누고 AI를 부르는 자리에 상한을 두는 것으로 시작해요. 플랫폼과 AI를 나눌 때 함께 정할 것은 이래요.

| 바라는 것 | 처음 정하는 값 | 아직 확인할 것 |
|---|---|---|
| 지도와 대여가 AI의 자원을 뺏기지 않기 | 라벨 + taint + toleration + nodeSelector | DaemonSet이 두 그룹 모두에서 도는지 |
| 한 지역이 몰려도 옆 지역이 쓰기 | 동시에 부르는 수, 1초, 줄의 길이 | DB와 캐시를 함께 쓰는 몫 |
| 노드 하나를 비워도 대여가 되기 | 영역마다 분산, PDB, 여유 자리 | PDB는 갑자기 꺼지는 것을 못 막아요 |
| 비용을 미리 알기 | 그룹마다 최대 수, 최소 0 | 0에서 켜질 때 기다리는 시간 |

> [!example] 실무에서 만나면
> 어느 Pod가 어디에 있고 왜 거기 갔는지 봐요. `AI_NODE`를 바꿔요.
> ```bash
> kubectl get pod -o wide --sort-by=.spec.nodeName
> kubectl get node -L workload,topology.kubernetes.io/zone
> kubectl get node -o custom-columns='이름:.metadata.name,표시:.spec.taints'
> kubectl get pod -A --field-selector spec.nodeName=AI_NODE
> ```
> 플랫폼 앱이 AI 노드에 있으면 taint가 빠진 것이고, AI가 플랫폼 노드에 있으면 nodeSelector가 빠진 것이에요.

### 일곱 질문으로 정리하면

| 질문 | 노드를 나누는 것 |
|---|---|
| **왜 필요한가** | 성질이 다른 일이 한 노드에서 자원을 다퉈서 |
| **푸는 문제** | 다른 기종 쓰기, 이웃의 부하 막기, 비용과 최대 수를 따로 정하기 |
| **안에서 하는 일** | 스케줄러가 taint와 라벨과 분산 조건으로 노드를 걸러요 |
| **없으면 생기는 일** | 사진 검사가 몰리면 지도와 대여까지 느려져요 |
| **쓸 때와 안 쓸 때** | 기종이나 부하의 모양이 크게 다를 때. 작은 앱 여럿은 한 그룹이 싸요 |
| **대안과 대가** | 할당량, 다른 클러스터, 관리형 AI. 나눌수록 빈자리가 늘어요 |
| **고장 나면** | 어느 노드에 있는지, 무엇을 함께 쓰는지, 기다리는 스레드를 봐요 |

### 스스로 확인하기

**핵심 세 문장**

1. toleration은 들어가도 된다는 허락, nodeSelector는 거기로만 가라는 명령이에요.
2. 노드가 나누는 것은 CPU와 메모리예요. 기다림과 DB는 안 나눠요.
3. 부르는 자리와 시간에 상한을 두고 넘치면 기능을 줄여요.

**직접 풀어 보기**: 새 AI 이미지로 바꿨더니 Pod가 모두 Pending이에요. 이벤트에 `untolerated taint`가 있어요. 무엇을 볼까요? 이어서 [[IF_연습문제#^ex-35|연습문제 35]]. 해설은 [[IF_연습문제_해설#^sol-35|해설 35]].

**면접 질문**: "AI 워크로드를 전용 노드로 분리하려면 어떻게 하고, 그것으로 충분합니까?" [[IF_면접_질문#^iv-35|면접 질문 35]]

- 꼬리 질문: toleration만 적으면 어떻게 됩니까?

**다음 장으로**: 앱을 켤 곳은 마련됐어요. 그럼 거기 올릴 이미지는 누가 어떻게 만들까요?

### 출처

- 노드를 고르고 막기: [Taints and Tolerations](https://kubernetes.io/docs/concepts/scheduling-eviction/taint-and-toleration/), [Assigning Pods to Nodes](https://kubernetes.io/docs/concepts/scheduling-eviction/assign-pod-node/), [Topology Spread Constraints](https://kubernetes.io/docs/concepts/scheduling-eviction/topology-spread-constraints/)
- EKS: [노드를 관리하는 세 방식](https://docs.aws.amazon.com/eks/latest/userguide/eks-compute.html), Terraform의 [aws_eks_node_group](https://registry.terraform.io/providers/hashicorp/aws/latest/docs/resources/eks_node_group)
- 실행한 것: `scripts/35-taint`, `scripts/35-spread`, `scripts/35-region`. 관련 실습: [[IF_검증_기록과_참고자료#^f05|F05]], [[IF_검증_기록과_참고자료#^f06|F06]]. **증거의 수준**: 진짜 쿠버네티스 1.35.0(kind)이에요. 세 노드가 CPU 네 개를 나눠 쓰니 AI를 떼어 놓아도 실제로는 같은 컴퓨터예요. 그래서 노드를 나눈 효과의 **크기**는 재지 못했어요. EKS와 노드 그룹은 **미실행**이에요. 확인한 날 2026-12-25.

---

