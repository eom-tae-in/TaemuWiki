---
id: "20-03"
title: "Spring Cloud Config: 중앙 설정 관리"
part: "20 Spring Cloud와 마이크로서비스"
track: "클라우드"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Cloud 2026.0 (Config 5.1) · Spring Boot 4.2 (예제는 Config 5.1.1 · Boot 4.2.1 · Git · RabbitMQ 4에서 실행 확인)"
tags: [spring, spring/cloud]
---

# 20-03. Spring Cloud Config: 중앙 설정 관리

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 수십 개 서비스의 설정을 어떻게 한곳에서 관리하고 바꿀까?
>
> 이 장을 마치면,
> - Git을 저장소로 쓰는 설정 서버를 띄우고 서비스를 붙일 수 있어요
> - 로컬 설정과 중앙 설정이 겹칠 때 **누가 이기는지** 예측할 수 있어요
> - 재시작 없이 바뀌는 것과 **안 바뀌는 것**을 구별할 수 있어요
> - 설정 서버나 Git이 죽었을 때 무슨 일이 생기는지 알고 대비할 수 있어요
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[05-07_외부_설정과_우선순위|05-07 외부 설정]], [[05-08_ConfigurationProperties|05-08 @ConfigurationProperties]] · 📌 기준 Spring Cloud 2026.0 · Boot 4.2 (확인 2026-12-23)

> **한 줄 요약**: 설정 서버는 **Git에 있는 설정 파일을 HTTP로 나눠 주는 작은 서버**예요. 나눠 주기까지만 하고, 받은 앱이 새 값을 쓰게 하는 건 **따로** 해야 해요.

🗺 **지금 어디쯤?** `클라우드` › `20 Spring Cloud와 마이크로서비스` › **Config** — [[20-02_Spring_Cloud_지도|20-02]]의 부품 지도에서 첫 부품을 꺼내요. [[05-07_외부_설정과_우선순위|05-07]]에서 배운 설정 우선순위에 "원격"이라는 층이 하나 더 생겨요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 | 카페로 치면 |
|---|---|---|
| **Config Server** | 설정을 나눠 주는 서버 | 본사의 지침서 창구 |
| **Config Client** | 시작할 때 설정을 받아 가는 앱 | 아침마다 지침서를 받는 분점 |
| **백엔드(backend)** | 설정이 실제로 있는 곳. Git, DB, Vault 등 | 지침서 원본 서랍 |
| **라벨(label)** | 설정의 버전. Git이면 브랜치·태그·커밋 | "2026년 봄 판" |
| **refresh** | 앱을 끄지 않고 설정을 다시 읽는 일 | 영업 중에 지침서를 새로 받기 |
| **`@RefreshScope`** | 다시 읽으면 새로 만들어지는 빈 | 새 지침으로 다시 꾸린 자리 |
| **Bus** | 여러 앱에 "다시 읽어"를 방송 | 전 지점 안내 방송 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

서비스가 열두 개, 서버가 서른 대예요. 부가세 계산 방식이 바뀌어서 설정 한 줄을 고쳐야 해요.

- 설정이 JAR 안에 있으니 열두 번 빌드하고 서른 번 배포해요.
- 서버에 접속해 파일을 고쳤더니 두 대를 빼먹었어요. 손님마다 금액이 달라요.
- "이 값 누가 언제 바꿨어요?" 아무도 몰라요.

**해결 아이디어**: 설정을 코드처럼 **Git에** 두자. 누가 언제 왜 바꿨는지 남고, 리뷰도 하고, 되돌리기도 쉬워요. 서비스는 시작할 때 거기서 받아 가면 돼요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 본사 창구(Config Server)에 지침서가 있어요. 분점은 문을 열 때 창구에 들러 "주문 분점, 운영용"이라고 말하고 지침서를 받아 가요. 창구는 **모든 분점 공통 지침**과 **그 분점만의 지침**을 함께 줘요. 본사가 지침을 고쳐도 이미 문을 연 분점은 몰라요. 다시 받으러 오라고 해야(refresh) 하고, 분점이 많으면 방송(Bus)을 해요.
>
> **비유와 실제가 다른 점**: 사람은 새 지침서를 받으면 바로 다 그대로 하지만, 앱에서는 **값을 어떻게 받아 두었느냐에 따라** 새 값을 쓰는 곳과 옛 값을 계속 쓰는 곳이 한 앱 안에 섞여요(5.3).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 파일 이름이 곧 주소

