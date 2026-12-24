---
id: "18-03"
title: "Chunk 지향 처리: Reader · Processor · Writer"
part: "18 Spring Batch와 스케줄링"
track: "메시징·배치"
type: chapter
level: 실무
status: 완료
animation: 완료
star: true
verified: 2026-12-23
versions: "Spring Batch 6.1 · Spring Boot 4.2 (예제는 Batch 6.1.1 · H2 · PostgreSQL 16에서 실행 확인)"
tags: [spring, spring/batch]
---

# 18-03. Chunk 지향 처리: Reader · Processor · Writer ⭐ 🎬

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 수백만 건을 메모리에 다 올리지 않고 처리하는 방법은?
>
> 이 장을 마치면,
> - 청크가 도는 순서를 말로 설명하고, 어디서 커밋되는지 짚을 수 있어요
> - 중간에 실패했을 때 **몇 건이 남고 몇 건이 되돌아가는지** 계산할 수 있어요
> - 청크 크기를 감이 아니라 측정으로 고를 수 있어요
> - `.transactionManager(…)` 한 줄을 빠뜨리면 무슨 일이 생기는지 알 수 있어요
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[18-02_Job과_Step|18-02 Job과 Step]], [[08-06_Transactional_동작_원리|08-06 트랜잭션]] · 📌 기준 Spring Batch 6.1 (확인 2026-12-23)

> **한 줄 요약**: 하나씩 읽어 N개를 모으고, 하나씩 가공해서, **N개를 한 번에 쓰고 커밋**해요. 메모리에는 늘 N개만 있고, 실패하면 그 N개만 되돌아가요.

🗺 **지금 어디쯤?** `메시징·배치` › `18 Spring Batch와 스케줄링` › **청크 처리** — [[18-02_Job과_Step|18-02]]의 Tasklet은 Step 안을 우리가 통째로 짰어요. 이번엔 반복, 커밋, 이어 하기를 Batch에 맡기는 방식이에요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 | 정산으로 치면 |
|---|---|---|
| **Tasklet** | 한 번 부르면 할 일을 다 하는 Step | "임시 폴더 비우기" |
| **Chunk (청크)** | 한 번에 묶어서 처리하는 덩어리 | 매출 1,000건 |
| **ItemReader** | **한 건씩** 읽어 오는 부품. 끝나면 `null` | 매출 표를 한 줄씩 읽는 사람 |
| **ItemProcessor** | 한 건을 바꾸거나 거르는 부품 | 수수료를 떼는 사람 |
| **ItemWriter** | **한 묶음을** 쓰는 부품 | 정산 표에 묶음으로 적는 사람 |
| **커밋 간격** | 몇 건마다 커밋하나. 청크 크기와 같은 말 | 1,000건마다 저장 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

처음에는 누구나 이렇게 짜요.

```java
@Transactional
void settle() {
    List<Sale> all = saleRepository.findAll();          // 200만 건
    for (Sale sale : all) payRepository.save(calculate(sale));
}
```

- **메모리**: 200만 건을 다 올려요. 필드 둘짜리 작은 객체인데도 재 보니 **112MB**가 살아 있었어요. 진짜 엔티티라면 몇 배예요
- **트랜잭션**: 199만 번째에서 실패하면 **전부** 되돌아가요
- **재시작**: 처음부터 다시예요

"1,000건씩 끊자"고 마음먹으면 이번엔 반복문, 커밋, 위치 기록, 예외 처리를 매번 손으로 짜야 해요. 업무 코드보다 뼈대가 더 길어져요.

**해결 아이디어**: 뼈대는 Batch가 갖고, 우리는 **읽기·가공·쓰기** 세 조각만 채우자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 설거지예요. 컵이 300개 있을 때 하나 씻어 선반에 두고 오면 300번을 왕복해요. 300개를 다 씻고 한 번에 나르려면 쌓을 곳이 없고, 넘어지면 전부 깨져요. 그래서 **쟁반**을 써요. 하나씩 집어 닦아 쟁반에 20개를 채우고, 한 번에 선반으로 옮겨요. 넘어져도 쟁반 하나만 다시 해요.
>
> **비유와 실제가 다른 점**: 깨진 컵은 못 돌리지만, 청크는 롤백으로 **깨끗이 없던 일**이 돼요. 단, DB에 한 일만요. 가공하면서 보낸 메일은 깨진 컵처럼 되돌릴 수 없어요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 그림으로 보기

