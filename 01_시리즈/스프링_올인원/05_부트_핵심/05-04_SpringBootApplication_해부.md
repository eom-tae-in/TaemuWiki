---
id: "05-04"
title: "@SpringBootApplication 해부"
part: "05 Spring Boot 핵심"
track: "부트"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-11-05
versions: "Spring Framework 7.0 · Spring Boot 4.1 (예제는 Boot 4.1.1 · JDK 21에서 실행 확인)"
tags: [spring, spring/boot]
---

# 05-04. @SpringBootApplication 해부

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 이 애노테이션 하나에는 무엇이 들어 있을까?
>
> 이 장을 마치면,
> - `@SpringBootApplication`이 세 애노테이션과 두 제외 필터의 묶음이라는 것을 **소스로 설명할 수 있어요**
> - 메인 클래스가 맡는 역할(1차 소스 · 패키지 기준점 · 테스트 기준점)을 알고 **위치와 내용을 정할 수 있어요**
> - `exclude` · `excludeName` · `spring.autoconfigure.exclude` 중 상황에 맞는 방법으로 자동 구성을 **끌 수 있어요**
> - 메인 클래스에 `@ComponentScan`을 직접 붙이거나 옛 이름으로 제외할 때 생기는 문제를 **찾아 고칠 수 있어요**
> - 컴포넌트 스캔 패키지와 자동 구성 패키지(`@AutoConfigurationPackage`)의 차이를 **설명할 수 있어요**
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[02-06_컴포넌트_스캔|02-06 컴포넌트 스캔]], [[02-13_Import와_Enable_원리|02-13 @Import와 @Enable*]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-11-05)

> **한 줄 요약**: `@SpringBootApplication`은 **`@SpringBootConfiguration`(설정 클래스 표시) + `@EnableAutoConfiguration`(자동 구성 켜기) + `@ComponentScan`(제외 필터 두 개를 단 스캔)**을 묶은 합성 애노테이션이고, 셋 모두 **메인 클래스의 패키지**를 기준점으로 삼아요.

🗺 **지금 어디쯤?** `스프링 부트` › `05 Spring Boot 핵심` › **@SpringBootApplication 해부** — 앞 장에서 스타터가 클래스패스에 무엇을 넣는지 봤어요. 이 장에서는 그 클래스패스로 앱을 조립하라고 지시하는 **메인 클래스의 애노테이션**을 열어 봐요. 다음 장에서는 그 지시로 켜진 자동 구성이 후보를 어떻게 고르는지 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **메타 애노테이션(meta-annotation)** | 애노테이션 선언 위에 붙은 애노테이션. `@Service` 안의 `@Component`처럼 '속에 든' 애노테이션 |
| **합성 애노테이션(composed annotation)** | 여러 메타 애노테이션을 하나로 묶은 애노테이션. 붙이면 안에 든 것을 모두 붙인 것처럼 동작해요 |
| **`@AliasFor`** | 합성 애노테이션의 속성 값을 안쪽 애노테이션의 속성으로 **넘겨 주는** 표시 |
| **메인 클래스 · 1차 소스(primary source)** | `main()`이 있는 클래스 / `run()`에 넘겨 **가장 먼저 등록되는** 설정 클래스. 보통 같은 클래스예요 |
| **자동 구성(auto-configuration)** | 클래스패스와 설정값을 보고 빈을 대신 등록하는 Boot의 설정 클래스들 ([[05-05_자동_구성의_원리\|05-05]]) |
| **자동 구성 패키지** | 메인 클래스의 패키지를 기록해 둔 값. JPA 엔티티·Spring Data 리포지토리를 찾는 **기본 위치**예요 |
| **제외 필터(exclude filter)** | 컴포넌트 스캔 후보 중 "이건 등록하지 마"를 고르는 `TypeFilter` ([[02-06_컴포넌트_스캔\|02-06]]) |
| **테스트 슬라이스(test slice)** | `@WebMvcTest`처럼 앱의 한 계층만 띄우는 테스트 ([[11-04_SpringBootTest와_슬라이스_테스트\|11-04]]) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**를 Boot 1.0(2014)으로 시작했다면 메인 클래스는 이렇게 생겼어요.

```java
@Configuration               // ① 이 클래스도 설정 클래스다
@EnableAutoConfiguration     // ② 클래스패스를 보고 알아서 조립해라
@ComponentScan               // ③ 이 패키지 아래 @Component를 찾아라
public class CafeApplication {
    public static void main(String[] args) {
        SpringApplication.run(CafeApplication.class, args);
    }
}
```

①②③은 거의 모든 앱에 똑같이 붙었고, 문제도 함께 쌓였어요.

1. **하나만 빠져도 증상이 제각각** — ③이 빠지면 "빈이 없다", ②가 빠지면 "DataSource가 없다"로 나타나 원인을 찾기 어려워요.
2. **스캔이 자동 구성을 삼킨다** — 스캔 범위 안에 자동 구성 클래스가 있으면 ③이 그것을 **일반 설정**으로 등록해요. "사용자 설정 다음에, 조건대로"라는 자동 구성의 약속이 깨져요.
3. **테스트가 '앱의 설정'을 찾을 표식이 없다** — `@Configuration`은 수십 개라 어느 것이 시작점인지 모르고, 테스트용으로 스캔을 좁힐 통로도 없었어요.

**해결 아이디어**: 셋을 **하나의 합성 애노테이션**으로 묶고, 2번과 3번의 해법(제외 필터, 테스트용 표식)까지 미리 넣어 두자. 그게 Boot 1.2의 `@SpringBootApplication`이고, 1.4~1.5에 지금 모습이 됐어요(9장).

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> `@SpringBootApplication`은 개점할 때 **카페 매니저**(컨테이너)에게 건네는 **개점 신청서 한 장**이에요. 세 항목이 미리 체크돼 있어요.
> 1. "이 신청서 자체도 운영 지침서로 써 주세요" — `@SpringBootConfiguration`
> 2. "본사의 **표준 매장 세팅 키트**를 들여와 주세요" — `@EnableAutoConfiguration`
> 3. "**이 건물(패키지) 안**에서 명찰(`@Component`) 단 직원을 모두 명단에 올려 주세요" — `@ComponentScan`
>
> 3번에는 단서가 둘 붙어 있어요. "키트 상자 속 장비 설명서는 직원 명단에 올리지 마세요"(`AutoConfigurationExcludeFilter`)와 "점검일에는 점검관의 제외 명단을 따르세요"(`TypeExcludeFilter`). 키트에서 특정 장비를 빼 달라는 칸(`exclude`)도 있어요. **매장 주소**(메인 클래스 패키지)는 직원을 찾는 범위이자 창고(JPA 엔티티)를 찾는 기준이에요.
>
> **비유와 실제가 다른 점**: 종이 신청서는 한 항목을 고쳐 써도 단서가 남지만, 메인 클래스에 `@ComponentScan`을 따로 붙이면 3번 항목이 통째로 바뀌어 **단서 두 개도 사라져요**(7장 함정 1). 또 신청서의 주소는 하나지만 실제로는 '직원을 찾는 범위'(`scanBasePackages`)와 '창고 기준 주소'(자동 구성 패키지)가 **따로 움직여요**(6장 오해 2).

