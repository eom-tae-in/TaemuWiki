---
title: 16. 대규모 시스템 설계
part: "16"
tags: [cs]
aliases: [대규모 시스템 설계, 시스템 디자인, 캐시, 로컬 캐시, 공유 캐시, Redis, CDN, 로드밸런싱, TTL, 캐시 무효화, 캐시 스탬피드, 읽기 복제, 파티셔닝, 샤딩, 유량 제한, 토큰 버킷, RTO, RPO, 가용성, 용량 추정]
checked: 2026-12-23
env: JDK 25, PostgreSQL 18, Redis 8
---

# 16 · 대규모 시스템 설계: 지도 조회는 급증해도 대여 승인 정확성을 어떻게 유지할까요?

**보여 주는 길과 정하는 길을 나눠요. 지도는 캐시에서 빨리 답하고, 승인은 캐시를 보지 않고 원본에서 정해요.**

![지도 조회는 캐시에서 답해 몇 초 낡을 수 있고, 대여 승인은 캐시를 보지 않고 원본 DB의 조건부 갱신으로 정해 201이나 409를 답하는 두 갈래 길](assets/cs16_보여_주는_길과_정하는_길.svg)

- 낡은 지도는 불편이고, 두 번 승인은 사고예요.
- 승인은 원본의 조건부 갱신으로 정해요. 지도가 낡아도 틀리지 않아요.
- 두 길의 DB 연결도 나눠야 지도의 몰림이 승인을 멈추지 못해요.

**읽고 나면 할 수 있는 것**

- 기능 목표와 품질 목표를 나눠 적고, 숫자로 말할 수 있어요.
- 사용자 수에서 초당 요청과 저장량을 어림하고, 가장 먼저 터질 곳을 짚을 수 있어요.
- 캐시 없음, 로컬 캐시, 공유 캐시의 차이를 측정값으로 설명할 수 있어요.
- 갱신 알림이 사라졌을 때 무엇이 언제까지 낡는지 계산하고 막을 수 있어요.
- 인프라를 하나 더할 때마다 **넣을 조건과 뺄 조건**을 함께 적을 수 있어요.

