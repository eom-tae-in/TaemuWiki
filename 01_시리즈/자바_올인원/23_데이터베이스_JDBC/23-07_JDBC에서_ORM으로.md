---
id: "23-07"
title: JDBC에서 ORM으로
part: "[[23-00_데이터베이스_JDBC_지도]]"
level: 3
since: "Spring 1.0 (2004), JPA 1.0 (2006)"
checked_jdk: 25
status: review
prereq: ["[[23-06_배치_처리와_대용량_데이터]]", "[[23-03_PreparedStatement와_SQL_Injection]]", "[[19-05_동적_프록시]]"]
aliases: [ORM, JdbcTemplate, JdbcClient, RowMapper, DataAccessException, 예외 번역, MyBatis, 매퍼, "#{}와 ${}", JPA, Jakarta Persistence, Hibernate, 영속성 컨텍스트, Persistence Context, EntityManager, 1차 캐시, 식별자 지도, 변경 감지, Dirty Checking, 쓰기 지연, flush, 지연 로딩, Lazy Loading, N+1, fetch join, EntityGraph, BatchSize, default_batch_fetch_size, LazyInitializationException, OSIV, open-in-view, jOOQ]
tags: [java/jdbc, level/3, interview]
---

# 23-07. JDBC에서 ORM으로 — 반복은 덜고, 무엇이 숨겨지는지는 알고

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(23-01\~06) JDBC를 맨손으로 다뤘어요. 실무 코드는 대부분 그 위의 도구를 써요: 스프링의 **JdbcTemplate**, SQL을 따로 적는 **MyBatis**, 객체를 저장하듯 쓰는 **JPA/Hibernate**. 이 노트는 각 도구가 JDBC의 무엇을 대신해 주고, 그 대가로 무엇을 숨기는지 봐요.
> **이 노트**에서는 세 도구의 원리를 줄인 실습용 구현(MiniJdbcTemplate·MiniMapper·Session)을 만들어 H2와 진짜 PostgreSQL 16에 붙였어요. 같은 조회가 네 방식 모두 **같은 SQL 한 줄**이 됐고, 중복 키는 H2(오류 코드 23505)와 PostgreSQL(0)에서 똑같이 `DuplicateKeyException`으로 번역됐어요. ORM 세션에서 같은 id를 두 번 찾자 **SQL 1번, 같은 객체**였고, 필드를 바꾸자 `flush()` 때 `UPDATE`가 저절로 나갔어요. 팀 20개의 회원을 지연 로딩으로 세자 **SQL 21번(N+1)**, 늦춘 연결에서 약 90\~100ms였고, 배치 페치는 3번, join fetch는 **1번**(약 10ms)이었어요.
> **다음**은 DB 연동에서 실제로 자주 터지는 함정들이에요: [[23-08_DB_연동_실무_함정|23-08 DB 연동 실무 함정]]
>
> **본편** 약 45분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **JDBC 위의 도구들은 "연결 얻기 → 문장 만들기 → 값 묶기 → 결과 돌기 → 닫기 → 예외 처리"라는 반복을 대신해요. JdbcTemplate은 그 반복만 걷어 내고 SQL과 행 변환은 그대로 맡기고, MyBatis는 SQL을 메서드에 연결해 결과를 객체로 채워 주고, JPA는 SQL 대신 객체를 다루게 해서 **영속성 컨텍스트**가 언제 어떤 SQL을 보낼지 정해요. 위로 갈수록 코드는 짧아지지만 실제로 나가는 SQL이 눈에서 멀어져서, N+1 같은 문제를 "SQL 로그를 보는 습관"으로 잡아야 해요.**

> [!tip] 🏭 자바 공장 비유 — 창고 출고 업무
> - **순수 JDBC** = 직원이 창고 출입증 받기부터 서류 작성·반납까지 매번 직접.
> - **JdbcTemplate** = 사무 보조가 출입증·서류·반납을 대신하고, 직원은 "무엇을 꺼낼지"(SQL)와 "꺼낸 걸 어떻게 정리할지"(RowMapper)만 말해요.
> - **MyBatis** = 자주 쓰는 출고 서류를 번호별로 철해 두고 "3번 서류, 회원 id 3"이라고만 말해요.
> - **JPA** = 창고 물건을 **장부(영속성 컨텍스트)에** 올려 두고 직원은 장부 위의 물건만 만져요. 퇴근 전(flush) 장부 담당이 바뀐 것만 창고에 반영해요.
>
> **비유가 깨지는 지점**: 장부는 **다른 직원이 창고에서 직접 바꾼 것**을 모르고, 장부의 값으로 창고를 덮어써요(퀴즈 2). 그리고 장부의 물건에서 부속(연관 컬렉션)을 꺼낼 때마다 장부 담당이 창고를 한 번씩 다녀오면, 물건 20개에 창고 왕복이 21번이 돼요(N+1, 6절).

## 2. 같은 조회, 네 층

```text
① 회원 3번을 읽는 네 가지 방법 (H2) — 실행된 SQL 기록                                              (실측, 네 번 같음)
  순수 JDBC      → MemberRow[id=3, name=회원3, teamId=1]
      SQL: SELECT id, name, team_id FROM member WHERE id = ?
  JdbcTemplate식 → MemberRow[id=3, name=회원3, teamId=1]
      SQL: SELECT id, name, team_id FROM member WHERE id = ?
  매퍼(MyBatis식) → MemberRow[id=3, name=회원3, teamId=1]
      SQL: SELECT id, name, team_id FROM member WHERE id = ?
  ORM(JPA식)     → Member[id=3, name=회원3, teamId=1]  (엔티티 객체)
      SQL: SELECT * FROM member WHERE id = ?
```

```java
// 순수 JDBC — 연결·문장·값·결과·닫기를 모두 직접
try (PreparedStatement ps = c.prepareStatement("SELECT id, name, team_id FROM member WHERE id = ?")) {
    ps.setLong(1, 3);
    try (ResultSet rs = ps.executeQuery()) { rs.next(); row = new MemberRow(rs.getLong("id"), rs.getString("name"), rs.getLong("team_id")); }
}

// JdbcTemplate식 — SQL과 "한 행 → 객체"만
MemberRow row = jdbc.queryForObject("SELECT id, name, team_id FROM member WHERE id = ?",
        (rs, i) -> new MemberRow(rs.getLong("id"), rs.getString("name"), rs.getLong("team_id")), 3L);

// 매퍼(MyBatis식) — 인터페이스에 SQL을 붙이면 프록시가 실행하고 결과를 채워요
public interface MemberMapper {
    @Select("SELECT id, name, team_id FROM member WHERE id = #{id}")
    MemberRow findById(@Param("id") long id);
}

// ORM(JPA식) — SQL 없이 객체로
Member m = session.find(Member.class, 3);
```

