---
id: "20-12"
title: "Spring Cloud Kubernetes와 클라우드 네이티브"
part: "20 Spring Cloud와 마이크로서비스"
track: "클라우드"
type: chapter
level: 심화
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Cloud 2026.0 (Kubernetes 5.1) · Spring Boot 4.2 (예제는 5.1.1 · Boot 4.2.1 · Fabric8 8.0.0 · k3s v1.34.1에서 실행 확인)"
tags: [spring, spring/cloud]
---

# 20-12. Spring Cloud Kubernetes와 클라우드 네이티브

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 쿠버네티스 위에서는 Spring Cloud의 무엇이 필요 없어지고 무엇이 남을까?
>
> 이 장을 마치면,
> - 겹치는 기능 다섯 가지를 놓고 어느 쪽을 쓸지 정할 수 있어요
> - ConfigMap을 바꿨을 때 **언제, 어디에** 반영되는지 네 가지 방법을 비교할 수 있어요
> - Service가 요청을 고르게 나누지 않는 이유와, 파드가 사라질 때 벌어지는 일을 설명할 수 있어요
> - "대장 뽑기"를 해도 두 대가 동시에 일하는 순간이 있다는 걸 알고 대비해요
>
> ⏱ 45분 · 난이도 🔴 심화 · 선수 지식: [[16-06_컨테이너_이미지와_배포|16-06 Kubernetes 배포]], [[20-05_클라이언트_로드밸런싱|20-05 클라이언트 로드밸런싱]] · 📌 기준 Spring Cloud 2026.0 · Boot 4.2 (확인 2026-12-23)

> **한 줄 요약**: 쿠버네티스가 **서버를 다루는 일**(찾기, 되살리기, 늘리기)을 가져가고, 앱에는 **업무를 알아야 하는 일**(폴백, 멱등, 보상)이 남아요. 그 사이에 겹치는 부분은 단순한 쪽을 고르세요.

🗺 **지금 어디쯤?** `클라우드` › `20 Spring Cloud와 마이크로서비스` › **Kubernetes** — 이 파트에서 배운 부품을 쿠버네티스 위에 올려놓고, 무엇을 빼도 되는지 하나씩 확인해요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 | 카페로 치면 |
|---|---|---|
| **파드(Pod)** | 앱이 도는 가장 작은 단위. 언제든 사라지고 새로 생겨요 | 오늘 출근한 직원 |
| **Service** | 파드 여러 개 앞의 고정된 이름 | "결제 창구" 팻말 |
| **ConfigMap** | 설정값을 담은 물건 | 벽에 붙인 공지 |
| **서비스 계정과 RBAC** | 이 파드가 클러스터에 무엇을 물어봐도 되는지 | 직원별 출입 권한 |
| **Lease** | "지금은 내가 담당"이라고 적는 표 | 당직표 |
| **서비스 메시** | 파드 옆이나 노드에서 통신을 대신 처리하는 층 | 건물에 깔린 전화 교환기 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

Spring Cloud는 2015년에 나왔고, 그때 대부분의 회사는 가상 서버에 앱을 올렸어요. 이름으로 찾기, 설정 나눠 주기, 죽은 서버 빼기를 **앱이 스스로** 해야 했죠.

지금 쿠버네티스로 옮기면서 옛 구조를 그대로 들고 오면 이렇게 돼요.

```text
Eureka 서버 3대      ← 쿠버네티스 DNS와 같은 일
Config Server 2대    ← ConfigMap과 같은 일
                       모든 앱이 뜰 때 이 다섯 대가 먼저 살아 있어야 함
```

같은 일을 하는 장치가 둘이면 **서로 다른 답을 하는 순간**이 생겨요. 쿠버네티스는 "그 파드는 죽었다"고 하는데 Eureka는 아직 살아 있다고 해요. 그래서 "무엇을 넣을까"보다 "무엇을 뺄까"가 먼저예요.

