---
id: "18-01"
title: "배치 처리란: Spring Batch 구조"
part: "18 Spring Batch와 스케줄링"
track: "메시징·배치"
type: chapter
level: 입문
status: 완료
animation: 계획
star: false
verified: 2026-11-05
versions: "Spring Framework 7.0 · Spring Boot 4.1 · Spring Batch 6.0"
tags: [spring, spring/messaging]
---

# 18-01. 배치 처리란: Spring Batch 구조

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 매일 밤 수백만 건을 처리하는 프로그램은 어떻게 만들까?
>
> 이 장을 마치면,
> - 배치 처리와 온라인 처리의 차이를 **설명할 수 있어요**
> - 배치의 요구사항(대용량 · 재시작 · 모니터링)을 Spring Batch의 어느 부품이 푸는지 **짝지을 수 있어요**
> - Job · Step · JobRepository · JobOperator가 실행 중에 하는 일을 **순서대로 말할 수 있어요**
> - `BATCH_` 메타데이터 테이블을 보고 어떤 실행이 어디서 실패했는지 **읽어 낼 수 있어요**
> - Boot 4.1에서 첫 Job을 파라미터와 함께 **실행하고, 메모리 · JDBC 저장소 중 알맞은 것을 고를 수 있어요**
>
> ⏱ 35분 · 난이도 🟢 입문 · 선수 지식: [[03-09_비동기와_스케줄링|03-09 @Scheduled]], [[08-04_트랜잭션_기초_DB관점|08-04 트랜잭션 기초]] (몰라도 읽을 수 있어요) · 📌 기준 Spring Framework 7.0 · Boot 4.1 · Spring Batch 6.0 (확인 2026-11-05)

> **한 줄 요약**: 배치는 사람 없이 **정해진 데이터 묶음을 끝까지** 처리하는 프로그램이에요. Spring Batch는 일을 **Job → Step**으로 나눠 실행하면서 진행 상황을 **JobRepository(작업 일지)에** 적어, 실패해도 **멈춘 곳부터 다시** 돌릴 수 있게 해 줘요.

🗺 **지금 어디쯤?** `메시징·배치` › `18 Spring Batch와 스케줄링` › **배치 처리란** — 앞 파트에서는 이벤트와 메시지로 **일이 생길 때마다 한 건씩** 처리했어요. 이 장에서는 **모아서 한꺼번에** 처리하는 배치의 큰 그림과 첫 Job 실행을 다루고, 다음 장에서는 같은 Job을 두 번 실행하면 무슨 일이 생기는지(JobInstance · JobParameters)를 파고들어요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **배치 처리(batch processing)** | 데이터를 **모아 두었다가 한꺼번에**, 사람의 개입 없이 끝까지 처리하는 방식. 예: 매일 밤 전날 매출 정산 |
| **온라인 처리(online processing)** | 요청이 올 때마다 **바로 한 건씩** 처리하고 응답하는 방식. 예: 주문 API |
| **Job** | 배치로 하는 **일 하나 전체**. 예: `dailySettlementJob`. Step 하나 이상으로 이뤄져요 |
| **Step** | Job 안의 **독립된 한 단계**. 예: "집계", "리포트". 정해진 순서대로 실행돼요 |
| **Tasklet** | Step 안에서 **한 번 실행하고 끝나는** 작업. SQL 한 문장, 파일 정리 같은 일 |
| **청크(chunk) 처리** | **N건씩 읽고 → 가공하고 → 한 번에 쓰고 커밋**하기를 반복하는 대용량 처리 방식 |
| **JobRepository** | 어떤 Job을 어떤 파라미터로 실행했고 **어느 Step까지 성공했는지** 적는 저장소 |
| **JobOperator** | Job을 **시작 · 중지 · 재시작**하는 조작 창구. Spring Batch 6부터 `JobLauncher`의 일까지 맡아요 |
| **JobParameters** | 실행할 때 넘기는 값. 예: `targetDate=2026-11-04`. 파라미터가 다르면 **다른 실행**으로 봐요 |
| **메타데이터(metadata)** | 데이터를 설명하는 데이터. 여기서는 상태 · 시간 · 건수 같은 **실행 기록**(`BATCH_` 테이블) |
| **재시작(restart)** | 실패한 Job을 같은 파라미터로 다시 돌릴 때 **끝난 Step은 건너뛰고** 실패한 곳부터 잇는 것 |
| **배치 윈도(batch window)** | 배치를 돌려도 서비스에 지장이 없는 **시간대**. 예: 새벽 2~5시 |
| **종료 코드(exit code)** | 프로그램이 끝나며 운영체제에 돌려주는 숫자. 0은 성공, 그 밖은 실패로 읽는 게 관례예요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**는 지점이 늘어 하루 주문이 수십만 건이 됐어요. 점주는 매일 아침 **전날 매출 정산**을 받아야 해요([[00-04_Spring_Café_예제_도메인|00-04]]). 처음에는 [[03-09_비동기와_스케줄링|03-09]]의 `@Scheduled`로 만들었어요.

```java
// 설명용 코드 — 클래스 선언과 리포지토리 · 서비스 정의는 생략했어요
@Scheduled(cron = "0 0 2 * * *")                                          // 매일 새벽 2시
public void settle() {
    List<Order> orders = orderRepository.findCompletedOn(yesterday());     // ① 전날 주문을 전부 메모리로
    orders.forEach(settlementService::add);                                // ② 한 건씩 정산에 반영
    reportService.sendToOwners();                                          // ③ 점주에게 리포트
}
```

주문이 80만 건이 되자 문제가 줄줄이 터졌어요.

1. **대용량** — ①에서 `OutOfMemoryError`가 나요. 트랜잭션 하나로 묶으면 락이 몇 시간 유지돼 아침 주문까지 느려져요.
2. **재시작** — 79만 번째에서 실패하면 기록이 없어 **처음부터** 다시 해요. 이미 반영한 주문을 또 더하면 매출이 **두 배**예요.
3. **모니터링** — "어젯밤 정산이 돌았나? 몇 건? 몇 분?"에 답하려면 로그를 뒤져야 해요.
4. **중복 실행** — 실수로 한 번 더 돌리면 같은 날 정산이 두 번 들어가요.
5. **모두가 다시 만든다** — 레퍼런스도 표준 배치 아키텍처가 없어 **일회성 사내 솔루션이 넘쳐났다**고 적어요.

**해결 아이디어**: 배치를 **Job → Step**으로 나누고 실행마다 **무엇을 · 어떤 파라미터로 · 어디까지** 했는지 **일지(JobRepository)에** 남기자. 대용량은 **N건씩 커밋**하고, 실패하면 **멈춘 곳부터** 하자. 뼈대는 프레임워크가, 업무 로직은 개발자가. 그게 Spring Batch예요.

### 2.1 배치와 온라인, 무엇이 다를까

| 구분 | 온라인 처리 | 배치 처리 |
|---|---|---|
| 시작 계기 | 사용자의 요청 | 시각(스케줄) · 앞선 작업 완료 · 운영자 명령 |
| 처리 단위 | 한 건 | 수천~수억 건의 묶음 |
| 좋은 성능의 기준 | 응답 시간 · 가용성 | 처리량 · **배치 윈도 안에 끝나기** |
| 실패했을 때 | 사용자가 다시 누름 | 기록을 보고 **이어서 재실행** |
| ☕ 예 | 주문 · 결제 API | 일일 정산, 만료 쿠폰 회수 |

