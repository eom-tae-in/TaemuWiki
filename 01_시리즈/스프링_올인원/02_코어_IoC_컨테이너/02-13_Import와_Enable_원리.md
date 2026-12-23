---
id: "02-13"
title: "@Import · ImportSelector · ImportBeanDefinitionRegistrar — @Enable*의 원리"
part: "02 IoC 컨테이너 — 스프링의 심장"
track: "코어"
type: chapter
level: 심화
status: 완료
animation: 없음
star: false
verified: 2026-10-22
versions: "Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/core]
---

# 02-13. @Import · ImportSelector · ImportBeanDefinitionRegistrar — @Enable*의 원리

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: `@EnableScheduling` 한 줄은 어떻게 기능 전체를 켤까?
>
> 이 장을 마치면,
> - `@Import`의 세 형태(설정 클래스 · `ImportSelector` · `ImportBeanDefinitionRegistrar`)와 7.0의 `BeanRegistrar`를 구분하고, **무엇이 빈이 되고 무엇이 안 되는지 설명할 수 있어요**
> - `@EnableScheduling` · `@EnableAsync` · `@EnableAspectJAutoProxy`를 열어 **어떤 형태로 무엇을 등록하는지 짚을 수 있어요**
> - `ImportAware`로 애노테이션 속성을 읽는 **나만의 `@EnableXxx`를 만들 수 있어요**
> - `DeferredImportSelector`가 Boot 자동 구성의 뿌리인 이유를 **처리 순서로 설명할 수 있어요**
>
> ⏱ 40분 · 난이도 🔴 심화 · 선수 지식: [[02-04_빈_등록_방법_총정리|02-04 빈 등록 방법]], [[02-12_컨테이너_확장_포인트|02-12 컨테이너 확장 포인트]] · 📌 기준 Spring Framework 7.0.9 · Boot 4.1.1 (확인 2026-10-22)

> **한 줄 요약**: `@EnableXxx`는 그 자체로는 아무 일도 하지 않는 애노테이션이고, 몸통에 달린 **`@Import` 한 줄**이 설정 클래스 · 선택기 · 등록기를 불러와 **후처리기와 인프라 빈을 등록**하는 게 정체예요.

🗺 **지금 어디쯤?** `스프링 코어` › `02 IoC 컨테이너` › **@Import와 @Enable\*** — 앞 장에서 `@Async` · `@Scheduled` 같은 기능이 BPP라는 플러그인으로 컨테이너에 끼어드는 걸 봤어요. 이 장은 그 플러그인을 **한 줄로 설치하는 스위치**를 열어 봐요. 다음 장에서는 "조건이 맞을 때만" 설치하는 `@Conditional`을 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **`@Import`** | "이 클래스도 함께 읽어 주세요"라고 설정 클래스에 다른 클래스를 끌어오는 애노테이션 |
| **설정 클래스** | `@Bean` 메서드를 담은 클래스. 보통 `@Configuration` ([[02-05_Configuration과_CGLIB\|02-05]]) |
| **`ImportSelector`** | 가져올 클래스 **이름 목록을 계산해서** 돌려주는 선택기 |
| **`DeferredImportSelector`** | 다른 설정을 **다 읽은 뒤** 맨 마지막에 실행되는 선택기. Boot 자동 구성이 이것 |
| **`ImportBeanDefinitionRegistrar`** | 빈 설계도(BeanDefinition)를 **직접 등록**하는 등록기 |
| **`ImportAware`** | import된 설정 클래스가 "**누가 나를 불렀는지**"(그 클래스의 애노테이션 정보)를 받는 Aware |
| **메타 애노테이션** | 애노테이션 위에 붙은 애노테이션. `@EnableAsync` 위의 `@Import`가 그 예 ([[01-03_애노테이션과_리플렉션\|01-03]]) |
| **인프라 빈** | 프레임워크 내부용 빈. 설계도에 `ROLE_INFRASTRUCTURE` 역할이 적혀요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**는 매일 밤 정산 작업을 `@Scheduled`로 돌리고 싶어요. 그런데 `@Scheduled`는 [[02-12_컨테이너_확장_포인트|02-12]]에서 봤듯 **BPP(`ScheduledAnnotationBeanPostProcessor`)가 있어야** 동작해요. 스위치가 없다면 사용자가 내부 부품을 직접 등록해야 해요.

```java
@Configuration
public class SchedulingSetup {
    @Bean(name = "org.springframework.scheduling.config.internalScheduledAnnotationProcessor")  // ① 내부 이름까지
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)                                                  // ② 내부 역할까지
    static ScheduledAnnotationBeanPostProcessor scheduledAnnotationProcessor() {               // ③ static까지
        return new ScheduledAnnotationBeanPostProcessor();
    }
}
```

1. **사용자가 프레임워크 내부를 알아야 한다** — 클래스 이름, 정해진 빈 이름, `static`이어야 하는 이유까지요.
2. **업그레이드에 취약하다** — 프레임워크가 내부 부품을 바꾸면 모든 사용자 설정이 깨져요.
3. **옵션이 흩어진다** — `proxyTargetClass`, `order` 같은 설정을 어디에 적을지 제각각이에요.

XML 시절에는 `<task:annotation-driven/>` 같은 **네임스페이스 태그**가 이 묶음을 대신 등록했어요. **해결 아이디어**는 그 자바 버전이에요. 프레임워크가 '설치 묶음'을 **설정 클래스로 미리 만들어 두고**, 사용자는 `@Import` 한 줄로 가져와요. 그 `@Import`에 기능 이름을 붙여 포장한 게 **`@EnableXxx`예요**.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> `@EnableScheduling`은 본사 매뉴얼의 **"야간 마감 세트 신청서"** 한 장이에요. 매니저(컨테이너)가 신청서를 보면 뒷면에 적힌 **세트 구성표(`@Import`)를** 따라 필요한 담당자를 채용해요.
> - **설정 클래스 형태** — 구성표에 "마감 담당 1명"처럼 **고정 목록**이 적혀 있어요.
> - **ImportSelector** — 구성표 대신 **상담 직원**이 신청서의 체크 항목("프록시 방식? AspectJ 방식?")을 보고 그때그때 목록을 정해 줘요.
> - **ImportBeanDefinitionRegistrar** — **인사 담당자**가 직접 채용 공고(설계도)를 써서 명부에 올려요. 공고 개수도 마음대로예요.
> - **DeferredImportSelector** — **프랜차이즈 본사 키트**. 점주가 자기 직원을 다 뽑은 **뒤에** 열어 보고, "계산대 직원이 이미 있네? 그럼 키트의 계산대 직원은 빼자"를 판단해요.
>
> **비유와 실제가 다른 점**: 상담 직원(selector)과 인사 담당자(registrar)는 신청서를 처리하고 **사라져요** — 명부(빈 목록)에 남지 않아요. 그리고 이 모든 처리는 직원을 한 명도 뽑기 전, `refresh()` 5단계에서 끝나요.

