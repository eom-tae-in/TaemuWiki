---
id: "20-02"
title: "Spring Cloud 지도와 릴리스 트레인"
part: "20 Spring Cloud와 마이크로서비스"
track: "클라우드"
type: chapter
level: 입문
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Cloud 2026.0 (Paddington) · Spring Boot 4.2 (예제는 Cloud 2026.0.1 · Boot 4.2.1에서 실행 확인)"
tags: [spring, spring/cloud]
---

# 20-02. Spring Cloud 지도와 릴리스 트레인

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: Spring Cloud는 어떤 문제를 어떤 부품으로 해결할까?
>
> 이 장을 마치면,
> - 서비스를 나눌 때 생기는 문제마다 어떤 프로젝트가 맡는지 짚을 수 있어요
> - 내 Boot 버전에 맞는 릴리스 트레인을 고르고, 안 맞을 때 나오는 오류를 읽을 수 있어요
> - 옛 자료에 나오는 Zuul · Hystrix · Ribbon · Sleuth를 지금 무엇으로 바꿔야 하는지 알아요
> - 쿠버네티스를 쓴다면 무엇을 빼도 되는지 판단할 수 있어요
>
> ⏱ 25분 · 난이도 🟢 입문 · 선수 지식: [[20-01_모놀리스_vs_마이크로서비스|20-01 모놀리스 vs 마이크로서비스]] · 📌 기준 Spring Cloud 2026.0 · Boot 4.2 (확인 2026-12-23)

> **한 줄 요약**: Spring Cloud는 제품 하나가 아니라 **서로 맞춰 본 부품 상자**예요. 부품은 필요한 것만 꺼내 쓰되, **버전은 상자째로** 골라요.

🗺 **지금 어디쯤?** `클라우드` › `20 Spring Cloud와 마이크로서비스` › **Spring Cloud 지도** — [[20-01_모놀리스_vs_마이크로서비스|20-01]]에서 나눌지 말지를 정했어요. 이제 나누기로 한 사람을 위한 부품 목록이에요. 부품 하나하나는 [[20-03_Spring_Cloud_Config|20-03]]부터 차례로 열어 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 | 카페로 치면 |
|---|---|---|
| **릴리스 트레인** | 함께 시험하고 함께 내보내는 버전 묶음 | 같은 날 들어온 설비 세트 |
| **BOM** | 묶음 안의 버전을 적은 표(Bill of Materials) | 세트의 부품 명세서 |
| **CalVer** | 연도로 붙이는 버전(`2026.0.1`) | "2026년식" |
| **Spring Cloud Commons** | 여러 구현이 따르는 공통 약속(인터페이스) | 규격이 같은 콘센트 |
| **호환성 검사기** | 시작할 때 Boot 버전을 확인하는 부품 | 전압이 다르면 안 켜지는 안전장치 |
| **은퇴(EOL)** | 더는 고쳐 주지 않는 상태 | 부품이 단종된 기계 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

카페를 주문 · 결제 · 재고 서비스로 나눴어요. 첫 주에 이런 질문이 쏟아져요.

- 결제 서버가 세 대로 늘었는데, 주문은 **어느 주소로** 불러야 하죠?
- 결제가 느려지면 주문도 같이 멈춰요. **어떻게 끊죠?**
- 설정을 하나 바꾸려고 서비스 열두 개를 다시 배포했어요.
- 주문 하나가 어디서 느렸는지 로그 열두 개를 뒤져요.

이 문제들은 카페라서 생긴 게 아니에요. 나눈 곳이면 어디서나 똑같이 생겨요. 회사마다 따로 만들던 답을 부품으로 모은 게 Spring Cloud예요.

그런데 부품이 열 개가 넘으니 새 문제가 생겼어요. "Config 5.1과 Gateway 5.0을 같이 써도 되나?" 조합을 다 시험해 볼 수는 없어요.