![[18-03-chunk.svg]]

1. **Reader**가 하나씩 읽어 바구니를 채워요
2. 다 차면 **Processor**가 하나씩 가공해요
3. **Writer**가 묶음을 한 번에 쓰고 커밋해요. 이때 **읽은 위치도 같은 트랜잭션에** 적어요
4. 바구니를 비우고 반복해요
5. 실패하면 **그 청크만** 롤백돼요. 앞서 커밋한 청크는 남아요
6. 다시 실행하면 일지에 적힌 다음 건부터 이어서 해요

### 4.2 실제로 찍어 본 순서

8건을 청크 3으로 돌리고, 5번은 프로세서가 `null`을 돌려주게 했어요.

```text
read 1 · read 2 · read 3 · process 1 · process 2 · process 3 · write [1, 2, 3]   ── 커밋
read 4 · read 5 · read 6 · process 4 · process 5 → null      · process 6 · write [4, 6]   ── 커밋
read 7 · read 8 · read null · process 7 · process 8           · write [7, 8]      ── 커밋
읽음 8 · 거름 1 · 씀 7 · 커밋 3 · 롤백 0
```

알아 둘 점이 셋이에요.

- 한 건씩 읽고-가공하고-쓰는 게 아니라 **다 읽고, 다 가공하고, 한 번에** 써요
- 프로세서가 `null`을 주면 **거르기**예요. 오류가 아니라 `filterCount`로 세요
- 청크 크기는 **읽은 수** 기준이에요. 거르면 Writer가 받는 묶음은 더 작아요

### 4.3 실패하면 몇 건이 남나

10건을 청크 3으로 쓰다가 **8번에서 DB 오류**가 났어요.

| | 읽음 | 씀 | 커밋 | 롤백 | 표에 남은 것 | 일지의 위치 |
|---|---|---|---|---|---|---|
| 첫 실행 | 9 | 6 | 2 | 1 | 1~6번 | `read.count=6` |
| 재시작 | 4 | 4 | 2 | 0 | 1~10번 | `read.count=11` |

7번은 멀쩡했지만 8번과 같은 청크라 함께 되돌아갔어요. 재시작은 7번부터 읽었고 **빠진 것도 두 번 들어간 것도 없어요.** 데이터와 위치를 **같은 트랜잭션에** 적은 덕분이에요.

### 4.4 Tasklet과 Chunk, 언제 무엇을

| | Tasklet | Chunk |
|---|---|---|
| 어울리는 일 | 파일 옮기기, SQL 한 방, 외부 명령 | 많은 건을 읽어 바꿔 쓰기 |
| 반복과 커밋 | 직접 | 알아서 |
| 이어 하기 | 직접 메모장에 | 리더가 알아서 |
| 건수 집계 | 직접 | 읽음·거름·씀이 자동 |

`insert into … select …` 한 줄로 되는 집계라면 **Tasklet이 더 빨라요.** DB 안에서 끝날 일을 자바로 꺼내 오지 마세요.

---

## 5. 🟡 코드로 보기

### 5.1 기본형 (실행 확인)

```java
@Bean
Step settleStep(JobRepository repository, PlatformTransactionManager tx,
                ItemReader<Sale> reader, ItemWriter<Pay> writer) {
    return new StepBuilder("settle", repository)
            .<Sale, Pay>chunk(1000)                              // ① 읽는 타입, 쓰는 타입, 크기
            .transactionManager(tx)                              // ② 빠뜨리면 안 돼요 (함정 1)
            .reader(reader)
            .processor(sale -> new Pay(sale.id(), sale.amount() * 97 / 100))   // ③ 3% 떼기
            .writer(writer)
            .build();
}

@Bean
JdbcCursorItemReader<Sale> saleReader(DataSource dataSource) {
    return new JdbcCursorItemReaderBuilder<Sale>()
            .name("saleReader")                                  // ④ 메모장에 적을 때 쓰는 이름
            .dataSource(dataSource)
            .fetchSize(1000)
            .sql("select id, amount from sale order by id")      // ⑤ 순서를 꼭 고정
            .rowMapper((rs, i) -> new Sale(rs.getLong("id"), rs.getInt("amount")))
            .build();
}

@Bean
JdbcBatchItemWriter<Pay> payWriter(DataSource dataSource) {
    return new JdbcBatchItemWriterBuilder<Pay>()
            .dataSource(dataSource)
            .sql("insert into pay (id, amount) values (:id, :amount)")
            .beanMapped()
            .build();
}
```

