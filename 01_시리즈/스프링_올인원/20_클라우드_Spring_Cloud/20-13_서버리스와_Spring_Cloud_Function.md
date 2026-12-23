---
id: "20-13"
title: "서버리스와 Spring Cloud Function"
part: "20 Spring Cloud와 마이크로서비스"
track: "클라우드"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-12-23
versions: "Spring Cloud 2026.0 (Function 5.1) · Spring Boot 4.2 (예제는 5.1.1 · Boot 4.2.1 · AWS Lambda Java 21 이미지와 에뮬레이터 · GraalVM 25.0.2에서 실행 확인)"
tags: [spring, spring/cloud]
---

# 20-13. 서버리스와 Spring Cloud Function

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 스프링 코드를 AWS Lambda 같은 서버리스로 실행하려면?
>
> 이 장을 마치면,
> - 업무 함수를 고치지 않고 Lambda에 올리는 방법을 알아요
> - 첫 호출이 왜 느린지, 네 가지 방법으로 얼마나 줄어드는지 숫자로 말할 수 있어요
> - 스냅샷으로 되살릴 때 **난수가 똑같아지는** 사고를 막을 수 있어요
> - 이 일이 서버리스에 맞는지 아닌지 판단할 수 있어요
>
> ⏱ 40분 · 난이도 🟡 실무 · 선수 지식: [[17-08_Spring_Cloud_Stream_Function|17-08 Spring Cloud Function 기본]], [[16-07_AOT와_네이티브_이미지|16-07 AOT와 네이티브 이미지]] · 📌 기준 Spring Cloud 2026.0 · Boot 4.2 (확인 2026-12-23)

> **한 줄 요약**: 서버리스는 서버가 없는 게 아니라 **일이 있을 때만 켜지는** 거예요. 그래서 "켜지는 시간"이 성능의 전부가 되고, 스프링에서는 그걸 줄이는 방법이 이 장의 핵심이에요.

🗺 **지금 어디쯤?** `클라우드` › `20 Spring Cloud와 마이크로서비스` › **서버리스** — 이 파트의 마지막이에요. [[20-12_Spring_Cloud_Kubernetes|20-12]]가 서버를 잘 다루는 법이었다면, 여기서는 서버를 아예 안 다루는 법을 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 | 카페로 치면 |
|---|---|---|
| **서버리스 함수** | 요청이 오면 켜져서 일하고, 없으면 꺼지는 코드 | 손님이 올 때만 여는 팝업 매대 |
| **실행 환경** | 함수가 도는 작은 가상 컴퓨터 하나 | 매대 하나 |
| **콜드 스타트** | 새 실행 환경을 켜느라 첫 요청이 늦는 것 | 매대 펴고 기계 예열하는 시간 |
| **웜 스타트** | 켜져 있던 환경이 바로 일하는 것 | 이미 예열된 매대 |
| **어댑터** | 클라우드의 호출 방식과 내 함수를 이어 주는 부품 | 어느 나라 콘센트에도 맞는 변환 플러그 |
| **SnapStart** | 켜진 상태를 사진 찍어 두고 되살리는 Lambda 기능 | 다 차려 놓은 매대를 통째로 복사 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

카페가 하루에 한 번 정산 파일을 받아요. 처리는 20초면 끝나요. 이걸 위해 서버 한 대를 24시간 켜 두면, 하루의 **99.98%** 동안 돈만 내요.

반대 상황도 있어요. 신메뉴 이벤트로 사진 업로드가 1분 동안 평소의 200배 몰려요. 서버를 200배로 늘리는 건 1분 안에 안 돼요.

서버리스는 두 상황을 같은 방법으로 풀어요. 요청이 없으면 0대, 몰리면 요청 수만큼 켜요. 돈은 **요청 수 × 걸린 시간 × 메모리**로만 내요.

