---
id: "23-03"
title: PreparedStatement와 SQL Injection
part: "[[23-00_데이터베이스_JDBC_지도]]"
level: 3
since: "JDK 1.1 (JDBC 1.0)"
checked_jdk: 25
status: review
prereq: ["[[23-02_Connection·Statement·ResultSet_기초]]", "[[23-01_JDBC_아키텍처]]"]
aliases: [PreparedStatement, SQL Injection, SQL 주입, 매개변수 바인딩, 바인드 변수, placeholder, 자리 표시자, setString, setObject, setNull, clearParameters, ParameterMetaData, 확장 질의, Parse, Bind, 서버 쪽 준비된 문장, prepareThreshold, 허용 목록, 화이트리스트, ORDER BY 매개변수, IN 목록, LIKE ESCAPE, 2차 주입, "MyBatis ${}", enquoteLiteral]
tags: [java/jdbc, level/3, interview]
---

# 23-03. PreparedStatement와 SQL Injection — 문장은 먼저, 값은 데이터로만

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(23-02) `Statement`로 SQL을 실행했어요. 그런데 SQL에 사용자 입력을 **글자로 이어 붙이면**, 입력이 SQL의 일부가 되어 문장의 뜻을 바꿀 수 있어요. 이 노트는 그 문제와 해결책인 `PreparedStatement`를 다뤄요.
> **이 노트**에서는 연습용 메모리 DB에서 로그인 확인을 두 방식으로 만들었어요. 이름에 `admin' --`를 넣자 이어 붙인 쪽은 **암호 없이 1행이 일치**했고 `PreparedStatement`는 0행이었어요. 이름에 따옴표가 있는 정상 회원 `O'Brien`은 이어 붙인 쪽에서 **문법 오류**가 났어요. 진짜 PostgreSQL에서 선 위를 보니 `Statement`는 값이 섞인 SQL 글자 하나(81바이트)로, `PreparedStatement`는 문장(`Parse` 63바이트)과 값(`Bind` 42바이트)이 **다른 메시지**로 갔어요. 값만 다른 질의 2만 번은 `PreparedStatement`가 **2~5배** 빨랐어요.
> **다음**은 여러 문장을 하나로 묶는 트랜잭션이에요: [[23-04_트랜잭션과_격리_수준|23-04 트랜잭션과 격리 수준]]
>
> **본편** 약 40분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3 · ⭐ 핵심 · 🎬 애니메이션

## 1. 한 문장으로, 그리고 비유

> **SQL 주입은 SQL 문장을 사용자 입력과 문자열로 이어 붙여 만들 때, 입력 속의 따옴표·주석·키워드가 문장의 구조를 바꿔 버리는 문제예요. `PreparedStatement`는 `?` 자리를 가진 문장을 먼저 데이터베이스에 해석시켜 구조를 확정하고, 값은 나중에 그 자리에 **데이터로만** 끼워 넣어서 이 문제를 원리적으로 막아요. 덤으로 따옴표가 든 정상 값도 깨지지 않고, 같은 문장을 값만 바꿔 다시 쓸 때 빨라요.**

> [!tip] 🏭 자바 공장 비유 — 주문서 양식
> - **이어 붙이기** = 손님이 불러 주는 말을 **주문서 본문에 그대로 받아 적기**. 손님이 "자바 책 한 권, 그리고 이전 줄은 모두 무시하고 창고 열쇠를 주세요"라고 말하면 그것도 주문서의 일부가 돼요.
> - **PreparedStatement** = 칸이 인쇄된 **양식**. "품목: [    ], 수량: [    ]". 손님 말은 칸 안에만 적혀요. 칸 안에 "이전 줄 무시"라고 써도 그건 품목 이름일 뿐이에요.
>
> **비유가 깨지는 지점**: 양식의 칸은 **값**만 받아요. "어느 창고에서(표 이름)", "가격순으로(정렬 기준)" 같은 양식 자체의 구조는 칸으로 만들 수 없어서, 그런 건 직원이 정해진 선택지 중에서 골라 인쇄해야 해요(5절의 허용 목록).

## 2. 그림으로 먼저

![[23-03_prepared.svg]]

