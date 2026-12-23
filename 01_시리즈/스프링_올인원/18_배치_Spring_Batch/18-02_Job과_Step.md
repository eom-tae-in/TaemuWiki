---
id: "18-02"
title: "Job · Step · JobParameters · 실행 컨텍스트"
part: "18 Spring Batch와 스케줄링"
track: "메시징·배치"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Batch 6.1 · Spring Boot 4.2 (예제는 Boot 4.2.1 · Batch 6.1.1 · H2에서 실행 확인)"
tags: [spring, spring/batch]
---

# 18-02. Job · Step · JobParameters · 실행 컨텍스트

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 같은 Job을 두 번 실행하면 무슨 일이 생길까?
>
> 이 장을 마치면,
> - JobInstance와 JobExecution의 차이를 정산 예로 설명할 수 있어요
> - 파라미터 하나가 "같은 일"인지 "새 일"인지를 어떻게 가르는지 알 수 있어요
> - 재시작했을 때 **어느 Step부터** 다시 도는지 예측할 수 있어요
> - `ExecutionContext`에 무엇을, **언제** 적어야 안전한지 알 수 있어요
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[18-01_배치_처리와_Spring_Batch|18-01 Spring Batch 구조]] · 📌 기준 Spring Batch 6.1 (확인 2026-12-23)

> **한 줄 요약**: Job의 이름과 **식별 파라미터**가 같으면 "같은 일"이에요. 같은 일은 성공하면 다시 못 하고, 실패하면 **끝난 Step은 건너뛰고** 이어서 해요.

🗺 **지금 어디쯤?** `메시징·배치` › `18 Spring Batch와 스케줄링` › **Job과 Step** — [[18-01_배치_처리와_Spring_Batch|18-01]]에서 일지(메타데이터)가 있다는 걸 봤어요. 이번엔 스프링이 그 일지를 보고 무엇을 결정하는지 하나씩 실행해 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 | 정산으로 치면 |
|---|---|---|
| **Job** | 할 일의 설계도 | "일일 정산" |
| **JobInstance** | 설계도 + 날짜. 실제로 끝내야 할 일 하나 | "11월 4일 자 정산" |
| **JobExecution** | 그 일을 해 본 **시도** 한 번 | "4일 자 정산의 두 번째 시도" |
| **StepExecution** | 시도 안의 단계 하나 | "두 번째 시도의 송금 단계" |
| **JobParameters** | 실행할 때 주는 값 | `date=2026-11-04` |
| **ExecutionContext** | 다음 시도가 이어받을 **메모장** | "3번째 은행까지 보냄" |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

새벽 정산이 중간에 멈췄어요. 담당자는 스크립트를 다시 돌리려다 손을 멈춰요.

- 집계는 이미 됐을까? 다시 하면 **두 배로** 잡히나?
- 송금은 어디까지 나갔지?
- 혹시 옆자리 동료가 **이미 다시 돌린 건** 아닐까?

답이 어디에도 적혀 있지 않으면 사람이 DB를 뒤져 추측해야 해요.

**해결 아이디어**: "어떤 일을, 몇 번째 시도에서, 어디까지" 했는지 기계가 적어 두고, 실행하기 전에 **기계가 먼저 읽게** 하자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 벽에 걸린 **마감 점검표**예요. "11월 4일 마감"이라는 종이 한 장이 JobInstance예요. 종이에는 `바닥 청소 ✔`, `정산 ✘(은행 점검)` 같은 줄이 있어요. 다음 사람은 새 종이를 꺼내지 않고 **같은 종이를** 보고 정산부터 이어서 해요. 모두 ✔인 종이는 다시 하지 않아요.
>
> **비유와 실제가 다른 점**: 사람은 "11월 4일"과 "11/4"를 같은 날로 알아보지만, Batch는 **글자와 타입까지** 같아야 같은 종이로 봐요. 이 차이가 7장의 함정이에요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 여섯 번 실행해 보기

Step 셋(`collect` → `pay` → `report`)인 정산 Job을 차례로 실행했어요. 저장소는 JDBC예요.

| # | 파라미터 | 결과 |
|---|---|---|
| ① | `date=11-04` | 인스턴스 1, 실행 1, **COMPLETED** |
| ② | `date=11-04` 다시 | ❌ `JobInstanceAlreadyCompleteException` |
| ③ | `date=11-04`, `who=태무`(**비식별**) | ❌ 똑같이 거절 |
| ④ | `date=11-05`, 송금에서 실패 | 인스턴스 **2**, 실행 2, FAILED |
| ⑤ | `date=11-05` 다시 | 인스턴스 **2**, 실행 **3**, COMPLETED |
| ⑥ | `date=11-04`인데 **문자열** 타입 | 인스턴스 **3**, COMPLETED 😱 |

