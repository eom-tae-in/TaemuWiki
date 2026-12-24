---
id: "18-04"
title: "ItemReader · ItemWriter 실전"
part: "18 Spring Batch와 스케줄링"
track: "메시징·배치"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Batch 6.1 · Spring Boot 4.2 (예제는 Batch 6.1.1 · PostgreSQL 16 · H2에서 실행 확인)"
tags: [spring, spring/batch]
---

# 18-04. ItemReader · ItemWriter 실전

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: DB·파일·API에서 데이터를 효율적으로 읽고 쓰려면?
>
> 이 장을 마치면,
> - 커서 리더와 페이징 리더 중 무엇을 쓸지 근거를 대고 고를 수 있어요
> - "읽으면서 고치면 **절반이 빠지는**" 사고를 미리 막을 수 있어요
> - CSV와 JSON을 읽고 쓰고, 조건에 따라 나눠 쓸 수 있어요
> - 외부 API를 읽는 리더를 이어 하기까지 되게 만들 수 있어요
>
> ⏱ 45분 · 난이도 🟡 실무 · 선수 지식: [[18-03_Chunk_지향_처리|18-03 청크 처리]] · 📌 기준 Spring Batch 6.1 (확인 2026-12-23)

> **한 줄 요약**: DB에서 읽을 땐 **JDBC 커서나 JDBC 페이징**이 기본이에요. JPA 페이징은 느리고, 읽는 조건을 스스로 바꾸면 데이터를 빠뜨려요.

🗺 **지금 어디쯤?** `메시징·배치` › `18 Spring Batch와 스케줄링` › **Reader와 Writer** — [[18-03_Chunk_지향_처리|18-03]]에서 청크라는 뼈대를 봤어요. 이번엔 뼈대에 끼울 부품을 골라요. Batch 사고의 대부분은 뼈대가 아니라 **부품 선택**에서 나요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 | 도서관으로 치면 |
|---|---|---|
| **커서 리더** | 조회를 한 번 열어 두고 한 줄씩 받아 내리기 | 대출 목록을 펼쳐 놓고 한 줄씩 |
| **페이징 리더** | 조회를 나눠서 여러 번 하기 | 100권씩 끊어 여러 번 요청 |
| **오프셋 페이징** | "앞의 N건을 건너뛰고" 다음 쪽 | 처음부터 N권을 세고 나서 |
| **키셋 페이징** | "마지막으로 본 번호 다음부터" | 책갈피 다음부터 |
| **플랫 파일** | CSV처럼 한 줄이 한 건인 파일 | 목록이 적힌 종이 |
| **ItemStream** | 열기·위치 적기·닫기를 맡는 약속 | 책을 펴고, 책갈피 꽂고, 덮기 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

리더를 직접 짜면 처음엔 간단해 보여요. 그런데 요구가 하나씩 붙어요.

- 200만 줄이라 다 못 올려요. → 한 줄씩 받아야 해요
- 중간에 죽었어요. → 몇 줄째였는지 적어야 해요
- CSV 안에 쉼표가 들어 있어요. → 따옴표를 풀어야 해요
- 317번째 줄이 깨졌어요. → 파일명과 줄 번호를 알려 줘야 해요

이걸 배치마다 다시 짜면 배치마다 다른 버그가 생겨요.

**해결 아이디어**: 자주 쓰는 원천마다 **이어 하기까지 되는 부품**을 만들어 두고 골라 쓰자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 창고에서 원두 자루를 꺼내 오는 두 가지 방법이에요. **커서**는 컨베이어 벨트예요. 한 번 켜 두면 자루가 하나씩 와요. 대신 벨트를 끝까지 켜 둬야 해요. **페이징**은 카트예요. 100자루씩 싣고 여러 번 왕복해요. 왕복 사이에는 창고 문을 닫아 둘 수 있어요.
>
> 문제는 카트로 옮기면서 "**앞의 100자루는 지난번에 가져갔으니 건너뛰자**"고 할 때예요. 가져간 자루가 창고에서 **이미 빠졌다면**, 건너뛴 100자루는 아직 안 가져간 것들이에요.
>
> **비유와 실제가 다른 점**: 창고에서는 눈으로 보면 알지만, 배치는 `COMPLETED`라고 웃으며 끝나요. 빠진 걸 아무도 알려 주지 않아요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 DB 리더 다섯 가지를 재 보기