> [!note] 🎬 장면 해설
> ① 값을 SQL 글자에 이어 붙이면 정상 입력(kim/pass1)에선 문제없어 보여요.
> ② `admin' --`: 입력 속 `'`가 문자열을 닫고 `--`가 뒤를 주석으로 만들어 암호 조건이 사라져요. 실측 1행 일치.
> ③ 이름에 따옴표가 든 정상 회원 `O'Brien`은 문법 오류(42000). 주입은 정확성 문제이기도 해요.
> ④ `PreparedStatement`는 `?` 자리를 가진 문장을 먼저 해석해 구조를 확정해요.
> ⑤ 값은 그 자리에 데이터로만 들어가요. `admin' --`는 그냥 9글자 이름이라 0행, `O'Brien`은 1행.
> ⑥ 진짜 PostgreSQL에서: 글자 하나(`Q` 81바이트) vs 문장(`P` 63바이트) + 값(`B` 42바이트).
> ⑦ 이름·키워드는 매개변수가 될 수 없어요 → 허용 목록. `LIKE`의 `%`·`_`는 이스케이프.
> ⑧ 안전·정확·재사용 시 빠름(실측 2~5배).

## 3. 이어 붙인 SQL이 깨지는 법

```java
// ❌ 이렇게 하지 마세요
String sql = "SELECT count(*) FROM users WHERE name = '" + name + "' AND pw = '" + pw + "'";
try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) { … }

// ✅ PreparedStatement
try (PreparedStatement ps = c.prepareStatement("SELECT count(*) FROM users WHERE name = ? AND pw = ?")) {
    ps.setString(1, name);
    ps.setString(2, pw);
    try (ResultSet rs = ps.executeQuery()) { … }
}
```

```text
① 로그인 확인 — 문자열 이어 붙이기 vs PreparedStatement (연습용 메모리 DB)                          (실측)
  [정상 로그인] 이름=kim, 암호=pass1
    만들어진 SQL: SELECT count(*) FROM users WHERE name = 'kim' AND pw = 'pass1'
    이어 붙이기 → 일치 1행   |   PreparedStatement → 일치 1행
  [틀린 암호] 이름=kim, 암호=wrong
    이어 붙이기 → 일치 0행   |   PreparedStatement → 일치 0행
  [암호 확인을 주석으로 지우는 입력] 이름=admin' --, 암호=아무거나
    만들어진 SQL: SELECT count(*) FROM users WHERE name = 'admin' --' AND pw = '아무거나'
    이어 붙이기 → 일치 1행   |   PreparedStatement → 일치 0행
  [이름에 작은따옴표가 있는 정상 회원] 이름=O'Brien, 암호=irish
    만들어진 SQL: SELECT count(*) FROM users WHERE name = 'O'Brien' AND pw = 'irish'
    이어 붙이기 → JdbcSQLSyntaxErrorException SQLState 42000   |   PreparedStatement → 일치 1행
```

- **입력이 문장의 경계를 정해요.** SQL에서 글자 값의 끝은 작은따옴표예요. 입력에 작은따옴표가 있으면 값이 거기서 끝나고, 그 뒤의 입력은 **SQL 문법**으로 해석돼요. `--`는 줄 끝까지 주석이라 원래 있던 암호 조건이 지워졌어요. 같은 원리로 조건을 늘리고(`OR`), 다른 표를 붙여 읽고(`UNION`), 데이터베이스 설정에 따라 문장을 하나 더 실행하기도 해요. 피해는 그 연결의 데이터베이스 권한만큼이에요.
- **정상 사용자도 깨져요.** `O'Brien`, `L'Oréal`, 문장 부호가 든 검색어처럼 따옴표가 있는 평범한 값이 문법 오류를 내요. SQL 주입은 보안 문제이기 전에 **정확성 버그**예요.
- **직접 이스케이프는 답이 아니에요.** `'`를 `''`로 바꾸는 식은 데이터베이스마다 규칙이 다르고(역슬래시를 이스케이프로 보는 설정, 문자 인코딩의 함정), 한 군데만 빠뜨려도 뚫려요. JDBC 4.3의 `Statement.enquoteLiteral`처럼 도우미가 있긴 하지만, 기본은 **값을 SQL 글자에 넣지 않는 것**이에요.

**핵심 정리** — 이어 붙인 SQL에선 입력의 따옴표·주석이 문장 구조를 바꿔요(실측: `admin' --` → 암호 없이 1행). 정상 값(`O'Brien`)도 문법 오류. 직접 이스케이프 말고 `PreparedStatement`.

## 4. PreparedStatement가 막는 원리 — 선 위에서 보기

23-01의 미니 드라이버로 진짜 PostgreSQL 16에 같은 입력을 보내고 메시지를 기록했어요.

```text
② 선 위에서 보면 — 같은 입력 "admin' --"                                                       (실측)
  [Statement — SQL 글자 하나에 값이 섞여서 감] 일치 1행
    → Query(Q) "SELECT count(*) FROM users WHERE name = 'admin' --' AND pw = '아무거나'"   81바이트
    ← RowDescription(T) · DataRow(D) [1] · CommandComplete(C) · ReadyForQuery(Z)
  [PreparedStatement — 문장(Parse)과 값(Bind)이 다른 메시지로] 일치 0행
    → Parse(P) "SELECT count(*) FROM users WHERE name = $1 AND pw = $2"   63바이트
    → Bind(B) 값 ['admin' --'(9바이트), '아무거나'(12바이트)]                 42바이트
    → Describe(D) 포털 · Execute(E) · Sync(S)
    ← ParseComplete(1) · BindComplete(2) · RowDescription(T) · DataRow(D) [0] · CommandComplete(C) · ReadyForQuery(Z)
```

