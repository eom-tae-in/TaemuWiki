---
tags: [java, spring, database]
---
# 6부. 모듈형 모놀리스와 Spring Modulith ^part-6

이전: [[SA-5부_계층형_헥사고날_클린_아키텍처|5부]] · [[SA_학습_로드맵|학습 로드맵]] · 다음: [[SA-7부_영속성과_트랜잭션의_경계|7부]]

> [!abstract] 6부에서 할 수 있게 되는 일
> 배포는 하나로 두고 안에 경계를 세워요. **모듈형 모놀리스**(modular monolith)는 한 번에 배포하는 프로그램을, 저마다 문을 가진 업무 모듈로 나눈 것이에요. 무엇을 문으로 내고, 누가 경계를 지키고, 서로 얽혔을 때 어디를 푸는지 직접 깨 보며 정해요.

![[sa-p6_지금_우리_시스템.svg]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-20\|20장]] | 공개 API를 작게 만들면 무엇이 쉬워질까? | 자바의 `public`과 모듈의 문을 갈라 정해요 |
| [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-21\|21장]] | 빌드 모듈과 논리 모듈은 어떻게 다를까? | 컴파일이 막는 것과 못 막는 것을 구분해요 |
| [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-22\|22장]] | Spring Modulith는 어느 패키지를 모듈로 읽을까? | 문, 이름 붙인 문, 허락 목록을 설정하고 검사해요 |
| [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-23\|23장]] | 순환 의존이 발견되면 어디를 바꿀까? | 다섯 방법을 고장과 화면까지 견줘 골라요 |

> [!note] 이번 부의 실험
> 기준 코드 `lab09`를 원본 그대로 두고, 소스가 똑같은 Maven 네 모듈(`multi-maven`)과 Gradle 세 모듈(`multi-gradle`)을 더했어요. 실수는 모두 임시 복사본에 넣어요. Maven 3.9.11, Gradle 8.14.3, Spring Modulith 2.1.3에서 돌렸어요.

---

## 20장. 공개 API를 작게 만들면 무엇이 쉬워질까? ^sa-20

