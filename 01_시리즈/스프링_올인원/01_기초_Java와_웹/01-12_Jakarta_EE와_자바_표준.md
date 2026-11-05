---
id: "01-12"
title: "Jakarta EE와 javax → jakarta"
part: "01 스프링을 위한 Java·웹 기초"
track: "기초"
type: chapter
level: 입문
status: 완료
animation: 없음
star: false
verified: 2026-10-22
versions: "Jakarta EE 11 · Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/foundation]
---

# 01-12. Jakarta EE와 javax → jakarta

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: JPA·Bean Validation·Servlet은 스프링 것이 아니라면 누구의 것일까?
>
> 이 장을 마치면,
> - **명세(Spec)와 구현체**의 차이를 JPA↔Hibernate, Validation↔Hibernate Validator, Servlet↔Tomcat으로 **설명할 수 있어요**
> - Java EE가 Jakarta EE가 되고 패키지가 `javax.*` → `jakarta.*`로 바뀐 **이유와 시점을 말할 수 있어요**
> - `import` 문만 보고 그 타입이 **Java SE · Jakarta EE · 스프링 · 구현체** 중 누구의 것인지 **구분할 수 있어요**
> - Spring Framework 7 · Boot 4의 **Jakarta EE 11 기준선**을 근거로, 옛 `javax` 코드가 왜 조용히 동작하지 않는지 **진단할 수 있어요**
>
> ⏱ 25분 · 난이도 🟢 입문 · 선수 지식: [[01-10_서블릿과_서블릿_컨테이너|01-10 서블릿]], [[01-11_빌드_도구_Gradle_Maven|01-11 빌드 도구]] (몰라도 읽을 수 있어요) · 📌 기준 Jakarta EE 11 · Spring Framework 7.0 · Boot 4.1 (확인 2026-10-22)

> **한 줄 요약**: JPA · Validation · Servlet은 **Jakarta EE라는 표준(명세)**이고, Hibernate · Tomcat 같은 **구현체**가 그 표준을 실제로 동작시키며, 스프링은 표준을 **골라 감싸 쓰는** 쪽이에요. Java EE가 Eclipse 재단으로 옮겨 가며 패키지가 `jakarta.*`로 바뀌었고, Spring 7 · Boot 4는 **Jakarta EE 11**이 기준이에요.

🗺 **지금 어디쯤?** `기초` › `01 Java·웹 기초` › **Jakarta EE** — 앞 장에서 jar가 빌드 도구로 들어오는 길을 봤어요. 이 장에서는 그 jar 중 `jakarta.*` 패키지가 **누구의 약속**인지 보고, 다음 장에서는 그 약속 위에서 코드를 줄여 주는 Lombok · MapStruct · Record를 봐요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **명세(Specification, Spec)** | "이런 인터페이스와 애노테이션이 있고, 이렇게 동작해야 한다"는 **약속 문서 + API jar**. 동작하는 코드는 거의 없어요 |
| **구현체(Implementation)** | 명세의 약속을 실제 코드로 지킨 제품. 예: Jakarta Persistence의 구현체 Hibernate ORM |
| **API jar** | 명세의 인터페이스·애노테이션만 담은 jar. 예: `jakarta.persistence-api` |
| **TCK** | 호환성 테스트 키트(Technology Compatibility Kit). 구현체가 "명세를 지킨다"고 말하려면 이 테스트를 통과해야 해요 |
| **Java SE** | 모든 자바 프로그램의 기본 플랫폼(JDK에 들어 있는 것). `java.lang`, `java.util`, `javax.sql` … |
| **Java EE → Jakarta EE** | 서버(기업용) 프로그램을 위한 **표준 묶음**. Oracle이 관리할 때 이름이 Java EE, Eclipse 재단으로 옮긴 뒤 이름이 Jakarta EE |
| **네임스페이스** | 패키지 이름의 앞부분. `javax.servlet` vs `jakarta.servlet` |
| **애플리케이션 서버** | Jakarta EE 명세 전체(또는 프로파일)를 구현한 서버 제품 |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**의 메뉴를 DB에 저장한다고 해 볼게요. 표준이 없다면 코드는 특정 제품의 API에 직접 붙어요.

```java
// 가상의 '제품 고유 API'에 묶인 코드
VendorSession session = VendorOrm.openSession();   // 제품 A 전용 클래스
session.saveObject(menu);
```

이 코드에는 두 가지 고통이 있어요.

1. **제품을 바꾸면 코드를 다시 써야 해요** — ORM을 B 제품으로 바꾸는 순간, 저장 코드 전체가 바뀌어요. 웹 서버도 마찬가지예요. 서버마다 요청을 받는 API가 다르면 서버를 바꿀 때 컨트롤러를 다 고쳐야 해요.
2. **배운 지식이 이전되지 않아요** — 회사마다 쓰는 제품이 다르면, 개발자는 이직할 때마다 새 API를 배워야 해요.

