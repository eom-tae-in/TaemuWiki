---
id: "26-00"
title: "Kubernetes 네트워크 지도"
type: map
tags: [network]
---

# PART 26. Kubernetes 네트워크 지도

> 이 노트는 `network_tools.py`가 만들어요. 직접 고치지 않아요.

Pod, 서비스, Ingress는 이름만 새로울 뿐, 안에서는 앞에서 배운 것들이 움직여요. 가상 케이블과 스위치, 주소 바꾸기, DNS, 프록시예요.
노드 두 대짜리 진짜 클러스터를 내 컴퓨터에 켜고, 요청 하나가 Pod까지 가는 길을 한 겹씩 열어 봐요.

진행: 15/15편 작성

## 읽는 순서

```mermaid
flowchart TB
    N2601["26-01<br>Kubernetes 네트워크 모델"]
    N2602["26-02<br>Pod 네트워크와 CNI"]
    N2603["26-03<br>Overlay와 Underlay"]
    N2604["26-04<br>CNI 구현체 비교"]
    N2605["26-05<br>Service의 종류"]
    N2606["26-06<br>kube-proxy의 동작 방식"]
    N2607["26-07<br>CoreDNS와 서비스 탐색"]
    N2608["26-08<br>Ingress와 Gateway API"]
    N2609["26-09<br>NetworkPolicy와 Egress"]
    N2610["26-10<br>트래픽 정책과 클라이언트 IP"]
    N2611["26-11<br>Probe와 롤링 업데이트의 연결 처리"]
    N2612["26-12<br>HPA와 연결 수"]
    N2613["26-13<br>외부 요청이 Pod에 도달하기까지"]
    N2614["26-14<br>Kubernetes 네트워크 장애 분석"]
    N2615["26-15<br>요청 하나의 여행 4회차"]
    N2601 --> N2602 --> N2603 --> N2604 --> N2605 --> N2606 --> N2607 --> N2608 --> N2609 --> N2610 --> N2611 --> N2612 --> N2613 --> N2614 --> N2615
```

## 장 목록

| 장 | 중요도(백엔드) | 다루는 개념 | 상태 |
|---|---|---|---|
| [[26-01_Kubernetes_네트워크_모델\|26-01 Kubernetes 네트워크 모델]] | ★★★★☆ | Cluster, Control Plane, Node, EC2와의 관계, Pod, Container | 초안 |
| [[26-02_Pod_네트워크와_CNI\|26-02 Pod 네트워크와 CNI]] | ★★★★☆ | Pod IP, 네트워크 공유, Pod 간·Node 간 통신 | 초안 |
| [[26-03_Overlay와_Underlay\|26-03 Overlay와 Underlay]] | ★★★☆☆ | VXLAN, eBPF 데이터 경로 | 초안 |
| [[26-04_CNI_구현체_비교\|26-04 CNI 구현체 비교]] | ★★☆☆☆ | Amazon VPC CNI, Calico, Cilium, Flannel | 초안 |
| [[26-05_Service의_종류\|26-05 Service의 종류]] | ★★★★★ | ClusterIP, NodePort, LoadBalancer, ExternalName, Headless, EndpointSlice | 초안 |
| [[26-06_kube-proxy의_동작_방식\|26-06 kube-proxy의 동작 방식]] | ★★★☆☆ | iptables, IPVS(제거 예정), nftables 모드 | 초안 |
| [[26-07_CoreDNS와_서비스_탐색\|26-07 CoreDNS와 서비스 탐색]] | ★★★★☆ | 클러스터 DNS, [추가] NodeLocal DNSCache | 초안 |
| [[26-08_Ingress와_Gateway_API\|26-08 Ingress와 Gateway API]] | ★★★★★ | Ingress Controller, Gateway API | 초안 |
| [[26-09_NetworkPolicy와_Egress\|26-09 NetworkPolicy와 Egress]] | ★★★☆☆ | Pod 간 트래픽 제어 | 초안 |
| [[26-10_트래픽_정책과_클라이언트_IP\|26-10 트래픽 정책과 클라이언트 IP]] | ★★★☆☆ | External·Internal Traffic Policy, SNAT | 초안 |
| [[26-11_Probe와_롤링_업데이트의_연결_처리\|26-11 Probe와 롤링 업데이트의 연결 처리]] | ★★★★★ | Readiness, Liveness, Startup, Graceful Shutdown | 초안 |
| [[26-12_HPA와_연결_수\|26-12 HPA와 연결 수]] | ★★★★★ | Pod 증가와 DB Connection Pool | 초안 |
| [[26-13_외부_요청이_Pod에_도달하기까지\|26-13 외부 요청이 Pod에 도달하기까지]] | ★★★★★ | 구현체별 패킷 경로 | 초안 |
| [[26-14_Kubernetes_네트워크_장애_분석\|26-14 Kubernetes 네트워크 장애 분석]] | ★★★★☆ | 단계별 확인 | 초안 |
| [[26-15_요청_하나의_여행_4회차\|26-15 요청 하나의 여행 4회차]] | ★★★★★ | 클러스터 안까지의 값 추적 | 초안 |

이전 파트: [[25-00_Docker_네트워크_지도|PART 25 Docker 네트워크]] · 다음 파트: [[27-00_AWS_클라우드_네트워크_지도|PART 27 AWS 클라우드 네트워크]] · [[00-00_네트워크_올인원_홈|홈]]