반대로 다 빼는 것도 답이 아니에요. 5절에서 Service만 믿었을 때 요청이 한쪽으로 쏠리는 것을 직접 볼 거예요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 동네 카페 때는 직원이 청소, 경비, 전기까지 다 했어요(Spring Cloud의 부품들). 큰 쇼핑몰에 입점하니 **건물 관리실**(쿠버네티스)이 경비와 청소를 해 줘요. 직원이 경비를 또 서면 낭비예요. 하지만 "원두가 떨어졌으니 라떼 대신 차를 권하기"는 관리실이 못 해요. 그건 카페 일이에요.
>
> **비유와 실제가 다른 점**: 관리실은 전화 한 통이면 부를 수 있지만, 파드가 쿠버네티스에 뭔가 물어보려면 **허락(RBAC)이** 먼저 있어야 해요. 허락이 없을 때 어떤 기능은 앱이 안 뜨고, 어떤 기능은 **조용히 빈손으로** 떠요(5.3).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 겹치는 것과 남는 것

| 일 | 쿠버네티스 | Spring Cloud | 추천 |
|---|---|---|---|
| 이름으로 찾기 | Service + DNS | Eureka, `DiscoveryClient` | **쿠버네티스** |
| 나눠 보내기 | Service. **연결** 단위 | LoadBalancer. **요청** 단위 | 대부분 Service. 쏠림이 문제면 LoadBalancer나 메시 |
| 설정 | ConfigMap, Secret | Config Server | 쿠버네티스 안에만 있으면 ConfigMap |
| 죽으면 되살리기, 늘리기 | 프로브, HPA | 없음 | **쿠버네티스** |
| 입구 | Ingress, Gateway API | Gateway | 단순하면 앞쪽, 코드가 필요하면 뒤쪽([[20-06_API_게이트웨이\|20-06]]) |
| 끊기와 재시도 | 없음(메시에 일부) | Circuit Breaker | **Spring Cloud** |
| 폴백, 보상, 멱등 | 못 함 | 내 코드 | **내 코드** |
| 한 대만 일하기 | Lease라는 재료 | 리더 선출 | 5.5 |

### 4.2 Spring Cloud Kubernetes는 다리예요

이름이 비슷해서 헷갈리지만, 쿠버네티스를 **대신하는** 게 아니라 쿠버네티스가 이미 아는 것을 스프링의 모양으로 **읽어 오는** 라이브러리예요.

```mermaid
flowchart LR
  subgraph 앱
    D["DiscoveryClient"]
    P["Environment"]
    L["StartLeadingEvent"]
  end
  D -- "파드 목록 구독" --> A[("쿠버네티스 API 서버")]
  P -- "ConfigMap 구독" --> A
  L -- "Lease 갱신" --> A
```

화살표가 모두 **API 서버**로 가죠. 그래서 이 라이브러리의 기능은 전부 권한이 필요해요. 반대로 Service DNS, 환경 변수, 볼륨 마운트는 API 서버를 몰라도 되니 권한이 필요 없어요.

### 4.3 두 가지 시작 의존성

| 이름에 들어간 말 | 안에서 쓰는 클라이언트 |
|---|---|
| `fabric8` | Fabric8 Kubernetes Client |
| `client` | 쿠버네티스 공식 Java Client |

기능은 거의 같아요. 이미 쓰는 쪽을 고르고 **섞지만 않으면** 돼요. 이 장은 `fabric8`로 실행했어요.

---

## 5. 🟡 코드로 보기

클러스터 하나에 결제 파드 3개와 주문 파드를 띄우고 실험했어요.

### 5.1 Service는 정말 고르게 나눌까 (실행 확인)

주문이 결제를 300번 연달아 불렀어요.

```java
RestClient viaService = builder.baseUrl("http://payment:8080").build();   // 쿠버네티스 Service
RestClient viaLb      = loadBalanced.baseUrl("http://payment").build();   // Spring Cloud LoadBalancer
```

```text
Service       f466j=100   mk6mb=200   jk7mm=0
LoadBalancer  f466j=100   mk6mb=100   jk7mm=100
```

Service 쪽은 한 파드가 **하나도 못 받았어요**. Service는 **연결을 맺을 때** 파드를 고르고, 앱은 연결을 재사용하기 때문이에요. 숫자가 100의 배수인 것도 이유가 있어요. 받는 쪽 톰캣이 한 연결로 100번 받으면 연결을 닫아 주거든요(`server.tomcat.max-keep-alive-requests` 기본값). 그래서 100번마다 다시 뽑기를 해요.

HTTP/1.1과 톰캣이라면 시간이 지나며 어느 정도 섞여요. **gRPC처럼 연결 하나를 며칠씩 쓰면** 섞일 기회가 없어요. 파드를 늘려도 새 파드가 놀아요.

### 5.2 파드 하나가 사라질 때 (실행 확인)