PostgreSQL의 50만 건을 1,000건씩 끝까지 읽었어요.

| 리더 | 전체 | 10만 건마다 걸린 시간 | 방식 |
|---|---|---|---|
| `JdbcCursorItemReader` | **149ms** | 31 · 28 · 28 · 30 · 28 | 커서 |
| `JdbcPagingItemReader` | **197ms** | 41 · 38 · 41 · 38 · 37 | 키셋 |
| `JpaPagingItemReader` | **8,661ms** | 526 · 1,146 · 1,744 · 2,313 · **2,899** | 오프셋 |

JPA 페이징이 **58배** 느리고, **뒤로 갈수록 더 느려져요.** `offset 400000`은 DB가 40만 줄을 세고 버린 뒤에야 답하니까요([[10-03_페이징과_정렬|10-03]]). JDBC 페이징은 이름만 페이징이지 `where id > 마지막`으로 이어 읽어서 끝까지 고르게 빨라요.

### 4.2 읽으면서 고치면 빠진다

`status='READY'`인 1,000건을 읽어서 `DONE`으로 바꾸는 흔한 배치예요. 페이지와 청크는 100이에요.

| 리더 | 처리 | 남은 `READY` | 배치 상태 |
|---|---|---|---|
| `JpaPagingItemReader` | **500** | **500** | COMPLETED 😱 |
| `PageableItemReader` (Spring Data) | **500** | **500** | COMPLETED 😱 |
| `JdbcPagingItemReader` | 1,000 | 0 | COMPLETED |
| `JdbcCursorItemReader` | 1,000 | 0 | COMPLETED |
| `JpaCursorItemReader` | 1,000 | 0 | COMPLETED |

```mermaid
flowchart TB
    A["READY 1~1000<br/>1쪽 = 1~100 읽음"] --> B["1~100을 DONE으로 바꾸고 커밋"]
    B --> C["READY는 이제 101~1000"]
    C --> D["2쪽 = 앞의 100건 건너뛰고 100건"]
    D --> E["101~200을 건너뜀 → 201~300 읽음 😱"]
```

- 오프셋은 "**지금 남은 것 중** 앞의 100건"을 건너뛰어요. 이미 처리한 100건이 아니에요
- 키셋은 번호로 기억하고, 커서는 처음 연 조회 결과를 그대로 따라가서 괜찮아요

### 4.3 무엇을 쓸까

| 상황 | 고르기 |
|---|---|
| 한 스레드로 많이 읽기 | `JdbcCursorItemReader` |
| 여러 스레드, 또는 연결을 오래 쥐기 부담 | `JdbcPagingItemReader` |
| 엔티티의 연관까지 꼭 필요 | 위 둘로 **번호만** 읽고, 프로세서에서 청크 단위로 엔티티 조회 |
| 데이터가 몇천 건 | 무엇이든 괜찮아요 |

---

## 5. 🟡 코드로 보기

### 5.1 JDBC 리더 (실행 확인)

```java
@Bean
JdbcCursorItemReader<Sale> cursorReader(DataSource dataSource) {
    return new JdbcCursorItemReaderBuilder<Sale>()
            .name("saleReader")
            .dataSource(dataSource)
            .fetchSize(1000)                                 // 꼭 적기 (함정 2)
            .sql("select id, amount from sale order by id")
            .rowMapper(saleMapper)
            .build();
}

@Bean
JdbcPagingItemReader<Sale> pagingReader(DataSource dataSource) {
    return new JdbcPagingItemReaderBuilder<Sale>()
            .name("saleReader")
            .dataSource(dataSource)
            .selectClause("id, amount").fromClause("sale").whereClause("status = 'READY'")
            .sortKeys(Map.of("id", Order.ASCENDING))         // 겹치지 않는 열이어야 함
            .pageSize(1000)
            .rowMapper(saleMapper)
            .build();
}
```

### 5.2 CSV 읽기 (실행 확인)

```java
new FlatFileItemReaderBuilder<Sale>()
        .name("sales")
        .resource(new FileSystemResource("sales-1.csv"))
        .linesToSkip(1)                                      // 제목 줄
        .targetType(Sale.class)                              // record면 생성자로 채움
        .delimited().names("id", "menu", "amount")
        .build();
```

