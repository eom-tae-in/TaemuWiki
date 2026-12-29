---
title: 18. CS 통합 실전
part: "18"
tags: [cs]
aliases: [CS 통합 실전, 통합 프로젝트, 응답 유실, 증거, 사건 추적, 멱등 키, 다중 인스턴스 시험, 가상 잠금장치, 사고 분석, 반례]
checked: 2026-12-23
env: JDK 25, PostgreSQL 18, Spring Boot 4.1.4
---

# 18 · CS 통합 실전: 응답이 사라진 상황에서 어떤 증거를 모으면 대여 결과를 설명할 수 있을까요?

**데이터베이스에 남은 승인 기록이 답이에요. 같은 이름표로 다시 물어보면 그 답을 돌려받고, 서버 기록은 그 사이에 무슨 일이 있었는지 이어 줘요.**

![응답이 사라진 뒤 같은 키로 다시 물어 처음 승인 R1을 되찾는 그림](assets/cs18_응답이_사라져도_증거는_남아요.svg)

- 답이 없다는 것은 실패가 아니라 **모름**이에요. 빌려졌을 수도, 아닐 수도 있어요.
- 빌려졌는지는 데이터베이스에 저장이 끝난 승인 기록이 정해요. 화면, 지도, 통계는 정하지 못해요.
- 그 기록을 지키는 코드는 **서버 두 대와 일부러 만든 고장**으로 시험해야 믿을 수 있어요.

**읽고 나면 할 수 있는 것**

- 버튼 한 번이 지나간 길을 그리고, 자리마다 남는 증거를 말할 수 있어요.
- "확인한 사실, 아직 모르는 것, 다음에 가장 싸게 볼 것"을 나눠 적을 수 있어요.
- 일곱 시험(T1\~T7)을 자동으로 채점하고, 틀린 구현이 어느 시험에서 걸리는지 설명할 수 있어요.
- 서버 두 대와 가상 잠금장치에서 무엇이 새로 어려워지는지 말할 수 있어요.
- 여러 원인이 겹친 사고를 원인 하나씩 나눠 확인할 수 있어요.

**이동** [← 17 성능 최적화 및 장애 대응](17-performance.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md)

## 이 파트의 목차

