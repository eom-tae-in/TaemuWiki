---
id: "03-12"
title: "Null Safety와 JSpecify"
part: "03 코어 핵심 기능 — 컨테이너가 주는 서비스"
track: "코어"
type: chapter
level: 심화
status: 완료
animation: 없음
star: false
verified: 2026-10-22
versions: "Spring Framework 7.0 · Spring Boot 4.1 · JSpecify 1.0"
tags: [spring, spring/core]
---

# 03-12. Null Safety와 JSpecify

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 스프링 7은 NullPointerException을 어떻게 컴파일 타임에 줄일까?
>
> 이 장을 마치면,
> - JSR-305 기반 스프링 애노테이션이 JSpecify로 바뀐 이유를 **설명할 수 있어요**
> - `@NullMarked`·`@Nullable`로 패키지의 널 계약을 **선언할 수 있어요**
> - 배열·가변 인자·제네릭·중첩 타입에서 `@Nullable`을 **정확한 위치에 쓸 수 있어요**
> - NullAway를 빌드에 붙여 널 계약 위반을 **컴파일 오류로 만들 수 있어요**
> - 스프링이 실행 중에 널 정보를 읽는 곳과 Kotlin에서 보이는 모습을 **설명할 수 있어요**
>
> ⏱ 35분 · 난이도 🔴 심화 · 선수 지식: [[01-03_애노테이션과_리플렉션|01-03 애노테이션과 리플렉션]], [[01-06_제네릭_람다_모던_자바|01-06 제네릭]] · 📌 기준 Spring Framework 7.0 · Boot 4.1 · JSpecify 1.0 (확인 2026-10-22)

> **한 줄 요약**: 자바 타입에는 "null일 수 있음"이 없으니, **JSpecify 애노테이션으로 타입에 적고**(`@NullMarked`로 기본 non-null, 예외만 `@Nullable`) **NullAway 같은 빌드 도구가 그 약속을 검사**해 NPE를 실행 전에 잡아요. 스프링 7과 Boot 4의 API가 전부 이렇게 표시돼 있어요.

🗺 **지금 어디쯤?** `스프링 코어` › `03 코어 핵심 기능` › **Null Safety** — 앞 장에서 캐시를 봤어요. 이 장은 03 파트의 마지막으로, 지금까지 본 모든 API 시그니처에 붙어 있던 `@Nullable`의 정체를 밝혀요. 다음 파트에서는 프록시로 부가 기능을 끼워 넣는 **AOP**로 넘어가요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **NPE(NullPointerException)** | `null`인 참조로 메서드를 부르거나 필드를 읽을 때 나는 실행 중 예외 |
| **널 계약(nullness contract)** | "이 값은 null일 수 있다/없다"는 API의 약속 |
| **정적 분석** | 프로그램을 **실행하지 않고** 코드만 보고 버그를 찾는 검사 |
| **타입 사용 애노테이션(type-use)** | 선언이 아니라 **타입 자리**에 붙는 애노테이션. `List<@Nullable String>`처럼 타입 안쪽에도 붙어요 (Java 8+) |
| **JSR-305** | "Annotations for Software Defect Detection"이라는 자바 표준 제안. 2012년부터 **휴면(Dormant)** 상태 |
| **JSpecify** | Google·JetBrains·Oracle·Uber·Broadcom 등이 함께 만든 널 애노테이션 표준(`org.jspecify.annotations`) |
| **`@NullMarked`** | "이 범위의 **표시 없는 타입은 null 불가**"라는 선언. 보통 패키지에 붙여요 |
| **unspecified nullness** | `@NullMarked` 밖의 표시 없는 타입. null 가능 여부를 **모른다**는 뜻 |
| **NullAway** | Uber가 만든 Error Prone 플러그인. 컴파일할 때 널 계약 위반을 오류로 만들어요 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**의 쿠폰 할인 코드예요.

```java
public int discountedPrice(String couponCode, int price) {
    Coupon coupon = couponRepository.findByCode(couponCode);   // ① 없는 코드면 null 반환
    return price - coupon.amount();                              // ② 점심시간에 NPE
}
```

① `findByCode`의 자바독에는 "없으면 null"이라고 적혀 있었지만, 반환 **타입** `Coupon`만 봐서는 알 수 없어요. 컴파일러도 IDE도 아무 말을 안 해요.
② 오타 쿠폰을 입력한 손님 한 명 때문에 주문 API가 500을 내요.

그동안의 해결책은 저마다 한계가 있었어요.

1. **`Optional`** — 자바독 스스로 "주로 **반환 타입**용"이라고 해요. 필드·파라미터·컬렉션 원소에는 맞지 않아요.
2. **`Objects.requireNonNull`** — 실행 중에야 터져요. 더 빨리, 더 명확하게 터질 뿐이에요.
3. **여러 `@Nullable`** — JSR-305(`javax.annotation`), JetBrains, Android, 그리고 스프링 5의 `org.springframework.lang.Nullable`까지 제각각이었어요. 표준이 될 JSR-305는 휴면 상태로 멈췄고, **선언 애노테이션**이라 "리스트 원소가 null일 수 있다" 같은 말을 정확히 할 수 없었어요.

