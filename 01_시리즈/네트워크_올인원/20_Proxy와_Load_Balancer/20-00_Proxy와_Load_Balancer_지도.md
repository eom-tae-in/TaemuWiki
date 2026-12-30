---
id: "20-00"
title: "Proxy와 Load Balancer 지도"
type: map
tags: [network]
---

# PART 20. Proxy와 Load Balancer 지도

> 이 노트는 `network_tools.py`가 만들어요. 직접 고치지 않아요.

실제 서비스에서 손님의 요청은 서버에 바로 닿지 않아요. 앞에 프록시와 로드밸런서가 서서 연결을 받아 주고, 살아 있는 서버를 골라 다시 보내요. 이 파트에서는 문 하나와 서버 세 대짜리 작은 망을 만들어 두고, 문이 하는 일을 하나씩 켜 보며 확인해요.
문이 생기면 **장애의 모양도** 바뀌어요. 연결은 되는데 502가 오고, 서버에는 모든 손님의 주소가 같게 찍히고, 배포할 때마다 몇 명이 끊겨요. 왜 그런지 연결이 끊기고 이어지는 자리를 짚어 가며 알아봐요.

진행: 12/12편 작성

## 읽는 순서

```mermaid
flowchart TB
    N2001["20-01<br>Proxy의 종류"]
    N2002["20-02<br>Gateway와 API Gateway"]
    N2003["20-03<br>L4와 L7 로드밸런서"]
    N2004["20-04<br>부하 분산 알고리즘"]
    N2005["20-05<br>Health Check와 Failover"]
    N2006["20-06<br>Sticky Session과 Connection Draining"]
    N2007["20-07<br>실제 클라이언트 IP 식별"]
    N2008["20-08<br>TCP 연결이 끝나고 다시 시작되는 지점"]
    N2009["20-09<br>Nginx와 Apache와 HAProxy와 Envoy"]
    N2010["20-10<br>API Gateway 제품 비교"]
    N2011["20-11<br>AWS ALB와 NLB"]
    N2012["20-12<br>요청 하나의 여행 3회차"]
    N2001 --> N2002 --> N2003 --> N2004 --> N2005 --> N2006 --> N2007 --> N2008 --> N2009 --> N2010 --> N2011 --> N2012
```

## 장 목록

| 장 | 중요도(백엔드) | 다루는 개념 | 상태 |
|---|---|---|---|
| [[20-01_Proxy의_종류\|20-01 Proxy의 종류]] | ★★★★★ | Forward, Reverse, Transparent, NAT와의 차이 | 초안 |
| [[20-02_Gateway와_API_Gateway\|20-02 Gateway와 API Gateway]] | ★★★★☆ | 역할 구분 | 초안 |
| [[20-03_L4와_L7_로드밸런서\|20-03 L4와 L7 로드밸런서]] | ★★★★★ | 동작 계층, 하드웨어와 소프트웨어 | 초안 |
| [[20-04_부하_분산_알고리즘\|20-04 부하 분산 알고리즘]] | ★★★★☆ | Round Robin, Least Connections, Consistent Hashing, [추가] 두 개 중 선택 | 초안 |
| [[20-05_Health_Check와_Failover\|20-05 Health Check와 Failover]] | ★★★★☆ | Active, Passive | 초안 |
| [[20-06_Sticky_Session과_Connection_Draining\|20-06 Sticky Session과 Connection Draining]] | ★★★★☆ | 세션 고정, 연결 드레이닝 | 초안 |
| [[20-07_실제_클라이언트_IP_식별\|20-07 실제 클라이언트 IP 식별]] | ★★★★★ | X-Forwarded-For, Forwarded, PROXY Protocol, 신뢰할 프록시 | 초안 |
| [[20-08_TCP_연결이_끝나고_다시_시작되는_지점\|20-08 TCP 연결이 끝나고 다시 시작되는 지점]] | ★★★★★ | 연결 종료 위치, TLS Offloading | 초안 |
| [[20-09_Nginx와_Apache와_HAProxy와_Envoy\|20-09 Nginx와 Apache와 HAProxy와 Envoy]] | ★★★★☆ | 구조와 선택 기준 | 초안 |
| [[20-10_API_Gateway_제품_비교\|20-10 API Gateway 제품 비교]] | ★★★☆☆ | Spring Cloud Gateway, KrakenD, AWS API Gateway | 초안 |
| [[20-11_AWS_ALB와_NLB\|20-11 AWS ALB와 NLB]] | ★★★★☆ | 동작 차이와 선택 | 초안 |
| [[20-12_요청_하나의_여행_3회차\|20-12 요청 하나의 여행 3회차]] | ★★★★★ | CDN·로드밸런서·프록시를 지나는 값 추적 | 초안 |

이전 파트: [[19-00_실시간_통신_지도|PART 19 실시간 통신]] · 다음 파트: [[21-00_API_및_서비스_간_통신_지도|PART 21 API 및 서비스 간 통신]] · [[00-00_네트워크_올인원_홈|홈]]