```text
번호,메뉴,금액
1,라떼,4500
# 메모                                    ← 기본값이 '#'로 시작하는 줄은 무시
2,"초코, 바나나",5500                      ← 따옴표 안의 쉼표도 잘 읽음
```

깨진 줄을 만나면 파일과 줄 번호를 알려 줘요.

```text
FlatFileParseException: Parsing error at line: 3 in resource=[… sales-2.csv], input=[5,라떼,삼천원]
```

여러 파일은 6.1부터 패턴 하나로 돼요.

```java
new MultiResourceItemReaderBuilder<Sale>()
        .name("allSales")
        .resources("file:/data/in/sales-*.csv")              // 6.1
        .delegate(oneFileReader)
        .build();
```

### 5.3 CSV와 JSON 쓰기 (실행 확인)

```java
new FlatFileItemWriterBuilder<Sale>()
        .name("out")
        .resource(new FileSystemResource("out.csv"))
        .headerCallback(writer -> writer.write("id,menu,amount"))
        .delimited().quoteCharacter("\"").names("id", "menu", "amount")     // 따옴표 (함정 4)
        .build();

new JsonFileItemWriterBuilder<Sale>()
        .name("json")
        .resource(new FileSystemResource("out.json"))
        .jsonObjectMarshaller(new JacksonJsonObjectMarshaller<>())           // Jackson 3
        .build();
```

파일은 트랜잭션이 없지만 라이터가 흉내 내요. 커밋할 때까지 모았다가 쓰고, 재시작하면 **마지막 커밋 위치로 파일을 잘라 낸 뒤** 이어 써요. 5·6번을 쓴 직후 실패시켰더니 파일에는 1\~4번만 있었고, 재시작 뒤에는 1\~10번이 한 번씩 있었어요.

### 5.4 나눠 쓰기, 여러 곳에 쓰기 (실행 확인)

```java
@Bean
Step split(JobRepository repository, PlatformTransactionManager tx, ItemReader<Sale> reader,
           FlatFileItemWriter<Sale> latte, FlatFileItemWriter<Sale> other) {
    var classified = new ClassifierCompositeItemWriterBuilder<Sale>()
            .classifier(sale -> sale.menu().equals("라떼") ? latte : other)     // 한 건은 한 곳으로
            .build();
    return new StepBuilder("split", repository)
            .<Sale, Sale>chunk(1000).transactionManager(tx)
            .reader(reader)
            .writer(classified)
            .stream(latte).stream(other)                                       // 빠뜨리면 실패
            .build();
}
```

- `CompositeItemWriter`는 **모두에게 똑같이** 써요. 안에 든 라이터를 스스로 열어 줘요
- `ClassifierCompositeItemWriter`는 **골라서** 써요. 안에 든 라이터를 열어 주지 **않아요.** `.stream(…)`을 빼니 `WriterNotOpenException: Writer must be open before it can be written to`로 실패했어요

### 5.5 외부 API를 읽는 리더 (실행 확인)

제휴사 API가 "다음 쪽 표시(cursor)"를 준다고 해 봐요. 가장 짧은 방법은 `AbstractItemCountingItemStreamItemReader`를 상속하는 거예요.

```java
class PartnerSaleReader extends AbstractItemCountingItemStreamItemReader<Sale> {
    private final PartnerApi api;
    private final Deque<Sale> buffer = new ArrayDeque<>();
    private String next;
    private boolean last;

    PartnerSaleReader(PartnerApi api) { this.api = api; setName("partnerSale"); }

    @Override protected void doOpen() { buffer.clear(); next = null; last = false; }
    @Override protected void doClose() { }

    @Override protected Sale doRead() {
        if (buffer.isEmpty()) {
            if (last) return null;                       // 끝은 null
            Page page = api.fetch(next);
            buffer.addAll(page.items());
            next = page.next();
            last = next == null;
        }
        return buffer.poll();
    }
}
```

몇 건 읽었는지는 부모가 메모장에 적어 줘요. 재시작하면 **그만큼 `read()`를 다시 불러 건너뛰어요.** 실험에서는 10건뿐이라 API를 3번 다시 부르고 끝났지만, 50만 번째에서 재시작하면 50만 건을 다시 받아요.

아깝다면 `ItemStream`의 `update()`에서 **다음 쪽 표시 자체를** 적어요. 같은 실험에서 재시작 때 2번만 불렀어요.

