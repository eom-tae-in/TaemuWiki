# 02 · JPA & ORM A to Z

## 백엔드 개발자를 위한 교재 집필 지시서

너는 Java 백엔드 개발자에게 데이터 접근을 가르치는 엔지니어다. 이 파일을 작업 지시서로 삼아 한국어 교재 《JPA & ORM A to Z — 객체를 바꾸면 언제 SQL이 실행될까?》를 집필하라. 이전 교재나 별도의 저장소 없이 시작할 수 있게 데이터, 질문, 실습 계약, 검산 예제와 참고자료를 이 파일에 포함했다.

**첫 실행이라면 아래 두 줄과 질문으로 00장 본문부터 시작하라.** 독자가 먼저 결과를 예상하도록 한 다음 전체 지도를 짧게 보여 주고, 바로 첫 실험을 완성하라. 이 지시서를 요약하거나 목차만 만든 채 끝내지 마라. 이미 집필 중이라면 10절의 재개 절차를 따른다.

```java
Station station = em.find(Station.class, new StationId("A", "S1"));
station.rename("가람역 2번 출구");
```

> `save()`를 호출하지 않았는데 대여소 이름이 바뀐다. 그런데 `UPDATE`가 로그에 찍힌 다른 실행에서는 원래 이름이 남았다. 두 결과가 모두 가능하다면 무엇을 더 확인해야 할까?

이 두 줄은 서비스 메서드의 일부다. 처음 읽는 사람에게 `em`, `Station`, `StationId`가 각각 무엇인지, 어떤 조건에서 이 코드가 실행되는지 먼저 설명하라. 완성한 프로젝트에는 필요한 선언과 테스트를 모두 제공하라.

## 1. 독자, 범위, 학습 목표

독자는 Java·Kotlin·Spring을 공부한 주니어 백엔드 개발자다. 단순한 SQL은 읽을 수 있지만 영속성 컨텍스트, 프록시, 변경 감지, 트랜잭션 전파를 정확히 설명하기 어려울 수 있다. 선행 Database & SQL 교재의 가상 공공자전거 사례인 ‘돌멩이 서비스’를 이어 쓰되, 이번 교재만 읽어도 이해할 수 있게 필요한 DB 원리를 그 자리에서 복습하라. 실제 서비스의 구현으로 단정하지 마라.

독자가 완주 후 남의 코드에서도 다음 여섯 가지를 해낼 수 있어야 한다.

1. Java 객체의 상태, 영속성 컨텍스트가 관리하는 값, 이미 실행된 SQL, 다른 트랜잭션에서 확인한 커밋 결과를 분리해 설명한다.
2. 테이블의 기본키·외래키와 객체가 참조하는 방향을 보고 어떤 필드의 변경이 어느 열에 기록되는지 예측한다.
3. `persist`, `merge`, `save`, `flush`, `clear`, `commit`을 구분하고 추가 조회나 의도하지 않은 덮어쓰기를 재현한다.
4. API 한 건의 데이터 접근을 따라가며 쿼리 실행 횟수, DB가 돌려준 행 수, Java 객체 수, 응답 DTO 수를 각각 측정한다.
5. 조회 정확성, 쓰기 정합성, 실행 비용을 함께 검토해 엔티티 조회, DTO, JPQL, Querydsl, 네이티브 SQL 또는 JDBC 중 적절한 방식을 고른다.
6. 오류를 재현하는 테스트를 먼저 만들고, 수정한 뒤 별도 트랜잭션과 독립 SQL로 최종 상태를 확인한다.

### 1.1 무엇이 누구의 책임인가

| 구분 | 이 책에서 답할 질문 |
|---|---|
| ORM | 객체의 정체성·참조·상속을 행·외래키·테이블로 옮기면 어떤 간극이 생기는가? |
| Jakarta Persistence, 통상 JPA | 애플리케이션이 이식 가능한 표준 계약으로 기대할 수 있는 범위는 어디까지인가? |
| Hibernate ORM | 선택한 구현체가 실제로 어떤 SQL을 만들고 언제 프록시·스냅샷·배치를 사용하는가? |
| Spring Data JPA | 저장소 인터페이스와 `save`, 파생 쿼리, 페이지 응답을 어떤 절차로 처리하는가? |
| Spring Framework와 Spring Boot | 트랜잭션 경계·프록시·예외 변환·자동 설정·테스트 환경은 어디에서 결정되는가? |
| JDBC 드라이버와 DB | 바인딩, 전송, 실행 계획, 잠금, 제약, 커밋과 롤백은 어디에서 관찰할 수 있는가? |

같은 동작을 설명하더라도 **표준 계약, Hibernate 구현, Spring의 기본 동작, DB의 보장, 교재의 설계 선택**을 구분하라. 모든 문장에 꼬리표를 붙일 필요는 없다. 행동이 달라지는 경계에서만 주체와 조건을 명시하라.

### 1.2 기준 환경

- 기본 코드에는 Java 21, Gradle Wrapper, Spring Boot 4.1 계열의 정식 패치 한 개, Jakarta Persistence 3.2, Spring Data JPA와 Hibernate ORM을 사용한다. 기본 패치 후보는 Boot 4.1.3이다. 실제 생성 시점에 의존성 관리표와 저장소에서 호환성을 재확인하고 사용한 패치를 고정하라. 사용한 Gradle·JDK·플러그인·드라이버 버전도 남겨라.
- Spring Boot의 의존성 관리에 맞는 조합부터 사용한다. 라이브러리별 최신 버전을 각각 끼워 맞추지 마라. `dependencyInsight` 등으로 실제 런타임 의존성을 확인하고, `jakarta.persistence`와 과거 `javax.persistence` 예제를 혼용하지 마라. 접근 가능한 환경이 다르면 검증 가능한 조합을 선택한 근거와 바뀐 부분을 기록한다.
- 주 실습 DB는 MySQL 8.4의 InnoDB, 비교 DB는 PostgreSQL 17이다. 애플리케이션과 세션의 시간 기준은 UTC로 통일한다. H2나 다른 로컬 DB를 보조로 썼다면 그 결과로 운영 DB의 잠금·타입·실행 계획을 입증했다고 쓰지 마라.
- 본문은 Java로 일관되게 전개하라. Kotlin은 같은 매핑을 옮길 때 기본 생성자, final, 변경 가능한 속성, 동등성, 지연 로딩에서 차이가 발생하는 부분을 비교한다. 모든 코드를 두 번 쓸 필요는 없다.
- Querydsl은 핵심 JPA 실습과 빌드를 분리할 수 있게 설계한다. 선택한 배포판, Jakarta 지원 아티팩트, 어노테이션 프로세서, 생성 코드 경로와 빌드 결과를 기록하라. 호환성 확인에 실패하면 동적 검색 요구를 Criteria 또는 Specification으로도 완성하고 Querydsl 예제의 미검증 범위를 남겨라.

## 2. 독자가 읽고 예측하고 확인하는 순서

각 장은 독자가 실무에서 겪을 질문 하나로 시작한다. **쉬운 답 → 작은 입력 → 실행 결과 예상 → 원리 → 관찰 → 반례 → 설계 판단** 순으로 깊게 들어가라. 입문자가 처음부터 하이버네이트 내부 클래스와 설정을 외우게 하지 마라.

| 단계 | 집필 기준 |
|---|---|
| 무엇이 문제인가 | 전제 조건, 독자의 예상, 이 장을 마치면 할 수 있는 일을 첫 화면에 담는다. |
| 눈으로 따라가기 | 소수의 행과 5~15줄 안팎의 핵심 코드를 먼저 제시한다. 비유를 사용했다면 그 비유가 맞지 않는 지점을 밝힌다. |
| 실행 직전 | 어느 메서드가 트랜잭션을 여는지, 객체가 관리 상태인지, 어떤 연관이 로딩됐는지 예측한다. |
| 실행 직후 | Java 코드의 단계, 발생 SQL과 바인딩의 의미, DB가 읽거나 바꾼 행, 반환값을 대응시킨다. |
| 틀리기 쉬운 경우 | 조건 하나만 바꾼 실패 예와 최소 재현 테스트를 넣는다. 실패가 관찰되지 않았다면 실제 이유를 조사한다. |
| 더 나은 선택 | 대안의 결과 동등성, 구조 복잡도, 읽기·쓰기 비용, 테스트 가능성, 채택을 미룰 조건을 함께 비교한다. |
| 스스로 확인하기 | 직접 바꾸는 과제 한 개와 별도 해설, 면접 질문과 꼬리 질문, 핵심 세 문장, 다음 장으로 넘어갈 기준을 남긴다. |

### 2.1 설명의 모범 예시

“영속성 컨텍스트가 알아서 처리한다”에서 멈추지 마라. 예를 들어 다음과 같이 설명하라.

