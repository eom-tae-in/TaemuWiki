---
id: "26-03"
title: Spring은 자바의 어떤 기능으로 만들어졌나
part: "[[26-00_자바_생태계_지도]]"
level: 4
since: ""
checked_jdk: 25
status: review
prereq: ["[[26-02_서블릿과_Jakarta_EE]]", "[[19-02_리플렉션_API]]", "[[19-03_어노테이션_심화]]", "[[19-05_동적_프록시]]", "[[19-09_ServiceLoader와_SPI]]", "[[15-03_클래스_파일_구조]]"]
aliases: [스프링 원리, Spring 내부 동작, IoC 컨테이너, DI 컨테이너, 의존성 주입, 생성자 주입, 컴포넌트 스캔, component scan, ASM, ClassFileMetadataReader, 빈, Bean, 싱글톤 빈, 프로토타입 빈, "@Primary", "@Value", AOP, 프록시, JDK 동적 프록시, CGLIB, "@Transactional", 자기 호출, self-invocation, 롤백 규칙, 자동 설정, auto-configuration, AutoConfiguration.imports, "@ConditionalOnClass", "@ConditionalOnMissingBean", "@ConditionalOnProperty", 순환 참조, circular reference, 스타터]
tags: [java/ecosystem, java/reflection, level/4, interview]
---

# 26-03. Spring은 자바의 어떤 기능으로 만들어졌나 — 미니 컨테이너로 해부하기 ⭐

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(26-02) 자바 웹의 바닥인 서블릿을 봤어요. 그 위에서 가장 많이 쓰는 Spring은 흔히 "마법"처럼 느껴지지만, 사실은 이 책에서 배운 **자바 기능 다섯 가지**의 조합이에요. 클래스 파일 읽기(15-03), 리플렉션(19-02), 애너테이션(19-03), 동적 프록시(19-05), 클래스 경로 자원과 조건(19-09). 이 노트는 그 다섯 가지로 **미니 IoC 컨테이너**를 직접 만들어, Spring의 컴포넌트 스캔·생성자 주입·`@Transactional`·자동 설정이 어떻게 동작하고 어디서 깨지는지 실행으로 확인해요.
> **이 노트**에서는 프레임워크 세 묶음(미니 컨테이너, 자동 설정 스타터, 가짜 DB 드라이버)과 쇼핑 앱을 각각 다른 폴더로 컴파일하고 클래스 경로를 바꿔 가며 돌렸어요. 스캔은 클래스 파일만 읽어서 애너테이션 없는 `Unused`는 **로딩조차 되지 않았어요**. `@Transactional` 서비스에는 `jdk.proxy2.$Proxy12`가 주입됐고, 같은 객체 안의 `this.audit()`은 트랜잭션 로그에 **나타나지 않았어요**. 체크 예외(`IOException`)는 **커밋**됐어요. 드라이버 jar를 빼자 자동 설정이 물러나며 `빈 없음: javax.sql.DataSource (만드는 중: defaultOrderService → jdbcOrderRepository)`, 사용자가 DataSource를 직접 만들자 자동 설정이 **건너뛰었고**, 조건을 메서드에만 단 스타터는 `NoClassDefFoundError: fakedb/Driver`로 시작조차 못 했어요.
> **다음**은 이렇게 만든 Spring Boot가 가상 스레드·AOT 캐시·네이티브 이미지 같은 최신 JVM 기능을 어떻게 쓰는지예요: [[26-04_Spring_Boot와_최신_JVM_기능|26-04 Spring Boot와 최신 JVM 기능]]
>
> **본편** 약 45분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🔥 Lv4 · ⭐ 핵심

## 1. 한 문장으로, 그리고 비유

> **Spring 컨테이너는 ① 클래스 경로의 클래스 파일을 읽어 `@Component` 후보를 찾고(스캔), ② 리플렉션으로 생성자를 불러 필요한 객체를 넣어 주고(DI), ③ 부가 기능이 필요한 객체는 프록시로 감싸 메서드 호출 앞뒤에 끼어들고(AOP), ④ 클래스 경로에 무엇이 있는지와 설정 값을 조건으로 보고 기본 객체를 대신 만들어 줘요(자동 설정). 네 가지 모두 JDK의 공개 기능 위에 서 있고, 그래서 각 기능의 한계(프록시는 바깥 호출만 가로챈다, 리플렉션은 시작 시간이 든다)가 곧 Spring의 한계예요.**

> [!tip] 🏭 자바 공장 비유 — 생산 라인 설치 업체
> - **컴포넌트 스캔** = 설치 업체가 공장의 **설계도 뭉치**(클래스 파일)를 넘기며 "설치 대상" 도장(`@Component`)이 찍힌 장비만 골라 목록을 만들어요. 설계도만 보므로 도장 없는 장비는 **창고에서 꺼내지도 않아요**(②).
> - **의존성 주입** = 목록의 장비를 **조립 순서대로** 설치하며, 장비가 요구하는 부품(생성자 매개변수)을 먼저 설치해 꽂아 줘요. 부품이 없으면 "무엇을 설치하다가 무엇이 없었는지" 경로를 적어 멈춰요(③ B).
> - **프록시(AOP)** = 특정 장비 앞에 **검사원**을 세워, 바깥에서 오는 작업 지시마다 "작업 시작 기록 → 작업 → 완료/취소 기록"을 남겨요. 장비 **안에서** 자기 부품끼리 주고받는 일은 검사원이 못 봐요(자기 호출).
> - **자동 설정** = 옵션 패키지(스타터)에 든 "기본 장비 설치 안내서". "이 부품 업체 제품이 창고에 있고, 공장이 같은 장비를 이미 설치하지 않았다면 설치"처럼 **조건부**예요(③ C·D).
>
> **비유가 깨지는 지점**: 실제 Spring은 "설계도 읽기 → 설치 목록 고치기(`BeanFactoryPostProcessor`) → 장비 설치 → 설치 직후 손보기(`BeanPostProcessor`, 프록시는 여기서) → 가동 알림" 같은 단계가 훨씬 많고, 단계마다 남이 끼어들 **확장 지점**이 수십 개예요. 미니 컨테이너는 그 뼈대만 남겼어요(🔬).

```text
_examples/26-03/
  framework/mini/   Container(스캔·주입·조건·프록시) · Boot(시작점) · Annotations(@Component·@Bean·@Value·@Transactional·@Conditional…)
  starter/          mini/autoconfig/DataSourceAutoConfiguration · CacheAutoConfiguration + META-INF/mini/auto-config.imports
  badstarter/       조건을 메서드에만 단 잘못된 자동 설정(③ E)
  fakedb/           fakedb.Driver — 클래스 경로에 '있느냐 없느냐'만 실험하는 가짜 드라이버
  app/shop/         ShopApp · DefaultOrderService(@Transactional) · JdbcOrderRepository(DataSource 필요) · SmsNotifier(@Primary) · Runner …
  extra/            userds(사용자 DataSource, ③ C) · cycle(Alpha → Beta → Gamma → Alpha, ④)
```

## 2. 컴포넌트 스캔 — 클래스를 로딩하지 않고 읽기

```text
② 스캔 방식 비교 — -Xlog:class+load로 shop 패키지 클래스 중 실제로 로딩된 것을 세요(shop 클래스 파일 12개)   (실측, 세 번 같음)
  클래스 파일만 읽기(ClassFile API)            로딩된 shop 클래스 11개 | Unused 로딩? false | Unused의 static 블록 실행? false
  비교: 전부 Class.forName(이름, false)      로딩된 shop 클래스 12개 | Unused 로딩? true  | Unused의 static 블록 실행? false
```

```java
// mini.Container.scan — 클래스 파일의 RuntimeVisibleAnnotations 속성만 읽어요(클래스를 JVM에 올리지 않음)
ClassModel cm = ClassFile.of().parse(Files.readAllBytes(p));
boolean hit = cm.findAttribute(Attributes.runtimeVisibleAnnotations()).map(a -> a.annotations().stream()
        .map(an -> an.className().stringValue())                       // 예: "Lmini/Annotations$Component;"
        .anyMatch(n -> n.equals("Lmini/Annotations$Component;") || n.equals("Lmini/Annotations$Configuration;")))
        .orElse(false);
if (hit) found.add(cm.thisClass().asInternalName().replace('/', '.'));
```