일지에는 이렇게 남았어요.

```text
실행 1 · 인스턴스 1   collect ✔   pay ✔   report ✔
실행 2 · 인스턴스 2   collect ✔   pay ✘
실행 3 · 인스턴스 2               pay ✔   report ✔        ← collect는 건너뜀
실행 4 · 인스턴스 3   collect ✔   pay ✔   report ✔        ← 4일 자를 또 정산함
```

### 4.2 실행 버튼을 누르면 확인하는 것

```mermaid
flowchart TB
    S["start(job, 파라미터)"] --> K{"이름 + 식별 파라미터가<br/>같은 인스턴스가 있나?"}
    K -->|"없다"| N["새 인스턴스 · 첫 실행"]
    K -->|"있다"| R{"마지막 실행의 상태는?"}
    R -->|"돌고 있음"| X1["❌ AlreadyRunning"]
    R -->|"COMPLETED · ABANDONED"| X2["❌ AlreadyComplete"]
    R -->|"UNKNOWN"| X3["❌ JobRestart<br/>사람이 봐야 함"]
    R -->|"FAILED · STOPPED"| G["같은 인스턴스의 새 실행<br/>끝난 Step은 건너뜀"]
```

"돌고 있음"도 확인했어요. 같은 파라미터로 0.5초 간격으로 두 번 실행하니 둘째가 `JobExecutionAlreadyRunningException`으로 거절됐어요.

### 4.3 두 개의 메모장

`ExecutionContext`는 두 군데에 있어요.

| | Job의 것 | Step의 것 |
|---|---|---|
| 누가 보나 | 모든 Step | **그 Step만** |
| 저장 시점 | Step이 끝날 때 | 청크나 Tasklet이 커밋될 때마다 |
| 쓰임 | 앞 단계의 결과를 뒤로 넘기기 | "몇 번째까지 했나" 이어 하기 |

실험에서 `collect`가 자기 메모장에 적은 `memo`는 `pay`에서 `null`이었고, Job 메모장에 적은 `total`은 잘 보였어요. 재시작한 `pay`는 자기 메모장의 `done`을 **이어받았어요.**

---

## 5. 🟡 코드로 보기

### 5.1 메모장 쓰기 (실행 확인)

```java
@Bean
Step collect(JobRepository repository, PlatformTransactionManager tx) {
    return new StepBuilder("collect", repository)
            .tasklet((contribution, chunk) -> {
                ExecutionContext job = contribution.getStepExecution().getJobExecution().getExecutionContext();
                job.putLong("total", sales.sumOf(date));                 // 뒤 Step에 넘길 값
                return RepeatStatus.FINISHED;
            }, tx)
            .build();
}

@Bean
Step pay(JobRepository repository, PlatformTransactionManager tx) {
    return new StepBuilder("pay", repository)
            .tasklet((contribution, chunk) -> {
                ExecutionContext mine = contribution.getStepExecution().getExecutionContext();
                int next = mine.getInt("done", 0);
                if (next == banks.size()) return RepeatStatus.FINISHED;

                transfer(banks.get(next));
                mine.putInt("done", next + 1);                           // 일을 끝낸 "뒤에" 적기
                return RepeatStatus.CONTINUABLE;                         // 한 번 더 불러 줘 (여기서 커밋)
            }, tx)
            .build();
}
```

`CONTINUABLE`을 돌려주면 커밋하고 다시 불러요. 한 은행씩 나눠 커밋하니 세 번째에서 실패해도 앞의 둘은 남아요.

### 5.2 파라미터 만들기 (실행 확인)

```java
JobParameters params = new JobParametersBuilder()
        .addLocalDate("date", LocalDate.of(2026, 11, 4))     // 식별: 이 일이 무엇인지
        .addString("who", "태무", false)                      // 비식별: 참고로 남길 것
        .toJobParameters();
jobOperator.start(settleJob, params);
```

- "**이 값이 다르면 다른 일인가?**"에 예라고 답하면 식별이에요
- 커맨드라인에서는 `date=2026-11-04,java.time.LocalDate,true` 순서(값, 타입, 식별 여부)로 적어요

파라미터가 빠진 채 도는 걸 막으려면 검사기를 달아요.