```java
@Override public void update(ExecutionContext context) {
    if (currentCursor != null) context.putString(getExecutionContextKey("cursor"), currentCursor);
    context.putInt(getExecutionContextKey("offset"), offsetInPage);
}
```

> [!example] 🧪 직접 해보기
> 1. 4.2의 배치를 `JpaPagingItemReader`로 짜서 절반이 남는 걸 확인하고, 리더만 바꿔 보세요
> 2. 5.4에서 `.stream(latte)`만 빼면 언제 실패할까요? 라떼가 하나도 없는 파일이라면요?
> 3. 5.5의 두 리더에 호출 횟수를 세는 가짜 API를 넣고 재시작을 비교해 보세요

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "JPA를 쓰는 프로젝트니까 JPA 리더를 써야 한다"
> ✅ 배치의 리더는 화면이 아니에요. 필요한 열 몇 개를 빨리 읽는 게 목적이라 JDBC가 맞아요. 쓰기에 JPA가 필요하면 쓰기만 JPA로 해요.

> [!failure] ❌ 오해 2: "커서 리더는 메모리에 다 올린다"
> ✅ `fetchSize`를 주면 그만큼씩만 받아요. 안 주면 PostgreSQL 드라이버가 정말로 다 올려요. 리더가 아니라 **설정**의 문제예요(함정 2).

> [!failure] ❌ 오해 3: "프로세서에서 엔티티를 고쳐도 Writer가 없으면 저장되지 않는다"
> ✅ `JpaPagingItemReader`는 기본으로 다음 쪽을 읽기 전에 `flush()`를 불러요. 아무것도 하지 않는 Writer를 끼웠는데도 고친 값이 **모두 저장됐어요.** 거르려고 `null`을 돌려준 건도 고쳤다면 저장될 수 있으니, 엔티티는 읽기만 하고 고치는 건 Writer에서 해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 성공했다는데 절반이 그대로다
> **증상**: 배치는 매일 `COMPLETED`인데 `READY`가 쌓여요. 다시 돌리면 또 절반이 줄어요.
> **원인**: 오프셋 페이징으로 읽으면서 그 조건을 바꿨어요(4.2).
> **해결**: `JdbcPagingItemReader`나 커서로 바꿔요. 그리고 **끝난 뒤 남은 건수를 세는 Step**을 하나 붙여요. 0이 아니면 실패로 끝내요.

> [!warning] ⚠️ 함정 2: 첫 줄을 읽기도 전에 메모리가 가득 찬다
> **증상**: `OutOfMemoryError`가 리더를 여는 순간 나요.
> **원인**: PostgreSQL 드라이버는 **`fetchSize`가 있고 자동 커밋이 꺼져 있을 때만** 나눠 받아요. 100만 건으로 재 봤어요.
>
> | 만드는 법 | 첫 건까지 | 늘어난 힙 |
> |---|---|---|
> | 빌더 + `fetchSize(1000)` | 4ms | **0MB** |
> | 빌더, `fetchSize` 없음 | 259ms | 97MB |
> | `new JdbcCursorItemReader` + `fetchSize` | 183ms | 97MB |
> | `JpaCursorItemReader` (힌트를 줘도) | 235ms | 128MB, 50만 건째 **415MB** |
>
> **해결**: **빌더로 만들고 `fetchSize`를 적어요.** 빌더는 자동 커밋을 꺼 주지만 생성자는 그대로 둬요. `JpaCursorItemReader`는 읽은 엔티티가 영속성 컨텍스트에 계속 쌓이니 큰 데이터에는 쓰지 않아요. MySQL은 조건이 또 달라요. 쓰는 드라이버의 문서를 확인해요.

> [!warning] ⚠️ 함정 3: 재시작했더니 400건을 빠뜨리고 성공했다
> **증상**: 1,000건 중 400건을 처리하고 실패했어요. 재시작은 `COMPLETED`인데 **400건이 `READY`로 남아** 있어요.
> **원인**: 조건은 `status='READY'`이고, 커서 리더는 "400건 읽었다"를 기억해요. 재시작하면 남은 600건을 조회한 뒤 **거기서 또 400건을 건너뛰어요.**
> **해결**: 진행 상황을 **한 군데에만** 적어요. 상태 열로 관리한다면 리더에 `.saveState(false)`를 줘요. 실험에서 남은 600건이 모두 처리됐어요. `JdbcPagingItemReader`는 건수가 아니라 마지막 번호로 이어서 이 문제가 없었어요.