- **결국 모두 JDBC예요.** 네 방식 모두 `PreparedStatement` 한 번으로 끝났고, 도구는 그 앞뒤의 반복을 대신했을 뿐이에요. 23-01~06에서 본 것(드라이버, `?` 바인딩, 트랜잭션, 커넥션 풀, `fetchSize`)은 도구 아래에서 그대로 일어나요.
- **위로 갈수록 SQL이 멀어져요.** 매퍼까진 내가 쓴 SQL이 그대로 나가지만, ORM은 SQL을 **만들어서** 보내요(`SELECT *`). 어떤 SQL이 몇 번 나가는지는 로그를 켜야 보여요. 실측의 SQL 기록은 연결을 감싸 실행된 SQL을 모으는 `SqlLog`(p6spy·datasource-proxy 같은 도구의 뼈대)로 얻었어요.

**핵심 정리** — 네 층 모두 아래는 JDBC(실측: 모두 SQL 1번). 도구는 반복을 덜어 주고, ORM은 SQL을 대신 만들어요. 어떤 SQL이 나가는지는 SQL 로그로 확인.

## 3. JdbcTemplate — 반복 걷어 내기와 예외 번역

MiniJdbcTemplate의 핵심은 **템플릿 메서드 + 콜백**이에요(25장). 변하지 않는 순서(연결 → 문장 → 값 → 실행 → 결과 → 닫기 → 예외 번역)는 템플릿이 갖고, 변하는 부분(SQL, 한 행을 객체로 바꾸는 `RowMapper`)만 받아요.

```java
public <T> List<T> query(String sql, RowMapper<T> mapper, Object... args) {
    try (Connection c = source.get(); PreparedStatement ps = c.prepareStatement(sql)) {
        bind(ps, args);
        try (ResultSet rs = ps.executeQuery()) {
            List<T> out = new ArrayList<>();
            for (int i = 0; rs.next(); i++) out.add(mapper.mapRow(rs, i));
            return out;
        }
    } catch (SQLException e) {
        throw translate(sql, e);                        // 체크 예외 → 의미별 언체크 예외
    }
}
```

```text
② 예외 번역 — 같은 실수를 두 데이터베이스에서, JdbcTemplate식으로                                    (실측)
  H2         이미 있는 키 → DuplicateKeyException             SQLState 23505, 데이터베이스 오류 코드 23505
  H2         문법 오류    → BadSqlGrammarException            SQLState 42001, 데이터베이스 오류 코드 42001
  H2         없는 팀      → DataIntegrityViolationException   SQLState 23506, 데이터베이스 오류 코드 23506
  PostgreSQL 이미 있는 키 → DuplicateKeyException             SQLState 23505, 데이터베이스 오류 코드 0
  PostgreSQL 문법 오류    → BadSqlGrammarException            SQLState 42601, 데이터베이스 오류 코드 0
  PostgreSQL 없는 팀      → DataIntegrityViolationException   SQLState 23503, 데이터베이스 오류 코드 0
```

- **예외 번역.** `SQLException`은 체크 예외이고, "무슨 일인지"가 SQLState·데이터베이스별 오류 코드에 숨어 있어요. 같은 "없는 팀" 실수도 H2는 `23506`, PostgreSQL은 `23503`이었고, 오류 코드는 H2가 23505, PostgreSQL 드라이버가 0이었어요. 템플릿이 이걸 `DuplicateKeyException`·`DataIntegrityViolationException` 같은 **의미별 언체크 예외**로 바꾸면, 서비스 코드는 데이터베이스를 몰라도 "중복이면 이미 가입된 회원"처럼 처리할 수 있어요. 스프링은 데이터베이스별 오류 코드 표, JDBC 4의 `SQLException` 하위 클래스, SQLState를 조합해 분류해요(실습은 SQLState만 봐요). 진짜 스프링으로 돌려도 여섯 줄 모두 같은 예외로 번역됐어요(🔎 ⑧).
- **연결은 어디서?** 스프링의 `JdbcTemplate`은 매번 `DataSource`(23-05의 풀)에서 연결을 얻는데, `@Transactional` 안이면 그 트랜잭션이 **현재 스레드에 묶어 둔 연결**을 받아 써요. 그래서 여러 번 호출해도 같은 트랜잭션이에요. 이 "스레드에 묶인 연결"이 13-14의 `ThreadLocal`이에요. 가상 스레드에서도 한 요청은 한 스레드라 그대로 동작해요.

같은 일을 요즘 스프링에선 `JdbcClient`(스프링 프레임워크 6.1부터)로 이렇게 써요. 스프링 7.1.1로 돌리니 `MemberRow[id=3, name=회원3, teamId=1]`이 나왔고, 없는 회원에 `single()`을 부르면 `EmptyResultDataAccessException: Incorrect result size: expected 1, actual 0`이었어요(없을 수도 있으면 `optional()`).
```java
MemberRow row = JdbcClient.create(dataSource).sql("SELECT id, name, team_id FROM member WHERE id = :id")
        .param("id", 3)
        .query(MemberRow.class)                         // 열 이름 → 레코드 구성 요소로 자동 변환
        .single();
```

**핵심 정리** — JdbcTemplate = 템플릿 메서드 + 콜백(`RowMapper`)으로 반복 제거, `SQLException` → 의미별 언체크 예외(실측: H2·PostgreSQL의 다른 코드가 같은 `DuplicateKeyException`). 트랜잭션 안에선 스레드에 묶인 같은 연결을 써요.

## 4. 매퍼 — SQL은 내가, 나머지는 프레임워크가

MyBatis는 인터페이스 메서드에 SQL(애너테이션이나 XML)을 연결하고, **동적 프록시**(19-05)가 그 메서드 호출을 받아 SQL을 실행하고 결과 열을 객체에 채워요. MiniMapper도 같은 방식이에요. SQL을 직접 쓰니 복잡한 조회·튜닝이 자유롭고, 반복은 줄어요.

```text
③ 매퍼의 #{} 와 ${} (H2)                                                                          (실측)
  정렬 'name DESC' → SQL: SELECT id, name, team_id FROM member WHERE team_id = ? ORDER BY name DESC  → [회원9, 회원8, 회원7, 회원6, 회원10]
  정렬 '없는열'    → SQL: SELECT id, name, team_id FROM member WHERE team_id = ? ORDER BY 없는열  → JdbcSQLSyntaxErrorException 42S22  ← 입력이 SQL 문법의 일부가 됨
```

- **`#{}`는 `?`, `${}`는 글자 이어 붙이기예요.** `team_id = #{team}`은 `?`와 `PreparedStatement` 값이 됐고, `ORDER BY ${sort}`는 입력이 **SQL 글자 그대로** 들어갔어요. `'없는열'`이 문법 오류(42S22)를 냈다는 건 입력이 SQL 문법의 일부가 됐다는 뜻이에요. 23-03의 정렬 기준 주입 사고가 바로 이 자리예요. `${}`에는 허용 목록에서 고른 값만 넘겨요.
- **결과 채우기.** 열 이름 `team_id`를 필드 `teamId`에 넣는 규칙(MyBatis `mapUnderscoreToCamelCase`, 기본은 꺼짐)이나 `resultMap`으로 열과 필드를 짝지어요. 글자 정렬이라 `회원10`이 `회원6`보다 뒤에 온 것도 보이죠(숫자가 아니라 글자 순서).
- **동적 SQL.** MyBatis XML의 `<if>`·`<where>`·`<foreach>`로 조건에 따라 SQL을 조립해요. 문자열 덧셈보다 안전하고, 결과 SQL도 로그로 확인할 수 있어요.