그런데 스프링 앱에는 문제가 하나 있어요. 켜지는 데 몇 초가 걸리거든요. 서버를 하루 한 번 켤 때는 아무도 신경 안 쓰던 시간이, 여기서는 **손님이 기다리는 시간**이 돼요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 일반 서버는 **상설 매장**이에요. 손님이 없어도 불을 켜 두죠. 서버리스는 **팝업 매대**예요. 손님이 오면 펴고, 한동안 안 오면 접어요. 매대를 펴는 데 11초가 걸리면 첫 손님은 떠나요. 그래서 접이식 매대(네이티브)를 쓰거나, 다 차린 매대를 복사해(스냅샷) 꺼내요.
>
> **비유와 실제가 다른 점**: 매대 하나에 직원이 여러 명이면 손님 여럿을 동시에 받지만, 기본 Lambda의 실행 환경은 **한 번에 딱 한 명**만 받아요. 손님 100명이 동시에 오면 매대 100개를 펴요. 그래서 "톰캣 스레드 200개"라는 감각을 버려야 해요(7절).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 실행 환경의 일생

```mermaid
stateDiagram-v2
  [*] --> 켜기: 요청이 왔는데 쉬는 환경이 없음
  켜기 --> 처리: 스프링 시작 (콜드 스타트)
  처리 --> 얼림: 응답을 돌려줌
  얼림 --> 처리: 다음 요청 (웜 스타트)
  얼림 --> [*]: 한동안 요청 없음
```

"얼림"이 중요해요. 응답을 돌려준 순간 **CPU가 멈춰요**. 뒤에서 돌던 `@Async` 작업도 그 자리에서 얼고, 다음 요청이 올 때 이어지거나 영영 사라져요.

AWS는 실제 운영에서 콜드 스타트가 **호출의 1%보다 적다**고 해요. 자주 불리면 드물고, 가끔 불리면 거의 매번이에요.

### 4.2 함수는 그대로, 어댑터만 바꿔요

[[17-08_Spring_Cloud_Stream_Function|17-08]]에서 본 그 함수예요. 메시지 대신 Lambda가 부를 뿐이에요.

```mermaid
flowchart LR
  L["AWS Lambda"] -->|FunctionInvoker| F["Function&lt;Order, Receipt&gt;"]
  Z["Azure Functions"] -->|adapter-azure| F
  G["Google Cloud Functions"] -->|adapter-gcp| F
  H["HTTP"] -->|function-web| F
```

| 클라우드 | 의존성 | 다른 점 |
|---|---|---|
| **AWS** | `spring-cloud-function-adapter-aws` | 핸들러에 `FunctionInvoker`만 적으면 끝. 내 코드에 AWS가 안 보여요 |
| **Azure** | `…-adapter-azure` | Azure 애노테이션을 붙인 클래스를 하나 만들어야 해요. Boot 플러그인의 패키징을 꺼요 |
| **Google** | `…-adapter-gcp` | 패키징할 때 Boot 플러그인에 어댑터를 넣어요 |

### 4.3 웹 앱을 통째로 올릴 수도 있어요

컨트롤러가 잔뜩인 기존 앱이라면 함수로 다시 짜지 않고 변환기를 앞에 세우기도 해요. AWS의 `aws-serverless-java-container`(Boot 4용 모듈이 따로 있어요)나 `spring-cloud-function-adapter-azure-web`이에요. 옮기기는 쉽지만 앱 전체가 켜져야 하니 콜드 스타트는 더 길어요.

---

## 5. 🟡 코드로 보기

AWS가 배포하는 Lambda용 Java 21 이미지와 그 안의 에뮬레이터로 실행했어요. 진짜 AWS는 켜는 동안의 CPU나 디스크가 달라서 **절대값은 다를 수 있어요**. 비율을 봐 주세요.

### 5.1 함수와 배포 설정 (실행 확인)

```java
@SpringBootApplication
public class CafeFunctions {
    record Order(String id, String menu, int qty) {}
    record Receipt(String orderId, int total) {}

    @Bean
    Function<Order, Receipt> receipt(PriceList prices) {
        return order -> new Receipt(order.id(), prices.of(order.menu()) * order.qty());
    }
}
```

```yaml
# AWS SAM
Handler: org.springframework.cloud.function.adapter.aws.FunctionInvoker::handleRequest
Runtime: java21
MemorySize: 1769
Environment: { Variables: { MAIN_CLASS: cafe.CafeFunctions } }
```

```text
$ curl -d '{"id":"o-1","menu":"latte","qty":2}' http://localhost:9000/2015-03-31/functions/function/invocations
{"orderId":"o-1","total":10000}
```

