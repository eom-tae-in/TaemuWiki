---
id: "07-00"
title: "HTTP 클라이언트와 다양한 API 스타일"
part: "07 HTTP 클라이언트와 다양한 API 스타일"
track: "웹"
type: part
tags: [spring, spring/web, moc]
---

# 07. HTTP 클라이언트와 다양한 API 스타일

> [!abstract] 다른 서버를 부르는 법, REST 말고 다른 API들
> 현대 백엔드는 외부 API를 호출하는 일이 받는 일만큼 많아요. RestTemplate이 7.1에서 공식 deprecated 되는 지금, 클라이언트 선택과 장애 대비가 중요해졌어요.
>
> 📚 7개 장 · ⭐ 핵심 1개 · 🎬 애니메이션 1개 · 🗺 [[00-00_스프링_올인원_지도|전체 지도로]]

## 이 파트를 마치면

- [ ] RestTemplate·RestClient·WebClient·HTTP 인터페이스 중 상황에 맞는 것을 고를 수 있다
- [ ] 타임아웃·재시도·SSRF 방어까지 갖춘 클라이언트를 설정할 수 있다
- [ ] GraphQL·gRPC·SOAP 같은 API 스타일을 스프링으로 구현할 수 있다

## 파트 지도

```mermaid
flowchart LR
    subgraph S0["HTTP 클라이언트"]
        direction TB
        C07_01["07-01 ⭐<br>HTTP 클라이언트 지도"]
        C07_02["07-02<br>RestClient 완전<br>정복"]
        C07_01 --> C07_02
        C07_03["07-03 🎬<br>HTTP 인터페이스<br>클라이언트"]
        C07_02 --> C07_03
        C07_04["07-04<br>HTTP 클라이언트 실전"]
        C07_03 --> C07_04
    end
    subgraph S1["다양한 API 스타일"]
        direction TB
        C07_05["07-05<br>Spring for<br>GraphQL"]
        C07_06["07-06<br>Spring gRPC"]
        C07_05 --> C07_06
        C07_07["07-07<br>Spring Web<br>Services<br>(SOAP)와 레거시 연동"]
        C07_06 --> C07_07
    end
    S0 --> S1
    classDef l1 fill:#EBFBEE,stroke:#2B8A3E,color:#1F2328
    classDef l2 fill:#FFF9DB,stroke:#F08C00,color:#1F2328
    classDef l3 fill:#FFF5F5,stroke:#E03131,color:#1F2328
    class C07_01,C07_07 l1
    class C07_02,C07_03,C07_05,C07_06 l2
    class C07_04 l3
```

> 🟢 입문 · 🟡 실무 · 🔴 심화 — 색은 난이도, ⭐는 면접·실무 빈출, 🎬는 애니메이션이 들어가는 장이에요.

## HTTP 클라이언트

| | 장 | 이 장이 답하는 질문 | 난이도 | ⭐ | 🎬 |
|:-:|---|---|:-:|:-:|:-:|
| ✅ | [[07-01_HTTP_클라이언트_지도\|07-01 HTTP 클라이언트 지도]] | 외부 API를 호출할 때 무엇을 써야 할까? | 🟢 | ⭐ |  |
| ✅ | [[07-02_RestClient\|07-02 RestClient 완전 정복]] | 동기 HTTP 호출을 깔끔하게 하려면? | 🟡 |  |  |
| ✅ | [[07-03_HTTP_인터페이스_클라이언트\|07-03 HTTP 인터페이스 클라이언트]] | 인터페이스 선언만으로 HTTP 클라이언트를 만들 수 있을까? | 🟡 |  | 🎬 |
| ✅ | [[07-04_클라이언트_실전_설정\|07-04 HTTP 클라이언트 실전]] | 외부 API 장애가 내 서비스로 번지지 않게 하려면? | 🔴 |  |  |

## 다양한 API 스타일

| | 장 | 이 장이 답하는 질문 | 난이도 | ⭐ | 🎬 |
|:-:|---|---|:-:|:-:|:-:|
| ✅ | [[07-05_Spring_for_GraphQL\|07-05 Spring for GraphQL]] | 클라이언트가 원하는 필드만 골라 받게 하려면? | 🟡 |  |  |
| ✅ | [[07-06_Spring_gRPC\|07-06 Spring gRPC]] | 서비스 간 고성능 통신에 gRPC를 쓰려면? | 🟡 |  |  |
| ✅ | [[07-07_Spring_Web_Services_SOAP\|07-07 Spring Web Services (SOAP)와 레거시 연동]] | 아직 남아 있는 SOAP 시스템과는 어떻게 통신할까? | 🟢 |  |  |

## 관련 스프링 프로젝트 · 기술

- Spring Framework (RestClient, WebClient, HTTP Interface)
- Spring for GraphQL
- Spring gRPC
- Spring Web Services

---

⬅️ 이전 파트: [[06-00_Spring_MVC_개요|06 Spring Web MVC]] · 🗺 [[00-00_스프링_올인원_지도|전체 지도]] · ➡️ 다음 파트: [[08-00_JDBC와_트랜잭션_개요|08 JDBC와 트랜잭션]]