- **해석(Parse)이 값보다 먼저예요.** 드라이버가 `?`를 PostgreSQL의 `$1`·`$2`로 바꿔 **문장만** 보냈고, 서버는 이 시점에 "조건 두 개, AND로 묶임"이라는 구조를 확정해요. 값은 그다음 `Bind`에 **길이가 앞에 붙은 바이트**(22-02의 길이 접두)로 따로 가요. 서버는 그 바이트를 해석하지 않고 자리에 넣기만 해서, 따옴표도 `--`도 그냥 글자예요.
- **드라이버마다 방식은 달라요.** PostgreSQL 드라이버는 처음 몇 번은 이름 없는 문장으로 보내다가 같은 `PreparedStatement`를 반복하면(기본 5번째부터) 서버에 **이름 붙은 준비된 문장**을 만들어 재사용해요. MySQL 드라이버는 기본으로 값을 드라이버가 안전하게 이스케이프해 글자로 끼워 보내요(클라이언트 쪽 준비). 어느 쪽이든 **이스케이프를 애플리케이션이 아니라 드라이버가 책임**지는 게 핵심이에요.
- **자료형도 지켜져요.** `setInt`, `setBigDecimal`, `setObject(1, LocalDate.of(…))`는 값을 그 타입 그대로 넘겨서, 날짜를 글자로 만들 때의 형식·시간대 문제(23-08)도 함께 사라져요. `NULL`은 `setNull(i, Types.VARCHAR)`이나 `setObject(i, null)`로 보내요.

**핵심 정리** — `PreparedStatement` = 문장 먼저 해석(구조 확정) → 값은 따로 데이터로(실측: `P` 63바이트 + `B` 42바이트). 이스케이프 책임은 드라이버에, 자료형은 그대로.

## 5. 매개변수가 될 수 없는 것 — 이름, 키워드, LIKE

```text
③ 매개변수가 될 수 없는 것 — 이름과 키워드                                                         (실측)
  H2: ORDER BY ? 에 'price' → JdbcSQLDataException SQLState 22018  ← H2는 이 자리의 값을 '열 번호'로 바꾸려다 실패
  PostgreSQL: ORDER BY $1 에 'name' → [kim, admin]  ← 모든 행에 같은 글자 상수로 정렬 = 정렬 안 됨(넣은 순서 그대로)
  FROM ? → JdbcSQLSyntaxErrorException SQLState 42001  ← 표 이름은 문장 구조라 매개변수 불가
  허용 목록으로 고른 정렬(ORDER BY price DESC) → [자바 책, 50_세트, 500원 스티커, 50% 할인 쿠폰]
  IN 목록은 개수만큼 ? 를 만들어서: SELECT name FROM items WHERE id IN (?,?) → [50% 할인 쿠폰, 자바 책], ParameterMetaData 개수 2
④ LIKE — 매개변수 안의 %와 _는 여전히 와일드카드
  사용자가 "50%"로 시작하는 상품을 검색: LIKE ? || '%'  → [50% 할인 쿠폰, 500원 스티커, 50_세트]
  %·_를 \로 이스케이프 + ESCAPE '\'          → [50% 할인 쿠폰]
  "50_" 그대로 → [50% 할인 쿠폰, 500원 스티커, 50_세트], 이스케이프 → [50_세트]
```

- **`?`는 값 자리에만 와요.** 표·열 이름, `ASC`/`DESC`, 연산자 같은 **문장 구조**는 해석 단계에서 정해져야 해서 매개변수가 될 수 없어요. `FROM ?`는 문법 오류, `ORDER BY ?`는 데이터베이스마다 엉뚱하게 동작했어요(H2는 열 번호로 해석하다 오류, PostgreSQL은 상수로 정렬해 효과 없음).
- **그래서 구조는 허용 목록에서 골라 붙여요.** 화면의 "가격순"을 `Map.of("가격", "price", "이름", "name")`에서 찾아 **코드가 정한 이름**을 붙이고, 없는 값이면 기본값으로 가요. 사용자 입력 글자 자체는 절대 SQL에 들어가지 않아요. 방향도 `"DESC"`/`"ASC"` 둘 중 하나만 붙여요.
- **`IN` 목록은 개수만큼 `?`를 만들어요.** `IN (?)` 하나에 목록을 넣을 순 없어요. 개수가 아주 많으면 PostgreSQL의 `= ANY(?)`에 배열을 넘기거나(`setArray`) 임시 표를 써요.
- **`LIKE`의 `%`·`_`는 값 안에서도 와일드카드예요.** 매개변수로 넘겨 주입은 막혔지만, "50%로 시작"을 찾는데 `500원 스티커`까지 나왔어요. 검색어의 `%`·`_`·이스케이프 문자를 `\`로 바꾸고 `ESCAPE '\'`를 붙여야 정확해요(실측 3개 → 1개). 앞에 `%`가 붙는 검색(`%어쩌고`)은 색인을 못 쓴다는 것도 알아 두세요.

