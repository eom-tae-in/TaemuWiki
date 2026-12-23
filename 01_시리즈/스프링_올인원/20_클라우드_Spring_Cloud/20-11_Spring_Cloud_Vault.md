---
id: "20-11"
title: "시크릿 관리: Spring Cloud Vault"
part: "20 Spring Cloud와 마이크로서비스"
track: "클라우드"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Cloud 2026.0 (Vault 5.1) · Spring Vault 4.1 · Spring Boot 4.2 (예제는 5.1.1 · 4.1.2 · Boot 4.2.1 · Vault 2.2 · PostgreSQL 16에서 실행 확인)"
tags: [spring, spring/cloud]
---

# 20-11. 시크릿 관리: Spring Cloud Vault

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: DB 비밀번호를 코드·설정 파일에 두지 않으려면?
>
> 이 장을 마치면,
> - 비밀번호가 새는 길 여섯 곳을 짚고 하나씩 막을 수 있어요
> - Vault에서 값을 받아 쓰고, **Vault가 죽었을 때** 앱이 어떻게 뜨는지 알아요
> - 몇 시간마다 저절로 바뀌는 DB 계정을 **끊김 없이** 쓰게 만들 수 있어요
> - 우리 팀에 Vault가 필요한지, 클라우드 서비스로 충분한지 판단해요
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[05-07_외부_설정과_우선순위|05-07 외부 설정]], [[20-03_Spring_Cloud_Config|20-03 Spring Cloud Config]], [[08-01_JDBC와_커넥션_풀|08-01 커넥션 풀]] · 📌 기준 Spring Cloud 2026.0 · Boot 4.2 (확인 2026-12-23)

> **한 줄 요약**: 비밀은 **어디에 두느냐**보다 **얼마나 오래 사느냐**가 중요해요. 영원히 사는 비밀번호는 언젠가 새고, 한 시간 사는 비밀번호는 새도 곧 쓸모가 없어져요.

🗺 **지금 어디쯤?** `클라우드` › `20 Spring Cloud와 마이크로서비스` › **시크릿 관리** — [[20-03_Spring_Cloud_Config|20-03]]에서 설정을 한곳에 모았어요. 그중 **남이 보면 안 되는 것**은 따로 다뤄야 해요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 | 카페로 치면 |
|---|---|---|
| **시크릿** | 새면 사고가 나는 값. 비밀번호, API 키, 인증서 | 금고 번호 |
| **Vault** | 시크릿을 보관하고 빌려주는 서버 | 열쇠 관리실 |
| **임대(lease)** | 이 값을 언제까지 써도 되는지 | "오후 6시까지 반납" |
| **동적 시크릿** | 달라고 할 때 새로 만들어 주는 계정 | 하루짜리 방문증 |
| **회전(rotation)** | 비밀을 주기적으로 바꾸기 | 자물쇠 번호 바꾸기 |
| **시크릿 제로** | Vault에 들어갈 때 쓰는 첫 비밀 | 관리실에 보여 줄 신분증 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

```yaml
spring.datasource.password: cafe1234!      # application-prod.yml, Git에 커밋됨
```

- 퇴사한 사람의 노트북에도 이 저장소가 있어요. 파일에서 지워도 **Git 기록에는 남아요**.
- 비밀번호를 바꾸려면 서비스 일곱 개를 동시에 배포해야 해요. 그래서 3년째 못 바꿨어요.
- 누가 언제 이 비밀번호를 썼는지 아무도 몰라요.

"그럼 환경 변수에 넣자"가 다음 단계인데, 그것도 이래요.

```text
$ docker inspect my-app --format '{{json .Config.Env}}'
["DB_PASSWORD=cafe1234!", …]                       ← 도커를 쓸 수 있는 누구나
```