> [!warning] ⚠️ 함정 4: 우리가 쓴 CSV를 우리가 못 읽는다
> **증상**: `초코, 바나나`가 든 줄에서 받는 쪽이 "열이 넷"이라고 해요.
> **원인**: 쓰는 쪽의 기본값은 **따옴표 없음**이에요. 읽는 쪽만 따옴표를 알아요.
> **해결**: `.quoteCharacter("\"")`를 줘요. 단, 값 **안의** 따옴표를 두 번 적어 주지는 않아요(소스로 확인). 손님이 쓴 글처럼 무엇이 들어올지 모르는 값이면 전용 CSV 라이브러리로 줄을 만들어요.

> [!warning] ⚠️ 함정 5: 청크 크기를 키웠더니 `LazyInitializationException`
> **증상**: `pageSize` 3에 청크 6으로 바꾸자 프로세서에서 연관을 읽다 실패해요.
> **원인**: JPA 페이징 리더는 다음 쪽을 읽을 때 영속성 컨텍스트를 **비워요.** 앞 쪽의 엔티티는 떨어져 나가요.
> **해결**: `pageSize`를 청크 크기와 **같거나 크게** 둬요. 6·6과 6·3은 됐고 3·6은 실패했어요. 더 좋은 건 필요한 값을 조회에서 함께 가져오는 거예요([[09-13_N+1_문제|09-13]]).

**베스트 프랙티스**

- 리더에는 `name`을 분명히 줘요. 한 Step에 리더가 둘인데 이름이 같으면 메모장에서 섞여요
- 입력 파일이 없으면 기본(`strict`)은 실패예요. "없으면 할 일 없음"이 맞는 업무라면 `strict(false)`로 **일부러** 바꿔요
- 출력 파일은 임시 이름으로 쓰고, 다 끝난 뒤 Tasklet으로 이름을 바꿔요([[17-07_Spring_Integration_EIP|17-07]])

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 오프셋과 키셋 (펼치기)
> ```java
> // JpaPagingItemReader.readPage()
> entityManager.flush();
> entityManager.clear();
> Query query = createQuery().setFirstResult(getPage() * getPageSize()).setMaxResults(getPageSize());
>
> // JdbcPagingItemReader.doReadPage()
> query = getJdbcTemplate().query(remainingPagesSql, rowCallback,
>         getParameterList(parameterValues, startAfterValues).toArray());     // 마지막으로 본 정렬 열의 값
> ```
>
> 위 두 줄에서 이 장의 사건이 다 나와요. `getPage() * getPageSize()`는 함정 1, `flush()`는 오해 3, `clear()`는 함정 5예요.

> [!info]- 🔬 소스 코드로 확인 2 — 건너뛰기는 리더마다 다르다 (펼치기)
> 재시작할 때 부모 클래스가 `jumpToItem(읽은 수)`를 불러요. 기본 구현은 정직해요.
>
> ```java
> protected void jumpToItem(int itemIndex) throws Exception {
>     for (int i = 0; i < itemIndex; i++) {
>         read();
>     }
> }
> ```
>
> `FlatFileItemReader`는 `read()` 대신 `readLine()`만 불러 변환을 아껴요. `JdbcPagingItemReader`는 메모장에 `start.after`라는 열쇠로 **마지막 번호**를 따로 적어 둬서 바로 그 자리에서 시작해요. 큰 표를 자주 재시작한다면 이 차이가 커요.

> [!info]- 🔬 소스 코드로 확인 3 — 빌더와 생성자의 기본값이 다르다 (펼치기)
> `JdbcCursorItemReaderBuilder`의 문서 주석이에요.
>
> ```text
> Set the "autoCommit" mode of the connection used by the cursor. Defaults to false:
> unlike a JdbcCursorItemReader created with its constructor, which keeps the auto-commit
> mode of the connection …
> ```
>
> 커서 리더는 **자기만의 연결**을 열어요(`dataSource.getConnection()`). 청크의 트랜잭션과 다른 연결이라 커밋해도 커서가 닫히지 않아요. 대신 Step 하나가 연결을 **두 개** 써요. 커넥션 풀을 정할 때 기억하세요([[08-01_JDBC와_커넥션_풀|08-01]]).