함수가 여러 개면 `spring.cloud.function.definition`으로 하나를 고르거나, 같은 JAR를 함수마다 다른 환경 변수로 배포해요.

### 5.2 첫 호출은 얼마나 느릴까 (실행 확인)

Lambda는 메모리를 정하면 CPU를 **비례해서** 줘요. 1,769MB가 CPU 한 개예요. 그래서 메모리별로 재 봤어요(세 번 중 가운데 값).

| 방법 | 512MB | 1,024MB | 1,769MB |
|---|---|---|---|
| 스프링 부트 + 함수 | **11.6초** | 5.2초 | 3.0초 |
| 함수형 등록(5.3) | 7.4초 | 3.4초 | 1.9초 |
| 스프링 없이 자바만 | 1.5초 | 0.7초 | 0.4초 |
| **네이티브 이미지** | **0.14초** | 0.07초 | 0.07초 |
| 켜진 뒤의 호출(모두) | 0.004~0.014초 | 0.004초 | 0.004초 |

세 가지가 보여요.

- 메모리를 아끼려고 512MB로 내리면 **CPU도 같이 줄어서** 첫 호출이 네 배 느려져요. 시간으로 돈을 내니 싸지지도 않아요.
- 자바가 느린 게 아니에요. 켜진 뒤에는 모두 같아요. **시작할 때 클래스를 읽고 스프링을 조립하는 일**이 느려요.
- 네이티브는 80배 빨라요. 대신 빌드가 2분 45초, 메모리 4.3GB였어요(CPU 4개).

### 5.3 함수형 등록: 자동 구성을 건너뛰기 (실행 확인)

```java
@SpringBootConfiguration
public class CafeFunctions implements ApplicationContextInitializer<GenericApplicationContext> {
    @Override
    public void initialize(GenericApplicationContext context) {
        context.registerBean("receipt", FunctionRegistration.class,
            () -> new FunctionRegistration<>(new ReceiptFunction()).type(ReceiptFunction.class));
    }
}
```

`@Bean`과 컴포넌트 스캔, 자동 구성을 안 쓰니 3분의 1쯤 빨라져요. 대신 `DataSource` 같은 것도 직접 등록해야 해요. DB를 쓰는 순간 장점이 줄어서, 요즘은 아래 두 방법을 먼저 봐요.

### 5.4 스냅샷: 다 켜진 상태를 복사하기 (실행 확인)

Lambda의 **SnapStart**는 버전을 배포할 때 한 번 켜서 메모리를 사진 찍고, 새 환경이 필요하면 사진을 되살려요. 로컬에서는 비슷한 원리의 CRaC를 지원하는 JDK로 흉내 냈어요.

```text
보통 시작       7,060ms
사진에서 복원     295ms   352ms   252ms
```

20배 넘게 빨라졌어요. 설정 하나면 되니 자바 함수라면 **가장 먼저** 해 볼 방법이에요. 자바 관리형 런타임은 추가 요금도 없어요.

그런데 같은 사진에서 되살린 세 개를 비교해 보면 이래요.

```text
복원 1  static 번호=aa634be7   Random=503   UUID=8b7dad62   afterRestore에서 만든 번호=d121c0cf
복원 2  static 번호=aa634be7   Random=503   UUID=84cc7a8a   afterRestore에서 만든 번호=d2d9fc80
복원 3  static 번호=aa634be7   Random=503   UUID=4540e936   afterRestore에서 만든 번호=7572bdb8
```

**시작할 때 만든 번호가 모두 같아요.** `new Random()`도 똑같은 숫자를 내요. 쿠폰 번호를 이걸로 만들면 서로 다른 손님이 같은 번호를 받아요. `UUID.randomUUID()`는 안전한 난수를 써서 달랐어요.

되살아난 직후에 할 일은 훅에 적어요.

```java
@Component
class ConnectionRefresher implements org.crac.Resource {
    @Override public void beforeCheckpoint(Context<? extends Resource> c) { /* 연결 닫기 */ }
    @Override public void afterRestore(Context<? extends Resource> c)    { /* 번호 새로 만들기, 토큰 새로 받기 */ }
    ConnectionRefresher() { Core.getGlobalContext().register(this); }
}
```