**해결 아이디어**: 업계가 **공통 약속(명세)**을 정하고, 제품들은 그 약속을 **구현**해요. 내 코드는 약속(`jakarta.persistence.EntityManager`, `@Entity`)만 보고, 밑에서는 Hibernate든 다른 구현체든 돌아가요. 서블릿 명세 덕분에 같은 서블릿 코드가 Tomcat에서도 Jetty에서도 돌아가요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> **명세**는 업계가 함께 정한 **에스프레소 머신 부품 규격서**예요. "포터필터 지름은 이만큼, 고정 방식은 이렇게." **구현체**는 그 규격대로 머신을 만든 **제조사**(Tomcat · Jetty · Hibernate)이고, **TCK**는 "규격 인증 검사"예요. 규격을 지킨 머신이라면 어느 제조사 것이든 Spring Café의 탬퍼와 바스켓이 맞아요.
>
> **스프링**은 머신을 직접 만들지 않아요. 매장 운영 시스템처럼 **규격을 지킨 머신을 골라 연결하고**, 매장 직원(내 코드)은 머신 브랜드를 몰라도 커피를 내리게 해 줘요.
>
> **javax → jakarta**는 규격서를 관리하던 단체가 바뀌면서 **부품에 찍는 각인을 바꿔야 했던 일**이에요. 내용은 같은데 각인이 `javax`에서 `jakarta`로 바뀌니, 옛 각인 부품은 새 각인 머신에 끼워지지 않아요.
>
> **비유와 실제가 다른 점**: 진짜 부품은 각인이 달라도 모양이 같으면 끼워지지만, JVM은 **패키지 이름이 다르면 완전히 다른 타입**으로 봐요. `javax.servlet.Filter`와 `jakarta.servlet.Filter`는 메서드가 똑같아도 서로 아무 관계가 없어요. 그리고 스프링은 '연결'만 하는 게 아니라 명세 일부(예: `@Inject` 처리)를 **직접 수행**하기도 해요(8장).

---

## 4. 🟢 핵심 개념과 동작 원리

### 4.1 명세와 구현체 — 누가 약속하고 누가 지키나

| 명세 (Jakarta EE 11 버전) | 패키지 | 구현체 (Boot 4.1.1이 관리하는 버전) | 스프링에서 만나는 곳 |
|---|---|---|---|
| **Servlet 6.1** | `jakarta.servlet` | **Tomcat 11.0.24** (기본 내장), Jetty 12.1 | `DispatcherServlet`, 필터 ([[01-10_서블릿과_서블릿_컨테이너\|01-10]]) |
| **Persistence(JPA) 3.2** | `jakarta.persistence` | **Hibernate ORM 7.4.5** | `spring-orm`, Spring Data JPA ([[09-02_JPA_아키텍처\|09-02]]) |
| **Validation 3.1** | `jakarta.validation` | **Hibernate Validator 9.1.3** | `@Valid`, `LocalValidatorFactoryBean` ([[03-06_검증_Validation\|03-06]]) |
| **Annotations 3.0** | `jakarta.annotation` | (API만 있음 — 스프링이 직접 처리) | `@PostConstruct`, `@PreDestroy` |
| **Dependency Injection 2.0** | `jakarta.inject` | (API만 있음 — 스프링이 직접 처리) | `@Inject` (= `@Autowired` 대신 쓸 수 있음) |
| **Transactions 2.0** | `jakarta.transaction` | JTA 트랜잭션 관리자 제품 | `JtaTransactionManager`, `jakarta.transaction.Transactional` |

동작은 이렇게 나뉘어요.

1. **컴파일 때는 API jar만 본다** — 내 코드는 `jakarta.persistence.Entity` 같은 **약속**만 import해요.
2. **실행 때는 구현체가 일한다** — 클래스패스에 있는 Hibernate가 `@Entity`를 읽어 SQL을 만들어요.
3. **구현체는 TCK로 인증받는다** — 그래서 구현체를 바꿔도 약속 범위 안의 코드는 그대로 동작해요.
4. **스프링은 둘 사이를 잇는다** — 구현체를 빈으로 만들고, 트랜잭션·예외 변환 같은 공통 기능을 얹어요.

### 4.2 Java EE → Jakarta EE — 무슨 일이 있었나

| 시기 | 사건 | 출처 |
|---|---|---|
| 2017-09 | Oracle이 Java EE의 새 관리자로 **Eclipse 재단**을 선택 | InfoQ 보도 |
| 2018-02 | 커뮤니티 투표(약 7,000명 참여, 64% 이상 찬성)로 새 이름 **Jakarta EE** 결정. 'Jakarta'는 은퇴한 Apache Jakarta 프로젝트의 이름을 다시 쓴 것 | Jakarta EE FAQ |
| 2019-05-03 | 상표 합의 공개: **`javax` 네임스페이스는 '있는 그대로'만 쓸 수 있고 수정은 금지**. 진화는 `jakarta` 같은 **새 네임스페이스**에서 | Eclipse 재단 블로그 |
| 2019-09-10 | **Jakarta EE 8** — Java EE 8과 완전히 호환 (패키지도 그대로) | Eclipse 재단 블로그 |
| 2020-12-08 | **Jakarta EE 9** — "Big Bang": 모든 명세 API를 `jakarta.*`로 옮김. **이름만 바꾸고 기능 변경은 일부러 뺐어요** | Eclipse 재단 블로그 |
| 2022-09-22 | **Jakarta EE 10** | Eclipse 재단 블로그 |
| 2025-06-26 | **Jakarta EE 11** 플랫폼 GA (Core Profile 2024-12, Web Profile 2025-03). Java 17 이상, Java 21 가상 스레드 지원, 새 명세 **Jakarta Data** | Eclipse 재단 발표 |

