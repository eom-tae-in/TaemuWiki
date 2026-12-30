---
id: "20-10"
title: "API Gateway 제품 비교"
part: "20 Proxy와 Load Balancer"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, KrakenD 3.0.7, Spring Cloud Gateway 5.1.1(Spring Boot 4.2.1), JDK 25"
tags: [network]
aliases: [API 게이트웨이 비교, Spring Cloud Gateway, 스프링 클라우드 게이트웨이, SCG, KrakenD, 크라켄디, AWS API Gateway, Amazon API Gateway, HTTP API, REST API, 관리형 게이트웨이]
---

# 20-10. API Gateway 제품 비교

**서비스는 분명히 404를 줬는데, 왜 손님은 500을 받았을까요?**

> **한 문장 답**: 서비스 앞에 세운 문의 제품이 바뀌었고, 제품마다 **아무것도 적지 않았을 때 하는 일이** 다르기 때문이에요.

![[네트워크_20-10_대표.svg]]

**기억할 세 줄**

1. Spring Cloud Gateway는 우리가 **짜는** 앱, KrakenD는 **설정만 쓰는** 완성품, AWS API Gateway는 **빌려 쓰는** 서비스예요.
2. 고르기 전에 기본값을 봐요. 오류 번호, 헤더, 기다리는 시간이 저마다 달라요.
3. 기능의 수가 아니라 **누가 고치고 누가 돌볼지**로 골라요.

## 0. 학습 정보

- **목표**
  - 세 제품을 만드는 방법과 맡는 사람으로 구분해요.
  - 제품을 바꿀 때 조용히 달라지는 것을 미리 찾아요.
  - 요청의 수로 값을 어림해 고른 까닭을 말해요.