> [!example] 🧪 직접 해보기
> 사진을 찍기 전에 함수를 한 번 불러 두는 것(프라이밍)을 빼고 복원해 보세요. 복원 뒤 첫 호출이 얼마나 느려지나요? 왜일까요?

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "서버리스는 무조건 싸다"
> **왜 그렇게 생각하기 쉬울까?** 안 쓰면 0원이니까요.
> ✅ **사실**: 하루 종일 꾸준히 바쁜 API라면 같은 일을 하는 서버보다 비싼 경우가 많아요. 게다가 2025년 8월부터는 **켜지는 시간도** 요금에 들어가요. 띄엄띄엄 오거나 갑자기 몰리는 일일 때 싸요.

> [!failure] ❌ 오해 2: "자바는 서버리스에 못 쓴다"
> **왜 그렇게 생각하기 쉬울까?** 5.2의 11.6초를 보면 그럴듯해요.
> ✅ **사실**: 메모리를 제대로 주고 SnapStart를 켜면 대부분의 API에 쓸 만해요. 그리고 비동기 작업(파일 처리, 이벤트 소비)은 첫 호출이 3초 걸려도 **아무도 기다리지 않아요**. 줄일 필요가 있는지부터 물어보세요.

> [!failure] ❌ 오해 3: "클라우드에 묶이지 않는다"
> **왜 그렇게 생각하기 쉬울까?** 함수 코드에 AWS가 안 보이니까요.
> ✅ **사실**: 코드는 옮길 수 있어요. 하지만 트리거, 권한, 배포 설정, 재시도 규칙은 클라우드마다 다르고 그게 일의 절반이에요. 어댑터의 진짜 이득은 옮기기보다 **로컬에서 그냥 함수로 테스트하기**예요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 함수가 몰리자 DB가 죽었다
> **증상**: 이벤트가 시작되자 `too many connections`가 나고, 멀쩡하던 다른 서비스까지 멈춰요.
> **원인**: 환경 하나가 요청 하나만 받아요. 동시에 500건이면 환경 500개, 각자 HikariCP 기본 풀 10개면 **연결 5,000개**예요. 게다가 10개 중 9개는 평생 쓸 일이 없어요.
> **해결**: 풀 크기를 **1**로 줄이고, 앞에 연결을 모아 주는 프록시(RDS Proxy 등)를 두고, 함수의 **최대 동시 실행 수를 제한**해요. 연결이 필요 없는 저장소(DynamoDB 등)가 서버리스와 잘 맞는 이유이기도 해요.

> [!warning] ⚠️ 함정 2: `@Async`로 보낸 메일이 가끔 안 간다
> **증상**: 응답은 성공인데 메일이 몇 분 뒤에 오거나 안 와요.
> **원인**: 응답과 함께 환경이 얼었어요(4.1). 다음 요청이 와야 녹아요.
> **해결**: 응답하기 **전에** 끝내거나, 큐에 넣고 다른 함수가 처리하게 해요. 모아 보내는 로그와 메트릭도 같은 이유로 사라질 수 있으니 응답 전에 비워요.

> [!warning] ⚠️ 함정 3: 되살아난 함수가 옛 연결과 옛 토큰을 쓴다
> **증상**: SnapStart를 켠 뒤 첫 요청에서만 `Connection reset`이나 401이 나요.
> **원인**: 사진 속의 DB 연결은 이미 끊긴 연결이고, 시작할 때 받은 토큰은 며칠 전 것이에요.
> **해결**: `beforeCheckpoint`에서 닫고 `afterRestore`에서 새로 만들어요. 만료되는 값은 시작할 때가 아니라 **쓸 때** 확인해요.

> [!warning] ⚠️ 함정 4: 켜는 데 10초가 넘어 두 번 켠다
> **증상**: 첫 호출이 이상하게 20초 가까이 걸려요.
> **원인**: Lambda는 켜는 단계에 10초만 줘요. 넘으면 첫 요청이 왔을 때 **처음부터 다시** 켜요. 5.2의 512MB처럼 11.6초가 걸리는 함수라면 걸려들어요(에뮬레이터에는 이 제한이 없어서 11.6초로 끝났어요).
> **해결**: 메모리를 늘려요. SnapStart를 쓰면 이 제한이 15분으로 늘어나요. 급한 대로는 `FUNCTION_INVOKER_LATE_INITIALIZATION=true`로 스프링을 첫 요청 때 켜게 할 수 있어요.