> [!info]- 🔬 소스 코드로 확인 4 — 나눠 쓰는 라이터는 왜 열어 주지 않나 (펼치기)
> ```java
> public class CompositeItemWriter<T>           implements ItemStreamWriter<T>, InitializingBean
> public class ClassifierCompositeItemWriter<T> implements ItemWriter<T>
> ```
>
> 앞의 것은 부하 목록(`delegates`)을 알고 있어서 `open`을 전달해요. 뒤의 것은 **함수**만 갖고 있어요. 한 건을 넣어 봐야 누가 나올지 알 수 있으니 미리 열어 줄 수가 없어요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 달라진 점 | 왜 |
> |---|---|---|
> | **5.0** | Hibernate 전용 리더·라이터 deprecated | JPA 것으로 통일 |
> | **6.0** | 패키지가 `o.s.batch.infrastructure.item`으로 이동, Jackson 3 | 모듈 정리 |
> | **6.1** | `PageableItemReader`: 리포지토리 메서드를 문자열 이름이 아니라 함수로 | 오타를 컴파일 때 잡기 |
> | **6.1** | `MultiResourceItemReaderBuilder.resources("file:…*.csv")` | 패턴을 직접 풀 필요 없음 |
> | **6.1** | 이름을 안 주면 기본 이름, 함께 못 쓰는 빌더 메서드는 컴파일 오류 | 실행 전에 실수 찾기 |

