---
tags: [spring, database]
---
# JPA & ORM A to Z 통합본

> [!abstract] 이 문서는 아홉 부와 부록을 한 권으로 합친 책이에요
> 나눠 쓴 노트에서 도구가 만들어요. 고칠 때는 각 노트를 고친 뒤 `jpa_book.py merge`를 실행해 주세요.

## 전체 목차

- [[#^top-0|JPA & ORM A to Z 학습 로드맵]]
- [[#^top-1|1부. 코드 두 줄에서 시작하기]]
  - [[#^jpa-00|00장. save 없이 이름을 바꿨는데 정말 저장됐을까?]]
  - [[#^jpa-01|01장. JDBC로도 되는데 ORM은 무엇을 맡을까?]]
  - [[#^jpa-02|02장. Repository 메서드에서 DB까지 누가 누구를 부를까?]]
  - [[#^jpa-03|03장. 로그 한 줄로 어디까지 알 수 있을까?]]
- [[#^top-2|2부. 객체의 생명주기와 트랜잭션 안의 상태]]
  - [[#^jpa-04|04장. 같은 ID를 두 번 읽었는데 왜 같은 객체일까?]]
  - [[#^jpa-05|05장. save는 INSERT일까, UPDATE일까?]]
  - [[#^jpa-06|06장. 값은 바뀌었는데 UPDATE는 왜 뒤늦게 나갈까?]]
  - [[#^jpa-07|07장. clear를 했더니 무엇이 사라졌을까?]]
- [[#^top-3|3부. 정확한 엔티티와 키 설계]]
  - [[#^jpa-08|08장. 좋은 엔티티는 테이블을 그대로 복사하면 될까?]]
  - [[#^jpa-09|09장. ID를 언제 알게 되며 왜 성능에 영향을 줄까?]]
  - [[#^jpa-10|10장. A 지역 S1과 B 지역 S1을 어떻게 구분할까?]]
  - [[#^jpa-11|11장. 돈과 시간, 코드값, 주소를 어떻게 옮길까?]]
- [[#^top-4|4부. 관계의 주인과 변경 전파]]
  - [[#^jpa-12|12장. 객체가 가리키는 방향과 외래키 방향은 왜 다를까?]]
  - [[#^jpa-13|13장. 복합 외래키에서 지역 열은 누가 쓸까?]]
  - [[#^jpa-14|14장. 부모를 저장·삭제하면 자식도 따라가야 할까?]]
  - [[#^jpa-15|15장. 일대일·다대다·상속을 언제 다른 구조로 바꿀까?]]
- [[#^top-5|5부. 조회를 설계하는 도구]]
  - [[#^jpa-16|16장. JPQL에는 왜 테이블명 대신 엔티티명이 나올까?]]
  - [[#^jpa-17|17장. Spring Data JPA가 메서드 이름에서 만드는 쿼리는?]]
  - [[#^jpa-18|18장. 응답에 세 필드만 필요한데 엔티티를 모두 읽어야 할까?]]
  - [[#^jpa-19|19장. 선택 검색 조건이 다섯 개로 늘어나면?]]
- [[#^top-6|6부. 로딩과 N+1과 페이지네이션]]
  - [[#^jpa-20|20장. 필드 하나를 읽었는데 왜 SELECT가 나갈까?]]
  - [[#^jpa-21|21장. 대여가 네 건이면 항상 쿼리 다섯 번일까?]]
  - [[#^jpa-22|22장. 쿼리 한 번이 언제 더 비쌀까?]]
  - [[#^jpa-23|23장. 결제 내역까지 읽으면서 대여 두 건씩 정확히 나누려면?]]
- [[#^top-7|7부. 쓰기 경계와 동시성]]
  - [[#^jpa-24|24장. `@Transactional`이 있는데 왜 예상대로 롤백되지 않을까?]]
  - [[#^jpa-25|25장. 메서드가 둘이면 트랜잭션도 두 개일까?]]
  - [[#^jpa-26|26장. 다른 사용자가 먼저 변경했다면 누가 성공할까?]]
  - [[#^jpa-27|27장. 벌크 UPDATE 이후 왜 화면에 옛 값이 나올까?]]
- [[#^top-8|8부. 운영 가능한 코드로 다듬기]]
  - [[#^jpa-28|28장. 10만 행을 저장하면 왜 메모리가 늘어날까?]]
  - [[#^jpa-29|29장. 엔티티를 API 응답에 그대로 넣으면 어떻게 될까?]]
  - [[#^jpa-30|30장. 배포 후 매핑과 데이터가 어긋나지 않게 하려면?]]
  - [[#^jpa-31|31장. 초록색 테스트가 실제 저장 성공을 증명할까?]]
- [[#^top-9|9부. 돌멩이 서비스 통합 실전]]
  - [[#^jpa-32|32장. 매출 통계의 2,500원을 ORM으로도 증명할 수 있을까?]]
  - [[#^jpa-33|33장. 조회 API를 빠르게 만들면서 결과를 지켰을까?]]
  - [[#^jpa-34|34장. 응답을 못 받아 다시 누른 대여 버튼은 안전할까?]]
  - [[#^jpa-35|35장. 이 기능에 JPA를 어디까지 적용할까?]]
- [[#^top-10|JPA 실습 안내]]
- [[#^top-11|JPA 연습문제]]
- [[#^top-12|JPA 연습문제 해설]]
- [[#^top-13|JPA 한눈 비교표]]
- [[#^top-14|JPA 면접 질문]]
- [[#^top-15|JPA 용어 사전]]
- [[#^top-16|JPA 참고자료와 검증 기록]]

---

## JPA & ORM A to Z 학습 로드맵 ^top-0

첫 장부터 읽기: [[#^jpa-00|00장. save 없이 이름을 바꿨는데 정말 저장됐을까?]]

> [!abstract] 객체를 바꾸면 언제 SQL이 실행될까요?
> 이 책은 코드 두 줄에서 시작해요. 그 두 줄이 정말 저장됐는지 확인하는 법을 배우고, 끝에서는 두 사람이 마지막 자전거를 동시에 누르는 서비스를 직접 지켜요.

![[jpa-map-1_아홉_부의_지도.svg]]

- **처음이어도 괜찮아요.** 간단한 `SELECT`와 `UPDATE`를 읽을 줄 알고 자바 클래스를 만들어 봤으면 돼요.
- 장마다 첫 화면에 **답, 그림, 기억할 세 줄**이 있어요. 바쁘면 거기까지만 읽어도 흐름이 이어져요.
- 책의 실행 결과는 [[#^top-10|실습 프로젝트]]가 실제 DB에서 남긴 기록이에요. 예상은 "예상"이라고 적었어요.

### 어디서 시작할까요 ^road-paths

![[jpa-map-2_세_가지_길.svg]]

| 나는 | 읽는 순서 | 넘어가도 되는 것 | 여기까지 오면 |
|---|---|---|---|
| 처음 배워요 | 1부 → 2부 → 3부 → 4부 → [[#^jpa-20\|20장]]·[[#^jpa-21\|21장]]·[[#^jpa-22\|22장]] → [[#^jpa-24\|24장]] | `더 깊이` 상자, 5부의 Querydsl | 저장이 안 되는 이유와 N+1을 스스로 찾아요 |
| 이미 써 봤어요 | [[#^jpa-00\|00장]] → 6부 → 7부 → 8부 → 9부. 막히면 [[#^jpa-05\|05장]], [[#^jpa-06\|06장]] | 3부와 4부는 표만 | 배포하고 운영할 코드를 고를 수 있어요 |
| 면접을 봐요 | [[#^top-14\|면접 질문]] → 막힌 장의 첫 화면 → [[#^top-11\|연습문제]] | 측정 기록 | 이유와 조건까지 말해요 |

### 첫 실험을 해 보세요 ^road-first

Docker를 켜고 `_실습` 폴더에서 실행해요. 처음에는 라이브러리와 DB 이미지를 받느라 몇 분 걸려요.

```bash
./gradlew :core:test --tests '*Ch00*'
```

끝나면 `_실습/기록/mysql/00-A1.txt`를 열어 보세요. [[#^jpa-00|00장]]에서 접혀 있던 기록이 바로 그 파일이에요. 이름 `가람역 2번 출구`를 다른 값으로 바꿔 보는 것이 첫 과제예요. 준비물과 막혔을 때의 해결은 [[#^top-10|실습 안내]]에 있어요.

### 책의 한결같은 순서 ^road-order

| 자리 | 있는 것 |
|---|---|
| 먼저 답부터 | 한 문장 답, 그림, 기억할 세 줄 |
| 어떤 일이 있었나요 | 실제로 겪는 장면 |
| 눈으로 따라가기 | 실행하기 전의 질문과 실행한 뒤의 결과 |
| 틀리기 쉬운 경우, 더 나은 선택 | 잘못 쓰는 방법과 고르는 기준 |
| 스스로 확인하기 | 바꿔 볼 과제, 면접 질문, 핵심 세 문장 |

접힌 상자는 두 가지예요. `실행 기록 원본`은 그림의 근거이고, `더 깊이`는 처음에는 건너뛰어도 되는 내용이에요.

### 전체 차례 ^road-toc

#### [[#^top-1|1부. 코드 두 줄에서 시작하기]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-00\|00장]] | `save` 없이 이름을 바꿨는데 정말 저장됐을까? | 커밋과 롤백의 결과를 새 트랜잭션에서 확인해요 |
| [[#^jpa-01\|01장]] | JDBC로도 되는데 ORM은 무엇을 맡을까? | 같은 일을 두 방식으로 쓰고, ORM을 뺄 조건을 말해요 |
| [[#^jpa-02\|02장]] | Repository 메서드에서 DB까지 누가 누구를 부를까? | 호출 경로를 그리고, 연결을 빌리는 시점을 짚어요 |
| [[#^jpa-03\|03장]] | 로그 한 줄로 어디까지 알 수 있을까? | 실습 프로젝트를 직접 돌리고, 도구마다 무엇을 세는지 구분해요 |

#### [[#^top-2|2부. 객체의 생명주기와 트랜잭션 안의 상태]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-04\|04장]] | 같은 ID를 두 번 읽었는데 왜 같은 객체일까? | 네 가지 상태를 구분하고 SELECT 여부를 예측해요 |
| [[#^jpa-05\|05장]] | `save`는 INSERT일까, UPDATE일까? | `save`가 어느 길로 갈지 미리 말해요 |
| [[#^jpa-06\|06장]] | 값은 바뀌었는데 UPDATE는 왜 뒤늦게 나갈까? | flush가 일어나는 시점과 SQL 순서를 짚어요 |
| [[#^jpa-07\|07장]] | `clear`를 했더니 무엇이 사라졌을까? | 변경을 잃거나 남의 값을 덮는 코드를 찾아요 |

#### [[#^top-3|3부. 정확한 엔티티와 키 설계]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-08\|08장]] | 좋은 엔티티는 테이블을 그대로 복사하면 될까? | 규칙을 어디에 둘지 정하고, 어느 시점에 걸리는지 말해요 |
| [[#^jpa-09\|09장]] | ID를 언제 알게 되며 왜 성능에 영향을 줄까? | 키 전략마다 나갈 SQL을 예측해요 |
| [[#^jpa-10\|10장]] | A 지역 S1과 B 지역 S1을 어떻게 구분할까? | 복합키와 `equals`를 안전하게 만들어요 |
| [[#^jpa-11\|11장]] | 돈과 시간, 코드값, 주소를 어떻게 옮길까? | 0과 모름, 순간과 날짜를 섞지 않아요 |

#### [[#^top-4|4부. 관계의 주인과 변경 전파]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-12\|12장]] | 객체가 가리키는 방향과 외래키 방향은 왜 다를까? | 외래키를 쓰는 쪽을 찾고 양쪽을 맞춰요 |
| [[#^jpa-13\|13장]] | 복합 외래키에서 지역 열은 누가 쓸까? | 열 하나에 쓰는 곳 하나만 남겨요 |
| [[#^jpa-14\|14장]] | 부모를 저장·삭제하면 자식도 따라가야 할까? | cascade를 켤 곳과 켜면 안 되는 곳을 가려요 |
| [[#^jpa-15\|15장]] | 일대일·다대다·상속을 언제 다른 구조로 바꿀까? | 연결 엔티티와 합성으로 바꿀 때를 알아요 |

#### [[#^top-5|5부. 조회를 설계하는 도구]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-16\|16장]] | JPQL에는 왜 테이블명 대신 엔티티명이 나올까? | JPQL을 읽고 나갈 조인을 예측해요 |
| [[#^jpa-17\|17장]] | Spring Data JPA가 메서드 이름에서 만드는 쿼리는? | 이름, `@Query`, 직접 구현 중 하나를 골라요 |
| [[#^jpa-18\|18장]] | 응답에 세 필드만 필요한데 엔티티를 모두 읽어야 할까? | 바꿀 때와 보여 줄 때의 조회를 나눠요 |
| [[#^jpa-19\|19장]] | 선택 검색 조건이 다섯 개로 늘어나면? | 조건을 안전하게 조립하고 지역 필터를 지켜요 |

#### [[#^top-6|6부. 로딩과 N+1과 페이지네이션]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-20\|20장]] | 필드 하나를 읽었는데 왜 SELECT가 나갈까? | 어떤 코드가 추가 조회를 부르는지 가려내요 |
| [[#^jpa-21\|21장]] | 대여가 네 건이면 항상 쿼리 다섯 번일까? | 쿼리 수를 계산하고 재서 확인해요 |
| [[#^jpa-22\|22장]] | 쿼리 한 번이 언제 더 비쌀까? | 연관을 읽는 방법을 행과 칸으로 비교해요 |
| [[#^jpa-23\|23장]] | 결제 내역까지 읽으면서 대여 두 건씩 정확히 나누려면? | 빠지거나 겹치지 않는 페이지를 만들어요 |

#### [[#^top-7|7부. 쓰기 경계와 동시성]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-24\|24장]] | `@Transactional`이 있는데 왜 예상대로 롤백되지 않을까? | 커밋될지 롤백될지 코드만 보고 말해요 |
| [[#^jpa-25\|25장]] | 메서드가 둘이면 트랜잭션도 두 개일까? | 전파를 고르고 필요한 연결 수를 계산해요 |
| [[#^jpa-26\|26장]] | 다른 사용자가 먼저 변경했다면 누가 성공할까? | 충돌을 알아채는 방법을 골라요 |
| [[#^jpa-27\|27장]] | 벌크 UPDATE 이후 왜 화면에 옛 값이 나올까? | 벌크와 엔티티를 섞어도 값을 잃지 않아요 |

#### [[#^top-8|8부. 운영 가능한 코드로 다듬기]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-28\|28장]] | 10만 행을 저장하면 왜 메모리가 늘어날까? | 많이 쓰고 많이 읽는 일을 나누어 이어 해요 |
| [[#^jpa-29\|29장]] | 엔티티를 API 응답에 그대로 넣으면 어떻게 될까? | 응답을 만드는 자리와 캐시의 층을 정해요 |
| [[#^jpa-30\|30장]] | 배포 후 매핑과 데이터가 어긋나지 않게 하려면? | 앱을 끄지 않고 표를 바꾸는 순서를 짜요 |
| [[#^jpa-31\|31장]] | 초록색 테스트가 실제 저장 성공을 증명할까? | 틀린 구현을 정말 잡아내는 시험을 써요 |

#### [[#^top-9|9부. 돌멩이 서비스 통합 실전]]

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-32\|32장]] | 매출 통계의 2,500원을 ORM으로도 증명할 수 있을까? | 통계를 두 방법으로 구하고 틀린 합계를 찾아내요 |
| [[#^jpa-33\|33장]] | 조회 API를 빠르게 만들면서 결과를 지켰을까? | 같은 결과인지 먼저 보고 속도를 재요 |
| [[#^jpa-34\|34장]] | 응답을 못 받아 다시 누른 대여 버튼은 안전할까? | 두 요청의 순서를 정해 실패까지 확인해요 |
| [[#^jpa-35\|35장]] | 이 기능에 JPA를 어디까지 적용할까? | 쓰기, 조회, 통계마다 도구를 골라요 |
#### 곁에 두고 보는 것

| 문서 | 언제 펴나요 |
|---|---|
| [[#^top-11\|연습문제]] 36개, [[#^top-12\|해설]] | 장을 하나 끝낼 때마다 |
| [[#^top-13\|한눈 비교표]] | 비슷한 것 가운데 골라야 할 때 |
| [[#^top-14\|면접 질문]] 36개 | 말로 설명해 보고 싶을 때 |
| [[#^top-15\|용어 사전]] | 모르는 말이 나올 때 |
| [[#^top-16\|참고자료와 검증 기록]] | 근거와 한계를 확인할 때 |
| [[#^top-10\|실습 안내]] | 직접 돌려 볼 때 |

### 사용한 버전 ^road-versions

| 무엇 | 버전 |
|---|---|
| Java, Gradle | 21, 8.14.3(Wrapper) |
| Spring Boot | 4.1.3. 아래의 Spring 계열과 드라이버 버전은 Boot가 정해요 |
| Spring Framework, Spring Data JPA | 7.0.11, 4.1.3 |
| Jakarta Persistence, Hibernate ORM | 3.2, 7.4.15 |
| Querydsl | OpenFeign 배포판 7.8 |
| Kotlin | 2.3.21 |
| DB | MySQL 8.4, PostgreSQL 17 |

`javax.persistence`로 시작하는 옛 예제와 섞어 쓰면 안 돼요. 이 책의 import는 모두 `jakarta.persistence`예요. 버전이 다르면 SQL의 모양과 기본값이 달라질 수 있으니, 여러분의 프로젝트에서는 같은 실험을 한 번 돌려 보세요.

### 어디까지 썼나요 ^road-status

아홉 부 36개 장, 연습문제 36개, 면접 질문 36개, 실습 프로젝트가 모두 있어요. 무엇을 실행해 확인했고 무엇을 확인하지 못했는지는 [[#^top-16|검증 기록]]에 적었어요.

---

## 1부. 코드 두 줄에서 시작하기 ^top-1



> [!abstract] 1부에서 할 수 있게 되는 일
> 코드 두 줄로 시작해서, "객체의 값이 바뀌었다", "SQL이 실행됐다", "저장이 확정됐다"를 **서로 다른 증거로** 확인하게 돼요. JPA를 처음 봐도 괜찮아요. 간단한 `SELECT`와 `UPDATE`를 읽을 줄 알고, 자바 클래스를 만들어 봤으면 충분해요.

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-00\|00장]] | `save` 없이 이름을 바꿨는데 정말 저장됐을까? | 커밋과 롤백의 결과를 새 트랜잭션에서 확인해요 |
| [[#^jpa-01\|01장]] | JDBC로도 되는데 ORM은 무엇을 맡을까? | 같은 일을 두 방식으로 쓰고, ORM을 뺄 조건을 말해요 |
| [[#^jpa-02\|02장]] | Repository 메서드에서 DB까지 누가 누구를 부를까? | 호출 경로를 그리고, 연결을 빌리는 시점을 짚어요 |
| [[#^jpa-03\|03장]] | 로그 한 줄로 어디까지 알 수 있을까? | 실습 프로젝트를 직접 돌리고, 도구마다 무엇을 세는지 구분해요 |

> [!info] 이 책의 실행 결과를 읽는 법
> 본문의 실행 기록은 손으로 쓴 예상 답안이 아니에요. `_실습` 폴더의 테스트가 실제 MySQL 8.4에서 돌면서 남긴 파일을 그대로 옮겼어요. 코드 발췌에서는 기록을 남기려고 넣은 `log` 줄만 뺐어요. 예상은 "예상"이라고 따로 적어요.
> 사용한 버전은 Java 21, Spring Boot 4.1.3, Hibernate ORM 7.4.15, Jakarta Persistence 3.2예요. 다른 조합에서는 SQL 모양이 다를 수 있어요.

---

### 00장. save 없이 이름을 바꿨는데 정말 저장됐을까? ^jpa-00

#### 먼저 답부터

**커밋됐다면 저장됐어요. `UPDATE` 로그만으로는 알 수 없고, 끝난 뒤 새 트랜잭션에서 다시 읽어야 확실해요.**

![[jpa-00-1_저장을_확인하는_세_곳.svg]]

- **자바 객체의 값, 나간 SQL, 끝난 뒤의 표**는 서로 다른 세 가지예요.
- 관리 중인 객체를 바꾸면 `save` 없이도 `UPDATE`가 나가요.
- `UPDATE`가 나갔어도 롤백되면 표에는 남지 않아요.

#### 어떤 일이 있었나요

```java
Station station = em.find(Station.class, new StationId("A", "S1"));
station.rename("가람역 2번 출구");
```

> `save()`를 부르지 않았는데 대여소 이름이 바뀌었어요. 그런데 `UPDATE`가 로그에 찍힌 다른 실행에서는 원래 이름이 남았어요. 두 결과가 모두 가능하다면 무엇을 더 확인해야 할까요?

이 장을 마치면 세 문장을 서로 다른 증거로 확인할 수 있어요.

| 문장 | 증거 |
|---|---|
| 자바 객체의 이름이 달라졌다 | 같은 객체의 `getNameKo()` |
| SQL이 실행됐다 | JDBC를 지나간 `UPDATE`와 바뀐 행 수 |
| 저장이 확정됐다 | 끝난 뒤 새로 연 트랜잭션의 `SELECT` |

먼저 알면 좋은 것: 자바의 클래스와 메서드, SQL의 `SELECT`와 `UPDATE`. JPA는 몰라도 돼요.

#### 코드 두 줄에 나오는 이름들

우리는 공공자전거를 빌려주는 가상의 **돌멩이 서비스**를 만들어요. A와 B는 서로 다른 지자체이고, 대여소를 담는 `station` 표는 이렇게 생겼어요.

| tenant_id (지역) | station_id (대여소 번호) | name_ko (이름) |
|---|---|---|
| A | S1 | 가람역 |
| B | S1 | 강변 |

번호 `S1`이 두 번 나와서, 대여소 하나를 가리키려면 **지역과 번호가 둘 다** 필요해요. 이런 키를 복합키라고 하고, 만드는 법은 [[#^jpa-10|10장]]에서 다뤄요.

| 이름 | 무엇인가요 |
|---|---|
| `Station` | `station` 표의 한 줄을 담는 자바 클래스예요. 이렇게 표와 짝지은 클래스를 **엔티티**(entity)라고 불러요 |
| `StationId` | 지역과 번호를 함께 담은 키예요. `new StationId("A", "S1")`은 "A 지역 S1"이에요 |
| `em` | **EntityManager**예요. 엔티티를 찾고, 바뀌었는지 지켜보고, DB와 맞추는 일을 맡아요 |
| `rename` | 우리가 만든 평범한 메서드예요. 필드 하나만 바꿔요 |

**코드: `rename` 안에는 SQL도 저장소 호출도 없어요**

```java src=Station#rename
/** 이름을 바꿔요. 여기에는 SQL도, 저장소 호출도 없어요. 필드 하나를 바꿀 뿐이에요. */
public void rename(String newName) {
    if (newName == null || newName.isBlank()) {
        throw new IllegalArgumentException("대여소 이름은 비워 둘 수 없어요");
    }
    this.nameKo = newName;
}
```

#### 눈으로 따라가기: 이름은 객체에서 먼저 바뀌고 표에서 나중에 바뀌어요

![[jpa-00-2_이름이_표에_닿기까지.svg]]

`em`은 읽어 온 엔티티를 **영속성 컨텍스트**(persistence context)라는 작업대에 올려 둬요. 작업대에 올라간 엔티티를 **관리 상태**라고 해요. DB와 맞추는 시점이 되면 처음 값과 지금 값을 비교하고, 다르면 `UPDATE`를 만들어요. 이것이 **변경 감지**(dirty checking)예요.

**트랜잭션**은 여러 DB 작업을 하나로 묶어 전부 확정하거나(**커밋**) 전부 취소하는(**롤백**) 단위예요.

> [!note] 작업대 비유가 맞지 않는 곳
> 실제 작업대는 여러 사람이 함께 쓰지만, 영속성 컨텍스트는 트랜잭션마다 따로 생겨서 다른 요청은 내 작업대를 볼 수 없어요. 작업대에서 고친 물건은 고친 순간 진짜지만, 여기서 고친 이름은 커밋하기 전까지 DB에서 확정된 값이 아니에요.

##### 실행 직전: 네 실험이 끝난 뒤 이름은 무엇일까요?

모든 실험은 A/S1의 이름이 "가람역"인 상태에서 따로 시작해요. 종이에 "자바 객체, 나간 SQL, 끝난 뒤의 이름" 세 칸을 그리고 예상을 적어 보세요.

| 실험 | 하는 일 |
|---|---|
| save 없이 커밋 (A1) | 찾고, 이름을 바꾸고, 커밋해요 |
| UPDATE 뒤 롤백 (A2) | 찾고, 이름을 바꾸고, `UPDATE`를 강제로 내보낸 뒤 롤백해요 |
| 떼어 낸 객체 수정 (A3) | 찾고, 작업대에서 떼어 내고, 이름을 바꾸고, 커밋해요 |
| merge한 뒤 원본 수정 (A4) | 트랜잭션 밖에서 "변경 1"로 바꾼 객체를 `merge`하고, 원본을 다시 "변경 2"로 바꾸고, 커밋해요 |

##### 실행 직후: 자바 객체는 모두 바뀌었지만 표는 달랐어요

| 실험 | 자바 객체의 이름 | `UPDATE` | 끝 | 끝난 뒤의 이름 |
|---|---|---|---|---|
| save 없이 커밋 | 가람역 2번 출구 | 1번 | commit | **가람역 2번 출구** |
| UPDATE 뒤 롤백 | 가람역 2번 출구 | **1번** | rollback | **가람역** |
| 떼어 낸 객체 수정 | 가람역 2번 출구 | **0번** | commit | **가람역** |
| merge한 뒤 원본 수정 | 원본 변경 2, 돌려받은 객체 변경 1 | 1번 | commit | **변경 1** |

네 실험 모두에서 B/S1은 "강변"으로 남았어요. 키에 지역까지 넣었기 때문이고, 테스트가 실험마다 이것도 확인해요.

**코드: 찾고 바꾸기만 해요. `save`가 없어요**

```java src=Ch00RenameTest#a1
tx.executeWithoutResult(status -> {
    Station station = em.find(Station.class, new StationId("A", "S1"));
    station.rename("가람역 2번 출구");
});
```

`tx.executeWithoutResult(...)`는 "이 안의 일을 트랜잭션 하나로 실행하고, 예외가 없으면 커밋해 줘"라는 뜻이에요.

**정확히 말하면** 객체의 변경이 DB에 반영되는 때는 커밋할 때만이 아니에요. 커밋 전에도 내보낼 수 있어요([[#^jpa-06|06장]]). 누가 정한 약속인지도 나눠 두면, 버전이나 제품이 바뀔 때 무엇이 달라질 수 있는지 보여요.

| 무엇 | 누가 정했나 |
|---|---|
| 관리 상태의 변경은 커밋할 때 DB에 반영된다 | Jakarta Persistence 표준의 약속 |
| 처음 값의 사본을 두고 하나씩 비교한다 | Hibernate의 기본 구현 방법([[#^jpa-06\|06장]]) |
| `tx`가 커밋과 롤백을 대신 불러 준다 | Spring Framework |
| 롤백하면 `UPDATE`한 행이 원래대로 돌아간다 | DB(InnoDB, PostgreSQL)의 보장 |

> [!quote]- 실행 기록 원본: save 없이 커밋 (A1)
> `?` 자리에 들어간 값이 "바인딩"이에요. `s1_0`은 Hibernate가 붙인 표의 별명이고, `where (a, b) in ((?,?))`는 `a = ? and b = ?`와 같은 뜻이에요. 복합키라서 이렇게 나왔어요.
>
> ```text out=00-A1
> rename 직후  Java 객체의 이름 = 가람역 2번 출구, 지금까지 UPDATE 0번
> 
> 이 트랜잭션에서 DB로 간 것
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 가람역 2번 출구 | S1 | A  → 바뀐 행 1
>  3  [commit]
> 
> 새 트랜잭션에서 읽은 이름 = 가람역 2번 출구
> ```

#### 같은 UPDATE가 나가도 롤백하면 남지 않아요

![[jpa-00-3_마지막_한_줄만_달라요.svg]]

`em.flush()`는 **지금까지 바뀐 내용을 SQL로 내보내라**는 명령이에요. 이름 때문에 "저장 확정"으로 오해하기 쉬운데, 확정은 커밋만 할 수 있어요.

**코드: UPDATE를 먼저 확인하고 롤백해요**

```java src=Ch00RenameTest#a2
tx.executeWithoutResult(status -> {
    Station station = em.find(Station.class, new StationId("A", "S1"));
    station.rename("가람역 2번 출구");
    em.flush();                       // 바뀐 내용을 SQL로 보내요. 확정은 아니에요
    long updates = SqlTrace.count("update");
    String inside = SqlTrace.verify(() -> jdbc.queryForObject(
            "select name_ko from station where tenant_id = ? and station_id = ?",
            String.class, "A", "S1"));   // 같은 연결, 같은 트랜잭션에서 읽어요
    assertThat(updates).isEqualTo(1);
    assertThat(inside).isEqualTo("가람역 2번 출구");
    status.setRollbackOnly();         // 끝날 때 롤백하라고 표시해요
});

String actual = committedName("A", "S1");
assertThat(actual).isEqualTo("가람역");
```

롤백하기 **전에** `UPDATE` 횟수와 새 이름을 확인한 데에는 이유가 있어요. "롤백 뒤 이름이 가람역이다"만 검사하면, `UPDATE`를 한 번도 보내지 않은 틀린 코드도 통과해요.

**정확히 말하면** 롤백은 DB만 되돌려요. 이미 바뀐 자바 필드를 되감는 기능은 없어서, 이 객체를 화면에 보여 주면 저장되지 않은 이름이 나가요([[#^jpa-07|07장]]).

> [!quote]- 실행 기록 원본: UPDATE 뒤 롤백 (A2), 단계마다 달라진 값
> | 단계 | 자바 객체의 이름 | `em`이 관리하나 | SQL | 같은 트랜잭션에서 읽은 이름 | 끝난 뒤 새 트랜잭션 |
> |---|---|---|---|---|---|
> | `find` 직후 | 가람역 | 예 | `SELECT` 1번 | 가람역 | |
> | `rename` 직후 | 가람역 2번 출구 | 예 | 없음 | (읽지 않음) | |
> | `flush` 직후 | 가람역 2번 출구 | 예 | `UPDATE` 1번, 1행 | 가람역 2번 출구 | |
> | 롤백 뒤 | 가람역 2번 출구 | 아니요 | `[rollback]` | | **가람역** |
>
> ```text out=00-A2
> flush 직후   UPDATE 1번, 같은 트랜잭션에서 읽은 이름 = 가람역 2번 출구
> 
> 이 트랜잭션에서 DB로 간 것
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 가람역 2번 출구 | S1 | A  → 바뀐 행 1
>  3  [rollback]
> 
> 새 트랜잭션에서 읽은 이름 = 가람역
> ```

#### 작업대에서 떼어 내면 바꿔도 SQL이 안 나가요

![[jpa-00-4_작업대_밖의_객체.svg]]

`detach`는 엔티티를 영속성 컨텍스트에서 떼어 내는 명령이에요. 떼어 낸 객체를 **준영속**(detached) 상태라고 해요. 오류 없이 커밋까지 끝나서 더 알아채기 어려워요.

**코드: 떼어 낸 다음 이름을 바꿔요**

```java src=Ch00RenameTest#a3
tx.executeWithoutResult(status -> {
    Station station = em.find(Station.class, new StationId("A", "S1"));
    em.detach(station);   // 영속성 컨텍스트가 더는 이 객체를 보지 않아요
    station.rename("가람역 2번 출구");
});
```

`em.contains(station)`은 "이 객체를 지금 관리하고 있어?"라는 질문이에요. 저장이 안 될 때 가장 먼저 물어보세요.

**정확히 말하면** `detach`하기 **전에** 바꾼 내용은 이미 나갔을 수도, 안 나갔을 수도 있어요. 표준은 그 내용을 꼭 남기려면 `detach` 전에 `flush`를 부르라고 해요.

> [!quote]- 실행 기록 원본: 떼어 낸 객체 수정 (A3)
> ```text out=00-A3
> rename 직후  Java 객체의 이름 = 가람역 2번 출구, em.contains = false
> 
> 이 트랜잭션에서 DB로 간 것
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  [commit]
> 
> 새 트랜잭션에서 읽은 이름 = 가람역
> ```

#### merge에 넘긴 객체는 여전히 관리되지 않아요

![[jpa-00-5_merge는_복사해요.svg]]

`merge`는 준영속 객체를 다시 작업대에 올리는 명령이 **아니에요**. 값을 관리되는 다른 객체에 복사하고, **그 객체를 돌려줘요**. 그래서 계속 바꾸려면 돌려받은 쪽을 써야 해요.

**코드: 원본과 돌려받은 객체를 비교해요**

```java src=Ch00RenameTest#a4
Station original = tx.execute(status ->
        // 트랜잭션이 끝나 준영속이 돼요
        em.find(Station.class, new StationId("A", "S1")));
original.rename("변경 1");

tx.executeWithoutResult(status -> {
    Station managed = em.merge(original);
    original.rename("변경 2");         // merge가 끝난 뒤 원본만 바꿔요

});
```

이어서 돌려받은 객체를 "변경 3"으로 바꾸니 `UPDATE`에 변경 3이 들어가고, 새 트랜잭션에서도 변경 3이 읽혔어요.

> [!quote]- 실행 기록 원본: merge한 뒤 원본 수정 (A4)과, 돌려받은 객체를 바꾼 실험
> ```text out=00-A4
> 원본 == 반환 객체        false
> em.contains(원본)        false, 이름 = 변경 2
> em.contains(반환 객체)   true, 이름 = 변경 1
> 
> 두 번째 트랜잭션에서 DB로 간 것
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 변경 1 | S1 | A  → 바뀐 행 1
>  3  [commit]
> 
> 새 트랜잭션에서 읽은 이름 = 변경 1
> ```
>
> **돌려받은 객체를 "변경 3"으로 바꾸는 코드**
>
> ```java src=Ch00RenameTest#a4b
> tx.executeWithoutResult(status -> {
>     Station managed = em.merge(original);
>     managed.rename("변경 3");          // 이번에는 관리되는 쪽을 바꿔요
> });
> ```
>
> **그 결과**
>
> ```text out=00-A4b
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 변경 3 | S1 | A  → 바뀐 행 1
>  3  [commit]
> 
> 새 트랜잭션에서 읽은 이름 = 변경 3
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 관리 중인 엔티티를 바꾸고 `stations.save(station)`을 또 불러요 | 결과는 같지만 "`save`를 불렀으니 저장됐다"라고 믿게 돼요. 결과를 정하는 것은 **트랜잭션 안에 있는지**예요 | `save`를 빼고 트랜잭션 경계를 확인해요 |
| 트랜잭션 없이 `findById`와 `rename`만 해요 | 관리 상태가 아니라 아무것도 저장되지 않아요. 여기에 `save`를 붙이면 `merge`하는 다른 경로가 돼요([[#^jpa-05\|05장]]) | 찾고 바꾸는 일을 한 트랜잭션에 넣어요 |
| `assertEquals("가람역 2번 출구", station.getNameKo())`로 저장을 검사해요 | 저장되지 않은 두 실험(UPDATE 뒤 롤백, 떼어 낸 객체 수정)도 통과해요 | 끝난 뒤 새 트랜잭션에서 읽어요 |

#### 더 나은 선택

| 이름을 바꾸는 방법 | 어울리는 때 | 조심할 점 |
|---|---|---|
| 찾고 바꾸기 (변경 감지) | 규칙 검사가 필요한 한 건 수정. **기본으로 골라요** | 트랜잭션 안에서만 동작하고, 조회 1번이 먼저 나가요 |
| `merge` | 준영속 객체를 통째로 반영할 때 | 원본의 모든 값이 복사돼서 오래된 값으로 덮을 수 있어요([[#^jpa-07\|07장]]) |
| `UPDATE` 쿼리 직접 실행 | 조건에 맞는 많은 행을 한꺼번에 바꿀 때 | 이미 읽어 둔 객체는 옛 값을 갖고 있어요([[#^jpa-27\|27장]]) |

찾고 바꾸기가 기본인 이유는 `rename`처럼 뜻이 있는 메서드에 빈 이름 검사를 넣을 수 있기 때문이에요.

#### 스스로 확인하기

**직접 바꿔 볼 과제**: UPDATE 뒤 롤백하는 실험(A2)에서 `em.flush()` 한 줄만 지우고 실행해 보세요. 어느 `assert`가 실패하나요? 끝난 뒤의 이름은 달라지나요? [[#^ex-00|연습문제 00]] · [[#^sol-00|해설 00]]

**면접 질문**: "JPA에서 `save`를 호출하지 않아도 수정이 저장되는 이유를 설명해 주세요."
- 꼬리 질문: `UPDATE` 로그가 찍혔는데 값이 그대로라면 무엇부터 확인하시겠어요?
- 꼬리 질문: `merge`에 넘긴 객체를 계속 수정하면 어떻게 되나요?
- 답과 채점 기준: [[#^iv-00|면접 질문 00]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 관리 상태의 엔티티를 바꾸면 `EntityManager`가 달라진 것을 알아채고 `UPDATE`를 만들어요.
2. `flush`는 SQL을 보내는 일이고, 확정은 커밋이 해요.
3. 저장됐는지는 끝난 뒤 새 트랜잭션에서 읽어서 확인해요.

**다음 장으로 넘어갈 기준**: 네 실험의 "끝난 뒤의 이름"을 표를 보지 않고 말할 수 있고, 커밋한 실행과 롤백한 실행의 `UPDATE`가 똑같다는 사실을 설명할 수 있으면 돼요.

#### 출처

- 관리 상태의 변경이 커밋할 때 반영되고, 그 밖의 시점에도 반영할 수 있다: [Jakarta Persistence 3.2 명세 3.3.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1955)
- `merge`가 상태를 관리되는 사본에 복사한다: [같은 명세 3.3.7.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1983)
- `detach` 뒤의 변경은 반영되지 않는다. 다만 `detach` 전에 바꾼 내용은 이미 나갔을 수도 있어서, 이식성 있는 코드는 `flush`를 먼저 부른다: [같은 명세 3.3.6절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#evicting-an-entity-instance-from-the-persistence-context)
- 롤백 뒤 객체의 상태는 롤백 시점 그대로 남는다: [같은 명세 3.4.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2049)
- 직접 실행: `Ch00RenameTest` 5개 테스트, MySQL 8.4와 PostgreSQL 17에서 통과

---

### 01장. JDBC로도 되는데 ORM은 무엇을 맡을까? ^jpa-01

#### 먼저 답부터

**ORM은 SQL을 없애 주는 도구가 아니라, 객체와 행 사이에서 값을 옮기고 맞추는 반복 작업을 맡는 도구예요.**

![[jpa-01-1_줄어든_것은_우리_코드예요.svg]]

- DB가 하는 일은 줄지 않아요. **우리가 쓰는 자바 코드**가 줄어요.
- 같은 행을 두 번 읽어도 **같은 객체 하나**로 돌려줘요.
- 대신 어떤 SQL이 언제 나가는지 **확인하는 일**이 우리 몫으로 남아요.

#### 어떤 일이 있었나요

> 이름 하나 바꾸는 데 `SELECT` 한 번, `UPDATE` 한 번이면 끝이에요. SQL을 쓸 줄 아는데 왜 JPA를 배워야 할까요?

**ORM**(Object-Relational Mapping)은 "객체와 관계형 표를 짝짓는 일"이라는 뜻이에요. 이 장을 마치면 같은 조회와 수정을 JDBC와 JPA로 나란히 읽고, 어떤 기능에는 ORM을 쓰지 않을지 말할 수 있어요.

먼저 알면 좋은 것: `save` 없이 이름을 바꾼 실험([[#^jpa-00|00장]])

#### 눈으로 따라가기: 열을 필드로 옮기는 사람이 달라요

![[jpa-01-2_열과_필드를_짝지어요.svg]]

**JDBC**(Java Database Connectivity)는 자바가 DB와 이야기하는 가장 낮은 단계의 표준 도구예요. JPA도 결국 안에서 JDBC를 불러요. JDBC만 쓰면 열이 하나 늘 때마다 `SELECT` 문, 열을 옮기는 곳, `UPDATE` 문, 물음표를 채우는 곳을 모두 고쳐야 해요.

**코드: JDBC로 찾고, 바꾸고, 확정해요**

```java src=Ch01JdbcAndJpaTest#jdbc-use
try (Connection con = dataSource.getConnection()) {
    con.setAutoCommit(false);                        // 여기서 트랜잭션을 시작해요
    StationRow row = find(con, "A", "S1");
    row.nameKo = "가람역 2번 출구";   // 필드만 바꿔서는 아무 일도 없어요
    int changed = updateName(con, row);              // UPDATE를 직접 불러야 해요
    if (changed != 1) throw new IllegalStateException("대여소가 없어요");
    con.commit();                                    // 확정도 직접 해요
}
```

**코드: 같은 일을 JPA로 하면 이만큼이에요**

```java src=Ch01JdbcAndJpaTest#jpa-use
tx.executeWithoutResult(status -> {
    Station station = em.find(Station.class, new StationId("A", "S1"));
    station.rename("가람역 2번 출구");
});
```

> [!note]- 더 깊이: JDBC의 `find`와 `updateName` 안쪽, JPA의 짝을 적은 곳
> ```java src=Ch01JdbcAndJpaTest#jdbc-find
> static StationRow find(Connection con, String tenantId,
>         String stationId) throws SQLException {
>     String sql = "select tenant_id, station_id, name_ko from station "
>             + "where tenant_id = ? and station_id = ?";
>     try (PreparedStatement ps = con.prepareStatement(sql)) {
>         ps.setString(1, tenantId);                       // 물음표를 값으로 채우고
>         ps.setString(2, stationId);
>         try (ResultSet rs = ps.executeQuery()) {
>             if (!rs.next()) return null;                 // 행이 있는지 확인하고
>             return new StationRow(rs.getString("tenant_id"),
>                     // 열을 필드로 옮겨요
>                     rs.getString("station_id"), rs.getString("name_ko"));
>         }
>     }
> }
> 
> static int updateName(Connection con, StationRow row) throws SQLException {
>     String sql = "update station set name_ko = ? where tenant_id = ? "
>             + "and station_id = ?";
>     try (PreparedStatement ps = con.prepareStatement(sql)) {
>         ps.setString(1, row.nameKo);
>         ps.setString(2, row.tenantId);
>         ps.setString(3, row.stationId);
>         return ps.executeUpdate();                       // 바뀐 행 수를 돌려받아요
>     }
> }
> ```
>
> **JPA에서 열과 필드의 짝을 적어 둔 곳**
>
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

##### 실행 직전: 두 방식의 SQL은 얼마나 다를까요?

JPA가 코드는 훨씬 짧아요. DB로 가는 SQL도 짧거나 적을까요? 문장 수, 순서, 바뀐 행 수를 예상해 보세요.

##### 실행 직후: DB가 받은 일은 거의 같아요

| 순서 | JDBC로 쓴 코드 | JPA로 쓴 코드 |
|---|---|---|
| 먼저 | `SELECT` 1번, 읽은 행 1 | `SELECT` 1번, 읽은 행 1 |
| 그다음 | `UPDATE` 1번, 바뀐 행 1 | `UPDATE` 1번, 바뀐 행 1 |
| 끝 | commit | commit |

JPA의 SQL은 별명과 키 열의 순서가 다를 뿐이에요. **JPA를 써도 DB가 할 일이 줄어들지는 않아요.**

> [!quote]- 실행 기록 원본: JDBC와 JPA가 보낸 SQL
> **JDBC로 직접 쓴 쪽**
>
> ```text out=01-jdbc
>  1  select tenant_id, station_id, name_ko
>       from station
>       where tenant_id = ? and station_id = ?
>       바인딩 A | S1  → 읽은 행 1
>  2  update station set name_ko = ? where tenant_id = ? and station_id = ?
>       바인딩 가람역 2번 출구 | A | S1  → 바뀐 행 1
>  3  [commit]
> ```
>
> **JPA 쪽**
>
> ```text out=01-jpa
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 가람역 2번 출구 | S1 | A  → 바뀐 행 1
>  3  [commit]
> ```

#### 같은 행을 두 번 읽어도 객체는 하나예요

![[jpa-01-3_행_하나에_객체가_몇_개.svg]]

큰 서비스에서는 서로 다른 메서드가 같은 대여소를 각각 읽고 각각 고쳐요. JDBC로 만든 객체는 서로를 몰라서 어느 쪽이 맞는지 알기 어려워져요. JPA는 두 번째 `find`에서 `SELECT`를 보내지도 않고, 이미 읽어 둔 객체를 돌려줘요.

**코드: 두 방식으로 두 번씩 읽어 봐요**

```java src=Ch01JdbcAndJpaTest#identity
try (Connection con = dataSource.getConnection()) {
    StationRow first = find(con, "A", "S1");
    StationRow second = find(con, "A", "S1");
    first.nameKo = "바꾼 이름";   // second는 여전히 "가람역"이에요
}

tx.executeWithoutResult(status -> {
    Station first = em.find(Station.class, new StationId("A", "S1"));
    Station second = em.find(Station.class, new StationId("A", "S1"));
});
```

**정확히 말하면** 객체가 하나인 것은 **영속성 컨텍스트 하나 안에서만**이에요. 다른 트랜잭션에서 다시 읽으면 다른 객체예요([[#^jpa-04|04장]]).

> [!quote]- 실행 기록 원본: 두 번 읽었을 때의 SQL과 비교 결과
> ```text out=01-identity
> JDBC  first == second  false
> JDBC  second의 이름     가람역
>  1  select tenant_id, station_id, name_ko
>       from station
>       where tenant_id = ? and station_id = ?
>       바인딩 A | S1  → 읽은 행 1
>  2  select tenant_id, station_id, name_ko
>       from station
>       where tenant_id = ? and station_id = ?
>       바인딩 A | S1  → 읽은 행 1
> 
> JPA   first == second  true
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  [commit]
> ```

#### 객체와 표는 세상을 다르게 표현해요

값을 옮기는 것이 전부라면 작은 도우미 메서드로도 충분해요. ORM이 필요한 진짜 이유는 이 차이를 메우는 일이 어렵기 때문이에요. 흔히 **객체-관계 불일치**라고 불러요.

| 질문 | 자바 객체 | 관계형 표 | ORM이 맡는 일 |
|---|---|---|---|
| 같은 것인지 어떻게 아나 | `==`(같은 객체)와 `equals`(같은 값) | 기본키 값 | 한 컨텍스트 안에서 같은 키는 같은 객체로 돌려줘요([[#^jpa-04\|04장]]) |
| 다른 것과 어떻게 연결하나 | 참조. `rental.getStation()` | 외래키 값. 조인으로 이어요 | 참조와 외래키를 짝지어요([[#^jpa-12\|12장]]) |
| 연결의 방향 | 한쪽만 알 수 있어요 | 조인은 어느 쪽에서 시작해도 돼요 | 외래키를 쓰는 쪽을 정해 둬요([[#^jpa-12\|12장]]) |
| 상속 | 클래스 상속 | 없음 | 상속을 표로 옮기는 전략을 제공해요([[#^jpa-15\|15장]]) |
| 한꺼번에 얼마나 읽나 | 필요할 때 참조를 따라가요 | 조인으로 한 번에 가져와요 | 미룰지 함께 읽을지 정하게 해 줘요([[#^jpa-20\|20장]]) |

#### "JPA를 쓴다"는 여러 도구를 함께 쓴다는 뜻이에요

![[jpa-01-4_여섯_도구가_놓인_자리.svg]]

| 이름 | 정체 | 혼자 쓸 수 있나 |
|---|---|---|
| ORM | 개념. 객체와 표를 짝지어요 | 개념이라 구현이 필요해요 |
| JDBC | 자바 표준 API. SQL을 보내고 결과를 받아요 | 예 |
| Jakarta Persistence (JPA) | 표준 명세. `EntityManager`, `@Entity`처럼 **무엇을 약속하는지** 정해요 | 아니요. 구현체가 필요해요 |
| Hibernate ORM | JPA의 구현체. SQL을 만들어요. 표준에 없는 기능도 있어요 | 예. Spring 없이도 돼요 |
| Spring Data JPA | Spring의 라이브러리. 저장소 인터페이스만 쓰면 구현을 만들어 줘요 | 아니요. JPA 구현체 위에서 동작해요 |
| Querydsl | 별도 라이브러리. 쿼리를 문자열 대신 자바 코드로 조립해요 | JPA 모듈은 JPA 위에서 동작해요([[#^jpa-19\|19장]]) |

**정확히 말하면** 코드의 `import`를 보면 어느 도구인지 알 수 있어요. `jakarta.persistence`는 표준, `org.hibernate`는 구현체, `org.springframework.data`는 Spring Data예요. 오래된 글의 `javax.persistence`는 Jakarta로 이름이 바뀌기 전 패키지라서 이 책의 버전에서는 동작하지 않아요.

#### 틀리기 쉬운 경우

| 잘못된 생각 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| "JPA를 쓰면 SQL을 몰라도 돼요" | 아래 반복문은 대여소가 1,000개면 `UPDATE`를 1,000번 보내요 | "이 코드가 어떤 SQL이 될까?"를 늘 물어요. DB에는 `update station set name_ko = trim(name_ko)` 한 문장이면 돼요 |
| "JDBC를 쓰면 무조건 빨라요" | 두 방식의 SQL은 같았어요. 느린 원인은 대부분 **SQL의 수와 모양**이에요 | 바꾸기 전에 측정해요([[#^jpa-33\|33장]]) |

**코드: 자바만 보면 평범하지만 UPDATE가 1,000번 나가요**

```java
for (Station station : stations.findAll()) {          // 1,000개를 전부 읽고
    station.rename(station.getNameKo().strip());      // 하나씩 바꿔요
}
```

#### 더 나은 선택

| 상황 | 먼저 고려할 방법 | 이유 |
|---|---|---|
| 규칙이 있는 한 건 조회와 수정 | JPA 엔티티 | 변경 감지와 버전 검사가 도움이 돼요 |
| 화면에 보여 줄 목록 | DTO 조회(JPQL, Querydsl) | 관리할 필요가 없으니 엔티티가 아니어도 돼요([[#^jpa-18\|18장]]) |
| 여러 표를 묶는 통계 | SQL을 직접(네이티브 SQL, JDBC) | 집계는 표의 언어가 더 정확해요([[#^jpa-32\|32장]]) |
| 수십만 건 적재 | JDBC 배치, DB의 적재 도구 | 객체를 관리하는 비용이 커져요([[#^jpa-28\|28장]]) |
| 표가 몇 개뿐인 작은 도구 | JDBC, `JdbcTemplate` | 배우고 설정할 것이 더 적어요 |

한 서비스 안에서 섞어 쓰는 것이 보통이에요. 어디까지 JPA를 쓸지는 마지막 장([[#^jpa-35|35장]])에서 정해요.

#### 스스로 확인하기

**직접 바꿔 볼 과제**: `station` 표에 주소 열이 하나 늘었다고 생각해 보세요. JDBC 코드와 JPA 코드에서 각각 몇 군데를 고쳐야 하나요? [[#^ex-01|연습문제 01]] · [[#^sol-01|해설 01]]

**면접 질문**: "JPA, Hibernate, Spring Data JPA의 차이를 설명해 주세요."
- 꼬리 질문: JPA를 쓰면 SQL 실행 횟수가 줄어드나요?
- 꼬리 질문: 어떤 기능이라면 JPA를 쓰지 않으시겠어요?
- 답과 채점 기준: [[#^iv-01|면접 질문 01]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. ORM은 SQL을 없애지 않고, 객체와 행을 옮기고 맞추는 일을 맡아요.
2. JPA는 약속, Hibernate는 구현, Spring Data JPA는 그 위의 편의 도구예요.
3. JPA는 한 컨텍스트 안에서 같은 행을 같은 객체로 돌려줘요.

**다음 장으로 넘어갈 기준**: 여섯 도구의 이름만 보고 정체와 "혼자 쓸 수 있는지"를 설명할 수 있으면 돼요.

#### 출처

- 영속성 컨텍스트 안에서 기본키가 엔티티를 하나로 식별한다: [Jakarta Persistence 3.2 명세 2.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a132)
- `find`는 컨텍스트에 이미 있으면 거기서 돌려준다: [EntityManager API 문서](https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/entitymanager)의 `find`
- Hibernate의 표준 구현 범위: [Hibernate ORM 7.4 User Guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/) 2장 Architecture
- 직접 실행: `Ch01JdbcAndJpaTest` 3개 테스트

---

### 02장. Repository 메서드에서 DB까지 누가 누구를 부를까? ^jpa-02

#### 먼저 답부터

**인터페이스 뒤에는 Spring이 만든 대리 객체(프록시)가 있고, 호출은 트랜잭션, Hibernate, JDBC를 차례로 지나 DB에 닿아요.**

![[jpa-02-1_findById가_내려가는_길.svg]]

- 구현 클래스는 **Spring Data가 대신** 만들어 줘요.
- DB 연결은 엔티티가 아니라 **트랜잭션이** 빌리고 돌려줘요.
- 서비스에 트랜잭션이 없으면 메서드를 부를 때마다 **따로** 열고 닫아요.

#### 어떤 일이 있었나요

> `stations.findById(id)` 한 줄을 실행했어요. 우리는 `StationRepository`라는 인터페이스만 만들었는데, 구현 클래스는 누가 만들었고 DB 연결은 언제 빌렸을까요?

이 장을 마치면 오류가 났을 때 어느 층의 문제인지 좁힐 수 있고, "연결을 오래 붙잡는 코드"를 알아볼 수 있어요.

먼저 알면 좋은 것: 도구가 놓인 자리([[#^jpa-01|01장]])

#### 눈으로 따라가기: 인터페이스 자리에 대리 객체가 들어와요

![[jpa-02-2_대리_객체가_맡은_일.svg]]

**프록시**(proxy)는 진짜 객체 앞에 서서 호출을 먼저 받는 대리 객체예요. 비서가 전화를 먼저 받아 연결해 주는 것과 비슷해요. 다만 비서와 달리 스스로 판단하지 않고, 트랜잭션을 열고 닫기 같은 정해진 규칙만 수행해요.

**코드: 우리가 쓴 것은 이 한 줄뿐이에요**

```java src=StationRepository
public interface StationRepository extends JpaRepository<Station, StationId> {}
```

실제로 주입된 객체들의 정체를 찍어 봤어요.

| 이름 | 하는 일 | 몇 개 있나 |
|---|---|---|
| `StationRepository` 프록시 | 메서드 호출을 받아 알맞은 구현으로 보내요 | 저장소마다 1개 |
| `SimpleJpaRepository` | `findById`, `save` 같은 기본 메서드의 실제 구현이에요 | 저장소마다 1개 |
| `JpaTransactionManager` | 트랜잭션을 시작하고 커밋하거나 롤백해요 | 보통 애플리케이션에 1개 |
| `EntityManagerFactory` (Hibernate의 `SessionFactory`) | 매핑 정보를 갖고 `EntityManager`를 만들어요. 만드는 비용이 커요 | 애플리케이션에 1개 |
| `EntityManager` (Hibernate의 `Session`) | 영속성 컨텍스트를 갖고 엔티티를 관리해요. 가볍고 짧게 써요 | 트랜잭션마다 1개 |
| `HikariDataSource` | DB 연결을 미리 만들어 두고 빌려주는 **커넥션 풀**이에요 | 1개, 그 안에 연결 여러 개 |

**정확히 말하면** 필드에 주입받은 `em`도 프록시예요. 진짜 `EntityManager`는 여러 스레드가 함께 쓰면 안 돼요. 그런데도 필드 하나를 여러 요청이 함께 쓸 수 있는 이유는, 이 프록시가 부를 때마다 **지금 스레드의 트랜잭션에 묶인 진짜 `EntityManager`를** 찾아 넘겨주기 때문이에요.

> [!quote]- 실행 기록 원본: 주입된 객체들의 클래스 이름
> 숫자는 실행마다 달라서 `N`으로 바꿨어요.
>
> ```text out=02-who
> StationRepository 빈의 클래스     jdk.proxyN.$ProxyN
>   JDK 프록시인가                  true
>   프록시 뒤의 구현                org.springframework.data.jpa.repository.support.SimpleJpaRepository
> 트랜잭션 관리자                   org.springframework.orm.jpa.JpaTransactionManager
> EntityManagerFactory 뒤의 구현    org.hibernate.internal.SessionFactoryImpl
> 주입받은 em의 클래스              jdk.proxyN.$ProxyN
> 트랜잭션 안에서 em 뒤의 구현      org.hibernate.internal.SessionImpl
> DataSource 뒤의 구현              com.zaxxer.hikari.HikariDataSource
> ```

##### 실행 직전: 연결은 언제 빌릴까요?

트랜잭션을 시작하고, 자바 객체를 만들고, 첫 조회를 하고, 끝냈어요. 각 순간에 커넥션 풀에서 빌려 간 연결이 몇 개일지 예상해 보세요.

##### 실행 직후: SQL이 없어도 연결을 붙잡고 있어요

![[jpa-02-3_연결을_빌리는_때.svg]]

**코드: 네 순간마다 빌려 간 연결의 수를 적어요**

```java src=Ch02LayersTest#connection
tx.executeWithoutResult(status -> {
    mark(log, "트랜잭션 시작 직후");
    Station station = new Station(new StationId("A", "S9"), "새 대여소");
    mark(log, "Java 객체를 만든 직후");
    em.find(Station.class, new StationId("A", "S1"));
    mark(log, "첫 조회 직후");
});
mark(log, "트랜잭션이 끝난 직후");
```

`new Station(...)`은 연결과 아무 관계가 없어요. 그런데 **트랜잭션을 시작하는 것만으로 연결 1개**를 빌렸어요. 트랜잭션 안에서 외부 API를 2초 기다리면 SQL을 하나도 보내지 않아도 연결을 2초 동안 붙잡아요. 풀에 연결이 10개뿐이라면 이런 요청 10개만으로 다른 요청이 모두 멈춰요([[#^jpa-25|25장]]).

**정확히 말하면** 미리 빌리는 이유는, 트랜잭션을 시작하려면 그 연결의 자동 커밋을 꺼야 하기 때문이에요. Spring Boot 4.1에는 첫 SQL까지 미루는 설정이 새로 생겼어요.

**코드: 연결을 늦게 빌리는 설정**

```yaml
spring:
  datasource:
    connection-fetch: lazy    # 기본값은 eager
```

> [!quote]- 실행 기록 원본: 기본 설정과 늦게 빌리는 설정
> **기본 설정**
>
> ```text out=02-connection
> 트랜잭션 시작 직후: 트랜잭션 있음, 풀에서 빌려 간 연결 1개, 그 사이 JDBC [connection 획득]
> Java 객체를 만든 직후: 트랜잭션 있음, 풀에서 빌려 간 연결 1개, 그 사이 JDBC (없음)
> 첫 조회 직후: 트랜잭션 있음, 풀에서 빌려 간 연결 1개, 그 사이 JDBC SELECT
> 트랜잭션이 끝난 직후: 트랜잭션 없음, 풀에서 빌려 간 연결 0개, 그 사이 JDBC [commit] [connection 반납]
> ```
>
> **`connection-fetch: lazy`**. `[connection 획득]`은 남지만 풀에서 빌려 간 연결은 0개예요. 겉으로는 연결처럼 보이는 가벼운 대리 객체만 받았고, 첫 `SELECT` 직전에야 진짜 연결을 빌렸어요. 같은 이름의 사건도 어느 층에서 봤는지에 따라 뜻이 달라요.
>
> ```text out=02-connection-lazy
> 트랜잭션 시작 직후: 트랜잭션 있음, 풀에서 빌려 간 연결 0개, 그 사이 JDBC [connection 획득]
> Java 객체를 만든 직후: 트랜잭션 있음, 풀에서 빌려 간 연결 0개, 그 사이 JDBC (없음)
> 첫 조회 직후: 트랜잭션 있음, 풀에서 빌려 간 연결 1개, 그 사이 JDBC SELECT
> 트랜잭션이 끝난 직후: 트랜잭션 없음, 풀에서 빌려 간 연결 0개, 그 사이 JDBC [commit] [connection 반납]
> ```

#### 오류 메시지의 패키지 이름이 실패한 층을 알려 줘요

SQL을 만든 것은 Hibernate이고, 트랜잭션을 열고 닫은 것은 Spring이고, 행을 찾은 것은 DB예요. 그래서 오류를 던진 클래스의 패키지만 봐도 어디를 볼지 좁혀져요.

| 보이는 패키지 | 층 | 흔한 원인 |
|---|---|---|
| `org.springframework.data` | Spring Data JPA | 메서드 이름을 해석하지 못함([[#^jpa-17\|17장]]) |
| `org.springframework.transaction` | Spring 트랜잭션 | 트랜잭션 없음, 이미 롤백 표시됨([[#^jpa-24\|24장]]) |
| `org.hibernate` | Hibernate | 매핑 오류, 세션이 닫힌 뒤 접근([[#^jpa-20\|20장]]) |
| `com.zaxxer.hikari` | 커넥션 풀 | 연결이 바닥남([[#^jpa-25\|25장]]) |
| `java.sql`, `com.mysql`, `org.postgresql` | JDBC 드라이버와 DB | 제약 위반, 잠금 대기, 연결 끊김 |

> [!note]- 더 깊이: `findById` 한 번이 오가는 차례와 실제 호출 스택
> ![[jpa-02-5_findById가_오가는_차례.svg]]
>
> **SQL이 실행되는 순간의 호출 스택**. 계층마다 첫 호출과 마지막 호출만 남겼어요.
>
> ```text out=02-stack
> 우리 테스트 코드: Ch02LayersTest.callStack
> Spring Data JPA: CrudMethodMetadataPostProcessor.invoke
> Spring 트랜잭션: TransactionInterceptor.invoke … TransactionInterceptor.proceedWithInvocation
> Spring Data JPA: DefaultMethodInvokingMethodInterceptor.invoke … SimpleJpaRepository.findById
> Spring ORM: SharedEntityManagerCreator.invoke … SharedEntityManagerCreator.invokeMethod
> Hibernate ORM: SessionImpl.find … DeferredResultSetAccess.executeQuery
> JDBC 경계 (관측 도구): JdbcSpy.lambda$statement$1
> 
>  1  [connection 획득]
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  3  [commit]
>  4  [connection 반납]
> ```

#### 서비스에 트랜잭션이 없으면 메서드마다 따로 열어요

![[jpa-02-4_따로_열린_두_트랜잭션.svg]]

`SimpleJpaRepository`의 조회 메서드에는 읽기 전용 트랜잭션이 붙어 있어요. 바깥에 트랜잭션이 없으면 메서드가 **각자 열고 닫아서**, 연결도 두 번, 커밋도 두 번, 영속성 컨텍스트도 두 개예요. 돌려받은 객체는 이미 준영속이라 이름을 바꿔도 저장되지 않아요.

**코드: 트랜잭션 없이 두 번 찾기**

```java src=Ch02LayersTest#no-tx
Station first = stations.findById(new StationId("A", "S1")).orElseThrow();
Station second = stations.findById(new StationId("A", "S1")).orElseThrow();
```

**코드: 하나의 업무는 서비스 메서드에서 묶어요**

```java
@Service
class StationService {
    private final StationRepository stations;
    StationService(StationRepository stations) { this.stations = stations; }

    @Transactional                                   // 업무의 경계는 서비스가 정해요
    public void rename(StationId id, String newName) {
        stations.findById(id).orElseThrow().rename(newName);
    }
}
```

**정확히 말하면** 서비스가 먼저 트랜잭션을 열면 저장소 메서드는 새로 열지 않고 **이미 열린 트랜잭션에 참여**해요.

> [!quote]- 실행 기록 원본: 트랜잭션 없이 두 번 찾은 SQL
> ```text out=02-no-tx
> first == second  false
>  1  [connection 획득]
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  3  [commit]
>  4  [connection 반납]
>  5  [connection 획득]
>  6  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  7  [commit]
>  8  [connection 반납]
> 
> first의 이름을 바꾼 뒤 DB의 이름 = 가람역
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 서비스에 트랜잭션이 없는데 여러 저장소 호출을 하나의 작업이라고 생각해요 | 호출마다 커밋돼서 중간에 실패해도 앞의 일은 남아요 | 서비스 메서드에 `@Transactional`을 붙여요 |
| 트랜잭션 안에서 외부 API를 기다려요 | SQL이 없어도 연결을 붙잡아요 | 외부 호출을 트랜잭션 밖으로 빼요([[#^jpa-25\|25장]]) |
| `connection-fetch: lazy`로 연결 부족을 해결하려고 해요 | 첫 SQL **앞의** 대기만 줄어요. 첫 SQL 뒤에 외부 API를 부르면 똑같이 붙잡아요 | 트랜잭션부터 짧게 만들어요 |

#### 더 나은 선택

| 고민 | 선택지 | 고르는 기준 |
|---|---|---|
| 저장소를 쓸까, `EntityManager`를 직접 쓸까 | 저장소 | 평범한 조회와 저장 |
| | `EntityManager` | `flush`, `clear`, `refresh`처럼 컨텍스트를 직접 다뤄야 할 때 |
| 연결을 미리 빌릴까, 늦게 빌릴까 | 기본값(미리) | 트랜잭션이 짧고 항상 SQL을 보낼 때 |
| | `connection-fetch: lazy` | SQL 없이 끝나는 트랜잭션이 많고, 풀이 부족한 원인으로 **측정된** 때 |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 트랜잭션 없이 두 번 찾는 실험을 `tx.executeWithoutResult`로 감싸면 연결 획득, 커밋 횟수와 `first == second`가 어떻게 바뀔까요? [[#^ex-02|연습문제 02]] · [[#^sol-02|해설 02]]

**면접 질문**: "인터페이스만 만들었는데 Spring Data JPA 저장소가 동작하는 이유는 무엇인가요?"
- 꼬리 질문: `EntityManager`는 스레드에 안전하지 않은데 필드로 주입받아 써도 되는 이유는요?
- 꼬리 질문: 트랜잭션 안에서 오래 걸리는 외부 호출을 하면 왜 위험한가요?
- 답과 채점 기준: [[#^iv-02|면접 질문 02]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 저장소 인터페이스 뒤에는 프록시와 `SimpleJpaRepository`가 있어요.
2. 연결은 엔티티가 아니라 트랜잭션이 빌리고 돌려줘요.
3. 서비스에 트랜잭션이 없으면 저장소 메서드마다 트랜잭션과 영속성 컨텍스트가 따로 생겨요.

**다음 장으로 넘어갈 기준**: 첫 그림을 가리고 `findById`가 거치는 참여자를 순서대로 말할 수 있으면 돼요.

#### 출처

- 저장소 기본 메서드의 트랜잭션 설정: [Spring Data JPA 4.1 Transactionality](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/transactions.html), 소스 `SimpleJpaRepository`(4.1.3)로 교차 확인
- 연결을 늦게 빌리는 설정: `spring.datasource.connection-fetch`, spring-boot-jdbc 4.1.3의 설정 메타데이터(기본값 `eager`)로 확인
- 트랜잭션에 묶인 `EntityManager` 프록시: [Spring Framework JPA 지원 문서](https://docs.spring.io/spring-framework/reference/7.0/data-access/orm/jpa.html)
- 직접 실행: `Ch02LayersTest`, `Ch02LazyConnectionTest`. 호출 스택은 Hibernate 7.4.15와 Spring Data JPA 4.1.3의 것이라 다른 버전에서는 클래스 이름이 다를 수 있어요

---

### 03장. 로그 한 줄로 어디까지 알 수 있을까? ^jpa-03

#### 먼저 답부터

**Hibernate의 SQL 로그는 "이런 문장을 실행하려고 했다"까지만 말해 줘요.**

![[jpa-03-1_로그_한_줄이_말하는_것.svg]]

- 커밋한 실행과 롤백한 실행의 SQL 로그는 **똑같아요.**
- 도구마다 **세는 대상**이 달라서 숫자도 달라요.
- 알고 싶은 것을 먼저 정하고, 거기에 맞는 도구를 골라요.

#### 어떤 일이 있었나요

> `update station set name_ko=? ...`가 로그에 찍혔어요. 저장된 걸까요? 이 로그 한 줄이 말해 주는 것과 말해 주지 않는 것을 나눠 볼 수 있나요?

이 장을 마치면 실습 프로젝트를 직접 실행하고, "커밋됐다면 저장됐다"는 결론([[#^jpa-00|00장]])을 스스로 확인할 수 있어요.

먼저 알면 좋은 것: 명령어를 입력하는 법. 준비물은 **JDK 21**과, DB를 상자째로 띄워 주는 **Docker**예요. MySQL을 따로 설치하지 않아도 돼요.

#### 실습을 먼저 돌려 봐요

```bash
cd _실습
java JoinCheck.java                     # [5, 4, 3, 2500, 2200, 300]이 나오면 돼요
docker version                          # Docker가 켜져 있는지 확인
./gradlew :core:test --tests '*Ch00*'   # 00장의 실험. 처음에는 몇 분 걸려요
```

마지막 명령이 성공하면 `기록/mysql/00-A1.txt`가 새로 쓰여요. 00장에서 접혀 있던 실행 기록이 바로 이 파일이에요. Windows에서는 `./gradlew` 대신 `gradlew.bat`을 쓰고, PostgreSQL로 돌리려면 끝에 `-Pdb=postgres`를 붙여요. 다른 명령은 [[#^top-10|실습 안내]]에 있어요.

| 준비 단계 | 누가 하나 | 확인하는 법 |
|---|---|---|
| 일회용 DB 띄우기 | Testcontainers | 테스트 중에 `docker ps`를 치면 보여요 |
| 표 만들기(스키마) | Flyway가 `db/migration`의 SQL을 실행 | `flyway_schema_history` 표가 생겨요 |
| 매핑과 표가 맞는지 검사 | Hibernate의 `ddl-auto: validate` | 열 이름이 틀리면 시작할 때 실패해요([[#^jpa-08\|08장]]) |
| 기준 데이터 넣기(시드) | 테스트가 실험마다 `db/seed`의 SQL을 실행 | 앞 실험의 결과가 남지 않아요 |
| 업무 코드 실행과 관찰 | 테스트 본문 | `기록/` 폴더의 파일 |
| 검증 | 새 트랜잭션의 JDBC 조회 | 업무 SQL 집계에서 빼고 세요 |

**정확히 말하면** `ddl-auto`는 Hibernate가 표를 어떻게 다룰지 정하는 설정이에요. `create`나 `update`로 두면 표를 만들거나 고치는데, 우리는 `validate`로 **검사만** 시켜요. 표에는 `CHECK` 제약처럼 엔티티에 적지 않은 규칙도 있어서, 표를 정하는 쪽을 하나로 두는 편이 안전해요.

#### 눈으로 따라가기: 커밋과 롤백은 SQL 로그에 없어요

이름을 바꾸고 `flush`한 다음, 한 번은 커밋하고 한 번은 롤백했어요.

**코드: Hibernate의 SQL 로그를 켜는 설정**

```yaml
logging:
  level:
    org.hibernate.SQL: debug              # 실행하려는 SQL
    org.hibernate.orm.jdbc.bind: trace    # ? 자리에 들어간 값
```

##### 실행 직전: 로그 두 묶음에서 롤백한 쪽을 찾을 수 있을까요?

`SELECT` 한 줄, `UPDATE` 한 줄, 바인딩된 값이 찍혀요. 무엇이 달라야 롤백한 쪽을 알 수 있을까요?

##### 실행 직후: 로그만으로는 찾을 수 없어요

| | 커밋한 실행 | 롤백한 실행 |
|---|---|---|
| `SELECT` 로그 | 같음 | 같음 |
| `UPDATE` 로그 | 같음 | 같음 |
| 바인딩된 이름 | 저장될 이름 | 취소될 이름 |
| 커밋이나 롤백 | **적혀 있지 않음** | **적혀 있지 않음** |

바인딩 로그에는 실제 값이 그대로 찍혀요. 이메일이나 전화번호도 마찬가지라서 **운영에서는 켜 두지 마세요.**

> [!quote]- 실행 기록 원본: 커밋한 실행과 롤백한 실행의 로그
> ```text out=03-log
> --- 커밋한 실행 ---
> DEBUG org.hibernate.SQL            select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko from station s1_0 where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (1:VARCHAR) <- [S1]
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (2:VARCHAR) <- [A]
> DEBUG org.hibernate.SQL            update station set name_ko=? where station_id=? and tenant_id=?
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (1:VARCHAR) <- [저장될 이름]
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (2:VARCHAR) <- [S1]
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (3:VARCHAR) <- [A]
> 
> --- 롤백한 실행 ---
> DEBUG org.hibernate.SQL            select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko from station s1_0 where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (1:VARCHAR) <- [S1]
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (2:VARCHAR) <- [A]
> DEBUG org.hibernate.SQL            update station set name_ko=? where station_id=? and tenant_id=?
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (1:VARCHAR) <- [취소될 이름]
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (2:VARCHAR) <- [S1]
> TRACE org.hibernate.orm.jdbc.bind  binding parameter (3:VARCHAR) <- [A]
> ```

#### 도구마다 서 있는 자리가 달라서 숫자도 달라요

![[jpa-03-2_자리마다_다른_숫자.svg]]

위쪽 도구는 "어떤 엔티티 때문에"를, 아래쪽 도구는 "실제로 무엇이 도착했는지"를 알려 줘요. JDBC가 `executeBatch`를 한 번 불렀는데 MySQL이 `INSERT`를 세 개 받은 것은, 드라이버의 기본 설정이 묶음을 풀어 하나씩 보내기 때문이에요. 한 문장으로 합치는 설정은 [[#^jpa-28|28장]]에서 켜 봐요.

**코드: 대여소 세 개를 묶어서 저장해요**

```java src=Ch03ObserveTest#batch
tx.executeWithoutResult(status -> {
    // INSERT를 묶어 보내라고 해요 (28장)
    em.unwrap(Session.class).setJdbcBatchSize(10);
    for (int i = 1; i <= 3; i++) {
        em.persist(new Station(new StationId("A", "T" + i), "임시 " + i));
    }
});
```

| 도구 | 무엇을 세나 | 이번 실험 | 알 수 없는 것 |
|---|---|---:|---|
| Hibernate 통계 `getEntityInsertCount` | 저장한 엔티티 수 | 3 | SQL 모양 |
| Hibernate 통계 `getPrepareStatementCount` | 준비한 JDBC 문장 수 | 1 | 실행 횟수, 바뀐 행 |
| `StatementInspector` | 준비 직전의 SQL 문자열을 한 번씩 받아요 | (재지 않음) | 바인딩 값, 결과 |
| JDBC 관측(`JdbcSpy`) | `execute`를 부른 횟수, 행 수, 커밋과 롤백 | 1 | 드라이버가 실제로 몇 번 전송했는지 |
| MySQL general log | 서버가 받은 문장 수 | 3 | 어느 자바 코드가 보냈는지 |

**정확히 말하면** 이 책은 주로 JDBC 자리에서 봐요. 커밋과 롤백, 행 수가 처음으로 보이는 자리이기 때문이에요. `JdbcSpy`는 `DataSource`를 감싸서 JDBC 호출을 순서대로 적는 이 책의 작은 도구예요. 실무에서는 같은 자리에 datasource-proxy나 p6spy 같은 라이브러리를 쓰기도 해요.

> [!quote]- 실행 기록 원본: 같은 저장을 다섯 자리에서 센 숫자
> ```text out=03-counters
> persist 호출                         3번
> 엔티티 INSERT 수 (Statistics)        3
> 준비한 문장 수 (Statistics)          1
> JDBC 실행 횟수 (JdbcSpy)             1
> DB가 받은 INSERT 문 (general log)    3
> 
>  1  insert into station (name_ko,station_id,tenant_id) values (?,?,?)
>       바인딩 묶음 3건  → 바뀐 행 3
>  2  [commit]
> ```

#### 관찰하려고 한 일이 결과에 섞여요

![[jpa-03-3_확인용_SQL이_섞이면.svg]]

업무 조회는 두 번 모두 1번이에요. N+1을 재는 [[#^jpa-21|21장]]에서 이런 실수를 하면 원인을 엉뚱한 데서 찾게 돼요. 그래서 실습의 `SqlTrace.verify(...)`는 검증용 SQL에 표시를 달아 집계에서 빼요.

**코드: 그냥 던진 확인과 표시한 확인**

```java src=Ch03ObserveTest#verify
em.find(Station.class, new StationId("A", "S1"));   // 업무 SQL 1번
// 내가 확인하려고 던진 SQL
jdbc.queryForObject("select count(*) from station", Integer.class);
long mixed = SqlTrace.sqlCount();

em.find(Station.class, new StationId("A", "S1"));
SqlTrace.verify(() ->
        jdbc.queryForObject("select count(*) from station", Integer.class));
long separated = SqlTrace.sqlCount();
```

**정확히 말하면** 관찰은 숫자만 더하는 것이 아니라 **결과를 바꾸기도** 해요. 디버거로 엔티티를 펼치거나 `toString`에 연관 필드를 넣으면 `SELECT`가 나가고([[#^jpa-20|20장]]), 조회 자체가 `flush`를 일으키기도 해요([[#^jpa-06|06장]]).

> [!quote]- 실행 기록 원본: 섞어서 센 횟수와 검증을 뺀 횟수
> ```text out=03-verify
> 섞어서 셈     2번
> 검증을 뺌     1번
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `UPDATE` 로그를 보고 저장됐다고 판단해요 | 롤백한 실행의 로그도 똑같아요 | 새 트랜잭션에서 읽어요 |
| 확인하려고 던진 SQL까지 함께 세요 | 업무 쿼리가 늘어난 것처럼 보여요 | 확인용 SQL은 표시하고 빼요 |
| SQL 시점을 보는 도중에 엔티티를 펼치거나 더 조회해요 | 보려는 행동이 `SELECT`와 `flush`를 일으켜요 | 기록만 남기고, 끝난 뒤에 봐요 |
| 운영에서 바인딩 로그를 켜 둬요 | 개인정보가 로그에 남고, 로그가 많아져 느려져요 | 느린 쿼리만 남기고, 의심되는 요청은 테스트로 재현해요 |

#### 더 나은 선택

| 알고 싶은 것 | 볼 도구 |
|---|---|
| 이 코드가 어떤 SQL을 만들지 | Hibernate SQL 로그 |
| 저장이 확정됐는지 | 새 트랜잭션의 조회 |
| 쿼리가 몇 번 실행됐는지 | JDBC 관측 도구, 또는 배치가 아닐 때 `getPrepareStatementCount` |
| 왜 느린지 | DB의 `EXPLAIN ANALYZE`, 슬로 쿼리 로그 |
| 연결이 부족한지 | HikariCP의 활성 연결 수와 대기 수 |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: `Ch00RenameTest`에서 `save` 없이 커밋하는 실험(A1)을 실행한 다음, 이름을 여러분이 정한 값으로 바꿔 다시 실행하고 기록 파일이 바뀌는지 확인해 보세요. 그리고 로그만 보고 알 수 있는 사실과 알 수 없는 사실을 나눠 보세요. [[#^ex-03|연습문제 03]] · [[#^sol-03|해설 03]]

**면접 질문**: "운영에서 '저장이 안 돼요'라는 신고가 왔는데 `UPDATE` 로그는 있어요. 어떻게 확인하시겠어요?"
- 꼬리 질문: Hibernate 통계의 문장 수와 DB가 받은 문장 수가 다를 수 있는 이유는요?
- 꼬리 질문: 운영에서 바인딩 로그를 켜 두면 무엇이 문제인가요?
- 답과 채점 기준: [[#^iv-03|면접 질문 03]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. SQL 로그는 실행 시도를 보여 줄 뿐, 커밋을 보여 주지 않아요.
2. 도구마다 세는 대상이 달라서 숫자가 다를 수 있어요.
3. 검증용 SQL은 업무 SQL과 나눠서 세요.

**다음 장으로 넘어갈 기준**: 여러분의 컴퓨터에서 `Ch00RenameTest`가 통과하고, "저장됐다"는 사실을 어떤 증거로 확인할지 말할 수 있으면 1부를 마쳐도 돼요.

#### 출처

- Hibernate 통계가 세는 값: [Statistics API](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/stat/Statistics.html)의 `getEntityInsertCount`, `getPrepareStatementCount`
- `StatementInspector`가 끼어드는 자리: [StatementInspector API](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/resource/jdbc/spi/StatementInspector.html)
- Testcontainers와 Spring Boot: [Spring Boot 4.1 Testcontainers](https://docs.spring.io/spring-boot/4.1/reference/testing/testcontainers.html)
- 직접 실행: `Ch03ObserveTest` 3개 테스트. general log 비교는 MySQL에서만 했어요

---

---

## 2부. 객체의 생명주기와 트랜잭션 안의 상태 ^top-2



> [!abstract] 2부에서 할 수 있게 되는 일
> 1부에서 "작업대"라고 불렀던 **영속성 컨텍스트**를 자세히 봐요. 어떤 객체가 작업대에 있고, 언제 올라가고 내려가며, 언제 SQL로 나가는지 예측하게 돼요. JPA에서 겪는 "저장이 안 돼요", "왜 SELECT가 먼저 나가죠?"의 대부분은 이 네 장 안에 답이 있어요.
>
> 먼저 알아야 할 것: [[#^jpa-00|00장]]의 네 실험, 커밋과 롤백의 차이

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-04\|04장]] | 같은 ID를 두 번 읽었는데 왜 같은 객체일까? | 네 가지 상태를 구분하고 SELECT 여부를 예측해요 |
| [[#^jpa-05\|05장]] | `save`는 INSERT일까, UPDATE일까? | `save`가 어느 길로 갈지 미리 말해요 |
| [[#^jpa-06\|06장]] | 값은 바뀌었는데 UPDATE는 왜 뒤늦게 나갈까? | flush가 일어나는 시점과 SQL 순서를 짚어요 |
| [[#^jpa-07\|07장]] | `clear`를 했더니 무엇이 사라졌을까? | 변경을 잃거나 남의 값을 덮는 코드를 찾아요 |

---

### 04장. 같은 ID를 두 번 읽었는데 왜 같은 객체일까? ^jpa-04

#### 먼저 답부터

**영속성 컨텍스트가 "키와 객체"의 목록을 갖고 있어서, 이미 있는 키는 DB에 가지 않고 그 객체를 돌려줘요.**

![[jpa-04-1_키로_찾는_목록.svg]]

- 이 목록을 **1차 캐시**라고 불러요. 트랜잭션이 다르면 목록도 달라요.
- `find`는 목록에 있으면 끝나지만, **조건으로 찾는 JPQL은 매번 DB에** 가요.
- 이미 관리 중인 객체의 값은 다시 조회해도 바뀌지 않아요.

#### 어떤 일이 있었나요

> `em.find(Station.class, id)`를 두 번 불렀더니 `==`가 `true`예요. DB에서 두 번 읽었다면 객체도 둘이어야 하지 않을까요?

이 장을 마치면 엔티티의 네 가지 상태를 구분하고, `find`, JPQL, `getReference`가 각각 언제 `SELECT`를 보내는지 예측할 수 있어요.

먼저 알면 좋은 것: 관리 상태와 변경 감지([[#^jpa-00|00장]])

#### 눈으로 따라가기: 트랜잭션이 다르면 객체도 달라요

##### 실행 직전: SELECT는 몇 번 나갈까요?

A/S1을 같은 트랜잭션에서 두 번 찾고, 다른 트랜잭션에서 한 번 더 찾아요. `==`의 결과와 `SELECT` 횟수를 예상해 보세요.

**코드: 같은 트랜잭션에서 두 번, 다른 트랜잭션에서 한 번**

```java src=Ch04IdentityTest#identity
Station[] kept = new Station[2];
tx.executeWithoutResult(status -> {
    kept[0] = em.find(Station.class, A_S1);
    Station again = em.find(Station.class, A_S1);
});
tx.executeWithoutResult(status -> kept[1] = em.find(Station.class, A_S1));
```

##### 실행 직후: "같다"에는 세 가지 뜻이 있어요

| 비교 | 같은 컨텍스트에서 두 번 | 다른 컨텍스트에서 다시 |
|---|---|---|
| 같은 객체인가 (`==`) | 같다 | **다르다** |
| DB에 갔나 | 처음 한 번만 | **또 한 번** |
| 값이 같은가 (키와 이름) | 같다 | 같다 |

서로 다른 트랜잭션에서 읽은 두 객체를 `==`로 비교하는 코드는 컴파일도 되고 가끔 통과도 해서 더 위험해요. 비교가 필요하면 키를 비교해요. `equals`를 만드는 법은 [[#^jpa-10|10장]]에서 다뤄요.

> [!quote]- 실행 기록 원본: 두 번 찾기와 새 컨텍스트에서 찾기
> ```text out=04-identity
> 같은 컨텍스트에서 두 번 find:  == true, SELECT 1번
> 새 컨텍스트에서 find:          == false, SELECT 1번
> 키가 같은가: true, 이름이 같은가: true
> ```

#### 네 상태 가운데 관리 상태만 지켜봐요

![[jpa-04-2_엔티티의_네_가지_상태.svg]]

준영속에서 관리로 돌아가는 화살표가 **없어요.** `merge`는 준영속 객체를 되돌리는 대신 관리되는 다른 객체를 돌려주기 때문이에요.

| 상태 | 뜻 | `em.contains` | 필드를 바꾸면 |
|---|---|---|---|
| 비영속 (new) | 방금 `new`로 만든 객체. JPA는 존재를 몰라요 | `false` | 아무 일도 없어요 |
| 관리 (managed) | 영속성 컨텍스트에 등록된 객체 | `true` | `UPDATE`가 될 수 있어요 |
| 준영속 (detached) | 전에는 관리됐지만 지금은 아닌 객체. `clear`를 불러도 이 상태가 돼요 | `false` | 아무 일도 없어요 |
| 삭제 (removed) | 지우기로 표시한 객체 | `false` | 곧 `DELETE`돼요 |

상태가 바뀌는 순간과 SQL이 나가는 순간은 달라요. `persist` 직후에도 SQL은 없고 `flush`에서 `INSERT`가 나갔어요. `remove`도 표시만 해 두고 커밋할 때 `DELETE`가 나갔어요.

**정확히 말하면** 비영속과 준영속은 `contains`로 구분할 수 없어요. 차이는 **DB에 그 키의 행이 있느냐**인데, 객체만 봐서는 알 수 없어요. 이 애매함이 `save`가 `INSERT`인지 `UPDATE`인지의 문제로 이어져요([[#^jpa-05|05장]]).

> [!quote]- 실행 기록 원본: 상태마다 `contains`와 그 사이에 나간 SQL
> 상태를 천천히 바꾸려고 `EntityManager`를 직접 만들었어요.
>
> ```java src=Ch04IdentityTest#states
> // 상태를 천천히 보려고 직접 만들어요
> try (EntityManager own = emf.createEntityManager()) {
>     own.getTransaction().begin();
>     Station s = new Station(new StationId("A", "S9"), "새 대여소");
>     show(log, own, s, "new로 만든 직후 (비영속)");
>     own.persist(s);
>     show(log, own, s, "persist 직후 (관리)");
>     own.flush();
>     show(log, own, s, "flush 직후 (관리)");
>     own.detach(s);
>     show(log, own, s, "detach 직후 (준영속)");
>     Station managed = own.merge(s);
>     show(log, own, managed, "merge가 돌려준 객체 (관리)");
>     own.remove(managed);
>     show(log, own, managed, "remove 직후 (삭제)");
>     own.getTransaction().commit();
>     show(log, own, managed, "커밋 뒤");
> }
> ```
>
> **결과**
>
> ```text out=04-states
> new로 만든 직후 (비영속): contains=false, 그 사이 SQL: 없음
> persist 직후 (관리): contains=true, 그 사이 SQL: 없음
> flush 직후 (관리): contains=true, 그 사이 SQL: INSERT
> detach 직후 (준영속): contains=false, 그 사이 SQL: 없음
> merge가 돌려준 객체 (관리): contains=true, 그 사이 SQL: SELECT
> remove 직후 (삭제): contains=false, 그 사이 SQL: 없음
> 커밋 뒤: contains=false, 그 사이 SQL: DELETE
> ```

#### 다시 조회해도 관리 중인 객체의 값은 그대로예요

![[jpa-04-3_표는_새_이름_객체는_옛_이름.svg]]

내가 A/S1을 읽은 뒤, 다른 요청이 이름을 바꾸고 커밋까지 했어요. **JPQL**(표 대신 엔티티를 대상으로 쓰는 쿼리 언어, [[#^jpa-16|16장]])은 DB에 다녀오지만, 돌아온 행의 키가 목록에 이미 있으면 **관리 중인 객체를 그대로** 돌려줘요. 내가 고치던 값을 조회가 덮어쓰면 안 되기 때문이에요. 이름만 받으면 엔티티가 아니라 문자열이라서 DB가 준 값이 나와요.

**코드: 같은 행을 엔티티로도, 이름만으로도 받아요**

```java src=Ch04IdentityTest#jpql
TransactionTemplate readCommitted = new TransactionTemplate(tx.getTransactionManager());
readCommitted.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);

readCommitted.executeWithoutResult(status -> {
    Station first = em.find(Station.class, A_S1);
    // 다른 연결에서 바꾸고 커밋까지 해요
    renameFromAnotherTransaction("다른 요청이 바꾼 이름");

    Station fromJpql = em.createQuery("select s from Station s "
            + "where s.id = :id", Station.class)
            .setParameter("id", A_S1).getSingleResult();
    String nameOnly = em.createQuery("select s.nameKo from Station s "
            + "where s.id = :id", String.class)
            .setParameter("id", A_S1).getSingleResult();

    em.refresh(first);
});
```

**정확히 말하면** 이 실험은 격리 수준을 READ COMMITTED로 낮췄어요. MySQL의 기본값인 REPEATABLE READ에서는 같은 데이터를 다시 읽어도 처음 본 시점의 값을 돌려줘서, 다른 요청의 커밋이 아예 보이지 않아요. DB의 격리 수준과 1차 캐시는 **서로 다른 층의 장치**예요.

> [!quote]- 실행 기록 원본: 세 가지로 받은 이름
> ```text out=04-jpql
> SELECT 2번 실행
> 엔티티로 받기:   같은 객체 true, 이름 = 가람역
> 이름만 받기:     다른 요청이 바꾼 이름
> refresh 한 뒤:   다른 요청이 바꾼 이름
> ```

#### getReference는 키만 아는 대리 객체를 줘요

![[jpa-04-4_키만_든_대리_객체.svg]]

외래키만 채우면 되고 값은 필요 없을 때 `SELECT` 한 번을 아낄 수 있어요. 대신 **없는 키로 불러도 그 순간에는 조용하고**, 값을 읽을 때 `EntityNotFoundException`이 나요.

**코드: 값을 읽을 때까지 기다리는 참조**

```java src=Ch04IdentityTest#reference
tx.executeWithoutResult(status -> {
    Station ref = em.getReference(Station.class, A_S1);
    ref.getId();
    ref.getNameKo();
});
tx.executeWithoutResult(status -> {
    Station ghost = em.getReference(Station.class, new StationId("A", "없음"));
    assertThatThrownBy(ghost::getNameKo)
            .isInstanceOf(EntityNotFoundException.class)
            .satisfies(e -> log.line("값을 읽는 순간 %s",
                    e.getClass().getSimpleName()));
});
```

| 방법 | `SELECT` | 없는 키 | 언제 쓰나 |
|---|---|---|---|
| `find` | 컨텍스트에 없을 때 1번 | `null` | 값을 읽거나 바꿀 때 |
| JPQL | 부를 때마다 | 빈 결과 또는 예외 | 키가 아닌 조건으로 찾을 때 |
| `getReference` | 값을 읽을 때 1번 | 나중에 예외 | 외래키만 채울 때 |

**정확히 말하면** 표준은 없는 키로 부르는 즉시 예외를 던지는 것도 허용해요. 값을 읽을 때 던진 것은 Hibernate에서 관찰한 결과예요.

> [!quote]- 실행 기록 원본: 참조를 받고, 번호를 읽고, 이름을 읽었을 때
> ```text out=04-reference
> getReference 직후   SELECT 0번, 진짜 Station 클래스인가 false, 초기화됐나 false
> getId() 뒤          SELECT 0번
> getNameKo() 뒤      SELECT 1번, 초기화됐나 true
> 이어서 find         같은 객체인가 true
> 없는 키도 참조는 만들어진다: A/없음
> 값을 읽는 순간 EntityNotFoundException
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 다른 요청의 변경을 확인하려고 `find`를 다시 불러요 | 1차 캐시에서 끝나요. DB에 가지 않아요 | `em.refresh(station)`을 쓰거나 새 트랜잭션에서 읽어요 |
| 1차 캐시를 성능 기능으로 기대해요 | 요청마다 컨텍스트가 새로 생겨서 다른 요청이 읽어 둔 대여소는 도움이 안 돼요 | 여러 요청이 함께 쓰는 캐시는 다른 장치예요([[#^jpa-29\|29장]]) |
| 저장하고 같은 트랜잭션에서 `find`로 확인하는 테스트를 써요 | 방금 넣은 객체를 돌려받아요. 표에 들어갔는지는 확인하지 못했어요 | `flush`하고 비운 뒤 읽거나 새 트랜잭션에서 읽어요([[#^jpa-31\|31장]]) |

#### 더 나은 선택

| 상황 | 선택 | 이유 |
|---|---|---|
| 결제 시도를 저장하는데 대여는 키만 안다 | `getReference(Rental.class, id)` | 외래키를 채우는 데 대여의 값은 필요 없어요 |
| 결제 시도를 저장하면서 대여가 있는지 확인도 해야 한다 | `find` | 없는 키를 일찍 알아채요. 참조는 나중에 외래키 오류로 터져요 |
| 화면에 이름만 보여 준다 | 이름만 고르는 JPQL | 관리할 엔티티가 필요 없어요([[#^jpa-18\|18장]]) |
| 방금 다른 트랜잭션이 바꾼 값을 읽어야 한다 | `refresh` 또는 새 트랜잭션 | 컨텍스트는 먼저 읽은 객체를 지켜요 |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 두 번 찾는 실험에서 두 `find` 사이에 `em.clear()`를 넣으면 `==`와 `SELECT` 횟수가 어떻게 바뀔까요? [[#^ex-04|연습문제 04]] · [[#^sol-04|해설 04]]

**면접 질문**: "JPA의 1차 캐시는 무엇이고, 애플리케이션 전체의 캐시와 어떻게 다른가요?"
- 꼬리 질문: JPQL로 조회해도 같은 객체가 나오는데, 그럼 JPQL도 SELECT를 생략하나요?
- 꼬리 질문: `find`와 `getReference`는 언제 다르게 쓰나요?
- 답과 채점 기준: [[#^iv-04|면접 질문 04]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 한 영속성 컨텍스트 안에서는 키 하나에 객체도 하나예요.
2. `find`는 컨텍스트에 있으면 DB에 가지 않고, JPQL은 항상 DB에 가요.
3. 이미 관리 중인 객체의 값은 다시 조회해도 바뀌지 않아요. `refresh`가 필요해요.

**다음 장으로 넘어갈 기준**: 네 상태를 그림 없이 그리고, 각 상태에서 필드를 바꿨을 때 어떻게 되는지 말할 수 있으면 돼요.

#### 출처

- 네 가지 상태와 전이: [Jakarta Persistence 3.2 명세 3.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1929), `contains`의 판정은 [3.3.8절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#managed-instances)
- `getReference`가 예외를 던지는 시점: [EntityManager API 문서](https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/entitymanager)
- MySQL의 격리 수준: [InnoDB Transaction Isolation Levels](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html)
- 직접 실행: `Ch04IdentityTest` 4개 테스트

---

### 05장. save는 INSERT일까, UPDATE일까? ^jpa-05

#### 먼저 답부터

**`save`는 새것처럼 보이면 `persist`, 아니면 `merge`를 부르는 짧은 메서드예요.**

![[jpa-05-1_save는_갈림길이에요.svg]]

- 새것인지는 DB를 보지 않고 **버전이나 키가 비어 있는지**로 추측해요.
- 키를 직접 정하는 엔티티는 새 객체여도 `merge`로 가요.
- `merge`로 가면 **돌려받은 객체**를 써야 해요.

#### 어떤 일이 있었나요

> 새 대여소를 `stations.save(...)`로 저장했는데 `SELECT`가 먼저 나가요. 또 다른 날에는 새 대여소를 등록했더니 **기존 대여소의 이름이 바뀌어** 버렸어요. `save`는 대체 무엇을 하는 걸까요?

이 장을 마치면 엔티티 클래스를 보고 `save`가 어느 길로 갈지, 어떤 SQL이 나갈지 미리 말할 수 있어요.

먼저 알면 좋은 것: `merge`가 값을 복사한 다른 객체를 돌려준다는 것([[#^jpa-00|00장]])

#### 눈으로 따라가기: 비어 있는 칸을 보고 새것이라고 추측해요

![[jpa-05-2_새것인지_보는_순서.svg]]

어느 규칙에도 "DB에 이 키가 있는지 확인한다"는 없어요.

**코드: `SimpleJpaRepository.save`의 핵심 (Spring Data JPA 4.1.3)**

```java
if (entityInformation.isNew(entity)) {
    entityManager.persist(entity);
    return entity;                          // 넘긴 객체를 그대로 돌려줘요
} else {
    return entityManager.merge(entity);     // 관리되는 다른 객체를 돌려줘요
}
```

##### 실행 직전: 새 객체 다섯 개 가운데 SELECT가 먼저 나가는 것은?

키와 버전을 다르게 선언한 엔티티 다섯 종류를 `save`했어요. 다섯 개 모두 **DB에 없는 새 객체**예요.

##### 실행 직후: 새 객체인데도 두 개는 merge로 가요

| 엔티티 | 비어 있는 칸 | 간 길 | `SELECT` | `INSERT` |
|---|---|---|---|---|
| 키를 DB가 만듦 | 키가 `null` | `persist` | 0번 | 1번 |
| 키를 직접 정함, 버전 없음 | **없음** | `merge` | **1번** | 1번 |
| 키를 직접 정함, 버전이 `Integer` | 버전이 `null` | `persist` | 0번 | 1번 |
| `Persistable`을 구현함 | `isNew()`가 `true` | `persist` | 0번 | 1번 |
| 키를 직접 정함, 버전이 `int` | **없음** (버전이 0) | `merge` | **1번** | 1번 |

버전이 `int`처럼 기본형이면 `null`일 수 없어서 판단에 쓰지 않고, 키를 보는 규칙으로 넘어가요. 우리 `Station`은 키를 직접 정하고 버전이 없는 엔티티라서 `merge`로 가요.

**정확히 말하면** 한 건이라면 `SELECT` 한 번이 큰 차이가 아니에요. 하지만 새 행 10만 개를 넣으면 쓸모없는 `SELECT`가 10만 번 더 나가요([[#^jpa-28|28장]]). 키가 기본형(`long` 등)이면 `null` 대신 0일 때 새것으로 봐요.

> [!note]- 더 깊이: 다섯 종류의 엔티티를 선언한 코드
> 버전이 `int`인 엔티티는 두 번째 엔티티에 `@Version int version`만 더한 모양이에요.
>
> ```java src=Ch05NewDetectionTest#entities
> // 키를 DB가 만들어요
> @Entity(name = "GeneratedMemo") static class GeneratedMemo {
>     @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
>     String text;
> }
> 
> // 키를 우리가 정하고, 버전이 없어요
> @Entity(name = "AssignedMemo") static class AssignedMemo {
>     @Id String id;
>     String text;
> }
> 
> // 키를 우리가 정하고, null이 될 수 있는 버전이 있어요
> @Entity(name = "VersionedMemo") static class VersionedMemo {
>     @Id String id;
>     @Version Integer version;
>     String text;
> }
> 
> // 스스로 알려 줘요
> @Entity(name = "PersistableMemo") static class PersistableMemo implements Persistable<String> {
>     @Id String id;
>     String text;
>     @Transient boolean isNew = true;
> 
>     @Override public String getId() { return id; }
>     @Override public boolean isNew() { return isNew; }
>     // 저장했거나 읽어 왔으면 새것이 아니에요
>     @PostPersist @PostLoad void markNotNew() {
>         this.isNew = false;
>     }
> }
> ```

> [!quote]- 실행 기록 원본: 다섯 엔티티가 간 길과, 새 `Station`을 저장한 SQL
> ```text out=05-paths
> 생성 키, id=null: SELECT 0번, INSERT 1번, 넘긴 객체를 그대로 돌려줬나 true → persist
> 직접 정한 키, 버전 없음: SELECT 1번, INSERT 1번, 넘긴 객체를 그대로 돌려줬나 false → merge
> 직접 정한 키, version=null: SELECT 0번, INSERT 1번, 넘긴 객체를 그대로 돌려줬나 true → persist
> Persistable, isNew=true: SELECT 0번, INSERT 1번, 넘긴 객체를 그대로 돌려줬나 true → persist
> 직접 정한 키, int 버전: SELECT 1번, INSERT 1번, 넘긴 객체를 그대로 돌려줬나 false → merge
> ```
>
> **새 대여소를 `save`와 `persist`로 저장하기**
>
> ```java src=Ch05SaveTest#new
> tx.executeWithoutResult(status -> {
>     Station input = new Station(new StationId("A", "S8"), "시장");
>     Station saved = stations.save(input);
> });
> tx.executeWithoutResult(status -> {
>     Station input = new Station(new StationId("A", "S9"), "운동장");
>     em.persist(input);
> });
> ```
>
> **결과**
>
> ```text out=05-new
> save:    넘긴 객체와 돌려받은 객체가 같은가 false, 관리 중인 쪽은 돌려받은 객체
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S8 | A  → 읽은 행 0
>  2  insert into station (name_ko,station_id,tenant_id) values (?,?,?)
>       바인딩 시장 | S8 | A  → 바뀐 행 1
>  3  [commit]
> 
> persist: 관리 중인 쪽은 넘긴 객체
>  1  insert into station (name_ko,station_id,tenant_id) values (?,?,?)
>       바인딩 운동장 | S9 | A  → 바뀐 행 1
>  2  [commit]
> ```

#### persist는 새것만 받고, merge는 있는 것도 덮어써요

| | `persist` | `merge` |
|---|---|---|
| 대상 | 새 객체 | 준영속 객체(또는 새 객체) |
| 넘긴 객체는 | 관리 상태가 돼요 | 그대로 관리 밖에 있어요 |
| 돌려주는 것 | 없음(`void`) | 값이 복사된 **관리되는 객체** |
| 먼저 `SELECT`하나 | 아니요 | 컨텍스트에 없으면 해요 |
| 같은 키의 행이 이미 있으면 | 기본키 중복으로 **실패** | 그 행을 **`UPDATE`** |

마지막 줄이 이 장에서 가장 위험한 실수로 이어져요.

![[jpa-05-3_새로_만들려다_덮어썼어요.svg]]

`save`는 이미 있는 가람역을 "실수로 만든 대여소"로 조용히 바꿔 놓았어요. 예외도 경고도 없어요. **"새로 만든다"라는 뜻이 분명한 코드라면 `persist`가 더 안전해요.**

**코드: 이미 있는지 묻지 않고 저장해요**

```java src=Ch05SaveTest#duplicate
tx.executeWithoutResult(status ->
        stations.save(new Station(new StationId("A", "S1"),
                "실수로 만든 대여소")));

assertThatThrownBy(() -> tx.executeWithoutResult(status ->
        em.persist(new Station(new StationId("A", "S2"), "실수로 만든 대여소"))))
        .satisfies(e -> log.line("persist는 %s", e.getClass().getSimpleName()));
```

> [!quote]- 실행 기록 원본: 덮어쓴 `save`와 거절당한 `persist`
> ```text out=05-duplicate
> save 뒤 A/S1의 이름    = 실수로 만든 대여소
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 실수로 만든 대여소 | S1 | A  → 바뀐 행 1
>  3  [commit]
> 
> persist는 DataIntegrityViolationException
> persist 뒤 A/S2의 이름 = 도서관
>  1  insert into station (name_ko,station_id,tenant_id) values (?,?,?)
>       바인딩 실수로 만든 대여소 | S2 | A
>       실패: SQLIntegrityConstraintViolationException: Duplicate entry 'A-S2' for key 'station.PRIMARY'
>  2  [rollback]
> ```

#### save에 넘긴 객체를 계속 고치면 사라져요

![[jpa-05-4_돌려받은_객체를_버리면.svg]]

**코드: 돌려받은 객체를 버리고 넘긴 객체를 고쳐요**

```java src=Ch05SaveTest#returned
tx.executeWithoutResult(status -> {
    Station input = new Station(new StationId("A", "S8"), "시장");
    stations.save(input);             // 돌려받은 객체를 버렸어요
    input.rename("중앙 시장");         // 관리되지 않는 객체를 고쳤어요
});
```

**코드: 돌려받은 객체를 쓰면 저장돼요**

```java
Station saved = stations.save(input);
saved.rename("중앙 시장");
```

> [!quote]- 실행 기록 원본: 넘긴 객체를 고친 뒤 표에 남은 이름
> ```text out=05-returned
> DB의 이름 = 시장
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S8 | A  → 읽은 행 0
>  2  insert into station (name_ko,station_id,tenant_id) values (?,?,?)
>       바인딩 시장 | S8 | A  → 바뀐 행 1
>  3  [commit]
> ```

#### 버전을 빠뜨리면 이미 있는 행을 새것으로 봐요

| 저장한 것 | 추측 | 결과 |
|---|---|---|
| 이미 있는 행인데 화면이 버전을 안 보냄 (`null`) | 새것 | `INSERT`가 기본키 중복으로 실패. 데이터는 그대로예요 |
| 누군가 지운 행인데 버전이 0 | 전에 있던 것 | 행이 없어서 `OptimisticLockException` |

두 경우 모두 예외가 막아 줬어요. 특히 두 번째는, 버전이 없었다면 지운 행이 되살아나는 사고예요. 버전은 동시 수정뿐 아니라 이런 사고도 막아 줘요([[#^jpa-26|26장]]).

**코드: 버전을 빠뜨린 화면의 값을 저장해요**

```java src=Ch05NewDetectionTest#null-version
v.run(em -> {
    VersionedMemo m = new VersionedMemo();
    m.id = "m1";
    m.text = "처음";
    em.persist(m);
});

// 화면에서 받은 값으로 만들었는데 version을 빠뜨렸어요
VersionedMemo fromForm = new VersionedMemo();
fromForm.id = "m1"; fromForm.text = "수정";
assertThatThrownBy(() -> v.run(em ->
        new JpaRepositoryFactory(em).getRepository(VersionedRepo.class)
                .save(fromForm)))
        .satisfies(e -> log.line("version=null인 채 save: %s",
                e.getClass().getSimpleName()));
```

> [!quote]- 실행 기록 원본: 버전이 비었을 때와, 이미 지워진 행일 때
> ```text out=05-null-version
> version=null인 채 save: RollbackException
>  1  insert into VersionedMemo (text,version,id) values (?,?,?)
>       바인딩 수정 | 0 | m1
>       실패: SQLIntegrityConstraintViolationException: Duplicate entry 'm1' for key 'VersionedMemo.PRIMARY'
>  2  [rollback]
> 
> DB의 내용 = 처음
> 
> 이미 지워진 행을 version=0으로 save: OptimisticLockException
>  1  select vm1_0.id,vm1_0.text,vm1_0.version from VersionedMemo vm1_0 where vm1_0.id=?
>       바인딩 m1  → 읽은 행 0
>  2  select vm1_0.id,vm1_0.text,vm1_0.version from VersionedMemo vm1_0 where vm1_0.id=?
>       바인딩 m1  → 읽은 행 0
>  3  [rollback]
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 새로 등록할 때 `save`를 써요 (키를 직접 정하는 엔티티) | 같은 키가 있으면 그 행을 덮어써요 | `em.persist`로 저장해 중복을 거절해요 |
| `save`에 넘긴 객체를 계속 고쳐요 | `merge`로 갔다면 관리되지 않아요 | 돌려받은 객체를 고쳐요 |
| 수정 화면이 버전을 안 보내요 | 이미 있는 행을 새것으로 보고 `INSERT`해요 | 화면에 버전을 넣고 함께 받아요 |

#### 더 나은 선택

키를 직접 정하는 엔티티라면 이 가운데에서 골라요.

| 방법 | 좋은 점 | 나쁜 점 | 어울리는 때 |
|---|---|---|---|
| `em.persist`를 직접 부르기 | 뜻이 분명하고 중복을 막아요 | 저장소 인터페이스에 메서드를 추가해야 해요 | 등록과 수정이 다른 업무일 때 |
| `Persistable` 구현 | `save` 하나로 새것을 정확히 알려요 | 엔티티에 Spring Data 코드가 들어와요. `@PostPersist`, `@PostLoad`를 빠뜨리면 틀려요 | 저장소를 통일해서 쓰고 싶을 때 |
| `Integer`, `Long` 버전 추가 | 동시 수정 검사까지 얻어요 | 표에 열이 하나 늘어요 | 어차피 동시 수정이 걱정될 때 |
| 그냥 `save` | 코드가 가장 짧아요 | `SELECT`가 한 번 더 나가고, 덮어쓰기 위험이 있어요 | 건수가 적고 덮어써도 되는 기준 정보 |

돌멩이 서비스의 대여소 등록은 "이미 있으면 거절"이 규칙이라서 `em.persist`를 골라요. 기존 데이터를 갈아 끼우는 배치라면 `save`의 덮어쓰기가 오히려 원하는 동작이에요.

#### 스스로 확인하기

**직접 바꿔 볼 과제**: `Persistable`을 구현한 `PersistableMemo`에서 `@PostLoad`를 지우면, 이미 있는 메모를 읽어서 `save`할 때 어떤 일이 생길까요? [[#^ex-05|연습문제 05]] · [[#^sol-05|해설 05]]

**면접 질문**: "Spring Data JPA의 `save`가 `INSERT`인지 `UPDATE`인지 어떻게 결정되나요?"
- 꼬리 질문: 키를 직접 할당하는 엔티티를 `save`하면 왜 `SELECT`가 먼저 나가나요?
- 꼬리 질문: `save`가 돌려준 객체를 꼭 써야 하는 이유는요?
- 답과 채점 기준: [[#^iv-05|면접 질문 05]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. `save`는 새것처럼 보이면 `persist`, 아니면 `merge`를 불러요.
2. 새것인지는 DB가 아니라 버전과 키가 비어 있는지로 판단해요.
3. `merge`로 가면 넘긴 객체는 관리되지 않으니 돌려받은 객체를 써요.

**다음 장으로 넘어갈 기준**: 엔티티의 키와 버전 선언만 보고 `save`가 어느 길로 갈지 맞힐 수 있으면 돼요.

#### 출처

- 새 객체 판정 순서: [Spring Data JPA 4.1 Persisting Entities](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/entity-persistence.html)의 Entity State-detection Strategies
- `save`와 `isNew`의 구현: 배포된 소스 `SimpleJpaRepository`, `JpaMetamodelEntityInformation`(spring-data-jpa 4.1.3)에서 확인
- `persist`와 `merge`의 뜻: [Jakarta Persistence 3.2 명세 3.3.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#persisting-an-entity-instance), [3.3.7.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1983). `merge`가 `SELECT`로 기존 행을 찾는 방식은 Hibernate에서 관찰한 결과예요
- 직접 실행: `Ch05SaveTest` 3개, `Ch05NewDetectionTest` 2개 테스트. 엔티티를 바꿔 보는 실험은 `variants` 모듈에 있어요. 필요한 엔티티만 등록한 작은 `EntityManagerFactory`를 띄우고 `JpaRepositoryFactory`로 저장소를 만들어서, 이름이 비슷한 엔티티가 서로 섞이지 않아요

---

### 06장. 값은 바뀌었는데 UPDATE는 왜 뒤늦게 나갈까? ^jpa-06

#### 먼저 답부터

**Hibernate는 바뀐 내용을 모아 두었다가, 커밋하기 전이나 그 결과가 필요한 조회 직전에 한꺼번에 내보내요.**

![[jpa-06-1_UPDATE가_나가는_줄.svg]]

- 모아 두는 것을 **쓰기 지연**, 내보내는 것을 **flush**라고 해요.
- 몇 번 바꿨는지가 아니라 **처음 값과 지금 값이 다른지**를 비교해요.
- `JdbcTemplate`으로 읽으면 아직 안 나간 변경이 **보이지 않아요.**

#### 어떤 일이 있었나요

> `rename`을 부른 줄에는 SQL이 없고, 한참 아래의 엉뚱한 조회 바로 앞에서 `UPDATE`가 나가요. 디버거로 따라가다 보면 귀신이 곡할 노릇이에요.

이 장을 마치면 flush가 일어나는 세 가지 때를 짚고, 어떤 조회가 flush를 일으키지 **않는지**도 말할 수 있어요.

먼저 알면 좋은 것: 관리 상태([[#^jpa-04|04장]])

#### 눈으로 따라가기: 처음 값을 사진처럼 찍어 두고 비교해요

##### 실행 직전: UPDATE는 몇 번 나갈까요?

읽기만 했을 때, 같은 이름을 다시 넣었을 때, 바꿨다가 원래대로 되돌렸을 때, 세 번 연달아 바꿨을 때의 `UPDATE` 횟수를 적어 보세요.

##### 실행 직후: 달라졌을 때만, 마지막 값만 나가요

![[jpa-06-2_처음_값과_비교해요.svg]]

Hibernate는 엔티티를 읽을 때 값의 사본을 하나 더 만들어 둬요. 이것을 **스냅샷**(snapshot)이라고 해요. `rename`이 불렸는지를 지켜보는 것이 아니라 flush할 때 **결과 값**을 스냅샷과 비교해요. 내보낸 다음에는 스냅샷도 새 값으로 바뀌어요.

**코드: 네 가지로 바꿔 봐요**

```java src=Ch06FlushTest#nochange
tx.executeWithoutResult(s -> em.find(Station.class, A_S1));

tx.executeWithoutResult(s -> em.find(Station.class, A_S1).rename("가람역"));

tx.executeWithoutResult(s -> {
    Station station = em.find(Station.class, A_S1);
    station.rename("임시"); station.rename("가람역");
});

tx.executeWithoutResult(s -> {
    Station station = em.find(Station.class, A_S1);
    station.rename("1차"); station.rename("2차"); station.rename("3차");
});
```

**정확히 말하면** 비교는 flush할 때마다 **관리 중인 모든 엔티티**를 대상으로 해요. 조회만 하는데 엔티티 수천 개를 관리하면 비교 비용과 사본의 메모리가 그대로 들어요.

> [!quote]- 실행 기록 원본: 네 경우의 UPDATE 횟수
> ```text out=06-nochange
> 읽기만 함:             UPDATE 0번
> 같은 값을 다시 넣음:   UPDATE 0번
> 바꿨다가 되돌림:       UPDATE 0번
> 세 번 바꿈:            UPDATE 1번, 저장된 이름 = 3차
> ```

#### flush가 일어나는 때는 셋이고, 어느 것도 커밋이 아니에요

![[jpa-06-4_flush가_일어나는_세_때.svg]]

이름을 바꾸기만 하고 `flush`는 부르지 않은 채 여섯 가지로 조회해 봤어요.

| 조회 | flush했나 | 이유 |
|---|---|---|
| 같은 표를 읽는 JPQL | 예 | 바뀐 이름이 결과에 영향을 줄 수 있어요 |
| 다른 표만 읽는 JPQL | 아니요 | `bike`의 개수는 대여소 이름과 관계없어요 |
| `find` | 아니요 | 키로 찾는 조회는 flush를 일으키지 않아요 |
| 네이티브 SQL | 예 | 직접 쓴 SQL이 어떤 표를 읽는지 확신할 수 없어서 전부 내보내요 |
| `JdbcTemplate` | **아니요** | 영속성 컨텍스트를 거치지 않아요. **옛 이름이 읽혔어요** |
| FlushMode COMMIT + JPQL | **아니요** | 커밋 때만 내보내라고 했어요. **옛 이름이 읽혔어요** |

**코드: 이름을 바꾸고 조회한 뒤 `UPDATE`가 먼저 나갔는지 봐요**

```java src=Ch06FlushTest#measure
private void measure(Observation log, String name,
        java.util.function.Supplier<Object> query) {
    tx.executeWithoutResult(status -> {
        // 바꾸기만 하고 flush는 부르지 않아요
        em.find(Station.class, A_S1).rename("새 이름");
        Object result = query.get();
        status.setRollbackOnly();   // 다음 실험을 위해 되돌려요
    });
}
```

**정확히 말하면** 표준의 약속과 Hibernate의 방법은 달라요.

| 내용 | 근거 |
|---|---|
| `AUTO`(기본)에서는 바꾼 내용이 쿼리 결과에 보여야 한다 | JPA 표준. flush로 하든 다른 방법으로 하든 상관없어요 |
| 관련 없는 표만 읽는 JPQL 앞에서는 flush를 생략한다 | Hibernate의 최적화 |
| `COMMIT` 모드에서 쿼리가 무엇을 보게 될지 | 표준이 정하지 않았어요. 기대지 마세요 |
| 스냅샷과 비교해서 찾는다 | Hibernate의 기본 방법 |

> [!quote]- 실행 기록 원본: 여섯 가지 조회
> ```java src=Ch06FlushTest#autoflush
> measure(log, "같은 표를 읽는 JPQL", () ->
>         em.createQuery("select s.nameKo from Station s where s.id = :id")
>                 .setParameter("id", A_S1).getSingleResult());
> measure(log, "다른 표만 읽는 JPQL", () ->
>         em.createQuery("select count(b) from Bike b").getSingleResult());
> measure(log, "find로 다른 대여소 읽기", () ->
>         em.find(Station.class, new StationId("A", "S2")).getNameKo());
> measure(log, "네이티브 SQL (다른 표)", () ->
>         em.createNativeQuery("select count(*) from bike").getSingleResult());
> measure(log, "JdbcTemplate (같은 표)", () -> jdbc.queryForObject(
>         "select name_ko from station where tenant_id = 'A' "
>                 + "and station_id = 'S1'", String.class));
> measure(log, "FlushMode COMMIT + 같은 표 JPQL", () ->
>         em.createQuery("select s.nameKo from Station s where s.id = :id")
>                 .setParameter("id", A_S1)
>                 .setFlushMode(FlushModeType.COMMIT).getSingleResult());
> ```
>
> **결과**
>
> ```text out=06-autoflush
> 같은 표를 읽는 JPQL: 조회 전에 UPDATE가 나갔나 예, 조회 결과 = 새 이름
> 다른 표만 읽는 JPQL: 조회 전에 UPDATE가 나갔나 아니요, 조회 결과 = 3
> find로 다른 대여소 읽기: 조회 전에 UPDATE가 나갔나 아니요, 조회 결과 = 도서관
> 네이티브 SQL (다른 표): 조회 전에 UPDATE가 나갔나 예, 조회 결과 = 3
> JdbcTemplate (같은 표): 조회 전에 UPDATE가 나갔나 아니요, 조회 결과 = 가람역
> FlushMode COMMIT + 같은 표 JPQL: 조회 전에 UPDATE가 나갔나 아니요, 조회 결과 = 가람역
> ```

#### JDBC로 읽기 전에는 직접 내보내요

![[jpa-06-3_JDBC는_돌아서_가요.svg]]

같은 트랜잭션, 같은 연결인데도 방금 바꾼 이름이 안 보여요. DB에 아직 보내지 않았으니까요. MyBatis처럼 JPA 밖에서 SQL을 실행하는 도구를 섞어 쓸 때도 똑같아요.

**코드: 먼저 내보내고 JDBC로 읽어요**

```java src=Ch06FlushTest#flush-before-jdbc
em.find(Station.class, A_S1).rename("새 이름");
em.flush();   // JDBC는 영속성 컨텍스트를 몰라서 우리가 맞춰 줘야 해요
String name = jdbc.queryForObject(
        "select name_ko from station where tenant_id = 'A' "
                + "and station_id = 'S1'", String.class);
```

#### SQL은 코드에 쓴 순서대로 나가지 않아요

![[jpa-06-5_코드_순서와_SQL_순서.svg]]

보관함 코드 `A-1`은 하나만 있을 수 있어요(유일 제약). Hibernate는 flush할 때 **INSERT, UPDATE, DELETE의 정해진 순서**로 보내요. 외래키를 안전하게 지키려는 순서예요.

**코드: 중간에 flush하면 지우기가 먼저 나가요**

```java src=Ch06WriteTest#order-fixed
v.run(em -> {
    em.remove(em.find(Locker.class, 1L));
    em.flush();                               // DELETE를 먼저 내보내요
    em.persist(new Locker(2L, "A-1"));
});
```

지우고 새로 넣는 대신 기존 행의 값을 바꾸는 편이 더 자연스러운지도 먼저 따져 보세요.

**정확히 말하면** 고아 객체 삭제([[#^jpa-14|14장]]) 같은 일부 `DELETE`는 앞서 나가요.

> [!quote]- 실행 기록 원본: 중복 오류가 난 순서와, 중간에 flush한 순서
> ```java src=Ch06WriteTest#order
> assertThatThrownBy(() -> v.run(em -> {
>     em.remove(em.find(Locker.class, 1L));     // 1번 보관함을 지우고
>     em.persist(new Locker(2L, "A-1"));   // 같은 코드로 새 보관함을 만들어요
> })).satisfies(e -> log.line("그냥 커밋: %s", e.getClass().getSimpleName()));
> ```
>
> **결과**
>
> ```text out=06-order-failed
>  1  select l1_0.id,l1_0.code from Locker l1_0 where l1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  insert into Locker (code,id) values (?,?)
>       바인딩 A-1 | 2
>       실패: SQLIntegrityConstraintViolationException: Duplicate entry 'A-1' for key 'Locker.UKmrvrlw8dthswbwyvgtvgnk3os'
>  3  [rollback]
> ```
>
> **중간에 flush한 결과**
>
> ```text out=06-order
> 그냥 커밋: RollbackException
> 중간에 flush: 성공
>  1  select l1_0.id,l1_0.code from Locker l1_0 where l1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  delete from Locker where id=?
>       바인딩 1  → 바뀐 행 1
>  3  insert into Locker (code,id) values (?,?)
>       바인딩 A-1 | 2  → 바뀐 행 1
>  4  [commit]
> ```

#### DB가 번호를 매기는 키는 INSERT를 미루지 못해요

| 키 | `persist` 직후 나간 `INSERT` | 이유 |
|---|---|---|
| 직접 정한 키 | 0번 | 이미 키를 알아서 나중에 보내도 돼요 |
| DB가 매기는 키 (IDENTITY) | **2번** | 행을 넣어야 번호를 알 수 있어요. 미뤄 둔 앞의 메모까지 함께 나갔어요 |

앞의 `INSERT`까지 나간 것은 넣은 순서를 지키려는 Hibernate의 동작이고, 표준의 약속은 아니에요. 키를 만드는 방법은 [[#^jpa-09|09장]]에서 이어서 봐요.

**코드: 직접 정한 키와 IDENTITY 키를 차례로 저장해요**

```java src=Ch06WriteTest#identity
v.run(em -> {
    AssignedMemo assigned = new AssignedMemo();
    assigned.id = 1L;
    em.persist(assigned);

    IdentityMemo identity = new IdentityMemo();
    em.persist(identity);
});
```

> [!note]- 더 깊이: 제목만 바꿨는데 UPDATE에 본문까지 들어가요
> Hibernate는 기본으로 모든 열을 적어요. SQL 문장이 늘 같아야 미리 만들어 둔 문장을 다시 쓸 수 있거든요. 바뀐 열만 적으려면 엔티티에 `@DynamicUpdate`를 붙여요. 열이 아주 많거나, 서로 다른 열을 동시에 고치는 일이 잦을 때 고려해요.
>
> 다만 두 사람이 서로 다른 열을 고쳐서 **조합이 맞지 않는 행**이 만들어질 수 있으니, 동시 수정 방지는 버전 검사로 따로 해야 해요([[#^jpa-26|26장]]).
>
> ```text out=06-columns
> update Notice set body=?,title=? where id=?
>       바인딩 새벽 2시 | 점검 안내 | 1  → 바뀐 행 1
> update DynamicNotice set title=? where id=?
>       바인딩 점검 안내 | 1  → 바뀐 행 1
> ```

> [!quote]- 실행 기록 원본: 키를 만드는 방법과 INSERT 시점
> ```text out=06-identity
> 직접 정한 키: persist 직후 INSERT 0번
> IDENTITY:    persist 직후 INSERT 2번, 받은 id = 1
> 
> IDENTITY를 persist한 뒤의 SQL
>  1  insert into AssignedMemo6 (id) values (?)
>       바인딩 1  → 바뀐 행 1
>  2  insert into IdentityMemo values ( )
>       → 바뀐 행 1
>  3  [commit]
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| JPA로 바꾸고 `JdbcTemplate`으로 읽어요 | 아직 안 나간 변경은 DB에 없어요 | 읽기 전에 `em.flush()`를 불러요 |
| 지운 다음 같은 유일 값으로 새로 만들어요 | `INSERT`가 `DELETE`보다 먼저 나가요 | 중간에 flush하거나 기존 행을 바꿔요 |
| 조회만 하는데 엔티티 수천 개를 관리해요 | flush할 때마다 전부 비교해요 | DTO로 받거나 읽기 전용 트랜잭션을 써요([[#^jpa-18\|18장]], [[#^jpa-24\|24장]]) |

#### 더 나은 선택

| 선택 | 얻는 것 | 잃는 것 |
|---|---|---|
| 기본값(AUTO, 스냅샷 비교) | 신경 쓸 것이 가장 적어요 | 엔티티가 많으면 비교 비용과 사본 메모리가 들어요 |
| `flush`를 직접 부르기 | SQL 시점과 오류 위치가 분명해져요 | 묶어 보낼 기회가 줄어요. 여기저기 넣으면 읽기 어려워요 |
| FlushMode COMMIT | 조회 앞의 flush가 없어져요 | 방금 바꾼 값이 조회에 안 보일 수 있어요 |
| 바이트코드 향상 | 바뀐 필드를 엔티티가 스스로 기억해서 전체 비교를 줄여요 | 빌드에 플러그인이 필요하고, 컴파일된 클래스가 원본과 달라져요 |

기본값으로 시작하고, flush가 느리다는 측정 결과가 나왔을 때 나머지를 검토하세요.

> [!note]- 더 깊이: 바이트코드 향상을 직접 켜 봤어요
> **바이트코드 향상**(bytecode enhancement)은 컴파일된 엔티티 클래스에 Hibernate가 코드를 더 넣는 기능이에요. 향상된 엔티티는 `retitle`을 부르는 순간 `title`이 바뀌었다고 적어 둬서, 스냅샷과 하나하나 비교하지 않아도 돼요. 효과는 관리하는 엔티티 수와 필드 수에 달려 있어요. `enhanced` 모듈에서 켰어요.
>
> ```java src=EnhancementTest#tracking
> v.run(em -> {
>     Manual manual = em.find(Manual.class, 1L);
>     // 향상이 끼워 넣은 인터페이스
>     SelfDirtinessTracker tracker = (SelfDirtinessTracker) manual;
>     manual.retitle("브레이크 점검");
> });
> ```
>
> **결과**
>
> ```text out=06-enhanced
> 처음:           바뀐 필드 []
> retitle 뒤:     바뀐 필드 [title]
> ```

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 대여소 이름을 바꾼 뒤 `select count(r) from Rental r`을 실행하면 `UPDATE`가 먼저 나갈까요? `select count(r) from Rental r where r.station.nameKo = '가람역'`이라면요? [[#^ex-06|연습문제 06]] · [[#^sol-06|해설 06]]

**면접 질문**: "변경 감지는 어떻게 동작하고, `UPDATE`는 언제 실행되나요?"
- 꼬리 질문: flush와 커밋은 어떻게 다른가요?
- 꼬리 질문: 같은 트랜잭션에서 JPA로 바꾼 값을 JDBC로 읽었는데 옛 값이 나왔어요. 왜일까요?
- 답과 채점 기준: [[#^iv-06|면접 질문 06]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. `UPDATE`는 값을 바꾼 줄이 아니라 flush가 일어난 줄에서 나가요.
2. flush는 직접 부를 때, 커밋 직전, 영향받는 쿼리 직전에 일어나요.
3. `JdbcTemplate`은 flush를 일으키지 않고, SQL 순서는 코드 순서와 다를 수 있어요.

**다음 장으로 넘어갈 기준**: 여섯 가지 조회 표에서 "flush했나" 칸을 가리고 맞힐 수 있으면 돼요.

#### 출처

- flush 시점과 `FlushModeType`의 뜻: [Jakarta Persistence 3.2 명세 3.3.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1955), [3.11.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a4374)
- Hibernate의 AUTO flush와 네이티브 쿼리, flush 순서: [User Guide 7.1절](https://docs.hibernate.org/orm/7.4/userguide/html_single/#flushing-auto), [7.5절](https://docs.hibernate.org/orm/7.4/userguide/html_single/#flushing-order). 네이티브 쿼리의 전체 flush는 소스 `NativeQueryImpl.prepareForExecution`(7.4.15)으로 교차 확인
- IDENTITY가 앞선 INSERT까지 내보내는 동작: 소스 `ActionQueue.addInsertAction`(7.4.15)과 실행 기록으로 확인
- 바이트코드 향상: [User Guide 6.2절](https://docs.hibernate.org/orm/7.4/userguide/html_single/#BytecodeEnhancement)
- 직접 실행: `Ch06FlushTest` 3개, `Ch06WriteTest` 4개, `EnhancementTest.dirtyTracking`

---

### 07장. clear를 했더니 무엇이 사라졌을까? ^jpa-07

#### 먼저 답부터

**`clear`는 영속성 컨텍스트를 통째로 비워서, 아직 SQL로 나가지 않은 변경도 함께 잊어버려요.**

![[jpa-07-1_비우기와_내보내기의_순서.svg]]

- 비울 때는 언제나 **`flush` 다음에 `clear`예요**.
- `merge`는 화면에서 온 **오래된 값과 빈 값까지** 전부 덮어써요.
- 롤백은 DB만 되돌려요. 자바 객체에는 취소된 값이 남아요.

#### 어떤 일이 있었나요

> 메모리를 아끼려고 `em.clear()`를 넣었더니 저장이 안 돼요. 다른 화면에서는 제목만 고쳤는데 **동료가 바꾼 전화번호가 예전 값으로** 돌아갔어요. 둘 다 예외는 없었어요.

이 장을 마치면 `detach`, `clear`, `refresh`, `remove`, `close`가 각각 무엇을 버리고 남기는지 구분할 수 있어요.

먼저 알면 좋은 것: flush가 일어나는 때([[#^jpa-06|06장]])

#### 눈으로 따라가기: 순서만 바꿨는데 하나는 저장되지 않아요

##### 실행 직전: 두 트랜잭션이 끝난 뒤 이름은 무엇일까요?

두 트랜잭션 모두 `rename`, `clear`, `flush`, 커밋을 해요. 순서만 달라요.

**코드: 먼저 비우기와 먼저 내보내기**

```java src=Ch07ClearTest#order
tx.executeWithoutResult(status -> {
    em.find(Station.class, A_S1).rename("먼저 clear");
    em.clear();                       // 아직 SQL로 나가지 않은 변경을 잊어버려요
    em.flush();                       // 작업대가 비어서 보낼 것이 없어요
});

tx.executeWithoutResult(status -> {
    em.find(Station.class, A_S1).rename("먼저 flush");
    em.flush();                       // 먼저 내보내고
    em.clear();                       // 비워요
});
```

##### 실행 직후: 예외 없이 저장만 안 됐어요

| 단계 | `clear`를 먼저 부름 | `flush`를 먼저 부름 |
|---|---|---|
| `rename` 뒤 | 객체만 바뀜 | 객체만 바뀜 |
| 첫 번째 명령 뒤 | **변경을 잊음** | `UPDATE` 1번 |
| 두 번째 명령 뒤 | 보낼 것 없음 | 컨텍스트가 비워짐 |
| 새 트랜잭션에서 읽은 이름 | **가람역** | 먼저 flush |

커밋까지 정상으로 끝나서 알아채기 어려워요. 대량 저장에서는 "내보내고 비우기"를 반복해서 써요([[#^jpa-28|28장]]).

> [!quote]- 실행 기록 원본: 순서에 따른 UPDATE 횟수와 저장된 이름
> ```text out=07-order
> clear → flush: UPDATE 0번, 저장된 이름 = 가람역
> flush → clear: UPDATE 1번, 저장된 이름 = 먼저 flush
> ```

#### 정리 도구마다 버리는 범위가 달라요

![[jpa-07-2_무엇을_어디까지_버리나.svg]]

| 도구 | 범위 | 아직 내보내지 않은 변경 | 객체 자체 | DB |
|---|---|---|---|---|
| `detach(x)` | 엔티티 하나 | x의 변경을 잊어요 | 그대로, 준영속 | 변화 없음 |
| `clear()` | 컨텍스트 전체 | 전부 잊어요 | 그대로, 준영속 | 변화 없음 |
| `refresh(x)` | 엔티티 하나 | x의 변경을 DB 값으로 **덮어써요** | 관리 상태 유지 | `SELECT` 1번 |
| `remove(x)` | 엔티티 하나 | 삭제로 표시해요 | 그대로, 삭제 상태 | flush 때 `DELETE` |
| `close()` | `EntityManager` | 더 쓸 수 없어요 | 그대로, 준영속 | 변화 없음 |

어느 도구도 **자바 객체를 없애지는 않아요.** 변수에 담아 둔 객체는 그대로 남아서, 겉보기에는 멀쩡한 "관리되지 않는 객체"가 돼요.

**코드: 하나만 떼어 내기, 전부 비우기, 다시 채우기**

```java src=Ch07ClearTest#scope
tx.executeWithoutResult(status -> {
    Station s1 = em.find(Station.class, A_S1);
    Station s2 = em.find(Station.class, new StationId("A", "S2"));
    em.detach(s1);
    em.clear();

    Station s3 = em.find(Station.class, new StationId("A", "S3"));
    s3.rename("잘못 입력한 이름");
    em.refresh(s3);                   // DB에서 다시 읽어 와서 덮어써요
});
```

**정확히 말하면** `remove`는 커밋 전까지 표시일 뿐이에요. 삭제 표시한 엔티티를 다시 `persist`하면 표시가 거둬지고 `DELETE`가 나가지 않아요.

> [!note]- 더 깊이: 삭제 표시를 거두는 실험과, 닫은 뒤에 남는 것
> **지우기로 표시했다가 다시 `persist`하기**
>
> ```java src=Ch07ClearTest#remove
> tx.executeWithoutResult(status -> {
>     // 대여 기록이 없는 공원
>     Station park = em.find(Station.class, new StationId("A", "S4"));
>     em.remove(park);
>     em.persist(park);                 // 삭제 표시를 거둬요
> });
> 
> tx.executeWithoutResult(status ->
>         em.remove(em.find(Station.class, new StationId("A", "S4"))));
> ```
>
> **결과**. 표시를 거두지 않은 두 번째 트랜잭션에서는 `DELETE`가 1번 나갔어요.
>
> ```text out=07-remove
> remove 직후: contains=false, DELETE 0번
> 다시 persist: contains=true
> 커밋 뒤 DELETE 0번, 이름 = 공원
> remove 후 커밋: DELETE 1번
> ```
>
> **닫힌 `EntityManager`는 못 쓰지만, 읽어 둔 값은 남아 있어요**
>
> ```text out=07-close
> 닫은 뒤에도 읽어 둔 이름은 보여요: 가람역
> 닫은 뒤 find: IllegalStateException
> ```

> [!quote]- 실행 기록 원본: 도구를 쓴 뒤의 관리 상태
> ```text out=07-scope
> detach(s1) 뒤   s1 관리 false, s2 관리 true
> clear() 뒤      s1 관리 false, s2 관리 false
> refresh(s3) 뒤  이름 = 시청, 관리 true
> UPDATE 0번
> ```

#### 롤백은 DB만 되돌려요

![[jpa-07-3_롤백은_표만_되돌려요.svg]]

실패한 뒤에 다시 시도하려면 이 객체를 재활용하지 말고 **새 트랜잭션에서 다시 조회**해야 해요([[#^jpa-26|26장]]).

**코드: 내보낸 다음 롤백하고, 객체와 표를 비교해요**

```java src=Ch07ClearTest#rollback
Station[] kept = new Station[1];
tx.executeWithoutResult(status -> {
    kept[0] = em.find(Station.class, A_S1);
    kept[0].rename("취소될 이름");
    em.flush();
    status.setRollbackOnly();
});
```

**정확히 말하면** JPA 명세는 롤백된 객체가 롤백 시점의 값을 그대로 가진 준영속 객체가 된다고 정했어요. 버전이나 생성된 키가 맞지 않을 수 있어서 **다시 `merge`해서 쓰지 못할 수 있다고** 적어 두었어요.

> [!quote]- 실행 기록 원본: 롤백 뒤 객체와 DB의 이름
> ```text out=07-rollback
> 롤백 뒤 Java 객체의 이름 = 취소될 이름
> 롤백 뒤 DB의 이름        = 가람역
> ```

#### merge는 바꾸려던 값과 낡은 값을 구분하지 못해요

도서관 안내의 제목과 전화번호를 고치는 화면이 있어요. 민수가 화면을 열어 둔 사이에 지우가 전화번호를 바꿨어요.

![[jpa-07-4_낡은_값이_되돌아왔어요.svg]]

`merge`는 "무엇을 바꾸려 했는지"를 모르고 받은 값을 **전부** 옮겨요. 화면이 전화번호를 아예 보내지 않았다면 더 나빠요. `null`도 값이라서 그대로 덮여요.

![[jpa-07-5_저장하는_방법과_남은_전화번호.svg]]

**코드: 찾아서, 바꾸려는 것만 바꿔요**

```java src=Ch07StaleMergeTest#fixed
TitleForm form = new TitleForm(1L, "중앙도서관 안내");
// 바꾸려는 것만 바꿔요
v.run(em -> em.find(Guide.class, form.id()).changeTitle(form.title()));
```

**정확히 말하면** 찾아서 바꿔도 두 사람이 **같은 제목**을 고치면 나중에 저장한 쪽이 이겨요. 그걸 알아채려면 화면을 열 때의 버전을 함께 받아 비교해야 해요([[#^jpa-26|26장]]).

> [!quote]- 실행 기록 원본: 세 방법으로 저장한 뒤의 안내
> ```java src=Ch07StaleMergeTest#stale
> // 민수가 수정 화면을 열어요
> GuideForm opened = new GuideForm(1L, "도서관 안내", "02-100-0001");
> // 그 사이 지우가 전화번호를 바꿔요
> v.run(em -> em.find(Guide.class, 1L).phone = "02-999-9999");
> // 민수는 제목만 고쳐서 제출해요
> GuideForm submitted = new GuideForm(opened.id(), "중앙도서관 안내",
>         opened.phone());
> v.run(em -> em.merge(new Guide(submitted.id(), submitted.title(),
>         submitted.phone())));
> ```
>
> **결과**
>
> ```text out=07-stale
> 화면 값을 통째로 merge:   {title=중앙도서관 안내, phone=02-100-0001}
> 전화번호를 빠뜨리고 merge: {title=중앙도서관 안내, phone=null}
> 찾아서 제목만 변경:       {title=중앙도서관 안내, phone=02-999-9999}
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `flush` 없이 `clear`만 불러요 | 내보내지 않은 변경을 모두 잊어요 | `flush()` 다음에 `clear()`를 불러요 |
| 화면 입력으로 엔티티를 만들어 `merge`해요 | 낡은 값과 빈 값까지 덮어써요 | 찾아서 뜻이 있는 메서드로 바꿔요 |
| 엔티티 하나를 되돌리려고 `clear()`를 불러요 | 다른 변경까지 잊어요 | `refresh(x)`를 써요 |
| 롤백된 객체를 `merge`해서 다시 시도해요 | 버전과 생성된 키가 DB와 안 맞을 수 있어요 | 새 트랜잭션에서 다시 조회해요 |

#### 더 나은 선택

| 하려는 일 | 권하는 방법 |
|---|---|
| 화면에서 온 값으로 일부 수정 | `find` 뒤 뜻이 있는 메서드 호출. 입력도 바꾸려는 것만 담아요 |
| 잘못 바꾼 엔티티 하나 되돌리기 | `refresh(x)` |
| 대량 처리에서 메모리 비우기 | `flush()` 다음 `clear()` |
| 실패한 작업 다시 하기 | 새 트랜잭션에서 다시 조회 |
| 파일로 받은 전체 데이터로 행을 통째로 갈아 끼우기 | `merge`. **모든 값을 바꾸는 것이 의도**라면 알맞은 도구예요 |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 두 대여소의 이름을 바꾼 뒤 하나만 `detach`하고 커밋하면 `UPDATE`는 몇 번 나갈까요? 두 이름을 바꾸고 하나만 `flush` 없이 `refresh`하면요? [[#^ex-07|연습문제 07]] · [[#^sol-07|해설 07]]

**면접 질문**: "수정 API에서 `merge`와 변경 감지 중 무엇을 쓰시겠어요? 이유는요?"
- 꼬리 질문: `em.clear()`를 부르기 전에 확인해야 할 것은 무엇인가요?
- 꼬리 질문: 트랜잭션이 롤백된 뒤 그 엔티티를 다시 저장하려고 하면 어떤 문제가 있나요?
- 답과 채점 기준: [[#^iv-07|면접 질문 07]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. `clear`와 `detach`는 내보내지 않은 변경을 잊게 만들어요. `flush`를 먼저 불러요.
2. `merge`는 오래된 값과 `null`까지 전부 덮어써요.
3. 롤백은 DB만 되돌리고 자바 객체는 되돌리지 않아요.

**다음 장으로 넘어갈 기준**: "저장이 안 된다"는 코드를 받았을 때 관리 여부, flush 전 `clear`, 트랜잭션 유무를 차례로 확인할 수 있으면 2부를 마쳐도 돼요.

#### 출처

- `detach`, `refresh`, 삭제의 뜻: [Jakarta Persistence 3.2 명세 3.3.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1946), [3.3.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#refreshing-an-entity-instance), [3.3.6절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#evicting-an-entity-instance-from-the-persistence-context)
- 롤백된 객체를 다시 쓰기 어려운 이유: [같은 명세 3.4.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2049)
- 직접 실행: `Ch07ClearTest` 5개, `Ch07StaleMergeTest` 1개 테스트

---

---

## 3부. 정확한 엔티티와 키 설계 ^top-3



> [!abstract] 3부에서 할 수 있게 되는 일
> 2부까지는 이미 만들어진 `Station`을 썼어요. 이제 그 클래스를 **직접 설계해요**. 클래스에 무엇을 두고 무엇을 두지 않을지, 키를 누가 정할지, 두 값을 언제 "같다"고 할지, 돈과 시간을 어떤 타입으로 옮길지 정해요. 여기서 잘못 정한 것은 데이터가 쌓인 뒤에 고치기가 아주 어려워요.
>
> 먼저 알아야 할 것: [[#^jpa-05|05장]]의 `persist`와 `merge`, [[#^jpa-06|06장]]의 flush와 변경 감지

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-08\|08장]] | 좋은 엔티티는 테이블을 그대로 복사하면 될까? | 규칙을 어디에 둘지 정하고, 어느 시점에 걸리는지 말해요 |
| [[#^jpa-09\|09장]] | ID를 언제 알게 되며 왜 성능에 영향을 줄까? | 키 전략마다 나갈 SQL을 예측해요 |
| [[#^jpa-10\|10장]] | A 지역 S1과 B 지역 S1을 어떻게 구분할까? | 복합키와 `equals`를 안전하게 만들어요 |
| [[#^jpa-11\|11장]] | 돈과 시간, 코드값, 주소를 어떻게 옮길까? | 0과 모름, 순간과 날짜를 섞지 않아요 |

---

### 08장. 좋은 엔티티는 테이블을 그대로 복사하면 될까? ^jpa-08

#### 먼저 답부터

**엔티티는 표의 사본이 아니라, 규칙을 지키면서 상태를 바꾸는 객체예요.**

![[jpa-08-1_규칙이_걸리는_자리.svg]]

- 값을 바꾸는 길은 setter가 아니라 **뜻이 있는 메서드** 몇 개로 좁혀요.
- 규칙은 적은 곳마다 **걸리는 때가 달라요**. 중요한 규칙은 알맞은 두 곳에 둬요.
- 다른 프로그램의 SQL까지 막는 것은 **DB 제약뿐이에요**.

#### 어떤 일이 있었나요

> 표를 보고 열마다 필드를 만들고 getter와 setter를 자동으로 붙였어요. 잘 돌아가요. 그런데 어느 날 **이름이 빈 대여소**가 저장돼 있어요. "이름은 비우면 안 돼요"라는 규칙은 어디에 적어야 했을까요?

이 장을 마치면 같은 규칙을 메서드, Bean Validation, 매핑, DB 제약 중 어디에 둘지 정하고, 각각 **언제** 걸리는지 말할 수 있어요.

먼저 알면 좋은 것: flush가 일어나는 때([[#^jpa-06|06장]])

#### 눈으로 따라가기: 같은 규칙도 적은 곳에 따라 늦게 실패해요

##### 실행 직전: INSERT가 DB까지 가는 것은 어느 경우일까요?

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

##### 실행 직후: DB까지 간 것은 DB 제약 하나예요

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

#### 엔티티, 값 타입, DTO는 바뀌는 이유가 달라요

| | 엔티티 | 값 타입 | DTO |
|---|---|---|---|
| 예 | `Station`, `Rental` | `StationId`, 주소, 금액 | `StationResponse`, 이름 변경 요청 |
| 무엇으로 구분하나 | **식별자**. 이름이 바뀌어도 같은 대여소예요 | **값**. 값이 같으면 같은 것이에요 | 구분할 일이 없어요. 옮기고 버려요 |
| 수명 | 저장되고 조회되고 바뀌어요 | 주인 엔티티와 함께해요 | 요청 하나, 응답 하나 |
| 누가 지켜보나 | 영속성 컨텍스트 | 주인을 통해서 | 아무도 |
| 바꾸는 이유 | 업무가 바뀔 때 | 주인의 값이 바뀔 때 | 화면이나 API가 바뀔 때 |

**DTO(Data Transfer Object)는** 층과 층 사이로 값을 나르는 봉투예요. 엔티티를 그대로 응답으로 내보내면 화면 하나를 고치려고 엔티티를 바꾸게 되고, 엔티티를 고쳤더니 API가 바뀌기도 해요. 바뀌는 이유가 다르면 클래스를 나눠요. 실제 API에서는 [[#^jpa-29|29장]]에서 나눠 봐요.

#### 값을 바꾸는 길을 메서드로 좁혀요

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

#### 기본 생성자가 없으면 저장은 되고 조회에서 실패해요

JPA는 조회한 행으로 객체를 만들 때 **인자 없는 생성자**를 먼저 부르고, 그다음 필드를 채워요. 저장할 때는 우리가 만든 객체를 쓰니까 이 생성자가 필요 없어요.

**결과: 기본 생성자를 뺀 엔티티**

```text out=08-constructor
저장: 성공
조회: InstantiationException: No default constructor for entity 'pebble.variants.Ch08EntityTest$NoDefault'
```

배포하고 나서 처음 조회할 때 터지는 실수라서, 저장만 확인하는 테스트로는 잡지 못해요. 우리 코드가 실수로 빈 객체를 만들지 못하게 `public` 대신 `protected`로 좁혀 둬요.

**정확히 말하면** 표준은 엔티티가 `public`이나 `protected`인 인자 없는 생성자를 갖고, `final`이 아니며, enum, record, 인터페이스가 아닌 클래스여야 한다고 정해요.

> [!note]- 더 깊이: `final`과 record가 안 되는 이유
> `final`이면 지연 로딩에 쓰는 **하위 클래스**를 만들 수 없어요([[#^jpa-20|20장]]). record는 값을 바꿀 수 없어서 변경 감지와 맞지 않아요. 대신 값 타입이나 DTO로는 아주 좋아요.

#### getter로 읽게 하면 읽기만 해도 UPDATE가 나갈 수 있어요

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

#### `@Column`의 길이는 저장하기 전에 검사하지 않아요

`@Column(length = 40, nullable = false)`는 **표를 만들 때 쓰는 정보**예요. 표를 SQL 파일(Flyway)로 따로 만들면 실제 표와 어긋날 수 있어요. 시작할 때 둘을 비교하는 `ddl-auto: validate`도 다 잡지는 못해요.

| 어긋난 것 | `validate`의 결과 |
|---|---|
| 표는 `varchar(10)`, 엔티티는 `length = 40` | **통과**. 저장할 때 `Data too long` |
| 표는 `NULL` 허용, 엔티티는 `nullable = false` | **통과** |
| 열 이름이 다름 | 시작할 때 실패 |

`validate`는 **열이 있는지와 타입의 종류**만 봐요. 켜 두되, 표가 정말 맞는지는 실제로 저장하는 테스트로 확인해요([[#^jpa-30|30장]], [[#^jpa-31|31장]]).

> [!quote]- 실행 기록 원본: validate가 통과시킨 것과 막은 것
> ```text out=08-validate
> 표는 varchar(10)에 NULL 허용, 엔티티는 length=40에 nullable=false: 검사 통과
> 저장하면: MysqlDataTruncation: Data truncation: Data too long for column 'shop_name' at row 1
> 열 이름이 틀리면 시작할 때: SchemaManagementException: Schema validation: missing column [shopname] in table [shop]
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `station.setNameKo("")`처럼 setter를 모두 열어 둬요 | 아무도 빈 이름을 막지 않아요. 상태만 바꾸고 요금을 잊으면 커밋할 때 DB 오류로 돌아와요 | `rename`, `close(fee)`처럼 규칙이 든 메서드만 열어요 |
| 모든 규칙을 엔티티에 넣어요 | "같은 이름의 대여소가 이미 있는지"는 다른 행을 봐야 알 수 있어요 | DB의 유일 제약과 서비스에 둬요([[#^jpa-30\|30장]]) |
| Lombok의 `@Data`를 엔티티에 붙여요 | setter를 모두 열고, 모든 필드를 쓰는 `equals`, `hashCode`, `toString`을 만들어요. 연관된 객체까지 읽어 예상 못 한 `SELECT`가 나가거나 두 객체가 끝없이 서로를 불러요 | 필요한 getter만 만들고 `equals`는 직접 정해요([[#^jpa-20\|20장]]) |

#### 더 나은 선택

| 규칙 | 둘 곳 | 이유 |
|---|---|---|
| 요청의 모양 (필수 값, 글자 수) | 요청 DTO의 Bean Validation | 업무를 시작하기 전에 친절한 오류로 돌려줘요 |
| 상태가 바뀌는 순서와 조합 | 엔티티 메서드 | 규칙과 값이 한곳에 있어요 |
| 절대 깨지면 안 되는 것 (NULL, 범위, 유일성) | DB 제약 **그리고** 위의 한 곳 | 다른 프로그램과 동시 요청까지 막는 것은 DB뿐이에요 |
| 여러 행을 봐야 아는 것 | 서비스와 DB 제약 | 엔티티 하나로는 알 수 없어요 |

엔티티에 메서드를 두는 방식에도 비용이 있어요. 보여 주기만 하는 통계 화면까지 엔티티로 만들면 필요 없는 규칙과 필드를 끌고 다녀요. 그런 곳은 DTO로 바로 읽어요([[#^jpa-18|18장]]).

#### 스스로 확인하기

**직접 바꿔 볼 과제**: `GetterStop`의 `strip()`을 getter에서 빼고 setter로 옮기면, 읽기만 했을 때 `UPDATE`는 몇 번 나갈까요? [[#^ex-08|연습문제 08]] · [[#^sol-08|해설 08]]

**면접 질문**: "엔티티에 setter를 두지 않는 이유가 무엇인가요?"
- 꼬리 질문: `@NotNull`, `@Column(nullable = false)`, DB의 `NOT NULL`은 각각 언제 검사하나요?
- 꼬리 질문: 엔티티를 그대로 API 응답으로 쓰면 무엇이 문제인가요?
- 답과 채점 기준: [[#^iv-08|면접 질문 08]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 엔티티는 식별자로 구분되고, 뜻이 있는 메서드로만 상태를 바꿔요.
2. `@Column`의 길이와 `nullable`은 표를 만들 때 쓰는 정보이고, `validate`는 그 차이를 다 잡지 못해요.
3. 규칙마다 걸리는 때가 달라요. 마지막 방어선은 언제나 DB 제약이에요.

**다음 장으로 넘어갈 기준**: 업무 규칙 하나를 골라 어디에 적을지, 어겼을 때 어떤 예외가 언제 나는지 설명할 수 있으면 돼요.

#### 출처

- 엔티티 클래스의 조건: [Jakarta Persistence 3.2 명세 2.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a18), 접근 방식은 [2.3.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#default-access-type)
- Bean Validation이 걸리는 시점(저장 전, 수정 전이 기본이고 삭제 전은 아님): [같은 명세 3.7.1.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2380)
- `hibernate.check_nullability`의 기본값: [Hibernate 7.4 사용자 안내서 설정 목록](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.check_nullability)
- 직접 실행: `Ch08EntityTest` 4개 테스트. `validate`가 길이와 NULL 허용 여부를 보지 않는다는 것은 Hibernate 7.4.15에서 관찰한 결과예요

---

### 09장. ID를 언제 알게 되며 왜 성능에 영향을 줄까? ^jpa-09

#### 먼저 답부터

**`persist`하는 순간 키가 필요해요. 넣어 봐야 키를 아는 방식이면 그 자리에서 `INSERT`를 보내야 해서 모을 수 없어요.**

![[jpa-09-1_키를_아는_순간.svg]]

- 영속성 컨텍스트는 "키 → 객체" 목록이라서 **키 없이는 등록할 수 없어요**.
- `SEQUENCE`는 번호를 여러 개씩 미리 받아 와요. **MySQL에는 없어요**.
- `AUTO`가 무엇을 골랐는지는 **실제 SQL로 확인해요**.

#### 어떤 일이 있었나요

> 결제 시도 1만 건을 넣는데 배치 크기를 50으로 정해도 **빨라지지 않아요**. 설정은 분명히 켰는데요. 알고 보니 ID를 만드는 방법이 문제였어요. ID와 속도가 무슨 관계일까요?

이 장을 마치면 키를 만드는 방법마다 어떤 SQL이 몇 번 나가는지 예측하고, 내 DB에 맞는 방법을 고를 수 있어요.

먼저 알면 좋은 것: `persist`와 flush의 차이([[#^jpa-05|05장]], [[#^jpa-06|06장]])

#### 눈으로 따라가기: 다섯 건을 저장하면 IDENTITY만 다섯 번 가요

##### 실행 직전: DB를 몇 번 다녀올까요?

방법마다 새 엔티티 다섯 개를 `persist`하고 커밋해요. 배치 크기는 모두 50이에요. "INSERT 실행"은 JDBC의 실행 호출 수라서, 묶어 보내면 1번으로 세요.

##### 실행 직후: 배치 크기 50은 IDENTITY에 아무 효과가 없었어요

PostgreSQL에서 실행한 결과예요.

![[jpa-09-2_전략마다_다녀온_횟수.svg]]

나머지는 `INSERT`가 한 번에 묶였고, 번호를 얻으러 다녀온 횟수만 달라요. MySQL에서도 시퀀스를 뺀 결과는 같았어요.

**정확히 말하면** 여기서 "한 번"은 JDBC 호출 기준이에요. MySQL 드라이버는 기본 설정에서 묶음을 문장 하나씩 풀어 서버로 보내요. 실제로 줄이려면 드라이버 옵션이 더 필요해요([[#^jpa-28|28장]]).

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

#### 키를 만드는 방법은 여섯 가지예요

| 방법 | 누가 정하나 | 키를 아는 때 | DB 조건 | 주의할 점 |
|---|---|---|---|---|
| 직접 정한 키 | 우리 코드 | `new` 할 때 | 없음 | `save`가 `merge`로 가요([[#^jpa-05\|05장]]) |
| `IDENTITY` | DB의 자동 증가 열 | **`INSERT`가 끝난 뒤** | MySQL의 `AUTO_INCREMENT`, PostgreSQL의 `IDENTITY` | `INSERT`를 묶을 수 없어요 |
| `SEQUENCE` | DB의 시퀀스 | `INSERT` 전 | 시퀀스가 있는 DB. **MySQL에는 없어요** | 할당 크기를 DB와 맞춰야 해요 |
| `TABLE` | 번호표 역할을 하는 표 | `INSERT` 전 | 어디서나 | 번호표 행을 잠가서 줄을 세워요 |
| `UUID` | 애플리케이션 | `INSERT` 전 | 어디서나 | 키가 커지고, 무작위면 순서가 없어요 |
| `AUTO` | JPA 구현체가 골라요 | 고른 방법을 따라요 | 구현체와 DB마다 달라요 | **무엇을 골랐는지 확인해야 해요** |

**시퀀스는** 부를 때마다 다음 번호를 주는 DB의 번호 발급기예요. PostgreSQL과 Oracle에는 있고 MySQL 8.4에는 없어요. 그래서 이 장의 시퀀스 실험은 PostgreSQL에서만 실행했어요.

#### SEQUENCE는 번호를 50개씩 받아 와요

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

#### AUTO는 DB에 따라 다른 것을 골라요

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

#### 자동 번호에는 빈칸이 생겨요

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

#### UUID는 순서가 있는 것과 없는 것이 있어요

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

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| MySQL에서 `SEQUENCE`를 써요 | Hibernate가 표로 흉내를 내서 돌아가기는 해요. 하지만 행 하나를 두고 줄을 서요 | 한 건씩 저장하면 `IDENTITY`, 대량이면 직접 정한 키나 시간순 UUID를 써요 |
| `IDENTITY` 엔티티를 저장하기 전에 `receipt.getId()`로 알림을 보내요 | 아직 `INSERT`하지 않아서 `null`이에요 | 저장한 뒤에 `id`를 읽어요 |
| `Long` 대신 `long`을 써요 | "키가 없다"와 "키가 0이다"가 섞여요. Spring Data JPA는 기본형 0도 새것으로 봐 주지만 우리 코드의 비교는 그렇지 않아요 | 키 필드는 `Long`으로 둬요 |

#### 더 나은 선택

| 상황 | 선택 | 치르는 값 |
|---|---|---|
| PostgreSQL이고 대량 저장이 있다 | `SEQUENCE`, 할당 크기 50 정도 | 서버가 꺼지면 남은 번호가 버려져요 |
| MySQL이고 한 건씩 저장하는 일반 서비스 | `IDENTITY` | 배치로 묶지 못해요 |
| MySQL이고 JPA로 대량 저장을 해야 한다 | 직접 정한 키나 시간순 UUID | 키가 커지고, `save` 대신 `persist`가 필요해요 |
| 외부에 보여 줄 번호가 추측되면 안 된다 | 따로 공개용 식별자를 둬요 | 열과 유일 인덱스가 하나 늘어요 |
| 업무에 이미 변하지 않는 번호가 있다 | 직접 정한 키 | "변하지 않는다"가 정말인지 확인해야 해요 |

돌멩이 서비스의 대여소와 대여는 이미 변하지 않는 번호가 있는 경우예요. 지역 코드와 대여소 번호가 업무에서 쓰는 이름이라 그대로 키로 써요. 그 대신 키가 두 칸이라는 다음 장의 숙제가 생겨요.

#### 스스로 확인하기

**직접 바꿔 볼 과제**: `allocationSize`를 1로 바꾸고 다섯 건을 저장하면 `nextval`은 몇 번 나갈까요? 1씩 증가하는 시퀀스에 `allocationSize = 50`을 연결하면요? [[#^ex-09|연습문제 09]] · [[#^sol-09|해설 09]]

**면접 질문**: "`IDENTITY`를 쓰면 왜 JDBC 배치 INSERT가 되지 않나요?"
- 꼬리 질문: 그럼 `SEQUENCE`는 번호를 얻으러 매번 DB에 가니까 더 느린 것 아닌가요?
- 꼬리 질문: 자동 증가 번호에 빈칸이 생기는 이유는 무엇이고, 그게 문제가 되나요?
- 답과 채점 기준: [[#^iv-09|면접 질문 09]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. `persist`하려면 키가 필요하고, `IDENTITY`는 넣어 봐야 키를 알아서 바로 `INSERT`해요.
2. `SEQUENCE`는 번호를 여러 개씩 미리 받아 와서 다녀오는 횟수를 줄여요. MySQL에는 없어요.
3. `AUTO`가 무엇을 골랐는지는 실제 SQL로 확인해요.

**다음 장으로 넘어갈 기준**: 우리 회사 DB에서 어떤 방법을 쓰는지 찾아보고, 그 선택이 배치 저장에 주는 영향을 설명할 수 있으면 돼요.

#### 출처

- 생성 전략의 종류와 뜻: [Jakarta Persistence 3.2 명세 11.1.21절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14790)
- `IDENTITY`는 배치로 묶지 못한다: [Hibernate 7.4 사용자 안내서 3.7.10](https://docs.hibernate.org/orm/7.4/userguide/html_single/#identifiers-generators-identity), 번호를 미리 받는 방식은 [3.7.13 Optimizers](https://docs.hibernate.org/orm/7.4/userguide/html_single/#identifiers-generators-optimizer)
- 번호 빈칸: [MySQL의 AUTO_INCREMENT 처리](https://dev.mysql.com/doc/refman/8.4/en/innodb-auto-increment-handling.html), [PostgreSQL의 시퀀스 함수](https://www.postgresql.org/docs/17/functions-sequence.html)
- 직접 실행: `Ch09IdTest` 5개 테스트(시퀀스는 PostgreSQL에서만). UUID의 순서에 따른 속도 차이는 재지 않았어요

---

### 10장. A 지역 S1과 B 지역 S1을 어떻게 구분할까? ^jpa-10

#### 먼저 답부터

**키가 두 칸이면 비교도 두 칸을 해야 해요. 하나라도 빠뜨리면 DB는 구분하는데 자바는 같다고 해요.**

![[jpa-10-1_지역을_빠뜨린_키.svg]]

- 키 클래스의 `equals`와 `hashCode`는 **키의 모든 칸**을 써야 해요.
- 자바의 "같다"는 **DB의 "같다"와 일치**해야 해요.
- 테스트에는 **번호가 같고 지역이 다른 두 행**을 꼭 넣어요.

#### 어떤 일이 있었나요

> 돌멩이 서비스의 A 지역 가람역은 `S1`이에요. B 지역 강변도 `S1`이에요. 어느 날 **A 지역 통계 화면의 가람역 자리에 "강변"이** 나왔어요. SQL은 멀쩡했어요. 범인은 자바의 `equals`였어요.

이 장을 마치면 두 칸짜리 키를 두 가지 방법으로 매핑하고, 키와 엔티티의 `equals`를 안전하게 만들 수 있어요.

먼저 알면 좋은 것: 한 컨텍스트에서 키 하나에 객체 하나([[#^jpa-04|04장]])

#### 눈으로 따라가기: 다섯 곳을 담았는데 네 곳이 됐어요

대여소는 다섯 곳이에요. `S1`만 두 지역에 있어요.

| `tenant_id` | `station_id` | `name_ko` |
|---|---|---|
| A | **S1** | **가람역** |
| A | S2 | 도서관 |
| A | S3 | 시청 |
| A | S4 | 공원 |
| B | **S1** | **강변** |

##### 실행 직전: A/S1을 찾으면 누구의 이름이 나올까요?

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

##### 실행 직후: 강변이 가람역을 밀어냈어요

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

#### 두 칸짜리 키를 담는 모양은 두 가지예요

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

#### 자바의 "같다"와 DB의 "같다"가 다르면 객체가 둘이 돼요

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

#### 엔티티의 `hashCode`를 생성된 키로 만들면 `Set`에서 사라져요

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

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `merge(rental.getStationId(), fee, …)`처럼 번호 문자열만 `Map`의 키로 써요 | `equals`를 잘 만들었어도 두 지역의 S1이 합쳐져요 | `StationId`를 그대로 키로 써요 |
| 키 클래스에 setter를 둬요 | `Map`에 넣은 뒤 값이 바뀔 수 있어요 | setter를 없애거나 record로 만들어요 |
| 엔티티의 `equals`에 모든 필드를 넣어요 | 이름을 바꾸면 다른 대여소가 돼요. 연관된 엔티티까지 비교하면 지연 로딩이 줄줄이 일어나요 | 식별자만 비교해요 |

#### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 새로 만드는 복합키, Hibernate 6.2 이상 | record + `@EmbeddedId`, 또는 `equals`를 갖춘 클래스 |
| 표를 새로 설계할 수 있고 키를 여러 표가 참조한다 | 단일 대리 키 + `(tenant_id, 번호)` 유일 제약도 검토해요 |
| 엔티티를 `Set`에 담지 않는다 | `equals`를 만들지 않아요 |
| 생성 키 엔티티를 `Set`에 담는다 | `instanceof` + `getId()` + 고정된 `hashCode` |

**대리 키**(업무와 상관없는 번호 한 칸)를 쓰면 외래키가 한 칸으로 줄어 매핑이 쉬워져요. 대신 "대여와 대여소가 같은 지역인가"를 외래키가 보장해 주지 못해요. 복합키는 그 규칙을 **DB가 지켜 준다**는 장점이 있어요. 그 대가로 생기는 매핑 문제를 [[#^jpa-13|13장]]에서 풀어요.

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 결제 시도를 대여별로 묶을 때 `RentalId` 대신 대여 번호 문자열만 쓰면 어떤 대여들이 합쳐질까요? 같은 번호를 두 지역에 하나씩 만들어 확인해 보세요. [[#^ex-10|연습문제 10]] · [[#^sol-10|해설 10]]

**면접 질문**: "복합키 클래스에 `equals`와 `hashCode`가 왜 꼭 필요한가요?"
- 꼬리 질문: 엔티티의 `hashCode`를 생성된 ID로 만들면 어떤 일이 생기나요?
- 꼬리 질문: `getClass()`와 `instanceof` 중 무엇으로 비교해야 하나요?
- 답과 채점 기준: [[#^iv-10|면접 질문 10]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 복합키는 모든 칸을 비교해야 하고, 그 "같다"는 DB의 "같다"와 일치해야 해요.
2. 테스트에는 번호가 같고 지역이 다른 두 행을 꼭 넣어요.
3. 생성 키로 만든 `hashCode`는 저장하는 순간 바뀌어 `Set`을 망가뜨려요.

**다음 장으로 넘어갈 기준**: 키 클래스의 `equals`를 보고 빠진 칸을 찾아내고, 그 결과로 어떤 데이터가 섞일지 말할 수 있으면 돼요.

#### 출처

- 복합키 클래스의 조건과 "DB의 같다와 일치": [Jakarta Persistence 3.2 명세 2.4.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#composite-primary-keys)
- `public`과 `Serializable` 조건이 없어진 것, record 지원: [같은 명세 부록 A.1 개정 내역](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#revision-history)
- 엔티티의 `equals`: [Hibernate 7.4 사용자 안내서 3.4.7](https://docs.hibernate.org/orm/7.4/userguide/html_single/#mapping-model-pojo-equalshashcode)
- MySQL의 문자열 비교 규칙: [Collation Naming Conventions](https://dev.mysql.com/doc/refman/8.4/en/charset-collation-names.html)
- 직접 실행: `Ch10CompositeKeyTest` 4개, `Ch10KeyVariantsTest` 2개 테스트

---

### 11장. 돈과 시간, 코드값, 주소를 어떻게 옮길까? ^jpa-11

#### 먼저 답부터

**타입을 고르는 일은 "무엇을 구분할 수 있게 할까"를 정하는 일이에요.**

![[jpa-11-1_구분할_것을_담는_타입.svg]]

- **0과 모름**, **순간과 벽시계 글자**는 다른 것이니 다른 타입으로 담아요.
- 기간은 시작을 **포함하고** 끝을 **포함하지 않게** 물어요.
- 값 타입은 바꿀 수 없게 만들고 **통째로 갈아 끼워요**.

#### 어떤 일이 있었나요

> 요금이 0원인 대여와 아직 반납하지 않은 대여를 **같은 숫자로** 세고 있어요. 6월 30일 밤에 빌린 자전거는 **7월 통계에** 들어가 있어요. 쿼리는 맞는데 숫자가 틀려요. 값을 옮기는 방법이 틀렸기 때문이에요.

이 장을 마치면 무료와 미정, 순간과 날짜를 섞지 않고 저장하고, 다시 읽어서 확인할 수 있어요.

먼저 알면 좋은 것: 새 트랜잭션에서 다시 읽어야 DB의 값이 보여요([[#^jpa-04|04장]])

#### 눈으로 따라가기: 0원과 "아직 모름"은 다르게 세요

값은 두 번 바뀔 수 있어요. Hibernate가 JDBC 값으로 바꿀 때, 그리고 DB가 열 타입에 맞출 때예요. 그래서 이 장의 확인은 모두 **저장하고, 컨텍스트를 새로 열어, 다시 읽는** 순서로 해요.

##### 실행 직전: 평균 요금과 건수는 얼마일까요?

무료로 반납한 대여(0원)와 아직 타는 중인 대여(모름)를 저장하고, 요금의 합계와 평균과 건수를 물어요.

##### 실행 직후: `NULL`은 어느 계산에도 들어가지 않아요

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

#### 소수가 있는 금액은 `BigDecimal`로, 비교는 `compareTo`로 해요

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

#### 일어난 일의 시각은 `Instant`로 담아요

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

#### 기간은 시작을 포함하고 끝을 포함하지 않아요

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

#### 초까지만 저장하는 열은 반올림해서 달을 넘길 수 있어요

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

#### enum을 순서로 저장하면 상수를 끼울 때 뜻이 바뀌어요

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

#### 모르는 코드가 들어올 수 있으면 변환기로 받아요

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

#### 주소 같은 값 묶음은 공유하지 말고 갈아 끼워요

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

#### 값 목록이 `List`면 하나를 빼도 전부 지우고 다시 넣어요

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

원소가 많아지거나 원소 하나하나의 이력을 알아야 하면 값 목록 대신 **엔티티**로 만들어요([[#^jpa-14|14장]]).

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

#### 큰 글과 JSON은 DB마다 다른 타입이 돼요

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

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 미정 요금을 0으로 저장해요 | 평균 요금과 무료 건수가 틀려요 | `NULL`과 `CHECK`를 써요 |
| `@Enumerated`를 적지 않아요 | 상수를 끼워 넣은 다음 배포에서 뜻이 바뀌어요 | `STRING` 또는 `@EnumeratedValue`를 적어요 |
| `LocalDateTime.now()`를 저장해요 | 서버 시간대가 다르면 시각이 어긋나요 | `Instant`를 써요 |
| `between`으로 월말 23:59:59까지 물어요 | 소수 초가 있는 대여가 빠져요 | `>=`와 `<`로 물어요 |
| 값 타입 객체를 공유해요 | 한쪽을 고치면 다른 쪽도 바뀌어요 | record로 만들어요 |
| `double`로 금액을 계산해요 | 합계가 1원씩 어긋날 수 있어요 | 정수 또는 `BigDecimal`을 써요 |

#### 더 나은 선택

| 값 | 선택 | 조건과 비용 |
|---|---|---|
| 돈 | 원화는 정수 | 통화가 여럿이면 금액과 통화를 묶은 `Money` 값 타입으로 만들어 서로 다른 통화를 더하지 못하게 해요 |
| 시간 | 일어난 일은 `Instant`로 저장하고, 물어볼 때 지역 시간대로 바꿔요 | "한국 날짜"로 자주 묶으면 날짜 열을 하나 더 둘 수 있어요. 두 열이 어긋나지 않게 관리해야 해요 |
| 코드값 | 우리가 정하는 값은 enum | 밖에서 들어오는 값은 변환기와 "모르는 값" 처리까지 해요 |
| JSON | 모양이 자주 바뀌고 통째로 읽고 쓰는 설정값에만 | 안의 값으로 찾거나 더해야 하면 열로 꺼내요 |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 월 경계 실험에서 `>= :from and < :until`을 `between :from and :until`로 바꾸면 어느 대여가 더 들어올까요? 6월과 7월 통계를 더하면 어떻게 되나요? [[#^ex-11|연습문제 11]] · [[#^sol-11|해설 11]]

**면접 질문**: "`LocalDateTime`과 `Instant` 중 무엇을 엔티티에 쓰시겠어요?"
- 꼬리 질문: `EnumType.ORDINAL`은 왜 위험한가요? `STRING`이면 아무 문제가 없나요?
- 꼬리 질문: 요금 열을 `int`로 매핑하면 어떤 상황에서 문제가 생기나요?
- 답과 채점 기준: [[#^iv-11|면접 질문 11]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 0과 모름, 순간과 벽시계 글자는 다른 것이니 다른 타입으로 담아요.
2. 기간은 시작을 포함하고 끝을 포함하지 않게 물어요.
3. 값 타입은 바꿀 수 없게 만들고 통째로 갈아 끼워요.

**다음 장으로 넘어갈 기준**: "6월 30일 밤 11시 59분 대여"가 저장, 조회, 통계에서 어떤 값이 되는지 끝까지 따라갈 수 있으면 3부를 마쳐도 돼요.

#### 출처

- 값 타입은 공유하지 않는다: [Jakarta Persistence 3.2 명세 2.7절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a487), enum의 기본값은 [11.1.18절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14719), `@EnumeratedValue`는 [11.1.19절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14720), 변환기는 [11.1.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14398)
- `Instant`를 UTC로 저장하는 기본값: [Hibernate 7.4 설정 `preferred_instant_jdbc_type`](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.type.preferred_instant_jdbc_type), 시간대 설정은 [사용자 안내서의 특정 시간대 사용](https://docs.hibernate.org/orm/7.4/userguide/html_single/#basic-datetime-time-zone)
- `TIMESTAMP`와 `DATETIME`의 시간대 처리, 소수 초 반올림: [MySQL의 날짜와 시간 타입](https://dev.mysql.com/doc/refman/8.4/en/datetime.html), [소수 초](https://dev.mysql.com/doc/refman/8.4/en/fractional-seconds.html)
- 직접 실행: `Ch11FeeAndMidnightTest` 2개, `Ch11ValueTest` 8개, `Ch11TimeTest` 4개 테스트. 변환기를 시작할 때 부르는 동작과 `LocalDateTime`의 변환은 Hibernate 7.4.15에서 관찰한 결과예요

---

---

## 4부. 관계의 주인과 변경 전파 ^top-4



> [!abstract] 4부에서 할 수 있게 되는 일
> 표에서는 외래키 하나면 끝나는 관계가 자바에서는 양쪽 객체의 참조 두 개가 돼요. 둘이 어긋나면 "목록에는 있는데 DB에는 없는" 일이 생겨요. 누가 외래키를 쓰는지, 부모의 변화가 자식에게 어디까지 번지는지, 언제 관계의 모양 자체를 바꿔야 하는지 정해요.
>
> 먼저 알아야 할 것: 외래키가 무엇인지, [[#^jpa-06|06장]]의 flush, [[#^jpa-10|10장]]의 복합키

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-12\|12장]] | 객체가 가리키는 방향과 외래키 방향은 왜 다를까? | 외래키를 쓰는 쪽을 찾고 양쪽을 맞춰요 |
| [[#^jpa-13\|13장]] | 복합 외래키에서 지역 열은 누가 쓸까? | 열 하나에 쓰는 곳 하나만 남겨요 |
| [[#^jpa-14\|14장]] | 부모를 저장·삭제하면 자식도 따라가야 할까? | cascade를 켤 곳과 켜면 안 되는 곳을 가려요 |
| [[#^jpa-15\|15장]] | 일대일·다대다·상속을 언제 다른 구조로 바꿀까? | 연결 엔티티와 합성으로 바꿀 때를 알아요 |

---

### 12장. 객체가 가리키는 방향과 외래키 방향은 왜 다를까? ^jpa-12

#### 먼저 답부터

**외래키는 한 곳에만 있으니, 외래키를 쓰는 필드도 하나로 정해요. 그 필드를 가진 쪽이 연관관계의 주인이에요.**

![[jpa-12-1_표는_하나_객체는_둘.svg]]

- `mappedBy`가 붙은 목록은 **아무리 바꿔도** 외래키가 바뀌지 않아요.
- 메모리의 **양쪽을 맞추는 일은** 우리 코드의 책임이에요.
- 단방향 `@ManyToOne`으로 시작하고, 목록은 필요가 확인되면 추가해요.

#### 어떤 일이 있었나요

> 거치대의 자전거 목록에 자전거를 추가하고 커밋했어요. 예외도 없었어요. 그런데 **DB의 `rack_id`는 여전히 `NULL`이에요**. 분명히 목록에 넣었는데요.

이 장을 마치면 엔티티 두 개를 보고 외래키를 쓰는 쪽을 찾고, 메모리의 두 참조를 어긋나지 않게 바꿀 수 있어요.

먼저 알면 좋은 것: 바꾼 값이 `UPDATE`가 되는 과정([[#^jpa-06|06장]])

#### 눈으로 따라가기: 외래키는 주인만 바꿔요

##### 실행 직전: 외래키가 써지는 것은 어느 방법일까요?

자전거 세 대를 거치대에 꽂아요. 한 대는 목록에만 넣고, 한 대는 자전거의 `rack`만 바꾸고, 한 대는 양쪽을 함께 바꿔요.

**코드: 거치대와 자전거, 양쪽을 함께 바꾸는 `park`**

```java src=Ch12OwnerTest#bidirectional
@Entity(name = "Rack") static class Rack {   // 거치대. 자전거가 여러 대 꽂혀요
    @Id Long id;
    @OneToMany(mappedBy = "rack")   // "외래키는 Cycle.rack이 써요"
    List<Cycle> cycles = new ArrayList<>();
    Rack() {}
    Rack(Long id) { this.id = id; }

    void park(Cycle cycle) {   // 양쪽을 함께 바꾸는 편의 메서드
        if (cycle.rack != null) cycle.rack.cycles.remove(cycle);
        cycle.rack = this;
        cycles.add(cycle);
    }
}

@Entity(name = "Cycle") static class Cycle {
    @Id Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rack_id")   // 외래키 열. 이쪽이 관계의 주인이에요
    Rack rack;
    Cycle() {}
    Cycle(Long id) { this.id = id; }
}
```

`mappedBy`에 적는 것은 열 이름이 아니라 **상대편의 필드 이름**이에요. "외래키는 `Cycle`의 `rack` 필드가 쓰고, 나는 비춰 보기만 한다"는 뜻이에요.

##### 실행 직후: 목록에만 넣은 자전거는 저장되지 않았어요

![[jpa-12-2_어느_쪽을_바꿨나.svg]]

- **목록에만 넣으면** 저장이 안 됐는데 예외도 없어요.
- **주인만 바꾸면** DB는 맞지만 메모리의 목록은 옛 상태예요. 같은 트랜잭션에서 `rack.cycles`로 "빈자리가 있나"를 계산하면 방금 꽂은 자전거가 빠져요. `refresh`로 다시 읽은 뒤에야 1대가 보였어요.

**정확히 말하면** 표준은 양방향 다대일에서 **"여럿" 쪽이 반드시 주인**이어야 한다고 정해요. 외래키 열이 그쪽 표에 있기 때문이에요. 실행 중인 객체들의 양쪽을 맞추는 일은 애플리케이션의 책임이라고도 적어요.

> [!quote]- 실행 기록 원본: 세 방법으로 꽂은 결과
> ```java src=Ch12OwnerTest#three-ways
> v.run(em -> {   // 컬렉션에만 넣기
>     em.find(Rack.class, 1L).cycles.add(em.find(Cycle.class, 1L));
> });
> v.run(em -> {   // 주인 쪽만 바꾸기
>     Rack rack = em.find(Rack.class, 1L);
>     rack.cycles.size();
>     em.find(Cycle.class, 2L).rack = rack;
>     em.flush();
>     em.refresh(rack);
> });
> v.run(em -> {   // 양쪽을 함께 바꾸기
>     Rack rack = em.find(Rack.class, 1L);
>     rack.park(em.find(Cycle.class, 3L));
> });
> ```
>
> **결과**
>
> ```text out=12-owner
> 컬렉션에만:  UPDATE 0번, 외래키 = null
> 주인 쪽만:   외래키 = 1, 그런데 메모리의 목록은 0대
>                다시 읽은 뒤의 목록은 1대
> 편의 메서드: 메모리의 목록 2대
>                외래키 = 1
> ```

#### 단방향으로 시작하면 맞출 것이 없어요

| | 단방향 | 양방향 |
|---|---|---|
| 참조 | 한쪽만 | 양쪽 |
| 좋은 점 | 맞출 것이 없어요 | 양쪽에서 탐색할 수 있어요 |
| 비용 | 반대쪽에서 찾으려면 쿼리를 써요 | 두 참조를 항상 함께 바꿔야 해요 |
| 시작할 때 | **여기서 시작해요** | 목록이 정말 필요해지면 추가해요 |

#### 옮길 때는 옛 목록에서도 빼야 해요

![[jpa-12-3_한_대가_두_곳에.svg]]

DB는 맞기 때문에 다음 요청에서는 멀쩡해 보여서, 재현하기 어려운 오류가 돼요. 옮기는 메서드는 **옛 목록, 주인 필드, 새 목록** 세 곳을 함께 바꿔요. `park`의 첫 줄이 옛 목록에서 빼는 일을 해요.

> [!quote]- 실행 기록 원본: 옮긴 뒤 두 거치대의 목록
> ```text out=12-move
> 빼지 않으면: 1번 거치대 1대, 2번 거치대 1대 (실제 자전거는 1대)
> park를 쓰면: 1번 거치대 1대, 2번 거치대 0대
> ```

#### 목록을 주인으로 만들면 SQL이 더 나가요

"거치대에서 자전거로"만 필요하면 목록 쪽을 주인으로 만들 수도 있어요. 자전거는 거치대를 전혀 몰라요.

![[jpa-12-4_목록이_주인이면.svg]]

- `@JoinColumn`을 붙이면 자전거를 `INSERT`할 때 거치대를 몰라서 `rack_id`가 비어요. `rack_id`가 `NOT NULL`이면 **첫 `INSERT`부터 실패할 수 있어요.**
- 아무것도 안 붙이면 외래키 대신 **연결 표**가 생겨요. 의도하지 않았다면 표가 하나 늘어난 것을 뒤늦게 발견해요.

그래서 일대다는 "여럿" 쪽에 `@ManyToOne`을 두는 방식에서 시작하는 것이 단순해요.

> [!quote]- 실행 기록 원본: 단방향 일대다의 표와 SQL
> ```java src=Ch12OwnerTest#unidirectional
> @Entity(name = "Rack2") static class RackWithJoinColumn {
>     @Id Long id;
>     // 목록 쪽이 주인이에요
>     @OneToMany @JoinColumn(name = "rack_id") List<PlainCycle> cycles = new ArrayList<>();
> }
> 
> @Entity(name = "Rack3") static class RackWithJoinTable {
>     @Id Long id;
>     // 아무것도 안 적으면 연결 표가 생겨요
>     @OneToMany List<PlainCycle> cycles = new ArrayList<>();
> }
> 
> @Entity(name = "PlainCycle") static class PlainCycle {   // 거치대를 전혀 몰라요
>     @Id Long id;
>     PlainCycle() {}
>     PlainCycle(Long id) { this.id = id; }
> }
> ```
>
> **결과**
>
> ```text out=12-unidirectional
> 만들어진 표
>   create table PlainCycle (id bigint not null, rack_id bigint, primary key (id)) engine=InnoDB
>   create table Rack2 (id bigint not null, primary key (id)) engine=InnoDB
>   create table Rack3 (id bigint not null, primary key (id)) engine=InnoDB
>   create table Rack3_PlainCycle (Rack3_id bigint not null, cycles_id bigint not null) engine=InnoDB
> 
> @JoinColumn: 자전거 두 대를 꽂으며 저장
>  1  insert into PlainCycle (id) values (?)
>       바인딩 1  → 바뀐 행 1
>  2  insert into PlainCycle (id) values (?)
>       바인딩 2  → 바뀐 행 1
>  3  insert into Rack2 (id) values (?)
>       바인딩 1  → 바뀐 행 1
>  4  update PlainCycle set rack_id=? where id=?
>       바인딩 1 | 1  → 바뀐 행 1
>  5  update PlainCycle set rack_id=? where id=?
>       바인딩 1 | 2  → 바뀐 행 1
>  6  [commit]
> 
> 연결 표: 자전거 두 대를 꽂으며 저장
>  1  insert into PlainCycle (id) values (?)
>       바인딩 3  → 바뀐 행 1
>  2  insert into PlainCycle (id) values (?)
>       바인딩 4  → 바뀐 행 1
>  3  insert into Rack3 (id) values (?)
>       바인딩 1  → 바뀐 행 1
>  4  insert into Rack3_PlainCycle (Rack3_id,cycles_id) values (?,?)
>       바인딩 1 | 3  → 바뀐 행 1
>  5  insert into Rack3_PlainCycle (Rack3_id,cycles_id) values (?,?)
>       바인딩 1 | 4  → 바뀐 행 1
>  6  [commit]
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `mappedBy` 목록에만 넣어요 | 저장이 안 되는데 조용해요 | 주인 필드를 바꾸는 편의 메서드를 써요 |
| `getCycles()`가 목록을 그대로 내보내요 | 밖에서 `rack.getCycles().add(cycle)`을 불러도 주인은 바뀌지 않아요 | `Collections.unmodifiableList`로 감싸요. 돌멩이 서비스의 `Rental.getAttempts()`가 그래요 |
| 모든 관계를 양방향으로 만들어요 | 대여소에 `rentals`를 두면 대여 10만 건이 목록 하나로 올라올 수 있어요. 목록은 나눠서 읽을 수도 없어요 | `Rental`에서 대여소로 가는 단방향만 두고, 목록은 조건과 페이지를 붙인 쿼리로 찾아요 |

#### 더 나은 선택

| 관계 | 권하는 모양 | 이유 |
|---|---|---|
| 대여 → 대여소 | 단방향 `@ManyToOne` | 대여소에서 모든 대여를 꺼낼 일이 없어요 |
| 대여 ↔ 결제 시도 | 양방향, 목록은 읽기 전용 | 개수가 몇 건으로 제한되고 늘 함께 보여 줘요 |
| 신고 초안 ↔ 임시 사진 | 양방향 + cascade | 초안이 사진의 수명을 책임져요([[#^jpa-14\|14장]]) |
| 끝없이 늘어나는 자식 | 목록을 만들지 않기 | 쿼리로 나눠서 읽어요 |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: `Cycle`의 `rack`을 `null`로 바꾸지 않고 `rack.cycles.remove(cycle)`만 하면 외래키는 어떻게 될까요? 예상한 다음 실행해 보세요. [[#^ex-12|연습문제 12]] · [[#^sol-12|해설 12]]

**면접 질문**: "연관관계의 주인이 무엇인가요? 주인이 아닌 쪽만 바꾸면 어떻게 되나요?"
- 꼬리 질문: 그럼 주인 쪽만 바꾸면 충분한가요?
- 꼬리 질문: 단방향 `@OneToMany`의 단점은 무엇인가요?
- 답과 채점 기준: [[#^iv-12|면접 질문 12]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 외래키 열을 가진 쪽이 주인이고, 주인의 필드만 외래키를 바꿔요.
2. 메모리의 양쪽을 맞추는 일은 우리 코드의 책임이에요.
3. 단방향 `@ManyToOne`으로 시작하고, 목록은 필요가 확인되면 추가해요.

**다음 장으로 넘어갈 기준**: "목록에 넣었는데 저장이 안 돼요"라는 코드를 보고 원인을 바로 짚을 수 있으면 돼요.

#### 출처

- 주인과 반대쪽, 양쪽을 맞추는 책임: [Jakarta Persistence 3.2 명세 2.11절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a516), 양방향 다대일의 기본 매핑은 [2.12.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#bidirectional-manytoone-onetomany-relationships)
- 단방향 일대다의 SQL: [Hibernate 7.4 사용자 안내서 3.8.2](https://docs.hibernate.org/orm/7.4/userguide/html_single/#associations-one-to-many-unidirectional)
- 직접 실행: `Ch12OwnerTest` 3개 테스트

---

### 13장. 복합 외래키에서 지역 열은 누가 쓸까? ^jpa-13

#### 먼저 답부터

**열 하나에는 쓰는 필드가 하나여야 해요. 그래서 필드가 쓰고, 연관은 읽기만 하게 나눠요.**

![[jpa-13-1_열마다_쓰는_곳은_하나.svg]]

- 한 연관의 조인 열은 **전부 쓰거나 전부 읽어야** 해요. 섞을 수 없어요.
- 번호 필드와 참조는 **메서드 하나로** 함께 바꿔요.
- 지역은 조인 조건에도 들어가야 해요. **`where`만으로는 부족해요**.

#### 어떤 일이 있었나요

> `Rental`에 대여소를 연결했더니 **애플리케이션이 시작하지 않아요**. "`tenant_id` 열이 중복됐다"는 거예요. 표에는 `tenant_id`가 하나뿐인데, 왜 중복일까요?

이 장을 마치면 두 칸짜리 외래키를 매핑하고, 쓰기 필드와 읽기 참조를 어긋나지 않게 관리할 수 있어요.

먼저 알면 좋은 것: 두 칸짜리 키([[#^jpa-10|10장]]), 연관관계의 주인([[#^jpa-12|12장]])

#### 눈으로 따라가기: 두 매핑이 같은 열을 쓰겠다고 하면 시작을 막아요

`rental.tenant_id`는 두 가지 일을 해요. 대여의 기본키이면서, 대여소를 가리키는 외래키의 절반이에요.

| `rental`의 열 | 기본키 | 대여소 외래키 | 쓰는 곳 |
|---|---|---|---|
| `tenant_id` | **✓** | **✓** | `RentalId.tenantId` |
| `rental_id` | ✓ | | `RentalId.rentalId` |
| `station_id` | | ✓ | `Rental.stationId` |

##### 실행 직전: 시작에 성공하는 매핑은 어느 것일까요?

같은 표를 세 가지로 매핑해요. 연관도 두 열을 모두 쓰게 하기, 겹치는 `tenant_id`만 읽기 전용으로 하기, 연관의 두 열을 모두 읽기 전용으로 하고 번호는 별도 필드가 쓰게 하기예요.

##### 실행 직후: 겹치는 열만 읽기 전용으로 해도 실패해요

![[jpa-13-2_섞어도_시작이_안_돼요.svg]]

값이 다를 때 누구 말을 들어야 할지 알 수 없어서 Hibernate가 시작을 막아요. "겹치는 열만 읽기 전용"은 가장 많이 떠올리는 해결책이지만 허용되지 않아요.

**코드: 필드가 쓰고, 연관은 두 열을 읽기만 하는 매핑**

```java src=Ch13CompositeFkTest#solution
@Entity(name = "TripC") static class FieldWrites {
    @EmbeddedId TripPk id;   // tenant_id를 쓰는 곳은 여기뿐이에요
    // place_id를 쓰는 곳도 여기뿐이에요
    @Column(name = "place_id", length = 8) String placeId;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({@JoinColumn(name = "tenant_id",
            referencedColumnName = "tenant_id", insertable = false,
            updatable = false),
            @JoinColumn(name = "place_id", referencedColumnName = "place_id",
                    insertable = false, updatable = false)})
    Place from;  // 읽기만 해요
}
```

> [!note]- 더 깊이: 돌멩이 서비스의 `Rental`도 같은 모양이에요
> ```java src=Rental#mapping
> @EmbeddedId
> private RentalId id;  // tenant_id, rental_id를 써요
> 
> @Column(name = "station_id", length = 8, nullable = false)
> private String stationId;   // station_id를 쓰는 필드는 이것 하나예요
> 
> @ManyToOne(fetch = FetchType.LAZY, optional = false)  // 읽기 전용 연관이에요
> @JoinColumns({
>         @JoinColumn(name = "tenant_id", referencedColumnName = "tenant_id",
>                 insertable = false, updatable = false),
>         @JoinColumn(name = "station_id", referencedColumnName = "station_id",
>                 insertable = false, updatable = false)})
> private Station station;
> ```

> [!quote]- 실행 기록 원본: 실패한 두 매핑과 오류 문구
> **연관도 두 열을 모두 쓰는 매핑**
>
> ```java src=Ch13CompositeFkTest#both-write
> @Entity(name = "TripA") static class BothWrite {
>     @EmbeddedId TripPk id;   // tenant_id, trip_id를 써요
>     @ManyToOne(fetch = FetchType.LAZY)
>     // 여기도 tenant_id를 써요
>     @JoinColumns({@JoinColumn(name = "tenant_id", referencedColumnName = "tenant_id"),
>             @JoinColumn(name = "place_id", referencedColumnName = "place_id")})
>     Place from;
> }
> ```
>
> **겹치는 열만 읽기 전용으로 한 매핑**
>
> ```java src=Ch13CompositeFkTest#mixed
> @Entity(name = "TripB") static class Mixed {
>     @EmbeddedId TripPk id;
>     @ManyToOne(fetch = FetchType.LAZY)
>     @JoinColumns({@JoinColumn(name = "tenant_id",
>             referencedColumnName = "tenant_id", insertable = false,
>             updatable = false),
>             // 이 열만 써 달라고 했어요
>             @JoinColumn(name = "place_id", referencedColumnName = "place_id")})
>     Place from;
> }
> ```
>
> **세 매핑으로 시작한 결과**
>
> ```text out=13-mapping-errors
> 두 곳에서 쓰면:       MappingException: Column 'tenant_id' is duplicated in mapping for entity 'BothWrite' (use '@Column(insertable=false, updatable=false)' when mapping multiple properties to the same column)
> 한 열만 읽기 전용으로: AnnotationException: Column mappings for property 'from' mix insertable with 'insertable=false'
> 필드가 쓰고 연관은 읽기: 출발지 = 가람역
> ```

#### 번호만 바꾸면 이미 읽은 참조는 따라오지 않아요

쓰기 필드(`stationId`)와 읽기 참조(`station`)는 같은 사실을 두 번 적은 것이에요. 하나만 바꾸면 어긋나요.

![[jpa-13-3_참조가_따라오지_않아요.svg]]

**코드: 번호와 참조를 함께 바꾸는 하나뿐인 길**

```java src=Rental#depart-from
/** 외래키를 쓰는 필드와 읽기용 참조를 항상 함께 바꿔요(13장). */
public void departFrom(Station from) {
    if (!from.getId().getTenantId().equals(id.getTenantId())) {
        throw new IllegalArgumentException("다른 지역의 대여소에서 출발할 수 없어요");
    }
    this.stationId = from.getId().getStationId();
    this.station = from;
}
```

반대 방향의 실수도 있어요. `station` 참조만 바꾸고 `stationId`를 그대로 두면, 참조는 읽기 전용이라서 **아무 `UPDATE`도 나가지 않아요.**

> [!quote]- 실행 기록 원본: 번호만 바꿨을 때와 함께 바꿨을 때
> ```text out=13-sync
> 처음:              stationId=S3, station=시청
> 필드만 바꾸고 flush: stationId=S4, station=시청
> 새로 읽으면:       stationId=S4, station=공원
> departFrom:        stationId=S2, station=도서관
> ```

#### 두 칸짜리 외래키는 지역이 섞이는 것을 DB가 막아 줘요

A 지역의 대여가 B 지역에만 있는 `S7`에서 출발하려고 하면 두 번 막혀요.

| 시도 | 막은 곳 |
|---|---|
| 엔티티로 대여 만들기 | `Rental.open`의 지역 검사 |
| SQL로 직접 넣기 | **DB의 외래키** `(tenant_id, station_id)` |

외래키가 `station_id` 한 칸이었다면 SQL로 넣은 대여는 통과했을 거예요. 두 칸짜리 키의 번거로움은 이 보장을 얻는 값이에요.

> [!quote]- 실행 기록 원본: 다른 지역의 대여소에서 출발하기
> ```java src=Ch13TenantJoinTest#guard
> assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
>     Station other = em.find(Station.class, new StationId("B", "S7"));
>     Rental.open(new RentalId("A", "X1"), other, "u1",
>             Instant.parse("2026-06-01T00:00:00Z"));
> })).satisfies(e -> log.line("엔티티 메서드: %s", e.getMessage()));
> 
> assertThatThrownBy(() -> jdbc.update("""
>         insert into rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state)
>         values ('A', 'X1', 'S7', 'u1', '2026-06-01 00:00:00', 'OPEN')"""))
>         .satisfies(e -> log.line("DB의 외래키:   %s",
>                 NestedExceptionUtils.getMostSpecificCause(e).getClass()
>                         .getSimpleName()));
> ```
>
> **결과**
>
> ```text out=13-guard
> 엔티티 메서드: 다른 지역의 대여소에서 출발할 수 없어요
> DB의 외래키:   SQLIntegrityConstraintViolationException
> ```

#### 지역을 빠뜨린 조인은 다른 지역의 이름을 붙여요

SQL을 직접 쓸 때 자주 생기는 실수예요.

![[jpa-13-4_다른_지역_이름이_붙어요.svg]]

늘어난 네 행은 모두 다른 지역의 "강변"이에요. `where r.tenant_id = 'A'`가 있어도 그 조건은 **대여**만 걸러요. 조인되는 대여소는 걸러지지 않아요. 이 상태로 요금을 더하면 합계까지 부풀어요([[#^jpa-32|32장]]).

**코드: 지역을 빠뜨린 조인과 고친 조인**

```java src=Ch13TenantJoinTest#wrong-join
String wrong = """
        select r.rental_id, s.name_ko from rental r
        join station s on s.station_id = r.station_id
        where r.tenant_id = 'A' order by r.rental_id, s.name_ko""";
String right = """
        select r.rental_id, s.name_ko from rental r
        join station s on s.tenant_id = r.tenant_id
        and s.station_id = r.station_id
        where r.tenant_id = 'A' order by r.rental_id""";
```

JPQL에서 연관으로 조인하면 매핑에 적어 둔 **두 열이 모두 조건에 들어가요.** 매핑을 한 번 정확히 적어 두면 조인마다 두 열을 기억하지 않아도 돼요. 연관을 매핑하는 큰 이유 하나예요.

> [!quote]- 실행 기록 원본: 세 조인의 행 수와 JPQL이 만든 SQL
> ```java src=Ch13TenantJoinTest#jpql-join
> List<Object[]> jpql = tx.execute(status -> em.createQuery(
>         "select r.id.rentalId, s.nameKo from Rental r join r.station s "
>                 + "where r.id.tenantId = 'A'", Object[].class).getResultList());
> ```
>
> **결과**
>
> ```text out=13-join
> A 지역 대여는 7건이에요
> station_id만으로 조인: 11행, 그중 강변으로 나온 것 4행
> 두 열로 조인:          7행
> 연관으로 조인한 JPQL:  7행
>  1  select r1_0.rental_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id='A'
>       → 읽은 행 7
>  2  [commit]
> ```

#### 부모의 키 전체가 내 키에 들어가면 `@MapsId`를 써요

"A 지역 T1 대여의 첫 번째 사진"처럼 부모의 키 **전체**가 자식 키에 들어가기도 해요. 이런 키를 **파생 식별자**라고 해요.

![[jpa-13-5_부모_키가_내_키의_앞부분.svg]]

쓰는 곳은 여전히 하나인데, 이번에는 **연관이** 쓰는 쪽이에요.

| | 읽기 전용 연관 + 필드 | `@MapsId` |
|---|---|---|
| 상황 | 외래키 **일부**가 내 기본키와 겹쳐요 | 부모 키 **전체**가 내 기본키에 들어가요 |
| 쓰는 쪽 | 필드 | 연관 |
| 부모를 바꿀 수 있나 | 네 (`station_id`는 기본키가 아니에요) | 아니요. 기본키가 바뀌는 일이에요 |
| 돌멩이 서비스의 예 | 대여 → 대여소, 결제 시도 → 대여 | 대여 사진, 일대일의 공유 키([[#^jpa-15\|15장]]) |

**정확히 말하면** Hibernate가 만든 표의 기본키 순서는 `(seq, tenant_id, trip_id)`였어요. 이 순서라면 "T1 대여의 사진들"을 찾을 때 기본키 인덱스를 앞에서부터 쓸 수 없어요. 표를 SQL 파일로 직접 정하는 이유가 여기에도 있어요.

> [!quote]- 실행 기록 원본: `@MapsId` 매핑과 저장할 때의 SQL
> ```java src=Ch13CompositeFkTest#maps-id
> // 부모의 키 + 순번
> @Embeddable record PhotoPk(TripPk tripId, @Column(name = "seq") int seq) {}
> 
> @Entity(name = "Trip") static class Trip {
>     @EmbeddedId TripPk id;
>     Trip() {}
>     Trip(String tenant, String trip) { this.id = new TripPk(tenant, trip); }
> }
> 
> @Entity(name = "TripPhoto") static class TripPhoto {
>     @EmbeddedId PhotoPk id;
>     @MapsId("tripId")   // 연관이 키의 tripId 부분을 채워요
>     @ManyToOne(fetch = FetchType.LAZY)
>     @JoinColumns({@JoinColumn(name = "tenant_id", referencedColumnName = "tenant_id"),
>             @JoinColumn(name = "trip_id", referencedColumnName = "trip_id")})
>     Trip trip;
>     TripPhoto() {}
>     TripPhoto(Trip trip, int seq) {
>         this.trip = trip;
>         this.id = new PhotoPk(trip.id, seq);
>     }
> }
> ```
>
> **결과**
>
> ```text out=13-maps-id
> create table TripPhoto (seq integer not null, tenant_id varchar(8) not null, trip_id varchar(8) not null, primary key (seq, tenant_id, trip_id)) engine=InnoDB
>  1  insert into Trip (tenant_id,trip_id) values (?,?)
>       바인딩 A | T1  → 바뀐 행 1
>  2  insert into TripPhoto (tenant_id,trip_id,seq) values (?,?,?)
>       바인딩 A | T1 | 1  → 바뀐 행 1
>  3  insert into TripPhoto (tenant_id,trip_id,seq) values (?,?,?)
>       바인딩 A | T1 | 2  → 바뀐 행 1
>  4  [commit]
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 겹치는 열만 `insertable = false`로 해요 | 한 연관 안에서 쓰기와 읽기를 섞을 수 없어요 | 연관의 열을 모두 읽기 전용으로 두고 필드가 써요 |
| `station` 참조만 바꿔요 | 읽기 전용이라 `UPDATE`가 나가지 않아요 | `departFrom`처럼 둘을 함께 바꿔요 |
| `s.station_id = r.station_id`로만 조인해요 | 같은 번호를 쓰는 다른 지역의 행까지 붙어요 | `tenant_id`도 `on`에 적거나 연관으로 조인해요 |

#### 더 나은 선택

| 방법 | 장점 | 치르는 값 |
|---|---|---|
| 복합 외래키 + 읽기 전용 연관 (돌멩이 서비스) | 지역이 섞이는 것을 DB가 막아요 | 두 필드를 함께 바꾸는 메서드가 필요해요 |
| 연관을 만들지 않고 키 필드만 두기 | 매핑이 단순해요 | JPQL에서 조인 조건을 매번 직접 써요 |
| 단일 대리 키로 바꾸기 | 외래키가 한 칸이에요 | 지역 일치를 애플리케이션이 책임져요 |

Hibernate에는 조인 열을 하나씩 다르게 지정하는 `@JoinColumnsOrFormulas` 같은 비표준 기능도 있어요. 코드가 짧아지지만 구현체를 바꾸기 어려워지고 읽는 사람도 낯설어요. 이 교재는 표준만으로 풀었어요.

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 지역을 빠뜨린 조인에서 `where`를 `s.tenant_id = 'A'`로만 바꾸면 결과는 몇 행일까요? 그 결과는 왜 맞다고 할 수 없을까요? [[#^ex-13|연습문제 13]] · [[#^sol-13|해설 13]]

**면접 질문**: "기본키와 외래키가 같은 열을 공유할 때 어떻게 매핑하시겠어요?"
- 꼬리 질문: `insertable = false, updatable = false`를 붙인 연관에 새 값을 넣으면 어떻게 되나요?
- 꼬리 질문: `@MapsId`는 언제 쓰나요?
- 답과 채점 기준: [[#^iv-13|면접 질문 13]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 열 하나에는 쓰는 필드가 하나예요. 나머지는 읽기 전용으로 둬요.
2. 한 연관의 조인 열은 전부 쓰거나 전부 읽어야 해요.
3. 지역은 조인 조건에도 들어가야 해요. `where`만으로는 부족해요.

**다음 장으로 넘어갈 기준**: 우리 회사 표에서 기본키와 외래키가 겹치는 열을 찾고, 각 열을 누가 쓰는지 표로 적을 수 있으면 돼요.

#### 출처

- 조인 열과 읽기 전용 지정: [Jakarta Persistence 3.2 명세 11.1.26절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14922)
- 파생 식별자: [같은 명세 2.4.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a149), `@MapsId`는 [11.1.40절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#mapsid-annotation)
- 직접 실행: `Ch13CompositeFkTest` 2개, `Ch13TenantJoinTest` 3개 테스트. 두 오류 문구와 기본키 열의 순서는 Hibernate 7.4.15에서 관찰한 결과예요

---

### 14장. 부모를 저장·삭제하면 자식도 따라가야 할까? ^jpa-14

#### 먼저 답부터

**자식이 부모 없이는 의미가 없고, 그 부모 하나만 쓰는 것일 때만 따라가게 해요.**

![[jpa-14-1_수명을_묻는_두_질문.svg]]

- cascade는 **수명을 책임지는 관계**에만 켜요. "저장이 편해서"는 이유가 아니에요.
- `orphanRemoval`은 **목록에서 빠진 자식을** 지워요.
- 벌크 삭제와 DB의 삭제 규칙은 **JPA의 전파와 1차 캐시를 거치지 않아요**.

#### 어떤 일이 있었나요

> 메모 하나를 지웠는데 **대여가 사라졌어요**. 누군가 "저장이 편하다"며 붙여 둔 `CascadeType.ALL` 때문이었어요. 편리함이 어디까지 번지는지 확인하지 않은 거예요.

이 장을 마치면 cascade, orphanRemoval, DB의 삭제 규칙, 벌크 삭제를 구분하고 어디에 무엇을 켤지 정할 수 있어요.

먼저 알면 좋은 것: 외래키를 쓰는 쪽([[#^jpa-12|12장]])

#### 눈으로 따라가기: cascade가 없으면 조용히 빠져요

이 장의 실험은 모두 버려도 되는 별도의 표에서 실행했어요. **삭제 실습을 실제 데이터에 하지 마세요.**

##### 실행 직전: 부모만 저장하면 자식은 몇 건 저장될까요?

초안에는 사진 두 장이 달려 있고 cascade가 있어요. 대여에는 결제 한 건이 달려 있고 cascade가 없어요.

**코드: cascade가 있는 부모와 없는 부모**

```java src=Ch14LifecycleTest#persist
// cascade가 있는 부모만 저장
v.run(em -> em.persist(draftWithPhotos(1, 2)));
v.run(em -> {   // cascade가 없는 부모만 저장
    Ride ride = new Ride(1L);
    ride.pays.add(new Pay(1L, ride));
    em.persist(ride);
});
```

##### 실행 직후: 결제가 예외도 없이 저장되지 않았어요

![[jpa-14-2_부모만_저장하면.svg]]

`mappedBy` 목록은 외래키를 쓰지 않아서, Hibernate가 목록에 든 모르는 객체를 그냥 넘어간 거예요. 반대로 자식을 저장하는데 부모가 저장되지 않았다면 외래키에 쓸 값이 없어서 예외가 나요.

이 예외를 만나면 cascade부터 붙이고 싶어져요. 먼저 **"부모를 저장하는 것을 잊지 않았나"를** 확인하세요. 대부분은 그쪽이 원인이에요.

> [!note]- 더 깊이: 초안과 임시 사진의 매핑
> ```java src=Ch14LifecycleTest#draft
> @Entity(name = "Draft") static class Draft {  // 고장 신고 초안
>     @Id Long id;
>     @OneToMany(mappedBy = "draft", cascade = CascadeType.ALL, orphanRemoval = true)
>     List<Photo> photos = new ArrayList<>();   // 초안에만 속한 임시 사진
>     Draft() {}
>     Draft(Long id) { this.id = id; }
>     void attach(Photo photo) { photo.draft = this; photos.add(photo); }
>     void detach(Photo photo) { photos.remove(photo); photo.draft = null; }
> }
> 
> @Entity(name = "Photo") static class Photo {
>     @Id Long id;
>     @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "draft_id") Draft draft;
>     Photo() {}
>     Photo(Long id) { this.id = id; }
> }
> ```

> [!quote]- 실행 기록 원본: 한쪽만 저장한 세 경우
> ```java src=Ch14LifecycleTest#transient
> // 저장 안 한 부모를 가리키는 자식
> assertThatThrownBy(() -> v.run(em -> em.persist(new Pay(2L, new Ride(2L)))))
> ```
>
> **결과**
>
> ```text out=14-persist
> cascade 있음: 사진 2장 저장됨
> cascade 없음: 결제 0건 저장됨 (예외도 없어요)
> 저장 안 한 부모를 가리키면: TransientPropertyValueException: Persistent instance of 'Pay' references an unsaved transient instance of 'Ride' (persist the transient instance before flushing) [Pay.ride -> Ride]
> ```

#### 비슷해 보이는 네 가지는 시작하는 것이 달라요

| | 무엇이 시작하나 | 무엇을 하나 | 누가 실행하나 |
|---|---|---|---|
| `cascade = PERSIST` 등 | 부모에게 한 **작업** | 같은 작업을 자식에게도 해요 | JPA |
| `orphanRemoval = true` | 자식이 목록에서 **빠짐** | 그 자식을 지워요 | JPA |
| `ON DELETE CASCADE` | 부모 행의 `DELETE` | 자식 행을 지워요 | **DB** |
| 벌크 `DELETE` | JPQL 한 문장 | 조건에 맞는 행을 지워요. **전파하지 않아요** | DB. JPA는 문장만 보내요 |

cascade로 전파할 수 있는 작업은 `PERSIST`, `MERGE`, `REMOVE`, `REFRESH`, `DETACH`이고, `ALL`은 이 다섯을 모두 뜻해요.

**정확히 말하면** 필드 값을 바꾼 것은 cascade와 상관없어요. 관리되는 자식이라면 cascade가 없어도 변경 감지로 `UPDATE`돼요.

#### `orphanRemoval`은 목록에서 빠진 것을 지워요

![[jpa-14-3_목록에서_빼면.svg]]

켜 둔 목록을 새 `ArrayList`로 바꾸면, Hibernate가 지켜보던 목록이 사라져서 무엇이 빠졌는지 알 수 없어요. 목록을 바꾸지 말고 **`clear()`와 `add()`로 내용만** 바꿔요.

**정확히 말하면** 표준은 `orphanRemoval`을 부모가 **혼자 소유한** 자식에게 쓰라고 정하고, 빠진 자식을 다른 부모에게 옮기지 말라고 해요. "이 사진을 다른 초안으로 옮기기"가 필요하다면 이 옵션은 맞지 않아요.

> [!quote]- 실행 기록 원본: 목록을 바꿨을 때의 SQL과 예외
> ```text out=14-orphan
> orphanRemoval이 있는 목록에서 빼면
>  1  delete from Photo where id=?
>       바인딩 11  → 바뀐 행 1
>  2  [commit]
> 
> orphanRemoval이 없는 목록을 비우면
>  1  [commit]
> 
> 목록을 새 ArrayList로 바꾸면: HibernateException: A collection with orphan deletion was no longer referenced by the owning entity instance: Draft.photos
> ```

#### 지우는 방법마다 SQL 수와 반영되는 것이 달라요

![[jpa-14-4_지우는_네_방법.svg]]

| 방법 | 콜백과 1차 캐시 | 어울리는 곳 |
|---|---|---|
| `em.remove` + cascade | 모두 반영돼요. 자식을 읽고 **한 건씩** 지워요 | 자식이 몇 건일 때 |
| 벌크로 부모만 | 전파하지 않아요 | 쓰지 않아요 |
| 벌크로 자식 먼저 | **반영되지 않아요** | 자식이 많고, 지운 뒤 컨텍스트를 비울 수 있을 때 |
| DB의 `ON DELETE CASCADE` | **반영되지 않아요** | 자식 이력이 필요 없고 DB가 책임져도 될 때 |

사진이 만 장이면 `em.remove`는 `DELETE`가 만 번이에요. 벌크와 DB의 규칙은 그대로 2번과 1번이에요. 대신 메모리에 남아 있는 사진 객체는 지워진 것을 몰라요([[#^jpa-27|27장]]).

**코드: 자식 먼저, 부모 나중에 벌크로 지우기**

```java src=Ch14LifecycleTest#bulk
v.run(em -> {
    em.createQuery("delete from Photo p where p.draft.id = :id")
            .setParameter("id", 2L).executeUpdate();
    em.createQuery("delete from Draft d where d.id = :id")
            .setParameter("id", 2L).executeUpdate();
});
```

> [!note]- 더 깊이: 표를 만들 때 `ON DELETE CASCADE` 붙이기
> ```java src=Ch14LifecycleTest#on-delete
> @Entity(name = "Box") static class Box {
>     @Id Long id;
>     Box() {} Box(Long id) { this.id = id; }
> }
> 
> @Entity(name = "Item") static class Item {
>     @Id Long id;
>     @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "box_id")
>     // 표를 만들 때 on delete cascade를 붙여요. Hibernate 기능이에요
>     @OnDelete(action = OnDeleteAction.CASCADE)
>     Box box;
>     Item() {}
>     Item(Long id, Box box) { this.id = id; this.box = box; }
> }
> ```

> [!quote]- 실행 기록 원본: 네 방법의 SQL 수
> ```text out=14-delete
> em.remove + cascade: SELECT 2번, DELETE 4번
> 벌크 DELETE로 부모만: SQLIntegrityConstraintViolationException
> 벌크 DELETE로 자식 먼저: SELECT 0번, DELETE 2번
> DB의 on delete cascade: SELECT 1번, DELETE 1번, 남은 자식 0개
> ```

#### 여럿이 함께 쓰는 쪽으로 cascade를 켜면 삭제가 위로 번져요

`@ManyToOne`에 붙은 `CascadeType.ALL`은 자식에게 한 작업을 **부모에게** 전파해요.

![[jpa-14-5_삭제가_위로_번져요.svg]]

외래키가 없었다면 메모가 둘이던 대여도 사라졌을 거예요.

**코드: 삭제를 부모에게 전파하는 위험한 매핑**

```java src=Ch14LifecycleTest#dangerous
@Entity(name = "Trip2") static class Trip {
    @Id Long id;
    Trip() {} Trip(Long id) { this.id = id; }
}

@Entity(name = "Memo2") static class Memo {
    @Id Long id;
    // 자식이 부모에게 삭제를 전파해요
    @ManyToOne(cascade = CascadeType.ALL) Trip trip;
    Memo() {}
    Memo(Long id, Trip trip) { this.id = id; this.trip = trip; }
}
```

**정확히 말하면** 표준은 `cascade = REMOVE`를 `@OneToOne`과 `@OneToMany`에만 쓰라고 해요.

> [!quote]- 실행 기록 원본: 메모를 지운 뒤 남은 대여
> ```text out=14-upwards
> 메모가 하나뿐인 대여: 메모를 지운 뒤 대여 1건 (2건이어야 해요)
> 메모가 둘인 대여: 하나를 지우면 SQLIntegrityConstraintViolationException
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| "저장이 편해서" `CascadeType.ALL`을 붙여요 | 삭제까지 함께 전파돼요 | 수명을 묻는 두 질문에 답하고 정해요 |
| `@ManyToOne`에 cascade를 켜요 | 메모를 지우면 대여가 사라져요 | 여럿이 함께 쓰는 쪽으로는 켜지 않아요 |
| `draft.photos = new ArrayList<>()`로 갈아 끼워요 | 지켜보던 목록이 사라져 예외가 나요 | `clear()`와 `add()`로 내용만 바꿔요 |
| cascade 없는 목록에 넣고 저장됐다고 믿어요 | 예외 없이 빠져요 | 자식도 `persist`하고, 저장된 건수를 테스트로 확인해요 |

#### 더 나은 선택

돌멩이 서비스의 결정이에요.

| 관계 | cascade | orphanRemoval | DB 삭제 규칙 | 이유 |
|---|---|---|---|---|
| 신고 초안 → 임시 사진 | `ALL` | 켬 | 없음 | 초안과 수명이 같고 개수가 적어요 |
| 대여 → 결제 시도 | **없음** | **끔** | 막음(기본) | 돈의 이력은 대여를 지운다고 사라지면 안 돼요 |
| 대여 → 대여소 | 없음 | 해당 없음 | 막음(기본) | 대여소는 다른 대여도 써요 |

결제 시도에 cascade가 없으니 저장할 때 한 줄을 더 써야 해요. 그 한 줄이 "돈을 기록한다"는 뜻을 코드에 드러내요. 이력이 있는 대여를 정말 지워야 하는지도 다시 물어보세요. 취소 상태로 바꾸는 편이 대개 더 안전해요([[#^jpa-30|30장]]).

#### 스스로 확인하기

**직접 바꿔 볼 과제**: `Draft`에서 `orphanRemoval = true`만 지우고 `cascade = ALL`은 남기면, 목록에서 사진을 뺐을 때와 초안을 지웠을 때 각각 어떻게 될까요? [[#^ex-14|연습문제 14]] · [[#^sol-14|해설 14]]

**면접 질문**: "`CascadeType.REMOVE`와 `orphanRemoval`은 무엇이 다른가요?"
- 꼬리 질문: 결제 이력에 `CascadeType.ALL`을 걸면 어떤 일이 생길 수 있나요?
- 꼬리 질문: 자식이 10만 건인 부모를 지울 때 어떻게 하시겠어요?
- 답과 채점 기준: [[#^iv-14|면접 질문 14]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. cascade는 수명을 책임지는 관계에만 켜요. 저장이 편해서 켜는 것이 아니에요.
2. `orphanRemoval`은 목록에서 빠진 자식을 지우고, 목록 자체를 바꾸면 안 돼요.
3. 벌크 삭제와 DB의 삭제 규칙은 JPA의 전파와 1차 캐시를 거치지 않아요.

**다음 장으로 넘어갈 기준**: 우리 도메인의 관계 세 개를 골라 "부모가 사라지면 자식은?"에 답하고 설정을 정할 수 있으면 돼요.

#### 출처

- cascade와 orphanRemoval의 뜻, 쓸 수 있는 관계: [Jakarta Persistence 3.2 명세 2.11절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a516), 삭제의 전파는 [3.3.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1946)
- 벌크 연산은 전파하지 않는다: [같은 명세 4.11절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5636)
- `@OnDelete`: [Hibernate 7.4 사용자 안내서 6.15.8](https://docs.hibernate.org/orm/7.4/userguide/html_single/#pc-cascade-on-delete)
- 직접 실행: `Ch14LifecycleTest` 4개 테스트. cascade 없는 목록의 자식이 예외 없이 빠지는 것은 Hibernate 7.4.15에서 관찰한 결과예요

---

### 15장. 일대일·다대다·상속을 언제 다른 구조로 바꿀까? ^jpa-15

#### 먼저 답부터

**관계 자체에 할 말이 생기면, 그 관계를 엔티티로 만들어요.**

![[jpa-15-1_선이_상자가_되는_순간.svg]]

- 관계에 **속성이 생기면** `@ManyToMany`를 연결 엔티티로 바꿔요.
- 외래키가 없는 쪽의 일대일은 **`LAZY`여도 바로 조회해요**.
- 종류가 바뀔 수 있거나 공통 필드뿐이라면 **상속 대신** 다른 구조를 써요.

#### 어떤 일이 있었나요

> 이용자와 쿠폰을 `@ManyToMany`로 연결했어요. 일주일 뒤 **"쿠폰을 언제 썼는지도 저장해 주세요"** 라는 요청이 왔어요. 사용 시각은 어느 엔티티에 넣어야 할까요? 이용자도, 쿠폰도 아니에요.

이 장을 마치면 다대다, 일대일, 상속의 SQL 비용을 알고, 연결 엔티티나 합성으로 바꿀 때를 판단할 수 있어요.

먼저 알면 좋은 것: 연관관계의 주인([[#^jpa-12|12장]]), `@MapsId`([[#^jpa-13|13장]])

#### 눈으로 따라가기: 쿠폰 하나를 빼려고 전부 지웠어요

##### 실행 직전: `DELETE`와 `INSERT`가 몇 번 나갈까요?

쿠폰 세 장을 가진 이용자에게서 한 장을 빼요. 다대다를 `List`로 만든 경우와 `Set`으로 만든 경우를 비교해요. 연결 엔티티에는 사용 시각을 기록해요.

**코드: 다대다의 두 모양**

```java src=Ch15StructureTest#many-to-many
@Entity(name = "Coupon") static class Coupon {
    @Id Long id;
    Coupon() {} Coupon(Long id) { this.id = id; }
}

@Entity(name = "RiderBag") static class RiderWithList {
    @Id Long id;
    @ManyToMany List<Coupon> coupons = new ArrayList<>();
}

@Entity(name = "RiderSet") static class RiderWithSet {
    @Id Long id;
    @ManyToMany Set<Coupon> coupons = new HashSet<>();
}
```

##### 실행 직후: 연결 표에 기본키가 있는지가 갈랐어요

![[jpa-15-2_하나를_바꾸는_값.svg]]

`@ManyToMany List`가 만든 연결 표에는 **기본키가 없어요.** 같은 쿠폰이 두 번 들어갈 수 있으니 하나만 짚어 지울 수 없어요. [[#^jpa-11|11장]]의 값 목록과 같은 이유예요.

**코드: 연결 자체를 엔티티로 만들기**

```java src=Ch15StructureTest#link-entity
@Embeddable record IssuedPk(@Column(name = "rider_id") Long riderId,
        @Column(name = "coupon_id") Long couponId) {}

// 연결 자체가 엔티티예요
@Entity(name = "IssuedCoupon") static class IssuedCoupon {
    @EmbeddedId IssuedPk id;
    @MapsId("riderId") @ManyToOne(fetch = FetchType.LAZY) Rider rider;
    @MapsId("couponId") @ManyToOne(fetch = FetchType.LAZY) Coupon coupon;
    Instant usedAt;   // 관계에 속성이 생겼어요
    IssuedCoupon() {}
    IssuedCoupon(Rider rider, Coupon coupon) {
        this.id = new IssuedPk(rider.id, coupon.id);
        this.rider = rider;
        this.coupon = coupon;
    }
}
```

`@MapsId`가 두 번 나와요. 두 부모의 키를 합친 것이 자기 키이기 때문이에요.

| | `@ManyToMany` | 연결 엔티티 |
|---|---|---|
| 관계의 속성 | **담을 수 없어요** | 자유롭게 추가해요 |
| 하나만 바꾸기 | 컬렉션 종류에 따라 전체 재작성 | 그 행만 |
| 연결 자체를 조회하기 | JPQL로 직접 물을 수 없어요 | `select i from IssuedCoupon i where …` |
| 코드 양 | 적어요 | 클래스가 하나 늘어요 |

쿠폰 발급, 수강 신청, 장바구니 항목처럼 실무의 다대다는 거의 언제나 속성이 생겨요. 처음부터 연결 엔티티로 시작해도 손해가 적어요. 태그처럼 정말 "있다, 없다"뿐이라면 `Set`으로 만든 `@ManyToMany`도 괜찮아요.

> [!quote]- 실행 기록 원본: 만들어진 표와 하나를 바꿨을 때의 SQL
> ```text out=15-many-to-many
> create table IssuedCoupon (coupon_id bigint not null, rider_id bigint not null, usedAt datetime(6), primary key (coupon_id, rider_id)) engine=InnoDB
> create table RiderBag_Coupon (RiderBag_id bigint not null, coupons_id bigint not null) engine=InnoDB
> 
> List로 만든 다대다에서 쿠폰 하나를 빼면: DELETE 1번, INSERT 2번
> Set으로 만든 다대다에서 쿠폰 하나를 빼면:  DELETE 1번, INSERT 0번
> 
> 연결 엔티티에 사용 시각을 기록하면
>  1  select ic1_0.rider_id,ic1_0.coupon_id,ic1_0.usedAt
>       from IssuedCoupon ic1_0
>       where (ic1_0.rider_id,ic1_0.coupon_id) in ((?,?))
>       바인딩 1 | 2  → 읽은 행 1
>  2  update IssuedCoupon set usedAt=? where rider_id=? and coupon_id=?
>       바인딩 2026-06-01T00:00:00Z | 1 | 2  → 바뀐 행 1
>  3  [commit]
> ```

#### 외래키가 없는 쪽의 일대일은 미룰 수 없어요

이용자마다 면허 정보가 0개 또는 1개예요. `license`는 `LAZY`인데도 바로 조회했어요.

![[jpa-15-3_없는지_확인하러_가요.svg]]

이용자 표에는 면허가 있는지 알려 주는 열이 없어요. 대리 객체를 넣어 두면 "면허가 없음"을 `null`로 표현할 수 없으니, 지금 확인하러 가는 수밖에 없어요. 반대로 외래키를 가진 **면허 쪽에서는 `SELECT` 한 번**으로 끝났어요.

| 바꾸는 방법 | 결과 |
|---|---|
| 이용자 쪽의 `license` 필드를 없애기 | 가장 단순해요. 면허가 필요하면 같은 키로 `find(License.class, riderId)`예요 |
| 외래키를 이용자 쪽으로 옮기기 | 이용자 표에 열이 생기니 `null`인지 알 수 있어요 |
| 함께 필요하면 처음부터 조인으로 읽기 | 이용자 목록마다 면허를 보여 주는 화면이라면 이쪽이에요([[#^jpa-22\|22장]]) |

**정확히 말하면** `optional = false`는 "항상 있다"는 약속이에요. 약속이 깨진 데이터가 있으면 조회 결과가 달라질 수 있으니, DB의 `NOT NULL`과 함께 써요.

> [!note]- 더 깊이: 이용자의 키를 함께 쓰는 면허, 그리고 표를 나누는 이유
> 면허의 기본키로 이용자의 키를 그대로 쓰면(**공유 기본키**) 일대일이 표의 구조만으로 보장돼요.
>
> ```java src=Ch15StructureTest#one-to-one
> @Entity(name = "Rider") static class Rider {
>     @Id Long id;
>     // 외래키가 없는 쪽
>     @OneToOne(mappedBy = "rider", fetch = FetchType.LAZY) License license;
>     Rider() {}
>     Rider(Long id) { this.id = id; }
> }
> 
> @Entity(name = "License") static class License {
>     @Id Long id;   // 이용자의 id를 그대로 써요
>     @MapsId @OneToOne(fetch = FetchType.LAZY) @JoinColumn(name = "rider_id")
>     Rider rider;   // 기본키이면서 외래키
>     String number;
>     License() {}
>     License(Rider rider, String number) { this.rider = rider; this.number = number; }
> }
> ```
>
> 애초에 **왜 표를 나눴는지**도 물어보세요. 항상 함께 읽고 함께 저장한다면 한 표의 열로 두고 `@Embeddable`로 묶는 편이 간단해요. 나누는 이유는 보통 접근 권한이 다르거나, 거의 읽지 않는 큰 값이거나, 나중에 생기는 정보이기 때문이에요.

> [!quote]- 실행 기록 원본: 이용자 셋을 읽을 때의 SQL
> ```text out=15-one-to-one
> create table License (rider_id bigint not null, number varchar(255), primary key (rider_id)) engine=InnoDB
> create table Rider (id bigint not null, primary key (id)) engine=InnoDB
> alter table License add constraint FK8ruch1xkbdgu7vjwqfxufyq3j foreign key (rider_id) references Rider (id)
> 
> 이용자 3명만 읽었는데 SELECT 4번
>  1  select r1_0.id from Rider r1_0
>       → 읽은 행 3
>  2  select l1_0.rider_id,l1_0.number from License l1_0 where l1_0.rider_id=?
>       바인딩 1  → 읽은 행 1
>  3  select l1_0.rider_id,l1_0.number from License l1_0 where l1_0.rider_id=?
>       바인딩 2  → 읽은 행 1
>  4  select l1_0.rider_id,l1_0.number from License l1_0 where l1_0.rider_id=?
>       바인딩 3  → 읽은 행 0
>  5  [commit]
> 
> 반대로 면허 2건을 읽으면 SELECT 1번
> ```

#### 상속의 세 전략은 표의 모양이 달라요

이용권에 1회권과 월정기권이 있어요. 가격은 공통이고, 1회권에는 분, 월정기권에는 일수가 있어요.

![[jpa-15-4_세_전략의_표.svg]]

| | `SINGLE_TABLE` | `JOINED` | `TABLE_PER_CLASS` |
|---|---|---|---|
| 저장 | `INSERT` 1번 | **2번** | 1번 |
| 부모로 조회 | 한 표만 읽어요 | 자식 수만큼 `left join` | 자식 수만큼 `union all` |
| 자식 열의 `NOT NULL` | **걸 수 없어요** (다른 종류는 비어요) | 걸 수 있어요 | 걸 수 있어요 |
| 부모를 외래키로 가리키기 | 돼요 | 돼요 | **안 돼요** (부모 표가 없어요) |

`SINGLE_TABLE`에서 1회권의 `minutes`가 비어 있어도 DB는 막지 못해요. `CHECK (kind <> 'SinglePass' or minutes is not null)` 같은 제약을 따로 적어야 해요.

**코드: 전략은 한 줄로 바뀌어요**

```java src=Ch15StructureTest#inheritance
@Entity(name = "Pass") @Inheritance(strategy = InheritanceType.SINGLE_TABLE) @DiscriminatorColumn(name = "kind", length = 10)
static abstract class Pass { @Id Long id; int price; }
@Entity(name = "SinglePass") static class SinglePass extends Pass { Integer minutes; }
@Entity(name = "MonthPass") static class MonthPass extends Pass { Integer days; }
```

**정확히 말하면** `TABLE_PER_CLASS`는 표준에서 구현체가 선택으로 지원하는 전략이라 이식성도 떨어져요.

> [!quote]- 실행 기록 원본: 세 전략의 표와 조회 SQL
> ```text out=15-inheritance
> ■ SINGLE_TABLE
>   create table Pass (days integer, minutes integer, price integer not null, id bigint not null, kind varchar(10) not null check ((kind in ('SinglePass','MonthPass'))), primary key (id)) engine=InnoDB
>   저장: INSERT 1번
>   부모 타입으로 조회:
>  1  select p1_0.id,p1_0.kind,p1_0.price,p1_0.days,p1_0.minutes
>       from Pass p1_0
>       where p1_0.price>=0
>       → 읽은 행 1
>  2  [commit]
> 
> ■ JOINED
>   create table JMonth (days integer, id bigint not null, primary key (id)) engine=InnoDB
>   create table JPass (price integer not null, id bigint not null, primary key (id)) engine=InnoDB
>   create table JSingle (minutes integer, id bigint not null, primary key (id)) engine=InnoDB
>   저장: INSERT 2번
>   부모 타입으로 조회:
>  1  select j1_0.id,case when j1_2.id is not null then 1 when j1_1.id is not null then 2 end,j1_0.price,j1_1.days,j1_2.minutes
>       from JPass j1_0
>       left join JMonth j1_1 on j1_0.id=j1_1.id
>       left join JSingle j1_2 on j1_0.id=j1_2.id
>       where j1_0.price>=0
>       → 읽은 행 1
>  2  [commit]
> 
> ■ TABLE_PER_CLASS
>   create table TMonth (days integer, price integer not null, id bigint not null, primary key (id)) engine=InnoDB
>   create table TSingle (minutes integer, price integer not null, id bigint not null, primary key (id)) engine=InnoDB
>   저장: INSERT 1번
>   부모 타입으로 조회:
>  1  select t1_0.id,t1_0.clazz_,t1_0.price,t1_0.days,t1_0.minutes
>       from (select minutes, price, id, null as days, 1 as clazz_
>       from TSingle
>       union all select null as minutes, price, id, days, 2 as clazz_
>       from TMonth) t1_0
>       where t1_0.price>=0
>       → 읽은 행 1
>  2  [commit]
> ```

#### 종류가 바뀔 수 있으면 상속 대신 값으로 가져요

| 이런 상황이면 | 이렇게 | 이유 |
|---|---|---|
| 종류마다 규칙이 크게 다르고, 종류가 바뀌지 않는다 | 상속. 특별한 이유가 없으면 `SINGLE_TABLE`부터 | 조회가 한 표로 끝나요 |
| 자식마다 필수 열이 많고 DB로 지켜야 한다 | `JOINED` | 자식 표에 `NOT NULL`을 걸 수 있어요 |
| 종류가 바뀔 수 있다, 종류가 자주 늘어난다 | **enum과 합성** | 필드 하나만 바꿔요 |
| 공통 필드만 있다 | `@MappedSuperclass` | 부모의 표가 없고, 부모 타입으로 조회할 수도 없어요 |

**합성**은 이용권 하나에 `kind` enum과 규칙 객체를 두는 방식이에요. 월정기권 고객이 1회권으로 바꾸는 일이 생기면 차이가 드러나요. 상속은 저장된 엔티티의 **클래스를 바꿀 수 없어서** 지우고 새로 만들어야 해요.

> [!note]- 더 깊이: 필드만 물려주는 `@MappedSuperclass`
> 모든 엔티티에 생성 시각을 넣고 싶을 때처럼, "이용권의 한 종류"가 아니라 "공통 필드"일 때 써요.
>
> ```java src=Ch15StructureTest#mapped-superclass
> @MappedSuperclass static abstract class Audited {   // 표가 없어요. 필드만 물려줘요
>     Instant createdAt;
> }
> 
> @Entity(name = "Notice") static class Notice extends Audited { @Id Long id; }
> ```
>
> **부모 이름으로 조회한 결과**
>
> ```text out=15-mapped-superclass
> create table Notice (createdAt datetime(6), id bigint not null, primary key (id)) engine=InnoDB
> 부모 이름으로 조회: UnknownEntityException: Could not resolve root entity 'Audited'
> ```

#### 함께 바뀌어야 하는 것까지만 한 묶음으로 이어요

![[jpa-15-5_함께_바뀌는_묶음.svg]]

**집합체**(aggregate)는 함께 바뀌어야 규칙이 지켜지는 것들의 묶음이에요. 대여소 이름이 바뀌는 일과 대여가 시작되는 일은 따로 일어나니 한 묶음이 아니에요.

- 묶음 **안**은 연관과 cascade로 이어요.
- 묶음 **사이**는 키로 가리키거나, 읽기 편하도록 단방향 연관만 둬요.

이 구분은 JPA의 규칙이 아니라 설계 방법이에요. 묶음이 크면 한 번에 읽고 잠그는 범위가 커지고, 너무 작으면 규칙을 지킬 곳이 없어져요. 트랜잭션의 크기를 정하는 [[#^jpa-24|24장]]에서 다시 만나요.

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 일대일을 양방향으로 만들고 목록을 조회해요 | 이용자 100명이면 `SELECT`가 101번이에요. N+1([[#^jpa-21\|21장]])인데 `LAZY`로 고칠 수 없어요 | 외래키가 없는 쪽의 필드를 없애거나 조인으로 읽어요 |
| 다대다의 연결 표에 SQL로 `used_at`을 몰래 추가해요 | `List`의 전체 재작성이 그 값을 지워 버려요 | 연결 엔티티로 바꿔요 |
| 공통 필드 때문에 상속을 써요 | 가격이라는 필드가 같다고 "같은 것의 한 종류"는 아니에요 | `@MappedSuperclass`나 값 타입을 써요 |

#### 더 나은 선택

바꾸는 데는 비용이 있어요. 이미 데이터가 있는 `@ManyToMany`를 연결 엔티티로 바꾸려면 연결 표에 열을 추가하고, 겹친 행을 정리하고, 기본키를 만들어야 해요. 그래서 처음부터 이 질문을 해 보세요.

| "이 관계를 두고 나중에 언제, 누가, 얼마나를 물어볼까?" | 시작하는 모양 |
|---|---|
| 물어볼 것 같다 | **연결 엔티티** |
| "있다, 없다"만 알면 된다 | `Set`으로 만든 `@ManyToMany` |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: `JOINED` 전략에서 자식 타입(`JSingle`)으로만 조회하면 조인은 몇 번 나갈까요? 부모 타입으로 조회할 때와 비교해 보세요. [[#^ex-15|연습문제 15]] · [[#^sol-15|해설 15]]

**면접 질문**: "`@ManyToMany`를 실무에서 피하라고 하는 이유가 무엇인가요?"
- 꼬리 질문: 일대일 관계에서 `LAZY`가 동작하지 않는 경우는 언제인가요?
- 꼬리 질문: 상속 매핑 전략 세 가지를 비교하고 하나를 골라 보세요.
- 답과 채점 기준: [[#^iv-15|면접 질문 15]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 관계에 속성이 생기면 연결 엔티티로 바꿔요.
2. 외래키가 없는 쪽의 일대일은 `LAZY`여도 바로 조회해요.
3. 종류가 바뀔 수 있거나 공통 필드뿐이라면 상속 대신 합성이나 `@MappedSuperclass`를 써요.

**다음 장으로 넘어갈 기준**: 새 요구사항 하나를 받아 "선"으로 둘지 "상자"로 만들지 이유를 들어 정할 수 있으면 4부를 마쳐도 돼요.

#### 출처

- 상속 전략과 지원 범위: [Jakarta Persistence 3.2 명세 2.14절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a966), `@MappedSuperclass`는 [2.13.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#mapped-superclasses)
- 양방향 일대일의 지연 로딩: [Hibernate 7.4 사용자 안내서 3.8.3](https://docs.hibernate.org/orm/7.4/userguide/html_single/#associations-one-to-one-bidirectional-lazy)
- 연결 엔티티: [같은 안내서 3.8.4](https://docs.hibernate.org/orm/7.4/userguide/html_single/#associations-many-to-many-bidirectional-with-link-entity)
- 직접 실행: `Ch15StructureTest` 4개 테스트

---

---

## 5부. 조회를 설계하는 도구 ^top-5



> [!abstract] 5부에서 할 수 있게 되는 일
> 지금까지는 키로 하나를 찾아 바꿨어요. 실무의 대부분은 "조건에 맞는 것들을 보여 주세요"예요. 객체로 묻는 언어인 JPQL, 메서드 이름으로 묻는 Spring Data JPA, 필요한 값만 꺼내는 프로젝션, 조건을 조립하는 도구를 차례로 써 보고 **언제 무엇을 고를지** 정해요.
>
> 먼저 알아야 할 것: SQL의 `join`과 `group by`, [[#^jpa-13|13장]]의 복합 외래키

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-16\|16장]] | JPQL에는 왜 테이블명 대신 엔티티명이 나올까? | JPQL을 읽고 나갈 조인을 예측해요 |
| [[#^jpa-17\|17장]] | Spring Data JPA가 메서드 이름에서 만드는 쿼리는? | 이름, `@Query`, 직접 구현 중 하나를 골라요 |
| [[#^jpa-18\|18장]] | 응답에 세 필드만 필요한데 엔티티를 모두 읽어야 할까? | 바꿀 때와 보여 줄 때의 조회를 나눠요 |
| [[#^jpa-19\|19장]] | 선택 검색 조건이 다섯 개로 늘어나면? | 조건을 안전하게 조립하고 지역 필터를 지켜요 |

---

### 16장. JPQL에는 왜 테이블명 대신 엔티티명이 나올까? ^jpa-16

#### 먼저 답부터

**JPQL은 표가 아니라 엔티티 클래스에 묻는 언어예요. Hibernate가 매핑을 보고 우리 DB에 맞는 SQL로 옮겨요.**

![[jpa-16-1_매핑이_통역해요.svg]]

- `Rental`은 **클래스 이름**, `r.riderId`는 **필드 이름**이에요.
- 점으로 연관을 건너가면 안쪽 조인이 되어 **짝이 없는 행이 사라져요**.
- `NULL`은 **`is null`로** 찾고, 더할 것이 없는 `sum`은 `null`이에요.

#### 어떤 일이 있었나요

> `select r from Rental r`라고 썼더니 돼요. 표 이름은 `rental`인데 대문자 `Rental`이에요. **DB가 대소문자를 구분하지 않아서** 되는 걸까요?

이 장을 마치면 JPQL의 경로를 보고 어떤 조인이 생길지, 행이 사라지지 않을지 예측할 수 있어요.

먼저 알면 좋은 것: 연관을 매핑하면 조인 조건이 정해져요([[#^jpa-13|13장]])

#### 눈으로 따라가기: 점 하나를 더 찍었더니 자전거가 사라졌어요

##### 실행 직전: 세 문장은 각각 몇 행일까요?

자전거 두 대가 있어요. 한 대는 정문 거치대에, 다른 한 대는 거치대 없이 길에 있어요(`rack`이 `null`).

**코드: 키까지만, 이름까지, 조인을 직접**

```java src=Ch16PathTest#paths
// 키까지만
String onlyKey = "select c.id, c.rack.id from Cycle c order by c.id";
// 이름까지
String implicit = "select c.id, c.rack.name from Cycle c order by c.id";
// 조인을 직접 써요
String explicit = "select c.id, k.name from Cycle c left join c.rack k "
        + "order by c.id";
```

##### 실행 직후: 이름을 고른 문장에서 한 대가 빠졌어요

![[jpa-16-2_점_하나를_더_찍으면.svg]]

- `c.rack.id`는 외래키 열만 보면 되니 **조인이 없어요.**
- `c.rack.name`은 거치대 표를 봐야 해서 조인이 생겨요. 그런데 안쪽 조인(`join`)이라 짝이 없는 자전거가 빠져요.

점으로 건너가서 생기는 조인을 **암묵적 조인**이라고 해요. 행이 사라지는 것도, SQL이 무거워지는 것도 문장에 드러나지 않아요. **두 엔티티가 나오면 조인을 직접 쓰는 것을** 습관으로 삼으세요.

> [!quote]- 실행 기록 원본: 세 문장이 만든 SQL
> ```text out=16-path
> 키까지만 결과 2행
>  1  select c1_0.id,c1_0.rack_id from Cycle c1_0 order by c1_0.id
>       → 읽은 행 2
>  2  [commit]
> 
> 이름까지 결과 1행
>  1  select c1_0.id,r1_0.name
>       from Cycle c1_0
>       join Rack r1_0 on r1_0.id=c1_0.rack_id
>       order by c1_0.id
>       → 읽은 행 1
>  2  [commit]
> 
> 조인을 직접 씀 결과 2행
>  1  select c1_0.id,r1_0.name
>       from Cycle c1_0
>       left join Rack r1_0 on r1_0.id=c1_0.rack_id
>       order by c1_0.id
>       → 읽은 행 2
>  2  [commit]
> ```

#### JPQL은 엔티티의 이름으로 물어요

| | JPQL | HQL | SQL |
|---|---|---|---|
| 누가 정했나 | Jakarta Persistence 표준 | Hibernate. JPQL을 포함하고 기능을 더해요 | SQL 표준과 각 DB |
| 무엇에 묻나 | 엔티티와 필드 | 엔티티와 필드 | 표와 열 |
| 결과 | 엔티티나 값 | 같음 | 행과 열 |
| DB를 바꾸면 | 대개 그대로 | 대개 그대로 | 고칠 곳이 생길 수 있어요 |

**코드: 엔티티와 필드 이름으로 쓴 조회**

```java src=Ch16JpqlTest#translate
List<String> riders = em.createQuery("""
        select r.riderId from Rental r
        where r.id.tenantId = :tenantId and r.feeKrw >= :fee
        order by r.id.rentalId""", String.class)
        .setParameter("tenantId", "A").setParameter("fee", 1000)
        .getResultList();
```

표 이름(`rental`)이나 열 이름(`rider_id`)으로 쓰면 **SQL이 나가기도 전에** 실패해요. DB에 `rental`이라는 표가 있는지와 상관없이, `rental`이라는 엔티티가 없기 때문이에요. 표준에 따르면 엔티티 이름은 대소문자를 구분해요.

`:tenantId`처럼 콜론을 붙인 자리는 **파라미터**예요. 값이 문장에 붙지 않고 따로 전달되니, 사용자가 `' or '1'='1` 같은 글자를 넣어도 그냥 글자로 비교돼요. JPQL이라도 문자열을 `+`로 이어 붙이면 이 보호가 사라져요.

> [!quote]- 실행 기록 원본: 만들어진 SQL과 잘못된 이름의 오류
> ```text out=16-translate
> 결과: [U1, U2]
>  1  select r1_0.rider_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.fee_krw>=?
>       order by r1_0.rental_id
>       바인딩 A | 1000  → 읽은 행 2
> 
> 표 이름으로 쓰면: UnknownEntityException: Could not resolve root entity 'rental'
> 열 이름으로 쓰면: PathElementException: Could not resolve attribute 'rider_id' of 'pebble.rental.Rental'
> ```

#### `NULL`은 등호로 찾을 수 없어요

![[jpa-16-3_비어_있는_요금을_세면.svg]]

SQL에서 `NULL`은 "모르는 값"이라 무엇과 비교해도 참이 아니에요. `r.feeKrw = :fee`에 `null`을 넘기면 **0건**이고, `is null`로 물으면 1건이에요. 선택 조건에 `null`을 그대로 넘기는 코드가 이렇게 조용히 0건이 돼요.

`count(r)`은 행을 세고 `count(r.feeKrw)`는 값이 있는 것만 세요. `sum`과 `avg`는 더할 값이 없으면 0이 아니라 `null`이에요. 표준이 정한 동작이고, 받는 쪽이 `long`이면 여기서 터져요.

> [!quote]- 실행 기록 원본: `NULL`로 찾기와 집계
> ```java src=Ch16JpqlTest#null
> Long equalsNull = em.createQuery("select count(r) from Rental r "
>         + "where r.feeKrw = :fee", Long.class)
>         .setParameter("fee", null).getSingleResult();
> Long isNull = em.createQuery("select count(r) from Rental r "
>         + "where r.feeKrw is null", Long.class).getSingleResult();
> Object[] totals = em.createQuery("""
>         select count(r), count(r.feeKrw), sum(r.feeKrw), avg(r.feeKrw)
>         from Rental r where r.id.tenantId = 'A' and r.stationId = :station""",
>                 Object[].class)
>         .setParameter("station", "S3").getSingleResult();
> ```
>
> **결과**
>
> ```text out=16-null
> fee = null로 찾기: 0건, fee is null로 찾기: 1건
> 요금이 전부 NULL인 S3: count(r)=1, count(fee)=0, sum=null, avg=null
> 값의 타입: count=Long
> ```

#### 묶기 전에 거르는 것과 묶은 뒤에 거르는 것은 달라요

![[jpa-16-4_거르는_때가_달라요.svg]]

**코드: 반납이 2건 이상인 대여소**

```java src=Ch16JpqlTest#group
List<Object[]> busy = em.createQuery("""
        select r.stationId, count(r), sum(r.feeKrw)
        from Rental r
        where r.id.tenantId = 'A' and r.rideState = CLOSED
        group by r.stationId
        having count(r) >= 2
        order by r.stationId""", Object[].class).getResultList();
```

#### 없는 것은 `not exists`로 찾아요

**코드: 성공한 결제가 한 번도 없는 반납**

```java src=Ch16JpqlTest#not-exists
List<String> neverPaid = em.createQuery("""
        select r.id.rentalId from Rental r
        where r.id.tenantId = 'A' and r.rideState = CLOSED
          and not exists (select 1 from PaymentAttempt p
                          where p.rental = r and p.payState = :paid)
        order by r.id.rentalId""",
                String.class).setParameter("paid", PayState.CAPTURED)
                .getResultList();
```

| 물어본 것 | 결과 |
|---|---|
| 성공한 결제가 없는 반납 | R01, **R05**, R07 |
| 결제 시도 자체가 없는 대여 (`r.attempts is empty`) | R01, R05, R06, R07 |

R05는 0원 반납이라 결제가 없는 것이 정상이에요. "결제가 없다"와 "돈을 덜 냈다"는 다른 질문이에요. **쿼리가 맞아도 질문이 틀리면 답이 틀려요.**

**정확히 말하면** `is empty`는 목록이 비었는지 묻는 표준 문법이에요. SQL에서는 `not exists`로 바뀌고, 조건에 지역까지 들어갔어요.

> [!quote]- 실행 기록 원본: 묶은 결과와 없는 것을 찾은 결과
> ```text out=16-group
> 반납 2건 이상: [S1, 4, 3600]
> 반납 2건 이상: [S2, 2, 500]
> 성공한 결제가 없는 반납: [R01, R05, R07]
> 결제 시도 자체가 없는 대여(is empty): [R01, R05, R06, R07]
>  1  select r1_0.rental_id
>       from rental r1_0
>       where r1_0.tenant_id='A' and not exists(select 1
>       from payment_attempt a1_0
>       where r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id)
>       order by r1_0.rental_id
>       → 읽은 행 4
> ```

#### 하나를 달라고 했는데 여럿이면 언제나 예외예요

| 메서드 | 0건 | 1건 | 2건 이상 |
|---|---|---|---|
| `getResultList` | 빈 목록 | 목록 | 목록 |
| `getSingleResult` | `NoResultException` | 값 | `NonUniqueResultException` |
| `getSingleResultOrNull` (3.2) | **`null`** | 값 | `NonUniqueResultException` |

`getSingleResultOrNull`은 Jakarta Persistence 3.2에서 새로 생겼어요. 없는 것이 정상인 조회라면 예외를 잡는 코드보다 깔끔해요. "하나여야 하는데 둘"은 데이터가 잘못됐다는 신호라서, 조용히 첫 번째를 고르지 않아요.

> [!quote]- 실행 기록 원본: 0건, 1건, 4건일 때
> ```text out=16-single
> U9의 대여 0건
>   getSingleResult      : NoResultException: No result found for query [select r from Rental r where r.id.tenantId = 'A' and r.riderId = :rider]
>   getSingleResultOrNull: null
> U2의 대여 1건
>   getSingleResult      : A/R03
>   getSingleResultOrNull: A/R03
> U1의 대여 4건
>   getSingleResult      : NonUniqueResultException: Query did not return a unique result: 4 results were returned
>   getSingleResultOrNull: NonUniqueResultException: Query did not return a unique result: 4 results were returned
> ```

#### Hibernate는 표준보다 많은 문법을 받아 줘요

표준만 허용하는 엄격 모드(`hibernate.jpa.compliance.query`)로 비교했어요.

| 문법 | 엄격 모드 | 표준인가 |
|---|---|---|
| `union`, `id()`, 엔티티끼리의 `on` 조인 | 통과 | 3.2에서 표준이 됐거나 표준 문법에 있어요 |
| `limit` | **거절** | 없어요. 표준에서는 `setMaxResults`를 써요 |
| 집계에 붙인 `filter (where …)` | **통과** | 없어요. Hibernate 문법이에요 |

엄격 모드가 모든 비표준 문법을 잡아 주지는 않아요. 표준인지 확인하려면 명세를 봐야 해요. 비표준을 쓰는 것이 나쁜 것은 아니지만, **알고 쓰는 것과** 모르고 쓰는 것은 달라요.

> [!quote]- 실행 기록 원본: 다섯 문법을 두 모드로 해석한 결과
> ```java src=Ch16PathTest#dialects
> Map<String, String> queries = new java.util.LinkedHashMap<>();
> queries.put("limit", "select c.id from Cycle c order by c.id limit 1");
> queries.put("filter", "select count(c) filter (where c.id > 1) from Cycle c");
> queries.put("엔티티끼리 on 조인",
>         "select c.id from Cycle c join Rack k on k.id = c.id");
> queries.put("union", "select c.id from Cycle c union select k.id from Rack k");
> queries.put("id(c)", "select id(c) from Cycle c");
> ```
>
> **결과**
>
> ```text out=16-standard
> limit: 기본 모드 통과, 엄격 모드 거절(StrictJpaComplianceViolation: Strict JPA query language compliance was violated: use of LIMIT/OFFSET clause)
> filter: 기본 모드 통과, 엄격 모드 통과
> 엔티티끼리 on 조인: 기본 모드 통과, 엄격 모드 통과
> union: 기본 모드 통과, 엄격 모드 통과
> id(c): 기본 모드 통과, 엄격 모드 통과
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `"… where r.riderId = '" + rider + "'"`로 문자열을 이어 붙여요 | 남의 대여까지 읽힐 수 있어요 | 파라미터(`:rider`)로 넘겨요 |
| `p.rental.station.nameKo`처럼 점을 길게 이어요 | 조인 두 번이고, 어디서 행이 빠지는지 보이지 않아요 | 조인을 직접 써요 |
| `not in (서브쿼리)`로 없는 것을 찾아요 | 서브쿼리 결과에 `null`이 하나라도 있으면 전체가 0건이 돼요 | `not exists`를 써요 |

#### 더 나은 선택

| 하려는 일 | 권하는 방법 |
|---|---|
| 엔티티와 연관을 조건으로 찾기 | JPQL, 조인은 직접 쓰기 |
| DB만의 기능(윈도 함수, 힌트, 재귀) | 먼저 HQL이 지원하는지 보고, 아니면 네이티브 SQL |
| 복잡한 집계 보고서 | SQL을 먼저 완성하고, JPQL로 옮길지 판단해요([[#^jpa-32\|32장]]) |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 거치대 이름까지 고른 문장에서 `select`에는 `c.id`만 남기고 `order by c.id`를 `order by c.rack.name`으로 바꾸면 몇 행이 나올까요? [[#^ex-16|연습문제 16]] · [[#^sol-16|해설 16]]

**면접 질문**: "JPQL과 SQL은 무엇이 다른가요?"
- 꼬리 질문: 암묵적 조인을 피하라는 이유는 무엇인가요?
- 꼬리 질문: 결과가 없을 때 `sum`은 무엇을 돌려주나요?
- 답과 채점 기준: [[#^iv-16|면접 질문 16]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. JPQL은 엔티티와 필드의 이름으로 묻고, Hibernate가 SQL로 옮겨요.
2. 점으로 연관을 건너가면 안쪽 조인이 되어 짝이 없는 행이 사라져요.
3. `NULL`은 `is null`로 찾고, 더할 것이 없는 `sum`은 `null`이에요.

**다음 장으로 넘어갈 기준**: JPQL 한 문장을 보고 조인 수와, 빠질 수 있는 행을 말할 수 있으면 돼요.

#### 출처

- 엔티티 이름과 경로 표현식: [Jakarta Persistence 3.2 명세 4.3.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#naming), [4.4.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a4792), 조인은 [4.4.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#joins)
- 집계의 타입과 NULL: [같은 명세 4.9.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5538)
- 3.2에 추가된 문법: [같은 명세 부록 A.1](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#revision-history)
- 직접 실행: `Ch16JpqlTest` 4개, `Ch16PathTest` 2개 테스트. 엄격 모드의 판정은 Hibernate 7.4.15에서 관찰한 결과예요

---

### 17장. Spring Data JPA가 메서드 이름에서 만드는 쿼리는? ^jpa-17

#### 먼저 답부터

**Spring Data JPA가 시작할 때 메서드 이름을 단어로 쪼개서 쿼리를 만들어 둬요.**

![[jpa-17-1_이름이_조건이_돼요.svg]]

- 저장소 인터페이스의 자리에는 Spring이 만든 **프록시**가 있어요.
- 이름의 오타는 시작할 때, **네이티브 SQL의 오타는 부를 때** 드러나요.
- 이름이 읽기 어려워지면 `@Query`로, 가공이 필요하면 직접 구현으로 옮겨요.

#### 어떤 일이 있었나요

> 인터페이스에 `findByRiderId`라고 **이름만 적었는데 조회가 돼요**. 구현한 사람이 아무도 없는데요. 이름을 `findByRiderrId`로 잘못 적으면 언제 알게 될까요?

이 장을 마치면 메서드 이름에서 나갈 SQL을 예측하고, 이름, `@Query`, 직접 구현 중 하나를 이유를 들어 고를 수 있어요.

먼저 알면 좋은 것: JPQL이 SQL로 옮겨지는 과정([[#^jpa-16|16장]])

#### 눈으로 따라가기: 이름이 곧 SQL이에요

##### 실행 직전: `SELECT`는 몇 번, 조인은 어느 줄에 있을까요?

**코드: 이름만 적은 저장소 메서드**

```java src=RentalRepository#derived
List<Rental> findByIdTenantIdAndStationIdAndRideState(String tenantId,
        String stationId, RideState rideState);

long countByIdTenantIdAndStationId(String tenantId, String stationId);

boolean existsByIdTenantIdAndRiderIdAndRideState(String tenantId, String riderId,
        RideState rideState);

List<Rental> findTop2ByIdTenantIdOrderByStartedUtcDescIdRentalIdDesc(String tenantId);

// 연관을 건너가요
List<Rental> findByIdTenantIdAndStationNameKo(String tenantId, String stationName);
```

##### 실행 직후: 메서드 하나가 `SELECT` 하나가 됐어요

| 이름의 뜻 | 나간 `SELECT` | 눈여겨볼 곳 |
|---|---|---|
| A 지역 S1의 반납한 대여 | 1번, 4행 | 조건 세 개가 이름의 순서대로 |
| A 지역 S1의 대여 수 | 1번 | `count(*)` |
| U4가 타는 중인 대여가 있나 | 1번 | **`limit 1`**. 전체를 세지 않고 하나만 찾아봐요 |
| A 지역의 최근 대여 2건 | 1번, 2행 | `order by`와 `limit 2` |
| 대여소 이름이 "도서관"인 대여 | 1번, 2행 | **`join station`**. 조건에 지역도 들어가요 |

> [!quote]- 실행 기록 원본: 다섯 메서드를 부른 코드와 SQL
> ```java src=Ch17DerivedTest#calls
> List<Rental> closed = rentals.findByIdTenantIdAndStationIdAndRideState("A",
>         "S1", RideState.CLOSED);
> long count = rentals.countByIdTenantIdAndStationId("A", "S1");
> boolean riding = rentals.existsByIdTenantIdAndRiderIdAndRideState("A", "U4",
>         RideState.OPEN);
> List<Rental> latest = rentals.findTop2ByIdTenantIdOrderByStartedUtcDescIdRentalIdDesc("A");
> List<Rental> byName = rentals.findByIdTenantIdAndStationNameKo("A", "도서관");
> ```
>
> **결과**
>
> ```text out=17-derived
> 저장소 객체의 실제 클래스: $ProxyN
> 프록시 뒤의 구현 클래스:   SimpleJpaRepository
> 
> find 4건, count 4, exists true, 최근 2건 [R07, R05], 도서관 2건
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.station_id=? and r1_0.ride_state=?
>       바인딩 A | S1 | CLOSED  → 읽은 행 4
>  2  select count(*) from rental r1_0 where r1_0.tenant_id=? and r1_0.station_id=?
>       바인딩 A | S1  → 읽은 행 1
>  3  select r1_0.rental_id,r1_0.tenant_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.rider_id=? and r1_0.ride_state=?
>       limit ?
>       바인딩 A | U4 | OPEN | 1  → 읽은 행 1
>  4  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id=?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 A | 2  → 읽은 행 2
>  5  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id=? and s1_0.name_ko=?
>       바인딩 A | 도서관  → 읽은 행 2
> ```

#### 점이 없는 이름은 오른쪽부터 끊어 봐요

![[jpa-17-2_어디서_끊을까.svg]]

그래서 필드가 겹치면 원하지 않은 쪽을 고를 수 있어요. 돌멩이 서비스의 `Rental`에는 `stationId`(문자열 필드)와 `station`(연관)이 둘 다 있어요. `findByStationId`는 언제나 **문자열 필드**를 골라요. 연관의 `id`를 뜻했다면 `findByStation_Id`처럼 **밑줄로 자리를 정해** 줘요.

| 앞부분 | 하는 일 |
|---|---|
| `find…By`, `get…By`, `read…By` | 조회. `find`와 `By` 사이의 말은 대부분 무시돼요 |
| `count…By` | 건수 |
| `exists…By` | 있는지 |
| `delete…By`, `remove…By` | 삭제. **읽어서 하나씩** 지워요 |
| `findTop2By`, `findFirstBy` | 앞에서 몇 건 |

#### 인터페이스 뒤에는 프록시가 있어요

![[jpa-17-3_저장소_뒤에_있는_것.svg]]

Spring이 실행 중에 만든 대리 객체(**프록시**)가 인터페이스 자리에 있어요. 어느 길이든 끝은 `EntityManager`예요. Spring Data JPA는 JPA를 대신하지 않아요. **JPA를 부르는 코드를 대신 써 줄 뿐이에요.**

#### 네이티브 SQL의 오타는 부를 때까지 몰라요

![[jpa-17-4_오타가_드러나는_때.svg]]

메서드 이름은 엔티티의 필드와 대조하고, JPQL은 시작하면서 만들어 봐요. `@Query(nativeQuery = true)`로 쓴 네이티브 SQL은 DB에 물어보기 전에는 맞는지 몰라요. 그래서 **그 메서드를 부르는 테스트가 반드시** 있어야 해요. 시작에 성공했다고 안심할 수 없어요.

> [!quote]- 실행 기록 원본: 세 곳에 낸 오타의 오류
> ```text out=17-typos
> 메서드 이름의 오타: 저장소를 만들 때 실패 (No property 'citty' found for type 'Stop'; Did you mean 'city')
> JPQL의 오타       : 저장소를 만들 때 실패 (Could not resolve attribute 'citty' of 'Stop')
> 네이티브 SQL의 오타: 메서드를 부를 때 실패 (Unknown column 'citty' in 'where clause')
> ```

#### 조건이 길어지면 `@Query`, 결과를 가공하면 직접 구현이에요

**코드: 뜻이 있는 이름에 문장으로 쓴 쿼리**

```java src=RentalRepository#query
@Query("""
        select r from Rental r
        where r.id.tenantId = :tenantId
          and r.rideState = CLOSED
          and r.startedUtc >= :from and r.startedUtc < :until
        """)
List<Rental> findClosedIn(@Param("tenantId") String tenantId,
        @Param("from") Instant from,
                          @Param("until") Instant until, Sort sort);
```

`:from`은 `@Param("from")`과 연결돼요.

결과를 `Map`으로 바꾸거나, 여러 쿼리를 합치거나, JDBC를 섞고 싶을 때는 **조각 인터페이스**를 만들고 `Impl`을 붙인 클래스에 구현해요. 부르는 쪽은 차이를 몰라요. 결과로 나온 S1의 2,000원과 S2의 500원은 이 교재가 끝까지 맞춰 갈 정답의 일부예요.

**정확히 말하면** `CLOSED`처럼 enum 상수의 이름만 써도 Hibernate는 비교하는 필드의 타입을 보고 알아들어요. 표준 문법은 `pebble.rental.RideState.CLOSED`처럼 전체 이름이에요.

> [!note]- 더 깊이: 조각 인터페이스로 직접 구현하기
> ```java src=RentalBilling#fragment
> /** 메서드 이름이나 @Query로는 만들기 어려운 조회를 담는 조각이에요. */
> public interface RentalBilling {
> 
>     /** 기간 안에 시작해 반납까지 끝난 대여의 청구액을 출발 대여소별로 더해요. */
>     Map<StationId, Long> billedByStation(String tenantId, Instant from, Instant until);
> }
> ```
>
> **구현 클래스**
>
> ```java src=RentalBillingImpl#fragment-impl
> /** 이름 끝의 Impl을 보고 Spring Data가 찾아서 저장소에 끼워 넣어요. */
> class RentalBillingImpl implements RentalBilling {
> 
>     private final EntityManager em;
> 
>     RentalBillingImpl(EntityManager em) { this.em = em; }
> 
>     @Override
>     public Map<StationId, Long> billedByStation(String tenantId, Instant from,
>             Instant until) {
>         Map<StationId, Long> billed = new LinkedHashMap<>();
>         em.createQuery("""
>                         select r.stationId as stationId, sum(r.feeKrw) as billed
>                         from Rental r
>                         where r.id.tenantId = :tenantId and r.rideState = CLOSED
>                           and r.startedUtc >= :from and r.startedUtc < :until
>                         group by r.stationId order by r.stationId""", Tuple.class)
>                 .setParameter("tenantId", tenantId).setParameter("from", from)
>                 .setParameter("until", until)
>                 .getResultList()
>                 .forEach(t ->
>                         billed.put(new StationId(tenantId,
>                                 t.get("stationId", String.class)),
>                                 t.get("billed", Long.class)));
>         return billed;
>     }
> }
> ```
>
> **부르는 쪽**
>
> ```java src=Ch17DerivedTest#use
> List<Rental> closed = rentals.findClosedIn("A", FROM, UNTIL,
>         Sort.by("startedUtc", "id.rentalId"));
> var billed = rentals.billedByStation("A", FROM, UNTIL);
> ```
>
> **결과**
>
> ```text out=17-fragment
> 5월 18일(한국)에 시작해 반납한 대여: [R02, R03, R04, R05]
> 대여소별 청구액: {A/S1=2000, A/S2=500}
> ```

> [!note]- 더 깊이: 엔티티에 붙여 두는 명명 쿼리
> 저장소 메서드 이름이 `엔티티이름.메서드이름`과 같으면 그 쿼리를 써요.
>
> ```java src=Ch17RepositoryTest#named
> @Entity(name = "Stop")
> @NamedQuery(name = "Stop.inCity",
>         query = "select s from Stop s where s.city = ?1 order by s.id")
> static class Stop {
> ```
>
> 쿼리가 엔티티 클래스에 쌓여서 요즘은 `@Query`를 더 많이 써요. 알아 둘 이유는 하나예요. **메서드 이름과 명명 쿼리의 이름이 우연히 같으면, 이름을 쪼개지 않고 명명 쿼리를 실행해요.**

#### `deleteBy`는 한 문장이 아니라 읽고 하나씩 지워요

![[jpa-17-5_읽고_하나씩_지워요.svg]]

생명주기 콜백과 cascade를 지키기 위해서예요. 만 건을 지울 때는 벌크 삭제가 맞아요([[#^jpa-27|27장]]).

반환 타입과 정렬에도 정해진 동작이 있어요.

| 상황 | 결과 |
|---|---|
| 0건, 반환 타입이 엔티티 | **`null`** |
| 0건, 반환 타입이 `Optional` | 빈 `Optional` |
| 하나를 받는 메서드인데 2건 | 예외. Spring의 저장소 빈에서는 `IncorrectResultSizeDataAccessException` |
| `Sort.by("name")` | 속성 이름을 확인해 줘요 |
| `Sort.by("length(name)")` | **거절** |
| `JpaSort.unsafe("length(name)")` | 허용. 사용자가 보낸 문자열을 여기에 넣으면 안 돼요 |

> [!quote]- 실행 기록 원본: 반환 타입, 정렬, 삭제
> ```java src=Ch17RepositoryTest#repository
> interface Stops extends JpaRepository<Stop, Long> {
>     List<Stop> inCity(String city);   // 이름이 같은 명명 쿼리를 써요
> 
>     Stop findByName(String name);  // 0건이면 null
>     Optional<Stop> findOneByName(String name);   // 0건이면 빈 Optional
> 
>     long deleteByCity(String city);   // 읽어서 한 건씩 지워요
> 
>     @Query("select s from Stop s where s.city = ?1")
>     List<Stop> sortedIn(String city, Sort sort);
> }
> ```
>
> **정렬을 부른 코드**
>
> ```java src=Ch17RepositoryTest#sort
> stops.sortedIn("가람", Sort.by("name"));   // 속성 이름은 확인해 줘요
> try { stops.sortedIn("가람", Sort.by("length(name)")); }
> catch (RuntimeException e) {
> }
> // 위험을 알고 허용
> List<Stop> byLength = stops.sortedIn("가람",
>         JpaSort.unsafe("length(name)"));
> ```
>
> **결과**
>
> ```text out=17-behaviours
> 명명 쿼리 inCity: [정문, 도서관]
> 0건: findByName = null, findOneByName = Optional.empty
> 2건: NonUniqueResultException
> 정렬에 함수를 넣으면: InvalidDataAccessApiUsageException
> JpaSort.unsafe로 허용: [정문, 도서관]
> 
> deleteByCity가 지운 수: 2
>  1  select s1_0.id,s1_0.city,s1_0.name from Stop s1_0 where s1_0.city=?
>       바인딩 가람  → 읽은 행 2
>  2  delete from Stop where id=?
>       바인딩 1  → 바뀐 행 1
>  3  delete from Stop where id=?
>       바인딩 2  → 바뀐 행 1
>  4  [commit]
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `findBy…AndRideStateAnd…GreaterThanEqual…`처럼 이름이 문장이 돼요 | 무슨 조회인지 읽을 수 없고, 필드 이름을 바꾸면 부르는 코드까지 바뀌어요 | `findClosedIn(tenant, from, until, sort)`처럼 뜻이 있는 이름에 `@Query`를 써요 |
| `findByRiderId("U1")`로 지역을 빠뜨려요 | 컴파일도 되고 테스트도 통과해요. 두 지역에 모두 U1이 있을 때만 문제가 보여요 | 지역을 빠뜨릴 수 없는 구조를 만들어요([[#^jpa-19\|19장]]) |
| `findById`, `existsById`, `deleteById`가 내 `id` 필드를 볼 거라고 믿어요 | 필드 이름과 상관없이 언제나 **식별자**를 뜻해요 | 식별자가 아닌 필드에 `id`라는 이름을 쓰지 않아요 |

#### 더 나은 선택

| 조회 | 선택 | 바꿀 때 |
|---|---|---|
| 조건 한두 개, 고정 | 메서드 이름 | 이름이 한눈에 안 읽히면 |
| 조건 고정, 조인이나 집계 | `@Query` | DB 전용 문법이 필요하면 |
| 결과를 가공, 여러 쿼리 | 직접 구현 조각 | 조각이 커지면 별도 클래스로 |
| 조건이 있다가 없다가 | 조건을 조립하는 도구([[#^jpa-19\|19장]]) | |

저장소를 꼭 써야 하는 것도 아니에요. 화면 하나를 위한 복잡한 조회는 `EntityManager`나 `JdbcClient`를 쓰는 평범한 클래스로 두는 편이 찾기 쉬워요.

#### 스스로 확인하기

**직접 바꿔 볼 과제**: `findByStationId`와 `findByStation_Id`를 추가하고, 각각 받아야 하는 파라미터 타입과 나가는 SQL을 비교해 보세요. [[#^ex-17|연습문제 17]] · [[#^sol-17|해설 17]]

**면접 질문**: "인터페이스만 만들었는데 저장소가 동작하는 원리를 설명해 주세요."
- 꼬리 질문: 메서드 이름 쿼리, `@Query`, 직접 구현을 어떤 기준으로 나누시나요?
- 꼬리 질문: `deleteByXxx`가 느린 이유는 무엇인가요?
- 답과 채점 기준: [[#^iv-17|면접 질문 17]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 저장소는 프록시이고, 메서드 이름은 시작할 때 쿼리로 바뀌어요.
2. 네이티브 SQL의 오타는 부를 때까지 드러나지 않아요.
3. 이름이 읽기 어려워지면 `@Query`로, 가공이 필요하면 직접 구현으로 옮겨요.

**다음 장으로 넘어갈 기준**: 저장소 메서드 다섯 개를 보고 SQL의 조건과 조인을 적을 수 있으면 돼요.

#### 출처

- 이름을 쪼개는 규칙과 예약된 이름: [Spring Data JPA 4.1 참고 문서 Query Methods](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/query-methods.html), [Defining Query Methods](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/query-methods-details.html)
- 사용자 정의 조각: [Custom Repository Implementations](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/custom-implementations.html)
- 직접 실행: `Ch17DerivedTest` 2개, `Ch17RepositoryTest` 2개 테스트

---

### 18장. 응답에 세 필드만 필요한데 엔티티를 모두 읽어야 할까? ^jpa-18

#### 먼저 답부터

**바꿀 것이면 엔티티로, 보여 주기만 할 것이면 필요한 값만 읽어요.**

![[jpa-18-1_지켜볼_것인가.svg]]

- 엔티티를 읽는 비용은 **변경을 지켜보는 비용**이에요. 바꾸지 않으면 값만 치러요.
- 생성자가 안 맞으면 쿼리를 만들 때, **`NULL`이 안 맞으면 실행할 때** 실패해요.
- 중첩 프로젝션과 열린 프로젝션은 **열을 줄여 주지 않아요**.

#### 어떤 일이 있었나요

> 대여 목록 화면에는 대여 번호, 대여소 이름, 요금만 나와요. 그런데 **SQL은 열 개의 열을 읽고**, 메모리에는 고칠 일도 없는 엔티티가 가득해요. 세 개만 읽을 수는 없을까요?

이 장을 마치면 같은 값을 여섯 가지 방법으로 읽고, 매핑이 실패하는 지점과 합계의 타입을 예측할 수 있어요.

먼저 알면 좋은 것: 스냅샷과 변경 감지([[#^jpa-06|06장]])

#### 눈으로 따라가기: 엔티티만 열 개를 읽고 열 개를 관리해요

필요한 값만 골라 읽는 것을 **프로젝션(projection)이라고** 불러요. 표에서 원하는 열만 비춰 본다는 뜻이에요.

##### 실행 직전: 열과 엔티티는 몇 개일까요?

A 지역의 대여는 일곱 건, 출발 대여소는 세 곳이에요. 같은 목록을 여섯 가지 방법으로 읽어요.

**코드: 필요한 세 값만 담는 record**

```java src=Ch18ProjectionTest#dto-one
// 요금이 없으면 null
public record FeeRow(String rentalId, String stationName, Integer feeKrw) {}
```

**JPQL에서 record를 바로 만들기(생성자 표현식)**

```java src=Ch18ProjectionTest#ways-new
measure(log, "생성자 표현식", em -> em.createQuery("""
        select new pebble.part5.Ch18ProjectionTest$FeeRow(r.id.rentalId, s.nameKo, r.feeKrw)
        from Rental r join r.station s where r.id.tenantId = 'A'
        order by r.id.rentalId""", FeeRow.class).getResultList());
```

##### 실행 직후: 나머지 다섯은 열 셋에 엔티티 0개예요

![[jpa-18-2_읽은_열과_남은_엔티티.svg]]

| 방법 | 좋은 점 | 불편한 점 | 실패를 언제 아나 |
|---|---|---|---|
| 엔티티 | 바꾸면 저장돼요. 연관을 탐색해요 | 열과 메모리를 가장 많이 써요 | |
| `Object[]` | 가장 단순해요 | 순서와 타입을 외워야 해요 | 쓸 때 (`ClassCastException`) |
| `Tuple` | 이름으로 꺼내요 | 이름이 문자열이에요 | 쓸 때 |
| 생성자 표현식 | 타입이 있는 객체가 돼요 | 클래스 전체 이름을 써야 해요 | **쿼리를 만들 때** |
| record로 받기 (Spring Data) | 짧고 타입이 있어요 | Spring Data의 기능이에요 | 시작할 때 또는 실행할 때 |
| 네이티브 SQL | DB 기능을 모두 써요 | 열과 필드를 직접 맞춰요 | 실행할 때 |

Spring Data는 저장소 메서드의 반환 타입이 record인 것을 보고 **생성자 표현식과 같은 문장으로** 바꿔 줘요. 표준만 쓰면 생성자 표현식, Spring Data를 쓰고 있다면 record 반환이 편해요.

**record를 돌려주는 저장소 메서드**

```java src=Ch18ProjectionTest#record-row
@Query("select r.id.rentalId, s.nameKo, r.feeKrw from Rental r join r.station s "
        + "where r.id.tenantId = ?1 order by r.id.rentalId")
List<FeeRow> rows(String tenantId);
```

> [!quote]- 실행 기록 원본: 여섯 방법의 코드와 결과
> ```java src=Ch18ProjectionTest#ways
> measure(log, "엔티티", em -> em.createQuery(
>         "select r from Rental r join fetch r.station where r.id.tenantId = 'A' "
>                 + "order by r.id.rentalId", Rental.class).getResultList());
> measure(log, "Object[]", em -> em.createQuery(
>         "select r.id.rentalId, s.nameKo, r.feeKrw from Rental r join r.station s "
>                 + "where r.id.tenantId = 'A' order by r.id.rentalId",
>                 Object[].class).getResultList());
> measure(log, "Tuple", em -> em.createQuery(
>         "select r.id.rentalId as id, s.nameKo as name, r.feeKrw as fee "
>                 + "from Rental r join r.station s where r.id.tenantId = 'A' "
>                         + "order by r.id.rentalId", Tuple.class).getResultList());
> measure(log, "생성자 표현식", em -> em.createQuery("""
>         select new pebble.part5.Ch18ProjectionTest$FeeRow(r.id.rentalId, s.nameKo, r.feeKrw)
>         from Rental r join r.station s where r.id.tenantId = 'A'
>         order by r.id.rentalId""", FeeRow.class).getResultList());
> measure(log, "record로 받기(Spring Data)", em -> repo(em).rows("A"));
> measure(log, "네이티브 SQL", em -> em.createNativeQuery("""
>         select r.rental_id, s.name_ko, r.fee_krw from rental r
>         join station s on s.tenant_id = r.tenant_id
>         and s.station_id = r.station_id
>         where r.tenant_id = 'A' order by r.rental_id""",
>                 Object[].class).getResultList());
> ```
>
> **결과**
>
> ```text out=18-ways
> 엔티티: 행 7, 열 10, 관리되는 엔티티 10, 첫 행 Rental(A/R01)
> Object[]: 행 7, 열 3, 관리되는 엔티티 0, 첫 행 [R01, 가람역, 900]
> Tuple: 행 7, 열 3, 관리되는 엔티티 0, 첫 행 Tuple[R01, 가람역, 900]
> 생성자 표현식: 행 7, 열 3, 관리되는 엔티티 0, 첫 행 FeeRow[rentalId=R01, stationName=가람역, feeKrw=900]
> record로 받기(Spring Data): 행 7, 열 3, 관리되는 엔티티 0, 첫 행 FeeRow[rentalId=R01, stationName=가람역, feeKrw=900]
> 네이티브 SQL: 행 7, 열 3, 관리되는 엔티티 0, 첫 행 [R01, 가람역, 900]
> ```

#### `NULL`이 안 맞는 DTO는 실행하다가 실패해요

![[jpa-18-3_실패하는_때.svg]]

생성자가 안 맞는 쿼리를 저장소의 `@Query`에 썼다면 시작할 때 알게 돼요. `NULL`은 달라요. 테스트 데이터에 타는 중인 대여가 없으면 **배포하고 나서** 알게 돼요. `NULL`이 될 수 있는 열은 `Integer`로 받아요([[#^jpa-11|11장]]).

> [!quote]- 실행 기록 원본: 안 맞는 DTO의 오류
> ```java src=Ch18ProjectionTest#dto
> // 요금이 없으면 null
> public record FeeRow(String rentalId, String stationName, Integer feeKrw) {}
> // null을 담지 못해요
> public record StrictFeeRow(String rentalId, String stationName, int feeKrw) {}
> ```
>
> **결과**
>
> ```text out=18-failures
> 인자 순서가 다른 생성자: 쿼리를 만들 때 실패 (SemanticException: Missing constructor for type 'FeeRow' [select new FeeRow(r.feeKrw, r.id.rentalId, s.nameKo))
> NULL 요금을 int로      : 실행하다 실패 (NullPointerException: Cannot invoke "java.lang.Number.intValue()" because the return value of "sun.invoke.util.ValueConversions.primitiveConversion(sun.invoke.util.Wrapper, Object, boolean)" is null)
> ```

#### 인터페이스에 연관을 중첩하면 상대를 통째로 읽어요

Spring Data는 getter만 있는 인터페이스로도 받을 수 있어요. 대여소 이름 하나를 더하려고 `StationName`을 중첩했더니, 대여소의 모든 열을 읽고 `Station` **엔티티까지 관리**하게 됐어요.

![[jpa-18-4_이름만_프로젝션.svg]]

**코드: 연관을 중첩한 인터페이스**

```java src=Ch18ProjectionTest#nested
public interface FeeWithStation {                  // 중첩 프로젝션
    Integer getFeeKrw();
    StationName getStation();
    interface StationName { String getNameKo(); }
```

값 하나가 필요하면 조인해서 record로 받는 편이 나아요.

**정확히 말하면** `@Value("#{…}")`로 여러 값을 섞는 **열린 프로젝션**도 있어요. 어떤 열이 필요한지 Spring Data가 알 수 없어서 엔티티 전체를 읽어요. 이름은 프로젝션이지만 줄어드는 것이 없어요(문서 확인, 실험하지 않았어요).

> [!quote]- 실행 기록 원본: 닫힌 프로젝션과 중첩 프로젝션의 SQL
> ```java src=Ch18ProjectionTest#interfaces
> public interface FeeView {   // 닫힌 프로젝션: 필요한 열이 정해져 있어요
>     String getRiderId();
>     Integer getFeeKrw();
> }
> 
> public interface FeeWithStation {                  // 중첩 프로젝션
>     Integer getFeeKrw();
>     StationName getStation();
>     interface StationName { String getNameKo(); }
> }
> 
> interface Rentals extends Repository<Rental, RentalId> {
>     List<FeeView> findByIdTenantIdAndStationId(String tenantId, String stationId);
> 
>     List<FeeWithStation> findByIdTenantIdAndRiderId(String tenantId, String riderId);
> 
>     @Query("select r.id.rentalId, s.nameKo, r.feeKrw from Rental r join r.station s "
>             + "where r.id.tenantId = ?1 order by r.id.rentalId")
>     List<FeeRow> rows(String tenantId);
> }
> ```
>
> **결과**
>
> ```text out=18-interface
> 닫힌 프로젝션: U1 / 500
>  1  select r1_0.rider_id,r1_0.fee_krw
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.station_id=?
>       바인딩 A | S2  → 읽은 행 2
> 
> 중첩 프로젝션: 가람역 / 1000
>  1  select r1_0.fee_krw,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.rider_id=?
>       바인딩 A | U2  → 읽은 행 1
> 관리되는 엔티티 1개
> ```

#### 더할 것이 없는 합계는 0이 아니라 `null`이에요

대여소마다 청구액을 구해요. 반납이 없는 대여소도 남겨요.

![[jpa-18-5_더할_것이_없으면.svg]]

`coalesce`는 앞에서부터 처음으로 `NULL`이 아닌 값을 골라요. 합은 2,000 + 500 = 2,500원이에요.

**코드: 반납이 없는 대여소도 남기는 청구액**

```java src=Ch18ProjectionTest#billed
List<Tuple> billed = em.createQuery("""
        select s.id.stationId as station, sum(r.feeKrw) as billed, coalesce(sum(r.feeKrw), 0) as safe
        from Station s
        left join Rental r on r.station = s and r.rideState = CLOSED
             and r.startedUtc >= :from and r.startedUtc < :until
        where s.id.tenantId = 'A'
        group by s.id.stationId order by s.id.stationId""", Tuple.class)
        .setParameter("from", Ch17DerivedTest.FROM)
        .setParameter("until", Ch17DerivedTest.UNTIL).getResultList();
```

조건을 `where`가 아니라 **`on`에** 두었어요. `where r.rideState = CLOSED`로 옮기면 대여가 없는 S4가 결과에서 사라져요.

합계의 타입도 달라요.

| 어디서 더했나 | 자바에서 받은 타입 |
|---|---|
| JPQL의 `sum`, 필드는 `Integer` | `Long`. 표준이 정수의 합은 `Long`이라고 정해요 |
| 네이티브 SQL의 `sum`, MySQL | **`BigDecimal`** |
| 네이티브 SQL의 `sum`, PostgreSQL | **`Long`** |

네이티브 결과를 `(Long) row[0]`으로 바로 바꾸는 코드는 DB를 바꾸면 깨져요. `((Number) row[0]).longValue()`로 받아요.

> [!quote]- 실행 기록 원본: 대여소별 합계와 타입
> **MySQL**
>
> ```text out=18-sum
> S1: 청구액 2000, coalesce 2000
> S2: 청구액 500, coalesce 500
> S3: 청구액 null, coalesce 0
> S4: 청구액 null, coalesce 0
> JPQL sum의 타입:    Long
> 네이티브 sum의 타입: BigDecimal
> ```
>
> **PostgreSQL**
>
> ```text out=postgres/18-sum
> S1: 청구액 2000, coalesce 2000
> S2: 청구액 500, coalesce 500
> S3: 청구액 null, coalesce 0
> S4: 청구액 null, coalesce 0
> JPQL sum의 타입:    Long
> 네이티브 sum의 타입: Long
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| DTO를 고치고 저장되기를 기대해요 | 프로젝션으로 받은 객체는 관리되지 않아서 `UPDATE`가 없어요 | 바꿀 것은 엔티티로 읽어요 |
| `select new Row(r)`로 엔티티를 DTO 생성자에 넘겨요 | 엔티티를 모두 읽고 그 위에 DTO까지 만들어요 | 필요한 필드만 넘겨요 |
| 모든 조회를 DTO로 바꿔요 | 읽은 다음 업무 규칙에 따라 바꿔야 하면 다시 `find`해서 조회가 두 번이에요 | 바꾸는 흐름은 엔티티로 읽어요 |
| DTO로 바꾸면 무조건 빨라진다고 믿어요 | 열이 열 개에서 세 개로 줄어도 행이 7개면 차이를 느낄 수 없어요 | 큰 글(`text`)이 있는 표나 행이 많은 목록부터 재 보고 바꿔요([[#^jpa-33\|33장]]) |

#### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 상태를 바꾼다 | 엔티티 |
| 목록, 검색, 보고서 | record DTO (생성자 표현식 또는 Spring Data의 record 반환) |
| 한 엔티티의 필드 두세 개 | 닫힌 인터페이스 프로젝션도 괜찮아요 |
| DB 전용 기능이 필요한 집계 | 네이티브 SQL이나 JDBC + record |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 청구액 쿼리에서 `r.rideState = CLOSED`를 `on`에서 `where`로 옮기면 어느 대여소가 사라질까요? S3과 S4는 각각 왜 그럴까요? [[#^ex-18|연습문제 18]] · [[#^sol-18|해설 18]]

**면접 질문**: "조회할 때 엔티티와 DTO를 어떤 기준으로 나누시나요?"
- 꼬리 질문: 인터페이스 프로젝션을 쓰면 항상 필요한 열만 읽나요?
- 꼬리 질문: 네이티브 쿼리의 합계를 `Long`으로 바로 바꾸면 왜 위험한가요?
- 답과 채점 기준: [[#^iv-18|면접 질문 18]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 바꿀 것은 엔티티로, 보여 줄 것은 DTO로 읽어요.
2. 생성자가 안 맞으면 만들 때, `NULL`이 안 맞으면 실행할 때 실패해요.
3. 중첩 프로젝션과 열린 프로젝션은 열을 줄여 주지 않아요.

**다음 장으로 넘어갈 기준**: 화면 하나를 골라 필요한 열을 적고, 그만큼만 읽는 쿼리와 record를 만들 수 있으면 돼요.

#### 출처

- 생성자 표현식과 집계 타입: [Jakarta Persistence 3.2 명세 4.9.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5500), [4.9.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5538)
- 닫힌 프로젝션, 열린 프로젝션, 클래스 기반 프로젝션: [Spring Data JPA 4.1 참고 문서 Projections](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/projections.html)
- 직접 실행: `Ch18ProjectionTest` 4개 테스트. 네이티브 합계의 타입은 MySQL Connector/J 26.10.0과 PostgreSQL 드라이버 42.7.14에서 관찰한 결과예요

---

### 19장. 선택 검색 조건이 다섯 개로 늘어나면? ^jpa-19

#### 먼저 답부터

**조건 하나를 조각 하나로 만들고, 값이 있는 것만 이어 붙여요. 지역은 빠뜨릴 수 없는 자리에 따로 둬요.**

![[jpa-19-1_필수와_선택.svg]]

- Criteria, Specification, Querydsl은 모두 **조각을 이어 붙이는 도구**예요.
- 조합이 쉬우면 **빠뜨리기도 쉬워요**. 지역을 강제하는 메서드로 감싸요.
- 정렬과 개수는 **허용 목록과 상한으로** 받아요.

#### 어떤 일이 있었나요

> 대여소, 이용자, 상태, 날짜, 미납만 보기. 조건 다섯 개가 있을 수도 없을 수도 있어요. **조합은 서른두 가지예요**. 메서드를 서른두 개 만들 수는 없는데, 문자열을 이어 붙이자니 불안해요.

이 장을 마치면 세 도구로 같은 검색을 만들고, 지역 필터와 정렬을 안전하게 지킬 수 있어요.

먼저 알면 좋은 것: record로 필요한 값만 읽기([[#^jpa-18|18장]])

#### 눈으로 따라가기: 조건이 없어도 지역은 남아요

##### 실행 직전: `where`에는 무엇이 들어갈까요?

조건을 하나도 주지 않은 검색과 다섯 개를 모두 준 검색을 실행해요.

**코드: 지역을 필수 인자로 꺼낸 검색**

```java src=RentalSearch#interface
public interface RentalSearch {

    /** 지역은 필수예요. 조건 객체에 숨기지 않고 매번 넘기게 했어요. */
    List<RentalRow> search(String tenantId, RentalFilter filter, RentalSort sort,
            int limit);
}
```

지역이 `RentalFilter` 안에 있으면 다른 조건처럼 `null`일 수 있어요. 메서드의 첫 인자로 만들면 빠뜨렸을 때 **컴파일이 안 돼요.**

##### 실행 직후: 넘긴 조건만 들어갔어요

![[jpa-19-2_넘긴_조건만_들어가요.svg]]

SQL의 정렬 뒤에는 대여 번호도 붙어 있어요. 시작 시각이 같은 대여(R03과 R04)의 순서가 부를 때마다 달라지지 않게 해 줘요. 이유는 [[#^jpa-23|23장]]에서 자세히 봐요.

> [!note]- 더 깊이: 선택 조건 다섯과 허용하는 정렬
> 기간은 시작과 끝이 늘 함께 다니니 `Period`로 묶었어요.
>
> ```java src=RentalFilter#filter
> /** 선택 조건 다섯 가지예요. 지역은 선택이 아니라서 여기에 넣지 않았어요. */
> public record RentalFilter(String stationId, String riderId, RideState rideState,
>                            Period startedIn, boolean unpaidOnly) {
> 
>     public record Period(Instant from, Instant until) {
>         public Period {
>             if (!from.isBefore(until))
>                 throw new IllegalArgumentException("시작은 끝보다 앞이어야 해요");
>         }
>     }
> 
>     public static RentalFilter none() {
>         return new RentalFilter(null, null, null, null, false);
>     }
> }
> ```
>
> **정렬은 문자열 대신 enum이에요**
>
> ```java src=RentalSort#sort
> /** 허용하는 정렬만 적은 목록이에요. 요청 문자열을 정렬식으로 바로 쓰지 않아요. */
> public enum RentalSort { NEWEST, HIGHEST_FEE }
> ```

> [!quote]- 실행 기록 원본: 조건이 없을 때와 다 있을 때의 SQL
> ```text out=19-criteria
> 조건 없음: [R07, R05, R06, R04, R03, R02, R01]
>  1  select r1_0.rental_id,s1_0.name_ko,r1_0.rider_id,r1_0.started_utc,r1_0.ride_state,r1_0.fee_krw
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id=?
>       order by 4 desc,1 desc
>       limit ?
>       바인딩 A | 20  → 읽은 행 7
>  2  [commit]
> 
> 다섯 조건 모두: [R04]
>  1  select r1_0.rental_id,s1_0.name_ko,r1_0.rider_id,r1_0.started_utc,r1_0.ride_state,r1_0.fee_krw
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.station_id=? and r1_0.rider_id=? and r1_0.ride_state=? and r1_0.started_utc>=? and r1_0.started_utc<? and r1_0.fee_krw>coalesce((select sum(pa1_0.amount_krw)
>       from payment_attempt pa1_0
>       where (pa1_0.rental_id,pa1_0.tenant_id)=(r1_0.rental_id,r1_0.tenant_id) and pa1_0.pay_state=?),?)
>       order by 6 desc,1 desc
>       limit ?
>       바인딩 A | S2 | U1 | CLOSED | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | CAPTURED | 0 | 20  → 읽은 행 1
>  2  [commit]
> ```

#### 표준 Criteria는 라이브러리 없이 되지만 읽기 어려워요

JPQL 문장을 문자열 대신 메서드 호출로 만들어요.

**코드: 값이 있는 조건만 `where`에 더하기**

```java src=CriteriaRentalSearch#criteria-where
List<Predicate> where = new ArrayList<>();
// 항상
where.add(cb.equal(r.get(Rental_.id).get(RentalId_.tenantId),
        Objects.requireNonNull(tenantId)));
if (filter.stationId() != null)
    where.add(cb.equal(r.get(Rental_.stationId), filter.stationId()));
if (filter.riderId() != null)
    where.add(cb.equal(r.get(Rental_.riderId), filter.riderId()));
```

`Rental_.riderId`는 빌드할 때 자동으로 만들어진 **정적 메타모델**이에요. 문자열 `"riderId"`로도 쓸 수 있지만, 그러면 필드 이름을 바꿨을 때 실행하기 전까지 몰라요. 메타모델을 쓰면 **컴파일이 실패해요.** `hibernate-processor`를 `annotationProcessor`에 추가하면 생겨요.

> [!note]- 더 깊이: Criteria 구현 전체와 "미납만 보기"
> ```java src=CriteriaRentalSearch#criteria
> @Override
> @Transactional(readOnly = true)
> public List<RentalRow> search(String tenantId, RentalFilter filter, RentalSort sort,
>         int limit) {
>     CriteriaBuilder cb = em.getCriteriaBuilder();
>     CriteriaQuery<RentalRow> query = cb.createQuery(RentalRow.class);
>     Root<Rental> r = query.from(Rental.class);
>     var station = r.join(Rental_.station);
> 
>     List<Predicate> where = new ArrayList<>();
>     // 항상
>     where.add(cb.equal(r.get(Rental_.id).get(RentalId_.tenantId),
>             Objects.requireNonNull(tenantId)));
>     if (filter.stationId() != null)
>         where.add(cb.equal(r.get(Rental_.stationId), filter.stationId()));
>     if (filter.riderId() != null)
>         where.add(cb.equal(r.get(Rental_.riderId), filter.riderId()));
>     if (filter.rideState() != null)
>         where.add(cb.equal(r.get(Rental_.rideState), filter.rideState()));
>     if (filter.startedIn() != null) {
>         where.add(cb.greaterThanOrEqualTo(r.get(Rental_.startedUtc),
>                 filter.startedIn().from()));
>         where.add(cb.lessThan(r.get(Rental_.startedUtc), filter.startedIn().until()));
>     }
>     if (filter.unpaidOnly())
>         where.add(cb.gt(r.get(Rental_.feeKrw), captured(cb, query, r)));
> 
>     query.select(cb.construct(RentalRow.class,
>             r.get(Rental_.id).get(RentalId_.rentalId),
>                     station.get(Station_.nameKo), r.get(Rental_.riderId),
>                     r.get(Rental_.startedUtc),
>                     r.get(Rental_.rideState), r.get(Rental_.feeKrw)))
>             .where(where.toArray(Predicate[]::new))
>             .orderBy(orders(cb, r, sort));
>     return em.createQuery(query).setMaxResults(limit).getResultList();
> }
> ```
>
> **요금이 성공한 결제의 합보다 큰 대여를 찾는 서브쿼리**
>
> ```java src=CriteriaRentalSearch#criteria-subquery
> /** 이 대여의 성공 결제 합계. 결제가 없으면 0이에요. */
> private static jakarta.persistence.criteria.Expression<Long> captured(CriteriaBuilder cb, CriteriaQuery<?> query, Root<Rental> r) {
>     Subquery<Long> sum = query.subquery(Long.class);
>     Root<PaymentAttempt> p = sum.from(PaymentAttempt.class);
>     sum.select(cb.sumAsLong(p.get(PaymentAttempt_.amountKrw)))
>             .where(cb.equal(p.get(PaymentAttempt_.rental), r),
>                     cb.equal(p.get(PaymentAttempt_.payState), PayState.CAPTURED));
>     return cb.coalesce(sum, 0L);
> }
> ```

#### Specification은 조각을 조합하기 쉬운 만큼 빠뜨리기도 쉬워요

Criteria의 조건을 이름 있는 조각으로 떼어 내고 `and`와 `or`로 이어 붙이는 Spring Data JPA의 기능이에요.

![[jpa-19-3_빠뜨린_지역.svg]]

그래서 `findAll(spec)`을 여기저기서 부르게 두지 않고, `inTenant`를 **반드시 붙이는 메서드 하나로** 감싸요.

**코드: 지역 조각과 이용자 조각**

```java src=RentalSpecs#specs-two
public static Specification<Rental> inTenant(String tenantId) {
    Objects.requireNonNull(tenantId, "지역은 필수예요");
    return (r, query, cb) ->
            cb.equal(r.get(Rental_.id).get(RentalId_.tenantId), tenantId);
}

public static Specification<Rental> riddenBy(String riderId) {
    return (r, query, cb) -> cb.equal(r.get(Rental_.riderId), riderId);
```

**정확히 말하면** 예전에는 `Specification.where(null)`로 시작하는 코드가 많았어요. Spring Data JPA 4.0부터 `null`을 넘기면 **예외가 나요.** "조건 없음"은 `Specification.unrestricted()`로 표현하고, 여러 개를 한 번에 이을 때는 `Specification.allOf(…)`를 써요.

> [!note]- 더 깊이: 조각 전체와 이어 붙이는 코드
> ```java src=RentalSpecs#specs
> /** 조건 하나를 이름 있는 조각 하나로 만들어 두고 이어 붙여요. */
> public final class RentalSpecs {
> 
>     private RentalSpecs() {}
> 
>     public static Specification<Rental> inTenant(String tenantId) {
>         Objects.requireNonNull(tenantId, "지역은 필수예요");
>         return (r, query, cb) ->
>                 cb.equal(r.get(Rental_.id).get(RentalId_.tenantId), tenantId);
>     }
> 
>     public static Specification<Rental> riddenBy(String riderId) {
>         return (r, query, cb) -> cb.equal(r.get(Rental_.riderId), riderId);
>     }
> 
>     public static Specification<Rental> inState(RideState state) {
>         return (r, query, cb) -> cb.equal(r.get(Rental_.rideState), state);
>     }
> 
>     public static Specification<Rental> startedIn(RentalFilter.Period period) {
>         return (r, query, cb) ->
>                 cb.and(cb.greaterThanOrEqualTo(r.get(Rental_.startedUtc), period.from()),
>                 cb.lessThan(r.get(Rental_.startedUtc), period.until()));
>     }
> }
> ```
>
> **이어 붙여 조회하기**
>
> ```java src=Ch19SearchTest#spec-use
> Specification<Rental> finishedByU1 = riddenBy("U1")
>         .and(inState(RideState.CLOSED));
> List<Rental> forgotten = rentals.findAll(finishedByU1);   // 지역을 빠뜨렸어요
> List<Rental> safe = rentals.findAll(inTenant("A").and(finishedByU1),
>         Sort.by("id.rentalId"));
> List<RentalFeeView> projected = rentals.findBy(inTenant("A").and(finishedByU1),
>         q -> q.as(RentalFeeView.class).sortBy(Sort.by("id.rentalId")).limit(2)
>         .all());
> ```

> [!quote]- 실행 기록 원본: 지역을 빠뜨린 조회와 붙인 조회
> ```text out=19-spec
> 지역을 빠뜨리면: [A/R01, A/R02, A/R04, A/R07, B/R02]
> 지역을 붙이면:   [A/R01, A/R02, A/R04, A/R07]
> 일부 필드만:     [U1=900, U1=1000]
> findOne에 4건:   IncorrectResultSizeDataAccessException
> ```

#### Querydsl은 가장 읽기 좋지만 별도의 라이브러리예요

엔티티에서 만든 `QRental` 같은 클래스로 SQL에 가까운 모양의 코드를 써요.

**코드: `null`은 무시돼서 `if`가 없어요**

```java src=QuerydslRentalSearch#search-where
.where(rental.id.tenantId.eq(Objects.requireNonNull(tenantId)),   // 항상
        // null은 무시돼요
        filter.stationId() == null ? null
                : rental.stationId.eq(filter.stationId()),
        filter.riderId() == null ? null
        : rental.riderId.eq(filter.riderId()),
        filter.rideState() == null ? null
        : rental.rideState.eq(filter.rideState()),
        startedIn(filter.startedIn()),
        filter.unpaidOnly() ? unpaid() : null)
```

조건을 바꿔 가며 **288가지 조합**에서 Criteria 구현과 답이 같은지 비교했고, 모두 같았어요. SQL은 조금 달라요. 자바의 타입을 맞추려고 쓴 `rental.feeKrw.longValue()`가 `cast(… as signed)`가 됐어요. 인덱스가 있는 열에 이런 변환이 붙으면 **인덱스를 쓰지 못할 수 있으니** 나간 SQL을 꼭 확인하세요.

> [!warning] Querydsl의 현재 상황을 알고 고르세요
> 원래 프로젝트(`com.querydsl`)는 2026년 12월에 확인했을 때 Maven Central의 마지막 버전이 2024년 1월에 나온 5.1.0이었어요. 이 교재는 OpenFeign이 이어받아 관리하는 배포판(`io.github.openfeign.querydsl` 7.8)을 썼어요. 패키지 이름은 그대로 `com.querydsl`이에요.
>
> Hibernate 7.4.15, Jakarta Persistence 3.2와 함께 빌드하고 실행되는 것을 확인했어요. Spring Data의 `QuerydslPredicateExecutor`와 함께 쓰는 것은 확인하지 않았어요. 실습에서는 `querydsl` 모듈로 떼어 놓아서, 이 라이브러리가 없어도 나머지는 그대로 빌드돼요.

> [!note]- 더 깊이: Querydsl 구현 전체와 Q 클래스가 생기는 곳
> ```java src=QuerydslRentalSearch#search
> @Override
> public List<RentalRow> search(String tenantId, RentalFilter filter, RentalSort sort,
>         int limit) {
>     return query.select(Projections.constructor(RentalRow.class, rental.id.rentalId,
>             station.nameKo,
>                     rental.riderId, rental.startedUtc, rental.rideState,
>                     rental.feeKrw))
>             .from(rental).join(rental.station, station)
>             // 항상
>             .where(rental.id.tenantId.eq(Objects.requireNonNull(tenantId)),
>                     // null은 무시돼요
>                     filter.stationId() == null ? null
>                             : rental.stationId.eq(filter.stationId()),
>                     filter.riderId() == null ? null
>                     : rental.riderId.eq(filter.riderId()),
>                     filter.rideState() == null ? null
>                     : rental.rideState.eq(filter.rideState()),
>                     startedIn(filter.startedIn()),
>                     filter.unpaidOnly() ? unpaid() : null)
>             .orderBy(orders(sort))
>             .limit(limit)
>             .fetch();
> }
> ```
>
> **떼어 낸 조건 두 개**
>
> ```java src=QuerydslRentalSearch#parts
> private static BooleanExpression startedIn(RentalFilter.Period p) {
>     return p == null ? null
>             : rental.startedUtc.goe(p.from()).and(rental.startedUtc.lt(p.until()));
> }
> 
> private static BooleanExpression unpaid() {
>     var captured = JPAExpressions.select(paymentAttempt.amountKrw.sumLong()
>             .coalesce(0L)).from(paymentAttempt)
>             .where(paymentAttempt.rental.eq(rental),
>                     paymentAttempt.payState.eq(PayState.CAPTURED));
>     return rental.feeKrw.longValue().gt(captured);
> }
> ```
>
> Q 클래스는 빌드할 때 만들어져요. 이 실습에서는 `querydsl/build/generated/q`에 있어요. IDE에서 `QRental`이 빨간색이면 `./gradlew :querydsl:compileJava`를 먼저 실행하세요. 만들어진 파일은 git에 올리지 않아요.

> [!quote]- 실행 기록 원본: 두 구현의 비교와 Querydsl의 SQL
> ```text out=19-querydsl
> 조건 조합 288가지에서 Criteria와 Querydsl의 결과가 같아요
> 다섯 조건을 모두 넣은 SQL
>  1  select r1_0.rental_id,s1_0.name_ko,r1_0.rider_id,r1_0.started_utc,r1_0.ride_state,r1_0.fee_krw
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.station_id=? and r1_0.rider_id=? and r1_0.ride_state=? and (r1_0.started_utc>=? and r1_0.started_utc<?) and cast(r1_0.fee_krw as signed)>(select coalesce(sum(pa1_0.amount_krw),?)
>       from payment_attempt pa1_0
>       where (pa1_0.rental_id,pa1_0.tenant_id)=(r1_0.rental_id,r1_0.tenant_id) and pa1_0.pay_state=?)
>       order by r1_0.fee_krw desc,r1_0.rental_id desc
>       limit ?
>       바인딩 A | S2 | U1 | CLOSED | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 0 | CAPTURED | 20  → 읽은 행 1
>  2  [commit]
> ```

#### 검색 API는 이상한 요청을 SQL 전에 막아요

| 요청 | 응답 | 막아 준 것 |
|---|---|---|
| A 지역에서 `rider=U1&state=CLOSED` | R07, R04, R02, R01 | |
| B 지역에서 `rider=U1` | R02 | **지역이 필수 인자**라서 섞이지 않아요 |
| `day=2026-05-18&unpaid=true&sort=HIGHEST_FEE` | R04 | |
| `sort=feeKrw;drop table rental` | **400** | `RentalSort`로 바꾸는 데서 실패해요 |
| `rider=' or '1'='1` | 빈 목록 | 값이 파라미터로 전달돼요 |

`limit`은 1과 50 사이로 자르고 있어요. 상한이 없으면 `limit=1000000` 한 번으로 서버 메모리를 채울 수 있어요.

지역을 주소에서 그대로 받는 것은 **아직 안전하지 않아요.** 로그인한 사람이 그 지역을 볼 권한이 있는지 확인하지 않았어요. [[#^jpa-30|30장]]에서 고쳐요.

> [!quote]- 실행 기록 원본: 컨트롤러와 다섯 요청의 응답
> ```java src=RentalSearchController#controller
> @GetMapping("/tenants/{tenantId}/rentals")
> List<RentalRow> search(@PathVariable String tenantId,
>                        @RequestParam(required = false) String station,
>                        @RequestParam(required = false) String rider,
>                        @RequestParam(required = false) RideState state,
>                        // 한국 날짜
>                        @RequestParam(required = false) LocalDate day,
>                        @RequestParam(defaultValue = "false") boolean unpaid,
>                        // 목록에 없으면 400
>                        @RequestParam(defaultValue = "NEWEST") RentalSort sort,
>                        @RequestParam(defaultValue = "20") int limit) {
>     var period = day == null ? null : new RentalFilter.Period(
>             day.atStartOfDay(KST).toInstant(),
>             day.plusDays(1).atStartOfDay(KST).toInstant());
>     return search.search(tenantId,
>             new RentalFilter(station, rider, state, period, unpaid), sort,
>             Math.clamp(limit, 1, MAX_LIMIT));
> }
> ```
>
> **결과**
>
> ```text out=19-api
> GET /tenants/A/rentals?rider=U1&state=CLOSED
>   200 [R07, R04, R02, R01]
> GET /tenants/B/rentals?rider=U1
>   200 [R02]
> GET /tenants/A/rentals?day=2026-05-18&unpaid=true&sort=HIGHEST_FEE
>   200 [R04]
> GET /tenants/A/rentals?sort=feeKrw;drop table rental
>   400 []
> GET /tenants/A/rentals?rider=' or '1'='1
>   200 []
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `:x is null or r.x = :x`를 다섯 번 반복해요 | DB가 조건이 없을 때와 있을 때를 한 실행 계획으로 처리해서 알맞은 인덱스를 고르기 어려워요 | 값이 있는 조건만 붙여요. 한두 개라면 이 방법도 괜찮아요 |
| 지역 조건이 `null`일 때 조용히 빠져요 | 버그 하나로 전체 고객의 데이터가 나와요 | 필수 조건은 `requireNonNull`로 막아요 |
| `Sort.by(request.sort())`로 정렬을 문자열로 받아요 | 없는 필드면 500 오류가 나고, 있는 필드라도 인덱스가 없는 열로 정렬하게 돼요 | 허용하는 정렬만 enum으로 받아요 |

#### 더 나은 선택

| | Criteria | Specification | Querydsl |
|---|---|---|---|
| 누가 만들었나 | JPA 표준 | Spring Data JPA (안은 Criteria) | 외부 라이브러리 |
| 읽기 | 어려워요 | 조각은 쉽고 속은 Criteria예요 | 쉬워요 |
| 재사용 | 메서드로 나누기 | **조각 조합이 가장 자연스러워요** | `BooleanExpression`을 돌려주는 메서드 |
| DTO로 받기 | `construct` | 프로젝션과 `findBy`로 제한적 | `Projections`, `@QueryProjection` |
| 준비물 | 메타모델 생성기(선택) | 없음 | 라이브러리, Q 클래스 생성 |
| 어울리는 곳 | 외부 의존을 늘릴 수 없을 때 | 엔티티 목록에 필터 붙이기 | 조인과 DTO가 많은 검색 |

돌멩이 서비스는 **Criteria 구현을 기본**으로 하고 Querydsl은 비교용으로 뒀어요. 화면이 많은 서비스라면 Querydsl의 읽기 쉬움이 의존성 하나의 값을 할 수 있어요.

| 상황 | 선택 |
|---|---|
| 선택 조건 한두 개 | `@Query` 두 개 또는 `is null or` |
| 엔티티 목록에 조건 붙이기 | Specification + 지역을 강제하는 감싸는 메서드 |
| 조인, DTO, 서브쿼리가 있는 검색 | Querydsl 또는 Criteria |
| 글자 검색, 순위 | DB의 전문 검색이나 검색 엔진. JPA의 일이 아니에요 |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: `RentalFilter`에 "대여소 이름에 포함된 글자" 조건을 추가해 보세요. `%`나 `_`가 들어온 입력은 어떻게 처리해야 할까요? [[#^ex-19|연습문제 19]] · [[#^sol-19|해설 19]]

**면접 질문**: "선택 조건이 많은 검색을 어떻게 구현하시겠어요?"
- 꼬리 질문: 여러 지역이나 회사의 데이터가 한 표에 있을 때, 필터 누락을 어떻게 막나요?
- 꼬리 질문: Querydsl을 도입할 때 고려할 점은 무엇인가요?
- 답과 채점 기준: [[#^iv-19|면접 질문 19]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 선택 조건은 값이 있는 것만 붙이고, 지역은 선택 조건에 넣지 않아요.
2. Specification은 조합이 쉬운 만큼 빠뜨리기도 쉬워서 감싸는 메서드가 필요해요.
3. 정렬과 개수는 허용 목록과 상한으로 받아요.

**다음 장으로 넘어갈 기준**: 우리 서비스의 검색 하나를 골라 필수 조건, 선택 조건, 허용할 정렬을 나눠 적을 수 있으면 5부를 마쳐도 돼요.

#### 출처

- Criteria API와 정적 메타모델: [Jakarta Persistence 3.2 명세 6장](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a6925)
- Specification: [Spring Data JPA 4.1 참고 문서 Specifications](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/specifications.html)
- Querydsl의 OpenFeign 배포판: [OpenFeign/querydsl 저장소](https://github.com/OpenFeign/querydsl), Spring Data와의 연동은 [Core Extensions](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/core-extensions.html)
- 직접 실행: `Ch19SearchTest` 3개, `QuerydslSearchTest` 1개(조합 288가지) 테스트

---

---

## 6부. 로딩과 N+1과 페이지네이션 ^top-6



> [!abstract] 6부에서 할 수 있게 되는 일
> 화면은 잘 나오는데 느려요. 로그를 켜 보니 목록 하나에 쿼리가 수십 번이에요. 6부에서는 **쿼리가 언제, 왜, 몇 번 나가는지** 예측하고, 고치는 방법들을 같은 조건에서 재서 비교해요. 마지막에는 "결제 내역까지 보여 주면서 두 건씩" 나누는 문제를 풀어요.
>
> 먼저 알아야 할 것: [[#^jpa-04|04장]]의 1차 캐시, [[#^jpa-16|16장]]의 JPQL 조인

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-20\|20장]] | 필드 하나를 읽었는데 왜 SELECT가 나갈까? | 어떤 코드가 추가 조회를 부르는지 가려내요 |
| [[#^jpa-21\|21장]] | 대여가 네 건이면 항상 쿼리 다섯 번일까? | 쿼리 수를 계산하고 재서 확인해요 |
| [[#^jpa-22\|22장]] | 쿼리 한 번이 언제 더 비쌀까? | 연관을 읽는 방법을 행과 칸으로 비교해요 |
| [[#^jpa-23\|23장]] | 결제 내역까지 읽으면서 대여 두 건씩 정확히 나누려면? | 빠지거나 겹치지 않는 페이지를 만들어요 |

---

### 20장. 필드 하나를 읽었는데 왜 SELECT가 나갈까? ^jpa-20

#### 먼저 답부터

**`getStation()`이 돌려준 것은 대여소가 아니라, 필요해지면 그때 읽어 오는 대역이에요.**

![[jpa-20-1_번호만_아는_대역.svg]]

- 연관을 꺼내는 것은 공짜예요. **번호가 아닌 것을 물을 때** 읽어요.
- `LAZY`는 표준에서 **힌트**예요. 정말 미뤄졌는지는 나간 SQL로 확인해요.
- `EAGER`는 읽는 **시점**만 약속해요. JPQL에서는 쿼리가 하나씩 더 나가요.

#### 어떤 일이 있었나요

> `rental.getStation().getNameKo()`. 자바 코드로는 필드를 두 번 읽었을 뿐이에요. 그런데 로그에는 **`select … from station`이 새로** 찍혔어요. 저장소를 부른 적이 없는데요.

이 장을 마치면 코드 한 줄을 보고 추가 `SELECT`가 나갈지 말할 수 있고, 관찰하려다가 쿼리를 만드는 실수를 피할 수 있어요.

먼저 알면 좋은 것: 1차 캐시([[#^jpa-04|04장]]), 단건 연관의 외래키([[#^jpa-12|12장]])

#### 눈으로 따라가기: 이름을 물은 줄에서 읽어요

이 대역을 **프록시(proxy)라고** 불러요. 필요할 때까지 미루는 것은 **지연 로딩(lazy loading)이에요**.

호텔의 프런트 직원과 비슷해요. 방 번호는 바로 알려 주지만, 방 안의 물건을 물으면 올라가서 확인하고 와요. 다른 점도 있어요. 프록시는 **세션이 닫힌 뒤에 물으면 예외를 던져요.**

##### 실행 직전: 두 번째 `SELECT`는 어느 줄일까요?

`find`에서 한 번 나가는 것은 확실해요. 그다음은 어느 줄일까요? `station.getClass()`는 무엇을 찍을까요?

**코드: 대여소에 차례로 묻기**

```java
Rental rental = em.find(Rental.class, new RentalId("A", "R01"));
Station station = rental.getStation();   // 꺼내기만 해요
station.getId();                         // 번호를 물어요
station.getNameKo();                     // 이름을 물어요
station.getNameKo();                     // 한 번 더 물어요
```

##### 실행 직후: 이름을 처음 물은 줄에서 한 번이에요

![[jpa-20-2_네_번_물었어요.svg]]

번호는 `rental.station_id`에 이미 있어서 물으러 갈 필요가 없어요. 모르는 것을 물어 DB에서 읽어 오는 순간을 **초기화(initialize)라고** 해요. 한 번 초기화되면 계속 써요.

**정확히 말하면** 받은 객체의 클래스는 `Station`이 아니라 `Station$HibernateProxy`예요. Hibernate가 실행 중에 `Station`을 **상속한 하위 클래스**를 만들어 끼워 넣었어요. `Station` 타입 변수에 들어가야 하니까요. 엔티티 클래스를 `final`로 만들지 말라고 한 이유([[#^jpa-08|08장]])예요.

> [!quote]- 실행 기록 원본: 네 번 물었을 때의 SQL
> ```text out=20-proxy
> 꺼내기만       SELECT 1번, 읽었나 false
>    클래스는      Station$HibernateProxy
> 식별자 A/S1   SELECT 1번
> 이름 가람역    SELECT 2번, 읽었나 true
> 한 번 더 가람역 SELECT 2번
> 
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?))
>       바인딩 R01 | A  → 읽은 행 1
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  3  [commit]
> ```

#### 컬렉션은 개수만 물어도 전부 읽어요

결제 시도 목록(`@OneToMany`)에는 프록시 대신 Hibernate가 만든 **목록 객체**가 들어 있어요. "아직 안 읽음" 표시가 붙은 목록이에요.

![[jpa-20-3_하나와_전부.svg]]

단건 연관은 **가리키는 대상 하나**를, 컬렉션은 **주인 하나에 속한 전부**를 읽어요. 이 차이가 다음 장의 계산식이 돼요.

개수만 필요하면 `count` 쿼리나 Hibernate의 도구를 써요.

**코드: 일부러 읽기, 읽지 않고 세기, 읽었는지 확인하기**

```java src=Ch20LazyTest#initialize
Rental rental = em.find(Rental.class, new RentalId("A", "R02"));
Hibernate.initialize(rental.getStation());   // 의도를 드러내며 읽기
int count = Hibernate.size(attemptsOf(rental));   // 컬렉션을 읽지 않고 개수만
boolean loaded = emf.getPersistenceUnitUtil().isLoaded(rental, "attempts");
```

`Hibernate.size()`는 `count`만 보냈고 목록은 그대로 안 읽은 상태였어요. `Hibernate.initialize()`는 "여기서 일부러 읽어요"라는 뜻이 드러나요. `rental.getStation().getNameKo();`처럼 결과를 버리는 줄로도 읽히지만, 누군가 **필요 없는 줄인 줄 알고 지워요.**

> [!quote]- 실행 기록 원본: 목록을 꺼낼 때와 `size()`를 부를 때
> ```text out=20-collection
> 꺼내기만        SELECT 1번
> size() = 3      SELECT 2번
> 끝까지 순회 2000원 SELECT 2번
> 
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?))
>       바인딩 R02 | A  → 읽은 행 1
>  2  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R02 | A  → 읽은 행 3
>  3  [commit]
> ```
>
> **`Hibernate.initialize`와 `Hibernate.size`**
>
> ```text out=20-initialize
> 개수 3, 컬렉션을 읽었나 false
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?))
>       바인딩 R02 | A  → 읽은 행 1
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  3  select count(attempt_id) from payment_attempt where rental_id=? and tenant_id=?
>       바인딩 R02 | A  → 읽은 행 1
> ```

#### 세션이 끝나면 물어볼 곳이 없어요

![[jpa-20-4_세션이_닫힌_뒤.svg]]

**코드: 트랜잭션이 끝난 뒤에 묻기**

```java
Rental rental = tx.execute(status -> em.find(Rental.class, new RentalId("A", "R02")));   // 트랜잭션과 세션이 끝났어요
rental.getStation().getId();         // 괜찮아요
rental.getStation().getNameKo();     // 예외
rental.getAttempts().size();         // 예외
```

이름과 목록은 DB에 다녀와야 하는데 세션이 없어서 `LazyInitializationException`이 나요. 이 예외는 **버그의 위치가 아니라 증상의 위치**를 알려 줘요. 고칠 곳은 이 줄이 아니라, 트랜잭션 안에서 필요한 것을 다 읽지 않은 조회예요.

> [!warning] 예외만 없애는 설정
> `hibernate.enable_lazy_load_no_trans=true`를 켜면 예외가 사라져요. 닫힌 뒤에 물을 때마다 임시 세션을 새로 열어서 읽기 때문이에요. 대여를 읽은 시점과 대여소를 읽은 시점의 데이터가 서로 다를 수 있고, 쿼리도 끝없이 늘어요. Hibernate 문서도 안전하지 않은 설정이라고 적었어요. 요청이 끝날 때까지 세션을 열어 두는 OSIV는 [[#^jpa-29|29장]]에서 따로 재 봐요.

> [!quote]- 실행 기록 원본: 닫힌 뒤의 응답과 예외 문장
> ```text out=20-closed
> 대여 번호  A/R02
> 대여소 번호 A/S1
> 대여소 이름 LazyInitializationException: Could not initialize proxy [pebble.station.Station#A/S1] - no session
> 결제 건수   LazyInitializationException: Cannot lazily initialize collection of role 'pebble.rental.Rental.attempts' with key 'A/R02' (no session)
> 
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?))
>       바인딩 R02 | A  → 읽은 행 1
>  2  [commit]
> ```

#### 보려고 한 행동이 쿼리를 만들어요

**코드: 컬렉션을 문자열에 붙이면**

```java src=Ch20LazyTest#observer-line
text = "결제 " + rental.getAttempts();   // 문자열로 바꾸며 전부 읽어요
```

이 한 줄에서 `SELECT`가 한 번 나갔어요. 로그 한 줄, `toString`에 넣은 연관 필드, IDE 디버거에서 변수를 펼친 것이 모두 같은 일을 해요. 디버거로 멈춰서 "이미 읽혀 있네"라고 확인했다면, **확인하면서 읽은 것**일 수 있어요.

| 확인하는 방법 | 어디 것인가 | 쿼리를 만들까 |
|---|---|---|
| `PersistenceUnitUtil.isLoaded(rental, "attempts")` | 표준 | 아니요 |
| `Hibernate.isInitialized(rental.getStation())` | Hibernate | 아니요 |
| 이 책의 `SqlTrace`, 나간 SQL의 수 | 실습 도구 | 아니요 |
| `System.out.println(rental.getAttempts())`, 디버거에서 펼치기 | | **예** |

그래서 엔티티의 `toString`에는 연관을 넣지 않아요. 번호와 기본 속성만으로 충분해요.

> [!quote]- 실행 기록 원본: 세 가지 확인 방법의 추가 `SELECT`
> ```java src=Ch20LazyTest#observer
> Rental rental = em.find(Rental.class, new RentalId("A", "R02"));
> long before = SqlTrace.count("select");
> // 클래스 이름만
> String text = "대여 " + rental.getAttempts().getClass().getSimpleName();
> before = SqlTrace.count("select");
> text = "결제 " + rental.getAttempts();   // 문자열로 바꾸며 전부 읽어요
> ```
>
> **결과**
>
> ```text out=20-observer
> 클래스 이름만 찍기        추가 SELECT 0번
> 컬렉션을 문자열에 붙이기  추가 SELECT 1번
> isLoaded로 확인하기       추가 SELECT 0번 (읽었나 false)
> ```

#### 필드를 직접 읽으면 조용히 틀려요

프록시는 **메서드 호출**을 가로채요. 메서드를 거치지 않으면 끼어들 틈이 없어요.

![[jpa-20-5_껍데기와_원본.svg]]

**코드: 이름이 같은지 비교하는 두 방법**

```java src=Ch20ProxyTest#peek-direct
// 상대의 필드를 직접 읽어요
boolean hasSameName(Dock other) {
    return name.equals(other.name);
}
boolean hasSameNameSafely(Dock other) { return name.equals(other.getName()); }
```

이름이 같은 두 곳인데 `hasSameName`은 `false`였어요. 상대의 필드를 직접 읽었기 때문이에요. **예외도 `SELECT`도 없어요.** `equals`를 만들 때 자주 하는 실수예요. `final` 메서드도 하위 클래스가 재정의할 수 없어서 `null`을 돌려줘요.

그래서 엔티티 안에서도 **상대 객체의 값은 게터로 읽어요**(`other.getName()`). 클래스를 비교해야 하면 `getClass()` 대신 `Hibernate.getClass(o)`를, 진짜 객체가 꼭 필요하면 `Hibernate.unproxy`를 써요.

> [!quote]- 실행 기록 원본: 프록시에 여섯 가지 방법으로 물은 결과
> ```java src=Ch20ProxyTest#peek
> @Entity(name = "Dock") static class Dock {
>     @Id Long id;
>     String name;   // 같은 패키지에서 바로 읽을 수 있어요
>     Dock() {}
>     Dock(Long id, String name) { this.id = id; this.name = name; }
>     String getName() { return name; }
>     // final이라 하위 클래스가 가로챌 수 없어요
>     final String getNameFinal() {
>         return name;
>     }
>     // 상대의 필드를 직접 읽어요
>     boolean hasSameName(Dock other) {
>         return name.equals(other.name);
>     }
>     boolean hasSameNameSafely(Dock other) { return name.equals(other.getName()); }
> }
> ```
>
> **결과**
>
> ```text out=20-field
> 필드 직접 읽기         null
> final 메서드           null
> hasSameName            false
> hasSameNameSafely      true
> 읽은 뒤 필드 직접 읽기 null (읽었나 true)
> unproxy로 꺼낸 원본    정문
> ```

#### `LAZY`라고 적어도 미뤄지지 않을 때가 있어요

| | 표준(Jakarta Persistence 3.2) | Hibernate 7.4 |
|---|---|---|
| `EAGER` | 반드시 함께 읽어야 해요 | 따르지만 **어떻게** 읽는지는 상황마다 달라요 |
| `LAZY` | **힌트**예요. 미리 읽어도 규칙 위반이 아니에요 | 가능하면 미뤄요 |
| 프록시 | 표준에 없는 말이에요 | 하위 클래스 또는 바이트코드 향상으로 구현해요 |
| 닫힌 뒤 접근 | 결과를 정하지 않았어요 | `LazyInitializationException` |

"`LAZY`라고 적었으니 안 읽었겠지"는 추측이에요. 실제로 미루지 못한 세 경우예요.

| 적은 것 | 왜 못 미루나 |
|---|---|
| 긴 본문에 `@Basic(fetch = LAZY)` | 기본 속성은 프록시로 바꿔 끼울 수 없어요 |
| 가리키는 클래스가 `final` | 하위 클래스를 못 만들어요 |
| 주인이 아닌 쪽의 일대일 | 상대가 있는지 없는지 외래키를 봐야 알아요([[#^jpa-15\|15장]]) |

> [!note]- 더 깊이: 이런 곳까지 미루는 바이트코드 향상
> **바이트코드 향상(bytecode enhancement)은** 빌드할 때 Hibernate의 Gradle 플러그인이 엔티티 클래스 파일에 코드를 더 넣는 방법이에요. 필드를 읽는 순간을 엔티티 스스로 알아차려요. 본문을 물었을 때 그 열만 읽었어요.
>
> ```text out=20-lazy-basic
> find 뒤   본문을 읽었나 false, 진짜 클래스인가 true
> 제목 = 브레이크, SELECT 1번
> 본문 = 아주 긴 본문, SELECT 2번
> 
>  1  select m1_0.id,m1_0.title from Manual m1_0 where m1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  select m1_0.body from Manual m1_0 where m1_0.id=?
>       바인딩 1  → 읽은 행 1
>  3  [commit]
> ```
>
> **연관도 달라져요.** 프록시가 아니라 진짜 클래스이고, 필드를 직접 읽어도 DB에서 읽어 왔어요.
>
> ```text out=20-enhanced-reference
> 클래스 Manual, 읽었나 false, SELECT 1번
> 상대의 필드를 직접 비교 true, SELECT 2번
> 
>  1  select r1_0.id,r1_0.manual_id from Repair r1_0 where r1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  select m1_0.id,m1_0.title from Manual m1_0 where m1_0.id=?
>       바인딩 1  → 읽은 행 1
>  3  [commit]
> ```
>
> | | 프록시(기본) | 바이트코드 향상 |
> |---|---|---|
> | 끼어드는 방법 | 하위 클래스가 메서드를 가로채요 | 엔티티의 코드가 직접 확인해요 |
> | `getClass()` | `Station$HibernateProxy` | `Manual` 그대로 |
> | 필드를 직접 읽으면 | `null` | 향상된 클래스 안에서는 읽어 와요 |
> | 기본 속성 미루기 | 못 해요 | 돼요 |
> | 비용 | 준비할 것이 없어요 | 빌드 설정, 만들어진 코드가 소스와 달라요 |
>
> 돌멩이 서비스는 프록시로 충분해요. 긴 본문은 표를 나누거나 DTO로 빼고 읽어요. 향상은 큰 열이 있는 표를 나눌 수 없을 때 생각해요.

> [!quote]- 실행 기록 원본: 미뤄지지 않은 본문과 `final` 클래스
> ```text out=20-ignored
> @Basic(LAZY) 본문이 있는 엔티티를 find
>  1  select n1_0.id,n1_0.body,n1_0.title from Note n1_0 where n1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  [commit]
> 
> LAZY로 적은 final 클래스 연관: 읽었나 true, 클래스 Trail
>  1  select w1_0.id,w1_0.trail_id from Walk w1_0 where w1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  select t1_0.id,t1_0.name from Trail t1_0 where t1_0.id=?
>       바인딩 1  → 읽은 행 1
>  3  [commit]
> ```

#### `EAGER`는 한 번에 읽는다는 약속이 아니에요

"그럼 처음부터 다 읽으면 되지 않나요?" `EAGER`는 `@ManyToOne`의 **기본값**이에요. 대여소를 쓰지 않는 코드로 `find`와 JPQL을 실행했어요.

![[jpa-20-6_EAGER의_두_얼굴.svg]]

`EAGER`는 "돌려주기 전에 다 읽어라"일 뿐이에요. JPQL은 적힌 `from`을 먼저 그대로 실행하고, 약속을 지키려고 나머지를 **하나씩** 읽어요.

JPQL 문장 안에서는 `EAGER`를 끌 방법이 없어요(EntityGraph로 바꾸는 방법은 [[#^jpa-22|22장]]). 반대로 `LAZY`로 두고 필요한 화면에서만 함께 읽는 것은 쉬워요. 그래서 **모든 연관은 `LAZY`로 적고, 필요한 조회에서만 함께 읽어요.**

> [!quote]- 실행 기록 원본: `find`와 JPQL의 SQL
> ```text out=20-eager
> find 한 번
>  1  select et1_0.id,d1_0.id,d1_0.name
>       from EagerTrip et1_0
>       left join Dock d1_0 on d1_0.id=et1_0.dock_id
>       where et1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  [commit]
> 
> JPQL 한 번 (대여 4건, 대여소 3곳)
>  1  select et1_0.id,et1_0.dock_id from EagerTrip et1_0 order by et1_0.id
>       → 읽은 행 4
>  2  select d1_0.id,d1_0.name from Dock d1_0 where d1_0.id=?
>       바인딩 1  → 읽은 행 1
>  3  select d1_0.id,d1_0.name from Dock d1_0 where d1_0.id=?
>       바인딩 2  → 읽은 행 1
>  4  select d1_0.id,d1_0.name from Dock d1_0 where d1_0.id=?
>       바인딩 3  → 읽은 행 1
>  5  [commit]
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 롬복 `@ToString`, `@Data`를 엔티티에 붙여요 | 로그 한 줄이 쿼리 수십 번이 되고, 서로를 가리키는 두 엔티티는 끝없이 서로를 불러 `StackOverflowError`가 나요 | 번호와 기본 속성만 담은 `toString`을 직접 써요 |
| 예외가 나면 `EAGER`로 바꿔요 | 그 엔티티를 읽는 **모든** 조회에 쿼리가 붙어요 | 그 화면의 조회에서만 함께 읽어요 |
| `rental.getStation() != null`로 대여소가 DB에 있는지 확인해요 | 외래키 값만 있으면 프록시는 만들어져요. 제약이 없는 오래된 표에서는 이름을 물을 때 비로소 `EntityNotFoundException`을 만나요 | 외래키 제약을 두거나 존재를 직접 조회해요 |

#### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 번호만 필요하다 | 프록시의 `getId()` 또는 기본 필드 `stationId`. 쿼리가 없어요 |
| 이 화면에서는 이름도 필요하다 | 그 조회에서 fetch join 또는 DTO([[#^jpa-22\|22장]]) |
| 개수만 필요하다 | `count` 쿼리 |
| 읽혔는지 확인한다 | `isLoaded`, `isInitialized` |
| 큰 열을 미룬다 | DTO, 표 분리, 그다음이 바이트코드 향상 |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: "보려고 한 행동이 쿼리를 만들어요" 실험의 `rental.getAttempts()`를 `rental.getStation()`으로 바꾸면 문자열에 붙일 때 `SELECT`가 나갈까요? `Station`에는 `toString`을 만들지 않았어요. 예상하고 실행해 보세요. [[#^ex-20|연습문제 20]] · [[#^sol-20|해설 20]]

**면접 질문**: "지연 로딩은 어떻게 동작하나요?"
- 꼬리 질문: 프록시의 `getId()`는 왜 쿼리를 만들지 않나요? 항상 그런가요?
- 꼬리 질문: `LazyInitializationException`을 만나면 어떻게 고치시겠어요?
- 답과 채점 기준: [[#^iv-20|면접 질문 20]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 연관을 꺼내는 것은 공짜이고, 번호가 아닌 것을 묻거나 컬렉션을 들여다보면 그때 읽어요.
2. `LAZY`는 표준에서 힌트라서, 적용됐는지는 `isLoaded`와 나간 SQL로 확인해요.
3. `EAGER`는 읽는 시점만 약속해요. JPQL에서는 쿼리가 하나씩 더 나가요.

**다음 장으로 넘어갈 기준**: 우리 코드의 한 메서드를 골라, 추가 `SELECT`가 나갈 줄에 표시할 수 있으면 돼요.

#### 출처

- `LAZY`는 힌트, `EAGER`는 요구: [Jakarta Persistence 3.2 명세 11.1.6절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14205), 준영속과 지연 로딩은 [3.3.7절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1982)
- `find`와 쿼리에서 `EAGER`가 다르게 동작하는 이유: [Hibernate 7.4 사용자 안내서 Direct fetching vs. entity queries](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching-direct-vs-query)
- 필드 단위 지연 로딩: [Lazy attribute loading](https://docs.hibernate.org/orm/7.4/userguide/html_single/#BytecodeEnhancement-lazy-loading)
- 안전하지 않은 설정: [hibernate.enable_lazy_load_no_trans](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.enable_lazy_load_no_trans)
- 직접 실행: `Ch20LazyTest` 5개, `Ch20ProxyTest` 3개, `EnhancementTest` 3개 테스트를 MySQL과 PostgreSQL에서 실행했어요

---

### 21장. 대여가 네 건이면 항상 쿼리 다섯 번일까? ^jpa-21

#### 먼저 답부터

**N은 목록의 행 수가 아니에요. 단건 연관은 서로 다른 대상의 수만큼, 컬렉션은 주인의 수만큼 늘어요.**

![[jpa-21-1_모이는_쪽과_안_모이는_쪽.svg]]

- 같은 네 건이라도 **1번, 2번, 3번, 5번, 7번**이 모두 나올 수 있어요.
- 1차 캐시, 배치 크기, 2차 캐시가 숫자를 바꿔요. **한 번에 하나씩만** 바꿔서 재요.
- 쿼리 수가 줄어도 **읽은 행은 그대로**일 수 있어요. 둘을 함께 봐요.

#### 어떤 일이 있었나요

> "N+1은 목록 한 번에 N번이 더 나가는 문제예요. 네 건이면 다섯 번이죠." 면접에서 이렇게 답했더니 물어요. **"대여 네 건이 모두 같은 대여소라면요?"**

이 장을 마치면 코드를 실행하기 전에 쿼리 수를 계산하고, 한 가지 조건만 바꿔 가며 재서 확인할 수 있어요.

먼저 알면 좋은 것: 프록시와 컬렉션이 읽히는 때([[#^jpa-20|20장]])

#### 눈으로 따라가기: 무엇을 읽느냐로 1, 3, 5, 7번이 돼요

5월 18일(한국 날짜)에 끝난 A 지역의 대여 네 건이에요. R04와 R05는 도서관, R02와 R03은 가람역에서 출발했어요.

```text
쿼리 수 = 목록 1
        + (단건 연관) 아직 안 읽은 서로 다른 대상의 수
        + (컬렉션)   아직 안 읽은 주인의 수
```

##### 실행 직전: 네 실험의 숫자를 적어요

요금만 읽기, 대여소 이름 읽기, 결제 시도 읽기, 둘 다 읽기. 각각 몇 번일까요?

**코드: 목록을 받은 뒤 읽는 것만 바꿔요**

```java src=Ch21CountTest#reads
static void basics(List<Rental> rentals)   { rentals.forEach(Rental::getFeeKrw); }
static void stations(List<Rental> rentals) {
    rentals.forEach(r -> r.getStation().getNameKo());
}
static void attempts(List<Rental> rentals) {
    rentals.forEach(r -> r.getAttempts().forEach(p -> p.getAmountKrw()));
}
```

실험마다 **새 영속성 컨텍스트**에서 시작해요. 앞 실험에서 읽은 대여소가 남아 있으면 숫자가 달라지기 때문이에요. 2차 캐시, 쿼리 캐시, 배치 로딩은 꺼져 있어요(이 프로젝트의 기본값).

##### 실행 직후: 계산식과 같아요

| 실험 | 목록 | 대여소 | 결제 | 쿼리 | 읽은 행 |
|---|---|---|---|---|---|
| C1 요금만 | 1 | 0 | 0 | **1번** | 4 |
| C2 대여소 이름 | 1 | 2 | 0 | **3번** | 6 |
| C3 결제 시도 | 1 | 0 | 4 | **5번** | 9 |
| C4 둘 다 | 1 | 2 | 4 | **7번** | 11 |

**정확히 말하면** 결제가 없는 R05도 조회해요. **없다는 것을 알려면 물어봐야** 하니까요. R04의 대여소를 물을 때는 R05가 이미 읽어 둔 도서관이 **1차 캐시**에 있어서 묻지 않았어요. MySQL과 PostgreSQL에서 숫자가 같았어요.

> [!quote]- 실행 기록 원본: 네 실험의 숫자와 일곱 번 나간 SQL
> ```java src=Ch21CountTest#list
> static final String LIST = """
>         select r
>         from Rental r
>         where r.id.tenantId = :tenant
>           and r.rideState = :closed
>           and r.startedUtc >= :fromUtc
>           and r.startedUtc < :untilUtc
>         order by r.startedUtc desc, r.id.rentalId desc""";
> ```
>
> **네 실험**
>
> ```text out=21-c1-c4
> C1 기본 속성만         목록 1 + 대여소 0 + 결제 0 = 1번, 읽은 행 4
> C2 대여소 이름         목록 1 + 대여소 2 + 결제 0 = 3번, 읽은 행 6
> C3 결제 시도           목록 1 + 대여소 0 + 결제 4 = 5번, 읽은 행 9
> C4 대여소와 결제 시도  목록 1 + 대여소 2 + 결제 4 = 7번, 읽은 행 11
> ```
>
> **C4에서 나간 SQL**
>
> ```text out=21-seven
> R05 도서관 시도 0건 성공 0원
> R04 도서관 시도 1건 성공 200원
> R03 가람역 시도 1건 성공 1,000원
> R02 가람역 시도 3건 성공 1,000원
> 
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state=? and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       바인딩 A | CLOSED | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 4
>  2  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R05 | A  → 읽은 행 0
>  3  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S2 | A  → 읽은 행 1
>  4  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R04 | A  → 읽은 행 1
>  5  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R03 | A  → 읽은 행 1
>  6  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  7  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R02 | A  → 읽은 행 3
>  8  [commit]
> ```

#### 대여소의 수만 바꾸면 쿼리 수가 달라져요

![[jpa-21-2_대여소의_수만_바꿔요.svg]]

개발 DB에는 대여소가 세 곳뿐이라 문제가 없다가, 대여소가 수백 곳인 **운영에서 느려지는 이유**이기도 해요.

> [!quote]- 실행 기록 원본: 대여소 한 곳, 두 곳, 네 곳
> ```text out=21-targets
> 대여 4건, 대여소 1곳: 목록 1 + 대여소 1 + 결제 0 = 2번, 읽은 행 5
> 대여 4건, 대여소 2곳: 목록 1 + 대여소 2 + 결제 0 = 3번, 읽은 행 6
> 대여 4건, 대여소 4곳: 목록 1 + 대여소 4 + 결제 0 = 5번, 읽은 행 8
> ```

#### 배치 크기는 왕복을 줄이고 행은 줄이지 않아요

대여소와 결제를 모두 읽는 경우를 기준으로, 조건을 하나씩만 바꿨어요.

| 바꾼 조건 | 대여소 | 결제 | 쿼리 | 읽은 행 | 이유 |
|---|---|---|---|---|---|
| 기준 | 2 | 4 | **7번** | 11 | |
| 대여소를 먼저 읽어 둠 | **0** | 4 | **5번** | 9 | 1차 캐시에 이미 있어요 |
| 같은 컨텍스트에서 두 번째 | **0** | **0** | **1번** | 4 | 연관이 이미 초기화됐어요. **목록은 다시 나가요** |
| 배치 크기 2 | 1 | **2** | **4번** | **11** | 주인 네 건을 두 건씩 묶었어요 |
| 배치 크기 10 | 1 | **1** | **3번** | **11** | 한 번에 다 묶였어요 |
| 서브셀렉트 | 2 | **1** | **4번** | **11** | 컬렉션에만 적용돼요 |

배치와 서브셀렉트가 줄인 것은 왕복 횟수이지 데이터의 양이 아니에요. 두 방법의 SQL은 [[#^jpa-22|22장]]에서 봐요.

> [!quote]- 실행 기록 원본: 조건을 하나씩 바꾼 결과
> ```java src=Ch21CountTest#both
> prepare.accept(em.unwrap(Session.class));     // 조건 하나만 바꿔요
> List<Rental> rentals = list();
> stations(rentals);
> attempts(rentals);
> ```
>
> **결과**
>
> ```text out=21-controls
> 기준(하나씩)                  목록 1 + 대여소 2 + 결제 4 = 7번, 읽은 행 11
> 대여소를 먼저 읽어 둠         목록 1 + 대여소 0 + 결제 4 = 5번, 읽은 행 9
> 같은 컨텍스트에서 두 번째로   목록 1 + 대여소 0 + 결제 0 = 1번, 읽은 행 4
> 배치 크기 2                   목록 1 + 대여소 1 + 결제 2 = 4번, 읽은 행 11
> 배치 크기 10                  목록 1 + 대여소 1 + 결제 1 = 3번, 읽은 행 11
> 서브셀렉트                    목록 1 + 대여소 2 + 결제 1 = 4번, 읽은 행 11
> ```

#### 2차 캐시는 다른 프로그램이 바꾼 값을 몰라요

1차 캐시는 트랜잭션과 함께 사라져요. **2차 캐시**는 여러 세션이 함께 쓰는 별도의 저장소예요. 자주 읽고 거의 바뀌지 않는 대여소에만 켰더니 두 번째 요청의 대여소 조회가 2번에서 0번이 됐어요. 그사이 다른 프로그램이 DB를 직접 고쳤어요.

![[jpa-21-3_캐시가_모르는_것.svg]]

캐시는 "지금 DB의 값"이라는 약속을 하나 내놓아야 해요. 그래서 N+1을 고치는 **첫 번째 방법이 되지 않아요.** 언제 쓰는지는 [[#^jpa-29|29장]]에서 봐요.

> [!quote]- 실행 기록 원본: 2차 캐시를 켠 엔티티와 결과
> ```java src=Ch21CacheTest#cached
> @Entity(name = "Stop") @Cacheable @Cache(usage = CacheConcurrencyStrategy.READ_WRITE)
> static class Stop {   // 자주 읽고 거의 안 바뀌는 대여소
>     @Id Long id; String name;
>     Stop() {} Stop(Long id, String name) { this.id = id; this.name = name; }
>     String getName() { return name; }
> }
> ```
>
> **결과**
>
> ```text out=21-second-level
> 1번째 요청: 목록 1번 + 대여소 2번
> 2번째 요청: 목록 1번 + 대여소 0번
> 다른 프로그램이 DB에서 '중앙역'으로 바꾼 뒤 읽은 이름: 가람역
> ```

#### "쿼리는 한 번"이라는 통계가 N+1을 숨겨요

![[jpa-21-4_서로_다른_숫자.svg]]

Hibernate의 `getQueryExecutionCount()`는 **JPQL이나 Criteria를 실행한 횟수**만 세요. 지연 로딩으로 나간 조회는 빠져요. 전체를 보려면 `getPrepareStatementCount()`나 JDBC 경계의 기록을 써요.

가설과 다른 숫자가 나왔다면 이 순서로 확인하세요.

1. 연관이 정말 `LAZY`인가, 프록시가 만들어졌나([[#^jpa-20|20장]])
2. 같은 컨텍스트에서 먼저 읽은 것이 있나
3. `default_batch_fetch_size`나 `@BatchSize`가 켜져 있나
4. 2차 캐시나 쿼리 캐시가 켜져 있나
5. 로그가 배치 문장이나 다른 스레드의 SQL을 빠뜨리지 않나

> [!quote]- 실행 기록 원본: 기록장과 Hibernate 통계
> ```text out=21-statistics
> JDBC 기록장   목록 1 + 대여소 2 + 결제 4 = 7번, 읽은 행 11
> 준비한 문장   7
> 쿼리 실행     1  (JPQL을 실행한 횟수만 세요)
> 엔티티 추가 조회 2, 컬렉션 추가 조회 4
> 읽은 엔티티   11
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 테스트 데이터가 한 곳만 가리켜요 | 대여 100건이 모두 "테스트 대여소"라면 추가 쿼리가 한 번이에요. 테스트는 통과하고 운영에서 느려요 | **서로 다른 대상**을 넣고 쿼리 수를 확인해요 |
| N+1을 `EAGER`로 고쳐요 | JPQL에서는 쿼리 수가 그대로이거나 늘고, 쓰지 않는 화면까지 느려져요 | 그 조회에서만 함께 읽어요 |
| 서비스 테스트 전체에서 쿼리 수를 세요 | 준비하며 읽은 대여소가 1차 캐시에 남아서 적게 나와요 | 재는 구간 앞에서 `flush`와 `clear`를 하거나 새 트랜잭션을 열어요 |
| 쿼리 수를 줄이는 것만 목표로 삼아요 | 세 번이 한 번보다 빠를 수 있어요 | 다음 장처럼 행 수와 함께 재요 |

#### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 추가 조회의 원인을 모르겠다 | 기준 실험 하나를 만들고 조건을 하나씩 바꿔요 |
| 고친 것이 되돌아가지 않게 한다 | "이 조회는 SELECT 2번 이하"를 테스트로 남겨요 |
| 대상이 적고 거의 안 바뀐다 | 먼저 읽어 두거나, 근거가 있으면 2차 캐시 |
| 그 밖의 대부분 | 배치 크기 설정을 기본으로, 화면별로 fetch join이나 DTO([[#^jpa-22\|22장]]) |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 6월의 대여가 1,000건이고, 대여소는 40곳, 배치 크기는 100이에요. 대여소 이름과 결제 시도를 모두 읽으면 쿼리는 몇 번일까요? 배치를 끄면 몇 번일까요? 계산식을 써서 답하고 실습 코드로 작은 규모에서 확인해 보세요. [[#^ex-21|연습문제 21]] · [[#^sol-21|해설 21]]

**면접 질문**: "N+1 문제가 무엇인지, N이 정확히 무엇인지 설명해 보세요."
- 꼬리 질문: 대여 네 건이 모두 같은 대여소를 가리키면 쿼리는 몇 번인가요?
- 꼬리 질문: 쿼리가 한 번뿐인데 N+1이 숨어 있을 수 있나요? 무엇을 보고 확인하나요?
- 답과 채점 기준: [[#^iv-21|면접 질문 21]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 단건 연관은 서로 다른 대상의 수만큼, 컬렉션은 주인의 수만큼 추가 조회가 나가요.
2. 1차 캐시, 배치 크기, 2차 캐시가 숫자를 바꾸니 한 번에 하나씩만 바꿔서 재요.
3. 쿼리 수가 줄어도 읽은 행이 그대로일 수 있어요. 둘을 함께 봐요.

**다음 장으로 넘어갈 기준**: 목록 화면 하나를 골라 추가 쿼리 수를 계산하고, 실제로 재서 맞으면 돼요. 틀렸다면 숫자를 바꾸는 다섯 가지 가운데 무엇 때문인지 찾으세요.

#### 출처

- 배치 로딩과 서브셀렉트: [Hibernate 7.4 사용자 안내서 Batch fetching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching-batch), [FetchMode.SUBSELECT](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching-fetchmode-subselect)
- 2차 캐시: [Hibernate 7.4 사용자 안내서 Entity cache](https://docs.hibernate.org/orm/7.4/userguide/html_single/#caching-entity), 표준의 정의는 [Jakarta Persistence 3.2 명세 3.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a3061)
- 직접 실행: `Ch21CountTest` 5개, `Ch21CacheTest` 1개 테스트. 두 DB에서 쿼리 수가 같았어요. 2차 캐시는 Hibernate JCache 연동과 Caffeine으로 확인했어요

---

### 22장. 쿼리 한 번이 언제 더 비쌀까? ^jpa-22

#### 먼저 답부터

**쿼리 횟수는 왕복 비용이고, 행과 열은 옮기는 비용이에요. 컬렉션 둘을 한 번에 조인하면 행이 곱해져요.**

![[jpa-22-1_곱하기와_더하기.svg]]

- 비싼지 알려면 **쿼리 수, 행 수, 칸 수**(행 × 열)를 함께 봐요.
- 단건 연관은 조인하고, **컬렉션은 배치로 묶는 것**이 엔티티 조회의 안전한 기본이에요.
- 보여 주기만 할 값은 DTO로 읽어요. 엔티티의 컬렉션은 **전부 읽거나 안 읽거나** 둘 중 하나예요.

#### 어떤 일이 있었나요

> N+1을 없애려고 결제와 사진을 모두 fetch join했어요. 쿼리는 41번에서 1번으로 줄었는데 **화면은 더 느려졌어요.** DB가 보낸 행이 820건에서 8,000건으로 늘어 있었어요.

이 장을 마치면 연관을 읽는 일곱 가지 방법을 같은 조건에서 비교하고, 화면에 맞는 것을 고를 수 있어요.

먼저 알면 좋은 것: 쿼리 수 계산식([[#^jpa-21|21장]])

#### 눈으로 따라가기: 쿼리가 가장 적은 방법이 가장 많이 옮겼어요

결제가 세 건인 R02는 요금, 시각, 이용자, 대여소 이름이 세 번 반복돼요.

![[jpa-22-2_여섯_행이_네_건으로.svg]]

##### 실행 직전: 가장 적은 것은 무엇일까요?

앞 장처럼 대여 네 건의 대여소 이름과 결제 시도를 모두 읽어요. 쿼리 수, 읽은 행, 읽은 칸에서 1등이 모두 같을까요?

**코드: 연관 둘을 한 번에 조인**

```java src=Ch22FetchTest#ways-join
measure(log, "fetch join 둘           ", em -> bind(em.createQuery(
        "select r from Rental r join fetch r.station left "
                + "join fetch r.attempts " + WHERE, Rental.class))
                .getResultList());
```

**대여소만 조인하고 결제는 배치로**

```java src=Ch22FetchTest#ways-balance
measure(log, "대여소만 fetch join+배치", em -> {
    em.unwrap(Session.class).setFetchBatchSize(10);
    return bind(em.createQuery("select r from Rental r join fetch r.station "
            + WHERE, Rental.class)).getResultList();
});
```

**성공한 결제의 합계만 DTO로**

```java src=Ch22FetchTest#paid
List<PaidRow> rows = bind(em.createQuery("""
        select new pebble.part6.Ch22FetchTest$PaidRow(r.id.rentalId, s.nameKo,
            coalesce((select sum(p.amountKrw) from PaymentAttempt p
            where p.rental = r and p.payState = CAPTURED), 0L))
        from Rental r join r.station s
        """ + WHERE, PaidRow.class)).getResultList();
```

##### 실행 직후: 1등이 서로 달라요

| 방법 | 쿼리 | 행 | 칸 | 결제 객체 |
|---|---|---|---|---|
| 하나씩 지연 로딩 | 7번 | 11 | 59 | 5개 |
| fetch join 둘 | **1번** | 6 | **90** | 5개 |
| EntityGraph | **1번** | 6 | **90** | 5개 |
| 배치 로딩(10) | 3번 | 11 | 59 | 5개 |
| 서브셀렉트 | 4번 | 11 | 59 | 5개 |
| 대여소만 fetch join + 배치 | 2번 | 9 | 65 | 5개 |
| 전용 DTO(성공액만) | **1번** | **4** | **12** | **0개** |

네 건에서는 의미 없는 차이지만, 자식이 많아질수록 벌어져요. **대여소만 조인하고 결제를 배치로** 읽으면 컬렉션이 늘어도 곱해지지 않아요. 성공액만 보여 주는 화면이라면 결제 객체를 읽을 이유가 없어요.

> [!quote]- 실행 기록 원본: 일곱 방법의 코드와 결과
> ```java src=Ch22FetchTest#ways
> measure(log, "fetch join 둘           ", em -> bind(em.createQuery(
>         "select r from Rental r join fetch r.station left "
>                 + "join fetch r.attempts " + WHERE, Rental.class))
>                 .getResultList());
> measure(log, "EntityGraph             ", em -> {
>     EntityGraph<Rental> graph = em.createEntityGraph(Rental.class);
>     graph.addAttributeNodes("station", "attempts");
>     return bind(em.createQuery("select r from Rental r " + WHERE, Rental.class))
>             .setHint("jakarta.persistence.fetchgraph", graph).getResultList();
> });
> measure(log, "배치 로딩(10)           ", em -> {
>     em.unwrap(Session.class).setFetchBatchSize(10);
>     return bind(em.createQuery("select r from Rental r " + WHERE, Rental.class))
>             .getResultList();
> });
> measure(log, "서브셀렉트              ", em -> {
>     em.unwrap(Session.class).setSubselectFetchingEnabled(true);
>     return bind(em.createQuery("select r from Rental r " + WHERE, Rental.class))
>             .getResultList();
> });
> measure(log, "대여소만 fetch join+배치", em -> {
>     em.unwrap(Session.class).setFetchBatchSize(10);
>     return bind(em.createQuery("select r from Rental r join fetch r.station "
>             + WHERE, Rental.class)).getResultList();
> });
> ```
>
> **결과**
>
> ```text out=22-ways
> 하나씩 지연 로딩         쿼리 7번, 행 11, 칸 59, 결과 4건, 결제 객체 5개
> fetch join 둘            쿼리 1번, 행  6, 칸 90, 결과 4건, 결제 객체 5개
> EntityGraph              쿼리 1번, 행  6, 칸 90, 결과 4건, 결제 객체 5개
> 배치 로딩(10)            쿼리 3번, 행 11, 칸 59, 결과 4건, 결제 객체 5개
> 서브셀렉트               쿼리 4번, 행 11, 칸 59, 결과 4건, 결제 객체 5개
> 대여소만 fetch join+배치 쿼리 2번, 행  9, 칸 65, 결과 4건, 결제 객체 5개
> 전용 DTO(성공액만)       쿼리 1번, 행  4, 칸 12, 결과 4건, 결제 객체 0개
> ```

#### fetch join은 이 조회에서만 연관을 채워요

`join fetch`는 "조인한 상대를 결과에 담지 말고, **연관 필드를 채우는 데 써라**"라는 뜻이에요. SQL은 여섯 행인데 돌려받은 대여는 네 건이었어요. DB가 아니라 **Hibernate가 메모리에서** 접었어요.

**정확히 말하면** 표준의 설명은 달라요. 명세는 부서 하나에 직원이 다섯이면 그 부서를 가리키는 참조가 다섯 개 온다고 적어요. 다른 구현이나 Hibernate 5에서는 여섯 건이 와요. 오래된 글에 `select distinct`가 꼭 붙어 있는 이유예요.

**`fetch`를 빠뜨리면** 조인은 하지만 결제를 읽지 않아요. SQL의 `select`에 결제 열이 없었어요. 나중에 결제를 물으면 다시 네 번 나가니 N+1을 고치지 못해요.

결제가 없는 대여도 남기려면 **왼쪽 조인**이어야 해요.

![[jpa-22-3_목록에서_사라진_대여.svg]]

컬렉션은 `left join fetch`가 기본이고, `optional = false`인 단건 연관(대여소)은 `join fetch`로 충분해요.

> [!quote]- 실행 기록 원본: `fetch`가 있을 때와 없을 때
> ```text out=22-rows
> fetch join: 돌려받은 대여 4건
>  1  select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.ride_state=? and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc,a1_0.attempt_id
>       바인딩 A | CLOSED | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 6
> 
> fetch 없는 join: 돌려받은 대여 4건 [R05, R04, R03, R02]
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.ride_state=? and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       바인딩 A | CLOSED | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 6
> ```
>
> **왼쪽 조인과 안쪽 조인**
>
> ```text out=22-inner
> left join fetch r.attempts [R05, R04, R03, R02]
> join fetch r.attempts      [R04, R03, R02]
> ```

#### fetch join에 조건을 걸면 거짓말하는 목록이 돼요

"성공한 결제만 보여 주세요." 그래서 fetch join한 결제에 조건을 걸었어요.

![[jpa-22-4_일부만_담긴_목록.svg]]

같은 트랜잭션의 **다른 코드**가 같은 대여를 찾으면 1차 캐시의 그 객체를 받아요. 이 목록이 일부라는 표시는 어디에도 없어요.

표준은 아예 fetch join한 대상에 **별명을 붙이지 못하게** 했어요. Hibernate는 허용하지만, 안내서에서 조건을 거는 것은 대개 나쁜 생각이라고 말해요. 일부만 필요하면 결제를 직접 조회하거나 DTO로 받으세요.

> [!quote]- 실행 기록 원본: 조건을 건 fetch join
> ```java src=Ch22FetchTest#partial
> Rental partial = em.createQuery("""
>         select r from Rental r left join fetch r.attempts p
>         where r.id = :id and p.payState = CAPTURED""", Rental.class)
>         .setParameter("id", new RentalId("A", "R02")).getSingleResult();
> // 같은 트랜잭션의 다른 코드
> Rental again = em.find(Rental.class, new RentalId("A", "R02"));
> ```
>
> **결과**
>
> ```text out=22-partial
> 결제 시도 2건 (DB에는 3건)
> 다른 코드가 본 결제 시도 2건, 실패한 시도 0건
>  1  select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       where (r1_0.rental_id,r1_0.tenant_id)=(?,?) and a1_0.pay_state='CAPTURED'
>       order by a1_0.attempt_id
>       바인딩 R02 | A  → 읽은 행 2
>  2  [commit]
> ```

#### EntityGraph는 무엇을 읽을지 쿼리 밖에서 정해요

JPQL은 그대로 두고 "이 연관도 함께"를 따로 적어요. Spring Data에서는 애너테이션 한 줄이에요.

**코드: 대여소와 결제도 함께 읽기**

```java src=Ch22FetchTest#repo
interface Rentals extends Repository<Rental, RentalId> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"station", "attempts"})
    List<Rental> findByIdTenantIdAndRideStateOrderByIdRentalId(String tenantId,
            RideState state);
}
```

결제는 왼쪽 조인, `optional = false`인 대여소는 안쪽 조인을 골라 썼어요. 지도(graph)를 넘기는 방법은 두 가지예요. 구역은 `EAGER`, 브랜드는 `LAZY`로 매핑하고 비교했어요.

![[jpa-22-5_지도에_브랜드만_적으면.svg]]

| | 적은 것 | 적지 않은 것 |
|---|---|---|
| `fetchgraph` | 읽어요 | `LAZY`로 취급해요. 매핑이 `EAGER`여도요 |
| `loadgraph` | 읽어요 | 매핑에 적힌 대로 해요 |

**정확히 말하면** 표준은 적은 것보다 **더 읽는 것을 허용해요.** "안 읽힌다"는 보장이 아니에요. Spring Data의 `@EntityGraph`는 기본이 `FETCH`예요. 모든 연관을 `LAZY`로 매핑했다면 두 방법의 결과가 같아요.

fetch join과 EntityGraph는 이 예에서 SQL이 거의 같아요. 조건이나 정렬에 연관을 쓰면 fetch join이, 같은 조회 메서드를 화면마다 다르게 채우고 싶으면 EntityGraph가 편해요.

> [!quote]- 실행 기록 원본: `@EntityGraph`의 SQL과 두 지도의 차이
> ```text out=22-spring
> 대여 6건
>  1  select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.ride_state=?
>       order by r1_0.rental_id,a1_0.attempt_id
>       바인딩 A | CLOSED  → 읽은 행 8
> ```
>
> **두 지도의 차이**
>
> ```text out=22-graphs
> 없음         구역(EAGER) 읽음 true, 브랜드(LAZY) 읽음 false, SELECT 2번
> fetchgraph 구역(EAGER) 읽음 false, 브랜드(LAZY) 읽음 true, SELECT 1번
> loadgraph  구역(EAGER) 읽음 true, 브랜드(LAZY) 읽음 true, SELECT 2번
> ```

#### 배치 로딩은 기다리는 주인을 함께 물어요

지연 로딩을 그대로 두고, 하나를 읽을 때 **기다리는 다른 것들도 함께** 읽어요.

![[jpa-22-6_기다리는_것도_함께.svg]]

**설정: 한 번에 묶을 주인의 수**

```yaml
spring:
  jpa:
    properties:
      hibernate:
        default_batch_fetch_size: 100     # 100을 바꿔 보며 재세요
```

어떤 화면에서 fetch join을 빠뜨려도 피해가 "N번"에서 "N ÷ 크기"번으로 줄어드는 **안전망**이에요.

**서브셀렉트**는 번호를 나열하는 대신 **처음 쿼리를 서브쿼리로 다시 실행**해요. 주인이 아주 많아도 한 번이지만, 첫 목록을 만든 쿼리가 무거우면 그 비용을 한 번 더 내요. 페이지로 나눈 목록에서는 배치가 예측하기 쉬워요.

> [!note]- 더 깊이: 두 DB가 번호를 보내는 모양
> MySQL은 배치 크기(5)만큼 물음표를 만들고 남는 자리를 `null`로 채워요. 물음표 개수가 늘 같아야 준비한 문장을 다시 쓸 수 있어서예요.
>
> ```text out=22-batch-sql
>  1  select sr1_0.id from SetRide sr1_0 order by sr1_0.id
>       → 읽은 행 3
>  2  select c1_0.ride_id,c1_0.id from SetCharge c1_0 where c1_0.ride_id in (?,?,?,?,?)
>       바인딩 1 | 2 | 3 | null | null  → 읽은 행 3
>  3  [commit]
> ```
>
> **PostgreSQL은 배열 하나로 보내서** 채울 자리가 없어요.
>
> ```text out=postgres/22-batch-sql
>  1  select sr1_0.id from SetRide sr1_0 order by sr1_0.id
>       → 읽은 행 3
>  2  select c1_0.ride_id,c1_0.id from SetCharge c1_0 where c1_0.ride_id = any (?)
>       바인딩 {"1","2","3"}  → 읽은 행 3
>  3  [commit]
> ```
>
> 다만 키가 두 열이면(돌멩이 서비스의 대여처럼) PostgreSQL에서도 `in ((?,?),(?,?),…)` 모양이에요. 배치 크기를 100으로 하면 물음표가 200개가 돼요.

#### 컬렉션 두 개를 한 번에 읽으면 목록이 부풀어요

대여에 결제 목록과 사진 목록이 있고 둘 다 `List`예요. 함께 fetch join했더니 Hibernate가 `MultipleBagFetchException`으로 거절했어요.

순서 열이 없는 `List`를 **bag(가방)이라고** 불러요. 순서도 없고 중복도 허용하는 모음이에요. 같은 결제가 네 번 보일 때 "정말 네 번 들어 있는 것"인지 "사진 때문에 반복된 것"인지 가방만 보고는 알 수 없어요.

인터넷에는 "하나를 `Set`으로 바꾸면 됩니다"라는 답이 많아요. 사진을 `Set`으로 바꿔 봤어요.

![[jpa-22-7_세_건이_열두_개로.svg]]

예외는 사라졌는데 이 목록으로 금액을 더하면 **네 배**예요. 예외가 났을 때보다 위험해요. 둘 다 `Set`으로 바꾸면 개수는 맞지만 DB는 여전히 12행을 보내요.

첫 화면의 규모(대여 20건, 결제와 사진 20씩)로 시간도 쟀어요.

| 읽는 방법 | 쿼리 | 읽은 행 | MySQL | PostgreSQL |
|---|---|---|---|---|
| 한 번에(fetch join 둘) | 1번 | 8,000 | 17.4ms | 12.3ms |
| 나눠서(배치 100) | 3번 | 820 | **8.0ms** | **8.1ms** |

같은 컴퓨터의 컨테이너 DB에서 31번 실행한 중앙값이라 여러분의 환경과 달라요. DB가 멀어서 왕복이 비싸면 차이가 줄고, 자식이 많아지면 벌어져요. **곱셈이 되는지**는 환경과 상관없어요.

> [!quote]- 실행 기록 원본: 가방 둘, 가방과 집합, 시간 비교
> ```java src=Ch22CollectionsTest#two-bags
> @Entity(name = "Ride") static class Ride {
>     @Id Long id;
>     // 순서 열이 없는 List, 곧 bag이에요
>     @OneToMany(mappedBy = "ride") List<Charge> charges = new ArrayList<>();
>     @OneToMany(mappedBy = "ride") List<Photo> photos = new ArrayList<>();
>     Ride() {}
>     Ride(Long id) { this.id = id; }
> }
> ```
>
> **가방 둘을 함께 읽은 결과**
>
> ```text out=22-bags
> MultipleBagFetchException: cannot simultaneously fetch multiple bags: [Ride.charges, Ride.photos]
> ```
>
> **사진만 `Set`으로 바꾼 엔티티**
>
> ```java src=Ch22CollectionsTest#bag-and-set
> @Entity(name = "SetRide") static class SetRide {
>     @Id Long id;
>     // bag
>     @OneToMany(mappedBy = "ride") List<SetCharge> charges = new ArrayList<>();
>     // 집합
>     @OneToMany(mappedBy = "ride") Set<SetPhoto> photos = new LinkedHashSet<>();
>     SetRide() {}
>     SetRide(Long id) { this.id = id; }
> }
> ```
>
> **결과**
>
> ```text out=22-cartesian
> 결제 3건, 사진 4장을 저장했어요
> SQL이 읽은 행 12, 대여 1건, 결제 목록 12개, 사진 집합 4개
> ```
>
> **시간을 비교한 코드**
>
> ```java src=Ch22CollectionsTest#one-or-three
> Read one = em ->
>         em.createQuery("select r from SetRide r left join fetch r.charges "
>                 + "left join fetch r.photos", SetRide.class).getResultList();
> Read three = em -> {
>     em.unwrap(Session.class).setFetchBatchSize(100);
>     List<SetRide> rides = em.createQuery("select r from SetRide r",
>             SetRide.class).getResultList();
>     rides.forEach(r -> { r.charges.size(); r.photos.size(); });
>     return rides;
> };
> ```
>
> **결과**
>
> ```text out=22-one-or-three
> 한 번에(fetch join 둘) 쿼리 1번, 읽은 행 8,000, 31번 실행한 중앙값 17.4ms
> 나눠서(배치 100)       쿼리 3번, 읽은 행 820, 31번 실행한 중앙값 8.0ms
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 모든 저장소 메서드에 fetch join을 붙여요 | 요금만 바꾸는 코드도 결제까지 읽어요 | 화면마다 필요한 조회를 따로 둬요 |
| 중복이 생기면 `Set`으로 바꿔요 | 읽은 행은 그대로이고 `equals`가 필요해요. 가방과 섞이면 조용히 틀려요 | 컬렉션을 나눠서 읽어요 |
| `select distinct`로 중복을 없앴다고 생각해요 | Hibernate 6부터 엔티티 중복은 이미 접혀요. `distinct`는 DB가 모든 열을 비교하는 일만 더할 수 있어요. DTO로 조인한 결과의 중복은 접히지 않아요 | DTO의 중복은 [[#^jpa-32\|32장]]처럼 고쳐요 |
| 배치 크기를 1,000으로 올려요 | 물음표가 많아지고, 하나만 필요할 때도 천 개를 끌고 와요 | 100 안팎에서 시작해 재면서 정해요 |

#### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 단건 연관(대여소) | fetch join. 행이 늘지 않아요 |
| 컬렉션 하나, 목록이 짧다 | `left join fetch` 또는 배치 |
| 컬렉션 둘 이상 | 단건만 조인하고 컬렉션은 배치로 |
| 컬렉션 + 페이지 | [[#^jpa-23\|23장]]의 방법 |
| 보여 주기만 한다 | DTO. 합계는 DB에서 계산해요 |
| 컬렉션의 일부만 필요하다 | 자식을 직접 조회해요. 엔티티의 컬렉션을 거르지 않아요 |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 결제 3건과 사진 4장을 함께 읽는 실험에서 `charges`도 `Set`으로 바꾸면 결제 목록은 몇 개, SQL이 읽은 행은 몇 행이 될까요? [[#^ex-22|연습문제 22]] · [[#^sol-22|해설 22]]

**면접 질문**: "N+1을 해결하는 방법들을 비교해 보세요."
- 꼬리 질문: 컬렉션 두 개를 동시에 fetch join하면 어떤 일이 생기나요?
- 꼬리 질문: fetch join한 컬렉션에 조건을 걸면 왜 위험한가요?
- 답과 채점 기준: [[#^iv-22|면접 질문 22]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 쿼리 수, 행 수, 칸 수를 함께 봐야 비싼지 알 수 있어요.
2. 단건은 조인하고 컬렉션은 배치로 묶는 것이 엔티티 조회의 안전한 기본이에요.
3. 엔티티의 컬렉션은 전부 읽거나 안 읽거나 둘 중 하나로 둬요.

**다음 장으로 넘어갈 기준**: 화면 하나를 골라 두 가지 방법의 쿼리 수와 행 수를 계산하고, 왜 하나를 골랐는지 말할 수 있으면 돼요.

#### 출처

- fetch join의 의미, 별명 금지, 참조가 자식 수만큼 온다는 설명: [Jakarta Persistence 3.2 명세 4.4.5.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a4931)
- fetchgraph와 loadgraph: [명세 3.8.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2814)
- 중복 제거와 `distinct`, 조건을 건 fetch join, 컬렉션 곱집합: [Hibernate 7.4 사용자 안내서 join fetch](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-explicit-fetch-join), 같은 문서의 17.9.2절 distinct
- `@EntityGraph`의 기본값: [Spring Data JPA 4.1 참고 문서](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/query-methods.html)
- 직접 실행: `Ch22FetchTest` 5개, `Ch22CollectionsTest` 5개 테스트. 시간은 준비 실행 30번 뒤 31번의 중앙값이고, 같은 컴퓨터의 컨테이너 DB라서 다른 환경의 값으로 쓰지 마세요

---

### 23장. 결제 내역까지 읽으면서 대여 두 건씩 정확히 나누려면? ^jpa-23

#### 먼저 답부터

**순서가 하나로 정해져야 페이지가 정확해요. 시각이 같을 수 있으면 번호까지 정렬과 커서에 넣어요.**

![[jpa-23-1_경계에_걸린_같은_시각.svg]]

- 커서에는 **정렬에 쓴 값을 모두** 담아요.
- 컬렉션은 **페이지를 나눈 뒤에** 읽어요. 먼저 조인하면 대여가 아니라 결제까지 합친 행을 자르게 돼요.
- fetch join과 페이지를 함께 쓴 결과는 **버전과 정렬에 따라** 달라요. SQL과 경고를 확인해요.

#### 어떤 일이 있었나요

> 목록을 두 건씩 나눴어요. 첫 쪽은 R05와 R04, 다음 쪽을 눌렀더니 R02만 있어요. **R03은 어디로 갔을까요?** 결제 목록까지 함께 읽었더니 이번에는 로그에 경고가 찍혔어요.

이 장을 마치면 빠지거나 겹치지 않는 페이지를 만들고, 결제 내역이 온전히 담겼는지 증명할 수 있어요.

먼저 알면 좋은 것: fetch join과 배치 로딩([[#^jpa-22|22장]])

#### 눈으로 따라가기: 시각과 번호를 함께 들고 다녀요

R04와 R03은 시각이 같아요. "R04의 시각보다 **이른** 대여"를 찾으면 R03은 이르지 않아서 빠져요.

##### 실행 직전: 두 번째 쪽에는 무엇이 나올까요?

두 건씩 읽을 때 1쪽의 커서에 담길 값을 적어 보세요.

**코드: 마지막으로 본 대여의 위치**

```java src=RentalPages#cursor
/** 다음 페이지를 어디서부터 읽을지예요. 시각이 같을 수 있어서 번호를 함께 들고 다녀요. */
public record Cursor(Instant startedUtc, String rentalId) {
    static Cursor of(Rental last) {
        return new Cursor(last.getStartedUtc(), last.getId().getRentalId());
    }
}

// next가 null이면 마지막이에요
public record Slab(List<Rental> rentals, Cursor next) {}
```

**커서 뒤의 대여만 고르는 조건**

```java src=RentalPages#cursor-after
String after = cursor == null ? "" : """
          and (r.startedUtc < :startedUtc
               or (r.startedUtc = :startedUtc and r.id.rentalId < :rentalId))
        """;
```

**하나 더 읽어서 다음이 있는지 알기**

```java src=RentalPages#keyset-next
List<Rental> found = query.getResultList();
List<Rental> page = found.size() > size ? found.subList(0, size) : found;
return new Slab(page, found.size() > size ? Cursor.of(page.getLast()) : null);
```

##### 실행 직후: 빠진 대여가 없어요

| 읽은 쪽 | 대여 | 다음 커서 |
|---|---|---|
| 1쪽 | R05, R04 | 2026-05-18T00:00:00Z, **R04** |
| 2쪽 | **R03**, R02 | 없음 |
| 시각만 담은 커서의 2쪽 | R02 | |

시각만 쓰면 **오류도 경고도 없이** R03이 사라져요. 이용자가 "내 대여가 없어요"라고 말해 줘야 알 수 있어요. (그림의 시각은 한국 시각, 커서는 UTC예요.)

정렬에 번호를 넣는 것은 커서를 쓰지 않을 때도 필요해요. 같은 시각의 순서를 DB가 매번 똑같이 준다는 보장이 없어서, 1쪽과 2쪽에 같은 대여가 나오거나 아예 안 나올 수 있어요.

> [!quote]- 실행 기록 원본: 커서로 읽는 코드 전체와 결과
> ```java src=RentalPages#keyset
> /** 커서 뒤의 대여를 size개 읽어요. 하나 더 읽어 보고 다음이 있는지 알아내요. */
> @Transactional(readOnly = true)
> public Slab closedAfter(String tenantId, Period period, Cursor cursor, int size) {
>     String after = cursor == null ? "" : """
>               and (r.startedUtc < :startedUtc
>                    or (r.startedUtc = :startedUtc and r.id.rentalId < :rentalId))
>             """;
>     var query = em.createQuery("""
>             select r from Rental r
>             where r.id.tenantId = :tenantId and r.rideState = CLOSED
>               and r.startedUtc >= :from and r.startedUtc < :until
>             """ + after + "order by r.startedUtc desc, r.id.rentalId desc",
>                     Rental.class)
>             .setParameter("tenantId", tenantId).setParameter("from", period.from())
>             .setParameter("until", period.until())
>             .setMaxResults(size + 1);
>     if (cursor != null)
>         query.setParameter("startedUtc", cursor.startedUtc())
>         .setParameter("rentalId", cursor.rentalId());
> 
>     List<Rental> found = query.getResultList();
>     List<Rental> page = found.size() > size ? found.subList(0, size) : found;
>     return new Slab(page, found.size() > size ? Cursor.of(page.getLast()) : null);
> }
> ```
>
> **결과**
>
> ```text out=23-keyset
> 1쪽 [R05, R04], 다음 커서 Cursor[startedUtc=2026-05-18T00:00:00Z, rentalId=R04]
> 2쪽 [R03, R02], 다음 커서 null
> 
> 2쪽을 읽은 SQL
> select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<? and (r1_0.started_utc<? or (r1_0.started_utc=? and r1_0.rental_id<?))
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 2026-05-18T00:00:00Z | 2026-05-18T00:00:00Z | R04 | 3  → 읽은 행 2
> 
> R04 다음을 시각만으로 찾으면 [R02]
> ```

#### 전체 수를 보여 주려면 쿼리가 하나 더 필요해요

![[jpa-23-2_다음이_있는지_아는_법.svg]]

| 이름 | 다음 쪽을 찾는 방법 | 알 수 있는 것 |
|---|---|---|
| `Page` | 앞의 N건을 건너뛰어요(offset) | 내용, 다음 여부, **전체 수** |
| `Slice` | 앞의 N건을 건너뛰어요(offset) | 내용, 다음 여부 |
| `Window` + 키셋 | 마지막으로 본 값의 **다음**을 찾아요 | 내용, 다음 여부, 다음 커서 |

**코드: `Page`는 전체 수까지**

```java src=Ch23PageTest#repo-page
Page<Rental> page(String tenantId, Instant from, Instant until,
        Pageable pageable);
```

**`Slice`는 다음이 있는지만**

```java src=Ch23PageTest#repo-slice
Slice<Rental> slice(String tenantId, Instant from, Instant until,
        Pageable pageable);
```

건수가 많은 표에서는 `count`가 목록보다 느릴 때가 많아요. 조건에 맞는 행을 끝까지 세야 하니까요. "더 보기" 버튼이라면 `Slice`로 충분해요. 첫 쪽에 전부 들어오면(크기 10) `Page`도 `count`를 생략해요.

**정확히 말하면** `@Query`에 fetch join이 있으면 Spring Data가 `count` 쿼리에서 **fetch join을 빼고** 만들어요. 자동으로 만든 문장이 틀리거나 느리면 `countQuery`로 직접 적어요.

> [!quote]- 실행 기록 원본: `Page`와 `Slice`의 SQL, fetch join이 있을 때의 `count`
> ```java src=Ch23PageTest#repo
> interface Rentals extends Repository<Rental, RentalId> {
>     String WHERE = " where r.id.tenantId = ?1 and r.rideState = CLOSED "
>             + "and r.startedUtc >= ?2 and r.startedUtc < ?3";
> 
>     @Query("select r from Rental r" + WHERE)
>     // 전체 수까지
>     Page<Rental> page(String tenantId, Instant from, Instant until,
>             Pageable pageable);
> 
>     @Query("select r from Rental r" + WHERE)
>     // 다음이 있는지만
>     Slice<Rental> slice(String tenantId, Instant from, Instant until,
>             Pageable pageable);
> 
>     @Query("select r from Rental r join fetch r.station" + WHERE)
>     Page<Rental> pageWithStation(String tenantId, Instant from, Instant until,
>             Pageable pageable);
> 
>     Window<Rental> findFirst2ByIdTenantIdAndRideStateAndStartedUtcGreaterThanEqualAndStartedUtcLessThan(
>             String tenantId, RideState state, Instant from, Instant until,
>             ScrollPosition position, Sort sort);
> }
> ```
>
> **정렬**
>
> ```java src=Ch23PageTest#order
> static final Sort NEWEST = Sort.by(Sort.Order.desc("startedUtc"),
>         Sort.Order.desc("id.rentalId"));
> ```
>
> **`Page`와 `Slice`**
>
> ```text out=23-page-slice
> Page  [R05, R04], 전체 4건, 2쪽 중 1쪽, 다음 있음 true
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 2  → 읽은 행 2
>  2  select count(*)
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 1
> 
> Slice [R05, R04], 다음 있음 true
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 3  → 읽은 행 3
> 
> Page(크기 10) 전체 4건, SELECT 1번
> ```
>
> **fetch join이 있는 `Page`**
>
> ```text out=23-count
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 2  → 읽은 행 2
>  2  select count(*)
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 1
> ```

#### 괄호 하나를 빠뜨리면 다른 지역이 보여요

![[jpa-23-3_괄호가_없으면.svg]]

**코드: 괄호가 없는 조건과 있는 조건**

```java src=Ch23PageTest#parenthesis-two
String wrong = "r.id.tenantId = 'A' "
        + "and r.startedUtc < :t or r.startedUtc = :t "
                + "and r.id.rentalId < :id";
String right = "r.id.tenantId = 'A' "
        + "and (r.startedUtc < :t or r.startedUtc = :t "
                + "and r.id.rentalId < :id)";
```

뒤쪽 조건만으로 통과한 행에는 지역 조건이 없었어요. **다른 회사의 데이터가 보이는 사고**예요. 커서 조건 전체를 괄호로 묶고, 다른 지역에 같은 시각의 데이터를 넣은 테스트를 남기세요.

`(시각, 번호) < (:시각, :번호)`로 한 번에 비교하면 괄호 실수가 생기지 않아요. 다만 표준 JPQL이 아니라 Hibernate의 확장이고, 두 열의 **정렬 방향이 같을 때만** 쓸 수 있어요.

> [!quote]- 실행 기록 원본: 괄호가 없을 때, 있을 때, 튜플로 비교할 때
> ```java src=Ch23PageTest#parenthesis
> String wrong = "r.id.tenantId = 'A' "
>         + "and r.startedUtc < :t or r.startedUtc = :t "
>                 + "and r.id.rentalId < :id";
> String right = "r.id.tenantId = 'A' "
>         + "and (r.startedUtc < :t or r.startedUtc = :t "
>                 + "and r.id.rentalId < :id)";
> // Hibernate 확장 문법
> String tuple = "r.id.tenantId = 'A' "
>         + "and (r.startedUtc, r.id.rentalId) < (:t, :id)";
> ```
>
> **결과**
>
> ```text out=23-parenthesis
> 괄호 없음 [A/R03, B/R01, A/R02, A/R01]
> 괄호 있음 [A/R03, A/R02, A/R01]
> 튜플 비교 [A/R03, A/R02, A/R01]
> 
> 튜플 비교의 SQL
> select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id='A' and (r1_0.started_utc,r1_0.rental_id)<(?,?)
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       바인딩 2026-05-18T00:00:00Z | R04  → 읽은 행 3
> ```

#### 읽는 사이에 새 대여가 들어와도 커서는 밀리지 않아요

![[jpa-23-4_앞에_새_대여가_들어오면.svg]]

| | offset | 키셋(커서) |
|---|---|---|
| 앞에 새 행이 들어오면 | 밀려서 같은 대여가 **두 번** 보여요 | 영향이 없어요 |
| 앞의 행이 지워지면 | 당겨져서 한 건을 **건너뛰어요** | 영향이 없어요 |
| 뒤쪽으로 갈수록 | 건너뛸 행을 다 읽고 버려요 | 인덱스에서 바로 시작해요 |
| 특정 쪽으로 바로 가기 | 돼요 | 안 돼요. 앞에서부터 이어 가요 |
| 정렬 값이 바뀌는 열 | 그 순간의 순서예요 | 값이 바뀐 행은 건너뛰거나 다시 볼 수 있어요 |

쪽 번호가 필요한 관리자 화면은 offset, 앱의 끝없는 목록이나 대량 처리는 키셋이 어울려요. 두 방식은 **약속하는 것이 달라서** 속도만 나란히 놓고 비교하지 않아요. 얼마나 느려지는지는 10만 건으로 [[#^jpa-33|33장]]에서 재요.

> [!note]- 더 깊이: Spring Data의 `Window`가 만들어 주는 커서
> 직접 쓴 커서를 Spring Data가 대신 만들어 줘요. `Window`는 내용과 다음 위치를 함께 담아요.
>
> ```java src=Ch23PageTest#window
> ScrollPosition position = ScrollPosition.keyset();   // 맨 앞부터
> Window<Rental> window;
> do {
>     window = repo().findFirst2ByIdTenantIdAndRideStateAndStartedUtcGreaterThanEqualAndStartedUtcLessThan(
>             "A", RideState.CLOSED, DAY.from(), DAY.until(), position, NEWEST);
>     // 마지막 대여의 정렬 값
>     if (window.hasNext()) position = window.positionAt(window.size() - 1);
> } while (window.hasNext());
> ```
>
> **결과**
>
> ```text out=23-window
> [R05, R04] 다음 있음 true
> [R03, R02] 다음 있음 false
> 커서에 든 값 KeysetScrollPosition [FORWARD, {id=A/R04, startedUtc=2026-05-18T00:00:00Z, id.rentalId=R04}]
> 
> 2쪽을 읽은 SQL
> select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.tenant_id=? and r1_0.ride_state=? and r1_0.started_utc>=? and r1_0.started_utc<?) and (r1_0.started_utc<? or r1_0.started_utc=? and r1_0.rental_id<? or r1_0.started_utc=? and r1_0.rental_id=? and (r1_0.rental_id,r1_0.tenant_id)>(?,?))
>       order by r1_0.started_utc desc,r1_0.rental_id desc,r1_0.rental_id,r1_0.tenant_id
>       limit ?
>       바인딩 A | CLOSED | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 2026-05-18T00:00:00Z | 2026-05-18T00:00:00Z | R04 | 2026-05-18T00:00:00Z | R04 | R04 | A | 3  → 읽은 행 2
> 
> 같은 일을 Specification으로 하면: ClassCastException: class pebble.rental.RentalId cannot be cast to class java.lang.Comparable
> ```
>
> `Sort`에 적은 두 값 뒤에 **키 전체를 한 번 더** 붙였어요. 순서가 하나로 정해지지 않을 때를 대비한 거예요. 결과는 맞지만 조건이 길어졌어요.
>
> 마지막 줄은 뜻밖이었어요. 같은 일을 Specification과 `findBy`로 하면 `ClassCastException`이 나요. 이 길에서는 키 객체를 크기 비교할 수 있는 값(`Comparable`)으로 다루는데, 우리 `RentalId`는 그런 타입이 아니에요. Spring Data JPA 4.1.3에서 **복합키 엔티티로 직접 확인한 결과**예요. 돌멩이 서비스는 조건이 뚜렷이 보이는 `RentalPages`를 써요.

> [!quote]- 실행 기록 원본: 새 대여가 들어온 뒤의 2쪽
> ```text out=23-shift
> 1쪽                   [R05, R04]
> 새 대여 R09가 맨 앞에 들어왔어요
> offset 2로 읽은 2쪽   [R04, R03]
> 커서로 읽은 2쪽       [R03, R02]
> ```

#### 컬렉션 fetch join에 페이지를 붙이면 전부 읽을 수 있어요

"결제 내역까지 두 건씩." 가장 먼저 떠오르는 것은 `left join fetch r.attempts`에 `setMaxResults(2)`를 붙인 코드예요.

![[jpa-23-5_어디서_자르나.svg]]

같은 코드인데 **정렬만 바꿔도** 자르는 곳이 달라졌어요.

| 정렬 기준 | 어디서 잘랐나 | 읽은 행 | 경고 |
|---|---|---|---|
| 시각, 키 전체(`r.id`) | DB에서 대여를 **먼저** | 2 | 없음 |
| 시각, 키의 일부(`r.id.rentalId`) | 다 읽고 **메모리에서** | 6 | 있음 |
| 결제의 금액 | 다 읽고 **메모리에서** | 6 | 있음 |

키의 일부로 정렬하는 것은 이 장 내내 쓴 평범한 정렬이에요. 결과는 맞지만, 대여가 10만 건이면 두 건을 보여 주려고 10만 건과 그 결제를 전부 메모리로 읽어요.

버전마다 답이 다르니 외우지 말고 확인하세요.

| 기준 | 어떻게 하나 |
|---|---|
| 표준 | 결과가 **정해지지 않았어요**. 다른 구현에서 똑같이 되리라고 기대할 수 없어요 |
| Hibernate 7.3까지 | 메모리에서 잘랐어요. "같이 쓰면 안 된다"라는 조언이 이때 나왔어요 |
| Hibernate 7.4부터 | 서브쿼리에서 대여를 먼저 잘라요. 새 기능 안내에는 이제 완전히 안전하다고 적혀 있어요 |
| 직접 해 본 7.4.15 | 복합키의 한 부분으로 정렬하면 **여전히 메모리에서** 잘랐어요 |

조용히 느려지는 대신 **실패하게** 만들 수 있어요. 새 프로젝트라면 켜 두세요.

**설정: 메모리에서 자르려고 하면 예외**

```java src=Ch23FetchLimitTest#fail-fast
var settings = Map.of("hibernate.query.fail_on_pagination_over_collection_fetch", "true");
```

> [!note]- 더 깊이: 왜 키의 일부로 정렬하면 옛 방식으로 돌아가나
> 7.4.15의 소스를 보면, 정렬에 쓴 경로가 대여 바로 아래의 속성이 아니면 컬렉션에서 온 것으로 여겨 옛 방식으로 돌아가요. `r.id.rentalId`는 한 단계 더 들어간 경로라서 여기에 걸려요.
>
> ```java src=Ch23PageTest#fetch-limit
> String fetch = """
>         select r from Rental r left join fetch r.attempts
>         where r.id.tenantId = :tenant and r.startedUtc >= :from
>         and r.startedUtc < :until and r.rideState = CLOSED
>         """;
> page(log, "대여의 열로 정렬 ", fetch + "order by r.startedUtc desc, r.id desc");
> page(log, "키의 일부로 정렬 ",
>         fetch + "order by r.startedUtc desc, r.id.rentalId desc");
> page(log, "자식의 열로 정렬 ", """
>         select r from Rental r left join fetch r.attempts p
>         where r.id.tenantId = :tenant and r.startedUtc >= :from
>         and r.startedUtc < :until and r.rideState = CLOSED
>         order by p.amountKrw desc, r.id desc""");
> ```
>
> **결과**
>
> ```text out=23-fetch-limit
> 대여의 열로 정렬  대여 [R05, R04], 결제 시도 수 [0, 1]
> 경고: 없음
> select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from (select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.started_utc>=? and r1_0.started_utc<? and r1_0.ride_state='CLOSED'
>       order by r1_0.started_utc desc,r1_0.rental_id desc,r1_0.tenant_id desc
>       limit ?,?) r1_0(rental_id,tenant_id,fee_krw,ride_state,rider_id,started_utc,station_id)
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       order by r1_0.started_utc desc,r1_0.rental_id desc,r1_0.tenant_id desc,a1_0.attempt_id
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 0 | 2  → 읽은 행 2
> 
> 키의 일부로 정렬  대여 [R05, R04], 결제 시도 수 [0, 1]
> 경고: WARN HHH90003004: firstResult/maxResults specified with collection fetch; applying in memory
> select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.started_utc>=? and r1_0.started_utc<? and r1_0.ride_state='CLOSED'
>       order by r1_0.started_utc desc,r1_0.rental_id desc,a1_0.attempt_id
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 6
> 
> 자식의 열로 정렬  대여 [R03, R02], 결제 시도 수 [1, 3]
> 경고: WARN HHH90003004: firstResult/maxResults specified with collection fetch; applying in memory
> select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.started_utc>=? and r1_0.started_utc<? and r1_0.ride_state='CLOSED'
>       order by a1_0.amount_krw desc,r1_0.rental_id desc,r1_0.tenant_id desc,a1_0.attempt_id
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 6
> ```
>
> 결제의 금액으로 정렬한 결과는 PostgreSQL에서 `[R05, R03]`으로 달랐어요. 결제가 없는 R05의 금액이 `NULL`이고, 내림차순에서 `NULL`을 앞에 두는지가 DB마다 달라요.
>
> **실패하게 만든 설정의 결과**
>
> ```text out=23-fail-fast
> order by r.id desc: [3번(결제 2건), 2번(결제 2건)]
> select sr1_0.id,c1_0.ride_id,c1_0.id
>       from (select sr1_0.id
>       from SetRide sr1_0
>       where exists(select 1
>       from SetCharge c1_0
>       where sr1_0.id=c1_0.ride_id)
>       order by sr1_0.id desc
>       limit ?,?) sr1_0(id)
>       join SetCharge c1_0 on sr1_0.id=c1_0.ride_id
>       order by sr1_0.id desc
>       바인딩 0 | 2  → 읽은 행 4
> order by c.id desc: 실패 HibernateException: setFirstResult() or setMaxResults() specified with collection fetch join (in-memory pagination was about to be applied, but 'hibernate.query.fail_on_pagination_over_collection_fetch' is enabled)
> ```
>
> 대여 자신의 열로 정렬하면 통과하고, 자식의 열로 정렬하면 실행하기 전에 실패해요. 첫 번째 SQL의 `where exists`도 눈여겨보세요. `join fetch`는 결제가 있는 대여만 돌려주는 조인이라, 자르기 전에 "결제가 있는 대여인지"를 먼저 확인했어요.

#### 단건만 조인하고 컬렉션은 배치로 읽으면 간단해요

![[jpa-23-8_단건은_조인_컬렉션은_배치.svg]]

대여소는 단건이라 조인해도 행이 늘지 않아요. 그래서 `limit 2`가 대여 두 건을 뜻해요. 번호를 따로 읽거나 순서를 되돌리는 코드가 없어서 **대부분의 화면에서 이 방법이 가장 간단해요.**

**코드: 대여소만 조인하고 두 건으로 자르기**

```java src=Ch23PageTest#batch
// 설정 파일이라면 hibernate.default_batch_fetch_size
em.unwrap(Session.class).setFetchBatchSize(4);
List<Rental> rentals = em.createQuery("""
        select r from Rental r join fetch r.station
        where r.id.tenantId = 'A' and r.rideState = CLOSED
        and r.startedUtc >= :from and r.startedUtc < :until
        order by r.startedUtc desc, r.id.rentalId desc""",
                // 대여 하나에 대여소는 하나라 행이 늘지 않아요
                Rental.class)
        .setParameter("from", DAY.from()).setParameter("until", DAY.until())
        .setMaxResults(2).getResultList();
rentals.forEach(r -> log.line("%s %s 결제 시도 %d건",
        r.getId().getRentalId(),
                r.getStation().getNameKo(), r.getAttempts().size()));
```

> [!quote]- 실행 기록 원본: 조인한 쿼리와 배치 쿼리
> ```text out=23-batch
> R05 도서관 결제 시도 0건
> R04 도서관 결제 시도 1건
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id='A' and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 2  → 읽은 행 2
>  2  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?),(?,?),(?,?),(?,?))
>       order by a1_0.attempt_id
>       바인딩 R05 | A | R04 | A | null | null | null | null  → 읽은 행 1
>  3  [commit]
> ```

#### 번호를 먼저 나누면 어느 버전에서나 같아요

![[jpa-23-6_번호_먼저_상세는_나중.svg]]

2쪽의 R02에 결제 시도 세 건이 모두 있어요. 페이지는 대여로 나눴고, 결제는 온전해요.

**코드: 번호로 상세를 읽는 두 번째 쿼리**

```java src=RentalPages#ids-detail
List<Rental> rentals = em.createQuery("""
        select r from Rental r join fetch r.station left join fetch r.attempts
        where r.id.tenantId = :tenantId and r.id.rentalId in :ids""",
                Rental.class)    // 지역은 여기에도 필요해요
        .setParameter("tenantId", tenantId).setParameter("ids", ids)
        .getResultList();
```

| 놓치기 쉬운 곳 | 이유 |
|---|---|
| 두 번째 쿼리에도 지역 조건 | `rentalId in (…)`만 쓰면 B 지역의 R02 같은 대여가 섞여요 |
| 순서 되돌리기 | `in`은 순서를 지켜 주지 않아요. 번호의 위치로 다시 정렬했어요 |
| 빈 목록이면 두 번째 쿼리 생략 | 끝을 넘긴 페이지에서는 `SELECT`가 한 번뿐이에요 |
| 두 쿼리 사이의 변경 | 번호는 두 개인데 상세는 하나일 수 있어요 |

마지막 경우를 확인하려고, 번호를 읽은 뒤 다른 사람이 R05를 지우고 커밋하게 했어요.

![[jpa-23-7_두_쿼리_사이에.svg]]

`REPEATABLE READ`는 트랜잭션이 처음 본 모습을 끝까지 보고, `READ COMMITTED`는 문장마다 최신 커밋을 봐요. 화면이 한 건 짧아지는 정도면 괜찮고, 정산처럼 어긋나면 안 되는 일이면 격리 수준을 올려요([[#^jpa-25|25장]]).

> [!quote]- 실행 기록 원본: 번호 먼저 읽는 코드 전체와 결과
> ```java src=RentalPages#ids-first
> /** 번호만 먼저 나누고, 그 번호의 대여와 연관을 한 번에 읽어요. */
> @Transactional(readOnly = true)
> public List<Rental> closedWithAttempts(String tenantId, Period period, int offset,
>         int size) {
>     List<String> ids = em.createQuery("""
>             select r.id.rentalId from Rental r
>             where r.id.tenantId = :tenantId and r.rideState = CLOSED
>               and r.startedUtc >= :from and r.startedUtc < :until
>             order by r.startedUtc desc, r.id.rentalId desc""", String.class)
>             .setParameter("tenantId", tenantId).setParameter("from", period.from())
>             .setParameter("until", period.until())
>             .setFirstResult(offset).setMaxResults(size).getResultList();
>     if (ids.isEmpty()) return List.of();   // 빈 in 목록을 보내지 않아요
> 
>     List<Rental> rentals = em.createQuery("""
>             select r from Rental r join fetch r.station left join fetch r.attempts
>             where r.id.tenantId = :tenantId and r.id.rentalId in :ids""",
>                     Rental.class)    // 지역은 여기에도 필요해요
>             .setParameter("tenantId", tenantId).setParameter("ids", ids)
>             .getResultList();
>     Map<String, Integer> order = new HashMap<>();
>     for (String id : ids) order.put(id, order.size());
>     // 순서 되돌리기
>     return rentals.stream()
>             .sorted(Comparator.comparing(r -> order.get(r.getId().getRentalId())))
>             .toList();
> }
> ```
>
> **결과**
>
> ```text out=23-ids-first
> 1쪽 R05 도서관 결제 시도 0건
> 1쪽 R04 도서관 결제 시도 1건
> 2쪽 R03 가람역 결제 시도 1건
> 2쪽 R02 가람역 결제 시도 3건
> 
> 1쪽의 SQL
>  1  select r1_0.rental_id
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?,?
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z | 0 | 2  → 읽은 행 2
>  2  select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       where r1_0.tenant_id=? and r1_0.rental_id in (?,?)
>       order by a1_0.attempt_id
>       바인딩 A | R05 | R04  → 읽은 행 2
>  3  [commit]
> 
> 끝을 넘긴 페이지 [], SELECT 1번
> ```
>
> **사이에 R05가 지워졌을 때, MySQL**
>
> ```text out=23-between
> 먼저 읽은 번호      [R05, R04]
> 상세로 읽은 대여    2건
> 격리 수준           REPEATABLE READ
> ```
>
> **PostgreSQL**
>
> ```text out=postgres/23-between
> 먼저 읽은 번호      [R05, R04]
> 상세로 읽은 대여    1건
> 격리 수준           READ COMMITTED
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `PageRequest.of(0, 20)`처럼 정렬 없이 나눠요 | 우연히 번호 순으로 나오다가 인덱스가 바뀌는 날 달라져요 | 번호까지 넣은 정렬을 늘 적어요 |
| 커서를 그대로 주소에 넣고 믿어요 | 이용자가 값을 바꿀 수 있어요 | 지역은 로그인 정보에서 정하고, 형식이 틀린 커서는 400으로 거절해요 |
| `Page`의 전체 수로 업무 판단을 해요 | 목록과 `count`는 다른 문장이라 그 사이에 바뀔 수 있어요 | 화면용 숫자로만 써요 |
| 경고 로그 `HHH90003004`를 무시해요 | "지금은 맞지만 데이터가 늘면 메모리를 다 쓴다"는 뜻이에요 | 설정으로 실패하게 만들어요 |

#### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 쪽 번호가 있는 관리자 화면 | `Page` + 번호까지 넣은 정렬 |
| "더 보기" | `Slice` 또는 커서 |
| 끝없는 목록, 대량 처리 | 커서. 정렬 값과 번호를 함께 |
| 엔티티 + 컬렉션 | 단건 조인 + 배치 |
| 정렬이나 조건이 복잡해 배치가 어렵다 | 번호를 먼저 나누고 상세 읽기 |
| 합계만 보여 준다 | 페이지를 나눈 DTO |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 정렬을 "시각은 최신부터, 같은 시각이면 번호가 **작은** 것부터"로 바꾸면 커서 조건을 어떻게 고쳐야 할까요? `(시각, 번호) < (…)`로 쓸 수 있을까요? [[#^ex-23|연습문제 23]] · [[#^sol-23|해설 23]]

**면접 질문**: "offset 방식과 커서 방식의 차이를 설명하고, 커서를 어떻게 설계할지 말해 보세요."
- 꼬리 질문: 컬렉션을 fetch join하면서 페이징하면 어떻게 되나요? 버전에 따라 다른가요?
- 꼬리 질문: 커서 조건에서 회사(지역) 필터가 풀리는 버그는 어떻게 생기나요?
- 답과 채점 기준: [[#^iv-23|면접 질문 23]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 정렬은 번호까지 넣어 하나로 정하고, 커서에는 정렬에 쓴 값을 모두 담아요.
2. 컬렉션은 페이지를 나눈 뒤에 읽어요. 단건은 조인하고 컬렉션은 배치로 읽으면 돼요.
3. fetch join과 페이지를 함께 쓴 결과는 버전과 정렬에 따라 달라지니 SQL과 경고를 확인해요.

**다음 장으로 넘어갈 기준**: 같은 시각의 행이 경계에 걸린 데이터를 직접 만들고, 1쪽과 2쪽을 합쳐 빠진 것도 겹친 것도 없음을 테스트로 보일 수 있으면 6부를 마쳐도 돼요.

#### 출처

- 컬렉션 fetch join과 `setMaxResults`의 결과는 정해지지 않음: [Jakarta Persistence 3.2 명세 3.11.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#query-execution)
- 7.4에서 바뀐 동작: [Hibernate 7.4 새 기능 Limits and Fetch Joins](https://docs.hibernate.org/orm/7.4/whats-new/#limit-fetch-join), [7.4 이관 안내](https://docs.hibernate.org/orm/7.4/migration-guide/)
- 실패하게 만드는 설정: [hibernate.query.fail_on_pagination_over_collection_fetch](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.query.fail_on_pagination_over_collection_fetch)
- 키의 일부로 정렬하면 메모리에서 잘린 이유: hibernate-core 7.4.15의 `BaseSqmToSqlAstConverter.ordersByPluralFetchBeforeOwner` 소스를 읽고, 실행 결과와 맞춰 봤어요. 다음 버전에서 달라질 수 있어요
- `Page`, `Slice`, `Window`와 키셋: [Spring Data JPA 4.1 참고 문서 Paging and Scrolling](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/query-methods-details.html)
- 직접 실행: `Ch23PageTest` 10개, `Ch23FetchLimitTest` 1개 테스트를 두 DB에서 실행했어요

---

---

## 7부. 쓰기 경계와 동시성 ^top-7



> [!abstract] 7부에서 할 수 있게 되는 일
> 지금까지는 한 사람이 차례로 쓰는 세상이었어요. 7부에서는 **어디까지가 한 번의 일인지**(트랜잭션 경계) 정하고, **두 사람이 같은 자전거를 동시에 고를 때** 누가 이기는지 정해요. 롤백될 줄 알았는데 저장된 코드, 성공한 줄 알았는데 사라진 수정이 왜 생기는지 실험으로 확인해요.
>
> 먼저 알아야 할 것: [[#^jpa-06|06장]]의 flush와 커밋, [[#^jpa-07|07장]]의 준영속

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-24\|24장]] | `@Transactional`이 있는데 왜 예상대로 롤백되지 않을까? | 커밋될지 롤백될지 코드만 보고 말해요 |
| [[#^jpa-25\|25장]] | 메서드가 둘이면 트랜잭션도 두 개일까? | 전파를 고르고 필요한 연결 수를 계산해요 |
| [[#^jpa-26\|26장]] | 다른 사용자가 먼저 변경했다면 누가 성공할까? | 충돌을 알아채는 방법을 골라요 |
| [[#^jpa-27\|27장]] | 벌크 UPDATE 이후 왜 화면에 옛 값이 나올까? | 벌크와 엔티티를 섞어도 값을 잃지 않아요 |

---

### 24장. `@Transactional`이 있는데 왜 예상대로 롤백되지 않을까? ^jpa-24

#### 먼저 답부터

**`@Transactional`은 메서드에 붙은 마법이 아니라, 그 객체 앞에 서 있는 문지기에게 주는 메모예요.**

![[jpa-24-1_문지기가_보는_것.svg]]

- 문지기를 **지나지 않은 호출**에는 아무 일도 일어나지 않아요.
- 문지기는 **밖으로 나온 예외**만 봐요. 검사 예외는 기본이 커밋이에요.
- DB 오류는 메서드가 끝난 뒤 **커밋 단계에서** 날 수 있어요.

#### 어떤 일이 있었나요

> 대여소 이름을 바꾸고, 파일을 읽다가 예외가 났어요. 메서드에는 `@Transactional`이 붙어 있어요. 당연히 되돌아갔겠죠? DB를 열어 보니 **새 이름이 그대로 저장돼** 있어요.

이 장을 마치면 코드 한 토막을 보고 커밋인지 롤백인지 맞힐 수 있고, 경계를 서비스에 두는 이유를 말할 수 있어요.

먼저 알면 좋은 것: flush가 일어나는 때([[#^jpa-06|06장]])

#### 눈으로 따라가기: 검사 예외는 커밋돼요

**커밋(commit)은** 지금까지의 변경을 확정하는 것, **롤백(rollback)은** 모두 없던 일로 되돌리는 것이에요. **검사 예외(checked exception)는** `IOException`처럼 `throws`로 적거나 잡아야 컴파일되는 예외예요.

Spring은 `@Transactional`이 붙은 빈을 그대로 주지 않고, 그 클래스를 상속한 **프록시(proxy, 대신 서는 객체)를** 넣어 줘요. [[#^jpa-20|20장]]의 Hibernate 프록시는 조회를 미루고, 이쪽은 트랜잭션을 열고 닫아요.

##### 실행 직전: 다섯 경우에 DB의 이름은 무엇일까요?

`RuntimeException`이 나감, `IOException`이 나감, `IOException`에 `rollbackFor`를 붙임, 메서드 안에서 잡음, 안쪽 서비스의 예외를 바깥 서비스가 잡음.

**코드: 검사 예외를 던지는 메서드**

```java src=Ch24RollbackTest#checked
@Transactional
public void renameThenChecked(String name) throws IOException {
    stations.findById(new StationId("A", "S1")).orElseThrow().rename(name);
    throw new IOException("파일을 읽지 못했어요");            // 검사 예외
}
```

**안쪽 서비스의 예외를 잡는 바깥 서비스**

```java src=Ch24RollbackTest#outer
@Service static class Outer {
    private final StationService inner;
    Outer(StationService inner) { this.inner = inner; }

    @Transactional
    public String catchInner() {
        try { inner.renameThenUnchecked("중앙역"); }
        catch (IllegalStateException e) { return "잡았으니 괜찮겠지?"; }
        return "";
    }
}
```

##### 실행 직후: 잡았는데 실패한 경우가 가장 뜻밖이에요

![[jpa-24-2_다섯_칸의_답.svg]]

메서드 안에서 잡으면 문지기는 예외를 보지 못해요. 정상으로 끝난 줄 알고 커밋해요.

**정확히 말하면** 어느 문지기를 지난 뒤에 잡았는지가 중요해요. 바깥 서비스는 예외를 잡고 값을 돌려줬는데, 부른 쪽은 `UnexpectedRollbackException`을 받았어요. **안쪽 서비스에도 문지기가 있기** 때문이에요.

![[jpa-24-3_되돌리기로_한_표시.svg]]

바깥이 성공한 줄 아는데 조용히 되돌리면 더 큰 사고가 나니까, Spring이 예외로 알려 줘요.

> [!quote]- 실행 기록 원본: 다섯 경우의 코드와 결과
> ```java src=Ch24RollbackTest#exceptions
> @Transactional
> public void renameThenUnchecked(String name) {
>     stations.findById(new StationId("A", "S1")).orElseThrow().rename(name);
>     // RuntimeException의 자식
>     throw new IllegalStateException("업무 규칙 위반");
> }
> 
> @Transactional
> public void renameThenChecked(String name) throws IOException {
>     stations.findById(new StationId("A", "S1")).orElseThrow().rename(name);
>     throw new IOException("파일을 읽지 못했어요");            // 검사 예외
> }
> 
> @Transactional(rollbackFor = IOException.class)
> public void renameThenCheckedWithRule(String name) throws IOException {
>     renameThenChecked(name);
> }
> 
> @Transactional
> public void renameThenSwallow(String name) {
>     stations.findById(new StationId("A", "S1")).orElseThrow().rename(name);
>     try { throw new IllegalStateException("업무 규칙 위반"); }
>     catch (IllegalStateException e) { /* 로그만 남기고 넘어가요 */ }
> }
> ```
>
> **결과**
>
> ```text out=24-exceptions
> 런타임 예외         받은 예외 IllegalStateException            끝 rollback DB의 이름 가람역
> 검사 예외           받은 예외 IOException                      끝 commit   DB의 이름 중앙역
> 검사 예외 + 규칙    받은 예외 IOException                      끝 rollback DB의 이름 가람역
> 안에서 잡음         받은 예외 예외 없음                            끝 commit   DB의 이름 중앙역
> 바깥에서 잡음       받은 예외 UnexpectedRollbackException      끝 rollback DB의 이름 가람역
> ```

#### 같은 클래스 안에서 부르면 문지기를 지나지 않아요

![[jpa-24-4_문지기를_건너뛴_호출.svg]]

**코드: `rename`에만 `@Transactional`이 있어요**

```java src=Ch24RollbackTest#self
@Service static class StationService {
    private final StationRepository stations;
    StationService(StationRepository stations) { this.stations = stations; }

    @Transactional
    public boolean rename(String id, String name) {
        stations.findById(new StationId("A", id)).orElseThrow().rename(name);
        return active();   // 이 순간 트랜잭션이 있나?
    }

    public boolean renameFromInside(String id, String name) {
        return rename(id, name);   // this.rename(…)이에요. 프록시를 지나지 않아요
    }
```

안에서 부른 쪽은 이름을 바꾼 엔티티가 저장되지 않았어요. **예외도 없었어요.** 이것을 **자기 호출(self-invocation)이라고** 해요. `private` 메서드와 `@PostConstruct` 안의 호출도 같은 이유로 트랜잭션이 없어요.

| 고치는 방법 | 어떻게 | 언제 |
|---|---|---|
| 다른 빈으로 나눈다 | `rename`을 별도 서비스로 옮겨 주입받아요 | 기본 선택이에요. 경계가 눈에 보여요 |
| `TransactionTemplate` | 메서드 안에서 직접 `tx.execute(…)`로 감싸요 | 한 메서드 안에서 경계를 잘게 나눌 때 |
| 바깥 메서드에 붙인다 | `renameFromInside`에 `@Transactional`을 붙여요 | 둘이 같은 트랜잭션이면 될 때 |
| AspectJ 방식 | 프록시 대신 클래스 파일을 고쳐요 | 설정이 늘어요. 꼭 필요할 때만 |

> [!quote]- 실행 기록 원본: 밖에서 부를 때와 안에서 부를 때
> ```text out=24-self
> 주입받은 서비스의 클래스 Ch24RollbackTest$StationService$$SpringCGLIB$$…, 프록시인가 true
> 밖에서 rename           트랜잭션 true, DB의 이름 중앙역
> 안에서 rename           트랜잭션 false, DB의 이름 도서관
> ```

#### `try`로 감싸도 커밋 단계의 예외는 못 잡아요

이름은 40글자까지인데 41글자를 넣고, 메서드 안을 통째로 `try`로 감쌌어요.

![[jpa-24-5_try가_끝난_뒤의_예외.svg]]

**코드: 여기서는 예외가 잡히지 않아요**

```java src=Ch24RollbackTest#flush-late
@Transactional
public String renameTooLong() {
    try {
        // 열은 40글자까지예요
        stations.findById(new StationId("A", "S1")).orElseThrow()
                .rename("가".repeat(41));
        return "메서드 안에서는 예외가 없었어요";
    } catch (RuntimeException e) { return "여기서 잡았어요"; }
}
```

DB 제약에서 나는 예외를 업무 결과로 바꾸고 싶다면 **부르는 쪽에서 잡거나**, 안에서 `flush()`를 직접 불러 예외가 나는 자리를 앞당겨요.

**안에서 잡았다고 그 트랜잭션을 계속 쓰면 안 돼요.** flush가 실패한 영속성 컨텍스트는 DB와 어긋났을 수 있고, PostgreSQL은 오류가 난 트랜잭션에서 다음 SQL도 거절해요. 되돌리고 **새 트랜잭션**에서 다시 하세요.

> [!quote]- 실행 기록 원본: 41글자를 저장한 결과
> ```text out=24-commit-stage
> 부른 쪽에서 받은 예외 DataIntegrityViolationException
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가 | S1 | A
>       실패: MysqlDataTruncation: Data truncation: Data too long for column 'name_ko' at row 1
>  3  [rollback]
> ```

#### `readOnly`는 쓰기를 막는 자물쇠가 아니에요

`@Transactional(readOnly = true)`인 메서드에서 이름을 바꾸고, 새 대여소도 넣어 봤어요. 네 가지 중 예외가 난 것은 하나예요.

| 한 일 | 결과 | 이유 |
|---|---|---|
| 이름 변경 | **조용히 버려요** | Spring이 flush 방식을 `MANUAL`로 바꿔서 커밋 때 flush하지 않아요 |
| 이름 변경 + `flush()` | **조용히 버려요** | 읽어 온 엔티티가 **읽기 전용**이라 변경을 검사하지 않아요 |
| `save()` | **조용히 버려요** | `INSERT`를 보낼 flush가 없었어요 |
| `saveAndFlush()` | 예외 | `INSERT`를 보냈고, DB 연결이 읽기 전용이라 거절했어요 |

**코드: 읽기 전용 메서드에서 이름 바꾸기**

```java src=Ch24RollbackTest#read-only-one
@Transactional(readOnly = true)
public String renameReadOnly(String name) {
    Station station = stations.findById(new StationId("A", "S1")).orElseThrow();
    station.rename(name);
    return station.getNameKo();
}
```

`readOnly`는 "읽기만 할 거예요"라는 **알림**이에요. Spring이 그 알림을 Hibernate와 JDBC 연결에 전하고, 각자 알맞게 줄여요. 스냅숏을 안 만드니 메모리가 줄고, 변경 검사도 없어요. 조회 메서드에 붙였다면 쓰기는 다른 메서드로 나누세요.

> [!quote]- 실행 기록 원본: 읽기 전용 메서드의 네 가지 시도
> ```java src=Ch24RollbackTest#read-only
> @Transactional(readOnly = true)
> public String renameReadOnly(String name) {
>     Station station = stations.findById(new StationId("A", "S1")).orElseThrow();
>     station.rename(name);
>     return station.getNameKo();
> }
> 
> @Transactional(readOnly = true)
> public void renameReadOnlyAndFlush(String name) {
>     stations.findById(new StationId("A", "S1")).orElseThrow().rename(name);
>     stations.flush();                                   // 직접 flush까지 했어요
> }
> 
> @Transactional(readOnly = true)
> public void addReadOnly() {
>     // 새 엔티티는?
>     stations.save(new Station(new StationId("A", "S9"), "새 대여소"));
> }
> 
> @Transactional(readOnly = true)
> public void addReadOnlyAndFlush() {
>     stations.saveAndFlush(new Station(new StationId("A", "S9"), "새 대여소"));
> }
> ```
>
> **MySQL은 드라이버가 막아요**
>
> ```text out=24-read-only
> 메서드가 본 이름 중앙역, DB의 이름 가람역
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  [commit]
> 
> 이름을 바꾸고 flush    쓰기 SQL 0개, 예외 없음
> 새 대여소를 save        쓰기 SQL 0개, 예외 없음
> 새 대여소를 saveAndFlush 쓰기 SQL 1개, JpaSystemException
>       SQLException: Connection is read-only. Queries leading to data modification are not allowed
> DB의 이름 가람역, 대여소 수 5
> ```
>
> **PostgreSQL은 서버가 막아요**
>
> ```text out=postgres/24-read-only
> 메서드가 본 이름 중앙역, DB의 이름 가람역
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  [commit]
> 
> 이름을 바꾸고 flush    쓰기 SQL 0개, 예외 없음
> 새 대여소를 save        쓰기 SQL 0개, 예외 없음
> 새 대여소를 saveAndFlush 쓰기 SQL 1개, JpaSystemException
>       PSQLException: ERROR: cannot execute INSERT in a read-only transaction
> DB의 이름 가람역, 대여소 수 5
> ```

#### 서비스에 경계가 없으면 반쪽만 저장돼요

서비스에 `@Transactional`을 안 붙여도 `save`는 저장돼요. 저장소에 기본으로 붙어 있기 때문이에요. `SimpleJpaRepository`는 클래스에 `readOnly = true`, `save` 같은 쓰기 메서드에 `@Transactional`이 붙어 있어요. 편하지만 함정이에요.

![[jpa-24-6_저장소마다_따로.svg]]

**코드: 두 대여소의 이름을 바꾸는 서비스**

```java src=Ch24RollbackTest#two-saves
public void renameTwoWithoutTransaction() {   // 서비스에 @Transactional이 없어요
    Station first = stations.findById(new StationId("A", "S1")).orElseThrow();
    Station second = stations.findById(new StationId("A", "S2")).orElseThrow();
    first.rename("중앙역");
    stations.save(first);   // 저장소의 트랜잭션 하나
    second.rename("가".repeat(41));
    stations.save(second);   // 저장소의 트랜잭션 또 하나. 여기서 실패해요
}
```

**S1만 바뀐 반쪽 상태**가 DB에 남았어요. 대여를 시작하면서 자전거를 확보하는 일이었다면, 자전거는 잠겼는데 대여는 없는 상태가 돼요.

그래서 **트랜잭션의 경계는 "함께 성공하거나 함께 실패해야 하는 일"의 크기로, 서비스 메서드에 둬요.** 저장소의 기본값은 경계를 잊었을 때 한 건은 저장되게 해 주는 안전망일 뿐이에요.

> [!quote]- 실행 기록 원본: 네 트랜잭션의 SQL
> ```text out=24-two-saves
> 받은 예외 DataIntegrityViolationException
> S1 중앙역, S2 도서관
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  [commit]
>  3  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S2 | A  → 읽은 행 1
>  4  [commit]
>  5  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  6  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 중앙역 | S1 | A  → 바뀐 행 1
>  7  [commit]
>  8  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S2 | A  → 읽은 행 1
>  9  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가 | S2 | A
>       실패: MysqlDataTruncation: Data truncation: Data too long for column 'name_ko' at row 1
> 10  [rollback]
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 검사 예외를 던지면서 되돌아가길 기대해요 | 기본은 커밋이에요 | 업무 예외를 `RuntimeException`의 자식으로 통일하거나, 앱 전체의 규칙을 바꿔요 |
| 안쪽 서비스의 예외를 잡아 "실패해도 계속"을 만들어요 | 이미 rollback-only 표시가 돼서 커밋할 때 실패해요 | [[#^jpa-25\|25장]]의 다른 전파를 고르거나, 커밋한 뒤에 해요 |
| `catch` 안에서 로그만 찍고 정상 종료해요 | 커밋돼요 | 예외를 다시 던져요. `setRollbackOnly()`로 표시할 수도 있지만 코드가 Spring에 직접 묶여요 |

**앱 전체의 규칙을 바꾸는 설정(Spring 6.2부터)**

```java
@EnableTransactionManagement(rollbackOn = RollbackOn.ALL_EXCEPTIONS)   // 모든 예외에서 롤백
```

#### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 여러 저장이 한 묶음이다 | 서비스 메서드에 `@Transactional` |
| 조회만 한다 | `@Transactional(readOnly = true)` |
| 같은 클래스의 다른 메서드를 새 경계로 부른다 | 빈을 나누거나 `TransactionTemplate` |
| 제약 위반을 업무 결과로 바꾼다 | 트랜잭션 **바깥**에서 잡아요. 꼭 안에서 알아야 하면 `flush` 후 다시 던져요 |
| 커밋됐는지 알고 싶다 | 로그의 `UPDATE`가 아니라 `commit`을 보고, 새 연결로 읽어요 |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: `renameThenUnchecked`에서 예외를 던지기 직전에 `stations.flush()`를 넣어 보세요. 로그에는 `UPDATE`가 찍혀요. DB의 이름은 무엇일까요? [[#^ex-24|연습문제 24]] · [[#^sol-24|해설 24]]

**면접 질문**: "`@Transactional`은 어떻게 동작하나요?"
- 꼬리 질문: 같은 클래스의 메서드를 부르면 왜 적용되지 않나요?
- 꼬리 질문: 예외를 잡았는데 `UnexpectedRollbackException`이 났어요. 왜 그런가요?
- 답과 채점 기준: [[#^iv-24|면접 질문 24]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 트랜잭션은 프록시를 지나는 호출에서만 열리고, 프록시는 밖으로 나온 예외만 봐요.
2. 기본은 `RuntimeException`과 `Error`만 롤백이고, 검사 예외는 커밋이에요.
3. DB 오류는 메서드가 끝난 뒤 커밋 단계에서 날 수 있어서, 부르는 쪽이 받아야 해요.

**다음 장으로 넘어갈 기준**: 다섯 경우의 표를 덮고 다시 채울 수 있고, `UPDATE` 로그만으로 저장됐다고 말하지 않게 됐으면 돼요.

#### 출처

- 프록시와 자기 호출, `@Transactional` 설정: [Spring Framework 7.0 Using @Transactional](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/annotations.html)
- 기본 롤백 규칙: [Rolling Back a Declarative Transaction](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/rolling-back.html)
- `UnexpectedRollbackException`이 나는 이유: [Transaction Propagation](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/tx-propagation.html)
- 저장소 메서드의 기본 트랜잭션: [Spring Data JPA 4.1 Transactionality](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/transactions.html), `SimpleJpaRepository` 4.1.3 소스
- `rollbackOn`은 6.2부터: spring-tx 7.0.11의 `RollbackOn` 소스(`@since 6.2`)
- 직접 실행: `Ch24RollbackTest` 5개 테스트를 두 DB에서 실행했어요

---

### 25장. 메서드가 둘이면 트랜잭션도 두 개일까? ^jpa-25

#### 먼저 답부터

**메서드마다 생기는 것은 "논리 트랜잭션"이고, 실제로 DB에 열리는 "물리 트랜잭션"은 전파(propagation) 설정이 정해요.**

![[jpa-25-1_연결_하나와_둘.svg]]

- 기본값 `REQUIRED`는 이미 열린 트랜잭션에 **올라타요**. 함께 살고 함께 죽어요.
- `REQUIRES_NEW`는 바깥을 멈춰 두고 **DB 연결을 하나 더** 써요.
- 트랜잭션은 **스레드와 연결 하나**에 묶여요. 외부 API와 다른 스레드의 일은 되돌려 주지 못해요.

#### 어떤 일이 있었나요

> 대여가 실패해도 "실패했다"는 기록은 남기고 싶어요. 그래서 기록 메서드에 `@Transactional`을 따로 붙였어요. 그런데 대여가 롤백되자 **기록도 함께 사라졌어요.** 메서드가 둘인데 왜 트랜잭션은 하나일까요?

이 장을 마치면 전파를 고르고, 그 선택에 필요한 연결 수를 계산하고, 트랜잭션 안에 두면 안 되는 일을 골라낼 수 있어요.

먼저 알면 좋은 것: 프록시와 롤백 규칙([[#^jpa-24|24장]])

#### 눈으로 따라가기: 안쪽의 `UPDATE`는 나갔는데 사라졌어요

같은 버스에 타는 것(`REQUIRED`)과 택시를 따로 부르는 것(`REQUIRES_NEW`)의 차이예요. 다른 점은, 택시를 탄 동안 **버스도 멈춰서 기다린다는** 거예요. 바깥 트랜잭션은 연결과 잠금을 쥔 채 안쪽이 끝나기를 기다려요.

##### 실행 직전: S2의 이름은 무엇으로 남을까요?

바깥은 S1(가람역)을, 안쪽은 S2(도서관)를 바꿔요. 바깥은 항상 예외로 끝나요.

**코드: 안쪽의 전파만 바꿔서 두 번 실행해요**

```java src=Ch25PropagationTest#nested-calls
tx.executeWithoutResult(outer -> {
    rename("S1", "바깥이 바꾼 이름");
    // 안쪽 메서드라고 생각하세요
    with(inner).executeWithoutResult(status -> {
        rename("S2", "안쪽이 바꾼 이름");
        em.flush();
    });
    throw new IllegalStateException("바깥에서 실패");
});
```

##### 실행 직후: 연결을 세어 보세요

| | `REQUIRED` | `REQUIRES_NEW` |
|---|---|---|
| 연결 획득 | 1번 | **2번** |
| S1의 이름 | 가람역(되돌아감) | 가람역(되돌아감) |
| S2의 이름 | 도서관(되돌아감) | **안쪽이 바꾼 이름** |
| 영속성 컨텍스트 | 바깥과 같은 것 | **새것.** 바깥이 바꾼 엔티티를 몰라요 |

`REQUIRED`에서도 안쪽의 `UPDATE`는 분명히 나갔어요. **나간 것과 확정된 것은 달라요.** 안쪽이 부른 `flush`는 바깥이 바꾼 S1까지 내보냈어요. 영속성 컨텍스트를 함께 쓰니까요.

**정확히 말하면** 올라탄 쪽의 설정은 무시돼요. 안쪽에 `readOnly = true`나 다른 격리 수준을 적어도 바깥의 설정이 그대로예요.

> [!quote]- 실행 기록 원본: 두 전파의 연결과 SQL
> ```text out=25-required-new
> REQUIRED
> S1 가람역 / S2 도서관
>  1  [connection 획득]
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  3  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S2 | A  → 읽은 행 1
>  4  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 바깥이 바꾼 이름 | S1 | A  → 바뀐 행 1
>  5  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 안쪽이 바꾼 이름 | S2 | A  → 바뀐 행 1
>  6  [rollback]
>  7  [connection 반납]
> 
> REQUIRES_NEW
> S1 가람역 / S2 안쪽이 바꾼 이름
>  1  [connection 획득]
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  3  [connection 획득]
>  4  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S2 | A  → 읽은 행 1
>  5  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 안쪽이 바꾼 이름 | S2 | A  → 바뀐 행 1
>  6  [commit]
>  7  [connection 반납]
>  8  [rollback]
>  9  [connection 반납]
> ```

#### 연결이 모자라면 자기 자신을 기다려요

연결 풀(pool)은 미리 열어 둔 DB 연결을 모아 두고 빌려 주는 곳이에요. 풀의 크기를 1로 두고 `REQUIRES_NEW`를 실행하자 1초를 기다리다 실패했어요. 2로 두면 성공했어요.

![[jpa-25-3_자기를_기다려요.svg]]

풀이 10이어도 똑같이 생겨요. 요청 10개가 동시에 바깥 트랜잭션을 열어 10개를 모두 가져가면, **10개 모두 두 번째 연결을 기다리며 멈춰요.**

**HikariCP 문서가 알려 주는 최소 크기**

```text
풀 크기 ≥ 동시 요청 수 × (요청 하나가 동시에 쥐는 연결 수 - 1) + 1
         10 × (2 - 1) + 1 = 11
```

이 식은 "멈추지 않는 최소"이지 "빠른 크기"가 아니에요. 연결을 늘리기 전에, 정말 두 개가 필요한지부터 물어보세요.

> [!quote]- 실행 기록 원본: 풀 크기 1과 2
> ```text out=25-pool
> 풀 크기 1: CannotCreateTransactionException (연결을 1초 기다리다 포기)
> 풀 크기 2: 성공
> ```

#### JPA에서는 `NESTED`를 쓰지 않아요

`NESTED`는 연결 하나에 **저장점(savepoint, 되돌아올 중간 지점)을** 찍고, 안쪽이 실패하면 거기까지만 되돌려요. JPA 없이 `JdbcTransactionManager`로 실행한 모습이에요.

![[jpa-25-2_저장점까지만.svg]]

`JpaTransactionManager`는 `NESTED`를 **기본으로 거절해요.** 저장점은 DB 연결만 되돌리고 **영속성 컨텍스트는 되돌리지 못하기** 때문이에요. DB의 행은 옛 값인데 관리 중인 객체는 새 값으로 남아요.

`nestedTransactionAllowed`를 `true`로 바꾸면 켤 수 있지만, Spring 문서도 JPA 코드가 중첩 트랜잭션에 제대로 참여할 거라고 기대하지 말라고 적어 두었어요. 저장점을 지원하는 드라이버에서 JDBC만 쓰는 코드라면 쓸 수 있어요.

> [!quote]- 실행 기록 원본: `NESTED`를 거절한 JPA와 저장점을 찍은 JDBC
> ```java src=Ch25PropagationTest#savepoint
> with(jdbcManager, TransactionDefinition.PROPAGATION_REQUIRED, -1)
>         .executeWithoutResult(outer -> {
>     plain.update("update station set name_ko = '바깥' where tenant_id = 'A' "
>             + "and station_id = 'S1'");
>     try {
>         with(jdbcManager, TransactionDefinition.PROPAGATION_NESTED, -1)
>                 .executeWithoutResult(status -> {
>             plain.update("update station set name_ko = '안쪽' "
>                     + "where tenant_id = 'A' and station_id = 'S2'");
>             throw new IllegalStateException("안쪽만 실패");
>         });
>     } catch (IllegalStateException e) { /* 안쪽만 되돌리고 계속해요 */ }
> });
> ```
>
> **결과**
>
> ```text out=25-nested
> JpaTransactionManager: NestedTransactionNotSupportedException
>   Transaction manager does not allow nested transactions by default - specify 'nestedTransactionAllowed' property with value 'true'
> 
> JdbcTransactionManager의 NESTED
>  1  update station set name_ko = '바깥' where tenant_id = 'A' and station_id = 'S1'
>       → 바뀐 행 1
>  2  [savepoint]
>  3  update station set name_ko = '안쪽' where tenant_id = 'A' and station_id = 'S2'
>       → 바뀐 행 1
>  4  [rollback to savepoint]
>  5  [release savepoint]
>  6  [commit]
> S1 바깥 / S2 도서관
> ```

#### 외부 API는 트랜잭션 밖에서 기다려요

![[jpa-25-4_연결을_쥐고_기다리면.svg]]

**코드: 결제사 API를 안에서 부를 때와 밖에서 부를 때**

```java src=Ch25PropagationTest#external
if (inside) {
    brief.executeWithoutResult(s -> {
        plain.queryForObject("select 1", Integer.class);
        payGateway();
    });   // 연결을 쥔 채 기다려요
} else {
    brief.executeWithoutResult(s ->
            plain.queryForObject("select 1", Integer.class));
    payGateway();   // 연결을 돌려준 뒤 기다려요
}
```

이 컴퓨터에서 잰 값이고, 중요한 것은 **네 배라는 구조**예요. 결제사가 30초 동안 답하지 않으면 연결도 30초씩 잡혀 있고, 결제와 상관없는 조회까지 연결을 못 얻어요.

그런데 API는 성공했는데 그 뒤의 저장이 실패하면요? 트랜잭션은 **DB 안의 일만** 되돌릴 수 있어요. 이미 나간 결제 요청은 안에 두어도 롤백되지 않아요. 그래서 순서를 나눠요.

![[jpa-25-5_짧게_둘로_나눠요.svg]]

API를 부를 때는 **같은 요청임을 알리는 키**를 함께 보내요. 결과 저장까지 오지 못한 건은 나중에 상태를 물어 맞춰요. 이 키는 [[#^jpa-34|34장]]에서 자세히 다뤄요.

> [!quote]- 실행 기록 원본: 여덟 요청에 걸린 시간
> ```text out=25-external
> 외부 API(300ms)를 트랜잭션 안에서: 요청 8개, 연결 2개, 전체 약 1.2초
> 외부 API(300ms)를 트랜잭션 밖에서: 요청 8개, 연결 2개, 전체 약 0.3초
> ```

#### 되돌릴 수 없는 일은 커밋이 끝난 뒤에 해요

예약 문자를 보내고 나서 롤백되면 곤란해요.

**코드: 커밋된 뒤에만 문자 보내기**

```java src=Ch25PropagationTest#after-commit
rename("S1", "중앙역");
var afterCommit = new TransactionSynchronization() {
    @Override public void afterCommit() {
        sendText.run();   // 문자를 보내요
    }
};
TransactionSynchronizationManager.registerSynchronization(afterCommit);
```

커밋한 쪽은 문자를 보냈고, 롤백한 쪽은 보내지 않았어요. 보통은 이벤트를 던지고 `@TransactionalEventListener`로 받아요. 기본이 커밋 뒤예요.

커밋 뒤에 실행한 일이 실패하면 **이미 끝난 커밋은 되돌릴 수 없어요.** 꼭 보내야 하는 메시지라면 같은 트랜잭션에서 "보낼 목록" 표에 적어 두고 따로 보내는 방법(아웃박스, outbox)을 써요.

> [!quote]- 실행 기록 원본: 커밋했을 때와 롤백했을 때
> ```text out=25-after-commit
> 문자 발송 (이 순간 DB의 이름 중앙역)
> 롤백: 문자를 보내지 않았어요
> ```

#### 격리 수준은 남의 커밋이 언제 보일지 정해요

**격리 수준(isolation level)의** 기본값은 MySQL이 `REPEATABLE READ`, PostgreSQL이 `READ COMMITTED`예요. 같은 이름을 두 번 조회하는 사이에 다른 연결이 이름을 바꾸고 커밋했어요.

![[jpa-25-6_남의_커밋이_보이는_때.svg]]

`READ COMMITTED`는 SQL을 보낼 때마다 그 순간 커밋된 값을, `REPEATABLE READ`는 처음 읽은 순간의 사진을 봐요. **`find`로 받은 객체**가 옛 값인 것은 격리 수준이 아니라 1차 캐시 때문이에요([[#^jpa-04|04장]]).

**정확히 말하면** 같은 이름의 격리 수준이라도 DB마다 다르게 동작해요. 두 사람이 같은 행을 바꿀 때의 차이는 [[#^jpa-26|26장]]에서 재요. 격리 수준은 **새 트랜잭션을 열 때만** 정할 수 있어요.

> [!quote]- 실행 기록 원본: 두 격리 수준에서 두 번 조회
> ```java src=Ch25PropagationTest#isolation
> String name = "select s.nameKo from Station s where s.id.tenantId = 'A' "
>         + "and s.id.stationId = 'S1'";
> Station station = em.find(Station.class, new StationId("A", "S1"));
> String first = em.createQuery(name, String.class).getSingleResult();
> // 다른 연결이 커밋했어요
> elsewhere(() ->
>         jdbc.update("update station set name_ko = '중앙역' "
>                 + "where tenant_id = 'A' and station_id = 'S1'"));
> // SQL이 다시 나가요
> String second = em.createQuery(name, String.class).getSingleResult();
> // SQL이 안 나가요
> String cached = em.find(Station.class, new StationId("A", "S1"))
>         .getNameKo();
> ```
>
> **결과**
>
> ```text out=25-isolation
> READ COMMITTED  첫 조회 가람역, 두 번째 조회 중앙역, find로 받은 객체 가람역
> REPEATABLE READ 첫 조회 가람역, 두 번째 조회 가람역, find로 받은 객체 가람역
> ```

#### 스레드를 바꾸면 트랜잭션이 따라오지 않아요

Spring은 트랜잭션과 `EntityManager`를 **현재 스레드**에 묶어 둬요. `@Async` 메서드나 `CompletableFuture`는 다른 스레드에서 실행되니, 새 스레드에서 `persist`를 부르자 `TransactionRequiredException`이 났어요.

| 지킬 것 | 이유 |
|---|---|
| 다른 스레드에 **엔티티를 넘기지 않아요** | 한 `EntityManager`와 그 엔티티는 여러 스레드가 함께 쓰도록 만들어지지 않았어요. 번호를 넘기고 새 트랜잭션으로 다시 읽어요 |
| 커밋 **전에** 다른 스레드를 부르지 않아요 | 새 스레드가 먼저 조회하면 아직 커밋되지 않은 행이라 못 찾아요 |

> [!quote]- 실행 기록 원본: 새 스레드의 트랜잭션
> ```java src=Ch25PropagationTest#thread
> pebble.rental.Rental rental = em.find(pebble.rental.Rental.class,
>         new pebble.rental.RentalId("A", "R02"));
> boolean here = TransactionSynchronizationManager.isActualTransactionActive();
> boolean there = CompletableFuture.supplyAsync(TransactionSynchronizationManager::isActualTransactionActive).join();
> ```
>
> **결과**
>
> ```text out=25-thread
> 부른 스레드의 트랜잭션 true, 새 스레드의 트랜잭션 false
> 새 스레드에서 persist  TransactionRequiredException: No EntityManager with actual transaction available for current thread - cannot reliably process 'persist' call
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 바깥이 잠근 행을 `REQUIRES_NEW` 안쪽이 또 고쳐요 | 바깥은 안쪽을, 안쪽은 바깥의 잠금을 기다려요. DB가 보기에 바깥은 놀고 있는 트랜잭션이라 **교착으로 보지 못하고**, 잠금 대기 시간이 다 돼야 끝나요 | 안쪽은 다른 표에만 쓰거나, 바깥이 끝난 뒤 실행해요 |
| 모든 메서드에 `REQUIRES_NEW`를 붙여요 | 연결이 두 배로 들고, 바깥이 실패해도 안쪽은 남아서 반쪽 상태가 돼요 | 정말 따로 남아야 하는 기록에만 써요 |
| 반복문 안에서 외부 API를 부르는 메서드에 `@Transactional`을 붙여요 | 트랜잭션이 전체 반복만큼 길어져요 | 저장할 때만 짧게 열어요 |

#### 더 나은 선택

| 하고 싶은 일 | 선택 | 연결 |
|---|---|---|
| 함께 성공하거나 실패해요 | `REQUIRED`(기본값) | 1개 |
| 바깥이 실패해도 꼭 남아야 하는 기록 | `REQUIRES_NEW`, 또는 바깥이 끝난 뒤 새 트랜잭션 | 2개, 또는 1개씩 차례로 |
| 일부만 되돌리고 계속해요 | JDBC만 쓸 때 저장점. JPA에서는 작업을 나눠요 | 1개 |
| 반드시 트랜잭션 안에서만 불려야 해요 | `MANDATORY`. 없으면 예외예요 | 바깥 것 |
| 외부 API를 불러요 | 트랜잭션 밖 | 0개 |
| 커밋된 뒤에 알려요 | `@TransactionalEventListener`, 꼭 전해야 하면 아웃박스 | |

돌멩이 서비스의 자전거 확보 코드(`BikeHolder`)에는 `MANDATORY`를 붙였어요. 혼자 불리면 자전거만 잠기고 승인 기록이 없는 반쪽이 되기 때문이에요.

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 바깥이 S1의 이름을 바꾸고 `flush`한 뒤, `REQUIRES_NEW` 안쪽에서도 S1의 이름을 바꿔 보세요. 무슨 일이 얼마나 걸려 일어날까요? [[#^ex-25|연습문제 25]] · [[#^sol-25|해설 25]]

**면접 질문**: "`REQUIRED`와 `REQUIRES_NEW`는 무엇이 다른가요?"
- 꼬리 질문: `REQUIRES_NEW`를 쓰다가 서비스 전체가 멈췄어요. 어떤 일이 일어났을까요?
- 꼬리 질문: 결제 API 호출은 트랜잭션 안과 밖 중 어디에 두시겠어요?
- 답과 채점 기준: [[#^iv-25|면접 질문 25]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 기본 전파는 이미 열린 트랜잭션에 올라타서, 함께 커밋되고 함께 롤백돼요.
2. `REQUIRES_NEW`는 바깥을 멈춰 두고 연결을 하나 더 써요. 풀이 모자라면 자기 자신을 기다려요.
3. 트랜잭션은 스레드와 DB 연결 하나에 묶여 있어서, 외부 API와 다른 스레드의 일은 되돌려 주지 못해요.

**다음 장으로 넘어갈 기준**: 우리 서비스에서 트랜잭션이 가장 긴 메서드를 찾아, 밖으로 뺄 수 있는 줄에 표시할 수 있으면 돼요.

#### 출처

- 논리와 물리 트랜잭션, 올라탄 쪽의 설정 무시, `REQUIRES_NEW`의 연결: [Spring Framework 7.0 Transaction Propagation](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/tx-propagation.html)
- `NESTED`를 기본으로 막는 이유: spring-orm 7.0.11 `JpaTransactionManager` 클래스 설명
- 멈추지 않는 풀 크기: [HikariCP About Pool Sizing](https://github.com/brettwooldridge/HikariCP/wiki/About-Pool-Sizing)
- 커밋에 묶인 이벤트: [Transaction-bound Events](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/event.html)
- 격리 수준: [MySQL 8.4 InnoDB 격리 수준](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html), [PostgreSQL 17 트랜잭션 격리](https://www.postgresql.org/docs/17/transaction-iso.html)
- 직접 실행: `Ch25PropagationTest` 7개 테스트를 두 DB에서 실행했어요. 외부 API를 기다린 시간은 이 실습 환경의 값이에요

---

### 26장. 다른 사용자가 먼저 변경했다면 누가 성공할까? ^jpa-26

#### 먼저 답부터

**아무 장치가 없으면 둘 다 성공하고, 늦게 저장한 쪽이 앞의 변경을 덮어써요. 버전을 두면 한 명만 이겨요.**

![[jpa-26-1_버전이라는_도장.svg]]

- 막는 방법은 셋이에요. **낙관적 잠금, 조건부 `UPDATE`, 비관적 잠금.** 모두 한 명만 이겨요.
- 다른 것은 진 사람이 **언제 알게 되는지, 기다리는지, 다시 하는지**예요.
- 진 쪽은 트랜잭션을 끝내고 **새 트랜잭션에서 처음부터** 다시 판단해요.

#### 어떤 일이 있었나요

> 남은 자전거는 B17 한 대예요. 두 사람이 거의 동시에 "대여하기"를 눌렀어요. 두 요청 모두 "사용 가능"을 읽었고, 두 요청 모두 "확보"로 바꿔 저장했어요. **두 사람 모두 성공 화면을 봤어요.** 자전거는 한 대인데요.

이 장을 마치면 상황에 맞는 방법 하나를 고르고, 진 쪽의 처리까지 쓸 수 있어요.

먼저 알면 좋은 것: 격리 수준과 트랜잭션의 경계([[#^jpa-25|25장]])

#### 눈으로 따라가기: 같은 `UPDATE`인데 0행이에요

| 방법 | 어떻게 막나 |
|---|---|
| **낙관적 잠금** (`@Version`) | 잠그지 않고 읽고, 저장할 때 "내가 읽은 뒤로 안 바뀌었나?"를 확인해요 |
| **조건부 `UPDATE`** | `where 상태 = 사용 가능`처럼 조건을 달고, 바뀐 행 수를 봐요 |
| **비관적 잠금** (`SELECT … FOR UPDATE`) | 읽을 때부터 행을 잠가 다른 사람을 기다리게 해요 |

버전은 공유 문서에 찍힌 "7번째 저장본"이라는 도장과 비슷해요. 이미 8번째가 나왔으면 거절당해요. 다른 점은, DB가 두 내용을 **합쳐 주지 않는다는** 거예요.

**돌멩이 서비스의 `Bike`에 있는 버전 필드**

```java
@Version
@Column(name = "version_no", nullable = false)
private int versionNo;        // 우리 코드는 읽기만 해요. 값은 Hibernate가 올려요
```

##### 실행 직전: 어느 줄에서 예외가 날까요?

`bike.hold()`는 상태가 `AVAILABLE`인지 확인하고 `HELD`로 바꿔요. 실패한 뒤 내 객체와 DB의 상태와 버전도 적어 보세요.

**코드: 읽은 뒤에 끼어든 사람**

```java src=Ch26VersionTest#conflict
tx.executeWithoutResult(status -> {
    Bike bike = bikes.findById(B17).orElseThrow();   // 버전 7을 읽었어요
    // 그사이 다른 사람이 확보하고 커밋했어요
    someoneElse(() -> bikes.findById(B17).orElseThrow().hold());
    bike.hold();   // 내 객체는 아직 AVAILABLE이라 통과해요
    mine[0] = bike;
});   // 커밋하려고 flush하는 순간 알게 돼요
```

##### 실행 직후: `hold()`는 통과하고 커밋할 때 알게 돼요

![[jpa-26-2_내_객체와_DB.svg]]

두 `UPDATE`의 문장과 값은 똑같았어요. Hibernate는 1행을 기대했는데 0행이라 예외를 던지고, Spring이 `ObjectOptimisticLockingFailureException`으로 바꿔 줬어요.

실패한 객체를 계속 쓰면 안 돼요. **버리고 새로 읽으세요.**

**정확히 말하면** 표준은 충돌을 확인하는 때를 flush나 커밋으로 정하고, 충돌하면 예외를 던지고 트랜잭션을 롤백 전용으로 만들라고 정했어요.

> [!quote]- 실행 기록 원본: 1행과 0행의 `UPDATE`
> ```text out=26-conflict
> 받은 예외 ObjectOptimisticLockingFailureException
> 실패한 내 객체 HELD·7
> DB의 실제 값   HELD·8
> 
>  1  select b1_0.bike_id,b1_0.tenant_id,b1_0.bike_state,b1_0.version_no
>       from bike b1_0
>       where (b1_0.bike_id,b1_0.tenant_id) in ((?,?))
>       바인딩 B17 | A  → 읽은 행 1
>  2  select b1_0.bike_id,b1_0.tenant_id,b1_0.bike_state,b1_0.version_no
>       from bike b1_0
>       where (b1_0.bike_id,b1_0.tenant_id) in ((?,?))
>       바인딩 B17 | A  → 읽은 행 1
>  3  update bike
>       set bike_state=?,version_no=?
>       where bike_id=? and tenant_id=? and version_no=?
>       바인딩 HELD | 8 | B17 | A | 7  → 바뀐 행 1
>  4  [commit]
>  5  update bike
>       set bike_state=?,version_no=?
>       where bike_id=? and tenant_id=? and version_no=?
>       바인딩 HELD | 8 | B17 | A | 7  → 바뀐 행 0
>  6  [rollback]
> ```

#### 버전이 없으면 앞사람의 수정이 조용히 사라져요

`Station`에는 버전이 없어요.

![[jpa-26-3_조용히_사라진_수정.svg]]

아무도 예외를 받지 않았어요. 이것을 **사라진 갱신(lost update)이라고** 해요. 오류가 없어서 로그로도 찾기 어려워요.

격리 수준을 `REPEATABLE READ`로 올리면 막아 줄까요? **DB마다 달라요.**

| DB | 늦게 저장한 쪽 | 최종 이름 |
|---|---|---|
| MySQL | 예외 없음 | 가람역(공사 중). **그대로 덮어썼어요** |
| PostgreSQL | `CannotAcquireLockException` | 가람역 3번 출구. **거절했어요** |

격리 수준의 이름만 믿고 설계하면 DB를 바꾸는 날 달라져요. 함께 고치는 데이터라면 `@Version`처럼 **코드에 드러나는 장치**를 쓰세요.

> [!quote]- 실행 기록 원본: 버전 없는 수정과 `REPEATABLE READ`
> ```java src=Ch26VersionTest#lost-update
> tx.executeWithoutResult(status -> {
>     Station mine = em.find(Station.class, s1);   // "가람역"을 읽었어요
>     someoneElse(() -> {
>         Station theirs = em.find(Station.class, s1);
>         theirs.rename(theirs.getNameKo() + " 3번 출구");
>     });
>     mine.rename(mine.getNameKo() + "(공사 중)");   // 옛 이름에 덧붙였어요
> });
> ```
>
> **결과**
>
> ```text out=26-lost-update
> 최종 이름 가람역(공사 중)
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  3  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 가람역 3번 출구 | S1 | A  → 바뀐 행 1
>  4  [commit]
>  5  update station set name_ko=? where station_id=? and tenant_id=?
>       바인딩 가람역(공사 중) | S1 | A  → 바뀐 행 1
>  6  [commit]
> ```
>
> **`REPEATABLE READ`, MySQL**
>
> ```text out=26-isolation
> 예외 없음
> 최종 이름 가람역(공사 중)
> ```
>
> **`REPEATABLE READ`, PostgreSQL**
>
> ```text out=postgres/26-isolation
> CannotAcquireLockException
>   PSQLException: ERROR: could not serialize access due to concurrent update
> 최종 이름 가람역 3번 출구
> ```

#### 화면이 열려 있는 동안은 버전을 직접 비교해요

`@Version`은 **한 트랜잭션 안에서** 읽고 쓰는 사이를 지켜요. 관리자가 수정 화면을 10분 동안 열어 두면, 저장 요청은 최신 버전을 새로 읽으니 충돌이 없어요.

![[jpa-26-4_화면이_열려_있는_동안.svg]]

**코드: 화면이 처음 본 버전을 돌려받아 비교하기**

```java src=Ch26VersionTest#form
// 화면이 처음 받았던 버전을 되돌려 보내요
record HoldForm(String bikeId, int version) {}

private void submit(HoldForm form) {
    Bike bike = bikes.findById(new BikeId("A", form.bikeId())).orElseThrow();
    if (bike.getVersionNo() != form.version())
        throw new OptimisticLockingFailureException("화면을 연 뒤에 바뀌었어요. 화면 "
                + form.version() + ", 지금 " + bike.getVersionNo());
    // 바꾼 필드가 없어도 버전을 올려요
    em.lock(bike, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
}
```

`OPTIMISTIC_FORCE_INCREMENT`는 바꾼 필드가 없어도 버전을 올려요. 자식만 바꿨는데 부모의 버전도 올리고 싶을 때 써요. 여기서는 "이 화면으로 한 번 제출했다"는 표시로 썼어요.

> [!note]- 더 깊이: 화면의 버전을 엔티티에 넣으면 안 되나요?
> ```java src=Ch27DeleteTest#by-hand
> v.run(em -> {
>     Draft draft = em.find(Draft.class, 1L);
>     draft.version = 0;   // 화면이 들고 있던 옛 버전을 넣었어요
>     draft.text = "옛 화면에서 고침";
> });
> ```
>
> **결과**
>
> ```text out=26-version-by-hand
>  1  select d1_0.id,d1_0.text,d1_0.version from Draft d1_0 where d1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  update Draft set text=?,version=? where id=? and version=?
>       바인딩 옛 화면에서 고침 | 2 | 1 | 1  → 바뀐 행 1
>  3  [commit]
> 커밋됨: 옛 화면에서 고침
> 같은 값을 merge로: OptimisticLockException
> ```
>
> DB의 버전은 1이고 화면의 버전은 0인데 **통과했어요.** Hibernate는 조건을 만들 때 필드의 값이 아니라 **읽을 때 기억해 둔 버전**을 써요(바인딩의 마지막 값이 1이에요).
>
> 반면 준영속 객체를 `merge`하면 그 객체의 버전을 비교해 줘서 예외가 났어요. 하지만 화면에서 온 값으로 엔티티를 통째로 만들어 `merge`하면 화면에 없는 필드가 지워지는 문제가 있으니([[#^jpa-07|07장]]) 직접 비교하는 쪽을 권해요.

> [!quote]- 실행 기록 원본: 같은 화면을 두 번 제출
> ```text out=26-form
> 첫 제출 뒤 AVAILABLE·8
>  1  select b1_0.bike_id,b1_0.tenant_id,b1_0.bike_state,b1_0.version_no
>       from bike b1_0
>       where (b1_0.bike_id,b1_0.tenant_id) in ((?,?))
>       바인딩 B17 | A  → 읽은 행 1
>  2  update bike set version_no=? where bike_id=? and tenant_id=? and version_no=?
>       바인딩 8 | B17 | A | 7  → 바뀐 행 1
>  3  [commit]
> 같은 화면으로 한 번 더: 화면을 연 뒤에 바뀌었어요. 화면 7, 지금 8
> ```

#### 비관적 잠금은 줄을 세워 최신 값을 읽게 해요

![[jpa-26-5_줄을_서서_최신_값.svg]]

**코드: 잠그면서 읽는 저장소 메서드**

```java src=BikeRepository#lock
@Lock(LockModeType.PESSIMISTIC_WRITE)           // 읽으면서 행을 잠가요
@QueryHints(@QueryHint(                         // 3초까지만 기다려요
        name = "jakarta.persistence.lock.timeout", value = "3000"))
@Query("select b from Bike b where b.id = :id")
Optional<Bike> findLocked(@Param("id") BikeId id);
```

옛 값으로 판단할 일이 없으니 진 쪽이 바로 "이미 확보됐어요"라고 말할 수 있어요. PostgreSQL에서는 `for no key update`가 나가요. 이 행을 외래키로 가리키는 `INSERT`는 막지 않는 조금 약한 잠금이에요.

얼마나 기다릴지는 `jakarta.persistence.lock.timeout`으로 정해요. 다른 트랜잭션이 행을 잠가 둔 상태에서 실행했어요.

| 넣은 값 | MySQL | PostgreSQL |
|---|---|---|
| `-2` (잠긴 행 건너뛰기) | 약 0초, 0건 | 약 0초, 0건 |
| `0` (기다리지 않음) | 약 0초, 예외 | 약 0초, 예외 |
| `1000` (1초) | **약 10초**, 예외 | 약 1초, 예외 |

> [!warning] MySQL에서 1초라고 적었는데 10초를 기다렸어요
> PostgreSQL에서는 Hibernate가 `set local lock_timeout`을 먼저 보내 정말 1초만 기다렸어요. MySQL에서는 같은 힌트가 **아무 SQL도 만들지 않았고**, 접속할 때 정한 `innodb_lock_wait_timeout`(이 실습은 10초, MySQL 기본값은 50초)만큼 기다렸어요. Hibernate 안내서도 지원하지 않는 DB에서는 이 힌트를 무시한다고 적었어요.
>
> 그래서 MySQL에서는 접속 문자열로 정해요: `sessionVariables=innodb_lock_wait_timeout=5`. 이 실습의 `application.yaml`도 그렇게 했어요.

> [!quote]- 실행 기록 원본: 기다린 뒤 읽은 값과 대기 제한
> ```text out=26-pessimistic
> 기다린 뒤 읽은 값 HELD·8, 기다렸나 true
> 
> select b1_0.bike_id,b1_0.tenant_id,b1_0.bike_state,b1_0.version_no from bike b1_0 where (b1_0.bike_id,b1_0.tenant_id)=(?,?) for update of b1_0
> ```
>
> **대기 제한을 넣은 코드**
>
> ```java src=Ch26VersionTest#timeout
> int found = tx.execute(s ->
>         em.createQuery("select b from Bike b where b.id = :id",
>                 Bike.class)
>         .setParameter("id", B17)
>         .setLockMode(LockModeType.PESSIMISTIC_WRITE)
>         .setHint("jakarta.persistence.lock.timeout",
>                 option.getValue()).getResultList().size());
> ```
>
> **MySQL**
>
> ```text out=26-lock-timeout
> [-2 (잠긴 행 건너뛰기)] 약 0초: 결과 0건
>     select … from bike b1_0 where (b1_0.bike_id,b1_0.tenant_id)=(?,?) for update of b1_0 skip locked
> [0 (기다리지 않음)] 약 0초: LockTimeoutException / SQLException: Statement aborted because lock(s) could not be acquired immediately and NOWAIT is set.
>     select … from bike b1_0 where (b1_0.bike_id,b1_0.tenant_id)=(?,?) for update of b1_0 nowait
> [1000 (1초)] 약 10초: LockTimeoutException / MySQLTransactionRollbackException: Lock wait timeout exceeded; try restarting transaction
>     select … from bike b1_0 where (b1_0.bike_id,b1_0.tenant_id)=(?,?) for update of b1_0
> ```
>
> **PostgreSQL**
>
> ```text out=postgres/26-lock-timeout
> [-2 (잠긴 행 건너뛰기)] 약 0초: 결과 0건
>     select … from bike b1_0 where (b1_0.bike_id,b1_0.tenant_id)=(?,?) for no key update of b1_0 skip locked
> [0 (기다리지 않음)] 약 0초: PessimisticLockException / PSQLException: ERROR: could not obtain lock on row in relation "bike"
>     select … from bike b1_0 where (b1_0.bike_id,b1_0.tenant_id)=(?,?) for no key update of b1_0 nowait
> [1000 (1초)] 약 1초: PessimisticLockException / PSQLException: ERROR: canceling statement due to lock timeout
>     select current_setting('lock_timeout', true)
>     set local lock_timeout = 1000
>     select … from bike b1_0 where (b1_0.bike_id,b1_0.tenant_id)=(?,?) for no key update of b1_0
> ```

#### 조건부 `UPDATE`는 돌아온 숫자를 봐야 해요

![[jpa-26-6_조건을_단_한_문장.svg]]

**코드: "사용 가능하면 확보로"를 문장 하나에 맡기기**

```java src=BikeRepository#hold-if
@Modifying
@Query("""
        update Bike b
        set b.bikeState = HELD, b.versionNo = b.versionNo + 1
        where b.id = :id and b.bikeState = AVAILABLE
          and b.versionNo = :expectedVersion""")
int holdIf(@Param("id") BikeId id,
           @Param("expectedVersion") int expectedVersion);
```

DB는 `UPDATE`할 때 행을 잠그니까, 두 문장이 동시에 와도 차례로 실행돼요. 0행만으로는 이유를 알 수 없어요. 자전거가 없는지, 이미 확보됐는지, 버전이 다른지는 **다시 읽어 봐야** 해요.

이 방법은 엔티티를 거치지 않는 벌크 연산이라 다음 장의 주의점이 모두 적용돼요. 버전도 우리가 직접 올렸어요(`versionNo + 1`).

> [!quote]- 실행 기록 원본: 같은 조건으로 두 번
> ```java src=Ch26VersionTest#conditional
> // AVAILABLE이고 버전이 7이면 HELD로
> int first = tx.execute(s -> bikes.holdIf(B17, 7));
> int second = tx.execute(s -> bikes.holdIf(B17, 7));
> ```
>
> **결과**
>
> ```text out=26-conditional
> 첫 번째 1행, 두 번째 0행, DB HELD·8
>  1  update bike b1_0
>       set bike_state='HELD',version_no=(b1_0.version_no+1)
>       where (b1_0.bike_id,b1_0.tenant_id)=(?,?) and b1_0.bike_state='AVAILABLE' and b1_0.version_no=?
>       바인딩 B17 | A | 7  → 바뀐 행 1
>  2  [commit]
>  3  update bike b1_0
>       set bike_state='HELD',version_no=(b1_0.version_no+1)
>       where (b1_0.bike_id,b1_0.tenant_id)=(?,?) and b1_0.bike_state='AVAILABLE' and b1_0.version_no=?
>       바인딩 B17 | A | 7  → 바뀐 행 0
>  4  [commit]
> ```

#### 잠그는 순서가 다르면 서로를 기다려요

**교착(deadlock)은** 두 트랜잭션이 상대가 쥔 잠금을 서로 기다려 영원히 끝나지 않는 상태예요.

![[jpa-26-7_서로를_기다려요.svg]]

DB가 원을 찾아내고 **한쪽을 골라 롤백**시켜요. 나머지는 성공해요. 동시성이 있는 곳에서 생길 수 있는 일이라 두 가지로 대비해요. 여러 행은 **항상 같은 순서**(예: 번호순)로 잠그고, 그래도 나면 **새 트랜잭션으로 다시** 해요.

자전거를 한 대씩만 바꿔도 교착이 나는 순서가 있어요. `approval`은 `bike`를 외래키로 가리켜요.

![[jpa-26-8_자식을_먼저_넣으면.svg]]

MySQL은 자식 행을 넣을 때 부모가 정말 있는지 확인하면서 **부모 행에 공유 잠금**을 걸어요. PostgreSQL의 외래키 잠금은 키가 아닌 열의 `UPDATE`를 막지 않아서, 승인을 먼저 넣어도 둘 다 성공했어요.

그래서 돌멩이 서비스의 승인 코드는 **자전거를 먼저 바꾸고 승인을 나중에** 넣어요.

> [!quote]- 실행 기록 원본: 반대 순서의 교착과 외래키의 교착
> ```java src=Ch26VersionTest#deadlock
> Runnable up = () -> tx.executeWithoutResult(s -> {
>     bikes.findLocked(B17);
>     meet(both);
>     bikes.findLocked(B18);
> });
> Runnable down = () -> tx.executeWithoutResult(s -> {
>     bikes.findLocked(B18);
>     meet(both);
>     bikes.findLocked(B17);
> });   // 반대 순서예요
> ```
>
> **결과**
>
> ```text out=26-deadlock
> 한쪽은 성공
> 한쪽은 CannotAcquireLockException
>   MySQLTransactionRollbackException: Deadlock found when trying to get lock; try restarting transaction
> ```
>
> **승인 행을 먼저 넣은 코드**
>
> ```java src=Ch26VersionTest#fk-deadlock
> // 자식 행을 넣고
> jdbc.update("insert into approval "
>         + "values ('A', ?, 'U1', 'APPROVE', ?, 'B17', ?)", id, "key-" + id,
>                 version);
> meet(both);   // 상대도 자식 행을 넣었어요
> // 부모 행을 바꿔요
> jdbc.update("update bike set bike_state = 'HELD' where tenant_id = 'A' "
>         + "and bike_id = 'B17'");
> ```
>
> **MySQL**
>
> ```text out=26-fk-deadlock
> 한쪽은 성공
> 한쪽은 CannotAcquireLockException
>   MySQLTransactionRollbackException: Deadlock found when trying to get lock; try restarting transaction
> ```
>
> **PostgreSQL**
>
> ```text out=postgres/26-fk-deadlock
> 한쪽은 성공
> 한쪽은 성공
> ```

#### 진 쪽은 새 트랜잭션에서 다시 해요

![[jpa-26-9_어디서_다시_하나.svg]]

DB의 자전거는 아직 `AVAILABLE`인데, 첫 시도가 바꿔 놓은 **내 객체가 `HELD`로 남아** 있었어요. 사용자에게 거짓말을 한 셈이에요.

**코드: 시도마다 새 트랜잭션을 여는 재시도**

```java src=Ch26VersionTest#retry-outside
RetryTemplate retry = new RetryTemplate(RetryPolicy.builder()
        .includes(OptimisticLockingFailureException.class).maxRetries(2)
        .delay(java.time.Duration.ofMillis(20)).build());
// 시도마다 새 트랜잭션이에요
retry.invoke(() -> tx.executeWithoutResult(status -> disturbedHold.run()));
```

| 재시도의 규칙 | 이유 |
|---|---|
| 실패한 트랜잭션을 롤백하고 끝내요 | 남은 객체와 잠금을 버려요 |
| 처음부터 다시 읽고 다시 판단해요 | 그사이 상황이 바뀌었어요 |
| 횟수를 정해요 | 끝없이 다시 하면 몰린 요청이 더 몰려요 |
| 다시 해도 되는 예외만 골라요 | "이미 확보됐어요"는 다시 해도 같아요 |

`RetryTemplate`은 Spring Framework 7부터 기본으로 들어 있어요. `@Retryable`과 `@Transactional`을 같은 메서드에 붙이면 **재시도가 바깥쪽**에 놓여서 시도마다 새 트랜잭션이 열려요. Spring 문서가 약속한 순서이고, 실험에서도 서로 다른 트랜잭션 두 개였어요.

> [!quote]- 실행 기록 원본: 안에서 다시, 바깥에서 다시, `@Retryable`
> ```java src=Ch26VersionTest#retry-inside
> tx.executeWithoutResult(status -> {
>     try { disturbedHold.run(); }
>     // 같은 트랜잭션, 같은 영속성 컨텍스트예요
>     catch (OptimisticLockingFailureException e) {
>         disturbedHold.run();
>     }
> });
> ```
>
> **안에서 다시 했을 때와 바깥에서 다시 했을 때**
>
> ```text out=26-retry
> 안에서 다시: BikeUnavailableException
>   DB AVAILABLE·8, 시도 2번
> 바깥에서 다시: 통과
>   DB HELD·10, 시도 2번
> ```
>
> **애너테이션으로 쓴 코드**
>
> ```java src=Ch26VersionTest#retryable
> // @Retryable을 켜요
> @TestConfiguration(proxyBeanMethods = false) @EnableResilientMethods
> static class Resilience {
>     @Bean HoldService holdService(BikeRepository bikes) {
>         return new HoldService(bikes);
>     }
> }
> 
> static class HoldService {
>     private final BikeRepository bikes;
>     // 시도마다 어떤 트랜잭션이었나 적어요
>     static final java.util.List<Object> transactions = new java.util.ArrayList<>();
>     static Runnable disturb = () -> {};
>     HoldService(BikeRepository bikes) { this.bikes = bikes; }
> 
>     @Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 2,
>             delay = 20)
>     @Transactional
>     public void hold(BikeId id) {
>         transactions.add(TransactionAspectSupport.currentTransactionStatus());
>         Bike bike = bikes.findById(id).orElseThrow();
>         if (transactions.size() == 1) disturb.run();   // 첫 시도만 방해해요
>         bike.hold();
>     }   // 충돌은 커밋할 때 알게 돼요
> }
> ```
>
> **결과**
>
> ```text out=26-retryable
> 시도 2번, 서로 다른 트랜잭션 2개, DB HELD·9
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `if (state == AVAILABLE)` 확인만 믿어요 | 확인과 저장 사이에 다른 사람이 끼어들 수 있어요 | 확인은 친절한 메시지용이고, 막는 것은 버전, 조건부 `UPDATE`, 잠금, 유일 제약이에요 |
| `synchronized`로 막아요 | 서버가 두 대면 소용없어요. 한 대여도 `@Transactional`과 함께 붙이면 잠금이 **커밋보다 먼저** 풀려요. 프록시가 커밋하는 것은 메서드가 끝난 뒤니까요 | DB에서 막아요 |
| 비관적 잠금을 쥔 채 외부 API를 불러요 | 같은 자전거를 보는 모든 사람이 그동안 기다려요 | API는 트랜잭션 밖에서 불러요 |
| 버전 필드에 세터를 만들거나, DB를 직접 고칠 때 버전을 안 올려요 | 다른 사람의 낙관적 잠금이 알아채지 못해요 | 운영 SQL에도 버전 올리기를 적어요([[#^jpa-27\|27장]]) |

#### 더 나은 선택

| | 낙관적 잠금(`@Version`) | 조건부 `UPDATE` | 비관적 잠금 |
|---|---|---|---|
| 진 쪽이 아는 때 | flush나 커밋 | 바로(0행) | 기다린 뒤 최신 값을 읽고 |
| 기다림 | `UPDATE`가 겹칠 때 잠깐 | `UPDATE`가 겹칠 때 잠깐 | 앞사람이 끝날 때까지 |
| 엔티티의 업무 메서드 | 써요 | 못 써요. 규칙이 SQL로 가요 | 써요 |
| 어울리는 곳 | 충돌이 드물고 규칙이 복잡해요 | 한 문장으로 끝나는 상태 변경, 재고 빼기 | 충돌이 잦고 다시 하기 비싸요 |
| 주의 | 재시도 코드가 필요해요 | 버전과 관리 중인 객체를 직접 챙겨요 | 대기 제한과 잠그는 순서를 정해요 |

돌멩이 서비스의 자전거 확보는 셋을 모두 만들어 [[#^jpa-34|34장]]에서 같은 시험을 통과시키고, 그 결과로 골라요.

#### 스스로 확인하기

**직접 바꿔 볼 과제**: `bike.hold()`를 부른 직후와 `flush()`한 직후에 `bike.getVersionNo()`를 찍어 보세요. 응답에 버전을 담는다면 어느 때 읽어야 할까요? [[#^ex-26|연습문제 26]] · [[#^sol-26|해설 26]]

**면접 질문**: "낙관적 잠금과 비관적 잠금은 언제 쓰나요?"
- 꼬리 질문: 낙관적 잠금이 실패하면 어떻게 처리하나요? 같은 트랜잭션에서 다시 하면 안 되나요?
- 꼬리 질문: 수정 화면을 오래 열어 둔 사용자의 덮어쓰기는 `@Version`만으로 막히나요?
- 답과 채점 기준: [[#^iv-26|면접 질문 26]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 버전은 `UPDATE`의 조건으로 들어가고, 0행이면 내가 읽은 뒤에 누군가 바꿨다는 뜻이에요.
2. 잠금은 기다릴 시간과 순서를 정해야 하고, 시간을 정하는 방법은 DB마다 달라요.
3. 진 쪽은 트랜잭션을 끝내고 새 트랜잭션에서 처음부터 다시 판단해요.

**다음 장으로 넘어갈 기준**: "자전거 한 대에 두 요청"의 순서를 그리고, 세 방법에서 진 쪽이 각각 무엇을 받는지 말할 수 있으면 돼요.

#### 출처

- 낙관적 잠금, 버전, 잠금 모드: [Jakarta Persistence 3.2 명세 3.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2052), 예외는 [3.5.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#optimisticlockexception)
- 지원하지 않으면 잠금 대기 힌트를 무시함: [Hibernate 7.4 사용자 안내서 locking query hints](https://docs.hibernate.org/orm/7.4/userguide/html_single/#locking-jpa-query-hints)
- `@Lock`: [Spring Data JPA 4.1 Locking](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/locking.html)
- 재시도와 트랜잭션의 순서: [Spring Framework 7.0 Resilience Features](https://docs.spring.io/spring-framework/reference/7.0/core/resilience.html), [Using @Transactional](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/annotations.html)
- MySQL의 잠금 대기 기본값, 외래키 확인 때의 공유 잠금, 교착 뒤 재시도: [innodb_lock_wait_timeout](https://dev.mysql.com/doc/refman/8.4/en/innodb-parameters.html), [Locks Set by SQL Statements](https://dev.mysql.com/doc/refman/8.4/en/innodb-locks-set.html), [Deadlocks](https://dev.mysql.com/doc/refman/8.4/en/innodb-deadlocks-handling.html)
- PostgreSQL의 행 잠금 종류: [PostgreSQL 17 Explicit Locking](https://www.postgresql.org/docs/17/explicit-locking.html)
- 직접 실행: `Ch26VersionTest` 12개, `Ch27DeleteTest`의 버전 실험 1개를 두 DB에서 실행했어요

---

### 27장. 벌크 UPDATE 이후 왜 화면에 옛 값이 나올까? ^jpa-27

#### 먼저 답부터

**벌크 연산은 영속성 컨텍스트를 거치지 않고 DB를 바로 바꿔요. 이미 읽어 둔 객체는 그 사실을 몰라요.**

![[jpa-27-1_컨텍스트를_지나쳐요.svg]]

- 벌크 **전에** 밀린 변경을 내보내요(flush).
- 벌크 **뒤에** 옛 객체를 비워요(clear).
- 버전, 수정 시각, 콜백, 연쇄 삭제는 벌크가 해 주지 않아요. **문장에 직접** 적어요.

#### 어떤 일이 있었나요

> 이벤트로 모든 대여를 100원씩 깎아 주기로 했어요. 한 건씩 바꾸면 느리니 `UPDATE` 한 문장으로 끝냈어요. DB를 보니 900원이에요. 그런데 같은 요청이 돌려준 **화면에는 1,000원이** 찍혀 있어요.

이 장을 마치면 벌크와 엔티티를 한 트랜잭션에서 섞어도 값을 잃지 않고, 네 가지 삭제 방법의 차이를 말할 수 있어요.

먼저 알면 좋은 것: 1차 캐시([[#^jpa-04|04장]]), 낙관적 잠금([[#^jpa-26|26장]])

#### 눈으로 따라가기: `SELECT`가 나갔는데도 옛 값이에요

**벌크(bulk) 연산은** 한 문장으로 여러 행을 바꾸는 `UPDATE`나 `DELETE`예요. 이름은 "대량"이지만 한 행만 바꿔도 이 길로 가면 같은 규칙이 적용돼요.

##### 실행 직전: 세 숫자를 적어 보세요

`again`, `queried`, `column`은 각각 얼마일까요? `queried`는 JPQL로 **새로 조회**한 거예요.

**코드: 요금을 깎고 세 번 물어보기**

```java src=Ch27BulkTest#stale
Rental rental = em.find(Rental.class, R03);   // 요금 1,000원
int changed = bulk.discountPlain();   // 전부 100원 할인
int again = em.find(Rental.class, R03).getFeeKrw();   // 다시 찾아도
int queried = em.createQuery("select r from Rental r where r.id = :id",
        Rental.class)
        // JPQL로 다시 조회해도
        .setParameter("id", R03).getSingleResult().getFeeKrw();
int column = em.createQuery("select r.feeKrw from Rental r "
        + "where r.id = :id", Integer.class)
        .setParameter("id", R03).getSingleResult();   // 값만 조회하면
```

##### 실행 직후: 새로 조회한 엔티티도 1,000원이에요

![[jpa-27-2_세_번_물었어요.svg]]

**정확히 말하면** `SELECT`는 나갔고 DB도 900원을 줬어요. 같은 번호의 객체가 이미 관리 중이면 Hibernate는 읽어 온 900원을 버리고 **기존 객체를 그대로** 줘요. 아직 저장하지 않은 수정을 덮어쓰지 않으려는 약속이에요. 요금만 조회하면 객체를 거치지 않아서 900원이에요.

> [!quote]- 실행 기록 원본: 벌크 메서드와 네 번의 조회
> ```java src=BulkRentals#modifying
> @Modifying @Query(DISCOUNT)
> int discountPlain();
> 
> @Modifying(clearAutomatically = true) @Query(DISCOUNT)
> int discountThenClear();
> 
> @Modifying(flushAutomatically = true, clearAutomatically = true) @Query(DISCOUNT)
> int flushDiscountClear();
> ```
>
> `DISCOUNT`는 A 지역의 끝난 대여 중 100원 이상인 것을 100원 깎는 JPQL이에요.
>
> **결과**
>
> ```text out=27-stale
> 바뀐 행 5
> find 1000원, JPQL 엔티티 조회 1000원, JPQL 값 조회 900원
> refresh 뒤 900원
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?))
>       바인딩 R03 | A  → 읽은 행 1
>  2  update rental r1_0
>       set fee_krw=(r1_0.fee_krw-100)
>       where r1_0.tenant_id='A' and r1_0.ride_state='CLOSED' and r1_0.fee_krw>=100
>       → 바뀐 행 5
>  3  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id)=(?,?)
>       바인딩 R03 | A  → 읽은 행 1
>  4  select r1_0.fee_krw from rental r1_0 where (r1_0.rental_id,r1_0.tenant_id)=(?,?)
>       바인딩 R03 | A  → 읽은 행 1
>  5  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?))
>       바인딩 R03 | A  → 읽은 행 1
>  6  [commit]
> ```

#### 옛 객체로 다시 쓰면 할인이 되돌아가요

벌크로 깎은 뒤에, 먼저 읽어 둔 객체의 **대여소만** 바꿨어요.

![[jpa-27-3_되돌아간_요금.svg]]

Hibernate의 `UPDATE`는 기본으로 모든 열을 담아요([[#^jpa-06|06장]]). 객체가 들고 있던 옛 요금이 함께 나간 거예요. 창고의 물건값을 바꿔 붙인 뒤 옛 메모를 보고 가격표를 다시 쓴 셈이에요.

> [!quote]- 실행 기록 원본: 대여소만 바꾼 `UPDATE`
> ```java src=Ch27BulkTest#stale-write
> Rental rental = em.find(Rental.class, R03);   // 요금 1,000원을 들고 있어요
> Station park = em.find(Station.class, new StationId("A", "S4"));
> bulk.discountPlain();                                            // DB는 900원
> rental.departFrom(park);   // 대여소만 바꿨어요
> ```
>
> **결과**
>
> ```text out=27-stale-write
> 커밋된 값 U2 S4 1000
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?))
>       바인딩 R03 | A  → 읽은 행 1
>  2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S4 | A  → 읽은 행 1
>  3  update rental r1_0
>       set fee_krw=(r1_0.fee_krw-100)
>       where r1_0.tenant_id='A' and r1_0.ride_state='CLOSED' and r1_0.fee_krw>=100
>       → 바뀐 행 5
>  4  update rental
>       set fee_krw=?,ride_state=?,rider_id=?,started_utc=?,station_id=?
>       where rental_id=? and tenant_id=?
>       바인딩 1000 | CLOSED | U2 | 2026-05-18T00:00:00Z | S4 | R03 | A  → 바뀐 행 1
>  5  [commit]
> ```

#### 비우기만 하면 아직 안 나간 수정을 잃어요

벌크를 부르기 전에 대여소 이름도 바꿔 두었다고 해요.

![[jpa-27-4_비우기_전에_내보내요.svg]]

`clear`만 켠 쪽은 대여소의 `UPDATE`가 **아예 나가지 않았어요.** 예외도 없어요. 두 설정을 함께 켜세요.

**벌크 메서드의 기본형**

```java
@Modifying(flushAutomatically = true, clearAutomatically = true)
@Query("update Rental r set …")
int 이름();     // 바뀐 행 수를 돌려받아요
```

`clear`를 하면 그때까지 읽은 **모든** 객체가 준영속이 돼요. 벌크 뒤에 옛 변수를 고쳐도 저장되지 않아요. 가장 안전한 모양은 **벌크 하나만 하는 트랜잭션**이에요.

> [!note]- 더 깊이: "저는 `clear`만 켰는데 저장되던데요?"
> 바뀐 엔티티가 **벌크와 같은 표**이면 그럴 수 있어요.
>
> ```java src=Ch27BulkTest#auto-flush
> // 바뀐 엔티티가 rental 표예요
> em.find(Rental.class, new RentalId("A", "R06")).close(800);
> bulk.discountThenClear();   // 벌크 대상도 rental 표예요
> ```
>
> **결과**
>
> ```text out=27-auto-flush
> R06 U4 S3 700
>   update rental set fee_krw=?,ride_state=?,rider_id=?,started_utc=?,station_id=? where …
>   update rental r1_0 set fee_krw=(r1_0.fee_krw-100) where …
> ```
>
> Hibernate는 벌크를 실행하기 전에 그 표와 관련된 변경이 있으면 먼저 flush해요. 다른 표의 변경은 관련 없다고 보고 남겨 두고요. **표에 따라 저장됐다가 안 됐다가** 하니 우연에 기대지 마세요.

> [!quote]- 실행 기록 원본: `clear`만 켰을 때와 둘 다 켰을 때
> ```java src=Ch27BulkTest#pending
> // 아직 UPDATE가 안 나갔어요
> em.find(Station.class, new StationId("A", "S1")).rename("중앙역");
> if (flush) bulk.flushDiscountClear(); else bulk.discountThenClear();
> ```
>
> **결과**
>
> ```text out=27-pending
> clearAutomatically만
>   대여소 이름 가람역
>   update rental r1_0 set fee_krw=(r1_0.fee_krw-100) where …
> flushAutomatically + clearAutomatically
>   대여소 이름 중앙역
>   update station set name_ko=? where …
>   update rental r1_0 set fee_krw=(r1_0.fee_krw-100) where …
> ```

#### 벌크가 버전을 올리지 않으면 남을 속여요

내가 자전거를 읽은 뒤에 누군가 벌크로 모든 자전거의 상태를 되돌렸어요. 그 뒤에 내가 저장해요.

![[jpa-27-5_버전이_그대로면.svg]]

표준은 벌크가 낙관적 잠금 검사를 지나친다고 분명히 적고, 버전은 직접 올리라고 해요. `set b.versionNo = b.versionNo + 1`을 적거나(**표준**), Hibernate의 `update versioned`를 써요(**Hibernate 전용**).

수정 시각과 콜백도 건너뛰어요. 같은 글을 두 방법으로 바꿨어요.

| 바꾼 방법 | 수정 시각(`@UpdateTimestamp`) | `@PreUpdate` 콜백 |
|---|---|---|
| 엔티티 | 방금으로 바뀜 | 1번 |
| 벌크 | **2020년 그대로** | **0번** |

감사(누가 언제 바꿨나) 기록을 콜백에 맡겨 두었다면 **벌크로 바꾼 행만 기록이 빠져요.** 문장에 `set … , n.updatedAt = :now`를 적거나, 그 기록이 꼭 필요하면 DB 트리거를 생각해요. 감사 기록은 [[#^jpa-30|30장]]에서 이어가요.

> [!quote]- 실행 기록 원본: 버전과 콜백 실험
> ```text out=27-version
> update Bike b set b.bikeState = AVAILABLE where b.id.tenantId = 'A'
>   SQL  update bike b1_0 set bike_state='AVAILABLE' where b1_0.tenant_id='A'
>   결과 통과(중간의 벌크 변경을 눈치채지 못함)
> update versioned Bike b set b.bikeState = AVAILABLE where b.id.tenantId = 'A'
>   SQL  update bike b1_0 set bike_state='AVAILABLE',version_no=(b1_0.version_no+1) where b1_0.tenant_id='A'
>   결과 ObjectOptimisticLockingFailureException
> ```
>
> **수정 시각과 콜백이 있는 엔티티**
>
> ```java src=Ch27DeleteTest#audited
> @Entity(name = "Notice") static class Notice {
>     @Id Long id;
>     String text;
>     @UpdateTimestamp Instant updatedAt;   // Hibernate가 UPDATE 때 채워요
>     int callbacks;
>     @PreUpdate void changed() { callbacks++; }          // JPA 생명주기 콜백이에요
>     Notice() {}
>     Notice(Long id, String text) { this.id = id; this.text = text; }
> }
> ```
>
> **결과**
>
> ```text out=27-callbacks
> update Notice set callbacks=?,text=?,updatedAt=? where id=?
> update Notice n1_0 set text='벌크로 바꿈' where n1_0.id=2
> 1번 엔티티로 바꿈  수정 시각 방금으로 바뀜, 콜백 1번
> 2번 벌크로 바꿈   수정 시각 2020년 그대로, 콜백 0번
> ```

#### 한 문장으로 지우면 자식을 챙기지 않아요

앨범 세 개에 사진이 두 장씩 있고, `cascade = ALL`과 `orphanRemoval = true`가 켜져 있어요. 네 가지 방법으로 앨범을 모두 지웠어요.

| 방법 | 하는 일 | `SELECT` | `DELETE` | 삭제 콜백 | 결과 |
|---|---|---|---|---|---|
| `deleteAll()` | 모두 **읽고** 한 건씩 `remove` | 4 | 9 | 3 | 성공 |
| 이름으로 만든 `deleteBy…` | 역시 읽고 한 건씩 `remove` | 4 | 9 | 3 | 성공 |
| `deleteAllInBatch()` | `DELETE` 한 문장 | 0 | 1 | **0** | **외래키 위반** |
| `@Query("delete …")` | `DELETE` 한 문장 | 0 | 1 | **0** | **외래키 위반** |

`deleteBy…`는 문장 하나 같지만 만 건이면 만 건을 객체로 만들어요. 한 문장짜리는 `cascade`를 몰라요. 자식을 먼저 벌크로 지우고 부모를 지우거나, DB의 `ON DELETE CASCADE`에 맡겨요.

`deleteAllInBatch`의 "배치"는 JDBC 배치([[#^jpa-28|28장]])가 아니라 **"한 문장으로"라는 뜻**이에요.

> [!quote]- 실행 기록 원본: 네 가지 삭제
> ```java src=Ch27DeleteTest#repository
> interface Albums extends JpaRepository<Album, Long> {
>     long deleteByIdGreaterThanEqual(Long id);   // 파생 삭제
>     // JPQL 벌크 삭제
>     @Modifying @Query("delete from Album a "
>             + "where a.id >= :id") int deleteBulk(Long id);
> }
> ```
>
> **결과**
>
> ```text out=27-deletes
> deleteAll()                     select 4, delete 문장 9, 삭제 콜백 3, 성공
> deleteByIdGreaterThanEqual(1)   select 4, delete 문장 9, 삭제 콜백 3, 성공
> deleteAllInBatch()              select 0, delete 문장 1, 삭제 콜백 0, 실패: 외래키 위반
> @Query delete                   select 0, delete 문장 1, 삭제 콜백 0, 실패: 외래키 위반
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 벌크 뒤에 `findById`로 다시 읽어 응답을 만들어요 | 1차 캐시의 옛 객체가 나와요 | `clear`한 뒤에 읽거나 값만 조회해요 |
| `@Modifying`을 빼먹어요 | Spring Data가 조회로 알고 실행하려다 예외를 던져요 | 벌크 메서드에 늘 붙여요 |
| 바뀐 행 수를 버려요 | `where`를 잘못 적어 0행이거나 예상의 백 배여도 모르고 지나가요 | 기대한 범위를 벗어나면 예외를 던져 되돌려요 |
| 운영 데이터를 한 번에 전부 바꿔요 | 수십만 행을 한 트랜잭션에서 바꾸면 그만큼 많은 행을 오래 잠가요 | 번호 구간으로 나눠 여러 번 커밋해요 |

#### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 몇 건을 업무 규칙에 따라 바꾼다 | 엔티티를 읽어 바꿔요. 버전, 콜백, 연쇄가 모두 따라와요 |
| 같은 계산을 많은 행에 한다 | 벌크 `UPDATE`. 버전과 수정 시각을 문장에 적어요 |
| 벌크와 엔티티를 섞어야 한다 | flush, 벌크, clear 순서. 그 뒤에는 새로 읽어요 |
| 자식이 있는 부모를 많이 지운다 | 자식 벌크 삭제 뒤 부모 벌크 삭제 |
| 지운 기록이 필요하다 | 지우지 않고 표시해요(논리 삭제, [[#^jpa-30\|30장]]) |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: R03을 읽어 두고, `flush`와 할인 벌크와 `clear`를 차례로 한 다음, 처음에 읽은 변수의 대여소를 공원(S4)으로 바꿔 보세요. 커밋된 대여소와 요금은 무엇일까요? [[#^ex-27|연습문제 27]] · [[#^sol-27|해설 27]]

**면접 질문**: "벌크 연산을 쓸 때 주의할 점은 무엇인가요?"
- 꼬리 질문: `clearAutomatically`만 켜면 어떤 문제가 생길 수 있나요?
- 꼬리 질문: `deleteAll()`과 `deleteAllInBatch()`는 무엇이 다른가요?
- 답과 채점 기준: [[#^iv-27|면접 질문 27]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 벌크는 DB만 바꾸고, 관리 중인 객체는 옛 값을 들고 있어요.
2. 벌크 전에는 flush로 밀린 수정을 지키고, 뒤에는 clear로 옛 객체의 재사용을 막아요.
3. 버전, 수정 시각, 콜백, 연쇄 삭제는 벌크가 해 주지 않으니 문장에 직접 적어요.

**다음 장으로 넘어갈 기준**: `flush`를 빼면 잃는 것과 `clear`를 빼면 잃는 것을 각각 한 문장으로 말할 수 있으면 돼요.

#### 출처

- 벌크는 낙관적 잠금 검사를 지나치고 영속성 컨텍스트와 맞춰지지 않음: [Jakarta Persistence 3.2 명세 4.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5587)
- `update versioned`: [Hibernate 7.4 사용자 안내서 Update statements](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-update)
- `@Modifying`, 자동으로 clear하지 않는 이유, 파생 삭제와 벌크 삭제의 차이: [Spring Data JPA 4.1 Modifying Queries](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/query-methods.html#jpa.modifying-queries)
- 직접 실행: `Ch27BulkTest` 5개, `Ch27DeleteTest` 2개 테스트를 두 DB에서 실행했어요

---

---

## 8부. 운영 가능한 코드로 다듬기 ^top-8



> [!abstract] 8부에서 할 수 있게 되는 일
> 내 컴퓨터에서 잘 되는 코드와 몇 달 동안 켜 둘 수 있는 코드는 달라요. 데이터가 10만 건으로 늘고, 화면이 엔티티를 그대로 내보내고, 표를 바꾸면서 배포하고, 테스트가 모두 초록인데 장애가 나요. 8부에서는 이 네 가지를 하나씩 재 보고 고쳐요.
>
> 먼저 알아야 할 것: [[#^jpa-09|09장]]의 ID 전략, [[#^jpa-20|20장]]의 지연 로딩, [[#^jpa-24|24장]]의 트랜잭션 경계

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-28\|28장]] | 10만 행을 저장하면 왜 메모리가 늘어날까? | 많이 쓰고 많이 읽는 일을 나누어 이어 해요 |
| [[#^jpa-29\|29장]] | 엔티티를 API 응답에 그대로 넣으면 어떻게 될까? | 응답을 만드는 자리와 캐시의 층을 정해요 |
| [[#^jpa-30\|30장]] | 배포 후 매핑과 데이터가 어긋나지 않게 하려면? | 앱을 끄지 않고 표를 바꾸는 순서를 짜요 |
| [[#^jpa-31\|31장]] | 초록색 테스트가 실제 저장 성공을 증명할까? | 틀린 구현을 정말 잡아내는 시험을 써요 |

---

### 28장. 10만 행을 저장하면 왜 메모리가 늘어날까? ^jpa-28

#### 먼저 답부터

**`persist`한 객체는 커밋할 때까지 영속성 컨텍스트가 모두 붙잡고 있어요. 10만 건이면 10만 개예요.**

![[jpa-28-1_크기가_다른_세_묶음.svg]]

- **비우기**: 몇 건마다 `flush`하고 `clear`할까? 메모리가 정해져요.
- **묶어 보내기**: SQL 몇 개를 한 번에 보낼까? 속도가 정해져요.
- **나눠 커밋하기**: 실패하면 어디까지 되돌리고 어디서 다시 할까? 복구가 정해져요.

#### 어떤 일이 있었나요

> 센서 기록 10만 건을 옮기는 작업이에요. `for` 문에서 `persist`만 불렀는데 중간쯤부터 점점 느려지더니 메모리 부족으로 죽었어요. 저장한 데이터는 DB에 있을 텐데, **왜 자바의 메모리가 부족할까요?**

이 장을 마치면 세 숫자를 구분해서 정하고, 많이 읽을 때 숨어 있는 메모리 문제도 찾을 수 있어요.

먼저 알면 좋은 것: flush와 변경 감지([[#^jpa-06|06장]]), 번호를 정하는 방법([[#^jpa-09|09장]])

이삿짐으로 말하면 배치는 상자 하나에 담는 물건 수, 컨텍스트는 거실에 쌓아 두는 상자 수, 트랜잭션은 트럭 한 번에 싣는 양이에요. 다른 점은, 트럭이 도중에 사고가 나면 실었던 짐이 모두 **원래 집으로 돌아간다는** 거예요.

#### 눈으로 따라가기: 비우면 메모리가 줄어요

##### 실행 직전: 줄어드는 것은 무엇일까요?

`clear`가 `false`일 때와 `true`일 때, DB로 가는 `INSERT`의 수는 같을까요? 메모리는 얼마나 차이 날까요?

**코드: 1,000건마다 내보내고 비우기**

```java src=Ch28BatchTest#flush-clear
for (int i = 1; i <= 100_000; i++) {
    em.persist(new Reading(i));
    if (clear && i % 1_000 == 0) {
        em.flush();
        em.clear();
    }      // 내보내고, 비워요
}
```

##### 실행 직후: `INSERT`는 같고 메모리가 달라요

![[jpa-28-2_비우면_줄어드는_것.svg]]

필드가 세 개뿐인 엔티티라 수십 MB예요. 필드와 연관이 많은 실제 엔티티라면 몇 배가 돼요.

> [!warning] flush 없이 clear하면 저장이 사라져요
> `clear`는 아직 안 나간 `INSERT`도 함께 버려요. 순서는 언제나 `flush`, 그다음 `clear`예요.

**점점 느려지는 이유도** 여기 있어요. 조회 앞의 자동 flush는 관리 중인 객체를 모두 검사해요([[#^jpa-06|06장]]).

| 관리 중인 객체 | 같은 `count` 쿼리의 시간 |
|---|---|
| 100개 | 0.6ms |
| 50,000개 | **10.0ms** |

반복문 안에 조회가 하나 있으면, 뒤로 갈수록 느려지는 작업이 돼요.

> [!quote]- 실행 기록 원본: 메모리와 검사 시간
> ```text out=28-context
> 10만 건, 비우지 않음            : 커밋 직전 관리 중인 객체 100,000개, 늘어난 메모리 약 66MB
> 10만 건, 1,000건마다 flush·clear: 커밋 직전 관리 중인 객체 0개, 늘어난 메모리 약 0MB
> ```
>
> **관리 중인 객체 수에 따른 조회 시간**
>
> ```text out=28-dirty-check
> 관리 중인 객체    100개: 같은 count 쿼리의 중앙값 0.6ms
> 관리 중인 객체 50,000개: 같은 count 쿼리의 중앙값 10.0ms
> ```

#### 배치를 켜도 묶이지 않는 저장이 있어요

**JDBC 배치는** 같은 모양의 SQL을 여러 개 모아 드라이버에 한 번에 넘기는 기능이에요. `hibernate.jdbc.batch_size`의 기본값은 배치 없음이라 **직접 켜야** 해요.

![[jpa-28-3_몇_번_보냈을까.svg]]

- **`IDENTITY`**: 번호를 DB가 `INSERT`하면서 정해요. Hibernate는 `persist`하자마자 번호를 알아야 해서 한 건씩 보내요([[#^jpa-09|09장]]).
- **`SEQUENCE`**: `SELECT` 7번은 번호를 50개씩 받아 온 거예요. MySQL에는 시퀀스가 없어서, Hibernate가 번호표 표로 흉내 내느라 `UPDATE`가 7번 더 나가요.
- **`saveAll`**: `save`를 반복해 부를 뿐, **한 번에 저장하는 SQL이 아니에요.** 번호를 우리가 정한 엔티티는 새 것인지 몰라 `merge`를 하고, `merge`는 먼저 읽어 봐요([[#^jpa-05|05장]]).

`saveAll`의 `SELECT`를 없애려면 `@Version`을 두거나 `Persistable`을 구현해 새 객체임을 알려 줘요. `EntityManager.persist`를 직접 불러도 돼요.

> [!quote]- 실행 기록 원본: 세 가지 엔티티와 다섯 가지 저장
> ```java src=Ch28BatchTest#entities
> @Entity(name = "Reading") static class Reading {   // 번호를 우리가 정해요
>     @Id Long id;
>     int amount;
>     @Column(length = 200) String memo;
>     Reading() {}
>     Reading(long id) {
>         this.id = id;
>         this.amount = (int) (id % 1000);
>         this.memo = "센서 기록 ".repeat(20);
>     }
> }
> 
> // DB가 INSERT할 때 번호를 정해요
> @Entity(name = "IdentityReading") static class IdentityReading {
>     @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
>     int amount;
> }
> 
> // 번호를 50개씩 미리 받아요
> @Entity(name = "SequenceReading") static class SequenceReading {
>     @Id @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "reading_seq")
>     @SequenceGenerator(name = "reading_seq", allocationSize = 50) Long id;
>     int amount;
> }
> ```
>
> **결과**
>
> ```text out=28-statements
> 300건 저장                              SELECT   INSERT 한 번에 보낸 행
> persist, 배치 없음                            0      300 [1건]
> persist, 배치 100                           0        3 [100건]
> persist IDENTITY, 배치 100                  0      300 [1건]
> persist SEQUENCE, 배치 100                  7        3 [100건] + 번호표 UPDATE 7
> saveAll (번호를 직접 정함), 배치 100             300        3 [100건]
> ```

#### 묶어 보냈는데 안 빨라졌다면 드라이버를 보세요

![[jpa-28-4_드라이버가_다시_풀어요.svg]]

MySQL 드라이버의 기본 설정은 받은 묶음을 다시 한 건씩 풀어서 보내요. 접속 주소에 `rewriteBatchedStatements=true`를 붙여야 `values (…), (…), …`로 합쳐 보내요. PostgreSQL 드라이버는 기본으로도 여러 건을 모아 보내요.

1만 건을 넣은 시간이에요. 세 번 실행한 중앙값(ms)이에요.

| 저장 방법 | MySQL | PostgreSQL |
|---|---|---|
| `persist`, 배치 없음 | 1,678 | 1,082 |
| `persist`, 배치 100 | **1,428** | **148** |
| `persist`, 배치 100, 합치기 켬 | **252** | 125 |
| `IDENTITY`, 배치 100, 합치기 켬 | 1,747 | 1,099 |
| `StatelessSession`, 배치 100, 합치기 켬 | 157 | 83 |
| `JdbcTemplate.batchUpdate`, 합치기 켬 | 196 | 97 |

같은 컴퓨터 안의 DB 컨테이너로 쟀어요. 실제로는 앱과 DB 사이에 네트워크가 있어서 왕복을 줄인 효과가 더 커요. 절대 시간이 아니라 **방법 사이의 차이**를 보세요.

**정확히 말하면** "배치를 켰다"에는 층이 셋 있고, 셋이 모두 맞아야 해요.

| 층 | 설정 | 꺼져 있으면 |
|---|---|---|
| Hibernate | `hibernate.jdbc.batch_size` | 한 건마다 실행해요 |
| MySQL 드라이버 | `rewriteBatchedStatements` | 한 건씩 왕복해요 |
| PostgreSQL 드라이버 | `reWriteBatchedInserts` | 모아 보내지만 문장을 합치지는 않아요 |
| 번호를 정하는 방법 | `SEQUENCE` 또는 직접 정한 번호 | `IDENTITY`면 묶지 못해요 |

`StatelessSession`은 매핑은 쓰지만 1차 캐시, 변경 감지, 연쇄 저장이 없어요. `JdbcTemplate`은 SQL을 직접 써요. 이 실험에서는 **배치만 제대로 켜도 엔티티가 둘과 비슷하게** 빨랐어요. 더 빠른 길은 검증, 콜백, 연쇄를 포기하는 값을 치러요.

> [!quote]- 실행 기록 원본: 여섯 가지 방법의 시간
> **영속성 컨텍스트 없이 넣기**
>
> ```java src=Ch28BatchTest#stateless
> // 영속성 컨텍스트가 없어요
> v.emf.unwrap(SessionFactory.class).inStatelessTransaction(session -> {
>     session.setJdbcBatchSize(100);
>     session.insertMultiple(IntStream.rangeClosed(1, n)
>             .mapToObj(Reading::new).toList());
> });
> ```
>
> **결과: MySQL**
>
> ```text out=28-speed
> persist, 배치 없음                   중앙값  1,678ms (가장 빠름 1,643, 가장 느림 1,790)
> persist, 배치 100                  중앙값  1,428ms (가장 빠름 1,354, 가장 느림 1,521)
> persist, 배치 100, 묶음 옵션 켬         중앙값    252ms (가장 빠름 240, 가장 느림 255)
> IDENTITY, 배치 100, 묶음 옵션 켬        중앙값  1,747ms (가장 빠름 1,670, 가장 느림 1,993)
> StatelessSession, 배치 100, 묶음 옵션 켬 중앙값    157ms (가장 빠름 149, 가장 느림 185)
> JdbcTemplate.batchUpdate, 묶음 옵션 켬 중앙값    196ms (가장 빠름 180, 가장 느림 204)
> ```
>
> **결과: PostgreSQL**
>
> ```text out=postgres/28-speed
> persist, 배치 없음                   중앙값  1,082ms (가장 빠름 949, 가장 느림 1,098)
> persist, 배치 100                  중앙값    148ms (가장 빠름 138, 가장 느림 153)
> persist, 배치 100, 묶음 옵션 켬         중앙값    125ms (가장 빠름 119, 가장 느림 137)
> IDENTITY, 배치 100, 묶음 옵션 켬        중앙값  1,099ms (가장 빠름 1,044, 가장 느림 1,380)
> StatelessSession, 배치 100, 묶음 옵션 켬 중앙값     83ms (가장 빠름 83, 가장 느림 140)
> JdbcTemplate.batchUpdate, 묶음 옵션 켬 중앙값     97ms (가장 빠름 97, 가장 느림 104)
> ```

#### 진행 위치를 함께 커밋하면 실패한 곳부터 이어요

10만 건을 트랜잭션 하나로 옮기다가 99,000번째에서 실패하면 전부 되돌아가요. 그래서 나눠 커밋하고, **어디까지 했는지를 같은 트랜잭션에** 적어요.

**코드: 100건을 옮기고 진행 위치 적기**

```java src=Ch28BatchTest#copy-next
private static int copyNext(EntityManager em) {
    CopyProgress progress = em.find(CopyProgress.class, "copy");
    List<OldReading> rows = em.createQuery("select o from OldReading o "
            + "where o.id > :last order by o.id", OldReading.class)
            .setParameter("last", progress.lastId).setMaxResults(100).getResultList();
    rows.forEach(o -> em.persist(new NewReading(o)));
    if (!rows.isEmpty()) progress.lastId = rows.getLast().id;
    return rows.size();
}
```

1,000건 중 650번이 새 표에는 너무 긴 글이에요. 한 번 실행하고, 그 글을 줄인 다음 다시 실행했어요.

![[jpa-28-5_실패한_묶음만_되돌아가요.svg]]

601~700번 묶음은 650번 하나 때문에 **통째로** 되돌아갔어요. 데이터와 진행 위치를 함께 커밋해서 둘이 어긋날 수 없어요. 다시 실행한 뒤에는 겹치거나 빠진 것 없이 1,000건이에요.

묶음마다 `EntityManager`가 새로 열려서 `clear`를 따로 부를 필요도 없었어요. 대신 작업이 끝나기 전에 새 표를 읽는 사람에게는 **일부만 보여요.** 그 점을 미리 약속해 두세요.

> [!quote]- 실행 기록 원본: 옛 표, 새 표, 진행 위치와 두 번의 실행
> ```java src=Ch28BatchTest#progress
> @Entity(name = "OldReading") static class OldReading {
>     @Id Long id;
>     @Column(length = 400) String memo;
>     OldReading() {} OldReading(long id, String memo) {
>         this.id = id;
>         this.memo = memo;
>     }
> }
> @Entity(name = "NewReading") static class NewReading {
>     @Id Long id;
>     @Column(length = 200) String memo;
>     NewReading() {} NewReading(OldReading o) { id = o.id; memo = o.memo; }
> }
> @Entity(name = "CopyProgress") static class CopyProgress {
>     @Id String job;
>     long lastId;
>     CopyProgress() {} CopyProgress(String job) { this.job = job; }
> }
> 
> /** 100건씩 옮기고, 어디까지 했는지를 같은 트랜잭션에 적어요. 옮길 것이 없으면 0이에요. */
> private static int copyNext(EntityManager em) {
>     CopyProgress progress = em.find(CopyProgress.class, "copy");
>     List<OldReading> rows = em.createQuery("select o from OldReading o "
>             + "where o.id > :last order by o.id", OldReading.class)
>             .setParameter("last", progress.lastId).setMaxResults(100).getResultList();
>     rows.forEach(o -> em.persist(new NewReading(o)));
>     if (!rows.isEmpty()) progress.lastId = rows.getLast().id;
>     return rows.size();
> }
> ```
>
> **한 번 부를 때마다 새 트랜잭션, 새 컨텍스트**
>
> ```java src=Ch28BatchTest#loop
> // 한 번 부를 때마다 새 트랜잭션, 새 컨텍스트예요
> while (v.<Integer>call(Ch28BatchTest::copyNext) > 0) chunk++;
> ```
>
> **결과**
>
> ```text out=28-chunks
> 1번째 실행: 6묶음 성공 뒤 실패 (MysqlDataTruncation)
>   새 표 600건, 진행 위치 600
> 2번째 실행: 4묶음 성공
>   새 표 1000건, 진행 위치 1000
> ```

#### 스트림도 전부 받아 놓고 시작할 수 있어요

10만 건을 읽을 때 `getResultStream`으로 한 건씩 받으면 메모리를 아낄 것 같아요.

![[jpa-28-6_첫_행을_받은_순간.svg]]

힌트 없는 스트림은 **드라이버가 결과를 전부 받아 놓고** 한 건씩 건네준 거예요. 자바의 `Stream` 모양만으로는 전체를 받는 것을 막지 못해요. `fetchSize`는 한 번에 몇 행씩 가져올지 정하는 값이고, DB마다 쓰는 법이 달라요.

| | MySQL | PostgreSQL |
|---|---|---|
| 기본 | 전부 받아 메모리에 둬요 | 전부 받아 메모리에 둬요 |
| 흘려 받기 | `Integer.MIN_VALUE` (이 실험의 값) | 양수(예: 1,000), 그리고 **트랜잭션 안** |
| 흘려 받는 동안 다른 SQL | **같은 연결로 못 보내요** | 보낼 수 있어요 |

**코드: 흘려 받고, 비우고, 닫기**

```java src=Ch28BatchTest#stream
long sum = 0;
int seen = 0;
try (Stream<Reading> rows = em.createQuery("select r from Reading r",
        Reading.class)
        // 다 쓰면 꼭 닫아요
        .setHint("org.hibernate.fetchSize", fetch).getResultStream()) {
    for (Reading r : (Iterable<Reading>) rows::iterator) {
        sum += r.amount;
        // 읽은 객체도 쌓이니 비워요
        if (++seen % 1_000 == 0) em.clear();
    }
}
```

- **`try-with-resources`로 닫아요.** 안 닫으면 커서와 연결이 묶여요.
- **트랜잭션 안에서 끝내요.**
- **주기적으로 `clear`해요.** 읽은 엔티티도 쌓여요.

MySQL에서는 지연 로딩도 같은 연결을 써요. 스트림을 도는 중에 `reading.getStation().getName()` 같은 줄이 있으면 예외를 만나요.

> [!quote]- 실행 기록 원본: 읽기의 메모리와, 흘려 받는 중의 다른 조회
> ```text out=28-reading
> getResultList            다 받았을 때 약 62MB, 관리 중 100,000개
> getResultStream             첫 행을 받았을 때 약 43MB
> getResultStream + fetchSize 첫 행을 받았을 때 약 0MB
> 끝까지 읽기 100,000건, 합계 49,950,000, 마지막에 관리 중 0개
> 키셋으로 읽기 100,000건, 쿼리 101번
> ```
>
> **MySQL에서 흘려 받는 중에 다른 조회를 하면**
>
> ```text out=28-streaming-connection
> SQLException: Streaming result set is still active. No statements may be issued when any streaming result sets are open and in use on a given connection. Ensure that you have called .close() on any active streaming result sets before attempting more queries.
> ```
>
> PostgreSQL에서는 같은 코드가 통과했어요.

#### 오래 걸리는 읽기는 끊어 읽는 쪽이 안전해요

키셋([[#^jpa-23|23장]])으로 1,000건씩 끊어 읽으면 쿼리는 101번이에요. 대신 트랜잭션이 짧고, 실패한 곳부터 이어 읽고, DB마다 다른 스트림 규칙도 필요 없어요.

| | 전부 목록으로 | 스트림 + `fetchSize` | 키셋으로 끊어 읽기 |
|---|---|---|---|
| 메모리 | 전체 | 조금 | 한 묶음 |
| 연결과 트랜잭션 | 짧아요 | **끝까지 하나를 쥐어요** | 묶음마다 새로 |
| 읽는 동안의 일관성 | 한 순간의 모습 | 한 순간의 모습 | **묶음마다 시점이 달라요** |
| 다시 시작 | 처음부터 | 처음부터 | 마지막 번호부터 |

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `batch_size`만 켜고 빨라졌다고 믿어요 | `IDENTITY`면 소용없고, MySQL이면 드라이버 옵션이 필요해요 | 바꾸기 전과 후를 재요 |
| Hibernate 로그의 `insert` 줄 수로 왕복을 세요 | 그 로그는 준비한 문장이에요. 드라이버의 왕복은 보이지 않아요 | 시간과 드라이버 기록을 봐요 |
| `clear`한 뒤에 앞에서 읽은 `Station`을 새 엔티티에 연결해요 | 준영속 객체예요 | 번호로 참조만 만들어(`getReference`) 연결해요 |
| 실패하면 처음부터 다시 돌려요 | 이미 들어간 행과 겹쳐요 | 진행 위치를 두거나, 다시 해도 결과가 같게 만들어요 |

#### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 수백 건 저장 | `saveAll`이나 `persist` 반복으로 충분해요 |
| 수만 건 이상, 업무 규칙이 필요 | `persist` + 배치 + 드라이버 옵션 + 묶음 커밋 |
| 수만 건 이상, 단순 복사 | `StatelessSession` 또는 JDBC |
| DB 안에서 표끼리 옮기기 | `INSERT … SELECT` 한 문장. 자바로 가져오지 않는 것이 가장 빨라요 |
| 많이 읽어 파일로 | 키셋으로 끊어 읽기, 또는 스트림 + `fetchSize` |
| 수백만 건을 정기적으로 | 재시작과 이력을 관리해 주는 Spring Batch 같은 도구 |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 100건을 복사하고 커밋한 다음, 진행 위치는 **다른 트랜잭션**에서 적게 바꿨어요. 그 사이에 서버가 꺼졌다면 다시 시작했을 때 무슨 일이 생길까요? [[#^ex-28|연습문제 28]] · [[#^sol-28|해설 28]]

**면접 질문**: "JPA로 10만 건을 저장해야 한다면 어떻게 하시겠어요?"
- 꼬리 질문: 배치 크기, `clear` 주기, 트랜잭션 크기는 각각 무엇을 정하나요?
- 꼬리 질문: `saveAll`을 쓰면 SQL이 한 번 나가나요?
- 답과 채점 기준: [[#^iv-28|면접 질문 28]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 메모리는 영속성 컨텍스트의 크기가, 속도는 묶어 보내기가, 복구는 트랜잭션의 크기가 정해요.
2. 묶어 보내기는 Hibernate 설정, 드라이버 옵션, 번호를 정하는 방법이 모두 맞아야 일어나요.
3. 진행 위치를 데이터와 같은 트랜잭션에 적으면 실패한 곳부터 정확히 이어 할 수 있어요.

**다음 장으로 넘어갈 기준**: "배치 100, clear 1,000, 커밋 10,000"이라는 설정을 보고 각각이 무엇을 정하는지 말할 수 있으면 돼요.

#### 출처

- 배치 설정과 `flush`·`clear`: [Hibernate 7.4 사용자 안내서 JDBC batching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#batch-jdbcbatch), [Batch inserts](https://docs.hibernate.org/orm/7.4/userguide/html_single/#batch-session-batch-insert), [StatelessSession](https://docs.hibernate.org/orm/7.4/userguide/html_single/#_statelesssession)
- MySQL 드라이버의 문장 합치기와 흘려 받기: [Performance Extensions](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-performance-extensions.html), [JDBC API Implementation Notes](https://dev.mysql.com/doc/connector-j/en/connector-j-reference-implementation-notes.html)
- PostgreSQL 드라이버의 커서와 합치기: [Getting results based on a cursor](https://jdbc.postgresql.org/documentation/query/#getting-results-based-on-a-cursor), [연결 옵션](https://jdbc.postgresql.org/documentation/use/)
- 직접 실행: `Ch28BatchTest` 8개 테스트를 두 DB에서 실행했어요. 시간과 메모리는 이 실습 환경의 값이에요

---

### 29장. 엔티티를 API 응답에 그대로 넣으면 어떻게 될까? ^jpa-29

#### 먼저 답부터

**JSON을 만드는 일은 엔티티의 게터를 전부 부르는 일이에요. 그래서 응답은 트랜잭션 안에서 만든 DTO로 내보내요.**

![[jpa-29-1_게터를_전부_불러요.svg]]

- 엔티티는 서비스 안에서만 쓰고, 밖으로는 **DTO만** 내보내요.
- OSIV를 켜면 서비스 뒤의 `SELECT`가 **조용히 숨어요.**
- "캐시"는 네 층이에요. 층마다 기억하는 것과 낡는 조건이 달라요.

#### 어떤 일이 있었나요

> 컨트롤러에서 `Rental`을 그대로 돌려줬어요. JSON이 잘 나와서 배포했는데, 어떤 대여는 500 오류가 나고, 어떤 대여는 응답이 끝나지 않고, 화면에 없던 **`riderId`까지 밖으로** 나가고 있었어요.

이 장을 마치면 SQL이 서비스 안에서 나가는지 밖에서 나가는지 재고, OSIV를 켤지 끌지 근거를 가지고 정하고, 네 가지 캐시의 경계를 구분할 수 있어요.

먼저 알면 좋은 것: 지연 로딩과 프록시([[#^jpa-20|20장]]), 트랜잭션의 경계([[#^jpa-24|24장]])

#### 눈으로 따라가기: 서비스가 끝난 뒤의 `SELECT`

**OSIV(Open Session In View)는** 영속성 컨텍스트를 요청이 시작될 때 열어서 응답이 끝날 때까지 닫지 않는 방식이에요. Spring Boot는 **기본으로 켜요.** 끄려면 `spring.jpa.open-in-view=false`를 적어요. 돌멩이 서비스 실습은 껐어요.

![[jpa-29-2_컨텍스트가_열린_구간.svg]]

##### 실행 직전: 어디서 `SELECT`가 나갈까요?

대여 두 건을 DTO로 바꿔 보여 줘요. 바꾸는 곳이 **컨트롤러**일 때와 **서비스**일 때, OSIV를 켰을 때와 껐을 때를 견줘요. 성공할지, 서비스가 끝난 뒤에 `SELECT`가 몇 번 나갈지 적어 보세요.

**코드: 엔티티를 DTO로 바꾸는 곳**

```java src=OsivScenarios#card
/** 화면에 필요한 것만 담은 응답이에요. 엔티티를 밖으로 내보내지 않아요. */
record RentalCard(String rentalId, String stationName, Instant startedUtc,
        Integer feeKrw, long paidKrw) {
    static RentalCard of(Rental r) {
        long paid = r.getAttempts().stream()
                .filter(a -> a.getPayState() == PayState.CAPTURED)
                .mapToLong(PaymentAttempt::getAmountKrw).sum();
        return new RentalCard(r.getId().getRentalId(), r.getStation().getNameKo(),
                r.getStartedUtc(), r.getFeeKrw(), paid);
    }
}
```

##### 실행 직후: 끄면 예외, 켜면 숨은 `SELECT` 네 번

![[jpa-29-3_서비스_밖의_SELECT.svg]]

OSIV를 끈 앱에서는 실수가 **바로 드러났어요.** 켠 앱에서는 성공했지만, 서비스 메서드만 재면 뒤의 네 번이 보이지 않아요.

**정확히 말하면** 늘어나는 것은 `SELECT`만이 아니에요. 켠 앱은 응답을 다 쓸 때까지 **DB 연결도** 쥐고 있어요. 느린 사용자에게 큰 응답을 보내는 동안에도요.

> [!quote]- 실행 기록 원본: 네 번의 요청
> **서비스**
>
> ```java src=OsivScenarios#services
> @Transactional(readOnly = true)
> public List<Rental> recentEntities() {   // 엔티티를 그대로 돌려줘요
>     return rentals.findTop2ByIdTenantIdOrderByStartedUtcDescIdRentalIdDesc("A");
> }
> 
> @Transactional(readOnly = true)
> public List<RentalCard> recentCards() {   // 트랜잭션 안에서 응답을 다 만들어요
>     return recentEntities().stream().map(RentalCard::of).toList();
> }
> 
> @Transactional(readOnly = true)
> // 결제가 한 건 있는 대여예요
> public Rental withPayments() {
>     return em.find(Rental.class, new RentalId("A", "R03"));
> }
> ```
>
> **컨트롤러**
>
> ```java src=OsivScenarios#controller
> @RestController static class RentalScreen {
>     private final Screens service;
>     RentalScreen(Screens service) { this.service = service; }
> 
>     @GetMapping("/lab/entity")
>     // 엔티티를 바로 JSON으로
>     List<Rental> entity() {
>         return measured(service::recentEntities);
>     }
> 
>     @GetMapping("/lab/entity-with-payments")
>     Rental entityWithPayments() { return measured(service::withPayments); }
> 
>     @GetMapping("/lab/convert-late")
>     List<RentalCard> convertLate() {
>         return measured(service::recentEntities).stream().map(RentalCard::of)
>                 .toList();
>     }   // 컨트롤러에서 변환
> 
>     @GetMapping("/lab/convert-inside")
>     // 서비스에서 변환
>     List<RentalCard> convertInside() {
>         return measured(service::recentCards);
>     }
> }
> ```
>
> **OSIV 끔, 컨트롤러에서 변환**
>
> ```text out=29-closed-convert-late
> LazyInitializationException: Cannot lazily initialize collection of role 'pebble.rental.Rental.attempts' with key 'A/R07' (no session)
> 
> [connection 획득]
> select … from rental → 2행
> [commit]
> [connection 반납]
> ---- 서비스 끝 ----
> ```
>
> **OSIV 켬, 컨트롤러에서 변환**
>
> ```text out=29-osiv-convert-late
> 200 [{"rentalId":"R07","stationName":"가람역","startedUtc":"2026-05-18T15:00:00Z","feeKrw":700,"paidKrw":0},{"rentalId":"R05","stationName":"도서관","startedUtc":"2026-05-18T14:59:59Z","feeKrw":0,"paidKrw":0}]
> 
> [connection 획득]
> select … from rental → 2행
> [commit]
> ---- 서비스 끝 ----
> select … from payment_attempt → 0행
> select … from station → 1행
> select … from payment_attempt → 0행
> select … from station → 1행
> [connection 반납]
> ```
>
> **OSIV 켬, 서비스에서 변환**
>
> ```text out=29-osiv-convert-inside
> 200 [{"rentalId":"R07","stationName":"가람역","startedUtc":"2026-05-18T15:00:00Z","feeKrw":700,"paidKrw":0},{"rentalId":"R05","stationName":"도서관","startedUtc":"2026-05-18T14:59:59Z","feeKrw":0,"paidKrw":0}]
> 
> [connection 획득]
> select … from rental → 2행
> select … from payment_attempt → 0행
> select … from station → 1행
> select … from payment_attempt → 0행
> select … from station → 1행
> [commit]
> ---- 서비스 끝 ----
> [connection 반납]
> ```
>
> **OSIV 끔, 서비스에서 변환**
>
> ```text out=29-closed-convert-inside
> 200 [{"rentalId":"R07","stationName":"가람역","startedUtc":"2026-05-18T15:00:00Z","feeKrw":700,"paidKrw":0},{"rentalId":"R05","stationName":"도서관","startedUtc":"2026-05-18T14:59:59Z","feeKrw":0,"paidKrw":0}]
> 
> [connection 획득]
> select … from rental → 2행
> select … from payment_attempt → 0행
> select … from station → 1행
> select … from payment_attempt → 0행
> select … from station → 1행
> [commit]
> [connection 반납]
> ---- 서비스 끝 ----
> ```

#### 서비스가 빨라졌다고 요청이 빨라진 것은 아니에요

OSIV를 켠 앱에서 두 구간을 따로 쟀어요. 200번의 중앙값이에요.

| DTO를 만든 곳 | 서비스 구간 | 요청 전체 |
|---|---|---|
| 컨트롤러 | `SELECT` 1번, **2.6ms** | `SELECT` 5번, 6.8ms |
| 서비스 | `SELECT` 5번, 4.8ms | `SELECT` 5번, **5.7ms** |

컨트롤러에서 변환하면 서비스 구간만 짧아져요. `SELECT` 네 번을 밖으로 미뤘을 뿐이에요. **두 구간을 함께 재세요.**

둘 다 `SELECT`는 다섯 번이에요. 변환하는 자리를 옮긴다고 N+1이 없어지지는 않아요. 그것은 조회를 바꿔야 줄어요([[#^jpa-22|22장]], 아래 과제).

> [!quote]- 실행 기록 원본: 두 구간의 시간
> ```text out=29-measure
> convert-late    서비스 SELECT 1번 2.6ms / 전체 HTTP SELECT 5번 6.8ms (200번의 중앙값)
> convert-inside  서비스 SELECT 5번 4.8ms / 전체 HTTP SELECT 5번 5.7ms (200번의 중앙값)
> ```

#### 엔티티를 그대로 내보내면 200인데 깨진 JSON이 가요

결제가 한 건 있는 대여를 OSIV를 켠 앱에서 바로 돌려줬어요.

![[jpa-29-4_서로를_가리켜요.svg]]

Jackson이 500단계에서 멈췄지만, 응답을 보내기 시작한 뒤라 이미 보낸 상태 코드를 되돌릴 수 없었어요. 받는 쪽은 **"성공인데 깨진 JSON"을** 받아요.

결제가 없는 대여는 JSON이 나왔어요. 그래도 문제가 셋이에요.

- **`riderId`가 나갔어요.** 아무도 내보내겠다고 정하지 않았는데요.
- **`hibernateLazyInitializer`라는** 정체 모를 필드가 있어요. 프록시([[#^jpa-20|20장]])의 내부예요.
- **엔티티의 필드 이름이 곧 API의 약속이** 됐어요. 필드 이름을 바꾸면 앱이 깨져요.

`@JsonIgnore`로 한쪽을 끊으면 멈추기는 해요. 하지만 화면마다 다른 모양이 필요할 때 엔티티 하나에 모든 화면의 사정이 쌓여요. 응답의 모양은 **응답 클래스가** 정하게 하세요.

> [!quote]- 실행 기록 원본: 엔티티를 그대로 돌려준 응답
> ```text out=29-osiv-entity
> 대여 두 건을 그대로
> 200 [{"attempts":[],"feeKrw":700,"id":{"tenantId":"A","rentalId":"R07"},"rideState":"CLOSED","riderId":"U1","startedUtc":"2026-05-18T15:00:00Z","station":{"id":{"tenantId":"A","stationId":"S1"},"nameKo":"가람역","hibernateLazyInitializer":{}},"stationId":"S1"},{"attempts":[],"feeKrw":0,"id":{"tenantId":"A","rentalId":"R05"},"rideState":"CLOSED","riderId":"U3","startedUtc":"2026-05-18T14:59:59Z","station"… (505글자)
> SELECT 5번
> 
> 결제가 있는 대여를 그대로
> 200 StreamConstraintsException: Document nesting depth (501) exceeds the maximum allowed (500, from `StreamWriteConstraints.getMaxNestingDepth()`) (through reference chain: pebble.rental.Rental["attempts"]->java.util.Collections$UnmodifiableList[0]->mo…
> ```
>
> **OSIV를 끈 앱에서는**
>
> ```text out=29-closed-entity
> 대여 두 건을 그대로
> 500 LazyInitializationException: Cannot lazily initialize collection of role 'pebble.rental.Rental.attempts' with key 'A/R07' (no session)
> SELECT 1번
> 
> 결제가 있는 대여를 그대로
> 500 LazyInitializationException: Cannot lazily initialize collection of role 'pebble.rental.Rental.attempts' with key 'A/R03' (no session)
> ```

#### 요청이 많은 API라면 OSIV를 꺼요

| | 켬(Boot 기본) | 끔 |
|---|---|---|
| 서비스 밖 지연 로딩 | 조용히 `SELECT`가 나가요 | 예외로 바로 드러나요 |
| DB 연결을 쥐는 시간 | **응답이 끝날 때까지** | 트랜잭션 동안만 |
| 필요한 준비 | 없어요 | 서비스에서 필요한 것을 다 읽어요 |
| 어울리는 곳 | 화면을 서버에서 그리는 작은 관리 도구 | 요청이 많은 API |

돌멩이 서비스는 API 서버라 껐어요. 이미 켜서 운영하던 앱이라면 바로 끄지 마세요. 먼저 서비스 밖에서 나가는 SQL을 찾아 안으로 옮긴 다음 꺼요.

#### "캐시를 켜면 되지 않나요?" 어느 캐시인지부터 정해요

![[jpa-29-5_캐시가_사는_곳.svg]]

| 층 | 기간과 켜는 법 | 막아 주는 조회 |
|---|---|---|
| 1차 캐시 | 영속성 컨텍스트 하나. 늘 켜져 있어요 | 같은 컨텍스트의 `find` |
| 2차 캐시 | 앱 전체. 설정과 `@Cacheable`이 필요해요 | 다른 트랜잭션의 `find` |
| 쿼리 캐시 | 앱 전체. 쿼리마다 켜요 | **똑같은** 조건의 조회 |
| 애플리케이션 캐시 | 우리가 정해요(`@Cacheable`, Redis) | 서비스 호출 자체 |

2차 캐시의 `@Cacheable`은 표준(`jakarta.persistence`)이고, 애플리케이션 캐시의 `@Cacheable`은 Spring의 것이에요. **이름만 같고 다른 애너테이션이에요.** 애플리케이션 캐시는 Redis처럼 앱 밖에 둘 수도 있어요.

#### 쿼리 캐시는 바뀐 표 앞에서 약해요

"도심"이라는 이름의 지역을 찾는 쿼리를 캐시했어요. 그 뒤 **"강변"의** 이름을 바꿨더니 "도심"을 찾는 쿼리도 다시 나갔어요. 쿼리 캐시는 그 표에 무엇이든 바뀌면 모두 버려요. 자주 바뀌는 표에는 거의 도움이 안 돼요.

더 위험한 것은 **버리지 않을 때**예요.

![[jpa-29-6_캐시가_모르는_변경.svg]]

앱이 두 대일 때 다른 앱의 변경도 마찬가지예요. 그래서 여러 대가 함께 쓰는 캐시가 필요해요.

**순서는 이래요.** 먼저 쿼리를 고쳐요. 그래도 느리면 지역 목록처럼 거의 안 바뀌고 자주 읽는 것만 캐시해요.

- 애플리케이션 캐시에는 **엔티티가 아니라 DTO를** 넣어요. 엔티티를 넣으면 다음 요청에서 준영속 객체가 나와 지연 로딩이 깨져요.
- 잔액이나 자전거 상태처럼 **틀리면 안 되는 값은** 캐시로 판단하지 않아요.

> [!quote]- 실행 기록 원본: 세 가지 캐시가 막은 `SELECT`
> **쿼리 캐시 켜기**
>
> ```java src=Ch29QueryCacheTest#query-cache
> em.createQuery("select z from Zone z where z.name = '도심'", Zone.class)
>         // 이 쿼리의 결과를 기억해 줘
>         .setHint("org.hibernate.cacheable", true).getResultList();
> ```
>
> **결과**
>
> ```text out=29-caches
> 같은 트랜잭션에서 find 두 번: SELECT 1번
> 새 트랜잭션에서 find: SELECT 0번
> 조건 조회 (쿼리 캐시를 켬): SELECT 1번
> 새 트랜잭션에서 같은 조건 조회: SELECT 0번
> 강변의 이름을 엔티티로 바꿈: SELECT 1번
> 다시 같은 조건 조회: SELECT 1번
> JDBC로 바꾼 뒤 같은 조건 조회: SELECT 0번
>   DB에는 도심이 2곳, 받은 결과는 1곳
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| `LazyInitializationException`을 없애려고 OSIV를 다시 켜요 | 예외가 조용한 추가 `SELECT`로 바뀔 뿐이에요 | 서비스 안에서 DTO를 만들어요 |
| 요청 본문을 엔티티로 받아요 | 보내지 않은 필드는 `null`이 되고, 권한이나 버전까지 바꿀 수 있어요 | 받는 것도 DTO로 받아요 |
| OSIV를 켠 채 컨트롤러에서 엔티티를 바꿔요 | 트랜잭션이 없어 저장되지 않아요. 그런데 뒤이어 다른 서비스를 부르면 그 변경이 **함께 저장될 수** 있어요 | 변경은 서비스의 트랜잭션 안에서만 해요 |

#### 더 나은 선택

| 상황 | 선택 |
|---|---|
| 목록 응답 | 쿼리에서 바로 DTO([[#^jpa-18\|18장]]) |
| 엔티티의 업무 규칙으로 계산한 응답 | 서비스 안에서 DTO로 변환 |
| 수정 뒤 돌려줄 값 | 트랜잭션 안에서 필요한 값만 담은 DTO |
| 거의 안 바뀌는 코드표 | 애플리케이션 캐시에 DTO |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 최근 대여 카드 목록을 `SELECT` 한 번으로 만들어 보세요. 결제가 없는 대여의 결제 성공액은 0이어야 해요. [[#^ex-29|연습문제 29]] · [[#^sol-29|해설 29]]

**면접 질문**: "OSIV가 무엇이고, 켜는 것과 끄는 것 중 무엇을 고르시겠어요?"
- 꼬리 질문: 엔티티를 그대로 응답하면 어떤 문제가 생기나요?
- 꼬리 질문: 2차 캐시와 쿼리 캐시는 무엇이 다른가요?
- 답과 채점 기준: [[#^iv-29|면접 질문 29]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. JSON 변환은 게터를 모두 부르는 일이라, 응답은 트랜잭션 안에서 만든 DTO로 내보내요.
2. OSIV는 지연 로딩을 살려 주는 대신 연결을 오래 쥐고, 서비스 밖의 SQL을 숨겨요.
3. 캐시마다 기억하는 것과 낡는 조건이 달라서, 이름이 아니라 층으로 말해야 해요.

**다음 장으로 넘어갈 기준**: 우리 API 하나를 골라 서비스가 끝난 뒤의 `SELECT` 수를 셀 수 있으면 돼요.

#### 출처

- OSIV가 기본으로 켜지고 끄는 방법: [Spring Boot 4.1 Open EntityManager in View](https://docs.spring.io/spring-boot/4.1/reference/data/sql.html#data.sql.jpa-and-spring-data.open-entity-manager-in-view)
- 2차 캐시와 쿼리 캐시(대부분의 쿼리는 캐시로 얻는 것이 없다는 안내 포함): [Hibernate 7.4 사용자 안내서 Caching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#caching), [Query cache](https://docs.hibernate.org/orm/7.4/userguide/html_single/#caching-query)
- 표준의 캐시 설정: [Jakarta Persistence 3.2 명세 3.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a3061)
- 직접 실행: OSIV를 끈 앱과 켠 앱에서 `OsivScenarios`의 테스트 3개씩, `Ch29QueryCacheTest` 1개를 두 DB에서 실행했어요. 시간은 이 실습 환경의 값이에요

---

### 30장. 배포 후 매핑과 데이터가 어긋나지 않게 하려면? ^jpa-30

#### 먼저 답부터

**표를 먼저 넉넉하게 바꾸고, 새 앱을 올리고, 옛 앱을 모두 내린 다음에 표를 조여요.**

![[jpa-30-1_두_앱이_함께_쓰는_표.svg]]

- 배포하는 몇 분 동안에는 **옛 앱과 새 앱이 같은 표를** 써요.
- 표를 바꾸는 일은 한 번이 아니라 **늘리기, 채우기, 조이기** 세 번이에요.
- 표를 바꾼 기록은 파일로 남기고, 이미 실행한 파일은 고치지 않아요.

#### 어떤 일이 있었나요

> 공지에 분류를 붙이려고 `category` 열을 추가했어요. 테스트는 모두 통과했고 배포도 끝났어요. 그런데 배포가 진행되던 3분 동안 **공지 저장이 전부 실패했어요.** 새 앱에는 아무 오류가 없었는데요.

서버가 여러 대면 한 대씩 바꿔요. 그동안에는 옛 코드와 새 코드가 함께 돌아요. 엔티티만 보면 이 시간이 보이지 않아요.

이 장을 마치면 앱을 끄지 않고 표를 바꾸는 순서를 짤 수 있어요. 이력 칸, 지운 척하기, 지역 구분, 오래된 데이터처럼 **운영하면서 생기는 매핑**을 어디까지 믿어도 되는지, 코틀린으로 옮길 때 무엇이 달라지는지도 알게 돼요.

먼저 알면 좋은 것: 매핑 검증([[#^jpa-08|08장]]), 벌크 수정([[#^jpa-27|27장]])

#### 눈으로 따라가기: 늘리고, 채우고, 마지막에 조여요

같은 표를 두 앱이 어떻게 보는지 엔티티 두 개로 흉내 냈어요.

**코드: 옛 앱의 엔티티와 새 앱의 엔티티**

```java src=Ch30MigrationTest#versions
// 지금 돌고 있는 앱: category를 몰라요
@Entity(name = "OldNotice") @Table(name = "notice") static class OldNotice {
    @Id Long id;
    @Column(length = 40, nullable = false) String title;
    OldNotice() {}
    OldNotice(Long id, String title) { this.id = id; this.title = title; }
}
// 새로 배포할 앱
@Entity(name = "NewNotice") @Table(name = "notice") static class NewNotice {
    @Id Long id;
    @Column(length = 40, nullable = false) String title;
    @Column(length = 20) String category;
    NewNotice() {}
    NewNotice(Long id, String title, String category) {
        this.id = id;
        this.title = title;
        this.category = category;
    }
}
```

##### 실행 직전: 옛 앱의 저장은 성공할까요?

`category`를 **필수 열로 한 번에** 추가한 표와, **비어도 되는 열로** 추가한 표가 있어요. 두 표에 옛 앱(`OldNotice`)이 글을 저장해요. 각각 성공할까요?

##### 실행 직후: 한 번에 바꾼 표에서는 옛 앱이 멈췄어요

```text out=30-expand
[한 번에] 비어 있으면 안 되는 열을 추가
  옛 앱: 저장 실패 - SQLException: Field 'category' doesn't have a default value
[나눠서] 비어 있어도 되는 열을 추가하고 있던 행을 채움
  옛 앱: 저장 성공
  새 앱: 저장 성공
  표의 내용 [1 일반, 2 (빈 칸), 3 행사]
```

옛 앱의 `INSERT`에는 `category`가 없어요. 필수 열인데 값도 기본값도 없으니 DB가 거절해요. 나눠서 바꾼 표에서는 둘 다 성공했고, 대신 옛 앱의 글에 빈 칸이 남았어요. 그래서 채우기를 **두 번** 해요.

![[jpa-30-2_늘리고_채우고_조이기.svg]]

**정확히 말하면** 표의 모양을 바꾸는 일을 **스키마 이관**(schema migration), 늘리기와 조이기를 나누는 방법을 확장과 축소(expand and contract)라고 해요. 조건은 하나예요. **어느 순간에 멈춰도 지금 돌고 있는 모든 앱이 읽고 쓸 수 있어야 해요.**

"기본값을 계속 두면 안 되나요?" 돼요. 옛 앱의 글이 모두 '일반'이어도 괜찮다면 `DEFAULT`를 남겨 두는 것이 더 간단해요. 값을 앱이 계산해야 하거나, 빠뜨린 것을 오류로 알고 싶을 때 나눠서 바꿔요.

#### 이미 실행한 파일은 고치지 말고 새 파일을 더해요

**Flyway**는 번호가 붙은 SQL 파일을 순서대로 한 번씩 실행하고, 실행한 기록을 DB 안의 표에 남기는 도구예요. 기록에는 파일 내용으로 만든 숫자인 **체크섬**(checksum, 파일의 지문)도 있어요.

![[jpa-30-3_파일의_지문.svg]]

멈추는 것은 고장이 아니라 보호예요. 이미 실행한 DB는 `VARCHAR(40)`이고 새로 만든 DB만 `VARCHAR(80)`이면, 같은 앱이 서버마다 다르게 움직여요.

Hibernate의 `ddl-auto=update`로는 대신할 수 없어요. 없는 표와 열은 만들지만, 있던 행을 채우거나 언제 무엇을 바꿨는지 남기지 못해요.

운영에서는 **표는 Flyway가 바꾸고, Hibernate는 `validate`로 확인만** 해요. 다만 `validate`는 길이와 필수 여부까지 견주지는 않아서([[#^jpa-08|08장]]), 실제 DB로 저장해 보는 테스트가 함께 있어야 해요.

> [!quote]- 실행 기록 원본: 실행한 파일을 고쳤을 때
> ```text out=30-edited
> FlywayValidateException: Validate failed: Migrations have failed validation / Migration checksum mismatch for migration version 1 / -> Applied to database : -1842234120
> ```

#### 이관이 중간에 실패하면 DB마다 남는 것이 달라요

한 파일에 두 문장을 넣고 둘째를 일부러 틀리게 썼어요. 첫 문장은 `memo` 열을 추가해요.

![[jpa-30-4_중간에_실패한_이관.svg]]

MySQL에서 표를 바꾸는 문장(DDL)은 진행 중이던 트랜잭션을 **저절로 커밋해요.** 그래서 앞 문장을 되돌릴 방법이 없어요. PostgreSQL은 대부분의 DDL을 트랜잭션 안에서 되돌려요. `CREATE INDEX CONCURRENTLY`처럼 트랜잭션 안에서 못 쓰는 예외도 있어요.

MySQL은 다시 실행해도 앞으로 나가지 않아요. 고치는 순서는 이래요.

1. 남은 `memo` 열을 **사람이 확인하고** 지워요.
2. `flyway repair`로 이력의 실패 기록을 지워요. 이력만 정리할 뿐 **남은 열은 지워 주지 않아요.**
3. 파일을 고쳐 다시 실행해요.

처음부터 **파일 하나에 바꾸는 문장 하나만** 넣으면 반만 바뀐 상태가 생기지 않아요.

> [!quote]- 실행 기록 원본: 중간에 실패한 이관을 다시 실행했을 때
> **MySQL**
>
> ```text out=30-halfway
> 이관 실패: FlywayMigrateException
> notice의 열: id, title, memo
> 이력: [V1 성공=1, V2 성공=0]
> 다시 실행: FlywayValidateException: Validate failed: Migrations have failed validation / Detected failed migration to version 2 (memo and color). / Please remove any half-completed …
> ```
>
> **PostgreSQL**
>
> ```text out=postgres/30-halfway
> 이관 실패: FlywayMigrateException
> notice의 열: id, title
> 이력: [V1 성공=t]
> 다시 실행: FlywayMigrateException: Failed to execute script V2__memo_and_color.sql / ----------------------------------------------- / SQL State  : 42701
> ```

> [!warning] 큰 표의 변경은 시간도 재야 해요
> 이 실험의 표는 한 행이에요. 수천만 행이면 열을 더하거나 필수로 바꾸는 동안 표가 잠기거나 복사될 수 있어요. DB 버전과 문장 종류마다 달라서, 운영과 비슷한 크기의 사본에서 먼저 재 보세요. 이 교재에서는 재지 않았어요.

#### 이름을 적지 않으면 규칙이 이름을 정해요

**명명 규칙**(naming strategy)이라는 설정이 자바 이름을 표의 이름으로 바꿔요. 같은 엔티티를 두 규칙으로 만들었어요.

| 자바 이름 | 그대로 쓰는 규칙 | 밑줄로 바꾸는 규칙 |
|---|---|---|
| `StationLog` | `StationLog` | `station_log` |
| `stationName` | `stationName` | `station_name` |
| `feeKRW` | `feeKRW` | **`feekrw`** |

대문자가 이어지면 규칙이 나눌 곳을 못 찾아요. **헷갈릴 이름은 `@Column(name = "fee_krw")`로 직접 적어요.** Hibernate만 따로 쓰던 앱에 Spring Boot를 붙이면 규칙이 바뀌어 모든 열 이름이 어긋날 수도 있어요.

> [!quote]- 실행 기록 원본: 두 규칙이 만든 표
> ```text out=30-naming
> PhysicalNamingStrategyStandardImpl
>   create table StationLog (feeKRW integer, id bigint not null, stationName varchar(255), primary key (id))
> PhysicalNamingStrategySnakeCaseImpl
>   create table station_log (feekrw integer, id bigint not null, station_name varchar(255), primary key (id))
> ```

> [!note]- 더 깊이: Boot 4.1의 기본 규칙 이름이 문서와 코드에서 달라요
> 확인한 Spring Boot 4.1.3의 소스는 기본값으로 `PhysicalNamingStrategySnakeCaseImpl`(Hibernate의 클래스)을 써요. 같은 버전의 안내 문서에는 예전 이름인 `CamelCaseToUnderscoresNamingStrategy`가 남아 있었어요(2026-12-23 확인). 바뀌는 결과는 위 표와 같지만, 규칙을 직접 지정할 때는 소스에 있는 이름을 쓰세요.

#### 만든 사람과 고친 사람은 저장 직전에 채워져요

누가 언제 만들고 고쳤는지 적는 일을 **감사**(auditing)라고 해요.

![[jpa-30-5_감사_칸이_바뀌는_순간.svg]]

초록 칸은 앱이 아무것도 적지 않았는데 채워졌어요. U3이 같은 글을 넣었을 때는 바뀐 것이 없어서 고친 사람도 그대로예요. 문제는 벌크예요. 글은 바뀌었는데 고친 사람은 여전히 U2예요.

**정확히 말하면** JPA는 엔티티를 저장하거나 고치기 직전에 약속된 메서드를 불러 줘요. 이것이 **생명주기 콜백**(lifecycle callback)이에요. Spring Data JPA는 `@PrePersist`와 `@PreUpdate` 콜백에서 네 칸을 채워요. JPQL 벌크 수정, 네이티브 SQL, 다른 프로그램의 수정은 **콜백을 거치지 않아요.**

**코드: 네 칸을 채우는 엔티티**

```java src=Ch30AuditTest#audited
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)   // 저장 직전에 아래 칸을 채워 줘요
abstract static class Audited {
    @CreatedDate @Column(updatable = false) Instant createdAt;
    @CreatedBy @Column(updatable = false, length = 24) String createdBy;
    @LastModifiedDate Instant updatedAt;
    @LastModifiedBy @Column(length = 24) String updatedBy;
}

@Entity(name = "Guide") static class Guide extends Audited {
    @Id Long id;
    String text;
    @Version Integer version;   // 새 객체인지 알려 주는 역할도 해요(5장)
    Guide() {}
    Guide(Long id, String text) { this.id = id; this.text = text; }
}
```

벌크 수정이 필요하면 `set g.updatedBy = :who, g.updatedAt = :now, g.version = g.version + 1`까지 **직접** 적으세요. 이 네 칸은 "마지막에 고친 사람"만 알려 줘요. 무엇을 무엇으로 바꿨는지 남기려면 변경 기록을 쌓는 표가 따로 있어야 해요.

> [!note]- 더 깊이: 콜백 안에서 하지 말아야 할 일
> 명세는 콜백 메서드에서 `EntityManager`나 쿼리를 부르거나, 다른 엔티티에 손대거나, 관계를 바꾸지 말라고 해요. 저장하는 도중에 다시 저장을 시작하는 셈이라 구현체마다 결과가 다를 수 있어서예요. 알림 보내기 같은 바깥일은 커밋 뒤에 하세요([[#^jpa-24|24장]]).

> [!quote]- 실행 기록 원본: 네 번의 변경
> ```text out=30-audit
> U1이 만듦       만든 사람 U1 2026-05-18, 고친 사람 U1 2026-05-18, 버전 0, 글 '헬멧을 쓰세요'
> U2가 고침       만든 사람 U1 2026-05-18, 고친 사람 U2 2026-05-19, 버전 1, 글 '헬멧을 꼭 쓰세요'
> U3이 같은 값    만든 사람 U1 2026-05-18, 고친 사람 U2 2026-05-19, 버전 1, 글 '헬멧을 꼭 쓰세요'
> U3이 벌크로     만든 사람 U1 2026-05-18, 고친 사람 U2 2026-05-19, 버전 1, 글 '벌크'
> ```

#### 지운 척한 행은 표에 그대로 남아요

지우지 않고 "지움" 표시만 하는 방법을 **논리 삭제**(soft delete)라고 해요. Hibernate의 `@SoftDelete`를 붙이면 `remove`가 `delete` 대신 `update`를 내보내고, 조회에는 `deleted=false`를 붙여요.

![[jpa-30-6_지운_척한_행.svg]]

표의 유일 제약은 "지움" 표시를 모르고 행만 세요. 그래서 **살아 있는 행끼리만** 겹치지 않게 제약을 바꿔야 해요. 방법은 DB마다 달라요.

- **MySQL**: 지운 행에서 `NULL`이 되는 계산 열을 만들고, 거기에 유일 인덱스를 걸어요. `NULL`끼리는 겹쳐도 돼요.
- **PostgreSQL**: 조건이 붙은 유일 인덱스를 써요.

**정확히 말하면** `deleted=false`는 Hibernate가 만드는 SQL에만 붙어요. 네이티브 SQL과 다른 프로그램에는 지운 행이 그대로 보여요. 개인정보를 지워 달라는 요청에 `deleted=true`만 적으면 **지운 것이 아니에요.**

> [!quote]- 실행 기록 원본: 지운 쿠폰과 유일 제약
> ```java src=Ch30SoftDeleteTest#soft-delete
> @Entity(name = "Coupon") @SoftDelete   // deleted 열을 만들고 관리해 줘요
> @Table(uniqueConstraints = @UniqueConstraint(name = "uk_coupon_code",
>         columnNames = "code"))
> static class Coupon {
>     @Id Long id;
>     @Column(length = 20) String code;
>     Coupon() {}
>     Coupon(Long id, String code) { this.id = id; this.code = code; }
> }
> ```
>
> **DB마다 다른 제약**
>
> ```java src=Ch30SoftDeleteTest#active-unique
> if (LabDb.isMySql()) {
>     v.jdbc.execute("alter table Coupon drop index uk_coupon_code");
>     v.jdbc.execute("alter table Coupon add column active_code varchar(20) generated always as (if(deleted, null, code))");
>     // NULL끼리는 겹쳐도 돼요
>     v.jdbc.execute("create unique index uk_coupon_active "
>             + "on Coupon (active_code)");
> } else {
>     v.jdbc.execute("alter table Coupon drop constraint uk_coupon_code");
>     v.jdbc.execute("create unique index uk_coupon_active on Coupon (code) "
>             + "where not deleted");
> }
> ```
>
> **결과**
>
> ```text out=30-soft-delete
>  1  select c1_0.id,c1_0.code from Coupon c1_0 where c1_0.deleted=false and c1_0.id=?
>       바인딩 1  → 읽은 행 1
>  2  update Coupon set deleted=true where id=? and deleted=false
>       바인딩 1  → 바뀐 행 1
>  3  [commit]
>  4  select count(c1_0.id) from Coupon c1_0 where c1_0.deleted=false
>       → 읽은 행 1
>  5  [commit]
> JPQL로 센 쿠폰 0개, 표의 행 1개
> 같은 코드로 다시 만들기: SQLIntegrityConstraintViolationException
> 제약을 바꾼 뒤 다시 만들기: 성공
> 살아 있는 코드와 겹치기: SQLIntegrityConstraintViolationException
> ```

> [!note]- 더 깊이: 논리 삭제 엔티티는 LAZY로 가리킬 수 없어요
> `@SoftDelete`가 붙은 엔티티를 `@ManyToOne(fetch = LAZY)`로 가리키면 앱이 시작할 때 멈췄어요. 대역 객체를 만들려면 그 행이 살아 있는지 알아야 하는데, 읽지 않고는 알 수 없어서예요.
>
> ```text out=30-soft-delete-lazy
> UnsupportedMappingException: To-one attribute (Usage.coupon) cannot be mapped as LAZY as its associated entity is defined with @SoftDelete
> ```
>
> 연관이 많은 엔티티라면 `@SoftDelete`보다 `cancelledAt` 같은 **업무 상태 열**을 직접 두고 조회 조건에 적는 편이 나을 때가 많아요. 사용자가 보는 "취소"와 운영자가 보는 "숨김"도 구분돼요.

#### 지역 조건은 저절로 붙지만, 직접 쓴 SQL에는 안 붙어요

돌멩이 서비스는 A 지역과 B 지역의 데이터가 한 표에 있어요. `@TenantId`를 붙이면 Hibernate가 지금 접속한 지역을 넣고, 조회에도 조건을 붙여요.

![[jpa-30-7_지역_조건이_붙는_곳.svg]]

`@TenantId`는 빠뜨림을 줄여 주는 장치이지 **잠금장치가 아니에요.** 지역을 넘는 조회가 보안 사고라면 한 겹 더 두세요. 키와 외래 키에 `tenant_id`를 넣거나([[#^jpa-10|10장]]), 네이티브 SQL을 따로 검토하거나, DB의 행 단위 권한 기능을 써요. 유일 제약도 `(code)`가 아니라 `(tenant_id, code)`여야 두 지역이 같은 코드를 쓸 수 있어요.

이 교재의 핵심 실습은 `tenant_id`를 복합 키에 넣는 방법을 썼어요. 조건이 눈에 보여서 배우기에 좋고, 다른 지역의 번호로는 아예 연결할 수 없어요.

> [!quote]- 실행 기록 원본: B로 접속한 세 가지 조회
> ```java src=Ch30SoftDeleteTest#tenant
> @Entity(name = "Dock") static class Dock {
>     @Id Long id;
>     @TenantId String tenantId;   // Hibernate가 채우고, 조건으로도 붙여요
>     String name;
>     Dock() {}
>     Dock(Long id, String name) { this.id = id; this.name = name; }
> }
> ```
>
> **결과**
>
> ```text out=30-tenant
> B로 접속: find(A의 1번) = null
> B로 접속: JPQL [강변]
> B로 접속: 네이티브 [가람역, 강변]
>  1  select d1_0.id,d1_0.name,d1_0.tenantId
>       from Dock d1_0
>       where d1_0.id=? and d1_0.tenantId = ?
>       바인딩 1 | B  → 읽은 행 0
>  2  select d1_0.name from Dock d1_0 where d1_0.tenantId = ?
>       바인딩 B  → 읽은 행 1
>  3  select name from Dock order by id
>       → 읽은 행 2
>  4  [commit]
> ```

#### 오래된 행은 조금씩 나눠 지워요

2026년 1월 1일보다 오래된 접속 기록은 지우기로 했어요. `DELETE` 한 문장으로 지우면 끝날 때까지 2,500행을 모두 잠그고 있어요.

![[jpa-30-8_나눠_지우기.svg]]

커밋할 때마다 잠금을 놓아서 사이사이에 다른 요청이 일해요. 중간에 멈춰도 남은 것 중에서 고르니 **다시 실행하면 돼요.** 조건에 쓰는 날짜 열에는 인덱스가 있어야 매번 전체를 뒤지지 않아요.

**얼마 동안 보관할지, 지워도 되는 데이터인지**는 코드가 아니라 서비스의 약속과 법이 정해요. 결제 기록처럼 보관 의무가 있는 데이터는 담당자에게 확인하세요. 행이 수억 개면 날짜별로 표를 나눠 두고(파티션) 통째로 떼어 내는 방법도 있어요. 이 교재에서는 실행하지 않았어요.

> [!quote]- 실행 기록 원본: 0행이 나올 때까지 지우기
> ```java src=Ch30SoftDeleteTest#retention
> LocalDate keepFrom = LocalDate.of(2026, 1, 1);
> int deleted;
> do {
>     deleted = v.call(em -> {
>         List<Long> ids = em.createQuery("select a.id from AccessLog a "
>                 + "where a.day < :keepFrom order by a.id", Long.class)
>                 .setParameter("keepFrom", keepFrom).setMaxResults(1_000)
>                 .getResultList();
>         return ids.isEmpty() ? 0
>                 : em.createQuery("delete from AccessLog a "
>                         + "where a.id in :ids").setParameter("ids", ids)
>                         .executeUpdate();
>     });   // 1,000건마다 커밋해서 잠금을 짧게 쥐어요
> } while (deleted > 0);
> ```
>
> **결과**
>
> ```text out=30-retention
> 지운 행 1000
> 지운 행 1000
> 지운 행 500
> 지운 행 0
> 커밋 4번, 남은 행 500
> ```

#### 코틀린 엔티티에는 플러그인 한 줄이 필요해요

JPA는 엔티티에 **인자 없는 생성자**가 있어야 하고, 지연 로딩 대역(프록시)을 만들려면 **상속할 수 있는 클래스**여야 해요. 코틀린은 둘 다 기본값이 반대예요. 생성자는 적은 대로만 생기고, 클래스는 `final`이에요.

![[jpa-30-9_코틀린_플러그인.svg]]

"플러그인 없음"의 값은 서로 다른 두 클래스로 확인했어요. 생성자가 없는 클래스는 조회가 **실패했어요.** 모든 값에 기본값을 줘서 생성자가 생긴 클래스는 조회가 됐지만, `final`이라 `LAZY`가 듣지 않았어요. **오류가 안 나는 쪽이 더 위험해요.** 조용히 `SELECT`만 늘어나니까요.

**정확히 말하면** `org.jetbrains.kotlin.plugin.jpa` 플러그인이 인자 없는 생성자를 넣어 줘요. 코틀린 2.3.20부터는 클래스를 여는 일까지 함께 해요. 그 전 버전에서는 `plugin.allopen`에 `@Entity`, `@MappedSuperclass`, `@Embeddable`을 직접 적어야 해요. 이 실습은 2.3.21로 확인했어요.

**`String`에도 `NULL`이 들어와요.** Hibernate는 코틀린 생성자를 거치지 않고 필드에 값을 넣어서 `null` 검사가 일어나지 않아요. 조회는 성공하고 **그 값을 쓰는 먼 곳에서** 터져요. 열에 `NOT NULL`이 없으면 필드는 `String?`로 적으세요.

> [!quote]- 실행 기록 원본: 플러그인이 없을 때, 있을 때, 그리고 `NULL`
> **플러그인 없음**
>
> ```text out=30-kotlin-plain
> PlainRider: 인자 없는 생성자 false, final true
> find: InstantiationException: No default constructor for entity 'pebble.ktplain.PlainRider'
> DefaultRide: find 뒤 LAZY 연관을 읽었나 true, SELECT 2번
> ```
>
> **`plugin.jpa` 있음**
>
> ```text out=30-kotlin-plugin
> KtRider: 인자 없는 생성자 true, final false
> KtRide: 인자 없는 생성자 true, final false
> find 뒤 LAZY 연관을 읽었나 false, SELECT 1번
> ```
>
> **`String` 필드에 들어온 `NULL`**
>
> ```text out=30-kotlin-null
> find는 성공했어요
> name.length: NullPointerException
> ```

#### data class는 엔티티로 쓰지 않아요

`data class`는 적은 값이 모두 같으면 같은 객체로 봐요. 응답이나 조건을 담는 데는 편하지만, 엔티티는 저장하면서 값이 바뀌어요.

![[jpa-30-10_집합에서_사라진_엔티티.svg]]

문제가 둘 더 있어요.

- 로그에 객체를 찍었을 뿐인데 `toString`이 **연관까지 읽어** `SELECT`가 한 번 늘었어요.
- `copy(memo = "휴가")`로 바꾼 내용은 저장되지 않았어요. `copy`가 만든 것은 **관리되지 않는 새 객체**예요.

**코드: 권하는 모양**

```kotlin src=Ch30KotlinTest#better-entity
// 권하는 모양: 일반 클래스 + 번호로 비교
@Entity(name = "BetterRide")
class BetterRide(memo: String, rider: KtRider) {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set
    var memo: String = memo
        protected set   // 바꾸는 길을 메서드로 좁혀요
    @ManyToOne(fetch = FetchType.LAZY)
    var rider: KtRider = rider
        protected set

    fun rewrite(text: String) { memo = text.trim() }

    override fun equals(other: Any?): Boolean = this === other
            || (other is BetterRide && Hibernate.getClass(this) == Hibernate.getClass(other)
                && id != null && id == other.id)
    override fun hashCode(): Int = BetterRide::class.java.hashCode()
    override fun toString(): String = "BetterRide(id=$id)"   // 연관은 넣지 않아요
}
```

같은 행인지는 번호로 판단하고, 해시 값은 저장 전후로 바뀌지 않게 고정해요. 자바에서 정한 규칙과 같아요([[#^jpa-10|10장]]).

> [!quote]- 실행 기록 원본: `data class` 엔티티
> ```text out=30-kotlin-data
> toString: SELECT 1번에서 2번으로
> 저장한 뒤 집합에 있나: data class false
>                       일반 클래스 true
> copy로 바꾼 뒤 DB의 메모: 출근
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 열 이름을 한 번에 바꿔요 | `RENAME COLUMN`이 끝나는 순간 옛 앱의 조회가 모두 실패해요 | 새 열 추가, 둘 다 쓰기, 옮기기, 옛 열 지우기로 배포를 나눠요 |
| 이관 파일 안에서 엔티티 클래스를 써요 | 1년 뒤 새 DB를 만들 때 **1년 뒤의 엔티티**로 실행돼요 | 그 시점의 표만 아는 SQL로 써요 |
| 논리 삭제를 모든 표에 켜요 | 유일 제약, 연관, 통계 SQL이 모두 조건 하나를 더 기억해야 해요 | 되살리거나 보여 줄 이유가 있는 표에만 써요 |
| 조이기까지 한 번에 배포해요 | 새 앱에서 문제가 나오면 옛 앱으로 못 돌아가요 | 되돌릴 일이 없다고 판단한 뒤, 하루 이틀 지나 조여요 |

#### 더 나은 선택

| 하려는 일 | 먼저 고를 방법 | 대가와 미룰 조건 |
|---|---|---|
| 필수 열 추가 | 늘리기, 채우기, 배포, 다시 채우기, 조이기 | 배포가 두세 번. 앱을 잠깐 꺼도 되는 내부 도구라면 한 번에 해도 돼요 |
| 표의 모양 관리 | Flyway로 바꾸고 `validate`로 확인 | 파일이 쌓여요. 혼자 만드는 첫 주에는 `create`로 시작해도 돼요 |
| 고친 사람 남기기 | 감사 콜백 네 칸 | 벌크와 SQL은 직접 적어야 해요. 전체 이력이 필요하면 이력 표 |
| 지운 것 되살리기 | 업무 상태 열(`cancelledAt`) | 조회마다 조건을 적어요. 표시가 단순하고 연관이 적으면 `@SoftDelete` |
| 지역 나누기 | 키에 `tenant_id`, 유일 제약에도 포함 | 매핑이 길어져요. 이미 단일 키라면 `@TenantId`와 네이티브 SQL 검토 |
| 코틀린 엔티티 | 일반 클래스 + `plugin.jpa` | `data class`는 DTO에만 |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 늘리고 채운 다음 옛 앱이 글을 하나 더 저장했어요. 이때 바로 `NOT NULL`로 바꾸면 어떻게 될까요? 성공시키려면 무엇을 먼저 해야 할까요? [[#^ex-30|연습문제 30]] · [[#^sol-30|해설 30]]

**면접 질문**: "서비스를 멈추지 않고 필수 열을 추가해야 해요. 어떤 순서로 하시겠어요?"
- 꼬리 질문: 이관 파일이 중간에 실패하면 MySQL과 PostgreSQL에서 무엇이 다른가요?
- 꼬리 질문: 논리 삭제를 쓰면 유일 제약에 어떤 문제가 생기나요?
- 답과 채점 기준: [[#^iv-30|면접 질문 30]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 배포 중에는 두 버전이 함께 도니까, 스키마는 지금 도는 모든 버전이 읽고 쓸 수 있는 순서로 바꿔요.
2. MySQL의 DDL은 저절로 커밋되어 되돌릴 수 없으니, 이관 파일 하나에 변경 하나만 넣어요.
3. 감사 콜백, `@SoftDelete`, `@TenantId`는 Hibernate를 거친 SQL에만 듣고, 벌크와 네이티브 SQL은 직접 챙겨야 해요.

**다음 장으로 넘어갈 기준**: "`name_ko` 열을 `name`으로 바꿔 주세요"라는 요청을 받고, 각 단계에서 옛 앱과 새 앱이 무엇을 읽고 쓰는지 표로 적을 수 있으면 돼요.

#### 출처

- 생명주기 콜백과 하지 말아야 할 일: [Jakarta Persistence 3.2 명세 3.6절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2153)
- 이관의 기록과 실패 처리: [Flyway schema history table](https://documentation.red-gate.com/fd/flyway-schema-history-table-273973417.html), [Migration transaction handling](https://documentation.red-gate.com/fd/migration-transaction-handling-273973399.html), [Repair](https://documentation.red-gate.com/flyway/reference/commands/repair)
- MySQL DDL의 자동 커밋: [Atomic DDL](https://dev.mysql.com/doc/refman/8.4/en/atomic-ddl.html)
- Spring Boot의 Flyway와 명명 규칙: [Flyway로 시작하기](https://docs.spring.io/spring-boot/4.1/how-to/data-initialization.html#howto.data-initialization.migration-tool.flyway), [명명 규칙 설정](https://docs.spring.io/spring-boot/4.1/how-to/data-access.html#howto.data-access.configure-hibernate-naming-strategy)
- 감사: [Spring Data JPA 4.1 Auditing](https://docs.spring.io/spring-data/jpa/reference/4.1/auditing.html)
- 논리 삭제와 지역 구분: [Hibernate 7.4 사용자 안내서 Soft delete](https://docs.hibernate.org/orm/7.4/userguide/html_single/#soft-delete), [Multitenancy의 구분 열](https://docs.hibernate.org/orm/7.4/userguide/html_single/#multitenacy-discriminator)
- Kotlin 플러그인: [no-arg](https://kotlinlang.org/docs/no-arg-plugin.html), [all-open](https://kotlinlang.org/docs/all-open-plugin.html), [2.3.20에서 달라진 JPA 플러그인](https://kotlinlang.org/docs/whatsnew2320.html#improved-jpa-support-in-the-kotlin-plugin-jpa-plugin)
- 직접 실행: `Ch30MigrationTest` 5개, `Ch30SoftDeleteTest` 4개, `Ch30AuditTest` 1개, `Ch30KotlinTest` 3개, `Ch30PlainKotlinTest` 1개를 두 DB에서 실행했어요

---

### 31장. 초록색 테스트가 실제 저장 성공을 증명할까? ^jpa-31

#### 먼저 답부터

**아니요. 시험이 메모리 안의 객체만 다시 읽었다면, 표에 저장됐는지는 확인하지 않은 거예요.**

![[jpa-31-1_초록_불이_본_것.svg]]

- 초록 불은 "내가 확인한 만큼은 맞다"는 뜻이에요. 확인하지 않은 것은 알려 주지 않아요.
- 저장을 확인하려면 **정말 커밋한 다음, 새 트랜잭션에서** 다시 읽어요.
- 바뀐 행만 보지 말고, **바뀌면 안 되는 행도** 함께 봐요.

#### 어떤 일이 있었나요

> 대여소 이름 바꾸기의 테스트가 모두 초록이라 배포했어요. 그런데 이름이 바뀌지 않아요. 로그에 오류도 없어요. 코드를 열어 보니 `@Transactional`이 빠져 있었어요. **테스트는 왜 이걸 몰랐을까요?**

시험(테스트)의 목적은 초록 불을 켜는 것이 아니라 **틀린 코드를 잡아내는 것**이에요. 그래서 이 장에서는 거꾸로 해요. 일부러 틀린 구현을 만들고, 어떤 시험이 그것을 잡는지 봐요.

이 장을 마치면 내 시험이 무엇을 증명하고 무엇을 모르는지 말하고, 시험마다 어느 방식을 쓸지 고를 수 있어요.

먼저 알면 좋은 것: flush와 커밋([[#^jpa-02|02장]]), 영속성 컨텍스트([[#^jpa-04|04장]])

#### 눈으로 따라가기: 시험 방식마다 잡아내는 실수가 달라요

A 지역 대여소 S1의 이름을 "중앙역"으로 바꾸는 서비스예요. 바른 구현 하나와 틀린 구현 셋을 만들었어요.

**코드: 트랜잭션을 빠뜨린 구현**

```java src=Ch31TestStylesTest#forgot
// 틀림: @Transactional을 빠뜨렸어요
static class ForgotTransaction implements Renamer {
    private final StationRepository stations;
    ForgotTransaction(StationRepository stations) { this.stations = stations; }
    public void rename(String id, String name) {
        stations.findById(new StationId("A", id)).orElseThrow().rename(name);
    }
}
```

나머지 둘은 앞에 말을 붙여 **40글자를 넘기는** 구현과, 지역을 확인하지 않고 **B 지역의 S1까지 바꾸는** 구현이에요.

##### 실행 직전: 어느 시험이 잡을까요?

| 시험 | 확인하는 방법 |
|---|---|
| 가짜 저장소 | DB 없이 객체의 값만 봐요 |
| 되돌림 | 시험이 연 트랜잭션 안에서 `find`로 봐요. 끝나면 되돌려요 |
| 되돌림 + 비우기 | `flush`와 `clear`를 한 뒤 `find`로 봐요. 끝나면 되돌려요 |
| 진짜 커밋 | 커밋한 뒤 새 트랜잭션에서 JDBC로 읽어요 |
| 진짜 커밋 + 다른 행 | 거기에 다른 대여소의 이름까지 모두 읽어요 |

틀린 구현 셋을 각각 어느 시험이 잡을지 적어 보세요.

##### 실행 직후: 셋을 모두 잡은 시험은 하나였어요

![[jpa-31-2_시험마다_잡는_실수.svg]]

바른 구현만 넣으면 다섯 시험이 똑같아 보여요. **틀린 구현을 넣어 봐야 차이가 드러나요.** 빠뜨린 트랜잭션은 커밋까지 가야 보였고, 긴 이름은 SQL이 DB에 닿아야 보였고, 다른 지역은 그 행을 읽어야 보였어요.

**정확히 말하면** 이 결과는 이 세 가지 실수에 대한 거예요. 마지막 시험이 모든 실수를 잡는다는 뜻은 아니에요. 동시에 바꾸는 경쟁([[#^jpa-26|26장]])이나 느린 SQL은 또 다른 시험이 필요해요.

> [!quote]- 실행 기록 원본: 네 가지 구현과 다섯 가지 시험
> **구현**
>
> ```java src=Ch31TestStylesTest#implementations
> static class Right implements Renamer {   // 바른 구현
>     private final StationRepository stations;
>     Right(StationRepository stations) { this.stations = stations; }
>     @Transactional public void rename(String id, String name) {
>         if (name.length() > 40)
>             throw new IllegalArgumentException("이름은 40글자까지예요");
>         stations.findById(new StationId("A", id)).orElseThrow().rename(name);
>     }
> }
> 
> // 틀림: @Transactional을 빠뜨렸어요
> static class ForgotTransaction implements Renamer {
>     private final StationRepository stations;
>     ForgotTransaction(StationRepository stations) { this.stations = stations; }
>     public void rename(String id, String name) {
>         stations.findById(new StationId("A", id)).orElseThrow().rename(name);
>     }
> }
> 
> // 틀림: 앞에 붙인 말 때문에 40글자를 넘겨요
> static class NoLengthCheck implements Renamer {
>     private final StationRepository stations;
>     NoLengthCheck(StationRepository stations) { this.stations = stations; }
>     @Transactional public void rename(String id, String name) {
>         stations.findById(new StationId("A", id)).orElseThrow()
>                 .rename("[이름 변경 안내] ".repeat(5) + name);
>     }
> }
> 
> // 틀림: 지역을 확인하지 않고 모두 바꿔요
> static class EveryTenant implements Renamer {
>     private final StationRepository stations;
>     EveryTenant(StationRepository stations) { this.stations = stations; }
>     @Transactional public void rename(String id, String name) {
>         stations.findAll().stream().filter(s -> s.getId().getStationId().equals(id))
>                 .forEach(s -> s.rename(name));
>     }
> }
> ```
>
> **시험**
>
> ```java src=Ch31TestStylesTest#styles
> /** 가짜 저장소로 하는 단위 테스트 */
> private void unit(Function<StationRepository, Renamer> create) {
>     Station station = new Station(S1, "가람역");
>     StationRepository fake = mock(StationRepository.class);
>     when(fake.findById(any())).thenReturn(Optional.of(station));
>     when(fake.findAll()).thenReturn(List.of(station));
>     create.apply(fake).rename("S1", "중앙역");
>     assertThat(station.getNameKo()).endsWith("중앙역");
> }
> 
> /** 되돌림: 테스트에 @Transactional을 붙인 것과 같아요. 끝나면 되돌려요 */
> private void inTestTransaction(Renamer renamer) {
>     tx.executeWithoutResult(status -> {
>         status.setRollbackOnly();
>         renamer.rename("S1", "중앙역");
>         assertThat(em.find(Station.class, S1).getNameKo()).endsWith("중앙역");
>     });
> }
> 
> /** 되돌림 + 비우기: flush와 clear를 더해 DB에서 다시 읽어요 */
> private void inTestTransactionWithFlush(Renamer renamer) {
>     tx.executeWithoutResult(status -> {
>         status.setRollbackOnly();
>         renamer.rename("S1", "중앙역");
>         em.flush();
>         em.clear();
>         assertThat(em.find(Station.class, S1).getNameKo()).endsWith("중앙역");
>     });
> }
> 
> /** 진짜 커밋: 테스트는 트랜잭션을 열지 않아요. 새 트랜잭션의 JDBC로 읽어요 */
> private void committed(Renamer renamer) {
>     renamer.rename("S1", "중앙역");
>     assertThat(committedName("A", "S1")).endsWith("중앙역");
> }
> 
> /** 커밋 + 다른 행: 바뀌면 안 되는 행이 그대로인지도 봐요 */
> private void committedAndNothingElse(Renamer renamer) {
>     renamer.rename("S1", "중앙역");
>     List<String> all = SqlTrace.verify(() -> tx.execute(s -> jdbc.queryForList("""
>             select concat(tenant_id, '/', station_id, ' ', name_ko)
>             from station order by tenant_id, station_id""", String.class)));
>     assertThat(all)
>             .containsExactly("A/S1 중앙역", "A/S2 도서관", "A/S3 시청", "A/S4 공원",
>                     "B/S1 강변");
> }
> ```
>
> **결과**
>
> ```text out=31-matrix
> 구현 | 가짜 저장소 | 되돌림 | 되돌림+비우기 | 진짜 커밋 | 커밋+다른 행
> 바른 구현 | 초록 | 초록 | 초록 | 초록 | 초록
> 트랜잭션 빠뜨림 | 초록 | 초록 | 초록 | 빨강 | 빨강
> 길이 초과 | 초록 | 초록 | 빨강 | 빨강 | 빨강
> 모든 지역을 바꿈 | 초록 | 초록 | 초록 | 초록 | 빨강
> ```

#### 확인하는 자리마다 증명하는 것이 달라요

![[jpa-31-3_어디에서_읽었나.svg]]

바른 구현으로 `UPDATE`가 정말 나갔는지 세어 봤어요.

| 시험 | 나간 `UPDATE` | 끝난 뒤 표의 이름 |
|---|---|---|
| 되돌림 | **0번** | 가람역 |
| 되돌림 + 비우기 | 1번 | 가람역 |
| 진짜 커밋 | 1번 | 중앙역 |

되돌림 시험은 `UPDATE`가 한 번도 나가지 않았는데 초록이었어요. 영속성 컨텍스트가 바꾼 객체를 그대로 돌려줬으니까요.

**정확히 말하면** 세 가지 확인은 서로 대신할 수 없어요.

| 확인하는 방법 | 증명하는 것 | 아직 모르는 것 |
|---|---|---|
| `flush()`를 직접 불러요 | SQL이 만들어지고 DB의 길이, 필수, 유일, 외래 키 규칙을 통과했어요 | 읽어 온 값이 맞는지 |
| `clear()` 뒤에 다시 찾아요 | 매핑이 값을 제대로 쓰고 읽어요(시각의 소수점, 변환기) | 커밋될지 |
| 커밋이 끝난 뒤 새 트랜잭션에서 읽어요 | 저장됐고 다른 요청에도 보여요 | 다른 행이 망가졌는지 |

`flush` 없이 `clear`만 부르면 안 돼요. 아직 안 나간 변경까지 사라져서, **맞는 구현이 빨강이** 돼요.

> [!quote]- 실행 기록 원본: 나간 `UPDATE`의 수
> ```text out=31-sent
> 되돌림:        UPDATE 0번, 끝난 뒤 표의 이름 가람역
> 되돌림+비우기: UPDATE 1번, 끝난 뒤 표의 이름 가람역
> 진짜 커밋:     UPDATE 1번, 끝난 뒤 표의 이름 중앙역
> ```

#### 시험이 연 트랜잭션이 빠뜨린 트랜잭션을 가려요

![[jpa-31-4_시험이_대신_열어_준_트랜잭션.svg]]

운영에서는 조회가 끝나면 트랜잭션도 끝나요. 이름을 바꿀 때는 그 객체를 지켜보는 곳이 없어요. 시험에서는 **테스트가 연 트랜잭션이 서비스 전체를 감싸서,** 빠뜨린 `@Transactional`을 대신해 줬어요.

**정확히 말하면** 테스트 메서드에 `@Transactional`을 붙이면 Spring은 테스트 전에 트랜잭션을 열고 끝난 뒤에 **되돌려요**(rollback). 그 안에서 부른 서비스는 기본 전파 방식([[#^jpa-25|25장]])에 따라 같은 트랜잭션에 참여해요. 데이터가 남지 않아 편하지만 이런 것들을 확인하지 못해요.

- 서비스에 `@Transactional`이 있는지, `readOnly`를 잘못 붙이지 않았는지
- 커밋할 때 일어나는 일: 커밋 뒤에 보내는 알림, 커밋하면서 나가는 마지막 SQL
- 서비스가 끝난 뒤의 지연 로딩 예외. 테스트에서는 컨텍스트가 아직 열려 있어요
- 다른 스레드나 HTTP 요청이 보는 값. 되돌릴 데이터는 다른 연결에서 안 보여요

> [!note]- 더 깊이: 되돌려도 남는 것
> 자동 증가 번호와 시퀀스는 되돌려도 돌아오지 않아요. 번호가 1이라고 적은 시험이 두 번째 실행에서 깨지는 이유예요. `REQUIRES_NEW`로 따로 커밋한 것도 남아요.
>
> 꼭 한 메서드 안에서 커밋해 보고 싶다면 `@Commit`을 붙이거나 `TestTransaction.end()`로 중간에 끝낼 수 있어요. 이 실습처럼 테스트에서 트랜잭션을 아예 열지 않는 쪽이 읽기 쉬웠어요.

#### @DataJpaTest도 되돌리는 시험이에요

`@DataJpaTest`는 엔티티와 저장소만 띄우는 가벼운 시험이에요. 이름은 40글자까지인데 41글자를 저장했어요.

**코드: `save`한 시험과 `saveAndFlush`한 시험**

```java src=Ch31DataJpaTest#data-jpa-test
@Test @DisplayName("저장하고 찾았는데 INSERT가 없다")
void saved() {
    // 40글자까지인데요
    stations.save(new Station(new StationId("A", "S9"), "가".repeat(41)));
    // 초록!
    assertThat(stations.findById(new StationId("A", "S9"))).isPresent();
}

@Test @DisplayName("flush를 부르면 DB의 판단까지 확인한다")
void savedAndFlushed() {
    Station tooLong = new Station(new StationId("A", "S9"), "가".repeat(41));
    assertThrows(DataIntegrityViolationException.class,
            () -> stations.saveAndFlush(tooLong));
}
```

![[jpa-31-5_나가지_않은_INSERT.svg]]

`save`만 한 시험은 저장하고 바로 찾았더니 있다고 해요. 하지만 `INSERT`는 나간 적이 없어요. DB의 규칙을 확인하려면 **SQL이 나가게** 해야 해요.

**정확히 말하면** `@DataJpaTest`에는 `@Transactional`이 들어 있어서 기본으로 되돌려요. 직접 정한 키라 `save`가 먼저 `SELECT`를 했고, 새 객체라는 것을 안 뒤에는 커밋이나 flush를 기다렸어요. 번호를 `IDENTITY`로 받는 엔티티였다면 `INSERT`가 바로 나가서 이 시험도 빨강이 됐을 거예요. **번호를 정하는 방법에 따라 같은 시험의 힘이 달라져요.**

서비스는 띄우지 않으니 업무 규칙과 트랜잭션 경계는 볼 수 없어요. 매핑, 쿼리 메서드, JPQL의 결과를 확인하는 데 쓰세요. 쿼리를 부르면 그 앞에서 flush가 일어나지만, 조회한 엔티티가 처음 넣은 그 객체일 수 있으니 `clear`를 함께 불러요.

> [!quote]- 실행 기록 원본: 두 시험이 보낸 SQL
> **`save`**
>
> ```text out=31-datajpa-saved
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S9 | A  → 읽은 행 0
>  2  [rollback]
> ```
>
> **`saveAndFlush`**
>
> ```text out=31-datajpa-savedAndFlushed
>  1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S9 | A  → 읽은 행 0
>  2  insert into station (name_ko,station_id,tenant_id) values (?,?,?)
>       바인딩 가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가 | S9 | A
>       실패: MysqlDataTruncation: Data truncation: Data too long for column 'name_ko' at row 1
>  3  [rollback]
> ```

#### 비슷한 DB에서 통과한 시험은 비슷한 DB에서만 맞아요

**H2**는 앱과 함께 메모리에서 도는 작은 DB예요. 빠르고 설치도 필요 없어서 시험에 많이 써요.

![[jpa-31-6_비슷한_DB와_같은_DB.svg]]

MySQL의 기본 문자 비교 규칙은 대문자와 소문자를 **같게** 봐요. PostgreSQL은 다르게 봐서 두 건 모두 저장했어요. 흉내 내는 DB가 틀린 것이 아니라, 같은 표를 DB마다 다르게 이해하는 거예요.

**정확히 말하면** 호환 모드는 문법 일부를 맞춰 줄 뿐이에요. 잠금, 기다리는 시점, 실행 계획, 시각의 정밀도, 오류의 종류는 그 DB의 것이에요. 잠금이나 실행 계획을 H2로 확인했다고 쓰면 안 돼요.

> [!quote]- 실행 기록 원본: H2와 진짜 DB
> **MySQL 8.4와 견줬을 때**
>
> ```text out=31-h2
> H2 (MODE=MySQL)  두 건 모두 저장
> MySQL 8.4        두 번째 저장 실패 - SQLIntegrityConstraintViolationException: Duplicate entry 'welcome' for key 'PromoCode.PRI…
> ```
>
> **PostgreSQL 17과 견줬을 때**
>
> ```text out=postgres/31-h2
> H2 (MODE=MySQL)  두 건 모두 저장
> PostgreSQL 17    두 건 모두 저장
> ```

#### 진짜 DB는 시험이 켜고 끄게 해요

**Testcontainers**는 시험이 시작될 때 DB를 상자(컨테이너) 하나로 켜고, 끝나면 버리는 도구예요.

**코드: MySQL 8.4를 켜서 저장하고 읽기**

```java src=Ch31ContainerTest#container
@DataJpaTest
@Testcontainers
class Ch31ContainerTest {

    @Container @ServiceConnection   // 주소, 계정, 비밀번호를 Spring에 알려 줘요
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired StationRepository stations;
    @Autowired JdbcTemplate jdbc;

    @Test @DisplayName("Flyway가 만든 표에 저장하고 읽는다")
    void realDatabase() {
        stations.saveAndFlush(new Station(new StationId("A", "S1"), "가람역"));
        assertThat(jdbc.queryForObject("select version()", String.class))
                .startsWith("8.4");
        assertThat(jdbc.queryForObject("select name_ko from station", String.class))
                .isEqualTo("가람역");
    }
}
```

- `@ServiceConnection`이 상자의 주소와 계정을 Spring에 알려 줘요. 설정 파일에 비밀번호를 적지 않아요.
- `mysql:8.4`는 **운영에서 쓰는 버전으로** 바꾸세요.
- 표는 Hibernate가 아니라 Flyway가 만들어요. 그래야 이관 파일까지 함께 시험해요([[#^jpa-30|30장]]).

Docker가 필요하고, 켜는 데 몇 초에서 몇십 초가 걸려요. 여러 시험이 상자 하나를 함께 쓰게 하면 한 번만 기다려요.

#### 진짜로 커밋하는 시험은 뒷정리를 직접 해요

되돌리지 않으니 앞 시험의 데이터가 다음 시험에 남아요. 이 교재의 실습은 **시작할 때** 정해진 데이터로 되돌려요.

**코드: 시작할 때 맞추고, JDBC로 확인하기**

```java src=LabTest#reset-and-read
@BeforeEach
void resetData() { LabData.reset(jdbc); }

/** 새 트랜잭션에서 JDBC로 직접 읽은 이름이에요. 영속성 컨텍스트를 거치지 않아요. */
protected String committedName(String tenant, String station) {
    return SqlTrace.verify(() -> tx.execute(status -> jdbc.queryForObject(
            "select name_ko from station "
                    + "where tenant_id = ? and station_id = ?",
            String.class, tenant, station)));
}
```

끝날 때 지우는 것보다 시작할 때 맞추는 쪽이 안전해요. 시험이 중간에 죽으면 끝나는 코드가 실행되지 않을 수 있고, 실패한 뒤의 데이터도 들여다볼 수 있으니까요. 대신 같은 DB를 쓰는 시험을 **동시에 돌리면** 서로의 데이터를 지워요. 동시에 돌리려면 DB나 스키마를 나눠요.

확인을 **JDBC로** 하는 데도 이유가 있어요. 저장도 확인도 Hibernate가 하면, 매핑이 양쪽에서 똑같이 틀렸을 때 서로 맞아 버려요.

> [!note]- 더 깊이: 모든 실험이 물려받는 준비 클래스
> ```java src=LabTest
> /**
>  * 모든 실험의 공통 준비예요. 클래스에 @Transactional을 일부러 붙이지 않았어요.
>  * 테스트가 바깥 트랜잭션을 열어 버리면 "커밋된 뒤"를 확인할 수 없기 때문이에요.
>  */
> @SpringBootTest
> @Import(SpyConfig.class)
> public abstract class LabTest {
> 
>     // 현재 트랜잭션의 EntityManager로 연결해 주는 공유 프록시
>     @Autowired protected EntityManager em;
>     @Autowired protected EntityManagerFactory emf;
>     @Autowired protected TransactionTemplate tx;
>     @Autowired protected JdbcTemplate jdbc;
> 
>     @DynamicPropertySource
>     static void database(DynamicPropertyRegistry registry) {
>         LabDb.register(registry, "pebble_core");
>     }
> 
>     @BeforeEach
>     void resetData() { LabData.reset(jdbc); }
> 
>     /** 새 트랜잭션에서 JDBC로 직접 읽은 이름이에요. 영속성 컨텍스트를 거치지 않아요. */
>     protected String committedName(String tenant, String station) {
>         return SqlTrace.verify(() -> tx.execute(status -> jdbc.queryForObject(
>                 "select name_ko from station "
>                         + "where tenant_id = ? and station_id = ?",
>                 String.class, tenant, station)));
>     }
> }
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 가짜 저장소에 `verify(…).save(any())`로 저장을 확인해요 | 메서드가 불렸다는 것만 증명해요. 관리 중인 엔티티는 `save` 없이도 저장되니 맞는 코드가 빨강이 되기도 해요 | 커밋한 뒤 표를 읽어요 |
| 모든 테스트 클래스에 `@Transactional`을 붙여요 | 서비스가 빠뜨린 트랜잭션을 영영 못 잡아요 | 서비스 시험에서는 떼요 |
| 결과만 보고 SQL이 몇 번 나갔는지는 안 봐요 | N+1은 결과가 맞아요 | 목록 조회에는 `SELECT`의 수도 함께 확인해요([[#^jpa-21\|21장]]) |
| 실패를 본 적 없는 시험을 믿어요 | 무엇을 잡는지 확인한 적이 없어요 | 구현을 한 줄 망가뜨려 **빨강이 되는지** 먼저 봐요 |

#### 더 나은 선택

하나만 고르지 말고, 확인할 것에 맞는 **가장 가벼운 시험**을 골라요. 아래로 갈수록 빠르고, 위로 갈수록 많이 증명해요.

| 확인할 것 | 시험 | 많이 쓸까? |
|---|---|---|
| 경쟁, 재전송 | 연결 두 개로 순서를 정한 시험([[#^jpa-34\|34장]]) | 돈과 재고가 걸린 곳에 |
| 저장, 트랜잭션 경계, 다른 행 | 실제 DB + 진짜 커밋 + 새 트랜잭션에서 읽기 | 쓰기 업무마다 하나씩은 꼭 |
| 매핑, 쿼리 메서드, 제약 | `@DataJpaTest` + 실제 DB + `flush`·`clear` | 엔티티와 쿼리마다 |
| 요금 계산, 상태 규칙 | Spring 없이 객체만 만드는 단위 테스트 | 규칙의 경우의 수만큼 많이 |

H2는 화면의 모양처럼 DB마다 다른 규칙이 상관없는 시험에는 쓸 수 있어요. 저장이 맞는지를 판단하는 시험에는 운영과 같은 DB를 써요.

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 이름을 바꾸는 서비스에 `@Transactional(readOnly = true)`를 붙이고, 되돌림 + 비우기 시험과 진짜 커밋 시험으로 확인해 보세요. 무엇이 초록이고 무엇이 빨강일까요? 이유는 무엇일까요? [[#^ex-31|연습문제 31]] · [[#^sol-31|해설 31]]

**면접 질문**: "테스트에 `@Transactional`을 붙이면 어떤 점이 편하고, 무엇을 놓치나요?"
- 꼬리 질문: `flush`, `clear`, 커밋 뒤에 다시 읽기는 각각 무엇을 확인하나요?
- 꼬리 질문: H2로 통과한 테스트를 어디까지 믿을 수 있나요?
- 답과 채점 기준: [[#^iv-31|면접 질문 31]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 같은 영속성 컨텍스트에서 다시 찾으면 1차 캐시의 객체가 나와서, SQL이 나가지 않아도 시험이 통과해요.
2. 테스트의 `@Transactional`은 서비스에 빠진 트랜잭션을 대신해 주므로, 쓰기 서비스는 트랜잭션을 열지 않은 시험에서 커밋까지 확인해요.
3. 제약, 문자 비교, 잠금은 DB마다 달라서 운영과 같은 종류와 버전의 DB로 확인해요.

**다음 장으로 넘어갈 기준**: 지금 가진 테스트 하나를 골라, 구현에서 `@Transactional`을 지웠을 때 빨강이 되는지 확인했으면 돼요.

#### 출처

- 테스트의 트랜잭션과 거짓 통과: [Spring Framework 7.0 Transaction Management in Tests](https://docs.spring.io/spring-framework/reference/7.0/testing/testcontext-framework/tx.html#testcontext-tx-false-positives), [기본으로 되돌리는 동작](https://docs.spring.io/spring-framework/reference/7.0/testing/testcontext-framework/tx.html#testcontext-tx-rollback-and-commit-behavior)
- `@DataJpaTest`: [Spring Boot 4.1 Auto-configured Data JPA Tests](https://docs.spring.io/spring-boot/4.1/reference/testing/spring-boot-applications.html#testing.spring-boot-applications.autoconfigured-spring-data-jpa)
- Testcontainers 연결: [Spring Boot 4.1 Testcontainers](https://docs.spring.io/spring-boot/4.1/reference/testing/testcontainers.html)
- 직접 실행: `Ch31TestStylesTest` 2개, `Ch31DataJpaTest` 2개, `Ch31H2Test` 1개를 두 DB에서 실행했어요. `Ch31ContainerTest` 1개는 Testcontainers가 켠 MySQL 8.4에서 실행했어요

---

---

## 9부. 돌멩이 서비스 통합 실전 ^top-9



> [!abstract] 9부에서 할 수 있게 되는 일
> 지금까지 배운 것을 한 서비스에 모아요. 매출을 두 방법으로 계산해 서로 맞춰 보고, 10만 건에서 목록 조회의 속도를 재고, 마지막 자전거와 중복 결제를 두 연결로 일부러 부딪혀 봐요. 끝으로 어디까지 JPA에 맡길지 한 장의 표로 정해요.
>
> 먼저 알아야 할 것: [[#^jpa-21|21장]]의 N+1, [[#^jpa-26|26장]]의 잠금, [[#^jpa-31|31장]]의 시험 방법

| 장 | 질문 | 끝나면 할 수 있는 일 |
|---|---|---|
| [[#^jpa-32\|32장]] | 매출 통계의 2,500원을 ORM으로도 증명할 수 있을까? | 통계를 두 방법으로 구하고 틀린 합계를 찾아내요 |
| [[#^jpa-33\|33장]] | 조회 API를 빠르게 만들면서 결과를 지켰을까? | 같은 결과인지 먼저 보고 속도를 재요 |
| [[#^jpa-34\|34장]] | 응답을 못 받아 다시 누른 대여 버튼은 안전할까? | 두 요청의 순서를 정해 실패까지 확인해요 |
| [[#^jpa-35\|35장]] | 이 기능에 JPA를 어디까지 적용할까? | 쓰기, 조회, 통계마다 도구를 골라요 |

---

### 32장. 매출 통계의 2,500원을 ORM으로도 증명할 수 있을까? ^jpa-32

#### 먼저 답부터

**네. 서로 다른 두 방법으로 계산해서 모든 칸이 같고, 손으로 구한 답과도 같으면 믿을 수 있어요.**

![[jpa-32-1_대여마다_한_줄로_줄여요.svg]]

- 표를 붙이면 같은 요금이 여러 번 나올 수 있어요. **붙이기 전에 대여마다 한 줄로** 줄여요.
- 두 방법의 답이 같다는 것만으로는 부족해요. **손으로 정한 답**과도 맞아야 해요.
- 합계 하나가 아니라 **줄마다, 칸마다** 견줘요. 실적이 0인 대여소도 한 줄이에요.

#### 어떤 일이 있었나요

> 화요일 아침 회의예요. 관리 화면의 어제 매출은 3,500원인데, 정산팀이 센 금액은 2,500원이에요. 화면을 만든 사람은 "대여에 결제를 붙여서 더했어요"라고 해요. 오류는 없었어요. 어느 쪽이 맞을까요?

통계가 틀리면 예외가 나지 않고 **그럴듯한 숫자**가 나와요. 이 장을 마치면 통계 하나를 ORM과 SQL로 각각 구하고, 틀린 합계가 어디서 틀렸는지 짚고, 운영에 쓸 방법을 이유와 함께 고를 수 있어요.

먼저 알면 좋은 것: [[#^jpa-18|18장]]의 조인과 행 증가, [[#^jpa-11|11장]]의 한국 날짜와 UTC

#### 눈으로 따라가기: 조회 셋을 자바에서 합쳐 2,500원을 만들어요

![[jpa-32-2_조회_셋이_받은_줄.svg]]

한국 날짜 2026년 5월 18일에 **시작해서 반납한** A 지역의 대여를 세어요. R02는 600원과 400원으로 나눠 냈지만, DB가 먼저 1,000원 한 줄로 더해 줘서 자바에서도 한 번만 나와요.

**코드: 낸 돈을 대여마다 한 줄로 줄이는 조회**

```java src=StatsQueries#paid
/** 한 줄 = 성공한 결제가 있는 대여 한 건. 여러 번 냈어도 DB가 먼저 더해요. */
public List<Paid> paidByRental(String tenantId, Period period) {
    return em.createQuery("""
            select new pebble.stats.StatsQueries$Paid(
                       r.id, sum(p.amountKrw))
            from PaymentAttempt p join p.rental r
            where r.id.tenantId = :tenantId and r.rideState = CLOSED
              and r.startedUtc >= :from and r.startedUtc < :until
              and p.payState = CAPTURED
            group by r.id""", Paid.class)
            .setParameter("tenantId", tenantId)
            .setParameter("from", period.from())
            .setParameter("until", period.until())
            .getResultList();
}
```

**정확히 말하면** 여기서 매출은 "그날 **시작한** 대여의 요금과, 그 대여에 성공한 결제"예요. "그날 **결제된** 돈"과는 다른 숫자라서, 계산보다 이 문장을 먼저 정해야 해요. 구간은 UTC로 `15:00 이상, 다음 날 15:00 미만`이에요.

> [!note]- 더 깊이: 조회 셋과, 자바에서 합치는 코드 전체
> R05는 0원이라 낸 적이 없어서 낸 돈의 조회에 줄이 없어요. 그 자리는 `getOrDefault`가 0원으로 채워요.
>
> ```java src=StatsQueries#queries
> /** 한 줄 = 대여소 한 곳. 실적이 없어도 나와요. */
> public List<StationName> stations(String tenantId) {
>     return em.createQuery("""
>             select new pebble.stats.StatsQueries$StationName(
>                        s.id.stationId, s.nameKo)
>             from Station s where s.id.tenantId = :tenantId
>             order by s.id.stationId""", StationName.class)
>             .setParameter("tenantId", tenantId)
>             .getResultList();
> }
> 
> /** 한 줄 = 반납한 대여 한 건. 요금은 여기에서 한 번만 나와요. */
> public List<ClosedRental> closedRentals(String tenantId, Period period) {
>     return em.createQuery("""
>             select new pebble.stats.StatsQueries$ClosedRental(
>                        r.id, r.stationId, r.riderId, r.feeKrw)
>             from Rental r
>             where r.id.tenantId = :tenantId and r.rideState = CLOSED
>               and r.startedUtc >= :from and r.startedUtc < :until
>             order by r.id.rentalId""", ClosedRental.class)
>             .setParameter("tenantId", tenantId)
>             .setParameter("from", period.from())
>             .setParameter("until", period.until())
>             .getResultList();
> }
> 
> /** 한 줄 = 성공한 결제가 있는 대여 한 건. 여러 번 냈어도 DB가 먼저 더해요. */
> public List<Paid> paidByRental(String tenantId, Period period) {
>     return em.createQuery("""
>             select new pebble.stats.StatsQueries$Paid(
>                        r.id, sum(p.amountKrw))
>             from PaymentAttempt p join p.rental r
>             where r.id.tenantId = :tenantId and r.rideState = CLOSED
>               and r.startedUtc >= :from and r.startedUtc < :until
>               and p.payState = CAPTURED
>             group by r.id""", Paid.class)
>             .setParameter("tenantId", tenantId)
>             .setParameter("from", period.from())
>             .setParameter("until", period.until())
>             .getResultList();
> }
> ```
>
> **합치는 코드**
>
> ```java src=DtoStationStats#report
> @Override
> @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
> public Report report(String tenantId, Period period) {
>     return combine(queries.stations(tenantId),
>             queries.closedRentals(tenantId, period),
>             queries.paidByRental(tenantId, period));
> }
> 
> public static Report combine(List<StationName> stations,
>                              List<ClosedRental> rentals, List<Paid> paid) {
>     Map<RentalId, Long> paidOf = paid.stream()
>             .collect(Collectors.toMap(Paid::rentalId, Paid::amountKrw));
>     Map<String, List<ClosedRental>> byStation = rentals.stream()
>             .collect(Collectors.groupingBy(ClosedRental::stationId));
>     List<StationDay> rows = stations.stream()     // 대여소가 기준이라 0건도 남아요
>             .map(s -> sum(s.stationId(), s.name(),
>                     byStation.getOrDefault(s.stationId(), List.of()), paidOf))
>             .toList();
>     // 합계의 이용자는 대여소별 수를 더하지 않고 처음부터 다시 세요
>     return new Report(rows, sum(null, "합계", rentals, paidOf));
> }
> 
> private static StationDay sum(String id, String name,
>                               Collection<ClosedRental> rentals,
>                               Map<RentalId, Long> paidOf) {
>     Set<String> riders = new HashSet<>();
>     long billed = 0;
>     long paid = 0;
>     for (ClosedRental r : rentals) {
>         riders.add(r.riderId());
>         billed += r.feeKrw();
>         paid += paidOf.getOrDefault(r.id(), 0L);   // 낸 적이 없으면 0원
>     }
>     return new StationDay(id, name, rentals.size(), riders.size(),
>             billed, paid);
> }
> ```

> [!quote]- 실행 기록 원본: SQL 3개, 바인딩 값, 읽은 행
> ```text out=32-dto-sql
>  1  select s1_0.station_id,s1_0.name_ko
>       from station s1_0
>       where s1_0.tenant_id=?
>       order by s1_0.station_id
>       바인딩 A  → 읽은 행 4
>  2  select r1_0.rental_id,r1_0.tenant_id,r1_0.station_id,r1_0.rider_id,r1_0.fee_krw
>       from rental r1_0
>       where r1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.rental_id
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 4
>  3  select r1_0.rental_id,r1_0.tenant_id,sum(pa1_0.amount_krw)
>       from payment_attempt pa1_0
>       join rental r1_0 on r1_0.rental_id=pa1_0.rental_id and r1_0.tenant_id=pa1_0.tenant_id
>       where pa1_0.tenant_id=? and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<? and pa1_0.pay_state='CAPTURED'
>       group by r1_0.rental_id,r1_0.tenant_id
>       바인딩 A | 2026-05-17T15:00:00Z | 2026-05-18T15:00:00Z  → 읽은 행 3
>  4  [commit]
> ```

##### 실행 직전: 네 대여소와 합계를 적어 보세요

| 대여 | 대여소 | 이용자 | 요금 | 성공한 결제 |
|---|---|---|---|---|
| R02 | 가람역 | U1 | 1,000 | 600 + 400 |
| R03 | 가람역 | U2 | 1,000 | 1,000 |
| R04 | 도서관 | U1 | 500 | 200 |
| R05 | 도서관 | U3 | 0 | 없음 |

시청과 공원에는 대여가 없었어요. **합계의 이용자는 몇 명일까요?**

##### 실행 직후: 손으로 구한 답과 다섯 줄이 모두 같았어요

```text out=32-answer
S1 가람역: 대여 2, 이용자 2, 청구 2,000, 성공 2,000, 미수 0
S2 도서관: 대여 2, 이용자 2, 청구 500, 성공 200, 미수 300
S3 시청: 대여 0, 이용자 0, 청구 0, 성공 0, 미수 0
S4 공원: 대여 0, 이용자 0, 청구 0, 성공 0, 미수 0
합계: 대여 4, 이용자 3, 청구 2,500, 성공 2,200, 미수 300
```

이용자는 4명이 아니라 3명이고, 시청과 공원도 0으로 남았어요.

#### DB에서 먼저 더하면 다섯 줄만 받아요

![[jpa-32-3_두_방법은_더하는_자리가_달라요.svg]]

같은 생각을 SQL 하나에 담을 수도 있어요. SQL의 `with`는 **중간 결과에 이름을 붙이는 문법**이에요. 줄여 둔 결과에 `target`과 `paid`라는 이름을 붙인 다음, 그 둘을 붙여서 더해요.

**코드: 붙이기 전에 줄이는 두 중간 결과**

```java src=SqlStationStats#reduce
/** 붙이기 전에 줄여요. 두 임시 결과 모두 대여 하나가 한 줄이에요. */
private static final String TARGET_AND_PAID = """
        with target as (                       -- 한 줄 = 반납한 대여
          select rental_id, station_id, rider_id, fee_krw
          from rental
          where tenant_id = :tenant and ride_state = 'CLOSED'
            and started_utc >= :from and started_utc < :until
        ), paid as (                           -- 한 줄 = 결제가 성공한 대여
          select p.rental_id, sum(p.amount_krw) as amount
          from payment_attempt p
          join target t on t.rental_id = p.rental_id
          where p.tenant_id = :tenant and p.pay_state = 'CAPTURED'
          group by p.rental_id
        )
        """;
```

**정확히 말하면** 이 방법은 JPA를 거치지 않고 Spring의 `JdbcClient`로 SQL을 보내요. 그래서 JPA가 해 주던 일을 직접 챙겨야 해요.

| JPA가 해 주던 일 | SQL에서 직접 한 일 |
|---|---|
| `Instant`를 UTC 열에 맞게 바꾸기 | 물음표에 넣기 전에 UTC 시각으로 바꿨어요 |
| 상태를 `CLOSED`로 비교하기 | 열에 저장된 글자 `'CLOSED'`를 썼어요 |
| 조회 전에 변경을 먼저 내보내기(flush) | 없어요. 아직 안 나간 변경은 보이지 않으니, 조회만 하는 트랜잭션에서 불러요 |

> [!note]- 더 깊이: 대여소별 줄과 합계 줄을 만드는 나머지 SQL
> `from station`에서 시작해 `left join`으로 붙여서 0건인 대여소가 남아요. 합계 줄은 대여소별 줄을 더하지 않고 `target`에서 처음부터 다시 세요.
>
> ```java src=SqlStationStats#sum
> private static final String REPORT = TARGET_AND_PAID + """
>         select 0 as is_total, s.station_id, s.name_ko as name,
>                count(t.rental_id) as rentals,
>                count(distinct t.rider_id) as riders,
>                coalesce(sum(t.fee_krw), 0) as billed_krw,
>                coalesce(sum(p.amount), 0) as paid_krw
>         from station s
>         left join target t on t.station_id = s.station_id
>         left join paid p on p.rental_id = t.rental_id
>         where s.tenant_id = :tenant
>         group by s.station_id, s.name_ko
>         union all
>         select 1, null, '합계', count(*), count(distinct t.rider_id),
>                coalesce(sum(t.fee_krw), 0), coalesce(sum(p.amount), 0)
>         from target t
>         left join paid p on p.rental_id = t.rental_id
>         order by is_total, station_id
>         """;
> ```
>
> **결과를 받는 코드**
>
> ```java src=SqlStationStats#report
> @Override
> @Transactional(readOnly = true)
> public Report report(String tenantId, Period period) {
>     List<StationDay> rows = jdbc.sql(REPORT)
>             .param("tenant", tenantId)
>             .param("from", utc(period.from()))
>             .param("until", utc(period.until()))
>             .query(StationDay.class)  // 열 이름과 record의 이름을 맞춰요
>             .list();
>     return new Report(rows.subList(0, rows.size() - 1), rows.getLast());
> }
> 
> /** 열에 UTC를 적어 둔 약속을 여기서도 직접 지켜요. JPA의 시각 변환을 거치지 않으니까요. */
> private static LocalDateTime utc(java.time.Instant instant) {
>     return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
> }
> ```

> [!quote]- 실행 기록 원본: 두 방법이 받은 줄, DB에서 합치는 SQL
> ```text out=32-cost
> dto: SQL 3번, 받은 줄 [4, 4, 3] = 11
> sql: SQL 1번, 받은 줄 [5] = 5
> ```
>
> **실제로 나간 SQL**
>
> ```text out=32-sql-sql
>  1  with target as ( -- 한 줄 = 반납한 대여 select rental_id, station_id, rider_id, fee_krw
>       from rental
>       where tenant_id = ? and ride_state = 'CLOSED' and started_utc >= ? and started_utc < ? ), paid as ( -- 한 줄 = 결제가 성공한 대여 select p.rental_id, sum(p.amount_krw) as amount
>       from payment_attempt p
>       join target t on t.rental_id = p.rental_id
>       where p.tenant_id = ? and p.pay_state = 'CAPTURED'
>       group by p.rental_id ) select 0 as is_total, s.station_id, s.name_ko as name, count(t.rental_id) as rentals, count(distinct t.rider_id) as riders, coalesce(sum(t.fee_krw), 0) as billed_krw, coalesce(sum(p.amount), 0) as paid_krw
>       from station s
>       left join target t on t.station_id = s.station_id
>       left join paid p on p.rental_id = t.rental_id
>       where s.tenant_id = ?
>       group by s.station_id, s.name_ko
>       union all select 1, null, '합계', count(*), count(distinct t.rider_id), coalesce(sum(t.fee_krw), 0), coalesce(sum(p.amount), 0)
>       from target t
>       left join paid p on p.rental_id = t.rental_id
>       order by is_total, station_id
>       바인딩 A | 2026-05-17T15:00 | 2026-05-18T15:00 | A | A  → 읽은 행 5
>  2  [commit]
> ```

#### 두 방법이 같아도 둘 다 틀릴 수 있어요

한 사람이 두 방법을 모두 만들면 같은 착각을 두 번 할 수 있어요. 그래서 **일부러 틀린 계산**을 만들었어요. 굵은 숫자가 맞는 답과 다른 칸이에요.

| 계산 방법 | 대여 | 이용자 | 청구 | 성공 | 미수 |
|---|---|---|---|---|---|
| **맞는 답** | 4 | 3 | 2,500 | 2,200 | 300 |
| 붙인 다음 바로 더함 (회의의 3,500원) | **5** | 3 | **3,500** | 2,200 | **1,300** |
| 요금에 `distinct` | 4 | 3 | **1,500** | 2,200 | **-700** |
| 결제에 지역을 안 씀 | 4 | 3 | 2,500 | **10,200** | **-7,700** |
| 실패한 결제도 더함 | 4 | 3 | 2,500 | **3,200** | **-700** |
| UTC 날짜로 자름 | 4 | 3 | **2,200** | **1,200** | **1,000** |
| 결제 없는 대여를 버림 | **3** | **2** | 2,500 | 2,200 | 300 |
| 대여소별 이용자를 더함 | 4 | **4** | 2,500 | 2,200 | 300 |
| 대여소를 안쪽 조인 | 4 | 3 | 2,500 | 2,200 | 300 |

돈만 맞춰 보면 아래의 셋을 놓쳐요. 대여소를 안쪽 조인으로 붙인 계산은 합계가 다 맞지만, 0건인 두 곳이 사라져 대여소가 4줄이 아니라 2줄이에요.

"요금에 distinct"는 흔한 처방이지만 답이 아니에요. `sum(distinct 요금)`은 같은 **대여**가 아니라 같은 **금액**을 한 번만 더해요. R02와 R03이 똑같이 1,000원이라 하나가 사라졌어요.

그래서 확인은 세 겹으로 했어요.

![[jpa-32-6_세_길로_구한_답.svg]]

검산용 SQL은 표를 붙이지 않고 **칸마다 따로** 세요. 붙여서 늘어나는 실수를 할 수 없는 길이에요. 느려서 운영에는 못 써도, 작은 데이터의 답을 확인하기에는 좋아요.

**정확히 말하면** 데이터 한 벌에서 맞았다고 끝이 아니에요. 답이 그대로여야 하는 변화와 달라져야 하는 변화를 넣었고, 여섯 경우 모두 두 방법의 답이 같았어요.

| 바꾼 것 | 청구 · 성공 · 미수 | 무엇을 확인하나 |
|---|---|---|
| 실패한 결제 500원을 더함 | 2,500 · 2,200 · 300 | 실패는 낸 돈이 아니에요 |
| R03을 250원씩 네 번에 나눠 냄 | 2,500 · 2,200 · 300 | 나눠 내도 요금은 한 번이에요 |
| B 지역에 같은 번호 `R02`의 결제를 더함 | 2,500 · 2,200 · 300 | 지역이 다르면 다른 대여예요 |
| 네 대여의 요금을 모두 1,000원으로 | 4,000 · 2,200 · 1,800 | 같은 금액도 따로 더해요 |
| 아무도 안 탄 날 | 0 · 0 · 0, 대여소 4줄 | 0건도 답이에요 |
| B 지역을 조회 | 8,000 · 8,000 · 0 | A의 숫자가 섞이지 않아요 |

> [!note]- 더 깊이: 칸마다 따로 세는 검산용 SQL
> ```java src=Ch32StatsTest#independent
> /** 검산용 SQL이에요. 조인을 쓰지 않고 칸마다 따로 세서, 두 구현과 다른 길로 가요. */
> static final String CHECK = """
>         select s.station_id,
>           (select count(*)
>             from rental r where %1$s) as rentals,
>           (select count(distinct r.rider_id)
>             from rental r where %1$s) as riders,
>           (select coalesce(sum(r.fee_krw), 0)
>             from rental r where %1$s) as billed,
>           (select coalesce(sum(p.amount_krw), 0) from payment_attempt p
>             where p.tenant_id = 'A' and p.pay_state = 'CAPTURED'
>               and exists (select 1 from rental r
>                           where r.rental_id = p.rental_id and %1$s)) as paid
>         from station s where s.tenant_id = 'A' order by s.station_id
>         """.formatted("""
>         r.tenant_id = 'A' and r.station_id = s.station_id
>                 and r.ride_state = 'CLOSED'
>                 and r.started_utc >= '2026-05-17 15:00:00'
>                 and r.started_utc < '2026-05-18 15:00:00'""");
> ```

> [!note]- 더 깊이: 붙인 다섯 행을 그대로 검산하는 도구 JoinCheck
> 실습에는 순수 자바로 만든 검산기 `JoinCheck`가 있어요. 대여와 결제를 붙인 다섯 행을 받아, 대여는 대여 번호로, 결제는 결제 번호로 한 번씩만 더해요. 결과는 `[행, 대여, 이용자, 청구, 성공, 미수]` 순서예요.
>
> 더 중요한 일은 **이상한 입력을 거절하는 것**이에요. 같은 결제가 두 번 들어왔을 때 조용히 더하거나 빼면, 앞 단계의 잘못을 숨기게 돼요.
>
> ```text out=32-joincheck
> DB의 다섯 행: [5, 4, 3, 2500, 2200, 300]
> 같은 결제가 두 번: 거절 - duplicate payment
> 같은 대여에 다른 요금: 거절 - conflicting bill
> 다른 지역의 행: 거절 - unexpected tenant
> ```
>
> **다섯 행을 만드는 SQL**
>
> ```java src=Ch32StatsTest#five-rows
> String fiveRows = """
>         select r.tenant_id, r.rental_id, r.rider_id, r.fee_krw,
>                p.attempt_id, p.amount_krw
>         from rental r
>         left join payment_attempt p
>           on p.tenant_id = r.tenant_id and p.rental_id = r.rental_id
>          and p.pay_state = 'CAPTURED'
>         where r.tenant_id = 'A' and r.ride_state = 'CLOSED'
>           and r.started_utc >= '2026-05-17 15:00:00'
>           and r.started_utc <  '2026-05-18 15:00:00'
>         order by r.rental_id, p.attempt_id""";
> ```

> [!quote]- 실행 기록 원본: 틀린 계산과 바꾼 데이터
> ```text out=32-wrong
> 맞는 답 | 4 | 3 | 2,500 | 2,200 | 300
> 붙인 다음 바로 더함 | 5 | 3 | 3,500 | 2,200 | 1,300
> 요금에 distinct | 4 | 3 | 1,500 | 2,200 | -700
> 결제에 지역을 안 씀 | 4 | 3 | 2,500 | 10,200 | -7,700
> 실패한 결제도 더함 | 4 | 3 | 2,500 | 3,200 | -700
> 결제 없는 대여를 버림 | 3 | 2 | 2,500 | 2,200 | 300
> UTC 날짜로 자름 | 4 | 3 | 2,200 | 1,200 | 1,000
> 대여소별 이용자를 더함 | 4 | 4 | 2,500 | 2,200 | 300
> 대여소를 join으로 붙임: 합계는 맞고 대여소가 2줄 (맞는 답은 4줄)
> ```
>
> **데이터를 바꿨을 때의 합계**
>
> ```text out=32-counter
> 실패만 한 결제 → 합계: 대여 4, 이용자 3, 청구 2,500, 성공 2,200, 미수 300
> 한 대여를 네 번에 나눠 냄 → 합계: 대여 4, 이용자 3, 청구 2,500, 성공 2,200, 미수 300
> B 지역에 같은 번호의 결제를 더함 → 합계: 대여 4, 이용자 3, 청구 2,500, 성공 2,200, 미수 300
> 요금이 모두 같음 → 합계: 대여 4, 이용자 3, 청구 4,000, 성공 2,200, 미수 1,800
> 아무도 안 탄 날 → 대여소 4줄, 합계: 대여 0, 이용자 0, 청구 0, 성공 0, 미수 0
> B 지역 → 합계: 대여 1, 이용자 1, 청구 8,000, 성공 8,000, 미수 0
> ```

#### 사람 수는 줄끼리 더하면 안 돼요

![[jpa-32-4_이용자_수는_더하면_안_돼요.svg]]

돈은 대여소별로 더해도 돼요. 대여 하나가 대여소 하나에만 속하니까요. 사람은 두 대여소에서 탈 수 있어요. 그래서 자바에서는 합계용 `Set`을 새로 만들었고, SQL에서는 합계 줄에 `count(distinct rider_id)`를 다시 썼어요.

**정확히 말하면** 겹치지 않게 나눈 건수와 금액은 더할 수 있지만, **고유한 사람 수, 평균, 중앙값은 더할 수 없어요.** 날마다 센 이용자 수를 30번 더해도 "한 달 동안 이용한 사람 수"가 되지 않아요. 하루치 통계를 저장해 두고 한 달을 보여 주는 화면에서 자주 틀려요.

#### 조회가 셋이면 그 사이에 다른 커밋이 끼어들어요

![[jpa-32-5_조회_사이에_끼어든_커밋.svg]]

그 사이에 R06이 반납되고, R04의 남은 300원도 결제됐어요. 미수 0원은 **어느 순간에도 없었던 숫자**예요.

| 언제의 숫자인가 | 대여 | 청구 | 성공 | 미수 |
|---|---|---|---|---|
| 바뀌기 전 | 4 | 2,500 | 2,200 | 300 |
| `READ COMMITTED`의 보고서 | 4 | 2,500 | **2,500** | **0** |
| `REPEATABLE READ`의 보고서 | 4 | 2,500 | 2,200 | 300 |
| 바뀐 뒤 | 5 | 3,500 | 3,500 | 0 |

**격리 수준**은 트랜잭션이 다른 커밋을 언제부터 볼지 정하는 설정이에요. `REPEATABLE READ`로 올리면 세 조회가 모두 처음 읽은 순간을 봐요.

**정확히 말하면** SQL 하나는 `READ COMMITTED`에서도 자기가 시작한 순간의 데이터만 봐요. 그래서 DB에서 합치는 방법은 기본 설정으로도 섞이지 않아요. 조회를 나눴다면 아래 둘이 모두 필요해요.

- **트랜잭션 하나로 묶기.** 묶지 않으면 조회마다 트랜잭션이 따로라서, 격리 수준을 올려도 소용이 없어요.
- **`@Transactional(isolation = Isolation.REPEATABLE_READ)`를 직접 적기.** MySQL은 기본값이 이미 `REPEATABLE READ`지만 PostgreSQL은 `READ COMMITTED`예요. 적어 두지 않으면 DB를 바꿀 때 조용히 틀려요.

> [!quote]- 실행 기록 원본: 조회 사이에 커밋이 끼어든 결과
> ```text out=32-between
> 바뀌기 전: 합계: 대여 4, 이용자 3, 청구 2,500, 성공 2,200, 미수 300
> READ COMMITTED : 합계: 대여 4, 이용자 3, 청구 2,500, 성공 2,500, 미수 0
> REPEATABLE READ: 합계: 대여 4, 이용자 3, 청구 2,500, 성공 2,200, 미수 300
> 바뀐 뒤:   합계: 대여 5, 이용자 4, 청구 3,500, 성공 3,500, 미수 0
> ```

#### 같은 생각이라도 언어마다 쓸 수 있는 문법이 달라요

"먼저 줄인 결과를 다시 붙이기"를 JPA의 언어로도 쓸 수 있을까요? 언어마다 달라요.

| 언어 | `with`나 `from (서브쿼리)`를 쓸 수 있나요? | 확인한 방법 |
|---|---|---|
| JPQL (JPA 표준) | 없어요. 서브쿼리는 `where`와 `having`에서만 써요 | 명세 4.6.12절 |
| HQL (Hibernate) | 둘 다 있어요 | `with`를 실행해 대여소 네 줄이 같은 것을 봤어요 |
| Querydsl의 `JPAQuery` | `with` 메서드가 없어요 | 7.8 라이브러리의 클래스를 열어 봤어요 |
| Querydsl의 `HibernateQuery` | `with` 메서드가 있어요 | 메서드만 봤고, 실행하지는 않았어요 |
| 네이티브 SQL | DB가 지원하면 모두 돼요 | 앞에서 DB로 합친 SQL이에요 |

표준 JPQL만으로 쓰려고 조회를 셋으로 나눈 거예요. HQL은 조회 하나로 줄지만 Hibernate를 떠날 때, 네이티브 SQL은 DB를 떠날 때 다시 써야 해요.

> [!note]- 더 깊이: HQL의 with로 쓴 같은 통계
> 표 대신 엔티티의 이름을 쓰고, 상태와 시각의 변환은 Hibernate가 해 줘요. 합계 줄은 빼고 대여소별 줄만 구했어요.
>
> ```java src=Ch32StatsTest#hql
> String hql = """
>         with target as (
>           select r.id.rentalId as rentalId, r.stationId as stationId,
>                  r.riderId as riderId, r.feeKrw as fee
>           from Rental r
>           where r.id.tenantId = :tenant and r.rideState = CLOSED
>             and r.startedUtc >= :from and r.startedUtc < :until
>         ), paid as (
>           select p.rentalId as rentalId, sum(p.amountKrw) as amount
>           from PaymentAttempt p
>           where p.id.tenantId = :tenant and p.payState = CAPTURED
>             and p.rentalId in (select t.rentalId from target t)
>           group by p.rentalId
>         )
>         select s.id.stationId, s.nameKo, count(t.rentalId),
>                count(distinct t.riderId),
>                coalesce(sum(t.fee), 0), coalesce(sum(p.amount), 0)
>         from Station s
>         left join target t on t.stationId = s.id.stationId
>         left join paid p on p.rentalId = t.rentalId
>         where s.id.tenantId = :tenant
>         group by s.id.stationId, s.nameKo
>         order by s.id.stationId""";
> ```
>
> **결과**
>
> ```text out=32-hql
> S1 가람역: 대여 2, 이용자 2, 청구 2,000, 성공 2,000, 미수 0
> S2 도서관: 대여 2, 이용자 2, 청구 500, 성공 200, 미수 300
> S3 시청: 대여 0, 이용자 0, 청구 0, 성공 0, 미수 0
> S4 공원: 대여 0, 이용자 0, 청구 0, 성공 0, 미수 0
> SQL 1번
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 엔티티를 모두 읽어 자바에서 더해요 | 대여마다 결제를 읽으러 가서 SQL이 대여 수만큼 나가요. 하루 1,000건이면 객체 수천 개로 숫자 몇 줄을 만들어요 | 필요한 값만 DTO로 읽거나 DB에서 더해요 |
| 합계가 안 맞으면 `distinct`를 붙여 봐요 | 숫자가 우연히 맞을 수도 있어서 더 위험해요 | "지금 한 줄이 대여인가, 결제인가?"에 먼저 답해요 |
| 지역 조건을 한쪽 표에만 써요 | 결제를 대여 번호로만 붙이면 B 지역의 `R02`에 낸 8,000원이 따라와 성공이 10,200원이 돼요 | `tenant_id`와 `rental_id`를 함께 써서 붙여요 |
| 시험의 기대값을 같은 메서드로 구해요 | `report()`를 `report()`로 확인하면 언제나 초록이에요 | 사람이 정한 숫자를 적어요 |

#### 더 나은 선택

돌멩이 서비스는 **DB에서 합치는 방법을 운영용으로** 골랐어요. 조회가 하나라 섞이지 않고, 앱이 받는 줄이 대여 수와 상관없이 일정하기 때문이에요. 자바에서 합치는 방법은 시험에서 답을 맞춰 보는 짝으로 남겼어요.

| | 자바에서 합치기 | DB에서 합치기 |
|---|---|---|
| SQL과 받은 줄 | 3번, 11줄 | 1번, 5줄 |
| 만드는 객체 | 대여와 결제 수만큼 늘어요 | 대여소 수만큼이에요 |
| 규칙을 바꾸기 | 자바라서 나눠서 시험하기 쉬워요 | SQL 한 덩어리를 읽어야 해요 |
| 열 이름이 바뀌면 | 매핑 한 곳만 고쳐요 | 매핑과 함께 SQL도 찾아서 고쳐요 |
| 조심할 것 | `REPEATABLE READ`와 메모리 | DB마다 다른 문법, 시각 변환 |
| 언제 좋을까 | 건수가 적고 계산이 복잡할 때 | 건수가 많고 더하기만 할 때 |

DB에서 합친다고 언제나 **빠른 것은 아니에요.** 10만 건에서는 걸린 시간이 비슷하거나 더 길기도 했고, 앱의 메모리만 크게 줄었어요([[#^jpa-33|33장]]).

하루치 합계를 미리 저장하는 **집계 표**는 이 조회가 정말 느려진 다음에 만들어요. 그때부터는 원본이 바뀔 때 집계도 고치고, 둘이 어긋났는지 확인하는 일이 새로 생겨요.

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 정산팀이 "그날 **결제된** 금액"을 달라고 해요. 지금 표만으로 구할 수 있을까요? 무엇이 더 필요하고, 숫자는 어떻게 달라질까요? [[#^ex-32|연습문제 32]] · [[#^sol-32|해설 32]]

**면접 질문**: "대여와 결제를 조인해서 매출을 구했더니 금액이 부풀었어요. 왜 그렇고 어떻게 고치나요?"
- 꼬리 질문: `sum(distinct 금액)`으로 고치면 안 되는 이유는 무엇인가요?
- 꼬리 질문: 통계를 여러 번 나눠 조회할 때 격리 수준을 왜 생각해야 하나요?
- 답과 채점 기준: [[#^iv-32|면접 질문 32]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 1:N 조인은 부모 행을 자식 수만큼 늘리므로, 자식을 부모 키로 먼저 집계한 다음 조인해요.
2. 서로 다른 두 구현과 손으로 정한 기대값을 줄과 칸마다 비교하고, 실패·분할·0건·다른 지역·같은 금액의 반례를 넣어요.
3. 고유 이용자 수는 부분의 합으로 구할 수 없고, 여러 SQL로 나눈 통계는 `REPEATABLE READ` 같은 한 시점의 읽기가 필요해요.

**다음 장으로 넘어갈 기준**: 틀린 계산 가운데 셋을 골라, 어느 칸이 왜 달라지는지 그림 없이 말할 수 있으면 돼요.

#### 출처

- 서브쿼리를 쓸 수 있는 자리: [Jakarta Persistence 3.2 명세 4.6.12절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5196), 묶어서 더하기: [4.8절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5410)
- HQL의 `with`와 `from`의 서브쿼리: [Hibernate 7.4 사용자 안내서 With clause](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-with-cte), [Derived roots](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-derived-root)
- `JdbcClient`: [Spring Framework 7.0 JdbcClient](https://docs.spring.io/spring-framework/reference/7.0/data-access/jdbc/core.html#jdbc-JdbcClient)
- SQL 하나가 보는 시점과 트랜잭션이 보는 시점: [PostgreSQL 17 트랜잭션 격리](https://www.postgresql.org/docs/17/transaction-iso.html), [MySQL 8.4 Consistent Nonlocking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-consistent-read.html)
- 직접 실행: `Ch32StatsTest` 7개를 MySQL 8.4와 PostgreSQL 17에서 실행했고, 두 DB의 결과가 모두 같았어요. Querydsl의 `with`는 라이브러리의 메서드만 확인했어요

---

### 33장. 조회 API를 빠르게 만들면서 결과를 지켰을까? ^jpa-33

#### 먼저 답부터

**네. 답이 같은지 먼저 확인하고, 한 번에 하나씩만 바꿔서 시간을 쟀어요.**

![[jpa-33-1_같은_500건을_만드는_네_방법.svg]]

- 빨라졌어도 **답이 달라졌다면** 개선이 아니에요. 순서, 빈 쪽, 겹친 줄까지 봐요.
- 조회 방법과 인덱스를 **함께 바꾸면** 무엇이 효과였는지 알 수 없어요.
- 느린 이유는 보통 **DB가 읽은 줄**이나 **SQL의 횟수**에 있어요. 그 둘부터 세요.

#### 어떤 일이 있었나요

> 관리 화면의 "반납한 대여 목록"이 느리다는 신고가 왔어요. 한 사람은 인덱스를 만들고, 다른 사람은 `join fetch`를 붙여 함께 배포했어요. 빨라졌어요. 며칠 뒤 "목록에서 대여가 하나씩 빠져요"라는 신고가 왔어요. 무엇이 빨라지게 했고, 무엇이 빠지게 했을까요?

이 장을 마치면 10만 건에서 조회를 고칠 때 답을 지키면서, 효과가 있던 변경과 없던 변경을 숫자로 가려낼 수 있어요.

먼저 알면 좋은 것: [[#^jpa-21|21장]]의 N+1, [[#^jpa-23|23장]]의 이어 읽기(커서)

#### 눈으로 따라가기: 같은 스무 줄에 SQL이 22번에서 1번까지 달랐어요

![[jpa-33-2_네_방법이_보낸_SQL.svg]]

A 지역 가람역에서 2월 첫 주에 끝난 대여를 최신순으로 보여 주는 화면이에요. 한 줄에는 번호, 시각, 대여소 이름, 요금, 낸 돈이 들어가요. 데이터는 대여 10만 건, 결제 시도 10만 건이에요.

**코드: 화면에 쓸 다섯 값만 묻는 전용 DTO 조회**

```java src=Ways#dto
static List<RentalItem> dto(EntityManager em, Cursor cursor, int size) {
    return query(em, DTO, RentalItem.class, cursor, size).getResultList();
}

private static final String DTO = """
            select new pebble.measure.RentalItem(
                r.id.rentalId, r.startedUtc, s.nameKo, r.feeKrw,
                coalesce((select sum(p.amountKrw) from PaymentAttempt p
                          where p.rental = r and p.payState = CAPTURED), 0L))
            from Rental r join r.station s""";
```

> [!note]- 더 깊이: 네 방법의 코드와, 10만 건을 만드는 규칙
> ```java src=Ways#ways
> static List<RentalItem> lazy(EntityManager em, Cursor cursor, int size) {
>     return query(em, "select r from Rental r", Rental.class, cursor, size)
>             // 한 건마다 결제를 읽어요
>             .getResultStream().map(Ways::item).toList();
> }
> 
> static List<RentalItem> batch(EntityManager em, Cursor cursor, int size) {
>     em.unwrap(Session.class).setFetchBatchSize(100);      // 결제를 모아 읽어요
>     return query(em, "select r from Rental r join fetch r.station",
>             Rental.class, cursor, size)
>             .getResultList().stream().map(Ways::item).toList();
> }
> 
> static List<RentalItem> idsFirst(EntityManager em, Cursor cursor, int size) {
>     List<RentalId> ids = query(em, "select r.id from Rental r",
>             RentalId.class, cursor, size).getResultList();
>     if (ids.isEmpty()) return List.of();
>     Map<RentalId, Rental> found = em.createQuery("""
>             select r from Rental r join fetch r.station
>             left join fetch r.attempts where r.id in :ids""", Rental.class)
>             .setParameter("ids", ids).getResultStream()
>             .collect(Collectors.toMap(Rental::getId, Function.identity()));
>     return ids.stream().map(found::get)      // 번호의 순서대로 다시 놓아요
>             .map(Ways::item).toList();
> }
> 
> static List<RentalItem> dto(EntityManager em, Cursor cursor, int size) {
>     return query(em, DTO, RentalItem.class, cursor, size).getResultList();
> }
> 
> private static final String DTO = """
>             select new pebble.measure.RentalItem(
>                 r.id.rentalId, r.startedUtc, s.nameKo, r.feeKrw,
>                 coalesce((select sum(p.amountKrw) from PaymentAttempt p
>                           where p.rental = r and p.payState = CAPTURED), 0L))
>             from Rental r join r.station s""";
> ```
>
> **난수를 쓰지 않아서 누가 만들어도 같은 10만 건**
>
> ```java src=BigData#rule
> record RentalRow(String tenant, String id, String station, String rider,
>                  LocalDateTime startedUtc, String state, Integer fee) {}
> record AttemptRow(String tenant, String id, String rental, String state,
>         int amount) {}
> 
> static RentalRow rental(int i) {
>     int d = i / 1000;  // 며칠째인지 (0~99)
>     int u = i % 1000;  // 그날의 몇 번째인지
>     boolean open = i % 10 == 0;
>     return new RentalRow(u < 800 ? "A" : "B", "R%06d".formatted(i),
>             u % 100 < 60 ? "S1" : "S2", "U" + i % 997,
>             LocalDateTime.of(2026, 1, 1, 0, 0).plusDays(d).plusSeconds(u / 2 * 120L),
>             open ? "OPEN" : "CLOSED", open ? null : 1000);
> }
> 
> static List<AttemptRow> attempts(int i) {
>     String tenant = i % 1000 < 800 ? "A" : "B";
>     return switch (i % 10) {
>         case 0, 2 -> List.of();                               // 결제한 적 없음
>         case 1 -> List.of(attempt(tenant, i, 1, "FAILED", 1000),
>                           attempt(tenant, i, 2, "CAPTURED", 600),
>                           attempt(tenant, i, 3, "CAPTURED", 400));
>         default -> List.of(attempt(tenant, i, 1, "CAPTURED", 1000));
>     };
> }
> ```

##### 실행 직전: 답이 같은지 무엇으로 확인할까요?

네 방법끼리 비교하면 모두 같이 틀린 경우를 놓쳐요. 그래서 데이터를 만든 **규칙만 보고 자바로 정답 3,024건을 따로 계산**했어요. DB에는 묻지 않았어요. 첫 20건, 첫 500건, 다음 20건, 끝난 뒤의 빈 쪽을 정답과 견주면 어디가 가장 틀리기 쉬울까요?

##### 실행 직후: 답은 모두 같았고, 한 일의 양은 달랐어요

| 500건을 만들 때 | SQL | 받은 줄 | 만든 엔티티 |
|---|---|---|---|
| 지연 로딩 | 502번 | 1,056 | 1,056 |
| 배치 로딩 (100개씩) | 6번 | 1,055 | 1,056 |
| 번호 먼저 | 2번 | 1,110 | 1,056 |
| 전용 DTO | 1번 | 500 | 0 |

번호 먼저 읽는 방법은 번호를 읽을 때 500줄, 상세를 읽을 때 610줄을 받아서 줄이 조금 더 많아요. 대신 SQL은 두 번으로 끝나요.

**정확히 말하면** SQL의 횟수는 JDBC에서 실행한 문장의 수예요. 배치로 묶어 보낸 저장이나, 큰 결과를 나눠 받는 왕복까지 세지는 않아요. 엔티티의 수는 Hibernate의 통계에서 읽었어요. 두 도구가 보는 자리가 달라서 숫자를 서로 바꿔 쓰면 안 돼요.

> [!quote]- 실행 기록 원본: 데이터 검산, 정답과 비교, SQL과 줄의 수
> ```text out=33-data
> 대여 100,000건, 결제 시도 100,000건
> 조건에 맞는 대여 3,024건, 그 결제 시도 3,360건, 왼쪽 조인 3,696행
> 청구 3,024,000원, 성공 2,688,000원, 미수 336,000원
> 첫 20건: R037759 … R037738
> ```
>
> **정답과 비교**
>
> ```text out=33-same
> 지연 로딩: 첫 20건, 첫 500건, 다음 20건, 끝난 뒤가 모두 정답과 같음
> 배치 로딩 100: 첫 20건, 첫 500건, 다음 20건, 끝난 뒤가 모두 정답과 같음
> 번호 먼저: 첫 20건, 첫 500건, 다음 20건, 끝난 뒤가 모두 정답과 같음
> 전용 DTO: 첫 20건, 첫 500건, 다음 20건, 끝난 뒤가 모두 정답과 같음
> 20건씩 끝까지: 152쪽, 모두 3,024건, 겹친 번호 0개, 같은 시각이 경계에 걸린 곳 67번
> 7건씩 끝까지: 432쪽, 모두 3,024건, 겹친 번호 0개, 같은 시각이 경계에 걸린 곳 192번
> ```
>
> **SQL과 줄의 수**
>
> ```text out=33-counts
> 방법 | 한 쪽 | SQL 실행 | 읽은 행 | 만든 엔티티
> 지연 로딩 | 20 | 22 | 43 | 43
> 배치 로딩 100 | 20 | 2 | 42 | 43
> 번호 먼저 | 20 | 2 | 44 | 43
> 전용 DTO | 20 | 1 | 20 | 0
> 지연 로딩 | 500 | 502 | 1,056 | 1,056
> 배치 로딩 100 | 500 | 6 | 1,055 | 1,056
> 번호 먼저 | 500 | 2 | 1,110 | 1,056
> 전용 DTO | 500 | 1 | 500 | 0
> ```

> [!quote]- 실행 기록 원본: 네 방법이 첫 20건에 보낸 SQL
> **전용 DTO**
>
> ```text out=33-sql-DTO
>  1  select r1_0.rental_id,r1_0.started_utc,s1_0.name_ko,r1_0.fee_krw,coalesce((select sum(pa1_0.amount_krw)
>       from payment_attempt pa1_0
>       where (pa1_0.rental_id,pa1_0.tenant_id)=(r1_0.rental_id,r1_0.tenant_id) and pa1_0.pay_state='CAPTURED'),0)
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id='A' and r1_0.station_id='S1' and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 2026-02-01T00:00:00Z | 2026-02-08T00:00:00Z | 20  → 읽은 행 20
>  2  [commit]
> ```
>
> **번호 먼저**
>
> ```text out=33-sql-번호
>  1  select r1_0.rental_id,r1_0.tenant_id
>       from rental r1_0
>       where r1_0.tenant_id='A' and r1_0.station_id='S1' and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 2026-02-01T00:00:00Z | 2026-02-08T00:00:00Z | 20  → 읽은 행 20
>  2  select r1_0.rental_id,r1_0.tenant_id,a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       left join payment_attempt a1_0 on r1_0.rental_id=a1_0.rental_id and r1_0.tenant_id=a1_0.tenant_id
>       where (r1_0.rental_id,r1_0.tenant_id) in ((?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?))
>       order by a1_0.attempt_id
>       바인딩 R037759 | A | R037758 | A | R037757 | A | R037756 | A | R037755 | A | R037754 | A | R037753 | A | R037752 | A | R037751 | A | R037749 | A | R037748 | A | R037747 | A | R037746 | A | R037745 | A | R037744 | A | R037743 | A | R037742 | A | R037741 | A | R037739 | A | R037738 | A  → 읽은 행 24
>  3  [commit]
> ```
>
> **배치 로딩.** 배치 크기가 100이라 남는 자리를 `null`로 채워요. 건수가 달라도 같은 SQL을 다시 쓰려는 거예요
>
> ```text out=33-sql-배치
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id,s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from rental r1_0
>       join station s1_0 on s1_0.station_id=r1_0.station_id and s1_0.tenant_id=r1_0.tenant_id
>       where r1_0.tenant_id='A' and r1_0.station_id='S1' and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 2026-02-01T00:00:00Z | 2026-02-08T00:00:00Z | 20  → 읽은 행 20
>  2  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?),(?,?))
>       order by a1_0.attempt_id
>       바인딩 R037759 | A | R037758 | A | R037757 | A | R037756 | A | R037755 | A | R037754 | A | R037753 | A | R037752 | A | R037751 | A | R037749 | A | R037748 | A | R037747 | A | R037746 | A | R037745 | A | R037744 | A | R037743 | A | R037742 | A | R037741 | A | R037739 | A | R037738 | A | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null | null  → 읽은 행 22
>  3  [commit]
> ```
>
> **지연 로딩**
>
> ```text out=33-sql-지연
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.tenant_id='A' and r1_0.station_id='S1' and r1_0.ride_state='CLOSED' and r1_0.started_utc>=? and r1_0.started_utc<?
>       order by r1_0.started_utc desc,r1_0.rental_id desc
>       limit ?
>       바인딩 2026-02-01T00:00:00Z | 2026-02-08T00:00:00Z | 20  → 읽은 행 20
>  2  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037759 | A  → 읽은 행 1
>  3  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
>       from station s1_0
>       where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
>       바인딩 S1 | A  → 읽은 행 1
>  4  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037758 | A  → 읽은 행 1
>  5  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037757 | A  → 읽은 행 1
>  6  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037756 | A  → 읽은 행 1
>  7  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037755 | A  → 읽은 행 1
>  8  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037754 | A  → 읽은 행 1
>  9  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037753 | A  → 읽은 행 1
> 10  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037752 | A  → 읽은 행 0
> 11  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037751 | A  → 읽은 행 3
> 12  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037749 | A  → 읽은 행 1
> 13  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037748 | A  → 읽은 행 1
> 14  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037747 | A  → 읽은 행 1
> 15  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037746 | A  → 읽은 행 1
> 16  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037745 | A  → 읽은 행 1
> 17  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037744 | A  → 읽은 행 1
> 18  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037743 | A  → 읽은 행 1
> 19  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037742 | A  → 읽은 행 0
> 20  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037741 | A  → 읽은 행 3
> 21  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037739 | A  → 읽은 행 1
> 22  select a1_0.rental_id,a1_0.tenant_id,a1_0.attempt_id,a1_0.amount_krw,a1_0.pay_state
>       from payment_attempt a1_0
>       where (a1_0.rental_id,a1_0.tenant_id) in ((?,?))
>       order by a1_0.attempt_id
>       바인딩 R037738 | A  → 읽은 행 1
> 23  [commit]
> ```

#### 시각만 넘기면 같은 시각의 다음 건이 사라져요

![[jpa-33-3_같은_시각이_쪽의_끝에_걸리면.svg]]

목록에서 대여가 빠진 이유예요. 이 데이터는 2분마다 두 건이 시작해요. 두 건이 쪽의 경계에 걸리면, "이 시각보다 앞선 것"이라는 조건이 남은 한 건까지 버려요. 오류도 없고, 첫 쪽만 봐서는 알 수 없어요.

**코드: 시각이 같으면 번호까지 비교하는 조건**

```java src=Ways#condition
private static final String WHERE = """
        where r.id.tenantId = 'A' and r.stationId = 'S1'
          and r.rideState = CLOSED
          and r.startedUtc >= :from and r.startedUtc < :until""";
private static final String NEXT = """
        and (r.startedUtc < :at
             or (r.startedUtc = :at and r.id.rentalId < :id))""";
private static final String ORDER =
        " order by r.startedUtc desc, r.id.rentalId desc";
```

**정확히 말하면** 한 쪽이 20건이면 경계에 걸린 곳이 67번, 7건이면 192번이었어요. 그래서 시험은 **끝까지 넘겨 보고**, 모은 번호가 정답과 같은지, 겹친 것은 없는지 봐야 해요. 괄호도 지켜요. `or`를 괄호로 묶지 않으면 지역 조건이 풀려서 다른 지역의 대여가 나와요.

> [!quote]- 실행 기록 원본: 시각만 넘겼을 때의 첫 두 쪽과 잃은 건수
> ```text out=33-lost
> 1쪽: [R037759, R037758, R037757, R037756, R037755, R037754, R037753]
> 2쪽: [R037751, R037749, R037748, R037747, R037746, R037745, R037744]
> 시각만 넘겨 끝까지: 2,940건. 정답은 3,024건이라 84건을 잃었어요
> ```

#### 스무 줄에서는 작던 차이가 오백 줄에서 커져요

| 중앙값 (p95) | MySQL 20건 | MySQL 500건 | PostgreSQL 20건 | PostgreSQL 500건 |
|---|---|---|---|---|
| 지연 로딩 | 9.9 (16.2) | 189.3 (218.0) | 4.4 (7.0) | 75.3 (98.2) |
| 배치 로딩 | 4.3 (5.9) | 24.5 (28.6) | 2.7 (3.6) | 33.4 (44.1) |
| 번호 먼저 | 3.9 (5.5) | 21.8 (27.8) | 2.6 (3.9) | 20.3 (26.3) |
| 전용 DTO | 2.5 (3.9) | 8.9 (12.1) | 1.2 (1.7) | 4.4 (6.4) |

단위는 밀리초예요. **중앙값**은 줄 세웠을 때 가운데 값이고, **p95**는 100번 가운데 95번이 이 안에 끝났다는 값이에요. 평균은 한 번 튄 값에 끌려가서 쓰지 않았어요.

20건짜리 화면이라면 배치 로딩과 번호 먼저는 거의 같아요. 코드가 쉬운 배치 로딩으로 충분해요. 전용 DTO가 빠른 것은 SQL이 한 번이라서만이 아니에요. 엔티티를 만들지 않고, 변경을 확인할 원본도 남기지 않아서 500건에 할당한 메모리가 7,411KB에서 1,055KB로 줄었어요(MySQL).

**정확히 말하면** 앱과 DB가 같은 컴퓨터에 있어서 한 번 오가는 시간이 거의 0이었어요. 실제 서비스처럼 네트워크를 건너면 **SQL이 여러 번인 방법일수록 더 느려져요.** 한 번 오가는 데 1ms만 걸려도 지연 로딩의 502번은 0.5초가 더해져요. 이 0.5초는 재지 않고 계산한 값이에요.

> [!note]- 더 깊이: 시간을 재는 코드
> 한 방법을 몰아서 재면 나중에 잰 쪽이 유리해요. DB의 캐시가 데워지고 자바의 컴파일도 끝나니까요. 그래서 **네 방법을 번갈아** 실행하고, 앞의 준비 실행은 버렸어요. SQL을 세는 도구와 Hibernate의 통계는 껐어요.
>
> ```java src=Clock#rounds
> static Map<String, Result> compare(Map<String, Runnable> ways, int warmUp,
>         int rounds) {
>     Map<String, List<double[]>> samples = new LinkedHashMap<>();
>     for (int i = -warmUp; i < rounds; i++) {   // 준비 실행은 버려요
>         for (var way : ways.entrySet()) {
>             long bytes = THREADS.getCurrentThreadAllocatedBytes();
>             long start = System.nanoTime();
>             way.getValue().run();
>             long nanos = System.nanoTime() - start;
>             bytes = THREADS.getCurrentThreadAllocatedBytes() - bytes;
>             if (i >= 0) samples.computeIfAbsent(way.getKey(), k -> new ArrayList<>())
>                     .add(new double[] {nanos / 1e6, bytes / 1024.0});
>         }
>     }
>     Map<String, Result> results = new LinkedHashMap<>();
>     samples.forEach((name, all) -> results.put(name,
>             new Result(at(all, 0, 0.5), at(all, 0, 0.95), at(all, 1, 0.5))));
>     return results;
> }
> ```

> [!quote]- 실행 기록 원본: 두 DB의 시간과 할당한 메모리
> **MySQL 8.4**
>
> ```text out=33-speed
> 방법 | 한 쪽 | 중앙값 ms | p95 ms | 할당 KB
> 지연 로딩 | 20 | 9.9 | 16.2 | 333
> 배치 로딩 100 | 20 | 4.3 | 5.9 | 312
> 번호 먼저 | 20 | 3.9 | 5.5 | 224
> 전용 DTO | 20 | 2.5 | 3.9 | 67
> 지연 로딩 | 500 | 189.3 | 218.0 | 7,411
> 배치 로딩 100 | 500 | 24.5 | 28.6 | 3,626
> 번호 먼저 | 500 | 21.8 | 27.8 | 3,818
> 전용 DTO | 500 | 8.9 | 12.1 | 1,055
> ```
>
> **PostgreSQL 17**
>
> ```text out=postgres/33-speed
> 방법 | 한 쪽 | 중앙값 ms | p95 ms | 할당 KB
> 지연 로딩 | 20 | 4.4 | 7.0 | 139
> 배치 로딩 100 | 20 | 2.7 | 3.6 | 199
> 번호 먼저 | 20 | 2.6 | 3.9 | 153
> 전용 DTO | 20 | 1.2 | 1.7 | 31
> 지연 로딩 | 500 | 75.3 | 98.2 | 3,126
> 배치 로딩 100 | 500 | 33.4 | 44.1 | 2,535
> 번호 먼저 | 500 | 20.3 | 26.3 | 2,705
> 전용 DTO | 500 | 4.4 | 6.4 | 567
> ```

#### 조회 코드를 그대로 두고 인덱스만 바꿨어요

![[jpa-33-4_필요한_20건을_위해_읽은_줄.svg]]

전용 DTO 조회 하나를 고정하고 잰 결과예요. **인덱스**는 표의 줄을 정해진 순서로 적어 둔 찾아보기예요. 없으면 표를 처음부터 끝까지 읽어야 해요.

두 DB의 출발점이 달랐어요. MySQL은 외래 키를 만들면 그 열의 인덱스도 만들어 줘요. PostgreSQL은 만들지 않아요. 그래서 대여 20건의 결제를 찾을 때마다 10만 줄을 처음부터 읽었어요. **같은 이관 파일로 만든 표라도 실제 인덱스 목록부터 봐야 해요.**

**코드: 목록 화면의 조건과 정렬을 그대로 따라간 인덱스**

```java src=Lab#list-index
static void createListIndex() {
    if (indexes("rental").toString().contains(LIST_INDEX)) return;
    jdbc.execute("create index " + LIST_INDEX
            + " on rental (tenant_id, station_id, ride_state,"
            + " started_utc, rental_id)");
    analyze();
}
```

열의 순서에는 이유가 있어요. 값이 하나로 정해지는 조건(지역, 대여소, 상태)이 앞, 범위와 정렬에 쓰는 시각이 그다음, 같은 시각의 순서를 정하는 번호가 마지막이에요. 그러면 DB가 끝에서부터 20줄만 읽고 멈춰요.

**정확히 말하면** 인덱스는 공짜가 아니에요. 대여를 저장하고 상태를 바꿀 때마다 인덱스도 고쳐야 해요. MySQL에서는 이미 있는 것과 같은 결제 인덱스를 또 만들지 않았어요. 반대로 MySQL은 새 인덱스가 외래 키의 일을 대신할 수 있으면 자동으로 만든 것을 **조용히 지우기도** 해요. 나중에 새 인덱스를 지우려고 하면 "외래 키에 필요하다"는 오류가 나요. 실습에서도 이 오류를 만났어요.

> [!note]- 더 깊이: 실행 계획에서 읽은 줄 찾기
> DB에 `explain analyze`를 붙이면 실제로 실행하고, 단계마다 읽은 줄을 알려 줘요. `rows`는 한 번에 나온 줄, `loops`는 반복한 횟수라서 **둘을 곱해** 읽어요. 비용과 시간은 빼고 옮겼어요.
>
> **MySQL, 처음.** 아래쪽 `rows=80000`이 A 지역의 대여를 모두 읽은 줄이에요
>
> ```text out=33-plan-1
> -> Limit: 20 row(s) (rows=20 loops=1)
>     -> Sort: started_utc DESC, rental_id DESC, limit input to 20 row(s) per chunk (rows=20 loops=1)
>         -> Filter: ((ride_state = 'CLOSED') and (station_id = 'S1') and (started_utc >= TIMESTAMP'2026-02-01 00:00:00') and (started_utc < TIMESTAMP'2026-02-08 00:00:00')) (rows=3024 loops=1)
>             -> Index lookup on r1_0 using PRIMARY (tenant_id='A') (rows=80000 loops=1)
> -> Select #2 (subquery in projection; dependent)
>     -> Aggregate: sum(amount_krw) (rows=1 loops=20)
>         -> Filter: (pay_state = 'CAPTURED') (rows=1 loops=20)
>             -> Index lookup on pa1_0 using tenant_id (tenant_id=tenant_id, rental_id=rental_id) (rows=1.1 loops=20)
> ```
>
> **PostgreSQL, 처음.** `payment_attempt`의 `Rows Removed by Filter: 99999`와 `loops=20`을 보세요
>
> ```text out=postgres/33-plan-1
> Limit (rows=20 loops=1)
>   ->  Result (rows=20 loops=1)
>         ->  Sort (rows=20 loops=1)
>               Sort Key: started_utc DESC, rental_id DESC
>               Sort Method: top-N heapsort  Memory: 27kB
>               ->  Nested Loop (rows=3024 loops=1)
>                     ->  Seq Scan on station s1_0 (rows=1 loops=1)
>                           Filter: (((station_id)::text = 'S1'::text) AND ((tenant_id)::text = 'A'::text))
>                           Rows Removed by Filter: 3
>                     ->  Seq Scan on rental r1_0 (rows=3024 loops=1)
>                           Filter: ((started_utc >= '2026-02-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-02-08 00:00:00'::timestamp without time zone) AND ((station_id)::text = 'S1'::text) AND ((tenant_id)::text = 'A'::text) AND ((ride_state)::text = 'CLOSED'::text))
>                           Rows Removed by Filter: 96976
>         SubPlan 1
>           ->  Aggregate (rows=1 loops=20)
>                 ->  Seq Scan on payment_attempt pa1_0 (rows=1 loops=20)
>                       Filter: (((rental_id)::text = (rental_id)::text) AND ((tenant_id)::text = (tenant_id)::text) AND ((pay_state)::text = 'CAPTURED'::text))
>                       Rows Removed by Filter: 99999
> ```
>
> **PostgreSQL, 두 인덱스를 모두 만든 뒤.** 결제를 찾을 때 `tenant_id`와 `rental_id`를 함께 써요
>
> ```text out=postgres/33-plan-3
> Limit (rows=20 loops=1)
>   ->  Nested Loop (rows=20 loops=1)
>         ->  Index Scan Backward using ix_rental_list on rental r1_0 (rows=20 loops=1)
>               Index Cond: (((tenant_id)::text = 'A'::text) AND ((station_id)::text = 'S1'::text) AND ((ride_state)::text = 'CLOSED'::text) AND (started_utc >= '2026-02-01 00:00:00'::timestamp without time zone) AND (started_utc < '2026-02-08 00:00:00'::timestamp without time zone))
>         ->  Materialize (rows=1 loops=20)
>               ->  Seq Scan on station s1_0 (rows=1 loops=1)
>                     Filter: (((station_id)::text = 'S1'::text) AND ((tenant_id)::text = 'A'::text))
>                     Rows Removed by Filter: 3
>         SubPlan 1
>           ->  Aggregate (rows=1 loops=20)
>                 ->  Index Scan using ix_attempt_rental on payment_attempt pa1_0 (rows=1 loops=20)
>                       Index Cond: (((tenant_id)::text = (tenant_id)::text) AND ((rental_id)::text = (rental_id)::text))
>                       Filter: ((pay_state)::text = 'CAPTURED'::text)
>                       Rows Removed by Filter: 0
> ```

> [!quote]- 실행 기록 원본: 두 DB의 인덱스 목록과 시간
> **MySQL 8.4**
>
> ```text out=33-index
> [처음] 표를 만들 때 생긴 인덱스
>   rental: PRIMARY (tenant_id, rental_id)
>   rental: tenant_id (tenant_id, station_id)
>   payment_attempt: PRIMARY (tenant_id, attempt_id)
>   payment_attempt: tenant_id (tenant_id, rental_id)
> [처음] 첫 20건: 중앙값 27.7ms, p95 54.4ms
> [목록 인덱스를 더함] 첫 20건: 중앙값 2.5ms, p95 3.7ms
> [끝] 남은 인덱스
>   rental: ix_rental_list (tenant_id, station_id, ride_state, started_utc, rental_id)
>   rental: PRIMARY (tenant_id, rental_id)
>   rental: tenant_id (tenant_id, station_id)
>   payment_attempt: PRIMARY (tenant_id, attempt_id)
>   payment_attempt: tenant_id (tenant_id, rental_id)
> ```
>
> **PostgreSQL 17**
>
> ```text out=postgres/33-index
> [처음] 표를 만들 때 생긴 인덱스
>   rental: rental_pkey (tenant_id, rental_id)
>   payment_attempt: payment_attempt_pkey (tenant_id, attempt_id)
> [처음] 첫 20건: 중앙값 141.0ms, p95 225.2ms
> [결제 인덱스를 더함] 첫 20건: 중앙값 11.1ms, p95 15.7ms
> [목록 인덱스를 더함] 첫 20건: 중앙값 1.7ms, p95 2.3ms
> [끝] 남은 인덱스
>   rental: ix_rental_list (tenant_id, station_id, ride_state, started_utc, rental_id)
>   rental: rental_pkey (tenant_id, rental_id)
>   payment_attempt: ix_attempt_rental (tenant_id, rental_id)
>   payment_attempt: payment_attempt_pkey (tenant_id, attempt_id)
> ```

#### 뒤쪽 페이지는 건너뛴 줄까지 읽어요

![[jpa-33-5_건너뛴_줄도_모두_읽어요.svg]]

`offset 3000`은 "3,001번째 줄로 가라"는 뜻이 아니라 "3,000줄을 **세고 버려라**"는 뜻이에요. 몇 번째 줄이 어디 있는지는 인덱스에도 적혀 있지 않거든요. 이어 읽기는 찾을 **값**을 알고 있어서 바로 갈 수 있어요.

**정확히 말하면** PostgreSQL에서는 15.6ms와 1.7ms였어요. 이어 읽기는 "37쪽으로 바로 가기"를 할 수 없어요. 쪽 번호가 꼭 필요하고 앞쪽만 본다면 offset으로도 충분해요.

> [!quote]- 실행 기록 원본: 대여에서 읽은 줄과 시간
> ```text out=33-deep-plan
> [3,000건 건너뛰기: offset]
> -> Limit/Offset: 20/3000 row(s) (rows=20 loops=1)
> -> Index range scan on r1_0 using ix_rental_list over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED' AND '2026-02-01 00:00:00' <= started_utc < '2026-02-08 00:00:00') (reverse), with index condition: ((ride_state = 'CLOSED') and (station_id = 'S1') and (tenant_id = 'A') and (started_utc >= TIMESTAMP'2026-02-01 00:00:00') and (started_utc < TIMESTAMP'2026-02-08 00:00:00')) (rows=3020 loops=1)
> [3,000건 뒤부터: 마지막 줄의 시각과 번호로 이어 읽기]
> -> Limit: 20 row(s) (rows=20 loops=1)
> -> Index range scan on r1_0 using ix_rental_list over (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED' AND '2026-02-01 00:00:00' <= started_utc < '2026-02-01 00:26:00') OR (tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED' AND started_utc = '2026-02-01 00:26:00' AND rental_id < 'R031027') (reverse), with index condition: ((ride_state = 'CLOSED') and (station_id = 'S1') and (tenant_id = 'A') and (started_utc >= TIMESTAMP'2026-02-01 00:00:00') and (started_utc < TIMESTAMP'2026-02-08 00:00:00') and ((started_utc < TIMESTAMP'2026-02-01 00:26:00') or ((started_utc = TIMESTAMP'2026-02-01 00:26:00') and (rental_id < 'R031027')))) (rows=20 loops=1)
> ```
>
> **시간 (중앙값 ms | p95 ms)**
>
> ```text out=33-deep
> 첫 쪽 | 2.9 | 4.4
> 3,000건 뒤 offset | 10.8 | 18.0
> 3,000건 뒤 이어 읽기 | 1.6 | 2.4
> ```

#### 통계는 DB에서 더해도 빨라지지 않을 때가 있었어요

![[jpa-33-6_시간은_비슷하고_메모리만_줄어요.svg]]

[[#^jpa-32|32장]]의 두 통계를 10만 건에서 쟀어요. DB도 대여 7만 2천 줄을 읽고, 결제를 임시 표에 모으고, 대여소별 줄과 합계 줄을 위해 두 번 더해요. 더하는 일이 앱에서 DB로 옮겨 간 것이지, 사라진 것이 아니에요. 그래도 DB에서 합치는 쪽을 골랐어요. 요청 하나가 객체를 100MB 넘게 만들고 버리는 화면은 **여러 명이 함께 열 때** 앱의 메모리를 크게 흔들어요. 동시에 부르는 시험은 하지 않았어요.

| 중앙값 | 1일 | 7일 | 100일 |
|---|---|---|---|
| MySQL, 자바에서 합치기 | 64.5ms | 98.7ms | 622.5ms |
| MySQL, DB에서 합치기 | 87.1ms | 138.3ms | 1,007.4ms |
| PostgreSQL, 자바에서 합치기 | 22.0ms | 56.2ms | 623.6ms |
| PostgreSQL, DB에서 합치기 | 13.7ms | 50.5ms | 661.7ms |

**정확히 말하면** "DB에서 더하면 빠르다"도 "자바가 빠르다"도 이 표만으로는 말할 수 없어요. DB와 기간에 따라 뒤집혔고, 네트워크가 있으면 13만 줄을 옮기는 쪽이 더 불리해져요.

> [!quote]- 실행 기록 원본: 기간별 받은 줄, 시간, 메모리
> **MySQL 8.4**
>
> ```text out=33-stats
> 기간 | 방법 | 받은 줄 | 중앙값 ms | 할당 KB
> 1일 | DTO 조합 | 1,362 | 64.5 | 1,192
> 1일 | SQL 집계 | 3 | 87.1 | 38
> 7일 | DTO 조합 | 9,522 | 98.7 | 7,685
> 7일 | SQL 집계 | 3 | 138.3 | 38
> 100일 | DTO 조합 | 136,002 | 622.5 | 107,754
> 100일 | SQL 집계 | 3 | 1007.4 | 38
> ```
>
> **PostgreSQL 17**
>
> ```text out=postgres/33-stats
> 기간 | 방법 | 받은 줄 | 중앙값 ms | 할당 KB
> 1일 | DTO 조합 | 1,362 | 22.0 | 775
> 1일 | SQL 집계 | 3 | 13.7 | 15
> 7일 | DTO 조합 | 9,522 | 56.2 | 4,977
> 7일 | SQL 집계 | 3 | 50.5 | 15
> 100일 | DTO 조합 | 136,002 | 623.6 | 69,531
> 100일 | SQL 집계 | 3 | 661.7 | 15
> ```

#### 저장도 하나씩 바꿔야 무엇이 효과였는지 보여요

![[jpa-33-7_하나씩_바꿔_본_저장.svg]]

네 숫자는 하는 일이 달라요. 묶기는 **DB와 오가는 횟수**, 커밋 간격은 **디스크에 확정하는 횟수**, 비우기 간격은 **메모리**를 줄여요. 그래서 비우기를 바꿔도 시간은 거의 그대로였어요. 효과가 없었던 것이 아니라 다른 것을 지켜 주는 거예요([[#^jpa-28|메모리는 28장에서 쟀어요]]).

`IDENTITY`가 느린 것은 번호를 DB가 정하기 때문이에요. Hibernate가 저장할 때마다 번호를 받아 와야 해서 묶어 보내지 못해요.

**정확히 말하면** 드라이버가 여러 줄을 한 문장으로 합치는 옵션을 켜고 쟀어요(MySQL은 `rewriteBatchedStatements`, PostgreSQL은 `reWriteBatchedInserts`). PostgreSQL에서도 순서는 비슷했어요. 묶지 않음 2,167ms, `IDENTITY` 2,218ms, 기준 258ms예요. 중간에 실패한 묶음이 어디까지 되돌아가고 어디서 다시 시작하는지, `saveAll` 한 번이 SQL 몇 번인지는 28장에서 실행했어요.

> [!quote]- 실행 기록 원본: 2만 건 저장의 여덟 가지 설정
> **MySQL 8.4**
>
> ```text out=33-insert
> 바꾼 것 | 중앙값 ms (3회)
> 기준 | 430
> 배치 1 (묶지 않음) | 3,749
> 배치 1,000 | 270
> 비우기 100마다 | 421
> 비우지 않음 | 451
> 커밋 100건마다 | 732
> 커밋 1,000건마다 | 441
> ID를 IDENTITY로 | 4,428
> ```
>
> **PostgreSQL 17**
>
> ```text out=postgres/33-insert
> 바꾼 것 | 중앙값 ms (3회)
> 기준 | 258
> 배치 1 (묶지 않음) | 2,167
> 배치 1,000 | 129
> 비우기 100마다 | 193
> 비우지 않음 | 225
> 커밋 100건마다 | 373
> 커밋 1,000건마다 | 218
> ID를 IDENTITY로 | 2,218
> ```

#### 숫자에는 잰 방법을 함께 적어요

"9ms 걸려요"만 적으면 다음 사람이 다시 확인할 수 없어요. 이번에 잰 것을 이렇게 적었어요.

| 잰 것 | 도구 | 단위 | 결과 (500건, MySQL) | 여기까지만 말할 수 있어요 |
|---|---|---|---|---|
| SQL 횟수 | 실습의 JDBC 관측기 | 번 | 지연 로딩 502, 전용 DTO 1 | 묶음 저장의 네트워크 왕복 수와는 달라요 |
| 받은 줄 | 같은 관측기 | 줄 | 지연 로딩 1,056, 전용 DTO 500 | DB가 안에서 읽은 줄은 아니에요 |
| 만든 엔티티 | Hibernate `Statistics` | 개 | 지연 로딩 1,056, 전용 DTO 0 | DTO는 세지 않아요 |
| DB가 읽은 줄 | `explain analyze` | 줄 | 앞의 인덱스 표 | 데이터가 바뀌면 계획도 바뀔 수 있어요 |
| 시간 | `System.nanoTime` | ms | 지연 로딩 189.3, 전용 DTO 8.9 | 요청 하나씩, 같은 컴퓨터에서 쟀어요 |
| 할당한 메모리 | `ThreadMXBean` | KB | 지연 로딩 7,411, 전용 DTO 1,055 | 만들고 버린 양이에요. 동시에 붙잡은 양이 아니에요 |

| 환경 | 값 |
|---|---|
| 데이터 | 대여 100,000건, 결제 시도 100,000건. 난수 없이 만들었어요 |
| 인덱스 | 조회 방법을 비교할 때는 두 DB 모두 목록용과 결제 찾기용이 있어요 |
| 컴퓨터 | CPU 4개, 자바 힙 최대 1,024MB, DB는 같은 컴퓨터의 컨테이너 |
| DB 캐시 | 두 DB 모두 기본값 128MB. 준비 실행으로 데워진 상태예요 |
| 부하 | 커넥션 풀 4개, 동시에 부르는 요청은 1개 |
| 횟수 | 20건은 준비 200번 뒤 300번, 500건은 준비 20번 뒤 60번 |

**재지 않은 것도 적어요.** 여러 사람이 동시에 부를 때, 커넥션을 붙잡은 시간, 자바가 메모리를 치우는 시간(GC), 네트워크를 건너는 경우, 차가운 캐시는 재지 않았어요. 이 숫자로 "초당 몇 명을 버틴다"고 말할 수 없어요.

> [!quote]- 실행 기록 원본: 측정한 환경
> ```text out=33-env
> 컴퓨터: CPU 4개, JVM 힙 최대 1,024MB, Java 21.0.13.1
> DB: MySQL 8.4.13, 같은 컴퓨터의 컨테이너
> DB의 데이터 캐시: 128MB (innodb_buffer_pool_size)
> 커넥션 풀 4개, 동시에 부르는 요청 1개
> ```
>
> **PostgreSQL 17**
>
> ```text out=postgres/33-env
> 컴퓨터: CPU 4개, JVM 힙 최대 1,024MB, Java 21.0.13.1
> DB: PostgreSQL 17.12, 같은 컴퓨터의 컨테이너
> DB의 데이터 캐시: 128MB (shared_buffers)
> 커넥션 풀 4개, 동시에 부르는 요청 1개
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 인덱스와 `join fetch`를 함께 배포해요 | 무엇이 효과였는지 모르고, 하나만 되돌릴 수도 없어요 | 하나를 고정하고 하나만 바꿔서 재요 |
| SQL 로그를 켠 채 시간을 재요 | 로그를 쓰는 시간까지 재요. SQL이 많은 방법이 더 손해예요 | SQL을 셀 때와 시간을 잴 때를 나눠요 |
| 첫 실행 한 번으로 비교해요 | 자바의 컴파일과 DB의 캐시가 준비되기 전이에요 | 준비 실행을 버리고 번갈아 여러 번 재요 |
| 첫 쪽만 비교하고 같다고 해요 | 빠지는 줄은 쪽의 경계에서 생겨요 | 끝까지 넘겨 정답과 견줘요 |
| 결제가 성공한 것만 `join fetch`해요 | 일부만 든 컬렉션이 전체처럼 보여요([[#^jpa-22\|22장]]) | 합계만 필요하면 DTO로 물어요 |

#### 더 나은 선택

돌멩이 서비스의 목록 화면은 **목록용 인덱스 + 전용 DTO + 이어 읽기**로 정했어요.

| 화면이 필요한 것 | 먼저 써 볼 방법 | 이럴 때 바꿔요 |
|---|---|---|
| 목록의 몇 가지 값 | 전용 DTO | 조건이 자주 바뀌면 동적 조회와 함께 ([[#^jpa-19\|19장]]) |
| 엔티티와 그 자식 전체 | 배치 로딩 | 쪽이 크고 자식이 많으면 번호 먼저 |
| 한 건의 상세 | `join fetch` | 컬렉션이 둘 이상이면 나눠 읽기 |
| 여러 줄의 합 | DB에서 더하기 | 계산이 복잡하고 건수가 적으면 자바에서 |

아직 미뤄도 되는 것은 캐시, 읽기 전용 DB, 집계 표예요. 셋 다 "방금 바꾼 것이 안 보인다"는 새 문제를 데려와요. 읽는 줄과 SQL의 횟수를 줄여도 부족할 때 시작해요.

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 목록용 인덱스를 `(tenant_id, started_utc, rental_id)`로 바꾸면 첫 20건을 위해 대여를 몇 줄 읽을까요? 대여가 하나도 없는 대여소 `S9`를 조회하면 몇 줄일까요? [[#^ex-33|연습문제 33]] · [[#^sol-33|해설 33]]

**면접 질문**: "조회 API를 개선했다고 했는데, 무엇을 어떻게 재고 어떻게 믿었나요?"
- 꼬리 질문: 인덱스와 조회 방법 가운데 무엇이 효과였는지 어떻게 나눴나요?
- 꼬리 질문: 뒤쪽 페이지에서 offset이 느린 이유와 이어 읽기의 단점은 무엇인가요?
- 답과 채점 기준: [[#^iv-33|면접 질문 33]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 성능을 비교하기 전에 키, 순서, 값, 빈 결과, 페이지 경계의 완전성을 독립적으로 구한 정답과 비교해요.
2. ORM의 조회 전략과 DB 인덱스는 따로 실험하고, SQL 추적과 시간 측정도 분리해요.
3. 등치 조건, 범위와 정렬, 동률을 가르는 키의 순서로 인덱스를 맞추고 키셋 방식으로 읽으면 필요한 줄만 읽어요.

**다음 장으로 넘어갈 기준**: 내가 아는 느린 화면 하나를 골라, 무엇을 고정하고 무엇을 바꿔 잴지와 정답을 무엇으로 정할지 적었으면 돼요.

#### 출처

- 배치 로딩: [Hibernate 7.4 사용자 안내서 Batch fetching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching-batch), 셀 수 있는 것: [Hibernate `Statistics`](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/stat/Statistics.html)
- 외래 키와 인덱스: [MySQL 8.4 FOREIGN KEY Constraints](https://dev.mysql.com/doc/refman/8.4/en/create-table-foreign-keys.html), [PostgreSQL 17 Foreign Keys](https://www.postgresql.org/docs/17/ddl-constraints.html#DDL-CONSTRAINTS-FK)
- 건너뛰기: [PostgreSQL 17 LIMIT and OFFSET](https://www.postgresql.org/docs/17/queries-limit.html)
- 실행 계획 읽기: [PostgreSQL 17 Using EXPLAIN](https://www.postgresql.org/docs/17/using-explain.html), [MySQL 8.4 EXPLAIN](https://dev.mysql.com/doc/refman/8.4/en/explain.html)
- 직접 실행: `Ch33ListTest` 4개, `Ch33IndexTest` 3개, `Ch33SpeedTest` 4개, `Ch33InsertTest` 1개를 MySQL 8.4와 PostgreSQL 17에서 실행했어요. 답과 SQL 횟수는 두 DB가 같았고, 시간은 DB를 하나씩 따로 실행해 쟀어요

---

### 34장. 응답을 못 받아 다시 누른 대여 버튼은 안전할까? ^jpa-34

#### 먼저 답부터

**요청마다 붙인 키와 유일 제약이 있으면 안전해요. 마지막 자전거는 조건을 단 UPDATE가 지켜요.**

![[jpa-34-1_경쟁과_재전송.svg]]

- **경쟁**은 다른 사람이 같은 것을 원한 거예요. 한 명만 되고 나머지는 거절해요.
- **재전송**은 같은 사람이 같은 일을 다시 보낸 거예요. 처음의 답을 그대로 돌려줘요.
- 자전거 확보와 승인 기록을 **한 트랜잭션**에 넣어야 둘 중 하나만 남는 일이 없어요.

#### 어떤 일이 있었나요

> 출근길에 한 사람이 "빌리기"를 눌렀는데 화면이 멈췄어요. 다시 눌렀더니 "다른 사람이 이미 빌렸어요"가 나왔어요. 확인해 보니 그 다른 사람은 **조금 전의 자기 자신**이었어요. 서버는 첫 요청을 성공시켰고, 응답만 지하철에서 사라졌던 거예요.

이 장을 마치면 두 요청의 순서를 정해 부딪혀 보고, 누가 다시 보냈는지에 따라 다른 답을 돌려주는 승인 API를 만들 수 있어요.

먼저 알면 좋은 것: [[#^jpa-26|26장]]의 버전과 잠금, [[#^jpa-24|24장]]의 커밋과 롤백

여기서 **승인**은 자전거를 확보했다는 뜻이에요. 잠금장치가 열렸거나 요금이 결제됐다는 뜻은 아니에요. 그 둘은 우리 DB 밖의 일이라 같은 트랜잭션에 넣을 수 없어요.

#### 눈으로 따라가기: 승인 하나가 네 가지 SQL을 함께 커밋해요

![[jpa-34-2_승인_하나가_보내는_SQL.svg]]

**멱등 키**(Idempotency-Key)는 화면이 버튼 한 번에 하나씩 만들어 붙이는 이름표예요. 다시 보낼 때는 같은 이름표를 써요. 그래야 서버가 "아까 그 요청"임을 알아요.

**코드: 트랜잭션 한 번에 하는 일**

```java src=ApprovalWork#attempt
@Transactional
public Approved attempt(ApproveCommand c, BikeHolder holder) {
    Optional<Approved> before = replay(c);        // 이미 성공한 요청인가?
    if (before.isPresent()) return before.get();
    probe.reached(ApprovalProbe.Step.KEY_CHECKED);

    int heldVersion = holder.hold(                // 자전거를 확보해요
            new BikeId(c.tenantId(), c.bikeId()));
    probe.reached(ApprovalProbe.Step.BIKE_HELD);

    Approval approval = new Approval(
            new ApprovalId(c.tenantId(), numbers.next()),
            c.rider().riderId(), c.key(), c.bikeId(), heldVersion);
    approvals.add(approval);                      // 승인을 기록해요
    probe.reached(ApprovalProbe.Step.APPROVAL_SAVED);
    return Approved.of(approval);
}
```

`probe`는 시험에서 두 요청의 순서를 맞추는 자리예요. 운영에서는 아무 일도 하지 않아요.

##### 실행 직전: 버전은 언제 8이 될까요?

`bike.hold()`는 상태만 `HELD`로 바꿔요. 승인 기록에는 올라간 버전을 적어야 해요. `getVersionNo()`를 어디에서 불러야 8이 나올까요?

##### 실행 직후: UPDATE를 보낸 다음에야 8이 보여요

**코드: 바꾸고, 보내고, 그다음에 버전을 읽어요**

```java src=VersionBikeHolder#version
@Override
public int hold(BikeId id) {
    Bike bike = bikes.findById(id).orElseThrow(BikeNotFoundException::new);
    probe.reached(ApprovalProbe.Step.BIKE_READ);
    bike.hold();                       // 이미 확보됐으면 여기서 거절해요
    bikes.flush();   // UPDATE … where version_no = 읽은 버전. 0행이면 예외예요
    return bike.getVersionNo();        // flush한 뒤에야 올라간 버전이 보여요
}
```

**정확히 말하면** `@Version` 값은 Hibernate가 UPDATE를 만들면서 올려요. `flush()` 앞에서 읽으면 아직 7이라 승인 기록에 틀린 버전이 남아요. 버전 필드를 우리가 직접 올리지도 않아요.

> [!note]- 더 깊이: 키의 유일 제약과, 승인 표를 만드는 이관 파일
> "같은 요청"은 **지역, 사람, 작업의 종류, 키**가 모두 같을 때예요. 키만 비교하면 다른 사람이 우연히 같은 키를 썼을 때 남의 승인을 보여 줘요. `(tenant_id, bike_id, held_version)`도 유일해서, 자전거가 같은 버전으로 두 번 승인되는 일을 한 번 더 막아요.
>
> ```java src=ApprovalStore#find-by-key
> /** 같은 요청이 이미 성공했는지 찾아요. 네 값이 모두 같아야 같은 요청이에요. */
> Optional<Approval> findByKey(String tenantId, String riderId, String idemKey) {
>     return Optional.ofNullable(em.createQuery("""
>             select a from Approval a
>             where a.id.tenantId = :tenantId and a.riderId = :riderId
>               and a.operationName = :operation and a.idemKey = :idemKey""",
>                       Approval.class)
>             .setParameter("tenantId", tenantId).setParameter("riderId", riderId)
>             .setParameter("operation", Approval.APPROVE)
>             .setParameter("idemKey", idemKey)
>             .getSingleResultOrNull());
> }
> ```
>
> **V2__bike_approval.sql**
>
> ```sql src=V2__bike_approval.sql
> -- 실습 D의 표: 자전거, 승인 (집필 지시서 7.1절 원문)
> CREATE TABLE bike (
>     tenant_id VARCHAR(8) NOT NULL,
>     bike_id VARCHAR(24) NOT NULL,
>     bike_state VARCHAR(12) NOT NULL,
>     version_no INTEGER NOT NULL,
>     PRIMARY KEY (tenant_id, bike_id),
>     CHECK (bike_state IN ('AVAILABLE', 'HELD')),
>     CHECK (version_no >= 0)
> );
> 
> CREATE TABLE approval (
>     tenant_id VARCHAR(8) NOT NULL,
>     approval_id VARCHAR(24) NOT NULL,
>     rider_id VARCHAR(24) NOT NULL,
>     operation_name VARCHAR(16) NOT NULL,
>     idem_key VARCHAR(64) NOT NULL,
>     bike_id VARCHAR(24) NOT NULL,
>     held_version INTEGER NOT NULL,
>     PRIMARY KEY (tenant_id, approval_id),
>     UNIQUE (tenant_id, rider_id, operation_name, idem_key),
>     UNIQUE (tenant_id, bike_id, held_version),
>     FOREIGN KEY (tenant_id, bike_id) REFERENCES bike (tenant_id, bike_id)
> );
> ```

> [!quote]- 실행 기록 원본: 첫 승인이 보낸 SQL
> ```text out=34-version-sql
>  1  select a1_0.approval_id,a1_0.tenant_id,a1_0.bike_id,a1_0.held_version,a1_0.idem_key,a1_0.operation_name,a1_0.rider_id
>       from approval a1_0
>       where a1_0.tenant_id=? and a1_0.rider_id=? and a1_0.operation_name=? and a1_0.idem_key=?
>       바인딩 A | U1 | APPROVE | k1  → 읽은 행 0
>  2  select b1_0.bike_id,b1_0.tenant_id,b1_0.bike_state,b1_0.version_no
>       from bike b1_0
>       where (b1_0.bike_id,b1_0.tenant_id) in ((?,?))
>       바인딩 B17 | A  → 읽은 행 1
>  3  update bike
>       set bike_state=?,version_no=?
>       where bike_id=? and tenant_id=? and version_no=?
>       바인딩 HELD | 8 | B17 | A | 7  → 바뀐 행 1
>  4  insert into approval (bike_id,held_version,idem_key,operation_name,rider_id,approval_id,tenant_id)
>       values (?,?,?,?,?,?,?)
>       바인딩 B17 | 8 | k1 | APPROVE | U1 | R1 | A  → 바뀐 행 1
>  5  [commit]
> ```

#### 같은 버전을 읽은 두 사람 가운데 한 명만 바꿔요

![[jpa-34-3_같은_버전을_읽은_두_사람.svg]]

"빌릴 수 있나?"를 읽는 것만으로는 막을 수 없어요. 두 사람 모두 `AVAILABLE`을 봤으니까요. 막는 것은 **바꾸는 순간의 조건**이에요. DB는 한 줄을 동시에 둘이 바꾸지 못하게 세워 두고, 먼저 온 쪽이 커밋하면 다음 쪽의 조건을 다시 봐요.

누가 이기는지는 정해져 있지 않아요. 시험도 "U1이 이긴다"가 아니라 "한 명은 201, 다른 한 명은 409, 승인은 한 건"을 확인해요.

**코드: 지면 새 트랜잭션으로 처음부터 다시 확인해요**

```java src=ApprovalService#approve
public Approved approve(ApproveCommand c) {
    c.rider().requireTenant(c.tenantId());        // 재전송이어도 권한부터 확인해요
    for (int attempt = 1; ; attempt++) {
        try {
            return work.attempt(c, holder);       // 부를 때마다 새 트랜잭션이에요
        } catch (ConcurrencyFailureException
                 | DataIntegrityViolationException e) {
            if (attempt == MAX_ATTEMPTS) throw e; // 졌어요. 처음부터 다시 확인해요
        } catch (BikeUnavailableException e) {
            // 먼저 확보한 사람이 바로 나였을 수도 있어요
            return work.replay(c).orElseThrow(() -> e);
        }
    }
}
```

**정확히 말하면** 진 쪽의 트랜잭션은 되돌린 다음 **버려요.** 예외가 난 영속성 컨텍스트에는 이미 `HELD`로 바꾼 자전거가 남아 있고, PostgreSQL은 오류가 난 트랜잭션에서 다음 SQL도 받지 않아요. 그래서 재시도하는 코드가 `@Transactional` **바깥**에 있어요.

> [!quote]- 실행 기록 원본: 서로 다른 두 사람의 경쟁(T3)
> `요청1`은 U1과 키 k1, `요청2`는 U2와 키 k2예요. 이긴 쪽은 실행할 때마다 달라질 수 있어요.
>
> ```text out=34-version-T3
> 요청1     409 BIKE_UNAVAILABLE
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 0행, rollback
>   트랜잭션 2: 키 조회 0행, 자전거 조회 1행, rollback
>   트랜잭션 3: 키 조회 0행, commit
> 요청2     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U2 k2 B17 v8]
> ```

#### 바꾼 줄이 0행이면 이유부터 다시 물어봐요

![[jpa-34-4_0행의_네_가지_이유.svg]]

0행은 "조건에 맞는 줄이 없었다"까지만 알려 줘요. 이야기 속의 사람이 "다른 사람이 이미 빌렸어요"를 본 것은, 서버가 0행을 모두 같은 이유로 답했기 때문이에요.

그래서 진 쪽은 새 트랜잭션에서 **내 승인 기록부터** 찾아요. 이미 확보된 자전거를 봤을 때도 거절하기 전에 한 번 더 찾아요. 키를 확인한 바로 뒤에 내 첫 요청이 커밋했을 수 있으니까요.

**정확히 말하면** 우리 구현에서 없는 자전거는 UPDATE까지 가지 않고, 읽을 때 이미 0행이라 404가 돼요. 읽기 없이 UPDATE만 보내는 구현이라면 이 경우도 똑같은 "0행"으로 보여요.

> [!quote]- 실행 기록 원본: 0행 뒤에 갈라진 네 가지 답
> **내 첫 요청이 먼저 커밋한 경우**
>
> ```text out=34-version-T7b
> 요청1     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 요청2     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 0행, rollback
>   트랜잭션 2: 키 조회 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U1 k1 B17 v8]
> ```
>
> **누가 빌렸다가 돌려준 경우** (버전만 9로 올랐어요)
>
> ```text out=34-version-stale
> 요청1     201 R1 버전 10
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 0행, rollback
>   트랜잭션 2: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 커밋된 상태 A/B17=HELD·10 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U1 k1 B17 v10]
> ```
>
> **없는 자전거**
>
> ```text out=34-version-missing
> 요청1     404 BIKE_NOT_FOUND
>   트랜잭션 1: 키 조회 0행, 자전거 조회 0행, rollback
> 커밋된 상태 A/B17=AVAILABLE·7 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 []
> ```
>
> 다른 사람이 가져간 경우는 앞의 경쟁 기록에 있어요.

#### 커밋 앞의 실패는 사라지고, 커밋 뒤의 실패는 남아요

![[jpa-34-5_커밋_앞의_실패와_뒤의_실패.svg]]

사용자의 화면에는 둘 다 "실패했어요"예요. 서버도 응답이 도착했는지 알 수 없어요. 키가 있으면 구분할 필요가 없어요. **같은 키로 다시 보내면** 두 경우 모두 승인 한 건으로 끝나요.

**정확히 말하면** 두 실패는 시험도 따로 만들어야 해요. 커밋 전의 실패는 SQL을 보낸 다음 예외를 던져서, 커밋 뒤의 실패는 **커밋이 끝난 응답을 버려서** 만들어요. 같은 자리에서 예외를 던져 놓고 둘 다 시험했다고 하면 하나는 확인하지 않은 거예요.

> [!quote]- 실행 기록 원본: 커밋 전의 장애(T6)와 응답 유실(T2)
> **자전거를 바꾼 다음 실패**
>
> ```text out=34-version-T6a
> 요청1     처리하지 못한 예외(서버라면 500)
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, rollback
> 실패 직후   A/B17=AVAILABLE·7 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 []
> 재시도     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U1 k1 B17 v8]
> ```
>
> **승인까지 기록한 다음 실패**. 번호 R1은 버려졌고 재시도는 R2를 받았어요. 번호는 되돌리지 않아요.
>
> ```text out=34-version-T6b
> 요청1     처리하지 못한 예외(서버라면 500)
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, rollback
> 실패 직후   A/B17=AVAILABLE·7 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 []
> 재시도     201 R2 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R2 U1 k1 B17 v8]
> ```
>
> **커밋한 다음 응답만 잃음**
>
> ```text out=34-version-T2
> 요청1     응답 유실(커밋은 끝났어요)
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 재전송     201 R1 버전 8
>   트랜잭션 1: 키 조회 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U1 k1 B17 v8]
> ```

#### 같은 키가 겹쳐 오면 유일 제약이 마지막 문이에요

![[jpa-34-6_같은_키가_다시_왔을_때.svg]]

같은 키를 다른 자전거에 쓰는 것은 화면의 버그일 가능성이 커요. 처음 승인을 돌려주면 B18을 눌렀는데 B17이 나오고, 새로 승인하면 한 번 누른 것으로 두 대를 빌려요. 그래서 거절해요.

두 요청이 **겹치면** 둘 다 키 조회에서 0행을 봐요. 자전거가 서로 달라서 자전거 UPDATE도 둘 다 성공해요. 유일 제약이 없다면 여기서 두 대가 나가요.

**코드: 겹친 키를 바로 알아내려고 INSERT를 곧바로 보내요**

```java src=ApprovalStore#add
/** 바로 INSERT를 보내요. 키가 겹치면 커밋할 때가 아니라 여기서 알 수 있어요. */
void add(Approval approval) {
    em.persist(approval);
    em.flush();
}
```

**정확히 말하면** 유일 제약은 **둘째 기록을 막을 뿐, 답을 정해 주지는 않아요.** 이 DB 오류를 그대로 돌려주면 이미 성공한 사람이 500을 받아요. 되돌리고, 새 트랜잭션에서 첫 기록을 찾고, 자전거가 같은지 비교해야 약속한 답이 돼요.

> [!quote]- 실행 기록 원본: 같은 키의 다른 자전거(T4)와 겹친 재전송(T7)
> **나중에 다른 자전거로**
>
> ```text out=34-version-T4
> 요청1     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 요청2     409 KEY_REUSED
>   트랜잭션 1: 키 조회 1행, rollback
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U1 k1 B17 v8]
> ```
>
> **동시에 다른 자전거로**. 진 쪽의 B18은 바꿨다가 되돌아왔어요.
>
> ```text out=34-version-T4b
> 요청1     409 KEY_REUSED
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 실패(SQLIntegrityConstraintViolationException), rollback
>   트랜잭션 2: 키 조회 1행, rollback
> 요청2     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 커밋된 상태 A/B17=AVAILABLE·7 A/B18=HELD·8 B/B17=AVAILABLE·7, 승인 [R1 U1 k1 B18 v8]
> ```
>
> **동시에 같은 자전거로**
>
> ```text out=34-version-T7
> 요청1     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 요청2     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 0행, rollback
>   트랜잭션 2: 키 조회 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U1 k1 B17 v8]
> ```

#### 권한은 처음 승인을 돌려주기 전에도 확인해요

U1은 A 지역만 쓸 수 있어요. B 지역의 자전거를 요청하면 **SQL을 하나도 보내지 않고** 403이에요. 있는 자전거든 없는 자전거든 응답이 똑같아서, 다른 지역에 무엇이 있는지 알아낼 수 없어요.

재전송이라고 건너뛰지 않아요. 처음 승인한 뒤에 권한을 잃은 사람이 같은 키로 옛 결과를 꺼내 볼 수 있으니까요.

> [!quote]- 실행 기록 원본: 다른 지역의 자전거(T5)
> `요청1`은 B 지역에 있는 B17, `요청2`는 없는 자전거예요.
>
> ```text out=34-version-T5
> 요청1     403 TENANT_FORBIDDEN
>   (SQL 없음)
> 요청2     403 TENANT_FORBIDDEN
>   (SQL 없음)
> 커밋된 상태 A/B17=AVAILABLE·7 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 []
> ```

#### 처리가 길면 "처리 중"을 먼저 남겨야 해요

![[jpa-34-7_처리_중인_키를_예약하는_표.svg]]

지금의 승인은 DB 안에서 금방 끝나요. 그래서 겹친 요청은 **DB의 잠금을 기다렸다가** 첫 결과를 받아요. 실습은 10초를 넘으면 포기하게 했어요.

잠금장치를 열거나 카드사를 부르는 일은 달라요. 몇 초씩 걸리는 동안 커넥션과 잠금을 붙잡을 수 없어요. 이때는 성공 기록과 별도로 **처리 중**이라는 줄을 먼저 커밋해요.

| 정해야 하는 것 | 이렇게 정해요 | 빼먹으면 |
|---|---|---|
| 처리 중에 또 온 요청 | 기다려 달라는 409와 다시 물어볼 시각 | 같은 일을 두 번 시작해요 |
| 기한 | 가장 오래 걸리는 일보다 길게 | 아직 하는 중인데 다른 서버가 이어받아요 |
| 기한이 지난 줄 | 외부에 결과를 물어보고 완료하거나 이어받기 | 서버가 죽은 뒤로 그 키는 영원히 처리 중이에요 |
| 외부 호출의 키 | 같은 멱등 키를 그대로 넘기기 | 이어받을 때 두 번 결제돼요 |

**이 표는 설계만 했고 실행하지 않았어요.** 실습의 승인 표에는 성공한 것만 있어요.

**정확히 말하면** 같은 키를 다른 내용으로 다시 쓴 요청에 어떤 상태 코드를 줄지는 약속하기 나름이에요. 이 교재의 API는 409로 정했어요. 표준을 만들고 있는 IETF 초안은 422를, 아직 처리 중일 때는 409를 권해요. 2026년 12월 기준으로 아직 초안이에요.

#### 세 방법은 기다리는 자리가 달라요

![[jpa-34-8_진_사람이_알게_되는_때.svg]]

세 방법 모두 같은 시험을 통과했어요. 승인하는 코드는 그대로 두고 `BikeHolder`만 갈아 끼웠어요.

| | 버전 검사 | 조건부 변경 | 먼저 잠그기 |
|---|---|---|---|
| 읽는 것 | 엔티티 | 상태와 버전, 값 두 개 | 엔티티, `for update`로 |
| 버전을 올리는 쪽 | Hibernate | 우리가 쓴 `versionNo + 1` | Hibernate |
| 0행을 알리는 방법 | 예외가 나요 | 숫자 0. **우리가 확인해야 해요** | 정상 흐름에서는 0행이 없어요 |
| `@PreUpdate` 같은 콜백 | 불려요 | 안 불려요 | 불려요 |
| 이미 읽어 둔 엔티티 | 값이 맞아요 | 옛 값이 남아요 | 값이 맞아요 |
| 졌을 때 | 되돌리고 다시 | 되돌리고 다시 | 기다렸다가 바로 거절 |

돌멩이 서비스는 **버전 검사**를 골랐어요. 한 자전거에 두 사람이 몰리는 일이 드물고, 규칙이 `Bike.hold()` 한 곳에 있으며, 확인을 빼먹어도 예외가 나기 때문이에요. 같은 줄에 요청이 계속 몰리면 재시도가 쌓이니 먼저 잠그기가 나아요. 어느 쪽이 빠른지는 재지 않았어요.

> [!note]- 더 깊이: 나머지 두 방법의 코드
> **조건부 변경**. 바뀐 줄 수를 확인하고, 0행의 이유는 단정하지 않아요.
>
> ```java src=ConditionalBikeHolder#conditional
> @Override
> public int hold(BikeId id) {
>     Snapshot seen = bikes.look(id).orElseThrow(BikeNotFoundException::new);
>     probe.reached(ApprovalProbe.Step.BIKE_READ);
>     if (seen.state() != BikeState.AVAILABLE) throw new BikeUnavailableException(id);
>     int changed = bikes.holdIf(id, seen.versionNo());
>     if (changed == 1) return seen.versionNo() + 1;
>     // 0행의 이유는 여기서 단정하지 않아요. 새 트랜잭션에서 처음부터 다시 확인하게 해요
>     throw new OptimisticLockingFailureException("읽은 뒤에 자전거가 바뀌었어요");
> }
> ```
>
> ```java src=BikeRepository#hold-if
> @Modifying
> @Query("""
>         update Bike b
>         set b.bikeState = HELD, b.versionNo = b.versionNo + 1
>         where b.id = :id and b.bikeState = AVAILABLE
>           and b.versionNo = :expectedVersion""")
> int holdIf(@Param("id") BikeId id,
>            @Param("expectedVersion") int expectedVersion);
> ```
>
> **먼저 잠그기**. 3초까지만 기다려요.
>
> ```java src=LockingBikeHolder#locking
> @Override
> public int hold(BikeId id) {
>     // 다른 사람이 잠갔으면 여기서 기다려요
>     Bike bike = bikes.findLocked(id).orElseThrow(BikeNotFoundException::new);
>     probe.reached(ApprovalProbe.Step.BIKE_READ);
>     bike.hold();
>     bikes.flush();
>     return bike.getVersionNo();
> }
> ```
>
> ```java src=BikeRepository#lock
> @Lock(LockModeType.PESSIMISTIC_WRITE)           // 읽으면서 행을 잠가요
> @QueryHints(@QueryHint(                         // 3초까지만 기다려요
>         name = "jakarta.persistence.lock.timeout", value = "3000"))
> @Query("select b from Bike b where b.id = :id")
> Optional<Bike> findLocked(@Param("id") BikeId id);
> ```

> [!quote]- 실행 기록 원본: 두 방법의 SQL과 경쟁 결과
> **조건부 변경의 SQL**
>
> ```text out=34-conditional-sql
>  1  select a1_0.approval_id,a1_0.tenant_id,a1_0.bike_id,a1_0.held_version,a1_0.idem_key,a1_0.operation_name,a1_0.rider_id
>       from approval a1_0
>       where a1_0.tenant_id=? and a1_0.rider_id=? and a1_0.operation_name=? and a1_0.idem_key=?
>       바인딩 A | U1 | APPROVE | k1  → 읽은 행 0
>  2  select b1_0.bike_state,b1_0.version_no
>       from bike b1_0
>       where (b1_0.bike_id,b1_0.tenant_id)=(?,?)
>       바인딩 B17 | A  → 읽은 행 1
>  3  update bike b1_0
>       set bike_state='HELD',version_no=(b1_0.version_no+1)
>       where (b1_0.bike_id,b1_0.tenant_id)=(?,?) and b1_0.bike_state='AVAILABLE' and b1_0.version_no=?
>       바인딩 B17 | A | 7  → 바뀐 행 1
>  4  insert into approval (bike_id,held_version,idem_key,operation_name,rider_id,approval_id,tenant_id)
>       values (?,?,?,?,?,?,?)
>       바인딩 B17 | 8 | k1 | APPROVE | U1 | R1 | A  → 바뀐 행 1
>  5  [commit]
> ```
>
> **조건부 변경의 경쟁**
>
> ```text out=34-conditional-T3
> 요청1     409 BIKE_UNAVAILABLE
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 0행, rollback
>   트랜잭션 2: 키 조회 0행, 자전거 조회 1행, rollback
>   트랜잭션 3: 키 조회 0행, commit
> 요청2     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U2 k2 B17 v8]
> ```
>
> **먼저 잠그기의 SQL**
>
> ```text out=34-locking-sql
>  1  select a1_0.approval_id,a1_0.tenant_id,a1_0.bike_id,a1_0.held_version,a1_0.idem_key,a1_0.operation_name,a1_0.rider_id
>       from approval a1_0
>       where a1_0.tenant_id=? and a1_0.rider_id=? and a1_0.operation_name=? and a1_0.idem_key=?
>       바인딩 A | U1 | APPROVE | k1  → 읽은 행 0
>  2  select b1_0.bike_id,b1_0.tenant_id,b1_0.bike_state,b1_0.version_no
>       from bike b1_0
>       where (b1_0.bike_id,b1_0.tenant_id)=(?,?)
>      
>       for update of b1_0
>       바인딩 B17 | A  → 읽은 행 1
>  3  update bike
>       set bike_state=?,version_no=?
>       where bike_id=? and tenant_id=? and version_no=?
>       바인딩 HELD | 8 | B17 | A | 7  → 바뀐 행 1
>  4  insert into approval (bike_id,held_version,idem_key,operation_name,rider_id,approval_id,tenant_id)
>       values (?,?,?,?,?,?,?)
>       바인딩 B17 | 8 | k1 | APPROVE | U1 | R1 | A  → 바뀐 행 1
>  5  [commit]
> ```
>
> **먼저 잠그기의 경쟁**
>
> ```text out=34-locking-T3
> 요청1     409 BIKE_UNAVAILABLE
>   트랜잭션 1: 키 조회 0행, 자전거 잠금 조회 1행, rollback
>   트랜잭션 2: 키 조회 0행, commit
> 요청2     201 R1 버전 8
>   트랜잭션 1: 키 조회 0행, 자전거 잠금 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
> 커밋된 상태 A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 [R1 U2 k2 B17 v8]
> ```

#### 겹치는 순간은 기다리지 말고 만들어요

두 스레드를 동시에 출발시키기만 하면 대부분 한쪽이 먼저 끝나요. 시험은 초록인데 경쟁은 일어나지 않은 거예요. 그래서 **둘 다 읽은 자리에서 만나게** 했어요.

**코드: 두 요청이 모두 읽은 다음에 출발해요**

```java src=ApprovalScenarios#meet
/** 두 요청이 모두 "아직 아무도 안 가져갔다"를 본 뒤에 출발하게 해요. 다시 시도할 때는 기다리지 않아요. */
void meetOnce() {
    // 먼저 잠그는 방식은 둘째 요청이 자전거를 읽지 못하고 기다려요.
    // 그래서 키를 확인한 자리에서 만나요
    Step where = holdBy.equals("locking") ? Step.KEY_CHECKED : Step.BIKE_READ;
    CyclicBarrier both = new CyclicBarrier(2);
    Set<String> met = ConcurrentHashMap.newKeySet();
    Script.scene = (worker, step) -> {
        if (step == where && met.add(worker))
            both.await(5, TimeUnit.SECONDS);  // 상대가 안 오면 5초 뒤에 실패해요
    };
}
```

| 시험의 규칙 | 어기면 |
|---|---|
| 시험 메서드에 `@Transactional`을 붙이지 않아요 | 준비한 자전거가 커밋되지 않아 다른 연결에 안 보여요 |
| 요청마다 스레드, 트랜잭션, `EntityManager`가 따로예요 | `EntityManager`는 여러 스레드가 함께 쓰면 안 돼요 |
| 기다리는 곳마다 제한 시간이 있어요 | 상대가 안 오면 시험이 영원히 멈춰요 |
| 커넥션 풀이 동시에 도는 요청보다 커요 | 풀에서 기다리는 것을 잠금으로 착각해요 |
| 끝난 뒤 새 연결에서 JDBC로 확인해요 | 메모리의 객체만 보고 커밋됐다고 믿어요 |

> [!note]- 더 깊이: 요청마다 스레드를 나누고, 커밋된 것을 읽는 코드
> ```java src=ApprovalScenarios#workers
> /** 요청마다 스레드 하나예요. EntityManager도 엔티티도 나누지 않고, 결과 값만 돌려줘요. */
> private static final class Worker {
>     private final Thread thread;
>     private volatile Reply reply;
>     private volatile Throwable failure;
> 
>     Worker(String name, Callable<Reply> work) {
>         thread = Thread.ofPlatform().name(name).start(() -> {
>             try { reply = work.call(); } catch (Throwable e) { failure = e; }
>         });
>     }
> 
>     Reply join() {
>         try { thread.join(Duration.ofSeconds(20)); }
>         catch (InterruptedException e) { throw new IllegalStateException(e); }
>         if (thread.isAlive()) {
>             thread.interrupt();
>             throw new IllegalStateException("20초 안에 끝나지 않았어요");
>         }
>         if (failure != null) throw new IllegalStateException(failure);
>         return reply;
>     }
> }
> ```
>
> ```java src=ApprovalScenarios#committed
> /** 모든 요청이 끝난 뒤 새 연결에서 JDBC로 읽어요. 영속성 컨텍스트를 거치지 않아요. */
> String committed() {
>     return SqlTrace.verify(() -> tx.execute(status -> {
>         List<String> bikes = jdbc.queryForList("""
>                 select concat(tenant_id, '/', bike_id, '=', bike_state, '·', version_no)
>                 from bike order by tenant_id, bike_id""", String.class);
>         List<String> approvals = jdbc.queryForList("""
>                 select concat(approval_id, ' ', rider_id, ' ', idem_key, ' ',
>                               bike_id, ' v', held_version)
>                 from approval order by approval_id""", String.class);
>         return String.join(" ", bikes) + ", 승인 " + approvals;
>     }));
> }
> ```

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| 버튼을 막아 두 번 못 누르게만 해요 | 앱과 통신망이 스스로 다시 보내기도 해요 | 화면이 키를 만들고 서버가 기억해요 |
| 다시 보낼 때마다 새 키를 만들어요 | 서버에는 전혀 다른 요청이에요 | 버튼 한 번에 키 하나, 재전송은 같은 키 |
| 키를 조회만 하고 유일 제약은 안 둬요 | 겹친 요청은 둘 다 "없음"을 봐요 | 제약을 두고, 위반하면 새 트랜잭션에서 찾아요 |
| 키를 먼저 따로 커밋해요 | 승인이 실패해도 키가 남아 다시 못 해요 | 승인과 같은 트랜잭션에 넣거나 처리 중을 관리해요 |
| `@Transactional` 메서드 안에서 예외를 잡고 다시 해요 | 이미 되돌리기로 정해진 트랜잭션이에요 | 재시도는 트랜잭션 바깥에서 해요 |

#### 더 나은 선택

| 상황 | 먼저 써 볼 방법 | 비용 |
|---|---|---|
| 드물게 겹치고 금방 끝나는 일 | 버전 검사 + 성공 기록의 유일 제약 | 진 쪽이 처음부터 다시 해요 |
| 숫자 하나를 줄이는 일(재고) | 조건부 변경 | 콜백과 읽어 둔 엔티티를 따로 챙겨요 |
| 같은 줄에 계속 몰리는 일 | 먼저 잠그기 | 줄을 서는 동안 커넥션을 붙잡아요 |
| 외부를 부르는 일 | 처리 중 줄 + 외부에도 같은 키 | 기한과 복구를 직접 만들어야 해요 |

아직 미뤄도 되는 것은 별도의 분산 잠금이에요. 지켜야 할 줄이 DB 하나에 있으면 DB의 조건과 제약으로 충분해요. 키를 언제 지울지는 처음부터 정해요. 지운 뒤에 온 재전송은 새 요청이 되니, 다시 보낼 수 있는 기간보다 오래 남겨요.

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 승인 표에서 키의 유일 제약을 지우고, 같은 키로 B17과 B18을 동시에 요청하면 무엇이 커밋될까요? 다음에 같은 키로 다시 보내면 무슨 일이 생길까요? [[#^ex-34|연습문제 34]] · [[#^sol-34|해설 34]]

**면접 질문**: "사용자가 결제 버튼을 두 번 눌렀어요. 한 번만 처리되게 하려면 어떻게 하나요?"
- 꼬리 질문: 유일 제약이 있는데도 왜 새 트랜잭션에서 다시 조회해야 하나요?
- 꼬리 질문: 커밋 전에 실패한 것과 커밋한 뒤 응답을 잃은 것을 어떻게 나눠 시험하나요?
- 답과 채점 기준: [[#^iv-34|면접 질문 34]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 서로 다른 명령의 경쟁은 조건부 갱신의 영향 행 수로 승자를 정하고, 같은 명령의 재전송은 멱등 키로 찾아 최초 결과를 돌려줘요.
2. 상태 변경과 승인 기록을 한 트랜잭션에 넣고, 충돌이나 유일 제약 위반 뒤에는 롤백한 다음 새 트랜잭션에서 이유를 다시 조회해요.
3. 동시성 시험은 겹치는 순서를 직접 만들고, 요청마다 트랜잭션을 나누고, 끝난 뒤 새 연결로 커밋된 행을 확인해요.

**다음 장으로 넘어갈 기준**: 0행이 나온 네 가지 이유를 말하고, 각각 어떤 답을 돌려줄지 그림 없이 고를 수 있으면 돼요.

#### 출처

- 버전 검사와 잠금: [Jakarta Persistence 3.2 명세 3.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2052), [Hibernate 7.4 사용자 안내서 Locking](https://docs.hibernate.org/orm/7.4/userguide/html_single/#locking-optimistic)
- 기다린 UPDATE가 조건을 다시 보는 규칙: [PostgreSQL 17 Transaction Isolation](https://www.postgresql.org/docs/17/transaction-iso.html), [MySQL 8.4 InnoDB Locks Set by SQL Statements](https://dev.mysql.com/doc/refman/8.4/en/innodb-locks-set.html)
- 멱등 키 헤더: [IETF 초안 The Idempotency-Key HTTP Header Field](https://datatracker.ietf.org/doc/html/draft-ietf-httpapi-idempotency-key-header) 09판(2026년 11월, 초안)의 2.4절과 2.7절
- 직접 실행: `Ch34VersionTest` 11개, `Ch34ConditionalTest` 10개, `Ch34LockingTest` 10개를 MySQL 8.4와 PostgreSQL 17에서 실행했어요

---

### 35장. 이 기능에 JPA를 어디까지 적용할까? ^jpa-35

#### 먼저 답부터

**규칙이 있는 한 건을 바꿀 때 쓰고, 보여 주기만 하거나 한꺼번에 많이 바꿀 때는 SQL에 가깝게 가요.**

![[jpa-35-1_다섯_가지_일과_도구.svg]]

- 도구는 서비스마다 하나가 아니라 **하는 일마다** 골라요.
- 섞어 쓰는 것은 흔해요. 대신 **넘어가는 자리**에서 지킬 것이 있어요.
- 무엇을 고르든 저장됐는지는 **커밋된 뒤의 표**가 말해 줘요.

#### 어떤 일이 있었나요

> 월요일 아침에 신고 세 건이 함께 왔어요. "대여소 이름을 바꿨는데 그대로예요." "대여 목록이 너무 느려요." "한 번 눌렀는데 두 대가 빌려졌어요." 누군가 말했어요. "역시 JPA가 문제네요. 다 걷어 내죠."

이 장을 마치면 신고마다 볼 증거를 고르고, 기능마다 JPA를 쓸지 말지를 이유와 함께 정할 수 있어요.

먼저 알면 좋은 것: 앞의 모든 장이에요. 필요한 곳마다 어느 장인지 적어 뒀어요.

#### 눈으로 따라가기: 신고 세 건은 서로 다른 문제였어요

![[jpa-35-2_신고_세_건의_증거.svg]]

셋 모두 JPA를 걷어 내도 그대로 남는 문제예요. JDBC로 바꿔도 트랜잭션을 잘못 묶으면 저장이 안 되고, 대여마다 결제를 물으면 느리고, 화면이 새 키를 만들면 두 대가 나가요.

##### 실행 직전: "이름이 그대로예요"의 원인은 하나일까요?

이름을 바꾸는 코드를 세 가지로 잘못 써 봤어요. 끝나고 읽은 이름은 셋 다 "가람역"이에요. 무엇을 보면 셋을 나눌 수 있을까요?

##### 실행 직후: 결과는 같아도 남긴 증거가 달라요

| 원인 | `UPDATE` | 끝 | 저장된 이름 |
|---|---|---|---|
| 트랜잭션 밖에서 바꿈 | **0번** | commit | 가람역 |
| 바꾼 뒤 예외가 남 | 1번 | **rollback** | 가람역 |
| 옛 화면이 다시 저장함 | **2번** | commit, commit | 가람역 |
| 제대로 저장함 | 1번 | commit | 중앙역 |

트랜잭션 밖에서 바꾼 경우의 commit은 읽기만 한 트랜잭션이 끝난 표시예요. **commit이 보인다고 내 변경이 저장된 것은 아니에요.**

**코드: 저장도 커밋도 됐는데 옛 이름이 되는 경우**

```java src=Ch35JudgeTest#stale-form
tx.executeWithoutResult(s -> em.find(Station.class, S1).rename("중앙역"));
// 아까 열어 둔 화면이 옛 이름을 통째로 보내요
tx.executeWithoutResult(s -> em.merge(new Station(S1, "가람역")));
```

**정확히 말하면** 옛 화면이 덮어쓴 경우는 SQL도 커밋도 정상이라, 로그 한 건만 봐서는 찾을 수 없어요. 같은 대여소를 바꾼 **다른 요청**까지 봐야 해요. 화면이 읽은 버전을 함께 보내게 하면 저장하는 순간에 거절할 수 있어요([[#^jpa-26|버전 검사, 26장]]).

> [!note]- 더 깊이: 나머지 두 원인의 코드
> **트랜잭션이 끝난 객체를 바꿈**
>
> ```java src=Ch35JudgeTest#no-tx
> Station station = tx.execute(s -> em.find(Station.class, S1));
> station.rename("중앙역");           // 트랜잭션이 이미 끝났어요
> ```
>
> **UPDATE를 보낸 다음 예외가 남**
>
> ```java src=Ch35JudgeTest#failed
> assertThatThrownBy(() -> tx.executeWithoutResult(s -> {
>     em.find(Station.class, S1).rename("중앙역");
>     em.flush();
>     throw new IllegalStateException("알림을 보내지 못했어요");
> })).isInstanceOf(IllegalStateException.class);
> ```

> [!quote]- 실행 기록 원본: 원인마다 남은 증거와, 두 대가 빌려진 승인 기록
> ```text out=35-rename
> 원인 | UPDATE | 끝 | 새 트랜잭션에서 읽은 이름
> 트랜잭션 밖에서 바꿈 | 0번 | commit | 가람역
> 바꾼 뒤 예외가 남 | 1번 | rollback | 가람역
> 옛 화면이 다시 저장함 | 2번 | commit, commit | 가람역
> 제대로 저장함 | 1번 | commit | 중앙역
> ```
>
> **두 대가 빌려진 신고의 승인 기록** (자전거, 이용자, 키)
>
> ```text out=35-double
> B17 | U1 | k1
> B18 | U1 | k2
> ```

#### 증거를 보는 순서를 정해 두면 추측이 줄어요

| 신고 | 차례로 물어봐요 | 답이 가리키는 곳 |
|---|---|---|
| 이름이 그대로예요 | `UPDATE`가 나갔나? | 안 나갔으면 트랜잭션 밖이거나 관리하지 않는 객체예요 |
| | 끝이 commit인가? | rollback이면 그 뒤에 난 예외를 찾아요 |
| | 그 뒤에 다른 `UPDATE`가 있나? | 있으면 옛 값으로 덮어쓴 거예요 |
| | 표는 새 이름인가? | 새 이름이면 저장이 아니라 캐시나 화면의 문제예요 |
| 목록이 느려요 | SQL이 몇 번인가? | 화면의 줄 수만큼 늘면 [[#^jpa-21\|N+1이에요(21장)]] |
| | DB가 몇 줄을 읽었나? | 돌려준 줄보다 훨씬 많으면 [[#^jpa-33\|인덱스예요(33장)]] |
| 두 대가 빌려졌어요 | 두 승인의 키가 같은가? | 다르면 화면이 새 키를 만들었고, 같으면 유일 제약이 없는 거예요 |
| | 자전거가 같은가? | 같은 자전거가 두 번이면 버전 조건을 봐요 |

맨 처음 질문이 모두 **셀 수 있는 것**이에요. "느린 것 같다", "가끔 안 된다"를 숫자로 바꾸면 고친 뒤에도 같은 것을 다시 셀 수 있어요.

#### 규칙 없이 많이 옮기는 일은 DB 안에서 끝내요

![[jpa-35-3_9만_건을_옮기는_세_방법.svg]]

셋 다 옮긴 결과는 9만 건, 9,000만 원으로 같았어요. 차이는 **데이터가 앱까지 왔다 가는지**예요. `INSERT … SELECT`에서 앱은 명령만 보내고 끝난 줄 수만 받아요. 엔티티로 옮기면 객체를 만들고, 바뀌었는지 비교할 원본까지 남겨요.

**코드: 번호의 구간마다 DB 안에서 옮겨요**

```java src=Ch35MoveTest#by-sql
static void bySql(Chunk c) {
    Lab.jdbc.update("""
            insert into rental_archive
            select tenant_id, rental_id, station_id, rider_id,
                   started_utc, fee_krw
            from rental
            where tenant_id = ? and ride_state = 'CLOSED'
              and rental_id > ? and rental_id <= ?""",
            c.tenant(), c.after(), c.until());
}
```

그래도 엔티티로 옮길 때가 있어요. 옮기면서 **자바에 있는 규칙**(요금 계산, 암호화)을 거쳐야 하면 SQL로 규칙을 다시 쓰는 것이 더 위험해요. 9만 건에 4초면 밤에 한 번 하는 일로는 충분하기도 해요.

**정확히 말하면** 한 문장으로 한꺼번에 옮기지 않고 구간을 나눈 데에는 이유가 있어요. MySQL은 기본 격리 수준에서 `INSERT … SELECT`가 **읽은 원본 줄도 잠가요.** 그동안 그 대여를 고치려는 사람이 기다려요. 나눠서 커밋하면 짧게 기다리고, 실패해도 그 구간부터 다시 할 수 있어요([[#^jpa-28|다시 시작하기, 28장]]).

> [!note]- 더 깊이: "1,000건씩 끊기"가 매번 5만 줄을 정렬했어요
> 처음에는 `order by rental_id limit 1000`으로 나눴어요. MySQL은 이 SQL에서 지역의 인덱스를 골라, 1,000건을 얻으려고 남은 5만 줄을 **묶음마다** 정렬하겠다는 계획을 세웠어요. 번호의 구간으로 바꾸니 기본 키에서 800줄만 읽어요. PostgreSQL은 두 SQL 모두 기본 키를 썼어요.
>
> **구간을 만드는 규칙**. 번호가 고르게 이어지는 실습 데이터라서 쓸 수 있어요.
>
> ```java src=Ch35MoveTest#chunk
> /** 번호의 구간 하나예요. 구간마다 커밋해서 오래 붙잡지 않아요. */
> record Chunk(String tenant, String after, String until) {}
> 
> static List<Chunk> chunks() {
>     return Stream.of("A", "B").flatMap(tenant -> IntStream.range(0, 100)
>             .mapToObj(k -> new Chunk(tenant,
>                     k == 0 ? "" : "R%06d".formatted(k * 1_000 - 1),
>                     "R%06d".formatted(k * 1_000 + 999)))).toList();
> }
> ```
>
> **MySQL이 세운 계획**
>
> ```text out=35-chunk
> [정렬해서 1,000건씩 끊기]
> -> Limit: 1000 row(s) (예상 줄 1000)
>     -> Sort: rental.rental_id, limit input to 1000 row(s) per chunk (예상 줄 50060)
>         -> Filter: (rental.ride_state = 'CLOSED') (예상 줄 50060)
>             -> Index lookup on rental using tenant_id (tenant_id='A'), with index condition: (rental.rental_id > 'R050000') (예상 줄 50060)
> [번호의 구간으로 나누기]
> -> Filter: ((rental.ride_state = 'CLOSED') and (rental.tenant_id = 'A') and (rental.rental_id > 'R050000') and (rental.rental_id <= 'R051000')) (예상 줄 80)
>     -> Index range scan on rental using PRIMARY over (tenant_id = 'A' AND 'R050000' < rental_id <= 'R051000') (예상 줄 800)
> ```

> [!note]- 더 깊이: 엔티티와 JDBC로 옮기는 코드
> **엔티티로 읽고 저장**
>
> ```java src=Ch35MoveTest#by-entity
> static void byEntity(EntityManager em, Chunk c) {
>     em.getTransaction().begin();
>     em.createQuery("""
>             select r from Rental r
>             where r.id.tenantId = :tenant and r.rideState = CLOSED
>               and r.id.rentalId > :after and r.id.rentalId <= :until""", Rental.class)
>             .setParameter("tenant", c.tenant())
>             .setParameter("after", c.after()).setParameter("until", c.until())
>             .getResultList().forEach(r -> em.persist(new ArchivedRental(r)));
>     em.getTransaction().commit();
>     em.clear();                              // 다음 구간 전에 비워요
> }
> ```
>
> **값만 읽고 JDBC로 묶어 저장**
>
> ```java src=Ch35MoveTest#by-jdbc
> static void byJdbc(Chunk c) {
>     Lab.tx.executeWithoutResult(s -> {
>         List<Object[]> rows = Lab.jdbc.query("""
>                 select tenant_id, rental_id, station_id, rider_id,
>                        started_utc, fee_krw
>                 from rental
>                 where tenant_id = ? and ride_state = 'CLOSED'
>                   and rental_id > ? and rental_id <= ?""", (rs, i) -> new Object[] {
>                 rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
>                 rs.getObject(5, LocalDateTime.class), rs.getInt(6)},
>                 c.tenant(), c.after(), c.until());
>         Lab.jdbc.batchUpdate("insert into rental_archive values (?,?,?,?,?,?)", rows);
>     });
> }
> ```

> [!quote]- 실행 기록 원본: 두 DB에서 9만 건을 옮긴 시간
> **MySQL 8.4**
>
> ```text out=35-move
> 옮긴 것: 90,000건, 90,000,000원
> 방법 | 중앙값 ms | 할당 KB
> 엔티티로 읽고 저장 | 3,739 | 1,351,117
> 값만 읽고 JDBC로 묶어 저장 | 1,939 | 462,697
> INSERT … SELECT | 1,044 | 2,912
> ```
>
> **PostgreSQL 17**
>
> ```text out=postgres/35-move
> 옮긴 것: 90,000건, 90,000,000원
> 방법 | 중앙값 ms | 할당 KB
> 엔티티로 읽고 저장 | 2,257 | 427,707
> 값만 읽고 JDBC로 묶어 저장 | 1,043 | 95,247
> INSERT … SELECT | 491 | 457
> ```

#### 어긋난 기록은 SQL로 찾고, 고칠 때는 규칙을 거쳐요

![[jpa-35-4_짝이_없는_줄만_찾아요.svg]]

코드가 맞아도 데이터는 어긋날 수 있어요. 누가 DB를 직접 고치거나, 예전 버전의 버그가 남긴 줄이 있어요. 그래서 **정상이면 0줄이 나오는 SQL**을 밤마다 돌려요.

**코드: 규칙이 깨진 줄만 돌려주는 검사**

```java src=Ch35JudgeTest#check
/** 규칙이 깨진 줄만 돌려줘요. 정상이면 빈 목록이에요. */
static final String CHECK = """
        select '승인 없는 확보' as rule_name, b.bike_id as target_id
        from bike b
        where b.tenant_id = ? and b.bike_state = 'HELD'
          and not exists (select 1 from approval a
                          where a.tenant_id = b.tenant_id
                            and a.bike_id = b.bike_id
                            and a.held_version = b.version_no)
        union all
        select '요금보다 많은 결제', r.rental_id
        from rental r
        join payment_attempt p on p.tenant_id = r.tenant_id
                              and p.rental_id = r.rental_id
                              and p.pay_state = 'CAPTURED'
        where r.tenant_id = ?
        group by r.rental_id, r.fee_krw
        having sum(p.amount_krw) > coalesce(r.fee_krw, 0)
        order by 1, 2""";
```

찾은 줄은 한 문장으로 고치지 않아요. B18은 승인을 만들어야 할 수도, 자전거를 돌려놔야 할 수도 있어요. 사람이 이유를 확인하고 **한 건씩 엔티티의 규칙을 거쳐** 고쳐요. 더 받은 돈의 환불처럼 DB 밖의 일이 따라오기도 해요.

**정확히 말하면** 검사는 이미 벌어진 일을 찾을 뿐이에요. DB 제약으로 막을 수 있는 규칙은 제약이 먼저예요. 여러 표를 함께 봐야 해서 제약으로 못 쓰는 규칙만 검사로 남겨요. 검사하는 순간에 진행 중인 요청을 잘못 잡지 않으려면 SQL 하나로 같은 시점을 읽어요.

> [!quote]- 실행 기록 원본: 정상일 때와 두 곳을 깨뜨린 뒤
> 자전거 B18을 승인 없이 `HELD`로 바꾸고, 다 낸 R03에 1,000원을 한 번 더 넣었어요.
>
> ```text out=35-check
> B17을 정상으로 승인한 뒤  []
> B18과 R03을 깨뜨린 뒤     [승인 없는 확보: B18, 요금보다 많은 결제: R03]
> ```

#### 섞어 쓸 때는 넘어가는 자리를 지켜요

![[jpa-35-7_넘어갈_때_할_일.svg]]

영속성 컨텍스트는 SQL이 한 일을 모르고, SQL은 아직 안 나간 변경을 몰라요.

| 넘어가는 자리 | 안 지키면 | 지킬 것 |
|---|---|---|
| 엔티티를 바꾼 다음 JDBC로 읽기 | 옛 값을 읽어요 ([[#^jpa-06\|06장에서 실행]]) | 읽기 전에 `flush()` |
| SQL로 바꾼 다음 엔티티로 읽기 | 이미 읽어 둔 옛 객체가 나와요 ([[#^jpa-27\|27장에서 실행]]) | 바꾸기 전에 `flush()`, 바꾼 뒤에 `clear()` |
| SQL로 바꾸기 | 버전, 수정 시각, 콜백을 건너뛰어요 | SQL에 버전과 수정 시각도 적어요 |
| 두 도구의 저장을 함께 확정하기 | 한쪽만 커밋돼요 | 같은 `DataSource`와 같은 트랜잭션 관리자를 써요 |

#### 네 가지만 물으면 도구가 정해져요

![[jpa-35-5_도구를_정하는_네_질문.svg]]

두 사람이 같은 줄을 두고 겨루면 어느 길이든 **버전이나 조건**을 더해요. 다시 보낼 수 있는 요청이면 **키와 유일 제약**을 더해요. 이 둘은 도구를 고르는 문제가 아니에요.

#### 틀리기 쉬운 경우

| 잘못된 사용 | 왜 틀리나 | 이렇게 고쳐요 |
|---|---|---|
| "JPA를 쓰니까 SQL은 안 써요" | 통계를 엔티티로 더하면 객체 수천 개로 숫자 몇 줄을 만들어요 | 하는 일마다 골라요 |
| "느리니까 JPA를 걷어 내요" | N+1은 JDBC로 짜도 똑같이 생겨요 | SQL의 횟수와 읽은 줄부터 세요 |
| 한 건 수정도 `UPDATE` 문으로 써요 | 빈 이름 검사 같은 규칙이 SQL마다 흩어져요 | 엔티티의 메서드를 거쳐요 |
| 정합성 검사가 찾은 줄을 SQL로 한꺼번에 고쳐요 | 이유가 다른 줄을 같은 방법으로 덮어요 | 이유를 확인하고 한 건씩 고쳐요 |
| 처음부터 캐시, 읽기 전용 DB, Querydsl을 다 넣어요 | 지금 없는 문제를 위해 어긋날 자리만 늘려요 | 숫자로 필요가 보일 때 하나씩 넣어요 |

#### 더 나은 선택

| 하는 일 | 돌멩이 서비스의 선택 | 바꿀 때 | 함께 드는 비용 |
|---|---|---|---|
| 이름 바꾸기 | 엔티티와 변경 감지 | 수천 건을 같은 값으로 바꿀 때 | 먼저 한 번 읽어요 |
| 자전거 확보 | 엔티티 + 버전 + 멱등 키 | 한 줄에 계속 몰리면 먼저 잠그기 | 진 쪽이 다시 해요 |
| 대여 목록 | DTO 조회와 이어 읽기 | 조건이 자주 바뀌면 Querydsl | 화면마다 조회가 늘어요 |
| 하루 매출 | SQL 하나 | 이 조회가 느려지면 집계 표 | 열이 바뀌면 SQL도 고쳐요 |
| 지난 대여 옮기기 | 구간마다 `INSERT … SELECT` | 자바의 규칙이 필요하면 엔티티 | 진행 위치를 따로 적어요 |
| 어긋난 기록 찾기 | 0줄이 정상인 SQL | 제약으로 막을 수 있게 되면 제약 | 밤마다 돌리고 봐야 해요 |

**JPA를 아예 안 써도 되는 때**도 있어요. 표가 몇 개뿐이고 규칙이 거의 없거나, 하는 일이 대부분 통계와 이관이라면 JDBC만으로 더 단순해요.

#### 처음 질문으로 돌아가요

이 책은 "`save` 없이 이름을 바꿨는데 정말 저장됐을까?"로 시작했어요.

![[jpa-35-6_처음_질문의_세_증거.svg]]

**답은 "커밋됐다면 네"예요.** 자바 객체의 이름은 세 번 모두 바뀌었어요. `UPDATE`는 두 번 나갔어요. 저장된 것은 한 번이에요. 그 뒤의 장들은 이 세 칸이 각각 왜, 언제 달라지는지를 배운 거예요.

| 칸 | 언제 달라지나 | 배운 곳 |
|---|---|---|
| 자바 객체 | 관리 중인지, 옛 값인지 | [[#^top-2\|생명주기(2부)]] |
| 나간 SQL | 매핑, 관계의 주인, 조회 방법, 로딩 | [[#^top-3\|매핑(3부)]], [[#^top-4\|관계(4부)]], [[#^top-5\|조회(5부)]], [[#^top-6\|로딩(6부)]] |
| 커밋된 것 | 트랜잭션의 경계, 다른 사람과의 경쟁 | [[#^top-7\|경계와 동시성(7부)]] |

#### 스스로 확인하기

**직접 바꿔 볼 과제**: 정합성 검사에 "반납했는데 **덜 낸** 대여"를 찾는 규칙을 더하세요. 무료 대여 R05와 아직 타고 있는 R06은 나오면 안 되고, 한 번도 안 낸 대여는 나와야 해요. [[#^ex-35|연습문제 35]] · [[#^sol-35|해설 35]]

**면접 질문**: "프로젝트에서 JPA를 어디까지 쓰고, 어디서 SQL을 직접 썼나요? 기준은 무엇이었나요?"
- 꼬리 질문: JPA와 JDBC를 한 트랜잭션에서 섞을 때 무엇을 조심해야 하나요?
- 꼬리 질문: 수십만 건을 옮기는 작업을 엔티티로 하면 무엇이 문제이고, 그래도 엔티티를 쓴다면 언제인가요?
- 답과 채점 기준: [[#^iv-35|면접 질문 35]]

**핵심 세 문장** (첫 화면의 세 줄을 가리고, 이유까지 말해 보세요)
1. 자바의 규칙을 거치는 변경은 엔티티로, 읽기 전용 화면은 DTO로, 집계와 대량 변경은 SQL로 해요. 기준은 손대는 행의 수와 규칙의 유무예요.
2. 영속성 컨텍스트와 직접 실행한 SQL은 서로의 변경을 모르므로, SQL 앞에서 `flush`, 벌크 변경 뒤에 `clear`가 필요해요.
3. 문제를 진단할 때는 객체의 값, 실행된 SQL, 트랜잭션의 끝, 커밋된 행을 따로 확인하고, 그 증거로 원인을 하나씩 지워요.

**책을 덮어도 좋은 기준**: 내가 아는 서비스의 기능 다섯 개에 도구를 하나씩 고르고, 각각 무엇이 달라지면 바꿀지 적었으면 돼요.

#### 출처

- 읽은 원본 줄도 잠그는 `INSERT … SELECT`: [MySQL 8.4 Locks Set by SQL Statements](https://dev.mysql.com/doc/refman/8.4/en/innodb-locks-set.html)
- 벌크 변경과 영속성 컨텍스트: [Jakarta Persistence 3.2 명세 4.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5587)
- 커밋할 때 변경이 반영되는 약속: [같은 명세 3.3.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1955)
- 직접 실행: `Ch35JudgeTest` 4개, `Ch35MoveTest` 2개를 MySQL 8.4와 PostgreSQL 17에서 실행했어요. 이관 시간은 DB를 하나씩 따로 실행해 쟀고, 환경은 33장과 같아요. 원본 줄의 잠금은 문서로 확인했고 실행하지는 않았어요

---

---

## JPA 실습 안내 ^top-10



> [!abstract] 명령 하나로 실험하고, 남은 기록을 읽어요
> 테스트가 일회용 DB를 띄우고, 실험을 돌리고, 결과를 `기록/` 폴더에 적은 다음 DB를 지워요. 따로 설치할 DB는 없어요.

### 준비물 ^lab-need

| 준비물 | 확인하는 명령 | 이렇게 나오면 돼요 |
|---|---|---|
| Java 21 | `java -version` | `21`로 시작해요. 다른 버전이면 Gradle이 21을 찾다가 멈출 수 있어요 |
| Docker | `docker version` | `Server` 부분도 보여야 해요. 없으면 Docker가 꺼진 거예요 |
| 인터넷 | - | 처음 한 번 라이브러리와 DB 이미지를 받아요 |

Gradle은 설치하지 않아도 돼요. 폴더에 든 `gradlew`가 알맞은 버전을 받아요.

### 첫 실행 ^lab-first

`_실습` 폴더에서 실행해요.

```bash
./gradlew :core:test --tests '*Ch00*'
```

- `:core:test`는 `core` 모듈의 테스트만 돌리라는 뜻이에요.
- `--tests '*Ch00*'`은 이름에 `Ch00`이 든 것만 고르라는 뜻이에요. **숫자만 바꾸면** 다른 장의 실험이 돼요.
- Windows에서는 `./gradlew` 대신 `gradlew.bat`을 써요. 이 파일은 넣어 두었지만 **Windows에서 직접 돌려 보지는 못했어요.**

`BUILD SUCCESSFUL`이 나오면 `기록/mysql/00-A1.txt`를 여세요. 책에 접혀 있던 실행 기록이에요.

### 바꿔 가며 쓰는 명령 ^lab-commands

| 하고 싶은 일 | 명령 |
|---|---|
| 한 장의 실험 | `./gradlew :core:test --tests '*Ch24*'` |
| 실험 하나만 | `./gradlew :core:test --tests '*Ch00RenameTest.a2*'` |
| PostgreSQL로 | 끝에 `-Pdb=postgres` |
| 전부 | `./gradlew test --continue` |
| 속도 재기만(오래 걸려요) | `./gradlew :measure:test` |
| 띄워 둔 DB로 빠르게 되풀이 | `docker compose up -d` 다음, 끝에 `-PdbHost=localhost` |
| 띄운 DB 치우기 | `docker compose down -v` |

기록은 DB마다 `기록/mysql`과 `기록/postgres`에 나뉘어요. 다시 실행하면 **덮어써요.** 책의 값과 비교하려면 먼저 폴더를 복사해 두세요. 시간을 잰 기록은 컴퓨터마다 달라요.

> [!warning] 실습 전용 DB에만 연결하세요
> 테스트는 시작할 때마다 표의 자료를 지우고 다시 넣어요. 어떤 실험은 표까지 새로 만들어요. `compose.yaml`의 비밀번호도 실습용이에요. 운영 DB의 주소를 넣으면 안 돼요.

### 모듈 일곱 개 ^lab-modules

| 모듈 | 들어 있는 것 | 따로 둔 이유 |
|---|---|---|
| `core` | 돌멩이 서비스의 엔티티, 저장소, 서비스, API | 책 전체가 쓰는 기본 코드예요 |
| `variants` | 다른 매핑과 일부러 실패하는 예제 | 같은 표를 다르게 매핑한 엔티티가 섞이지 않아요 |
| `enhanced` | 바이트코드 향상을 켠 예제 | 켜면 모듈의 엔티티가 모두 바뀌어요 |
| `querydsl` | Querydsl 검색 | 이 모듈이 실패해도 나머지는 돌아요 |
| `kotlin` | 코틀린 엔티티, 플러그인을 켬 | 자바와 비교해요 |
| `kotlin-plain` | 같은 엔티티, 플러그인을 끔 | 켰을 때와 비교해요 |
| `measure` | 10만 건을 만들고 재는 코드 | 오래 걸려서 필요할 때만 돌려요 |

표를 만드는 SQL은 `core/src/main/resources/db/migration`, 처음 자료는 `db/seed`에 있어요. `JoinCheck.java`는 DB 없이 `java JoinCheck.java`로 돌아가는 작은 검산 프로그램이에요([[#^jpa-32|32장]]).

### 화면 없이 API 불러 보기 ^lab-app

앱을 직접 켜 보고 싶을 때만 해요. 터미널 하나에서 DB와 앱을 켜요.

```bash
docker compose up -d
./gradlew :core:bootRun
```

`Started PebbleApplication`이 보이면 표가 만들어진 거예요. 다른 터미널에서 처음 자료를 넣고 불러요.

```bash
cat core/src/main/resources/db/seed/*.sql | docker compose exec -T mysql mysql -upebble -ppebble --default-character-set=utf8mb4 pebble
curl 'http://localhost:8080/tenants/A/rentals?day=2026-05-18&limit=3'
curl -X POST http://localhost:8080/tenants/A/bikes/B17/approvals -H 'X-Lab-Rider: U1' -H 'Idempotency-Key: k1'
```

- `rentals`를 부르는 명령은 A 지역의 5월 18일 대여를 세 건까지 보여 줘요. `A`, `day`, `limit`을 바꿔 보세요.
- `approvals`를 부르는 명령은 자전거 B17을 빌려요. **그대로 한 번 더 실행하면** 같은 승인 번호가 돌아와요. `k1`을 `k2`로 바꾸면 이미 빌린 자전거라 409가 돌아와요.
- `X-Lab-Rider`는 로그인을 흉내 낸 실습용 머리말이에요. 실제 서비스에서는 로그인 정보로 바꿔야 해요.

끝나면 앱은 `Ctrl+C`, DB는 `docker compose down -v`로 치워요.

### 막히면 여기부터 ^lab-trouble

| 보이는 것 | 까닭 | 할 일 |
|---|---|---|
| `Could not find a valid Docker environment` | Docker가 꺼져 있어요 | Docker를 켜고 `docker version`에서 `Server`를 확인해요 |
| `Cannot find a Java installation … languageVersion=21` | Java 21이 없어요 | 21을 설치하고 `java -version`을 다시 봐요 |
| `기록/`의 파일 이름이 `??`로 보이거나, `java JoinCheck.java`가 파일을 못 찾아요 | 폴더와 파일 이름이 한글인데 터미널의 글자 방식이 UTF-8이 아니에요 | `export LC_ALL=C.UTF-8`을 먼저 실행해요. macOS는 보통 그대로 돼요 |
| `port is already allocated` | 33306이나 35432를 다른 프로그램이 써요 | `compose.yaml`의 앞쪽 숫자를 바꿔요. `-PdbHost`는 원래 포트만 찾으니 그때는 빼고 돌려요 |
| IDE에서 `QRental`이 빨간색 | Q 타입이 아직 안 만들어졌어요 | `./gradlew :querydsl:compileJava`를 한 번 실행해요 |
| 잠금 실험이 10초 멈춰요 | 고장이 아니에요. 기다리는 시간을 보는 실험이에요 | 기다려요 |
| `Ch31ContainerTest`를 건너뛰어요 | `-PdbHost`를 쓰면 일부러 건너뛰어요 | 그 옵션 없이 돌려요 |

### 장마다 돌리는 테스트 ^lab-map

| 장 | 모듈 | 테스트 |
|---|---|---|
| [[#^jpa-00\|00장]] | `:core` | `Ch00RenameTest` |
| [[#^jpa-01\|01장]] | `:core` | `Ch01JdbcAndJpaTest` |
| [[#^jpa-02\|02장]] | `:core` | `Ch02LayersTest`<br>`Ch02LazyConnectionTest` |
| [[#^jpa-03\|03장]] | `:core` | `Ch03ObserveTest` |
| [[#^jpa-04\|04장]] | `:core` | `Ch04IdentityTest` |
| [[#^jpa-05\|05장]] | `:core`, `:variants` | `Ch05SaveTest`<br>`Ch05NewDetectionTest` |
| [[#^jpa-06\|06장]] | `:core`, `:variants`, `:enhanced` | `Ch06FlushTest`<br>`Ch06WriteTest`<br>`EnhancementTest` |
| [[#^jpa-07\|07장]] | `:core`, `:variants` | `Ch07ClearTest`<br>`Ch07StaleMergeTest` |
| [[#^jpa-08\|08장]] | `:variants` | `Ch08EntityTest` |
| [[#^jpa-09\|09장]] | `:variants` | `Ch09IdTest` |
| [[#^jpa-10\|10장]] | `:core`, `:variants` | `Ch10CompositeKeyTest`<br>`Ch10KeyVariantsTest` |
| [[#^jpa-11\|11장]] | `:core`, `:variants` | `Ch11FeeAndMidnightTest`<br>`Ch11TimeTest`<br>`Ch11ValueTest` |
| [[#^jpa-12\|12장]] | `:variants` | `Ch12OwnerTest` |
| [[#^jpa-13\|13장]] | `:core`, `:variants` | `Ch13TenantJoinTest`<br>`Ch13CompositeFkTest` |
| [[#^jpa-14\|14장]] | `:variants` | `Ch14LifecycleTest` |
| [[#^jpa-15\|15장]] | `:variants` | `Ch15StructureTest` |
| [[#^jpa-16\|16장]] | `:core`, `:variants` | `Ch16JpqlTest`<br>`Ch16PathTest` |
| [[#^jpa-17\|17장]] | `:core`, `:variants` | `Ch17DerivedTest`<br>`Ch17RepositoryTest` |
| [[#^jpa-18\|18장]] | `:core` | `Ch18ProjectionTest` |
| [[#^jpa-19\|19장]] | `:core`, `:querydsl` | `Ch19SearchTest`<br>`QuerydslSearchTest` |
| [[#^jpa-20\|20장]] | `:core`, `:variants`, `:enhanced` | `Ch20LazyTest`<br>`Ch20ProxyTest`<br>`EnhancementTest` |
| [[#^jpa-21\|21장]] | `:core`, `:variants` | `Ch21CountTest`<br>`Ch21CacheTest` |
| [[#^jpa-22\|22장]] | `:core`, `:variants` | `Ch22FetchTest`<br>`Ch22CollectionsTest` |
| [[#^jpa-23\|23장]] | `:core`, `:variants` | `Ch23PageTest`<br>`Ch23FetchLimitTest` |
| [[#^jpa-24\|24장]] | `:core` | `Ch24RollbackTest` |
| [[#^jpa-25\|25장]] | `:core` | `Ch25PropagationTest` |
| [[#^jpa-26\|26장]] | `:core` | `Ch26VersionTest` |
| [[#^jpa-27\|27장]] | `:core`, `:variants` | `Ch27BulkTest`<br>`Ch27DeleteTest` |
| [[#^jpa-28\|28장]] | `:variants` | `Ch28BatchTest` |
| [[#^jpa-29\|29장]] | `:core`, `:variants` | `Ch29OsivClosedTest`<br>`Ch29OsivOpenTest`<br>`Ch29QueryCacheTest` |
| [[#^jpa-30\|30장]] | `:kotlin`, `:kotlin-plain`, `:variants` | `Ch30KotlinTest`<br>`Ch30PlainKotlinTest`<br>`Ch30AuditTest`<br>`Ch30MigrationTest`<br>`Ch30SoftDeleteTest` |
| [[#^jpa-31\|31장]] | `:core`, `:variants` | `Ch31ContainerTest`<br>`Ch31DataJpaTest`<br>`Ch31TestStylesTest`<br>`Ch31H2Test` |
| [[#^jpa-32\|32장]] | `:core` | `Ch32StatsTest` |
| [[#^jpa-33\|33장]] | `:measure` | `Ch33IndexTest`<br>`Ch33InsertTest`<br>`Ch33ListTest`<br>`Ch33SpeedTest` |
| [[#^jpa-34\|34장]] | `:core` | `Ch34ConditionalTest`<br>`Ch34LockingTest`<br>`Ch34VersionTest` |
| [[#^jpa-35\|35장]] | `:core`, `:measure` | `Ch35JudgeTest`<br>`Ch35MoveTest` |

연습문제의 답은 `Exercise`로 시작하는 테스트에 있어요. 모든 관측은 `core/src/testFixtures`의 `SqlTrace`가 JDBC 층에서 적어요. 무엇을 세고 무엇을 세지 않는지는 [[#^jpa-03|03장]]에서 설명했어요.

---

## JPA 연습문제 ^top-11



> [!abstract] 장마다 하나씩, 36문제예요
> 장을 읽은 다음 **예상을 먼저 적고** 실행하세요. 예상이 빗나간 문제가 다시 읽을 장이에요.

- **입력**은 처음에 놓는 값이에요. 따로 적지 않으면 실습의 시드 자료 그대로예요.
- **적을 답**은 무엇을 몇 개 써야 하는지예요. 답의 값은 해설에만 있어요.
- **이러면 실패**는 스스로 채점하는 기준이에요.

답을 확인하는 테스트는 해설마다 적었어요. 처음 실행한다면 [[#^top-10|실습 안내]]부터 보세요.

### 1부. 코드 두 줄에서 시작하기

#### 00. flush 한 줄을 지우면 ^ex-00

`UPDATE`를 보낸 뒤 롤백하는 실험에서 `em.flush()` 한 줄만 지워요. 어느 `assert`가 실패할까요? 끝난 뒤의 이름은 달라질까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch00RenameTest`의 `a2_flushThenRollback` |
| 입력 | A 지역 S1의 이름 `가람역` → `가람역 2번 출구`, 끝은 롤백 |
| 적을 답 | 같은 트랜잭션에서 읽은 이름, `UPDATE` 횟수, 끝난 뒤의 이름. 세 칸 |
| 이러면 실패 | "이름이 그대로니까 똑같은 실험이에요"라고 답하면 실패예요. 과정이 달라요 |

[[#^sol-00|해설 00]] · 배운 곳 [[#^jpa-00|00장]]

#### 01. 열 하나가 늘면 몇 군데를 고칠까 ^ex-01

`station` 표에 주소 열이 하나 늘어요. JDBC 코드와 JPA 코드에서 고칠 곳을 각각 세어 보세요.

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch01JdbcAndJpaTest`의 `StationRow`·`find`·`updateName`, 그리고 `Station` 엔티티 |
| 입력 | `address VARCHAR(100) NULL` 열 하나. 읽고 고칠 수 있어야 해요 |
| 적을 답 | 고칠 곳의 목록과 개수 두 개 |
| 이러면 실패 | "JPA는 표도 저절로 바뀌어요"라고 답하면 실패예요. 이 교재는 표를 Flyway로만 바꿔요 |

[[#^sol-01|해설 01]] · 배운 곳 [[#^jpa-01|01장]]

#### 02. 트랜잭션 하나로 감싸면 ^ex-02

트랜잭션 없이 두 번 찾는 실험을 `tx.executeWithoutResult`로 감싸요. 연결 획득, 커밋, `SELECT` 횟수와 `first == second`는 어떻게 바뀔까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch02LayersTest`에서 저장소의 `findById`를 두 번 부르는 부분 |
| 입력 | 키 `A/S1`을 두 번 |
| 적을 답 | 네 칸짜리 표 하나. 감싸기 전과 뒤 |
| 이러면 실패 | "커밋이 한 번이니까 `SELECT`는 두 번이에요"라고 답하면 실패예요 |

[[#^sol-02|해설 02]] · 배운 곳 [[#^jpa-02|02장]]

#### 03. 로그가 말해 주는 것과 말해 주지 않는 것 ^ex-03

`save` 없이 커밋하는 실험의 이름을 여러분이 정한 값으로 바꿔 실행하세요. 그런 다음 SQL 로그만 보고 알 수 있는 것과 알 수 없는 것을 나눠 보세요.

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch00RenameTest`의 `a1_dirtyCheckingThenCommit` |
| 입력 | 1~40자의 이름 |
| 적을 답 | 기록 파일 `_실습/기록/mysql/00-A1.txt`의 바뀐 두 줄, 그리고 두 칸짜리 표 |
| 이러면 실패 | 코드의 이름만 바꾸고 `assertThat(...)`의 이름을 그대로 두면 테스트가 실패해요. 빈 이름은 `rename`이, 41자 이상은 DB가 거절해요 |

[[#^sol-03|해설 03]] · 배운 곳 [[#^jpa-03|03장]]

### 2부. 객체의 생명주기와 트랜잭션 안의 상태

#### 04. 두 번 찾는 사이에 비우면 ^ex-04

같은 대여소를 두 번 찾는 사이에 `em.clear()`를 넣어요. `==`와 `SELECT` 횟수는 어떻게 바뀔까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch04IdentityTest`의 `find` 두 번 |
| 입력 | 키 `A/S1`을 두 번, 그 사이에 `em.clear()` |
| 적을 답 | `==`의 결과, `equals`로 비교한 키, `SELECT` 횟수 |
| 이러면 실패 | "같은 행이니까 `==`는 true예요"라고 답하면 실패예요 |

[[#^sol-04|해설 04]] · 배운 곳 [[#^jpa-04|04장]]

#### 05. 새것 표시를 지우지 않으면 ^ex-05

`Persistable`을 구현한 메모에서 `@PostLoad`를 지워요. 이미 있는 메모를 읽어 고친 다음 `save`하면 어떻게 될까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch05NewDetectionTest`의 `PersistableMemo` |
| 입력 | DB에 `m1 = 처음`. 읽어서 `수정`으로 바꾸고 `save` |
| 적을 답 | `isNew()`의 값, 나간 SQL의 종류, DB에 남은 글 |
| 이러면 실패 | "읽어 온 것이니까 `UPDATE`가 나가요"라고 답하면 실패예요 |

[[#^sol-05|해설 05]] · 배운 곳 [[#^jpa-05|05장]]

#### 06. 어떤 조회가 먼저 flush를 부를까 ^ex-06

대여소 이름을 바꾼 뒤 대여의 수를 세요. 조건이 없을 때와 `r.station.nameKo = '가람역'`일 때, `UPDATE`가 먼저 나가는 쪽은 어디일까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch06FlushTest`의 조회 직전 flush 실험 |
| 입력 | S1의 이름을 `새 이름`으로 바꾸고 JPQL 하나를 실행 |
| 적을 답 | 조회 전 `UPDATE` 횟수와 조회 결과를 두 쌍 |
| 이러면 실패 | "JPQL은 늘 flush해요"라고 답하면 실패예요 |

[[#^sol-06|해설 06]] · 배운 곳 [[#^jpa-06|06장]]

#### 07. 떼어 낸 것과 다시 읽은 것 ^ex-07

두 대여소의 이름을 바꾸고 하나만 `detach`한 뒤 커밋하면 `UPDATE`는 몇 번일까요? 하나를 `flush` 없이 `refresh`하면요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch07ClearTest`의 `detach`와 `refresh` 실험 |
| 입력 | S1과 S2의 이름을 모두 바꾸고, S1에만 `detach` 또는 `refresh` |
| 적을 답 | 두 실험의 `UPDATE` 횟수와 두 대여소의 저장된 이름 |
| 이러면 실패 | "`refresh`는 바꾼 값을 DB에 새로 쓰는 일이에요"라고 답하면 실패예요 |

[[#^sol-07|해설 07]] · 배운 곳 [[#^jpa-07|07장]]

### 3부. 정확한 엔티티와 키 설계

#### 08. getter에서 setter로 옮기면 나아질까 ^ex-08

이름의 앞뒤 공백을 지우는 `strip()`을 getter에서 setter로 옮겨요. 읽기만 했을 때 `UPDATE`는 몇 번 나갈까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch08EntityTest`의 `GetterStop`(getter로 값을 읽고 쓰는 엔티티) |
| 입력 | DB에 ` 가람역 `(앞뒤 공백 포함 5자). `find`만 두 번, 트랜잭션도 두 번 |
| 적을 답 | 첫 번째와 두 번째 읽기의 `UPDATE` 횟수, DB에 남은 이름의 길이 |
| 이러면 실패 | "getter가 깨끗해졌으니 0번이에요"라고 답하면 실패예요 |

[[#^sol-08|해설 08]] · 배운 곳 [[#^jpa-08|08장]]

#### 09. 번호를 하나씩 받으면 ^ex-09

`allocationSize`를 1로 바꾸고 다섯 건을 저장하면 `nextval`은 몇 번 나갈까요? DB의 시퀀스는 1씩 느는데 `allocationSize = 50`이면요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch09IdTest`의 시퀀스 엔티티. PostgreSQL에서만 돌아요 |
| 입력 | 새 엔티티 5개. 그리고 `increment by 1`로 만든 시퀀스 |
| 적을 답 | `nextval`과 `INSERT` 횟수, 두 번째 경우의 시작 결과 |
| 이러면 실패 | "50개씩 받아 쓰니 더 빨라져요"라고 답하면 실패예요. 간격이 서로 맞을 때만 그래요 |

[[#^sol-09|해설 09]] · 배운 곳 [[#^jpa-09|09장]]

#### 10. 번호만으로 묶으면 누가 합쳐질까 ^ex-10

결제를 대여별로 묶을 때 `RentalId` 대신 대여 번호 문자열만 써요. 어떤 대여가 합쳐질까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch10CompositeKeyTest`와 같은 시드 자료 |
| 입력 | 성공한 결제 5건. A 지역과 B 지역에 모두 `R02`가 있어요 |
| 적을 답 | `R02`의 금액. 두 방법의 결과를 나란히 |
| 이러면 실패 | B 지역이 없는 자료로만 시험해서 "두 방법이 같아요"라고 답하면 실패예요 |

[[#^sol-10|해설 10]] · 배운 곳 [[#^jpa-10|10장]]

#### 11. 끝을 포함하면 어느 대여가 두 번 셀까 ^ex-11

월별 대여를 셀 때 `>= :from and < :until`을 `between :from and :until`로 바꿔요. 6월과 7월을 더하면 몇 건일까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch11FeeAndMidnightTest`의 월 경계 실험 |
| 입력 | `T-3`은 한국 시각 6월 30일 23:59:59, `T-4`는 7월 1일 00:00:00 |
| 적을 답 | 두 방법의 6월 목록, 7월 목록, 더한 수 |
| 이러면 실패 | "0시 정각은 드무니까 괜찮아요"라고 답하면 실패예요. 자정에 도는 일괄 작업은 0시 정각을 만들어요 |

[[#^sol-11|해설 11]] · 배운 곳 [[#^jpa-11|11장]]

### 4부. 관계의 주인과 변경 전파

#### 12. 목록에서만 빼면 ^ex-12

자전거의 `rack`은 그대로 두고 `rack.cycles.remove(cycle)`만 해요. 외래키는 어떻게 될까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch12OwnerTest`의 `Rack`과 `Cycle` |
| 입력 | 거치대 1에 자전거 1대. 목록에서만 빼고 커밋 |
| 적을 답 | `UPDATE` 횟수, `Cycle.rack_id`의 값, 새로 읽은 목록의 크기 |
| 이러면 실패 | "목록에서 뺐으니 `null`이 돼요"라고 답하면 실패예요 |

[[#^sol-12|해설 12]] · 배운 곳 [[#^jpa-12|12장]]

#### 13. 대여소만 A로 거르면 ^ex-13

지역을 빠뜨린 조인에서 `where`를 `s.tenant_id = 'A'`로만 바꿔요. 몇 행이 나올까요? 왜 맞다고 할 수 없을까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch13TenantJoinTest`의 조인 실험 |
| 입력 | A 지역의 대여는 7건, B 지역의 대여는 `R02` 1건. 두 지역 모두 `S1`이 있어요 |
| 적을 답 | 행 수, 그리고 A의 것이 아닌 행이 있는지 |
| 이러면 실패 | 행 수만 적고 어느 지역의 대여인지 보지 않으면 실패예요 |

[[#^sol-13|해설 13]] · 배운 곳 [[#^jpa-13|13장]]

#### 14. `orphanRemoval`만 끄면 ^ex-14

초안과 사진의 관계에서 `orphanRemoval = true`만 지우고 `cascade = ALL`은 남겨요. 목록에서 사진을 뺄 때와 초안을 지울 때 각각 어떻게 될까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch14LifecycleTest`의 `Draft`와 `Photo` |
| 입력 | 초안 하나에 사진 3장 |
| 적을 답 | 세 경우의 `DELETE`·`UPDATE` 횟수와 남은 사진 수. 목록에서만 빼기, 주인 쪽도 끊기, 초안 지우기 |
| 이러면 실패 | "`ALL`에 `REMOVE`가 있으니 뺀 사진도 지워져요"라고 답하면 실패예요 |

[[#^sol-14|해설 14]] · 배운 곳 [[#^jpa-14|14장]]

#### 15. 자식 타입으로 조회하면 ^ex-15

상속을 `JOINED`로 매핑했어요. 자식 타입 `JSingle`로 조회할 때와 부모 타입 `JPass`로 조회할 때, 조인은 각각 몇 번일까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch15StructureTest`의 이용권 상속 예제. 자식은 둘(`JSingle`, `JMonth`) |
| 입력 | 1회권 하나 |
| 적을 답 | 두 JPQL의 조인 횟수 |
| 이러면 실패 | "`JOINED`는 늘 자식 수만큼 조인해요"라고 답하면 실패예요 |

[[#^sol-15|해설 15]] · 배운 곳 [[#^jpa-15|15장]]

### 5부. 조회를 설계하는 도구

#### 16. 정렬에서만 건너가도 ^ex-16

`select`에는 `c.id`만 두고 `order by c.rack.name`으로 정렬해요. 거치대가 없는 자전거도 나올까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch16PathTest`의 `Rack`과 `Cycle` |
| 입력 | 거치대가 있는 자전거 1대, 없는 자전거 1대 |
| 적을 답 | 행 수와 SQL의 조인 종류 |
| 이러면 실패 | "고르는 열이 아니니 결과는 그대로예요"라고 답하면 실패예요 |

[[#^sol-16|해설 16]] · 배운 곳 [[#^jpa-16|16장]]

#### 17. 밑줄 하나의 차이 ^ex-17

`findByStationId`와 `findByStation_Id`를 만들어요. 파라미터 타입과 `where`는 어떻게 다를까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Rental` 엔티티. `stationId` 필드와 `station` 연관이 함께 있어요 |
| 입력 | `"S1"`, 그리고 `new StationId("A", "S1")` |
| 적을 답 | 두 메서드의 파라미터 타입, `where`에 들어간 열, 건수 |
| 이러면 실패 | "이름만 다르고 같은 조회예요"라고 답하면 실패예요 |

[[#^sol-17|해설 17]] · 배운 곳 [[#^jpa-17|17장]]

#### 18. 조건을 어디에 두느냐 ^ex-18

대여소별 청구액 쿼리에서 `r.rideState = CLOSED`를 `on`에서 `where`로 옮겨요. 어느 대여소가 사라질까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch18ProjectionTest`의 청구액 쿼리 |
| 입력 | 5월 18일(한국 날짜). S3에는 타는 중인 대여만, S4에는 대여가 없어요 |
| 적을 답 | 대여소와 청구액의 목록 두 개, 사라진 까닭 두 가지 |
| 이러면 실패 | 사라진 대여소만 적고 S3과 S4의 까닭을 나누지 않으면 실패예요 |

[[#^sol-18|해설 18]] · 배운 곳 [[#^jpa-18|18장]]

#### 19. 글자가 규칙이 되지 않게 ^ex-19

대여소 이름에 들어간 글자로 찾는 조건을 더해요. 사용자가 `%`나 `_`를 적으면 어떻게 해야 할까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch19SearchTest`의 검색 조건 |
| 입력 | 이름이 `50% 할인역`인 대여소를 하나 더하고, `%`로 검색 |
| 적을 답 | 그대로 넣었을 때와 이스케이프했을 때의 목록 |
| 이러면 실패 | 값을 파라미터로 묶었으니 안전하다고만 답하면 실패예요. SQL 주입은 막지만 `like`의 규칙 문자는 그대로 살아 있어요 |

[[#^sol-19|해설 19]] · 배운 곳 [[#^jpa-19|19장]]

### 6부. 로딩과 N+1과 페이지네이션

#### 20. 문자열에 붙이기만 했는데 ^ex-20

`"대여소 " + rental.getStation()`을 실행해요. `Station`에는 `toString`이 없어요. `SELECT`가 나갈까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch20LazyTest`의 "보려고 한 행동이 쿼리를 만들어요" 실험 |
| 입력 | 대여 `A/R02`를 읽은 직후 |
| 적을 답 | 추가 `SELECT` 횟수, 찍힌 글자의 모양 |
| 이러면 실패 | "`toString`을 안 만들었으니 필드를 안 읽고, 그래서 0번이에요"라고 답하면 실패예요 |

[[#^sol-20|해설 20]] · 배운 곳 [[#^jpa-20|20장]]

#### 21. 식으로 세는 쿼리 수 ^ex-21

대여 1,000건, 대여소 40곳, 배치 크기 100이에요. 대여소 이름과 결제 시도를 모두 읽으면 쿼리는 몇 번일까요? 배치를 끄면요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch21CountTest`의 세는 방법 |
| 입력 | 6월 대여 1,000건을 대여소 40곳에 고르게 |
| 적을 답 | 계산식 두 개와 실제로 센 수 |
| 이러면 실패 | `1 + 1,000`이나 `1 + 1,000 + 1,000`이라고 답하면 실패예요. 단건 연관은 서로 다른 대여소의 수로 세요 |

[[#^sol-21|해설 21]] · 배운 곳 [[#^jpa-21|21장]]

#### 22. 둘 다 Set으로 바꾸면 ^ex-22

결제 3건과 사진 4장을 함께 fetch join해요. `charges`도 `Set`으로 바꾸면 결제는 몇 개, SQL이 읽은 행은 몇 행일까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch22CollectionsTest`의 곱집합 실험 |
| 입력 | 대여 1건, 결제 3건, 사진 4장 |
| 적을 답 | SQL이 읽은 행, 결제 수, 사진 수 |
| 이러면 실패 | "중복이 없어졌으니 해결됐어요"라고 답하면 실패예요 |

[[#^sol-22|해설 22]] · 배운 곳 [[#^jpa-22|22장]]

#### 23. 방향이 섞인 커서 ^ex-23

정렬을 "시각은 최신부터, 같은 시각이면 번호가 작은 것부터"로 바꿔요. 커서 조건은 어떻게 될까요? `(시각, 번호) < (…)`로 쓸 수 있을까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch23PageTest`의 이어 읽기 쿼리 |
| 입력 | A 지역의 반납된 대여 6건, 2건씩. R03과 R04의 시각이 같아요 |
| 적을 답 | 세 페이지의 번호와, 한 번에 비교했을 때 빠지는 번호 |
| 이러면 실패 | 첫 페이지만 확인하면 실패예요. 시각이 같은 두 건의 **사이에** 커서를 놓아야 드러나요 |

[[#^sol-23|해설 23]] · 배운 곳 [[#^jpa-23|23장]]

### 7부. 쓰기 경계와 동시성

#### 24. 이미 나간 UPDATE도 되돌아갈까 ^ex-24

예외를 던지기 직전에 `flush`를 불러 `UPDATE`를 먼저 내보내요. DB의 이름은 무엇일까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch24RollbackTest`의 `renameThenUnchecked` |
| 입력 | `가람역` → `중앙역`, `flush`, 그다음 `IllegalStateException` |
| 적을 답 | 나간 SQL의 순서, 끝난 뒤의 이름 |
| 이러면 실패 | "`UPDATE`가 나갔으니 중앙역이에요"라고 답하면 실패예요 |

[[#^sol-24|해설 24]] · 배운 곳 [[#^jpa-24|24장]]

#### 25. 스스로를 기다리는 두 트랜잭션 ^ex-25

바깥이 S1의 이름을 바꾸고 `flush`했어요. 안쪽의 `REQUIRES_NEW`도 S1의 이름을 바꾸면 무슨 일이 얼마나 걸려 일어날까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch25PropagationTest`의 새 트랜잭션 실험 |
| 입력 | 같은 행 하나. 잠금을 기다리는 시간은 10초로 정해 뒀어요 |
| 적을 답 | 걸린 시간, 예외의 이름, 끝난 뒤의 이름 |
| 이러면 실패 | "같은 스레드니까 잠금을 이미 가졌어요"라고 답하면 실패예요 |

[[#^sol-25|해설 25]] · 배운 곳 [[#^jpa-25|25장]]

#### 26. 응답에 담을 버전은 언제 읽을까 ^ex-26

`bike.hold()` 직후와 `flush()` 직후의 버전을 찍어요. 응답에 버전을 담는다면 언제 읽어야 할까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch26VersionTest`의 자전거 확보 |
| 입력 | 버전이 7인 자전거 `A/B17` |
| 적을 답 | 두 시점의 버전 |
| 이러면 실패 | `hold()` 직후의 값을 응답에 담으면 실패예요. 화면이 옛 버전을 들고 다음 수정에서 늘 충돌해요 |

[[#^sol-26|해설 26]] · 배운 곳 [[#^jpa-26|26장]]

#### 27. 비운 뒤에 옛 변수를 고치면 ^ex-27

대여를 읽어 두고 `flush` → 할인 벌크 → `clear`를 한 다음, 처음의 변수로 대여소를 바꿔요. 무엇이 커밋될까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch27BulkTest`의 할인 벌크 |
| 입력 | `A/R03`(대여소 S1, 요금 1,000원). 100원 할인 뒤 대여소를 S4로 |
| 적을 답 | 관리 중인지, 커밋된 대여소와 요금 |
| 이러면 실패 | "`clear`까지 했으니 안전해요"라고 답하면 실패예요 |

[[#^sol-27|해설 27]] · 배운 곳 [[#^jpa-27|27장]]

### 8부. 운영 가능한 코드로 다듬기

#### 28. 진행 위치를 따로 적으면 ^ex-28

100건을 복사하고 커밋한 다음, 진행 위치는 다른 트랜잭션에 적어요. 그 사이에 서버가 꺼졌다면 다시 시작했을 때 어떻게 될까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch28BatchTest`의 이어서 복사하기 |
| 입력 | 옮길 자료 200건, 100건씩. 첫 묶음을 커밋한 직후에 꺼짐 |
| 적을 답 | 꺼진 직후의 새 표 건수와 진행 위치, 다시 시작한 결과 |
| 이러면 실패 | "위치가 0이니 처음부터 다시 하면 돼요"라고만 답하면 실패예요. 이미 100건이 들어 있어요 |

[[#^sol-28|해설 28]] · 배운 곳 [[#^jpa-28|28장]]

#### 29. 카드 목록을 조회 한 번으로 ^ex-29

최근 대여 카드 4장을 `SELECT` 한 번으로 만들어 보세요. 결제가 없는 대여의 성공액은 0이어야 해요.

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `OsivScenarios`의 `recentCards` |
| 입력 | A 지역의 대여. 최신순 4건, 시각이 같으면 번호가 큰 것부터 |
| 적을 답 | 카드 4장(번호, 대여소 이름, 시각, 요금, 성공액)과 `SELECT` 횟수 |
| 이러면 실패 | 결제를 `join`해서 카드가 늘거나 줄면 실패예요. 타는 중인 R06의 요금은 0이 아니라 `null`이어야 해요 |

[[#^sol-29|해설 29]] · 배운 곳 [[#^jpa-29|29장]]

#### 30. 너무 일찍 조이면 ^ex-30

열을 늘리고 채운 다음, 옛 앱이 글을 하나 더 저장했어요. 바로 `NOT NULL`로 바꾸면 어떻게 될까요? 성공시키려면 무엇을 먼저 해야 할까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch30MigrationTest`의 세 단계 이관 |
| 입력 | 공지 1건을 채운 뒤, 옛 앱이 `category` 없이 1건을 더 저장 |
| 적을 답 | 바로 바꾼 결과, 다시 채운 뒤의 결과, 그 뒤 옛 앱이 저장한 결과 |
| 이러면 실패 | 순서에서 "옛 앱을 모두 내린다"가 빠지면 실패예요 |

[[#^sol-30|해설 30]] · 배운 곳 [[#^jpa-30|30장]]

#### 31. 초록인데 저장은 안 되는 서비스 ^ex-31

이름을 바꾸는 서비스에 `@Transactional(readOnly = true)`를 붙여요. 되돌리고 비우는 시험과 진짜로 커밋하는 시험은 각각 무엇을 보여 줄까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch31TestStylesTest`의 시험 방식 비교 |
| 입력 | `가람역` → `중앙역` |
| 적을 답 | 두 시험이 읽은 이름과 통과 여부 |
| 이러면 실패 | "`flush`와 `clear`를 했으니 확실해요"라고 답하면 실패예요 |

[[#^sol-31|해설 31]] · 배운 곳 [[#^jpa-31|31장]]

### 9부. 돌멩이 서비스 통합 실전

#### 32. 언제 결제됐는지 묻는다면 ^ex-32

정산팀이 "그날 **결제된** 금액"을 달라고 해요. 지금 표로 구할 수 있을까요? 무엇이 더 필요하고 숫자는 어떻게 달라질까요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `payment_attempt` 표. 결제 시각을 담는 열이 없어요 |
| 입력 | 성공한 결제 4건에 시각을 더해요. P03만 한국 시각으로 19일이에요 |
| 적을 답 | 18일과 19일에 결제된 금액, 그리고 18일에 시작한 대여의 결제액 |
| 이러면 실패 | 대여의 시작 시각으로 대신 구해 2,200원이라고 답하면 실패예요 |

[[#^sol-32|해설 32]] · 배운 곳 [[#^jpa-32|32장]]

#### 33. 시각을 앞에 둔 인덱스 ^ex-33

목록용 인덱스를 `(tenant_id, started_utc, rental_id)`로 바꾸면 첫 20건을 위해 대여를 몇 줄 읽을까요? 대여가 없는 대여소 `S9`라면요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch33IndexTest`. 대여 10만 건 |
| 입력 | A 지역, 2월 첫 주, 반납된 대여, 최신순 20건 |
| 적을 답 | 대여소마다, 인덱스마다 읽은 줄의 수 |
| 이러면 실패 | "둘 다 인덱스를 타니까 같아요"라고 답하면 실패예요 |

[[#^sol-33|해설 33]] · 배운 곳 [[#^jpa-33|33장]]

#### 34. 유일 제약이 없다면 ^ex-34

승인 표에서 키의 유일 제약을 지우고, 같은 키로 B17과 B18을 동시에 요청해요. 무엇이 커밋될까요? 같은 키로 또 보내면요?

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch34VersionTest`. 두 요청이 모두 키를 확인한 다음에 저장하게 맞춰 뒀어요 |
| 입력 | 이용자 U1, 키 `k1`, 자전거 B17과 B18 |
| 적을 답 | 두 요청의 응답, 자전거 두 대의 상태, 같은 키의 승인 수, 다시 보낸 결과 |
| 이러면 실패 | "먼저 키를 조회하니 하나는 거절돼요"라고 답하면 실패예요. 둘 다 0행을 보고 지나가요 |

[[#^sol-34|해설 34]] · 배운 곳 [[#^jpa-34|34장]]

#### 35. 덜 낸 대여를 찾는 규칙 ^ex-35

정합성 검사에 "반납했는데 **덜 낸** 대여"를 찾는 규칙을 더하세요.

| 항목 | 내용 |
|---|---|
| 바꿀 곳 | `Ch35JudgeTest`의 정합성 검사 |
| 입력 | A 지역의 시드. 무료 대여 R05, 타는 중인 R06, 한 번도 안 낸 R01과 R07이 있어요 |
| 적을 답 | 대여 번호와 모자란 금액의 목록 |
| 이러면 실패 | R05나 R06이 나오거나 R01과 R07이 빠지면 실패예요. 실패한 결제 P01을 더해도 실패예요 |

[[#^sol-35|해설 35]] · 배운 곳 [[#^jpa-35|35장]]

---

## JPA 연습문제 해설 ^top-12



> [!abstract] 답, 바꾼 코드, 실제 결과를 나란히 놓았어요
> 36문제 가운데 34문제의 결과는 실습의 테스트가 MySQL 8.4에서 남긴 기록이에요. 시퀀스 문제(09)만 PostgreSQL 17의 기록이고, 열을 세는 문제(01)만 실행하지 않고 코드를 읽어 셌어요. 나머지도 PostgreSQL에서 같은 답이 나오는지 함께 확인했어요.

### 1부. 코드 두 줄에서 시작하기

#### 00. flush 한 줄을 지우면 ^sol-00

**답: `UPDATE`가 1번이라는 `assertThat(updates).isEqualTo(1)`이 실패해요. 끝난 뒤의 이름은 둘 다 `가람역`이에요.**

**바꾼 코드**

```java src=ExercisePart1To3Test#ex00
tx.executeWithoutResult(status -> {
    em.find(Station.class, S1).rename("가람역 2번 출구");
    // em.flush()를 지웠어요
    String inside = SqlTrace.verify(() -> jdbc.queryForObject(
            "select name_ko from station "
                    + "where tenant_id = 'A' and station_id = 'S1'", String.class));
    status.setRollbackOnly();
});
```

**결과**

```text out=ex-00
같은 트랜잭션에서 읽은 이름 = 가람역, UPDATE 0번
끝난 뒤의 이름 = 가람역, UPDATE 0번
```

| | `flush`가 있을 때 | 지웠을 때 |
|---|---|---|
| 같은 트랜잭션에서 읽은 이름 | 가람역 2번 출구 | **가람역** |
| `UPDATE` | 1번 | **0번** |
| 끝난 뒤의 이름 | 가람역 | 가람역 |

롤백될 트랜잭션은 커밋 직전의 flush도 하지 않아요. 그래서 바뀐 값이 DB로 한 번도 가지 않았어요. **마지막 결과만 비교하면 이 차이를 놓쳐요.**

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart1To3Test"`

[[#^ex-00|문제 00]] · 배운 곳 [[#^jpa-00|00장]]

#### 01. 열 하나가 늘면 몇 군데를 고칠까 ^sol-01

**답: 표를 바꾸는 이관 파일은 둘 다 하나 필요해요. 자바 쪽은 JDBC가 다섯 곳, JPA가 한 곳이에요.**

| 고칠 곳 | JDBC | JPA |
|---|---|---|
| 표에 열을 더하는 Flyway 파일 | 고쳐요 | 고쳐요 |
| 클래스의 필드 | 고쳐요 | 고쳐요 |
| 생성자의 파라미터와 대입 | 고쳐요 | 만들 때부터 받게 할 때만 |
| `SELECT`의 열 목록 | 고쳐요 | - |
| `rs.getString("address")` | 고쳐요 | - |
| `UPDATE`의 `set`과 `setString` 번호 | 고쳐요 | - |

- JDBC에서는 물음표 하나가 늘면 **뒤의 번호도 하나씩 밀려요.** 하나를 놓쳐도 컴파일은 돼요.
- JPA에서는 빠뜨린 것을 시작할 때 알려 줘요. 표에 열이 없으면 `missing column`으로 멈춰요. 반대로 표에만 있고 필드가 없으면 조용해요. [[#^jpa-08|08장]]에서 이 검사의 범위를 봤어요.
- 줄어든 것은 **옮겨 적는 일**이에요. 어떤 SQL이 나가는지 아는 일은 줄지 않아요.

확인하는 방법: 실행하지 않고 코드를 읽고 세요

[[#^ex-01|문제 01]] · 배운 곳 [[#^jpa-01|01장]]

#### 02. 트랜잭션 하나로 감싸면 ^sol-02

**답: 연결과 커밋이 두 번에서 한 번으로 줄고, `SELECT`도 한 번이 돼요. 두 변수는 같은 객체예요.**

**바꾼 코드**

```java src=ExercisePart1To3Test#ex02
tx.executeWithoutResult(status -> {
    Station first = stations.findById(S1).orElseThrow();
    Station second = stations.findById(S1).orElseThrow();
});
```

**결과**

```text out=ex-02
first == second  true
 1  [connection 획득]
 2  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
      from station s1_0
      where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
      바인딩 S1 | A  → 읽은 행 1
 3  [commit]
 4  [connection 반납]
```

| | 감싸기 전 | 감싼 뒤 |
|---|---|---|
| 연결 획득 | 2번 | **1번** |
| 커밋 | 2번 | **1번** |
| `SELECT` | 2번 | **1번** |
| `first == second` | false | **true** |

저장소 메서드에도 트랜잭션이 붙어 있어요. 밖에 이미 열린 것이 있으면 거기에 올라타요. 영속성 컨텍스트도 하나를 같이 써서, 두 번째 `findById`는 DB에 가지 않아요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart1To3Test"`

[[#^ex-02|문제 02]] · 배운 곳 [[#^jpa-02|02장]]

#### 03. 로그가 말해 주는 것과 말해 주지 않는 것 ^sol-03

**답: 로그는 "이 SQL을 보냈다"까지만 말해 줘요. "남았다"는 끝난 뒤 새 트랜잭션에서 읽어야 알아요.**

| 질문 | Hibernate의 SQL 로그로 | 무엇으로 확인하나요 |
|---|---|---|
| 어떤 SQL이 나갔나 | 알 수 있어요 | - |
| 어떤 값이 들어갔나 | 바인딩 로그를 켜야 알아요 | 실습의 SQL 기록 |
| 몇 행이 바뀌었나 | 몰라요 | JDBC 층의 기록 `바뀐 행 1` |
| 커밋됐나, 롤백됐나 | 몰라요 | 트랜잭션 로그, JDBC 층의 `[commit]` |
| **지금 DB에 무엇이 있나** | **몰라요** | **새 트랜잭션에서 `SELECT`** |

이 교재의 기록에 `[commit]`이 보이는 것은 Hibernate보다 한 층 아래에서 적었기 때문이에요. 운영의 SQL 로그에는 보통 없어요.

확인하는 테스트: `./gradlew :core:test --tests "*Ch00RenameTest"`

[[#^ex-03|문제 03]] · 배운 곳 [[#^jpa-03|03장]]

### 2부. 객체의 생명주기와 트랜잭션 안의 상태

#### 04. 두 번 찾는 사이에 비우면 ^sol-04

**답: `==`는 false가 되고 `SELECT`가 두 번 나가요. 키는 여전히 같아요.**

**바꾼 코드**

```java src=ExercisePart1To3Test#ex04
tx.executeWithoutResult(status -> {
    Station first = em.find(Station.class, S1);
    em.clear();
    Station second = em.find(Station.class, S1);
});
```

**결과**

```text out=ex-04
== false, 키가 같은가 true, SELECT 2번
```

"같은 행이면 같은 객체"라는 약속은 **영속성 컨텍스트 하나 안에서만** 지켜져요. `clear`는 그 기억을 지우므로, 다음 `find`는 처음 보는 것처럼 새 객체를 만들어요. 먼저 받은 `first`는 이제 아무도 지켜보지 않는 객체예요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart1To3Test"`

[[#^ex-04|문제 04]] · 배운 곳 [[#^jpa-04|04장]]

#### 05. 새것 표시를 지우지 않으면 ^sol-05

**답: 읽어 온 메모도 스스로 새것이라고 말해서 `INSERT`가 나가요. 키가 겹쳐 실패하고 글은 `처음` 그대로예요.**

**바꾼 엔티티**

```java src=ExerciseTest#ex05-entity
@Entity(name = "ForgetfulMemo") static class ForgetfulMemo implements Persistable<String> {
    @Id String id;
    String text;
    @Transient boolean isNew = true;
    @Override public String getId() { return id; }
    @Override public boolean isNew() { return isNew; }
    @PostPersist void markNotNew() { isNew = false; }   // @PostLoad를 지웠어요
}
```

**결과**

```text out=ex-05
읽어 온 메모의 isNew: true
save: SQLIntegrityConstraintViolationException: Duplicate entry 'm1' for key 'ForgetfulMemo.PRIMARY'
INSERT 1번, DB의 내용 = 처음
```

`save`는 DB에 묻지 않고 `isNew()`를 믿어요. `@Transient` 필드는 DB에서 읽어 채우지 않으니 언제나 `true`로 시작해요. 그래서 **저장한 뒤(`@PostPersist`)와 읽은 뒤(`@PostLoad`) 둘 다** 꺼야 해요.

표에 유일 제약이 없었다면 오류도 없이 같은 메모가 두 줄이 됐을 거예요. 여기서는 기본키가 막았어요.

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest"`

[[#^ex-05|문제 05]] · 배운 곳 [[#^jpa-05|05장]]

#### 06. 어떤 조회가 먼저 flush를 부를까 ^sol-06

**답: 대여소 표를 읽는 두 번째 조회만 `UPDATE`를 먼저 내보내요. 그래서 결과가 0건이에요.**

**바꾼 코드**

```java src=ExercisePart1To3Test#ex06
for (String jpql : List.of("select count(r) from Rental r",
        "select count(r) from Rental r where r.station.nameKo = '가람역'")) {
    tx.executeWithoutResult(status -> {
        em.find(Station.class, S1).rename("새 이름");
        Long count = em.createQuery(jpql, Long.class).getSingleResult();
        status.setRollbackOnly();
    });
}
```

**결과**

```text out=ex-06
select count(r) from Rental r
  조회 전에 UPDATE 0번, 결과 8건
select count(r) from Rental r where r.station.nameKo = '가람역'
  조회 전에 UPDATE 1번, 결과 0건
```

Hibernate는 조회가 읽을 표와 밀린 변경의 표가 **겹치는지** 봐요. 첫 번째 조회는 `rental`만 읽어서 대여소 변경을 기다리게 둬요. 두 번째는 조인으로 `station`을 읽으니 먼저 내보내요.

이 판단은 `AUTO` 방식에서 Hibernate가 하는 일이에요. 표준은 "조회 결과에 영향을 줄 수 있는 변경이 보이게 하라"까지만 정해요. 네이티브 SQL은 어떤 표를 읽는지 알기 어려워서 다르게 움직여요. [[#^jpa-06|06장]]에서 비교했어요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart1To3Test"`

[[#^ex-06|문제 06]] · 배운 곳 [[#^jpa-06|06장]]

#### 07. 떼어 낸 것과 다시 읽은 것 ^sol-07

**답: 두 번 다 `UPDATE`는 1번이고, S1의 변경만 사라져요.**

**바꾼 코드**

```java src=ExercisePart1To3Test#ex07
tx.executeWithoutResult(status -> {
    Station one = em.find(Station.class, S1), two = em.find(Station.class, S2);
    one.rename("하나"); two.rename("둘");
    em.detach(one);                 // S1은 이제 지켜보지 않아요
});
tx.executeWithoutResult(status -> {
    Station one = em.find(Station.class, S1), two = em.find(Station.class, S2);
    one.rename("셋"); two.rename("넷");
    em.refresh(one);                // S1은 DB의 값으로 돌아가요
});
```

**결과**

```text out=ex-07
detach:  UPDATE 1번, S1 가람역, S2 둘
refresh: UPDATE 1번, S1 가람역, S2 넷
```

| S1에 한 일 | S1의 변경이 사라진 이유 | 그 뒤의 S1 |
|---|---|---|
| `detach` | 관리에서 빠져서 비교하지 않아요 | 바꾼 값을 든 채 남아요 |
| `refresh` | DB의 값이 객체를 덮어써요 | 계속 관리돼요 |

둘 다 오류가 없어요. **바꾼 것을 지키려면 먼저 `flush`를 불러야 해요.**

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart1To3Test"`

[[#^ex-07|문제 07]] · 배운 곳 [[#^jpa-07|07장]]

### 3부. 정확한 엔티티와 키 설계

#### 08. getter에서 setter로 옮기면 나아질까 ^sol-08

**답: 첫 번째 읽기에서 `UPDATE`가 1번 나가고, 두 번째에는 0번이에요. 자리를 옮겨도 나아지지 않아요.**

**바꾼 엔티티**

```java src=ExerciseTest#ex08
@Entity(name = "SetterStop") static class SetterStop {
    private Long id;
    private String name;
    @Id public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name.strip(); }   // 옮겼어요
}
```

**결과**

```text out=ex-08
첫 번째 읽기: UPDATE 1번
두 번째 읽기: UPDATE 0번
DB에 남은 이름의 길이 3글자
```

이 엔티티는 getter에 `@Id`가 있어서 Hibernate도 getter와 setter로 값을 옮겨요. DB에서 읽은 5자는 setter를 지나며 3자가 되고, 커밋할 때 비교하면 **처음 읽은 5자와 달라요.** 한 번 고쳐 쓰면 DB도 3자가 되니 두 번째는 조용해요.

고치는 방법은 `@Id`를 필드에 두고, 공백은 이름을 바꾸는 메서드에서 지우는 거예요. 이미 있는 자료의 공백은 이관 SQL로 한 번에 정리해요.

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest"`

[[#^ex-08|문제 08]] · 배운 곳 [[#^jpa-08|08장]]

#### 09. 번호를 하나씩 받으면 ^sol-09

**답: `nextval`이 5번 나가요. 간격이 다른 시퀀스를 연결하면 앱이 시작할 때 멈춰요.**

**결과 (PostgreSQL)**

```text out=postgres/ex-09
allocationSize = 1, 다섯 건: nextval 5번, INSERT 5번
1씩 증가하는 시퀀스 + allocationSize = 50: MappingException: The increment size of the [one_by_one_db] sequence is set to [50] in the entity mapping but the mapped database sequence increment size is [1]
```

`allocationSize`는 "한 번 물어보면 몇 개를 쓸 수 있나"예요. DB의 시퀀스가 1씩만 느는데 자바가 50개를 쓴다고 믿으면, 다른 서버가 받은 번호와 **겹칠 수 있어요.** 그래서 `validate`가 둘의 간격을 비교해 멈춰 줘요. 검사를 끄면 이 안전장치도 사라져요.

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest" -Pdb=postgres`

[[#^ex-09|문제 09]] · 배운 곳 [[#^jpa-09|09장]]

#### 10. 번호만으로 묶으면 누가 합쳐질까 ^sol-10

**답: A 지역의 R02와 B 지역의 R02가 합쳐져서 9,000원이 돼요. 실제로는 1,000원과 8,000원이에요.**

**바꾼 코드**

```java src=ExercisePart1To3Test#ex10
List<PaymentAttempt> captured = em.createQuery(
        "select p from PaymentAttempt p where p.payState = :state",
        PaymentAttempt.class).setParameter("state", PayState.CAPTURED)
        .getResultList();
Map<String, Integer> byText = captured.stream().collect(Collectors.groupingBy(
        p -> p.getRental().getId().getRentalId(), TreeMap::new,
        Collectors.summingInt(PaymentAttempt::getAmountKrw)));
Map<RentalId, Integer> byKey = captured.stream().collect(Collectors.groupingBy(
        p -> p.getRental().getId(),
        Collectors.summingInt(PaymentAttempt::getAmountKrw)));
```

**결과**

```text out=ex-10
번호 문자열로: R02 = 9,000원
RentalId로:    A/R02 = 1,000원, B/R02 = 8,000원
```

대여 번호는 **지역 안에서만** 하나예요. 키의 일부만 쓰면 다른 지역의 돈이 섞여요. 오류가 나지 않고, 한 지역만 있는 개발 자료에서는 맞는 답이 나와서 더 위험해요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart1To3Test"`

[[#^ex-10|문제 10]] · 배운 곳 [[#^jpa-10|10장]]

#### 11. 끝을 포함하면 어느 대여가 두 번 셀까 ^sol-11

**답: 7월 1일 0시의 `T-4`가 두 달에 다 들어가서, 실제 2건이 3건이 돼요.**

**바꾼 코드**

```java src=ExercisePart1To3Test#ex11
String closed = "select r.id.rentalId from Rental r where r.riderId = 'u8' "
        + "and r.startedUtc between :from and :until order by r.startedUtc";
String halfOpen = "select r.id.rentalId from Rental r where r.riderId = 'u8' "
        + "and r.startedUtc >= :from and r.startedUtc < :until order by r.startedUtc";
```

**결과**

```text out=ex-11
between:    6월 [T-3, T-4], 7월 [T-4], 더하면 3건
>= 와 <:    6월 [T-3], 7월 [T-4], 더하면 2건
```

`between`은 양쪽 끝을 모두 포함해요. 끝을 `23:59:59`로 줄이면 이번에는 그 뒤의 1초 미만이 빠져요. **시작은 포함하고 끝은 포함하지 않게** 쓰면 칸을 어떻게 나눠도 겹치거나 비지 않아요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart1To3Test"`

[[#^ex-11|문제 11]] · 배운 곳 [[#^jpa-11|11장]]

### 4부. 관계의 주인과 변경 전파

#### 12. 목록에서만 빼면 ^sol-12

**답: 아무 일도 없어요. `UPDATE`는 0번이고 외래키는 1 그대로예요.**

**바꾼 코드**

```java src=ExerciseTest#ex12
v.run(em -> {
    Ch12OwnerTest.Rack rack = em.find(Ch12OwnerTest.Rack.class, 1L);
    Ch12OwnerTest.Cycle cycle = rack.cycles.getFirst();
    rack.cycles.remove(cycle);      // cycle.rack은 그대로 뒀어요
});
```

**결과**

```text out=ex-12
UPDATE 0번, 외래키 = 1
다시 읽은 목록 1대
```

외래키를 쓰는 것은 주인인 `Cycle.rack` 하나예요. `mappedBy`가 붙은 목록은 읽기만 해요. 메모리에서는 0대로 보이다가 다시 읽으면 1대로 돌아오니, 그 사이의 코드가 **틀린 목록을 믿게** 돼요. 자전거를 빼는 메서드 하나에서 양쪽을 함께 바꾸세요.

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest"`

[[#^ex-12|문제 12]] · 배운 곳 [[#^jpa-12|12장]]

#### 13. 대여소만 A로 거르면 ^sol-13

**답: 8행이에요. B 지역의 대여가 A 지역의 대여소 이름을 달고 끼어들어요.**

**바꾼 SQL**

```java src=ExercisePart4To6Test#ex13
String sql = """
        select r.tenant_id, r.rental_id, s.name_ko from rental r
        join station s on s.station_id = r.station_id
        where s.tenant_id = 'A' order by r.tenant_id, r.rental_id""";
```

**결과**

```text out=ex-13
8행
  A/R01 가람역
  A/R02 가람역
  A/R03 가람역
  A/R04 도서관
  A/R05 도서관
  A/R06 시청
  A/R07 가람역
  B/R02 가람역
```

`where`는 대여소만 걸렀어요. B의 대여도 번호가 `S1`로 같으니 A의 가람역과 짝이 됐어요. 조인 조건에 `s.tenant_id = r.tenant_id`가 들어가야 해요.

**행 수만 보면 7과 8이라 눈치채기 어려워요.** 결과에 대여의 지역을 함께 찍어 보세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart4To6Test"`

[[#^ex-13|문제 13]] · 배운 곳 [[#^jpa-13|13장]]

#### 14. `orphanRemoval`만 끄면 ^sol-14

**답: 목록에서 뺀 사진은 남아요. 초안을 지우면 그때 목록에 있는 사진만 함께 지워져요.**

**바꾼 코드**

```java src=ExerciseTest#ex14
// 목록에서만 빼요
v.run(em -> em.find(KeepDraft.class, 1L).photos.removeFirst());
v.run(em -> {
    KeepPhoto photo = em.find(KeepDraft.class, 1L).photos.removeFirst();
    photo.draft = null;  // 주인 쪽도 끊어요
});
v.run(em -> em.remove(em.find(KeepDraft.class, 1L)));
```

**결과**

```text out=ex-14
목록에서만 빼면:       DELETE 0번, UPDATE 0번, 남은 사진 3장
주인 쪽까지 끊으면:    DELETE 0번, UPDATE 1번, 남은 사진 3장
초안을 지우면:         DELETE 3번, 남은 사진 1장
```

- 목록에서만 빼면 주인 쪽(`photo.draft`)이 그대로라 SQL이 하나도 없어요.
- 주인 쪽까지 끊으면 `draft_id`만 `null`이 되고, 어느 초안에도 속하지 않는 사진이 남아요.
- 초안을 지울 때 `DELETE` 3번은 남은 사진 2장과 초안 1개예요. 앞에서 끊은 사진은 남아요.

`REMOVE`는 **부모를 지울 때** 따라가는 일이고, `orphanRemoval`은 **부모와 헤어졌을 때** 지우는 일이에요.

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest"`

[[#^ex-14|문제 14]] · 배운 곳 [[#^jpa-14|14장]]

#### 15. 자식 타입으로 조회하면 ^sol-15

**답: 자식 타입이면 부모 표와 1번, 부모 타입이면 자식 수만큼 2번이에요.**

| 조회 | 조인 | 함께 읽는 표 |
|---|---|---|
| `select p from JSingle p` | **1번** | 부모 `JPass` |
| `select p from JPass p` | **2번** | 자식 `JMonth`, `JSingle` |

> [!quote]- 실행 기록 원본: 두 조회의 SQL
> ```text out=ex-15
> select p from JSingle p: 조인 1번
>  1  select j1_0.id,j1_1.price,j1_0.minutes
>       from JSingle j1_0
>       join JPass j1_1 on j1_0.id=j1_1.id
>       → 읽은 행 1
>  2  [commit]
> 
> select p from JPass p: 조인 2번
>  1  select j1_0.id,case when j1_2.id is not null then 1 when j1_1.id is not null then 2 end,j1_0.price,j1_1.days,j1_2.minutes
>       from JPass j1_0
>       left join JMonth j1_1 on j1_0.id=j1_1.id
>       left join JSingle j1_2 on j1_0.id=j1_2.id
>       → 읽은 행 1
>  2  [commit]
> ```

자식을 콕 집으면 어느 표를 볼지 이미 알아요. 부모로 물으면 실제 종류를 몰라서 자식 표를 모두 `left join`하고, `case`로 종류를 가려내요. **자식이 늘 때마다 부모 조회의 조인도 늘어요.**

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest"`

[[#^ex-15|문제 15]] · 배운 곳 [[#^jpa-15|15장]]

### 5부. 조회를 설계하는 도구

#### 16. 정렬에서만 건너가도 ^sol-16

**답: 1행만 나와요. 정렬에서 점으로 건너가도 안쪽 조인이 되어 거치대 없는 자전거가 사라져요.**

| 정렬을 적은 방법 | 나간 조인 | 결과 |
|---|---|---|
| `order by c.rack.name` | `join` | **1행** |
| `left join c.rack k order by k.name` | `left join` | **2행** |

> [!quote]- 실행 기록 원본: 두 정렬의 SQL
> ```text out=ex-16
> select c.id from Cycle c order by c.rack.name
>   → 1행
>  1  select c1_0.id from Cycle c1_0 join Rack r1_0 on r1_0.id=c1_0.rack_id order by r1_0.name
>       → 읽은 행 1
>  2  [commit]
> 
> select c.id from Cycle c left join c.rack k order by k.name
>   → 2행
>  1  select c1_0.id
>       from Cycle c1_0
>       left join Rack r1_0 on r1_0.id=c1_0.rack_id
>       order by r1_0.name
>       → 읽은 행 2
>  2  [commit]
> ```

점으로 연관을 건너가면 `select`, `where`, `order by` 어디서든 안쪽 조인이에요. 없는 것도 보여야 하면 `left join`을 직접 적고 그 별칭으로 정렬하세요.

이때 이름이 `null`인 행의 자리는 DB마다 달라요. MySQL은 오름차순에서 `null`이 앞에, PostgreSQL은 뒤에 와요. 순서가 중요하면 `nulls last`를 적어요.

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest"`

[[#^ex-16|문제 16]] · 배운 곳 [[#^jpa-16|16장]]

#### 17. 밑줄 하나의 차이 ^sol-17

**답: 앞의 것은 글자 하나로 두 지역의 S1을 모두 찾고(5건), 뒤의 것은 복합키로 A 지역만 찾아요(4건).**

**더한 메서드**

```java src=ExercisePart4To6Test#ex17
interface Rentals extends Repository<Rental, RentalId> {
    List<Rental> findByStationId(String stationId);  // Rental.stationId 필드
    List<Rental> findByStation_Id(StationId id);  // Rental.station 안의 id
}
```

| 메서드 | 받는 값 | 나간 `where` | 결과 |
|---|---|---|---|
| `findByStationId` | `String` | `station_id = ?` | **5건**(B 지역 포함) |
| `findByStation_Id` | `StationId` | `(station_id, tenant_id) = (?, ?)` | **4건** |

> [!quote]- 실행 기록 원본: 두 메서드의 SQL
> ```text out=ex-17
> findByStationId("S1"): 5건
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where r1_0.station_id=?
>       바인딩 S1  → 읽은 행 5
> 
> findByStation_Id(A/S1): 4건
>  1  select r1_0.rental_id,r1_0.tenant_id,r1_0.fee_krw,r1_0.ride_state,r1_0.rider_id,r1_0.started_utc,r1_0.station_id
>       from rental r1_0
>       where (r1_0.station_id,r1_0.tenant_id)=(?,?)
>       바인딩 S1 | A  → 읽은 행 4
> ```

Spring Data는 이름을 통째로 필드에서 먼저 찾아요. `Rental.stationId`가 있으니 `StationId`는 그 글자 필드가 돼요. 밑줄은 "여기서 끊어서 `station` 안의 `id`를 보라"는 표시예요.

**첫 번째 메서드에는 지역 조건이 없어요.** 이런 표에서는 지역을 받지 않는 조회 메서드를 두지 마세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart4To6Test"`

[[#^ex-17|문제 17]] · 배운 곳 [[#^jpa-17|17장]]

#### 18. 조건을 어디에 두느냐 ^sol-18

**답: S3과 S4가 사라져요. 까닭은 서로 달라요.**

**두 쿼리**

```java src=ExercisePart4To6Test#ex18
String inOn = """
        select s.id.stationId as station, coalesce(sum(r.feeKrw), 0) as billed
        from Station s
        left join Rental r on r.station = s and r.rideState = CLOSED
             and r.startedUtc >= :from and r.startedUtc < :until
        where s.id.tenantId = 'A'
        group by s.id.stationId order by s.id.stationId""";
String inWhere = """
        select s.id.stationId as station, coalesce(sum(r.feeKrw), 0) as billed
        from Station s
        left join Rental r on r.station = s
             and r.startedUtc >= :from and r.startedUtc < :until
        where s.id.tenantId = 'A' and r.rideState = CLOSED
        group by s.id.stationId order by s.id.stationId""";
```

**결과**

```text out=ex-18
on에 두면:    [S1=2000, S2=500, S3=0, S4=0]
where에 두면: [S1=2000, S2=500]
```

| 대여소 | `left join` 뒤의 행 | `where r.rideState = CLOSED` |
|---|---|---|
| S3 시청 | 타는 중인 R06 | `OPEN`이라 떨어져요 |
| S4 공원 | 대여 쪽이 모두 `NULL` | `NULL = CLOSED`는 참이 아니라 떨어져요 |

`on`은 **짝을 고르는 조건**이고 `where`는 **완성된 행을 거르는 조건**이에요. 0원인 대여소도 보여야 하면 오른쪽 표의 조건은 `on`에 두세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart4To6Test"`

[[#^ex-18|문제 18]] · 배운 곳 [[#^jpa-18|18장]]

#### 19. 글자가 규칙이 되지 않게 ^sol-19

**답: 이스케이프해야 해요. 그대로 넣으면 `%`가 "아무 글자나"로 읽혀 모든 대여소가 나와요.**

**더한 코드**

```java src=ExercisePart4To6Test#ex19
/** 사용자가 적은 %와 _를 글자 그대로 찾게 바꿔요. 이스케이프 문자는 !예요. */
static String escape(String text) {
    return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
}

private List<String> named(String part) {
    return em.createQuery("""
            select s.nameKo from Station s
            where s.id.tenantId = 'A' and s.nameKo like :pattern escape '!'
            order by s.id.stationId""", String.class)
            .setParameter("pattern", "%" + escape(part) + "%").getResultList();
}
```

**결과**

```text out=ex-19
'%'를 그대로 넣으면:  [가람역, 도서관, 시청, 공원, 50% 할인역]
'%'를 이스케이프하면: [50% 할인역]
'역'으로 찾으면:      [가람역, 50% 할인역]
```

- 이스케이프 문자 자신(`!`)도 **가장 먼저** 바꿔야 해요. 순서가 바뀌면 방금 넣은 `!`가 두 번 바뀌어요.
- `\` 대신 `!`를 쓴 것은 자바 문자열과 MySQL이 `\`를 한 번씩 더 해석하기 때문이에요.
- 앞에 `%`가 붙은 검색은 보통의 인덱스로 시작 위치를 정할 수 없어요. 건수의 상한을 함께 두세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart4To6Test"`

[[#^ex-19|문제 19]] · 배운 곳 [[#^jpa-19|19장]]

### 6부. 로딩과 N+1과 페이지네이션

#### 20. 문자열에 붙이기만 했는데 ^sol-20

**답: 1번 나가요. 그런데 찍히는 것은 쓸모없는 클래스 이름과 숫자예요.**

**바꾼 코드**

```java src=ExercisePart4To6Test#ex20
Rental rental = em.find(Rental.class, new RentalId("A", "R02"));
long before = SqlTrace.count("select");
String text = "대여소 " + rental.getStation();
```

**결과**

```text out=ex-20
추가 SELECT 1번, 읽었나 true
찍힌 글자 대여소 pebble.station.Station@…
```

`rental.getStation()`은 대역 객체예요. 대역은 키를 묻는 메서드가 아니면 무엇이든 **진짜 객체를 불러온 다음** 넘겨요. `toString()`도 그래요. 진짜 `Station`은 물려받은 기본 `toString`을 실행하니 이름은 나오지 않아요.

로그에는 엔티티 대신 `rental.getStation().getId()`처럼 키를 적으세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart4To6Test"`

[[#^ex-20|문제 20]] · 배운 곳 [[#^jpa-20|20장]]

#### 21. 식으로 세는 쿼리 수 ^sol-21

**답: 배치가 있으면 12번, 끄면 1,041번이에요.**

| | 목록 | 대여소 | 결제 | 합 |
|---|---|---|---|---|
| 배치 100 | 1 | 40 ÷ 100 → 1 | 1,000 ÷ 100 = 10 | **12** |
| 배치 끔 | 1 | 서로 다른 대여소 40 | 대여마다 1,000 | **1,041** |

**센 코드**

```java src=ExercisePart4To6Test#ex21
em.unwrap(Session.class).setFetchBatchSize(size);      // 1이면 하나씩 읽어요
List<Rental> june = em.createQuery("select r from Rental r "
        + "where r.id.tenantId = 'A' and r.riderId = 'U9'", Rental.class)
        .getResultList();
june.forEach(r -> r.getStation().getNameKo());
june.forEach(r -> r.getAttempts().size());
```

**결과**

```text out=ex-21
배치 크기 100: 대여 1,000건, SELECT 12번
배치 크기 1: 대여 1,000건, SELECT 1,041번
```

- 이미 읽은 대여소는 1차 캐시에서 꺼내요. 그래서 단건 연관은 40번에서 멈춰요.
- 결제가 없는 대여도 "없음"을 알려면 물어봐야 해요. 그래서 컬렉션은 대여의 수만큼이에요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart4To6Test"`

[[#^ex-21|문제 21]] · 배운 곳 [[#^jpa-21|21장]]

#### 22. 둘 다 Set으로 바꾸면 ^sol-22

**답: 결제는 3개로 맞지만 SQL이 읽은 행은 12행 그대로예요.**

**바꾼 매핑**

```java src=ExerciseTest#ex22
@OneToMany(mappedBy = "ride") Set<TwoSetCharge> charges = new LinkedHashSet<>();
@OneToMany(mappedBy = "ride") Set<TwoSetPhoto> photos = new LinkedHashSet<>();
```

**결과**

```text out=ex-22
SQL이 읽은 행 12, 결제 3개, 사진 4개
```

`Set`은 자바에 도착한 다음 중복을 버려요. DB가 만들고 네트워크로 보낸 행은 3 × 4 그대로예요. 결제 30건에 사진 40장이면 1,200행이에요. 컬렉션이 둘이면 **따로 읽으세요.** 배치 로딩이나 쿼리 두 번이면 3 + 4행이에요.

확인하는 테스트: `./gradlew :variants:test --tests "*ExerciseTest"`

[[#^ex-22|문제 22]] · 배운 곳 [[#^jpa-22|22장]]

#### 23. 방향이 섞인 커서 ^sol-23

**답: "시각이 더 이르거나, 시각이 같고 번호가 더 크거나"로 풀어 써야 해요. 한 번에 비교하면 R04를 잃어요.**

**바꾼 쿼리**

```java src=ExercisePart4To6Test#ex23
String next = """
        select r from Rental r
        where r.id.tenantId = 'A' and r.rideState = CLOSED
          and (r.startedUtc < :time
               or (r.startedUtc = :time and r.id.rentalId > :id))
        order by r.startedUtc desc, r.id.rentalId asc""";
```

**결과**

```text out=ex-23
[R07, R05]
[R03, R04]
[R02, R01]
커서 R03에서 (시각, 번호) < (…)로 쓰면: [R02, R01]
```

`(a, b) < (x, y)`는 두 열을 **같은 방향**으로만 비교해요. 여기서는 시각은 작아지고 번호는 커져야 하니 한 줄로 쓸 수 없어요. `or`로 풀 때는 지역 조건이 풀리지 않게 **바깥 괄호**를 꼭 둬요.

방향이 같으면 인덱스 하나를 그대로 거꾸로 읽을 수 있어요. 꼭 섞어야 하는 요구가 아니라면 방향을 맞추는 쪽이 간단해요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart4To6Test"`

[[#^ex-23|문제 23]] · 배운 곳 [[#^jpa-23|23장]]

### 7부. 쓰기 경계와 동시성

#### 24. 이미 나간 UPDATE도 되돌아갈까 ^sol-24

**답: `가람역`이에요. 나간 `UPDATE`도 커밋되기 전이면 함께 되돌아가요.**

**바꾼 코드**

```java src=ExercisePart7Test#ex24
tx.executeWithoutResult(status -> {
    em.find(Station.class, S1).rename("중앙역");
    em.flush();  // UPDATE는 이미 나갔어요
    throw new IllegalStateException("업무 규칙 위반");
});
```

**결과**

```text out=ex-24
DB의 이름 가람역
 1  select s1_0.station_id,s1_0.tenant_id,s1_0.name_ko
      from station s1_0
      where (s1_0.station_id,s1_0.tenant_id) in ((?,?))
      바인딩 S1 | A  → 읽은 행 1
 2  update station set name_ko=? where station_id=? and tenant_id=?
      바인딩 중앙역 | S1 | A  → 바뀐 행 1
 3  [rollback]
```

`flush`는 보내는 일이고 확정은 커밋이 해요. 마지막 줄이 `[rollback]`이면 그 위에 무엇이 찍혀 있든 남지 않아요. `flush`로 얻는 것은 **제약 위반을 일찍 아는 것**이에요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart7Test"`

[[#^ex-24|문제 24]] · 배운 곳 [[#^jpa-24|24장]]

#### 25. 스스로를 기다리는 두 트랜잭션 ^sol-25

**답: 정해 둔 10초를 기다린 뒤 잠금 예외가 나요. 둘 다 남지 않아요.**

**바꾼 코드**

```java src=ExercisePart7Test#ex25
tx.executeWithoutResult(outer -> {
    em.find(Station.class, S1).rename("바깥");
    em.flush();  // S1 행을 잠갔어요. 풀리는 것은 바깥이 끝날 때예요
    fresh.executeWithoutResult(inner -> em.find(Station.class, S1).rename("안쪽"));
});
```

**결과**

```text out=ex-25
약 10초 뒤 CannotAcquireLockException
DB의 이름 가람역
```

잠금의 주인은 스레드가 아니라 **DB의 트랜잭션**이에요. 안쪽은 바깥이 끝나길 기다리고, 바깥은 안쪽 메서드가 돌아오길 기다려요. DB는 한쪽의 기다림만 보니 교착 상태로 알아채지 못하고, 시간이 다 되어야 끝나요.

기다리는 시간을 정하지 않으면 MySQL은 50초, PostgreSQL은 끝없이 기다리는 것이 기본값이에요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart7Test"`

[[#^ex-25|문제 25]] · 배운 곳 [[#^jpa-25|25장]]

#### 26. 응답에 담을 버전은 언제 읽을까 ^sol-26

**답: 직후에는 7, `flush` 뒤에는 8이에요. 응답에 담을 버전은 `flush` 뒤에 읽어요.**

**바꾼 코드**

```java src=ExercisePart7Test#ex26
Bike bike = bikes.findById(new BikeId("A", "B17")).orElseThrow();
bike.hold();
int before = bike.getVersionNo();
bikes.flush();
int after = bike.getVersionNo();
```

**결과**

```text out=ex-26
flush 전 7, flush 뒤 8
```

버전은 자바 메서드가 아니라 **`UPDATE`를 만들 때** 올라가요. 트랜잭션이 끝난 뒤에 읽어도 돼요. 다만 `flush` 뒤에 롤백되면 객체에는 8이 남고 DB는 7이에요. 실패한 객체는 버리고 다시 읽으세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart7Test"`

[[#^ex-26|문제 26]] · 배운 곳 [[#^jpa-26|26장]]

#### 27. 비운 뒤에 옛 변수를 고치면 ^sol-27

**답: 대여소는 S1 그대로, 요금은 900원이에요. 대여소 변경은 소리 없이 사라져요.**

**바꾼 코드**

```java src=ExercisePart7Test#ex27
Rental rental = em.find(Rental.class, new RentalId("A", "R03"));
Station park = em.find(Station.class, new StationId("A", "S4"));
em.flush();
em.createQuery("update Rental r set r.feeKrw = r.feeKrw - 100 where r.id.tenantId = 'A' and r.rideState = CLOSED and r.feeKrw >= 100").executeUpdate();
em.clear();
rental.departFrom(park);                                    // 준영속 객체예요
```

**결과**

```text out=ex-27
관리 중인가 false
커밋된 값 S1 900
```

`clear` 뒤의 `rental`은 아무도 지켜보지 않는 객체예요. 값은 바뀌지만 `UPDATE`가 없어요. 벌크와 `clear` 다음에도 고칠 것이 있으면 **다시 찾아서** 고치세요. 가장 쉬운 방법은 벌크를 트랜잭션의 맨 앞에 두거나 따로 떼는 거예요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart7Test"`

[[#^ex-27|문제 27]] · 배운 곳 [[#^jpa-27|27장]]

### 8부. 운영 가능한 코드로 다듬기

#### 28. 진행 위치를 따로 적으면 ^sol-28

**답: 이미 넣은 100건을 다시 넣으려다 키가 겹쳐 실패해요.**

**바꾼 코드**

```java src=Ch28BatchTest#ex28
v.run(em -> em.createQuery("select o from OldReading o where o.id <= 100", OldReading.class)
        // 100건 복사하고 커밋
        .getResultList().forEach(o -> em.persist(new NewReading(o))));
// 여기서 서버가 꺼졌어요. 진행 위치를 적는 두 번째 트랜잭션은 실행되지 못했어요
```

**결과**

```text out=ex-28
꺼진 뒤: 새 표 100건, 진행 위치 0
다시 시작: SQLIntegrityConstraintViolationException: Duplicate entry '100' for key 'NewReading.PRIMARY'
```

자료와 위치가 **따로 커밋되면 둘이 어긋나는 순간**이 생겨요. 같은 트랜잭션에 넣으면 둘 다 남거나 둘 다 없어요.

여기서는 기본키가 겹침을 막아 줘서 알 수 있었어요. 번호를 새로 매기는 복사였다면 오류 없이 100건이 두 번 들어가요.

확인하는 테스트: `./gradlew :variants:test --tests "*Ch28BatchTest"`

[[#^ex-28|문제 28]] · 배운 곳 [[#^jpa-28|28장]]

#### 29. 카드 목록을 조회 한 번으로 ^sol-29

**답: 필요한 다섯 값만 고르고, 성공액은 카드마다 스칼라 서브쿼리로 더해요.**

**더한 코드**

```java src=ExercisePart8Test#ex29
record Card(String rentalId, String stationName, Instant startedUtc, Integer feeKrw, Long paidKrw) {}

private List<Card> recentCards() {
    return em.createQuery("""
            select r.id.rentalId, s.nameKo, r.startedUtc, r.feeKrw,
                   (select coalesce(sum(p.amountKrw), 0) from PaymentAttempt p where p.rental = r and p.payState = CAPTURED)
            from Rental r join r.station s
            where r.id.tenantId = 'A'
            order by r.startedUtc desc, r.id.rentalId desc""", Card.class).setMaxResults(4).getResultList();
}
```

**결과**

```text out=ex-29
Card[rentalId=R07, stationName=가람역, startedUtc=2026-05-18T15:00:00Z, feeKrw=700, paidKrw=0]
Card[rentalId=R05, stationName=도서관, startedUtc=2026-05-18T14:59:59Z, feeKrw=0, paidKrw=0]
Card[rentalId=R06, stationName=시청, startedUtc=2026-05-18T06:00:00Z, feeKrw=null, paidKrw=0]
Card[rentalId=R04, stationName=도서관, startedUtc=2026-05-18T00:00:00Z, feeKrw=500, paidKrw=200]
SELECT 1번
```

- 결제를 조인하지 않으니 카드의 수가 변하지 않아요. `setMaxResults(4)`도 카드 4장이라는 뜻 그대로예요.
- `coalesce(sum(...), 0)`이 결제 없는 대여를 0으로 만들어요. 요금에는 쓰지 않았어요. **아직 모르는 것과 0원은 달라요.**
- 서브쿼리는 카드 4장에 대해서만 돌아요. 수천 줄을 뽑는 화면이면 먼저 묶어서 더한 뒤 조인하는 쪽과 비교하세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart8Test"`

[[#^ex-29|문제 29]] · 배운 곳 [[#^jpa-29|29장]]

#### 30. 너무 일찍 조이면 ^sol-30

**답: 빈 칸이 하나 있어서 실패해요. 옛 앱을 모두 내리고, 한 번 더 채운 다음에 바꿔요.**

**조이는 SQL**

```java src=Ch30MigrationTest#ex30
String tighten = LabDb.isMySql() ? "ALTER TABLE notice MODIFY category VARCHAR(20) NOT NULL"
                                 : "ALTER TABLE notice ALTER COLUMN category SET NOT NULL";
```

**결과**

```text out=ex-30
바로 조이기: 실패 - MysqlDataTruncation: Data truncation: Invalid use of NULL value
다시 채우고 조이기: 성공
그 뒤에 옛 앱이 저장하면: 저장 실패 - SQLException: Field 'category' doesn't have a default value
```

| 차례 | 할 일 | 빠뜨리면 |
|---|---|---|
| 먼저 | 옛 앱을 모두 내려요 | 조인 다음부터 옛 앱의 저장이 실패해요 |
| 그다음 | 남은 빈 칸을 다시 채워요 | `NOT NULL`이 실패해요 |
| 마지막 | `NOT NULL`로 바꿔요 | - |

확인하는 테스트: `./gradlew :variants:test --tests "*Ch30MigrationTest"`

[[#^ex-30|문제 30]] · 배운 곳 [[#^jpa-30|30장]]

#### 31. 초록인데 저장은 안 되는 서비스 ^sol-31

**답: 되돌리는 시험은 통과하고, 커밋하는 시험만 실패해요. 실제 서비스에서는 저장되지 않아요.**

**틀린 서비스**

```java src=ExercisePart8Test#ex31
static class ReadOnlyRename {  // 틀림: 쓰기 메서드에 readOnly를 붙였어요
    private final StationRepository stations;
    ReadOnlyRename(StationRepository stations) { this.stations = stations; }
    @Transactional(readOnly = true)
    public void rename(String name) { stations.findById(new StationId("A", "S1")).orElseThrow().rename(name); }
}
```

**결과**

```text out=ex-31
테스트의 트랜잭션 안(flush·clear까지): 중앙역
테스트가 트랜잭션을 열지 않았을 때:   가람역
```

테스트가 먼저 연 쓰기 트랜잭션에 서비스가 올라타면 `readOnly`는 무시돼요. 그래서 `UPDATE`가 나가요. 실제 요청에서는 서비스가 트랜잭션을 직접 열고, Hibernate는 읽기 전용이라 변경을 내보내지 않아요.

**쓰기 서비스는 트랜잭션을 열지 않은 시험**에서 부르고, 끝난 뒤 새 트랜잭션에서 읽으세요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart8Test"`

[[#^ex-31|문제 31]] · 배운 곳 [[#^jpa-31|31장]]

### 9부. 돌멩이 서비스 통합 실전

#### 32. 언제 결제됐는지 묻는다면 ^sol-32

**답: 지금은 구할 수 없어요. 결제가 확정된 시각이 필요하고, 그러면 18일은 1,800원이에요.**

**더한 표와 쿼리**

```java src=ExercisePart9Test#ex32
jdbc.execute("create temporary table payment_time (attempt_id varchar(24) primary key, captured_utc timestamp(0) not null)");
// P03은 한국 시각으로 19일이에요
Map.of("P02", "2026-05-18 01:00:00", "P03", "2026-05-18 15:30:00",
       "P04", "2026-05-18 02:00:00", "P05", "2026-05-18 10:00:00")
        .forEach((id, at) -> jdbc.update("insert into payment_time values (?, " + "timestamp '" + at + "')", id));
String byDay = """
        select coalesce(sum(p.amount_krw), 0)
        from payment_attempt p join payment_time t on t.attempt_id = p.attempt_id
        where p.tenant_id = 'A' and p.pay_state = 'CAPTURED'
          and t.captured_utc >= timestamp '%s' and t.captured_utc < timestamp '%s'""";
```

**결과**

```text out=ex-32
5월 18일에 결제된 금액 1,800원
5월 19일에 결제된 금액 400원
5월 18일에 시작한 대여의 결제 2,200원
```

| 묻는 것 | 날짜의 기준 | 5월 18일 |
|---|---|---|
| 그날 빌린 대여로 받은 돈 | `rental.started_utc` | 2,200원 |
| 그날 들어온 돈 | 결제 확정 시각 | 1,800원 |

둘 다 맞는 숫자예요. 화면의 이름을 "매출" 하나로 두면 두 팀이 서로 틀렸다고 말하게 돼요. **기준이 되는 시각을 이름에 넣으세요.**

여기서 넣은 결제 시각은 실습을 위해 지어낸 값이에요. 실제로는 이관 파일로 열을 더하고, 이미 있는 결제의 시각은 결제 대행사의 기록에서 가져와야 해요.

확인하는 테스트: `./gradlew :core:test --tests "*ExercisePart9Test"`

[[#^ex-32|문제 32]] · 배운 곳 [[#^jpa-32|32장]]

#### 33. 시각을 앞에 둔 인덱스 ^sol-33

**답: S1은 62줄, S9는 그 주의 대여 5,600줄을 모두 읽어요. 원래 인덱스로는 20줄과 0줄이에요.**

**찾는 쿼리**

```java src=Ch33IndexTest#ex33
String page = """
        select rental_id from rental
        where tenant_id = 'A' and station_id = '%s' and ride_state = 'CLOSED'
          and started_utc >= timestamp '2026-02-01 00:00:00'
          and started_utc <  timestamp '2026-02-08 00:00:00'
        order by started_utc desc, rental_id desc limit 20""";
```

**결과 (MySQL)**

```text out=ex-33
(tenant_id, station_id, ride_state, started_utc, rental_id)
  S1: Limit rows=20 / Filter rows=20 / Covering index range scan rows=20
  S9: Limit rows=0 / Filter rows=0 / Covering index range scan rows=0
(tenant_id, started_utc, rental_id)
  S1: Limit rows=20 / Filter rows=20 / Index range scan rows=62
  S9: Limit rows=0 / Filter rows=0 / Index range scan rows=5600
```

| 인덱스의 순서 | S1에서 20건 | S9에서 0건 |
|---|---|---|
| 지역, 대여소, 상태, 시각, 번호 | 20줄 | 0줄 |
| 지역, 시각, 번호 | 62줄 | **5,600줄** |

시각이 앞에 있으면 그 주의 대여를 차례로 보면서 대여소가 맞는지 하나씩 물어요. S1은 금방 20건이 모이지만, S9는 **끝까지 봐야 없다는 것을 알아요.** 흔한 대여소로만 재면 이 차이를 놓쳐요.

PostgreSQL에서도 S9는 5,600줄을 읽고 버렸어요. 줄의 수는 이 자료의 값이에요. 여러분의 표에서는 실행 계획으로 다시 확인하세요.

확인하는 테스트: `./gradlew :measure:test --tests "*Ch33IndexTest"`

[[#^ex-33|문제 33]] · 배운 곳 [[#^jpa-33|33장]]

#### 34. 유일 제약이 없다면 ^sol-34

**답: 두 대가 모두 확보되고 같은 키의 승인이 2건 생겨요. 그 키로 다시 보내면 500이 나요.**

**결과**

```text out=ex-34
요청1     201 R1 버전 8
  트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
요청2     201 R2 버전 8
  트랜잭션 1: 키 조회 0행, 자전거 조회 1행, 자전거 UPDATE 1행, 승인 INSERT 1행, commit
커밋된 자전거 A/B17=HELD·8 A/B18=HELD·8 B/B17=AVAILABLE·7
같은 키의 승인 2건
다시 보냄   처리하지 못한 예외(서버라면 500)
  트랜잭션 1: 키 조회 2행, rollback
```

조회와 저장 사이에는 늘 틈이 있어요. 자전거가 서로 다르니 자전거의 버전 검사도 둘을 말리지 못해요. **틈을 막는 것은 DB의 유일 제약뿐이에요.**

다음 재전송은 키로 승인을 찾다가 2행을 받아요. 하나여야 하는 조회라 예외가 나고, 이 사용자는 같은 키로는 더 나아갈 수 없어요.

확인하는 테스트: `./gradlew :core:test --tests "*Ch34VersionTest"`

[[#^ex-34|문제 34]] · 배운 곳 [[#^jpa-34|34장]]

#### 35. 덜 낸 대여를 찾는 규칙 ^sol-35

**답: 반납된 대여에 성공한 결제를 `left join`해서 더하고, 요금보다 적은 것만 골라요.**

**더한 규칙**

```java src=Ch35JudgeTest#ex35
String underpaid = """
        select r.rental_id, r.fee_krw - coalesce(sum(p.amount_krw), 0)
        from rental r
        left join payment_attempt p on p.tenant_id = r.tenant_id
                                   and p.rental_id = r.rental_id
                                   and p.pay_state = 'CAPTURED'
        where r.tenant_id = ? and r.ride_state = 'CLOSED'
        group by r.rental_id, r.fee_krw
        having coalesce(sum(p.amount_krw), 0) < r.fee_krw
        order by r.rental_id""";
```

**결과**

```text out=ex-35
R01 900원
R04 300원
R07 700원
```

| 대여 | 요금 | 성공한 결제 | 나오나요 |
|---|---|---|---|
| R01 | 900 | 없음 → 0 | **900원** |
| R04 | 500 | 200 | **300원** |
| R05 | 0 | 없음 → 0 | 0 < 0이 아니라서 빠져요 |
| R06 | `NULL` | 없음 | 반납 전이라 `where`에서 빠져요 |
| R07 | 700 | 없음 → 0 | **700원** |

`CAPTURED` 조건은 `on`에 둬야 해요. `where`로 옮기면 한 번도 안 낸 대여가 사라져서, **가장 급한 줄을 놓쳐요.**

확인하는 테스트: `./gradlew :core:test --tests "*Ch35JudgeTest"`

[[#^ex-35|문제 35]] · 배운 곳 [[#^jpa-35|35장]]

---

## JPA 한눈 비교표 ^top-13



> [!abstract] 헷갈릴 때 펼쳐 보는 표 여섯 장이에요
> 표만 보고 고르지 말고, 마지막 열이나 표 아래의 **조건**을 함께 보세요. 이유와 실험은 연결된 장에 있어요.

| 헷갈리는 것 | 표 |
|---|---|
| JPA, Hibernate, Spring Data JPA는 무엇이 다르죠? | [[#^cmp-roles\|누가 무엇을 맡나]] |
| `save`, `flush`, 커밋은 무엇이 다르죠? | [[#^cmp-ops\|부르면 무엇이 달라지나]] |
| 자식은 언제 함께 저장되고 지워지죠? | [[#^cmp-propagation\|어디까지 따라가나]] |
| 연관은 무엇으로 읽어야 하죠? | [[#^cmp-loading\|어떻게 읽을까]] |
| 동시에 고칠 때는 무엇으로 막죠? | [[#^cmp-concurrency\|무엇으로 막을까]] |
| 이 기능에는 어떤 도구를 쓰죠? | [[#^cmp-tools\|어떤 도구를 쓸까]] |

### 누가 무엇을 맡나 ^cmp-roles

표의 위쪽이 코드에 가깝고 아래쪽이 DB에 가까워요. 실제로 저장하는 것은 언제나 DB예요.

| 이름 | 무엇인가요 | 맡은 일 | 맡지 않는 일 |
|---|---|---|---|
| Querydsl | 라이브러리 | 자바 코드로 조회 문장을 조립해요. JPA에서는 JPQL이 돼요 | 실행 방식과 로딩은 JPA를 따라요 |
| Spring Data JPA | 라이브러리 | 저장소 인터페이스의 구현, 메서드 이름 쿼리, 페이지 | 변경 감지와 SQL 만들기는 Hibernate가 해요 |
| Spring 트랜잭션 | 라이브러리 | 트랜잭션을 열고 닫고, 예외를 보고 롤백을 정해요 | 되돌리는 일 자체는 DB가 해요 |
| **Jakarta Persistence(JPA)** | **약속(명세)** | `EntityManager`, 엔티티의 상태, JPQL의 규칙 | 실행할 코드가 없어요 |
| Hibernate ORM | 약속의 구현 | 변경 감지, SQL 만들기, 프록시, 배치 | DB마다 다른 동작을 없애 주지는 못해요 |
| JDBC | 자바의 표준 API | SQL을 보내고 행을 받아요 | 객체를 몰라요. 열을 하나씩 꺼내요 |
| DB | 서버 | 제약, 잠금, 격리, **확정** | 자바 객체를 몰라요 |

**ORM**은 제품 이름이 아니라 "객체와 표를 이어 주는 일"을 부르는 말이에요. Hibernate가 그 일을 하는 도구 가운데 하나예요.

- `@SoftDelete`, `@TenantId`, `@DynamicUpdate`는 표준이 아니라 **Hibernate의 기능**이에요. import의 `org.hibernate`가 표시예요.
- Spring Data JPA에는 구현 엔진이 없어요. 기본 조합에서 함께 들어온 Hibernate가 일해요.

배운 곳: [[#^jpa-01|01장]], [[#^jpa-02|02장]], [[#^jpa-19|19장]]

### 부르면 무엇이 달라지나 ^cmp-ops

| 부르는 것 | 넣는 것 | 부른 뒤의 관리 상태 | 돌려주는 것 | DB에는 |
|---|---|---|---|---|
| `persist` | 새 객체 | **넘긴 객체**가 관리돼요 | 없음 | flush 때 `INSERT`. `IDENTITY`는 바로 |
| `merge` | 새 객체나 떼어 낸 객체 | **돌려받은 객체**만 관리돼요 | 관리되는 객체 | 컨텍스트에 없으면 먼저 `SELECT`. flush 때 달라진 것을 보내요 |
| `save` | 아무 객체 | 새것이면 `persist`, 아니면 `merge`와 같아요 | 관리되는 객체 | `persist`나 `merge`와 같아요 |
| `saveAndFlush` | 아무 객체 | `save`와 같아요 | 관리되는 객체 | 밀린 SQL을 **바로** 보내요. 확정은 아니에요 |
| `flush` | - | 그대로 | 없음 | 밀린 SQL을 보내요. 확정은 아니에요 |
| `refresh` | 관리 중인 객체 | 그대로. 값은 DB의 것이 돼요 | 없음 | `SELECT` 1번. 내보내지 않은 변경은 사라져요 |
| `detach` | 관리 중인 객체 | 그 객체만 빠져요 | 없음 | 아무 일도 없어요. 밀린 변경은 사라져요 |
| `clear` | - | **전부** 빠져요 | 없음 | 아무 일도 없어요. 밀린 변경은 모두 사라져요 |
| **커밋** | - | 컨텍스트가 함께 닫혀 모두 떨어져요 | 없음 | flush한 다음 **확정해요** |
| **롤백** | - | 모두 떨어져요. 객체의 값은 **그대로**예요 | 없음 | 보낸 SQL까지 취소해요 |

커밋과 롤백의 관리 상태는 Spring이 트랜잭션마다 컨텍스트를 여닫는 **기본 설정**에서예요. OSIV를 켜면 커밋한 뒤에도 요청이 끝날 때까지 관리돼요.

배운 곳: [[#^jpa-04|04장]], [[#^jpa-05|05장]], [[#^jpa-06|06장]], [[#^jpa-07|07장]], [[#^jpa-29|29장]]

### 어디까지 따라가나 ^cmp-propagation

| 장치 | 무엇이 시작하나 | 무엇이 바뀌나 | 컨텍스트가 아나 | 놓치는 것 |
|---|---|---|---|---|
| 연관관계의 주인 | 주인 필드의 값 | 외래키 열 하나 | 알아요 | 반대쪽 목록은 우리가 맞춰야 해요 |
| `cascade` | 부모에게 한 작업(저장, 삭제) | 자식에게 같은 작업 | 알아요 | SQL로 한 작업은 전달되지 않아요 |
| `orphanRemoval` | 자식이 목록에서 빠짐 | 그 자식의 행이 지워져요 | 알아요 | 목록을 새것으로 갈아 끼우면 예외가 나요 |
| 외래키(기본) | 자식이 있는 부모의 삭제 | **삭제를 막아요** | 예외로 알아요 | - |
| `ON DELETE CASCADE` | 부모 행의 `DELETE`. 누가 보냈든 | 자식 행이 지워져요 | **몰라요** | 콜백, 메모리의 객체 |
| 벌크 쿼리 | JPQL 한 문장 | 조건에 맞는 행 | **몰라요** | cascade, `orphanRemoval`, 콜백, 버전 |

연관관계의 주인, `cascade`, `orphanRemoval`은 **객체를 거칠 때만** 움직여요. 외래키와 `ON DELETE CASCADE`는 **DB가** 누구에게나 지켜요. 돈과 이력은 외래키로 막아 두는 쪽이 안전해요.

배운 곳: [[#^jpa-12|12장]], [[#^jpa-14|14장]], [[#^jpa-27|27장]]

### 어떻게 읽을까 ^cmp-loading

최근 대여 4건의 대여소 이름과 결제 시도를 읽은 실제 결과예요. 대여소는 2곳, 결제 시도는 5건이에요.

| 방법 | 쿼리 | 행 | 칸 | 페이지를 나눌 때 |
|---|---|---|---|---|
| 하나씩 지연 로딩 | 7번 | 11 | 59 | 돼요. 쿼리가 줄마다 늘어요 |
| fetch join, EntityGraph | **1번** | 6 | 90 | 컬렉션이 있으면 전부 읽고 메모리에서 자를 수 있어요 |
| 배치 로딩 | 3번 | 11 | 59 | **돼요.** 나눈 다음에 읽어요 |
| 단건만 fetch join + 배치 | 2번 | 9 | 65 | **돼요.** 엔티티 조회의 기본으로 권해요 |
| DTO(성공액만) | **1번** | **4** | **12** | **돼요.** 줄이 늘지 않게 묶었을 때예요 |

행의 수가 달라져도 그대로인 성질은 이래요.

| 방법 | 쿼리 수를 정하는 것 | 메모리에 남는 것 | 조심할 것 |
|---|---|---|---|
| 지연 로딩 | 단건은 서로 다른 대상의 수, 컬렉션은 주인의 수 | 엔티티 | 컨텍스트가 닫히면 예외가 나요 |
| fetch join | 1번 | 엔티티. DB가 보낸 겹친 행은 접혀요 | `List` 둘은 실패하고, `Set` 둘은 곱한 만큼 읽어요 |
| EntityGraph | 1번 | 엔티티 | 적지 않은 연관은 `fetchgraph`와 `loadgraph`가 다르게 다뤄요 |
| 배치 로딩 | 대상의 수 ÷ 배치 크기 | 엔티티 | 크기를 크게 하면 필요 없는 것도 끌고 와요 |
| DTO | 적은 대로 | 관리하지 않는 값 | 고쳐도 저장되지 않아요 |

배운 곳: [[#^jpa-20|20장]], [[#^jpa-21|21장]], [[#^jpa-22|22장]], [[#^jpa-23|23장]]

### 무엇으로 막을까 ^cmp-concurrency

| 방법 | 막는 것 | 막지 못하는 것 | 진 쪽이 아는 때 |
|---|---|---|---|
| 엔티티만 바꾸기 | 없음 | 앞사람의 수정을 덮어써요 | 모르고 지나가요 |
| 버전 검사(`@Version`) | 내가 읽은 뒤의 변경을 덮어쓰는 일 | 같은 요청이 두 번 온 것. 화면이 오래된 것 | flush나 커밋 때 예외 |
| 먼저 잠그기(`for update`) | 읽는 동안의 변경 | 외부 API, 다른 DB의 일 | 기다린 다음 최신 값을 읽고 |
| 조건부 `UPDATE` | 조건이 깨진 변경 | 여러 표에 걸친 규칙 | 바로. 바뀐 행이 0이에요 |
| 멱등 키 + 유일 제약 | **같은 요청**의 두 번째 처리 | 서로 다른 사람의 경쟁 | 처음의 결과를 돌려받아요 |

- 경쟁과 재전송은 다른 문제예요. 자전거 승인은 **버전이나 조건부 갱신 하나**와 **멱등 키**를 함께 써요.
- 격리 수준만으로 막으려고 하지 마세요. 같은 `REPEATABLE READ`에서 PostgreSQL은 겹친 갱신을 거절했고 MySQL은 덮어썼어요.

배운 곳: [[#^jpa-26|26장]], [[#^jpa-34|34장]]

### 어떤 도구를 쓸까 ^cmp-tools

| 도구 | 고를 때 | 피할 때 | 돌멩이 서비스에서 바꾼 사례 |
|---|---|---|---|
| 엔티티 조회와 변경 감지 | 규칙을 지키며 몇 건을 바꿔요 | 수만 건을 바꾸거나 합계를 내요 | 대여소 이름, 자전거 확보 |
| JPQL | 엔티티나 DTO를 정해진 조건으로 읽어요 | 조건이 자주 바뀌어요 | 최근 대여 목록을 DTO로 |
| Querydsl JPA | 선택 조건이 많고 컴파일할 때 확인하고 싶어요 | 조회가 몇 개뿐이에요 | 선택 조건 다섯 개의 검색 |
| 네이티브 SQL | DB의 기능이나 복잡한 집계가 필요해요 | DB를 바꿀 계획이 있어요 | 하루 매출. 엔티티 대신 SQL 하나로 |
| JDBC | 많은 행을 넣거나 옮겨요 | 행마다 자바의 규칙을 거쳐야 해요 | 지난 대여 9만 건 옮기기 |

9만 건을 옮긴 실제 결과예요(MySQL 8.4, 이 교재의 실습 환경). 여러분의 환경에서는 숫자가 달라요.

| 방법 | 시간(중앙값) | 새로 만든 객체 |
|---|---|---|
| 엔티티로 읽고 저장 | 3,739ms | 약 1,319MB |
| 값만 읽고 JDBC로 묶어 저장 | 1,939ms | 약 452MB |
| `INSERT … SELECT` | **1,044ms** | **약 3MB** |

배운 곳: [[#^jpa-16|16장]], [[#^jpa-19|19장]], [[#^jpa-28|28장]], [[#^jpa-32|32장]], [[#^jpa-35|35장]]

---

## JPA 면접 질문 ^top-14



> [!abstract] 본문항 36개와 꼬리 질문 72개예요
> 질문만 보고 **소리 내어 30초** 답한 다음 펼쳐 보세요. 외우는 답이 아니라, 빠뜨린 조건을 찾는 거울로 쓰세요.

| 채점 | 뜻 |
|---|---|
| 꼭 나와야 할 것 | 하나라도 빠지면 다시 읽어요 |
| 한 걸음 더 | 이것까지 말하면 실제로 써 본 사람으로 들려요 |
| 틀린 답 | 그럴듯하지만 사실이 아닌 말이에요 |

### 1부. 코드 두 줄에서 시작하기

#### 00. JPA에서 `save`를 호출하지 않아도 수정이 저장되는 이유를 설명해 주세요. ^iv-00

> [!success]- 30초 답과 채점 기준
> 트랜잭션 안에서 `EntityManager`가 읽어 온 엔티티는 관리 상태입니다. Hibernate는 처음 읽은 값을 기억해 두었다가, 커밋 직전의 flush에서 지금 값과 비교해 달라진 것만 `UPDATE`로 보냅니다. 그래서 `save`가 없어도 저장됩니다. 다만 관리 상태가 아니거나 트랜잭션이 롤백되면 저장되지 않습니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 관리 상태, 처음 값과의 비교, flush와 커밋의 구분 |
> | 한 걸음 더 | 저장이 **안 되는** 조건을 하나 이상 말해요 |
> | 틀린 답 | "setter를 부르는 순간 `UPDATE`가 나갑니다"<br>값을 바꾼 줄에서는 SQL이 없어요. flush할 때 나가요 |

> [!question]- 꼬리 질문: `UPDATE` 로그가 찍혔는데 값이 그대로라면 무엇부터 확인하시겠어요?
> 트랜잭션의 끝부터 봐요. 커밋됐는지 롤백됐는지, 다른 요청이 뒤에 덮어쓰지 않았는지 확인하고, 새 트랜잭션에서 직접 읽어요.

> [!question]- 꼬리 질문: `merge`에 넘긴 객체를 계속 수정하면 어떻게 되나요?
> 넘긴 객체는 여전히 관리되지 않아서 그 뒤의 수정은 사라져요. `merge`가 **돌려준** 객체를 고쳐야 해요.

배운 곳 [[#^jpa-00|00장]]

#### 01. JPA, Hibernate, Spring Data JPA의 차이를 설명해 주세요. ^iv-01

> [!success]- 30초 답과 채점 기준
> JPA는 자바에서 객체와 표를 잇는 방법을 정한 표준 명세이고, 지금 이름은 Jakarta Persistence입니다. Hibernate는 그 약속을 실제로 구현한 라이브러리라 SQL을 만들고 변경을 감지합니다. Spring Data JPA는 그 위에서 저장소 인터페이스의 구현을 만들어 주는 편의 도구입니다. 실제로 DB와 통신하는 것은 맨 아래의 JDBC 드라이버입니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 명세, 구현, 편의 계층의 구분. JDBC가 여전히 아래에 있다는 점 |
> | 한 걸음 더 | `@SoftDelete`처럼 Hibernate에만 있는 기능을 예로 들어요 |
> | 틀린 답 | "JPA를 쓰면 JDBC를 안 씁니다"<br>Hibernate도 JDBC로 SQL을 보내요 |

> [!question]- 꼬리 질문: JPA를 쓰면 SQL 실행 횟수가 줄어드나요?
> 보장하지 않아요. 같은 행을 다시 찾을 때는 줄지만, 지연 로딩으로 오히려 늘 수도 있어요. 세어 봐야 알아요.

> [!question]- 꼬리 질문: 어떤 기능이라면 JPA를 쓰지 않으시겠어요?
> 여러 표를 묶는 통계, 수십만 건을 바꾸는 작업, 객체로 다룰 규칙이 없는 읽기 화면이에요. 그때는 SQL이나 DTO 조회를 써요.

배운 곳 [[#^jpa-01|01장]]

#### 02. 인터페이스만 만들었는데 Spring Data JPA 저장소가 동작하는 이유는 무엇인가요? ^iv-02

> [!success]- 30초 답과 채점 기준
> Spring Data가 시작할 때 인터페이스마다 프록시 객체를 만들어 빈으로 등록합니다. `save`나 `findById` 같은 기본 메서드는 `SimpleJpaRepository`가 `EntityManager`를 불러 처리합니다. 메서드 이름이나 `@Query`로 적은 조회는 시작할 때 미리 분석해 둔 쿼리 객체가 실행합니다. 이 프록시에는 트랜잭션 처리도 들어 있습니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 프록시, `SimpleJpaRepository`, 그 아래의 `EntityManager` |
> | 한 걸음 더 | 서비스에 트랜잭션이 없으면 메서드마다 트랜잭션이 따로 열린다고 말해요 |
> | 틀린 답 | "컴파일할 때 구현 클래스가 생깁니다"<br>기본 방식은 실행할 때 프록시를 만들어요 |

> [!question]- 꼬리 질문: `EntityManager`는 스레드에 안전하지 않은데 필드로 주입받아 써도 되는 이유는요?
> 주입받은 것은 진짜가 아니라 공유용 대역이에요. 부를 때마다 지금 트랜잭션에 묶인 진짜 `EntityManager`로 넘겨요.

> [!question]- 꼬리 질문: 트랜잭션 안에서 오래 걸리는 외부 호출을 하면 왜 위험한가요?
> 그동안 DB 연결과 행 잠금을 쥐고 있어요. 외부가 느려지면 풀이 바닥나서 상관없는 요청까지 멈춰요.

배운 곳 [[#^jpa-02|02장]]

#### 03. 운영에서 '저장이 안 돼요'라는 신고가 왔는데 `UPDATE` 로그는 있어요. 어떻게 확인하시겠어요? ^iv-03

> [!success]- 30초 답과 채점 기준
> `UPDATE` 로그는 보냈다는 뜻이지 남았다는 뜻이 아닙니다. 먼저 그 트랜잭션이 커밋됐는지 롤백됐는지 확인하고, 바뀐 행 수가 1인지 봅니다. 그다음 어느 DB와 어느 행을 보고 있는지 맞춰 보고, 새 트랜잭션에서 그 키로 직접 읽습니다. 값이 맞다면 뒤에 온 다른 요청이 덮어썼는지 이력을 봅니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 커밋과 롤백, 바뀐 행 수, 새 트랜잭션에서 읽기 |
> | 한 걸음 더 | 덮어쓰기(다른 요청)를 원인 후보에 넣어요 |
> | 틀린 답 | "로그가 있으니 저장은 됐고 화면 문제입니다"<br>롤백, 0행 갱신, 덮어쓰기를 하나도 지우지 못했어요 |

> [!question]- 꼬리 질문: Hibernate 통계의 문장 수와 DB가 받은 문장 수가 다를 수 있는 이유는요?
> 세는 층이 달라서예요. 통계는 Hibernate가 준비한 문장을 세고, `JdbcTemplate`이 보낸 SQL은 세지 않아요. 배치로 묶은 것도 다르게 셀 수 있어요.

> [!question]- 꼬리 질문: 운영에서 바인딩 로그를 켜 두면 무엇이 문제인가요?
> 로그의 양이 크게 늘고, 이름이나 전화번호 같은 개인정보가 로그에 남아요. 필요한 곳만 짧게, 값은 가려서 켜요.

배운 곳 [[#^jpa-03|03장]]

### 2부. 객체의 생명주기와 트랜잭션 안의 상태

#### 04. JPA의 1차 캐시는 무엇이고, 애플리케이션 전체의 캐시와 어떻게 다른가요? ^iv-04

> [!success]- 30초 답과 채점 기준
> 1차 캐시는 영속성 컨텍스트가 키마다 객체를 하나씩 기억하는 보관함입니다. 보통 트랜잭션과 함께 생겼다가 사라지고, 다른 요청과 나누지 않습니다. 목적은 속도보다 한 작업 안에서 같은 행을 같은 객체로 다루는 것입니다. 애플리케이션 전체가 나눠 쓰는 것은 2차 캐시이고 따로 켜야 합니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 범위(컨텍스트 하나), 같은 행이면 같은 객체, 2차 캐시와의 구분 |
> | 한 걸음 더 | 이미 관리 중인 객체는 다시 조회해도 옛 값을 유지한다고 말해요 |
> | 틀린 답 | "한 번 읽으면 다음 요청부터 DB에 안 갑니다"<br>요청이 바뀌면 컨텍스트도 바뀌어 다시 읽어요 |

> [!question]- 꼬리 질문: JPQL로 조회해도 같은 객체가 나오는데, 그럼 JPQL도 SELECT를 생략하나요?
> 아니에요. JPQL은 늘 DB에 가요. 돌아온 행의 키로 보관함을 찾아서, 이미 있으면 그 객체를 돌려줄 뿐이에요.

> [!question]- 꼬리 질문: `find`와 `getReference`는 언제 다르게 쓰나요?
> 값이 필요하면 `find`, 외래키로 연결만 할 거면 `getReference`예요. `getReference`는 바로 조회하지 않아서, 없는 키라면 나중에야 드러나요.

배운 곳 [[#^jpa-04|04장]]

#### 05. Spring Data JPA의 `save`가 `INSERT`인지 `UPDATE`인지 어떻게 결정되나요? ^iv-05

> [!success]- 30초 답과 채점 기준
> Spring Data는 엔티티가 새것인지 보고, 새것이면 `persist`를, 아니면 `merge`를 부릅니다. 버전 필드가 객체 타입이면 그 값이 비었는지로, 없으면 식별자가 비었는지로 판단합니다. 엔티티가 `Persistable`을 구현했다면 `isNew()`를 따릅니다. DB에 있는지 물어보고 정하는 것이 아닙니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 새것 판단의 기준(버전, 식별자, `Persistable`), `persist`와 `merge` |
> | 한 걸음 더 | 키를 직접 넣으면 `merge`로 간다고 말해요 |
> | 틀린 답 | "DB에 있으면 `UPDATE`, 없으면 `INSERT`입니다"<br>결과가 그렇게 보일 수는 있지만 판단은 객체만 보고 해요 |

> [!question]- 꼬리 질문: 키를 직접 할당하는 엔티티를 `save`하면 왜 `SELECT`가 먼저 나가나요?
> 키가 채워져 있어 새것이 아니라고 보고 `merge`를 불러요. `merge`는 합칠 대상을 찾으려고 먼저 읽어요.

> [!question]- 꼬리 질문: `save`가 돌려준 객체를 꼭 써야 하는 이유는요?
> `merge`로 갔다면 관리되는 것은 **돌려받은 객체**예요. 넘긴 객체를 고치면 저장되지 않아요.

배운 곳 [[#^jpa-05|05장]]

#### 06. 변경 감지는 어떻게 동작하고, `UPDATE`는 언제 실행되나요? ^iv-06

> [!success]- 30초 답과 채점 기준
> Hibernate는 엔티티를 읽을 때 각 필드의 처음 값을 따로 보관합니다. flush가 일어나면 관리 중인 엔티티의 지금 값과 비교해, 다른 것이 있으면 `UPDATE`를 만듭니다. flush는 직접 부를 때, 커밋 직전, 그리고 영향받을 수 있는 쿼리를 실행하기 직전에 일어납니다. 그래서 값을 바꾼 줄과 SQL이 나간 줄이 다릅니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 처음 값의 보관, 비교, flush가 일어나는 세 때 |
> | 한 걸음 더 | 관리 중인 객체가 많으면 비교하는 데도 시간이 든다고 말해요 |
> | 틀린 답 | "바뀐 열만 `UPDATE`에 들어갑니다"<br>기본은 모든 열이에요. 바뀐 열만 쓰려면 `@DynamicUpdate`가 필요해요 |

> [!question]- 꼬리 질문: flush와 커밋은 어떻게 다른가요?
> flush는 SQL을 보내는 일, 커밋은 확정하는 일이에요. flush한 뒤에도 롤백할 수 있어요.

> [!question]- 꼬리 질문: 같은 트랜잭션에서 JPA로 바꾼 값을 JDBC로 읽었는데 옛 값이 나왔어요. 왜일까요?
> `JdbcTemplate`은 Hibernate를 거치지 않아서 flush를 부르지 않아요. JDBC로 읽기 전에 `em.flush()`를 불러요.

배운 곳 [[#^jpa-06|06장]]

#### 07. 수정 API에서 `merge`와 변경 감지 중 무엇을 쓰시겠어요? 이유는요? ^iv-07

> [!success]- 30초 답과 채점 기준
> 변경 감지를 씁니다. 트랜잭션 안에서 키로 엔티티를 찾고, 요청에 들어온 값만 의미 있는 메서드로 바꿉니다. `merge`는 넘긴 객체의 모든 필드를 덮어쓰므로, 화면이 보내지 않은 값이 `null`로 저장되거나 다른 사람의 수정을 지울 수 있습니다. 동시에 고칠 수 있는 자료라면 버전도 확인합니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 필요한 필드만 바꾸기, `merge`가 `null`까지 덮어쓰는 문제 |
> | 한 걸음 더 | 버전 확인을 덧붙여요 |
> | 틀린 답 | "`merge`는 바뀐 필드만 합쳐 줍니다"<br>전부 복사해요. 합치는 것이 아니라 덮어쓰는 거예요 |

> [!question]- 꼬리 질문: `em.clear()`를 부르기 전에 확인해야 할 것은 무엇인가요?
> 내보내지 않은 변경이 있는지예요. 있다면 먼저 `flush`해요. 그 뒤로 옛 변수를 계속 쓰는 코드가 없는지도 봐요.

> [!question]- 꼬리 질문: 트랜잭션이 롤백된 뒤 그 엔티티를 다시 저장하려고 하면 어떤 문제가 있나요?
> DB는 되돌아갔지만 객체에는 바꾼 값, 새 번호, 올라간 버전이 남아 있어요. 버리고 새 트랜잭션에서 다시 읽어요.

배운 곳 [[#^jpa-07|07장]]

### 3부. 정확한 엔티티와 키 설계

#### 08. 엔티티에 setter를 두지 않는 이유가 무엇인가요? ^iv-08

> [!success]- 30초 답과 채점 기준
> setter가 열려 있으면 어디서 왜 바뀌었는지 찾기 어렵고, 규칙을 건너뛴 상태를 만들 수 있습니다. 변경 감지가 있으니 값을 바꾸는 순간 저장 대상이 된다는 점에서 더 위험합니다. 그래서 `rename`이나 `close`처럼 업무의 뜻이 있는 메서드 안에서 규칙을 검사하고 바꿉니다. JPA가 쓰는 기본 생성자는 `protected`로 둡니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 규칙을 지키는 자리, 변경 감지와 이어지는 위험 |
> | 한 걸음 더 | 자바의 규칙과 DB 제약을 함께 둔다고 말해요 |
> | 틀린 답 | "JPA가 setter를 요구하니 어쩔 수 없습니다"<br>필드에 매핑을 적으면 setter가 필요 없어요 |

> [!question]- 꼬리 질문: `@NotNull`, `@Column(nullable = false)`, DB의 `NOT NULL`은 각각 언제 검사하나요?
> `@NotNull`은 저장 전에 자바에서, `@Column(nullable = false)`는 주로 표를 만들 때, DB의 `NOT NULL`은 모든 SQL에서 검사해요. 마지막 것만 우회할 수 없어요.

> [!question]- 꼬리 질문: 엔티티를 그대로 API 응답으로 쓰면 무엇이 문제인가요?
> 숨겨야 할 값이 새고, 지연 로딩이 줄줄이 실행되고, 표를 바꾸면 API가 함께 바뀌어요. 응답용 DTO를 둬요.

배운 곳 [[#^jpa-08|08장]]

#### 09. `IDENTITY`를 쓰면 왜 JDBC 배치 INSERT가 되지 않나요? ^iv-09

> [!success]- 30초 답과 채점 기준
> `IDENTITY`는 행을 넣어야 번호를 알 수 있습니다. 그런데 `persist`한 엔티티는 바로 키가 있어야 컨텍스트가 관리할 수 있습니다. 그래서 Hibernate는 모아 두지 못하고 `INSERT`를 바로 보냅니다. 한 건씩 나가니 묶을 것이 없습니다. PostgreSQL이라면 시퀀스를, MySQL이라면 키를 직접 정하거나 JDBC로 넣는 방법을 씁니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | `persist`에 키가 필요하다는 점, 넣어야 번호를 안다는 점 |
> | 한 걸음 더 | 읽기와 수정에는 이 제약이 없다고 구분해요 |
> | 틀린 답 | "`batch_size`를 설정하면 `IDENTITY`도 묶입니다"<br>Hibernate는 이 전략의 `INSERT`를 묶지 않아요 |

> [!question]- 꼬리 질문: 그럼 `SEQUENCE`는 번호를 얻으러 매번 DB에 가니까 더 느린 것 아닌가요?
> 한 번 다녀올 때 50개처럼 묶음으로 받아 와요. 50건을 넣는데 번호는 한두 번만 물어요.

> [!question]- 꼬리 질문: 자동 증가 번호에 빈칸이 생기는 이유는 무엇이고, 그게 문제가 되나요?
> 롤백했거나, 받아 둔 번호를 다 쓰기 전에 서버가 꺼졌을 때예요. 고유하기만 하면 되므로 문제가 아니에요. 빈칸 없는 번호가 필요하면 업무용 번호를 따로 둬요.

배운 곳 [[#^jpa-09|09장]]

#### 10. 복합키 클래스에 `equals`와 `hashCode`가 왜 꼭 필요한가요? ^iv-10

> [!success]- 30초 답과 채점 기준
> 영속성 컨텍스트가 엔티티를 찾는 열쇠가 식별자 객체이기 때문입니다. 값이 같은 새 키로 찾았을 때 같은 것으로 보아야 이미 있는 엔티티를 돌려줄 수 있습니다. 그래서 키를 이루는 모든 필드로 `equals`와 `hashCode`를 만들어야 합니다. 하나라도 빠지면 다른 지역의 같은 번호를 같은 행으로 볼 수 있습니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 컨텍스트가 키로 찾는다는 점, 모든 필드로 비교 |
> | 한 걸음 더 | DB의 문자 비교 규칙(대소문자)과 어긋날 수 있다고 말해요 |
> | 틀린 답 | "편의를 위한 것이라 없어도 저장은 됩니다"<br>같은 행이 두 객체가 되거나 엉뚱한 객체가 나와요 |

> [!question]- 꼬리 질문: 엔티티의 `hashCode`를 생성된 ID로 만들면 어떤 일이 생기나요?
> 저장하기 전에는 `null`, 저장한 뒤에는 번호라서 값이 바뀌어요. 저장 전에 `Set`에 넣은 것을 다시 찾지 못해요.

> [!question]- 꼬리 질문: `getClass()`와 `instanceof` 중 무엇으로 비교해야 하나요?
> 엔티티는 프록시일 수 있어 `getClass()`가 다를 수 있어요. `instanceof`나 `Hibernate.getClass`로 비교하고, 필드 대신 getter로 읽어요. 값 타입인 키 클래스는 `record`가 해 줘요.

배운 곳 [[#^jpa-10|10장]]

#### 11. `LocalDateTime`과 `Instant` 중 무엇을 엔티티에 쓰시겠어요? ^iv-11

> [!success]- 30초 답과 채점 기준
> 이미 일어난 순간은 `Instant`로 저장합니다. 전 세계 어디서 봐도 같은 한 점이고, 화면에 보일 때만 시간대를 입히면 됩니다. `LocalDateTime`은 시간대가 없는 벽시계 글자라 서버의 시간대가 바뀌면 다른 순간으로 읽힐 수 있습니다. 매장의 문 여는 시각처럼 시계의 글자 자체가 뜻일 때는 로컬 타입이 맞습니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 순간과 벽시계 글자의 구분, 시간대를 입히는 자리 |
> | 한 걸음 더 | 드라이버와 세션의 시간대까지 맞춘다고 말해요 |
> | 틀린 답 | "DB가 `DATETIME`이면 시간대까지 저장됩니다"<br>MySQL의 `DATETIME`은 글자만 저장해요. 뜻은 우리가 약속해야 해요 |

> [!question]- 꼬리 질문: `EnumType.ORDINAL`은 왜 위험한가요? `STRING`이면 아무 문제가 없나요?
> 순서를 저장해서 중간에 상태를 끼워 넣으면 옛 자료의 뜻이 바뀌어요. `STRING`도 이름을 바꾸면 옛 자료를 읽지 못하니, 바꿀 때 이관이 필요해요.

> [!question]- 꼬리 질문: 요금 열을 `int`로 매핑하면 어떤 상황에서 문제가 생기나요?
> `NULL`이 들어 있는 행을 읽을 때 실패하거나 0으로 보여요. 아직 모르는 요금과 0원을 구분하려면 `Integer`를 써요.

배운 곳 [[#^jpa-11|11장]]

### 4부. 관계의 주인과 변경 전파

#### 12. 연관관계의 주인이 무엇인가요? 주인이 아닌 쪽만 바꾸면 어떻게 되나요? ^iv-12

> [!success]- 30초 답과 채점 기준
> 객체는 서로를 가리키는 필드가 둘이지만 표의 외래키는 하나입니다. 그래서 두 필드 가운데 어느 쪽을 보고 외래키를 쓸지 정해야 하고, 그쪽이 주인입니다. 보통 외래키 열을 가진 `@ManyToOne` 쪽입니다. 주인이 아닌 목록만 바꾸면 SQL이 나가지 않고 외래키도 그대로입니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 외래키를 쓰는 필드가 하나라는 점, 목록만 바꾸면 저장되지 않는다는 점 |
> | 한 걸음 더 | "주인"은 업무에서 더 중요하다는 뜻이 아니라고 말해요 |
> | 틀린 답 | "`mappedBy`를 쓴 쪽이 주인입니다"<br>반대예요. `mappedBy`는 "저쪽 필드를 따른다"는 표시예요 |

> [!question]- 꼬리 질문: 그럼 주인 쪽만 바꾸면 충분한가요?
> 저장은 돼요. 다만 같은 트랜잭션의 메모리에서는 목록이 옛 모습이라, 메서드 하나에서 양쪽을 맞춰요.

> [!question]- 꼬리 질문: 단방향 `@OneToMany`의 단점은 무엇인가요?
> 외래키가 상대 표에 있어서, 자식을 넣은 다음 `UPDATE`로 외래키를 채우는 SQL이 더 나가요. 자식 쪽에서는 부모를 알 수도 없어요.

배운 곳 [[#^jpa-12|12장]]

#### 13. 기본키와 외래키가 같은 열을 공유할 때 어떻게 매핑하시겠어요? ^iv-13

> [!success]- 30초 답과 채점 기준
> 쓰는 필드를 하나만 정합니다. 예를 들어 지역 열은 기본키가 쓰고, 연관에는 `insertable = false, updatable = false`를 붙여 읽기만 하게 둡니다. 대여소 번호는 따로 둔 기본 필드가 씁니다. 그리고 엔티티의 메서드 하나에서 필드와 연관을 함께 바꿔 둘이 어긋나지 않게 합니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 열 하나에 쓰는 필드 하나, 연관은 읽기 전용 |
> | 한 걸음 더 | 두 지역이 섞인 입력을 메서드에서 거절한다고 말해요 |
> | 틀린 답 | "연관의 조인 열 가운데 하나만 읽기 전용으로 둡니다"<br>한 연관의 조인 열은 모두 쓰거나 모두 읽어야 해요 |

> [!question]- 꼬리 질문: `insertable = false, updatable = false`를 붙인 연관에 새 값을 넣으면 어떻게 되나요?
> 객체에는 새 값이 보이지만 외래키는 바뀌지 않아요. 오류도 없어서 다시 읽을 때 알게 돼요.

> [!question]- 꼬리 질문: `@MapsId`는 언제 쓰나요?
> 자식의 기본키가 부모의 키를 그대로 쓰거나 포함할 때예요. 부모를 연결하면 키의 그 부분이 채워져요.

배운 곳 [[#^jpa-13|13장]]

#### 14. `CascadeType.REMOVE`와 `orphanRemoval`은 무엇이 다른가요? ^iv-14

> [!success]- 30초 답과 채점 기준
> `CascadeType.REMOVE`는 부모를 지울 때 자식에게도 지우기를 전달합니다. `orphanRemoval`은 거기에 더해, 부모의 목록에서 빠진 자식도 지웁니다. 부모는 살아 있고 자식만 떼어 낼 때 둘의 차이가 드러납니다. 둘 다 자식이 그 부모에게만 속할 때 켜야 합니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 부모를 지울 때와 목록에서 빠질 때의 구분, 혼자 소유한다는 조건 |
> | 한 걸음 더 | 벌크 삭제는 둘 다 거치지 않는다고 말해요 |
> | 틀린 답 | "`REMOVE`만 켜도 목록에서 빼면 지워집니다"<br>목록에서 뺀 자식은 그대로 남아요 |

> [!question]- 꼬리 질문: 결제 이력에 `CascadeType.ALL`을 걸면 어떤 일이 생길 수 있나요?
> 대여를 지우면 결제 이력이 함께 사라져요. 돈의 기록은 대여보다 오래 남아야 하니 전파를 켜지 않아요.

> [!question]- 꼬리 질문: 자식이 10만 건인 부모를 지울 때 어떻게 하시겠어요?
> 컬렉션을 읽어 지우면 10만 개를 메모리에 올리고 한 건씩 지워요. 자식을 먼저 벌크로 나눠 지우고 부모를 지우거나, DB의 `ON DELETE CASCADE`를 검토해요.

배운 곳 [[#^jpa-14|14장]]

#### 15. `@ManyToMany`를 실무에서 피하라고 하는 이유가 무엇인가요? ^iv-15

> [!success]- 30초 답과 채점 기준
> 연결 표에 두 외래키 말고는 아무것도 넣을 수 없기 때문입니다. 언제 연결됐는지, 누가 했는지, 몇 개인지를 묻는 순간 구조를 바꿔야 합니다. `List`로 매핑하면 하나를 빼도 연결을 모두 지우고 다시 넣기도 합니다. 그래서 처음부터 연결 엔티티를 두고 다대일 두 개로 풉니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 연결에 속성이 생긴다는 점, 연결 엔티티 |
> | 한 걸음 더 | 정말 "있다, 없다"만 필요하면 `Set`으로 써도 된다고 조건을 달아요 |
> | 틀린 답 | "JPA가 다대다를 지원하지 않습니다"<br>지원해요. 자라기 어려울 뿐이에요 |

> [!question]- 꼬리 질문: 일대일 관계에서 `LAZY`가 동작하지 않는 경우는 언제인가요?
> 외래키가 없는 쪽이에요. 상대가 있는지 알아야 `null`인지 프록시인지 정할 수 있어서 바로 조회해요.

> [!question]- 꼬리 질문: 상속 매핑 전략 세 가지를 비교하고 하나를 골라 보세요.
> 한 표(`SINGLE_TABLE`)는 조인이 없지만 자식의 열을 비워 둬야 해요. `JOINED`는 제약이 정확하지만 조인이 늘어요. `TABLE_PER_CLASS`는 부모로 물으면 합치는 쿼리가 커요. 저는 자식끼리 다른 열이 적으면 한 표를 골라요.

배운 곳 [[#^jpa-15|15장]]

### 5부. 조회를 설계하는 도구

#### 16. JPQL과 SQL은 무엇이 다른가요? ^iv-16

> [!success]- 30초 답과 채점 기준
> SQL은 표와 열에 묻고, JPQL은 엔티티와 필드에 묻습니다. Hibernate가 매핑을 보고 그 DB의 SQL로 옮깁니다. 연관을 필드처럼 쓸 수 있고 결과를 엔티티로 받을 수 있습니다. 대신 DB마다 다른 기능은 표준만으로 다 쓸 수 없고, 결국 실행되는 것은 SQL이라 만들어진 문장을 확인해야 합니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 엔티티 이름과 필드로 묻는다는 점, SQL로 옮겨진다는 점 |
> | 한 걸음 더 | 점으로 연관을 건너가면 조인이 생긴다고 말해요 |
> | 틀린 답 | "JPQL은 DB가 직접 이해합니다"<br>DB는 SQL만 받아요 |

> [!question]- 꼬리 질문: 암묵적 조인을 피하라는 이유는 무엇인가요?
> 눈에 보이지 않는 안쪽 조인이 생겨서, 연관이 없는 행이 소리 없이 빠져요. 조인을 직접 적으면 종류를 고를 수 있어요.

> [!question]- 꼬리 질문: 결과가 없을 때 `sum`은 무엇을 돌려주나요?
> `null`이에요. 0이 필요하면 `coalesce(sum(...), 0)`을 써요. `count`는 0을 돌려줘요.

배운 곳 [[#^jpa-16|16장]]

#### 17. 인터페이스만 만들었는데 저장소가 동작하는 원리를 설명해 주세요. ^iv-17

> [!success]- 30초 답과 채점 기준
> 시작할 때 Spring Data가 인터페이스를 읽어 프록시를 만들고, 메서드마다 어떻게 실행할지 정해 둡니다. 직접 구현이 있으면 그것을, `@Query`가 있으면 그 쿼리를 쓰고, 없으면 메서드 이름을 필드 이름으로 나눠 쿼리를 만듭니다. 이름이 엔티티와 맞지 않으면 시작할 때 실패합니다. 네이티브 SQL의 오타는 부를 때까지 모릅니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 이름을 분석하는 때(시작할 때), 프록시가 메서드마다 쿼리를 연결한다는 점 |
> | 한 걸음 더 | 어떤 오류가 언제 드러나는지 구분해요 |
> | 틀린 답 | "부를 때마다 메서드 이름을 해석합니다"<br>시작할 때 한 번 분석해 둬요 |

> [!question]- 꼬리 질문: 메서드 이름 쿼리, `@Query`, 직접 구현을 어떤 기준으로 나누시나요?
> 조건이 한두 개면 이름, 조인이나 집계가 있으면 `@Query`, 조건이 바뀌거나 결과를 가공하면 직접 구현이에요. 이름을 소리 내어 읽기 어려우면 옮길 때예요.

> [!question]- 꼬리 질문: `deleteByXxx`가 느린 이유는 무엇인가요?
> 먼저 조회해서 엔티티를 올리고 한 건씩 지워요. 콜백과 전파가 필요할 때는 맞지만, 많으면 `@Modifying` 쿼리로 바꿔요.

배운 곳 [[#^jpa-17|17장]]

#### 18. 조회할 때 엔티티와 DTO를 어떤 기준으로 나누시나요? ^iv-18

> [!success]- 30초 답과 채점 기준
> 바꿀 것이면 엔티티로, 보여 주기만 할 것이면 DTO로 읽습니다. 엔티티는 모든 열을 읽고 컨텍스트가 관리하므로 변경 감지와 규칙을 쓸 수 있습니다. DTO는 필요한 열만 읽고 관리하지 않아서 목록과 통계에 맞습니다. 다만 화면마다 DTO가 늘어나므로, 한두 건을 보여 주는 화면은 엔티티로 읽어 변환해도 충분합니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 바꿀지 보여 줄지의 기준, 관리 여부의 차이 |
> | 한 걸음 더 | 조인으로 행이 늘 수 있어 DTO도 결과를 검산한다고 말해요 |
> | 틀린 답 | "DTO가 빠르니 항상 DTO입니다"<br>변경에는 규칙과 버전이 필요하고, 한 건 조회의 차이는 작아요 |

> [!question]- 꼬리 질문: 인터페이스 프로젝션을 쓰면 항상 필요한 열만 읽나요?
> 닫힌 프로젝션만 그래요. 계산식을 쓴 열린 프로젝션이나 연관을 담은 중첩 프로젝션은 엔티티를 더 읽어요.

> [!question]- 꼬리 질문: 네이티브 쿼리의 합계를 `Long`으로 바로 바꾸면 왜 위험한가요?
> DB와 드라이버에 따라 `BigDecimal`이나 `Long`으로 와요. 바로 형 변환하면 실행할 때 `ClassCastException`이 나니 `Number`로 받아 바꿔요.

배운 곳 [[#^jpa-18|18장]]

#### 19. 선택 조건이 많은 검색을 어떻게 구현하시겠어요? ^iv-19

> [!success]- 30초 답과 채점 기준
> 값이 들어온 조건만 붙이는 방식으로 만듭니다. Criteria나 Specification, Querydsl로 조건을 조각내어 합칠 수 있습니다. 지역처럼 빠지면 안 되는 조건은 선택 조건과 섞지 않고, 그것을 꼭 받는 메서드로 감쌉니다. 정렬할 필드는 허용 목록으로 제한하고, 값은 늘 파라미터로 묶습니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 있는 조건만 붙이기, 필수 조건의 분리, 정렬 허용 목록 |
> | 한 걸음 더 | 조건이 하나도 없을 때의 상한을 말해요 |
> | 틀린 답 | "`(:name is null or name = :name)`을 전부 붙이면 됩니다"<br>작은 표에서는 동작하지만 인덱스를 고르기 어려운 문장이 돼요. 실행 계획을 봐야 해요 |

> [!question]- 꼬리 질문: 여러 지역이나 회사의 데이터가 한 표에 있을 때, 필터 누락을 어떻게 막나요?
> 저장소의 공개 메서드가 지역을 반드시 받게 하고, 다른 지역의 같은 번호를 넣은 시험을 둬요. DB의 행 수준 보안이나 `@TenantId`도 있지만 네이티브 SQL은 따로 봐야 해요.

> [!question]- 꼬리 질문: Querydsl을 도입할 때 고려할 점은 무엇인가요?
> 원래의 Querydsl은 갱신이 뜸해서 어느 배포판을 쓸지, Jakarta용인지, 생성 코드가 빌드에서 잘 만들어지는지 확인해요. 도구 하나를 더 지고 가는 비용이에요.

배운 곳 [[#^jpa-19|19장]]

### 6부. 로딩과 N+1과 페이지네이션

#### 20. 지연 로딩은 어떻게 동작하나요? ^iv-20

> [!success]- 30초 답과 채점 기준
> 연관을 `LAZY`로 두면 진짜 객체 대신 프록시를 넣어 둡니다. 프록시는 키만 알고 있다가, 다른 값을 묻는 순간 열려 있는 영속성 컨텍스트를 통해 `SELECT`를 보내 채웁니다. 컬렉션은 전용 컬렉션 객체가 처음 들여다볼 때 채웁니다. 컨텍스트가 닫힌 뒤라면 `LazyInitializationException`이 납니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 프록시, 처음 쓸 때의 `SELECT`, 컨텍스트가 열려 있어야 한다는 점 |
> | 한 걸음 더 | `LAZY`는 표준에서 힌트라고 말해요 |
> | 틀린 답 | "`getStation()`을 부르면 쿼리가 나갑니다"<br>꺼내는 것만으로는 안 나가요. 이름처럼 키가 아닌 것을 물을 때 나가요 |

> [!question]- 꼬리 질문: 프록시의 `getId()`는 왜 쿼리를 만들지 않나요? 항상 그런가요?
> 외래키로 이미 키를 알고 있어서예요. 필드에 매핑을 적고 키의 getter를 부를 때 그래요. 이름이 다른 메서드로 키를 읽으면 조회할 수도 있어요.

> [!question]- 꼬리 질문: `LazyInitializationException`을 만나면 어떻게 고치시겠어요?
> 필요한 것을 그 조회에서 함께 읽거나, 트랜잭션 안에서 DTO로 만들어요. `EAGER`로 바꾸거나 OSIV를 켜는 것은 원인을 숨겨요.

배운 곳 [[#^jpa-20|20장]]

#### 21. N+1 문제가 무엇인지, N이 정확히 무엇인지 설명해 보세요. ^iv-21

> [!success]- 30초 답과 채점 기준
> 목록을 한 번 조회한 뒤, 연관을 읽으려고 추가 조회가 N번 나가는 문제입니다. N은 목록의 건수가 아닐 수 있습니다. 단건 연관은 서로 다른 대상의 수만큼, 컬렉션은 주인의 수만큼 나갑니다. 예를 들어 대여 1,000건이 대여소 40곳을 가리키면, 대여소 때문에 늘어나는 조회는 40번입니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 1은 목록, N은 추가 조회. 단건과 컬렉션에서 N이 다르다는 점 |
> | 한 걸음 더 | 배치 크기와 캐시가 횟수를 바꾼다고 말해요 |
> | 틀린 답 | "`EAGER`로 바꾸면 사라집니다"<br>JPQL에서는 `EAGER`도 하나씩 더 조회해요 |

> [!question]- 꼬리 질문: 대여 네 건이 모두 같은 대여소를 가리키면 쿼리는 몇 번인가요?
> 목록 한 번에 대여소 한 번, 모두 두 번이에요. 두 번째부터는 1차 캐시에서 나와요.

> [!question]- 꼬리 질문: 쿼리가 한 번뿐인데 N+1이 숨어 있을 수 있나요? 무엇을 보고 확인하나요?
> 숨어 있을 수 있어요. DTO의 서브쿼리나 DB의 반복 실행처럼 문장 하나 안에서 행마다 일을 할 때예요. 쿼리 수와 함께 읽은 행과 실행 계획을 봐요.

배운 곳 [[#^jpa-21|21장]]

#### 22. N+1을 해결하는 방법들을 비교해 보세요. ^iv-22

> [!success]- 30초 답과 채점 기준
> 단건 연관은 fetch join으로 한 번에 읽습니다. 행이 늘지 않습니다. 컬렉션은 조인하면 부모 행이 자식 수만큼 늘고 페이지를 나누기 어려우므로 배치 로딩을 씁니다. `EntityGraph`는 fetch join과 비슷한 일을 쿼리 문장 밖에서 지정합니다. 화면에 보여 줄 값만 필요하면 DTO로 바로 조회합니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 단건과 컬렉션의 구분, 행이 늘어나는 문제, 배치 로딩 |
> | 한 걸음 더 | 쿼리 수, 행 수, 열 수를 함께 비교한다고 말해요 |
> | 틀린 답 | "fetch join이 언제나 가장 좋습니다"<br>쿼리는 한 번이어도 읽은 행이 몇 배가 될 수 있어요 |

> [!question]- 꼬리 질문: 컬렉션 두 개를 동시에 fetch join하면 어떤 일이 생기나요?
> 둘의 곱만큼 행이 나와요. `List` 둘이면 `MultipleBagFetchException`으로 막히고, `Set`으로 바꾸면 오류만 사라지고 행은 그대로예요.

> [!question]- 꼬리 질문: fetch join한 컬렉션에 조건을 걸면 왜 위험한가요?
> 컬렉션의 일부만 채운 엔티티가 관리돼요. 같은 트랜잭션의 다른 코드는 그것을 전부로 믿어요. 일부가 필요하면 DTO로 읽어요.

배운 곳 [[#^jpa-22|22장]]

#### 23. offset 방식과 커서 방식의 차이를 설명하고, 커서를 어떻게 설계할지 말해 보세요. ^iv-23

> [!success]- 30초 답과 채점 기준
> offset은 앞의 행을 세면서 건너뛰어 뒤로 갈수록 느리고, 그 사이에 새 자료가 들어오면 겹치거나 빠질 수 있습니다. 커서는 마지막으로 본 값 다음부터 읽으므로 뒤쪽도 비슷한 속도입니다. 대신 원하는 쪽으로 바로 뛰어갈 수 없습니다. 커서에는 정렬에 쓴 값을 모두 담고, 순서가 하나로 정해지도록 번호를 마지막에 넣습니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 건너뛰는 비용, 겹침과 누락, 순서를 하나로 정하는 번호 |
> | 한 걸음 더 | 커서의 값을 믿지 않고 지역은 로그인 정보로 정한다고 말해요 |
> | 틀린 답 | "시각만으로 커서를 만들면 됩니다"<br>같은 시각의 자료가 둘이면 하나를 잃어요 |

> [!question]- 꼬리 질문: 컬렉션을 fetch join하면서 페이징하면 어떻게 되나요? 버전에 따라 다른가요?
> 달라요. Hibernate 7.4는 부모를 먼저 나누는 서브쿼리를 만들 때도 있지만, 정렬에 따라 전부 읽어 메모리에서 잘라요. 경고 `HHH90003004`가 나오는지 보고, 되도록 배치로 나눠 읽어요.

> [!question]- 꼬리 질문: 커서 조건에서 회사(지역) 필터가 풀리는 버그는 어떻게 생기나요?
> `or`를 괄호로 묶지 않을 때예요. `지역 and 이전 시각 or 같은 시각…`은 뒤쪽 조건에 지역이 걸리지 않아요.

배운 곳 [[#^jpa-23|23장]]

### 7부. 쓰기 경계와 동시성

#### 24. `@Transactional`은 어떻게 동작하나요? ^iv-24

> [!success]- 30초 답과 채점 기준
> Spring이 그 빈을 프록시로 감싸고, 메서드를 부르기 전에 트랜잭션을 열고 끝난 뒤 커밋하거나 롤백합니다. 기본으로는 `RuntimeException`과 `Error`가 밖으로 나왔을 때만 롤백하고, 검사 예외는 커밋합니다. 프록시를 지나는 호출에만 적용되므로 어떻게 부르는지가 중요합니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 프록시, 기본 롤백 규칙, 검사 예외는 커밋 |
> | 한 걸음 더 | 커밋 단계에서도 예외가 날 수 있다고 말해요 |
> | 틀린 답 | "예외가 나면 무조건 롤백합니다"<br>안에서 잡으면 프록시는 모르고, 검사 예외는 기본이 커밋이에요 |

> [!question]- 꼬리 질문: 같은 클래스의 메서드를 부르면 왜 적용되지 않나요?
> `this`로 부르면 프록시를 지나지 않아서예요. 다른 빈으로 나누거나 `TransactionTemplate`으로 직접 열어요.

> [!question]- 꼬리 질문: 예외를 잡았는데 `UnexpectedRollbackException`이 났어요. 왜 그런가요?
> 안쪽 메서드가 같은 트랜잭션에 이미 "롤백만 가능" 표시를 남겼어요. 바깥이 예외를 잡고 커밋하려다 알게 돼요. 잡아서 계속하려면 안쪽을 다른 트랜잭션으로 나눠야 해요.

배운 곳 [[#^jpa-24|24장]]

#### 25. `REQUIRED`와 `REQUIRES_NEW`는 무엇이 다른가요? ^iv-25

> [!success]- 30초 답과 채점 기준
> `REQUIRED`는 이미 열린 트랜잭션이 있으면 거기에 참여하고, 없으면 새로 엽니다. 그래서 함께 커밋되고 함께 롤백됩니다. `REQUIRES_NEW`는 바깥을 잠시 멈추고 새 트랜잭션을 엽니다. 안쪽이 먼저 커밋되므로 바깥이 실패해도 남습니다. 대신 연결을 동시에 두 개 쓰고, 바깥의 아직 확정되지 않은 변경은 보지 못합니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 참여와 새로 열기, 따로 커밋된다는 점, 연결이 둘이라는 점 |
> | 한 걸음 더 | 바깥이 잠근 행을 안쪽이 기다리는 상황을 말해요 |
> | 틀린 답 | "메서드가 둘이면 트랜잭션도 둘입니다"<br>기본 전파에서는 하나예요 |

> [!question]- 꼬리 질문: `REQUIRES_NEW`를 쓰다가 서비스 전체가 멈췄어요. 어떤 일이 일어났을까요?
> 바깥이 연결을 쥔 채 안쪽이 하나를 더 기다려요. 요청이 한꺼번에 몰려 모두가 두 번째 연결을 기다리면, 돌려줄 사람이 없어 시간 초과까지 멈춰요.

> [!question]- 꼬리 질문: 결제 API 호출은 트랜잭션 안과 밖 중 어디에 두시겠어요?
> 밖이에요. 안에 두면 응답을 기다리는 동안 연결과 잠금을 쥐고, 롤백해도 결제는 되돌아오지 않아요. 요청을 먼저 기록하고, 밖에서 부르고, 결과를 새 트랜잭션에 적어요.

배운 곳 [[#^jpa-25|25장]]

#### 26. 낙관적 잠금과 비관적 잠금은 언제 쓰나요? ^iv-26

> [!success]- 30초 답과 채점 기준
> 낙관적 잠금은 먼저 고치고, 저장할 때 버전이 그대로인지 확인합니다. 충돌이 드물고 사용자가 다시 시도할 수 있을 때 맞습니다. 비관적 잠금은 읽을 때 행을 잠가 다른 쪽을 기다리게 합니다. 같은 행에 자주 몰리고 실패를 다시 하는 비용이 클 때 씁니다. 조건이 간단하면 `UPDATE ... where 상태 = ...`의 바뀐 행 수로 정하는 방법도 있습니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 확인하는 때의 차이, 고르는 기준(충돌의 빈도, 재시도 비용) |
> | 한 걸음 더 | 조건부 갱신을 세 번째 선택으로 말해요 |
> | 틀린 답 | "낙관적 잠금은 DB의 잠금을 전혀 쓰지 않습니다"<br>`UPDATE`할 때는 DB가 행을 잠가요. 읽을 때 잠그지 않을 뿐이에요 |

> [!question]- 꼬리 질문: 낙관적 잠금이 실패하면 어떻게 처리하나요? 같은 트랜잭션에서 다시 하면 안 되나요?
> 안 돼요. 그 트랜잭션은 롤백되고 객체는 옛 값이에요. 새 트랜잭션에서 처음부터 다시 읽고 판단하고, 횟수를 정해 둬요.

> [!question]- 꼬리 질문: 수정 화면을 오래 열어 둔 사용자의 덮어쓰기는 `@Version`만으로 막히나요?
> 그것만으로는 안 막혀요. 저장할 때 다시 읽으면 버전도 최신이 돼요. 화면이 처음 받은 버전을 함께 보내게 해서 비교해야 해요.

배운 곳 [[#^jpa-26|26장]]

#### 27. 벌크 연산을 쓸 때 주의할 점은 무엇인가요? ^iv-27

> [!success]- 30초 답과 채점 기준
> 벌크 연산은 영속성 컨텍스트를 거치지 않고 DB만 바꿉니다. 그래서 이미 읽어 둔 객체는 옛 값을 들고 있습니다. 실행하기 전에 밀린 변경을 flush하고, 끝난 뒤에는 clear해서 다시 읽습니다. 버전 증가, 수정 시각, 콜백, 연쇄 삭제도 일어나지 않으므로 필요한 것은 문장에 직접 적습니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 컨텍스트를 거치지 않는다는 점, 앞의 flush와 뒤의 clear |
> | 한 걸음 더 | 버전을 함께 올려야 다른 트랜잭션의 덮어쓰기를 막는다고 말해요 |
> | 틀린 답 | "실행하면 관리 중인 객체에도 반영됩니다"<br>DB만 바뀌고 객체는 그대로예요 |

> [!question]- 꼬리 질문: `clearAutomatically`만 켜면 어떤 문제가 생길 수 있나요?
> 아직 내보내지 않은 변경이 함께 지워질 수 있어요. `flushAutomatically`도 켜거나 직접 `flush`를 불러요.

> [!question]- 꼬리 질문: `deleteAll()`과 `deleteAllInBatch()`는 무엇이 다른가요?
> `deleteAll()`은 읽어 와서 한 건씩 지우고 콜백과 전파가 동작해요. `deleteAllInBatch()`는 `DELETE` 한 번이라 빠르지만 전파가 없어서, 자식이 있으면 외래키 위반이 날 수 있어요.

배운 곳 [[#^jpa-27|27장]]

### 8부. 운영 가능한 코드로 다듬기

#### 28. JPA로 10만 건을 저장해야 한다면 어떻게 하시겠어요? ^iv-28

> [!success]- 30초 답과 채점 기준
> 먼저 정말 엔티티가 필요한지 묻습니다. 규칙이 없으면 JDBC 배치가 낫습니다. 엔티티로 한다면 `batch_size`를 정하고 드라이버의 묶음 옵션을 켭니다. 일정한 수마다 `flush`와 `clear`를 불러 메모리를 비웁니다. 트랜잭션은 다시 시작할 수 있는 크기로 나누고, 진행 위치를 자료와 같은 트랜잭션에 적습니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | `flush`와 `clear`의 반복, 트랜잭션 나누기, 다시 시작할 위치 |
> | 한 걸음 더 | `IDENTITY`면 묶이지 않는다고 말해요 |
> | 틀린 답 | "`batch_size`만 크게 하면 됩니다"<br>메모리와 복구는 그대로이고, 드라이버 옵션이 없으면 네트워크 왕복도 안 줄 수 있어요 |

> [!question]- 꼬리 질문: 배치 크기, `clear` 주기, 트랜잭션 크기는 각각 무엇을 정하나요?
> 배치 크기는 한 번에 보낼 문장의 수, `clear` 주기는 메모리에 둘 엔티티의 수, 트랜잭션 크기는 실패할 때 되돌릴 양이에요.

> [!question]- 꼬리 질문: `saveAll`을 쓰면 SQL이 한 번 나가나요?
> 아니에요. 한 건씩 `save`를 부르는 반복이에요. 트랜잭션이 하나로 묶일 뿐이고, 몇 번에 보낼지는 배치 설정이 정해요.

배운 곳 [[#^jpa-28|28장]]

#### 29. OSIV가 무엇이고, 켜는 것과 끄는 것 중 무엇을 고르시겠어요? ^iv-29

> [!success]- 30초 답과 채점 기준
> OSIV는 영속성 컨텍스트를 응답이 끝날 때까지 열어 두는 설정입니다. 컨트롤러에서도 지연 로딩이 되지만, 한 번 빌린 DB 연결을 응답을 다 쓸 때까지 쥘 수 있고 서비스 밖에서 SQL이 나갑니다. 저는 끄고, 서비스의 트랜잭션 안에서 응답용 DTO를 만듭니다. Spring Boot의 기본값은 켜짐이라 직접 꺼야 합니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 컨텍스트가 열려 있는 범위, 연결을 오래 쥐는 비용, 끌 때의 대안 |
> | 한 걸음 더 | 트래픽이 적은 관리자 화면에서는 켠 채로 둘 수 있다고 조건을 달아요 |
> | 틀린 답 | "OSIV는 트랜잭션을 응답까지 늘립니다"<br>늘어나는 것은 컨텍스트예요. 쓰기 트랜잭션은 서비스에서 끝나요 |

> [!question]- 꼬리 질문: 엔티티를 그대로 응답하면 어떤 문제가 생기나요?
> 게터가 불릴 때마다 SQL이 나가거나 예외가 나고, 양방향이면 끝없이 돌고, 숨길 값이 새어 나가요.

> [!question]- 꼬리 질문: 2차 캐시와 쿼리 캐시는 무엇이 다른가요?
> 2차 캐시는 키로 엔티티의 값을 기억하고, 쿼리 캐시는 조건마다 결과를 기억해요. JDBC로 바꾼 변경은 둘 다 모르고 낡은 값을 돌려줄 수 있어요.

배운 곳 [[#^jpa-29|29장]]

#### 30. 서비스를 멈추지 않고 필수 열을 추가해야 해요. 어떤 순서로 하시겠어요? ^iv-30

> [!success]- 30초 답과 채점 기준
> 먼저 비어도 되는 열로 추가합니다. 그다음 있는 자료를 나눠서 채우고, 새 열을 쓰는 앱을 배포합니다. 옛 앱이 모두 내려간 뒤 빈 칸을 한 번 더 채우고, 마지막에 `NOT NULL`로 바꿉니다. 배포 중에는 옛 앱과 새 앱이 함께 돌기 때문에, 단계마다 둘 다 읽고 쓸 수 있어야 합니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 늘리기, 채우기, 조이기의 순서. 두 버전이 함께 도는 동안 |
> | 한 걸음 더 | 옛 앱이 내려간 뒤 **다시** 채우는 단계를 말해요 |
> | 틀린 답 | "기본값과 함께 `NOT NULL`로 한 번에 넣으면 됩니다"<br>상황에 따라 가능하지만, 기본값이 업무에 맞는지와 표를 잠그는 시간부터 확인해야 해요 |

> [!question]- 꼬리 질문: 이관 파일이 중간에 실패하면 MySQL과 PostgreSQL에서 무엇이 다른가요?
> PostgreSQL은 DDL도 되돌려서 처음 상태로 남아요. MySQL은 DDL마다 저절로 커밋되어 앞부분이 남아요. 그래서 파일 하나에 변경 하나만 넣어요.

> [!question]- 꼬리 질문: 논리 삭제를 쓰면 유일 제약에 어떤 문제가 생기나요?
> 지운 행도 표에 남아 있어서 같은 값을 다시 넣지 못해요. 지운 시각을 유일 제약에 넣거나 PostgreSQL의 부분 유일 인덱스를 써요. `NULL`은 서로 같다고 보지 않는 것도 확인해요.

배운 곳 [[#^jpa-30|30장]]

#### 31. 테스트에 `@Transactional`을 붙이면 어떤 점이 편하고, 무엇을 놓치나요? ^iv-31

> [!success]- 30초 답과 채점 기준
> 시험이 끝나면 되돌려서 자료를 치울 필요가 없습니다. 대신 커밋이 일어나지 않으니 커밋할 때 나는 오류와 커밋 뒤의 일을 보지 못합니다. 서비스에 트랜잭션을 빠뜨려도 시험의 트랜잭션이 대신해 주어 통과합니다. 그래서 쓰기 서비스는 트랜잭션을 열지 않은 시험에서 부르고, 끝난 뒤 새로 읽어 확인합니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 커밋이 없다는 점, 서비스의 빠진 트랜잭션을 가려 준다는 점 |
> | 한 걸음 더 | 1차 캐시 때문에 `flush` 없이도 통과할 수 있다고 말해요 |
> | 틀린 답 | "`flush`를 부르면 커밋한 것과 같습니다"<br>제약 일부는 확인되지만 확정과 서비스의 경계는 확인되지 않아요 |

> [!question]- 꼬리 질문: `flush`, `clear`, 커밋 뒤에 다시 읽기는 각각 무엇을 확인하나요?
> `flush`는 SQL과 DB 제약, `clear` 뒤의 조회는 실제로 저장된 값의 매핑, 커밋 뒤에 다시 읽기는 끝까지 남았는지를 확인해요.

> [!question]- 꼬리 질문: H2로 통과한 테스트를 어디까지 믿을 수 있나요?
> 자바 코드와 간단한 매핑까지예요. 잠금, 문자 비교, 날짜 함수, DDL은 운영과 같은 종류와 버전의 DB에서 확인해요.

배운 곳 [[#^jpa-31|31장]]

### 9부. 돌멩이 서비스 통합 실전

#### 32. 대여와 결제를 조인해서 매출을 구했더니 금액이 부풀었어요. 왜 그렇고 어떻게 고치나요? ^iv-32

> [!success]- 30초 답과 채점 기준
> 대여 하나에 결제가 여러 건이면 조인한 뒤 대여의 요금이 결제 수만큼 되풀이됩니다. 그것을 더해서 금액이 커진 것입니다. 결제를 대여 키로 먼저 묶어 한 줄로 만든 다음 조인하면 행이 늘지 않습니다. 지역까지 포함한 전체 키로 묶고 조인합니다. 고친 뒤에는 다른 방법으로 구한 답과 대여소마다 비교합니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 행이 늘어나는 이유, 먼저 묶고 조인하기, 전체 키 |
> | 한 걸음 더 | 0건인 대여소와 실패한 결제를 반례로 말해요 |
> | 틀린 답 | "`distinct`를 붙이면 됩니다"<br>금액이 우연히 같은 서로 다른 대여까지 하나로 합쳐져요 |

> [!question]- 꼬리 질문: `sum(distinct 금액)`으로 고치면 안 되는 이유는 무엇인가요?
> 요금이 똑같이 1,000원인 대여가 둘이면 1,000원만 남아요. 중복은 금액이 아니라 대여의 키로 가려야 해요.

> [!question]- 꼬리 질문: 통계를 여러 번 나눠 조회할 때 격리 수준을 왜 생각해야 하나요?
> 조회 사이에 결제가 들어오면 청구액과 수납액이 서로 다른 순간의 값이 돼요. 한 문장으로 묻거나, 한 시점을 보는 격리 수준에서 읽어요.

배운 곳 [[#^jpa-32|32장]]

#### 33. 조회 API를 개선했다고 했는데, 무엇을 어떻게 재고 어떻게 믿었나요? ^iv-33

> [!success]- 30초 답과 채점 기준
> 고치기 전과 뒤의 결과가 같은지부터 확인했습니다. 키, 순서, 값, 빈 페이지까지 따로 구한 정답과 비교했습니다. 그다음 자료의 건수와 분포를 고정하고, 준비 실행을 버린 뒤 여러 번 재서 중앙값과 느린 쪽 값을 함께 봤습니다. 시간만 보지 않고 쿼리 수와 읽은 행도 기록해, 왜 빨라졌는지 설명할 수 있게 했습니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 결과가 같다는 확인이 먼저, 자료와 조건의 고정, 읽은 행 |
> | 한 걸음 더 | 내 컴퓨터에서 잰 값의 한계를 말해요 |
> | 틀린 답 | "평균이 200ms에서 20ms가 됐습니다"<br>결과가 같은지, 자료가 몇 건인지, 느린 요청은 어떤지 알 수 없어요 |

> [!question]- 꼬리 질문: 인덱스와 조회 방법 가운데 무엇이 효과였는지 어떻게 나눴나요?
> 하나씩만 바꿨어요. 조회 방법을 고정하고 인덱스만 바꿔 재고, 인덱스를 고정하고 조회 방법만 바꿔 쟀어요.

> [!question]- 꼬리 질문: 뒤쪽 페이지에서 offset이 느린 이유와 이어 읽기의 단점은 무엇인가요?
> offset은 버릴 행도 모두 세어요. 이어 읽기는 정렬이 고정되고, 7쪽처럼 바로 뛰어갈 수 없고, 정렬 값이 바뀌는 자료에서는 겹치거나 빠질 수 있어요.

배운 곳 [[#^jpa-33|33장]]

#### 34. 사용자가 결제 버튼을 두 번 눌렀어요. 한 번만 처리되게 하려면 어떻게 하나요? ^iv-34

> [!success]- 30초 답과 채점 기준
> 화면이 버튼을 누를 때 키를 하나 만들고, 다시 보낼 때도 같은 키를 씁니다. 서버는 승인 기록에 키를 함께 저장하고 유일 제약을 겁니다. 같은 키가 이미 있으면 새로 처리하지 않고 처음의 결과를 돌려줍니다. 자전거 상태를 바꾸는 것과 승인 기록은 한 트랜잭션에 넣어, 하나만 남는 일이 없게 합니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 같은 요청을 알아보는 키, DB의 유일 제약, 처음 결과를 돌려주기 |
> | 한 걸음 더 | 같은 키에 다른 내용이 오면 거절한다고 말해요 |
> | 틀린 답 | "버튼을 비활성화하면 됩니다"<br>응답이 사라진 재전송과 앱을 다시 켠 경우를 막지 못해요 |

> [!question]- 꼬리 질문: 유일 제약이 있는데도 왜 새 트랜잭션에서 다시 조회해야 하나요?
> 제약을 어긴 순간 그 트랜잭션과 컨텍스트는 더 쓸 수 없어요. 롤백한 다음 새 트랜잭션에서 읽어야 상대가 커밋한 승인을 볼 수 있어요.

> [!question]- 꼬리 질문: 커밋 전에 실패한 것과 커밋한 뒤 응답을 잃은 것을 어떻게 나눠 시험하나요?
> 하나는 커밋 직전에 예외를 던져 아무것도 남지 않는지, 하나는 커밋한 뒤 응답만 버려 승인이 남는지 봐요. 둘 다 같은 키로 다시 보내고 자전거와 승인 수를 확인해요.

배운 곳 [[#^jpa-34|34장]]

#### 35. 프로젝트에서 JPA를 어디까지 쓰고, 어디서 SQL을 직접 썼나요? 기준은 무엇이었나요? ^iv-35

> [!success]- 30초 답과 채점 기준
> 규칙이 있는 한 건을 바꿀 때는 엔티티를 썼습니다. 상태를 검사하는 메서드와 버전 확인이 필요하기 때문입니다. 목록은 DTO로 바로 조회했고, 매출 통계는 먼저 묶고 조인하는 SQL로 썼습니다. 수십만 건을 옮기는 일은 JDBC와 SQL로 했습니다. 기준은 자바의 규칙을 거쳐야 하는지와 손대는 행이 몇 개인지입니다.
>
> | 채점 | 기준 |
> |---|---|
> | 꼭 나와야 할 것 | 일마다 도구를 고른다는 점, 규칙과 행의 수라는 기준 |
> | 한 걸음 더 | 섞어 쓸 때의 경계(flush와 clear)를 말해요 |
> | 틀린 답 | "성능 때문에 전부 SQL로 바꿨습니다"<br>규칙이 있는 변경까지 옮기면 검사와 버전 확인을 직접 다시 만들어야 해요 |

> [!question]- 꼬리 질문: JPA와 JDBC를 한 트랜잭션에서 섞을 때 무엇을 조심해야 하나요?
> 서로의 변경을 몰라요. SQL로 읽기 전에 `flush`, SQL로 바꾼 뒤에 `clear`를 불러요. 같은 데이터소스와 트랜잭션을 쓰는지도 확인해요.

> [!question]- 꼬리 질문: 수십만 건을 옮기는 작업을 엔티티로 하면 무엇이 문제이고, 그래도 엔티티를 쓴다면 언제인가요?
> 메모리와 왕복이 늘고 시간이 길어져요. 그래도 행마다 자바의 복잡한 규칙이나 콜백을 꼭 거쳐야 한다면, 나눠서 `flush`하고 `clear`하며 엔티티로 해요.

배운 곳 [[#^jpa-35|35장]]

---

## JPA 용어 사전 ^top-15



> [!abstract] 쉬운 뜻과 배운 곳을 한 줄에 놓았어요
> 처음 보는 낱말은 여기서 뜻만 잡고 넘어가세요. 정확한 조건은 연결된 장에 있어요. 비슷해서 헷갈리는 말은 [[#^terms-pairs|헷갈리는 짝]]에 모았어요.

### 원리마다 먼저 볼 장 ^terms-principles

| 원리 | 한 줄로 | 먼저 볼 장 |
|---|---|---|
| 저장의 증거 | 객체의 값, 나간 SQL, 커밋된 행은 서로 달라요 | [[#^jpa-00\|00장]], [[#^jpa-03\|03장]] |
| 같은 행이면 같은 객체 | 컨텍스트 하나 안에서만 그래요 | [[#^jpa-04\|04장]] |
| 변경 감지 | 처음 값과 비교해 달라진 것을 보내요 | [[#^jpa-06\|06장]] |
| 외래키는 한 곳에서만 써요 | 주인이 아닌 쪽을 바꾸면 저장되지 않아요 | [[#^jpa-12\|12장]], [[#^jpa-13\|13장]] |
| 필요할 때 읽기 | 편하지만 쿼리의 수를 숨겨요 | [[#^jpa-20\|20장]], [[#^jpa-21\|21장]] |
| 순서가 하나인 페이지 | 겹치지도 빠지지도 않게 나눠요 | [[#^jpa-23\|23장]] |
| 프록시를 지나야 트랜잭션 | 같은 클래스 안의 호출은 지나지 않아요 | [[#^jpa-24\|24장]] |
| 막는 것은 DB | 버전, 조건, 잠금, 유일 제약 | [[#^jpa-26\|26장]], [[#^jpa-34\|34장]] |
| 일마다 도구 고르기 | 규칙의 유무와 행의 수로 정해요 | [[#^jpa-35\|35장]] |

### 헷갈리는 짝 ^terms-pairs

| 짝 | 다른 점 | 배운 곳 |
|---|---|---|
| flush와 커밋 | flush는 **보내기**, 커밋은 **확정**이에요. flush한 뒤에도 되돌릴 수 있어요 | [[#^jpa-06\|06장]] |
| `persist`와 `merge` | `persist`는 넘긴 객체를 관리하고, `merge`는 복사본을 돌려줘요 | [[#^jpa-05\|05장]] |
| `find`와 `getReference` | `find`는 바로 읽고, `getReference`는 프록시만 줘요 | [[#^jpa-04\|04장]] |
| `detach`와 `remove` | `detach`는 관리만 그만두고, `remove`는 행을 지워요 | [[#^jpa-07\|07장]] |
| 1차 캐시와 2차 캐시 | 1차는 트랜잭션 하나, 2차는 애플리케이션 전체가 나눠 써요 | [[#^jpa-04\|04장]], [[#^jpa-29\|29장]] |
| 2차 캐시와 쿼리 캐시 | 키로 엔티티를 기억하나, 조건으로 결과를 기억하나의 차이예요 | [[#^jpa-29\|29장]] |
| 동일성과 동등성 | `==`는 같은 객체인지, `equals`는 같은 값으로 볼지예요 | [[#^jpa-04\|04장]], [[#^jpa-10\|10장]] |
| 엔티티와 DTO | 엔티티는 관리되고 규칙이 있어요. DTO는 값만 날라요 | [[#^jpa-18\|18장]] |
| `cascade`와 `orphanRemoval` | 부모에게 한 작업을 따라 하나, 부모와 헤어지면 지우나의 차이예요 | [[#^jpa-14\|14장]] |
| `cascade`와 `ON DELETE CASCADE` | `cascade`는 JPA가 객체로, `ON DELETE CASCADE`는 DB가 행으로 해요 | [[#^jpa-14\|14장]] |
| fetch join과 그냥 join | fetch join은 연관까지 채워 주고, 그냥 join은 거르는 데만 써요 | [[#^jpa-22\|22장]] |
| `Page`와 `Slice` | `Page`는 전체 개수를 더 세고, `Slice`는 다음이 있는지만 알아요 | [[#^jpa-23\|23장]] |
| 낙관적 잠금과 비관적 잠금 | 저장할 때 확인하나, 읽을 때부터 막나의 차이예요 | [[#^jpa-26\|26장]] |
| 잠금과 멱등 | 잠금은 **다른 사람과의** 경쟁, 멱등은 **같은 요청의** 반복을 다뤄요 | [[#^jpa-34\|34장]] |
| `@Column(nullable = false)`와 `NOT NULL` | `@Column`은 매핑 정보, `NOT NULL`은 DB가 지키는 제약이에요 | [[#^jpa-08\|08장]] |
| `Instant`와 `LocalDateTime` | `Instant`는 세계에서 한 순간, `LocalDateTime`은 시간대가 없는 시계의 글자예요 | [[#^jpa-11\|11장]] |

### 상태와 저장 ^terms-state

| 용어 | 쉬운 뜻 | 배운 곳 |
|---|---|---|
| 엔티티(entity) | 표의 한 행과 이어지고, 키로 구분하는 객체 | [[#^jpa-08\|08장]] |
| 영속성 컨텍스트(persistence context) | 지금 관리하는 엔티티를 키마다 하나씩 모아 둔 곳 | [[#^jpa-04\|04장]] |
| `EntityManager` | 영속성 컨텍스트에 일을 시키는 창구. Hibernate에서는 `Session` | [[#^jpa-02\|02장]] |
| 1차 캐시(first-level cache) | 영속성 컨텍스트가 기억하는 엔티티를 캐시의 눈으로 부른 말 | [[#^jpa-04\|04장]] |
| 비영속(transient) | 아직 아무도 관리하지 않는 새 객체 | [[#^jpa-04\|04장]] |
| 관리 상태(managed) | 변경을 지켜보고 있는 상태. 영속 상태라고도 해요 | [[#^jpa-04\|04장]] |
| 준영속(detached) | 관리하다가 떨어져 나온 상태. 바꿔도 저장되지 않아요 | [[#^jpa-07\|07장]] |
| 삭제 상태(removed) | 지우기로 표시한 상태. flush 때 `DELETE`가 나가요 | [[#^jpa-07\|07장]] |
| 변경 감지(dirty checking) | flush할 때 처음 값과 지금 값을 비교하는 일 | [[#^jpa-06\|06장]] |
| 스냅샷(snapshot) | 비교하려고 보관한 처음 값 | [[#^jpa-06\|06장]] |
| 쓰기 지연(write-behind) | 변경을 모아 두었다가 flush 때 보내는 일 | [[#^jpa-06\|06장]] |
| flush | 밀린 변경을 SQL로 보내는 일 | [[#^jpa-06\|06장]] |
| 커밋(commit) | 트랜잭션의 변경을 확정하는 일 | [[#^jpa-00\|00장]] |
| 롤백(rollback) | 트랜잭션의 변경을 모두 취소하는 일. 자바 객체는 되돌리지 않아요 | [[#^jpa-00\|00장]], [[#^jpa-07\|07장]] |

### 매핑과 키 ^terms-mapping

| 용어 | 쉬운 뜻 | 배운 곳 |
|---|---|---|
| 매핑(mapping) | 클래스와 표, 필드와 열을 이어 주는 설명 | [[#^jpa-08\|08장]] |
| 식별자(identifier) | 엔티티를 구분하는 값. 표의 기본키 | [[#^jpa-09\|09장]] |
| 복합키(composite key) | 열 둘 이상이 함께 기본키가 되는 것 | [[#^jpa-10\|10장]] |
| `IDENTITY` | 행을 넣을 때 DB가 번호를 정하는 방법 | [[#^jpa-09\|09장]] |
| 시퀀스(sequence) | 번호만 따로 나눠 주는 DB의 도구. MySQL에는 없어요 | [[#^jpa-09\|09장]] |
| `allocationSize` | 시퀀스에 한 번 물어 쓸 수 있는 번호의 수 | [[#^jpa-09\|09장]] |
| 값 타입(value type), `@Embeddable` | 스스로의 키가 없고 엔티티에 딸린 값 묶음 | [[#^jpa-11\|11장]] |
| 변환기(`AttributeConverter`) | 자바의 값과 열의 값을 서로 바꾸는 코드 | [[#^jpa-11\|11장]] |
| 스키마 검증(`ddl-auto: validate`) | 시작할 때 표와 매핑이 맞는지 보는 검사. 전부 잡지는 못해요 | [[#^jpa-08\|08장]], [[#^jpa-30\|30장]] |

### 관계 ^terms-relation

| 용어 | 쉬운 뜻 | 배운 곳 |
|---|---|---|
| 연관관계의 주인(owning side) | 외래키를 쓰는 필드 | [[#^jpa-12\|12장]] |
| `mappedBy` | "외래키는 저쪽 필드가 써요"라는 표시 | [[#^jpa-12\|12장]] |
| 편의 메서드 | 양쪽 필드를 함께 맞추는 우리 메서드 | [[#^jpa-12\|12장]] |
| 영속성 전이(cascade) | 부모에게 한 작업을 자식에게도 하는 것 | [[#^jpa-14\|14장]] |
| 고아 객체 제거(orphanRemoval) | 부모의 목록에서 빠진 자식을 지우는 것 | [[#^jpa-14\|14장]] |
| 연결 엔티티 | 다대다를 푸는 가운데 엔티티. 연결의 속성을 담아요 | [[#^jpa-15\|15장]] |
| 상속 매핑 | 부모와 자식 클래스를 표로 옮기는 세 가지 방법 | [[#^jpa-15\|15장]] |
| `@MapsId` | 연관의 키를 내 기본키의 일부로 쓰는 표시 | [[#^jpa-13\|13장]] |

### 조회 ^terms-query

| 용어 | 쉬운 뜻 | 배운 곳 |
|---|---|---|
| JPQL | 표 대신 엔티티에 묻는 조회 언어 | [[#^jpa-16\|16장]] |
| HQL | JPQL에 Hibernate의 기능을 더한 것 | [[#^jpa-16\|16장]] |
| 네이티브 SQL | DB에 그대로 보내는 SQL | [[#^jpa-17\|17장]] |
| 파생 쿼리(derived query) | 메서드 이름에서 만든 조회 | [[#^jpa-17\|17장]] |
| 프로젝션(projection) | 엔티티 대신 필요한 값만 고르는 것 | [[#^jpa-18\|18장]] |
| DTO(Data Transfer Object) | 값을 나르기만 하는 객체 | [[#^jpa-18\|18장]] |
| Criteria | 문자열 대신 코드로 조회를 만드는 표준 방법 | [[#^jpa-19\|19장]] |
| Specification | 조건 하나를 조각으로 만들어 잇는 Spring Data의 도구 | [[#^jpa-19\|19장]] |
| Q 타입(Q-type) | Querydsl이 엔티티를 보고 만든 클래스 | [[#^jpa-19\|19장]] |
| 암묵적 조인(implicit join) | 점으로 연관을 건너갈 때 저절로 생기는 안쪽 조인 | [[#^jpa-16\|16장]] |

### 로딩과 페이지 ^terms-loading

| 용어 | 쉬운 뜻 | 배운 곳 |
|---|---|---|
| 지연 로딩(lazy loading) | 쓸 때까지 읽기를 미루는 것 | [[#^jpa-20\|20장]] |
| 즉시 로딩(eager loading) | 함께 읽어 두기로 약속한 것. 조인으로 읽는다는 뜻은 아니에요 | [[#^jpa-20\|20장]] |
| 프록시(proxy) | 진짜 대신 서 있는 객체. 로딩과 트랜잭션에서 하는 일이 달라요 | [[#^jpa-20\|20장]], [[#^jpa-24\|24장]] |
| 초기화(initialize) | 비어 있던 프록시나 컬렉션을 DB에서 채우는 일 | [[#^jpa-20\|20장]] |
| N+1 | 목록을 읽은 뒤 연관 때문에 조회가 N번 더 나가는 것 | [[#^jpa-21\|21장]] |
| fetch join | 연관까지 한 번에 읽어 채우는 조인 | [[#^jpa-22\|22장]] |
| EntityGraph | 함께 읽을 것을 쿼리 밖에서 적는 방법 | [[#^jpa-22\|22장]] |
| 배치 로딩(batch fetching) | 여러 대상의 연관을 한 번에 묶어 읽는 것 | [[#^jpa-22\|22장]] |
| 곱집합(cartesian product) | 두 목록을 함께 조인해 모든 짝이 생기는 것 | [[#^jpa-22\|22장]] |
| 가방(bag) | 순서 열이 없는 `List` 매핑을 Hibernate가 부르는 말 | [[#^jpa-22\|22장]] |
| offset 페이지 | 앞의 N개를 건너뛰고 읽는 방법 | [[#^jpa-23\|23장]] |
| 커서, 이어 읽기(keyset) | 마지막으로 본 값 다음부터 읽는 방법 | [[#^jpa-23\|23장]] |

### 트랜잭션과 동시성 ^terms-tx

| 용어 | 쉬운 뜻 | 배운 곳 |
|---|---|---|
| 트랜잭션(transaction) | 함께 성공하거나 함께 취소되는 묶음 | [[#^jpa-00\|00장]], [[#^jpa-24\|24장]] |
| 자기 호출(self-invocation) | 같은 객체의 메서드를 불러 프록시를 지나지 않는 것 | [[#^jpa-24\|24장]] |
| 전파(propagation) | 이미 열린 트랜잭션이 있을 때 어떻게 할지 | [[#^jpa-25\|25장]] |
| 저장점(savepoint) | 트랜잭션 안에서 되돌아올 중간 지점 | [[#^jpa-25\|25장]] |
| 격리 수준(isolation level) | 다른 트랜잭션의 변경이 어디까지 보이는지 | [[#^jpa-25\|25장]], [[#^jpa-26\|26장]] |
| 사라진 갱신(lost update) | 앞사람의 수정이 오류 없이 덮이는 것 | [[#^jpa-26\|26장]] |
| 버전(`@Version`) | 읽은 뒤에 바뀌었는지 알아내는 숫자 | [[#^jpa-26\|26장]] |
| 교착(deadlock) | 서로가 쥔 잠금을 서로 기다리는 것 | [[#^jpa-26\|26장]] |
| 조건부 `UPDATE`(조건부 갱신) | `where`에 상태를 넣고 바뀐 행의 수를 보는 `UPDATE` | [[#^jpa-26\|26장]] |
| 멱등 키(idempotency key) | 같은 요청임을 알아보려고 붙이는 표 | [[#^jpa-34\|34장]] |
| 재전송 | 응답을 못 받아 같은 요청을 다시 보내는 것 | [[#^jpa-34\|34장]] |
| 아웃박스(outbox) | 보낼 일을 같은 트랜잭션에 적어 두고 나중에 보내는 방법 | [[#^jpa-25\|25장]] |

### 운영과 시험 ^terms-ops

| 용어 | 쉬운 뜻 | 배운 곳 |
|---|---|---|
| 벌크(bulk) 연산 | 문장 하나로 여러 행을 바꾸는 것. 컨텍스트를 거치지 않아요 | [[#^jpa-27\|27장]] |
| JDBC 배치 | SQL 여러 개를 묶어 보내는 것 | [[#^jpa-28\|28장]] |
| 커넥션 풀(connection pool) | DB 연결을 미리 만들어 빌려주는 곳 | [[#^jpa-02\|02장]], [[#^jpa-25\|25장]] |
| OSIV(Open Session In View) | 컨텍스트를 응답이 끝날 때까지 열어 두는 설정 | [[#^jpa-29\|29장]] |
| 2차 캐시(second-level cache) | 여러 트랜잭션이 나눠 쓰는 엔티티 값의 캐시 | [[#^jpa-29\|29장]] |
| 스키마 이관(migration) | 표를 바꾸는 SQL을 차례와 기록이 남게 실행하는 일 | [[#^jpa-30\|30장]] |
| 감사 콜백(auditing) | 만든 때와 고친 때를 저장 직전에 채우는 것 | [[#^jpa-30\|30장]] |
| 논리 삭제(soft delete) | 행을 지우지 않고 지웠다고 표시하는 것 | [[#^jpa-30\|30장]] |
| 바이트코드 향상(bytecode enhancement) | 빌드할 때 엔티티 클래스에 코드를 끼워 넣는 것 | [[#^jpa-06\|06장]], [[#^jpa-20\|20장]] |
| Testcontainers | 시험할 때 진짜 DB를 컨테이너로 띄우는 도구 | [[#^jpa-31\|31장]] |
| 실행 계획(execution plan) | DB가 그 SQL을 어떻게 읽을지 적은 것 | [[#^jpa-33\|33장]] |
| p95 | 100번 가운데 95번이 이 시간 안에 끝났다는 값 | [[#^jpa-33\|33장]] |

---

## JPA 참고자료와 검증 기록 ^top-16



> [!abstract] 이 책의 말을 어디까지 믿어도 되는지 적었어요
> 직접 돌려 본 것, 문서로 확인한 것, 확인하지 못한 것을 나눴어요. 버전이 바뀌면 여기부터 다시 확인하세요.

### 책에서 쓰는 네 가지 표시 ^ver-marks

| 표시 | 뜻 | 책에서 보이는 모습 |
|---|---|---|
| 직접 실행 | 실습의 테스트가 실제 DB에서 남긴 기록 | `실행 기록 원본` 상자, 결과 코드 블록 |
| 문서 확인 | 공식 문서나 배포된 소스에서 읽은 약속 | 장 끝의 출처, "문서에 따르면" |
| 예상 | 아직 돌리지 않은 생각 | "예상"이라고 적은 줄 |
| 미확인 | 재거나 돌리지 못한 것 | 아래의 [[#^ver-limits\|남은 한계]] |

본문의 코드와 결과는 사람이 옮겨 적지 않았어요. 도구가 실제 소스와 기록 파일에서 채워요.

### 실행한 환경 ^ver-env

| 항목 | 값 |
|---|---|
| 날짜 | 2026-12-23 ~ 24 (한국 시각) |
| 컴퓨터 | 리눅스 클라우드 컨테이너, CPU 4개, 메모리 15GB |
| 자바 | 21.0.13.1, 테스트의 힙은 최대 1,024MB |
| MySQL | 8.4.13, 공식 이미지 `mysql:8.4` |
| PostgreSQL | 17.12, 공식 이미지 `postgres:17` |
| 시간대 | DB와 세션은 UTC, 테스트의 JVM은 `Asia/Seoul` |
| 스키마와 자료 | 집필 지시서가 정한 표와 시드. 모두 지어낸 자료예요 |

라이브러리 버전은 [[#^road-versions|로드맵의 버전 표]]에 있어요.

### 빌드와 시험 결과 ^ver-runs

빌드 결과와 기록을 모두 뺀 **새 폴더에 복사한 다음**, 안내서에 적은 `./gradlew test --continue`로 일회용 DB(Testcontainers)를 띄워 돌렸어요. PostgreSQL은 끝에 `-Pdb=postgres`를 붙였어요.

| 모듈 | MySQL 8.4 | PostgreSQL 17 |
|---|---|---|
| `core` | 183개 통과 | 183개 통과 |
| `variants` | 86개 통과, 2개 건너뜀 | 88개 통과 |
| `enhanced` | 3개 통과 | 3개 통과 |
| `querydsl` | 1개 통과 | 1개 통과 |
| `kotlin` | 3개 통과 | 3개 통과 |
| `kotlin-plain` | 1개 통과 | 1개 통과 |
| `measure` | 14개 통과 | 14개 통과 |
| 합계 | **291개 통과**, 2개 건너뜀, 실패 0개 | **293개 통과**, 0개 건너뜀, 실패 0개 |

- 건너뛴 시험은 한쪽 DB에만 있는 기능을 다뤄요. 시퀀스는 PostgreSQL에서만 돌아요.
- 책이 읽는 기록 파일은 MySQL 304개, PostgreSQL 307개예요.
- 시간을 잰 기록은 두 DB를 **하나씩 따로** 돌려서 얻었어요. 위의 전체 시험은 통과하는지만 봤고, 책의 숫자를 바꾸지 않았어요.

| 따로 확인한 것 | 결과 |
|---|---|
| 새 폴더에서 나온 기록을 책의 기록과 비교 | MySQL은 304개 가운데 285개, PostgreSQL은 307개 가운데 288개가 글자까지 같았어요. 나머지는 시간과 메모리, DB가 어림한 줄 수와 고른 실행 계획, 무작위 번호, 동시에 보낸 두 요청 가운데 이긴 쪽처럼 돌릴 때마다 달라지는 값만 달랐어요 |
| 라이브러리를 하나도 받지 않은 상태에서 안내서의 첫 실행 명령 | 내려받기까지 1분 19초 만에 통과했어요. DB 이미지는 미리 받아 두었고, 라이브러리는 Maven Central의 공식 미러에서 받았어요 |
| `java JoinCheck.java` | 지시서의 정답과 같은 줄이 나왔어요. 엔티티나 저장소의 확인은 아니에요 |
| `docker compose up -d` 다음 `./gradlew :core:bootRun` | 안내서의 명령을 그대로 따라 했어요. 앱이 켜지면서 표를 만들었고, 대여 조회는 `R05`, `R06`, `R04`를 돌려줬어요. 같은 키로 두 번 승인하면 같은 승인 번호가, 다른 키로 승인하면 409가 돌아왔어요 |
| 매출 통계 2,500원 | 손으로 구한 정답, SQL 하나, DTO 조회 셋이 줄과 칸마다 같았어요 |
| 자전거 승인 T1~T7 | 버전 검사, 조건부 갱신, 먼저 잠그기 세 구현이 두 DB에서 모두 통과했어요 |
| 두 쪽으로 나눈 대여 네 건 | `R05, R04`와 `R03, R02`. 겹치거나 빠진 것이 없었어요 |

### 예상을 실제와 맞춰 본 것 ^ver-surprises

| 예상하거나 문서에서 읽은 것 | 실제로 본 것 | 장 |
|---|---|---|
| Spring Boot 4.1 안내서의 기본 이름 규칙은 `CamelCaseToUnderscoresNamingStrategy` | 4.1.3의 소스는 `PhysicalNamingStrategySnakeCaseImpl`을 써요. 바뀌는 이름은 같았어요 | [[#^jpa-30\|30장]] |
| fetch join과 페이지를 함께 쓰면 메모리에서 잘라요 | 7.4는 대여의 열로 정렬하면 DB에서 먼저 나눴어요. 키의 일부로 정렬하면 메모리에서 잘랐어요 | [[#^jpa-23\|23장]] |
| 잠금 대기 1초를 힌트로 주면 1초 뒤 포기해요 | PostgreSQL만 그랬어요. MySQL은 연결에 정한 10초를 기다렸어요 | [[#^jpa-26\|26장]] |
| `REPEATABLE READ`면 겹친 수정을 막아요 | PostgreSQL은 거절하고 MySQL은 덮어썼어요 | [[#^jpa-26\|26장]] |
| 외래키를 만들면 인덱스도 생겨요 | MySQL만 그래요. PostgreSQL은 결제를 찾을 때 표를 처음부터 읽었어요 | [[#^jpa-33\|33장]] |
| `batch_size`만 정하면 묶여서 빨라요 | 드라이버의 묶음 옵션이 없으면 거의 빨라지지 않았어요 | [[#^jpa-28\|28장]] |
| 쿼리 수가 1·3·5·7번일 거예요 | 가설과 같았어요. 배치, 캐시, 조인을 켜면 달라지는 것도 따로 봤어요 | [[#^jpa-21\|21장]], [[#^jpa-22\|22장]] |
| 이어 읽기 도구를 검색 조건과 함께 쓸 수 있어요 | 복합키를 쓰는 이 엔티티에서는 `ClassCastException`이 났어요. 조건을 직접 썼어요 | [[#^jpa-23\|23장]] |

### 남은 한계 ^ver-limits

| 확인하지 못한 것 | 까닭 | 확인하는 방법 |
|---|---|---|
| `gradlew.bat` | Windows가 없었어요 | Windows에서 `gradlew.bat :core:test --tests "*Ch00*"` |
| macOS에서의 실행 | 리눅스에서만 돌렸어요 | 안내서의 첫 실행 명령 |
| 여러 사람이 동시에 조회할 때의 속도 | 요청 하나씩만 쟀어요 | [[#^jpa-33\|33장]]의 측정 코드에 스레드를 늘려요 |
| 네트워크를 건너는 DB | 앱과 DB가 같은 컴퓨터에 있었어요. 쿼리가 많은 방법이 실제보다 빨라 보여요 | 다른 컴퓨터의 DB로 같은 측정을 해요 |
| 수백만 행의 표 바꾸기, 표의 잠금 시간 | 큰 표를 만들지 않았어요 | 운영과 비슷한 크기의 사본에서 재요 |
| UUID의 순서에 따른 속도 | 재지 않았어요 | [[#^jpa-09\|09장]]의 엔티티 둘로 10만 건씩 넣어 봐요 |
| "처리 중" 상태가 있는 승인 | 설계만 적었어요 | [[#^jpa-34\|34장]]의 표를 이관 파일로 만들고 시험을 더해요 |
| 연습문제 01 | 고칠 곳을 코드에서 읽어 셌어요 | `address` 열을 실제로 더해 봐요 |
| 다른 버전의 조합 | 위의 버전만 돌렸어요 | `gradle.properties`의 버전을 바꾸고 전체 시험을 돌려요 |

속도의 숫자는 이 컴퓨터의 값이에요. **비율과 순서만 참고하고**, 결정을 내릴 때는 여러분의 자료로 다시 재세요.

### 공식 자료 ^ver-sources

장 끝의 출처를 한곳에 모았어요. 모두 142곳이고, 2026-12-23에 확인한 주소예요.

> [!note]- Jakarta Persistence 3.2 명세: 48곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | 관리 상태의 변경이 커밋할 때 반영되고, 그 밖의 시점에도 반영할 수 있다 | [3.3.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1955) | [[#^jpa-00\|00장]], [[#^jpa-06\|06장]], [[#^jpa-35\|35장]] |
> | `merge`가 상태를 관리되는 사본에 복사한다 | [3.3.7.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1983) | [[#^jpa-00\|00장]], [[#^jpa-05\|05장]] |
> | 롤백 뒤 객체의 상태는 롤백 시점 그대로 남는다 | [3.4.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2049) | [[#^jpa-00\|00장]], [[#^jpa-07\|07장]] |
> | `detach` 뒤의 변경은 반영되지 않는다. 다만 `detach` 전에 바꾼 내용은 이미 나갔을 수도 있어서, 이식성 있는 코드는 `flush`를 먼저 부른다 | [3.3.6절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#evicting-an-entity-instance-from-the-persistence-context) | [[#^jpa-00\|00장]], [[#^jpa-07\|07장]] |
> | `find`는 컨텍스트에 이미 있으면 거기서 돌려준다 | [EntityManager API 문서](https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/entitymanager) | [[#^jpa-01\|01장]], [[#^jpa-04\|04장]] |
> | 영속성 컨텍스트 안에서 기본키가 엔티티를 하나로 식별한다 | [2.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a132) | [[#^jpa-01\|01장]] |
> | 네 가지 상태와 전이 | [3.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1929) | [[#^jpa-04\|04장]] |
> | `contains`의 판정 | [3.3.8절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#managed-instances) | [[#^jpa-04\|04장]] |
> | `persist`와 `merge`의 뜻 | [3.3.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#persisting-an-entity-instance) | [[#^jpa-05\|05장]] |
> | flush 시점과 `FlushModeType`의 뜻 | [3.11.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a4374) | [[#^jpa-06\|06장]] |
> | `detach`, `refresh`, 삭제의 뜻 | [3.3.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1946) | [[#^jpa-07\|07장]], [[#^jpa-14\|14장]] |
> | `detach`, `refresh`, 삭제의 뜻 | [3.3.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#refreshing-an-entity-instance) | [[#^jpa-07\|07장]] |
> | 엔티티 클래스의 조건 | [2.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a18) | [[#^jpa-08\|08장]] |
> | Bean Validation이 걸리는 시점(저장 전, 수정 전이 기본이고 삭제 전은 아님) | [3.7.1.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2380) | [[#^jpa-08\|08장]] |
> | 접근 방식 | [2.3.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#default-access-type) | [[#^jpa-08\|08장]] |
> | 생성 전략의 종류와 뜻 | [11.1.21절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14790) | [[#^jpa-09\|09장]] |
> | 복합키 클래스의 조건과 "DB의 같다와 일치" | [2.4.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#composite-primary-keys) | [[#^jpa-10\|10장]] |
> | `public`과 `Serializable` 조건이 없어진 것, record 지원 | [부록 A.1 개정 내역](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#revision-history) | [[#^jpa-10\|10장]], [[#^jpa-16\|16장]] |
> | 변환기 | [11.1.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14398) | [[#^jpa-11\|11장]] |
> | enum의 기본값 | [11.1.18절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14719) | [[#^jpa-11\|11장]] |
> | `@EnumeratedValue` | [11.1.19절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14720) | [[#^jpa-11\|11장]] |
> | 값 타입은 공유하지 않는다 | [2.7절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a487) | [[#^jpa-11\|11장]] |
> | 주인과 반대쪽, 양쪽을 맞추는 책임 | [2.11절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a516) | [[#^jpa-12\|12장]], [[#^jpa-14\|14장]] |
> | 양방향 다대일의 기본 매핑 | [2.12.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#bidirectional-manytoone-onetomany-relationships) | [[#^jpa-12\|12장]] |
> | 파생 식별자 | [2.4.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a149) | [[#^jpa-13\|13장]] |
> | 조인 열과 읽기 전용 지정 | [11.1.26절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14922) | [[#^jpa-13\|13장]] |
> | `@MapsId` | [11.1.40절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#mapsid-annotation) | [[#^jpa-13\|13장]] |
> | 벌크 연산은 전파하지 않는다 | [4.11절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5636) | [[#^jpa-14\|14장]] |
> | 상속 전략과 지원 범위 | [2.14절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a966) | [[#^jpa-15\|15장]] |
> | `@MappedSuperclass` | [2.13.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#mapped-superclasses) | [[#^jpa-15\|15장]] |
> | 엔티티 이름과 경로 표현식 | [4.4.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a4792) | [[#^jpa-16\|16장]] |
> | 집계의 타입과 NULL | [4.9.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5538) | [[#^jpa-16\|16장]], [[#^jpa-18\|18장]] |
> | 엔티티 이름과 경로 표현식 | [4.4.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#joins) | [[#^jpa-16\|16장]] |
> | 엔티티 이름과 경로 표현식 | [4.3.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#naming) | [[#^jpa-16\|16장]] |
> | 생성자 표현식과 집계 타입 | [4.9.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5500) | [[#^jpa-18\|18장]] |
> | Criteria API와 정적 메타모델 | [6장](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a6925) | [[#^jpa-19\|19장]] |
> | `LAZY`는 힌트, `EAGER`는 요구 | [11.1.6절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14205) | [[#^jpa-20\|20장]] |
> | 준영속과 지연 로딩 | [3.3.7절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1982) | [[#^jpa-20\|20장]] |
> | 표준의 정의 | [3.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a3061) | [[#^jpa-21\|21장]], [[#^jpa-29\|29장]] |
> | fetchgraph와 loadgraph | [3.8.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2814) | [[#^jpa-22\|22장]] |
> | fetch join의 의미, 별명 금지, 참조가 자식 수만큼 온다는 설명 | [4.4.5.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a4931) | [[#^jpa-22\|22장]] |
> | 컬렉션 fetch join과 `setMaxResults`의 결과는 정해지지 않음 | [3.11.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#query-execution) | [[#^jpa-23\|23장]] |
> | 낙관적 잠금, 버전, 잠금 모드 | [3.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2052) | [[#^jpa-26\|26장]], [[#^jpa-34\|34장]] |
> | 낙관적 잠금, 버전, 잠금 모드 | [3.5.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#optimisticlockexception) | [[#^jpa-26\|26장]] |
> | 벌크는 낙관적 잠금 검사를 지나치고 영속성 컨텍스트와 맞춰지지 않음 | [4.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5587) | [[#^jpa-27\|27장]], [[#^jpa-35\|35장]] |
> | 생명주기 콜백과 하지 말아야 할 일 | [3.6절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2153) | [[#^jpa-30\|30장]] |
> | 서브쿼리를 쓸 수 있는 자리 | [4.6.12절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5196) | [[#^jpa-32\|32장]] |
> | 묶어서 더하기 | [4.8절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5410) | [[#^jpa-32\|32장]] |

> [!note]- Hibernate ORM 7.4: 38곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | Hibernate의 표준 구현 범위 | [Hibernate ORM 7.4 User Guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/) | [[#^jpa-01\|01장]] |
> | `StatementInspector`가 끼어드는 자리 | [StatementInspector API](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/resource/jdbc/spi/StatementInspector.html) | [[#^jpa-03\|03장]] |
> | Hibernate 통계가 세는 값 | [Statistics API](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/stat/Statistics.html) | [[#^jpa-03\|03장]], [[#^jpa-33\|33장]] |
> | 바이트코드 향상 | [6.2절](https://docs.hibernate.org/orm/7.4/userguide/html_single/#BytecodeEnhancement) | [[#^jpa-06\|06장]] |
> | Hibernate의 AUTO flush와 네이티브 쿼리, flush 순서 | [7.1절](https://docs.hibernate.org/orm/7.4/userguide/html_single/#flushing-auto) | [[#^jpa-06\|06장]] |
> | Hibernate의 AUTO flush와 네이티브 쿼리, flush 순서 | [7.5절](https://docs.hibernate.org/orm/7.4/userguide/html_single/#flushing-order) | [[#^jpa-06\|06장]] |
> | `hibernate.check_nullability`의 기본값 | [설정 목록](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.check_nullability) | [[#^jpa-08\|08장]] |
> | `IDENTITY`는 배치로 묶지 못한다 | [3.7.10](https://docs.hibernate.org/orm/7.4/userguide/html_single/#identifiers-generators-identity) | [[#^jpa-09\|09장]] |
> | 번호를 미리 받는 방식 | [3.7.13 Optimizers](https://docs.hibernate.org/orm/7.4/userguide/html_single/#identifiers-generators-optimizer) | [[#^jpa-09\|09장]] |
> | 엔티티의 `equals` | [3.4.7](https://docs.hibernate.org/orm/7.4/userguide/html_single/#mapping-model-pojo-equalshashcode) | [[#^jpa-10\|10장]] |
> | 시간대 설정 | [특정 시간대 사용](https://docs.hibernate.org/orm/7.4/userguide/html_single/#basic-datetime-time-zone) | [[#^jpa-11\|11장]] |
> | `Instant`를 UTC로 저장하는 기본값 | [설정 `preferred_instant_jdbc_type`](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.type.preferred_instant_jdbc_type) | [[#^jpa-11\|11장]] |
> | 단방향 일대다의 SQL | [3.8.2](https://docs.hibernate.org/orm/7.4/userguide/html_single/#associations-one-to-many-unidirectional) | [[#^jpa-12\|12장]] |
> | `@OnDelete` | [6.15.8](https://docs.hibernate.org/orm/7.4/userguide/html_single/#pc-cascade-on-delete) | [[#^jpa-14\|14장]] |
> | 연결 엔티티 | [3.8.4](https://docs.hibernate.org/orm/7.4/userguide/html_single/#associations-many-to-many-bidirectional-with-link-entity) | [[#^jpa-15\|15장]] |
> | 양방향 일대일의 지연 로딩 | [3.8.3](https://docs.hibernate.org/orm/7.4/userguide/html_single/#associations-one-to-one-bidirectional-lazy) | [[#^jpa-15\|15장]] |
> | 필드 단위 지연 로딩 | [Lazy attribute loading](https://docs.hibernate.org/orm/7.4/userguide/html_single/#BytecodeEnhancement-lazy-loading) | [[#^jpa-20\|20장]] |
> | `find`와 쿼리에서 `EAGER`가 다르게 동작하는 이유 | [Direct fetching vs. entity queries](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching-direct-vs-query) | [[#^jpa-20\|20장]] |
> | 안전하지 않은 설정 | [hibernate.enable_lazy_load_no_trans](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.enable_lazy_load_no_trans) | [[#^jpa-20\|20장]] |
> | 2차 캐시 | [Entity cache](https://docs.hibernate.org/orm/7.4/userguide/html_single/#caching-entity) | [[#^jpa-21\|21장]] |
> | 배치 로딩과 서브셀렉트 | [Batch fetching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching-batch) | [[#^jpa-21\|21장]], [[#^jpa-33\|33장]] |
> | 배치 로딩과 서브셀렉트 | [FetchMode.SUBSELECT](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching-fetchmode-subselect) | [[#^jpa-21\|21장]] |
> | 중복 제거와 `distinct`, 조건을 건 fetch join, 컬렉션 곱집합 | [join fetch](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-explicit-fetch-join) | [[#^jpa-22\|22장]] |
> | 7.4에서 바뀐 동작 | [7.4 이관 안내](https://docs.hibernate.org/orm/7.4/migration-guide/) | [[#^jpa-23\|23장]] |
> | 실패하게 만드는 설정 | [hibernate.query.fail_on_pagination_over_collection_fetch](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.query.fail_on_pagination_over_collection_fetch) | [[#^jpa-23\|23장]] |
> | 7.4에서 바뀐 동작 | [새 기능 Limits and Fetch Joins](https://docs.hibernate.org/orm/7.4/whats-new/#limit-fetch-join) | [[#^jpa-23\|23장]] |
> | 지원하지 않으면 잠금 대기 힌트를 무시함 | [locking query hints](https://docs.hibernate.org/orm/7.4/userguide/html_single/#locking-jpa-query-hints) | [[#^jpa-26\|26장]] |
> | `update versioned` | [Update statements](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-update) | [[#^jpa-27\|27장]] |
> | 배치 설정과 `flush`·`clear` | [StatelessSession](https://docs.hibernate.org/orm/7.4/userguide/html_single/#_statelesssession) | [[#^jpa-28\|28장]] |
> | 배치 설정과 `flush`·`clear` | [JDBC batching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#batch-jdbcbatch) | [[#^jpa-28\|28장]] |
> | 배치 설정과 `flush`·`clear` | [Batch inserts](https://docs.hibernate.org/orm/7.4/userguide/html_single/#batch-session-batch-insert) | [[#^jpa-28\|28장]] |
> | 2차 캐시와 쿼리 캐시(대부분의 쿼리는 캐시로 얻는 것이 없다는 안내 포함) | [Caching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#caching) | [[#^jpa-29\|29장]] |
> | 2차 캐시와 쿼리 캐시(대부분의 쿼리는 캐시로 얻는 것이 없다는 안내 포함) | [Query cache](https://docs.hibernate.org/orm/7.4/userguide/html_single/#caching-query) | [[#^jpa-29\|29장]] |
> | 논리 삭제와 지역 구분 | [Multitenancy의 구분 열](https://docs.hibernate.org/orm/7.4/userguide/html_single/#multitenacy-discriminator) | [[#^jpa-30\|30장]] |
> | 논리 삭제와 지역 구분 | [Soft delete](https://docs.hibernate.org/orm/7.4/userguide/html_single/#soft-delete) | [[#^jpa-30\|30장]] |
> | HQL의 `with`와 `from`의 서브쿼리 | [Derived roots](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-derived-root) | [[#^jpa-32\|32장]] |
> | HQL의 `with`와 `from`의 서브쿼리 | [With clause](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-with-cte) | [[#^jpa-32\|32장]] |
> | 버전 검사와 잠금 | [Locking](https://docs.hibernate.org/orm/7.4/userguide/html_single/#locking-optimistic) | [[#^jpa-34\|34장]] |

> [!note]- Spring Boot 4.1: 5곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | Testcontainers와 Spring Boot | [Testcontainers](https://docs.spring.io/spring-boot/4.1/reference/testing/testcontainers.html) | [[#^jpa-03\|03장]], [[#^jpa-31\|31장]] |
> | OSIV가 기본으로 켜지고 끄는 방법 | [Open EntityManager in View](https://docs.spring.io/spring-boot/4.1/reference/data/sql.html#data.sql.jpa-and-spring-data.open-entity-manager-in-view) | [[#^jpa-29\|29장]] |
> | Spring Boot의 Flyway와 명명 규칙 | [명명 규칙 설정](https://docs.spring.io/spring-boot/4.1/how-to/data-access.html#howto.data-access.configure-hibernate-naming-strategy) | [[#^jpa-30\|30장]] |
> | Spring Boot의 Flyway와 명명 규칙 | [Flyway로 시작하기](https://docs.spring.io/spring-boot/4.1/how-to/data-initialization.html#howto.data-initialization.migration-tool.flyway) | [[#^jpa-30\|30장]] |
> | `@DataJpaTest` | [Auto-configured Data JPA Tests](https://docs.spring.io/spring-boot/4.1/reference/testing/spring-boot-applications.html#testing.spring-boot-applications.autoconfigured-spring-data-jpa) | [[#^jpa-31\|31장]] |

> [!note]- Spring Framework 7.0: 9곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | 트랜잭션에 묶인 `EntityManager` 프록시 | [Spring Framework JPA 지원 문서](https://docs.spring.io/spring-framework/reference/7.0/data-access/orm/jpa.html) | [[#^jpa-02\|02장]] |
> | 프록시와 자기 호출, `@Transactional` 설정 | [Using @Transactional](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/annotations.html) | [[#^jpa-24\|24장]], [[#^jpa-26\|26장]] |
> | 기본 롤백 규칙 | [Rolling Back a Declarative Transaction](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/rolling-back.html) | [[#^jpa-24\|24장]] |
> | `UnexpectedRollbackException`이 나는 이유 | [Transaction Propagation](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/tx-propagation.html) | [[#^jpa-24\|24장]], [[#^jpa-25\|25장]] |
> | 커밋에 묶인 이벤트 | [Transaction-bound Events](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/event.html) | [[#^jpa-25\|25장]] |
> | 재시도와 트랜잭션의 순서 | [Resilience Features](https://docs.spring.io/spring-framework/reference/7.0/core/resilience.html) | [[#^jpa-26\|26장]] |
> | 테스트의 트랜잭션과 거짓 통과 | [Transaction Management in Tests](https://docs.spring.io/spring-framework/reference/7.0/testing/testcontext-framework/tx.html#testcontext-tx-false-positives) | [[#^jpa-31\|31장]] |
> | 테스트의 트랜잭션과 거짓 통과 | [기본으로 되돌리는 동작](https://docs.spring.io/spring-framework/reference/7.0/testing/testcontext-framework/tx.html#testcontext-tx-rollback-and-commit-behavior) | [[#^jpa-31\|31장]] |
> | `JdbcClient` | [JdbcClient](https://docs.spring.io/spring-framework/reference/7.0/data-access/jdbc/core.html#jdbc-JdbcClient) | [[#^jpa-32\|32장]] |

> [!note]- Spring Data JPA 4.1: 11곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | 저장소 기본 메서드의 트랜잭션 설정 | [Transactionality](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/transactions.html) | [[#^jpa-02\|02장]], [[#^jpa-24\|24장]] |
> | 새 객체 판정 순서 | [Persisting Entities](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/entity-persistence.html) | [[#^jpa-05\|05장]] |
> | 이름을 쪼개는 규칙과 예약된 이름 | [Query Methods](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/query-methods.html) | [[#^jpa-17\|17장]], [[#^jpa-22\|22장]] |
> | 사용자 정의 조각 | [Custom Repository Implementations](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/custom-implementations.html) | [[#^jpa-17\|17장]] |
> | 이름을 쪼개는 규칙과 예약된 이름 | [Defining Query Methods](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/query-methods-details.html) | [[#^jpa-17\|17장]], [[#^jpa-23\|23장]] |
> | 닫힌 프로젝션, 열린 프로젝션, 클래스 기반 프로젝션 | [Projections](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/projections.html) | [[#^jpa-18\|18장]] |
> | Specification | [Specifications](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/specifications.html) | [[#^jpa-19\|19장]] |
> | Spring Data와의 연동 | [Core Extensions](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/core-extensions.html) | [[#^jpa-19\|19장]] |
> | `@Lock` | [Locking](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/locking.html) | [[#^jpa-26\|26장]] |
> | `@Modifying`, 자동으로 clear하지 않는 이유, 파생 삭제와 벌크 삭제의 차이 | [Modifying Queries](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/query-methods.html#jpa.modifying-queries) | [[#^jpa-27\|27장]] |
> | 감사 | [Auditing](https://docs.spring.io/spring-data/jpa/reference/4.1/auditing.html) | [[#^jpa-30\|30장]] |

> [!note]- MySQL 8.4와 Connector/J: 14곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | MySQL의 격리 수준 | [InnoDB Transaction Isolation Levels](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html) | [[#^jpa-04\|04장]], [[#^jpa-25\|25장]] |
> | 번호 빈칸 | [MySQL의 AUTO_INCREMENT 처리](https://dev.mysql.com/doc/refman/8.4/en/innodb-auto-increment-handling.html) | [[#^jpa-09\|09장]] |
> | MySQL의 문자열 비교 규칙 | [Collation Naming Conventions](https://dev.mysql.com/doc/refman/8.4/en/charset-collation-names.html) | [[#^jpa-10\|10장]] |
> | `TIMESTAMP`와 `DATETIME`의 시간대 처리, 소수 초 반올림 | [MySQL의 날짜와 시간 타입](https://dev.mysql.com/doc/refman/8.4/en/datetime.html) | [[#^jpa-11\|11장]] |
> | `TIMESTAMP`와 `DATETIME`의 시간대 처리, 소수 초 반올림 | [소수 초](https://dev.mysql.com/doc/refman/8.4/en/fractional-seconds.html) | [[#^jpa-11\|11장]] |
> | MySQL의 잠금 대기 기본값, 외래키 확인 때의 공유 잠금, 교착 뒤 재시도 | [Deadlocks](https://dev.mysql.com/doc/refman/8.4/en/innodb-deadlocks-handling.html) | [[#^jpa-26\|26장]] |
> | MySQL의 잠금 대기 기본값, 외래키 확인 때의 공유 잠금, 교착 뒤 재시도 | [Locks Set by SQL Statements](https://dev.mysql.com/doc/refman/8.4/en/innodb-locks-set.html) | [[#^jpa-26\|26장]], [[#^jpa-34\|34장]], [[#^jpa-35\|35장]] |
> | MySQL의 잠금 대기 기본값, 외래키 확인 때의 공유 잠금, 교착 뒤 재시도 | [innodb_lock_wait_timeout](https://dev.mysql.com/doc/refman/8.4/en/innodb-parameters.html) | [[#^jpa-26\|26장]] |
> | MySQL 드라이버의 문장 합치기와 흘려 받기 | [Performance Extensions](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-performance-extensions.html) | [[#^jpa-28\|28장]] |
> | MySQL 드라이버의 문장 합치기와 흘려 받기 | [JDBC API Implementation Notes](https://dev.mysql.com/doc/connector-j/en/connector-j-reference-implementation-notes.html) | [[#^jpa-28\|28장]] |
> | MySQL DDL의 자동 커밋 | [Atomic DDL](https://dev.mysql.com/doc/refman/8.4/en/atomic-ddl.html) | [[#^jpa-30\|30장]] |
> | SQL 하나가 보는 시점과 트랜잭션이 보는 시점 | [Consistent Nonlocking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-consistent-read.html) | [[#^jpa-32\|32장]] |
> | 외래 키와 인덱스 | [FOREIGN KEY Constraints](https://dev.mysql.com/doc/refman/8.4/en/create-table-foreign-keys.html) | [[#^jpa-33\|33장]] |
> | 실행 계획 읽기 | [EXPLAIN](https://dev.mysql.com/doc/refman/8.4/en/explain.html) | [[#^jpa-33\|33장]] |

> [!note]- PostgreSQL 17과 JDBC 드라이버: 8곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | 번호 빈칸 | [PostgreSQL의 시퀀스 함수](https://www.postgresql.org/docs/17/functions-sequence.html) | [[#^jpa-09\|09장]] |
> | 격리 수준 | [트랜잭션 격리](https://www.postgresql.org/docs/17/transaction-iso.html) | [[#^jpa-25\|25장]], [[#^jpa-32\|32장]], [[#^jpa-34\|34장]] |
> | PostgreSQL의 행 잠금 종류 | [Explicit Locking](https://www.postgresql.org/docs/17/explicit-locking.html) | [[#^jpa-26\|26장]] |
> | PostgreSQL 드라이버의 커서와 합치기 | [Getting results based on a cursor](https://jdbc.postgresql.org/documentation/query/#getting-results-based-on-a-cursor) | [[#^jpa-28\|28장]] |
> | PostgreSQL 드라이버의 커서와 합치기 | [연결 옵션](https://jdbc.postgresql.org/documentation/use/) | [[#^jpa-28\|28장]] |
> | 외래 키와 인덱스 | [Foreign Keys](https://www.postgresql.org/docs/17/ddl-constraints.html#DDL-CONSTRAINTS-FK) | [[#^jpa-33\|33장]] |
> | 건너뛰기 | [LIMIT and OFFSET](https://www.postgresql.org/docs/17/queries-limit.html) | [[#^jpa-33\|33장]] |
> | 실행 계획 읽기 | [Using EXPLAIN](https://www.postgresql.org/docs/17/using-explain.html) | [[#^jpa-33\|33장]] |

> [!note]- Flyway, Kotlin, 그 밖: 9곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | Querydsl의 OpenFeign 배포판 | [OpenFeign/querydsl 저장소](https://github.com/OpenFeign/querydsl) | [[#^jpa-19\|19장]] |
> | 멈추지 않는 풀 크기 | [HikariCP About Pool Sizing](https://github.com/brettwooldridge/HikariCP/wiki/About-Pool-Sizing) | [[#^jpa-25\|25장]] |
> | 이관의 기록과 실패 처리 | [Flyway schema history table](https://documentation.red-gate.com/fd/flyway-schema-history-table-273973417.html) | [[#^jpa-30\|30장]] |
> | 이관의 기록과 실패 처리 | [Migration transaction handling](https://documentation.red-gate.com/fd/migration-transaction-handling-273973399.html) | [[#^jpa-30\|30장]] |
> | 이관의 기록과 실패 처리 | [Repair](https://documentation.red-gate.com/flyway/reference/commands/repair) | [[#^jpa-30\|30장]] |
> | Kotlin 플러그인 | [all-open](https://kotlinlang.org/docs/all-open-plugin.html) | [[#^jpa-30\|30장]] |
> | Kotlin 플러그인 | [no-arg](https://kotlinlang.org/docs/no-arg-plugin.html) | [[#^jpa-30\|30장]] |
> | Kotlin 플러그인 | [2.3.20에서 달라진 JPA 플러그인](https://kotlinlang.org/docs/whatsnew2320.html#improved-jpa-support-in-the-kotlin-plugin-jpa-plugin) | [[#^jpa-30\|30장]] |
> | 멱등 키 헤더 | [IETF 초안 The Idempotency-Key HTTP Header Field](https://datatracker.ietf.org/doc/html/draft-ietf-httpapi-idempotency-key-header) | [[#^jpa-34\|34장]] |

`save`가 새것을 판단하는 방법처럼 버전에 민감한 부분은 배포된 소스도 함께 읽었어요. Spring Data JPA 4.1.3의 `JpaMetamodelEntityInformation`과 `SimpleJpaRepository`, Spring Boot 4.1.3의 Hibernate 설정, Hibernate 7.4.15의 해당 클래스예요.

### 책을 고친 다음 ^ver-tools

`JPA_ORM_A_to_Z` 폴더에서 차례로 실행해요.

```bash
python3 _설계문서/그림/part1.py              # 그림을 고쳤을 때. 숫자는 부의 번호예요
python3 -I _설계문서/jpa_book.py fill        # 코드와 기록을 본문에 채워요
python3 -I _설계문서/jpa_book.py merge       # 통합본을 다시 만들어요
python3 -I _설계문서/jpa_book.py check       # 링크, 그림, 표, 장의 구성을 검사해요
```

코드 블록의 첫 줄에 적힌 `src=`와 `out=`이 채울 곳을 알려 줘요. 채워진 내용을 손으로 고치면 다음 `fill`에서 덮여요.