- **어디를 스캔하나.** `Boot.run(ShopApp.class)`는 시작 클래스의 **패키지**(`shop`)를 기준으로, `ClassLoader.getResources("shop")`가 돌려주는 **모든** 클래스 경로 폴더를 훑어요. Spring Boot의 `@SpringBootApplication`이 붙은 클래스의 패키지와 그 하위가 스캔 범위인 것과 같은 규칙이에요. 그래서 시작 클래스를 최상위 패키지에 두라고 하고, 다른 폴더에 있는 같은 패키지(③ C의 `extra/userds`)도 함께 잡혀요(Spring의 `classpath*:` 패턴). jar로 묶으면 jar를 zip 파일 시스템으로 열어 같은 방식으로 읽어요(26-04 ③이 jar로 돌려요). 이때 jar에 **폴더 항목**이 없으면 `getResources("shop")`가 아무것도 찾지 못해 스캔이 텅 비어요. Spring 문서도 패키지 스캔에는 폴더 항목이 있는 jar가 필요하다고 경고해요.
- **왜 로딩하지 않고 읽나.** 실측의 기본 방식은 클래스 파일 12개를 바이트로 읽어 애너테이션 속성만 확인했고, 그 결과 애너테이션 없는 `Unused`는 끝까지 **JVM에 로딩되지 않았어요**(`-Xlog:class+load`에 없음). 비교용으로 모든 클래스를 `Class.forName(이름, false)`로 확인하자 `Unused`도 로딩됐어요. 초기화(`static` 블록)는 `false` 덕에 둘 다 안 됐지만, 로딩만으로도 Metaspace를 쓰고, 그 클래스가 참조하는 **클래스 경로에 없는 타입**이 있으면 검증·링킹 중에 오류가 날 수 있어요(③ E에서 그 위험이 실제로 터져요). 큰 앱의 클래스는 수만 개이고 그중 빈은 일부라, Spring은 처음부터 이 방식이었어요.
- **Spring은 ASM에서 ClassFile API로.** Spring은 오랫동안 바이트코드 라이브러리 ASM의 경량 포크로 클래스 파일을 읽어 `AnnotationMetadata`를 만들었어요. Spring Framework 7.0은 Java 24 이상에서 JDK의 ClassFile API(JEP 484) 기반 `ClassFileMetadataReader`를 **자동으로** 써요. 실측의 미니 스캐너가 쓴 바로 그 API예요(19-07). Spring Boot 문서가 "`@ConditionalOnClass`의 `value`에 클래스 리터럴을 써도 된다, 애너테이션 메타데이터를 ASM으로 읽으니까"라고 설명하는 것도 같은 이유예요(⑤).
- **메타 애너테이션.** 실제 Spring은 `@Service`·`@Repository`·`@RestController`처럼 **`@Component`가 붙은 애너테이션**도 후보로 봐요. 그러려면 애너테이션 타입의 클래스 파일까지 따라 읽어야 해요. 미니 스캐너는 직접 붙은 애너테이션만 봐요(변형 과제 2).

**핵심 정리** — 스캔 = 시작 클래스 패키지의 모든 클래스 경로 폴더에서 클래스 파일의 애너테이션 속성만 읽기(실측: `Unused`는 로딩조차 안 됨, 전부 로딩하면 12개 모두). Spring은 ASM 포크로 해 오다가 7.0부터 Java 24+에서 ClassFile API로. 실제 Spring은 메타 애너테이션까지 따라가요.

## 3. 의존성 주입 — 리플렉션으로 생성자 부르기

```text
① 정상 시작 — 클래스 경로: framework + starter + fakedb(드라이버) + app                            (실측, 세 번 같음; 시간만 다름)
    [boot] 클래스 파일 12개 읽음, 후보 7개 | 빈 [defaultOrderService, emailNotifier, jdbcOrderRepository, priceConfig, requestTicket, runner, smsNotifier, dataSourceAutoConfiguration*, dataSource*, cacheAutoConfiguration*, cache*]
    [조건] DataSourceAutoConfiguration.dataSource() 등록 → DataSource
    [조건] CacheAutoConfiguration.cache() 등록 → SimpleCache
    [boot] 스캔 17.6 ms · 등록(클래스 로딩·조건) 104.3 ms · 생성(주입) 80.0 ms · 합계 243.5 ms
    [runner] 단가 1200, 할인 0% → place(kim, 2) = 2400
    [runner] 저장 1건 · Notifier 후보 2개 중 주입된 것 SmsNotifier
    [runner] 프로토타입 두 번 같은 객체? false | 싱글톤 두 번 같은 객체? true
④ 생성자 주입 순환 — Alpha(Beta) · Beta(Gamma) · Gamma(Alpha)를 추가하면
    [boot] 시작 실패: 순환 참조: alpha → beta → gamma → alpha
```

```java
// mini.Container.instance — 빈 하나 만들기(요약)
if (!d.prototype() && singletons.containsKey(d)) return singletons.get(d);       // 싱글톤이면 한 번만
if (creating.contains(d.name())) throw new BeanException("순환 참조: " + ...);   // 만드는 중인 빈을 또 요구
creating.push(d.name());
Constructor<?> ctor = d.type().getDeclaredConstructors()[0];
ctor.setAccessible(true);
Object obj = ctor.newInstance(args(ctor.getParameters()));    // 매개변수마다: @Value면 설정 값, 아니면 타입으로 빈을 찾아 재귀
obj = maybeProxy(d, obj);                                     // @Transactional이 있으면 프록시로 감싸기(4절)
```

- **빈 정의 → 객체.** 스캔한 클래스마다 "이름(클래스 이름 첫 글자 소문자), 타입, 범위(싱글톤·프로토타입), `@Primary` 여부"를 담은 **빈 정의**를 먼저 등록하고, 그다음 싱글톤을 미리 만들어요. 생성자는 `getDeclaredConstructors()`로 찾아 `newInstance`로 불러요(19-02). 매개변수 타입마다 그 타입에 **대입 가능한** 빈을 찾아 먼저 만들고(재귀), 그 객체를 인자로 넘겨요. 실측에서 `Runner(OrderService, OrderRepository, PriceConfig, Notifier)`가 이렇게 채워졌어요. Spring도 생성자가 하나면 `@Autowired` 없이 그 생성자를 써요(4.3부터).
- **후보가 여럿이면.** `Notifier`를 구현한 빈이 `EmailNotifier`·`SmsNotifier` 둘이라, `@Primary`가 붙은 `SmsNotifier`가 주입됐어요. `@Primary`가 없거나 둘 다 붙으면 미니 컨테이너는 `후보가 2개`로 멈춰요. Spring은 여기서 한 번 더 **매개변수 이름**과 빈 이름이 같은지 보고(그래서 `-parameters` 컴파일 옵션이 중요해요), `@Qualifier`로 직접 고르게도 해요. 안 되면 `NoUniqueBeanDefinitionException`이에요.
- **범위.** 싱글톤은 컨테이너당 하나라 두 번 꺼내도 같은 객체(`true`), `@Prototype`은 꺼낼 때마다 새 객체(`false`)였어요. 그래서 싱글톤 빈은 26-02의 서블릿처럼 **모든 요청 스레드가 공유**해요. 필드에 요청별 상태를 두면 안 되는 이유가 같아요.
- **설정 값.** `PriceConfig(@Value("${shop.unit-price:1000}") int unitPrice, …)`는 `application.properties`의 `shop.unit-price=1200`을 받아 정수로 바꿔 넣었어요. 시스템 속성(`-D`)이 파일보다 우선이에요(③ D). Spring Boot도 명령줄 인자 > 시스템 속성 > 환경 변수 > `application.properties` 순으로 같은 키를 덮어써요.
- **순환은 만들기 전에 알아요.** "만드는 중" 목록에 이미 있는 빈을 또 요구하면 순환이에요. 실측은 `alpha → beta → gamma → alpha`를 그대로 보여 주고 멈췄어요. **생성자 주입**의 순환은 어떤 컨테이너도 풀 수 없어요(서로 상대가 먼저 있어야 생성 가능). Spring은 필드·세터 주입의 순환은 "덜 만든 객체를 먼저 내주는" 방식으로 풀 수 있었지만, Spring Boot 2.6(2021)부터 기본으로 금지해요(`spring.main.allow-circular-references=false`). 순환은 설계 냄새로 보고 고치라는 뜻이에요(25-09).