---

## 4. 🟢 핵심 개념과 동작 원리

```mermaid
flowchart TB
    SBA["@SpringBootApplication<br>메인 클래스에 하나"]
    SBA --> SBC["@SpringBootConfiguration"]
    SBA --> EAC["@EnableAutoConfiguration"]
    SBA --> CS["@ComponentScan<br>excludeFilters:<br>TypeExcludeFilter · AutoConfigurationExcludeFilter"]
    SBC --> CONF["@Configuration<br>설정 클래스로 해석"]
    EAC --> ACP["@AutoConfigurationPackage<br>@Import(AutoConfigurationPackages.Registrar)"]
    EAC --> IMP["@Import(AutoConfigurationImportSelector)<br>자동 구성 후보 → 05-05"]
    CS --> SCAN["메인 클래스 패키지부터<br>하위 전부 스캔 → 02-06"]
```

컨테이너가 메인 클래스를 만나면 이 순서로 일이 일어나요.

1. **1차 소스로 등록** — `SpringApplication.run(CafeApplication.class, args)`가 메인 클래스를 **가장 먼저** 설계도로 등록해요(`run()` 전체는 [[05-06_SpringApplication_실행_과정|05-06]]).
2. **설정 클래스로 해석** — `refresh()` 5단계에서 `ConfigurationClassParser`가 메인 클래스를 읽어요. 속에 든 `@Configuration` 덕분이에요([[02-16_refresh_완전_해부|02-16]]).
3. **즉시 스캔** — `@ComponentScan`이 메인 클래스의 패키지(`cafe`)부터 하위를 **그 자리에서** 스캔해요. 후보는 두 제외 필터를 **먼저** 통과해야 해요.
4. **import 모으기** — `@AutoConfigurationPackage`의 등록기는 `cafe`를 **자동 구성 패키지**로 적어 두고, `AutoConfigurationImportSelector`는 `DeferredImportSelector`라서 **뒤로 미뤄져요**([[02-13_Import와_Enable_원리|02-13]]). 메인 클래스의 `@Bean` 메서드도 이 무렵 설계도가 돼요.
5. **자동 구성 들여오기** — 사용자 설정을 **모두** 읽은 뒤, 미뤄 둔 선택기가 후보에서 `exclude`한 것을 지우고 조건이 맞는 것만 들여와요. 후보 목록과 조건 평가는 [[05-05_자동_구성의_원리|05-05]]의 몫이에요.

### 4.1 세 애노테이션과 두 필터

| 구성 요소 | 속에 든 것 / 하는 일 |
|---|---|
| `@SpringBootConfiguration` | `@Configuration` + `@Indexed`. 설정 클래스이면서 테스트가 찾는 **'앱의 주 설정' 표식**. 자바독: 앱에는 "only ever include *one*" |
| `@EnableAutoConfiguration` | `@AutoConfigurationPackage` + `@Import(AutoConfigurationImportSelector)`. 자동 구성을 **켜고(opt-in)** 패키지를 기록 |
| `@ComponentScan` | 메인 클래스 패키지부터 스캔. 아래 두 필터가 붙어 있어요 |
| ↳ `AutoConfigurationExcludeFilter` | `@Configuration`이면서 `@AutoConfiguration`이 붙었거나 imports 파일에 적힌 클래스를 스캔에서 빼요. 자동 구성은 import로만, 사용자 설정 **다음에** 와야 하니까요 |
| ↳ `TypeExcludeFilter` | 컨테이너에 **미리 등록된** `TypeExcludeFilter` 빈들에게 판단을 맡겨요. 테스트가 `@TestConfiguration`·슬라이스 밖 컴포넌트를 빼는 통로예요 |

`@SpringBootTest`는 테스트의 패키지에서 **위로 거슬러 올라가며** 이 표식을 찾아요([[11-04_SpringBootTest와_슬라이스_테스트|11-04]]). `@Configuration`과의 차이는 이 표식뿐이에요.

### 4.2 속성 여섯 개

| 속성 | 넘겨받는 곳(`@AliasFor`) | 쓰임 |
|---|---|---|
| `exclude` · `excludeName` | `@EnableAutoConfiguration` | 자동 구성 끄기 (클래스 리터럴 / 이름 문자열) |
| `scanBasePackages` · `scanBasePackageClasses` | `@ComponentScan` | 스캔 시작 패키지. **엔티티·리포지토리 검색에는 영향 없음** |
| `nameGenerator` | `@ComponentScan` | 스캔한 빈의 이름 규칙 ([[02-06_컴포넌트_스캔\|02-06]]) |
| `proxyBeanMethods` | `@Configuration` | 메인 클래스 `@Bean`의 CGLIB 가로채기 ([[02-05_Configuration과_CGLIB\|02-05]]) |

`lazyInit` 같은 나머지 `@ComponentScan` 속성은 별칭이 없어 5.2처럼 풀어 써요. `@ConfigurationPropertiesScan`은 들어 있지 않아요([[05-08_ConfigurationProperties|05-08]]).

### 4.3 메인 클래스가 맡는 역할