> 트랜잭션 안에서 대여소 한 건을 읽어 왔다. 지금 바꾼 것은 Java 객체의 이름이다. 이 객체를 관리하는 영속성 컨텍스트가 DB와 상태를 맞추는 시점에 변경된 값이 SQL로 반영될 수 있다. 이때 SQL이 실행됐다는 기록만 보고 다른 요청도 새 이름을 본다고 결론 내리기는 이르다. 마지막에 커밋했는지, 어느 트랜잭션에서 다시 읽었는지 확인해 보자.

그 다음에는 말로 끝내지 말고 아래 형식으로 단계별 관측표를 채워라. 쿼리 횟수는 측정 방식을 설명한 뒤 적는다.

| 단계 | Java 참조·값 | 관리 여부 | SQL과 발생 이유 | 현재 트랜잭션에서 읽은 값 | 종료 후 새 트랜잭션의 값 |
|---|---|---|---|---|---|
| 조회 → 수정 → 명시적 flush → 롤백 | 단계별로 분리 | `contains` 등 | 예측과 관찰을 구분 | 읽는 방법을 표시 | 새 영속성 컨텍스트에서 판정 |

상태 전이는 상태도, 객체와 테이블은 두 그림, 요청 흐름은 시퀀스 다이어그램, 경쟁 상황은 두 세션 시간표로 나타내라. Mermaid 한 그림에 한 관계를 담고 가로 주요 요소는 다섯 개 이내로 유지하라. 모든 그림에는 읽는 순서와 결론을 덧붙여라.

## 3. 전체 집필 지도 · 9부 36장

장 번호 00~35를 유지하라. 이 절의 마지막 열은 **독자가 실제로 보여 줘야 할 결과**다. 주제를 한 문장으로 언급하는 것만으로 완료 처리하지 마라. 4~8절의 공통 실습을 해당 장에서 단계적으로 완성한다.

### 1부 · 코드 두 줄에서 시작하기

| 장 | 핵심 질문 | 원리와 완료 과제 |
|---|---|---|
| 00 | `save` 없이 이름을 바꿨는데 정말 저장됐을까? | 첫 코드의 결과를 먼저 예상한다. 정상 커밋과 명시적 flush 후 롤백을 같은 데이터로 비교하고, 새 트랜잭션에서 최종 이름을 확인한다. 복합키 문법은 준비 코드로 제공하고 원리는 뒤에서 푼다. |
| 01 | JDBC로도 되는데 ORM은 무엇을 맡을까? | 한 건의 조회·수정을 JDBC와 JPA로 나란히 구현한다. 객체 그래프, 동일성, 값 복사, 관계형 조인, SQL 제어, 반복 코드의 차이와 ORM을 생략할 조건을 적는다. |
| 02 | Repository 메서드에서 DB까지 누가 누구를 부를까? | Repository 프록시, 구현 메서드, 트랜잭션 관리자, EntityManagerFactory·EntityManager, Session, DataSource·풀, 드라이버와 DB의 역할을 그린다. 실제 연결을 확보·반환하는 시점을 객체 생성 시점과 구분한다. |
| 03 | 로그 한 줄로 어디까지 알 수 있을까? | 최소 실행 프로젝트를 재현한다. 스키마·시드 적용, 매핑 검사, SQL·바인딩 관찰, 통계 초기화, 테스트와 검증 SQL의 분리까지 마친다. 첫 장의 결론을 독자가 스스로 확인하게 한다. |

### 2부 · 객체의 생명주기와 트랜잭션 안의 상태

| 장 | 핵심 질문 | 원리와 완료 과제 |
|---|---|---|
| 04 | 같은 ID를 두 번 읽었는데 왜 같은 객체일까? | 비영속·관리·준영속·삭제 상태, 컨텍스트 수명, 1차 캐시, `find`·JPQL·`getReference`, `contains`를 다룬다. 동일 컨텍스트와 새 컨텍스트의 참조 동일성, DB 접근, 값 동등성을 따로 판정한다. |
| 05 | `save`는 INSERT일까, UPDATE일까? | `persist`와 `merge`, 원본과 반환 참조, 신규 판정, 직접 할당 ID, nullable 버전 속성, `Persistable`을 비교한다. ID가 이미 들어 있는 새 객체와 실제 준영속 객체를 구분하는 테스트를 작성한다. |
| 06 | 값은 바뀌었는데 UPDATE는 왜 뒤늦게 나갈까? | 변경 감지, 스냅샷 비교와 바이트코드 향상 옵션, 쓰기 지연, flush 모드, JPQL과 네이티브 쿼리 전 동기화, ID 생성 전략의 영향을 다룬다. 변경 없음·조회 전·명시적 flush·커밋 결과를 비교한다. |
| 07 | `clear`를 했더니 무엇이 사라졌을까? | `detach`·`clear`·`refresh`·`remove`·`close`의 범위, 반영되지 않은 수정, 롤백 이후 객체의 상태, 오래된 DTO 덮어쓰기를 실험한다. 명시적 flush와 clear의 순서를 바꿔 차이를 관찰한다. |

### 3부 · 정확한 엔티티와 키 설계

| 장 | 핵심 질문 | 원리와 완료 과제 |
|---|---|---|
| 08 | 좋은 엔티티는 테이블을 그대로 복사하면 될까? | 엔티티와 값 타입, 기본 생성자, 접근 방식, 필드와 프로퍼티, 변경 메서드, 불변 조건, DTO의 책임을 구분한다. `@Table`·`@Column` 설정과 실제 DDL, Bean Validation과 DB 제약의 적용 시점을 비교한다. |
| 09 | ID를 언제 알게 되며 왜 성능에 영향을 줄까? | 직접 할당, IDENTITY·SEQUENCE·TABLE·UUID·AUTO의 지원 조건, 키 할당 시점, 할당 크기, 롤백과 번호 공백, INSERT 배치를 비교한다. 지원하지 않는 시퀀스를 특정 엔진의 예로 제시하지 마라. |
| 10 | A 지역 S1과 B 지역 S1을 어떻게 구분할까? | 복합키, `@EmbeddedId`와 `@IdClass`, 직렬화·생성자 요구사항의 버전 차이, 값 동등성, 프록시와 `equals/hashCode`, 생성 전 ID와 Set을 다룬다. 같은 지역 번호와 다른 지역 번호를 이용해 교차 오염을 검사한다. |
| 11 | 돈과 시간, 코드값, 주소를 어떻게 옮길까? | `@Embeddable`, 값 복사, 값 타입 컬렉션, enum, AttributeConverter, 정밀도, LocalDateTime·Instant, NULL과 0, DB 시간대, LOB·JSON의 이식성을 다룬다. 무료 반납·미정 요금, 자정 경계를 저장 후 재조회한다. |

### 4부 · 관계의 주인과 변경 전파

| 장 | 핵심 질문 | 원리와 완료 과제 |
|---|---|---|
| 12 | 객체가 가리키는 방향과 외래키 방향은 왜 다를까? | 단방향과 양방향, 다대일·일대다, `mappedBy`, 연관관계 주인, 연관 편의 메서드를 다룬다. 한쪽 컬렉션만 바꾼 경우와 FK를 쓰는 쪽까지 바꾼 경우를 flush·재조회로 비교한다. |
| 13 | 복합 외래키에서 지역 열은 누가 쓸까? | 5절의 `tenant_id` 중복 매핑 문제를 실제 테이블로 해결한다. 읽기 전용 연관과 쓰기 필드의 동기화, 조인 열 쌍, 복합 FK, 파생 식별자일 때의 `@MapsId`를 구분한다. 지역을 생략한 잘못된 조인을 반례로 든다. |
| 14 | 부모를 저장·삭제하면 자식도 따라가야 할까? | cascade의 각 연산, orphanRemoval, DB의 외래키 삭제 규칙, 벌크 삭제를 비교한다. 부모 전용 생명주기인 임시 항목과 독립적인 결제 이력에 적용할 정책을 구별한다. 삭제 시연에는 폐기 가능한 별도 데이터를 쓴다. |
| 15 | 일대일·다대다·상속을 언제 다른 구조로 바꿀까? | 일대일의 선택성·공유 PK, 다대다 연결 엔티티, 상속 전략, `@MappedSuperclass`와 합성, 영속 객체 경계와 집합체를 비교한다. 관계에 속성이 추가됐을 때의 스키마와 SQL 변화를 그린다. |

### 5부 · 조회를 설계하는 도구

