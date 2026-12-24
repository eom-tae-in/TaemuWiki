---
id: "02-14"
title: "@Conditional과 조건부 빈 등록"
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

# 02-14. @Conditional과 조건부 빈 등록

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: '이 조건일 때만 빈을 등록'은 어떻게 구현될까?
>
> 이 장을 마치면,
> - `Condition`과 `ConditionContext`로 **나만의 조건 애노테이션을 만들 수 있어요**
> - `@Profile`이 `@Conditional(ProfileCondition.class)`라는 사실을 **소스로 설명할 수 있어요**
> - `ConfigurationCondition`의 두 평가 단계(PARSE_CONFIGURATION · REGISTER_BEAN)를 **구분하고, 조건에 맞는 단계를 고를 수 있어요**
> - Boot `@ConditionalOn*`의 종류와 `@ConditionalOnBean`의 **순서 함정을 설명할 수 있어요**
> - 조건 평가 보고서(`--debug`)를 읽고 **"왜 이 빈이 없지?"의 원인을 찾을 수 있어요**
>
> ⏱ 40분 · 난이도 🔴 심화 · 선수 지식: [[02-13_Import와_Enable_원리|02-13 @Import와 @Enable*]] · 📌 기준 Spring Framework 7.0.9 · Boot 4.1.1 (확인 2026-10-22)

> **한 줄 요약**: `@Conditional`은 빈 **설계도를 등록하기 직전**에 `Condition#matches()`에게 "등록해도 돼?"를 묻는 **거부권**이고, `@Profile`과 Boot의 `@ConditionalOn*`이 모두 그 위에 지어졌어요.

🗺 **지금 어디쯤?** `스프링 코어` › `02 IoC 컨테이너` › **@Conditional** — 앞 장에서 `@Import`로 설정 묶음을 통째로 들여오는 법을 봤어요. 이 장에서는 그 묶음과 빈 하나하나를 **조건에 따라 넣고 빼는 법**을 봐요. 다음 장에서는 이렇게 등록된 설계도(BeanDefinition) 자체와 컨텍스트 계층을 열어 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **조건(`Condition`)** | `matches()` 하나로 "등록해도 된다/안 된다"를 답하는 객체 |
| **`@Conditional`** | "이 조건 클래스들이 **모두** 통과해야 등록해"라고 붙이는 애노테이션 |
| **`ConditionContext`** | 조건이 판단에 쓸 재료 상자. 설정값(`Environment`), 설계도 명부(`BeanDefinitionRegistry`), 클래스로더 … |
| **`AnnotatedTypeMetadata`** | 조건이 붙은 클래스·메서드의 **애노테이션 정보**. 조건 애노테이션의 속성을 여기서 읽어요 |
| **프로파일(profile)** | `local`, `prod`처럼 환경에 붙인 이름표. 활성화된 이름표에 맞는 빈만 등록 ([[03-01_Environment와_프로파일\|03-01]]) |
| **평가 단계** | 조건을 **언제** 묻느냐. 설정 클래스를 해석할 때(PARSE_CONFIGURATION)와 설계도를 등록할 때(REGISTER_BEAN) |
| **조건 평가 보고서** | Boot가 "어떤 자동 구성이 왜 켜지고 꺼졌는지" 적어 주는 목록 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**는 로컬 개발에서는 **가짜 결제**(`PaymentClient("fake")`)를, 운영에서는 **토스 결제**를 써야 해요. 조건 기능이 없으면 이렇게 하게 돼요.

```java
@Configuration
public class PaymentConfig {
    @Bean
    PaymentClient paymentClient(Environment env) {
        if (env.matchesProfiles("local")) {          // ① 메서드 안의 if
            return new PaymentClient("fake");
        }
        return new PaymentClient("toss");
    }
}
```

1. **'무엇을 만들지'만 바꿀 수 있다** — 빈은 **반드시 등록**돼요. "운영에서는 이 빈 자체가 없어야 한다", "다른 빈이 이미 있으면 등록하지 마라"는 표현할 수 없어요.
2. **묶음 단위로 끄기 어렵다** — 결제 관련 빈이 열 개면 `if`도 열 개예요. 설정 클래스 하나를 통째로 켜고 끌 수 없어요.
3. **없는 라이브러리를 다룰 수 없다** — 토스 SDK가 클래스패스에 없는 환경에서는 `new TossClient()`가 들어 있는 클래스를 **로딩하는 순간** 실패해요. 메서드 안의 `if`로는 막을 수 없어요.

**해결 아이디어**: 빈 **설계도를 명부에 올리기 직전**에 "올려도 돼?"를 묻는 **거부권**을 두는 거예요. 거부되면 설계도가 아예 생기지 않으니 객체도, 클래스 로딩도 없어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 본사 매뉴얼(설정 클래스)의 채용 공고마다 **"조건부 채용 메모"가** 붙어 있어요. "**로컬 매장일 때만**"(`@Profile("local")`), "**계산대 직원이 아직 없을 때만**"(`@ConditionalOnMissingBean`), "**에스프레소 머신이 있을 때만**"(`@ConditionalOnClass`). 매니저(컨테이너)는 공고를 **게시판(명부)에 붙이기 직전**에 메모를 확인해서, 조건이 안 맞으면 공고를 버려요. 공고가 없으니 채용도 없어요.
>
> 메모 하나에 조건이 여러 개면 **전부** 맞아야 해요. 그리고 매뉴얼 표지에 붙은 메모(설정 클래스의 조건)가 안 맞으면 그 매뉴얼의 공고 **전부**를 버려요.
>
> **비유와 실제가 다른 점**: 매니저는 이미 출근한 직원을 보고 판단할 수 있지만, 스프링의 조건은 **직원(빈 인스턴스)을 볼 수 없어요.** 공고(설계도)와 매장 정보(설정값·클래스패스)만 봐요. 그리고 판단 시점이 정해져 있어서, **나중에 붙을 공고는 모른 채** 판단해요 — 이게 7장 함정 1의 원인이에요.