---

## 4. 🟢 핵심 개념과 동작 원리

`@EnableAsync` 한 줄이 어떻게 풀려 나가는지 따라가 볼게요.

```mermaid
flowchart LR
    A["① @EnableAsync<br>붙은 CafeConfig"] -->|"메타 @Import"| B["② AsyncConfigurationSelector<br>(ImportSelector)"]
    B -->|"mode=PROXY"| C["③ ProxyAsyncConfiguration<br>(설정 클래스, ImportAware)"]
    B -.->|"mode=ASPECTJ"| C2["AspectJAsyncConfiguration"]
    C -->|"@Bean"| D["④ AsyncAnnotationBeanPostProcessor<br>설계도 등록"]
    D --> E["⑤ refresh 6·11단계<br>BPP 생성 → @Async 빈에 프록시"]
```

1. **스위치 발견** — `ConfigurationClassPostProcessor`가 `CafeConfig`를 해석하다가 애노테이션 위의 `@Import(AsyncConfigurationSelector.class)`를 찾아요. `@Import`는 **메타 애노테이션으로 붙어 있어도** 수집돼요.
2. **선택기 실행** — `AsyncConfigurationSelector`가 `@EnableAsync(mode = …)` 속성을 읽어 가져올 설정 클래스 **이름**을 돌려줘요. 선택기 자신은 빈이 되지 않아요.
3. **설정 클래스 처리** — 선택된 `ProxyAsyncConfiguration`은 평범한 설정 클래스처럼 해석돼요. `ImportAware`라서 "나를 부른 `CafeConfig`의 `@EnableAsync` 속성(`proxyTargetClass`, `order` …)"을 받아요.
4. **설계도 등록** — 그 `@Bean` 메서드가 `AsyncAnnotationBeanPostProcessor` 설계도를 등록해요. 여기까지가 전부 `refresh()` **5단계** 안의 일이에요.
5. **기능 동작** — 6단계에서 BPP가 만들어지고, 11단계에서 `@Async` 메서드가 있는 빈이 프록시로 감싸져요([[03-09_비동기와_스케줄링|03-09]]).

### 4.1 `@Import`가 받는 네 가지

| 가져오는 대상 | 컨테이너가 하는 일 | 빈이 되나? | 대표 예 |
|---|---|---|---|
| **설정 클래스 · 일반 컴포넌트** | 설정 클래스로 해석(그 안의 `@Bean`·`@Import` …까지 재귀) | **된다** — 이름은 **패키지 포함 클래스 이름** | `@EnableScheduling` → `SchedulingConfiguration` |
| **`ImportSelector`** | 생성 → `selectImports()`가 준 이름들을 다시 `@Import` 처리 | 안 된다 | `@EnableAsync` → `AsyncConfigurationSelector` |
| **`ImportBeanDefinitionRegistrar`** | 생성 → 설정 클래스 처리가 끝난 뒤 `registerBeanDefinitions()` 호출 | 안 된다 | `@EnableAspectJAutoProxy` → `AspectJAutoProxyRegistrar` |
| **`BeanRegistrar`** (7.0) | 생성 → `register(BeanRegistry, Environment)` 호출 | 안 된다 | [[02-04_빈_등록_방법_총정리\|02-04]] 5.4 |

선택기와 등록기는 **빈이 아니라서** `@Autowired`를 못 받아요. 대신 `EnvironmentAware` · `BeanFactoryAware` · `BeanClassLoaderAware` · `ResourceLoaderAware`를 구현하거나, **생성자 파라미터**로 `Environment` · `BeanFactory` · `ClassLoader` · `ResourceLoader`를 받을 수 있어요(두 인터페이스의 자바독).

### 4.2 대표 `@Enable*` 해부

| 스위치 | `@Import` 대상 (형태) | 결국 등록되는 것 |
|---|---|---|
| `@EnableScheduling` | `SchedulingConfiguration` (설정 클래스) | `ScheduledAnnotationBeanPostProcessor` |
| `@EnableAsync` | `AsyncConfigurationSelector` (선택기) | PROXY: `ProxyAsyncConfiguration` → `AsyncAnnotationBeanPostProcessor` |
| `@EnableTransactionManagement` | `TransactionManagementConfigurationSelector` (선택기) | PROXY: `AutoProxyRegistrar` + `ProxyTransactionManagementConfiguration` |
| `@EnableAspectJAutoProxy` | `AspectJAutoProxyRegistrar` (등록기) | `AnnotationAwareAspectJAutoProxyCreator`(자동 프록시 생성기) |
| `@ImportHttpServices` (7.0) | `ImportHttpServiceRegistrar` (등록기) | HTTP 인터페이스마다 클라이언트 프록시 빈 ([[07-03_HTTP_인터페이스_클라이언트\|07-03]]) |
| `@EnableJpaRepositories` (Spring Data) | `JpaRepositoriesRegistrar` (등록기) | 리포지토리 인터페이스마다 빈 ([[10-01_Spring_Data_철학과_리포지토리\|10-01]]) |

규칙이 보여요. **고정 묶음이면 설정 클래스, 속성에 따라 묶음이 바뀌면 선택기, 빈 개수가 스캔 결과·속성에 따라 달라지면 등록기**예요. `@EnableJpaRepositories`·`@ImportHttpServices`처럼 "패키지를 훑어 인터페이스마다 빈 하나"는 `@Bean`으로 표현할 수 없어서 등록기를 써요.