| 장 | 핵심 질문 | 원리와 완료 과제 |
|---|---|---|
| 16 | JPQL에는 왜 테이블명 대신 엔티티명이 나올까? | JPQL·HQL·SQL을 비교한다. 경로 표현식, 암묵적 조인, 파라미터, NULL, 집계·그룹화·HAVING, 서브쿼리, 결과 타입과 0건·복수 건의 동작을 예제로 보여 준다. 표준 밖의 문법은 표시한다. |
| 17 | Spring Data JPA가 메서드 이름에서 만드는 쿼리는? | 저장소 계층, 파생 쿼리 파싱과 중첩 속성 경로, 예약 메서드, `@Query`, 명명 쿼리, 파라미터와 정렬, 사용자 정의 저장소 구현을 비교한다. 메서드 이름이 길어질 때 대안을 선택한다. |
| 18 | 응답에 세 필드만 필요한데 엔티티를 모두 읽어야 할까? | 엔티티·스칼라·Tuple·생성자 표현식·인터페이스 프로젝션·record DTO·네이티브 매핑을 대조한다. 열 수와 객체 수, NULL·합계 반환 타입, 매핑 실패 지점을 보여 주고 5절의 청구액을 검증한다. |
| 19 | 선택 검색 조건이 다섯 개로 늘어나면? | Criteria, Specification, Querydsl의 조건 조립과 재사용을 비교한다. Q 타입 생성, 동적 조건, 서브쿼리, DTO 투영, 정렬 허용 목록, 필수 지역 필터 누락 방지를 실제 검색 API로 검증한다. |

### 6부 · 로딩, N+1, 페이지네이션

| 장 | 핵심 질문 | 원리와 완료 과제 |
|---|---|---|
| 20 | 필드 하나를 읽었는데 왜 SELECT가 나갈까? | 프록시와 바이트코드 향상, 지연·즉시 로딩의 계약, 초기화, 세션 종료 후 접근을 다룬다. 식별자·일반 속성·연관 컬렉션 접근을 나누고 디버거와 `toString`이 관찰을 바꾸지 않게 한다. |
| 21 | 대여가 네 건이면 항상 쿼리 다섯 번일까? | 6절의 통제 실험으로 단건 참조 대상 수와 컬렉션 소유자 수를 구별한다. 1차 캐시, 이미 로딩된 연관, 배치 크기와 캐시의 영향을 분리해 실측표를 작성한다. |
| 22 | 쿼리 한 번이 언제 더 비쌀까? | fetch join, EntityGraph의 fetch·load 의미, 배치 로딩, 서브셀렉트와 DTO 조회를 비교한다. to-many 두 개의 곱집합, bag 관련 제약, 부분 컬렉션 위험, SQL 행과 반환 엔티티 중복의 차이를 검증한다. |
| 23 | 결제 내역까지 읽으면서 대여 두 건씩 정확히 나누려면? | Page·Slice·Window, count 쿼리, offset과 키셋, 복합 정렬, ID 선조회 후 연관 조회를 비교한다. 컬렉션 fetch와 결과 제한을 함께 쓴 경우 실제 ORM 버전·방언의 SQL과 경고를 확인한다. |

### 7부 · 쓰기 경계와 동시성

| 장 | 핵심 질문 | 원리와 완료 과제 |
|---|---|---|
| 24 | `@Transactional`이 있는데 왜 예상대로 롤백되지 않을까? | 트랜잭션 프록시, 외부 호출과 자기 호출, 예외 타입과 롤백 규칙, 예외를 잡는 위치, rollback-only와 커밋 단계 실패, `readOnly`를 실험한다. 저장소 메서드와 서비스 경계를 구분한다. |
| 25 | 메서드가 둘이면 트랜잭션도 두 개일까? | REQUIRED·REQUIRES_NEW·NESTED의 논리·물리 경계, 저장점 지원 조건, 추가 커넥션 수요, 격리 수준, 비동기 실행·스레드 전환, 외부 API 대기의 영향을 비교한다. 지원하지 않는 동작을 성공한 예로 쓰지 마라. |
| 26 | 다른 사용자가 먼저 변경했다면 누가 성공할까? | `@Version`, 낙관적·비관적 잠금, `@Lock`, 조건부 UPDATE, 대기 제한과 교착, 실패 뒤 새 트랜잭션에서의 재시도를 다룬다. 객체의 버전과 DB의 실제 버전을 대조한다. |
| 27 | 벌크 UPDATE 이후 왜 화면에 옛 값이 나올까? | 엔티티 변경과 JPQL 벌크 DML, `@Modifying`의 flush·clear 설정, 버전 검사, 콜백과 감사, 삭제 방식 차이를 다룬다. 반영되지 않은 다른 수정의 유실과 오래된 객체의 재사용을 각각 막아라. |

### 8부 · 운영 가능한 코드로 다듬기

| 장 | 핵심 질문 | 원리와 완료 과제 |
|---|---|---|
| 28 | 10만 행을 저장하면 왜 메모리가 늘어날까? | `saveAll`, JDBC 배치, ID 전략, 영속성 컨텍스트 크기, 주기적 flush·clear, 트랜잭션 분할과 재시작을 비교한다. 대량 읽기에서는 스트림 수명, fetch size, 키셋과 리소스 반환을 함께 확인한다. |
| 29 | 엔티티를 API 응답에 그대로 넣으면 어떻게 될까? | OSIV 설정, 응답 직렬화 시 지연 로딩, 순환 참조, 응답 DTO 변환 위치, 1·2차 캐시·쿼리 캐시·애플리케이션 캐시의 경계를 설명한다. 같은 요청의 서비스 구간과 전체 HTTP 구간을 별도로 측정한다. |
| 30 | 배포 후 매핑과 데이터가 어긋나지 않게 하려면? | 스키마 이관과 검증, 명명 규칙, 감사·생명주기 콜백, 논리 삭제, 유일성·지역 격리, 데이터 보존을 다룬다. Kotlin 전환 시 no-arg·open 설정과 data class의 동등성·문자열 출력을 작은 비교 예제로 확인한다. |
| 31 | 초록색 테스트가 실제 저장 성공을 증명할까? | 순수 단위 테스트, `@DataJpaTest`, 통합 테스트와 실제 DB, Testcontainers, 자동 롤백과 캐시에 의한 거짓 성공을 다룬다. 명시적 flush, 새 컨텍스트, 완전한 커밋 뒤 별도 읽기를 구별해 의도적으로 틀린 구현을 잡는다. |

### 9부 · 돌멩이 서비스 통합 실전

| 장 | 핵심 질문 | 최종 과제 |
|---|---|---|
| 32 | 매출 통계의 2,500원을 ORM으로도 증명할 수 있을까? | 5절의 정답을 독립 SQL과 서로 다른 조회 방식 두 가지로 교차 검증한다. 결제 실패·분할·0건·다른 지역·고유 인원 반례를 포함하고 운영용 방식을 고른다. |
| 33 | 조회 API를 빠르게 만들면서 결과를 지켰을까? | 6절의 N+1과 페이지 경계 문제를 재현한 뒤 8절의 확장 데이터에서 측정한다. 첫 페이지·다음 페이지·동률·빈 페이지와 연관 컬렉션의 완전성을 확인한다. |
| 34 | 응답을 못 받아 다시 누른 대여 버튼은 안전할까? | 7절 T1~T7을 실제 트랜잭션 경계로 검증한다. 경쟁 요청과 재전송을 각각 식별하고 관찰한 SQL, 예외, 업무 결과, 최종 행을 연결한다. |
| 35 | 이 기능에 JPA를 어디까지 적용할까? | 엔티티 쓰기, 단순 조회, 통계, 대량 이관, 정합성 처리 각각에 적합한 접근법을 정한다. 잘못된 이름 변경, 느린 목록, 중복 대여 신고를 분리해 진단하고 00장의 질문에 답하면서 마친다. |

## 4. 실습 A · UPDATE가 보였는데 왜 이름은 그대로일까?

첫 장의 범위는 작게 유지하라. 5절의 `station` 테이블을 준비하고 A/S1과 B/S1만 표시한다. 첫 장에서 미리 필요한 복합키 클래스는 제공하되, 구현 세부는 10장으로 넘긴다.

### 4.1 첫 수업의 진행

1. 종이에 A/S1 ‘가람역’, B/S1 ‘강변’ 두 줄을 그린다. 그 옆에 Java 객체의 이름, DB에 보낸 SQL, 트랜잭션 종료 결과를 각각 적을 칸을 만든다.
2. `StationId`는 두 값을 모두 사용하는 복합키다. `Station.rename`은 매핑된 이름 필드를 실제로 바꾸는 메서드다. `em`은 현재 트랜잭션에 연결된 EntityManager다. 정상 수정을 허용하는 읽기·쓰기 트랜잭션을 사용한다.
3. 첫 코드 두 줄을 실행한 직후에는 Java에서 무엇이 달라졌는지 확인한다. SQL 시점 자체를 검증하는 도중에는 추가 JPQL이나 연관 로딩으로 관측을 바꾸지 마라.
4. `em.flush()` 직후의 SQL과 최종 커밋 또는 롤백을 분리해서 보여라. 같은 객체의 getter만 다시 호출하는 검증과 새 트랜잭션에서 직접 읽는 검증을 대조한다.

### 4.2 최소 실험 네 가지

모든 실험은 원래 이름으로 초기화하고 독립 실행한다. 이 표의 이름은 정해진 실험 조건에서 확인할 **기대 결과**다. 예상 SQL은 측정 로그와 구분한다.

