---
id: "20-09"
title: "Nginx와 Apache와 HAProxy와 Envoy"
part: "20 Proxy와 Load Balancer"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, nginx 1.30, HAProxy 3.4, Apache httpd 2.4.72, Envoy 1.40.2, JDK 25"
tags: [network]
aliases: [nginx, Nginx, 엔진엑스, Apache, httpd, 아파치, HAProxy, Envoy, 엔보이, MPM, event MPM, prefork, xDS, 프록시 비교, 웹 서버 비교]
---

# 20-09. Nginx와 Apache와 HAProxy와 Envoy

**같은 요청 2,000개를 줬는데, 왜 Apache만 여섯 배나 걸렸을까요?**

> **한 문장 답**: Apache는 답이 올 때까지 일꾼 한 명이 요청 하나를 **붙잡고** 있는데, 일꾼이 400명뿐이어서예요.

![[네트워크_20-09_대표.svg]]

**기억할 세 줄**

1. nginx, HAProxy, Envoy는 일꾼 몇이 수천 개를 **번갈아** 봐요. Apache는 요청마다 일꾼이 하나예요.
2. 보통은 빠르기가 아니라 **무엇을 자주 바꾸나**로 골라요.
3. 기본값의 상한을 꼭 확인해요. Envoy는 1,024개, Apache는 400개예요.

## 0. 학습 정보

- **목표**
  - 네 프록시가 일을 나누는 구조의 차이를 설명해요.
  - 설정을 바꿀 때 하던 요청이 어떻게 되는지 알아요.
  - 우리 상황에 맞는 것을 골라 까닭을 말해요.