**핵심 정리** — 매퍼 = SQL은 직접, 실행·결과 채우기는 프록시가. `#{}`는 안전한 값, `${}`는 SQL 글자(실측: 입력이 문법 오류를 냄) → 허용 목록 필수.

## 5. ORM — 영속성 컨텍스트가 SQL을 정해요

JPA(구현체 Hibernate)에서는 엔티티 객체를 꺼내고 고치면, **영속성 컨텍스트**(`EntityManager`, Hibernate `Session`)가 언제 어떤 SQL을 보낼지 정해요. 실습용 `Session`이 그 핵심 세 가지를 흉내 내요.

```text
④ 영속성 컨텍스트 (H2) — 같은 Session 안에서 (끝나면 롤백)                                         (실측)
  find(Team, 1) 두 번 → SQL 1번, 같은 객체? true
  findAll(Team) → 20개, 그 안의 1번 팀도 같은 객체? true, SQL 1번
  t1.name = "새 이름" (아직 SQL 0번) → flush():
      SQL: UPDATE team SET name = ? WHERE id = ?
  바뀐 게 없을 때 flush() → SQL 0번
  persist(new Member(999)) → SQL 0번 (쓰기 지연) → flush():
      SQL: INSERT INTO member (id, name, team_id) VALUES (?, ?, ?)
```

- **식별자 지도(1차 캐시).** 한 영속성 컨텍스트 안에서 같은 행은 **같은 객체 하나**예요. 두 번째 `find`는 SQL 없이 지도에서 꺼냈고, `findAll`로 읽은 1번 팀도 같은 객체였어요. 그래서 `==` 비교가 성립하고, 한 트랜잭션 안에서 같은 행을 여러 곳에서 고쳐도 하나로 모여요. 대신 **다른 연결이 바꾼 값은 모르고**, 이미 지도에 있는 객체를 다시 읽어도 새 값으로 바꾸지 않아요(퀴즈 2, 필요하면 `refresh`).
- **변경 감지(dirty checking).** 불러올 때 값의 스냅숏을 찍어 두고 `flush` 때 비교해, 바뀐 엔티티만 `UPDATE`해요. `save()`를 부르지 않아도 고친 것이 반영되는 이유예요. 실습은 바뀐 열만 보내지만, **Hibernate는 기본으로 모든 열을 `UPDATE`해요**(문장을 미리 만들어 재사용하려고). 바뀐 열만 보내려면 `@DynamicUpdate`를 붙여요. 모든 열을 쓰는 방식은 23-04의 갱신 손실을 그대로 일으킬 수 있어서, 동시에 고칠 수 있는 엔티티엔 `@Version`(낙관적 잠금)을 붙여요.
- **쓰기 지연(write-behind).** `persist`는 바로 SQL을 보내지 않고 모았다가 `flush` 때 보내요(배치로 묶을 기회, 23-06). `flush`는 트랜잭션 커밋 직전과, 그 변경이 결과에 영향을 줄 수 있는 질의를 실행하기 직전에 자동으로 일어나요. 키를 데이터베이스가 만드는 `IDENTITY` 방식은 키를 알아야 해서 `persist` 즉시 `INSERT`가 나가고, 그래서 `INSERT` 배치가 꺼져요.

**핵심 정리** — 영속성 컨텍스트 = 식별자 지도(실측: SQL 1번, 같은 객체) + 변경 감지(실측: 필드 대입 → `flush` 때 `UPDATE`, 안 바뀌면 0번) + 쓰기 지연(실측: `persist` 후 0번 → `flush` 때 `INSERT`). Hibernate 기본 `UPDATE`는 모든 열, 동시 수정엔 `@Version`.

## 6. N+1과 지연 로딩

```text
⑤ N+1 — 팀 20개를 읽고 팀마다 회원 수를 셈 (회원 100명)                                          (실측, 네 번의 범위)
  H2             지연 로딩    SQL 21번, 21~26 ms   예) SELECT * FROM member WHERE team_id = ? ORDER BY id
  H2             배치 페치 10 SQL  3번, 12~16 ms   예) SELECT * FROM member WHERE team_id IN (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) ORDER BY id
  H2             join fetch   SQL  1번,  9~15 ms   예) SELECT p.id AS p_id, … FROM team p LEFT JOIN member c ON c.team_id = p.id ORDER BY p.id, c.id
  PG(늦춘 연결)  지연 로딩    SQL 21번, 89~102 ms
  PG(늦춘 연결)  배치 페치 10 SQL  3번,  9~ 12 ms
  PG(늦춘 연결)  join fetch   SQL  1번,  5~ 13 ms
⑥ 세션이 닫힌 뒤 컬렉션에 손대면 (H2)
  지연 로딩으로 읽은 팀 → LazyInitializationException: 세션이 닫혀서 컬렉션을 불러올 수 없어요(부모 id 1)
  join fetch로 읽은 팀   → 회원 5명 (이미 채워져 있음)
```

```java
List<Team> teams = session.findAll(Team.class);          // SQL 1번: 팀 20개
for (Team t : teams) total += t.members.size();          // 팀마다 SQL 1번씩: 20번 → 합계 21번(N+1)
```