> [!quote] 📜 설계 이야기
> 리더가 `List`가 아니라 **한 건씩** 돌려주게 한 결정이 이 모든 부품을 가능하게 했어요. 커서든 페이지든 파일이든 API든, 바깥에서 보면 "다음 것 주세요, 없으면 `null`"로 똑같아요.
>
> 쓰기는 반대로 **묶음**을 받아요. DB도 파일도 묶어서 쓸 때 빠르니까요. 읽기와 쓰기의 모양이 다른 건 실수가 아니라, 각자의 가장 자연스러운 모양을 고른 결과예요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - DB 읽기는 JDBC 커서(한 스레드)나 JDBC 페이징(여러 스레드)이 기본이에요.
> - 오프셋으로 읽으면서 조건을 바꾸면 절반이 빠져요. 배치는 성공이라고 말해요.
> - 커서는 빌더로 만들고 `fetchSize`를 적어요.
> - 상태 열로 진행을 관리하면 `saveState(false)`.
> - 골라 쓰는 라이터의 부하는 `.stream()`으로 등록해요.
> - 🔑 **한 문장 암기**: "**진행 표시는 한 군데에만, 건너뛰기는 개수가 아니라 번호로.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[18-03_Chunk_지향_처리|18-03 청크 처리]], [[10-03_페이징과_정렬|10-03 페이징과 정렬]]
- 이 장과 이어지는 개념: [[18-05_실패_처리와_재시작|18-05 실패 처리와 재시작]], [[18-07_확장과_병렬_처리|18-07 병렬 처리]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** `READY` 1,000건을 `JpaPagingItemReader`(쪽 100)로 읽어 `DONE`으로 바꾸는 배치를 **세 번** 돌리면 남는 건수는 어떻게 변할까요?

> [!success]- 정답과 해설
> 1,000 → **500**(실험한 값) → 200 → 100이에요. 500건이면 1쪽(1~100번째)을 처리한 뒤 400건이 남고, 앞의 100건을 건너뛰어 100건, 300건이 남고, 200건을 건너뛰어 100건, 그러면 200건이 남아요. 다음 쪽은 300건을 건너뛰니 비어 있어 끝나요. 200건에서는 첫 쪽 100건만 처리해요.

**문제 2. (설계)** 회원 100만 명의 엔티티와 최근 주문을 함께 읽어 등급을 바꿔야 해요. JPA의 변경 감지를 쓰고 싶어요. 어떻게 짤까요?

> [!success]- 정답과 해설
> 리더는 `JdbcPagingItemReader<Long>`으로 **번호만** 읽어요. Writer가 번호 묶음을 받아 `select m from Member m join fetch m.recentOrders where m.id in :ids`로 한 번에 조회하고 고쳐요. 청크마다 조회 한 번이고, 트랜잭션 안에서 영속 상태로 고치니 변경 감지가 돼요. 청크가 끝날 때 컨텍스트가 버려져 쌓이지도 않아요.

**문제 3. (디버깅)** 결제 파일을 읽는 Step이 가끔 `COMPLETED`인데 읽은 수가 0이에요. 그날 파일은 늦게 도착했다고 해요. 설정을 보니 `strict(false)`예요. 어떻게 고칠까요?

> [!success]- 정답과 해설
> 파일이 없는데 "0건 성공"으로 끝난 거예요. 그 날짜의 인스턴스는 **완료돼서** 파일이 온 뒤 다시 돌려도 거절당해요([[18-02_Job과_Step|18-02]]). `strict`를 켜서 실패하게 두거나, 앞에 파일을 확인하는 Step을 둬요. 그래야 같은 날짜로 재시작할 수 있어요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 커서 방식과 페이징 방식 리더의 차이는 무엇인가요?
> 커서는 하나의 연결로 조회를 열어 두고 스트리밍하므로 빠르지만 연결을 오래 점유하고 스레드 안전하지 않습니다. 페이징은 쪽마다 조회해 연결 점유가 짧고 여러 스레드에서 쓸 수 있지만, 정렬 키가 유일해야 하고 구현에 따라 뒤로 갈수록 느려질 수 있습니다.

> [!question]- Q. 페이징 리더로 읽으면서 데이터를 수정하면 어떤 문제가 생기나요?
> 조회 조건에 쓰인 값을 바꾸면 결과 집합이 줄어드는데, 오프셋은 줄어든 집합에서 다시 건너뛰므로 처리하지 않은 데이터가 누락됩니다. 키셋 방식인 JdbcPagingItemReader나 커서를 사용하고, 종료 후 남은 건수를 검증해야 합니다.
> ↳ **꼬리 질문**: 항상 0쪽만 읽게 고치면요? → 누락은 사라지지만, 처리에 실패해 상태가 바뀌지 않는 건이 있으면 무한히 반복됩니다.

> [!question]- Q. 직접 만든 리더를 재시작 가능하게 하려면 어떻게 하나요?
> ItemStream을 구현해 update에서 현재 위치를 ExecutionContext에 저장하고, open에서 복원합니다. 건수만으로 충분하면 AbstractItemCountingItemStreamItemReader를 상속하는 것이 간단합니다.

---

## ✅ 셀프 체크

- [ ] 오프셋으로 읽으며 고치면 왜 빠지는지 그림으로 설명할 수 있다
- [ ] 내 커서 리더에 `fetchSize`가 있는지 확인했다
- [ ] `saveState(false)`가 필요한 경우를 말할 수 있다
- [ ] 어떤 라이터를 `.stream()`으로 등록해야 하는지 안다

## 📚 참고 자료

- [ItemReaders and ItemWriters](https://docs.spring.io/spring-batch/reference/readersAndWriters.html) · [Database](https://docs.spring.io/spring-batch/reference/readers-and-writers/database.html) · [What's New in 6.1](https://docs.spring.io/spring-batch/reference/whatsnew.html)
- 소스 대조: `spring-batch-infrastructure` 6.1.1 — `JpaPagingItemReader`, `JdbcPagingItemReader`, `AbstractCursorItemReader`, `JdbcCursorItemReaderBuilder`, `JpaCursorItemReader`, `AbstractItemCountingItemStreamItemReader`, `ClassifierCompositeItemWriter`, `DelimitedLineAggregator`
- 실행 확인: `d1`(누락, 속도, 힙, 지연 로딩, 상태 열 재시작 · 로컬 PostgreSQL 16, 드라이버 42.7.15), `e1`(CSV, JSON, 나눠 쓰기, 직접 만든 리더, 파일 재시작 · H2). 시간은 두 번째 바퀴를 한 번 잰 값이에요
- MySQL 드라이버의 스트리밍 조건과 연습 문제 1의 두 번째·세 번째 값은 실행하지 않았어요(계산한 값)

---

⬅️ 이전: [[18-03_Chunk_지향_처리|18-03 Chunk 지향 처리]] · 🗺 [[18-00_Spring_Batch_개요|파트 지도]] · ➡️ 다음: [[18-05_실패_처리와_재시작|18-05 실패 처리]]