- **선행 지식**: [[17-06_입출력_다중화와_epoll|17-06 입출력 다중화와 epoll]], [[20-01_Proxy의_종류|20-01 Proxy의 종류]], [[20-03_L4와_L7_로드밸런서|20-03 L4와 L7 로드밸런서]]
- **난이도**: 보통
- **관련 장**: [[18-05_요청당_스레드와_이벤트_루프와_가상_스레드|18-05 요청당 스레드와 이벤트 루프와 가상 스레드]], [[20-05_Health_Check와_Failover|20-05 Health Check와 Failover]], [[20-06_Sticky_Session과_Connection_Draining|20-06 Sticky Session과 Connection Draining]], [[20-10_API_Gateway_제품_비교|20-10 API Gateway 제품 비교]], [[22-12_서비스_메시|22-12 서비스 메시]], [[26-08_Ingress와_Gateway_API|26-08 Ingress와 Gateway API]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 일꾼을 두는 구조 | 4 | 4 | 5 | 4 | 5 |
| 프록시의 선택 기준 | 1 | 3 | 5 | 4 | 2 |

## 1. 한 문장 정의

- **nginx는** 파일을 내주는 웹 서버이자 리버스 프록시예요.
- **Apache HTTP Server(httpd)는** 기능을 모듈로 끼우는, 가장 오래 쓰인 웹 서버예요.
- **HAProxy는** TCP와 HTTP의 로드밸런싱에만 집중한 프로그램이에요.
- **Envoy는** 프로그램이 API로 설정을 바꾸도록 만든 프록시예요. 서비스 메시와 게이트웨이의 부품으로 많이 쓰여요.

## 2. 쉽게 이해하기

> [!tip] 비유: 식당의 종업원
> Apache의 종업원은 손님 한 명을 맡으면 요리가 나올 때까지 **그 옆에 서** 있어요. 종업원이 400명이면 401번째 손님은 문 앞에서 기다려요.
> 나머지 셋의 종업원은 주문을 주방에 넘기고 바로 다음 손님에게 가요. 벨이 울리면 요리를 가져다줘요. 네 명이 2,000명을 봐요.

**비유와 다른 점**은 요리하는 시간은 줄지 않는다는 거예요. 주방(앱)이 느리면 누구를 써도 느려요. 바뀌는 것은 **기다리는 손님을 몇 명까지 들일 수 있나**예요.

## 3. 등장 배경

1995년에 나온 Apache는 손님마다 프로세스 하나를 줬어요. 간단하고 튼튼했지만, 손님이 만 명이 되자 메모리와 문맥 교환이 버티지 못했어요(C10K 문제, [[17-05_Blocking과_비동기|17-05 Blocking과 비동기]]).

2000년대에 나온 HAProxy와 nginx는 처음부터 `epoll` 같은 이벤트 방식으로 만들었어요([[17-06_입출력_다중화와_epoll|17-06 입출력 다중화와 epoll]]). 2016년에 Lyft가 공개한 Envoy는 서버가 분마다 늘고 주는 환경에서, **다시 켜지 않고** 설정을 바꾸는 데 힘을 줬어요.

## 4. 핵심 개념

### 4.1 일꾼을 두는 모양이 달라요

![[네트워크_20-09_속.svg]]

흰 상자가 프로세스예요. nginx만은 일꾼 하나하나가 프로세스예요. 파란 일꾼은 CPU 수만큼 있고, 저마다 연결 수천 개를 `epoll`로 지켜봐요.

Apache의 주황 점은 스레드예요. 프로세스마다 25개씩, 모두 400개까지 늘어나요.

| 요청 2,000개를 받은 뒤 | 프로세스 | 스레드 | 메모리 |
|---|--:|--:|--:|
| nginx | 5 | 5 | 41MB |
| HAProxy | 2 | 5 | 30MB |
| Envoy | 1 | 13 | 96MB |
| Apache | 16 | 406 | 50MB |

**정확히 말하면** Apache도 이제 놀고 있는 연결에는 일꾼을 안 붙여요. 기본인 event 방식은 쉬는 Keep-Alive 연결을 따로 지켜봐요. 붙잡히는 것은 **뒤쪽 앱의 답을 기다리는 동안**이에요. 정적 파일만 주는 곳에서는 차이가 훨씬 작아요.

### 4.2 Envoy의 1,024개 상한은 일부러 있는 거예요

요청 3,000개를 기본 설정의 Envoy에 보냈더니 952개가 503이었어요. 서버들은 멀쩡했어요.

- 앱으로 가는 연결 1,024개, 줄 서는 요청 1,024개까지 받아요. 합쳐서 2,048개예요.
- 3,000 − 2,048 = **952개**는 기다리게 하지 않고 바로 거절해요.

뒤쪽이 감당하지 못할 만큼 쌓이는 것을 막는 회로 차단기예요([[22-08_Circuit_Breaker와_Bulkhead|22-08 Circuit Breaker와 Bulkhead]]). 알고 늘리면 약이고, 모르고 만나면 장애예요.

### 4.3 설정을 바꾸는 방법이 가장 큰 차이예요

![[네트워크_20-09_바꾸기.svg]]

nginx와 Apache, HAProxy는 설정 파일을 고치고 **다시 읽으라고** 해요. 새 일꾼이 뜨고, 옛 일꾼은 하던 요청을 마치고 꺼져요. 실습에서 요청을 보내면서 다섯 번 다시 읽혔는데 200개 가운데 실패가 없었어요.

Envoy는 서버 목록, 경로, 인증서를 **xDS라는 API로** 받아요. 프로세스가 그대로라 연결도 그대로예요. Pod가 1분에 수십 번 바뀌는 곳에서 이 차이가 커져요.

HAProxy는 가운데예요. 켜 둔 채로 서버를 빼고 무게를 바꾸는 명령이 있어요([[20-06_Sticky_Session과_Connection_Draining|20-06 Sticky Session과 Connection Draining]]).

### 4.4 잘하는 일이 달라요

| | nginx | Apache | HAProxy | Envoy |
|---|---|---|---|---|
| 정적 파일 | 잘해요 | 잘해요 | **안 해요** | 거의 안 써요 |
| 디스크 캐시 | 있어요 | 있어요 | 메모리의 작은 것만 | 흔히 안 써요 |
| 서버를 스스로 검사 | 유료판만 | 모듈 | **자세해요** | 있어요 |
| 켜 둔 채로 바꾸기 | 다시 읽기 | 다시 읽기 | 명령으로 일부 | **API로 전부** |
| 손님과 HTTP/3 | 실험 단계 | 없어요 | 돼요 | 돼요 |
| 폴더마다 설정(`.htaccess`) | 없어요 | **있어요** | 없어요 | 없어요 |
| 설정의 길이 | 짧아요 | 보통 | 짧아요 | 길어요 |

검사 없이도 돼요. 무료 nginx는 요청이 실패한 것을 보고 잠시 빼요([[20-05_Health_Check와_Failover|20-05 Health Check와 Failover]]).

## 5. 내부 구조

네 프로그램이 저마다 받을 수 있는 양을 정하는 설정이에요.

| | 정하는 설정 | 기본값 | 넘으면 |
|---|---|---|---|
| nginx | `worker_processes` × `worker_connections` | 1 × 512 | 새 연결을 못 받아요 |
| Apache | `MaxRequestWorkers` | 400 | 커널의 줄에서 기다려요 |
| HAProxy | `maxconn` | 열 수 있는 파일 수로 셈해요 | 커널의 줄에서 기다려요 |
| Envoy | `circuit_breakers` | 1,024 | 503 |

nginx의 512에는 **앱으로 가는 연결도** 들어가요. 프록시로 쓰면 요청 하나가 둘을 써요. 공식 이미지의 설정 파일은 `auto`와 1024로 적혀 있어요.

> [!note]- 더 깊이: Apache의 세 가지 방식(MPM)
> - **prefork**: 프로세스 하나가 요청 하나. 스레드에 안전하지 않은 옛 모듈(예전의 `mod_php`)과 함께 써요.
> - **worker**: 프로세스 여럿에 스레드 여럿. 쉬는 연결도 스레드를 붙잡아요.
> - **event**: worker에서 쉬는 연결을 떼어 낸 것. 2.4의 기본이에요.
>
> `httpd -V`의 `Server MPM` 줄로 확인해요.

> [!note]- 더 깊이: 일꾼 하나가 막히면
> 이벤트 방식의 일꾼은 **절대 멈추면 안 돼요.** 느린 디스크를 기다리거나 무거운 계산을 하면 그 일꾼이 보던 수천 개가 함께 멈춰요. nginx에 Lua나 njs로 로직을 넣을 때 조심할 점이에요. Netty의 이벤트 루프와 같은 약속이에요([[18-03_Netty와_이벤트_루프|18-03 Netty와 이벤트 루프]]).

## 6. 내부 동작 원리

nginx가 하던 요청을 잃지 않고 설정을 바꾸는 순서예요.

1. `nginx -s reload`가 마스터 프로세스에 신호를 보내요.
2. 마스터가 새 설정의 문법을 봐요. 틀리면 **옛 설정으로 계속** 일해요.
3. 새 일꾼 넷을 띄워요. 문(포트 80)은 마스터가 쥐고 있어서 닫히지 않아요.
4. 옛 일꾼에게 그만 받으라고 해요. 옛 일꾼은 하던 요청을 마치고 꺼져요.

실습에서 느린 요청 하나를 남기고 다시 읽혔을 때의 프로세스예요. 새 일꾼 넷과 마무리하는 옛 일꾼 하나가 함께 보여요.

```text
nginx: worker process is shutting down
nginx: worker process
nginx: worker process
nginx: worker process
nginx: worker process
```

## 7. 시각화

```mermaid
flowchart TB
    a{"클라우드의 관리형<br/>로드밸런서로 충분한가요?"} -->|예| b["ALB, NLB"]
    a -->|아니요| c{"서버 목록이<br/>분마다 바뀌나요?"}
    c -->|예| d["Envoy를 쓰는 제품<br/>게이트웨이, 서비스 메시"]
    c -->|아니요| e{"정적 파일이나<br/>캐시도 필요한가요?"}
    e -->|예| f["nginx"]
    e -->|아니요| g{"자세한 검사와<br/>통계가 중요한가요?"}
    g -->|예| h["HAProxy"]
    g -->|아니요| f
```

Apache는 이미 `.htaccess`나 Apache 모듈에 기대는 사이트가 있을 때 남겨요.

## 8. 실제 데이터 예시

기본 설정의 Apache에 요청 2,000개를 두 번 보냈어요.

```text
2000명이 모두 답을 받기까지 9.0초  {200=2000}
2000명이 모두 답을 받기까지 6.1초  {200=2000}
```

처음에는 스레드가 75개뿐이라 늘리는 시간이 더해졌어요. 다 늘어난 뒤에는 셈과 맞아요.

**계산(Apache)**

- 한 번에 400개씩 1초: 2,000 ÷ 400 × 1초 = **5초**
- 요청이 0.5초에 걸쳐 오고 서로 어긋나는 시간을 더하면 6초 안팎이에요.

**계산(필요한 일꾼 수)**

- 1초에 500개가 오고 앱이 0.3초 걸리면 겹치는 요청은 500 × 0.3 = 150개예요. 400으로 충분해요.
- 앱이 2초로 느려지면 500 × 2 = 1,000개예요. 400으로는 모자라고 줄이 끝없이 길어져요.

## 9. 실제 코드 및 설정 예시

네 프로그램으로 **같은 일**(80번으로 받아 서버 세 대로 나누기)을 시켰어요.

**설정: nginx.**

```nginx
worker_processes auto;                       # CPU 수만큼
events { worker_connections 10240; }         # 손님 쪽 + 앱 쪽
http {
    upstream web { server 10.0.10.87:8080; server 10.0.10.88:8080; }
    server {
        listen 80;
        location / { proxy_pass http://web; }
    }
}
```

**설정: HAProxy.**

```haproxy
defaults
    mode http
    timeout connect 2s
    timeout client 30s
    timeout server 30s
frontend door
    bind :80
    default_backend web
backend web
    option httpchk GET /health
    server web1 10.0.10.87:8080 check
    server web2 10.0.10.88:8080 check
```

**설정: Apache.** 프록시 모듈(`mod_proxy`, `mod_proxy_http`, `mod_proxy_balancer`)을 켠 뒤예요.

```apache
<Proxy "balancer://web">
    BalancerMember "http://10.0.10.87:8080"
    BalancerMember "http://10.0.10.88:8080"
</Proxy>
ProxyPass "/" "balancer://web/"
# 앱이 느린 곳이면 자리를 늘려요. 세 값이 맞아야 해요: 20 × 100 = 2000
ServerLimit       20
ThreadsPerChild   100
MaxRequestWorkers 2000
```

**설정: Envoy에서 뒤쪽의 상한을 정해요.** 바꿀 값은 뒤쪽 서버들이 함께 감당하는 수예요.

```yaml
clusters:
- name: web
  circuit_breakers:
    thresholds:
    - max_connections: 3000
      max_pending_requests: 500
      max_requests: 3000
```

서버 세 대로 나누는 전체 설정은 28줄이에요(`_examples/20-09/envoy.yaml`). 사람이 손으로 쓰기보다 게이트웨이나 서비스 메시가 **만들어 주는** 것을 생각한 모양이에요.

**명령: 바꾸기 전에 문법을 확인해요.** 배포 과정에 넣어 두면 틀린 설정이 나가지 않아요.

```bash
nginx -t
haproxy -c -f /etc/haproxy/haproxy.cfg
httpd -t
envoy --mode validate -c /etc/envoy/envoy.yaml
```

## 10. 장점과 단점

| | 장점 | 단점 |
|---|---|---|
| nginx | 웹 서버와 프록시를 하나로, 자료가 많아요 | 스스로 하는 검사와 자세한 통계는 유료판 |
| Apache | 모듈이 많고 폴더마다 설정을 바꿔요 | 느린 앱 앞에서 일꾼이 붙잡혀요 |
| HAProxy | 검사, 통계, 줄 세우기가 자세해요 | 파일을 못 내줘요 |
| Envoy | 끊김 없이 API로 바꾸고, 지표가 풍부해요 | 설정이 길고 혼자 쓰기에는 배울 것이 많아요 |

## 11. 관련 기술과 비교

- **Traefik**: 쿠버네티스나 Docker의 이름표를 보고 경로를 스스로 만들어요. 작은 팀이 빨리 시작하기 좋아요.
- **Caddy**: 인증서를 스스로 받고 갱신해요. 설정이 아주 짧아요.
- **AWS ALB와 NLB**: 서버를 돌볼 필요가 없어요. 대신 고칠 수 있는 것이 정해져 있어요([[20-11_AWS_ALB와_NLB|20-11 AWS ALB와 NLB]]).
- **Tomcat**: 앱을 실행하는 서버예요. 앞의 프록시를 대신하지 않고 그 뒤에 서요([[18-04_Tomcat_커넥터의_구조|18-04 Tomcat 커넥터의 구조]]).

"nginx는 비동기, Apache는 동기"라는 말은 반만 맞아요. 같은 이벤트 방식이라도 **어느 순간에 일꾼을 붙잡나**가 다른 거예요.

## 12. 실제 서비스 적용 사례

- **작은 서비스 한 대**: nginx 하나가 HTTPS를 풀고, 정적 파일을 주고, `/api`를 스프링에 넘겨요.
- **DB 앞의 TCP 로드밸런서**: 읽기용 복제본 여러 대를 HAProxy의 TCP 모드로 나눠요. 검사로 뒤처진 복제본을 빼요.
- **서비스 메시**: Istio가 Pod 옆에 Envoy를 붙이고 설정을 API로 내려 줘요([[22-12_서비스_메시|22-12 서비스 메시]]).

## 13. 장애 상황과 해결 방법

### 13.1 느린 화면 하나 때문에 사이트 전체가 멈췄어요

**상황**: 통계 화면만 느렸는데, 몇 분 뒤 첫 화면과 이미지까지 안 열려요. 앞에는 Apache가 있어요.

**원인**: 통계 요청이 30초씩 일꾼을 붙잡아 400명이 다 찼어요. 이미지를 줄 일꾼도 없어요.

**확인**: Apache 오류 로그에 `server reached MaxRequestWorkers setting`이 있어요. `mod_status` 화면에서 일꾼 대부분이 `W`(답을 보내는 중) 상태예요.

**임시 해결**: 통계 경로를 잠시 막아요. **근본 해결**: `ProxyPass`에 `timeout`과 `max`를 정해 한 경로가 쓸 자리를 나누고, 느린 일은 뒤에서 하게 바꿔요. **재발 방지**: 바쁜 일꾼의 비율이 80%를 넘으면 알려요.

### 13.2 앱은 한가한데 Envoy가 503을 줘요

**상황**: 행사 시작과 함께 503이 30%예요. 앱의 CPU는 20%이고 앱의 로그에는 오류가 없어요.

**원인**: 겹치는 요청이 Envoy의 기본 상한 1,024개를 넘었어요.

**확인**: 접근 로그의 응답 표시가 `UO`(upstream overflow)예요. 관리 화면의 `upstream_rq_pending_overflow`가 올라가요.

**임시 해결**: 상한을 앱이 감당하는 만큼 올려요. **근본 해결**: 부하 시험으로 앱 한 대가 감당하는 수를 재고, 대수를 곱해 정해요. **재발 방지**: 상한에 가까워지는 것을 지표로 봐요. 상한을 아예 없애지는 않아요.

### 13.3 배포할 때마다 nginx의 메모리가 쌓여요

**상황**: 하루에 열 번 배포하면 저녁에 nginx의 메모리가 열 배예요.

**원인**: WebSocket이 끝나지 않아 옛 일꾼이 꺼지지 못해요. 다시 읽을 때마다 한 벌씩 남아요.

**확인**: `ps`에서 `worker process is shutting down`이 수십 개예요.

**임시 해결**: 오래된 일꾼부터 천천히 꺼요. 붙어 있던 손님은 다시 연결해요. **근본 해결**: `worker_shutdown_timeout 10m;`처럼 기다릴 상한을 둬요. **재발 방지**: 서버 목록이 자주 바뀌면 다시 읽지 않아도 되는 방법(DNS로 찾기, Envoy)으로 옮겨요.

## 14. 자주 하는 오해

- **"nginx가 Apache보다 항상 빠르다."** 정적 파일과 빠른 앱 앞에서는 차이가 작아요. 느린 앱 앞에서 겹치는 요청이 많을 때 벌어져요.
- **"일꾼 수를 늘리면 nginx가 빨라진다."** CPU 수보다 많으면 서로 자리를 뺏어요. `auto`로 둬요.
- **"앞의 프록시를 바꾸면 서비스가 빨라진다."** 앱이 100ms라면 프록시의 1ms를 줄여도 1%예요.
- **"Envoy가 최신이니 Envoy를 써야 한다."** 서버 세 대가 몇 달씩 그대로라면 짧은 설정이 더 큰 장점이에요.
- **"HAProxy로 웹 사이트를 띄운다."** 파일을 안 내줘요. 뒤에 웹 서버가 있어야 해요.

## 15. 실습

**환경**: Docker. [[20-01_Proxy의_종류|20-01 Proxy의 종류]]의 실습 망이에요. 서버 세 대의 8090번이 요청마다 1초씩 걸려요.

**준비: 망과 서버를 켜요.** `try`는 프록시의 모양을 보고, 손님 2,000명을 0.5초 사이에 보내요.

```bash
cd _examples/20-01
. ./lib.sh && . ../20-09/more.sh && up; backs
try() { box java /ex/20-09/Crowd.java ${2:-2000} \
  http://api.example.com/slow; shape $1; off $1; }
```

**이벤트 방식의 셋: 모두 1.5초 안팎에 끝나요.** Envoy는 상한을 10,000으로 늘린 설정이에요.

```bash
nginx9; try nginx
haproxy9; try haproxy
envoy9 envoy-wide.yaml; try envoy
```

**Apache: 자리가 400개라 9초쯤 걸리고, 스레드가 406개로 늘어나요.**

```bash
httpd9; try httpd
```

**Apache의 자리를 2,000개로: 빨라지지만 스레드가 1,000개 안팎으로 늘어요.** 처음부터 다 만들지 않아 첫 번째는 늦어요.

```bash
httpd9 wide.conf
box java /ex/20-09/Crowd.java 2000 http://api.example.com/slow
try httpd
```

**Envoy의 기본 상한: 3,000명을 보내면 2,048명을 넘는 만큼 503이에요.**

```bash
envoy9; box java /ex/20-09/Crowd.java 3000 http://api.example.com/slow
gate curl -s 127.0.0.1:9901/stats | grep "web.*overflow" | grep -v ": 0"
off envoy
```

**nginx 다시 읽기: 하던 요청은 옛 일꾼이 마치고, 답도 정상이에요.**

```bash
nginx9; mina curl -s http://api.example.com/slow & sleep 0.5
docker exec p-nginx nginx -s reload 2> /dev/null; sleep 0.3
docker top p-nginx -eo pid,args | grep worker; wait; off nginx
```

**Envoy의 서버 목록 바꾸기: 같은 프로세스가 web1에서 web2로 바꿔 보내요.** 앞의 숫자가 프로세스 번호예요.

```bash
live; ask() { mina curl -s "http://api.example.com/?[1-2]"
  docker top p-envoy -eo pid,comm | tail -1; }
ask; servers 12; sleep 0.5; ask
```

**정리**: `down`

## 16. 핵심 요약

- nginx, HAProxy, Envoy는 이벤트 방식이라 기다리는 요청이 일꾼을 붙잡지 않아요.
- Apache는 뒤쪽을 기다리는 요청마다 스레드가 하나씩 필요해요.
- 넷 다 하던 요청을 지키며 설정을 바꿔요. Envoy는 프로세스도 안 바뀌어요.
- 고르는 기준은 바꾸는 빈도, 필요한 기능, 팀이 아는 것이에요.

- 실무에서 특히: 겹치는 요청의 상한이 얼마인지 설정에서 먼저 찾아요.
- 면접에서 특히: "nginx가 왜 빠른가"를 일꾼과 이벤트로 설명해요.
- 장애 분석에서 특히: 앱이 한가한데 503이면 프록시의 상한을 의심해요.

## 17. 이해도 검증

1. **(객관식)** 앱이 요청마다 2초 걸려요. 겹치는 요청 5,000개를 가장 적은 스레드로 받는 것은?
   ① Apache prefork ② Apache event ③ nginx ④ 모두 같아요
2. **(단답형)** Envoy가 서버 목록과 경로를 실시간으로 받는 API의 이름은?
3. **(단답형)** nginx의 옛 일꾼이 기다릴 시간의 상한을 정하는 설정은?
4. **(계산)** nginx가 `worker_processes 4`, `worker_connections 1024`예요. 프록시로만 쓸 때 겹치는 요청을 몇 개까지 받나요?
5. **(계산)** Apache의 `MaxRequestWorkers`가 400이고 앱이 0.5초 걸려요. 1초에 받을 수 있는 요청은 몇 개까지인가요?
6. **(서술형)** 이벤트 방식의 일꾼에서 오래 걸리는 계산을 하면 안 되는 까닭은?
7. **(동작 원리)** nginx가 설정을 다시 읽는 동안 포트가 닫히지 않는 까닭은?
8. **(장애 분석)** `nginx -s reload`를 했는데 바꾼 설정이 적용되지 않아요. 서비스는 정상이에요. 무엇을 보나요?
9. **(설계)** 서버 5대, 하루 한 번 배포, 정적 파일과 API가 함께 있는 서비스예요. 무엇을 앞에 두나요? 까닭은요?

> [!success]- 정답과 해설
> 1. **가장 적은 스레드**: nginx예요. Apache는 두 방식 모두 뒤쪽을 기다리는 동안 요청마다 일꾼 하나를 써요.
> 2. **실시간 설정**: xDS예요.
> 3. **옛 일꾼의 상한**: `worker_shutdown_timeout`이에요.
> 4. **겹치는 요청**: 4 × 1,024 ÷ 2 = 2,048개예요. 손님 쪽과 앱 쪽에 연결을 하나씩 써요.
> 5. **초당 요청**: 400 ÷ 0.5 = 800개예요.
> 6. **오래 걸리는 계산**: 일꾼 하나가 연결 수천 개를 번갈아 봐요. 한곳에 머물면 나머지가 모두 기다려요.
> 7. **포트가 안 닫히는 까닭**: 듣는 소켓은 마스터가 쥐고 있고, 새 일꾼이 물려받아요. 옛 일꾼은 그만 받기만 해요.
> 8. **적용되지 않음**: 새 설정의 문법이 틀려 옛 설정으로 계속 일하는 거예요. `nginx -t`와 오류 로그를 봐요.
> 9. **앞에 둘 것**: nginx가 알맞아요. 정적 파일과 프록시를 하나로 하고, 목록이 거의 안 바뀌니 다시 읽기로 충분해요. 클라우드라면 ALB를 앞에 두고 정적 파일은 CDN과 저장소로 보내는 것도 좋아요.

## 18. 예상 기술 면접 질문

**Q1. nginx가 적은 자원으로 많은 요청을 받는 까닭은 무엇인가요?**

- 답변: CPU 수만큼의 일꾼이 `epoll`로 수천 개의 연결을 지켜보다가, 할 일이 생긴 것만 처리해요. 앱의 답을 기다리는 동안 일꾼이 붙잡히지 않아요. 요청마다 스레드를 두는 방식은 기다리는 수만큼 스레드가 필요해요.
- 꼬리 질문: 그럼 앱도 빨라지나요? (아니요. 앱이 걸리는 시간은 같아요. 기다리는 요청을 싸게 들고 있을 뿐이에요.)

**Q2. nginx와 Envoy 가운데 무엇을 고르겠어요?**

- 답변: 서버 목록이 가끔 바뀌고 정적 파일도 준다면 nginx를 골라요. 설정이 짧고 아는 사람이 많아요. 쿠버네티스처럼 서버가 계속 바뀌고, 서비스 사이의 재시도와 지표까지 필요하면 Envoy를 쓰는 제품을 골라요.
- 꼬리 질문: nginx로 자주 바뀌는 환경을 감당하면요? (다시 읽을 때마다 일꾼이 새로 떠서, 오래 사는 연결이 많으면 옛 일꾼과 메모리가 쌓여요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 네 프로그램의 프로세스와 스레드 수, 2,000명과 3,000명의 결과, 다시 읽기는 직접 봤어요. 시간과 메모리는 CPU 4개인 실습 컴퓨터의 값이고 제품의 순위가 아니에요. Traefik, Caddy, HTTP/3 지원은 문서로만 봤어요.

- [nginx: Beginner's Guide](https://nginx.org/en/docs/beginners_guide.html): 마스터와 일꾼, 다시 읽기의 순서
- [nginx: Core functionality](https://nginx.org/en/docs/ngx_core_module.html): `worker_connections`가 앱 쪽 연결도 세는 것, `worker_shutdown_timeout`
- [nginx: ngx_http_v3_module](https://nginx.org/en/docs/http/ngx_http_v3_module.html): 실험 단계라는 설명
- [Apache: event MPM](https://httpd.apache.org/docs/2.4/mod/event.html): 쉬는 연결을 떼어 내는 방식
- [HAProxy: Starter Guide](https://docs.haproxy.org/3.4/intro.html): 무엇이고 무엇이 아닌지(3.1절)
- [Envoy: Threading model](https://www.envoyproxy.io/docs/envoy/latest/intro/arch_overview/intro/threading_model): 메인 스레드와 일꾼 스레드
- [Envoy: Circuit breaking](https://www.envoyproxy.io/docs/envoy/latest/intro/arch_overview/upstream/circuit_breaking): 상한의 종류와 지표
- [Envoy: xDS configuration API overview](https://www.envoyproxy.io/docs/envoy/latest/intro/arch_overview/operations/dynamic_configuration): 실시간 설정