**해결 아이디어**: 도구 회사들이 합의한 **하나의 표준**으로 **타입 자리에** null 가능 여부를 적고, 빌드가 그 약속을 검사하게 하자. 스프링 7은 프레임워크 전체를 그렇게 바꿨어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 이 매장의 규칙은 "**모든 재료 칸은 항상 채워져 있다**"예요(`@NullMarked`). 품절될 수 있는 칸에만 **"품절 가능" 스티커**(`@Nullable`)를 붙여요. 레시피를 쓰는 사람은 스티커 붙은 칸을 쓸 때만 "있나?"를 확인하면 돼요.
>
> 영업 전에는 **레시피 검수 담당**(NullAway)이 모든 레시피를 읽고, "품절 가능 칸을 확인 없이 쓰는 레시피"를 반려해요. 그래서 손님 앞에서(실행 중) 재료가 없어 멈추는 일이 줄어요.
>
> **비유와 실제가 다른 점**: 스티커는 영업 중엔 **아무것도 막지 않아요**. 검사는 빌드 때 도구가 하고, 실행 중엔 그냥 정보로 남아요(스프링은 그 정보를 읽어 "없어도 되는 의존성"을 판단하긴 해요, 4.4). 그리고 스티커는 '칸'(타입 자리)에 붙어서, "쟁반 위 컵이 비어 있을 수 있음"과 "쟁반 자체가 없을 수 있음"을 **다른 위치**로 구분해요(4.2).

---

## 4. 🟢 핵심 개념과 동작 원리

```mermaid
flowchart LR
    A["① package-info.java<br>@NullMarked"] --> B["② 예외만<br>@Nullable"]
    B --> C["③ 빌드: NullAway<br>위반 = 컴파일 오류"]
    C --> D["④ 실행: 애노테이션은 정보로 남음<br>스프링이 리플렉션으로 읽음"]
    B --> E["⑤ Kotlin: String? 로 번역"]
```

1. **기본값 뒤집기** — 패키지에 `@NullMarked`를 붙이면 표시 없는 타입은 전부 **null 불가**예요. 대부분의 값은 null이 아니니 표시가 훨씬 줄어요.
2. **예외만 표시** — null일 수 있는 자리에만 `@Nullable`을 붙여요.
3. **빌드가 검사** — NullAway가 "`@Nullable` 값을 확인 없이 쓰기", "null 불가 자리에 null 넣기"를 컴파일 오류로 만들어요. IDE도 같은 표시를 보고 경고해요.
4. **실행 중엔 정보** — 애노테이션은 바이트코드에 남지만 JVM이 검사하지는 않아요. 스프링은 이를 리플렉션으로 읽어 선택 의존성·선택 파라미터를 판단해요.
5. **Kotlin 번역** — Kotlin은 JSpecify 애노테이션을 자기 타입 시스템(`String` / `String?`)으로 그대로 옮겨요.

### 4.1 애노테이션 네 개

| 애노테이션 | 붙는 곳 | 뜻 |
|---|---|---|
| `@NullMarked` | 모듈·패키지·클래스·메서드 | 범위 안의 표시 없는 타입 = null 불가 |
| `@Nullable` | 타입 사용 자리 | 이 타입의 값은 null일 수 있음 |
| `@NonNull` | 타입 사용 자리 | null 불가 (`@NullMarked` 안에선 거의 안 씀) |
| `@NullUnmarked` | 모듈·패키지·클래스·메서드 | 바깥 `@NullMarked`를 되돌림 (점진 적용 중인 코드) |

스프링 레퍼런스는 `@NonNull`·`@NullUnmarked`가 "should rarely be needed"라고 해요. 실무에서는 **`@NullMarked` + `@Nullable` 두 개**면 돼요.

### 4.2 위치가 곧 의미 — 타입 사용 애노테이션

JSpecify의 `@Nullable`은 **타입 자리**에 붙어요. 그래서 자리를 바꾸면 뜻이 바뀌어요.

| 쓴 모양 | null일 수 있는 것 |
|---|---|
| `private @Nullable String memo` | 필드 값 |
| `public @Nullable Order find(…)` | 반환값 |
| `@Nullable String[] names` | 배열의 **원소** |
| `String @Nullable [] names` | **배열 자체** |
| `@Nullable String @Nullable [] names` | 둘 다 |
| `String @Nullable ... codes` | 가변 인자 배열 자체 (스프링 예: `setHttpMethods(String @Nullable ... httpMethods)`) |
| `List<@Nullable String>` | 리스트 **원소** |
| `<T extends @Nullable Object>` | 타입 변수에 nullable 타입을 넣는 것을 허용 |
| `Cache.@Nullable ValueWrapper` | 중첩 타입은 **마지막 점 뒤**에 |

실제로 JDK 리플렉션이 이 자리를 구분하는지 JSpecify 1.0.0 jar로 확인해 볼게요.

```java
import java.lang.annotation.Annotation;
import java.lang.reflect.*;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked                                                        // ① 이 클래스 안의 '표시 없는 타입'은 null 불가
public class NullnessDemo {

    static @Nullable Integer findPrice(String name) {             // ② 없을 수 있음을 반환 타입에 표시
        return Map.of("아메리카노", 4_500, "라떼", 5_000).get(name);
    }

    static void positions(@Nullable String[] a, String @Nullable [] b, List<@Nullable String> c) { }  // ③

    public static void main(String[] args) throws Exception {
        Integer price = findPrice("콜드브루");
        try {
            int total = price + 500;                               // ④ 애노테이션은 실행을 막지 않음
            System.out.println(total);
        } catch (NullPointerException e) {
            System.out.println("NPE: " + e.getMessage());
        }

        Method find = NullnessDemo.class.getDeclaredMethod("findPrice", String.class);
        System.out.println("findPrice 반환 " + names(find.getAnnotatedReturnType().getAnnotations())   // ⑤
                + " / 파라미터 " + names(find.getAnnotatedParameterTypes()[0].getAnnotations()));

        Method pos = NullnessDemo.class.getDeclaredMethod("positions", String[].class, String[].class, List.class);
        for (AnnotatedType type : pos.getAnnotatedParameterTypes()) {                                // ⑥
            AnnotatedType inner = (type instanceof AnnotatedArrayType arr)
                    ? arr.getAnnotatedGenericComponentType()
                    : ((AnnotatedParameterizedType) type).getAnnotatedActualTypeArguments()[0];
            System.out.println("겉 " + names(type.getAnnotations()) + " / 원소 " + names(inner.getAnnotations()));
        }
    }

    static String names(Annotation[] annotations) {
        return Arrays.stream(annotations).map(a -> "@" + a.annotationType().getSimpleName()).toList().toString();
    }
}
// 출력 (java -cp jspecify-1.0.0.jar NullnessDemo.java, JDK 21에서 실행):
// NPE: Cannot invoke "java.lang.Integer.intValue()" because "<local1>" is null
// findPrice 반환 [@Nullable] / 파라미터 []
// 겉 [] / 원소 [@Nullable]
// 겉 [@Nullable] / 원소 []
// 겉 [] / 원소 [@Nullable]
```