| 역할 | 누가 메인 클래스를 보나 |
|---|---|
| 실행 시작점 · 1차 소스 | `main()` → `SpringApplication.run()`. 스캔과 자동 구성이 여기서 출발 |
| 패키지 기준점 | 스캔 시작 패키지 + 자동 구성 패키지(JPA 엔티티, Spring Data 리포지토리, Jackson 믹스인 검색) |
| 테스트 기준점 | `@SpringBootTest`·슬라이스 테스트가 찾는 `@SpringBootConfiguration` |
| 실행 JAR의 `Start-Class` | 빌드 플러그인이 `main()`이 있는 클래스 중 `@SpringBootApplication`이 붙은 것을 **우선** 골라 매니페스트에 적어요. 5.1의 JAR: `Start-Class: cafe.CafeApplication` ([[16-05_실행_가능한_JAR_구조\|16-05]]) |

그래서 Boot 문서는 메인 클래스를 **다른 클래스들보다 위의 루트 패키지**에 두라고 권해요. 테스트에도 그대로 쓰이니 **얇게** 유지해요(7장 함정 3).

---

## 5. 🟡 코드로 보기

> Boot 4.1.1 · JDK 21에서 실행했어요. 5.1~5.3은 `spring-boot-starter`, 5.4는 `spring-boot-starter-jdbc`만 넣었고 로그는 핵심 줄만 남겼어요.

### 5.1 최소 예제 — 애노테이션 하나를 열어 보기

```java
package cafe;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.core.annotation.MergedAnnotations;

@SpringBootApplication
public class CafeApplication {

    public static void main(String[] args) {
        MergedAnnotations.from(CafeApplication.class).stream()            // ① 메타 애노테이션까지 펼치기
                .filter(a -> a.getDistance() <= 2)
                .forEach(a -> System.out.println("  ".repeat(a.getDistance()) + "@" + a.getType().getSimpleName()
                        + (a.getMetaSource() == null ? "" : "  ← @" + a.getMetaSource().getType().getSimpleName())));

        var ctx = SpringApplication.run(CafeApplication.class, args);
        System.out.println("메인 빈 클래스: " + ctx.getBean(CafeApplication.class).getClass().getName());   // ②
        System.out.println("자동 구성 패키지: " + AutoConfigurationPackages.get(ctx));                     // ③
        System.out.println("orderService 등록? " + ctx.containsBean("orderService"));                      // ④
        System.out.println("applicationTaskExecutor 등록? " + ctx.containsBean("applicationTaskExecutor"));  // ⑤
        ctx.close();
    }
}
// cafe/order/OrderService.java: @Service public class OrderService {}

// 출력:
// @SpringBootApplication
//   @SpringBootConfiguration  ← @SpringBootApplication
//   @EnableAutoConfiguration  ← @SpringBootApplication
//   @ComponentScan  ← @SpringBootApplication
//     @Configuration  ← @SpringBootConfiguration
//     @Indexed  ← @SpringBootConfiguration
//     @AutoConfigurationPackage  ← @EnableAutoConfiguration
//     @Import  ← @EnableAutoConfiguration
// INFO … cafe.CafeApplication : Starting CafeApplication v0.0.1 using Java 21.0.12.1 …
// 메인 빈 클래스: cafe.CafeApplication
// 자동 구성 패키지: [cafe]
// orderService 등록? true
// applicationTaskExecutor 등록? true
```

① 스프링이 애노테이션을 읽을 때 쓰는 API예요. 들여쓰기는 **몇 단계 안쪽**인지, `←`는 **누가 데려왔는지**예요. 4장의 트리가 그대로 나와요.
② `@Configuration`인데도 **CGLIB 자식 클래스가 아니에요.** 인스턴스 `@Bean` 메서드가 없으면 가로챌 것이 없어 lite로 처리돼요(오해 3, 🧪 1번).
③ `@AutoConfigurationPackage`가 기록한, JPA가 엔티티를 찾는 기본 위치예요.
④ `@ComponentScan`이 `cafe.order.OrderService`를 찾았어요.
⑤ 등록한 적 없는 빈이에요. 자동 구성 `TaskExecutionAutoConfiguration`이 만들었어요.

### 5.2 풀어 쓰기 — 무엇을 직접 챙겨야 할까

```java
@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan(excludeFilters = {                                              // ① 필터를 직접
        @Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class),
        @Filter(type = FilterType.CUSTOM, classes = AutoConfigurationExcludeFilter.class) })
public class CafeApplication { /* 5.1과 같은 main() */ }
```

① 트리는 한 단계씩 얕아지지만(`@SpringBootConfiguration`부터 시작) **실행 결과 네 줄은 5.1과 같아요.** 풀어 쓰면 필터 두 개를 **직접** 적어야 해요.

### 5.3 실무 예제 — 사내 결제 자동 구성과 `exclude`

[[02-14_Conditional과_조건부_빈|02-14]]의 사내 결제 자동 구성(조건을 줄인 판)이 앱 패키지 아래(`cafe.payment`)에 있어요. 공통 모듈 패키지가 `cafe.*`인 멀티 모듈에서 생기는 모양이에요([[05-12_멀티_모듈_프로젝트|05-12]]). (`import` 생략)

```java
// cafe/payment/PaymentClient.java
public record PaymentClient(String provider) {}

// cafe/payment/CafePaymentAutoConfiguration.java
@AutoConfiguration                                         // ①
public class CafePaymentAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    PaymentClient paymentClient() { return new PaymentClient("toss"); }
}

// META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
// cafe.payment.CafePaymentAutoConfiguration              ② 자동 구성 후보로 등록

// CafeApplication의 main()에서 출력
System.out.println("결제 설정 빈 이름: " + Arrays.toString(ctx.getBeanNamesForType(CafePaymentAutoConfiguration.class)));
System.out.println("PaymentClient: " + ctx.getBeanProvider(PaymentClient.class).getIfAvailable());
```

메인 클래스의 애노테이션만 바꿔 가며 실행했어요.

| 메인 클래스 | 결제 설정 빈 이름 | PaymentClient |
|---|---|---|
| (가) `@SpringBootApplication` | `[cafe.payment.CafePaymentAutoConfiguration]` | `PaymentClient[provider=toss]` |
| (나) `@SpringBootApplication(exclude = CafePaymentAutoConfiguration.class)` | `[]` | `null` |
| (다) (나) + `@ComponentScan("cafe")` | `[cafePaymentAutoConfiguration]` | `PaymentClient[provider=toss]` |
| (라) `@SpringBootApplication(exclude = OrderService.class)` | 시작 실패 | `IllegalStateException: The following classes could not be excluded because they are not auto-configuration classes:` `- cafe.order.OrderService` |