---

## 4. 🟢 핵심 개념과 동작 원리

```mermaid
flowchart TB
    A["① 설정 클래스 해석<br>processConfigurationClass"] -->|"PARSE_CONFIGURATION"| B{"클래스 조건<br>통과?"}
    B -->|"아니오"| X["클래스 전체 무시<br>@Bean · @Import · @ComponentScan 포함"]
    B -->|"예"| C["② 스캔 후보 · register 클래스<br>후보마다 조건 평가"]
    C --> D["③ 설계도 등록<br>loadBeanDefinitions"]
    D -->|"REGISTER_BEAN"| E{"클래스 · @Bean 메서드<br>조건 통과?"}
    E -->|"예"| OK["④ 명부에 등록"]
    E -->|"아니오"| SKIP["④ 등록 안 함"]
```

1. **설정 클래스 해석 (PARSE_CONFIGURATION)** — `refresh()` 5단계의 `ConfigurationClassParser`가 설정 클래스를 읽기 **전에** 조건을 물어요. 거부되면 그 클래스의 `@Bean`·`@Import`·`@ComponentScan`까지 **통째로** 무시돼요(`@Conditional` 자바독: "all of the @Bean methods, @Import annotations, and @ComponentScan annotations associated with that class will be subject to the conditions").
2. **후보마다 평가** — 컴포넌트 스캔은 후보 클래스마다, `register(…)`는 등록하는 클래스마다 조건을 물어요.
3. **설계도 등록 (REGISTER_BEAN)** — 해석이 모두 끝난 뒤 `ConfigurationClassBeanDefinitionReader`가 설정 클래스와 `@Bean` 메서드마다 **한 번 더** 물어요. 이 시점에는 앞서 처리된 설정의 설계도가 명부에 올라 있어요.
4. **등록 또는 건너뜀** — 조건이 여럿이면 `@Order` 순으로 정렬해 차례로 묻고, **하나라도 `false`면 건너뛰어요**(AND). 조건 객체는 `BeanUtils.instantiateClass()`로 만든 **빈이 아닌 객체**예요.

### 4.1 `@Profile`의 정체

`@Profile`은 별도 기능이 아니라 조건 하나예요.

```java
@Conditional(ProfileCondition.class)         // @Profile 애노테이션 선언부
public @interface Profile { String[] value(); }

class ProfileCondition implements Condition {
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        MultiValueMap<String, Object> attrs = metadata.getAllAnnotationAttributes(Profile.class.getName());
        if (attrs != null) {
            for (Object value : attrs.get("value")) {
                if (context.getEnvironment().matchesProfiles((String[]) value)) {
                    return true;                     // 하나라도 맞으면 통과
                }
            }
            return false;
        }
        return true;
    }
}
```

값이 여러 개(`@Profile({"local", "dev"})`)면 **OR**이고, `"prod & !maintenance"` 같은 표현식도 써요. 표현식 문법과 프로파일 활성화 방법은 [[03-01_Environment와_프로파일|03-01]]에서 다뤄요.

### 4.2 두 평가 단계 — `ConfigurationCondition`

보통의 `Condition`은 1번(PARSE)과 3번(REGISTER) **양쪽에서** 불려요. `ConfigurationCondition`을 구현하면 `getConfigurationPhase()`로 **한쪽만** 고를 수 있어요.

| 단계 | 언제 | 명부 상태 | 이런 조건에 |
|---|---|---|---|
| `PARSE_CONFIGURATION` | 설정 클래스를 **읽기 전** | 해석 중이라 불완전 | 설정값·클래스패스만 보는 조건 — 거부되면 해석 비용과 클래스 로딩을 아껴요 |
| `REGISTER_BEAN` | 설계도를 **등록할 때** | 앞서 처리된 설정들의 설계도가 있음 | "이 빈이 이미 있나?"처럼 **명부를 보는** 조건 |

Boot의 `OnBeanCondition`(`@ConditionalOnBean`·`@ConditionalOnMissingBean`)이 `REGISTER_BEAN`을 고르는 대표예요. PARSE 단계에서 명부를 보면 아직 해석 중인 설정의 빈을 놓치니까요.

### 4.3 Boot `@ConditionalOn*` 미리 보기

Boot는 `@Conditional` 위에 재사용 가능한 조건을 잔뜩 만들어 뒀어요. 자세한 동작과 자동 구성 속 쓰임은 [[05-05_자동_구성의_원리|05-05]]에서 해부해요.