① `@NullMarked`라서 `findPrice`의 파라미터 `String`은 **표시가 없어도** null 불가예요.
② 반환값만 null일 수 있다고 적었어요. NullAway라면 ④의 `price + 500`을 컴파일 오류로 막았을 거예요.
③ 세 파라미터는 모양이 비슷하지만 뜻이 달라요.
④ 실행 중에는 아무 검사도 없어서 그대로 NPE가 나요. (소스 파일 실행 모드는 지역 변수 이름 없이 컴파일해 `<local1>`로 찍혀요.)
⑤ 리플렉션의 `AnnotatedType`으로 **타입에 붙은** 애노테이션을 읽어요. 스프링의 `Nullness`도 이 API를 써요(8장).
⑥ `@Nullable String[]`은 원소에, `String @Nullable []`은 배열 자체에, `List<@Nullable String>`은 원소에 붙었어요 — 위 표 그대로예요.

### 4.3 NullAway — 빌드가 검사하게 하기

NullAway는 Error Prone(구글의 컴파일러 플러그인 플랫폼) 위에서 돌아요. 검사하는 대표 상황은 이래요.

- `@Nullable` 값을 확인 없이 **역참조** — "dereferenced expression … is @Nullable"
- null 불가 파라미터에 **null 전달** — "passing @Nullable parameter … where @NonNull is required"
- null 불가 반환 타입인데 **null 반환**, null 불가 필드를 생성자에서 **초기화하지 않음**

자주 쓰는 설정은 세 가지예요.

| 옵션 | 뜻 |
|---|---|
| `OnlyNullMarked=true` | `@NullMarked` 범위만 검사 — **패키지 단위로 점진 적용** |
| `CustomContractAnnotations=org.springframework.lang.Contract` | 스프링 `@Contract`(예: `Assert.state()`의 `"false, _ -> fail"`)를 이해해 불필요한 경고 제거 |
| `JSpecifyMode=true` | 제네릭·배열까지 JSpecify 의미 전체로 검사. 레퍼런스는 "두 번째 단계"로 권해요 |

실행 환경도 확인하세요. Error Prone 설치 문서는 "must be run on JDK 21 or newer"라고 해요. `JSpecifyMode`는 최신 javac가 필요해서 스프링 레퍼런스는 JDK 22 이상을, 스프링 블로그는 Java 25 툴체인 + `--release 17`처럼 **컴파일러만 최신으로** 쓰는 방법을 안내해요.

### 4.4 스프링은 실행 중에 널 정보를 읽어요

애노테이션이 '정보'로만 남는다고 했지만, 스프링은 그 정보를 **동작에 반영**해요. 7.0에 새로 생긴 `Nullness`(`org.springframework.core`)가 메서드 반환·파라미터·필드의 널 여부를 `NULLABLE`·`NON_NULL`·`UNSPECIFIED`로 알려 줘요.

| 곳 | `@Nullable`이면 |
|---|---|
| 생성자·메서드 주입 (`DependencyDescriptor#isRequired`) | 필수 의존성이 아님 → 빈이 없으면 **null 주입** |
| `@RequestParam`·`@PathVariable` 등 (`MethodParameter#isOptional`) | 요청에 값이 없어도 400이 아님 → null |
| Kotlin 클래스 | `String?` 같은 Kotlin 타입으로 같은 판단 |

---

## 5. 🟡 코드로 보기

> 아래 스프링 예제는 `cafe.order` 패키지 기준이고 `import`는 생략했어요. JSpecify는 `spring-core`가 `api` 의존성으로 가져오므로 따로 추가하지 않아도 돼요(Boot 4.1이 버전 관리).

### 5.1 패키지에 계약 걸기 — Spring Café 주문 서비스

```java
// src/main/java/cafe/order/package-info.java
@NullMarked                                                          // ① 이 패키지의 기본값 = null 불가
package cafe.order;

import org.jspecify.annotations.NullMarked;
```

```java
@Service
public class OrderService {
    private final DiscountPolicy discountPolicy;
    private final @Nullable CouponIssueService couponIssueService;   // ② 쿠폰 모듈이 없는 매장도 있음

    public OrderService(DiscountPolicy discountPolicy,
                        @Nullable CouponIssueService couponIssueService) {   // ③ 빈이 없으면 null 주입
        this.discountPolicy = discountPolicy;
        this.couponIssueService = couponIssueService;
    }

    public @Nullable Order findOrder(String orderId) { /* 없으면 null */ return null; }   // ④

    public int finalPrice(String orderId) {
        Order order = findOrder(orderId);
        return order.finalPrice();                                   // ⑤ NullAway: dereferenced expression 'order' is @Nullable
    }

    public int finalPriceSafe(String orderId) {
        Order order = findOrder(orderId);
        if (order == null) {                                         // ⑥ 확인하면 통과
            throw new OrderNotFoundException(orderId);
        }
        return order.finalPrice();
    }
}
```

