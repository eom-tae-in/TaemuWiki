---
id: "03-08"
title: "국제화: MessageSource · LocaleResolver"
part: "03 코어 핵심 기능 — 컨테이너가 주는 서비스"
track: "코어"
type: chapter
level: 입문
status: 완료
animation: 없음
star: false
verified: 2026-10-22
versions: "Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/core]
---

# 03-08. 국제화: MessageSource · LocaleResolver

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: 한 코드로 여러 언어의 메시지를 어떻게 제공할까?
>
> 이 장을 마치면,
> - 문장을 `messages_언어.properties`로 빼고, 로케일별 파일을 **찾는 순서를 설명할 수 있어요**
> - `{0}` 인수·기본 메시지·작은따옴표 규칙을 지켜 **메시지를 쓸 수 있어요**
> - 헤더·쿠키·세션 `LocaleResolver` 중 서비스에 맞는 전략을 **고를 수 있어요**
> - 검증 오류 메시지를 `messages.properties`에서 **관리할 수 있어요**
> - Boot의 `spring.messages.*`와 자동 구성 조건을 보고 "메시지를 못 찾는" 문제를 **진단할 수 있어요**
>
> ⏱ 30분 · 난이도 🟢 입문 · 선수 지식: [[03-02_Resource_추상화|03-02 Resource 추상화]] (몰라도 읽을 수 있어요) · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-10-22)

> **한 줄 요약**: 문장은 코드 밖 `messages_언어.properties`에 두고, 코드는 **메시지 코드와 인수**만 넘겨요. `LocaleResolver`가 요청의 로케일을 정하면, `MessageSource`가 그 로케일의 문장을 골라 빈칸을 채워 줘요.

🗺 **지금 어디쯤?** `스프링 코어` › `03 코어 핵심 기능` › **국제화** — 앞 장에서 애노테이션 속 표현 언어(SpEL)를 봤어요. 이 장에서는 컨테이너가 주는 **메시지 서비스**를 보고, 다음 장에서는 일을 다른 스레드와 정해진 시간에 돌리는 **실행 서비스**로 넘어가요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **국제화(i18n) / 지역화(l10n)** | 코드를 안 고치고 여러 언어를 지원하게 **구조를 만드는 것** / 실제 문장을 **번역해 채우는 것**. i와 n 사이 글자 수가 18개라 i18n |
| **로케일(Locale)** | "어느 언어·지역 사람인가"를 나타내는 값. `ko`, `en_US`. 자바 `java.util.Locale` |
| **메시지 코드** | 문장 대신 코드에 적는 **이름표**. `order.complete`, `menu.soldout` |
| **리소스 번들(resource bundle)** | 같은 이름표를 언어별로 담은 파일 묶음. `messages.properties`, `messages_en.properties` … |
| **MessageSource** | "이 코드를 이 로케일 문장으로 바꿔 줘"를 맡는 스프링 인터페이스 |
| **MessageFormat** | `{0}`, `{1}` **빈칸에 값을 채우는** 자바 표준 클래스 |
| **LocaleResolver** | HTTP 요청을 보고 "이 손님의 로케일"을 정하는 스프링 MVC 전략 |
| **Accept-Language** | 브라우저가 원하는 언어를 알리는 요청 헤더. 예: `ko-KR,ko;q=0.9,en;q=0.8` |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**에 외국인 관광객이 늘어서, 주문 앱을 영어로도 내기로 했어요. 처음 코드는 이랬어요.

```java
public String completeMessage(Order order, String lang) {
    if ("en".equals(lang)) {                                                       // ① 언어마다 if
        return order.memberName() + ", your " + order.menuName() + " order is complete.";
    }
    return order.memberName() + "님, " + order.menuName() + " 주문이 완료됐어요.";  // ② 문장이 코드에 박혀 있음
}
```

① 일본어를 추가하려면 이런 `if`가 있는 **모든 메서드**를 고쳐야 해요.
② 번역가가 문장 하나를 다듬어도 **자바 코드를 고치고 다시 배포**해야 해요.

게다가 3500원은 한국에서 `3,500`, 독일에서 `3.500`이에요. 손님 언어(`lang`)도 서비스 → 예외 처리까지 줄줄이 넘겨야 하고, 검증 오류 메시지도 같은 문제를 겪어요.

**해결 아이디어**: 문장은 언어별 파일에 **이름표**로 모아 두고, 코드는 이름표와 빈칸 값만 넘기자. 손님의 언어는 요청이 들어올 때 **한 곳에서 한 번만** 정하자.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 카운터 직원(내 코드)은 "**주문 완료 안내 3번 문구**, 빈칸은 태인 · 아메리카노"라고 **문구 번호**만 말해요. 안내 데스크(`MessageSource`)는 언어별 **안내문 바인더**(리소스 번들)에서 그 손님 언어의 3번 페이지를 펼쳐 빈칸을 채워 읽어 줘요.
>
> 손님의 언어는 **매장 입구 문지기**(`LocaleResolver`)가 정해요. 손님이 말하는 언어를 듣거나(헤더), 손목에 채워 준 **언어 팔찌**를 보거나(쿠키), 매장 안에서만 기억해요(세션).
>
> **비유와 실제가 다른 점**: `MessageSource`는 손님을 직접 보지 않고, 넘겨받은 `Locale` 값만 봐요. 그리고 맞는 페이지가 없으면 기본 바인더보다 **서버(JVM)의 기본 언어 페이지**를 먼저 펼치는 규칙이 있어요(4.2). 이 규칙 때문에 한국 손님에게 영어가 나가는 사고가 실제로 생겨요.

---

## 4. 🟢 핵심 개념과 동작 원리

