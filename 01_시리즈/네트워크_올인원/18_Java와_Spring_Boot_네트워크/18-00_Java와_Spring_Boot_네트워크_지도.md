---
id: "18-00"
title: "Java와 Spring Boot 네트워크 지도"
type: map
tags: [network]
---

# PART 18. Java와 Spring Boot 네트워크 지도

> 이 노트는 `network_tools.py`가 만들어요. 직접 고치지 않아요.

스프링의 `@GetMapping` 한 줄 아래에는 소켓, 스레드, 연결 풀, 타임아웃이 쌓여 있어요. 이 파트에서는 자바의 가장 단순한 소켓에서 시작해 Tomcat의 안쪽까지 한 층씩 올라가요. 손으로 만든 작은 서버가 왜 느린지 보고 나면, Tomcat과 Netty가 왜 그런 모양인지 보여요.
뒤쪽은 우리 서비스가 바깥을 부를 때의 이야기예요. HTTP 클라이언트, 커넥션 풀, 타임아웃, HikariCP를 직접 고장 내 보면서 로그의 오류가 어느 단계에서 나는지 짚어요. 예제는 JDK 25와 Spring Boot 4.2이고, 모두 리눅스 상자 안에서 돌려요.

진행: 12/12편 작성

## 읽는 순서

```mermaid
flowchart TB
    N1801["18-01<br>java.net 소켓과 BIO"]
    N1802["18-02<br>Java NIO와 Selector"]
    N1803["18-03<br>Netty와 이벤트 루프"]
    N1804["18-04<br>Tomcat 커넥터의 구조"]
    N1805["18-05<br>요청당 스레드와 이벤트 루프와 가상 스레드"]
    N1806["18-06<br>Tomcat 설정과 동시 접속"]
    N1807["18-07<br>스프링의 HTTP 클라이언트"]
    N1808["18-08<br>HTTP 커넥션 풀"]
    N1809["18-09<br>타임아웃의 종류"]
    N1810["18-10<br>HikariCP와 네트워크 연결"]
    N1811["18-11<br>Graceful Shutdown"]
    N1812["18-12<br>요청이 Controller에 도달하기까지"]
    N1801 --> N1802 --> N1803 --> N1804 --> N1805 --> N1806 --> N1807 --> N1808 --> N1809 --> N1810 --> N1811 --> N1812
```

## 장 목록

| 장 | 중요도(백엔드) | 다루는 개념 | 상태 |
|---|---|---|---|
| [[18-01_java.net_소켓과_BIO\|18-01 java.net 소켓과 BIO]] | ★★★★☆ | Socket, ServerSocket, DatagramSocket | 초안 |
| [[18-02_Java_NIO와_Selector\|18-02 Java NIO와 Selector]] | ★★★★☆ | Channel, Buffer, Selector, AIO | 초안 |
| [[18-03_Netty와_이벤트_루프\|18-03 Netty와 이벤트 루프]] | ★★★★☆ | Event Loop, Channel Pipeline, Reactor Netty | 초안 |
| [[18-04_Tomcat_커넥터의_구조\|18-04 Tomcat 커넥터의 구조]] | ★★★★★ | Servlet, Acceptor, Poller, Worker Thread | 초안 |
| [[18-05_요청당_스레드와_이벤트_루프와_가상_스레드\|18-05 요청당 스레드와 이벤트 루프와 가상 스레드]] | ★★★★★ | Spring MVC, WebFlux, Virtual Thread | 초안 |
| [[18-06_Tomcat_설정과_동시_접속\|18-06 Tomcat 설정과 동시 접속]] | ★★★★★ | maxThreads, maxConnections, acceptCount | 초안 |
| [[18-07_스프링의_HTTP_클라이언트\|18-07 스프링의 HTTP 클라이언트]] | ★★★★☆ | Java HttpClient, RestTemplate, RestClient, WebClient, OpenFeign, [추가] HTTP Interface | 초안 |
| [[18-08_HTTP_커넥션_풀\|18-08 HTTP 커넥션 풀]] | ★★★★★ | Connection Reuse, Connection Request Timeout | 초안 |
| [[18-09_타임아웃의_종류\|18-09 타임아웃의 종류]] | ★★★★★ | Connect, Read, Write, Response Timeout | 초안 |
| [[18-10_HikariCP와_네트워크_연결\|18-10 HikariCP와 네트워크 연결]] | ★★★★★ | DB Connection Pool | 초안 |
| [[18-11_Graceful_Shutdown\|18-11 Graceful Shutdown]] | ★★★★☆ | 종료 절차와 연결 처리 | 초안 |
| [[18-12_요청이_Controller에_도달하기까지\|18-12 요청이 Controller에 도달하기까지]] | ★★★★★ | 운영체제·Tomcat·Spring MVC 종합 | 초안 |

이전 파트: [[17-00_소켓과_운영체제_네트워크_지도|PART 17 소켓과 운영체제 네트워크]] · 다음 파트: [[19-00_실시간_통신_지도|PART 19 실시간 통신]] · [[00-00_네트워크_올인원_홈|홈]]