17파트의 메시징이 "생길 때마다 한 건씩"이라면 배치는 "모아서 한꺼번에"예요. 실제 서비스는 둘을 함께 써요(알림은 이벤트로 즉시, 정산은 밤에 배치로). 24시간 서비스가 늘어 배치 윈도는 줄어드는 중이라, 아키텍처 문서는 온라인과 같은 데이터를 다루는 배치에 **락을 몇 초 이상 잡지 말고 몇 건마다 커밋**하라고 권해요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 매장 문을 닫으면 **마감 업무**가 시작돼요. 본사의 **마감 업무 매뉴얼**(Job)에는 ① 포스기 매출 집계 ② 점주에게 매출 보고(Step)가 순서대로 적혀 있어요. **야간 매니저**(JobOperator)는 "**11월 4일 자** 마감 시작!"(JobParameters)을 외치고, 항목을 끝낼 때마다 **마감 일지**(JobRepository)에 시각 · 처리 건수를 적고 서명해요.
>
> ②에서 팩스가 고장 나 멈추면 일지에 "① 완료, ② 실패"가 남고, 다음 날 다른 매니저도 일지를 보고 **②부터** 해요. "11월 4일 마감 한 번 더!"라는 말에는 **완료 서명**을 보고 거절해요. 마감을 **언제** 시작할지는 매니저가 아니라 **알람 시계 담당**([[03-09_비동기와_스케줄링|03-09]]의 `TaskScheduler`)이 알려 줘요.
>
> **비유와 실제가 다른 점**: Spring Batch는 **일지에 적힌 것만** 알아요. Boot 4의 기본인 메모리 저장소는 앱이 끝날 때 일지를 **버리는** 셈이라 다음 실행에서는 재시작도 중복 방지도 안 돼요(4.5). 또 실제 일지는 커밋 횟수 · 읽은 위치(실행 컨텍스트)까지 적어서 Step **중간**부터 이어 갈 수도 있어요([[18-05_실패_처리와_재시작|18-05]]).

---

## 4. 🟢 핵심 개념과 동작 원리

> [!todo] 🎬 애니메이션 제작 예정
> **장면**: JobOperator가 `dailySettlementJob`을 시작하면 Step(집계 → 리포트)이 차례로 실행되고, 각 Step의 시작 · 완료 · 실패가 JobRepository(메타데이터 테이블)에 한 줄씩 기록되는 장면 · 파일: `assets/18-01-job-step-repository.svg`
> 제작 전까지는 아래 그림과 단계 설명으로 흐름을 따라가 보세요.

```mermaid
sequenceDiagram
    autonumber
    participant R as Boot · 스케줄러
    participant O as JobOperator
    participant DB as JobRepository<br>(BATCH_ 테이블)
    participant J as Job
    participant S1 as aggregateStep
    participant S2 as reportStep
    R->>O: start(job, targetDate=2026-11-04)
    O->>DB: 같은 이름 + 파라미터 기록이 있나?
    DB-->>O: 없음 → JobInstance · JobExecution 기록
    O->>J: execute(jobExecution)
    J->>DB: JobExecution = STARTED
    J->>S1: execute(stepExecution)
    S1->>DB: StepExecution STARTED
    S1->>DB: COMPLETED · 커밋 1 · 쓰기 1
    J->>S2: execute(stepExecution)
    S2->>DB: STARTED → COMPLETED
    J->>DB: JobExecution = COMPLETED
    O-->>R: JobExecution(COMPLETED)
```

1. **시작 요청** — Boot(시작 시 자동)나 스케줄러가 `JobOperator#start(job, 파라미터)`를 불러요. 파라미터는 **이번 실행이 무엇인지**(11월 4일 자 정산) 알려 줘요.
2. **일지 확인** — "같은 이름 + 같은 파라미터로 실행한 적이 있나?" 이 조합이 **JobInstance**(논리적 실행), 그것을 시도한 한 번이 **JobExecution**이에요([[18-02_Job과_Step|18-02]]).
3. **새 기록** — 처음이면 둘을 새로 적어요. 이미 **완료된** 인스턴스면 거절해요(함정 4).
4. **Job 실행** — `STARTED`로 적고 Step을 **정해진 순서대로** 실행해요.
5. **Step마다 기록** — 시작할 때 **StepExecution**을 만들고, 끝나면 상태 · 커밋 횟수 · 읽기/쓰기 건수를 적어요.
6. **실패하면 멈춤** — Step이 실패하면 Job은 `FAILED`, 뒤 Step은 **시작조차 안 해** 기록도 없어요.
7. **끝** — 마지막 Step의 상태가 Job의 상태가 되고 `JobExecution`이 돌아와요.

### 4.1 세 층 구조와 등장인물 넷

아키텍처 문서는 전체를 세 층으로 나눠요. **Application**(내 Job 설정 · 업무 로직) · **Batch Core**(아래 넷이 있는 실행 엔진) · **Batch Infrastructure**(리더/라이터 같은 공용 부품)예요.

| 부품 | 하는 일 | ☕ 비유 |
|---|---|---|
| **Job** (`JobBuilder` → `SimpleJob`) | Step 순서와 재시작 가능 여부를 담은 작업 정의 | 마감 업무 매뉴얼 |
| **Step** (`StepBuilder`) | 독립된 한 단계 (Tasklet 또는 청크) | 매뉴얼의 한 항목 |
| **JobRepository** | 모든 실행 기록의 저장 · 조회 | 마감 일지 |
| **JobOperator** | 시작 · 중지 · 재시작 · 포기 · 복구 | 야간 매니저 |

레퍼런스의 "배치 도메인 언어" 장 요약: **Job은 Step 하나 이상을 갖고, JobOperator로 조작되며, 실행 메타데이터는 JobRepository에 저장되고 거기서 복원된다.** 6.0에서 JobRepository는 조회용 `JobExplorer`를, JobOperator는 실행용 `JobLauncher`를 흡수했어요([[18-02_Job과_Step|18-02]]).

### 4.2 Step의 두 모양 — Tasklet과 청크

```mermaid
flowchart LR
    T1["Tasklet Step<br>execute() 한 번"] --> T2["FINISHED"]
    R["ItemReader<br>한 건씩 읽기"] --> P["ItemProcessor<br>가공 (선택)"] --> W["ItemWriter<br>N건 한 번에 쓰기"]
    W -->|"커밋 후 다음 N건"| R
```

- **Tasklet**: "SQL 한 문장으로 집계"처럼 **한 번에 끝나는** 일이에요. 이 장의 예제는 모두 Tasklet이에요.
- **청크**: 80만 건을 **1,000건씩 읽고 → 가공하고 → 쓰고 → 커밋**해요. 메모리엔 1,000건만 올라가고 실패해도 마지막 커밋까지는 남아요. 꺼내고 · 바꾸고 · 싣는 **ETL**(Extract · Transform · Load)과 같은 모양이에요([[18-03_Chunk_지향_처리|18-03]], [[18-04_Reader와_Writer_실전|18-04]]).

### 4.3 배치의 요구사항과 Spring Batch의 답

| 요구사항 | Spring Batch의 답 | 깊이 다루는 장 |
|---|---|---|
| **대용량** | 청크 처리(N건마다 커밋), 커서 · 페이징 리더, 멀티스레드 · 파티셔닝 | [[18-03_Chunk_지향_처리\|18-03]] · [[18-07_확장과_병렬_처리\|18-07]] |
| **재시작** | 실행 기록 + ExecutionContext, 완료된 Step 건너뛰기, Skip · Retry | [[18-05_실패_처리와_재시작\|18-05]] |
| **중복 실행 방지** | "Job 이름 + 식별 파라미터" = JobInstance, 완료된 인스턴스는 거절 | [[18-02_Job과_Step\|18-02]] |
| **모니터링** | `BATCH_` 테이블, Micrometer 메트릭(`spring.batch.job` 등), JFR(6.0), 종료 코드 | [[18-08_배치_운영\|18-08]] |

### 4.4 메타데이터 테이블 — 일지의 실제 모습

JDBC 저장소의 일지는 **테이블 6개**이고, 자바 도메인 객체와 거의 그대로 대응해요(메타데이터 스키마 부록).

