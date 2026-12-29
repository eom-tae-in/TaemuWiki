---
tags: [spring, database]
---
# 3부. 정확한 엔티티와 키 설계 ^part-3

이전: [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태|2부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-4부_관계의_주인과_변경_전파|4부]]

> [!abstract] 3부에서 할 수 있게 되는 일
> 2부까지는 이미 만들어진 `Station`을 썼어요. 이제 그 클래스를 **직접 설계해요**. 클래스에 무엇을 두고 무엇을 두지 않을지, 키를 누가 정할지, 두 값을 언제 "같다"고 할지, 돈과 시간을 어떤 타입으로 옮길지 정해요. 여기서 잘못 정한 것은 데이터가 쌓인 뒤에 고치기가 아주 어려워요.
>
> 먼저 알아야 할 것: [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-05|05장]]의 `persist`와 `merge`, [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]]의 flush와 변경 감지

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[JPA-3부_정확한_엔티티와_키_설계#^jpa-08\|08장]] | 좋은 엔티티는 테이블을 그대로 복사하면 될까? | 규칙을 어디에 둘지 정하고, 어느 시점에 걸리는지 말해요 |
| [[JPA-3부_정확한_엔티티와_키_설계#^jpa-09\|09장]] | ID를 언제 알게 되며 왜 성능에 영향을 줄까? | 키 전략마다 나갈 SQL을 예측해요 |
| [[JPA-3부_정확한_엔티티와_키_설계#^jpa-10\|10장]] | A 지역 S1과 B 지역 S1을 어떻게 구분할까? | 복합키와 `equals`를 안전하게 만들어요 |
| [[JPA-3부_정확한_엔티티와_키_설계#^jpa-11\|11장]] | 돈과 시간, 코드값, 주소를 어떻게 옮길까? | 0과 모름, 순간과 날짜를 섞지 않아요 |

---

## 08장. 좋은 엔티티는 테이블을 그대로 복사하면 될까? ^jpa-08

### 먼저 답부터

**엔티티는 표의 사본이 아니라, 규칙을 지키면서 상태를 바꾸는 객체예요.**

![[jpa-08-1_규칙이_걸리는_자리.svg]]

- 값을 바꾸는 길은 setter가 아니라 **뜻이 있는 메서드** 몇 개로 좁혀요.
- 규칙은 적은 곳마다 **걸리는 때가 달라요**. 중요한 규칙은 알맞은 두 곳에 둬요.
- 다른 프로그램의 SQL까지 막는 것은 **DB 제약뿐이에요**.

### 어떤 일이 있었나요

> 표를 보고 열마다 필드를 만들고 getter와 setter를 자동으로 붙였어요. 잘 돌아가요. 그런데 어느 날 **이름이 빈 대여소**가 저장돼 있어요. "이름은 비우면 안 돼요"라는 규칙은 어디에 적어야 했을까요?

이 장을 마치면 같은 규칙을 메서드, Bean Validation, 매핑, DB 제약 중 어디에 둘지 정하고, 각각 **언제** 걸리는지 말할 수 있어요.

먼저 알면 좋은 것: flush가 일어나는 때([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]])

### 눈으로 따라가기: 같은 규칙도 적은 곳에 따라 늦게 실패해요

#### 실행 직전: INSERT가 DB까지 가는 것은 어느 경우일까요?

"카페 이름은 비우면 안 돼요"를 엔티티 메서드, 매핑, Bean Validation, DB의 `NOT NULL`에 적고, 하나씩만 켜서 규칙을 어긴 값을 넣어요. **Bean Validation은** `@NotBlank` 같은 표시로 값을 검사하는 자바 표준이에요.

**코드: 한 클래스에 적은 세 곳의 규칙**

```java src=Ch08EntityTest#checked
@Entity(name = "Cafe") static class Cafe {
    @Id Long id;
    @NotBlank @Size(max = 10)   // Bean Validation: 저장 직전에 검사해요
    @Column(nullable = false, length = 10)  // 매핑: DDL을 만들 때 쓰는 정보예요
    String name;
    Cafe() {}
    Cafe(Long id, String name) { this.id = id; this.name = name; }
    void rename(String name) {                  // 메서드: 부르는 즉시 검사해요
        if (name == null || name.isBlank())
            throw new IllegalArgumentException("이름은 비울 수 없어요");
        this.name = name;
    }
}
```

#### 실행 직후: DB까지 간 것은 DB 제약 하나예요

![[jpa-08-4_실패하는_때가_달라요.svg]]

| 규칙을 적은 곳 | `INSERT`가 DB에 갔나 | 피해 갈 수 있는 길 |
|---|---|---|
| 엔티티 메서드 | 아니요 | 필드를 직접 바꾸는 코드 |
| 매핑의 `nullable = false` | 아니요 | JPQL 벌크 수정, 네이티브 SQL |
| Bean Validation (`@NotBlank`) | 아니요 | JPQL 벌크 수정, 네이티브 SQL |
| DB 제약 (`NOT NULL`, `CHECK`) | **네, 1번** | 없어요 |

**`persist`가 성공했다고 검증이 끝난 것이 아니에요.** Bean Validation의 예외는 flush할 때 나요. 서비스 메서드가 끝난 뒤 커밋하면서 날 수도 있어서, `persist`를 감싼 `try-catch`로는 잡히지 않아요.

**정확히 말하면** 매핑의 `nullable`을 `persist`에서 확인하는 것은 표준이 아니라 Hibernate의 `hibernate.check_nullability` 설정이에요. `null`만 보고, 문서에 따르면 Bean Validation이 함께 있으면 기본으로 꺼져요. 이 실험은 검증을 꺼 두어서 켜진 상태였어요. 있으면 고맙지만 기대하고 설계하지는 마세요.

> [!quote]- 실행 기록 원본: 네 곳에서 실패한 때와 예외
> ```text out=08-checks
> 메서드 안:        SQL 0번, IllegalArgumentException
> Bean Validation:  persist는 통과했어요 (아직 검사 전)
>                     flush에서 INSERT 0번, ConstraintViolationException: Validation failed for classes [pebble.variants.Ch08EntityTest$Cafe] during persist time for groups [jakarta.validation.groups.Default, ]
> 매핑 nullable:    INSERT 0번, PropertyValueException: not-null property references a null or transient value for entity pebble.variants.Ch08EntityTest$Cafe.name
> DB 제약:          INSERT 1번, SQLIntegrityConstraintViolationException: Column 'name' cannot be null
> ```

### 엔티티, 값 타입, DTO는 바뀌는 이유가 달라요

| | 엔티티 | 값 타입 | DTO |
|---|---|---|---|
| 예 | `Station`, `Rental` | `StationId`, 주소, 금액 | `StationResponse`, 이름 변경 요청 |
| 무엇으로 구분하나 | **식별자**. 이름이 바뀌어도 같은 대여소예요 | **값**. 값이 같으면 같은 것이에요 | 구분할 일이 없어요. 옮기고 버려요 |
| 수명 | 저장되고 조회되고 바뀌어요 | 주인 엔티티와 함께해요 | 요청 하나, 응답 하나 |
| 누가 지켜보나 | 영속성 컨텍스트 | 주인을 통해서 | 아무도 |
| 바꾸는 이유 | 업무가 바뀔 때 | 주인의 값이 바뀔 때 | 화면이나 API가 바뀔 때 |

**DTO(Data Transfer Object)는** 층과 층 사이로 값을 나르는 봉투예요. 엔티티를 그대로 응답으로 내보내면 화면 하나를 고치려고 엔티티를 바꾸게 되고, 엔티티를 고쳤더니 API가 바뀌기도 해요. 바뀌는 이유가 다르면 클래스를 나눠요. 실제 API에서는 [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-29|29장]]에서 나눠 봐요.

### 값을 바꾸는 길을 메서드로 좁혀요

![[jpa-08-2_따로_바꾸면_어긋나요.svg]]

`rental` 표의 `CHECK`는 "반납했으면 요금이 있어야 한다"예요. 규칙이 메서드 안에 있으면 부르는 쪽은 둘을 함께 바꿔야 한다는 것을 몰라도 돼요.

**코드: 상태와 요금을 한 번에 바꾸는 `close`**

```java src=Rental#close
/** 반납해요. 요금이 0원이어도 반납은 반납이에요. */
public void close(int feeKrw) {
    if (rideState == RideState.CLOSED)
        throw new IllegalStateException("이미 반납했어요");
    if (feeKrw < 0) throw new IllegalArgumentException("요금은 0원 이상이에요");
    this.rideState = RideState.CLOSED;
    this.feeKrw = feeKrw;
}
```

대여소도 같아요. 이름을 바꾸는 길은 `rename` 하나이고, 생성자도 `rename`을 불러서 처음부터 규칙을 지켜요. `id`를 바꾸는 메서드는 아예 없어요. 저장된 엔티티의 기본키를 바꾸면 어떻게 될지 표준이 정해 두지 않았어요.

> [!note]- 더 깊이: 우리의 대여소 엔티티
> ```java src=Station#station
> @Entity
> @Table(name = "station")
> public class Station {
> 
>     @EmbeddedId
>     private StationId id;
> 
>     @Column(name = "name_ko", length = 40, nullable = false)
>     private String nameKo;
> 
>     protected Station() {}            // JPA가 써요. 우리 코드는 아래 생성자를 써요
> 
>     public Station(StationId id, String nameKo) {
>         this.id = id;
>         rename(nameKo);
>     }
> ```
>
> **이름을 바꾸는 하나뿐인 길**
>
> ```java src=Station#rename
> /** 이름을 바꿔요. 여기에는 SQL도, 저장소 호출도 없어요. 필드 하나를 바꿀 뿐이에요. */
> public void rename(String newName) {
>     if (newName == null || newName.isBlank()) {
>         throw new IllegalArgumentException("대여소 이름은 비워 둘 수 없어요");
>     }
>     this.nameKo = newName;
> }
> ```

### 기본 생성자가 없으면 저장은 되고 조회에서 실패해요

JPA는 조회한 행으로 객체를 만들 때 **인자 없는 생성자**를 먼저 부르고, 그다음 필드를 채워요. 저장할 때는 우리가 만든 객체를 쓰니까 이 생성자가 필요 없어요.

**결과: 기본 생성자를 뺀 엔티티**

```text out=08-constructor
저장: 성공
조회: InstantiationException: No default constructor for entity 'pebble.variants.Ch08EntityTest$NoDefault'
```

배포하고 나서 처음 조회할 때 터지는 실수라서, 저장만 확인하는 테스트로는 잡지 못해요. 우리 코드가 실수로 빈 객체를 만들지 못하게 `public` 대신 `protected`로 좁혀 둬요.

**정확히 말하면** 표준은 엔티티가 `public`이나 `protected`인 인자 없는 생성자를 갖고, `final`이 아니며, enum, record, 인터페이스가 아닌 클래스여야 한다고 정해요.

> [!note]- 더 깊이: `final`과 record가 안 되는 이유
> `final`이면 지연 로딩에 쓰는 **하위 클래스**를 만들 수 없어요([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20|20장]]). record는 값을 바꿀 수 없어서 변경 감지와 맞지 않아요. 대신 값 타입이나 DTO로는 아주 좋아요.

### getter로 읽게 하면 읽기만 해도 UPDATE가 나갈 수 있어요

JPA가 값을 꺼내는 방법은 **`@Id`를 어디에 붙였는지**로 정해져요. 필드에 붙이면 필드 접근, getter에 붙이면 프로퍼티 접근이에요. 두 엔티티 모두 `getName()`이 앞뒤 공백을 지우고, 조회만 했어요.

![[jpa-08-3_읽기만_했는데_UPDATE.svg]]

flush할 때 Hibernate가 "지금 값"을 물어보려고 `getName()`을 불렀고, 처음 읽어 둔 스냅샷과 달라서 바뀐 것으로 판단했어요. 이 교재는 **필드 접근**을 써요. getter를 화면에 맞게 다듬어도 저장에 영향이 없고, 필요한 getter만 만들어도 돼요.

> [!note]- 더 깊이: 두 엔티티의 코드
> ```java src=Ch08EntityTest#access
> // @Id가 필드에 있어요 → 필드 접근
> @Entity(name = "FieldStop") static class FieldStop {
>     @Id Long id;
>     String name;
>     public String getName() { return name.strip(); }  // 보여 줄 때만 다듬어요
> }
> 
> // @Id가 getter에 있어요 → 프로퍼티 접근
> @Entity(name = "GetterStop") static class GetterStop {
>     private Long id;
>     private String name;
>     @Id public Long getId() { return id; }
>     public void setId(Long id) { this.id = id; }
>     // Hibernate도 이 getter로 값을 읽어요
>     public String getName() {
>         return name.strip();
>     }
>     public void setName(String name) { this.name = name; }
> }
> ```

> [!quote]- 실행 기록 원본: 읽기만 했을 때의 SQL
> ```text out=08-access
> 필드 접근:     읽기만 했는데 UPDATE 0번
> 프로퍼티 접근: 읽기만 했는데 UPDATE 1번
>  1  select gs1_0.id,gs1_0.name from GetterStop gs1_0 where gs1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  update GetterStop set name=? where id=?
>       바인딩 가람역 | 1  → 바뀐 행 1
>  3  [commit]
> ```

### `@Column`의 길이는 저장하기 전에 검사하지 않아요

`@Column(length = 40, nullable = false)`는 **표를 만들 때 쓰는 정보**예요. 표를 SQL 파일(Flyway)로 따로 만들면 실제 표와 어긋날 수 있어요. 시작할 때 둘을 비교하는 `ddl-auto: validate`도 다 잡지는 못해요.

| 어긋난 것 | `validate`의 결과 |
|---|---|
| 표는 `varchar(10)`, 엔티티는 `length = 40` | **통과**. 저장할 때 `Data too long` |
| 표는 `NULL` 허용, 엔티티는 `nullable = false` | **통과** |
| 열 이름이 다름 | 시작할 때 실패 |

`validate`는 **열이 있는지와 타입의 종류**만 봐요. 켜 두되, 표가 정말 맞는지는 실제로 저장하는 테스트로 확인해요([[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30|30장]], [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-31|31장]]).

> [!quote]- 실행 기록 원본: validate가 통과시킨 것과 막은 것
> ```text out=08-validate
> 표는 varchar(10)에 NULL 허용, 엔티티는 length=40에 nullable=false: 검사 통과
> 저장하면: MysqlDataTruncation: Data truncation: Data too long for column 'shop_name' at row 1
> 열 이름이 틀리면 시작할 때: SchemaManagementException: Schema validation: missing column [shopname] in table [shop]
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `station.setNameKo("")`처럼 setter를 모두 열어 둬요 | 아무도 빈 이름을 막지 않아요. 상태만 바꾸고 요금을 잊으면 커밋할 때 DB 오류로 돌아와요 | `rename`, `close(fee)`처럼 규칙이 든 메서드만 열어요 |
| 모든 규칙을 엔티티에 넣어요 | "같은 이름의 대여소가 이미 있는지"는 다른 행을 봐야 알 수 있어요 | DB의 유일 제약과 서비스에 둬요([[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]]) |
| Lombok의 `@Data`를 엔티티에 붙여요 | setter를 모두 열고, 모든 필드를 쓰는 `equals`, `hashCode`, `toString`을 만들어요. 연관된 객체까지 읽어 예상 못 한 `SELECT`가 나가거나 두 객체가 끝없이 서로를 불러요 | 필요한 getter만 만들고 `equals`는 직접 정해요([[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20\|20장]]) |

### 더 나은 선택

| 규칙 | 둘 곳 | 이유 |
|---|---|---|
| 요청의 모양 (필수 값, 글자 수) | 요청 DTO의 Bean Validation | 업무를 시작하기 전에 친절한 오류로 돌려줘요 |
| 상태가 바뀌는 순서와 조합 | 엔티티 메서드 | 규칙과 값이 한곳에 있어요 |
| 절대 깨지면 안 되는 것 (NULL, 범위, 유일성) | DB 제약 **그리고** 위의 한 곳 | 다른 프로그램과 동시 요청까지 막는 것은 DB뿐이에요 |
| 여러 행을 봐야 아는 것 | 서비스와 DB 제약 | 엔티티 하나로는 알 수 없어요 |

엔티티에 메서드를 두는 방식에도 비용이 있어요. 보여 주기만 하는 통계 화면까지 엔티티로 만들면 필요 없는 규칙과 필드를 끌고 다녀요. 그런 곳은 DTO로 바로 읽어요([[JPA-5부_조회를_설계하는_도구#^jpa-18|18장]]).

### 스스로 확인하기

**직접 바꿔 볼 과제**: `GetterStop`의 `strip()`을 getter에서 빼고 setter로 옮기면, 읽기만 했을 때 `UPDATE`는 몇 번 나갈까요? [[JPA_연습문제#^ex-08|연습문제 08]] · [[JPA_연습문제_해설#^sol-08|해설 08]]

**면접 질문**: "엔티티에 setter를 두지 않는 이유가 무엇인가요?"
- 꼬리 질문: `@NotNull`, `@Column(nullable = false)`, DB의 `NOT NULL`은 각각 언제 검사하나요?
- 꼬리 질문: 엔티티를 그대로 API 응답으로 쓰면 무엇이 문제인가요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-08|면접 질문 08]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 엔티티는 식별자로 구분되고, 뜻이 있는 메서드로만 상태를 바꿔요.
2. `@Column`의 길이와 `nullable`은 표를 만들 때 쓰는 정보이고, `validate`는 그 차이를 다 잡지 못해요.
3. 규칙마다 걸리는 때가 달라요. 마지막 방어선은 언제나 DB 제약이에요.

**다음 장으로 넘어갈 기준**: 업무 규칙 하나를 골라 어디에 적을지, 어겼을 때 어떤 예외가 언제 나는지 설명할 수 있으면 돼요.

### 출처

- 엔티티 클래스의 조건: [Jakarta Persistence 3.2 명세 2.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a18), 접근 방식은 [2.3.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#default-access-type)
- Bean Validation이 걸리는 시점(저장 전, 수정 전이 기본이고 삭제 전은 아님): [같은 명세 3.7.1.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2380)
- `hibernate.check_nullability`의 기본값: [Hibernate 7.4 사용자 안내서 설정 목록](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.check_nullability)
- 직접 실행: `Ch08EntityTest` 4개 테스트. `validate`가 길이와 NULL 허용 여부를 보지 않는다는 것은 Hibernate 7.4.15에서 관찰한 결과예요

---

## 09장. ID를 언제 알게 되며 왜 성능에 영향을 줄까? ^jpa-09

### 먼저 답부터

**`persist`하는 순간 키가 필요해요. 넣어 봐야 키를 아는 방식이면 그 자리에서 `INSERT`를 보내야 해서 모을 수 없어요.**

![[jpa-09-1_키를_아는_순간.svg]]

- 영속성 컨텍스트는 "키 → 객체" 목록이라서 **키 없이는 등록할 수 없어요**.
- `SEQUENCE`는 번호를 여러 개씩 미리 받아 와요. **MySQL에는 없어요**.
- `AUTO`가 무엇을 골랐는지는 **실제 SQL로 확인해요**.

### 어떤 일이 있었나요

> 결제 시도 1만 건을 넣는데 배치 크기를 50으로 정해도 **빨라지지 않아요**. 설정은 분명히 켰는데요. 알고 보니 ID를 만드는 방법이 문제였어요. ID와 속도가 무슨 관계일까요?

이 장을 마치면 키를 만드는 방법마다 어떤 SQL이 몇 번 나가는지 예측하고, 내 DB에 맞는 방법을 고를 수 있어요.

먼저 알면 좋은 것: `persist`와 flush의 차이([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-05|05장]], [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06|06장]])

### 눈으로 따라가기: 다섯 건을 저장하면 IDENTITY만 다섯 번 가요

#### 실행 직전: DB를 몇 번 다녀올까요?

방법마다 새 엔티티 다섯 개를 `persist`하고 커밋해요. 배치 크기는 모두 50이에요. "INSERT 실행"은 JDBC의 실행 호출 수라서, 묶어 보내면 1번으로 세요.

#### 실행 직후: 배치 크기 50은 IDENTITY에 아무 효과가 없었어요

PostgreSQL에서 실행한 결과예요.

![[jpa-09-2_전략마다_다녀온_횟수.svg]]

나머지는 `INSERT`가 한 번에 묶였고, 번호를 얻으러 다녀온 횟수만 달라요. MySQL에서도 시퀀스를 뺀 결과는 같았어요.

**정확히 말하면** 여기서 "한 번"은 JDBC 호출 기준이에요. MySQL 드라이버는 기본 설정에서 묶음을 문장 하나씩 풀어 서버로 보내요. 실제로 줄이려면 드라이버 옵션이 더 필요해요([[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28|28장]]).

> [!quote]- 실행 기록 원본: 방법마다 INSERT를 실행한 횟수
> **PostgreSQL**
>
> ```text out=postgres/09-strategies
> 직접 정한 키: persist 5번 직후 INSERT 실행 0번, 커밋까지 INSERT 실행 1번, 번호를 얻는 SQL 0번
> IDENTITY: persist 5번 직후 INSERT 실행 5번, 커밋까지 INSERT 실행 5번, 번호를 얻는 SQL 0번
> SEQUENCE: persist 5번 직후 INSERT 실행 0번, 커밋까지 INSERT 실행 1번, 번호를 얻는 SQL 2번
> TABLE: persist 5번 직후 INSERT 실행 0번, 커밋까지 INSERT 실행 1번, 번호를 얻는 SQL 4번
> UUID: persist 5번 직후 INSERT 실행 0번, 커밋까지 INSERT 실행 1번, 번호를 얻는 SQL 0번
> ```
>
> **MySQL**
>
> ```text out=09-strategies
> 직접 정한 키: persist 5번 직후 INSERT 실행 0번, 커밋까지 INSERT 실행 1번, 번호를 얻는 SQL 0번
> IDENTITY: persist 5번 직후 INSERT 실행 5번, 커밋까지 INSERT 실행 5번, 번호를 얻는 SQL 0번
> TABLE: persist 5번 직후 INSERT 실행 0번, 커밋까지 INSERT 실행 1번, 번호를 얻는 SQL 4번
> UUID: persist 5번 직후 INSERT 실행 0번, 커밋까지 INSERT 실행 1번, 번호를 얻는 SQL 0번
> ```

### 키를 만드는 방법은 여섯 가지예요

| 방법 | 누가 정하나 | 키를 아는 때 | DB 조건 | 주의할 점 |
|---|---|---|---|---|
| 직접 정한 키 | 우리 코드 | `new` 할 때 | 없음 | `save`가 `merge`로 가요([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-05\|05장]]) |
| `IDENTITY` | DB의 자동 증가 열 | **`INSERT`가 끝난 뒤** | MySQL의 `AUTO_INCREMENT`, PostgreSQL의 `IDENTITY` | `INSERT`를 묶을 수 없어요 |
| `SEQUENCE` | DB의 시퀀스 | `INSERT` 전 | 시퀀스가 있는 DB. **MySQL에는 없어요** | 할당 크기를 DB와 맞춰야 해요 |
| `TABLE` | 번호표 역할을 하는 표 | `INSERT` 전 | 어디서나 | 번호표 행을 잠가서 줄을 세워요 |
| `UUID` | 애플리케이션 | `INSERT` 전 | 어디서나 | 키가 커지고, 무작위면 순서가 없어요 |
| `AUTO` | JPA 구현체가 골라요 | 고른 방법을 따라요 | 구현체와 DB마다 달라요 | **무엇을 골랐는지 확인해야 해요** |

**시퀀스는** 부를 때마다 다음 번호를 주는 DB의 번호 발급기예요. PostgreSQL과 Oracle에는 있고 MySQL 8.4에는 없어요. 그래서 이 장의 시퀀스 실험은 PostgreSQL에서만 실행했어요.

### SEQUENCE는 번호를 50개씩 받아 와요

![[jpa-09-3_번호를_묶음으로_받아요.svg]]

첫 호출이 두 번인 것은 시작 번호와 다음 구간의 끝을 알아내기 위해서예요.

**코드: 할당 크기를 정하는 줄**

```java src=Ch09IdTest#sequence
@Entity(name = "BySequence") static class BySequence {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "bySeq")
    @SequenceGenerator(name = "bySeq", sequenceName = "by_seq", allocationSize = 50)
    Long id;
}
```

`allocationSize`는 DB의 `INCREMENT BY`와 **같아야 해요.** DB는 1씩 증가하는데 코드는 50으로 알고 있으면, 여러 서버가 같은 번호를 나눠 주다가 키가 겹칠 수 있어요. 이미 있는 시퀀스에 연결할 때 가장 먼저 확인할 값이에요.

**정확히 말하면** Hibernate에는 이 차이를 시작할 때 검사하는 설정(`hibernate.id.sequence.increment_size_mismatch_strategy`)도 있어요.

> [!quote]- 실행 기록 원본: 두 트랜잭션이 보낸 SQL
> ```text out=postgres/09-sequence
> 1번째 트랜잭션: 받은 번호 [1, 2, 3]
>  1  select nextval('by_seq')
>       → 읽은 행 1
>  2  select nextval('by_seq')
>       → 읽은 행 1
>  3  insert into BySequence (id) values (?)
>       바인딩 1  → 바뀐 행 1
>  4  insert into BySequence (id) values (?)
>       바인딩 2  → 바뀐 행 1
>  5  insert into BySequence (id) values (?)
>       바인딩 3  → 바뀐 행 1
>  6  [commit]
> 
> 2번째 트랜잭션: 받은 번호 [4, 5, 6]
>  1  insert into BySequence (id) values (?)
>       바인딩 4  → 바뀐 행 1
>  2  insert into BySequence (id) values (?)
>       바인딩 5  → 바뀐 행 1
>  3  insert into BySequence (id) values (?)
>       바인딩 6  → 바뀐 행 1
>  4  [commit]
> ```

### AUTO는 DB에 따라 다른 것을 골라요

`@GeneratedValue`에 아무것도 적지 않으면 `AUTO`예요.

![[jpa-09-4_AUTO가_고른_것.svg]]

"MySQL에서 `AUTO`를 쓰면 `AUTO_INCREMENT`가 되겠지"라는 짐작은 이 버전의 Hibernate에서 **틀려요.** MySQL에는 시퀀스가 없어서 표로 흉내를 내고, 번호를 얻을 때마다 그 행을 잠근 뒤 따로 커밋까지 해요. 저장하는 요청이 많아지면 여기서 줄을 서요.

이 표는 우리가 만든 스키마에 없어요. Flyway로 표를 관리하는 프로젝트에서는 `validate`가 "표가 없다"며 시작을 막아요. 원하는 방법을 이름으로 적으세요.

> [!quote]- 실행 기록 원본: AUTO가 만든 것과 세 건을 저장할 때의 SQL
> **MySQL**
>
> ```text out=09-auto
> 만들어진 것
>   create table ByAuto (id bigint not null, primary key (id)) engine=InnoDB
>   create table ByAuto_SEQ (next_val bigint) engine=InnoDB
> 
> 세 건을 저장할 때
>  1  select next_val as id_val from ByAuto_SEQ for update
>       → 읽은 행 1
>  2  update ByAuto_SEQ set next_val= ? where next_val=?
>       바인딩 51 | 1  → 바뀐 행 1
>  3  [commit]
>  4  select next_val as id_val from ByAuto_SEQ for update
>       → 읽은 행 1
>  5  update ByAuto_SEQ set next_val= ? where next_val=?
>       바인딩 101 | 51  → 바뀐 행 1
>  6  [commit]
>  7  insert into ByAuto (id) values (?)
>       바인딩 1  → 바뀐 행 1
>  8  insert into ByAuto (id) values (?)
>       바인딩 2  → 바뀐 행 1
>  9  insert into ByAuto (id) values (?)
>       바인딩 3  → 바뀐 행 1
> 10  [commit]
> ```
>
> **PostgreSQL**
>
> ```text out=postgres/09-auto
> 만들어진 것
>   create sequence ByAuto_SEQ start with 1 increment by 50
>   create table ByAuto (id bigint not null, primary key (id))
> 
> 세 건을 저장할 때
>  1  select nextval('ByAuto_SEQ')
>       → 읽은 행 1
>  2  select nextval('ByAuto_SEQ')
>       → 읽은 행 1
>  3  insert into ByAuto (id) values (?)
>       바인딩 1  → 바뀐 행 1
>  4  insert into ByAuto (id) values (?)
>       바인딩 2  → 바뀐 행 1
>  5  insert into ByAuto (id) values (?)
>       바인딩 3  → 바뀐 행 1
>  6  [commit]
> ```

### 자동 번호에는 빈칸이 생겨요

![[jpa-09-5_번호에_빈칸이_생겨요.svg]]

번호 발급은 트랜잭션과 별개로 움직여요. 롤백할 때마다 번호를 되돌리려면 다음 사람이 앞사람의 커밋을 기다려야 하기 때문이에요.

그러니 **"번호가 빈칸 없이 이어진다"를 전제로 하는 업무에 키를 쓰지 마세요.** 영수증 번호가 하나씩 빠짐없이 늘어야 한다면, 그것은 키가 아니라 따로 관리할 업무 값이에요.

> [!quote]- 실행 기록 원본: 중간 저장을 롤백한 실험
> ```java src=Ch09IdTest#gaps
> Long first = v.call(em -> {
>     ByIdentity x = new ByIdentity();
>     em.persist(x);
>     return x.id;
> });
> try {
>     v.run(em -> {
>         em.persist(new ByIdentity());
>         throw new IllegalStateException("취소");
>     });
> } catch (IllegalStateException expected) { /* 일부러 롤백했어요 */ }
> Long third = v.call(em -> {
>     ByIdentity x = new ByIdentity();
>     em.persist(x);
>     return x.id;
> });
> ```
>
> **결과**
>
> ```text out=09-gaps
> 첫 저장 1번, 롤백한 저장, 그다음 저장 3번
> 표에 남은 행 2개
> ```

### UUID는 순서가 있는 것과 없는 것이 있어요

| 종류 | 세 번 만든 값의 앞부분 | 키 순서로 저장하면 |
|---|---|---|
| 무작위 (버전 4) | `050d5d3b`, `327d8807`, `9c90cbe3` | 표 여기저기에 끼어들어요 |
| 시간순 (버전 7) | **`01a2a362`, `01a2a362`, `01a2a362`** | 대체로 끝에 붙어요 |

MySQL의 InnoDB는 표의 행을 **기본키 순서대로** 저장해요. 그래서 큰 표에서는 시간순 쪽이 유리하다고 알려져 있어요. 얼마나 차이 나는지는 데이터 크기와 메모리에 따라 달라서, 이 교재에서는 재지 않았어요.

**코드: 무작위와 시간순을 고르는 표시**

```java src=Ch09IdTest#uuid
@Entity(name = "ByUuid") static class ByUuid {
    @Id @GeneratedValue(strategy = GenerationType.UUID) UUID id;  // 무작위 UUID
}

@Entity(name = "ByUuid7") static class ByUuid7 {
    // 시간순 UUID. Hibernate 기능이에요
    @Id @UuidGenerator(style = UuidGenerator.Style.VERSION_7) UUID id;
}
```

저장 타입은 MySQL에서 `binary`(16바이트), PostgreSQL에서 `uuid`로 만들어졌어요. 열을 `CHAR(36)`으로 만들어 두었다면 매핑에서 따로 알려 줘야 해요.

**정확히 말하면** 버전 7을 고른 `@UuidGenerator`는 표준이 아니라 **Hibernate의 기능**이에요.

> [!quote]- 실행 기록 원본: 두 종류의 UUID와 열 타입
> ```text out=09-uuid
> 무작위(버전 4): [0ca79ae5-f51d, 94fcbaa4-59fa, d1ef65bc-fe31]
> 시간순(버전 7): [01a2a2aa-884d, 01a2a2aa-884d, 01a2a2aa-884d]
> 열 타입: binary
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| MySQL에서 `SEQUENCE`를 써요 | Hibernate가 표로 흉내를 내서 돌아가기는 해요. 하지만 행 하나를 두고 줄을 서요 | 한 건씩 저장하면 `IDENTITY`, 대량이면 직접 정한 키나 시간순 UUID를 써요 |
| `IDENTITY` 엔티티를 저장하기 전에 `receipt.getId()`로 알림을 보내요 | 아직 `INSERT`하지 않아서 `null`이에요 | 저장한 뒤에 `id`를 읽어요 |
| `Long` 대신 `long`을 써요 | "키가 없다"와 "키가 0이다"가 섞여요. Spring Data JPA는 기본형 0도 새것으로 봐 주지만 우리 코드의 비교는 그렇지 않아요 | 키 필드는 `Long`으로 둬요 |

### 더 나은 선택

| 상황 | 선택 | 치르는 값 |
|---|---|---|
| PostgreSQL이고 대량 저장이 있다 | `SEQUENCE`, 할당 크기 50 정도 | 서버가 꺼지면 남은 번호가 버려져요 |
| MySQL이고 한 건씩 저장하는 일반 서비스 | `IDENTITY` | 배치로 묶지 못해요 |
| MySQL이고 JPA로 대량 저장을 해야 한다 | 직접 정한 키나 시간순 UUID | 키가 커지고, `save` 대신 `persist`가 필요해요 |
| 외부에 보여 줄 번호가 추측되면 안 된다 | 따로 공개용 식별자를 둬요 | 열과 유일 인덱스가 하나 늘어요 |
| 업무에 이미 변하지 않는 번호가 있다 | 직접 정한 키 | "변하지 않는다"가 정말인지 확인해야 해요 |

돌멩이 서비스의 대여소와 대여는 이미 변하지 않는 번호가 있는 경우예요. 지역 코드와 대여소 번호가 업무에서 쓰는 이름이라 그대로 키로 써요. 그 대신 키가 두 칸이라는 다음 장의 숙제가 생겨요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: `allocationSize`를 1로 바꾸고 다섯 건을 저장하면 `nextval`은 몇 번 나갈까요? 1씩 증가하는 시퀀스에 `allocationSize = 50`을 연결하면요? [[JPA_연습문제#^ex-09|연습문제 09]] · [[JPA_연습문제_해설#^sol-09|해설 09]]

**면접 질문**: "`IDENTITY`를 쓰면 왜 JDBC 배치 INSERT가 되지 않나요?"
- 꼬리 질문: 그럼 `SEQUENCE`는 번호를 얻으러 매번 DB에 가니까 더 느린 것 아닌가요?
- 꼬리 질문: 자동 증가 번호에 빈칸이 생기는 이유는 무엇이고, 그게 문제가 되나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-09|면접 질문 09]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. `persist`하려면 키가 필요하고, `IDENTITY`는 넣어 봐야 키를 알아서 바로 `INSERT`해요.
2. `SEQUENCE`는 번호를 여러 개씩 미리 받아 와서 다녀오는 횟수를 줄여요. MySQL에는 없어요.
3. `AUTO`가 무엇을 골랐는지는 실제 SQL로 확인해요.

**다음 장으로 넘어갈 기준**: 우리 회사 DB에서 어떤 방법을 쓰는지 찾아보고, 그 선택이 배치 저장에 주는 영향을 설명할 수 있으면 돼요.

### 출처

- 생성 전략의 종류와 뜻: [Jakarta Persistence 3.2 명세 11.1.21절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14790)
- `IDENTITY`는 배치로 묶지 못한다: [Hibernate 7.4 사용자 안내서 3.7.10](https://docs.hibernate.org/orm/7.4/userguide/html_single/#identifiers-generators-identity), 번호를 미리 받는 방식은 [3.7.13 Optimizers](https://docs.hibernate.org/orm/7.4/userguide/html_single/#identifiers-generators-optimizer)
- 번호 빈칸: [MySQL의 AUTO_INCREMENT 처리](https://dev.mysql.com/doc/refman/8.4/en/innodb-auto-increment-handling.html), [PostgreSQL의 시퀀스 함수](https://www.postgresql.org/docs/17/functions-sequence.html)
- 직접 실행: `Ch09IdTest` 5개 테스트(시퀀스는 PostgreSQL에서만). UUID의 순서에 따른 속도 차이는 재지 않았어요

---

## 10장. A 지역 S1과 B 지역 S1을 어떻게 구분할까? ^jpa-10

### 먼저 답부터

**키가 두 칸이면 비교도 두 칸을 해야 해요. 하나라도 빠뜨리면 DB는 구분하는데 자바는 같다고 해요.**

![[jpa-10-1_지역을_빠뜨린_키.svg]]

- 키 클래스의 `equals`와 `hashCode`는 **키의 모든 칸**을 써야 해요.
- 자바의 "같다"는 **DB의 "같다"와 일치**해야 해요.
- 테스트에는 **번호가 같고 지역이 다른 두 행**을 꼭 넣어요.

### 어떤 일이 있었나요

> 돌멩이 서비스의 A 지역 가람역은 `S1`이에요. B 지역 강변도 `S1`이에요. 어느 날 **A 지역 통계 화면의 가람역 자리에 "강변"이** 나왔어요. SQL은 멀쩡했어요. 범인은 자바의 `equals`였어요.

이 장을 마치면 두 칸짜리 키를 두 가지 방법으로 매핑하고, 키와 엔티티의 `equals`를 안전하게 만들 수 있어요.

먼저 알면 좋은 것: 한 컨텍스트에서 키 하나에 객체 하나([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04|04장]])

### 눈으로 따라가기: 다섯 곳을 담았는데 네 곳이 됐어요

대여소는 다섯 곳이에요. `S1`만 두 지역에 있어요.

| `tenant_id` | `station_id` | `name_ko` |
|---|---|---|
| A | **S1** | **가람역** |
| A | S2 | 도서관 |
| A | S3 | 시청 |
| A | S4 | 공원 |
| B | **S1** | **강변** |

#### 실행 직전: A/S1을 찾으면 누구의 이름이 나올까요?

컴파일도 되고, A 지역만 있는 테스트도 모두 통과하는 키예요.

**코드: 지역을 빠뜨린 `equals`와 `hashCode`**

```java src=Ch10CompositeKeyTest#broken-key
/** 지역을 빠뜨리고 대여소 번호만 비교하는 잘못된 키예요. */
static final class BrokenId {
    final String tenantId;
    final String stationId;
    BrokenId(String tenantId, String stationId) {
        this.tenantId = tenantId;
        this.stationId = stationId;
    }
    @Override public boolean equals(Object o) {
        return o instanceof BrokenId b && stationId.equals(b.stationId);
    }
    @Override public int hashCode() { return Objects.hash(stationId); }
}
```

#### 실행 직후: 강변이 가람역을 밀어냈어요

| 자바의 `Map` | 남은 대여소 | A/S1을 찾으면 |
|---|---|---|
| 번호만 비교하는 키 | **4곳** | **강변** |
| 지역과 번호를 비교하는 키 | 5곳 | 가람역 |

SQL은 다섯 행을 정확히 돌려줬어요. **예외도, 로그도 없어요.** 다른 지역의 데이터를 보여 줬으니 단순한 오류가 아니라 정보 유출이에요.

올바른 키로 두 지역을 한 트랜잭션에서 바꾸면 A 지역만 바뀌고 B 지역은 그대로예요. A/S1과 B/S1은 앞으로 나올 모든 실험에도 들어 있어요.

> [!quote]- 실행 기록 원본: 두 키로 만든 `Map`과 두 지역의 이름 변경
> ```java src=Ch10CompositeKeyTest#broken-map
> List<Station> all = tx.execute(s ->
>         em.createQuery("select s from Station s "
>                 + "order by s.id.tenantId, s.id.stationId", Station.class)
>                 .getResultList());
> 
> Map<BrokenId, String> broken = new HashMap<>();
> Map<StationId, String> correct = new HashMap<>();
> for (Station s : all) {
>     broken.put(new BrokenId(s.getId().getTenantId(), s.getId().getStationId()),
>             s.getNameKo());
>     correct.put(s.getId(), s.getNameKo());
> }
> ```
>
> **결과**
>
> ```text out=10-broken
> DB의 대여소 5곳
> 잘못된 키로 만든 Map: 4곳, A/S1을 찾으면 강변
> 올바른 키로 만든 Map: 5곳, A/S1을 찾으면 가람역
> ```
>
> **올바른 키로 두 지역의 S1을 함께 다룬 결과**
>
> ```text out=10-both
> A/S1 = 가람역, B/S1 = 강변, 같은 객체인가 false
> 이름을 바꾼 뒤 A/S1 = 가람역 2번 출구, B/S1 = 강변
> ```

### 두 칸짜리 키를 담는 모양은 두 가지예요

![[jpa-10-2_키를_담는_두_모양.svg]]

| | `@EmbeddedId` | `@IdClass` |
|---|---|---|
| 엔티티의 모양 | `id` 하나 | 키 필드 여러 개 |
| JPQL 경로 | `s.id.tenantId` | `s.tenantId` |
| 키를 통째로 넘기기 | `s.getId()` 그대로 | 키 객체를 따로 만들어요 |
| 이름 규칙 | 없음 | 키 클래스와 엔티티의 필드 이름과 타입이 같아야 해요 |
| 어울리는 곳 | 키를 값처럼 주고받을 때 | 키의 각 칸이 업무에서 따로 쓰일 때 |

이 교재는 "대여소 식별자"라는 값을 메서드에 넘기는 일이 많아서 `@EmbeddedId`를 골랐어요.

**코드: 키를 객체 하나로 묶은 엔티티**

```java src=Ch10KeyVariantsTest#embedded-id
@Embeddable record ZonePk(String tenantId, String zoneId) {}

@Entity(name = "ZoneB") static class ZoneWithEmbeddedId {
    @EmbeddedId ZonePk id;   // 키가 객체 하나로 묶여 있어요
    String name;
}
```

**정확히 말하면** Jakarta Persistence 3.1까지는 키 클래스가 `public`이고 `Serializable`이어야 했는데, **3.2에서 이 두 조건이 없어졌어요.** 3.2부터는 record도 키 클래스가 될 수 있어요. record는 모든 칸을 비교하는 `equals`와 `hashCode`를 자동으로 만들어서 이 장의 실수를 처음부터 막아 줘요.

> [!note]- 더 깊이: 돌멩이 서비스의 키 클래스와 `@IdClass`, 두 JPQL
> **돌멩이 서비스의 `StationId`**. 오래된 도구와도 맞도록 `Serializable`을 남겨 두었어요. 인자 없는 생성자는 record일 때만 필요 없어요.
>
> ```java src=StationId#station-id
> /** 대여소의 식별자예요. 지역과 대여소 번호 두 값을 모두 비교해요. */
> @Embeddable
> public class StationId implements Serializable {
> 
>     @Column(name = "tenant_id", length = 8, nullable = false)
>     private String tenantId;
> 
>     @Column(name = "station_id", length = 8, nullable = false)
>     private String stationId;
> 
>     protected StationId() {}          // JPA가 조회 결과로 객체를 만들 때 써요
> 
>     public StationId(String tenantId, String stationId) {
>         this.tenantId = Objects.requireNonNull(tenantId);
>         this.stationId = Objects.requireNonNull(stationId);
>     }
> 
>     public String getTenantId() { return tenantId; }
>     public String getStationId() { return stationId; }
> 
>     @Override public boolean equals(Object o) {
>         return this == o || o instanceof StationId other
>                 && tenantId.equals(other.tenantId) && stationId.equals(other.stationId);
>     }
> 
>     @Override public int hashCode() { return Objects.hash(tenantId, stationId); }
> 
>     @Override public String toString() { return tenantId + "/" + stationId; }
> }
> ```
>
> **키 필드를 엔티티에 펼친 `@IdClass`**
>
> ```java src=Ch10KeyVariantsTest#id-class
> // 3.2부터 record도 키 클래스가 될 수 있어요
> record ZoneKey(String tenantId, String zoneId) {}
> 
> @Entity(name = "ZoneA") @IdClass(ZoneKey.class) static class ZoneWithIdClass {
>     @Id String tenantId;   // 키 필드가 엔티티에 펼쳐져 있어요
>     @Id String zoneId;
>     String name;
> }
> ```
>
> **부르는 길의 차이**
>
> ```java src=Ch10KeyVariantsTest#paths
> String one = em.createQuery("select z.name from ZoneA z "
>         + "where z.tenantId = 'A' and z.zoneId = 'Z1'", String.class)
>         .getSingleResult();
> String two = em.createQuery("select z.name from ZoneB z "
>         + "where z.id.tenantId = 'A' and z.id.zoneId = 'Z1'",
>         String.class).getSingleResult();
> ZoneWithIdClass byKey = em.find(ZoneWithIdClass.class,
>         new ZoneKey("A", "Z1"));
> ```
>
> **결과**
>
> ```text out=10-styles
> @IdClass 강변, @EmbeddedId 강변, record 키로 find 강변
> ```

### 자바의 "같다"와 DB의 "같다"가 다르면 객체가 둘이 돼요

MySQL의 기본 문자열 비교는 대소문자를 구분하지 않고, 자바의 `equals`는 구분해요.

![[jpa-10-3_행은_하나_객체는_둘.svg]]

두 객체를 다르게 고치면 나중에 나간 `UPDATE`가 앞의 것을 덮어요. PostgreSQL은 기본으로 대소문자를 구분해서 `a/s1`로는 찾지 못했어요.

해결은 둘 중 하나예요. 키를 받는 입구에서 대문자처럼 한 가지 모양으로 맞추거나, 키 열을 대소문자를 구분하는 비교 규칙(MySQL의 `utf8mb4_bin`, `utf8mb4_0900_as_cs` 같은 것)으로 만들어요. 어느 쪽이든 **자바와 DB가 같은 답을 내게** 하는 것이 목표예요.

> [!quote]- 실행 기록 원본: 소문자 키로 찾은 결과
> ```java src=Ch10CompositeKeyTest#case
> StationId upper = new StationId("A", "S1");
> StationId lower = new StationId("a", "s1");
> Integer rows = SqlTrace.verify(() -> jdbc.queryForObject(
>         "select count(*) from station where tenant_id = 'a' "
>                 + "and station_id = 's1'", Integer.class));
> ```
>
> **MySQL**
>
> ```text out=10-case
> Java에서 같은가: false
> DB에서 'a/s1'로 찾은 행: 1개
> find(a/s1)의 결과: a/s1, A/S1과 같은 객체인가 false
> ```
>
> **PostgreSQL**
>
> ```text out=postgres/10-case
> Java에서 같은가: false
> DB에서 'a/s1'로 찾은 행: 0개
> find(a/s1)의 결과: null
> ```

> [!note]- 더 깊이: SQL의 키 순서가 뒤집혀 있어도 괜찮을까요?
> 기본키는 `(tenant_id, station_id)` 순서인데 Hibernate는 `(station_id, tenant_id) in ((?,?))`로 순서를 바꿔 써요. MySQL의 실행 계획이에요.
>
> ```text out=10-explain
> type=const, key=PRIMARY, rows=1
> ```
>
> `type=const`와 `key=PRIMARY`는 기본키로 한 행을 바로 찾았다는 뜻이에요. 조건을 적은 순서는 문제가 되지 않아요. PostgreSQL에서도 기본키 인덱스 조건으로 바뀌는 것을 확인했어요.

### 엔티티의 `hashCode`를 생성된 키로 만들면 `Set`에서 사라져요

여기부터는 키 클래스가 아니라 **엔티티**의 `equals`예요. 꼭 만들어야 하는 것은 아니에요. 같은 컨텍스트 안에서는 `==`로 충분하고, 서로 다른 컨텍스트에서 읽은 엔티티를 `Set`에 섞어 담을 때 필요해져요.

![[jpa-10-4_Set에서_사라진_객체.svg]]

`HashSet`은 넣을 때의 `hashCode`로 자리를 정해요. 객체는 분명히 들어 있는데 엉뚱한 자리를 찾아봐요.

| 무엇을 물었나 | 자동 완성으로 만든 `equals` | 고친 `equals` |
|---|---|---|
| 저장한 뒤 `Set`에 들어 있나 | **false** | true |
| 지연 로딩용 대리 객체(프록시)와 같은가 | **false** | true |

프록시는 엔티티의 **하위 클래스**라서 `getClass()`로 비교하면 진짜와 항상 달라요.

**코드: 고친 `equals`와 `hashCode`**

```java src=Ch10KeyVariantsTest#good-equals
@Entity(name = "GoodTag") static class GoodTag {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    Long getId() { return id; }
    @Override public boolean equals(Object o) {
        return this == o || o instanceof GoodTag other && id != null
                && id.equals(other.getId());
    }
    // 저장해도 바뀌지 않아요
    @Override public int hashCode() {
        return GoodTag.class.hashCode();
    }
}
```

지킨 것은 세 가지예요. `instanceof`로 비교하고, 상대의 키는 필드가 아니라 `getId()`로 읽고, `hashCode`는 저장해도 바뀌지 않는 값을 써요. 프록시의 필드는 비어 있을 수 있어서 `getId()`가 필요해요.

**정확히 말하면** 모든 객체의 `hashCode`가 같으면 `HashSet`이 느려져요. 엔티티를 수만 개씩 `Set`에 담는 일은 드물어서 보통 받아들일 만해요. 우리 `Station`처럼 **키를 직접 정하는** 엔티티라면 `new` 할 때 이미 키가 있고 바뀌지 않으니, 키로 `hashCode`를 만들어도 안전해요.

> [!quote]- 실행 기록 원본: 잘못된 `equals`와 두 실험의 결과
> ```java src=Ch10KeyVariantsTest#bad-equals
> @Entity(name = "BadTag") static class BadTag {
>     @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
>     @Override public boolean equals(Object o) {
>         return o != null && getClass() == o.getClass()
>                 && Objects.equals(id, ((BadTag) o).id);
>     }
>     // 저장하면 값이 바뀌어요
>     @Override public int hashCode() {
>         return Objects.hash(id);
>     }
> }
> ```
>
> **저장하기 전에 담고, 저장한 뒤에 찾아요**
>
> ```java src=Ch10KeyVariantsTest#set
> Set<Object> set = new HashSet<>();
> BadTag bad = new BadTag();
> GoodTag good = new GoodTag();
> set.add(bad);
> set.add(good);
> v.run(em -> { em.persist(bad); em.persist(good); });     // 여기서 id가 생겨요
> 
> v.run(em -> {
>     BadTag badProxy = em.getReference(BadTag.class, bad.id);
>     GoodTag goodProxy = em.getReference(GoodTag.class, good.id);
> });
> ```
>
> **결과**
>
> ```text out=10-equals
> 저장한 뒤 Set에 들어 있나: 잘못된 equals false, 고친 equals true
> 프록시와 비교하면: 잘못된 equals false, 고친 equals true
> 프록시의 클래스가 BadTag인가: false
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `merge(rental.getStationId(), fee, …)`처럼 번호 문자열만 `Map`의 키로 써요 | `equals`를 잘 만들었어도 두 지역의 S1이 합쳐져요 | `StationId`를 그대로 키로 써요 |
| 키 클래스에 setter를 둬요 | `Map`에 넣은 뒤 값이 바뀔 수 있어요 | setter를 없애거나 record로 만들어요 |
| 엔티티의 `equals`에 모든 필드를 넣어요 | 이름을 바꾸면 다른 대여소가 돼요. 연관된 엔티티까지 비교하면 지연 로딩이 줄줄이 일어나요 | 식별자만 비교해요 |

### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 새로 만드는 복합키, Hibernate 6.2 이상 | record + `@EmbeddedId`, 또는 `equals`를 갖춘 클래스 |
| 표를 새로 설계할 수 있고 키를 여러 표가 참조한다 | 단일 대리 키 + `(tenant_id, 번호)` 유일 제약도 검토해요 |
| 엔티티를 `Set`에 담지 않는다 | `equals`를 만들지 않아요 |
| 생성 키 엔티티를 `Set`에 담는다 | `instanceof` + `getId()` + 고정된 `hashCode` |

**대리 키**(업무와 상관없는 번호 한 칸)를 쓰면 외래키가 한 칸으로 줄어 매핑이 쉬워져요. 대신 "대여와 대여소가 같은 지역인가"를 외래키가 보장해 주지 못해요. 복합키는 그 규칙을 **DB가 지켜 준다**는 장점이 있어요. 그 대가로 생기는 매핑 문제를 [[JPA-4부_관계의_주인과_변경_전파#^jpa-13|13장]]에서 풀어요.

### 스스로 확인하기

**직접 바꿔 볼 과제**: 결제 시도를 대여별로 묶을 때 `RentalId` 대신 대여 번호 문자열만 쓰면 어떤 대여들이 합쳐질까요? 같은 번호를 두 지역에 하나씩 만들어 확인해 보세요. [[JPA_연습문제#^ex-10|연습문제 10]] · [[JPA_연습문제_해설#^sol-10|해설 10]]

**면접 질문**: "복합키 클래스에 `equals`와 `hashCode`가 왜 꼭 필요한가요?"
- 꼬리 질문: 엔티티의 `hashCode`를 생성된 ID로 만들면 어떤 일이 생기나요?
- 꼬리 질문: `getClass()`와 `instanceof` 중 무엇으로 비교해야 하나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-10|면접 질문 10]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 복합키는 모든 칸을 비교해야 하고, 그 "같다"는 DB의 "같다"와 일치해야 해요.
2. 테스트에는 번호가 같고 지역이 다른 두 행을 꼭 넣어요.
3. 생성 키로 만든 `hashCode`는 저장하는 순간 바뀌어 `Set`을 망가뜨려요.

**다음 장으로 넘어갈 기준**: 키 클래스의 `equals`를 보고 빠진 칸을 찾아내고, 그 결과로 어떤 데이터가 섞일지 말할 수 있으면 돼요.

### 출처

- 복합키 클래스의 조건과 "DB의 같다와 일치": [Jakarta Persistence 3.2 명세 2.4.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#composite-primary-keys)
- `public`과 `Serializable` 조건이 없어진 것, record 지원: [같은 명세 부록 A.1 개정 내역](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#revision-history)
- 엔티티의 `equals`: [Hibernate 7.4 사용자 안내서 3.4.7](https://docs.hibernate.org/orm/7.4/userguide/html_single/#mapping-model-pojo-equalshashcode)
- MySQL의 문자열 비교 규칙: [Collation Naming Conventions](https://dev.mysql.com/doc/refman/8.4/en/charset-collation-names.html)
- 직접 실행: `Ch10CompositeKeyTest` 4개, `Ch10KeyVariantsTest` 2개 테스트

---

## 11장. 돈과 시간, 코드값, 주소를 어떻게 옮길까? ^jpa-11

### 먼저 답부터

**타입을 고르는 일은 "무엇을 구분할 수 있게 할까"를 정하는 일이에요.**

![[jpa-11-1_구분할_것을_담는_타입.svg]]

- **0과 모름**, **순간과 벽시계 글자**는 다른 것이니 다른 타입으로 담아요.
- 기간은 시작을 **포함하고** 끝을 **포함하지 않게** 물어요.
- 값 타입은 바꿀 수 없게 만들고 **통째로 갈아 끼워요**.

### 어떤 일이 있었나요

> 요금이 0원인 대여와 아직 반납하지 않은 대여를 **같은 숫자로** 세고 있어요. 6월 30일 밤에 빌린 자전거는 **7월 통계에** 들어가 있어요. 쿼리는 맞는데 숫자가 틀려요. 값을 옮기는 방법이 틀렸기 때문이에요.

이 장을 마치면 무료와 미정, 순간과 날짜를 섞지 않고 저장하고, 다시 읽어서 확인할 수 있어요.

먼저 알면 좋은 것: 새 트랜잭션에서 다시 읽어야 DB의 값이 보여요([[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04|04장]])

### 눈으로 따라가기: 0원과 "아직 모름"은 다르게 세요

값은 두 번 바뀔 수 있어요. Hibernate가 JDBC 값으로 바꿀 때, 그리고 DB가 열 타입에 맞출 때예요. 그래서 이 장의 확인은 모두 **저장하고, 컨텍스트를 새로 열어, 다시 읽는** 순서로 해요.

#### 실행 직전: 평균 요금과 건수는 얼마일까요?

무료로 반납한 대여(0원)와 아직 타는 중인 대여(모름)를 저장하고, 요금의 합계와 평균과 건수를 물어요.

#### 실행 직후: `NULL`은 어느 계산에도 들어가지 않아요

![[jpa-11-2_0원과_NULL.svg]]

"아직 모름"을 0으로 저장했다면 평균 요금은 떨어지고 무료 대여의 수는 부풀어요. 우리 표의 `CHECK`는 "타는 중이면 요금은 `NULL`, 반납했으면 요금은 0 이상"이라고 못 박아 두었어요.

필드를 `int`로 만들면 `NULL`을 담을 곳이 없어요. 저장이 아니라 **조회에서** `NullPointerException`이 나요. 다른 프로그램이 `NULL`을 넣은 날부터 그 행을 읽는 화면이 모두 실패해요. `NULL`을 허용하는 열은 `Integer`, `Long` 같은 참조 타입으로 받아요.

> [!quote]- 실행 기록 원본: 0원과 `NULL`, `int`로 받은 `NULL`
> ```java src=Ch11FeeAndMidnightTest#fee
> tx.executeWithoutResult(status -> {
>     Station s1 = em.find(Station.class, new StationId("A", "S1"));
>     Rental free = Rental.open(new RentalId("A", "X-free"), s1, "u9",
>             Instant.parse("2026-06-01T00:00:00Z"));
>     free.close(0);                                     // 무료로 반납했어요
>     em.persist(free);
>     em.persist(Rental.open(new RentalId("A", "X-open"), s1, "u9",
>             Instant.parse("2026-06-01T00:00:00Z")));
> });
> tx.executeWithoutResult(status -> {
>     for (String id : List.of("X-free", "X-open")) {
>         Rental r = em.find(Rental.class, new RentalId("A", id));
>     }
> });
> ```
>
> **결과**
>
> ```text out=11-fee
> X-free: 상태 CLOSED, 요금 0
> X-open: 상태 OPEN, 요금 null
> 요금 합계(sum): 0, 요금 평균(avg): 0.0, 요금이 있는 건수(count): 1
> ```
>
> **`NULL` 요금을 `int` 필드로 읽은 결과**
>
> ```text out=11-primitive
> NULL 요금을 int 필드로 읽으면: NullPointerException: Cannot invoke "java.lang.Integer.intValue()" because "<parameter2>[...]" is null
> ```

### 소수가 있는 금액은 `BigDecimal`로, 비교는 `compareTo`로 해요

원화처럼 소수점이 없는 돈은 정수로 충분해요. 소수가 필요하면 `BigDecimal`과 `DECIMAL` 열을 써요. `double`은 0.1을 정확히 담지 못해서 돈에 쓰지 않아요.

| 한 일 | 결과 |
|---|---|
| `1000`을 소수 둘째 자리 열에 저장하고 읽기 | `1000.00` |
| 둘을 `equals`로 비교 | **`false`**. 소수 자릿수까지 비교해요 |
| 둘을 `compareTo`로 비교 | 0. 크기가 같아요 |
| `1000.00` 자리에 `1000`을 다시 넣기 | `UPDATE` 0번. Hibernate는 바뀐 것으로 보지 않아요 |
| `12.345`를 저장하고 읽기 | **예외 없이 `12.35`로** 반올림 |

반올림을 DB에 맡기지 말고, 계산하는 코드에서 자릿수와 방법을 정하세요.

> [!quote]- 실행 기록 원본: 소수 자릿수가 다른 금액
> ```java src=Ch11ValueTest#decimal
> v.run(em -> {
>     Rate r = new Rate();
>     r.id = 1L;
>     r.amount = new BigDecimal("1000");
>     em.persist(r);
> });
> v.run(em -> {
>     Rate r = em.find(Rate.class, 1L);
>     BigDecimal won = new BigDecimal("1000");
>     r.amount = won;   // 크기는 같고 자릿수만 달라요
> });
> ```
>
> **결과**
>
> ```text out=11-decimal
> 저장한 값 1000, 읽은 값 1000.00: equals false, compareTo 0
> 1000.00 자리에 1000을 넣었을 때 UPDATE 0번
> 소수 둘째 자리 열에 12.345를 저장하고 읽으면: 12.35
> ```

### 일어난 일의 시각은 `Instant`로 담아요

| 타입 | 담는 것 | 예 | 어울리는 곳 |
|---|---|---|---|
| `Instant` | 지구 어디서나 같은 한 **순간** | 2026-06-30T14:59:59Z | 대여를 시작한 때, 결제한 때 |
| `LocalDateTime` | 벽시계에 적힌 **글자** | 2026-06-30T23:59:59 | "매장 여는 시각"처럼 지역을 따로 아는 것 |
| `LocalDate` | 달력의 **날짜** | 2026-06-30 | 생일, 정산일 |

`Z`는 UTC(세계 표준 시각)라는 뜻이에요. 한국은 아홉 시간 빨라서, UTC 14시 59분은 한국의 밤 11시 59분이에요.

실습 서버의 시간대는 서울, `hibernate.jdbc.time_zone`은 UTC예요. 같은 순간을 두 타입으로 저장했어요.

![[jpa-11-3_시간대가_다른_서버.svg]]

Hibernate는 `LocalDateTime`을 "서버 시간대(서울)의 시각"이라고 **가정하고** UTC로 바꿔 저장해요. 읽을 때 반대로 바꿔서 우리 코드에서는 차이가 보이지 않지만, DB를 직접 보는 사람은 다른 시각을 봐요. 설정이 다른 서버가 하나라도 섞이면 이 가정이 무너져요.

**정확히 말하면** 이 버전의 Hibernate는 `Instant`를 시간대 설정과 상관없이 UTC 기준으로 저장해요. `preferred_instant_jdbc_type`의 기본값이 `TIMESTAMP_UTC`예요.

> [!warning] DB 연결의 시간대도 있어요
> MySQL의 `TIMESTAMP` 열은 저장하고 읽을 때 **연결(세션)의 시간대**로 한 번 더 바꿔요. `DATETIME` 열은 바꾸지 않아요. 우리 `rental.started_utc`는 `TIMESTAMP`라서 연결 시간대를 UTC로 고정했어요. 새 시스템을 연결할 때는 JVM, `hibernate.jdbc.time_zone`, DB 연결 세 곳을 모두 확인하세요.

> [!quote]- 실행 기록 원본: 저장한 값, DB의 글자, 다시 읽은 값
> ```java src=Ch11TimeTest#times
> @Entity(name = "Visit") static class Visit {
>     @Id Long id;
>     Instant at;   // 지구 어디서나 같은 한 순간
>     LocalDateTime wall;   // 벽시계에 적힌 글자. 어느 지역인지는 몰라요
>     @Column(secondPrecision = 0) Instant rounded;         // 초까지만 저장하는 열
> }
> ```
>
> **결과**
>
> ```text out=11-time
> 서버(JVM)의 시간대: Asia/Seoul
> 만들어진 표: create table Visit (at datetime(6), id bigint not null, rounded datetime(0), wall datetime(6), primary key (id)) engine=InnoDB
> 넣은 값: at = 2026-06-30T14:59:59Z, wall = 2026-06-30T23:59:59
> DB에 남은 글자: at = 2026-06-30 14:59:59.000000, wall = 2026-06-30 14:59:59.000000
> 다시 읽은 값: at = 2026-06-30T14:59:59Z, wall = 2026-06-30T23:59:59
> ```
>
> **`hibernate.jdbc.time_zone`이 다른 서버가 읽은 결과**
>
> ```text out=11-zone
> 저장한 값:          Instant 2026-06-30T14:59:59Z, LocalDateTime 2026-06-30T23:59:59
> 설정이 다른 서버:   Instant 2026-06-30T14:59:59Z, LocalDateTime 2026-06-30T14:59:59
> ```

### 기간은 시작을 포함하고 끝을 포함하지 않아요

"6월 통계"의 6월은 한국 달력의 6월이에요. DB에는 UTC로 저장돼 있으니 경계를 바꿔서 물어야 해요. 경계의 정각과 1초 전에 대여 네 건을 넣고 조회했어요.

![[jpa-11-4_한국의_6월.svg]]

6월의 끝과 7월의 시작이 같은 값이라 빠지는 순간도, 두 번 세는 순간도 없어요. `between ... and '2026-06-30 23:59:59'`로 쓰면 23시 59분 59.7초의 대여가 **어느 달에도 들어가지 못해요.**

**코드: 한국 달력의 한 달을 순간 두 개로 바꾸기**

```java src=Ch11FeeAndMidnightTest#month
YearMonth june = YearMonth.of(2026, 6);
Instant from = june.atDay(1).atStartOfDay(KST).toInstant();  // 포함
// 포함하지 않음
Instant until = june.plusMonths(1).atDay(1).atStartOfDay(KST).toInstant();
```

> [!quote]- 실행 기록 원본: 6월에 든 대여
> ```text out=11-month
> 한국의 2026년 6월: 2026-05-31T15:00:00Z 이상, 2026-06-30T15:00:00Z 미만
> 6월에 든 대여 T-2: UTC 2026-05-31T15:00:00Z, 한국 날짜 2026-06-01
> 6월에 든 대여 T-3: UTC 2026-06-30T14:59:59Z, 한국 날짜 2026-06-30
> ```

### 초까지만 저장하는 열은 반올림해서 달을 넘길 수 있어요

![[jpa-11-5_반올림이_달을_넘겨요.svg]]

버리지 않고 **반올림**해요. MySQL과 PostgreSQL 모두 같았어요. 돌멩이 서비스의 `started_utc`는 `TIMESTAMP(0)`이라서 이 일이 실제로 생길 수 있어요. 소수 초를 저장하지 않기로 했다면, 저장하기 전에 `truncatedTo(ChronoUnit.SECONDS)`로 **버릴지**를 업무 규칙으로 정하세요.

> [!quote]- 실행 기록 원본: 59.7초를 두 열에 저장한 결과
> ```java src=Ch11TimeTest#rounding
> // 한국 6월 30일 23:59:59.7
> Instant justBeforeMidnight = Instant.parse("2026-06-30T14:59:59.700Z");
> v.run(em -> {
>     Visit x = new Visit();
>     x.id = 1L;
>     x.at = justBeforeMidnight;
>     x.rounded = justBeforeMidnight;
>     em.persist(x);
> });
> Visit read = v.call(em -> em.find(Visit.class, 1L));
> ```
>
> **결과**
>
> ```text out=11-rounding
> 소수점 6자리 열: 2026-06-30T14:59:59.700Z → 한국 날짜 2026-06-30
> 초까지만 저장: 2026-06-30T15:00:00Z → 한국 날짜 2026-07-01
> ```

### enum을 순서로 저장하면 상수를 끼울 때 뜻이 바뀌어요

![[jpa-11-6_순서_번호의_뜻이_바뀌어요.svg]]

월정기 고객이 조용히 주간권 고객이 됐어요. `@Enumerated`를 적지 않으면 **기본값이 이 순서(`ORDINAL`)예요.** 이름(`STRING`)으로 저장한 값은 `MONTHLY` 그대로였어요.

이름으로 저장해도 새 상수 `WEEKLY`는 저장에 실패했어요. Hibernate가 만든 표가 MySQL에서는 `enum('MONTHLY','SINGLE')` 타입이고, PostgreSQL에서는 `CHECK` 제약이 있어서예요. 상수를 늘릴 때는 **표도 함께** 바꿔야 해요. 돌멩이 서비스처럼 표를 SQL 파일로 관리하면 `VARCHAR`와 `CHECK`를 직접 정할 수 있어요.

DB에 `K`, `A` 같은 짧은 코드를 저장해야 한다면 3.2에 새로 생긴 `@EnumeratedValue`를 써요.

**코드: 이름 대신 짧은 코드를 저장하기**

```java src=Ch11ValueTest#enumerated-value
enum Channel {
    APP("A"), KIOSK("K");
    @EnumeratedValue final String code;   // 3.2부터: 이 필드의 값을 DB에 저장해요
    Channel(String code) { this.code = code; }
}
```

> [!quote]- 실행 기록 원본: 두 번 배포한 enum과 짧은 코드
> ```java src=Ch11ValueTest#enum
> enum PlanV1 { SINGLE, MONTHLY }                // 처음 배포한 enum
> enum PlanV2 { SINGLE, WEEKLY, MONTHLY }        // 나중에 가운데에 하나를 끼웠어요
> 
> @Entity(name = "PassV1") @Table(name = "pass") static class PassV1 {
>     @Id Long id;
>     @Enumerated(EnumType.ORDINAL) PlanV1 byOrder;
>     @Enumerated(EnumType.STRING) @Column(length = 10) PlanV1 byName;
> }
> 
> @Entity(name = "PassV2") @Table(name = "pass") static class PassV2 {
>     @Id Long id;
>     @Enumerated(EnumType.ORDINAL) PlanV2 byOrder;
>     @Enumerated(EnumType.STRING) @Column(length = 10) PlanV2 byName;
> }
> ```
>
> **결과**
>
> ```text out=11-enum
> 만들어진 표: create table pass (byOrder tinyint check ((byOrder between 0 and 1)), id bigint not null, byName enum ('MONTHLY','SINGLE'), primary key (id)) engine=InnoDB
> 저장한 값: 순서 열 1, 이름 열 MONTHLY
> 상수를 끼운 뒤 다시 읽으면: 순서로 저장한 값 WEEKLY, 이름으로 저장한 값 MONTHLY
> 새 상수 WEEKLY를 이름으로 저장하면: SQLException: Data truncated for column 'byName' at row 1
> ```
>
> **`@EnumeratedValue`로 저장한 결과**
>
> ```text out=11-enumerated-value
> 만들어진 표: create table Sale (channel varchar(1) check ((channel in ('A','K'))), id bigint not null, primary key (id)) engine=InnoDB
> DB에 저장된 값: K, 다시 읽은 값: KIOSK
> ```

### 모르는 코드가 들어올 수 있으면 변환기로 받아요

**변환기**(`AttributeConverter`)는 자바 값과 DB 값을 서로 바꾸는 클래스예요. 코드에 없는 값이 DB에 있을 때 결과가 달라요.

| 매핑 | 모르는 값을 읽으면 | 어울리는 곳 |
|---|---|---|
| `@Enumerated` | **예외**. 그 행이 든 목록 전체가 실패해요 | 결제 상태처럼 모르면 안 되는 값 |
| 변환기 | `UNKNOWN`으로 바꿔 읽어요 | 화면에 보여 줄 분류 코드 |

저장을 막으려고 변환기에서 예외를 던지면 안 돼요. 그렇게 했더니 **애플리케이션이 시작하지 못했어요.** Hibernate가 표의 `CHECK`를 만들려고 시작할 때 모든 상수를 한 번씩 변환해 보기 때문이에요(Hibernate 7.4.15에서 관찰). 저장을 막는 규칙은 엔티티 메서드에 두세요.

> [!note]- 더 깊이: 모르는 코드를 `UNKNOWN`으로 받는 변환기
> ```java src=Ch11ValueTest#converter
> enum Plan {
>     SINGLE("S"), MONTHLY("M"), UNKNOWN("?");
>     final String code;
>     Plan(String code) { this.code = code; }
> }
> 
> @Converter
> static class PlanConverter implements AttributeConverter<Plan, String> {
>     @Override public String convertToDatabaseColumn(Plan plan) {
>         // 여기서 예외를 던지면 안 돼요. 아래에서 설명해요
>         return plan == null ? null : plan.code;
>     }
>     @Override public Plan convertToEntityAttribute(String code) {
>         if (code == null) return null;
>         for (Plan p : Plan.values()) if (p.code.equals(code)) return p;
>         // 모르는 코드 하나 때문에 목록 전체가 실패하지 않게 해요
>         return Plan.UNKNOWN;
>     }
> }
> 
> @Entity(name = "Ticket") static class Ticket {
>     @Id Long id;
>     @Convert(converter = PlanConverter.class) @Column(length = 1) Plan plan;
>     @Enumerated(EnumType.STRING) @Column(length = 10) PlanV1 raw;
> }
> ```

> [!quote]- 실행 기록 원본: 변환기로 저장하고 읽은 결과
> ```text out=11-converter
> Hibernate가 만든 표: create table Ticket (plan varchar(1) check ((plan in ('S','M','?'))), id bigint not null, raw enum ('MONTHLY','SINGLE'), primary key (id)) engine=InnoDB
> DB에 저장된 값: M
> JPQL 파라미터도 변환된다: MONTHLY 1건
> 모르는 코드 W를 변환기로 읽으면: UNKNOWN
> 모르는 이름 WEEKLY를 @Enumerated로 읽으면: IllegalArgumentException: No enum constant pebble.variants.Ch11ValueTest.PlanV1.WEEKLY
> ```
>
> **변환기에서 예외를 던졌을 때**
>
> ```text out=11-converter-throw
> 저장한 적도 없는데 시작할 때: Error attempting to apply AttributeConverter: NONE은 저장하지 않아요
> ```

### 주소 같은 값 묶음은 공유하지 말고 갈아 끼워요

여러 열을 뜻 하나로 묶을 때 `@Embeddable`을 써요. 표는 그대로이고 자바에서만 묶여요.

![[jpa-11-7_주소를_함께_가리켜요.svg]]

`two.address = one.address`는 주소를 복사한 것이 아니라 **같은 객체를 가리키게** 한 거예요. 표준은 값 타입 객체를 여러 엔티티가 공유하지 말라고 정해요. record는 안의 값을 바꿀 수 없으니 새 값으로 갈아 끼우는 길밖에 없어요.

**코드: 새 주소로 갈아 끼우기**

```java src=Ch11ValueTest#replace
Shop one = em.find(Shop.class, 1L);
// 새 값으로 바꿔 끼워요
one.address = new Address(one.address.city(), "2층");
```

**정확히 말하면** 묶인 열이 **모두** `NULL`이면 Hibernate는 빈 객체가 아니라 `null`을 돌려줘요. `office.address.city()`에서 `NullPointerException`이 날 수 있어요.

> [!note]- 더 깊이: 바꿀 수 있는 주소와 record 주소의 매핑
> ```java src=Ch11ValueTest#embeddable
> // 바꿀 수 있는 값 타입: 공유하면 위험해요
> @Embeddable static class MutableAddress {
>     String city;
>     String detail;
>     MutableAddress() {}
>     MutableAddress(String city, String detail) {
>         this.city = city;
>         this.detail = detail;
>     }
> }
> 
> // 바꿀 수 없는 값 타입: 통째로 바꿔 끼워요
> @Embeddable record Address(String city, String detail) {}
> 
> @Entity(name = "Office") static class Office {
>     @Id Long id;
>     @Embedded MutableAddress address;
>     Office() {}
>     Office(Long id, MutableAddress address) { this.id = id; this.address = address; }
> }
> 
> @Entity(name = "Shop2") static class Shop {
>     @Id Long id;
>     @Embedded Address address;
>     Shop() {}
>     Shop(Long id, Address address) { this.id = id; this.address = address; }
> }
> ```

> [!quote]- 실행 기록 원본: 같은 주소 객체를 함께 쓴 결과
> ```java src=Ch11ValueTest#shared
> v.run(em -> {
>     MutableAddress same = new MutableAddress("가람시", "1층");
>     em.persist(new Office(1L, same));
>     em.persist(new Office(2L, same));   // 같은 객체를 함께 써요
> });
> v.run(em -> {
>     Office one = em.find(Office.class, 1L);
>     Office two = em.find(Office.class, 2L);
>     two.address = one.address;   // 주소를 "복사"한 줄 알았어요
>     one.address.detail = "2층";   // 1번만 옮기려고 했어요
> });
> ```
>
> **결과**
>
> ```text out=11-shared
> UPDATE 2번. 1번 = 2층, 2번 = 2층
> record로 바꾸면: 1번 = 2층, 2번 = 1층
> 모든 열이 NULL인 값 타입을 다시 읽으면: null
> ```

### 값 목록이 `List`면 하나를 빼도 전부 지우고 다시 넣어요

엔티티 없이 문자열 여러 개를 딸린 표에 저장하려면 `@ElementCollection`을 써요.

![[jpa-11-8_하나를_뺐을_때.svg]]

순서 열이 없는 `List`는 같은 값이 두 번 들어 있을 수 있어서, 어느 행이 어느 원소인지 DB에서 짚어낼 수 없어요. `Set`은 값이 겹치지 않으니 그 행만 지워요. 태그가 천 개라면 `List`에서 하나를 빼는 데 천 번 가까운 `INSERT`가 필요해요.

**코드: 값 목록을 `List`와 `Set`으로 매핑하기**

```java src=Ch11ValueTest#element-collection
@Entity(name = "Bag1") static class WithList {
    @Id Long id;
    // 순서 열이 없는 List
    @ElementCollection List<String> tags = new ArrayList<>();
}

@Entity(name = "Set1") static class WithSet {
    @Id Long id;
    @ElementCollection Set<String> tags = new HashSet<>();
}
```

원소가 많아지거나 원소 하나하나의 이력을 알아야 하면 값 목록 대신 **엔티티**로 만들어요([[JPA-4부_관계의_주인과_변경_전파#^jpa-14|14장]]).

> [!quote]- 실행 기록 원본: 하나를 뺐을 때의 SQL
> ```text out=11-collection
> List에서 하나를 뺐을 때
>  1  delete from Bag1_tags where Bag1_id=?
>       바인딩 1  → 바뀐 행 3
>  2  insert into Bag1_tags (Bag1_id,tags) values (?,?)
>       바인딩 1 | 역  → 바뀐 행 1
>  3  insert into Bag1_tags (Bag1_id,tags) values (?,?)
>       바인딩 1 | 실내  → 바뀐 행 1
>  4  [commit]
> 
> Set에서 하나를 뺐을 때
>  1  delete from Set1_tags where Set1_id=? and tags=?
>       바인딩 1 | 야간  → 바뀐 행 1
>  2  [commit]
> ```

### 큰 글과 JSON은 DB마다 다른 타입이 돼요

| 매핑 | MySQL | PostgreSQL |
|---|---|---|
| `@Lob String` | `longtext` | **`oid`** |
| `@JdbcTypeCode(SqlTypes.JSON)` | `json` | `jsonb` |
| `@Column(length = 5000)` | `varchar(5000)` | `varchar(5000)` |

`oid`는 본문을 다른 곳에 두고 번호만 저장하는 방식이라, 표를 직접 조회하면 글 대신 숫자가 보여요. PostgreSQL에서 긴 글을 담을 때는 `@Lob` 대신 `text` 열과 긴 `length`를 쓰는 편이 다루기 쉬워요. **`@Lob`이 이식성을 보장해 주지는 않아요.**

JSON은 안의 값 하나만 바꿨는데도 **전체가 다시 저장됐어요.** 두 요청이 서로 다른 키를 고치면 나중에 저장한 쪽이 앞의 변경을 지워요. 조건으로 자주 찾거나, 합계를 내거나, 외래키가 필요한 값은 열로 꺼내 두세요.

**정확히 말하면** JSON 매핑은 표준이 아니라 **Hibernate 기능**이에요.

> [!quote]- 실행 기록 원본: 만들어진 표와 JSON을 고친 SQL
> ```java src=Ch11TimeTest#lob-json
> @Entity(name = "Note") static class Note {
>     @Id Long id;
>     String title;                                         // 길이를 안 정하면 255
>     @Column(length = 5000) String body;
>     @Lob String article;
>     // Hibernate 기능이에요
>     @JdbcTypeCode(SqlTypes.JSON) Map<String, Object> options;
> }
> ```
>
> **MySQL**
>
> ```text out=11-json
> 만들어진 표: create table Note (id bigint not null, body varchar(5000), title varchar(255), article longtext, options json, primary key (id)) engine=InnoDB
> 값 하나를 바꿨을 때
>  1  select n1_0.id,n1_0.article,n1_0.body,n1_0.options,n1_0.title
>       from Note n1_0
>       where n1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  update Note set article=?,body=?,options=cast(? as json),title=? where id=?
>       바인딩 null | null | {"seat":4,"helmet":true} | null | 1  → 바뀐 행 1
>  3  [commit]
> ```
>
> **PostgreSQL**
>
> ```text out=postgres/11-json
> 만들어진 표: create table Note (id bigint not null, body varchar(5000), title varchar(255), article oid, options jsonb, primary key (id))
> 값 하나를 바꿨을 때
>  1  select n1_0.id,n1_0.article,n1_0.body,n1_0.options,n1_0.title
>       from Note n1_0
>       where n1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  update Note set article=?,body=?,options=?,title=? where id=?
>       바인딩 null | null | {"seat":4,"helmet":true} | null | 1  → 바뀐 행 1
>  3  [commit]
> ```

### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 미정 요금을 0으로 저장해요 | 평균 요금과 무료 건수가 틀려요 | `NULL`과 `CHECK`를 써요 |
| `@Enumerated`를 적지 않아요 | 상수를 끼워 넣은 다음 배포에서 뜻이 바뀌어요 | `STRING` 또는 `@EnumeratedValue`를 적어요 |
| `LocalDateTime.now()`를 저장해요 | 서버 시간대가 다르면 시각이 어긋나요 | `Instant`를 써요 |
| `between`으로 월말 23:59:59까지 물어요 | 소수 초가 있는 대여가 빠져요 | `>=`와 `<`로 물어요 |
| 값 타입 객체를 공유해요 | 한쪽을 고치면 다른 쪽도 바뀌어요 | record로 만들어요 |
| `double`로 금액을 계산해요 | 합계가 1원씩 어긋날 수 있어요 | 정수 또는 `BigDecimal`을 써요 |

### 더 나은 선택

| 값 | 선택 | 조건과 비용 |
|---|---|---|
| 돈 | 원화는 정수 | 통화가 여럿이면 금액과 통화를 묶은 `Money` 값 타입으로 만들어 서로 다른 통화를 더하지 못하게 해요 |
| 시간 | 일어난 일은 `Instant`로 저장하고, 물어볼 때 지역 시간대로 바꿔요 | "한국 날짜"로 자주 묶으면 날짜 열을 하나 더 둘 수 있어요. 두 열이 어긋나지 않게 관리해야 해요 |
| 코드값 | 우리가 정하는 값은 enum | 밖에서 들어오는 값은 변환기와 "모르는 값" 처리까지 해요 |
| JSON | 모양이 자주 바뀌고 통째로 읽고 쓰는 설정값에만 | 안의 값으로 찾거나 더해야 하면 열로 꺼내요 |

### 스스로 확인하기

**직접 바꿔 볼 과제**: 월 경계 실험에서 `>= :from and < :until`을 `between :from and :until`로 바꾸면 어느 대여가 더 들어올까요? 6월과 7월 통계를 더하면 어떻게 되나요? [[JPA_연습문제#^ex-11|연습문제 11]] · [[JPA_연습문제_해설#^sol-11|해설 11]]

**면접 질문**: "`LocalDateTime`과 `Instant` 중 무엇을 엔티티에 쓰시겠어요?"
- 꼬리 질문: `EnumType.ORDINAL`은 왜 위험한가요? `STRING`이면 아무 문제가 없나요?
- 꼬리 질문: 요금 열을 `int`로 매핑하면 어떤 상황에서 문제가 생기나요?
- 답과 채점 기준: [[JPA_면접_질문#^iv-11|면접 질문 11]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 0과 모름, 순간과 벽시계 글자는 다른 것이니 다른 타입으로 담아요.
2. 기간은 시작을 포함하고 끝을 포함하지 않게 물어요.
3. 값 타입은 바꿀 수 없게 만들고 통째로 갈아 끼워요.

**다음 장으로 넘어갈 기준**: "6월 30일 밤 11시 59분 대여"가 저장, 조회, 통계에서 어떤 값이 되는지 끝까지 따라갈 수 있으면 3부를 마쳐도 돼요.

### 출처

- 값 타입은 공유하지 않는다: [Jakarta Persistence 3.2 명세 2.7절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a487), enum의 기본값은 [11.1.18절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14719), `@EnumeratedValue`는 [11.1.19절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14720), 변환기는 [11.1.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14398)
- `Instant`를 UTC로 저장하는 기본값: [Hibernate 7.4 설정 `preferred_instant_jdbc_type`](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.type.preferred_instant_jdbc_type), 시간대 설정은 [사용자 안내서의 특정 시간대 사용](https://docs.hibernate.org/orm/7.4/userguide/html_single/#basic-datetime-time-zone)
- `TIMESTAMP`와 `DATETIME`의 시간대 처리, 소수 초 반올림: [MySQL의 날짜와 시간 타입](https://dev.mysql.com/doc/refman/8.4/en/datetime.html), [소수 초](https://dev.mysql.com/doc/refman/8.4/en/fractional-seconds.html)
- 직접 실행: `Ch11FeeAndMidnightTest` 2개, `Ch11ValueTest` 8개, `Ch11TimeTest` 4개 테스트. 변환기를 시작할 때 부르는 동작과 `LocalDateTime`의 변환은 Hibernate 7.4.15에서 관찰한 결과예요

---

이전: [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태|2부]] · [[JPA_학습_로드맵|학습 로드맵]] · 다음: [[JPA-4부_관계의_주인과_변경_전파|4부. 관계의 주인과 변경 전파]]
