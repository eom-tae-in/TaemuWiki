---
tags: [java, spring, db]
---
# 6부. 저장소와 트랜잭션 테스트 ^part-6

이전: [[TE-5부_Spring에서_HTTP_요청을_검증하는_법|5부]] · [[TE_학습_로드맵|학습 로드맵]] · 다음: [[TE-7부_외부_API와_메시지_계약|7부]]

> [!abstract] 6부에서 할 수 있게 되는 일
> 저장은 눈에 보이지 않아요. "저장했다"고 말해도 SQL이 나가지 않았거나, 테스트가 되돌려서 진짜 결함을 감추기도 해요. 진짜 MySQL과 PostgreSQL에서 **언제 저장되고, 무엇이 되돌아가고, 제품마다 무엇이 다른지**를 직접 확인해요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[TE-6부_저장소와_트랜잭션_테스트#^te-20\|20장]] | 분명히 저장했는데 SQL이 실행되지 않았다면? | 메모리, 내 연결, 다른 연결을 나눠 보고 매핑 결함을 잡아요 |
| [[TE-6부_저장소와_트랜잭션_테스트#^te-21\|21장]] | 테스트의 자동 롤백이 어떤 오류를 숨길까? | 되돌리는 테스트가 숨기는 네 가지를 알고 골라 써요 |
| [[TE-6부_저장소와_트랜잭션_테스트#^te-22\|22장]] | 테스트 DB를 실제 제품으로 바꾸면 무엇이 보일까? | 어느 DB에 붙었는지 확인하고 제품마다 다른 답을 가려내요 |
| [[TE-6부_저장소와_트랜잭션_테스트#^te-23\|23장]] | 배포 후 기존 데이터에서도 동작할까? | 쓰던 데이터에 변경을 적용하고 옛 코드와 함께 돌려 봐요 |

> [!note] 실습은 5부와 같은 프로젝트예요
> `_실습/backend/`에서 `./show bike.ch20.WhenSqlRunsTests`처럼 돌려요. 도커가 필요해요. 일부러 넣은 결함은 `src/test/java/broken/`에 모아 두었어요.

---

## 20장. 분명히 저장했는데 SQL이 실행되지 않았다면? ^te-20

### 먼저 답부터

**JPA가 아직 메모리에만 들고 있는 거예요. 저장을 확인하는 테스트는 flush하고 clear한 뒤 다시 읽어야 해요.**

![[te-20-1_세_곳의_승인.svg]]

- `save`는 "나중에 저장할 것"으로 **적어 두기만** 할 때가 많아요.
- **flush**는 SQL을 보내기, **clear**는 들고 있던 객체를 놓기예요.
- 다른 사람이 보는 것은 **커밋한 다음**이에요.

### 어떤 일이 있었나요

> 자전거를 빌리면 상태를 바꿔 저장하는 코드였어요. 테스트는 저장하고 다시 찾아 `HELD`를 확인했고 초록색이었어요. 배포하니 모든 자전거가 계속 `AVAILABLE`이었어요. 상태 칸에 `updatable = false`가 잘못 붙어 있었는데, 테스트가 다시 찾은 것은 DB의 줄이 아니라 **방금 바꾼 그 객체**였어요.

이 장을 마치면 저장소 테스트가 정말 DB를 읽었는지 말할 수 있어요. DB 조각 테스트([[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-16|16장]])를 알면 돼요.

### 지킬 약속: 저장한 것은 새로 읽어도 그대로예요

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | U1이 k1로 B17을 승인한 이력 `R1` |
| 처음 상태 | 자전거 세 대, 승인 없음. 실제 MySQL 8.4 |
| 일어나는 일 | save, flush, clear, commit |
| 기대 결과 | 커밋 뒤 다른 연결에서 `R1`이 보여요 |
| 있으면 안 되는 일 | 같은 키의 두 번째 승인, 저장되지 않은 값 |

### 저장은 네 걸음이에요

JPA는 DB와 주고받을 객체를 메모리에 모아 둬요. 이 자리를 **영속성 컨텍스트**(persistence context)라고 해요. 같은 번호로 다시 찾으면 DB에 묻지 않고 여기 있는 객체를 돌려줘요.

#### 실행 직전: save 바로 뒤에 다른 연결로 세면 몇 건일까요?

**코드: 한 걸음마다 보낸 SQL과 다른 연결의 답을 적어요**

```java src=WhenSqlRunsTests#steps
@Test void 저장한_줄은_언제_들어가나() {
    after("save", () -> approvals.save(r1));
    after("findById", () -> approvals.findById(r1.getId()));
    after("flush", () -> em.flush());
    after("clear", () -> em.clear());
    after("findById", () -> approvals.findById(r1.getId()));
    TestTransaction.flagForCommit();
    after("commit", () -> TestTransaction.end());
}
```

#### 실행 직후: save는 SQL을 보내지 않았어요

```text out=backend/20-when lines=3-8
  save     | 보낸 SQL: 없음              | 다른 연결에 보이는 승인: 0건
  findById | 보낸 SQL: 없음              | 다른 연결에 보이는 승인: 0건
  flush    | 보낸 SQL: INSERT approval | 다른 연결에 보이는 승인: 0건
  clear    | 보낸 SQL: 없음              | 다른 연결에 보이는 승인: 0건
  findById | 보낸 SQL: SELECT approval | 다른 연결에 보이는 승인: 0건
  commit   | 보낸 SQL: 없음              | 다른 연결에 보이는 승인: 1건
```

flush 전에 다시 찾은 `findById`도 SQL을 보내지 않았어요. 들고 있는 객체를 그냥 돌려준 거예요. **clear한 다음에야** SELECT가 나갔어요.

**정확히 말하면** save가 언제나 미루는 것은 아니에요. 번호를 DB가 붙여 주는 방식(`IDENTITY`)이면 번호를 알아야 해서 INSERT를 바로 보내요. 이 책의 승인은 번호를 우리가 정해요.

> [!quote]- 코드와 실행 기록 원본: WhenSqlRunsTests
> ```java src=WhenSqlRunsTests
> @DataJpaTest(showSql = false, properties = Sql.ON) @Import(MySqlConfig.class)
> class WhenSqlRunsTests {
>     @Autowired ApprovalRepository approvals;
>     @Autowired TestEntityManager em;
>     @Autowired JdbcClient jdbc;  // 테스트와 같은 트랜잭션을 써요
>     @Autowired DataSource db;
> 
>     final ApproveCommand k1 = new ApproveCommand("A", "U1", "k1", "B17");
>     final Approval r1 = new Approval("R1", k1, 8);
> 
>     @BeforeTransaction void seed() { Seed.reset(jdbc); Sql.since(); }
> 
>     @Test void 저장한_줄은_언제_들어가나() {
>         after("save", () -> approvals.save(r1));
>         after("findById", () -> approvals.findById(r1.getId()));
>         after("flush", () -> em.flush());
>         after("clear", () -> em.clear());
>         after("findById", () -> approvals.findById(r1.getId()));
>         TestTransaction.flagForCommit();
>         after("commit", () -> TestTransaction.end());
>     }
> 
>     void after(String step, Runnable work) {
>         work.run();
>         System.out.printf("  %-8s | 보낸 SQL: %-15s | 다른 연결에 보이는 승인: %d건%n",
>                 step, Sql.brief(Sql.since()), seenByOthers());
>     }
> 
>     /** 연결을 새로 하나 더 얻어서 세요. */
>     int seenByOthers() {
>         String sql = "SELECT COUNT(*) FROM approval";
>         try (var other = db.getConnection(); var rows = other.createStatement().executeQuery(sql)) {
>             rows.next();
>             return rows.getInt(1);
>         } catch (SQLException e) { throw new IllegalStateException(e); }
>     }
> 
>     @Test void 누가_묻느냐에_따라_다르다() {
>         approvals.save(r1);
>         assertThat(Seed.approvals(jdbc)).isZero();      // JDBC로 물으면 아직 0건
>         // JPA로 물으면 먼저 INSERT를 보내요
>         assertThat(approvals.count()).isEqualTo(1);
>         assertThat(Seed.approvals(jdbc)).isEqualTo(1);  // 그래서 이제 1건
>         System.out.println("  JPA가 보낸 SQL: " + Sql.brief(Sql.since()));
>     }
> }
> ```
> ```text out=backend/20-when
>   JPA가 보낸 SQL: INSERT approval, SELECT approval
> ✓ 누가_묻느냐에_따라_다르다
>   save     | 보낸 SQL: 없음              | 다른 연결에 보이는 승인: 0건
>   findById | 보낸 SQL: 없음              | 다른 연결에 보이는 승인: 0건
>   flush    | 보낸 SQL: INSERT approval | 다른 연결에 보이는 승인: 0건
>   clear    | 보낸 SQL: 없음              | 다른 연결에 보이는 승인: 0건
>   findById | 보낸 SQL: SELECT approval | 다른 연결에 보이는 승인: 0건
>   commit   | 보낸 SQL: 없음              | 다른 연결에 보이는 승인: 1건
> ✓ 저장한_줄은_언제_들어가나
> 발견 2, 성공 2, 실패 0, 건너뜀 0
> 종료 코드 0
> ```
> SQL을 모으는 도구예요.
> ```java src=Sql
> /** JPA가 DB로 보내는 SQL을 모아요. {@code @DataJpaTest(properties = Sql.ON)}으로 켜요. */
> public class Sql implements StatementInspector {
>     public static final String ON = "spring.jpa.properties.hibernate.session_factory.statement_inspector=bike.Sql";
>     private static final List<String> SENT = new CopyOnWriteArrayList<>();
> 
>     @Override public String inspect(String sql) { SENT.add(sql); return sql; }
> 
>     /** 지난번에 물은 뒤로 보낸 SQL이에요. */
>     public static List<String> since() { var copy = List.copyOf(SENT); SENT.clear(); return copy; }
>     /** "INSERT approval"처럼 짧게 적어요. */
>     public static String brief(List<String> sent) {
>         if (sent.isEmpty()) return "없음";
>         return String.join(", ", sent.stream().map(s -> {
>             var w = s.replaceAll(".*? (from|into|update) (\\w+).*", "$2").split(" ");
>             return s.substring(0, 6).toUpperCase() + " " + (s.startsWith("update") ? s.split(" ")[1] : w[w.length - 1]);
>         }).toList());
>     }
> }
> ```

### 누가 묻느냐에 따라 답이 달라요

**코드: 같은 트랜잭션에서 세 번 세요**

```java src=WhenSqlRunsTests#who
@Test void 누가_묻느냐에_따라_다르다() {
    approvals.save(r1);
    assertThat(Seed.approvals(jdbc)).isZero();      // JDBC로 물으면 아직 0건
    // JPA로 물으면 먼저 INSERT를 보내요
    assertThat(approvals.count()).isEqualTo(1);
    assertThat(Seed.approvals(jdbc)).isEqualTo(1);  // 그래서 이제 1건
    System.out.println("  JPA가 보낸 SQL: " + Sql.brief(Sql.since()));
}
```

JPA는 자기에게 묻는 질문에 옛 답을 주지 않으려고 **먼저 flush**해요. `JdbcClient`나 `JdbcTemplate`은 JPA를 거치지 않으니 아직 보내지 않은 것을 몰라요. 테스트가 JDBC로 결과를 확인한다면 그 앞에 `em.flush()`가 있어야 해요.

> [!warning] JDBC로 본 1건도 아직 나만 보는 1건이에요
> `@DataJpaTest`의 `JdbcClient`는 테스트와 **같은 트랜잭션**을 써요. 다른 사람이 보는지 확인하려면 연결을 새로 얻어야 해요.

### 놓아 주지 않으면 매핑 결함이 숨어요

**코드: 결함. 상태를 바꿔도 UPDATE에서 빠져요**

```java src=LostBike#wrong
@Column(name = "bike_state", updatable = false)  // 결함: UPDATE에서 이 칸이 빠져요
String state;
```

#### 실행 직전: 셋 중 어느 테스트가 결함을 잡을까요?

```java src=MappingTests#tests
@Test void 바로_다시_찾는다() {
    em.find(LostBike.class, b17).hold();
    assertThat(em.find(LostBike.class, b17).state()).isEqualTo("HELD");
}
@Test void flush하고_찾는다() {
    em.find(LostBike.class, b17).hold();
    em.flush();
    assertThat(em.find(LostBike.class, b17).state()).isEqualTo("HELD");
}
@Test void flush하고_비우고_찾는다() {
    em.find(LostBike.class, b17).hold();
    em.flush();
    em.clear();                                     // 들고 있던 객체를 모두 놓아요
    assertThat(em.find(LostBike.class, b17).state()).isEqualTo("HELD");
}
```

#### 실행 직후: 비우고 읽은 것만 잡았어요

![[te-20-2_들고_있던_객체.svg]]

flush까지 해도 부족해요. **읽는 쪽이 여전히 메모리**니까요. 저장소 테스트의 틀은 "저장, flush, clear, 다시 읽기"예요. 순서도 중요해요. flush 전에 clear하면 보내지 않은 저장이 통째로 사라져요.

> [!quote]- 코드와 실행 기록 원본: MappingTests
> ```java src=LostBike
> /** 결함: 상태 칸을 고칠 수 없다고 잘못 적었어요. */
> @Entity @Table(name = "bike")
> public class LostBike {
>     @EmbeddedId BikeId id;
>     // 결함: UPDATE에서 이 칸이 빠져요
>     @Column(name = "bike_state", updatable = false)
>     String state;
>     @Column(name = "version_no") int version;
> 
>     protected LostBike() {}
>     public void hold() { state = "HELD"; }
>     public String state() { return state; }
> }
> ```
> ```text out=backend/20-mapping
> ✓ 바로_다시_찾는다
> ✕ flush하고_비우고_찾는다
>     AssertionFailedError: expected: "HELD"
>      but was: "AVAILABLE"
>     at MappingTests.java:41
> ✓ flush하고_찾는다
> 발견 3, 성공 2, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

### 중복 오류는 save가 아니라 flush에서 나와요

**코드: 키가 같은 승인을 두 번**

```java src=DuplicateTests#slice
@Test void 같은_키를_두_번_save한다() {
    approvals.save(new Approval("R1", K1, 8));
    approvals.save(another());                      // 예외가 없어요. 그대로 끝나요
}
@Test void 같은_키를_두_번_save하고_flush한다() {
    approvals.saveAndFlush(new Approval("R1", K1, 8));
    assertThatThrownBy(() -> approvals.saveAndFlush(another()))
            .isInstanceOf(DataIntegrityViolationException.class)
            .hasMessageContaining("Duplicate entry 'A-U1-APPROVE-k1'");
}
```

`같은_키를_두_번_save한다`는 **통과**해요. 되돌리는 테스트는 끝날 때 flush도 커밋도 하지 않아서, 거절될 INSERT가 아예 나가지 않았어요. "예외가 안 났으니 된다"고 읽으면 틀려요.

이 시차는 제품 코드에서도 함정이에요. 트랜잭션 안에서 `try`로 감싸면 어떻게 될까요?

**코드: 결함. 안에서 잡으려는 서비스**

```java src=DuplicateTests#inside
/** 결함: 트랜잭션 안에서 중복을 잡으려고 했어요. */
@Component static class Inside {
    @Autowired ApprovalRepository approvals;

    @Transactional public String save(Approval a) {
        try { approvals.save(a); return "저장함"; }
        catch (DataIntegrityViolationException e) { return "이미 있음"; }
    }
    @Transactional public String saveAndFlush(Approval a) {
        try { approvals.saveAndFlush(a); return "저장함"; }
        catch (DataIntegrityViolationException e) { return "이미 있음"; }
    }
}
```

![[te-20-3_예외가_나오는_자리.svg]]

- `save`만 하면 메서드가 끝난 뒤 커밋할 때 터져서 `catch`를 지나쳐요.
- `saveAndFlush`로 앞당기면 잡히지만, 그 트랜잭션은 이미 **되돌리기로 정해져** 커밋할 때 `UnexpectedRollbackException`이 나와요.
- 그래서 이 책의 `ApprovalDesk`는 트랜잭션 **밖에서** 잡고, 새 트랜잭션에서 누가 먼저 끝냈는지 다시 조회해요.

> [!quote]- 코드와 실행 기록 원본: DuplicateTests
> ```java src=DuplicateTests#caller
> // 테스트의 트랜잭션을 꺼요
> @Nested @Transactional(propagation = Propagation.NOT_SUPPORTED)
> class 서비스를_부른다 {
>     @BeforeEach void first() { Seed.reset(jdbc); inside.save(new Approval("R1", K1, 8)); }
> 
>     @Test void save로_저장하는_서비스() {
>         System.out.println("  받은 것: " + told(() -> inside.save(another())));
>     }
>     @Test void saveAndFlush로_저장하는_서비스() {
>         System.out.println("  받은 것: " + told(() -> inside.saveAndFlush(another())));
>     }
> }
> ```
> ```text out=backend/20-duplicate
> ✓ 같은_키를_두_번_save하고_flush한다
> ✓ 같은_키를_두_번_save한다
>   받은 것: DataIntegrityViolationException: could not execute statement [Duplicate entry 'A-U1-APPROVE-k1' for key…
> ✓ 서비스를_부른다 > save로_저장하는_서비스
>   받은 것: UnexpectedRollbackException: Transaction silently rolled back because it has been marked as rollbac…
> ✓ 서비스를_부른다 > saveAndFlush로_저장하는_서비스
> 발견 4, 성공 4, 실패 0, 건너뜀 0
> 종료 코드 0
> ```
> 밖에서 잡는 쪽의 코드예요.
> ```java src=ApprovalDesk#approve
> public Approval approve(ApproveCommand c) {
>     try {
>         Approval approval = once(c);
>         log.write(c, "OK");
>         return approval;
>     } catch (Refused refused) {
>         log.write(c, refused.code.name());
>         throw refused;
>     }
> }
> 
> private Approval once(ApproveCommand c) {
>     try {
>         return attempt.tryOnce(c);
>     } catch (Refused lost) {
>         if (lost.code != Refused.Code.BIKE_UNAVAILABLE) throw lost;
>     } catch (DataIntegrityViolationException sameKeyOrVersion) {
>         // 유일 제약이 막았어요. 아래에서 누가 먼저 끝냈는지 봐요
>     }
>     return attempt.readAgain(c);
> }
> ```

### 테스트를 시험해요: 매핑을 일부러 틀려요

칸 하나에 `updatable = false`를 붙이거나 이름을 바꿔요. 저장소 테스트가 `expected: "HELD" but was: "AVAILABLE"`로 실패해야 해요. 초록색이면 clear가 빠졌거나 값을 객체에서 읽고 있는 거예요. 이름을 틀렸을 때 앱이 아예 안 켜지는 것은 `ddl-auto: validate`가 먼저 잡은 거예요.

### 무엇을 고를까요

| 확인할 것 | 방법 | 놓치는 것 |
|---|---|---|
| 매핑, 쿼리 | `@DataJpaTest`, 저장·flush·clear·다시 읽기 | 서비스의 순서 |
| 유일 제약 | `saveAndFlush`와 예외의 종류 | 동시에 들어온 두 요청([[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-28\|28장]]) |
| 저장한 값 그 자체 | JDBC로 칸을 직접 읽기 | JPA가 읽을 때의 변환 |
| 다른 사람이 보는 결과 | 커밋하고 새 연결로 읽기 | 앞단의 응답([[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-19\|19장]]) |

`save`와 `findById` 같은 스프링 데이터가 만들어 준 메서드 자체는 시험하지 않아도 돼요. **우리가 적은 것**, 곧 칸의 매핑과 직접 쓴 쿼리와 제약을 봐요.

> [!note]- 실험 카드: 저장되지 않는 상태
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 저장한 상태는 새로 읽어도 같아요 |
> | 잘못될 경우 | 화면은 성공인데 자전거가 계속 빌릴 수 있는 상태예요 |
> | 실행 범위 | DB 조각과 실제 MySQL |
> | 준비와 행동 | 상태를 바꾸고 flush, clear한 뒤 다시 찾아요 |
> | 기대값의 출처 | 승인하면 `HELD`라는 요구 |
> | 오류 신호 | `expected: "HELD" but was: "AVAILABLE"` |
> | 놓칠 수 있는 위험 | 커밋 뒤에 일어나는 일 |
> | 다음 확인 | 되돌리는 테스트의 한계 [[TE-6부_저장소와_트랜잭션_테스트#^te-21|21장]] |

### 스스로 확인하기

**핵심 세 문장**

1. save는 메모리에 적어 두기이고, SQL은 flush할 때 나가며, 다른 연결은 커밋한 뒤에 봐요.
2. clear하지 않고 다시 찾으면 DB가 아니라 들고 있던 객체를 읽어서 매핑 결함을 놓쳐요.
3. 유일 제약의 오류는 flush나 커밋에서 나오므로 트랜잭션 밖에서 잡아 새로 조회해요.

**직접 바꿔 볼 과제**: `WhenSqlRunsTests`의 `flagForCommit()`을 지워 보세요. 마지막 줄의 "다른 연결에 보이는 승인"은 몇 건인가요?

**면접 질문**: "JPA 저장소 테스트에서 flush와 clear가 필요한 이유를 설명해 보세요." → [[TE_면접_질문#^iv-20|면접 질문 20]]

문제 풀기는 [[TE_연습문제#^ex-20|연습문제 20]].

**다음 장으로 넘어갈 기준**: 가지고 있는 저장소 테스트 하나에 clear를 넣고, 그 전에는 무엇을 읽고 있었는지 말하면 넘어가요.

### 출처

- [Hibernate FlushMode](https://docs.hibernate.org/orm/7.1/javadocs/org/hibernate/FlushMode.html): 기본인 `AUTO`는 커밋할 때, 때로는 질의 전에 flush해요.
- [Spring Framework 테스트 트랜잭션](https://docs.spring.io/spring-framework/reference/testing/testcontext-framework/tx.html): flush하지 않으면 통과하지만 운영에서는 예외가 나는 거짓 통과.
- 직접 실행: `bike.ch20`. **증거의 수준**: 한 JVM, 실제 MySQL 8.4, Hibernate 7.4.15.

---

## 21장. 테스트의 자동 롤백이 어떤 오류를 숨길까? ^te-21

### 먼저 답부터

**커밋해야 일어나는 일을 숨겨요. 빌려준 트랜잭션 덕에 통과하기도 하고, 되돌렸다고 믿은 데이터가 남기도 해요.**

![[te-21-1_맞는_코드가_실패한다.svg]]

- `@Transactional`이 붙은 테스트는 끝날 때 되돌려요. **커밋이 한 번도 없어요.**
- 되돌아가는 것은 **테스트가 켠 트랜잭션에서 한 일**뿐이에요.
- 서비스의 흐름은 커밋하는 테스트로 보고, 데이터는 시작할 때 직접 치워요.

### 어떤 일이 있었나요

> 승인이 커밋되면 자물쇠를 열게 만들었어요. 테스트에는 습관대로 `@Transactional`을 붙였고, 문을 여는 명령이 나가지 않아 실패했어요. 누군가 "커밋을 기다리지 않게" 고쳤더니 초록색이 됐어요. 한 달 뒤, 승인이 거절됐는데 **문이 열린** 자전거가 나왔어요.

이 장을 마치면 되돌리는 테스트와 커밋하는 테스트를 골라 쓸 수 있어요. flush와 커밋([[TE-6부_저장소와_트랜잭션_테스트#^te-20|20장]])을 알면 돼요.

### 지킬 약속: 승인이 저장된 뒤에만 문을 열어요

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | U1이 k1로 B17을 승인 |
| 처음 상태 | B17은 `AVAILABLE` 7. 자물쇠는 대역 |
| 일어나는 일 | 승인을 저장하고 커밋, 그다음 여는 명령 |
| 기대 결과 | 커밋하면 명령 1번, 커밋에 실패하면 0번 |
| 있으면 안 되는 일 | 승인 없이 열린 문 |

### 되돌리는 테스트는 커밋을 기다리는 일을 볼 수 없어요

**코드: 맞는 쪽. 커밋된 다음에 열어요**

```java src=UnlockRequester#after
/** 승인이 정말 커밋된 다음에만 문을 열어요. */
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
void open(BikeHeld held) { lock.send(held.approvalNumber(), held.bikeNumber()); }
```

**코드: 결함. 듣자마자 열어요**

```java src=EagerRequester#wrong
@EventListener                                      // 결함: 소식을 듣자마자 보내요
public void open(BikeHeld held) {
    lock.send(held.approvalNumber(), held.bikeNumber());
}
```

#### 실행 직전: 네 칸 중 초록색은 어디일까요?

**코드: 두 테스트에 똑같이 물어요**

```java src=OpenDoorTests#two
@Nested @Transactional class 되돌리는_테스트 extends Same {
    @Test void 승인하면_문을_연다() { opens(); }
}
@Nested class 커밋하는_테스트 extends Same {
    @Test void 승인하면_문을_연다() { opens(); }
    @Test void 커밋이_실패하면_문을_열지_않는다() { commitFails(this); }
}
```

`opens()`는 승인한 뒤 명령이 한 번 나갔는지 봐요. `commitFails()`는 승인 번호를 겹치게 만들어 **커밋할 때** INSERT가 거절되게 하고, 명령이 없는지 봐요.

#### 실행 직후: 되돌리는 테스트의 판정이 거꾸로예요

맞는 코드는 `Wanted but not invoked`로 실패했고, 결함은 통과했어요. 커밋하는 테스트에서는 결함이 `NeverWantedButInvoked`로 잡혔어요. 되돌리는 테스트가 빨간색이라고 제품 코드를 고치면 **맞는 코드를 결함으로 바꾸게** 돼요.

> [!quote]- 코드와 실행 기록 원본: OpenDoorTests
> ```java src=OpenDoorTests
> /** 문을 여는 두 구현을 되돌리는 테스트와 커밋하는 테스트로 시험해요. */
> class OpenDoorTests {
>     static final ApproveCommand K1 = new ApproveCommand("A", "U1", "k1", "B17");
> 
>     @SpringBootTest @Import(MySqlConfig.class)
>     static abstract class Same {
>         @Autowired ApprovalDesk desk;
>         @Autowired JdbcClient jdbc;
>         @MockitoBean UnlockPort lock;
>         @MockitoBean(name = "approvalNumbers") Supplier<String> numbers;
> 
>         // 되돌리는 테스트는 트랜잭션 밖에서 치워요
>         @BeforeTransaction void seedOutside() { Seed.reset(jdbc); }
>         @BeforeEach void seed() {
>             if (!TestTransaction.isActive()) Seed.reset(jdbc);
>             when(numbers.get()).thenReturn("R1");
>         }
> 
>         void opens() {
>             desk.approve(K1);
>             verify(lock).send("R1", "B17");
>         }
>     }
>     @Nested class 커밋을_기다리는_코드 {
>         @Nested @Transactional class 되돌리는_테스트 extends Same {
>             @Test void 승인하면_문을_연다() { opens(); }
>         }
>         @Nested class 커밋하는_테스트 extends Same {
>             @Test void 승인하면_문을_연다() { opens(); }
>             @Test void 커밋이_실패하면_문을_열지_않는다() { commitFails(this); }
>         }
>     }
>     @Nested class 기다리지_않는_결함 {
>         @Nested @Import(EagerRequester.Instead.class)
>         @Transactional class 되돌리는_테스트 extends Same {
>             @Test void 승인하면_문을_연다() { opens(); }
>         }
>         @Nested @Import(EagerRequester.Instead.class)
>         class 커밋하는_테스트 extends Same {
>             @Test void 승인하면_문을_연다() { opens(); }
>             @Test void 커밋이_실패하면_문을_열지_않는다() { commitFails(this); }
>         }
>     }
> 
>     /** 승인 번호가 이미 있어서 커밋할 때 INSERT가 거절돼요. */
>     static void commitFails(Same t) {
>         t.jdbc.sql("INSERT INTO approval VALUES ('A','R1','U2','APPROVE','k9','B18',5)").update();
> 
>         assertThatThrownBy(() -> t.desk.approve(K1)).isInstanceOf(Refused.class);
> 
>         assertThat(Seed.bike(t.jdbc, "A", "B17")).isEqualTo("AVAILABLE 7");
>         // 승인이 없으니 문도 그대로여야 해요
>         verify(t.lock, never()).send(any(), any());
>     }
> }
> ```
> ```text out=backend/21-door
> ✓ 기다리지_않는_결함 > 되돌리는_테스트 > 승인하면_문을_연다
> ✕ 기다리지_않는_결함 > 커밋하는_테스트 > 커밋이_실패하면_문을_열지_않는다
>     NeverWantedButInvoked: loggingUnlockPort.send(<any>, <any>);
>     Never wanted here:
>     -> at bike.ch21.OpenDoorTests.commitFails(OpenDoorTests.java:77)
>     But invoked here:
>     -> at broken.ch21.EagerRequester.open(EagerRequester.java:17) with arguments: [R1, B17]
>     at OpenDoorTests.java:77
> ✓ 기다리지_않는_결함 > 커밋하는_테스트 > 승인하면_문을_연다
> ✕ 커밋을_기다리는_코드 > 되돌리는_테스트 > 승인하면_문을_연다
>     WantedButNotInvoked: Wanted but not invoked:
>     loggingUnlockPort.send("R1", "B17");
>     -> at bike.ch21.OpenDoorTests$Same.opens(OpenDoorTests.java:42)
>     Actually, there were zero interactions with this mock.
>     at OpenDoorTests.java:42
> ✓ 커밋을_기다리는_코드 > 커밋하는_테스트 > 커밋이_실패하면_문을_열지_않는다
> ✓ 커밋을_기다리는_코드 > 커밋하는_테스트 > 승인하면_문을_연다
> 발견 6, 성공 4, 실패 2, 건너뜀 0
> 종료 코드 1
> ```

### 테스트가 빌려준 트랜잭션이 결함을 가려요

**코드: 결함. 자기 메서드를 직접 불러요**

```java src=SelfCallingDesk#wrong
public Approval approve(ApproveCommand c) {
    return tryOnce(c);  // 결함: 스프링을 거치지 않고 불러요
}
@Transactional
public Approval tryOnce(ApproveCommand c) {
    if (bikes.hold(c.bikeId(), 7) == 0) throw new IllegalStateException("못 잡음");
    return approvals.save(new Approval("R1", c, 8));
}
```

스프링의 `@Transactional`은 **다른 객체가 부를 때** 스프링이 앞뒤에 끼어들어 동작해요. 같은 객체 안에서 부르면 끼어들 틈이 없어 트랜잭션이 안 켜져요.

![[te-21-2_빌려준_트랜잭션.svg]]

운영에는 테스트가 없으니 첫 요청부터 예외가 나요. 커밋하는 테스트가 받은 말은 이래요.

```text out=backend/21-borrowed lines=2-4
✕ 커밋하는_테스트 > 승인하면_자전거를_잡는다
    InvalidDataAccessApiUsageException: No EntityManager with actual transaction available for current thread - cannot reliably process 'flush' call
    at BorrowedTransactionTests.java:26
```

> [!quote]- 코드와 실행 기록 원본: BorrowedTransactionTests
> ```java src=BorrowedTransactionTests
> /** 트랜잭션이 켜지지 않는 결함을 두 테스트가 만나요. */
> class BorrowedTransactionTests {
>     @SpringBootTest @Import({MySqlConfig.class, SelfCallingDesk.class})
>     static abstract class Same {
>         @Autowired SelfCallingDesk desk;
>         @Autowired JdbcClient jdbc;
>         @BeforeTransaction @BeforeEach void seed() { Seed.reset(jdbc); }
> 
>         void holds() {
>             desk.approve(new ApproveCommand("A", "U1", "k1", "B17"));
>             assertThat(Seed.bike(jdbc, "A", "B17")).isEqualTo("HELD 8");
>         }
>     }
>     @Nested @Transactional class 되돌리는_테스트 extends Same {
>         @Test void 승인하면_자전거를_잡는다() { holds(); }
>     }
>     @Nested class 커밋하는_테스트 extends Same {
>         @Test void 승인하면_자전거를_잡는다() { holds(); }
>     }
> }
> ```
> ```text out=backend/21-borrowed
> ✓ 되돌리는_테스트 > 승인하면_자전거를_잡는다
> ✕ 커밋하는_테스트 > 승인하면_자전거를_잡는다
>     InvalidDataAccessApiUsageException: No EntityManager with actual transaction available for current thread - cannot reliably process 'flush' call
>     at BorrowedTransactionTests.java:26
> 발견 2, 성공 1, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

### 되돌렸는데 남는 것이 있어요

**코드: 네 가지로 승인하고, 되돌린 뒤 남은 것을 세요**

```java src=LeftoverTests#three
@Test void 그냥_승인한다() { attempt.tryOnce(k1); }

@Test void 따로_커밋하는_기록을_남긴다() {
    attempt.tryOnce(k1);
    log.write(k1, "OK");                            // REQUIRES_NEW
}
@Test void 기다리다_끊는_시간_제한을_쓴다() {
    assertTimeoutPreemptively(ofSeconds(5), () -> { attempt.tryOnce(k1); });
}
@Test void 끝까지_기다리는_시간_제한을_쓴다() {
    assertTimeout(ofSeconds(5), () -> { attempt.tryOnce(k1); });
}
```

![[te-21-3_되돌린_뒤_남은_것.svg]]

- **따로 커밋하는 기록**: `REQUIRES_NEW`는 새 트랜잭션을 열어 혼자 커밋해요. 승인이 되돌려져도 시도 기록은 남아야 하니 제품으로는 맞는 동작이에요. 테스트의 정리에서만 빠져요.
- **끊는 시간 제한**: `assertTimeoutPreemptively`는 코드를 **다른 스레드**에서 돌려요. 트랜잭션은 스레드에 묶여 있어서, 그 스레드의 승인은 테스트와 상관없이 커밋돼요.

실제 포트의 서버가 따로 커밋하는 것([[TE-5부_Spring에서_HTTP_요청을_검증하는_법#^te-19|19장]])도 같은 까닭이에요.

> [!warning]- 더 깊이: 테스트가 자기 자신을 기다리다 멈춰요
> 테스트의 트랜잭션이 잠근 줄을 `REQUIRES_NEW`가 다시 바꾸려고 하면 서로를 기다려요. MySQL은 기본 50초를 기다린 뒤 포기해요. 테스트가 이유 없이 50초 걸리면 이것부터 의심하세요.
> ```java src=LeftoverTests#wait
> @Test void 새_트랜잭션이_같은_줄을_기다린다() {
>     attempt.tryOnce(k1);  // 테스트의 트랜잭션이 B17을 잠갔어요
>     var fresh = new TransactionTemplate(manager);
>     fresh.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
> 
>     assertThatThrownBy(() -> fresh.execute(tx -> {
>         // 기본은 50초예요
>         jdbc.sql("SET innodb_lock_wait_timeout = 1").update();
>         return jdbc.sql("UPDATE bike SET version_no = 9 WHERE bike_id = 'B17'").update();
>     })).isInstanceOf(CannotAcquireLockException.class);
> }
> ```

> [!warning]- 더 깊이: 자식 클래스에 붙인 `@Transactional`은 부모의 테스트에 걸리지 않아요
> 공통 테스트를 부모에 두고 자식에만 붙였더니, 물려받은 테스트는 되돌리지 않았어요.
> ```java src=InheritedTests#all
> @SpringBootTest @Import(MySqlConfig.class)
> static abstract class Parent {
>     @Test void 부모에_있는_테스트() { System.out.println("  부모에 있는 테스트: " + state()); }
> }
> @Nested @Transactional class Child extends Parent {
>     @Test void 자식에_있는_테스트() { System.out.println("  자식에 있는 테스트: " + state()); }
> }
> static String state() { return TestTransaction.isActive() ? "되돌림" : "트랜잭션 없음"; }
> ```
> ```text out=backend/21-inherited lines=1-4
>   부모에 있는 테스트: 트랜잭션 없음
> ✓ Child > 부모에_있는_테스트
>   자식에 있는 테스트: 되돌림
> ✓ Child > 자식에_있는_테스트
> ```

> [!quote]- 코드와 실행 기록 원본: LeftoverTests
> ```java src=LeftoverTests#count
> @AfterTransaction void 남은_것(TestInfo t) {
>     int logs = jdbc.sql("SELECT COUNT(*) FROM attempt_log").query(Integer.class).single();
>     System.out.printf("  %s: 승인 %d건, 시도 기록 %d건이 남음%n",
>             t.getDisplayName(), Seed.approvals(jdbc), logs);
> }
> ```
> ```text out=backend/21-leftover
>   새_트랜잭션이_같은_줄을_기다린다(): 승인 0건, 시도 기록 0건이 남음
> ✓ 새_트랜잭션이_같은_줄을_기다린다
>   그냥_승인한다(): 승인 0건, 시도 기록 0건이 남음
> ✓ 그냥_승인한다
>   따로_커밋하는_기록을_남긴다(): 승인 0건, 시도 기록 1건이 남음
> ✓ 따로_커밋하는_기록을_남긴다
>   기다리다_끊는_시간_제한을_쓴다(): 승인 1건, 시도 기록 0건이 남음
> ✓ 기다리다_끊는_시간_제한을_쓴다
>   끝까지_기다리는_시간_제한을_쓴다(): 승인 0건, 시도 기록 0건이 남음
> ✓ 끝까지_기다리는_시간_제한을_쓴다
> 발견 5, 성공 5, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

### 커밋하는 테스트로 실패와 재시도를 봐요

**코드: C06 · 번호 발급이 한 번 실패해요**

```java src=RollbackAndRetryTest#c06
@BeforeEach void seed() { Seed.reset(jdbc); }       // 시작할 때 치워요

@Test void 중간에_죽으면_처음으로_돌아가고_다시_하면_한_건이다() {
    when(numbers.get()).thenThrow(new IllegalStateException("번호 발급 실패"))
            .thenReturn("R1");
    var k1 = new ApproveCommand("A", "U1", "k1", "B17");

    assertThatThrownBy(() -> desk.approve(k1)).hasMessage("번호 발급 실패");
    // 되돌아왔어요
    assertThat(Seed.bike(jdbc, "A", "B17")).isEqualTo("AVAILABLE 7");
    assertThat(Seed.approvals(jdbc)).isZero();

    desk.approve(k1);                               // 같은 요청을 다시 보내요
    assertThat(Seed.bike(jdbc, "A", "B17")).isEqualTo("HELD 8");
    assertThat(Seed.approvals(jdbc)).isEqualTo(1);
}
```

![[te-21-4_실패하고_다시_하기.svg]]

자전거를 잡은 **다음에** 실패시키는 것이 핵심이에요. 잡기 전에 실패하면 되돌릴 것이 없어서 트랜잭션이 없어도 통과해요. 이 테스트에 `@Transactional`을 붙이면 되돌아간 상태를 볼 수 없어요. 서비스가 테스트의 트랜잭션에 얹혀 있어서 아직 되돌리지 않았거든요.

> [!quote]- 실행 기록 원본: RollbackAndRetryTest
> ```text out=backend/21-c06
> ✓ 중간에_죽으면_처음으로_돌아가고_다시_하면_한_건이다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

### 테스트를 시험해요: 트랜잭션을 떼어 봐요

`ApprovalAttempt.tryOnce`의 `@Transactional`을 지워요. 커밋하는 테스트가 실패해야 해요. 모두 초록색이면 되돌리는 테스트만 갖고 있는 거예요.

`Wanted but not invoked`로 실패했다면 제품 코드를 고치기 전에 **이 테스트가 커밋하는지**부터 봐요.

### 무엇을 고를까요

| 방법 | 고를 때 | 조심할 것 |
|---|---|---|
| `@Transactional` 테스트 | 저장소의 매핑, 쿼리 | 커밋 뒤의 일은 못 봐요 |
| 시작할 때 직접 치우기 | 서비스, 실제 포트, 다른 스레드 | 외래 키 순서대로 지워요 |
| `TestTransaction` | 한 테스트에서 커밋 전후를 모두 볼 때 | 커밋했으면 직접 치워요 |
| 새 데이터베이스 만들기 | 표의 모양까지 바꾸는 시험([[TE-6부_저장소와_트랜잭션_테스트#^te-23\|23장]]) | 1초쯤 들어요([[TE-6부_저장소와_트랜잭션_테스트#^te-22\|22장]]) |

치우는 자리는 끝이 아니라 **시작**이에요. 중간에 죽은 앞 실행이 남긴 것까지 치워 주고, 실패한 테스트의 데이터는 남아서 들여다볼 수 있어요.

> [!note]- 실험 카드: 승인 없이 열린 문
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 승인이 저장된 뒤에만 문을 열어요 |
> | 잘못될 경우 | 거절된 요청에도 자전거가 나가요 |
> | 실행 범위 | 전체 앱과 실제 MySQL. 커밋하는 테스트 |
> | 준비와 행동 | 승인 번호를 겹치게 만들어 커밋을 실패시켜요 |
> | 기대값의 출처 | 승인이 없으면 명령도 없다는 요구 |
> | 오류 신호 | `NeverWantedButInvoked` |
> | 놓칠 수 있는 위험 | 커밋한 뒤 명령을 보내기 전에 앱이 죽는 일 |
> | 다음 확인 | 보낼 것을 함께 저장하기 [[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-31|31장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 되돌리는 테스트에는 커밋이 없어서 `AFTER_COMMIT`처럼 커밋을 기다리는 일을 확인할 수 없어요.
2. 테스트의 트랜잭션은 서비스가 빠뜨린 트랜잭션을 대신해 주고, 다른 스레드나 `REQUIRES_NEW`가 커밋한 것은 되돌리지 못해요.
3. 서비스의 흐름은 커밋하는 테스트로 확인하고 데이터는 시작할 때 직접 치워요.

**직접 바꿔 볼 과제**: `RollbackAndRetryTest`에 `@Transactional`을 붙여 보세요. 어느 줄에서, 무슨 값으로 실패하나요?

**면접 질문**: "테스트에 `@Transactional`을 붙이면 어떤 문제가 생길 수 있습니까?" → [[TE_면접_질문#^iv-21|면접 질문 21]]

문제 풀기는 [[TE_연습문제#^ex-21|연습문제 21]].

**다음 장으로 넘어갈 기준**: 가지고 있는 `@Transactional` 테스트 하나를 골라, 커밋한다면 더 일어날 일을 적으면 넘어가요.

### 출처

- [Spring Framework 테스트 트랜잭션](https://docs.spring.io/spring-framework/reference/testing/testcontext-framework/tx.html): 되돌리는 것이 기본, 끊는 시간 제한은 다른 스레드에서 돌아 테스트의 트랜잭션에 들지 않음, `TestTransaction`.
- 직접 실행: `bike.ch21`. **증거의 수준**: 한 JVM, 실제 MySQL 8.4. 자물쇠는 대역이에요.

---

## 22장. 테스트 DB를 실제 제품으로 바꾸면 무엇이 보일까? ^te-22

### 먼저 답부터

**같은 SQL에도 제품마다 답이 달라요. 운영과 같은 제품, 같은 버전에서 돌려야 그 차이가 보여요.**

![[te-22-1_같은_SQL_다른_답.svg]]

- H2의 "MySQL 모드"는 **문법**을 흉내 낼 뿐, 비교와 격리까지 같지는 않아요.
- 컨테이너로 진짜 DB를 띄울 수 있어요. 그래도 **정말 거기 붙었는지** 확인해요.
- 컨테이너는 한 번만 띄우고 데이터만 치우면 느리지 않아요.

### 어떤 일이 있었나요

> 멱등 키를 앱에서 만들어 보내는데, 어느 날부터 승인이 `KEY_REUSED`로 거절됐어요. 키는 `aB3x`와 `ab3x`로 분명히 달랐어요. 운영의 MySQL은 **대소문자를 같은 글자로** 봤고, 테스트의 H2는 다르게 봤어요. H2에서 돌린 테스트 200개는 모두 초록색이었어요.

이 장을 마치면 제품마다 다른 답을 가려내고, 테스트가 붙은 DB를 증명할 수 있어요. 저장과 커밋([[TE-6부_저장소와_트랜잭션_테스트#^te-20|20장]])을 알면 돼요.

### 지킬 약속: 멱등 키는 글자 그대로 비교해요

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | U1이 k1로 B17, K1로 B18을 승인 |
| 처음 상태 | 자전거 세 대 `AVAILABLE` 7 |
| 일어나는 일 | 두 요청을 차례로 처리 |
| 기대 결과 | 승인 두 건 |
| 있으면 안 되는 일 | 다른 키를 같은 요청으로 보고 거절하기 |

### 네 DB에 같은 SQL을 보냈어요

#### 실행 직전: k1 다음에 K1을 넣으면 네 DB는 뭐라고 할까요?

**코드: 유일 제약이 있는 표에 대문자만 다른 키**

```java src=DifferentDatabases#letters
run(a, "CREATE TABLE done (idem_key VARCHAR(64) NOT NULL UNIQUE)");
run(a, "INSERT INTO done VALUES ('k1')");
boolean same = failed(a, "INSERT INTO done VALUES ('K1')");
return same ? "중복이라 거절" : "다른 키로 저장";
```

#### 실행 직후: MySQL만 거절했어요

MySQL의 기본 정렬 규칙은 `utf8mb4_0900_ai_ci`예요. `ci`는 case-insensitive, 곧 대소문자를 가리지 않는다는 뜻이에요. **정렬 규칙**(collation)은 글자를 비교하고 줄 세우는 방법이에요. 유일 제약도 이 방법으로 같은지 판단해요.

H2를 `MODE=MySQL`로 켜도 여섯 답이 모두 그냥 H2와 같았어요. 나머지 차이도 까닭이 있어요.

| 보낸 것 | 왜 다를까요 | 조심할 자리 |
|---|---|---|
| 중복 뒤에 이어서 조회 | PostgreSQL은 오류가 나면 되돌릴 때까지 그 트랜잭션의 모든 SQL을 거절해요 | 오류를 잡고 이어서 조회하는 코드 |
| 읽는 사이 7이 8로 | 기본 **격리 수준**이 MySQL은 `REPEATABLE READ`, 나머지 둘은 `READ COMMITTED`예요 | 읽고 나서 판단하는 코드([[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-28\|28장]]) |
| 12:00:00.600 | MySQL의 `TIMESTAMP`는 적지 않으면 소수점이 없어 **반올림**해요 | 1초 차이로 갈리는 요금([[TE-2부_입력과_정답을_설계하는_방법#^te-04\|04장]]) |
| 서울의 12시를 UTC로 | MySQL의 `TIMESTAMP`는 연결의 시간대로 바꿔 저장하고 바꿔 읽어요. 나머지는 글자처럼 그대로 둬요 | 서버마다 시간대가 다를 때([[TE-3부_JUnit으로_읽기_쉽고_믿을_만한_테스트_쓰기#^te-11\|11장]]) |
| `AUTO_INCREMENT` | PostgreSQL에는 없는 문법이에요 | 두 제품을 함께 지원할 때 |

> [!quote]- 코드와 실행 기록 원본: DifferentDatabases
> ```java src=DifferentDatabases#after
> a.setAutoCommit(false);
> failed(a, "INSERT INTO done VALUES ('k1')");                // 중복 오류
> boolean stuck = failed(a, "SELECT COUNT(*) FROM done");     // 이어서 조회
> a.rollback();
> a.setAutoCommit(true);
> return stuck ? "거절. 되돌려야 함" : "됨";
> ```
> ```java src=DifferentDatabases#twice
> run(a, "CREATE TABLE seen (n INT)");
> run(a, "INSERT INTO seen VALUES (7)");
> a.setAutoCommit(false);
> int first = one(a, "SELECT n FROM seen");
> run(b, "UPDATE seen SET n = 8");  // 그 사이 다른 연결이 커밋
> int second = one(a, "SELECT n FROM seen");
> a.commit();
> a.setAutoCommit(true);
> return first + " → " + second;
> ```
> ```java src=DifferentDatabases#time
> run(a, "CREATE TABLE held (at_time TIMESTAMP)");
> run(a, "INSERT INTO held VALUES (TIMESTAMP '2026-05-25 12:00:00.600')");
> return text(a, "SELECT at_time FROM held").substring(11);
> ```
> ```java src=DifferentDatabases#zone
> run(a, "DELETE FROM held");
> zone(a, "Asia/Seoul", "+09:00");
> run(a, "INSERT INTO held VALUES (TIMESTAMP '2026-05-25 12:00:00')");
> zone(a, "UTC", "+00:00");
> return text(a, "SELECT at_time FROM held").substring(11);
> ```
> ```text out=backend/22-different
> H2
>   제품: H2 2.4.240
>   k1 다음에 K1을 넣기: 다른 키로 저장
>   중복 뒤에 같은 트랜잭션에서 조회: 됨
>   같은 트랜잭션에서 두 번 읽기: 7 → 8
>   12:00:00.600을 저장하고 읽기: 12:00:00.6
>   서울 시간으로 저장한 12:00을 UTC로 읽기: 12:00:00
>   AUTO_INCREMENT로 표 만들기: 됨
> H2(MySQL 흉내)
>   제품: H2 2.4.240
>   k1 다음에 K1을 넣기: 다른 키로 저장
>   중복 뒤에 같은 트랜잭션에서 조회: 됨
>   같은 트랜잭션에서 두 번 읽기: 7 → 8
>   12:00:00.600을 저장하고 읽기: 12:00:00.6
>   서울 시간으로 저장한 12:00을 UTC로 읽기: 12:00:00
>   AUTO_INCREMENT로 표 만들기: 됨
> MySQL 8.4
>   제품: MySQL 8.4.13
>   k1 다음에 K1을 넣기: 중복이라 거절
>   중복 뒤에 같은 트랜잭션에서 조회: 됨
>   같은 트랜잭션에서 두 번 읽기: 7 → 7
>   12:00:00.600을 저장하고 읽기: 12:00:01
>   서울 시간으로 저장한 12:00을 UTC로 읽기: 03:00:00
>   AUTO_INCREMENT로 표 만들기: 됨
> PostgreSQL 17
>   제품: PostgreSQL 17.12
>   k1 다음에 K1을 넣기: 다른 키로 저장
>   중복 뒤에 같은 트랜잭션에서 조회: 거절. 되돌려야 함
>   같은 트랜잭션에서 두 번 읽기: 7 → 8
>   12:00:00.600을 저장하고 읽기: 12:00:00.6
>   서울 시간으로 저장한 12:00을 UTC로 읽기: 12:00:00
>   AUTO_INCREMENT로 표 만들기: 문법 오류
> ```

### 이 책의 앱에도 그 결함이 있었어요

표를 지시서대로만 만든 V2까지의 앱에 대문자 키를 보냈어요.

**코드: 대문자만 다른 두 요청**

```java src=KeyCaseTest#test
@Test void 대문자만_다른_키는_다른_요청이다() {
    Approval lower = desk.approve(new ApproveCommand("A", "U1", "k1", "B17"));
    Approval upper = desk.approve(new ApproveCommand("A", "U1", "K1", "B18"));

    assertThat(upper.number()).isNotEqualTo(lower.number());
    assertThat(Seed.bike(jdbc, "A", "B18")).isEqualTo("HELD 8");
}
```

**결과: V2까지의 표**

```text out=backend/22-case-old lines=1-3
✕ 대문자만_다른_키는_다른_요청이다
    Refused: KEY_REUSED
    at ApprovalAttempt.java:52
```

키 칸의 정렬 규칙을 **글자 그대로 비교**(`_bin`)로 바꿔 고쳤어요. MySQL에만 필요한 변경이라 MySQL 폴더에 뒀어요.

**코드: 고친 한 줄**

```sql src=V3__key_case.sql
-- MySQL은 기본으로 k1과 K1을 같은 글자로 봐요. 키는 글자 그대로 비교하기로 했어요
ALTER TABLE approval
    MODIFY idem_key VARCHAR(64)
        CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin NOT NULL;
```

> [!quote]- 실행 기록 원본: 고친 뒤
> ```text out=backend/22-case
> ✓ 대문자만_다른_키는_다른_요청이다
> 발견 1, 성공 1, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

### 주소를 적었다고 그 DB에 붙은 것은 아니에요

![[te-22-2_주소는_MySQL인데_H2.svg]]

클래스패스에 H2가 있으면 `@DataJpaTest`는 설정한 DB를 **H2로 바꿔 끼워요**. 실수로 운영 DB에 쓰지 않게 하려는 기능이에요. 스프링 부트 4는 컨테이너처럼 테스트용이 분명한 연결은 그대로 둬요.

**코드: 붙은 DB에게 이름을 물어요**

```java src=WhichDatabaseTests#ask
String product() throws SQLException {
    try (var c = db.getConnection()) {
        var m = c.getMetaData();
        return m.getDatabaseProductName() + " " + m.getDatabaseProductVersion();
    }
}
```

**결과: 주소만 적은 테스트와 컨테이너를 이어 준 테스트**

```text out=backend/22-which lines=1-6
  연결된 DB: H2 2.4.240
✕ 주소만_적은_테스트 > MySQL에_붙었다
    AssertionError: Expecting actual:
      "H2 2.4.240 (2025-09-22)"
    to start with:
      "MySQL 8.4"
```

주소만 적은 테스트는 "MySQL에서 통과했다"고 말할 수 없어요. 제품 이름과 버전을 확인하는 테스트를 **하나** 두면 이 착각을 막아요.

> [!quote]- 코드와 실행 기록 원본: WhichDatabaseTests, 컨테이너 설정
> ```java src=WhichDatabaseTests#three
> @Nested @DataJpaTest(showSql = false, properties = "spring.datasource.url=jdbc:mysql://db.example/bike")
> class 주소만_적은_테스트 extends Same {
>     @Test void MySQL에_붙었다() throws Exception { isMySql(); }
> }
> @Nested @DataJpaTest(showSql = false) @Import(MySqlConfig.class)
> class 컨테이너를_이어_준_테스트 extends Same {
>     @Test void MySQL에_붙었다() throws Exception { isMySql(); }
> }
> ```
> ```java src=MySqlConfig#mysql
> /** 진짜 MySQL을 컨테이너로 띄워 연결 정보까지 넣어 줘요. */
> @TestConfiguration(proxyBeanMethods = false)
> public class MySqlConfig {
>     // JVM에서 하나만
>     static final MySQLContainer DB = new MySQLContainer("mysql:8.4");
> 
>     @Bean @ServiceConnection MySQLContainer mysql() { return DB; }
> ```
> ```text out=backend/22-which
>   연결된 DB: H2 2.4.240
> ✕ 주소만_적은_테스트 > MySQL에_붙었다
>     AssertionError: Expecting actual:
>       "H2 2.4.240 (2025-09-22)"
>     to start with:
>       "MySQL 8.4"
>     at WhichDatabaseTests.java:30
>   연결된 DB: MySQL 8.4.13
> ✓ 컨테이너를_이어_준_테스트 > MySQL에_붙었다
> 발견 2, 성공 1, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

### 컨테이너가 뜬 것과 DB가 준비된 것은 달라요

![[te-22-3_깨끗하게_만드는_값.svg]]

컨테이너는 2초 만에 떴지만 연결은 10초 뒤에야 됐어요. Testcontainers의 `MySQLContainer`는 실제로 SQL을 보내 보고 준비됐을 때 넘겨줘요. 직접 `GenericContainer`로 띄운다면 `sleep(10)`이 아니라 **준비를 확인하는 조건**을 적어요([[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-30|30장]]).

- **한 번만 띄우기**: `static` 필드 하나에 두면 같은 프로세스의 모든 테스트가 나눠 써요.
- **데이터만 치우기**: 새 컨테이너는 몇 초씩 걸리지만 줄만 지우기는 0.01초도 안 걸려요.
- **버전 고정**: `mysql:latest`가 아니라 `mysql:8.4`처럼 적어요. 어느 날 갑자기 제품이 바뀌지 않게요.

시간은 이 컴퓨터에서 한 번 잰 값이에요. 비율만 보세요.

> [!quote]- 코드와 실행 기록 원본: ContainerCost
> ```java src=ContainerCost#ready
> long t = now();
> early.start();                              // 컨테이너가 뜨기만 기다려요
> System.out.printf("컨테이너가 뜸: %.1f초%n", since(t));
> String url = "jdbc:mysql://localhost:" + early.getMappedPort(3306) + "/";
> System.out.println("바로 연결: " + (connects(url) ? "됨" : "실패"));
> while (!connects(url)) Thread.sleep(200);
> System.out.printf("연결되기까지: %.1f초%n", since(t));
> ```
> ```text out=backend/22-cost
> 컨테이너가 뜸: 1.8초
> 바로 연결: 실패
> 연결되기까지: 10.7초
> 새 컨테이너: 8.99초
> 같은 컨테이너에 새 데이터베이스와 표: 0.83초
> 같은 표에서 줄만 지우기: 0.003초
> ```

### 테스트를 시험해요: 정말 진짜 DB인가요?

`KeyCaseTest`에서 V3를 빼고 돌려요. MySQL이라면 `KEY_REUSED`로 실패해야 해요. 통과하면 H2에 붙은 거예요. **제품의 버릇을 아는 테스트**가 어느 DB인지도 알려줘요.

`Could not find a valid Docker environment`는 결함이 아니라 도커가 꺼진 거예요. 이때 테스트를 조용히 건너뛰게 만들면 "0건 실행"이 초록색으로 보여요([[TE-10부_성능과_지속적_통합#^te-38|38장]]).

### 무엇을 고를까요

| 방법 | 고를 때 | 대가 |
|---|---|---|
| 메모리 대역([[TE-4부_테스트_대역과_변경하기_쉬운_설계#^te-12\|12장]]) | 서비스의 판단만 볼 때 | SQL과 제약은 하나도 안 돌아요 |
| H2 | 제품과 상관없는 간단한 매핑을 빨리 볼 때 | 여기서 본 것은 MySQL의 증거가 아니에요 |
| 운영과 같은 제품의 컨테이너 | 제약, 격리, 시간, 직접 쓴 SQL | 처음에 10초쯤, 도커가 필요해요 |
| 두 제품 모두 | 두 제품을 지원하거나 옮기는 중일 때 | 스키마도 두 벌이에요 |

이 책은 MySQL을 기본으로 두고, 승인 시나리오 전체를 PostgreSQL에서도 돌려요([[TE-8부_동시_실행과_메시지와_캐시의_재현성#^te-29|29장]]).

> [!note]- 실험 카드: 대소문자만 다른 키
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 키가 한 글자라도 다르면 다른 요청이에요 |
> | 잘못될 경우 | 정상 요청이 `KEY_REUSED`로 거절돼요 |
> | 실행 범위 | 전체 앱과 실제 MySQL 8.4 |
> | 준비와 행동 | k1로 B17, K1로 B18을 승인해요 |
> | 기대값의 출처 | 키는 글자 그대로 비교한다는 약속 |
> | 오류 신호 | `Refused: KEY_REUSED` |
> | 놓칠 수 있는 위험 | 자전거 번호 같은 다른 칸의 비교 |
> | 다음 확인 | 쓰던 데이터에 이 변경을 적용하기 [[TE-6부_저장소와_트랜잭션_테스트#^te-23|23장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 유일 제약의 비교, 격리 수준, 시간의 정밀도는 제품마다 달라서 다른 제품의 통과를 증거로 쓸 수 없어요.
2. 테스트가 붙은 DB는 설정이 아니라 연결에게 제품 이름과 버전을 물어 확인해요.
3. 컨테이너는 준비 조건을 두고 한 번만 띄우며, 테스트마다 데이터만 치워요.

**직접 바꿔 볼 과제**: 자전거 번호 `B17`과 `b17`은 이 앱에서 어떻게 될까요? 앱의 코드와 DB 중 어디가 정하나요?

**면접 질문**: "테스트에서 H2 대신 Testcontainers를 쓰는 이유는 무엇입니까?" → [[TE_면접_질문#^iv-22|면접 질문 22]]

문제 풀기는 [[TE_연습문제#^ex-22|연습문제 22]].

**다음 장으로 넘어갈 기준**: 가지고 있는 프로젝트의 DB 테스트가 출력한 제품 이름과 버전을 적으면 넘어가요.

### 출처

- [Spring Boot `Replace`](https://docs.spring.io/spring-boot/api/java/org/springframework/boot/jdbc/test/autoconfigure/AutoConfigureTestDatabase.Replace.html): 테스트용으로 보는 연결의 종류. 주소만 적은 연결이 바뀌는 것은 실행으로 확인했어요.
- [MySQL 8.4 소수 초](https://dev.mysql.com/doc/refman/8.4/en/fractional-seconds.html), [날짜와 시간](https://dev.mysql.com/doc/refman/8.4/en/datetime.html), [격리 수준](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html), [문자 비교](https://dev.mysql.com/doc/refman/8.4/en/case-sensitivity.html).
- [PostgreSQL 17 격리 수준](https://www.postgresql.org/docs/17/transaction-iso.html): 기본은 `READ COMMITTED`.
- [Testcontainers 수명](https://java.testcontainers.org/test_framework_integration/manual_lifecycle_control/): 컨테이너 하나를 나눠 쓰는 방법.
- 직접 실행: `bike.ch22`. **증거의 수준**: H2 2.4.240, MySQL 8.4.13, PostgreSQL 17.12의 기본 설정.

---

## 23장. 배포 후 기존 데이터에서도 동작할까? ^te-23

### 먼저 답부터

**빈 DB에서 통과한 것으로는 몰라요. 쓰던 모양의 DB에 쓰던 데이터를 넣고 변경을 적용해 봐야 해요.**

![[te-23-1_빈_DB와_쓰던_DB.svg]]

- 유일 제약을 걸기 전에 **이미 겹친 데이터**부터 찾아요.
- 배포하는 동안에는 옛 코드와 새 코드가 **함께** 돌아요.
- 데이터가 한두 건이면 느린 목록도 빨라 보여요.

### 어떤 일이 있었나요

> 정기권 주문 번호에 유일 제약을 더했어요. CI는 매번 빈 DB에서 시작하니 모두 초록색이었어요. 운영에서는 예전에 두 번 팔린 주문 하나 때문에 변경이 중간에 멈췄어요. 칸은 하나 늘었는데 제약은 없는 **어중간한 모양**이 됐고, 다시 배포해도 앱이 켜지지 않았어요.

이 장을 마치면 변경을 쓰던 데이터에서 시험하고, 옛 코드와 함께 돌 수 있는 순서를 정할 수 있어요. 제품마다 다르다는 것([[TE-6부_저장소와_트랜잭션_테스트#^te-22|22장]])을 알면 돼요.

### 지킬 약속: 주문 하나에 정기권 하나

| 항목 | 이 장의 내용 |
|---|---|
| 입력 | memo 칸을 더하고 주문 번호에 유일 제약을 거는 V2 |
| 처음 상태 | V1의 표에 판매 세 건. 그중 `O1`이 두 번 |
| 일어나는 일 | V2 적용, 중복 정리, 다시 적용 |
| 기대 결과 | 끝까지 되거나, 하나도 바뀌지 않거나 |
| 있으면 안 되는 일 | 반만 바뀐 표, 옛 코드가 멈추는 변경 |

### 변경에도 번호와 이력이 있어요

**Flyway**는 `V1__sales.sql`, `V2__one_per_order.sql`처럼 번호가 붙은 SQL 파일을 차례로 실행하고, 어디까지 했는지 DB에 적어 두는 도구예요. 이런 변경을 **마이그레이션**(migration)이라고 해요.

**코드: V2. 칸을 더하고 이어서 제약을 걸어요**

```sql src=V2__one_per_order.sql
ALTER TABLE pass_sale ADD memo VARCHAR(40);
ALTER TABLE pass_sale ADD CONSTRAINT one_per_order UNIQUE (order_no);
```

#### 실행 직전: 중복이 있는 DB에 적용하면 memo 칸은 어떻게 될까요?

**코드: V1까지만 만들고 데이터를 넣은 뒤 V2**

```java src=OldDataTests#old
@Test void 이미_팔린_기록이_있는_DB에_적용한다() throws SQLException {
    flyway("1").migrate();  // 지금 운영의 모양
    sale("S1", "O1"); sale("S2", "O1"); sale("S3", "O2");  // O1이 두 번 팔렸어요

    assertThatThrownBy(() -> flyway("2").migrate())
            .isInstanceOf(FlywayException.class);
    System.out.println("  memo 칸: " + memo() + ", 적용 이력: " + history());
    run(c, "DELETE FROM pass_sale WHERE sale_id = 'S2'");  // 중복을 치우고
    System.out.println("  다시 적용: " + again());
}
```

#### 실행 직후: MySQL은 반만 바뀐 채 멈췄어요

**결과: MySQL**

```text out=backend/23-old lines=1-2
  memo 칸: 남음, 적용 이력: V2가 실패로 적힘
  다시 적용: 거절. Detected failed migration to version 2 (one per order).
```

**결과: PostgreSQL**

```text out=backend/23-old lines=7-8
  memo 칸: 없음, 적용 이력: V2가 없음
  다시 적용: 성공
```

MySQL은 `ALTER TABLE`을 만나면 그 자리에서 커밋해요. 그래서 먼저 더한 칸은 남고, 이력에는 실패가 적혀요. 중복을 치워도 Flyway가 먼저 **손으로 정리하라**며 멈춰요. PostgreSQL은 파일 하나를 한 트랜잭션으로 실행해서 칸까지 함께 되돌아갔어요.

| 할 일 | 까닭 |
|---|---|
| 적용하기 전에 중복을 찾아요 | 실패할 변경을 시작하지 않아요 |
| MySQL에서는 파일 하나에 변경 하나만 | 중간에 멈춰도 어중간한 모양이 없어요 |
| 이미 적용한 파일은 고치지 않아요 | 글자가 바뀌면 `checksum mismatch`로 멈춰요 |

**코드: 적용하기 전에 던지는 질문**

```java src=OldDataTests#find
@Test void 적용하기_전에_중복을_찾는다() throws SQLException {
    flyway("1").migrate();
    sale("S1", "O1"); sale("S2", "O1"); sale("S3", "O2");

    String twice = text("""
            SELECT order_no FROM pass_sale
            GROUP BY order_no HAVING COUNT(*) > 1""");
    assertThat(twice).isEqualTo("O1");
}
```

겹친 두 건 중 무엇을 남길지는 SQL이 정할 수 없어요. 환불할지, 하나로 합칠지는 **사업의 결정**이에요. 지우기 전에 원본을 남겨요.

> [!quote]- 코드와 실행 기록 원본: OldDataTests
> ```java src=OldDataTests#flyway
> Flyway flyway(String target) {
>     return Flyway.configure().dataSource(url, db.getUsername(), db.getPassword())
>             .locations("ch23/sales").target(target).load();
> }
> ```
> ```java src=OldDataTests#edited
> @Test void 이미_적용한_파일을_고치면_멈춘다() {
>     flyway("1").migrate();
>     var edited = Flyway.configure().dataSource(url, db.getUsername(), db.getPassword())
>             .locations("ch23/edited").load();       // V1의 글자를 몰래 바꿨어요
> 
>     assertThatThrownBy(edited::migrate).hasMessageContaining("checksum mismatch");
> }
> ```
> ```text out=backend/23-old
>   memo 칸: 남음, 적용 이력: V2가 실패로 적힘
>   다시 적용: 거절. Detected failed migration to version 2 (one per order).
> ✓ [1] MySQL > 이미_팔린_기록이_있는_DB에_적용한다
> ✓ [1] MySQL > 빈_DB에_처음부터_만든다
> ✓ [1] MySQL > 이미_적용한_파일을_고치면_멈춘다
> ✓ [1] MySQL > 적용하기_전에_중복을_찾는다
>   memo 칸: 없음, 적용 이력: V2가 없음
>   다시 적용: 성공
> ✓ [2] PostgreSQL > 이미_팔린_기록이_있는_DB에_적용한다
> ✓ [2] PostgreSQL > 빈_DB에_처음부터_만든다
> ✓ [2] PostgreSQL > 이미_적용한_파일을_고치면_멈춘다
> ✓ [2] PostgreSQL > 적용하기_전에_중복을_찾는다
> 발견 8, 성공 8, 실패 0, 건너뜀 0
> 종료 코드 0
> ```

### 배포하는 동안 옛 코드도 돌고 있어요

서버가 여러 대면 한 대씩 바꿔요. 그 몇 분 동안 **바뀐 표에 옛 코드가 쓰기**를 해요. `buyer` 칸을 `rider_id`로 바꾸는 일을 여섯 가지 모양에서 돌려 봤어요.

![[te-23-2_옛_코드와_새_코드.svg]]

이름을 바로 바꾸면 옛 코드가 멈춰요. 안전한 길은 **넓혔다가 좁히기**(expand and contract)예요.

1. 비워도 되는 `rider_id`를 더해요. 옛 코드는 그대로 돌아요.
2. 두 칸에 다 적는 코드를 배포해요.
3. 옛 줄의 `rider_id`를 채워요. 그 사이 옛 코드가 적은 줄도 비어 있으니, 옛 서버가 모두 내려간 뒤에 채워요.
4. `buyer`를 비워도 되게 바꾸고, 새 칸만 쓰는 코드를 배포해요.
5. 되돌릴 일이 없다고 확인되면 `buyer`를 지워요.

걸음마다 나란히 도는 두 코드로 저장과 조회를 시험해요. 이 그림은 저장만 확인했어요.

> [!quote]- 코드와 실행 기록 원본: OldAndNewCode
> ```java src=OldAndNewCode#changes
> static final Map<String, String> CHANGES = new LinkedHashMap<>();
> static {
>     CHANGES.put("바꾸기 전", "SELECT 1");
>     CHANGES.put("이름을 바로 바꿈", "ALTER TABLE pass_sale RENAME COLUMN buyer TO rider_id");
>     CHANGES.put("필수 칸을 더함", "ALTER TABLE pass_sale ADD rider_id VARCHAR(24) NOT NULL");
>     CHANGES.put("비워도 되는 칸을 더함", "ALTER TABLE pass_sale ADD rider_id VARCHAR(24) NULL");
>     CHANGES.put("옛 칸도 비워도 되게", "ALTER TABLE pass_sale ADD rider_id VARCHAR(24) NULL,"
>             + " MODIFY buyer VARCHAR(24) NULL");
>     CHANGES.put("옛 칸을 지움", "ALTER TABLE pass_sale RENAME COLUMN buyer TO rider_id");
> }
> ```
> ```java src=OldAndNewCode#codes
> static final String OLD_CODE =
>         "INSERT INTO pass_sale (sale_id, order_no, buyer, won) VALUES (?, 'O', 'U1', 9900)";
> static final String NEW_CODE = """
>         INSERT INTO pass_sale (sale_id, order_no, buyer, rider_id, won)
>         VALUES (?, 'O', 'U1', 'U1', 9900)""";  // 옮기는 동안은 두 칸에 다 적어요
> static final String NEW_ONLY =
>         "INSERT INTO pass_sale (sale_id, order_no, rider_id, won) VALUES (?, 'O', 'U1', 9900)";
> ```
> ```text out=backend/23-codes
> 표의 모양 | 옛 코드 | 두 칸에 적는 코드 | 새 칸만 쓰는 코드
> 바꾸기 전 | 저장 | 실패 | 실패
> 이름을 바로 바꿈 | 실패 | 실패 | 저장
> 필수 칸을 더함 | 실패 | 저장 | 실패
> 비워도 되는 칸을 더함 | 저장 | 저장 | 실패
> 옛 칸도 비워도 되게 | 저장 | 저장 | 저장
> 옛 칸을 지움 | 실패 | 실패 | 저장
> ```

### 데이터가 많아야 보이는 결함도 있어요

승인 목록에 자전거의 상태를 함께 보여줘요. 자전거는 필요할 때 읽도록(`LAZY`) 적었어요.

**코드: 한 건과 서른 건의 SQL 수를 비교해요**

```java src=ListQueryTests#tests
@Test void 자전거를_따로_읽는_목록() {
    int one = queries(1, rows::plain), many = queries(30, rows::plain);
    System.out.println("  1건이면 SQL " + one + "번, 30건이면 " + many + "번");
    assertThat(many).isEqualTo(one);  // 건수가 늘어도 그대로여야 해요
}
@Test void 자전거를_함께_읽는_목록() {
    int one = queries(1, rows::withBike), many = queries(30, rows::withBike);
    System.out.println("  1건이면 SQL " + one + "번, 30건이면 " + many + "번");
    assertThat(many).isEqualTo(one);
}
```

![[te-23-3_한_건으로는_안_보인다.svg]]

목록 한 번에 자전거마다 한 번씩 더 물었어요. 이것을 **N+1 문제**라고 불러요. 결과는 맞아서 값만 보는 테스트는 통과해요.

여기서 확인한 약속은 "SQL이 1번이다"가 아니라 **"건수가 늘어도 SQL 수는 그대로다"** 예요. 숫자를 못 박으면 정상적인 변경에도 깨져요.

**코드: 고친 쿼리. 자전거까지 한 번에 읽어요**

```java src=ApprovalRows#two
@Query("""
        select a from ApprovalRow a
        where a.id.tenant = :tenant order by a.id.number""")
List<ApprovalRow> plain(@Param("tenant") String tenant);

@Query("""
        select a from ApprovalRow a join fetch a.bike
        where a.id.tenant = :tenant order by a.id.number""")
List<ApprovalRow> withBike(@Param("tenant") String tenant);
```

> [!warning] 테스트 데이터가 결함을 감춰요
> 승인 서른 건이 모두 같은 자전거를 가리키면 SQL은 2번뿐이에요. 한 번 읽은 자전거를 메모리에서 다시 쓰니까요. 서른 건이 **서로 다른 자전거**를 가리키게 넣어요.

> [!quote]- 코드와 실행 기록 원본: ListQueryTests
> ```java src=ListQueryTests#count
> /** 승인을 n건 넣고 목록을 만들 때 보낸 SQL 수를 세요. */
> int queries(int n, Function<String, List<ApprovalRow>> find) {
>     fill(n);
>     em.clear();  // 들고 있던 것이 있으면 안 읽어요
>     Sql.since();
>     var lines = find.apply("A").stream().map(ApprovalList::line).toList();
>     assertThat(lines).hasSize(n);
>     return Sql.since().size();
> }
> ```
> ```java src=ApprovalRow#bike
> @ManyToOne(fetch = FetchType.LAZY)                  // 자전거는 쓸 때 읽어요
> @JoinColumn(name = "tenant_id", insertable = false, updatable = false)
> @JoinColumn(name = "bike_id", insertable = false, updatable = false)
> private Bike bike;
> ```
> ```text out=backend/23-list
>   1건이면 SQL 1번, 30건이면 1번
> ✓ 자전거를_함께_읽는_목록
>   1건이면 SQL 2번, 30건이면 31번
> ✕ 자전거를_따로_읽는_목록
>     AssertionFailedError: expected: 2
>      but was: 31
>     at ListQueryTests.java:39
> 발견 2, 성공 1, 실패 1, 건너뜀 0
> 종료 코드 1
> ```

### 테스트를 시험해요: 데이터를 비워 봐요

`이미_팔린_기록이_있는_DB에_적용한다`에서 중복 한 건을 빼요. "실패해야 한다"는 기대가 깨져서 빨간색이 되어야 해요. 그대로 초록색이면 데이터를 넣지 않은 빈 DB를 보고 있는 거예요.

CI에서는 두 가지를 모두 돌려요. **빈 DB에서 끝까지**, 그리고 **바로 전 배포의 모양에 대표 데이터를 넣고 이번 변경만**이에요.

### 무엇을 고를까요

| 확인할 것 | 데이터 | 알 수 없는 것 |
|---|---|---|
| 처음부터 만들어지는가 | 빈 DB | 쓰던 데이터에서의 실패 |
| 이번 변경이 되는가 | 이전 모양과 겹친 값, 빈 값, 긴 값 | 큰 표를 바꾸는 데 걸리는 시간 |
| 옛 코드와 함께 도는가 | 옛 코드와 새 코드가 적은 줄을 섞어서 | 실제 배포의 순서와 속도 |
| 건수가 늘어도 되는가 | 서로 다른 것을 가리키는 서른 건 | 백만 건의 실행 계획([[TE-10부_성능과_지속적_통합#^te-36\|36장]]) |

운영 데이터를 통째로 복사해 쓰지는 않아요. 개인 정보가 따라와요. 필요한 **모양**만 만들어 넣어요.

> [!note]- 실험 카드: 쓰던 데이터에 거는 유일 제약
> | 항목 | 내용 |
> |---|---|
> | 지킬 약속 | 변경은 끝까지 되거나 하나도 되지 않아요 |
> | 잘못될 경우 | 반만 바뀐 표 때문에 앱이 켜지지 않아요 |
> | 실행 범위 | 실제 MySQL과 PostgreSQL, Flyway |
> | 준비와 행동 | V1에 겹친 주문을 넣고 V2를 적용해요 |
> | 기대값의 출처 | 주문 하나에 정기권 하나라는 요구 |
> | 오류 신호 | memo 칸은 있는데 제약은 없음, 이력에 실패 |
> | 놓칠 수 있는 위험 | 큰 표를 바꾸는 동안의 잠금과 시간 |
> | 다음 확인 | 배포를 멈출 기준 [[TE-10부_성능과_지속적_통합#^te-39|39장]] |

### 스스로 확인하기

**핵심 세 문장**

1. 변경은 빈 DB와 쓰던 데이터가 있는 DB에서 따로 확인하고, 유일 제약 전에는 중복부터 찾아요.
2. MySQL은 표를 바꾸는 SQL을 되돌리지 못하므로 파일 하나에 변경 하나만 담아요.
3. 배포 중에는 옛 코드와 새 코드가 함께 돌므로, 넓힌 다음 옮기고 나서 좁혀요.

**직접 바꿔 볼 과제**: `ListQueryTests`의 `fill`에서 모든 승인이 `B1`을 가리키게 바꿔 보세요. `held_version`은 겹치지 않게 해야 해요. SQL은 몇 번인가요?

**면접 질문**: "운영 중인 테이블에 유일 제약을 추가해야 합니다. 어떤 순서로 진행하고 무엇을 테스트합니까?" → [[TE_면접_질문#^iv-23|면접 질문 23]]

문제 풀기는 [[TE_연습문제#^ex-23|연습문제 23]].

**다음 장으로 넘어갈 기준**: 가지고 있는 프로젝트의 최근 변경 하나를 골라, 옛 코드가 그 표에 쓸 때 어떻게 되는지 말하면 넘어가요.

### 출처

- [MySQL 8.4 암묵적 커밋](https://dev.mysql.com/doc/refman/8.4/en/implicit-commit.html): `ALTER TABLE` 같은 문장은 진행 중인 트랜잭션을 끝내요.
- [Flyway와 MySQL의 실패한 변경](https://www.red-gate.com/hub/product-learning/flyway/dealing-with-failed-sql-migrations-in-mariadb-or-mysql/): 되돌릴 수 없으니 정리한 뒤 `repair`를 실행해요.
- 직접 실행: `bike.ch23`. **증거의 수준**: 실제 MySQL 8.4와 PostgreSQL 17, 작은 표. 잠금 시간과 큰 표는 확인하지 않았어요.