### 4.3 DeferredImportSelector — "모두 읽은 뒤에"

보통 선택기는 **만나는 즉시** 실행돼요. `DeferredImportSelector`는 모아 두었다가 **모든 설정 클래스 해석이 끝난 뒤** 실행돼요(자바독: "runs after all @Configuration beans have been processed. This type of selector can be particularly useful when the selected imports are @Conditional").

Boot의 `@EnableAutoConfiguration`이 바로 `@Import(AutoConfigurationImportSelector.class)`이고, 이게 `DeferredImportSelector`예요. 그래서 자동 구성은 **사용자 설정을 다 읽은 다음에** 들어오고, `@ConditionalOnMissingBean`이 "사용자가 이미 만든 빈이 있나?"를 정확히 볼 수 있어요([[02-14_Conditional과_조건부_빈|02-14]]). Boot 문서도 이 두 조건을 자동 구성에만 쓰라고 하면서 "guaranteed to load after any user-defined bean definitions have been added"라고 적어요.

---

## 5. 🟡 코드로 보기

> 예제는 `import`를 생략했어요. 도메인은 [[02-02_IoC와_DI|02-02]] 5.1, `PaymentClient`(record)는 [[02-04_빈_등록_방법_총정리|02-04]], `CallLog`·`CallLogPostProcessor`는 [[02-12_컨테이너_확장_포인트|02-12]] 5.2와 같아요. 이 환경에서는 스프링을 실행할 수 없어서 **쓰는 API를 v7.0.9 소스와 대조**하고, 출력은 소스의 처리 순서로 계산했어요.

### 5.1 세 형태를 한 컨테이너에서 — 무엇이 빈으로 남나

```java
package cafe.config;
@Configuration
public class ClockConfig {                                      // (A) 설정 클래스
    @Bean Clock clock() { return Clock.system(ZoneId.of("Asia/Seoul")); }
}

package cafe.payment;
@Configuration
public class TossPaymentConfig {
    @Bean PaymentClient paymentClient() { return new PaymentClient("toss"); }
}
@Configuration
public class KakaoPaymentConfig {
    @Bean PaymentClient paymentClient() { return new PaymentClient("kakao"); }
}

public class PaymentSelector implements ImportSelector {         // (B) 선택기
    private final Environment env;
    public PaymentSelector(Environment env) { this.env = env; }  // ① 생성자로 Environment
    @Override
    public String[] selectImports(AnnotationMetadata importingClassMetadata) {
        boolean kakao = "kakao".equals(env.getProperty("cafe.payment.provider"));
        return new String[] {(kakao ? KakaoPaymentConfig.class : TossPaymentConfig.class).getName()};  // ② 이름을 돌려준다
    }
}

package cafe.stock;
public class StockService {
    private final String store;
    public StockService(String store) { this.store = store; }
}
public class StockRegistrar implements ImportBeanDefinitionRegistrar {   // (C) 등록기
    @Override
    public void registerBeanDefinitions(AnnotationMetadata importingClassMetadata, BeanDefinitionRegistry registry) {
        registry.registerBeanDefinition("gangnamStockService",           // ③ 설계도를 직접
                BeanDefinitionBuilder.genericBeanDefinition(StockService.class)
                        .addConstructorArgValue("gangnam").getBeanDefinition());
    }
}

package cafe;
@Configuration
@Import({ClockConfig.class, PaymentSelector.class, StockRegistrar.class})
public class AppConfig { }

try (var context = new AnnotationConfigApplicationContext(AppConfig.class)) {
    Arrays.stream(context.getBeanDefinitionNames())
            .filter(name -> !name.startsWith("org.springframework"))      // 내부 빈 제외
            .forEach(System.out::println);
}
// 출력 (cafe.payment.provider 미설정):
// appConfig
// cafe.config.ClockConfig
// clock
// cafe.payment.TossPaymentConfig
// paymentClient
// gangnamStockService
```

① 선택기는 빈이 아니라서 `@Autowired`를 못 받지만, 생성자로 `Environment`·`BeanFactory`·`ClassLoader`·`ResourceLoader`를 받을 수 있어요.
② 선택기는 **클래스 이름(문자열)을** 돌려줘요. 클래스패스에 없을 수도 있는 클래스를 로딩 없이 언급할 수 있어요.
③ 등록기는 `BeanDefinitionRegistry`에 설계도를 직접 올려요. 7.0이라면 `BeanRegistrar`로 더 짧게 써요.

출력에서 보이는 규칙이에요.
- import된 설정 클래스는 이름이 **`cafe.config.ClockConfig`처럼 패키지 포함**이에요(`ConfigurationClassPostProcessor.IMPORT_BEAN_NAME_GENERATOR` = `FullyQualifiedAnnotationBeanNameGenerator`). 스캔이었다면 `clockConfig`예요.
- `PaymentSelector`·`StockRegistrar`·`KakaoPaymentConfig`는 **목록에 없어요.** 선택기·등록기는 빈이 아니고, 고르지 않은 설정 클래스는 해석조차 안 돼요.
- import된 설정 클래스가 먼저 해석을 마치고 `AppConfig`가 마지막이에요. 등록기의 빈은 `AppConfig` 차례에 그 `@Bean`들 **뒤에** 등록돼요.

### 5.2 직접 만드는 `@EnableCallLog` — 속성을 가진 스위치

02-12의 `CallLogPostProcessor`를 한 줄로 켜는 스위치를 만들어 볼게요. 출력 머리말(`tag`)을 옵션으로 받아요. (02-12의 BPP에 `tag`를 받는 생성자를 추가해 `"[" + tag + "] "`로 출력한다고 가정해요.)