```mermaid
erDiagram
    BATCH_JOB_INSTANCE ||--o{ BATCH_JOB_EXECUTION : "시도 여러 번"
    BATCH_JOB_EXECUTION ||--o{ BATCH_JOB_EXECUTION_PARAMS : "파라미터"
    BATCH_JOB_EXECUTION ||--|| BATCH_JOB_EXECUTION_CONTEXT : "Job 상태"
    BATCH_JOB_EXECUTION ||--o{ BATCH_STEP_EXECUTION : "Step 실행"
    BATCH_STEP_EXECUTION ||--|| BATCH_STEP_EXECUTION_CONTEXT : "Step 상태"
```

| 테이블 | 한 줄의 뜻 · 주요 컬럼 |
|---|---|
| `BATCH_JOB_INSTANCE` | JobInstance — "정산 Job의 11월 4일 자" · `JOB_NAME`, `JOB_KEY`(식별 파라미터 해시) |
| `BATCH_JOB_EXECUTION` | JobExecution — 한 번의 시도 · `STATUS`, `EXIT_CODE`, `START_TIME`, `END_TIME` |
| `BATCH_JOB_EXECUTION_PARAMS` | 시도에 넘긴 파라미터 · 이름 · 타입 · 값 · `IDENTIFYING` |
| `BATCH_STEP_EXECUTION` | StepExecution · `STATUS`, `COMMIT_COUNT`, `READ_COUNT`, `WRITE_COUNT`, `ROLLBACK_COUNT` |
| `BATCH_JOB_EXECUTION_CONTEXT` · `BATCH_STEP_EXECUTION_CONTEXT` | ExecutionContext — 저장해 둔 상태(예: 몇 번째 줄까지 읽었나) |

ID용 시퀀스 3개(`BATCH_JOB_INSTANCE_SEQ` 등)도 있고, DDL은 `spring-batch-core.jar`의 `org/springframework/batch/core/schema-<플랫폼>.sql`에 DB별로 들어 있어요.

### 4.5 저장소는 두 갈래 — 메모리와 JDBC

Boot 4는 스타터를 둘로 나눴어요. 무엇을 넣느냐가 곧 **일지를 남기느냐**의 선택이에요.

| | `spring-boot-starter-batch` | `spring-boot-starter-batch-jdbc` |
|---|---|---|
| JobRepository | `ResourcelessJobRepository` (메모리) | JDBC 기반 `SimpleJobRepository` |
| 기록 | 실행 **하나**만 메모리에, 앱이 끝나면 사라짐 | `BATCH_` 테이블에 영구 저장 |
| 다음 실행에서 재시작 · 중복 방지 | 안 됨 | 됨 |
| DB | 필요 없음 | `DataSource` 필요, 내장 DB면 스키마 자동 생성 |
| 어울리는 곳 | 처음부터 다시 해도 되는 일회성 작업, 학습 · 테스트 | 정산처럼 이어서 해야 하는 운영 배치 |

MongoDB 일지는 Boot 4.1의 `spring-boot-starter-batch-data-mongodb`로 써요. 메모리 저장소는 자바독 말대로 "**자기 JVM에서 한 번 실행하는** Job"용이고 **스레드 안전하지 않아요**.

---

## 5. 🟡 코드로 보기

> 5.1은 단일 파일, 5.2~5.4는 Boot 4.1.1 · Spring Batch 6.0.5 · H2 2.4.240 · JDK 21에서 실제로 실행했어요. 로그는 시간 · 스레드 표시를 줄였어요.

### 5.1 순수 Java로 만든 미니 배치

Spring Batch의 핵심인 "**일지를 보고 판단하기**"를 흉내 내 볼게요.

```java
import java.util.*;

public class MiniBatch {
    record Step(String name, Runnable work) {}

    // ① 미니 JobRepository: (Job 이름 + 파라미터) → 끝낸 Step 목록 · 완료 여부
    static final Map<String, Set<String>> doneSteps = new HashMap<>();
    static final Set<String> completedInstances = new HashSet<>();
    static int executionSeq = 0;

    static void launch(String jobName, List<Step> steps, String params) {
        String instance = jobName + params;                          // ② 논리적 실행 하나
        if (completedInstances.contains(instance)) {
            System.out.println("거절: " + instance + "는 이미 완료");
            return;
        }
        System.out.println("실행 #" + ++executionSeq + ": " + instance); // ③ 시도마다 새 번호
        Set<String> done = doneSteps.computeIfAbsent(instance, k -> new HashSet<>());
        for (Step step : steps) {
            if (done.contains(step.name())) {                        // ④ 끝낸 Step은 건너뜀
                System.out.println("  " + step.name() + " 건너뜀");
                continue;
            }
            try {
                step.work().run();
                done.add(step.name());
                System.out.println("  " + step.name() + " COMPLETED");
            } catch (RuntimeException e) {                            // ⑤ 실패하면 Job 중단
                System.out.println("  " + step.name() + " FAILED: " + e.getMessage());
                return;
            }
        }
        completedInstances.add(instance);
    }

    public static void main(String[] args) {
        boolean[] serverDown = {true};
        List<Step> steps = List.of(
                new Step("aggregateStep", () -> {}),
                new Step("reportStep", () -> {
                    if (serverDown[0]) throw new IllegalStateException("리포트 서버 응답 없음");
                }));

        launch("dailySettlementJob", steps, "{date=11-04}");         // ⑥ 리포트 실패
        serverDown[0] = false;
        launch("dailySettlementJob", steps, "{date=11-04}");         // ⑦ 같은 날짜로 다시
        launch("dailySettlementJob", steps, "{date=11-04}");         // ⑧ 또 실행
        launch("dailySettlementJob", steps, "{date=11-05}");         // ⑨ 다음 날짜
    }
}
// 출력 (java -Dstdout.encoding=UTF-8 MiniBatch.java, JDK 21에서 실행):
// 실행 #1: dailySettlementJob{date=11-04}
//   aggregateStep COMPLETED
//   reportStep FAILED: 리포트 서버 응답 없음
// 실행 #2: dailySettlementJob{date=11-04}
//   aggregateStep 건너뜀
//   reportStep COMPLETED
// 거절: dailySettlementJob{date=11-04}는 이미 완료
// 실행 #3: dailySettlementJob{date=11-05}
//   aggregateStep COMPLETED
//   reportStep COMPLETED
```

① 일지 = 실제의 `JobRepository`. ② "이름 + 파라미터" = **JobInstance**(실제로는 식별 파라미터의 MD5를 `JOB_KEY`에 저장). ③ 시도마다 새 번호 = **JobExecution**, \#1과 \#2는 한 인스턴스의 두 시도예요.
④ ⑦에서 끝낸 Step을 건너뛰었어요. 실제로는 `SimpleStepHandler#shouldStart()`가 판단해요. ⑤ 실패하면 뒤 Step은 돌지 않아요(`SimpleJob`도 같아요).
⑧ 완료된 인스턴스는 거절해요. 실제로는 `JobInstanceAlreadyCompleteException`이에요(5.4). ⑨ 날짜가 다르면 새 인스턴스예요.

### 5.2 Spring Boot로 만든 첫 Job — 메모리 저장소

의존성은 `spring-boot-starter-batch` 하나예요. DB 없이 돌아가요.