| 분류 | 애노테이션 | 판단 기준 (조건 클래스) |
|---|---|---|
| 클래스 | `@ConditionalOnClass` · `@ConditionalOnMissingClass` | 클래스패스에 클래스가 있나 (`OnClassCondition`) |
| 빈 | `@ConditionalOnBean` · `@ConditionalOnMissingBean` · `@ConditionalOnSingleCandidate` | 명부에 그 타입·이름의 빈이 있나 (`OnBeanCondition`, REGISTER_BEAN) |
| 프로퍼티 | `@ConditionalOnProperty` · `@ConditionalOnBooleanProperty`(Boot 3.5) | 설정값 (`OnPropertyCondition`) |
| 기타 | `@ConditionalOnResource`, `@ConditionalOnWebApplication`, `@ConditionalOnExpression`(SpEL), `@ConditionalOnThreading`(3.2, 가상 스레드) | 리소스 · 앱 종류 · 표현식 · 스레딩 |

이 조건들은 모두 `SpringBootCondition`을 상속해, 판단 결과를 `ConditionEvaluationReport`에 **기록**해요. 그 기록이 4.4의 보고서가 돼요.

### 4.4 조건 평가 보고서 — "왜 이 빈이 없지?"

Boot 앱을 `--debug`(또는 `debug=true`)로 실행하면 `org.springframework.boot` 로거가 DEBUG가 되면서 `CONDITIONS EVALUATION REPORT`가 출력돼요. 시작이 실패했는데 디버그가 꺼져 있으면 "To display the condition evaluation report re-run your application with 'debug' enabled."라고 안내해요. Actuator를 쓰면 `/actuator/conditions` 엔드포인트(`@Endpoint(id = "conditions")`)로도 볼 수 있어요.

| 보고서 구역 | 뜻 |
|---|---|
| `Positive matches` | 조건이 **모두** 맞아 등록된 자동 구성·`@Bean` |
| `Negative matches` | 하나 이상 안 맞은 것. `Did not match:` 아래가 **이유** |
| `Exclusions` | `exclude`·`spring.autoconfigure.exclude`로 뺀 것 |
| `Unconditional classes` | 조건 없이 항상 들어가는 자동 구성 |

---

## 5. 🟡 코드로 보기

> 예제는 `import`를 생략했어요. `PaymentClient`(record)는 [[02-04_빈_등록_방법_총정리|02-04]]와 같아요. 이 환경에서는 스프링을 실행할 수 없어서 **쓰는 API를 v7.0.9 · Boot v4.1.1 소스와 대조**하고, 출력은 소스의 평가 순서로 계산했어요.

### 5.1 나만의 조건 애노테이션 — `@ConditionalOnPaymentProvider`

```java
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Conditional(OnPaymentProviderCondition.class)                               // ① 메타 애노테이션
public @interface ConditionalOnPaymentProvider {
    String value();
}

public class OnPaymentProviderCondition implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        Map<String, Object> attrs =
                metadata.getAnnotationAttributes(ConditionalOnPaymentProvider.class.getName());   // ②
        String expected = (String) attrs.get("value");
        String actual = context.getEnvironment().getProperty("cafe.payment.provider", "toss"); // ③
        return expected.equals(actual);
    }
}

@Configuration
public class PaymentConfig {
    @Bean
    @ConditionalOnPaymentProvider("toss")
    PaymentClient tossPaymentClient() { return new PaymentClient("toss"); }

    @Bean
    @ConditionalOnPaymentProvider("kakao")
    PaymentClient kakaoPaymentClient() { return new PaymentClient("kakao"); }
}

var context = new AnnotationConfigApplicationContext();
context.getEnvironment().getPropertySources()
        .addFirst(new MapPropertySource("cafe", Map.of("cafe.payment.provider", "kakao")));  // ④
context.register(PaymentConfig.class);
context.refresh();
System.out.println(context.getBean(PaymentClient.class));
System.out.println("tossPaymentClient 등록? " + context.containsBean("tossPaymentClient"));
context.close();
// 출력:
// PaymentClient[provider=kakao]
// tossPaymentClient 등록? false
```

① `@Conditional`을 메타 애노테이션으로 달면 **이름 있는 조건**이 돼요. Boot의 `@ConditionalOn*`도 전부 이 모양이에요.
② 조건이 붙은 **메서드의 메타데이터**에서 내 애노테이션의 속성을 읽어요. 하나의 조건 클래스를 여러 값으로 재사용할 수 있는 비결이에요.
③ `ConditionContext`에서 설정값을 읽어요. 빈 인스턴스가 아니라 **설정값·명부·클래스패스**만 보는 게 조건의 규칙이에요(`Condition` 자바독: "take care to never interact with bean instances").
④ 조건은 `refresh()` 5단계에 평가되니, 설정값은 **refresh 전에** 넣어야 해요. `tossPaymentClient`는 설계도부터 없어서 `containsBean`이 `false`예요. `PaymentClient` 빈이 하나뿐이라 `getBean(PaymentClient.class)`도 모호하지 않아요.

### 5.2 `@Profile` — 설정 클래스 단위로 켜고 끄기

```java
@Configuration
@Profile("local")                                         // ① 클래스 전체에 걸리는 조건
public class LocalPaymentConfig {
    @Bean PaymentClient paymentClient() { return new PaymentClient("fake"); }
}

@Configuration
@Profile("!local")                                        // ② local이 아닐 때
public class RealPaymentConfig {
    @Bean PaymentClient paymentClient() { return new PaymentClient("toss"); }
}
```