| 실험 | 실행 순서 | 종료 뒤 A/S1 | 독자가 설명할 것 |
|---|---|---|---|
| A1 | 읽기·쓰기 트랜잭션 안에서 find → rename → 정상 커밋. save 생략 | 가람역 2번 출구 | 관리되는 엔티티의 변경이 반영되는 경로 |
| A2 | find → rename → 명시적 flush → 의도적으로 롤백 | 가람역 | SQL 실행과 확정의 차이 |
| A3 | find → detach → 준영속 원본의 rename → merge 없이 커밋 | 가람역 | 어느 객체를 누가 추적하고 있는가 |
| A4 | 트랜잭션 밖에 남은 준영속 객체의 이름을 ‘변경 1’로 수정 → 새 컨텍스트에서 merge → 원본만 ‘변경 2’로 수정 → 커밋 | 변경 1 | 원본과 반환된 관리 객체의 차이 |

네 실험 모두 B/S1은 ‘강변’으로 남아야 한다. A4에서 원본과 반환 객체에 대해 참조 비교, `em.contains`, 각각의 이름을 표로 보여라. 반환 객체를 수정한 경우도 후속 과제로 추가한다.

### 4.3 판정에 사용할 실행 경계

아래 코드는 **테스트 본문 발췌**다. 에이전트는 import, 빌드 파일, 주입할 의존성, 트랜잭션 설정, Station 매핑과 초기화를 포함한 실제 실행 테스트로 완성하라. 테스트 메서드 전체를 감싸는 외부 트랜잭션은 두지 않는다. 준비 데이터는 먼저 커밋한다. `tx`는 같은 데이터 소스의 Spring `TransactionTemplate`, `jdbc`는 `JdbcTemplate`이다. `em`은 Spring이 주입한 트랜잭션 범위의 공유 프록시를 사용한다.

```java
tx.executeWithoutResult(status -> {
    Station station = em.find(Station.class, new StationId("A", "S1"));
    station.rename("가람역 2번 출구");
    em.flush();
    status.setRollbackOnly();
});

String actual = tx.execute(status -> jdbc.queryForObject(
    "select name_ko from station where tenant_id = ? and station_id = ?",
    String.class, "A", "S1"));
assertEquals("가람역", actual);
```

A2는 롤백 뒤 이름만 확인하면 UPDATE가 한 번도 실행되지 않은 잘못된 구현도 통과할 수 있다. 다음 두 가지를 함께 검사하라.

- flush 뒤 롤백 전에 그 트랜잭션에서 UPDATE 실행을 확인한다. 필요하면 동일 물리 트랜잭션에 참여하는 JDBC 연결에서 이름을 읽고 실제로 ‘가람역 2번 출구’인지 확인한다. 검증 SELECT를 업무 SQL 집계에서 제외한다.
- 트랜잭션 템플릿 호출이 완전히 끝난 뒤 새 트랜잭션에서 원래 이름을 확인한다. 커밋 직전의 검사와 커밋 뒤의 검사를 혼동하지 마라.

## 5. 실습 B · 데이터 모델과 정확한 통계

이 절은 이전 Database & SQL 교재와 같은 지역·대여·결제 데이터를 사용한다. 00장에서는 station만, 08~15장에서는 매핑을, 16~23장에서는 조회를, 32장에서는 통계 검증을 완성하라.

### 5.1 기준 데이터

아래 SQL은 비어 있는 전용 실습 스키마에서 한 번 실행한다. 본문에서 아래 입력과 정답을 임의로 바꾸지 마라. 표준 시드와 반례 실습을 분리하라. MySQL에서는 InnoDB, UTF-8 계열 문자 집합과 세션 시간대 `+00:00`를 확인한다. PostgreSQL 비교에서는 zone 없는 TIMESTAMP 열에 UTC로 환산한 값을 넣는 규칙을 유지한다. 시간 매핑 선택, JDBC 왕복, DDL의 정밀도를 실제 테스트로 확인하라.

```sql
CREATE TABLE station (
    tenant_id  VARCHAR(8) NOT NULL,
    station_id VARCHAR(8) NOT NULL,
    name_ko    VARCHAR(40) NOT NULL,
    PRIMARY KEY (tenant_id, station_id)
);

CREATE TABLE rental (
    tenant_id   VARCHAR(8) NOT NULL,
    rental_id   VARCHAR(24) NOT NULL,
    station_id  VARCHAR(8) NOT NULL,
    rider_id    VARCHAR(24) NOT NULL,
    started_utc TIMESTAMP(0) NOT NULL,
    ride_state  VARCHAR(10) NOT NULL,
    fee_krw     INTEGER,
    PRIMARY KEY (tenant_id, rental_id),
    FOREIGN KEY (tenant_id, station_id)
        REFERENCES station (tenant_id, station_id),
    CHECK (
        (ride_state = 'OPEN' AND fee_krw IS NULL)
        OR
        (ride_state = 'CLOSED' AND fee_krw IS NOT NULL AND fee_krw >= 0)
    )
);

CREATE TABLE payment_attempt (
    tenant_id  VARCHAR(8) NOT NULL,
    attempt_id VARCHAR(24) NOT NULL,
    rental_id  VARCHAR(24) NOT NULL,
    pay_state  VARCHAR(12) NOT NULL,
    amount_krw INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, attempt_id),
    FOREIGN KEY (tenant_id, rental_id)
        REFERENCES rental (tenant_id, rental_id),
    CHECK (pay_state IN ('CAPTURED', 'FAILED')),
    CHECK (amount_krw > 0)
);

INSERT INTO station (tenant_id, station_id, name_ko) VALUES
    ('A', 'S1', '가람역'), ('A', 'S2', '도서관'),
    ('A', 'S3', '시청'),   ('A', 'S4', '공원'),
    ('B', 'S1', '강변');

INSERT INTO rental
    (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw)
VALUES
    ('A','R01','S1','U1','2026-05-17 14:59:59','CLOSED', 900),
    ('A','R02','S1','U1','2026-05-17 15:00:00','CLOSED',1000),
    ('A','R03','S1','U2','2026-05-18 00:00:00','CLOSED',1000),
    ('A','R04','S2','U1','2026-05-18 00:00:00','CLOSED', 500),
    ('A','R05','S2','U3','2026-05-18 14:59:59','CLOSED',   0),
    ('A','R06','S3','U4','2026-05-18 06:00:00','OPEN',  NULL),
    ('A','R07','S1','U1','2026-05-18 15:00:00','CLOSED', 700),
    ('B','R02','S1','U1','2026-05-17 15:00:00','CLOSED',8000);

INSERT INTO payment_attempt
    (tenant_id, attempt_id, rental_id, pay_state, amount_krw)
VALUES
    ('A','P01','R02','FAILED',  1000),
    ('A','P02','R02','CAPTURED', 600),
    ('A','P03','R02','CAPTURED', 400),
    ('A','P04','R03','CAPTURED',1000),
    ('A','P05','R04','CAPTURED', 200),
    ('B','P02','R02','CAPTURED',8000);
```

### 5.2 매핑 과제

| 엔티티 | 한 객체의 식별자 | 확인할 관계 |
|---|---|---|
| Station | `(tenant_id, station_id)` | 출발 대여소다. 대여가 없어도 독립적으로 존재한다. |
| Rental | `(tenant_id, rental_id)` | 같은 지역의 출발 Station을 참조한다. 요금 미정과 0원을 구분한다. |
| PaymentAttempt | `(tenant_id, attempt_id)` | 같은 지역의 Rental을 참조한다. 실패 시도도 이력으로 남긴다. |

- 기본 경로는 `@EmbeddedId`를 사용한다. 키 값의 공백·대소문자·정렬 규칙에 대한 Java와 DB의 동등성 가정을 명시한다. 지역 번호를 빠뜨린 `equals/hashCode`가 왜 잘못되는지 반례를 만든다.
- 복합 외래키는 양쪽 열 이름을 모두 명시한다. `tenant_id`가 식별자와 연관에 함께 등장한다. 같은 물리 열을 여러 속성이 동시에 쓰게 만들지 마라. 단순한 쓰기 소유권 예시는 ID가 지역 열을 쓰고, 별도의 기본 속성이 `station_id` 또는 `rental_id`를 쓰며 연관의 조인 열 전체는 읽기 전용인 방식이다. 이때 연관 setter만 바꾸면 생기는 불일치와 동기화 규칙도 검증한다.
- 양방향 탐색은 실제로 필요할 때만 도입하라. `Rental.attempts`를 쓰는 장에서는 `PaymentAttempt.rental`과의 매핑을 완성한다. 결제 이력을 임의로 삭제하는 cascade 기본값을 만들지 마라.
- 상태 문자열을 enum으로 읽고 쓰는 규칙과 허용되지 않은 코드의 처리, `fee_krw`의 nullable 매핑, 집계 반환 타입을 보여라. 서비스의 입력 DTO, 관리 엔티티, 읽기용 결과 DTO를 구분한다.
- 새 엔티티의 ID를 직접 할당할 때 Spring Data가 실제로 어떤 경로로 신규 여부를 판정하는지 확인한다. 시드 INSERT는 ORM 검증과 분리한다. 스키마 자동 생성에 기대어 기존 복합 제약이 사라지지 않게 하라.