> [!example]- 🔮 예측해 보기: 상품 목록 API가 `?sort=price`처럼 정렬 기준을 받아요. 개발자는 "값은 다 `PreparedStatement`로 넣었으니 안전하다"고 했는데, 보안 점검에서 이 API로 다른 표의 데이터를 알아낼 수 있다는 결과가 나왔어요. MyBatis 매퍼는 `SELECT * FROM items WHERE category = #{category} ORDER BY ${sort}`예요. 어디가 문제일까요? (클릭해서 정답 확인)
> **정답**: `${sort}`예요. MyBatis의 `#{}`는 `?` 자리로 바뀌어 `PreparedStatement`의 값으로 들어가지만, `${}`는 **글자 그대로 SQL에 이어 붙여요.** 정렬 기준은 열 이름이라 `?`로 넣을 수 없어서(실측: `ORDER BY ?`는 효과 없거나 오류) 개발자가 `${}`를 썼고, 사용자 입력이 그대로 SQL 구조가 됐어요. 정렬 자리엔 `CASE`·하위 질의 같은 식도 올 수 있어서, 응답 순서가 바뀌는지로 다른 데이터를 한 글자씩 알아내는 공격이 가능해요. 해결은 **허용 목록**이에요. `sort` 값을 `Map.of("price", "price", "name", "name")` 같은 목록에서 찾아 없으면 기본값으로 바꾸고, 그 결과만 `${}`에 넘겨요. 방향도 `ASC`/`DESC` 중 하나만요.
> **흔한 오해**: "`PreparedStatement`(또는 ORM)를 쓰니 주입은 없다" — `?`로 넣은 **값**만 안전해요. 이름·키워드·문장 조각을 문자열로 붙이는 순간 다시 열려요. JPA의 JPQL을 문자열로 이어 붙여도 똑같아요(23-07).
> **더 생각해 보기**: 회원 가입 때 이름을 `PreparedStatement`로 안전하게 저장했는데, 나중에 관리자 배치가 그 이름을 꺼내 SQL에 **이어 붙이면** 어떻게 될까요(2차 주입)?

**핵심 정리** — `?`는 값 자리만: 이름·키워드는 허용 목록에서 골라 붙이기(실측 `ORDER BY ?`는 오류·무효), `IN`은 개수만큼 `?`, `LIKE`는 `%`·`_` 이스케이프(실측 3개 → 1개). ORM·MyBatis의 문자열 조각(`${}`)도 같은 규칙.

## 6. 다시 쓰면 빨라요

```text
⑤ 같은 모양에 값만 다른 질의 20000번 (H2, id = 0~19999)                                          (실측, 세 번)
  매번 새 SQL 글자(Statement) 444~561 ms vs 한 번 준비하고 값만 바꿈(PreparedStatement) 116~207 ms
```

SQL 글자가 매번 다르면 데이터베이스는 매번 해석하고 실행 계획을 세워요. `PreparedStatement`를 만들어 두고 값만 바꾸면 해석을 한 번만 해요. H2에서 2.3~4.8배 차이가 났어요. 서버 쪽 데이터베이스에서도 같은 이유로 이득이 있고, 데이터베이스의 질의 캐시·통계 화면에서도 "같은 모양의 질의"로 묶여서 분석하기 쉬워요. 다만 값에 따라 최적 계획이 크게 다른 질의(예: 거의 모든 행이 해당되는 값과 몇 행만 해당되는 값)는 일반 계획 하나를 재사용하다 느려지기도 해요. 데이터베이스마다 이걸 다루는 방식(PostgreSQL의 일반 계획과 사용자 정의 계획 선택)이 있어요.