```java
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Import(CallLogConfiguration.class)                                    // ① 스위치의 정체
public @interface EnableCallLog {
    String tag() default "CallLog";                                    // ② 스위치의 옵션
}

@Configuration(proxyBeanMethods = false)
@Role(BeanDefinition.ROLE_INFRASTRUCTURE)                              // ③ 인프라 표시
public class CallLogConfiguration implements ImportAware {

    private String tag = "CallLog";

    @Override
    public void setImportMetadata(AnnotationMetadata importMetadata) {   // ④ 나를 부른 클래스의 정보
        Map<String, Object> attrs = importMetadata.getAnnotationAttributes(EnableCallLog.class.getName());
        if (attrs != null) {
            this.tag = (String) attrs.get("tag");
        }
    }

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    CallLogPostProcessor callLogPostProcessor() {                       // ⑤ 속성을 써야 해서 non-static
        return new CallLogPostProcessor(this.tag);
    }
}

@Configuration
@ComponentScan(basePackageClasses = {OrderService.class, RateDiscountPolicy.class})
@EnableCallLog(tag = "주문추적")                                       // ⑥ 사용자는 이 한 줄
public class CafeConfig { }

// main은 02-12 5.2와 같아요.
// 출력:
// 프록시인가? true
// [주문추적] rateDiscountPolicy.discount → 450
// 최종 금액: 4050
```

① 애노테이션 위의 `@Import`가 전부예요. `@EnableCallLog` 자체에는 아무 로직이 없어요.
② 사용자가 바꿀 수 있는 옵션은 애노테이션 속성으로 노출해요.
③ ⑤처럼 non-static `@Bean`으로 BPP를 만들면 이 설정 클래스가 6단계에 일찍 생성돼서 `BeanPostProcessorChecker`가 경고를 남겨요. 인프라 역할이면 그 경고에서 빠져요. 스프링의 `ProxyAsyncConfiguration`·`SchedulingConfiguration`도 똑같이 `@Role(ROLE_INFRASTRUCTURE)`를 달고 있어요.
④ `ImportAware`는 **import된 설정 클래스**만 받을 수 있는 Aware예요. 받은 메타데이터는 `CafeConfig`의 것이라 `@EnableCallLog(tag = "주문추적")`의 속성이 들어 있어요.
⑤ `this.tag`를 써야 하므로 인스턴스 메서드예요. 이 클래스는 BPP 생성을 위해 일찍 만들어지지만 `@Autowired` 같은 주입은 쓰지 않으니 안전해요. 스프링의 `ProxyAsyncConfiguration#asyncAdvisor()`가 정확히 이 모양이에요.
⑥ 사용자 코드는 한 줄이에요. 내부 BPP의 이름·순서·`static` 규칙을 몰라도 돼요.

### 5.3 등록기로 '개수가 정해지지 않은' 빈 — `@EnableStockServices`

```java
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Import(StockServicesRegistrar.class)
public @interface EnableStockServices {
    String[] stores();
}

public class StockServicesRegistrar implements ImportBeanDefinitionRegistrar {
    @Override
    public void registerBeanDefinitions(AnnotationMetadata metadata, BeanDefinitionRegistry registry) {
        Map<String, Object> attrs = metadata.getAnnotationAttributes(EnableStockServices.class.getName());
        for (String store : (String[]) attrs.get("stores")) {                         // ① 속성 개수만큼
            registry.registerBeanDefinition(store + "StockService",
                    BeanDefinitionBuilder.genericBeanDefinition(StockService.class)
                            .addConstructorArgValue(store).getBeanDefinition());
        }
    }
}

@Configuration
@EnableStockServices(stores = {"gangnam", "hongdae", "jamsil"})
public class StockConfig { }

// context.getBeansOfType(StockService.class).keySet() 출력:
// [gangnamStockService, hongdaeStockService, jamsilStockService]
```

① 등록기는 `ImportAware` 없이도 **메서드 인자로** 부른 쪽의 메타데이터를 받아요. 매장이 늘면 애노테이션 속성만 바꾸면 돼요. 설정 **파일** 값에 따라 개수가 바뀐다면 [[02-04_빈_등록_방법_총정리|02-04]] 5.4의 `BeanRegistrar`가 더 잘 맞아요.

> [!example] 🧪 직접 해보기
> 1. 5.1을 JVM 옵션 `-Dcafe.payment.provider=kakao`로 실행해 보세요. 목록의 `cafe.payment.TossPaymentConfig`가 `cafe.payment.KakaoPaymentConfig`로 바뀌어요.
> 2. Boot 프로젝트에서 `@EnableScheduling`을 지우고 `--debug`로 실행해 조건 평가 보고서에서 `TaskSchedulingConfigurations.TaskSchedulerConfiguration`을 찾아보세요. Boot의 기본 `TaskScheduler`는 `@EnableScheduling`이 등록한 `internalScheduledAnnotationProcessor` 빈이 **있을 때만**(`@ConditionalOnBean(name = …)`) 만들어져요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`@EnableXxx` 애노테이션 안에 기능을 켜는 코드가 들어 있다"
> **왜 그렇게 생각하기 쉬울까?** 이름이 'Enable(켜다)'이고, 붙이자마자 기능이 생기니까요.
> ✅ **사실**: 애노테이션은 코드를 가질 수 없어요. `@EnableScheduling`의 본문은 비어 있고, 실제 일은 메타 애노테이션 `@Import(SchedulingConfiguration.class)`가 불러온 설정 클래스가 해요. 그 설정 클래스도 `ScheduledAnnotationBeanPostProcessor` 빈 하나를 등록할 뿐이에요. **스위치 → 설정 클래스 → 후처리기 빈**의 3단 구조예요.

> [!failure] ❌ 오해 2: "`ImportSelector`나 등록기도 빈이니 `@Autowired`로 다른 빈을 받을 수 있다"
> **왜 그렇게 생각하기 쉬울까?** 스프링이 만들어 주는 객체는 다 빈처럼 느껴져요.
> ✅ **사실**: 둘은 `ParserStrategyUtils.instantiateClass()`로 **설정 해석 도중에** 직접 생성되고 빈 목록에 오르지 않아요(5.1 출력). 그때는 빈이 하나도 없는 5단계라서 받을 수 있는 건 `Environment`·`BeanFactory`·`ClassLoader`·`ResourceLoader`(생성자 또는 Aware)뿐이에요. `BeanFactory`를 받았다고 `getBean()`을 부르면 [[02-12_컨테이너_확장_포인트|02-12]] 함정 3(이른 생성)에 그대로 걸려요.

