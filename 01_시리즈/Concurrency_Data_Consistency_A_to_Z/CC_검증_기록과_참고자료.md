---
tags: [java, spring, database]
---
# 동시성 & 데이터 정합성 검증 기록과 참고자료 ^vr-top

[[CC_학습_로드맵|학습 로드맵]]

> [!abstract] 무엇을 직접 확인했고, 무엇은 확인하지 못했나요?
> 판정은 통과, 실패, 미실행, 확인 불가 넷 중 하나예요. **오류를 일부러 만든 시험의 "통과"는 "예상한 오류를 잡았다"는 뜻**이에요. 고친 코드가 언제나 옳다는 증명이 아니에요.

## 실행 환경

| 항목 | 값 |
|---|---|
| 실행한 날 | 2026년 12월 23일부터 24일까지 |
| 컴퓨터 | 인텔 x86 4코어, 메모리 15GB의 리눅스 컨테이너 한 대. 서버, DB, 브로커, 시험이 모두 여기서 돌았어요 |
| 언어 | Temurin 21.0.13(비교할 때만 25), Kotlin 2.3.21, kotlinx.coroutines 1.10.2 |
| 도구 | Gradle 8.14.3, jcstress 0.16 |
| 스프링 | Spring Boot 4.1.3, Framework 7.0.11, Hibernate 7.4.15, HikariCP 7.0.2, spring-kafka 4.1.3 |
| 데이터베이스 | MySQL 8.4, PostgreSQL 17 |
| 메시지와 캐시 | Kafka 브로커 4.1.1, kafka-clients 4.2.2, Redis 8.12.2, Lettuce 7.5.2, Caffeine 3.2.4, etcd 3.6.5 |

**ARM 컴퓨터(애플 실리콘 등)와 Windows에서는 돌려 보지 못했어요.** 명세가 정한 결과는 같아야 하지만, 걸린 시간과 "가끔 틀리는" 비율은 달라요.

### 빈 폴더에서 처음부터 다시 돌려 봤어요

실습 폴더만 다른 곳에 복사하고 앞의 기록을 지운 뒤, 실습을 차례로 다시 돌렸어요. 메모리 모델 시험, Redis 장애 조치, etcd 과반 실험은 빼서, 이 셋은 처음 실행한 기록만 있어요.

| 확인한 것 | 결과 |
|---|---|
| 한 파일 프로그램, 두 DB의 사건표, 5부부터 10부까지의 앱 | 둘을 빼고 한 번에 통과 |
| 승인 계약 T1~T12 | 시험은 맞았지만 결과를 저장할 폴더가 없어 실패. 폴더를 만들게 고치고 통과 |
| 복제본에서 읽기(`ReadReplica`) | 복제본이 안 켜져 실패. 32장에서 원본에 켠 `max_prepared_transactions`를 복제본에도 넣고 통과 |
| 처음 기록과 견주기 | 숫자를 빼면 대부분 글자까지 같아요. 다른 것은 실행마다 달라지는 순서와 "어느 대여가 틀렸나"뿐이고, 결론이 바뀐 것은 없어요 |

## 핵심 시험 T1~T20

지시서가 정한 시험이에요. T1~T12는 실습 앱의 승인 계약이고, T13부터는 여러 행, 여러 서버, 메시지와 캐시의 시험이에요. 자세한 조건과 못 확인한 것은 아래 표에 있어요.

- **T1** U1이 k1로 B17을 승인: 201, 승인 1건, `사용 불가·8`. 다섯 구현, 두 DB에서 통과 ^t1
- **T2** 응답을 잃고 다시 보냄: 최초 승인 ID, 여전히 1건. 통과 ^t2
- **T3** 두 회원이 B17을 다툼: 한 명만 201, 한 명은 `BIKE_UNAVAILABLE`. 네 구현 통과, 조건 없는 구현은 **실패를 검출** ^t3
- **T4** 같은 키에 다른 자전거: `KEY_REUSED`, B18은 그대로. 통과 ^t4
- **T5** 권한 없는 지역: 403, 다른 정보는 알려 주지 않음. 통과 ^t5
- **T6** 두 변경을 한 뒤 커밋 전에 실패: 모두 취소, 다시 보내면 1건. 통과 ^t6
- **T7** 같은 요청 둘이 겹침: 둘 다 같은 승인 ID. 통과 ^t7
- **T8** 같은 키로 두 자전거를 동시에: 하나만 승인, 다른 자전거는 `사용 가능·7`. 통과 ^t8
- **T9** 두 회원이 우연히 같은 키: 둘 다 승인. 통과 ^t9
- **T10** 7을 읽고 늦게 돌아온 작업: `BIKE_CHANGED`, `사용 가능·9` 유지. 네 구현 통과, 조건 없는 구현은 **실패를 검출** ^t10
- **T11** 반납과 재대여 뒤의 재전송: 최초 승인과 그때 번호 8, 지금은 `사용 불가·10`. 통과 ^t11
- **T12** 커밋 확인을 잃음: 커밋 전에 끊긴 경우와 커밋 뒤에 끊긴 경우를 실제 연결 끊기로 만들고, 같은 키로 물어 모두 1건·`사용 불가·8`로 모임. 통과 ^t12
- **T13** 마지막 대여소 둘을 동시에 닫기: 공통 행과 `SERIALIZABLE`은 100번 모두 한 곳이 열려 있음. 격리 수준만 올린 RR은 **실패를 검출** ^t13
- **T14** 엇갈린 순서의 점검: 다시 시도하거나 순서를 맞추면 두 점검이 모두 남음. 통과 ^t14
- **T15** 유효기간이 지난 작업자가 깨어남: 42번 첫 저장 1행, 늦은 41번과 다시 온 42번은 0행, 마지막 결과는 B의 값. 번호를 견주지 않거나 저장 직전에만 확인한 구현은 **실패를 검출** ^t15
- **T16** 스케줄러가 겹치거나 건너뜀: 두 Pod가 겹쳐도 2구간 400원, 건너뛴 뒤에는 없는 구간만, 늦은 반납은 −200원 두 건으로 순액 400원, 같은 통지가 또 와도 그대로. 대여 행을 잠그지 않은 구현은 **800원을 검출** ^t16
- **T17** 같은 보상이 여러 번 배달됨: E1, E1, E2, 900점 E1, 900점 E3에 `APPLIED`, `REPLAY`, `SAME_GRANT`, `CONFLICT`, `CONFLICT`, 잔액은 계속 1,200점. 소비자를 두 자리에서 꺼도 1,200점이고, 읽은 위치를 먼저 적은 구현은 **1,000점(유실)을 검출** ^t17
- **T18** 순서가 뒤집히고 빠진 이벤트: 전체 상태는 `HELD·10` 유지, 변화량은 버전 9와 1,150점. 최신만 남긴 구현은 **950점을 검출**. 8번이 안 오면 한도 뒤 기준에서 다시 받아 1,180점 ^t18
- **T19** 지운 캐시에 돌아온 옛값: 지우기만 하면 **캐시에 7번이 남음을 검출**, 번호를 견주면 8번 유지. 방송을 놓친 서버는 다시 이을 때 비우거나 3초 유효기간 뒤에 새 값. 캐시가 틀려도 승인은 한 건 ^t19
- **T20** 자물쇠의 답이 없음: 보내기 전에 꺼짐, 답만 사라짐, 한 번 안 닿음은 모두 열림 1번으로 모임. 끝내 안 닿으면 막은 뒤 `사용 가능·9`, 그 뒤에 늦게 닿아도 열리지 않음. 그만두려는 순간 닿으면 대여로 끝남. 결과를 못 알려 주는 장치는 자동으로 풀지 않고 사람에게. 자전거 이름만 보고 되돌린 구현은 **U2의 대여를 푸는 것을 검출**, 번호를 견주면 0행. 결제와 환불도 꺼졌다 이어서 한 번씩 ^t20

## 한 파일 프로그램 (Java 21만 필요)

실행: `_실습/java`에서 `./run.sh`. 하나만 돌리려면 `./run.sh OneBike`. 상태를 매번 새로 만들어서 따로 초기화할 것이 없어요.