- ④⑤가 이어 하기의 전제예요. "여섯 건 읽었다"는 기록은 **다시 읽어도 순서가 같을 때만** 뜻이 있어요
- 리더와 라이터의 종류는 [[18-04_Reader와_Writer_실전|18-04]]에서 골라요

> [!note] 📌 5.x 코드에서 온다면
> `chunk(1000, transactionManager)`는 6.0부터 deprecated이고 7.0에서 제거돼요. 크기만 주는 `chunk(1000)`이 새 구현인 `ChunkOrientedStep`을 만들어요.

### 5.2 프로세서로 거르고 잇기 (실행 확인: 거르기)

```java
ItemProcessor<Sale, Sale> onlyPaid = sale -> sale.canceled() ? null : sale;    // 취소 건은 거르기
```

여러 단계라면 `CompositeItemProcessor`로 이어요. 단, 업무 규칙이 복잡하면 프로세서를 쪼개기보다 **평범한 서비스 클래스 하나를** 불러 쓰는 쪽이 테스트하기 쉬워요.

### 5.3 청크 크기 재 보기 (실행 확인)

PostgreSQL에서 10만 건을 읽어 쓰는 시간이에요. 오른쪽 열은 JDBC 주소에 `reWriteBatchedInserts=true`를 붙였어요([[08-02_JdbcTemplate과_JdbcClient|08-02]]).

| 청크 크기 | 커밋 수 | 기본 | 묶음 삽입 켬 |
|---|---|---|---|
| 10 | 10,000 | 12,729ms | 12,130ms |
| 100 | 1,000 | 1,439ms | 961ms |
| **1,000** | 100 | **799ms** | **400ms** |
| 10,000 | 10 | 737ms | 249ms |
| 50,000 | 2 | 659ms | 215ms |

- 10에서 1,000으로 키우면 **16배** 빨라져요. 커밋마다 일지도 두 번씩 갱신하니 작은 청크는 거의 다 부대 비용이에요
- 1,000을 넘으면 이득이 작아요. 대신 **실패했을 때 버리는 양**과 잠금을 쥐는 시간은 계속 커져요

그래서 **500\~1,000에서 시작해 재 보고** 정해요. 외부 API처럼 한 건이 느린 일은 10\~50으로 작게 잡아야 실패했을 때 덜 아까워요.

> [!example] 🧪 직접 해보기
> 1. 4.2처럼 `println`을 넣은 리더·프로세서·라이터로 청크 크기를 3에서 5로 바꿔 순서를 예측해 보세요
> 2. 8번에서 예외를 던진 뒤, 표에 남은 행과 `BATCH_STEP_EXECUTION`의 숫자를 맞춰 보세요
> 3. 내 노트북의 DB로 5.3을 재 보세요. 어디서 평평해지나요?

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "청크 크기가 1,000이면 DB에서 1,000건씩 조회한다"
> ✅ 청크 크기는 **커밋 간격**이에요. DB에서 몇 건씩 가져오는지는 리더의 `fetchSize`나 `pageSize`가 정해요. 페이징 리더라면 둘을 같게 맞추는 게 보통이에요.

> [!failure] ❌ 오해 2: "8번이 실패하면 8번만 빠진다"
> ✅ 같은 청크의 7번과 9번도 함께 롤백되고, 기본 설정에서는 **Step 전체가 멈춰요.** 8번만 건너뛰려면 `faultTolerant()`를 켜야 해요([[18-05_실패_처리와_재시작|18-05]]).