**핵심 정리** — 빈 정의 등록 → 싱글톤 미리 생성, 생성자는 리플렉션으로 부르고 매개변수 타입으로 빈을 찾아 재귀(실측 `Runner`). 후보가 여럿이면 `@Primary`(실측 `SmsNotifier`)·이름·`@Qualifier`. 싱글톤은 공유, 프로토타입은 매번 새로(실측 true/false). 생성자 순환은 즉시 실패(실측), Boot 2.6+는 필드 순환도 기본 금지.

## 4. AOP — 프록시가 끼어드는 자리

```text
① 정상 시작(이어서) — @Transactional이 붙은 DefaultOrderService                                     (실측, 세 번 같음)
    [runner] 주입된 OrderService: 프록시? true (jdk.proxy2.$Proxy12)
    [runner] place(lee, 0) → IllegalArgumentException
    [runner] importAll(" ") → IOException
    [runner] 트랜잭션 로그 [BEGIN defaultOrderService.place, COMMIT defaultOrderService.place, BEGIN defaultOrderService.place, ROLLBACK defaultOrderService.place (IllegalArgumentException), BEGIN defaultOrderService.importAll, COMMIT(체크 예외) defaultOrderService.importAll (IOException)]
    [runner] 밖에서 audit 호출 뒤 로그 끝 두 줄 [BEGIN defaultOrderService.audit, COMMIT defaultOrderService.audit]
    [runner] getBean(DefaultOrderService.class) → ClassCastException
```

```java
// mini.Container.maybeProxy — 인터페이스로 JDK 동적 프록시를 만들어 @Transactional 메서드 앞뒤에 끼어들기(요약)
InvocationHandler h = (proxy, m, a) -> {
    Method impl = target.getClass().getMethod(m.getName(), m.getParameterTypes());
    if (!impl.isAnnotationPresent(Transactional.class)) return invoke(m, target, a);
    txLog.add("BEGIN " + ...);
    try { Object r = invoke(m, target, a); txLog.add("COMMIT " + ...); return r; }
    catch (Throwable e) {                                  // Spring 기본: 언체크(RuntimeException·Error)는 롤백, 체크 예외는 커밋
        txLog.add((e instanceof RuntimeException || e instanceof Error ? "ROLLBACK " : "COMMIT(체크 예외) ") + ...);
        throw e;
    }
};
return Proxy.newProxyInstance(cl, target.getClass().getInterfaces(), h);
```

- **주입되는 건 진짜 객체가 아니에요.** `Runner`가 받은 `OrderService`는 `jdk.proxy2.$Proxy12`라는 **런타임에 만들어진 클래스**의 객체였어요(19-05). 이 프록시가 `place()` 호출을 받아 "BEGIN → 진짜 `DefaultOrderService.place()` → COMMIT/ROLLBACK"을 해요. 번호가 12인 건 그 전에 프록시 클래스가 이미 여러 개 만들어졌기 때문이에요. 리플렉션이 돌려주는 **애너테이션 객체 자체가 동적 프록시**라서, 컨테이너가 읽은 애너테이션 종류마다 프록시 클래스가 생겨요(퀴즈 2).
- **자기 호출은 지나쳐요.** `place()` 안의 `this.audit(...)`도 `@Transactional`인데 로그에 없어요. `this`는 프록시가 아니라 **진짜 객체**라서, 호출이 프록시를 거치지 않기 때문이에요. 바깥에서 `orders.audit()`을 부르자 그제야 `BEGIN audit`이 찍혔어요. Spring에서도 똑같이, 같은 클래스 안에서 부른 `@Transactional`·`@Async`·`@Cacheable` 메서드는 적용되지 않아요. 해결은 메서드를 **다른 빈으로 옮기는 것**이 정석이에요.
- **롤백 규칙.** 런타임 예외(`IllegalArgumentException`)는 ROLLBACK, 체크 예외(`IOException`)는 COMMIT이었어요. 이건 Spring의 기본 규칙(EJB에서 이어진 관례: 체크 예외는 "업무상 예상된 결과")을 그대로 흉내 낸 거예요. 체크 예외에도 롤백하려면 `@Transactional(rollbackFor = Exception.class)`를 쓰거나, Spring 6.2부터는 `@EnableTransactionManagement(rollbackOn = RollbackOn.ALL_EXCEPTIONS)`로 전체 기본값을 바꿀 수 있어요(🔥).
- **JDK 프록시는 인터페이스만.** `Proxy.newProxyInstance`는 인터페이스를 구현한 클래스만 만들어요. 그래서 `getBean(DefaultOrderService.class)`는 `ClassCastException`이었어요(프록시는 `OrderService`지 `DefaultOrderService`가 아님). Spring은 이 문제 때문에 **CGLIB**(바이트코드로 대상 클래스의 **하위 클래스**를 만드는 라이브러리, Spring 안에 재포장)을 함께 쓰고, Spring Boot 2.0부터는 인터페이스가 있어도 기본으로 CGLIB 프록시를 만들어요. 하위 클래스라서 `final` 클래스·`final` 메서드·`private` 메서드에는 끼어들 수 없어요.
- **트랜잭션의 실체는 ThreadLocal.** 실측은 로그만 남겼지만, 진짜 `TransactionInterceptor`는 BEGIN 자리에서 커넥션을 빌려 `setAutoCommit(false)`를 하고, 그 커넥션을 `TransactionSynchronizationManager`의 **ThreadLocal**에 걸어 둬요. 같은 스레드의 리포지토리 코드가 그 커넥션을 꺼내 쓰니 여러 쿼리가 한 트랜잭션이 돼요(23-04). 그래서 트랜잭션 안에서 다른 스레드(`@Async`, `CompletableFuture`)로 넘긴 일은 **그 트랜잭션 밖**이에요(26-02 ③).

**핵심 정리** — 주입되는 건 프록시(실측 `$Proxy12`), 프록시가 호출 앞뒤에 끼어들어 BEGIN·COMMIT·ROLLBACK. `this` 호출은 프록시를 안 거침(실측 audit 누락). 기본 롤백은 언체크만, 체크 예외는 커밋(실측) → `rollbackFor` 또는 6.2+ `RollbackOn.ALL_EXCEPTIONS`. JDK 프록시는 인터페이스만(실측 `ClassCastException`) → Spring Boot는 CGLIB 하위 클래스가 기본. 트랜잭션은 ThreadLocal에 걸린 커넥션.

## 5. 자동 설정 — 조건 + 목록 파일

```text
③ 자동 설정 — 같은 앱, 클래스 경로와 설정만 바꿔요                                                   (실측, 세 번 같음)
  [B] 드라이버(fakedb)를 빼면
    [조건] DataSourceAutoConfiguration 건너뜀: @ConditionalOnClass(fakedb.Driver) 클래스 경로에 없음
    [조건] CacheAutoConfiguration.cache() 등록 → SimpleCache
    [boot] 시작 실패: 빈 없음: javax.sql.DataSource (만드는 중: defaultOrderService → jdbcOrderRepository)
  [C] 사용자가 DataSource를 직접 정의하면(extra/userds 추가)
    [조건] DataSourceAutoConfiguration.dataSource() 건너뜀: @ConditionalOnMissingBean(DataSource) 이미 있음: dataSource(스캔)
    [runner] DataSource = SimpleDataSource[user:custom, my.Driver] | 캐시 빈 있음? true
  [D] application.properties는 mini.cache.enabled=true인데 -Dmini.cache.enabled=false로 실행하면
    [조건] CacheAutoConfiguration 건너뜀: @ConditionalOnProperty(mini.cache.enabled=true) 현재 값 false
    [runner] DataSource = SimpleDataSource[fakedb:mem:default, fakedb.Driver] | 캐시 빈 있음? false
  [E] 조건을 메서드에만 단 스타터(badstarter)를 넣고 드라이버를 빼면
    [boot] 시작 실패: java.lang.NoClassDefFoundError: fakedb/Driver
```