1초에 180번씩 부르는 중에 결제 파드 하나를 지웠어요(제한 시간: 연결 0.5초, 읽기 2초).

| 방법 | 지운 뒤 | 실패 |
|---|---|---|
| Service | 초당 180번 그대로 | 0 |
| LoadBalancer 기본값 | **초당 약 20번으로 떨어져 30초 가까이** | 0 |
| LoadBalancer + 목록 캐시 끄기 | 곧바로 회복. 새 파드도 똑같이 나눠 받음 | 0 |

가운데 줄이 함정이에요. LoadBalancer는 파드 목록을 **35초 동안 기억**해요. 사라진 파드의 주소는 거절도 없이 **아무 대답이 없어요**. 그래서 세 번에 한 번꼴로 0.5초를 기다린 뒤 다른 파드로 다시 가요. 실패는 안 났지만 9배 느려졌어요.

연결 제한 시간을 안 정했을 때는 더 나빴어요. 46초짜리 실험이 **100초가 지나도 끝나지 않았어요**.

쿠버네티스에서는 캐시를 끄는 게 나아요.

```yaml
spring:
  cloud.loadbalancer.cache.enabled: false     # 파드 목록은 이미 실시간으로 받고 있어요(8절)
  http.clients: { connect-timeout: 500ms, read-timeout: 2s }
```

### 5.3 권한이 없으면 (실행 확인)

| 기능 | 권한이 없을 때 |
|---|---|
| 디스커버리 | 앱이 **안 떠요**. `services is forbidden: User "system:serviceaccount:default:order" cannot list …` |
| 설정 변경 감시(`reload`) | 앱이 **안 떠요** |
| `spring.config.import=kubernetes:` 만 | **떠요. 값은 코드의 기본값**이고 경고도 없었어요 |

마지막 줄을 조심하세요. `spring.cloud.kubernetes.config.fail-fast`의 기본값이 `false`예요. [[20-11_Spring_Cloud_Vault|20-11]]의 Vault와 같은 이야기죠. 켜 두세요.

```yaml
kind: Role
rules:
  - apiGroups: [""]
    resources: [configmaps, services, endpoints, pods]
    verbs: [get, list, watch]                  # secrets는 정말 필요할 때만
```

### 5.4 ConfigMap을 바꾸면 언제 반영될까 (실행 확인)

"영업합니다"를 "오늘 휴무"로 바꾸고 네 곳을 지켜봤어요.

| 받는 방법 | 바뀐 때 |
|---|---|
| 환경 변수(`configMapKeyRef`) | **안 바뀜.** 파드를 새로 띄워야 해요 |
| 볼륨으로 마운트한 **파일** | 63초 뒤 |
| 그 파일을 `configtree:`로 읽은 속성 | **안 바뀜.** 파일은 바뀌었지만 스프링은 뜰 때 한 번만 읽어요 |
| `kubernetes:` + `reload.enabled=true` | **0.5초 뒤** |

빠른 게 늘 좋은 건 아니에요. 0.5초 만에 **모든 파드가 한꺼번에** 바뀐다는 건, 틀린 값도 0.5초 만에 전부 퍼진다는 뜻이에요. 그래서 대부분의 팀에 권하는 방법은 오히려 평범해요.

```bash
kubectl rollout restart deployment/order     # 하나씩 새로 띄우며 검사. 이상하면 멈춰요
```

ConfigMap 이름에 내용의 해시를 붙이는 도구(Kustomize의 `configMapGenerator`)를 쓰면 값이 바뀔 때 이게 저절로 일어나요. 되돌리기도 쉬워요. 실시간 반영은 기능 스위치처럼 **정말 필요한 값 몇 개**에만 쓰세요.

### 5.5 한 대만 일하기: 리더 선출 (실행 확인)

정산 배치를 파드 두 개에 올렸지만 한 대만 돌아야 해요.

```yaml
spring.cloud.kubernetes.leader.election.enabled: true
```

```java
private volatile boolean leading;

@EventListener void started(StartLeadingEvent e) { leading = true; }
@EventListener void stopped(StopLeadingEvent e)  { leading = false; }
```

대장에게 세 가지 일을 일으켰어요.

| 일 | 다음 대장이 나올 때까지 |
|---|---|
| 정상 종료(배포) | **2.4초.** 떠나면서 당직표를 비워 줘요 |
| 갑자기 죽음(`kill -9`) | 18초. 표의 유효 시간(15초)이 지나야 해요 |
| 잠깐 멈춤(24초) | 14초 |