```java
package cafe.hello;

import org.springframework.batch.core.job.Job;                         // 6.0의 새 패키지들
import org.springframework.batch.core.step.Step;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
// 나머지 import(JobBuilder · StepBuilder · JobRepository · SpringApplication · @SpringBootApplication · @Bean)는 생략했어요

@SpringBootApplication
public class HelloBatchApplication {

    public static void main(String[] args) {
        // ① 배치 앱은 일이 끝나면 종료하고, Job 결과를 종료 코드로 알려요
        System.exit(SpringApplication.exit(SpringApplication.run(HelloBatchApplication.class, args)));
    }

    @Bean
    Step helloStep(JobRepository jobRepository) {                      // ② Boot가 만들어 둔 JobRepository
        return new StepBuilder("helloStep", jobRepository)
                .tasklet((contribution, chunkContext) -> {             // ③ 한 번 실행하고 끝나는 Tasklet
                    System.out.println("☕ Spring Café 배치 첫 출근!");
                    return RepeatStatus.FINISHED;                      // ④ "이 Step은 끝났어요"
                })
                .build();
    }

    @Bean
    Job helloJob(JobRepository jobRepository, Step helloStep) {
        return new JobBuilder("helloJob", jobRepository)               // ⑤ Job = Step의 순서표
                .start(helloStep)
                .build();
    }
}
```

```text
INFO  JobLauncherApplicationRunner : Running default command line with: []
INFO  TaskExecutorJobLauncher      : Job: [SimpleJob: [name=helloJob]] launched with the following parameters: [{}]
INFO  AbstractStep                 : Executing step: [helloStep]
☕ Spring Café 배치 첫 출근!
INFO  AbstractStep                 : Step: [helloStep] executed in 8ms
INFO  TaskExecutorJobLauncher      : Job: [SimpleJob: [name=helloJob]] completed … status: [COMPLETED] in 10ms
```

① Boot가 넣어 둔 `JobExecutionExitCodeGenerator`가 Job 상태를 종료 코드로 바꿔 줘요(성공 0, 실패 5).
② DB가 없으니 자동 구성이 메모리 저장소(`ResourcelessJobRepository`)를 만들어요.
③ Tasklet은 `(StepContribution, ChunkContext) -> RepeatStatus` 함수예요. 6.0에서는 트랜잭션 매니저를 생략할 수 있는데, 그러면 실제 트랜잭션이 없는 `ResourcelessTransactionManager`가 쓰여요(함정 5).
④ `FINISHED`면 끝, `CONTINUABLE`이면 한 번 더 불러요.
⑤ Job 빈이 **하나뿐**이라 Boot가 시작하며 자동 실행했어요. 6.0의 `new JobBuilder(jobRepository)`는 **빈 이름**을 Job 이름으로 써요. 달라진 import 경로는 9절에 있어요.

### 5.3 ☕ Spring Café 실무 — 일일 정산 Job (JDBC 저장소)

이번엔 일지를 DB에 남겨요. 의존성은 `spring-boot-starter-batch-jdbc`와 `com.h2database:h2`(runtime)예요. 업무 테이블은 `schema.sql`·`data.sql`로 만들어요(Boot가 내장 DB에 자동 실행).

```sql
CREATE TABLE orders (id BIGINT PRIMARY KEY, member_name VARCHAR(50) NOT NULL, final_price INT NOT NULL,
                     status VARCHAR(20) NOT NULL, ordered_at TIMESTAMP NOT NULL);
CREATE TABLE settlement (settle_date DATE PRIMARY KEY, order_count INT NOT NULL, total_amount BIGINT NOT NULL);
-- data.sql (요약): 11-04 완료 3건(3,500 · 4,500 · 4,050원) + 취소 1건(5,000원), 11-05 완료 1건(3,500원)
```

Job 설정이에요. `package cafe.settlement;`과 import는 생략했어요(5.2에 `LocalDate`·`JdbcTemplate`·`PlatformTransactionManager`가 더해져요). 메인 클래스는 5.2와 같은 모양의 `CafeBatchApplication`이에요.

```java
@Configuration
public class DailySettlementJobConfig {

    @Bean
    Job dailySettlementJob(JobRepository jobRepository, Step aggregateStep, Step reportStep) {
        return new JobBuilder("dailySettlementJob", jobRepository)
                .start(aggregateStep)                                       // ① 1단계: 집계
                .next(reportStep)                                           //    2단계: 리포트
                .build();
    }

    @Bean
    Step aggregateStep(JobRepository jobRepository, PlatformTransactionManager transactionManager,
                       JdbcTemplate jdbc) {
        return new StepBuilder("aggregateStep", jobRepository)
                .tasklet((contribution, chunkContext) -> {
                    LocalDate date = contribution.getStepExecution()
                            .getJobParameters().getLocalDate("targetDate");      // ② 실행 파라미터
                    int rows = jdbc.update("""
                            INSERT INTO settlement (settle_date, order_count, total_amount)
                            SELECT ?, COUNT(*), COALESCE(SUM(final_price), 0)
                              FROM orders
                             WHERE status = 'COMPLETED' AND CAST(ordered_at AS DATE) = ?
                            """, date, date);
                    contribution.incrementWriteCount(rows);                 // ③ 메타데이터에 남길 처리 건수
                    return RepeatStatus.FINISHED;
                }, transactionManager)                                      // ④ Tasklet을 감쌀 트랜잭션
                .build();
    }

    @Bean
    Step reportStep(JobRepository jobRepository, PlatformTransactionManager transactionManager,
                    JdbcTemplate jdbc) {
        return new StepBuilder("reportStep", jobRepository)
                .tasklet((contribution, chunkContext) -> {
                    LocalDate date = contribution.getStepExecution()
                            .getJobParameters().getLocalDate("targetDate");
                    var row = jdbc.queryForMap(
                            "SELECT order_count, total_amount FROM settlement WHERE settle_date = ?", date);
                    System.out.printf("[정산] %s 완료 주문 %d건, 매출 %,d원%n",
                            date, row.get("order_count"), row.get("total_amount"));
                    return RepeatStatus.FINISHED;
                }, transactionManager)
                .build();
    }
}
```

① `start()`로 첫 Step을, `next()`로 다음 Step을 이어요(조건 분기는 [[18-06_흐름_제어와_스코프|18-06]]).
② 파라미터는 `StepExecution → JobParameters`에서 타입별로 꺼내요(`@StepScope` 주입은 [[18-06_흐름_제어와_스코프|18-06]]).
③ 건수를 올려 주면 `WRITE_COUNT`에 남아요. 집계는 SQL 한 문장이라 Tasklet이 알맞아요.
④ Boot가 만든 `DataSourceTransactionManager`예요. `INSERT`는 이 트랜잭션 안에서 실행되고 Step이 끝날 때 커밋돼요.

파라미터는 **`--` 없이** `이름=값,타입`으로 줘요. `java -cp target/classes:… cafe.settlement.CafeBatchApplication targetDate=2026-11-04,java.time.LocalDate`로 실행했어요(jar라면 `java -jar app.jar targetDate=…`).

```text
INFO  JobLauncherApplicationRunner : Running default command line with: [targetDate=2026-11-04,java.time.LocalDate]
INFO  TaskExecutorJobLauncher      : Job: [SimpleJob: [name=dailySettlementJob]] launched with the following parameters: [{JobParameter{name='targetDate', value=2026-11-04, type=class java.time.LocalDate, identifying=true}}]
INFO  AbstractStep                 : Executing step: [aggregateStep]
INFO  AbstractStep                 : Executing step: [reportStep]
[정산] 2026-11-04 완료 주문 3건, 매출 12,050원
INFO  TaskExecutorJobLauncher      : Job: … status: [COMPLETED] in 132ms
```

취소 주문은 빠지고 3,500 + 4,500 + 4,050 = **12,050원**이에요. 이제 일지를 펼쳐 볼게요. `@Order(1)`을 단 `ApplicationRunner`(`BatchMetadataPrinter`, 코드 생략)가 Boot의 `JobLauncherApplicationRunner`(순서 0) 뒤에 `BATCH_` 테이블을 조회해 찍었어요([[05-06_SpringApplication_실행_과정|05-06]]). Step 행의 마지막 두 열은 `COMMIT_COUNT`, `WRITE_COUNT`예요.