핵심은 2019년 합의예요. `javax` 이름으로는 **더 이상 명세를 고칠 수 없으니**, 새 기능을 넣으려면 이름부터 바꿔야 했어요. 그래서 EE 9는 기능 추가 없이 **이름만** 바꾼 '빅뱅' 릴리스였고, 그 뒤 EE 10 · 11에서 진짜 진화가 시작됐어요.

### 4.3 `javax`가 전부 `jakarta`가 된 건 아니에요

`javax`라는 접두어는 원래 "Java 확장(extension)"이라는 뜻이라 **Java SE 안에도** 많아요. 이번에 옮긴 건 **Java EE 명세의 패키지뿐**이에요.

| 패키지 | 누구 것 | 바뀌었나 |
|---|---|---|
| `javax.sql.DataSource`, `javax.crypto`, `javax.net.ssl`, `javax.naming` | **Java SE** (JDK 안) | ❌ 그대로 |
| `javax.servlet`, `javax.persistence`, `javax.validation`, `javax.inject` | **Java EE** 명세 | ✅ `jakarta.*` |
| `javax.annotation.PostConstruct` | 원래 JDK에 있다가 **Java 11에서 제거**(JEP 320) → Jakarta Annotations | ✅ `jakarta.annotation` |
| `javax.cache` (JCache) | 별도 표준 | ❌ 그대로 (Boot 4.1.1 BOM에도 `javax.cache:cache-api` 1.1.1) |

### 4.4 스프링과 표준의 관계 — 채택하되 감싼다

스프링 공식 레퍼런스는 이 관계를 이렇게 정리해요.

> "While some consider Java EE and its modern-day successor Jakarta EE to be in competition with Spring, they are in fact complementary. The Spring programming model does not embrace the Jakarta EE platform specification; rather, it integrates with carefully selected individual specifications…"

즉 스프링은 **Jakarta EE 플랫폼 전체(애플리케이션 서버)**를 요구하지 않고, Servlet · JPA · Validation 같은 **개별 명세를 골라** 써요. 그리고 쓸 때 대개 **한 겹 감싸요**.

| 표준 | 스프링이 감싸는 방식 | 효과 |
|---|---|---|
| Servlet | `DispatcherServlet` 하나가 서블릿이 되고, 내 코드는 `@GetMapping` 메서드 | 컨트롤러가 `HttpServletRequest`를 몰라도 돼요 |
| JPA | `JpaTransactionManager`, `@Transactional`, Spring Data JPA | 트랜잭션 코드를 JDBC·JPA 공통 방식으로 |
| Validation | `LocalValidatorFactoryBean` — `jakarta.validation.Validator`이자 스프링 `Validator` | 스프링 바인딩 오류(`BindingResult`)로 통합 |
| DI · Annotations | `@Inject`, `@PostConstruct`를 **스프링이 직접 처리** | 표준 애노테이션만 쓴 코드도 스프링 빈이 돼요 |

이렇게 **기술(표준·제품)은 바뀌어도 내 코드의 사용 방식은 같게** 해 주는 설계를 **PSA**(Portable Service Abstraction, 이식 가능한 서비스 추상화)라고 불러요. 스프링 철학의 세 기둥 중 하나예요 → [[02-01_스프링의_탄생과_철학|02-01]].

---

## 5. 🟡 코드로 보기

### 5.1 `import` 문으로 '주인' 구분하기

Spring Café의 메뉴를 JPA 엔티티로 저장하고, API로 받는 코드예요(JPA 자체는 [[09-02_JPA_아키텍처|09-02]]에서 배워요). `package`와 getter는 생략했어요.

```java
import jakarta.persistence.Entity;                    // ① Jakarta Persistence (명세)
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.validation.constraints.NotBlank;       // ② Jakarta Validation (명세)
import jakarta.validation.constraints.Positive;

@Entity
public class MenuItem {
    @Id @GeneratedValue
    private Long id;

    @NotBlank private String name;                     // "아메리카노"
    @Positive private int price;                       // 4500

    protected MenuItem() {}                            // ③ JPA 명세가 요구하는 기본 생성자
    public MenuItem(String name, int price) { this.name = name; this.price = price; }
}
```

```java
import jakarta.validation.Valid;                                   // ④ Jakarta Validation
import org.springframework.web.bind.annotation.PostMapping;        // ⑤ 스프링
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MenuController {
    private final MenuRepository menuRepository;                   // Spring Data JPA 리포지토리

    public MenuController(MenuRepository menuRepository) { this.menuRepository = menuRepository; }

    @PostMapping("/menus")
    public MenuItem create(@Valid @RequestBody MenuItem menu) {    // ⑥ 표준 + 스프링의 협업
        return menuRepository.save(menu);
    }
}
```

① ② `jakarta.*` — 명세의 API예요. 실제 일은 Hibernate ORM과 Hibernate Validator가 해요. 코드 어디에도 `org.hibernate`가 없다는 점을 보세요.
③ JPA 명세는 엔티티에 인자 없는 `public` 또는 `protected` 생성자를 요구해요. 이건 **스프링이 아니라 명세의 규칙**이에요.
④ `@Valid`는 Jakarta Validation의 애노테이션이에요.
⑤ `org.springframework.*` — 스프링 것이에요.
⑥ 스프링 MVC가 JSON을 객체로 바꾼 뒤, `@Valid`를 보고 **Validation 구현체에게 검사를 맡겨요**. 실패하면 스프링이 400 응답으로 바꿔요. 표준과 스프링이 이렇게 한 줄에서 협업해요.