- **N+1은 "목록 1번 + 항목마다 1번"이에요.** 팀의 `members`는 처음 쓸 때 불러오는 **지연 로딩** 컬렉션이라, 반복문 안에서 팀마다 SQL이 하나씩 나갔어요. 코드에는 SQL이 한 줄도 없는데 21번이에요. 같은 JVM의 H2에선 20ms 남짓이라 눈에 안 띄지만, 왕복이 있는 PostgreSQL에선 90~100ms였고 목록이 1,000개면 1,001번이 돼요. 화면 하나가 느린 원인의 단골이에요.
- **해결은 "한 번에 가져오기"예요.** ① **join fetch**: JPQL `select t from Team t join fetch t.members`(또는 `@EntityGraph`)로 부모와 컬렉션을 JOIN 한 번에(실측 1번). 다만 컬렉션을 join fetch하면 부모 행이 자식 수만큼 늘어나서, 그 위에 페이지(`setMaxResults`)를 걸 때 조심해야 해요. Hibernate 7.3까지는 전체를 읽어 **메모리에서** 자르고 경고를 남기고, 7.4부터는 부모를 하위 질의에서 먼저 잘라요(🔎 ⑪, 7.4에도 함정이 하나 있어요). ② **배치 페치**: 컬렉션을 처음 쓸 때 아직 안 불러온 다른 부모들의 컬렉션까지 `IN (…)`으로 묶어 가져와요(Hibernate `@BatchSize`, 전역 `hibernate.default_batch_fetch_size`; 실측 크기 10 → 3번). 페이지와 함께 쓰기 좋아요. ③ **DTO 조회**: 화면에 필요한 열만 SQL·JPQL로 바로 읽어 레코드로 받아요(엔티티를 거치지 않음).
- **즉시 로딩(EAGER)은 해결이 아니에요.** JPA의 기본값은 `@OneToMany` 지연, `@ManyToOne` **즉시**예요. 즉시 로딩은 JPQL 목록 조회 뒤에 연관 엔티티를 하나씩 따로 불러와 오히려 N+1을 숨겨서 만들어요. 진짜 Hibernate로 회원 100명을 읽자 `team`은 손도 안 댔는데 SQL이 21번 나갔어요(🔎 ⑪). 연관은 모두 지연으로 두고, 필요한 곳에서 fetch join·엔티티 그래프로 가져오는 게 정석이에요.
- **`LazyInitializationException`.** 지연 로딩은 영속성 컨텍스트가 열려 있어야 동작해요. 트랜잭션이 끝나 세션이 닫힌 뒤 화면(뷰)이나 JSON 변환기가 컬렉션에 손대면 실측처럼 예외가 나요. 스프링 부트의 `spring.jpa.open-in-view`(기본 켜짐, 시작할 때 경고를 남겨요)는 요청이 끝날 때까지 세션을 열어 이걸 "해결"해 주지만, 그 대가로 뷰에서 SQL이 나가고 요청 내내 연결을 쥐어 23-05의 풀 고갈을 부르기 쉬워요. 필요한 데이터는 트랜잭션 안에서 fetch join이나 DTO로 다 채워 내보내는 게 좋아요.

> [!example]- 🔮 예측해 보기: 주문 목록 API가 운영에서만 느려요. 코드는 `orderRepository.findAll(PageRequest.of(0, 50))`로 주문 50개를 읽어 `OrderDto.from(order)`로 바꾸는데, `from` 안에서 `order.getMember().getName()`과 `order.getItems().size()`를 불러요. 로컬(H2)에선 빨랐어요. 몇 번의 SQL이 나갈까요? 어떻게 고칠까요? (클릭해서 정답 확인)
> **정답**: 주문 50개 + 개수(페이지의 전체 개수) 1번, 그리고 주문마다 `member`(`@ManyToOne` 기본 즉시 로딩이지만 목록 조회 뒤 따로 불러와요. 같은 회원은 1차 캐시로 한 번만)와 `items`(지연 로딩) 질의가 나가요. 회원이 모두 다르면 50 + 50, 많게는 **100번 넘게** 나가요. 로컬 H2는 같은 JVM이라 왕복이 없어 티가 안 났어요. 고치는 법: `member`는 `@ManyToOne(fetch = LAZY)` + `join fetch`(대일 관계는 페이지와 함께 써도 안전), `items`는 `default_batch_fetch_size`(예: 100)로 `IN` 한 번에, 또는 화면에 필요한 열만 DTO 질의로. 그리고 테스트에서 SQL 개수를 세는 검사를 둬요(예: "이 API는 질의 3번 이하").
> **흔한 오해**: "`FetchType.EAGER`로 바꾸면 N+1이 사라진다" — 즉시 로딩도 목록 조회 뒤 연관을 하나씩 불러와요. 문제를 숨길 뿐이에요.
> **더 생각해 보기**: `items`를 join fetch하고 같은 질의에 페이지(`setMaxResults(50)`)를 걸면, 데이터베이스는 몇 행을 돌려주고 50개는 어디서 잘릴까요? Hibernate 7.3과 7.4의 답이 달라요(🔎 ⑪).

**핵심 정리** — N+1 = 목록 1번 + 항목마다 지연 로딩 1번(실측 21번, 왕복 있으면 90~100ms). 해결: join fetch(1번)·배치 페치(3번)·DTO 조회. EAGER는 해결이 아님. 세션 밖 지연 로딩은 `LazyInitializationException`(실측), OSIV는 연결을 오래 쥐는 대가가 있음.

## 7. 어떻게 고를까

| 도구 | SQL | 반복 코드 | 잘 맞는 곳 | 조심할 것 |
|---|---|---|---|---|
| 순수 JDBC | 직접 | 많음 | 드라이버 기능을 직접 써야 할 때(`COPY`, 스트리밍), 라이브러리 작성 | 자원 닫기·예외 처리 실수 |
| JdbcTemplate / JdbcClient | 직접 | 적음 | 단순한 조회·배치, 보고서성 SQL | 행 변환 코드는 직접 |
| MyBatis | 직접(XML·애너테이션) | 적음 | 복잡한 SQL·튜닝이 중요한 조회, 기존 SQL 자산 | `${}` 주입, SQL과 코드의 이중 관리 |
| JPA / Hibernate | 대부분 자동 | 가장 적음 | 도메인 객체 중심의 쓰기·변경, 연관 관계 | N+1, 숨은 `flush`, 영속성 컨텍스트 규칙 |
| jOOQ·QueryDSL | 자바 코드로 타입 안전하게 | 적음 | 동적 조건이 많은 조회 | 코드 생성·학습 비용 |

실무에선 섞어 써요. 쓰기·도메인 규칙은 JPA로, 화면용 복잡한 조회·통계는 JdbcTemplate·MyBatis·jOOQ로, 대량 적재는 JDBC 배치나 `COPY`로(23-06). 어느 것을 쓰든 **나가는 SQL을 로그로 보고 개수를 세는 습관**이 핵심이에요.

**핵심 정리** — SQL을 얼마나 직접 쥘지로 골라요. 쓰기·도메인은 JPA, 복잡한 조회는 SQL 도구, 대량은 JDBC. 무엇을 쓰든 SQL 로그와 질의 개수 확인.

## 8. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 모든 도구 아래는 JDBC(실측: 네 방식 모두 `PreparedStatement` 1번)
> 2. JdbcTemplate = 템플릿 메서드 + `RowMapper`, `SQLException` → 의미별 언체크 예외(실측 H2·PG 모두 `DuplicateKeyException`)
> 3. MyBatis = SQL은 직접, 프록시가 실행·결과 채우기. `#{}`는 값, `${}`는 SQL 글자(허용 목록)
> 4. 영속성 컨텍스트 = 식별자 지도(같은 객체) + 변경 감지(`flush` 때 `UPDATE`) + 쓰기 지연
> 5. 1차 캐시는 다른 연결의 변경을 모름, Hibernate 기본 `UPDATE`는 모든 열 → `@Version`
> 6. N+1 = 목록 1 + 항목마다 1(실측 21번) → join fetch·배치 페치·DTO, EAGER는 해결 아님
> 7. 세션 밖 지연 로딩 → `LazyInitializationException`, OSIV는 연결을 오래 쥠. SQL 로그를 켜고 개수를 세요

## 9. ✅ 스스로 설명해 보기

