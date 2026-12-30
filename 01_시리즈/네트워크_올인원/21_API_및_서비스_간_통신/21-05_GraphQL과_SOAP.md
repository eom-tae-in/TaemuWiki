---
id: "21-05"
title: "GraphQL과 SOAP"
part: "21 API 및 서비스 간 통신"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Spring Boot 4.2.1(Spring GraphQL, Spring Web Services), JDK 25"
tags: [network]
aliases: [GraphQL, SOAP, WSDL, 스키마, schema, 리졸버, resolver, N+1, DataLoader, BatchMapping, 오버페칭, over-fetching, 언더페칭]
---

# 21-05. GraphQL과 SOAP

**화면 하나를 그리는 데 요청 일곱 번, 어떻게 한 번으로 줄일까요?**

> **한 문장 답**: 필요한 것의 모양을 통째로 적어 보내면, 서버가 그 모양대로 모아서 한 번에 돌려줘요.

![[네트워크_21-05_대표.svg]]

**기억할 세 줄**

1. GraphQL은 **손님이 답의 모양을** 정해요. SOAP은 **약속 문서가** 모든 것을 정해요.
2. 왕복은 줄지만 서버 안의 일은 그대로예요. 모아서 찾지 않으면 오히려 늘어요.
3. 손님이 물음을 마음대로 적으니 **깊이와 양의 상한을** 꼭 둬요.

## 0. 학습 정보

- **목표**
  - GraphQL이 줄이는 것과 줄이지 못하는 것을 나눠요.
  - 대여마다 자전거를 따로 찾는 문제를 찾고 고쳐요.
  - SOAP 메시지를 읽고, 바깥 기관과 이을 때 무엇을 확인할지 알아요.