① 이제 `OrderService`의 표시 없는 타입(`DiscountPolicy`, `String`, `int` 반환)은 전부 null 불가로 검사돼요.
② 필드에도 붙여요. `private @Nullable …`처럼 **타입 바로 앞**이에요.
③ 스프링은 이 `@Nullable`을 읽어 이 의존성을 **선택**으로 취급해요(4.4). 같은 효과를 `ObjectProvider`로 낼 수도 있어요([[02-08_주입_대상_결정_규칙|02-08]]).
④ "없을 수 있음"이 시그니처에 드러나요. 호출하는 쪽 IDE가 바로 경고해요.
⑤ 확인 없이 역참조하면 빌드가 실패해요. 메시지 형식은 NullAway README 기준이에요.
⑥ null 검사 뒤에는 흐름 분석으로 non-null로 좁혀져 통과해요.

### 5.2 빌드에 NullAway 붙이기 (Gradle)

스프링 블로그가 안내하는 데모 저장소(`jspecify-nullaway-demo`)의 설정에 스프링 `@Contract` 옵션을 더한 모습이에요.

```groovy
plugins {
    id 'java'
    id 'net.ltgt.errorprone' version '5.1.0'
    id 'net.ltgt.nullaway' version '3.0.0'
}

java {
    toolchain { languageVersion = JavaLanguageVersion.of(25) }   // ① JSpecify 모드용 최신 javac
}

tasks.withType(JavaCompile).configureEach {
    options.errorprone {
        disableAllChecks = true                                   // ② NullAway만 쓰기
        nullaway {
            error()                                               // ③ 경고가 아니라 오류로
            customContractAnnotations.add("org.springframework.lang.Contract")
        }
    }
    options.release = 17                                          // ④ 바이트코드 기준선은 그대로
}

nullaway {
    onlyNullMarked = true                                         // ⑤ @NullMarked 패키지만
    jspecifyMode = true                                           // ⑥ 처음엔 빼고 시작해도 돼요
}

dependencies {
    errorprone 'com.google.errorprone:error_prone_core:2.42.0'
    errorprone 'com.uber.nullaway:nullaway:0.13.4'
}
```

① 데모는 Java 25 툴체인을 써요. Error Prone 자체는 JDK 21 이상에서 실행해야 해요.
② Error Prone의 다른 검사까지 켜면 처음 도입 때 경고가 쏟아져요.
③ 경고로 두면 결국 무시돼요. 위반은 빌드 실패여야 계약이 지켜져요.
④ 컴파일러는 최신, 결과물은 17 기준 — 스프링 블로그가 권하는 조합이에요.
⑤ `@NullMarked`를 붙인 패키지부터 차례로 검사 대상이 늘어나요.
⑥ 레퍼런스도 JSpecify 모드는 "두 번째 단계"로 켜라고 해요. 버전 숫자는 데모 저장소 기준(확인 2026-10-22)이니 도입 시점의 최신을 확인하세요.

### 5.3 Kotlin에서 보이는 모습

```kotlin
@Service
class MenuLabelService(private val env: Environment, private val messages: MessageSource) {

    fun cafeName(): String =
        env.getProperty("cafe.name") ?: "Spring Café"                     // ① @Nullable String → String?

    fun soldOut(locale: Locale): String =
        messages.getMessage("menu.soldout", null, "품절", locale) ?: "품절"  // ② 기본 메시지 버전도 String?
}
```

① `PropertyResolver#getProperty(String key)`는 `@Nullable String`을 돌려줘요. Kotlin은 이를 `String?`로 보고, `?:` 없이 `String`에 넣으면 **컴파일 오류**를 내요.
② [[03-08_국제화_MessageSource|03-08]]의 `getMessage(code, args, defaultMessage, locale)`도 `@Nullable String`이에요. 시그니처의 `Object @Nullable [] args` 덕분에 `null`을 넘기는 건 문제없어요.

Kotlin 공식 문서에 따르면 Kotlin 컴파일러는 JSpecify 불일치를 **기본으로 오류**(`-Xjspecify-annotations=strict`)로 보고하고, 스프링 레퍼런스는 이 엄격한 처리가 Kotlin 2.1부터라고 해요. 스프링 7은 Kotlin 2.2를 기준으로 삼아요. Kotlin 코루틴과 스프링은 [[15-15_Kotlin_코루틴과_스프링|15-15]]에서 이어서 봐요.

### 5.4 옛 스프링 애노테이션에서 옮기기

`org.springframework.lang`의 `@Nullable`·`@NonNull`·`@NonNullApi`·`@NonNullFields`는 7.0에서 `@Deprecated(since = "7.0")`이에요.

| 전 (스프링 5~6, 선언 애노테이션) | 후 (JSpecify, 타입 사용) |
|---|---|
| `package-info.java`에 `@NonNullApi` + `@NonNullFields` | `@NullMarked` |
| `@Nullable private String memo;` | `private @Nullable String memo;` |
| `@Nullable public String find()` | `public @Nullable String find()` |
| `@Nullable Object[] args` (배열이 null 가능) | `Object @Nullable [] args` ← **위치를 꼭 바꿔야** 같은 뜻 |
| 오버라이드에서 `@NonNull`로 상위의 nullable 취소 | 표시 없이 두면 `@NullMarked` 기본값 적용 |

> [!example] 🧪 직접 해보기
> 1. Maven Central에서 `org.jspecify:jspecify:1.0.0` jar를 받아 4.2의 `NullnessDemo.java`와 같은 폴더에 두고 `java -Dstdout.encoding=UTF-8 -cp jspecify-1.0.0.jar NullnessDemo.java`로 실행해 보세요.
> 2. `positions`에 `@Nullable String @Nullable [] d`를 추가하고 `String[].class`를 하나 더 넘기면? `겉 [@Nullable] / 원소 [@Nullable]`이 한 줄 더 찍혀요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`@Nullable`을 붙이면 실행 중에 null 검사를 해 준다"
> **왜 그렇게 생각하기 쉬울까?** 애노테이션이 붙으면 뭔가 '동작'이 생기는 스프링 애노테이션에 익숙해서요.
> ✅ **사실**: JVM은 널 애노테이션을 검사하지 않아요(4.2 ④에서 그대로 NPE). 검사는 **IDE·NullAway 같은 도구의 몫**이고, 스프링이 읽는 건 "선택 의존성/파라미터 판단"(4.4)뿐이에요. 그래서 빌드에 검사기를 붙이지 않으면 애노테이션은 **문서**에 그쳐요.