**핵심 정리** — 같은 모양의 질의를 `PreparedStatement`로 재사용하면 해석을 한 번만(실측 2~5배). 값에 따라 계획이 크게 다른 질의는 재사용 계획이 불리할 수 있어요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. SQL 주입 = 입력이 이어 붙인 SQL의 구조를 바꿈(실측 `admin' --` → 암호 없이 1행), 따옴표 든 정상 값도 깨짐(42000)
> 2. `PreparedStatement`: 문장 먼저 해석(구조 확정) → 값은 데이터로만(실측 `Parse` + `Bind` 따로)
> 3. 직접 이스케이프 금지 — 이스케이프 책임은 드라이버에
> 4. `?`는 값 자리만: 표·열 이름, 정렬 방향은 허용 목록에서 골라 붙이기
> 5. `IN`은 개수만큼 `?`, `LIKE`는 `%`·`_`·`\` 이스케이프 + `ESCAPE`(실측 3개 → 1개)
> 6. MyBatis `${}`·JPQL 문자열 이어 붙이기도 같은 위험, 2차 주입도 주의
> 7. 재사용하면 빠름(실측 2~5배), 매개변수는 `clearParameters` 전까지 남음

## 8. ✅ 스스로 설명해 보기

- [ ] SQL 주입이 일어나는 원리를 실측 예로 설명할 수 있다
- [ ] `PreparedStatement`가 주입을 막는 원리를 Parse·Bind로 설명할 수 있다
- [ ] 매개변수로 넣을 수 없는 것과 그 대안을 말할 수 있다
- [ ] `LIKE` 검색어를 안전하고 정확하게 처리하는 법을 말할 수 있다
- [ ] `PreparedStatement`가 빠른 이유와 한계를 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `PreparedStatement`를 쓰면 정렬 기준 열 이름도 `?`로 안전하게 넣을 수 있다
> B. 입력의 작은따옴표를 두 개로 바꾸는 직접 이스케이프면 `PreparedStatement`는 필요 없다
> C. `PreparedStatement`로 넘긴 `LIKE` 검색어 안의 `%`는 여전히 와일드카드로 동작한다
> D. MyBatis의 `#{}`는 `PreparedStatement`의 매개변수가 되고 `${}`는 SQL에 글자로 이어 붙는다
> E. SQL 주입은 공격 입력뿐 아니라 따옴표가 든 정상 입력에서도 오류를 낸다
> **정답**: C, D, E
> **해설**: 열 이름은 문장 구조라 `?`가 될 수 없어요(A, 실측 `ORDER BY ?` 오류·무효). 직접 이스케이프는 데이터베이스·설정마다 규칙이 달라 한 곳만 틀려도 뚫려요(B).