Git 저장소에 이렇게 두면 돼요.

| 파일 | 누가 받나 |
|---|---|
| `application.yml` | 모든 서비스 |
| `order.yml` | `spring.application.name=order`인 서비스 |
| `order-prod.yml` | 그중 `prod` 프로파일로 켠 것 |

서버는 이것을 주소로 내줘요. `GET /order/prod/main`은 "order 서비스, prod 프로파일, main 브랜치"예요. 사람이 확인할 때는 다 합친 모습을 보여 주는 `GET /order-prod.yml`이 편해요.

### 4.2 누가 이길까

값이 겹치면 이 순서로 이겨요. 위가 세요(실행해서 확인한 결과예요).

1. 명령줄 인자, 시스템 프로퍼티, 환경 변수
2. 중앙 `order-prod.yml`
3. **내 JAR 안의 prod 설정**
4. 중앙 `order.yml`
5. 중앙 `application.yml`
6. 내 JAR 안의 `application.yml`

3번이 함정이에요. "중앙이 언제나 로컬을 이긴다"고 외우기 쉬운데, **로컬의 프로파일 전용 설정은 중앙의 공통 설정을 이겨요**. Boot의 규칙이 "프로파일 전용이 공통보다 세다"를 먼저 보기 때문이에요.

### 4.3 못 받으면 어떻게 할까

| 적은 것 | 서버가 없을 때 |
|---|---|
| `configserver:http://...` | **시작하지 않아요** |
| `optional:configserver:http://...` | 경고 한 줄 남기고 **로컬 값으로 떠요** |

`optional:`은 개발자 컴퓨터에서 편해요. 하지만 운영에서 쓰면 결제 한도나 세율이 **옛 기본값인 채로** 조용히 영업을 시작할 수 있어요. 운영은 안 뜨는 쪽이 안전해요.

### 4.4 바뀐 값을 앱에 알리기

Git에 올려도 떠 있는 앱은 몰라요. 알리는 방법은 세 가지예요.

| 방법 | 하는 일 | 맞는 때 |
|---|---|---|
| **다시 배포** | 새로 뜨면서 받아 가요 | 대부분. 가장 확실해요 |
| **`POST /actuator/refresh`** | 그 앱 **한 대만** 다시 읽어요 | 서버가 한두 대 |
| **`POST /actuator/busrefresh`** | 메시지 브로커로 **모두에게** 방송 | 여러 대를 재시작 없이 |

"재시작 없이"가 늘 좋은 건 아니에요. 서른 대가 동시에 바뀌면 잘못된 값도 동시에 퍼져요. 다시 배포하면 한 대씩 확인하며 갈 수 있어요.

### 4.5 백엔드 고르기

| 백엔드 | 좋은 점 | 아쉬운 점 |
|---|---|---|
| **Git**(기본) | 이력 · 리뷰 · 되돌리기 | 비밀번호를 두기엔 불안 |
| **Vault** | 비밀 전용. 권한과 기록([[20-11_Spring_Cloud_Vault\|20-11]]) | 운영할 서버가 하나 더 |
| **JDBC** | 관리 화면에서 고치기 쉬움 | 이력은 직접 남겨야 |
| **S3 · GCS 등** | 클라우드에서 간단 | 리뷰 과정이 없음 |

`composite`로 둘을 함께 쓸 수 있어요. 설정은 Git, 비밀은 Vault로 나누는 조합이 흔해요.

---

## 5. 🟡 코드로 보기

### 5.1 서버와 클라이언트 (실행 확인)

서버는 애노테이션 하나와 설정 몇 줄이에요.

```java
@SpringBootApplication
@EnableConfigServer
public class ConfigServerApplication {
    public static void main(String[] args) { SpringApplication.run(ConfigServerApplication.class, args); }
}
```

```yaml
# Config Server의 application.yml   (의존성: spring-cloud-config-server)
server.port: 8888
spring.cloud.config.server.git:
  uri: https://git.example.com/shop-config.git
  default-label: main
```