> 엔티티를 요청 본문으로 바로 받는 건 설명을 짧게 하려는 선택이에요. 실무에서는 요청 DTO를 따로 둬요 → [[01-13_Lombok과_보일러플레이트|01-13]], [[06-19_REST_API_설계_실전|06-19]].

### 5.2 빌드 파일에서 보기 — 스타터가 명세와 구현체를 함께 데려와요

```groovy
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-webmvc'     // ① Tomcat(Servlet 구현체)
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'   // ② JPA API + Hibernate ORM
    implementation 'org.springframework.boot:spring-boot-starter-validation' // ③ Hibernate Validator
}
```

Boot 4.1.1의 빌드 파일을 따라가면 이래요.
① `spring-boot-starter-tomcat-runtime` → `tomcat-embed-core` 등. 서블릿 **구현체**가 실행 jar 안에 내장돼요.
② `spring-boot-jpa` 모듈이 `jakarta.persistence:jakarta.persistence-api`(**명세**)를, `spring-boot-hibernate` 모듈이 `org.hibernate.orm:hibernate-core`(**구현체**)를 `api`로 데려와요.
③ `spring-boot-validation` 모듈이 `org.hibernate.validator:hibernate-validator`(**구현체**)를 데려오고, 명세 API는 그 전이 의존성으로 따라와요.

### 5.3 🧪 직접 해보기 — JDK에 있는 `javax`, 없는 `javax`

> [!example] 🧪 직접 해보기
> 아래 순수 Java 코드를 `java WhoOwns.java`로 실행해 보세요 (JDK 21에서 실행한 실제 출력).
> ```java
> public class WhoOwns {
>     public static void main(String[] args) {
>         String[] names = {
>             "javax.sql.DataSource",              // JDBC 확장 — Java SE에 남아 있음
>             "javax.crypto.Cipher",               // 암호화 — Java SE
>             "javax.annotation.PostConstruct",    // Java 11에서 JDK 밖으로 나감
>             "jakarta.annotation.PostConstruct",  // Jakarta Annotations jar가 있어야 함
>             "jakarta.servlet.http.HttpServlet"   // Jakarta Servlet jar(톰캣 등)가 있어야 함
>         };
>         for (String name : names) {
>             try {
>                 Class<?> c = Class.forName(name);
>                 System.out.println("JDK에 있음   " + name + "  (module " + c.getModule().getName() + ")");
>             } catch (ClassNotFoundException e) {
>                 System.out.println("JDK에 없음   " + name);
>             }
>         }
>     }
> }
> // 출력:
> // JDK에 있음   javax.sql.DataSource  (module java.sql)
> // JDK에 있음   javax.crypto.Cipher  (module java.base)
> // JDK에 없음   javax.annotation.PostConstruct
> // JDK에 없음   jakarta.annotation.PostConstruct
> // JDK에 없음   jakarta.servlet.http.HttpServlet
> ```
> `javax`라도 **Java SE 모듈**(`java.sql`, `java.base`)에 있는 건 그대로 쓰면 돼요. `jakarta.*`는 JDK가 아니라 **jar로 받아야 하는** 표준이에요 — 그래서 빌드 파일에 스타터가 필요해요.

### 5.4 옛 코드 옮기기 — `javax` → `jakarta` 체크리스트

Boot 2.x(`javax`) 코드를 Boot 3.x 이상으로 옮길 때의 순서예요. Boot 3.0 마이그레이션 가이드의 안내를 따랐어요.

1. **좌표를 바꿔요** — `javax.servlet:javax.servlet-api` → `jakarta.servlet:jakarta.servlet-api`. 가이드는 옛 Java EE 의존성이 **직접이든 전이든** 빌드에 남지 않게 주의하라고 해요(`dependencyInsight`로 확인, [[01-11_빌드_도구_Gradle_Maven|01-11]]).
2. **`import`를 바꿔요** — `javax.persistence.*` → `jakarta.persistence.*` 등. Java SE의 `javax.sql` 등은 **그대로** 둬요(4.3).
3. **서드파티 라이브러리를 `jakarta` 지원 버전으로** — 서블릿 필터·JPA 확장을 제공하는 라이브러리는 대개 별도 버전이나 별도 아티팩트가 있어요.
4. **도구를 써요** — 가이드가 소개하는 도구: OpenRewrite의 javax → jakarta 레시피, Spring Boot Migrator(실험 프로젝트), IntelliJ IDEA의 마이그레이션 기능.

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "JPA·Bean Validation·Servlet은 스프링의 기능이다"
> **왜 그렇게 생각하기 쉬울까?** 스프링 부트 프로젝트에서 처음 만나고, 스타터 한 줄로 딸려 오니까요.
> ✅ **사실**: 셋 다 **Jakarta EE 명세**이고, 동작은 Hibernate ORM · Hibernate Validator · Tomcat 같은 **구현체**가 해요. 패키지 이름이 `jakarta.*`인 것이 증거예요. 스프링은 그 위에서 트랜잭션·예외 변환·바인딩 통합 같은 **감싸기**를 맡아요. 그래서 "JPA 질문"과 "Spring Data JPA 질문"은 다른 질문이에요.