```java
new JobBuilder("settle", repository)
        .validator(new DefaultJobParametersValidator(new String[] {"date"}, new String[] {"who"}))
```

`date`가 없으면 `InvalidJobParametersException`으로 시작도 하지 않았어요. 반대로 **모르는 이름**(`dat`처럼 오타)은 경고 로그만 남기고 통과했어요. 필수 값은 꼭 첫 번째 배열에 넣어요.

### 5.3 재시작 규칙 바꾸기 (실행 확인)

| 설정 | 뜻 | 실험 결과 |
|---|---|---|
| `allowStartIfComplete(true)` | 성공한 Step도 재시작 때 **다시** | `check`만 매번 실행됨 |
| `startLimit(2)` | 이 Step은 두 번까지만 | 세 번째엔 실행하지 않고 FAILED |
| `job.preventRestart()` | 실패해도 재시작 금지 | `JobRestartException: … not restartable` |

`allowStartIfComplete`는 "작업 폴더 비우기", "입력 파일 확인"처럼 매번 필요한 준비 단계에 붙여요.

### 5.4 같은 일을 날마다 새로 (실행 확인)

파라미터로 구별할 것이 없는 Job이라면 번호를 붙여요.

```java
Job job = new JobBuilder("cleanup", repository)
        .incrementer(new RunIdIncrementer())
        .start(cleanStep).build();
jobOperator.startNextInstance(job);        // run.id=1
jobOperator.startNextInstance(job);        // run.id=2
```

편하지만 매번 **새 인스턴스**라 실패한 것을 이어서 할 수 없어요. 날짜처럼 뜻이 있는 파라미터가 있으면 그걸 써요.

### 5.5 일지 들여다보기 (실행 확인)

```java
JobInstance last = jobRepository.getLastJobInstance("settle");
BatchStatus status = jobRepository.getLastJobExecution(last).getStatus();
```

Batch 6에서는 `JobRepository`가 조회(`JobExplorer`)를, `JobOperator`가 실행(`JobLauncher`)을 **겸해요.** 소스에도 `interface JobRepository extends JobExplorer`, `interface JobOperator extends JobLauncher`로 되어 있어요. 새 코드는 이 둘만 주입받아요.

> [!example] 🧪 직접 해보기
> 1. 5.1의 `mine.putInt`를 `transfer` 앞으로 옮기고, 송금에서 예외를 던진 뒤 재시작해 보세요
> 2. `BATCH_STEP_EXECUTION`에서 `START_COUNT`가 아닌 **행의 수**로 시도 횟수를 세어 보세요
> 3. 비식별 파라미터만 바꿔 실패한 Job을 재시작해 보세요

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "실패한 Job을 다시 돌리면 처음부터 한다"
> ✅ 성공한 Step은 건너뛰고 실패한 Step부터예요. 단, **같은 식별 파라미터**로 실행하고 일지가 DB에 남아 있을 때만요.

> [!failure] ❌ 오해 2: "파라미터에 현재 시각을 넣으면 여러 번 돌릴 수 있어서 좋다"
> ✅ 매번 새 일이 돼요. 중복 방지도 재시작도 **함께 꺼져요.** 돌아가기는 하지만 Spring Batch를 쓰는 이유가 사라져요.

> [!failure] ❌ 오해 3: "Boot의 배치 스타터만 넣으면 일지가 남는다"
> ✅ `spring-boot-starter-batch`는 **메모리 저장소**예요. 실패한 Job을 두 번 돌려 보니 성공했던 첫 Step도 다시 실행됐어요. 일지가 필요하면 `spring-boot-starter-batch-jdbc`예요([[18-01_배치_처리와_Spring_Batch|18-01]]).

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 날짜는 같은데 두 번 정산됐다
> **증상**: 스케줄러가 새벽에 정산했는데, 낮에 관리 화면에서 같은 날짜로 실행했더니 **거절되지 않고** 또 정산됐어요.
> **원인**: 스케줄러는 `LocalDate`로, 화면은 `String`으로 날짜를 넘겼어요. 인스턴스를 가르는 열쇠는 이름, 값, **타입**까지 이어 붙인 글자의 해시예요(8장). 4.1의 ⑥이 이 상황이에요.
> **해결**: 파라미터를 만드는 메서드를 **한 곳에** 두고 모두 그걸 쓰게 해요. 커맨드라인에도 타입을 꼭 적어요. 타입을 생략하면 문자열이에요. 그리고 최후의 방어로 정산 표에 날짜 유니크 키를 둬요.