| 프로그램 | 장 | 증거의 수준 | 지키려는 것 | 실제 관측 | 판정 | 확인하지 못한 것 |
|---|---|---|---|---|---|---|
| `OneBike` 실습 A | [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-00\|00장]] | 단일 JVM, 배리어로 순서 강제 | 성공자 한 명 | 따로 쓰기 2명, CAS 1명, 각자 CAS 2명. 100번 모두 같음 | 통과 | 배리어가 없을 때의 빈도 |
| `SixOrders` 실습 A | [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-00\|00장]] | 순서 모형 | 여섯 순서 중 금지 결과 | 따로 쓰기 4가지, CAS 0가지 | 통과 | 실제 실행의 비율 |
| `LastStateOnly` | [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-00\|00장]] | 단일 JVM | 마지막 상태만 보는 검사의 한계 | 틀린 코드를 100번 모두 합격시킴 | 통과 | |
| `NoGate` | [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-00\|00장]] | 단일 JVM, 순서 강제 없음 | 우연에 맡긴 시험의 한계 | 10만 번 중 수십 번 이하 | 통과 | 다른 기계의 빈도 |
| `Generation` | [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-00\|00장]] | 단일 JVM | 돌아온 상태에서 지각 요청 거절 | 상태만 비교하면 성공, 번호까지 비교하면 거절 | 통과 | |
| `Switching`, `OneCore` | [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-01\|01장]] | 단일 JVM, 코어 1개와 4개 | 코어 하나에서도 섞이는지 | 코어 하나에서도 약 30만 번 사라짐 | 통과 | Mac과 Windows |
| `FourWays` | [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-01\|01장]] | 단일 JVM | 기다리는 네 가지 모습 | 맡기고 떠난 것만 main이 0ms에 다음 일을 함. 맡기고 바로 기다리면 200ms를 멈춤 | 통과 | 실제 네트워크 |
| `LostUpdate` | [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-02\|02장]] | 단일 JVM | 모든 변경이 반영됨 | 덮어쓰기 0번, 더하기 1,000번 | 통과 | |
| `TwoRows` | [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-02\|02장]] | 단일 JVM | 두 자료에 걸친 규칙 | 따로 감싸면 깨진 모습이 보임 | 통과 | |
| `Judge` | [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-03\|03장]] | 순서 모형 | 가능한 순서의 존재 | 여덟 기록 판정 | 통과 | 긴 기록(순서가 너무 많아요) |
| `Answers1` | [[CC_연습문제#^ex-00\|연습문제 00]], [[CC_연습문제#^ex-01\|연습문제 01]] | 순서 모형, 단일 JVM | 연습문제의 답 | 90가지 중 72가지, 최적화에 따라 유실이 달라짐 | 통과 | |
| `StopFlag` | [[CC-2부_Java_메모리_모델과_동기화#^cc-04\|04장]] | 단일 JVM | 멈춤 신호가 보임 | 보통 변수는 3초 뒤에도 돌고, volatile은 멈춤. 최적화를 끄면 둘 다 멈춤 | 통과 | 다른 JVM |
| `VolatileCount` | [[CC-2부_Java_메모리_모델과_동기화#^cc-05\|05장]] | 단일 JVM | 증가가 사라지지 않음 | volatile만 모자람, 원자적 연산은 20만 | 통과 | |
| `Aba` | [[CC-2부_Java_메모리_모델과_동기화#^cc-05\|05장]] | 단일 JVM, 한 스레드로 순서 재현 | 돌아온 상태 구별 | 상태만 비교하면 성공, 묶은 객체는 거절 | 통과 | |
| `LastStock` | [[CC-2부_Java_메모리_모델과_동기화#^cc-05\|05장]] | 단일 JVM | 재고 10개 | `LongAdder`는 가끔 더 팔고 CAS는 300번 모두 10개 | 통과 | 더 팔리는 비율은 환경마다 다름 |
| `Counters` | [[CC-2부_Java_메모리_모델과_동기화#^cc-05\|05장]] | 단일 JVM, 0.4초씩 측정 | 몰릴 때의 처리량 | 스레드 4개에서 `LongAdder`만 빨라짐 | 통과 | 정밀한 성능 비교 |
| `TwoServices` | [[CC-2부_Java_메모리_모델과_동기화#^cc-06\|06장]] | 단일 JVM | 같은 객체를 잠가야 한 명 | 서비스 둘은 2명, 자전거·클래스 잠금은 1명 | 통과 | 서버 두 대는 [[CC-7부_여러_인스턴스와_분산_환경#^cc-24\|24장]] |
| `LockScope`, `LockTools` | [[CC-2부_Java_메모리_모델과_동기화#^cc-06\|06장]] | 단일 JVM | 락의 크기, 한도, 중단, 해제 | 400ms와 100ms, 한도 뒤 포기, finally가 없으면 계속 잠김 | 통과 | |
| `WaitForBike` | [[CC-2부_Java_메모리_모델과_동기화#^cc-07\|07장]] | 단일 JVM | 깨어난 뒤 다시 확인 | if는 -1대, while은 0대 | 통과 | 가짜 깨어남은 직접 만들지 못함 |
| `SwapBikes` | [[CC-2부_Java_메모리_모델과_동기화#^cc-07\|07장]] | 단일 JVM | 교착 없음 | 엇갈리면 JVM이 고리를 찾음, 이름 순서면 20만 건 완료 | 통과 | |
| `GiveWay` | [[CC-2부_Java_메모리_모델과_동기화#^cc-07\|07장]] | 순서 모형 + 단일 JVM | 양보 뒤에도 끝남 | 같은 박자는 1만 박자에도 안 끝남, 무작위는 모두 끝남 | 통과 | 실제 tryLock 라이브락의 빈도 |
| `Gates` | [[CC-2부_Java_메모리_모델과_동기화#^cc-07\|07장]] | 단일 JVM | 세마포어·래치·배리어의 셈 | 동시 3개, 얻지 않은 release는 허가를 늘림 | 통과 | |
| `Answers2` | [[CC_연습문제#^ex-04\|연습문제 04]]부터 [[CC_연습문제#^ex-07\|연습문제 07]]까지 | 단일 JVM | 연습문제의 답 | 출력이 있으면 멈춤, 번호별 락 16만 건 정확 | 통과 | |
| `MapSteps` | [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-08\|08장]] | 단일 JVM | 키 하나에 주인 한 명, 세기 10만 | 두 줄로 나누면 1,000번 모두 두 명, 합친 메서드는 0번 | 통과 | 운영에서 틀리는 비율 |
| `Snapshot` | [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-08\|08장]] | 단일 JVM | 합계는 늘 100대 | 칸마다 바꾸면 99~101, 통째로 바꾸면 100만 | 통과 | |
| `OneWriter` | [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-08\|08장]] | 단일 JVM | 자전거 10대에 성공 10건 | 5,000건 중 10건 성공 | 통과 | 줄이 꽉 찬 경우는 나오지 않음 |
| `PoolOrder`, `PoolInPool` | [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-09\|09장]] | 단일 JVM | 줄이 먼저, 같은 풀 대기 | 5·6번 작업이 늘린 스레드에서 시작, 같은 풀이면 1초 뒤 시간 초과 | 통과 | |
| `EndlessQueue` | [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-09\|09장]] | 단일 JVM, 1.2초 동안 도착 | 줄의 길이와 기다림 | 끝없는 줄은 60건·약 1.2초, 5자리 줄은 5건·약 0.1초 | 통과 | 메모리 부족까지는 만들지 않음 |
| `PoolSize` | [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-09\|09장]] | 단일 JVM, 코어 4개 | 스레드 수와 처리량 | 계산은 4개, 연결 10개를 쓰는 일은 10개에서 멈춤 | 통과 | 연결은 세마포어로 흉내 냄 |
| `StillRunning` | [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-10\|10장]] | 단일 JVM | 포기한 결제가 남는지 | `Future.cancel(true)` 하나만 멈춤 | 통과 | 실제 결제사 |
| `WhoRuns`, `AllTogether`, `TimeBudget`, `WhoAmI` | [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-10\|10장]] | 단일 JVM | 실행 스레드, 실패를 아는 때, 전체 한도, 이름표 | 본문 표와 같음 | 통과 | |
| `ManyVirtual` | [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-11\|11장]] | 단일 JVM, 가상 스레드 1만 개 | 경쟁과 연결 한도 | 보호 없으면 한 자리 수, 락이면 1만. 1,000개 중 약 850건이 연결을 못 얻음 | 통과 | 실제 DB 연결 풀은 [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-17\|17장]] |
| `Pinned` | [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-11\|11장]] | 단일 JVM, Java 21과 25 | 고정 여부 | 21은 1.0초, 25는 0.1초 | 통과 | 네이티브 코드의 고정 |
| `Counting`, `Family`, `Stopping` | [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-11\|11장]] | 단일 JVM, 코루틴 | 경쟁, 함께 취소, 취소 확인 | 본문 그림과 같음 | 통과 | |
| `Answers3`, `Answers11` | [[CC_연습문제#^ex-08\|연습문제 08]]부터 [[CC_연습문제#^ex-11\|연습문제 11]]까지 | 단일 JVM | 연습문제의 답 | 재고 10개 정확, 150건 중 50건 거절, 결제 1번, 더하기 100 | 통과 | |

## 메모리 모델 시험 (jcstress 0.16)

실행: `_실습/app`에서 `./gradlew :jcstress:stress`. 결과는 화면에 나오고, `python3 jcstress/summary.py 화면출력.txt`로 합쳐요. 판정 "통과"는 허용되지 않는 결과가 이 실행에서 0번이었다는 뜻이에요.

| 시험 | 금지하거나 찾는 결과 | 관측 | 판정 | 확인하지 못한 것 |
|---|---|---|---|---|
| `Dekker.Plain` | 둘 다 0(허용, 찾는 결과) | 약 5천만 번 | 통과 | ARM 컴퓨터(애플 실리콘 등) |
| `Dekker.Volatile` | 둘 다 0(금지) | 0번 | 통과 | 명세가 금지하므로 다른 기계도 같아야 해요 |
| `Publish.Plain` | 깃발은 새것, 값은 옛것(허용) | 약 1만 5천 번 | 통과 | |
| `Publish.VolatileFlag` | 깃발은 새것, 값은 옛것(금지) | 0번 | 통과 | |
| `Publish.FlagFirst` | 깃발을 먼저 올린 코드의 옛 값(허용) | 약 63만 번 | 통과 | |
| `HandOver.PlainFields` | 덜 만들어진 객체(허용) | 약 8천 번 | 통과 | |
| `HandOver.FinalFields` | 덜 만들어진 객체(금지) | 0번 | 통과 | |

## 두 데이터베이스에서 실행한 사건표 (4부)

실행: `_실습`에서 `docker compose up -d mysql postgres`로 켜고 `./db/record.sh`. 하나만 하려면 `./db/record.sh 13-팬텀`처럼 이름의 앞부분을 적어요. 사건표마다 표를 지우고 다시 만들어서 시작 상태가 늘 같아요. MySQL 8.4와 PostgreSQL 17의 컨테이너를 썼고, 증거의 수준은 모두 **실제 두 DB 세션**이에요.

| 시험 | 지키려는 것 | MySQL 8.4 | PostgreSQL 17 | 판정 | 확인하지 못한 것 |
|---|---|---|---|---|---|
| **T3** 같은 번호를 읽은 두 승인. `12-T3-…` | 승인 한 건, 상태와 이력의 짝 | 조건부면 둘째가 0행, 유일 제약이면 1062. 둘 다 없으면 승인 2건 | 같음(23505) | 통과 | |
| `12-자동커밋` | 반쪽 변경이 남지 않음 | 자동 커밋이면 상태만 남고 검사 SQL이 찾아냄 | 같음 | 통과 | 진짜 서버 종료(연결을 닫아 흉내) |
| `12-제약`, `12-오류뒤` | 제약마다의 오류, 오류 뒤의 트랜잭션 | 1062·3819·1452. 오류 뒤에도 이어지고 커밋하면 반쪽 | 23505·23514·23503. 25P02로 막힘 | 통과 | |
| `13-더티리드`부터 `13-팬텀`까지 | 격리 수준마다 보이는 값 | 본문 표와 같음 | 본문 표와 같음 | 통과 | 표에서 줄표인 칸 |
| `13-갱신유실` | 두 번의 증가가 모두 남음 | RC·RR은 하나가 사라짐, SERIALIZABLE은 1213 | RC는 하나가 사라짐, RR부터 40001 | 통과 | |
| `13-옛사진과새값`, `13-조건부와격리` | 한 트랜잭션의 시점 | RR에서 조회 7, 갱신 뒤 21. 0행 뒤에도 옛 값 | RR에서 40001 | 통과 | |
| `14-누가막나`, `14-잠그고읽기` | 잠긴 행을 대하는 네 방법 | 조회는 7, NOWAIT 3572, SKIP LOCKED는 B18 | 조회는 7, 55P03, B18 | 통과 | |
| `14-인덱스없음`, `14-인덱스있음` | 1,000대 중 100대를 고칠 때의 잠금 | RR 1,003개(끝자리 3개 포함)와 201개, RC 100개와 200개 | 언제나 100행 | 통과 | 데이터가 더 많을 때 |
| `14-빈자리`, `14-일꾼둘` | 없는 행 잠그기, 일 나누기 | RR은 교착 1213, RC는 유일 제약이 거절 | 유일 제약이 거절 | 통과 | |
| **T13** 마지막 대여소 둘을 동시에 닫기. `15-T13-쓰기편향`, `LastStation` | 열린 곳 한 곳 이상 | RC·RR은 0곳. 공통 행과 SERIALIZABLE은 100번 모두 1곳 | 같음 | 통과 | 관리자가 셋 이상일 때 |
| `15-공통행-거꾸로`, `15-모두잠그고세기` | 읽는 순서의 영향 | 번호를 나중에 읽으면 0곳, 모두 잠그고 세면 1곳 | 같음(RR은 40001) | 통과 | |
| **T14** 순서가 엇갈린 점검. `15-T14-…`, `InspectTwo` | 두 점검이 모두 남음 | B가 희생, 다시 시도하면 30번 모두 맞음. 같은 순서면 교착 0번 | A가 희생, 나머지는 같음 | 통과 | 희생자는 정해져 있지 않음 |
| `12-답-…`부터 `15-답-…`까지 | 연습문제의 답 | 해설과 같음 | 해설과 같음 | 통과 | |

## 스프링과 JPA의 경계 (5부)

실행: `_실습/app`에서 `./spring/record.sh`(하나만은 `./spring/record.sh SelfCall`)와 `./gradlew :core:test`. Spring Boot 4.1.3, Spring Framework 7.0.11, Hibernate 7.4.15, HikariCP 7.0.2를 썼어요. 프로그램 하나가 MySQL 8.4와 PostgreSQL 17에서 차례로 실행돼요. 표는 실행할 때마다 새로 만들어요.

| 프로그램 | 장 | 증거의 수준 | 지키려는 것 | 실제 관측 | 판정 | 확인하지 못한 것 |
|---|---|---|---|---|---|---|
| `ContractTest` T1~T12 | [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-19\|19장]] | 단일 JVM, HTTP, 실제 두 DB | 승인 계약 | 네 구현은 모두 통과. 조건 없는 구현은 두 회원의 다툼(T3)과 늦은 요청(T10)에서 실패 | 통과 | 두 프로세스는 [[CC-7부_여러_인스턴스와_분산_환경#^cc-24\|24장]] |
| `SelfCall`, `RollbackRules` | [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-16\|16장]] | 단일 JVM, 두 DB | 실패하면 되돌려짐 | 자기 호출, 검사 예외, 삼킨 예외는 남음 | 통과 | AspectJ 방식 |
| `WhichConnection`, `NeedTwo` | [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-16\|16장]] | 단일 JVM, 두 DB | 연결의 수 | `REQUIRES_NEW`는 연결 2개, 풀 2개에 요청 2건이면 모두 2초 뒤 실패 | 통과 | |
| `AsyncEdge` | [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-16\|16장]] | 단일 JVM, 두 DB | 커밋 전의 값과 되돌림 | 다른 스레드는 0건을 봄, 롤백돼도 알림은 나감 | 통과 | |
| `LockThenCommit`, `UntilResponse` | [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-17\|17장]] | 단일 JVM, HTTP, 두 DB | 두 번 뺀 것이 모두 남음 | 안쪽 락은 200번 중 190번 넘게 틀림, 바깥 락은 0번 | 통과 | |
| `TwoProcesses` | [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-17\|17장]] | **실제 두 프로세스**, 두 DB | 600번 더하기 | 프로세스 하나는 600, 둘은 절반쯤 | 통과 | |
| `HoldTime` | [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-17\|17장]] | 단일 JVM, 두 DB, 연결 5개 | 상관없는 요청이 안 막힘 | 잠근 채 부르면 1.6초와 0.3초, 먼저 부르면 0.3초와 0.0초 | 통과 | 실제 외부 시스템 |
| `VersionCheck`, `BulkUpdate` | [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-18\|18장]] | 단일 JVM, 두 DB | 옛 번호의 저장을 막음 | flush나 커밋에서 예외, 벌크는 번호를 안 올려 그냥 통과 | 통과 | |
| `LockModes` | [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-18\|18장]] | 단일 JVM, 두 DB | 한도 힌트 | MySQL은 1초 힌트를 무시(3초), PostgreSQL은 1초 | 통과 | 다른 Hibernate 버전 |
| `WhichIsBetter` | [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-18\|18장]] | 단일 JVM, 스레드 8개 | 160번이 모두 반영됨 | 한 행에 몰리면 `@Version`이 약 700번 다시 함 | 통과 | 운영의 분포와 성능 |
| `ErrorNames`, `RetryPlace` | [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-19\|19장]] | 단일 JVM, 두 DB | 실패의 분류, 다시 하는 자리 | PostgreSQL의 잠금 시간 초과는 이름이 다름, 안에서 다시 하면 MySQL은 반쪽 커밋 | 통과 | |
| `Answers5` | [[CC_연습문제#^ex-17\|연습문제 17]], [[CC_연습문제#^ex-18\|연습문제 18]] | 단일 JVM, 두 DB | 연습문제의 답 | 바깥 트랜잭션이 있으면 락이 소용없음, 엔티티의 번호를 바꿔도 못 막음 | 통과 | |

## 멱등 키, 미확정, 재시도 (6부)

실행: `_실습/app`에서 `./request/record.sh`(하나만은 `./request/record.sh LostAck`)와 `./kotlin/record.sh Rent`. 앞의 열 개는 승인 앱을 실제로 켜고 HTTP로 요청하며 MySQL 8.4와 PostgreSQL 17에서 차례로 실행돼요. 앱의 DB 연결은 모두 시험용 전선(`Cable`)을 지나고, 결과는 다른 연결로 확인해요.

| 프로그램 | 장 | 증거의 수준 | 지키려는 것 | 실제 관측 | 판정 | 확인하지 못한 것 |
|---|---|---|---|---|---|---|
| `SameOrNew`, `KeyScope` | [[CC-6부_API와_한_번의_업무_효과#^cc-20\|20장]] | 단일 JVM, HTTP, 두 DB | 같은 명령만 같은 결과 | 누를 때마다 새 키면 자기 자신에게 짐, 키만으로 찾으면 남의 승인 | 통과 | |
| `KeyText` | [[CC-6부_API와_한_번의_업무_효과#^cc-20\|20장]] | 단일 JVM, 두 DB | 키의 글자 비교 | MySQL 기본 규칙은 `k1`과 `K1`을 같게 봄 | 통과 | 다른 비교 규칙 |
| `ForgottenKey` | [[CC-6부_API와_한_번의_업무_효과#^cc-20\|20장]] | 단일 JVM, 두 DB | 늦은 재전송 | 키를 지우면 새 승인 10번 | 통과 | |
| `LostAck` | [[CC-6부_API와_한_번의_업무_효과#^cc-21\|21장]] | 단일 JVM, **실제 TCP 연결 끊기**, 두 DB | 모르는 결과가 한 건으로 | 같은 예외, 진실은 0건과 1건, 다시 보내면 모두 1건 | 통과 | 서버 전원이나 디스크 장애 |
| `LateCommit` | [[CC-6부_API와_한_번의_업무_효과#^cc-21\|21장]] | 단일 JVM, 두 DB | "없음"의 뜻 | 없음을 본 뒤에 커밋됨. 같은 키는 같은 승인 | 통과 | 복제본 조회 |
| `Rent` | [[CC-6부_API와_한_번의_업무_효과#^cc-21\|21장]] | 단일 JVM, 가짜 서버 | 화면이 세 가지로 끝남 | 3초에 멈추고 확인 중 | 통과 | 실제 휴대폰과 통신 |
| `KeyApart` | [[CC-6부_API와_한_번의_업무_효과#^cc-22\|22장]] | 단일 JVM, 예외로 중단, 두 DB | 100원 한 번 | 따로 커밋하면 0원과 200원 | 통과 | |
| `CrashAfterReserve` | [[CC-6부_API와_한_번의_업무_효과#^cc-22\|22장]] | **실제 프로세스 종료**, 두 DB | 이어서 처리 | 이력 방식은 바로, 예약 방식은 한도 2초 뒤 시도 2가 승인 | 통과 | |
| `RefusedAgain`, `LateWorker` | [[CC-6부_API와_한_번의_업무_효과#^cc-22\|22장]] | 단일 JVM, 두 DB | 거절의 기억, 늦은 시도 차단 | 이력 방식은 거절이 되살아남, 늦은 시도는 0행 | 통과 | |
| `Amplify` | [[CC-6부_API와_한_번의_업무_효과#^cc-23\|23장]] | 단일 JVM, HTTP 서버 셋 | 호출 수의 상한 | 3×3×3이면 27번 | 통과 | |
| `Storm`, `Wasted`, `SlowNeighbor` | [[CC-6부_API와_한_번의_업무_효과#^cc-23\|23장]] | 단일 JVM, 측정 | 재시도와 한도의 효과 | 지터가 없으면 살아난 뒤 90초 넘게, 있으면 2초 안팎 | 통과 | 실제 통신과 운영의 분포 |
| `Answers6` | [[CC_연습문제#^ex-20\|연습문제 20]], [[CC_연습문제#^ex-22\|연습문제 22]], [[CC_연습문제#^ex-23\|연습문제 23]] | 단일 JVM, 두 DB | 연습문제의 답 | 한도가 처리보다 짧으면 시도 5까지 승인 0건 | 통과 | |

## 여러 서버, 락, 예약 작업 (7부)

실행: `_실습`에서 `docker compose --profile cluster up -d`를 한 뒤, `_실습`의 `./cluster/record.sh`(컨테이너 네트워크 실험 둘)와 `_실습/app`의 `./cluster/record.sh`(나머지). Redis 8 이미지의 서버는 8.12.2, 클라이언트는 Lettuce 7.5.2, 과반 저장소는 etcd 3.6.5예요. 프로세스를 멈추고 깨울 때는 리눅스의 SIGSTOP과 SIGCONT를 써서 **윈도우에서는 그대로 돌지 않아요.**

| 프로그램 | 장 | 증거의 수준 | 지키려는 것 | 실제 관측 | 판정 | 확인하지 못한 것 |
|---|---|---|---|---|---|---|
| `TwoServers` | [[CC-7부_여러_인스턴스와_분산_환경#^cc-24\|24장]] | **실제 두 프로세스**, 두 DB | 서버가 늘어도 승인 하나 | 두 회원의 경쟁과 같은 요청, 50번씩 모두 지킴 | 통과 | 서버와 DB가 다른 컴퓨터인 경우 |
| `FrozenServer` | [[CC-7부_여러_인스턴스와_분산_환경#^cc-24\|24장]] | **실제 프로세스 정지와 종료**, 두 DB | 멈춤과 죽음의 구별 | 바로 보면 같고, 멈춘 쪽은 깨어나 승인함 | 통과 | |
| `ReadReplica` | [[CC-7부_여러_인스턴스와_분산_환경#^cc-24\|24장]] | PostgreSQL 원본과 복제본, 2초 지연 | 내가 쓴 것 읽기 | 직후에는 옛 값, 위치를 기다리면 새 값 | 통과 | MySQL 복제, 실제 부하의 지연 |
| `quorum.sh` | [[CC-7부_여러_인스턴스와_분산_환경#^cc-24\|24장]] | etcd 세 대, 컨테이너 네트워크 끊기 | 과반만 새로 씀 | 떨어진 한 대는 쓰기와 최신 읽기 실패, 가진 값은 옛 값 | 통과 | 여러 컴퓨터, 대표가 떨어진 경우 따로 구분 |
| `WrongRelease`, `ShortLease` | [[CC-7부_여러_인스턴스와_분산_환경#^cc-25\|25장]] | 실제 Redis, `ShortLease`는 두 프로세스 | 남의 락을 안 지움, 혼자 일함 | 확인 없이 지우면 B의 락이 사라짐, 멈추면 미루기도 멈춤 | 통과 | Redisson 같은 라이브러리의 동작 |
| `failover.sh` | [[CC-7부_여러_인스턴스와_분산_환경#^cc-25\|25장]] | Redis 원본과 복제본, 원본 종료 | 락의 유지 | 복제 전에 죽으면 락이 사라져 B도 잡음 | 통과 | Sentinel과 Cluster의 자동 전환, Redlock |
| `LockOrNot` | [[CC-7부_여러_인스턴스와_분산_환경#^cc-25\|25장]] | 단일 JVM, 실제 Redis, 두 DB | 승인 하나 | DB 조건이 있으면 락이 사라져도 1명, 락만 믿으면 2명 | 통과 | |
| `Fencing` | [[CC-7부_여러_인스턴스와_분산_환경#^cc-26\|26장]] | **실제 두 프로세스**, 두 DB | 옛 결과가 못 덮음 | 직전 확인으로는 못 막고, 번호를 견주면 0행 | 통과 | |
| `TokenCases` | [[CC-7부_여러_인스턴스와_분산_환경#^cc-26\|26장]] | 단일 JVM, 두 DB | 번호가 지키는 범위 | 아직 안 쓴 42번 앞에서는 41번을 받음, 되돌아간 번호는 0행 | 통과 | |
| `FeeTable` | [[CC-7부_여러_인스턴스와_분산_환경#^cc-27\|27장]] | 단일 JVM | 판정 시각 표 | 지시서의 여섯 줄과 마이크로초 경계가 맞음 | 통과 | |
| `Charging`, `LateCharge` | [[CC-7부_여러_인스턴스와_분산_환경#^cc-27\|27장]] | 단일 JVM, 두 DB | 구간마다 한 번, 순액 400원 | 동시에 50번 모두 400원, 보정은 한 번, 안 잠그면 800원 | 통과 | 실제 결제 |
| `ThreePods` | [[CC-7부_여러_인스턴스와_분산_환경#^cc-27\|27장]] | **실제 세 프로세스**, 두 DB | 실행 수와 부과 수의 분리 | 실행 9번과 3번, 원장은 같음 | 통과 | 쿠버네티스 CronJob |
| `SlowTick` | [[CC-7부_여러_인스턴스와_분산_환경#^cc-27\|27장]] | 단일 JVM, 측정 | 늦은 일의 모양 | 스레드 풀은 건너뛰고 가상 스레드는 겹침 | 통과 | |
| `SkipLocked`, `WhoseClock` | [[CC-7부_여러_인스턴스와_분산_환경#^cc-27\|27장]] | 단일 JVM, 두 DB | 나눠 하기, 한 시계 | 1.3초쯤과 0.4초쯤, 3초 빠른 시계가 임대를 먼저 가져감 | 통과 | |
| `Answers7` | [[CC_연습문제#^ex-24\|연습문제 24]]부터 [[CC_연습문제#^ex-27\|연습문제 27]]까지 | 단일 JVM, 실제 Redis, 두 DB | 연습문제의 답 | 메모리로 세면 20장, DB 조건은 10장 | 통과 | |

## 메시지와 캐시 (8부)

실행: `_실습`에서 `docker compose --profile events up -d`를 한 뒤 `_실습/app`에서 `./events/record.sh`(하나만은 `./events/record.sh CrashPoints`). 브로커는 Kafka 4.1.1 한 대, 클라이언트는 kafka-clients 4.2.2와 spring-kafka 4.1.3, 서버 안 캐시는 Caffeine 3.2.4예요. "꺼짐"은 `Runtime.halt`로 프로세스를 바로 끝낸 것이에요. 브로커가 여러 대일 때의 고장은 실험하지 않았어요.

| 프로그램 | 장 | 증거의 수준 | 지키려는 것 | 실제 관측 | 판정 | 확인하지 못한 것 |
|---|---|---|---|---|---|---|
| `PublishWhen` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-28\|28장]] | **실제 프로세스 종료**, 실제 브로커, 두 DB | 저장과 소식이 어긋나지 않음 | 커밋 전 발행은 유령 소식, 커밋 뒤 발행은 유실, Outbox는 다시 켜면 1건 | 통과 | CDC 방식 |
| `RelayCrash` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-28\|28장]] | **실제 프로세스 종료**, 실제 브로커, 두 DB | 유실 없음 | 같은 번호로 2건 | 통과 | 브로커의 고장 |
| `TwoRelays` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-28\|28장]] | 단일 JVM, 실제 브로커, 두 DB | 같은 대여의 순서 | 바로 가져가면 9, 8, 10. 앞 것을 기다리면 8, 9, 10 | 통과 | 실제 부하에서의 빈도 |
| `LateRow` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-28\|28장]] | 단일 JVM, 두 DB | 늦게 커밋된 행을 찾음 | 번호로 이으면 놓치고, 표시로 찾으면 둘 다 찾음 | 통과 | |
| `Deliveries` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-29\|29장]] | 단일 JVM, 두 DB | 200점 한 번 | 판정 다섯 가지, 동시에 50번 모두 지급 한 건 | 통과 | |
| `CrashPoints` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-29\|29장]] | **실제 프로세스 종료**, 실제 브로커, 두 DB | 꺼져도 1,200점 | DB 먼저면 1,200점, 위치 먼저면 1,000점 | 통과 | |
| `NotOnce`, `KafkaTx` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-29\|29장]] | 단일 JVM, 실제 브로커 | Kafka 보장의 범위 | send를 여러 번 하면 3건, 취소해도 DB는 1,200점 | 통과 | 브로커 장애 때의 자동 재전송 |
| `KeyOrder` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-29\|29장]] | 단일 JVM, 실제 브로커, 파티션 6개 | 같은 대여는 한 줄 | 키 없이 100건 모두 흩어짐, 키가 있으면 0건 | 통과 | 파티션 수를 바꾼 뒤 |
| `SlowConsumer` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-29\|29장]] | 단일 JVM의 두 소비자, 실제 브로커, 두 DB | 재할당 뒤에도 한 번 | 늦은 쪽은 `REPLAY`, 위치 적기 실패 | 통과 | |
| `SpringListener` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-29\|29장]] | 단일 JVM, 실제 브로커, 두 DB | 판정과 격리 | 판정 네 가지, 격리 토픽 1건 | 통과 | |
| `Reconcile` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-29\|29장]] | 두 DB | 합계가 가린 오류를 찾음 | 합계는 같고 네 대여를 찾음 | 통과 | 수백만 건의 속도 |
| `RewardReplay`, `TwoMaps` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-29\|29장]] | 단일 JVM 모형 | 판정의 규칙 | 지시서의 출력과 같음. Map 둘은 200점을 잃음 | 통과 | |
| `Versions`, `MissingEight` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-30\|30장]] | 단일 JVM, 두 DB | 순서와 누락 | 950점과 1,150점, 다시 받아 1,180점 | 통과 | 실제 브로커에서의 뒤바뀜 |
| `Poison` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-30\|30장]] | 단일 JVM, 실제 브로커 | 줄이 막히지 않음 | 계속 다시 하면 4건이 막힘, 같은 키까지 격리하면 3건 처리 | 통과 | |
| `StaleCache`, `LostNotice` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-31\|31장]] | 단일 JVM, 실제 Redis, 두 DB | 옛값이 안 남음 | 지우면 7번, 견주면 8번. 끊긴 서버는 옛값 | 통과 | 실제 통신 끊김 |
| `Stampede` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-31\|31장]] | 단일 JVM, 실제 Redis, 요청 200개 | 원본 읽기의 수 | 200, 1, 3, 1번 | 통과 | 운영의 부하 |
| `StaleButSafe` | [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-31\|31장]] | 실제 앱 프로세스, HTTP, 두 DB | 캐시가 틀려도 승인 하나 | 지도는 가능, 승인은 409 | 통과 | |
| `Answers8` | [[CC_연습문제#^ex-28\|연습문제 28]]부터 [[CC_연습문제#^ex-31\|연습문제 31]]까지 | 단일 JVM, 실제 Redis, 두 DB | 연습문제의 답 | 해설의 표와 같음 | 통과 | |

## 복구, 대사, 시험, 부하 (9부)

실행: `_실습`에서 `docker compose --profile events up -d`를 한 뒤 `_실습/app`에서 `./recovery/record.sh`(하나만은 `./recovery/record.sh RideSaga`). 자물쇠와 결제사는 이 컴퓨터에서 도는 가짜 HTTP 서버예요. 부하는 인텔 x86 4코어 리눅스 컨테이너 한 대에서 서버, DB, 시험 프로그램을 함께 돌린 값이라 **다른 환경의 빠르기로 옮겨 읽지 않아요.** Toxiproxy, jqwik, Kotest, TLA+는 이름만 소개하고 실행하지 않았어요.

| 프로그램 | 장 | 증거의 수준 | 지키려는 것 | 실제 관측 | 판정 | 확인하지 못한 것 |
|---|---|---|---|---|---|---|
| `SameTimeout` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-32\|32장]] | 가짜 장치, 실제 HTTP | 시간 초과의 두 사정을 가름 | 예외는 같고 열린 횟수는 1과 0 | 통과 | 실물 장치 |
| `SendTwice` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-32\|32장]] | 가짜 장치, 실제 HTTP | 다시 보내도 한 번 | 기억하면 1번, 아니면 2번 열림 | 통과 |  |
| `UnlockCases`(T20) | [[CC-9부_서비스_간_복구와_검증_방법#^cc-32\|32장]] | **실제 프로세스 종료**, 가짜 장치, 두 DB | 기록과 자물쇠가 같음 | 여섯 경우 모두 끝 상태와 열린 횟수가 맞음 | 통과 | 장치의 시계와 재부팅 |
| `OldRelease` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-32\|32장]] | 두 DB, 가짜 장치 | 늦은 되돌리기가 남의 대여를 안 풂 | 이름만 보면 1행, 번호를 견주면 0행 | 통과 |  |
| `RideSaga` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-32\|32장]] | **실제 프로세스 종료**, 가짜 결제와 장치, 두 DB | 결제와 환불이 한 번씩 | 네 경우 모두 맞음 | 통과 | 실제 결제사 |
| `TwoPhase` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-32\|32장]] | MySQL과 PostgreSQL을 함께 | 조정자가 꺼진 뒤의 모습 | 둘 다 잠근 채 기다리고, 돌아와 커밋하면 8번 | 통과 | 실제 트랜잭션 관리자, DB 재시작 |
| `DayClose`, `Repair` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-33\|33장]] | 두 DB | 마감이 안 바뀌고 두 번 고쳐도 같음 | 400점 + 200점, 두 번째 고치기는 0건 | 통과 | 큰 데이터의 속도 |
| `RebuildWallet` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-33\|33장]] | 단일 JVM의 두 연결, 두 DB | 다시 만드는 사이의 지급이 안 사라짐 | 덮어쓰면 1,200점, 잠그면 1,400점 | 통과 |  |
| `WhoIsRight` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-33\|33장]] | 순수 함수 | 기록과 장치가 다를 때의 할 일 | 여섯 경우가 표와 같음 | 통과 | 틀린 시계 |
| `TenThousand`, `SleepOrLatch`, `WhichTestCatches` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-34\|34장]] | 단일 JVM | 시험이 틀린 코드를 잡음 | 1만 번에 1번, 3번, 2번. 순서를 정하면 늘 잡음 | 통과 | 운영에서의 빈도 |
| `EveryOrder` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-34\|34장]] | **순서 모형**(소비자 둘, 두 번까지 꺼짐) | 지급이 정확히 한 번 | 셋은 반례, 한 트랜잭션은 47가지에 반례 없음 | 통과 | 모형 밖의 일 |
| `ManyInputs` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-34\|34장]] | 순수 함수, 무작위 10,000가지 | 순서와 중복에도 합이 같음 | 맞는 지갑은 통과, 틀린 지갑은 `[2, 1]`로 줄임 | 통과 | jqwik, Kotest |
| `WhereStuck` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-35\|35장]] | PostgreSQL, 정해진 속도의 부하 | 하는 양의 끝을 찾음 | 1초에 250건을 넘자 p99가 1초를 넘음 | 통과 | 긴 시간의 부하 |
| `HiddenStall`, `RetryStorm` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-35\|35장]] | 단일 JVM 모형 | 멈춤을 재고, 멈춤 뒤를 봄 | 느린 것 1건과 185건. 바로 재시도하면 9초 뒤에도 0% | 통과 | 실제 서버와 네트워크 |
| `HotRow` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-35\|35장]] | 두 DB | 한 행의 한계 | 연결을 5개에서 20개로 늘려도 그대로 | 통과 | 여러 컴퓨터 |
| `ThreeLoads` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-35\|35장]] | **실제 서버 프로세스**, HTTP, 두 DB, 5회 반복 | 세 부하의 승인 수 1, 1, 100 | 세 구현, 서버 1대와 2대에서 모두 맞음 | 통과 | 서버와 DB가 다른 컴퓨터일 때의 빠르기 |
| `WhoBlocks`, `OldestWaiting` | [[CC-9부_서비스_간_복구와_검증_방법#^cc-35\|35장]] | 두 DB | 막은 쪽과 멈춘 일을 찾음 | 막은 연결은 쉬는 중, 가장 오래된 소식은 26분 | 통과 |  |
| `Answers9` | [[CC_연습문제#^ex-32\|연습문제 32]]부터 [[CC_연습문제#^ex-35\|연습문제 35]]까지 | 단일 JVM, 가짜 결제사, 두 DB | 연습문제의 답 | 해설의 표와 같음 | 통과 | |

## 하나의 서비스 (10부)

실행: `_실습`에서 `docker compose --profile events up -d`를 한 뒤 `_실습/app`에서 `./design/record.sh`와 `./capstone/record.sh`(하나만은 `./capstone/record.sh Night`). 대여 서버와 요금, 릴레이, 보상 프로세스는 진짜로 띄우고 진짜로 죽였어요. 자물쇠는 이 컴퓨터에서 도는 가짜 HTTP 서버예요.

| 프로그램 | 장 | 증거의 수준 | 지키려는 것 | 실제 관측 | 판정 | 확인하지 못한 것 |
|---|---|---|---|---|---|---|
| `OneOrTwo` | [[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-36\|36장]] | **실제 서버 프로세스 둘**, HTTP, 두 DB | 서버가 늘어도 승인 한 건 | 서버 안 자물쇠만 두 대에서 T3 실패. 나머지는 13개 모두 통과 | 통과 | 서로 다른 컴퓨터, 세 대 이상 |
| `AdminSql` | [[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-36\|36장]] | 두 DB, UPDATE 직전에 세움 | 모르는 SQL이 끼어도 안 덮어씀 | 서버 안 자물쇠와 `@Version`은 덮어씀. 조건부와 예약은 거절 | 통과 | |
| `WithoutOne` | [[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-36\|36장]] | 단일 JVM, 두 DB | 지킴이마다 잡아내는 시험이 있음 | 번호 조건과 유일 제약은 함께 빼야 늦은 요청 시험(T10)이 떨어짐 | 통과 | 시험에 없는 순서 |
| `EveryCrash` | [[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-37\|37장]] | **실제 프로세스 종료**, 두 DB, 실제 브로커 | 어디서 꺼져도 400원과 보상 1건 | 아홉 경우 모두 맞음 | 통과 | DB와 브로커의 고장 |
| `Night` | [[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-37\|37장]] | **실제 프로세스를 0.5초마다 종료**, 두 DB, 실제 브로커 | 대여 60건이 건별로 맞음 | 처음 만든 판은 18건(PostgreSQL 17건) 틀림, 정산을 넣자 0건 | 통과 | 며칠 이어지는 운영, 컴퓨터의 전원 |
| `Lights` | [[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-38\|38장]] | 순수 함수, 상태 64가지 | 세 약속 | 64가지 모두 지켜짐 | 통과 | 상태를 잘못 알아낼 때 |
| `BadDay` | [[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-38\|38장]] | 두 DB, 실제 브로커와 Redis, 가짜 자물쇠 | 지도가 틀려도 승인은 맞음 | 지도 89%(PostgreSQL 84~85%) 틀림, 두 번 승인 0건, 복구 뒤 건별로 맞음 | 통과 | 실물 자물쇠, 실제 손님의 몰림 |
| `MapTakesAll` | [[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-38\|38장]] | PostgreSQL, 캐시 고장은 **모형** | 지도가 몰려도 승인이 제때 | 승인 p99 2,021ms와 실패 13건이 21ms와 0건으로 | 통과 | 진짜 캐시 장애, 다른 컴퓨터의 빠르기 |
| `Seats` | [[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-39\|39장]] | 단일 JVM의 여러 연결, 두 DB | 모두 잡거나 하나도 안 잡음 | 한 자리씩은 예약 0건에 묶인 자리 19개. 한 번에는 6건, 묶인 자리 0개 | 통과 | 실제 결제 |
| `Coupons` | [[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-39\|39장]] | 단일 JVM의 여러 연결, 두 DB | 꼭 100장, 한 사람 한 장 | 읽고 쓰기는 300장. 이름 먼저는 100장 | 통과 | 1초에 수만 명 |
| `Transfer` | [[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-39\|39장]] | 단일 JVM의 여러 연결, 두 DB | 합 4,000점, 교착 0번 | 읽고 쓰기는 6,950점(PostgreSQL 11,150점). 이름 순은 4,000점, 교착 0번 | 통과 | 다른 은행과의 송금 |
| `Answers10` | [[CC_연습문제#^ex-36\|연습문제 36]]부터 [[CC_연습문제#^ex-42\|연습문제 42]]까지 | 단일 JVM, 두 DB, 실제 브로커와 Redis | 연습문제의 답 | 해설의 표와 같음 | 통과 | |

## 장마다 근거로 삼은 문서

주장마다 어느 문서를 봤는지는 각 장의 출처에 있어요. 이 표는 그 문서를 한곳에 모은 것이에요.

| 장 | 문서 |
|---|---|
| [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-00\|00장]] | [Java 21 AtomicBoolean](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/atomic/AtomicBoolean.html) · [Java 21 CyclicBarrier](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CyclicBarrier.html) · [JLS 21 17.4.3절, 17.4.5절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.4) |
| [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-01\|01장]] | [JLS 21 17.4.1절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.4.1) · [Oracle Multithreaded Programming Guide, 용어 표](https://docs.oracle.com/cd/E19455-01/806-5257/6je9h032b/index.html) · [Linux sched(7)](https://man7.org/linux/man-pages/man7/sched.7.html) · [Java 21 SelectableChannel](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/nio/channels/SelectableChannel.html) |
| [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-02\|02장]] | [JLS 21 17.4절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.4) · [Java 21 AtomicInteger](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/atomic/AtomicInteger.html) |
| [[CC-1부_눈으로_이해하는_경쟁과_정합성#^cc-03\|03장]] | [Herlihy & Wing, 1990](https://www.cs.columbia.edu/~wing/publications/HerlihyWing90.pdf) · [Jepsen: Linearizability](https://jepsen.io/consistency/models/linearizable) · [Jepsen: Serializability](https://jepsen.io/consistency/models/serializable) · [Jepsen: Strict Serializability](https://jepsen.io/consistency/models/strong-serializable) · [JLS 21 17.4.3절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.4.3) |
| [[CC-2부_Java_메모리_모델과_동기화#^cc-04\|04장]] | [JLS 21 17.4.5절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.4.5) · [JLS 21 17.3절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.3) · [17.5절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.5) · [17.7절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.7) · [java.util.concurrent 패키지 설명의 Memory Consistency Properties](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/package-summary.html) · [OpenJDK jcstress](https://github.com/openjdk/jcstress) |
| [[CC-2부_Java_메모리_모델과_동기화#^cc-05\|05장]] | [JLS 21 17.7절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.7) · [Java 21 AtomicReference](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/atomic/AtomicReference.html) · [Java 21 LongAdder](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/atomic/LongAdder.html) |
| [[CC-2부_Java_메모리_모델과_동기화#^cc-06\|06장]] | [JLS 21 17.1절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-17.html#jls-17.1) · [8.4.3.6절](https://docs.oracle.com/javase/specs/jls/se21/html/jls-8.html#jls-8.4.3.6) · [Java 21 ReentrantLock](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/locks/ReentrantLock.html) |
| [[CC-2부_Java_메모리_모델과_동기화#^cc-07\|07장]] | [Java 21 Object.wait, notify](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/Object.html) · [Java 21 ReentrantLock](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/locks/ReentrantLock.html) · [Java 21 Semaphore](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/Semaphore.html) · [CountDownLatch](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CountDownLatch.html) |
| [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-08\|08장]] | [Java 21 ConcurrentHashMap](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/ConcurrentHashMap.html) · [Java 21 BlockingQueue](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/BlockingQueue.html) |
| [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-09\|09장]] | [Java 21 ThreadPoolExecutor](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/ThreadPoolExecutor.html) · [HikariCP About Pool Sizing](https://github.com/brettwooldridge/HikariCP/wiki/About-Pool-Sizing) |
| [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-10\|10장]] | [Java 21 Future.cancel](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/Future.html) · [Java 21 CompletableFuture](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CompletableFuture.html) |
| [[CC-3부_스레드가_늘어날_때_생기는_실제_문제#^cc-11\|11장]] | [Java 21 Virtual Threads](https://docs.oracle.com/en/java/javase/21/core/virtual-threads.html) · [JEP 491](https://openjdk.org/jeps/491) · [JDK 24 제안 메일](https://mail.openjdk.org/pipermail/jdk-dev/2024-November/009632.html) · [JEP 525](https://openjdk.org/jeps/525) · [InfoQ의 JDK 28 소식](https://www.infoq.com/news/2026/10/jep-543-jdk-28/) · [Kotlin Cancellation](https://kotlinlang.org/docs/coroutines-cancellation.html) · [Shared mutable state](https://kotlinlang.org/docs/shared-mutable-state-and-concurrency.html) · [Mutex API](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.sync/-mutex/) · [kotlinx.coroutines 변경 기록](https://github.com/Kotlin/kotlinx.coroutines/blob/master/CHANGES.md) |
| [[CC-4부_데이터베이스가_보장하는_범위#^cc-12\|12장]] | [MySQL 8.4 InnoDB Error Handling](https://dev.mysql.com/doc/refman/8.4/en/innodb-error-handling.html) · [PostgreSQL 17 Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html) |
| [[CC-4부_데이터베이스가_보장하는_범위#^cc-13\|13장]] | [MySQL 8.4 Transaction Isolation Levels](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html) · [MySQL 8.4 Consistent Nonlocking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-consistent-read.html) · [PostgreSQL 17 Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html) |
| [[CC-4부_데이터베이스가_보장하는_범위#^cc-14\|14장]] | [MySQL 8.4 Locks Set by Different SQL Statements](https://dev.mysql.com/doc/refman/8.4/en/innodb-locks-set.html) · [Transaction Isolation Levels](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html) · [PostgreSQL 17 Explicit Locking](https://www.postgresql.org/docs/17/explicit-locking.html) |
| [[CC-4부_데이터베이스가_보장하는_범위#^cc-15\|15장]] | [MySQL 8.4 Transaction Isolation Levels](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html) · [InnoDB Error Handling](https://dev.mysql.com/doc/refman/8.4/en/innodb-error-handling.html) · [PostgreSQL 17 Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html) · [Explicit Locking](https://www.postgresql.org/docs/17/explicit-locking.html) |
| [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-16\|16장]] | [Spring Framework, Using @Transactional](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/annotations.html) · [Transaction Propagation](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/tx-propagation.html) |
| [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-17\|17장]] | [Spring Framework, Using @Transactional](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/annotations.html) · [MySQL 8.4 `innodb_lock_wait_timeout`](https://dev.mysql.com/doc/refman/8.4/en/innodb-parameters.html#sysvar_innodb_lock_wait_timeout) · [PostgreSQL 17 `lock_timeout`](https://www.postgresql.org/docs/17/runtime-config-client.html#GUC-LOCK-TIMEOUT) |
| [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-18\|18장]] | [Jakarta Persistence 3.2](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2) · [Spring Data JPA `@Modifying`](https://docs.spring.io/spring-data/jpa/docs/current/api/org/springframework/data/jpa/repository/Modifying.html) · [A Short Guide to Hibernate 7](https://docs.hibernate.org/orm/7.4/introduction/html_single/) |
| [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-19\|19장]] | [PostgreSQL 17 Serialization Failure Handling](https://www.postgresql.org/docs/17/mvcc-serialization-failure-handling.html) · [MySQL 8.4 InnoDB Error Handling](https://dev.mysql.com/doc/refman/8.4/en/innodb-error-handling.html) · [Spring Framework, Resilience Features](https://docs.spring.io/spring-framework/reference/core/resilience.html) |
| [[CC-6부_API와_한_번의_업무_효과#^cc-20\|20장]] | [RFC 9110 9.2.2절](https://www.rfc-editor.org/rfc/rfc9110.html#name-idempotent-methods) · [The Idempotency-Key HTTP Header Field(초안 09)](https://www.ietf.org/archive/id/draft-ietf-httpapi-idempotency-key-header-09.html) · [Stripe API, Idempotent requests](https://docs.stripe.com/api/idempotent_requests) · [AWS Builders' Library, Making retries safe with idempotent APIs](https://aws.amazon.com/builders-library/making-retries-safe-with-idempotent-APIs/) |
| [[CC-6부_API와_한_번의_업무_효과#^cc-21\|21장]] | [RFC 9110 9.2.2절](https://www.rfc-editor.org/rfc/rfc9110.html#name-idempotent-methods) · [AWS Builders' Library, Making retries safe with idempotent APIs](https://aws.amazon.com/builders-library/making-retries-safe-with-idempotent-APIs/) |
| [[CC-6부_API와_한_번의_업무_효과#^cc-22\|22장]] | [AWS Builders' Library, Making retries safe with idempotent APIs](https://aws.amazon.com/builders-library/making-retries-safe-with-idempotent-APIs/) · [The Idempotency-Key HTTP Header Field(초안 09)](https://www.ietf.org/archive/id/draft-ietf-httpapi-idempotency-key-header-09.html) · [Stripe API, Idempotent requests](https://docs.stripe.com/api/idempotent_requests) |
| [[CC-6부_API와_한_번의_업무_효과#^cc-23\|23장]] | [AWS Builders' Library, Timeouts, retries, and backoff with jitter](https://aws.amazon.com/builders-library/timeouts-retries-and-backoff-with-jitter) · [Google SRE Book, Addressing Cascading Failures](https://sre.google/sre-book/addressing-cascading-failures/) · [Spring Framework, Resilience Features](https://docs.spring.io/spring-framework/reference/core/resilience.html) |
| [[CC-7부_여러_인스턴스와_분산_환경#^cc-24\|24장]] | [PostgreSQL 17, Hot Standby](https://www.postgresql.org/docs/17/hot-standby.html) · [synchronous_commit](https://www.postgresql.org/docs/17/runtime-config-wal.html#GUC-SYNCHRONOUS-COMMIT) · [etcd FAQ](https://etcd.io/docs/v3.6/faq/) · [etcd API guarantees](https://etcd.io/docs/v3.6/learning/api_guarantees/) · [Gilbert, Lynch, Brewer's Conjecture and the Feasibility of Consistent, Available, Partition-Tolerant Web Services](https://users.ece.cmu.edu/~adrian/731-sp04/readings/GL-cap.pdf) · [Kleppmann, A Critique of the CAP Theorem](https://arxiv.org/abs/1509.05393) |
| [[CC-7부_여러_인스턴스와_분산_환경#^cc-25\|25장]] | [Redis, Distributed Locks with Redis](https://redis.io/docs/latest/develop/clients/patterns/distributed-locks/) · [Redis, WAIT](https://redis.io/docs/latest/commands/wait/) · [Kleppmann, How to do distributed locking](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html) · [antirez, Is Redlock safe?](http://antirez.com/news/101) |
| [[CC-7부_여러_인스턴스와_분산_환경#^cc-26\|26장]] | [Kleppmann, How to do distributed locking](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html) · [Redis, Distributed Locks with Redis](https://redis.io/docs/latest/develop/clients/patterns/distributed-locks/) |
| [[CC-7부_여러_인스턴스와_분산_환경#^cc-27\|27장]] | [Spring Framework, Task Execution and Scheduling](https://docs.spring.io/spring-framework/reference/integration/scheduling.html) · [Kubernetes, CronJob](https://kubernetes.io/docs/concepts/workloads/controllers/cron-jobs/) · [PostgreSQL 17, SELECT의 locking clause](https://www.postgresql.org/docs/17/sql-select.html#SQL-FOR-UPDATE-SHARE) · [MySQL 8.4, Locking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-locking-reads.html) |
| [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-28\|28장]] | [Spring Framework 7.0, Transaction-bound Events](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/event.html) · [AWS Prescriptive Guidance, Transactional outbox](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/transactional-outbox.html) · [Debezium, Outbox Event Router](https://debezium.io/documentation/reference/2.4/transformations/outbox-event-router.html) · [Kafka 4.1, Introduction](https://kafka.apache.org/41/getting-started/introduction/) · [MySQL 8.4, Locks Set by Different SQL Statements](https://dev.mysql.com/doc/refman/8.4/en/innodb-locks-set.html) |
| [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-29\|29장]] | [Kafka 4.1, Design](https://kafka.apache.org/41/design/design/) · [Kafka 4.1, Introduction](https://kafka.apache.org/41/getting-started/introduction/) |
| [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-30\|30장]] | [Kafka 4.1, Introduction](https://kafka.apache.org/41/getting-started/introduction/) · [AWS Prescriptive Guidance, Transactional outbox](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/transactional-outbox.html) |
| [[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-31\|31장]] | [Redis, Pub/Sub](https://redis.io/docs/latest/develop/pubsub/) · [Nishtala 외, Scaling Memcache at Facebook (NSDI 2013)](https://www.usenix.org/conference/nsdi13/technical-sessions/presentation/nishtala) |
| [[CC-9부_서비스_간_복구와_검증_방법#^cc-32\|32장]] | [AWS Prescriptive Guidance, Saga orchestration](https://docs.aws.amazon.com/prescriptive-guidance/latest/cloud-design-patterns/saga-orchestration.html) · [Garcia-Molina와 Salem, SAGAS(1987)](https://www.cs.princeton.edu/research/techreps/598) · [PostgreSQL 17, PREPARE TRANSACTION](https://www.postgresql.org/docs/17/sql-prepare-transaction.html) · [Resource Consumption](https://www.postgresql.org/docs/17/runtime-config-resource.html) · [MySQL 8.4, XA Transaction States](https://dev.mysql.com/doc/refman/8.4/en/xa-states.html) · [Restrictions on XA Transactions](https://dev.mysql.com/doc/refman/8.4/en/xa-restrictions.html) · [Stripe API, Idempotent requests](https://docs.stripe.com/api/idempotent_requests) |
| [[CC-9부_서비스_간_복구와_검증_방법#^cc-33\|33장]] | [MySQL 8.4, Locking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-locking-reads.html) · [PostgreSQL 17, Explicit Locking](https://www.postgresql.org/docs/17/explicit-locking.html) |
| [[CC-9부_서비스_간_복구와_검증_방법#^cc-34\|34장]] | [Spring Framework 7.0, Transaction Management in tests](https://docs.spring.io/spring-framework/reference/7.0/testing/testcontext-framework/tx.html) · [Spring Boot, Testing Spring Boot Applications](https://docs.spring.io/spring-boot/reference/testing/spring-boot-applications.html) · [Java 21, CyclicBarrier](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/util/concurrent/CyclicBarrier.html) · [OpenJDK jcstress](https://github.com/openjdk/jcstress) · [jqwik User Guide](https://jqwik.net/docs/current/user-guide) · [Toxiproxy](https://github.com/Shopify/toxiproxy) · [Rule of three](https://en.wikipedia.org/wiki/Rule_of_three_%28statistics%29) |
| [[CC-9부_서비스_간_복구와_검증_방법#^cc-35\|35장]] | [Google SRE Book, Monitoring Distributed Systems](https://sre.google/sre-book/monitoring-distributed-systems/) · [HikariCP, About Pool Sizing](https://github.com/brettwooldridge/HikariCP/wiki/About-Pool-Sizing) · [wrk2](https://github.com/giltene/wrk2) · [USENIX ;login:, Metastable Failures in the Wild](https://www.usenix.org/publications/loginonline/metastable-failures-wild) · [MySQL 8.4, sys.innodb_lock_waits](https://dev.mysql.com/doc/refman/8.4/en/sys-innodb-lock-waits.html) · [PostgreSQL 17, pg_blocking_pids](https://www.postgresql.org/docs/17/functions-info.html) |
| [[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-36\|36장]] | [Java EE 6 Tutorial, Locking and Concurrency](https://docs.oracle.com/javaee/6/tutorial/doc/gkjhz.html) · [Vlad Mihalcea, Bulk update optimistic locking](https://vladmihalcea.com/bulk-update-optimistic-locking) · [PostgreSQL 17, Read Committed](https://www.postgresql.org/docs/17/transaction-iso.html#XACT-READ-COMMITTED) · [MySQL 8.4, Locking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-locking-reads.html) |
| [[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-37\|37장]] | [Java 21, Runtime.halt](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/lang/Runtime.html#halt%28int%29) · [Apache Kafka 4.1, Consumer Configs group.instance.id](https://kafka.apache.org/41/documentation.html#consumerconfigs_group.instance.id) |
| [[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-38\|38장]] | [Google SRE Book, Addressing Cascading Failures](https://sre.google/sre-book/addressing-cascading-failures/) · [AWS Builders' Library, Avoiding fallback in distributed systems](https://builder.aws.com/content/3EuS9Sakq7L3VLQIF3qzfMfke1Y/avoiding-fallback-in-distributed-systems) · [Azure Architecture Center, Bulkhead pattern](https://learn.microsoft.com/en-us/azure/architecture/patterns/bulkhead) |
| [[CC-10부_하나의_서비스를_끝까지_검증하기#^cc-39\|39장]] | [Michael Nygard, Documenting Architecture Decisions](https://cognitect.com/blog/2011/11/15/documenting-architecture-decisions) · [PostgreSQL 17, Deadlocks](https://www.postgresql.org/docs/17/explicit-locking.html#LOCKING-DEADLOCKS) · [MySQL 8.4, How to Minimize and Handle Deadlocks](https://dev.mysql.com/doc/refman/8.4/en/innodb-deadlocks-handling.html) |