```mermaid
flowchart LR
    R["요청<br>Accept-Language: ko"] --> L["① LocaleResolver<br>로케일 결정"]
    L --> H["② LocaleContextHolder<br>요청 스레드에 보관"]
    H --> C["③ 내 코드<br>getMessage(코드, 인수, 로케일)"]
    C --> M["④ MessageSource<br>번들 찾기"]
    M --> O["⑤ MessageFormat<br>빈칸 채운 문장"]
```

1. **로케일 결정** — `DispatcherServlet`이 `LocaleResolver`에게 로케일을 물어요. 기본은 `Accept-Language` 헤더예요.
2. **스레드에 보관** — 로케일은 `LocaleContextHolder`(내부는 `ThreadLocal`)에 담겨 요청 내내 어디서든 꺼낼 수 있어요.
3. **코드는 이름표만** — 내 코드는 `messageSource.getMessage("order.complete", 인수, 로케일)`만 불러요.
4. **번들 찾기** — `MessageSource`가 로케일에 맞는 파일을 정해진 순서로 찾아요(4.2).
5. **빈칸 채우기** — 찾은 문장의 `{0}`, `{1}`에 인수를 넣어 돌려줘요(4.3).

### 4.1 `MessageSource`의 세 메서드

| 메서드 | 메시지를 못 찾으면 | 언제 쓰나 |
|---|---|---|
| `getMessage(code, args, defaultMessage, locale)` | `defaultMessage`를 (인수를 채워) 돌려줌 | 없어도 괜찮은 문구 |
| `getMessage(code, args, locale)` | **`NoSuchMessageException`** | 반드시 있어야 하는 문구 |
| `getMessage(resolvable, locale)` | 후보 코드를 차례로 → 기본 메시지 → 예외 | 검증 오류(`FieldError`)처럼 **후보 코드가 여럿**일 때 |

`ApplicationContext`도 `MessageSource`를 상속해요. 컨텍스트에 직접 `getMessage`를 부르면, 컨텍스트는 이름이 **`messageSource`인** 빈에게 넘겨요.

### 4.2 파일을 찾는 순서 — 그리고 '서버 언어'의 함정

`ResourceBundleMessageSource`는 자바 표준 `ResourceBundle` 규칙을 따라요. 손님 로케일이 `ko_KR`이면 이렇게 찾아요.

```
messages_ko_KR.properties → messages_ko.properties
  → (없으면) 서버 JVM 기본 로케일의 파일 (예: messages_en.properties)
  → messages.properties  (기본 파일)
```

세 번째 줄이 함정이에요. **기본 파일보다 서버 언어 파일이 먼저**예요. 스프링이 쓰는 엔진을 순수 Java로 직접 돌려 볼게요. 기본 파일은 한국어이고, `messages_ko.properties`는 **없어요**.

```properties
# res/messages.properties (기본 파일 = 한국어)
order.complete={0}님, {1} 주문이 완료됐어요. 결제 금액 {2,number,#,##0}원
menu.soldout=품절된 메뉴예요

# res/messages_en.properties
order.complete={0}, your {1} order is complete. Total: {2,number,#,##0} KRW
menu.soldout=Sold out
```

```java
import java.text.MessageFormat;
import java.util.Locale;
import java.util.ResourceBundle;

public class CafeMessages {
    public static void main(String[] args) {
        Locale.setDefault(Locale.ENGLISH);                                   // ① 서버(JVM) 기본 로케일이 영어인 상황
        Object[] params = {"태인", "아메리카노", 3500};

        for (Locale locale : new Locale[]{Locale.KOREAN, Locale.ENGLISH, Locale.JAPANESE}) {
            ResourceBundle bundle = ResourceBundle.getBundle("messages", locale);  // ② 로케일별 파일 찾기
            String pattern = bundle.getString("order.complete");
            String text = new MessageFormat(pattern, locale).format(params);       // ③ {0}{1}{2} 채우기
            System.out.printf("%-3s → [%s] %s%n", locale, bundle.getLocale(), text);
        }

        ResourceBundle noFallback = ResourceBundle.getBundle("messages", Locale.JAPANESE,
                ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_DEFAULT)); // ④
        System.out.println("ja (시스템 로케일로 안 넘어감) → " + noFallback.getString("menu.soldout"));
    }
}
// 출력 (java -cp res CafeMessages.java, JDK 21에서 실행):
// ko  → [en] 태인, your 아메리카노 order is complete. Total: 3,500 KRW
// en  → [en] 태인, your 아메리카노 order is complete. Total: 3,500 KRW
// ja  → [en] 태인, your 아메리카노 order is complete. Total: 3,500 KRW
// ja (시스템 로케일로 안 넘어감) → 품절된 메뉴예요
```

① JVM 기본 로케일은 OS 설정(`LANG` 환경 변수 등)을 따르므로 **서버마다 다를 수 있어요**.
② **한국 손님(`ko`)에게도 영어가 나갔어요.** `messages_ko`가 없으니 다음 후보인 서버 언어(`en`) 파일을 찾았고, 그게 있었어요.
③ `MessageFormat`은 로케일에 맞춰 숫자를 `3,500`처럼 꾸며요.
④ 서버 언어 단계를 끄면 기본 파일(한국어)로 내려가요. 스프링은 `setFallbackToSystemLocale(false)`, Boot는 `spring.messages.fallback-to-system-locale=false`예요.

### 4.3 인수와 `MessageFormat` 규칙

| 쓰는 법 | 결과 (로케일 `ko`, 인수 `3500`) | 뜻 |
|---|---|---|
| `{0}` | `3,500` | 숫자 인수엔 기본으로 천 단위 쉼표가 붙어요 |
| `{0,number,#,##0}원` | `3,500원` | 숫자 패턴 지정 (`{0,date,short}`는 날짜) |
| `It''s {0}` | `It's …` | `''` = 작은따옴표 한 개 |
| `It's {0}` | `Its {0}` | ⚠️ `'` 하나는 "여기부터 글자 그대로" 표시라, 따옴표가 사라지고 `{0}`도 안 채워져요 |