| 새는 길 | 막는 법 |
|---|---|
| Git 기록 | 커밋 전에 검사하는 도구, **이미 샜으면 지우지 말고 바꾸기** |
| 환경 변수(`docker inspect`, 오류 보고서) | 파일로 넘기기, 시크릿 저장소 |
| 로그(설정 객체를 통째로 찍음) | `toString`에서 빼기 |
| `/actuator/env`, `/actuator/heapdump` | 노출 안 하기([[16-01_Actuator\|16-01]]) |
| 컨테이너 이미지 안의 파일 | 이미지에 넣지 않기 |
| 메신저로 "비번 뭐예요?" | 사람이 알 필요 없게 만들기 |

마지막 줄이 이 장의 목표예요. **아무도 모르는 비밀번호는 아무도 못 흘려요.**

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 창고 열쇠를 직원 수만큼 복사해 나눠 주면(고정 비밀번호) 하나만 잃어버려도 자물쇠를 바꿔야 해요. 대신 **열쇠 관리실**을 둬요. 신분증을 보여 주면 "오늘 저녁까지"인 카드키를 그 자리에서 만들어 줘요. 누가 언제 받았는지 적히고, 저녁이 되면 카드키는 저절로 죽어요.
>
> **비유와 실제가 다른 점**: 카드키가 죽을 때 직원은 새것을 받으러 갈 줄 알아요. 하지만 커넥션 풀은 **몰라요**. 옛 카드키로 계속 문을 두드리다 장애가 나요. 새 카드키를 풀에 쥐여 주는 코드가 필요해요(5.4).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 Vault가 하는 네 가지 일

| 일 | 이름 | 예 |
|---|---|---|
| 값을 보관 | KV 엔진 | 결제사 API 키 |
| 계정을 **그때그때 만들어 줌** | database 엔진 | PostgreSQL 하루짜리 계정 |
| 대신 암호화해 줌 | transit 엔진 | 카드 번호 암호화. 열쇠는 Vault 밖으로 안 나감 |
| 인증서를 발급 | PKI 엔진 | 서비스 사이의 TLS |

### 4.2 앱이 값을 받는 순서

```mermaid
sequenceDiagram
  participant A as 앱
  participant V as Vault
  participant D as PostgreSQL
  A->>V: ① 신분증 (쿠버네티스 토큰, AppRole …)
  V-->>A: 토큰
  A->>V: ② secret/order 읽기
  V-->>A: 결제사 키
  A->>V: ③ database/creds/order
  V->>D: CREATE ROLE "v-token-order-…"
  V-->>A: 계정 + 임대 1시간
  A->>V: ④ 임대 연장 (max_ttl 까지만)
  Note over V,D: 끝나면 DROP ROLE
```

### 4.3 닭과 달걀: 첫 비밀은 어디서?

Vault에 들어가려면 또 비밀이 필요해요. 이걸 **시크릿 제로**라고 해요. 좋은 답은 "비밀 대신 **신원**"이에요.

| 방법 | 신원의 근거 | 어디서 |
|---|---|---|
| **KUBERNETES** | 쿠버네티스가 파드에 넣어 준 서비스 계정 토큰 | 쿠버네티스 |
| **AWS_IAM · GCP_IAM** 등 | 서버에 붙은 클라우드 역할 | 클라우드 |
| **APPROLE** | role-id + secret-id | 그 밖의 서버. secret-id를 짧게 |
| **TOKEN** | 고정 토큰 | **로컬 개발만** |

앞의 둘은 사람이 만들거나 옮기는 비밀이 하나도 없어요.

---

## 5. 🟡 코드로 보기

### 5.1 값 받아 쓰기 (실행 확인)

```bash
vault kv put secret/application  cafe.shared=모두
vault kv put secret/order        cafe.message=공통  pg.key=sk_live_123
vault kv put secret/order/prod   cafe.message=운영
```

```yaml
spring:
  application.name: order
  config.import: "vault://"
  cloud.vault:
    uri: https://vault.internal:8200
    authentication: KUBERNETES
    kubernetes.role: order
    fail-fast: true                        # 꼭 켜세요. 이유는 5.2
```