```yaml
# 주문 서비스의 application.yml   (의존성: spring-cloud-starter-config)
spring:
  application.name: order
  config.import: "configserver:http://config:8888"
```

`curl localhost:8888/order/default`로 직접 물어보면 이렇게 답해요.

```json
{ "name": "order", "profiles": ["default"], "version": "c45faf08aedc...",
  "propertySources": [
    { "name": ".../order.yml",       "source": { "cafe.promo": "없음", "cafe.close-hour": 22 } },
    { "name": ".../application.yml", "source": { "cafe.notice": "어서 오세요", "cafe.tax-rate": 10 } } ] }
```

`version`이 커밋 번호예요. "이 서버는 지금 어느 설정으로 돌고 있지?"에 답할 수 있다는 게 Git 백엔드의 큰 장점이에요. 앱 안에서는 `config.client.version`으로 볼 수 있어요.

> [!example] 🧪 직접 해보기
> Git 서버가 없어도 돼요. 폴더에서 `git init`을 하고 파일을 커밋한 뒤 `uri: file:///절대/경로`를 적으면 바로 연습할 수 있어요.

### 5.2 앱이 받아 든 순서 (실행 확인)

뜬 앱에서 `Environment`의 프로퍼티 소스를 위에서부터 찍어 봤어요. 위에 있을수록 이겨요.

```text
commandLineArgs
systemProperties
systemEnvironment
configserver:.../order.yml
configserver:.../application.yml
Config resource 'class path resource [application.yml]'
```

prod로 켜고 로컬 prod 설정에도 값을 넣어 보면 4.2의 함정이 보여요.

```text
              로컬 prod     중앙 order.yml / application.yml    중앙 order-prod.yml   결과
cafe.who      적음          적음                               적음                  중앙 order-prod
cafe.promo    적음          적음                               없음                  로컬 prod  ← 중앙을 고쳐도 안 바뀜
```

### 5.3 재시작 없이 바꾸기 — 무엇이 바뀌고 무엇이 안 바뀔까 (실행 확인)

같은 값 `cafe.promo`를 네 가지 방법으로 받아 봤어요.

```java
@RestController
class PlainController {                                   // ① 보통 빈의 @Value
    @Value("${cafe.promo:기본값}") String promo;
}

@ConfigurationProperties("cafe")
class CafeSettings { private String promo = "기본값"; /* getter, setter */ }   // ② 클래스

@ConfigurationProperties("cafe")
record CafeRecord(String promo) {}                        // ③ 레코드

@RefreshScope @RestController
class FreshController {                                   // ④ @RefreshScope
    private final String promo;
    private int hits;
    FreshController(@Value("${cafe.promo:기본값}") String promo) { this.promo = promo; }
}
```

Git의 값을 "없음"에서 "라떼 반값"으로 바꾸고 올린 다음이에요.

```text
서버에 물으면         → 라떼 반값     (바로)
앱에 물으면           → 없음          (아무도 안 알려 줬으니까)

POST /actuator/refresh → ["config.client.version","cafe.promo"]     바뀐 키 목록

① @Value          없음            ❌ 그대로
② 클래스          라떼 반값       ✅
③ 레코드          없음            ❌ 그대로
④ @RefreshScope   라떼 반값       ✅ (새로 만들어서 hits는 1부터)
```

**③이 가장 놀라워요.** 레코드는 [[05-08_ConfigurationProperties|05-08]]에서 권한 모양인데 refresh에는 반응하지 않아요. 레코드는 한 번 만들면 값을 바꿀 수 없으니까요. 오류도 경고도 없고, 바뀐 키 목록에는 `cafe.promo`가 버젓이 나와요. **재시작 없이 바꿔야 하는 값만** setter가 있는 클래스로 받으세요.

### 5.4 여러 대에 한꺼번에 (실행 확인)

의존성에 `spring-cloud-starter-bus-amqp`(카프카면 `-kafka`)를 더하고 브로커 주소를 적으면 끝이에요. 두 대를 띄워 **한 대에만** 요청했어요.

