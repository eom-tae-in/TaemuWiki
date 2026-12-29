---
tags: [spring, database]
---
# JPA 참고자료와 검증 기록

[[JPA_학습_로드맵|학습 로드맵]] · [[JPA_실습_안내|실습 안내]]

> [!abstract] 이 책의 말을 어디까지 믿어도 되는지 적었어요
> 직접 돌려 본 것, 문서로 확인한 것, 확인하지 못한 것을 나눴어요. 버전이 바뀌면 여기부터 다시 확인하세요.

## 책에서 쓰는 네 가지 표시 ^ver-marks

| 표시 | 뜻 | 책에서 보이는 모습 |
|---|---|---|
| 직접 실행 | 실습의 테스트가 실제 DB에서 남긴 기록 | `실행 기록 원본` 상자, 결과 코드 블록 |
| 문서 확인 | 공식 문서나 배포된 소스에서 읽은 약속 | 장 끝의 출처, "문서에 따르면" |
| 예상 | 아직 돌리지 않은 생각 | "예상"이라고 적은 줄 |
| 미확인 | 재거나 돌리지 못한 것 | 아래의 [[JPA_참고자료와_검증_기록#^ver-limits\|남은 한계]] |

본문의 코드와 결과는 사람이 옮겨 적지 않았어요. 도구가 실제 소스와 기록 파일에서 채워요.

## 실행한 환경 ^ver-env

| 항목 | 값 |
|---|---|
| 날짜 | 2026-12-23 ~ 24 (한국 시각) |
| 컴퓨터 | 리눅스 클라우드 컨테이너, CPU 4개, 메모리 15GB |
| 자바 | 21.0.13.1, 테스트의 힙은 최대 1,024MB |
| MySQL | 8.4.13, 공식 이미지 `mysql:8.4` |
| PostgreSQL | 17.12, 공식 이미지 `postgres:17` |
| 시간대 | DB와 세션은 UTC, 테스트의 JVM은 `Asia/Seoul` |
| 스키마와 자료 | 집필 지시서가 정한 표와 시드. 모두 지어낸 자료예요 |

라이브러리 버전은 [[JPA_학습_로드맵#^road-versions|로드맵의 버전 표]]에 있어요.

## 빌드와 시험 결과 ^ver-runs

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

## 예상을 실제와 맞춰 본 것 ^ver-surprises

| 예상하거나 문서에서 읽은 것 | 실제로 본 것 | 장 |
|---|---|---|
| Spring Boot 4.1 안내서의 기본 이름 규칙은 `CamelCaseToUnderscoresNamingStrategy` | 4.1.3의 소스는 `PhysicalNamingStrategySnakeCaseImpl`을 써요. 바뀌는 이름은 같았어요 | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] |
| fetch join과 페이지를 함께 쓰면 메모리에서 잘라요 | 7.4는 대여의 열로 정렬하면 DB에서 먼저 나눴어요. 키의 일부로 정렬하면 메모리에서 잘랐어요 | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-23\|23장]] |
| 잠금 대기 1초를 힌트로 주면 1초 뒤 포기해요 | PostgreSQL만 그랬어요. MySQL은 연결에 정한 10초를 기다렸어요 | [[JPA-7부_쓰기_경계와_동시성#^jpa-26\|26장]] |
| `REPEATABLE READ`면 겹친 수정을 막아요 | PostgreSQL은 거절하고 MySQL은 덮어썼어요 | [[JPA-7부_쓰기_경계와_동시성#^jpa-26\|26장]] |
| 외래키를 만들면 인덱스도 생겨요 | MySQL만 그래요. PostgreSQL은 결제를 찾을 때 표를 처음부터 읽었어요 | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33\|33장]] |
| `batch_size`만 정하면 묶여서 빨라요 | 드라이버의 묶음 옵션이 없으면 거의 빨라지지 않았어요 | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28\|28장]] |
| 쿼리 수가 1·3·5·7번일 거예요 | 가설과 같았어요. 배치, 캐시, 조인을 켜면 달라지는 것도 따로 봤어요 | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-21\|21장]], [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22\|22장]] |
| 이어 읽기 도구를 검색 조건과 함께 쓸 수 있어요 | 복합키를 쓰는 이 엔티티에서는 `ClassCastException`이 났어요. 조건을 직접 썼어요 | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-23\|23장]] |

## 남은 한계 ^ver-limits