세 번째의 기록을 자세히 볼게요. 긴 GC나 서버가 얼어붙은 상황을 흉내 내 옛 대장을 멈췄다 깨웠어요.

```text
08:10:19.0  5h747(대장)을 멈춤
08:10:33.5  gwr7t 👑 대장이 됨, 정산 시작
08:10:43.1  5h747을 깨움
08:10:43.17 5h747 정산 작업        ← ⚠ 대장이 아닌데 일했어요
08:10:43.20 5h747 대장에서 내려옴
```

깨어난 옛 대장은 자기가 잠들었던 걸 몰라요. `leading`이 여전히 `true`라 **한 번 더 일하고 나서야** 내려왔어요. 코드가 틀린 게 아니에요. 이 방식의 본래 한계예요.

> [!example] 🧪 직접 해보기
> k3s나 kind로 클러스터를 띄우고 `kill -STOP`과 `kill -CONT`로 따라 해 보세요. `lease-duration`을 5초로 줄이면 무엇이 좋아지고 무엇이 나빠지나요?

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "쿠버네티스에 올리면 Spring Cloud는 필요 없다"
> **왜 그렇게 생각하기 쉬울까?** 디스커버리와 설정이 겹치니까요.
> ✅ **사실**: 겹치는 건 그 둘과 일부 라우팅이에요. 결제가 느릴 때 끊고 대신 답하는 일([[20-07_서킷_브레이커|20-07]])은 쿠버네티스에 없어요. Spring Cloud는 통째로 쓰거나 버리는 게 아니라 부품이에요.

> [!failure] ❌ 오해 2: "리더 선출을 하면 절대 두 대가 동시에 일하지 않는다"
> **왜 그렇게 생각하기 쉬울까?** 대장은 한 명이니까요.
> ✅ **사실**: 당직표에는 한 명이지만 **자기가 대장이라고 믿는** 파드는 잠깐 둘일 수 있어요(5.5). 리더 선출은 "대체로 한 대"를 만들어 낭비를 줄이는 도구예요. **틀리면 안 되는 일**은 DB의 유니크 제약이나 조건부 갱신으로 막아야 해요.

> [!failure] ❌ 오해 3: "서비스 메시를 깔면 코드의 서킷 브레이커를 지워도 된다"
> **왜 그렇게 생각하기 쉬울까?** Istio도 재시도와 이상 파드 빼기를 해요.
> ✅ **사실**: 메시는 HTTP 겉모습만 봐요. "재고를 모르면 주문을 받되 '확인 중'으로"를 결정하지 못해요. 그리고 **양쪽에서 재시도하면 곱해져요**. 3번씩이면 9번이에요. 재시도는 한 층에서만 해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 문서의 권한을 그대로 썼는데 대장이 사라진다
> **증상**: 처음엔 대장이 잘 뽑혔는데 12초 뒤 내려오고, 그 뒤로 **아무도 대장이 되지 못해요**. 배치가 영영 안 돌아요.
> **원인**: 레퍼런스의 예시 권한은 `get, update, create`인데, Fabric8 8.0은 표를 고칠 때 **`PATCH`를** 보내요. 로그에 `leases … is forbidden`이 2초마다 쌓여요(실행 확인).
> **해결**: `leases`의 `verbs`에 **`patch`를 추가**해요. 그리고 "대장이 있는가"를 알림으로 걸어요. 일을 안 하는 배치는 오류를 내지 않으니까요.

> [!warning] ⚠️ 함정 2: 개발자 노트북에서 앱이 클러스터에 붙는다
> **증상**: 로컬에서 띄웠을 뿐인데 운영 클러스터의 설정을 읽어요.
> **원인**: `spring.main.cloud-platform=kubernetes`를 로컬에도 켰고, `~/.kube/config`가 운영을 가리켜요.
> **해결**: 이 속성은 직접 켜지 않아요. 파드 안에서는 자동으로 알아채고 `kubernetes` 프로필도 저절로 켜져요.

