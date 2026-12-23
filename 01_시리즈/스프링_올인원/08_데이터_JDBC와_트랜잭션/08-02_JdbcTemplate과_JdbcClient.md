---
id: "08-02"
title: "JdbcTemplate · NamedParameterJdbcTemplate · JdbcClient"
part: "08 JDBC와 트랜잭션"
track: "데이터"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-11-05
versions: "Spring Framework 7.0 · Spring Boot 4.1 (예제는 Framework 7.0.9 · H2 2.4 · JDK 21에서 실행 확인)"
tags: [spring, spring/data]
---

# 08-02. JdbcTemplate · NamedParameterJdbcTemplate · JdbcClient

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 반복적인 JDBC 코드를 어떻게 없앨까?
>
> 이 장을 마치면,
> - JDBC 반복 코드를 **템플릿 콜백 패턴**이 어떻게 걷어 내는지 **설명할 수 있어요**
> - `JdbcTemplate`으로 조회·갱신·생성 키·배치를, `RowMapper`·`DataClassRowMapper`로 record 매핑을 **쓸 수 있어요**
> - `NamedParameterJdbcTemplate`과 `JdbcClient`의 이름 기반 파라미터·플루언트 API를 **상황에 맞게 고를 수 있어요**
> - 7.0의 `withFetchSize`·`withMaxRows`·`withQueryTimeout`과 `SimpleJdbcInsert`·`batchUpdate`로 대량 처리를 **설정할 수 있어요**
> - "결과가 없을 때 예외", 파라미터 혼용, 스트림 미종료 같은 함정을 **찾아 고칠 수 있어요**
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[08-01_JDBC와_커넥션_풀|08-01 JDBC와 커넥션 풀]], [[01-02_스프링_속_디자인_패턴|01-02 템플릿 메서드·콜백 패턴]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: 커넥션 얻기 · Statement 만들기 · 예외 변환 · 자원 닫기처럼 **매번 똑같은 일**은 템플릿이 하고, 우리는 **SQL과 결과를 객체로 바꾸는 한 줄**(콜백)만 써요. 새 코드라면 `JdbcClient`가 첫 선택이에요.

🗺 **지금 어디쯤?** `데이터` › `08 JDBC와 트랜잭션` › **JdbcTemplate과 JdbcClient** — 앞 장에서 커넥션 풀과 순수 JDBC를 봤어요. 이 장에서는 그 위의 반복 코드를 없애는 스프링 JDBC API를 보고, 다음 장에서는 이 API들이 던지는 `DataAccessException` **예외 추상화**를 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **보일러플레이트(boilerplate)** | 내용과 상관없이 매번 똑같이 써야 하는 **틀 코드** (연결 열기·닫기, try/catch …) |
| **템플릿 콜백 패턴** | 변하지 않는 흐름(템플릿)은 프레임워크가 쥐고, 변하는 부분만 **함수(콜백)로 넘기는** 설계 |
| **`JdbcTemplate`** | 스프링 JDBC의 중심 클래스. SQL을 실행하고 자원 관리·예외 변환을 대신 해요 |
| **`RowMapper<T>`** | `ResultSet`의 **한 행 → 객체 하나**로 바꾸는 콜백. `(rs, rowNum) -> ...` |
| **위치 파라미터 / 이름 파라미터** | SQL의 `?`에 **순서대로** 값을 넣기 / `:name`에 **이름으로** 값을 넣기 |
| **`NamedParameterJdbcTemplate`** | `:name` 문법을 `?`로 바꿔 `JdbcTemplate`에 넘기는 감싸개 |
| **`JdbcClient`** | 6.1에 생긴 **플루언트(메서드 체인) API**. `sql(...).param(...).query(...).list()` |
| **생성 키(generated key)** | INSERT할 때 DB가 만들어 준 값(자동 증가 id 등) |
| **배치(batch)** | 여러 SQL을 **한 번에 묶어** DB에 보내 왕복 횟수를 줄이는 것 |
| **fetch size** | 드라이버가 DB에서 결과를 **몇 행씩 끊어** 가져올지 정하는 힌트 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**에서 메뉴 하나를 조회하는 메서드를 순수 JDBC로 쓰면 이래요(08-01의 정답 코드예요).

```java
public Optional<Menu> findByName(String name) {
    String sql = "select id, name, price from menu where name = ?";
    try (Connection con = dataSource.getConnection();               // ① 커넥션
         PreparedStatement ps = con.prepareStatement(sql)) {        // ② Statement
        ps.setString(1, name);                                      // ③ 파라미터
        try (ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) return Optional.empty();
            return Optional.of(new Menu(rs.getLong("id"),           // ④ 행 → 객체 (진짜 일)
                    rs.getString("name"), rs.getInt("price")));
        }
    } catch (SQLException e) {                                      // ⑤ 예외 처리
        throw new IllegalStateException("메뉴 조회 실패", e);
    }
}
```

**진짜 일은 ④ 한 줄**이에요. 나머지는 메서드마다 복사돼요. 리포지토리 메서드가 50개면 같은 틀이 50번 반복돼요.

1. **실수 위험** — 하나라도 `try-with-resources`를 빼먹으면 커넥션 누수예요(08-01 함정 1).
2. **트랜잭션과 따로 논다** — `dataSource.getConnection()`은 매번 풀에서 **다른** 커넥션을 줄 수 있어요. 서비스가 시작한 트랜잭션 안에 있어도 이 코드는 그 트랜잭션의 커넥션을 쓰지 못해요.
3. **예외가 쓸모없다** — `SQLException`은 체크 예외라 계속 잡아야 하고, 원인(중복 키? 락 타임아웃?)은 DB마다 다른 숫자 코드로만 알려 줘요.
4. **읽기 힘들다** — 비즈니스 의도("이름으로 메뉴 찾기")가 틀 코드에 묻혀요.

**해결 아이디어**: 틀(①②③⑤ + 닫기)은 **한 곳**에 두고, 메서드마다 다른 부분(SQL, 파라미터, ④)만 넘기자. 이게 [[01-02_스프링_속_디자인_패턴|템플릿 콜백 패턴]]이고, 스프링은 2004년 1.0부터 `JdbcTemplate`으로 이걸 제공했어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 바리스타(우리 코드)가 원두 창고(DB)에서 원두를 가져올 때마다 **창고 열쇠 받기 → 문 열기 → 출입 기록 → 문 잠그기 → 열쇠 반납**을 직접 하면 지쳐요. 그래서 카페에는 **창고 담당 직원**(`JdbcTemplate`)이 있어요. 바리스타는 **주문서**(SQL)와 **"꺼낸 원두를 이 통에 담아 줘"라는 메모**(RowMapper)만 건네요. 열쇠·기록·잠금은 담당 직원이 매번 똑같이, 빠짐없이 해요.
>
> 주문서 양식도 고를 수 있어요. "1번 칸에 원두 이름, 2번 칸에 수량"(위치 파라미터 `?`)도 되고, "원두 이름: ○○, 수량: ○○"(이름 파라미터 `:name`)도 돼요. 최신 양식(`JdbcClient`)은 한 장에 위에서 아래로 쭉 채우면 끝나는 **체크리스트형**이에요.
>
> **비유와 실제가 다른 점**: 창고 담당 직원은 한 명이 **모든 바리스타의 요청을 동시에** 받아도 섞이지 않아요(`JdbcTemplate`은 스레드 안전해서 빈 하나를 공유해요). 그리고 담당 직원은 "지금 진행 중인 주문 영수증(트랜잭션)이 있으면 그 영수증의 열쇠를 그대로 쓴다"는 규칙을 지켜요 — 이건 비유보다 훨씬 중요한 실제 동작이에요([[08-05_스프링_트랜잭션_추상화|08-05]]).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 템플릿이 대신 하는 일

`JdbcTemplate`의 모든 메서드는 결국 `execute(...)` 하나로 모여요. 그 안의 순서는 이래요.

1. **커넥션 얻기** — `DataSourceUtils.getConnection(dataSource)`. 진행 중인 스프링 트랜잭션이 있으면 **그 커넥션**을, 없으면 풀에서 새로 빌려요.
2. **Statement 만들기** — `PreparedStatement`를 만들고 템플릿 설정(fetch size, max rows, query timeout)을 적용해요.
3. **파라미터 넣기** — 넘겨준 값을 `ps.setObject(...)`로 순서대로 넣어요.
4. **콜백 실행** — 여기서만 우리 코드(RowMapper 등)가 돌아요.
5. **경고 처리** — DB 경고(`SQLWarning`)를 로그로 남기거나(기본) 예외로 바꿔요.
6. **예외 변환** — `SQLException`이 나면 `DataAccessException` 계열의 **언체크 예외**로 바꿔 던져요([[08-03_예외_추상화|08-03]]).
7. **자원 정리** — Statement를 닫고, 커넥션은 `DataSourceUtils.releaseConnection(...)`으로 **트랜잭션 중이면 그대로 두고, 아니면 반납**해요.

```mermaid
flowchart LR
    A["우리 코드<br>SQL + 파라미터 + RowMapper"] --> B["JdbcTemplate#execute"]
    B --> C["① DataSourceUtils.getConnection<br>(트랜잭션 커넥션 재사용)"]
    C --> D["② PreparedStatement 생성<br>+ fetchSize · maxRows · timeout"]
    D --> E["③ 파라미터 바인딩"]
    E --> F["④ 콜백: RowMapper"]
    F --> G["⑤ 경고 처리"]
    G --> H["⑦ Statement 닫기 · 커넥션 release"]
    D -.->|SQLException| X["⑥ DataAccessException으로 변환"]
    E -.->|SQLException| X
    F -.->|SQLException| X
```

### 4.2 콜백 종류 — 결과를 어떻게 받을까

| 콜백 | 받는 것 | 돌려주는 것 | 언제 |
|---|---|---|---|
| `RowMapper<T>` | 한 행 (`rs`, `rowNum`) | 객체 하나 | **대부분**. 행마다 호출돼 `List<T>`가 돼요 |
| `ResultSetExtractor<T>` | `ResultSet` 전체 | 아무 타입 | 여러 행을 하나로 합칠 때(주문 + 주문 항목을 한 객체로) |
| `RowCallbackHandler` | 한 행 | 없음(`void`) | 결과를 메모리에 모으지 않고 바로 처리(파일 쓰기 등) |
| `PreparedStatementSetter` | `PreparedStatement` | 없음 | 파라미터를 직접 넣을 때 |
| `ConnectionCallback<T>` | `Connection` | 아무 타입 | 드라이버 고유 기능이 필요할 때(최후의 수단) |

스프링이 만들어 둔 `RowMapper`도 있어요.

| 기성 RowMapper | 매핑 방식 | 메모 |
|---|---|---|
| `SingleColumnRowMapper` | 첫 컬럼 하나 → `Integer`·`String` 등 | `queryForObject(sql, Integer.class)`가 내부에서 사용 |
| `BeanPropertyRowMapper` | 기본 생성자 + **setter** | 컬럼 `menu_name` ↔ 프로퍼티 `menuName` 자동 변환 |
| `DataClassRowMapper` (5.3) | **생성자 파라미터 이름** (+ setter) | **record**·Kotlin data class에 맞춰요 |
| `SimplePropertyRowMapper` (6.1) | 생성자 → setter → **필드** 순 | `JdbcClient#query(Class)`가 내부에서 사용 |

> [!info]- 💡 잠깐, 자동 매핑은 왜 '편의용'일까?
> `BeanPropertyRowMapper` 계열은 리플렉션으로 컬럼 이름과 프로퍼티를 맞추고, 타입을 변환해요. 편하지만 직접 쓴 람다 `RowMapper`보다 느리고, 컬럼 이름이 바뀌면 **조용히 null**이 들어갈 수 있어요. `DataClassRowMapper` 자바독도 "convenience rather than high performance — 최고 성능이 필요하면 직접 `RowMapper`를 쓰라"고 적어 둬요. 수만 행을 읽는 조회나 핵심 경로에서는 람다 `RowMapper`를 권해요.

### 4.3 세 가지 API는 어떤 관계일까

```mermaid
flowchart TB
    JC["JdbcClient (6.1)<br>플루언트 API · 위치/이름 파라미터 모두"] -->|내부에서 사용| NP["NamedParameterJdbcTemplate (2.0)<br>:name → ? 변환 · IN 절 펼치기"]
    NP -->|감싸서 위임| JT["JdbcTemplate (1.0)<br>실행 · 자원 관리 · 예외 변환"]
    SI["SimpleJdbcInsert (2.5)<br>메타데이터로 INSERT 생성"] --> JT
    JT --> DS[("DataSource")]
```

- **`JdbcTemplate`** — 바닥. 위치 파라미터(`?`), 배치, 저수준 콜백까지 전부 돼요.
- **`NamedParameterJdbcTemplate`** — `:name`을 파싱해 `?`로 바꾸고 값을 순서대로 펼쳐서 `JdbcTemplate`에 넘겨요. `List`를 넣으면 `in (:names)`가 `in (?, ?)`로 **자동으로 펼쳐져요**.
- **`JdbcClient`** — 위 둘을 감싼 **한 줄짜리 문법**. `param(...)`·`paramSource(record)`·`query(Menu.class)`·`optional()`처럼 읽히는 대로 쓰면 돼요. 단, **배치 API는 없어서** 대량 INSERT는 `JdbcTemplate`·`NamedParameterJdbcTemplate`의 `batchUpdate`를 써요.

Spring Boot는 `DataSource`가 하나면 `JdbcTemplate` → `NamedParameterJdbcTemplate` → `JdbcClient` 빈을 **차례로** 자동 등록해요. 그래서 셋 다 생성자로 주입받기만 하면 돼요.

### 4.4 결과 개수의 약속 — 0개, 1개, 여러 개

| 호출 | 0행 | 1행 | 2행 이상 |
|---|---|---|---|
| `jdbcTemplate.query(...)` | 빈 `List` | 1개 `List` | n개 `List` |
| `jdbcTemplate.queryForObject(...)` | ❌ `EmptyResultDataAccessException` | 값 | ❌ `IncorrectResultSizeDataAccessException` |
| `jdbcClient...single()` | ❌ 예외 | 값 (6.2부터 `null`도 거부) | ❌ 예외 |
| `jdbcClient...optional()` | `Optional.empty()` | `Optional.of(값)` | ❌ 예외 |
| `jdbcClient...list()` / `set()` / `stream()` | 빈 컬렉션 | … | … |

"없을 수도 있는" 조회에 `queryForObject`를 쓰면 예외를 흐름 제어로 쓰게 돼요. **`JdbcClient#optional()`이나** `query(...)` 후 `stream().findFirst()`가 의도를 정확히 드러내요.

---

## 5. 🟡 코드로 보기

> 5.1~5.4는 `spring-jdbc` + H2만으로 실행되는 하나의 프로그램을 나눠 보여 줘요(출력은 Framework 7.0.9 · H2 2.4.240 · JDK 21 실행 결과). 테이블은 아래 `schema.sql`이에요. `import`는 `org.springframework.jdbc.core.*`, `.namedparam.*`, `.simple.*` 등이며 생략했어요.

```sql
-- src/main/resources/schema.sql
create table menu (
    id    bigint generated by default as identity primary key,
    name  varchar(50) not null unique,
    price int not null
);
```

### 5.1 `JdbcTemplate` — 갱신 · 생성 키 · 배치 · 조회

```java
public record Menu(Long id, String name, int price) {}

EmbeddedDatabase ds = new EmbeddedDatabaseBuilder()               // ① 테스트용 내장 DB
        .setType(EmbeddedDatabaseType.H2)
        .addScript("classpath:schema.sql").build();
JdbcTemplate jdbc = new JdbcTemplate(ds);                          // ② 한 번 만들어 공유

var keyHolder = new GeneratedKeyHolder();                          // ③ 생성 키 받기
jdbc.update(con -> {
    var ps = con.prepareStatement("insert into menu(name, price) values (?, ?)", new String[] {"id"});
    ps.setString(1, "아메리카노");
    ps.setInt(2, 4500);
    return ps;
}, keyHolder);
System.out.println("생성된 id = " + keyHolder.getKey());

List<Object[]> rows = List.of(new Object[] {"라떼", 5000},        // ④ 배치: 3건을 한 번에
        new Object[] {"모카", 5500}, new Object[] {"콜드브루", 4800});
int[] counts = jdbc.batchUpdate("insert into menu(name, price) values (?, ?)", rows);
System.out.println("배치 결과 = " + Arrays.toString(counts));

Integer count = jdbc.queryForObject("select count(*) from menu", Integer.class);   // ⑤ 단일 값
System.out.println("메뉴 수 = " + count);

List<String> names = jdbc.query("select name from menu where price >= ? order by price",
        (rs, rowNum) -> rowNum + ":" + rs.getString("name"), 5000);              // ⑥ 람다 RowMapper
System.out.println(names);

List<Menu> menus = jdbc.query("select id, name, price from menu order by id",
        new DataClassRowMapper<>(Menu.class));                                   // ⑦ record 매핑
System.out.println(menus.get(0));

try {
    jdbc.queryForObject("select price from menu where name = ?", Integer.class, "녹차");  // ⑧ 0행
} catch (EmptyResultDataAccessException e) {
    System.out.println("예외: " + e.getClass().getSimpleName() + " - " + e.getMessage());
}
// 출력:
// 생성된 id = 1
// 배치 결과 = [1, 1, 1]
// 메뉴 수 = 4
// [0:라떼, 1:모카]
// Menu[id=1, name=아메리카노, price=4500]
// 예외: EmptyResultDataAccessException - Incorrect result size: expected 1, actual 0
```

① `EmbeddedDatabaseBuilder`는 스프링이 주는 내장 DB 도우미예요. 스크립트로 스키마를 만들어요.
② `JdbcTemplate`은 **스레드 안전**해요. 설정이 끝난 뒤에는 상태가 바뀌지 않아서, 빈 하나를 모든 스레드가 공유해요. 메서드마다 `new` 하지 마세요.
③ `PreparedStatementCreator` 람다로 `Statement`를 직접 만들면서 생성 키 컬럼을 지정했어요. 컬럼 이름 배열 대신 `Statement.RETURN_GENERATED_KEYS`도 돼요.
④ `batchUpdate`는 `addBatch()`를 여러 번 한 뒤 `executeBatch()` **한 번**으로 보내요. 결과 배열은 SQL마다 바뀐 행 수예요. 드라이버에 따라 `-2`(`Statement.SUCCESS_NO_INFO`, "성공했지만 개수는 모름")가 올 수 있어요.
⑤ 단일 컬럼·단일 행은 타입만 넘기면 `SingleColumnRowMapper`가 변환해요.
⑥ 파라미터는 **마지막 가변 인자**로 넘겨요. `Object[]`를 받는 옛 시그니처는 5.3부터 `@Deprecated`예요.
⑦ `DataClassRowMapper`는 record의 생성자 파라미터 이름(`id`, `name`, `price`)과 컬럼 이름을 맞춰요.
⑧ `queryForObject`는 **정확히 1행**을 약속해요. 0행이면 예외예요(4.4).

### 5.2 `NamedParameterJdbcTemplate` — 이름 파라미터와 IN 절

```java
var named = new NamedParameterJdbcTemplate(ds);
var params = new MapSqlParameterSource("names", List.of("라떼", "모카"))   // ① 리스트를 그대로
        .addValue("min", 5000);
List<Integer> prices = named.queryForList(
        "select price from menu where name in (:names) and price >= :min order by price",  // ② 이름으로
        params, Integer.class);
System.out.println("IN 절 결과 = " + prices);
// 출력:
// IN 절 결과 = [5000, 5500]
```

① `List`를 넘기면 `in (:names)`가 실행 직전에 `in (?, ?)`로 펼쳐져요. 순수 JDBC에서는 `?` 개수를 직접 맞춰 SQL을 조립해야 해서 실수가 잦았어요.
② 파라미터가 5개만 넘어가도 `?`의 순서를 맞추기 어려워요. 이름 파라미터는 순서가 바뀌어도 안전하고, 같은 이름을 여러 번 써도 돼요.

`MapSqlParameterSource` 말고도 `BeanPropertySqlParameterSource`(getter), `SimplePropertySqlParameterSource`(6.1, record 접근자·필드)로 **객체를 그대로** 파라미터로 넘길 수 있어요.

### 5.3 `JdbcClient` — 한 줄로 읽히는 SQL

```java
JdbcClient client = JdbcClient.create(ds);                    // Boot에서는 주입받아요

Optional<Menu> latte = client.sql("select id, name, price from menu where name = :name")
        .param("name", "라떼")                                  // ① 이름 파라미터
        .query(Menu.class)                                      // ② 클래스만 주면 매핑
        .optional();                                            // ③ 0행이면 empty
System.out.println("JdbcClient = " + latte.orElseThrow());

Optional<Menu> tea = client.sql("select id, name, price from menu where name = ?")
        .param("녹차")                                          // ④ 위치 파라미터도 OK
        .query(Menu.class).optional();
System.out.println("없는 메뉴 = " + tea);

int updated = client.sql("update menu set price = price + :delta where price < :limit")
        .paramSource(Map.of("delta", 300, "limit", 5000))       // ⑤ Map 또는 객체(record)
        .update();
System.out.println("인상된 메뉴 수 = " + updated);

List<Menu> top2 = client.sql("select id, name, price from menu order by price desc")
        .withMaxRows(2).withQueryTimeout(3)                     // ⑥ 7.0: 이 문장에만 적용
        .query(Menu.class).list();
System.out.println("상위 2개 = " + top2);
// 출력:
// JdbcClient = Menu[id=2, name=라떼, price=5000]
// 없는 메뉴 = Optional.empty
// 인상된 메뉴 수 = 2
// 상위 2개 = [Menu[id=3, name=모카, price=5500], Menu[id=4, name=콜드브루, price=5100]]
```

① ④ 한 문장 안에서는 이름 파라미터와 위치 파라미터 중 **하나만** 써야 해요(7장 함정 2).
② `query(Class)`는 대상이 단순 타입(`Integer`, `String` …)이면 `SingleColumnRowMapper`, 아니면 `SimplePropertyRowMapper`를 만들어 **클래스별로 캐시**해요. 매핑을 직접 하고 싶으면 `query((rs, n) -> ...)`로 `RowMapper`를 넘기면 돼요.
③ `optional()`·`single()`·`list()`·`set()`·`stream()` 중 결과 개수의 의도에 맞는 걸 골라요.
⑤ `paramSource(menu)`처럼 record를 넘기면 접근자 이름이 파라미터 이름이 돼요(`:name`, `:price`). INSERT·UPDATE가 짧아져요.
⑥ 7.0에서 생긴 문장 단위 설정이에요. `withFetchSize(500)`도 있어요. `JdbcClient` 전체 기본값은 Boot의 `spring.jdbc.template.*`(아래 5.5)로 정해요.

### 5.4 `SimpleJdbcInsert` — INSERT 문을 안 쓰는 INSERT

```java
var insert = new SimpleJdbcInsert(ds)
        .withTableName("menu")                              // ① 테이블만 알려 주면
        .usingGeneratedKeyColumns("id");                    // ② 생성 키 컬럼 지정
Number id = insert.executeAndReturnKey(Map.of("name", "녹차라떼", "price", 5200));
System.out.println("SimpleJdbcInsert id = " + id);
// 출력:
// SimpleJdbcInsert id = 5
```

① 처음 실행할 때 JDBC 메타데이터로 테이블의 컬럼 목록을 읽어 INSERT 문을 **스스로 만들고** 재사용해요.
② 생성 키를 바로 돌려받아요. `executeBatch(SqlParameterSource...)`로 배치 INSERT도 돼요. 컬럼이 많은 테이블에서 INSERT 문 오타를 없애 줘요. 단, 메타데이터를 못 읽는 권한·DB에서는 `usingColumns(...)`로 컬럼을 직접 지정해요.

### 5.5 실무 예제 — Spring Café 메뉴 리포지토리 (Boot)

```java
@Repository
public class MenuRepository {
    private final JdbcClient jdbc;
    private final NamedParameterJdbcTemplate named;              // ① 배치용

    public MenuRepository(JdbcClient jdbc, NamedParameterJdbcTemplate named) {
        this.jdbc = jdbc;
        this.named = named;
    }

    private static final RowMapper<Menu> MENU = (rs, n) ->       // ② 핵심 경로는 직접 매핑
            new Menu(rs.getLong("id"), rs.getString("name"), rs.getInt("price"));

    public Optional<Menu> findByName(String name) {
        return jdbc.sql("select id, name, price from menu where name = :name")
                .param("name", name)
                .query(MENU)
                .optional();
    }

    public List<Menu> findByPriceBetween(int min, int max) {
        return jdbc.sql("""
                select id, name, price from menu
                where price between :min and :max
                order by price
                """)                                             // ③ 텍스트 블록으로 SQL을 읽기 좋게
                .param("min", min).param("max", max)
                .query(MENU)
                .list();
    }

    public long save(Menu menu) {
        var keyHolder = new GeneratedKeyHolder();
        jdbc.sql("insert into menu(name, price) values (:name, :price)")
                .paramSource(menu)                               // ④ record 접근자 → :name, :price
                .update(keyHolder, "id");
        return keyHolder.getKeyAs(Long.class);
    }

    public int[] saveAll(List<Menu> menus) {                     // ⑤ 대량은 batchUpdate
        SqlParameterSource[] batch = menus.stream()
                .map(SimplePropertySqlParameterSource::new)
                .toArray(SqlParameterSource[]::new);
        return named.batchUpdate("insert into menu(name, price) values (:name, :price)", batch);
    }

    public void exportAll(Consumer<Menu> sink) {                 // ⑥ 큰 결과는 스트림 + fetch size
        try (Stream<Menu> stream = jdbc.sql("select id, name, price from menu")
                .withFetchSize(1_000)
                .query(MENU).stream()) {
            stream.forEach(sink);
        }
    }
}
```

```yaml
spring:
  jdbc:
    template:
      fetch-size: 100          # ⑦ JdbcTemplate(→ JdbcClient) 기본값
      query-timeout: 5s
      max-rows: 10000          # 실수로 전체 테이블을 메모리에 올리는 일 방지
```

① `JdbcClient`에 배치 API가 없어서 배치만 `NamedParameterJdbcTemplate`을 같이 주입받았어요. 둘은 같은 `JdbcTemplate`을 공유해요.
② 매일 수천 번 도는 조회는 리플렉션 매핑 대신 상수 `RowMapper`로 둬요. 재사용되고, 컬럼 이름이 바뀌면 **즉시** 예외가 나요.
③ 자바 텍스트 블록(`"""`)은 SQL을 줄바꿈 그대로 쓸 수 있어 리뷰가 쉬워요.
④ `update(keyHolder, "id")`는 생성 키 컬럼을 지정하는 오버로드예요.
⑤ MySQL Connector/J는 URL에 `rewriteBatchedStatements=true`가 있어야 배치 INSERT를 **한 문장으로 다시 써서** 진짜로 빨라져요. PostgreSQL 드라이버는 `reWriteBatchedInserts=true`예요. 이 옵션이 없으면 배치여도 문장 수만큼 실행돼요.
⑥ `stream()`은 행을 **필요할 때마다** 읽어서 메모리를 아껴요. 대신 스트림을 닫을 때까지 커넥션과 `ResultSet`이 열려 있으니 **반드시 `try-with-resources`로** 닫아요.
⑦ Boot의 `spring.jdbc.template.*`는 자동 구성된 `JdbcTemplate`에 적용되고, `JdbcClient`는 그 템플릿을 감싸므로 같은 기본값을 따라요.

> [!example] 🧪 직접 해보기
> 1. 5.1에서 `jdbc.queryForObject("select price from menu where price > ?", Integer.class, 4000)`을 실행해 보세요. 4행이 나오니 `IncorrectResultSizeDataAccessException: Incorrect result size: expected 1, actual 4`가 나요.
> 2. 5.3의 `client.sql("... where name = :name and price > ?").param("name", "라떼").param(4000)`을 실행하면? `IllegalStateException: Configure either named or indexed parameters, not both`예요.
> 3. Boot 앱에서 `logging.level.org.springframework.jdbc.core=DEBUG`를 켜면 `Executing prepared SQL statement [select ...]`처럼 실제 실행 SQL이 찍혀요. 파라미터 값까지 보려면 `TRACE`예요(운영에서는 개인정보 노출에 주의).

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`JdbcTemplate`은 요청마다 `new` 해서 써야 안전하다"
> **왜 그렇게 생각하기 쉬울까?** 커넥션·Statement처럼 상태를 가진 JDBC 객체를 감싸니까요.
> ✅ **사실**: 레퍼런스는 "`JdbcTemplate` 인스턴스는 한 번 설정되면 **스레드 안전**하다"고 해요. 커넥션은 호출마다 `DataSourceUtils`로 얻고 반납하므로 템플릿 자체에는 요청별 상태가 없어요. 빈 하나로 공유하는 게 정석이고, 요청마다 만들면 `NamedParameterJdbcTemplate`의 SQL 파싱 캐시(기본 256개) 같은 이점도 잃어요.

> [!failure] ❌ 오해 2: "`JdbcTemplate`으로 조회하면 트랜잭션과 상관없이 매번 새 커넥션을 쓴다"
> **왜 그렇게 생각하기 쉬울까?** 코드에 `getConnection()`이 안 보이니 어떤 커넥션을 쓰는지 알 수 없어서요.
> ✅ **사실**: 템플릿은 `DataSourceUtils.getConnection()`으로 커넥션을 얻어요. 이 메서드는 현재 스레드에 스프링 트랜잭션이 묶어 둔 커넥션이 있으면 **그것을** 돌려줘요. 그래서 `@Transactional` 서비스 안의 `JdbcTemplate`·`JdbcClient` 호출은 모두 한 커넥션, 한 트랜잭션에 참여해요. 반대로 5.5 이전의 순수 JDBC처럼 `dataSource.getConnection()`을 직접 부르면 참여하지 **못해요**. 원리는 [[08-05_스프링_트랜잭션_추상화|08-05]]에서 해부해요.

> [!failure] ❌ 오해 3: "`JdbcClient`가 나왔으니 `JdbcTemplate`은 deprecated다"
> **왜 그렇게 생각하기 쉬울까?** `RestTemplate`이 `RestClient`에 밀려 deprecated 예정인 흐름과 닮아 보여서요.
> ✅ **사실**: `JdbcClient`는 `JdbcTemplate`·`NamedParameterJdbcTemplate`을 **내부에서 사용하는** 위층 API예요. 템플릿은 deprecated가 아니고, 배치·저수준 콜백·`SimpleJdbcInsert`처럼 `JdbcClient`가 다루지 않는 일은 여전히 템플릿 몫이에요. 레퍼런스도 "일반 쿼리·갱신은 `JdbcClient`, 배치나 저장 프로시저 같은 복잡한 작업은 템플릿이나 `SimpleJdbcInsert`·`SimpleJdbcCall`"로 나눠 안내해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: "없을 수도 있는" 조회에 `queryForObject`
> **증상**: 쿠폰 코드를 조회하는 API가 없는 코드를 넣으면 500 에러를 내요. 로그에는 `EmptyResultDataAccessException`.
> **원인**: `queryForObject`·`single()`은 정확히 1행을 **강제**해요. 0행은 정상 흐름이 아니라 예외로 취급돼요.
> **해결**: 없을 수 있으면 `JdbcClient...optional()`을 쓰고, 서비스에서 `Optional`로 404를 만들어요. 템플릿만 쓴다면 `query(...)`로 리스트를 받은 뒤 `DataAccessUtils.optionalResult(list)`를 써요.

> [!warning] ⚠️ 함정 2: 위치 파라미터와 이름 파라미터를 섞기 · 순서 실수
> **증상**: `IllegalStateException: Configure either named or indexed parameters, not both`, 또는 예외는 없는데 **가격과 재고가 뒤바뀐** 데이터가 저장돼요.
> **원인**: `JdbcClient`는 한 문장에 한 방식만 허용해요. 위치 파라미터는 `?`가 많아지면 순서를 틀리기 쉽고, 타입이 같으면(`int`, `int`) 컴파일러도 못 잡아요.
> **해결**: 파라미터가 3개를 넘으면 **이름 파라미터**로 통일해요. record를 `paramSource(...)`로 넘기면 이름도 코드와 맞춰져요.

> [!warning] ⚠️ 함정 3: `stream()`을 닫지 않아 커넥션 누수
> **증상**: 엑셀 내보내기 기능을 쓸 때마다 풀의 `active`가 1씩 올라가고 내려오지 않아요.
> **원인**: `stream()`은 지연 조회라서, 스트림이 닫힐 때까지 `ResultSet`·Statement·커넥션을 붙잡아요. 트랜잭션 밖에서 닫지 않으면 그대로 누수예요.
> **해결**: `try (Stream<Menu> s = ....stream()) { ... }`로 반드시 닫아요. 끝까지 다 읽을 거라면 차라리 `RowCallbackHandler`(`query(rch)`)가 자원 관리를 템플릿에 맡길 수 있어 안전해요.

> [!warning] ⚠️ 함정 4: 문자열 연결로 SQL 조립 — 정렬 컬럼도 예외 아님
> **증상**: 보안 점검에서 `?sort=price;drop table menu` 같은 요청이 SQL 오류를 일으킨다는 지적을 받았어요.
> **원인**: 값은 파라미터로 넣었지만, `order by " + sort`처럼 **식별자(컬럼·정렬 방향)를** 문자열로 붙였어요. 식별자는 `?`로 바인딩할 수 없어요.
> **해결**: 정렬 컬럼은 **허용 목록(enum·Map)에서만** 골라 붙여요. `Map.of("price", "price", "name", "name").get(sort)`처럼요. 동적 조건이 많아지면 jOOQ·Querydsl([[08-16_데이터_접근_기술_선택|08-16]])을 검토해요.

**베스트 프랙티스**

- **새 코드의 기본은 `JdbcClient`** — 읽히는 순서대로 쓰고, 결과 개수 의도를 `optional`/`single`/`list`로 드러내요.
- **배치·저수준은 템플릿** — `batchUpdate`, `SimpleJdbcInsert`, `ResultSetExtractor`가 필요하면 템플릿을 같이 주입받아요.
- **RowMapper는 상수로** — 자주 쓰는 매핑은 `static final RowMapper`로 한 곳에. 리플렉션 매핑은 관리 화면 같은 비핵심 경로에.
- **큰 결과는 메모리에 다 올리지 않기** — `max-rows`로 안전망을 두고, 정말 큰 내보내기는 `stream()`(닫기 필수)이나 `RowCallbackHandler`로.
- **SQL은 텍스트 블록 + 이름 파라미터** — 리뷰하는 사람이 SQL을 SQL처럼 읽을 수 있게 해요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Framework 7.0.9 · Boot 4.1.1 소스**로 템플릿과 클라이언트의 속을 따라가 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — `JdbcTemplate#execute(PreparedStatementCreator, PreparedStatementCallback, boolean)` (펼치기)
> 모든 `query`·`update`가 결국 이 메서드로 와요(정적 SQL은 같은 모양의 `execute(StatementCallback, boolean)`).
> ```java
> Connection con = DataSourceUtils.getConnection(obtainDataSource());   // 트랜잭션 커넥션 우선
> PreparedStatement ps = null;
> try {
>     ps = psc.createPreparedStatement(con);
>     applyStatementSettings(ps);            // fetchSize · maxRows · queryTimeout(트랜잭션 남은 시간 고려)
>     T result = action.doInPreparedStatement(ps);
>     handleWarnings(ps);                    // 기본 ignoreWarnings=true → 경고는 DEBUG 로그
>     return result;
> }
> catch (SQLException ex) {
>     // Release Connection early, to avoid potential connection pool deadlock
>     // in the case when the exception translator hasn't been initialized yet.
>     ...
>     JdbcUtils.closeStatement(ps);
>     DataSourceUtils.releaseConnection(con, getDataSource());
>     con = null;
>     throw translateException("PreparedStatementCallback", sql, ex);   // → DataAccessException
> }
> finally {
>     if (closeResources) { JdbcUtils.closeStatement(ps); DataSourceUtils.releaseConnection(con, getDataSource()); }
> }
> ```
> - 주석의 의도가 흥미로워요. 예외 변환기(`SQLErrorCodeSQLExceptionTranslator`)는 처음 쓸 때 DB 메타데이터를 읽으려고 **커넥션을 하나 더** 빌릴 수 있어요. 커넥션을 먼저 반납하지 않으면 풀이 1개일 때 스스로 데드락에 빠지니, **반납 후 변환**해요.
> - `closeResources = false`는 `queryForStream()`(=`JdbcClient#stream()`)용이에요. 스트림의 `onClose`에서 자원을 닫아요. 함정 3의 근거예요.
> - `queryForObject(...)`는 `query(..., new RowMapperResultSetExtractor<>(rowMapper, 1))` 후 `DataAccessUtils.nullableSingleResult(results)`로 0행/2행 이상을 예외로 바꿔요.
>
> 📁 `spring-jdbc/.../core/JdbcTemplate.java`, `.../core/RowMapperResultSetExtractor.java`, `spring-tx/.../dao/support/DataAccessUtils.java`

> [!info]- 🔬 소스 코드로 확인 2 — `:name`이 `?`가 되기까지 (펼치기)
> - `NamedParameterJdbcTemplate`은 `ConcurrentLruCache<String, ParsedSql>`(`DEFAULT_CACHE_LIMIT = 256`)에 **SQL 파싱 결과**를 캐시해요. 파싱은 `NamedParameterUtils.parseSqlStatement()`가 따옴표·주석·`::`(PostgreSQL 캐스트)를 건너뛰며 `:name`, `&name`, `:{name}` 위치를 기록해요.
> - 실행 직전 `NamedParameterUtils.substituteNamedParameters(parsedSql, paramSource)`가 `?`로 치환해요. 값이 `Iterable`·배열이면 원소 수만큼 `?, ?, ?`로 **펼치고**, `Object[]` 원소는 `(?, ?)` 튜플로 펼쳐요(`where (a, b) in (:pairs)`).
> - 그다음 `PreparedStatementCreatorFactory`로 위치 파라미터 버전의 `PreparedStatementCreator`를 만들어 내부 `JdbcTemplate`에 넘겨요. 결국 **실행은 전부 `JdbcTemplate`이에요**.
>
> 📁 `spring-jdbc/.../core/namedparam/NamedParameterJdbcTemplate.java`, `.../NamedParameterUtils.java`, `.../core/PreparedStatementCreatorFactory.java`

> [!info]- 🔬 소스 코드로 확인 3 — `DefaultJdbcClient`의 구조 (펼치기)
> - `JdbcClient.create(dataSource)` → `new DefaultJdbcClient(dataSource)` → 내부에 `new NamedParameterJdbcTemplate(new JdbcTemplate(dataSource))`. Boot의 `JdbcClientAutoConfiguration`은 `@ConditionalOnSingleCandidate(NamedParameterJdbcTemplate.class)` + `@ConditionalOnMissingBean(JdbcClient.class)`로 **자동 구성된 `NamedParameterJdbcTemplate`을 감싸요**(`JdbcClient.create(jdbcTemplate)`).
> - `sql(...)`마다 `DefaultStatementSpec`이 새로 만들어져 위치 파라미터(`List`)와 이름 파라미터(`MapSqlParameterSource`)를 따로 모아요. 실행 시 `useNamedParams()`가 둘 다 있으면 `"Configure either named or indexed parameters, not both"`를 던져요.
> - `paramSource(Object)`: `Map`이면 `MapSqlParameterSource`, 아니면 `SimplePropertySqlParameterSource`(record 접근자 → 필드 순으로 값 탐색).
> - `query(Class)`: `rowMapperCache.computeIfAbsent(mappedClass, …)` — 단순 타입이면 `SingleColumnRowMapper`, 아니면 `SimplePropertyRowMapper`. 7.0의 `create(NamedParameterJdbcOperations, ConversionService)`로 변환 서비스를 바꿀 수 있어요.
> - 7.0의 `withFetchSize`·`withMaxRows`·`withQueryTimeout`은 `enforceCustomTemplate()`이 원래 템플릿을 **복사한 `JdbcTemplate`**(`new JdbcTemplate(original)`, 7.0 복사 생성자)과, 파싱 캐시를 공유하는 `NamedParameterJdbcTemplate(original, customTemplate)`(7.0)를 만들어 **그 문장에만** 적용해요. 공유 빈의 설정은 바뀌지 않아요.
>
> 📁 `spring-jdbc/.../core/simple/JdbcClient.java`, `.../DefaultJdbcClient.java`, `.../core/SimplePropertyRowMapper.java`, `spring-boot-jdbc/.../autoconfigure/JdbcClientAutoConfiguration.java`, `.../JdbcTemplateConfiguration.java`, `.../JdbcProperties.java`

> [!info]- 🔬 설계 의도 — 왜 '템플릿'이고, 왜 이제 '클라이언트'일까 (펼치기)
> - Rod Johnson이 2002년 책 *Expert One-on-One J2EE Design and Development*의 예제 코드에서 보인 `JdbcTemplate`이 스프링의 출발점 중 하나예요. 핵심 아이디어는 "자원 관리와 예외 처리는 **프레임워크의 책임**, SQL과 매핑만 **애플리케이션의 책임**"이라는 역할 분리예요. 같은 패턴이 `TransactionTemplate`, `RestTemplate`, `JmsTemplate`으로 퍼졌어요.
> - 템플릿은 메서드 오버로드가 수십 개로 늘어나는 문제가 있었어요(`query`만 20개 넘게). 자바 8 람다·자바 16 record 이후에는 **빌더형 체인**이 더 자연스러워졌고, 6.1의 `JdbcClient`·`RestClient`가 같은 시기에 나온 이유예요. 다만 JDBC 쪽은 템플릿을 **대체하지 않고 감싸는** 방식을 택해, 기존 설정·예외 변환·트랜잭션 연동을 그대로 물려받아요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Spring 1.0 (2004) | `JdbcTemplate`, `RowMapper`, `DataAccessException` | 템플릿 콜백 패턴의 시작 |
> | Spring 2.0 | `NamedParameterJdbcTemplate` | `:name` 파라미터 |
> | Spring 2.5 | `SimpleJdbcInsert`·`SimpleJdbcCall`, `SimpleJdbcTemplate`(제네릭) | 메타데이터 기반 INSERT. `SimpleJdbcTemplate`은 3.1에 deprecated, 4.1에 제거 |
> | Spring 3.x | `JdbcTemplate`에 가변 인자·제네릭 흡수 | 템플릿 통합 |
> | Spring 5.3 | `queryForStream`, `DataClassRowMapper`, `Object[]` 파라미터 오버로드 `@Deprecated` | 지연 스트림 조회, record·data class 매핑 |
> | **Spring 6.1** (2023) | **`JdbcClient`**, `SimplePropertyRowMapper`, `SimplePropertySqlParameterSource` | 플루언트 API |
> | Spring 6.2 | `single()`/`singleValue()`가 `null` 결과 거부, `optionalValue()` | 계약 강화 |
> | **Spring 7.0** | `withFetchSize`·`withMaxRows`·`withQueryTimeout`, `JdbcClient.create(..., ConversionService)`, `JdbcTemplate` 복사 생성자, JSpecify 널 계약 | 문장 단위 설정 |
> | Spring Boot 3.2 | `JdbcClient` 자동 구성 | 주입만 하면 사용 |
>
> 20년 넘게 **실행 엔진(`JdbcTemplate#execute`)은 그대로**이고, 바뀐 건 그 위의 **표면 API**예요. 그래서 2004년에 배운 동작 원리가 `JdbcClient`에도 그대로 통해요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 템플릿 = 커넥션·Statement·예외 변환·닫기 / 콜백 = SQL·파라미터·`RowMapper`. 우리는 **콜백만** 써요.
> - 커넥션은 `DataSourceUtils`로 얻어 **트랜잭션에 자동 참여**. 템플릿은 스레드 안전 → 빈 하나 공유.
> - `JdbcClient`(내부에서 `NamedParameterJdbcTemplate` → `JdbcTemplate`) — `optional`/`single`/`list`로 결과 개수 의도를 드러내요. 7.0부터 `withFetchSize`·`withMaxRows`·`withQueryTimeout`.
> - 배치는 템플릿의 `batchUpdate`(+ 드라이버 재작성 옵션), INSERT 자동 생성은 `SimpleJdbcInsert`.
> - `queryForObject`는 정확히 1행, `stream()`은 닫기 필수, 파라미터 방식은 하나만.
> - 🔑 **한 문장 암기**: "**틀은 템플릿이, 내용은 콜백이 — 그리고 새 코드는 `JdbcClient`로.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[01-02_스프링_속_디자인_패턴|01-02 템플릿 메서드·콜백]], [[08-01_JDBC와_커넥션_풀|08-01 JDBC와 DataSource]]
- 이 장을 기반으로 하는 개념: [[08-03_예외_추상화|08-03 DataAccessException]] → [[08-05_스프링_트랜잭션_추상화|08-05 DataSourceUtils와 커넥션 동기화]] → [[10-10_Spring_Data_JDBC|10-10 Spring Data JDBC]] → [[08-16_데이터_접근_기술_선택|08-16 기술 선택]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 메뉴 테이블에 아메리카노(4,500)·라떼(5,000)·모카(5,500)가 있어요. 각 줄의 결과(값 또는 예외 이름)는?

```java
// (a)
jdbc.query("select name from menu where price > ?", (rs, n) -> rs.getString(1), 6000);
// (b)
client.sql("select name from menu where price > :p").param("p", 6000).query(String.class).optional();
// (c)
jdbc.queryForObject("select name from menu where price >= ?", String.class, 5000);
// (d)
client.sql("select count(*) from menu where price > ?").param(6000).query(Integer.class).single();
```

> [!success]- 정답과 해설
> - (a) **빈 리스트 `[]`** — `query`는 0행이어도 예외가 없어요.
> - (b) **`Optional.empty`** — `optional()`은 0행을 빈 값으로 표현해요.
> - (c) **`IncorrectResultSizeDataAccessException`** — 라떼·모카 2행이라 "정확히 1행" 약속을 어겨요.
> - (d) **`0`** — `count(*)`는 조건에 맞는 행이 없어도 **값이 0인 1행**을 돌려줘요. 0행과 "0이라는 값"은 달라요.

**문제 2. (버그 찾기)** 이 메서드는 메뉴를 저장할 때 가끔 가격에 재고 수량이 들어가요. 원인과 개선안은?

```java
public void save(String name, int price, int stock, String category) {
    jdbc.update("insert into menu(name, stock, price, category) values (?, ?, ?, ?)",
            name, price, stock, category);
}
```

> [!success]- 정답과 해설
> SQL의 컬럼 순서는 `name, stock, price`인데 인자는 `name, price, stock` 순서예요. 둘 다 `int`라 컴파일러도, DB도 못 잡아요. "가끔"인 이유는 가격과 재고가 비슷한 값일 때 눈치채기 어렵기 때문이에요.
> ```java
> public void save(NewMenu menu) {            // record NewMenu(String name, int price, int stock, String category)
>     client.sql("""
>             insert into menu(name, stock, price, category)
>             values (:name, :stock, :price, :category)
>             """)
>             .paramSource(menu)
>             .update();
> }
> ```
> 이름 파라미터 + record면 **이름이 맞는지**만 보면 돼요.

**문제 3. (설계 선택)** 다음 세 작업에 `JdbcClient` · `JdbcTemplate`(또는 `NamedParameterJdbcTemplate`) · `SimpleJdbcInsert` 중 무엇이 맞을까요?
- (A) 매일 밤 정산 결과 5만 건 INSERT
- (B) 관리자 화면: 메뉴 ID로 메뉴 하나 조회, 없으면 404
- (C) 주문 + 주문 항목을 조인해 `Order` 객체 하나(항목 리스트 포함)로 조립

> [!success]- 정답과 해설
> - (A) **템플릿의 `batchUpdate`** (배치 크기 1,000 정도로 끊어서, 드라이버 재작성 옵션과 함께). `JdbcClient`에는 배치 API가 없어요. 컬럼이 많다면 `SimpleJdbcInsert#executeBatch`도 좋아요. 아주 큰 작업이면 [[18-00_Spring_Batch_개요|Spring Batch]]가 재시작·청크 관리를 해 줘요.
> - (B) **`JdbcClient` + `optional()`** — 결과 개수 의도가 코드에 드러나요.
> - (C) **`ResultSetExtractor`** — 여러 행(주문 항목마다 한 행)을 객체 하나로 합쳐야 해서 행 단위 `RowMapper`로는 부족해요. `JdbcClient`에서도 `query(ResultSetExtractor)`로 쓸 수 있어요. 이런 조립이 많아지면 ORM([[09-01_ORM과_패러다임_불일치|09-01]])이나 MyBatis `resultMap`([[08-15_MyBatis|08-15]])이 편해져요.

---

## 12. 🎤 면접 질문

> [!question]- Q. `JdbcTemplate`은 순수 JDBC의 어떤 문제를 해결하나요?
> 커넥션 획득·Statement 생성·파라미터 바인딩·자원 해제·예외 처리 같은 반복 코드를 템플릿 콜백 패턴으로 프레임워크가 맡고, 개발자는 SQL과 `RowMapper`만 작성하게 합니다. 또 `SQLException`을 언체크 `DataAccessException` 계층으로 변환하고, `DataSourceUtils`로 커넥션을 얻어 스프링 트랜잭션에 자동으로 참여합니다.
>
> ↳ **꼬리 질문**: `JdbcTemplate`은 스레드 안전한가요? → 설정 후에는 요청별 상태가 없어 스레드 안전합니다. 커넥션은 호출마다 얻고 반납하므로 빈 하나를 공유합니다.

> [!question]- Q. `JdbcTemplate`, `NamedParameterJdbcTemplate`, `JdbcClient`는 어떤 관계이고 어떻게 고르나요?
> `JdbcTemplate`이 실행 엔진이고, `NamedParameterJdbcTemplate`은 `:name`을 `?`로 바꾸고 컬렉션을 IN 절로 펼쳐 `JdbcTemplate`에 위임합니다. 6.1의 `JdbcClient`는 이 둘을 감싼 플루언트 API로 위치·이름 파라미터, 클래스 매핑, `optional`·`single`·`list` 같은 결과 의도를 한 줄로 표현합니다. 새 코드의 일반 조회·갱신은 `JdbcClient`, 배치나 `ResultSetExtractor` 같은 저수준 작업은 템플릿을 씁니다.
>
> ↳ **꼬리 질문**: `JdbcClient`로 배치 INSERT를 할 수 있나요? → 7.0 기준 배치 API가 없습니다. `NamedParameterJdbcTemplate#batchUpdate`나 `SimpleJdbcInsert#executeBatch`를 씁니다.

> [!question]- Q. `queryForObject`가 결과가 없을 때 어떻게 동작하고, 어떻게 다뤄야 하나요?
> 정확히 1행을 기대하므로 0행이면 `EmptyResultDataAccessException`, 2행 이상이면 `IncorrectResultSizeDataAccessException`을 던집니다. 결과가 없을 수 있는 조회라면 예외로 흐름을 제어하지 말고 `JdbcClient#optional()`이나 `query()` 후 `DataAccessUtils.optionalResult()`로 `Optional`을 받아 서비스에서 처리합니다.

> [!question]- Q. JDBC 배치는 왜 빠르고, 실무에서 무엇을 확인해야 하나요?
> 여러 SQL을 `addBatch` 후 `executeBatch` 한 번으로 보내 네트워크 왕복을 줄이기 때문입니다. 다만 드라이버마다 실제 동작이 달라서, MySQL은 `rewriteBatchedStatements=true`, PostgreSQL은 `reWriteBatchedInserts=true`가 있어야 다중 값 INSERT로 재작성되어 효과가 큽니다. 너무 큰 배치는 메모리와 락 시간을 키우므로 `batchUpdate(sql, list, batchSize, setter)`로 1,000건 정도씩 끊습니다.
>
> ↳ **꼬리 질문**: 배치 결과 배열에 `-2`가 들어 있으면? → `Statement.SUCCESS_NO_INFO`로, 성공했지만 드라이버가 행 수를 알려 주지 않았다는 뜻입니다.

> [!question]- Q. `JdbcClient#stream()`을 쓸 때 주의할 점은?
> 지연 조회라서 스트림을 닫을 때까지 `ResultSet`·Statement·커넥션이 열려 있습니다. `try-with-resources`로 반드시 닫아야 하고, 큰 결과는 `withFetchSize`로 드라이버가 끊어 가져오게 합니다. 끝까지 처리할 거라면 템플릿이 자원을 관리하는 `RowCallbackHandler`도 대안입니다.

---

## ✅ 셀프 체크

- [ ] 템플릿이 대신 하는 7단계(커넥션 → Statement → 바인딩 → 콜백 → 경고 → 예외 변환 → 정리)를 설명할 수 있다
- [ ] `JdbcTemplate`으로 조회·갱신·생성 키·배치를 쓰고, 람다 `RowMapper`와 `DataClassRowMapper`를 구분해 쓸 수 있다
- [ ] `NamedParameterJdbcTemplate`·`JdbcClient`의 관계를 말하고, 작업에 맞는 API를 고를 수 있다
- [ ] 7.0 문장 단위 설정과 Boot `spring.jdbc.template.*`, `SimpleJdbcInsert`·`batchUpdate`로 대량 처리를 설정할 수 있다
- [ ] 0행 예외·파라미터 혼용·스트림 미종료·식별자 연결 함정을 찾아 고칠 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Using the JDBC Core Classes (JdbcTemplate · NamedParameterJdbcTemplate · JdbcClient)](https://docs.spring.io/spring-framework/reference/data-access/jdbc/core.html) — 확인 2026-11-05
- [Spring Framework Reference — JDBC Batch Operations](https://docs.spring.io/spring-framework/reference/data-access/jdbc/advanced.html) · [Simplifying JDBC Operations with the SimpleJdbc Classes](https://docs.spring.io/spring-framework/reference/data-access/jdbc/simple.html) — 확인 2026-11-05
- [Spring Boot Reference — Using JdbcTemplate · JdbcClient](https://docs.spring.io/spring-boot/reference/data/sql.html#data.sql.jdbc-template) — 확인 2026-11-05
- 소스 대조: `spring-framework` v7.0.9 — `JdbcTemplate#execute`·`queryForObject`·`batchUpdate`, `JdbcOperations`(`@Deprecated(since = "5.3")`), `RowMapperResultSetExtractor`, `DataClassRowMapper`, `SimplePropertyRowMapper`, `NamedParameterJdbcTemplate`(`DEFAULT_CACHE_LIMIT`, 7.0 복사 생성자), `NamedParameterUtils`, `JdbcClient`(`withFetchSize`·`withMaxRows`·`withQueryTimeout` `@since 7.0`), `DefaultJdbcClient#enforceCustomTemplate`·`useNamedParams`·`query(Class)`, `SimpleJdbcInsert`, `DataAccessUtils` / `spring-boot` v4.1.1 — `JdbcTemplateConfiguration`, `NamedParameterJdbcTemplateConfiguration`, `JdbcClientAutoConfiguration`, `JdbcProperties`
- 실행 확인: `JdbcCafe` (Framework 7.0.9 · H2 2.4.240 · JDK 21) — 5.1~5.4의 출력

---

⬅️ 이전: [[08-01_JDBC와_커넥션_풀|08-01 JDBC 기초와 DataSource · 커넥션 풀(HikariCP)]] · 🗺 [[08-00_JDBC와_트랜잭션_개요|파트 지도]] · ➡️ 다음: [[08-03_예외_추상화|08-03 예외 추상화]]