> [!failure] ❌ 오해 2: "`javax`로 시작하는 import는 전부 `jakarta`로 바꿔야 한다"
> **왜 그렇게 생각하기 쉬울까?** 마이그레이션 안내가 "javax → jakarta"라고 한 줄로 요약되니까요.
> ✅ **사실**: 바뀐 건 **Java EE 명세의 패키지뿐**이에요. `javax.sql.DataSource`, `javax.crypto.Cipher`는 Java SE(JDK) 것이라 그대로예요(5.3에서 실행 확인). 일괄 치환하면 `jakarta.sql.DataSource`처럼 **존재하지 않는 타입**이 생겨 컴파일이 깨져요.

> [!failure] ❌ 오해 3: "Jakarta EE 표준을 쓰려면 무거운 애플리케이션 서버가 필요하다"
> **왜 그렇게 생각하기 쉬울까?** 예전 Java EE 앱은 애플리케이션 서버에 배포하는 게 기본이었어요.
> ✅ **사실**: 스프링은 **필요한 명세만 골라** 써요. Spring Boot는 서블릿 명세만 구현한 Tomcat을 jar 안에 **내장**하고, JPA·Validation은 라이브러리로 클래스패스에 올려요. 레퍼런스도 "the Servlet container embedded and trivial to change"라고 설명해요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: `javax.annotation.PostConstruct`를 붙였는데 **오류 없이** 무시된다
> **증상**: 옛 코드에서 옮겨 온 `@PostConstruct` 초기화 메서드가 호출되지 않아요. 예외도 경고도 없어요.
> **원인**: Spring Framework 7.0 릴리스 노트: "Annotations in the `javax.annotation` and `javax.inject` packages are no longer supported." 옛 `javax.annotation-api` jar가 다른 라이브러리를 타고 클래스패스에 남아 있으면 **컴파일은 되지만**, 스프링은 `jakarta.annotation.PostConstruct`만 찾으니 그냥 지나쳐요(8장).
> **해결**: `import jakarta.annotation.PostConstruct;`로 바꾸고, `dependencyInsight`로 `javax.annotation-api`를 누가 데려오는지 찾아 제거해요. `javax.inject.Inject`도 같아요.

> [!warning] ⚠️ 함정 2: `javax.servlet` 기반 라이브러리를 Boot 4에 넣었다
> **증상**: 시작 중 `NoClassDefFoundError: javax/servlet/Filter`가 나거나, 라이브러리의 필터가 등록되지 않아요.
> **원인**: Boot 4.1의 Tomcat 11은 Servlet 6.1(`jakarta.servlet`)만 알아요. `javax.servlet.Filter`를 구현한 클래스는 톰캣 입장에서 **필터가 아니에요**.
> **해결**: 그 라이브러리의 `jakarta` 지원 버전으로 올려요. 없다면 대체 라이브러리를 찾아요. Boot 4.x 저장소에는 Undertow 스타터도 없어요 — Framework 7.0 릴리스 노트는 "The Undertow project currently does not support Servlet 6.1"이라고 밝혔어요.

**베스트 프랙티스**

- **표준 애노테이션과 스프링 애노테이션을 섞어 쓰는 기준을 팀에서 정하세요** — `@Inject` vs `@Autowired`처럼 둘 다 되는 경우가 있어요. 스프링에 묶여도 괜찮다면 스프링 쪽으로, 다른 DI 컨테이너로 옮길 가능성이 있다면 표준으로 고르고, 무엇보다 **섞지 않아요**.
- **엔티티·검증 코드는 `jakarta.*`만 import하세요** — 구현체 고유 기능(`org.hibernate.annotations.*`)은 꼭 필요할 때만 쓰고, 쓴 곳을 알 수 있게 모아 두세요.
- **명세 버전을 기억하세요** — "JPA 3.2에 이런 기능이 있나?"는 Hibernate 문서가 아니라 **명세 버전**을 먼저 확인할 질문이에요.

---

## 8. 🔴 깊이 파기 — 내부 구현

> [!info]- 🔬 소스 코드로 확인 1 — 스프링은 표준 애노테이션을 '이름으로' 찾는다 (펼치기)
> `@PostConstruct`·`@PreDestroy`를 처리하는 `CommonAnnotationBeanPostProcessor`의 생성자예요(Framework 7.0.9).
> ```java
> public CommonAnnotationBeanPostProcessor() {
>     setOrder(Ordered.LOWEST_PRECEDENCE - 3);
>     // Jakarta EE 9 set of annotations in jakarta.annotation package
>     addInitAnnotationType(loadAnnotationType("jakarta.annotation.PostConstruct"));
>     addDestroyAnnotationType(loadAnnotationType("jakarta.annotation.PreDestroy"));
>     ...
> }
> ```
> 스프링은 Jakarta API를 **문자열 이름으로 로드**하고, 클래스패스에 없으면 그 기능만 조용히 꺼요. 7.0에서는 여기에 `javax.annotation.*`를 등록하는 줄이 없어요 — 7장 함정 1이 '조용히' 일어나는 이유예요.
>
> 같은 패턴이 곳곳에 있어요.
> - `AutowiredAnnotationBeanPostProcessor` — `ClassUtils.forName("jakarta.inject.Inject", classLoader)`가 성공하면 `@Inject`도 `@Autowired`처럼 처리
> - `AnnotationTransactionAttributeSource` — `JTA_PRESENT = ClassUtils.isPresent("jakarta.transaction.Transactional", classLoader)`이면 JTA의 `@Transactional`도 해석
>
> 📁 `spring-context/.../context/annotation/CommonAnnotationBeanPostProcessor.java`, `spring-beans/.../factory/annotation/AutowiredAnnotationBeanPostProcessor.java`, `spring-tx/.../transaction/annotation/AnnotationTransactionAttributeSource.java` (v7.0.9)