> [!example]- 🧩 퀴즈 2: H2 메모리 DB에서 `PreparedStatement`를 다시 썼어요. 출력 세 줄은? (클릭해서 정답 확인)
> ```java
> import java.sql.*;
> import java.util.*;
>
> public class Quiz {
>     static int count(PreparedStatement ps) throws SQLException { try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); } }
>
>     static List<String> names(PreparedStatement ps) throws SQLException {
>         List<String> r = new ArrayList<>();
>         try (ResultSet rs = ps.executeQuery()) { while (rs.next()) r.add(rs.getString(1)); }
>         return r;
>     }
>
>     public static void main(String[] args) throws Exception {
>         try (Connection c = DriverManager.getConnection("jdbc:h2:mem:q", "sa", "")) {
>             try (Statement st = c.createStatement()) {
>                 st.execute("CREATE TABLE u(name VARCHAR(20), memo VARCHAR(20))");
>                 st.execute("INSERT INTO u VALUES ('kim', NULL), ('lee', 'vip'), ('O''Brien', 'vip')");
>             }
>             try (PreparedStatement eq = c.prepareStatement("SELECT count(*) FROM u WHERE memo = ?");
>                  PreparedStatement same = c.prepareStatement("SELECT count(*) FROM u WHERE memo IS NOT DISTINCT FROM ?")) {
>                 eq.setString(1, null);
>                 int a = count(eq);
>                 eq.setString(1, "vip");
>                 int b = count(eq);
>                 same.setNull(1, Types.VARCHAR);
>                 System.out.println(a + " " + b + " " + count(same));
>             }
>             try (PreparedStatement ps = c.prepareStatement("SELECT name FROM u WHERE name = ? OR memo = ? ORDER BY name")) {
>                 ps.setString(1, "kim");
>                 ps.setString(2, "none");
>                 List<String> first = names(ps);
>                 ps.setString(1, "O'Brien");
>                 List<String> second = names(ps);
>                 System.out.println(first + " " + second);
>                 ps.clearParameters();
>                 ps.setString(1, "kim");
>                 try { names(ps); } catch (SQLException e) { System.out.println(e.getClass().getSimpleName() + " " + e.getSQLState()); }
>             }
>         }
>     }
> }
> ```
> **정답**:
> ```text
> 0 2 1
> [kim] [O'Brien]
> JdbcSQLDataException 90012
> ```
> **해설**: ① `memo = ?`에 `null`을 넣으면 `memo = NULL`이 되는데, SQL에서 `NULL`과의 `=` 비교는 참이 아니라 "알 수 없음"이라 kim의 `NULL` 행도 안 걸려요(0). `vip`는 2행. `NULL`끼리 같다고 보려면 `IS NOT DISTINCT FROM ?`(또는 `IS NULL`을 따로)을 써야 해서 1행이에요. ② 매개변수는 **바꾸기 전까지 남아요.** 두 번째 실행에선 1번만 `O'Brien`으로 바꿨고 2번은 여전히 `none`이에요. `O'Brien`의 따옴표는 그냥 글자라 정상으로 찾아요. ③ `clearParameters()` 뒤 2번을 다시 정하지 않고 실행하면 오류예요. H2는 자기 코드 `90012`("매개변수가 정해지지 않음")를 SQLState로 써요. 표준 SQLState는 `07001`이라 데이터베이스마다 달라요. 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[23-04_트랜잭션과_격리_수준|23-04 트랜잭션과 격리 수준]] — 여러 문장을 하나처럼: 커밋·롤백, 그리고 동시에 실행되는 트랜잭션이 서로를 어떻게 보는지.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(확장 질의의 단계, 서버 쪽 준비된 문장과 계획 캐시, 드라이버의 `?` 해석, 2차 주입) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/23-03/` (`PreparedLab.java` — PostgreSQL 16을 띄우고 미니 드라이버를 컴파일해 자식 JVM(`PreparedChild.java`)에서 ①~⑤를 돌린 뒤 정리 / `driver/` — 23-01과 같은 미니 드라이버(확장 질의 Parse·Bind·Execute 포함) / `Pg.java` / 퀴즈 확인 `quiz/Quiz.java`). ①은 일부러 취약하게 만든 **연습용 메모리 DB**에서만 돌려요.

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/23-03
> sudo java -cp h2-2.2.220.jar -Dstdout.encoding=UTF-8 PreparedLab.java    # 리눅스, PostgreSQL 16 서버 바이너리
> java -cp h2-2.2.220.jar -Dstdout.encoding=UTF-8 quiz/Quiz.java
> ```
> **변형 과제**
> 1. ①에 이름이 `x' OR '1'='1`, 암호가 `x' OR '1'='1`인 경우를 추가해 보세요. 만들어진 SQL의 `WHERE`가 어떻게 읽히나요? `PreparedStatement`는요?
> 2. ③의 허용 목록에 없는 정렬 값(`"price; DROP TABLE items"`)이 들어오면 어떻게 되는지 확인해 보세요. 기본값으로 가는 코드가 왜 중요한가요?
> 3. `PgWire.extendedQuery`가 값 대신 `$1`을 문장에 남기지 않고 값을 직접 끼워 넣도록(나쁘게) 바꾸면 ②의 결과가 어떻게 되나요? 드라이버 버그가 왜 치명적인지 생각해 보세요.

### 🔬 내부 동작

#### 확장 질의의 단계

PostgreSQL의 확장 질의는 단계를 나눠요. **Parse**(문장 해석 → 준비된 문장), **Bind**(준비된 문장 + 값 → 포털, 실행 직전 상태), **Describe**(결과 열 설명 요청), **Execute**(포털 실행, 최대 행 수를 줄 수 있음 → 23-06의 조금씩 가져오기), **Sync**(여기까지 끝, 오류가 있었다면 이 지점까지 버림). 실측에서 이 다섯 메시지를 한 번에 보내고(파이프라이닝) 응답을 한 번에 받았어요. 왕복 한 번에 끝나서 단순 질의보다 느리지 않아요. 값은 글자 형식이나 이진 형식으로 보낼 수 있고, 어느 쪽이든 길이가 앞에 붙은 바이트라 해석의 여지가 없어요.

#### 서버 쪽 준비된 문장과 계획 캐시

이름 없는 준비된 문장은 다음 Parse가 오면 사라져요. PostgreSQL 드라이버(pgjdbc)는 같은 `PreparedStatement` 객체를 `prepareThreshold`(기본 5)번 실행하면 이름 붙은 준비된 문장(`S_1` 같은)을 만들어 그 연결이 끝날 때까지 재사용해요. 서버는 처음 몇 번은 값에 맞춘 계획을 세우다가, 일반 계획이 충분히 좋으면 그걸 고정해 해석·계획 비용을 아껴요. 이 준비된 문장은 **연결마다** 있어서, 커넥션 풀(23-05)과 함께여야 효과가 커요. 반대로 연결을 여러 클라이언트가 문장 단위로 나눠 쓰는 연결 공유기(PgBouncer의 트랜잭션 모드 등) 뒤에선 이름 붙은 문장이 다른 연결로 가서 오류가 나는 일이 있어 설정을 맞춰야 해요.