> [!failure] ❌ 오해 3: "프로세서는 한 건에 한 번만 불린다"
> ✅ 4.3의 실험에서 7~9번은 **두 번** 지나갔어요. 롤백된 청크는 다시 가공하니까요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 롤백이 안 되고, 재시작하면 중복 키로 또 죽는다
> **증상**: 8번에서 실패했는데 표에 7번이 **남아 있어요.** 재시작하면 7번을 다시 넣다가 `DuplicateKeyException`으로 영원히 실패해요.
> **원인**: `.transactionManager(tx)`를 빠뜨렸어요. 새 빌더의 기본값은 **아무 일도 하지 않는** `ResourcelessTransactionManager`예요. 컴파일도 되고 평소엔 잘 돌아서, **실패한 날에야** 드러나요.
> **해결**: DB에 쓰는 Step에는 반드시 지정해요.
>
> | | 실패 후 표 | 재시작 |
> |---|---|---|
> | 생략 | 1~**7**번 | ❌ `DuplicateKeyException` |
> | 지정 | 1\~6번 | ✅ 1\~10번 |

> [!warning] ⚠️ 함정 2: 프로세서에서 알림을 보냈더니 두 번 갔다
> **증상**: 재시작한 날, 일부 손님이 정산 알림을 두 번 받아요.
> **원인**: 오해 3이에요. 프로세서에서 밖으로 나간 일은 롤백되지 않아요.
> **해결**: 프로세서는 **계산만** 해요. 알림은 "보낼 것"을 표에 쓰고 다음 Step이나 아웃박스가 보내게 해요([[17-09_신뢰성_패턴_아웃박스|17-09]]).

> [!warning] ⚠️ 함정 3: 직접 만든 리더는 처음부터 다시 읽는다
> **증상**: 람다로 만든 리더를 쓰는 Step이 재시작하면 1번부터 다시 해요.
> **원인**: 위치를 적는 일은 `ItemStream` 인터페이스의 몫인데, 람다에는 그게 없어요.
> **해결**: 기본 제공 리더를 쓰거나 `AbstractItemCountingItemStreamItemReader`를 상속해요([[18-04_Reader와_Writer_실전|18-04]]).

> [!warning] ⚠️ 함정 4: JPA로 읽고 쓰는데 뒤로 갈수록 느려진다
> **증상**: 처음 10만 건은 빠른데 점점 느려져요.
> **원인**: 하나의 영속성 컨텍스트에 엔티티가 계속 쌓이면 변경 감지가 무거워져요. 자체 리더나 Tasklet에서 자주 생겨요([[09-18_대량_처리_성능|09-18]]).
> **해결**: 청크마다 `clear()`하거나, 읽기는 JDBC로 바꿔요.

**베스트 프랙티스**

- 리더의 SQL에는 언제나 **겹치지 않는 열로** `order by`를 붙여요
- Writer가 "있으면 고치기(upsert)"로 쓰면 재시작에 더 안전해요([[18-05_실패_처리와_재시작|18-05]])
- 거른 건수(`filterCount`)를 로그로 남겨요. 평소와 다르면 데이터가 이상한 거예요

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 청크 하나가 트랜잭션 하나 (펼치기)
> `ChunkOrientedStep.doExecute()`의 뼈대예요.
>
> ```java
> while (this.chunkTracker.get().moreItems() && !interrupted(stepExecution)) {
>     // process next chunk in its own transaction
>     this.transactionTemplate.executeWithoutResult(transactionStatus -> {
>         …
>         processNextChunk(transactionStatus, contribution, stepExecution);
>         if (transactionStatus.isRollbackOnly()) { … return; }
>         saveState(stepExecution, tracker, scanning);          // 위치와 건수를 "같은 트랜잭션"에서
>     });
> }
> ```
>
> 반복 조건에 `interrupted`가 있어요. 중지 요청은 **청크와 청크 사이에서** 받아들여진다는 뜻이에요([[18-06_흐름_제어와_스코프|18-06]]).

> [!info]- 🔬 소스 코드로 확인 2 — 읽고, 가공하고, 쓰는 순서 (펼치기)
> ```java
> inputChunk = readChunk(contribution, readPositions);              // chunkSize번 read()
> if (inputChunk.isEmpty()) return;                                 // 딱 나눠떨어지면 빈 청크는 세지 않음
> compositeChunkListener.beforeChunk(inputChunk);
> processedChunk = processChunk(inputChunk, readPositions, contribution, scanItems);
> writeChunk(processedChunk, scanItems, contribution, status);
> compositeChunkListener.afterChunk(processedChunk);
> stepExecution.incrementCommitCount();
> ```
>
> 6건을 청크 3으로 돌리면 `read()`가 `null`을 받으러 한 번 더 돌지만 커밋 수는 2였어요. 위의 `isEmpty()` 덕분이에요.