| 확인하지 못한 것 | 까닭 | 확인하는 방법 |
|---|---|---|
| `gradlew.bat` | Windows가 없었어요 | Windows에서 `gradlew.bat :core:test --tests "*Ch00*"` |
| macOS에서의 실행 | 리눅스에서만 돌렸어요 | 안내서의 첫 실행 명령 |
| 여러 사람이 동시에 조회할 때의 속도 | 요청 하나씩만 쟀어요 | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33\|33장]]의 측정 코드에 스레드를 늘려요 |
| 네트워크를 건너는 DB | 앱과 DB가 같은 컴퓨터에 있었어요. 쿼리가 많은 방법이 실제보다 빨라 보여요 | 다른 컴퓨터의 DB로 같은 측정을 해요 |
| 수백만 행의 표 바꾸기, 표의 잠금 시간 | 큰 표를 만들지 않았어요 | 운영과 비슷한 크기의 사본에서 재요 |
| UUID의 순서에 따른 속도 | 재지 않았어요 | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-09\|09장]]의 엔티티 둘로 10만 건씩 넣어 봐요 |
| "처리 중" 상태가 있는 승인 | 설계만 적었어요 | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-34\|34장]]의 표를 이관 파일로 만들고 시험을 더해요 |
| 연습문제 01 | 고칠 곳을 코드에서 읽어 셌어요 | `address` 열을 실제로 더해 봐요 |
| 다른 버전의 조합 | 위의 버전만 돌렸어요 | `gradle.properties`의 버전을 바꾸고 전체 시험을 돌려요 |

속도의 숫자는 이 컴퓨터의 값이에요. **비율과 순서만 참고하고**, 결정을 내릴 때는 여러분의 자료로 다시 재세요.

## 공식 자료 ^ver-sources

장 끝의 출처를 한곳에 모았어요. 모두 142곳이고, 2026-12-23에 확인한 주소예요.

