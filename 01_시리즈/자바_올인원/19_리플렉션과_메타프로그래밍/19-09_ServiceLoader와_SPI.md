---
id: "19-09"
title: ServiceLoader와 SPI
part: "[[19-00_리플렉션과_메타프로그래밍_지도]]"
level: 3
since: "6"
checked_jdk: 25
status: review
prereq: ["[[04-13_인터페이스]]", "[[15-09_클래스_로더_계층과_부모_위임]]", "[[19-01_Class_객체와_런타임_타입_정보]]"]
aliases: [ServiceLoader, SPI, Service Provider Interface, 서비스 제공자 인터페이스, 서비스 공급자, META-INF/services, 플러그인, plugin, provides, uses, provider(), ServiceLoader.Provider, ServiceConfigurationError, 서비스 바인딩, JDBC 드라이버 로딩, DriverManager, No suitable driver, Class.forName 드라이버, 스레드 컨텍스트 클래스 로더, TCCL, ToolProvider, AutoService, ServicesResourceTransformer, mergeServiceFiles]
tags: [java/reflection, java/module, level/3, interview]
---

# 19-09. ServiceLoader와 SPI — 코드를 고치지 않고 구현을 끼워 넣기

> [!abstract] 🧭 이 노트의 자리
> **앞에서** 프록시·바이트코드·에이전트로 이미 있는 코드에 **끼어들었어요**(19-05~19-08). 이번엔 반대로, 처음부터 "여기에 구현을 끼워 주세요"라고 **구멍을 뚫어 두는** 표준 방법이에요.
> **이 노트**에서는 인터페이스 하나와 공급자 JAR 셋으로 플러그인 구조를 만들어요. `META-INF/services/api.Greeter`라는 한 줄짜리 파일만으로 구현이 잡혔고, 클래스 경로 순서를 바꾸자 순서도 바뀌었어요. `stream()`으로 **객체를 만들기 전에** 클래스만 보고 고를 수 있었고, 같은 코드가 **스레드 컨텍스트 로더**에 따라 0개 또는 2개를 찾았어요. 설정 파일의 실수는 순회 도중에 하나씩 `ServiceConfigurationError`로 터졌어요. JDBC 드라이버는 `Class.forName` 없이 이 장치로 잡혔는데, **자식 로더에 있는** 드라이버는 등록이 돼도 `No suitable driver`였어요. 모듈에선 `uses`를 빠뜨리자 바로 오류였어요.
> **다음**은 이 모든 클래스가 담기는 그릇, JAR의 속이에요: [[20-01_JAR_해부|20-01 JAR 해부]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **SPI(서비스 제공자 인터페이스)는 "이 인터페이스의 구현은 나중에 누군가 끼워 줄 것"이라는 약속이고, `ServiceLoader`는 클래스 경로나 모듈 경로를 훑어 그 구현(공급자)을 찾아 만들어 주는 표준 도구예요. 공급자 JAR은 `META-INF/services/인터페이스이름` 파일(모듈이면 `provides … with …`)에 구현 클래스 이름만 적으면 돼요. JDBC 드라이버·로깅 백엔드·`javac`·파일 시스템·어노테이션 프로세서가 모두 이렇게 잡혀요.**

> [!tip] 🏭 자바 공장 비유 — 협력 업체 명부
> 공장(앱)은 "포장 기계 규격서"(서비스 인터페이스)만 갖고 있어요. 실제 포장 기계는 협력 업체(공급자 JAR)가 납품해요.
> - 업체는 납품 상자 안에 **명부 카드**(`META-INF/services/api.Greeter`)를 넣어 둬요. "우리 기계 이름은 `ko.HelloKo`입니다."
> - 구매 담당(`ServiceLoader`)은 창고를 돌며 카드를 모아, 필요할 때 그 기계를 **처음 쓸 때 설치**해요(게으른 생성).
> - 공장 코드는 업체 이름을 몰라요. 새 업체 상자를 창고에 넣기만 하면 다음 조회부터 잡혀요.
>
> **비유가 깨지는 지점**: 진짜 공장엔 창고가 하나지만, 자바엔 창고(클래스 로더)가 여러 개예요. 구매 담당이 **어느 창고를 뒤지느냐**에 따라 같은 카드가 보이기도 하고 안 보이기도 해요(실측 0개 vs 2개, 4절). 그리고 JDBC 업체들은 카드와 별개로 "설치되자마자 사무실에 스스로 이름을 적는"(`registerDriver`) 옛 관습까지 갖고 있어서, 창고가 다르면 이름은 적혔는데 안 쓰이는 일이 생겨요(7절).

## 2. 세 조각 — 서비스, 공급자, 설정 파일

```java
package api;
public interface Greeter { String greet(String name); }          // ① 서비스 (앱이 가진 규격)

package ko;
@Lang("ko") public class HelloKo implements Greeter {            // ② 공급자 (다른 JAR)
    public HelloKo() { System.out.println("(HelloKo 객체 생성)"); }   // public 인자 없는 생성자 필수
    public String greet(String n) { return "안녕, " + n; }
}
```

```text
③ 설정 파일  ko 공급자 JAR 안의  META-INF/services/api.Greeter
# 한국어 인사 공급자 — 줄마다 구현 클래스 이름 하나
ko.HelloKo
```

```java
for (Greeter g : ServiceLoader.load(Greeter.class, loader)) System.out.println(g.greet("민수"));
```

```text
경로 [ko, en] · load() 직후 — 아직 아무것도 안 만듦
  (HelloKo 객체 생성)
  → ko.HelloKo: 안녕, 민수
  (HelloEn 객체 생성)
  → en.HelloEn: Hello, 민수
경로 [en, ko] · load() 직후 — 아직 아무것도 안 만듦
  (HelloEn 객체 생성)
  → en.HelloEn: Hello, 민수
  (HelloKo 객체 생성)
  → ko.HelloKo: 안녕, 민수
```

- 파일 이름은 서비스의 **완전한 이름**(`api.Greeter`), 내용은 구현 클래스 이름 한 줄씩이에요. `#` 뒤는 주석이고, UTF-8로 읽어요.
- **`load()`는 아무것도 만들지 않아요.** 순회하면서 하나씩 찾고 만들어요. 공급자가 무거워도 안 쓰면 비용이 없어요.
- **순서는 클래스 경로 순서**예요. `[ko, en]`과 `[en, ko]`에서 순서가 뒤집혔어요. "첫 번째 공급자를 쓴다"(`findFirst()`)는 코드는 JAR 순서에 따라 다른 구현을 고를 수 있다는 뜻이에요.
- 앱 코드엔 `ko`·`en` 패키지 이름이 **한 번도 안 나와요**. 컴파일할 때 몰라도 되는 구현을 실행할 때 잡는다는 점에서 리플렉션(19-02)의 공식 포장이에요. 실제로 `ServiceLoader`는 안에서 `Class.forName`과 생성자 호출을 해요.

**핵심 정리** — 서비스(인터페이스) + 공급자(public 인자 없는 생성자를 가진 구현) + `META-INF/services/서비스이름` 파일이면 끝이에요. `load()`는 게으르고(순회할 때 생성), 순서는 클래스 경로 순서를 따라요(실측).

## 3. `stream()`과 캐시 — 만들기 전에 고르기

JDK 9부터 `stream()`은 `ServiceLoader.Provider`를 주는데, 여기서 `type()`으로 **클래스만** 보고 고른 뒤 필요한 것만 `get()`으로 만들 수 있어요.

```java
List<String> types = sl.stream().map(p -> p.type().getSimpleName() + "@" + p.type().getAnnotation(Lang.class).value()).toList();
Greeter en = sl.stream().filter(p -> p.type().getAnnotation(Lang.class).value().equals("en")).findFirst().orElseThrow().get();
```

```text
종류 [HelloKo@ko, HelloEn@en]   ← 객체 생성 없음
  (HelloEn 객체 생성)
en만 get() → Hello, 민수
```

어노테이션(19-03)으로 공급자에 표시(언어, 우선순위, 지원 버전)를 달고 `type()`으로 읽어 고르는 게 흔한 모양이에요. 쓰지 않을 공급자는 생성자조차 안 불려요.

같은 `ServiceLoader`는 **만든 객체를 캐시**해요.

```text
첫 순회:            (HelloKo 객체 생성)
두 번째 순회:       (생성 없음) · 같은 객체? true
reload() 뒤 순회:   (HelloKo 객체 생성) · 같은 객체? false
새 ServiceLoader:   (HelloKo 객체 생성) · 같은 객체? false
```

- 공급자 객체는 사실상 **싱글턴처럼** 쓰여요. `ServiceLoader`를 한 번 만들어 들고 있으면 같은 객체가 계속 나와요. 그래서 공급자는 상태 없이(또는 스레드 안전하게) 만들어야 해요.
- 반대로 `ServiceLoader.load(…)`를 **호출할 때마다** 새로 만들면 매번 설정 파일을 다시 읽고 객체도 새로 만들어요. 뜨거운 경로에서 이러면 느리고, 공급자가 무거우면 더 나빠요.
- `ServiceLoader` 자체는 **스레드 안전하지 않아요**. 여러 스레드가 함께 쓰려면 처음에 목록으로 만들어 두세요.

**핵심 정리** — `stream()`의 `Provider.type()`으로 만들기 전에 고르고 `get()`으로 필요한 것만 만들어요(실측). 한 `ServiceLoader`는 객체를 캐시하고(`reload()`로 비움), `load()`를 매번 부르면 매번 새로 만들어요.

## 4. 어느 로더로 찾나 — 스레드 컨텍스트 로더

설정 파일은 **클래스 로더의 리소스**로 찾아요(`getResources("META-INF/services/api.Greeter")`). 그래서 어느 로더에게 묻느냐가 결과를 정해요.

```text
컨텍스트 로더 = app → 공급자 0개
컨텍스트 로더 = plugins[ko, en] → 공급자 2개
load(Greeter.class, plugins) → 공급자 2개 · loadInstalled → 0개
```

- 로더를 주지 않은 `ServiceLoader.load(Greeter.class)`는 **현재 스레드의 컨텍스트 로더**(TCCL, `Thread.getContextClassLoader()`)를 써요. 공급자들이 별도 로더(`plugins`)에 있는데 TCCL이 앱 로더면 **하나도 못 찾아요**(실측 0개).
- 왜 TCCL일까요? `ServiceLoader`는 `java.base`에 있어서 자기 로더(부트스트랩)로는 앱 클래스를 볼 수 없어요. 부모 위임의 방향을 거스르려고(15-09) "지금 이 스레드가 일하는 맥락의 로더"를 빌리는 거예요. 톰캣 같은 서버가 요청을 처리하는 스레드의 TCCL을 **웹앱 로더**로 바꿔 두는 이유가 이거예요.
- 플러그인 구조라면 로더를 **명시적으로** 넘기세요(`load(Greeter.class, plugins)`). TCCL은 스레드 풀·비동기 코드에서 엉뚱한 값으로 남아 있기 쉬워요.
- `loadInstalled`는 플랫폼 로더(JDK의 설치된 확장)만 봐서 앱 공급자는 안 보여요(0개).

**새 로더 = 새 플러그인**: 실행 중에 JAR을 추가하고 그 JAR까지 포함한 새 로더로 다시 찾으면 끝이에요.

```text
[ko, en]     → [HelloKo, HelloEn]
[ko, en, fr] → [HelloKo, HelloEn, BonjourFr]
```

이전 로더와 그 공급자를 놓아주면 로더째 내려가요(15-10). IDE·빌드 도구·서버의 플러그인 시스템이 대부분 "플러그인마다 로더 하나 + `ServiceLoader`"예요.

**핵심 정리** — 로더를 안 주면 스레드 컨텍스트 로더로 찾아서, 같은 코드가 0개 또는 2개를 찾았어요(실측). 플러그인은 로더를 명시해 찾고, 새 JAR은 새 로더로 다시 찾으면 돼요.

## 5. 잘못된 설정 파일 — 순회 도중에 터져요

```text
out/bad/META-INF/services/api.Greeter = [bad.NotAGreeter, bad.Missing, bad.NoDefaultCtor, ko.HelloKo]
1. ServiceConfigurationError: api.Greeter: bad.NotAGreeter not a subtype
2. ServiceConfigurationError: api.Greeter: Provider bad.Missing not found
3. ServiceConfigurationError: api.Greeter: bad.NoDefaultCtor Unable to get public no-arg constructor ← NoSuchMethodException
  (HelloKo 객체 생성)
4. 성공 ko.HelloKo
5. 끝
```

- 오류는 `load()`가 아니라 **그 항목에 닿는 순회 시점**에 나요. 그 전 공급자들은 정상으로 쓰일 수 있어요.
- 한 항목이 실패해도 `next()`를 다시 부르면 **다음 항목으로 넘어갔어요**(4번에서 `HelloKo` 성공). 다만 명세는 "최선을 다해 다음을 찾는다"고만 해서, 실무에선 공급자 하나의 실패가 앱 전체를 멈추지 않게 순회마다 잡아 두는 게 안전해요.
- 흔한 원인은 ① 클래스 이름 오타·패키지 이동 후 파일을 안 고침(`not found`), ② 인터페이스를 바꿨는데 공급자가 옛 버전(`not a subtype`), ③ 생성자에 인자를 넣음. 손으로 쓰지 말고 어노테이션 프로세서(구글 `@AutoService`, 19-04)로 파일을 **생성**하면 ①·②가 컴파일 단계에서 막혀요.

**핵심 정리** — 설정 파일의 잘못된 항목은 순회 중 그 항목에서 `ServiceConfigurationError`로 나고, 다음 항목은 계속 쓸 수 있었어요(실측 3개 실패 후 `HelloKo` 성공). 파일은 손으로 쓰지 말고 생성하세요.

## 6. 모듈에서는 — `provides`와 `uses`

모듈 시스템(9)에선 설정 파일 대신 `module-info.java`에 적어요.

```java
module greet.ko {
    requires greet.api;
    provides api.Greeter with ko.HelloKo;      // ko 패키지는 exports하지 않아요
}
module app {
    requires greet.api;
    uses api.Greeter;                          // 이 서비스를 찾겠다고 선언
}

public class HelloKo implements Greeter {
    private HelloKo(String suffix) { … }                 // public 생성자가 없어도
    public static Greeter provider() { return new HelloKo("요"); }   // 정적 provider()가 있으면 이걸 불러요
}
```

```text
[app — uses api.Greeter]
공급자 en.HelloEn · 모듈 greet.en · 패키지 열림(exports)? false
  (HelloEn 생성자 호출)
  → Hello, 민수
공급자 api.Greeter · 모듈 greet.api · 패키지 열림(exports)? true
  (HelloKo.provider() 호출)
  → 안녕하세요, 민수
[app — --add-modules 없이: 서비스 바인딩이 공급자 모듈을 알아서 넣음]   (같은 결과)
[forgot — uses 선언 없음]
ServiceConfigurationError: api.Greeter: module forgot does not declare `uses`
```

- **공급자 패키지는 내보내지 않아도 돼요**(`exports`? `false`). 다른 모듈은 `ko.HelloKo`를 직접 쓸 수 없고, 오직 `ServiceLoader`로만 얻어요. 구현을 완전히 숨긴 채 인터페이스로만 제공하는 거예요.
- **정적 `provider()` 메서드**가 있으면 생성자 대신 그걸 불러요(실측). 싱글턴을 돌려주거나 설정을 읽어 만드는 팩토리를 쓸 수 있어요. 함정이 하나 있어요. 이때 `Provider.type()`은 `provider()`의 **반환 타입**이에요. 반환 타입을 `Greeter`로 선언했더니 `type()`이 `api.Greeter`(모듈 `greet.api`)로 나왔어요. `type()`의 어노테이션으로 고르는 코드(3절)가 이 공급자를 못 알아봐요. 반환 타입을 구현 클래스로 선언하면 피할 수 있어요.
- **서비스 바인딩**: 모듈 그래프를 만들 때 JVM이 "누가 `uses api.Greeter`를 하네? 모듈 경로에 `provides api.Greeter`가 있는 모듈을 넣자"를 알아서 해요. 그래서 `--add-modules` 없이도 두 공급자가 잡혔어요.
- **`uses`를 빠뜨리면** 찾는 순간 바로 오류예요. 모듈 시스템은 "이 모듈이 어떤 서비스에 기대는지"를 선언으로 드러내게 해서, `jlink`(20-05) 같은 도구가 필요한 공급자 모듈을 미리 알 수 있게 해요.
- 클래스 경로의 일반 JAR에서는 여전히 `META-INF/services`를 써요. 이름 있는 모듈 안에 든 `META-INF/services` 파일은 무시돼요. 두 세계를 다 지원하는 라이브러리는 둘 다 넣어 둬요.

**핵심 정리** — 모듈에선 `provides 서비스 with 구현`·`uses 서비스`로 선언해요. 공급자 패키지는 숨길 수 있고, 정적 `provider()`가 생성자를 대신하며(그때 `type()`은 반환 타입), `uses`가 없으면 `ServiceConfigurationError`예요(실측).

## 7. JDBC 드라이버 — `Class.forName`이 사라진 이유

예전 JDBC 코드는 이렇게 시작했어요.

```java
Class.forName("com.mysql.cj.jdbc.Driver");   // 드라이버 클래스를 올려서 정적 초기화를 일으키기
Connection c = DriverManager.getConnection(url, user, pw);
```

드라이버 클래스의 정적 초기화 블록이 `DriverManager.registerDriver(new Driver())`로 **스스로 등록**하는 관습 때문이에요. JDBC 4.0(자바 6)부터 `DriverManager`가 처음 쓰일 때 `ServiceLoader.load(java.sql.Driver.class)`로 클래스 경로의 드라이버를 모두 올려 줘요. 드라이버 JAR엔 `META-INF/services/java.sql.Driver` 파일이 들어 있어요.

```text
main 시작 — 아직 DriverManager를 안 씀 (Class.forName 없음)
(FakeDriver 정적 초기화 → registerDriver)
getConnection → FakeConnection[jdbc:fake:orders] · isValid true
drivers() → [fake.FakeDriver]
jdbc:nothing → No suitable driver found for jdbc:nothing:x
(FakeDriver2 정적 초기화 → registerDriver)
jdbc:fake2 (자식 로더의 드라이버) → No suitable driver found for jdbc:fake2:x
drivers() → [fake.FakeDriver]   ← FakeDriver2는 호출자 로더에서 안 보여 빠짐
```

- `getConnection`은 등록된 드라이버마다 `connect(url)`을 불러 보고, `null`이 아닌 첫 연결을 써요. 드라이버는 자기 URL(`jdbc:fake:`)이 아니면 `null`을 돌려줘요. 아무도 안 받으면 `No suitable driver found`예요. (가짜 연결은 19-05의 동적 프록시로 만들었어요.)
- **로더 함정**: `FakeDriver2`는 자식 로더에서 올라와 **등록은 됐어요**(정적 초기화 출력). 그런데 `DriverManager`는 연결을 줄 때 "**호출한 쪽의 로더**에서 이 드라이버 클래스가 보이는가"를 검사해요. 앱 로더에서는 자식 로더의 클래스가 안 보이니 건너뛰고 `No suitable driver`였어요. `drivers()` 목록에서도 빠졌어요. 다른 웹앱이 등록한 드라이버를 엉뚱한 웹앱이 쓰지 못하게 하려는 장치예요.
- 그래서 플러그인·웹앱 구조에서 드라이버를 다루는 코드는 **드라이버와 같은 로더의 코드에서** `getConnection`을 부르거나, `DriverManager`를 거치지 않고 `DataSource`(커넥션 풀)를 써요. 현대 앱은 거의 모두 `DataSource`예요(23장).

**핵심 정리** — JDBC 4.0부터 `DriverManager`가 `ServiceLoader`로 드라이버를 올려서 `Class.forName`이 필요 없어요(실측). 단 등록된 드라이버라도 **호출자의 로더**에서 안 보이면 `No suitable driver`예요(실측).

## 8. JDK와 생태계 곳곳의 SPI

```text
ToolProvider: [jar, javac, javadoc, javap, jdeps, jlink, jmod, jnativescan, jpackage]
FileSystemProvider: [file, jar, jrt]
Processor(어노테이션 프로세서, 19-04) on 클래스 경로: 0개
Charset 수 173 · System.LoggerFinder sun.util.logging.internal.LoggingProviderImpl
```

| 서비스 | 하는 일 | 예 |
|---|---|---|
| `java.util.spi.ToolProvider` (9) | JDK 도구를 프로세스 없이 부르기 | 이 노트의 준비 단계가 `javac`를 이걸로 불렀어요 |
| `java.nio.file.spi.FileSystemProvider` | 새 파일 시스템 | `jar:`(zipfs), `jrt:`(JDK 모듈 이미지), 클라우드 저장소 라이브러리 |
| `javax.annotation.processing.Processor` | 어노테이션 프로세서 발견 | Lombok·MapStruct JAR의 `META-INF/services` (19-04) |
| `java.sql.Driver` | JDBC 드라이버 | 7절 |
| `System.LoggerFinder` (9) | JDK 내부 로그를 어느 로깅 라이브러리로 보낼지 | 기본은 `java.util.logging` |
| `java.time.zone.ZoneRulesProvider`, `CharsetProvider`, `LocaleServiceProvider` | 시간대 규칙·문자 집합·로캘 데이터 | |

생태계도 같은 장치를 써요.

- **SLF4J 2.x**는 로깅 백엔드(Logback, Log4j 2 어댑터)를 `ServiceLoader`로 찾아요(1.x의 정적 바인딩 방식에서 바뀜). 백엔드 JAR이 없으면 "No SLF4J providers were found"가 찍히고 로그가 사라져요(21-01).
- **Jackson**의 `ObjectMapper.findAndRegisterModules()`가 `ServiceLoader`로 모듈(자바 시간, 코틀린 등)을 찾아요.
- **스프링 부트** 자동 설정은 자기만의 비슷한 장치(`META-INF/spring/…AutoConfiguration.imports`, 옛 `spring.factories`)를 써요. 발상은 같아요: "JAR 안의 정해진 파일에 구현 이름을 적어 두면 프레임워크가 찾아 쓴다."

**핵심 정리** — `javac`·파일 시스템·어노테이션 프로세서·JDBC·로깅 백엔드까지 자바의 "끼워 넣기"는 대부분 `ServiceLoader`예요(실측 `ToolProvider` 9개, `FileSystemProvider` 3개).

> [!example]- 🔮 예측해 보기: MySQL과 PostgreSQL 드라이버를 둘 다 쓰는 배치 프로그램을 실행 가능한 "fat JAR"(의존성을 모두 한 JAR에 합친 것)로 만들어 배포했어요. IDE에선 둘 다 잘 붙었는데, fat JAR로 돌리자 PostgreSQL 쪽만 `No suitable driver found for jdbc:postgresql://…`가 났어요. 왜일까요? (클릭해서 정답 확인)
> **정답**: 두 드라이버 JAR 모두 `META-INF/services/java.sql.Driver`라는 **같은 경로의 파일**을 갖고 있어요. 여러 JAR을 한 JAR로 합치면서 이 파일이 하나만 남고, MySQL 드라이버 이름만 적힌 파일이 남은 거예요(어느 것이 남는지는 도구와 순서에 따라 달라요). `ServiceLoader`는 PostgreSQL 드라이버를 찾지 못했고(2절: 파일에 적힌 이름만 찾음), `DriverManager`에 등록되지 않았어요(7절). IDE에선 JAR이 따로따로라 파일이 두 개 다 보였어요. 해결은 합칠 때 서비스 파일을 **합치도록** 설정하는 거예요. Maven Shade 플러그인은 `ServicesResourceTransformer`, Gradle Shadow 플러그인은 `mergeServiceFiles()`. 또는 스프링 부트처럼 JAR을 안에 그대로 넣는 방식(중첩 JAR)을 써요.
> **흔한 오해**: "의존성에 드라이버가 있으면 자동으로 잡힌다" — 잡히는 근거는 클래스가 아니라 **설정 파일 한 줄**이에요.
> **더 생각해 보기**: 같은 이유로 SLF4J 백엔드, Jackson 모듈, 어노테이션 프로세서도 fat JAR에서 사라질 수 있어요. 빌드 후 `jar tf app.jar | grep META-INF/services`와 파일 내용을 확인하는 단계를 두세요(20-01).

## 9. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 서비스(인터페이스) + 공급자(public 인자 없는 생성자) + `META-INF/services/서비스완전이름`(줄마다 구현 이름, `#` 주석, UTF-8)
> 2. `load()`는 게으름 — 순회할 때 생성 · 순서 = 클래스 경로 순서(실측) · `findFirst()`는 JAR 순서에 좌우
> 3. `stream()` + `Provider.type()`으로 만들기 전에 고르기(9) · 한 로더 인스턴스는 객체 캐시, `reload()`로 비움 · 스레드 안전하지 않음
> 4. 로더 생략 = **스레드 컨텍스트 로더** → 0개 vs 2개(실측) · 플러그인은 로더를 명시 · 새 JAR은 새 로더로
> 5. 잘못된 항목 → 순회 중 그 자리에서 `ServiceConfigurationError`(not a subtype / not found / no-arg constructor) · 다음 항목은 계속(실측) · `@AutoService`로 생성
> 6. 모듈: `provides … with …` / `uses …` · 공급자 패키지 비공개 가능 · 정적 `provider()`(그때 `type()`은 반환 타입) · 서비스 바인딩 · `uses` 없으면 오류(실측)
> 7. JDBC 4.0(6)부터 `DriverManager`가 `ServiceLoader`로 드라이버 로딩 → `Class.forName` 불필요 · 호출자 로더에서 안 보이는 드라이버는 `No suitable driver`(실측)
> 8. fat JAR 함정: 같은 경로의 서비스 파일이 덮어써짐 → Shade `ServicesResourceTransformer` / Shadow `mergeServiceFiles()`

## 10. ✅ 스스로 설명해 보기

- [ ] SPI의 세 조각과 `ServiceLoader`가 공급자를 찾는 과정을 설명할 수 있다
- [ ] `ServiceLoader`가 게으르게 동작한다는 것과 캐시의 의미를 말할 수 있다
- [ ] 스레드 컨텍스트 클래스 로더가 왜 필요하고, 어떤 문제를 일으키는지 설명할 수 있다
- [ ] 모듈의 `provides`/`uses`가 클래스 경로 방식과 무엇이 다른지 말할 수 있다
- [ ] JDBC에서 `Class.forName`이 필요 없어진 이유와 `No suitable driver`가 나는 경우를 설명할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. `ServiceLoader.load(Greeter.class)`를 부르는 순간 모든 공급자 객체가 만들어진다
> B. 로더를 주지 않은 `ServiceLoader.load(서비스)`는 현재 스레드의 컨텍스트 클래스 로더로 찾는다
> C. 모듈의 공급자 클래스가 있는 패키지는 반드시 `exports`되어야 한다
> D. 설정 파일에 잘못된 클래스 이름이 있으면 그 항목을 순회할 때 `ServiceConfigurationError`가 난다
> E. JDBC 4.0 이후 드라이버 JAR이 클래스 경로에 있으면 `Class.forName` 없이 `DriverManager`가 드라이버를 찾는다
> **정답**: B, D, E
> **해설**: `load()`는 게을러서 순회할 때 하나씩 만들어요(A, 실측 "load() 직후 — 아직 아무것도 안 만듦"). 공급자 패키지는 내보내지 않아도 `ServiceLoader`가 만들어 줘요(C, 실측 `exports? false`).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> import java.net.*;
> import java.nio.file.*;
> import java.util.*;
>
> public class Quiz {
>     static final List<String> LOG = new ArrayList<>();
>     public interface Plugin { String id(); }
>     public static class A implements Plugin { public A() { LOG.add("new A"); } public String id() { return "a"; } }
>     public static class B implements Plugin { public B() { LOG.add("new B"); } public String id() { return "b"; } }
>
>     public static void main(String[] args) throws Exception {
>         Path dir = Files.createTempDirectory("spi");
>         Path f = dir.resolve("META-INF/services/Quiz$Plugin");
>         Files.createDirectories(f.getParent());
>         Files.writeString(f, "Quiz$B\n# Quiz$A\nQuiz$A\nQuiz$B\n");
>         ServiceLoader<Plugin> sl = ServiceLoader.load(Plugin.class,
>                 new URLClassLoader(new URL[] { dir.toUri().toURL() }, Quiz.class.getClassLoader()));
>         System.out.println(sl.stream().map(p -> p.type().getSimpleName()).toList() + " " + LOG);
>         List<String> ids = new ArrayList<>();
>         for (Plugin p : sl) ids.add(p.id());
>         System.out.println(ids + " " + LOG);
>         ids.clear();
>         for (Plugin p : sl) ids.add(p.id());
>         System.out.println(ids + " " + LOG);
>     }
> }
> ```
> **정답**:
> ```text
> [B, A] []
> [b, a] [new B, new A]
> [b, a] [new B, new A]
> ```
> **해설**: 설정 파일은 `Quiz$B`, 주석, `Quiz$A`, `Quiz$B` 순서예요. `#` 줄은 무시되고, 같은 이름이 두 번 나오면 **중복은 버려서** 공급자는 B, A 두 개예요(나온 순서 그대로). `stream()`과 `type()`은 클래스만 보니 아직 아무 객체도 안 만들어 `LOG`가 비었어요. 첫 `for`에서 B, A가 차례로 만들어지고, 두 번째 `for`는 같은 `ServiceLoader`가 **캐시한 객체**를 다시 주니 생성 기록이 늘지 않아요. 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> 19장(리플렉션과 메타프로그래밍)을 마쳤어요. 다음은 20장의 첫 노트 [[20-01_JAR_해부|20-01 JAR 해부]] — 이 노트의 `META-INF/services`, 에이전트의 매니페스트(19-08)가 들어 있는 그 JAR을 열어 봐요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(공급자 찾기의 두 단계, 모듈 서비스 바인딩, `DriverManager`의 초기화) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/19-09/` (`SpiLab.java` — ① 기본, ② `stream()`, ③ 캐시, ④ 로더, ⑤ 플러그인 추가, ⑥ 잘못된 설정, ⑦ JDBC(자식 JVM), ⑧ 모듈(자식 JVM), ⑨ JDK 안의 SPI / `src/` — 서비스·공급자·가짜 드라이버 소스와 설정 파일 / `mods/` — 모듈 실험 / `shade/` — Maven Shade로 서비스 파일 합치기 / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/19-09
> javac -d out -sourcepath src SpiLab.java && java -Dstdout.encoding=UTF-8 -cp out SpiLab
> # 공급자 JAR 만들어 보기
> jar cf ko.jar -C out/ko . && jar tf ko.jar && unzip -p ko.jar META-INF/services/api.Greeter
> # 모듈 그래프에 서비스 바인딩이 어떻게 들어가는지
> java --module-path out/mods --show-module-resolution -m app/app.Main 2>&1 | grep -i "bind\|greet"
> ```
> **변형 과제**
> 1. `mods/greet.ko`의 `provider()` 반환 타입을 `HelloKo`로 바꾸고 `Provider.type()`이 어떻게 달라지는지 보세요.
> 2. 공급자에 `@Priority(int)` 어노테이션을 만들어 붙이고, `stream()`에서 우선순위가 가장 높은 공급자만 `get()`하는 `best()` 메서드를 만들어 보세요.
> 3. `ko.jar`과 `en.jar`을 하나로 합치는 스크립트를 짜되, `META-INF/services/api.Greeter`를 **덮어쓰는** 경우와 **합치는** 경우를 만들어 🔮의 fat JAR 사고를 재현해 보세요.

#### 진짜 도구로 확인 — fat JAR과 톰캣

예측해 보기의 사고를 진짜 Maven Shade로 다시 만들었어요. PostgreSQL과 MySQL 드라이버를 함께 묶되, 한 번은 그대로(`plain.jar`), 한 번은 서비스 파일을 합치는 변환기를 넣어서(`merged.jar`) 묶었어요.

```text
$ cd _examples/19-09/shade && mvn -q package                       (실측, Maven Shade 3.6.2)
$ java -cp build/plain.jar Drivers
서비스 파일: [org.postgresql.Driver]
찾은 드라이버: org.postgresql.Driver
jdbc:postgresql://127.0.0.1:1/x → Connection to 127.0.0.1:1 refused. …
jdbc:mysql://127.0.0.1:1/x → No suitable driver found for jdbc:mysql://127.0.0.1:1/x
$ java -cp build/merged.jar Drivers
서비스 파일: [org.postgresql.Driver, com.mysql.cj.jdbc.Driver]
찾은 드라이버: org.postgresql.Driver, com.mysql.cj.jdbc.Driver
jdbc:postgresql://127.0.0.1:1/x → Connection to 127.0.0.1:1 refused. …
jdbc:mysql://127.0.0.1:1/x → Communications link failure
```

- 두 JAR의 크기는 16바이트만 달라요. 드라이버 **클래스는 양쪽에 다 있고**, 서비스 파일의 한 줄만 달랐어요.
- Shade는 **먼저 나온** 파일을 남겨서 이번에는 MySQL 쪽이 사라졌어요. 예측해 보기와 반대죠. 어느 쪽이 사라질지 외우지 말고, 합치는 설정을 넣으세요.
- `Connection refused`와 `Communications link failure`는 여기서 **성공 신호**예요. 드라이버를 찾아 접속까지 시도했다는 뜻이거든요(1번 포트에는 아무도 없어요).

톰캣도 직접 띄워서, 웹앱의 `WEB-INF/lib`에 든 드라이버가 등록된 채로 웹앱만 멈춰 봤어요.

```text
$ mvn -q dependency:copy-dependencies -DincludeGroupIds=org.apache.tomcat.embed,org.apache.tomcat -DoutputDirectory=build/tomcat
$ java -cp "build/classes:build/tomcat/*" TomcatLeak ~/.m2/repository/org/postgresql/postgresql/42.7.15/postgresql-42.7.15.jar
웹앱 시작: 드라이버를 올린 로더 ParallelWebappClassLoader                              (실측, Tomcat 11.0.30)
WARNING: The web application [shop] registered the JDBC driver [org.postgresql.Driver] but failed to unregister it when the web application was stopped. To prevent a memory leak, the JDBC Driver has been forcibly unregistered.
멈춘 뒤 DriverManager에 남은 드라이버: []
```

톰캣이 대신 치워 줘서 `DriverManager`에는 남지 않았어요. 하지만 톰캣이 모르는 곳(직접 만든 스레드, 정적 캐시)이 붙잡은 것은 치워 주지 못하니, 이 경고를 보면 등록과 해제의 짝을 맞추는 게 정답이에요.

### 🔬 내부 동작

#### 공급자 찾기의 두 단계

`ServiceLoader`의 반복자는 ① **모듈 공급자**를 먼저 찾고(로더가 정의한 모듈과 상위 로더의 모듈 레이어에서 `provides`된 것) ② 그다음 **클래스 경로 공급자**를 찾아요. 클래스 경로 단계는 `loader.getResources("META-INF/services/" + 서비스이름)`으로 URL 목록을 얻고, 파일마다 줄을 읽어 이름을 모은 뒤(주석·공백 제거, **이미 본 이름은 건너뜀**, 퀴즈 2), 순회할 때 `Class.forName(이름, false, loader)`로 클래스를 올리고 하위 타입인지 확인하고 public 인자 없는 생성자를 찾아 호출해요. `stream()`은 클래스 확인까지만 하고 생성을 `Provider.get()`으로 미뤄요. 설정 파일 읽기와 클래스 로딩이 순회에 섞여 있어서, 오류도 순회 중에 나요(5절).

#### 모듈 서비스 바인딩

모듈 시스템의 해석(resolution) 단계는 루트 모듈에서 `requires`를 따라 그래프를 만든 뒤, 그래프 안의 `uses` 선언을 보고 모듈 경로에서 그 서비스를 `provides`하는 모듈을 찾아 **그래프에 추가**해요. 추가된 모듈의 `requires`와 `uses`도 다시 따라가요. 그래서 `--add-modules` 없이 공급자 모듈이 들어왔어요(6절). `jlink --bind-services`가 이 바인딩을 이미지 만들 때 적용하는 옵션이에요. 반대로 `jlink`는 기본으로 바인딩하지 않아서, 서비스로만 쓰이는 모듈(예: 특정 문자 집합, 파일 시스템)이 런타임 이미지에서 빠지는 일이 있어요(20-05).

#### `DriverManager`의 초기화

`DriverManager`는 처음 쓰일 때 한 번 ① `jdbc.drivers` 시스템 속성에 적힌 드라이버를 올리고 ② `ServiceLoader.load(Driver.class)`로 찾은 드라이버를 **순회하며 클래스를 초기화**해요(객체를 쓰는 게 아니라, 정적 초기화의 `registerDriver`를 일으키는 게 목적이에요). 이때의 TCCL로 찾으니, 첫 사용 시점의 스레드가 무엇이냐에 따라 잡히는 드라이버가 달라질 수 있어요. 연결할 때와 `drivers()`를 돌려줄 때는 `isDriverAllowed`로 호출자 로더에서 드라이버 클래스가 같은 클래스로 보이는지 확인해요(7절 실측).

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 1.3 | JAR 명세에 "서비스 공급자"(`META-INF/services`) 규약, 내부용 `sun.misc.Service` | |
| 6 | `java.util.ServiceLoader` 공개 API / JDBC 4.0 드라이버 자동 로딩 | JSR 221 |
| 9 | 모듈 `provides`·`uses`, 정적 `provider()`, `stream()`·`Provider`, `findFirst()`, `ServiceLoader.load(ModuleLayer, …)`, `ToolProvider`·`System.LoggerFinder` | JEP 261 |
| 24 | `jnativescan` 도구가 `ToolProvider`로 추가(이 노트 실측 목록) | |

### 🔁 다른 언어로 치면

- **C#/.NET**: 기본 제공 SPI 파일 규약은 없고, `AssemblyLoadContext`로 플러그인 어셈블리를 올린 뒤 리플렉션으로 인터페이스 구현을 찾거나 MEF(`[Export]`/`[Import]`) 같은 라이브러리를 써요. 의존성 주입 컨테이너가 이 역할을 많이 해요.
- **Python**: 패키지 메타데이터의 **진입점**(entry points, `importlib.metadata.entry_points(group=…)`)이 같은 자리예요. pytest 플러그인, 콘솔 명령이 이렇게 잡혀요.
- **Go**: 빌드할 때 모든 코드가 한 바이너리로 들어가서, 드라이버 패키지를 `import _ "github.com/lib/pq"`로 가져오면 그 패키지의 `init()`이 `sql.Register`를 불러요. JDBC의 "정적 초기화에서 스스로 등록" 관습과 똑같은 모양이에요.
- **Rust**: 정적 링크가 기본이라 런타임 플러그인 대신 트레이트 + 기능 플래그(features)로 컴파일 때 고르는 게 보통이에요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "`ServiceLoader.load()`를 부르면 공급자가 바로 만들어진다"
> **사실**: 순회할 때 하나씩 만들어요. `stream()`의 `type()`만 쓰면 하나도 안 만들어요(실측).

> [!bug] 🙅 흔한 오해: "드라이버가 등록됐으면 `getConnection`이 그 드라이버를 쓴다"
> **사실**: 호출자의 로더에서 그 드라이버 클래스가 안 보이면 건너뛰고 `No suitable driver`예요(실측 `FakeDriver2`).

> [!bug] 🙅 흔한 오해: "모듈의 공급자는 `exports`해야 다른 모듈이 쓸 수 있다"
> **사실**: `provides`만 하면 `ServiceLoader`가 만들어 줘요. 패키지는 숨긴 채로요(실측 `exports? false`).

### 🏭 20년차 실무 노트

- **확장 지점은 `ServiceLoader` + 인터페이스로 열어 두세요.** 라이브러리가 "로깅 백엔드·직렬화 형식·저장소"처럼 사용자가 갈아 끼울 부분을 가지면, 스프링 같은 큰 프레임워크 없이도 표준 방법으로 열 수 있어요. 단 공급자를 고르는 규칙(우선순위·이름·설정)을 문서로 정해 두세요. 클래스 경로 순서에 기대면 환경마다 다른 구현이 잡혀요.
- **`ServiceLoader`는 한 번 만들어 목록으로 들고 계세요.** 요청마다 `load()`하면 매번 리소스 스캔과 객체 생성이 일어나요. 반대로 플러그인을 다시 읽어야 하면 `reload()`나 새 로더를 명시적으로 쓰세요.
- **fat JAR·셰이딩 빌드엔 서비스 파일 병합을 꼭 넣으세요**(🔮). 빌드 파이프라인에 "합친 JAR의 `META-INF/services` 내용 검사"를 두면 배포 후 사고를 막아요.
- **웹앱·플러그인에서 JDBC 드라이버를 직접 등록했다면 내릴 때 해제하세요.** `DriverManager`는 `java.sql`(플랫폼 로더) 쪽에 있어서, 웹앱 로더가 올린 드라이버를 붙잡으면 웹앱 로더 전체가 안 내려가요(15-10). 톰캣이 재배포 때 "registered the JDBC driver … but failed to unregister it"라고 경고하고 강제로 해제하는 이유예요(실측, 🔎 더 깊이). 드라이버는 서버의 공용 라이브러리 폴더에 두거나, 종료 훅에서 `DriverManager.deregisterDriver`를 부르세요.

> [!danger] 🔥 실무 사고 — 운영에서만 로그가 사라졌어요
> **증상**: 새 배포 후 운영 서버의 애플리케이션 로그가 한 줄도 안 남았어요. 표준 오류에 `SLF4J(W): No SLF4J providers were found.`와 "Defaulting to no-operation (NOP) logger implementation"이 한 번 찍혔을 뿐, 예외도 없었어요. 개발 PC에선 로그가 잘 나왔어요.
> **원인**: 빌드를 Maven Shade의 fat JAR로 바꾸면서, 서명 파일(`*.SF`) 때문에 나던 `SecurityException`을 없애려고 필터에 `META-INF/**` 제외를 넣었어요. 이 한 줄이 서명 파일뿐 아니라 **`META-INF/services` 폴더 전체**를 지웠어요. SLF4J 2.x는 백엔드를 `ServiceLoader`로 찾는데(8절), Logback의 `META-INF/services/org.slf4j.spi.SLF4JServiceProvider`가 사라져 공급자가 0개가 됐고, SLF4J는 "아무것도 안 하는 로거"로 조용히 대체했어요. 개발 PC는 IDE가 JAR을 따로 올려서 문제가 없었어요.
> **해결**: 제외 규칙을 `META-INF/*.SF`·`*.DSA`·`*.RSA`로 좁히고, 같은 경로 파일이 덮이지 않게 `ServicesResourceTransformer`를 넣었어요. CI에는 "fat JAR 안의 `META-INF/services/org.slf4j.spi.SLF4JServiceProvider` 내용에 Logback 공급자가 있는지" 검사를 넣고, 앱 시작 시 `LoggerFactory.getILoggerFactory()`의 클래스 이름을 찍어, NOP이면 기동을 실패시키는 점검도 넣었어요.
> **교훈**: SPI의 실체는 **JAR 안의 텍스트 파일 한 줄**이에요. 빌드 도구가 그 파일을 어떻게 다루는지가 런타임 동작을 결정해요. 공급자가 0개일 때 조용히 넘어가는 라이브러리라면 기동 점검으로 막으세요.

### 🎤 면접 포인트

> [!question]- Q. ServiceLoader(SPI)는 어떻게 동작하고, 어디에 쓰이나요?
> **답변 뼈대**: SPI는 인터페이스를 정의해 두고 구현은 다른 JAR이 제공하게 하는 구조입니다. 공급자 JAR은 `META-INF/services/인터페이스완전이름` 파일에 구현 클래스 이름을 적고, 모듈이라면 `module-info`에 `provides … with …`를 씁니다. `ServiceLoader.load(인터페이스)`는 클래스 로더의 리소스에서 그 파일을 모두 찾아, 순회할 때 클래스를 올리고 public 기본 생성자(모듈은 정적 `provider()`도 가능)로 객체를 만들어 캐시합니다. 로더를 주지 않으면 스레드 컨텍스트 로더를 써서, 플러그인처럼 별도 로더가 있으면 로더를 명시해야 합니다. 대표적으로 JDBC 4.0부터 `DriverManager`가 이 방식으로 드라이버를 찾아 `Class.forName`이 필요 없어졌고, `javac`의 어노테이션 프로세서, SLF4J 2.x의 백엔드, 파일 시스템 공급자가 이렇게 잡힙니다.
> **꼬리 질문** → "fat JAR에서 드라이버나 로깅 백엔드가 안 잡히는 이유는?" → 여러 JAR의 같은 경로 서비스 파일이 하나로 덮어써지기 때문입니다. 셰이드 플러그인의 서비스 파일 병합 설정이 필요합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, 리눅스 6.18 x86_64): `SpiLab.java`(준비 단계의 `ToolProvider` `javac`, ① 경로 순서별 생성·출력, ② `stream()`·`type()`·어노테이션, ③ 캐시·`reload`·새 로더, ④ TCCL 0개/2개·`loadInstalled` 0개, ⑤ `fr` 추가, ⑥ 오류 문구 세 가지와 이후 성공, ⑦ 자식 JVM의 `FakeDriver` 초기화 순서·`No suitable driver` 두 경우·`drivers()`, ⑧ 모듈 공급자·`provider()`·`type()`·`exports` 여부·서비스 바인딩·`uses` 없음 오류 문구, ⑨ `ToolProvider`·`FileSystemProvider` 목록), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- `java.util.ServiceLoader` API 문서(JDK 25: 설정 파일 형식, 중복 무시, 모듈 공급자와 `provider()`, `Provider.type()`, 스레드 안전성), `java.sql.DriverManager` API 문서, JDBC 4.0(JSR 221), JEP 261
- 실행 확인(2026-12-23, JDK 25.0.5.1, Maven Shade 3.6.2, Tomcat 11.0.30, pgjdbc 42.7.15, Connector/J 26.10.0): `shade/`의 `Drivers.java`(변환기 없이/넣고 묶은 두 JAR), `TomcatLeak.java`(웹앱을 멈출 때의 경고)
- SLF4J 2.x의 공급자 탐색과 메시지는 21-01에서 실행해 확인. Gradle Shadow의 `mergeServiceFiles()`는 Shadow 플러그인 문서