### 콜드 스타트를 줄이는 순서

1. **메모리**를 1~2GB로 올려 재 봐요. 설정 한 줄이에요.
2. 안 쓰는 의존성을 빼요. `web`, `actuator`는 함수에 필요 없을 때가 많아요.
3. **SnapStart**를 켜요. 단, 게시된 버전에서만 되고, `/tmp`가 512MB를 넘거나 EFS를 쓰면 안 돼요.
4. 그래도 부족하면 **네이티브 이미지**. 빠른 대신 빌드와 디버깅이 어려워져요([[16-07_AOT와_네이티브_이미지|16-07]]).
5. 한 번도 느리면 안 된다면 **미리 켜 두기**(프로비저닝된 동시성). 이쯤이면 "그냥 서버를 둘까?"도 물어보세요.

### 언제 적합할까

| 잘 맞아요 | 안 맞아요 |
|---|---|
| 파일이 올라오면 처리하기 | 하루 종일 꾸준한 트래픽의 API |
| 하루 몇 번 도는 작업 | 15분 넘게 걸리는 배치([[18-01_배치_처리와_Spring_Batch\|18-01]]) |
| 갑자기 수백 배 몰리는 이벤트 | 연결을 오래 유지하는 웹소켓, 스트림 |
| 외부 웹훅 받기 | DB 트랜잭션이 많은 핵심 업무 |

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 스프링은 언제 켜질까 (펼치기)
> ```java
> public FunctionInvoker(String functionDefinition) {
>     this.functionDefinition = functionDefinition;
>     String lateInitialization = System.getenv("FUNCTION_INVOKER_LATE_INITIALIZATION");
>     if (!StringUtils.hasText(lateInitialization) || !Boolean.parseBoolean(lateInitialization)) {
>         this.start();                              // 생성자에서 스프링을 켠다
>     }
> }
> ```
> **생성자**에서 켜는 게 핵심이에요. Lambda는 핸들러를 만드는 일을 "켜는 단계"로 치고, SnapStart는 그 단계가 끝난 뒤 사진을 찍어요. 그래서 스프링이 다 켜진 상태가 사진에 담겨요. 만약 첫 요청에서 켠다면 SnapStart는 아무 효과가 없겠죠. 함정 4의 환경 변수를 SnapStart와 **함께 쓰면 안 되는** 이유예요.
>
> `start()` 안에서는 `--spring.main.web-application-type=none`을 강제로 넣어요. 톰캣은 켜지지 않아요.
>
> 📁 `spring-cloud-function-adapter-aws/.../FunctionInvoker.java`

> [!info]- 🔬 소스 코드로 확인 2 — 네이티브는 다른 길로 가요 (펼치기)
> 네이티브 이미지에는 JVM이 없어서 Lambda의 자바 런타임을 못 써요. 대신 앱이 직접 Lambda에게 **일감을 달라고 물어봐요**. `CustomRuntimeEventLoop`이 하는 일이에요.
> ```java
> while (this.isRunning()) {
>     ResponseEntity<String> response = this.pollForData(rest, requestEntity);   // 다음 일감
>     Object functionResponse = function.apply(requestMessage);                  // 내 함수
>     rest.exchange(RequestEntity.post(URI.create(invocationUrl)) …);            // 결과 보고
> }
> ```
> Lambda의 정체가 이거예요. "함수를 호출해 준다"고 하지만 안에서는 함수가 **일감을 가지러 가요**. 줄이 하나라 한 번에 하나만 처리하는 이유도 보여요.
>
> 📁 `spring-cloud-function-adapter-aws/.../CustomRuntimeEventLoop.java`

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 어떻게 바뀌어 왔나
> | 시기 | 바뀐 것 |
> |---|---|
> | 2014~2015 | AWS Lambda 공개, 이듬해 자바 지원 |
> | 2017 | Spring Cloud Function 첫 공개 |
> | 2022 | Lambda SnapStart. 자바부터 |
> | 2025년 8월 | 켜는 시간도 모든 구성에서 요금에 포함 |
> | 2025년 11월 | Java 25 런타임. JVM의 AOT 캐시가 기본으로 켜짐 |
> | 2026 · 2026.0 | Function의 RSocket, gRPC 모듈 폐기 예정 |