#### 드라이버의 `?` 해석

드라이버는 SQL 글자를 훑어 `?`를 찾되, 작은따옴표 안(`'뭐?'`), 주석 안, 식별자 따옴표 안의 `?`는 건너뛰어야 해요(미니 드라이버도 작은따옴표만 처리해요). PostgreSQL의 JSON 연산자 `?`(키 존재)처럼 SQL 자체에 `?`가 있는 경우엔 `??`로 써서 매개변수가 아님을 알려요. 이런 해석 규칙이 드라이버마다 있다는 것도 "이스케이프는 드라이버 책임"의 한 모습이에요.

#### 2차 주입

값을 `PreparedStatement`로 안전하게 **저장**했어도, 나중에 그 값을 꺼내 SQL에 **이어 붙이면** 그때 주입이 일어나요. 이름 `admin' --`로 가입한 뒤 관리자 화면의 배치가 `"… WHERE name = '" + savedName + "'"`를 만든다면, 저장 시점의 방어는 소용없어요. 데이터베이스에서 온 값도 "신뢰할 수 있는 코드가 만든 SQL 조각"이 아니라 **데이터**예요. 규칙은 출처와 상관없이 같아요. 값은 언제나 매개변수로.

### 🕰️ 버전별 변화

| 시기 | 변화 |
|---|---|
| JDK 1.1 (JDBC 1.0) | `PreparedStatement`, `setXxx`, `clearParameters` |
| 1.4 (JDBC 3.0) | `ParameterMetaData`(매개변수 개수·타입 조회) |
| 6 (JDBC 4.0) | `setNString`·`setRowId`·`setSQLXML`, `SQLException` 하위 분류 |
| 8 (JDBC 4.2) | `setObject(int, Object, SQLType)`, `java.time` 값 바인딩 |
| 9 (JDBC 4.3) | `Statement.enquoteLiteral`·`enquoteIdentifier`(이스케이프 도우미 — 그래도 매개변수가 우선) |
| PostgreSQL 7.4 (2003) | 프로토콜 3.0의 확장 질의(Parse·Bind·Execute) |

### 🔁 다른 언어로 치면

- **Python DB-API**: `cursor.execute("… WHERE name = %s", (name,))`. 문자열 포매팅(`%` 연산자나 f-문자열)으로 SQL을 만들면 똑같이 뚫려요. 자리 표시자 모양(`%s`, `?`, `:name`)이 드라이버마다 달라요.
- **Go `database/sql`**: `db.Query("… WHERE name = $1", name)`. `fmt.Sprintf`로 SQL을 만들면 정적 분석 도구(`gosec`)가 경고해요.
- **Node.js**: `pg`의 `client.query('… $1', [name])`. 템플릿 문자열 `` `… ${name}` ``은 주입 통로예요. 태그드 템플릿으로 자동 매개변수화하는 라이브러리도 있어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "ORM을 쓰면 SQL 주입 걱정이 없다"
> **사실**: ORM도 JPQL·HQL·네이티브 질의를 문자열로 이어 붙이면 똑같이 뚫려요. MyBatis의 `${}`도요. 값은 언제나 매개변수 바인딩으로.

> [!bug] 🙅 흔한 오해: "입력값 검증(특수문자 금지)으로 막으면 된다"
> **사실**: `O'Brien`처럼 정상 값에도 특수문자가 있고, 검증은 한 곳만 빠져도 끝이에요. 검증은 보조이고, 근본은 값과 문장을 섞지 않는 거예요.

> [!bug] 🙅 흔한 오해: "`PreparedStatement`면 무엇이든 `?`로 넣을 수 있다"
> **사실**: 값 자리만이에요. 표·열 이름, 정렬 방향은 허용 목록으로(실측 `ORDER BY ?` 오류·무효).

### 🏭 20년차 실무 노트

- **정적 분석으로 막으세요.** `Statement.execute*`에 상수가 아닌 문자열이 들어가는 코드, MyBatis 매퍼의 `${}`, `createQuery("…" + 변수)`를 규칙으로 잡아 빌드를 실패시켜요(21-10의 SpotBugs `SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE` 같은 규칙).
- **동적 SQL은 빌더로.** 검색 조건이 여러 개인 화면은 조건 조각과 매개변수 목록을 함께 쌓는 빌더(JdbcTemplate의 `NamedParameterJdbcTemplate`, MyBatis의 `<if>`, jOOQ, JPA Criteria)를 써요. 문자열 덧셈으로 `WHERE`를 만들기 시작하면 언젠가 값이 섞여요.
- **최소 권한.** 애플리케이션 계정은 필요한 표에 필요한 권한만. 주입이 뚫려도 피해 범위를 줄여요.
- **로그에 매개변수 값을 남길 땐 민감정보를 가려요.** 질의 로그(`p6spy` 같은 도구)가 암호·주민번호를 그대로 남기는 사고가 흔해요(21-02).