- **선행 지식**: [[20-02_Gateway와_API_Gateway|20-02 Gateway와 API Gateway]], [[20-09_Nginx와_Apache와_HAProxy와_Envoy|20-09 Nginx와 Apache와 HAProxy와 Envoy]], [[15-04_토큰과_JWT|15-04 토큰과 JWT]]
- **난이도**: 보통
- **관련 장**: [[18-05_요청당_스레드와_이벤트_루프와_가상_스레드|18-05 요청당 스레드와 이벤트 루프와 가상 스레드]], [[20-07_실제_클라이언트_IP_식별|20-07 실제 클라이언트 IP 식별]], [[20-11_AWS_ALB와_NLB|20-11 AWS ALB와 NLB]], [[22-05_API_Gateway_패턴과_BFF|22-05 API Gateway 패턴과 BFF]], [[22-08_Circuit_Breaker와_Bulkhead|22-08 Circuit Breaker와 Bulkhead]], [[22-09_Rate_Limiting|22-09 Rate Limiting]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 제품의 구분 | 1 | 4 | 4 | 3 | 2 |
| 기본값의 차이 | 1 | 4 | 4 | 2 | 5 |
| 값과 상한 | 1 | 3 | 5 | 3 | 4 |

## 1. 한 문장 정의

- **Spring Cloud Gateway는** 스프링 부트 앱에 넣어 게이트웨이로 만드는 라이브러리예요.
- **KrakenD는** JSON 설정 파일 하나를 읽고 도는, Go로 만든 게이트웨이 프로그램이에요.
- **Amazon API Gateway는** AWS가 돌려 주고 요청의 수만큼 돈을 받는 관리형 게이트웨이예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 문지기를 두는 세 방법
> Spring Cloud Gateway는 문지기를 **우리가 가르치는** 거예요. 무엇이든 시킬 수 있지만 가르치는 일도 우리 몫이에요.
> KrakenD는 **지시서만 주면** 일하는 숙련된 문지기를 들이는 거예요. AWS는 문이 딸린 **건물에 세 드는** 거예요. 사람을 안 써도 되지만 건물의 규칙을 따라요.

**비유와 다른 점**은 숙련된 문지기도 우리 회사의 사정은 모른다는 거예요. 지시서에 없는 헤더는 **묻지 않고 버려요.**

## 3. 등장 배경

공통의 일을 문으로 모으자([[20-02_Gateway와_API_Gateway|20-02 Gateway와 API Gateway]]) 게이트웨이를 만드는 일 자체가 숙제가 됐어요. nginx 설정으로 시작한 곳은 토큰 확인과 답 합치기에서 막혔어요.

자바 팀은 익숙한 스프링으로 짜고 싶었고, 여러 언어를 쓰는 팀은 코드 없이 설정으로 끝내고 싶었어요. 서버를 돌볼 사람이 없는 팀은 통째로 빌리고 싶었고요. 세 제품은 이 세 사정에 하나씩 맞아요.

## 4. 핵심 개념

### 4.1 우리가 맡는 일이 달라요

![[네트워크_20-10_맡는_사람.svg]]

프로그램이 우리 것이면 무엇이든 고칠 수 있어요. 대신 라이브러리의 보안 수정도, 새벽의 메모리 부족도 우리 일이에요.

기본 기능으로 안 되는 일이 생겼을 때 갈리는 길이에요.

| | 없는 기능이 필요하면 |
|---|---|
| Spring Cloud Gateway | 자바로 필터를 써요. DB도 Redis도 그대로 써요 |
| KrakenD | 설정 안에 Lua나 CEL로 짧은 식을 써요 |
| AWS API Gateway | Lambda 함수를 따로 만들어 불러요 |

**정확히 말하면** KrakenD 무료판은 3.0판에서 **플러그인을 없앴어요.** 2.x판에서 Go 플러그인을 쓰던 곳은 그대로 못 올려요.

> [!note]- 더 깊이: Spring Cloud Gateway는 두 가지예요
> | | WebFlux판 | Web MVC판 |
> |---|---|---|
> | 이름 끝 | `-server-webflux` | `-server-webmvc` |
> | 도는 방식 | 이벤트 루프(Netty) | 요청마다 스레드 하나(Tomcat) |
> | 필터를 쓸 때 | 막는 코드를 넣으면 안 돼요 | 평소처럼 JDBC를 써도 돼요 |
>
> 앞에 붙는 이름은 둘 다 `spring-cloud-starter-gateway`예요. 2025.0판에서 이렇게 갈렸고 옛 이름은 쓰지 않기로 했어요. 가상 스레드를 켠 Web MVC판은 기다리는 요청이 많아도 OS 스레드를 붙잡지 않아요([[18-05_요청당_스레드와_이벤트_루프와_가상_스레드|18-05 요청당 스레드와 이벤트 루프와 가상 스레드]]). 이 장의 실습은 Web MVC판이에요.

### 4.2 KrakenD는 적은 것만 넘겨요

![[네트워크_20-10_버리는_헤더.svg]]

넘길 이름을 하나하나 적는 방식이에요. 손님이 꾸민 헤더가 서비스에 닿지 않아 안전해요([[20-02_Gateway와_API_Gateway|20-02 Gateway와 API Gateway]]). 대신 옮겨 온 첫날 **토큰과 요청 번호가 사라져요.**

**정확히 말하면** 문서에서 늘 넘긴다고 한 손님의 헤더는 `Content-Type` 하나예요.

> [!note]- 더 깊이: Spring Cloud Gateway가 반대로 빼놓는 것
> 손님의 헤더는 거의 다 넘기지만, `X-Forwarded-For`는 **지워요.** 실습에서 손님이 적은 값도, 문이 본 진짜 주소도 서비스에 닿지 않았어요.
>
> `spring.cloud.gateway.server.webmvc.trusted-proxies`에 믿을 앞쪽 주소를 정규식으로 적으면 그때부터 붙어요. 안 적으면 서비스의 로그에는 게이트웨이의 주소만 남아요([[20-07_실제_클라이언트_IP_식별|20-07 실제 클라이언트 IP 식별]]).

### 4.3 오류 번호를 바꿔 버려요

KrakenD는 서비스의 답을 **풀어서 다시 만들어요.** 그래서 답을 합치고 필드를 뺄 수 있어요. 대신 서비스가 200이나 201이 아닌 답을 주면 내용이 없는 **500**으로 답해요.

앱이 404를 보고 "없는 주문이에요"를 띄웠다면, 문을 바꾼 날부터 "서버 오류"가 떠요. 그대로 넘기게 하려면 `no-op`을 적어요. 이러면 합치기는 못 해요.

반대의 함정은 Spring Cloud Gateway에 있어요. 서비스가 늦거나 연결이 안 되면 504나 502가 아니라 **500**이에요. 게이트웨이의 예외를 스프링이 앱의 오류로 보기 때문이에요. 번호는 우리가 정해 줘야 해요(아래 설정 예시의 `Late` 클래스).

### 4.4 여럿을 합칠 때 하나가 늦으면

![[네트워크_20-10_모으다_늦으면.svg]]

KrakenD는 온 것만 담아 **200**으로 답해요. 다 모였는지는 `X-Krakend-Completed: false`가 알려 줘요. 이 헤더를 안 보는 앱은 이름이 빈 화면을 정상으로 알아요.

기다린 시간이 2초가 아니라 1.7초인 까닭은, 합칠 때 제한 시간의 85%까지만 기다리고 나머지를 합치는 데 남겨 두기 때문이에요.

Spring Cloud Gateway는 합치기를 직접 짜요. 하나가 없을 때 **전부 실패할지, 빈칸으로 둘지**도 우리가 정해요.

### 4.5 관리형은 천장이 있어요

AWS API Gateway는 서버를 늘려 주지만 넘을 수 없는 선이 있어요.

| | HTTP API | REST API |
|---|---|---|
| 답을 기다리는 시간 | 30초 | 29초(지역 API는 늘려 달라고 할 수 있어요) |
| 본문 | 10MB | 10MB |
| 헤더의 합 | 요청 줄까지 10,240바이트 | 20,480바이트 |
| 계정 전체 | 1초 10,000개 | 함께 씀 |
| 손님별 횟수, API 키 | 없어요 | 있어요 |
| 백만 개의 값(미국 동부) | 1.00달러 | 3.50달러 |

**계정 전체**라는 말이 무서워요. 시험용 API에 부하를 걸면 같은 계정의 **운영 API가** 429를 받을 수 있어요. 1초 10,000개는 신청해서 늘려요. 새로 생긴 지역 가운데는 2,500개로 시작하는 곳도 있어요.

30초가 넘는 일은 접수만 하고 바로 답해요. 결과는 나중에 묻거나 알려 줘요([[21-06_Webhook|21-06 Webhook]]).

### 4.6 횟수를 세는 자리가 달라요

| | 세는 자리 | 문이 4대이면 |
|---|---|---|
| KrakenD 무료판 | 저마다의 메모리 | 정한 수의 4배까지 |
| Spring Cloud Gateway | 우리가 골라요(메모리, Redis) | Redis면 정한 대로 |
| AWS API Gateway | AWS 안쪽 | 정한 대로, 하지만 **목표치** |

AWS의 문서는 이 제한을 "꼭 지키는 상한이 아니라 목표"라고 적어 놨어요. 돈이 걸린 상한은 서비스에서 한 번 더 세요([[22-09_Rate_Limiting|22-09 Rate Limiting]]).

## 5. 내부 구조

요청 하나가 지나는 자리를 견줘요.

| | Spring Cloud Gateway | KrakenD | AWS HTTP API |
|---|---|---|---|
| 고르기 | 조건(predicate) | `endpoint` | 라우트 |
| 확인하기 | Spring Security | `auth/validator` | JWT 승인자, Lambda |
| 바꾸기 | 필터 | `backend`의 규칙 | 매개변수 매핑 |
| 넘기기 | HTTP 클라이언트 | 파이프 | 통합(integration) |
| 상태를 두는 곳 | 우리가 정함 | 없음 | AWS |

KrakenD는 여러 대를 켜도 서로 이야기하지 않아요. 한 대가 죽어도 나머지가 그대로이고, 늘리기도 쉬워요. 횟수를 함께 못 세는 것이 그 값이에요.

> [!note]- 더 깊이: AWS API Gateway에서 우리 VPC의 서비스까지
> API Gateway는 우리 VPC 밖에 있어요. 안쪽의 서비스에 닿으려면 **VPC 링크**를 만들어 ALB나 NLB에 이어요. 그래서 흔한 모양은 API Gateway → VPC 링크 → ALB → Pod예요.
>
> 인터넷에 열린 ALB를 공인 주소로 부르게 할 수도 있어요. 이러면 손님이 게이트웨이를 돌아 ALB로 바로 올 수 있으니 막는 장치가 따로 필요해요.

## 6. 내부 동작 원리

KrakenD가 `/home/7/mina`를 받았을 때예요.

1. 설정에서 이 경로의 서비스 둘을 찾아요.
2. 적어 준 헤더와 쿼리만 남겨 요청 둘을 새로 만들어요.
3. 둘을 **동시에** 보내고 1.7초까지 기다려요.
4. 온 JSON을 풀어 필드를 한 덩어리로 모아요. 이름이 같은 필드는 하나만 남아요.
5. 모인 것을 다시 JSON으로 만들어 답해요. 하나라도 왔으면 200이에요.

Spring Cloud Gateway에서 규칙 하나로 넘길 때는 답을 풀지 않아요. 헤더를 다듬고 본문은 **흘려보내요.** 그래서 서비스의 번호와 글이 그대로 닿아요.

## 7. 시각화

```mermaid
flowchart TB
    A{"게이트웨이 서버를<br/>돌볼 사람이 있나요?"}
    A -->|"아니요"| B{"30초, 10MB,<br/>요청마다 내는 값이<br/>괜찮나요?"}
    B -->|"예"| C["AWS API Gateway"]
    B -->|"아니요"| D["ALB의 경로 규칙"]
    A -->|"예"| E{"문에서 우리만의<br/>코드가 필요한가요?"}
    E -->|"예, 자바 팀"| F["Spring Cloud Gateway"]
    E -->|"아니요"| G{"답을 자주<br/>합치나요?"}
    G -->|"예"| H["KrakenD"]
    G -->|"아니요"| I["nginx, Envoy를<br/>쓰는 제품"]
```

## 8. 실제 데이터 예시

토큰과 요청 번호를 붙여 보냈을 때 주문 서비스가 받은 것이에요. KrakenD의 기본 설정이에요.

```text
GET /orders/7
  Host: 172.28.79.11:7200
  User-Agent: KrakenD Version 3.0.7
  X-Forwarded-For: 172.28.78.10
  X-Forwarded-Host: api.example.com
  Accept-Encoding: gzip
```

**계산(한 달의 값)**: 1초에 평균 100개가 와요. HTTP API는 백만 개에 1달러예요.

- 한 달의 요청: 100 × 86,400초 × 30일 = 2억 5,920만 개
- HTTP API: 259.2 × 1.00달러 = **약 259달러**
- REST API: 259.2 × 3.50달러 = **약 907달러**

![[네트워크_20-10_값의_갈림길.svg]]

막대는 HTTP API의 값이에요. 게이트웨이를 돌릴 서버 두 대가 한 달 60달러라고 가정하면 6,000만 개, 1초에 **평균 23개**에서 값이 같아져요. 데이터를 내보내는 값과 사람의 시간은 뺐어요. 돌보는 사람의 하루가 60달러보다 비싸다면 답이 바뀌어요.

**켜지는 시간과 메모리.** 실습 컴퓨터에서 본 값이에요.

| | 켜고 첫 답까지 | 요청 2만 개쯤 뒤 메모리 |
|---|---|---|
| KrakenD | 0.2초 | 57MB |
| Spring Cloud Gateway | 4초 | 300MB |

문을 자주 늘리고 줄인다면 4초도 중요해요. 요청 하나를 넘기는 데는 둘 다 1ms쯤이라 이것으로는 고르지 않아요.

## 9. 실제 코드 및 설정 예시

**설정: Spring Cloud Gateway.** `uri`와 경로를 바꿔 쓰면 돼요. `read-timeout`을 안 적으면 실습에서 6초짜리 답도 끝까지 기다렸어요.

```yaml
spring:
  threads.virtual.enabled: true
  http.clients:
    connect-timeout: 1s
    read-timeout: 2s                      # 꼭 적어요
  cloud.gateway.server.webmvc:
    trusted-proxies: 10\.0\.0\..*         # 앞의 문. 적어야 X-Forwarded-For가 붙어요
    routes:
      - id: orders
        uri: http://10.0.10.87:8080
        predicates:
          - Path=/orders/**
```

**코드: 늦으면 504, 연결이 안 되면 502로 답하기.** 이 클래스가 없으면 둘 다 500이에요.

```java
@RestControllerAdvice
class Late {
    @ExceptionHandler
    ProblemDetail why(ResourceAccessException e) {
        boolean slow = e.getCause() instanceof HttpTimeoutException;
        return ProblemDetail.forStatus(slow ? 504 : 502);
    }
}
```

**설정: KrakenD에서 둘을 합치기.** 파일 맨 위의 `version`은 3.0판부터 **4**예요. 3이면 켜지지 않아요.

```json
{ "endpoint": "/home/{id}/{user}",
  "timeout": "2s",
  "input_headers": ["Authorization", "X-Request-Id"],
  "backend": [
    { "host": ["http://10.0.10.87:8080"], "url_pattern": "/orders/{id}" },
    { "host": ["http://10.0.10.88:8080"], "url_pattern": "/users/{user}" }
  ] }
```

**설정: KrakenD에서 번호와 본문을 그대로 넘기기.** 두 곳에 모두 `no-op`을 적어요.

```json
{ "endpoint": "/v2/orders/{id}",
  "output_encoding": "no-op",
  "input_headers": ["Authorization"],
  "input_query_strings": ["page"],
  "backend": [{ "host": ["http://10.0.10.87:8080"],
                "url_pattern": "/orders/{id}", "encoding": "no-op" }] }
```

**명령: AWS HTTP API의 경로에 횟수 제한 걸기.** 실행하지 않은 예시예요. `a1b2c3d4`와 `prod`를 우리 API의 것으로 바꿔요.

```bash
aws apigatewayv2 update-stage --api-id a1b2c3d4 --stage-name prod \
  --route-settings '{"GET /orders/{id}":
    {"ThrottlingRateLimit": 200, "ThrottlingBurstLimit": 100}}'
```

이 제한은 **모든 손님의 합**이에요. 손님마다 세려면 REST API의 사용 계획(usage plan)을 쓰거나 서비스에서 세요.

> [!note]- 더 깊이: 토큰을 확인하는 설정
> 셋 다 JWT의 서명을 공개 키로 스스로 확인해요([[15-04_토큰과_JWT|15-04 토큰과 JWT]]).
>
> | | 적는 곳 |
> |---|---|
> | Spring Cloud Gateway | `spring.security.oauth2.resourceserver.jwt.issuer-uri` |
> | KrakenD | `auth/validator`의 `jwk_url`, `alg`, `issuer`, `cache: true` |
> | AWS HTTP API | `create-authorizer --authorizer-type JWT`의 `Issuer`, `Audience` |
>
> KrakenD는 `cache`의 기본이 꺼짐이에요. 켜지 않으면 요청마다 인증 서버에서 키를 받아 와요.

## 10. 장점과 단점

| | 장점 | 단점 |
|---|---|---|
| Spring Cloud Gateway | 자바로 무엇이든, 스프링의 시험 도구를 그대로 | 앱 하나를 더 짜고 돌봐요 |
| KrakenD | 가볍고, 합치기가 설정 몇 줄 | 기본값이 낯설고, 일부 기능은 유료판에만 |
| AWS API Gateway | 돌볼 서버가 없고, 안 쓰면 0원 | 시간과 크기의 천장, 요청이 많으면 비싸요 |

## 11. 관련 기술과 비교

- **Kong, Apache APISIX**: nginx 위에 플러그인을 얹은 게이트웨이예요. 관리용 API와 화면으로 규칙을 바꿔요.
- **Envoy Gateway, Istio의 입구**: 쿠버네티스의 규칙으로 Envoy를 움직여요([[26-08_Ingress와_Gateway_API|26-08 Ingress와 Gateway API]]).
- **ALB**: 경로로 나누기와 로그인 확인까지는 돼요. 횟수 제한은 AWS WAF의 일이에요([[20-11_AWS_ALB와_NLB|20-11 AWS ALB와 NLB]]).
- **Google Cloud API Gateway, Azure API Management**: 다른 클라우드의 관리형 게이트웨이예요. 상한과 값이 저마다 달라요.

## 12. 실제 서비스 적용 사례

- **스프링으로 만든 서비스 열 개**: Spring Cloud Gateway가 자연스러워요. 회원 등급을 Redis에서 읽어 길을 나누는 필터도 팀이 바로 써요.
- **앱의 첫 화면이 서비스 다섯을 부를 때**: KrakenD로 한 번에 모으고 필요한 필드만 남겨요.
- **하루에 몇천 번 불리는 사내 API와 Lambda**: AWS HTTP API예요. 한 달에 몇 센트이고 돌볼 것이 없어요.

## 13. 장애 상황과 해결 방법

### 13.1 게이트웨이를 바꾼 날부터 로그인이 안 돼요

**상황**: nginx를 KrakenD로 바꾸자 모든 API가 500이에요. 서비스의 로그에는 401이 찍혀요.

**원인**: `Authorization`이 서비스에 닿지 않았어요. 서비스는 401을 줬고 KrakenD가 500으로 바꿨어요.

**확인**: 서비스에서 받은 헤더를 찍어 봐요. 토큰이 없으면 문이 버린 거예요.

**임시 해결**: 앞의 게이트웨이로 되돌려요. **근본 해결**: 경로마다 `input_headers`에 필요한 이름을 적고, 번호가 중요한 경로는 `no-op`으로 둬요. **재발 방지**: 옮기기 전에 앱이 쓰는 헤더, 쿼리, 오류 번호의 목록을 뽑아 두 문에 같은 요청을 보내 견줘요.

### 13.2 부하 시험을 하자 운영 API가 429예요

**상황**: 시험용 API에 1초 12,000개를 보냈더니, 손대지 않은 운영 API까지 429가 나요.

**원인**: AWS의 1초 10,000개는 계정과 지역에서 **함께** 써요.

**확인**: CloudWatch에서 같은 지역의 모든 API의 요청 수를 더해 봐요.

**임시 해결**: 시험을 멈춰요. **근본 해결**: 시험 계정을 따로 두고, 경로마다 상한을 걸어 하나가 다 쓰지 못하게 해요. **재발 방지**: 계정의 합이 상한의 70%를 넘으면 알리고, 미리 늘려 달라고 신청해요.

### 13.3 첫 화면에 가끔 이름이 비어요

**상황**: 오류는 없는데 손님 몇이 "이름이 안 보여요"라고 해요.

**원인**: 회원 서비스가 1.7초를 넘긴 요청이에요. KrakenD는 주문만 담아 200으로 답했어요.

**확인**: 응답에서 `X-Krakend-Completed: false`를 세요. 회원 서비스의 느린 시간대와 겹쳐요.

**임시 해결**: 회원 서비스를 늘려요. **근본 해결**: 앱이 이 헤더를 보고 빈자리만 다시 물어요. **재발 방지**: `false`의 비율을 지표로 남기고 알림을 걸어요. 200의 비율만 보면 안 보여요.

## 14. 자주 하는 오해

- **"게이트웨이는 넘기기만 하니 제품을 바꿔도 앱은 모른다."** 오류 번호, 헤더, 기다리는 시간이 달라져요.
- **"API Gateway는 AWS의 제품 이름이다."** 역할의 이름이기도 해요. AWS의 것은 그 가운데 하나예요.
- **"HTTP API는 REST API의 새 판이라 다 된다."** 싸고 단순한 쪽이에요. API 키, 캐시, WAF 연결은 REST API에만 있어요.
- **"관리형은 끝없이 늘어난다."** 계정의 상한까지예요.
- **"스프링 게이트웨이는 꼭 WebFlux로 짜야 한다."** Web MVC판이 있어요. 가상 스레드와 함께 쓰면 평소의 코드로 충분해요.

## 15. 실습

**환경**: Docker. [[20-01_Proxy의_종류|20-01 Proxy의 종류]]의 실습 망에서 문만 바꿔 켜요. web1은 주문, web2는 회원 서비스예요.

**준비: 게이트웨이 앱을 짓고 망과 두 서비스를 켜요.** `ask`는 걸린 시간과 번호를 함께 보여 줘요.

```bash
cd _examples/20-01
docker run --rm -v "$PWD/../20-10/scg:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
. ./lib.sh && . ../20-10/more.sh && up; shops
ask() { mina curl -s -m 12 -w '  [%{http_code}, %{time_total}초]\n' \
  "http://api.example.com$1" "${@:2}"; }
```

**KrakenD의 기본값: 404가 500이 되고, 6초짜리는 2초에 500, 토큰은 사라져요.**

```bash
krakend
ask /orders/404
ask /slow/7
ask /orders/7 -H 'Authorization: Bearer t' -H 'X-Request-Id: r-1'
got 6
```

**KrakenD의 `no-op`: 404와 토큰이 그대로 닿아요.**

```bash
ask /v2/orders/404 -H 'Authorization: Bearer t' -H 'X-Request-Id: r-1'
got 8
```

**KrakenD의 합치기: 회원이 늦으면 1.7초에 주문만 200으로 와요.**

```bash
ask /home/7/mina
ask /slow-home/7/mina -D - | grep -v Date
```

**KrakenD의 횟수 제한: 한꺼번에 스무 번 물으면 다섯 번쯤만 200이에요.**

```bash
mina sh -c 'for i in $(seq 20); do
  echo "url=http://api.example.com/limited/orders/7"; echo output=/dev/null
done | curl -s -w "%{http_code}\n" -K - | sort | uniq -c'
off krakend
```

**Spring Cloud Gateway의 기본값: 404와 토큰은 그대로, 6초도 기다려요.** `X-Forwarded-For`는 사라져요.

```bash
scg
ask /orders/404
ask '/orders/7?ms=6000'
ask /orders/7 -H 'Authorization: Bearer t' -H 'X-Forwarded-For: 1.2.3.4'
got 10
ask /home/7/mina
```

**시간 제한만 적으면 500, 예외를 바꿔 주면 504예요.**

```bash
scg --spring.http.clients.read-timeout=2s; ask '/orders/7?ms=6000'
scg --spring.http.clients.read-timeout=2s --late=on; ask '/orders/7?ms=6000'
```

**정리**: `down`

## 16. 핵심 요약

- 셋을 가르는 것은 기능이 아니라 프로그램과 서버를 **누가 맡는지**예요.
- KrakenD는 적은 헤더만 넘기고, 오류를 500으로 바꾸고, 2초에 끊어요. 모두 설정으로 바꿔요.
- Spring Cloud Gateway는 시간 제한과 오류 번호를 우리가 정해야 해요.
- AWS API Gateway는 30초, 10MB, 계정 전체 1초 10,000개라는 선이 있어요.
- 실무에서 특히: 문을 바꾸기 전에 헤더, 오류 번호, 시간 제한을 같은 요청으로 견줘요.
- 면접에서 특히: 고른 까닭을 팀의 언어, 돌볼 사람, 요청의 수로 말해요.
- 장애 분석에서 특히: 손님이 받은 500이 서비스의 것인지 문이 바꾼 것인지부터 갈라요.

## 17. 이해도 검증

1. **(객관식)** 서비스 다섯의 답을 코드 없이 합치기 가장 쉬운 것은? ① Spring Cloud Gateway ② KrakenD ③ AWS HTTP API ④ ALB
2. **(단답형)** KrakenD가 여러 답을 다 모았는지 알려 주는 응답 헤더는?
3. **(단답형)** AWS API Gateway가 VPC 안쪽의 서비스에 닿게 해 주는 것은?
4. **(계산)** HTTP API가 백만 개에 1달러예요. 1초에 평균 20개가 오면 한 달(30일) 값은?
5. **(계산)** KrakenD의 합치는 경로에 `timeout`을 4초로 적었어요. 하나가 답하지 않을 때 손님은 몇 초 뒤에 답을 받나요?
6. **(서술형)** KrakenD가 손님의 헤더를 기본으로 버리는 까닭과 그 값을 설명해 보세요.
7. **(동작 원리)** KrakenD에서 `no-op`을 쓰면 왜 답을 합칠 수 없나요?
8. **(장애 분석)** Spring Cloud Gateway로 바꾼 뒤 모든 손님의 주소가 같게 찍혀요. 무엇을 보나요?
9. **(설계)** 하루 5천 번 불리는 사내 API예요. 게이트웨이를 맡을 사람이 없어요. 무엇을 고르고, 언제 다시 생각하나요?

> [!success]- 정답과 해설
> 1. **합치기 쉬운 것**: KrakenD. Spring Cloud Gateway는 코드를 짜고, AWS는 Lambda를 더해야 해요.
> 2. **다 모였는지**: `X-Krakend-Completed`.
> 3. **VPC에 닿기**: VPC 링크.
> 4. **한 달의 값**: 20 × 86,400 × 30 = 5,184만 개, 약 52달러.
> 5. **기다린 시간**: 4 × 0.85 = 3.4초.
> 6. **헤더를 버리는 까닭**: 손님이 꾸민 헤더가 서비스에 닿지 않아요. 대신 필요한 이름을 경로마다 적어야 하고, 빠뜨리면 토큰이나 요청 번호가 조용히 사라져요.
> 7. **`no-op`과 합치기**: 합치려면 답을 풀어 필드를 꺼내야 해요. `no-op`은 답을 풀지 않고 그대로 흘려보내요.
> 8. **같은 주소**: `trusted-proxies`가 비어 `X-Forwarded-For`가 지워졌어요. 앞의 로드밸런서 주소를 적고, 서비스가 그 헤더를 읽는지도 봐요.
> 9. **사내 API**: AWS HTTP API. 한 달 15만 번이라 1달러가 안 돼요. 30초가 넘는 일이 생기거나, 요청이 한 달 수천만 번이 되거나, 문에서 우리만의 규칙이 필요해지면 다시 생각해요.

## 18. 예상 기술 면접 질문

**Q1. API 게이트웨이로 왜 이 제품을 골랐나요?**

- 답변: 팀이 자바를 쓰고, 회원 등급에 따라 길을 나누는 규칙이 있어 Spring Cloud Gateway를 골랐어요. 앱을 하나 더 돌보는 부담이 있어서, 규칙이 단순했다면 관리형을 골랐을 거예요.
- 꼬리 질문: 관리형으로 옮기면 무엇부터 확인하나요? (30초와 10MB를 넘는 요청이 있는지, 계정의 1초 상한, 요청 수로 셈한 값이에요.)

**Q2. 게이트웨이가 여러 서비스의 답을 합치는데 하나가 실패하면 어떻게 하나요?**

- 답변: 화면에 꼭 있어야 하는 것이면 전체를 실패로 답해요. 없어도 되는 것이면 빼고 답하되, 빠졌다는 표시를 함께 줘요.
- 꼬리 질문: 표시 없이 200만 주면요? (앱도 지표도 정상으로 알아서 고장을 늦게 찾아요.)

## 19. 참고 자료

2026-12-24에 확인했어요. KrakenD와 Spring Cloud Gateway의 번호, 헤더, 시간, 메모리는 직접 봤어요. AWS의 동작과 값은 문서로만 봤고, 값은 바뀔 수 있어요. Kong, APISIX, 다른 클라우드의 제품은 돌려 보지 않았어요.

- [Spring Cloud Gateway: Server Web MVC Starter](https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webmvc/starter.html)
- [Spring Cloud Gateway 저장소의 HttpHeadersFilters 문서](https://github.com/spring-cloud/spring-cloud-gateway/blob/main/docs/modules/ROOT/pages/spring-cloud-gateway-server-webmvc/httpheadersfilters.adoc): `trusted-proxies`
- [Spring Cloud 2025.0 Release Notes](https://github.com/spring-cloud/spring-cloud-release/wiki/Spring-Cloud-2025.0-Release-Notes): 두 판의 이름
- [KrakenD: Endpoint Configuration](https://www.krakend.io/docs/endpoints/): 2초, 헤더와 쿼리의 기본값
- [KrakenD: Parameter Forwarding](https://www.krakend.io/docs/endpoints/parameter-forwarding/)
- [KrakenD: Status Codes](https://www.krakend.io/docs/endpoints/status-codes/)
- [KrakenD: Rate Limiting API Gateway Endpoints](https://www.krakend.io/docs/endpoints/rate-limit/)
- [KrakenD CE v3.0 Released](https://www.krakend.io/blog/krakend-3.0-release-notes/): `version` 4, 플러그인 제거
- [Lura(KrakenD의 엔진)의 merging.go](https://github.com/luraproject/lura/blob/master/proxy/merging.go): 제한 시간의 85%
- [AWS: Choose between REST APIs and HTTP APIs](https://docs.aws.amazon.com/apigateway/latest/developerguide/http-api-vs-rest.html)
- [AWS: HTTP API quotas](https://docs.aws.amazon.com/apigateway/latest/developerguide/http-api-quotas.html), [REST API quotas](https://docs.aws.amazon.com/apigateway/latest/developerguide/api-gateway-execution-service-limits-table.html), [계정의 상한](https://docs.aws.amazon.com/apigateway/latest/developerguide/limits.html)
- [AWS: Throttle requests to your REST APIs](https://docs.aws.amazon.com/apigateway/latest/developerguide/api-gateway-request-throttling.html): "목표치"라는 말
- [AWS: Amazon API Gateway pricing](https://aws.amazon.com/api-gateway/pricing/)
