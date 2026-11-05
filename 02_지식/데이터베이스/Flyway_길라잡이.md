---
tags: [spring]
---

# Flyway 길라잡이

> **한 줄 요약**: DB 구조를 바꿀 때마다 번호 붙은 SQL 파일을 하나씩 쌓습니다. Flyway는 DB마다 "어디까지 적용했는지" 기록해 두었다가, 아직 안 된 파일만 순서대로 적용합니다.

- 분류: 도구 가이드
- 확인 기준 (2026-10-14): Flyway 13.10 소스 코드, Spring Boot 4.x 문서, Kubernetes 문서. Spring Boot 3.x와 다른 부분은 따로 표시했습니다.
- 예시 DB: PostgreSQL. MySQL에서 달라지는 부분은 따로 표시했습니다.

**목차**: [1. 용도](#1-용도) · [2. 사전 준비](#2-사전-준비) · [3. 설치·설정](#3-설치설정) · [4. 사용](#4-사용) · [5. 결과 확인](#5-결과-확인) · [6. 자주 나는 오류](#6-자주-나는-오류) · [7. 참고 자료](#7-참고-자료)

---

## 1. 용도

### 먼저 알아 둘 용어

| 용어 | 뜻 |
|---|---|
| **스키마(schema)** | DB의 구조입니다. 표(table), 칸(column), 인덱스(index: 검색을 빠르게 하는 목차) 같은 것들입니다. |
| **마이그레이션(migration)** | 스키마를 바꾸는 작업 하나입니다. 예: "cards 표에 memo 칸 추가" |

### 무엇이 문제인가

같은 구조 변경을 **여러 DB**에 빠짐없이, 같은 순서로 적용해야 합니다. 내 로컬 DB, 동료의 로컬 DB, CI의 테스트 DB, 운영 DB가 모두 해당됩니다. 사람이 손으로 SQL을 실행하면 "이 DB에는 어디까지 했더라?"를 놓치기 쉽습니다.

### Flyway가 하는 일

```
코드 저장소 (모든 DB에 공통)            각 DB 안의 기록 표 (DB마다 따로)
──────────────────────────────          ─────────────────────────────────
V1__create_cards.sql          ─ 기록 있음 ─  1 | create cards | 지문 … | 성공
V2__create_users.sql          ─ 기록 있음 ─  2 | create users | 지문 … | 성공
V3__add_memo_to_cards.sql     ─ 기록 없음 ─  → 이 파일만 실행하고 기록 추가
```

서버가 켜질 때(또는 켜지기 직전에) Flyway가 두 쪽을 비교해서 **기록에 없는 파일만** 번호 순서대로 실행합니다. 이미 적용된 파일이 그사이 바뀌지 않았는지도 함께 검사합니다.

![Flyway가 서버 시작 때 하는 일](assets/flyway-migrate.svg)

### 알아 둘 것 세 가지

| 용어 | 뜻 | 어디에 있나 |
|---|---|---|
| **마이그레이션 파일** | DB 구조 변경 하나를 적은 SQL 파일 | 코드 저장소(Git) |
| **기록 표** (`flyway_schema_history`) | 이 DB에 어떤 파일을 언제 적용했는지 | 각 DB 안 |
| **지문** (체크섬) | 파일 내용으로 계산한 숫자. 글자가 하나만 바뀌어도 달라짐 | 기록 표 안 |

> **지문 참고**: Flyway는 파일을 줄 단위로 읽어 계산합니다. 그래서 줄바꿈 방식(Windows의 CRLF, macOS·Linux의 LF) 차이로는 지문이 바뀌지 않습니다. 주석이나 띄어쓰기를 바꾸면 지문이 바뀝니다.

### 비유: 책갈피

DB마다 "여기까지 읽었다"는 책갈피가 끼워져 있고, 새 페이지(파일)는 항상 책 끝에 붙입니다. Flyway는 책갈피 뒤의 페이지만 읽습니다.

> **비유와 다른 점**
> - Flyway는 이미 읽은 페이지가 바뀌었는지도 지문으로 검사합니다. 바뀌었으면 멈춥니다.
> - 이미 읽은 곳 사이에 페이지를 끼워 넣을 수 없습니다. 마지막 번호보다 작은 번호의 파일은 기본 설정에서 오류가 납니다.

### 비슷한 방법과 비교: JPA의 자동 구조 변경 (`ddl-auto=update`)

JPA(Java 코드의 클래스를 DB 표와 연결해 주는 기술)에는 클래스 모양을 보고 표를 알아서 고치는 기능이 있습니다. 정확히는 JPA 구현체인 Hibernate의 기능입니다.

| | Flyway | JPA `ddl-auto=update` |
|---|---|---|
| 변경 내용 | 사람이 SQL로 직접 씀 | 클래스를 보고 자동으로 추측 |
| 기록 | 기록 표에 남음 | 남지 않음 |
| 칸 삭제·이름 변경 | 직접 쓴 대로 됨 | 하지 않음. 이름을 바꾸면 새 칸이 추가되고 옛 칸은 남음 |
| 운영 DB에 적합한가 | 적합 | 부적합 |

그래서 이 프로젝트는 **구조 변경은 Flyway만** 하고, JPA는 구조가 맞는지 **확인만**(`ddl-auto=validate`) 합니다.

> 같은 목적의 다른 도구로 Liquibase가 있습니다. 변경 내용을 XML·YAML·SQL 등으로 적는다는 점이 다릅니다.

---

## 2. 사전 준비

| 항목 | 내용 |
|---|---|
| 기본 지식 | SQL 기초 (`CREATE TABLE`, `ALTER TABLE`), Git 브랜치 흐름 (작업 브랜치 → PR → develop) |
| 로컬 DB | 서비스가 쓰는 DB가 로컬에서 실행 중이어야 함 (예: Docker로 띄운 PostgreSQL) |
| Java 서비스 | JDK, Gradle |
| Go 서비스 | Docker (Flyway를 Docker 이미지로 실행) |

이 프로젝트에서 Flyway를 쓰는 서비스는 다음과 같습니다.

| 서비스 | 언어 | Flyway 실행 방식 |
|---|---|---|
| auth, analysis | Java (Spring Boot) | 서버가 켜질 때 Spring Boot가 실행 |
| market-data, trend-data, insight | Go | 서버가 켜지기 직전에 별도 컨테이너(init container)가 실행 |

---

## 3. 설치·설정

### 3-1. Java 서비스 (Spring Boot)

**① 의존성 추가** (`build.gradle.kts`)

```kotlin
dependencies {
    // Spring Boot 4.x
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    // Spring Boot 3.x라면 위 줄 대신:
    // implementation("org.flywaydb:flyway-core")

    // DB 종류에 맞는 모듈 하나 (Flyway 10 이상에서 필요)
    implementation("org.flywaydb:flyway-database-postgresql")   // PostgreSQL
    // implementation("org.flywaydb:flyway-mysql")              // MySQL
}
```

- 버전 번호는 쓰지 않습니다. Spring Boot가 맞는 버전을 정해 줍니다.
- DB 모듈을 빠뜨리면 `Unsupported Database` 오류가 납니다. ([6장](#6-자주-나는-오류))

**② 설정** (`src/main/resources/application.yml`)

```yaml
spring:
  flyway:
    validate-migration-naming: true   # 이름이 틀린 파일이 있으면 오류로 멈춤 (기본값 false)
    clean-disabled: true              # 전부 지우기(clean) 금지
  jpa:
    hibernate:
      ddl-auto: validate              # 구조는 Flyway만 바꾸고, JPA는 맞는지 확인만
```

| 설정 | 하는 일 | 기본값 |
|---|---|---|
| `validate-migration-naming` | 기본값에서는 이름이 틀린 파일을 **실행하지 않고 넘어갑니다.** 로그에 안내 한 줄만 남습니다. `true`면 그 자리에서 멈추고 틀린 파일 목록을 보여 줍니다. | `false` |
| `clean-disabled` | `clean`(DB의 모든 표를 지우는 명령)을 막습니다. | Flyway 9 이상·Spring Boot 4는 `true`. 버전에 따라 다를 수 있어 명시합니다. |
| `ddl-auto: validate` | 서버가 켜질 때 JPA 클래스와 실제 표를 대조합니다. 맞지 않으면 서버가 켜지지 않습니다. Flyway가 먼저 실행된 뒤에 대조합니다. | (Flyway가 있으면) `none` |

- 파일 위치는 따로 정하지 않으면 `src/main/resources/db/migration/`입니다. (`spring.flyway.locations` 기본값 `classpath:db/migration`)

**③ 준비 확인(readiness probe) 연결**

**준비 확인**은 쿠버네티스(서버 컨테이너를 여러 대 띄우고 관리하는 도구)가 "이 서버가 요청을 받을 준비가 됐나?"를 주기적으로 물어보는 기능입니다.

왜 꼭 필요한가:

- 새 버전을 배포하면 쿠버네티스는 새 서버가 **준비됐다고 판단한 뒤** 이전 버전 서버를 끕니다.
- 준비 확인이 없으면 컨테이너가 시작되자마자 준비된 것으로 봅니다. 그러면 Flyway가 아직 실행 중이거나 실패하기 전에 이전 버전이 꺼질 수 있습니다.
- Spring Boot의 준비 확인은 Flyway를 포함한 시작 작업이 **모두 끝나야** 성공으로 바뀝니다.

![배포 중 Flyway가 실행되는 시점](assets/flyway-deploy.svg)

```kotlin
// build.gradle.kts: 준비 확인 주소(/actuator/health/readiness)를 제공하는 모듈
implementation("org.springframework.boot:spring-boot-starter-actuator")
```

```yaml
# 쿠버네티스 Deployment의 앱 컨테이너 부분
readinessProbe:
  httpGet:
    path: /actuator/health/readiness
    port: <actuator 포트>        # 따로 설정하지 않았다면 서버 포트(예: 8080)
  periodSeconds: 5
```

- Spring Boot 4는 이 주소를 자동으로 켭니다. Spring Boot 3.x는 쿠버네티스 위에서 실행될 때 자동으로 켜지고, 그 밖의 환경에서는 `management.endpoint.health.probes.enabled: true`가 필요합니다.

> **이전 버전을 한 대도 먼저 끄지 않으려면**: 쿠버네티스는 기본적으로 배포 중 전체의 25%(소수점 버림)까지 먼저 끌 수 있습니다. 4대면 1대가 먼저 꺼질 수 있고, 3대 이하면 0대입니다. 대수와 상관없이 막으려면 Deployment에 `strategy.rollingUpdate.maxUnavailable: 0`을 설정합니다.

### 3-2. Go 서비스 (init container)

**init container**는 쿠버네티스에서 앱 컨테이너보다 **먼저 실행되어 끝까지 성공해야 하는** 준비용 컨테이너입니다.

- Flyway는 Java로 만든 도구라서 Go 앱 안에 넣지 않고, 공식 Docker 이미지로 따로 실행합니다.
- init container가 실패하면 쿠버네티스는 성공할 때까지 다시 시도하고, 그동안 앱 컨테이너는 시작되지 않습니다. 새 서버가 준비되지 않으니 이전 버전이 계속 돌아갑니다.

**① SQL 파일을 담은 이미지 만들기** (방법 예시)

Flyway 이미지는 `/flyway/sql` 폴더의 SQL 파일을 기본으로 읽습니다.

```dockerfile
# 예: services/<서비스>/migrations.Dockerfile
FROM flyway/flyway:<Flyway 버전>      # latest 대신 버전을 고정
COPY migrations/ /flyway/sql/
```

- Flyway 공식 이미지는 두 가지입니다. `flyway/flyway`는 오픈소스판, `redgate/flyway`는 Redgate가 인증한 판입니다.
- SQL 파일을 이미지에 넣는 대신 쿠버네티스 ConfigMap으로 연결하는 방법도 있습니다. **저장소의 실제 방식에 맞춰** 바꿔 쓰세요.

**② Deployment에 init container 추가**

```yaml
spec:
  template:
    spec:
      initContainers:
        - name: flyway
          image: <레지스트리>/<서비스>-migrations:<태그>
          args: ["migrate"]                     # 아직 안 된 파일만 적용하는 명령
          env:
            - name: FLYWAY_URL
              value: "jdbc:postgresql://<DB 주소>:5432/<DB 이름>"
            - name: FLYWAY_USER
              valueFrom:
                secretKeyRef: { name: <시크릿 이름>, key: username }
            - name: FLYWAY_PASSWORD
              valueFrom:
                secretKeyRef: { name: <시크릿 이름>, key: password }
            - name: FLYWAY_VALIDATE_MIGRATION_NAMING
              value: "true"                     # 이름이 틀린 파일이 있으면 멈춤
            - name: FLYWAY_CLEAN_DISABLED
              value: "true"                     # 전부 지우기 금지
            - name: FLYWAY_CONNECT_RETRIES
              value: "10"                       # DB가 늦게 뜰 때 연결 재시도 횟수
      containers:
        - name: app
          image: <레지스트리>/<서비스>:<태그>
```

- `env`의 `value`는 반드시 따옴표로 감싼 **문자열**이어야 합니다. `value: true`처럼 쓰면 적용할 때 타입 오류가 납니다.
- 비밀번호는 yaml에 직접 쓰지 않고 시크릿(Secret: 쿠버네티스의 비밀값 보관 기능)에서 가져옵니다.

### 3-3. CI 검사 두 가지

CI(PR을 올리면 자동으로 빌드·테스트하는 시스템)에서 아래 두 가지를 검사합니다.

**① 빈 DB에 V1부터 전부 적용하는 통합 테스트 (Testcontainers)**

**Testcontainers**는 테스트할 때 진짜 DB를 Docker로 잠깐 띄웠다가 끝나면 지워 주는 도구입니다. Java 서비스 예시는 다음과 같습니다.

```java
@SpringBootTest
@Testcontainers
class MigrationTest {

    @Container
    @ServiceConnection   // 띄운 DB 주소를 Spring Boot에 자동으로 연결
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:<버전>");

    @Test
    void 빈_DB에_모든_마이그레이션이_적용된다() {
        // 서버가 뜨는 것만으로 검사 완료:
        // Flyway가 V1부터 적용하고, ddl-auto=validate가 JPA 클래스와 표를 대조합니다.
    }
}
```

- 필요한 테스트 의존성: `org.springframework.boot:spring-boot-testcontainers`, `org.testcontainers:testcontainers-junit-jupiter`, `org.testcontainers:testcontainers-postgresql`
- Testcontainers 1.x를 쓴다면 클래스가 `org.testcontainers.containers.PostgreSQLContainer<?>`이고, 의존성 이름도 `junit-jupiter`, `postgresql`입니다. (위 예시는 2.x 기준)

**② develop에 들어간 파일을 수정·삭제·이름 변경하면 실패**

```bash
# PR 브랜치가 develop에서 갈라진 시점 이후에 바뀐 마이그레이션 파일 중
# 수정(M)·삭제(D)·이름 변경(R)된 것을 찾습니다. 새로 추가(A)된 파일은 통과합니다.
git fetch origin develop
changed=$(git diff --name-only --diff-filter=MDR origin/develop...HEAD -- \
  'services/*/src/main/resources/db/migration/V*.sql' \
  'services/*/migrations/V*.sql')

if [ -n "$changed" ]; then
  echo "develop에 이미 들어간 마이그레이션 파일이 바뀌었습니다:"
  echo "$changed"
  exit 1
fi
```

- `origin/develop...HEAD`(점 3개)는 "갈라진 시점부터 이 브랜치에서 바뀐 것"만 비교합니다.
- GitHub Actions에서는 `actions/checkout`에 `fetch-depth: 0`을 줘야 합니다. 기본값(최근 커밋 1개만 받음)으로는 갈라진 시점을 찾지 못해 오류가 납니다.

---

## 4. 사용

### 4-1. 파일 이름 규칙

예: `V3__add_memo_to_cards.sql`

| 부분 | 규칙 |
|---|---|
| `V` | **대문자** V로 시작. 소문자 `v`는 마이그레이션으로 인식하지 않음 |
| `3` | 번호. 마지막 번호에 1을 더함 |
| `__` | **밑줄 두 개** |
| `add_memo_to_cards` | 무엇을 하는지. 영어 소문자와 밑줄로 씀. 기록 표에는 밑줄이 공백으로 바뀌어 `add memo to cards`로 저장됨 |
| `.sql` | 확장자 |

- **번호는 숫자로 비교합니다.** `V10`은 `V9` 다음입니다. `V09`처럼 앞에 0을 붙일 필요가 없습니다.
- **밑줄이 하나면 규칙 위반입니다.** Flyway는 번호 안의 밑줄을 점으로 읽습니다. 예를 들어 `V1_1__x.sql`은 1.1번입니다. 그래서 `V3_add_memo.sql`은 번호를 `3.add.memo`로 읽게 되고, 숫자가 아니므로 잘못된 이름이 됩니다.
  - 기본 설정에서는 이런 파일을 **오류 없이 건너뜁니다.** 로그에 `1 SQL migrations were detected but not run because they did not follow the filename convention.`만 남습니다.
  - 그래서 이 프로젝트는 이름이 틀리면 오류로 멈추게 설정합니다. ([3장](#3-설치설정))
  - 이 설정에서는 마이그레이션 폴더에 다른 SQL 파일(예: `seed.sql`)이 있어도 멈춥니다. 마이그레이션 파일만 둡니다.
- **번호는 서비스마다 따로 셉니다.** 서비스마다 DB가 따로라서, analysis의 V3와 market-data의 V3는 서로 상관없습니다.

### 4-2. 파일 위치

| 서비스 | 파일 위치 |
|---|---|
| Java (auth, analysis) | `services/<서비스>/src/main/resources/db/migration/` (Spring Boot 기본 위치) |
| Go (market-data, trend-data, insight) | `services/<서비스>/migrations/` |

### 4-3. 파일 하나에는 관련된 변경 하나만

- 함께 의미가 있는 변경은 한 파일에 넣습니다. 예: 표 하나를 만드는 것과 그 표의 인덱스
- 서로 상관없는 변경은 파일을 나눕니다.
- 그래야 문제가 생겼을 때 어느 변경이 원인인지 바로 보입니다.

```sql
-- V3__add_memo_to_cards.sql
ALTER TABLE cards ADD COLUMN memo TEXT;   -- NULL을 허용하므로 이전 버전 코드도 그대로 동작
```

### 4-4. 작업 순서

| 단계 | 할 일 | 이 시점의 파일 |
|---|---|---|
| 1. 파일 추가 | 마지막 번호 + 1로 새 파일을 만듭니다. | 수정 가능 |
| 2. 로컬 확인 | 서버를 켜면 Flyway가 로컬 DB에 새 파일을 적용합니다. ([5장](#5-결과-확인)에서 확인) | 수정 가능 |
| 3. 잘못 썼다면 | 아직 develop 전이므로 파일을 고쳐도 됩니다. 로컬 DB를 지우고 다시 만들면 V1부터 다시 적용됩니다. (아래 방법) | 수정 가능 |
| 4. PR | CI가 두 가지를 검사합니다. ① 빈 DB에 V1부터 전부 적용 ② 기존 파일을 건드리지 않았는지 | 수정 가능 |
| 5. develop 병합 | **이 순간부터 파일은 고정입니다.** | **수정 금지** |
| 6. 운영 배포 | Java 서비스는 서버가 켜질 때, Go 서비스는 서버가 켜지기 직전에 Flyway가 새 번호만 적용합니다. | 수정 금지 |

**로컬 DB를 지우고 다시 만드는 방법** (로컬 환경에 따라 다름. **로컬 DB에서만** 실행)

`clean-disabled: true` 설정 때문에 Flyway의 `clean`은 로컬에서도 막혀 있습니다. 그래서 DB 쪽에서 지웁니다.

```sql
-- PostgreSQL: public 스키마를 통째로 지우고 다시 만듦 (기록 표도 함께 지워짐)
DROP SCHEMA public CASCADE;
CREATE SCHEMA public;

-- MySQL: DB를 통째로 지우고 다시 만듦
DROP DATABASE <DB 이름>;
CREATE DATABASE <DB 이름>;
```

로컬 DB를 Docker Compose로 띄웠다면 컨테이너와 데이터 볼륨을 지워도 됩니다. `docker compose down -v`는 그 Compose 파일의 **모든** 볼륨을 지우므로, 다른 서비스의 로컬 데이터가 함께 있다면 주의하세요.

### 4-5. 상황별 대처

| 상황 | 할 일 |
|---|---|
| 표·칸·인덱스를 새로 만들어야 함 | 새 번호 파일을 추가합니다. |
| develop에 들어간 파일에 실수가 있음 | 그 파일은 그대로 두고, 바로잡는 내용을 새 번호 파일로 추가합니다. |
| 실수로 develop의 파일을 고침 | develop에 있는 원본으로 덮어써 되돌리고, 고칠 내용은 새 번호 파일로 추가합니다. 이런 PR은 CI가 병합을 막습니다. |
| PR 전, 내 로컬 DB에만 적용한 파일 | 파일을 고치고, 로컬 DB를 지운 뒤 다시 만듭니다. |
| 다른 사람이 같은 번호를 먼저 병합함 (예: 둘 다 V4를 만듦) | 아직 병합 전인 쪽이 번호를 마지막 + 1로 바꿉니다. 그대로 두면 `Found more than one migration with version 4` 오류가 납니다. **예방**: 병합 직전에 브랜치를 develop 최신으로 맞추고 CI를 다시 통과시킵니다. (GitHub 기준 "Require branches to be up to date before merging" 설정) |
| 칸 삭제·이름 변경처럼 이전 버전 코드가 깨지는 변경 | 배포를 여러 번으로 나눕니다. ([4-6](#4-6-이전-버전-코드가-깨지는-변경)) |
| 운영 배포 때 Flyway 오류 | 새 버전은 켜지지 않고 이전 버전이 계속 돌아갑니다. 원인을 고친 새 버전을 다시 배포합니다. 쿠버네티스는 자동으로 되돌리지 않고 재시도만 하므로, 필요하면 `kubectl rollout undo deployment/<이름>`으로 직접 되돌립니다. |
| 운영 배포 때 Flyway 오류 (MySQL) | 아래 주의 참고 |

> **DB 종류에 따라 실패 후 상태가 다릅니다**
> - **PostgreSQL**: 구조 변경도 트랜잭션(전부 되거나 전부 안 되는 묶음)으로 처리됩니다. 실패하면 그 파일의 변경이 모두 취소되고 기록도 남지 않습니다. 고친 새 버전을 배포하면 됩니다.
> - **MySQL**: 구조 변경이 트랜잭션으로 묶이지 않습니다. 파일 중간까지만 적용된 채 기록 표에 "실패"가 남을 수 있습니다. 이후 배포는 `Detected failed migration to version …` 오류로 멈춥니다. 이때는 반쯤 적용된 변경을 직접 정리한 뒤 `repair`로 실패 기록을 지워야 합니다. 운영 DB 작업이므로 반드시 원인을 확인하고 팀과 함께 진행합니다.

> **되돌리기 파일은 쓰지 않습니다.** Flyway에는 적용을 취소하는 `U` 파일 기능이 있지만 유료판(Teams 이상) 전용입니다. 이 프로젝트는 항상 **바로잡는 새 파일을 추가하는 방식**으로만 고칩니다.

### 4-6. 이전 버전 코드가 깨지는 변경

배포 중에는 **이전 버전과 새 버전 서버가 같은 DB를 동시에 씁니다.** 배포가 실패해 이전 버전으로 돌아가도, 이미 적용된 새 구조 위에서 이전 버전 코드가 돌아갑니다. 그래서 마이그레이션은 **바로 이전 버전 코드에서도 동작해야** 합니다.

| 안전한 변경 | 이전 버전 코드를 깨는 변경 |
|---|---|
| 새 표 추가 | 표·칸 삭제 |
| NULL을 허용하는 칸 추가 | 표·칸 이름 변경 |
| 기본값이 있는 칸 추가 | 칸 타입 변경 |
| 인덱스 추가 | 기존 칸에 NOT NULL 추가 |

깨는 변경은 배포를 나눕니다.

**칸 삭제: 배포 2번**

1. 코드가 그 칸을 쓰지 않도록 바꿔 배포합니다. JPA 클래스에서도 필드를 지웁니다. 표에 남은 칸은 `ddl-auto=validate` 검사에 걸리지 않습니다.
   - 그 칸이 `NOT NULL`이고 기본값이 없다면, 새 코드가 값을 안 넣어 저장이 실패합니다. 이 배포에 "NULL 허용으로 바꾸는 파일"도 함께 넣습니다.
2. 다음 배포에서 칸을 삭제하는 파일을 추가합니다.

**칸 이름 변경: 새 칸으로 옮긴 뒤, 옛 칸은 삭제 절차대로**

이름 변경은 "새 칸 추가 → 옮기기 → 옛 칸 삭제"로 나눕니다. 각 단계는 **바로 이전 단계의 서버가 함께 돌아가도** 문제가 없어야 합니다.

| 배포 | 마이그레이션 파일 | 코드가 쓰는 칸 | 코드가 읽는 칸 |
|---|---|---|---|
| 1 | 새 칸 추가 | 옛 칸 + 새 칸 | 옛 칸 |
| 2 | 옛 칸 데이터를 새 칸으로 복사 | 옛 칸 + 새 칸 | **새 칸** |
| 3 | (없음) | **새 칸만** | 새 칸 |
| 4 | 옛 칸 삭제 | 새 칸 | 새 칸 |

- 2번 배포의 복사는 모든 서버가 이미 "두 칸에 쓰기"로 바뀐 뒤에 실행되므로 빠지는 데이터가 없습니다.
- 3번과 4번은 위의 "칸 삭제 2번"과 같은 절차입니다.
- 배포 중 몇 분간 옛 값이 보여도 괜찮은 데이터라면, 팀 판단으로 단계를 줄일 수 있습니다.

![칸 이름 변경은 배포 4번으로](assets/flyway-rename.svg)

### 4-7. 하면 안 되는 것

![적용된 파일을 고치면 생기는 일](assets/flyway-checksum.svg)

| 하면 안 되는 것 | 이유 |
|---|---|
| develop에 들어간 파일을 수정·삭제하거나 이름 바꾸기 | 이미 적용된 DB의 지문·기록과 맞지 않아 다음 배포에서 Flyway가 멈춥니다. |
| 마지막 번호보다 작은 번호로 새 파일 추가 | 기본 설정(`outOfOrder=false`)에서는 이미 지나간 번호로 보고 오류가 납니다. |
| 운영 DB에 직접 SQL을 실행해 구조 바꾸기 | 기록 표와 실제 구조가 어긋납니다. 다음 배포의 마이그레이션이 "이미 있는 칸"이나 "없는 칸" 때문에 실패할 수 있습니다. |
| 운영에서 `clean` 쓰기 | 설정한 스키마의 모든 표와 데이터를 지웁니다. |
| 지문 오류를 없애려고 `repair` 쓰기 | `repair`는 기록 표를 지금 파일에 맞춰 고칩니다. 지문을 새로 덮어쓰고, 실패 기록을 지우고, 사라진 파일을 "삭제됨"으로 표시합니다. 파일이 바뀌었다는 경고만 지울 뿐, 실제 DB 구조는 바꾸지 않습니다. (MySQL 실패 정리는 [4-5](#4-5-상황별-대처)의 예외) |
| JPA가 표를 알아서 고치게 두기 (`ddl-auto=update`) | 기록 없이 구조가 바뀌고, 삭제·이름 변경은 하지 않아 Flyway와 어긋납니다. |

---

## 5. 결과 확인

### 서버 로그

| 상황 | 로그 |
|---|---|
| 새 파일 적용 성공 | `Successfully applied 1 migration to schema "public", now at version v3 (execution time 00:00.015s)` |
| 적용할 파일 없음 | `Schema "public" is up to date. No migration necessary.` |
| 이름이 틀린 파일을 건너뜀 (기본 설정일 때) | `1 SQL migrations were detected but not run because they did not follow the filename convention.` |

- Java 서비스: 서버 시작 로그에서 확인합니다.
- Go 서비스: init container의 로그를 봅니다.

```bash
kubectl logs <파드 이름> -c flyway    # -c: 파드 안의 컨테이너 이름 (3-2의 예시에서는 flyway)
```

### 기록 표 직접 보기

```sql
SELECT installed_rank, version, description, checksum, installed_on, success
FROM flyway_schema_history
ORDER BY installed_rank;
```

| 칸 | 뜻 |
|---|---|
| `installed_rank` | 적용된 순서 |
| `version` / `description` | 파일 이름의 번호 / 설명 |
| `checksum` | 적용 당시 파일의 지문 |
| `success` | 성공 여부. MySQL에서 실패하면 `false`로 남을 수 있음 |

### Flyway `info` 명령으로 상태 보기

DB에 연결해 파일과 기록을 비교한 표를 보여 줍니다. DB를 바꾸지 않으므로 안전합니다.

```bash
# 저장소 최상위 폴더에서 실행. <...>는 실제 값으로 바꿈
docker run --rm \
  -v "$(pwd)/services/<서비스>/migrations:/flyway/sql" \
  flyway/flyway:<Flyway 버전> \
  -url="jdbc:postgresql://host.docker.internal:5432/<DB 이름>" \
  -user=<사용자> -password=<비밀번호> \
  info
```

- `-v <내 폴더>:/flyway/sql`: 내 컴퓨터의 마이그레이션 폴더를 컨테이너의 `/flyway/sql`에 연결합니다.
- `host.docker.internal`: 컨테이너 안에서 내 컴퓨터(macOS·Windows의 Docker Desktop)를 가리키는 주소입니다. Linux에서는 `--add-host=host.docker.internal:host-gateway`를 추가해야 합니다.
- Java 서비스라면 폴더를 `services/<서비스>/src/main/resources/db/migration`으로 바꿉니다.
- 명령 끝의 `info`를 `migrate`로 바꾸면 실제로 적용하고, `validate`로 바꾸면 검사만 합니다.

`State` 칸의 뜻:

| State | 뜻 |
|---|---|
| `Success` | 적용됨 |
| `Pending` | 아직 적용 안 됨. 다음 `migrate`에서 적용됨 |
| `Failed` | 적용 중 실패 (MySQL 등) |
| `Ignored` | 마지막 번호보다 작은 번호라 건너뜀. 기본 설정에서는 오류가 남 |
| `Missing` | 기록에는 있는데 파일이 없음 (삭제·이름 변경) |
| `Future` | DB가 파일보다 앞선 번호까지 적용됨. 이전 버전으로 되돌렸을 때 생기며, 기본 설정에서는 오류 없이 넘어감 |

> 이전 버전으로 되돌려도 서버가 켜지는 이유가 `Future`입니다. 이전 버전 코드는 새 파일을 모르지만, Flyway는 기본 설정에서 "DB가 더 앞서 있는 상태"를 문제 삼지 않습니다.

---

## 6. 자주 나는 오류

오류 메시지는 보통 `Validate failed: Migrations have failed validation` 다음 줄에 구체적인 원인이 나옵니다.

| 오류 메시지 (핵심 부분) | 원인 | 해결 |
|---|---|---|
| `Migration checksum mismatch for migration version 3` | 이미 적용된 V3 파일의 내용이 바뀜 | develop의 원본으로 되돌리고, 고칠 내용은 새 번호 파일로 추가. 로컬이면 로컬 DB를 지우고 다시 적용 |
| `Migration description mismatch for migration version 3` | 이미 적용된 파일의 설명 부분(이름)이 바뀜 | 원래 이름으로 되돌리기 |
| `Detected applied migration not resolved locally: 3` | 이미 적용된 파일이 삭제되거나 번호·위치가 바뀜 | 파일을 원래대로 복구 |
| `Detected resolved migration not applied to database: 4` (안내에 `outOfOrder` 언급) | DB에 이미 적용된 마지막 번호보다 작은 번호의 새 파일. 예: 다른 브랜치의 V5가 먼저 적용된 뒤 V4가 들어옴 | develop 전이라면 번호를 마지막 + 1로 변경. 이미 develop에 들어갔다면 혼자 고치지 말고 팀과 대응을 정함 |
| `Found more than one migration with version 4` | 같은 번호의 파일이 둘 | 늦게 병합하는 쪽이 번호를 올림 |
| `Invalid SQL filenames found:` → `Invalid versioned migration name format: V3_add_memo.sql (could not recognise version number 3_add_memo)` | 이름 규칙 위반 (밑줄 하나) | `V3__add_memo.sql`처럼 밑줄 두 개로 |
| `Unrecognised migration name format: seed.sql` | 마이그레이션 폴더에 규칙 밖의 SQL 파일이 있음 | 마이그레이션 폴더 밖으로 옮기기 |
| `Unsupported Database: PostgreSQL …` | Flyway 10 이상에서 DB 모듈이 빠짐 | `flyway-database-postgresql`(MySQL은 `flyway-mysql`) 의존성 추가 |
| `Detected failed migration to version 3 (…)` | 이전 적용이 중간에 실패해 기록에 실패가 남음 (MySQL 등) | 반쯤 적용된 변경을 정리한 뒤 `repair`. [4-5](#4-5-상황별-대처) 참고 |
| `Schema-validation: missing column [memo] in table [cards]` | JPA 클래스에는 칸이 있는데 DB에는 없음 (`ddl-auto=validate`가 찾아냄) | 그 칸을 추가하는 마이그레이션 파일을 만들기 |
| 새 파일을 넣었는데 적용이 안 되고 오류도 없음 | 이름 규칙 위반을 기본 설정이 건너뜀, 또는 파일 위치가 틀림 | `validate-migration-naming: true` 설정 확인, 파일 위치 확인 |

---

## 7. 참고 자료

| 문서 | 내용 |
|---|---|
| [Flyway 문서: validateMigrationNaming](https://documentation.red-gate.com/fd/reference/configuration/flyway-namespace/flyway-validate-migration-naming-setting) | 이름 검사 설정 |
| [Flyway 문서: repair](https://documentation.red-gate.com/fd/repair-277578892.html) | `repair`가 하는 일 |
| [Flyway 설정 목록](https://documentation.red-gate.com/fd/flyway-settings-212140986.html) | 모든 설정과 기본값 |
| [Flyway 소스 코드 (GitHub)](https://github.com/flyway/flyway) | 이 문서의 기본값·오류 메시지·지문 계산을 13.10 소스로 확인 |
| [Flyway Docker 이미지 (GitHub)](https://github.com/flyway/flyway-docker) | `/flyway/sql` 폴더 구조, `flyway/flyway`와 `redgate/flyway`의 차이 |
| [Spring Boot: Flyway 실행](https://docs.spring.io/spring-boot/how-to/data-initialization.html) | 의존성, 기본 파일 위치 |
| [Spring Boot: 쿠버네티스 준비 확인](https://docs.spring.io/spring-boot/reference/actuator/endpoints.html) | `/actuator/health/readiness` |
| [Kubernetes: Deployment](https://kubernetes.io/docs/concepts/workloads/controllers/deployment/) | 배포 중 먼저 끌 수 있는 비율(25%), 재시도와 되돌리기 |
| [Kubernetes: Init Containers](https://kubernetes.io/docs/concepts/workloads/pods/init-containers/) | 앱보다 먼저 성공해야 하는 컨테이너 |