> [!info]- 🔬 소스 코드로 확인 3 — 실패하면 건수도 되돌린다 (펼치기)
> `saveState()`는 `compositeItemStream.update(executionContext)`로 리더에게 "지금 위치를 적어 줘"라고 한 뒤 DB에 저장해요. 커밋되지 않으면 `restoreStateIfNotCommitted()`가 자바 객체의 상태까지 청크 이전으로 돌려놔요.
>
> 그래서 4.3에서 표에도 6건, 메모장에도 `read.count=6`으로 정확히 맞았어요. Tasklet의 메모장은 이렇게 해 주지 않아요([[18-02_Job과_Step|18-02]] 함정 2).

> [!info]- 🔬 실행으로 확인 4 — 200만 건의 메모리 (펼치기)
> H2의 200만 건을 두 방식으로 읽고, GC를 돌린 뒤 살아 있는 힙을 쟀어요.
>
> | 방식 | 늘어난 힙 |
> |---|---|
> | `list()`로 전부 | +112MB |
> | 청크 1,000 × 2,000번 | 1MB 미만 |
>
> 같은 프로세스 안의 H2로 잰 값이라 비율만 참고하세요. PostgreSQL에서는 드라이버가 결과를 통째로 받지 않게 하는 조건이 하나 더 있어요([[18-04_Reader와_Writer_실전|18-04]]).

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 달라진 점 | 왜 |
> |---|---|---|
> | **2.0** | 청크 지향 처리가 중심 모델이 됨 | 한 건씩 쓰던 1.x는 묶음 쓰기가 어려움 |
> | **5.0** | Writer가 `List` 대신 `Chunk`를 받음 | 묶음에 부가 정보를 싣기 위해 |
> | **5.1** | 새 청크 구현을 실험 기능으로 공개 | 옛 구현이 너무 복잡 |
> | **6.0** | `ChunkOrientedStep` 정식. `chunk(int, tx)` deprecated | 구조 단순화, 재시도를 프레임워크 것으로 |
> | **7.0** | 옛 방식 제거 예정 | |

