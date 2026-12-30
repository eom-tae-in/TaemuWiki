---
id: "25-00"
title: "Docker 네트워크 지도"
type: map
tags: [network]
---

# PART 25. Docker 네트워크 지도

> 이 노트는 `network_tools.py`가 만들어요. 직접 고치지 않아요.

"내 컴퓨터에서는 되는데 컨테이너에서는 안 돼요"의 대부분은 네트워크 때문이에요. `localhost`가 누구인지, 포트를 어디까지 열었는지, 이름을 누가 찾아 주는지를 하나씩 풀어요.
서버 한 대를 흉내 낸 상자 안에 Docker를 하나 더 켜요. 바깥의 손님까지 한 상자에 있어서, **밖에서 무엇이 보이는지** 직접 확인해요.

진행: 9/9편 작성

## 읽는 순서

```mermaid
flowchart TB
    N2501["25-01<br>컨테이너 네트워크의 원리"]
    N2502["25-02<br>Docker 네트워크 드라이버"]
    N2503["25-03<br>포트 매핑과 Docker NAT"]
    N2504["25-04<br>컨테이너의 localhost"]
    N2505["25-05<br>Docker DNS와 Compose 네트워크"]
    N2506["25-06<br>Docker와 방화벽 규칙"]
    N2507["25-07<br>Docker Desktop과 Linux의 차이"]
    N2508["25-08<br>Spring Boot와 Redis와 Kafka와 MariaDB 구성"]
    N2509["25-09<br>컨테이너 네트워크 장애 분석"]
    N2501 --> N2502 --> N2503 --> N2504 --> N2505 --> N2506 --> N2507 --> N2508 --> N2509
```

## 장 목록

| 장 | 중요도(백엔드) | 다루는 개념 | 상태 |
|---|---|---|---|
| [[25-01_컨테이너_네트워크의_원리\|25-01 컨테이너 네트워크의 원리]] | ★★★★☆ | Namespace, veth, docker0, 컨테이너 IP | 초안 |
| [[25-02_Docker_네트워크_드라이버\|25-02 Docker 네트워크 드라이버]] | ★★★☆☆ | Bridge, User-defined, Host, None, Overlay, Macvlan, IPvlan | 초안 |
| [[25-03_포트_매핑과_Docker_NAT\|25-03 포트 매핑과 Docker NAT]] | ★★★★★ | Port Mapping, EXPOSE와 publish | 초안 |
| [[25-04_컨테이너의_localhost\|25-04 컨테이너의 localhost]] | ★★★★★ | 컨테이너와 호스트의 localhost | 초안 |
| [[25-05_Docker_DNS와_Compose_네트워크\|25-05 Docker DNS와 Compose 네트워크]] | ★★★★★ | 이름 해석, Compose | 초안 |
| [[25-06_Docker와_방화벽_규칙\|25-06 Docker와 방화벽 규칙]] | ★★★☆☆ | iptables, nftables 백엔드 | 초안 |
| [[25-07_Docker_Desktop과_Linux의_차이\|25-07 Docker Desktop과 Linux의 차이]] | ★★★☆☆ | 가상 머신, 호스트 접근 | 초안 |
| [[25-08_Spring_Boot와_Redis와_Kafka와_MariaDB_구성\|25-08 Spring Boot와 Redis와 Kafka와 MariaDB 구성]] | ★★★★★ | Compose 예제의 통신 구조 | 초안 |
| [[25-09_컨테이너_네트워크_장애_분석\|25-09 컨테이너 네트워크 장애 분석]] | ★★★★☆ | 접속 실패 유형별 확인 | 초안 |

이전 파트: [[24-00_Linux_네트워크와_실습_지도|PART 24 Linux 네트워크와 실습]] · 다음 파트: [[26-00_Kubernetes_네트워크_지도|PART 26 Kubernetes 네트워크]] · [[00-00_네트워크_올인원_홈|홈]]
