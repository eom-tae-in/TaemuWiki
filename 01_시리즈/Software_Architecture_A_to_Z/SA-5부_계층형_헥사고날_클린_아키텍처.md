---
tags: [java, spring, database]
---
# 5부. 계층형, 헥사고날, 클린 아키텍처 ^part-5

이전: [[SA-4부_전술적_DDD와_일관성_경계|4부]] · [[SA_학습_로드맵|학습 로드맵]] · 다음: [[SA-6부_모듈형_모놀리스와_Spring_Modulith|6부]]

> [!abstract] 5부에서 할 수 있게 되는 일
> 규칙의 자리를 정했으니 이제 코드를 놓아요. 계층형, 포트와 어댑터(헥사고날), 클린과 어니언, 기능별 배치를 **같은 반납 기능으로** 만들어 견줘요. 이름을 외우는 대신 세 가지를 재요. 규칙이 몇 곳에 있나, 무엇 없이도 돌려 볼 수 있나, 바꿀 때 몇 폴더를 여나.

![[sa-p5_지금_우리_시스템.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-16\|16장]] | 계층형 구조는 언제 충분할까? | 절차, 서비스, 도메인 모델을 규칙의 양으로 골라요 |
| [[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-17\|17장]] | 포트와 어댑터는 어떻게 찾을까? | 누가 말을 거는지로 포트를 찾고 바깥을 갈아 끼워요 |
| [[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-18\|18장]] | 클린과 어니언에서 안쪽과 바깥쪽은 무엇일까? | 부르는 차례와 아는 방향을 따로 그려요 |
| [[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-19\|19장]] | 계층별 패키지와 기능별 패키지 중 무엇을 선택할까? | 바꿀 때 여는 폴더 수로 배치를 골라요 |

> [!note] 이번 부의 실험
> [[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-17|17장]]은 Spring Boot 4.1.3의 진짜 웹 서버를 켜고 HTTP로 불러요. 저장은 H2 2.4.240 메모리 DB와 자바 지도(Map)를 써요. 의존 방향은 ArchUnit 1.4.2로 읽어요. `_실습`에서 `./run ch17.FourWays`처럼 다시 돌려요.

---

## 16장. 계층형 구조는 언제 충분할까? ^sa-16