① `local` 프로파일이 꺼져 있으면 `LocalPaymentConfig`는 PARSE 단계에서 거부돼 **안의 `@Bean`이 하나도 읽히지 않아요.**
② `!`는 NOT이에요. 두 클래스가 같은 빈 이름(`paymentClient`)을 쓰지만 **동시에 등록되는 일이 없어서** Boot의 오버라이딩 금지([[02-04_빈_등록_방법_총정리|02-04]])에 걸리지 않아요.

### 5.3 Spring Café 실무 — "기본값은 주되, 사용자가 만들면 물러난다" (Spring Boot)

사내 공통 라이브러리에 결제 클라이언트 **기본 구성**을 넣는다고 해 볼게요.

```java
// src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
// cafe.payment.CafePaymentAutoConfiguration

@AutoConfiguration                                                                 // ① 자동 구성
@ConditionalOnBooleanProperty(name = "cafe.payment.enabled", matchIfMissing = true) // ② 끄는 스위치
public class CafePaymentAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean                                                      // ③ 반환 타입 기준
    PaymentClient paymentClient(Environment env) {
        return new PaymentClient(env.getProperty("cafe.payment.provider", "toss"));
    }
}

// 애플리케이션 쪽
@Configuration
@Profile("local")
public class LocalPaymentConfig {
    @Bean PaymentClient fakePaymentClient() { return new PaymentClient("fake"); }  // ④
}
```

① imports 파일에 적힌 자동 구성은 `DeferredImportSelector`로 **사용자 설정을 다 읽은 뒤** 처리돼요([[02-13_Import와_Enable_원리|02-13]]).
② `cafe.payment.enabled=false`면 이 자동 구성 전체가 꺼져요. 설정이 없으면(`matchIfMissing = true`) 켜져요.
③ 타입을 적지 않으면 `@Bean` 메서드의 **반환 타입**(`PaymentClient`)으로 찾아요. REGISTER_BEAN 단계에 평가돼요.
④ `local` 프로파일에서는 사용자의 `fakePaymentClient`가 먼저 명부에 올라서, ③이 "이미 있네"라며 물러나요. 그 밖의 환경에서는 `paymentClient`(`toss`)가 등록돼요.

> [!example] 🧪 직접 해보기 — 보고서로 원인 찾기
> 5.3을 `--spring.profiles.active=local --debug`로 실행하고 `Negative matches`에서 아래와 같은 모양의 항목을 찾아보세요(문구는 조건마다 조금씩 달라요).
> ```
>    CafePaymentAutoConfiguration#paymentClient:
>       Did not match:
>          - @ConditionalOnMissingBean (types: cafe.payment.PaymentClient; SearchStrategy: all) found beans of type 'cafe.payment.PaymentClient' fakePaymentClient (OnBeanCondition)
> ```
> 맨 끝 괄호가 **판단한 조건 클래스**, 그 앞이 **이유**예요. 이번엔 `local` 없이 실행해 같은 항목이 `Positive matches`로 옮겨 가는 것을 확인해요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`@Profile`과 `@Conditional`은 별개의 기능이다"
> **왜 그렇게 생각하기 쉬울까?** `@Profile`이 3.1에 먼저 나왔고, 쓰임새도 '환경 구분'으로 따로 소개돼요.
> ✅ **사실**: 4.0부터 `@Profile`은 `@Conditional(ProfileCondition.class)`예요(4.1 소스). 레퍼런스도 "The @Profile annotation is actually implemented by using a much more flexible annotation called @Conditional"이라고 적어요. 그래서 `@Profile`과 다른 조건을 함께 붙이면 **모두 통과해야**(AND) 등록돼요.

> [!failure] ❌ 오해 2: "조건 안에서 `getBean()`으로 다른 빈의 상태를 확인해도 된다"
> **왜 그렇게 생각하기 쉬울까?** `ConditionContext#getBeanFactory()`가 있으니 빈을 꺼내 써도 될 것 같아요.
> ✅ **사실**: 조건은 5단계, 빈이 하나도 없을 때 평가돼요. `Condition` 자바독은 "Conditions must follow the same restrictions as a BeanFactoryPostProcessor and take care to never interact with bean instances"라고 못 박아요. `getBean()`을 부르면 그 빈이 일찍 만들어져 후처리를 놓쳐요([[02-12_컨테이너_확장_포인트|02-12]] 함정 3). 명부(`containsBeanDefinition`, `getBeanNamesForType(type, true, false)`)만 보세요.

> [!failure] ❌ 오해 3: "부모 클래스에 붙인 `@Conditional`은 자식 설정 클래스에도 적용된다"
> **왜 그렇게 생각하기 쉬울까?** 다른 애노테이션처럼 상속될 것 같아요.
> ✅ **사실**: `@Conditional` 자바독: "Inheritance of @Conditional annotations is not supported; any conditions from superclasses or from overridden methods will not be considered." `@Conditional`은 `@Inherited`가 아니고, 이를 메타로 쓴 조합 애노테이션도 `@Inherited`로 선언하면 안 된다고 적혀 있어요. 조건은 **실제로 등록되는 클래스·메서드**에 직접 붙여요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 일반 `@Configuration`에서 `@ConditionalOnMissingBean`을 씀
> **증상**: 같은 코드가 어떤 환경에선 빈을 등록하고, 패키지 구조를 바꾸거나 클래스 이름을 바꾸면 안 등록돼요(또는 둘 다 등록돼 충돌).
> **원인**: REGISTER_BEAN 평가는 "**지금까지** 처리된 설계도"만 봐요. 사용자 설정끼리는 처리 순서가 스캔·import 순서에 달려 있어서, 내 조건이 평가될 때 상대 빈이 아직 없을 수 있어요. Boot 문서: "these conditions are evaluated based on what has been processed so far … we recommend using only @ConditionalOnBean and @ConditionalOnMissingBean annotations on auto-configuration classes".
> **해결**: 빈 존재 조건은 **자동 구성(imports 파일 + `@AutoConfiguration`)에만** 써요. 앱 안에서는 `@Profile`·`@ConditionalOnProperty`처럼 **순서와 무관한 조건**을 써요.