```text
> BATCH_JOB_INSTANCE
  [1, dailySettlementJob, 61a9378306024a08be64e08cdd0ca7ec]
> BATCH_JOB_EXECUTION
  [1, 1, COMPLETED, COMPLETED]
> BATCH_JOB_EXECUTION_PARAMS
  [1, targetDate, java.time.LocalDate, 2026-11-04, Y]
> BATCH_STEP_EXECUTION
  [1, aggregateStep, COMPLETED, 1, 1]
  [2, reportStep, COMPLETED, 1, 0]
```

인스턴스 1개(`JOB_KEY`는 식별 파라미터 해시), 실행 1번, `LocalDate` 식별 파라미터(`Y`), Step 둘은 커밋 1회씩이고 집계 Step만 쓰기 1건이에요. 테이블은 Boot가 만들었어요. `spring.batch.jdbc.initialize-schema` 기본값이 `embedded`라 **내장 DB일 때만** `schema-h2.sql`을 실행해요.

### 5.4 JobOperator로 직접 실행하기

시작할 때가 아니라 원하는 때 돌리려면 `JobOperator`를 직접 불러요. 스케줄러나 관리 화면이 이 방법을 써요([[18-08_배치_운영|18-08]]). `package`·import는 생략했어요.

```java
@Component
public class SettlementLauncher {

    private final JobOperator jobOperator;
    private final Job dailySettlementJob;

    public SettlementLauncher(JobOperator jobOperator, Job dailySettlementJob) {
        this.jobOperator = jobOperator;
        this.dailySettlementJob = dailySettlementJob;
    }

    public BatchStatus settle(LocalDate date) throws JobExecutionException {
        JobParameters params = new JobParametersBuilder()
                .addLocalDate("targetDate", date)                               // ① 식별 파라미터
                .toJobParameters();
        JobExecution execution = jobOperator.start(dailySettlementJob, params); // ② 실행 요청
        return execution.getStatus();                                           // ③ 끝난 뒤의 상태
    }
}

// 테스트(@SpringBootTest(properties = "spring.batch.job.enabled=false"))에서
// settle(11-04) → settle(11-04) 다시 → settle(11-05) 순서로 호출. 출력 (실행 확인):
// 1회차: COMPLETED
// 2회차: JobInstanceAlreadyCompleteException - A job instance already exists and is complete for identifying
//        parameters={JobParameter{name='targetDate', value=2026-11-04, …}}.  If you want to run this job again, change the parameters.
// 3회차: COMPLETED
```

① `addLocalDate()`는 기본으로 **식별(identifying)** 파라미터라 JobInstance를 가르는 데 쓰여요.
② 6.0의 실행 입구예요. 5.x의 `JobLauncher#run()` 자리예요.
③ 기본 `SyncTaskExecutor`라 Job이 **호출한 스레드에서 끝까지** 돈 뒤 반환돼요. 2회차가 5.1 ⑧의 "거절"이 진짜로 일어난 모습이에요.

> [!example] 🧪 직접 해보기
> 1. 5.3을 `targetDate=2026-11-05,java.time.LocalDate`로 실행하면 `[정산] 2026-11-05 완료 주문 1건, 매출 3,500원`이 찍히고 `JOB_KEY`가 4일과 달라요.
> 2. 같은 날짜로 앱을 다시 실행해도 거절되지 않아요. H2 **메모리** DB라 일지도 프로세스와 함께 사라져서예요. 일지가 남는 DB라면 5.4의 2회차처럼 거절돼요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Spring Batch는 스케줄러다"
> **왜 그렇게 생각하기 쉬울까?** 배치는 "매일 밤 2시에 도는 것"이라는 인상이 강해서요.
> ✅ **사실**: Spring Batch는 **무엇을 어떻게 처리하고 기록할지**만 맡아요. 레퍼런스 소개 장은 "Spring Batch is not a scheduling framework"라고 못 박고, Quartz · Control-M 같은 스케줄러와 **함께 쓰도록** 만들었다고 해요. **언제**는 `@Scheduled` · Quartz · 쿠버네티스 CronJob이 정해요([[18-08_배치_운영|18-08]]).

> [!failure] ❌ 오해 2: "Spring Batch를 쓰면 메타데이터 DB가 반드시 필요하다" (또는 그 반대)
> **왜 그렇게 생각하기 쉬울까?** Batch 5 / Boot 3까지는 JDBC 저장소가 기본이라 예전 자료가 모두 그렇게 말해요.
> ✅ **사실**: 6.0의 `DefaultBatchConfiguration`·`@EnableBatchProcessing`과 Boot 4의 `spring-boot-starter-batch`는 기본이 **메모리 저장소**예요("스타터만 넣으면 기록이 남는다"도 오해). Boot 4.0 마이그레이션 가이드는 업그레이드하면 **기존 DB에 메타데이터를 더 이상 저장하지 않으니** `-jdbc` 스타터로 바꾸라고 안내해요(4.5).

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `--targetDate=…`로 넘긴 파라미터가 사라진다
> **증상**: `java -jar app.jar --targetDate=2026-11-04`로 실행하자 `launched with the following parameters: [{}]` → `NULL not allowed for column "SETTLE_DATE"`로 실패, 종료 코드 **5**(실행 확인).
> **원인**: Boot는 `--`로 시작하는 인자를 **설정 속성**으로 가져가고, `JobLauncherApplicationRunner`는 `--`가 **없는** 인자만 Job 파라미터로 바꿔요. 5는 `BatchStatus.FAILED`의 순번이에요.
> **해결**: `targetDate=2026-11-04,java.time.LocalDate`로 넘겨요(타입을 빼면 `String`이 돼요). 필수 파라미터는 `JobBuilder#validator(…)`로 시작 전에 검사해요([[18-02_Job과_Step|18-02]]).

> [!warning] ⚠️ 함정 2: 옛 예제처럼 `@EnableBatchProcessing`을 붙였더니 일지가 사라졌다
> **증상**: JDBC 스타터인데 Job은 `COMPLETED`, 일지 조회는 `Table "BATCH_JOB_INSTANCE" not found`(실행 확인).
> **원인**: Boot 배치 자동 구성은 `@EnableBatchProcessing` 빈이나 `DefaultBatchConfiguration`이 있으면 스키마 초기화까지 함께 **물러나요**([[05-05_자동_구성의_원리|05-05]]). 6.0의 `@EnableBatchProcessing`은 단독으로는 **메모리 저장소**를 등록해요.
> **해결**: Boot에서는 지워요. 직접 구성하려면 `@EnableJdbcJobRepository`를 더하고 스키마는 직접 만들어요.

> [!warning] ⚠️ 함정 3: Job 빈이 두 개가 되자 앱이 뜨지 않는다
> **증상**: `Job name must be specified in case of multiple jobs`로 시작 실패(실행 확인).
> **원인**: Boot 3.0부터 시작 시 자동 실행은 Job이 **하나일 때만** 해요. `JobLauncherApplicationRunner#afterPropertiesSet()`이 막아요.
> **해결**: `spring.batch.job.name=dailySettlementJob`으로 고르거나, `spring.batch.job.enabled=false`로 끄고 `JobOperator`로 실행해요(5.4).

> [!warning] ⚠️ 함정 4: 같은 날짜는 거절되고, incrementer를 달면 파라미터가 무시된다
> **증상 ①**: 어제 날짜로 재실행하자 `JobInstanceAlreadyCompleteException`(5.4). **원인**: 버그가 아니라 **중복 실행 방지**예요(실패한 인스턴스라면 **재시작**돼요).
> **증상 ②**: `.incrementer(new RunIdIncrementer())`를 달았더니 `WARN … defines an incrementer with additional parameters: [{…targetDate…}]. Additional parameters will be ignored.`(실행 확인). **원인**: 6.0의 `JobOperator#start()`는 incrementer가 있으면 넘긴 파라미터를 버리고 `startNextInstance()`로 가요(Boot 자동 실행도 같아요).
> **해결**: 다시 돌릴 이유는 파라미터로 드러내요(예: `rerun=2`). 날짜 같은 의미 있는 파라미터를 받는 Job에는 incrementer를 달지 않아요([[18-02_Job과_Step|18-02]]).

