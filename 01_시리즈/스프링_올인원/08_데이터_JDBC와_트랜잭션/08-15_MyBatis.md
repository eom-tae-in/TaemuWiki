---
id: "08-15"
title: "MyBatis와 스프링 (SQL 매퍼)"
part: "08 JDBC와 트랜잭션"
track: "데이터"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-11-11
versions: "Spring Framework 7.0 · Spring Boot 4.1 · MyBatis 3.5.19 · mybatis-spring 4.1 · mybatis-spring-boot-starter 4.1.0 (예제는 Boot 4.1.1 · H2 2.4 · JDK 21에서 실행 확인)"
tags: [spring, spring/data]
---

# 08-15. MyBatis와 스프링 (SQL 매퍼)

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 한국 실무(특히 SI·공공)에서 많이 쓰는 MyBatis는 어떻게 스프링과 엮일까?
>
> 이 장을 마치면,
> - **SQL 매퍼**와 **ORM**의 차이를 Spring Café 예제로 **설명할 수 있어요**
> - `mybatis-spring-boot-starter`로 Mapper 인터페이스·XML·애노테이션 매핑을 **설정할 수 있어요**
> - `<if>` · `<choose>` · `<where>` · `<foreach>`로 **동적 SQL**을, `resultMap`으로 **1:N 조회**를 **쓸 수 있어요**
> - MyBatis가 `SqlSessionTemplate`으로 **스프링 트랜잭션에 참여하는 원리**를 **설명할 수 있어요**
> - `#{}`와 `${}`의 차이를 알고 **SQL 인젝션을 막을 수 있어요**
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[08-02_JdbcTemplate과_JdbcClient|08-02 JdbcTemplate]], [[08-05_스프링_트랜잭션_추상화|08-05 트랜잭션 동기화]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 · MyBatis 3.5 (확인 2026-11-11)

> **한 줄 요약**: MyBatis는 **SQL은 개발자가 직접 쓰고**, 그 SQL의 파라미터 바인딩과 결과→객체 매핑을 대신해 주는 **SQL 매퍼**예요. 스프링과는 `SqlSessionTemplate`이 08-05의 트랜잭션 보관함을 써서 이어지기 때문에, `@Transactional`·`JdbcClient`·JPA와 **같은 트랜잭션**에서 함께 쓸 수 있어요. 단, `${}`는 SQL을 그대로 이어 붙이니 **값에는 반드시 `#{}`**예요.

🗺 **지금 어디쯤?** `데이터` › `08 JDBC와 트랜잭션` › **MyBatis** — 앞 장에서 스키마를 관리하는 법을 봤어요. 이 장에서는 JDBC 위에서 SQL을 다루는 또 하나의 대표 도구 MyBatis를 보고, 다음 장에서는 JDBC · MyBatis · JPA · jOOQ · Spring Data JDBC 중 **무엇을 고를지** 정리해요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **SQL 매퍼(SQL mapper)** | 개발자가 쓴 SQL을 실행하고, **파라미터를 넣고 결과를 객체로 옮겨 주는** 도구. MyBatis가 대표 |
| **ORM** | 객체와 테이블을 **매핑해 두면** 도구가 SQL을 만들어 주는 기술. JPA·Hibernate([[09-01_ORM과_패러다임_불일치\|09-01]]) |
| **Mapper 인터페이스** | `findByName(String)` 같은 메서드만 선언한 인터페이스. MyBatis가 **프록시로 구현**해요 |
| **매퍼 XML** | SQL을 담는 XML 파일. 네임스페이스 = Mapper 인터페이스의 완전한 이름 |
| **동적 SQL** | 조건에 따라 SQL의 일부를 붙였다 뗐다 하는 기능. `<if>`, `<where>`, `<foreach>` … |
| **`resultMap`** | 컬럼과 객체 속성의 대응, 1:N 같은 **중첩 객체 조립 규칙**을 정의하는 XML |
| **`SqlSession`** | MyBatis에서 SQL을 실행하는 **세션**(커넥션 하나를 쥐고 있음) |
| **`SqlSessionTemplate`** | 스프링용 `SqlSession`. **트랜잭션 보관함**과 연결되고 스레드 안전해요 |
| **`#{}` / `${}`** | 값을 `?`로 **바인딩** / SQL 문자열에 **그대로 치환** |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**가 관공서 납품 버전을 만들게 됐어요. 요구 사항은 이래요. "SQL은 DBA가 **직접 검토**해야 하고, 통계 화면의 쿼리는 수십 줄짜리 조인과 조건이 많다."

`JdbcTemplate`으로 검색 화면을 만들면 이런 코드가 나와요.

```java
public List<Menu> search(String category, Integer maxPrice, List<String> names, String sort) {
    StringBuilder sql = new StringBuilder("select id, name, price, category from menu where 1 = 1");
    List<Object> params = new ArrayList<>();
    if (category != null) { sql.append(" and category = ?"); params.add(category); }       // ① 조건마다 문자열 이어 붙이기
    if (maxPrice != null) { sql.append(" and price <= ?"); params.add(maxPrice); }
    if (names != null && !names.isEmpty()) {
        sql.append(" and name in (").append(String.join(",", Collections.nCopies(names.size(), "?"))).append(")");
        params.addAll(names);
    }
    sql.append(" order by ").append("price".equals(sort) ? "price" : "id");               // ② 정렬도 문자열
    return jdbc.query(sql.toString(), MENU_MAPPER, params.toArray());
}
```

1. **SQL이 자바 코드에 흩어져요** — DBA가 검토하려면 자바 코드를 읽어야 해요. 완성된 SQL 모양이 한눈에 안 보여요.
2. **동적 조건이 지저분해요** — `where 1 = 1`, `?` 개수 맞추기, 앞뒤 `and` 처리… 실수하기 쉬워요.
3. **1:N 조립이 손으로** — 주문 + 주문 항목을 조인해 객체로 묶으려면 `ResultSetExtractor`로 직접 그룹핑해야 해요.

JPA는 SQL을 직접 쓰지 않는 쪽이라, "SQL을 사람이 통제하고 싶다"는 요구와는 반대 방향이에요.

**해결 아이디어**: SQL은 **SQL답게 별도 파일(XML)에** 두고, 동적 조건은 **태그**로, 결과 조립은 **선언적인 매핑 규칙**으로 하자. 자바 쪽은 **인터페이스 메서드 하나**로 부르기만 하자. 이게 MyBatis예요(2002년 iBATIS로 시작, 2010년 MyBatis로 이름이 바뀌었어요).

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> JPA는 **자동 주문 키오스크**예요. 메뉴판(엔티티 매핑)만 잘 만들어 두면 키오스크가 알아서 주방 주문서(SQL)를 써요. MyBatis는 **숙련된 직원이 손으로 쓰는 주문서 양식철**이에요. 양식(매퍼 XML)에는 빈칸(`#{}`)과 "손님이 원하면 이 줄을 추가"(`<if>`) 같은 규칙이 인쇄돼 있고, 직원은 빈칸만 채워 주방에 넘겨요. 주방에서 나온 음식(결과)은 **담는 법 안내서**(`resultMap`)대로 쟁반에 정리돼요.
>
> 주문서 양식철은 **매장 영수증 시스템**(스프링 트랜잭션)과 연결돼 있어서, 같은 주문의 다른 직원(`JdbcClient`, JPA)과 **같은 영수증**에 적혀요.
>
> **비유와 실제가 다른 점**: 양식의 빈칸 `#{}`는 주방에 **"빈칸 값"으로 따로** 전달돼 주문서 문장을 바꿀 수 없지만, `${}`는 손님이 불러 준 글자를 **주문서 문장에 그대로 받아 적는** 거라, 손님이 "…그리고 금고도 열어 줘"라고 말하면 그것도 적혀요(SQL 인젝션, 5.5). 그리고 키오스크(JPA)와 달리 양식철은 **"바뀐 음식만 다시 주문"(변경 감지)** 같은 일을 하지 않아요 — 쓰는 대로만 실행해요.

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 SQL 매퍼 vs ORM

| | **MyBatis (SQL 매퍼)** | **JPA (ORM)** |
|---|---|---|
| SQL | **개발자가 작성** | 프레임워크가 생성(필요하면 JPQL·네이티브) |
| 매핑 단위 | **SQL 결과 ↔ 객체** | **테이블 ↔ 엔티티** |
| 변경 감지·지연 로딩·1차 캐시 | 없음 (쓴 대로 실행) | 있음([[09-03_영속성_컨텍스트\|09-03]]) |
| 복잡한 조회·통계·DB 고유 기능 | 강함 | 약함(네이티브 쿼리로 우회) |
| 도메인 모델 중심 설계 | 약함 | 강함 |
| 학습 곡선 | SQL을 알면 낮음 | 영속성 컨텍스트 이해 필요 |
| 국내 사용처 | SI·공공(전자정부 표준프레임워크, [[99-07_전자정부_표준프레임워크\|99-07]]), 레거시 | 신규 서비스, 스타트업 |

### 4.2 구성 요소와 Boot 자동 구성

`org.mybatis.spring.boot:mybatis-spring-boot-starter`를 넣으면 `MybatisAutoConfiguration`이 이렇게 준비해요(`DataSource`가 하나일 때, `@ConditionalOnSingleCandidate(DataSource.class)`).

1. **`SqlSessionFactory`** — `SqlSessionFactoryBean`으로 만들어요. `mybatis.mapper-locations`의 XML과 `mybatis.configuration.*` 설정을 읽어요. 트랜잭션은 **`SpringManagedTransactionFactory`**로 스프링에 맡겨요.
2. **`SqlSessionTemplate`** — 스레드 안전한 `SqlSession` 구현이에요. 호출마다 보관함에서 현재 트랜잭션의 세션을 찾아 써요(4.4).
3. **Mapper 스캔** — `@SpringBootApplication`이 있는 패키지(자동 구성 패키지)에서 **`@Mapper`가 붙은 인터페이스**를 찾아 `MapperFactoryBean`으로 등록해요. 다른 패키지의 매퍼나 `@Mapper` 없는 인터페이스는 `@MapperScan("cafe.mapper")`으로 지정해요.
4. **Mapper 빈** — `MapperFactoryBean#getObject()`가 `sqlSessionTemplate.getMapper(인터페이스)`를 불러 **JDK 동적 프록시**를 만들어요(5.2 출력의 `$Proxy59`). 메서드를 부르면 프록시가 "인터페이스 이름 + 메서드 이름"으로 SQL을 찾아 실행해요.

자주 쓰는 설정이에요.

| 속성 | 뜻 |
|---|---|
| `mybatis.mapper-locations` | 매퍼 XML 위치. 예: `classpath:mapper/**/*.xml` |
| `mybatis.type-aliases-package` | `resultType`에 짧은 이름을 쓰게 할 패키지 |
| `mybatis.configuration.map-underscore-to-camel-case` | `member_name` 컬럼 → `memberName` 속성 자동 매핑. **켜 두는 게 사실상 표준** |
| `mybatis.configuration.default-fetch-size` · `default-statement-timeout` | 조회 fetch size · 문장 타임아웃 |

### 4.3 SQL을 쓰는 두 가지 방법

- **애노테이션** — `@Select("select ... where name = #{name}")`. 짧은 SQL에 적합해요.
- **XML** — 긴 SQL, 동적 SQL, `resultMap`. `<mapper namespace="Mapper 인터페이스의 완전한 이름">` 안에 `<select id="메서드 이름">`.

동적 SQL 태그는 네 개만 알아도 대부분 돼요.

| 태그 | 하는 일 |
|---|---|
| `<if test="조건">` | 조건이 참일 때만 그 부분을 붙여요 |
| `<where>` | 안쪽이 비어 있으면 `WHERE`를 아예 안 붙이고, 맨 앞의 `AND`·`OR`를 지워 줘요 |
| `<choose>` / `<when>` / `<otherwise>` | 자바의 `switch` |
| `<foreach collection item open separator close>` | 리스트를 `IN (?, ?, ?)`로 펼쳐요 |
| (그 밖에) `<set>`, `<trim>`, `<sql>` + `<include>` | UPDATE의 쉼표 처리, 앞뒤 정리, SQL 조각 재사용 |

### 4.4 스프링 트랜잭션에 참여하는 원리

1. `@Transactional` 메서드가 시작되면 트랜잭션 매니저가 커넥션을 보관함에 넣어요(08-05).
2. 매퍼 메서드 호출 → 매퍼 프록시 → `SqlSessionTemplate`. 템플릿은 `SqlSessionUtils.getSqlSession()`으로 보관함을 확인해요. **같은 트랜잭션에서 처음이면** 새 `SqlSession`을 만들고 `SqlSessionFactory`를 키로 보관함에 **함께 넣어요**. 다음 호출부터는 같은 세션을 써요.
3. 그 `SqlSession`이 커넥션이 필요할 때 `SpringManagedTransaction`이 **`DataSourceUtils.getConnection()`**을 불러요. 08-05의 바로 그 메서드라 **트랜잭션 커넥션**을 받아요. 그래서 `JdbcClient`·JPA와 같은 커넥션·같은 트랜잭션이에요(5.4 실행 확인).
4. 커밋·롤백은 **스프링 트랜잭션 매니저**가 해요. MyBatis 세션은 스스로 커밋하지 않고, 트랜잭션이 끝나면 동기화 콜백으로 닫혀요.
5. 트랜잭션이 **없을 때** 부르면 템플릿은 호출마다 세션을 열고, **실행 후 바로 커밋**하고 닫아요(자동 커밋처럼 동작).

예외도 연결돼요. `SqlSessionTemplate`은 `MyBatisExceptionTranslator`로 `SQLException`을 스프링의 `DataAccessException`으로 바꿔 던져요([[08-03_예외_추상화|08-03]]).

---

## 5. 🟡 코드로 보기

> 5.2~5.5는 Spring Boot 4.1.1 + `mybatis-spring-boot-starter` 4.1.0(MyBatis 3.5.19, mybatis-spring 4.1.0) + H2 2.4.240에서 실행한 하나의 앱이에요. 테이블은 `schema.sql`(menu · orders · order_line)로 만들고, 메뉴 4개(아메리카노 4500 · 라떼 5000 · 얼그레이 4800 · 치즈케이크 6500)를 넣었어요. SQL 로그는 `logging.level.cafe.mb=debug`(매퍼 패키지)로 켰어요.

### 5.1 설정

```xml
<dependency>
  <groupId>org.mybatis.spring.boot</groupId>
  <artifactId>mybatis-spring-boot-starter</artifactId>
  <version>4.1.0</version>                          <!-- Boot 4.x용 계열. Boot BOM이 관리하지 않으니 버전 명시 -->
</dependency>
```

```properties
mybatis.mapper-locations=classpath:mapper/*.xml
mybatis.configuration.map-underscore-to-camel-case=true
logging.level.cafe.mapper=debug                     # 매퍼 패키지를 DEBUG로 → 실행 SQL과 파라미터 출력
```

`mybatis-spring-boot-starter`는 **스프링 부트가 관리하는 의존성이 아니라서** 버전을 직접 맞춰야 해요. Boot 4.x에는 4.x 계열을, Boot 3.x에는 3.x 계열을 써요(MyBatis 프로젝트의 호환 표 확인).

### 5.2 애노테이션 매퍼 — 가장 짧은 예

```java
@Mapper
public interface MenuMapper {
    @Select("select id, name, price, category, sold_out from menu where name = #{name}")
    Menu findByName(String name);                                         // ① 파라미터 하나는 이름 그대로

    @Update("update menu set price = price + #{delta} where category = #{category}")
    int raise(@Param("category") String category, @Param("delta") int delta);   // ② 여럿이면 @Param
}

MenuMapper menus = ctx.getBean(MenuMapper.class);
System.out.println("매퍼 구현체: " + menus.getClass().getSimpleName());
System.out.println("findByName = " + menus.findByName("라떼"));
// 출력:
// 매퍼 구현체: $Proxy59                                                 ← ③
// ==>  Preparing: select id, name, price, category, sold_out from menu where name = ?
// ==> Parameters: 라떼(String)
// findByName = 라떼(5000)
```

① `sold_out` 컬럼은 `map-underscore-to-camel-case` 덕분에 `soldOut` 필드로 들어가요.
② 파라미터가 여럿이면 `@Param`으로 이름을 붙여요(`-parameters` 컴파일 옵션이 있으면 생략 가능하지만, 명시하는 편이 안전해요).
③ 구현 클래스는 우리가 쓰지 않았어요. MyBatis가 만든 JDK 동적 프록시예요. `#{name}`은 `?`가 되고 값은 따로 바인딩됐어요.

### 5.3 XML 매퍼 — 동적 SQL과 1:N `resultMap`

```xml
<mapper namespace="cafe.mb.MyBatisApp$OrderMapper">                      <!-- ① 인터페이스 완전한 이름 -->

  <select id="search" resultType="cafe.mb.MyBatisApp$Menu">
    select id, name, price, category, sold_out
    from menu
    <where>
      <if test="category != null">category = #{category}</if>
      <if test="maxPrice != null">and price &lt;= #{maxPrice}</if>          <!-- ② XML이라 < 는 &lt; -->
      <if test="names != null and names.size() > 0">
        and name in
        <foreach collection="names" item="n" open="(" separator="," close=")">#{n}</foreach>
      </if>
    </where>
    order by
    <choose>
      <when test="sort == 'price'">price</when>                           <!-- ③ 정렬은 허용 목록으로 -->
      <otherwise>id</otherwise>
    </choose>
  </select>

  <resultMap id="orderWithLines" type="cafe.mb.MyBatisApp$Order">
    <id property="id" column="order_id"/>                                 <!-- ④ 그룹핑 기준 -->
    <result property="memberName" column="member_name"/>
    <result property="status" column="status"/>
    <collection property="lines" ofType="cafe.mb.MyBatisApp$Line">
      <id property="id" column="line_id"/>
      <result property="menuName" column="menu_name"/>
      <result property="qty" column="qty"/>
    </collection>
  </resultMap>

  <select id="findOrder" resultMap="orderWithLines">
    select o.id as order_id, o.member_name, o.status, l.id as line_id, m.name as menu_name, l.qty
    from orders o join order_line l on l.order_id = o.id join menu m on m.id = l.menu_id
    where o.id = #{id}
    order by l.id
  </select>

  <insert id="insertOrder" useGeneratedKeys="true" keyProperty="id">      <!-- ⑤ 생성 키를 객체에 -->
    insert into orders(member_name, status) values (#{memberName}, 'ORDERED')
  </insert>
</mapper>
```

```java
@Mapper
public interface OrderMapper {
    List<Menu> search(@Param("category") String category, @Param("maxPrice") Integer maxPrice,
                      @Param("names") List<String> names, @Param("sort") String sort);
    Order findOrder(long id);
    int insertOrder(Order order);
}

orders.search("COFFEE", 4800, null, null);
orders.search(null, null, List.of("치즈케이크", "얼그레이"), "price");
orders.search(null, null, null, null);
// 출력:
// ==>  Preparing: select id, name, price, category, sold_out from menu WHERE category = ? and price <= ? order by id
// ==> Parameters: COFFEE(String), 4800(Integer)
// search(COFFEE, ≤4800) = [아메리카노(4500)]
// ==>  Preparing: select id, name, price, category, sold_out from menu WHERE name in (?,?) order by price
// ==> Parameters: 치즈케이크(String), 얼그레이(String)
// search(names, price순) = [얼그레이(4800), 치즈케이크(6500)]
// ==>  Preparing: select id, name, price, category, sold_out from menu order by id      ← ⑥ WHERE가 아예 없음
// search(전체) = [아메리카노(4500), 라떼(5000), 얼그레이(4800), 치즈케이크(6500)]
```

① XML의 `namespace`가 인터페이스 이름, `id`가 메서드 이름과 맞아야 연결돼요(중첩 클래스는 `$`).
② XML이라 `<`는 `&lt;`로 쓰거나 `<![CDATA[ ... ]]>`로 감싸요.
③ 정렬 컬럼처럼 **식별자**는 `?`로 바인딩할 수 없어요. `${sort}`로 붙이고 싶은 유혹이 생기는데, `<choose>`로 **허용 목록**만 쓰면 안전해요(5.5).
④ `<id>`가 있어야 MyBatis가 같은 주문의 여러 행을 **하나의 `Order`로 묶어요**.
⑤ `useGeneratedKeys` + `keyProperty`로 INSERT 후 생성된 id가 파라미터 객체의 `id` 필드에 채워져요.
⑥ 조건이 하나도 없으면 `<where>`가 `WHERE`를 붙이지 않았어요. 두 번째 조건만 있으면 앞의 `and`도 지워 줘요. `where 1 = 1` 꼼수가 필요 없어요.

### 5.4 스프링 트랜잭션과 함께 (실행 확인)

```java
@Service
public class OrderService {
    private final OrderMapper orders; private final JdbcClient jdbc;
    // 생성자 생략

    @Transactional
    public long place(String member, Map<String, Integer> items, boolean fail) {
        Order o = new Order(); o.memberName = member;
        orders.insertOrder(o);                                             // MyBatis
        items.forEach((menu, qty) -> orders.insertLine(o.id, menu, qty));
        int seen = jdbc.sql("select count(*) from order_line where order_id = ?")   // JdbcClient
                .param(o.id).query(Integer.class).single();
        System.out.println("  같은 트랜잭션의 JdbcClient가 본 주문 항목 수 = " + seen);
        if (fail) throw new IllegalStateException("결제 실패");
        return o.id;
    }
}
// 출력:
//   같은 트랜잭션의 JdbcClient가 본 주문 항목 수 = 1          ← 커밋 전인데 보임 = 같은 커넥션
// findOrder = 주문#1 태인 ORDERED [아메리카노x2]                ← resultMap으로 1:N 조립
//   같은 트랜잭션의 JdbcClient가 본 주문 항목 수 = 1
//   결제 실패 → 주문 수 = 1                                    ← 두 번째 주문은 MyBatis INSERT까지 롤백
```

MyBatis로 넣은 행을 `JdbcClient`가 커밋 전에 봤다는 건 **같은 커넥션**이라는 뜻이에요(08-05 5.3의 JPA 실험과 같은 원리). 예외가 나자 MyBatis가 넣은 주문·항목이 함께 롤백돼 주문 수가 1로 남았어요. MyBatis 쪽에는 트랜잭션 코드가 한 줄도 없어요.

### 5.5 `#{}` vs `${}` — SQL 인젝션 (실행 확인)

```java
@Select("select id, name, price, category, sold_out from menu where name = #{name}")
Menu findByName(String name);

@Select("select id, name, price, category, sold_out from menu where name = '${name}'")
List<Menu> findByNameUnsafe(@Param("name") String name);

String attack = "없는메뉴' or '1'='1";
// 출력:
// ==>  Preparing: select id, name, price, category, sold_out from menu where name = ?
// ==> Parameters: 없는메뉴' or '1'='1(String)
// #{} 공격 문자열 → null                                         ← 값으로만 비교: 그런 이름의 메뉴 없음
// ==>  Preparing: select id, name, price, category, sold_out from menu where name = '없는메뉴' or '1'='1'
// ==> Parameters:
// ${} 공격 문자열 → [아메리카노(4500), 라떼(5000), 얼그레이(4800), 치즈케이크(6500)]   ← 조건이 무력화됨
```

- `#{}`는 `PreparedStatement`의 `?`로 바뀌고 값은 **따로** 전달돼요. 어떤 문자열이 와도 "값"일 뿐이에요.
- `${}`는 SQL을 만들기 **전에 문자열로 치환**돼요. 공격 문자열의 `'`가 SQL 문법이 되어 `or '1'='1'`이 붙었고, 모든 메뉴가 나왔어요. 실제 공격은 `; drop table ...`이나 `union select password from member`처럼 훨씬 위험해요.
- `${}`가 꼭 필요한 곳은 **테이블·컬럼 이름 같은 식별자**뿐이고, 그때도 사용자 입력을 그대로 넣지 말고 **허용 목록**(enum·`<choose>`)으로 걸러요.

> [!example] 🧪 직접 해보기
> 1. 5.3의 `findOrder` resultMap에서 `<id property="id" column="order_id"/>`를 지우면? 주문 항목이 2개인 주문에서 MyBatis가 행을 묶을 기준을 잃어, 결과 객체의 구성이 달라져요. 1:N `resultMap`에는 `<id>`를 꼭 둬요.
> 2. `orders.search(null, 5000, null, null)`의 SQL 로그를 보세요. `WHERE price <= ?`처럼 앞의 `and`가 지워져 있어요.
> 3. 트랜잭션 없이 `orders.insertOrder(o)`를 두 번 부르고 로그를 보면, 호출마다 세션이 열리고 바로 커밋돼요(DEBUG 로그 `SqlSession [...] was not registered for synchronization because synchronization is not active`).

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "MyBatis를 쓰면 스프링 트랜잭션이 아니라 MyBatis가 커밋한다"
> **왜 그렇게 생각하기 쉬울까?** 순수 MyBatis에서는 `sqlSession.commit()`을 직접 부르니까요.
> ✅ **사실**: 스프링 연동에서는 `SpringManagedTransactionFactory`가 커넥션을 `DataSourceUtils`로 얻고, 커밋·롤백은 **스프링 트랜잭션 매니저**가 해요. `SqlSessionTemplate`의 세션에서 `commit()`을 직접 부르면 오히려 `UnsupportedOperationException`("Manual commit is not allowed over a Spring managed SqlSession")이 나요. `@Transactional`만으로 충분해요(5.4).

> [!failure] ❌ 오해 2: "MyBatis는 SQL을 직접 쓰니 N+1 같은 성능 문제가 없다"
> **왜 그렇게 생각하기 쉬울까?** N+1은 JPA의 대표 문제로 알려져 있어서요.
> ✅ **사실**: `resultMap`의 `<collection select="다른쿼리">`(중첩 select)를 쓰면 부모 행마다 자식 쿼리가 나가는 **N+1이 똑같이 생겨요**. 5.3처럼 **조인 + 중첩 결과 매핑**(nested results)을 쓰거나, 자식을 `IN`으로 한 번에 읽어 조립해요. 반대로 1:N 조인은 페이징(LIMIT)과 섞기 까다롭다는 점도 JPA와 같아요([[09-14_페치_조인과_페이징|09-14]]).

> [!failure] ❌ 오해 3: "`${}`도 MyBatis가 알아서 이스케이프해 준다"
> **왜 그렇게 생각하기 쉬울까?** 같은 프레임워크의 문법이고 생김새가 비슷하니까요.
> ✅ **사실**: `${}`는 **순수 문자열 치환**이에요(`TextSqlNode`가 `GenericTokenParser("${", "}")`로 처리). 이스케이프하지 않아요(5.5 실행 확인). MyBatis 공식 문서도 "사용자 입력을 이런 방식으로 받는 것은 안전하지 않다"고 경고해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 정렬·검색 컬럼을 `${}`로 받기
> **증상**: 보안 점검에서 목록 API의 `sort` 파라미터로 SQL 인젝션이 된다는 지적.
> **원인**: `order by ${sort} ${dir}`처럼 화면 값을 그대로 넣었어요. 식별자는 `#{}`로 바인딩할 수 없어서 흔히 생기는 실수예요.
> **해결**: `<choose>`로 허용 목록을 두거나, 자바에서 `enum SortKey { PRICE("price"), NAME("name") }`로 바꿔 넘겨요. 정적 분석(SonarQube 규칙)과 코드 리뷰 체크리스트에 `${`를 넣어 두면 좋아요.

> [!warning] ⚠️ 함정 2: 매퍼 XML을 못 찾음 — `Invalid bound statement (not found)`
> **증상**: 기동은 되는데 호출하면 `BindingException: Invalid bound statement (not found): cafe.mapper.OrderMapper.search`.
> **원인**: `mybatis.mapper-locations` 경로가 틀렸거나, XML의 `namespace`가 인터페이스 이름과 다르거나, `id`와 메서드 이름이 달라요. 빌드 도구가 `src/main/java` 안의 XML을 리소스로 복사하지 않는 경우도 있어요.
> **해결**: XML은 `src/main/resources/mapper/` 아래에 두고 경로를 맞춰요. `namespace`·`id` 오타는 테스트 하나로 바로 잡혀요([[11-07_데이터_계층_테스트|11-07]], MyBatis는 `@MybatisTest` 슬라이스를 제공해요).

> [!warning] ⚠️ 함정 3: 결과 컬럼이 조용히 `null`
> **증상**: 조회는 되는데 `memberName`이 항상 `null`이에요. 예외도 없어요.
> **원인**: `member_name` → `memberName` 자동 매핑이 꺼져 있거나(`map-underscore-to-camel-case=false` 기본), SQL의 별칭과 필드 이름이 달라요. MyBatis는 맞는 속성이 없으면 **조용히 무시**해요(`autoMappingUnknownColumnBehavior` 기본 `NONE`).
> **해결**: `map-underscore-to-camel-case=true`, 그리고 개발 환경에서 `mybatis.configuration.auto-mapping-unknown-column-behavior=FAILING`으로 매핑 실패를 예외로 드러내요.

> [!warning] ⚠️ 함정 4: 매퍼 메서드를 `@Transactional` 없이 여러 번 호출
> **증상**: 주문 INSERT는 됐는데 주문 항목 INSERT에서 실패해, 항목 없는 주문이 남아요.
> **원인**: 트랜잭션 없이 부르면 매퍼 호출마다 세션이 열리고 **즉시 커밋**돼요(4.4 ⑤).
> **해결**: 여러 매퍼 호출을 하나로 묶는 **서비스 메서드에 `@Transactional`**을 붙여요. 매퍼(리포지토리 계층)에는 보통 붙이지 않아요([[08-06_Transactional_동작_원리|08-06]]).

**베스트 프랙티스**

- **값은 언제나 `#{}`, 식별자는 허용 목록** — `${}`는 코드 리뷰의 빨간불.
- **SQL은 XML에, 짧은 단건 조회만 애노테이션** — DBA 검토와 버전 관리가 쉬워요.
- **`map-underscore-to-camel-case=true` + 개발 환경 `FAILING`** — 조용한 `null`을 없애요.
- **1:N은 조인 + `resultMap`(`<id>` 필수)** — 중첩 select의 N+1을 피해요.
- **트랜잭션은 서비스에** — 매퍼는 SQL만, 경계는 `@Transactional`.
- **JPA와 혼용 시** — 같은 트랜잭션이어도 JPA의 쓰기 지연 때문에 MyBatis가 **플러시 전 데이터를 못 볼 수 있어요**. 필요하면 `entityManager.flush()` 후 MyBatis를 불러요([[09-04_엔티티_생명주기와_플러시|09-04]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

**mybatis-spring 4.1.0 · mybatis-spring-boot-autoconfigure 4.1.0 · MyBatis 3.5.19 소스**로 연결 지점을 따라가 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — 자동 구성과 매퍼 스캔 (펼치기)
> - `MybatisAutoConfiguration`: `@ConditionalOnClass({ SqlSessionFactory.class, SqlSessionFactoryBean.class })`, `@ConditionalOnSingleCandidate(DataSource.class)`. `@ConditionalOnMissingBean`인 `sqlSessionFactory(DataSource)`와 `sqlSessionTemplate(SqlSessionFactory)`를 등록해요. DataSource가 여럿이면(08-12) 자동 구성이 물러나니 DB마다 직접 등록해요.
> - `AutoConfiguredMapperScannerRegistrar#registerBeanDefinitions()`:
>   ```java
>   logger.debug("Searching for mappers annotated with @Mapper");
>   List<String> packages = AutoConfigurationPackages.get(this.beanFactory);     // @SpringBootApplication 패키지
>   BeanDefinitionBuilder builder = BeanDefinitionBuilder.genericBeanDefinition(MapperScannerConfigurer.class);
>   builder.addPropertyValue("annotationClass", Mapper.class);
>   builder.addPropertyValue("basePackage", StringUtils.collectionToCommaDelimitedString(packages));
>   ```
>   이 등록은 `@ConditionalOnMissingBean({ MapperFactoryBean.class, MapperScannerConfigurer.class })`일 때만이라, `@MapperScan`을 직접 쓰면 이 자동 스캔은 물러나요.
> - 스캔된 인터페이스는 `MapperFactoryBean`(FactoryBean)이 되고, `getObject()`는 `getSqlSession().getMapper(this.mapperInterface)` → MyBatis `MapperProxyFactory`가 JDK 프록시(`MapperProxy`)를 만들어요.
>
> 📁 `mybatis-spring-boot-autoconfigure/.../MybatisAutoConfiguration.java`, `mybatis-spring/.../mapper/MapperScannerConfigurer.java`, `.../mapper/MapperFactoryBean.java`, `mybatis/.../binding/MapperProxy.java`

> [!info]- 🔬 소스 코드로 확인 2 — `SqlSessionTemplate`과 트랜잭션 보관함 (펼치기)
> - `SqlSessionTemplate`은 내부의 `sqlSessionProxy`(JDK 프록시)로 모든 호출을 `SqlSessionInterceptor`에 보내요.
>   ```java
>   var sqlSession = getSqlSession(sqlSessionFactory, executorType, exceptionTranslator);   // 보관함 확인
>   try {
>       Object result = method.invoke(sqlSession, args);
>       if (!isSqlSessionTransactional(sqlSession, sqlSessionFactory)) {
>           // force commit even on non-dirty sessions because some databases require
>           // a commit/rollback before calling close()
>           sqlSession.commit(true);                                                       // 트랜잭션 밖이면 즉시 커밋
>       }
>       return result;
>   } catch (Throwable t) { ... exceptionTranslator.translateExceptionIfPossible(...) ... }
>   finally { closeSqlSession(sqlSession, sqlSessionFactory); }
>   ```
> - `SqlSessionUtils.getSqlSession()`: `TransactionSynchronizationManager.getResource(sessionFactory)`로 `SqlSessionHolder`를 찾고, 없으면 새 세션을 열어 `registerSessionHolder()` — 동기화가 활성이면 `bindResource(sessionFactory, holder)` + `SqlSessionSynchronization` 등록. 그래서 같은 트랜잭션 안에서는 **세션도 하나**예요(1차 캐시 공유).
> - 커넥션은 `SpringManagedTransaction#openConnection()`의 `this.connection = DataSourceUtils.getConnection(this.dataSource);` — 08-05의 보관함 규약 그대로예요. 닫을 때는 `DataSourceUtils.releaseConnection(...)`.
> - 예외 변환기 `MyBatisExceptionTranslator`는 기본으로 **`SQLErrorCodeSQLExceptionTranslator`**(벤더 에러 코드 기반)를 지연 생성해 써요. 스프링 6.0+의 `JdbcTemplate` 기본(`SQLExceptionSubclassTranslator`, 08-03)과는 다른 번역기라, 드물게 같은 오류가 다른 하위 예외로 올 수 있어요.
>
> 📁 `mybatis-spring/.../SqlSessionTemplate.java`, `.../SqlSessionUtils.java`, `.../transaction/SpringManagedTransaction.java`, `.../MyBatisExceptionTranslator.java`

> [!info]- 🔬 소스 코드로 확인 3 — `#{}`와 `${}`는 언제 처리될까 (펼치기)
> - `${}`: XML/애노테이션을 파싱할 때 `${`가 있으면 `TextSqlNode`가 되고, **실행 시점**에 `GenericTokenParser("${", "}", handler)`가 파라미터 값을 **문자열로 그대로** 끼워 넣어요. 이 결과가 SQL 문자열이 돼요.
> - `#{}`: 그다음 단계에서 `SqlSourceBuilder`가 `#{...}`를 찾아 `?`로 바꾸고 `ParameterMapping`(이름·타입·`TypeHandler`)을 만들어요. 실행 시 `DefaultParameterHandler`가 `TypeHandler#setParameter()`로 `ps.setString(...)` 등을 호출해요.
> - 즉 순서가 **`${}` 치환 → `#{}` 바인딩**이라, `${}`로 들어온 문자열 안에 `#{...}`가 있으면 그것도 바인딩 대상이 될 정도로 `${}`는 SQL 그 자체예요.
>
> 📁 `mybatis/.../scripting/xmltags/TextSqlNode.java`, `.../parsing/GenericTokenParser.java`, `.../builder/SqlSourceBuilder.java`, `.../scripting/defaults/DefaultParameterHandler.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | 2002 | iBATIS (Clinton Begin) | XML에 SQL을 두는 SQL 매퍼의 시작 |
> | Spring 1.x~3.x | 스프링 본체의 `SqlMapClientTemplate`(iBATIS 2 지원) | 스프링이 직접 연동 제공 |
> | 2010 | Apache iBATIS → **MyBatis 3**(Google Code → GitHub), 매퍼 인터페이스·애노테이션 | 인터페이스 기반 매퍼 |
> | Spring 4.0 | 스프링 본체의 iBATIS 지원 제거 | 연동은 MyBatis 쪽 `mybatis-spring`으로 |
> | mybatis-spring-boot-starter 1.x (2015~) | Boot 자동 구성, `@Mapper` 자동 스캔 | 설정 최소화 |
> | 3.x 계열 | Spring Boot 3 / Jakarta | — |
> | **4.x 계열** | Spring Boot 4 / Framework 7 대응 (starter 4.1.0 · mybatis-spring 4.1.0 · MyBatis 3.5.19) | 이 장의 기준 |
>
> MyBatis의 핵심 모델(SQL은 사람이, 매핑은 선언으로)은 iBATIS 시절부터 그대로예요. 스프링과의 연결도 "커넥션은 `DataSourceUtils`로, 세션은 보관함에"라는 스프링 트랜잭션 규약을 따르는 방식이라, 08-05를 이해하면 연동 원리가 그대로 보여요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - MyBatis = **SQL은 개발자가, 바인딩과 결과 매핑은 MyBatis가**. 변경 감지·지연 로딩은 없음.
> - Boot: `mybatis-spring-boot-starter`(버전 직접 지정) → `SqlSessionFactory` + `SqlSessionTemplate` + `@Mapper` 자동 스캔 → 매퍼는 JDK 프록시.
> - 동적 SQL은 `<if>`·`<where>`·`<choose>`·`<foreach>`, 1:N은 조인 + `resultMap`(`<id>` 필수).
> - 트랜잭션: `SqlSessionTemplate`이 보관함에 세션을, `SpringManagedTransaction`이 `DataSourceUtils`로 커넥션을 → **`@Transactional`·`JdbcClient`·JPA와 같은 트랜잭션**.
> - **값은 `#{}`(바인딩), `${}`는 문자열 치환 → 인젝션**. 식별자는 허용 목록.
> - 🔑 **한 문장 암기**: "**빈칸은 `#`으로, 문장은 고정, 영수증은 스프링이.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[08-02_JdbcTemplate과_JdbcClient|08-02 템플릿과 RowMapper]], [[08-03_예외_추상화|08-03 예외 번역]], [[08-05_스프링_트랜잭션_추상화|08-05 DataSourceUtils와 보관함]]
- 이 장을 기반으로 하는 개념: [[08-16_데이터_접근_기술_선택|08-16 기술 선택]] → [[09-01_ORM과_패러다임_불일치|09-01 ORM]] → [[99-07_전자정부_표준프레임워크|99-07 전자정부 표준프레임워크]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 아래 `<select>`에 대해 각 호출이 만드는 SQL은?

```xml
<select id="find" resultType="Menu">
  select * from menu
  <where>
    <if test="category != null">category = #{category}</if>
    <if test="soldOut != null">and sold_out = #{soldOut}</if>
  </where>
</select>
```
- (a) `find(null, null)` (b) `find("TEA", null)` (c) `find(null, true)`

> [!success]- 정답과 해설
> - (a) `select * from menu` — 안이 비어 `WHERE`가 붙지 않아요.
> - (b) `select * from menu WHERE category = ?` — 파라미터 `TEA`.
> - (c) `select * from menu WHERE sold_out = ?` — `<where>`가 맨 앞의 `and`를 지워요.

**문제 2. (버그 찾기)** 관리자 화면의 메뉴 검색에서 보안 취약점과 버그를 하나씩 찾으세요.

```xml
<select id="adminSearch" resultType="Menu">
  select * from menu
  where name like '%${keyword}%'
  order by ${sortColumn}
</select>
```

> [!success]- 정답과 해설
> - **취약점**: `${keyword}`, `${sortColumn}` 모두 문자열 치환이라 SQL 인젝션이 가능해요.
> - **고친 버전**:
> ```xml
> <select id="adminSearch" resultType="Menu">
>   select * from menu
>   where name like concat('%', #{keyword}, '%')
>   order by
>   <choose>
>     <when test="sortColumn == 'price'">price</when>
>     <when test="sortColumn == 'name'">name</when>
>     <otherwise>id</otherwise>
>   </choose>
> </select>
> ```
> - **버그(추가 관찰)**: `keyword`에 `%`·`_`가 들어오면 와일드카드로 해석돼요. 문자 그대로 검색하려면 `escape` 절과 함께 이스케이프해요. 또 `like '%...%'`는 인덱스를 못 타서 데이터가 많으면 느려요(전문 검색 고려).

**문제 3. (설계 선택)** 다음 중 MyBatis가 특히 잘 맞는 경우와 JPA가 더 맞는 경우를 고르세요.
- (A) 수십 개 테이블을 조인하는 공공기관 통계 보고서, DBA가 SQL을 승인해야 함
- (B) 주문 → 결제 → 배송 상태가 풍부한 규칙으로 바뀌는 커머스 도메인
- (C) 기존 레거시 DB(이상한 이름의 컬럼, 저장 프로시저 다수)에 붙는 신규 API

> [!success]- 정답과 해설
> - (A) **MyBatis** — SQL을 사람이 쓰고 검토하는 요구에 정확히 맞아요. (jOOQ도 후보, [[08-16_데이터_접근_기술_선택|08-16]])
> - (B) **JPA** — 도메인 객체의 상태 변화와 규칙이 중심이라, 변경 감지·연관 관계·값 타입이 생산성을 올려요.
> - (C) **MyBatis 쪽이 유리한 경우가 많아요** — 이상한 스키마·프로시저를 그대로 SQL로 다루기 쉬워요. 다만 일부 CRUD는 JPA를 섞는 혼용도 흔해요(같은 트랜잭션 사용 가능, 5.4).

---

## 12. 🎤 면접 질문

> [!question]- Q. MyBatis와 JPA의 차이는?
> MyBatis는 개발자가 작성한 SQL을 실행하고 파라미터 바인딩과 결과 매핑을 해 주는 SQL 매퍼이고, JPA는 객체와 테이블을 매핑해 두면 SQL을 생성하고 영속성 컨텍스트로 변경 감지·지연 로딩·1차 캐시를 제공하는 ORM입니다. 복잡한 조회와 SQL 통제가 중요하면 MyBatis, 풍부한 도메인 모델과 생산성이 중요하면 JPA가 유리하며, 같은 DataSource라면 한 트랜잭션에서 함께 쓸 수도 있습니다.

> [!question]- Q. `#{}`와 `${}`의 차이는?
> `#{}`는 `PreparedStatement`의 `?` 플레이스홀더로 바뀌고 값은 별도로 바인딩되므로 SQL 인젝션에 안전합니다. `${}`는 SQL 문자열에 값을 그대로 치환하므로 사용자 입력이 들어가면 SQL 문법이 바뀌어 인젝션이 됩니다. 식별자처럼 바인딩할 수 없는 부분에만 쓰되, 반드시 허용 목록으로 검증한 값만 넣어야 합니다.

> [!question]- Q. MyBatis는 어떻게 스프링의 `@Transactional`에 참여하나요?
> 스프링 연동에서 매퍼 호출은 `SqlSessionTemplate`을 거치는데, 템플릿은 `TransactionSynchronizationManager`에 현재 트랜잭션의 `SqlSession`을 바인딩해 재사용하고, 세션의 커넥션은 `SpringManagedTransaction`이 `DataSourceUtils.getConnection()`으로 얻습니다. 그래서 트랜잭션 매니저가 바인딩한 커넥션을 그대로 쓰고, 커밋·롤백은 스프링 트랜잭션 매니저가 합니다. 트랜잭션이 없으면 호출마다 세션을 열고 즉시 커밋합니다.
>
> ↳ **꼬리 질문**: 매퍼 인터페이스의 구현체는 어디서 오나요? → `@Mapper` 스캔으로 등록된 `MapperFactoryBean`이 `SqlSessionTemplate#getMapper()`로 JDK 동적 프록시를 만들고, 프록시가 인터페이스 이름과 메서드 이름으로 매핑된 SQL을 찾아 실행합니다.

---

## ✅ 셀프 체크

- [ ] SQL 매퍼와 ORM의 차이를 표의 항목(SQL 작성 주체, 변경 감지, 강점)으로 설명할 수 있다
- [ ] Boot 4에서 MyBatis 스타터·설정·`@Mapper` 스캔으로 매퍼를 구성할 수 있다
- [ ] `<if>`·`<where>`·`<choose>`·`<foreach>` 동적 SQL과 1:N `resultMap`을 쓸 수 있다
- [ ] `SqlSessionTemplate`·`SpringManagedTransaction`이 스프링 트랜잭션에 참여하는 원리를 설명할 수 있다
- [ ] `#{}`와 `${}`의 처리 시점 차이를 알고 SQL 인젝션을 막을 수 있다

## 📚 참고 자료

- [MyBatis 3 Documentation — Mapper XML Files · Dynamic SQL](https://mybatis.org/mybatis-3/sqlmap-xml.html) — 확인 2026-11-11
- [MyBatis-Spring Documentation — Transactions · Using an SqlSession](https://mybatis.org/spring/transactions.html) — 확인 2026-11-11
- [MyBatis Spring Boot Starter — Reference (Requirements: compatibility table)](https://mybatis.org/spring-boot-starter/mybatis-spring-boot-autoconfigure/) — 확인 2026-11-11
- 소스 대조: `mybatis-spring-boot-autoconfigure` 4.1.0 — `MybatisAutoConfiguration`(`AutoConfiguredMapperScannerRegistrar`) / `mybatis-spring` 4.1.0 — `SqlSessionTemplate`(`SqlSessionInterceptor`), `SqlSessionUtils#getSqlSession`·`registerSessionHolder`, `SpringManagedTransaction#openConnection`, `MyBatisExceptionTranslator`, `MapperFactoryBean` / `mybatis` 3.5.19 — `TextSqlNode`, `GenericTokenParser`
- 실행 확인: `MyBatisApp` (Spring Boot 4.1.1 · mybatis-spring-boot-starter 4.1.0 · H2 2.4.240 · JDK 21) — 애노테이션·XML 매퍼, 동적 SQL 로그, 1:N resultMap, JdbcClient와 같은 트랜잭션, `#{}` vs `${}` 인젝션

---

⬅️ 이전: [[08-14_DB_마이그레이션|08-14 DB 마이그레이션]] · 🗺 [[08-00_JDBC와_트랜잭션_개요|파트 지도]] · ➡️ 다음: [[08-16_데이터_접근_기술_선택|08-16 데이터 접근 기술 선택]]