① 스캔 범위 안이어도 `AutoConfigurationExcludeFilter`가 빼요. (가)의 **긴 빈 이름**은 import로 들어온 설정 클래스의 이름 규칙이에요.
② 이 파일에 적혀야 자동 구성 **후보**가 돼요. 형식과 정렬은 [[05-05_자동_구성의_원리|05-05]]에서 다뤄요.

- (나) `exclude`는 후보 목록에서 **지우므로** 설정 클래스 자체가 들어오지 않아요.
- (다) `@ComponentScan`을 **직접** 붙이면 속의 `@ComponentScan`(필터 포함)은 무시돼요. 자동 구성 클래스가 **스캔으로**(짧은 이름) 들어와 `exclude`가 무력해져요(함정 1).
- (라) `exclude`는 **자동 구성 후보**만 지울 수 있어요(오해 4).

### 5.4 Boot 4에서 `DataSource` 자동 구성 끄기

DB를 정하기 전에 `spring-boot-starter-jdbc`부터 넣으면 시작이 `Failed to configure a DataSource: 'url' attribute is not specified and no embedded datasource could be configured.`로 실패해요. 잠시 끄는 방법이에요.

```java
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;   // ① Boot 4 위치

@SpringBootApplication(exclude = DataSourceAutoConfiguration.class)               // ② 클래스 리터럴
public class CafeApplication { /* main() */ }
// ③ 또는 application.properties: spring.autoconfigure.exclude=(아래 표 둘째 줄의 이름)
```

| 명령행 인자 | 결과 |
|---|---|
| 없음 | `Failed to configure a DataSource` |
| `--spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration` | 시작 성공, `DataSource` 빈 0개 |
| `--spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration` (Boot 3 이름) | **여전히** `Failed to configure a DataSource` |
| `--spring.boot.enableautoconfiguration=false` | 시작 성공. 자동 구성 **전부** 꺼짐 |

① Boot 4에서 자동 구성 클래스는 기술별 모듈 패키지(`org.springframework.boot.<기술>.autoconfigure`)로 옮겨졌어요([[05-03_스타터와_의존성_관리|05-03]]).
② 이름이 틀리면 **컴파일 오류**가 나서 가장 안전해요.
③ 애노테이션과 **합쳐서** 적용돼요. 프로파일별 파일에 두면 "로컬에서만 끄기"가 돼요([[05-07_외부_설정과_우선순위|05-07]]).

표의 셋째 줄처럼 Boot 3 이름은 **조용히 무시**돼요. 클래스패스에 없는 이름은 검사 없이 넘어가거든요(7장 함정 2).

> [!example] 🧪 직접 해보기
> 1. 5.1에 `@Bean java.time.Clock clock() { return java.time.Clock.systemDefaultZone(); }`를 추가하면 `메인 빈 클래스: cafe.CafeApplication$$SpringCGLIB$$0`으로 바뀌어요.
> 2. 5.1을 `--spring.boot.enableautoconfiguration=false`로 실행하면 `applicationTaskExecutor 등록? false`인데 `자동 구성 패키지: [cafe]`는 그대로예요. 스위치는 선택기만 끄고 `@AutoConfigurationPackage`는 끄지 않아요.
> 3. 메인 클래스를 `cafe.app`으로 옮기고 `scanBasePackages = "cafe"`를 주면 결과는 11장 문제 1의 답과 같아요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "Boot 앱이면 자동 구성은 알아서 켜진다"
> **왜 그렇게 생각하기 쉬울까?** 모든 예제가 `@SpringBootApplication`으로 시작하니까요.
> ✅ **사실**: Boot 문서: "You need to opt-in to auto-configuration by adding the @EnableAutoConfiguration or @SpringBootApplication annotations". 둘 중 하나를 **1차 설정 클래스에 한 번만** 붙이라고 권해요.

> [!failure] ❌ 오해 2: "`scanBasePackages`를 넓히면 JPA 엔티티·리포지토리도 그 범위에서 찾는다"
> **왜 그렇게 생각하기 쉬울까?** 둘 다 "메인 클래스 패키지 기준"이라고 배우니까요.
> ✅ **사실**: 자바독: "this setting is an alias for @ComponentScan only. It has no effect on @Entity scanning or Spring Data repository scanning." 엔티티·리포지토리는 **자동 구성 패키지**를 봐요(🧪 3번). 넓히려면 `@EntityScan`·`@Enable…Repositories`를 쓰거나 메인 클래스를 루트 패키지에 둬요.

> [!failure] ❌ 오해 3: "메인 클래스는 `@Configuration`이니 항상 CGLIB 프록시다"
> **왜 그렇게 생각하기 쉬울까?** `proxyBeanMethods`의 기본값이 `true`라서요.
> ✅ **사실**: Framework 6.2.4부터 `ConfigurationClassParser`가 인스턴스 `@Bean`이 없는 full 설정 클래스를 lite로 낮춰요(소스 주석 "Downgrade to lite (no enhancement) in case of no instance-level @Bean methods"). 5.1의 메인 빈은 원래 클래스 그대로예요.

> [!failure] ❌ 오해 4: "`exclude`에 넣으면 어떤 빈이든 뺄 수 있다"
> **왜 그렇게 생각하기 쉬울까?** 이름이 스캔 제외 필터와 비슷하니까요.
> ✅ **사실**: `exclude`는 `@EnableAutoConfiguration`의 속성이라 **자동 구성 후보**에서만 지워요. 후보가 아닌 클래스는 5.3 (라)처럼 시작이 실패해요. 내 컴포넌트는 `@Profile`·`@Conditional…`([[02-14_Conditional과_조건부_빈|02-14]])로 다뤄요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 메인 클래스에 `@ComponentScan`을 직접 추가
> **증상**: 다른 패키지도 스캔하려고 `@ComponentScan({"cafe", "partner.pos"})`를 붙였더니, 스캔 범위 안의 `exclude`한 자동 구성이 살아나고 `@DataJpaTest`가 서비스까지 띄워요.
> **원인**: 클래스에 **직접** 붙은 `@ComponentScan`이 있으면 메타 쪽은 읽지 않아서 필터 두 개가 사라져요(5.3 (다)). Boot 테스트 문서도 "effectively overrides the default component scan directive"라고 경고해요.
> **해결**: `@SpringBootApplication(scanBasePackages = {"cafe", "partner.pos"})`처럼 **별칭 속성**을 쓰면 필터가 유지돼요.