> [!warning] ⚠️ 함정 2: `@ComponentScan`과 빈 존재 조건을 한 설정 클래스에
> **증상**: 6.2 이상에서 시작 시 `ApplicationContextException: Component scan for configuration class [...] could not be used with conditions in REGISTER_BEAN phase: [...]`.
> **원인**: 스캔은 PARSE 단계에서 **즉시** 실행되는데, REGISTER_BEAN 조건은 그보다 늦게 평가돼요. 6.1까지는 이 조건을 스캔 시점에 앞당겨 평가해 결과가 부정확했고, 6.2부터는 아예 오류로 막아요(6.1.0 · 6.2.0 소스 대조).
> **해결**: 스캔하는 설정 클래스와 빈 존재 조건을 거는 설정 클래스를 **분리**해요.

> [!warning] ⚠️ 함정 3: 오버로드한 `@Bean` 메서드에 서로 다른 `@Profile`
> **증상**: `@Bean PaymentClient paymentClient()`와 `@Bean @Profile("local") PaymentClient paymentClient(Clock clock)`처럼 이름이 같은 두 메서드에 프로파일을 다르게 줬더니 기대와 다른 쪽이 등록돼요.
> **원인**: 같은 이름의 오버로드 메서드는 **같은 빈 하나의 후보 팩토리 메서드**로 묶여요. `@Profile` 자바독: "If the conditions are inconsistent, only the condition on the first declaration among the overloaded methods will matter."
> **해결**: 자바독 권고대로 **메서드 이름을 다르게** 하고 같은 빈 이름을 주거나(`@Bean("paymentClient")`), 5.2처럼 설정 클래스를 나눠요.

**베스트 프랙티스**

- **조건은 가볍고 결정적으로** — 설정값·클래스 존재·명부만 보고, 네트워크·DB 호출은 하지 않아요. 같은 입력이면 같은 답이어야 AOT([[16-07_AOT와_네이티브_이미지|16-07]])에서도 안전해요.
- **선택적 라이브러리는 이름 문자열로** — `@ConditionalOnClass(name = "…")`처럼 문자열을 쓰면 클래스가 없어도 조건 애노테이션을 읽는 단계에서 터지지 않아요([[01-05_클래스로더와_클래스패스|01-05]]).
- **"빈이 없다" 디버깅은 보고서부터** — 코드를 의심하기 전에 `--debug`의 `Negative matches`에서 그 빈을 검색해요.

---

## 8. 🔴 깊이 파기 — 내부 구현

모든 판단은 `ConditionEvaluator#shouldSkip()` 하나로 모여요. **v7.0.9 소스**로 봐요.

> [!info]- 🔬 소스 코드로 확인 1 — `shouldSkip()`의 판단 (펼치기)
> ```java
> public boolean shouldSkip(@Nullable AnnotatedTypeMetadata metadata, @Nullable ConfigurationPhase phase) {
>     if (metadata == null || !metadata.isAnnotated(Conditional.class.getName())) {
>         return false;                                       // 조건 없음 → 등록
>     }
>     if (phase == null) {                                    // 단계가 안 정해졌으면 스스로 결정
>         if (metadata instanceof AnnotationMetadata annotationMetadata &&
>                 ConfigurationClassUtils.isConfigurationCandidate(annotationMetadata)) {
>             return shouldSkip(metadata, ConfigurationPhase.PARSE_CONFIGURATION);
>         }
>         return shouldSkip(metadata, ConfigurationPhase.REGISTER_BEAN);
>     }
>     List<Condition> conditions = collectConditions(metadata);   // 인스턴스화 + AnnotationAwareOrderComparator 정렬
>     for (Condition condition : conditions) {
>         ConfigurationPhase requiredPhase = null;
>         if (condition instanceof ConfigurationCondition configurationCondition) {
>             requiredPhase = configurationCondition.getConfigurationPhase();
>         }
>         if ((requiredPhase == null || requiredPhase == phase) && !condition.matches(this.context, metadata)) {
>             return true;                                    // 하나라도 거부 → 건너뜀
>         }
>     }
>     return false;
> }
> ```
> - `isAnnotated(Conditional…)`은 **메타 애노테이션까지** 찾아서 `@Profile`·`@ConditionalOn*`도 걸려요.
> - 일반 `Condition`은 `requiredPhase == null`이라 **어느 단계에서든** 평가돼요. 그래서 설정 클래스의 일반 조건은 PARSE와 REGISTER에서 **두 번** 불릴 수 있어요. 조건은 부작용 없이 같은 답을 내야 하는 이유예요.
> - 조건 객체는 `getCondition()` → `BeanUtils.instantiateClass(conditionClass)`로 매번 만들어요. 빈이 아니라 주입을 받을 수 없어요.
>
> 📁 `spring-context/.../annotation/ConditionEvaluator.java`