> [!info]- 🔬 소스 코드로 확인 2 — 스프링 MVC도 결국 '서블릿 하나' (펼치기)
> 스프링 MVC의 심장 `DispatcherServlet`의 상속 계층이에요.
> ```
> DispatcherServlet
>   └ extends FrameworkServlet            (spring-webmvc)
>       └ extends HttpServletBean         (spring-webmvc)
>           └ extends jakarta.servlet.http.HttpServlet   ← Servlet 명세
> ```
> 스프링 MVC는 서블릿 명세를 **대체하지 않고**, 명세의 `HttpServlet`을 상속한 **서블릿 하나**로 톰캣에 등록돼요. 톰캣(구현체)은 이게 스프링인지 모르고, 그냥 명세대로 `service()`를 불러요. 그 뒤의 흐름은 [[06-02_DispatcherServlet_흐름|06-02]]에서 봐요.
>
> 한편 `spring-web`의 빌드 파일은 `jakarta.servlet-api`를 `optional`로 선언해요. 서블릿 없이 도는 WebFlux 앱도 같은 `spring-web`을 쓰기 때문이에요.
>
> 📁 `spring-webmvc/.../web/servlet/DispatcherServlet.java`, `FrameworkServlet.java`, `HttpServletBean.java`, `spring-web/spring-web.gradle` (v7.0.9)

> [!info]- 🔬 소스 코드로 확인 3 — Framework 7.0.9는 어떤 명세 버전으로 빌드될까 (펼치기)
> 스프링 자신의 빌드가 테스트하는 기준 버전은 `framework-platform/framework-platform.gradle`에 있어요(일부).
> ```groovy
> api("jakarta.annotation:jakarta.annotation-api:3.0.0")
> api("jakarta.inject:jakarta.inject-api:2.0.1")
> api("jakarta.persistence:jakarta.persistence-api:3.2.0")
> api("jakarta.servlet:jakarta.servlet-api:6.1.0")
> api("jakarta.validation:jakarta.validation-api:3.1.0")
> api("jakarta.websocket:jakarta.websocket-api:2.2.0")
> api("org.apache.tomcat.embed:tomcat-embed-core:11.0.24")
> api("org.hibernate.orm:hibernate-core:7.2.24.Final")
> api("org.hibernate.validator:hibernate-validator:9.1.3.Final")
> ```
> 릴리스 노트의 기준선(Servlet 6.1 · JPA 3.2 · Bean Validation 3.1 · WebSocket 2.2)과 그대로 맞아요. Boot 4.1.1은 Hibernate ORM을 **7.4.5**로 더 올려 관리해요 — Framework는 **최소 기준**을, Boot는 **실제 조합**을 정한다는 역할 분담이 보여요.
>
> 📁 `spring-framework/framework-platform/framework-platform.gradle` (v7.0.9), `spring-boot/platform/spring-boot-dependencies/build.gradle` (v4.1.1)

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 스프링 쪽 변화 | 기준 표준 |
> |---|---|---|
> | Framework 5.x · Boot 2.x | `javax.*` 기반 | Java EE 시절 명세 (`javax`) |
> | **Framework 6.0 (2022-11) · Boot 3.0** | **`jakarta.*`로 전환**. 레퍼런스: "upgraded to the Jakarta EE 9 level (for example, Servlet 5.0+, JPA 3.0+)", EE 10도 지원 | Jakarta EE 9 최소 · 10 지원 |
> | **Framework 7.0 (2025-11) · Boot 4.0** | **Jakarta EE 11 기준선**: Servlet 6.1(Tomcat 11, Jetty 12.1), JPA 3.2(Hibernate ORM 7.1/7.2), Bean Validation 3.1(Hibernate Validator 9.0/9.1), WebSocket 2.2. `javax.annotation`·`javax.inject` 지원 종료, Undertow 전용 지원 제거 | Jakarta EE 11 |
> | Boot 4.1 (2026-06) | Tomcat 11.0.x · Jetty 12.1.x (Servlet 6.1), Hibernate ORM 7.4.5 · Hibernate Validator 9.1.3 관리 | Jakarta EE 11 |
>
> 흐름을 보면 스프링은 표준이 바뀔 때마다 **메이저 버전에서만** 기준선을 올렸어요. 6.0은 '이름 바꾸기'(EE 9)를, 7.0은 '진짜 새 버전'(EE 11)을 기준으로 삼았어요. 그리고 6.x까지 남겨 두던 `javax` 애노테이션 호환을 7.0에서 정리했어요.

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **명세**(약속 + API jar) ↔ **구현체**(약속을 지킨 제품): JPA ↔ Hibernate ORM, Validation ↔ Hibernate Validator, Servlet ↔ Tomcat.
> - Java EE → Eclipse 재단 → **Jakarta EE**. `javax`는 고칠 수 없다는 합의 때문에 **EE 9에서 이름만 `jakarta`로** 바꿨어요.
> - 바뀐 건 **EE 명세 패키지뿐**. `javax.sql` · `javax.crypto`는 Java SE라 그대로.
> - 스프링은 표준을 **골라서, 감싸서** 써요(PSA). Spring 7 · Boot 4 = **Jakarta EE 11**.
> - 🔑 **한 문장 암기**: "**`jakarta`는 약속, Hibernate·Tomcat은 약속을 지키는 제품, 스프링은 둘을 잇는 매니저.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[01-10_서블릿과_서블릿_컨테이너|01-10 서블릿]], [[01-11_빌드_도구_Gradle_Maven|01-11 빌드 도구]], [[00-02_스프링의_역사와_버전|00-02 역사(6.0의 jakarta 전환)]]
- 이 장을 기반으로 하는 개념: [[02-01_스프링의_탄생과_철학|02-01 PSA]] → [[03-06_검증_Validation|03-06 검증]] → [[09-02_JPA_아키텍처|09-02 JPA]] → [[06-02_DispatcherServlet_흐름|06-02 DispatcherServlet]]