```text
cafe.message = 운영      cafe.shared = 모두      pg.key = sk_live_123
읽은 순서: [secret/order/prod, secret/order, secret/application/prod, secret/application]
```

앞에 있는 것이 이겨요. 코드는 그냥 `@Value`나 `@ConfigurationProperties`예요. Vault를 쓰는지 몰라요.

### 5.2 Vault가 죽었을 때 (실행 확인)

| 상황 | `fail-fast: false` (기본값) | `fail-fast: true` |
|---|---|---|
| Vault에 연결이 안 됨 | **앱이 떠요.** `pg.key = null` | 안 떠요 |
| 토큰이 틀림(403) | **앱이 떠요.** `pg.key = null` | 안 떠요 |

`optional:`을 붙이지 않아도 이래요. 흔적은 `INFO` 한 줄뿐이에요.

```text
INFO … LeaseAwareVaultPropertySource : Vault location [secret/order] not resolvable: …
```

`null`인 채로 떠서 첫 결제가 실패하는 것보다 **안 뜨는 게 나아요**. 무중단 배포라면 안 뜬 새 버전은 손님을 안 받고 옛 버전이 계속 일하거든요([[22-07_무중단_배포|22-07]]).

### 5.3 하루짜리 DB 계정 (실행 확인)

```bash
vault write database/roles/order db_name=cafe default_ttl=1h max_ttl=24h \
  creation_statements="CREATE ROLE \"{{name}}\" WITH LOGIN PASSWORD '{{password}}' VALID UNTIL '{{expiration}}'; GRANT …"
```

```yaml
spring.cloud.vault.database: { enabled: true, role: order }
# spring.datasource.username / password 는 적지 않아요. Vault가 채워요
```

앱이 뜨면 `v-token-order-LFOXumBC…` 같은 계정으로 접속해요. 서버마다 계정이 달라서 **어느 서버가 무슨 쿼리를 했는지** DB 로그로 바로 알 수 있는 것도 덤이에요.

그런데 이대로 운영에 내면 **24시간 뒤에 장애가 나요**. 수명을 줄여서(기본 8초, 최대 20초) 지켜봤어요.

```text
  6.3초  v-token-order-LFOXumBC… 로 접속
  7~20초  📎 임대 연장, 연장, 연장 …
 21.1초  📎 SecretLeaseExpiredEvent           ← max_ttl. 더는 연장이 안 됨
 22.3초  ✗ ERROR: invalid role OID
 25.3초  ✗ FATAL: role "v-token-order-LFOXumBC…" does not exist    ← 그 뒤로 계속
```

공식 문서에도 경고로 적혀 있어요. Spring Cloud Vault는 최대 수명이 끝났을 때 **새 계정을 받아 `DataSource`에 넣어 주지 않아요**.

### 5.4 끊김 없이 갈아 끼우기: `ManagedSecret` (실행 확인)

Spring Vault 4.1에 이 일을 위한 부품이 생겼어요.

```java
@Bean
ManagedSecret databaseCredentials(HikariDataSource dataSource) {
    return ManagedSecret.rotating("database/creds/order", secrets ->
        secrets.as(UsernamePassword::from).applyTo((username, password) -> {
            var config = dataSource.getHikariConfigMXBean();
            config.setUsername(username);
            config.setPassword(password.toString());
            if (dataSource.isRunning()) {
                dataSource.getHikariPoolMXBean().softEvictConnections();   // 쓰던 것은 반납될 때 닫기
            }
        }));
}
```

```text
  6.0초  v-token-order-Bh7otBmO… 로 접속
 24.7초  📎 SecretLeaseRotatedEvent
 26.1초  v-token-order-rtuRfWJs… 로 접속           ← 실패 0번
 43.7초  📎 SecretLeaseRotatedEvent
 44.1초  v-token-order-rhTA2BG4… 로 접속
```