> [!warning] ⚠️ 함정 2: Boot 4로 올린 뒤 옛 이름의 `spring.autoconfigure.exclude`
> **증상**: 3.5에서 되던 `…autoconfigure.jdbc.DataSourceAutoConfiguration` 제외가 4.1에서 효과가 없는데, `--debug` 보고서의 `Exclusions:`에는 그 이름이 **나와요**.
> **원인**: 자동 구성 클래스가 모듈별 패키지로 옮겨졌어요. 제외 검사는 "클래스패스에 **있는데** 후보가 아닌 이름"만 막고 없는 이름은 통과시키며, 보고서는 요청받은 목록을 적을 뿐이에요.
> **해결**: **클래스 리터럴**(`exclude = DataSourceAutoConfiguration.class`)로 컴파일러가 잡게 해요. 문자열은 업그레이드 때 새 패키지로 고쳐요([[16-08_부트_3에서_4_마이그레이션|16-08]]).

> [!warning] ⚠️ 함정 3: 메인 클래스에 기능별 설정을 몰아넣기
> **증상**: 메인 클래스에 `@EnableJpaAuditing`을 붙였더니 컨트롤러만 보는 `@WebMvcTest`까지 JPA Auditing을 켜려다 실패해요.
> **원인**: 테스트는 메인 클래스를 **설정의 출발점**으로 그대로 써서, 거기 붙은 스위치는 어느 슬라이스에서나 켜져요. Boot 문서: "not to litter the application's main class with configuration settings that are specific to a particular area".
> **해결**: 기능별 `@Configuration(proxyBeanMethods = false)` 클래스로 옮겨요. 슬라이스는 `@Configuration` 클래스를 스캔에서 빼서 영향을 받지 않아요.

**베스트 프랙티스**

- **메인 클래스는 루트 패키지에, 얇게** — `main()`과 `@SpringBootApplication`만 두고 `@Enable*`·`@Bean`은 기능별 설정 클래스로 옮겨요.
- **끄기는 클래스 리터럴 우선** — `exclude = X.class` → 클래스가 없을 수 있으면 `excludeName` → 환경마다 다르면 프로퍼티. 그 전에 같은 타입의 빈을 직접 등록해 물러나게 할 수 없는지 봐요([[05-05_자동_구성의_원리|05-05]]).
- **`@SpringBootApplication`은 앱에 하나** — 같은 패키지 계층에 둘이면 테스트가 `Found multiple @SpringBootConfiguration annotated classes`로 실패할 수 있어요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Boot 4.1.1 · Framework 7.0.9 소스**로 확인해요.

> [!info]- 🔬 소스 코드로 확인 1 — 네 애노테이션의 선언부 (펼치기)
> ```java
> @SpringBootConfiguration @EnableAutoConfiguration
> @ComponentScan(excludeFilters = { @Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class),
>         @Filter(type = FilterType.CUSTOM, classes = AutoConfigurationExcludeFilter.class) })
> public @interface SpringBootApplication {
>     @AliasFor(annotation = EnableAutoConfiguration.class) Class<?>[] exclude() default {};
>     @AliasFor(annotation = Configuration.class) boolean proxyBeanMethods() default true;   // 나머지 4개 생략
> }
> @Configuration @Indexed                     public @interface SpringBootConfiguration { … }
> @AutoConfigurationPackage @Import(AutoConfigurationImportSelector.class)
> public @interface EnableAutoConfiguration { String ENABLED_OVERRIDE_PROPERTY = "spring.boot.enableautoconfiguration"; … }
> @Import(AutoConfigurationPackages.Registrar.class)
> public @interface AutoConfigurationPackage { String[] basePackages() default {}; Class<?>[] basePackageClasses() default {}; }
> ```
> - `exclude` 자바독: 클래스패스에 없을 수 있는 클래스를 적어도 안전한 건 **직접 붙였을 때만**이고, 메타 애노테이션으로 쓸 땐 `excludeName`만 쓰라고 해요.
>
> 📁 `core/spring-boot-autoconfigure/.../autoconfigure/` · `core/spring-boot/.../boot/SpringBootConfiguration.java`

> [!info]- 🔬 소스 코드로 확인 2 — 두 제외 필터의 판단 (펼치기)
> 필터는 빈이 아니에요. `TypeFilterUtils`가 `ParserStrategyUtils.instantiateClass()`로 만들고 `Aware` 콜백만 넣어 줘요. 스캐너는 **exclude 필터를 include 필터보다 먼저** 돌려요.
> ```java
> // AutoConfigurationExcludeFilter
> return isConfiguration(metadataReader) && isAutoConfiguration(metadataReader);
> //   → @AutoConfiguration이 붙었거나 imports 파일 목록(ImportCandidates)에 있으면 true
>
> // TypeExcludeFilter
> if (this.beanFactory instanceof ListableBeanFactory && getClass() == TypeExcludeFilter.class) {
>     for (TypeExcludeFilter delegate : getDelegates()) {   // getBeansOfType(TypeExcludeFilter.class), 처음 한 번 캐시
>         if (delegate.match(metadataReader, metadataReaderFactory)) return true;
>     }
> }
> return false;
> ```
> - 위임 대상은 스캔(`refresh()` 5단계 **도중**) 전에 싱글톤으로 있어야 해요. `spring-boot-test`의 `ExcludeFilterContextCustomizer`(`TestTypeExcludeFilter`: `@TestComponent`·테스트 클래스와 그 중첩 클래스)와 `TypeExcludeFiltersContextCustomizer`(슬라이스용)가 `registerSingleton()`으로 미리 넣어요. `@Bean`으로는 **안 되는** 이유예요(11장 문제 2).
> - 하위 클래스는 테스트 컨텍스트 캐시 키로 쓰여서 `equals`·`hashCode`를 구현해야 해요(기본 구현은 예외를 던짐).
>
> 📁 `core/spring-boot/.../context/TypeExcludeFilter.java` · `.../autoconfigure/AutoConfigurationExcludeFilter.java` · `core/spring-boot-test/.../context/filter/` · `spring-context/.../annotation/TypeFilterUtils.java`