```java
@Configuration
@ConditionalOnClass("fakedb.Driver")                       // ① 드라이버가 클래스 경로에 있을 때만(클래스 단위 조건)
public class DataSourceAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean(DataSource.class)            // ② 사용자가 DataSource를 안 만들었을 때만
    public DataSource dataSource(@Value("${mini.datasource.url:fakedb:mem:default}") String url) {
        return new SimpleDataSource(url, "fakedb.Driver");  // 드라이버는 '이름'으로만 알아요
    }
}
// starter/META-INF/mini/auto-config.imports  →  mini.autoconfig.DataSourceAutoConfiguration (한 줄에 하나)
```

- **목록 파일로 찾아요.** 자동 설정 클래스는 스캔 대상(앱 패키지)이 아니에요. 스타터 jar 안의 `META-INF/mini/auto-config.imports` 파일을 `ClassLoader.getResources()`로 **모든 jar에서** 모아 한 줄씩 읽어요. `ServiceLoader`의 `META-INF/services`와 같은 발상이에요(19-09). Spring Boot는 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`라는 이름을 써요(2.7부터, 그 전엔 `spring.factories`). 그래서 **의존성을 추가하기만 해도** 기능이 켜지는 거예요.
- **사용자 빈이 먼저, 자동 설정은 나중.** 미니 컨테이너는 스캔한 사용자 빈을 모두 등록한 **뒤에** 자동 설정을 평가해요. 그래서 [C]에서 사용자가 만든 `dataSource`가 이미 있어 자동 설정이 물러났어요(back off). Spring Boot 문서도 `@ConditionalOnMissingBean`은 "사용자 빈 정의가 모두 추가된 뒤에 로드되는" 자동 설정에서만 쓰라고 권해요. 순서가 바뀌면 조건이 "지금까지 처리한 것"만 보고 엉뚱한 판단을 해요.
- **조건은 세 종류를 실측했어요.** 클래스 경로 조건([B]: 드라이버 jar가 없으면 DataSource 자동 설정 전체를 건너뜀), 빈 조건([C]), 속성 조건([D]: `-D`로 `false`를 주자 파일의 `true`를 이기고 캐시 설정을 건너뜀). 실측의 `[조건]` 줄은 Spring Boot의 **조건 평가 보고서**(`--debug`로 켜는 `CONDITIONS EVALUATION REPORT`)와 같은 역할이에요. "왜 이 빈이 없지?"는 이 보고서부터 봐요.
- **실패 메시지에 경로를 담아요.** [B]는 드라이버가 없어 DataSource가 안 만들어졌고, 그걸 필요로 하는 `jdbcOrderRepository`를 만들던 중에, 그것을 필요로 하는 `defaultOrderService`를 만들던 중이었다는 사슬을 보여 줬어요. Spring Boot의 실패 분석기도 "어느 생성자의 몇 번째 매개변수가 어떤 타입의 빈을 요구했는데 없었다"를 보여 줘요.
- **조건은 클래스에 달아야 하는 이유.** [E]의 잘못된 스타터는 조건을 `@Bean` **메서드에만** 달고 반환 타입을 `fakedb.Driver`로 썼어요. 드라이버가 없을 때, 조건을 확인하려고 `getDeclaredMethods()`를 부르는 순간 JVM이 메서드 서명의 타입을 해석하다 `NoClassDefFoundError`가 났어요. 조건을 볼 기회조차 없었던 거예요. Spring Boot 문서도 똑같은 경고를 해요. 클래스 단위 조건은 애너테이션 메타데이터를 클래스 파일에서 읽으니 안전하지만, `@Bean` 메서드는 그 전에 JVM이 반환 타입을 로딩해 버리므로, 없을 수도 있는 타입은 **별도의 중첩 `@Configuration` 클래스**에 클래스 단위 조건과 함께 두라고 해요.

**핵심 정리** — 자동 설정 = 스타터 jar의 목록 파일(`AutoConfiguration.imports`) + 조건. 사용자 빈 뒤에 평가해 `@ConditionalOnMissingBean`으로 물러남(실측 C). 클래스 경로(B)·빈(C)·속성(D) 조건, 실패 시 조건 보고서와 의존 사슬. 없을 수도 있는 타입은 클래스 단위 조건 뒤에(실측 E의 `NoClassDefFoundError`).

## 6. 시작 비용 — 실행 중에 하는 일의 값

```text
⑤ 규모 — 클래스 N개(절반은 @Component 빈, 절반은 애너테이션 없는 DTO), 모드마다 3번 중 최솟값          (실측, 세 번 범위)
  N= 200 클래스 파일 읽기              스캔   40.2 ms · 등록   42.6 ms · 생성   25.8 ms · 컨테이너 합계  134.1 ms | 프로세스   187 ms
  N= 200 전부 로딩해서 확인             스캔   81.3 ms · 등록    4.1 ms · 생성   25.7 ms · 컨테이너 합계  141.4 ms | 프로세스   192 ms
  N=2000 클래스 파일 읽기              스캔  150.1 ms · 등록  183.3 ms · 생성  124.2 ms · 컨테이너 합계  517.3 ms | 프로세스   582 ms
  N=2000 전부 로딩해서 확인             스캔  282.4 ms · 등록    7.6 ms · 생성  133.0 ms · 컨테이너 합계  463.4 ms | 프로세스   525 ms