> [!failure] ❌ 오해 2: "`@Nullable String[]`은 배열이 null일 수 있다는 뜻이다"
> **왜 그렇게 생각하기 쉬울까?** 스프링 6까지의 `org.springframework.lang.Nullable`은 선언 애노테이션이라 정말 그런 뜻이었어요.
> ✅ **사실**: JSpecify는 타입 사용 애노테이션이라 `@Nullable`이 **바로 뒤 타입** `String`에 붙어요 — **원소**가 null일 수 있다는 뜻이에요. 배열 자체는 `String @Nullable []`이에요. 레퍼런스도 마이그레이션 때 이 자리를 바꾸라고 강조해요.

> [!failure] ❌ 오해 3: "`Optional`이 있으니 `@Nullable`은 필요 없다"
> **왜 그렇게 생각하기 쉬울까?** 둘 다 "없을 수 있음"을 표현하니까요.
> ✅ **사실**: `Optional` 자바독의 apiNote는 "primarily intended for use as a method return type"이라고 해요. 필드·파라미터·컬렉션 원소·제네릭 타입 인자에는 `@Nullable`이 맞아요. 반환값에서 둘 중 무엇을 쓸지는 팀 규칙이지만, 스프링 API는 일관되게 `@Nullable`을 써요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: 오버라이드에 `@Nullable`을 빠뜨려 NPE
> **증상**: `HandlerInterceptor#afterCompletion(…, Exception ex)`을 구현하며 `ex.getMessage()`를 로그로 남겼더니, **정상 요청마다** NPE가 나요.
> **원인**: 원래 시그니처는 `@Nullable Exception ex`예요(예외가 없으면 null). 레퍼런스 표현으로 "When overriding a method, JSpecify annotations are not inherited". `@NullMarked` 패키지에서 표시 없이 오버라이드하면 도구는 `ex`를 **null 불가**로 보고 검사를 건너뛰어요.
> **해결**: 오버라이드할 때 상위 시그니처의 `@Nullable`을 **그대로 옮겨 적으세요**. 검사기가 이런 오버라이드를 잡아 주는지는 도구·설정에 따라 다르니, 시그니처를 복사하는 습관이 가장 확실해요.

> [!warning] ⚠️ 함정 2: 찾아 바꾸기로 옛 애노테이션을 옮겼더니 배열 의미가 뒤집혔다
> **증상**: `org.springframework.lang.Nullable` import만 `org.jspecify.annotations.Nullable`로 바꿨는데, `@Nullable Object[] args`를 받는 메서드에서 `null` 전달이 오류가 돼요.
> **원인**: 옛 애노테이션은 '파라미터가 null 가능', 새 애노테이션은 '원소가 null 가능'이에요(오해 2).
> **해결**: 배열·가변 인자는 `Object @Nullable [] args`, `Object @Nullable ... args`로 **자리를 옮겨요**. 필드·반환도 `타입 앞`으로 옮겨야 IDE 표시가 정확해요.

> [!warning] ⚠️ 함정 3: "검사 통과 = 안전"이라는 착각
> **증상**: NullAway가 조용한데도 NPE가 나요.
> **원인**: `OnlyNullMarked` 설정에서는 `@NullMarked`가 **없는 패키지는 검사하지 않아요**(unspecified). 또 리플렉션·역직렬화(JSON → 객체)처럼 컴파일러가 볼 수 없는 경로로 null이 들어올 수 있어요.
> **해결**: 패키지 표시를 끝까지 넓히고(데모처럼 Error Prone의 `RequireExplicitNullMarking`으로 표시 누락을 오류로 만들 수도 있어요), 외부 입력의 경계에서는 검증([[03-06_검증_Validation|03-06]])으로 막아요.

> [!warning] ⚠️ 함정 4: 지연 초기화 필드마다 경고
> **증상**: `@PostConstruct`나 `afterPropertiesSet()`에서 채우는 필드가 "생성자에서 초기화되지 않음"으로 걸려요.
> **원인**: NullAway는 생성자 기준으로 초기화를 검사해요.
> **해결**: 가능하면 생성자 주입으로 바꾸고, 정말 지연 초기화가 필요하면 레퍼런스 예처럼 `@SuppressWarnings("NullAway.Init")`에 **이유를 주석으로** 남겨요.

**베스트 프랙티스**

- **새 패키지는 처음부터 `@NullMarked`** — 기존 코드는 의존성이 적은 도메인 패키지부터 넓혀요.
- **`@Nullable`은 '정말 null이 의미 있는 자리'에만** — 빈 컬렉션·기본값으로 대체할 수 있으면 null을 없애는 쪽이 나아요.
- **경계에서 null을 끊기** — 외부 입력(요청 DTO, 외부 API 응답)은 검증·변환 단계에서 null을 처리하고, 안쪽은 non-null 세계로 유지해요.
- **IDE + 빌드 둘 다** — IDE 경고는 빠른 피드백, 빌드 오류는 강제력이에요.

---

## 8. 🔴 깊이 파기 — 내부 구현