### 5.3 질문과 검산 표

> A 지역에서 한국 시각 2026년 5월 18일에 대여를 시작하고 현재 스냅샷 기준 반납을 완료한 건을 출발 대여소별로 보여 줘. 실적이 없는 곳도 남기고, 청구·성공 결제·미수 금액과 고유 이용자 수를 함께 알려줘.

- 기간은 UTC `2026-05-17 15:00:00` 이상, `2026-05-18 15:00:00` 미만이다. 검색 대상은 `CLOSED`인 R02, R03, R04, R05다. R06은 아직 이용 중이다. R05는 0원으로 반납을 완료했다.
- 결제 시도 중 `CAPTURED`만 성공액에 포함한다. 결제에 성공한 적이 없으면 성공액은 0원이다. 미수액은 청구액에서 성공액을 뺀다. 금액은 정수 원이다. 이 데이터에는 환불·초과 결제가 없다. 결제일별 매출을 물으면 어떤 데이터가 더 필요한지 답하게 하라.
- 반납 대여를 기준으로 결제 시도를 **모두** 왼쪽 조인하면 R02가 세 행이 되어 총 여섯 행이다. 결제 성공만 조인 조건에 넣으면 다섯 행이다. 대여를 먼저 기준으로 정리한 결과는 네 건이다. 각 숫자가 나타내는 단위를 명시하라.

| 집계 단위 | 대여 | 고유 이용자 | 청구액 | 성공 결제 | 미수액 |
|---|---:|---:|---:|---:|---:|
| A/S1 가람역 | 2 | 2 | 2,000 | 2,000 | 0 |
| A/S2 도서관 | 2 | 2 | 500 | 200 | 300 |
| A/S3 시청 | 0 | 0 | 0 | 0 | 0 |
| A/S4 공원 | 0 | 0 | 0 | 0 | 0 |
| A 지역 합계 | 4 | 3 | 2,500 | 2,200 | 300 |

마지막 행은 별도의 지역 합계다. U1이 두 대여소에 등장하므로 대여소별 고유 이용자 수를 단순 합산하지 마라. S3에 반납 완료 기록이 없다는 사실과 S4에는 대여 기록 자체가 없다는 사실도 구분하라.

### 5.4 첫 번째 오답이 만들어지는 순간

```sql
SELECT r.tenant_id, r.rental_id, r.rider_id, r.fee_krw,
       p.attempt_id, p.amount_krw
FROM rental AS r
LEFT JOIN payment_attempt AS p
  ON p.tenant_id = r.tenant_id
 AND p.rental_id = r.rental_id
 AND p.pay_state = 'CAPTURED'
WHERE r.tenant_id = 'A'
  AND r.ride_state = 'CLOSED'
  AND r.started_utc >= '2026-05-17 15:00:00'
  AND r.started_utc <  '2026-05-18 15:00:00'
ORDER BY r.rental_id, p.attempt_id;
```

조인한 다섯 행의 요금을 더하면 3,500원이 된다. 결제 두 건이 있는 R02의 청구액이 반복되기 때문이다. `SUM(DISTINCT fee_krw)`로 해결하려 하면 R02와 R03의 1,000원이 합쳐져 1,500원이 된다. 같은 금액과 같은 대여는 다른 기준이다.

32장에서는 서로 다른 두 접근으로 답을 구하라.

1. **읽기용 DTO 조합**으로 대상 대여의 기본 정보와 대여별 성공 결제 집계를 받는다. 대여소 목록과 합쳐 실적 없는 곳도 보존한다. 지역·대여 복합키를 유지하고, 쿼리 사이에 데이터가 바뀔 수 있는 조건을 점검한다.
2. **DB에서 먼저 집계하는 SQL**로 결제 시도를 대여별 한 행으로 줄이고 대여·대여소와 결합한다. 네이티브 SQL 또는 JDBC를 사용할 때 매핑 책임과 변경 비용도 함께 보여라. JPQL·Hibernate HQL·Querydsl JPA에서 지원하는 문법 범위를 구분한다.

같은 결과를 만들기 위해 모든 결제 이력을 무제한 메모리에 쌓거나 대여별로 한 번씩 조회하지 마라. 조회 방식별 결과, 처리한 행 수, SQL 수, 객체 수, 변경 난이도를 비교하라.

### 5.5 독립 검산용 Java 프로그램

이 블록을 `JoinCheck.java`로 저장하면 Java 21에서 `java JoinCheck.java`로 실행할 수 있다. 앞 SQL의 예상 다섯 행을 직접 넣은 예다. 한 행의 의미를 배우는 작은 프로그램이므로 엔티티나 리포지터리의 동작을 검증했다고 해석하지 마라. 완성 교재에서는 실제 조회 결과를 같은 모양으로 변환해 비교하는 테스트도 넣는다.

```java
import java.util.*;

public class JoinCheck {
    record Key(String tenant, String rental) {}
    record Row(String tenant, String rental, String rider,
               int billed, String attempt, Integer paid) {}

    static long[] totals(List<Row> rows) {
        var bills = new HashMap<Key, Integer>();
        var riders = new HashSet<String>();
        var attempts = new HashSet<String>();
        long paid = 0;
        for (var row : rows) {
            if (!"A".equals(row.tenant())) {
                throw new IllegalArgumentException("unexpected tenant");
            }
            var key = new Key(row.tenant(), row.rental());
            Integer prior = bills.putIfAbsent(key, row.billed());
            if (prior != null && prior.intValue() != row.billed()) {
                throw new IllegalArgumentException("conflicting bill");
            }
            riders.add(row.rider());
            if ((row.attempt() == null) != (row.paid() == null)) {
                throw new IllegalArgumentException("incomplete payment");
            }
            if (row.attempt() != null) {
                if (!attempts.add(row.attempt())) {
                    throw new IllegalArgumentException("duplicate payment");
                }
                paid += row.paid();
            }
        }
        long billed = bills.values().stream().mapToLong(Integer::longValue).sum();
        return new long[] {rows.size(), bills.size(), riders.size(),
                           billed, paid, billed - paid};
    }

    public static void main(String[] args) {
        var rows = List.of(
            new Row("A", "R02", "U1", 1000, "P02", 600),
            new Row("A", "R02", "U1", 1000, "P03", 400),
            new Row("A", "R03", "U2", 1000, "P04", 1000),
            new Row("A", "R04", "U1",  500, "P05", 200),
            new Row("A", "R05", "U3",    0, null, null)
        );
        long[] actual = totals(rows);
        long[] expected = {5, 4, 3, 2500, 2200, 300};
        if (!Arrays.equals(actual, expected)) {
            throw new AssertionError(Arrays.toString(actual));
        }
        System.out.println(Arrays.toString(actual));
    }
}
```

순서대로 조인 행 수, 대여 건수, 고유 이용자 수, 청구액, 성공액, 미수액이다. 같은 결제 ID의 중복, 같은 대여 ID에 서로 다른 청구액, 다른 지역의 행이 들어오면 이 검사가 실패하는지 확인하라. 대여소별 결과와 권한 검증은 별도 테스트가 필요하다.

## 6. 실습 C · 네 건을 읽을 때 쿼리는 몇 번 실행될까?

### 6.1 결과를 먼저 고정하기

실습 B의 기간·지역·상태를 유지한다. 아래 JPQL의 엔티티명과 필드명은 권장 예시다. 실제 매핑과 일치시키고 시간과 상태 파라미터는 대응되는 Java 타입으로 바인딩하라.

```jpql
select r
from Rental r
where r.id.tenantId = :tenant
  and r.rideState = :closed
  and r.startedUtc >= :fromUtc
  and r.startedUtc < :untilUtc
order by r.startedUtc desc, r.id.rentalId desc
```

대여 네 건의 순서는 R05, R04, R03, R02다. 반환할 대여소 이름은 도서관, 도서관, 가람역, 가람역이다. 결제 시도 전체를 읽었을 때 대여별 시도 수는 각각 0, 1, 1, 3이다. 성공액은 0, 200, 1,000, 1,000원이다.

### 6.2 한 가지 조건만 바꾸는 측정

각 실험마다 새 영속성 컨텍스트를 사용한다. 초기 데이터와 검증 SQL은 측정에서 분리한다. 기준 실험에서 2차·쿼리 캐시와 배치 로딩을 비활성화하고, 연관은 지연 로딩 설정이 실제로 적용됐는지 확인한다. 요청 전에 대여소를 미리 읽지 않는다. `Page`의 별도 개수 조회가 섞이지 않도록 첫 실험은 단순 목록을 사용한다.