스프링에는 예외가 하나 있어요. **인수가 없는 메시지는 `MessageFormat`을 거치지 않고** 파일 문장을 그대로 돌려줘요(`alwaysUseMessageFormat=false`가 기본). 그래서 인수가 있는 문장은 `''`, 없는 문장은 `'`로 써야 하는 불일치가 생겨요(7장 함정 2).

인수 자리에는 **다른 메시지 코드**도 넣을 수 있어요. `MessageSourceResolvable`을 인수로 주면 같은 로케일로 먼저 번역해서 채워요. 메뉴 이름처럼 그 자체도 번역할 값에 써요(5.2).

### 4.4 로케일은 어디서 올까 — `LocaleResolver`

| 구현체 | 로케일을 어디서 읽나 | 바꿀 수 있나 (`setLocale`) | 맞는 곳 |
|---|---|---|---|
| `AcceptHeaderLocaleResolver` | `Accept-Language` 헤더 | ❌ `UnsupportedOperationException` | REST API, 모바일 앱 (MVC 기본값) |
| `CookieLocaleResolver` | 쿠키 → 없으면 기본 로케일 → 헤더 | ✅ 쿠키를 써 줌 | 언어 선택 버튼이 있는 웹 사이트 |
| `SessionLocaleResolver` | `HttpSession` 속성 | ✅ 세션에 저장 | 세션 동안만 기억하면 될 때 |
| `FixedLocaleResolver` | 설정한 고정값 | ❌ | 한 언어만 쓰는 내부 시스템 |

언어 선택 버튼(`?lang=en`)은 **`LocaleChangeInterceptor`**(요청 파라미터를 보고 `setLocale`을 불러 주는 인터셉터)와 **바꿀 수 있는 리졸버**(쿠키·세션)가 함께 있어야 동작해요.

코드에서는 컨트롤러 파라미터에 `Locale locale`을 선언하거나, 어디서나 `LocaleContextHolder.getLocale()`을 불러요. 요청 밖(테스트·배치)에서는 JVM 기본 로케일이 나와요.

---

## 5. 🟡 코드로 보기

> 아래 예제는 같은 패키지 안에 있다고 가정하고 `package`·`import`는 생략했어요. 도메인(`Order` 등)은 [[02-02_IoC와_DI|02-02]]와 같고, 메시지 파일은 4.2의 두 파일을 `src/main/resources/`에 두었다고 가정해요.

### 5.1 최소 예제 — 순수 스프링 컨테이너

```java
@Configuration
public class MessageConfig {
    @Bean
    public MessageSource messageSource() {                    // ① 빈 이름이 반드시 messageSource
        ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
        ms.setBasenames("messages");                          // ② 클래스패스 루트의 messages*.properties
        ms.setDefaultEncoding("UTF-8");                       // ③ 순수 스프링 기본값은 ISO-8859-1
        ms.setFallbackToSystemLocale(false);                  // ④ 없는 언어 → 기본 파일(한국어)
        return ms;
    }
}

public class CafeApp {
    public static void main(String[] args) {
        try (var ctx = new AnnotationConfigApplicationContext(MessageConfig.class)) {
            Object[] params = {"태인", "아메리카노", 3500};
            System.out.println(ctx.getMessage("order.complete", params, Locale.KOREAN));
            System.out.println(ctx.getMessage("order.complete", params, Locale.ENGLISH));
            System.out.println(ctx.getMessage("menu.soldout", null, Locale.JAPANESE));
            System.out.println(ctx.getMessage("menu.closed", null, "준비 중인 안내예요", Locale.KOREAN)); // ⑤
        }
    }
}
// 출력:
// 태인님, 아메리카노 주문이 완료됐어요. 결제 금액 3,500원
// 태인, your 아메리카노 order is complete. Total: 3,500 KRW
// 품절된 메뉴예요
// 준비 중인 안내예요
```

① 컨텍스트는 **이름**으로 빈을 찾아요. 메서드 이름을 `cafeMessages`로 바꾸면 컨텍스트가 못 찾고 빈 껍데기를 써서, 모든 `getMessage`가 실패해요(8장 🔬 1).
② 점(`.`)은 패키지 구분자라 `i18n.messages`는 `i18n/messages`와 같아요. 여러 개를 주면 **앞의 것이 이겨요**.
③ `ResourceBundleMessageSource`는 생성자에서 기본 문자셋을 ISO-8859-1로 정해요. 이 줄이 없으면 UTF-8 한글이 깨져요.
④ 4.2의 함정을 막아요. 그래서 일본어 요청에도 한국어 기본 파일이 쓰였어요.
⑤ 코드가 없지만 기본 메시지를 줬으니 예외 대신 기본 메시지가 나와요.

### 5.2 실무 — Spring Boot + 번역되는 인수

Boot는 `messages.properties`가 있으면 `MessageSource`를 **자동 구성**해요(UTF-8 기본).

```yaml
spring:
  messages:
    basename: messages, i18n/errors          # ① 쉼표로 여러 개
    fallback-to-system-locale: false         # ② 서버 언어로 넘어가지 않기 (기본 true)
  web:
    locale: ko                               # ③ 헤더가 없을 때 쓸 로케일
```

```properties
# messages.properties / messages_en.properties 에 각각 추가
menu.americano=아메리카노
menu.americano=Americano
```