> [!info]- 🔬 소스 코드로 확인 3 — `exclude`는 어디서 지워지나 (펼치기)
> `AutoConfigurationImportSelector#getAutoConfigurationEntry()`의 앞부분이에요.
> ```java
> if (!isEnabled(annotationMetadata)) return EMPTY_ENTRY;                  // spring.boot.enableautoconfiguration
> List<String> configurations = getCandidateConfigurations(annotationMetadata, attributes);
> configurations = removeDuplicates(configurations);
> Set<String> exclusions = getExclusions(annotationMetadata, attributes);   // exclude + excludeName + 프로퍼티
> checkExcludedClasses(configurations, exclusions);
> configurations.removeAll(exclusions);
> configurations = getConfigurationClassFilter().filter(configurations);   // 조건·정렬은 05-05
> fireAutoConfigurationImportEvents(configurations, exclusions);            // 보고서의 Exclusions
> ```
> - `checkExcludedClasses()`는 `ClassUtils.isPresent(exclusion, classLoader) && !configurations.contains(exclusion)`인 것만 모아 `IllegalStateException`을 던져요. **클래스패스에 없는 이름은 첫 조건에서 통과** → 함정 2. 그 이름도 이벤트로 보고서에 기록돼 `Exclusions:`에 나와요.
>
> 📁 `core/spring-boot-autoconfigure/.../autoconfigure/AutoConfigurationImportSelector.java`

> [!info]- 🔬 소스 코드로 확인 4 — 자동 구성 패키지는 어디에 기록되나 (펼치기)
> - `AutoConfigurationPackages.Registrar`(`ImportBeanDefinitionRegistrar`)가 `register(registry, packageNames)`를 불러요. 패키지는 `basePackages` + `basePackageClasses`, 둘 다 비면 `ClassUtils.getPackageName(metadata.getClassName())`이에요.
> - `register()`는 `BasePackages` 설계도를 만들고, 이미 있으면 패키지를 **덧붙여요**.
> - 읽는 쪽은 `AutoConfigurationPackages.get(beanFactory)`예요. v4.1.1에서 `EntityScanner`·`JpaBaseConfiguration`(`@EntityScan`이 없을 때), `AbstractRepositoryConfigurationSourceSupport`(Spring Data 리포지토리), `JacksonAutoConfiguration`(믹스인) 등이 써요.
> - default package에 붙이면 "… Automatic @Repository and @Entity scanning is not enabled." 경고가 나요.
>
> 📁 `core/spring-boot-autoconfigure/.../autoconfigure/AutoConfigurationPackages.java`

> [!info]- 🔬 소스 코드로 확인 5 — 메인 클래스가 컨테이너에 들어가는 길 (펼치기)
> 1. `new SpringApplication(CafeApplication.class)`가 `primarySources`에 저장하고, `deduceMainApplicationClass()`가 `StackWalker`로 **`main` 메서드를 가진 첫 프레임**의 클래스를 `mainApplicationClass`(로그·배너의 이름표)로 정해요. 둘은 다를 수도 있어요.
> 2. `prepareContext()` → `load()` → `BeanDefinitionLoader` → `AnnotatedBeanDefinitionReader#register()`([[05-06_SpringApplication_실행_과정|05-06]]).
> 3. `ConfigurationClassParser#doProcessConfigurationClass()`는 "Search for locally declared @ComponentScan annotations first"로 `MergedAnnotation::isDirectlyPresent`인 것을 찾고, **비어 있을 때만** `isMetaPresent`로 메타 쪽을 찾아요 → 함정 1. `basePackages`가 비면 `ComponentScanAnnotationParser`가 선언 클래스의 패키지를 써요.
> 4. 같은 클래스가 스캔과 import 양쪽에서 오면 "existing non-imported class overrides it" — **스캔된 쪽이 이겨요**(5.3 (다)의 짧은 이름).
> 5. 파싱 직후 `parse()`의 "Downgrade to lite (no enhancement) in case of no instance-level @Bean methods" → 오해 3.
>
> 📁 `core/spring-boot/.../boot/SpringApplication.java`, `BeanDefinitionLoader.java` · `spring-context/.../annotation/ConfigurationClassParser.java`, `ComponentScanAnnotationParser.java`

> [!info]- 🔬 설계 의도 — 왜 '합성 애노테이션 + 필터'일까 (펼치기)
> - **관례로 설정을 없앤다**: '애노테이션이 붙은 클래스의 패키지'를 스캔·자동 구성 패키지·테스트 탐색의 공통 기본값으로 삼았어요.
> - **묶되 언제든 풀 수 있게**: 문서도 "None of these features are mandatory"라고 해요. 기능은 세 애노테이션에 있어요.
> - **스캔과 자동 구성의 분리**: 자동 구성은 순서·조건·제외가 보장돼야 해서 스캔 경로를 **막고**, 테스트를 위해선 위임형 필터라는 확장 구멍을 뚫어 뒀어요.
> - **`exclude`의 공개 API는 이름뿐**: 문서는 자동 구성 클래스에서 "the only aspect of the class that is considered public API is the name of the class"라고 해요. 그 이름이 Boot 4에서 바뀐 게 함정 2예요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 |
> |---|---|
> | Boot 1.0 (2014) | `@EnableAutoConfiguration`(+ `exclude`). 메인 클래스에 세 줄 |
> | Boot 1.2 | `@SpringBootApplication` 등장: `@Configuration` + `@EnableAutoConfiguration` + `@ComponentScan`, 속성 없음 |
> | Boot 1.3 | 별칭 `exclude`·`excludeName`·`scanBasePackages`·`scanBasePackageClasses`, `@AutoConfigurationPackage` 분리 |
> | Boot 1.4 | `@SpringBootConfiguration`으로 교체, `TypeExcludeFilter` — 테스트 설정 탐지·슬라이스의 토대 |
> | Boot 1.5 | `AutoConfigurationExcludeFilter` — 스캔이 자동 구성을 삼키는 문제 차단 |
> | Boot 2.2.0 → 2.2.1 | `proxyBeanMethods` 별칭 / `@ConfigurationPropertiesScan`을 넣었다가 2.2.1에서 **뺌** |
> | Boot 2.3 | `nameGenerator` 별칭, `@AutoConfigurationPackage(basePackages, basePackageClasses)` |
> | Boot 2.7 | `AutoConfiguration.imports` + `@AutoConfiguration`. 필터가 `@AutoConfiguration`도 인식 |
> | Framework 6.1.2 | `@ComponentScan`을 '직접 선언 먼저, 없으면 메타'로 찾는 코드가 들어감 |
> | Framework 6.2.4 | 인스턴스 `@Bean`이 없는 full 설정 클래스를 lite로 강등 |
> | **Boot 4.0** | 네 애노테이션은 3.5와 같음(두 필터는 JSpecify 널 표기만 추가). 자동 구성 클래스가 `org.springframework.boot.<기술>.autoconfigure`로, `@EntityScan`이 `…persistence.autoconfigure`로 이동 → **`exclude` 이름 갱신 필요** ([[16-08_부트_3에서_4_마이그레이션\|16-08]]) |