> [!failure] ❌ 오해 3: "Boot는 `@EnableAsync`·`@EnableScheduling`을 자동으로 켜 준다"
> **왜 그렇게 생각하기 쉬울까?** Boot는 웬만한 건 다 자동 구성해 주니까요.
> ✅ **사실**: 둘 다 Boot가 켜 주지 않아요([[03-09_비동기와_스케줄링|03-09]]). Boot는 실행기·스케줄러 같은 **재료 빈**만 준비하고, 기본 `TaskScheduler`는 오히려 `@EnableScheduling`의 처리기 빈이 **있을 때만** 만들어요(🧪 2).

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 같은 `@Enable*`을 두 설정 클래스에 붙이고 서로 다른 옵션을 줌
> **증상**: 한 곳은 `@EnableAsync(proxyTargetClass = true)`, 다른 곳은 기본값인데, 어느 옵션이 적용될지 실행마다 헷갈려요.
> **원인**: 같은 설정 클래스(`ProxyAsyncConfiguration`)가 두 번 import되면 **한 번만** 처리되고(`existingClass.mergeImportedBy`), `ImportAware`는 `ImportStack#getImportingClassFor()`가 돌려주는 **마지막으로 등록된** 부른 클래스의 속성만 받아요. 결국 해석 순서가 옵션을 정해요. 내부 BPP 빈 이름도 고정(`internalAsyncAnnotationProcessor`)이라 둘이 될 수 없어요.
> **해결**: `@Enable*`은 **한 곳**(보통 메인 클래스나 전용 설정 클래스)에만 붙여요.

> [!warning] ⚠️ 함정 2: 메인 클래스에 붙인 `@Enable*`이 테스트 슬라이스를 깨뜨림
> **증상**: `@WebMvcTest`가 "`No qualifying bean of type …`"으로 실패하는데, 원인은 메인 클래스의 `@EnableJpaRepositories`예요.
> **원인**: 메인 클래스는 **모든 테스트 컨텍스트**의 출발점이라 그 `@Enable*`도 항상 처리돼요. 웹 슬라이스에는 JPA 빈이 없어요.
> **해결**: 기능별 `@Enable*`은 **별도 `@Configuration` 클래스**에 붙여요([[11-04_SpringBootTest와_슬라이스_테스트|11-04]]).

> [!warning] ⚠️ 함정 3: 등록기에서 BDRPP를 등록
> **증상**: 등록한 `BeanDefinitionRegistryPostProcessor`가 실행되지 않거나 순서가 꼬여요.
> **원인**: `ImportBeanDefinitionRegistrar` 자바독: "BeanDefinitionRegistryPostProcessor types may not be registered here, due to lifecycle constraints related to @Configuration class processing."
> **해결**: 설계도를 더 만들어야 하면 등록기 안에서 **직접** 등록하고, 후처리기가 필요하면 일반 `@Bean`(static)으로 등록해요.

**베스트 프랙티스**

- **세 형태 고르기**: 고정 묶음 → 설정 클래스, 애노테이션 속성으로 묶음 선택 → `ImportSelector`, 빈 개수가 동적 → 등록기(앱 코드라면 7.0 `BeanRegistrar`).
- **스위치의 설정 클래스는 `proxyBeanMethods = false` + `@Role(ROLE_INFRASTRUCTURE)`**: 스프링 자신의 `SchedulingConfiguration`·`ProxyAsyncConfiguration`이 그렇게 생겼어요.
- **자동으로 켜고 싶다면 `@Enable*`이 아니라 자동 구성**: 라이브러리를 '넣기만 하면 켜지게' 하려면 Boot의 `AutoConfiguration.imports` 파일에 등록하고 `@Conditional…`로 조건을 걸어요([[05-11_커스텀_자동_구성과_스타터|05-11]]).

---

## 8. 🔴 깊이 파기 — 내부 구현

모든 일은 `refresh()` 5단계의 `ConfigurationClassPostProcessor#processConfigBeanDefinitions()` → `ConfigurationClassParser#parse()` 안에서 일어나요. **v7.0.9 소스**로 따라가요.

> [!info]- 🔬 소스 코드로 확인 1 — `@Import`는 어떻게 모이나 (펼치기)
> `doProcessConfigurationClass()`는 한 설정 클래스를 이 순서로 해석해요: 중첩 클래스 → `@PropertySource` → `@ComponentScan`(즉시 스캔) → **`@Import`** → `@ImportResource` → `@Bean` 메서드 → 인터페이스의 default `@Bean` 메서드 → 부모 클래스.
>
> `@Import` 값은 `getImports()` → `collectImports()`가 재귀로 모아요.
> ```java
> if (visited.add(sourceClass)) {
>     for (SourceClass ifc : sourceClass.getInterfaces()) {
>         collectImports(ifc, imports, visited);             // 7.0: 구현한 인터페이스의 @Import
>     }
>     for (SourceClass annotation : sourceClass.getAnnotations()) {
>         if (!annName.equals(Import.class.getName())) {
>             collectImports(annotation, imports, visited);  // 메타 애노테이션(@EnableXxx) 안의 @Import
>         }
>     }
>     imports.addAll(sourceClass.getAnnotationAttributes(Import.class.getName(), "value"));  // 직접 붙인 것은 마지막
> }
> ```
> 순서가 의미 있어요. `@Import` 자바독 그대로 "directly declared imports"가 메타 애노테이션·인터페이스의 import보다 **나중에** 처리돼서, 직접 붙인 쪽이 빈을 덮어쓸 수 있어요. 인터페이스 쪽 수집은 소스 주석에 "As of Spring Framework 7.0"이라고 적혀 있어요.
>
> 📁 `spring-context/.../annotation/ConfigurationClassParser.java`