처음 받을 때도, 바뀔 때도 같은 코드가 불려요. `spring.cloud.vault.database.enabled`는 **끄고** 이것만 써요. 둘 다 켜면 계정을 두 개 받아요.

> [!example] 🧪 직접 해보기
> `softEvictConnections()`를 빼고 해 보세요. 언제부터 실패하나요? HikariCP의 `maxLifetime`(기본 30분)이 `max_ttl`보다 길 때와 짧을 때를 비교해 보세요.

### 5.5 암호화를 맡기기 (실행 확인)

```java
VaultTransitOperations transit = vaultTemplate.opsForTransit();
String cipher = transit.encrypt("card", "4111-1111");     // vault:v1:JUtbu/gV…
transit.rotate("card");                                    // 열쇠를 바꿔도
transit.decrypt("card", cipher);                           // 옛 암호문이 풀려요
transit.rewrap("card", cipher);                            // vault:v2:… 원문을 보지 않고 새 열쇠로
```

암호문 앞의 `v1`, `v2`가 열쇠 번호예요. DB가 통째로 새도 열쇠는 거기 없어요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Vault를 쓰면 안전하다"
> **왜 그렇게 생각하기 쉬울까?** 보안 제품이니까요.
> ✅ **사실**: 값을 받은 뒤에는 앱의 메모리에 평범하게 있어요. 힙 덤프, 로그, `/actuator`로 새는 건 똑같아요. Vault가 줄여 주는 건 **퍼진 복사본의 수**와 **비밀의 수명**이에요.

> [!failure] ❌ 오해 2: "쿠버네티스 Secret은 암호화되어 있다"
> **왜 그렇게 생각하기 쉬울까?** 값이 알아볼 수 없는 글자로 보여요.
> ✅ **사실**: Base64는 암호화가 아니라 **표기법**이에요. 저장할 때 암호화하려면 따로 설정해야 하고, 읽을 권한(RBAC)을 좁히는 게 먼저예요. 그래도 Git에 넣는 것보다는 훨씬 나아요. 작은 팀이라면 이걸로 시작해도 돼요.

> [!failure] ❌ 오해 3: "Config Server의 `{cipher}`면 충분하다"
> **왜 그렇게 생각하기 쉬울까?** Git에 암호문만 있으니까요([[20-03_Spring_Cloud_Config|20-03]]).
> ✅ **사실**: 작은 규모에서는 괜찮은 선택이에요. 다만 비밀번호 자체는 여전히 **고정**이고, 누가 읽었는지 안 남고, 푸는 열쇠를 지키는 문제가 남아요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 정확히 하루 뒤에 죽는 서비스
> **증상**: 배포하고 24시간 뒤, 한밤중에 `role … does not exist`로 모든 쿼리가 실패해요. 재시작하면 멀쩡해요.
> **원인**: 5.3이에요. `max_ttl`이 끝났어요.
> **해결**: `ManagedSecret`으로 갈아 끼우거나, 동적 계정 대신 **정적 역할**(계정 이름은 그대로, 비밀번호만 회전. `static-role: true`)을 써요. 그리고 스테이징의 `max_ttl`을 한 시간으로 줄여 두면 이 사고를 낮에 만나요.

> [!warning] ⚠️ 함정 2: 짧은 수명으로 시험하면 연장이 안 된다
> **증상**: 시험 삼아 `default_ttl=6s`로 했더니 `lease not found`가 나요.
> **원인**: 앱은 아무리 급해도 **10초에 한 번**(`min-renewal` 기본값)만 연장해요. 그 전에 끝나 버린 거예요(실행 확인).
> **해결**: 시험할 때는 `spring.cloud.vault.config.lifecycle.min-renewal`과 `expiry-threshold`(기본 60초)를 함께 줄여요. 운영의 임대는 몇 분보다 짧게 하지 않아요.