> [!warning] ⚠️ 함정 3: 모든 파드가 API 서버를 두드린다
> **증상**: 파드 수백 개가 다시 뜨는 날 API 서버가 느려지고, 그 바람에 배포와 자동 확장도 느려져요.
> **원인**: 디스커버리와 설정 감시가 파드마다 구독을 하나씩 열어요.
> **해결**: 환경 변수나 볼륨처럼 **kubelet이 날라 주는 방법**을 먼저 써요. API 서버에 직접 묻는 기능은 그게 꼭 필요한 서비스에만 넣어요.

### 선택 가이드

```mermaid
flowchart TD
  A{"모든 서비스가<br/>쿠버네티스 안에?"} -- 아니오 --> B["Eureka나 Consul, Config Server를<br/>옮기는 동안 유지"]
  A -- 예 --> C{"gRPC나 연결을<br/>오래 쓰는 호출?"}
  C -- 예 --> D["LoadBalancer(파드 모드)<br/>또는 서비스 메시"]
  C -- 아니오 --> E["Service + ConfigMap<br/>+ Circuit Breaker"]
  E --> F{"설정을 배포 없이<br/>바꿔야 하나?"}
  F -- "몇 개만" --> G["Spring Cloud Kubernetes Config"]
  F -- 아니오 --> H["이걸로 끝. 가장 흔한 답"]
```

서비스 메시는 언제 쓸까요? 서비스가 수십 개이고, **여러 언어**로 되어 있고, 서비스 사이 암호화(mTLS)를 앱 수정 없이 걸어야 할 때예요. 서비스 다섯 개짜리 자바 팀에는 운영할 것이 더 늘어날 뿐이에요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 캐시를 꺼도 되는 이유 (펼치기)
> `Fabric8DiscoveryClient`의 생성자는 `Lister`와 `SharedIndexInformer`를 받아요.
> ```java
> public Fabric8DiscoveryClient(KubernetesClient client, List<Lister<Service>> serviceListers,
>         List<Lister<Endpoints>> endpointsListers, List<SharedIndexInformer<Service>> serviceInformers, …)
> ```
> 인포머는 처음에 목록을 한 번 받고, 그 뒤로는 **바뀐 것만** 밀어 받아 메모리에 갖고 있어요. `getInstances()`는 그 메모리를 읽을 뿐 네트워크를 타지 않아요. 그 위에 LoadBalancer가 35초짜리 사본을 **한 겹 더** 얹으니, 최신 정보를 갖고 있으면서 옛것을 쓰는 꼴이었어요.
>
> 📁 `spring-cloud-kubernetes-fabric8-discovery/.../Fabric8DiscoveryClient.java`