스프링이 자기 코드에 계약을 거는 방식과, 실행 중에 그 계약을 읽는 방식을 **Framework 7.0.9 소스**로 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — 스프링 자신의 표시와 빌드 검사 (펼치기)
> - `spring-*` 모듈의 `src/main/java`에 있는 `package-info.java` 434개 중 **415개**에 `@NullMarked`가 있어요(직접 세어 본 값). 빠진 것은 다시 패키징한 외부 코드(`org.springframework.cglib`·`asm`·`objenesis`·`javapoet`)와 일부 계측(instrument) 패키지예요. Boot 4.1.1도 `src/main` 기준 757개 중 724개예요.
>   ```java
>   @NullMarked
>   package org.springframework.core;
>
>   import org.jspecify.annotations.NullMarked;
>   ```
> - 빌드는 루트 `build.gradle`의 `id 'io.spring.nullability' version '0.0.14'` 플러그인을 모든 `spring-*` 모듈에 적용해요(`gradle/spring-module.gradle`). `spring-instrument`·`spring-context-indexer`만 `nullability { requireExplicitNullMarking = false }`로 예외를 둬요.
> - `spring-core`는 `api("org.jspecify:jspecify")`라서, 스프링을 쓰는 모든 프로젝트가 JSpecify 애노테이션을 바로 쓸 수 있어요.
> - `@Contract`(6.2+)는 NullAway에 흐름 정보를 줘요. `Assert.state(boolean, String)`은 `@Contract("false, _ -> fail")`, `StringUtils.isEmpty(@Nullable Object)`는 `@Contract("null -> true")`예요.
>
> 📁 `spring-core/.../core/package-info.java`, `build.gradle`, `gradle/spring-module.gradle`, `spring-core/spring-core.gradle`, `spring-core/.../util/Assert.java`, `.../lang/Contract.java`

> [!info]- 🔬 소스 코드로 확인 2 — `Nullness`가 널 여부를 판단하는 순서 (펼치기)
> `Nullness.forParameter(Parameter)` / `forMethodReturnType(Method)` / `forField(Field)`는 이 순서로 판단해요.
> 1. 선언한 클래스가 **Kotlin**이면 `KotlinDelegate`가 `kotlin-reflect`의 `isMarkedNullable()`로 판단해요.
> 2. 선언 애노테이션 중 **단순 이름이 `Nullable`**인 것이 있으면 `NULLABLE` — 패키지를 가리지 않아 옛 스프링·JSR-305·Jakarta의 `@Nullable`도 인정해요.
> 3. `jSpecifyNullness()` — 기본형이면 `NON_NULL`(void 제외), `AnnotatedType`에 JSpecify `@Nullable`이면 `NULLABLE`, `@NonNull`이면 `NON_NULL`. 아니면 **패키지 → 클래스 → 메서드/필드** 순으로 `@NullMarked`(→ `NON_NULL`)·`@NullUnmarked`(→ `UNSPECIFIED`)를 덮어쓰며 결정해요.
>
> 그리고 이 결과를 쓰는 곳이에요.
> ```java
> // MethodParameter#isOptional (spring-core)
> return (getParameterType() == Optional.class || Nullness.forMethodParameter(this) == Nullness.NULLABLE ||
>         (KOTLIN_REFLECT_PRESENT && KotlinDetector.isKotlinType(getContainingClass()) && KotlinDelegate.isOptional(this)));
>
> // DependencyDescriptor#isRequired (spring-beans) — 필드 주입이면
> return !(this.field.getType() == Optional.class || Nullness.forField(this.field) == Nullness.NULLABLE);
> ```
> `AbstractNamedValueMethodArgumentResolver`는 `namedValueInfo.required && !nestedParameter.isOptional()`일 때만 "값 없음" 오류를 내요. 그래서 `@RequestParam @Nullable String keyword`는 값이 없어도 통과해요.
>
> 📁 `spring-core/.../core/Nullness.java`, `.../core/MethodParameter.java`, `spring-beans/.../factory/config/DependencyDescriptor.java`, `spring-web/.../method/annotation/AbstractNamedValueMethodArgumentResolver.java`