뼈대는 1.5 이후 그대로이고, 별칭이 늘고 **주변 이름이 이사한**(4.0) 정도예요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - `@SpringBootApplication` = `@SpringBootConfiguration` + `@EnableAutoConfiguration` + 필터 두 개를 단 `@ComponentScan`. 이 애노테이션 자체는 **묶음 + 별칭**이에요.
> - `@EnableAutoConfiguration` = `@AutoConfigurationPackage`(패키지 기록) + `@Import(AutoConfigurationImportSelector)`(사용자 설정 다음에).
> - 두 필터는 자동 구성이 스캔으로 새는 것과 테스트의 스캔 축소를 맡아요. `@ComponentScan`을 직접 붙이면 **둘 다 사라져요**.
> - `exclude`는 자동 구성 후보에서만 지워요. 후보가 아니면 오류, **클래스패스에 없는 이름은 조용히 무시**.
> - 메인 클래스는 1차 소스 · 패키지 기준 · 테스트의 출발점 → **루트 패키지에, 얇게**.
> - 🔑 **한 문장 암기**: "**신청서 한 장에 세 항목과 단서 둘 — 항목을 고쳐 쓰면 단서도 사라진다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[02-05_Configuration과_CGLIB|02-05 CGLIB]], [[02-06_컴포넌트_스캔|02-06 컴포넌트 스캔]], [[02-13_Import와_Enable_원리|02-13 DeferredImportSelector]], [[05-03_스타터와_의존성_관리|05-03 Boot 4 모듈화]]
- 이 장을 기반으로 하는 개념: [[05-05_자동_구성의_원리|05-05 자동 구성의 원리]] → [[05-06_SpringApplication_실행_과정|05-06 run() 시작 과정]] → [[05-11_커스텀_자동_구성과_스타터|05-11 커스텀 스타터]] → [[11-04_SpringBootTest와_슬라이스_테스트|11-04 설정 탐지와 슬라이스]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.1의 메인 클래스를 `cafe.app` 패키지로 옮기고 `@SpringBootApplication(scanBasePackages = "cafe")`로 바꿨어요. `cafe.order.OrderService`는 그대로예요. 5.1의 출력 중 `메인 빈 클래스`·`자동 구성 패키지`·`orderService 등록?` 세 줄은?

> [!success]- 정답과 해설
> `메인 빈 클래스: cafe.app.CafeApplication`, `자동 구성 패키지: [cafe.app]`, `orderService 등록? true`예요. 스캔은 별칭 덕에 `cafe` 전체로 넓어지지만, 자동 구성 패키지는 **애노테이션이 붙은 클래스의 패키지** 그대로예요. 이대로면 `cafe.menu`의 JPA 엔티티는 기본 검색 범위 밖이에요.

**문제 2. (버그 찾기)** `cafe.legacy` 패키지의 옛 서비스를 스캔에서 빼려고 이렇게 했는데 `legacyOrderService`가 여전히 등록돼요. 왜일까요?

```java
public class LegacyExcludeFilter extends TypeExcludeFilter {
    @Override
    public boolean match(MetadataReader reader, MetadataReaderFactory factory) {
        return reader.getClassMetadata().getClassName().startsWith("cafe.legacy.");
    }
    @Override public boolean equals(Object o) { return o != null && getClass() == o.getClass(); }
    @Override public int hashCode() { return getClass().hashCode(); }
}

@SpringBootApplication
public class CafeApplication {
    @Bean
    static LegacyExcludeFilter legacyExcludeFilter() { return new LegacyExcludeFilter(); }
    // main(): SpringApplication.run(CafeApplication.class, args)
}
```

> [!success]- 정답과 해설
> **등록 시점**이 문제예요. `TypeExcludeFilter`는 스캔하는 순간 `getBeansOfType()`으로 위임 대상을 찾는데, 스캔은 메인 클래스를 해석하는 **도중**이고 메인 클래스의 `@Bean` 설계도는 해석이 끝난 **뒤**에 등록돼요. 위임 대상이 0개예요(실행 결과 `legacyOrderService? true`). `refresh()` 전에 싱글톤으로 넣으면 `false`가 돼요.
> ```java
> SpringApplication app = new SpringApplication(CafeApplication.class);
> app.addInitializers(ctx -> ctx.getBeanFactory().registerSingleton("legacyExcludeFilter", new LegacyExcludeFilter()));
> app.run(args);
> ```
> 다만 이 필터는 주로 테스트용이라, 운영 코드라면 `@Profile`·`@Conditional`이 더 읽기 쉬워요.

**문제 3. (설계 선택)** Spring Café 메인 클래스에 붙은 것들이에요. 그대로 둘 것과 바꿀 것은?
(가) `@EnableScheduling` (나) `exclude = DataSourceAutoConfiguration.class`(DB 미정이라 임시) (다) `@ComponentScan({"cafe", "partner.pos"})` (라) `@Bean Clock clock()`

> [!success]- 정답과 해설
> - (가) **옮겨요.** 별도 `SchedulingConfig`로. 두면 모든 슬라이스에서 켜져요(함정 3).
> - (나) **둬도 돼요.** 앱 전체의 결정이에요. "로컬에서만"이면 프로파일별 프로퍼티가 낫고, DB를 정하면 지워요.
> - (다) **바꿔요.** `scanBasePackages = {"cafe", "partner.pos"}`면 필터가 유지돼요(함정 1).
> - (라) **옮겨요.** 둘 이유가 없고, 두면 메인 클래스가 CGLIB 대상이 돼요(🧪 1번).

---

## 12. 🎤 면접 질문

> [!question]- Q. `@SpringBootApplication`은 무엇으로 이루어져 있나요?
> `@SpringBootConfiguration`, `@EnableAutoConfiguration`, 두 제외 필터가 붙은 `@ComponentScan`을 묶은 합성 애노테이션입니다. 첫째는 `@Configuration`에 테스트가 찾는 '주 설정' 표식을 더하고, 둘째는 자동 구성을 켜고 자동 구성 패키지를 등록하며, 셋째는 메인 클래스 패키지부터 컴포넌트를 찾습니다. `exclude` 같은 속성은 `@AliasFor`로 안쪽에 전달됩니다.
>
> ↳ **꼬리 질문**: 두 필터는 왜 있나요? → 앞의 것은 자동 구성이 스캔으로 일반 설정이 되는 것을 막고, 뒤의 것은 미리 등록된 필터 빈에 위임해 테스트가 스캔을 좁히게 합니다. `@ComponentScan`을 직접 붙이면 둘 다 사라집니다.

> [!question]- Q. 메인 클래스를 최상위 패키지에 두라고 하는 이유는 무엇인가요?
> 스캔 시작 패키지와 자동 구성 패키지(JPA 엔티티·리포지토리의 기본 위치)가 모두 '애노테이션이 붙은 클래스의 패키지'를 기본값으로 쓰기 때문입니다. 또 `@SpringBootTest`가 테스트 패키지에서 위로 올라가며 `@SpringBootConfiguration`을 찾으므로 루트에 있어야 모든 테스트가 찾습니다.
>
> ↳ **꼬리 질문**: `scanBasePackages`로 해결되지 않는 것은? → 엔티티·리포지토리 검색 위치입니다. `@EntityScan`, `@EnableJpaRepositories`, `@AutoConfigurationPackage(basePackages = …)`로 따로 지정합니다.

> [!question]- Q. 특정 자동 구성을 끄는 방법과 차이를 설명해 주세요.
> `exclude`(클래스 리터럴), `excludeName`(문자열), `spring.autoconfigure.exclude` 프로퍼티가 있고 합쳐서 적용됩니다. 리터럴은 이름 오류를 컴파일 시점에 잡고, `excludeName`은 클래스가 없을 수 있을 때, 프로퍼티는 환경별로 다르게 끌 때 씁니다. 모두 `AutoConfigurationImportSelector`가 후보에서 지우는 방식이고, `spring.boot.enableautoconfiguration=false`는 전체를 끕니다.
>
> ↳ **꼬리 질문**: 자동 구성이 아닌 클래스나 없는 이름을 넣으면? → 클래스패스에 있는데 후보가 아니면 `IllegalStateException`, 클래스패스에 없는 이름은 무시됩니다. Boot 4에서 바뀐 옛 이름이 조용히 무시되는 이유입니다.

> [!question]- Q. `@EnableAutoConfiguration`은 내부적으로 어떻게 동작하나요?
> `@AutoConfigurationPackage`와 `@Import(AutoConfigurationImportSelector.class)`를 메타로 가집니다. 전자는 등록기로 붙은 클래스의 패키지를 `AutoConfigurationPackages` 빈에 기록하고, 후자는 `DeferredImportSelector`라서 사용자 설정 해석 뒤 imports 파일의 후보를 제외·필터·정렬해 돌려줍니다.
>
> ↳ **꼬리 질문**: 왜 Deferred인가요? → `@ConditionalOnMissingBean`이 사용자 빈의 존재를 정확히 보려면 사용자 설정이 먼저 모두 등록돼 있어야 하기 때문입니다.

---

## ✅ 셀프 체크

- [ ] `@SpringBootApplication`을 세 애노테이션과 두 제외 필터로 풀어 쓰고 각각의 역할을 설명할 수 있다
- [ ] 메인 클래스의 역할(1차 소스 · 패키지 기준점 · 테스트 기준점 · `Start-Class`)을 말하고 어디에 무엇만 둘지 정할 수 있다
- [ ] `exclude` · `excludeName` · `spring.autoconfigure.exclude` · 전체 스위치 중 상황에 맞는 것으로 자동 구성을 끌 수 있다
- [ ] 직접 붙인 `@ComponentScan`, Boot 4의 옛 이름 제외, 메인 클래스의 기능 스위치 문제를 진단하고 고칠 수 있다
- [ ] `scanBasePackages`와 `@AutoConfigurationPackage`가 각각 무엇의 범위를 정하는지 설명할 수 있다

## 📚 참고 자료

- Spring Boot Reference (확인 2026-11-05): [Using the @SpringBootApplication Annotation](https://docs.spring.io/spring-boot/reference/using/using-the-springbootapplication-annotation.html) · [Auto-configuration](https://docs.spring.io/spring-boot/reference/using/auto-configuration.html) · [Structuring Your Code](https://docs.spring.io/spring-boot/reference/using/structuring-your-code.html) · [Testing Spring Boot Applications](https://docs.spring.io/spring-boot/reference/testing/spring-boot-applications.html)
- [Spring Boot 4.0 Migration Guide](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide) — 모듈별 패키지, `@EntityScan` 이동, 확인 2026-11-05
- 소스 대조: `spring-boot` v4.1.1 — 이 장의 네 애노테이션, `AutoConfigurationPackages`, `AutoConfigurationImportSelector`, 두 제외 필터, `SpringApplication`, `BeanDefinitionLoader`, `TestTypeExcludeFilter`, `SpringBootTestContextBootstrapper`, `MainClassFinder` / `spring-framework` v7.0.9 — `ConfigurationClassParser`, `ComponentScanAnnotationParser`, `TypeFilterUtils` / GitHub 태그 비교: spring-boot v1.0.0~v3.5.0(9장 항목), spring-framework v6.1.1·6.1.2·6.2.3·6.2.4
- 실행 확인: 5장 예제 전부(5.4의 `--debug`, JAR 매니페스트 포함), 🧪 1~3, 11장 문제 1·2 (Boot 4.1.1 · JDK 21)

---

⬅️ 이전: [[05-03_스타터와_의존성_관리|05-03 스타터와 의존성 관리]] · 🗺 [[05-00_부트_핵심_개요|파트 지도]] · ➡️ 다음: [[05-05_자동_구성의_원리|05-05 자동 구성의 원리]]