- [ ] JdbcTemplate·MyBatis·JPA가 각각 JDBC의 무엇을 대신하는지 말할 수 있다
- [ ] 예외 번역이 왜 필요한지 실측 예로 설명할 수 있다
- [ ] 영속성 컨텍스트의 식별자 지도·변경 감지·쓰기 지연을 설명할 수 있다
- [ ] N+1이 생기는 원리와 해결책 세 가지, EAGER가 해결이 아닌 이유를 말할 수 있다
- [ ] `LazyInitializationException`과 OSIV의 관계를 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. JPA에서 엔티티의 필드를 바꾸면 `save()`를 부르지 않아도 트랜잭션이 커밋될 때 `UPDATE`가 나갈 수 있다
> B. `@ManyToOne` 연관을 `FetchType.EAGER`로 두면 목록 조회의 N+1이 사라진다
> C. MyBatis의 `#{}`는 `PreparedStatement`의 매개변수가 되고 `${}`는 SQL 글자로 이어 붙는다
> D. 같은 영속성 컨텍스트에서 같은 id로 두 번 `find`하면 두 번째는 SQL 없이 같은 객체를 돌려준다
> E. 영속성 컨텍스트에 이미 올라온 엔티티는 다른 트랜잭션이 바꾼 값을 다시 조회할 때 자동으로 새 값으로 바뀐다
> **정답**: A, C, D
> **해설**: B — 즉시 로딩도 목록을 읽은 뒤 연관을 따로 불러와 N+1이 그대로예요(숨겨질 뿐). E — 식별자 지도에 이미 있는 객체는 다시 읽어도 지도 쪽 객체를 돌려줘서 새 값을 모르는 채로 남아요(퀴즈 2). 필요하면 `refresh`나 새 영속성 컨텍스트로 읽어요.

> [!example]- 🧩 퀴즈 2: 아주 작은 영속성 컨텍스트(식별자 지도 + 스냅숏 비교)예요. 출력 다섯 줄은? (H2 메모리 DB) (클릭해서 정답 확인)
> ```java
> import java.sql.*;
> import java.util.*;
>
> public class Quiz {
>     static int queries = 0;
>     static final Map<Long, String[]> cache = new HashMap<>();      // 아주 작은 영속성 컨텍스트: id → 엔티티(이름 한 칸짜리 배열)
>     static final Map<Long, String> snapshot = new HashMap<>();     // 불러온 순간의 이름
>
>     static String[] find(Connection c, long id) throws SQLException {
>         String[] hit = cache.get(id);
>         if (hit != null) return hit;
>         queries++;
>         try (PreparedStatement ps = c.prepareStatement("SELECT name FROM team WHERE id = ?")) {
>             ps.setLong(1, id);
>             try (ResultSet rs = ps.executeQuery()) {
>                 rs.next();
>                 String[] e = { rs.getString(1) };
>                 cache.put(id, e);
>                 snapshot.put(id, e[0]);
>                 return e;
>             }
>         }
>     }
>
>     static int flush(Connection c) throws SQLException {
>         int updates = 0;
>         for (Map.Entry<Long, String[]> en : cache.entrySet()) {
>             String now = en.getValue()[0];
>             if (Objects.equals(now, snapshot.get(en.getKey()))) continue;
>             try (PreparedStatement ps = c.prepareStatement("UPDATE team SET name = ? WHERE id = ?")) { ps.setString(1, now); ps.setLong(2, en.getKey()); ps.executeUpdate(); }
>             snapshot.put(en.getKey(), now);
>             updates++;
>         }
>         return updates;
>     }
>
>     public static void main(String[] args) throws Exception {
>         String url = "jdbc:h2:mem:q;DB_CLOSE_DELAY=-1";
>         try (Connection c = DriverManager.getConnection(url, "sa", ""); Connection other = DriverManager.getConnection(url, "sa", "")) {
>             try (Statement st = c.createStatement()) { st.execute("CREATE TABLE team(id BIGINT PRIMARY KEY, name VARCHAR(20))"); st.execute("INSERT INTO team VALUES (1, 'A'), (2, 'B')"); }
>
>             String[] a = find(c, 1), b = find(c, 1);
>             a[0] = "A2";
>             System.out.println(queries + " " + b[0]);
>
>             try (Statement st = other.createStatement()) { st.executeUpdate("UPDATE team SET name = 'X' WHERE id = 1"); }
>             System.out.println(find(c, 1)[0] + " " + queries);
>
>             System.out.println(flush(c) + " " + flush(c));
>             try (Statement st = other.createStatement(); ResultSet rs = st.executeQuery("SELECT name FROM team WHERE id = 1")) { rs.next(); System.out.println(rs.getString(1)); }
>
>             cache.clear();
>             snapshot.clear();
>             for (long id : new long[] { 1, 2, 1, 2 }) find(c, id);
>             System.out.println(queries);
>         }
>     }
> }
> ```
> **정답**:
> ```text
> 1 A2
> A2 1
> 1 0
> A2
> 3
> ```
> **해설**: ① 두 번째 `find`는 지도에서 꺼내 SQL이 1번이고, `a`와 `b`는 **같은 객체**라 `a`를 고치면 `b`도 `A2`예요. ② 다른 연결이 이름을 `X`로 바꿨지만, 지도에 이미 있으니 SQL 없이 `A2`를 돌려줘요(1차 캐시는 데이터베이스의 변화를 몰라요). ③ 첫 `flush`는 스냅숏(`A`)과 달라 `UPDATE` 1번, 그다음엔 스냅숏이 `A2`로 바뀌어 0번이에요. ④ 그 `UPDATE`가 다른 연결의 `X`를 **덮어썼어요**(23-04의 갱신 손실). 버전 열(`@Version`)이 있었다면 0행 갱신으로 충돌을 알아챘을 거예요. ⑤ 지도를 비운 뒤 1, 2, 1, 2를 찾으면 처음 두 번만 SQL이라 누적 3번이에요. 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[23-08_DB_연동_실무_함정|23-08 DB 연동 실무 함정]] — 타임아웃, 자원 누수, 시간대, 숫자 정밀도: 운영에서 실제로 터지는 것들.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(Hibernate의 프록시와 지연 로딩, flush 순서, 스프링 트랜잭션과 연결) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/23-07/` (`OrmLab.java` — 미니 드라이버와 `lib/`를 컴파일하고 PostgreSQL 16을 띄워 자식 JVM(`OrmChild.java`)에서 ①\~⑥을 돌린 뒤 정리 / `lib/jdbc/` — `MiniJdbcTemplate`, `DataAccessException` 계층, 실행된 SQL을 모으는 `SqlLog` / `lib/mapper/MiniMapper.java` — 애너테이션 SQL + 동적 프록시 / `lib/orm/Session.java` — 식별자 지도·변경 감지·쓰기 지연·지연 로딩·배치 페치·join fetch / `lib/model/` — `Team`, `Member` 엔티티 / `driver/`, `Pg.java` / `real/` — **진짜 스프링 JDBC 7.1.1 · MyBatis 3.6.0 · Hibernate 7.4.18**로 ⑦\~⑬을 돌리는 메이븐 프로젝트(`RealOrmLab.java`, `Entities.java`, `PgDocker.java`; SQL은 datasource-proxy로 기록) / 퀴즈 확인 `quiz/Quiz.java`).


> [!todo] 🛠️ 실습
> ```bash
> cd _examples/23-07
> sudo java -cp h2-2.2.220.jar -Dstdout.encoding=UTF-8 OrmLab.java    # 리눅스, PostgreSQL 16 서버 바이너리
> java -cp h2-2.2.220.jar -Dstdout.encoding=UTF-8 quiz/Quiz.java
> cd real && mvn -q compile exec:exec                              # 진짜 라이브러리, 도커 필요
> ```
> **변형 과제**
> 1. `Session.flush()`를 바꿔 Hibernate처럼 **모든 열**을 `UPDATE`하게 하고, 퀴즈 2 같은 상황에서 다른 연결이 바꾼 **다른 열**까지 덮어쓰는지 확인해 보세요.
> 2. `Team`에 `version` 열을 더하고 `flush`가 `WHERE id = ? AND version = ?`로 갱신하게 해서, 0행이면 예외를 던지게 만들어 보세요(23-04의 낙관적 잠금).
> 3. ⑤의 팀 수를 200으로 늘려 늦춘 연결에서 지연 로딩·배치 페치(10, 100)·join fetch를 비교해 보세요.

#### 진짜 스프링·MyBatis·Hibernate로 다시

본편의 실험은 원리가 보이게 줄인 구현이었어요. 같은 장면을 진짜 라이브러리로 돌리고, 데이터베이스로 나간 SQL을 datasource-proxy로 기록했어요.

```text
⑦ 회원 3번을 읽는 네 가지 방법 (H2)                                                                      (실측)
  JdbcTemplate, JdbcClient, MyBatis → MemberRow[id=3, name=회원3, teamId=1]
      SQL: SELECT id, name, team_id FROM member WHERE id = ?
  Hibernate    → 회원3 (엔티티), team의 진짜 클래스 Entities$Team$HibernateProxy…, 불러왔나? false
      SQL: select m1_0.id,m1_0.email,m1_0.name,m1_0.team_id from member m1_0 where m1_0.id=?