```java
@Service
public class OrderMessageService {
    private final MessageSource messageSource;

    public OrderMessageService(MessageSource messageSource) {     // ④ 평범한 빈처럼 주입
        this.messageSource = messageSource;
    }

    public String completeMessage(Order order, String menuCode) {
        Object[] args = {
                order.memberName(),
                new DefaultMessageSourceResolvable("menu." + menuCode),   // ⑤ 인수도 번역
                order.finalPrice()
        };
        return messageSource.getMessage("order.complete", args, LocaleContextHolder.getLocale()); // ⑥
    }
}
// Accept-Language: en  → 태인, your Americano order is complete. Total: 3,500 KRW
// Accept-Language: ko  → 태인님, 아메리카노 주문이 완료됐어요. 결제 금액 3,500원
// 헤더 없음            → ③ 때문에 ko 문장
```

① 같은 코드가 여러 파일에 있으면 **앞에 적은 basename이 이겨요**.
② 4.2의 "한국 손님에게 영어" 사고를 막아요.
③ `spring.web.locale`은 Boot가 만드는 `AcceptHeaderLocaleResolver`의 기본 로케일이에요. 헤더가 **아예 없을 때만** 쓰여요.
④ `MessageSource`도 빈이라 생성자로 주입받아요. ⑤ `DefaultMessageSourceResolvable`을 인수로 넣으면, 같은 로케일로 `menu.americano`를 먼저 번역해 `{1}`에 채워요.
⑥ `DispatcherServlet`이 요청마다 채워 둔 로케일이라, 서비스 메서드마다 `Locale`을 넘길 필요가 없어요.

### 5.3 언어 선택 버튼 — 쿠키 리졸버 + `LocaleChangeInterceptor`

```java
@Configuration
public class LocaleConfig implements WebMvcConfigurer {

    @Bean
    public LocaleResolver localeResolver() {                         // ① 이름이 localeResolver여야 함
        CookieLocaleResolver resolver = new CookieLocaleResolver("CAFE_LANG");
        resolver.setDefaultLocale(Locale.KOREAN);                    // ② 쿠키가 없을 때
        resolver.setCookieMaxAge(Duration.ofDays(30));
        return resolver;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        LocaleChangeInterceptor interceptor = new LocaleChangeInterceptor();
        interceptor.setParamName("lang");                            // ③ ?lang=en
        interceptor.setIgnoreInvalidLocale(true);                    // ④ 이상한 값은 무시
        registry.addInterceptor(interceptor);
    }
}
```

① `DispatcherServlet`도 **이름**으로 찾고, Boot 자동 구성 리졸버는 이 이름의 빈이 있으면 물러나요.
② 쿠키가 없으면 기본 로케일, 그것도 없으면 `Accept-Language` 헤더를 봐요.
③ `/menus?lang=en`이 오면 인터셉터가 `resolver.setLocale(...)`을 불러 `CAFE_LANG=en` 쿠키를 내려보내요. 다음 요청부터는 파라미터가 없어도 영어예요.
④ 기본값(`false`)이면 `?lang=@@` 같은 값에 `IllegalArgumentException`이 나요.

### 5.4 검증 오류 메시지와 연결

```java
public record MenuCreateRequest(
        @NotBlank(message = "{menu.name.required}") String name,   // ① 길 1: message에 {코드}
        @Size(min = 2, max = 20) String description) {}           // ② 길 2: message를 안 적음
```

```properties
# messages.properties
menu.name.required=메뉴 이름을 입력해 주세요
Size.description={0}은(는) {2}~{1}자로 입력해 주세요
description=메뉴 설명
```

```java
// 컨트롤러: @PostMapping("/menus") public Menu create(@Valid @RequestBody MenuCreateRequest request) { … }

@RestControllerAdvice
public class ValidationErrorAdvice {
    private final MessageSource messageSource;

    public ValidationErrorAdvice(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handle(MethodArgumentNotValidException ex, Locale locale) {
        List<String> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> messageSource.getMessage(error, locale))       // ③ FieldError가 곧 MessageSourceResolvable
                .toList();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요");
        problem.setProperty("errors", errors);
        return problem;
    }
}
// POST /menus {"name":"", "description":"a"}
// errors: ["메뉴 이름을 입력해 주세요", "메뉴 설명은(는) 2~20자로 입력해 주세요"]  (두 오류의 순서는 보장되지 않아요)
```

① **길 1**: Boot는 검증기의 메시지 보간기를 `MessageSource`와 연결해 두어서, `{menu.name.required}`를 `messages.properties`에서 찾아요(로케일은 `LocaleContextHolder`).
② **길 2**: 스프링은 검증 실패를 `FieldError`로 바꾸며 후보 코드 4개를 만들어요: `Size.menuCreateRequest.description` → `Size.description` → `Size.java.lang.String` → `Size`. 인수는 `{0}`=필드 이름(이것도 번역돼요), 그 뒤로 속성을 **이름 알파벳순**(`max`, `min`)으로 넣어서 `{1}`=20, `{2}`=2예요.
③ 후보 코드가 다 없으면 Bean Validation이 만든 메시지(①의 결과)를 기본 메시지로 써요.

제약 애노테이션과 `@Valid`/`@Validated`는 [[03-06_검증_Validation|03-06]], 웹 요청 검증과 오류 응답 설계는 [[06-09_요청_검증|06-09]]에서 다뤄요.

