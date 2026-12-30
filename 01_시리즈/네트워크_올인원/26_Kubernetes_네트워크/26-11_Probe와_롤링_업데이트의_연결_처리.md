---
id: "26-11"
title: "Probe와 롤링 업데이트의 연결 처리"
part: "26 Kubernetes 네트워크"
status: 초안
verified: 2026-12-25
lab: "k3s v1.37.4(Kubernetes 1.37), Spring Boot 4.2.1, JDK 25"
tags: [network]
aliases: [Probe, Readiness Probe, Liveness Probe, Startup Probe, 롤링 업데이트, 무중단 배포, maxSurge, maxUnavailable, Pod readiness gate]
---

# 26-11. Probe와 롤링 업데이트의 연결 처리

**쿠버네티스는 "배포 성공, 3초"라고 했는데, 그동안 손님의 요청은 열에 넷이 실패했어요. 왜일까요?**

> **한 문장 답**: 쿠버네티스는 **프로그램이 시작됐는지만** 봤어요. 손님을 받을 수 있는지, 이제 그만 보내도 되는지는 우리가 알려 줘야 해요.

![[네트워크_26-11_대표.svg]]

**기억할 세 줄**

1. **readiness**가 있어야 새 앱이 준비된 뒤에 옛 앱을 꺼요.
2. 끌 때는 **몇 초 늦춰요.** 목록에서 빠졌다는 소식이 퍼질 시간이 필요해요.
3. **liveness**에는 DB를 넣지 않아요. DB가 아프면 멀쩡한 앱이 모두 다시 켜져요.

## 0. 학습 정보

- **목표**
  - 세 가지 확인이 실패했을 때 무슨 일이 생기는지 갈라요.
  - 배포 중 실패를 818건에서 0건으로 줄이는 설정을 하나씩 더해 봐요.
  - 연결을 쥐고 있는 손님이 왜 따로 문제인지 알아요.