> [!quote] 📜 설계 이야기
> 옛 구현은 "반복"을 일반화한 `RepeatTemplate` 위에 Tasklet을 얹고, 그 Tasklet이 다시 청크를 흉내 냈어요. 어떤 반복도 표현할 수 있었지만 스택이 수십 겹이라 디버깅이 힘들었어요.
>
> 새 구현은 `while` 안에 트랜잭션 하나, 그 안에 읽기·가공·쓰기가 전부예요. 20년 가까이 쓰면서 **필요한 반복은 결국 하나**라는 걸 알게 된 셈이에요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - N개를 다 읽고, 다 가공하고, 한 번에 써요. 그게 트랜잭션 하나예요.
> - 읽은 위치도 같은 트랜잭션에 적으니 재시작이 정확해요.
> - 프로세서의 `null`은 거르기예요.
> - `transactionManager`를 빠뜨리면 롤백이 없어요.
> - 청크 크기는 1,000쯤에서 시작해 재 보고 정해요.
> - 🔑 **한 문장 암기**: "**하나씩 읽고, 묶어서 쓰고, 묶음마다 커밋.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[18-02_Job과_Step|18-02 Job과 Step]], [[08-06_Transactional_동작_원리|08-06 트랜잭션]]
- 이 장과 이어지는 개념: [[18-04_Reader와_Writer_실전|18-04 Reader와 Writer 실전]], [[18-05_실패_처리와_재시작|18-05 실패 처리]], [[18-07_확장과_병렬_처리|18-07 병렬 처리]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** 2,500건을 청크 1,000으로 처리하다 2,100번째 건의 **프로세서**에서 예외가 났어요. 표에는 몇 건이 남고, 재시작하면 몇 번째부터 읽을까요?

> [!success]- 정답과 해설
> **2,000건**이 남고 **2,001번째**부터 읽어요. 예외가 어느 부품에서 났든 그 청크가 통째로 롤백되는 건 같아요. 세 번째 청크는 Writer까지 가지도 못했어요.

**문제 2. (설계)** 회원 30만 명의 등급을 다시 매겨요. 규칙은 "최근 90일 결제액 합계"뿐이에요. 청크 Step으로 짜야 할까요?

> [!success]- 정답과 해설
> SQL 하나로 끝나는 계산이에요. `update … from (select … group by member_id)`를 실행하는 **Tasklet**이 훨씬 빨라요. 한 번에 고치면 잠금이 걱정되니 회원 번호 구간으로 나눠 여러 번 실행해요. 등급을 매기며 외부 API를 불러야 한다면 그때 청크를 써요.

**문제 3. (디버깅)** 청크 크기를 100에서 10,000으로 올렸더니 배치는 빨라졌는데, 같은 시간 서비스에서 잠금 대기 오류가 늘었어요. 왜일까요?

> [!success]- 정답과 해설
> 커밋이 100배 드물어졌으니 고친 행의 잠금을 **100배 오래** 쥐어요. 서비스가 같은 행을 고치려면 그만큼 기다려야 해요. 크기를 줄이거나, 서비스와 겹치는 표가 아니라 별도 표에 쓴 뒤 짧게 반영해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 청크 지향 처리를 설명해 주세요.
> 데이터를 한 건씩 읽어 청크 크기만큼 모으고, 각각을 가공한 뒤, 묶음을 한 번에 쓰고 커밋하는 방식입니다. 메모리 사용량이 청크 크기로 제한되고, 실패해도 해당 청크만 롤백되며, 읽은 위치가 함께 저장되어 이어서 처리할 수 있습니다.
> ↳ **꼬리 질문**: 트랜잭션 경계는 어디인가요? → 청크 하나입니다. 읽기, 가공, 쓰기와 메타데이터 갱신이 한 트랜잭션에 들어갑니다.

> [!question]- Q. 청크 크기는 어떻게 정하나요?
> 커밋 비용과 실패 비용의 균형입니다. 작으면 커밋과 메타데이터 갱신이 잦아 느리고, 크면 메모리, 잠금 시간, 롤백되는 양이 늘어납니다. 500에서 1,000 정도로 시작해 실제 데이터로 측정하여 정합니다.

> [!question]- Q. Tasklet과 청크는 언제 구분해서 쓰나요?
> 파일 이동이나 단일 SQL처럼 건별 반복이 없는 작업은 Tasklet, 많은 데이터를 읽어 변환하고 쓰는 작업은 청크가 적합합니다.

> [!question]- Q. ItemProcessor에서 외부 API로 알림을 보내면 어떤 문제가 있나요?
> 청크가 롤백되면 재시작이나 건너뛰기 과정에서 같은 항목이 다시 가공되어 알림이 중복됩니다. 프로세서는 부수 효과 없이 작성하고, 발송은 별도 단계나 아웃박스로 분리해야 합니다.

---

## ✅ 셀프 체크

- [ ] 청크 한 바퀴의 순서를 그릴 수 있다
- [ ] 실패 지점과 청크 크기로 남는 건수를 계산할 수 있다
- [ ] 내 Step에 `transactionManager`가 있는지 확인했다
- [ ] 청크 크기를 재 보고 정했다

## 📚 참고 자료

- [Chunk-oriented Processing](https://docs.spring.io/spring-batch/reference/step/chunk-oriented-processing.html) · [The Commit Interval](https://docs.spring.io/spring-batch/reference/step/chunk-oriented-processing/commit-interval.html) · [What's New in 6.0](https://github.com/spring-projects/spring-batch/blob/v6.0.0/spring-batch-docs/modules/ROOT/pages/whatsnew.adoc)
- 소스 대조: `spring-batch-core` 6.1.1 — `ChunkOrientedStep`, `ChunkOrientedStepBuilder`, `StepBuilder`
- 실행 확인(`c1`): 호출 순서, 실패와 재시작, 트랜잭션 관리자 생략, 200만 건 메모리(H2) · 청크 크기별 시간(로컬 PostgreSQL 16, 10만 건, 앞선 한 바퀴로 데운 뒤 한 번씩 잰 값이라 경향만 보세요)
- 함정 4는 09-18의 실험을 참고했고 이 장에서 다시 재지는 않았어요

---

⬅️ 이전: [[18-02_Job과_Step|18-02 Job · Step · JobParameters · 실행 컨텍스트]] · 🗺 [[18-00_Spring_Batch_개요|파트 지도]] · ➡️ 다음: [[18-04_Reader와_Writer_실전|18-04 ItemReader · ItemWriter 실전]]