> [!example] 🧪 직접 해보기
> 1. 4.2의 `CafeMessages.java`와 두 파일을 `res/`에 만들고 `java -Dstdout.encoding=UTF-8 -cp res CafeMessages.java`로 실행해 보세요.
> 2. `Locale.setDefault(Locale.KOREAN)`로 바꾸면 `ja` 줄은? (기본 파일 → 한국어예요.)
> 3. `res/messages_ko.properties`에 `order.complete`만 넣으면 `ko` 줄이 바뀌어요. 이때 `ko`의 `menu.soldout`은 **부모 사슬**(`messages_ko` → `messages`)을 따라 기본 파일 값이 나와요.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "기본 파일이 한국어니까, `messages_ko`가 없어도 한국 손님에겐 한국어가 나간다"
> **왜 그렇게 생각하기 쉬울까?** 개발자 PC의 JVM 로케일이 한국어라 로컬에서는 늘 한국어가 나와요.
> ✅ **사실**: 찾는 순서가 `ko` 파일 → **서버 기본 로케일 파일** → 기본 파일이에요. 서버가 영어 로케일이고 `messages_en`이 있으면 한국 손님에게 영어가 나가요(4.2 실행 결과). `fallback-to-system-locale=false`로 끄거나 `messages_ko.properties`를 따로 두세요.

> [!failure] ❌ 오해 2: "`?locale=en`을 붙이면 언어가 바뀐다"
> **왜 그렇게 생각하기 쉬울까?** 여러 사이트가 이렇게 동작해서요.
> ✅ **사실**: ⓐ `LocaleChangeInterceptor`를 **직접 등록**해야 하고(Boot가 하지 않아요), ⓑ 리졸버가 **바꿀 수 있는 종류**여야 해요. 기본 `AcceptHeaderLocaleResolver#setLocale`은 `"Cannot change HTTP Accept-Language header - use a different locale resolution strategy"`라는 `UnsupportedOperationException`을 던져요.

> [!failure] ❌ 오해 3: "메시지를 못 찾으면 코드 문자열이 그대로 나온다"
> **왜 그렇게 생각하기 쉬울까?** 화면에 메시지 코드가 그대로 찍힌 걸 본 적이 있어서요.
> ✅ **사실**: `getMessage(code, args, locale)`는 **`NoSuchMessageException`을** 던져요. 코드를 대신 돌려주는 건 `useCodeAsDefaultMessage=true`일 때뿐이고, 자바독은 이를 개발·디버깅용이라고 해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: Boot에서 `messages_ko`, `messages_en`만 만들었더니 `NoSuchMessageException`
> **증상**: 파일이 분명히 있는데 어떤 코드도 못 찾아요.
> **원인**: Boot의 `MessageSourceAutoConfiguration`은 **기본 파일**(`messages.properties`)이 있을 때만 켜져요. 언어별 파일만 있으면 자동 구성이 꺼지고, 컨텍스트는 메시지가 하나도 없는 `DelegatingMessageSource`를 써요.
> **해결**: `messages.properties`를 꼭 만드세요(비어 있어도 돼요). `--debug` 기동 시 조건 평가 보고서에 "did not find bundle with basename messages"가 보여요.

> [!warning] ⚠️ 함정 2: 작은따옴표가 사라지거나, 두 개로 찍힌다
> **증상**: `{0}'s order`가 `Taeins order`로 나와요. `''`로 고쳤더니, 인수 없는 문장 `Today''s special`은 따옴표가 **두 개** 찍혀요.
> **원인**: 인수가 있으면 `MessageFormat`을 거쳐 `''`가 `'`가 되지만, 없으면 문장을 **그대로** 돌려줘요(4.3).
> **해결**: `spring.messages.always-use-message-format=true`로 모든 문장을 `MessageFormat`에 통과시키고 **항상 `''`로** 쓰는 규칙이 가장 헷갈리지 않아요.

> [!warning] ⚠️ 함정 3: 순수 스프링 설정에서 한글이 깨진다
> **증상**: Boot 앱에선 멀쩡하던 한글이, 테스트용 순수 스프링 설정에서는 `í…` 같은 글자로 나와요.
> **원인**: `ResourceBundleMessageSource`의 기본 문자셋은 **ISO-8859-1**이에요. Boot는 `spring.messages.encoding`(기본 UTF-8)을 넣어 주지만, 직접 만든 빈엔 없어요.
> **해결**: 직접 만들 땐 `setDefaultEncoding("UTF-8")`을 넣으세요(5.1 ③).

> [!warning] ⚠️ 함정 4: `@Async` 메일만 서버 언어로 나간다
> **증상**: 영어로 주문한 손님의 화면은 영어인데, 비동기 영수증 메일은 서버 언어예요.
> **원인**: `LocaleContextHolder`는 **요청 스레드의 `ThreadLocal`이에요**. `@Async` 작업 스레드에는 값이 없어 JVM 기본 로케일이 나와요([[03-09_비동기와_스케줄링|03-09]]).
> **해결**: 비동기 메서드에는 `Locale`을 **파라미터로** 넘기세요. 배치라면 회원의 선호 언어를 저장해 두고 써요.

**베스트 프랙티스**

- **코드 이름은 `도메인.상황`** — `order.complete`, `menu.soldout`, `error.order.notFound`처럼 접두사로 화면 문구와 오류를 나눠요.
- **기본 파일은 마지막 안전망** — 주력 언어로 채우고 `fallback-to-system-locale=false`로 서버 환경에 휘둘리지 않게 해요.
- **숫자 ID는 문자열로** — `주문 번호 {0}`에 정수 `1234`를 넘기면 `1,234`로 찍혀요. `String.valueOf(id)`나 `{0,number,#}`를 써요.
- **누락 테스트** — 모든 `messages_*.properties`의 키 집합이 기본 파일과 같은지 비교하는 단위 테스트로 번역 누락을 배포 전에 잡아요.
- **API는 지원 목록을 좁히기** — `AcceptHeaderLocaleResolver#setSupportedLocales(...)`를 주면 `fr` 요청은 헤더의 다음 후보나 기본 로케일로 정리돼요.

---

## 8. 🔴 깊이 파기 — 내부 구현