> [!warning] ⚠️ 함정 3: 동적 계정으로 만든 테이블이 안 지워진다
> **증상**: 임대가 끝나도 계정이 남아 있어요. Vault 로그에 `cannot be dropped because some objects depend on it`이 있어요.
> **원인**: Flyway가 그 계정으로 테이블을 만들어 **소유자**가 됐어요.
> **해결**: 스키마를 바꾸는 계정과 데이터를 읽고 쓰는 계정을 나눠요([[08-14_DB_마이그레이션|08-14]]). 앱의 동적 계정에는 `SELECT`, `INSERT`, `UPDATE`, `DELETE`만 줘요.

> [!warning] ⚠️ 함정 4: 새어 나간 키를 "지웠다"
> **증상**: 실수로 커밋한 키를 다음 커밋에서 지우고 안심했어요.
> **원인**: 기록에 남아 있고, 공개 저장소라면 몇 분 안에 자동 수집 봇이 가져가요.
> **해결**: **그 키를 못 쓰게 만드는 것**이 먼저예요. 바꾸고, 옛것을 폐기하고, 사용 기록을 확인해요. 기록에서 지우는 건 그다음이에요.

### 무엇을 고를까

| 상황 | 추천 |
|---|---|
| 서비스 한두 개, 쿠버네티스 | Kubernetes Secret + RBAC |
| AWS만 사용 | **AWS Secrets Manager**. `spring.config.import: aws-secretsmanager:/secrets/db` (Spring Cloud AWS). RDS 비밀번호 회전도 해 줘요 |
| GCP만 사용 | **Secret Manager**. `${sm@db-password}` (Spring Cloud GCP) |
| 여러 클라우드, 회사 안 서버, 동적 계정이나 PKI가 필요 | Vault |

클라우드 서비스를 쓰면 DB 비밀번호조차 없앨 수도 있어요. RDS나 Cloud SQL의 **IAM 인증**은 서버의 역할로 바로 접속해요. 가장 좋은 비밀은 **없는 비밀**이에요. Vault는 강력하지만 "모든 서비스가 뜨려면 필요한 서버"를 하나 직접 운영한다는 뜻이기도 해요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 언제 연장할까 (펼치기)
> `SecretLeaseContainer`가 임대마다 타이머를 하나씩 걸어요.
> ```java
> private Duration minRenewal = Duration.ofSeconds(10);
> private Duration expiryThreshold = Duration.ofSeconds(60);
> ```
> "끝나기 60초 전에, 단 10초보다 자주는 말고"예요. 5.3의 기록에서 뒤로 갈수록 연장 간격이 짧아지는 게 보여요(7, 12, 17, 19, 20초). `max_ttl`이 가까워지면 Vault가 **점점 짧은 임대**를 주기 때문이에요.
>
> 📁 `spring-vault-core/.../core/lease/SecretLeaseContainer.java`

> [!info]- 🔬 소스 코드로 확인 2 — `ManagedSecret`이 듣는 것 (펼치기)
> ```java
> public void onLeaseEvent(SecretLeaseEvent leaseEvent) {
>     if (leaseEvent instanceof SecretLeaseCreatedEvent created) {
>         secretsConsumer.accept(new SimpleSecretAccessor(created.getSecrets()));
> ```
> 회전 이벤트(`SecretLeaseRotatedEvent`)가 생성 이벤트의 하위 타입이라 처음과 회전을 한 코드로 받아요. 빈으로 등록만 하면 Spring Cloud Vault의 `SecretRegistrarAutoConfiguration`이 찾아서 연결해 줘요. 4.1 이전에는 이 리스너를 손으로 썼어요.
>
> 📁 `spring-vault-core/.../core/lease/ManagedSecret.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 어떻게 바뀌어 왔나
> | 시기 | 바뀐 것 |
> |---|---|
> | 2015 | HashiCorp Vault 공개 |
> | 2016~2017 | Spring Vault와 Spring Cloud Vault 첫 정식 버전 |
> | 2020 · Boot 2.4 | `spring.config.import=vault://` 방식 |
> | 2023 | Vault가 오픈소스 라이선스에서 BSL로. 커뮤니티가 OpenBao로 갈라짐 |
> | 2026 · 2026.0 | Spring Vault 4.1의 `ManagedSecret`. 오래전 폐기된 AppId 인증 제거 |