> [!warning] ⚠️ 함정 5: 트랜잭션과 섞어 쓰는 실수 둘
> **증상 ①**: `@Transactional` 안에서 `jobOperator.start()` → `Existing transaction detected in JobRepository. Please fix this and try again (e.g. remove @Transactional annotations from client).`(실행 확인). **원인**: JDBC JobRepository는 기록을 만드는 `create*`를 **새 트랜잭션**(`REQUIRES_NEW` · `SERIALIZABLE`)으로 처리하며 바깥 트랜잭션을 일부러 막아요.
> **증상 ②**: Tasklet에 트랜잭션 매니저를 안 넘겼더니 Step이 실패해도 앞의 `INSERT`가 남아요. **원인**: 생략하면 `ResourcelessTransactionManager`가 쓰여 업무 SQL이 자동 커밋돼요(5.2 ③).
> **해결**: `JobOperator`는 트랜잭션 **밖**에서 부르고, DB를 바꾸는 Step에는 트랜잭션 매니저를 **명시**해요(5.3 ④, 경계는 [[18-03_Chunk_지향_처리|18-03]]).

**베스트 프랙티스**

- **Job 하나 = JVM 하나**: 결과는 종료 코드로 알려요(6.0 마이그레이션 가이드의 모범 사례).
- **운영 DB 스키마는 직접**: `initialize-schema=embedded`는 MySQL · PostgreSQL에 테이블을 만들지 않아요. `schema-<플랫폼>.sql`을 Flyway로 적용하고([[08-14_DB_마이그레이션|08-14]]), DDL에 없는 인덱스를 부록 권고(`JOB_NAME, JOB_KEY` 등)대로 추가해요.
- **일지는 따로, 정리는 주기적으로**: 별도 DB는 그 `DataSource` 빈에 `@BatchDataSource`를 붙여요. 실패한 인스턴스 기록을 지우면 재시작 지점을 잃어요([[18-08_배치_운영|18-08]]).
- **파라미터는 "무엇을 처리하나"를**: 실행 시각을 식별 파라미터로 넣으면 매번 새 인스턴스가 돼 중복 방지가 무력해져요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Batch 6.0.5 · Boot 4.1.1 소스**로 앱 시작부터 `BATCH_STEP_EXECUTION`의 `COMPLETED`까지 따라가 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — Boot 시작부터 `JobOperator#start()`까지 (펼치기)
> 1. **인프라 빈**: `DataSource`·`PlatformTransactionManager`가 있으면 `BatchJdbcAutoConfiguration`(`before = BatchAutoConfiguration`)이 `JdbcDefaultBatchConfiguration` 상속 설정으로 JDBC 저장소를, 없으면 `BatchAutoConfiguration`이 `DefaultBatchConfiguration` 상속 설정으로 `ResourcelessJobRepository`를 등록해요. 둘 다 `@ConditionalOnMissingBean(value = DefaultBatchConfiguration.class, annotation = EnableBatchProcessing.class)`예요(함정 2). 스키마는 `BatchDataSourceScriptDatabaseInitializer`가 만들어요.
> 2. **러너**: `BatchJobLauncherAutoConfiguration` → `JobLauncherApplicationRunner`(이름과 달리 `JobOperator`를 받아요) → `run()` → `getNonOptionArgs()` → `DefaultJobParametersConverter`(`이름=값,타입,식별여부`) → **`jobOperator.start(job, params)`** → `JobExecutionEvent`.
> 3. **종료 코드**: `JobExecutionExitCodeGenerator`가 `BatchStatus#ordinal()`을 돌려줘요. `COMPLETED, STARTING, STARTED, STOPPING, STOPPED, FAILED, …` 순서라 `FAILED`는 5예요.
>
> 📁 `spring-boot-batch/.../autoconfigure/`의 위 클래스들 · `spring-boot-batch-jdbc/.../BatchJdbcAutoConfiguration.java`

> [!info]- 🔬 소스 코드로 확인 2 — `start()`에서 Step 기록까지 (펼치기)
> `JobOperatorFactoryBean`이 만드는 **`TaskExecutorJobOperator`는** `SimpleJobOperator` → `TaskExecutorJobLauncher`(둘 다 6.0 deprecated)를 상속해요. 로그에 `TaskExecutorJobLauncher`가 찍히는 이유예요.
> 1. `TaskExecutorJobOperator#start()`(JFR `JobLaunchEvent`) → `SimpleJobOperator#start()`: incrementer가 있으면 `startNextInstance()`(함정 4), 아니면 `run()`.
> 2. `TaskExecutorJobLauncher#createJobExecution()`: 인스턴스가 없으면 `createJobInstance()`. 있으면 실행 중 → `JobExecutionAlreadyRunningException`, `UNKNOWN` → `JobRestartException`, `COMPLETED`·`ABANDONED` → **`JobInstanceAlreadyCompleteException`**. 통과하면 `createJobExecution()` → `taskExecutor.execute(() -> job.execute(execution))`(기본 `SyncTaskExecutor`).
> 3. `AbstractJob#execute()`: `updateStatus(STARTED)` → `beforeJob()` → `SimpleJob#doExecute()`(Step마다 `handleStep()`, `COMPLETED`가 아니면 `break`) → `finally`에서 `jobRepository.update()` → `afterJob()` → 다시 `update()`.
> 4. `SimpleStepHandler#handleStep()`: `getLastStepExecution()` → `shouldStart()`(지난 상태가 `COMPLETED`이고 `allowStartIfComplete`가 거짓이면 **건너뜀**) → `createStepExecution()`(재시작이면 지난 `ExecutionContext` 상속).
> 5. `AbstractStep#execute()`: `STARTED` 저장 → `beforeStep()` → `open()` → `doExecute()` → `COMPLETED` → `update()`·`updateExecutionContext()` → `afterStep()` → 다시 저장 → `close()`. 기록 저장이 실패하면 `UNKNOWN`으로 두고 "재시작하면 안 된다"고 남겨요(2와 짝).
>
> 📁 `spring-batch-core/.../launch/support/`, `.../job/`, `.../step/AbstractStep.java`

> [!info]- 🔬 소스 코드로 확인 3 — 두 JobRepository의 속 (펼치기)
> - **`ResourcelessJobRepository`(5.2+)**: `jobInstance`·`jobExecution` 필드 **하나씩**뿐이라 같은 JVM 안에서만 거절이 일어나요.
> - **JDBC**: `AbstractJobRepositoryFactoryBean#getObject()`가 `SimpleJobRepository`(DAO 넷)를 `ProxyFactory`로 감싸요. `create*`·`getLastJobExecution*`은 `REQUIRES_NEW` + `SERIALIZABLE`(자바독: "같은 Job의 우발적인 동시 실행을 막는다"), 나머지는 `REQUIRED`이고, `validateTransactionState`(기본 `true`)가 함정 5 ①을 만들어요.
> - **`JOB_KEY`**: `DefaultJobKeyGenerator`가 파라미터를 이름순 정렬해 **식별 파라미터만** 이어 붙여 MD5를 내요. 파라미터가 없으면 빈 문자열의 MD5 `d41d8cd98f00b204e9800998ecf8427e`예요(함정 1 실행에서 확인).
>
> 📁 `.../repository/support/ResourcelessJobRepository.java`, `AbstractJobRepositoryFactoryBean.java`, `.../job/DefaultJobKeyGenerator.java`

