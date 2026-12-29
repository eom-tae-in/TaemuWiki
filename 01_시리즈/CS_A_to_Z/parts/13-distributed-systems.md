---
title: 13. 분산 시스템
part: "13"
tags: [cs]
aliases: [분산 시스템, 부분 실패, 논리 시계, 복제, 쿼럼, 합의, Raft, CAP, 일관성 모델, 재시도, 백오프, 지터, 멱등성, 아웃박스, Saga, 분산 락, 펜싱 토큰]
checked: 2026-12-23
env: JDK 25, PostgreSQL 18 두 대, Docker
---

# 13 · 분산 시스템: 승인은 저장됐는데 장치의 확인 응답이 없다면 무슨 상태일까요?

**승인은 확정이고, 잠금장치는 "모름"이에요. 실패로 단정하지 말고 "모름"으로 저장한 뒤 같은 명령 번호로 다시 물어봐요.**

![승인 서버가 DB에 승인을 커밋한 것은 확정이고, 잠금장치에 보낸 열기 명령은 답이 사라져 결과를 모르는 상태인 그림](assets/cs13_확정과_모름.svg)

- 답이 없으면 성공도 실패도 아니라 "모름"이에요.
- 전달은 여러 번일 수 있어요. 번호를 기억해서 효과를 한 번으로 만들어요.
- 순서는 시각이 아니라 원인과 결과로 정해요.

**읽고 나면 할 수 있는 것**

- 답이 없을 때 가능한 경우를 나누고, 무엇을 다시 해도 안전한지 말할 수 있어요.
- 두 서버의 로그에 찍힌 시각만으로 순서를 정하면 안 되는 이유를 보여 줄 수 있어요.
- 복제, 쿼럼, 합의, CAP를 "연결이 끊겼을 때 무엇을 고르나"로 설명할 수 있어요.
- 아웃박스와 소비자 중복 제거를 함께 써서, 언제 죽어도 결과가 한 번인 흐름을 만들 수 있어요.
- 분산 락만으로 안전하지 않은 이유와 고치는 방법을 말할 수 있어요.