> [!info]- 🔬 설계 의도 — 왜 JSR-305가 아니라 JSpecify일까 (펼치기)
> - **표준의 공백**: JSR-305는 2012년에 휴면 상태가 됐고, 그 사이 도구마다 다른 `@Nullable`이 생겼어요. JSpecify는 Google·JetBrains·Oracle·Uber·Meta·Microsoft·Broadcom 등 **도구를 만드는 쪽이 함께** 의미를 정한 표준이라, IDE·NullAway·Kotlin이 같은 뜻으로 읽어요.
> - **타입 자리의 정밀함**: 선언 애노테이션으로는 `List<@Nullable String>`이나 배열 원소/배열 자체를 구분할 수 없었어요. 타입 사용 애노테이션은 제네릭이 많은 스프링 API(`ObjectProvider<T>`, `Map.Entry`, 콜백 함수형 인터페이스)를 정확히 표현해요.
> - **가벼움**: `jspecify-1.0.0.jar`에는 애노테이션 4개와 모듈 정보뿐이고 런타임 의존성이 없어요. 프레임워크가 `api`로 노출해도 부담이 없어요.
> - **Kotlin**: JSR-305 기반이던 6.x까지는 Kotlin 기본 처리가 경고(`-Xjsr305` 기본값 warn)라 엄격하게 쓰려면 플래그가 필요했어요. JSpecify는 Kotlin이 기본으로 엄격하게 다루는 **유일한** 애노테이션 계열이라(Kotlin 문서), 스프링 API가 설정 없이도 Kotlin에서 정확한 `T`/`T?`로 보여요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Java 8 (2014) | 타입 사용 애노테이션(JSR 308) | `List<@Nullable String>` 같은 표기가 가능해짐 |
> | 2012.05 | JSR-305 휴면 | 널 애노테이션 표준이 멈춤 |
> | Spring 5.0 | `org.springframework.lang.@Nullable`·`@NonNull`·`@NonNullApi`·`@NonNullFields` (JSR-305 메타 애노테이션) | 프레임워크 API 널 계약 시작, Kotlin 연동 |
> | Spring 6.2 | `@Contract`, `@CheckReturnValue` | NullAway·IDE용 흐름 정보 |
> | Kotlin 2.1 | `org.jspecify.annotations` 엄격 처리 | Kotlin에서 기본 오류 |
> | **Spring 7.0** | 코드베이스 전체를 JSpecify로 전환, `org.springframework.lang` 널 애노테이션 `@Deprecated(since = "7.0")`, `Nullness` API, Kotlin 2.2 기준선 | 타입 사용 수준 널 계약 |
> | **Boot 4.0 외 포트폴리오** | Boot 4.0, Data 4.0, Security 7.0, Batch 6.0 등 JSpecify 적용 (스프링 블로그) | 애플리케이션까지 이어지는 null-safe API |
>
> 7.0 릴리스 노트는 Kotlin 프로젝트에서 스프링 API의 널 여부가 **바뀌어 코드 수정이 필요할 수 있다**고 경고해요. 업그레이드 때 `String!`(플랫폼 타입)으로 느슨하게 넘어가던 곳이 컴파일 오류로 드러날 수 있어요([[16-08_부트_3에서_4_마이그레이션|16-08]]).

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 자바 타입엔 null 가능 여부가 없어서 **애노테이션 + 빌드 검사기**로 보충해요. 표준은 **JSpecify**.
> - 패키지에 **`@NullMarked`**(기본 null 불가), 예외에만 **`@Nullable`**. 두 개면 충분해요.
> - **자리가 의미**: `@Nullable String[]` = 원소, `String @Nullable []` = 배열, `List<@Nullable String>` = 원소, `Cache.@Nullable ValueWrapper`.
> - **NullAway**(`OnlyNullMarked`, `@Contract`, 이후 `JSpecifyMode`)로 위반을 컴파일 오류로. 실행 중엔 JVM이 검사하지 않아요.
> - 스프링은 `Nullness`로 읽어 **선택 의존성·선택 파라미터**를 판단하고, Kotlin은 `T?`로 받아요.
> - 🔑 **한 문장 암기**: "**기본은 null 없음, 예외만 스티커, 검사는 빌드가.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[01-03_애노테이션과_리플렉션|01-03 애노테이션·리플렉션]], [[01-06_제네릭_람다_모던_자바|01-06 제네릭]], [[02-08_주입_대상_결정_규칙|02-08 선택 의존성]]
- 이 장을 기반으로 하는 개념: [[06-04_요청_데이터_받기|06-04 요청 파라미터 필수 여부]] → [[15-15_Kotlin_코루틴과_스프링|15-15 Kotlin과 스프링]] → [[16-08_부트_3에서_4_마이그레이션|16-08 Boot 4 마이그레이션]] → [[04-01_AOP가_필요한_이유|04 AOP 파트]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** `@NullMarked` 클래스 안에 아래 메서드가 있어요. 스프링의 `Nullness.forParameter()`는 세 파라미터를 각각 무엇으로 판단할까요?

```java
void order(String menuName, @Nullable String memo, @Nullable String[] options) { }
```

> [!success]- 정답과 해설
> `menuName`은 **`NON_NULL`**(표시 없음 + `@NullMarked`), `memo`는 **`NULLABLE`**(파라미터 타입에 `@Nullable`), `options`는 **`NON_NULL`**이에요. `@Nullable String[]`의 `@Nullable`은 원소 타입 `String`에 붙었고, 파라미터 타입(배열) 자체엔 없어요. 그래서 스프링 입장에서 `options`는 **필수**예요. 배열 자체를 선택으로 하려면 `String @Nullable [] options`로 써야 해요.

**문제 2. (버그 찾기)** NullAway를 켠 `@NullMarked` 패키지의 인터셉터예요. 빌드는 통과했는데 운영에서 NPE가 나요. 무엇이 문제일까요?

```java
public class AccessLogInterceptor implements HandlerInterceptor {
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        log.info("{} {} → {}", request.getMethod(), request.getRequestURI(), ex.getClass().getSimpleName());
    }
}
```

> [!success]- 정답과 해설
> 상위 시그니처는 `@Nullable Exception ex`인데, 오버라이드에서 `@Nullable`을 빠뜨렸어요. JSpecify 애노테이션은 **상속되지 않으므로** `@NullMarked` 안에서 `ex`는 null 불가로 취급되고, 정상 요청(예외 없음)마다 `ex.getClass()`에서 NPE가 나요. `@Nullable Exception ex`로 고치면 NullAway가 `ex.getClass()`를 오류로 잡아 주고, `ex == null ? "OK" : ex.getClass().getSimpleName()`처럼 처리하게 돼요. (NullAway 버전·설정에 따라 이런 오버라이드 자체를 오류로 알려 주기도 해요.)

**문제 3. (설계 선택)** 50만 줄짜리 Boot 3 프로젝트를 Boot 4로 올리면서 null safety를 도입하려 해요. 어떤 순서가 안전할까요?

> [!success]- 정답과 해설
> ① Boot 4로 올려 **null-safe 스프링 API를 소비**만 해요(IDE 경고 확인, Kotlin이면 컴파일 오류부터 정리). ② NullAway를 `OnlyNullMarked=true` + 오류 수준으로 붙이되, 처음엔 `@NullMarked` 패키지가 **하나도 없으니** 빌드는 그대로예요. ③ 의존성이 적은 도메인 패키지부터 `package-info.java`에 `@NullMarked`를 붙이고 위반을 고치며 넓혀요. ④ `org.springframework.lang` 애노테이션을 JSpecify로 옮기며 **배열 자리**를 고쳐요. ⑤ 전부 표시되면 `JSpecifyMode`와 표시 누락 검사(`RequireExplicitNullMarking`)를 켜요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 스프링 7의 Null Safety는 무엇이고, 어떻게 동작하나요?
> 자바 타입 시스템에 없는 null 가능 여부를 JSpecify 애노테이션으로 API에 표시하고, 빌드 도구가 검사해 NPE를 실행 전에 줄이는 방식입니다. 스프링 7은 패키지마다 `@NullMarked`로 기본을 non-null로 두고 null 가능한 자리에만 `@Nullable`을 붙였으며, 빌드에서 NullAway로 검사합니다. 애플리케이션도 같은 방식으로 `@NullMarked`·`@Nullable`과 NullAway를 쓸 수 있고, Kotlin은 이 표시를 `T`/`T?`로 번역합니다.
>
> ↳ **꼬리 질문**: 실행 중에는 효과가 없나요? → JVM은 검사하지 않습니다. 다만 스프링은 `Nullness`로 읽어 `@Nullable` 생성자 파라미터를 선택 의존성으로, `@RequestParam @Nullable`을 선택 파라미터로 처리합니다.

> [!question]- Q. 왜 JSR-305 기반 스프링 애노테이션을 버리고 JSpecify로 바꿨나요?
> JSR-305는 2012년부터 휴면 상태라 표준이 정해지지 않았고, 선언 애노테이션이라 제네릭 타입 인자나 배열 원소/배열 자체를 구분하지 못했습니다. JSpecify는 IDE·정적 분석기·Kotlin을 만드는 쪽이 함께 의미를 정한 타입 사용 애노테이션 표준이라 도구 간 해석이 같고, Kotlin이 기본으로 엄격하게 처리합니다. 그래서 7.0에서 `org.springframework.lang`의 널 애노테이션을 deprecated하고 JSpecify로 옮겼습니다.
>
> ↳ **꼬리 질문**: 옮길 때 가장 조심할 점은? → 배열·가변 인자입니다. 옛 `@Nullable Object[]`는 배열이 null 가능이었지만, JSpecify에서는 원소가 null 가능이라 `Object @Nullable []`로 자리를 바꿔야 합니다.

> [!question]- Q. `@NullMarked` 밖의 코드는 어떻게 취급되나요?
> 표시 없는 타입은 "unspecified nullness", 즉 null 가능 여부를 모르는 상태입니다. NullAway를 `OnlyNullMarked`로 쓰면 그 코드는 검사하지 않고, Kotlin에서는 플랫폼 타입처럼 느슨하게 다뤄집니다. 그래서 점진 도입이 가능하지만, 검사를 통과했다고 그 부분까지 안전한 것은 아닙니다.

---

## ✅ 셀프 체크

- [ ] JSR-305 기반 애노테이션의 한계와 JSpecify로 바뀐 이유를 설명할 수 있다
- [ ] `package-info.java`에 `@NullMarked`를 걸고 필요한 자리에만 `@Nullable`을 붙일 수 있다
- [ ] 배열·가변 인자·제네릭·중첩 타입에서 `@Nullable`의 위치와 의미를 정확히 말할 수 있다
- [ ] Gradle에 NullAway를 붙이고 `OnlyNullMarked`·`@Contract`·`JSpecifyMode`의 역할을 설명할 수 있다
- [ ] 스프링이 `Nullness`로 선택 의존성·선택 파라미터를 판단하는 원리와 Kotlin의 `T?` 번역을 설명할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Null-safety](https://docs.spring.io/spring-framework/reference/core/null-safety.html) — 확인 2026-10-22
- [Spring Framework Reference — Kotlin Null-safety](https://docs.spring.io/spring-framework/reference/languages/kotlin/null-safety.html) — 확인 2026-10-22
- [Spring Blog — Null-safe applications with Spring Boot 4 (2025-11-12)](https://spring.io/blog/2025/11/12/null-safe-applications-with-spring-boot-4) — 확인 2026-10-22
- [Spring Framework 7.0 Release Notes (GitHub Wiki)](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Release-Notes) — Null Safety 절 — 확인 2026-10-22
- [JSpecify User Guide](https://jspecify.dev/docs/user-guide/) · [About JSpecify](https://jspecify.dev/about) — 확인 2026-10-22
- [NullAway (GitHub)](https://github.com/uber/NullAway) · [jspecify-nullaway-demo](https://github.com/sdeleuze/jspecify-nullaway-demo) · [Error Prone — Installation](https://errorprone.info/docs/installation) — 확인 2026-10-22
- [Kotlin — Calling Java from Kotlin (JSpecify support)](https://kotlinlang.org/docs/java-interop.html) · [JSR 305 (JCP)](https://jcp.org/en/jsr/detail?id=305) — 확인 2026-10-22
- 소스 대조: `spring-framework` v7.0.9 — `package-info.java`(415/434 `@NullMarked`), `Nullness`, `MethodParameter#isOptional`, `DependencyDescriptor#isRequired`, `AbstractNamedValueMethodArgumentResolver`, `org.springframework.lang.*`, `Assert`, `StringUtils`, `HandlerInterceptor`, `PropertyResolver`, `build.gradle`, `spring-core.gradle` / `spring-boot` v4.1.1 — `spring-boot-dependencies`(JSpecify 버전 관리), `package-info.java` / JDK 21 `Optional` 자바독
- 실행 확인: `NullnessDemo.java` (JDK 21 + `jspecify-1.0.0.jar`)

---

⬅️ 이전: [[03-11_캐시_추상화|03-11 캐시 추상화]] · 🗺 [[03-00_코어_핵심_기능_개요|파트 지도]] · ➡️ 다음: [[04-01_AOP가_필요한_이유|04-01 AOP가 필요한 이유]]