> [!info]- 🔬 설계 의도 — 왜 이런 모양일까 (펼치기)
> - **일지가 곧 진실**: 레퍼런스는 Spring Batch가 메인프레임 COBOL · 유닉스 C++ 세대의 배치 참조 아키텍처(Accenture 기여)를 옮겼다고 설명해요. 재시작 · 중복 방지 · 모니터링이 모두 JobRepository에 기대니 기록이 깨지면 `UNKNOWN`으로 멈추고, 기록을 만드는 순간은 `SERIALIZABLE`로 지켜요. "언제"는 빼서 어떤 스케줄러와도 붙게 했어요.
> - **6.0은 "덜 필요하게"**: DB를 강요하지 않으려 메모리 저장소를 기본으로 하고 `JobLauncher`·`JobExplorer` 같은 빈을 줄였어요. whatsnew는 "같은 직렬화기를 두 빈에 두 번 설정"하던 부담을 이유로 들어요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 버전 | 변화 |
> |---|---|---|
> | 2008-03 | **1.0** | SpringSource와 Accenture의 협업으로 첫 정식 버전 |
> | 2014-05 | 3.0 | Framework 4.0 기반, JSR-352(자바 표준 배치 API) 구현 포함 |
> | 2017-12 | 4.0 | Framework 5.0 기반 |
> | 2022-11 | **5.0** (Boot 3.0) | Java 17 · Framework 6. JSR-352 구현 · Map 저장소 제거, `JobBuilderFactory` deprecated(6.0엔 없음), 트랜잭션 매니저 명시, `DefaultBatchConfiguration`. Boot 3.0: `@EnableBatchProcessing`은 자동 구성을 끄는 스위치, Job이 여럿이면 `spring.batch.job.name` 필요 |
> | 2023-11 · 2024-11 | 5.1 · 5.2 | 새 청크 구현(`ChunkOrientedStep`) 실험 도입 · `ResourcelessJobRepository` 도입 |
> | 2025-11 | **6.0** (Boot 4.0) | Framework 7. **메모리 저장소 기본**, `@EnableJdbcJobRepository` 분리, `JobExplorer`·`JobLauncher` 흡수(deprecated), 트랜잭션 매니저 선택 사항, `ChunkOrientedStep` 정식, `CommandLineJobOperator`, `JobOperator#recover`, JFR, 패키지 재편, incrementer면 전달 파라미터 무시, `BATCH_JOB_SEQ` → `BATCH_JOB_INSTANCE_SEQ`. Boot 4.0: 스타터 분리 |
> | 2026 | 6.0.5 (Boot 4.1.1) | 이 장의 기준. Boot 4.1에 MongoDB 저장소 자동 구성 |
>
> **6.0 패키지 이동** (5.x 코드를 옮기면 import가 먼저 깨져요): `o.s.batch.core.Job`·`JobExecution` → `o.s.batch.core.job` · `Step`·`StepExecution` → `o.s.batch.core.step` · `JobParameters`·`JobParametersBuilder` → `o.s.batch.core.job.parameters` · 리스너 → `o.s.batch.core.listener` · infrastructure 전체(`o.s.batch.item.*`, `o.s.batch.repeat.*`) → `o.s.batch.infrastructure.*`.
>
> 파라미터 직렬화 형식이 바뀌어 5.x에서 실패한 인스턴스는 **6.0에서 재시작할 수 없어요**. 업그레이드 전에 성공시키거나 포기(abandon)해야 해요. Boot 3 → 4 전체 흐름은 [[16-08_부트_3에서_4_마이그레이션|16-08]]을 보세요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **배치 = 모아서 한꺼번에, 사람 없이 끝까지.** 기준은 처리량과 "제시간에 끝나기"예요.
> - **Job(매뉴얼) → Step(항목)을** **JobOperator(야간 매니저)가** 돌리고, **JobRepository(마감 일지)가** 기록해요.
> - 일지 덕분에 **재시작 · 중복 방지 · 모니터링**이 돼요(JDBC 일지 = `BATCH_` 테이블 6개).
> - Boot 4: `starter-batch` = 메모리 일지, `starter-batch-jdbc` = DB 일지. Job이 하나면 자동 실행, 파라미터는 `--` 없이 `이름=값,타입`.
> - 🔑 **한 문장 암기**: "**배치는 일지가 생명** — 일지를 어디에 남길지가 첫 설계 결정이다."