```

- **어디서 시간이 드나.** 클래스 2000개(빈 1000개)에서 미니 컨테이너는 약 0.45\~0.52초를 썼어요(세 번 범위). 파일 읽기 방식은 스캔(137\~150ms) 뒤 **등록 단계에서** 빈 1000개를 로딩하며(146\~183ms) 시간을 쓰고, 전부 로딩 방식은 스캔 단계에서 2000개를 다 로딩했어요(277\~303ms). 이 규모에서 **합계는 비슷**했어요(455\~517ms vs 457\~467ms). ClassFile API로 파싱하는 비용이 로딩하지 않아 아낀 시간과 비슷했기 때문이에요.
- **그럼 왜 파일을 읽나.** 이득은 속도보다 **안전과 메모리**예요. 후보가 아닌 DTO 1000개는 JVM에 올라가지 않았고(Metaspace 절약), 없을 수도 있는 타입을 참조하는 클래스도 건드리지 않아요(③ E). 실제 Spring은 읽은 메타데이터를 캐시하고, 클래스 경로 인덱스 같은 최적화도 해 왔어요.
- **실행 중 리플렉션의 값.** 스캔·조건 평가·생성자 찾기·프록시 클래스 생성은 모두 **시작할 때마다** 다시 하는 일이에요. 클래스와 빈이 많을수록 늘고, JIT이 데워지기 전의 인터프리터에서 돌아요(17-01). Spring AOT(Spring Framework 6)는 이 일의 상당 부분을 **빌드할 때** 해서 "빈 정의를 만드는 자바 코드"를 생성하고, JDK의 AOT 캐시(JEP 483·514)는 그 클래스들을 로딩·링킹된 상태로 저장해요. Quarkus·Micronaut는 처음부터 빌드 시점 주입을 택했어요(26-01). 다음 노트에서 이 선택지를 비교해요.

**핵심 정리** — 실행 중 스캔·리플렉션·프록시는 시작마다 반복되는 비용(실측 빈 1000개에 약 0.5초). 파일 읽기의 이득은 속도보다 로딩하지 않는 안전·메모리(실측 합계 비슷, DTO 미로딩). Spring AOT·AOT 캐시·빌드 시점 DI가 이 비용을 줄여요(26-04).

> [!example]- 🔮 예측해 보기: 필드 주입을 쓰는 서비스예요. 앱을 시작하면 어떻게 될까요? (클릭해서 정답 확인)
> ```java
> @Service
> public class PriceService {
>     @Autowired private PriceRepository repository;
>     private final Map<String, Integer> cache;
>
>     public PriceService() {
>         this.cache = repository.loadAll();     // 시작할 때 미리 읽어 두기
>     }
> }
> ```
> **정답**: 생성자 안에서 `NullPointerException`이 나고, 빈 생성이 실패해 앱이 시작되지 않아요. 컨테이너는 먼저 **생성자로 객체를 만들고**, 그 **다음에** 리플렉션으로 `@Autowired` 필드에 값을 넣어요(`Field.set`, 19-02). 생성자가 도는 동안 `repository`는 아직 `null`이에요. 해결은 ① **생성자 주입**: `PriceService(PriceRepository repository)`로 받아 그 자리에서 쓰기(필드를 `final`로 둘 수 있고, 테스트에서 `new`로 만들기도 쉬워요), ② 꼭 필드 주입이면 `@PostConstruct` 메서드에서 초기화(주입이 끝난 뒤 호출돼요).
> **흔한 오해**: "`@Autowired`가 붙으면 객체가 생길 때부터 값이 있다" — 리플렉션으로 넣는 것도 결국 **평범한 자바 순서**를 따라요. 생성자 → 필드 주입 → 초기화 콜백 → (필요하면) 프록시로 감싸기.
> **더 생각해 보기**: 생성자 주입은 필드 주입보다 순환 참조를 **더 빨리** 드러내요. 왜일까요?(3절 ④)

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. Spring = 클래스 파일 읽기 + 리플렉션 + 애너테이션 + 프록시 + 클래스 경로 자원·조건의 조합
> 2. 스캔은 클래스 파일의 애너테이션만 읽음(실측 `Unused` 미로딩), Spring 7.0은 Java 24+에서 ClassFile API
> 3. DI: 빈 정의 등록 → 생성자 리플렉션 호출, 타입으로 찾고 `@Primary`·이름·`@Qualifier`로 고름(실측)
> 4. 싱글톤은 모든 스레드가 공유, 생성자 순환은 즉시 실패(실측), Boot 2.6+는 필드 순환도 금지
> 5. AOP는 프록시(실측 `$Proxy12`): `this` 호출은 안 가로챔, 체크 예외는 기본 커밋(실측), JDK 프록시는 인터페이스만 → CGLIB 기본
> 6. 자동 설정 = `AutoConfiguration.imports` + 조건, 사용자 빈 뒤 평가로 물러남(실측 B·C·D), 없을 수도 있는 타입은 클래스 단위 조건 뒤에(실측 E)
> 7. 실행 중 리플렉션은 시작 비용(실측 빈 1000개 약 0.5초) → Spring AOT·AOT 캐시·빌드 시점 DI

## 8. ✅ 스스로 설명해 보기

- [ ] 컴포넌트 스캔이 클래스를 로딩하지 않고 후보를 찾는 방법과 그 이유를 설명할 수 있다
- [ ] 생성자 주입 과정(빈 정의 → 생성자 호출 → 매개변수 해결)과 후보가 여럿일 때의 규칙을 말할 수 있다
- [ ] `@Transactional`이 자기 호출에서 동작하지 않는 이유를 프록시로 설명할 수 있다
- [ ] Spring의 기본 롤백 규칙과 바꾸는 방법을 말할 수 있다
- [ ] 자동 설정이 켜지고 물러나는 조건과, 조건을 클래스 단위로 다는 이유를 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. 컴포넌트 스캔은 클래스 파일을 읽어 애너테이션을 확인하므로, 후보가 아닌 클래스는 로딩하지 않을 수 있다
> B. JDK 동적 프록시는 대상 클래스를 상속해서 만들기 때문에 구현 클래스 타입으로도 꺼낼 수 있다
> C. 같은 객체 안에서 `this.audit()`을 부르면 `audit`에 붙은 `@Transactional`이 적용되지 않는다
> D. Spring의 기본 설정에서 `@Transactional` 메서드가 체크 예외를 던지면 롤백된다
> E. 자동 설정은 사용자 빈 정의가 등록된 뒤 평가되어, `@ConditionalOnMissingBean`으로 물러날 수 있다
> **정답**: A, C, E
> **해설**: B — JDK 프록시는 **인터페이스**를 구현할 뿐이라 구현 클래스로 형 변환하면 `ClassCastException`(실측). 클래스를 상속하는 건 CGLIB이에요. D — 기본은 런타임 예외와 `Error`만 롤백, 체크 예외는 커밋(실측 `COMMIT(체크 예외)`).

> [!example]- 🧩 퀴즈 2: JDK 25에서 `java Quiz.java`로 실행해요. 출력 세 줄은? (클릭해서 정답 확인)
> ```java
> import java.lang.annotation.Retention;
> import java.lang.annotation.RetentionPolicy;
> import java.lang.reflect.Proxy;
>
> public class Quiz {
>     interface Greeter { String outer(); String inner(); }
>
>     static class Impl implements Greeter {
>         public String outer() { return "o" + this.inner(); }
>         public String inner() { return "i"; }
>     }
>
>     @Retention(RetentionPolicy.CLASS) @interface Kept { }
>     @Retention(RetentionPolicy.RUNTIME) @interface Seen { }
>     @Kept @Seen static class Target { }
>
>     static int inits;
>     static class Lazy { static { inits++; } }
>
>     public static void main(String[] args) throws Exception {
>         int[] calls = {0};
>         Impl impl = new Impl();
>         Greeter g = (Greeter) Proxy.newProxyInstance(Quiz.class.getClassLoader(), new Class<?>[] {Greeter.class},
>                 (p, m, a) -> { calls[0]++; return m.invoke(impl, a); });
>         String r = g.outer();
>         System.out.println(r + " " + calls[0] + " " + (g instanceof Impl));
>
>         System.out.println(Target.class.isAnnotationPresent(Kept.class) + " " + Target.class.isAnnotationPresent(Seen.class)
>                 + " " + Proxy.isProxyClass(Target.class.getAnnotation(Seen.class).getClass()));
>
>         Class.forName("Quiz$Lazy", false, Quiz.class.getClassLoader());
>         int before = inits;
>         Class.forName("Quiz$Lazy");
>         System.out.println(before + " " + inits);
>     }
> }
> ```
> **정답**:
> ```text
> oi 1 false
> false true true
> 0 1
> ```
> **해설**: ① 프록시를 거친 호출은 `outer` **한 번**이에요. `outer` 안의 `this.inner()`는 진짜 `Impl` 객체에서 바로 불려 핸들러를 지나지 않아요(4절의 자기 호출과 같은 원리). 프록시는 `Greeter`만 구현했으니 `Impl`의 인스턴스가 아니에요(`false`). ② `RetentionPolicy.CLASS` 애너테이션은 클래스 파일에는 남지만 **리플렉션에는 보이지 않아요**(19-03). 그래서 스캔 대상 애너테이션은 `RUNTIME`이어야 해요(ClassFile API로 직접 읽는다면 `RuntimeInvisibleAnnotations` 속성에서 볼 수는 있어요). 그리고 리플렉션이 돌려주는 애너테이션 객체는 JDK가 만든 **동적 프록시**예요(`true`). ③ `Class.forName(이름, false, 로더)`는 로딩만 하고 초기화하지 않아 `static` 블록이 돌지 않았고(`0`), 인자 하나짜리 `Class.forName`은 초기화까지 해요(`1`, 15-08). 기본 세 번과 Serial·Parallel·ZGC·`-Xint`, JDK 21에서도 같았어요.

> [!success] ➡️ 다음 노트
> [[26-04_Spring_Boot와_최신_JVM_기능|26-04 Spring Boot와 최신 JVM 기능]] — 요청 처리를 가상 스레드에 맡기는 설정, 이 노트의 미니 컨테이너를 AOT 캐시로 다시 재 보기, 네이티브 이미지와 CRaC가 시작 시간을 줄이는 방식과 그 대가를 비교해요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(실제 Spring의 시작 순서, `@Configuration` 프록시, CGLIB, 트랜잭션 동기화, 순환 참조와 초기 참조) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/26-03/` (`SpringLab.java` — `framework`·`fakedb`·`starter`·`badstarter`·`app`·`extra`를 `work/`에 따로 컴파일하고 자식 JVM으로 ① 정상 시작, ② 스캔 방식 비교(`-Xlog:class+load`), ③ 자동 설정 B~E, ④ 순환, ⑤ 클래스 200·2000개 규모 측정; 만든 파일은 끝나면 지워요 / 퀴즈 확인 `quiz/Quiz.java`).