> [!quote] 📜 설계 이야기 — "한 번에 하나"가 흔들리고 있어요
> 요청마다 환경 하나라는 규칙은 격리가 쉽고 이해하기 쉬웠어요. 하지만 DB 답을 기다리는 동안에도 환경 하나를 통째로 차지하는 건 낭비예요. 그래서 AWS는 여러 요청을 함께 받는 형태를 더하고 있어요. **Managed Instances**는 자바에서 CPU당 기본 32개를 동시에 받고, 2026년 10월에 나온 **Web Functions**는 HTTP 서버를 그대로 올려요(처음엔 Node.js만 지원해요). 이런 곳에서는 `static` 변수를 여럿이 함께 써요. 지금 짜는 함수도 **스레드 안전하게** 만들어 두면 나중에 편해요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 함수는 그대로 두고 어댑터만 바꿔요.
> - 첫 호출: 부트 3.0초, 스냅샷 복원 0.3초, 네이티브 0.07초. 켜진 뒤에는 모두 같아요.
> - 메모리를 줄이면 CPU도 줄어요. 512MB가 가장 싸지 않아요.
> - 스냅샷에서는 시작할 때 만든 번호와 `Random`이 **모두 같아져요**.
> - 환경 하나에 요청 하나. DB 풀은 1.
> - 응답하면 얼어요. 뒤로 미룬 일은 큐에 넣어요.
> - 🔑 **한 문장 암기**: "**서버리스의 성능은 켜지는 시간이고, 서버리스의 함정은 얼리고 복사하는 순간에 있다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[17-08_Spring_Cloud_Stream_Function|17-08 Spring Cloud Function 기본]], [[16-07_AOT와_네이티브_이미지|16-07 AOT와 네이티브 이미지]], [[08-01_JDBC와_커넥션_풀|08-01 커넥션 풀]]
- 이 장과 이어지는 개념: [[20-12_Spring_Cloud_Kubernetes|20-12 Spring Cloud Kubernetes]], [[22-04_성능_튜닝_체크리스트|22-04 성능 튜닝]]

---

## 11. 🏋️ 연습 문제

**문제 1. (예측하기)** 함수 하나가 평균 100ms 걸리고, 1초에 300건이 고르게 와요. 실행 환경은 대략 몇 개가 떠 있을까요? DB 응답이 느려져 1초씩 걸리면요?

> [!success]- 정답과 해설
> 동시에 처리 중인 수는 `초당 요청 × 걸리는 시간`이에요. 300 × 0.1 = **30개**, 느려지면 300 × 1 = **300개**예요. DB가 느려지면 환경이 열 배로 늘고, 연결도 열 배가 되어 DB가 더 느려져요. 최대 동시 실행 수를 제한해 두지 않으면 스스로 불을 키우는 구조예요.

**문제 2. (설계)** 손님이 올린 사진을 세 가지 크기로 줄이는 기능이에요. 평소 하루 100장, 이벤트 날은 10분에 5만 장이에요. 어떻게 만들까요? 콜드 스타트는 얼마나 신경 써야 할까요?

> [!success]- 정답과 해설
> 업로드 이벤트를 큐로 받고 함수가 꺼내 처리해요. 손님은 "올렸어요"만 보면 되니 첫 호출 3초는 **문제가 아니에요**. 스프링 부트 그대로 써도 돼요. 같은 사진이 두 번 올 수 있으니 결과 파일 이름을 원본과 크기로 정해 덮어쓰게(멱등) 만들고, 실패는 DLQ로 보내요. 이미지 처리는 CPU를 쓰니 메모리를 넉넉히 줘요.

**문제 3. (디버깅)** SnapStart를 켠 다음 날, 서로 다른 주문 두 건이 같은 영수증 번호를 받았어요. 코드는 `static final Random RANDOM = new Random();`에 `"R" + RANDOM.nextInt(1_000_000)`이에요. 설명하고 고쳐 보세요.