> [!info]- 🔬 소스 코드로 확인 2 — 어디서 `shouldSkip()`을 부르나 (펼치기)
> | 호출 위치 | 단계 | 대상 |
> |---|---|---|
> | `ConfigurationClassParser#processConfigurationClass` | PARSE_CONFIGURATION | 설정 클래스 (import·스캔된 것 포함) |
> | `ClassPathScanningCandidateComponentProvider#isConditionMatch` | 자동 결정 | 스캔 후보 |
> | `AnnotatedBeanDefinitionReader#doRegisterBean` | 자동 결정 | `register(…)`로 넣은 클래스 |
> | `ConfigurationClassBeanDefinitionReader` (`TrackedConditionEvaluator`) | REGISTER_BEAN | 설정 클래스 자체 |
> | `ConfigurationClassBeanDefinitionReader#loadBeanDefinitionsForBeanMethod` | REGISTER_BEAN | `@Bean` 메서드 |
>
> `TrackedConditionEvaluator`는 import된 설정 클래스라면 **자기를 import한 클래스가 모두 건너뛰어졌는지**부터 봐요. 그렇다면 자신도 건너뛰고, 이미 등록된 자기 설계도를 `removeBeanDefinition()`으로 지워요. 스캔된 `@Component`도 설정 클래스 후보(`isConfigurationCandidate`가 `@Component`를 포함)라서, REGISTER_BEAN 조건(`@ConditionalOnBean` 등)은 이 경로에서 늦게 평가돼 **이미 올라간 설계도를 지우는** 방식으로 적용돼요.
>
> 6.2부터 생긴 함정 2의 검사도 `ConfigurationClassParser#doProcessConfigurationClass()`의 `collectRegisterBeanConditions()`에 있어요.
>
> 📁 `spring-context/.../annotation/ConfigurationClassParser.java`, `.../ConfigurationClassBeanDefinitionReader.java`, `.../ClassPathScanningCandidateComponentProvider.java`, `.../AnnotatedBeanDefinitionReader.java`, `.../ConfigurationClassUtils.java`

> [!info]- 🔬 소스 코드로 확인 3 — Boot 조건이 보고서를 남기는 법 (펼치기)
> `SpringBootCondition#matches()`는 `final`이에요. 하위 클래스는 `getMatchOutcome()`만 구현하고, 부모가 결과를 기록해요.
> ```java
> public final boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
>     String classOrMethodName = getClassOrMethodName(metadata);   // "클래스" 또는 "클래스#메서드"
>     ConditionOutcome outcome = getMatchOutcome(context, metadata);
>     logOutcome(classOrMethodName, outcome);
>     recordEvaluation(context, classOrMethodName, outcome);       // ConditionEvaluationReport에 기록
>     return outcome.isMatch();
> }
> ```
> 보고서의 `CafePaymentAutoConfiguration#paymentClient` 같은 이름이 `getClassOrMethodName()`에서 나와요. 출력은 `ConditionEvaluationReportLoggingListener` → `ConditionEvaluationReportLogger`가 담당하고, 기본 레벨이 DEBUG라서 `--debug`가 필요해요. Boot의 `LoggingApplicationListener`는 `debug` 프로퍼티가 있으면 `org.springframework.boot` 로거를 DEBUG로 올려요.
>
> 📁 `spring-boot-autoconfigure/.../condition/SpringBootCondition.java`, `.../condition/OnBeanCondition.java`, `.../logging/ConditionEvaluationReportLogger.java`, `.../logging/ConditionEvaluationReportMessage.java`, `spring-boot/.../context/logging/LoggingApplicationListener.java`