---

## 11. 🏋️ 연습 문제

**문제 1. (분류)** 아래 `import`를 **Java SE / Jakarta EE / 스프링 / 구현체 고유**로 나눠 보세요.
(가) `javax.sql.DataSource` (나) `jakarta.persistence.Entity` (다) `org.springframework.transaction.annotation.Transactional` (라) `org.hibernate.annotations.BatchSize` (마) `jakarta.transaction.Transactional`

> [!success]- 정답과 해설
> (가) **Java SE** — `javax`지만 JDK의 `java.sql` 모듈이에요. (나) **Jakarta EE**(Persistence). (다) **스프링**. (라) **구현체 고유** — Hibernate만 아는 기능이라, 이 import가 있으면 구현체를 바꾸기 어려워요. (마) **Jakarta EE**(Transactions) — 스프링은 클래스패스에 이 애노테이션이 있으면 이것도 트랜잭션으로 해석해요(8장).

**문제 2. (버그 찾기)** Boot 2.7 프로젝트를 Boot 4.1로 옮긴 뒤, 아래 캐시 예열 메서드가 실행되지 않아요. 컴파일 오류는 없어요. 왜일까요?

```java
import javax.annotation.PostConstruct;

@Component
public class MenuCacheWarmer {
    @PostConstruct
    void warmUp() { System.out.println("메뉴 캐시 예열"); }
}
```

> [!success]- 정답과 해설
> Spring Framework 7.0부터 `javax.annotation` 애노테이션을 **지원하지 않아요**. 컴파일이 된다는 건 옛 `javax.annotation-api` jar가 어딘가에서 전이 의존성으로 들어와 있다는 뜻이에요. 스프링의 `CommonAnnotationBeanPostProcessor`는 `jakarta.annotation.PostConstruct`만 찾으므로 이 메서드를 그냥 지나쳐요. `import jakarta.annotation.PostConstruct;`로 바꾸고, 옛 jar를 데려오는 의존성을 찾아 정리해요.

**문제 3. (설계 선택)** 팀원이 마이그레이션 스크립트로 프로젝트 전체의 `javax.`를 `jakarta.`로 **일괄 치환**하자고 해요. 어떤 문제가 생기고, 어떻게 하는 게 안전할까요?

> [!success]- 정답과 해설
> `javax.sql.DataSource`, `javax.crypto.*`, `javax.net.ssl.*` 같은 **Java SE 타입**까지 바뀌어 존재하지 않는 `jakarta.sql.DataSource`가 생겨요. 바꿀 대상은 **EE 명세 패키지**(`javax.servlet`, `javax.persistence`, `javax.validation`, `javax.annotation`, `javax.inject`, `javax.transaction` …)로 한정해요. OpenRewrite 같은 도구의 javax → jakarta 레시피는 이런 구분을 알고 있으니 도구를 쓰는 게 안전해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. JPA와 Hibernate의 관계를 설명해 주세요.
> JPA(현재 이름 Jakarta Persistence)는 자바 ORM의 **표준 명세**로, `EntityManager`·`@Entity` 같은 인터페이스와 애노테이션, 그리고 동작 규칙을 정합니다. Hibernate ORM은 그 명세를 구현한 **구현체**입니다. 코드가 `jakarta.persistence` API만 쓰면 구현체를 바꿔도 명세 범위 안의 코드는 그대로 동작합니다. Spring Data JPA는 다시 그 위에서 리포지토리 추상화를 제공하는 스프링 프로젝트입니다.
>
> ↳ **꼬리 질문**: 명세와 구현체가 같은 버전 번호를 쓰나요? → 아닙니다. Jakarta Persistence 3.2를 Hibernate ORM 7.x가 구현하듯 번호 체계가 별개입니다.