> [!success]- 정답과 해설
> `Random`이 사진을 찍기 전에 만들어져서 씨앗까지 복사됐어요. 되살아난 환경이 모두 **같은 순서의 숫자**를 내요. `SecureRandom`이나 `UUID.randomUUID()`로 바꾸면 돼요. 그런데 백만 개 중 무작위는 SnapStart가 없어도 천 건쯤 되면 겹치기 시작해요. 번호의 유일함은 난수가 아니라 **DB의 유니크 제약이나 시퀀스**로 지키는 게 맞아요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 콜드 스타트란 무엇이고 스프링 애플리케이션에서 어떻게 줄이나요?
> 새 실행 환경을 준비하면서 런타임과 애플리케이션을 초기화하는 지연입니다. 메모리를 늘려 CPU를 확보하고, 불필요한 의존성을 제거하고, SnapStart로 초기화된 상태를 복원합니다. 더 짧아야 하면 네이티브 이미지나 프로비저닝된 동시성을 사용합니다.
> ↳ **꼬리 질문**: SnapStart의 주의점은요? → 초기화 때 만든 고유값과 난수 상태가 모든 환경에 복제되고, 네트워크 연결과 임시 자격 증명이 낡습니다. 복원 후 훅에서 다시 만들어야 합니다.

> [!question]- Q. 서버리스 함수에서 관계형 DB를 쓸 때 주의할 점은 무엇인가요?
> 기본 모델은 환경당 요청 하나라 동시 요청 수만큼 연결이 늘어납니다. 풀 크기를 1로 줄이고 연결 프록시를 사용하며 최대 동시 실행 수를 제한해 데이터베이스를 보호합니다.

> [!question]- Q. 어떤 작업에 서버리스가 적합하지 않나요?
> 꾸준히 높은 트래픽은 상시 서버가 경제적이고, 15분을 넘는 작업이나 긴 연결은 제약에 걸립니다. 응답 후 백그라운드 작업에 의존하는 구조나 지연 시간 변동을 허용하지 않는 핵심 API도 신중해야 합니다.

---

## ✅ 셀프 체크

- [ ] 메모리별 첫 호출 시간을 재 보고 정했다
- [ ] 시작할 때 만드는 번호, 난수, 토큰, 연결이 있는지 찾아봤다
- [ ] 최대 동시 실행 수와 DB 최대 연결 수를 함께 계산했다
- [ ] 응답한 뒤에 도는 작업이 없다

## 📚 참고 자료

- [Spring Cloud Function: AWS](https://docs.spring.io/spring-cloud-function/reference/adapters/aws-intro.html) · [Lambda SnapStart](https://docs.aws.amazon.com/lambda/latest/dg/snapstart.html) · [실행 환경의 생명 주기](https://docs.aws.amazon.com/lambda/latest/dg/lambda-runtime-environment.html) · [INIT 과금 변경](https://aws.amazon.com/blogs/compute/aws-lambda-standardizes-billing-for-init-phase/) · [Managed Instances의 자바](https://docs.aws.amazon.com/lambda/latest/dg/lambda-managed-instances-java-runtime.html) · [Web Functions 발표](https://aws.amazon.com/blogs/aws/announcing-aws-lambda-web-functions-for-fast-consistent-web-app-performance-anywhere/)
- 소스 대조: `spring-cloud-function-adapter-aws` 5.1.1 — `FunctionInvoker`, `CustomRuntimeInitializer`, `CustomRuntimeEventLoop`
- 실행 확인: `amazon/aws-lambda-java:21` 이미지의 에뮬레이터에서 네 가지 방식을 메모리 세 단계로(CPU를 비율대로 제한), GraalVM 25.0.2 네이티브 빌드와 커스텀 런타임, CRaC JDK의 사진과 복원 세 번
- 실행하지 않은 것: 실제 AWS 계정에서의 SnapStart와 요금, Azure와 Google 어댑터, `aws-serverless-java-container`, 함정 1~3의 재현(원리와 공식 문서 기준)

---

⬅️ 이전: [[20-12_Spring_Cloud_Kubernetes|20-12 Spring Cloud Kubernetes와 클라우드 네이티브]] · 🗺 [[20-00_Spring_Cloud_개요|파트 지도]] · ➡️ 다음: [[21-01_LLM_애플리케이션_기초|21-01 LLM 애플리케이션 기초]]