🔗 **연결 고리**
- 이 장이 기대는 개념: [[03-09_비동기와_스케줄링|03-09 @Scheduled]], [[08-04_트랜잭션_기초_DB관점|08-04 트랜잭션]], [[05-05_자동_구성의_원리|05-05 자동 구성]], [[05-06_SpringApplication_실행_과정|05-06 ApplicationRunner]]
- 이 장을 기반으로 하는 개념: [[18-02_Job과_Step|18-02 JobInstance · JobParameters]] → [[18-03_Chunk_지향_처리|18-03 청크 처리]] → [[18-05_실패_처리와_재시작|18-05 재시작]] → [[18-08_배치_운영|18-08 운영]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.3의 앱을 `--targetDate=2026-11-04`로 실행했어요. `BATCH_JOB_EXECUTION`과 `BATCH_STEP_EXECUTION`에는 어떤 행이 남을까요? 종료 코드는?

> [!success]- 정답과 해설
> `BATCH_JOB_EXECUTION`은 `[1, 1, FAILED, FAILED]`, `BATCH_STEP_EXECUTION`은 `[1, aggregateStep, FAILED, 0, 0]` **한 줄뿐**, 종료 코드는 **5**예요(실행 확인). 집계 `INSERT`가 `NULL` 제약에 걸렸고 `reportStep`은 시작조차 안 했어요(`SimpleJob#doExecute()`의 `break`).

**문제 2. (버그 찾기)** "실패한 정산을 다시 돌리면 처음부터 해요. 메타데이터 테이블도 비어 있어요." 의존성은 `spring-boot-starter-batch-jdbc`, DB는 PostgreSQL이에요. 문제를 모두 찾으세요.

```java
@SpringBootApplication
@EnableBatchProcessing
public class CafeBatchApplication {
    public static void main(String[] args) {
        SpringApplication.run(CafeBatchApplication.class, args);
    }
}
// 크론: java -jar cafe-batch.jar --targetDate=2026-11-04,java.time.LocalDate
```

> [!success]- 정답과 해설
> 1. **`@EnableBatchProcessing`** — 자동 구성이 물러나고 6.0의 단독 구성은 **메모리 저장소**라 기록이 안 남아요(함정 2). 지워요.
> 2. **`--targetDate`** — Job 파라미터가 아니라 설정 속성이 돼요(함정 1). `--`를 빼요.
> 3. **스키마** — 1을 고쳐도 `initialize-schema=embedded`라 PostgreSQL엔 테이블이 안 생겨요. `schema-postgresql.sql`을 Flyway로 적용해요.
> 4. **종료 코드** — `System.exit(SpringApplication.exit(…))`가 없으면 실패해도 크론이 모를 수 있어요(5.2 ①).

**문제 3. (설계 선택)** ⓐ `@Scheduled`만, ⓑ Spring Batch + 메모리 저장소, ⓒ Spring Batch + JDBC 저장소 중 무엇이 알맞을까요? (A) 1분마다 인기 메뉴 캐시 갱신, 실패하면 다음 주기에 다시. (B) 매일 밤 주문 80만 건 정산, 이어서 해야 하고 두 번 들어가면 안 됨. (C) 새 지점 오픈 때 한 번 메뉴 CSV 5천 줄 적재, 실패하면 처음부터 해도 되지만 청크 · Skip은 쓰고 싶음.

> [!success]- 정답과 해설
> 기준은 데이터 크기가 아니라 **"실패하면 이어서 해야 하는가, 두 번 돌면 안 되는가"예요**. (A) **ⓐ** — 작고 자주 돌며 다음 주기가 곧 복구예요. (B) **ⓒ** — 재시작과 중복 방지에는 **영구 일지**가 필요해요. (C) **ⓑ** — 기능은 쓰되 실행을 넘어서는 기록은 필요 없는, "자기 JVM에서 한 번 실행하는" Job이에요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 배치 처리는 온라인 처리와 무엇이 다르고, Spring Batch는 언제 쓰나요?
> 배치는 데이터를 **모아 두었다가 사람의 개입 없이 한꺼번에** 처리하고, 온라인은 요청마다 즉시 응답합니다. 온라인은 응답 시간이, 배치는 처리량과 정해진 시간 안에 끝나는 것이 기준입니다. Spring Batch는 대용량을 나눠 커밋하고, 멈춘 곳부터 재시작하고, 중복 실행을 막고, 기록을 남겨야 할 때 씁니다. 예: 전날 주문 80만 건 정산.
>
> ↳ **꼬리 질문**: Spring Batch가 스케줄링도 하나요? → 아닙니다. 레퍼런스도 스케줄러와 함께 쓰도록 설계했다고 밝힙니다. 시작 시점은 `@Scheduled` · Quartz · CronJob이 정하고, 배치는 종료 코드로 결과를 알립니다.

> [!question]- Q. Spring Batch의 핵심 구성 요소를 설명해 주세요.
> **Job**은 Step의 순서와 재시작 가능 여부를 정의한 배치 작업 전체이고, **Step**은 Tasklet(한 번 실행)이나 청크(N건씩 읽기 · 가공 · 쓰기 반복)로 된 한 단계입니다. **JobRepository**는 JobInstance · JobExecution · StepExecution 같은 실행 기록을 저장 · 조회하고, **JobOperator**는 Job을 시작 · 중지 · 재시작합니다. JobOperator가 같은 이름 · 파라미터의 인스턴스를 확인해 기록을 만들면, Job이 Step을 차례로 실행하며 상태를 갱신합니다.
>
> ↳ **꼬리 질문**: 메모리 저장소면 무엇을 잃나요? → 재시작 · 중복 방지 · 모니터링이 모두 `BATCH_` 테이블의 기록(인스턴스 · 시도 · 파라미터 · Step별 상태와 건수)에 기대므로, 기록이 프로세스와 함께 사라지면 다음 실행에서 이어 하기와 거절이 안 됩니다. Boot 4의 `spring-boot-starter-batch`가 이 모드입니다.
> ↳ **꼬리 질문**: `JobLauncher`와 `JobExplorer`는요? → Spring Batch 6에서 `JobOperator`가 `JobLauncher`를, `JobRepository`가 `JobExplorer`를 확장하면서 옛 인터페이스는 deprecated됐습니다.

> [!question]- Q. Spring Boot에서 배치 Job은 어떻게 실행되나요?
> `JobLauncherApplicationRunner`가 시작 후 `--`가 없는 명령행 인자를 `이름=값,타입` 형식의 `JobParameters`로 바꾸고 `JobOperator#start()`로 실행합니다. Job 빈이 하나면 자동 실행하고, 여러 개면 `spring.batch.job.name`이 필요합니다. 결과는 `JobExecutionEvent`로 발행되고 `JobExecutionExitCodeGenerator`가 종료 코드로 바꿉니다.
>
> ↳ **꼬리 질문**: `@EnableBatchProcessing`을 붙이면요? → 자동 구성과 스키마 초기화가 물러나고, 6.0에서는 그것만으로 메모리 저장소가 등록돼 메타데이터가 남지 않습니다.
> ↳ **꼬리 질문**: 원하는 때 실행하려면? → `spring.batch.job.enabled=false`로 끄고 트랜잭션 밖에서 `JobOperator#start()`를 부릅니다.

---

## ✅ 셀프 체크

- [ ] 배치 처리와 온라인 처리를 시작 계기 · 처리 단위 · 성능 기준으로 비교해 설명할 수 있다
- [ ] 대용량 · 재시작 · 중복 방지 · 모니터링 요구를 청크 · JobRepository · JobInstance · 메타데이터와 짝지을 수 있다
- [ ] JobOperator → JobRepository → Job → Step의 실행 순서와 각 시점에 남는 기록을 말할 수 있다
- [ ] `BATCH_JOB_INSTANCE`·`BATCH_JOB_EXECUTION`·`BATCH_STEP_EXECUTION` 행을 보고 어떤 실행이 어디서 실패했는지 읽을 수 있다
- [ ] Boot 4.1에서 Tasklet Job을 `이름=값,타입` 파라미터로 실행하고, `starter-batch`와 `starter-batch-jdbc` 중 알맞은 것을 고를 수 있다

## 📚 참고 자료

- [Spring Batch Reference — Introduction](https://docs.spring.io/spring-batch/reference/spring-batch-intro.html) · [Architecture](https://docs.spring.io/spring-batch/reference/spring-batch-architecture.html) · [Domain Language of Batch](https://docs.spring.io/spring-batch/reference/domain.html) · [What's new in 6](https://docs.spring.io/spring-batch/reference/whatsnew.html) · [Infrastructure Configuration](https://docs.spring.io/spring-batch/reference/job/configuring-infrastructure.html) · [Meta-Data Schema](https://docs.spring.io/spring-batch/reference/schema-appendix.html) — 확인 2026-11-05
- [Spring Boot Reference — Spring Batch](https://docs.spring.io/spring-boot/reference/io/spring-batch.html) · [How-to — Batch Applications](https://docs.spring.io/spring-boot/how-to/batch.html) · [Spring Batch 6.0 Migration Guide](https://github.com/spring-projects/spring-batch/wiki/Spring-Batch-6.0-Migration-Guide) · [Boot 4.0 Migration Guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide) · [Boot 4.1 Release Notes](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.1-Release-Notes) — 확인 2026-11-05
- 문서 원본 대조: `spring-batch` v6.0.5 `spring-batch-docs/modules/ROOT/pages/` 의 `spring-batch-intro` · `spring-batch-architecture` · `domain` · `whatsnew` · `schema-appendix` · `job/configuring-infrastructure` (.adoc) · `spring-boot` v4.1.1 `reference/pages/io/spring-batch.adoc`, `how-to/pages/batch.adoc` · 두 프로젝트 위키의 마이그레이션 가이드
- 소스 대조: `spring-batch` v6.0.5 — 8절 📁의 클래스들과 `TaskletStep`, `StepBuilder`, `JobBuilder`, `DefaultBatchConfiguration`, `JdbcDefaultBatchConfiguration`, `EnableBatchProcessing`, `BatchRegistrar`, `BatchStatus`, `DefaultJobParametersConverter`, `schema-h2.sql` / `spring-boot` v4.1.1 — 8절 📁의 클래스들과 `BatchJdbcProperties`, `EmbeddedDatabaseConnection`
- 릴리스 날짜: Maven Central `spring-batch-core` 디렉터리 목록(1.0.0.FINAL 2008-03-28 ~ 6.0.5 2026-08-20)과 3.0.0 · 4.0.0 POM의 의존성
- 실행 확인: `MiniBatch.java`(JDK 21) / Boot 4.1.1 · Batch 6.0.5 · H2 2.4.240 — `HelloBatchApplication`, `DailySettlementJobConfig` + `BatchMetadataPrinter`(정상 · `--targetDate` · Job 두 개 · `@EnableBatchProcessing` · `RunIdIncrementer`), `SettlementLauncher` 테스트(재실행 · `@Transactional` 안 호출) — 확인 2026-11-05

---

⬅️ 이전: [[17-09_신뢰성_패턴_아웃박스|17-09 신뢰성 패턴]] · 🗺 [[18-00_Spring_Batch_개요|파트 지도]] · ➡️ 다음: [[18-02_Job과_Step|18-02 Job · Step · JobParameters · 실행 컨텍스트]]