> [!info]- 🔬 소스 코드로 확인 2 — `processImports()`의 네 갈래 (펼치기)
> ```java
> if (candidate.isAssignable(ImportSelector.class)) {
>     ImportSelector selector = ParserStrategyUtils.instantiateClass(…);
>     if (selector instanceof DeferredImportSelector deferredImportSelector) {
>         this.deferredImportSelectorHandler.handle(configClass, deferredImportSelector);  // 미뤄 둠
>     } else {
>         String[] importClassNames = selector.selectImports(currentSourceClass.getMetadata());
>         processImports(configClass, currentSourceClass, asSourceClasses(importClassNames, filter), filter, false); // 재귀
>     }
> }
> else if (candidate.isAssignable(BeanRegistrar.class)) { … configClass.addBeanRegistrar(…); }          // 7.0
> else if (candidate.isAssignable(ImportBeanDefinitionRegistrar.class)) { … configClass.addImportBeanDefinitionRegistrar(…); }
> else { this.importStack.registerImport(…); processConfigurationClass(candidate.asConfigClass(configClass), filter); }
> ```
> - 선택기 결과는 **다시 `processImports()`로** 들어가요. 그래서 선택기가 또 다른 선택기나 등록기를 돌려줘도 돼요(`TransactionManagementConfigurationSelector`가 등록기 `AutoProxyRegistrar` + 설정 클래스를 함께 돌려주는 것처럼).
> - 등록기는 **보관만** 해요. 실제 호출은 파싱이 다 끝난 뒤 `ConfigurationClassBeanDefinitionReader#loadBeanDefinitionsForConfigurationClass()`가 `@Bean` → `@ImportResource` → 등록기 → `BeanRegistrar` 순서로 해요(5.1 출력 순서의 이유).
> - `importStack`은 A가 B를, B가 A를 import하는 고리를 감지해 `CircularImportProblem`으로 보고해요.
>
> 📁 `spring-context/.../annotation/ConfigurationClassParser.java`, `.../ConfigurationClassBeanDefinitionReader.java`, `.../ParserStrategyUtils.java`

> [!info]- 🔬 소스 코드로 확인 3 — `ImportAware`는 누가 채워 주나 (펼치기)
> 파싱 중에 `importStack.registerImport(importingClassMetadata, importedClassName)`으로 "누가 누구를 import했나"가 `ImportRegistry`에 기록돼요. `ConfigurationClassPostProcessor`는 이 레지스트리를 싱글톤으로 등록하고, `postProcessBeanFactory()`에서 `ImportAwareBeanPostProcessor`를 추가해요. 이 BPP의 `postProcessBeforeInitialization()`은 빈이 `ImportAware`면 `ir.getImportingClassFor(ClassUtils.getUserClass(bean).getName())`으로 부른 클래스의 메타데이터를 찾아 `setImportMetadata()`에 넣어요.
>
> 즉 `ImportAware`는 **BPP가 초기화 직전에** 넣어 줘요. 그래서 5.2의 `@Bean` 메서드(⑤)가 불리기 전에 `tag`가 채워져 있어요. 스캔으로 등록된 클래스는 '부른 클래스'가 없어서 불리지 않아요. `BeanRegistrar`가 `ImportAware`를 구현하면 빈이 아니므로 `processImports()`가 생성 직후 바로 넣어 줘요.
>
> 📁 `spring-context/.../annotation/ConfigurationClassPostProcessor.java`, `.../ImportRegistry.java`

> [!info]- 🔬 소스 코드로 확인 4 — Deferred 처리와 Boot 자동 구성 (펼치기)
> `parse()`는 넘겨받은 설정 후보를 모두 해석한 **마지막 줄**에서 `this.deferredImportSelectorHandler.process()`를 불러요. 미뤄 둔 선택기들은 `DEFERRED_IMPORT_COMPARATOR`(`Ordered`·`@Order`)로 정렬되고, `getImportGroup()`이 같은 것끼리 **그룹**으로 묶여 `Group#process()` → `Group#selectImports()`로 한꺼번에 처리돼요.
>
> Boot `AutoConfigurationImportSelector`(`DeferredImportSelector`, 순서 `Ordered.LOWEST_PRECEDENCE - 1`)의 흐름이에요.
> 1. `getCandidateConfigurations()` → `ImportCandidates.load(AutoConfiguration.class, …)`가 클래스패스의 모든 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 파일을 읽어요. Boot 4.1.1 소스에는 이 파일이 `core`·`module` 아래 **96개 모듈에 나뉘어** 있어요.
> 2. 중복 제거 → `spring.autoconfigure.exclude`·`exclude` 속성 반영 → `getConfigurationClassFilter()`로 **클래스 조건 같은 빠른 필터**를 미리 적용
> 3. `AutoConfigurationGroup`이 `@AutoConfiguration(before/after)` 등으로 정렬
> 4. 이 선택기는 `getExclusionFilter()`도 제공해서, 걸러진 자동 구성 클래스는 **로딩조차 안 하고** 건너뛰어요
>
> 맨 앞의 스위치 `spring.boot.enableautoconfiguration=false`(`EnableAutoConfiguration.ENABLED_OVERRIDE_PROPERTY`)면 `selectImports()`가 빈 배열을 돌려줘요. 나머지는 [[05-05_자동_구성의_원리|05-05]]에서 해부해요.
>
> 📁 `spring-context/.../annotation/ConfigurationClassParser.java`(`DeferredImportSelectorHandler`) · `spring-boot-autoconfigure/.../AutoConfigurationImportSelector.java`, `spring-boot/.../context/annotation/ImportCandidates.java`