```text
POST 9002/actuator/busrefresh → 204
9002: 라떼 반값
9003: 라떼 반값     ← 부르지 않았는데 바뀜
```

브로커 안을 보면 `springCloudBus`라는 토픽 교환기에 앱마다 자기만의 임시 큐가 하나씩 붙어 있어요. 하나의 메시지를 모두가 받는 구조예요([[17-02_JMS와_메시징_추상화|17-02]]의 발행/구독).

### 5.5 비밀번호 암호화 (실행 확인)

서버에 `encrypt.key`를 주면(환경 변수로요) 암호화 창구가 열려요.

```bash
curl -X POST localhost:8888/encrypt -d 'pg-Secret!'
# 554e6da937b3811832c975cbd4f72ddda749a111188c1df8cd9f135bbb66ba0b
```

```yaml
cafe.pg-password: '{cipher}554e6da937b3811832c975cbd4f72ddda749a111188c1df8cd9f135bbb66ba0b'
```

Git에는 암호문만 남고, 앱은 풀린 값을 받아요. 그런데 **누가** 푸는지를 보세요.

```text
curl localhost:8888/order/default  →  "cafe.pg-password": "pg-Secret!"
```

서버가 풀어서 줘요. 서버 주소를 아는 사람은 누구나 비밀번호를 읽을 수 있다는 뜻이에요(7절 함정 4).

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Git에 올리면 앱에 바로 반영된다"
> **왜 그렇게 생각하기 쉬울까?** "중앙에서 관리"라는 말이 실시간처럼 들려요.
> ✅ **사실**: 서버의 답은 바로 바뀌지만 앱은 **물어볼 때만** 알아요. 다시 배포하거나 refresh를 불러야 해요.

> [!failure] ❌ 오해 2: "refresh가 200이면 새 설정이 들어온 것이다"
> **왜 그렇게 생각하기 쉬울까?** 실패하면 오류가 날 테니까요.
> ✅ **사실**: 설정 서버가 404를 줘도 refresh는 **200과 빈 목록 `[]`**을 돌려줘요(실행 확인). "바뀐 게 없다"와 "못 받았다"가 똑같이 생겼어요. `config.client.version`이 새 커밋인지 확인하세요.

> [!failure] ❌ 오해 3: "`bootstrap.yml`을 만들어야 한다"
> **왜 그렇게 생각하기 쉬울까?** 오래된 글은 모두 그렇게 시작해요.
> ✅ **사실**: 2020.0부터는 `application.yml`에 `spring.config.import` 한 줄이에요. `bootstrap.yml`은 `spring-cloud-starter-bootstrap`을 따로 넣지 않으면 **읽히지도 않아요**.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 재시도가 조용히 꺼졌다 (Config 5.1)
> **증상**: 5.0에서 5.1로 올렸더니, 전체를 재기동할 때 설정 서버보다 먼저 뜬 앱들이 바로 죽어요.
> **원인**: 전에는 `spring-retry`가 클래스패스에 있고 `fail-fast=true`면 재시도했어요. 5.1은 Framework의 재시도로 바꾸면서 **기본값을 꺼짐으로** 했어요.
> **해결**: 둘 다 적어요.
> ```yaml
> spring.cloud.config:
>   fail-fast: true
>   retry.enabled: true      # 5.1부터 꼭 필요
> ```
> 실행해 보니 `fail-fast`만 켜면 1번, 둘 다 켜면 6번 시도했어요. 릴리스 노트에는 주소에 붙이는 `enabled` 매개변수가 있다고 나오지만, **5.1.1에서 `?...&enabled=true`는 효과가 없었어요**(소스에도 읽는 곳이 없어요). 속성으로 켜세요.

> [!warning] ⚠️ 함정 2: YAML 따옴표 하나에 모두가 못 뜬다
> **증상**: 설정 서버가 모든 요청에 404를 주고, 로그에는 `No such label: master`가 보여요. 브랜치 이름을 한참 뒤져요.
> **원인**: 진짜 원인은 깨진 YAML이에요. `main`에서 파일을 못 읽으니 서버가 `master`도 찾아보고, **마지막 실패만** 눈에 띄게 남아요. 진짜 이유는 그 위 스택 트레이스에 있어요(`while scanning a quoted scalar`).
> **해결**: 설정 저장소에도 CI를 걸어 YAML 문법을 검사해요. 공통 파일(`application.yml`)이 깨지면 전체가 멈춰요. 이미 떠 있는 앱은 옛 값으로 계속 돌아가니, 이때는 **재배포를 멈추고** 되돌리는 게 먼저예요.