⑧ 스프링의 예외 번역 — ②와 같은 결과에 두 가지 더
  H2·PostgreSQL NULL 이름 → DataIntegrityViolationException (SQLState 23502)
  PostgreSQL 질의 시간초과 → QueryTimeoutException          (SQLState 57014)
⑨ MyBatis — #{}와 ${}, 그리고 열 이름 맞추기
  정렬 '없는열' → PersistenceException, 원인 JdbcSQLSyntaxErrorException 42S22
  정렬 '(SELECT count(*) FROM team, team t2)' → [회원1, 회원2, 회원3, 회원4, 회원5]      ← 입력한 하위 질의가 실행됨
  mapUnderscoreToCamelCase=false → id=3, name=회원3, teamId=null                        ← 기본값
  mapUnderscoreToCamelCase=true  → id=3, name=회원3, teamId=1
  같은 SqlSession에서 같은 조회 두 번 → 같은 객체? true, SQL 1번
```

- **MyBatis의 `teamId=null`은 오류가 없어서 위험해요(⑨).** 열 이름과 필드 이름이 안 맞으면 조용히 비워 둬요. `mapUnderscoreToCamelCase`를 켜거나 `autoMappingUnknownColumnBehavior`를 `WARNING`으로 두세요.
- **MyBatis에도 1차 캐시가 있어요.** 같은 `SqlSession`에서 같은 조회는 **같은 객체**를 돌려줘요. 받은 객체를 고치면 다음 조회도 고친 값이에요.

```text
⑩ Hibernate의 영속성 컨텍스트 — 실제로 나간 SQL                                                          (실측)
  find 두 번 → SQL 1번, 같은 객체? true
  name만 바꿈 → SQL 0번, flush():   update member set email=?,name=?,team_id=? where id=?     ← 모든 열
  @DynamicUpdate를 붙이면:          update member set name=? where id=?
  persist(직접 정한 id) → SQL 0번, 이어서 JPQL로 회원 수를 세면:
      SQL: insert into member (email,name,team_id,id) values (?,?,?,?)                       ← 질의 직전 자동 flush
      SQL: select count(m1_0.id) from member m1_0
  persist(IDENTITY 키) → SQL 1번이 바로 나감: insert into log_identity (msg,id) values (?,default)
  @Version — 그사이 다른 트랜잭션이 고쳤다면:
      SQL: update account set balance=?,version=? where id=? and version=?
      OptimisticLockException, 남은 잔액 90
⑪ N+1 — 팀 20개, 회원 100명, 팀마다 회원 수 세기
  지연 로딩                     → SQL 21번
  default_batch_fetch_size=10   → SQL  3번   … where m1_0.team_id in (?,?,?,?,?,?,?,?,?,?) order by m1_0.id
  join fetch                    → SQL  1번
  join fetch + setMaxResults(5) → SQL  1번, 팀 5개, 회원 25명
      … from (select t1_0.id,t1_0.name from team t1_0 where exists(…) order by t1_0.id offset ? rows fetch first ? rows only) t1_0(id,name) join member m1_0 …
  제한 없이 먼저 실행했던 JPQL에 setMaxResults(5) → 팀 20개, 회원 100명                      ← 제한이 사라짐!
  EAGER @ManyToOne 목록 조회    → 회원 100명, SQL 21번 (team은 손도 안 댔어요)
⑫ 세션이 닫힌 뒤 컬렉션에 손대면
  LazyInitializationException: Cannot lazily initialize collection of role 'Entities$Team.members' with key '1' (no session)
⑬ INSERT 100개 — hibernate.jdbc.batch_size=50일 때 데이터베이스로 보낸 횟수
  IDENTITY                     → 100번
  SEQUENCE(allocationSize 50)  →   5번 (번호 받기 3번 + 50개 배치 2번)