`getMessage(...)` 한 줄과 "요청마다 다른 로케일"이 어떻게 이어지는지 **Framework 7.0.9 · Boot 4.1.1 소스**로 따라가 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — 컨테이너가 `messageSource`를 준비하는 순간 (펼치기)
> `refresh()`의 7단계 `initMessageSource()`예요([[02-16_refresh_완전_해부|02-16]]).
> ```java
> if (beanFactory.containsLocalBean(MESSAGE_SOURCE_BEAN_NAME)) {          // "messageSource"
>     this.messageSource = beanFactory.getBean(MESSAGE_SOURCE_BEAN_NAME, MessageSource.class);
>     // 부모 컨텍스트가 있고 아직 부모 MessageSource가 없으면 연결
> }
> else {
>     DelegatingMessageSource dms = new DelegatingMessageSource();       // 빈 껍데기
>     dms.setParentMessageSource(getInternalParentMessageSource());
>     this.messageSource = dms;
>     beanFactory.registerSingleton(MESSAGE_SOURCE_BEAN_NAME, this.messageSource);
> }
> ```
> **타입이 아니라 이름**으로 찾아요. 빈이 없어도 호출을 받을 수 있게 `DelegatingMessageSource`를 등록하는데, 부모도 없으면 모든 조회가 실패해요(함정 1의 정체). `AbstractApplicationContext#getMessage`는 이 객체에 그대로 위임해요.
>
> Boot의 `MessageSourceAutoConfiguration`은 이 이름의 빈이 없고(`@ConditionalOnMissingBean(name = "messageSource")`), `ResourceBundleCondition`이 `classpath*:messages.properties`(언어 접미사 없는 파일)를 찾았을 때만 `ResourceBundleMessageSource`를 만들어요.
>
> 📁 `spring-context/.../support/AbstractApplicationContext.java`, `spring-boot-autoconfigure/.../context/MessageSourceAutoConfiguration.java`

> [!info]- 🔬 소스 코드로 확인 2 — `getMessage` 한 번의 여정 (펼치기)
> `AbstractMessageSource#getMessageInternal()`의 뼈대예요.
> ```java
> if (!isAlwaysUseMessageFormat() && ObjectUtils.isEmpty(args)) {
>     String message = resolveCodeWithoutArguments(code, locale);  // 인수 없음 → MessageFormat 안 씀
>     if (message != null) return message;
> }
> else {
>     argsToUse = resolveArguments(args, locale);                   // MessageSourceResolvable 인수 먼저 번역
>     MessageFormat messageFormat = resolveCode(code, locale);      // 캐시된 MessageFormat
>     if (messageFormat != null) {
>         synchronized (messageFormat) { return messageFormat.format(argsToUse); }
>     }
> }
> // 못 찾으면 → commonMessages(로케일 무관 공통 메시지) → 부모 MessageSource
> ```
> 소스 주석은 인수 없는 경로를 "Optimized resolution"이라 불러요(4.3의 따옴표 불일치가 여기서 생겨요). `MessageFormat`은 스레드 안전하지 않아 캐시한 인스턴스를 `synchronized`로 감싸 써요.
>
> `ResourceBundleMessageSource`는 번들과 `MessageFormat`을 두 단계로 캐시하고, 번들은 `doGetBundle()`이 `ResourceBundle.getBundle(basename, locale, classLoader, control)`로 읽어요. 내부 클래스 `MessageSourceControl`이 두 가지를 바꿔요.
> - `newBundle()`: `defaultCharset`으로 파일을 읽어요(5.1 ③).
> - `getFallbackLocale()`: `getDefaultLocale()`을 돌려줘요 — 직접 지정한 `defaultLocale`, 없으면 `fallbackToSystemLocale`일 때 `Locale.getDefault()`, 아니면 `null`. 4.2의 "서버 언어로 넘어감"이 바로 이 메서드예요.
>
> 📁 `spring-context/.../support/AbstractMessageSource.java`, `.../support/ResourceBundleMessageSource.java`, `.../support/AbstractResourceBasedMessageSource.java`

> [!info]- 🔬 소스 코드로 확인 3 — 로케일이 요청에서 스레드로, 그리고 검증 메시지로 (펼치기)
> 1. `FrameworkServlet#processRequest()`가 `buildLocaleContext(request)`로 로케일을 만들고 `initContextHolders()`에서 `LocaleContextHolder.setLocaleContext(...)`로 스레드에 붙여요. `finally`의 `resetContextHolders()`가 이전 값으로 되돌려요.
> 2. `DispatcherServlet#buildLocaleContext()`는 리졸버가 `LocaleContextResolver`(시간대까지 다루는 확장)면 `resolveLocaleContext()`를, 아니면 `lr.resolveLocale(request)`를 부르는 람다를 돌려줘요. 리졸버는 `getBean("localeResolver", LocaleResolver.class)`로 찾고, 없으면 `DispatcherServlet.properties`의 기본값 `AcceptHeaderLocaleResolver`예요.
> 3. `AcceptHeaderLocaleResolver#resolveLocale()`: 기본 로케일이 있고 헤더가 **없으면** 기본 로케일 → 지원 목록이 비었거나 요청 로케일이 목록에 있으면 그대로 → 아니면 `request.getLocales()`를 우선순위대로 돌며 정확히 일치 → 언어만 일치 → 그래도 없으면 기본 로케일(없으면 요청 로케일).
> 4. Boot `WebMvcAutoConfiguration#localeResolver()`는 `@ConditionalOnMissingBean(name = "localeResolver")`이고, `spring.web.locale-resolver=fixed`면 `FixedLocaleResolver`, 기본이면 `AcceptHeaderLocaleResolver`를 만들어요.
> 5. 검증 쪽: Boot의 `MessageSourceMessageInterpolator`가 `{...}`를 `MessageSource`로 먼저 풀고, 스프링의 `SpringValidatorAdapter#getArgumentsForConstraint()`가 첫 인수로 `getResolvableField()`(코드 `객체명.필드`, `필드`)를 넣어요. 후보 코드 4개는 `DefaultMessageCodesResolver`가 만들어요.
>
> 📁 `spring-webmvc/.../servlet/FrameworkServlet.java`, `.../DispatcherServlet.java`, `.../i18n/AcceptHeaderLocaleResolver.java`, `spring-boot-webmvc/.../autoconfigure/WebMvcAutoConfiguration.java`, `spring-boot/.../validation/MessageSourceMessageInterpolator.java`, `spring-context/.../validation/beanvalidation/SpringValidatorAdapter.java`