> [!warning] ⚠️ 함정 3: Git이 끊긴 날 설정 서버를 재시작한다
> **증상**: Git이 잠깐 멈췄어요. 설정 서버를 재시작했더니 그때부터 모든 앱이 못 떠요.
> **원인**: 떠 있던 서버는 자기 디스크에 받아 둔 사본으로 계속 답해요(실행 확인: 경고만 남고 200). 새로 뜬 서버는 사본이 없어 404예요.
> **해결**: Git 장애 중에는 설정 서버를 건드리지 말아요. 서버를 두 대 이상 두고, `basedir`을 재시작해도 남는 볼륨에 두면 더 안전해요. 새 서버는 `/actuator/health`가 `DOWN`이니 준비 프로브에 연결해 두면 트래픽을 안 받아요([[16-02_Health와_프로브|16-02]]).

> [!warning] ⚠️ 함정 4: 비밀번호를 암호화했으니 안전하다
> **증상**: 보안 점검에서 `curl` 한 번에 모든 서비스의 DB 비밀번호가 나왔어요.
> **원인**: `{cipher}`가 지켜 주는 건 **Git에 있는 동안**뿐이에요. 서버는 풀어서 줘요.
> **해결**: 설정 서버에 인증을 걸고(Spring Security를 넣으면 돼요), 외부에서 닿지 않는 망에 두고, TLS를 써요. 앱이 직접 풀게 하려면 서버에 `spring.cloud.config.server.encrypt.enabled=false`를 줘요. 근본적으로는 비밀을 Vault로 옮겨요([[20-11_Spring_Cloud_Vault|20-11]]).

> [!warning] ⚠️ 함정 5: PostgreSQL을 백엔드로 썼더니 500
> **증상**: 표를 만들고 값도 넣었는데 `bad SQL grammar`가 나요.
> **원인**: 기본 SQL이 `SELECT "KEY", "VALUE" from PROPERTIES`예요. 따옴표가 있어서 PostgreSQL은 **대문자 이름의 열**을 찾아요. 보통 만든 열은 소문자예요.
> **해결**: 열을 `"KEY"`, `"VALUE"`로 만들거나 `spring.cloud.config.server.jdbc.sql`에 내 SQL을 적어요.

**베스트 프랙티스**: 운영은 `optional:` 없이 `fail-fast`와 재시도 · 설정 변경도 **PR과 리뷰**로 · 재시작 없이 바꿀 값은 목록으로 정해 두기 · 로컬 `application-prod.yml`은 비우기(4.2의 3번) · 기본 읽기 제한 시간이 **185초**이니 `request-read-timeout`을 5초쯤으로.

### 쿠버네티스 ConfigMap과 비교

| | Config Server | ConfigMap |
|---|---|---|
| 이력 · 리뷰 | Git 그대로 | 매니페스트를 Git에 두면(GitOps) 같아요 |
| 공통 + 서비스별 합치기 | 자동 | 직접 나눠 연결 |
| 운영할 것 | 서버 한 벌 | 없음 |
| 값 바꾸기 | refresh · Bus | 파일로 연결하면 파일은 바뀌지만 앱은 몰라요. 보통 다시 배포 |
| 쿠버네티스 밖 서비스 | 됨 | 안 됨 |