미니 컨테이너의 애너테이션 이름은 비교하기 쉽게 Spring을 흉내 냈어요. **진짜 Spring Boot 4.2.1**로 같은 질문을 던진 실험은 `real/`에 있어요(`SpringLab.java` ⑥~⑩, 메이븐 필요).
> [!todo] 🛠️ 실습
> ```bash
> cd _examples/26-03
> java -Dstdout.encoding=UTF-8 SpringLab.java
> java quiz/Quiz.java
> cd real && mvn -q compile exec:exec      # 진짜 Spring Boot
> ```
> **변형 과제**
> 1. `app/shop/EmailNotifier.java`에도 `@Primary`를 붙이고 ①을 다시 돌려 보세요. 어떤 메시지로 멈추나요? 그다음 `Runner`의 매개변수 이름을 보고 고르는 규칙(`-parameters`로 컴파일하고 `Parameter.getName()` 사용)을 `Container.find`에 추가해 보세요.
> 2. `mini.Annotations`에 `@Component`가 붙은 `@Service` 애너테이션을 만들고, 스캐너가 애너테이션 타입의 클래스 파일까지 읽어 **메타 애너테이션**을 인식하게 고쳐 보세요.
> 3. `DefaultOrderService`가 `OrderService`를 구현하지 않게 바꾸면 미니 컨테이너는 프록시를 만들지 못해요. 트랜잭션 로그가 어떻게 되는지 확인하고, Spring이 왜 CGLIB(하위 클래스 생성)을 필요로 했는지 설명해 보세요. ClassFile API로 하위 클래스를 직접 만들어 볼 수도 있어요(19-07).

#### 진짜 Spring Boot로 다시

같은 쇼핑 앱을 Spring Boot 4.2.1(Spring Framework 7.1.1) + H2로 만들어, 미니 컨테이너가 진짜를 얼마나 닮았는지 확인했어요.

```text
⑥ 프록시와 트랜잭션 — 스프링 부트 4.2.1, 스프링 프레임워크 7.1.1
  proxy-target-class=true(기본) → shop.DefaultOrderService$$SpringCGLIB$$0, 상위 클래스 DefaultOrderService
      getBean(DefaultOrderService.class) → 성공
      place(kim, 2)        → 2400 | [BEGIN place, COMMIT] | 늘어난 주문 1행
      place(lee, 0)        → IllegalArgumentException | [BEGIN place, ROLLBACK] | 늘어난 주문 0행
      importAll(" ")       → IOException | [BEGIN importAll, COMMIT] | 늘어난 주문 1행
      importStrict(" ")    → IOException | [BEGIN importStrict, ROLLBACK] | 늘어난 주문 0행
      밖에서 audit("x")    → null | [BEGIN audit, COMMIT] | 늘어난 주문 0행
      주입된 Notifier → SmsNotifier
  proxy-target-class=false → shop.$Proxy55, 상위 클래스 Proxy
      getBean(DefaultOrderService.class) → NoSuchBeanDefinitionException
```

- **기본은 CGLIB 하위 클래스예요.** 미니 컨테이너의 `$Proxy12`와 달리 `DefaultOrderService$$SpringCGLIB$$0`이고, 구현 클래스로 `getBean`해도 성공해요. `proxy-target-class=false`로 JDK 프록시를 쓰게 하자 미니 컨테이너와 같은 실패가 났어요.
- **체크 예외는 진짜로 커밋돼요.** `importAll`은 예외를 던졌는데 주문이 **1행 남았어요**. `rollbackFor`를 단 `importStrict`는 0행이에요. 로그가 아니라 DB 행 수로 본 결과예요.
- **자기 호출도 똑같아요.** `place` 안에서 부른 `audit`은 로그에 없고, 밖에서 부르면 나와요.

```text
⑦ 컴포넌트 스캔 — 무엇으로 읽고, 무엇을 로딩하나
  이 JDK에서 스프링이 고른 읽기 도구 → ClassFileMetadataReaderFactory
  로딩된 클래스 5659개, 그중 shop 패키지 10개 | Unused 로딩? false

⑧ 자동 설정 — 클래스 경로와 내 빈에 따라 물러나기
  H2가 있음           → DataSource 빈 [dataSource] HikariDataSource | 조건을 통과한 항목 38개 / 살펴본 항목 70개
      EmbeddedDatabaseConfiguration 물러남: EmbeddedDataSource found supported pooled data source
  내 DataSource 빈 추가 → DataSource 빈 [myDataSource] JdbcDataSource | 조건을 통과한 항목 36개 / 살펴본 항목 69개
      EmbeddedDatabaseConfiguration 물러남: EmbeddedDataSource found supported pooled data source
      PooledDataSourceConfiguration 물러남: @ConditionalOnMissingBean (types: javax.sql.DataSource,javax.sql.XADataSource; SearchStrategy: all) found beans of type 'javax.sql.DataSource' myDataSource
  H2 jar를 빼면       → 실패 DataSourceBeanCreationException: Failed to determine a suitable driver class (만들던 순서 defaultOrderService → jdbcOrderRepository → jdbcTemplate → dataSourceScriptDatabaseInitializer → dataSource)
```

- **⑦ JDK 25에서는 ClassFile API로 읽어요.** 본편에서 말한 대로 Spring이 `ClassFileMetadataReaderFactory`를 골랐고, `Unused`는 로딩되지 않았어요.
- **⑧ 물러나는 이유가 적혀 있어요.** 조건 평가 보고서에서 뽑은 줄이에요. 내 `DataSource`가 있으면 `@ConditionalOnMissingBean`이 **어떤 빈을 찾았는지**까지 알려 줘요. H2를 빼면 실무에서 자주 보는 `Failed to determine a suitable driver class`가 나요.

```text
⑨ 시작 실패 — 스프링이 말해 주는 것
  생성자 순환                → BeanCurrentlyInCreationException: Error creating bean with name 'extras.Alpha': Requested bean is currently in creation: Is there an unresolvable circular reference or an asynchronous initialization dependency? (만들던 순서 extras.Alpha → extras.Beta → extras.Gamma → extras.Alpha)
  필드 순환(부트 기본)       → BeanCurrentlyInCreationException: Error creating bean with name 'extras.FieldCycleA': Requested bean is currently in creation: Is there an unresolvable circular reference or an asynchronous initialization dependency? (만들던 순서 extras.FieldCycleA → extras.FieldCycleB → extras.FieldCycleA)
  필드 순환 + allow-circular-references=true → 시작 성공
  생성자에서 @Autowired 필드 쓰기 → NullPointerException: Cannot invoke "javax.sql.DataSource.toString()" because "this.dataSource" is null (만들던 순서 extras.EarlyUser)

⑩ @Configuration의 @Bean 메서드를 자바 코드에서 두 번 더 부르면
  proxyBeanMethods=true(기본) → 설정 클래스 Extras$Full$$SpringCGLIB$$0, part()가 실제로 만든 횟수 1
  proxyBeanMethods=false      → 설정 클래스 Lite, part()가 실제로 만든 횟수 3
```

