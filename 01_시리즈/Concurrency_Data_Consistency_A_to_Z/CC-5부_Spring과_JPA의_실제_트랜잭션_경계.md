---
tags: [spring, jpa]
---
# 5부. Spring과 JPA의 실제 트랜잭션 경계 ^part-5

이전: [[CC-4부_데이터베이스가_보장하는_범위|4부]] · [[CC_학습_로드맵|학습 로드맵]] · 다음: [[CC-6부_API와_한_번의_업무_효과|6부]]

> [!abstract] 5부에서 할 수 있게 되는 일
> 4부의 SQL을 Spring과 JPA에게 맡겨요. 애너테이션 하나로 짧아진 코드에서 **트랜잭션이 언제 열리고 닫히는지**, 자물쇠와 커밋 가운데 무엇이 먼저 끝나는지를 직접 추적해요. 그리고 같은 승인을 세 가지로 구현해 똑같은 시험 열한 개를 통과시켜요. 조건부 UPDATE([[CC-4부_데이터베이스가_보장하는_범위#^cc-12|12장]])와 격리 수준([[CC-4부_데이터베이스가_보장하는_범위#^cc-13|13장]])을 알면 준비가 됐어요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-16\|16장]] | `@Transactional`이 붙으면 언제 트랜잭션이 열릴까? | 트랜잭션이 없는 호출과, 되돌려지지 않는 실패를 찾아요 |
| [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-17\|17장]] | 메서드에 락을 걸었는데 왜 다른 요청이 먼저 들어올까? | 락, 커밋, 응답의 순서를 적고 바로잡아요 |
| [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-18\|18장]] | 낙관적 락과 비관적 락은 언제 유리할까? | 몰리는 정도와 걸리는 시간을 보고 골라요 |
| [[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-19\|19장]] | 충돌하면 어느 줄부터 재시도해야 할까? | 실패를 나누고, 다시 할 곳과 답할 말을 정해요 |

실험은 Spring Boot 4.1.3(Spring Framework 7.0.11, Hibernate 7.4.15)으로 했어요. `_실습`에서 DB를 켜고, `_실습/app`에서 `./spring/record.sh`와 `./gradlew :core:test`를 실행하면 다시 할 수 있어요. 두 DB의 결과가 다를 때만 따로 적어요.

---

## 16장. `@Transactional`이 붙으면 언제 트랜잭션이 열릴까? ^cc-16

### 먼저 답부터

**다른 객체가 스프링이 준 프록시를 거쳐 그 메서드를 부를 때, 메서드가 시작되기 직전에 열려요.**

![[cc-16-1_문을_지나야_열려요.svg]]

- 애너테이션은 표시일 뿐이에요. 실제로 여는 것은 앞에 선 **프록시**(대신 받아 주는 객체)예요.
- 같은 객체 안에서 부르면 프록시를 지나지 않아 **트랜잭션이 없어요.**
- 새 트랜잭션은 새 연결을, 새 스레드는 아예 다른 트랜잭션을 뜻해요.

### 어떤 일이 있었나요

> 승인 메서드에 분명히 `@Transactional`이 붙어 있어요. 그런데 장애가 난 날 "자전거는 사용 불가인데 승인 기록이 없는" 행이 여러 개 나왔어요. 앱에서 온 요청만 그랬고, 관리자 화면에서 온 요청은 멀쩡했어요.

이 장을 마치면 호출 하나를 골라 "트랜잭션 있음/없음, 연결 몇 개"를 적을 수 있어요. 스프링에서 객체를 주입받아 써 봤으면 충분해요.

### 같은 메서드인데 부른 곳에 따라 달라요

#### 실행 직전: 자전거를 바꾸고 일부러 실패해요

**코드: 바깥 메서드에는 애너테이션이 없어요**

```java src=SelfCall#service
@Service
static class RentalService {
    final JdbcClient jdbc;
    RentalService(JdbcClient jdbc) { this.jdbc = jdbc; }

    void approveFromApp(String bike) {     // @Transactional이 없어요
        approve(bike);                     // this.approve(...)와 같아요
    }

    @Transactional
    void approve(String bike) {
        jdbc.sql("UPDATE bike SET bike_state = 'HELD', version_no = 8"
                + " WHERE tenant_id = 'A' AND bike_id = ?").param(bike).update();
        throw new IllegalStateException("승인을 넣기 전에 실패");
    }
}
```

`approve`는 자전거를 바꾼 뒤 실패해요. 밖에서 바로 부를 때와 `approveFromApp`을 거칠 때, 자전거는 되돌려질까요?

#### 실행 직후: 안에서 부른 쪽만 바뀐 채 남았어요

| 부른 방법 | 트랜잭션 | 실패한 뒤 자전거 |
|---|---|---|
| 밖에서 `approve` | 있음 | `사용 가능·7`. 되돌려졌어요 |
| `approveFromApp`을 거쳐서 | **없음** | `사용 불가·8`. 그대로 남았어요 |

주입받은 객체의 이름을 찍어 보면 `RentalService$$SpringCGLIB$$…`처럼 나와요. 우리 클래스를 물려받아 스프링이 만든 프록시예요. `this`는 프록시가 아니라 **진짜 객체**예요.

고치는 방법은 트랜잭션이 필요한 메서드를 **다른 클래스로 옮겨** 주입받는 거예요. 바깥 메서드에 애너테이션을 붙여도 되지만, 그러면 그 메서드가 하는 외부 호출까지 트랜잭션 안에 들어가요([[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-17|17장]]).

> [!quote]- 실행 기록 원본: SelfCall
> ```text out=app/spring-SelfCall
> [MySQL 8.4]
>   주입받은 객체: SelfCall$RentalService$$SpringCGLIB$$…
>   밖에서 approve 호출:         트랜잭션 있음, 실패한 뒤 자전거 사용 가능·7
>   approveFromApp을 거쳐 호출:  트랜잭션 없음, 실패한 뒤 자전거 사용 불가·8
> [PostgreSQL 17]
>   주입받은 객체: SelfCall$RentalService$$SpringCGLIB$$…
>   밖에서 approve 호출:         트랜잭션 있음, 실패한 뒤 자전거 사용 가능·7
>   approveFromApp을 거쳐 호출:  트랜잭션 없음, 실패한 뒤 자전거 사용 불가·8
> ```

### 실패했다고 늘 되돌려지지는 않아요

![[cc-16-2_무엇이_되돌려지나.svg]]

기본 규칙은 **`RuntimeException`과 `Error`만 롤백**이에요. `IOException` 같은 검사 예외(반드시 처리하라고 컴파일러가 요구하는 예외)는 그대로 커밋돼요. Kotlin은 처리를 요구하지 않지만 예외의 종류는 같아서 결과도 같아요.

잡아서 삼키면 프록시는 실패를 몰라요. 되돌리고 싶다면 다시 던지세요.

**정확히 말하면** 안쪽 메서드의 실패를 삼킨 경우가 가장 헷갈려요. 안쪽도 같은 트랜잭션을 타고 있어서, 안쪽 프록시가 이미 "이 트랜잭션은 되돌릴 것"이라고 **표시**했어요. 바깥이 커밋하려는 순간 `UnexpectedRollbackException`이 나와요. 마일리지가 정말 없어도 되는 일이라면 같은 트랜잭션에 두지 말고 커밋 뒤로 미뤄요([[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-28|28장]]).

> [!quote]- 코드와 실행 기록 원본: RollbackRules
> ```java src=RollbackRules#rules
> @Transactional
> void unchecked() { hold(); throw new IllegalStateException("장치 오류"); }
> 
> @Transactional
> void checked() throws IOException { hold(); throw new IOException("장치 오류"); }
> 
> @Transactional(rollbackFor = Exception.class)
> void checkedButTold() throws IOException {
>     hold(); throw new IOException("장치 오류");
> }
> 
> @Transactional
> void swallowed() {
>     hold();
>     try { throw new IllegalStateException("장치 오류"); }
>     catch (IllegalStateException e) { /* 로그만 남기고 계속 */ }
> }
> ```
> ```java src=RollbackRules#joined
> @Transactional
> void innerFailed() {
>     hold();
>     try { points.add(); }              // 같은 트랜잭션에 함께 들어가요
>     catch (IllegalStateException e) { /* 마일리지는 없어도 되니까 계속 */ }
> }
> ```
> ```text out=app/spring-RollbackRules
> [MySQL 8.4]
>   RuntimeException을 던짐       호출한 쪽이 받은 것: IllegalStateException        자전거 사용 가능·7
>   IOException을 던짐            호출한 쪽이 받은 것: IOException                  자전거 사용 불가·8
>   IOException + rollbackFor  호출한 쪽이 받은 것: IOException                  자전거 사용 가능·7
>   잡아서 삼킴                     호출한 쪽이 받은 것: 성공                           자전거 사용 불가·8
>   안쪽 실패를 밖에서 삼킴              호출한 쪽이 받은 것: UnexpectedRollbackException  자전거 사용 가능·7
> [PostgreSQL 17]
>   RuntimeException을 던짐       호출한 쪽이 받은 것: IllegalStateException        자전거 사용 가능·7
>   IOException을 던짐            호출한 쪽이 받은 것: IOException                  자전거 사용 불가·8
>   IOException + rollbackFor  호출한 쪽이 받은 것: IOException                  자전거 사용 가능·7
>   잡아서 삼킴                     호출한 쪽이 받은 것: 성공                           자전거 사용 불가·8
>   안쪽 실패를 밖에서 삼킴              호출한 쪽이 받은 것: UnexpectedRollbackException  자전거 사용 가능·7
> ```

### 새 트랜잭션은 연결을 하나 더 써요

`@Transactional` 메서드가 다른 `@Transactional` 메서드를 부르면 어떻게 할지 정한 것이 **전파**(propagation)예요.

![[cc-16-3_연결은_몇_개.svg]]

`REQUIRES_NEW`는 바깥이 실패해도 안쪽이 남아요. 실패 기록을 꼭 남겨야 할 때 써요. 실험에서도 바깥이 롤백된 뒤에 안쪽 기록 한 건이 남았어요.

| 전파 | 바깥 트랜잭션이 있으면 | 없으면 |
|---|---|---|
| `REQUIRED`(기본) | 함께 타요 | 새로 열어요 |
| `REQUIRES_NEW` | 바깥을 멈춰 두고 **새 연결**로 열어요 | 새로 열어요 |
| `NOT_SUPPORTED` | 바깥을 멈춰 두고 트랜잭션 없이 해요 | 그냥 해요 |
| `MANDATORY` | 함께 타요 | `IllegalTransactionStateException` |
| `NESTED` | 같은 연결의 중간 저장점을 써요. **JPA에서는 오류**가 났어요 | 새로 열어요 |

> [!quote]- 실행 기록 원본: WhichConnection
> ```text out=app/spring-WhichConnection
> [MySQL 8.4]
>   바깥                   main · 트랜잭션 있음 · 연결 1
>     안쪽 REQUIRED        main · 트랜잭션 있음 · 연결 1
>   바깥                   main · 트랜잭션 있음 · 연결 1
>     안쪽 REQUIRES_NEW    main · 트랜잭션 있음 · 연결 2
>   바깥                   main · 트랜잭션 있음 · 연결 1
>     안쪽 NOT_SUPPORTED   main · 트랜잭션 없음 · 연결 2
>   바깥 없이 MANDATORY    IllegalTransactionStateException
>   바깥                   main · 트랜잭션 있음 · 연결 1
>   바깥 안에서 NESTED     NestedTransactionNotSupportedException
>     안쪽 REQUIRES_NEW    main · 트랜잭션 있음 · 연결 2
>   바깥이 실패한 뒤       자전거 B18 사용 가능·7, REQUIRES_NEW로 남긴 기록 1건
> [PostgreSQL 17]
>   바깥                   main · 트랜잭션 있음 · 연결 1
>     안쪽 REQUIRED        main · 트랜잭션 있음 · 연결 1
>   바깥                   main · 트랜잭션 있음 · 연결 1
>     안쪽 REQUIRES_NEW    main · 트랜잭션 있음 · 연결 2
>   바깥                   main · 트랜잭션 있음 · 연결 1
>     안쪽 NOT_SUPPORTED   main · 트랜잭션 없음 · 연결 2
>   바깥 없이 MANDATORY    IllegalTransactionStateException
>   바깥                   main · 트랜잭션 있음 · 연결 1
>   바깥 안에서 NESTED     NestedTransactionNotSupportedException
>     안쪽 REQUIRES_NEW    main · 트랜잭션 있음 · 연결 2
>   바깥이 실패한 뒤       자전거 B18 사용 가능·7, REQUIRES_NEW로 남긴 기록 1건
> ```

### 연결을 둘 쓰는 요청은 풀을 멈출 수 있어요

![[cc-16-4_하나씩_쥐고_하나_더.svg]]

**코드: 바깥도 연결 하나, 안쪽도 연결 하나**

```java src=NeedTwo#two
@Service
static class Audit {
    final JdbcClient jdbc;
    Audit(JdbcClient jdbc) { this.jdbc = jdbc; }
    // 연결을 하나 더 빌려요
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void write() { jdbc.sql("SELECT 1").query(Integer.class).single(); }
}
@Service
static class Approve {
    final Audit audit;
    Approve(Audit audit) { this.audit = audit; }
    @Transactional  // 이미 하나를 쥐었어요
    void approve(CyclicBarrier bothHoldOne) throws Exception {
        bothHoldOne.await(2, TimeUnit.SECONDS);
        audit.write();
    }
}
```

연결이 2개일 때는 둘 다 2초 뒤 `CannotCreateTransactionException`으로 실패했고, 3개일 때는 둘 다 바로 성공했어요. DB의 교착이 아니라서 DB는 알아채지 못해요. 연결을 기다리는 한도가 없다면 영영 멈춰요.

요청마다 하나를 쥔 채 하나를 더 빌린다면, 연결은 동시에 처리하는 요청 수보다 **적어도 하나 많아야** 모두 멈추는 일이 없어요. 그래도 처리량은 절반이 되니, 꼭 필요한 곳에만 써요.

> [!quote]- 실행 기록 원본: NeedTwo
> ```text out=app/spring-NeedTwo
> 연결 2개, 동시 요청 2건
> [MySQL 8.4]
>   요청 하나: CannotCreateTransactionException (2.1초)
>   다른 하나: CannotCreateTransactionException (2.1초)
> [PostgreSQL 17]
>   요청 하나: CannotCreateTransactionException (2.0초)
>   다른 하나: CannotCreateTransactionException (2.0초)
> 연결 3개, 동시 요청 2건
> [MySQL 8.4]
>   요청 하나: 성공 (0.1초)
>   다른 하나: 성공 (0.1초)
> [PostgreSQL 17]
>   요청 하나: 성공 (0.1초)
>   다른 하나: 성공 (0.1초)
> ```

### 스레드가 바뀌면 트랜잭션도 끊겨요

![[cc-16-5_따로_가는_알림.svg]]

스프링은 트랜잭션과 연결을 **지금 스레드**에 묶어 둬요. `@Async`, `CompletableFuture`, 코루틴의 다른 디스패처로 넘기면 따라가지 않아요.

| 비동기로 넘긴 일 | 생기는 문제 |
|---|---|
| 방금 저장한 것을 조회 | 아직 커밋 전이라 안 보여요. 0건이었어요 |
| 알림, 결제 같은 바깥일 | 승인이 롤백돼도 이미 나갔어요 |
| 엔티티를 넘겨서 수정 | 관리하는 컨텍스트가 달라 저장되지 않거나, 두 스레드가 함께 만져요 |

커밋된 뒤에 시작하게 하거나, 할 일을 같은 트랜잭션에 저장해 두고 나중에 꺼내 해요([[CC-8부_메시지와_캐시에서_정합성_지키기#^cc-28|28장]]).

> [!quote]- 코드와 실행 기록 원본: AsyncEdge
> ```java src=AsyncEdge#async
> @Service
> static class Notice {
>     final JdbcClient jdbc;
>     Notice(JdbcClient jdbc) { this.jdbc = jdbc; }
>     @Async
>     CompletableFuture<Integer> send() {              // 다른 스레드, 다른 연결
>         int visible = jdbc.sql("SELECT COUNT(*) FROM approval")
>                 .query(Integer.class).single();
>         return CompletableFuture.completedFuture(visible);
>     }
> }
> @Service
> static class Rental {
>     final JdbcClient jdbc; final Notice notice;
>     Rental(JdbcClient jdbc, Notice notice) {
>         this.jdbc = jdbc; this.notice = notice;
>     }
>     @Transactional
>     void approve() throws Exception {
>         jdbc.sql("INSERT INTO approval VALUES"
>                 + " ('A', 'R1', 'U1', 'APPROVE', 'k1', 'B17', 8)").update();
>         int visible = notice.send().get(3, TimeUnit.SECONDS);
>         throw new IllegalStateException("알림을 보낸 뒤 실패");
>     }
> }
> ```
> ```text out=app/spring-AsyncEdge
> [MySQL 8.4]
>   승인하는 쪽: main · 트랜잭션 있음 · 연결 1, 승인 1건이 보임
>   알림 보내는 쪽: 다른 스레드 · 트랜잭션 없음 · 연결 2, 승인 0건이 보임
>   승인이 롤백된 뒤: 승인 0건, 알림은 이미 나감
> [PostgreSQL 17]
>   승인하는 쪽: main · 트랜잭션 있음 · 연결 1, 승인 1건이 보임
>   알림 보내는 쪽: 다른 스레드 · 트랜잭션 없음 · 연결 2, 승인 0건이 보임
>   승인이 롤백된 뒤: 승인 0건, 알림은 이미 나감
> ```

### 무엇을 고를까요

| 보호 카드 | `@Transactional` |
|---|---|
| 무엇을 지키나 | 메서드 안에서 바꾼 것이 함께 확정되거나 함께 취소되는 것 |
| 어디까지 지키나 | 프록시를 거친 호출, 같은 스레드, 같은 DB. **남과의 경쟁은 아니에요** |
| 언제 결정되나 | 메서드가 끝난 **뒤** 프록시가 커밋할 때 |
| 지면 어떻게 하나 | 예외는 부른 쪽에서 받아요. 커밋할 때 나는 예외도 있으니 메서드 안의 `catch`로는 부족해요 |
| 남는 위험 | 자기 호출, 검사 예외, 삼킨 예외, 풀의 고갈 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 저장 몇 개를 묶기 | 따로 뗀 클래스의 짧은 메서드에 `@Transactional` |
| 외부 호출이 섞인 흐름 | 바깥은 트랜잭션 없이, 저장하는 부품만 트랜잭션 |
| 범위를 눈에 보이게 하고 싶음 | `TransactionTemplate`으로 블록을 직접 감싸기 |
| 실패해도 남겨야 하는 기록 | `REQUIRES_NEW`. 연결 수를 함께 계산해요 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 동시 요청 20개, 연결 20개인 서비스가 승인마다 `REQUIRES_NEW`로 감사 기록을 남겨요. 바쁜 시간에 왜 한꺼번에 멈추는지 설명하고, 연결을 늘리지 않고 고쳐 보세요. [[CC_연습문제#^ex-16|연습문제 16]] · [[CC_연습문제_해설#^sol-16|해설 16]]

**면접 질문**: "`@Transactional`을 붙였는데 롤백이 안 됐어요. 무엇을 확인하나요?" [[CC_면접_질문#^iv-16|면접 질문 16]]
- 꼬리 질문: 안쪽 메서드의 예외를 잡았는데 왜 바깥까지 롤백되나요?
- 꼬리 질문: 트랜잭션 안에서 `@Async`를 부르면 무엇이 보이나요?

**핵심 세 문장**
1. 트랜잭션은 프록시가 열고 닫아요. 프록시를 지나지 않는 호출에는 없어요.
2. 되돌려지는 것은 프록시가 알게 된 실패, 그중 실행 중 예외예요.
3. 새 트랜잭션은 연결을, 새 스레드는 경계를 하나 더 만들어요.

**다음 장으로 넘어갈 기준**: 호출 그림에 트랜잭션의 시작과 끝을 그릴 수 있으면 돼요. 커밋은 메서드가 끝난 뒤에 일어난다고 했어요. 그러면 메서드 안에서 쥔 자물쇠는 언제 풀릴까요?

### 출처

- 자기 호출, 기본 롤백 규칙, 모든 예외에 롤백하는 설정(6.2부터): [Spring Framework, Using @Transactional](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/annotations.html)
- `UnexpectedRollbackException`, `REQUIRES_NEW`와 풀의 크기, `NESTED`의 조건: [Transaction Propagation](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/tx-propagation.html)
- 직접 실행(단일 JVM, 실제 두 DB): `SelfCall`, `RollbackRules`, `WhichConnection`, `NeedTwo`, `AsyncEdge`

---

## 17장. 메서드에 락을 걸었는데 왜 다른 요청이 먼저 들어올까? ^cc-17

### 먼저 답부터

**락은 메서드가 끝날 때 풀리는데, 커밋은 그 뒤에 프록시가 하기 때문이에요.**

![[cc-17-1_커밋_전에_풀린_자물쇠.svg]]

- `@Transactional` 메서드 안의 락은 **커밋을 감싸지 못해요.**
- JVM의 락을 쓴다면 락이 **바깥**, 트랜잭션이 안쪽이어야 해요.
- 서버가 둘이면 그래도 소용없어요. **DB의 조건이나 잠금**에 맡겨요.

### 어떤 일이 있었나요

> 대여소의 남은 자전거 수가 자꾸 어긋나서 메서드에 `synchronized`를 붙였어요. 혼자 시험할 때는 맞았는데 사람이 몰리니 여전히 틀려요. "자바 락이 고장 났나?"라는 말까지 나왔어요.

이 장을 마치면 락, UPDATE, 커밋, 응답의 순서를 적고 틈을 짚을 수 있어요. 락([[CC-2부_Java_메모리_모델과_동기화#^cc-06|06장]])과 프록시([[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-16|16장]])를 알면 돼요.

### 감싸는 순서가 거꾸로였어요

#### 실행 직전: 자물쇠의 자리만 달라요

**코드: 트랜잭션이 바깥, 자물쇠가 안쪽**

```java src=LockThenCommit#inside
@Transactional                       // 트랜잭션이 바깥
void lockInside() {
    lock.lock();                     // 자물쇠가 안쪽
    try {
        takeOne();
    } finally {
        lock.unlock();
    }
}                                    // 커밋은 여기서 나간 뒤에
```

**코드: 자물쇠가 바깥, 커밋까지 안쪽**

```java src=LockThenCommit#outside
void lockOutside() {
    lock.lock();                     // 자물쇠가 바깥
    try {
        tx.executeWithoutResult(s -> takeOne());    // 커밋까지 안에서
    } finally {
        lock.unlock();
    }
}
```

두 스레드가 10대에서 한 대씩 빼요. 200번 되풀이하면 8대가 아닌 적이 몇 번일까요?

#### 실행 직후: 안쪽 자물쇠는 거의 매번 틀렸어요

![[cc-17-2_누가_누구를_감싸나.svg]]

가끔 틀리는 것이 아니에요. 락을 기다리던 스레드는 풀리자마자 들어오는데, 앞사람의 커밋은 이제 막 시작했으니까요. 두 DB 모두 200번 중 190번 넘게 한 대가 사라졌어요.

> [!quote]- 실행 기록 원본: LockThenCommit
> `takeOne`은 엔티티를 읽어 1을 빼요. UPDATE는 커밋할 때 나가요.
> ```text out=app/spring-LockThenCommit
> [MySQL 8.4]
>   자물쇠가 트랜잭션 안쪽: 10대에서 두 번 뺀 뒤 9대
>     A 락 얻음 → A 읽기 10 → A 락 놓음 → B 락 얻음 → B 읽기 10 → B 락 놓음 → A UPDATE 보냄 → B UPDATE 보냄 → A 커밋 → B 커밋
>   자물쇠가 트랜잭션 바깥쪽: 10대에서 두 번 뺀 뒤 8대
>     A 락 얻음 → A 읽기 10 → A UPDATE 보냄 → A 커밋 → A 락 놓음 → B 락 얻음 → B 읽기 9 → B UPDATE 보냄 → B 커밋 → B 락 놓음
>   순서를 강제하지 않고 200번, 자물쇠 안쪽: 한 대가 사라진 적 195번
>   순서를 강제하지 않고 200번, 자물쇠 바깥쪽: 한 대가 사라진 적 0번
> [PostgreSQL 17]
>   자물쇠가 트랜잭션 안쪽: 10대에서 두 번 뺀 뒤 9대
>     A 락 얻음 → A 읽기 10 → A 락 놓음 → A UPDATE 보냄 → B 락 얻음 → B 읽기 10 → B 락 놓음 → B UPDATE 보냄 → A 커밋 → B 커밋
>   자물쇠가 트랜잭션 바깥쪽: 10대에서 두 번 뺀 뒤 8대
>     A 락 얻음 → A 읽기 10 → A UPDATE 보냄 → A 커밋 → A 락 놓음 → B 락 얻음 → B 읽기 9 → B UPDATE 보냄 → B 커밋 → B 락 놓음
>   순서를 강제하지 않고 200번, 자물쇠 안쪽: 한 대가 사라진 적 191번
>   순서를 강제하지 않고 200번, 자물쇠 바깥쪽: 한 대가 사라진 적 0번
> ```

### 응답은 커밋 뒤에, UPDATE는 생각보다 늦게

진짜 HTTP 요청 하나를 보내고 일어난 순서를 적었어요.

![[cc-17-3_응답까지의_순서.svg]]

| 하는 일 | 언제 | 남에게 보이나요 |
|---|---|---|
| 엔티티의 값 바꾸기 | 메서드 안 | 아니요. 내 메모리예요 |
| **flush**(바뀐 값을 SQL로 보내기) | 직접 부르지 않으면 커밋 직전 | 아니요. 아직 확정 전이에요. 다만 행은 잠겨요 |
| 자물쇠 놓기 | 메서드 끝 | 다음 스레드가 들어와요 |
| **커밋** | 메서드가 끝난 뒤, 프록시가 | **여기서부터 보여요** |
| 응답 | 커밋이 끝난 뒤 | 손님이 받아요 |

`flush()`를 메서드 안에서 불러도 자물쇠보다 커밋이 늦는 것은 같았어요. SQL을 보낸 것과 확정한 것은 달라요.

> [!quote]- 실행 기록 원본: UntilResponse
> ```text out=app/spring-UntilResponse
> [MySQL 8.4]
>   그냥 두면
>     자물쇠 얻음 → 값 바꿈 → 메서드 끝, 자물쇠 놓음 → UPDATE 보냄 → 커밋 → 컨트롤러가 돌려줌 → 손님이 응답 받음: 남은 자전거 9
>   메서드 안에서 flush()를 부르면
>     자물쇠 얻음 → 값 바꿈 → UPDATE 보냄 → 메서드 끝, 자물쇠 놓음 → 커밋 → 컨트롤러가 돌려줌 → 손님이 응답 받음: 남은 자전거 9
> [PostgreSQL 17]
>   그냥 두면
>     자물쇠 얻음 → 값 바꿈 → 메서드 끝, 자물쇠 놓음 → UPDATE 보냄 → 커밋 → 컨트롤러가 돌려줌 → 손님이 응답 받음: 남은 자전거 9
>   메서드 안에서 flush()를 부르면
>     자물쇠 얻음 → 값 바꿈 → UPDATE 보냄 → 메서드 끝, 자물쇠 놓음 → 커밋 → 컨트롤러가 돌려줌 → 손님이 응답 받음: 남은 자전거 9
> ```

### 서버가 둘이면 자물쇠도 둘이에요

커밋까지 감싼 `synchronized (TwoProcesses.class)`로 숫자를 600번 더했어요. 클래스에 건 락은 "하나뿐"일까요?

![[cc-17-4_JVM마다_다른_자물쇠.svg]]

클래스 객체는 JVM마다 하나씩 있어요. 프로세스가 둘이면 서로의 자물쇠를 볼 수 없어요. 배포할 때 새 서버와 옛 서버가 잠깐 함께 떠 있는 것만으로도 이 상황이 돼요.

> [!quote]- 코드와 실행 기록 원본: TwoProcesses
> ```java src=TwoProcesses#locked
> static void addOne(Connection c) throws SQLException {
>     synchronized (TwoProcesses.class) {          // 이 JVM 안에 하나뿐인 자물쇠
>         int seen;
>         try (var s = c.createStatement(); var r = s.executeQuery(
>                 "SELECT bikes FROM dock WHERE id = 1")) {
>             r.next(); seen = r.getInt(1);
>         }
>         try (var p = c.prepareStatement(
>                 "UPDATE dock SET bikes = ? WHERE id = 1")) {
>             p.setInt(1, seen + 1); p.executeUpdate();
>         }
>         c.commit();                              // 커밋까지 감쌌어요
>     }
> }
> ```
> ```text out=app/spring-TwoProcesses
> [MySQL 8.4]
>   프로세스 1개 × 스레드 2개, 모두 600번 더함: 600
>   프로세스 2개 × 스레드 1개, 모두 600번 더함: 318
> [PostgreSQL 17]
>   프로세스 1개 × 스레드 2개, 모두 600번 더함: 600
>   프로세스 2개 × 스레드 1개, 모두 600번 더함: 362
> ```

### DB의 잠금은 커밋까지 이어져요. 그래서 짧아야 해요

DB의 행 잠금은 커밋이나 롤백에서 풀리니 이 틈이 없어요. 모든 서버가 함께 보기도 하고요. 대신 **트랜잭션이 길면 잠금도 길어요.** 잠근 채 0.3초짜리 외부 호출을 했더니 이렇게 됐어요. 연결 풀은 5개예요.

![[cc-17-5_잠근_채_기다리기.svg]]

B17을 기다리는 요청들이 연결을 모두 쥐고 있어서, **상관없는 B18의 요청**까지 연결을 못 얻고 기다렸어요. 외부 호출은 잠그기 전에 끝내요. 호출하는 동안 상태가 바뀔 수 있으니, 잠근 뒤에 **다시 확인**해요.

기다리는 한도도 꼭 둬요. MySQL의 기본 한도는 50초이고, PostgreSQL은 기본으로 한도가 없어요. 이 책의 실습 앱은 연결을 만들 때 3초로 맞춰요.

| DB | 연결마다 한도 두기 |
|---|---|
| MySQL | `SET SESSION innodb_lock_wait_timeout = 3` |
| PostgreSQL | `SET lock_timeout = '3s'` |

> [!quote]- 코드와 실행 기록 원본: HoldTime
> ```java src=HoldTime#inside
> Runnable callInside = () -> tx.executeWithoutResult(s -> {
>     lab.jdbc.sql("SELECT version_no FROM bike WHERE tenant_id = 'A'"
>             + " AND bike_id = 'B17' FOR UPDATE").query(Integer.class).single();
>     callDevice();                                   // 잠근 채 0.3초
> });
> ```
> ```java src=HoldTime#outside
> Runnable callOutside = () -> {
>     callDevice();                                   // 먼저 묻고
>     tx.executeWithoutResult(s ->                    // 짧게 잠가요
>         lab.jdbc.sql("SELECT version_no FROM bike WHERE tenant_id = 'A'"
>                 + " AND bike_id = 'B17' FOR UPDATE")
>                 .query(Integer.class).single());
> };
> ```
> ```text out=app/spring-HoldTime
> [MySQL 8.4]
>   잠근 채 외부 호출     B17 요청 5건이 모두 끝나기까지 1.6초, 그사이 온 B18 요청 하나는 0.3초
>   외부 호출 뒤에 잠금    B17 요청 5건이 모두 끝나기까지 0.3초, 그사이 온 B18 요청 하나는 0.0초
> [PostgreSQL 17]
>   잠근 채 외부 호출     B17 요청 5건이 모두 끝나기까지 1.5초, 그사이 온 B18 요청 하나는 0.3초
>   외부 호출 뒤에 잠금    B17 요청 5건이 모두 끝나기까지 0.3초, 그사이 온 B18 요청 하나는 0.0초
> ```

### 무엇을 고를까요

| 보호 카드 | 커밋까지 감싼 JVM 락 |
|---|---|
| 무엇을 지키나 | 읽기부터 커밋까지 한 스레드만 들어가는 것 |
| 어디까지 지키나 | **이 JVM 하나**, 이 락을 쓰는 코드 |
| 언제 결정되나 | 락을 얻은 때. 커밋한 뒤에 풀어야 해요 |
| 지면 어떻게 하나 | 기다려요. 한도를 두면 포기할 수 있어요 |
| 남는 위험 | 서버가 늘어나는 날, 바깥에 이미 열린 트랜잭션, 다른 코드의 직접 수정 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 데이터가 DB에 있음 | JVM 락 대신 조건부 UPDATE, 버전 검사, 행 잠금([[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-18\|18장]]) |
| 이 서버의 메모리만 지킴 | JVM 락. 트랜잭션과 섞지 않아요 |
| 같은 서버 안에서 DB로 몰리는 줄을 줄이고 싶음 | JVM 락은 **부하를 줄이는 용도**로만, 정확성은 DB에 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 자물쇠를 트랜잭션 바깥으로 옮겼는데도 한 대가 사라져요. 이 메서드를 부르는 쪽을 살펴보고 원인을 찾으세요. [[CC_연습문제#^ex-17|연습문제 17]] · [[CC_연습문제_해설#^sol-17|해설 17]]

**면접 질문**: "`@Transactional`과 `synchronized`를 함께 쓰면 왜 안전하지 않나요?" [[CC_면접_질문#^iv-17|면접 질문 17]]
- 꼬리 질문: 메서드 안에서 `flush()`를 부르면 해결되나요?
- 꼬리 질문: 락을 바깥으로 옮기면 서버가 둘이어도 괜찮나요?

**핵심 세 문장**
1. 락 해제, flush, 커밋, 응답은 서로 다른 순간이고, 남에게 보이는 것은 커밋부터예요.
2. JVM의 락은 커밋을 감싸야 하고, 그래도 그 JVM 안에서만 통해요.
3. DB의 잠금은 커밋까지 이어지니, 잠근 채 바깥을 부르지 않아요.

**다음 장으로 넘어갈 기준**: 요청 하나의 순서에 "남이 들어올 수 있는 틈"을 표시할 수 있으면 돼요. DB에 맡기기로 했다면, 나중에 확인할까요 아니면 먼저 잠글까요?

### 출처

- 프록시가 메서드를 감싸는 구조: [Spring Framework, Using @Transactional](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/annotations.html)
- 잠금을 기다리는 한도와 기본값: [MySQL 8.4 `innodb_lock_wait_timeout`](https://dev.mysql.com/doc/refman/8.4/en/innodb-parameters.html#sysvar_innodb_lock_wait_timeout), [PostgreSQL 17 `lock_timeout`](https://www.postgresql.org/docs/17/runtime-config-client.html#GUC-LOCK-TIMEOUT)
- 직접 실행: `LockThenCommit`, `UntilResponse`, `HoldTime`(단일 JVM, 실제 두 DB), `TwoProcesses`(실제 두 프로세스). 외부 호출은 0.3초 쉬는 것으로 흉내 냈어요

---

## 18장. 낙관적 락과 비관적 락은 언제 유리할까? ^cc-18

### 먼저 답부터

**부딪히는 일이 드물면 나중에 확인하고, 자주 부딪히거나 다시 하기 비싸면 먼저 잠가요. SQL 하나로 끝나면 둘 다 필요 없어요.**

![[cc-18-1_나중에_확인_먼저_잠금.svg]]

- **낙관적 잠금**은 잠그지 않아요. 저장할 때 번호가 그대로인지 확인해요.
- **비관적 잠금**은 읽을 때부터 잠가요. 진 쪽은 일을 버리는 대신 기다려요.
- 몰리면 둘 다 느려져요. **읽고 쓰는 사이를 없애는 것**이 가장 빨라요.

### 어떤 일이 있었나요

> "충돌은 드물 테니 낙관적 락으로 하죠." 평소에는 좋았어요. 그런데 한정 수량 이벤트 날, 같은 행에 요청이 몰리자 대부분이 실패하고 다시 하기를 되풀이했어요. DB는 바쁜데 성공은 늘지 않았어요.

이 장을 마치면 같은 승인을 세 가지로 구현하고, 상황에 맞는 것을 숫자로 고를 수 있어요. 엔티티를 조회하고 저장해 봤으면 충분해요.

### `@Version`은 UPDATE에 번호 조건을 붙여 줘요

**코드: 번호 필드에 표시 하나**

```java src=Bike#entity
@Entity @Table(name = "bike") @IdClass(Bike.Id.class)
public class Bike {
    public record Id(String tenantId, String bikeId) implements Serializable { }
    public enum State { AVAILABLE, HELD }

    @jakarta.persistence.Id String tenantId;
    @jakarta.persistence.Id String bikeId;
    @Enumerated(EnumType.STRING) @Column(name = "bike_state") State state;
    @Version @Column(name = "version_no") int version;

    protected Bike() { }
    public boolean isAvailableAt(int seen) {
        return state == State.AVAILABLE && version == seen;
    }
    public void hold() { state = State.HELD; }
    public void release() { state = State.AVAILABLE; }
    public int version() { return version; }
    public State state() { return state; }
}
```

`hold()`는 상태만 바꾸는데, 실제로 나간 SQL은 이랬어요.

```sql
update bike set bike_state=?, version_no=?
where tenant_id=? and bike_id=? and version_no=?
```

손으로 쓴 조건부 UPDATE([[CC-4부_데이터베이스가_보장하는_범위#^cc-12|12장]])와 같은 문장이에요. 번호를 올리고 비교하는 일은 JPA가 해요. **코드에서 번호를 직접 바꾸지 마세요.** 관리 중인 엔티티의 번호를 바꿔도 비교에는 처음 읽은 번호가 쓰여요. 화면이 가져온 옛 번호를 넣어 봐도 막히지 않는다는 뜻이에요. 과제에서 직접 확인해요.

지면 예외가 나는데, **어디에서** 나는지가 중요해요.

![[cc-18-2_예외는_어디서.svg]]

flush를 부르지 않으면 UPDATE가 커밋할 때 나가니, 메서드 안의 `catch`에는 아무것도 잡히지 않아요. 잡는 코드는 **트랜잭션 바깥**에 둬요.

**정확히 말하면** 예외의 이름도 부른 길에 따라 달라요. 리포지토리의 `flush()`와 커밋에서는 스프링이 바꾼 `ObjectOptimisticLockingFailureException`이 나왔고, `EntityManager.flush()`를 일반 서비스에서 직접 부르면 바뀌지 않은 `OptimisticLockException`이 나왔어요.

> [!quote]- 실행 기록 원본: VersionCheck
> ```text out=app/spring-VersionCheck
> [MySQL 8.4]
>   보낸 SQL: update bike set bike_state=?,version_no=? where tenant_id=? and bike_id=? and version_no=?
>   flush 없음             메서드 안에서는 아무 일 없음                                           부른 쪽이 받은 것: ObjectOptimisticLockingFailureException
>   em.flush()           메서드 안에서 OptimisticLockException                            부른 쪽이 받은 것: OptimisticLockException
>   repository.flush()   메서드 안에서 ObjectOptimisticLockingFailureException            부른 쪽이 받은 것: ObjectOptimisticLockingFailureException
> [PostgreSQL 17]
>   보낸 SQL: update bike set bike_state=?,version_no=? where tenant_id=? and bike_id=? and version_no=?
>   flush 없음             메서드 안에서는 아무 일 없음                                           부른 쪽이 받은 것: ObjectOptimisticLockingFailureException
>   em.flush()           메서드 안에서 OptimisticLockException                            부른 쪽이 받은 것: OptimisticLockException
>   repository.flush()   메서드 안에서 ObjectOptimisticLockingFailureException            부른 쪽이 받은 것: ObjectOptimisticLockingFailureException
> ```

### 같은 승인을 세 가지로 구현했어요

셋 다 `seen`(처리하기 시작할 때 읽은 번호)을 받고, 지면 예외를 던져요. 트랜잭션 안에서 이유를 찾지 않아요.

![[cc-18-3_세_구현이_지는_곳.svg]]

**코드: JPA의 번호 검사로 승인하기**

```java src=VersionApprover#version
@Component
@ConditionalOnProperty(name = "moduta.approver", havingValue = "version")
public class VersionApprover implements Approver {
    private final Bikes bikes; private final Approvals approvals;
    VersionApprover(Bikes b, Approvals a) { bikes = b; approvals = a; }

    @Override @Transactional
    public Approved attempt(Approve c, int seen) {
        var bike = bikes.findById(new Bike.Id(c.tenantId(), c.bikeId()))
                .orElseThrow(Lost::new);
        if (!bike.isAvailableAt(seen)) throw new Lost();
        bike.hold();
        bikes.flush();                 // 여기서 UPDATE. 번호가 다르면 여기서 져요
        var approval = new Approval(c, Ids.approval(), bike.version());
        approvals.saveAndFlush(approval);        // flush 뒤라 새 번호를 알아요
        return approval.toResult();
    }
}
```

승인 이력에는 **새 번호 8**이 들어가야 해요. JPA는 flush할 때 엔티티의 번호를 올리니, `bikes.flush()` 뒤에 읽어야 해요.

**코드: 먼저 잠그고, 잠근 뒤에 다시 확인하기**

```java src=LockingApprover#locking
@Component
@ConditionalOnProperty(name = "moduta.approver", havingValue = "locking")
public class LockingApprover implements Approver {
    private final Bikes bikes; private final Approvals approvals;
    LockingApprover(Bikes b, Approvals a) { bikes = b; approvals = a; }

    @Override @Transactional
    public Approved attempt(Approve c, int seen) {
        var bike = bikes.findLocked(c.tenantId(), c.bikeId())   // 여기서 기다려요
                .orElseThrow(Lost::new);
        if (!bike.isAvailableAt(seen)) throw new Lost();  // 잠근 뒤의 값이에요
        bike.hold();
        bikes.flush();
        var approval = new Approval(c, Ids.approval(), bike.version());
        approvals.saveAndFlush(approval);
        return approval.toResult();
    }
}
```

**코드: `findLocked`가 보내는 조회**

```java src=Bikes#locked
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("select b from Bike b where b.tenantId = :tenant and b.bikeId = :bike")
Optional<Bike> findLocked(String tenant, String bike);
```

잠갔어도 **확인은 빼면 안 돼요.** 기다리는 동안 남이 빌려 갔을 수 있으니까요. 두 대 이상을 잠글 때는 이름 순서로 잠가 교착을 피해요([[CC-4부_데이터베이스가_보장하는_범위#^cc-15|15장]]).

> [!quote]- 코드 원본: 조건부 UPDATE로 승인하기
> ```java src=ConditionalApprover#conditional
> @Component
> @ConditionalOnProperty(name = "moduta.approver", havingValue = "conditional")
> public class ConditionalApprover implements Approver {
>     private final JdbcClient jdbc;
>     ConditionalApprover(JdbcClient jdbc) { this.jdbc = jdbc; }
> 
>     @Override @Transactional
>     public Approved attempt(Approve c, int seen) {
>         int changed = jdbc.sql("""
>                 UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
>                 WHERE tenant_id = :tenant AND bike_id = :bike
>                   AND bike_state = 'AVAILABLE' AND version_no = :seen
>                 """)
>                 .param("tenant", c.tenantId()).param("bike", c.bikeId())
>                 .param("seen", seen).update();
>         if (changed != 1) throw new Lost();           // 되돌리고 밖에서 판정해요
> 
>         var result = new Approved(Ids.approval(), c.bikeId(), seen + 1, "HELD");
>         jdbc.sql("""
>                 INSERT INTO approval (tenant_id, approval_id, rider_id,
>                     operation_name, idem_key, bike_id, held_version)
>                 VALUES (?, ?, ?, 'APPROVE', ?, ?, ?)
>                 """)
>                 .params(c.tenantId(), result.approvalId(), c.riderId(),
>                         c.key(), c.bikeId(), result.heldVersion()).update();
>         return result;                                // 커밋은 이 뒤에 일어나요
>     }
> }
> ```

### 잠금 모드마다 나가는 SQL이 달라요

| 모드 | 읽기 뒤에 붙은 말 (MySQL / PostgreSQL) | 하는 일 |
|---|---|---|
| `OPTIMISTIC` | 없음. 커밋 직전에 번호를 한 번 더 읽어요 | 읽기만 한 행이 그대로였는지 확인 |
| `OPTIMISTIC_FORCE_INCREMENT` | 없음. 커밋할 때 번호를 올려요 | 자식만 바꿔도 부모의 번호를 올려 **공통 행**([[CC-4부_데이터베이스가_보장하는_범위#^cc-15\|15장]])으로 쓰기 |
| `PESSIMISTIC_READ` | `for share` | 함께 읽되 아무도 못 바꾸게 |
| `PESSIMISTIC_WRITE` | `for update` / `for no key update` | 바꾸려고 잠그기 |

기다리는 한도는 힌트로 줘요. 그런데 **힌트가 모든 DB에서 통하지는 않아요.** 연결의 한도를 3초로 맞춰 두고, 남이 잠근 행을 읽어 봤어요.

| `jakarta.persistence.lock.timeout` | MySQL 8.4 | PostgreSQL 17 |
|---|---|---|
| 적지 않음 | 3초 뒤 실패 | 3초 뒤 실패 |
| `1000`(1초) | **3초 뒤 실패. 힌트가 무시됐어요** | 1초 뒤 실패 |
| `0` | 바로 실패(`nowait`) | 바로 실패(`nowait`) |
| `-2` | 건너뜀(`skip locked`) | 건너뜀(`skip locked`) |

명세에서도 이 값은 힌트예요. MySQL에서는 연결의 한도([[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-17|17장]])를 믿고, 힌트를 쓴다면 이렇게 재 보세요.

> [!quote]- 실행 기록 원본: LockModes
> ```text out=app/spring-LockModes
> [MySQL 8.4]
>   OPTIMISTIC                  SQL 2개, 읽기 뒤에 붙은 말: (없음)       커밋 뒤 번호: 7
>   OPTIMISTIC_FORCE_INCREMENT  SQL 2개, 읽기 뒤에 붙은 말: (없음)       커밋 뒤 번호: 8
>   PESSIMISTIC_READ            SQL 1개, 읽기 뒤에 붙은 말: for share  커밋 뒤 번호: 7
>   PESSIMISTIC_WRITE           SQL 1개, 읽기 뒤에 붙은 말: for update 커밋 뒤 번호: 7
>   PESSIMISTIC_WRITE, 한도 안 적음     읽기 뒤에 붙은 말: for update                       3.1초 뒤 LockTimeoutException
>   PESSIMISTIC_WRITE, 한도 1000ms   읽기 뒤에 붙은 말: for update                       3.0초 뒤 LockTimeoutException
>   PESSIMISTIC_WRITE, 한도 0ms      읽기 뒤에 붙은 말: for update nowait                0.0초 뒤 LockTimeoutException
>   PESSIMISTIC_WRITE, 한도 -2       읽기 뒤에 붙은 말: for update skip locked           0.0초 뒤 Skipped
> [PostgreSQL 17]
>   OPTIMISTIC                  SQL 2개, 읽기 뒤에 붙은 말: (없음)       커밋 뒤 번호: 7
>   OPTIMISTIC_FORCE_INCREMENT  SQL 2개, 읽기 뒤에 붙은 말: (없음)       커밋 뒤 번호: 8
>   PESSIMISTIC_READ            SQL 1개, 읽기 뒤에 붙은 말: for share  커밋 뒤 번호: 7
>   PESSIMISTIC_WRITE           SQL 1개, 읽기 뒤에 붙은 말: for no key update 커밋 뒤 번호: 7
>   PESSIMISTIC_WRITE, 한도 안 적음     읽기 뒤에 붙은 말: for no key update                3.0초 뒤 PessimisticLockException
>   PESSIMISTIC_WRITE, 한도 1000ms   읽기 뒤에 붙은 말: for no key update                1.0초 뒤 PessimisticLockException
>   PESSIMISTIC_WRITE, 한도 0ms      읽기 뒤에 붙은 말: for no key update nowait         0.0초 뒤 PessimisticLockException
>   PESSIMISTIC_WRITE, 한도 -2       읽기 뒤에 붙은 말: for no key update skip locked    0.0초 뒤 Skipped
> ```

### 몰리면 순위가 바뀌어요

#### 실행 직전: 모두 성공할 때까지 160번 더해요

스레드 8개가 20번씩, 읽고 0.02초 생각한 뒤 저장해요. 행이 100개일 때와 1개일 때를 비교해요. 지면 처음부터 다시 해요. 어느 쪽이 얼마나 느려질까요?

#### 실행 직후: 낙관적 잠금은 일을 700번 버렸어요

![[cc-18-4_몰릴_때와_흩어질_때.svg]]

흩어지면 차이가 거의 없어요. 한 행에 몰리면 잠그든 안 잠그든 **한 번에 하나씩** 성공하니 걸린 시간은 비슷해요. 다른 것은 버린 일이에요. `@Version`은 160번 성공하려고 약 700번을 더 했어요. 그만큼 DB가 다른 요청에 쓸 힘을 잃어요.

`UPDATE … SET amount = amount + 1`은 생각하는 시간이 잠금 밖에 있어서 몰려도 빨랐어요. **SQL 하나로 쓸 수 있는 규칙인지** 먼저 살펴보는 이유예요.

이 숫자는 이 컴퓨터의 것이에요. 순위와 이유만 가져가고, 내 서비스의 시간은 직접 재세요.

> [!quote]- 실행 기록 원본: WhichIsBetter
> ```text out=app/spring-WhichIsBetter
> [MySQL 8.4]
>   행 100개, 읽고 쓰는 사이  0ms  @Version 0.3초(다시 9번)        먼저 잠금 0.2초     UPDATE 하나 0.0초
>   행 100개, 읽고 쓰는 사이 20ms  @Version 0.6초(다시 13번)       먼저 잠금 0.5초     UPDATE 하나 0.4초
>   행   1개, 읽고 쓰는 사이  0ms  @Version 0.8초(다시 727번)      먼저 잠금 0.2초     UPDATE 하나 0.0초
>   행   1개, 읽고 쓰는 사이 20ms  @Version 3.6초(다시 710번)      먼저 잠금 3.5초     UPDATE 하나 0.4초
> [PostgreSQL 17]
>   행 100개, 읽고 쓰는 사이  0ms  @Version 0.1초(다시 2번)        먼저 잠금 0.1초     UPDATE 하나 0.0초
>   행 100개, 읽고 쓰는 사이 20ms  @Version 0.5초(다시 13번)       먼저 잠금 0.5초     UPDATE 하나 0.4초
>   행   1개, 읽고 쓰는 사이  0ms  @Version 0.4초(다시 702번)      먼저 잠금 0.1초     UPDATE 하나 0.0초
>   행   1개, 읽고 쓰는 사이 20ms  @Version 3.5초(다시 813번)      먼저 잠금 3.5초     UPDATE 하나 0.4초
> ```

### 한꺼번에 바꾸면 번호 검사를 지나쳐요

![[cc-18-5_벌크가_지나친_것.svg]]

**코드: 여러 행을 한 문장으로 바꾸는 JPQL**

```java src=BulkUpdate#bulk
em.createQuery("update Bike b set b.state = HELD where b.bikeId = 'B17'")
        .executeUpdate();
```

이런 **벌크 연산**은 엔티티를 거치지 않고 DB로 바로 가요. 그래서 문제가 둘 생겨요.

| 문제 | 실험에서 | 고치기 |
|---|---|---|
| 손에 든(영속성 컨텍스트의) 엔티티가 옛 값 | 엔티티는 `사용 가능`, DB는 `사용 불가` | 벌크 뒤에 `em.clear()`. Spring Data는 `@Modifying(clearAutomatically = true)` |
| 번호가 안 올라감 | 옛 번호를 든 트랜잭션이 **충돌 없이** 커밋 | 번호도 함께 올리기. Hibernate에서는 `update versioned Bike …` |

`versioned`를 붙이니 옛 번호로 커밋하던 쪽이 예외를 받았어요. 직접 쓴 SQL도 같아요. **같은 행을 바꾸는 모든 경로가 번호를 올려야** 버전 검사가 통해요.

> [!quote]- 실행 기록 원본: BulkUpdate
> ```text out=app/spring-BulkUpdate
> [MySQL 8.4]
>   벌크 UPDATE 뒤: 손에 든 엔티티 AVAILABLE·7, DB 사용 불가·7
>   em.clear() 뒤 다시 읽으면: HELD·7
>   보통        벌크 뒤 옛 번호 7로 커밋한 A: 성공                 DB 사용 불가·8
>   versioned 벌크 뒤 옛 번호 7로 커밋한 A: RollbackException  DB 사용 불가·8
> [PostgreSQL 17]
>   벌크 UPDATE 뒤: 손에 든 엔티티 AVAILABLE·7, DB 사용 불가·7
>   em.clear() 뒤 다시 읽으면: HELD·7
>   보통        벌크 뒤 옛 번호 7로 커밋한 A: 성공                 DB 사용 불가·8
>   versioned 벌크 뒤 옛 번호 7로 커밋한 A: RollbackException  DB 사용 불가·8
> ```

### 무엇을 고를까요

| 보호 카드 | 낙관적 잠금 `@Version` | 비관적 잠금 `PESSIMISTIC_WRITE` |
|---|---|---|
| 무엇을 지키나 | 읽은 번호가 그대로일 때만 저장 | 읽은 뒤 아무도 못 바꾸는 것 |
| 어디까지 지키나 | 번호를 올리는 모든 경로, 이 행 하나 | 이 DB의 모든 연결, 잠근 행 |
| 언제 결정되나 | flush나 커밋 | 잠금을 얻은 때 |
| 지면 어떻게 하나 | 새 트랜잭션에서 다시 읽어 판단해요 | 기다리거나 한도를 넘겨 포기해요 |
| 남는 위험 | 벌크 연산, 몰릴 때의 헛수고, 여러 행의 규칙 | 교착, 긴 트랜잭션, 연결 고갈 |

**상황별로 고르기**

| 상황 | 고를 것 |
|---|---|
| 조건과 변경이 SQL 하나에 들어감 | 조건부 UPDATE |
| 화면을 열어 두고 한참 뒤에 저장 | 낙관적 잠금. 사람이 생각하는 동안 잠가 둘 수 없어요 |
| 드물게 부딪히는 수정 | 낙관적 잠금 |
| 한 행에 몰리고, 실패하면 안 되고, 짧게 끝남 | 비관적 잠금 |
| 읽고 나서 계산이 오래 걸림 | 계산을 밖으로 빼고 조건부로 저장 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 화면이 번호 7을 보여 준 뒤 10분이 지나 저장 버튼을 눌렀어요. 서버는 엔티티를 새로 읽어 `version` 필드에 7을 넣고 저장해요. 그사이 번호가 8이 됐다면 막힐까요? [[CC_연습문제#^ex-18|연습문제 18]] · [[CC_연습문제_해설#^sol-18|해설 18]]

**면접 질문**: "낙관적 락과 비관적 락 가운데 무엇을 고르시겠어요?" [[CC_면접_질문#^iv-18|면접 질문 18]]
- 꼬리 질문: `@Version` 충돌 예외를 서비스 메서드 안에서 잡으려고 했는데 안 잡혀요. 왜죠?
- 꼬리 질문: 관리자용 벌크 UPDATE를 추가했더니 버전 검사가 뚫렸어요. 어떻게 고치나요?

**핵심 세 문장**
1. 낙관적 잠금은 진 쪽의 일을 버리고, 비관적 잠금은 진 쪽을 기다리게 해요.
2. 어느 쪽이든 같은 행을 바꾸는 모든 경로가 규칙을 따라야 해요.
3. 읽고 쓰는 사이의 시간이 짧을수록 둘 다 덜 필요해요.

**다음 장으로 넘어갈 기준**: 세 구현에서 지는 줄을 짚을 수 있으면 돼요. 졌다면 그다음은요? 다시 하면 될까요, 거절해야 할까요?

### 출처

- 번호는 제공자만 바꿀 수 있음(2.5절), 잠금 모드와 한도 힌트(3.5절), 벌크 연산(4.11절): [Jakarta Persistence 3.2](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2)
- 벌크 뒤의 `clearAutomatically`: [Spring Data JPA `@Modifying`](https://docs.spring.io/spring-data/jpa/docs/current/api/org/springframework/data/jpa/repository/Modifying.html)
- 버전 필드의 관리: [A Short Guide to Hibernate 7](https://docs.hibernate.org/orm/7.4/introduction/html_single/)
- 직접 실행(단일 JVM, 실제 두 DB): `VersionCheck`, `LockModes`, `WhichIsBetter`(스레드 8개), `BulkUpdate`. MySQL이 1초 힌트를 무시한 것은 Hibernate 7.4.15와 이 드라이버에서 본 결과예요

---

## 19장. 충돌하면 어느 줄부터 재시도해야 할까? ^cc-19

### 먼저 답부터

**실패한 줄이 아니라, 판단에 쓴 값을 읽은 첫 줄부터예요. 그 전에 "다시 해도 되는 실패"인지부터 나눠요.**

![[cc-19-1_실패의_네_갈래.svg]]

- 교착과 직렬화 실패는 **트랜잭션 전체**를 새로 시작해요.
- 졌다면 다시 하지 말고 **새 트랜잭션에서 이유를 찾아** 답해요.
- 커밋하다 끊겼다면 실패가 아니라 **모르는 것**이에요.

### 어떤 일이 있었나요

> 교착 오류가 가끔 나서, 실패한 UPDATE를 세 번까지 다시 하게 고쳤어요. 오류는 사라졌어요. 그런데 며칠 뒤, 함께 바뀌었어야 할 두 자전거 가운데 **하나만** 바뀐 기록이 발견됐어요. 로그에는 "성공"만 있었어요.

이 장을 마치면 실패 목록을 보고 다시 할 곳, 다시 할 횟수, 손님에게 할 말을 정할 수 있어요. 예외 처리와 롤백([[CC-5부_Spring과_JPA의_실제_트랜잭션_경계#^cc-16|16장]])을 알면 돼요.

### 트랜잭션 안에서 다시 하면 앞의 변경이 사라져요

#### 실행 직전: 둘째 UPDATE에서 교착이 나요

**코드: 실패한 문장만 되풀이하는 메서드**

```java src=RetryPlace#inside
@Transactional
void retryInside() {
    touch("B17");                              // 첫째 변경
    for (int attempt = 1; ; attempt++) {
        try { touch("B18"); return; }          // 둘째 변경에서 교착
        catch (PessimisticLockingFailureException e) {
            if (attempt == 3) throw e;         // 실패한 문장만 다시
        }
    }
}
```

B17을 바꾸고, B18을 바꾸다가 교착이 났어요. 상대도 두 대를 1씩 올려요. 끝나면 둘 다 9여야 해요.

#### 실행 직후: MySQL은 조용히 반쪽을 커밋했어요

![[cc-19-2_실패한_문장만_다시.svg]]

MySQL은 교착의 희생자를 **통째로** 롤백해요. 첫째 변경도 이미 없어졌는데, 그 뒤에 보낸 둘째 문장은 새로 시작된 트랜잭션에서 성공했고 커밋됐어요. 메서드는 성공으로 끝나요. PostgreSQL은 다음 문장부터 거절해서 적어도 들키기는 해요.

> [!quote]- 실행 기록 원본: RetryPlace
> ```text out=app/spring-RetryPlace
> [MySQL 8.4]
>   상대가 두 대를 1씩 올리니, 우리 것까지 합치면 둘 다 9가 돼야 해요
>   트랜잭션 안에서 다시  결과 성공                               B17 8, B18 9
>   트랜잭션 밖에서 다시  결과 성공                               B17 9, B18 9
>   밖에서 다시 할 때 메서드가 실행된 횟수: 2
> [PostgreSQL 17]
>   상대가 두 대를 1씩 올리니, 우리 것까지 합치면 둘 다 9가 돼야 해요
>   트랜잭션 안에서 다시  결과 UncategorizedSQLException        B17 8, B18 8
>   트랜잭션 밖에서 다시  결과 성공                               B17 9, B18 9
>   밖에서 다시 할 때 메서드가 실행된 횟수: 2
> ```

### 다시 하는 자리는 트랜잭션 바깥이에요

**코드: 스프링 7의 재시도 애너테이션**

```java src=RetryPlace#outside
@Retryable(includes = PessimisticLockingFailureException.class,
        maxRetries = 2, delay = 20, jitter = 10)
@Transactional
public void retryOutside() {
    touch("B17");
    touch("B18");
}
```

같은 메서드에 둘을 함께 붙여도 돼요. 스프링 7은 재시도를 늘 트랜잭션 **바깥**에 둬요. 그래서 시도마다 트랜잭션이 새로 열려요. 메서드가 두 번 실행됐고, 둘 다 9가 됐어요. 설정 클래스에 `@EnableResilientMethods`가 있어야 켜져요.

| 정할 것 | 이유 |
|---|---|
| 무엇에만 다시 하나 | 기본값은 **모든 예외**예요. `includes`로 좁혀요 |
| 몇 번까지 | 기본값은 처음 한 번 + 3번이에요. 끝없이 하지 않아요 |
| 얼마나 쉬나 | 똑같이 쉬면 또 부딪혀요. `jitter`로 조금씩 다르게 쉬어요([[CC-6부_API와_한_번의_업무_효과#^cc-23\|23장]]) |
| 다시 해도 되는 일인가 | 외부 결제나 문자가 안에 있으면 두 번 나가요. 그런 일은 밖으로 빼요 |

엔티티는 시도마다 **새로 읽어요.** 실패한 트랜잭션에서 들고 있던 엔티티를 다음 시도에 넘기면 옛 값으로 다시 판단하게 돼요.

### 이름이 아니라 할 일로 나눠요

실패를 하나씩 진짜로 일으켜 봤어요. 같은 일인데 DB에 따라 예외의 이름이 달랐어요.

| 일어난 일 | MySQL의 예외 | PostgreSQL의 예외 | 할 일 |
|---|---|---|---|
| 교착 | `CannotAcquireLock…` 1213 | `PessimisticLockingFailure…` 40P01 | 처음부터 다시 |
| 직렬화 실패 | 이 순서에서는 안 남 | `CannotAcquireLock…` 40001 | 처음부터 다시 |
| 잠금 시간 초과 | `CannotAcquireLock…` 1205 | **`UncategorizedSQL…`** 55P03 | 처음부터 다시. 한도 안에서만 |
| 연결을 못 빌림 | `CannotCreateTransaction…` | 같음 | 시작도 못 했어요. 쉬었다가 다시 |
| 버전 충돌 | `ObjectOptimisticLocking…` | 같음 | 이유 찾기 |
| 유일 제약 위반 | `DuplicateKey…` 1062 | `DuplicateKey…` 23505 | 이유 찾기 |
| 외래키 위반 | `DataIntegrityViolation…` 1452 | `DataIntegrityViolation…` 23503 | 멈추고 알리기. 코드 오류예요 |
| 커밋 직전에 연결이 끊김 | `RecoverableDataAccess…` | `DataAccessResourceFailure…` | **확인하기** |

이름의 끝은 모두 `Exception`이라 줄였어요. 스프링이 DB마다 다른 이름을 바꿔 주지만(예외 번역), 두 DB가 완전히 같지는 않아요. PostgreSQL의 잠금 시간 초과는 `PessimisticLockingFailureException`만 잡는 코드를 빠져나가요. 그래서 이 책의 앱은 DB가 준 **SQLSTATE**(표준 오류 코드)를 먼저 봐요.

| 앱의 이름표 | 뜻 | 여기에 넣은 것 |
|---|---|---|
| `TRANSIENT` | 처음부터 다시 | `40001`, `40P01`, `55P03`, 시작도 못 한 것 |
| `LOST` | 이유 찾기 | 유일 제약, 버전 충돌, 바뀐 행 0개 |
| `UNKNOWN` | 커밋됐는지 확인하기 | `08…`, `57P…`, 커밋하다가 난 오류 |
| `OTHER` | 멈추고 알리기 | 나머지 모두 |

> [!quote]- 코드 원본: 실패를 네 갈래로 나누는 Failure
> ```java src=Failure#failure
> public enum Failure {
>     LOST, TRANSIENT, UNKNOWN, OTHER;
> 
>     public static Failure of(RuntimeException e) {
>         for (Throwable t = e; t != null; t = t.getCause())
>             if (t instanceof SQLException s && s.getSQLState() != null)
>                 switch (s.getSQLState()) {
>                     case "40001", "40P01", "55P03" -> { return TRANSIENT; }
>                     case "23505" -> { return LOST; }              // PostgreSQL
>                     case "23000" -> { return s.getErrorCode() == 1062
>                             ? LOST : OTHER; }                     // MySQL
>                     default -> { if (s.getSQLState().matches("(08|57P).*"))
>                             return UNKNOWN; }                     // 연결이 끊김
>                 }
>         if (e instanceof Lost || e instanceof OptimisticLockingFailureException)
>             return LOST;
>         if (e instanceof CannotCreateTransactionException)
>             return TRANSIENT;                       // 시작도 못 했어요
>         if (e instanceof TransactionSystemException
>                 || e instanceof JpaSystemException)
>             return UNKNOWN;                         // 커밋하다가 실패
>         return OTHER;
>     }
> }
> ```

> [!quote]- 실행 기록 원본: ErrorNames
> ```text out=app/spring-ErrorNames
> [MySQL 8.4]
>   교착               40001/1213   CannotAcquireLockException                 할 일: TRANSIENT
>   직렬화 실패           오류 없음
>   잠금 시간 초과         40001/1205   CannotAcquireLockException                 할 일: TRANSIENT
>   버전 충돌(@Version)  -            ObjectOptimisticLockingFailureException    할 일: LOST
>   유일 제약 위반         23000/1062   DuplicateKeyException                      할 일: LOST
>   외래키 위반           23000/1452   DataIntegrityViolationException            할 일: OTHER
>   연결을 못 빌림         -            CannotCreateTransactionException           할 일: TRANSIENT
>   쓰던 연결이 끊김        -            JpaSystemException                         할 일: UNKNOWN
>   커밋 직전에 연결이 끊김    08S01        RecoverableDataAccessException             할 일: UNKNOWN
> [PostgreSQL 17]
>   교착               40P01        PessimisticLockingFailureException         할 일: TRANSIENT
>   직렬화 실패           40001        CannotAcquireLockException                 할 일: TRANSIENT
>   잠금 시간 초과         55P03        UncategorizedSQLException                  할 일: TRANSIENT
>   버전 충돌(@Version)  -            ObjectOptimisticLockingFailureException    할 일: LOST
>   유일 제약 위반         23505        DuplicateKeyException                      할 일: LOST
>   외래키 위반           23503        DataIntegrityViolationException            할 일: OTHER
>   연결을 못 빌림         -            CannotCreateTransactionException           할 일: TRANSIENT
>   쓰던 연결이 끊김        -            JpaSystemException                         할 일: UNKNOWN
>   커밋 직전에 연결이 끊김    57P01        DataAccessResourceFailureException         할 일: UNKNOWN
> ```

### 졌다면 새로 읽어서 이유를 답해요

![[cc-19-3_트랜잭션을_나눈_승인.svg]]

**코드: 할 일에 따라 갈라지는 반복**

```java src=ApprovalService#loop
/** seen은 끝까지 바꾸지 않아요. 새 번호로 다시 하면 다른 판단이 되니까요. */
Approved approveAt(Approve c, int seen) {
    for (int attempt = 1; ; attempt++) {
        try {
            return approver.attempt(c, seen);         // 새 트랜잭션, 커밋까지
        } catch (RuntimeException e) {
            switch (Failure.of(e)) {
                case LOST -> { return whyNot(c, seen, e); }
                case UNKNOWN -> { return facts.before(c)   // 커밋됐나요?
                        .orElseThrow(() -> new OutcomeUnknown(e)); }
                case OTHER -> throw e;
                case TRANSIENT -> {
                    if (attempt == MAX_ATTEMPTS) throw new TryAgain(e);
                    pause(attempt);                   // 쉬었다가 처음부터
                }
            }
        }
    }
}
```

**코드: 진 이유 찾기**

```java src=ApprovalService#why
/** 새 트랜잭션에서 이유를 찾아요: 내 성공 → 다른 입력 → 남이 빌림 → 그 밖의 변화. */
private Approved whyNot(Approve c, Integer seen, RuntimeException cause) {
    Optional<Approved> mine = facts.before(c);
    if (mine.isPresent()) return mine.get();
    if (facts.availableVersion(c) != Objects.requireNonNullElse(seen, -1))
        throw new Refused(Refused.Reason.BIKE_CHANGED);
    throw cause;                                      // 경쟁이 아닌 진짜 오류
}
```

> [!quote]- 코드 원본: 승인 명령 하나를 끝까지 책임지는 ApprovalService
> ```java src=ApprovalService#approve
> static final int MAX_ATTEMPTS = 3;
> 
> public Approved approve(Approve c) {
>     // 결과를 보여 주기 전에 권한부터
>     permissions.check(c.tenantId(), c.riderId());
>     var before = facts.before(c);
>     if (before.isPresent()) return before.get();      // 재전송: 최초 결과 그대로
>     int seen;
>     try { seen = facts.availableVersion(c); }
>     // 그사이 내 명령이 성공했나요?
>     catch (Refused e) { return whyNot(c, null, e); }
>     return approveAt(c, seen);
> }
> 
> /** seen은 끝까지 바꾸지 않아요. 새 번호로 다시 하면 다른 판단이 되니까요. */
> Approved approveAt(Approve c, int seen) {
>     for (int attempt = 1; ; attempt++) {
>         try {
>             return approver.attempt(c, seen);         // 새 트랜잭션, 커밋까지
>         } catch (RuntimeException e) {
>             switch (Failure.of(e)) {
>                 case LOST -> { return whyNot(c, seen, e); }
>                 case UNKNOWN -> { return facts.before(c)   // 커밋됐나요?
>                         .orElseThrow(() -> new OutcomeUnknown(e)); }
>                 case OTHER -> throw e;
>                 case TRANSIENT -> {
>                     if (attempt == MAX_ATTEMPTS) throw new TryAgain(e);
>                     pause(attempt);                   // 쉬었다가 처음부터
>                 }
>             }
>         }
>     }
> }
> 
> /** 새 트랜잭션에서 이유를 찾아요: 내 성공 → 다른 입력 → 남이 빌림 → 그 밖의 변화. */
> private Approved whyNot(Approve c, Integer seen, RuntimeException cause) {
>     Optional<Approved> mine = facts.before(c);
>     if (mine.isPresent()) return mine.get();
>     if (facts.availableVersion(c) != Objects.requireNonNullElse(seen, -1))
>         throw new Refused(Refused.Reason.BIKE_CHANGED);
>     throw cause;                                      // 경쟁이 아닌 진짜 오류
> }
> ```

어디에도 `@Transactional`이 없어요. 부르는 부품마다 트랜잭션이 따로 열리고 닫혀요.

| 눈여겨볼 줄 | 이유 |
|---|---|
| `attempt(c, seen)`의 `seen` | 다시 할 때도 **처음 본 번호**를 써요. 새 번호로 바꾸면 "비어 있던 그 자전거"가 아닌 다른 상태를 승인하게 돼요 |
| `whyNot`의 첫 줄 | 진 이유가 **내 요청의 앞선 성공**일 수 있어요. 그러면 거절이 아니라 그 결과를 줘요([[CC-6부_API와_한_번의_업무_효과#^cc-20\|20장]]) |
| `throw cause` | 번호도 그대로이고 내 성공도 없으면 경쟁이 아니에요. "이미 나갔어요"로 덮지 않아요 |
| `TryAgain`, `OutcomeUnknown` | 거절과 다른 말로 답해요. 잠깐의 문제를 "대여 불가"로 바꾸면 빌릴 수 있는 자전거를 거절하게 돼요 |

### 세 구현이 같은 시험을 통과했어요

![[cc-19-4_같은_약속_네_구현.svg]]

진짜 HTTP로 요청하고, 새 연결로 DB의 최종 상태를 확인했어요. 두 DB에서 시험마다 다섯 번씩 했어요.

일부러 틀린 "조건 없음"은 **두 회원의 경쟁**(T3)과 **옛 번호를 들고 늦게 돌아온 작업**(T10)에서 걸렸어요. 유일 제약이 있는데도 걸린 이유는, 늦은 쪽이 번호를 9로 한 번 더 올리고 9번 승인을 넣었기 때문이에요. 8번에 한 건, 9번에 한 건이라 제약도 [[CC-4부_데이터베이스가_보장하는_범위#^cc-12|12장]]의 검사 SQL도 정상이라고 해요. **두 사람이 승인됐는데도요.** 시험이 API의 응답까지 봐야 하는 이유예요.

> [!quote]- 실행 기록 원본: 계약 시험
> "예약" 칸과 커밋 확인을 잃는 시험(T12)은 6부에서 더한 거예요.
> ```text out=app/계약-T1~T12
> [MySQL 8.4] 시험마다 5번
>   조건 없음 | 조건부 UPDATE | @Version | 먼저 잠금 | 예약 | 시험
>   통과 | 통과 | 통과 | 통과 | 통과 | T1 처음 승인
>   통과 | 통과 | 통과 | 통과 | 통과 | T2 응답을 잃고 다시 보냄
>   실패 | 통과 | 통과 | 통과 | 통과 | T3 두 회원이 한 자전거를 다툼
>   통과 | 통과 | 통과 | 통과 | 통과 | T4 같은 키에 다른 자전거
>   통과 | 통과 | 통과 | 통과 | 통과 | T5 권한 없는 지역
>   통과 | 통과 | 통과 | 통과 | 통과 | T6 커밋 전에 실패한 뒤 다시 보냄
>   통과 | 통과 | 통과 | 통과 | 통과 | T7 같은 요청 둘이 겹침
>   통과 | 통과 | 통과 | 통과 | 통과 | T8 같은 키로 두 자전거를 동시에
>   통과 | 통과 | 통과 | 통과 | 통과 | T9 두 회원이 우연히 같은 키
>   실패 | 통과 | 통과 | 통과 | 통과 | T10 7을 읽고 늦게 돌아온 작업
>   통과 | 통과 | 통과 | 통과 | 통과 | T11 반납과 재대여 뒤의 재전송
>   통과 | 통과 | 통과 | 통과 | 통과 | T12 커밋된 뒤 확인을 잃음
>   통과 | 통과 | 통과 | 통과 | 통과 | T12 커밋되기 전에 끊김
> [PostgreSQL 17] 시험마다 5번
>   조건 없음 | 조건부 UPDATE | @Version | 먼저 잠금 | 예약 | 시험
>   통과 | 통과 | 통과 | 통과 | 통과 | T1 처음 승인
>   통과 | 통과 | 통과 | 통과 | 통과 | T2 응답을 잃고 다시 보냄
>   실패 | 통과 | 통과 | 통과 | 통과 | T3 두 회원이 한 자전거를 다툼
>   통과 | 통과 | 통과 | 통과 | 통과 | T4 같은 키에 다른 자전거
>   통과 | 통과 | 통과 | 통과 | 통과 | T5 권한 없는 지역
>   통과 | 통과 | 통과 | 통과 | 통과 | T6 커밋 전에 실패한 뒤 다시 보냄
>   통과 | 통과 | 통과 | 통과 | 통과 | T7 같은 요청 둘이 겹침
>   통과 | 통과 | 통과 | 통과 | 통과 | T8 같은 키로 두 자전거를 동시에
>   통과 | 통과 | 통과 | 통과 | 통과 | T9 두 회원이 우연히 같은 키
>   실패 | 통과 | 통과 | 통과 | 통과 | T10 7을 읽고 늦게 돌아온 작업
>   통과 | 통과 | 통과 | 통과 | 통과 | T11 반납과 재대여 뒤의 재전송
>   통과 | 통과 | 통과 | 통과 | 통과 | T12 커밋된 뒤 확인을 잃음
>   통과 | 통과 | 통과 | 통과 | 통과 | T12 커밋되기 전에 끊김
> ```
> ```java src=BlindApprover#blind
> @Component
> @ConditionalOnProperty(name = "moduta.approver", havingValue = "blind")
> public class BlindApprover implements Approver {
>     private final JdbcClient jdbc;
>     BlindApprover(JdbcClient jdbc) { this.jdbc = jdbc; }
> 
>     @Override @Transactional
>     public Approved attempt(Approve c, int seen) {  // seen을 쓰지 않아요
>         jdbc.sql("UPDATE bike"
>                 + " SET bike_state = 'HELD', version_no = version_no + 1"
>                 + " WHERE tenant_id = ? AND bike_id = ?")
>                 .params(c.tenantId(), c.bikeId()).update();
>         int version = jdbc.sql("SELECT version_no FROM bike"
>                 + " WHERE tenant_id = ? AND bike_id = ?")
>                 .params(c.tenantId(), c.bikeId()).query(Integer.class).single();
>         var result = new Approved(Ids.approval(), c.bikeId(), version, "HELD");
>         jdbc.sql("INSERT INTO approval VALUES (?, ?, ?, 'APPROVE', ?, ?, ?)")
>                 .params(c.tenantId(), result.approvalId(), c.riderId(),
>                         c.key(), c.bikeId(), version).update();
>         return result;
>     }
> }
> ```

### 무엇을 고를까요

| 보호 카드 | 트랜잭션 바깥의 재시도 |
|---|---|
| 무엇을 지키나 | 잠깐의 충돌 때문에 할 수 있는 일을 거절하지 않는 것 |
| 어디까지 지키나 | 이 메서드의 DB 작업. 안에서 부른 외부 시스템은 아니에요 |
| 언제 결정되나 | 새 시도의 커밋 |
| 지면 어떻게 하나 | 한도를 넘으면 "잠시 뒤 다시"라고 답하고 끝내요 |
| 남는 위험 | 몰릴 때 부하를 키움([[CC-6부_API와_한_번의_업무_효과#^cc-23\|23장]]), 두 번 나가는 외부 호출, 커밋 결과를 모름([[CC-6부_API와_한_번의_업무_효과#^cc-21\|21장]]) |

**상황별로 고르기**

| 손님에게 할 답 | 언제 |
|---|---|
| 201 승인 | 커밋을 확인했을 때, 또는 내 앞선 성공을 찾았을 때 |
| 409 `BIKE_UNAVAILABLE` | 새로 읽어 보니 남이 빌렸을 때 |
| 409 `BIKE_CHANGED` | 비어 있지만 처음 본 그 상태가 아닐 때. 화면을 새로 보게 해요 |
| 503 `TRY_AGAIN` | 잠깐의 문제가 한도를 넘겨 이어질 때. **같은 키로** 다시 보내면 돼요 |
| 503 `OUTCOME_UNKNOWN` | 커밋됐는지 모를 때([[CC-6부_API와_한_번의_업무_효과#^cc-21\|21장]]) |

### 스스로 확인하기

**직접 바꿔 볼 과제**: `catch (DataIntegrityViolationException e) { return 이전_승인(); }`이라는 코드가 있어요. 이 코드가 엉뚱한 "성공"을 돌려주는 경우를 둘 찾고 고쳐 보세요. [[CC_연습문제#^ex-19|연습문제 19]] · [[CC_연습문제_해설#^sol-19|해설 19]]

**면접 질문**: "교착이 나면 어떻게 처리하나요?" [[CC_면접_질문#^iv-19|면접 질문 19]]
- 꼬리 질문: `@Transactional`과 `@Retryable`을 같은 메서드에 붙여도 되나요?
- 꼬리 질문: 버전 충돌도 자동으로 다시 하면 되지 않나요?

**핵심 세 문장**
1. 다시 한다면 읽기부터, 새 트랜잭션에서, 한도를 두고 해요.
2. 예외의 이름보다 "졌나, 잠깐인가, 모르나, 고장인가"로 나눠요.
3. 거절, 다시 보내 주세요, 모르겠어요는 서로 다른 답이에요.

**다음 장으로 넘어갈 기준**: 실패 여덟 가지를 네 갈래에 놓을 수 있으면 돼요. 이제 서버 밖으로 나가요. 손님이 버튼을 두 번 누른 것과 같은 요청이 다시 온 것은 어떻게 다를까요?

### 출처

- 전체를 다시 하라는 권고, 유일 제약 실패를 다룰 때의 주의: [PostgreSQL 17 Serialization Failure Handling](https://www.postgresql.org/docs/17/mvcc-serialization-failure-handling.html) · 교착이면 전체 롤백: [MySQL 8.4 InnoDB Error Handling](https://dev.mysql.com/doc/refman/8.4/en/innodb-error-handling.html)
- `@Retryable`의 기본값, 재시도가 트랜잭션 바깥에 놓이는 순서: [Spring Framework, Resilience Features](https://docs.spring.io/spring-framework/reference/core/resilience.html)
- 직접 실행(실제 두 DB): `RetryPlace`, `ErrorNames`, 계약 시험 `ContractTest`(HTTP로 요청, 시험마다 5번)

---

이전: [[CC-4부_데이터베이스가_보장하는_범위|4부]] · [[CC_학습_로드맵|학습 로드맵]] · 다음: [[CC-6부_API와_한_번의_업무_효과|6부]]