> [!warning] ⚠️ 함정 2: 실패한 일이 "했음"으로 적힌다
> **증상**: 재시작했더니 실패했던 세 번째 은행을 **건너뛰고** 끝났어요.
> **원인**: 메모장에 먼저 적고 일을 했어요. Tasklet에서 예외가 나면 DB 작업은 롤백되지만, **메모장에 적은 값은 되돌려지지 않고 그대로 저장돼요.** 실험에서도 `done`을 3으로 적은 직후 예외를 던졌더니, 재시작한 Step이 `done=3`을 읽었어요.
> **해결**: 일을 마친 **뒤에** 적어요(5.1). 청크 방식의 리더는 이 문제를 알아서 처리해 줘요([[18-03_Chunk_지향_처리|18-03]]).

> [!warning] ⚠️ 함정 3: 서버가 죽은 뒤로 "이미 돌고 있다"고 거절한다
> **증상**: 배포하다 배치가 강제로 꺼졌어요. 다시 실행하면 `JobExecutionAlreadyRunningException`이에요.
> **원인**: 끝났다고 적을 틈이 없어 일지에 `STARTED`로 남아 있어요. Batch는 정말 도는 건지 죽은 건지 구별하지 못해요.
> **해결**: 정말 죽었는지 확인한 뒤 `jobOperator.recover(…)`로 상태를 정리하고 재시작해요. 6.0에 생긴 기능이에요([[18-05_실패_처리와_재시작|18-05]]).

> [!warning] ⚠️ 함정 4: 메모장에 목록을 통째로 넣는다
> **증상**: Step마다 커밋이 느리고, 가끔 직렬화 오류가 나요.
> **원인**: `ExecutionContext`는 커밋할 때마다 DB에 저장돼요. 주문 10만 건을 넣으면 매번 10만 건을 써요.
> **해결**: **번호나 경로 같은 작은 값**만 넣어요. 큰 중간 결과는 표나 파일에 두고 그 이름만 적어요.

**베스트 프랙티스**

- 식별 파라미터는 "업무의 이름표"만. 보통 날짜 하나예요
- 일지를 사람이 읽을 일이 많으면 메모장을 JSON으로 저장해요(8장)
- 운영 환경의 메타데이터 표는 `initialize-schema`에 맡기지 말고 마이그레이션 도구로 만들어요([[08-14_DB_마이그레이션|08-14]])

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 인스턴스를 가르는 열쇠 (펼치기)
> ```java
> // DefaultJobKeyGenerator
> List<String> keys = parameters.stream().map(JobParameter::name).sorted().toList();
> for (String key : keys) {
>     JobParameter<?> jobParameter = source.getParameter(key);
>     if (jobParameter != null && jobParameter.identifying()) {
>         stringBuffer.append(jobParameter);          // toString()을 이어 붙임
>     }
> }
> return DigestUtils.md5DigestAsHex(stringBuffer.toString().getBytes(StandardCharsets.UTF_8));
> ```
>
> `JobParameter`의 `toString()`은 `name='date', value=2026-11-04, type=class java.time.LocalDate, identifying=true`예요. 타입 이름이 들어가니 문자열 날짜와 `LocalDate` 날짜는 다른 해시가 돼요. 순서는 정렬하니 상관없어요.

> [!info]- 🔬 소스 코드로 확인 2 — 거절하는 순서 (펼치기)
> `TaskExecutorJobLauncher.createJobExecution()`이 4.2의 그림 그대로예요.
>
> ```java
> JobInstance jobInstance = jobRepository.getJobInstance(job.getName(), jobParameters);
> if (jobInstance == null) {                                     // 처음
>     job.getJobParametersValidator().validate(jobParameters);
>     return jobRepository.createJobExecution(job.getName(), jobParameters);
> }
> JobExecution last = jobRepository.getLastJobExecution(jobInstance);
> if (last.isRunning()) throw new JobExecutionAlreadyRunningException(…);
> if (status == BatchStatus.UNKNOWN) throw new JobRestartException(…);
> if (status == COMPLETED || status == ABANDONED) throw new JobInstanceAlreadyCompleteException(…);
> if (!job.isRestartable()) throw new JobRestartException(…);
> …
> return jobRepository.createJobExecution(jobInstance, jobParameters, last.getExecutionContext());  // 메모장 이어받기
> ```
>
> 6.1부터는 **마지막 실행만** 읽어요. 예전에는 지난 실행을 모두 읽어서, 여러 번 재시작한 Job일수록 시작이 느렸어요. 릴리스 노트는 12번째 재시작에 SQL이 130번 나가던 예를 들어요.