| 실험 | 기준 쿼리 이후 수행할 동작 | 단순한 개별 지연 로딩을 가정한 검증 가설 |
|---|---|---|
| C1 | 대여 목록 자체만 받고 기본 속성만 읽는다. | 목록 1회 |
| C2 | 네 대여에서 출발 대여소의 이름을 읽는다. | 목록 1회와 서로 다른 대여소 2곳 조회로 3회 가능 |
| C3 | 네 대여에서 결제 시도 컬렉션을 끝까지 순회한다. | 목록 1회와 소유자 4건의 컬렉션 조회로 5회 가능 |
| C4 | 같은 흐름에서 대여소 이름과 결제 시도를 모두 읽는다. | 위 조건으로 목록 1회, 대여소 2회, 컬렉션 4회로 7회 가능 |
| C5 | fetch join, EntityGraph, 배치 로딩, 전용 DTO를 각각 적용한다. | 실제 SQL과 행 수를 관찰한 후 비교한다. |

**1·3·5·7은 실험 가설이다.** 다른 결과를 얻으면 매핑, 프록시 초기화, 실제 fetch 전략, 이전 조회, 캐시, 로그 수집 범위부터 확인한다. 가설에 맞추려고 실행 기록을 바꾸지 마라. 같은 대여소를 네 번 참조한 것과 대여소가 네 곳인 경우도 비교한다.

### 6.3 행 증가와 페이지 제한

- 전체 결제 시도를 조인하면 R02의 세 시도와 R05의 빈 컬렉션을 포함해 여섯 행이 될 수 있다. 원본 SQL 결과, ORM이 반환한 루트 엔티티, 초기화한 자식 객체, 최종 DTO 각각의 수를 기록한다. 중복 제거가 어느 층에서 일어나는지 적는다.
- 결제 성공액만 보여 주려는 요구를 전체 연관 컬렉션의 로딩과 구별하라. 필터링된 일부 자식만 읽고 완전한 컬렉션으로 오해하는 경우를 다룬다. `DISTINCT`, `Set`, 즉시 로딩, OSIV를 모든 문제의 해결책처럼 소개하지 마라.
- 페이지 크기는 2다. 첫 페이지는 R05·R04, 다음은 R03·R02다. R04와 R03의 시각이 같아 시각 하나만 커서로 넘기면 한 건을 잃을 수 있다. 마지막 시각과 ID를 함께 사용하고, 조건의 괄호가 지역 필터를 우회하지 않는지 테스트하라.
- 컬렉션 fetch와 페이지 제한을 같이 쓸 때는 표준 명세의 보장 범위와 현재 Hibernate 버전·DB 방언이 생성한 SQL을 구분하라. 메모리 제한, SQL 재작성, 예외 여부를 실제로 관찰한다. “항상 메모리에서 페이징한다”라는 답을 암기시키지 마라.
- 대안은 정렬된 루트 ID를 먼저 구한 다음 해당 ID의 상세 정보를 조회하는 방식과 DTO 전용 조회다. 지역을 고정한 복합키의 조건, 두 번째 결과의 순서 복원, 빈 ID 목록, count 쿼리, 두 조회 사이의 변경을 포함한다.
- `Page`의 전체 건수, `Slice`의 다음 페이지 존재 여부, 커서 방식의 일관성 요구는 별개다. 같은 결과를 의미하는 두 방식을 비교할 때만 성능 숫자를 나란히 놓아라.

## 7. 실습 D · 두 사람의 경쟁과 한 사람의 재전송

### 7.1 스키마와 업무 규칙

쓰기 실습은 통계 데이터에서 분리한다. A와 B는 서로 다른 지자체다. 인증된 사용자 U1과 U2는 A 지역만 사용할 수 있다. 요청 경로의 지역만 믿고 승인하지 마라.

```sql
CREATE TABLE bike (
    tenant_id VARCHAR(8) NOT NULL,
    bike_id VARCHAR(24) NOT NULL,
    bike_state VARCHAR(12) NOT NULL,
    version_no INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, bike_id),
    CHECK (bike_state IN ('AVAILABLE', 'HELD')),
    CHECK (version_no >= 0)
);

CREATE TABLE approval (
    tenant_id VARCHAR(8) NOT NULL,
    approval_id VARCHAR(24) NOT NULL,
    rider_id VARCHAR(24) NOT NULL,
    operation_name VARCHAR(16) NOT NULL,
    idem_key VARCHAR(64) NOT NULL,
    bike_id VARCHAR(24) NOT NULL,
    held_version INTEGER NOT NULL,
    PRIMARY KEY (tenant_id, approval_id),
    UNIQUE (tenant_id, rider_id, operation_name, idem_key),
    UNIQUE (tenant_id, bike_id, held_version),
    FOREIGN KEY (tenant_id, bike_id) REFERENCES bike (tenant_id, bike_id)
);

INSERT INTO bike (tenant_id, bike_id, bike_state, version_no) VALUES
    ('A','B17','AVAILABLE',7),
    ('A','B18','AVAILABLE',7),
    ('B','B17','AVAILABLE',7);
```

- 최초 승인 때 A/B17은 `AVAILABLE·7`에서 `HELD·8`이 된다. 승인과 상태 변경은 함께 커밋한다. 승인이 의미하는 것은 자전거 확보다. 잠금장치가 실제로 열렸거나 요금이 결제됐다는 뜻은 아니다.
- 승인 ID는 예를 들어 R1이다. 중복을 판정하는 범위는 `(지역, 인증된 사용자, 작업 종류 APPROVE, 멱등 키)`다. 본문에서 달라질 수 있는 업무 입력은 자전거 번호뿐이다. 같은 범위와 입력의 재전송은 최초 승인 ID, 자전거 번호, 승인 당시 버전과 결과를 반환한다. HTTP 요청 ID는 매 시도마다 다를 수 있다.
- 아래 상태 코드는 가상 API 계약이다. 같은 키가 아직 처리 중이면 기다림 또는 결과 조회 중 선택한 방식을 명시하라. 성공한 작업을 다시 승인하지 마라. 지역 권한은 결과를 재사용하기 전에도 확인한다.

### 7.2 반드시 대조할 두 구현

**구현 1 · 관리 엔티티와 버전 검사**

`Bike`의 `version_no`를 `@Version`으로 매핑한다. 두 요청이 각각 다른 컨텍스트에서 같은 버전을 읽은 뒤 상태를 변경하도록 제어한다. 애플리케이션이 버전 필드를 임의로 올리지 마라. 실제 UPDATE의 조건, 영향 행 수, flush·commit 때 발생하는 충돌과 예외 변환을 관측한다. `approval.held_version`을 확정하는 시점과 두 변경이 함께 롤백되는지 확인한다.

**구현 2 · 조건부 단일 갱신**

다음 SQL과 동등한 저장소 연산을 작성하라. 한 건을 변경했는지 확인하고 승인 기록까지 같은 트랜잭션으로 처리하라. 아래 바인딩 이름은 의미를 설명하는 예시다.

```sql
UPDATE bike
SET bike_state = 'HELD', version_no = version_no + 1
WHERE tenant_id = :tenant AND bike_id = :bike
  AND bike_state = 'AVAILABLE' AND version_no = :expectedVersion;
```

일반 엔티티 변경과 벌크 갱신에서 버전 증가, 영속성 컨텍스트의 기존 객체, 콜백, 충돌 감지가 어떻게 다른지 확인하라. 변경 0건이 나왔을 때 기존 성공의 재전송, 다른 사용자의 선점, 오래된 버전, 대상 부재를 구분하라. 무조건 같은 오류를 반환하지 마라.

두 구현 모두 아래 시험을 적용한다. 비관적 잠금은 세 번째 비교안으로 다루되, 대기하는 세션과 잠금을 보유한 세션이 서로 영원히 기다리게 하는 시험 설계는 피한다.

### 7.3 독립 회귀 시험

시험별로 초기 상태를 재구성한다. 같은 행에 적힌 연속 요청만 이전 결과를 이어받는다.

| ID | 순서 | 성공 판정 |
|---|---|---|
| T1 | U1이 A/B17을 k1로 요청 | 201, 승인 1건, A/B17만 HELD·8 |
| T2 | T1 커밋 직후 응답 유실, 같은 요청 재전송 | 최초 승인 ID 반환, 총 1건·버전 8 |
| T3 | U1의 k1과 U2의 k2가 A/B17에 경쟁 | 한 명만 승인, 다른 요청은 409 BIKE_UNAVAILABLE |
| T4 | T1 후 U1이 같은 k1로 A/B18 요청 | 409 KEY_REUSED, A/B18은 AVAILABLE·7 유지 |
| T5 | U1이 B 지역 B17에 접근 | 403, 다른 지역의 데이터가 응답에 노출되거나 변경되지 않음 |
| T6 | 상태 갱신 후 승인 기록 커밋 전 예외, 이후 재시도 | 실패 직후 원래 상태와 승인 0건, 재시도 후 총 1건 |
| T7 | U1의 동일한 k1 요청 두 건이 완료 전에 겹침 | 대기 또는 조회로 수렴한 뒤 같은 승인 ID, 상태 전이 1회 |