**먼저 알면 좋은 것**: [[SA-1부_처음_만나는_아키텍처와_변경_비용#^sa-03|03장]]의 정보 숨김과 [[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-19|19장]]의 공개 범위 · 이전 [[SA-5부_계층형_헥사고날_클린_아키텍처#^sa-19|19장]] · 다음 [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-21|21장]]

### 먼저 답부터

**속을 마음대로 고칠 수 있게 돼요. 문을 작게 두면 "이것을 바꾸면 누가 깨지나요?"의 답이 문 몇 개로 줄어요. 다만 문이 속의 모양을 그대로 내주면, 문이 있어도 없는 것과 같아요.**

![[sa-20-1_문과_속.svg]]

- **자바의 `public`** 은 컴파일러의 허락이고, **모듈의 문**은 팀의 약속이에요. 둘은 달라요.
- 문에는 명령, 묻기, 사실처럼 **업무의 말**만 내놓아요.
- 문의 결과는 표나 엔티티가 아니라 **따로 만든 모양**이어야 해요.

### 먼저 예상해 보세요

> 대여 표의 칸 `returned_at`을 `closed_at`으로 바꾸려고 해요. 보상, 지도, 통계가 대여의 `RentalRow`를 읽고 있어요. 동료가 "인터페이스 `Rentals`를 만들어 뒀으니 괜찮아요"라고 해요. `Rentals.find`는 `RentalRow`를 돌려줘요. 정말 괜찮을까요?

**업무에 물어볼 것**: 보상이 정말 알아야 하는 것은 무엇인가요? "언제 끝났는지"인가요, "대여 표의 한 줄 전부"인가요?

**이번 장에서 바뀌는 것**: 모듈 사이에 보이는 이름과 모양이에요. 업무의 결과는 같아요.

### 열린 것이 많을수록 못 고쳐요

건물에 비유하면 문은 손님이 쓰는 출입구이고, 속은 배관과 전선이에요. 손님이 배관에 옷을 걸어 두면 배관을 못 바꿔요. 다른 점은, 코드에서는 **누가 걸어 뒀는지 컴파일러가 말해 주지 않는다**는 거예요. 다른 저장소의 코드라면 더 그래요.

**모듈의 문**(공개 API)은 다른 모듈이 불러도 된다고 약속한 타입과 메서드예요. 나머지는 **속**이에요. 기준 코드 `lab09`에서 세어 봤어요.

```text out=java/Doors part=1
모듈        타입      자바 public   모듈의 문     밖에서 쓰는 것
rental      8         6             3             2
rewards     6         4             1             1
delivery    1         1             1             0
```

![[sa-20-3_열린_것의_수.svg]]

대여의 타입 여덟 개 가운데 여섯 개가 자바로는 `public`이에요. `adapter` 폴더의 클래스가 `domain`과 `application`의 클래스를 써야 해서 그래요. 하지만 문으로 약속한 것은 셋뿐이에요.

```text out=java/Doors part=2
대여의 타입       모듈의 문인가         이름을 아는 다른 모듈
PendingReturns    문                    delivery
RentalReturned    문                    rewards
ReturnBike        문                    없음
CloseRental       속 (public)           없음
Rental            속 (public)           없음
ReturnStore       속 (public)           없음
```

**정확히 말하면** 공개 범위는 세 겹이에요.

| 겹 | 누가 정하나 | 누가 막나 |
|---|---|---|
| `private`, 패키지 안 | 자바 언어 | 컴파일러 |
| `public` | 자바 언어 | 아무도 안 막아요 |
| 모듈의 문 | 우리 팀 | 검사 도구([[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-22\|22장]])와 리뷰 |

가운데 겹이 틈이에요. `Rental`은 `public`이라 보상이 `import`해도 컴파일돼요. 그래서 "`public`이니까 써도 되는 줄 알았어요"가 생겨요.

### 문에 놓을 것은 세 가지예요

```mermaid
flowchart LR
    X["다른 모듈"] -->|"해 주세요"| C["ReturnBike<br>명령"]
    X -->|"알려 주세요"| Q["PendingReturns<br>묻기"]
    X -->|"끝났대요"| E["RentalReturned<br>사실"]
```

화살표는 **다른 모듈이 문의 이름을 아는 것**이에요. 세 가지의 뜻과 실패 책임은 [[SA-8부_모듈과_서비스_사이의_계약#^sa-28|28장]]에서 자세히 갈라요. 여기서는 문에 **놓지 않을 것**이 더 중요해요. 저장소, 엔티티, 표의 줄, 예외 클래스의 속 이름, `Map<String, Object>` 같은 아무 모양이나 되는 것이에요.

### 일부러 깨 봐요: 문은 만들었는데 속의 모양을 내줬어요

예상 질문을 세 판으로 만들고 속의 칸 이름을 바꿔 컴파일했어요.

**속의 모양을 내주는 문** (`ch20/leaky/rental/Rentals.java`)

```java src=leaky/Rentals#leak
/** 문은 있는데, 속의 모양(RentalRow)을 그대로 내줘요. */
public interface Rentals {
    RentalRow find(String id);
}
```

```text out=scripts/20-rename
[문 없이 표의 클래스를 바로 씀]
  대여 안에서 고친 파일: 1개
  다른 모듈에서 깨진 파일: 3개
    BikeMap.java Reward.java Hourly.java
[문은 있지만 속의 모양을 돌려줌]
  대여 안에서 고친 파일: 1개
  다른 모듈에서 깨진 파일: 3개
    BikeMap.java Reward.java Hourly.java
[문의 모양을 따로 둠]
  대여 안에서 고친 파일: 2개
  다른 모듈에서 깨진 파일: 0개
```

![[sa-20-2_속의_이름을_바꿨어요.svg]]

**원인**: 다른 모듈이 아는 것은 `Rentals`만이 아니에요. **돌려받은 `RentalRow`의 칸 이름까지** 알아요. 인터페이스를 뒀다는 사실은 아무것도 숨기지 못했어요.

**고친 뒤**: 문의 모양을 따로 뒀어요.

**문이 약속한 말** (`ch20/door/rental/Rentals.java`)

```java src=door/Rentals#door
/** 대여 모듈의 문. 밖에서 물어볼 수 있는 것은 이것뿐이에요. */
public interface Rentals {
    /** 끝난 대여의 사실. 표의 칸이 아니라 약속한 말이에요. */
    record Closed(String rentalId, String bike, Instant at) { }

    Closed find(String id);
}
```

**속에서 문으로 옮기는 한 곳** (`ch20/door/rental/RentalTable.java`)

```java src=door/RentalTable#translate
class RentalTable implements Rentals {
    private RentalRow row(String id) {
        return new RentalRow(id, "B17",
                java.time.Instant.parse("2026-03-31T14:59:59.999Z"));
    }

    @Override
    public Closed find(String id) {
        var row = row(id);
        // 표의 칸을 약속한 말로 옮기는 곳은 여기뿐이에요
        return new Closed(row.id(), row.bike(), row.returnedAt());
    }
}
```

대여 안에서 고친 파일은 하나에서 둘로 늘었고, 밖에서 깨진 파일은 셋에서 0이 됐어요. **옮겨 담는 파일 하나가 값이고, 밖이 안 깨지는 것이 얻는 것**이에요.

**그래도 남는 위험**: 이름은 지켰지만 **뜻**은 컴파일러가 못 봐요. `at`이 "반납한 시각"에서 "서버가 받은 시각"으로 바뀌어도 컴파일은 돼요. 뜻이 바뀌는 문제는 [[SA-8부_모듈과_서비스_사이의_계약#^sa-30|30장]]과 [[SA-8부_모듈과_서비스_사이의_계약#^sa-31|31장]]에서 계약 시험으로 다뤄요.

> [!note]- 더 깊이: 문이 너무 작으면 어떻게 되나요?
> 보상이 "자전거 종류"를 알아야 하는데 `Closed`에 없으면, 그때마다 대여 팀에 부탁해야 해요. 부탁이 잦다면 두 가지를 의심해요. 문이 업무의 필요보다 좁거나, **두 모듈의 경계가 잘못됐거나**예요. 후자라면 문을 넓히는 대신 책임을 옮겨요([[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-23|23장]]). 반대로 "혹시 몰라서" 미리 넣은 칸은 아무도 안 써도 지울 수 없게 돼요. 누가 쓰는지 확인할 방법이 없으니까요.

### 무엇을 고를까요

| 조건 | 고를 것 | 까닭 |
|---|---|---|
| 다른 모듈이 셋 이상 쓰고 속이 자주 바뀜 | 작은 문과 따로 만든 모양 | 바꿀 때 살필 곳이 문뿐이에요 |
| 같은 팀이 한 화면을 만드는 두 폴더 | 문 없이 한 모듈 | 옮겨 담는 값이 더 커요 |
| 밖에 파는 라이브러리 | 아주 작은 문 | 한번 내놓으면 못 거둬요 |
| 아직 경계를 모르는 새 업무 | 좁게 시작해 필요할 때 열기 | 여는 것은 쉽고 닫는 것은 어려워요 |

> [!example] 실무에서 만나면
> "이 클래스를 `public`으로 바꿔 주세요"라는 부탁을 받으면 바로 바꾸지 말고 **무엇을 알고 싶은지**를 물어보세요. "이 이용자가 지금 타는 중인지 알고 싶어요"라면 `isRiding(이용자)` 하나를 문에 더하는 것으로 끝나요. 클래스를 통째로 열면 칸 열 개를 약속하게 돼요.

### 한 장으로 정리하면

| 질문 | 작은 공개 API |
|---|---|
| **나온 배경** | 속의 이름을 바꿀 때마다 누가 깨질지 몰라서 |
| **푸는 문제** | 바꿀 때 살펴야 할 범위 줄이기 |
| **움직이는 방법** | 업무의 말로 문을 정하고, 속의 모양은 문에서 옮겨 담아요 |
| **장점** | 속을 자유롭게 고치고, 시험할 곳이 뚜렷해요 |
| **단점과 한계** | 옮겨 담는 코드가 늘고, 뜻이 바뀐 것은 못 막아요 |
| **맞는 때** | 여러 모듈이나 팀이 쓰는 업무 |
| **맞지 않는 때** | 늘 함께 바뀌는 두 폴더 |
| **대안과 맞바꿈** | 표와 엔티티를 함께 쓰기. 빠르지만 함께 묶여요 |

### 스스로 확인하기

**핵심 세 문장**

1. `public`은 컴파일러의 허락이고 문은 팀의 약속이에요.
2. 문이 속의 모양을 내주면 속까지 약속한 거예요.
3. 문은 좁게 시작해요. 여는 것은 쉽고 닫는 것은 어려워요.

**직접 풀어 보기**: 반납 이벤트 `RentalReturned`에 `points` 칸을 넣어 "300점"을 함께 보내면 보상이 편해질까요? 누가 점수를 정하게 되나요? 다른 업무로 연습하려면 [[SA_연습문제#^ex-20|연습문제 20]], 답은 [[SA_연습문제_해설#^sol-20|해설 20]].

**면접 질문**: "모듈의 공개 API를 어떻게 정하십니까?" 꼬리 질문까지 [[SA_면접_질문#^iv-20|면접 질문 20]]에 있어요.

**이 장의 실습**: [[SA_실습_과제와_기록#^c01|C01]]에서 문과 속을 그리고, [[SA_실습_과제와_기록#^c02|C02]]에서 이벤트에 포인트를 넣는 안을 따져요.

**다음 장으로**: 자바 컴파일러는 `public`을 못 막았어요. 그렇다면 프로젝트를 아예 여러 개로 나누면 막을 수 있을까요?

### 출처

- [D. L. Parnas, On the Criteria To Be Used in Decomposing Systems into Modules (1972)](https://wstomv.win.tue.nl/edu/2ip30/references/criteria_for_modularization.pdf): 바뀔 결정을 숨기는 것을 기준으로 나누기
- [Java Language Specification 21, 6.6 Access Control](https://docs.oracle.com/javase/specs/jls/se21/html/jls-6.html#jls-6.6): `public`과 패키지 안 공개
- [Spring Modulith 2.1 문서, Fundamentals](https://docs.spring.io/spring-modulith/reference/fundamentals.html): 모듈의 API 패키지와 속 패키지
- 실행한 것: `ch20.Doors`(기준 코드를 ArchUnit으로 읽음), `scripts/20-rename`(javac). **증거의 수준**: 타입 수와 깨진 파일은 로컬 실험, 보상이 알아야 할 사실은 업무가 정할 것. 확인한 날 2026-12-25

---

## 21장. 빌드 모듈과 논리 모듈은 어떻게 다를까? ^sa-21

**먼저 알면 좋은 것**: [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-20|20장]]의 문과 속 · 이전 [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-20|20장]] · 다음 [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-22|22장]]

### 먼저 답부터

**논리 모듈은 "한 업무를 맡은 코드의 묶음"이고, 빌드 모듈은 "따로 컴파일해 따로 jar를 만드는 묶음"이에요. 빌드 모듈로 나누면 "누구를 아는가"를 컴파일러가 막아 줘요. 하지만 아는 모듈의 "속까지 보는 것"은 여전히 못 막아요.**

![[sa-21-1_같은_실수_두_프로젝트.svg]]

- 폴더로 나눈 논리 모듈은 **시험**이, 빌드 모듈은 **컴파일**이 실수를 알려 줘요.
- Maven은 의존의 의존까지 보여 줘요. Gradle의 `implementation`은 숨겨요.
- 빌드 모듈로 나눠도 **배포는 여전히 하나**일 수 있어요.

### 먼저 예상해 보세요

> 경계를 확실히 지키려고 프로젝트를 `rental`, `rewards`, `delivery`, `app` 넷으로 나눴어요. `delivery`의 개발자가 대여의 속 클래스 `ride.rental.domain.Rental`을 `import`했어요. 컴파일이 될까요?

**업무에 물어볼 것**: 모듈마다 다른 팀이 고치나요? 모듈 하나만 따로 내보내거나 다른 프로그램에서 쓸 일이 있나요? 둘 다 "아니요"라면 폴더로도 충분할 수 있어요.

**이번 장에서 바뀌는 것**: 빌드 설정이에요. 자바 소스는 한 글자도 바꾸지 않았어요.

### 나누는 방법은 세 단계예요

| 단계 | 경계를 지키는 것 | 실수를 아는 때 | 드는 값 |
|---|---|---|---|
| 한 프로젝트 안의 패키지 | 모듈 검사 시험 | 시험을 돌릴 때 | 거의 없어요 |
| 여러 빌드 모듈 | 클래스패스 | 컴파일할 때 | 빌드 파일, 버전, 순서 |
| 여러 저장소와 배포 | 네트워크와 계약 | 불러 봐야 | [[SA-11부_마이크로서비스로_분리할_조건#^sa-40\|40장]]에서 셈해요 |

**클래스패스**(classpath)는 컴파일러가 찾아보는 jar의 목록이에요. 목록에 없으면 이름을 모르니 컴파일이 안 돼요. 빌드 모듈의 힘은 여기서 나와요.

**네 모듈을 묶는 부모** (`multi-maven/pom.xml`의 끝부분)

```xml src=multi-maven/pom.xml lines=14-19
<modules>
  <module>rental</module>
  <module>rewards</module>
  <module>delivery</module>
  <module>app</module>
</modules>
```

```mermaid
flowchart LR
    A["app"] --> D["delivery"]
    D --> R["rental"]
    D --> W["rewards"]
    W --> R
```

화살표는 **빌드 파일에 적은 의존**이에요. 순환이 없어서 `rental`, `rewards`, `delivery`, `app` 차례로 만들 수 있어요. 기준 시험 15건은 네 모듈로 나눈 뒤에도 그대로 통과해요.

### 같은 실수를 두 프로젝트에 넣었어요

```text out=scripts/21-maven part=1-4
자바 소스는 두 프로젝트가 똑같아요. pom.xml만 나눴어요.

[보상이 전달 모듈을 부름]
  한 프로젝트: 컴파일됨, 시험에서 모듈 규칙 실패
  나눈 프로젝트: 컴파일 안 됨
    package ride.delivery does not exist

[전달이 대여의 속(domain.Rental)을 부름]
  한 프로젝트: 컴파일됨, 시험에서 모듈 규칙 실패
  나눈 프로젝트: 컴파일됨, 시험에서 모듈 규칙 실패

[대여가 보상에도 의존하게 함]
  한 프로젝트: 컴파일됨, 시험에서 모듈 규칙 실패
  나눈 프로젝트: 빌드를 시작하지 않음
    The projects in the reactor contain a cyclic reference
```

첫째 실수에서 차이가 나요. 보상의 의존 목록에 전달이 없으니 나눈 프로젝트에서는 **컴파일부터** 안 돼요. 한 프로젝트에서는 컴파일되고, 모듈 검사 시험을 돌려야 알아요.

둘째 실수는 **둘 다 컴파일돼요.** 전달은 대여를 의존 목록에 적었고, `Rental`은 `public`이고, jar 안에 들어 있으니까요. 예상 질문의 답이에요. 빌드 모듈도 [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-20|20장]]의 가운데 틈을 메우지 못해요.

셋째 실수인 순환은 나눈 프로젝트에서 빌드가 **시작도 안 돼요.** 어느 쪽을 먼저 컴파일할지 정할 수 없으니까요.

**정확히 말하면** 속까지 컴파일러로 막으려면 자바 언어의 **모듈 시스템**(`module-info.java`)이 필요해요. `exports`에 적은 패키지만 밖에 보여요.

```text out=scripts/21-jpms
공개한 패키지의 RentalReturned: 컴파일됨
속 패키지의 public Rental: 컴파일 안 됨
    package ride.rental.domain does not exist
같은 패키지를 exports에 더하면: 컴파일됨
```

> [!note]- 더 깊이: 그럼 모두 자바 모듈 시스템을 쓰면 되지 않나요?
> 원리는 가장 단단해요. 그런데 스프링처럼 **실행 중에 속을 들여다보는**(리플렉션) 틀에는 `opens`를 따로 열어 줘야 하고, 쓰는 라이브러리들도 모듈 이름을 갖춰야 편해요. 그래서 라이브러리나 JDK 자체에서는 널리 쓰이지만, 스프링 업무 프로그램에서는 패키지와 검사 시험을 고르는 팀이 많아요. 이것은 이 책의 경험적 판단이고, 비율을 잰 자료는 확인하지 못했어요.

### Gradle은 의존의 의존을 숨길 수 있어요

전달의 의존 목록에서 대여를 지웠어요. 코드에서는 여전히 대여를 써요. 보상이 대여를 어떻게 적었는지에 따라 결과가 갈려요.

![[sa-21-3_api와_implementation.svg]]

**보상의 빌드 파일** (`multi-gradle/rewards/build.gradle`)

```groovy src=multi-gradle/rewards/build.gradle
dependencies {
    api project(':rental')  // Credits.post(RentalReturned)에 나와요
    implementation 'org.springframework:spring-jdbc'    // 안에서만 써요
}
```

```text out=scripts/21-gradle part=2
[전달이 대여를 의존에서 뺌. 코드에서는 계속 씀]
  보상의 build.gradle에 api: 컴파일됨
  보상의 build.gradle에 implementation: 컴파일 안 됨
    package ride.rental does not exist
```

Maven의 기본 의존(`compile`)은 늘 `api`처럼 움직여요. 그래서 같은 실험에서 컴파일됐어요.

```text out=scripts/21-maven part=5
[전달이 대여를 의존에서 뺌. 코드에서는 계속 씀]
  나눈 프로젝트(Maven): 컴파일됨
```

이것을 **전이 의존**(transitive dependency)이라고 해요. 내가 적지 않았는데 따라온 의존이에요. 보상이 대여를 안 쓰게 되는 날, 아무 상관 없어 보이는 전달이 깨져요. Maven 문서도 **소스에서 바로 쓰는 의존은 직접 적으라**고 권해요.

고르는 기준은 하나예요. **내 문에 그 타입이 나오면 `api`, 속에서만 쓰면 `implementation`이에요.** `Credits.post(RentalReturned)`에는 대여의 타입이 나오니 `api`가 맞아요.

### 문을 고치면 문을 아는 모듈이 다시 만들어져요

![[sa-21-2_다시_컴파일된_모듈.svg]]

```text out=scripts/21-gradle part=1
[한 줄을 고치고 다시 빌드하면 컴파일되는 모듈]
  보상의 산식 300 → 350: rewards
  대여의 속 메서드 안쪽: rental
  대여의 공개 이벤트에 메서드 추가: rental rewards delivery
```

산식을 고치면 보상만, 대여의 속 메서드 안쪽을 고치면 대여만 다시 컴파일해요. 공개 이벤트에 메서드를 더하면 셋 다예요. Gradle은 **밖에서 보이는 모양**(ABI)이 그대로면 아는 쪽을 다시 만들지 않아요. [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-20|20장]]의 "작은 문"이 빌드 시간으로도 돌아오는 거예요.

다만 다시 컴파일하지 않는다는 말이 **다시 배포하지 않는다**는 뜻은 아니에요. `app`은 여전히 jar 하나로 나가요.

### 일부러 깨 봐요: 공통 모듈에 모두 넣었어요

빌드 모듈을 나누다 순환이 생겨서, 두 모듈이 함께 쓰는 클래스를 `common`에 옮겼어요. 빌드가 됐어요. 반년 뒤 `common`에는 클래스가 120개예요.

**원인**: 순환을 푼 것이 아니라 **옮겨 놓은** 거예요. 모두가 `common`을 알고 `common`은 모두의 업무를 담아서, `common` 한 줄을 고치면 모든 모듈이 다시 만들어져요. 위 표의 "공개 이벤트" 줄과 같은 일이 날마다 생겨요.

**고친 뒤**: `common`에 있는 것마다 "이것은 누구의 업무인가요?"를 물어 주인에게 돌려보내요. 정말 주인이 없는 것(금액 표현, 시각 도구)만 남겨요. 돌려보내면 다시 순환이 보일 거예요. 그 순환을 푸는 방법이 [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-23|23장]]이에요.

**그래도 남는 위험**: 빌드 도구는 `common`이 커지는 것을 잘못으로 보지 않아요. 순환이 없으니까요. 크기와 바뀐 횟수를 사람이 봐야 해요.

### 무엇을 고를까요

| 조건 | 고를 것 | 까닭 |
|---|---|---|
| 한 팀, 배포 하나, 모듈 열 개 안쪽 | 한 프로젝트와 모듈 검사 시험 | 설정이 적고 속까지 검사해요 |
| 모듈을 다른 프로그램도 씀(공용 라이브러리, 계약) | 그 모듈만 빌드 모듈 | 따로 버전을 매겨야 해요 |
| 팀이 여럿이고 "모르는 의존"이 자꾸 생김 | 빌드 모듈과 모듈 검사 함께 | 누구를 아는지와 속을 보는지 둘 다 막아요 |
| 빌드가 오래 걸림 | 빌드 모듈 | 안 바뀐 모듈을 건너뛰어요 |

> [!example] 실무에서 만나면
> "멀티 모듈로 나누자"는 말이 나오면 **무엇을 막고 싶은지**부터 적어 보세요. "보상이 대여의 속을 못 보게"라면 빌드 모듈만으로는 안 돼요. "보상이 전달을 모르게"라면 돼요. 막고 싶은 것 없이 나누면 `build.gradle`만 늘어나요.

### 한 장으로 정리하면

| 질문 | 빌드 모듈 (Maven, Gradle) |
|---|---|
| **나온 배경** | 큰 프로젝트에서 아무나 아무 클래스를 쓸 수 있어서 |
| **푸는 문제** | 적지 않은 의존을 컴파일에서 막기, 바뀐 것만 다시 만들기 |
| **움직이는 방법** | 모듈마다 클래스패스를 따로 만들고, 의존 차례로 컴파일해요 |
| **장점** | 실수를 빨리 알고, 순환이 있으면 빌드가 안 돼요 |
| **단점과 한계** | 속의 `public`은 못 막고, 전이 의존이 숨어들어요 |
| **맞는 때** | 여러 팀, 공용 라이브러리, 긴 빌드 |
| **맞지 않는 때** | 경계가 아직 자주 바뀌는 초기 |
| **대안과 맞바꿈** | 패키지와 모듈 검사. 옮기기 쉽지만 시험을 돌려야 알아요 |

### 스스로 확인하기

**핵심 세 문장**

1. 빌드 모듈은 "누구를 아는가"를 막고, "속까지 보는가"는 못 막아요.
2. 의존의 의존은 적지 않아도 보여요. 바로 쓰는 것은 직접 적어요.
3. 다시 컴파일하는 범위와 다시 배포하는 범위는 달라요.

**직접 풀어 보기**: `multi-maven`에서 "보상이 대여의 `ReturnBike` 명령을 부르는 것"은 컴파일과 시험 가운데 어디에서 걸릴까요? 다른 업무로 연습하려면 [[SA_연습문제#^ex-21|연습문제 21]], 답은 [[SA_연습문제_해설#^sol-21|해설 21]].

**면접 질문**: "멀티 모듈로 나누면 무엇이 좋아집니까?" 꼬리 질문까지 [[SA_면접_질문#^iv-21|면접 질문 21]]에 있어요.

**이 장의 실습**: [[SA_실습_과제와_기록#^c06|C06]]에서 두 프로젝트에 같은 실수를 넣어 견줘요.

**다음 장으로**: 속까지 막아 준 것은 두 프로젝트 모두 "모듈 검사 시험"이었어요. 그 시험은 폴더를 보고 무엇을 모듈로, 무엇을 문으로 읽을까요?

### 출처

- [Maven, Introduction to the Dependency Mechanism](https://maven.apache.org/guides/introduction/introduction-to-dependency-mechanism.html): 전이 의존, 바로 쓰는 의존은 직접 적으라는 권장
- [Gradle, The Java Library Plugin](https://docs.gradle.org/current/userguide/java_library_plugin.html): `api`는 쓰는 쪽의 컴파일 클래스패스에 나타나고 `implementation`은 새지 않아요
- [Gradle 블로그, Incremental Compilation, the Java Library Plugin](https://blog.gradle.org/incremental-compiler-avoidance): 밖에서 보이는 모양이 바뀔 때만 아는 쪽을 다시 컴파일
- [Java Language Specification 21, 7.7 Module Declarations](https://docs.oracle.com/javase/specs/jls/se21/html/jls-7.html#jls-7.7): `exports`와 `opens`
- 실행한 것: `scripts/21-maven`(Maven 3.9.11), `scripts/21-gradle`(Gradle 8.14.3), `scripts/21-jpms`(javac 21). **증거의 수준**: 컴파일 여부와 다시 만든 모듈은 로컬 실험, `common`이 120개가 된 이야기는 설명용 가정. 확인한 날 2026-12-25

---

## 22장. Spring Modulith는 어느 패키지를 모듈로 읽을까? ^sa-22

**먼저 알면 좋은 것**: [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-21|21장]]의 모듈 검사 시험 · 이전 [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-21|21장]] · 다음 [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-23|23장]]

### 먼저 답부터

**시작 클래스가 있는 패키지의 바로 아래 패키지 하나하나를 모듈로 읽어요. 모듈 패키지에 바로 놓인 `public` 타입이 문이고, 그 아래 하위 패키지는 `public`이어도 속이에요. 설정이 없어도 이렇게 읽고, 다르게 하고 싶을 때만 표시를 붙여요.**

![[sa-22-1_폴더를_모듈로_읽기.svg]]

- 기본 검사는 둘이에요. **순환이 없는지**와 **남의 속을 안 보는지**예요.
- "보상은 대여의 이벤트만 써도 된다" 같은 **팀의 허락 목록**은 따로 적어야 검사해요.
- `OPEN`은 문을 여는 표시가 아니라 **검사의 눈을 감는 표시**예요.

### 먼저 예상해 보세요

> `ride.rental.events` 패키지에 `RentalReturned`를 옮겨 정리했어요. 보상은 그 이벤트를 듣고 있어요. 클래스는 `public`이고 이름도 "events"라 누가 봐도 공개용이에요. 모듈 검사를 돌리면 통과할까요?

**업무에 물어볼 것**: 보상이 대여에게 "반납시켜 줘"라고 명령할 일이 있나요? 없다면 이벤트만 허락하고, 명령은 막아 두는 것이 업무와 맞아요.

**이번 장에서 바뀌는 것**: 경계를 지키는 방법이에요. 실행되는 코드는 그대로예요.

### 폴더가 곧 설정이에요

**Spring Modulith**는 스프링 부트 프로그램의 모듈 구조를 읽고, 검사하고, 문서로 그려 주는 도구예요. 시작은 시험 한 줄이에요.

```java src=ch22/Modules#read
var modules = ApplicationModules.of(root);
var wrong = modules.detectViolations().getMessages();
```

`detectViolations()`는 어긴 것을 모두 모아 줘요. 시험에서는 보통 하나라도 있으면 실패하는 `modules.verify()`를 써요. 기준 코드의 `ArchitectureTest`가 그래요.

작은 배치 넷을 읽혀 봤어요. 먼저 표시를 하나도 안 붙인 판이에요.

```text out=java/Modules part=1
[표시 없이 폴더만]
  rental   문            RentalReturned, ReturnBike
  rewards  문            Credits
  어김: Module 'rewards' depends on non-exposed type rental.domain.Rental
        within module 'rental'!
        Field <rewards.Peek.other> has type <rental.domain.Rental> in
        (Peek.java:0)
```

`domain.Rental`은 `public`이지만 문에 없어요. 보상의 `Peek`이 그것을 쓰니 **안 연 타입**(non-exposed type)을 썼다고 알려 줘요. 그러니 예상 질문의 `ride.rental.events`도 하위 패키지라 **속으로 읽혀서 실패해요.**

### 하위 패키지를 문으로 내려면 이름을 붙여요

**이름 붙인 문** (`ch22/named/rental/events/package-info.java`)

```java src=events/package-info#named
@org.springframework.modulith.NamedInterface("events")
package ch22.named.rental.events;
```

**보상에게 허락한 것** (`ch22/named/rewards/package-info.java`)

```java src=ch22/named/rewards/package-info#allowed
@org.springframework.modulith.ApplicationModule(
        allowedDependencies = "rental :: events")
package ch22.named.rewards;
```

`package-info.java`는 패키지 전체에 붙이는 설명과 표시를 적는 파일이에요. **이름 붙인 문**(named interface)은 문을 여러 개로 나누고 이름을 주는 방법이에요. `rental :: events`는 "대여 모듈의 events 문"이라는 뜻이에요.

```text out=java/Modules part=2
[이름 붙인 문과 허락 목록]
  rental   문            ReturnBike
  rental   문 :: events  RentalReturned
  rewards  문            Credits
  어김: Module 'rewards' depends on module 'rental' via rewards.Extra ->
        rental.ReturnBike. Allowed targets: rental :: events.
```

보상이 대여의 `ReturnBike`를 쓰자 걸렸어요. **문으로 열려 있어도 보상에게 허락하지 않은 문**이라서예요.

**정확히 말하면** `verify()`가 보는 것은 셋이에요. 모듈 사이의 순환, 속 타입의 사용, 그리고 `allowedDependencies`를 적은 모듈에 한해 허락 목록이에요. 셋째는 **적지 않으면 검사하지 않아요.** 기준 코드에는 적지 않았으니, 보상이 `ReturnBike`를 불러도 통과해요. [[SA_실습_과제와_기록#^g06|G06]]에서 이 빈틈을 다시 만들고 규칙을 더해요.

![[sa-22-2_무엇을_어김으로_보나.svg]]

### 일부러 깨 봐요: 빨간 줄이 귀찮아서 OPEN을 붙였어요

공통 모듈의 속을 대여가 쓰고 있었고, 공통은 다시 대여를 알고 있었어요. 검사가 둘 다 잡아냈어요.

```text out=java/Modules part=3
[공통 모듈이 닫혀 있음]
  common   문            Ids, Latest
  rental   문            Rentals
  rewards  문            Credits
  어김: Cycle detected: Slice common ->
        Slice rental ->
        Slice common
  어김: Module 'rental' depends on non-exposed type common.internal.Rules
        within module 'common'!
        Method <rental.Rentals.ok(java.lang.String)> gets field
        <common.internal.Rules.ID> in (Rentals.java:3)
```

공통 모듈에 표시 하나를 붙였어요.

```java src=open/common/package-info#open
@org.springframework.modulith.ApplicationModule(
        type = org.springframework.modulith.ApplicationModule.Type.OPEN)
package ch22.open.common;
```

```text out=java/Modules part=4
[공통 모듈을 OPEN으로]
  common   문            Ids, Latest, Rules
  rental   문            Rentals
  rewards  문            Credits
  어김 없음
```

![[sa-22-3_OPEN은_눈을_감는_표시.svg]]

**원인**: 속을 보는 것도, **순환도** 함께 사라졌어요. 코드는 한 줄도 안 바뀌었어요. Spring Modulith 2.1.3의 소스를 보면 순환을 찾을 때 `OPEN` 모듈을 빼고 세요. 빨간 줄이 없어졌을 뿐 얽힘은 그대로예요.

**고친 뒤**: `Rules`를 공통의 문으로 옮기거나 `Ids.ok`를 부르게 해요. 공통이 대여를 아는 `Latest`는 대여로 돌려보내요. 그러면 `OPEN` 없이 통과해요.

**그래도 남는 위험**: 오래된 코드를 옮기는 중에는 `OPEN`이 정말 필요할 때가 있어요. 공식 문서도 **기존 코드를 조금씩 옮길 때를 위한 것**이고, 다 옮긴 프로그램에 남아 있으면 모듈을 잘못 나눈 신호라고 적어요. 붙일 때 **뗄 날짜와 담당**을 함께 적어요.

> [!note]- 더 깊이: Spring Modulith가 못 보는 것은 무엇인가요?
> 자바 타입 사이의 의존만 봐요. 그래서 다음은 못 봐요. 보상의 SQL이 대여의 표를 읽는 것([[SA-1부_처음_만나는_아키텍처와_변경_비용#^sa-02|02장]]), 문자열로 적은 클래스 이름, HTTP로 자기 자신을 부르는 것, 같은 캐시 열쇠를 쓰는 것이에요. 표의 소유는 [[SA-7부_영속성과_트랜잭션의_경계#^sa-24|24장]]에서 DB 권한으로 막아요. 모듈 사이의 이벤트를 저장해 다시 보내는 기능도 있는데 [[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-33|33장]]에서 직접 만든 것과 견줘요.

### 무엇을 고를까요

| 상황 | 고를 것 | 까닭 |
|---|---|---|
| 새로 시작하는 스프링 부트 프로그램 | 폴더 규칙 그대로, `verify()` 시험 하나 | 표시 없이 바로 지켜져요 |
| 문이 많아져 누가 무엇을 쓰는지 흐려짐 | 이름 붙인 문과 허락 목록 | 의존이 글로 남아요 |
| 스프링이 아니거나 규칙이 특별함 | ArchUnit으로 직접 | 원하는 규칙을 자바로 적어요 |
| 여기저기 얽힌 오래된 코드 | `OPEN`으로 시작해 하나씩 닫기 | 처음부터 다 막으면 아무도 안 켜요 |

```mermaid
flowchart LR
    A["코드를 고침"] --> B["verify 시험"] -->|"통과"| C["합치기"]
    B -->|"어김"| D["문을 쓰거나<br>책임을 옮김"]
```

화살표는 **일의 차례**예요. 이 시험은 사람이 떠올려 돌리는 것이 아니라 합치기 전에 늘 돌아야 해요([[SA-13부_아키텍처_검증과_운영_증거#^sa-48|48장]]).

> [!example] 실무에서 만나면
> 오래된 프로젝트에 처음 켜면 어김이 수백 건 나와요. 이때 규칙을 끄지 말고 **지금 있는 어김의 수를 적어 두고 더 늘지 않게** 하세요. 새 어김만 막아도 석 달 뒤에는 모양이 달라져요. ArchUnit에는 지금의 어김을 얼려 두는 `FreezingArchRule`이 있어요.

### 한 장으로 정리하면

| 질문 | Spring Modulith의 모듈 검사 |
|---|---|
| **나온 배경** | 폴더로 나눈 경계를 자바가 지켜 주지 않아서 |
| **푸는 문제** | 속의 사용과 순환을 합치기 전에 알기 |
| **움직이는 방법** | 시작 패키지 바로 아래를 모듈로 읽고, 바이트코드의 의존을 모아 견줘요 |
| **장점** | 설정이 거의 없고 속까지 봐요 |
| **단점과 한계** | 시험을 돌려야 알고, SQL과 문자열은 못 봐요 |
| **맞는 때** | 배포 하나인 스프링 부트 업무 프로그램 |
| **맞지 않는 때** | 업무가 하나뿐인 작은 서비스 |
| **대안과 맞바꿈** | 빌드 모듈. 더 빨리 알지만 속은 못 막아요 |

### 스스로 확인하기

**핵심 세 문장**

1. 시작 패키지 바로 아래가 모듈이고, 거기에 바로 놓인 `public`이 문이에요.
2. 허락 목록은 적은 만큼만 검사해요.
3. `OPEN`은 속 보기와 순환을 함께 눈감아 줘요.

**직접 풀어 보기**: 대여의 `events` 패키지에 `@NamedInterface`를 붙이지 않고 통과시키는 방법을 하나 더 찾아보세요. 다른 업무로 연습하려면 [[SA_연습문제#^ex-22|연습문제 22]], 답은 [[SA_연습문제_해설#^sol-22|해설 22]].

**면접 질문**: "모듈의 경계를 어떻게 지키십니까?" 꼬리 질문까지 [[SA_면접_질문#^iv-22|면접 질문 22]]에 있어요.

**이 장의 실습**: [[SA_실습_과제와_기록#^g01|G01]]에서 정상 구조를 검증하고, [[SA_실습_과제와_기록#^g02|G02]]에서 보상이 대여의 속을 쓰게 만들어요.

**다음 장으로**: 검사가 "순환이 있어요"라고 알려 줬어요. 표시로 감추지 않으려면 어디를 바꿔야 할까요?

### 출처

- [Spring Modulith 2.1 문서, Fundamentals](https://docs.spring.io/spring-modulith/reference/fundamentals.html): 모듈로 읽는 패키지, 이름 붙인 문, 허락 목록, `OPEN`의 뜻과 쓰임새
- [Spring Modulith 2.1 문서, Verification](https://docs.spring.io/spring-modulith/reference/verification.html): 검사하는 세 가지
- [Spring Modulith 2.1.3 소스, ApplicationModules](https://github.com/spring-projects/spring-modulith/blob/2.1.3/spring-modulith-core/src/main/java/org/springframework/modulith/core/ApplicationModules.java): 순환을 셀 때 열린 모듈을 빼는 부분
- [ArchUnit User Guide](https://www.archunit.org/userguide/html/000_Index.html): 지금의 어김을 얼려 두는 규칙
- 실행한 것: `ch22.Modules`(Spring Modulith 2.1.3), 기준 시험 `ArchitectureTest` 4건. **증거의 수준**: 문의 목록과 어김은 로컬 실험, 보상에게 명령을 허락할지는 업무가 정할 것. 확인한 날 2026-12-25

---

## 23장. 순환 의존이 발견되면 어디를 바꿀까? ^sa-23

**먼저 알면 좋은 것**: [[SA-1부_처음_만나는_아키텍처와_변경_비용#^sa-02|02장]]의 결합과 [[SA-2부_책임과_의존성을_코드에서_읽는_법#^sa-06|06장]]의 의존 역전 · 이전 [[SA-6부_모듈형_모놀리스와_Spring_Modulith#^sa-22|22장]] · 다음 [[SA-7부_영속성과_트랜잭션의_경계#^sa-24|24장]]

### 먼저 답부터

**먼저 "이 일은 누구의 일인가요?"를 물어요. 순환은 대개 일이 엉뚱한 쪽에 있다는 신호예요. 일을 옮겨도 안 풀리면 약속을 뒤집거나, 둘을 부르는 곳을 따로 두거나, 이벤트로 알리거나, 늘 함께 바뀐다면 합쳐요. 이벤트는 만능이 아니에요.**

![[sa-23-1_다섯_가지_풀이.svg]]

- **순환 의존**은 두 모듈이 서로의 이름을 아는 거예요. 하나만 떼어 바꾸거나 시험할 수 없어요.
- 소스의 순환을 풀어도 **실행할 때의 기다림**은 남을 수 있어요.
- 이벤트를 쓰면 소스에서 **누가 듣는지**가 안 보여요. 그것도 값이에요.

### 먼저 예상해 보세요

> 반납 화면에 "300점 적립"을 보여 주려고 대여가 보상을 불러요. 보상은 반납 시각이 필요해서 대여를 불러요. 모듈 검사가 순환을 알려 줬어요. 팀은 "이벤트로 바꾸면 되죠"라고 해요. 이벤트로 바꾼 뒤 보상이 고장 나면 반납은 될까요?

**업무에 물어볼 것**: 보상이 고장 났을 때 반납을 받아야 하나요? 화면에 포인트가 **바로** 보여야 하나요, "곧 적립돼요"도 괜찮나요?

**이번 장에서 바뀌는 것**: 의존의 방향, 화면의 말, 고장 났을 때의 결과까지예요. 방법마다 바뀌는 것이 달라요.

### 서로 알면 따로 못 움직여요

**서로 아는 두 모듈** (`ch23/cycle/rental`과 `ch23/cycle/rewards`)

```java src=cycle/CloseRental#rental
/** 반납하고, 화면에 보여 줄 포인트까지 물어봐요. */
public class CloseRental {
    public final Map<String, Instant> closed = new HashMap<>();
    public Points points;                          // 대여가 보상을 알아요

    public String close(String id, Instant at) {
        closed.put(id, at);
        return points.pay(id) + "점";
    }
}
```

```java src=cycle/Points#rewards
public class Points {
    public CloseRental rentals;                    // 보상도 대여를 알아요
    public Runnable outage = () -> { };

    public int pay(String id) {
        outage.run();
        return ch23.Policy.points(rentals.closed.get(id));
    }
}
```

```mermaid
flowchart LR
    A["대여"] -->|"포인트를 물어요"| B["보상"]
    B -->|"반납 시각을 물어요"| A
```

화살표는 **이름을 아는 방향**이에요. 대여를 시험하려면 보상이 필요하고, 보상을 시험하려면 대여가 필요해요. 셋째 모듈이 끼면 하나를 고칠 때 셋을 함께 봐야 해요.

**정확히 말하면** 로버트 마틴의 **비순환 의존 원칙**은 "패키지의 의존 그래프에 순환이 없어야 한다"예요. 푸는 방법으로는 의존을 뒤집는 것과, 함께 쓰는 것을 새 패키지로 떼는 것을 들어요. 이 책은 그 앞에 **일을 옮기기**를, 뒤에 **합치기**를 더 놓았어요.

### 다섯 방법을 모두 만들어 봤어요

```text out=java/Untie part=1
방법                모듈이 아는 것                          순환
순환 그대로         rental→rewards, rewards→rental          있음
맡은 일 옮기기      rewards→rental                          없음
약속 뒤집기         rewards→rental                          없음
중재자 두기         receipt→rental, receipt→rewards         없음
이벤트 알리기       rewards→rental                          없음
한 모듈로 합치기    모듈 하나                               없음
```

다섯 방법 모두 순환이 없어졌어요. 여기까지만 보면 무엇을 골라도 같아 보여요. 그래서 보상을 **일부러 고장 내고** 반납해 봤어요.

```text out=java/Untie part=2
방법                평소의 화면             보상이 고장 나면
순환 그대로         300점                   반납 화면도 오류
맡은 일 옮기기      보상 화면에서 300점     반납됨, 포인트 칸 없음
약속 뒤집기         300점                   반납 화면도 오류
중재자 두기         300점                   반납됨, 잠시 뒤 표시
이벤트 알리기       적립 예정               반납 화면도 오류
한 모듈로 합치기    300점                   반납 화면도 오류
```

![[sa-23-2_화면과_고장.svg]]

순환은 똑같이 풀렸는데 이용자가 겪는 일은 달라요.

| 방법 | 얻는 것 | 치르는 값 |
|---|---|---|
| **맡은 일 옮기기** | 대여가 보상을 아예 몰라요 | 화면이 두 곳에 물어봐요 |
| **약속 뒤집기** | 화면이 그대로예요 | 기다림도 그대로예요. 보상이 멈추면 반납도 멈춰요 |
| **중재자 두기** | 고장 났을 때의 말을 한곳에서 정해요 | 모듈이 하나 늘어요 |
| **이벤트 알리기** | 듣는 쪽이 늘어도 대여를 안 고쳐요 | 화면의 답이 늦고, 흐름이 소스에 안 보여요 |
| **합치기** | 함께 바뀌는 것이 한곳에 있어요 | 둘 사이의 경계가 없어져요 |

### 일부러 깨 봐요: 이벤트로 바꿨는데 반납이 실패했어요

예상 질문의 답이에요. 스프링의 이벤트로 바꿨어요.

**알리는 쪽** (`ch23/event/rental/CloseRental.java`)

```java src=event/CloseRental#publish
public class CloseRental {
    public final Map<String, Instant> closed = new HashMap<>();
    private final ApplicationEventPublisher events;
    public CloseRental(ApplicationEventPublisher e) { events = e; }

    public String close(String id, Instant at) {
        closed.put(id, at);
        events.publishEvent(new RentalReturned(id, at));   // 누가 듣는지 몰라요
        return "적립 예정";
    }
}
```

**듣는 쪽** (`ch23/event/rewards/Points.java`)

```java src=event/Points#listen
public class Points {
    public Runnable outage = () -> { };
    public final Map<String, Integer> paid = new HashMap<>();
    public String thread;

    @EventListener
    void on(RentalReturned e) {
        thread = Thread.currentThread().getName();
        outage.run();
        paid.put(e.rentalId(), ch23.Policy.points(e.at()));
    }
}
```

`CloseRental`의 소스에는 보상의 이름이 한 번도 안 나와요. 그런데 보상이 고장 나자 반납 화면도 오류였어요.

```text out=java/Untie part=3
이벤트를 알린 스레드 main, 보상이 들은 스레드 main
```

![[sa-23-3_이벤트도_기다려요.svg]]

**원인**: 스프링의 이벤트는 기본으로 **같은 스레드에서 차례로** 전달돼요. `publishEvent`는 듣는 쪽이 모두 끝나야 돌아와요. 듣는 쪽이 던진 예외도 그대로 돌아와요. 이름만 숨겼지 여전히 함께 움직인 거예요.

**고친 뒤**: 업무가 "보상이 고장 나도 반납은 받는다"고 정했다면 두 길이 있어요. 화면이 바로 답을 원하면 **중재자**가 실패를 받아 "잠시 뒤 표시"라고 말해요.

**둘을 부르는 한 곳** (`ch23/mediator/receipt/ReturnScreen.java`)

```java src=receipt/ReturnScreen#mediator
/** 둘을 모두 아는 곳은 여기 하나. 대여와 보상은 서로 몰라요. */
public record ReturnScreen(CloseRental rentals, Points points) {
    public String close(String id, Instant at) {
        var closed = rentals.close(id, at);
        try {
            return points.pay(id, closed) + "점";
        } catch (RuntimeException e) {
            return "잠시 뒤 표시";              // 반납은 이미 끝났어요
        }
    }
}
```

나중에 적립돼도 괜찮으면 **반납이 커밋된 뒤에** 따로 전달해요. 그러려면 "보낼 일"을 적어 둬야 잃어버리지 않아요. 기준 코드의 `outbox`와 `Relay`가 이 방법이고 [[SA-9부_이벤트_기반_아키텍처와_전달_보장#^sa-33|33장]]에서 자세히 봐요.

**그래도 남는 위험**: 중재자가 실패를 삼키면 **포인트가 정말 적립됐는지** 아무도 모를 수 있어요. "잠시 뒤"라고 말했으면 나중에 채워 넣는 일까지 있어야 해요.

> [!note]- 더 깊이: 이벤트의 숨은 값, 따라가기
> 직접 부르면 편집기에서 "정의로 가기"를 누르면 돼요. 이벤트는 누가 듣는지 찾아야 해요. 듣는 쪽이 다시 이벤트를 알리면 반납 하나가 어디까지 가는지 소스만 봐서는 알기 어려워요. 그래서 이벤트를 쓰면 **듣는 쪽의 목록**과 **전체 흐름을 잇는 번호**를 남기는 일이 함께 따라와요([[SA-13부_아키텍처_검증과_운영_증거#^sa-51|51장]]). 모듈 두 개, 듣는 쪽 하나라면 이 값이 얻는 것보다 클 때가 많아요.

### 무엇을 고를까요

차례로 물어보세요.

| 질문 | "네"라면 |
|---|---|
| 한쪽이 맡은 일이 사실은 다른 쪽의 일인가요? | 일을 옮겨요 |
| 부탁이 바뀔 때마다 둘이 늘 함께 바뀌나요? | 합쳐요 |
| 화면 하나가 둘의 답을 모아야 하나요? | 중재자를 둬요 |
| 바로 답이 필요하고 둘이 함께 실패해도 되나요? | 약속을 뒤집어요 |
| 나중에 해도 되고 듣는 쪽이 늘어날까요? | 이벤트로 알려요 |

반납과 보상은 "보상이 고장 나도 반납은 받는다"가 업무의 답이라면 **이벤트(저장해 두고 나중에)** 와 화면의 "적립 예정"이 맞아요. 회원과 회원 등급처럼 늘 함께 바뀌는 것이라면 합치는 쪽이 이겨요.

> [!example] 실무에서 만나면
> 순환을 발견하면 먼저 **어떤 메서드 하나가 고리를 만드는지** 찾으세요. 모듈 두 개가 메서드 서른 개로 얽혀 보여도, 거꾸로 가는 선은 한두 개인 때가 많아요. 그 선이 하는 일을 한 문장으로 적어 보면 "누구의 일인지"가 보여요.

### 한 장으로 정리하면

| 질문 | 순환 풀기 |
|---|---|
| **나온 배경** | 서로 필요한 것을 바로 부르다가 두 모듈이 붙어 버려서 |
| **푸는 문제** | 하나만 바꾸고, 시험하고, 나중에 떼어 낼 수 있게 하기 |
| **움직이는 방법** | 거꾸로 가는 선 하나를 찾아 일, 약속, 부르는 곳, 때를 바꿔요 |
| **장점** | 만들고 이해하는 차례가 생겨요 |
| **단점과 한계** | 실행할 때의 기다림은 따로 풀어야 해요 |
| **맞는 때** | 두 모듈이 다른 까닭으로 바뀔 때 |
| **맞지 않는 때** | 늘 함께 바뀌는 둘. 합치는 것이 답이에요 |
| **대안과 맞바꿈** | 당분간 두고 수를 세기. 급하지 않지만 더 얽히지 않게 막아요 |

### 스스로 확인하기

**핵심 세 문장**

1. 순환은 일이 엉뚱한 쪽에 있다는 신호일 때가 많아요.
2. 이름을 숨겨도 함께 기다리면 함께 고장 나요.
3. 늘 함께 바뀌는 둘은 합치는 것이 푸는 방법이에요.

**직접 풀어 보기**: 보상이 등급을 올리면 대여의 무료 시간이 늘어나요. 대여는 보상의 등급을, 보상은 대여의 이용 횟수를 알아야 해요. 다섯 방법 가운데 무엇을 고르고, 업무에 무엇을 물어볼까요? 다른 업무로 연습하려면 [[SA_연습문제#^ex-23|연습문제 23]], 답은 [[SA_연습문제_해설#^sol-23|해설 23]].

**면접 질문**: "모듈 사이에 순환이 생겼습니다. 어떻게 푸시겠습니까?" 꼬리 질문까지 [[SA_면접_질문#^iv-23|면접 질문 23]]에 있어요.

**이 장의 실습**: [[SA_실습_과제와_기록#^g02|G02]]의 어김을 다섯 방법 가운데 하나로 풀어 보세요.

**다음 장으로**: 자바의 의존은 모두 정리했어요. 그런데 보상의 SQL이 대여의 표를 직접 읽는다면, 모듈은 정말 나뉜 걸까요?

### 출처

- [Robert C. Martin, Granularity](https://staff.cs.utu.fi/~jounsmed/doos_06/material/Granularity.pdf): 비순환 의존 원칙과 순환을 끊는 두 방법. 《The C++ Report》의 연재 글이에요
- [Spring Framework 7.0 문서, Standard and Custom Events](https://docs.spring.io/spring-framework/reference/core/beans/context-introduction.html#context-functionality-events): 듣는 쪽은 기본으로 동기로 받고, 알리는 쪽은 모두 끝날 때까지 기다린다는 설명
- [Spring Modulith 2.1 문서, Working with Application Events](https://docs.spring.io/spring-modulith/reference/events.html): 모듈 사이의 이벤트를 권하는 까닭
- 실행한 것: `ch23.Untie`(스프링 7.0의 진짜 이벤트, Spring Modulith 2.1.3의 순환 검사). **증거의 수준**: 의존과 화면, 고장 결과는 로컬 실험, 보상이 고장 났을 때 반납을 받을지는 업무가 정할 것. 확인한 날 2026-12-25