> [!info]- 🔬 소스 코드로 확인 3 — 메모장은 왜 롤백되지 않나 (펼치기)
> `TaskletStep`은 커밋에 실패했을 때 옛 메모장으로 되돌리는 코드가 있어요. 그런데 조건이 붙어 있어요.
>
> ```java
> public void afterCompletion(int status) {
>     if (status != TransactionSynchronization.STATUS_COMMITTED) {
>         if (stepExecutionUpdated) {                 // Tasklet이 끝나고 저장까지 한 뒤의 커밋 실패일 때만
>             copy(oldVersion, stepExecution);
>             …
> ```
>
> Tasklet **안에서** 예외가 나면 `stepExecutionUpdated`가 `false`라 되돌리지 않아요. 자바 객체를 바꾼 것은 DB 롤백과 상관이 없으니까요.

> [!info]- 🔬 실행으로 확인 4 — 메모장의 실제 모습 (펼치기)
> 기본값은 자바 직렬화를 Base64로 적은 글자예요. `rO0ABXNyABFqYXZh…`처럼 사람이 읽을 수 없어요. `ExecutionContextSerializer` 빈을 하나 등록하면 Boot가 그걸로 바꿔 줘요.
>
> ```java
> @Bean
> ExecutionContextSerializer executionContextSerializer() {
>     return new JacksonExecutionContextStringSerializer();
> }
> ```
>
> ```text
> {"batch.version":"6.1.1","done":3,"batch.taskletType":"…","batch.stepType":"…TaskletStep"}
> ```
>
> 이미 저장된 옛 형식은 읽지 못하니, 재시작할 실패가 **남아 있지 않을 때** 바꿔요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 달라진 점 | 왜 |
> |---|---|---|
> | **5.0** | 파라미터에 아무 타입이나, 식별 여부를 함께 | 예전엔 네 가지 타입만 가능 |
> | **6.0** | `JobRepository`가 조회를, `JobOperator`가 실행을 겸함 | 빈 넷이 둘로 |
> | **6.0** | `@EnableBatchProcessing`에서 JDBC 설정이 `@EnableJdbcJobRepository`로 분리 | 저장소를 고를 수 있게 |
> | **6.0** | `JobOperator#recover` | 죽은 실행 정리 |
> | **6.1** | 재시작 때 마지막 실행만 읽음, JDBC DAO가 `JdbcClient` 사용 | 시작 속도 |