**해결 아이디어**: 함께 시험한 버전을 한 묶음으로 내보내고, 쓰는 사람은 **묶음 번호 하나만** 고르게 하자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 분점을 낼 때 설비 회사가 "2026년식 세트"를 팔아요. 안내판(디스커버리), 출입문(게이트웨이), 누전 차단기(서킷 브레이커), 본사 공지판(설정 서버)이 들어 있어요. 다 살 필요는 없어요. 출입문만 사도 돼요. 대신 출입문은 2026년식, 차단기는 2024년식으로 **섞어 사지는 마세요**. 나사 구멍이 안 맞아요.
>
> **비유와 실제가 다른 점**: 설비는 안 맞으면 설치할 때 바로 알지만, 라이브러리는 **설치도 되고 켜지기도 하다가** 특정 기능을 처음 쓰는 순간 터질 수 있어요(5.3).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 문제와 부품을 잇는 지도

| 나누면 생기는 문제 | 맡는 프로젝트 | 자세히 |
|---|---|---|
| 설정이 서비스마다 흩어져요 | **Config** | [[20-03_Spring_Cloud_Config\|20-03]] |
| 비밀번호를 어디에 두죠 | **Vault** | [[20-11_Spring_Cloud_Vault\|20-11]] |
| 상대 주소가 계속 바뀌어요 | **Netflix(Eureka)** · **Consul** · **Zookeeper** · **Kubernetes** | [[20-04_서비스_디스커버리\|20-04]] |
| 여러 대 중 어디로 보내죠 | **LoadBalancer**(Commons 안에 있어요) | [[20-05_클라이언트_로드밸런싱\|20-05]] |
| 밖에서 들어오는 문을 하나로 | **Gateway** | [[20-06_API_게이트웨이\|20-06]] |
| 상대가 느리면 나도 멈춰요 | **CircuitBreaker**(구현은 Resilience4j) | [[20-07_서킷_브레이커\|20-07]] |
| 원격 호출을 인터페이스로 | **OpenFeign** 또는 Framework의 HTTP 인터페이스 | [[20-08_서비스_간_호출\|20-08]] |
| 메시지로 느슨하게 잇기 | **Stream** | [[17-08_Spring_Cloud_Stream_Function\|17-08]] |
| 함수 하나만 배포하기 | **Function** | [[20-13_서버리스와_Spring_Cloud_Function\|20-13]] |
| 한 번 돌고 끝나는 작업 기록 | **Task** | |

**없는 것**도 중요해요. 분산 추적은 이제 Spring Cloud가 아니라 Micrometer와 Boot가 맡고([[20-09_MSA_관측성|20-09]]), 여러 서비스에 걸친 트랜잭션은 부품이 아니라 설계로 풀어요([[20-10_Saga_패턴|20-10]]).

### 4.2 공통 약속 — Spring Cloud Commons

Eureka를 쓰다가 Consul로 바꾸면 코드를 다 고쳐야 할까요? 그렇지 않도록 Commons가 인터페이스를 정해 두었어요.

| 인터페이스 | 하는 일 | 구현 예 |
|---|---|---|
| `DiscoveryClient` | 이름으로 서버 목록 얻기 | Eureka, Consul, Kubernetes, 설정 파일 |
| `ServiceRegistry` | 나를 등록하고 빼기 | Eureka, Consul |
| `LoadBalancerClient` | 목록에서 하나 고르기 | `BlockingLoadBalancerClient` |
| `CircuitBreakerFactory` | 끊고 대신 답하기 | Resilience4j |

내 코드는 왼쪽만 알면 돼요. JDBC 드라이버를 바꿔도 `DataSource`를 쓰는 코드가 그대로인 것과 같아요. 5.1에서 실제로 바꿔 볼게요.

### 4.3 릴리스 트레인 — 번호 읽는 법

`2026.0.1`에서 `2026`은 연도, `0`은 그해의 몇 번째 큰 묶음인지(0부터), `1`은 수정 번호예요. 묶음 안의 프로젝트는 **저마다 다른 번호**를 가져요. 2026.0.1의 명세서를 열면 Gateway는 5.1.1인데 CircuitBreaker는 5.1.0이에요. 바뀐 게 없으면 올리지 않거든요. 그래서 개별 번호를 외울 필요가 없어요.

| 트레인 | 별명 | 맞는 Boot |
|---|---|---|
| **2026.0** | Paddington | **4.2** |
| 2025.1 | Oakwood | 4.0 · 4.1 |
| 2025.0 | Northfields | 3.5 |
| 2024.0 | Moorgate | 3.4 |
| 2023.0 | Leyton | 3.2 · 3.3 |
| 2022.0 | Kilburn | 3.0 · 3.1 |
| 2021.0 | Jubilee | 2.6 · 2.7 |