> [!info]- 🔬 설계 의도 — 왜 이렇게 나눴을까 (펼치기)
> - **"무엇을 말할지"와 "누구에게 말할지"의 분리**: `MessageSource`는 로케일을 **인자로만** 받고 HTTP를 몰라서 웹·배치·메시징 어디서든 같은 빈을 써요. 로케일을 알아내는 일은 웹 계층의 `LocaleResolver`가 맡아요. 찾는 순서는 JDK `ResourceBundle` 그대로 두고, 문자셋·캐시·부모 계층·번역되는 인수만 더했어요.
> - **이름 규약의 특수 빈**: `messageSource`, `localeResolver`처럼 이름으로 찾으면 "어느 빈이 프레임워크용인가"가 분명하지만, 이름을 틀리면 조용히 무시돼요.
> - **`ReloadableResourceBundleMessageSource`**: 스프링 `Resource`로 읽어 파일 시스템 경로와 `cacheSeconds` 재로딩을 지원해요(`classpath:` 파일은 재로딩이 확실하지 않다고 자바독이 경고해요).

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Spring 1.x (2003~) | `MessageSource`, 헤더·쿠키·세션 `LocaleResolver`, `LocaleChangeInterceptor` | 국제화 골격 |
> | Spring 1.2 / 4.0 | `LocaleContextHolder` / `LocaleContextResolver`(로케일 + 시간대) | 로케일을 스레드에, 시간대까지 |
> | Spring 4.3 · 5.2.2 | `AcceptHeaderLocaleResolver#setSupportedLocales` · 메시지 소스 `setDefaultLocale` | 지원 언어 매칭, 시스템 로케일 대신 지정 로케일 |
> | Spring 6.0 | `CookieLocaleResolver(String cookieName)`, `setCookieMaxAge(Duration)`, `setCookieSameSite` | 쿠키 리졸버 현대화 |
> | **Spring 7.0** | JSpecify 널 명시 — `getMessage(String code, Object @Nullable [] args, …)` / 7.0.6 `setDefaultCharset(Charset)` | 널 계약이 시그니처에 ([[03-12_Null_Safety_JSpecify\|03-12]]) |
> | Boot 2.6 | `MessageInterpolatorFactory(MessageSource)` | 검증 메시지를 `messages.properties`에서 |
> | **Boot 4.1** | `spring.messages.basename` 목록, `common-messages`, 기본 UTF-8, 기본 파일 있을 때만 자동 구성 | 현재 기준 |
>
> 핵심 모델 "코드 + 인수 + 로케일 → 문장"은 20년 넘게 그대로이고, 바뀐 건 주변부예요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - 문장은 `messages_언어.properties`에 **코드**로, 코드는 `getMessage(코드, 인수, 로케일)`만. 컨테이너는 **이름이 `messageSource`인 빈**에 맡겨요.
> - 찾는 순서는 `ko_KR` → `ko` → **서버 기본 로케일** → 기본 파일. 서버 언어로 새지 않게 `fallback-to-system-locale=false`.
> - 인수가 있으면 `MessageFormat` 규칙(`''`, `{0,number}`), 없으면 문장 그대로.
> - 로케일은 `LocaleResolver`(기본: `Accept-Language`)가 정해 `LocaleContextHolder`에 담아요. 바꾸려면 쿠키·세션 리졸버 + `LocaleChangeInterceptor`.
> - 🔑 **한 문장 암기**: "**코드는 이름표만, 문장은 파일에, 언어는 문지기가.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[02-16_refresh_완전_해부|02-16 refresh (initMessageSource)]], [[03-02_Resource_추상화|03-02 Resource]], [[01-07_동시성_기초와_ThreadLocal|01-07 ThreadLocal]]
- 이 장을 기반으로 하는 개념: [[03-06_검증_Validation|03-06 검증 메시지]] → [[06-09_요청_검증|06-09 요청 검증]] → [[06-08_응답_만들기와_ProblemDetail|06-08 ProblemDetail]] → [[06-14_뷰_렌더링_SSR|06-14 뷰 렌더링]], [[03-09_비동기와_스케줄링|03-09 @Async와 컨텍스트]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** Boot 4.1 기본 설정, 서버 JVM 로케일은 `en`이에요. 리소스에는 `messages.properties`(한국어)와 `messages_en.properties`만 있어요. `Accept-Language: ja` 요청에 `order.complete`는 어떤 언어로 나올까요? `spring.messages.fallback-to-system-locale=false`를 넣으면요?

> [!success]- 정답과 해설
> 기본 설정에서는 **영어**예요. `messages_ja`가 없으니 서버 기본 로케일(`en`) 파일을 찾고, 그게 있어서 기본 파일까지 내려가지 않아요. `false`로 바꾸면 그 단계를 건너뛰어 **기본 파일(한국어)이** 쓰여요(4.2).

**문제 2. (버그 찾기)** Boot 기본 리졸버를 그대로 둔 채 아래 설정을 추가했더니 `/menus?locale=en` 호출이 500 오류가 나요. 왜일까요?

```java
@Configuration
public class WebConfig implements WebMvcConfigurer {
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new LocaleChangeInterceptor());
    }
}
```

> [!success]- 정답과 해설
> 인터셉터는 `locale` 파라미터를 보면 `localeResolver.setLocale(...)`을 불러요. Boot 기본 리졸버인 `AcceptHeaderLocaleResolver`는 요청 헤더를 바꿀 수 없어서 `UnsupportedOperationException`을 던져요. 이름이 `localeResolver`인 `CookieLocaleResolver`나 `SessionLocaleResolver` 빈을 등록해야 해요(5.3).

---

## 12. 🎤 면접 질문

> [!question]- Q. 스프링에서 국제화(i18n)는 어떻게 동작하나요?
> 문장을 언어별 프로퍼티 파일에 메시지 코드로 정의하고, 코드에서는 `MessageSource#getMessage(코드, 인수, 로케일)`로 꺼냅니다. `ApplicationContext`는 이름이 `messageSource`인 빈에 위임하며, 보통 `ResourceBundleMessageSource`가 JDK `ResourceBundle` 규칙으로 파일을 찾고 `MessageFormat`으로 인수를 채웁니다. 웹에서는 `LocaleResolver`가 요청의 로케일을 정해 `LocaleContextHolder`에 담으므로, 서비스 코드는 `LocaleContextHolder.getLocale()`로 현재 로케일을 얻습니다.
>
> ↳ **꼬리 질문**: Spring Boot는 무엇을 해 주나요? → `messages.properties`가 있을 때만 `spring.messages.*`로 `ResourceBundleMessageSource`(기본 UTF-8)를 만들고, MVC에는 헤더 기반 리졸버를 등록합니다.

> [!question]- Q. `LocaleResolver`의 종류와 선택 기준은?
> `AcceptHeaderLocaleResolver`는 헤더를 읽어 상태가 없고 API에 맞지만 서버가 바꿀 수 없습니다. `CookieLocaleResolver`는 쿠키로 브라우저가 선택을 기억하고, `SessionLocaleResolver`는 세션 동안만 기억합니다. 사용자가 언어를 고르는 웹 사이트는 쿠키 리졸버 + `LocaleChangeInterceptor`, 모바일·REST API는 클라이언트가 헤더를 보내는 방식이 자연스럽습니다.
>
> ↳ **꼬리 질문**: `@Async` 메서드에서 로케일이 기본값으로 바뀌는 이유는? → `LocaleContextHolder`가 `ThreadLocal`이라 작업 스레드엔 값이 없습니다. 로케일을 파라미터로 넘기는 게 가장 확실합니다.

> [!question]- Q. 메시지 파일은 어떤 순서로 찾나요? 실무에서 주의할 점은?
> `messages_ko_KR` → `messages_ko` → JVM 기본 로케일의 파일 → `messages` 순입니다. 그래서 서버 로케일이 영어면 `messages_ko`가 없는 한국 사용자에게 영어가 나갈 수 있습니다. `spring.messages.fallback-to-system-locale=false`로 끄거나 지원 언어 파일을 모두 둡니다. 판단 지점은 내부 `ResourceBundle.Control`의 `getFallbackLocale()`입니다.

---

## ✅ 셀프 체크

- [ ] 메시지를 `messages_언어.properties`로 분리하고, `ko_KR` → `ko` → 서버 로케일 → 기본 파일 순서를 설명할 수 있다
- [ ] `{0,number}`, `''`, 기본 메시지를 써서 메시지를 작성하고, 인수 유무에 따른 따옴표 차이를 말할 수 있다
- [ ] API·웹 사이트 상황에 맞는 `LocaleResolver`를 고르고 `LocaleChangeInterceptor`와 함께 설정할 수 있다
- [ ] 검증 오류 메시지를 `{코드}` 방식과 스프링 오류 코드 방식으로 관리할 수 있다
- [ ] Boot에서 `MessageSource`가 자동 구성되지 않거나 한글이 깨지는 원인을 진단할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Additional Capabilities of the ApplicationContext (Internationalization using MessageSource)](https://docs.spring.io/spring-framework/reference/core/beans/context-introduction.html) — 확인 2026-10-22
- [Spring Framework Reference — Web MVC Locale](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-servlet/localeresolver.html) — 확인 2026-10-22
- [Spring Boot Reference — Internationalization](https://docs.spring.io/spring-boot/reference/features/internationalization.html) — 확인 2026-10-22
- 소스 대조: `spring-framework` v7.0.9 — `MessageSource`, `AbstractMessageSource`, `AbstractResourceBasedMessageSource`, `ResourceBundleMessageSource`, `ReloadableResourceBundleMessageSource`, `DelegatingMessageSource`, `AbstractApplicationContext#initMessageSource`, `LocaleContextHolder`, `AcceptHeaderLocaleResolver`, `CookieLocaleResolver`, `LocaleChangeInterceptor`, `DispatcherServlet#buildLocaleContext`, `SpringValidatorAdapter`, `DefaultMessageCodesResolver` / `spring-boot` v4.1.1 — `MessageSourceAutoConfiguration`, `MessageSourceProperties`, `WebProperties`, `WebMvcAutoConfiguration`, `MessageSourceMessageInterpolator`
- 실행 확인: `CafeMessages.java` (JDK 21)

---

⬅️ 이전: [[03-07_SpEL|03-07 SpEL]] · 🗺 [[03-00_코어_핵심_기능_개요|파트 지도]] · ➡️ 다음: [[03-09_비동기와_스케줄링|03-09 작업 실행과 스케줄링]]