> [!note]- Jakarta Persistence 3.2 명세: 48곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | 관리 상태의 변경이 커밋할 때 반영되고, 그 밖의 시점에도 반영할 수 있다 | [3.3.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1955) | [[JPA-1부_코드_두_줄에서_시작하기#^jpa-00\|00장]], [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06\|06장]], [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-35\|35장]] |
> | `merge`가 상태를 관리되는 사본에 복사한다 | [3.3.7.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1983) | [[JPA-1부_코드_두_줄에서_시작하기#^jpa-00\|00장]], [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-05\|05장]] |
> | 롤백 뒤 객체의 상태는 롤백 시점 그대로 남는다 | [3.4.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2049) | [[JPA-1부_코드_두_줄에서_시작하기#^jpa-00\|00장]], [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-07\|07장]] |
> | `detach` 뒤의 변경은 반영되지 않는다. 다만 `detach` 전에 바꾼 내용은 이미 나갔을 수도 있어서, 이식성 있는 코드는 `flush`를 먼저 부른다 | [3.3.6절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#evicting-an-entity-instance-from-the-persistence-context) | [[JPA-1부_코드_두_줄에서_시작하기#^jpa-00\|00장]], [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-07\|07장]] |
> | `find`는 컨텍스트에 이미 있으면 거기서 돌려준다 | [EntityManager API 문서](https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/entitymanager) | [[JPA-1부_코드_두_줄에서_시작하기#^jpa-01\|01장]], [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04\|04장]] |
> | 영속성 컨텍스트 안에서 기본키가 엔티티를 하나로 식별한다 | [2.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a132) | [[JPA-1부_코드_두_줄에서_시작하기#^jpa-01\|01장]] |
> | 네 가지 상태와 전이 | [3.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1929) | [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04\|04장]] |
> | `contains`의 판정 | [3.3.8절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#managed-instances) | [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04\|04장]] |
> | `persist`와 `merge`의 뜻 | [3.3.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#persisting-an-entity-instance) | [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-05\|05장]] |
> | flush 시점과 `FlushModeType`의 뜻 | [3.11.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a4374) | [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06\|06장]] |
> | `detach`, `refresh`, 삭제의 뜻 | [3.3.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1946) | [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-07\|07장]], [[JPA-4부_관계의_주인과_변경_전파#^jpa-14\|14장]] |
> | `detach`, `refresh`, 삭제의 뜻 | [3.3.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#refreshing-an-entity-instance) | [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-07\|07장]] |
> | 엔티티 클래스의 조건 | [2.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a18) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-08\|08장]] |
> | Bean Validation이 걸리는 시점(저장 전, 수정 전이 기본이고 삭제 전은 아님) | [3.7.1.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2380) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-08\|08장]] |
> | 접근 방식 | [2.3.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#default-access-type) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-08\|08장]] |
> | 생성 전략의 종류와 뜻 | [11.1.21절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14790) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-09\|09장]] |
> | 복합키 클래스의 조건과 "DB의 같다와 일치" | [2.4.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#composite-primary-keys) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-10\|10장]] |
> | `public`과 `Serializable` 조건이 없어진 것, record 지원 | [부록 A.1 개정 내역](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#revision-history) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-10\|10장]], [[JPA-5부_조회를_설계하는_도구#^jpa-16\|16장]] |
> | 변환기 | [11.1.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14398) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-11\|11장]] |
> | enum의 기본값 | [11.1.18절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14719) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-11\|11장]] |
> | `@EnumeratedValue` | [11.1.19절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14720) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-11\|11장]] |
> | 값 타입은 공유하지 않는다 | [2.7절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a487) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-11\|11장]] |
> | 주인과 반대쪽, 양쪽을 맞추는 책임 | [2.11절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a516) | [[JPA-4부_관계의_주인과_변경_전파#^jpa-12\|12장]], [[JPA-4부_관계의_주인과_변경_전파#^jpa-14\|14장]] |
> | 양방향 다대일의 기본 매핑 | [2.12.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#bidirectional-manytoone-onetomany-relationships) | [[JPA-4부_관계의_주인과_변경_전파#^jpa-12\|12장]] |
> | 파생 식별자 | [2.4.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a149) | [[JPA-4부_관계의_주인과_변경_전파#^jpa-13\|13장]] |
> | 조인 열과 읽기 전용 지정 | [11.1.26절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14922) | [[JPA-4부_관계의_주인과_변경_전파#^jpa-13\|13장]] |
> | `@MapsId` | [11.1.40절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#mapsid-annotation) | [[JPA-4부_관계의_주인과_변경_전파#^jpa-13\|13장]] |
> | 벌크 연산은 전파하지 않는다 | [4.11절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5636) | [[JPA-4부_관계의_주인과_변경_전파#^jpa-14\|14장]] |
> | 상속 전략과 지원 범위 | [2.14절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a966) | [[JPA-4부_관계의_주인과_변경_전파#^jpa-15\|15장]] |
> | `@MappedSuperclass` | [2.13.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#mapped-superclasses) | [[JPA-4부_관계의_주인과_변경_전파#^jpa-15\|15장]] |
> | 엔티티 이름과 경로 표현식 | [4.4.4절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a4792) | [[JPA-5부_조회를_설계하는_도구#^jpa-16\|16장]] |
> | 집계의 타입과 NULL | [4.9.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5538) | [[JPA-5부_조회를_설계하는_도구#^jpa-16\|16장]], [[JPA-5부_조회를_설계하는_도구#^jpa-18\|18장]] |
> | 엔티티 이름과 경로 표현식 | [4.4.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#joins) | [[JPA-5부_조회를_설계하는_도구#^jpa-16\|16장]] |
> | 엔티티 이름과 경로 표현식 | [4.3.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#naming) | [[JPA-5부_조회를_설계하는_도구#^jpa-16\|16장]] |
> | 생성자 표현식과 집계 타입 | [4.9.2절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5500) | [[JPA-5부_조회를_설계하는_도구#^jpa-18\|18장]] |
> | Criteria API와 정적 메타모델 | [6장](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a6925) | [[JPA-5부_조회를_설계하는_도구#^jpa-19\|19장]] |
> | `LAZY`는 힌트, `EAGER`는 요구 | [11.1.6절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a14205) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20\|20장]] |
> | 준영속과 지연 로딩 | [3.3.7절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a1982) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20\|20장]] |
> | 표준의 정의 | [3.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a3061) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-21\|21장]], [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-29\|29장]] |
> | fetchgraph와 loadgraph | [3.8.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2814) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22\|22장]] |
> | fetch join의 의미, 별명 금지, 참조가 자식 수만큼 온다는 설명 | [4.4.5.3절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a4931) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22\|22장]] |
> | 컬렉션 fetch join과 `setMaxResults`의 결과는 정해지지 않음 | [3.11.1절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#query-execution) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-23\|23장]] |
> | 낙관적 잠금, 버전, 잠금 모드 | [3.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2052) | [[JPA-7부_쓰기_경계와_동시성#^jpa-26\|26장]], [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-34\|34장]] |
> | 낙관적 잠금, 버전, 잠금 모드 | [3.5.5절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#optimisticlockexception) | [[JPA-7부_쓰기_경계와_동시성#^jpa-26\|26장]] |
> | 벌크는 낙관적 잠금 검사를 지나치고 영속성 컨텍스트와 맞춰지지 않음 | [4.10절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5587) | [[JPA-7부_쓰기_경계와_동시성#^jpa-27\|27장]], [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-35\|35장]] |
> | 생명주기 콜백과 하지 말아야 할 일 | [3.6절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a2153) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] |
> | 서브쿼리를 쓸 수 있는 자리 | [4.6.12절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5196) | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32\|32장]] |
> | 묶어서 더하기 | [4.8절](https://jakarta.ee/specifications/persistence/3.2/jakarta-persistence-spec-3.2#a5410) | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32\|32장]] |

> [!note]- Hibernate ORM 7.4: 38곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | Hibernate의 표준 구현 범위 | [Hibernate ORM 7.4 User Guide](https://docs.hibernate.org/orm/7.4/userguide/html_single/) | [[JPA-1부_코드_두_줄에서_시작하기#^jpa-01\|01장]] |
> | `StatementInspector`가 끼어드는 자리 | [StatementInspector API](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/resource/jdbc/spi/StatementInspector.html) | [[JPA-1부_코드_두_줄에서_시작하기#^jpa-03\|03장]] |
> | Hibernate 통계가 세는 값 | [Statistics API](https://docs.hibernate.org/orm/7.4/javadocs/org/hibernate/stat/Statistics.html) | [[JPA-1부_코드_두_줄에서_시작하기#^jpa-03\|03장]], [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33\|33장]] |
> | 바이트코드 향상 | [6.2절](https://docs.hibernate.org/orm/7.4/userguide/html_single/#BytecodeEnhancement) | [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06\|06장]] |
> | Hibernate의 AUTO flush와 네이티브 쿼리, flush 순서 | [7.1절](https://docs.hibernate.org/orm/7.4/userguide/html_single/#flushing-auto) | [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06\|06장]] |
> | Hibernate의 AUTO flush와 네이티브 쿼리, flush 순서 | [7.5절](https://docs.hibernate.org/orm/7.4/userguide/html_single/#flushing-order) | [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-06\|06장]] |
> | `hibernate.check_nullability`의 기본값 | [설정 목록](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.check_nullability) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-08\|08장]] |
> | `IDENTITY`는 배치로 묶지 못한다 | [3.7.10](https://docs.hibernate.org/orm/7.4/userguide/html_single/#identifiers-generators-identity) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-09\|09장]] |
> | 번호를 미리 받는 방식 | [3.7.13 Optimizers](https://docs.hibernate.org/orm/7.4/userguide/html_single/#identifiers-generators-optimizer) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-09\|09장]] |
> | 엔티티의 `equals` | [3.4.7](https://docs.hibernate.org/orm/7.4/userguide/html_single/#mapping-model-pojo-equalshashcode) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-10\|10장]] |
> | 시간대 설정 | [특정 시간대 사용](https://docs.hibernate.org/orm/7.4/userguide/html_single/#basic-datetime-time-zone) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-11\|11장]] |
> | `Instant`를 UTC로 저장하는 기본값 | [설정 `preferred_instant_jdbc_type`](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.type.preferred_instant_jdbc_type) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-11\|11장]] |
> | 단방향 일대다의 SQL | [3.8.2](https://docs.hibernate.org/orm/7.4/userguide/html_single/#associations-one-to-many-unidirectional) | [[JPA-4부_관계의_주인과_변경_전파#^jpa-12\|12장]] |
> | `@OnDelete` | [6.15.8](https://docs.hibernate.org/orm/7.4/userguide/html_single/#pc-cascade-on-delete) | [[JPA-4부_관계의_주인과_변경_전파#^jpa-14\|14장]] |
> | 연결 엔티티 | [3.8.4](https://docs.hibernate.org/orm/7.4/userguide/html_single/#associations-many-to-many-bidirectional-with-link-entity) | [[JPA-4부_관계의_주인과_변경_전파#^jpa-15\|15장]] |
> | 양방향 일대일의 지연 로딩 | [3.8.3](https://docs.hibernate.org/orm/7.4/userguide/html_single/#associations-one-to-one-bidirectional-lazy) | [[JPA-4부_관계의_주인과_변경_전파#^jpa-15\|15장]] |
> | 필드 단위 지연 로딩 | [Lazy attribute loading](https://docs.hibernate.org/orm/7.4/userguide/html_single/#BytecodeEnhancement-lazy-loading) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20\|20장]] |
> | `find`와 쿼리에서 `EAGER`가 다르게 동작하는 이유 | [Direct fetching vs. entity queries](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching-direct-vs-query) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20\|20장]] |
> | 안전하지 않은 설정 | [hibernate.enable_lazy_load_no_trans](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.enable_lazy_load_no_trans) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-20\|20장]] |
> | 2차 캐시 | [Entity cache](https://docs.hibernate.org/orm/7.4/userguide/html_single/#caching-entity) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-21\|21장]] |
> | 배치 로딩과 서브셀렉트 | [Batch fetching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching-batch) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-21\|21장]], [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33\|33장]] |
> | 배치 로딩과 서브셀렉트 | [FetchMode.SUBSELECT](https://docs.hibernate.org/orm/7.4/userguide/html_single/#fetching-fetchmode-subselect) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-21\|21장]] |
> | 중복 제거와 `distinct`, 조건을 건 fetch join, 컬렉션 곱집합 | [join fetch](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-explicit-fetch-join) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22\|22장]] |
> | 7.4에서 바뀐 동작 | [7.4 이관 안내](https://docs.hibernate.org/orm/7.4/migration-guide/) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-23\|23장]] |
> | 실패하게 만드는 설정 | [hibernate.query.fail_on_pagination_over_collection_fetch](https://docs.hibernate.org/orm/7.4/userguide/html_single/#settings-hibernate.query.fail_on_pagination_over_collection_fetch) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-23\|23장]] |
> | 7.4에서 바뀐 동작 | [새 기능 Limits and Fetch Joins](https://docs.hibernate.org/orm/7.4/whats-new/#limit-fetch-join) | [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-23\|23장]] |
> | 지원하지 않으면 잠금 대기 힌트를 무시함 | [locking query hints](https://docs.hibernate.org/orm/7.4/userguide/html_single/#locking-jpa-query-hints) | [[JPA-7부_쓰기_경계와_동시성#^jpa-26\|26장]] |
> | `update versioned` | [Update statements](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-update) | [[JPA-7부_쓰기_경계와_동시성#^jpa-27\|27장]] |
> | 배치 설정과 `flush`·`clear` | [StatelessSession](https://docs.hibernate.org/orm/7.4/userguide/html_single/#_statelesssession) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28\|28장]] |
> | 배치 설정과 `flush`·`clear` | [JDBC batching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#batch-jdbcbatch) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28\|28장]] |
> | 배치 설정과 `flush`·`clear` | [Batch inserts](https://docs.hibernate.org/orm/7.4/userguide/html_single/#batch-session-batch-insert) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28\|28장]] |
> | 2차 캐시와 쿼리 캐시(대부분의 쿼리는 캐시로 얻는 것이 없다는 안내 포함) | [Caching](https://docs.hibernate.org/orm/7.4/userguide/html_single/#caching) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-29\|29장]] |
> | 2차 캐시와 쿼리 캐시(대부분의 쿼리는 캐시로 얻는 것이 없다는 안내 포함) | [Query cache](https://docs.hibernate.org/orm/7.4/userguide/html_single/#caching-query) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-29\|29장]] |
> | 논리 삭제와 지역 구분 | [Multitenancy의 구분 열](https://docs.hibernate.org/orm/7.4/userguide/html_single/#multitenacy-discriminator) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] |
> | 논리 삭제와 지역 구분 | [Soft delete](https://docs.hibernate.org/orm/7.4/userguide/html_single/#soft-delete) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] |
> | HQL의 `with`와 `from`의 서브쿼리 | [Derived roots](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-derived-root) | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32\|32장]] |
> | HQL의 `with`와 `from`의 서브쿼리 | [With clause](https://docs.hibernate.org/orm/7.4/userguide/html_single/#hql-with-cte) | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32\|32장]] |
> | 버전 검사와 잠금 | [Locking](https://docs.hibernate.org/orm/7.4/userguide/html_single/#locking-optimistic) | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-34\|34장]] |

> [!note]- Spring Boot 4.1: 5곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | Testcontainers와 Spring Boot | [Testcontainers](https://docs.spring.io/spring-boot/4.1/reference/testing/testcontainers.html) | [[JPA-1부_코드_두_줄에서_시작하기#^jpa-03\|03장]], [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-31\|31장]] |
> | OSIV가 기본으로 켜지고 끄는 방법 | [Open EntityManager in View](https://docs.spring.io/spring-boot/4.1/reference/data/sql.html#data.sql.jpa-and-spring-data.open-entity-manager-in-view) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-29\|29장]] |
> | Spring Boot의 Flyway와 명명 규칙 | [명명 규칙 설정](https://docs.spring.io/spring-boot/4.1/how-to/data-access.html#howto.data-access.configure-hibernate-naming-strategy) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] |
> | Spring Boot의 Flyway와 명명 규칙 | [Flyway로 시작하기](https://docs.spring.io/spring-boot/4.1/how-to/data-initialization.html#howto.data-initialization.migration-tool.flyway) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] |
> | `@DataJpaTest` | [Auto-configured Data JPA Tests](https://docs.spring.io/spring-boot/4.1/reference/testing/spring-boot-applications.html#testing.spring-boot-applications.autoconfigured-spring-data-jpa) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-31\|31장]] |

> [!note]- Spring Framework 7.0: 9곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | 트랜잭션에 묶인 `EntityManager` 프록시 | [Spring Framework JPA 지원 문서](https://docs.spring.io/spring-framework/reference/7.0/data-access/orm/jpa.html) | [[JPA-1부_코드_두_줄에서_시작하기#^jpa-02\|02장]] |
> | 프록시와 자기 호출, `@Transactional` 설정 | [Using @Transactional](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/annotations.html) | [[JPA-7부_쓰기_경계와_동시성#^jpa-24\|24장]], [[JPA-7부_쓰기_경계와_동시성#^jpa-26\|26장]] |
> | 기본 롤백 규칙 | [Rolling Back a Declarative Transaction](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/rolling-back.html) | [[JPA-7부_쓰기_경계와_동시성#^jpa-24\|24장]] |
> | `UnexpectedRollbackException`이 나는 이유 | [Transaction Propagation](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/declarative/tx-propagation.html) | [[JPA-7부_쓰기_경계와_동시성#^jpa-24\|24장]], [[JPA-7부_쓰기_경계와_동시성#^jpa-25\|25장]] |
> | 커밋에 묶인 이벤트 | [Transaction-bound Events](https://docs.spring.io/spring-framework/reference/7.0/data-access/transaction/event.html) | [[JPA-7부_쓰기_경계와_동시성#^jpa-25\|25장]] |
> | 재시도와 트랜잭션의 순서 | [Resilience Features](https://docs.spring.io/spring-framework/reference/7.0/core/resilience.html) | [[JPA-7부_쓰기_경계와_동시성#^jpa-26\|26장]] |
> | 테스트의 트랜잭션과 거짓 통과 | [Transaction Management in Tests](https://docs.spring.io/spring-framework/reference/7.0/testing/testcontext-framework/tx.html#testcontext-tx-false-positives) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-31\|31장]] |
> | 테스트의 트랜잭션과 거짓 통과 | [기본으로 되돌리는 동작](https://docs.spring.io/spring-framework/reference/7.0/testing/testcontext-framework/tx.html#testcontext-tx-rollback-and-commit-behavior) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-31\|31장]] |
> | `JdbcClient` | [JdbcClient](https://docs.spring.io/spring-framework/reference/7.0/data-access/jdbc/core.html#jdbc-JdbcClient) | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32\|32장]] |

> [!note]- Spring Data JPA 4.1: 11곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | 저장소 기본 메서드의 트랜잭션 설정 | [Transactionality](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/transactions.html) | [[JPA-1부_코드_두_줄에서_시작하기#^jpa-02\|02장]], [[JPA-7부_쓰기_경계와_동시성#^jpa-24\|24장]] |
> | 새 객체 판정 순서 | [Persisting Entities](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/entity-persistence.html) | [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-05\|05장]] |
> | 이름을 쪼개는 규칙과 예약된 이름 | [Query Methods](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/query-methods.html) | [[JPA-5부_조회를_설계하는_도구#^jpa-17\|17장]], [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-22\|22장]] |
> | 사용자 정의 조각 | [Custom Repository Implementations](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/custom-implementations.html) | [[JPA-5부_조회를_설계하는_도구#^jpa-17\|17장]] |
> | 이름을 쪼개는 규칙과 예약된 이름 | [Defining Query Methods](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/query-methods-details.html) | [[JPA-5부_조회를_설계하는_도구#^jpa-17\|17장]], [[JPA-6부_로딩과_N+1과_페이지네이션#^jpa-23\|23장]] |
> | 닫힌 프로젝션, 열린 프로젝션, 클래스 기반 프로젝션 | [Projections](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/projections.html) | [[JPA-5부_조회를_설계하는_도구#^jpa-18\|18장]] |
> | Specification | [Specifications](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/specifications.html) | [[JPA-5부_조회를_설계하는_도구#^jpa-19\|19장]] |
> | Spring Data와의 연동 | [Core Extensions](https://docs.spring.io/spring-data/jpa/reference/4.1/repositories/core-extensions.html) | [[JPA-5부_조회를_설계하는_도구#^jpa-19\|19장]] |
> | `@Lock` | [Locking](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/locking.html) | [[JPA-7부_쓰기_경계와_동시성#^jpa-26\|26장]] |
> | `@Modifying`, 자동으로 clear하지 않는 이유, 파생 삭제와 벌크 삭제의 차이 | [Modifying Queries](https://docs.spring.io/spring-data/jpa/reference/4.1/jpa/query-methods.html#jpa.modifying-queries) | [[JPA-7부_쓰기_경계와_동시성#^jpa-27\|27장]] |
> | 감사 | [Auditing](https://docs.spring.io/spring-data/jpa/reference/4.1/auditing.html) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] |

> [!note]- MySQL 8.4와 Connector/J: 14곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | MySQL의 격리 수준 | [InnoDB Transaction Isolation Levels](https://dev.mysql.com/doc/refman/8.4/en/innodb-transaction-isolation-levels.html) | [[JPA-2부_객체의_생명주기와_트랜잭션_안의_상태#^jpa-04\|04장]], [[JPA-7부_쓰기_경계와_동시성#^jpa-25\|25장]] |
> | 번호 빈칸 | [MySQL의 AUTO_INCREMENT 처리](https://dev.mysql.com/doc/refman/8.4/en/innodb-auto-increment-handling.html) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-09\|09장]] |
> | MySQL의 문자열 비교 규칙 | [Collation Naming Conventions](https://dev.mysql.com/doc/refman/8.4/en/charset-collation-names.html) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-10\|10장]] |
> | `TIMESTAMP`와 `DATETIME`의 시간대 처리, 소수 초 반올림 | [MySQL의 날짜와 시간 타입](https://dev.mysql.com/doc/refman/8.4/en/datetime.html) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-11\|11장]] |
> | `TIMESTAMP`와 `DATETIME`의 시간대 처리, 소수 초 반올림 | [소수 초](https://dev.mysql.com/doc/refman/8.4/en/fractional-seconds.html) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-11\|11장]] |
> | MySQL의 잠금 대기 기본값, 외래키 확인 때의 공유 잠금, 교착 뒤 재시도 | [Deadlocks](https://dev.mysql.com/doc/refman/8.4/en/innodb-deadlocks-handling.html) | [[JPA-7부_쓰기_경계와_동시성#^jpa-26\|26장]] |
> | MySQL의 잠금 대기 기본값, 외래키 확인 때의 공유 잠금, 교착 뒤 재시도 | [Locks Set by SQL Statements](https://dev.mysql.com/doc/refman/8.4/en/innodb-locks-set.html) | [[JPA-7부_쓰기_경계와_동시성#^jpa-26\|26장]], [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-34\|34장]], [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-35\|35장]] |
> | MySQL의 잠금 대기 기본값, 외래키 확인 때의 공유 잠금, 교착 뒤 재시도 | [innodb_lock_wait_timeout](https://dev.mysql.com/doc/refman/8.4/en/innodb-parameters.html) | [[JPA-7부_쓰기_경계와_동시성#^jpa-26\|26장]] |
> | MySQL 드라이버의 문장 합치기와 흘려 받기 | [Performance Extensions](https://dev.mysql.com/doc/connector-j/en/connector-j-connp-props-performance-extensions.html) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28\|28장]] |
> | MySQL 드라이버의 문장 합치기와 흘려 받기 | [JDBC API Implementation Notes](https://dev.mysql.com/doc/connector-j/en/connector-j-reference-implementation-notes.html) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28\|28장]] |
> | MySQL DDL의 자동 커밋 | [Atomic DDL](https://dev.mysql.com/doc/refman/8.4/en/atomic-ddl.html) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] |
> | SQL 하나가 보는 시점과 트랜잭션이 보는 시점 | [Consistent Nonlocking Reads](https://dev.mysql.com/doc/refman/8.4/en/innodb-consistent-read.html) | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32\|32장]] |
> | 외래 키와 인덱스 | [FOREIGN KEY Constraints](https://dev.mysql.com/doc/refman/8.4/en/create-table-foreign-keys.html) | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33\|33장]] |
> | 실행 계획 읽기 | [EXPLAIN](https://dev.mysql.com/doc/refman/8.4/en/explain.html) | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33\|33장]] |

> [!note]- PostgreSQL 17과 JDBC 드라이버: 8곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | 번호 빈칸 | [PostgreSQL의 시퀀스 함수](https://www.postgresql.org/docs/17/functions-sequence.html) | [[JPA-3부_정확한_엔티티와_키_설계#^jpa-09\|09장]] |
> | 격리 수준 | [트랜잭션 격리](https://www.postgresql.org/docs/17/transaction-iso.html) | [[JPA-7부_쓰기_경계와_동시성#^jpa-25\|25장]], [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-32\|32장]], [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-34\|34장]] |
> | PostgreSQL의 행 잠금 종류 | [Explicit Locking](https://www.postgresql.org/docs/17/explicit-locking.html) | [[JPA-7부_쓰기_경계와_동시성#^jpa-26\|26장]] |
> | PostgreSQL 드라이버의 커서와 합치기 | [Getting results based on a cursor](https://jdbc.postgresql.org/documentation/query/#getting-results-based-on-a-cursor) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28\|28장]] |
> | PostgreSQL 드라이버의 커서와 합치기 | [연결 옵션](https://jdbc.postgresql.org/documentation/use/) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-28\|28장]] |
> | 외래 키와 인덱스 | [Foreign Keys](https://www.postgresql.org/docs/17/ddl-constraints.html#DDL-CONSTRAINTS-FK) | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33\|33장]] |
> | 건너뛰기 | [LIMIT and OFFSET](https://www.postgresql.org/docs/17/queries-limit.html) | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33\|33장]] |
> | 실행 계획 읽기 | [Using EXPLAIN](https://www.postgresql.org/docs/17/using-explain.html) | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-33\|33장]] |

> [!note]- Flyway, Kotlin, 그 밖: 9곳
> | 확인한 것 | 원문 | 장 |
> |---|---|---|
> | Querydsl의 OpenFeign 배포판 | [OpenFeign/querydsl 저장소](https://github.com/OpenFeign/querydsl) | [[JPA-5부_조회를_설계하는_도구#^jpa-19\|19장]] |
> | 멈추지 않는 풀 크기 | [HikariCP About Pool Sizing](https://github.com/brettwooldridge/HikariCP/wiki/About-Pool-Sizing) | [[JPA-7부_쓰기_경계와_동시성#^jpa-25\|25장]] |
> | 이관의 기록과 실패 처리 | [Flyway schema history table](https://documentation.red-gate.com/fd/flyway-schema-history-table-273973417.html) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] |
> | 이관의 기록과 실패 처리 | [Migration transaction handling](https://documentation.red-gate.com/fd/migration-transaction-handling-273973399.html) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] |
> | 이관의 기록과 실패 처리 | [Repair](https://documentation.red-gate.com/flyway/reference/commands/repair) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] |
> | Kotlin 플러그인 | [all-open](https://kotlinlang.org/docs/all-open-plugin.html) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] |
> | Kotlin 플러그인 | [no-arg](https://kotlinlang.org/docs/no-arg-plugin.html) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] |
> | Kotlin 플러그인 | [2.3.20에서 달라진 JPA 플러그인](https://kotlinlang.org/docs/whatsnew2320.html#improved-jpa-support-in-the-kotlin-plugin-jpa-plugin) | [[JPA-8부_운영_가능한_코드로_다듬기#^jpa-30\|30장]] |
> | 멱등 키 헤더 | [IETF 초안 The Idempotency-Key HTTP Header Field](https://datatracker.ietf.org/doc/html/draft-ietf-httpapi-idempotency-key-header) | [[JPA-9부_돌멩이_서비스_통합_실전#^jpa-34\|34장]] |

`save`가 새것을 판단하는 방법처럼 버전에 민감한 부분은 배포된 소스도 함께 읽었어요. Spring Data JPA 4.1.3의 `JpaMetamodelEntityInformation`과 `SimpleJpaRepository`, Spring Boot 4.1.3의 Hibernate 설정, Hibernate 7.4.15의 해당 클래스예요.

## 책을 고친 다음 ^ver-tools

`JPA_ORM_A_to_Z` 폴더에서 차례로 실행해요.

```bash
python3 _설계문서/그림/part1.py              # 그림을 고쳤을 때. 숫자는 부의 번호예요
python3 -I _설계문서/jpa_book.py fill        # 코드와 기록을 본문에 채워요
python3 -I _설계문서/jpa_book.py merge       # 통합본을 다시 만들어요
python3 -I _설계문서/jpa_book.py check       # 링크, 그림, 표, 장의 구성을 검사해요
```

코드 블록의 첫 줄에 적힌 `src=`와 `out=`이 채울 곳을 알려 줘요. 채워진 내용을 손으로 고치면 다음 `fill`에서 덮여요.