**이동** [← 12 정보보안](12-security.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [14 시스템 아키텍처 →](14-architecture.md)

## 이 파트의 목차

> [!note]- 펼치면 항목과 소절로 바로 갈 수 있어요
> - [01 정의와 등장 배경: 컴퓨터 두 대가 되면 무엇이 달라지나요?](#^p13-s01)
> - [02 선수 지식](#^p13-s02)
> - [03 기초 개념: 답이 없으면 상대가 죽은 걸까요?](#^p13-s03)
>   - [3.1 길이 끊기면 양쪽 다 상대가 죽은 줄 알아요](#^p13-s03-1) · 부분 실패
>   - [3.2 시간 제한은 그만 기다리겠다는 결정이에요](#^p13-s03-2) · 시간 제한과 실패 감지
>   - [3.3 서버마다 시계가 달라 시각으로 순서를 못 정해요](#^p13-s03-3) · 세 가지 시계
>   - [3.4 전달은 여러 번일 수 있고, 효과를 한 번으로 만들어요](#^p13-s03-4) · 전달 보장과 업무 효과
> - [04 핵심 개념: 답이 없으면 그냥 다시 보내면 될까요?](#^p13-s04)
>   - [4.1 메시지로 이어진 일만 순서가 있어요](#^p13-s04-1) · 순서와 인과관계
>   - [4.2 복제본은 조금 전의 진실을 말할 수 있어요](#^p13-s04-2) · 복제와 일관성 모델
>   - [4.3 과반수는 겹치니 결정이 하나뿐이에요](#^p13-s04-3) · 쿼럼·리더·합의
>   - [4.4 CAP는 끊겼을 때 멈출지 낡을지의 선택이에요](#^p13-s04-4) · CAP가 말하는 조건
>   - [4.5 재시도는 흩어서, 한 층에서만 해요](#^p13-s04-5) · 재시도·백오프·지터와 멱등성
>   - [4.6 보낼 것을 적어 두면 언제 죽어도 한 번이에요](#^p13-s04-6) · 아웃박스와 소비자 중복 제거
>   - [4.7 Saga의 보상은 롤백이 아니라 새로운 일이에요](#^p13-s04-7) · Saga·보상·분산 트랜잭션
> - [05 내부 동작 원리: 끊긴 뒤에는 어떤 기록을 믿어야 할까요? (완료 과제)](#^p13-s05)
>   - [5.1 커밋 직후 죽으면 발행기가 이어서 보내요](#^p13-s05-1) · 커밋 직후 발행 실패
>   - [5.2 확인이 사라지면 두 번 가지만 한 번만 세요](#^p13-s05-2) · 발행 후 확인 유실
>   - [5.3 열고 나서 답이 사라지면 같은 번호로 다시 물어요](#^p13-s05-3) · 장치 실행 후 응답 유실
>   - [5.4 승인과 장치 명령의 상태를 따로 적어요](#^p13-s05-4) · 가상 잠금장치의 상태도
> - [06 심화 개념: 락을 쥐고 있으면 안전할까요?](#^p13-s06)
>   - [6.1 분산 락은 멈춤을 막지 못해요](#^p13-s06-1) · 분산 락의 한계
>   - [6.2 Raft는 과반수에 복사된 것만 확정해요](#^p13-s06-2) · Raft로 보는 합의
> - [07 대안과 트레이드오프](#^p13-s07)
> - [08 코드와 실습](#^p13-s08)
> - [09 실무 적용](#^p13-s09)
> - [10 장애와 해결: 통계는 412건인데 승인은 409건이에요](#^p13-s10)
> - [11 다른 CS 분야와의 연결](#^p13-s11)
> - [12 흔한 오해](#^p13-s12)
> - [13 면접과 꼬리 질문](#^p13-s13)
> - [14 복습 문제와 해설](#^p13-s14)
> - [15 핵심 요약과 근거](#^p13-s15)

<a id="^p13-s01"></a>

## 01 정의와 등장 배경: 컴퓨터 두 대가 되면 무엇이 달라지나요? ^p13-s01

### 다른 컴퓨터를 부르면 "답 없음"이 하나 더 생겨요

![명령이 가다 사라졌거나, 열고 나서 답이 사라졌거나, 아직 처리 중이거나, 장치가 꺼져 있어도 서버가 보는 것은 답 없음 하나인 그림](assets/cs13_똑같은_답_없음.svg)

메서드를 부르면 값이 오거나 예외가 와요. 다른 컴퓨터를 부르면 **아무것도 안 올 수도** 있어요. 기다린다고 네 경우가 구분되지 않아요.

### 여러 대가 되면 셋을 잃어요

**분산 시스템(distributed system)은** 네트워크로만 이야기하는 여러 컴퓨터가 하나의 일을 하는 것이에요.

| 없어지는 것 | 그래서 해야 하는 일 |
|---|---|
| 함께 쓰는 메모리 | 상태를 복사해요 |
| 함께 쓰는 시계 | 순서를 만들어요 |
| 함께 죽는 것 | 반쯤 성공한 상태를 다뤄요 |

**그래도 나누는 이유는 셋이에요.** 한 대가 죽어도 계속하려고, 한 대로 감당할 수 없어서, 자전거의 잠금장치처럼 처음부터 떨어져 있어서예요. 이유가 없다면 나누지 않는 것이 가장 좋은 분산 설계예요.

<a id="^p13-s02"></a>

## 02 선수 지식 ^p13-s02

| 필요한 것 | 짧은 복습 | 돌아갈 곳 |
|---|---|---|
| 응답 유실의 네 가지 사실 | 요청 도착, 커밋, 응답 출발, 응답 도착은 따로예요 | [06번 5.4 사라진 응답을 네 가지 사실로 나누기](06-networking.md#^p06-s05-4) |
| 트랜잭션 | 한 DB 안에서는 모두 되거나 모두 안 돼요 | [07번 4.1 트랜잭션과 ACID](07-databases.md#^p07-s04-1) |
| 멱등 키 | 같은 부탁인지 알아보는 번호예요 | [00번 5.3 타임아웃 뒤에 가능한 세 가지](00-overview.md#^p00-s05-3) |
| 단조 시계 | 걸린 시간은 벽시계로 재지 않아요 | [01번 4.5 시각, 시간대, 시간의 길이](01-foundations.md#^p01-s04-5) |
| 잠금의 범위 | JVM 락은 그 JVM 안에서만 통해요 | [11번 4.5 보호 장치마다 다른 범위](11-concurrency.md#^p11-s04-5) |

**진단 질문**

- 서버 두 대의 로그를 시각순으로 합치면 사건의 순서를 알 수 있을까요? [13번 3.3 세 가지 시계](13-distributed-systems.md#^p13-s03-3)에서 반례를 봐요.
- 메시지 브로커가 "정확히 한 번"을 지원하면 통계도 한 번만 늘어날까요? [13번 3.4 전달 보장과 업무 효과](13-distributed-systems.md#^p13-s03-4)에서 확인해요.

<a id="^p13-s03"></a>

## 03 기초 개념: 답이 없으면 상대가 죽은 걸까요? ^p13-s03

**알 수 없어요. 일부만 된 채로 계속 돌아갈 수 있어서, 언제까지 기다릴지는 우리가 정해요.**

![한 대에서는 전원이 나가면 모두 함께 멈추지만, 여러 대에서는 DB는 커밋했는데 이벤트는 나가지 않은 채로 계속 돌아가는 비교](assets/cs13_반만_된_채로.svg)

- 시간 제한은 사실의 발견이 아니라 그만 기다리겠다는 결정이에요.
- 서로 다른 서버의 시각으로 순서를 정하지 않아요.
- 보내는 쪽은 잃거나 겹치거나 둘 중 하나를 골라요.

<a id="^p13-s03-1"></a>

### 3.1 길이 끊기면 양쪽 다 상대가 죽은 줄 알아요 ^p13-s03-1

![컴퓨터들이 두 무리로 갈라져 양쪽 모두 살아 있으면서 상대가 죽었다고 생각하는 그림](assets/cs13_서로_죽은_줄.svg)

**부분 실패(partial failure)는** 일부만 되고 일부는 안 된 상태예요.

**네트워크 분할(network partition)은** 컴퓨터들이 두 무리로 갈라져 서로 이야기하지 못하는 거예요. 케이블 하나, 잘못된 방화벽 규칙 하나로 생겨요.

**죽은 것, 길이 끊긴 것, 아주 느린 것(예: GC로 2초 멈춤)은** 밖에서 구분할 수 없어요.

<a id="^p13-s03-2"></a>

### 3.2 시간 제한은 그만 기다리겠다는 결정이에요 ^p13-s03-2

![느린 상대가 0.8초에 답하는데 제한이 0.3초면 죽었다고 오해하고, 죽은 상대에 제한이 3초면 3초를 모두 기다리는 예시 시간표](assets/cs13_짧은_제한과_긴_제한.svg)

**시간 제한(timeout)은** "이만큼 답이 없으면 죽은 것으로 친다"는 약속이에요. 상대가 정말 죽었는지 알아낸 것은 아니에요. (그림의 시간은 예로 든 값이에요.)

**상대의 평소 응답 시간을 재서 정해요.** [Amazon의 글](https://builder.aws.com/content/3EumjoZascWd1oZiEgL8ORlv3qE/timeouts-retries-and-backoff-with-jitter)은 "오해해도 괜찮은 비율"을 먼저 고르고 그 백분위를 출발점으로 삼는다고 해요. 천 번에 한 번 오해해도 된다면 p99.9예요. 그리고 **바깥이 안쪽보다 길어야** 해요([06번 네트워크](06-networking.md#^p06-s09)).

**신호가 끊겼다고 상대가 일을 멈췄다는 뜻은 아니에요.** 살았는지 확인하려고 주기적으로 보내는 신호를 하트비트(heartbeat)라고 해요. 이 오해가 [13번 6.1 분산 락의 한계](13-distributed-systems.md#^p13-s06-1)의 사고를 만들어요.

<a id="^p13-s03-3"></a>

### 3.3 서버마다 시계가 달라 시각으로 순서를 못 정해요 ^p13-s03-3

![실제로는 승인이 커밋되고 30ms 뒤에 잠금이 열렸지만, 장치 서버의 시계가 120ms 느려서 로그에는 90ms 먼저 열린 것으로 찍히는 비교](assets/cs13_승인보다_먼저_열림.svg)

| 시계 | 답하는 질문 | 하지 못하는 것 |
|---|---|---|
| 벽시계(물리 시계) | 지금 몇 시? | 컴퓨터마다 조금씩 틀려요. 맞추느라 뒤로 가기도 해요 |
| 단조 시계 | 얼마나 걸렸나? | 다른 컴퓨터와 비교 못 해요 |
| 논리 시계 | 무엇이 무엇보다 먼저인가? | 몇 시인지, 얼마나 걸렸는지 몰라요 |

장치 서버의 벽시계가 120ms 느리다고 넣은 모의실험이에요.

> [!quote]- 코드와 실제 출력 전체: 세 시계로 줄 세우기
> ```java title="labs/13/Clocks.java"
> import java.util.*;
>
> /** 서버 세 대가 같은 승인에 대해 남긴 기록을, 벽시계와 논리 시계로 각각 줄 세워 봐요. 시계 오차는 일부러 넣은 값이에요. */
> public class Clocks {
>     record Event(String node, String what, int realMs, int wallMs, int lamport, int[] vector) {}
>
>     static class Node {
>         final String name; final int index, skewMs;                 // 이 컴퓨터의 벽시계가 틀린 정도
>         int lamport; final int[] vector = new int[3];
>         Node(String name, int index, int skewMs) { this.name = name; this.index = index; this.skewMs = skewMs; }
>
>         Event act(String what, int realMs, Event cause) {           // cause: 이 일을 일으킨 메시지. 없으면 null
>             if (cause != null) {
>                 lamport = Math.max(lamport, cause.lamport());
>                 for (int i = 0; i < 3; i++) vector[i] = Math.max(vector[i], cause.vector()[i]);
>             }
>             lamport++;
>             vector[index]++;
>             return new Event(name, what, realMs, realMs + skewMs, lamport, vector.clone());
>         }
>     }
>
>     static String relation(Event a, Event b) {
>         boolean le = true, ge = true;
>         for (int i = 0; i < 3; i++) { le &= a.vector()[i] <= b.vector()[i]; ge &= a.vector()[i] >= b.vector()[i]; }
>         return le ? "앞이 먼저" : ge ? "뒤가 먼저" : "서로 모름(동시)";
>     }
>
>     public static void main(String[] args) {
>         Node server = new Node("승인 서버", 0, 0), device = new Node("장치 서버", 1, -120), stats = new Node("통계 서버", 2, +40);
>         Event commit = server.act("승인 커밋", 0, null);
>         Event open = device.act("잠금 열림", 30, commit);           // 승인 때문에 일어난 일인데 시계가 120ms 느려요
>         Event report = stats.act("집계 시작", 35, null);            // 승인과 아무 상관이 없는 일
>         Event ack = server.act("열림 확인 받음", 60, open);
>         List<Event> all = new ArrayList<>(List.of(commit, open, report, ack));
>
>         System.out.println("벽시계로 줄 세우기");
>         all.sort(Comparator.comparingInt(Event::wallMs));
>         for (Event e : all) System.out.printf("  %4dms  %s: %s%n", e.wallMs(), e.node(), e.what());
>         System.out.println("램포트 시계로 줄 세우기");
>         all.sort(Comparator.comparingInt(Event::lamport).thenComparing(Event::node));
>         for (Event e : all) System.out.printf("  %d  %s: %s%n", e.lamport(), e.node(), e.what());
>         System.out.println("벡터 시계로 두 일의 관계 묻기");
>         for (Event[] p : new Event[][] {{commit, open}, {open, ack}, {commit, report}, {open, report}})
>             System.out.printf("  %s %s / %s %s → %s%n", p[0].what(), Arrays.toString(p[0].vector()), p[1].what(), Arrays.toString(p[1].vector()), relation(p[0], p[1]));
>     }
> }
> ```
>
> ```text title="labs/13/Clocks.out"
> 벽시계로 줄 세우기
>    -90ms  장치 서버: 잠금 열림
>      0ms  승인 서버: 승인 커밋
>     60ms  승인 서버: 열림 확인 받음
>     75ms  통계 서버: 집계 시작
> 램포트 시계로 줄 세우기
>   1  승인 서버: 승인 커밋
>   1  통계 서버: 집계 시작
>   2  장치 서버: 잠금 열림
>   3  승인 서버: 열림 확인 받음
> 벡터 시계로 두 일의 관계 묻기
>   승인 커밋 [1, 0, 0] / 잠금 열림 [1, 1, 0] → 앞이 먼저
>   잠금 열림 [1, 1, 0] / 열림 확인 받음 [2, 1, 0] → 앞이 먼저
>   승인 커밋 [1, 0, 0] / 집계 시작 [0, 0, 1] → 서로 모름(동시)
>   잠금 열림 [1, 1, 0] / 집계 시작 [0, 0, 1] → 서로 모름(동시)
> ```

이 로그만 보면 "승인 없이 열렸다, 해킹이다"라고 결론 내릴 수도 있어요. 서로 다른 서버의 시각은 **"대략 언제쯤"** 을 찾는 데만 쓰고, 순서는 원인과 결과로 정해요. Pod와 DB의 시각도 마찬가지예요.

<a id="^p13-s03-4"></a>

### 3.4 전달은 여러 번일 수 있고, 효과를 한 번으로 만들어요 ^p13-s03-4

![확인을 못 받았을 때 다시 보내지 않으면 명령이 가지 않은 경우에 잃고, 다시 보내면 이미 간 경우에 두 번 도착하는 비교](assets/cs13_잃거나_겹치거나.svg)

| 약속 | 방법 | 생기는 일 |
|---|---|---|
| 최대 한 번(at most once) | 보내고 잊어요 | 잃을 수 있어요 |
| 적어도 한 번(at least once) | 확인을 받을 때까지 다시 보내요 | **중복될 수 있어요** |
| 정확히 한 번(exactly once) | 정해진 범위 안에서만 | 범위 밖은 스스로 막아야 해요 |

**"정확히 한 번"은 범위가 있는 말이에요.** [Kafka 문서](https://kafka.apache.org/42/design/design/)는 Kafka 안에서 읽고 쓰는 처리에는 이를 지원하지만, **다른 시스템에 쓸 때는 그 시스템의 협조가 필요하다**고 하고, 읽은 위치를 결과와 **같은 곳에** 저장하는 방법을 권해요. 우리 통계 표는 Kafka 밖에 있으니 그 약속 밖이에요.

<a id="^p13-s04"></a>

## 04 핵심 개념: 답이 없으면 그냥 다시 보내면 될까요? ^p13-s04

**두 번 해도 효과가 한 번일 때만요. 번호를 붙이고, 받는 쪽이 그 번호를 기억해야 해요.**

![e-R1 이벤트가 두 번 도착해도 받는 쪽이 번호를 기억해 두 번째를 무시하고 통계는 1만 늘어나는 그림](assets/cs13_같은_번호면_한_번.svg)

- 과반수 두 무리는 반드시 겹쳐요. 그래서 확정된 답이 하나예요.
- 보낼 것을 같은 DB에 적으면 언제 죽어도 잃지 않아요.
- "모름"에는 보상하지 않아요. 알아낸 다음에 해요.

<a id="^p13-s04-1"></a>

### 4.1 메시지로 이어진 일만 순서가 있어요 ^p13-s04-1

![승인 커밋에서 잠금 열림, 잠금 열림에서 확인 받음으로 메시지가 이어져 순서가 정해지고, 통계 서버의 집계 시작은 어디와도 이어지지 않아 동시인 그림](assets/cs13_메시지로_이어진_순서.svg)

분산 시스템에서 "먼저"는 시각이 아니라 **영향을 줄 수 있었는가**예요. 1978년에 램포트가 정리한 [먼저 일어남(happened before)](https://amturing.acm.org/p558-lamport.pdf)이에요.

- 같은 컴퓨터에서 앞에 한 일은 뒤의 일보다 먼저예요.
- 메시지를 보낸 일은 받은 일보다 먼저예요.
- 이어져요. A가 B보다, B가 C보다 먼저면 A가 C보다 먼저예요.

[11번의 happens-before](11-concurrency.md#^p11-s04-1)와 같은 생각이에요. 메모리가 메시지로 바뀌었을 뿐이에요.

**이어지지 않으면 동시(concurrent)예요.** 같은 시각이라는 뜻이 아니라 서로 영향을 줄 수 없었다는 뜻이에요.

**코드: 메시지를 받으면 상대의 숫자보다 크게 올리기**

```java title="labs/13/Clocks.java#rules"
Event act(String what, int realMs, Event cause) {           // cause: 이 일을 일으킨 메시지. 없으면 null
    if (cause != null) {
        lamport = Math.max(lamport, cause.lamport());
        for (int i = 0; i < 3; i++) vector[i] = Math.max(vector[i], cause.vector()[i]);
    }
    lamport++;
    vector[index]++;
    return new Event(name, what, realMs, realMs + skewMs, lamport, vector.clone());
}
```

**램포트 시계(`lamport`)는** 숫자 하나예요. 원인은 언제나 결과보다 작지만, 숫자가 작다고 원인인 것은 아니에요. 승인 커밋과 집계 시작은 둘 다 1인데 아무 관계가 없어요.

**벡터 시계(`vector`)는** 컴퓨터마다 한 칸씩 가진 숫자 묶음이에요. 모든 칸이 작거나 같으면 먼저이고, 섞여 있으면 동시예요. "관계없음"까지 알아내는 대신 컴퓨터 수만큼 커져요.

**실무에서는 자전거마다 1씩 늘어나는 `version`이 같은 역할을 해요.** "버전 8의 열기"가 "버전 9의 잠그기"보다 늦게 도착하면 버려요. 줄을 세울 범위를 자전거 한 대로 좁혀서, 온 세상의 순서를 정하지 않아도 되게 한 거예요.

<a id="^p13-s04-2"></a>

### 4.2 복제본은 조금 전의 진실을 말할 수 있어요 ^p13-s04-2

![주 서버는 HELD, 아직 따라오지 못한 복제본은 AVAILABLE이라고 답하고 따라온 뒤에는 복제본도 HELD가 되는 그림](assets/cs13_같은_순간_두_답.svg)

**복제(replication)는** 같은 자료를 여러 컴퓨터에 두는 거예요. 한 대가 죽어도 되고, 읽기를 나눌 수 있어요. 대가는 **어느 순간 서로 다를 수 있다**는 거예요.

PostgreSQL 두 대를 띄워 확인했어요. 쓰기는 주 서버만 받고 복제본은 따라와요. 잠시 다른 것은 고장이 아니에요.

> [!quote]- 명령과 실제 출력 전체: PostgreSQL 두 대의 복제와 끊김
> ```bash title="labs/13/replica.sh"
> #!/usr/bin/env bash
> # PostgreSQL 두 대(주 서버와 복제본)를 띄워, 복제 지연과 "복제본이 안 보일 때의 선택"을 봐요. 끝나면 컨테이너와 네트워크를 지워요.
> set -euo pipefail
> NET=rep13; P=rep13-primary; R=rep13-replica
> clean() { docker rm -f $P $R >/dev/null 2>&1 || true; docker network rm $NET >/dev/null 2>&1 || true; }
> trap clean EXIT; clean
> docker network create $NET >/dev/null
> docker run -d --name $P --network $NET -e POSTGRES_PASSWORD=lab -e POSTGRES_HOST_AUTH_METHOD=trust postgres:18 >/dev/null
> sql() { docker exec "$1" psql -U postgres -Atq -c "$2" 2>&1; }
> wait_for() { for _ in $(seq 100); do [ "$(sql "$1" "$2" 2>/dev/null || true)" = "$3" ] && return; sleep 0.2; done; echo "기다리다 포기: $2"; exit 1; }
> wait_for $P "select 1" 1; sleep 1; wait_for $P "select 1" 1
> docker exec $P bash -c 'echo "host replication all all trust" >> $PGDATA/pg_hba.conf'; sql $P "select pg_reload_conf()" >/dev/null
> docker run -d --name $R --network $NET --entrypoint bash postgres:18 -c "
>   mkdir -p /tmp/data && chown postgres /tmp/data && chmod 700 /tmp/data
>   gosu postgres pg_basebackup -h $P -U postgres -D /tmp/data -R -X stream
>   exec gosu postgres postgres -D /tmp/data -c cluster_name=replica" >/dev/null
> wait_for $R "select pg_is_in_recovery()" t
> wait_for $P "select count(*) from pg_stat_replication where state = 'streaming'" 1
> sql $P "create table bike (bike_id text primary key, status text); insert into bike values ('B17', 'AVAILABLE')"
> wait_for $R "select status from bike" AVAILABLE
>
> echo "[복제 지연] 비동기 복제. 복제본이 따라오기를 잠시 멈추고, 주 서버에 승인"
> sql $R "select pg_wal_replay_pause()" >/dev/null; wait_for $R "select pg_get_wal_replay_pause_state()" paused
> sql $P "update bike set status = 'HELD'"
> echo "  주 서버: $(sql $P "select status from bike")   복제본: $(sql $R "select status from bike")"
> sql $R "select pg_wal_replay_resume()" >/dev/null; wait_for $R "select status from bike" HELD
> echo "  따라온 뒤 복제본: $(sql $R "select status from bike")"
>
> echo "[비동기로 끊김] 복제본과의 연결을 끊고 승인. 기다리지 않는 설정"
> docker network disconnect $NET $R
> echo "  $(sql $P "update bike set status = 'AVAILABLE' returning '커밋됨: ' || status")"
> docker network connect $NET $R; wait_for $R "select status from bike" AVAILABLE
>
> echo "[동기로 끊김] 연결을 끊고 승인. 복제본의 확인을 기다리는 설정"
> sql $P "alter system set synchronous_standby_names = 'replica'" ; sql $P "select pg_reload_conf()" >/dev/null
> wait_for $P "select sync_state from pg_stat_replication" sync
> docker network disconnect $NET $R
> docker exec -e PGAPPNAME=approve $P psql -U postgres -Atq -c "update bike set status = 'HELD'" > /tmp/rep13.out 2>&1 & waiting=$!
> sleep 3
> echo "  3초 뒤 승인하는 쪽의 상태: $(sql $P "select wait_event_type || '/' || wait_event from pg_stat_activity where application_name = 'approve'")"
> echo "  그동안 다른 사람이 본 값: $(sql $P "select status from bike")"
> sql $P "select pg_cancel_backend(pid) from pg_stat_activity where application_name = 'approve'" >/dev/null; wait $waiting || true
> echo "  기다리다 취소하면:"; sed 's/^/    /' /tmp/rep13.out; rm -f /tmp/rep13.out
> echo "  취소한 뒤의 값: $(sql $P "select status from bike")"
> ```
>
> ```text title="labs/13/replica.out"
> [복제 지연] 비동기 복제. 복제본이 따라오기를 잠시 멈추고, 주 서버에 승인
>   주 서버: HELD   복제본: AVAILABLE
>   따라온 뒤 복제본: HELD
> [비동기로 끊김] 복제본과의 연결을 끊고 승인. 기다리지 않는 설정
>   커밋됨: AVAILABLE
> [동기로 끊김] 연결을 끊고 승인. 복제본의 확인을 기다리는 설정
>   3초 뒤 승인하는 쪽의 상태: IPC/SyncRep
>   그동안 다른 사람이 본 값: AVAILABLE
>   기다리다 취소하면:
>     WARNING:  canceling wait for synchronous replication due to user request
>     DETAIL:  The transaction has already committed locally, but might not have been replicated to the standby.
>   취소한 뒤의 값: HELD
> ```

얼마나 어긋나도 되는지에 대한 약속을 **일관성 모델(consistency model)이라고** 해요.

| 약속 | 뜻 | 대여 예 |
|---|---|---|
| 선형성(linearizability) | 사본이 하나뿐인 것처럼 보임. 끝난 쓰기는 모두에게 보임 | "이 자전거가 지금 비었나"를 판단 |
| 내가 쓴 것 읽기(read your writes) | 적어도 **나는** 내가 쓴 것을 봄 | 승인 직후의 "내 대여" 화면 |
| 단조 읽기(monotonic reads) | 한 번 본 것보다 옛것을 다시 보지 않음 | 새로고침했더니 상태가 되돌아가지 않기 |
| 결국 같아짐(eventual consistency) | 쓰기가 멈추면 언젠가 같아짐 | 지도의 자전거 수 |

**좋고 나쁨이 아니라 필요한 만큼 골라요.** 지도는 5초 전이어도 괜찮아요. 승인은 주 서버에서 조건부 갱신으로 판단하니 지도가 낡아도 두 번 나가지 않아요. "결국"이 언제인지는 아무도 약속하지 않으니, 지연을 재서 알림을 걸어요.

<a id="^p13-s04-3"></a>

### 4.3 과반수는 겹치니 결정이 하나뿐이에요 ^p13-s04-3

![복제본 셋 중 둘에 쓰고 둘을 읽으면 적어도 하나가 겹쳐 새 값을 만나지만, 하나에 쓰고 하나를 읽으면 겹치지 않아 옛 값만 볼 수 있는 비교](assets/cs13_둘씩이면_겹쳐요.svg)

**쿼럼(quorum)은** "이만큼이 찬성하면 전체의 결정으로 친다"는 수예요. 복제본 N개 중 W개에 쓰고 R개를 읽을 때, `W + R > N`이면 두 무리가 반드시 겹쳐서 읽은 것 중에 최신이 있어요.

> [!quote]- 코드와 실제 출력 전체: 가능한 조합을 모두 세기
> ```java title="labs/13/Quorum.java"
> import java.util.*;
>
> /** 복제본 N개 중 W개에 쓰고 R개를 읽을 때, 읽은 것 중에 최신 값이 하나도 없는 경우를 모두 세어 봐요. */
> public class Quorum {
>     public static void main(String[] args) {
>         for (int[] c : new int[][] {{3, 1, 1}, {3, 2, 1}, {3, 2, 2}, {3, 3, 1}, {5, 3, 3}, {5, 2, 3}}) {
>             int n = c[0], w = c[1], r = c[2], all = 0, stale = 0;
>             for (int ws = 0; ws < 1 << n; ws++) if (Integer.bitCount(ws) == w)
>                 for (int rs = 0; rs < 1 << n; rs++) if (Integer.bitCount(rs) == r) { all++; if ((ws & rs) == 0) stale++; }
>             System.out.printf("N=%d W=%d R=%d  W+R %s N  옛 값만 읽는 조합 %3d / %3d  쓰기는 %d대, 읽기는 %d대가 죽어도 가능%n",
>                 n, w, r, w + r > n ? "> " : "<=", stale, all, n - w, n - r);
>         }
>     }
> }
> ```
>
> ```text title="labs/13/Quorum.out"
> N=3 W=1 R=1  W+R <= N  옛 값만 읽는 조합   6 /   9  쓰기는 2대, 읽기는 2대가 죽어도 가능
> N=3 W=2 R=1  W+R <= N  옛 값만 읽는 조합   3 /   9  쓰기는 1대, 읽기는 2대가 죽어도 가능
> N=3 W=2 R=2  W+R >  N  옛 값만 읽는 조합   0 /   9  쓰기는 1대, 읽기는 1대가 죽어도 가능
> N=3 W=3 R=1  W+R >  N  옛 값만 읽는 조합   0 /   3  쓰기는 0대, 읽기는 2대가 죽어도 가능
> N=5 W=3 R=3  W+R >  N  옛 값만 읽는 조합   0 / 100  쓰기는 2대, 읽기는 2대가 죽어도 가능
> N=5 W=2 R=3  W+R <= N  옛 값만 읽는 조합  10 / 100  쓰기는 3대, 읽기는 2대가 죽어도 가능
> ```

**대신 `W=2`면 두 대가 죽었을 때 쓰지 못해요.** 그리고 겹치는 것만으로 선형성이 되지는 않아요. 동시에 쓰는 중이거나 일부만 써진 경우를 다루는 규칙이 더 필요해요.

**리더(leader)는** 쓰기의 순서를 혼자 정하는 서버예요. 리더가 죽으면 다음을 뽑아야 하는데, 갈라진 양쪽이 저마다 리더를 뽑으면 같은 자전거가 두 번 나가요(스플릿 브레인).

**합의(consensus)는** 일부가 죽거나 늦어도 **모두가 같은 하나의 값을 정하고 뒤집지 않는** 거예요. 다섯 대 중 과반수는 셋이고, 셋짜리 무리는 둘이 동시에 있을 수 없어요. 과정은 [13번 6.2 Raft로 보는 합의](13-distributed-systems.md#^p13-s06-2)에 있어요. 직접 만들 일은 거의 없어요. etcd, ZooKeeper, 클라우드의 관리형 DB가 안에서 하고 있어요. 그래도 세 대 중 두 대가 죽으면 왜 멈추는지는 여기서 나와요.

<a id="^p13-s04-4"></a>

### 4.4 CAP는 끊겼을 때 멈출지 낡을지의 선택이에요 ^p13-s04-4

![복제본과 끊긴 채 승인했을 때 비동기는 바로 커밋되고, 동기는 3초 뒤에도 기다리며, 기다리다 취소해도 값은 HELD로 바뀐 결과](assets/cs13_끊겼을_때의_선택.svg)

**"셋 중 둘을 고르라"는 오해를 만드는 말이에요.** CAP의 정확한 뜻은 이래요. 망이 갈라져 있는 동안, 모든 요청에 답하면서(A) 언제나 최신인 하나처럼(C) 보이는 것은 불가능해요. 여기서 C는 선형성이고 트랜잭션 ACID의 C와 다른 말이에요.

갈라짐(P)은 고르는 것이 아니라 **일어나는 일**이에요. 그러니 고르는 것은 갈라졌을 때의 행동이에요.

| | 비동기로 둠 | 동기로 둠 |
|---|---|---|
| 얻는 것 | 계속 빌릴 수 있음 | 주 서버가 사라져도 승인은 남음 |
| 잃는 것 | 주 서버가 사라지면 **방금 승인도 사라짐** | 그동안 아무도 못 빌림 |

**기다리다 취소해도 이미 된 것일 수 있어요.** DB는 "여기에는 커밋됐지만 복제본에는 안 갔을 수 있다"고 경고했어요. "모름"은 DB 안에서도 생겨요.

**갈라지지 않은 평소에도 선택은 있어요.** 복제본의 확인을 기다리면 느리고, 안 기다리면 어긋나요. 매일 치르는 비용은 이쪽이에요.

**시스템 하나에 이름표 하나를 붙이지 마세요.** "우리는 AP예요"가 아니라 일마다 정해요. 승인은 멈추더라도 정확하게, 지도는 낡더라도 보이게요.

<a id="^p13-s04-5"></a>

### 4.5 재시도는 흩어서, 한 층에서만 해요 ^p13-s04-5

![서버가 살아난 뒤 0.1초에 몰린 최대 요청 수. 바로 다시, 1초마다, 두 배씩 늘리기는 1,000건이고 무작위를 섞으면 82건으로 한도 100건 안에 들어온 막대그래프](assets/cs13_무작위로_흩기.svg)

**다시 보내기 전에 세 가지를 물어요.**

- **다시 해도 되나요?** 두 번 해도 효과가 한 번이어야 해요. 아니면 멱등 키를 붙여요.
- **다시 하면 나아지나요?** `409 BIKE_UNAVAILABLE`은 백 번 보내도 같아요. 연결 끊김, `503`, 시간 초과만 다시 해요.
- **모두가 다시 하면 어떻게 되나요?** 여기서 사고가 커져요.

그림은 서버가 2초 멈췄다 살아났을 때 손님 1,000명이 재시도하는 모의실험이에요. 서버는 0.1초에 100건을 처리해요.

> [!quote]- 코드와 실제 출력 전체: 다섯 가지 재시도 방법
> ```java title="labs/13/Backoff.java"
> import java.util.*;
>
> /** 서버가 2초 동안 멈췄다가 살아났을 때, 손님 1,000명의 재시도 방법에 따라 서버가 받는 요청이 어떻게 달라지는지 계산해요. 모의실험이에요. */
> public class Backoff {
>     static final int CLIENTS = 1000, CAPACITY = 100, STEP_MS = 100, DOWN_UNTIL = 2000;   // 0.1초에 100건까지 처리
>
>     interface Wait { int ms(int attempt, Random r); }
>
>     static void run(String name, Wait wait, int maxAttempts) {
>         Random random = new Random(7);
>         TreeMap<Integer, Integer> none = new TreeMap<>();
>         PriorityQueue<int[]> queue = new PriorityQueue<>(Comparator.comparingInt(a -> a[0]));   // {시각, 몇 번째 시도}
>         for (int i = 0; i < CLIENTS; i++) queue.add(new int[] {random.nextInt(100), 1});
>         int sent = 0, peakAfter = 0, done = 0, gaveUp = 0, last = 0;
>         for (int now = 0; !queue.isEmpty(); now += STEP_MS) {
>             int arrived = 0, served = 0;
>             List<int[]> again = new ArrayList<>();
>             while (!queue.isEmpty() && queue.peek()[0] < now + STEP_MS) {
>                 int[] c = queue.poll();
>                 arrived++; sent++;
>                 if (now >= DOWN_UNTIL && served < CAPACITY) { served++; done++; last = now; }
>                 else if (c[1] == maxAttempts) gaveUp++;
>                 else again.add(new int[] {now + STEP_MS + wait.ms(c[1], random), c[1] + 1});
>             }
>             queue.addAll(again);
>             if (now >= DOWN_UNTIL) peakAfter = Math.max(peakAfter, arrived);
>         }
>         System.out.printf("%-28s 보낸 요청 %,6d  살아난 뒤 0.1초 최대 %,5d (한도 %d)  성공 %,5d  포기 %d  마지막 성공 %.1f초%n",
>             name, sent, peakAfter, CAPACITY, done, gaveUp, last / 1000.0);
>     }
>
>     public static void main(String[] args) {
>         int base = 100, cap = 5000;
>         run("바로 다시", (n, r) -> 0, 1000);
>         run("1초마다", (n, r) -> 1000, 1000);
>         run("두 배씩 늘리기", (n, r) -> Math.min(cap, base << Math.min(n, 10)), 1000);
>         run("두 배 + 무작위(지터)", (n, r) -> r.nextInt(Math.min(cap, base << Math.min(n, 10)) + 1), 1000);
>         run("두 배 + 무작위, 4번까지", (n, r) -> r.nextInt(Math.min(cap, base << Math.min(n, 10)) + 1), 4);
>     }
> }
> ```
>
> ```text title="labs/13/Backoff.out"
> 바로 다시                        보낸 요청 25,500  살아난 뒤 0.1초 최대 1,000 (한도 100)  성공 1,000  포기 0  마지막 성공 2.9초
> 1초마다                         보낸 요청  7,500  살아난 뒤 0.1초 최대 1,000 (한도 100)  성공 1,000  포기 0  마지막 성공 12.1초
> 두 배씩 늘리기                     보낸 요청  9,500  살아난 뒤 0.1초 최대 1,000 (한도 100)  성공 1,000  포기 0  마지막 성공 47.5초
> 두 배 + 무작위(지터)                보낸 요청  5,782  살아난 뒤 0.1초 최대    82 (한도 100)  성공 1,000  포기 0  마지막 성공 6.7초
> 두 배 + 무작위, 4번까지              보낸 요청  4,000  살아난 뒤 0.1초 최대     0 (한도 100)  성공     0  포기 1000  마지막 성공 0.0초
> ```

| 방법 | 보낸 요청 | 마지막 성공 | 왜 |
|---|---|---|---|
| 바로 다시 | 25,500건 | 2.9초 | 쉬지 않고 두드려요 |
| 1초마다 | 7,500건 | 12.1초 | 다 같이 기다렸다가 다 같이 와요 |
| 두 배씩 늘리기 | 9,500건 | 47.5초 | 간격은 넓어져도 여전히 함께 와요 |
| 두 배 + 무작위 | 5,782건 | 6.7초 | 간격 안에서 아무 때나 골라 흩어져요 |
| 두 배 + 무작위, 4번까지 | 4,000건 | 없음 | 서버가 살아나기 전에 모두 포기했어요 |

이 무작위를 **지터(jitter)라고** 해요. 재시도는 짧은 흔들림을 넘기는 도구예요. 긴 장애를 넘기려면 할 일을 **저장해 둬야** 해요.

**"바로 다시"가 가장 빨리 끝난 것에 속지 마세요.** 이 모의실험에서는 거절하는 비용이 0이에요. 실제 서버는 거절하느라 바빠져서 처리량이 줄어요. 2만 5천 건을 받은 서버는 다시 쓰러질 수 있어요.

![다섯 층이 저마다 세 번씩 시도하면 요청 하나가 3, 9, 27, 81, 243번으로 불어나는 그림](assets/cs13_곱해지는_재시도.svg)

**그래서 한 층에서만 재시도해요.** 실패가 많아지면 재시도 자체를 줄이는 예산(token bucket)도 둬요.

<a id="^p13-s04-6"></a>

### 4.6 보낼 것을 적어 두면 언제 죽어도 한 번이에요 ^p13-s04-6

![커밋한 뒤 발행하다 죽으면 승인만 있고, 발행한 뒤 커밋하다 죽으면 통계만 있으며, 보낼 것을 같은 DB에 적으면 둘 다 1인 결과](assets/cs13_사이에서_죽으면.svg)

승인을 커밋하고 `BikeHeld` 이벤트를 브로커에 보내야 해요. DB와 브로커는 서로 다른 시스템이라 **한 트랜잭션으로 묶을 수 없어요.** 어느 쪽을 먼저 하든 사이에서 죽을 수 있어요.

> [!quote]- 코드와 실제 출력 전체: 커밋과 발행 사이에서 죽이기
> ```java title="labs/13/Outbox.java"
> import java.io.*;
> import java.nio.file.*;
> import java.sql.*;
> import java.util.*;
>
> /**
>  * 승인 커밋과 이벤트 발행 사이에서 프로세스를 진짜로 죽여 봐요(Runtime.halt).
>  * 브로커는 한 줄씩 덧붙이는 파일로 흉내 내요. DB와 브로커가 서로 다른 시스템이라는 점만 진짜와 같아요.
>  */
> public class Outbox {
>     static final String URL = System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/lab");
>
>     static Connection open() throws SQLException {
>         Connection c = DriverManager.getConnection(URL, "postgres", System.getenv().getOrDefault("DB_PASSWORD", "lab"));
>         c.setSchema("outbox13");
>         return c;
>     }
>
>     static void sql(Connection c, String... all) throws SQLException {
>         try (Statement s = c.createStatement()) { for (String q : all) s.execute(q); }
>     }
>
>     static int count(Connection c, String q) throws SQLException {
>         try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(q)) { r.next(); return r.getInt(1); }
>     }
>
>     static void publish(Path broker, String event) throws IOException {
>         Files.writeString(broker, event + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
>     }
>
>     /** 커밋하고 나서 바로 발행 */
>     static void commitThenPublish(Connection c, Path broker, String crash) throws Exception {
>         sql(c, "insert into approval values ('R1', 'B17')");
>         c.commit();
>         if (crash.equals("커밋 직후")) Runtime.getRuntime().halt(1);
>         publish(broker, "e-R1 BikeHeld B17");
>     }
>
>     /** 발행하고 나서 커밋 */
>     static void publishThenCommit(Connection c, Path broker, String crash) throws Exception {
>         sql(c, "insert into approval values ('R1', 'B17')");
>         publish(broker, "e-R1 BikeHeld B17");
>         if (crash.equals("발행 직후")) Runtime.getRuntime().halt(1);
>         c.commit();
>     }
>
>     /** 아웃박스: 승인과 "보낼 것"을 한 트랜잭션에 적기 */
>     static void withOutbox(Connection c, String crash) throws Exception {
>         sql(c, "insert into approval values ('R1', 'B17')",
>                "insert into outbox values ('e-R1', 'BikeHeld B17', null)");
>         c.commit();
>         if (crash.equals("커밋 직후")) Runtime.getRuntime().halt(1);
>     }
>
>     /** 따로 도는 발행기: 아직 안 보낸 것을 보내고 표시해요 */
>     static void relay(Connection c, Path broker, String crash) throws Exception {
>         List<String> ids = new ArrayList<>();
>         try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(
>                 "select event_id, body from outbox where published_at is null order by event_id for update skip locked")) {
>             while (r.next()) { publish(broker, r.getString(1) + " " + r.getString(2)); ids.add(r.getString(1)); }
>         }
>         if (crash.equals("발행 직후")) Runtime.getRuntime().halt(1);          // 보냈는데 표시를 못 했어요
>         for (String id : ids) sql(c, "update outbox set published_at = now() where event_id = '" + id + "'");
>         c.commit();
>     }
>
>     /** 받는 쪽: 처리한 번호를 업무 변경과 같은 트랜잭션에 적어요 */
>     static void consume(Connection c, String eventId, boolean remember) throws SQLException {
>         if (remember) try (PreparedStatement p = c.prepareStatement("insert into inbox values (?) on conflict do nothing")) {
>             p.setString(1, eventId);
>             if (p.executeUpdate() == 0) { c.commit(); return; }              // 이미 한 일이에요
>         }
>         sql(c, "update stats set held_count = held_count + 1");
>         c.commit();
>     }
>
>     static void child(String step, Path broker, String crash) throws Exception {   // 다른 프로세스로 실행하고 끝을 기다려요
>         new ProcessBuilder(ProcessHandle.current().info().command().orElseThrow(), "-cp", System.getProperty("java.class.path"),
>             "Outbox", step, broker.toString(), crash).inheritIO().start().waitFor();
>     }
>
>     static void report(String name, Path broker, boolean remember) throws Exception {
>         List<String> events = Files.exists(broker) ? Files.readAllLines(broker) : List.of();
>         try (Connection c = open()) {
>             c.setAutoCommit(false);
>             for (String e : events) consume(c, e.split(" ")[0], remember);
>             System.out.printf("%-34s 승인 %d건, 브로커에 도착 %d번, 통계 %d%n", name,
>                 count(c, "select count(*) from approval"), events.size(), count(c, "select held_count from stats"));
>             sql(c, "truncate approval, outbox, inbox", "update stats set held_count = 0");
>             c.commit();
>         }
>         Files.deleteIfExists(broker);
>     }
>
>     public static void main(String[] args) throws Exception {
>         if (args.length == 3) {
>             try (Connection c = open()) {
>                 c.setAutoCommit(false);
>                 Path broker = Path.of(args[1]);
>                 switch (args[0]) {
>                     case "1" -> commitThenPublish(c, broker, args[2]);
>                     case "2" -> publishThenCommit(c, broker, args[2]);
>                     case "3" -> withOutbox(c, args[2]);
>                     default -> relay(c, broker, args[2]);
>                 }
>             }
>             return;
>         }
>         try (Connection c = open()) {
>             sql(c, "drop schema if exists outbox13 cascade", "create schema outbox13", "set search_path = outbox13",
>                 "create table approval (approval_id text primary key, bike_id text)",
>                 "create table outbox (event_id text primary key, body text, published_at timestamptz)",
>                 "create table inbox (event_id text primary key)", "create table stats (held_count int)", "insert into stats values (0)");
>         }
>         Path b = Files.createTempDirectory("broker").resolve("events.log");
>         System.out.println("[커밋한 뒤 발행]");
>         child("1", b, "없음");       report("  아무 일 없음", b, false);
>         child("1", b, "커밋 직후");  report("  커밋 직후 죽음", b, false);
>         System.out.println("[발행한 뒤 커밋]");
>         child("2", b, "발행 직후");  report("  발행 직후 죽음", b, false);
>         System.out.println("[아웃박스 + 발행기]");
>         child("3", b, "커밋 직후"); child("발행기", b, "없음"); report("  커밋 직후 죽고, 발행기가 나중에 보냄", b, false);
>         child("3", b, "없음"); child("발행기", b, "발행 직후"); child("발행기", b, "없음"); report("  발행 뒤 표시 못 하고 죽음", b, false);
>         child("3", b, "없음"); child("발행기", b, "발행 직후"); child("발행기", b, "없음"); report("  같은 상황 + 받는 쪽이 번호를 기억", b, true);
>         try (Connection c = open()) { sql(c, "drop schema outbox13 cascade"); }
>     }
> }
> ```
>
> ```text title="labs/13/Outbox.out"
> [커밋한 뒤 발행]
>   아무 일 없음                          승인 1건, 브로커에 도착 1번, 통계 1
>   커밋 직후 죽음                         승인 1건, 브로커에 도착 0번, 통계 0
> [발행한 뒤 커밋]
>   발행 직후 죽음                         승인 0건, 브로커에 도착 1번, 통계 1
> [아웃박스 + 발행기]
>   커밋 직후 죽고, 발행기가 나중에 보냄            승인 1건, 브로커에 도착 1번, 통계 1
>   발행 뒤 표시 못 하고 죽음                  승인 1건, 브로커에 도착 2번, 통계 2
>   같은 상황 + 받는 쪽이 번호를 기억             승인 1건, 브로커에 도착 2번, 통계 1
> ```

- **커밋한 뒤 발행**하다 죽으면 통계는 영원히 하나 적어요. 아무 오류도 안 나요.
- **발행한 뒤 커밋**하다 죽으면 일어나지 않은 일을 알린 거라 더 나빠요.
- **아웃박스(transactional outbox)는** "보낼 것"을 같은 DB에 함께 적어요. 승인과 할 일이 함께 커밋되거나 함께 사라져요. 따로 도는 발행기가 나중에 보내요.

**코드: 보낼 것을 함께 적고, 발행기가 나중에 보내기**

```java title="labs/13/Outbox.java#outbox"
/** 아웃박스: 승인과 "보낼 것"을 한 트랜잭션에 적기 */
static void withOutbox(Connection c, String crash) throws Exception {
    sql(c, "insert into approval values ('R1', 'B17')",
           "insert into outbox values ('e-R1', 'BikeHeld B17', null)");
    c.commit();
    if (crash.equals("커밋 직후")) Runtime.getRuntime().halt(1);
}

/** 따로 도는 발행기: 아직 안 보낸 것을 보내고 표시해요 */
static void relay(Connection c, Path broker, String crash) throws Exception {
    List<String> ids = new ArrayList<>();
    try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(
            "select event_id, body from outbox where published_at is null order by event_id for update skip locked")) {
        while (r.next()) { publish(broker, r.getString(1) + " " + r.getString(2)); ids.add(r.getString(1)); }
    }
    if (crash.equals("발행 직후")) Runtime.getRuntime().halt(1);          // 보냈는데 표시를 못 했어요
    for (String id : ids) sql(c, "update outbox set published_at = now() where event_id = '" + id + "'");
    c.commit();
}
```

**아웃박스는 잃지 않게 해 줄 뿐 중복은 못 막아요.** 발행기가 보낸 뒤 표시하기 전에 죽으면 또 보내요. 그래서 받는 쪽이 처리한 번호를 기억해요.

![같은 이벤트가 두 번 도착했을 때 그냥 통계를 올리면 2, 처리한 번호를 같은 트랜잭션에 적고 올리면 1이 된 결과](assets/cs13_번호를_적고_올리기.svg)

**코드: 번호와 통계를 한 트랜잭션에 적기**

```java title="labs/13/Outbox.java#inbox"
/** 받는 쪽: 처리한 번호를 업무 변경과 같은 트랜잭션에 적어요 */
static void consume(Connection c, String eventId, boolean remember) throws SQLException {
    if (remember) try (PreparedStatement p = c.prepareStatement("insert into inbox values (?) on conflict do nothing")) {
        p.setString(1, eventId);
        if (p.executeUpdate() == 0) { c.commit(); return; }              // 이미 한 일이에요
    }
    sql(c, "update stats set held_count = held_count + 1");
    c.commit();
}
```

**번호와 통계는 같은 트랜잭션에 적어야 해요.** 따로 하면 그 사이에서 또 죽을 수 있어요. 멱등 기록([07번 5.2 두 사람이 겹친 두 세션](07-databases.md#^p07-s05-2))과 같은 모양이에요.

**순서도 뒤집힐 수 있어요.** 재시도하는 동안 뒤의 이벤트가 먼저 가기도 해요. 자전거 번호를 파티션 키로 써서 같은 자전거의 이벤트를 한 줄로 세우거나, 버전 번호로 옛것을 버려요.

<a id="^p13-s04-7"></a>

### 4.7 Saga의 보상은 롤백이 아니라 새로운 일이에요 ^p13-s04-7

![승인, 보증금 예약, 잠금 열기 순서로 가다가 장치 고장이 확인되면 보증금 예약을 취소하고 승인을 취소해 AVAILABLE로 되돌리는 흐름](assets/cs13_거꾸로_취소.svg)

승인, 보증금 예약, 잠금 열기는 저마다 다른 시스템이라 한 트랜잭션으로 묶을 수 없어요.

**Saga는** 하나의 큰 트랜잭션 대신 작은 트랜잭션을 이어 가고, 중간에 실패하면 앞의 일을 **되돌리는 일(보상)을** 해요.

**2단계 커밋(2PC)은** 모두에게 "준비됐나요?"를 묻고, 모두 좋다고 하면 "커밋하세요"라고 해요. 준비됐다고 답한 쪽은 결정을 들을 때까지 자원을 잠그고 기다려야 해서, 조정자가 그 사이에 죽으면 모두 붙잡혀요. 자물쇠와 외부 결제사는 대개 이 약속을 지원하지 않아요.

- **보상은 새로운 일을 더해요.** 롤백은 없던 일로 하지만, 보상은 그 사이에 다른 사람이 본 중간 상태를 지우지 못해요.
- **되돌릴 수 없는 일은 맨 뒤에 둬요.** 문자는 취소가 안 되고, 열린 자물쇠를 잠가도 자전거는 이미 떠났을 수 있어요.
- **보상도 실패해요.** 그래서 보상도 멱등해야 하고 될 때까지 다시 해야 해요.
- **"모름"에는 보상하지 마세요.** 답이 없다고 승인을 취소하면, 사실은 열려서 누군가 타고 가는 자전거가 "비어 있음"이 돼요. 알아낸 다음에 해요.

| | 한 DB의 트랜잭션 | 2PC | Saga |
|---|---|---|---|
| 어울리는 곳 | 한 서비스 안 | 모두 지원하고 짧게 끝나는 내부 시스템 | 여러 서비스, 외부 시스템, 오래 걸리는 일 |
| 중간 상태가 보이나 | 안 보임 | 대개 안 보임 | **보임.** 이름을 붙여 관리해야 해요 |
| 가장 큰 대가 | 한 DB에 묶임 | 멈춘 조정자를 기다림 | 보상을 설계하고 시험하는 일 |

**한 DB의 트랜잭션으로 될 수 있으면 그것을 고르세요.** 서비스를 나누면서 잃는 것 중 가장 비싼 것이 이거예요([14번 6.3 나누는 순서](14-architecture.md#^p14-s06-3)).

<a id="^p13-s05"></a>

## 05 내부 동작 원리: 끊긴 뒤에는 어떤 기록을 믿어야 할까요? (완료 과제) ^p13-s05

**그 일을 실제로 한 쪽의 기록이요. 승인은 DB, 통계는 통계의 번호 목록, 자물쇠는 장치예요.**

![승인 커밋 뒤에는 DB의 보낼 것, 브로커와 통계 사이에서는 통계가 기억한 이벤트 번호, 잠금장치와의 사이에서는 장치가 기억한 명령 번호를 믿는 그림](assets/cs13_끊긴_세_곳.svg)

- 보낼 것이 DB에 있으면 발행기가 알아서 다시 보내요.
- 같은 일에는 같은 번호를 써야 중복을 알아봐요.
- 승인의 상태와 장치 명령의 상태를 한 칸에 섞지 않아요.

<a id="^p13-s05-1"></a>

### 5.1 커밋 직후 죽으면 발행기가 이어서 보내요 ^p13-s05-1

![승인과 보낼 것을 함께 커밋한 승인 서버가 죽어도 따로 도는 발행기가 DB에서 보낼 것을 찾아 브로커에 보내는 순서](assets/cs13_커밋_뒤에_죽어도.svg)

- **믿는 기록**: DB의 승인 행과 아웃박스 행. 둘은 함께 커밋됐으니 어긋날 수 없어요.
- **모르는 것**: 없어요. `published_at`이 비어 있으면 아직이에요.
- **다시 해도 되나**: 돼요. 발행기가 알아서 해요. 승인을 다시 만들면 안 돼요.

<a id="^p13-s05-2"></a>

### 5.2 확인이 사라지면 두 번 가지만 한 번만 세요 ^p13-s05-2

![발행기가 e-R1을 보내고 확인을 못 받아 다시 보내면, 통계 소비자가 번호를 보고 두 번째를 무시하는 순서](assets/cs13_확인이_사라져도.svg)

- **믿는 기록**: 받는 쪽의 처리한 번호 목록(inbox).
- **모르는 것**: 발행기는 브로커가 받았는지 몰라요. 소비자는 재전송인지 **번호로만** 알아요.
- **다시 해도 되나**: 돼요. 단, 소비자가 번호를 기억할 때만요. **같은 일에는 같은 번호**여야 해요. 보낼 때마다 새 번호를 만들면 이 장치는 아무 소용이 없어요.

<a id="^p13-s05-3"></a>

### 5.3 열고 나서 답이 사라지면 같은 번호로 다시 물어요 ^p13-s05-3

![승인 서버가 R1-open을 보내 잠금이 열렸지만 답이 사라지고, 같은 번호로 다시 보내자 장치가 이미 한 명령이라고 답하는 순서](assets/cs13_열고_답이_사라지면.svg)

가상 잠금장치로 실행했어요. **진짜 장비에는 연결하지 않아요.**

![답이 사라져 다시 보낼 때 명령마다 새 번호를 쓰면 모터가 두 번 돌고, 같은 번호를 쓰고 장치가 기억하면 한 번만 돈 결과](assets/cs13_새_번호와_같은_번호.svg)

> [!quote]- 코드와 실제 출력 전체: 가상 잠금장치의 여섯 상황
> ```java title="labs/13/Lock.java"
> import com.sun.net.httpserver.*;
> import java.net.*;
> import java.net.http.*;
> import java.time.Duration;
> import java.util.*;
>
> /**
>  * 가상 잠금장치예요. 진짜 장비에는 연결하지 않아요. 장치는 별도의 HTTP 서버이고, 정한 순간에 명령이나 응답을 잃어버려요.
>  * 승인 커밋, 명령 전달, 장치 실행, 확인 응답을 서로 다른 사건으로 기록해요.
>  */
> public class Lock {
>     enum Fault { NONE, COMMAND_LOST, ACK_LOST, OFFLINE }
>
>     static class Device {
>         final boolean remembers; String state = "잠김"; int motorRuns = 0; long lastSeq = 0; Fault fault = Fault.NONE;
>         final Map<String, String> done = new HashMap<>();
>         Device(boolean remembers) { this.remembers = remembers; }
>
>         synchronized String run(String commandId, long seq, String want) {
>             if (remembers && done.containsKey(commandId)) return done.get(commandId) + " (이미 한 명령)";
>             if (remembers && seq < lastSeq) return state + " (늦게 온 옛 명령이라 무시)";
>             state = want; motorRuns++; lastSeq = Math.max(lastSeq, seq);
>             done.put(commandId, state);
>             return state;
>         }
>     }
>
>     static HttpServer serve(Device d) throws Exception {
>         HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
>         s.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor());
>         s.createContext("/lock", ex -> {
>             String[] q = Objects.requireNonNullElse(ex.getRequestURI().getQuery(), "").split("&");    // 명령: 번호&순서&상태
>             Fault f = d.fault;
>             if (q.length == 3) d.fault = f == Fault.OFFLINE ? f : Fault.NONE;                         // 고장은 한 번만
>             if (f == Fault.OFFLINE || (q.length == 3 && f == Fault.COMMAND_LOST)) return;             // 아무 답도 안 해요
>             String result = q.length == 3 ? d.run(q[0], Long.parseLong(q[1]), URLDecoder.decode(q[2], "UTF-8")) : d.state;
>             if (q.length == 3 && f == Fault.ACK_LOST) return;                                         // 실행은 했는데 답이 사라져요
>             byte[] b = result.getBytes("UTF-8");
>             ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close();
>         });
>         s.start();
>         return s;
>     }
>
>     static final HttpClient HTTP = HttpClient.newHttpClient();
>     static String ask(HttpServer s, String query) throws Exception {                // 답이 없으면 null
>         URI u = URI.create("http://127.0.0.1:" + s.getAddress().getPort() + "/lock" + (query == null ? "" : "?" + query));
>         try { return HTTP.send(HttpRequest.newBuilder(u).timeout(Duration.ofMillis(300)).build(), HttpResponse.BodyHandlers.ofString()).body(); }
>         catch (HttpTimeoutException e) { return null; }
>     }
>
>     /** 서버가 아는 상태: 승인 HELD와 따로, 명령마다 요청함 → 확인됨 또는 모름 */
>     static String open(HttpServer s, String approvalId, boolean sameId) throws Exception {
>         String known = "요청함";
>         for (int attempt = 1; attempt <= 3; attempt++) {
>             String id = sameId ? approvalId + "-open" : approvalId + "-open-" + attempt;
>             String answer = ask(s, id + "&1&" + URLEncoder.encode("열림", "UTF-8"));
>             System.out.println("    명령 " + attempt + " → " + (answer == null ? "300ms 동안 답 없음. 열렸는지 모름" : "확인: " + answer));
>             if (answer != null) return "확인됨";
>             known = "모름";
>         }
>         return known + ", 점검 목록으로";
>     }
>
>     public static void main(String[] args) throws Exception {
>         for (Fault f : Fault.values()) for (boolean good : f == Fault.ACK_LOST ? new boolean[] {false, true} : new boolean[] {true}) {
>             Device d = new Device(good); d.fault = f;
>             HttpServer s = serve(d);
>             System.out.println("[" + switch (f) { case NONE -> "정상"; case COMMAND_LOST -> "명령이 사라짐"; case ACK_LOST -> "실행 뒤 응답이 사라짐"; case OFFLINE -> "장치가 꺼짐"; }
>                 + (good ? "" : ", 명령마다 새 번호 + 기억 못 하는 장치") + "]");
>             System.out.println("    승인 R1 커밋됨 (HELD)");
>             String known = open(s, "R1", good);
>             System.out.println("    서버가 아는 것: " + known + " / 장치의 진짜 상태: " + d.state + ", 모터 " + d.motorRuns + "번");
>             s.stop(0);
>         }
>         Device d = new Device(true);
>         System.out.println("[순서가 뒤집혀 도착] 반납한 뒤 옛 열기 명령이 늦게 옴");
>         System.out.println("    2번 잠그기 → " + d.run("R1-close", 2, "잠김") + ",  1번 열기 → " + d.run("R1-open", 1, "열림") + ",  최종: " + d.state);
>         System.exit(0);
>     }
> }
> ```
>
> ```text title="labs/13/Lock.out"
> [정상]
>     승인 R1 커밋됨 (HELD)
>     명령 1 → 확인: 열림
>     서버가 아는 것: 확인됨 / 장치의 진짜 상태: 열림, 모터 1번
> [명령이 사라짐]
>     승인 R1 커밋됨 (HELD)
>     명령 1 → 300ms 동안 답 없음. 열렸는지 모름
>     명령 2 → 확인: 열림
>     서버가 아는 것: 확인됨 / 장치의 진짜 상태: 열림, 모터 1번
> [실행 뒤 응답이 사라짐, 명령마다 새 번호 + 기억 못 하는 장치]
>     승인 R1 커밋됨 (HELD)
>     명령 1 → 300ms 동안 답 없음. 열렸는지 모름
>     명령 2 → 확인: 열림
>     서버가 아는 것: 확인됨 / 장치의 진짜 상태: 열림, 모터 2번
> [실행 뒤 응답이 사라짐]
>     승인 R1 커밋됨 (HELD)
>     명령 1 → 300ms 동안 답 없음. 열렸는지 모름
>     명령 2 → 확인: 열림 (이미 한 명령)
>     서버가 아는 것: 확인됨 / 장치의 진짜 상태: 열림, 모터 1번
> [장치가 꺼짐]
>     승인 R1 커밋됨 (HELD)
>     명령 1 → 300ms 동안 답 없음. 열렸는지 모름
>     명령 2 → 300ms 동안 답 없음. 열렸는지 모름
>     명령 3 → 300ms 동안 답 없음. 열렸는지 모름
>     서버가 아는 것: 모름, 점검 목록으로 / 장치의 진짜 상태: 잠김, 모터 0번
> [순서가 뒤집혀 도착] 반납한 뒤 옛 열기 명령이 늦게 옴
>     2번 잠그기 → 잠김,  1번 열기 → 잠김 (늦게 온 옛 명령이라 무시),  최종: 잠김
> ```

- **믿는 기록**: 승인 여부는 DB. 자물쇠의 상태는 **장치만** 알아요. DB에 "열림"이라고 적혀 있어도 그것은 마지막으로 들은 소식이에요.
- **모르는 것**: 답이 올 때까지 열렸는지 몰라요. 명령이 사라졌을 때와 실행 뒤 답이 사라졌을 때, 서버에 남은 첫 기록은 **글자까지 똑같아요.**
- **다시 해도 되나**: 장치가 명령 번호를 기억하면 돼요. "열기"는 두 번 해도 괜찮아 보이지만, 그사이 이용자가 반납하고 잠갔다면 **남의 자전거를 열어 준 것**이 돼요.

**그래서 순서 번호도 함께 보내요.** 반납한 뒤 늦게 도착한 옛 "열기"는 번호가 작아서 장치가 무시해요.

<a id="^p13-s05-4"></a>

### 5.4 승인과 장치 명령의 상태를 따로 적어요 ^p13-s05-4

![명령의 상태가 요청함에서 답이 오면 확인됨, 시간 초과면 모름으로 가고, 모름은 다시 묻거나 점검을 거쳐 확인됨이 되는 상태도](assets/cs13_모름에서_확인됨으로.svg)

`HELD_BUT_LOCK_UNKNOWN` 같은 이름이 생기기 시작하면 승인과 명령의 상태를 나눌 때예요. 그림은 명령의 상태예요.

| 명령의 상태 | 이용자에게 보이는 말 | 시스템이 하는 일 |
|---|---|---|
| 요청함 | "잠금을 여는 중이에요" | 답을 기다려요 |
| 확인됨 | "출발하세요" | 이용 시간을 시작해요 |
| 모름 | "자물쇠를 확인하고 있어요. 열렸다면 타셔도 돼요" | 같은 번호로 다시, 상태 조회 |
| 점검 | "다른 자전거를 안내할게요" | 점검 목록, 요금은 시작하지 않아요 |

**"모름"이 없는 설계는 새벽 3시에 드러나요.** 누군가 실패로 처리해 두고, 자전거는 사라져 있어요.

<a id="^p13-s06"></a>

## 06 심화 개념: 락을 쥐고 있으면 안전할까요? ^p13-s06

**아니요. 멈췄다 깨어난 서버는 아직 자기 차례인 줄 알아요. 마지막에 확인하는 쪽이 있어야 해요.**

![멈췄다 깨어난 서버는 아직 락을 쥔 줄 알고, 갈라진 쪽의 옛 리더는 아직 리더인 줄 알지만, 저장소의 번호 확인과 과반수가 각각 막는 그림](assets/cs13_틀릴_수_있는_믿음.svg)

- 락에는 기한이 있어서, 멈춘 사이에 남에게 넘어가요.
- 저장소가 번호를 비교하면 늦은 쓰기를 거절해요.
- 확정은 과반수에 복사된 것만이에요.

락을 여러 서버로 넓히려 한다면 [분산 락](#^p13-s06-1)을, 복제되는 저장소를 운영한다면 [Raft](#^p13-s06-2)를 읽으세요.

<a id="^p13-s06-1"></a>

### 6.1 분산 락은 멈춤을 막지 못해요 ^p13-s06-1

![서버1이 0초에 번호 33으로 락을 얻고 15초까지 멈춘 사이 10초에 기한이 지나 서버2가 12초에 번호 34로 쓰고, 15초에 깨어난 서버1이 쓰면 번호를 확인하는 저장소만 거절하는 시간표](assets/cs13_멈춘_사이에_지난_기한.svg)

JVM 락은 두 인스턴스에서 안 통하니([11번 4.5 보호 장치마다 다른 범위](11-concurrency.md#^p11-s04-5)), 락을 Redis 같은 공용 저장소에 두기도 해요. 락을 쥔 서버가 죽으면 풀 사람이 없어서 **기한**을 둬요.

> [!quote]- 코드와 실제 출력 전체: 락만 믿는 저장소와 번호를 확인하는 저장소
> ```java title="labs/13/Fence.java"
> import java.util.*;
>
> /** 기한이 있는 락을 쥔 채 멈췄다가 깨어난 쪽이 무엇을 망치는지 봐요. 시간은 우리가 정하는 가짜 시계예요. */
> public class Fence {
>     static int now = 0;                                                       // 초
>
>     static class LockService {
>         String owner; int until, token = 32;
>         int acquire(String who, int seconds) {
>             if (owner != null && now < until) return -1;                      // 아직 남의 것
>             owner = who; until = now + seconds;
>             return ++token;                                                   // 얻을 때마다 커지는 번호
>         }
>     }
>
>     static class Store {
>         final boolean checkToken; int highest = 0; String value = "비어 있음";
>         Store(boolean checkToken) { this.checkToken = checkToken; }
>         String write(int token, String v) {
>             if (checkToken && token < highest) return "거절: " + token + " < " + highest;
>             highest = Math.max(highest, token);
>             value = v;
>             return "씀";
>         }
>     }
>
>     public static void main(String[] args) {
>         for (boolean check : new boolean[] {false, true}) {
>             now = 0;
>             LockService lock = new LockService(); Store store = new Store(check);
>             System.out.println(check ? "[번호를 확인하는 저장소]" : "[락만 믿는 저장소]");
>             int t1 = lock.acquire("서버1", 10);
>             System.out.println("  0초  서버1이 락을 얻음, 번호 " + t1 + ". 기한은 10초. 그리고 GC로 멈춤");
>             now = 12;
>             int t2 = lock.acquire("서버2", 10);
>             System.out.println("  12초 기한이 지나 서버2가 락을 얻음, 번호 " + t2 + " → " + store.write(t2, "U2가 확보"));
>             now = 15;
>             System.out.println("  15초 서버1이 깨어남. 자기가 아직 락을 쥔 줄 알고 → " + store.write(t1, "U1이 확보"));
>             System.out.println("  최종 값: " + store.value);
>         }
>     }
> }
> ```
>
> ```text title="labs/13/Fence.out"
> [락만 믿는 저장소]
>   0초  서버1이 락을 얻음, 번호 33. 기한은 10초. 그리고 GC로 멈춤
>   12초 기한이 지나 서버2가 락을 얻음, 번호 34 → 씀
>   15초 서버1이 깨어남. 자기가 아직 락을 쥔 줄 알고 → 씀
>   최종 값: U1이 확보
> [번호를 확인하는 저장소]
>   0초  서버1이 락을 얻음, 번호 33. 기한은 10초. 그리고 GC로 멈춤
>   12초 기한이 지나 서버2가 락을 얻음, 번호 34 → 씀
>   15초 서버1이 깨어남. 자기가 아직 락을 쥔 줄 알고 → 거절: 33 < 34
>   최종 값: U2가 확보
> ```

**서버1은 멈춘 줄을 스스로 몰라요.** 쓰기 직전에 "아직 내 락인가?"를 확인해도, 확인과 쓰기 사이에서 멈출 수 있어요. 시계의 문제도, 락 제품의 문제도 아니에요.

**고칠 곳은 락이 아니라 저장소예요.** 락을 얻을 때마다 커지는 번호(펜싱 토큰)를 주고, 저장소가 더 큰 번호를 본 적이 있으면 거절해요.

**코드: 더 큰 번호를 봤으면 거절하기**

```java title="labs/13/Fence.java#fence"
String write(int token, String v) {
    if (checkToken && token < highest) return "거절: " + token + " < " + highest;
    highest = Math.max(highest, token);
    value = v;
    return "씀";
}
```

저장소가 번호를 비교해 거절할 수 있다면, 그것은 `where version = 7` 같은 **조건부 갱신**이에요. 그럼 락은 왜 쓸까요? [클레프만](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html)은 목적을 둘로 나눠요.

- **효율**: 같은 집계를 두 서버가 하면 낭비라서. 가끔 겹쳐도 괜찮아요. 간단한 락이면 충분해요.
- **정확성**: 겹치면 자료가 틀어져서. 락만으로는 안 되고 저장소가 마지막에 확인해야 해요.

돌멩이 서비스의 승인은 정확성의 문제예요. 그래서 분산 락을 쓰지 않아요.

<a id="^p13-s06-2"></a>

### 6.2 Raft는 과반수에 복사된 것만 확정해요 ^p13-s06-2

![서버 다섯 대가 둘과 셋으로 갈라졌을 때 옛 리더가 있는 두 대 쪽은 B18=U3을 확정하지 못하고, 새 리더를 뽑은 세 대 쪽은 B18=U2를 확정한 그림](assets/cs13_셋이_모인_쪽만.svg)

**Raft**라는 합의 방법의 뼈대만 옮겨, 서버 다섯 대가 "B18은 누구 것인가"를 정하게 했어요.

> [!quote]- 코드와 실제 출력 전체: 뼈대만 옮긴 Raft
> ```java title="labs/13/RaftSketch.java"
> import java.util.*;
>
> /** 합의의 뼈대만 옮긴 모형이에요. 임기마다 한 표, 과반수, 최신 기록을 가진 후보만 당선. 실제 제품에 쓰면 안 돼요. */
> public class RaftSketch {
>     record Entry(int term, String command) {}
>
>     static class Server {
>         final int id; int term = 0, votedFor = -1, committed = 0; List<Entry> log = new ArrayList<>();
>         Server(int id) { this.id = id; }
>
>         boolean vote(int candidate, int candidateTerm, int lastTerm, int lastIndex) {
>             if (candidateTerm < term) return false;                                    // 지난 임기의 후보
>             if (candidateTerm > term) { term = candidateTerm; votedFor = -1; }         // 새 임기면 표를 새로 받아요
>             int myTerm = log.isEmpty() ? 0 : log.getLast().term();
>             boolean upToDate = lastTerm > myTerm || lastTerm == myTerm && lastIndex >= log.size();
>             if (votedFor != -1 && votedFor != candidate || !upToDate) return false;    // 한 임기에 한 표
>             votedFor = candidate;
>             return true;
>         }
>     }
>
>     static final Server[] S = new Server[5];
>     static Set<Integer> side(int... ids) { Set<Integer> s = new TreeSet<>(); for (int i : ids) s.add(i); return s; }
>     static String names(Collection<Integer> ids) { return ids.toString(); }
>
>     static boolean elect(int c, Set<Integer> reachable) {
>         Server me = S[c];
>         int term = me.term + 1, last = me.log.isEmpty() ? 0 : me.log.getLast().term();
>         int votes = 0;
>         for (int i : reachable) if (S[i].vote(c, term, last, me.log.size())) votes++;
>         System.out.printf("  %d번이 임기 %d 후보: %d표 / 5 → %s%n", c, term, votes, votes >= 3 ? "당선" : "낙선");
>         return votes >= 3;
>     }
>
>     static void write(int leader, String command, Set<Integer> reachable) {
>         Server l = S[leader];
>         l.log.add(new Entry(l.term, command));
>         int copies = 0;
>         for (int i : reachable) {
>             if (S[i].term > l.term) { System.out.printf("  %d번: 내 임기 %d는 지났음. 리더에서 물러남%n", leader, l.term); return; }
>             S[i].term = l.term;
>             S[i].log = new ArrayList<>(l.log);                                         // 리더의 기록에 맞춰요
>             copies++;
>         }
>         boolean ok = copies >= 3;                                                      // 5대의 과반수
>         if (ok) for (int i : reachable) S[i].committed = l.log.size();
>         System.out.printf("  %d번(임기 %d)이 \"%s\" → %d대에 복사 → %s%n", leader, l.term, command, copies, ok ? "확정" : "확정 못 함. 답을 주지 않음");
>     }
>
>     static void show() {
>         for (Server s : S) System.out.printf("    %d번 임기 %d, 확정된 것 %s%s%n", s.id, s.term,
>             s.log.subList(0, s.committed).stream().map(Entry::command).toList(),
>             s.log.size() > s.committed ? ", 확정 안 된 것 " + s.log.subList(s.committed, s.log.size()).stream().map(Entry::command).toList() : "");
>     }
>
>     public static void main(String[] args) {
>         for (int i = 0; i < 5; i++) S[i] = new Server(i);
>         Set<Integer> all = side(0, 1, 2, 3, 4), small = side(0, 1), big = side(2, 3, 4);
>         System.out.println("[평소]"); elect(0, all); write(0, "B17=U1", all);
>         System.out.println("[망이 " + names(small) + "과 " + names(big) + "로 갈라짐]");
>         write(0, "B18=U3", small);
>         elect(2, big); write(2, "B18=U2", big);
>         System.out.println("  지금 상태:"); show();
>         System.out.println("[망이 다시 이어짐]");
>         write(0, "B19=U4", all);
>         write(2, "B20=U5", all);
>         System.out.println("  최종:"); show();
>         System.out.println("[뒤처진 서버는 당선되지 못함] 3번의 기록을 옛것으로 되돌리고 후보로");
>         S[3].log = new ArrayList<>(S[3].log.subList(0, 1)); S[3].committed = 1;
>         elect(3, all);
>     }
> }
> ```
>
> ```text title="labs/13/RaftSketch.out"
> [평소]
>   0번이 임기 1 후보: 5표 / 5 → 당선
>   0번(임기 1)이 "B17=U1" → 5대에 복사 → 확정
> [망이 [0, 1]과 [2, 3, 4]로 갈라짐]
>   0번(임기 1)이 "B18=U3" → 2대에 복사 → 확정 못 함. 답을 주지 않음
>   2번이 임기 2 후보: 3표 / 5 → 당선
>   2번(임기 2)이 "B18=U2" → 3대에 복사 → 확정
>   지금 상태:
>     0번 임기 1, 확정된 것 [B17=U1], 확정 안 된 것 [B18=U3]
>     1번 임기 1, 확정된 것 [B17=U1], 확정 안 된 것 [B18=U3]
>     2번 임기 2, 확정된 것 [B17=U1, B18=U2]
>     3번 임기 2, 확정된 것 [B17=U1, B18=U2]
>     4번 임기 2, 확정된 것 [B17=U1, B18=U2]
> [망이 다시 이어짐]
>   0번: 내 임기 1는 지났음. 리더에서 물러남
>   2번(임기 2)이 "B20=U5" → 5대에 복사 → 확정
>   최종:
>     0번 임기 2, 확정된 것 [B17=U1, B18=U2, B20=U5]
>     1번 임기 2, 확정된 것 [B17=U1, B18=U2, B20=U5]
>     2번 임기 2, 확정된 것 [B17=U1, B18=U2, B20=U5]
>     3번 임기 2, 확정된 것 [B17=U1, B18=U2, B20=U5]
>     4번 임기 2, 확정된 것 [B17=U1, B18=U2, B20=U5]
> [뒤처진 서버는 당선되지 못함] 3번의 기록을 옛것으로 되돌리고 후보로
>   3번이 임기 3 후보: 1표 / 5 → 낙선
> ```

- **0번 서버는 자기가 아직 리더인 줄 알아요.** 하지만 2대에만 복사돼서 확정하지 못하고, 앱에 답을 주지 않아요.
- **세 대 쪽은 리더의 소식이 끊기자 임기 2로 새 리더를 뽑아요.** 임기는 리더가 바뀔 때마다 커지는 번호예요.
- **망이 다시 이어지면 0번은 물러나요.** 자기보다 큰 임기를 봤으니까요. 확정 못 한 U3의 기록은 지워지고 U2의 것으로 맞춰져요.

**리더가 둘인 순간이 있어도 확정된 답은 하나예요.** 과반수 두 무리는 반드시 겹치고, 한 임기에 한 표만 주니까요.

**기록이 뒤처진 후보에게는 표를 주지 않아요.** 옛 기록으로 되돌린 3번 서버는 1표만 얻어 떨어졌어요. 그래야 확정된 기록이 새 리더에게 반드시 있어요.

**여기서도 "모름"이 생겨요.** 0번 서버에 U3의 요청을 보낸 앱은 답을 못 받아요. 결과적으로 안 됐지만, 확정 직후 리더가 죽어 답만 못 준 경우와 구분할 수 없어요. 그래서 [Raft 논문](https://www.cs.princeton.edu/courses/archive/spring22/cos418/papers/raft.pdf)도 명령마다 **고유한 번호**를 붙여 중복 실행을 막으라고 해요. 합의가 멱등 키를 없애 주지 않아요.

**대수는 홀수로 둬요.** 3대면 1대, 5대면 2대까지 죽어도 돼요. 4대는 과반수가 3이라 3대와 같아요. 두 곳에 나눠 두면 큰 쪽이 사라질 때 멈추니 **세 곳**에 나눠요.

<a id="^p13-s07"></a>

## 07 대안과 트레이드오프 ^p13-s07

**승인 이벤트에는 아웃박스와 발행기를 써요**

| 방법 | 잃나 | 중복되나 | 대가 | 어울리는 곳 |
|---|---|---|---|---|
| 커밋 뒤 바로 보내기 | 잃어요 | 거의 안 돼요 | 없음 | 잃어도 되는 알림 |
| 아웃박스 + 발행기 | 안 잃어요 | 돼요 | 표 하나, 발행기, 청소 | 승인 이벤트 |
| DB의 변경 로그를 읽어 보내기(CDC) | 안 잃어요 | 돼요 | 도구를 운영해야 함. 표 구조가 밖에 드러남 | 이벤트가 아주 많을 때 |
| 받는 쪽이 물어 가기(폴링) | 안 잃어요 | 받는 쪽이 정함 | 늦음, 빈 질문이 많음 | 하루 한 번 정산 |

![좋아요 수는 두 곳의 3과 2를 더해 5로 합칠 수 있지만, B17이 한쪽에서는 U1, 다른 쪽에서는 U2의 것이면 합칠 방법이 없는 비교](assets/cs13_합칠_수_있는가.svg)

**대여 승인은 쓰는 곳을 하나로 둬요**

| 선택 | 얻는 것 | 잃는 것 |
|---|---|---|
| DB 한 대 | 단순함. 다툼은 조건부 갱신으로 끝 | 그 한 대가 멈추면 승인이 멈춤 |
| 주 서버 + 비동기 복제본 | 읽기를 나누고 빨리 되살림 | 장애 때 마지막 몇 건을 잃을 수 있음 |
| 주 서버 + 동기 복제본 | 승인을 잃지 않음 | 느려지고, 복제본이 멈추면 함께 멈춤 |
| 여러 곳에서 모두 쓰기 | 어디서나 빠름 | **같은 자전거가 두 번 나간 것을 나중에 앎** |

여러 곳에서 모두 쓰는 방법은 대여 승인에 맞지 않아요. **나중에 합칠 수 있는가**가 선택의 기준이에요.

<a id="^p13-s08"></a>

## 08 코드와 실습 ^p13-s08

**준비.** `labs/13` 폴더에서 실행해요. JDK 25, Docker, 데이터베이스(07번)에서 띄운 `cs-pg` 컨테이너와 동시성(11번)에서 받은 JDBC 드라이버를 써요.

### 실습 1. 죽는 순간을 골라 아웃박스를 시험해요 (완료 과제)

```bash
javac -d out Outbox.java
java -cp out:postgresql-42.7.15.jar Outbox
```

프로세스를 `Runtime.halt`로 진짜 멈춰요. `finally`도 종료 훅도 실행되지 않아 전원이 나간 것과 비슷해요. 브로커는 파일로 흉내 냈어요. 실습용 스키마 `outbox13`은 끝나면 지워요.

**바꿔 보기.** `consume`에서 `inbox`에 적은 뒤 `commit`을 먼저 하고 통계를 올리게 바꾸면 어떤 순간이 위험해질까요? 적고 나서 통계를 올리기 전에 죽으면 **영원히 빠져요.** 순서를 뒤집으면 두 번 올라가요. 한 트랜잭션이어야 하는 이유예요.

### 실습 2. 가상 잠금장치로 답을 잃어 봐요 (완료 과제)

```bash
java Lock.java
```

장치는 내 컴퓨터에 뜨는 작은 HTTP 서버예요. 정한 순간에 명령이나 답을 버려요. **승인 커밋, 명령 전달, 장치 실행, 확인**이 따로 기록되는 것을 보세요.

### 실습 3. 진짜 DB 두 대로 복제와 끊김을 봐요

```bash
./replica.sh
```

컨테이너 두 개와 네트워크 하나(`rep13`으로 시작)를 만들고 10초쯤 뒤에 지워요. 실습용이라 비밀번호 확인을 끈 설정(`trust`)을 써요. **실제 서버에는 쓰지 마세요.**

### 실습 4. 시계, 쿼럼, 재시도, 락, 합의를 모형으로 봐요

```bash
java Clocks.java; java Quorum.java; java Backoff.java; java Fence.java; java RaftSketch.java
```

**이 실습들의 한계.** 다섯 개 모두 **모형**이에요. 시계 오차와 멈춤은 넣은 값이고, `Backoff`는 서버가 거절하는 비용을 0으로 봤고, `RaftSketch`는 실제 Raft의 하트비트, 기록 비교, 멤버 변경, 디스크 저장을 뺐어요. 원리를 보는 용도이지 제품의 성능이나 안전성을 말해 주지 않아요.

<a id="^p13-s09"></a>

## 09 실무 적용 ^p13-s09

- **모든 원격 호출에 네 가지를 적어요.** 시간 제한, 재시도 횟수와 간격, 다시 해도 되는 이유, 끝내 모를 때의 상태.
- **"모름"을 세요.** `모름` 상태인 명령의 수와 가장 오래된 것의 나이를 지표로 둬요. 아웃박스의 밀린 줄 수도요.
- **대조하는 작업을 둬요.** 하루 한 번 승인과 장치 상태, 승인과 통계를 맞춰 봐요. 모든 장치가 완벽해도 언젠가 어긋나요. **어긋남을 찾는 것까지가 설계**예요.
- **이벤트에 넣을 것**: 고유 번호, 지역, 자전거, 버전, 일어난 시각, 원인이 된 요청 번호. 시각은 사람이 읽는 용도로, 순서는 버전으로 정해요.
- **일부러 끊어 봐요.** 시험 환경에서 브로커와 복제본을 꺼 보세요. 끊어 본 적 없는 연결은 끊겼을 때의 행동을 아무도 몰라요.

**나누지 않는 것도 답이에요.** 승인과 통계가 같은 DB에 있다면 아웃박스도 Saga도 필요 없어요.

<a id="^p13-s10"></a>

## 10 장애와 해결: 통계는 412건인데 승인은 409건이에요 ^p13-s10

**증상.** 어제 A 지역의 승인은 409건인데 통계는 412건이에요. 그제는 정확했어요. 어제 오후 3시에 통계 서비스를 새로 배포했어요.

| 원인 후보 | 그렇다면 보여야 할 것 | 구분하는 관측값 |
|---|---|---|
| **이벤트의 중복 처리** | 같은 이벤트 번호가 두 번 처리됨 | 소비자 로그의 이벤트 번호별 횟수 |
| **빼지 않은 취소** | 차이가 취소 건수와 같음 | 어제의 취소 3건? |
| **다르게 나눈 날짜** | 자정 근처의 승인이 다른 날로 셈 | 시간대 설정, 자정 앞뒤의 건수 |
| **일어나지 않은 일의 발행** | 이벤트의 승인 번호가 DB에 없음 | 이벤트와 승인 표의 대조 |

**확인.** 이벤트 번호로 세니 세 개가 두 번 처리됐고, 모두 15:00:12에서 15:00:14 사이예요. 배포로 소비자가 멈춘 순간이에요. 처리하고 나서 "여기까지 읽음"을 알리기 전에 꺼진 거예요. 취소는 어제 0건이라 취소를 빼지 않은 탓은 아니에요.

코드에는 중복 제거가 있었어요. 그런데 처리한 번호를 **메모리의 `Set`에** 담고 있었어요.

![소비자가 처리한 번호를 메모리에 담고 있다가 15시 배포로 비워져, 읽음을 알리지 못한 이벤트 3건이 다시 와서 통계가 409에서 412가 된 시간표](assets/cs13_배포하며_잃은_기억.svg)

**긴급 완화.** 통계를 원본인 승인 표에서 다시 계산해 고쳐요. 통계는 만들어 낸 값이라 언제든 다시 만들 수 있어요. 원본을 통계에 맞추는 일은 절대 하지 않아요.

**근본 해결.** 처리한 번호를 통계와 **같은 DB, 같은 트랜잭션**에 적어요. 번호를 언제까지 보관할지는 다시 올 수 있는 가장 긴 시간(브로커의 보관 기간)보다 길게 잡아요.

**재검증.** 아웃박스 실습처럼 처리 직후에 프로세스를 죽이는 시험을 넣고, 고치기 전 코드에서 실패하는지 확인해요. 그리고 매일 승인과 통계를 대조해 차이가 0이 아니면 알려요. 이번에는 사람이 우연히 찾았어요.

<a id="^p13-s11"></a>

## 11 다른 CS 분야와의 연결 ^p13-s11

- **[01번 기초](01-foundations.md#^p01-s04-5)**: 벽시계와 단조 시계의 구분이 여기서 실제 사고를 막아요.
- **[06번 네트워크](06-networking.md#^p06-s05-4)**: TCP의 확인은 커널이 받았다는 뜻이지 업무가 됐다는 뜻이 아니에요.
- **[07번 데이터베이스](07-databases.md#^p07-s05-4)**: 복제는 복구용 로그를 다른 컴퓨터로 보내는 일이에요.
- **[11번 동시성](11-concurrency.md#^p11-s04-3)**: 펜싱 토큰과 버전 비교는 네트워크로 넓힌 CAS예요.
- **[15번 클라우드](15-infrastructure.md#^p15-s05-3)**: Pod가 언제든 사라지니, 여기의 "죽는 순간"은 매일 배포 때마다 일어나요.

"B17이 확보됐다"를 두 층에서 보면, 업무의 눈으로는 **빌렸다**이고, 분산 시스템의 눈으로는 **DB에는 확정됐고, 장치와 통계는 아직 들었는지 모른다**예요.

<a id="^p13-s12"></a>

## 12 흔한 오해 ^p13-s12

**"시간 초과는 실패예요."**

- 그럴듯한 이유: 코드에서 예외로 오니까요.
- 반례: 실습에서 답이 없었던 명령이 자물쇠를 열었고, 취소한 커밋이 `HELD`로 남았어요.
- 정확한 표현: "결과를 모르는 거예요. 확인하기 전에는 성공도 실패도 아니에요."

**"메시지 브로커가 정확히 한 번을 보장하니 중복 처리를 안 해도 돼요."**

- 그럴듯한 이유: 제품 소개에 exactly once라고 적혀 있어서요.
- 반례: 통계 표는 브로커 밖에 있어요. 처리하고 표시하기 전에 죽으면 또 와요.
- 정확한 표현: "브로커 안의 이야기예요. 밖의 효과는 번호를 기억해서 한 번으로 만들어요."

**"CAP에서 우리는 CA를 골랐어요."**

- 그럴듯한 이유: 셋 중 둘이라고 외워서요.
- 반례: 갈라짐은 고르지 않아도 일어나요. 그때 답할지 멈출지는 정해야 해요.
- 정확한 표현: "갈라졌을 때 이 일은 멈추고 저 일은 낡은 값으로 답해요."

**"Redis 락을 걸었으니 안전해요."**

- 그럴듯한 이유: 한 번에 하나만 락을 얻으니까요.
- 반례: 락을 쥔 채 멈췄다가 깨어나면 남의 차례에 써요.
- 정확한 표현: "낭비를 줄이는 데는 좋아요. 정확해야 하면 저장소가 마지막에 확인해야 해요."

**"모든 서버의 시계를 맞췄으니 로그를 시각순으로 봐도 돼요."**

- 그럴듯한 이유: NTP를 켜 뒀으니까요.
- 반례: 몇 ms만 틀려도 같은 자전거의 두 사건이 뒤집혀요. 맞추는 순간 시각이 뒤로 가기도 해요.
- 정확한 표현: "대략의 시간대를 찾는 데 써요. 순서는 요청 번호와 버전으로 이어요."

<a id="^p13-s13"></a>

## 13 면접과 꼬리 질문 ^p13-s13

### Q13-01 응답이 없으면 무슨 상태인가요 (개념형)

승인은 DB에 커밋됐고 잠금장치에 "열기"를 보냈는데 300ms 동안 답이 없어요. 지금은 무슨 상태이고, 서버는 무엇을 해야 하나요?

> [!success]- 30초 답변
> 승인은 확정이고 잠금은 결과를 모르는 상태입니다. 명령이 가다 사라졌는지, 열고 나서 답이 사라졌는지, 아직 처리 중인지 서버는 구분할 수 없습니다. 그래서 실패로 처리하지 않고 모름이라는 상태로 저장한 뒤, 같은 명령 번호로 다시 보내거나 장치의 상태를 조회합니다. 장치가 번호를 기억하면 여러 번 보내도 한 번만 열립니다. 한도를 넘기면 점검 목록으로 보내고, 알아내기 전에는 승인을 취소하지 않습니다.

이어서 물을 만한 질문이에요.

- 시간 제한을 10초로 늘리면 해결되나요?
- 장치가 번호를 기억하지 못하면요?

심화 설명과 채점 기준은 [문제집의 Q13-01](../INTERVIEW.md#^q13-01)에 있어요.

### Q13-02 언제 죽어도 괜찮은가 (추적형)

아래 네 단계의 사이마다 프로세스가 죽으면, 다시 켠 뒤 승인 수, 브로커에 도착한 횟수, 통계는 각각 어떻게 되나요? 소비자는 이벤트 번호를 통계와 같은 트랜잭션에 적어요.

```text
승인 커밋    승인 R1과 보낼 것 e-R1을 한 트랜잭션으로 커밋
발행         발행기가 e-R1을 브로커에 발행
표시 커밋    발행기가 "보냄"으로 표시하고 커밋
통계 커밋    소비자가 번호를 적고 통계 +1을 커밋
```

> [!success]- 30초 답변
> 세 경우 모두 최종 승인은 1건, 통계는 1입니다. 승인을 커밋하고 발행하기 전에 죽으면 발행기가 다시 켜져 안 보낸 것을 찾아 보내므로 도착은 한 번입니다. 발행하고 표시하기 전에 죽으면 표시가 없어 다시 보내므로 도착은 두 번이지만, 소비자가 번호를 기억해 두 번째를 무시합니다. 표시한 뒤 통계를 커밋하기 전에 소비자가 죽으면 처리를 알리지 않았으니 브로커가 다시 전달하고, 그때 처음으로 처리합니다. 전달은 여러 번일 수 있고 효과가 한 번입니다.

이어서 물을 만한 질문이에요.

- 보낼 것을 적지 않고 "커밋한 뒤 발행"으로 바꾸면요?
- 번호를 메모리에 기억하면요?
- 번호를 언제 지우나요?

심화 설명과 채점 기준은 [문제집의 Q13-02](../INTERVIEW.md#^q13-02)에 있어요.

### Q13-03 분산 락을 쓰자는 제안 (장애·설계형)

인스턴스가 여럿이 되자 동료가 Redis 락(기한 10초)으로 대여 승인을 보호하자고 해요. 한 달 뒤 같은 자전거가 두 번 승인됐고, 그 시각에 한 서버의 GC가 12초 멈춘 기록이 있어요. 무슨 일이고 어떻게 바꾸겠어요?

> [!success]- 30초 답변
> 서버1이 락을 얻고 12초 멈춘 사이 기한이 지나 락이 풀렸고, 서버2가 락을 얻어 승인했습니다. 깨어난 서버1은 자기가 아직 락을 쥔 줄 알고 승인을 썼습니다. 락의 기한을 늘려도 더 긴 멈춤이 오면 다시 생깁니다. 정확성은 마지막에 쓰는 저장소가 확인해야 합니다. DB의 조건부 갱신과 진행 중인 승인의 유일 제약으로 바꾸면 늦게 온 쓰기는 0행이 되어 거절됩니다. 그러면 이 락은 없어도 됩니다.

이어서 물을 만한 질문이에요.

- 조건을 비교할 수 없는 저장소라면요?
- 락 자동 연장을 쓰면요?
- 이미 생긴 두 승인은요?

심화 설명과 채점 기준은 [문제집의 Q13-03](../INTERVIEW.md#^q13-03)에 있어요.

<a id="^p13-s14"></a>

## 14 복습 문제와 해설 ^p13-s14

답을 먼저 적어 본 뒤에 풀이를 펼쳐요.

**1. 분류.** 답이 없을 때 그냥 다시 보내도 되는 것을 고르고 이유를 말하세요.
- 자전거 상태 조회
- "잔액을 5,000원으로 바꾸기"
- "잔액에서 1,000원 빼기"
- "명령 R1-open: 열기"(장치가 번호를 기억함)
- 문자 보내기

> [!success]- 풀이
> - **상태 조회는 돼요.** 아무것도 바꾸지 않아요.
> - **"R1-open: 열기"도 돼요.** 장치가 번호로 중복을 걸러요.
> - **"5,000원으로 바꾸기"는 조건부로 돼요.** 두 번 해도 5,000원이지만, 그 사이에 다른 변경이 있었다면 덮어써요. 버전을 함께 보내야 안전해요.
> - **"1,000원 빼기"는 안 돼요.** 두 번이면 2,000원이 빠져요. 거래 번호를 붙여야 해요.
> - **문자는 두 통이 갈 수 있어요.** 중요하지 않은 알림이라면 받아들이고, 인증번호라면 업체가 지원하는 중복 방지 번호를 써요.

**2. 계산.** 앱이 3번, 게이트웨이가 3번, 승인 서버가 DB에 3번씩 시도해요. DB가 모두 실패할 때 버튼 한 번에 DB는 최대 몇 번 시도를 받나요? 어떻게 고치겠어요?

> [!success]- 풀이
> `3 × 3 × 3 = 27번`이에요. DB가 힘들어서 실패한 거라면 27배로 밀어붙인 셈이에요. 재시도를 **한 층에서만** 해요. 짧은 연결 오류는 DB와 가장 가까운 승인 서버가, 결과를 못 받은 경우는 멱등 키를 가진 앱이 맡고, 게이트웨이는 `POST`를 재시도하지 않아요. 간격에 무작위를 섞고 재시도 예산을 둬요.

**3. 추적.** 서버 5대가 `{0,1,2}`와 `{3,4}`로 갈라졌어요. 리더는 3번 서버였어요.
- 어느 쪽이 쓸 수 있나요?
- 3번 서버에 쓰기를 보낸 앱은 무엇을 보나요?
- 리더가 아니라 0번 서버에 "읽기"를 보내면 언제나 최신을 볼까요?

> [!success]- 풀이
> - **`{0,1,2}` 쪽이 쓸 수 있어요.** 과반수 3대가 있으니 새 리더를 뽑아요.
> - **3번 서버에 보낸 앱은 답을 못 받거나 시간 초과를 봐요.** 2대에만 복사할 수 있어 확정하지 못하니까요. 안 됐다고 단정하면 안 되고, 같은 번호로 다시 보내요.
> - **0번 서버가 언제나 최신은 아니에요.** 0번이 아직 못 따라온 복제본일 수 있고, 리더라고 믿는 서버도 이미 밀려났을 수 있어요. 최신이 꼭 필요하면 리더가 **과반수에게 아직 리더인지 확인한 뒤** 답해야 해요.

**4. 설계.** 이용자가 반납했는데 자물쇠가 잠겼다는 확인이 안 와요. 요금은 계속 올라가요. 상태와 규칙을 설계하세요.

> [!success]- 풀이
> 상태를 둘로 나눠요. 대여는 `HELD → 반납 요청됨 → 반납됨`, 잠금은 `요청함 → 확인됨 | 모름 → 점검`이에요.
>
> - **이용자가 반납을 누른 시각에 요금을 멈춰요.** 확인이 안 된 책임을 이용자에게 지우지 않아요.
> - **자전거는 확인될 때까지 `AVAILABLE`로 바꾸지 않아요.** 안 잠긴 자전거를 다음 사람에게 주지 않기 위해서예요.
> - **같은 명령 번호로 다시 보내고 상태를 조회해요.** 10분이 지나도 모르면 점검 목록에 올려요.
> - **늦게 온 "열기" 명령은 순서 번호로 버려요.**
> - 나중에 "사실 계속 타고 있었다"가 확인되면 정정 기록을 **더해요.** 지난 기록을 고치지 않아요.

<a id="^p13-s15"></a>

## 15 핵심 요약과 근거 ^p13-s15

**내 말로 설명할 수 있어야 할 문장**

- 답이 없으면 성공도 실패도 아니라 "모름"이에요. 이름을 붙여 저장해요.
- 시간 제한은 사실의 발견이 아니라 그만 기다리겠다는 결정이에요.
- 순서는 시각이 아니라 원인과 결과로 정해요.
- 전달은 여러 번일 수 있어요. 효과를 한 번으로 만들어요.
- 아웃박스는 잃지 않게 하고, 받는 쪽의 번호 기억은 두 번 하지 않게 해요. 둘 다 필요해요.
- 과반수 두 무리는 반드시 겹쳐요. 그래서 확정된 답이 하나예요.
- CAP는 갈라졌을 때의 선택이에요. 일마다 다르게 골라요.
- 락을 쥐었다는 믿음은 멈춤 뒤에 틀릴 수 있어요. 저장소가 마지막에 확인해요.

**확인한 자료** (모두 2026-12-23에 확인)

| 자료 | 뒷받침하는 내용 |
|---|---|
| [Lamport, 1978](https://amturing.acm.org/p558-lamport.pdf) | 먼저 일어남의 정의, 논리 시계의 규칙 |
| [Gilbert·Lynch, CAP에 대한 관점](https://groups.csail.mit.edu/tds/papers/Gilbert/Brewer2.pdf) | 통신이 믿을 수 없을 때 원자적 읽기·쓰기와 모든 요청에 대한 응답을 함께 보장할 수 없음 |
| [Raft 논문(확장판)](https://www.cs.princeton.edu/courses/archive/spring22/cos418/papers/raft.pdf) | 한 임기 한 표, 과반수 확정, 최신 기록을 가진 후보, 명령의 고유 번호 |
| [PostgreSQL 18, 대기 서버](https://www.postgresql.org/docs/18/warm-standby.html) | 기본은 비동기, 동기 복제는 대기 서버의 확인을 기다림 |
| [Kafka 4.2 설계 문서](https://kafka.apache.org/42/design/design/) | 전달 약속 세 가지, 밖의 시스템에는 협조가 필요함 |
| [Amazon Builders' Library, 시간 제한과 재시도](https://builder.aws.com/content/3EumjoZascWd1oZiEgL8ORlv3qE/timeouts-retries-and-backoff-with-jitter) | 재시도의 곱셈(243배), 지터, 재시도 예산, 시간 제한 고르기 |
| [Kleppmann, 분산 락](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html) | 효율과 정확성의 구분, 멈춤 문제, 펜싱 토큰 |

**직접 확인한 것.** 프로세스를 죽이는 실습, PostgreSQL 두 대의 복제와 동기 대기, 가상 장치의 여섯 상황은 실행한 결과예요. **모형인 것.** 시계 오차, 재시도 폭주, 쿼럼, 펜싱, Raft는 계산이나 모의실험이에요. **확인하지 않은 것.** 실제 Kafka와 etcd의 동작, 여러 지역에 걸친 지연, 실제 잠금장치예요.

**다음 파트로 이어지는 질문.** 이렇게 많은 장치가 필요한 것은 우리가 시스템을 **나눴기** 때문이에요. 그럼 승인, 통계, 알림을 정말 나눠야 할까요? 하나로 두면 무엇을 잃고 무엇을 얻을까요? [14번 시스템 아키텍처](14-architecture.md#^p14-s01)로 이어져요.

**이동** [← 12 정보보안](12-security.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md) · [14 시스템 아키텍처 →](14-architecture.md)
