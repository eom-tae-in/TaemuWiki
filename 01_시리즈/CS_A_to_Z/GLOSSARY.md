---
title: CS A to Z 한영 용어 사전
tags: [cs]
aliases: [CS 용어 사전, 한영 용어 사전]
checked: 2026-12-23
---

# 한영 용어 사전

본문에서 처음 나올 때 풀어 쓴 낱말을 한곳에 모았어요. 정의는 한 줄만 적고, 자세한 설명은 오른쪽의 **대표 설명**으로 가면 있어요.

<a id="^gl-how"></a>

## 찾는 방법 ^gl-how

- 한국어로 찾을 때는 아래 **한국어 순서** 표에서 자음을 찾아요.
- 영어나 약어로 찾을 때는 맨 아래 **영어 순서 색인**에서 한국어 이름을 먼저 찾아요.
- 비슷한 말이 헷갈릴 때는 바로 아래 **자주 헷갈리는 짝**부터 보세요.
- **헷갈리는 개념과의 차이**가 빈칸이면 따로 구분할 낱말이 없다는 뜻이에요.

<a id="^gl-pairs"></a>

## 자주 헷갈리는 짝 ^gl-pairs

| 짝 | 한 문장으로 구분하기 | 대여 서비스에서의 예 |
|---|---|---|
| 프로세스 · 스레드 | 프로세스는 자기 메모리를 가진 실행 하나, 스레드는 그 안에서 메모리를 나눠 쓰며 명령을 실행하는 흐름이에요 | 대여 프로세스 하나 안에 요청을 처리하는 스레드가 여럿 있어요 |
| 컨테이너 · Pod · 노드 | 격리된 프로세스, Kubernetes가 배치하는 단위, Pod를 올리는 호스트예요 | `api` 컨테이너가 든 Pod P1이 노드 N1에 있어요 |
| 동기 · 비동기 | 부른 쪽이 결과를 **받고 나서** 다음 일을 하는가, 나중에 받기로 하고 다음 일을 하는가예요 | 승인은 동기로 답하고 통계는 비동기로 보내요 |
| 블로킹 · 논블로킹 | 기다릴 일이 생겼을 때 그 스레드가 **멈추는가**, 바로 돌아오는가예요 | DB 응답을 기다리며 스레드가 멈추면 블로킹이에요 |
| 인증 · 인가 | 누구인지 확인하는 것과, 해도 되는지 판단하는 것이에요 | U1임을 확인하는 것이 인증, B 지역에서 못 빌리게 하는 것이 인가예요 |
| 원자성 · 가시성 | 중간이 끼어들 수 없는가와, 내가 쓴 값을 남이 **볼 수 있는가**예요 | `volatile`은 가시성을 주지만 `count++`를 원자적으로 만들지 못해요 |
| 일관성(ACID) · 격리성 | 트랜잭션 전후에 규칙이 지켜지는가와, 동시에 도는 트랜잭션이 서로 얼마나 안 보이는가예요 | 승인이 자전거마다 한 건이라는 규칙은 일관성, 두 사람이 다툴 때 상대의 중간 상태가 안 보이는 것은 격리성이에요 |
| 일관성(ACID) · 일관성(CAP) | 업무 규칙이 지켜지는 것과, 복제본들이 한 대처럼 최신 값을 보여 주는 것이에요. 이름만 같아요 | ACID는 한 DB 안의 제약, CAP는 복제본을 읽을 때의 이야기예요 |
| 동시성 · 병렬성 | 여러 일이 겹쳐 **진행 중**인 것과, 같은 순간에 **실제로 실행**되는 것이에요 | CPU 하나로 요청 100개를 번갈아 처리하면 동시성은 있지만 병렬성은 없어요 |
| 응답 유실 · 처리 실패 | 처리는 됐는데 답이 안 온 것과, 처리가 안 된 것이에요. 화면에서는 똑같아 보여요 | 승인은 저장됐는데 답이 사라지면 응답 유실, 저장하다 고장 나 되돌아가면 처리 실패예요 |
| 경쟁 · 중복 | 서로 다른 요청이 한 자원을 다투는 것과, 같은 요청이 여러 번 온 것이에요 | 두 사람이 다투면 한 명이 져야 하고, 한 사람의 요청이 겹치면 둘 다 같은 성공을 받아야 해요 |
| 요청 ID · 멱등 키 | 메시지 한 통의 번호와, 사용자의 의도 하나의 번호예요 | 다시 보내면 요청 ID는 바뀌고 멱등 키는 그대로예요 |
| 해시 · 암호화 | 되돌릴 수 없게 요약하는 것과, 키로 되돌릴 수 있게 바꾸는 것이에요 | 비밀번호는 해시로, 다시 읽어야 하는 전화번호는 암호화로 저장해요 |
| 지연 시간 · 처리량 | 하나가 걸리는 시간과, 단위 시간에 끝내는 개수예요 | 80ms는 지연, 초당 300건은 처리량이에요 |

## 한국어 순서


### ㄱ

| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |
|---|---|---|---|---|
| **가비지 컬렉션** | garbage collection (GC) | 닿을 수 없는 객체의 자리를 자동으로 거두는 일 | 안 쓰지만 닿는 객체는 못 치워요 | [08번 5.3 객체가 사라지기까지](parts/08-programming-languages.md#^p08-s05-3) |
| **가상 네트워크** | virtual private cloud (VPC) | 클라우드 안에서 내 계정만 쓰는 네트워크 |  | [15번 3.4 가상 네트워크·서브넷·라우팅](parts/15-infrastructure.md#^p15-s03-4) |
| **가상 머신** | virtual machine (VM) | 하드웨어를 흉내 내 그 위에서 운영체제를 통째로 돌리는 것 | 컨테이너는 커널을 함께 써요 | [15번 3.1 물리 서버·VM·클라우드 인스턴스](parts/15-infrastructure.md#^p15-s03-1) |
| **가상 메모리** | virtual memory | 프로세스마다 자기만의 주소 공간을 주는 방식 | 디스크를 메모리처럼 쓰는 스왑은 그 위의 기능 중 하나예요 | [03번 4.3 가상 메모리](parts/03-operating-systems.md#^p03-s04-3) |
| **가상 스레드** | virtual thread | JVM이 관리하는 아주 가벼운 스레드 | 빠른 스레드가 아니라 많이 겹치는 스레드예요 | [11번 6.2 가상 스레드](parts/11-concurrency.md#^p11-s06-2) |
| **가시성** | visibility | 한 스레드가 쓴 것을 다른 스레드가 보게 되는 성질 |  | [11번 3.2 원자성·가시성·순서](parts/11-concurrency.md#^p11-s03-2) |
| **객체지향** | object-oriented | 데이터와 규칙을 객체로 묶고 서로 부탁하며 일하게 하는 방법 |  | [09번 01 정의와 등장 배경](parts/09-design.md#^p09-s01) |
| **거짓 공유** | false sharing | 다른 변수인데 같은 캐시 라인에 있어 서로 느려지는 현상 | 진짜 공유는 같은 변수를 함께 쓰는 것이에요 | [02번 6.3 거짓 공유와 메모리 순서](parts/02-architecture.md#^p02-s06-3) |
| **격리 수준** | isolation level | 동시에 실행되는 트랜잭션이 서로를 얼마나 못 보게 할지의 단계 | 기본값과 동작이 DB마다 달라요 | [07번 4.2 격리 수준과 이상 현상](parts/07-databases.md#^p07-s04-2) |
| **격벽** | bulkhead | 한 기능의 몰림이 다른 기능의 자원을 쓰지 못하게 나누는 것 |  | [16번 5.1 조회 경로와 승인 경로](parts/16-system-design.md#^p16-s05-1) |
| **결국 같아짐** | eventual consistency | 쓰기가 멈추면 언젠가 사본이 같아진다는 약속 |  | [13번 4.2 복제와 일관성 모델](parts/13-distributed-systems.md#^p13-s04-2) |
| **결합도** | coupling | 한쪽을 바꿀 때 다른 쪽도 바꿔야 하는 정도 |  | [09번 3.5 응집도와 결합도](parts/09-design.md#^p09-s03-5) |
| **경쟁 상태** | race condition | 결과가 실행 순서에 따라 달라지는 상황 | 데이터 경쟁(data race)은 메모리 모델이 정의한 더 좁은 말이에요 | [03번 4.6 경쟁 상태·동기화·교착](parts/03-operating-systems.md#^p03-s04-6) |
| **계약 테스트** | contract test | 두 서비스가 주고받는 모양이 맞는지 확인하는 시험 |  | [10번 4.1 테스트 계층](parts/10-software-engineering.md#^p10-s04-1) |
| **계층** | layer | 통신 문제를 하나씩 맡은 층 |  | [06번 3.1 계층과 캡슐화](parts/06-networking.md#^p06-s03-1) |
| **공간 인덱스** | spatial index | 평면에서 가까운 것끼리 모아 두는 구조 |  | [04번 6.2 공간 인덱스](parts/04-data-structures.md#^p04-s06-2) |
| **관계 모델** | relational model | 사실들을 표로 나타내고 표끼리 값으로 잇는 방법 |  | [07번 3.1 관계 모델](parts/07-databases.md#^p07-s03-1) |
| **관측 가능성** | observability | 밖으로 나온 기록으로 안의 상태를 알 수 있는 성질 |  | [17번 3.4 로그·메트릭·분산 추적](parts/17-performance.md#^p17-s03-4) |
| **교차 사이트 스크립팅** | cross-site scripting (XSS) | 누군가 적은 글이 남의 브라우저에서 스크립트로 실행되는 취약점 |  | [12번 6.1 출력 인코딩과 XSS](parts/12-security.md#^p12-s06-1) |
| **교차 사이트 요청 위조** | cross-site request forgery (CSRF) | 남의 사이트가 내 브라우저를 시켜 요청을 보내는 공격 |  | [12번 6.2 CSRF](parts/12-security.md#^p12-s06-2) |
| **교차 출처 리소스 공유** | Cross-Origin Resource Sharing (CORS) | 다른 출처의 응답을 스크립트가 읽어도 되는지 서버가 허락하는 규칙 | 서버를 지키는 인증이나 인가가 아니에요 | [06번 6.4 쿠키와 CORS](parts/06-networking.md#^p06-s06-4) |
| **교착 상태** | deadlock | 서로가 가진 것을 기다리며 모두 멈춘 상황 | 단순히 오래 기다리는 것과 달리 저절로 풀리지 않아요 | [03번 4.6 경쟁 상태·동기화·교착](parts/03-operating-systems.md#^p03-s04-6) |
| **균형 트리** | balanced tree | 넣고 뺄 때 모양을 고쳐 높이를 log n 근처로 묶는 트리 |  | [04번 4.2 탐색 트리와 균형 트리](parts/04-data-structures.md#^p04-s04-2) |
| **그래프** | graph | 점과 그것을 잇는 선으로 관계를 나타낸 구조 | 막대그래프 같은 그림을 말하는 것이 아니에요 | [04번 4.5 그래프 표현](parts/04-data-structures.md#^p04-s04-5) |
| **그리디** | greedy algorithm | 지금 가장 좋아 보이는 것을 고르고 돌아보지 않는 방법 |  | [05번 4.7 분할 정복·그리디·DP·백트래킹](parts/05-algorithms.md#^p05-s04-7) |
| **기본 키** | primary key (PK) | 행을 하나로 집어내는 열의 묶음. 겹치거나 비어 있을 수 없음 | 우리 자전거의 키는 bike_id가 아니라 (tenant_id, bike_id)예요 | [07번 3.2 키와 무결성 제약](parts/07-databases.md#^p07-s03-2) |
| **기아** | starvation | 어떤 흐름이 계속 순서를 못 얻는 상태 |  | [11번 4.4 교착·기아·라이브락](parts/11-concurrency.md#^p11-s04-4) |
| **깃옵스** | GitOps | 저장소에 적은 상태와 실제를 도구가 계속 맞추는 운영 방식 |  | [15번 4.6 IaC·CI/CD·GitOps](parts/15-infrastructure.md#^p15-s04-6) |
| **깊이 우선 탐색** | depth-first search (DFS) | 끝까지 갔다가 돌아오며 도는 방법 |  | [05번 4.4 BFS·DFS·위상 정렬](parts/05-algorithms.md#^p05-s04-4) |

### ㄴ

| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |
|---|---|---|---|---|
| **낙관적 잠금** | optimistic locking | 잠그지 않고 저장할 때 그사이 바뀌었는지 확인하는 방법 | 이름과 달리 아무것도 잠그지 않아요 | [07번 4.3 조건부 갱신](parts/07-databases.md#^p07-s04-3) |
| **너비 우선 탐색** | breadth-first search (BFS) | 먼저 발견한 점부터 한 겹씩 도는 방법 | 비용이 모두 같을 때만 가장 싼 길을 구해요 | [05번 4.4 BFS·DFS·위상 정렬](parts/05-algorithms.md#^p05-s04-4) |
| **널** | null (NULL) | 값이 아니라 "모름"을 나타내는 표시 | 0이나 빈 글자가 아니에요 | [07번 3.4 SQL과 NULL](parts/07-databases.md#^p07-s03-4) |
| **네임스페이스** | namespace | 프로세스에게 보이는 것을 나누는 Linux 기능 | Kubernetes의 네임스페이스는 자원의 이름을 묶는 다른 개념이에요 | [15번 3.3 이미지·네임스페이스·자원 제한](parts/15-infrastructure.md#^p15-s03-3) |
| **네트워크 분할** | network partition | 컴퓨터들이 두 무리로 갈라져 서로 이야기하지 못하는 것 |  | [13번 3.1 부분 실패](parts/13-distributed-systems.md#^p13-s03-1) |
| **노드** | node | Pod가 실제로 놓이는 서버 |  | [15번 4.1 Kubernetes의 구성 요소](parts/15-infrastructure.md#^p15-s04-1) |
| **논리 게이트** | logic gate | 비트를 받아 비트 하나를 내는 아주 작은 회로 |  | [02번 3.1 논리 게이트와 가산기](parts/02-architecture.md#^p02-s03-1) |
| **논리 시계** | logical clock | 시각 대신 원인과 결과의 순서를 숫자로 나타낸 것 | 벽시계와 달리 몇 시인지는 몰라요 | [13번 3.3 세 가지 시계](parts/13-distributed-systems.md#^p13-s03-3) |

### ㄷ

| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |
|---|---|---|---|---|
| **다익스트라** | Dijkstra's algorithm | 비용이 0 이상인 그래프에서 가장 싼 길을 구하는 방법 | 음수 비용이 있으면 벨만-포드를 써요 | [05번 5.2 최소 간선과 최소 비용](parts/05-algorithms.md#^p05-s05-2) |
| **다중 버전 동시성 제어** | multiversion concurrency control (MVCC) | 옛 버전을 남겨 읽기와 쓰기가 서로 안 기다리게 하는 방법 | 쓰기끼리는 여전히 기다려요 | [07번 5.3 MVCC](parts/07-databases.md#^p07-s05-3) |
| **다중 인스턴스 시험** | multi-instance test | 서버 프로세스를 둘 이상 띄우고 요청을 나눠 보내는 시험 | 한 프로세스의 스레드 여럿으로는 대신할 수 없어요 | [18번 8.4 두 인스턴스 시험](parts/18-integration.md#^p18-s08-4) |
| **다형성** | polymorphism | 같은 부탁에 받는 객체마다 다르게 응하는 것 |  | [09번 3.2 추상화와 다형성](parts/09-design.md#^p09-s03-2) |
| **단위 테스트** | unit test | 규칙 코드만 떼어 빠르게 확인하는 시험 | DB의 잠금은 확인하지 못해요 | [10번 4.1 테스트 계층](parts/10-software-engineering.md#^p10-s04-1) |
| **단조 시계** | monotonic clock | 뒤로 가지 않아서 걸린 시간을 재기 좋은 시계 | 벽시계는 조정되어 뒤로 갈 수 있어요 | [01번 4.5 시각, 시간대, 시간의 길이](parts/01-foundations.md#^p01-s04-5) |
| **데이터 경쟁** | data race | 하나 이상이 쓰기인데 먼저 일어남 관계가 없는 두 접근 | 경쟁 상태는 순서에 따라 결과가 달라지는 더 넓은 말이에요 | [11번 4.1 Java 메모리 모델과 happens-before](parts/11-concurrency.md#^p11-s04-1) |
| **데이터 소유권** | data ownership | 표마다 쓰는 주인이 하나라는 원칙 |  | [14번 4.4 데이터 소유권](parts/14-architecture.md#^p14-s04-4) |
| **데이터베이스 관리 시스템** | database management system (DBMS) | 동시성, 복구, 무결성, 조회를 맡아 데이터를 관리하는 프로그램 |  | [07번 01 정의와 등장 배경](parts/07-databases.md#^p07-s01) |
| **덱** | deque | 양쪽 끝에서 넣고 뺄 수 있는 구조 |  | [04번 3.4 스택·큐·덱](parts/04-data-structures.md#^p04-s03-4) |
| **도메인 이름 시스템** | Domain Name System (DNS) | 이름을 IP 주소로 바꿔 주는 나뉘어 있는 전화번호부 |  | [06번 4.2 DNS](parts/06-networking.md#^p06-s04-2) |
| **도메인 주도 설계** | domain-driven design (DDD) | 업무의 말과 코드의 말을 맞추고 뜻이 바뀌는 곳을 경계로 삼는 방법 |  | [14번 4.1 DDD의 경계와 불변 조건](parts/14-architecture.md#^p14-s04-1) |
| **돌연변이 테스트** | mutation testing | 코드를 일부러 망가뜨려 테스트가 알아채는지 보는 방법 |  | [10번 6.2 테스트를 의심하는 방법](parts/10-software-engineering.md#^p10-s06-2) |
| **동기화** | synchronization | 여러 실행 흐름의 순서를 정해 충돌을 막는 일 |  | [03번 4.6 경쟁 상태·동기화·교착](parts/03-operating-systems.md#^p03-s04-6) |
| **동시성** | concurrency | 여러 일이 겹쳐서 진행 중인 구조 | 병렬성은 정말 같은 순간에 실행되는 거예요 | [11번 3.1 동시성과 병렬성](parts/11-concurrency.md#^p11-s03-1) |
| **동적 계획법** | dynamic programming (DP) | 작은 문제의 답을 적어 두고 다시 쓰는 방법 | 분할 정복은 조각이 겹치지 않아요 | [05번 5.3 DP 표 채우기](parts/05-algorithms.md#^p05-s05-3) |
| **동적 디스패치** | dynamic dispatch | 실행할 때 실제 객체를 보고 부를 메서드를 고르는 일 |  | [08번 3.3 타입과 바인딩](parts/08-programming-languages.md#^p08-s03-3) |
| **동적 배열** | dynamic array | 꽉 차면 더 큰 배열로 이사하는 배열 | Java의 배열은 크기가 고정이고 `ArrayList`가 동적 배열이에요 | [04번 3.2 배열과 동적 배열](parts/04-data-structures.md#^p04-s03-2) |
| **드모르간의 법칙** | De Morgan's laws | 부정을 안으로 넣으면 '그리고'와 '또는'이 바뀌는 규칙 |  | [01번 3.3 참과 거짓, 논리 연산](parts/01-foundations.md#^p01-s03-3) |
| **디스크 동기화** | file synchronization (fsync) | 커널이 가진 파일 내용을 저장 장치까지 내려 달라는 부탁 | `flush()`는 프로그램에서 커널까지예요 | [03번 5.3 write에서 디스크까지](parts/03-operating-systems.md#^p03-s05-3) |
| **디자인 패턴** | design pattern | 자주 나오는 문제와 해법에 붙인 이름 |  | [09번 4.3 문제로 찾는 패턴 지도](parts/09-design.md#^p09-s04-3) |
| **디플로이먼트** | Deployment | 어떤 Pod가 몇 개여야 하고 어떻게 바꿀지 적은 선언 |  | [15번 4.2 Deployment·Service·외부 진입점](parts/15-infrastructure.md#^p15-s04-2) |

### ㄹ

| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |
|---|---|---|---|---|
| **라우팅** | routing | 다음에 넘길 옆 장치를 고르는 일 |  | [06번 3.3 IP·CIDR·라우팅](parts/06-networking.md#^p06-s03-3) |
| **라이브락** | livelock | 서로 양보하느라 바쁜데 진전이 없는 상태 |  | [11번 4.4 교착·기아·라이브락](parts/11-concurrency.md#^p11-s04-4) |
| **런타임** | runtime | 특정 언어의 프로그램이 돌아가는 환경 | 컴파일 시점은 실행하기 전이에요 | [00번 3.1 여섯 개의 층](parts/00-overview.md#^p00-s03-1) |
| **레지스터** | register | CPU 안에서 지금 쓰는 값을 담는 몇십 개의 칸 | 캐시는 자동으로 채워지고 레지스터는 명령이 직접 지정해요 | [02번 3.2 CPU·레지스터·메모리](parts/02-architecture.md#^p02-s03-2) |
| **로드밸런서** | load balancer (LB) | 여러 서버에 연결이나 요청을 나눠 주는 역방향 프록시 |  | [06번 6.2 프록시와 로드밸런서](parts/06-networking.md#^p06-s06-2) |
| **로컬 캐시와 공유 캐시** | local cache, shared cache | 앱 메모리 안의 캐시와 여러 앱이 함께 쓰는 캐시 |  | [16번 4.2 로컬 캐시와 공유 캐시](parts/16-system-design.md#^p16-s04-2) |
| **리틀의 법칙** | Little's law | 안에 있는 수의 평균 = 들어오는 속도 × 머무는 시간의 평균 |  | [17번 4.1 리틀의 법칙](parts/17-performance.md#^p17-s04-1) |
| **리팩터링** | refactoring | 보이는 동작은 그대로 두고 안의 구조를 고치는 일 |  | [10번 6.1 리팩터링과 회귀 방지](parts/10-software-engineering.md#^p10-s06-1) |

### ㅁ

| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |
|---|---|---|---|---|
| **마이크로서비스 아키텍처** | microservices architecture (MSA) | 업무 단위로 나눠 따로 배포하는 구조 |  | [14번 3.2 모놀리스·모듈형 모놀리스·MSA](parts/14-architecture.md#^p14-s03-2) |
| **먼저 일어남** | happens-before | 앞의 일의 결과가 뒤의 일에 보인다는 보장 | 시계로 먼저라는 뜻이 아니에요 | [11번 4.1 Java 메모리 모델과 happens-before](parts/11-concurrency.md#^p11-s04-1) |
| **멀티테넌시** | multi-tenancy | 한 시스템을 여러 고객이 나눠 쓰는 구조 |  | [12번 4.5 지역 경계](parts/12-security.md#^p12-s04-5) |
| **메모리 계층** | memory hierarchy | 작고 빠른 것부터 크고 느린 것까지 층으로 둔 기억 장치 |  | [02번 4.2 메모리 계층과 지역성](parts/02-architecture.md#^p02-s04-2) |
| **메모리 누수** | memory leak | 다시 안 쓸 메모리가 거둬지지 않고 쌓이는 것 |  | [08번 4.5 메모리 관리 방식](parts/08-programming-languages.md#^p08-s04-5) |
| **메모리 부족 종료** | OOM kill (OOM) | 메모리가 모자랄 때 커널이 프로세스를 강제로 끝내는 일 | Java의 `OutOfMemoryError`는 JVM이 던져요 | [03번 6.3 메모리 부족과 OOM](parts/03-operating-systems.md#^p03-s06-3) |
| **메모리 순서** | memory ordering | 한 코어의 쓰기들이 다른 코어에 보이는 순서의 규칙 |  | [02번 6.3 거짓 공유와 메모리 순서](parts/02-architecture.md#^p02-s06-3) |
| **메시지 인증 코드** | hash-based message authentication code (HMAC) | 나눠 가진 열쇠로 만들고 확인하는 표시 |  | [12번 3.3 해시·암호화·전자서명](parts/12-security.md#^p12-s03-3) |
| **멱등** | idempotence | 같은 일을 여러 번 해도 한 번 한 것과 결과가 같은 성질 | 안전(safe)은 상태를 아예 안 바꾸는 성질이에요 | [00번 4.2 돌멩이 서비스의 고정 데이터와 API 계약](parts/00-overview.md#^p00-s04-2) |
| **멱등 키** | idempotency key | 같은 의도의 요청임을 알아보게 붙이는 이름표 | 요청 ID는 보낼 때마다 새로 만들어요 | [00번 4.2 돌멩이 서비스의 고정 데이터와 API 계약](parts/00-overview.md#^p00-s04-2) |
| **명령 조회 책임 분리** | command query responsibility segregation (CQRS) | 바꾸는 모델과 읽는 모델을 나누는 것 |  | [14번 6.2 CQRS와 읽기 모델](parts/14-architecture.md#^p14-s06-2) |
| **명령어 집합 구조** | instruction set architecture (ISA) | CPU가 알아듣는 명령의 목록과 효과를 정한 약속 | 마이크로아키텍처는 그 약속을 구현한 방법이에요 | [02번 3.3 명령어 집합](parts/02-architecture.md#^p02-s03-3) |
| **명제** | proposition | 참인지 거짓인지 정해지는 문장 |  | [01번 3.3 참과 거짓, 논리 연산](parts/01-foundations.md#^p01-s03-3) |
| **모놀리스** | monolith | 한 덩어리로 배포하는 프로그램 | 엉킨 코드라는 뜻이 아니에요 | [14번 3.2 모놀리스·모듈형 모놀리스·MSA](parts/14-architecture.md#^p14-s03-2) |
| **모니터** | monitor | 잠금과 조건 기다리기를 묶은 장치. Java의 synchronized |  | [11번 3.3 뮤텍스·세마포어·모니터](parts/11-concurrency.md#^p11-s03-3) |
| **모듈형 모놀리스** | modular monolith | 한 덩어리로 배포하되 안의 경계를 도구로 지키는 프로그램 |  | [14번 3.2 모놀리스·모듈형 모놀리스·MSA](parts/14-architecture.md#^p14-s03-2) |
| **문맥 교환** | context switch | 코어 위의 스레드를 다른 스레드로 바꾸는 일 | 시스템 콜은 권한만 바뀌고 스레드는 그대로일 수 있어요 | [03번 4.2 문맥 교환](parts/03-operating-systems.md#^p03-s04-2) |
| **뮤텍스** | mutex | 한 번에 한 스레드만 들어가게 하는 잠금 |  | [03번 4.6 경쟁 상태·동기화·교착](parts/03-operating-systems.md#^p03-s04-6) |
| **미리 쓰기 로그** | write-ahead logging (WAL) | 표를 고친 내용보다 무엇을 고쳤는지 적은 로그를 먼저 저장하는 방법 |  | [07번 5.4 로그와 복구](parts/07-databases.md#^p07-s05-4) |

### ㅂ

| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |
|---|---|---|---|---|
| **바운디드 컨텍스트** | bounded context | 같은 낱말의 뜻이 하나로 유지되는 범위 |  | [14번 4.1 DDD의 경계와 불변 조건](parts/14-architecture.md#^p14-s04-1) |
| **바이트** | byte (B) | 비트 8개를 묶은 것. 256가지를 구분해요 | 네트워크 속도는 대개 비트로 말해요 | [01번 3.1 비트와 바이트](parts/01-foundations.md#^p01-s03-1) |
| **바이트코드** | bytecode | JVM이라는 가상 CPU의 명령 |  | [08번 4.2 바이트코드와 스택 머신](parts/08-programming-languages.md#^p08-s04-2) |
| **반례** | counterexample | "항상 그렇다"를 무너뜨리는 예 하나 | 예를 많이 드는 것은 증명이 아니에요 | [01번 6.1 명제, 반례, 귀납법](parts/01-foundations.md#^p01-s06-1) |
| **반증 가능한 가설** | falsifiable hypothesis | 틀렸다면 무엇이 보일지 미리 말할 수 있는 원인 후보 |  | [18번 10.1 운영 사고 분석](parts/18-integration.md#^p18-s10-1) |
| **배열** | array | 같은 크기의 칸을 빈틈없이 늘어놓은 구조 |  | [04번 3.2 배열과 동적 배열](parts/04-data-structures.md#^p04-s03-2) |
| **백분위** | percentile (p95, p99) | 줄 세웠을 때 그 비율까지를 채우는 값 | 퍼센트는 비율이고 백분위는 값이에요 | [01번 6.4 평균·분산·백분위](parts/01-foundations.md#^p01-s06-4) |
| **백분위수** | percentile (p50, p95, p99) | 작은 것부터 늘어놓았을 때 정한 비율의 자리에 있는 값 | 평균 내거나 더할 수 없어요 | [17번 3.2 평균과 백분위](parts/17-performance.md#^p17-s03-2) |
| **백오프** | backoff | 다시 할 때마다 간격을 늘리는 것 |  | [13번 4.5 재시도·백오프·지터와 멱등성](parts/13-distributed-systems.md#^p13-s04-5) |
| **백트래킹** | backtracking | 하나씩 골라 보고 안 되면 되돌리는 방법 |  | [05번 4.7 분할 정복·그리디·DP·백트래킹](parts/05-algorithms.md#^p05-s04-7) |
| **벨만-포드** | Bellman–Ford algorithm | 음수 비용이 있어도 되는 최단 경로 방법. 음수 고리를 알려 줘요 |  | [05번 6.2 음수 간선](parts/05-algorithms.md#^p05-s06-2) |
| **변환 색인 버퍼** | translation lookaside buffer (TLB) | 최근에 쓴 주소 변환을 담아 두는 CPU 안의 작은 캐시 |  | [03번 5.2 주소 변환과 페이지 폴트](parts/03-operating-systems.md#^p03-s05-2) |
| **병렬성** | parallelism | 여러 일이 같은 순간에 실행되는 것 |  | [11번 3.1 동시성과 병렬성](parts/11-concurrency.md#^p11-s03-1) |
| **병목** | bottleneck | 전체의 속도를 정하는 가장 좁은 곳 |  | [16번 3.3 병목과 확장](parts/16-system-design.md#^p16-s03-3) |
| **보상 트랜잭션** | compensating transaction | 앞서 끝난 일을 되돌리려고 새로 하는 일 |  | [13번 4.7 Saga·보상·분산 트랜잭션](parts/13-distributed-systems.md#^p13-s04-7) |
| **보조기억장치** | secondary storage | 전원이 꺼져도 남는 기억 장치. SSD나 HDD |  | [02번 6.4 보조기억장치](parts/02-architecture.md#^p02-s06-4) |
| **복구 시간 목표** | recovery time objective (RTO) | 크게 멈춘 뒤 돌아올 때까지 받아들일 수 있는 시간 |  | [16번 4.7 가용성과 복구 목표](parts/16-system-design.md#^p16-s04-7) |
| **복구 시점 목표** | recovery point objective (RPO) | 잃어도 받아들일 수 있는 데이터의 시간 범위 |  | [16번 4.7 가용성과 복구 목표](parts/16-system-design.md#^p16-s04-7) |
| **복제** | replication | 같은 자료를 여러 컴퓨터에 두는 것 |  | [13번 4.2 복제와 일관성 모델](parts/13-distributed-systems.md#^p13-s04-2) |
| **부동소수점** | floating point | 유효 숫자와 2의 거듭제곱으로 수를 적는 약속 | 고정소수점은 소수점 위치가 정해져 있어요 | [01번 4.2 부동소수점과 돈](parts/01-foundations.md#^p01-s04-2) |
| **부분 실패** | partial failure | 일부는 되고 일부는 안 된 상태로 계속 돌아가는 것 |  | [13번 3.1 부분 실패](parts/13-distributed-systems.md#^p13-s03-1) |
| **분기 예측** | branch prediction | 조건의 결과를 미리 짐작해 앞서 실행하는 것 |  | [02번 6.2 분기 예측과 투기 실행](parts/02-architecture.md#^p02-s06-2) |
| **분산** | variance | 값들이 평균에서 얼마나 흩어졌는지 | 표준편차는 분산의 제곱근이에요 | [01번 6.4 평균·분산·백분위](parts/01-foundations.md#^p01-s06-4) |
| **분산 모놀리스** | distributed monolith | 서버는 나눴는데 함께 배포하거나 표를 함께 써야 하는 상태 |  | [14번 3.2 모놀리스·모듈형 모놀리스·MSA](parts/14-architecture.md#^p14-s03-2) |
| **분산 시스템** | distributed system | 네트워크로만 이야기하는 여러 컴퓨터가 함께 일하는 시스템 |  | [13번 01 정의와 등장 배경](parts/13-distributed-systems.md#^p13-s01) |
| **분산 추적** | distributed tracing | 요청 하나가 여러 곳을 지나는 길을 번호로 잇는 기록 |  | [17번 3.4 로그·메트릭·분산 추적](parts/17-performance.md#^p17-s03-4) |
| **분할 상환** | amortized | 가끔 비싼 일의 비용을 여러 번에 나눠 셈하는 방법 | 평균은 입력이 고르다는 가정 위의 값이에요 | [04번 5.1 동적 배열이 커지는 순간](parts/04-data-structures.md#^p04-s05-1) |
| **불변 객체** | immutable object | 만든 뒤에 내용이 안 바뀌는 객체 | record라고 저절로 불변은 아니에요 | [09번 3.4 불변 객체](parts/09-design.md#^p09-s03-4) |
| **불변 조건** | invariant | 무엇이 바뀌어도 늘 지켜져야 하는 조건 | 불변 객체는 만들어진 뒤 값이 안 바뀌는 객체예요 | [00번 4.2 돌멩이 서비스의 고정 데이터와 API 계약](parts/00-overview.md#^p00-s04-2) |
| **불변식** | loop invariant | 반복을 돌 때마다 늘 참인 문장 | 불변 조건은 데이터가 늘 지켜야 할 업무 규칙이에요 | [05번 3.3 정확성·종료·불변식](parts/05-algorithms.md#^p05-s03-3) |
| **블로킹** | blocking | 지금 할 수 없을 때 부른 스레드를 잠재우는 방식 | 동기는 결과를 부른 쪽이 챙긴다는 뜻이에요 | [03번 6.1 블로킹·논블로킹, 동기·비동기](parts/03-operating-systems.md#^p03-s06-1) |
| **블룸 필터** | Bloom filter | 절대 없음 또는 아마 있음으로 답하는 작은 비트 배열 |  | [04번 6.3 디스크와 확률을 위한 구조](parts/04-data-structures.md#^p04-s06-3) |
| **비관적 잠금** | pessimistic locking | 먼저 잠그고 나서 읽고 고치는 방법 |  | [07번 4.3 조건부 갱신](parts/07-databases.md#^p07-s04-3) |
| **비교 후 교체** | compare-and-set (CAS) | 내가 본 값 그대로일 때만 바꾸는 한 번의 연산 |  | [11번 4.3 CAS와 원자 변수](parts/11-concurrency.md#^p11-s04-3) |
| **비기능 요구** | non-functional requirement | 무엇을 하는지가 아니라 얼마나 잘, 어떤 조건에서 하는지의 요구 |  | [10번 3.2 기능 요구와 비기능 요구](parts/10-software-engineering.md#^p10-s03-2) |
| **비동기** | asynchronous | 결과를 나중에 알림으로 받는 방식 | 논블로킹은 스레드가 잠들지 않는다는 뜻이에요 | [03번 6.1 블로킹·논블로킹, 동기·비동기](parts/03-operating-systems.md#^p03-s06-1) |
| **비트** | bit (b) | 0 또는 1을 담는 한 칸 | 바이트는 비트 8개예요 | [01번 3.1 비트와 바이트](parts/01-foundations.md#^p01-s03-1) |

### ㅅ

| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |
|---|---|---|---|---|
| **사가** | saga (Saga) | 작은 트랜잭션을 잇고 실패하면 보상하는 방법 | 롤백이 아니라 새로운 일을 더해요 | [13번 4.7 Saga·보상·분산 트랜잭션](parts/13-distributed-systems.md#^p13-s04-7) |
| **사용자 데이터그램 프로토콜** | User Datagram Protocol (UDP) | 확인 없이 보내는 전송 약속 |  | [06번 4.4 UDP와 QUIC](parts/06-networking.md#^p06-s04-4) |
| **사후 기록** | postmortem | 장애의 영향, 원인, 막을 장치를 탓하지 않고 적은 기록 |  | [17번 6.2 장애 대응과 사후 기록](parts/17-performance.md#^p17-s06-2) |
| **상속** | inheritance | 부모의 코드를 물려받아 한 종류로 만드는 방법 |  | [09번 3.3 상속과 합성](parts/09-design.md#^p09-s03-3) |
| **상태** | state | 지금 기억하고 있는 값 | 이력은 지금까지의 변화를 모두 남긴 것이에요 | [00번 4.1 상태와 소유자](parts/00-overview.md#^p00-s04-1) |
| **샤딩** | sharding | 데이터를 나눠 서로 다른 DB 서버에 두는 것 | 파티셔닝은 한 DB 안에서 나누는 것도 포함해요 | [16번 4.5 파티셔닝과 샤딩](parts/16-system-design.md#^p16-s04-5) |
| **서버** | server | 요청을 기다렸다 답하는 역할 | 기계를 서버라고 부르기도 하지만 원래는 역할의 이름이에요 | [00번 3.2 프로그램에서 노드까지, 일곱 낱말](parts/00-overview.md#^p00-s03-2) |
| **서버가 보내는 이벤트** | Server-Sent Events (SSE) | 연결을 열어 두고 서버가 계속 보내는 방식 | WebSocket은 양방향이에요 | [06번 7.1 폴링·SSE·WebSocket](parts/06-networking.md#^p06-s07-1) |
| **서비스 (Kubernetes)** | Service | 바뀌는 Pod들을 고정된 이름과 주소로 부르게 하는 규칙 | 업무를 맡은 '서비스'와 다른 말이에요 | [15번 4.2 Deployment·Service·외부 진입점](parts/15-infrastructure.md#^p15-s04-2) |
| **서비스 수준 목표** | service level objective (SLO) | 지표가 얼마면 되는지 정한 목표 | SLA는 못 지켰을 때의 책임까지 적은 계약이에요 | [17번 3.3 SLI와 SLO](parts/17-performance.md#^p17-s03-3) |
| **서비스 수준 지표** | service level indicator (SLI) | 서비스가 얼마나 잘 되는지 재는 값 |  | [17번 3.3 SLI와 SLO](parts/17-performance.md#^p17-s03-3) |
| **서킷 브레이커** | circuit breaker | 자꾸 실패하는 상대를 잠시 부르지 않는 장치 |  | [14번 5.2 장애 전파와 가용성 계산](parts/14-architecture.md#^p14-s05-2) |
| **선택도** | selectivity | 조건이 전체에서 얼마나 걸러 내는지의 비율 |  | [07번 6.1 실행 계획·선택도·통계](parts/07-databases.md#^p07-s06-1) |
| **선형성** | linearizability | 사본이 하나뿐인 것처럼 보이는 가장 강한 약속 | 직렬성은 여러 트랜잭션의 순서 이야기예요 | [13번 4.2 복제와 일관성 모델](parts/13-distributed-systems.md#^p13-s04-2) |
| **설계 결정 기록** | architecture decision record (ADR) | 결정 하나와 이유, 고르지 않은 대안을 적은 짧은 문서 |  | [10번 4.3 설계 결정 기록(ADR)](parts/10-software-engineering.md#^p10-s04-3) |
| **세계 멈춤** | stop-the-world (STW) | GC 등이 애플리케이션 스레드를 모두 멈추는 것 |  | [08번 6.2 GC와 일시 정지](parts/08-programming-languages.md#^p08-s06-2) |
| **세마포어** | semaphore | 한 번에 N개까지만 들어가게 하는 장치 | 뮤텍스는 하나이고 쥔 쪽이 풀어요 | [11번 3.3 뮤텍스·세마포어·모니터](parts/11-concurrency.md#^p11-s03-3) |
| **세션** | session | 서버가 기억하고 번호만 건네는 로그인 상태 |  | [12번 4.1 세션과 쿠키](parts/12-security.md#^p12-s04-1) |
| **소금** | salt | 비밀번호마다 다르게 섞는 난수. 비밀이 아님 |  | [12번 3.4 비밀번호 저장](parts/12-security.md#^p12-s03-4) |
| **소켓** | socket | 프로그램이 통신에 쓰는 창구 | 웹소켓은 HTTP에서 시작하는 양방향 통신 약속이에요 | [06번 3.4 포트와 소켓](parts/06-networking.md#^p06-s03-4) |
| **소프트웨어 공학** | software engineering | 여러 사람이 오랫동안 바꾸면서도 믿을 수 있는 소프트웨어를 만드는 방법 |  | [10번 01 정의와 등장 배경](parts/10-software-engineering.md#^p10-s01) |
| **수직 확장과 수평 확장** | scale up, scale out | 더 큰 한 대로 바꾸는 것과 여러 대로 늘리는 것 |  | [16번 3.3 병목과 확장](parts/16-system-design.md#^p16-s03-3) |
| **수평 Pod 자동 확장** | horizontal pod autoscaler (HPA) | 지표를 보고 Pod의 수를 바꾸는 컨트롤러 |  | [15번 4.5 HPA와 노드 증설](parts/15-infrastructure.md#^p15-s04-5) |
| **수학적 귀납법** | mathematical induction | 첫 경우와 이어 가기를 보여 모든 경우를 증명하는 방법 |  | [01번 6.1 명제, 반례, 귀납법](parts/01-foundations.md#^p01-s06-1) |
| **스레드** | thread | 프로세스 안에서 명령을 차례로 실행하는 흐름 | 같은 프로세스의 스레드는 힙을 함께 써요 | [03번 3.2 프로세스와 스레드](parts/03-operating-systems.md#^p03-s03-2) |
| **스레드 풀** | thread pool | 스레드를 정해진 수만큼 만들어 돌려 쓰는 장치 |  | [11번 6.1 스레드 풀](parts/11-concurrency.md#^p11-s06-1) |
| **스로틀링** | throttling | 정해진 구간의 CPU 시간을 다 써서 다음 구간까지 멈추는 일 | API의 요청 제한도 같은 말로 불러요 | [03번 6.2 CPU 한도와 스로틀링](parts/03-operating-systems.md#^p03-s06-2) |
| **스케줄러** | scheduler | 준비된 스레드 중 다음에 실행할 것을 고르는 커널의 부분 |  | [03번 4.1 실행 상태와 스케줄링](parts/03-operating-systems.md#^p03-s04-1) |
| **스택** | stack | 마지막에 넣은 것을 먼저 꺼내는 구조 | 스레드의 스택 메모리는 이 구조를 쓰는 구역이에요 | [04번 3.4 스택·큐·덱](parts/04-data-structures.md#^p04-s03-4) |
| **스택 프레임** | stack frame | 메서드 호출 하나의 지역 변수와 계산 공간 |  | [08번 4.1 함수 호출과 예외](parts/08-programming-languages.md#^p08-s04-1) |
| **스팬** | span | 추적에서 이름과 시작, 길이가 있는 한 구간 |  | [17번 3.4 로그·메트릭·분산 추적](parts/17-performance.md#^p17-s03-4) |
| **시간 복잡도** | time complexity | 입력이 커질 때 일의 양이 늘어나는 모양 | 실제 실행 시간은 상수와 캐시까지 포함해요 | [05번 3.2 점근 표기](parts/05-algorithms.md#^p05-s03-2) |
| **시스템 콜** | system call | 프로그램이 커널에 일을 부탁하는 창구 | 함수 호출은 권한이 바뀌지 않아요 | [03번 3.1 커널과 시스템 콜](parts/03-operating-systems.md#^p03-s03-1) |
| **신뢰 경계** | trust boundary | 믿는 정도가 바뀌어 다시 확인해야 하는 선 |  | [12번 3.1 기밀성·무결성·가용성과 신뢰 경계](parts/12-security.md#^p12-s03-1) |
| **실제 메모리 사용량** | resident set size (RSS) | 프로세스가 지금 실제 메모리에 올려 둔 양 | 가상 크기(VSZ)는 약속받은 주소의 양이에요 | [03번 4.3 가상 메모리](parts/03-operating-systems.md#^p03-s04-3) |
| **실행 계획** | query plan | DB가 고른, SQL을 실행하는 구체적인 방법 |  | [07번 6.1 실행 계획·선택도·통계](parts/07-databases.md#^p07-s06-1) |
| **쓰기 왜곡** | write skew | 서로 다른 행을 고쳤는데 합치면 규칙이 깨지는 현상 |  | [07번 6.3 쓰기 왜곡과 직렬화](parts/07-databases.md#^p07-s06-3) |

### ㅇ

| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |
|---|---|---|---|---|
| **아키텍처** | architecture | 나중에 바꾸기 어려운 결정들의 모음 | 컴퓨터 구조(02번)와 다른 말이에요 | [14번 01 정의와 등장 배경](parts/14-architecture.md#^p14-s01) |
| **안정 정렬** | stable sort | 값이 같은 것끼리 원래 순서를 지키는 정렬 |  | [05번 4.1 정렬](parts/05-algorithms.md#^p05-s04-1) |
| **알고리즘** | algorithm | 입력을 받아 원하는 출력을 내는 끝이 있는 명확한 절차 | 자료구조는 데이터를 놓는 방법이에요 | [05번 01 정의와 등장 배경](parts/05-algorithms.md#^p05-s01) |
| **암달의 법칙** | Amdahl's law | 나눌 수 없는 부분이 전체의 빨라지는 한계를 정한다는 법칙 |  | [11번 6.4 암달의 법칙](parts/11-concurrency.md#^p11-s06-4) |
| **암호학적 해시** | cryptographic hash | 내용을 되돌릴 수 없는 고정 길이 값으로 바꾸는 것 | 해시 테이블의 해시와 목적이 달라요 | [12번 3.3 해시·암호화·전자서명](parts/12-security.md#^p12-s03-3) |
| **앞이 뒤를 막음** | head-of-line blocking (HOL) | 앞의 것 하나가 늦어 뒤가 모두 기다리는 현상 |  | [06번 6.1 HTTP/1.1·2·3](parts/06-networking.md#^p06-s06-1) |
| **애그리거트** | aggregate | 불변 조건을 지키려고 함께 바뀌는 묶음 |  | [14번 4.1 DDD의 경계와 불변 조건](parts/14-architecture.md#^p14-s04-1) |
| **애자일** | agile | 변화에 대응하는 것을 더 높이 두는 개발의 가치 선언 | 특정 절차의 이름이 아니에요. 스크럼은 그 방법 하나예요 | [10번 3.3 개발 방법론](parts/10-software-engineering.md#^p10-s03-3) |
| **엔디언** | endianness | 여러 바이트 수에서 어느 쪽 바이트를 먼저 놓는가 | 비트 순서가 아니라 바이트 순서예요 | [01번 4.4 직렬화와 엔디언](parts/01-foundations.md#^p01-s04-4) |
| **역방향 프록시** | reverse proxy | 서버 쪽에 서서 대신 받아 뒤로 넘기는 서버 |  | [06번 6.2 프록시와 로드밸런서](parts/06-networking.md#^p06-s06-2) |
| **역압** | backpressure | 뒤가 밀리면 앞에 알려 천천히 보내게 하는 것 |  | [11번 6.3 비동기 작업과 역압](parts/11-concurrency.md#^p11-s06-3) |
| **연결 리스트** | linked list | 각 칸이 다음 칸의 위치를 갖고 이어진 구조 |  | [04번 3.3 연결 리스트](parts/04-data-structures.md#^p04-s03-3) |
| **연결 재사용** | keep-alive | 열린 연결을 다음 요청에도 쓰는 일 |  | [06번 5.2 이미 연결된 경우](parts/06-networking.md#^p06-s05-2) |
| **예외** | exception | 받아 줄 곳을 찾을 때까지 호출을 접으며 오류를 알리는 방법 |  | [08번 4.1 함수 호출과 예외](parts/08-programming-languages.md#^p08-s04-1) |
| **오류 예산** | error budget | 목표 안에서 실패해도 되는 양. 1 − SLO |  | [17번 3.3 SLI와 SLO](parts/17-performance.md#^p17-s03-3) |
| **오버플로** | overflow | 표현할 수 있는 끝을 넘어 반대편 값이 되는 것 | 스택 오버플로는 호출 스택 공간이 모자란 것이에요 | [01번 4.1 정수의 범위와 2의 보수](parts/01-foundations.md#^p01-s04-1) |
| **왕복 시간** | round-trip time (RTT) | 보낸 것이 가고 답이 돌아오기까지의 시간 |  | [06번 5.1 신규 연결로 보낸 요청 한 건](parts/06-networking.md#^p06-s05-1) |
| **외래 키** | foreign key (FK) | 다른 표에 실제로 있는 행만 가리키게 하는 제약 |  | [07번 3.2 키와 무결성 제약](parts/07-databases.md#^p07-s03-2) |
| **요청** | request | "이 일을 해 주세요"라고 보내는 메시지 한 통 | 응답은 그에 대한 답이에요. 요청을 보냈다고 처리된 것은 아니에요 | [00번 02 선수 지식](parts/00-overview.md#^p00-s02) |
| **요청 ID** | request ID | 메시지 한 통을 추적하는 번호 | 멱등 키는 다시 보내도 그대로예요 | [00번 4.2 돌멩이 서비스의 고정 데이터와 API 계약](parts/00-overview.md#^p00-s04-2) |
| **요청량과 제한** | request, limit | 잡아 두는 자원의 양과 넘지 못하는 양 |  | [15번 4.4 요청량과 제한](parts/15-infrastructure.md#^p15-s04-4) |
| **우선순위 큐** | priority queue | 가장 급한 것부터 꺼내는 약속. 흔히 힙으로 만들어요 |  | [04번 4.3 힙과 우선순위 큐](parts/04-data-structures.md#^p04-s04-3) |
| **우아한 종료** | graceful shutdown | 받은 일을 마치고 자원을 돌려준 뒤 끝나는 것 |  | [15번 5.3 점진 배포와 종료](parts/15-infrastructure.md#^p15-s05-3) |
| **운영체제** | operating system (OS) | 하드웨어를 만지는 권한을 독점하고 프로그램에 CPU·메모리·파일을 나눠 주는 프로그램 |  | [03번 01 정의와 등장 배경](parts/03-operating-systems.md#^p03-s01) |
| **원본** | source of truth | 여러 복사본 중 판단의 기준이 되는 데이터 | 캐시는 원본의 복사본이라 늦을 수 있어요 | [00번 4.1 상태와 소유자](parts/00-overview.md#^p00-s04-1) |
| **원자성** | atomicity | 묶은 변경이 전부 아니면 전무인 성질 | 동시성 책의 원자성은 "중간이 안 보인다"는 뜻으로도 써요 | [07번 4.1 트랜잭션과 ACID](parts/07-databases.md#^p07-s04-1) |
| **위상 정렬** | topological sort | 먼저 해야 할 일이 있는 관계에서 순서를 정하는 방법 |  | [05번 4.4 BFS·DFS·위상 정렬](parts/05-algorithms.md#^p05-s04-4) |
| **유니온 파인드** | union-find | 묶음의 대표를 찾고 두 묶음을 합치는 구조 |  | [04번 4.6 유니온 파인드](parts/04-data-structures.md#^p04-s04-6) |
| **유량 제한** | rate limiting | 정한 속도를 넘는 요청을 거절하는 것 |  | [16번 4.6 큐와 유량 제한](parts/16-system-design.md#^p16-s04-6) |
| **유한 오토마타** | finite automaton | 정해진 개수의 상태만으로 글자를 한 번씩 읽어 판단하는 기계 |  | [08번 6.3 정규 언어와 유한 오토마타](parts/08-programming-languages.md#^p08-s06-3) |
| **유효 시간** | time to live (TTL) | 적어 둔 답을 써도 되는 시간 |  | [06번 4.2 DNS](parts/06-networking.md#^p06-s04-2) |
| **응답** | response | 요청에 대한 답 한 통 | 응답이 없다는 것과 처리가 안 됐다는 것은 달라요 | [00번 5.2 응답이 사라진 경우](parts/00-overview.md#^p00-s05-2) |
| **응답 유실** | lost response | 처리는 끝났는데 답이 도착하지 못한 것 | 처리 실패는 일이 아예 안 된 것이에요 | [00번 5.2 응답이 사라진 경우](parts/00-overview.md#^p00-s05-2) |
| **응집도** | cohesion | 한 덩어리 안의 것들이 같은 이유로 함께 바뀌는 정도 |  | [09번 3.5 응집도와 결합도](parts/09-design.md#^p09-s03-5) |
| **의존성 역전** | dependency inversion (DIP) | 중요한 규칙이 정한 약속을 구현이 바라보게 화살표를 뒤집는 것 | 주입과 달리 방향의 이야기예요 | [09번 4.2 의존성 역전·주입·제어의 역전](parts/09-design.md#^p09-s04-2) |
| **의존성 주입** | dependency injection (DI) | 필요한 객체를 스스로 만들지 않고 밖에서 받는 방법 | 프레임워크 없이도 해요 | [09번 4.2 의존성 역전·주입·제어의 역전](parts/09-design.md#^p09-s04-2) |
| **이벤트** | event | 이미 일어난 사실의 알림 | 명령은 해 달라는 부탁이에요 | [14번 4.2 이벤트 기반 아키텍처](parts/14-architecture.md#^p14-s04-2) |
| **이진 탐색** | binary search | 정렬된 데이터에서 반씩 버리며 찾는 방법 |  | [05번 4.2 이진 탐색](parts/05-algorithms.md#^p05-s04-2) |
| **이진 탐색 트리** | binary search tree (BST) | 왼쪽은 작고 오른쪽은 큰 값만 오는 트리 |  | [04번 4.2 탐색 트리와 균형 트리](parts/04-data-structures.md#^p04-s04-2) |
| **인가** | authorization | 이 일을 이 자료에 해도 되는지 판단하는 것 |  | [12번 3.2 인증·인가·최소 권한](parts/12-security.md#^p12-s03-2) |
| **인덱스(데이터베이스)** | index | 표와 따로 두는, 정렬된 찾아보기 | 배열의 인덱스는 몇 번째 칸인지를 뜻해요 | [07번 4.4 B+ 트리와 복합 인덱스](parts/07-databases.md#^p07-s04-4) |
| **인수 조건** | acceptance criteria | 이게 되면 받아들인다고 미리 합의한 판정 기준 |  | [10번 3.1 요구사항과 인수 조건](parts/10-software-engineering.md#^p10-s03-1) |
| **인증** | authentication | 누구인지 확인하는 것 | 인가는 그 일을 해도 되는지예요 | [12번 3.2 인증·인가·최소 권한](parts/12-security.md#^p12-s03-2) |
| **인증된 암호화** | authenticated encryption | 숨기기와 고침 감지를 함께 하는 암호화 |  | [12번 3.3 해시·암호화·전자서명](parts/12-security.md#^p12-s03-3) |
| **인증서** | certificate | 공개 열쇠와 이름을 묶어 기관이 서명한 문서 |  | [12번 4.4 인증서와 TLS](parts/12-security.md#^p12-s04-4) |
| **인코딩** | encoding | 정보를 정해진 바이트 모양으로 바꾸는 약속 | 암호화와 달리 숨기는 것이 목적이 아니에요 | [01번 4.3 Unicode와 UTF-8](parts/01-foundations.md#^p01-s04-3) |
| **인터럽트** | interrupt | 장치가 CPU에게 일이 생겼다고 알리는 신호 | 폴링은 CPU가 계속 물어보는 방식이에요 | [02번 5.3 인터럽트와 DMA](parts/02-architecture.md#^p02-s05-3) |
| **인터프리트** | interpret | 코드를 읽으면서 바로 실행하는 일 | 언어의 성질이 아니라 실행 방법이에요 | [08번 3.1 소스에서 실행까지](parts/08-programming-languages.md#^p08-s03-1) |
| **일관성 모델** | consistency model | 사본이 얼마나 어긋나 보여도 되는지에 대한 약속 | ACID의 C와 다른 말이에요 | [13번 4.2 복제와 일관성 모델](parts/13-distributed-systems.md#^p13-s04-2) |
| **읽기 복제** | read replica | 읽기를 나눠 맡는 복제 DB | 백업이 아니에요 | [16번 4.4 읽기 복제](parts/16-system-design.md#^p16-s04-4) |
| **임계 구역** | critical section | 한 번에 하나만 들어가야 하는 코드 |  | [11번 3.3 뮤텍스·세마포어·모니터](parts/11-concurrency.md#^p11-s03-3) |

### ㅈ

| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |
|---|---|---|---|---|
| **자료구조** | data structure | 데이터를 놓는 방법과 그 위의 연산에 대한 약속 |  | [04번 01 정의와 등장 배경](parts/04-data-structures.md#^p04-s01) |
| **재귀** | recursion | 함수가 자신을 더 작은 입력으로 부르는 방법 |  | [05번 3.4 재귀](parts/05-algorithms.md#^p05-s03-4) |
| **적어도 한 번** | at least once | 확인받을 때까지 다시 보내 중복될 수 있는 전달 약속 |  | [13번 3.4 전달 보장과 업무 효과](parts/13-distributed-systems.md#^p13-s03-4) |
| **적재율** | load factor | 넣은 개수를 칸의 수로 나눈 값 |  | [04번 5.2 해시 충돌과 리사이징](parts/04-data-structures.md#^p04-s05-2) |
| **전가산기** | full adder | 두 비트와 올림을 더해 합과 새 올림을 내는 회로 | 반가산기는 아래에서 온 올림을 받지 않아요 | [02번 3.1 논리 게이트와 가산기](parts/02-architecture.md#^p02-s03-1) |
| **전송 계층 보안** | Transport Layer Security (TLS) | 엿보기·고치기·사칭을 막는 통로를 만드는 약속 | SSL은 이제 쓰지 않는 옛 이름이에요 | [06번 4.5 TLS](parts/06-networking.md#^p06-s04-5) |
| **전송 제어 프로토콜** | Transmission Control Protocol (TCP) | 바이트를 빠짐없이 순서대로 상대 커널까지 나르는 약속 |  | [06번 4.3 TCP 연결 상태](parts/06-networking.md#^p06-s04-3) |
| **전자서명** | digital signature | 개인 열쇠로 만들고 공개 열쇠로 누구나 확인하는 표시 |  | [12번 3.3 해시·암호화·전자서명](parts/12-security.md#^p12-s03-3) |
| **점근 표기** | asymptotic notation | 충분히 큰 입력에서 비용의 모양을 적는 방법. O, Ω, Θ | O는 최악의 경우라는 뜻이 아니에요 | [05번 3.2 점근 표기](parts/05-algorithms.md#^p05-s03-2) |
| **점진 배포** | rolling update | 새 버전을 조금씩 늘리고 옛것을 조금씩 줄이는 배포 |  | [15번 5.3 점진 배포와 종료](parts/15-infrastructure.md#^p15-s05-3) |
| **정규 언어** | regular language | 유한 오토마타로 알아볼 수 있는 글자들의 모임 | 괄호의 짝처럼 세어야 하는 것은 안 돼요 | [08번 6.3 정규 언어와 유한 오토마타](parts/08-programming-languages.md#^p08-s06-3) |
| **정규화(글자)** | normalization | 같은 글자를 나타내는 여러 모양을 한 모양으로 맞추는 것 | DB의 정규화는 표를 나누는 설계예요 | [01번 4.3 Unicode와 UTF-8](parts/01-foundations.md#^p01-s04-3) |
| **정규화(데이터베이스)** | normalization | 한 사실을 한곳에만 적도록 표를 나누는 일 | 글자의 정규화와 다른 말이에요 | [07번 3.3 정규화와 이상 현상](parts/07-databases.md#^p07-s03-3) |
| **정적 타입** | static typing | 실행하기 전에 타입을 확인하는 방식 | 강한 타입과는 다른 축이에요 | [08번 3.3 타입과 바인딩](parts/08-programming-languages.md#^p08-s03-3) |
| **정지 문제** | halting problem | 프로그램이 멈추는지를 모든 경우에 판정하는 문제. 풀 수 없음이 증명됨 |  | [05번 6.3 계산 가능성, P와 NP](parts/05-algorithms.md#^p05-s06-3) |
| **제어 그룹** | control group (cgroup) | 프로세스 묶음이 쓰는 양을 재고 막는 Linux 기능 |  | [15번 3.3 이미지·네임스페이스·자원 제한](parts/15-infrastructure.md#^p15-s03-3) |
| **제어의 역전** | inversion of control (IoC) | 흐름의 주인이 내 코드가 아니라 프레임워크인 구조 |  | [09번 4.2 의존성 역전·주입·제어의 역전](parts/09-design.md#^p09-s04-2) |
| **조건부 갱신** | conditional update | 판단 조건을 갱신 문장에 넣고 바뀐 행 수로 결과를 아는 방법 |  | [07번 4.3 조건부 갱신](parts/07-databases.md#^p07-s04-3) |
| **조건부 확률** | conditional probability | 어떤 일이 일어난 경우만 놓고 본 비율 | P(A 조건 B)와 P(B 조건 A)는 다른 질문이에요 | [01번 6.3 조건부 확률](parts/01-foundations.md#^p01-s06-3) |
| **조율된 누락** | coordinated omission | 부하 도구가 서버를 기다리느라 나쁜 순간의 표본을 빠뜨리는 것 |  | [17번 4.4 부하 실험과 워밍업](parts/17-performance.md#^p17-s04-4) |
| **조인** | join | 두 표의 줄을 조건에 맞게 짝지어 넓은 줄을 만드는 일 |  | [07번 3.5 조인과 집계](parts/07-databases.md#^p07-s03-5) |
| **주소 결정 프로토콜** | Address Resolution Protocol (ARP) | IP 주소를 쓰는 옆 장치의 MAC을 묻는 약속 | IPv6에서는 이웃 탐색이 이 일을 해요 | [06번 3.2 링크·MAC·ARP·이웃 탐색](parts/06-networking.md#^p06-s03-2) |
| **주소 변환** | network address translation (NAT) | 지나가는 패킷의 주소를 바꿔 적는 일 |  | [06번 4.1 DHCP와 NAT](parts/06-networking.md#^p06-s04-1) |
| **중앙처리장치** | central processing unit (CPU) | 명령을 가져와 실행하는 장치 | 코어는 그 안의 실행 단위 하나예요 | [02번 3.2 CPU·레지스터·메모리](parts/02-architecture.md#^p02-s03-2) |
| **증거** | evidence | 정해 둔 말이 맞는지 확인할 수 있는 기록이나 관찰 | 추측은 확인하기 전의 설명이에요 | [18번 4.1 사건과 증거](parts/18-integration.md#^p18-s04-1) |
| **지속적 통합** | continuous integration (CI) | 변경마다 깨끗한 환경에서 만들고 시험하는 습관과 장치 |  | [10번 5.3 CI가 하는 일](parts/10-software-engineering.md#^p10-s05-3) |
| **지역성** | locality | 방금 쓴 것이나 그 옆을 곧 다시 쓰는 경향 | 시간 지역성은 같은 것, 공간 지역성은 이웃한 것이에요 | [02번 4.2 메모리 계층과 지역성](parts/02-architecture.md#^p02-s04-2) |
| **지터** | jitter | 간격에 섞는 무작위 |  | [13번 4.5 재시도·백오프·지터와 멱등성](parts/13-distributed-systems.md#^p13-s04-5) |
| **직렬화** | serialization | 메모리의 객체를 한 줄의 바이트로 바꾸는 것 | DB의 직렬화 가능(serializable)은 격리 수준이에요 | [01번 4.4 직렬화와 엔디언](parts/01-foundations.md#^p01-s04-4) |
| **직접 메모리 접근** | direct memory access (DMA) | 장치가 CPU를 거치지 않고 메모리에 읽고 쓰는 것 |  | [02번 5.3 인터럽트와 DMA](parts/02-architecture.md#^p02-s05-3) |
| **진리표** | truth table | 조건의 모든 조합과 결과를 적은 표 |  | [01번 5.4 승인 조건의 논리식과 진리표](parts/01-foundations.md#^p01-s05-4) |

### ㅊ

| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |
|---|---|---|---|---|
| **참조** | reference | 객체가 있는 곳을 가리키는 값 | 객체 자체가 아니에요 | [08번 3.4 값과 참조](parts/08-programming-languages.md#^p08-s03-4) |
| **최소 권한** | least privilege | 일에 필요한 만큼만 권한을 주는 원칙 |  | [12번 3.2 인증·인가·최소 권한](parts/12-security.md#^p12-s03-2) |
| **최소 신장 트리** | minimum spanning tree (MST) | 모든 점을 잇는 선의 합이 가장 적은 연결 | 두 점 사이의 최단 경로와 다른 목표예요 | [05번 4.6 최소 신장 트리](parts/05-algorithms.md#^p05-s04-6) |
| **추상 구문 나무** | abstract syntax tree (AST) | 코드의 구조를 나무로 나타낸 것 |  | [08번 3.2 어휘 분석·구문 분석·AST](parts/08-programming-languages.md#^p08-s03-2) |
| **추상 자료형** | abstract data type (ADT) | 무엇을 할 수 있는지만 정한 약속 | 구현은 그 약속을 지키는 배치와 절차예요 | [04번 3.1 추상 자료형과 구현](parts/04-data-structures.md#^p04-s03-1) |
| **추상화** | abstraction | 복잡한 사정을 숨기고 간단한 약속만 내놓는 것 | 캡슐화는 그 약속 뒤의 데이터를 함부로 못 만지게 하는 것이에요 | [00번 6.1 추상화와 새는 틈](parts/00-overview.md#^p00-s06-1) |
| **충돌** | collision | 서로 다른 키가 같은 칸이나 같은 해시값을 갖는 일 |  | [04번 5.2 해시 충돌과 리사이징](parts/04-data-structures.md#^p04-s05-2) |

### ㅋ

| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |
|---|---|---|---|---|
| **캐시** | cache | 자주 쓰는 데이터를 가까운 곳에 둔 복사본 | 버퍼는 속도 차이를 메우려고 잠시 모아 두는 곳이에요 | [02번 4.2 메모리 계층과 지역성](parts/02-architecture.md#^p02-s04-2) |
| **캐시 라인** | cache line | 캐시가 한 번에 옮기는 묶음. 흔히 64바이트 | 페이지는 운영체제가 메모리를 관리하는 단위예요 | [02번 4.3 캐시 라인과 연관도](parts/02-architecture.md#^p02-s04-3) |
| **캐시 무효화** | cache invalidation | 원본이 바뀌었을 때 캐시의 값을 버리게 하는 것 |  | [16번 4.3 무효화·TTL·동시 만료](parts/16-system-design.md#^p16-s04-3) |
| **캐시 쇄도** | cache stampede | 인기 있는 값이 만료된 순간 요청이 한꺼번에 원본으로 몰리는 것 |  | [16번 4.3 무효화·TTL·동시 만료](parts/16-system-design.md#^p16-s04-3) |
| **캐시 유효 시간** | time to live (TTL) | 캐시의 값을 쓸 수 있는 시간. 낡음의 최댓값을 정해요 | DNS와 IP의 TTL은 뜻이 조금씩 달라요 | [16번 4.3 무효화·TTL·동시 만료](parts/16-system-design.md#^p16-s04-3) |
| **캐시 일관성** | cache coherence | 코어들의 복사본이 같은 주소에서 어긋나지 않게 하는 하드웨어의 약속 | 여러 단계를 한 덩어리로 묶어 주지는 않아요 | [02번 4.4 멀티코어와 캐시 일관성](parts/02-architecture.md#^p02-s04-4) |
| **캡슐화(객체)** | encapsulation | 규칙을 어길 길을 막고 약속한 부탁만 하게 하는 것 | 네트워크의 캡슐화와 다른 말이에요. getter와 setter를 만드는 것과도 달라요 | [09번 3.1 객체와 메시지, 캡슐화](parts/09-design.md#^p09-s03-1) |
| **캡슐화(네트워크)** | encapsulation | 위층의 데이터를 통째로 자기 봉투에 넣는 일 | 객체지향의 캡슐화는 상태를 객체 안에 감추는 일이에요 | [06번 3.1 계층과 캡슐화](parts/06-networking.md#^p06-s03-1) |
| **커널** | kernel | 운영체제에서 하드웨어를 직접 다루는 핵심 부분 | 운영체제에는 커널 밖의 도구와 라이브러리도 들어가요 | [03번 3.1 커널과 시스템 콜](parts/03-operating-systems.md#^p03-s03-1) |
| **커넥션 풀** | connection pool | 연결을 미리 만들어 두고 빌려주고 돌려받는 장치 | 최대 개수는 상한이지 지금 쓰는 수가 아니에요 | [07번 6.4 커넥션 풀](parts/07-databases.md#^p07-s06-4) |
| **컨테이너 이미지** | container image | 프로그램과 필요한 파일을 층으로 묶은 것 |  | [15번 3.3 이미지·네임스페이스·자원 제한](parts/15-infrastructure.md#^p15-s03-3) |
| **컨트롤 플레인** | control plane | 바라는 상태를 지키게 하는 Kubernetes의 관리 부품들 |  | [15번 4.1 Kubernetes의 구성 요소](parts/15-infrastructure.md#^p15-s04-1) |
| **컴파일** | compile | 한 언어의 코드를 다른 언어나 기계어로 미리 옮기는 일 |  | [08번 3.1 소스에서 실행까지](parts/08-programming-languages.md#^p08-s03-1) |
| **코드 포인트** | code point | Unicode가 글자에 붙인 번호 | 코드 단위는 인코딩이 쓰는 저장 칸이에요 | [01번 4.3 Unicode와 UTF-8](parts/01-foundations.md#^p01-s04-3) |
| **코드형 인프라** | infrastructure as code (IaC) | 인프라를 파일로 적어 되풀이해 만들 수 있게 하는 방법 |  | [15번 4.6 IaC·CI/CD·GitOps](parts/15-infrastructure.md#^p15-s04-6) |
| **코어** | core | 명령을 인출하고 실행하는 단위 | vCPU는 가상 머신에 보이는 CPU로, 물리 코어의 일부일 수 있어요 | [02번 4.4 멀티코어와 캐시 일관성](parts/02-architecture.md#^p02-s04-4) |
| **콘텐츠 보안 정책** | Content Security Policy (CSP) | 실행해도 되는 스크립트를 브라우저에 알리는 헤더 |  | [12번 6.1 출력 인코딩과 XSS](parts/12-security.md#^p12-s06-1) |
| **콘텐츠 전송 네트워크** | content delivery network (CDN) | 사용자 가까이에 둔 캐시 서버들 |  | [16번 4.1 로드밸런싱과 CDN](parts/16-system-design.md#^p16-s04-1) |
| **쿠키** | cookie | 서버가 맡기고 브라우저가 자동으로 붙여 보내는 작은 표 |  | [06번 6.4 쿠키와 CORS](parts/06-networking.md#^p06-s06-4) |
| **쿼럼** | quorum | 찬성하면 전체의 결정으로 치는 수. 보통 과반수 |  | [13번 4.3 쿼럼·리더·합의](parts/13-distributed-systems.md#^p13-s04-3) |
| **큐** | queue | 먼저 넣은 것을 먼저 꺼내는 구조 | 메시지 큐는 이 약속을 제공하는 서버 제품을 말해요 | [04번 3.4 스택·큐·덱](parts/04-data-structures.md#^p04-s03-4) |
| **클라우드** | cloud computing | 함께 쓰는 자원을 필요할 때 빠르게 빌리고 돌려주는 방식 |  | [15번 01 정의와 등장 배경](parts/15-infrastructure.md#^p15-s01) |
| **클래스 초기화** | class initialization | 클래스를 처음 쓸 때 정적 필드와 블록을 한 번 실행하는 일 |  | [08번 4.3 클래스 로딩과 초기화](parts/08-programming-languages.md#^p08-s04-3) |
| **클로저** | closure | 함수가 만들어진 곳의 변수를 함께 기억하는 것 |  | [08번 3.5 스코프와 클로저](parts/08-programming-languages.md#^p08-s03-5) |

### ㅌ

| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |
|---|---|---|---|---|
| **타임아웃** | timeout | 기다리기를 그만두는 시간의 끝 | 실패가 확인됐다는 뜻이 아니에요 | [00번 5.3 타임아웃 뒤에 가능한 세 가지](parts/00-overview.md#^p00-s05-3) |
| **테넌트** | tenant | 한 시스템을 나눠 쓰는 고객 단위. 이 책에서는 지역 | 사용자는 테넌트에 속한 사람이에요 | [00번 4.2 돌멩이 서비스의 고정 데이터와 API 계약](parts/00-overview.md#^p00-s04-2) |
| **테스트 대역** | test double | 시험할 때 진짜 대신 세우는 것 | 스텁은 답을 주고 목은 불린 방법을 검사해요 | [10번 4.2 테스트 대역](parts/10-software-engineering.md#^p10-s04-2) |
| **토큰 버킷** | token bucket | 일정하게 차는 토큰을 요청마다 하나씩 쓰는 유량 제한 방법 |  | [16번 4.6 큐와 유량 제한](parts/16-system-design.md#^p16-s04-6) |
| **토큰(언어)** | token | 어휘 분석이 끊어 낸 낱말 하나 | 로그인 토큰과 이름만 같아요 | [08번 3.2 어휘 분석·구문 분석·AST](parts/08-programming-languages.md#^p08-s03-2) |
| **통합 테스트** | integration test | 진짜 DB 같은 바깥과 이어서 확인하는 시험 |  | [10번 4.1 테스트 계층](parts/10-software-engineering.md#^p10-s04-1) |
| **트라이** | trie | 글자를 한 층에 하나씩 놓아 앞부분을 함께 쓰는 트리 |  | [04번 4.4 트라이](parts/04-data-structures.md#^p04-s04-4) |
| **트랜잭셔널 아웃박스** | transactional outbox | 보낼 이벤트를 업무 변경과 같은 트랜잭션에 적어 두는 방법 |  | [13번 4.6 아웃박스와 소비자 중복 제거](parts/13-distributed-systems.md#^p13-s04-6) |
| **트랜잭션** | transaction | 여러 변경을 묶어 모두 반영되거나 하나도 반영되지 않게 하는 단위 | 동시에 실행될 때의 안전은 격리 수준의 일이에요 | [07번 4.1 트랜잭션과 ACID](parts/07-databases.md#^p07-s04-1) |
| **트랜잭션 번호** | transaction ID (xid) | DB가 트랜잭션마다 붙이는 번호. PostgreSQL은 줄마다 만든 번호를 xmin에 적어요 |  | [18번 5.1 요청 한 건의 전체 추적](parts/18-integration.md#^p18-s05-1) |
| **트레이드오프** | trade-off | 하나를 얻으려고 다른 하나를 내주는 관계 |  | [00번 07 대안과 트레이드오프](parts/00-overview.md#^p00-s07) |

### ㅍ

| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |
|---|---|---|---|---|
| **파이프라인** | pipeline | 명령의 단계를 겹쳐 처리량을 늘리는 방식 | 명령 하나의 지연이 줄어드는 것은 아니에요 | [02번 6.1 파이프라인과 해저드](parts/02-architecture.md#^p02-s06-1) |
| **파일 디스크립터** | file descriptor (fd) | 프로세스가 연 파일이나 소켓을 가리키는 작은 정수 |  | [03번 3.3 파일 디스크립터](parts/03-operating-systems.md#^p03-s03-3) |
| **페이지** | page | 가상 메모리를 나누는 단위. 대개 4KB | DB의 페이지와 화면의 페이지는 다른 것이에요 | [03번 4.3 가상 메모리](parts/03-operating-systems.md#^p03-s04-3) |
| **페이지 캐시** | page cache | 커널이 파일 내용을 메모리에 보관해 두는 곳 | DB의 공용 버퍼는 DB가 따로 관리해요 | [03번 4.4 파일 시스템과 페이지 캐시](parts/03-operating-systems.md#^p03-s04-4) |
| **페이지 폴트** | page fault | 아직 연결되지 않은 페이지를 건드려 커널을 부르는 일 | 대부분은 오류가 아니에요 | [03번 5.2 주소 변환과 페이지 폴트](parts/03-operating-systems.md#^p03-s05-2) |
| **펜싱 토큰** | fencing token | 락을 얻을 때마다 커지는 번호. 저장소가 옛 번호를 거절 |  | [13번 6.1 분산 락의 한계](parts/13-distributed-systems.md#^p13-s06-1) |
| **평균** | mean | 모두 더해 개수로 나눈 값 | 중앙값(p50)은 줄 세운 가운데 값이에요 | [01번 6.4 평균·분산·백분위](parts/01-foundations.md#^p01-s06-4) |
| **포트** | port | 컴퓨터 안에서 받을 프로그램을 가리키는 번호 |  | [06번 3.4 포트와 소켓](parts/06-networking.md#^p06-s03-4) |
| **포화도** | saturation | 자원이 얼마나 꽉 찼는지 |  | [17번 3.1 처리량·지연·대기열·포화도](parts/17-performance.md#^p17-s03-1) |
| **프로그램** | program | 디스크에 놓인 명령의 묶음 | 프로세스는 그것이 실행 중인 상태예요 | [00번 3.2 프로그램에서 노드까지, 일곱 낱말](parts/00-overview.md#^p00-s03-2) |
| **프로그램 카운터** | program counter (PC) | 다음에 실행할 명령의 주소를 담은 레지스터 |  | [02번 3.2 CPU·레지스터·메모리](parts/02-architecture.md#^p02-s03-2) |
| **프로브** | probe | kubelet이 컨테이너의 상태를 정기적으로 묻는 확인 |  | [15번 4.3 프로브](parts/15-infrastructure.md#^p15-s04-3) |
| **프로세스** | process | 자기만의 메모리 공간과 열린 파일을 가진 실행 단위 | 프로그램은 저장된 명령이고 프로세스는 실행 중인 것이에요 | [03번 3.2 프로세스와 스레드](parts/03-operating-systems.md#^p03-s03-2) |
| **프로세스 간 통신** | inter-process communication (IPC) | 메모리를 나눠 쓰지 않는 프로세스들이 데이터를 주고받는 방법 |  | [03번 4.5 프로세스 간 통신(IPC)](parts/03-operating-systems.md#^p03-s04-5) |
| **프로파일링** | profiling | 프로그램이 시간이나 메모리를 어디에 쓰는지 재는 일 |  | [17번 4.3 프로파일링](parts/17-performance.md#^p17-s04-3) |
| **프록시(객체)** | proxy | 진짜와 같은 모양으로 앞뒤에 할 일을 하는 대리인 | 네트워크의 프록시와 생각은 같고 층이 달라요 | [09번 6.3 옵서버와 프록시](parts/09-design.md#^p09-s06-3) |

### ㅎ

| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |
|---|---|---|---|---|
| **하위 호환성** | backward compatibility | 바뀐 뒤에도 옛것이 그대로 동작하는 성질 |  | [10번 5.4 호환성을 지키는 변경](parts/10-software-engineering.md#^p10-s05-4) |
| **하트비트** | heartbeat | 살아 있음을 알리려고 주기적으로 보내는 신호 | 끊겼다고 일을 멈췄다는 뜻은 아니에요 | [13번 3.2 시간 제한과 실패 감지](parts/13-distributed-systems.md#^p13-s03-2) |
| **합성** | composition | 다른 객체를 안에 두고 시키는 방법 |  | [09번 3.3 상속과 합성](parts/09-design.md#^p09-s03-3) |
| **합의** | consensus | 일부가 죽어도 모두가 같은 하나의 값을 정하는 것 |  | [13번 4.3 쿼럼·리더·합의](parts/13-distributed-systems.md#^p13-s04-3) |
| **핫 키** | hot key | 유난히 많이 찾는 열쇠 하나 |  | [16번 6.1 지역 쏠림과 핫 키](parts/16-system-design.md#^p16-s06-1) |
| **해시 테이블** | hash table | 키를 숫자로 바꿔 배열의 칸을 고르는 구조 |  | [04번 4.1 해시 테이블](parts/04-data-structures.md#^p04-s04-1) |
| **해시 함수** | hash function | 입력을 정해진 크기의 숫자로 바꾸는 함수 | 보안용 암호학적 해시는 되돌리기와 충돌 찾기가 어려워야 해요 | [04번 4.1 해시 테이블](parts/04-data-structures.md#^p04-s04-1) |
| **행 수준 보안** | row-level security (RLS) | DB가 모든 문장에 행의 조건을 붙이는 기능 |  | [12번 6.5 쿼리·캐시·이벤트·로그의 지역 경계](parts/12-security.md#^p12-s06-5) |
| **헥사고날 아키텍처** | hexagonal architecture | 업무를 가운데 두고 바깥 기술을 구멍에 끼우는 구조 | 포트와 어댑터라고도 해요 | [14번 3.3 계층형·클린·헥사고날](parts/14-architecture.md#^p14-s03-3) |
| **협정 세계시** | Coordinated Universal Time (UTC) | 세계 공통의 시각 기준 | 시간대는 UTC에서 얼마나 떨어졌는지 정한 지역 규칙이에요 | [01번 4.5 시각, 시간대, 시간의 길이](parts/01-foundations.md#^p01-s04-5) |
| **형상관리** | configuration management | 무엇이 언제 왜 바뀌었는지 추적하고 되살릴 수 있게 하는 일 |  | [10번 3.4 형상관리와 Git](parts/10-software-engineering.md#^p10-s03-4) |
| **호스트** | host | 네트워크 주소를 가진 컴퓨터 한 대 | 노드는 Kubernetes가 Pod를 올리는 호스트예요 | [00번 3.2 프로그램에서 노드까지, 일곱 낱말](parts/00-overview.md#^p00-s03-2) |
| **혼잡 제어** | congestion control | 네트워크 길이 막히지 않게 보내는 양을 조절하는 일 |  | [06번 5.3 재전송·흐름 제어·혼잡 제어](parts/06-networking.md#^p06-s05-3) |
| **회귀** | regression | 되던 것이 다시 안 되는 것 |  | [10번 6.1 리팩터링과 회귀 방지](parts/10-software-engineering.md#^p10-s06-1) |
| **흐름 제어** | flow control | 받는 쪽이 넘치지 않게 보내는 양을 맞추는 일 | 혼잡 제어는 길이 막히지 않게 하는 일이에요 | [06번 5.3 재전송·흐름 제어·혼잡 제어](parts/06-networking.md#^p06-s05-3) |
| **힙(메모리)** | heap | 객체가 사는 공유 구역 | 자료구조의 힙과 이름만 같아요 | [08번 4.4 JVM 실행 영역](parts/08-programming-languages.md#^p08-s04-4) |
| **힙(자료구조)** | heap | 부모가 자식보다 작거나 같다는 규칙만 지키는 트리 | JVM의 힙은 객체가 사는 메모리 구역이에요 | [04번 4.3 힙과 우선순위 큐](parts/04-data-structures.md#^p04-s04-3) |

### 숫자·영문

| 한국어 | 영어 (약어) | 쉬운 정의 | 헷갈리는 개념과의 차이 | 대표 설명 |
|---|---|---|---|---|
| **16진수** | hexadecimal (hex) | 한 자리에 16가지를 쓰는 표기. 바이트 하나가 두 글자 | 값은 같고 적는 모양만 달라요 | [01번 3.2 2진수·10진수·16진수](parts/01-foundations.md#^p01-s03-2) |
| **2단계 커밋** | two-phase commit (2PC) | 모두 준비됐는지 묻고 함께 커밋하는 약속 |  | [13번 4.7 Saga·보상·분산 트랜잭션](parts/13-distributed-systems.md#^p13-s04-7) |
| **2의 보수** | two's complement | 맨 왼쪽 자리를 음수로 쳐서 음수를 나타내는 약속 |  | [01번 4.1 정수의 범위와 2의 보수](parts/01-foundations.md#^p01-s04-1) |
| **B+ 트리** | B+ tree | 마디가 페이지만큼 크고 잎끼리 이어진 균형 트리 |  | [07번 4.4 B+ 트리와 복합 인덱스](parts/07-databases.md#^p07-s04-4) |
| **CAP 정리** | CAP theorem (CAP) | 망이 갈라진 동안 선형성과 모든 요청에 대한 응답을 함께 보장할 수 없다는 정리 |  | [13번 4.4 CAP가 말하는 조건](parts/13-distributed-systems.md#^p13-s04-4) |
| **CIDR** | Classless Inter-Domain Routing (CIDR) | 앞부분의 비트 수로 주소 묶음을 나타내는 방법 |  | [06번 3.3 IP·CIDR·라우팅](parts/06-networking.md#^p06-s03-3) |
| **JIT 컴파일** | just-in-time compilation (JIT) | 실행 중에 자주 쓰는 코드를 기계어로 바꾸는 일 |  | [08번 6.1 인터프리터와 JIT](parts/08-programming-languages.md#^p08-s06-1) |
| **JSON 웹 토큰** | JSON Web Token (JWT) | 정보를 담고 서명한 토큰 | 암호화가 아니라 서명이에요 | [12번 4.2 JWT](parts/12-security.md#^p12-s04-2) |
| **MAC 주소** | media access control address (MAC) | 같은 네트워크 안에서 옆 장치를 가리키는 48비트 번호 | IP 주소는 네트워크 전체에서의 위치예요 | [06번 3.2 링크·MAC·ARP·이웃 탐색](parts/06-networking.md#^p06-s03-2) |
| **NP-완전** | NP-complete | 근거를 빨리 확인할 수 있는 문제 중 가장 어려운 축 | 풀 수 없는 문제라는 뜻이 아니에요 | [05번 6.3 계산 가능성, P와 NP](parts/05-algorithms.md#^p05-s06-3) |
| **OAuth** | OAuth 2.0 | 비밀번호를 주지 않고 권한을 맡기는 약속 | 신원 확인은 OIDC예요 | [12번 4.3 OAuth와 OIDC](parts/12-security.md#^p12-s04-3) |
| **OpenID Connect** | OpenID Connect (OIDC) | OAuth 위에 얹은 신원 확인 약속 |  | [12번 4.3 OAuth와 OIDC](parts/12-security.md#^p12-s04-3) |
| **QUIC** | QUIC | UDP 위에서 확인·재전송·암호화를 함께 하는 전송 약속 |  | [06번 4.4 UDP와 QUIC](parts/06-networking.md#^p06-s04-4) |
| **SOLID** | SOLID | 객체 설계를 살피는 다섯 가지 질문 |  | [09번 4.1 SOLID](parts/09-design.md#^p09-s04-1) |
| **SQL 인젝션** | SQL injection | 넣은 값이 SQL 문장의 일부가 되는 취약점 |  | [12번 5.3 파라미터 바인딩](parts/12-security.md#^p12-s05-3) |
| **Unicode** | Unicode | 세상의 글자에 번호를 붙인 표 | UTF-8은 그 번호를 바이트로 적는 방법이에요 | [01번 4.3 Unicode와 UTF-8](parts/01-foundations.md#^p01-s04-3) |
| **UTF-8** | UTF-8 | 코드 포인트를 1\~4바이트로 적는 인코딩 | UTF-16은 2바이트나 4바이트로 적어요 | [01번 4.3 Unicode와 UTF-8](parts/01-foundations.md#^p01-s04-3) |

## 영어 순서 색인

영어나 약어로 찾을 때 써요. 오른쪽의 한국어 이름으로 위 표에서 정의를 찾으세요.

| 영어 · 약어 | 한국어 | 대표 설명 |
|---|---|---|
| 2PC | 2단계 커밋 | [13번 4.7 Saga·보상·분산 트랜잭션](parts/13-distributed-systems.md#^p13-s04-7) |
| abstract data type | 추상 자료형 | [04번 3.1 추상 자료형과 구현](parts/04-data-structures.md#^p04-s03-1) |
| abstract syntax tree | 추상 구문 나무 | [08번 3.2 어휘 분석·구문 분석·AST](parts/08-programming-languages.md#^p08-s03-2) |
| abstraction | 추상화 | [00번 6.1 추상화와 새는 틈](parts/00-overview.md#^p00-s06-1) |
| acceptance criteria | 인수 조건 | [10번 3.1 요구사항과 인수 조건](parts/10-software-engineering.md#^p10-s03-1) |
| Address Resolution Protocol | 주소 결정 프로토콜 | [06번 3.2 링크·MAC·ARP·이웃 탐색](parts/06-networking.md#^p06-s03-2) |
| ADR | 설계 결정 기록 | [10번 4.3 설계 결정 기록(ADR)](parts/10-software-engineering.md#^p10-s04-3) |
| ADT | 추상 자료형 | [04번 3.1 추상 자료형과 구현](parts/04-data-structures.md#^p04-s03-1) |
| aggregate | 애그리거트 | [14번 4.1 DDD의 경계와 불변 조건](parts/14-architecture.md#^p14-s04-1) |
| agile | 애자일 | [10번 3.3 개발 방법론](parts/10-software-engineering.md#^p10-s03-3) |
| algorithm | 알고리즘 | [05번 01 정의와 등장 배경](parts/05-algorithms.md#^p05-s01) |
| Amdahl's law | 암달의 법칙 | [11번 6.4 암달의 법칙](parts/11-concurrency.md#^p11-s06-4) |
| amortized | 분할 상환 | [04번 5.1 동적 배열이 커지는 순간](parts/04-data-structures.md#^p04-s05-1) |
| architecture | 아키텍처 | [14번 01 정의와 등장 배경](parts/14-architecture.md#^p14-s01) |
| architecture decision record | 설계 결정 기록 | [10번 4.3 설계 결정 기록(ADR)](parts/10-software-engineering.md#^p10-s04-3) |
| ARP | 주소 결정 프로토콜 | [06번 3.2 링크·MAC·ARP·이웃 탐색](parts/06-networking.md#^p06-s03-2) |
| array | 배열 | [04번 3.2 배열과 동적 배열](parts/04-data-structures.md#^p04-s03-2) |
| AST | 추상 구문 나무 | [08번 3.2 어휘 분석·구문 분석·AST](parts/08-programming-languages.md#^p08-s03-2) |
| asymptotic notation | 점근 표기 | [05번 3.2 점근 표기](parts/05-algorithms.md#^p05-s03-2) |
| asynchronous | 비동기 | [03번 6.1 블로킹·논블로킹, 동기·비동기](parts/03-operating-systems.md#^p03-s06-1) |
| at least once | 적어도 한 번 | [13번 3.4 전달 보장과 업무 효과](parts/13-distributed-systems.md#^p13-s03-4) |
| atomicity | 원자성 | [07번 4.1 트랜잭션과 ACID](parts/07-databases.md#^p07-s04-1) |
| authenticated encryption | 인증된 암호화 | [12번 3.3 해시·암호화·전자서명](parts/12-security.md#^p12-s03-3) |
| authentication | 인증 | [12번 3.2 인증·인가·최소 권한](parts/12-security.md#^p12-s03-2) |
| authorization | 인가 | [12번 3.2 인증·인가·최소 권한](parts/12-security.md#^p12-s03-2) |
| B | 바이트 | [01번 3.1 비트와 바이트](parts/01-foundations.md#^p01-s03-1) |
| b | 비트 | [01번 3.1 비트와 바이트](parts/01-foundations.md#^p01-s03-1) |
| B+ tree | B+ 트리 | [07번 4.4 B+ 트리와 복합 인덱스](parts/07-databases.md#^p07-s04-4) |
| backoff | 백오프 | [13번 4.5 재시도·백오프·지터와 멱등성](parts/13-distributed-systems.md#^p13-s04-5) |
| backpressure | 역압 | [11번 6.3 비동기 작업과 역압](parts/11-concurrency.md#^p11-s06-3) |
| backtracking | 백트래킹 | [05번 4.7 분할 정복·그리디·DP·백트래킹](parts/05-algorithms.md#^p05-s04-7) |
| backward compatibility | 하위 호환성 | [10번 5.4 호환성을 지키는 변경](parts/10-software-engineering.md#^p10-s05-4) |
| balanced tree | 균형 트리 | [04번 4.2 탐색 트리와 균형 트리](parts/04-data-structures.md#^p04-s04-2) |
| Bellman–Ford algorithm | 벨만-포드 | [05번 6.2 음수 간선](parts/05-algorithms.md#^p05-s06-2) |
| BFS | 너비 우선 탐색 | [05번 4.4 BFS·DFS·위상 정렬](parts/05-algorithms.md#^p05-s04-4) |
| binary search | 이진 탐색 | [05번 4.2 이진 탐색](parts/05-algorithms.md#^p05-s04-2) |
| binary search tree | 이진 탐색 트리 | [04번 4.2 탐색 트리와 균형 트리](parts/04-data-structures.md#^p04-s04-2) |
| bit | 비트 | [01번 3.1 비트와 바이트](parts/01-foundations.md#^p01-s03-1) |
| blocking | 블로킹 | [03번 6.1 블로킹·논블로킹, 동기·비동기](parts/03-operating-systems.md#^p03-s06-1) |
| Bloom filter | 블룸 필터 | [04번 6.3 디스크와 확률을 위한 구조](parts/04-data-structures.md#^p04-s06-3) |
| bottleneck | 병목 | [16번 3.3 병목과 확장](parts/16-system-design.md#^p16-s03-3) |
| bounded context | 바운디드 컨텍스트 | [14번 4.1 DDD의 경계와 불변 조건](parts/14-architecture.md#^p14-s04-1) |
| branch prediction | 분기 예측 | [02번 6.2 분기 예측과 투기 실행](parts/02-architecture.md#^p02-s06-2) |
| breadth-first search | 너비 우선 탐색 | [05번 4.4 BFS·DFS·위상 정렬](parts/05-algorithms.md#^p05-s04-4) |
| BST | 이진 탐색 트리 | [04번 4.2 탐색 트리와 균형 트리](parts/04-data-structures.md#^p04-s04-2) |
| bulkhead | 격벽 | [16번 5.1 조회 경로와 승인 경로](parts/16-system-design.md#^p16-s05-1) |
| byte | 바이트 | [01번 3.1 비트와 바이트](parts/01-foundations.md#^p01-s03-1) |
| bytecode | 바이트코드 | [08번 4.2 바이트코드와 스택 머신](parts/08-programming-languages.md#^p08-s04-2) |
| cache | 캐시 | [02번 4.2 메모리 계층과 지역성](parts/02-architecture.md#^p02-s04-2) |
| cache coherence | 캐시 일관성 | [02번 4.4 멀티코어와 캐시 일관성](parts/02-architecture.md#^p02-s04-4) |
| cache invalidation | 캐시 무효화 | [16번 4.3 무효화·TTL·동시 만료](parts/16-system-design.md#^p16-s04-3) |
| cache line | 캐시 라인 | [02번 4.3 캐시 라인과 연관도](parts/02-architecture.md#^p02-s04-3) |
| cache stampede | 캐시 쇄도 | [16번 4.3 무효화·TTL·동시 만료](parts/16-system-design.md#^p16-s04-3) |
| CAP | CAP 정리 | [13번 4.4 CAP가 말하는 조건](parts/13-distributed-systems.md#^p13-s04-4) |
| CAP theorem | CAP 정리 | [13번 4.4 CAP가 말하는 조건](parts/13-distributed-systems.md#^p13-s04-4) |
| CAS | 비교 후 교체 | [11번 4.3 CAS와 원자 변수](parts/11-concurrency.md#^p11-s04-3) |
| CDN | 콘텐츠 전송 네트워크 | [16번 4.1 로드밸런싱과 CDN](parts/16-system-design.md#^p16-s04-1) |
| central processing unit | 중앙처리장치 | [02번 3.2 CPU·레지스터·메모리](parts/02-architecture.md#^p02-s03-2) |
| certificate | 인증서 | [12번 4.4 인증서와 TLS](parts/12-security.md#^p12-s04-4) |
| cgroup | 제어 그룹 | [15번 3.3 이미지·네임스페이스·자원 제한](parts/15-infrastructure.md#^p15-s03-3) |
| CI | 지속적 통합 | [10번 5.3 CI가 하는 일](parts/10-software-engineering.md#^p10-s05-3) |
| CIDR | CIDR | [06번 3.3 IP·CIDR·라우팅](parts/06-networking.md#^p06-s03-3) |
| circuit breaker | 서킷 브레이커 | [14번 5.2 장애 전파와 가용성 계산](parts/14-architecture.md#^p14-s05-2) |
| class initialization | 클래스 초기화 | [08번 4.3 클래스 로딩과 초기화](parts/08-programming-languages.md#^p08-s04-3) |
| Classless Inter-Domain Routing | CIDR | [06번 3.3 IP·CIDR·라우팅](parts/06-networking.md#^p06-s03-3) |
| closure | 클로저 | [08번 3.5 스코프와 클로저](parts/08-programming-languages.md#^p08-s03-5) |
| cloud computing | 클라우드 | [15번 01 정의와 등장 배경](parts/15-infrastructure.md#^p15-s01) |
| code point | 코드 포인트 | [01번 4.3 Unicode와 UTF-8](parts/01-foundations.md#^p01-s04-3) |
| cohesion | 응집도 | [09번 3.5 응집도와 결합도](parts/09-design.md#^p09-s03-5) |
| collision | 충돌 | [04번 5.2 해시 충돌과 리사이징](parts/04-data-structures.md#^p04-s05-2) |
| command query responsibility segregation | 명령 조회 책임 분리 | [14번 6.2 CQRS와 읽기 모델](parts/14-architecture.md#^p14-s06-2) |
| compare-and-set | 비교 후 교체 | [11번 4.3 CAS와 원자 변수](parts/11-concurrency.md#^p11-s04-3) |
| compensating transaction | 보상 트랜잭션 | [13번 4.7 Saga·보상·분산 트랜잭션](parts/13-distributed-systems.md#^p13-s04-7) |
| compile | 컴파일 | [08번 3.1 소스에서 실행까지](parts/08-programming-languages.md#^p08-s03-1) |
| composition | 합성 | [09번 3.3 상속과 합성](parts/09-design.md#^p09-s03-3) |
| concurrency | 동시성 | [11번 3.1 동시성과 병렬성](parts/11-concurrency.md#^p11-s03-1) |
| conditional probability | 조건부 확률 | [01번 6.3 조건부 확률](parts/01-foundations.md#^p01-s06-3) |
| conditional update | 조건부 갱신 | [07번 4.3 조건부 갱신](parts/07-databases.md#^p07-s04-3) |
| configuration management | 형상관리 | [10번 3.4 형상관리와 Git](parts/10-software-engineering.md#^p10-s03-4) |
| congestion control | 혼잡 제어 | [06번 5.3 재전송·흐름 제어·혼잡 제어](parts/06-networking.md#^p06-s05-3) |
| connection pool | 커넥션 풀 | [07번 6.4 커넥션 풀](parts/07-databases.md#^p07-s06-4) |
| consensus | 합의 | [13번 4.3 쿼럼·리더·합의](parts/13-distributed-systems.md#^p13-s04-3) |
| consistency model | 일관성 모델 | [13번 4.2 복제와 일관성 모델](parts/13-distributed-systems.md#^p13-s04-2) |
| container image | 컨테이너 이미지 | [15번 3.3 이미지·네임스페이스·자원 제한](parts/15-infrastructure.md#^p15-s03-3) |
| content delivery network | 콘텐츠 전송 네트워크 | [16번 4.1 로드밸런싱과 CDN](parts/16-system-design.md#^p16-s04-1) |
| Content Security Policy | 콘텐츠 보안 정책 | [12번 6.1 출력 인코딩과 XSS](parts/12-security.md#^p12-s06-1) |
| context switch | 문맥 교환 | [03번 4.2 문맥 교환](parts/03-operating-systems.md#^p03-s04-2) |
| continuous integration | 지속적 통합 | [10번 5.3 CI가 하는 일](parts/10-software-engineering.md#^p10-s05-3) |
| contract test | 계약 테스트 | [10번 4.1 테스트 계층](parts/10-software-engineering.md#^p10-s04-1) |
| control group | 제어 그룹 | [15번 3.3 이미지·네임스페이스·자원 제한](parts/15-infrastructure.md#^p15-s03-3) |
| control plane | 컨트롤 플레인 | [15번 4.1 Kubernetes의 구성 요소](parts/15-infrastructure.md#^p15-s04-1) |
| cookie | 쿠키 | [06번 6.4 쿠키와 CORS](parts/06-networking.md#^p06-s06-4) |
| coordinated omission | 조율된 누락 | [17번 4.4 부하 실험과 워밍업](parts/17-performance.md#^p17-s04-4) |
| Coordinated Universal Time | 협정 세계시 | [01번 4.5 시각, 시간대, 시간의 길이](parts/01-foundations.md#^p01-s04-5) |
| core | 코어 | [02번 4.4 멀티코어와 캐시 일관성](parts/02-architecture.md#^p02-s04-4) |
| CORS | 교차 출처 리소스 공유 | [06번 6.4 쿠키와 CORS](parts/06-networking.md#^p06-s06-4) |
| counterexample | 반례 | [01번 6.1 명제, 반례, 귀납법](parts/01-foundations.md#^p01-s06-1) |
| coupling | 결합도 | [09번 3.5 응집도와 결합도](parts/09-design.md#^p09-s03-5) |
| CPU | 중앙처리장치 | [02번 3.2 CPU·레지스터·메모리](parts/02-architecture.md#^p02-s03-2) |
| CQRS | 명령 조회 책임 분리 | [14번 6.2 CQRS와 읽기 모델](parts/14-architecture.md#^p14-s06-2) |
| critical section | 임계 구역 | [11번 3.3 뮤텍스·세마포어·모니터](parts/11-concurrency.md#^p11-s03-3) |
| Cross-Origin Resource Sharing | 교차 출처 리소스 공유 | [06번 6.4 쿠키와 CORS](parts/06-networking.md#^p06-s06-4) |
| cross-site request forgery | 교차 사이트 요청 위조 | [12번 6.2 CSRF](parts/12-security.md#^p12-s06-2) |
| cross-site scripting | 교차 사이트 스크립팅 | [12번 6.1 출력 인코딩과 XSS](parts/12-security.md#^p12-s06-1) |
| cryptographic hash | 암호학적 해시 | [12번 3.3 해시·암호화·전자서명](parts/12-security.md#^p12-s03-3) |
| CSP | 콘텐츠 보안 정책 | [12번 6.1 출력 인코딩과 XSS](parts/12-security.md#^p12-s06-1) |
| CSRF | 교차 사이트 요청 위조 | [12번 6.2 CSRF](parts/12-security.md#^p12-s06-2) |
| data ownership | 데이터 소유권 | [14번 4.4 데이터 소유권](parts/14-architecture.md#^p14-s04-4) |
| data race | 데이터 경쟁 | [11번 4.1 Java 메모리 모델과 happens-before](parts/11-concurrency.md#^p11-s04-1) |
| data structure | 자료구조 | [04번 01 정의와 등장 배경](parts/04-data-structures.md#^p04-s01) |
| database management system | 데이터베이스 관리 시스템 | [07번 01 정의와 등장 배경](parts/07-databases.md#^p07-s01) |
| DBMS | 데이터베이스 관리 시스템 | [07번 01 정의와 등장 배경](parts/07-databases.md#^p07-s01) |
| DDD | 도메인 주도 설계 | [14번 4.1 DDD의 경계와 불변 조건](parts/14-architecture.md#^p14-s04-1) |
| De Morgan's laws | 드모르간의 법칙 | [01번 3.3 참과 거짓, 논리 연산](parts/01-foundations.md#^p01-s03-3) |
| deadlock | 교착 상태 | [03번 4.6 경쟁 상태·동기화·교착](parts/03-operating-systems.md#^p03-s04-6) |
| dependency injection | 의존성 주입 | [09번 4.2 의존성 역전·주입·제어의 역전](parts/09-design.md#^p09-s04-2) |
| dependency inversion | 의존성 역전 | [09번 4.2 의존성 역전·주입·제어의 역전](parts/09-design.md#^p09-s04-2) |
| Deployment | 디플로이먼트 | [15번 4.2 Deployment·Service·외부 진입점](parts/15-infrastructure.md#^p15-s04-2) |
| depth-first search | 깊이 우선 탐색 | [05번 4.4 BFS·DFS·위상 정렬](parts/05-algorithms.md#^p05-s04-4) |
| deque | 덱 | [04번 3.4 스택·큐·덱](parts/04-data-structures.md#^p04-s03-4) |
| design pattern | 디자인 패턴 | [09번 4.3 문제로 찾는 패턴 지도](parts/09-design.md#^p09-s04-3) |
| DFS | 깊이 우선 탐색 | [05번 4.4 BFS·DFS·위상 정렬](parts/05-algorithms.md#^p05-s04-4) |
| DI | 의존성 주입 | [09번 4.2 의존성 역전·주입·제어의 역전](parts/09-design.md#^p09-s04-2) |
| digital signature | 전자서명 | [12번 3.3 해시·암호화·전자서명](parts/12-security.md#^p12-s03-3) |
| Dijkstra's algorithm | 다익스트라 | [05번 5.2 최소 간선과 최소 비용](parts/05-algorithms.md#^p05-s05-2) |
| DIP | 의존성 역전 | [09번 4.2 의존성 역전·주입·제어의 역전](parts/09-design.md#^p09-s04-2) |
| direct memory access | 직접 메모리 접근 | [02번 5.3 인터럽트와 DMA](parts/02-architecture.md#^p02-s05-3) |
| distributed monolith | 분산 모놀리스 | [14번 3.2 모놀리스·모듈형 모놀리스·MSA](parts/14-architecture.md#^p14-s03-2) |
| distributed system | 분산 시스템 | [13번 01 정의와 등장 배경](parts/13-distributed-systems.md#^p13-s01) |
| distributed tracing | 분산 추적 | [17번 3.4 로그·메트릭·분산 추적](parts/17-performance.md#^p17-s03-4) |
| DMA | 직접 메모리 접근 | [02번 5.3 인터럽트와 DMA](parts/02-architecture.md#^p02-s05-3) |
| DNS | 도메인 이름 시스템 | [06번 4.2 DNS](parts/06-networking.md#^p06-s04-2) |
| Domain Name System | 도메인 이름 시스템 | [06번 4.2 DNS](parts/06-networking.md#^p06-s04-2) |
| domain-driven design | 도메인 주도 설계 | [14번 4.1 DDD의 경계와 불변 조건](parts/14-architecture.md#^p14-s04-1) |
| DP | 동적 계획법 | [05번 5.3 DP 표 채우기](parts/05-algorithms.md#^p05-s05-3) |
| dynamic array | 동적 배열 | [04번 3.2 배열과 동적 배열](parts/04-data-structures.md#^p04-s03-2) |
| dynamic dispatch | 동적 디스패치 | [08번 3.3 타입과 바인딩](parts/08-programming-languages.md#^p08-s03-3) |
| dynamic programming | 동적 계획법 | [05번 5.3 DP 표 채우기](parts/05-algorithms.md#^p05-s05-3) |
| encapsulation | 캡슐화(객체) | [09번 3.1 객체와 메시지, 캡슐화](parts/09-design.md#^p09-s03-1) |
| encapsulation | 캡슐화(네트워크) | [06번 3.1 계층과 캡슐화](parts/06-networking.md#^p06-s03-1) |
| encoding | 인코딩 | [01번 4.3 Unicode와 UTF-8](parts/01-foundations.md#^p01-s04-3) |
| endianness | 엔디언 | [01번 4.4 직렬화와 엔디언](parts/01-foundations.md#^p01-s04-4) |
| error budget | 오류 예산 | [17번 3.3 SLI와 SLO](parts/17-performance.md#^p17-s03-3) |
| event | 이벤트 | [14번 4.2 이벤트 기반 아키텍처](parts/14-architecture.md#^p14-s04-2) |
| eventual consistency | 결국 같아짐 | [13번 4.2 복제와 일관성 모델](parts/13-distributed-systems.md#^p13-s04-2) |
| evidence | 증거 | [18번 4.1 사건과 증거](parts/18-integration.md#^p18-s04-1) |
| exception | 예외 | [08번 4.1 함수 호출과 예외](parts/08-programming-languages.md#^p08-s04-1) |
| false sharing | 거짓 공유 | [02번 6.3 거짓 공유와 메모리 순서](parts/02-architecture.md#^p02-s06-3) |
| falsifiable hypothesis | 반증 가능한 가설 | [18번 10.1 운영 사고 분석](parts/18-integration.md#^p18-s10-1) |
| fd | 파일 디스크립터 | [03번 3.3 파일 디스크립터](parts/03-operating-systems.md#^p03-s03-3) |
| fencing token | 펜싱 토큰 | [13번 6.1 분산 락의 한계](parts/13-distributed-systems.md#^p13-s06-1) |
| file descriptor | 파일 디스크립터 | [03번 3.3 파일 디스크립터](parts/03-operating-systems.md#^p03-s03-3) |
| file synchronization | 디스크 동기화 | [03번 5.3 write에서 디스크까지](parts/03-operating-systems.md#^p03-s05-3) |
| finite automaton | 유한 오토마타 | [08번 6.3 정규 언어와 유한 오토마타](parts/08-programming-languages.md#^p08-s06-3) |
| FK | 외래 키 | [07번 3.2 키와 무결성 제약](parts/07-databases.md#^p07-s03-2) |
| floating point | 부동소수점 | [01번 4.2 부동소수점과 돈](parts/01-foundations.md#^p01-s04-2) |
| flow control | 흐름 제어 | [06번 5.3 재전송·흐름 제어·혼잡 제어](parts/06-networking.md#^p06-s05-3) |
| foreign key | 외래 키 | [07번 3.2 키와 무결성 제약](parts/07-databases.md#^p07-s03-2) |
| fsync | 디스크 동기화 | [03번 5.3 write에서 디스크까지](parts/03-operating-systems.md#^p03-s05-3) |
| full adder | 전가산기 | [02번 3.1 논리 게이트와 가산기](parts/02-architecture.md#^p02-s03-1) |
| garbage collection | 가비지 컬렉션 | [08번 5.3 객체가 사라지기까지](parts/08-programming-languages.md#^p08-s05-3) |
| GC | 가비지 컬렉션 | [08번 5.3 객체가 사라지기까지](parts/08-programming-languages.md#^p08-s05-3) |
| GitOps | 깃옵스 | [15번 4.6 IaC·CI/CD·GitOps](parts/15-infrastructure.md#^p15-s04-6) |
| graceful shutdown | 우아한 종료 | [15번 5.3 점진 배포와 종료](parts/15-infrastructure.md#^p15-s05-3) |
| graph | 그래프 | [04번 4.5 그래프 표현](parts/04-data-structures.md#^p04-s04-5) |
| greedy algorithm | 그리디 | [05번 4.7 분할 정복·그리디·DP·백트래킹](parts/05-algorithms.md#^p05-s04-7) |
| halting problem | 정지 문제 | [05번 6.3 계산 가능성, P와 NP](parts/05-algorithms.md#^p05-s06-3) |
| happens-before | 먼저 일어남 | [11번 4.1 Java 메모리 모델과 happens-before](parts/11-concurrency.md#^p11-s04-1) |
| hash function | 해시 함수 | [04번 4.1 해시 테이블](parts/04-data-structures.md#^p04-s04-1) |
| hash table | 해시 테이블 | [04번 4.1 해시 테이블](parts/04-data-structures.md#^p04-s04-1) |
| hash-based message authentication code | 메시지 인증 코드 | [12번 3.3 해시·암호화·전자서명](parts/12-security.md#^p12-s03-3) |
| head-of-line blocking | 앞이 뒤를 막음 | [06번 6.1 HTTP/1.1·2·3](parts/06-networking.md#^p06-s06-1) |
| heap | 힙(메모리) | [08번 4.4 JVM 실행 영역](parts/08-programming-languages.md#^p08-s04-4) |
| heap | 힙(자료구조) | [04번 4.3 힙과 우선순위 큐](parts/04-data-structures.md#^p04-s04-3) |
| heartbeat | 하트비트 | [13번 3.2 시간 제한과 실패 감지](parts/13-distributed-systems.md#^p13-s03-2) |
| hex | 16진수 | [01번 3.2 2진수·10진수·16진수](parts/01-foundations.md#^p01-s03-2) |
| hexadecimal | 16진수 | [01번 3.2 2진수·10진수·16진수](parts/01-foundations.md#^p01-s03-2) |
| hexagonal architecture | 헥사고날 아키텍처 | [14번 3.3 계층형·클린·헥사고날](parts/14-architecture.md#^p14-s03-3) |
| HMAC | 메시지 인증 코드 | [12번 3.3 해시·암호화·전자서명](parts/12-security.md#^p12-s03-3) |
| HOL | 앞이 뒤를 막음 | [06번 6.1 HTTP/1.1·2·3](parts/06-networking.md#^p06-s06-1) |
| horizontal pod autoscaler | 수평 Pod 자동 확장 | [15번 4.5 HPA와 노드 증설](parts/15-infrastructure.md#^p15-s04-5) |
| host | 호스트 | [00번 3.2 프로그램에서 노드까지, 일곱 낱말](parts/00-overview.md#^p00-s03-2) |
| hot key | 핫 키 | [16번 6.1 지역 쏠림과 핫 키](parts/16-system-design.md#^p16-s06-1) |
| HPA | 수평 Pod 자동 확장 | [15번 4.5 HPA와 노드 증설](parts/15-infrastructure.md#^p15-s04-5) |
| IaC | 코드형 인프라 | [15번 4.6 IaC·CI/CD·GitOps](parts/15-infrastructure.md#^p15-s04-6) |
| idempotence | 멱등 | [00번 4.2 돌멩이 서비스의 고정 데이터와 API 계약](parts/00-overview.md#^p00-s04-2) |
| idempotency key | 멱등 키 | [00번 4.2 돌멩이 서비스의 고정 데이터와 API 계약](parts/00-overview.md#^p00-s04-2) |
| immutable object | 불변 객체 | [09번 3.4 불변 객체](parts/09-design.md#^p09-s03-4) |
| index | 인덱스(데이터베이스) | [07번 4.4 B+ 트리와 복합 인덱스](parts/07-databases.md#^p07-s04-4) |
| infrastructure as code | 코드형 인프라 | [15번 4.6 IaC·CI/CD·GitOps](parts/15-infrastructure.md#^p15-s04-6) |
| inheritance | 상속 | [09번 3.3 상속과 합성](parts/09-design.md#^p09-s03-3) |
| instruction set architecture | 명령어 집합 구조 | [02번 3.3 명령어 집합](parts/02-architecture.md#^p02-s03-3) |
| integration test | 통합 테스트 | [10번 4.1 테스트 계층](parts/10-software-engineering.md#^p10-s04-1) |
| inter-process communication | 프로세스 간 통신 | [03번 4.5 프로세스 간 통신(IPC)](parts/03-operating-systems.md#^p03-s04-5) |
| interpret | 인터프리트 | [08번 3.1 소스에서 실행까지](parts/08-programming-languages.md#^p08-s03-1) |
| interrupt | 인터럽트 | [02번 5.3 인터럽트와 DMA](parts/02-architecture.md#^p02-s05-3) |
| invariant | 불변 조건 | [00번 4.2 돌멩이 서비스의 고정 데이터와 API 계약](parts/00-overview.md#^p00-s04-2) |
| inversion of control | 제어의 역전 | [09번 4.2 의존성 역전·주입·제어의 역전](parts/09-design.md#^p09-s04-2) |
| IoC | 제어의 역전 | [09번 4.2 의존성 역전·주입·제어의 역전](parts/09-design.md#^p09-s04-2) |
| IPC | 프로세스 간 통신 | [03번 4.5 프로세스 간 통신(IPC)](parts/03-operating-systems.md#^p03-s04-5) |
| ISA | 명령어 집합 구조 | [02번 3.3 명령어 집합](parts/02-architecture.md#^p02-s03-3) |
| isolation level | 격리 수준 | [07번 4.2 격리 수준과 이상 현상](parts/07-databases.md#^p07-s04-2) |
| JIT | JIT 컴파일 | [08번 6.1 인터프리터와 JIT](parts/08-programming-languages.md#^p08-s06-1) |
| jitter | 지터 | [13번 4.5 재시도·백오프·지터와 멱등성](parts/13-distributed-systems.md#^p13-s04-5) |
| join | 조인 | [07번 3.5 조인과 집계](parts/07-databases.md#^p07-s03-5) |
| JSON Web Token | JSON 웹 토큰 | [12번 4.2 JWT](parts/12-security.md#^p12-s04-2) |
| just-in-time compilation | JIT 컴파일 | [08번 6.1 인터프리터와 JIT](parts/08-programming-languages.md#^p08-s06-1) |
| JWT | JSON 웹 토큰 | [12번 4.2 JWT](parts/12-security.md#^p12-s04-2) |
| keep-alive | 연결 재사용 | [06번 5.2 이미 연결된 경우](parts/06-networking.md#^p06-s05-2) |
| kernel | 커널 | [03번 3.1 커널과 시스템 콜](parts/03-operating-systems.md#^p03-s03-1) |
| layer | 계층 | [06번 3.1 계층과 캡슐화](parts/06-networking.md#^p06-s03-1) |
| LB | 로드밸런서 | [06번 6.2 프록시와 로드밸런서](parts/06-networking.md#^p06-s06-2) |
| least privilege | 최소 권한 | [12번 3.2 인증·인가·최소 권한](parts/12-security.md#^p12-s03-2) |
| linearizability | 선형성 | [13번 4.2 복제와 일관성 모델](parts/13-distributed-systems.md#^p13-s04-2) |
| linked list | 연결 리스트 | [04번 3.3 연결 리스트](parts/04-data-structures.md#^p04-s03-3) |
| Little's law | 리틀의 법칙 | [17번 4.1 리틀의 법칙](parts/17-performance.md#^p17-s04-1) |
| livelock | 라이브락 | [11번 4.4 교착·기아·라이브락](parts/11-concurrency.md#^p11-s04-4) |
| load balancer | 로드밸런서 | [06번 6.2 프록시와 로드밸런서](parts/06-networking.md#^p06-s06-2) |
| load factor | 적재율 | [04번 5.2 해시 충돌과 리사이징](parts/04-data-structures.md#^p04-s05-2) |
| local cache, shared cache | 로컬 캐시와 공유 캐시 | [16번 4.2 로컬 캐시와 공유 캐시](parts/16-system-design.md#^p16-s04-2) |
| locality | 지역성 | [02번 4.2 메모리 계층과 지역성](parts/02-architecture.md#^p02-s04-2) |
| logic gate | 논리 게이트 | [02번 3.1 논리 게이트와 가산기](parts/02-architecture.md#^p02-s03-1) |
| logical clock | 논리 시계 | [13번 3.3 세 가지 시계](parts/13-distributed-systems.md#^p13-s03-3) |
| loop invariant | 불변식 | [05번 3.3 정확성·종료·불변식](parts/05-algorithms.md#^p05-s03-3) |
| lost response | 응답 유실 | [00번 5.2 응답이 사라진 경우](parts/00-overview.md#^p00-s05-2) |
| MAC | MAC 주소 | [06번 3.2 링크·MAC·ARP·이웃 탐색](parts/06-networking.md#^p06-s03-2) |
| mathematical induction | 수학적 귀납법 | [01번 6.1 명제, 반례, 귀납법](parts/01-foundations.md#^p01-s06-1) |
| mean | 평균 | [01번 6.4 평균·분산·백분위](parts/01-foundations.md#^p01-s06-4) |
| media access control address | MAC 주소 | [06번 3.2 링크·MAC·ARP·이웃 탐색](parts/06-networking.md#^p06-s03-2) |
| memory hierarchy | 메모리 계층 | [02번 4.2 메모리 계층과 지역성](parts/02-architecture.md#^p02-s04-2) |
| memory leak | 메모리 누수 | [08번 4.5 메모리 관리 방식](parts/08-programming-languages.md#^p08-s04-5) |
| memory ordering | 메모리 순서 | [02번 6.3 거짓 공유와 메모리 순서](parts/02-architecture.md#^p02-s06-3) |
| microservices architecture | 마이크로서비스 아키텍처 | [14번 3.2 모놀리스·모듈형 모놀리스·MSA](parts/14-architecture.md#^p14-s03-2) |
| minimum spanning tree | 최소 신장 트리 | [05번 4.6 최소 신장 트리](parts/05-algorithms.md#^p05-s04-6) |
| modular monolith | 모듈형 모놀리스 | [14번 3.2 모놀리스·모듈형 모놀리스·MSA](parts/14-architecture.md#^p14-s03-2) |
| monitor | 모니터 | [11번 3.3 뮤텍스·세마포어·모니터](parts/11-concurrency.md#^p11-s03-3) |
| monolith | 모놀리스 | [14번 3.2 모놀리스·모듈형 모놀리스·MSA](parts/14-architecture.md#^p14-s03-2) |
| monotonic clock | 단조 시계 | [01번 4.5 시각, 시간대, 시간의 길이](parts/01-foundations.md#^p01-s04-5) |
| MSA | 마이크로서비스 아키텍처 | [14번 3.2 모놀리스·모듈형 모놀리스·MSA](parts/14-architecture.md#^p14-s03-2) |
| MST | 최소 신장 트리 | [05번 4.6 최소 신장 트리](parts/05-algorithms.md#^p05-s04-6) |
| multi-instance test | 다중 인스턴스 시험 | [18번 8.4 두 인스턴스 시험](parts/18-integration.md#^p18-s08-4) |
| multi-tenancy | 멀티테넌시 | [12번 4.5 지역 경계](parts/12-security.md#^p12-s04-5) |
| multiversion concurrency control | 다중 버전 동시성 제어 | [07번 5.3 MVCC](parts/07-databases.md#^p07-s05-3) |
| mutation testing | 돌연변이 테스트 | [10번 6.2 테스트를 의심하는 방법](parts/10-software-engineering.md#^p10-s06-2) |
| mutex | 뮤텍스 | [03번 4.6 경쟁 상태·동기화·교착](parts/03-operating-systems.md#^p03-s04-6) |
| MVCC | 다중 버전 동시성 제어 | [07번 5.3 MVCC](parts/07-databases.md#^p07-s05-3) |
| namespace | 네임스페이스 | [15번 3.3 이미지·네임스페이스·자원 제한](parts/15-infrastructure.md#^p15-s03-3) |
| NAT | 주소 변환 | [06번 4.1 DHCP와 NAT](parts/06-networking.md#^p06-s04-1) |
| network address translation | 주소 변환 | [06번 4.1 DHCP와 NAT](parts/06-networking.md#^p06-s04-1) |
| network partition | 네트워크 분할 | [13번 3.1 부분 실패](parts/13-distributed-systems.md#^p13-s03-1) |
| node | 노드 | [15번 4.1 Kubernetes의 구성 요소](parts/15-infrastructure.md#^p15-s04-1) |
| non-functional requirement | 비기능 요구 | [10번 3.2 기능 요구와 비기능 요구](parts/10-software-engineering.md#^p10-s03-2) |
| normalization | 정규화(글자) | [01번 4.3 Unicode와 UTF-8](parts/01-foundations.md#^p01-s04-3) |
| normalization | 정규화(데이터베이스) | [07번 3.3 정규화와 이상 현상](parts/07-databases.md#^p07-s03-3) |
| NP-complete | NP-완전 | [05번 6.3 계산 가능성, P와 NP](parts/05-algorithms.md#^p05-s06-3) |
| null | 널 | [07번 3.4 SQL과 NULL](parts/07-databases.md#^p07-s03-4) |
| OAuth 2.0 | OAuth | [12번 4.3 OAuth와 OIDC](parts/12-security.md#^p12-s04-3) |
| object-oriented | 객체지향 | [09번 01 정의와 등장 배경](parts/09-design.md#^p09-s01) |
| observability | 관측 가능성 | [17번 3.4 로그·메트릭·분산 추적](parts/17-performance.md#^p17-s03-4) |
| OIDC | OpenID Connect | [12번 4.3 OAuth와 OIDC](parts/12-security.md#^p12-s04-3) |
| OOM | 메모리 부족 종료 | [03번 6.3 메모리 부족과 OOM](parts/03-operating-systems.md#^p03-s06-3) |
| OOM kill | 메모리 부족 종료 | [03번 6.3 메모리 부족과 OOM](parts/03-operating-systems.md#^p03-s06-3) |
| OpenID Connect | OpenID Connect | [12번 4.3 OAuth와 OIDC](parts/12-security.md#^p12-s04-3) |
| operating system | 운영체제 | [03번 01 정의와 등장 배경](parts/03-operating-systems.md#^p03-s01) |
| optimistic locking | 낙관적 잠금 | [07번 4.3 조건부 갱신](parts/07-databases.md#^p07-s04-3) |
| OS | 운영체제 | [03번 01 정의와 등장 배경](parts/03-operating-systems.md#^p03-s01) |
| overflow | 오버플로 | [01번 4.1 정수의 범위와 2의 보수](parts/01-foundations.md#^p01-s04-1) |
| p50 | 백분위수 | [17번 3.2 평균과 백분위](parts/17-performance.md#^p17-s03-2) |
| p95 | 백분위 | [01번 6.4 평균·분산·백분위](parts/01-foundations.md#^p01-s06-4) |
| p95 | 백분위수 | [17번 3.2 평균과 백분위](parts/17-performance.md#^p17-s03-2) |
| p99 | 백분위 | [01번 6.4 평균·분산·백분위](parts/01-foundations.md#^p01-s06-4) |
| p99 | 백분위수 | [17번 3.2 평균과 백분위](parts/17-performance.md#^p17-s03-2) |
| page | 페이지 | [03번 4.3 가상 메모리](parts/03-operating-systems.md#^p03-s04-3) |
| page cache | 페이지 캐시 | [03번 4.4 파일 시스템과 페이지 캐시](parts/03-operating-systems.md#^p03-s04-4) |
| page fault | 페이지 폴트 | [03번 5.2 주소 변환과 페이지 폴트](parts/03-operating-systems.md#^p03-s05-2) |
| parallelism | 병렬성 | [11번 3.1 동시성과 병렬성](parts/11-concurrency.md#^p11-s03-1) |
| partial failure | 부분 실패 | [13번 3.1 부분 실패](parts/13-distributed-systems.md#^p13-s03-1) |
| PC | 프로그램 카운터 | [02번 3.2 CPU·레지스터·메모리](parts/02-architecture.md#^p02-s03-2) |
| percentile | 백분위 | [01번 6.4 평균·분산·백분위](parts/01-foundations.md#^p01-s06-4) |
| percentile | 백분위수 | [17번 3.2 평균과 백분위](parts/17-performance.md#^p17-s03-2) |
| pessimistic locking | 비관적 잠금 | [07번 4.3 조건부 갱신](parts/07-databases.md#^p07-s04-3) |
| pipeline | 파이프라인 | [02번 6.1 파이프라인과 해저드](parts/02-architecture.md#^p02-s06-1) |
| PK | 기본 키 | [07번 3.2 키와 무결성 제약](parts/07-databases.md#^p07-s03-2) |
| polymorphism | 다형성 | [09번 3.2 추상화와 다형성](parts/09-design.md#^p09-s03-2) |
| port | 포트 | [06번 3.4 포트와 소켓](parts/06-networking.md#^p06-s03-4) |
| postmortem | 사후 기록 | [17번 6.2 장애 대응과 사후 기록](parts/17-performance.md#^p17-s06-2) |
| primary key | 기본 키 | [07번 3.2 키와 무결성 제약](parts/07-databases.md#^p07-s03-2) |
| priority queue | 우선순위 큐 | [04번 4.3 힙과 우선순위 큐](parts/04-data-structures.md#^p04-s04-3) |
| probe | 프로브 | [15번 4.3 프로브](parts/15-infrastructure.md#^p15-s04-3) |
| process | 프로세스 | [03번 3.2 프로세스와 스레드](parts/03-operating-systems.md#^p03-s03-2) |
| profiling | 프로파일링 | [17번 4.3 프로파일링](parts/17-performance.md#^p17-s04-3) |
| program | 프로그램 | [00번 3.2 프로그램에서 노드까지, 일곱 낱말](parts/00-overview.md#^p00-s03-2) |
| program counter | 프로그램 카운터 | [02번 3.2 CPU·레지스터·메모리](parts/02-architecture.md#^p02-s03-2) |
| proposition | 명제 | [01번 3.3 참과 거짓, 논리 연산](parts/01-foundations.md#^p01-s03-3) |
| proxy | 프록시(객체) | [09번 6.3 옵서버와 프록시](parts/09-design.md#^p09-s06-3) |
| query plan | 실행 계획 | [07번 6.1 실행 계획·선택도·통계](parts/07-databases.md#^p07-s06-1) |
| queue | 큐 | [04번 3.4 스택·큐·덱](parts/04-data-structures.md#^p04-s03-4) |
| QUIC | QUIC | [06번 4.4 UDP와 QUIC](parts/06-networking.md#^p06-s04-4) |
| quorum | 쿼럼 | [13번 4.3 쿼럼·리더·합의](parts/13-distributed-systems.md#^p13-s04-3) |
| race condition | 경쟁 상태 | [03번 4.6 경쟁 상태·동기화·교착](parts/03-operating-systems.md#^p03-s04-6) |
| rate limiting | 유량 제한 | [16번 4.6 큐와 유량 제한](parts/16-system-design.md#^p16-s04-6) |
| read replica | 읽기 복제 | [16번 4.4 읽기 복제](parts/16-system-design.md#^p16-s04-4) |
| recovery point objective | 복구 시점 목표 | [16번 4.7 가용성과 복구 목표](parts/16-system-design.md#^p16-s04-7) |
| recovery time objective | 복구 시간 목표 | [16번 4.7 가용성과 복구 목표](parts/16-system-design.md#^p16-s04-7) |
| recursion | 재귀 | [05번 3.4 재귀](parts/05-algorithms.md#^p05-s03-4) |
| refactoring | 리팩터링 | [10번 6.1 리팩터링과 회귀 방지](parts/10-software-engineering.md#^p10-s06-1) |
| reference | 참조 | [08번 3.4 값과 참조](parts/08-programming-languages.md#^p08-s03-4) |
| register | 레지스터 | [02번 3.2 CPU·레지스터·메모리](parts/02-architecture.md#^p02-s03-2) |
| regression | 회귀 | [10번 6.1 리팩터링과 회귀 방지](parts/10-software-engineering.md#^p10-s06-1) |
| regular language | 정규 언어 | [08번 6.3 정규 언어와 유한 오토마타](parts/08-programming-languages.md#^p08-s06-3) |
| relational model | 관계 모델 | [07번 3.1 관계 모델](parts/07-databases.md#^p07-s03-1) |
| replication | 복제 | [13번 4.2 복제와 일관성 모델](parts/13-distributed-systems.md#^p13-s04-2) |
| request | 요청 | [00번 02 선수 지식](parts/00-overview.md#^p00-s02) |
| request ID | 요청 ID | [00번 4.2 돌멩이 서비스의 고정 데이터와 API 계약](parts/00-overview.md#^p00-s04-2) |
| request, limit | 요청량과 제한 | [15번 4.4 요청량과 제한](parts/15-infrastructure.md#^p15-s04-4) |
| resident set size | 실제 메모리 사용량 | [03번 4.3 가상 메모리](parts/03-operating-systems.md#^p03-s04-3) |
| response | 응답 | [00번 5.2 응답이 사라진 경우](parts/00-overview.md#^p00-s05-2) |
| reverse proxy | 역방향 프록시 | [06번 6.2 프록시와 로드밸런서](parts/06-networking.md#^p06-s06-2) |
| RLS | 행 수준 보안 | [12번 6.5 쿼리·캐시·이벤트·로그의 지역 경계](parts/12-security.md#^p12-s06-5) |
| rolling update | 점진 배포 | [15번 5.3 점진 배포와 종료](parts/15-infrastructure.md#^p15-s05-3) |
| round-trip time | 왕복 시간 | [06번 5.1 신규 연결로 보낸 요청 한 건](parts/06-networking.md#^p06-s05-1) |
| routing | 라우팅 | [06번 3.3 IP·CIDR·라우팅](parts/06-networking.md#^p06-s03-3) |
| row-level security | 행 수준 보안 | [12번 6.5 쿼리·캐시·이벤트·로그의 지역 경계](parts/12-security.md#^p12-s06-5) |
| RPO | 복구 시점 목표 | [16번 4.7 가용성과 복구 목표](parts/16-system-design.md#^p16-s04-7) |
| RSS | 실제 메모리 사용량 | [03번 4.3 가상 메모리](parts/03-operating-systems.md#^p03-s04-3) |
| RTO | 복구 시간 목표 | [16번 4.7 가용성과 복구 목표](parts/16-system-design.md#^p16-s04-7) |
| RTT | 왕복 시간 | [06번 5.1 신규 연결로 보낸 요청 한 건](parts/06-networking.md#^p06-s05-1) |
| runtime | 런타임 | [00번 3.1 여섯 개의 층](parts/00-overview.md#^p00-s03-1) |
| saga | 사가 | [13번 4.7 Saga·보상·분산 트랜잭션](parts/13-distributed-systems.md#^p13-s04-7) |
| salt | 소금 | [12번 3.4 비밀번호 저장](parts/12-security.md#^p12-s03-4) |
| saturation | 포화도 | [17번 3.1 처리량·지연·대기열·포화도](parts/17-performance.md#^p17-s03-1) |
| scale up, scale out | 수직 확장과 수평 확장 | [16번 3.3 병목과 확장](parts/16-system-design.md#^p16-s03-3) |
| scheduler | 스케줄러 | [03번 4.1 실행 상태와 스케줄링](parts/03-operating-systems.md#^p03-s04-1) |
| secondary storage | 보조기억장치 | [02번 6.4 보조기억장치](parts/02-architecture.md#^p02-s06-4) |
| selectivity | 선택도 | [07번 6.1 실행 계획·선택도·통계](parts/07-databases.md#^p07-s06-1) |
| semaphore | 세마포어 | [11번 3.3 뮤텍스·세마포어·모니터](parts/11-concurrency.md#^p11-s03-3) |
| serialization | 직렬화 | [01번 4.4 직렬화와 엔디언](parts/01-foundations.md#^p01-s04-4) |
| server | 서버 | [00번 3.2 프로그램에서 노드까지, 일곱 낱말](parts/00-overview.md#^p00-s03-2) |
| Server-Sent Events | 서버가 보내는 이벤트 | [06번 7.1 폴링·SSE·WebSocket](parts/06-networking.md#^p06-s07-1) |
| Service | 서비스 (Kubernetes) | [15번 4.2 Deployment·Service·외부 진입점](parts/15-infrastructure.md#^p15-s04-2) |
| service level indicator | 서비스 수준 지표 | [17번 3.3 SLI와 SLO](parts/17-performance.md#^p17-s03-3) |
| service level objective | 서비스 수준 목표 | [17번 3.3 SLI와 SLO](parts/17-performance.md#^p17-s03-3) |
| session | 세션 | [12번 4.1 세션과 쿠키](parts/12-security.md#^p12-s04-1) |
| sharding | 샤딩 | [16번 4.5 파티셔닝과 샤딩](parts/16-system-design.md#^p16-s04-5) |
| SLI | 서비스 수준 지표 | [17번 3.3 SLI와 SLO](parts/17-performance.md#^p17-s03-3) |
| SLO | 서비스 수준 목표 | [17번 3.3 SLI와 SLO](parts/17-performance.md#^p17-s03-3) |
| socket | 소켓 | [06번 3.4 포트와 소켓](parts/06-networking.md#^p06-s03-4) |
| software engineering | 소프트웨어 공학 | [10번 01 정의와 등장 배경](parts/10-software-engineering.md#^p10-s01) |
| SOLID | SOLID | [09번 4.1 SOLID](parts/09-design.md#^p09-s04-1) |
| source of truth | 원본 | [00번 4.1 상태와 소유자](parts/00-overview.md#^p00-s04-1) |
| span | 스팬 | [17번 3.4 로그·메트릭·분산 추적](parts/17-performance.md#^p17-s03-4) |
| spatial index | 공간 인덱스 | [04번 6.2 공간 인덱스](parts/04-data-structures.md#^p04-s06-2) |
| SQL injection | SQL 인젝션 | [12번 5.3 파라미터 바인딩](parts/12-security.md#^p12-s05-3) |
| SSE | 서버가 보내는 이벤트 | [06번 7.1 폴링·SSE·WebSocket](parts/06-networking.md#^p06-s07-1) |
| stable sort | 안정 정렬 | [05번 4.1 정렬](parts/05-algorithms.md#^p05-s04-1) |
| stack | 스택 | [04번 3.4 스택·큐·덱](parts/04-data-structures.md#^p04-s03-4) |
| stack frame | 스택 프레임 | [08번 4.1 함수 호출과 예외](parts/08-programming-languages.md#^p08-s04-1) |
| starvation | 기아 | [11번 4.4 교착·기아·라이브락](parts/11-concurrency.md#^p11-s04-4) |
| state | 상태 | [00번 4.1 상태와 소유자](parts/00-overview.md#^p00-s04-1) |
| static typing | 정적 타입 | [08번 3.3 타입과 바인딩](parts/08-programming-languages.md#^p08-s03-3) |
| stop-the-world | 세계 멈춤 | [08번 6.2 GC와 일시 정지](parts/08-programming-languages.md#^p08-s06-2) |
| STW | 세계 멈춤 | [08번 6.2 GC와 일시 정지](parts/08-programming-languages.md#^p08-s06-2) |
| synchronization | 동기화 | [03번 4.6 경쟁 상태·동기화·교착](parts/03-operating-systems.md#^p03-s04-6) |
| system call | 시스템 콜 | [03번 3.1 커널과 시스템 콜](parts/03-operating-systems.md#^p03-s03-1) |
| TCP | 전송 제어 프로토콜 | [06번 4.3 TCP 연결 상태](parts/06-networking.md#^p06-s04-3) |
| tenant | 테넌트 | [00번 4.2 돌멩이 서비스의 고정 데이터와 API 계약](parts/00-overview.md#^p00-s04-2) |
| test double | 테스트 대역 | [10번 4.2 테스트 대역](parts/10-software-engineering.md#^p10-s04-2) |
| thread | 스레드 | [03번 3.2 프로세스와 스레드](parts/03-operating-systems.md#^p03-s03-2) |
| thread pool | 스레드 풀 | [11번 6.1 스레드 풀](parts/11-concurrency.md#^p11-s06-1) |
| throttling | 스로틀링 | [03번 6.2 CPU 한도와 스로틀링](parts/03-operating-systems.md#^p03-s06-2) |
| time complexity | 시간 복잡도 | [05번 3.2 점근 표기](parts/05-algorithms.md#^p05-s03-2) |
| time to live | 유효 시간 | [06번 4.2 DNS](parts/06-networking.md#^p06-s04-2) |
| time to live | 캐시 유효 시간 | [16번 4.3 무효화·TTL·동시 만료](parts/16-system-design.md#^p16-s04-3) |
| timeout | 타임아웃 | [00번 5.3 타임아웃 뒤에 가능한 세 가지](parts/00-overview.md#^p00-s05-3) |
| TLB | 변환 색인 버퍼 | [03번 5.2 주소 변환과 페이지 폴트](parts/03-operating-systems.md#^p03-s05-2) |
| TLS | 전송 계층 보안 | [06번 4.5 TLS](parts/06-networking.md#^p06-s04-5) |
| token | 토큰(언어) | [08번 3.2 어휘 분석·구문 분석·AST](parts/08-programming-languages.md#^p08-s03-2) |
| token bucket | 토큰 버킷 | [16번 4.6 큐와 유량 제한](parts/16-system-design.md#^p16-s04-6) |
| topological sort | 위상 정렬 | [05번 4.4 BFS·DFS·위상 정렬](parts/05-algorithms.md#^p05-s04-4) |
| trade-off | 트레이드오프 | [00번 07 대안과 트레이드오프](parts/00-overview.md#^p00-s07) |
| transaction | 트랜잭션 | [07번 4.1 트랜잭션과 ACID](parts/07-databases.md#^p07-s04-1) |
| transaction ID | 트랜잭션 번호 | [18번 5.1 요청 한 건의 전체 추적](parts/18-integration.md#^p18-s05-1) |
| transactional outbox | 트랜잭셔널 아웃박스 | [13번 4.6 아웃박스와 소비자 중복 제거](parts/13-distributed-systems.md#^p13-s04-6) |
| translation lookaside buffer | 변환 색인 버퍼 | [03번 5.2 주소 변환과 페이지 폴트](parts/03-operating-systems.md#^p03-s05-2) |
| Transmission Control Protocol | 전송 제어 프로토콜 | [06번 4.3 TCP 연결 상태](parts/06-networking.md#^p06-s04-3) |
| Transport Layer Security | 전송 계층 보안 | [06번 4.5 TLS](parts/06-networking.md#^p06-s04-5) |
| trie | 트라이 | [04번 4.4 트라이](parts/04-data-structures.md#^p04-s04-4) |
| trust boundary | 신뢰 경계 | [12번 3.1 기밀성·무결성·가용성과 신뢰 경계](parts/12-security.md#^p12-s03-1) |
| truth table | 진리표 | [01번 5.4 승인 조건의 논리식과 진리표](parts/01-foundations.md#^p01-s05-4) |
| TTL | 유효 시간 | [06번 4.2 DNS](parts/06-networking.md#^p06-s04-2) |
| TTL | 캐시 유효 시간 | [16번 4.3 무효화·TTL·동시 만료](parts/16-system-design.md#^p16-s04-3) |
| two's complement | 2의 보수 | [01번 4.1 정수의 범위와 2의 보수](parts/01-foundations.md#^p01-s04-1) |
| two-phase commit | 2단계 커밋 | [13번 4.7 Saga·보상·분산 트랜잭션](parts/13-distributed-systems.md#^p13-s04-7) |
| UDP | 사용자 데이터그램 프로토콜 | [06번 4.4 UDP와 QUIC](parts/06-networking.md#^p06-s04-4) |
| Unicode | Unicode | [01번 4.3 Unicode와 UTF-8](parts/01-foundations.md#^p01-s04-3) |
| union-find | 유니온 파인드 | [04번 4.6 유니온 파인드](parts/04-data-structures.md#^p04-s04-6) |
| unit test | 단위 테스트 | [10번 4.1 테스트 계층](parts/10-software-engineering.md#^p10-s04-1) |
| User Datagram Protocol | 사용자 데이터그램 프로토콜 | [06번 4.4 UDP와 QUIC](parts/06-networking.md#^p06-s04-4) |
| UTC | 협정 세계시 | [01번 4.5 시각, 시간대, 시간의 길이](parts/01-foundations.md#^p01-s04-5) |
| UTF-8 | UTF-8 | [01번 4.3 Unicode와 UTF-8](parts/01-foundations.md#^p01-s04-3) |
| variance | 분산 | [01번 6.4 평균·분산·백분위](parts/01-foundations.md#^p01-s06-4) |
| virtual machine | 가상 머신 | [15번 3.1 물리 서버·VM·클라우드 인스턴스](parts/15-infrastructure.md#^p15-s03-1) |
| virtual memory | 가상 메모리 | [03번 4.3 가상 메모리](parts/03-operating-systems.md#^p03-s04-3) |
| virtual private cloud | 가상 네트워크 | [15번 3.4 가상 네트워크·서브넷·라우팅](parts/15-infrastructure.md#^p15-s03-4) |
| virtual thread | 가상 스레드 | [11번 6.2 가상 스레드](parts/11-concurrency.md#^p11-s06-2) |
| visibility | 가시성 | [11번 3.2 원자성·가시성·순서](parts/11-concurrency.md#^p11-s03-2) |
| VM | 가상 머신 | [15번 3.1 물리 서버·VM·클라우드 인스턴스](parts/15-infrastructure.md#^p15-s03-1) |
| VPC | 가상 네트워크 | [15번 3.4 가상 네트워크·서브넷·라우팅](parts/15-infrastructure.md#^p15-s03-4) |
| WAL | 미리 쓰기 로그 | [07번 5.4 로그와 복구](parts/07-databases.md#^p07-s05-4) |
| write skew | 쓰기 왜곡 | [07번 6.3 쓰기 왜곡과 직렬화](parts/07-databases.md#^p07-s06-3) |
| write-ahead logging | 미리 쓰기 로그 | [07번 5.4 로그와 복구](parts/07-databases.md#^p07-s05-4) |
| xid | 트랜잭션 번호 | [18번 5.1 요청 한 건의 전체 추적](parts/18-integration.md#^p18-s05-1) |
| XSS | 교차 사이트 스크립팅 | [12번 6.1 출력 인코딩과 XSS](parts/12-security.md#^p12-s06-1) |