```

- **join fetch + 페이지는 7.4에서 달라졌어요(⑪).** 같은 코드를 Hibernate 7.3.13으로 돌리면 SQL에 제한이 없고 `HHH90003004: firstResult/maxResults specified with collection fetch; applying in memory` 경고가 떠요. 7.4.18은 부모 팀 5개를 하위 질의에서 먼저 자르고 회원을 붙여서 경고도, 메모리 낭비도 없어요.
- **그런데 함정이 하나 있어요.** 똑같은 JPQL을 **제한 없이 먼저** 실행한 뒤 `setMaxResults(5)`로 실행하자 제한이 무시되고 20개가 다 왔어요(7.4.0과 7.4.18에서 확인, 7.2.26·7.3.13은 정상, 컬렉션 fetch가 없는 질의도 정상). 제한 없는 실행 때 만들어 둔 SQL을 다시 쓰는 것으로 보여요. 공식 문서나 이슈에서 확인한 내용은 아니고 실측으로만 본 것이라, 쓰는 버전에서 직접 확인하세요. 스프링 부트 4.2.1이 고른 버전이 바로 7.4.18이에요. 페이지가 필요하면 **부모만 페이지로 읽고 컬렉션은 배치 페치**로 가져오는 방식이 어느 버전에서나 안전해요.
- **`IDENTITY`는 배치를 꺼요(⑬).** 100개를 넣는 데 100번 대 5번이에요. 대량으로 넣는 엔티티는 `SEQUENCE`와 `allocationSize`를 쓰세요. MySQL처럼 시퀀스가 없으면 JDBC 배치로 직접 넣어요(23-06).

### 🔬 내부 동작

#### Hibernate의 지연 로딩은 어떻게 끼어드나

실습의 `LazyList`는 처음 `size()`·`get()`이 불릴 때 세션에게 불러 달라고 해요. Hibernate도 같은 생각을 두 가지로 구현해요. **컬렉션**은 `PersistentBag`·`PersistentSet` 같은 자체 컬렉션 클래스를 필드에 넣어 두고 처음 쓸 때 초기화해요. **대일 연관**(`@ManyToOne(fetch = LAZY)`)은 엔티티 클래스를 상속한 **프록시 객체**(바이트코드로 만든 하위 클래스, 19-07)를 넣어 두고, id 말고 다른 필드를 처음 읽을 때 불러와요. 그래서 지연 로딩 대상 엔티티 클래스는 `final`이면 안 되고, 프록시라서 `getClass()`가 엔티티 클래스와 다를 수 있어 `equals`를 클래스 비교로 쓰면 틀려요.

#### flush는 언제, 어떤 순서로

자동 flush(기본 `FlushMode.AUTO`)는 커밋 직전과, 아직 반영 안 된 변경이 결과를 바꿀 수 있는 질의를 실행하기 직전에 일어나요. 그래서 `persist` 뒤 같은 표를 조회하면 그 앞에서 `INSERT`가 먼저 나가요. Hibernate는 flush 때 `INSERT` → `UPDATE` → 컬렉션 변경 → `DELETE` 순서로 보내는데, 이 순서 때문에 "지우고 같은 키로 다시 넣기"가 유일 키 위반을 내는 경우가 있어요. `hibernate.order_inserts`·`order_updates`를 켜면 같은 표의 문장을 모아 23-06의 배치로 보내기 좋아져요(`hibernate.jdbc.batch_size`와 함께).

#### 스프링 트랜잭션과 연결

`@Transactional` 메서드에 들어가면 트랜잭션 관리자가 풀에서 연결을 하나 빌려 `setAutoCommit(false)`하고, 그 연결(그리고 JPA의 `EntityManager`)을 **현재 스레드**에 묶어요. 그 안의 `JdbcTemplate`·MyBatis·JPA 호출은 모두 그 연결을 찾아 써서 한 트랜잭션이 돼요. 그래서 JPA와 `JdbcTemplate`을 한 트랜잭션에서 섞을 수 있지만, JPA가 아직 `flush`하지 않은 변경은 `JdbcTemplate`의 SQL에서 안 보여요(필요하면 먼저 `flush`). 메서드가 끝나면 커밋(또는 런타임 예외면 롤백) 후 연결을 풀에 돌려줘요(23-05). 같은 클래스 안의 자기 호출은 프록시를 거치지 않아 트랜잭션이 안 걸린다는 함정도 여기서 나와요(23-04).

### 🕰️ 버전별 변화

| 시기 | 변화 |
|---|---|
| 2001 | Hibernate 시작 |
| 2002 · 2010 | iBATIS → MyBatis로 이름을 바꿔 독립 |
| 2004 | 스프링 1.0 `JdbcTemplate`, `DataAccessException` 계층 |
| 2006 | JPA 1.0(Java EE 5, EJB 3.0의 일부) |
| 2013 | JPA 2.1: 엔티티 그래프(`@NamedEntityGraph`), 저장 프로시저 호출 |
| 2020 | Jakarta Persistence 3.0: 패키지가 `javax.persistence` → `jakarta.persistence` |
| 2023 | 스프링 프레임워크 6.1 `JdbcClient` |
| 2025 | Hibernate ORM 7.0(Jakarta Persistence 3.2), 스프링 프레임워크 7.0·스프링 부트 4.0 |
| 2026 | Hibernate ORM 7.4: 컬렉션 join fetch + 페이지를 데이터베이스에서 처리(예전 동작은 `org.hibernate.limitInMemory` 힌트) |

### 🔁 다른 언어로 치면

- **Python**: SQLAlchemy가 Core(SQL 빌더, JdbcTemplate·jOOQ 쪽)와 ORM(세션 = 영속성 컨텍스트, 식별자 지도·변경 감지·`flush`가 똑같아요) 두 층을 함께 줘요. N+1 해결도 `selectinload`(IN으로 묶기 = 배치 페치)·`joinedload`(JOIN)로 같은 모양이에요. Django ORM은 `select_related`·`prefetch_related`.
- **Go**: 표준 `database/sql` 위에 `sqlx`(스캔 도우미, JdbcTemplate 쪽)나 `sqlc`(SQL에서 타입 안전한 코드를 생성, MyBatis·jOOQ 쪽)를 많이 써요. 풀 ORM(GORM)은 상대적으로 덜 쓰는 문화예요.
- **TypeScript**: Prisma(스키마 → 타입 안전한 클라이언트), TypeORM(JPA와 비슷한 데코레이터 엔티티), 질의 빌더 Knex·Drizzle.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "JPA를 쓰면 SQL을 몰라도 된다"
> **사실**: JPA는 SQL을 대신 **만들어** 줄 뿐이에요. N+1, 전체 열 `UPDATE`, 숨은 `flush`를 알아채려면 나가는 SQL을 읽을 줄 알아야 해요. 실측에서도 SQL 한 줄 없는 반복문이 21번의 질의를 보냈어요.

> [!bug] 🙅 흔한 오해: "1차 캐시가 있으니 같은 데이터를 읽어도 성능 걱정이 없다"
> **사실**: 1차 캐시는 영속성 컨텍스트 하나(보통 트랜잭션 하나) 안에서만 살아요. 요청 사이에 공유되지 않고, 다른 연결의 변경도 모르며(퀴즈 2), 엔티티를 많이 올리면 메모리와 `flush` 비교 비용이 커져요. 대량 처리 중엔 주기적으로 `flush`·`clear`해요.

> [!bug] 🙅 흔한 오해: "N+1은 `FetchType.EAGER`로 해결한다"
> **사실**: EAGER도 목록을 읽은 뒤 연관을 따로 불러와요. 필요한 곳에서 join fetch·엔티티 그래프·배치 페치·DTO 조회로 한 번에 가져와요(실측 21번 → 1~3번).

### 🏭 20년차 실무 노트

- **SQL 개수를 테스트로 고정하세요.** 주요 API마다 "질의 N번 이하"를 검사하는 테스트(Hibernate 통계, datasource-proxy의 질의 개수 검사)를 두면, 누군가 반복문에서 연관을 건드리는 순간 테스트가 깨져요. 로컬 H2로는 시간이 안 늘어 N+1을 눈치채기 어렵다는 걸 실측으로 봤죠.
- **`default_batch_fetch_size`를 전역으로.** Hibernate에서 100 안팎을 기본으로 걸어 두면 대부분의 지연 로딩 N+1이 1 + N/100으로 줄어요. 그다음 핫스팟만 fetch join·DTO로 다듬어요.
- **OSIV는 끄고 시작해요.** `spring.jpa.open-in-view=false`로 두면 지연 로딩이 서비스 계층(트랜잭션 안)에서만 일어나 SQL 위치가 분명해지고, 요청 내내 연결을 쥐는 일이 없어요.
- **엔티티를 API 응답으로 그대로 내보내지 마세요.** JSON 변환기가 모든 게터를 불러 지연 로딩을 줄줄이 일으키고(또는 `LazyInitializationException`), 양방향 연관은 무한 순환을 만들어요. 응답은 DTO로.
- **읽기 전용 조회에 엔티티가 꼭 필요한가?** 화면용 목록·통계는 DTO 질의(JPQL `select new …`, JdbcTemplate, jOOQ)가 스냅숏·식별자 지도 비용 없이 빠르고 단순해요.

> [!danger] 🔥 실무 사고 — 관리자 화면 하나가 데이터베이스 CPU를 다 먹었어요
> **증상**: 고객 문의 관리자 화면을 연 직후부터 데이터베이스 CPU가 90%를 넘고 다른 API까지 느려졌어요. 느린 질의 로그에는 아주 빠른 질의(1ms 미만)만 수만 건 찍혔어요.
> **원인**: 문의 목록 1,000건을 JPA로 읽고, 화면 템플릿이 문의마다 `inquiry.getCustomer().getGrade().getName()`과 `inquiry.getReplies().size()`를 불렀어요. OSIV가 켜져 있어 뷰에서 지연 로딩이 일어났고, 문의 1,000건 × (고객 + 등급 + 답변) = 약 3,000번의 질의가 화면 하나에서 나갔어요. 관리자 몇 명이 새로 고침을 반복하자 초당 수만 건이 됐어요. 개발 환경엔 문의가 10건뿐이었어요.
> **해결**: 목록 조회를 화면에 필요한 열만 읽는 DTO 질의 하나(고객·등급은 JOIN, 답변 수는 `count` 하위 질의)로 바꾸고 페이지 크기를 50으로 줄였어요. `default_batch_fetch_size=100`을 전역에 걸고 OSIV를 껐어요. API별 질의 개수 검사 테스트를 추가했어요.
> **교훈**: 하나하나는 빠른 질의라도 개수가 곱해지면 데이터베이스를 쓰러뜨려요. "몇 번 나가는가"를 보는 게 "얼마나 빠른가"를 보는 것만큼 중요해요.

### 🎤 면접 포인트

> [!question]- Q. JPA의 N+1 문제가 무엇이고 어떻게 해결하나요? 영속성 컨텍스트의 장점도 설명해 주세요.
> **답변 뼈대**: N+1은 목록을 질의 한 번으로 가져온 뒤, 각 항목의 연관 데이터를 접근할 때마다 지연 로딩으로 질의가 하나씩 더 나가 총 N+1번의 질의가 실행되는 문제입니다. 코드에는 SQL이 보이지 않아 놓치기 쉽고, 네트워크 왕복이 있는 운영 환경에서 크게 느려집니다. 해결은 필요한 연관을 한 번에 가져오는 것입니다. JPQL의 fetch join이나 엔티티 그래프로 JOIN 한 번에 가져오고, 컬렉션을 페이지와 함께 읽어야 할 때는 Hibernate의 배치 페치로 IN 절에 묶어 가져오며, 화면용이라면 DTO로 필요한 열만 조회합니다. 즉시 로딩은 목록 조회 뒤 연관을 따로 불러오기 때문에 해결책이 아닙니다. 영속성 컨텍스트는 한 트랜잭션 안에서 같은 행을 같은 객체로 보장하는 식별자 지도, 불러온 값과 비교해 바뀐 엔티티를 자동으로 UPDATE하는 변경 감지, 변경을 모았다가 flush 때 보내는 쓰기 지연을 제공합니다. 대신 다른 트랜잭션의 변경은 모르기 때문에 동시 수정이 가능한 엔티티에는 버전 열로 낙관적 잠금을 겁니다.
> **꼬리 질문** → "컬렉션 fetch join에 페이지를 걸면 어떻게 되나요?" → JOIN 결과는 부모 행이 자식 수만큼 늘어나 데이터베이스에서 정확히 자를 수 없어서, Hibernate 7.3까지는 결과 전체를 메모리로 읽은 뒤 자르고 경고를 남깁니다. 7.4부터는 부모를 하위 질의에서 먼저 잘라 데이터베이스가 처리합니다. 버전에 기대지 않으려면 부모만 페이지로 읽고 컬렉션은 배치 페치로 가져옵니다.

### 🔗 근거

- 실행 확인(JDK 25.0.5.1, 스프링 프레임워크 7.1.1, MyBatis 3.6.0, Hibernate ORM 7.4.18, H2 2.4.240, pgjdbc 42.7.15, 도커 `postgres:16`): `real/RealOrmLab.java`(⑦~⑬, 두 번 실행해 같음). ⑪의 페이지는 Hibernate 7.2.26·7.3.13·7.4.0·7.4.18로 나눠 비교
- Hibernate ORM 7.4 "What's New"(컬렉션 fetch와 `setMaxResults` 조합, `org.hibernate.limitInMemory` 힌트), 스프링 부트 4.2.1 의존성 목록(Hibernate 7.4.18)
- 실행 확인(JDK 25.0.4.1, H2 2.2.220, PostgreSQL 16.15): `OrmLab.java`(① 네 방식의 결과와 실행 SQL, ② H2·PostgreSQL의 예외 번역과 SQLState·오류 코드, ③ `#{}`·`${}`로 만들어진 SQL, ④ 식별자 지도·변경 감지·쓰기 지연의 SQL 개수, ⑤ 지연 로딩·배치 페치·join fetch의 SQL 개수와 시간, ⑥ 세션 밖 지연 로딩; 네 번 실행, 시간 말고는 같음), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- 스프링 프레임워크 문서 "Data Access with JDBC"(`JdbcTemplate`, `JdbcClient`, `SQLExceptionTranslator`), 스프링 부트 문서(`spring.jpa.open-in-view`), Spring Framework 7.0·Spring Boot 4.0 출시 공지(2025-11)
- MyBatis 3 문서(`#{}`와 `${}`, `mapUnderscoreToCamelCase`, 동적 SQL)
- Jakarta Persistence 3.2 명세(영속성 컨텍스트, 기본 fetch 전략, `FlushModeType.AUTO`), Hibernate ORM 7.0 사용자 가이드(`@DynamicUpdate`, `@BatchSize`, `default_batch_fetch_size`, 컬렉션 fetch와 페이지 경고, 프록시), Hibernate ORM 7 출시 글(2025)