- **⑨ 순환 참조는 필드 주입이어도 막혀요.** Boot는 2.6부터 기본으로 막고, 스위치를 켜야 통과해요. 마지막 줄은 흔한 함정이에요. **생성자가 도는 동안에는 `@Autowired` 필드가 아직 `null`** 이에요. 생성자 주입을 쓰면 생기지 않아요.
- **⑩ `@Configuration`도 프록시예요.** 기본값이면 `@Bean` 메서드를 몇 번 불러도 같은 객체 하나예요. `proxyBeanMethods=false`면 평범한 메서드라 부를 때마다 새로 만들어요. 그래서 이때는 다른 빈을 메서드 호출이 아니라 **매개변수**로 받아요.

### 🔬 내부 동작

#### 실제 Spring의 시작 순서

`SpringApplication.run()`은 환경(속성 소스들)을 준비하고 `ApplicationContext`를 만든 뒤 `refresh()`를 불러요. `refresh()`의 큰 줄기는 이래요. ① 시작 클래스에서 출발해 `ConfigurationClassPostProcessor`(가장 중요한 `BeanFactoryPostProcessor`)가 `@ComponentScan`·`@Import`·`@Bean`을 처리해 **빈 정의**를 등록해요. 자동 설정은 `AutoConfigurationImportSelector`가 `DeferredImportSelector`로 **사용자 설정을 모두 처리한 뒤** 목록 파일을 읽어 들여요(미니 컨테이너의 "사용자 빈 다음 자동 설정"과 같은 순서). ② `BeanPostProcessor`들을 먼저 만들어 등록해요. ③ 지연 초기화가 아닌 싱글톤을 모두 만들어요. 이때 `AutowiredAnnotationBeanPostProcessor`가 `@Autowired`·`@Value`를 채우고, 초기화 콜백(`@PostConstruct`, `afterPropertiesSet`) 뒤에 자동 프록시 생성기(`AbstractAutoProxyCreator` 계열)가 필요한 빈을 프록시로 바꿔요. ④ 이벤트를 발행하고 내장 톰캣을 시작해요. Spring의 AOT 캐시 문서가 훈련 실행에 쓰라는 `-Dspring.context.exit=onRefresh`는 ③까지 마친 시점(모든 싱글톤 생성, 아직 생명주기 시작 전)에 종료하라는 뜻이에요.

#### `@Configuration` 클래스도 프록시예요

`@Configuration` 클래스 안에서 `dataSource()`를 두 번 부르면 평범한 자바에선 객체가 두 개 생겨요. 미니 컨테이너도 그래요. Spring은 기본(`proxyBeanMethods = true`)으로 설정 클래스를 **CGLIB 하위 클래스**로 바꿔 `@Bean` 메서드 호출을 가로채고, 이미 만든 싱글톤을 돌려줘요. 이 프록시는 시작 비용이 들어서, Spring Boot의 자동 설정(`@AutoConfiguration`)은 `proxyBeanMethods = false`로 끄고, 빈끼리는 메서드 호출 대신 `@Bean` 메서드의 **매개변수**로 받아요(실측의 `dataSource(@Value … url)`처럼).

#### CGLIB 하위 클래스 프록시

CGLIB은 대상 클래스를 상속한 클래스의 바이트코드를 실행 중에 만들어 각 메서드를 덮어써요(19-07). 그래서 `final` 클래스·메서드는 덮어쓸 수 없고, `private` 메서드는 하위 클래스에서 보이지 않아 가로챌 수 없어요. 생성자를 두 번 부르지 않으려고 Objenesis로 생성자 없이 객체를 만들기도 해요. 만들어진 클래스 이름에는 `$$SpringCGLIB$$`가 붙어 스택 트레이스에서 알아볼 수 있어요. JDK 17 이후 강한 캡슐화 아래에서는 대상 클래스와 같은 패키지에 `MethodHandles.Lookup`으로 클래스를 정의하는 방식으로 동작해요(19-06).

#### 트랜잭션 동기화와 스레드

`@Transactional` 프록시의 `TransactionInterceptor`는 트랜잭션 관리자(`DataSourceTransactionManager`·`JpaTransactionManager`)에게 트랜잭션을 시작하게 하고, 관리자는 커넥션(또는 `EntityManager`)을 `TransactionSynchronizationManager`의 `ThreadLocal` 맵에 `DataSource`를 키로 묶어요. `JdbcTemplate`·JPA 리포지토리는 `DataSourceUtils.getConnection()`으로 **같은 스레드에 묶인 커넥션**을 꺼내 써요. 전파 속성 `REQUIRED`(기본)는 이미 묶인 트랜잭션이 있으면 참여하고, `REQUIRES_NEW`는 바깥 것을 잠시 떼어 두고 새로 시작해요. 모두 "같은 스레드"가 전제라, 다른 스레드로 넘긴 작업은 트랜잭션 밖이에요.

#### 순환 참조와 초기 참조

필드·세터 주입이라면 A를 생성자로 만든 직후, 아직 주입 전인 A를 "초기 참조"로 먼저 내주고 B를 만들어 A의 참조를 꽂을 수 있어요. Spring의 `DefaultSingletonBeanRegistry`는 이를 위해 완성된 싱글톤, 초기 싱글톤, 싱글톤 팩터리라는 세 단계 맵을 둬요(흔히 "3단계 캐시"). 초기 참조를 내줄 때 프록시가 필요하면 그 시점에 미리 프록시를 만들어요. 생성자 주입은 "만들기 전에 상대가 필요"해서 이 방법이 통하지 않고, `BeanCurrentlyInCreationException`으로 실패해요(실측 ④). Spring Boot 2.6부터는 필드 순환도 기본으로 실패시켜요.

### 🕰️ 버전별 변화

| 시기 | 변화 |
|---|---|
| Spring 1.0 (2004) | XML로 빈 정의, 세터 주입, 프록시 기반 AOP·선언적 트랜잭션 |
| Spring 2.5 (2007) | `@Autowired`, `@Component` 스캔 |
| Spring 3.0 (2009) | `@Configuration`·`@Bean` 자바 설정, `@Value` 표현식 |
| Spring 4.0 · 4.3 (2013 · 2016) | `@Conditional`(자동 설정의 바탕) · 생성자 하나면 `@Autowired` 생략 |
| Spring Boot 1.0 (2014) | 자동 설정(`spring.factories`), 스타터, 내장 톰캣 |
| Spring Boot 2.0 (2018) | AOP 프록시 기본이 CGLIB(`proxyTargetClass=true`) |
| Spring Boot 2.6 · 2.7 (2021 · 2022) | 순환 참조 기본 금지 · `AutoConfiguration.imports` 목록 파일 |
| Spring 6.0 · Boot 3.0 (2022) | Java 17 기준선, `jakarta`, Spring AOT·GraalVM 네이티브 지원, 자동 설정용 `spring.factories` 제거 |
| Spring 6.1 · Boot 3.2 (2023) | CRaC 지원, 가상 스레드 설정 |
| Spring 6.2 (2024) | `RollbackOn.ALL_EXCEPTIONS`로 롤백 기본값 전환 가능 |
| Spring 7.0 · Boot 4.0 (2025) | Java 24+에서 ClassFile API 기반 메타데이터 읽기, Jakarta EE 11, Boot 4.1(2026)은 Java 27까지 호환 |

### 🔁 다른 언어로 치면

- **C#/.NET**: ASP.NET Core에 DI 컨테이너가 **기본 내장**(`IServiceCollection`)이고, 스캔 대신 시작 코드에 `AddScoped<IOrderService, OrderService>()`처럼 등록해요. 생성자 주입이 기본이고, 범위(싱글톤·스코프·일시적)도 같은 개념이에요.
- **TypeScript(NestJS)**: 데코레이터와 `reflect-metadata`로 생성자 매개변수 타입을 런타임에 읽어 주입해요. Spring의 애너테이션 + 리플렉션과 거의 같은 구조예요.
- **Go·Kotlin(Android)**: Go의 Wire, 안드로이드의 Dagger·Hilt는 **컴파일할 때** 주입 코드를 생성해요. 리플렉션이 없어 시작이 빠르고 오류를 빌드에서 잡아요. Micronaut·Quarkus가 자바에서 같은 길을 택했어요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "Spring은 JVM을 특별하게 조작하는 마법이다"
> **사실**: 미니 컨테이너가 보였듯 공개 JDK API(클래스 파일 읽기, `Constructor.newInstance`, `Proxy`, `ClassLoader.getResources`)의 조합이에요. 그래서 "왜 안 되지?"는 대부분 자바 규칙(프록시는 바깥 호출만, `private`은 상속 불가, 생성자 → 필드 순서)으로 설명돼요.

