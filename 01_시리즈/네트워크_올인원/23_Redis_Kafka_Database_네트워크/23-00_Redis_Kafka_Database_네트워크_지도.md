---
id: "23-00"
title: "Redis, Kafka, Database 네트워크 지도"
type: map
tags: [network]
---

# PART 23. Redis, Kafka, Database 네트워크 지도

> 이 노트는 `network_tools.py`가 만들어요. 직접 고치지 않아요.

백엔드가 가장 많이 거는 전화는 손님이 아니라 **저장소에게 거는 전화예요.** Redis, Kafka, 데이터베이스는 모두 TCP 위에 저마다의 규칙을 얹었고, 연결을 만들고 지키고 다시 잇는 방법이 서로 달라요.
작은 회선 하나를 사이에 두고 세 저장소를 켜요. 오가는 바이트를 읽고, 연결을 끊고, 대장을 죽여 보면서 앱의 설정값 하나하나가 **어떤 순간을 위한 것인지** 확인해요.

진행: 12/12편 작성

## 읽는 순서

```mermaid
flowchart TB
    N2301["23-01<br>Redis의 통신 구조"]
    N2302["23-02<br>Redis 파이프라이닝과 메시징"]
    N2303["23-03<br>Redis 복제와 Sentinel과 Cluster"]
    N2304["23-04<br>Redis 장애와 캐시 계층"]
    N2305["23-05<br>Kafka의 통신 구조"]
    N2306["23-06<br>Kafka Producer의 전송"]
    N2307["23-07<br>Kafka Consumer와 리밸런싱"]
    N2308["23-08<br>Kafka 장애와 재시도"]
    N2309["23-09<br>JDBC와 DB 연결"]
    N2310["23-10<br>DB Proxy와 Read Replica"]
    N2311["23-11<br>애플리케이션 확장과 DB 연결 수"]
    N2312["23-12<br>세 저장소의 연결 방식 비교"]
    N2301 --> N2302 --> N2303 --> N2304 --> N2305 --> N2306 --> N2307 --> N2308 --> N2309 --> N2310 --> N2311 --> N2312
```

## 장 목록

| 장 | 중요도(백엔드) | 다루는 개념 | 상태 |
|---|---|---|---|
| [[23-01_Redis의_통신_구조\|23-01 Redis의 통신 구조]] | ★★★★☆ | RESP, 연결, Connection Pool | 초안 |
| [[23-02_Redis_파이프라이닝과_메시징\|23-02 Redis 파이프라이닝과 메시징]] | ★★★★☆ | Pipelining, Pub/Sub, Streams | 초안 |
| [[23-03_Redis_복제와_Sentinel과_Cluster\|23-03 Redis 복제와 Sentinel과 Cluster]] | ★★★★☆ | Replication, 리다이렉션 | 초안 |
| [[23-04_Redis_장애와_캐시_계층\|23-04 Redis 장애와 캐시 계층]] | ★★★★★ | 재연결, Local Cache, 무효화 유실 | 초안 |
| [[23-05_Kafka의_통신_구조\|23-05 Kafka의 통신 구조]] | ★★★★★ | Bootstrap, Metadata, advertised.listeners | 초안 |
| [[23-06_Kafka_Producer의_전송\|23-06 Kafka Producer의 전송]] | ★★★★☆ | ACK, Batch, Linger, Compression, Replication | 초안 |
| [[23-07_Kafka_Consumer와_리밸런싱\|23-07 Kafka Consumer와 리밸런싱]] | ★★★★☆ | Consumer Group, [추가] 새 리밸런스 프로토콜 | 초안 |
| [[23-08_Kafka_장애와_재시도\|23-08 Kafka 장애와 재시도]] | ★★★★☆ | 브로커 장애, 중복 | 초안 |
| [[23-09_JDBC와_DB_연결\|23-09 JDBC와 DB 연결]] | ★★★★★ | 연결 생성 비용, 유효성 검사 | 초안 |
| [[23-10_DB_Proxy와_Read_Replica\|23-10 DB Proxy와 Read Replica]] | ★★★★☆ | 연결 다중화, Replication Lag | 초안 |
| [[23-11_애플리케이션_확장과_DB_연결_수\|23-11 애플리케이션 확장과 DB 연결 수]] | ★★★★★ | Pod 증가와 연결 증가 | 초안 |
| [[23-12_세_저장소의_연결_방식_비교\|23-12 세 저장소의 연결 방식 비교]] | ★★★★☆ | 생성·유지·복구 비교 | 초안 |

이전 파트: [[22-00_분산_시스템과_MSA_네트워크_지도|PART 22 분산 시스템과 MSA 네트워크]] · 다음 파트: [[24-00_Linux_네트워크와_실습_지도|PART 24 Linux 네트워크와 실습]] · [[00-00_네트워크_올인원_홈|홈]]