- T3은 같은 자전거에 서로 다른 명령이 온 것이다. 승자를 미리 지정하지 않는다. T7은 같은 명령이 재전송된 것이다. 유일 제약만 두고 실패한 요청에 DB 오류를 그대로 반환하면 업무 계약이 충족되는지 따져라.
- 승인 기록은 성공 이력이다. 처리 중인 키를 따로 예약하려면 보완 테이블, 보류 상태의 수명과 복구 규칙을 설명하라. 같은 키와 다른 입력의 동시 도착, 유일 제약 실패 후 롤백, 새 트랜잭션에서 원래 결과 확인까지 다뤄라.
- 테스트 자체의 외부 트랜잭션 없이 초기 데이터를 먼저 커밋한다. 워커마다 별도의 트랜잭션과 영속성 컨텍스트를 사용한다. 실제 EntityManager 또는 관리 엔티티를 두 스레드에 넘기지 마라. 작업자 수와 커넥션 풀 여유를 확인하고, 장벽·래치 등으로 순서를 제어하며 모든 대기에 제한 시간을 둔다.
- T2는 **커밋을 마친 후 응답만 버리는** 시험이다. T6은 커밋 전에 예외를 일으킨다. 같은 위치에서 예외를 던져 두 시험을 대체하지 마라. T6에서는 SQL 실행 뒤에도 롤백되는 경계를 확인한다.
- 각 시도에 대해 트랜잭션, 키, 관측 버전, 발생 SQL, DB 예외, 업무 응답, 커밋 여부를 기록한다. 마지막 워커가 종료된 뒤 새 JDBC 조회로 자전거와 승인 레코드를 검증한다. 실패한 트랜잭션이나 이미 무효가 된 컨텍스트에서 재시도하지 마라.

## 8. 실습 E · 10만 건에서 유지되는 설계인가?

### 8.1 크기와 분포를 고정한 실험

실습 B와 같은 구조의 별도 실습 스키마를 사용한다. 소형 데이터를 초기화하거나 덮어쓰지 마라. A, B 지역마다 S1과 S2를 만들고 정수 `i = 0 ... 99,999`에 대해 `d = floor(i / 1000)`, `u = i mod 1000`으로 정의한다. 모든 기본값과 ID를 재현할 수 있는 생성기를 실습 파일로 제공하라.

| 열 | 생성 규칙 |
|---|---|
| 지역·대여소 | u가 800 미만이면 A, 그 외 B다. u를 100으로 나눈 나머지가 60 미만이면 S1, 그 외 S2다. |
| 대여·이용자 ID | 대여는 R과 i를 0으로 채운 6자리 숫자의 결합이다. 이용자는 U와 `i mod 997`의 결합이다. |
| 시작 시각 | UTC 2026-01-01 00:00:00에 d일과 `floor(u / 2) × 120`초를 더한다. |
| 상태·청구액 | i가 10의 배수면 OPEN과 NULL이다. 나머지는 CLOSED와 1,000원이다. |
| 결제 시도 | i의 일의 자리가 0 또는 2면 시도 없음, 1이면 1,000원 실패·600원 성공·400원 성공의 세 건, 3~9면 1,000원 성공 한 건이다. |
| 결제 ID | P와 6자리 i, 하이픈, 시도 순번을 이어 붙인다. 성공은 CAPTURED, 실패는 FAILED다. |

조회 범위는 A/S1, CLOSED, UTC 2026-02-01 00:00:00 이상 2026-02-08 00:00:00 미만이다. `started_utc DESC, rental_id DESC`로 정렬한다.

| 검산 대상 | 기대 결과 |
|---|---|
| 원본 데이터 | 대여 100,000건, 결제 시도 100,000건 |
| 조건에 맞는 전체 대여 | 3,024건 |
| 대상 대여의 결제 시도 | 3,360건, 시도가 없는 대여까지 LEFT JOIN한 결과는 3,696행 |
| 청구액·결제 성공액·미수액 | 3,024,000원 · 2,688,000원 · 336,000원 |
| 첫 20건 | 첫 ID R037759, 마지막 ID R037738 |

### 8.2 성능을 비교하는 규칙

- 먼저 같은 응답을 정의하라. 예를 들어 대여 ID·시각·대여소 이름·청구액·결제 성공액을 같은 순서로 제공한다. 전체 이력이 필요한 응답과 요약만 필요한 응답은 별도 실험으로 분리한다.
- 기준 구현과 개선안 두 가지 이상을 비교한다. 작은 페이지와 큰 페이지, 지연 로딩과 배치 로딩, 루트 ID 선조회와 DTO 전용 조회를 포함한다. 10만 건 전체에 개별 지연 로딩을 무리하게 실행할 필요는 없다. 측정 범위와 중단 조건을 정한다.
- 데이터, 인덱스, DB 설정, 캐시 상태, 풀 크기, 동시성, 측정 구간, 준비 실행, 반복 횟수를 기록한다. 측정 전후 결과의 키·순서·값·빈 컬렉션을 먼저 비교한다. 결과가 다른 두 구현의 개선율은 산정하지 마라.
- **인덱스 실험과 ORM 실험을 분리한다.** 먼저 양쪽 DB에서 실제 인덱스 목록을 확인한다. 결제 조인에 쓰는 `payment_attempt(tenant_id, rental_id)` 접근 경로가 있는지, 실행 계획에서 두 열을 함께 쓰는지 확인하라. 이미 동등한 인덱스가 있다면 중복 생성하지 마라. 인덱스를 바꿀 때는 조회 방식을 고정하고, ORM 조회 방식을 바꿀 때는 인덱스를 고정한다. 외래키용 인덱스가 자동 생성되는지는 DB별로 검증하라.
- SQL 원인 추적과 성능 측정을 분리한다. 디버그 로그를 켠 채 측정한 숫자 하나로 결론 내리지 마라. SQL 생성·준비 횟수, JDBC 실행 횟수, 배치 전송, 실제 DB 왕복을 같은 값으로 간주하지 않는다. 특히 StatementInspector와 Hibernate 통계가 관찰하는 범위를 구분하라.
- 각 구현에 대해 **측정 항목 → 수집 도구 → 단위 → 결과 → 해석의 한계**를 표로 작성한다. SELECT와 DML 개수, 반환 행, 엔티티·컬렉션 로딩, 중앙값과 p95, 커넥션 점유, 메모리와 GC 중 실제로 수집한 것만 수치로 쓴다. 개선되지 않은 경우도 남겨라.
- INSERT 실험에서는 ID 전략, JDBC 배치 크기, flush·clear 간격, 트랜잭션당 처리량을 별도로 조절한다. 일부 청크를 실패시켜 롤백 범위와 재시작 지점을 검증한다. `saveAll` 호출 한 번이 SQL 한 번이나 네트워크 왕복 한 번을 보장하는지 확인하라.

## 9. 출처와 검증 수준

### 9.1 공식 자료에서 출발하기

다음은 집필에 사용할 원문 후보들이다. 해당 버전과 절을 직접 대조하라. 링크된 계열 문서가 업데이트될 수 있으므로 실습에서 사용한 정확한 패치 버전과 문서 적용 범위를 확인하라. 제공된 링크의 존재만으로 실습까지 완료했다고 기록하지 마라.