**먼저 알면 좋은 것**: [[SA-4부_전술적_DDD와_일관성_경계#^sa-15|15장]]의 규칙의 자리 · 이전 [[SA-4부_전술적_DDD와_일관성_경계#^sa-15|15장]] · 다음 [[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-17|17장]]

### 먼저 답부터

**화면, 규칙, 저장으로만 나눠도 대부분은 충분해요. 규칙이 짧고 입구가 하나면 절차 하나로, 입구가 늘면 서비스에 모아서, 규칙과 상태가 많아지면 도메인 모델로 옮겨요. 조회에는 규칙이 없으니 조회문 하나가 이겨요.**

![[sa-16-1_세_가지_방법.svg]]

- 계층형이 나쁜 것이 아니라 **같은 규칙을 여러 절차에 복사하는 것**이 나빠요.
- 규칙이 한 곳에 있으면 서비스 계층이든 도메인 모델이든 **결과는 같아요**.
- 바꾸는 기능과 보여 주는 기능에 **같은 구조를 강요하지** 않아요.

### 먼저 예상해 보세요

> 요금은 30분까지 무료, 그 뒤 10분마다 100원이에요. 반납, 예상 요금 보기, 관리자 강제 반납이 저마다 절차 하나씩이에요. "정기권은 60분까지 무료"가 새로 생겨 반납과 강제 반납을 고쳤어요. 정기권으로 45분을 탄 이용자는 무엇을 볼까요?

**업무에 물어볼 것**: 예상 요금과 진짜 요금이 다르면 어느 쪽으로 받나요? "예상일 뿐"이라고 적어 두면 되나요, 약속이 되나요?

**이번 장에서 바뀌는 것**: 규칙을 적는 방법이에요. 결과의 규칙은 같아요.

### 가장 짧은 방법은 절차 하나예요

**계층형 구조**(layered architecture)는 위에서 아래로 부르는 층을 나눠요. 화면(HTTP를 받는 곳), 업무(규칙), 저장(SQL)이에요. 위층은 아래층을 알고, 아래층은 위층을 몰라요.

```mermaid
flowchart LR
    C["화면 층<br>컨트롤러"] --> S["업무 층<br>규칙"] --> D["저장 층<br>SQL"]
```

화살표는 **부르는 방향이자 아는 방향**이에요. 이 구조에서는 둘이 같아요. 업무 층이 저장 층의 이름을 안다는 뜻이기도 해요.

나눠서 얻는 것은 셋이에요. 한 번에 한 층만 생각해도 되고, 화면이나 저장을 바꿀 수 있고, 층 사이에서 시험할 수 있어요. 업무 층을 채우는 방법은 여럿이에요. 가장 짧은 것부터 봐요.

**요청 하나에 절차 하나** (`ch16/script/Scripts.java`)

```java src=Scripts#script
/** 이용자의 반납. */
public static int close(Connection db, String rental, int minutes) {
    String pass = one(db, "SELECT pass FROM ride WHERE id = ?", rental);
    int free = pass.equals("YEAR") ? 60 : 30;           // 정기권은 60분 무료
    int over = Math.max(0, minutes - free);
    int fee = (over + 9) / 10 * 100;                    // 10분마다 100원, 올림
    write(db, "UPDATE ride SET fee = ? WHERE id = ?", fee, rental);
    return fee;
}
```

이것이 **트랜잭션 스크립트**(transaction script)예요. 요청 하나를 절차 하나가 맡아요. 위에서 아래로 읽으면 끝나서 처음 보는 사람도 금방 알아요.

### 입구가 늘면 규칙을 모을 곳이 필요해요

예상 질문을 세 방법으로 돌렸어요.

```text out=java/ThreeStyles
예상 → 진짜 요금          보통 45분           정기권 45분
트랜잭션 스크립트         200 → 200           200 → 0 다름
서비스 계층               200 → 200           0 → 0
도메인 모델               200 → 200           0 → 0
```

![[sa-16-2_한_곳을_빠뜨렸어요.svg]]

스크립트는 예상 요금 절차를 빠뜨려서 "200원이에요"라고 보여 주고 0원을 받았어요. 반대로 빠뜨렸다면 "0원"이라고 하고 200원을 받았을 거예요.

**할 수 있는 일을 모은 서비스** (`ch16/layered/RideService.java`)

```java src=layered/RideService#service
public int preview(String id, int minutes) {
    return fee(rides.find(id), minutes);
}

public int close(String id, int minutes) {
    Ride ride = rides.find(id);
    ride.fee = fee(ride, minutes);
    rides.save(ride);
    return ride.fee;
}

private int fee(Ride ride, int minutes) {
    int free = ride.pass.equals("YEAR") ? 60 : 30;
    return (Math.max(0, minutes - free) + 9) / 10 * 100;
}
```

**서비스 계층**(service layer)은 이 프로그램이 **할 수 있는 일의 목록**이에요. 화면, 야간 작업, 관리자가 모두 이 문으로 들어와요. 규칙 `fee`가 한 메서드라 한 번 고치면 셋이 함께 바뀌어요.

**규칙을 스스로 아는 대여** (`ch16/domain/Ride.java`)

```java src=domain/Ride#model
public final class Ride {
    public enum Pass {
        NONE(30), YEAR(60);
        final int freeMinutes;
        Pass(int freeMinutes) { this.freeMinutes = freeMinutes; }
    }

    private final Pass pass;
    private Integer fee;                                       // 끝나야 생겨요

    public Ride(Pass pass) { this.pass = pass; }

    public int feeFor(int minutes) {
        int over = Math.max(0, minutes - pass.freeMinutes);
        return (over + 9) / 10 * 100;
    }

    public void close(int minutes) {
        if (fee != null) throw new IllegalStateException("이미 정한 요금");
        fee = feeFor(minutes);
    }
```

**도메인 모델**(domain model)은 데이터와 동작을 함께 가진 객체예요. 요금이 이미 정해졌는지도 대여가 지켜요. 이 예에서는 서비스 계층과 결과가 같아요. 도메인 모델이 이기는 것은 **지킬 상태가 늘어날 때**예요. 요금이 정해진 뒤 정정, 환불, 보류가 생기면 서비스의 `if`는 빠르게 엉켜요.

**정확히 말하면** 셋은 서로 다른 것을 말해요. 트랜잭션 스크립트와 도메인 모델은 **업무 규칙을 적는 방법**이고, 서비스 계층은 **프로그램의 경계**를 정하는 방법이에요. 그래서 서비스 계층 안에 절차를 넣을 수도, 도메인 모델을 부를 수도 있어요. 보통은 "얇은 서비스 계층 + 도메인 모델"로 함께 써요.

### 일부러 깨 봐요: 조회 화면도 도메인 객체로 만들었어요

"모든 것은 도메인을 거친다"는 규칙을 세우고 이용 내역 화면을 만들었어요. 대여를 꺼내고, 대여마다 대여소를 꺼내서, 화면의 세 칸을 채웠어요.

```text out=java/JustList
이용 내역 50줄              물어본 횟수     가져온 칸           첫 줄
도메인 객체를 꺼내 조립     51번            400칸               1번 100원 대여소 2
화면에 필요한 것만 조회     1번             150칸               1번 100원 대여소 2
```

![[sa-16-3_목록_화면.svg]]

**원인**: 이 화면에는 지킬 규칙이 없어요. 그런데 규칙을 지키려고 만든 객체를 통째로 꺼내느라 쓰지 않는 칸까지 읽었고, 대여마다 대여소를 다시 물었어요. 목록 하나에 줄 수만큼 더 묻는 이 모양을 **N+1 문제**라고 불러요.

**고친 뒤**: 화면에 필요한 세 칸만 조회문 하나로 가져왔어요.

**화면이 필요한 것만** (`ch16/JustList.java`)

```java src=JustList#query
String listSql = """
        SELECT r.id, r.fee, s.name
          FROM ride r JOIN station s ON s.id = r.station
         WHERE r.rider = 'U1' ORDER BY r.id LIMIT 50""";
```

**그래도 남는 위험**: 조회문에 규칙이 숨어들 수 있어요. `WHERE fee > 0`을 "유료 이용"이라고 부르기 시작하면 그것이 규칙이에요. 같은 조건이 두 조회문에 나오면 이름을 붙여 한 곳에 둬요. 조회를 따로 떼는 이야기는 [[SA-10부_조회_모델_CQRS_이벤트_소싱#^sa-36|36장]]에서 이어져요.

### 무엇을 고를까요

| 기능의 모양 | 고를 것 | 까닭 |
|---|---|---|
| 규칙 두세 줄, 입구 하나 | 트랜잭션 스크립트 | 가장 읽기 쉽고 파일이 적어요 |
| 같은 규칙을 입구 둘 이상이 씀 | 서비스 계층에 모으기 | 빠뜨릴 곳이 없어요 |
| 상태마다 되는 일이 다르고 규칙이 자주 늘어남 | 도메인 모델 | 상태와 규칙을 함께 지켜요 |
| 보여 주기만 함 | 조회문 하나와 화면용 모양 | 지킬 규칙이 없어요 |

한 프로그램에 셋을 섞어 써도 돼요. **기능마다** 고르는 거예요. 사내 공지 게시판에 도메인 모델을 만들면 손해이고, 요금 정산을 스크립트로 두면 언젠가 두 금액이 달라져요.

> [!example] 실무에서 만나면
> 스크립트에서 옮길 때를 알려 주는 신호는 **같은 숫자나 같은 `if`가 두 절차에 나타나는 순간**이에요. 그때 메서드로 뽑으면 서비스 계층이 되고, 그 메서드가 늘 같은 상태를 함께 받기 시작하면 객체로 옮길 때예요. 처음부터 크게 만들 필요가 없어요.

### 한 장으로 정리하면

| 질문 | 트랜잭션 스크립트 | 서비스 계층 | 도메인 모델 |
|---|---|---|---|
| **나온 배경** | 화면 코드에 SQL이 섞여서 | 입구가 여럿이라 규칙이 복사돼서 | 규칙과 상태가 얽혀 절차가 길어져서 |
| **푸는 문제** | 요청 하나를 처음부터 끝까지 해내기 | 할 수 있는 일을 한 문에 모으기 | 상태와 규칙을 함께 지키기 |
| **움직이는 방법** | 읽고, 계산하고, 저장하는 절차 하나 | 공개 메서드마다 한 가지 일 | 객체가 자기 상태를 스스로 바꿔요 |
| **장점** | 짧고 바로 읽혀요 | 규칙을 한 번만 고쳐요 | 규칙이 늘어도 흩어지지 않아요 |
| **단점과 한계** | 입구가 늘면 복사돼요 | 서비스가 끝없이 커질 수 있어요 | 저장 모양과 옮겨 담는 코드가 들어요 |
| **맞는 때** | 단순한 업무, 한 번 쓰는 작업 | 대부분의 보통 기능 | 핵심 업무, 상태가 많은 기능 |
| **맞지 않는 때** | 규칙을 나눠 쓸 때 | 보여 주기만 하는 화면 | 등록과 조회뿐인 기능 |
| **대안과 맞바꿈** | 메서드로 뽑아 서비스로 | 규칙을 객체로 옮기기 | 서비스 계층에 머물기. 파일이 적어요 |

### 스스로 확인하기

**핵심 세 문장**

1. 층을 나누는 것과 규칙을 어디에 적을지는 다른 결정이에요.
2. 규칙이 한 곳에 있으면 서비스 계층으로도 충분히 버텨요.
3. 보여 주기만 하는 기능에는 조회문 하나가 더 정직해요.

**직접 풀어 보기**: "대여소 밖에 세우면 1,000원을 더 받는다"를 더하려면 세 방법에서 저마다 몇 곳을 고쳐야 할까요? 다른 업무로 연습하려면 [[SA_연습문제#^ex-16|연습문제 16]], 답은 [[SA_연습문제_해설#^sol-16|해설 16]].

**면접 질문**: "계층형 아키텍처는 언제 한계를 보입니까?" 꼬리 질문까지 [[SA_면접_질문#^iv-16|면접 질문 16]]에 있어요.

**이 장의 실습**: [[SA_실습_과제와_기록#^a05|A05]]의 흩어진 200을 세 방법으로 다시 만들어 보세요.

**다음 장으로**: 여기까지는 업무 층이 저장 층의 이름을 알아도 괜찮았어요. 그런데 DB를 켜지 않고 시험하고 싶고, HTTP 말고 야간 작업에서도 부르고 싶다면 어떻게 할까요?

### 출처

- Martin Fowler, 《Patterns of Enterprise Application Architecture》 요약: [Transaction Script](https://martinfowler.com/eaaCatalog/transactionScript.html), [Service Layer](https://martinfowler.com/eaaCatalog/serviceLayer.html), [Domain Model](https://martinfowler.com/eaaCatalog/domainModel.html)
- [Martin Fowler, Presentation Domain Data Layering](https://martinfowler.com/bliki/PresentationDomainDataLayering.html): 층을 나누는 까닭 셋, 층이 커지면 업무별 모듈로 먼저 나누라는 설명
- 실행한 것: `ch16.ThreeStyles`, `ch16.JustList`(H2). **증거의 수준**: 요금과 조회 횟수는 로컬 실험, 요금 규칙은 교육용 가정, 예상 요금이 약속인지는 업무가 정할 것. 확인한 날 2026-12-25

---

## 17장. 포트와 어댑터는 어떻게 찾을까? ^sa-17

**먼저 알면 좋은 것**: [[SA-2부_책임과_의존성을_코드에서_읽는_법#^sa-06|06장]]의 의존 역전 · 이전 [[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-16|16장]] · 다음 [[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-18|18장]]

### 먼저 답부터

**"누가 우리에게 말을 거나요?"와 "우리가 누구에게 말을 거나요?"를 적으면 그 대화 하나하나가 포트예요. 포트는 우리 업무의 말로 적고, HTTP나 SQL로 바꾸는 일은 어댑터가 맡아요. 바꿔 낄 까닭이 없으면 포트도 필요 없어요.**

![[sa-17-1_포트와_어댑터.svg]]

- **들어오는 포트**는 우리가 해 주는 일, **나가는 포트**는 우리가 부탁하는 일이에요.
- 어댑터는 양쪽 말을 **번역만** 해요. 업무의 판단은 가운데에 있어요.
- 같은 약속을 지키는지 **두 구현에 똑같은 시험**을 돌려야 바꿔 끼울 수 있어요.

### 먼저 예상해 보세요

> 반납 규칙을 시험하려고 매번 웹 서버와 DB를 켜요. 한 번에 몇 초씩 걸려요. 게다가 야간 작업이 같은 규칙을 쓰고 싶은데 HTTP로 자기 자신을 불러야 해요. 규칙은 `if` 몇 줄인데 왜 서버가 필요할까요?

**업무에 물어볼 것**: 반납은 누가 시킬 수 있나요? 이용자 앱, 관리자, 장치 신호, 야간 작업? 부르는 사람이 늘어날수록 들어오는 포트의 값이 커져요.

**이번 장에서 바뀌는 것**: 코드의 구조와 시험하는 방법이에요. 이용자가 보는 결과는 그대로예요.

### 포트는 대화 하나, 어댑터는 번역가예요

여행용 콘센트 어댑터를 떠올려 보세요. 드라이어는 그대로이고 나라마다 꽂는 부분만 바꿔요. 다른 점은, 콘센트의 모양은 나라가 정하지만 포트의 모양은 **우리 업무가** 정해요.

| | 들어오는 쪽 (주도) | 나가는 쪽 (피주도) |
|---|---|---|
| 누가 먼저 말하나 | 바깥이 우리를 불러요 | 우리가 바깥을 불러요 |
| 포트 | `ReturnRental` | `Rentals` |
| 어댑터 | HTTP 컨트롤러, 시험, 야간 작업 | JDBC 저장소, 메모리 저장소 |
| 약속을 구현하는 쪽 | 가운데(`CloseRental`) | 바깥(`JdbcRentals`) |

**들어오는 포트** (`ch17/app/ReturnRental.java`)

```java src=app/ReturnRental#port
/** 들어오는 포트: 밖에서 우리에게 부탁하는 말. */
public interface ReturnRental {
    enum Outcome { CLOSED, SAME, NOT_FOUND, CONFLICT }
    Outcome close(String tenant, String rentalId, Instant at);
}
```

**나가는 포트** (`ch17/app/Rentals.java`)

```java src=app/Rentals#port
/** 나가는 포트: 우리가 저장소에 부탁하는 말. SQL도 HTTP도 없어요. */
public interface Rentals {
    record Rental(String tenant, String id, Instant closedAt) { }

    Optional<Rental> find(String tenant, String id);

    /** 아직 안 닫혔을 때만 닫고 true. 동시에 와도 true는 한 번이에요. */
    boolean closeIfOpen(String tenant, String id, Instant at);
}
```

포트의 말에 `ResponseEntity`, `SQLException`, `at_ms`가 없어요. **우리 업무 담당자가 읽어도 되는 말**이면 잘 적은 거예요.

**정확히 말하면** 이 구조를 만든 앨리스터 코오번은 목적을 이렇게 적었어요. 사용자, 프로그램, 자동 시험, 배치 스크립트가 **똑같이** 프로그램을 몰 수 있고, 실제 장치와 DB에서 떨어져 개발하고 시험할 수 있게 하는 것이에요. **육각형 아키텍처**(hexagonal architecture)라는 이름의 여섯은 뜻이 없어요. 포트를 그릴 자리가 넉넉한 모양일 뿐이에요.

### 가운데는 한 벌, 조합은 넷이에요

**차례만 아는 가운데** (`ch17/app/CloseRental.java`)

```java src=app/CloseRental#usecase
public final class CloseRental implements ReturnRental {
    private final Rentals rentals;

    public CloseRental(Rentals rentals) { this.rentals = rentals; }

    @Override
    public Outcome close(String tenant, String rentalId, Instant at) {
        if (rentals.closeIfOpen(tenant, rentalId, at)) return Outcome.CLOSED;
        var old = rentals.find(tenant, rentalId);
        if (old.isEmpty()) return Outcome.NOT_FOUND;
        boolean same = old.get().closedAt().equals(at);
        return same ? Outcome.SAME : Outcome.CONFLICT;
    }
}
```

**HTTP로 번역하는 어댑터** (`ch17/in/ReturnController.java`)

```java src=in/ReturnController#web
@RestController
public class ReturnController {
    public record Body(Instant returnedAt) { }

    private final ReturnRental returns;
    public ReturnController(ReturnRental returns) { this.returns = returns; }

    @PutMapping("/tenants/{tenant}/rentals/{id}/return")
    ResponseEntity<?> close(@PathVariable String tenant,
                            @PathVariable String id, @RequestBody Body body) {
        return switch (returns.close(tenant, id, body.returnedAt())) {
            case CLOSED, SAME -> ResponseEntity.ok().build();
            case NOT_FOUND -> problem(404, "없는 대여예요");
            case CONFLICT -> problem(409, "다른 시각에 이미 반납했어요");
        };
    }
```

부르는 쪽 둘과 저장하는 쪽 둘을 모두 이어 봤어요. HTTP는 진짜 웹 서버를 켜고 진짜로 불렀어요.

```text out=java/FourWays
부르는 쪽 / 저장하는 쪽 처음          같은 시각     다른 시각         없는 대여
시험 / 메모리           CLOSED        SAME          CONFLICT          NOT_FOUND
시험 / JDBC(H2)         CLOSED        SAME          CONFLICT          NOT_FOUND
HTTP / 메모리           200           200           409               404
HTTP / JDBC(H2)         200           200           409               404
```

![[sa-17-2_네_가지_조합.svg]]

업무의 `CLOSED`와 `SAME`이 HTTP에서는 둘 다 200이에요. 다시 보낸 사람에게도 "됐어요"라고 답하기로 한 거예요. 이 결정은 컨트롤러에만 있어요.

```mermaid
flowchart LR
    W["조립하는 곳"] -->|"만들어 넣음"| A["ReturnController"]
    W --> C["CloseRental"]
    W --> S["JdbcRentals"]
```

누가 무엇을 쓸지 고르는 일은 **조립하는 곳**이 해요. 화살표는 "만들어서 넣어 준다"예요. 스프링에서는 이 두 줄이에요.

```java src=FourWays#wiring
@Bean
ReturnRental returnRental() { return new CloseRental(chosen); }
```

> [!note]- 더 깊이: 포트는 몇 개나 만들어야 하나요?
> 코오번은 둘, 셋, 넷 정도의 적은 수를 좋아한다고 적었어요. 유스케이스마다 하나씩은 너무 많고, 딱 둘은 너무 적다고요. 이 책은 "말을 거는 까닭이 같은 것"을 한 포트로 묶어요. 예를 들어 저장과 알림은 까닭이 달라서 둘이에요. 나가는 포트를 메서드 하나짜리로 잘게 쪼개면 조립하는 곳이 길어지고, 하나로 뭉치면 시험용 구현이 쓰지 않는 것까지 흉내 내야 해요.

### 일부러 깨 봐요: 메모리 저장소로만 시험했어요

메모리 저장소로 시험이 모두 통과해서 안심하고 배포했어요. 그런데 두 구현이 정말 같은지 똑같은 질문을 던져 봤어요.

```text out=java/SamePromise
약속                          메모리            JDBC(H2)
없는 대여는 비어 있음         지킴              지킴
스무 명이 동시에 닫기         1명 성공          1명 성공
다른 지역은 그대로            지킴              지킴
닫은 시각을 그대로 돌려줌     지킴              지킴

[약속 밖의 차이]
마이크로초까지 넣으면         59.999999Z        59.999Z
닫은 뒤 트랜잭션을 되돌리면   닫힌 채 남음      되돌아감
```

![[sa-17-3_약속과_약속_밖.svg]]

**원인**: 약속에 적은 네 가지는 둘 다 지켜요. 하지만 적지 않은 것에서 갈려요. JDBC 표는 밀리초까지만 담아서 마이크로초가 잘리고, 메모리 저장소는 트랜잭션을 되돌려도 **닫힌 채로** 남아요. 메모리로만 시험하면 "보낼 일 저장에 실패하면 반납도 되돌아간다"는 규칙은 시험한 적이 없는 거예요.

**고친 뒤**: 셋을 정해요. ① 시각은 밀리초까지라고 **포트의 약속에 적고** 문에서 거절해요([[SA-4부_전술적_DDD와_일관성_경계#^sa-12|12장]]). ② 되돌리기는 진짜 DB로 시험해요. ③ 같은 약속 시험을 두 구현에 언제나 함께 돌려요.

**진짜 저장소의 한 저장문** (`ch17/out/JdbcRentals.java`)

```java src=ch17/JdbcRentals#jdbc
@Override
public boolean closeIfOpen(String tenant, String id, Instant at) {
    return db.sql("""
            UPDATE rental SET at_ms = ?
             WHERE tenant = ? AND id = ? AND at_ms IS NULL""")
            .params(at.toEpochMilli(), tenant, id)
            .update() == 1;
}
```

**그래도 남는 위험**: H2와 PostgreSQL도 서로 달라요. 여러 연결이 다툴 때의 기다림과 오류는 PostgreSQL로 다시 봐요([[SA-7부_영속성과_트랜잭션의_경계#^sa-27|27장]]).

### 무엇을 고를까요

| 이런 때 | 고를 것 | 까닭 |
|---|---|---|
| 부르는 쪽이나 저장하는 쪽이 둘 이상 | 포트를 둬요 | 진짜로 갈아 끼우고 있어요 |
| 외부가 느리거나 돈이 들어 시험이 어려움 | 나가는 포트만 | 장치, 결제, 알림이 그래요 |
| 기술이 곧 업무(파일 변환기, SQL 도구) | 포트 없이 바로 | 숨길 업무가 없어요 |
| 화면 하나, 표 하나인 등록 | 계층형으로 충분 | 포트가 옮겨 적는 파일만 늘려요 |

"나중에 DB를 바꿀지도 몰라서"는 약한 까닭이에요. DB는 잘 안 바뀌고, 바뀌면 포트 뒤의 약속도 대개 달라져요. 더 센 까닭은 **오늘 DB 없이 시험하고 싶다**예요.

> [!example] 실무에서 만나면
> 모든 저장소에 인터페이스와 `Impl`을 짝지어 둔 프로젝트가 많아요. 구현이 하나뿐이고 시험도 진짜 DB로만 한다면 그 인터페이스는 포트가 아니라 습관이에요. 반대로 외부 결제사를 부르는 곳에 포트가 없다면 거기가 먼저예요.

### 한 장으로 정리하면

| 질문 | 포트와 어댑터 (헥사고날) |
|---|---|
| **나온 배경** | 업무 규칙이 화면과 DB 코드에 새어 들어 자동으로 시험할 수 없어서 |
| **푸는 문제** | 서버와 DB 없이 규칙을 돌려 보기, 새 입구 붙이기 |
| **움직이는 방법** | 대화마다 업무의 말로 약속을 적고, 바깥이 번역해서 맞춰요 |
| **장점** | 시험이 빠르고, 입구와 저장을 따로 바꿔요 |
| **단점과 한계** | 파일과 옮겨 담기가 늘고, 가짜와 진짜가 다를 수 있어요 |
| **맞는 때** | 입구나 바깥 시스템이 여럿, 규칙이 중요할 때 |
| **맞지 않는 때** | 규칙 없는 등록과 조회 |
| **대안과 맞바꿈** | 계층형 + 진짜 DB 시험. 단순하지만 느리고 입구가 묶여요 |

### 스스로 확인하기

**핵심 세 문장**

1. 포트는 우리 업무의 말로 적은 대화이고, 어댑터는 그 말을 바꿔 주는 번역가예요.
2. 들어오는 포트는 우리가 구현하고, 나가는 포트는 바깥이 구현해요.
3. 같은 시험을 두 구현에 돌리고, 약속 밖의 차이는 따로 적어요.

**직접 풀어 보기**: 잠금장치가 반납 신호를 보내오고, 우리는 잠금장치에게 "잠겨 있나요?"도 물어봐요. 포트는 몇 개이고 어느 쪽일까요? 다른 업무로 연습하려면 [[SA_연습문제#^ex-17|연습문제 17]], 답은 [[SA_연습문제_해설#^sol-17|해설 17]].

**면접 질문**: "헥사고날 아키텍처를 왜 쓰셨습니까?" 꼬리 질문까지 [[SA_면접_질문#^iv-17|면접 질문 17]]에 있어요.

**이 장의 실습**: [[SA_실습_과제와_기록#^d02|D02]]에서 메모리 구현과 JDBC 구현에 같은 약속 시험을 돌려요.

**다음 장으로**: 가운데와 바깥으로 나눴어요. 그런데 클린 아키텍처는 고리가 넷이라고 해요. 넷은 무엇이고, 꼭 넷이어야 할까요?

### 출처

- [Alistair Cockburn, Hexagonal Architecture](https://alistair.cockburn.us/hexagonal-architecture): 목적, 포트와 어댑터, 주도와 피주도, 포트의 수, 육각형의 뜻
- [Spring Boot 4.1 문서, Servlet Web Applications](https://docs.spring.io/spring-boot/reference/web/servlet.html): 내장 웹 서버와 `@RestController`
- 실행한 것: `ch17.FourWays`(Spring Boot 4.1.3, 진짜 HTTP 여덟 번), `ch17.SamePromise`. **증거의 수준**: 응답과 약속 결과는 로컬 실험, 409와 200의 짝은 이 책의 계약, 누가 반납을 시킬 수 있는지는 업무가 정할 것. 확인한 날 2026-12-25

---

## 18장. 클린과 어니언 구조에서 안쪽과 바깥쪽은 무엇일까? ^sa-18

**먼저 알면 좋은 것**: [[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-17|17장]]의 포트와 [[SA-2부_책임과_의존성을_코드에서_읽는_법#^sa-06|06장]]의 두 가지 화살표 · 이전 [[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-17|17장]] · 다음 [[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-19|19장]]

### 먼저 답부터

**안쪽은 업무가 바뀌어야 바뀌는 것, 바깥쪽은 기술이 바뀌면 바뀌는 것이에요. 규칙은 하나뿐이에요. 소스에서 이름을 아는 방향은 안쪽으로만 가요. 실행할 때 부르는 방향은 밖으로 나가도 괜찮아요.**

![[sa-18-1_고리와_의존.svg]]

- 고리의 **수**는 중요하지 않아요. 안쪽이 바깥을 **모르는 것**이 중요해요.
- 안쪽이 바깥을 부를 때는 **안쪽이 가진 약속**을 바깥이 구현해요.
- 바깥과 안을 모두 아는 곳은 조립하는 **한 곳**뿐이에요.

### 먼저 예상해 보세요

> 유스케이스가 `ResponseEntity.status(409)`를 돌려줘요. 웹에서는 편해요. 석 달 뒤 야간 작업에서 같은 유스케이스를 부르려고 해요. 야간 작업은 웹 서버가 아니에요. 무엇이 필요하고, 받은 409로 무엇을 할까요?

**업무에 물어볼 것**: 반납이 이미 됐을 때 야간 작업은 어떻게 해야 하나요? "건너뛰기"와 "사람에게 알리기" 가운데 무엇인가요? HTTP 숫자는 이 질문에 답해 주지 않아요.

**이번 장에서 바뀌는 것**: 코드의 의존 방향이에요. 결과와 저장은 그대로예요.

### 네 고리는 바뀌는 까닭으로 나뉘어요

| 고리 | 들어 있는 것 | 바뀌는 까닭 |
|---|---|---|
| **업무 규칙** (entities) | 이미 반납한 대여는 다른 시각으로 못 닫는다 | 회사의 규칙이 바뀔 때 |
| **유스케이스** (use cases) | 꺼내고, 판단시키고, 저장한다 | 이 프로그램이 할 일이 바뀔 때 |
| **인터페이스 어댑터** | 409로 바꾸기, SQL로 바꾸기 | 화면과 저장의 모양이 바뀔 때 |
| **프레임워크와 드라이버** | 스프링, H2, 웹 서버 | 기술을 올리거나 바꿀 때 |

**정확히 말하면** 로버트 마틴의 **의존 규칙**은 "소스 코드의 의존은 안쪽으로만 향한다"예요. 안쪽 고리는 바깥 고리의 어떤 이름도 말하면 안 돼요. 함수, 클래스, 데이터 형식 모두요. 고리가 넷이어야 하느냐는 물음에는 "그림일 뿐"이라며 더 많아도 된다고 답했어요.

제프리 팔레르모의 **어니언 아키텍처**도 같은 뜻이에요. 독립된 객체 모델을 가운데 두고, 안쪽이 인터페이스를 정하고 바깥이 구현하며, 의존은 가운데로 향해요. 셋을 견주면 이래요.

| 이름 | 강조하는 것 | 안쪽을 더 나누나 |
|---|---|---|
| 포트와 어댑터 (2005) | 바깥과의 **대화**와 갈아 끼우기 | 안 나눠요. 안과 밖 둘 |
| 어니언 (2008) | 가운데의 **도메인 모델** | 도메인 모델, 도메인 서비스, 애플리케이션 서비스 |
| 클린 (2012) | 의존의 **방향** 하나 | 업무 규칙과 유스케이스 |

세 가지 가운데 하나를 고르는 일은 큰 결정이 아니에요. 셋 다 "규칙이 기술을 모르게"예요.

### 부르는 차례와 아는 방향은 달라요

한 번의 반납이 지나간 차례를 적어 봤어요.

```text out=java/CallOrder
1. web이 usecase를 부름
2. usecase가 db를 부름(꺼내기)
3. usecase가 domain에 판단시킨 뒤 db를 부름(저장)
4. web이 응답 200을 만듦
야간 작업이 받은 답: CONFLICT (HTTP 없이)
```

![[sa-18-2_부른_차례와_아는_방향.svg]]

유스케이스가 DB를 **불러요**. 그런데 소스에서는 DB 쪽이 유스케이스를 **알아요**. `TableStore`가 `CloseRental.Store`를 구현하니까요.

**약속을 가진 유스케이스** (`ch18/good/usecase/CloseRental.java`)

```java src=good/CloseRental#usecase
public final class CloseRental {
    /** 안쪽이 정한 약속. 바깥의 db가 구현해요. */
    public interface Store { Rental load(String id); void save(Rental r); }

    /** 결과도 우리 말로. HTTP의 숫자가 아니에요. */
    public enum Result { CLOSED, CONFLICT }

    private final Store store;
    public CloseRental(Store store) { this.store = store; }

    public Result close(String id, Instant at) {
        try { store.save(store.load(id).close(at)); return Result.CLOSED; }
        catch (IllegalStateException e) { return Result.CONFLICT; }
    }
}
```

```mermaid
flowchart LR
    W["web"] --> U["usecase"]
    D["db"] -->|"Store를 구현"| U
    U --> E["domain"]
```

이 그림의 화살표는 **소스 의존**이에요. 그래서 db의 화살표가 usecase로 향해요. 실행할 때의 호출 그림을 그리면 usecase에서 db로 가요. **한 그림에 둘을 섞지 마세요.**

바깥과 안을 모두 아는 곳은 여기 하나예요. **구성 루트**(composition root)라고 불러요.

```java src=CallOrder#root
// 구성 루트: 바깥과 안을 모두 아는 단 한 곳
CloseRental.Store table = new TableStore(db);
var useCase = new CloseRental(watched(table, seen));
var endpoint = new ReturnEndpoint(useCase);
```

스프링에서는 `@Configuration` 클래스와 컴포넌트 스캔이 이 일을 해요.

### 일부러 깨 봐요: 유스케이스가 HTTP를 알게 했어요

예상 질문의 코드예요.

**HTTP와 표를 아는 유스케이스** (`ch18/bad/usecase/CloseRentalForWeb.java`)

```java src=CloseRentalForWeb#leak
/** 유스케이스가 HTTP 응답을 만들고, 표를 다루는 클래스를 바로 알아요. */
public final class CloseRentalForWeb {
    private final TableStoreDirect store;
    public CloseRentalForWeb(TableStoreDirect store) { this.store = store; }

    public ResponseEntity<String> close(String id, Instant at) {
        var rental = store.load(id);
        if (rental.closedAt() != null && !rental.closedAt().equals(at))
            return ResponseEntity.status(409).body("이미 반납함");
        store.save(id, at);
        return ResponseEntity.ok("반납됨");
    }
}
```

웹 라이브러리가 없는 야간 작업 프로그램에서 두 판을 컴파일했어요.

```text out=scripts/18-batch
안쪽으로만 아는 판: 됨. 필요한 라이브러리 0개
HTTP를 아는 판: 안 됨. 모르는 이름 7개
    5번: cannot find symbol
    1번: package org.springframework.http does not exist
    1번: package org.springframework.jdbc.core does not exist
```

고리 규칙을 자동으로 검사하면 이렇게 나와요.

```text out=java/Rings
[안쪽으로만 아는 판]
  소스에서 아는 방향: db → domain, db → usecase, usecase → domain, web → usecase
  고리 규칙: 지킴
  유스케이스가 아는 바깥 라이브러리: []
[HTTP를 아는 판]
  소스에서 아는 방향: db → domain, usecase → db, usecase → domain
  고리 규칙: 어김 4건
    Constructor CloseRentalForWeb.init(TableStoreDirect) has parameter of...
    Field CloseRentalForWeb.store has type TableStoreDirect
    Method CloseRentalForWeb.close(java.lang.String, java.time.Instant) c...
  유스케이스가 아는 바깥 라이브러리: [org.springframework.http]
```

![[sa-18-3_안쪽이_HTTP를_알면.svg]]

**원인**: 유스케이스가 두 바깥을 알았어요. 저장 클래스 `TableStoreDirect`와 웹의 `ResponseEntity`예요.

**고친 뒤**: 결과를 `CLOSED`, `CONFLICT`라는 우리 말로 돌려줘요. 웹은 409로, 야간 작업은 "건너뛰고 적어 두기"로 저마다 번역해요.

**그래도 남는 위험**: 검사 결과를 자세히 보세요. 고리 규칙이 잡은 넷은 모두 `db`를 안 것이고, **`ResponseEntity`는 못 잡았어요.** 이 규칙은 우리가 이름 붙인 폴더끼리만 보기 때문이에요. 그래서 "유스케이스와 도메인은 `org.springframework`를 모른다" 같은 규칙을 따로 더해야 해요([[SA_실습_과제와_기록#^g03|G03]]). 통과했다는 말은 "우리가 적은 규칙은 지켰다"일 뿐이에요.

> [!note]- 더 깊이: 유스케이스에 `@Transactional`이나 `@Service`를 붙이면 어긴 건가요?
> 엄격하게 보면 스프링의 이름을 안 거예요. 그런데 표시는 실행 흐름을 바꾸지 않고, 스프링 없이도 `new`로 만들어 시험할 수 있어요. 그래서 많은 팀이 이 둘은 허용해요. 이 책의 기준 코드는 표시 없이 조립하는 곳에서 트랜잭션을 감싸요([[SA-7부_영속성과_트랜잭션의_경계#^sa-26|26장]]). 어느 쪽이든 **팀이 정해서 자동 검사에 적어 두는 것**이 중요해요. 정하지 않으면 다음에는 `ResponseEntity`가 들어와요.

### 무엇을 고를까요

| 상황 | 고를 것 | 까닭 |
|---|---|---|
| 규칙이 많고 오래 살 핵심 업무 | 안쪽을 도메인과 유스케이스로 나누기 | 기술보다 규칙이 오래 살아요 |
| 입구가 여럿(웹, 배치, 메시지) | 유스케이스의 결과를 우리 말로 | 번역을 입구마다 해요 |
| 규칙이 얇은 중계 서비스 | 고리 둘(안, 밖)이나 계층형 | 네 고리에 넣을 것이 없어요 |
| 석 달 쓰고 버릴 시제품 | 고리 없이 | 배우는 것이 먼저예요 |

> [!example] 실무에서 만나면
> "클린 아키텍처인가요?"라고 묻는 대신 두 가지를 확인해 보세요. **업무 규칙 파일의 `import`에 기술 이름이 있나요? 서버를 켜지 않고 그 파일을 시험할 수 있나요?** 첫째가 "없어요", 둘째가 "네"면 폴더 이름이 무엇이든 목적을 이룬 거예요.

### 한 장으로 정리하면

| 질문 | 클린, 어니언 |
|---|---|
| **나온 배경** | 프레임워크와 DB가 업무 규칙을 끌고 다녀서 |
| **푸는 문제** | 기술이 바뀔 때 규칙까지 다시 쓰는 일 |
| **움직이는 방법** | 소스 의존을 안쪽으로만 두고, 밖으로 나가는 호출은 안쪽의 약속으로 뒤집어요 |
| **장점** | 규칙만 따로 컴파일하고 시험하고 옮겨 써요 |
| **단점과 한계** | 층마다 모양을 옮겨 담는 코드가 늘고, 작은 기능에는 무거워요 |
| **맞는 때** | 오래 쓸 핵심 규칙, 입구가 여럿일 때 |
| **맞지 않는 때** | 규칙이 거의 없는 등록, 조회, 중계 |
| **대안과 맞바꿈** | 계층형. 따라가기 쉽지만 규칙이 저장의 이름을 알아요 |

### 스스로 확인하기

**핵심 세 문장**

1. 안쪽은 업무의 까닭으로, 바깥쪽은 기술의 까닭으로 바뀌어요.
2. 부르는 방향이 밖으로 나가도 아는 방향은 안쪽이어야 해요.
3. 자동 검사는 우리가 적은 이름만 봐요. 못 보는 것을 따로 적어요.

**직접 풀어 보기**: 유스케이스가 `java.time.Clock`을 받아요. `Clock`은 바깥인가요, 안인가요? `Instant.now()`를 바로 부르면 무엇이 달라질까요? 다른 업무로 연습하려면 [[SA_연습문제#^ex-18|연습문제 18]], 답은 [[SA_연습문제_해설#^sol-18|해설 18]].

**면접 질문**: "클린 아키텍처와 헥사고날 아키텍처의 차이는 무엇입니까?" 꼬리 질문까지 [[SA_면접_질문#^iv-18|면접 질문 18]]에 있어요.

**이 장의 실습**: [[SA_실습_과제와_기록#^c01|C01]]에서 모듈의 소스 의존선과 실행 호출선을 따로 그려요.

**다음 장으로**: 안과 밖을 나눴어요. 그런데 폴더의 첫 줄에는 무엇을 적을까요? `domain`, `usecase`일까요, `rental`, `reward`일까요?

### 출처

- [Robert C. Martin, The Clean Architecture (2012)](https://blog.cleancoder.com/uncle-bob/2012/08/13/the-clean-architecture.html): 의존 규칙, 네 고리, "넷뿐인가", 경계를 넘는 데이터는 단순한 구조라는 설명
- [Jeffrey Palermo, The Onion Architecture part 1](https://jeffreypalermo.com/2008/07/the-onion-architecture-part-1/), [part 4](https://jeffreypalermo.com/2013/08/onion-architecture-part-4-after-four-years/): 독립된 객체 모델, 안쪽이 인터페이스를 정하고 바깥이 구현, 의존은 가운데로
- [ArchUnit User Guide, Onion Architecture](https://www.archunit.org/userguide/html/000_Index.html#_onion_architecture): 고리 규칙의 자동 검사
- 실행한 것: `ch18.CallOrder`, `ch18.Rings`(ArchUnit 1.4.2), `scripts/18-batch`(javac). **증거의 수준**: 부른 차례, 어긴 건수, 컴파일 결과는 로컬 실험, 세 구조의 견줌은 원문을 읽고 정리한 이 책의 해석. 확인한 날 2026-12-25

---

## 19장. 계층별 패키지와 기능별 패키지 중 무엇을 선택할까? ^sa-19

**먼저 알면 좋은 것**: [[SA-1부_처음_만나는_아키텍처와_변경_비용#^sa-01|01장]]의 폴더와 구조 · 이전 [[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-18|18장]] · 다음 [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-20|20장]]

### 먼저 답부터

**먼저 업무(기능)로 나누고, 필요하면 그 안에서 층을 나눠요. 층으로 먼저 나누면 칸 하나를 더할 때도 폴더 넷을 열고, 모든 클래스를 밖에 열어야 해요. 다만 기능이 두세 개인 작은 프로그램은 어느 쪽이든 괜찮아요.**

![[sa-19-1_세_가지_배치.svg]]

- 폴더의 첫 줄은 **무엇이 함께 바뀌는지**를 말해야 해요.
- 기능별로 두면 `public`을 거의 안 써도 돼서 **컴파일러가 경계를 지켜요.**
- 수직 슬라이스는 요청마다 **필요한 만큼만** 만들어요. 대신 복사가 늘어요.

### 먼저 예상해 보세요

> 이용 내역 목록에 "요금" 칸을 더해 달라는 부탁이 왔어요. `controller`, `service`, `repository`, `model` 폴더로 나눈 프로젝트예요. 몇 폴더를 열까요? 그리고 지도 기능의 개발자가 `RideRepository`를 바로 부르는 것을 무엇이 막아 줄까요?

**업무에 물어볼 것**: 최근 부탁 열 개는 "모든 화면의 저장 방식을 바꿔 주세요"였나요, "이 화면에 칸을 더해 주세요"였나요? 뒤쪽이 많다면 기능으로 나눠야 해요.

**이번 장에서 바뀌는 것**: 폴더(패키지)와 공개 범위예요. 실행 결과는 같아요.

### 세 가지로 놓고 세어 봤어요

반납, 이용 내역, 지도라는 세 기능을 세 가지로 놓았어요. 입구 클래스에서 시작해 따라가며 만나는 파일과 폴더를 컴파일된 코드에서 셌어요.

```text out=java/Count
세어 본 것                계층별              기능별              수직 슬라이스
파일(클래스)              11개                11개                4개
목록에 칸 하나 더하기     파일 5, 폴더 4      파일 5, 폴더 1      파일 1, 폴더 1
반납 규칙 바꾸기          파일 5, 폴더 4      파일 5, 폴더 1      파일 2, 폴더 1
폴더 사이의 의존선        5개                 0개                 0개
폴더 밖에서 쓸 수 있는 것 11개                3개                 3개
```

![[sa-19-2_바꿀_때_여는_폴더.svg]]

파일 수는 계층별과 기능별이 똑같이 다섯이에요. 다른 것은 **폴더 수**와 **밖에 열린 것**이에요.

**정확히 말하면** 자바에서 `public`이 아닌 클래스는 같은 패키지에서만 보여요. 계층별로 나누면 `service`가 `repository`를 불러야 하니 모두 `public`이어야 하고, 그 순간 지도 기능도 `RideRepository`를 부를 수 있어요. 기능별로 두면 입구만 `public`이고 나머지는 컴파일러가 숨겨 줘요.

```mermaid
flowchart LR
    L["계층별"] -->|"모두 public"| X["지도가 대여의<br>저장소를 부를 수 있음"]
    F["기능별"] -->|"입구만 public"| O["컴파일 오류로 막힘"]
```

화살표는 **그래서 생기는 결과**예요. 폴더 이름이 아니라 **공개 범위**가 경계를 지킨다는 점이 핵심이에요. [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-20|20장]]에서 이 경계를 모듈로 키워요.

### 수직 슬라이스는 기능마다 다른 방법을 허락해요

**수직 슬라이스**(vertical slice)는 요청 하나에 필요한 것을 입구부터 저장까지 한곳에 모아요. 지미 보가드는 "슬라이스 사이의 결합은 줄이고, 슬라이스 안의 결합은 늘리라"고 적었어요.

![[sa-19-3_슬라이스마다_다른_방법.svg]]

**목록 하나가 전부인 슬라이스** (`ch19/slice/listrides/ListRides.java`)

```java src=ListRides#slice
public class ListRides {
    record Line(String id, String station) { }

    static final String SQL = """
            SELECT id, station FROM ride WHERE rider = ? ORDER BY id DESC""";

    public String get(Function<String, List<Line>> db) {
        return db.apply(SQL).toString();
    }
}
```

이용 내역은 조회문 하나로 끝나고, 반납은 규칙 클래스를 더 가져요. 기능마다 층의 수가 달라도 돼요.

| | 계층별 | 기능별 | 수직 슬라이스 |
|---|---|---|---|
| 한 폴더에 모인 것 | 같은 기술 | 같은 업무 | 같은 요청 |
| 칸 하나 더하기 | 여러 폴더 | 한 폴더 | 한두 파일 |
| 모든 SQL 바꾸기 | 한 폴더 | 여러 폴더 | 여러 파일 |
| 규칙의 중복 | 서비스끼리 나눠 써요 | 폴더 안에서 나눠 써요 | 복사되기 쉬워요 |

### 일부러 깨 봐요: 폴더만 기능별로 옮겼어요

계층별 프로젝트를 하루 만에 기능별로 옮겼어요. 그런데 `public`은 그대로 뒀어요. 한 달 뒤 지도 기능이 대여의 `RideRepository`를 직접 부르고 있었어요. 지도 폴더에 그런 클래스를 하나 넣고 세 판을 컴파일했어요.

```text out=scripts/19-peek
계층별: 컴파일됨. 지도가 대여의 속을 읽어요
폴더만 기능별로: 컴파일됨. 지도가 대여의 속을 읽어요
public까지 지움: 컴파일 안 됨
    RideRepository is not public in ch19.feature.rental
    cannot be accessed from outside package
```

**원인**: 폴더를 옮기는 것은 **이름표를 바꾸는 일**이에요. 공개 범위를 그대로 두면 막는 것이 없어요. [[SA-1부_처음_만나는_아키텍처와_변경_비용#^sa-01|01장]]의 "파일을 폴더로 나누면 설계가 좋아질까?"와 같은 실수예요.

**고친 뒤**: 옮긴 다음 `public`을 하나씩 지워요. 컴파일이 안 되는 곳이 **다른 기능이 속을 들여다보던 곳**이에요. 그곳은 입구를 통해 묻게 바꿔요. 위의 표에서 기능별 배치의 "폴더 밖에서 쓸 수 있는 것"이 셋뿐인 까닭이에요.

**그래도 남는 위험**: 기능 폴더 안에 하위 폴더를 만들면(`rental/domain`, `rental/adapter`) 다시 `public`이 필요해요. 자바의 패키지에는 "내 하위 폴더까지만"이라는 공개 범위가 없거든요. 이 틈을 메우는 것이 Spring Modulith의 모듈 검사예요([[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-22|22장]]).

### 무엇을 고를까요

| 조건 | 고를 것 | 까닭 |
|---|---|---|
| 업무가 셋 이상이고 저마다 바뀜 | 기능별 먼저, 안에서 층 | 부탁 하나가 한 폴더에 머물러요 |
| 요청마다 모양이 아주 다르고 규칙이 얇음 | 수직 슬라이스 | 쓸데없는 층을 안 만들어요 |
| 업무 하나짜리 작은 서비스 | 계층별도 충분 | 나눌 기능이 하나예요 |
| 기술을 통째로 바꾸는 일이 잦음 | 계층별이 유리 | 한 폴더에 모여 있어요 |

보가드는 이 방식이 **코드의 나쁜 냄새를 알아채고 고칠 줄 아는 팀**을 전제로 한다고 적었어요. 슬라이스마다 요금 규칙을 복사하고도 모른다면 [[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-16|16장]]의 "예상 요금 200원"이 다시 생겨요.

> [!example] 실무에서 만나면
> 옮길지 말지 다투기 전에 최근 커밋 스무 개가 폴더 몇 개를 건드렸는지 세어 보세요. 대부분 네 폴더를 한 번씩 건드렸다면 기능별이 맞아요. 한 번에 다 옮기지 말고 **다음에 고칠 기능 하나**만 새 폴더로 옮기는 것이 안전해요. 옮기는 커밋과 고치는 커밋은 나눠요.

### 한 장으로 정리하면

| 질문 | 기능별 패키지 | 수직 슬라이스 |
|---|---|---|
| **나온 배경** | 칸 하나에 온 폴더를 돌아다녀서 | 모든 요청에 같은 층을 강요해서 |
| **푸는 문제** | 함께 바뀌는 것이 흩어지는 일 | 단순한 기능에 붙은 쓸데없는 층 |
| **움직이는 방법** | 업무 이름으로 나누고 입구만 공개해요 | 요청마다 입구부터 저장까지 한곳에 둬요 |
| **장점** | 컴파일러가 경계를 지켜요 | 바꿀 곳이 한두 파일이에요 |
| **단점과 한계** | 기능 사이의 경계를 잘못 그을 수 있어요 | 규칙이 복사되기 쉬워요 |
| **맞는 때** | 업무가 여럿인 서비스 | 요청마다 모양이 다른 서비스 |
| **맞지 않는 때** | 기능이 하나인 작은 도구 | 여러 요청이 같은 규칙을 나눠 쓸 때 |
| **대안과 맞바꿈** | 계층별. 기술을 바꾸기 쉽지만 업무가 흩어져요 | 기능별 + 안에서 층. 규칙을 나눠 쓰기 쉬워요 |

### 스스로 확인하기

**핵심 세 문장**

1. 폴더의 첫 줄에는 함께 바뀌는 것의 이름을 적어요.
2. 경계를 지키는 것은 폴더 이름이 아니라 공개 범위예요.
3. 요청마다 필요한 만큼만 만들되, 규칙이 복사되면 모아요.

**직접 풀어 보기**: 기능별로 나눈 `rental`과 `reward`가 둘 다 `Tenant`를 써요. `common` 폴더에 둘까요? [[SA-2부_책임과_의존성을_코드에서_읽는_법#^sa-07|07장]]의 기준으로 답해 보세요. 다른 업무로 연습하려면 [[SA_연습문제#^ex-19|연습문제 19]], 답은 [[SA_연습문제_해설#^sol-19|해설 19]].

**면접 질문**: "패키지를 어떻게 나누십니까?" 꼬리 질문까지 [[SA_면접_질문#^iv-19|면접 질문 19]]에 있어요.

**이 장의 실습**: [[SA_실습_과제와_기록#^g05|G05]]에서 바뀐 결정에 따라 고치는 범위를 세어요.

**다음 장으로**: 기능별 폴더에 문을 셋만 열었어요. 이 문을 더 단단하게 만들어 "모듈"이라고 부르려면 무엇이 필요할까요?

### 출처

- [Martin Fowler, Presentation Domain Data Layering](https://martinfowler.com/bliki/PresentationDomainDataLayering.html): 층이 커지면 업무 중심 모듈로 먼저 나누고 그 안에서 층을 나누라는 설명
- [Jimmy Bogard, Vertical Slice Architecture](https://jimmybogard.com/vertical-slice-architecture/): 슬라이스 사이의 결합은 줄이고 안의 결합은 늘리기, 요청마다 다른 방법, 냄새를 알아채는 팀이라는 전제
- [Java Language Specification 21, 6.6 Access Control](https://docs.oracle.com/javase/specs/jls/se21/html/jls-6.html#jls-6.6): 패키지 안에서만 보이는 공개 범위
- 실행한 것: `ch19.Count`(ArchUnit 1.4.2), `scripts/19-peek`(javac). **증거의 수준**: 파일과 폴더 수는 로컬 실험, 기능의 크기는 교육용 예라 실제 비율과 달라요. 확인한 날 2026-12-25