> [!note]- 펼치면 항목과 소절로 바로 갈 수 있어요
> - [01 정의와 등장 배경: 모두 자기 쪽은 정상이라고 해요](#^p18-s01)
> - [02 선수 지식](#^p18-s02)
> - [03 기초 개념: 버튼 한 번은 어디를 지나갈까요?](#^p18-s03)
>   - [3.1 지나간 자리마다 다른 증거가 남아요](#^p18-s03-1) · 전체 지도 다시 그리기
> - [04 핵심 개념: 답이 없을 때 무엇을 사실이라고 말할 수 있을까요?](#^p18-s04)
>   - [4.1 증거마다 말할 수 있는 것과 없는 것이 달라요](#^p18-s04-1) · 사건과 증거
> - [05 내부 동작 원리: 승인 한 건은 안에서 어떻게 흘러갈까요?](#^p18-s05)
>   - [5.1 네 줄에 적힌 같은 번호가 한 번의 커밋을 증명해요](#^p18-s05-1) · 요청 한 건의 전체 추적
>   - [5.2 두 번째 요청은 첫 번째보다 할 일이 적어요](#^p18-s05-2) · 매번 일어나지 않는 일
> - [06 심화 개념: 서버가 둘이 되고 잠금장치가 붙으면 무엇이 달라질까요?](#^p18-s06)
>   - [6.1 서버 안의 자물쇠는 옆 서버를 막지 못해요](#^p18-s06-1) · 두 인스턴스
>   - [6.2 문이 열렸는지는 장치의 답을 받아야 알아요](#^p18-s06-2) · 가상 장치의 네 사건
> - [07 대안과 트레이드오프: 더 단순하게 만들어도 될까요?](#^p18-s07)
> - [08 코드와 실습](#^p18-s08)
>   - [8.1 파일 다섯 개면 승인을 처음부터 끝까지 설명할 수 있어요](#^p18-s08-1) · 설명 가능한 최소 버전
>   - [8.2 줄을 붙잡아 두면 경쟁을 매번 똑같이 재현할 수 있어요](#^p18-s08-2) · 일곱 시험 자동 판정
>   - [8.3 틀린 구현은 서로 다른 시험에서 걸려요](#^p18-s08-3) · 틀린 구현은 실제로 실패할까
>   - [8.4 두 번째 답을 다른 서버가 해도 결과는 같아요](#^p18-s08-4) · 두 인스턴스 시험
>   - [8.5 명령 번호 하나가 모터를 두 번 돌리지 않게 해요](#^p18-s08-5) · 가상 잠금장치
>   - [8.6 Spring은 커밋의 자리를 옮길 뿐 없애지 않아요](#^p18-s08-6) · Spring Boot로 옮기기
> - [09 실무 적용: 사고가 나기 전에 증거를 심어 둬요](#^p18-s09)
> - [10 장애와 해결: 지도도 이상하고, 느리고, 사람들이 계속 눌러요](#^p18-s10)
>   - [10.1 세 원인이 겹치면 증상은 하나로 보여요](#^p18-s10-1) · 운영 사고 분석
> - [11 다른 CS 분야와의 연결: 열여덟 파트가 한 사건에서 만나요](#^p18-s11)
>   - [11.1 모르면 이렇게 잘못 판단해요](#^p18-s11-1) · 00\~17번 연결표
> - [12 흔한 오해](#^p18-s12)
> - [13 면접과 꼬리 질문](#^p18-s13)
> - [14 복습 문제와 해설](#^p18-s14)
> - [15 핵심 요약과 근거](#^p18-s15)
>   - [15.1 처음 질문에 다시 답하기](#^p18-s15-1)

<a id="^p18-s01"></a>

## 01 정의와 등장 배경: 모두 자기 쪽은 정상이라고 해요 ^p18-s01

고객센터에 글이 하나 올라왔어요. "대여 버튼을 눌렀는데 빙글빙글 돌다가 끝났어요. 저 빌린 건가요?"

담당자 넷이 각자 자기 화면을 봐요.

| 담당 | 하는 말 | 틀린 말인가요? | 빠진 것 |
|---|---|---|---|
| 앱 | "응답을 못 받았어요. 실패예요" | 앞 문장은 맞고 뒤 문장은 추측이에요 | 서버가 처리했는지 |
| 네트워크 | "서버까지는 잘 갔어요" | 맞아요 | 돌아온 길 |
| 서버 | "201을 보냈어요. 성공이에요" | 맞아요 | 도착했는지 |
| DB | "승인 R1이 있어요" | 맞아요 | 사용자가 그걸 아는지 |

넷 다 거짓말을 하지 않았어요. **각자 자기 층만 봤을 뿐이에요.** 이 파트에서는 00번부터 17번까지 배운 것을 한 사건에 모아서, 네 사람의 말을 한 줄의 이야기로 이어요.

**이 파트에서 쓰는 말 셋.** **사건(event)은** 어느 시각에 실제로 일어난 일이에요. **증거(evidence)는** 나중에 다른 사람이 다시 봐도 같은 것을 확인할 수 있게 남은 흔적이에요. **가설(hypothesis)은** 증거로 아직 확인하지 않은 설명이에요. "서버가 느린 것 같아요"는 가설이고, "req-1은 19.1ms 걸렸다는 줄이 있어요"는 증거예요.

왜 마지막에 이것을 할까요? 층을 하나씩 배울 때는 나머지 층이 멀쩡하다고 가정해요. 실제 사고는 그 가정이 깨진 틈에서 나요. 커밋은 됐는데 응답이 사라지고, 락은 있는데 서버가 둘인 것처럼요.

<a id="^p18-s02"></a>

## 02 선수 지식 ^p18-s02

이 파트는 새 이론을 거의 더하지 않아요. 아래 질문에 답이 막히면 그 절만 다시 읽고 오세요.

| 이것을 알면 돼요 | 스스로 묻기 | 막히면 |
|---|---|---|
| 고정 데이터와 일곱 시험 | 두 사람의 경쟁(T3)과 같은 요청의 겹침(T7)은 무엇이 달라요? | [00번 4.3 공통 시험 일곱 개](00-overview.md#^p00-s04-3), [11번 5.3 두 사람의 경쟁과 같은 요청의 겹침](11-concurrency.md#^p11-s05-3) |
| 트랜잭션과 커밋 | 커밋 전에 바꾼 값을 다른 연결이 볼 수 있어요? | [07번 4.1 트랜잭션과 ACID](07-databases.md#^p07-s04-1), [07번 5.3 MVCC](07-databases.md#^p07-s05-3) |
| 조건부 갱신 | `update`가 바꾼 줄이 0개면 무슨 뜻이에요? | [07번 4.3 조건부 갱신](07-databases.md#^p07-s04-3) |
| 멱등 키 | 같은 키로 두 번 보내면 왜 안전해요? | [13번 4.5 재시도·백오프·지터와 멱등성](13-distributed-systems.md#^p13-s04-5) |
| 아웃박스 | 커밋과 알림을 왜 따로 보내면 안 돼요? | [13번 4.6 아웃박스와 소비자 중복 제거](13-distributed-systems.md#^p13-s04-6) |
| 풀 대기와 추적 | 연결을 못 빌리면 요청은 어디서 멈춰요? | [07번 6.4 커넥션 풀](07-databases.md#^p07-s06-4), [17번 5.1 느려진 대여 요청 추적](17-performance.md#^p17-s05-1) |

**진단 질문.** 앱은 응답을 못 받았고, 1초 뒤 "내 대여 조회"도 404였어요. 대여는 실패한 걸까요? 답은 [사건과 증거](18-integration.md#^p18-s04-1)에 있어요.

<a id="^p18-s03"></a>

## 03 기초 개념: 버튼 한 번은 어디를 지나갈까요? ^p18-s03

**매번 여섯 걸음을 지나요. 나머지는 가끔이거나, 답한 뒤에 일어나요.**

![앱에서 서버, DB까지 매번 지나는 여섯 단계와 가끔 또는 나중에 일어나는 일을 나눈 지도](assets/cs18_버튼_한_번이_지나가는_길.svg)

- 파란 여섯 걸음은 승인 한 건마다 모두 일어나요.
- 회색 일은 처음이거나 끊긴 뒤에만 일어나요. 그래서 첫 요청만 유독 느릴 수 있어요.
- 보라색 일은 승인의 일부가 아니에요. 늦거나 실패해도 승인은 그대로예요.

<a id="^p18-s03-1"></a>

### 3.1 지나간 자리마다 다른 증거가 남아요 ^p18-s03-1

[00번에서 그린 여행](00-overview.md#^p00-s05-1)을 이제 증거로 다시 그려요. 자리마다 **남는 것**과 **그것으로 말할 수 있는 것**이 달라요.

| 걸음 | 일어나는 일 | 남는 증거 | 이 증거로 말할 수 없는 것 | 자세히 |
|---|---|---|---|---|
| ① 보냄 | 글자가 바이트가 되고, 이름이 주소가 되고, 연결로 나가요 | 앱의 요청 기록, 보낸 시각 | 서버가 받았는지 | [01번 5.1 요청 본문 17바이트 읽기](01-foundations.md#^p01-s05-1), [06번 5.1 신규 연결로 보낸 요청 한 건](06-networking.md#^p06-s05-1) |
| ② 확인 | 토큰으로 누구인지, 그 지역을 써도 되는지 봐요 | 서버의 `401`, `403` 줄 | 자전거가 있는지. 보지도 않았어요 | [12번 5.1 남의 지역 요청이 거절되는 과정](12-security.md#^p12-s05-1) |
| ③ 빌림 | 스레드가 DB 연결을 하나 빌려요. 없으면 기다려요 | 풀 대기 시간 | 왜 연결이 모자랐는지 | [03번 5.1 DB 응답을 기다리는 스레드](03-operating-systems.md#^p03-s05-1), [11번 6.1 스레드 풀](11-concurrency.md#^p11-s06-1) |
| ④ 바꿈 | 색인으로 줄을 찾고, 잠그고, 조건이 맞으면 바꿔요 | 바뀐 줄의 수, 락을 기다린 시간 | 최종으로 남았는지. 아직 되돌릴 수 있어요 | [07번 4.4 B+ 트리와 복합 인덱스](07-databases.md#^p07-s04-4), [07번 6.2 락과 데드락](07-databases.md#^p07-s06-2) |
| ⑤ 커밋 | 네 줄이 한꺼번에 정해져요 | **DB의 줄과 트랜잭션 번호** | 사용자가 아는지 | [07번 5.4 로그와 복구](07-databases.md#^p07-s05-4) |
| ⑥ 돌려줌 | 결과를 글자로 바꿔 보내요 | 서버의 `201` 줄 | 앱에 도착했는지 | [06번 5.4 사라진 응답을 네 가지 사실로 나누기](06-networking.md#^p06-s05-4) |

**정확히 말하면** 커밋이 경계선이에요. 커밋 앞에서 끊기면 없던 일이 되고, 뒤에서 끊기면 이미 일어난 일이에요. 앱에서는 두 경우가 똑같이 "답 없음"으로 보여요.

> [!note]- 더 깊이: 요청을 보낼 때 이름을 주소로 바꾸는 일은 매번 할까요?
> 운영체제나 라이브러리가 주소를 기억하고 있으면 건너뛰어요. 이미 열린 연결을 다시 쓰면 이름 풀이와 연결 열기를 둘 다 건너뛰어요. [매번 일어나지 않는 일](18-integration.md#^p18-s05-2)에서 실제로 세어 봐요.

<a id="^p18-s04"></a>

## 04 핵심 개념: 답이 없을 때 무엇을 사실이라고 말할 수 있을까요? ^p18-s04

**"답을 못 받았다"까지만 사실이에요. 그 아래에는 서로 다른 세 가지 일이 숨어 있어요.**

![답이 없다는 같은 관찰 아래에 커밋 전 실패, 커밋 뒤 유실, 처리 중이라는 세 가지 사실이 있는 그림](assets/cs18_같은_침묵_다른_사실.svg)

- 앱의 화면만 보고는 실패인지, 답만 사라졌는지, 처리 중인지 구분할 수 없어요.
- 조회에서 `200`이 나오면 빌린 것이 확실해요. `404`는 아직 아무것도 확정하지 못해요.
- 같은 이름표로 **다시 보내면** 셋 모두에서 안전하게 한 가지 결론으로 모여요.

<a id="^p18-s04-1"></a>

### 4.1 증거마다 말할 수 있는 것과 없는 것이 달라요 ^p18-s04-1

답이 없을 때는 확실하고 값싼 것부터 봐요. 아래 순서로 물으면 대부분 두 걸음 안에 끝나요.

![답이 없을 때 k1로 조회하고, 404면 같은 k1로 다시 보내 결론을 얻는 순서](assets/cs18_답이_없을_때_묻는_순서.svg)

**왜 404에서 멈추면 안 될까요?** 실습에서 첫 요청을 3초 동안 재우고 그 사이에 조회했더니 404였어요. 끝난 뒤에 다시 조회하니 200과 R1이 나왔어요. 404를 받고 "실패했네"라며 다른 자전거를 새 키로 빌리면 두 대를 빌리게 돼요. [선수 지식](#^p18-s02)의 진단 질문의 답이 이것이에요. **404만으로는 실패라고 말할 수 없어요.**

**정확히 말하면** 증거의 힘은 이렇게 달라요.

| 증거 | 확실히 말해 주는 것 | 말해 주지 못하는 것 | 보는 값 |
|---|---|---|---|
| 앱의 시간 초과 | 정한 시간 안에 답을 못 받았다 | 서버가 처리했는지 | 공짜 |
| 조회 `200 R1` | 승인 R1이 커밋돼 있다 | 앱이 그 사실을 언제 알았는지 | 요청 한 번 |
| 조회 `404` | 그 순간 커밋된 승인이 없다 | 실패인지, 처리 중인지 | 요청 한 번 |
| 같은 키로 다시 보낸 답 | 이 부탁의 최종 결과 | 첫 요청이 왜 늦었는지 | 요청 한 번 |
| 서버의 로그 한 줄 | 그 서버가 거기까지 했다 | 로그가 없을 때 안 했다는 것 | 검색 |
| DB의 줄 | 원본의 지금 상태 | 그 전에 어떤 값이었는지 | DB 접근 권한 |

**로그가 없다는 것은 증거가 약해요.** 로그는 프로세스가 갑자기 죽거나, 디스크가 차거나, 표본만 남기면 빠져요. DB의 승인은 커밋과 함께 남으니 빠지지 않아요. 둘이 어긋나면 DB를 믿고, 로그가 왜 빠졌는지를 따로 조사해요.

**세 가지 질문으로 적어요.** 사건마다 아래 세 줄을 채우면 추측이 사실처럼 퍼지는 것을 막을 수 있어요. 커밋 뒤에 응답이 사라진 경우를 예로 적어 볼게요.

- **확인한 사실은?** 앱은 req-1의 답을 못 받았어요. DB에는 k1의 승인 R1이 한 건 있고 B17은 버전 8이에요.
- **아직 모르는 것은?** 응답이 서버와 앱 사이 어디에서 사라졌는지요.
- **다음에 가장 싸게 볼 것은?** 사용자를 돕는 데는 더 볼 것이 없어요. R1을 돌려주면 끝이에요. 길을 고치려면 중간 장비의 연결 끊김 기록을 봐요.

마지막 줄이 중요해요. **사용자에게 답하는 데 필요한 증거와 원인을 고치는 데 필요한 증거는 달라요.** 앞의 것이 거의 항상 더 싸고 급해요.

<a id="^p18-s05"></a>

## 05 내부 동작 원리: 승인 한 건은 안에서 어떻게 흘러갈까요? ^p18-s05

**서버는 연결을 빌려 데이터베이스에 차례로 묻고, 한꺼번에 저장한 뒤에야 성공이라고 답해요.**

![서버 안에서 보낸 19.1ms를 풀 멱등 자전거 승인 커밋과 나머지로 나눈 시간 막대](assets/cs18_승인_한_건의_시간.svg)

- 이 한 번에서는 DB에 묻고 기다린 시간이 절반쯤이었어요.
- 이름을 붙이지 않은 구간은 느려져도 이유를 말할 수 없어요.
- 숫자는 방금 켠 서버에서 잰 한 번이에요. 평소 속도가 아니에요.

<a id="^p18-s05-1"></a>

### 5.1 네 줄에 적힌 같은 번호가 한 번의 커밋을 증명해요 ^p18-s05-1

![자전거 승인 멱등 기록 알릴 일 네 줄의 트랜잭션 번호가 모두 33216이고, 통계는 나중에 33217로 바뀐 그림](assets/cs18_네_줄이_같은_번호.svg)

자전거, 승인, 멱등 기록, 알릴 일을 한 트랜잭션이 함께 썼어요. 통계만 번호가 달라요. 답을 보낸 뒤에 다른 트랜잭션이 따로 바꿨으니까요. 그 사이에 지도를 본 사람은 이미 나간 B17까지 세어서 2대라고 봤어요.

![앱이 서버에 요청하고 서버가 DB에 쓰고 커밋한 뒤 답하고, 일꾼이 나중에 통계와 지도를 바꾸는 순서](assets/cs18_승인_한_건의_대화.svg)

**정확히 말하면** 그 번호는 PostgreSQL이 줄마다 숨겨 두는 `xmin`이에요. [공식 문서](https://www.postgresql.org/docs/18/ddl-system-columns.html)는 "이 줄 버전을 넣은 트랜잭션의 번호"라고 설명해요. 갱신도 새 버전을 넣는 일이라 `xmin`이 바뀌어요([07번 5.3 MVCC](07-databases.md#^p07-s05-3)). 그래서 나중에 다른 트랜잭션이 그 줄을 고치면 이 증거는 사라져요. 번호는 32비트라 아주 오래 쓰면 다시 돌아오니, 몇 달 뒤의 증거로 쓰면 안 돼요.

**실제로 보면** 요청 한 건을 처음부터 끝까지 따라가 봤어요. 아래 원본에서 `[2]`의 요청 하나가 `[4]`의 네 줄, `[7]`의 로그 두 줄과 이어져요. 다리는 `req-1`과 `33216`이에요.

> [!quote]- 실행 기록 원본: 지도 두 번, 승인 한 건, DB의 번호, 서버 로그
> ```text title="labs/18/trace.out"
> [1] 지도 보기 두 번. 같은 연결을 다시 써요
> {"available":2,"age_ms":1,"from":"db"}
>   이름 풀이 0.000031초, 연결 0.000235초, 첫 바이트 0.295242초, 새로 연 연결 1개
> {"available":2,"age_ms":39,"from":"cache"}
>   이름 풀이 0.000029초, 연결 0.000000초, 첫 바이트 0.002147초, 새로 연 연결 0개
> [2] 대여 승인 한 건
> {"approval_id":"R1","bike_id":"B17","state":"HELD"}
>   이름 풀이 0.000028초, 연결 0.000213초, 첫 바이트 0.025633초, 새로 연 연결 1개
> [3] 바로 다시 본 지도
> {"available":2,"age_ms":88,"from":"cache"}
> [4] DB의 줄마다 적힌 트랜잭션 번호(xmin)
>   자전거     | A/B17 HELD 8 | xmin 33216
>   승인       | R1 U1 | xmin 33216
>   멱등 기록  | k1 → R1 | xmin 33216
>   알릴 일    | BIKE_HELD req-1 | xmin 33216
> [5] 1.8초 뒤. 알림이 나간 다음의 통계와 지도
>   통계       | A 지역 확보 1건 | xmin 33217
> {"available":1,"age_ms":1,"from":"db"}
> [6] 결과 조회
> {"approval_id":"R1","bike_id":"B17","state":"HELD"}
> [7] 서버가 남긴 기록
> 13:50:29.257 서버1 e4fd2ebe 가상스레드#34 | | 합계 242.8ms | 200 available:2,age_ms:1,from:db
> 13:50:29.293 서버1 c052997e 가상스레드#45 | | 합계 0.3ms | 200 available:2,age_ms:39,from:cache
> 13:50:29.331 서버1 req-1 가상스레드#47 | 풀 0.1ms 멱등 3.7ms 자전거 2.0ms 승인 1.9ms 커밋 2.4ms | 합계 19.1ms | 201 approval_id:R1,bike_id:B17,state:HELD 새 승인, 트랜잭션 33216
> 13:50:29.342 서버1 70a5ecef 가상스레드#49 | | 합계 0.2ms | 200 available:2,age_ms:88,from:cache
> 13:50:30.300 서버1 req-1 알림 1번: A/B17 확보됨. 통계 +1, 지도 캐시 비움. 남긴 지 971ms 뒤
> 13:50:31.388 서버1 3386c0e6 가상스레드#51 | | 합계 3.8ms | 200 available:1,age_ms:1,from:db
> 13:50:31.405 서버1 384ac8ef 가상스레드#53 | 풀 0.0ms | 합계 3.9ms | 200 approval_id:R1,bike_id:B17,state:HELD 조회
> ```

층별로 읽으면 이렇게 돼요.

| 층 | 이 출력에서 본 것 | 여기서 알 수 있는 것 |
|---|---|---|
| 이름과 연결 | `[2]`의 새 연결 1개, 0.2ms | 같은 컴퓨터라 거의 공짜예요. 실제 인터넷에서는 왕복 시간이 붙어요 |
| 수신과 스레드 | `가상스레드#47` | 이 요청을 맡은 실행 흐름이에요. 다른 요청과 섞이지 않게 해 주는 꼬리표예요 |
| 객체와 자료구조 | 지도는 `ConcurrentHashMap`에서, 연결은 줄 서는 큐에서 꺼냄 | `from:cache`면 DB에 안 물어봤다는 뜻이에요 |
| 쿼리와 트랜잭션 | 멱등 3.7ms, 자전거 2.0ms, 승인 1.9ms, 커밋 2.4ms | 어느 문장이 느린지 나눠 볼 수 있어요 |
| 결과 전달 | 서버는 19.1ms, 앱이 첫 바이트를 받은 것은 25.6ms | 6.5ms는 서버 기록 바깥에서 지나갔어요 |
| 이벤트와 캐시 | 971ms 뒤에 통계와 지도가 바뀜 | 그동안 지도의 2대는 틀렸지만 승인은 맞았어요 |

**언제 이 추적이 끊어질까요?** 요청 번호를 다음 층으로 넘기지 않으면 끊어져요. 이 서버는 `req-1`을 로그와 알릴 일 양쪽에 적었어요. 일꾼은 답이 나간 뒤에 일하니까, 적어 두지 않았다면 어떤 요청 때문에 통계가 늘었는지 알 수 없었을 거예요.

<a id="^p18-s05-2"></a>

### 5.2 두 번째 요청은 첫 번째보다 할 일이 적어요 ^p18-s05-2

![첫 지도 요청은 295ms, 두 번째는 2ms인 비교와 건너뛴 일의 목록](assets/cs18_첫_요청과_두_번째_요청.svg)

같은 지도를 두 번 물었을 뿐인데 약 140배 차이가 나요. 두 번째에는 연결도, 코드도, 숫자도 이미 준비돼 있었어요. 그래서 "처음 한 번이 느려요"와 "계속 느려요"는 원인이 다른 문제예요.

**정확히 말하면** 295ms의 대부분은 이 실습의 실행 방식 때문이에요. `java 파일.java`로 켜면 [필요한 다른 소스 파일을 실행 중에 컴파일](https://openjdk.org/jeps/458)할 수 있어요. 미리 컴파일해 배포하는 서버에서는 이만큼 크지 않지만, 클래스를 읽고 데우는 비용([08번 6.1 인터프리터와 JIT](08-programming-languages.md#^p08-s06-1)) 자체는 남아요. 요청을 추적할 때는 아래처럼 **언제 일어나는 일인지**부터 표시해요.

| 언제 | 일 | 일어났는지 아는 법 |
|---|---|---|
| **매번** | 권한 확인, 연결 빌리기, SQL, 커밋, 응답 쓰기 | 서버의 요청 한 줄 |
| **가끔** | 이름 풀이, TCP 연결, TLS 확인 | 새로 연 연결의 수 |
| **가끔** | 클래스 읽기, JIT 컴파일, GC, 페이지 폴트 | 켠 직후인지, GC 로그 |
| **가끔** | 체크포인트, 버려진 줄 청소(vacuum), 통계 갱신 | DB의 로그와 통계 표 |
| **구성을 골랐을 때만** | 캐시 채우기, 알릴 일 보내기, 읽기 복제, 부하 나누기 | 설정과 각 부품의 지표 |
| **사고나 배포 때만** | 재전송, 리더 교체, Pod 교체, 자동 확장 | 오케스트레이터의 사건 기록 |

아래쪽으로 갈수록 드물고, 드물수록 "평소에 없던 일"이라 놓치기 쉬워요. 가끔 느린 요청([17번 3.2 평균과 백분위](17-performance.md#^p17-s03-2))의 원인은 둘째 줄부터 찾는 편이 빨라요.

<a id="^p18-s06"></a>

## 06 심화 개념: 서버가 둘이 되고 잠금장치가 붙으면 무엇이 달라질까요? ^p18-s06

**함께 정해지는 범위는 데이터베이스의 커밋 하나까지예요. 그 바깥은 전부 따로 확인해야 해요.**

![DB 안에서 한 커밋으로 묶이는 네 줄과 그 바깥에 있는 앱 서버 지도 잠금장치](assets/cs18_커밋_하나로_묶이는_것.svg)

- 상자 안의 넷은 함께 남거나 함께 사라져요.
- 서버를 하나 더 늘리면 서버 **메모리에 둔 약속**이 서로 달라져요.
- 문이 열렸는지는 DB가 정할 수 없어요. 장치에게 물어야 알아요.

<a id="^p18-s06-1"></a>

### 6.1 서버 안의 자물쇠는 옆 서버를 막지 못해요 ^p18-s06-1

![서버 한 대에서는 자바 락이 두 요청을 줄 세우지만 두 대에서는 둘 다 통과해 승인이 두 건이 되는 비교](assets/cs18_자물쇠가_서버_안에_있으면.svg)

왼쪽은 서버가 하나예요. 두 요청이 같은 자바 락 앞에 줄을 서니 한 명만 승인돼요. 오른쪽은 서버가 둘이에요. 락도 하나씩 따로 있어서 **둘 다 비어 있어요.** 그래서 서버를 둘로 늘려 시험하지 않으면 이 구현은 합격으로 보여요. 그림의 숫자는 모두 [틀린 구현은 실제로 실패할까](18-integration.md#^p18-s08-3) 실습의 결과예요.

**정확히 말하면** `synchronized`가 지키는 범위는 **JVM 프로세스 하나**예요([11번 4.5 보호 장치마다 다른 범위](11-concurrency.md#^p11-s04-5)). 서버를 늘려도 지켜지려면 약속을 모두가 함께 보는 곳에 둬야 해요. 여기서는 DB의 줄이에요. `where status = 'AVAILABLE'`인 갱신은 어느 서버에서 오든 같은 줄에서 만나요.

PostgreSQL의 기본 격리 수준에서 [두 번째 갱신은 첫 번째가 끝날 때까지 기다렸다가 조건을 다시 확인해요](https://www.postgresql.org/docs/18/transaction-iso.html). 첫 번째가 커밋되면 조건이 거짓이 되어 0줄이 바뀌고, 그것이 `409 BIKE_UNAVAILABLE`이 돼요.

**언제 깨질까요?** DB가 하나일 때의 이야기예요. 지역마다 DB를 나누면([16번 4.5 파티셔닝과 샤딩](16-system-design.md#^p16-s04-5)) 같은 지역의 요청이 늘 같은 DB로 가야 이 보장이 이어져요. 뒤늦게 따라오는 복제본에서 읽고 승인을 정해도 깨져요([13번 4.2 복제와 일관성 모델](13-distributed-systems.md#^p13-s04-2)).

> [!warning]
> **스레드 두 개로 시험한 것을 "서버 두 대에서 확인했다"고 적으면 안 돼요.** 실습에서 자바 락을 쓴 구현은 서버 한 대로 채점하면 T1\~T7을 모두 통과했어요. 프로세스를 정말로 둘 띄운 뒤에야 T3에서 떨어졌어요.

<a id="^p18-s06-2"></a>

### 6.2 문이 열렸는지는 장치의 답을 받아야 알아요 ^p18-s06-2

![승인 커밋 명령 전달 장치 실행 확인 응답의 네 사건과 어디서 끊겼는지에 따른 서버의 지식과 장치의 실제 상태](assets/cs18_서버가_아는_것과_문이_열린_것.svg)

승인이 커밋돼도 문은 아직 잠겨 있어요. 답이 안 오면 서버는 장치가 열렸는지 잠겼는지 몰라요. 응답이 사라진 앱과 똑같은 처지예요. 이번에는 **서버가 기다리는 쪽**이고요.

**정확히 말하면** 네 사건의 시각은 다르고, 하나의 트랜잭션으로 묶을 수도 없어요. 모터를 되감는 롤백은 없으니까요. 그래서 규칙을 이렇게 정해요([13번의 상태도](13-distributed-systems.md#^p13-s05-4)를 잇는 규칙이에요).

| 상황 | 할 일 | 하면 안 되는 일 |
|---|---|---|
| 답이 늦음, 사라짐 | **같은 명령 번호**로 다시 보내요. 장치가 이미 했으면 지난 결과를 답해요 | 새 번호로 보내기. 모터가 또 돌아요 |
| 같은 답이 두 번 옴 | 한 번만 반영해요. 이미 확인됨이면 바꾸지 않아요 | 주행을 두 번 시작하기 |
| 세 번 보내도 모름 | 보류하고 사람을 불러요. 자전거는 HELD로 둬요 | 시간이 지났으니 열렸다고 치기 |
| 복구 | 먼저 장치의 상태와 실행 이력을 **읽고**, 그다음에 다시 열지 취소할지 정해요 | 상태를 안 보고 승인부터 취소하기. 열린 자전거가 주인을 잃어요 |

**재시도해도 되는 조건**은 셋이에요. 장치가 명령 번호를 기억하고, 같은 번호면 모터를 다시 돌리지 않고, 늦게 온 옛 명령을 무시할 수 있어야 해요. 셋 중 하나라도 없으면 다시 보내기 전에 상태부터 물어요. 이 실습의 장치는 앞의 둘을 갖췄고, 마지막 조건은 [13번 5.3 장치 실행 후 응답 유실](13-distributed-systems.md#^p13-s05-3)의 실습에서 확인했어요.

**주행 시작은 장치의 확인 응답이 온 뒤에만** 적어요. 승인했을 때나 명령을 보냈을 때 적으면 문이 안 열린 사람에게 요금이 붙어요. 승인 규칙은 그대로예요. `HELD`는 처음부터 "가져가기로 정해졌다"까지만 뜻했으니까요.

<a id="^p18-s07"></a>

## 07 대안과 트레이드오프: 더 단순하게 만들어도 될까요? ^p18-s07

통합 프로젝트라고 부품이 많아야 하는 것은 아니에요. **일곱 시험을 통과하는 가장 작은 구조**가 무엇인지 실제로 줄여 봤어요.

![승인과 멱등 기록을 나눈 표 셋 구조와 승인 표에 키를 함께 적은 표 둘 구조의 비교](assets/cs18_표_셋과_표_둘.svg)

| 구조 | 부품 | 일곱 시험 (서버 1개 / 2개) | 얻는 것 | 잃는 것 |
|---|---|---|---|---|
| 최소 버전 | DB 하나, 승인 관련 표 셋 | 통과 / 통과 | 이 책의 기준 | |
| **표를 하나 줄인 구현** | 승인 표에 멱등 키를 함께 적음. 표 둘 | **통과 / 통과** | 쓰기가 두 번 줄고 코드가 짧아져요 | 승인을 지우면 멱등 기록도 사라져요. 반납, 취소처럼 다른 작업이 생기면 작업마다 따로 만들어야 해요 |
| 서버 한 대 + 자바 락 | 락 하나 | 통과 / **두 사람 경쟁(T3) 실패** | 가장 짧은 코드 | 서버를 못 늘려요. 배포 중에 잠깐 둘이 떠도 깨져요 |
| Redis 분산 락을 더함 | 부품 하나 추가 | 시험하지 않음 | 이 요구에는 없음 | 락이 만료되면 둘이 들어올 수 있어 결국 DB의 조건이 필요해요([13번 6.1 분산 락의 한계](13-distributed-systems.md#^p13-s06-1)) |
| 승인을 큐로 처리 | 큐와 일꾼 추가 | 시험하지 않음 | 몰릴 때 버텨요 | 바로 답할 수 없어 "접수됨"이라는 상태와 화면이 새로 필요해요 |
| 서비스를 나누고 Saga | 서비스와 큐 추가 | 시험하지 않음 | 팀이 따로 배포해요 | 한 커밋이 사라져요. 보상과 중간 상태가 생겨요([13번 4.7 Saga·보상·분산 트랜잭션](13-distributed-systems.md#^p13-s04-7)) |

**결론.** 성공만 기억한다는 지금의 계약에서는 **표를 하나 줄인 구현으로도 충분해요.** 그래도 이 책은 표를 나눴어요. 승인과 멱등 기록은 지우는 때가 달라서예요. 승인은 요금 때문에 몇 년을 두고, 멱등 기록은 재전송이 끝날 만큼만 둬요. 그런 구분이 필요 없는 서비스라면 합친 쪽을 골라도 옳아요.

Redis 락, 큐, Saga는 **이 요구를 만족하는 데 필요하지 않아요.** 각각 다른 문제를 풀 때 꺼내는 도구예요. 부품을 더하기 전에 "지금 어느 시험이 떨어지는가?"를 먼저 물어요.

> [!note]- 더 깊이: 표를 하나 줄인 구현의 핵심 코드
> `insert into rental_approval (…, idem_key) values (…) on conflict do nothing`이 두 가지 충돌을 한꺼번에 받아요. 같은 키이거나, 이미 진행 중인 승인이 있는 자전거예요. 줄이 안 들어갔으면 같은 키의 승인이 있는지 한 번 더 봐서 둘을 구분해요. 전체 코드는 [Approve.java](../labs/18/Approve.java)의 `twoTables`에 있어요.

<a id="^p18-s08"></a>

## 08 코드와 실습 ^p18-s08

준비물은 JDK 25, PostgreSQL 18, [드라이버](https://jdbc.postgresql.org/) 한 개예요. 아래 명령의 `lib`는 드라이버 jar를 둔 폴더, `lab`은 내 컴퓨터에만 있는 시험용 DB의 비밀번호예요. 모두 `labs/18`에서 실행해요. DB의 `pebble18`이라는 칸만 지우고 다시 만들며, 다른 것은 건드리지 않아요.

**명령: 준비하고 채점하기**

```bash
docker run -d --name cs-pg -e POSTGRES_PASSWORD=lab -e POSTGRES_DB=lab -p 127.0.0.1:5432:5432 postgres:18
cd labs/18
java -cp "lib/*" Judge.java one      # 서버 한 개로 T1~T7
java -cp "lib/*" Judge.java two      # 서버 두 개로 T1~T7
java -cp "lib/*" Judge.java matrix   # 틀린 구현까지 모두 채점. 30초쯤 걸려요
./trace.sh                           # 요청 한 건 추적 (psql과 curl이 필요해요)
```

<a id="^p18-s08-1"></a>

### 8.1 파일 다섯 개면 승인을 처음부터 끝까지 설명할 수 있어요 ^p18-s08-1

![Pebble Approve MapView schema Judge 다섯 파일의 역할과 관계](assets/cs18_최소_버전의_부품.svg)

서버는 프로세스 하나예요. 요청을 받는 [Pebble.java](../labs/18/Pebble.java), 승인하는 [Approve.java](../labs/18/Approve.java), 지도와 알림을 맡는 [MapView.java](../labs/18/MapView.java)로 나눴어요. 처음 데이터와 표는 [schema.sql](../labs/18/schema.sql)에, 채점은 [Judge.java](../labs/18/Judge.java)에 있어요.

채점하는 쪽은 서버의 말을 믿지 않고 DB를 직접 봐요.

핵심은 승인 메서드 안의 SQL 세 줄이에요. 먼저 읽고 판단하지 않고, 쓰면서 확인한 뒤 **바뀐 줄 수**를 봐요.

![멱등 기록 자전거 승인 기록을 차례로 쓰며 바뀐 줄 수에 따라 201과 409가 갈리는 그림](assets/cs18_SQL_세_줄이_답을_정해요.svg)

**코드: 승패를 정하는 한 문장.** 두 사람이 겹치면 `where`의 마지막 조건이 한 명만 통과시켜요.

```java title="labs/18/Approve.java#win"
// 아직 AVAILABLE일 때만 바꿔요. 바뀐 줄이 0이면 누가 먼저 가져간 거예요
int won = t.span("자전거", () -> run(c, """
        update bike set status = 'HELD', version = version + 1
        where tenant_id = ? and bike_id = ? and status = 'AVAILABLE'""",
        q.tenant(), q.bike()));
if (won == 0) {                                     // 멱등 기록도 함께 사라져요
    c.rollback();
    return Pebble.Result.no(409, "BIKE_UNAVAILABLE");
}
```

> [!quote]- 승인 메서드 전체: 멱등 기록부터 커밋까지, 그리고 같은 키가 다시 왔을 때
> ```java title="labs/18/Approve.java#right"
> static Pebble.Result right(Connection c, Pebble.Request q, Pebble.Trace t) throws SQLException, InterruptedException {
>     c.setAutoCommit(false);
>     // 이 부탁을 처음 받았나? 같은 키가 처리 중이면 그 트랜잭션이 끝날 때까지 여기서 기다려요
>     int first = t.span("멱등", () -> run(c, """
>             insert into idempotency_record values (?, ?, 'APPROVE', ?, jsonb_build_object('bike_id', ?::text))
>             on conflict do nothing""", q.tenant(), q.user(), q.key(), q.bike()));
>     if (first == 0) return again(c, q);
>     // 아직 AVAILABLE일 때만 바꿔요. 바뀐 줄이 0이면 누가 먼저 가져간 거예요
>     int won = t.span("자전거", () -> run(c, """
>             update bike set status = 'HELD', version = version + 1
>             where tenant_id = ? and bike_id = ? and status = 'AVAILABLE'""",
>             q.tenant(), q.bike()));
>     if (won == 0) {                                     // 멱등 기록도 함께 사라져요
>         c.rollback();
>         return Pebble.Result.no(409, "BIKE_UNAVAILABLE");
>     }
>     // 승인 기록, 다시 보낼 결과, 알릴 일까지가 한 묶음이에요
>     var saved = t.span("승인", () -> row(c, """
>             insert into rental_approval (tenant_id, bike_id, user_id) values (?, ?, ?)
>             returning approval_id, pg_current_xact_id()""", q.tenant(), q.bike(), q.user()));
>     run(c, """
>             update idempotency_record set approval_id = ?::bigint
>             where (tenant_id, user_id, operation, idem_key) = (?, ?, 'APPROVE', ?)""", saved.get(0), q.tenant(), q.user(), q.key());
>     run(c, "insert into outbox (kind, tenant_id, bike_id, request_id) values ('BIKE_HELD', ?, ?, ?)", q.tenant(), q.bike(), q.id());
>     t.span("커밋", () -> { c.commit(); return null; });
>     return Pebble.Result.held(Long.parseLong(saved.get(0)), q.bike(), "새 승인, 트랜잭션 " + saved.get(1));   // 커밋이 끝난 뒤에만 성공이라고 말해요
> }
>
> static Pebble.Result again(Connection c, Pebble.Request q) throws SQLException {
>     var old = row(c, """
>             select request ->> 'bike_id', approval_id from idempotency_record
>             where (tenant_id, user_id, operation, idem_key) = (?, ?, 'APPROVE', ?)""", q.tenant(), q.user(), q.key());
>     c.commit();
>     return old.get(0).equals(q.bike()) ? Pebble.Result.held(Long.parseLong(old.get(1)), q.bike(), "저장해 둔 결과")
>                                        : Pebble.Result.no(409, "KEY_REUSED");
> }
> ```

**왜 이 순서일까요?** 멱등 기록을 **먼저** 넣어야 같은 요청 두 통이 자전거까지 가기 전에 만나요. 자전거를 먼저 바꾸면 두 번째 통은 자기 자신에게 져서 `409`를 받아요. 순서 하나가 겹친 요청의 답을 바꿔요.

**코드: 결과 조회.** 읽기만 하고 아무것도 바꾸지 않아요.

```java title="labs/18/Approve.java#find"
/** 결과 조회. 404는 '아직 커밋된 승인이 없다'일 뿐, '실패했다'가 아니에요.
    처리 중일 수도 있어요 */
static Pebble.Result find(Connection c, Pebble.Request q) throws SQLException {
    var r = row(c, """
            select a.approval_id, a.bike_id
            from idempotency_record i join rental_approval a using (approval_id)
            where (i.tenant_id, i.user_id, operation, i.idem_key) = (?, ?, 'APPROVE', ?)""",
            q.tenant(), q.user(), q.key());
    if (r == null) return Pebble.Result.no(404, "NOT_FOUND");
    var held = Pebble.Result.held(Long.parseLong(r.get(0)), r.get(1), "");
    return new Pebble.Result(200, held.body(), "조회");
}
```

**코드: 연결을 빌리고 반드시 돌려주기.** `finally`가 없으면 예외가 날 때마다 연결이 하나씩 사라져요.

```java title="labs/18/Pebble.java#borrow"
// 연결 빌리기. 2초까지만 기다려요
Connection c = t.span("풀", () -> pool.poll(2, TimeUnit.SECONDS));
if (c == null) return Result.no(503, "BUSY");
try {
    if (q.bike == null) return Approve.find(c, q);
    return Approve.MODES.get(System.getenv().getOrDefault("MODE", "right")).approve(c, q, t);
} catch (SQLException e) {
    // 연결이 죽었으면 새로 채워요
    try { c.rollback(); } catch (SQLException broken) { c.close(); c = connect(); }
    boolean waited = "55P03".equals(e.getSQLState());          // 줄 앞에서 2초를 넘겼어요
    if (waited) return t.now.equals("멱등") ? Result.no(409, "IN_PROGRESS") : Result.no(503, "BUSY");
    return new Result(500, "{\"error\":\"INTERNAL\"}", e.getMessage().lines().findFirst().orElse(""));
} finally { c.setAutoCommit(true); pool.add(c); }              // 반드시 돌려줘요
```

권한 확인은 이 코드보다 **앞에** 있어요. 허용되지 않은 지역의 요청은 그 지역 데이터에 닿지도 않아요.

> [!quote]- 요청을 받는 메서드 전체: 누구인지, 해도 되는지, 본문이 맞는지
> ```java title="labs/18/Pebble.java#handle"
> static Result handle(HttpExchange ex, Trace t, String requestId) throws Exception {
>     String user = USERS.get(Objects.requireNonNullElse(ex.getRequestHeaders().getFirst("Authorization"), "").replace("Bearer ", ""));
>     if (user == null) return Result.no(401, "LOGIN_REQUIRED");                                 // 누구인가
>     Matcher path = Pattern.compile("/v1/tenants/(\\w+)/(rental-approvals|map)").matcher(ex.getRequestURI().getPath());
>     if (!path.matches()) return Result.no(404, "NO_SUCH_PATH");
>     String tenant = path.group(1);
>     if (!REGIONS.get(user).contains(tenant)) return Result.no(403, "FORBIDDEN");               // 해도 되는가. DB를 보기 전에 막아요
>     if (path.group(2).equals("map")) return new Result(200, MapView.read(tenant), "");
>     String key = ex.getRequestHeaders().getFirst("Idempotency-Key");
>     if (ex.getRequestMethod().equals("GET")) key = Objects.requireNonNullElse(ex.getRequestURI().getQuery(), "").replace("key=", "");
>     if (key == null || key.isBlank()) return Result.no(400, "KEY_REQUIRED");
>     Matcher body = Pattern.compile("\\{\"bike_id\":\"(\\w{1,20})\"}").matcher(new String(ex.getRequestBody().readAllBytes(), "UTF-8").strip());
>     if (ex.getRequestMethod().equals("POST") && !body.matches()) return Result.no(400, "BAD_BODY");
>     var q = new Request(requestId, tenant, user, key, body.matches() ? body.group(1) : null);
>
>     // 연결 빌리기. 2초까지만 기다려요
>     Connection c = t.span("풀", () -> pool.poll(2, TimeUnit.SECONDS));
>     if (c == null) return Result.no(503, "BUSY");
>     try {
>         if (q.bike == null) return Approve.find(c, q);
>         return Approve.MODES.get(System.getenv().getOrDefault("MODE", "right")).approve(c, q, t);
>     } catch (SQLException e) {
>         // 연결이 죽었으면 새로 채워요
>         try { c.rollback(); } catch (SQLException broken) { c.close(); c = connect(); }
>         boolean waited = "55P03".equals(e.getSQLState());          // 줄 앞에서 2초를 넘겼어요
>         if (waited) return t.now.equals("멱등") ? Result.no(409, "IN_PROGRESS") : Result.no(503, "BUSY");
>         return new Result(500, "{\"error\":\"INTERNAL\"}", e.getMessage().lines().findFirst().orElse(""));
>     } finally { c.setAutoCommit(true); pool.add(c); }              // 반드시 돌려줘요
> }
> ```

> [!note]- 더 깊이: 표 여섯 개의 정의
> 데이터베이스(07번)의 표 셋에 알릴 일(`outbox`)과 통계(`rental_stats`)를 더했어요. `one_active_approval`은 자전거 한 대에 진행 중인 승인이 둘 생기는 것을 DB가 막는 마지막 문이에요. 코드가 맞다면 이 문에 부딪힐 일은 없어요. 전체는 [schema.sql](../labs/18/schema.sql)에 있어요.

<a id="^p18-s08-2"></a>

### 8.2 줄을 붙잡아 두면 경쟁을 매번 똑같이 재현할 수 있어요 ^p18-s08-2

![두 사람의 경쟁과 같은 요청의 겹침에서 시험이 B17의 줄을 잠근 동안 두 요청이 어디서 기다리는지 보여주는 시간표](assets/cs18_시험이_순서를_붙잡는_방법.svg)

두 요청을 "동시에" 보내면 어떤 날은 겹치고 어떤 날은 안 겹쳐요. 그래서 시험이 먼저 B17의 줄을 잠가요. 두 요청이 DB 안에서 **둘 다 멈춘 것을 확인한 뒤에** 풀어 줘요. 기다리는 자리가 달라서 답도 달라요. 자전거 앞에서 기다린 쪽은 `409`, 멱등 기록 앞에서 기다린 쪽은 같은 R1을 받아요.

서버 코드에는 시험용 멈춤을 넣지 않았어요. 순서는 바깥에서, DB와 네트워크로 붙잡아요. 그래야 채점한 코드와 실제로 쓸 코드가 같아요.

**코드: 둘 다 멈춘 것을 세고 나서 풀기**

```java title="labs/18/Judge.java#gate"
/** 다른 연결로 B17의 줄을 먼저 잠가요.
    두 요청이 DB 안에서 모두 멈춘 것을 확인한 뒤에 풀어요 */
static List<Reply> together(Callable<Reply> a, Callable<Reply> b) throws Exception {
    try (var holder = Pebble.connect(); var s = holder.createStatement()) {
        holder.setAutoCommit(false);
        s.execute("select 1 from bike where tenant_id = 'A' and bike_id = 'B17' for update");
        var f = later(a); waitBlocked(1);
        var g = later(b); long n = waitBlocked(2);
        record.add("  멈춘 곳  B17의 줄을 시험이 잠가 둔 동안 DB 안에서 기다린 요청 "
                + n + "개. 그 뒤에 풀었어요");
        holder.rollback();
        return List.of(f.get(), g.get());
    }
}
```

> [!quote]- DB 안에서 멈춘 요청을 세는 코드
> ```java title="labs/18/Judge.java#wait"
> static long waitBlocked(int want) throws Exception {
>     long n = 0, end = System.nanoTime() + 900_000_000L;
>     for (; System.nanoTime() < end && n < want; Thread.sleep(10)) n = count("""
>             select count(*) from pg_stat_activity
>             where application_name = 'pebble18' and wait_event_type = 'Lock'""");
>     return n;
> }
> ```

그림은 U1이 먼저 줄을 선 경우예요. 판정은 **이긴 사람의 이름을 보지 않아요.** 성공이 1명, 진 쪽이 `409 BIKE_UNAVAILABLE`, 승인이 1건, B17이 버전 8인지만 봐요.

**응답을 잃어버리는 중계기**도 바깥에 뒀어요. 서버가 답을 쓴 것을 확인한 뒤 앱 쪽 연결을 끊어요. 서버가 답을 썼다면 커밋은 이미 끝났으니 "커밋 뒤 유실"이 정확히 재현돼요.

> [!quote]- 응답만 잃어버리는 중계기의 코드
> ```java title="labs/18/Judge.java#dropper"
> /** 응답만 잃어버리는 중계기. 서버의 답이 여기까지 온 것을 확인하고, 앱에는 전하지 않은 채 연결을 끊어요 */
> static String dropper(String base, StringBuffer seen) throws IOException {
>     var door = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
>     Thread.ofVirtual().start(() -> {
>         try (door; var app = door.accept(); var server = new Socket("127.0.0.1", URI.create(base).getPort())) {
>             Thread.ofVirtual().start(() -> { try { app.getInputStream().transferTo(server.getOutputStream()); } catch (IOException e) { } });
>             byte[] b = new byte[4096]; int n = server.getInputStream().read(b);
>             seen.append(new String(b, 0, Math.max(n, 0)).lines().findFirst().orElse("없음"));
>         } catch (IOException e) { seen.append(e); }
>     });
>     return "http://127.0.0.1:" + door.getLocalPort();
> }
> ```

이번에는 자전거를 바꾼 뒤 승인 기록을 넣는 순간에 일부러 고장을 냈어요.

![승인 기록을 넣다 예외가 나면 자전거까지 처음으로 돌아가고 다시 보내면 승인되는 그림](assets/cs18_고장이_나도_남지_않아요.svg)

> [!quote]- 기록 원본: 커밋 뒤 응답이 사라진 시험
> ```text title="labs/18/judge_one.out#T2"
> [T2 커밋 뒤 응답이 사라짐]
>   처음     A/B17 AVAILABLE 7, A/B18 AVAILABLE 7, B/B17 AVAILABLE 7 | 승인 없음 | 멱등 기록 0줄
>   req-1  U1 k1 A/B17 → 응답 없음: 연결이 끊김
>   멈춘 곳  중계기가 서버에게서 받은 것: HTTP/1.1 201 Created. 앱에는 전하지 않고 끊었어요
>   req-2  U1 k1 A/B17 → 201 approval_id:R1,bike_id:B17,state:HELD
>   마지막   A/B17 HELD 8, A/B18 AVAILABLE 7, B/B17 AVAILABLE 7 | 승인 R1(U1, B17) | 멱등 기록 1줄
>   판정     통과
> ```

> [!quote]- 기록 원본: 자전거를 바꾼 뒤 고장 난 시험
> ```text title="labs/18/judge_one.out#T6"
> [T6 자전거를 바꾼 뒤 고장]
>   처음     A/B17 AVAILABLE 7, A/B18 AVAILABLE 7, B/B17 AVAILABLE 7 | 승인 없음 | 멱등 기록 0줄
>   멈춘 곳  승인 기록을 넣는 순간. 이때 밖에서 본 자전거: A/B17 AVAILABLE 7, A/B18 AVAILABLE 7, B/B17 AVAILABLE 7
>   req-1  U1 k1 A/B17 → 500 error:INTERNAL
>   고장 뒤  A/B17 AVAILABLE 7, A/B18 AVAILABLE 7, B/B17 AVAILABLE 7 | 승인 없음 | 멱등 기록 0줄
>   req-2  U1 k1 A/B17 → 201 approval_id:R2,bike_id:B17,state:HELD
>   마지막   A/B17 HELD 8, A/B18 AVAILABLE 7, B/B17 AVAILABLE 7 | 승인 R2(U1, B17) | 멱등 기록 1줄
>   판정     통과
> ```

다시 보낸 승인의 번호가 `R1`이 아니라 `R2`인 까닭은 [롤백해도 번호표는 되돌아가지 않기](https://www.postgresql.org/docs/18/functions-sequence.html) 때문이에요. **승인 번호로 승인 건수를 세면 틀려요.**

**일곱 시험의 기록.** 처음 상태는 모두 같아요. A/B17, A/B18, B/B17이 AVAILABLE 버전 7이고 승인은 없어요. 서버 한 개와 두 개의 결과가 같았어요.

| 시험 | 요청과 키 | 멈춘 위치 | 관찰한 응답 | 마지막 DB |
|---|---|---|---|---|
| T1 정상 승인 | req-1: U1 k1 B17 | 없음 | `201 R1` | B17 HELD 8, 승인 R1 |
| T2 응답 유실 | req-1, req-2: U1 k1 B17 | 서버가 `201`을 쓴 뒤 앱에 닿기 전 | 없음, `201 R1` | B17 HELD 8, 승인 R1 |
| T3 두 사람 경쟁 | req-1: U1 k1, req-2: U2 k2, 둘 다 B17 | 둘 다 자전거 줄 앞 | `201` 하나, `409 BIKE_UNAVAILABLE` 하나 | B17 HELD 8, 승인 1건 |
| T4 다른 요청에 같은 키 | req-1: k1 B17, req-2: k1 **B18** | 없음 | `201 R1`, `409 KEY_REUSED` | B17 HELD 8, B18 AVAILABLE 7 |
| T5 남의 지역 | req-1: U1이 **B 지역** B17 | 없음 | `403` | 전부 처음 그대로 |
| T6 저장 중 고장 | req-1, req-2: U1 k1 B17 | 승인 기록을 넣는 순간 예외 | `500`, `201 R2` | B17 HELD 8, 승인 1건 |
| T7 같은 요청 겹침 | req-1, req-2: U1 k1 B17 | 하나는 자전거 앞, 하나는 멱등 기록 앞 | `201 R1`, `201 R1` | B17 HELD 8, 승인 R1 |

계약에는 있지만 일곱 시험에는 없는 줄도 하나 더 시험했어요. 첫 요청이 3초 걸리는 경우예요. 처리 중의 조회는 `404`, 같은 키의 두 번째 요청은 2초 뒤 `409 IN_PROGRESS`, 끝난 뒤의 세 번째 요청은 첫 요청과 같은 R1이에요.

> [!quote]- "덤" 시험의 기록 원본: 첫 요청이 3초 걸림
> ```text title="labs/18/judge_two.out#덤"
> [덤 첫 요청이 3초 걸림]
>   처음     A/B17 AVAILABLE 7, A/B18 AVAILABLE 7, B/B17 AVAILABLE 7 | 승인 없음 | 멱등 기록 0줄
>   멈춘 곳  승인 기록을 넣기 전에 3초 동안 재웠어요
>   조회   U1 k1 → 404 error:NOT_FOUND
>   req-2  U1 k1 A/B17 → 409 error:IN_PROGRESS
>   req-1  U1 k1 A/B17 → 201 approval_id:R1,bike_id:B17,state:HELD
>   조회   U1 k1 → 200 approval_id:R1,bike_id:B17,state:HELD
>   req-3  U1 k1 A/B17 → 201 approval_id:R1,bike_id:B17,state:HELD
>   마지막   A/B17 HELD 8, A/B18 AVAILABLE 7, B/B17 AVAILABLE 7 | 승인 R1(U1, B17) | 멱등 기록 1줄
>   판정     통과
> ```

**사건마다 세 질문에 답해요.** 원인까지 알 필요가 없는 사건은 거기서 멈춰도 돼요.

| 사건 | 확인한 사실 | 아직 모르는 것 | 가장 싼 다음 증거 |
|---|---|---|---|
| T1 정상 승인 | 승인 1건, 나머지 두 대는 그대로 | 사용자가 화면에서 봤는지 | 앱의 화면 전환 기록 |
| T2 응답 유실 | 승인 R1은 처음부터 있었다 | 응답이 어디서 사라졌는지 | 중간 장비의 연결 끊김 기록 |
| T3 두 사람 경쟁 | 한 명만 이겼고 진 쪽은 이유를 받았다 | 누가 먼저 눌렀는지. 도착 순서와 누른 순서는 달라요 | 두 요청의 서버 도착 시각 |
| T4 다른 요청에 같은 키 | 키가 다른 내용으로 재사용됐다 | 앱의 어느 코드가 키를 다시 썼는지 | 두 요청의 앱 버전과 화면 이름 |
| T5 남의 지역 | 권한 확인에서 막혔고 데이터는 안 읽었다 | 실수인지 시도인지 | 같은 사용자의 다른 `403` 횟수 |
| T6 저장 중 고장 | 아무것도 안 남았고 다시 하니 됐다 | 예외의 근본 원인 | 서버 로그의 첫 예외 줄 |
| T7 같은 요청 겹침 | 두 통이 한 결과로 모였다 | 왜 두 번 보냈는지 | 앱의 시간 제한과 두 번째 전송 시각 |
| 장치의 답이 없음 | 명령을 보냈다 | 문이 열렸는지 | 장치 상태 조회 한 번 |

<a id="^p18-s08-3"></a>

### 8.3 틀린 구현은 서로 다른 시험에서 걸려요 ^p18-s08-3

![여섯 구현을 일곱 시험으로 채점한 표](assets/cs18_어느_시험이_무엇을_잡았나.svg)

시험이 늘 통과하면 시험이 좋은 건지, 아무것도 안 보는 건지 알 수 없어요([10번 6.2 테스트를 의심하는 방법](10-software-engineering.md#^p10-s06-2)). 그래서 실제로 하기 쉬운 실수 넷을 일부러 만들어 채점했어요. **넷 모두 정상 승인은 통과해요.** 평소에는 멀쩡해 보인다는 뜻이에요. 

![읽고 나서 쓰기 자바 락 멱등 기록 없음 커밋 둘의 코드와 실패한 시험을 짝지은 그림](assets/cs18_실수_넷과_걸린_시험.svg)

> [!quote]- 틀린 구현 네 가지의 코드
> ```java title="labs/18/Broken.java#broken"
> /** 읽고 나서 쓰기: 먼저 읽고 나중에 써요. 읽기와 쓰기 사이에 다른 요청이 끼어들 수 있어요 */
> static Pebble.Result readThenWrite(Connection c, Pebble.Request q, Pebble.Trace t) throws SQLException, InterruptedException {
>     c.setAutoCommit(false);
>     if (claim(c, q, t) == 0) return Approve.again(c, q);
>     if (!Approve.row(c, "select status from bike where tenant_id = ? and bike_id = ?", q.tenant(), q.bike()).get(0).equals("AVAILABLE")) { c.rollback(); return Pebble.Result.no(409, "BIKE_UNAVAILABLE"); }
>     t.span("자전거", () -> Approve.run(c, "update bike set status = 'HELD', version = version + 1 where tenant_id = ? and bike_id = ?", q.tenant(), q.bike()));   // 조건이 없어요
>     return finish(c, q, t, true);
> }
> /** 자바 락: 위의 메서드를 synchronized로 감쌌어요. 같은 프로세스 안의 스레드끼리만 막아 줘요 */
> static Pebble.Result jvmLock(Connection c, Pebble.Request q, Pebble.Trace t) throws SQLException, InterruptedException {
>     synchronized (LOCK) { return readThenWrite(c, q, t); }
> }
> /** 멱등 기록 없음: 멱등 키를 받기만 하고 기록하지 않아요 */
> static Pebble.Result noKey(Connection c, Pebble.Request q, Pebble.Trace t) throws SQLException, InterruptedException {
>     c.setAutoCommit(false);
>     if (hold(c, q, t) == 0) { c.rollback(); return Pebble.Result.no(409, "BIKE_UNAVAILABLE"); }
>     return finish(c, q, t, false);
> }
> /** 커밋을 둘로 나눔: 자전거를 먼저 커밋하고, 승인 기록은 다음 트랜잭션에 남겨요 */
> static Pebble.Result twoCommits(Connection c, Pebble.Request q, Pebble.Trace t) throws SQLException, InterruptedException {
>     c.setAutoCommit(true);
>     if (Approve.find(c, q).status() == 200) { c.setAutoCommit(false); return Approve.again(c, q); }
>     if (hold(c, q, t) == 0) return Pebble.Result.no(409, "BIKE_UNAVAILABLE");  // 첫 번째 커밋: 자전거
>     c.setAutoCommit(false);
>     claim(c, q, t);
>     return finish(c, q, t, true);                                              // 두 번째 커밋: 승인 기록
> }
> ```

**가장 고약한 것은 커밋을 둘로 나눈 구현이에요.** 저장 중에 고장이 나면 자전거는 잡혔는데 주인이 없어요. 아무도 못 빌리고, 빌린 사람도 없어요. 두 커밋 사이에 프로세스가 죽으면 실제로 이렇게 남아요.

> [!note]- 더 깊이: 시험마다 나온 실제 결과와, 그 이유를 배운 파트
> | 구현 | 걸린 시험과 실제 결과 | 배운 파트 |
> |---|---|---|
> | 읽고 나서 쓰기 | 두 사람 경쟁: 성공이 2명, 승인 2건, B17 버전 9 | [11번 5.1 갱신이 사라지는 순서](11-concurrency.md#^p11-s05-1) |
> | 자바 락 추가 | 두 사람 경쟁: 서버 1개면 통과, **2개면 승인 2건** | [11번 4.5 보호 장치마다 다른 범위](11-concurrency.md#^p11-s04-5) |
> | 멱등 기록 없음 | 응답 유실: 다시 보냈더니 `409`. 다른 요청에 같은 키: B18까지 빌려짐. 같은 요청 겹침: 두 답이 다름 | [13번 4.5 재시도·백오프·지터와 멱등성](13-distributed-systems.md#^p13-s04-5) |
> | 커밋을 둘로 나눔 | 저장 중 고장: HELD인데 승인 0건, 다시 보내도 `409`. 같은 요청 겹침: 두 답이 다름 | [07번 4.1 트랜잭션과 ACID](07-databases.md#^p07-s04-1) |

**정확히 말하면** 읽고 나서 쓰기와 자바 락은 유일 색인을 뺀 상태로 채점했어요. 색인을 둔 채 읽고 나서 쓰기를 다시 채점하니 승인은 1건으로 지켜졌어요. 그래도 진 쪽은 `409`가 아니라 `500`을 받아서 여전히 실패예요. 색인은 마지막 문이고, 올바른 답을 만드는 것은 코드의 몫이에요.

서버를 둘로 늘려 새로 드러난 실수는 자바 락 하나뿐이에요. 나머지는 서버 한 대에서도 이미 틀렸어요.

> [!quote]- 채점 기록 원본: 구현 여섯 가지, 서버 1개와 2개
> ```text title="labs/18/matrix.out"
> ○ 통과  × 실패  (읽고 나서 쓰는 두 구현은 DB의 유일 색인을 뺀 상태로 채점해요)
>
> 서버  구현                   T1 T2 T3 T4 T5 T6 T7
> 1개   올바른 구현            ○  ○  ○  ○  ○  ○  ○
> 2개   올바른 구현            ○  ○  ○  ○  ○  ○  ○
> 1개   표를 하나 줄인 구현    ○  ○  ○  ○  ○  ○  ○
> 2개   표를 하나 줄인 구현    ○  ○  ○  ○  ○  ○  ○
> 1개   읽고 나서 쓰기         ○  ○  ×  ○  ○  ○  ○
> 2개   읽고 나서 쓰기         ○  ○  ×  ○  ○  ○  ○
> 1개   읽고 쓰기 + 자바 락    ○  ○  ○  ○  ○  ○  ○
> 2개   읽고 쓰기 + 자바 락    ○  ○  ×  ○  ○  ○  ○
> 1개   멱등 기록 없음         ○  ×  ○  ×  ○  ○  ×
> 2개   멱등 기록 없음         ○  ×  ○  ×  ○  ○  ×
> 1개   커밋을 둘로 나눔       ○  ○  ○  ○  ○  ×  ×
> 2개   커밋을 둘로 나눔       ○  ○  ○  ○  ○  ×  ×
>
> 왜 실패했나
>   서버 1개, 읽고 나서 쓰기, T3: 성공이 2명 / 진 쪽의 답이 다름 / 승인이 2건 / 자전거 상태가 다름: A/B17 HELD 9, A/B18 AVAILABLE 7, B/B17 AVAILABLE 7
>   서버 2개, 읽고 나서 쓰기, T3: 성공이 2명 / 진 쪽의 답이 다름 / 승인이 2건 / 자전거 상태가 다름: A/B17 HELD 9, A/B18 AVAILABLE 7, B/B17 AVAILABLE 7
>   서버 2개, 읽고 쓰기 + 자바 락, T3: 성공이 2명 / 진 쪽의 답이 다름 / 승인이 2건 / 자전거 상태가 다름: A/B17 HELD 9, A/B18 AVAILABLE 7, B/B17 AVAILABLE 7
>   서버 1개, 멱등 기록 없음, T2: 다시 보냈더니 409 error:BIKE_UNAVAILABLE
>   서버 1개, 멱등 기록 없음, T4: 같은 키로 B18을 요청했더니 201 approval_id:R2,bike_id:B18,state:HELD / 승인이 2건 / 자전거 상태가 다름: A/B17 HELD 8, A/B18 HELD 8, B/B17 AVAILABLE 7
>   서버 1개, 멱등 기록 없음, T7: 두 답이 다름: 201 approval_id:R1,bike_id:B17,state:HELD / 409 error:BIKE_UNAVAILABLE
>   서버 2개, 멱등 기록 없음, T2: 다시 보냈더니 409 error:BIKE_UNAVAILABLE
>   서버 2개, 멱등 기록 없음, T4: 같은 키로 B18을 요청했더니 201 approval_id:R2,bike_id:B18,state:HELD / 승인이 2건 / 자전거 상태가 다름: A/B17 HELD 8, A/B18 HELD 8, B/B17 AVAILABLE 7
>   서버 2개, 멱등 기록 없음, T7: 두 답이 다름: 201 approval_id:R1,bike_id:B17,state:HELD / 409 error:BIKE_UNAVAILABLE
>   서버 1개, 커밋을 둘로 나눔, T6: 자전거 상태가 다름: A/B17 HELD 8, A/B18 AVAILABLE 7, B/B17 AVAILABLE 7 / 다시 처리했더니 409 error:BIKE_UNAVAILABLE / 승인이 0건
>   서버 1개, 커밋을 둘로 나눔, T7: 두 답이 다름: 201 approval_id:R1,bike_id:B17,state:HELD / 409 error:BIKE_UNAVAILABLE
>   서버 2개, 커밋을 둘로 나눔, T6: 자전거 상태가 다름: A/B17 HELD 8, A/B18 AVAILABLE 7, B/B17 AVAILABLE 7 / 다시 처리했더니 409 error:BIKE_UNAVAILABLE / 승인이 0건
>   서버 2개, 커밋을 둘로 나눔, T7: 두 답이 다름: 201 approval_id:R1,bike_id:B17,state:HELD / 409 error:BIKE_UNAVAILABLE
> ```

<a id="^p18-s08-4"></a>

### 8.4 두 번째 답을 다른 서버가 해도 결과는 같아요 ^p18-s08-4

`two`로 실행하면 서버 프로세스가 정말로 둘 떠요. 첫 요청은 8181번, 두 번째 요청은 8182번 포트로 보내요. 응답이 사라진 뒤의 재전송이 다른 서버로 가는, 실제로 가장 흔한 모양이에요.

![서버1이 승인한 뒤 응답이 사라지고 서버2가 DB에서 R1을 찾아 답하는 순서](assets/cs18_다른_서버가_답해도.svg)

서버2는 R1을 만든 적이 없지만 DB에 물어봐서 알았어요. 만약 결과를 서버1의 메모리에만 기억했다면 여기서 `409`가 나왔을 거예요.

아래는 끝에 찍힌 줄이에요. 프로세스 번호가 서로 달라요. 이 줄이 "다중 인스턴스에서 확인했다"고 말할 수 있는 근거예요.

```text title="labs/18/judge_two.out#서버 기록"
[서버 기록]
서버1 준비됨. 프로세스 2224, 포트 8181, 승인 방법 right, 처리한 요청 8개
서버2 준비됨. 프로세스 2227, 포트 8182, 승인 방법 right, 처리한 요청 7개
```

**한계도 적어요.** 두 프로세스는 같은 컴퓨터에 있어요. 서로 다른 컴퓨터의 시계 차이, 한쪽 네트워크만 끊기는 일은 확인하지 못했어요. 이 규칙은 시계를 비교하지 않고 DB의 커밋만 보니 시계 차이의 영향은 받지 않아요. DB와 끊긴 서버는 승인을 못 할 뿐, 잘못 승인하지는 않아요.

<a id="^p18-s08-5"></a>

### 8.5 명령 번호 하나가 모터를 두 번 돌리지 않게 해요 ^p18-s08-5

진짜 장비에는 연결하지 않아요. 장치도 전선도 같은 프로그램 안의 모의 객체예요. 대신 서버가 아는 것은 DB에 적어서, 서버가 꺼졌다 켜져도 이어서 확인하게 했어요.

**명령: 일곱 장면 돌려 보기**

```bash
java -cp "lib/*" LockDesk.java
```

**코드: 확인되지 않은 명령을 같은 번호로 다시 보내기**

```java title="labs/18/LockDesk.java#push"
/** 확인되지 않은 명령을 골라 같은 번호로 다시 보내요. 서버가 새로 켜져도 여기서 시작해요 */
static void push(Device d) throws SQLException {
    for (List<String> w; (w = Approve.row(c, """
            select command_id, tries from lock_command
            where known in ('요청함', '모름')""")) != null; ) {
        String id = w.get(0); int tries = Integer.parseInt(w.get(1)) + 1;
        Approve.run(c, "update lock_command set tries = ? where command_id = ?", tries, id);   // 보내기 전에
        say("서버", id + " 보냄, " + tries + "번째");
        if (send(d, id) != null) { acked(id); continue; }
        String known = tries < 3 ? "모름" : "사람이 확인";
        Approve.run(c, "update lock_command set known = ? where command_id = ?", known, id);
        say("서버", "답이 없음. 열렸는지 " + (tries < 3 ? "모름" : "모른 채 3번. 보류하고 사람을 부름"));
    }
}
```

`acked`는 확인 응답을 반영하는 짧은 메서드예요. `known <> '확인됨'`인 줄만 바꾸니 같은 답이 두 번 와도 주행은 한 번만 시작돼요.

일곱 장면을 한 표로 모았어요. **모터는 어느 장면에서도 한 번만 돌았어요.**

| 장면 | 보낸 횟수 | 서버가 마지막에 아는 것 | 장치 | 모터 |
|---|---|---|---|---|
| 정상 | 1 | 확인됨 | 열림 | 1번 |
| 응답이 늦음 | 2 | 확인됨. 늦은 답은 무시 | 열림 | 1번 |
| 응답이 두 번 | 1 | 확인됨. 두 번째는 무시 | 열림 | 1번 |
| 응답이 사라짐 | 2 | 확인됨 | 열림 | 1번 |
| 명령이 사라짐 | 2 | 확인됨 | 열림 | 1번 |
| 보낸 직후 서버가 꺼짐 | 2 | 확인됨. DB의 `요청함`을 보고 이어 감 | 열림 | 1번 |
| 장치가 꺼져 있음 | 3, 사람이 본 뒤 1 | 보류했다가 확인됨 | 열림 | 1번 |

마지막 장면은 사람이 끼어드는 흐름이라 원본을 펼쳐 읽어 볼 만해요. 복구가 **읽기부터** 시작해요. 사람은 장치를 켜고, 잠겨 있고 실행한 명령이 없다는 것을 확인한 다음에야 같은 번호로 다시 보내요.

> [!quote]- 마지막 장면의 기록 원본: 장치가 꺼져 있음
> ```text title="labs/18/LockDesk.out#장치가 꺼져"
> [장치가 꺼져 있음]
>   서버: 승인 R1은 이미 커밋됨(HELD). 열기 명령을 DB에 적어 둠
>   서버: R1-open 보냄, 1번째
>   전선: R1-open 명령이 닿지 않음
>   서버: 답이 없음. 열렸는지 모름
>   서버: R1-open 보냄, 2번째
>   전선: R1-open 명령이 닿지 않음
>   서버: 답이 없음. 열렸는지 모름
>   서버: R1-open 보냄, 3번째
>   전선: R1-open 명령이 닿지 않음
>   서버: 답이 없음. 열렸는지 모른 채 3번. 보류하고 사람을 부름
>   사람: 장치를 켜고 상태를 읽음: 잠김, 실행한 명령 []
>   사람: 열린 적이 없으니 같은 번호로 다시 보내게 함
>   서버: R1-open 보냄, 1번째
>   장치: R1-open 실행, 모터 1번째
>   서버: R1-open 확인됨. 이제 주행 시작
>   결과   서버가 아는 것: 확인됨 / 장치: 열림, 모터 1번
> ```

`push`에서 보내기 **전에** 횟수를 적는 줄도 봐 주세요. 보내고 나서 적으면, 보낸 직후 꺼졌을 때 "보낸 적 없음"으로 남아요. 틀리더라도 "보냈을지도 모름" 쪽으로 틀려야 안전해요. 같은 번호로 다시 보내는 것은 해가 없으니까요.

<a id="^p18-s08-6"></a>

### 8.6 Spring은 커밋의 자리를 옮길 뿐 없애지 않아요 ^p18-s08-6

![최소 버전의 begin SQL commit이 Spring에서는 Transactional 메서드의 시작과 끝으로 옮겨 간 비교](assets/cs18_커밋의_자리.svg)

같은 규칙을 Spring Boot 4.1.4로 옮겼어요. 승인하는 SQL은 그대로예요(알릴 일은 빼고 옮겼어요). `@Transactional`이 붙은 메서드에 들어갈 때 트랜잭션이 시작되고, 정상으로 나오면 커밋, `RuntimeException`이 나가면 롤백이에요. 컨트롤러가 `201`을 만드는 시점에는 이미 커밋이 끝나 있어요.

**코드: 졌을 때는 값을 돌려주지 않고 예외를 던져요**

```java title="labs/18/spring/src/main/java/pebble/RentalService.java#win"
int won = db.sql("""
        update bike set status = 'HELD', version = version + 1
        where tenant_id = ? and bike_id = ? and status = 'AVAILABLE'""").params(tenant, bike).update();
// 값을 돌려주면 안 돼요. 정상 종료로 보여서 멱등 기록만 커밋되고 말아요
if (won == 0) throw new Refused("BIKE_UNAVAILABLE");
```

> [!quote]- 서비스의 승인 메서드 전체
> ```java title="labs/18/spring/src/main/java/pebble/RentalService.java#service"
> /** 이 메서드가 끝나면 커밋, 예외가 나가면 롤백이에요. begin과 commit이 안 보일 뿐 자리는 그대로예요 */
> @Transactional
> public Approval approve(String tenant, String user, String key, String bike) {
>     int first;
>     try {
>         first = db.sql("""
>                 insert into idempotency_record values (?, ?, 'APPROVE', ?, jsonb_build_object('bike_id', ?::text))
>                 on conflict do nothing""").params(tenant, user, key, bike).update();
>     } catch (UncategorizedSQLException e) {                            // 앞 요청을 2초 기다렸는데 안 끝났어요(잠금 대기 초과, 55P03)
>         throw "55P03".equals(e.getSQLException().getSQLState()) ? new Refused("IN_PROGRESS") : e;
>     }
>     if (first == 0) {
>         var old = db.sql("""
>                 select request ->> 'bike_id' as bike, approval_id as id from idempotency_record
>                 where (tenant_id, user_id, operation, idem_key) = (?, ?, 'APPROVE', ?)""").params(tenant, user, key).query().singleRow();
>         if (!bike.equals(old.get("bike"))) throw new Refused("KEY_REUSED");
>         return new Approval("R" + old.get("id"), bike, "HELD");
>     }
>     int won = db.sql("""
>             update bike set status = 'HELD', version = version + 1
>             where tenant_id = ? and bike_id = ? and status = 'AVAILABLE'""").params(tenant, bike).update();
>     // 값을 돌려주면 안 돼요. 정상 종료로 보여서 멱등 기록만 커밋되고 말아요
>     if (won == 0) throw new Refused("BIKE_UNAVAILABLE");
>     long id = db.sql("insert into rental_approval (tenant_id, bike_id, user_id) values (?, ?, ?) returning approval_id")
>             .params(tenant, bike, user).query(Long.class).single();
>     db.sql("""
>             update idempotency_record set approval_id = ?
>             where (tenant_id, user_id, operation, idem_key) = (?, ?, 'APPROVE', ?)""").params(id, tenant, user, key).update();
>     return new Approval("R" + id, bike, "HELD");
> }
> ```

> [!quote]- 컨트롤러: 권한 확인과 응답 만들기
> ```java title="labs/18/spring/src/main/java/pebble/RentalController.java#controller"
> @PostMapping("/v1/tenants/{tenant}/rental-approvals")
> ResponseEntity<?> approve(@PathVariable String tenant, @RequestBody Body body,
>                           @RequestHeader("Authorization") String token, @RequestHeader("Idempotency-Key") String key) {
>     String user = USERS.get(token);
>     if (user == null) return error(401, "LOGIN_REQUIRED");
>     if (!REGIONS.get(user).contains(tenant)) return error(403, "FORBIDDEN");          // 트랜잭션을 열기 전에 막아요
>     return ResponseEntity.status(201).body(rentals.approve(tenant, user, key, body.bike_id()));   // 여기로 돌아왔다면 커밋은 끝났어요
> }
> @ExceptionHandler
> ResponseEntity<?> refused(RentalService.Refused e) {
>     var r = ResponseEntity.status(409);
>     if (e.getMessage().equals("IN_PROGRESS")) r.header("Retry-After", "1");
>     return r.body(Map.of("error", e.getMessage()));
> }
> ```

채점기는 HTTP로 묻고 DB를 직접 보기 때문에 **구현이 무엇이든 같은 시험을 쓸 수 있어요.** Spring 서버 두 개를 띄워 그대로 채점했더니 8개를 모두 통과했어요.

**명령: Spring 판을 같은 시험으로 채점하기**

```bash
./spring.sh    # 빌드하고, 8191과 8192에 띄우고, 채점하고, 꺼요
```

옮기다가 두 번 틀렸어요. 둘 다 코드를 읽을 때는 맞아 보였고, 시험이 잡았어요.

| 틀린 생각 | 실제로 일어난 일 | 고친 것 |
|---|---|---|
| "진 쪽은 `409`를 return하면 돼요" | 정상 종료라 **커밋**돼서, 승인 없는 멱등 기록이 남았어요. 두 사람 경쟁 시험이 "진 쪽의 멱등 기록이 남음"으로 실패 | 예외를 던져 롤백해요 |
| "잠금 대기 초과는 `CannotAcquireLockException`으로 와요" | 이 버전에서는 `UncategorizedSQLException`이 와서 `500`이 나갔어요 | SQL 상태 `55P03`을 직접 확인해요 |

**정확히 말하면** Spring은 기본으로 [`RuntimeException`과 `Error`에만 롤백하고, 검사 예외(checked exception)에는 롤백하지 않아요](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/rolling-back.html). `IOException` 같은 검사 예외를 던지면 커밋돼요. 같은 클래스 안에서 메서드를 직접 부르면 프록시를 거치지 않아 트랜잭션 자체가 안 걸려요([09번 6.3 옵서버와 프록시](09-design.md#^p09-s06-3)).

<a id="^p18-s09"></a>

## 09 실무 적용: 사고가 나기 전에 증거를 심어 둬요 ^p18-s09

증거는 사고가 난 뒤에 만들 수 없어요. **승인 기능을 내보내기 전에** 아래를 확인해요.

| 심어 둘 것 | 이 실습에서 | 없으면 생기는 일 |
|---|---|---|
| 요청 번호를 모든 층에 | `req-1`이 로그와 알릴 일에 함께 | 층마다 따로 놀아 이어 붙일 수 없어요 |
| 요청 끝에 한 줄, 구간마다 시간 | `풀 0.1ms 멱등 3.7ms …` | "느려요" 다음 말을 못 해요 |
| 응답을 쓰기 **전에** 로그 | 응답이 끊겨도 처리한 사실이 남음 | 응답이 사라졌을 때 서버 쪽 증거가 비어요 |
| 키로 결과를 조회하는 길 | `GET …?key=k1` | 사용자가 다시 누르는 것밖에 할 수 없어요 |
| 개인정보와 토큰은 빼기 | 로그에 토큰을 안 적음 | 증거가 유출 사고가 돼요([12번 6.4 개인정보 최소화와 로그 마스킹](12-security.md#^p12-s06-4)) |

**화면의 문구도 증거에 맞춰요.** 시간이 초과됐을 때 "대여에 실패했어요"는 틀린 말일 수 있어요. "확인하고 있어요"라고 적고, 뒤에서 같은 키로 조회하거나 다시 보내요.

**숫자마다 허용할 수 있는 어긋남이 달라요.** 지도에 "2대"가 남아 있는 동안 한 대가 나간 상황이에요. 실습에서는 약 1초 동안 실제로 그랬어요.

| 숫자 | 어긋나도 되나요 | 허용할 수 없는 오류 | 어디서 맞추나 |
|---|---|---|---|
| 지도의 "2대" | 몇 초는 괜찮아요. 눌러 보고 `409`를 받으면 돼요 | 이 숫자를 보고 승인하기. 다른 지역의 숫자를 보여 주기 | 알림이 오거나 시간이 지나면 DB에서 다시 |
| 승인에 쓰는 상태 | **안 돼요** | 한 대에 승인이 둘 | DB의 한 줄, 한 커밋 |
| 통계의 "오늘 3건" | 몇 분은 괜찮아요. 언제 기준인지 함께 보여 줘요 | 같은 일을 두 번 세기, 빠뜨린 채 영영 두기 | 알릴 일의 보냄 표시와 같은 커밋 |

**코드 리뷰에서 물을 것.** 커밋 전에 바깥을 부르나요? 성공 응답은 커밋 뒤에 나가나요? 같은 키로 다시 오면요? 이 약속은 서버 메모리에 있나요, DB에 있나요? 시험은 서버 몇 대로 했나요?

<a id="^p18-s10"></a>

## 10 장애와 해결: 지도도 이상하고, 느리고, 사람들이 계속 눌러요 ^p18-s10

<a id="^p18-s10-1"></a>

### 10.1 세 원인이 겹치면 증상은 하나로 보여요 ^p18-s10-1

![초마다 성공 수와 재전송 수, 풀 대기 p99를 막대로 그린 시간표. 4초에 시작해 8초에 완화](assets/cs18_사고의_시간표.svg)

위 그림은 **실제로 돌려서 잰** 작은 사고예요. 4초에 지도 갱신을 멈추고 무거운 통계를 켰더니, 성공은 초당 40건에서 5\~13건으로 줄고 재전송은 107건까지 늘었어요. 새 손님이 아니라 같은 사람이 다시 보낸 요청이 서버를 채웠어요. 아래 이야기는 이것을 바탕으로 꾸민 **가상의** 운영 사고예요. 둘을 섞지 않도록 따로 적어요.

#### 가상 사건: 금요일 저녁의 대여 장애

> [!caution]
> 여기 나오는 시각, 사람 수, 로그는 연습을 위해 **지어낸 것**이에요. 실제 서비스의 기록이 아니에요.

**증상과 영향.** 18시 02분부터 "빌렸는지 모르겠어요", "지도에 있는데 없대요"라는 문의가 와요. 대여 성공이 평소의 4분의 1이에요.

| 시각 (가상) | 증거 (가상) | 그때 할 수 있는 말 |
|---|---|---|
| 17:58 | 운영자가 "오늘의 지역별 통계" 화면을 엶 | 사실. 아직 관계는 몰라요 |
| 18:00 | 지도 캐시의 마지막 갱신이 17:59에 멈춤 | 사실. 지도가 낡아 가요 |
| 18:02 | 첫 문의. `409 BIKE_UNAVAILABLE` 비율 1%에서 9%로 | 사실. 낡은 지도와 맞는 모양이에요 |
| 18:03 | 풀 대기 p99 0ms에서 800ms로, 앱의 재전송 급증 | 사실. 재전송이 **원인인지 결과인지**는 몰라요 |
| 18:05 | DB의 활성 연결 5개 중 5개가 통계 쿼리 | 사실. 승인이 연결을 못 빌리는 이유가 보여요 |
| 18:06 | 누군가 "재전송 공격 같으니 막읍시다" | **가설.** 막기 전에 확인해요 |

**원인 후보.** 증상이 같아도 갈라 볼 증거가 달라요.

| 가설 | 맞다면 보일 것 | 틀렸다면 보일 것 |
|---|---|---|
| 지도가 낡아서 헛걸음이 늘었다 | `409`만 늘고 풀 대기는 0 | 풀 대기도 함께 늘어요 |
| 통계가 연결을 붙잡았다 | 풀의 연결이 통계 쿼리에 있음 | 연결이 놀거나 승인에 있음 |
| 재전송이 부하를 만들었다 | 대기보다 재전송이 **먼저** 늘어요 | 대기가 늘고 0.5초 뒤에 늘어요 |
| 외부 공격이다 | 처음 보는 키가 급증 | **같은 키**가 되풀이돼요 |

**긴급 완화.** 통계 화면을 끄고 지도 갱신을 다시 켜요. 되돌리기 쉽고, 승인 규칙을 건드리지 않아요. **재전송은 막지 않아요.** 같은 키의 재전송은 결과를 몰라서 하는 확인이에요. 막으면 이미 빌린 사람이 영영 모르게 돼요.

#### 실측: 원인을 하나씩만 켜 봤어요

![원인을 하나씩 켠 다섯 실험에서 헛걸음과 재전송, 모르는 승인의 수](assets/cs18_원인을_하나씩_켜_보기.svg)

겹친 채로는 어느 것이 무엇을 일으켰는지 말할 수 없어요. 그래서 [한 번에 변수 하나만](17-performance.md#^p17-s04-4) 바꿨어요. 지도 갱신만 멈추면 헛걸음이 2번에서 39번으로 늘지만 아무도 기다리지 않아요. 통계만 느려지면 대기와 재전송이 폭발해요. 풀을 나누면 재전송만 사라지고 헛걸음은 남아요.

**명령: 사고 다시 만들기**

```bash
java -cp "lib/*" Incident.java     # 50초쯤 걸려요
```

> [!quote]- 실행 기록 원본: 초마다 본 사고와 원인 하나씩 켠 실험
> ```text title="labs/18/Incident.out"
> 초당 40명, 연결 5개, 앱의 제한 시간 0.5초
>
> [1] 초마다 본 사고. 4초부터 7초까지 지도 갱신이 멈추고 통계가 느려져요. 8초에 통계를 끄고 지도를 다시 갱신해요
>   초     성공   보냄 재전송 헛걸음(409) 포기   풀 대기 p99
>    1초    40     42      0        2       0         14ms
>    2초    40     40      0        0       0          0ms
>    3초    40     41      0        1       0          0ms
>    4초     5     56     16        0       0        782ms   ← 사고 시작
>    5초    13    113     72        1       0        816ms
>    6초    13    140    100        0      19       1334ms
>    7초     8    147    107        0      32        827ms
>    8초    91    133     64       29      19        833ms   ← 완화
>    9초    40     42      0        2       0          0ms
>   10초    40     41      0        1       0          0ms
>   끝난 뒤 DB: 승인 391건, 그중 사용자가 모르는 것 61건, 두 번 승인된 자전거 0대
>
> [2] 원인을 하나씩만 켜 봐요 (5초씩)
>   켠 것                 성공   보냄 재전송 헛걸음(409) 포기   풀 대기 p99
>   아무것도 안 켬        200    202      0        2       0          0ms   승인 200건, 그중 사용자가 모르는 것 0건, 두 번 승인된 자전거 0대
>   지도 갱신 멈춤만      199    238      0       39       1          0ms   승인 199건, 그중 사용자가 모르는 것 0건, 두 번 승인된 자전거 0대
>   느린 통계만           112    659    449       10      88        830ms   승인 193건, 그중 사용자가 모르는 것 81건, 두 번 승인된 자전거 0대
>   둘 다                 137    637    418       19      63        822ms   승인 190건, 그중 사용자가 모르는 것 53건, 두 번 승인된 자전거 0대
>   둘 다, 풀은 나눔      200    238      0       38       0          0ms   승인 200건, 그중 사용자가 모르는 것 0건, 두 번 승인된 자전거 0대
> ```

**가장 무서운 숫자는 "사용자가 모르는 것 81건"이에요.** 앱은 네 번 보내고 포기했는데 서버는 뒤늦게 승인했어요. 88명이 실패로 알고 떠났고, 그중 81명의 자전거는 HELD가 됐어요. 커밋 뒤의 응답 유실이 81번 일어난 거예요. 그런데도 **두 번 승인된 자전거는 0대**예요. 느려지고 답을 잃었지만 규칙은 안 깨졌어요. [코드와 실습](#^p18-s08)의 승인 규칙이 사고 내내 그대로였기 때문이에요.

**근본 해결과 재검증.** 연결 다섯 개를 승인용 셋과 통계용 둘로 나눴어요([16번 6.2 몰릴 때 무엇부터 포기할까](16-system-design.md#^p16-s06-2)의 격벽이에요). 똑같이 두 원인을 켜고 다시 재니 재전송과 모르는 승인이 0이 됐어요. 헛걸음 38번은 남았어요. 이건 지도의 문제라 풀을 나눠도 안 고쳐져요. **두 원인에는 두 수정이 필요해요.**

**재발 방지.**

| 할 일 | 종류 | 확인하는 법 |
|---|---|---|
| 승인과 통계의 연결 풀을 나눔 | 막기 | 이 실험을 CI에서 돌려 풀 대기 p99를 확인 |
| 통계 쿼리에 시간 제한 | 막기 | 일부러 느린 쿼리를 넣어 끊기는지 |
| 지도 갱신이 10초 넘게 멈추면 알림 | 빨리 알기 | 갱신을 일부러 멈춰 봄 |
| 포기한 사용자에게 결과를 알림 | 피해 줄이기 | 키로 조회해 "빌려져 있어요"라고 보여 줌 |

**세 질문.** 확인한 사실은 원인별로 증상이 나뉘고 규칙은 안 깨졌다는 것이에요. 아직 모르는 것은 실제 규모에서도 같은 비율인지예요. 가장 싼 다음 증거는 운영 풀의 대기 시간과 통계 쿼리의 실행 시각을 한 그래프에 겹쳐 보는 것이에요.

> [!note]- 더 깊이: 왜 "느린 통계만" 켰는데 헛걸음도 늘었을까요?
> 지도를 새로 읽는 일도 같은 풀에서 연결을 빌려요. 통계가 연결을 붙잡으니 지도 갱신까지 늦어졌어요. 표에서 헛걸음이 2건에서 10건으로 늘어난 것이 그 흔적이에요. 자원을 함께 쓰면 상관없어 보이는 기능끼리 이어져요([14번 5.2 장애 전파와 가용성 계산](14-architecture.md#^p14-s05-2)).

<a id="^p18-s11"></a>

## 11 다른 CS 분야와의 연결: 열여덟 파트가 한 사건에서 만나요 ^p18-s11

<a id="^p18-s11-1"></a>

### 11.1 모르면 이렇게 잘못 판단해요 ^p18-s11-1

![앱 망 서버 DB 장치의 다섯 자리에 00부터 17까지 파트를 놓은 그림](assets/cs18_열여덟_파트가_만나는_길.svg)

요청 한 건이 지나는 자리마다 그 자리를 설명하는 파트가 있어요. 아래 표는 한 줄에 한 파트예요. 마지막 칸이 이 책을 읽은 이유예요. **그 지식이 없으면 내리기 쉬운 틀린 결론**이에요.

| 파트 | 이 사건에서 쓴 원리 | 확인할 로그, 코드, 지표 | 몰랐을 때의 오판 |
|---|---|---|---|
| [00 전체 개요](00-overview.md#^p00-s05-3) | 침묵의 세 가지 뜻, 원본은 한 곳 | 앱의 시간 초과와 DB의 승인 수 | "답이 없으니 실패예요" |
| [01 기초](01-foundations.md#^p01-s05-1) | 글자와 바이트, 본문 17바이트 | `Content-Length`와 실제 바이트 수 | 깨진 본문을 네트워크 탓으로 돌림 |
| [02 컴퓨터 구조](02-architecture.md#^p02-s04-2) | 메모리는 빠르지만 꺼지면 사라짐 | 서버 재시작 시각 | "메모리에 저장했으니 남아 있어요" |
| [03 운영체제](03-operating-systems.md#^p03-s05-1) | 기다리는 스레드는 CPU를 안 씀 | 스레드 상태, CPU 사용률 | "CPU가 10%니 서버는 여유로워요" |
| [04 자료구조](04-data-structures.md#^p04-s04-1) | 해시 표로 키 찾기, 큐로 줄 세우기 | 캐시의 키, 풀의 대기 줄 | 지역을 뺀 키로 A와 B의 B17을 섞음 |
| [05 알고리즘](05-algorithms.md#^p05-s03-3) | 불변식: 승인은 자전거마다 많아야 하나 | 판정 코드의 조건 | "몇 번 돌려 보니 되던데요" |
| [06 네트워크](06-networking.md#^p06-s05-4) | 보냄, 받음, 처리함, 답이 옴은 다름 | 연결 끊김 기록, 새 연결 수 | "서버가 201을 보냈으니 받았을 거예요" |
| [07 데이터베이스](07-databases.md#^p07-s04-3) | 조건부 갱신으로 두 사람 중 하나만 승인 | 바뀐 줄 수, `xmin`, 락 대기 | 경쟁한 두 사용자와 재전송을 같은 원인으로 봄 |
| [08 언어와 컴파일러](08-programming-languages.md#^p08-s06-1) | 처음 실행은 읽고 데우느라 느림 | 켠 시각, 첫 요청의 시간 | 첫 요청 295ms를 평소 성능으로 보고함 |
| [09 객체지향](09-design.md#^p09-s04-2) | 승인 방법을 갈아 끼우고 같은 시험을 씀 | `Approve.Way`, 전략 이름 | 구현마다 시험을 새로 써서 비교를 못 함 |
| [10 소프트웨어 공학](10-software-engineering.md#^p10-s06-2) | 틀린 구현으로 시험을 시험함 | 채점표의 실패 칸 | "모두 통과했으니 안전해요" |
| [11 동시성](11-concurrency.md#^p11-s05-3) | 멱등 기록으로 같은 요청 두 통에 승인 1건 | 어디서 기다리는지 | 자바 락 하나로 서버 두 대를 지킨다고 믿음 |
| [12 보안](12-security.md#^p12-s05-1) | 지역 권한을 DB보다 먼저 확인 | `403` 줄, 토큰 없는 로그 | "화면에 B 지역이 없으니 못 불러요" |
| [13 분산 시스템](13-distributed-systems.md#^p13-s05-3) | 커밋, 명령, 실행, 확인은 별개 | 명령 번호, 장치의 실행 이력 | "승인됐으니 문도 열렸어요" |
| [14 아키텍처](14-architecture.md#^p14-s05-2) | 같은 풀을 쓰면 장애가 번짐 | 통계와 승인이 쓰는 연결 | 통계는 승인과 상관없다고 봄 |
| [15 인프라](15-infrastructure.md#^p15-s05-2) | 풀 60개에서 160개는 상한의 합 | 서버 수 × 풀 크기, DB의 최대 연결 | "느리니 Pod를 늘려요" |
| [16 시스템 설계](16-system-design.md#^p16-s05-1) | 보여 주는 값과 승인하는 값을 나눔 | 캐시의 나이, `409` 비율 | "지도에 2대니 승인해도 돼요" |
| [17 성능과 장애](17-performance.md#^p17-s04-1) | 300건/초 × 0.08초 = 평균 24건, 구간별 추적 | 풀 대기 p99, 구간 시간 | 재전송을 원인으로 보고 막아 버림 |

데이터베이스와 동시성의 줄을 나란히 보세요. 둘 다 결과는 승인 1건이에요. 하지만 하나는 **두 사람 중 하나를 고르는** 일이고, 다른 하나는 **한 사람의 두 통을 하나로 보는** 일이에요. 숫자가 같다고 같은 문제로 다루면 진 사람에게 남의 승인을 주거나, 이긴 사람에게 실패라고 말하게 돼요.

#### 반례: 보관 기간만 바꿨는데 답이 달라져요

![멱등 기록이 남아 있을 때는 R1을 돌려받지만 지워진 뒤에는 409를 받는 그림](assets/cs18_보관_기간이_바꾼_답.svg)

"일곱 시험을 모두 통과했으니 재전송은 언제나 안전해요." 그럴듯하지만 틀려요. 코드를 한 글자도 안 바꾸고 **멱등 기록만 지운 뒤** 같은 요청을 다시 보냈어요.

**출력: 같은 요청을 세 번 보낸 답**

```text title="labs/18/expire.out"
req-1 처음               {"approval_id":"R1","bike_id":"B17","state":"HELD"}  (201)
req-2 기록이 남아 있을 때 {"approval_id":"R1","bike_id":"B17","state":"HELD"}  (201)
      (보관 기간이 지나 멱등 기록을 지웠어요)
req-3 기록이 지워진 뒤    {"error":"BIKE_UNAVAILABLE"}  (409)
DB의 승인: R1 U1 B17
```

U1은 자기가 이미 빌린 자전거를 "다른 사람이 빌렸다"고 안내받아요. 승인은 여전히 한 건이라 데이터는 안 깨졌지만 약속은 깨졌어요. 보관 기간은 저장 비용의 문제처럼 보여도 사실은 **계약의 일부**예요. 앱이 마지막으로 다시 보낼 수 있는 시간보다 길어야 하고, 얼마 동안 유효한지 API 문서에 적어야 해요.

이 반례는 표를 하나 줄인 구현에서는 생기지 않아요. 승인이 남아 있는 한 키도 남으니까요. 대신 승인을 지우는 날 함께 사라져요. **설계 선택마다 깨지는 자리가 옮겨 다녀요.**

**"B17이 확보됐다"를 두 층에서 보기.** DB에게는 트랜잭션 33216이 커밋된 순간 참이 된 말이에요. 사용자에게는 화면에 R1이 뜬 순간 참이 돼요. 정상일 때 둘은 몇 밀리초 차이라 같은 말처럼 들려요. 응답이 사라지면 그 틈이 끝없이 벌어져요. 이 책 전체가 그 틈을 재고, 줄이고, 메우는 이야기였어요.

<a id="^p18-s12"></a>

## 12 흔한 오해 ^p18-s12

![흔한 오해 다섯 가지와 이 파트의 실험에서 나온 반대 증거를 짝지은 그림](assets/cs18_오해를_깨뜨린_실험.svg)

**"응답이 없으면 실패로 처리하고 새 키로 다시 보내면 돼요."**
- 그럴듯한 이유: 대부분의 오류는 정말로 아무 일도 없었어요.
- 반례: 첫 요청이 커밋됐다면 새 키는 새 부탁이에요. B17이면 `409`, 다른 자전거면 두 대를 빌려요.
- 정확한 표현: 같은 의도면 **같은 키**로 다시 보내요.

**"조회해 보니 404예요. 대여가 안 됐어요."**
- 그럴듯한 이유: 없다고 했으니까요.
- 반례: 3초 걸리는 요청의 처리 중에 조회하면 404이고, 끝난 뒤에는 200이에요.
- 정확한 표현: 그 순간 커밋된 승인이 없다는 뜻이에요. 같은 키로 다시 보내서 확정해요.

**"동시성 시험을 스레드 100개로 했으니 서버를 늘려도 괜찮아요."**
- 그럴듯한 이유: 100은 2보다 크니까요.
- 반례: 자바 락 구현은 한 프로세스에서 모두 통과했고, 프로세스 둘에서 승인 2건이 나왔어요.
- 정확한 표현: 스레드 수가 아니라 **프로세스의 경계를 넘었는지**가 달라요.

**"승인 번호가 R2니까 두 건이 승인됐어요."**
- 그럴듯한 이유: 번호가 하나씩 늘어요.
- 반례: 저장 중에 고장을 낸 시험에서 승인은 1건인데 번호는 R2였어요. R1은 롤백됐고 번호만 썼어요.
- 정확한 표현: 번호는 구분하려고 붙여요. 건수는 줄을 세어요.

**"재전송이 몰려서 장애가 났으니 재전송을 막아야 해요."**
- 그럴듯한 이유: 그래프에서 재전송이 가장 크게 솟아요.
- 반례: 통계를 끄자 재전송도 멈췄어요. 풀을 나누니 처음부터 안 생겼어요.
- 정확한 표현: 재전송은 느려진 **결과**였어요. 부하를 키우기는 하니 [간격을 벌리고 횟수를 정해요](13-distributed-systems.md#^p13-s04-5).

<a id="^p18-s13"></a>

## 13 면접과 꼬리 질문 ^p18-s13

### Q18-01 증거와 추측 나누기 (개념형)

대여 응답을 못 받은 사용자가 "저 빌린 건가요?"라고 물어요. 앱의 시간 초과, 서버 로그, DB의 줄 가운데 무엇을 근거로 답하겠어요? 각각은 무엇까지 증명하나요?

> [!success]- 30초 답변
> 원본인 DB에 커밋된 승인 기록을 근거로 답합니다. 앱의 시간 초과는 정한 시간 안에 답을 못 받았다는 것만 증명하고, 커밋 전 실패인지, 커밋 뒤 유실인지, 처리 중인지는 구분하지 못합니다. 서버 로그는 그 서버가 거기까지 처리했다는 증거지만, 로그가 없다고 안 했다는 증거는 아닙니다. 실무에서는 같은 멱등 키로 조회하고, 안 보이면 같은 키로 다시 보내 결과를 확정하겠습니다.

이어서 물을 만한 질문이에요.

- DB에는 승인이 있는데 로그가 없어요. 무엇을 믿나요?
- 조회가 200이면 문도 열린 건가요?

심화 설명과 채점 기준은 [문제집의 Q18-01](../INTERVIEW.md#^q18-01)에 있어요.

### Q18-02 승인 한 건을 끝까지 추적하기 (추적형)

U1의 첫 요청은 서버1이 처리했고 응답이 사라졌어요. 같은 키의 재전송은 서버2로 갔어요. 서버2가 처음 승인 R1을 돌려주기까지 무슨 일이 일어나는지 순서대로 설명하고, 자전거, 승인, 멱등 기록이 한 번에 저장됐다는 것을 무엇으로 증명하겠어요?

> [!success]- 30초 답변
> 서버1은 멱등 기록을 넣고, AVAILABLE일 때만 자전거를 바꾸고, 승인을 넣은 뒤 한 번에 커밋했습니다. 응답은 그 뒤에 사라졌습니다. 서버2는 메모리에 아무 기억이 없지만 같은 키를 넣으려다 이미 있다는 것을 알고, 저장된 내용이 같은지 비교한 다음 R1을 돌려줍니다. 자전거에는 손대지 않습니다. 한 번에 저장됐다는 증거로는 PostgreSQL의 xmin이 세 줄에서 같은지 보겠습니다.

이어서 물을 만한 질문이에요.

- 멱등 기록보다 자전거를 먼저 바꾸면요?
- 서버 두 대에서 시험했다고 말하려면요?

심화 설명과 채점 기준은 [문제집의 Q18-02](../INTERVIEW.md#^q18-02)에 있어요.

### Q18-03 겹친 원인 나누기 (장애·설계형)

금요일 저녁, 대여 성공이 4분의 1로 줄고 `409`와 재전송과 DB 연결 대기가 모두 늘었어요. 팀원이 "재전송 공격 같으니 같은 사용자의 반복 요청을 막자"고 해요. 무엇을 확인하고, 무엇부터 끄고, 근본 해결을 어떻게 검증하겠어요?

> [!success]- 30초 답변
> 재전송은 막지 않고, 같은 키인지 새 키인지부터 확인합니다. 같은 키라면 결과를 몰라 다시 묻는 정상 사용자입니다. 시간순으로 대기와 재전송 중 무엇이 먼저 늘었는지, 연결을 쥔 쿼리가 무엇인지 봅니다. 무거운 통계가 연결을 잡고 있다면 되돌리기 쉬운 통계부터 끕니다. 그다음 원인을 하나씩만 켜는 실험으로 증상을 나누고, 승인과 통계의 연결을 분리한 뒤 같은 실험에서 대기와 재전송이 사라지는지 확인합니다.

이어서 물을 만한 질문이에요.

- 연결 풀을 키우면 안 되나요?
- 사고 중에 데이터가 깨졌는지는 어떻게 아나요?

심화 설명과 채점 기준은 [문제집의 Q18-03](../INTERVIEW.md#^q18-03)에 있어요.

<a id="^p18-s14"></a>

## 14 복습 문제와 해설 ^p18-s14

답을 먼저 적어 본 뒤에 풀이를 펼쳐요.

**1. 증거 고르기.** 앱은 시간 초과, 서버 로그에는 req-7이 없음, DB에는 그 키의 승인 R40이 있어요. 대여는 됐나요? 로그가 없는 것은 어떻게 설명할 수 있나요?

> [!success]- 풀이
> 됐어요. 원본인 DB에 커밋된 승인이 있으니까요. 로그가 없는 이유는 여럿이에요. 커밋 직후 프로세스가 죽었거나, 로그가 아직 수집되지 않았거나, 다른 서버가 처리했는데 한 서버만 검색했을 수 있어요. 사용자에게는 지금 R40이라고 답하고, 로그가 빠진 이유는 따로 봐요.

**2. 예상하기.** `right` 구현에서 멱등 기록을 넣는 문장과 자전거를 바꾸는 문장의 순서를 바꿨어요. 일곱 시험 중 무엇이 달라질까요?

> [!success]- 풀이
> 바꿔서 돌려 보니 **응답 유실과 같은 요청 겹침이 실패**했어요. 다시 보낸 요청이 멱등 기록을 보기도 전에, 자기가 잡아 둔 자전거에 막혀 `409`를 받아요. 다른 요청에 같은 키를 쓴 시험은 B18을 먼저 바꾼 뒤에야 키가 겹친 것을 알게 되니 롤백을 꼭 해야 통과해요. 승인은 끝까지 1건이에요. **데이터는 맞는데 답이 틀리는** 종류의 고장이에요.

**3. 진단하기.** 서버 세 대를 켠 뒤로 하루에 두세 번 B17 한 대에 승인이 두 건 생겨요. 개발 환경에서는 한 번도 안 생겼어요. 가장 먼저 무엇을 의심하고 어떻게 확인하겠어요?

> [!success]- 풀이
> 약속이 서버 메모리에 있는지 의심해요. `synchronized`, 서버 안의 `ConcurrentHashMap` 락, "한 대뿐이라 괜찮은" 코드를 찾아요. 확인은 서버 프로세스를 둘 띄우고 두 사람 경쟁 시험을 돌리는 거예요. 개발 환경에서 안 생긴 것은 서버가 하나였기 때문이에요. 급한 대로 유일 색인을 더하면 두 건은 막지만, 이미 두 건인 데이터부터 정리해야 색인이 만들어져요.

**4. 결정하기.** 잠금장치가 명령 번호를 기억하지 못하는 옛 모델이에요. 열기 명령의 답이 안 왔어요. 다시 보낼까요?

> [!success]- 풀이
> 바로 다시 보내지 않아요. 이미 열렸다면 모터가 또 돌아요. 먼저 상태를 물어요. 열림이면 확인됨으로 적고, 잠김이면 그때 보내요. 상태를 물을 수도 없으면 보류하고 사람이 봐요. 다만 "잠김"을 확인한 직후에 늦은 첫 명령이 도착할 수도 있어요. 그래서 이런 장치에는 완전한 자동 재시도를 약속하지 않아요.

**5. 설계하기.** 멱등 기록의 보관 기간을 정해야 해요. 앱은 최대 네 번 보내고, 사용자가 앱을 껐다 켜면 마지막 요청을 한 번 더 보내요. 무엇을 더 물어보고, 얼마로 하겠어요?

> [!success]- 풀이
> 앱을 며칠 뒤에 켜도 마지막 요청을 보내는지, 고객센터가 며칠 전 요청을 다시 처리하는 일이 있는지 물어요. 앱이 "24시간 지난 요청은 버리고 조회만 한다"고 약속하면 보관은 24시간보다 넉넉히 길게, 예를 들어 사흘로 해요. 이 숫자들은 예시예요. 핵심은 **보관 기간이 재전송할 수 있는 기간보다 길다**는 관계를 문서와 시험에 남기는 것이에요.

**6. 완료 과제.** `Broken.java`에 틀린 구현을 하나 더 만들어 보세요. 커밋하기 **전에** 성공이라고 답하는 구현이에요. 어느 시험이 잡아낼지 먼저 적고, 돌려서 확인하세요.

> [!success]- 풀이
> 승인 기록을 넣고 커밋하는 일을 뒤로 미루고 답부터 보내게 만들어 봤어요. **저장 중 고장 시험이 잡아요.** 앱은 `201`을 받았는데 승인은 0건이니까요. 나머지 여섯은 통과해요. 고장이 없으면 미룬 일이 곧 끝나서 겉으로 멀쩡해 보여요.
>
> 솔직히 적으면, 이 책의 채점기도 **처음에는 이 구현을 통과시켰어요.** DB가 깨끗한지만 보고, 앱이 무슨 답을 받았는지는 안 봤거든요. "고장 났는데 성공이라고 답함"이라는 조건을 더한 뒤에야 잡혔어요. 틀린 구현을 하나씩 만들어 보는 까닭이 이것이에요. 코드보다 시험의 구멍이 먼저 드러나요.

<a id="^p18-s15"></a>

## 15 핵심 요약과 근거 ^p18-s15

<a id="^p18-s15-1"></a>

### 15.1 처음 질문에 다시 답하기 ^p18-s15-1

**응답이 사라진 상황에서 어떤 증거를 모으면 대여 결과를 설명할 수 있을까요?**

1. **DB의 승인 기록.** 그 키의 승인이 커밋돼 있으면 빌린 거예요. 여기서 결과는 끝나요.
2. **같은 키로 다시 보낸 답.** 기록이 안 보일 때, 처리 중이든 실패했든 한 결론으로 모아 줘요.
3. **서버의 요청 기록.** 같은 요청 번호로 이어 보면 어느 걸음까지 갔고 어디서 오래 걸렸는지 나와요.
4. **장치의 실행 이력.** 문이 열렸는지는 이것만이 말해 줘요.
5. **그래도 모르는 것.** 응답이 길의 어디에서 사라졌는지는 중간 장비의 기록이 없으면 끝내 모를 수 있어요. 모른다고 적는 것도 답의 일부예요.

**내 말로 설명할 수 있어야 할 문장**

- 답이 없다는 것은 커밋 전 실패, 커밋 뒤 유실, 처리 중 가운데 하나예요.
- 404는 "커밋된 것이 아직 없다"예요. 실패의 증거가 아니에요.
- 커밋 하나로 묶인 것만 함께 정해져요. 화면, 지도, 통계, 장치는 바깥이에요.
- 서버 메모리의 약속은 서버를 늘리는 순간 깨져요.
- 좋은 시험은 틀린 구현에서 실패해요. 순서는 바깥에서 붙잡아요.
- 겹친 원인은 하나씩 켜 봐야 나뉘어요.
- 멱등 기록의 보관 기간은 비용이 아니라 약속이에요.

**확인한 자료** (모두 2026-12-23에 확인)

| 자료 | 뒷받침하는 내용 |
|---|---|
| [PostgreSQL 18, 시스템 컬럼](https://www.postgresql.org/docs/18/ddl-system-columns.html) | `xmin`의 뜻, 32비트 번호가 다시 돌아온다는 주의 |
| [PostgreSQL 18, 트랜잭션 격리](https://www.postgresql.org/docs/18/transaction-iso.html) | 기다린 갱신이 조건을 다시 확인함, `on conflict do nothing`의 동작 |
| [PostgreSQL 18, 클라이언트 설정](https://www.postgresql.org/docs/18/runtime-config-client.html) | `lock_timeout`은 락을 얻으려는 시도마다 따로 잼 |
| [PostgreSQL 18, 시퀀스 함수](https://www.postgresql.org/docs/18/functions-sequence.html) | 롤백해도 번호가 되돌아가지 않음 |
| [Spring Framework, 선언적 트랜잭션의 롤백](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/rolling-back.html) | 기본 롤백 대상은 `RuntimeException`과 `Error` |
| [JEP 458](https://openjdk.org/jeps/458) | 소스 파일 여러 개를 바로 실행, 실행 중에 컴파일될 수 있음 |

**직접 확인한 것.** 출력은 모두 실행한 결과예요. 서버 한 개와 두 개로 일곱 시험과 추가 시험 하나, 틀린 구현 네 가지, 표를 줄인 구현, Spring Boot 4.1.4 판, 가상 장치 일곱 장면, 사고 재현, 보관 기간 반례를 돌렸어요. 시간은 컴퓨터마다 달라요. 사고 재현의 건수는 돌릴 때마다 조금씩 달라지고, 어느 원인이 무엇을 일으키는지는 세 번 돌려 모두 같았어요.

**확인하지 않은 것.** 서로 다른 컴퓨터에 둔 서버, 실제 인터넷과 휴대폰 앱, 실제 잠금장치, DB 자체의 장애와 복제 전환이에요. [복습 문제](#^p18-s14)의 보관 기간 문제에 나온 24시간과 사흘은 예시로 정한 값이에요. [장애와 해결](#^p18-s10)의 "가상 사건" 표는 지어낸 것이에요.

**이제 어디로 갈까요?** [로드맵](../README.md)의 진행표에서 약했던 파트로 돌아가거나, [면접 문제집](../INTERVIEW.md#^iv-final)의 종합 문제로 다른 상황에 옮겨 보세요. 수강 신청의 마지막 한 자리에서는 이 책의 가정 가운데 무엇이 달라질까요?

**이동** [← 17 성능 최적화 및 장애 대응](17-performance.md) · [로드맵](../README.md) · [용어 사전](../GLOSSARY.md) · [면접 문제집](../INTERVIEW.md)