> [!bug] 🙅 흔한 오해: "`@Transactional`을 붙이면 그 메서드는 항상 트랜잭션이다"
> **사실**: **프록시를 거쳐 들어온 호출**만이에요. 같은 클래스 안의 호출, `private` 메서드(CGLIB이 덮어쓸 수 없음), 빈이 아닌 객체(`new`로 만든 것), 다른 스레드에서 한 일은 트랜잭션 밖이에요. 그리고 체크 예외는 기본으로 롤백하지 않아요(실측).

> [!bug] 🙅 흔한 오해: "필드 주입이 코드가 짧으니 더 좋다"
> **사실**: 필드 주입은 의존성이 바깥에서 안 보이고, `final`을 못 쓰고, 테스트에서 컨테이너나 리플렉션 없이 만들 수 없고, 순환을 늦게 드러내요. 생성자 주입이 기본이고, Spring 팀도 필수 의존성엔 생성자 주입을 권해요.

### 🏭 20년차 실무 노트

- **"왜 이 빈이 없지/있지?"는 조건 보고서로.** `--debug`(또는 `debug=true`)로 시작하면 자동 설정마다 붙은/안 붙은 이유가 나와요. Actuator의 `conditions` 엔드포인트도 같은 정보를 줘요. 추측으로 설정을 덧붙이기 전에 보고서부터 봐요.
- **자동 설정을 이기는 법은 "내 빈을 만들기".** 기본 DataSource가 마음에 안 들면 `@Bean DataSource`를 직접 정의해요. 자동 설정이 물러나요(실측 C). 특정 자동 설정을 끄려면 `spring.autoconfigure.exclude`를 써요. 자동 설정 클래스를 상속하거나 내부 빈 이름에 기대는 건 업그레이드 때 깨져요.
- **프록시 경계를 설계에 반영해요.** 트랜잭션·캐시·비동기가 필요한 메서드는 **public이고, 다른 빈에서 부르는** 위치에 둬요. "같은 서비스 안의 private 헬퍼에 `@Transactional`"은 리뷰에서 바로 잡아요.

> [!danger] 🔥 실무 사고 — 예외가 났는데 절반만 저장됐어요
> **증상**: 엑셀 업로드로 주문 1000건을 넣는 기능에서, 중간 파일 파싱 오류로 업로드가 실패했다고 화면에 떴는데, DB에는 앞부분 400건이 들어가 있었어요. 사용자가 다시 올리자 400건이 중복됐어요.
> **원인**: `@Transactional public void importAll(InputStream in) throws IOException`이 파싱 실패 때 `IOException`(체크 예외)을 던졌어요. Spring의 기본 규칙은 런타임 예외와 `Error`만 롤백이라, 트랜잭션은 그대로 **커밋**됐어요(실측의 `COMMIT(체크 예외)`).
> **해결**: 그 메서드에 `@Transactional(rollbackFor = Exception.class)`를 달고, 파싱을 먼저 끝까지 해 본 뒤 저장하도록 순서를 바꿨어요. 팀 규칙으로 서비스 계층은 체크 예외를 업무 예외(런타임)로 감싸 던지게 했고, Spring 6.2 이후 프로젝트는 `@EnableTransactionManagement(rollbackOn = RollbackOn.ALL_EXCEPTIONS)`로 기본값을 바꾸는 방법도 검토했어요. 업로드는 같은 파일을 다시 올려도 중복되지 않게 파일 해시로 막았어요.
> **교훈**: `@Transactional`은 "예외 = 롤백"이 아니에요. **어떤 예외가 롤백되는지** 규칙을 알고, 테스트로 "실패하면 아무것도 남지 않는다"를 확인하세요.

### 🎤 면접 포인트

> [!question]- Q. Spring의 DI와 AOP가 내부적으로 어떻게 동작하는지 설명해 주세요.
> **답변 뼈대**: Spring은 시작할 때 시작 클래스의 패키지 아래 클래스 파일을 읽어 `@Component` 계열 애너테이션이 붙은 클래스를 찾고, 이때 클래스를 로딩하지 않고 ASM이나 Java 24 이상에서는 ClassFile API로 메타데이터만 읽습니다. 찾은 클래스와 `@Bean` 메서드로 빈 정의를 등록하고, 자동 설정은 스타터 jar의 `AutoConfiguration.imports` 목록을 사용자 설정 다음에 읽어 `@ConditionalOnClass`, `@ConditionalOnMissingBean` 같은 조건으로 켜거나 물러납니다. 그다음 싱글톤 빈을 만들 때 리플렉션으로 생성자를 호출하고, 매개변수 타입으로 다른 빈을 찾아 주입하며, 후보가 여럿이면 `@Primary`나 `@Qualifier`, 매개변수 이름으로 고릅니다. AOP는 빈 생성 뒤 `BeanPostProcessor`가 프록시로 감싸는 방식이라, 주입되는 것은 프록시이고 프록시가 메서드 호출 앞뒤에 트랜잭션 시작과 커밋·롤백 같은 부가 기능을 넣습니다. 그래서 같은 객체 안의 `this` 호출은 프록시를 거치지 않아 적용되지 않고, 기본으로 CGLIB 하위 클래스 프록시를 쓰기 때문에 `final`이나 `private` 메서드에도 적용되지 않습니다.
> **꼬리 질문** → "`@Transactional` 메서드에서 체크 예외가 나면?" → 기본 규칙은 런타임 예외와 `Error`만 롤백이므로 체크 예외는 커밋됩니다. `rollbackFor`로 지정하거나 Spring 6.2부터는 `RollbackOn.ALL_EXCEPTIONS`로 기본값을 바꿀 수 있습니다. 트랜잭션 자원은 ThreadLocal에 묶이므로 다른 스레드로 넘긴 작업은 트랜잭션에 포함되지 않습니다.

### 🔗 근거

- 실행 확인(JDK 25.0.5.1, Spring Boot 4.2.1·Spring Framework 7.1.1·H2 2.5.252): `real/`의 `shop/SpringLab.java`(⑥~⑩, 두 번 실행. 로딩된 클래스 수만 몇 개 달랐고 나머지는 같음)
- 실행 확인(JDK 25.0.4.1): `SpringLab.java`(① 정상 시작·`@Primary`·프로토타입·프록시·자기 호출·롤백 규칙·`ClassCastException`, ② `-Xlog:class+load`로 스캔 방식별 로딩 클래스 11개 vs 12개, ③ B 드라이버 없음·C 사용자 DataSource·D 시스템 속성·E 메서드 조건의 `NoClassDefFoundError`, ④ 순환, ⑤ N=200·2000 규모; 세 번 실행해 결과 같음, 시간만 범위), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint`, JDK 21에서도 동일)
- 2026-10-30 확인: [Spring Boot — 자동 설정 만들기(목록 파일, 클래스 조건, `@ConditionalOnMissingBean` 순서)](https://docs.spring.io/spring-boot/reference/features/developing-auto-configuration.html), [Spring Framework 7.0.0-M4 — ClassFileMetadataReader](https://spring.io/blog/2025/04/17/spring-framework-7-0-0-M4-available-now), [RollbackOn(@since 6.2)](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/transaction/annotation/RollbackOn.html), [Spring Framework AOT 캐시(`spring.context.exit=onRefresh`)](https://docs.spring.io/spring-framework/reference/integration/aot-cache.html), [Spring Framework 7.0 GA](https://spring.io/blog/2025/11/13/spring-framework-7-0-general-availability/)
- Spring Framework 참조 문서(IoC 컨테이너, AOP 프록시 메커니즘, 선언적 트랜잭션의 롤백 규칙), JEP 484(ClassFile API), `java.lang.reflect.Proxy` API 문서