> [!info]- 🔬 설계 의도 — 왜 '등록 전 거부권'일까 (펼치기)
> - **없는 것은 만들지도 않는다**: 조건을 객체 생성 시점이 아니라 **설계도 등록 시점**에 두어, 거부된 빈은 클래스 로딩·생성·후처리 비용이 0이에요. 설정 클래스 단위 거부는 그 안의 `@Bean` 해석까지 건너뛰어요.
> - **선언적 + 조합 가능**: 조건을 애노테이션으로 만들어 메타 애노테이션으로 조합하니, Boot는 수백 개 자동 구성을 `@ConditionalOn*` 몇 종으로 표현해요.
> - **AOT 친화**: 조건은 5단계에만 평가되므로 AOT 빌드에서 **빌드 시점에 한 번** 평가해 결과를 코드로 굳힐 수 있어요. 대신 실행 시점에 프로파일·조건 결과를 바꿀 수 없다는 제약이 생겨요([[16-07_AOT와_네이티브_이미지|16-07]]).

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 버전 | 변화 | 의미 |
> |---|---|---|
> | Spring 3.1 | `@Profile`, XML `<beans profile="…">` | 환경별 빈 정의의 시작 |
> | Spring 4.0 | `@Conditional`, `Condition`, `ConditionContext`, `ConfigurationCondition`, `ProfileCondition` | `@Profile`을 조건 위에 다시 구현. **Boot 1.0(2014)의 토대** |
> | Boot 1.x | `@ConditionalOnClass` · `@ConditionalOnMissingBean`(1.0) · `@ConditionalOnProperty`(1.1) | 자동 구성의 언어 |
> | Spring 5.1 | `Profiles.of()` 표현식(`!`, `&`, `\|`) | `"prod & !maintenance"` 같은 조합 |
> | Spring 5.3.28 | `Environment#matchesProfiles(String...)` | `ProfileCondition`이 이 메서드로 판단 |
> | Boot 2.7 | `@AutoConfiguration` | 자동 구성 클래스 전용 표식 |
> | Boot 3.2 / 3.5 | `@ConditionalOnThreading` / `@ConditionalOnBooleanProperty`·`@ConditionalOnProperties` | 가상 스레드 조건, 불리언 프로퍼티 전용 조건 |
> | Spring 6.2 | `@ComponentScan` + REGISTER_BEAN 조건 → 오류 | 부정확한 평가를 조용히 하던 것을 금지 (6.1.0과 6.2.0 소스 대조) |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - `@Conditional` = 설계도 등록 **직전의 거부권**. 조건이 여럿이면 **AND**, 하나라도 `false`면 등록 안 함.
> - 조건은 빈 인스턴스를 보지 않고 **설정값 · 명부 · 클래스패스 · 애노테이션 속성**만 봐요.
> - 설정 클래스에 붙으면 PARSE 단계에서 **통째로** 거부. `ConfigurationCondition`으로 PARSE/REGISTER 중 하나를 고를 수 있고, 빈 존재 조건은 REGISTER.
> - `@Profile` = `@Conditional(ProfileCondition.class)`. Boot `@ConditionalOn*`도 같은 원리 + 보고서 기록.
> - 🔑 **한 문장 암기**: "**조건은 공고를 붙이기 직전에 본다 — 사람은 못 보고, 뒤에 올 공고도 못 본다.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[02-04_빈_등록_방법_총정리|02-04 빈 등록]], [[02-13_Import와_Enable_원리|02-13 @Import·DeferredImportSelector]]
- 이 장을 기반으로 하는 개념: [[03-01_Environment와_프로파일|03-01 프로파일과 Environment]] → [[05-05_자동_구성의_원리|05-05 자동 구성]] → [[05-11_커스텀_자동_구성과_스타터|05-11 커스텀 스타터]] → [[16-07_AOT와_네이티브_이미지|16-07 AOT와 조건]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 5.1의 `PaymentConfig` 클래스에 `@Profile("prod")`를 추가했어요. 프로파일은 아무것도 활성화하지 않고 `cafe.payment.provider=kakao`로 실행하면 `context.getBean(PaymentClient.class)`는 어떻게 될까요?

> [!success]- 정답과 해설
> **`NoSuchBeanDefinitionException`**(No qualifying bean of type '…PaymentClient' available)이 나요. `@Profile("prod")`는 설정 클래스의 조건이라 PARSE 단계에서 `PaymentConfig` **전체**가 거부돼, 안의 `@Bean` 메서드는 자기 조건을 평가받을 기회조차 없어요. 프로파일을 지정하지 않으면 기본 프로파일 `default`만 활성이라 `prod`와 맞지 않아요.

**문제 2. (버그 찾기)** 아래 조건은 운영에서 간헐적으로 다른 결과를 내고, 시작 로그에 BPP 관련 경고가 보여요. 문제점 두 가지는?

```java
public class OnPaymentHealthyCondition implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        PaymentClient client = context.getBeanFactory().getBean(PaymentClient.class);  // (가)
        return httpPing(client.provider());                                            // (나)
    }
}
```

> [!success]- 정답과 해설
> (가) 조건 안에서 **빈 인스턴스를 만들었어요.** 5단계에 `PaymentClient`가 일찍 생성돼 BPP 처리를 놓치고(경고의 원인), `Condition` 자바독의 "never interact with bean instances"를 어겼어요.
> (나) **외부 네트워크 호출**이에요. 조건은 PARSE·REGISTER에서 여러 번 불릴 수 있고, 네트워크 상태에 따라 답이 달라져 시작 결과가 비결정적이 돼요. AOT에서는 빌드 때 한 번 평가된 결과가 굳어 버려요.
> 고치기: 등록 여부는 **설정값**(`@ConditionalOnProperty`)으로 정하고, 연결 확인은 빈이 만들어진 뒤 헬스 체크([[16-02_Health와_프로브|16-02]])로 해요.

**문제 3. (설계 선택)** 다음을 어떤 조건으로 구현할까요? (가) 로컬에서만 쓰는 데이터 초기화 빈 (나) 사내 라이브러리가 기본 `Clock` 빈을 주되, 앱이 `Clock`을 직접 만들면 물러나기 (다) Redis 클라이언트 라이브러리가 클래스패스에 있을 때만 캐시 설정 활성화

> [!success]- 정답과 해설
> - (가) **`@Profile("local")`** — 환경 이름표로 충분해요.
> - (나) **자동 구성 + `@ConditionalOnMissingBean`** — 일반 `@Configuration`이 아니라 imports 파일에 등록한 `@AutoConfiguration`에 붙여야 순서가 보장돼요(함정 1).
> - (다) **`@ConditionalOnClass(name = "…")`** — 문자열로 적어 클래스가 없어도 안전하게 판단해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. `@Conditional`은 어떻게 동작하나요?
> `@Conditional`에 지정한 `Condition` 구현체들이 빈 설계도를 등록하기 직전에 평가되고, 하나라도 `matches()`가 `false`를 반환하면 등록하지 않습니다. 평가는 `refresh()`의 BeanFactoryPostProcessor 단계에서 `ConditionEvaluator#shouldSkip()`이 담당하며, 설정 클래스는 해석 전(PARSE_CONFIGURATION)과 등록 시(REGISTER_BEAN)에, `@Bean` 메서드는 등록 시에 평가됩니다. 조건은 `ConditionContext`로 `Environment`, 레지스트리, 클래스로더를 보고, `AnnotatedTypeMetadata`로 애노테이션 속성을 읽습니다.
>
> ↳ **꼬리 질문**: `@Profile`과의 관계는? → `@Profile`은 `@Conditional(ProfileCondition.class)`로 구현되어 있고, `ProfileCondition`이 `Environment#matchesProfiles()`로 활성 프로파일과 비교합니다.

> [!question]- Q. `ConfigurationCondition`의 PARSE_CONFIGURATION과 REGISTER_BEAN은 왜 나뉘어 있나요?
> 설정 클래스를 해석하기 전에 거부하면 그 안의 `@Bean`·`@Import` 해석과 클래스 로딩을 아낄 수 있지만, 그 시점에는 명부가 불완전해 "다른 빈이 있나"를 정확히 볼 수 없습니다. 그래서 빈 존재처럼 명부를 보는 조건은 REGISTER_BEAN 단계를 지정해, 앞선 설정들의 설계도가 등록된 뒤 평가되게 합니다. Boot의 `OnBeanCondition`이 REGISTER_BEAN을 사용합니다.
>
> ↳ **꼬리 질문**: 그래도 `@ConditionalOnMissingBean`을 일반 설정 클래스에 쓰면 안 되는 이유는? → REGISTER_BEAN도 '지금까지 처리된 것'만 보므로 사용자 설정끼리의 처리 순서에 결과가 좌우됩니다. 자동 구성은 `DeferredImportSelector`로 사용자 설정 이후에 처리되어 이 문제가 없습니다.

> [!question]- Q. 자동 구성 빈이 왜 등록되지 않았는지 어떻게 확인하나요?
> `--debug`(또는 `debug=true`)로 실행해 `CONDITIONS EVALUATION REPORT`의 `Negative matches`에서 해당 자동 구성이나 `클래스#메서드`를 찾고, `Did not match:` 아래의 이유와 조건 클래스를 확인합니다. Actuator가 있으면 `/actuator/conditions`로도 같은 정보를 볼 수 있습니다. 이 기록은 `SpringBootCondition`이 평가할 때마다 `ConditionEvaluationReport`에 남긴 것입니다.

---

## ✅ 셀프 체크

- [ ] `Condition` · `ConditionContext` · `AnnotatedTypeMetadata`로 이름 있는 조건 애노테이션을 만들 수 있다
- [ ] `@Profile`이 `ProfileCondition`으로 구현된 것을 소스로 설명할 수 있다
- [ ] PARSE_CONFIGURATION과 REGISTER_BEAN의 차이를 말하고, 빈 존재 조건에 REGISTER_BEAN이 필요한 이유를 설명할 수 있다
- [ ] Boot `@ConditionalOn*`의 분류와 `@ConditionalOnMissingBean`을 자동 구성에만 써야 하는 이유를 말할 수 있다
- [ ] `--debug` 보고서의 `Negative matches`에서 빈이 빠진 이유를 읽을 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Composing Java-based Configurations (Conditionally Include @Configuration Classes or @Bean Methods)](https://docs.spring.io/spring-framework/reference/core/beans/java/composing-configuration-classes.html) — `@Profile`이 `@Conditional`로 구현됨, 확인 2026-10-22
- [Spring Boot Reference — Creating Your Own Auto-configuration (Condition Annotations)](https://docs.spring.io/spring-boot/reference/features/developing-auto-configuration.html) — 빈 조건의 순서 주의, 확인 2026-10-22
- 소스 대조: `spring-framework` v7.0.9 — `Condition`·`Conditional`·`ConfigurationCondition`·`ConditionContext`·`Profile` 자바독, `ConditionEvaluator`, `ProfileCondition`, `ConfigurationClassParser`(`collectRegisterBeanConditions`), `ConfigurationClassBeanDefinitionReader`, `ClassPathScanningCandidateComponentProvider`, `AnnotatedBeanDefinitionReader`, `ConfigurationClassUtils`, `Environment#matchesProfiles`, `Profiles` / v6.1.0·v6.2.0 `ConfigurationClassParser`(GitHub) / `spring-boot` v4.1.1 — `SpringBootCondition`, `OnBeanCondition`, `ConditionalOnProperty`, `ConditionalOnBooleanProperty`, `AutoConfiguration`, `ConditionEvaluationReportLogger`, `ConditionEvaluationReportMessage`, `LoggingApplicationListener`, `ConditionsReportEndpoint`

---

⬅️ 이전: [[02-13_Import와_Enable_원리|02-13 @Import · ImportSelector · ImportBeanDefinitionRegistrar]] · 🗺 [[02-00_IoC_컨테이너_개요|파트 지도]] · ➡️ 다음: [[02-15_BeanDefinition과_컨텍스트_계층|02-15 BeanDefinition과 컨텍스트 계층]]