> [!quote] 📜 설계 이야기
> "인스턴스와 실행을 왜 나눴을까?" 메인프레임 시절의 운영자는 "**4일 자 정산**은 끝났나?"를 물었지 "프로그램이 몇 번 돌았나"를 묻지 않았어요. 업무의 완료와 프로그램의 실행은 다른 질문이라, 표도 둘이 됐어요.
>
> 이 구분은 배치 밖에서도 쓸모가 있어요. 결제의 멱등 키([[19-08_API_신뢰성_설계|19-08]])도 "요청 한 번"과 "결제 한 건"을 나누는 같은 생각이에요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 이름 + 식별 파라미터 = 인스턴스. 값뿐 아니라 **타입도** 같아야 해요.
> - 성공한 인스턴스는 다시 못 하고, 실패한 인스턴스는 이어서 해요.
> - 성공한 Step은 건너뛰어요. `allowStartIfComplete`면 매번 해요.
> - Job 메모장은 넘기기용, Step 메모장은 이어 하기용이에요.
> - 메모장은 일을 끝낸 뒤에, 작은 값만 적어요.
> - 🔑 **한 문장 암기**: "**인스턴스는 '무엇을', 실행은 '몇 번째로'.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[18-01_배치_처리와_Spring_Batch|18-01 Spring Batch 구조]]
- 이 장과 이어지는 개념: [[18-03_Chunk_지향_처리|18-03 청크 처리]], [[18-05_실패_처리와_재시작|18-05 실패 처리와 재시작]], [[18-06_흐름_제어와_스코프|18-06 흐름 제어와 스코프]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** `date=11-04`(식별)와 `chunk=100`(식별)으로 실행해 실패했어요. 청크를 줄이려고 `chunk=50`으로 바꿔 다시 실행하면 어떻게 될까요?

> [!success]- 정답과 해설
> **새 인스턴스**라서 처음부터 다시 해요. 이미 집계한 것을 또 집계하죠. `chunk`는 "무슨 일인지"가 아니라 "어떻게 할지"예요. 비식별로 바꿔야 해요.

**문제 2. (설계)** 고객이 올린 파일을 처리하는 Job이에요. 같은 파일 이름으로 내용만 고쳐 다시 올리는 일이 있어요. 식별 파라미터를 무엇으로 할까요?

> [!success]- 정답과 해설
> 파일 이름만으로는 고친 파일이 "이미 했다"고 거절돼요. **파일 이름과 내용의 해시**(또는 업로드 번호)를 식별로 해요. 내용이 같으면 막히고, 고치면 새 일이 돼요.

**문제 3. (디버깅)** Step 셋 중 둘째가 실패해 재시작했어요. 셋째 Step이 첫째 Step에서 만든 값을 읽는데 `null`이에요. 처음 실행할 때 정상인 날에는 문제가 없었어요. 첫째 Step은 값을 **자바 필드**에 저장하고 있어요. 왜일까요?

> [!success]- 정답과 해설
> 재시작하면 첫째 Step은 **건너뛰어요.** 필드에 값을 넣는 코드가 실행되지 않으니 새 프로세스에서는 `null`이에요. Job의 `ExecutionContext`에 적으면 재시작 때 이어받아요.

---

## 12. 🎤 면접 질문

> [!question]- Q. JobInstance와 JobExecution의 차이는 무엇인가요?
> JobInstance는 Job 이름과 식별 파라미터로 정해지는 논리적인 실행 단위이고, JobExecution은 그 인스턴스를 실제로 실행한 한 번의 시도입니다. 실패한 인스턴스를 재시작하면 같은 인스턴스에 새로운 실행이 추가됩니다.

> [!question]- Q. 같은 파라미터로 Job을 두 번 실행하면 어떻게 되나요?
> 이전 실행이 성공했다면 JobInstanceAlreadyCompleteException으로 거절되고, 실행 중이라면 JobExecutionAlreadyRunningException이 발생합니다. 실패했다면 같은 인스턴스를 재시작해 완료된 Step은 건너뛰고 이어서 처리합니다.
> ↳ **꼬리 질문**: 비식별 파라미터만 다르면요? → 인스턴스를 구분하는 데 쓰이지 않으므로 결과가 같습니다.

> [!question]- Q. ExecutionContext는 무엇이고 어떻게 사용하나요?
> 재시작에 필요한 상태를 저장하는 키-값 저장소입니다. Step 범위는 처리 위치를 저장해 이어서 처리하는 데, Job 범위는 Step 사이에 값을 전달하는 데 사용합니다. 커밋마다 저장되므로 작은 값만 넣어야 합니다.

---

## ✅ 셀프 체크

- [ ] 실행 여섯 번의 결과를 표를 보지 않고 맞힐 수 있다
- [ ] 내 Job의 파라미터를 식별과 비식별로 나눌 수 있다
- [ ] 메모장에 적는 시점이 왜 중요한지 설명할 수 있다
- [ ] 거절 예외 세 가지를 구별할 수 있다

## 📚 참고 자료

- [Spring Batch: The Domain Language of Batch](https://docs.spring.io/spring-batch/reference/domain.html) · [Configuring and Running a Job](https://docs.spring.io/spring-batch/reference/job.html) · [What's New in 6.1](https://docs.spring.io/spring-batch/reference/whatsnew.html)
- 소스 대조: `spring-batch-core` 6.1.1 — `DefaultJobKeyGenerator`, `JobParameter`, `TaskExecutorJobLauncher`, `TaskletStep`, `DefaultJobParametersValidator` · `spring-boot-batch-jdbc` 4.2.1 — `BatchJdbcAutoConfiguration`
- 실행 확인(H2): `b2`(여섯 번의 실행, 메모장, 조회, `RunIdIncrementer`), `b3`(동시에 두 번, 시작 한도, 재시작 금지, 검사기, 메모리 저장소, JSON 메모장)
- `recover`와 강제 종료는 [[18-05_실패_처리와_재시작|18-05]]에서 다뤄요. 커맨드라인의 타입 표기는 18-01에서 실행한 것을 옮겼어요

---

⬅️ 이전: [[18-01_배치_처리와_Spring_Batch|18-01 배치 처리란]] · 🗺 [[18-00_Spring_Batch_개요|파트 지도]] · ➡️ 다음: [[18-03_Chunk_지향_처리|18-03 Chunk 지향 처리]]