> [!question]- Q. 왜 `javax` 패키지가 `jakarta`로 바뀌었나요?
> Oracle이 Java EE를 Eclipse 재단으로 넘기면서, 2019년 상표 합의로 `javax` 네임스페이스는 **있는 그대로만 쓰고 수정할 수 없게** 됐습니다. 명세를 계속 발전시키려면 새 네임스페이스가 필요했고, Jakarta EE 9(2020-12)에서 기능 변경 없이 모든 API를 `jakarta.*`로 옮겼습니다. 스프링은 Framework 6.0 · Boot 3.0부터 `jakarta`를 기준으로 합니다.
>
> ↳ **꼬리 질문**: `javax.sql.DataSource`도 바꿔야 하나요? → 아닙니다. Java SE에 속한 `javax` 패키지는 그대로입니다. 바뀐 건 Java EE 명세 패키지뿐입니다.

> [!question]- Q. 스프링은 Jakarta EE와 경쟁 관계인가요?
> 공식 레퍼런스는 둘을 **상호 보완적(complementary)**이라고 설명합니다. 스프링은 Jakarta EE 플랫폼 전체를 요구하지 않고 Servlet · JPA · Validation 같은 **개별 명세를 골라 통합**합니다. 그리고 `DispatcherServlet`, `JpaTransactionManager`, `LocalValidatorFactoryBean`처럼 표준을 한 겹 감싸 일관된 사용 방식을 제공합니다.

> [!question]- Q. Spring Framework 7 / Boot 4의 Jakarta EE 기준은 무엇인가요?
> Jakarta EE 11입니다. Framework 7.0 릴리스 노트 기준으로 Servlet 6.1(Tomcat 11, Jetty 12.1), JPA 3.2(Hibernate ORM 7.1/7.2), Bean Validation 3.1(Hibernate Validator 9.0/9.1), WebSocket 2.2가 최소 버전이고, `javax.annotation` · `javax.inject` 애노테이션 지원은 끝났습니다.

---

## ✅ 셀프 체크

- [ ] 명세와 구현체의 차이를 JPA↔Hibernate, Validation↔Hibernate Validator, Servlet↔Tomcat으로 설명할 수 있다
- [ ] Java EE → Jakarta EE 이관과 EE 9의 `jakarta` 전환이 왜 필요했는지(상표 합의) 말할 수 있다
- [ ] `import` 문을 보고 Java SE · Jakarta EE · 스프링 · 구현체 고유를 구분할 수 있다
- [ ] Spring 7 · Boot 4가 Jakarta EE 11 기준이며 `javax.annotation`을 무시한다는 점으로 옛 코드의 문제를 진단할 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Overview (History: Jakarta EE와의 관계)](https://docs.spring.io/spring-framework/reference/overview.html) — 확인 2026-10-22
- [Spring Framework 7.0 Release Notes](https://github.com/spring-projects/spring-framework/wiki/Spring-Framework-7.0-Release-Notes) — Jakarta EE 11 기준선, javax 애노테이션 지원 종료, Undertow, 확인 2026-10-22
- [Spring Boot 3.0 Migration Guide (Jakarta EE)](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide) — 확인 2026-10-22
- [Jakarta EE 11 Release](https://jakarta.ee/release/11/) · [Jakarta EE FAQ](https://jakarta.ee/about/faq/) — 확인 2026-10-22
- [Eclipse Foundation — Jakarta EE 11 Release 발표 (2025-06-26)](https://newsroom.eclipse.org/node/42318) — 확인 2026-10-22
- Eclipse 재단 블로그: [Update on Jakarta EE Rights to Java Trademarks (2019-05-03)](https://eclipse-foundation.blog/2019/05/03/jakarta-ee-java-trademarks/) · [2019-09 (Jakarta EE 8)](https://eclipse-foundation.blog/2019/09/) · [2020-12 (Jakarta EE 9 Delivers the Big Bang)](https://eclipse-foundation.blog/2020/12/) · [2022-09 (Jakarta EE 10)](https://eclipse-foundation.blog/2022/09/) — 확인 2026-10-22
- [InfoQ — Oracle Selects Eclipse Foundation as New Home for Java EE (2017-09)](https://www.infoq.com/news/2017/09/JavaEEtoEclipse) — 확인 2026-10-22
- [JEP 320: Remove the Java EE and CORBA Modules](https://openjdk.org/jeps/320) — 확인 2026-10-22
- 소스 대조: `spring-framework` v7.0.9 — `framework-platform.gradle`, `spring-web.gradle`, `CommonAnnotationBeanPostProcessor`, `AutowiredAnnotationBeanPostProcessor`, `AnnotationTransactionAttributeSource`, `DispatcherServlet` · `FrameworkServlet` · `HttpServletBean`, `SpringValidatorAdapter` · `LocalValidatorFactoryBean`, `framework-docs/.../overview.adoc` · `spring-boot` v4.1.1 — `spring-boot-dependencies/build.gradle`, `system-requirements.adoc`, `starter/`(tomcat·jetty, Undertow 없음), `module/spring-boot-jpa` · `spring-boot-hibernate` · `spring-boot-validation`
- `WhoOwns` 예제: JDK 21에서 `java WhoOwns.java`로 실제 실행한 출력

---

⬅️ 이전: [[01-11_빌드_도구_Gradle_Maven|01-11 빌드 도구]] · 🗺 [[01-00_Java와_웹_기초_개요|파트 지도]] · ➡️ 다음: [[01-13_Lombok과_보일러플레이트|01-13 Lombok · MapStruct · Record]]