> [!quote] 📜 설계 이야기 — "바꾸기 어렵다"가 진짜 취약점
> 옛 보안 규정은 "90일마다 비밀번호 변경"을 요구했어요. 사람이 하니 고통스러웠고, 그래서 예외가 쌓였어요. 동적 시크릿은 방향을 뒤집었어요. **매시간 바뀐다면** 바꾸는 일이 특별한 작업이 아니라 늘 도는 기계가 돼요. 자주 하는 일은 고장 나면 바로 알고, 3년에 한 번 하는 일은 그날 고장 나요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 복사본을 줄이고, 수명을 줄여요.
> - 첫 비밀은 비밀이 아니라 신원(쿠버네티스, 클라우드 역할)으로.
> - `fail-fast: true`. 기본값은 `null`로 조용히 떠요.
> - 동적 DB 계정은 `max_ttl`에 끝나요. `ManagedSecret`으로 풀에 갈아 끼워요.
> - 샌 비밀은 지우지 말고 바꿔요.
> - 🔑 **한 문장 암기**: "**가장 좋은 비밀은 없는 비밀, 그다음은 금방 죽는 비밀.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[05-07_외부_설정과_우선순위|05-07 외부 설정]], [[20-03_Spring_Cloud_Config|20-03 Spring Cloud Config]], [[08-01_JDBC와_커넥션_풀|08-01 커넥션 풀]]
- 이 장과 이어지는 개념: [[20-12_Spring_Cloud_Kubernetes|20-12 Spring Cloud Kubernetes]], [[22-01_운영_환경_설정_전략|22-01 운영 환경 설정 전략]], [[22-08_보안_운영|22-08 보안 운영]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** `max_ttl=24h`, HikariCP `maxLifetime=30분`이에요. `ManagedSecret` 없이 배포하면 24시간이 되는 순간 이미 열려 있던 연결은 어떻게 될까요?

> [!success]- 정답과 해설
> Vault가 계정을 **DROP**하는 순간부터 위험해요. 실험에서는 열려 있던 연결도 `invalid role OID` 오류를 냈어요. 권한을 확인할 계정이 사라졌으니까요. 새 연결은 `does not exist`로 실패해요. 그러니 "maxLifetime이 짧으니 괜찮겠지"는 통하지 않아요. **끝나기 전에** 갈아 끼워야 해요.

**문제 2. (설계)** 스타트업이에요. AWS에서 서비스 다섯 개, RDS 하나, 결제사 API 키 하나를 써요. 시크릿을 어떻게 둘까요?

> [!success]- 정답과 해설
> Vault는 과해요. RDS는 IAM 인증으로 비밀번호를 없애거나 Secrets Manager의 자동 회전을 써요. 결제사 키는 Secrets Manager에 두고 서비스의 IAM 역할 중 **결제 서비스에만** 읽기를 허락해요. 로컬 개발에는 진짜 키 대신 결제사의 시험용 키를 써요. 커밋을 검사하는 도구를 CI에 넣는 게 비용 대비 효과가 가장 커요.

**문제 3. (디버깅)** 새 버전을 배포한 뒤 결제만 401이 나요. 앱은 정상으로 떴고 헬스 체크도 초록이에요. 로그 맨 앞에 `Vault location [secret/order] not resolvable`이 있어요. 설명하고 두 가지를 고쳐 보세요.

> [!success]- 정답과 해설
> Vault에서 값을 못 읽었는데 `fail-fast`가 기본값 `false`라 API 키가 `null`인 채로 떴어요. 첫째, `fail-fast: true`로 배포 단계에서 멈추게 해요. 둘째, 설정 클래스에 `@NotBlank`와 `@Validated`([[05-08_ConfigurationProperties|05-08]])를 붙여 **어떤 이유로든** 비어 있으면 못 뜨게 해요. 못 읽은 원인은 새 서비스 계정에 Vault 정책이 안 붙은 것일 때가 많아요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 운영 환경의 DB 비밀번호를 어떻게 관리하나요?
> 코드와 이미지에 넣지 않고 시크릿 저장소에서 주입합니다. 애플리케이션은 쿠버네티스 서비스 계정이나 클라우드 IAM 역할로 인증해 고정된 초기 비밀을 없앱니다. 가능하면 IAM 인증이나 동적 자격 증명으로 수명을 짧게 하고, 접근 기록을 남기고, 주기적으로 회전합니다.

> [!question]- Q. 동적 시크릿의 장점과 주의점은 무엇인가요?
> 인스턴스마다 짧은 수명의 계정을 발급하므로 유출 피해가 제한되고 추적이 쉽습니다. 다만 최대 수명이 끝나면 새 자격 증명을 커넥션 풀에 반영해야 하며, 그러지 않으면 일정 시간 뒤 접속이 끊깁니다. Vault 가용성이 서비스 가용성에 영향을 주는 점도 고려해야 합니다.
> ↳ **꼬리 질문**: 풀에 어떻게 반영하나요? → 임대 회전 이벤트를 받아 풀의 사용자명과 비밀번호를 바꾸고 기존 연결을 점진적으로 닫습니다. Spring Vault 4.1의 ManagedSecret이 이를 지원합니다.

> [!question]- Q. 환경 변수로 시크릿을 전달하는 방식의 문제는 무엇인가요?
> 컨테이너 조회 명령, 자식 프로세스, 오류 보고 도구를 통해 노출되기 쉽고, 값이 바뀌어도 프로세스를 다시 시작해야 합니다. 권한을 제한한 파일 마운트나 시크릿 저장소에서 직접 읽는 방식이 더 안전합니다.

---

## ✅ 셀프 체크

- [ ] Git 기록에 비밀이 없고, 커밋할 때마다 검사한다
- [ ] 시크릿을 못 읽으면 앱이 뜨지 않는다
- [ ] 스테이징에서 `max_ttl`을 짧게 해 회전을 겪어 봤다
- [ ] 비밀이 샜을 때 무엇부터 할지 적힌 문서가 있다

## 📚 참고 자료

- [Spring Cloud Vault](https://docs.spring.io/spring-cloud-vault/reference/) (Database 절의 max_ttl 경고) · [Spring Vault](https://docs.spring.io/spring-vault/reference/) · [Spring Cloud AWS](https://docs.awspring.io/spring-cloud-aws/docs/4.2.2/reference/html/index.html)
- 소스 대조: `spring-vault-core` 4.1 — `SecretLeaseContainer`, `ManagedSecret`, `SecretRegistrar` · `spring-cloud-vault-config` 5.1.1 — `SecretRegistrarAutoConfiguration`과 설정 메타데이터
- 실행 확인: Vault 2.2 개발 모드로 KV 읽는 순서, 연결 실패와 잘못된 토큰 네 가지, AppRole 로그인, PostgreSQL 동적 계정의 만료와 `ManagedSecret` 회전, transit 암호화와 열쇠 교체, `docker inspect`의 환경 변수
- 실행하지 않은 것: 쿠버네티스 인증, 정적 역할, PKI, AWS와 GCP의 시크릿 서비스(공식 문서 기준), 함정 3의 소유자 문제

---

⬅️ 이전: [[20-10_Saga_패턴|20-10 분산 트랜잭션]] · 🗺 [[20-00_Spring_Cloud_개요|파트 지도]] · ➡️ 다음: [[20-12_Spring_Cloud_Kubernetes|20-12 Spring Cloud Kubernetes와 클라우드 네이티브]]