| 질문 | 우선 확인할 원문 |
|---|---|
| 관리 상태·merge·버전·flush·벌크 연산·컬렉션 fetch 제한의 표준 계약은? | [Jakarta Persistence 3.2 명세](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2) 제2~4장 및 해당 API 절 |
| 선택한 구현체의 상태 관리, 매핑, 프록시, 배치 설정은? | [Hibernate ORM 7.4 User Guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/) · [Hibernate 입문 가이드](https://docs.hibernate.org/orm/7.4/introduction/html_single/) |
| HQL과 JPQL의 범위, join fetch의 중복과 페이지 제한은? | [Hibernate 7.4 Query Language](https://docs.hibernate.org/orm/7.4/querylanguage/html_single/)의 Association fetching, Duplicate removal, Limits and offsets 관련 절 |
| `save`의 신규 판정과 저장소 트랜잭션은? | [Persisting Entities](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/entity-persistence.html) · [Transactionality](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/transactions.html) |
| 쿼리 작성, 결과 타입, 잠금 지정은? | [Query Methods](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/query-methods.html) · [Projections](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/projections.html) · [Locking](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/locking.html) |
| 동적 조건을 어떤 API로 조립할까? | [Specifications](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/specifications.html) · [Spring Data의 Querydsl 연동](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/core-extensions.html) |
| 서비스 프록시·전파·테스트 트랜잭션의 경계는? | [Spring 트랜잭션 애노테이션](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/annotations.html) · [전파](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/tx-propagation.html) · [Spring TestContext](https://docs.spring.io/spring-framework/reference/7.0/testing/testcontext-framework/tx.html) |
| 실행 가능한 의존성과 통합 테스트 구성은? | [Boot 시스템 요구사항](https://docs.spring.io/spring-boot/4.1/system-requirements.html) · [관리 의존성](https://docs.spring.io/spring-boot/4.1/appendix/dependency-versions/coordinates.html) · [Testcontainers](https://docs.spring.io/spring-boot/4.1/reference/testing/testcontainers.html) |
| 관측 도구의 카운터가 무엇을 세는가? | [Hibernate Statistics](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/stat/Statistics.html) · [StatementInspector](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/resource/jdbc/spi/StatementInspector.html) |
| Kotlin의 기본 생성자와 클래스 개방 설정은? | [No-arg](https://kotlinlang.org/docs/no-arg-plugin.html) · [All-open](https://kotlinlang.org/docs/all-open-plugin.html) |
| 동일한 격리 수준에서도 DB의 실제 동작이 달라질까? | [MySQL InnoDB 격리 수준](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html) · [PostgreSQL 17 트랜잭션 격리](https://www.postgresql.org/docs/17/transaction-iso.html) |

### 9.2 품질 규칙

- 핵심 주장 옆에 확인한 문서명·관련 절·원문 링크를 표시한다. `save` 구현이나 신규 판정처럼 버전에 민감한 부분은 사용 중인 배포 버전의 소스 또는 API 계약으로 교차 확인한다. 자료끼리 다르면 버전과 설정 차이를 먼저 검토한다.
- 실험 기록은 **직접 실행한 결과**, **문서로 확인한 계약**, **예상 결과**, **미확인**을 구분한다. Java 단독 프로그램, 수작업 계산, SQLite, H2, 실제 Hibernate와 MySQL, PostgreSQL의 관측을 섞지 마라.
- 검색이나 실행이 막혀도 원리, 스키마, 소스, 재현 절차, 기대 결과와 검증 방법을 작성한다. 컴파일 성공, 실행된 SQL, 쿼리 개수, 성능 수치, 테스트 성공 로그를 지어내지 마라. 미검증 실습이 남았다면 독자가 어디부터 확인할지 기록하라.
- 환경은 로컬의 전용 DB와 합성 데이터로 제한한다. 운영 DB, 실제 계정·결제·장치, 유료 인프라를 사용하지 않는다. 로그의 바인딩 값은 실습용 입력만 사용하며 실제 비밀정보나 개인정보가 섞이지 않도록 한다.

## 10. 제출 형태, 작업 순서, 완료 조건

### 10.1 결과물

처음이라면 새 전용 폴더 `JPA_ORM_A_to_Z`에서 작업한다. 기존 작업을 재개할 때는 이전 파일과 진척을 확인하라. 사용자 프로젝트나 다른 교재를 덮어쓰지 마라. 모든 원고는 UTF-8 Markdown으로 저장한다.

| 경로 | 내용 |
|---|---|
| `README.md` | 학습 지도, 첫 실험 안내, 입문·백엔드 실무·면접 복습 경로, 정확한 버전과 실행 순서, 진행 상태 |
| `parts/01-start.md` ~ `parts/09-capstone.md` | 부별 파일 아홉 개, 파일마다 네 장, 총 00~35장. 제목·목차·선수 지식·앞뒤 탐색 링크 포함 |
| `lab/` | 실행용 Gradle 프로젝트, Wrapper, 스키마와 시드, 테스트, 실험별 실행·복구 명령, 측정 코드와 데이터 생성기 |
| `workbook/questions.md` 및 `workbook/solutions.md` | 각 장 한 문제 이상, 최소 36개. 문제·입력·기대 출력의 형태와 해설·정답·실패 조건을 분리 |
| `reference/glossary.md` | 한영 용어 사전, 혼동하기 쉬운 개념의 차이, 원리별 대표 장 링크 |
| `reference/interview.md` | 본문항 36개 이상, 30초 답변, 꼬리 질문·해설, 잘못된 답과 채점 기준 |
| `reference/verification.md` | 출처, 빌드·테스트 실행표, 결과와 예상의 차이, 사용 환경, 남은 한계 |
| `JPA_ORM_All_in_One.md` | 전체 목차, 원고, 연습문제와 해설, 비교표, 면접 문제, 참고자료를 합친 한 권 |

실습 프로젝트에는 패키지 구조, 필요한 import와 의존성, 프로필, 트랜잭션 설정, 실행 순서가 있어야 한다. 코드가 단계마다 바뀌어도 한 프로젝트를 빌드할 수 있게 대안 매핑을 별도 예제나 모듈로 격리하라. 같은 이름의 엔티티를 동시에 스캔하거나 실패 시연용 코드를 기본 성공 경로에 섞지 마라. Gradle Wrapper를 제공할 수 없다면 재생성 명령과 필요한 Gradle 버전을 밝히고, 준비되지 않은 파일이 있다고 안내하지 마라.

### 10.2 합본에 꼭 들어갈 한눈 비교표

1. JDBC, ORM, Jakarta Persistence, Hibernate, Spring Data JPA, Querydsl의 역할과 경계
2. `persist`·`merge`·`save`·`saveAndFlush`·`flush`·`refresh`·`detach`·`clear`·커밋·롤백의 입력, 관리 상태, 반환값과 DB 영향
3. 연관관계 주인, cascade, orphanRemoval, DB 외래키 동작, 벌크 쿼리의 적용 범위
4. 지연 로딩, fetch join, EntityGraph, 배치 로딩, DTO의 쿼리 수·행 수·메모리·페이지 처리 조건
5. 엔티티 변경, 낙관적 버전 검사, 비관적 잠금, 조건부 갱신, 멱등 처리의 해결 범위와 한계
6. 엔티티 조회, JPQL, Querydsl JPA, 네이티브 SQL, JDBC의 선택 기준과 실제 전환 사례

### 10.3 긴 작업을 중단 없이 이어 가기

- 먼저 기준 환경을 확인하고 00장과 이름 변경 실험을 끝낸다. 파일 작업이 가능하면 1부부터 9부까지 순차적으로 진행한다. 매 부마다 네 장의 결과, 실습, 정답, 출처, 누락을 확인하고 넘어간다. 단계별 승인을 받기 위해 멈추지 마라.
- 원고가 길어져도 후반 내용과 통합 프로젝트를 축약하지 마라. 한 번에 마치기 어려우면 완결된 절 단위로 저장한다. 중간 산출물을 최종본으로 표시하지 마라. 채팅 전용이라면 첫 답변에는 전체 지도와 완성된 00장을 포함하고 이후에도 저장할 수 있는 단위로 원고를 제공한다.
- 사용자가 “계속”이라고 하면 인계 메모와 실제 결과를 확인한 후 첫 미완료 절부터 재개한다. 서문·목차·이미 끝난 장은 반복하지 마라. 다음 입력이 있어야 새 답변을 쓸 수 있는 환경이라면 자율적으로 후속 메시지를 보내겠다고 약속하지 마라.
- 재개할 때 필요한 인계 메모는 다음 다섯 줄이면 된다.

```text
완료한 부·장·절과 실제 파일
고정한 버전·스키마·엔티티·조회 계약
실행한 실험 및 결과
미실행·실패·미확인 항목과 필요한 자료
다음에 시작할 정확한 위치와 첫 과제
```

### 10.4 최종 점검

- [ ] 9부 36장에 각각 중심 질문, 쉬운 답, 실행이나 관찰 과제, 반례, 해설이 있다.
- [ ] A1~A4에서 객체의 값, SQL 실행, 커밋 뒤 상태를 따로 확인한다.
- [ ] 실습 B에서 지역·시간대·NULL·무료 반납·실패와 분할 결제·실적 없는 대여소를 검증한다.
- [ ] C1~C5의 가설과 관측을 구분하고 두 페이지의 네 대여에 중복과 누락이 없는지 확인한다.
- [ ] T1~T7의 두 구현에서 승인 기록과 자전거 최종 상태, 재전송 결과를 비교한다.
- [ ] 실습 E의 데이터 건수와 정답부터 대조하고 같은 결과끼리만 성능을 비교한다.
- [ ] 별도 연습문제와 면접 본문항은 각 36개 이상이다. 상수만 바꾼 중복 문항과 꼬리 질문은 개수에서 제외한다.
- [ ] 각 장의 코드와 실제 프로젝트, 용어 사전, 문제 정답, 참조 링크, 합본의 경로와 표가 일치한다.
- [ ] 신규 환경에서 가능한 검증을 수행하고 실행하지 못한 부분은 사유와 재검증 절차를 남긴다.

완료 보고에는 **읽기 시작할 곳, 실제 작성 범위, 직접 수행한 검증과 결과, 남은 한계**를 간결하게 담아라. 파일 제공이 가능하면 시작 문서와 합본, 실습을 포함한 전체 묶음을 안내하라.

**이제 00장을 집필하라.** 독자가 첫 번째 예제를 다 읽고 나서 “Java 객체의 이름이 달라졌다”, “SQL이 실행됐다”, “새 트랜잭션에서도 이름이 바뀌어 있다”라는 세 문장을 서로 다른 증거로 확인할 수 있게 하라.