별명은 런던 지하철역 이름이고 알파벳 순서예요. 처음엔 이름이 곧 버전이었는데(Angel, Brixton, …, Hoxton) 2020년부터 연도 방식으로 바뀌었어요.

> [!note] 트레인의 수명은 Boot를 따라가요
> 트레인에는 자기만의 지원 기간이 없어요. 공식 위키의 설명은 "그 트레인이 지원하는 **가장 새로운 Boot**가 지원되는 동안"이에요. 그래서 Boot를 올릴 때 Cloud도 **같이** 올리는 게 기본이에요([[22-09_버전_업그레이드_전략|22-09]]).

### 4.4 맞는지 확인하는 세 가지 방법

1. **[spring.io의 표](https://spring.io/projects/spring-cloud)를 봐요.** 가장 확실해요.
2. **[start.spring.io](https://start.spring.io)에서 만들어 봐요.** Boot 버전을 고르면 맞는 트레인을 알아서 적어 줘요. 이미 있는 프로젝트라면 만든 `pom.xml`에서 그 줄만 베끼면 돼요.
3. **그냥 켜 봐요.** 안 맞으면 시작하다 멈추고 이유를 알려 줘요(5.2). 다만 놓치는 경우가 있어요(5.3).

### 4.5 은퇴한 것들

검색하면 아직도 옛 글이 먼저 나와요. 이 이름이 보이면 날짜부터 확인하세요.

| 옛 이름 | 하던 일 | 언제 빠졌나 | 지금은 |
|---|---|---|---|
| **Zuul** | 게이트웨이 | 2020.0 | Spring Cloud Gateway |
| **Hystrix** | 서킷 브레이커 | 2020.0 | Resilience4j |
| **Ribbon** | 로드밸런서 | 2020.0 | Spring Cloud LoadBalancer |
| **Archaius** | 동적 설정 | 2020.0 | Config와 `Environment` |
| **Cloud Security** | OAuth2 연동 | 2020.0 | 각 프로젝트로 옮겨 감([[14-11_보안_아키텍처_실전\|14-11]]) |
| **Sleuth** | 분산 추적 | 2022.0 | Micrometer Tracing |
| **Data Flow** | 스트림·배치 조립 화면 | 2025년 4월, 오픈소스 유지 종료 | 상용만 새 버전이 나와요 |
| **Contract** | 계약 테스트 | 2026.0에서 트레인 밖으로 | [[11-09_계약_테스트와_문서\|11-09]] |
| **Bus**(따로 있던 프로젝트) | 설정 변경 방송 | 2026.0에서 Stream 안으로 | 기능은 그대로, 관리하는 곳만 바뀜 |

Netflix 묶음에서 살아남은 건 **Eureka 하나**예요. "Spring Cloud Netflix = 은퇴"도 "Netflix 부품은 다 현역"도 틀린 말이에요.

### 4.6 쿠버네티스가 있으면

쿠버네티스는 같은 문제의 일부를 **플랫폼에서** 풀어요.

| 문제 | 쿠버네티스가 주는 것 | Spring Cloud가 여전히 필요할 때 |
|---|---|---|
| 주소 찾기 | Service와 DNS | 대부분 필요 없어요 |
| 나눠 보내기 | Service(연결 단위) | HTTP/2처럼 연결을 오래 쓰면 쏠려요([[20-05_클라이언트_로드밸런싱\|20-05]]) |
| 설정 | ConfigMap · Secret | 변경 이력과 여러 환경을 Git으로 관리하고 싶을 때 |
| 입구 | Ingress · Gateway API | 인증 변환처럼 코드가 필요할 때 |
| 장애 끊기 | 없음(서비스 메시를 얹으면 일부) | **거의 언제나** 필요해요 |

끊기와 대신 답하기(폴백)는 업무를 알아야 해서 플랫폼이 대신할 수 없어요. "결제가 안 되면 나중에 결제로"를 쿠버네티스가 정해 줄 수는 없으니까요. 자세한 선택 기준은 [[20-12_Spring_Cloud_Kubernetes|20-12]]에서 다뤄요.

---

## 5. 🟡 코드로 보기

### 5.1 코드는 그대로, 부품만 바꾸기 (실행 확인)

먼저 트레인을 한 번만 적어요. 개별 부품에는 버전을 쓰지 않아요.

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>org.springframework.cloud</groupId>
      <artifactId>spring-cloud-dependencies</artifactId>
      <version>2026.0.1</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>
<dependencies>
  <dependency><groupId>org.springframework.cloud</groupId><artifactId>spring-cloud-starter-loadbalancer</artifactId></dependency>
  <dependency><groupId>org.springframework.cloud</groupId><artifactId>spring-cloud-starter-circuitbreaker-resilience4j</artifactId></dependency>
</dependencies>
```

```java
@Configuration
class HttpConfig {
    @Bean @LoadBalanced
    RestClient.Builder loadBalancedBuilder() { return RestClient.builder(); }
}

@Component
class PaymentClient {
    private final RestClient http;
    private final CircuitBreaker breaker;

    PaymentClient(@LoadBalanced RestClient.Builder builder, CircuitBreakerFactory<?, ?> factory) {
        this.http = builder.baseUrl("http://payment").build();   // 주소가 아니라 "이름"이에요
        this.breaker = factory.create("payment");
    }

    String pay(String orderId) {
        return breaker.run(
            () -> http.get().uri("/pay/{id}", orderId).retrieve().body(String.class),
            e -> "나중에 결제 (" + e.getClass().getSimpleName() + ")");
    }
}
```

`http://payment`는 진짜 주소가 아니에요. 이름을 주소로 바꾸는 건 부품이 할 일이에요. 같은 코드를 세 가지로 돌려 봤어요.

```text
① 아무 설정 없이
   DiscoveryClient = CompositeDiscoveryClient [SimpleDiscoveryClient]
   getInstances(payment) = []
   pay = 나중에 결제 (IllegalStateException)

② 설정 파일에 주소를 적고
   spring.cloud.discovery.client.simple.instances.payment[0].uri=http://localhost:8081
   getInstances(payment) = [DefaultServiceInstance 8081]
   pay = 결제 완료 A-1

③ 의존성에 spring-cloud-starter-netflix-eureka-client 한 줄 추가
   DiscoveryClient = CompositeDiscoveryClient [EurekaDiscoveryClient, SimpleDiscoveryClient]
   ServiceRegistry = [EurekaServiceRegistry]
   getInstances(payment) = [EurekaServiceInstance 8084]
   pay = 결제 완료 A-1
```

`PaymentClient`는 한 글자도 바뀌지 않았어요. ①에서 서버를 못 찾았을 때도 앱이 죽지 않고 "나중에 결제"로 답한 건 서킷 브레이커 덕분이에요.

> [!example] 🧪 직접 해보기
> ②로 시작해 보세요. Eureka 서버 없이도 `@LoadBalanced`를 연습할 수 있어서 처음 배울 때와 테스트할 때 편해요. 주소를 두 개(`[0]`, `[1]`) 적으면 번갈아 불러요.

### 5.2 안 맞는 조합은 켜지지 않아요 (실행 확인)

Boot 4.2.1에 2025.1.6 트레인을 붙였더니 시작하다 멈췄어요.

```text
Your project setup is incompatible with our requirements due to following reasons:

- Spring Boot [4.2.1] is not compatible with this Spring Cloud release train

Action:

- Change Spring Boot version to one of the following versions [4.0.x, 4.1.x].
...
If you want to disable this check, just set the property
[spring.cloud.compatibility-verifier.enabled=false]
```

읽는 법: 괄호 안의 `[4.0.x, 4.1.x]`는 **지금 쓴 트레인**이 받는 Boot예요. Boot를 올리는 중이라면 Boot를 내릴 게 아니라 **트레인을 올리는** 게 답이에요. 2026.0.1로 바꾸니 바로 떴어요.

### 5.3 켜졌다고 맞는 건 아니에요 (실행 확인)

검사기가 놓치는 경우를 네 가지 만들어 봤어요. Boot는 모두 4.2.1이에요.

| 조합 | 시작 | 그다음 |
|---|---|---|
| 트레인 2026.0.1인데 `spring-cloud-loadbalancer`만 `5.0.6`으로 고정 | ✅ 뜸 | 첫 호출에서 `NoClassDefFoundError: reactor/cache/CacheFlux` |
| 같은 자리에 `4.3.2`를 고정 | ✅ 뜸 | 이 호출은 **우연히** 성공 |
| `spring-cloud-starter-loadbalancer`에만 `5.0.6`을 적음 | ✅ 뜸 | 실제 코드는 5.1.1. 적은 버전이 **아무 일도 안 함** |
| 트레인 없이 `spring-cloud-function-context` `5.0.6`만 사용 | ✅ 뜸 | 이 부품엔 검사기가 없어 아무도 안 알려 줌 |

첫 줄이 가장 위험해요. 시작 로그는 멀쩡한데 결제를 부르는 순간 터져요. 까닭을 따라가 보니 이랬어요. 5.0.6은 서버 목록을 잠깐 기억해 두려고 `reactor-extra` 3.6의 `CacheFlux`를 써요. 그런데 Boot 4.2가 `reactor-extra`를 3.7로 올렸고, 3.7에는 그 클래스가 **없어요**. 파일은 있는데 안의 부품이 사라진 거죠.

둘째 줄은 더 오래된 버전인데 왜 될까요? 기억해 두는 기능이 아예 안 켜져서 그 클래스를 부를 일이 없었어요(`LoadBalancerCacheManager not available` 경고가 남아요). 규칙이 아니라 운이에요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "MSA를 하려면 Spring Cloud를 전부 써야 한다"
> **왜 그렇게 생각하기 쉬울까?** 예제 저장소에는 언제나 Eureka, Config Server, Gateway가 한꺼번에 나와요.
> ✅ **사실**: 부품은 서로 독립이에요. 쿠버네티스 위라면 서킷 브레이커 하나만 쓰는 팀도 많아요. 부품 하나는 운영할 서버 하나이기도 해요.

> [!failure] ❌ 오해 2: "Spring Cloud는 AWS 같은 클라우드에서만 쓴다"
> **왜 그렇게 생각하기 쉬울까?** 이름에 Cloud가 있으니까요.
> ✅ **사실**: 여기서 클라우드는 "서버가 늘고 줄고 바뀌는 환경"이에요. 사무실 서버 세 대에서도 돌아가요. AWS·GCP 연동은 오히려 **따로** 나온 커뮤니티 프로젝트(Spring Cloud AWS, Spring Cloud GCP)예요.

> [!failure] ❌ 오해 3: "Boot와 Cloud의 버전 숫자를 맞추면 된다"
> **왜 그렇게 생각하기 쉬울까?** Boot 스타터끼리는 숫자가 같으니까요.
> ✅ **사실**: 숫자 체계가 달라요. Boot 4.2 · Cloud 2026.0 · Gateway 5.1이 **한 세트**예요. 표를 보거나 start.spring.io에 물어보세요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 부품 하나만 버전을 올린다
> **증상**: 취약점 때문에 Gateway만 새 버전으로 고정했더니 몇 달 뒤 엉뚱한 기능에서 `NoSuchMethodError`나 `NoClassDefFoundError`가 나요.
> **원인**: 부품끼리는 같은 묶음 안에서만 시험돼요. 검사기는 **Boot 버전만** 보고 부품끼리 맞는지는 안 봐요(5.3).
> **해결**: 트레인의 수정 번호를 올려요(`2026.0.0` → `2026.0.1`). 급해서 하나만 올렸다면 "다음 트레인이 나오면 지운다"고 적어 두고 꼭 지워요.

> [!warning] ⚠️ 함정 2: Maven에서 속성으로 버전을 바꿨는데 안 바뀐다
> **증상**: `<properties>`에 `<spring-cloud-commons.version>5.0.6</...>`을 적었는데 여전히 5.1.1이에요.
> **원인**: `import`로 가져온 BOM은 자기 안의 속성으로 이미 계산이 끝난 표예요. 내 속성은 닿지 않아요(실행 확인: 5.1.1 그대로). Boot 부품 버전이 속성으로 바뀌는 건 Boot를 **부모(parent)**로 두었기 때문이에요.
> **해결**: 꼭 바꿔야 하면 `dependencyManagement`에 그 부품을 **BOM보다 위에** 직접 적어요. 그리고 `mvn dependency:tree`로 정말 바뀌었는지 눈으로 확인해요.

> [!warning] ⚠️ 함정 3: 검사기를 꺼 버린다
> **증상**: Boot를 올리는데 Cloud가 아직 안 나와서 `compatibility-verifier.enabled=false`를 넣었고, 1년 뒤에도 남아 있어요.
> **원인**: 껐을 때도 일단 뜨니까요(실행 확인). 하지만 안 맞는다는 사실은 그대로예요.
> **해결**: 운영에서는 끄지 말아요. 새 Boot가 나온 뒤 맞는 트레인이 나오기까지 보통 며칠이면 돼요(Boot 4.2.0은 11월 19일, Cloud 2026.0.0은 11월 20일). 먼저 시험만 해 보고 싶을 때 잠깐 꺼요.

**베스트 프랙티스**: 버전은 **BOM 한 곳에만** · Boot를 올리는 PR에서 Cloud도 **함께** · 부품은 문제가 생긴 뒤에 하나씩 · 새 자료를 볼 때 4.5 표의 이름이 나오면 닫기.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 검사기는 무엇을 보고 멈출까 (펼치기)
> `CompatibilityVerifierAutoConfiguration`이 빈을 만들면서 바로 검사해요.
> ```java
> CompositeCompatibilityVerifier verifier = new CompositeCompatibilityVerifier(verifiers);
> verifier.verifyDependencies();   // 문제가 있으면 CompatibilityNotMetException
> ```
> 비교는 아주 단순해요. 허용 목록의 기본값은 `CompatibilityVerifierProperties`에 적힌 `List.of("4.2.x")`이고, `.x`를 떼고 **앞부분이 같은지**(`startsWith`)만 봐요.
> ```java
> return version.startsWith(stripWildCardFromVersion(s));
> ```
> Boot의 버전 번호를 알 수 없을 때만 예비 방법을 써요. "4.2에 새로 생긴 메서드가 있나"를 리플렉션으로 찾는데, 2026.0에서는 `ApplicationHome.getSourcePath()`예요.
>
> 두 가지를 알 수 있어요. ① 보는 건 **Boot뿐**이라 부품끼리 섞인 건 몰라요. ② 이 검사기는 `spring-cloud-commons` 안에 있어요. Commons를 안 쓰는 부품(Function)만 쓰면 검사도 없어요.
>
> 📁 `spring-cloud-commons/.../cloud/configuration/CompatibilityVerifierAutoConfiguration.java`, `SpringBootVersionVerifier.java`

> [!info]- 🔬 소스 코드로 확인 2 — 디스커버리가 여러 개면 누가 답할까 (펼치기)
> 5.1의 ③에서 `DiscoveryClient`는 두 개를 담은 `CompositeDiscoveryClient`였어요. 답하는 규칙은 이래요.
> ```java
> for (DiscoveryClient discoveryClient : this.discoveryClients) {
>     List<ServiceInstance> instances = discoveryClient.getInstances(serviceId);
>     if (instances != null && !instances.isEmpty()) {
>         return instances;      // 처음 답한 쪽만. 합치지 않아요
>     }
> }
> ```
> **합치지 않고 먼저 답한 쪽만** 써요. 그래서 Eureka에서 Consul로 옮기는 중에 서버가 양쪽에 나뉘어 있으면 한쪽에만 요청이 가요. 반면 `getServices()`(이름 목록)는 모두 합쳐요. 목록에는 다 보이는데 요청은 한쪽으로만 가는 까닭이에요.
>
> 📁 `spring-cloud-commons/.../client/discovery/composite/CompositeDiscoveryClient.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 어떻게 바뀌어 왔나
> | 시기 | 바뀐 것 |
> |---|---|
> | 2015 · Angel | Netflix가 공개한 부품을 Boot 방식으로 감싸 시작 |
> | 2020 · 2020.0 | Ribbon · Hystrix · Zuul 제거. 이름 대신 연도 버전. `bootstrap.yml`이 기본에서 빠지고 `spring.config.import` 도입 |
> | 2022 · 2022.0 | Boot 3 · 자바 17. Sleuth가 Micrometer Tracing으로 이사 |
> | 2025 · 2025.1 | Boot 4 · Framework 7 · Jackson 3. 부모 POM(`spring-cloud-starter-parent`) 제거 |
> | 2026 · 2026.0 | Boot 4.2. Bus가 Stream 안으로, Contract는 트레인 밖으로, Commons의 옛 캐시·재시도 방식 제거 |

> [!quote] 📜 설계 이야기 — 감싸기에서 약속으로
> 초기의 Spring Cloud는 Netflix 부품을 쓰기 쉽게 감싼 것이었어요. 그래서 Netflix가 Hystrix와 Ribbon을 더 키우지 않기로 하자 함께 흔들렸어요.
>
> 그 뒤로 방향이 바뀌었어요. 남의 부품을 감싸기보다 **약속(Commons)을 먼저 두고** 구현을 갈아 끼울 수 있게요. `CircuitBreakerFactory`가 있어서 Hystrix가 떠난 자리에 Resilience4j가 들어왔고, Framework나 Boot가 스스로 할 수 있게 된 일(추적, HTTP 인터페이스, 재시도)은 미련 없이 넘겼어요. Spring Cloud가 해마다 **작아지는** 건 실패가 아니라 바탕이 튼튼해졌다는 뜻이에요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - Spring Cloud는 부품 상자예요. 필요한 것만 꺼내요.
> - 버전은 트레인 하나만 적고, 부품에는 적지 않아요.
> - Boot 4.2에는 2026.0, Boot 4.0·4.1에는 2025.1.
> - 검사기는 Boot만 봐요. 부품끼리 섞은 건 첫 호출에서 터져요.
> - Zuul · Hystrix · Ribbon · Sleuth가 나오는 글은 옛 글이에요.
> - 🔑 **한 문장 암기**: "**부품은 골라서, 버전은 상자째로.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[20-01_모놀리스_vs_마이크로서비스|20-01 모놀리스 vs 마이크로서비스]], [[05-03_스타터와_의존성_관리|05-03 스타터와 의존성 관리]]
- 이 장과 이어지는 개념: [[20-03_Spring_Cloud_Config|20-03 Spring Cloud Config]], [[20-12_Spring_Cloud_Kubernetes|20-12 Spring Cloud Kubernetes]], [[22-09_버전_업그레이드_전략|22-09 버전 업그레이드 전략]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** Boot 4.1.1과 Cloud 2025.1.6을 쓰던 프로젝트에서 Boot만 4.2.1로 올렸어요. 컴파일, 시작, 첫 호출 중 어디서 멈출까요?

> [!success]- 정답과 해설
> **시작할 때**예요. 컴파일은 돼요. 시작하면서 검사기가 "4.2.1은 맞지 않으니 4.0.x나 4.1.x로 바꾸라"고 멈춰요. Boot를 되돌리는 대신 트레인을 2026.0으로 올리면 돼요.

**문제 2. (설계)** 쿠버네티스에서 서비스 다섯 개를 운영해요. Eureka, Config Server, Gateway, Resilience4j를 다 넣자는 의견이 나왔어요. 무엇부터 넣을까요?

> [!success]- 정답과 해설
> **Resilience4j(CircuitBreaker)부터**요. 주소 찾기는 Service와 DNS가 이미 해 주니 Eureka는 겹쳐요. 설정은 ConfigMap으로 시작하고 이력 관리가 아쉬워지면 Config를 검토해요. 입구도 Ingress로 시작해 인증 변환 같은 코드가 필요해질 때 Gateway를 넣어요. 끊고 대신 답하는 일만은 쿠버네티스가 못 해 줘요.

**문제 3. (디버깅)** 배포는 잘 됐는데 결제를 처음 부른 순간 `NoClassDefFoundError: reactor/cache/CacheFlux`가 났어요. 어디를 볼까요?

> [!success]- 정답과 해설
> **`mvn dependency:tree | grep spring-cloud`**로 부품 버전이 트레인과 같은지 봐요. 어딘가에서 `spring-cloud-loadbalancer`만 옛 버전으로 고정됐을 가능성이 커요. `reactor-extra`를 옛 버전으로 내려서 막고 싶어지지만, 그러면 어긋난 부품이 하나 더 늘 뿐이에요. 고정한 버전을 지우고 트레인에 맡기세요.

---

## 12. 🎤 면접 질문

> [!question]- Q. Spring Cloud가 해결하는 문제는 무엇인가요?
> 분산 시스템에서 공통으로 생기는 문제를 해결합니다. 설정의 중앙 관리, 서비스 위치 찾기, 부하 분산, 게이트웨이, 장애 격리 등이며 각 프로젝트가 하나씩 맡습니다. 공통 인터페이스인 Spring Cloud Commons 덕분에 구현체를 바꿔도 애플리케이션 코드의 변경이 적습니다.
> ↳ **꼬리 질문**: 전부 도입해야 하나요? → 아닙니다. 독립된 부품이므로 필요한 것만 사용하며, 쿠버네티스 환경에서는 디스커버리처럼 플랫폼이 제공하는 기능과 겹치는 것은 제외합니다.

> [!question]- Q. 릴리스 트레인이란 무엇이고 왜 필요한가요?
> 함께 검증한 여러 프로젝트의 버전 묶음입니다. 프로젝트마다 버전이 다르므로 조합을 직접 맞추기 어려워 BOM 하나로 제공합니다. 사용자는 Boot 버전에 맞는 트레인 버전만 선택합니다.
> ↳ **꼬리 질문**: 개별 모듈 버전만 올려도 되나요? → 권장하지 않습니다. 시작 시 검사는 Boot 버전만 확인하므로, 모듈 간 불일치는 실행 중 클래스를 찾지 못하는 오류로 뒤늦게 드러날 수 있습니다.

> [!question]- Q. Netflix OSS 기반 구성 요소는 지금 어떻게 대체되었나요?
> Ribbon은 Spring Cloud LoadBalancer, Hystrix는 Resilience4j, Zuul은 Spring Cloud Gateway로 대체되었고 2020.0 릴리스에서 제거되었습니다. Eureka는 계속 유지되고 있습니다. 추적을 맡던 Sleuth는 2022.0부터 Micrometer Tracing으로 옮겨졌습니다.

---

## ✅ 셀프 체크

- [ ] 내 프로젝트의 Boot와 트레인이 4.3 표에서 한 줄에 있다
- [ ] 빌드 파일에 부품별 버전이 따로 적혀 있지 않다
- [ ] 쓰는 부품마다 "왜 필요한지"를 한 문장으로 말할 수 있다
- [ ] 은퇴한 이름 넷과 그 대체품을 말할 수 있다

## 📚 참고 자료

- [Spring Cloud 프로젝트 페이지](https://spring.io/projects/spring-cloud) · [2026.0 릴리스 노트](https://github.com/spring-cloud/spring-cloud-release/wiki/Spring-Cloud-2026.0-Release-Notes) · [지원 정책과 옛 호환표](https://github.com/spring-cloud/spring-cloud-release/wiki/Supported-Versions) · [2020.0 릴리스 노트](https://github.com/spring-cloud/spring-cloud-release/wiki/Spring-Cloud-2020.0-Release-Notes)(제거된 모듈) · [Data Flow 오픈소스 종료 공지](https://spring.io/blog/2025/04/21/spring-cloud-data-flow-commercial)
- 소스 대조: `spring-cloud-commons` 5.1.1 — `SpringBootVersionVerifier`, `CompatibilityVerifierProperties`, `CompositeDiscoveryClient` · `spring-cloud-dependencies` 2026.0.1 POM
- 실행 확인: 부품 바꾸기(설정 파일 · Eureka 서버와 클라이언트), 안 맞는 트레인, 검사기 끄기, 버전을 섞은 네 조합, Maven 속성 덮어쓰기
- 실행하지 않은 것: 4.6의 쿠버네티스 비교는 문서를 바탕으로 정리했어요. [[20-12_Spring_Cloud_Kubernetes|20-12]]에서 더 자세히 봐요

---

⬅️ 이전: [[20-01_모놀리스_vs_마이크로서비스|20-01 모놀리스 vs 마이크로서비스]] · 🗺 [[20-00_Spring_Cloud_개요|파트 지도]] · ➡️ 다음: [[20-03_Spring_Cloud_Config|20-03 Spring Cloud Config]]