> [!info]- 🔬 설계 의도 — 왜 '애노테이션 + @Import'일까 (펼치기)
> - **XML 네임스페이스의 대체**: `<task:annotation-driven/>`(파서 `AnnotationDrivenBeanDefinitionParser`)가 하던 "태그 하나 = 인프라 묶음 등록"을 자바 설정에서 하려면 '태그'가 필요했고, 그게 메타 `@Import`를 단 애노테이션이에요. `@EnableScheduling` 자바독도 "similar to functionality found in Spring's `<task:*>` XML namespace"라고 적어요.
> - **이름은 사용자 것, 구현은 프레임워크 것**: 사용자는 `@EnableAsync`라는 안정된 API만 알고, 그 뒤의 선택기·설정 클래스·BPP 구성은 버전마다 바뀌어도 돼요.
> - **문자열로 고르는 이유**: 선택기가 `String[]`을 돌려주니 AspectJ 같은 **선택적 의존성**을 이름으로만 언급할 수 있어요(`AsyncConfigurationSelector`의 `AspectJAsyncConfiguration` 이름 상수). 그 모드를 고르지 않으면 클래스가 없어도 괜찮아요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Spring 3.0 | `@Import` | 설정 클래스끼리 조립 (XML `<import/>`의 자바판) |
> | Spring 3.1 | `ImportSelector`, `ImportBeanDefinitionRegistrar`, `ImportAware`, `@EnableScheduling`·`@EnableAsync`·`@EnableTransactionManagement`·`@EnableAspectJAutoProxy`·`@EnableCaching`·`@EnableWebMvc` | **`@Enable*` 시대 시작** — XML 네임스페이스 없이 기능 켜기 |
> | Spring 4.0 | `DeferredImportSelector` | Boot 1.0(2014)의 자동 구성 토대 |
> | Spring 4.2 | `@Import`로 일반 컴포넌트 클래스 가져오기 | 스캔 없이 명시적 조립 |
> | Spring 5.0 | `DeferredImportSelector.Group` | 여러 선택기의 결과를 모아 정렬·필터 |
> | Spring 5.2 | 등록기의 `BeanNameGenerator` 인자 메서드, `IMPORT_BEAN_NAME_GENERATOR`, `ImportSelector#getExclusionFilter`(5.2.4) | 이름 전략 통일, 로딩 전 필터 |
> | Boot 2.7 → 3.0 | 자동 구성 등록을 `spring.factories`에서 `…AutoConfiguration.imports` 파일로 이동 → 3.0에서 `spring.factories` 방식 제거 | 자동 구성 전용 목록 파일 |
> | Spring 7.0 | `BeanRegistrar`를 `@Import`로, **인터페이스에 붙인 `@Import`** 수집, `@ImportHttpServices` | 프로그래매틱 등록의 1급 지원, 마커 인터페이스로 import |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - `@EnableXxx` = **메타 `@Import`가 달린 빈 애노테이션**. 일은 import된 설정 클래스 · 선택기 · 등록기가 해요.
> - 설정 클래스는 **빈이 되고**(이름은 패키지 포함), 선택기 · 등록기는 **빈이 아니에요**(5단계에 잠깐 생성).
> - 고정 묶음 → 설정 클래스, 속성으로 선택 → `ImportSelector`, 개수가 동적 → 등록기. 옵션은 `ImportAware`나 메서드 인자의 메타데이터로 읽어요.
> - `DeferredImportSelector`는 **사용자 설정을 다 읽은 뒤** 실행 → Boot 자동 구성이 `@ConditionalOnMissingBean`으로 양보할 수 있는 이유.
> - 🔑 **한 문장 암기**: "**Enable은 신청서, Import는 구성표 — 일은 뒤에 숨은 설정 클래스와 후처리기가 한다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[02-04_빈_등록_방법_총정리|02-04 빈 등록]], [[02-05_Configuration과_CGLIB|02-05 설정 클래스]], [[02-12_컨테이너_확장_포인트|02-12 BPP]]
- 이 장을 기반으로 하는 개념: [[02-14_Conditional과_조건부_빈|02-14 @Conditional]] → [[05-04_SpringBootApplication_해부|05-04 @SpringBootApplication]] → [[05-05_자동_구성의_원리|05-05 자동 구성]] → [[05-11_커스텀_자동_구성과_스타터|05-11 커스텀 스타터]] → [[08-06_Transactional_동작_원리|08-06 @EnableTransactionManagement 뒤의 프록시]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.1에서 `AppConfig`의 `@Import`를 아래처럼 바꾸고 `-Dcafe.payment.provider=kakao`로 실행했어요. 출력은?

```java
@Import({StockRegistrar.class, PaymentSelector.class})
public class AppConfig {
    @Bean Clock clock() { return Clock.systemUTC(); }
}
```

> [!success]- 정답과 해설
> ```
> appConfig
> cafe.payment.KakaoPaymentConfig
> paymentClient
> clock
> gangnamStockService
> ```
> 등록기는 `@Import` 목록에서 앞에 있어도 **보관만** 돼요. 선택기가 고른 `KakaoPaymentConfig`가 먼저 해석을 마치고 등록돼요. `AppConfig` 차례에는 `@Bean`(`clock`)이 먼저, 등록기(`gangnamStockService`)가 나중이에요(`loadBeanDefinitionsForConfigurationClass`의 순서). `ClockConfig`는 import하지 않았으니 없어요.

**문제 2. (버그 찾기)** 아래 선택기는 시작할 때 실패하거나 값이 항상 비어 있어요. 왜일까요?

```java
public class PaymentSelector implements ImportSelector {
    @Autowired
    private PaymentProperties properties;          // 결제 설정 빈

    @Override
    public String[] selectImports(AnnotationMetadata metadata) {
        return new String[] {properties.configClassName()};
    }
}
```

> [!success]- 정답과 해설
> 선택기는 **빈이 아니라** `ParserStrategyUtils.instantiateClass()`로 직접 생성돼서 `@Autowired`가 처리되지 않아요. `properties`는 `null`이고 `selectImports()`에서 `NullPointerException`이 나요(파서가 `BeanDefinitionStoreException`으로 감싸 보고해요). 게다가 5단계에는 아직 빈이 없어요. 생성자로 `Environment`를 받아 `env.getProperty("cafe.payment.provider")`처럼 **설정 값에서 직접** 읽어야 해요(5.1 ①).

**문제 3. (설계 선택)** Spring Café 사내 라이브러리를 만들어요. (가) 감사 로그 BPP 하나를 켜는 스위치 (나) `mode = KAFKA` / `mode = LOG`에 따라 다른 설정 묶음을 쓰는 이벤트 발행 스위치 (다) 지정한 패키지의 `@CafeClient` 인터페이스마다 클라이언트 빈을 만드는 스위치. 각각 `@Import`의 어떤 형태가 알맞을까요?

> [!success]- 정답과 해설
> - (가) **설정 클래스** — 고정 묶음이에요(`@EnableScheduling` → `SchedulingConfiguration`과 같은 모양).
> - (나) **`ImportSelector`** — 속성으로 묶음을 고르는 `@EnableAsync`의 `AdviceModeImportSelector` 패턴이에요.
> - (다) **`ImportBeanDefinitionRegistrar`** — 스캔 결과에 따라 빈 개수가 달라지고, 메서드 인자로 부른 쪽의 메타데이터(패키지 속성)를 받아요. `@EnableJpaRepositories`·`@ImportHttpServices`와 같은 구조예요.

---

## 12. 🎤 면접 질문

> [!question]- Q. `@EnableXxx` 애노테이션은 어떻게 동작하나요?
> `@EnableXxx`는 메타 애노테이션으로 `@Import`를 달고 있습니다. `refresh()`의 BeanFactoryPostProcessor 단계에서 `ConfigurationClassPostProcessor`가 설정 클래스를 해석하며 이 `@Import`를 수집하고, 대상이 설정 클래스면 그 안의 `@Bean`을, `ImportSelector`면 반환한 클래스들을, `ImportBeanDefinitionRegistrar`면 직접 등록한 설계도를 컨테이너에 추가합니다. 예를 들어 `@EnableAsync`는 `AsyncConfigurationSelector`가 `ProxyAsyncConfiguration`을 고르고, 그것이 `AsyncAnnotationBeanPostProcessor`를 등록해 `@Async` 빈을 프록시로 감쌉니다.
>
> ↳ **꼬리 질문**: 애노테이션 속성(`proxyTargetClass` 등)은 어떻게 전달되나요? → import된 설정 클래스가 `ImportAware`를 구현하면 `ImportAwareBeanPostProcessor`가 부른 클래스의 `AnnotationMetadata`를 넣어 주고, 선택기·등록기는 메서드 인자로 같은 메타데이터를 받습니다.

> [!question]- Q. `ImportSelector`와 `DeferredImportSelector`의 차이는요?
> `ImportSelector`는 `@Import`를 만나는 즉시 실행되고, `DeferredImportSelector`는 모든 `@Configuration` 클래스의 해석이 끝난 뒤에 실행됩니다. 그래서 지연 선택기가 가져온 설정은 사용자 설정이 모두 등록된 상태에서 조건을 평가할 수 있습니다. Spring Boot의 `AutoConfigurationImportSelector`가 대표 예로, 자동 구성의 `@ConditionalOnMissingBean`이 사용자 빈을 보고 물러날 수 있는 근거입니다.
>
> ↳ **꼬리 질문**: Boot는 자동 구성 후보를 어디서 읽나요? → 클래스패스의 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 파일들입니다(2.7에서 도입, 3.0부터 `spring.factories` 방식 제거).

> [!question]- Q. `ImportBeanDefinitionRegistrar`는 언제 쓰나요?
> 빈의 개수나 구성이 애노테이션 속성·스캔 결과에 따라 달라져 `@Bean`으로 표현할 수 없을 때 설계도를 직접 등록하려고 씁니다. Spring Data `@EnableJpaRepositories`(리포지토리 인터페이스마다 빈), 7.0 `@ImportHttpServices`가 대표 예입니다. 앱 코드라면 7.0의 `BeanRegistrar`가 더 고수준이고 AOT를 지원합니다.

---

## ✅ 셀프 체크

- [ ] `@Import`의 대상 네 가지와, 그중 무엇이 빈이 되고 무엇이 안 되는지 설명할 수 있다
- [ ] `@EnableScheduling` · `@EnableAsync` · `@EnableAspectJAutoProxy`가 각각 어떤 형태로 무엇을 등록하는지 짚을 수 있다
- [ ] `ImportAware`로 속성을 읽는 `@EnableXxx`를 직접 만들 수 있다
- [ ] `DeferredImportSelector`가 사용자 설정 이후에 실행되는 것이 Boot 자동 구성에 왜 중요한지 설명할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Composing Java-based Configurations (`@Import`, 조건부 설정, `@ImportResource`)](https://docs.spring.io/spring-framework/reference/core/beans/java/composing-configuration-classes.html) — 확인 2026-10-22
- [Spring Boot Reference — Creating Your Own Auto-configuration](https://docs.spring.io/spring-boot/reference/features/developing-auto-configuration.html) — imports 파일, 조건 평가 순서, 확인 2026-10-22
- [Spring Boot 2.7 Release Notes — Auto-configuration Registration](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-2.7-Release-Notes) — 확인 2026-10-22
- [Spring Boot 3.0 Migration Guide — Auto-configuration Files](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide) — 확인 2026-10-22
- [Spring Framework 7.0 Release Notes](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Release-Notes) — `BeanRegistrar`, `@ImportHttpServices`, 확인 2026-10-22
- 소스 대조: `spring-framework` v7.0.9 — `@Import`·`ImportSelector`·`DeferredImportSelector`·`ImportBeanDefinitionRegistrar`·`ImportAware` 자바독, `ConfigurationClassParser`, `ConfigurationClassBeanDefinitionReader`, `ConfigurationClassPostProcessor`, `ParserStrategyUtils`, `SchedulingConfiguration`, `AsyncConfigurationSelector`·`AdviceModeImportSelector`·`ProxyAsyncConfiguration`, `TransactionManagementConfigurationSelector`, `AspectJAutoProxyRegistrar`, `AbstractHttpServiceRegistrar`, `TaskManagementConfigUtils` / `spring-boot` v4.1.1 — `AutoConfigurationImportSelector`, `ImportCandidates`, `TaskSchedulingConfigurations` / `spring-data-jpa`(GitHub main) — `EnableJpaRepositories`

---

⬅️ 이전: [[02-12_컨테이너_확장_포인트|02-12 컨테이너 확장 포인트]] · 🗺 [[02-00_IoC_컨테이너_개요|파트 지도]] · ➡️ 다음: [[02-14_Conditional과_조건부_빈|02-14 @Conditional과 조건부 빈 등록]]