> [!info]- 🔬 소스 코드로 확인 2 — 대장이 되는 조건 (펼치기)
> ```java
> protected final boolean canBecomeLeader(LeaderElectionRecord record) {
>     return … || now().isAfter(record.getRenewTime().plus(record.getLeaseDuration()));
> }
> ```
> 다른 파드가 볼 수 있는 건 "마지막 갱신 시각"뿐이에요. 옛 대장이 죽었는지 자는지 **구별할 방법이 없어요**. 그래서 15초를 기다리고, 그래서 깨어난 옛 대장과 겹쳐요. 기본값은 유효 15초, 갱신 포기 10초, 시도 간격 2초예요. 10초가 15초보다 짧은 건 "남이 대장이 되기 전에 내가 먼저 내려오려고"인데, 프로세스가 통째로 멈추면 그 시계도 함께 멈춰요.
>
> 고칠 때 `.patch(PatchContext.of(PatchType.JSON_MERGE))`를 쓰는 것도 여기서 확인했어요. 함정 1의 원인이에요.
>
> 📁 `kubernetes-client-api` 8.0.0 — `LeaderElector.java`, `ResourceLock.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 어떻게 바뀌어 왔나
> | 버전 | 바뀐 것 |
> |---|---|
> | 2020.0 (Kubernetes 2.0) | 공통 모듈 분리. 앱 안의 `reload`를 폐기 예정으로 표시하고 Configuration Watcher(따로 띄우는 컨트롤러)를 권함 |
> | 2022.0 (3.0) | `spring.cloud.kubernetes.enabled` 제거. Boot의 플랫폼 감지를 사용. 권한에 `list` 필요 |
> | 그 뒤 | `Lease` 기반의 새 리더 선출. 문서는 앞으로 기본이 될 방식이라고 소개해요 |
> | 2026.0 (5.1) | Fabric8 8.0, Java Client 27. Configuration Watcher를 여러 대로 |

> [!quote] 📜 설계 이야기 — 라이브러리에서 플랫폼으로
> 넷플릭스가 Eureka와 Hystrix를 만들 때는 아래층에 아무것도 없었어요. 그래서 모든 앱이 라이브러리를 품었어요. 쿠버네티스는 그중 **앱을 몰라도 되는 일**을 아래로 내렸고, 서비스 메시는 통신까지 내리려 해요. 새 기능이 나올 때마다 물어볼 질문은 하나예요. "**이 결정에 업무 지식이 필요한가?**" 필요 없으면 아래로 내려갈 운명이고, 필요하면 끝까지 내 코드에 남아요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 디스커버리와 되살리기는 쿠버네티스, 끊기와 폴백은 앱.
> - Service는 **연결**을 나누고 LoadBalancer는 **요청**을 나눠요.
> - LoadBalancer를 쿠버네티스에서 쓰면 캐시를 끄고 연결 제한 시간을 꼭 정해요.
> - ConfigMap: 환경 변수는 그대로, 파일은 1분쯤, `kubernetes:` 감시는 즉시. 기본은 롤링 재시작이에요.
> - 권한이 없으면 조용히 기본값. `fail-fast`를 켜요.
> - 대장은 한 명이지만, 자기가 대장이라고 믿는 파드는 둘일 수 있어요.
> - 🔑 **한 문장 암기**: "**업무를 몰라도 되는 일은 플랫폼에, 알아야 하는 일은 코드에.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[16-06_컨테이너_이미지와_배포|16-06 컨테이너와 Kubernetes 배포]], [[20-04_서비스_디스커버리|20-04 서비스 디스커버리]], [[20-05_클라이언트_로드밸런싱|20-05 클라이언트 로드밸런싱]]
- 이 장과 이어지는 개념: [[18-08_배치_운영|18-08 배치 운영]], [[22-07_무중단_배포|22-07 무중단 배포]], [[20-13_서버리스와_Spring_Cloud_Function|20-13 서버리스]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** gRPC로 부르는 추천 서비스가 바빠서 파드를 3개에서 10개로 늘렸어요. CPU 그래프를 보니 원래 3개만 여전히 100%예요. 왜일까요? 두 가지 해결책은?

> [!success]- 정답과 해설
> gRPC는 HTTP/2 연결 하나로 모든 요청을 보내고 오래 유지해요. Service는 연결할 때만 고르니 새 파드에는 갈 일이 없어요. ① 부르는 쪽에서 요청 단위로 나눠요(LoadBalancer의 파드 모드, gRPC의 클라이언트 로드밸런싱, 서비스 메시). ② 받는 쪽에서 연결의 최대 수명을 정해 주기적으로 끊어요. ②가 간단하고 ①이 고르게 나뉘어요.

**문제 2. (설계)** 매일 새벽 2시에 포인트를 지급하는 작업이 있어요. 파드는 세 개예요. 리더 선출과 쿠버네티스 `CronJob` 중 무엇이 나을까요? 두 번 지급을 어떻게 막나요?

> [!success]- 정답과 해설
> 하루 한 번이면 **`CronJob`이** 단순해요. 웹 앱과 자원을 다투지 않고 실패 기록도 남아요. 리더 선출은 "늘 누군가 한 명이 계속 지켜봐야 하는" 일에 맞아요. 어느 쪽이든 **두 번 돌 수 있다**고 생각해야 해요. CronJob도 드물게 두 번 만들 수 있다고 공식 문서가 말해요. `(지급일, 회원)`에 유니크 제약을 걸면 몇 번 돌아도 한 번만 지급돼요([[18-08_배치_운영|18-08]]).

**문제 3. (디버깅)** 배포할 때마다 주문 API의 p99가 30초쯤 치솟았다 돌아와요. 오류는 없어요. `@LoadBalanced`와 Spring Cloud Kubernetes를 쓰고 있어요. 무엇을 확인할까요?

> [!success]- 정답과 해설
> 30초라는 길이가 힌트예요. LoadBalancer의 목록 캐시(35초)가 사라진 파드를 계속 고르고 있어요. 오류가 없는 건 GET 재시도 덕분이에요. `spring.cloud.loadbalancer.cache.enabled=false`로 끄고, `connect-timeout`이 짧은지 봐요. 그리고 물어보세요. 요청 단위 분배가 정말 필요한가요? 아니라면 `@LoadBalanced`를 떼고 Service를 쓰는 게 제일 간단해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 쿠버네티스 환경에서 Eureka가 필요한가요?
> 모든 서비스가 클러스터 안에 있다면 보통 필요하지 않습니다. Service와 DNS가 이름 해석을 제공하고, 준비 상태 프로브로 비정상 파드를 제외합니다. 이중 레지스트리는 상태 불일치를 만듭니다. 가상 서버와 섞여 있는 이전 기간에는 유지할 이유가 있습니다.

> [!question]- Q. Kubernetes Service의 로드밸런싱 한계는 무엇인가요?
> 연결을 맺을 때 대상을 정하므로 연결을 재사용하는 HTTP 킵얼라이브, HTTP/2, gRPC에서는 요청이 고르게 분산되지 않습니다. 요청 단위 분산이 필요하면 클라이언트 로드밸런싱이나 서비스 메시를 사용하고, 서버에서 연결 수명을 제한하는 방법도 있습니다.
> ↳ **꼬리 질문**: 클라이언트 로드밸런싱의 주의점은요? → 인스턴스 목록 캐시가 오래되면 사라진 파드로 계속 연결을 시도합니다. 캐시를 줄이고 연결 제한 시간을 짧게 둡니다.

> [!question]- Q. 리더 선출이 단일 실행을 보장하나요?
> 보장하지 않습니다. 임대 시간 기반이므로 기존 리더가 GC나 네트워크 문제로 멈췄다가 재개되면 잠시 두 인스턴스가 자신을 리더로 인식할 수 있습니다. 중복이 허용되지 않는 작업은 유니크 제약, 조건부 갱신, 펜싱 토큰으로 저장소에서 막아야 합니다.

> [!question]- Q. ConfigMap 변경을 애플리케이션에 어떻게 반영하나요?
> 환경 변수는 파드를 재시작해야 하고, 볼륨 파일은 수십 초 뒤 바뀌지만 애플리케이션이 다시 읽어야 합니다. Spring Cloud Kubernetes는 API를 감시해 즉시 반영할 수 있습니다. 일반적으로는 검증과 롤백이 쉬운 롤링 재시작을 기본으로 합니다.

---

## ✅ 셀프 체크

- [ ] 우리 클러스터에서 쿠버네티스와 같은 일을 하는 부품을 찾아봤다
- [ ] 파드별 요청 수를 그래프로 보고 쏠림을 확인했다
- [ ] 모든 HTTP 클라이언트에 연결 제한 시간이 있다
- [ ] 리더가 하는 일이 두 번 실행돼도 안전하다
- [ ] 서비스 계정에 필요한 권한만 있다

## 📚 참고 자료

- [Spring Cloud Kubernetes](https://docs.spring.io/spring-cloud-kubernetes/reference/) (Leader Election, PropertySource Reload, LoadBalancer) · [Kubernetes: Service](https://kubernetes.io/docs/concepts/services-networking/service/) · [Kubernetes: CronJob 한계](https://kubernetes.io/docs/concepts/workloads/controllers/cron-jobs/#cron-job-limitations)
- 소스 대조: `spring-cloud-kubernetes-fabric8-discovery` 5.1.1 — `Fabric8DiscoveryClient` · `spring-cloud-kubernetes-fabric8-config` 5.1.1 — `Fabric8EventBasedConfigMapChangeDetector` · `kubernetes-client-api` 8.0.0 — `LeaderElector`, `ResourceLock` · `spring-cloud-kubernetes-commons` 5.1.1의 설정 메타데이터
- 실행 확인: 컨테이너로 띄운 k3s 한 대에서 Service와 LoadBalancer의 분배, 파드를 지웠을 때 세 가지, 권한이 없을 때 세 가지, ConfigMap 반영 시간 네 가지, 리더의 정상 종료와 강제 종료와 일시 정지, `patch` 권한 누락
- 실행하지 않은 것: Istio, Configuration Watcher, 공식 Java Client 쪽 스타터, 노드가 여러 대인 클러스터, gRPC의 연결 쏠림(HTTP/1.1 결과와 동작 원리에서 끌어냈어요)

---

⬅️ 이전: [[20-11_Spring_Cloud_Vault|20-11 시크릿 관리]] · 🗺 [[20-00_Spring_Cloud_개요|파트 지도]] · ➡️ 다음: [[20-13_서버리스와_Spring_Cloud_Function|20-13 서버리스와 Spring Cloud Function]]