**이동** [← 15 인프라 및 클라우드](15-infrastructure.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [17 성능 최적화 및 장애 대응 →](17-performance.md)

## 이 파트의 목차

> [!note]- 펼치면 항목과 소절로 바로 갈 수 있어요
> - [01 정의와 등장 배경: 백 배가 되면 무엇이 먼저 터질까요?](#^p16-s01)
> - [02 선수 지식](#^p16-s02)
> - [03 기초 개념: 무엇을 먼저 알아야 설계할 수 있을까요?](#^p16-s03)
>   - [3.1 구조를 가르는 것은 얼마나 잘 해야 하는가예요](#^p16-s03-1) · 기능 목표와 품질 목표
>   - [3.2 어림할 때는 자릿수만 맞으면 돼요](#^p16-s03-2) · 트래픽과 저장량 추정
>   - [3.3 병목은 지도 조회가 쓰는 DB예요](#^p16-s03-3) · 병목과 확장
> - [04 핵심 개념: 큰 시스템의 부품은 저마다 무엇을 덜어 줄까요?](#^p16-s04)
>   - [4.1 로드밸런서는 나누고, CDN은 가까이에서 답해요](#^p16-s04-1) · 로드밸런싱과 CDN
>   - [4.2 로컬 캐시는 앱마다, 공유 캐시는 한 번만 채워요 (완료 과제)](#^p16-s04-2) · 로컬 캐시와 공유 캐시
>   - [4.3 알림으로 지우더라도 TTL은 함께 둬요](#^p16-s04-3) · 무효화·TTL·동시 만료
>   - [4.4 읽기 복제본은 아무 SQL이나 답하지만 늦을 수 있어요](#^p16-s04-4)
>   - [4.5 샤딩은 쓰기를 나누는 대신 트랜잭션을 잃어요](#^p16-s04-5) · 파티셔닝과 샤딩
>   - [4.6 큐는 미루고, 유량 제한은 거절해요](#^p16-s04-6) · 큐와 유량 제한
>   - [4.7 RPO가 복제와 백업의 방식을 정해요](#^p16-s04-7) · 가용성과 복구 목표
> - [05 내부 동작 원리: 지도가 몰려도 승인이 멈추지 않으려면?](#^p16-s05)
>   - [5.1 연결을 나누면 지도의 몰림이 승인에 번지지 않아요](#^p16-s05-1) · 조회 경로와 승인 경로
>   - [5.2 알림을 놓친 앱은 TTL이 없으면 계속 틀려요 (완료 과제)](#^p16-s05-2) · 갱신 이벤트가 사라졌을 때
> - [06 심화 개념: 조각을 늘리면 뜨거운 곳이 식을까요?](#^p16-s06)
>   - [6.1 합계는 나눠 적을 수 있지만 B17은 못 나눠요](#^p16-s06-1) · 지역 쏠림과 핫 키
>   - [6.2 몰릴 때 포기할 순서를 미리 정해요](#^p16-s06-2) · 몰릴 때 무엇부터 포기할까
>   - [6.3 캐시에 기대어 자란 시스템은 캐시가 비면 쓰러져요](#^p16-s06-3) · 캐시가 없으면 못 사는 시스템
> - [07 대안과 트레이드오프: 넣을 조건과 뺄 조건 (완료 과제)](#^p16-s07)
> - [08 코드와 실습](#^p16-s08)
> - [09 실무 적용](#^p16-s09)
> - [10 장애와 해결: Redis를 재시작했더니 대여가 멈췄어요](#^p16-s10)
> - [11 다른 CS 분야와의 연결](#^p16-s11)
> - [12 흔한 오해](#^p16-s12)
> - [13 면접과 꼬리 질문](#^p16-s13)
> - [14 복습 문제와 해설](#^p16-s14)
> - [15 핵심 요약과 근거](#^p16-s15)

<a id="^p16-s01"></a>

## 01 정의와 등장 배경: 백 배가 되면 무엇이 먼저 터질까요? ^p16-s01

### 지도가 몰렸는데 대여가 멈췄어요

![지도 조회가 20배, 대여가 2배로 늘었고 둘이 같은 DB 연결을 나눠 써서 대여가 멈춘 그림](assets/cs16_늘어난_것과_멈춘_것.svg)

봄 축제 토요일, 앱을 켠 사람이 평소의 열 배예요. 자전거는 그대로라서 사람들은 지도를 띄워 놓고 빈 자전거를 기다려요. 지도는 5초마다 새로 고쳐요. 잠시 뒤 **대여가 안 된다**는 전화가 쏟아져요. 지도와 대여가 같은 서버와 같은 DB 연결을 나눠 쓰고 있었기 때문이에요.

### 설계는 다음에 터질 곳을 숫자로 찾는 일이에요

![목표를 숫자로 적고 양을 어림해 병목을 찾고 가장 싼 변화를 넣은 뒤 측정하고, 다시 병목 찾기로 돌아가는 순서](assets/cs16_설계의_순서.svg)

**대규모 시스템 설계(system design)는** 큰 회사의 그림을 베끼는 일이 아니에요. **지금의 숫자에서 다음에 터질 곳을 찾고, 가장 싼 방법으로 막고, 그 대가를 적는 일**이에요.

**한 번에 하나씩 고쳐요.** 한꺼번에 캐시, 복제, 샤딩, 큐를 다 그리는 설계는 무엇을 해결했는지 말할 수 없어요.

> [!important]
> 이 파트의 숫자 가운데 "돌멩이 서비스의 규모"는 **이 교재의 가정**이에요. 중요한 것은 값이 아니라 **값에서 결론까지 가는 길**이에요. 실제 일에서는 첫 칸에 내 서비스의 숫자를 넣으세요.

<a id="^p16-s02"></a>

## 02 선수 지식 ^p16-s02

| 필요한 것 | 짧은 복습 | 돌아갈 곳 |
|---|---|---|
| 조건부 갱신 | `UPDATE … WHERE status = 'AVAILABLE'`이 한 명만 이기게 해요 | [07번 6.2 락과 데드락](07-databases.md#^p07-s06-2) |
| HTTP 캐시 | 응답에 "몇 초 동안 다시 묻지 마세요"를 적어 보내요 | [06번 6.3 HTTP 캐시](06-networking.md#^p06-s06-3) |
| 복제와 최신성 | 복제본은 조금 늦을 수 있어요 | [13번 4.2 복제와 일관성 모델](13-distributed-systems.md#^p13-s04-2) |
| 이벤트와 아웃박스 | 바뀐 사실을 잃지 않고 알리는 방법 | [13번 4.6 아웃박스와 소비자 중복 제거](13-distributed-systems.md#^p13-s04-6) |
| 연결 예산 | Pod 수 × 풀 상한이 DB의 몫 안이어야 해요 | [15번 6.1 연결 예산 나누기](15-infrastructure.md#^p15-s06-1) |

**진단 질문**

- 캐시에 "빌릴 수 있음"이라고 있는데 원본은 `HELD`라면 승인은 어떻게 되어야 하나요?
- 초당 1,000건이 5ms씩 걸리면 동시에 몇 건이 돌고 있나요?
- 복제본에서 읽으면 안 되는 것은 무엇인가요?

> [!success]- 풀이
> - 승인은 `409`여야 해요. 원본이 `HELD`니까요.
> - 동시에 도는 것은 `1,000 × 0.005 = 5건`이에요.
> - 읽은 값으로 바로 쓰기를 결정한다면 복제본에서 읽으면 안 돼요.

<a id="^p16-s03"></a>

## 03 기초 개념: 무엇을 먼저 알아야 설계할 수 있을까요? ^p16-s03

**기능마다 무엇이 틀리면 안 되는지, 그리고 초당 몇 건인지를 먼저 알아야 해요.**

![초당 지도 조회 1,000건과 승인 11건을 견준 막대그래프](assets/cs16_지도와_승인의_양.svg)

- 같은 조회라도 약속이 다르면 구조가 달라져요.
- 승인은 양이 아니라 정확성이 어려워요.
- 병목이 아닌 곳을 넓히면 아무것도 빨라지지 않아요.

<a id="^p16-s03-1"></a>

### 3.1 구조를 가르는 것은 얼마나 잘 해야 하는가예요 ^p16-s03-1

![3초 전 값으로 지도를 보여 주면 한 번 헛걸음할 뿐이지만, 3초 전 값으로 승인을 정하면 한 자전거를 두 사람에게 주는 비교](assets/cs16_낡은_값의_결과.svg)

"지도를 보여 준다"처럼 무엇을 하는가가 **기능 목표**이고, "3초 안에 바뀐 것이 보인다"처럼 얼마나 잘 하는가가 **품질 목표**예요. 설계를 가르는 것은 대부분 품질 목표예요.

**돌멩이 서비스의 품질 목표 (이 교재의 가정)**

| | 지도 조회 | 대여 승인 |
|---|---|---|
| 하는 일 | 구역의 빌릴 수 있는 자전거를 보여 줘요 | 한 대를 한 사람에게 확보해 줘요 |
| **최신성** | 최대 3초까지 낡아도 돼요 | **원본 기준.** 낡은 값으로 정하면 안 돼요 |
| **정확성** | 숫자가 한둘 틀려도 돼요 | 진행 중인 승인은 자전거마다 많아야 하나 |
| 지연(p99) | 200ms | 500ms |
| 가용성(한 달) | 99.5%. 안 되면 마지막 지도를 보여 줘요 | 99.9% |
| 몰리면 | 새로 고침 간격을 늘려요 | 줄이지 않아요 |

실제로는 업무를 아는 사람과 정해요. "지도가 얼마나 낡아도 되나요?"라고 물으면 대개 "실시간이요"라는 답이 와요. 그럴 때는 대가를 넣어서 물어요. **"3초 낡은 지도 때문에 한 번 헛걸음하는 사람이 백 명 중 한 명이라면, 그것을 없애는 데 서버 비용을 세 배 쓸까요?"**

<a id="^p16-s03-2"></a>

### 3.2 어림할 때는 자릿수만 맞으면 돼요 ^p16-s03-2

![하루 대여 20만 건의 20%인 4만 건이 가장 바쁜 한 시간에 몰리고, 3,600초로 나누면 초당 약 11건이 되는 계산](assets/cs16_하루에서_초당으로.svg)

초당 10건인지 1만 건인지에 따라 설계가 달라져요.

**이 교재의 가정**

- 하루에 쓰는 사람은 10만 명, 하루 대여는 20만 건이에요. 가장 바쁜 한 시간에 하루의 20%가 몰려요.
- 대여는 평균 20분이에요. 달리는 자전거는 10초마다 위치를 보내요.
- 바쁜 때 지도를 켜 둔 사람은 5,000명이고, 5초마다 새로 고쳐요.

| 무엇 | 계산 | 결과 |
|---|---|---|
| 승인 | `200,000 × 0.2 ÷ 3,600` | 초당 약 11건 |
| 지도 | `5,000 ÷ 5` | 초당 1,000건 |
| 달리는 자전거 | `11.1 × 1,200초` | 약 13,300대 |
| 위치 기록 | `13,300 ÷ 10` | 초당 약 1,330건 |
| 승인 저장 | `200,000 × 500바이트` | 하루 100MB, 한 해 36.5GB |
| 위치 저장 | `200,000 × 120번 × 100바이트` | 하루 2.4GB, **한 해 876GB** |

달리는 자전거 수는 **들어오는 속도 × 머무는 시간**이에요. 이 식은 [17번 4.1 리틀의 법칙](17-performance.md#^p17-s04-1)에서 이름과 함께 다시 만나요.

![한 해 저장량이 위치 기록 876GB, 승인 36.5GB이고 위치 기록을 30일만 두면 72GB인 막대그래프](assets/cs16_저장량.svg)

**숫자가 나오면 할 일이 달라져요.**

- **승인을 위해 샤딩을 할 이유가 없어요.** 초당 11건은 DB 한 대에 가벼워요.
- **캐시가 필요하다면 지도예요.** 승인의 약 90배니까요.
- **저장량은 "위치를 얼마나 오래 둘까"로 줄여요.** 승인 표를 최적화해서는 줄지 않아요. 사는 곳이 드러나는 정보라 오래 안 두는 편이 안전하기도 해요([12번 6.4 개인정보 최소화와 로그 마스킹](12-security.md#^p12-s06-4)).

> [!tip]
> 하루는 약 10만 초(86,400초)예요. 하루 100만 건이면 평균 초당 12건쯤이고, 바쁜 때는 그 몇 배로 잡아요.

<a id="^p16-s03-3"></a>

### 3.3 병목은 지도 조회가 쓰는 DB예요 ^p16-s03-3

![평균으로 바쁜 DB 연결 수. 승인 0.11개, 평소 지도 5개, 축제날 지도 100개이고 PostgreSQL 기본 한도가 100개인 막대그래프](assets/cs16_늘_일하는_연결.svg)

**병목(bottleneck)은** 전체의 속도를 정하는 가장 좁은 곳이에요. [15번 6.2 천장은 옮겨 다녀요](15-infrastructure.md#^p15-s06-2)에서 Pod를 늘렸는데 처리량이 줄던 것이 병목이 아닌 곳을 넓힌 예예요.

**계산: 초당 건수 × 한 번에 쥐는 시간** (지도 쿼리 5ms, 승인 10ms로 가정)

```text
지도:  1,000건/초 × 0.005초 = 평균 5개의 연결이 늘 일해요
승인:     11건/초 × 0.010초 = 평균 0.11개
축제날 지도가 20배:  20,000 × 0.005 = 100개   ← PostgreSQL 기본 한도를 혼자 다 써요
```

**넓히는 방법은 싼 것부터 봐요.**

| 순서 | 방법 | 여기서는 |
|---|---|---|
| 1 | 일을 줄여요 | 화면이 꺼지면 새로 고침을 멈춰요. 안 바뀌었으면 `304` |
| 2 | 쿼리를 싸게 해요 | 구역별 집계를 인덱스로 |
| 3 | **수직 확장**: 더 큰 서버 | 코드가 그대로예요. 끝이 있어요 |
| 4 | **캐시**: 같은 답을 다시 써요 | 많은 사람이 같은 구역을 봐요. 잘 맞아요 |
| 5 | **수평 확장**: 더 여러 대 | 앱은 쉬워요. DB는 읽기 복제까지가 쉽고 쓰기는 어려워요 |

<a id="^p16-s04"></a>

## 04 핵심 개념: 큰 시스템의 부품은 저마다 무엇을 덜어 줄까요? ^p16-s04

**앞의 층은 원본에 오는 일을 덜고, 정하는 일은 끝까지 원본에 남아요.**

![사용자의 요청이 CDN, 로드밸런서와 유량 제한, 앱의 로컬 캐시, 공유 캐시를 거쳐 원본 DB로 가고, 원본은 읽기 복제본과 조각으로 나뉘는 지도](assets/cs16_원본_앞의_층들.svg)

- 캐시의 성적표에는 적중률과 낡음을 함께 적어요.
- 알림은 빠르게 맞추고, TTL은 낡음의 끝을 정해요.
- 샤딩은 쓰기가 한 대를 넘을 때 하는 마지막 선택이에요.

<a id="^p16-s04-1"></a>

### 4.1 로드밸런서는 나누고, CDN은 가까이에서 답해요 ^p16-s04-1

![앱의 그림과 스크립트는 사용자 가까이의 CDN이 답하고, 나머지 요청은 로드밸런서가 앱 세 대에 나누는 그림](assets/cs16_가까이에서_답하기.svg)

**로드밸런서(load balancer)는** 요청을 여러 서버에 나눠요. 서버를 고르는 방법마다 약한 곳이 있어요.

| 방법 | 고르는 법 | 잘 안 맞을 때 |
|---|---|---|
| 돌아가며 | 1번, 2번, 3번 | 요청마다 드는 시간이 크게 다를 때 |
| 가장 한가한 곳 | 지금 처리 중인 것이 적은 서버 | 막 켜진 서버로 한꺼번에 몰릴 때 |
| 해시 | 사용자나 구역으로 늘 같은 서버 | 인기 있는 하나가 한 서버에 몰릴 때 |

**CDN(content delivery network)은** 사용자 가까이에 둔 캐시예요. 앱의 그림, 스크립트, 지도 배경 그림처럼 **모두에게 같은 것**에 잘 맞아요. 우리 서버의 일도 줄어요.

**자전거 대수도 CDN에 둘 수 있어요.** 구역 응답에 로그인한 사람의 정보가 없을 때만요. `Cache-Control: s-maxage=2, stale-while-revalidate=3`처럼 "2초까지는 그대로 쓰고, 그 뒤 3초는 옛것을 주면서 뒤에서 새로 받아 오라"고 적어요([RFC 5861](https://www.rfc-editor.org/rfc/rfc5861.html)). 지원하는지는 CDN마다 확인해야 해요.

**개인 정보가 섞인 응답을 공용 캐시에 두면 남의 화면이 보여요.** 그래서 "내 대여" 응답에는 `private`이나 `no-store`를 써요.

![CDN 5초와 앱 캐시 1초를 겹치면 가장 낡은 응답이 6초 전 것이라 3초 약속을 넘는 막대](assets/cs16_시간은_더해져요.svg)

**가장 심한 낡음은 캐시 층의 시간을 모두 더한 값이에요.** 층을 더할 때마다 다시 계산해요.

<a id="^p16-s04-2"></a>

### 4.2 로컬 캐시는 앱마다, 공유 캐시는 한 번만 채워요 (완료 과제) ^p16-s04-2

![앱마다 자기 메모리에 캐시를 두는 로컬 캐시와, 앱들이 Redis 하나를 함께 쓰는 공유 캐시의 비교](assets/cs16_로컬과_공유의_자리.svg)

**캐시(cache)는** 한 번 구한 답을 가까이에 두고 다시 쓰는 거예요. **로컬 캐시는** 앱의 메모리 안에, **공유 캐시는** Redis처럼 따로 띄운 서버에 둬요. 하나만 쓸 수도, 둘을 겹쳐 쓸 수도 있어요.

> [!quote]- 코드 전체: 캐시 없음, 로컬 캐시, 공유 캐시
> ```java title="labs/16/Caches.java#paths"
> interface Reader { String read(int app, int area) throws Exception; }
>
> static Reader none(Kit.Pool<Connection> db) {
>     return (app, area) -> { dbReads.incrementAndGet(); return db.use(c -> Kit.readArea(c, area)); };
> }
> static Reader local(Kit.Pool<Connection> db) {
>     List<Map<Integer, Entry>> memory = new ArrayList<>(); for (int i = 0; i < APPS; i++) memory.add(new ConcurrentHashMap<>());   // 앱마다 따로
>     return (app, area) -> {
>         Entry e = memory.get(app).get(area); long now = System.currentTimeMillis();
>         if (e != null && now < e.until) return e.cell;
>         String cell = none(db).read(app, area); memory.get(app).put(area, new Entry(cell, now + TTL_MS)); return cell;
>     };
> }
> static Reader shared(Kit.Pool<Connection> db, Kit.Pool<Kit.Redis> redis) {
>     return (app, area) -> {
>         String key = "map:A:" + area, hit = (String) redis.use(r -> r.call("GET", key));
>         if (hit != null) return hit;
>         String cell = none(db).read(app, area); redis.use(r -> r.call("SET", key, cell, "PX", "" + TTL_MS)); return cell;
>     };
> }
> ```

![조회 12,000번에서 캐시가 없으면 DB 조회 12,000번에 낡은 응답 0%, 로컬 캐시는 499번에 55.4%, 공유 캐시는 173번에 56.7%](assets/cs16_세_길의_결과.svg)

앱 4개, 구역 40개에 **같은 순서의 조회**를 보냈어요. 인기 있는 구역 하나가 23%를 차지하게 쏠림을 넣었고, 그동안 자전거의 상태는 1초에 50번쯤 바뀌어요. TTL은 1초예요.

> [!quote]- 실제 출력 전체: 같은 조회 12,000번을 세 방법으로
> ```text title="labs/16/Caches.out"
> 조회 12,000번, 앱 4개, 구역 40개. 가장 인기 있는 구역이 23%를 차지해요. TTL 1초
> (예열)         초당  4,092건  DB 조회 12,000번 (100.0%)  중앙값  0.95ms  p99   4.30ms  낡은 응답  0.0%, 가장 낡은 것    0ms
> 캐시 없음        초당  4,230건  DB 조회 12,000번 (100.0%)  중앙값  0.84ms  p99   3.99ms  낡은 응답  0.0%, 가장 낡은 것    0ms
> 로컬 캐시        초당  4,654건  DB 조회    499번 (  4.2%)  중앙값  0.00ms  p99   0.97ms  낡은 응답 55.4%, 가장 낡은 것  991ms
> 공유 캐시        초당  4,416건  DB 조회    173번 (  1.4%)  중앙값  0.47ms  p99   2.09ms  낡은 응답 56.7%, 가장 낡은 것  989ms
> ```

| | 캐시 없음 | 로컬 캐시 | 공유 캐시 |
|---|---|---|---|
| 지연 중앙값 | 0.84ms (DB까지 왕복) | 0.00ms (메모리 읽기) | 0.47ms (Redis까지 왕복) |
| 가장 낡은 답 | 없음 | 0.99초 | 0.99초 |
| 앱이 늘면 | DB가 더 바빠요 | DB 조회도 **앱 수만큼** 늘어요 | 그대로예요 |
| 새 앱이 켜지면 | 상관없음 | 빈 캐시로 시작해요 | 채워진 것을 써요 |
| 앱끼리 | 같은 답 | **앱마다 다른 답**일 수 있어요 | 같은 답 |
| 고장 나면 | - | 그 앱만 | 모든 앱이 한꺼번에 DB로 가요 |

- **로컬 캐시의 DB 조회가 세 배쯤인 것은 앱 4개가 저마다 채우기 때문이에요.** 앱이 40개면 차이가 더 벌어져요.
- **적중률만 보면 낡음을 놓쳐요.** 인기 있는 구역은 1초 안에도 여러 번 바뀌어요. 그래도 가장 낡은 것이 1초를 안 넘어서 "3초까지" 약속은 지켰어요.
- **가장 크게 준 것은 사용자의 지연이 아니라 DB의 일이에요.** 공유 캐시의 중앙값은 0.8ms에서 0.5ms가 됐을 뿐이에요. 캐시를 넣는 이유가 "빠르게"인지 "DB를 아끼려고"인지에 따라 필요한 것이 달라요.

<a id="^p16-s04-3"></a>

### 4.3 알림으로 지우더라도 TTL은 함께 둬요 ^p16-s04-3

![읽는 쪽이 DB에서 2대를 읽은 뒤, 쓰는 쪽이 승인을 커밋하고 캐시를 지웠지만, 읽는 쪽이 늦게 옛 값 2대를 캐시에 넣는 순서](assets/cs16_지웠는데_남은_옛_값.svg)

원본이 바뀌면 캐시의 답은 틀린 것이 돼요. 다루는 방법은 둘이에요.

- **TTL(time to live)**: 정한 시간이 지나면 버려요. 단순하고, **낡음의 최댓값**을 약속해 줘요.
- **무효화(invalidation)**: 바뀌었을 때 지우라고 알려요. 빠르지만, **알림이 사라지면 약속이 없어요.**

**지우기가 늦게 온 옛 값을 못 이길 때가 있어요.** 지울 때는 캐시가 비어 있어서 지울 것이 없었어요. 뒤에 들어온 2대는 **TTL이 지날 때까지** 남아요. 그래서 무효화를 하더라도 TTL은 꼭 함께 둬요. 더 줄이려면 값에 버전을 붙여 "더 새로운 것이 있으면 넣지 않기"로 막아요.

![한 칸에 300명이 몰리면 원본 조회가 300번에서 4번으로 줄고, 칸 2,000개의 만료는 0.1초에 1,042칸에서 124칸으로 줄어든 결과](assets/cs16_한꺼번에_가지_않게.svg)

**인기 있는 칸이 만료되면 읽던 모두가 함께 DB로 가요.** 이것이 캐시 쇄도(cache stampede, thundering herd)예요. 앱 4개에 300명이 몰리게 하고, 칸 2,000개를 한꺼번에 채워 봤어요.

> [!quote]- 코드와 실제 출력 전체: 한 칸에 몰릴 때와 한꺼번에 만료될 때
> ```java title="labs/16/Stampede.java"
> import java.sql.Connection;
> import java.util.*;
> import java.util.concurrent.*;
> import java.util.concurrent.atomic.*;
>
> /** 인기 있는 칸 하나가 만료된 순간 300명이 몰려요. 그리고 칸 2,000개가 한꺼번에 만료되는 경우도 봐요. */
> public class Stampede {
>     static final AtomicInteger db = new AtomicInteger(), now = new AtomicInteger(), peak = new AtomicInteger();
>     /** 50ms 걸리는 원본 조회. 동시에 몇 개가 도는지 세요 */
>     static String origin() throws InterruptedException {
>         db.incrementAndGet(); peak.accumulateAndGet(now.incrementAndGet(), Math::max);
>         try { Thread.sleep(50); return "2"; } finally { now.decrementAndGet(); }
>     }
>     static final int APPS = 4;
>     static List<ConcurrentHashMap<String, String>> memory;
>     static List<ConcurrentHashMap<String, CompletableFuture<String>>> loading;
>
>     static String naive(int app) throws Exception {
>         String v = memory.get(app).get("map:A:0"); if (v != null) return v;
>         v = origin(); memory.get(app).put("map:A:0", v); return v;
>     }
>     /** 같은 칸을 읽으러 간 사람이 있으면 새로 가지 않고 그 결과를 함께 기다려요 */
>     static String single(int app) throws Exception {
>         String key = "map:A:0", v = memory.get(app).get(key); if (v != null) return v;
>         CompletableFuture<String> mine = new CompletableFuture<>(), first = loading.get(app).putIfAbsent(key, mine);
>         if (first != null) return first.get(2, TimeUnit.SECONDS);
>         try { v = memory.get(app).get(key); if (v == null) v = origin();
>               memory.get(app).put(key, v); mine.complete(v); return v; }
>         catch (Exception e) { mine.completeExceptionally(e); throw e; }
>         finally { loading.get(app).remove(key); }
>     }
>     interface Read { String get(int app) throws Exception; }
>     static void crowd(String name, Read read) throws Exception {
>         memory = new ArrayList<>(); loading = new ArrayList<>(); for (int i = 0; i < APPS; i++) { memory.add(new ConcurrentHashMap<>()); loading.add(new ConcurrentHashMap<>()); }
>         db.set(0); peak.set(0); CountDownLatch go = new CountDownLatch(1);
>         try (var users = Executors.newVirtualThreadPerTaskExecutor()) {
>             for (int u = 0; u < 300; u++) { int app = u % APPS; users.submit(() -> { go.await(); return read.get(app); }); }
>             Thread.sleep(100); go.countDown();
>         }
>         System.out.printf("  %-26s 원본 조회 %3d번, 동시에 최대 %3d개%n", name, db.get(), peak.get());
>     }
>     /** 칸 2,000개를 같은 때 채웠을 때, 100ms마다 몇 칸이 만료되는지 */
>     static void expiry(String name, int jitterMs) {
>         Random r = new Random(1); int[] bucket = new int[60];
>         for (int k = 0; k < 2_000; k++) bucket[(3_000 + r.nextInt(200) + (jitterMs == 0 ? 0 : r.nextInt(jitterMs))) / 100]++;     // 채우는 데 0.2초가 걸려요
>         System.out.printf("  %-26s 가장 몰린 0.1초에 %,d칸 만료%n", name, Arrays.stream(bucket).max().orElse(0));
>     }
>     public static void main(String[] args) throws Exception {
>         System.out.println("[인기 있는 칸 하나가 만료, 앱 4개에 300명]"); crowd("그냥 읽으면", Stampede::naive); crowd("한 사람만 가면(앱마다)", Stampede::single);
>         System.out.println("[칸 2,000개의 만료 시각]"); expiry("모두 TTL 3초", 0); expiry("TTL 3초 + 무작위 0~2초", 2_000);
>     }
> }
> ```
>
> ```text title="labs/16/Stampede.out"
> [인기 있는 칸 하나가 만료, 앱 4개에 300명]
>   그냥 읽으면                     원본 조회 300번, 동시에 최대 300개
>   한 사람만 가면(앱마다)              원본 조회   4번, 동시에 최대   4개
> [칸 2,000개의 만료 시각]
>   모두 TTL 3초                  가장 몰린 0.1초에 1,042칸 만료
>   TTL 3초 + 무작위 0~2초          가장 몰린 0.1초에 124칸 만료
> ```

- **한 칸에 몰리면, 먼저 간 사람의 결과를 함께 기다려요.** 앱마다 한 번씩은 가니까 4번이에요.
- **여러 칸이 함께 만료되면, 만료 시각에 무작위 시간을 더해요.** 앱을 새로 켜서 캐시를 한꺼번에 채웠다면 다음 만료도 한꺼번에 와요.

**코드: 같은 칸을 읽으러 간 사람이 있으면 함께 기다리기**

```java title="labs/16/Stampede.java#single"
/** 같은 칸을 읽으러 간 사람이 있으면 새로 가지 않고 그 결과를 함께 기다려요 */
static String single(int app) throws Exception {
    String key = "map:A:0", v = memory.get(app).get(key); if (v != null) return v;
    CompletableFuture<String> mine = new CompletableFuture<>(), first = loading.get(app).putIfAbsent(key, mine);
    if (first != null) return first.get(2, TimeUnit.SECONDS);
    try { v = memory.get(app).get(key); if (v == null) v = origin();
          memory.get(app).put(key, v); mine.complete(v); return v; }
    catch (Exception e) { mine.completeExceptionally(e); throw e; }
    finally { loading.get(app).remove(key); }
}
```

**기다리는 시간에도 끝을 둬요**(`get(2, TimeUnit.SECONDS)`). 먼저 간 사람이 멈추면 뒤의 모두가 함께 멈추니까요.

![캐시에 넣은 뒤 1초까지는 그대로 쓰고, 1초부터 60초까지는 새로 받아 보되 실패하면 옛것을 쓰고, 60초가 지나면 버리는 시간표](assets/cs16_두_가지_시간.svg)

**만료됐는데 DB가 안 되면, 지도는 낡은 값이라도 보여 주는 편이 나아요.** 그때는 "약 1분 전" 같은 표시를 함께 보여 줘요. 그림의 시간은 예예요. AWS의 글도 이 두 시간을 나누는 방법을 권해요([캐시의 어려움과 전략](https://builder.aws.com/content/3K9TeXp6strMiJ4vhakpRD7BQWO/caching-challenges-and-strategies)).

<a id="^p16-s04-4"></a>

### 4.4 읽기 복제본은 아무 SQL이나 답하지만 늦을 수 있어요 ^p16-s04-4

![앱이 쓰기와 방금 쓴 것의 읽기는 원본으로, 통계 읽기는 복제본으로 보내고, 복제본은 원본의 변경을 늦게 따라가는 그림](assets/cs16_원본과_복제본.svg)

**읽기 복제(read replica)는** 원본의 변경을 따라 하는 DB를 더 두고 읽기를 나누는 방법이에요. [13번 4.2 복제와 일관성 모델](13-distributed-systems.md#^p13-s04-2)의 실습에서 주 서버는 `HELD`인데 복제본은 `AVAILABLE`인 순간을 실제로 봤어요.

| | 캐시 | 읽기 복제 |
|---|---|---|
| 답할 수 있는 것 | 미리 정한 질문의 답 | **아무 SQL이나** |
| 낡음 | TTL로 정해요 | 복제 지연만큼. 보통 짧지만 **약속은 없어요** |
| 비용 | 메모리 | DB 한 대 더 |
| 잘 맞는 것 | 같은 질문이 되풀이되는 지도 | 질문이 제각각인 통계, 관리 화면 |

돌멩이 서비스라면 지도는 캐시로, 통계 화면은 복제본으로 보내겠어요.

**자기가 쓴 것을 바로 읽을 때는 원본으로 보내요.** 승인 직후 "내 대여"를 복제본에서 읽으면 방금 빌린 자전거가 안 보일 수 있어요.

**복제본은 백업이 아니에요.** 실수로 지운 행은 복제본에서도 곧 지워져요.

<a id="^p16-s04-5"></a>

### 4.5 샤딩은 쓰기를 나누는 대신 트랜잭션을 잃어요 ^p16-s04-5

![파티셔닝은 DB 하나 안에서 표를 1월과 2월과 3월 조각으로 나누고, 샤딩은 조각마다 다른 DB 서버에 두는 비교](assets/cs16_파티셔닝과_샤딩.svg)

- **파티셔닝(partitioning)은** **한 DB 안에서** 표를 여러 조각으로 나눠요. 트랜잭션과 조인은 그대로예요.
- **샤딩(sharding)은** 조각을 **서로 다른 DB 서버**에 둬요. 쓰기도 나뉘지만 조각을 넘는 트랜잭션과 조인을 잃어요.

**위치 기록은 날짜로 파티셔닝하기 좋아요.** 30일이 지난 조각은 통째로 버리면 되고, 행을 하나씩 지우는 것보다 훨씬 빨라요([PostgreSQL 18, 표 파티셔닝](https://www.postgresql.org/docs/18/ddl-partitioning.html)).

![1월 31일 밤의 멱등 키 k1과 2월 1일 새벽의 재전송 k1이 서로 다른 달 조각에 들어가 유일 제약을 둘 다 통과하는 그림](assets/cs16_달을_넘은_멱등_키.svg)

> [!warning]
> PostgreSQL에서 나눠진 표의 유일 제약에는 **나누는 열이 반드시 들어가야** 해요. 승인 표를 달마다 나누면 `(지역, 사용자, 작업, 멱등 키)`만으로는 유일 제약을 못 만들어요. 달을 넣으면 멱등 키의 유일함이 **한 달 안에서만** 지켜져요. 나누기 전에 "이 표가 지키는 유일함이 조각을 넘나드나요?"를 물어요. 멱등 키는 따로 작은 표에 두고 며칠 뒤 지우는 편이 나아요.

![조각 네 개의 몫. 지역으로 해시하면 49, 13, 26, 12%이고, 지역을 골라 배치하면 28, 25, 24, 23%, 지역과 자전거로 해시하면 모두 25%](assets/cs16_조각마다_몫.svg)

**샤딩에서 가장 중요한 결정은 무엇을 기준으로 나누는가예요.** 지역 20개에 가장 큰 지역이 28%를 차지하는 쏠림을 넣고, 요청 40만 건을 조각 4개로 나눠 계산했어요.

> [!quote]- 코드와 실제 출력 전체: 나누는 기준과 이사 비율
> ```java title="labs/16/Shard.java"
> import java.util.*;
>
> /** 나누는 기준에 따라 몫이 얼마나 고른지, 조각을 하나 더할 때 얼마나 옮겨야 하는지 계산해요. DB는 쓰지 않아요. */
> public class Shard {
>     static int hash(String s) { int h = 0x811c9dc5; for (byte b : s.getBytes()) h = (h ^ (b & 255)) * 16777619; h ^= h >>> 16; h *= 0x85ebca6b; h ^= h >>> 13; return h & 0x7fffffff; }
>     /** 조각마다 점수를 매겨 가장 높은 곳에 둬요. 조각이 하나 늘면 그 조각이 이긴 열쇠만 옮겨 가요 */
>     static int highest(String key, int shards) {
>         int best = 0, top = -1;
>         for (int s = 0; s < shards; s++) { int score = hash(s + "/" + key); if (score > top) { top = score; best = s; } }
>         return best;
>     }
>     public static void main(String[] args) {
>         int regions = 20, shards = 4, requests = 400_000; Random rnd = new Random(1); double[] sum = new double[regions]; double t = 0;
>         for (int i = 0; i < regions; i++) sum[i] = t += 1.0 / (i + 1);
>         long[] byRegion = new long[shards], byBike = new long[shards], byPlaced = new long[shards];
>         int[] place = new int[regions]; double[] load = new double[shards];                                   // 큰 지역부터 가장 한가한 조각에 놓아요
>         for (int r = 0; r < regions; r++) { int s = 0; for (int i = 1; i < shards; i++) if (load[i] < load[s]) s = i; place[r] = s; load[s] += 1.0 / (r + 1); }
>         for (int k = 0; k < requests; k++) {
>             double x = rnd.nextDouble() * t; int r = 0; while (sum[r] < x) r++; int bike = rnd.nextInt(2_000);
>             byRegion[hash("R" + r) % shards]++; byPlaced[place[r]]++; byBike[hash("R" + r + "/B" + bike) % shards]++;
>         }
>         System.out.printf("[요청 %,d건, 지역 %d개, 조각 %d개] 가장 큰 지역이 %.0f%%%n", requests, regions, shards, 100 / t);
>         show("지역으로 해시", byRegion, "한 지역의 조회는 조각 1개"); show("지역을 골라 배치", byPlaced, "한 지역의 조회는 조각 1개"); show("지역+자전거로 해시", byBike, "한 지역의 조회는 조각 4개 모두");
>         int keys = 100_000, mod = 0, hrw = 0;
>         for (int k = 0; k < keys; k++) { String key = "B" + k; if (hash(key) % 4 != hash(key) % 5) mod++; if (highest(key, 4) != highest(key, 5)) hrw++; }
>         System.out.printf("[조각을 4개에서 5개로]%n  나머지 연산: %.0f%%가 이사   점수 비교(랑데부): %.0f%%가 이사%n", 100.0 * mod / keys, 100.0 * hrw / keys);
>     }
>     static void show(String name, long[] n, String cost) {
>         long all = Arrays.stream(n).sum(), max = Arrays.stream(n).max().orElse(0); StringBuilder b = new StringBuilder(); for (long v : n) b.append("%4.0f%%".formatted(100.0 * v / all));
>         System.out.printf("  %-14s %s   가장 바쁜 조각 = 평균의 %.1f배.  %s%n", name, b, max * (double) n.length / all, cost);
>     }
> }
> ```
>
> ```text title="labs/16/Shard.out"
> [요청 400,000건, 지역 20개, 조각 4개] 가장 큰 지역이 28%
>   지역으로 해시          49%  13%  26%  12%   가장 바쁜 조각 = 평균의 1.9배.  한 지역의 조회는 조각 1개
>   지역을 골라 배치        28%  25%  24%  23%   가장 바쁜 조각 = 평균의 1.1배.  한 지역의 조회는 조각 1개
>   지역+자전거로 해시       25%  25%  25%  25%   가장 바쁜 조각 = 평균의 1.0배.  한 지역의 조회는 조각 4개 모두
> [조각을 4개에서 5개로]
>   나머지 연산: 80%가 이사   점수 비교(랑데부): 20%가 이사
> ```

| 기준 | 좋은 점 | 나쁜 점 |
|---|---|---|
| 지역으로 해시 | 한 지역의 일은 한 조각에서 끝나요 | 큰 지역끼리 겹치면 한 조각이 절반을 맡아요 |
| 지역을 골라 배치 | 고르고, 한 조각에서 끝나요 | 배치표를 관리해야 해요. 지역이 자라면 옮겨요 |
| 지역+자전거로 해시 | 가장 고르게 나뉘어요 | 지도 한 번에 네 조각에 다 물어야 해요 |

**가장 고른 것이 가장 좋은 것은 아니에요.** 지도는 지역 단위로 묻고 승인은 자전거 한 대만 건드려요. 돌멩이 서비스라면 **지역을 골라 배치**하겠어요. 지역마다 데이터를 떼어 놓아야 하는 요구와도 맞아요([14번 6.1 지자체별 분리와 도메인별 분리](14-architecture.md#^p14-s06-1)).

![조각 수로 나눈 나머지로 정하면 80%가 이사하고, 조각마다 점수를 매겨 고르면 20%만 이사하는 막대그래프](assets/cs16_이사하는_양.svg)

**처음 고른 계산법이 몇 년 뒤의 이사 비용을 정해요.** 나머지는 `해시 % 조각 수`예요. 조각마다 점수를 매겨 가장 높은 곳에 두면(랑데부 해시), 새 조각이 맡을 몫만큼만 옮겨요.

**돌멩이 서비스에는 아직 샤딩이 필요 없어요.** 승인은 초당 11건이에요([트래픽과 저장량 추정](#^p16-s03-2)). 쓰기가 한 대의 한계에 다가가고, 수직 확장과 파티셔닝을 다 쓴 뒤에 해도 늦지 않아요. 되돌리기 가장 어려운 결정이니까요.

<a id="^p16-s04-6"></a>

### 4.6 큐는 미루고, 유량 제한은 거절해요 ^p16-s04-6

![초당 130건이 오고 100건을 처리할 때 새 손님의 기다림이 10초 뒤 3초, 60초 뒤 18초, 300초 뒤 90초로 늘어나는 막대그래프](assets/cs16_길어지는_줄.svg)

**큐(queue)는** 지금 안 해도 되는 일을 줄 세워요. 영수증 메일, 통계, 알림이 그래요. 몰려도 앞단은 빨리 답하고 뒤에서 제 속도로 처리해요.

**큐는 시간을 옮길 뿐 처리량을 만들지 않아요.** 그림은 초당 130건이 오는데 100건만 처리할 때예요. 승인을 큐에 넣으면 사용자가 "됐나요?"를 계속 묻게 되니 돌멩이 서비스의 승인은 바로 답해요.

![1초마다 0으로 되돌리는 고정 창은 200건을 모두 통과시키고, 토큰 버킷은 39건만 통과시킨 결과](assets/cs16_한도를_지키는_방법.svg)

**유량 제한(rate limiting)은** 정한 속도보다 빨리 오는 요청을 거절해요. `429 Too Many Requests`와 `Retry-After`로 답해요.

**토큰 버킷(token bucket)을 가장 널리 써요.** 1초에 정한 수만큼 토큰이 차고, 요청마다 하나씩 써요. 모아 둘 수 있는 최대가 잠깐의 몰림을 받아 주는 여유예요. 39건은 모아 둔 20건과 그사이 찬 토큰만큼이에요.

**고정 창은 창의 경계에서 두 배가 지나가요.** 앞 창의 끝과 뒤 창의 처음에 두 창의 몫을 한꺼번에 쓸 수 있어서예요.

**코드: 토큰이 있어야 지나가기**

```java title="labs/16/Limit.java#bucket"
/** 1초에 rate개씩 토큰이 차고, 최대 burst개까지 모여요. 토큰이 있어야 지나가요 */
static final class Bucket {
    final double rate, burst; double tokens; long last;
    Bucket(double rate, double burst) { this.rate = rate; this.burst = burst; this.tokens = burst; }
    synchronized boolean allow(long nowMs) {
        tokens = Math.min(burst, tokens + (nowMs - last) * rate / 1000); last = nowMs;
        if (tokens < 1) return false; tokens--; return true;
    }
}
```

> [!quote]- 코드와 실제 출력 전체: 고정 창, 토큰 버킷, 줄에 세우기
> ```java title="labs/16/Limit.java"
> /** 토큰 버킷과 고정 창을 같은 도착 시각에 돌려 봐요. 시계는 가짜(ms)라서 늘 같은 결과가 나와요. */
> public class Limit {
>     /** 1초에 rate개씩 토큰이 차고, 최대 burst개까지 모여요. 토큰이 있어야 지나가요 */
>     static final class Bucket {
>         final double rate, burst; double tokens; long last;
>         Bucket(double rate, double burst) { this.rate = rate; this.burst = burst; this.tokens = burst; }
>         synchronized boolean allow(long nowMs) {
>             tokens = Math.min(burst, tokens + (nowMs - last) * rate / 1000); last = nowMs;
>             if (tokens < 1) return false; tokens--; return true;
>         }
>     }
>     static final class Window { final int limit; long window = -1; int n; Window(int limit) { this.limit = limit; }
>         boolean allow(long nowMs) { if (nowMs / 1000 != window) { window = nowMs / 1000; n = 0; } return n++ < limit; } }
>
>     public static void main(String[] args) {
>         // 0.9초부터 1.1초까지 200건이 몰려요. 한도는 초당 100건이에요
>         Bucket bucket = new Bucket(100, 20); Window window = new Window(100); int b = 0, w = 0;
>         for (int i = 0; i < 200; i++) { long t = 900 + i; if (bucket.allow(t)) b++; if (window.allow(t)) w++; }
>         System.out.println("[한도 초당 100건, 0.2초 사이에 200건이 몰리면]");
>         System.out.println("  고정 창(1초마다 초기화): " + w + "건 통과. 창의 경계에서 두 창의 몫을 한꺼번에 써요");
>         System.out.println("  토큰 버킷(모아 둘 수 있는 최대 20): " + b + "건 통과");
>         Bucket steady = new Bucket(100, 20); int pass = 0; for (int t = 0; t < 10_000; t += 3) if (steady.allow(t)) pass++;
>         System.out.println("[초당 333건이 10초 동안] 토큰 버킷 " + pass + "건 통과 (초당 약 " + pass / 10 + "건)");
>         // 줄에 세우면? 초당 100건을 처리하는데 초당 130건이 와요
>         System.out.print("[막지 않고 줄에 세우면] 초당 130건이 오고 100건을 처리할 때 새 손님의 기다림: ");
>         for (int s : new int[] {10, 60, 300}) System.out.printf("%d초 뒤 %.0f초  ", s, s * 30 / 100.0); System.out.println();
>     }
> }
> ```
>
> ```text title="labs/16/Limit.out"
> [한도 초당 100건, 0.2초 사이에 200건이 몰리면]
>   고정 창(1초마다 초기화): 200건 통과. 창의 경계에서 두 창의 몫을 한꺼번에 써요
>   토큰 버킷(모아 둘 수 있는 최대 20): 39건 통과
> [초당 333건이 10초 동안] 토큰 버킷 1019건 통과 (초당 약 101건)
> [막지 않고 줄에 세우면] 초당 130건이 오고 100건을 처리할 때 새 손님의 기다림: 10초 뒤 3초  60초 뒤 18초  300초 뒤 90초
> ```

| 어디에 거나 | 무엇을 막나 |
|---|---|
| 사용자마다 | 망가진 앱 하나가 초당 100번 새로 고치는 것 |
| 지역이나 고객사마다 | 한 지역의 축제가 다른 지역을 막는 것 |
| 기능마다 | 지도가 승인의 몫을 먹는 것 |
| 전체 | 서버가 감당할 수 있는 양을 넘는 것 |

**앱 서버가 여러 대면 제한도 나눠 가져야 해요.** 서버마다 따로 세면 단순하지만 전체 한도가 어긋나고, Redis에서 함께 세면 정확하지만 요청마다 한 번 더 다녀와요. 대부분은 서버마다 세는 것으로 충분해요. 유량 제한은 회계가 아니라 **보호**니까요.

<a id="^p16-s04-7"></a>

### 4.7 RPO가 복제와 백업의 방식을 정해요 ^p16-s04-7

![마지막으로 복사한 때부터 고장까지가 잃는 데이터의 시간인 RPO이고, 고장부터 다시 되는 때까지가 멈추는 시간인 RTO인 시간표](assets/cs16_RPO와_RTO.svg)

세 가지 목표는 다른 질문에 답해요([AWS의 정의](https://docs.aws.amazon.com/wellarchitected/latest/framework/rel-availability-and-recovery-objectives.html)).

| 목표 | 질문 | 돌멩이 서비스의 예(가정) |
|---|---|---|
| **가용성** | 평소에 얼마나 자주 되나요? | 승인 99.9% = 한 달에 약 43분까지 안 돼도 돼요 |
| **복구 시간 목표(RTO)** | 크게 무너졌을 때 **얼마 만에** 돌아와야 하나요? | 1시간 |
| **복구 시점 목표(RPO)** | 돌아왔을 때 **얼마 전까지의 데이터를** 잃어도 되나요? | 승인 0에 가깝게, 위치 기록 5분 |

**백업 간격이 곧 잃는 시간이에요.** 하루 한 번 백업뿐이면 최악에 24시간을 잃어요. 복제본이 있어도 비동기면 커밋한 몇 건이 사라질 수 있어요. 승인의 RPO를 0에 가깝게 하려면 다른 영역의 복제본이 받을 때까지 기다리는 동기 복제가 필요하고, 그만큼 승인이 느려져요.

| 방법 | RPO | RTO | 비용 |
|---|---|---|---|
| 백업과 변경 기록 보관 | 분 단위 | 시간 단위 | 낮음 |
| 비동기 복제본 | 초 단위 | 분 단위 | DB 한 대 |
| 다른 영역의 동기 복제본 | 0에 가까움 | 분 단위 | DB 한 대 + 쓰기 지연 |
| 다른 지역에도 항상 가동 | 설계에 따라 다름 | 초에서 분 | 아주 높음. 충돌 해결까지 |

표의 단위는 흔한 범위에 대한 어림이에요. **내 시스템의 RTO는 실제로 복구해 봐야 알아요.** 한 번도 되돌려 보지 않은 백업은 백업이 아니라 바람이에요.

<a id="^p16-s05"></a>

## 05 내부 동작 원리: 지도가 몰려도 승인이 멈추지 않으려면? ^p16-s05

**승인 전용 DB 연결을 따로 둬요. 연결을 함께 쓰면 지도가 자리를 다 차지해서 승인이 기다리다 포기해요.**

![승인 지연 p99. 지도 조회가 없을 때 9ms, 같은 풀에서 몰리면 1,001ms, 풀을 나누면 9ms, 캐시까지 더하면 5ms인 막대그래프](assets/cs16_풀을_나누면.svg)

- 몰림은 정확성을 깨지 않아요. 네 경우 모두 두 번 승인된 자전거는 없었어요.
- 연결을 나누는 것이 먼저, 캐시가 다음이에요.
- 알림을 놓친 앱은 TTL이 없으면 계속 틀려요.

<a id="^p16-s05-1"></a>

### 5.1 연결을 나누면 지도의 몰림이 승인에 번지지 않아요 ^p16-s05-1

![위는 지도와 승인이 연결 10개를 함께 써서 지도가 다 차지한 모습, 아래는 지도 7개와 승인 3개로 나눠 승인의 자리가 남은 모습](assets/cs16_격벽.svg)

**두 길에서 하는 일**

| 하는 일 | 지도 조회 | 대여 승인 |
|---|---|---|
| 유량 제한 | 사용자마다 초당 2번 | 사용자마다 초당 1번 |
| 캐시 | 로컬 캐시(1초), 없으면 공유 캐시(1초) | **보지 않아요** |
| DB 연결 | 지도 전용 | 승인 전용 |
| DB에서 | 읽기만 | 조건부 갱신 + 승인 기록을 한 트랜잭션으로 |
| 응답 | `200` | `201` 또는 `409` |
| 실패하면 | 마지막 지도 + "몇 초 전" | 시간 안에 못 하면 분명한 오류. 같은 키로 다시 보낼 수 있어요 |

**두 길은 앱 프로세스, DB 서버, 자전거 표에서 만나요.** 그래서 코드를 나눠도 자원을 나누지 않으면 한쪽의 몰림이 다른 쪽을 밀어내요.

![승인 300건 중 같은 풀에서는 116건이 시간 초과였고, 연결을 7개와 3개로 나누면 시간 초과가 0건이며 두 번 승인된 자전거는 모두 0대인 결과](assets/cs16_격벽의_결과.svg)

20ms 걸리는 지도 조회를 400명이 쉬지 않고 부르는 동안, 자전거 60대를 저마다 5명이 노렸어요. DB 연결은 모두 합쳐 10개예요.

> [!quote]- 코드와 실제 출력 전체: 지도 몰림 속의 승인
> ```java title="labs/16/Isolation.java"
> import java.sql.*;
> import java.util.*;
> import java.util.concurrent.*;
> import java.util.concurrent.atomic.*;
>
> /** 지도 조회가 몰리는 동안 승인은 어떻게 될까요? 같은 풀, 나눈 풀, 나눈 풀 + 캐시를 견줘요. 정확성과 지연을 따로 봐요. */
> public class Isolation {
>     static final int HOT_BIKES = 60, RIVALS = 5;                     // 자전거 60대를 저마다 5명이 동시에 노려요
>
>     static void run(String name, boolean flood, boolean split, boolean cache) throws Exception {
>         Kit.prepare();
>         try (Connection c = Kit.db(); Statement s = c.createStatement()) { s.execute("drop table if exists hold; create table hold (id bigserial primary key, area int, bike_id text, user_id text)"); }
>         var mapPool = new Kit.Pool<>(split ? 7 : 10, Kit::db);           // 연결은 모두 합쳐 10개
>         var approvePool = split ? new Kit.Pool<>(3, Kit::db) : mapPool;
>         Map<Integer, String> memory = new ConcurrentHashMap<>(); long[] filled = new long[Kit.AREAS]; ReentrantLocks locks = new ReentrantLocks();
>         AtomicBoolean stop = new AtomicBoolean(); AtomicInteger maps = new AtomicInteger(), mapFail = new AtomicInteger();
>         var users = Executors.newVirtualThreadPerTaskExecutor(); int[] order = Kit.skewed(200_000, 3); AtomicInteger next = new AtomicInteger();
>         Kit.Work<Connection, String> slowMap = c -> { c.createStatement().execute("select pg_sleep(0.02)"); return "x"; };      // 20ms 걸리는 지도 쿼리
>         if (flood) for (int i = 0; i < 400; i++) users.submit(() -> {
>             while (!stop.get()) {
>                 int area = order[next.getAndIncrement() % order.length];
>                 try {
>                     if (!cache) mapPool.use(1000, slowMap);
>                     else if (System.currentTimeMillis() - filled[area] > 1000) synchronized (locks.of(area)) {
>                         if (System.currentTimeMillis() - filled[area] > 1000) { mapPool.use(1000, slowMap); filled[area] = System.currentTimeMillis(); }
>                     }
>                     maps.incrementAndGet(); Thread.sleep(cache ? 5 : 0);
>                 } catch (TimeoutException e) { mapFail.incrementAndGet(); }
>             }
>             return null; });
>         Thread.sleep(500); maps.set(0); mapFail.set(0); long begin = System.nanoTime();
>         List<Long> times = Collections.synchronizedList(new ArrayList<>()); AtomicInteger ok = new AtomicInteger(), conflict = new AtomicInteger(), gaveUp = new AtomicInteger();
>         List<Future<?>> all = new ArrayList<>();
>         for (int b = 1; b <= HOT_BIKES; b++) {
>             String bike = "B" + b;
>             for (int u = 0; u < RIVALS; u++) { String user = "U" + u; all.add(users.submit(() -> {
>                 long t = System.nanoTime();
>                 try {
>                     boolean won = approvePool.use(1000, c -> {
>                         c.setAutoCommit(false);
>                         try {
>                             boolean mine = LostEvent.approve(c, 0, bike).equals("201");
>                             if (mine) c.createStatement().executeUpdate("insert into hold (area, bike_id, user_id) values (0, '" + bike + "', '" + user + "')");
>                             c.commit(); return mine;
>                         } finally { c.rollback(); c.setAutoCommit(true); }
>                     });
>                     (won ? ok : conflict).incrementAndGet();
>                 } catch (TimeoutException e) { gaveUp.incrementAndGet(); }
>                 times.add(System.nanoTime() - t); return null; })); }
>             Thread.sleep(40);
>         }
>         for (Future<?> f : all) f.get();
>         double sec = (System.nanoTime() - begin) / 1e9; stop.set(true); users.shutdown(); users.awaitTermination(5, TimeUnit.SECONDS);
>         String doubled; try (Connection c = Kit.db(); ResultSet r = c.createStatement().executeQuery("select count(*) from (select bike_id from hold group by bike_id having count(*) > 1) x")) { r.next(); doubled = r.getString(1); }
>         Collections.sort(times); if (name.isEmpty()) return;                                      // 예열
>         System.out.printf("%-22s 승인 %2d, 409 %3d, 시간 초과 %3d | 승인 지연 중앙값 %4dms, p99 %4dms | 두 번 승인된 자전거 %s대 | 지도 초당 %,6.0f건, 실패 %d%n", name, ok.get(), conflict.get(), gaveUp.get(),
>             times.get(times.size() / 2) / 1_000_000, times.get(times.size() * 99 / 100) / 1_000_000, doubled, maps.get() / sec, mapFail.get());
>     }
>     static final class ReentrantLocks { final Object[] l = new Object[Kit.AREAS]; ReentrantLocks() { Arrays.setAll(l, i -> new Object()); } Object of(int i) { return l[i]; } }
>
>     public static void main(String[] args) throws Exception {
>         System.out.println("DB 연결은 모두 합쳐 10개, 지도 손님 400명, 자전거 60대를 5명씩 노려요");
>         run("", false, false, false); run("지도 조회가 없을 때", false, false, false); run("몰림, 같은 풀", true, false, false); run("몰림, 풀을 나눔(7+3)", true, true, false); run("몰림, 나눔 + 캐시", true, true, true);
>     }
> }
> ```
>
> ```text title="labs/16/Isolation.out"
> DB 연결은 모두 합쳐 10개, 지도 손님 400명, 자전거 60대를 5명씩 노려요
> 지도 조회가 없을 때            승인 60, 409 240, 시간 초과   0 | 승인 지연 중앙값    4ms, p99    9ms | 두 번 승인된 자전거 0대 | 지도 초당      0건, 실패 0
> 몰림, 같은 풀               승인 58, 409 126, 시간 초과 116 | 승인 지연 중앙값  784ms, p99 1001ms | 두 번 승인된 자전거 0대 | 지도 초당    571건, 실패 850
> 몰림, 풀을 나눔(7+3)         승인 60, 409 240, 시간 초과   0 | 승인 지연 중앙값    2ms, p99    9ms | 두 번 승인된 자전거 0대 | 지도 초당    445건, 실패 767
> 몰림, 나눔 + 캐시            승인 60, 409 240, 시간 초과   0 | 승인 지연 중앙값    3ms, p99    5ms | 두 번 승인된 자전거 0대 | 지도 초당 73,383건, 실패 0
> ```

**정확성과 가용성은 다른 문제예요.** 한 자전거를 한 사람에게만 주는 것은 원본의 조건부 갱신이라 부하와 상관없이 지켜져요. 하지만 같은 풀에서는 자전거 두 대를 다섯 명이 **모두** 포기해서 아무에게도 안 나갔어요. 틀리지는 않았지만 안 된 거예요.

**이렇게 자리를 나누는 것이 격벽(bulkhead)이에요.** 배의 한 칸에 물이 차도 옆 칸은 멀쩡하게 하는 벽이요. **배의 벽과 다른 점**은, 나눈 만큼 다른 쪽이 못 쓴다는 거예요. 지도의 처리량은 초당 571건에서 445건으로 줄었어요.

**코드: 총 연결은 그대로 두고 7개와 3개로 나누기**

```java title="labs/16/Isolation.java#pools"
var mapPool = new Kit.Pool<>(split ? 7 : 10, Kit::db);           // 연결은 모두 합쳐 10개
var approvePool = split ? new Kit.Pool<>(3, Kit::db) : mapPool;
```

**격벽이 먼저, 캐시가 다음이에요.** 캐시까지 더하자 지도의 실패도 767건에서 0건이 됐어요. 하지만 캐시만 넣고 연결을 안 나눴다면, 캐시가 빈 날 같은 풀에서 몰리던 때로 돌아가요.

<a id="^p16-s05-2"></a>

### 5.2 알림을 놓친 앱은 TTL이 없으면 계속 틀려요 (완료 과제) ^p16-s05-2

![B17이 승인되자 Redis가 앱 0, 1, 2에는 알림을 전하지만 구독이 끊긴 앱 3에는 전하지 못하고, 앱 3은 다시 구독한 뒤에도 1대라고 답하는 순서](assets/cs16_알림을_놓친_앱.svg)

승인이 끝나면 Redis의 발행·구독으로 바뀐 구역을 알리고, 앱마다 자기 메모리에서 그 칸을 지우는 구조예요. 앱 3의 구독을 2초 끊고, 그 사이에 마지막 남은 B17을 승인했어요.

**코드: 알림을 받으면 지우고, 없으면 원본에서 읽기**

```java title="labs/16/LostEvent.java#subscribe"
void subscribe() throws Exception {
    Kit.Redis r = sub = new Kit.Redis(); r.call("SUBSCRIBE", "area-changed");
    Thread.startVirtualThread(() -> {
        try { while (true) { List<?> m = (List<?>) r.read(); heard++; memory.remove(Integer.parseInt((String) m.get(2))); } }
        catch (Exception e) { /* 연결이 끊겼어요. 다시 구독해도 그동안의 알림은 오지 않아요 */ }
    });
}
String read(Connection db, int area) throws SQLException {
    Entry e = memory.get(area); long now = System.currentTimeMillis();
    if (e != null && now < e.until) return e.cell;
    String cell = Kit.readArea(db, area); memory.put(area, new Entry(cell, now + ttlMs)); return cell;
}
```

![알림만 믿으면 5초가 지나도 그대로이고, TTL 3초를 함께 두면 2.8초, 다시 구독할 때 캐시를 비우면 2.0초 안에 맞은 결과](assets/cs16_맞기까지_걸린_시간.svg)

> [!quote]- 코드와 실제 출력 전체: 알림만, TTL과 함께, 다시 구독하면 비우기
> ```java title="labs/16/LostEvent.java"
> import java.sql.*;
> import java.util.*;
> import java.util.concurrent.*;
>
> /** 로컬 캐시를 "지워라" 알림으로만 관리하다가 앱 3의 구독이 2초 끊겨요. 그 사이의 알림은 어떻게 될까요? */
> public class LostEvent {
>     record Entry(String cell, long until) {}
>
>     /** 앱 인스턴스 하나: 로컬 캐시와 Redis 구독 */
>     static final class App {
>         final int id; final long ttlMs; final Map<Integer, Entry> memory = new ConcurrentHashMap<>();
>         volatile Kit.Redis sub; int heard;
>         App(int id, long ttlMs) throws Exception { this.id = id; this.ttlMs = ttlMs; subscribe(); }
>         void subscribe() throws Exception {
>             Kit.Redis r = sub = new Kit.Redis(); r.call("SUBSCRIBE", "area-changed");
>             Thread.startVirtualThread(() -> {
>                 try { while (true) { List<?> m = (List<?>) r.read(); heard++; memory.remove(Integer.parseInt((String) m.get(2))); } }
>                 catch (Exception e) { /* 연결이 끊겼어요. 다시 구독해도 그동안의 알림은 오지 않아요 */ }
>             });
>         }
>         String read(Connection db, int area) throws SQLException {
>             Entry e = memory.get(area); long now = System.currentTimeMillis();
>             if (e != null && now < e.until) return e.cell;
>             String cell = Kit.readArea(db, area); memory.put(area, new Entry(cell, now + ttlMs)); return cell;
>         }
>     }
>
>     /** 승인: 캐시를 보지 않고 원본의 조건부 갱신으로 정해요 */
>     static String approve(Connection db, int area, String bike) throws SQLException {
>         try (PreparedStatement q = db.prepareStatement("update map_bike set status = 'HELD' where area = ? and bike_id = ? and status = 'AVAILABLE'")) {
>             q.setInt(1, area); q.setString(2, bike);
>             return q.executeUpdate() == 1 ? "201" : "409 BIKE_UNAVAILABLE";
>         }
>     }
>
>     static void run(String name, long ttlMs, boolean clearOnReconnect) throws Exception {
>         Kit.prepare(); int area = 5;
>         try (Connection db = Kit.db(); Kit.Redis pub = new Kit.Redis()) {
>             db.createStatement().executeUpdate("update map_bike set status = 'HELD' where area = 5 and bike_id <> 'B17'");      // B17 한 대만 남겨요
>             List<App> apps = new ArrayList<>(); for (int i = 0; i < 4; i++) apps.add(new App(i, ttlMs));
>             for (App a : apps) a.read(db, area);
>             System.out.println("[" + name + "]"); System.out.println("  처음            " + see(apps, db, area));
>
>             apps.get(3).sub.close(); Thread.sleep(200);                                               // 앱 3의 구독이 끊겨요
>             System.out.print("  B17 승인        " + approve(db, area, "B17"));
>             db.createStatement().executeUpdate("update map_area set version = version + 1 where area = 5");
>             System.out.println(", 알림을 받은 앱 " + pub.call("PUBLISH", "area-changed", "" + area) + "개");
>             long t = System.currentTimeMillis(); Thread.sleep(300);
>             System.out.println("  0.3초 뒤        " + see(apps, db, area));
>             Thread.sleep(1500); if (clearOnReconnect) apps.get(3).memory.clear(); apps.get(3).subscribe();
>             Thread.sleep(200); System.out.println("  다시 구독한 뒤  " + see(apps, db, area));
>             System.out.println("  앱 3의 지도를 믿고 B17을 누르면 → " + approve(db, area, "B17"));
>             long until = System.currentTimeMillis() + 3500; String fixed = "5초가 지나도 그대로";
>             while (System.currentTimeMillis() < until) { if (apps.get(3).read(db, area).startsWith("0")) { fixed = "%.1f초 안에 맞음".formatted((System.currentTimeMillis() - t) / 1000.0); break; } Thread.sleep(50); }
>             System.out.println("  앱 3의 지도가 맞기까지: " + fixed);
>             for (App a : apps) a.sub.close();
>         }
>     }
>     static String see(List<App> apps, Connection db, int area) throws SQLException {
>         StringBuilder b = new StringBuilder(); for (App a : apps) b.append("앱").append(a.id).append(" ").append(a.read(db, area).split(":")[0]).append("대  "); return b.toString().strip();
>     }
>
>     public static void main(String[] args) throws Exception {
>         long never = 1_000_000_000L;
>         run("알림만 믿을 때", never, false); run("알림 + TTL 3초", 3000, false); run("알림 + 다시 구독하면 캐시 비우기", never, true);
>     }
> }
> ```
>
> ```text title="labs/16/LostEvent.out"
> [알림만 믿을 때]
>   처음            앱0 1대  앱1 1대  앱2 1대  앱3 1대
>   B17 승인        201, 알림을 받은 앱 3개
>   0.3초 뒤        앱0 0대  앱1 0대  앱2 0대  앱3 1대
>   다시 구독한 뒤  앱0 0대  앱1 0대  앱2 0대  앱3 1대
>   앱 3의 지도를 믿고 B17을 누르면 → 409 BIKE_UNAVAILABLE
>   앱 3의 지도가 맞기까지: 5초가 지나도 그대로
> [알림 + TTL 3초]
>   처음            앱0 1대  앱1 1대  앱2 1대  앱3 1대
>   B17 승인        201, 알림을 받은 앱 3개
>   0.3초 뒤        앱0 0대  앱1 0대  앱2 0대  앱3 1대
>   다시 구독한 뒤  앱0 0대  앱1 0대  앱2 0대  앱3 1대
>   앱 3의 지도를 믿고 B17을 누르면 → 409 BIKE_UNAVAILABLE
>   앱 3의 지도가 맞기까지: 2.8초 안에 맞음
> [알림 + 다시 구독하면 캐시 비우기]
>   처음            앱0 1대  앱1 1대  앱2 1대  앱3 1대
>   B17 승인        201, 알림을 받은 앱 3개
>   0.3초 뒤        앱0 0대  앱1 0대  앱2 0대  앱3 1대
>   다시 구독한 뒤  앱0 0대  앱1 0대  앱2 0대  앱3 0대
>   앱 3의 지도를 믿고 B17을 누르면 → 409 BIKE_UNAVAILABLE
>   앱 3의 지도가 맞기까지: 2.0초 안에 맞음
> ```

**알림만 믿으면 그 구역에 다음 변화가 올 때까지 틀려요.** 어쩌면 내일까지요. Redis의 발행·구독은 **많아야 한 번** 전달해요. 끊긴 동안의 메시지는 영원히 사라진다고 문서에 적혀 있어요([Redis Pub/Sub](https://redis.io/docs/latest/develop/pubsub/)). 앱 하나만 틀리니 사용자는 새로 고칠 때마다 0대와 1대를 번갈아 봐요. 재현하기도 어려운 버그예요.

**막는 방법마다 약속이 달라요.**

| 방법 | 약속하는 것 | 남는 빈틈 |
|---|---|---|
| TTL 3초를 함께 | **아무리 나빠도** 3초 | 3초 동안은 낡을 수 있어요 |
| 다시 구독하면 캐시를 비우기 | 끊겼던 동안의 변화를 놓치지 않아요 | 끊긴 줄 모르면 소용없어요. 비우는 순간 DB로 몰려요 |
| 남는 메시지(Redis Streams, Kafka) | 놓친 곳부터 다시 읽어요 | 운영할 것이 늘어요. 중복이 와도 괜찮아야 해요 |

**돌멩이 서비스의 지도에는 TTL 3초면 충분해요.** 약속이 3초니까요. 알림은 그보다 빨리 맞추려는 덤이에요.

**틀린 지도를 믿고 눌러도 승인은 틀리지 않아요.** 세 경우 모두 구독이 끊긴 앱의 지도를 보고 B17을 누른 사람은 `409 BIKE_UNAVAILABLE`을 받았어요.

**코드: 지도를 보지 않고 원본의 조건부 갱신으로 정하기**

```java title="labs/16/LostEvent.java#approve"
static String approve(Connection db, int area, String bike) throws SQLException {
    try (PreparedStatement q = db.prepareStatement("update map_bike set status = 'HELD' where area = ? and bike_id = ? and status = 'AVAILABLE'")) {
        q.setInt(1, area); q.setString(2, bike);
        return q.executeUpdate() == 1 ? "201" : "409 BIKE_UNAVAILABLE";
    }
}
```

<a id="^p16-s06"></a>

## 06 심화 개념: 조각을 늘리면 뜨거운 곳이 식을까요? ^p16-s06

**아니요. 많이 찾는 열쇠 하나는 한 조각에 있어서 그 조각만 계속 뜨거워요.**

![조각 네 개 가운데 축제 구역의 열쇠가 있는 조각 하나에만 요청이 몰리고 나머지는 한가한 그림](assets/cs16_열쇠는_한_조각에.svg)

- 뜨거운 읽기는 짧은 로컬 캐시로 가장 먼저 덜어요.
- 용량을 넘으면 정해 둔 순서로 포기해요.
- 캐시는 비워 봐야 비었을 때를 알 수 있어요.

<a id="^p16-s06-1"></a>

### 6.1 합계는 나눠 적을 수 있지만 B17은 못 나눠요 ^p16-s06-1

![오늘 대여 합계는 여러 행에 나눠 적고 나중에 더할 수 있지만, B17을 누가 가졌는지는 한 행에만 적을 수 있는 비교](assets/cs16_나눌_수_있는_것.svg)

**핫 키(hot key)는** 유난히 많이 찾는 열쇠 하나예요. 축제가 열린 구역의 지도가 그래요.

| 방법 | 언제 | 대가 |
|---|---|---|
| 앞에 아주 짧은 로컬 캐시(0.5\~1초) | 읽기가 뜨거울 때. 가장 먼저 | 낡음이 그만큼 더해져요 |
| 같은 값을 여러 열쇠로 복제(`map:A:5#1`\~`#8`) | 공유 캐시의 한 조각이 버거울 때 | 바꿀 때 여덟 개를 다 바꿔요 |
| 뜨거운 지역만 따로 배치 | 늘 뜨거운 지역 | 배치표 관리 |
| 쓰기를 여러 행으로 나눠 나중에 더하기 | 합계처럼 **쓰기**가 뜨거울 때 | 읽을 때 더해야 해요 |

**B17의 행은 나눌 수 없으니 트랜잭션을 짧게 하는 것이 최선이에요.** "누가 가졌나"는 더할 수 있는 숫자가 아니라 하나뿐인 사실이에요. 마지막 한 자리를 수천 명이 노리는 수강 신청이라면 문제가 달라져서, 앞에서 줄을 세워 들여보내는 방법을 생각해요.

<a id="^p16-s06-2"></a>

### 6.2 몰릴 때 포기할 순서를 미리 정해요 ^p16-s06-2

![지도 간격 늘리기, 낡은 지도 보여 주기, 통계 막기, 새 로그인 줄 세우기 순서로 포기하고 반납과 승인은 끝까지 지키는 계단](assets/cs16_포기하는_순서.svg)

정하지 않으면 **무작위로** 실패해요. 구글의 책은 요청마다 중요도를 붙여 두고 덜 중요한 것부터 거절하는 방법과, 덜 정확하지만 싼 답을 주는 방법을 설명해요([과부하 다루기](https://sre.google/sre-book/handling-overload/)).

| 단계 | 신호(예) | 하는 일 |
|---|---|---|
| 1 | 지도 p99 > 200ms | 새로 고침을 5초에서 15초로. 서버가 응답에 간격을 적어 보내요 |
| 2 | 지도 DB 연결이 꽉 참 | 캐시의 낡은 값을 "약 1분 전" 표시와 함께 |
| 3 | 승인 p99 > 500ms | 통계와 관리 화면을 막아요 |
| 4 | 그래도 안 되면 | 새 로그인을 줄 세워요. **진행 중인 반납과 승인은 끝까지** 지켜요 |

**거절도 공짜가 아니에요.** 같은 글의 말이에요. DB까지 갔다가 거절하면 소용없으니 가장 앞에서, 가장 싸게 거절해요.

<a id="^p16-s06-3"></a>

### 6.3 캐시에 기대어 자란 시스템은 캐시가 비면 쓰러져요 ^p16-s06-3

![평소 DB는 조회의 1.4%만 받다가 캐시가 비면 100%, 약 70배를 한꺼번에 받는 막대그래프](assets/cs16_비면_한꺼번에.svg)

캐시를 넣고 몇 달이 지나면 트래픽은 캐시에 맞춰 자라요. 그러다 Redis가 다시 켜져서 비면 DB가 쓰러지고, 쓰러졌으니 캐시를 채울 수도 없어요(`100 ÷ 1.4 ≈ 71`배). AWS의 글은 이것을 서비스가 캐시에 **중독됐다**고 불러요.

**캐시를 넣을 때 "이것이 비면 어떻게 되나요?"를 함께 물어요.**

- 한 칸은 한 사람만 채우러 가게 해요([무효화·TTL·동시 만료](#^p16-s04-3)).
- 격벽으로 DB로 가는 지도 조회의 수를 막아요([조회 경로와 승인 경로](#^p16-s05-1)). 넘치면 낡은 값이나 오류로 답해요.
- 일 년에 몇 번은 **일부러 비워 봐요.** 스테이징에서 시작해요.

없으면 안 되는 부품이 된 뒤에는 캐시도 DB만큼 돌봐야 해요.

<a id="^p16-s07"></a>

## 07 대안과 트레이드오프: 넣을 조건과 뺄 조건 (완료 과제) ^p16-s07

![초당 요청이 2만 건이든 20만 건이든 구역 1,000개를 앱 3대가 1초마다 채우므로 DB 조회는 많아야 초당 3,000번인 그림](assets/cs16_구역_수에_묶여요.svg)

인프라는 넣기보다 빼기가 어려워요. 그래서 넣는 날 **뺄 조건**을 함께 적어요.

| 더하는 것 | 넣을 조건 | 치르는 것 | 뺄 조건 |
|---|---|---|---|
| 짧은 로컬 캐시 | 같은 질문이 되풀이되고 DB 조회의 절반 이상이 지도일 때 | 앱마다 다른 답, 메모리 | 적중률이 낮아 DB 조회가 줄지 않을 때 |
| 공유 캐시(Redis) | 앱이 많아져 로컬 캐시의 채우기만으로 DB가 바쁠 때 | 서버 한 벌, 새 장애 지점, 감시 | 로컬 캐시만으로 DB 사용률이 목표 아래일 때 |
| 무효화 알림 | TTL만으로는 최신성 약속을 못 지킬 때 | 유실과 순서 문제 | TTL을 줄여도 DB가 버틸 때 |
| CDN | 정적 파일, 멀리 있는 사용자 | 지우는 절차, 층이 하나 더 | 지역 안의 사용자뿐이고 정적 파일이 적을 때 |
| 읽기 복제본 | 통계와 관리 조회가 원본 CPU의 3분의 1을 넘을 때 | DB 한 대, 복제 지연 | 통계를 별도 저장소로 옮겼을 때 |
| 파티셔닝 | 오래된 것을 버리는 일이 부담일 때 | 유일 제약의 제한, 조각 관리 | 보관 기간이 짧아져 표가 작아졌을 때 |
| 샤딩 | 가장 큰 서버에서도 **쓰기**가 모자랄 때 | 조각을 넘는 트랜잭션과 조인을 잃음, 이사 | 사실상 못 빼요. 그래서 마지막이에요 |
| 큐 | 나중에 해도 되는 일이 응답을 늦출 때 | 중복 처리, 쌓임 감시 | 일이 충분히 빨라져 함께 해도 될 때 |

**돌멩이 서비스의 선택.** 지금 숫자(지도 초당 1,000건, 승인 11건)라면 **앱 3대, DB 한 대와 다른 영역의 복제본, 1초 로컬 캐시, 연결 격벽, 사용자별 유량 제한**까지예요. 공유 캐시는 앱이 10대를 넘거나 로컬 캐시의 채우기가 지도 DB 연결의 절반을 쓰면 넣어요.

**축제날의 20배도 이 구조로 버텨요.** 구역이 1,000개이고 앱 3대가 저마다 1초마다 채우면 DB 조회는 많아야 초당 3,000번이에요. 5ms씩이면 연결 15개예요.

**처음부터 크게 만들어 둔다고 안전해지지 않아요.** Redis, Kafka, 샤드 네 개를 미리 넣으면 고장 날 수 있는 것이 그만큼 늘고, 다섯 명이 그것을 다 돌봐야 해요. 다음 열 배를 막는 것은 미리 만든 부품이 아니라 **미리 정한 신호와 그때 할 일**이에요.

<a id="^p16-s08"></a>

## 08 코드와 실습 ^p16-s08

**준비물.** [07번의 PostgreSQL](07-databases.md#^p07-s08) 컨테이너, JDK 25, [11번에서 받은](11-concurrency.md#^p11-s08) PostgreSQL 드라이버(`postgresql-42.7.15.jar`)를 `labs/16`에 두고, Redis를 띄워요.

```bash
docker run -d --name cs-redis -p 127.0.0.1:6379:6379 redis:8     # 내 컴퓨터에서만 접속돼요
cd labs/16
java -cp postgresql-42.7.15.jar Caches.java                      # 다른 실습도 파일 이름만 바꿔요
docker rm -f cs-redis                                            # 다 끝나면
```

| 실습 | 확인하는 것 | 필요한 것 |
|---|---|---|
| `Caches.java` | 세 가지 캐시, 같은 읽기 순서, 쏠림과 낡음 | DB, Redis |
| `LostEvent.java` | 알림 유실, TTL, 다시 구독 | DB, Redis |
| `Stampede.java` | 동시 만료와 막는 방법 | 없음 |
| `Isolation.java` | 지도 몰림 속의 승인, 격벽 | DB |
| `Shard.java` | 나누는 기준과 이사 비율 | 없음(계산) |
| `Limit.java` | 고정 창과 토큰 버킷 | 없음(가짜 시계) |

**코드: 지도 한 칸을 원본에서 읽기 (함께 쓰는 도구 Kit.java)**

```java title="labs/16/Kit.java#query"
/** 원본에서 읽은 지도 한 칸: "빌릴 수 있는 대수:버전" */
static String readArea(Connection c, int area) throws SQLException {
    try (PreparedStatement q = c.prepareStatement("""
            select (select count(*) from map_bike where area = ? and status = 'AVAILABLE') || ':' ||
                   (select version from map_area where area = ?)""")) {
        q.setInt(1, area); q.setInt(2, area);
        try (ResultSet r = q.executeQuery()) { r.next(); return r.getString(1); }
    }
}
```

**직접 바꿔 보기.** 먼저 예상하고, 돌려 본 뒤 풀이와 견줘요.

- **앱 늘리기.** `Caches.java`의 `APPS`를 4에서 12로 바꾸면 로컬 캐시와 공유 캐시의 DB 조회는 어떻게 될까요?

> [!success]- 풀이: 앱 늘리기
> 로컬 캐시의 DB 조회는 499번에서 1,216번으로 늘고, 공유 캐시는 192번으로 거의 그대로예요.

- **TTL 바꾸기.** `TTL_MS`를 200, 1000, 3000으로 바꾸면 DB 조회와 낡은 응답은 어떻게 바뀔까요? 3초 약속에 맞는 값은 무엇일까요?

> [!success]- 풀이: TTL 바꾸기
> | 로컬 캐시의 TTL | DB 조회 | 낡은 응답 |
> |---|---|---|
> | 0.2초 | 1,649번 | 24% |
> | 1초 | 499번 | 55% |
> | 3초 | 179번 | 74% (가장 낡은 것 2.5초) |
>
> 3초도 약속 안이에요. 하지만 층을 하나 더하거나 조회가 조금만 늦어져도 넘으니 1초를 골랐어요. DB가 버틴다면 여유를 두는 쪽이 나아요.

- **승인 연결 줄이기.** `Isolation.java`에서 승인의 연결을 3개에서 1개로 줄이면 승인이 밀릴까요?

> [!success]- 풀이: 승인 연결 줄이기
> 안 밀려요. p99가 8ms 그대로예요. 승인은 짧고 40ms마다 다섯 건뿐이라 연결 하나로 충분했어요. 격벽의 크기도 감이 아니라 **초당 요청 × 쥐는 시간**으로 정해요.

<a id="^p16-s09"></a>

## 09 실무 적용 ^p16-s09

**설계 문서의 첫 장에 적을 것**

- [ ] 품질 목표: 최신성, 정확성, 지연, 가용성을 **기능마다** 따로 적었나요?
- [ ] 숫자: 평소, 바쁠 때, 열 배일 때의 초당 요청과 저장량이 있나요? 가정을 표시했나요?
- [ ] 지금의 병목 하나를 이름과 증거로 말할 수 있나요?
- [ ] 캐시마다: 낡음의 최댓값, 비었을 때, 멈췄을 때, 개인 정보가 섞이는지
- [ ] 사실의 원본이 어디인지, 쓰기를 정하는 곳이 그 원본만 보는지
- [ ] 몰릴 때 포기할 순서
- [ ] 더한 것마다 뺄 조건과 돌볼 사람

**캐시에 거는 지표**

- 적중률
- DB로 간 조회의 수
- 낡음: 버전이나 만든 시각을 값에 함께 넣어 재요.
- 쫓겨난 항목의 수: 많으면 메모리가 모자란 거예요.

**Redis를 멈춰도 승인은 되어야 해요.** 캐시 호출에 짧은 시간 제한(예: 50ms)을 걸고, 실패하면 격벽 안에서 DB로 가요. 시간 제한이 없으면 느려진 Redis가 앱의 모든 요청을 붙잡아요.

**면접에서 시스템 설계를 물으면 부품부터 그리지 마세요**

1. 무엇이 틀리면 안 되고 무엇은 낡아도 되는지 물어요.
2. 양을 어림해요.
3. 가장 단순한 그림을 그려요.
4. 숫자로 첫 병목을 짚어요.
5. 하나씩 고치며 대가를 말해요.

<a id="^p16-s10"></a>

## 10 장애와 해결: Redis를 재시작했더니 대여가 멈췄어요 ^p16-s10

![Redis를 다시 켜서 캐시가 비자 지도의 DB 조회가 초당 14번에서 1,000번으로 뛰고, 같은 풀을 쓰던 승인이 1초를 기다린 흐름](assets/cs16_번진_길.svg)

**증상.** 새벽 2시 점검 때 Redis를 다시 켠 것은 괜찮았어요. 같은 일을 오후 6시에 했더니 1분 만에 승인의 p99가 치솟고 시간 초과가 쏟아져요. Redis는 멀쩡해요. (연습을 위해 꾸민 사례예요. 9ms와 1초는 [지도 몰림 실습](#^p16-s05-1)에서 본 값이에요.)

**원인 후보**

| 후보 | 맞다면 보일 것 | 확인 |
|---|---|---|
| 빈 캐시로 지도가 DB에 몰림 | 재시작 직후 지도 DB 조회가 수십 배, Redis 적중률이 0에서 오름 | DB의 쿼리 수, 적중률 |
| Redis 응답 지연을 앱이 끝없이 기다림 | 앱 스레드가 Redis 소켓에서 대기 | 스레드 덤프, Redis 호출 시간 |
| 승인 쿼리 자체가 느려짐 | 락 대기, 실행 계획 변화 | `pg_stat_activity`의 대기 이유 |
| 때마침 온 진짜 트래픽 | 지도 요청 수 자체가 증가 | 로드밸런서의 요청 수 |

**확인.** 요청 수는 어제와 같고, 지도의 DB 조회만 뛰었어요. 승인이 기다리는 곳은 락이 아니라 **앱의 연결 풀**이에요. 원인은 빈 캐시로 지도가 DB에 몰린 것이고, 풀을 함께 쓴 것이 불을 옮겼어요.

**긴급 완화.** 지도의 새로 고침 간격을 15초로 늘리고, 지도 DB 조회에 동시 5개의 제한을 걸어요. 넘치면 "잠시 뒤 다시"로 답해요. 1\~2분이면 캐시가 차요. 승인을 살리려고 DB를 키우는 것은 지금 할 일이 아니에요.

**근본 해결.** 연결을 지도와 승인으로 나눠요. 같은 칸은 한 번만 채우러 가게 해요. TTL에 무작위를 더해요. 재시작 절차에 "인기 있는 구역 먼저 데우기"를 넣어요.

**재검증.** 스테이징에서 평소 부하를 건 채 Redis를 비워요. 승인의 p99가 목표 안인지, 지도가 몇 초 만에 돌아오는지 재요. 이것을 분기마다 되풀이해요.

**배운 것.** "캐시가 죽어도 느려질 뿐"이라는 말은 **비워 보기 전에는 추측**이에요.

<a id="^p16-s11"></a>

## 11 다른 CS 분야와의 연결 ^p16-s11

- **컴퓨터 구조**: CPU 캐시와 같은 생각이에요. 가까운 곳에 두고, 낡음을 다루는 규칙이 필요해요. CPU는 하드웨어가 일관성을 지켜 주지만 우리 캐시는 우리가 지켜야 해요([02번 4.2 메모리 계층과 지역성](02-architecture.md#^p02-s04-2)).
- **자료구조**: 쫓아낼 것을 고르는 LRU, 고르게 나누는 해시가 여기서 쓰여요.
- **운영체제**: 줄 세우기와 우선순위는 스케줄러의 문제이기도 해요.
- **데이터베이스**: 유일 제약과 조건부 갱신이 마지막 문을 지켜요. 앞의 모든 층이 틀려도 여기서 막아요.
- **분산 시스템**: 캐시는 약속이 느슨한 복제본이에요. "얼마나 낡아도 되나"는 일관성 모델을 고르는 질문이에요.

**"B17이 확보됐다"를 두 층에서 보기**

![원본에서 B17이 확보되는 순간은 하나이고, 어떤 지도는 0.1초 뒤, 어떤 지도는 3초 뒤에 알게 되는 시간표](assets/cs16_사실과_소식.svg)

원본에서는 사실이고, 캐시들에서는 **소식**이에요. 소식이 늦어도 괜찮은 것은 정하는 일을 소식이 아니라 사실에 맡겼기 때문이에요.

<a id="^p16-s12"></a>

## 12 흔한 오해 ^p16-s12

**"캐시를 넣으면 정확성이 깨져요."**
- 그럴듯한 이유: 낡은 값을 보여 주니까요.
- 반례: 실습에서 낡은 지도를 보고 눌러도 두 번 승인은 0건이었어요.
- 정확한 표현: 캐시를 **보여 주는 데** 쓰면 낡을 뿐이에요. **정하는 데** 쓰면 깨져요.

**"적중률 99%면 캐시를 잘 쓰고 있어요."**
- 그럴듯한 이유: DB의 일이 백 분의 일이 됐어요.
- 반례: 적중률이 98%를 넘었는데 응답의 절반 이상이 낡아 있었어요. 비면 70배가 몰려요.
- 정확한 표현: 적중률, 낡음, 비었을 때의 부하를 함께 봐요.

**"무효화 이벤트가 있으니 TTL은 필요 없어요."**
- 그럴듯한 이유: 바뀔 때마다 지우니까요.
- 반례: 구독이 2초 끊긴 앱은 5초가 지나도 계속 틀렸어요.
- 정확한 표현: 알림은 빠르게, TTL은 틀림의 끝을 정해요.

**"트래픽이 많으면 샤딩을 해야 해요."**
- 그럴듯한 이유: 큰 회사들이 해요.
- 반례: 하루 20만 대여는 초당 11건이고, 지도는 캐시로 DB 조회가 구역 수에 묶여요.
- 정확한 표현: 샤딩은 **쓰기**가 한 대를 넘을 때, 다른 것을 다 한 뒤의 선택이에요.

**"복제본이 있으니 백업은 필요 없어요."**
- 그럴듯한 이유: 같은 데이터가 두 곳에 있어요.
- 반례: 조건을 빠뜨린 `DELETE`는 몇 초 안에 복제본에서도 지워져요.
- 정확한 표현: 복제는 서버가 죽는 것을, 백업은 데이터가 망가지는 것을 막아요.

<a id="^p16-s13"></a>

## 13 면접과 꼬리 질문 ^p16-s13

### Q16-01 로컬 캐시와 공유 캐시 고르기 (개념형)

앱 서버가 8대예요. 자주 읽는 지도 데이터를 앱 메모리에 둘지, Redis에 둘지 어떻게 정하겠어요? TTL과 무효화 이벤트는 각각 무엇을 책임지나요?

> [!success]- 30초 답변
> 로컬 캐시는 가장 빠르고 새 서버가 필요 없지만, 앱마다 따로 채워 DB 조회가 앱 수만큼 늘고 앱끼리 답이 다를 수 있습니다. 공유 캐시는 한 번만 채우고 답이 같지만, 네트워크를 한 번 다녀오고 멈추면 모두에게 영향을 줍니다. 8대이고 몇 초 낡아도 되는 지도라면 짧은 로컬 캐시부터 넣고, 채우는 조회가 DB에 부담이 될 때 공유 캐시를 더하겠습니다. TTL은 낡음의 최댓값을 약속하고, 무효화 이벤트는 그보다 빨리 맞추는 역할입니다. 이벤트는 사라질 수 있으니 TTL은 늘 함께 둡니다.

이어서 물을 만한 질문이에요.

- Redis가 멈추면 어떻게 되나요?
- 인기 있는 항목이 만료되는 순간은요?

심화 설명과 채점 기준은 [문제집의 Q16-01](../INTERVIEW.md#^q16-01)에 있어요.

### Q16-02 알림 하나가 사라졌어요 (추적형)

앱 4대가 로컬 캐시를 쓰고, 승인이 끝나면 Redis 발행·구독으로 캐시를 지워요. 앱 3의 구독이 2초 끊긴 사이에 마지막 자전거 B17이 승인됐어요. 이후 사용자가 보는 지도와 승인 결과를 순서대로 말해 보세요. TTL이 있을 때와 없을 때를 나눠서요.

> [!success]- 30초 답변
> 앱 0, 1, 2는 알림을 받아 0대로 바뀌고 앱 3은 계속 1대로 답합니다. 사용자는 어느 앱에 닿느냐에 따라 0대와 1대를 번갈아 봅니다. 발행·구독은 끊긴 동안의 메시지를 다시 주지 않으므로, TTL이 없으면 그 구역이 다시 바뀔 때까지 틀린 채로 남습니다. TTL이 3초면 늦어도 3초 뒤에는 맞습니다. 어느 쪽이든 앱 3의 지도를 보고 B17을 누르면 승인은 원본의 조건부 갱신으로 정하므로 409가 나오고, 두 번 승인되지는 않습니다.

이어서 물을 만한 질문이에요.

- Kafka나 Redis Streams로 바꾸면 TTL이 필요 없나요?
- 이 문제를 운영에서 어떻게 알아채나요?

심화 설명과 채점 기준은 [문제집의 Q16-02](../INTERVIEW.md#^q16-02)에 있어요.

### Q16-03 축제날 지도가 20배예요 (장애·설계형)

지도 조회가 초당 1,000건에서 20,000건으로, 승인은 11건에서 25건으로 늘 것으로 보여요. 지금은 앱 3대와 DB 한 대예요. 승인의 정확성과 p99 500ms를 지키면서 준비할 것을 순서대로 말하고, 하지 않을 것도 말해 보세요.

> [!success]- 30초 답변
> 지도와 승인의 약속을 나누는 것부터 합니다. 지도는 3초까지 낡아도 되고 승인은 원본으로만 정합니다. 지도 쿼리가 5ms면 20,000건은 연결 100개를 늘 쓰므로 병목은 지도의 DB 조회입니다. 먼저 승인 전용 연결을 떼어 지도가 넘쳐도 승인이 살게 하고, 1초 로컬 캐시를 넣습니다. 그러면 DB 조회가 사용자 수가 아니라 구역 수와 앱 수에 묶입니다. 새로 고침 간격을 서버가 늘릴 수 있게 하고, 실제 부하로 연습합니다. 샤딩은 하지 않습니다. 승인 25건은 한 대로 충분하기 때문입니다.

이어서 물을 만한 질문이에요.

- 앱을 3대에서 30대로 늘리면요?
- 준비가 됐는지는 어떻게 아나요?

심화 설명과 채점 기준은 [문제집의 Q16-03](../INTERVIEW.md#^q16-03)에 있어요.

<a id="^p16-s14"></a>

## 14 복습 문제와 해설 ^p16-s14

답을 먼저 적어 본 뒤에 풀이를 펼쳐요.

**1. 어림.** 하루 활성 사용자 50만 명, 한 명이 하루에 글 목록을 20번 열어요. 바쁜 한 시간에 하루의 15%가 몰려요. 초당 조회 수는? 한 번에 DB가 4ms 일하면 평균 몇 개의 연결이 바쁜가요?

> [!success]- 풀이
> `500,000 × 20 × 0.15 ÷ 3,600 ≈ 초당 417건`. 바쁜 연결은 `417 × 0.004 ≈ 1.7개`. 이 정도면 캐시 없이도 돼요. 숫자를 내 보기 전에 Redis를 그렸다면 순서가 바뀐 거예요.

**2. 낡음 계산.** CDN `s-maxage=2`, 공유 캐시 TTL 2초, 로컬 캐시 TTL 1초를 겹쳐 썼어요. 가장 낡은 응답은 몇 초 전 것일 수 있나요? 약속이 3초라면 무엇을 바꾸겠어요?

> [!success]- 풀이
> 층마다 만료 직전의 것을 받아 올 수 있으니 더해서 최대 5초예요. 약속을 넘어요. 층마다 1초로 줄이거나, 이 응답은 CDN에서 빼거나, 값에 만든 시각을 넣어 3초가 지난 것은 쓰지 않게 해요. 마지막 방법이 층이 늘어나도 안전해요.

**3. 경로 나누기.** 콘서트 좌석이에요. "남은 좌석 수 보기", "좌석 지도 보기", "좌석 확보", "예매 확인 메일" 네 기능의 최신성 기준과 답할 곳을 정하세요.

> [!success]- 풀이
> 예시예요. 남은 좌석 수는 5초쯤 낡아도 되니 캐시예요. 좌석 지도는 1\~2초, 짧은 캐시예요. **좌석 확보는 원본의 조건부 갱신이나 유일 제약**이에요. 메일은 커밋한 뒤 큐로 보내요. 좌석 지도에서 빈자리였는데 확보에 실패하면 `409`와 함께 그 자리의 새 상태를 돌려주면 헛걸음이 줄어요.

**4. 함정 찾기.** 팀원이 승인 표를 지역으로 해시해 조각 4개로 나누자고 해요. 하루 승인은 20만 건이에요. 무엇을 묻겠어요?

> [!success]- 풀이
> "초당 몇 건인가요?" 약 11건이면 한 대로 충분해요. 이어서 "지금 무엇이 느린가요?", "큰 지역 둘이 같은 조각에 가면요?"(실습에서는 한 조각이 49%), "조각을 넘는 통계는 어떻게 내나요?", "되돌릴 수 있나요?"를 물어요. 답이 "나중을 위해서"라면 나중의 신호를 정해 두고 지금은 하지 않아요.

**5. 유실.** 알림을 "많아야 한 번" 전달하는 방식으로 캐시를 지우고 TTL은 10분이에요. 앱 20대 중 1대의 연결이 하루에 한 번 5초쯤 끊겨요. 사용자에게 보이는 증상과, 가장 싼 고침은 무엇인가요?

> [!success]- 풀이
> 끊긴 5초 동안 바뀐 칸들이 그 앱에서만 최대 10분 낡아요. 사용자는 새로 고칠 때마다 20번 중 한 번꼴로 옛 값을 봐요. "가끔 이상해요"라는 신고로 와요. 가장 싼 고침은 TTL을 약속한 시간(예: 3초)으로 줄이는 것이에요. DB가 못 버티면 다시 구독할 때 캐시를 비우는 것을 더해요.

<a id="^p16-s15"></a>

## 15 핵심 요약과 근거 ^p16-s15

**내 말로 설명할 수 있어야 할 문장**

- 보여 주는 길과 정하는 길을 나누고, 길마다 최신성과 정확성을 따로 약속해요.
- 정하는 일은 원본에서만 해요. 캐시가 틀려도 두 번 승인되지 않아요.
- 숫자를 먼저 어림해요. 하루는 약 10만 초예요.
- 로컬 캐시의 채우기는 앱 수만큼, 공유 캐시는 한 번이에요.
- 알림은 빠르게, TTL은 틀림의 끝을 정해요.
- 자원을 나누지 않으면 한쪽의 몰림이 다른 쪽을 멈춰요.
- 캐시는 DB의 일을 사용자 수가 아니라 구역 수에 묶어요. 대신 비면 한꺼번에 돌아와요.
- 더하는 것마다 뺄 조건을 적어요.

**확인한 자료** (모두 2026-12-23에 확인)

| 자료 | 뒷받침하는 내용 |
|---|---|
| [Redis Pub/Sub](https://redis.io/docs/latest/develop/pubsub/) | 많아야 한 번 전달, 끊긴 동안의 메시지는 사라짐, Streams 대안 |
| [AWS, 캐시의 어려움과 전략](https://builder.aws.com/content/3K9TeXp6strMiJ4vhakpRD7BQWO/caching-challenges-and-strategies) | 로컬·외부 캐시의 단점, 캐시 중독, 두 가지 TTL, 요청 합치기 |
| [RFC 5861](https://www.rfc-editor.org/rfc/rfc5861.html) | `stale-while-revalidate`, `stale-if-error` |
| [PostgreSQL 18, 표 파티셔닝](https://www.postgresql.org/docs/18/ddl-partitioning.html) | 이점, 조각 버리기, 유일 제약의 제한 |
| [AWS, 가용성과 복구 목표](https://docs.aws.amazon.com/wellarchitected/latest/framework/rel-availability-and-recovery-objectives.html) | RTO, RPO, 가용성의 구분 |
| [Google SRE, 과부하 다루기](https://sre.google/sre-book/handling-overload/) | 중요도에 따른 거절, 싼 답, 거절의 비용 |

**직접 확인한 것.** 캐시 비교, 알림 유실, 동시 만료, 격벽, 샤딩 계산, 유량 제한은 실행한 결과예요. 모두 컴퓨터 한 대에서 쟀으니 네트워크 왕복이 실제보다 훨씬 짧아요. 앱과 DB가 떨어져 있으면 캐시의 지연 이득은 더 커져요. **확인하지 않은 것.** 실제 CDN의 동작, 여러 대로 나눈 Redis와 DB, 다른 지역으로의 복구예요. 돌멩이 서비스의 규모, 그리고 대안과 트레이드오프의 조건은 이 책의 가정과 판단이에요.

**다음 파트로 이어지는 질문.** 격벽을 세우고 나니 승인의 평균은 3ms예요. 그런데 어떤 사용자는 여전히 "2초 걸렸어요"라고 해요. 평균은 왜 그 사람을 숨길까요? [17번 성능 최적화 및 장애 대응](17-performance.md#^p17-s01)으로 이어져요.

**이동** [← 15 인프라 및 클라우드](15-infrastructure.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [17 성능 최적화 및 장애 대응 →](17-performance.md)