- **선행 지식**: [[18-11_Graceful_Shutdown|18-11 Graceful Shutdown]], [[26-05_Service의_종류|26-05 Service의 종류]], [[26-06_kube-proxy의_동작_방식|26-06 kube-proxy의 동작 방식]]
- **난이도**: 보통
- **관련 장**: [[20-05_Health_Check와_Failover|20-05 Health Check와 Failover]], [[20-06_Sticky_Session과_Connection_Draining|20-06 Sticky Session과 Connection Draining]], [[18-08_HTTP_커넥션_풀|18-08 HTTP 커넥션 풀]], [[26-12_HPA와_연결_수|26-12 HPA와 연결 수]], [[30-08_장애_Connection_Reset|30-08 장애 Connection Reset]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 세 가지 확인 | 2 | 5 | 5 | 5 | 5 |
| 켤 때의 실패 | 2 | 5 | 5 | 4 | 5 |
| 끌 때의 실패 | 3 | 5 | 5 | 5 | 5 |
| 쥐고 있던 연결 | 4 | 5 | 4 | 3 | 5 |

## 1. 한 문장 정의

- **Probe**는 노드의 관리자(kubelet)가 컨테이너에 주기적으로 던지는 질문이에요. 대부분 HTTP 요청 하나예요.
- **롤링 업데이트**(rolling update)는 새 Pod을 하나 켜고 옛 Pod을 하나 끄기를 되풀이하는 배포예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 교대하는 계산대
> 새 직원이 **계산기를 켜고 "준비됐어요"라고 말한 뒤에** 옛 직원이 떠나야 해요. 옛 직원은 "이 줄은 마감이에요" 팻말을 세우고, 이미 줄을 서던 손님까지는 받고 떠나요.

**비유와 다른 점**: 손님은 팻말을 못 봐요. 어느 계산대가 열렸는지 적은 **목록**을 보고 오는데, 노드마다 가진 목록이 조금 늦게 바뀌어요.

## 3. 등장 배경

앱을 끄고 켜는 일은 프로그램이 저절로 하게 됐지만, 앱이 **언제 준비되는지**는 앱마다 달라요. 우리 스프링 부트 앱은 프로그램이 시작되고 5초쯤 뒤에야 답을 해요. 그 5초를 쿠버네티스에게 알려 줄 약속이 필요했어요.

앱이 꺼질 때 스스로 하는 일은 [[18-11_Graceful_Shutdown|18-11 Graceful Shutdown]]에서 봤어요. 여기서는 쿠버네티스 쪽을 봐요.

## 4. 핵심 개념

### 4.1 세 가지 확인은 실패했을 때 하는 일이 달라요

![[네트워크_26-11_세_확인.svg]]

| | 언제 묻나요 | 스프링 부트의 주소 |
|---|---|---|
| startup | 켜질 때만. 통과할 때까지 나머지 둘은 안 물어요 | `/actuator/health/liveness` |
| liveness | 계속 | `/actuator/health/liveness` |
| readiness | 계속 | `/actuator/health/readiness` |

기본값은 10초마다, 1초 안에 답해야 하고, 3번 이어서 실패하면 실패예요. 아무 확인도 안 적으면 **늘 성공한 것으로** 쳐요.

### 4.2 켤 때: readiness가 없으면 빈 앱에게 보내요

아무 확인 없이 앱 셋을 새 판으로 바꿨어요. 초당 100건을 부르면서요.

| | 교체에 걸린 시간 | 실패 |
|---|---|---|
| 확인 없음 | **3초** | 2,000건 중 **818건** |
| readiness 있음 | 17초 | 3,200건 중 85건 |

확인이 없으면 자바가 시작된 순간 "준비됨"이에요. 3초 만에 옛 앱 셋을 모두 껐고, 새 앱은 아무도 답을 못 했어요. **5초 동안은 100건이 100건 모두 실패**했어요.

readiness를 더하면 새 앱이 200을 답한 뒤에 옛 앱을 하나 꺼요. 느려진 것이 아니라 **기다린 것**이에요.

```yaml
readinessProbe:
  httpGet: { path: /actuator/health/readiness, port: 8080 }
  periodSeconds: 1
```

### 4.3 끌 때: 목록에서 빠진 소식이 신호보다 늦어요

남은 85건은 끄는 쪽에서 났어요. Pod을 지우면 두 가지가 **동시에** 시작돼요. 앱에는 끄라는 신호(SIGTERM)가 가고, 모든 노드에는 목록이 바뀌었다는 소식이 가요.

![[네트워크_26-11_두_소식.svg]]

앱은 0.5초도 안 돼 꺼졌는데, 노드의 규칙은 1초에서 2초 뒤에 바뀌었어요. 그 사이의 새 요청은 거부되거나, Pod의 주소가 이미 사라져서 **시간 초과**가 됐어요.

신호를 5초 늦추면(`preStop`) 소식이 먼저 퍼져요. 다섯 번 배포한 요청 14,200건이 **모두 성공**했어요.

```yaml
lifecycle:
  preStop: { sleep: { seconds: 5 } }
```

**주의**: `terminationGracePeriodSeconds`(기본 30초)는 이 5초까지 세요. 앱이 마무리할 시간은 25초만 남아요.

> [!note]- 더 깊이: 배포가 끝났는데 2분 동안 더 실패해요
> 85건이 실패한 배포 바로 뒤에, 이번에는 5초를 늦춘 배포를 했어요. 그런데 2,600건 중 35건이 시간 초과였어요. Pod이 꺼지는 때와 상관없이 흩어져서요.
>
> 부르는 쪽 노드의 연결 추적([[07-03_연결_추적|07-03 연결 추적]])을 세어 보니, **없어진 Pod**으로 가던 기록이 3천 개 넘게 남아 있었어요.
>
> | 기록의 상태 | 살아 있는 Pod | 없어진 Pod |
> |---|--:|--:|
> | `SYN_SENT` (답을 못 받음) | 0 | 54 |
> | `TIME_WAIT` (끝난 연결) | 36 | 3,211 |
>
> 새 연결이 같은 출발 포트를 쓰면 옛 기록을 따라 없어진 Pod으로 갈 수 있어요. 기록을 지우고 같은 배포를 되풀이하니 0건이었어요. 두 상태의 기록은 리눅스의 기본값으로 2분 동안 남아요. **실패한 배포의 흔적은 배포보다 오래가요.**

### 4.4 쥐고 있던 연결에는 소식이 안 가요

연결을 다시 쓰는 손님으로 바꿔 불렀더니, 5초를 늦춰도 5건에서 7건이 **답 없이 끊겼어요.**

서비스의 목록은 **새 연결**을 어디로 보낼지만 정해요. 이미 맺은 연결은 옛 Pod에 그대로 붙어 있고, 앱이 꺼질 때 함께 끊겨요. 서비스를 거쳐 앱끼리 부르는 경우가 모두 그래요([[18-08_HTTP_커넥션_풀|18-08 HTTP 커넥션 풀]]).

앱이 "이 연결은 그만 써 주세요"를 말해 주면 돼요. 5초 동안 모든 답에 `Connection: close`를 붙였더니 5,400건이 **모두 성공**했어요.

| 끄기 전 5초 동안 | 새 연결만 쓰는 손님 | 연결을 쥐는 손님 |
|---|---|---|
| 아무것도 안 함(바로 꺼짐) | 85건 실패 | 13건 실패 |
| 기다리기만 함 | 0건 | **5건에서 7건 실패** |
| 기다리며 `Connection: close` | 재지 않았어요 | 0건 |

### 4.5 liveness는 "다시 켜면 나을 병"에만 써요

liveness에 DB 연결 확인을 넣고 DB를 껐어요.

![[네트워크_26-11_함께_꺼짐.svg]]

앱은 멀쩡했는데 셋이 **한꺼번에** 다시 켜졌어요. DB를 안 쓰는 요청까지 1,700건 중 265건이 실패했어요. DB가 돌아올 때까지 이 일이 되풀이되고, 돌아온 DB에는 모든 앱의 새 연결이 한꺼번에 몰려요.

- **liveness**: 다시 켜면 풀리는 앱 안의 문제만 넣어요. 스프링 부트의 기본값은 DB를 안 봐요.
- **readiness**: 공유하는 DB를 넣으면 모두가 함께 목록에서 빠져요. 그 앱만의 준비(캐시 채우기)에 써요.

> [!note]- 더 깊이: 켜지는 중인데 포기하는 liveness
> 1초마다 물어 3번 실패하면 끄게 하고 startup은 안 적었어요. 앱이 켜지는 데 5초쯤 걸리니 다 켜지기 전에 다시 켜져요. 27초 만에 `CrashLoopBackOff`가 됐어요.
>
> 이때 옛 앱도 셋 중 둘이 꺼졌어요. 새 앱이 꺼지기 직전에 잠깐 "준비됨"이 돼서, 쿠버네티스가 다음 옛 앱을 꺼 버린 거예요. `minReadySeconds`를 적으면 준비된 채로 그 시간을 버텨야 인정해요.
>
> startup을 더하면 나아요. 1초마다 60번까지, 곧 60초를 기다려요. 평소에 늘 몇 초면 켜져도, 노드가 바쁠 때는 몇 배로 늘어나니 넉넉히 줘요.

## 5. 내부 구조

- **kubelet**: 그 노드의 컨테이너에 직접 물어요. 서비스를 안 거치고 Pod의 주소로 가요.
- **EndpointSlice**: 서비스의 목록이에요. Pod마다 `ready`(보내도 됨), `serving`(답할 수 있음), `terminating`(꺼지는 중)을 적어요.
- **Deployment**: `maxSurge`(더 켜도 되는 수)와 `maxUnavailable`(모자라도 되는 수) 안에서 바꿔요. 기본은 둘 다 25%예요.

**계산(동시에 바꾸는 수)**: 앱이 3개면 더 켜는 수는 0.75를 올려 1개, 모자라도 되는 수는 0.75를 버려 0개예요. 그래서 늘 3개가 답하고, 하나씩 바뀌어요. 앱이 10개면 3개를 더 켜고 2개까지 모자라도 돼요.

## 6. 내부 동작 원리

앱 하나가 바뀌는 동안이에요.

1. 새 Pod이 켜지고 목록에 `ready` 없이 올라요. 아직 아무도 안 보내요.
2. kubelet이 묻고, 앱이 200을 답하면 `ready`가 붙어요. 모든 노드가 새 규칙을 적어요.
3. Deployment가 옛 Pod을 지워 달라고 해요. 목록에서 `ready`가 떨어지고 `terminating`이 붙어요.
4. 같은 때 옛 Pod의 노드에서는 `preStop`이 5초를 세요. 그동안 온 요청에는 그대로 답해요.
5. 5초 뒤 SIGTERM이 가요. 앱은 하던 요청을 마치고 꺼져요.
6. 30초가 지나도 안 꺼지면 강제로 끝내요.

## 7. 시각화

```mermaid
sequenceDiagram
    participant D as Deployment
    participant N as 새 Pod
    participant L as 노드들의 목록
    participant O as 옛 Pod
    D->>N: 켜기
    Note over N: 스프링이 켜지는 5초
    N-->>L: readiness 200, 목록에 넣기
    D->>O: 지우기
    O-->>L: 목록에서 빼기
    Note over O: preStop 5초, 아직 답함
    L->>O: 늦게 안 노드의 요청
    O-->>L: 200
    Note over O: SIGTERM, 하던 일을 마치고 꺼짐
```

## 8. 실제 데이터 예시

배포하는 동안 목록을 0.3초마다 들여다봤어요. `R`은 ready, `S`는 serving, `T`는 terminating이에요.

```text
26.8초  1.16:RS-  0.14:RS-  1.17:RS-  0.15:---
32.4초  1.16:RS-  0.14:-ST  1.17:RS-  0.15:RS-
38.0초  1.16:RS-            1.17:RS-  0.15:RS-
```

| Pod | 26.8초 | 32.4초 | 38.0초 |
|---|---|---|---|
| 새 Pod `0.15` | 올라왔지만 준비 안 됨 | 준비됨 | 준비됨 |
| 옛 Pod `0.14` | 준비됨 | 꺼지는 중. 아직 답은 함 | 사라짐 |

켜지는 데 5.5초, 꺼지는 데 5.6초예요. 꺼지는 시간은 대부분 우리가 정한 `preStop`의 5초예요.

## 9. 실제 코드 및 설정 예시

**설정: 스프링 부트 앱의 배포에 넣을 것이에요.** 숫자는 앱이 켜지는 시간과 가장 긴 요청에 맞춰 바꿔요.

```yaml
spec:
  terminationGracePeriodSeconds: 45     # 5 + 앱이 마무리하는 30 + 여유
  containers:
    - name: app
      startupProbe:                     # 켜질 때 60초까지 기다려요
        httpGet: { path: /actuator/health/liveness, port: 8080 }
        periodSeconds: 1
        failureThreshold: 60
      readinessProbe:
        httpGet: { path: /actuator/health/readiness, port: 8080 }
        periodSeconds: 2
      livenessProbe:                    # 30초 동안 답이 없어야 다시 켜요
        httpGet: { path: /actuator/health/liveness, port: 8080 }
        periodSeconds: 10
      lifecycle:
        preStop: { sleep: { seconds: 5 } }
```

**설정: 확인을 앱과 같은 포트로 받아요.** 관리용 포트를 따로 두면 손님이 쓰는 포트가 막혀도 확인은 성공해요. 이 설정은 같은 포트에 `/livez`와 `/readyz`를 열어 줘요.

```properties
management.endpoint.health.probes.add-additional-paths=true
```

**코드: 꺼지기 전에 연결을 놓게 해요.** `preStop`이 `/drain`을 부르고, 이 주소는 5초 뒤에 답해요. 밖에서는 못 부르게 막아야 해요.

```java
volatile boolean leaving;

@GetMapping("/drain")
void drain() throws InterruptedException { leaving = true; Thread.sleep(5000); }

@Bean
Filter askToLeave() {
    return (request, response, next) -> {
        if (leaving)
            ((HttpServletResponse) response).setHeader("Connection", "close");
        next.doFilter(request, response);
    };
}
```

앱을 못 고치면 부르는 쪽에서 막아요. 연결의 수명을 몇 분으로 짧게 두고, 여러 번 해도 되는 요청은 한 번 더 시도해요.

## 10. 장점과 단점

| 롤링 업데이트의 좋은 점 | 나쁜 점 |
|---|---|
| 앱이 하나만 더 있으면 돼요 | 옛 판과 새 판이 **함께** 답하는 때가 있어요 |
| 새 판이 준비 안 되면 거기서 멈춰요 | 준비된 뒤에 나는 오류는 못 막아요 |
| 되돌리기도 같은 방법이에요 | 앱이 많으면 몇 분에서 몇십 분 걸려요 |

두 판이 함께 도니, DB의 칸을 지우는 변경은 두 번에 나눠 배포해요. 새 판이 안 쓰게 한 다음 배포에서 지워요.

## 11. 관련 기술과 비교

| | 롤링 업데이트 | 블루-그린 | 카나리 |
|---|---|---|---|
| 바꾸는 방법 | 하나씩 | 새 벌을 다 켜고 한 번에 | 조금만 새 판으로 보내 봐요 |
| 더 드는 앱 | 하나쯤 | 두 배 | 조금 |
| 되돌리는 시간 | 배포만큼 | 바로 | 바로 |
| 필요한 것 | Deployment | 서비스나 규칙 바꾸기 | 비율로 나누는 프록시([[26-08_Ingress와_Gateway_API\|26-08 Ingress와 Gateway API]]) |

**어느 방법이든** 끄는 쪽의 5초와 쥐고 있던 연결은 똑같이 챙겨야 해요.

## 12. 실제 서비스 적용 사례

- **EKS와 ALB**: Pod으로 바로 보낼 때는 소식이 하나 더 있어요. ALB의 목록이에요. 쿠버네티스에는 준비된 Pod이 ALB에서는 아직 "등록 중"일 수 있어요. 이름 공간에 `elbv2.k8s.aws/pod-readiness-gate-inject: enabled` 이름표를 붙이면, ALB에서도 건강해진 뒤에 옛 Pod을 꺼요.
- **ALB 뒤의 `preStop`**: ALB가 새 요청을 멈출 때까지 기다려야 해서 5초로는 모자랄 수 있어요. 스프링 부트의 문서는 가장 오래 걸리는 요청보다 길게 두라고 해요.
- **Kafka를 읽는 앱**: 요청을 안 받으니 readiness는 배포 순서에만 쓰여요. 끌 때는 읽던 것을 마치고 자리를 돌려주는 일이 중요해요([[23-07_Kafka_Consumer와_리밸런싱|23-07 Kafka Consumer와 리밸런싱]]).

## 13. 장애 상황과 해결 방법

### 13.1 배포할 때만 502가 1분쯤 나요

**상황**: 배포할 때마다 게이트웨이에 502가 수십 건 보여요. 앱의 로그에는 오류가 없어요.

**원인**: readiness는 있는데 `preStop`이 없어요. 옛 Pod이 목록에서 빠지기 전에 꺼졌어요.

**확인**: 502가 난 Pod의 주소와 시각을 봐요. 모두 옛 Pod이고, `Killing` 이벤트 뒤 2초 안이에요.

**임시 해결**: 손님이 적은 때 배포해요. **근본 해결**: `preStop`에 5초에서 15초를 넣고, 전체 시간도 늘려요. **재발 방지**: 배포하는 동안 계속 부르는 시험을 배포 과정에 넣어요.

### 13.2 DB가 잠깐 느려지자 모든 앱이 다시 켜져요

**상황**: DB가 20초 느려졌는데 서비스는 10분 동안 멈췄어요. 앱마다 다시 켠 횟수(`RESTARTS`)가 5를 넘어요.

**원인**: liveness가 `/actuator/health`를 봐요. 이 주소는 DB와 Redis까지 모두 확인해요.

**확인**: `kubectl get events`에 `Liveness probe failed`가 여러 Pod에서 같은 때 보여요.

**임시 해결**: liveness를 빼고 배포해요. **근본 해결**: `/actuator/health/liveness`로 바꿔요. **재발 방지**: 시험 환경에서 DB를 끄고 앱이 다시 켜지지 않는지 확인해요.

### 13.3 새 판이 켜지다 말고 계속 다시 켜져요

**상황**: 노드를 작은 것으로 바꾼 뒤부터 새 Pod이 `CrashLoopBackOff`예요. 내 컴퓨터에서는 잘 켜져요.

**원인**: CPU가 적어 켜지는 데 20초가 걸리는데, liveness가 그 전에 포기해요.

**확인**: 로그가 오류 없이 켜지던 중간에 끊겨요. 종료 코드는 143이고 이벤트에 `Liveness probe failed`가 있어요.

**임시 해결**: `initialDelaySeconds`를 늘려요. **근본 해결**: startup을 더해 넉넉히 기다려요. **재발 방지**: 켜지는 시간을 지표로 두고, 기다리는 한도의 절반을 넘으면 알려요.

## 14. 자주 하는 오해

- **"`rollout status`가 성공이면 손님도 괜찮았어요."** 확인이 없으면 프로그램이 시작된 것만 봐요.
- **"readiness가 실패하면 다시 켜 줘요."** 목록에서만 빼요. 다시 켜는 것은 liveness예요.
- **"확인은 자세할수록 좋아요."** liveness에 남의 상태를 넣으면 남의 장애가 우리 장애가 돼요.
- **"`preStop`이면 무중단이에요."** 쥐고 있던 연결은 따로 챙겨야 해요.
- **"끌 때는 readiness를 실패하게 만들어야 해요."** 지우기 시작한 Pod은 readiness와 상관없이 목록에서 빠져요.

## 15. 실습

**환경**: [[26-01_Kubernetes_네트워크_모델|26-01 Kubernetes 네트워크 모델]]의 클러스터에 스프링 부트 앱 셋(`ride`)을 올려요. `deploy 26`은 26초 동안 초당 100건을 부르며 배포하고 실패를 세요. `with`는 설정을 더하고 다시 켜질 때까지 기다린 뒤, 앞 실험이 노드에 남긴 연결 기록을 지워요. 실패한 건수는 돌릴 때마다 달라요.

**준비: 앱을 만들고 클러스터를 켜요.** 1분쯤 걸려요.

```bash
cd _examples/26-11
docker run --rm -v "$PWD/app:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
. ./more.sh && ride_up
```

**확인 없이 배포하기: 몇 초 만에 "성공"이지만 수백 건이 실패해요.**

```bash
deploy 20
```

**readiness 더하기: 오래 걸리지만 실패가 크게 줄어요.**

```bash
with ready.yaml; deploy 26
```

**5초 늦게 끄기: 새 연결은 모두 성공이에요.** 연결을 쥐고 있던 손님(`keep`)은 몇 건 끊겨요.

```bash
with sleep.yaml; deploy 26; deploy 26 keep
```

**연결을 놓게 하기: 쥐고 있던 손님도 모두 성공이에요.**

```bash
with drain.yaml; deploy 26 keep
```

**너무 빨리 포기하는 liveness: 새 앱의 `RESTARTS`가 계속 늘어요.** startup을 더하면 나아요.

```bash
put hasty.yaml; sleep 25; who
with startup.yaml; who
```

**DB까지 보는 liveness: DB를 지우면 앱 셋의 `RESTARTS`가 함께 늘어요.**

```bash
k apply -f $W/db.yaml; with with-db.yaml
load 28 50 & sleep 3; k delete pod db; wait; who
```

**정리**: `down`

## 16. 핵심 요약

- 켤 때는 readiness가, 끌 때는 `preStop`이 손님을 지켜요.
- 서비스의 목록은 새 연결에만 통해요. 쥐고 있던 연결은 앱이 놓아 달라고 말해야 해요.
- liveness는 다시 켜면 낫는 문제에만 써요.
- 실무에서 특히: 배포하면서 계속 부르는 시험으로 0건을 확인해요.
- 면접에서 특히: 목록에서 빼는 일과 SIGTERM이 동시에 시작된다는 점을 말해요.
- 장애 분석에서 특히: 실패한 시각을 Pod이 켜지고 꺼진 시각과 견줘요. `RESTARTS`가 함께 늘었는지 봐요.

## 17. 이해도 검증

1. **(객관식)** 실패하면 컨테이너를 다시 켜지 않는 확인은?
   ① startup ② liveness ③ readiness ④ 모두 다시 켜요
2. **(단답형)** `terminationGracePeriodSeconds`가 30이고 `preStop`이 10초를 자면, 앱이 마무리할 수 있는 시간은?
3. **(단답형)** 꺼지는 중인 Pod이 EndpointSlice에서 가지는 표시 가운데 `ready`는 참인가요, 거짓인가요?
4. **(계산)** 앱이 8개이고 `maxSurge`와 `maxUnavailable`이 기본값이에요. 배포 중에 Pod은 최대 몇 개, 준비된 Pod은 최소 몇 개인가요?
5. **(계산)** 앱 하나가 초당 40건을 받고, 목록의 소식이 1.5초 늦어요. `preStop` 없이 앱 12개를 배포하면 몇 건쯤 실패하나요?
6. **(서술형)** liveness에 DB 확인을 넣으면 왜 장애가 더 커지나요?
7. **(동작 원리)** `preStop`을 넣어도 연결을 쥐고 있던 손님이 실패하는 까닭은요?
8. **(장애 분석)** 배포할 때마다 실패가 나요. 실패가 새 Pod에서 났는지 옛 Pod에서 났는지에 따라 무엇을 고치겠어요?
9. **(설계)** 켜지는 데 40초, 가장 긴 요청이 12초인 스프링 부트 앱의 확인과 종료 설정을 정해 보세요. ALB가 Pod으로 바로 보내요.

> [!success]- 정답과 해설
> 1. **다시 켜지 않는 확인**: readiness예요. 목록에서만 빼요.
> 2. **마무리할 시간**: 20초예요. 30초는 `preStop`이 시작될 때부터 세요.
> 3. **꺼지는 Pod의 표시**: 거짓이에요. 아직 답할 수 있으면 `serving`은 참이에요.
> 4. **배포 중의 Pod 수**: 8의 25%는 2예요. 최대 10개가 있고, 최소 6개가 준비돼 있어요.
> 5. **늦은 소식의 값**: 40 × 1.5 × 12 = 720건이에요.
> 6. **장애가 커지는 까닭**: 앱을 다시 켜도 DB는 안 나아요. 그런데 모든 앱이 함께 꺼져서 DB가 필요 없는 일까지 멈춰요. DB가 돌아와도 모든 앱이 켜지며 한꺼번에 연결해 다시 힘들게 해요.
> 7. **쥐고 있던 연결**: 목록이 바뀌어도 이미 맺은 연결은 옛 Pod으로 계속 가요. 앱이 꺼지면서 그 연결을 닫을 때 보낸 요청이 답을 못 받아요.
> 8. **실패한 곳으로 가르기**: 새 Pod이면 켜는 쪽이에요. readiness가 있는지, 정말 답할 수 있을 때 200인지 봐요. 옛 Pod이면 끄는 쪽이에요. `preStop`과 앱의 마무리 시간을 봐요. 옛 Pod인데 "답 없이 끊김"이면 쥐고 있던 연결이에요.
> 9. **앱에 맞춘 설정**: startup은 40초의 두세 배인 120초까지 기다려요. readiness는 `/actuator/health/readiness`를 2초마다, liveness는 10초마다 봐요. `preStop`은 가장 긴 요청과 ALB의 시간을 넉넉히 덮게 15초, 앱의 마무리 한도는 15초, 전체는 40초쯤으로 둬요. ALB의 등록이 끝난 뒤에 옛 Pod을 끄도록 readiness gate를 켜고, 배포하며 계속 부르는 시험으로 0건인지 확인해요.

## 18. 예상 기술 면접 질문

**Q1. Liveness, Readiness, Startup Probe의 차이를 설명해 주세요.**

- 답변: Startup은 기동 완료 여부를 확인하고, 성공할 때까지 나머지 probe를 막아 느린 기동을 보호해요. Liveness는 재시작으로 회복되는 상태인지 확인해서 실패하면 컨테이너를 재시작해요. Readiness는 트래픽을 받을 수 있는지 확인해서 실패하면 EndpointSlice에서 ready를 내려요. Liveness에 외부 의존성을 넣으면 의존성 장애 때 전체 재시작이 일어나므로 프로세스 내부 상태만 봐야 해요.
- 꼬리 질문: Readiness에는 DB를 넣어도 되나요? (모든 인스턴스가 공유하는 DB면 전체가 빠져요. 보통은 빼고 서킷 브레이커와 오류 응답으로 다뤄요.)

**Q2. 쿠버네티스에서 무중단 배포를 하려면 무엇이 필요한가요?**

- 답변: 새 Pod은 readiness가 통과한 뒤에 트래픽을 받게 하고, 옛 Pod은 preStop으로 SIGTERM을 늦춰 엔드포인트 제거가 전파될 시간을 줘요. 두 과정이 병렬로 진행되기 때문이에요. 앱은 graceful shutdown으로 진행 중인 요청을 마치고, terminationGracePeriodSeconds는 둘의 합보다 길어야 해요. keep-alive 연결은 엔드포인트가 바뀌어도 유지되므로 Connection: close로 비우거나 클라이언트의 연결 수명과 재시도로 보완해요.
- 꼬리 질문: 검증은 어떻게 하나요? (배포하는 동안 일정한 부하를 주고 실패 건수가 0인지 봐요. 새 연결과 keep-alive를 나눠 봐요.)

## 19. 참고 자료

2026-12-25에 확인했어요. 배포 중 실패 건수, 목록의 변화, 쥐고 있던 연결, 다시 켜지는 모습은 k3s 두 노드에서 직접 봤어요. ALB의 readiness gate와 `minReadySeconds`는 **문서로만** 봤어요. 13절의 장애 상황은 설명을 위해 만든 이야기예요.

- [Kubernetes: Liveness, Readiness, and Startup Probes](https://kubernetes.io/docs/concepts/workloads/pods/probes/): 세 확인의 쓰임, 기본값, 안 적으면 성공으로 친다는 것
- [Kubernetes: Termination of Pods](https://kubernetes.io/docs/concepts/workloads/pods/pod-termination/): `preStop`, SIGTERM, 목록에서 빼는 일이 함께 시작되는 순서
- [Kubernetes: Container Lifecycle Hooks](https://kubernetes.io/docs/concepts/containers/container-lifecycle-hooks/): `preStop`의 시간이 전체 시간에 들어간다는 것
- [Kubernetes: Deployments](https://kubernetes.io/docs/concepts/workloads/controllers/deployment/): `maxSurge`, `maxUnavailable`, `minReadySeconds`
- [Spring Boot: Kubernetes Probes](https://docs.spring.io/spring-boot/reference/actuator/endpoints.html#actuator.endpoints.kubernetes-probes): 두 주소, liveness에 외부를 넣지 말라는 것, `/livez`와 `/readyz`
- [Spring Boot: Deploying to the Cloud](https://docs.spring.io/spring-boot/how-to/deployment/cloud.html): `preStop`의 `sleep`과 그 길이
- [AWS Load Balancer Controller: Pod readiness gate](https://kubernetes-sigs.github.io/aws-load-balancer-controller/latest/deploy/pod_readiness_gate/): 로드밸런서에서 건강해진 뒤에 옛 Pod을 끄는 방법