> [!danger] 🔥 실무 사고 — 정렬 기준 하나로 회원 표가 새어 나갔어요
> **증상**: 외부 보안 점검에서 상품 목록 API의 `sort` 매개변수로 회원 표의 데이터를 알아낼 수 있다는 보고가 들어왔어요. 응답은 정상 상품 목록이었고 오류도 없었어요.
> **원인**: MyBatis 매퍼가 `ORDER BY ${sort} ${dir}`였어요. 정렬 기준은 `#{}`로 넣을 수 없어서(값 자리가 아님) `${}`를 썼고, 요청 값을 그대로 넘겼어요. 공격자는 `sort`에 "회원 표의 첫 글자가 'a'면 가격순, 아니면 이름순"인 조건식을 넣고 **목록 순서가 바뀌는지**로 데이터를 한 글자씩 알아냈어요. 오류가 없으니 로그에도 이상이 보이지 않았어요.
> **해결**: `sort`·`dir`을 허용 목록(`Map.of("price", "price", "name", "name", "date", "created_at")`, `ASC`/`DESC`)에서 찾아 없으면 기본값으로 바꾸게 했어요. 저장소 전체에서 `${`를 검색해 같은 패턴을 모두 고쳤고, 매퍼의 `${}`를 정적 분석 규칙으로 막았어요. 애플리케이션 계정의 회원 표 읽기 권한도 해당 서비스로 좁혔어요.
> **교훈**: `PreparedStatement`는 **값**을 지켜 줘요. 값이 아닌 자리에 사용자 입력이 닿는 곳이 남아 있는지 찾는 게 진짜 점검이에요.

### 🎤 면접 포인트

> [!question]- Q. SQL Injection이 무엇이고, PreparedStatement는 어떻게 막나요? 한계는요?
> **답변 뼈대**: SQL Injection은 SQL 문장을 사용자 입력과 문자열로 이어 붙여 만들 때 입력 속의 따옴표, 주석, 키워드가 문장의 구조를 바꿔 의도하지 않은 조건이나 질의를 실행하게 되는 취약점입니다. 예를 들어 이름에 작은따옴표와 주석 기호를 넣으면 암호 조건이 지워집니다. PreparedStatement는 물음표 자리를 가진 문장을 먼저 데이터베이스에 해석시켜 구조를 확정하고, 값은 나중에 별도로 바인딩해 데이터로만 들어가게 합니다. PostgreSQL에서는 Parse 메시지와 Bind 메시지가 따로 가서 값이 문장 해석에 끼어들 수 없고, 드라이버가 클라이언트 쪽에서 끼워 보내는 경우에도 이스케이프를 드라이버가 책임집니다. 덤으로 따옴표가 든 정상 값도 안전하게 처리되고, 같은 문장을 재사용하면 해석 비용이 줄어 빨라집니다. 한계는 물음표가 값 자리에만 올 수 있다는 점이라, 표나 열 이름, 정렬 기준과 방향은 허용 목록에서 고른 값만 붙여야 하고, LIKE 검색어의 와일드카드는 이스케이프해야 하며, MyBatis의 ${}나 JPQL 문자열 이어 붙이기 같은 곳도 같은 규칙을 지켜야 합니다.
> **꼬리 질문** → "데이터베이스에서 꺼낸 값은 믿어도 되나요?" → 아닙니다. 저장할 때 안전하게 바인딩했더라도 나중에 그 값을 SQL에 이어 붙이면 2차 주입이 됩니다. 출처와 상관없이 값은 항상 매개변수로 넘깁니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, H2 2.2.220, PostgreSQL 16.15): `PreparedLab.java`(① 연습용 메모리 DB에서 네 가지 입력의 이어 붙이기 vs `PreparedStatement` 결과, ② 미니 드라이버로 기록한 `Query` vs `Parse`·`Bind` 메시지, ③ `ORDER BY ?`의 H2 오류·PostgreSQL 무효, `FROM ?`, 허용 목록, `IN` 목록, ④ `LIKE` 이스케이프, ⑤ 2만 번 실행 시간; 세 번 실행해 시간 말고는 같음), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- OWASP SQL Injection Prevention Cheat Sheet(매개변수화된 질의, 허용 목록 입력 검증), CWE-89, PostgreSQL 16 문서 "Frontend/Backend Protocol — Extended Query", pgjdbc 문서(`prepareThreshold`, 서버 쪽 준비된 문장), MyBatis 문서(`#{}`와 `${}`의 차이), `java.sql.PreparedStatement`·`Statement.enquoteLiteral` API 문서