- **선행 지식**: [[21-02_REST와_RESTful_API|21-02 REST와 RESTful API]], [[21-03_RPC와_gRPC|21-03 RPC와 gRPC]]
- **난이도**: 보통
- **관련 장**: [[14-10_SPA와_렌더링_방식|14-10 SPA와 렌더링 방식]], [[16-01_캐시의_원리와_종류|16-01 캐시의 원리와 종류]], [[21-11_통신_방식_선택과_호출_비용|21-11 통신 방식 선택과 호출 비용]], [[22-05_API_Gateway_패턴과_BFF|22-05 API Gateway 패턴과 BFF]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| GraphQL의 물음과 답 | 3 | 3 | 2 | 4 | 3 |
| N+1과 모아 찾기 | 3 | 5 | 2 | 5 | 5 |
| SOAP와 WSDL | 2 | 2 | 2 | 2 | 2 |

## 1. 한 문장 정의

- **GraphQL은** 받고 싶은 필드를 손님이 적어 보내는 질의 언어와, 그것을 풀어 주는 서버의 규칙이에요.
- **SOAP은** XML 봉투에 부탁을 담아 보내는, W3C가 정한 메시지 규격이에요.
- **스키마(schema)는** 어떤 타입과 필드가 있는지 적은 약속이에요. 둘 다 꼭 있어야 해요.

## 2. 쉽게 이해하기

> [!tip] 비유: 뷔페, 정식, 공문
> REST는 정식이에요. 메뉴마다 나오는 것이 정해져 있어요. GraphQL은 주문서에 먹을 것만 적는 뷔페예요. SOAP은 정해진 양식의 공문이에요. 칸을 모두 채우고 도장까지 찍어야 받아 줘요.

**비유와 다른 점**은 뷔페의 주방이에요. 주문서 한 장으로 줄었어도 **주방은 요리를 모두 해야** 해요. 주문서에 "모든 요리를 겹겹이"라고 적으면 주방이 멈춰요.

## 3. 등장 배경

SOAP은 2000년 무렵 회사끼리 시스템을 잇기 위해 퍼졌어요. 보안, 서명, 거래까지 XML 규격으로 정했어요. 튼튼했지만 무거워서 웹과 앱은 REST로 옮겨 갔어요.

스마트폰이 나오자 REST의 불편도 보였어요. 느린 무선에서 화면 하나를 위해 여러 번 다녀와야 했고, 안 쓰는 필드까지 받았어요. 페이스북이 2012년부터 앱에 쓰던 방법을 2015년에 공개한 것이 GraphQL이에요.

## 4. 핵심 개념

### 4.1 한 번에 묻고, 적은 것만 받아요

```graphql
{ user(id: 1) { name
    rentals(last: 5) { minutes bike { place battery } } } }
```

REST로는 사람, 대여 목록, 자전거 다섯 대를 물어야 해요. **앞의 답을 받아야 다음을 물을 수** 있어서 왕복이 세 번이에요. 자전거 다섯 대는 한꺼번에 물었어요.

왕복이 2ms인 데이터센터 안이라면 이 차이는 몇 ms예요. GraphQL의 이득은 **멀리 있는 손님에게** 커요.

### 4.2 필드마다 값을 찾는 함수가 불려요

이 함수를 **리졸버(resolver)라고** 해요. `rentals`가 20건을 주면 `bike` 함수는 20번 불려요.

![[네트워크_21-05_하나씩_모아서.svg]]

사람 한 번, 대여 목록 한 번에 자전거 20번을 더해 22번이에요. 이것이 **N+1 문제예요.** 번호를 모아 한꺼번에 찾으면 자전거도 한 번이에요.

```text
DB bikes in [8, 9, 10, …]
```

**정확히 말하면** GraphQL만의 문제가 아니에요. JPA나 REST에서도 생겨요. 다만 GraphQL은 손님이 물음을 바꾸는 것만으로 생겨서 **개발할 때 안 보여요.**

### 4.3 짧은 물음이 서버를 멈출 수 있어요

사람 → 대여 → 자전거 → 탄 사람 → 그 사람의 대여로 돌고 도는 물음이에요.

![[네트워크_21-05_깊이.svg]]

한 번 겹칠 때마다 대여 5건 × 탄 사람 3명, 15배쯤 늘어요. 세 번 겹친 147글자의 답은 100KB였어요. 요청 **수를** 세는 제한은 이것을 한 번으로 봐요.

깊이의 상한을 8로 두자 바로 거절했어요.

```text
{"errors":[{"message":"maximum query depth exceeded 11 > 8", …}]}
```

넓게 퍼지는 물음은 깊이로 못 막아요. 목록의 개수에도 상한을 두고, 우리 앱만 쓰는 API라면 **미리 등록한 물음만** 받아요.

### 4.4 실패해도 200일 수 있어요

없는 자전거를 물었더니 HTTP는 200이고, 본문에 `errors`와 `"bike": null`이 함께 왔어요. 여러 가지를 한 번에 물으니 **일부만 실패할 수** 있어서예요.

**언제 깨지나**: 상태 코드만 세면 오류율이 0%예요. 본문의 `errors`를 세는 지표를 둬요.

> [!note]- 더 깊이: 상태 코드는 받는 형식에 따라 달라져요
> 필드 이름을 틀린 물음을 두 가지로 보내 봤어요.
>
> | 요청의 `Accept` | 상태 |
> |---|---|
> | 안 적음(`application/json`) | 200 |
> | `application/graphql-response+json` | 400 |
>
> 뒤의 것은 "GraphQL over HTTP"라는 규격의 형식이에요. 2026년 12월에도 초안이에요. 초안은 일부만 성공한 답에 `294`라는 새 상태를 권하지만, 실습의 스프링은 200을 줬어요.

### 4.5 SOAP은 봉투 하나에 모두 담아요

![[네트워크_21-05_봉투.svg]]

주소도 메서드도 하나예요. `/services`에 POST로 보내면, 서버가 **Body 속의 이름을** 보고 할 일을 골라요. Header에는 서명처럼 부탁과 따로 처리할 것을 담아요.

무엇을 부를 수 있는지는 **WSDL(Web Services Description Language)이라는** XML 문서에 모두 적혀 있어요. 도구가 이 문서를 읽고 자바 코드를 만들어 줘요. gRPC의 `.proto`와 같은 자리예요.

## 5. 내부 구조

| | GraphQL | SOAP |
|---|---|---|
| 주소 | `/graphql` 하나 | `/services` 하나 |
| 메서드 | 보통 POST | POST(HTTP로 보낼 때) |
| 약속 | 스키마(`.graphqls`) | WSDL과 XSD |
| 답의 모양 | 물은 모양 그대로 | XSD가 정한 모양 |
| 실패 | `errors` 배열 | `Fault` 요소와 HTTP 500 |
| 읽기, 쓰기, 구독 | `query`, `mutation`, `subscription` | 구분이 없어요 |

`subscription`은 값이 바뀔 때마다 받는 것이에요. WebSocket이나 SSE로 날라요([[19-02_Server-Sent_Events|19-02 Server-Sent Events]]).

## 6. 내부 동작 원리

### 6.1 GraphQL 서버가 물음을 푸는 순서

1. 글자를 읽어 나무 모양으로 만들어요.
2. 스키마와 견줘 없는 필드와 틀린 타입을 걸러요. 여기서 걸리면 아무것도 실행하지 않아요.
3. 깊이와 복잡도의 상한을 봐요.
4. 위에서부터 층마다 리졸버를 불러요.
5. 같은 층에서 필요한 번호를 모았다가 한 번에 찾아요.
6. 물은 모양대로 JSON을 만들어요.

### 6.2 캐시가 어려운 까닭

모두 `POST /graphql`이라 중간의 캐시는 무엇을 묻는지 몰라요([[21-02_REST와_RESTful_API|21-02 REST와 RESTful API]]). 물음을 서버에 미리 등록하고 **번호만 GET으로** 보내면 HTTP 캐시를 쓸 수 있어요.

## 7. 시각화

```mermaid
sequenceDiagram
    participant C as 손님
    participant S as 서버
    participant D as DB
    rect rgb(253, 240, 228)
    C->>S: GET /users/1
    S-->>C: mina
    C->>S: GET /users/1/rentals
    S-->>C: 자전거 번호 8~12
    C->>S: GET /bikes/8 … /bikes/12
    S-->>C: 자전거 다섯 대
    end
    rect rgb(232, 247, 236)
    C->>S: POST /graphql (화면의 모양)
    S->>D: 사람
    S->>D: 대여 목록
    S->>D: 자전거 8~12를 한꺼번에
    S-->>C: 화면에 필요한 것 모두
    end
```

## 8. 실제 데이터 예시

GraphQL의 답은 물은 모양과 같아요.

```json
{"data":{"user":{"name":"mina","rentals":[
  {"minutes":10,"bike":{"place":"마포"}},
  {"minutes":20,"bike":{"place":"강남"}}]}}}
```

SOAP으로 자전거 8번을 물은 답이에요. 보기 좋게 줄을 나눴어요.

```xml
<SOAP-ENV:Envelope xmlns:SOAP-ENV="http://schemas.xmlsoap.org/soap/envelope/">
  <SOAP-ENV:Header/>
  <SOAP-ENV:Body>
    <GetBikeResponse xmlns="http://example.com/bike">
      <id>8</id><place>마포</place><battery>4</battery>
    </GetBikeResponse>
  </SOAP-ENV:Body>
</SOAP-ENV:Envelope>
```

값은 세 개인데 265바이트예요. 같은 값이 JSON으로는 37바이트예요.

**계산(왕복이 화면에 주는 영향)**: 왕복 100ms, 세 층의 자료예요.

- REST: 100 × 3 = 300ms에 서버의 시간을 더해요. 실습은 360ms였어요.
- GraphQL: 100 × 1 = 100ms에 더해요. 실습은 134ms였어요.
- 왕복이 2ms라면 6ms와 2ms예요. **4ms를 아끼려고** 새 도구를 들이는 셈이에요.

## 9. 실제 코드 및 설정 예시

**설정: 스키마.** `src/main/resources/graphql/`에 두면 스프링이 읽어요.

```graphql
type Query  { user(id: ID!): User }
type User   { id: ID!  name: String!  rentals(last: Int = 5): [Rental!]! }
type Rental { id: ID!  minutes: Int!  bike: Bike! }
type Bike   { id: ID!  place: String!  battery: Int! }
```

**코드: 하나씩 찾기.** `Rental`마다 한 번씩 불려요.

```java
@SchemaMapping
Bike bike(Rental rental) { return db.bike(rental.bikeId()); }
```

**코드: 모아서 찾기.** 같은 층의 `Rental`을 모두 모아 한 번만 불려요.

```java
@BatchMapping
Map<Rental, Bike> bike(List<Rental> rentals) {
    var ids = rentals.stream().map(Rental::bikeId).distinct().toList();
    var found = db.bikes(ids).stream().collect(toMap(Bike::id, b -> b));
    return rentals.stream().collect(toMap(r -> r, r -> found.get(r.bikeId())));
}
```

**코드: 깊이의 상한.** 우리 화면 중 가장 깊은 것보다 조금 크게 잡아요.

```java
@Bean
Instrumentation depth() { return new MaxQueryDepthInstrumentation(8); }
```

**설정: 스키마를 바깥에 보여 주지 않기.** 기본은 누구나 스키마를 물어볼 수 있어요. 개발 도구가 쓰는 기능이에요.

```properties
spring.graphql.schema.introspection.enabled=false
```

## 10. 장점과 단점

| | 장점 | 단점 |
|---|---|---|
| GraphQL | 왕복이 줄어요. 화면이 바뀌어도 서버를 안 고쳐요 | 캐시, 권한, 비용 계산을 필드마다 생각해요 |
| SOAP | 약속이 엄격하고 서명과 암호 규격이 있어요 | 무겁고, 도구 없이 다루기 힘들어요 |

## 11. 관련 기술과 비교

| 상황 | 고를 것 |
|---|---|
| 화면이 여럿이고 모양이 자주 바뀜 | GraphQL |
| 화면이 하나이고 우리가 함께 만듦 | 화면 전용 REST 주소, 곧 BFF([[22-05_API_Gateway_패턴과_BFF\|22-05 API Gateway 패턴과 BFF]]) |
| 우리 서버끼리 | gRPC([[21-03_RPC와_gRPC\|21-03 RPC와 gRPC]]) |
| 은행, 공공기관이 정해 준 규격 | 그쪽이 주는 대로. SOAP이면 SOAP |

BFF는 REST 주소 하나가 화면 하나에 필요한 것을 모아 주는 방법이에요. 화면이 적으면 **왕복을 줄이는 이득은 같고** 할 일은 더 적어요.

## 12. 실제 서비스 적용 사례

- **GitHub**: REST와 GraphQL을 함께 열어요. GraphQL에는 물음의 무게로 셈하는 한도가 있어요.
- **공공기관과 금융 연계**: 옛 연동 규격에 SOAP과 WSDL이 남아 있어요. 새로 고를 일은 드물어도 이어 붙일 일은 있어요.
- **회사 안의 통합 문**: 여러 서비스의 스키마를 하나로 합쳐 앱에 보여 줘요(federation). 팀이 여럿일 때 쓰는 구조예요.

## 13. 장애 상황과 해결 방법

### 13.1 앱을 배포하자 데이터베이스가 느려졌어요

**상황**: 서버는 그대로인데 SQL 수가 스무 배가 됐어요.

**원인**: 새 화면이 목록에 `bike { place }`를 더했어요. 대여마다 SQL이 하나씩 나가요.

**확인**: 요청 하나의 SQL 수를 세요. 같은 모양의 `WHERE id = ?`가 줄지어 있어요.

**임시 해결**: 목록의 개수 상한을 줄여요. **근본 해결**: `@BatchMapping`으로 모아 찾아요. **재발 방지**: 요청 하나의 SQL 수를 테스트에서 확인해요.

### 13.2 요청 몇 개에 서버가 멈춰요

**상황**: 1초에 두세 번뿐인데 CPU와 메모리가 가득 차요.

**원인**: 겹겹이 도는 물음이에요. 실습에서는 하나에 DB를 1,450번 불렀어요.

**확인**: 느린 요청의 물음을 로그로 남겨 깊이와 목록의 개수를 봐요.

**임시 해결**: 그 손님을 막아요. **근본 해결**: 깊이와 복잡도에 상한을 둬요. **재발 방지**: 우리 앱의 물음만 등록해 두고 나머지는 거절해요.

### 13.3 기관 연동이 갑자기 500이에요

**상황**: SOAP 호출이 모두 500이고, 본문에 `Fault`가 있어요.

**원인**: 상대가 XSD에 필수 요소를 더했거나, 서명에 쓰는 인증서가 끝났어요.

**확인**: `faultstring`을 읽고, 지금의 WSDL을 받아 우리가 가진 것과 견줘요.

**임시 해결**: 상대에게 옛 규격을 잠시 받아 달라고 해요. **근본 해결**: 새 WSDL로 코드를 다시 만들어요. **재발 방지**: WSDL을 날마다 받아 바뀌면 알리고, 인증서의 끝나는 날을 지켜봐요.

## 14. 자주 하는 오해

- **"GraphQL은 데이터베이스 언어다."** 이름의 QL 때문에 헷갈려요. 서버가 어디서 값을 찾든 상관없어요.
- **"GraphQL을 쓰면 데이터베이스 부담이 준다."** 줄어드는 것은 왕복이에요. SQL은 오히려 늘 수 있어요.
- **"GraphQL이 REST를 대신한다."** 캐시와 단순함이 중요한 곳은 REST가 나아요. 함께 쓰는 회사가 많아요.
- **"SOAP은 HTTP로만 보낸다."** 규격은 나르는 방법을 정해 두지 않았어요. 실제로는 대부분 HTTP예요.

## 15. 실습

**환경**: [[21-01_API와_통신_방식의_분류|21-01 API와 통신 방식의 분류]]의 실습망(왕복 100ms), 같은 자료를 REST, GraphQL, SOAP으로 여는 스프링 앱. DB는 부를 때마다 5ms를 쉬는 흉내예요.

**준비: 앱을 만들고 켜요.**

```bash
cd _examples/21-05/shop
docker run --rm -v "$PWD:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
cd ../../21-01 && . ./lib.sh && . ../21-05/more.sh
up 100; app 21-05/shop
```

**화면 하나: REST는 일곱 번에 약 360ms, GraphQL은 한 번에 약 130ms예요.**

```bash
me java /ex/21-05/Screen.java
```

**모아서와 하나씩: DB를 부른 수가 3번과 22번이에요.** 맨 처음 `/asked`는 수를 0으로 되돌려요.

```bash
rtt 2; q='{ user(id: 1) { rentals(last: 20) { bike { place } } } }'
get /asked -o /dev/null; gql "$q" -o /dev/null; get /asked
app 21-05/shop --lab.batch=false; gql "$q" -o /dev/null; get /asked
```

**겹치는 물음: 8번, 99번, 1,450번으로 늘어요.** 세 번 겹친 것은 8초쯤 걸려요.

```bash
app 21-05/shop
for d in 1 2 3; do gql "$(deep $d)" -o /dev/null; get /asked; done
```

**상한 두기: 바로 거절해요.**

```bash
app 21-05/shop --lab.depth=8; gql "$(deep 3)"
```

**SOAP: 8번은 200, 999번은 500과 `Fault`예요.**

```bash
soap 8; soap 999; get /services/bike.wsdl | head -20
```

**정리**: `down`

## 16. 핵심 요약

- GraphQL은 왕복과 안 쓰는 필드를 줄여요. 멀고 느린 손님에게 이득이 커요.
- 서버 안에서는 모아 찾기가 꼭 필요해요.
- 깊이, 목록의 개수, 등록된 물음으로 비용을 묶어요.
- 실무에서 특히: 화면이 몇 개뿐이면 화면 전용 REST 주소로도 충분해요.
- 면접에서 특히: 오버페칭과 언더페칭을 푸는 대신 N+1, 캐시, 권한이 숙제로 남는다고 말해요.
- 장애 분석에서 특히: 요청 수가 아니라 **요청 하나가 만든 SQL 수를** 봐요.

## 17. 이해도 검증

1. **(객관식)** GraphQL이 줄여 주지 않는 것은?
   ① 왕복 횟수 ② 안 쓰는 필드 ③ SQL의 수 ④ 주소의 수
2. **(단답형)** 필드의 값을 찾아 주는 함수를 무엇이라고 하나요?
3. **(단답형)** SOAP 서비스의 약속을 적은 문서는?
4. **(계산)** 게시글 30개와 글마다 작성자를 하나씩 찾아요. SQL은 몇 번인가요? 모아 찾으면요?
5. **(계산)** 왕복 80ms, 서버에서 층마다 10ms가 걸려요. 네 층의 자료를 REST와 GraphQL로 받으면 각각 몇 ms인가요?
6. **(서술형)** 1초 100번이라는 요청 수 제한이 GraphQL에서 부족한 까닭을 설명해 보세요.
7. **(동작 원리)** 같은 층의 번호를 모을 수 있는 까닭은 무엇인가요?
8. **(장애 분석)** GraphQL API의 5xx는 0건인데 손님은 빈 화면을 봐요. 무엇을 확인하나요?
9. **(설계)** 앱 화면 셋, 웹 화면 둘인 서비스예요. GraphQL과 화면 전용 REST 중 무엇을 고르고, 언제 다시 생각할까요?

> [!success]- 정답과 해설
> 1. **줄지 않는 것**: SQL의 수예요. 모아 찾지 않으면 늘기도 해요.
> 2. **값을 찾는 함수**: 리졸버.
> 3. **SOAP의 약속**: WSDL.
> 4. **게시글과 작성자**: 하나씩이면 1 + 30 = 31번, 모으면 2번이에요.
> 5. **네 층의 시간**: REST는 (80 + 10) × 4 = 360ms, GraphQL은 80 + 10 × 4 = 120ms예요.
> 6. **요청 수 제한의 부족**: 요청 하나의 무게가 수백 배까지 달라요. 물음의 깊이와 목록의 개수로 셈한 비용을 제한해야 해요.
> 7. **모으기의 원리**: 층마다 차례로 실행해요. 한 층의 부모를 모두 구한 뒤라서, 다음 층에 필요한 번호를 다 알아요.
> 8. **보이지 않는 오류**: 200인 답의 본문에 `errors`가 있는지 봐요. 필수 필드(`!`)가 실패하면 그 위의 값까지 null이 돼서 화면이 통째로 비기도 해요.
> 9. **화면 다섯**: 화면 전용 REST로 시작해요. 화면마다 주소를 고치느라 서버 배포가 앱을 못 따라가면 GraphQL을 생각해요.

## 18. 예상 기술 면접 질문

**Q1. GraphQL의 장점과, 도입할 때 조심할 점은 무엇인가요?**

- 답변: 화면에 필요한 것만 한 번에 받아 왕복과 전송량이 줄어요. 대신 N+1을 모아 찾기로 막고, 깊이와 복잡도에 상한을 두고, HTTP 캐시 대신 다른 캐시를 마련해야 해요. 오류가 200으로 오니 감시도 본문을 봐야 해요.
- 꼬리 질문: 권한은 어디서 확인하나요? (주소가 하나라 문에서 막을 수 없어요. 필드나 리졸버, 되도록 그 안의 서비스에서 확인해요.)

**Q2. SOAP 연동을 맡으면 무엇부터 확인하나요?**

- 답변: WSDL과 XSD를 받아 코드를 만들고, 주소, 인증서와 서명 방식, 제한 시간, 시험 환경이 있는지 확인해요. 요청과 응답의 원문을 남기되 개인 정보는 가려요.
- 꼬리 질문: 우리 서비스 안쪽까지 SOAP의 모양을 쓰나요? (아니요. 연동하는 곳 하나에서 우리 모델로 바꿔요. 상대가 바뀌어도 거기만 고쳐요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 요청 수와 시간, DB 호출 수, 깊이 상한, 상태 코드, SOAP의 답은 직접 봤어요. 구독, 물음 등록, 서명은 문서로만 봤어요.

- [GraphQL Specification](https://spec.graphql.org/): 스키마, 실행 순서, 오류
- [GraphQL over HTTP](https://graphql.github.io/graphql-over-http/draft/): 상태 코드와 형식(초안)
- [GraphQL: Serving over HTTP](https://graphql.org/learn/serving-over-http/)
- [Spring Boot: Spring for GraphQL](https://docs.spring.io/spring-boot/reference/web/spring-graphql.html): 스키마 위치, `/graphql`, 스키마 물어보기 끄기
- [SOAP 1.2 Part 1: Messaging Framework](https://www.w3.org/TR/soap12-part1/): 봉투의 구조, 나르는 방법이 HTTP만은 아님