모든 서비스가 쿠버네티스 안에 있고 GitOps를 쓴다면 ConfigMap으로 충분한 경우가 많아요. 가상 서버와 섞여 있거나 공통 설정을 층층이 합쳐야 하면 Config Server가 편해요([[20-12_Spring_Cloud_Kubernetes|20-12]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 로컬 prod가 중앙을 이기는 까닭 (펼치기)
> `ConfigServerConfigDataLoader`는 받은 소스마다 이름을 보고 "프로파일 전용" 표시를 붙여요.
> ```java
> for (String profile : resource.getAcceptedProfiles()) {
>     if (OVERRIDES_NAME.equals(propertySourceName) || (!DEFAULT_PROFILE.equals(profile)
>             && propertySourceName.matches(".*[-,]" + profile + "\\b.*"))) {
>         options.add(Option.PROFILE_SPECIFIC);
>     }
> }
> ```
> 파일 이름에 `-prod`가 들어 있는지를 **정규식으로** 봐요. 그래서 `order-prod.yml`만 표시를 받고 `order.yml`은 공통으로 남아요. 나머지는 Boot의 규칙대로 프로파일 전용이 이겨요. 원본 주석에도 "잘못되기 쉬운 로직"이라고 적혀 있어요. 저장소 이름에 `-prod`가 들어가면(`shop-prod.git`) 모든 파일이 프로파일 전용으로 보일 수 있으니 피하세요. 이 마지막 경우는 정규식을 읽고 낸 결론이고 실행해 보지는 않았어요.
>
> 📁 `spring-cloud-config-client/.../config/client/ConfigServerConfigDataLoader.java`

> [!info]- 🔬 소스 코드로 확인 2 — refresh는 무엇을 할까 (펼치기)
> `ContextRefresher.refresh()`는 두 단계예요.
> ```java
> Set<String> keys = refreshEnvironment();   // 다시 읽고, 달라진 키를 모아 EnvironmentChangeEvent 발행
> this.scope.refreshAll();                   // @RefreshScope 빈을 버림 → 다음에 쓸 때 새로 만듦
> ```
> 이벤트를 받은 `ConfigurationPropertiesRebinder`가 **모든** `@ConfigurationProperties` 빈에 값을 다시 넣어요. setter로요. 레코드에는 setter가 없으니 아무 일도 안 일어나요. 5.3의 ②와 ③이 갈린 곳이에요.
>
> 예외가 하나 있어요. `com.zaxxer.hikari.HikariDataSource`는 기본으로 건너뛰어요(`spring.cloud.refresh.never-refreshable`). 쓰는 중인 커넥션 풀을 바꿔 치우면 위험하니까요. 그래서 **DB 비밀번호는 refresh로 안 바뀌어요**.
>
> 📁 `spring-cloud-context/.../context/refresh/ContextRefresher.java`, `.../context/properties/ConfigurationPropertiesRebinder.java`

> [!info]- 🔬 소스 코드로 확인 3 — 실패한 refresh가 200인 까닭 (펼치기)
> 시작할 때는 실패를 "부트스트랩 컨텍스트가 닫힐 때" 던지도록 미뤄 둬요.
> ```java
> catch (ConfigClientFailFastException e) {
>     context.getBootstrapContext().addCloseListener(event -> { throw e; });
>     return new ConfigData(Collections.emptyList());
> }
> ```
> 시작 과정에서는 곧 닫히니 앱이 멈춰요. 하지만 refresh에서 쓰는 임시 컨텍스트는 **아무도 닫지 않아요**. 예외는 던져지지 않고 빈 결과만 남아요.
>
> 그래도 옛 값이 사라지지 않는 건 `ConfigDataContextRefresher`가 새로 읽은 소스로 **바꾸거나 더하기만** 하고, 없어진 소스를 지우지는 않기 때문이에요. 우연히 안전한 쪽으로 된 셈이에요.
>
> 📁 `spring-cloud-config-client/.../ConfigServerConfigDataLoader.java`, `spring-cloud-context/.../refresh/ConfigDataContextRefresher.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 어떻게 바뀌어 왔나
> | 버전 | 바뀐 것 |
> |---|---|
> | 1.0 (2015) | Config Server 첫 등장. `bootstrap.yml`로 연결 |
> | 3.0 (2020.0) | `spring.config.import=configserver:` 도입. 부트스트랩은 기본에서 빠짐 |
> | 5.0 (2025.1) | Boot 4 · Jackson 3 |
> | **5.1 (2026.0)** | 재시도가 Framework 것으로 바뀌고 **기본 꺼짐**. 클라이언트 OAuth2, Google Cloud Storage 백엔드 |
> | Bus (2026.0) | 별도 프로젝트에서 Spring Cloud Stream 안으로. 스타터 이름은 그대로 |

> [!quote] 📜 설계 이야기 — 두 번 시작하던 앱
> 설정을 원격에서 받으려면 서버 주소를 먼저 알아야 하고, 주소도 설정이에요. 닭과 달걀이죠. 초기의 답은 작은 컨텍스트를 하나 더 만들어(부트스트랩) 그것부터 띄우는 거였어요. 그래서 파일이 둘이었고, "어느 파일에 적어야 하지?"가 가장 흔한 질문이었어요.
>
> Boot 2.4가 설정 파일 안에서 다른 설정을 불러오는 `spring.config.import`를 만들면서 문제가 사라졌어요. 원격 설정도 "불러올 파일 하나"가 됐거든요. 특별한 길을 없애고 보통의 길로 합친 거예요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 서버는 Git의 파일을 HTTP로 나눠 줘요. 이름 규칙은 `서비스-프로파일.yml`.
> - 환경 변수 > 중앙 prod > **로컬 prod** > 중앙 공통 > 로컬 공통.
> - 운영은 `optional:` 없이. 5.1부터 재시도는 직접 켜요.
> - refresh로 바뀌는 건 setter 있는 설정 클래스와 `@RefreshScope`뿐. `@Value`와 레코드는 그대로.
> - refresh의 200은 성공이라는 뜻이 아니에요.
> - `{cipher}`는 Git 안에서만 비밀이에요.
> - 🔑 **한 문장 암기**: "**나눠 주는 건 서버 일, 갈아입는 건 앱 일.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[05-07_외부_설정과_우선순위|05-07 외부 설정]], [[05-08_ConfigurationProperties|05-08 @ConfigurationProperties]], [[02-10_빈_스코프|02-10 빈 스코프]]
- 이 장과 이어지는 개념: [[20-11_Spring_Cloud_Vault|20-11 시크릿 관리]], [[20-12_Spring_Cloud_Kubernetes|20-12 Spring Cloud Kubernetes]], [[22-01_운영_환경_설정_전략|22-01 운영 환경 설정 전략]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** 결제 서비스가 `record PaymentLimit(int max)`로 한도를 받아요. Git에서 한도를 바꾸고 `busrefresh`를 불렀더니 바뀐 키 목록에 `payment.max`가 나왔어요. 한도는 바뀌었을까요?

> [!success]- 정답과 해설
> **안 바뀌었어요.** 목록은 `Environment`의 값이 달라졌다는 뜻이고, 레코드는 만들 때 값이 굳어요. 재시작하거나, 재시작 없이 바꿔야 한다면 setter가 있는 클래스로 바꾸거나, 읽는 빈에 `@RefreshScope`를 붙여 `@Value`로 받아요.

**문제 2. (설계)** 할인율처럼 하루에 여러 번 바꾸는 값이 있어요. Config Server에 둘까요?

> [!success]- 정답과 해설
> **아니요, DB에 두세요.** 자주 바뀌고, 담당자가 화면에서 고치고, 시작·끝 시각이 있는 값은 설정이 아니라 **업무 데이터**예요. 설정은 "바꿀 때 개발자가 리뷰해야 하는 값"으로 좁히는 게 좋아요. 기능을 켜고 끄는 값은 그 사이에 있어서, 배포와 따로 켜야 하면 기능 플래그 도구를 검토해요.

**문제 3. (디버깅)** 중앙 `order.yml`의 `cafe.promo`를 바꿨는데 운영만 옛 값이에요. 개발 환경은 잘 바뀌어요. 서버에 직접 물으면 새 값이 나와요. 무엇을 볼까요?

> [!success]- 정답과 해설
> **JAR 안의 `application-prod.yml`**이에요. 로컬 prod 설정이 중앙의 공통 설정을 이겨요(4.2). `/actuator/env/cafe.promo`를 열면 어느 소스의 값인지 이름이 나와요. 로컬에서 지우거나, 중앙에 `order-prod.yml`을 만들어요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 중앙 설정 관리가 필요한 이유는 무엇인가요?
> 서비스가 많아지면 설정이 흩어져 일관성과 추적이 어려워집니다. Git을 저장소로 쓰는 설정 서버를 두면 변경 이력과 리뷰, 되돌리기가 가능하고 빌드 산출물과 환경별 설정을 분리할 수 있습니다.
> ↳ **꼬리 질문**: 설정 서버가 단일 장애점이 되지 않나요? → 실행 중인 애플리케이션은 이미 받은 값으로 동작하지만 새로 시작하는 인스턴스는 영향을 받습니다. 이중화하고 클라이언트에 재시도를 설정하며, 서버는 Git 장애 시 로컬 사본으로 응답합니다.

> [!question]- Q. 재시작 없이 설정을 바꾸는 원리를 설명해 주세요.
> refresh를 호출하면 환경을 다시 읽어 바뀐 키를 담은 이벤트를 발행합니다. 설정 프로퍼티 빈은 세터로 다시 바인딩되고, 리프레시 스코프 빈은 버려졌다가 다음 사용 시 새로 생성됩니다. 일반 빈에 주입된 값과 레코드로 받은 설정은 바뀌지 않습니다.
> ↳ **꼬리 질문**: 여러 인스턴스에는 어떻게 적용하나요? → Spring Cloud Bus로 메시지 브로커에 이벤트를 발행해 모든 인스턴스가 갱신하게 합니다.

> [!question]- Q. 설정 파일의 비밀번호는 어떻게 다루나요?
> 평문으로 저장하지 않습니다. 설정 서버의 암호화 기능을 쓰면 저장소에는 암호문만 남지만 서버가 복호화해 전달하므로 서버 접근 통제와 TLS가 필요합니다. 만료와 감사가 필요하면 Vault 같은 전용 저장소를 사용합니다.

> [!question]- Q. Config Server와 쿠버네티스 ConfigMap은 어떻게 선택하나요?
> 모든 서비스가 쿠버네티스에 있고 GitOps로 배포한다면 별도 서버가 필요 없는 ConfigMap이 단순합니다. 플랫폼이 섞여 있거나 공통 설정을 여러 층으로 합쳐야 한다면 Config Server가 유리합니다.

---

## ✅ 셀프 체크

- [ ] 운영 설정에 `optional:`이 없고 재시도가 켜져 있다
- [ ] 재시작 없이 바꿔야 하는 값의 목록이 있고, 모두 바뀌는 방식으로 받고 있다
- [ ] 설정 저장소에 YAML 검사가 걸려 있다
- [ ] 설정 서버에 인증 없이 접근하면 거절된다

## 📚 참고 자료

- [Spring Cloud Config: Client](https://docs.spring.io/spring-cloud-config/reference/client.html) · [Spring Cloud Config: Server](https://docs.spring.io/spring-cloud-config/reference/server.html) · [2026.0 릴리스 노트](https://github.com/spring-cloud/spring-cloud-release/wiki/Spring-Cloud-2026.0-Release-Notes) · [Spring Cloud Commons: Context](https://docs.spring.io/spring-cloud-commons/reference/spring-cloud-commons/application-context-services.html)
- 소스 대조: `spring-cloud-config-client` 5.1.1과 5.0.6 — `ConfigServerConfigDataLoader`, `ConfigClientRetryBootstrapper`, `RetryProperties`, `ConfigClientProperties` · `spring-cloud-config-server` 5.1.1 — `JdbcEnvironmentProperties` · `spring-cloud-context` 5.1.1 — `ContextRefresher`, `ConfigurationPropertiesRebinder`, `ConfigDataContextRefresher`
- 실행 확인: Git 저장소와 서버·클라이언트, 우선순위, 서버가 없을 때 여섯 가지, refresh와 Bus, 암호화, 깨진 YAML, Git 끊김과 서버 재시작, JDBC 백엔드
- 실행하지 않은 것: Vault·S3·GCS 백엔드, 클라이언트 OAuth2, 서버 인증, ConfigMap 비교(문서를 바탕으로 정리)

---

⬅️ 이전: [[20-02_Spring_Cloud_지도|20-02 Spring Cloud 지도와 릴리스 트레인]] · 🗺 [[20-00_Spring_Cloud_개요|파트 지도]] · ➡️ 다음: [[20-04_서비스_디스커버리|20-04 서비스 디스커버리]]
