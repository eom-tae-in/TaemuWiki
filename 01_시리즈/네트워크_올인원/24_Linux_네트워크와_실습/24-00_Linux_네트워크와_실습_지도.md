---
id: "24-00"
title: "Linux 네트워크와 실습 지도"
type: map
tags: [network]
---

# PART 24. Linux 네트워크와 실습 지도

> 이 노트는 `network_tools.py`가 만들어요. 직접 고치지 않아요.

지금까지 배운 것을 **눈으로 확인하는 도구를** 익혀요. 명령의 옵션을 외우는 것이 아니라, 화면의 한 줄이 어느 층의 무엇을 말하는지 읽는 연습이에요.
상자 하나 안에 집, 공유기, 사업자, 클라우드를 통째로 만들어요. 일부러 망가뜨리고, 도구 몇 개로 **어디가 망가졌는지** 찾아내요.

진행: 13/13편 작성

## 읽는 순서

```mermaid
flowchart TB
    N2401["24-01<br>Linux 네트워크 구조"]
    N2402["24-02<br>ip 명령어"]
    N2403["24-03<br>ping과 traceroute와 mtr"]
    N2404["24-04<br>ss와 netstat와 lsof"]
    N2405["24-05<br>curl과 wget"]
    N2406["24-06<br>dig와 이름 해석 도구"]
    N2407["24-07<br>openssl s_client"]
    N2408["24-08<br>tcpdump와 Wireshark"]
    N2409["24-09<br>Network Namespace와 veth와 Bridge"]
    N2410["24-10<br>Netfilter와 iptables와 nftables"]
    N2411["24-11<br>conntrack"]
    N2412["24-12<br>sysctl과 ethtool"]
    N2413["24-13<br>종합 진단 실습"]
    N2401 --> N2402 --> N2403 --> N2404 --> N2405 --> N2406 --> N2407 --> N2408 --> N2409 --> N2410 --> N2411 --> N2412 --> N2413
```

## 장 목록

| 장 | 중요도(백엔드) | 다루는 개념 | 상태 |
|---|---|---|---|
| [[24-01_Linux_네트워크_구조\|24-01 Linux 네트워크 구조]] | ★★★★☆ | 인터페이스, 루프백, DNS 설정, 인터페이스 설정 | 초안 |
| [[24-02_ip_명령어\|24-02 ip 명령어]] | ★★★★☆ | ip addr, link, route, neigh | 초안 |
| [[24-03_ping과_traceroute와_mtr\|24-03 ping과 traceroute와 mtr]] | ★★★★☆ | ping, traceroute, tracepath, mtr | 초안 |
| [[24-04_ss와_netstat와_lsof\|24-04 ss와 netstat와 lsof]] | ★★★★★ | 소켓 상태 확인 | 초안 |
| [[24-05_curl과_wget\|24-05 curl과 wget]] | ★★★★★ | HTTP 요청, 타이밍 측정 | 초안 |
| [[24-06_dig와_이름_해석_도구\|24-06 dig와 이름 해석 도구]] | ★★★★☆ | dig, nslookup, host, resolvectl | 초안 |
| [[24-07_openssl_s_client\|24-07 openssl s_client]] | ★★★☆☆ | TLS 확인 | 초안 |
| [[24-08_tcpdump와_Wireshark\|24-08 tcpdump와 Wireshark]] | ★★★★☆ | 캡처, 필터, 해석 | 초안 |
| [[24-09_Network_Namespace와_veth와_Bridge\|24-09 Network Namespace와 veth와 Bridge]] | ★★★★☆ | 컨테이너 네트워크의 재료 | 초안 |
| [[24-10_Netfilter와_iptables와_nftables\|24-10 Netfilter와 iptables와 nftables]] | ★★★★☆ | 체인, INPUT·OUTPUT·FORWARD, PREROUTING·POSTROUTING | 초안 |
| [[24-11_conntrack\|24-11 conntrack]] | ★★★☆☆ | 연결 추적 테이블 확인 | 초안 |
| [[24-12_sysctl과_ethtool\|24-12 sysctl과 ethtool]] | ★★★☆☆ | 커널 파라미터, NIC 통계 | 초안 |
| [[24-13_종합_진단_실습\|24-13 종합 진단 실습]] | ★★★★★ | 증상에서 원인까지 | 초안 |

이전 파트: [[23-00_Redis_Kafka_Database_네트워크_지도|PART 23 Redis, Kafka, Database 네트워크]] · 다음 파트: [[25-00_Docker_네트워크_지도|PART 25 Docker 네트워크]] · [[00-00_네트워크_올인원_홈|홈]]
