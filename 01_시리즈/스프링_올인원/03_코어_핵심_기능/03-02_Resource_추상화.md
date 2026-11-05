---
id: "03-02"
title: "Resource 추상화와 리소스 로딩"
part: "03 코어 핵심 기능 — 컨테이너가 주는 서비스"
track: "코어"
type: chapter
level: 실무
status: 완료
animation: 없음
star: false
verified: 2026-10-22
versions: "Spring Framework 7.0 · Spring Boot 4.1"
tags: [spring, spring/core]
---

# 03-02. Resource 추상화와 리소스 로딩

> [!abstract] 이 장에서 얻는 것
> 🎯 **이 장이 답하는 질문**: `classpath:`, `file:`, `classpath*:`는 무엇이 다를까?
>
> 이 장을 마치면,
> - `Resource`가 파일·클래스패스·URL의 차이를 어떻게 감추는지 설명하고, 상황에 맞는 **구현체를 고를 수 있어요**
> - 위치 문자열의 접두사(`classpath:`·`file:`·`https:`·없음)를 보고 어떤 `Resource`가 만들어질지 **예측할 수 있어요**
> - `classpath:`와 `classpath*:`의 차이를 `ClassLoader`의 `getResource`·`getResources`로 **설명할 수 있어요**
> - JAR로 배포하면 `getFile()`이 실패하는 이유를 알고, **스트림 기반 코드로 고칠 수 있어요**
> - `@Value`·`ResourceLoader`·`ResourcePatternResolver`로 리소스를 **주입받는 코드를 쓸 수 있어요**
>
> ⏱ 35분 · 난이도 🟡 실무 · 선수 지식: [[01-05_클래스로더와_클래스패스|01-05 클래스로더와 클래스패스]], [[03-01_Environment와_프로파일|03-01 @Value]] (몰라도 읽을 수 있어요) · 📌 기준 Spring Framework 7.0 · Boot 4.1 (확인 2026-10-22)

> **한 줄 요약**: 스프링은 어디에 있든 읽을 수 있는 자원을 **`Resource` 하나로 감싸고**, 위치 문자열의 **접두사**를 보고 알맞은 구현체를 골라 줘요. `classpath:`는 **처음 찾은 하나**, `classpath*:`는 **모든 클래스패스 위치에서 전부**예요.

🗺 **지금 어디쯤?** `스프링 코어` › `03 코어 핵심 기능` › **Resource 추상화** — 앞 장에서 설정 **값**이 어디서 와서 코드에 들어오는지 봤어요. 이 장은 설정 파일·템플릿·데이터 파일 같은 **자원 그 자체**를 어디서 어떻게 읽는지 다루고, 다음 장에서는 서로 모르는 컴포넌트끼리 대화하게 하는 **이벤트**로 넘어가요.

---

## 1. 🟢 먼저 알아 둘 용어

| 용어 | 쉬운 뜻 |
|---|---|
| **리소스(resource)** | 프로그램이 읽어 쓰는 코드 밖의 자원. 설정 파일, CSV 데이터, 템플릿, 이미지 같은 것 |
| **클래스패스(classpath)** | JVM이 클래스와 리소스를 찾는 **폴더·JAR 목록**. `src/main/resources`의 파일은 빌드 후 클래스패스 루트에 놓여요 |
| **JAR** | 클래스와 리소스를 묶은 압축 파일. JAR 안의 항목은 디스크의 **파일이 아니에요** |
| **URL · 프로토콜** | 자원의 주소. 앞부분 `file:`, `https:`, `jar:`가 **프로토콜**(가져오는 방법)이에요 |
| **접두사(prefix)** | 스프링 위치 문자열의 머리말. `classpath:menu/menus.csv`의 `classpath:` |
| **핸들(handle)** | 실제 내용이 아니라 "여기 있을 거예요"라는 **주소 꼬리표**. `Resource` 객체가 바로 핸들이에요 |
| **Ant 스타일 패턴** | `*`·`**`·`?`로 여러 경로를 한 번에 가리키는 와일드카드 (4.4 💡) |

---

## 2. 🟢 왜 필요할까 — 이게 없던 시절

☕ **Spring Café**에는 읽어야 할 파일이 여럿 있어요. 앱에 함께 들어가는 **메뉴 초기 데이터**(`menu/menus.csv`), 운영 서버에 따로 두는 **오늘의 배너 문구**(`/opt/cafe/banner.txt`), 본사 서버에 있는 **공지**(`https://hq.example.com/notice.txt`)예요. 스프링 없이 읽으면 이렇게 돼요.

```java
File seed = new File("src/main/resources/menu/menus.csv");               // ① 작업 폴더 기준 경로
InputStream seed2 = getClass().getClassLoader()
        .getResourceAsStream("menu/menus.csv");                             // ② 클래스패스
InputStream banner = Files.newInputStream(Path.of("/opt/cafe/banner.txt")); // ③ 파일 시스템
InputStream notice = URI.create("https://hq.example.com/notice.txt")
        .toURL().openStream();                                              // ④ 원격 URL
```

① IDE에서는 잘 돌지만, 운영 서버에서 `java -jar cafe.jar`로 띄우면 `src/main/resources` 폴더가 **없어서** 실패해요.

문제를 정리하면 넷이에요.

1. **위치마다 API가 다르다** — `File`/`Path`, `ClassLoader`, `URL`. 읽는 코드가 위치를 알아야 해요.
2. **위치를 바꾸려면 코드를 고쳐야 한다** — "개발에선 JAR 안의 기본 메뉴, 운영에선 외부 파일"을 설정으로 바꿀 수 없어요.
3. **개발에선 되고 JAR에선 안 된다** — 폴더에서는 파일이던 리소스가 JAR 안에서는 파일이 아니게 돼요.
4. **여러 JAR의 같은 이름 파일을 다 찾기 어렵다** — 커피·디저트 모듈이 각자 `META-INF/cafe-menu.properties`를 가져도 `ClassLoader#getResource`는 **첫 번째 하나만** 돌려줘요.

**해결 아이디어**: 자원의 **위치는 문자열 하나**(`classpath:menu/menus.csv`, `file:/opt/cafe/banner.txt`)로 표현하고, **읽는 방법은 인터페이스 하나**로 통일하자. 위치 문자열은 설정 파일로 빼면 코드 수정 없이 바꿀 수 있어요.

---

## 3. 🟢 비유로 이해하기

> [!tip] ☕ 카페로 치면
> 바리스타(빈)가 매니저(컨테이너)에게 **재료 요청 쪽지**를 건네요. 쪽지의 머리말이 "**매장 창고**(`classpath:`)", "**동네 마트**(`file:`)", "**본사 택배**(`https:`)" 중 어디서 가져올지 정해요. 매니저는 어디서 가져오든 **똑같은 모양의 재료 꾸러미**(`Resource`)로 건네고, 바리스타는 열어서(`getInputStream()`) 쓰기만 해요.
>
> `classpath:`는 "창고 선반을 앞에서부터 보다가 **처음 찾은 상자 하나**", `classpath*:`는 "본점·분점 **모든 창고**에서 같은 이름의 상자를 **전부**"예요.
>
> JAR 안의 리소스는 **본사에서 밀봉해 보낸 박스 속 재료**예요. 꺼내 쓸 수는 있지만 "이 재료가 매장 선반 몇 번째 칸에 있죠?"(`getFile()`)라고 물으면 대답할 수 없어요. 선반에 올라간 적이 없으니까요.
>
> **비유와 실제가 다른 점**: 꾸러미는 받는 순간 재료가 채워진 게 아니라 **주소만 적힌 껍데기(핸들)**예요. 존재하지 않는 재료라도 꾸러미는 만들어지고(`exists()`가 `false`), **열어 볼 때** 비로소 `FileNotFoundException`이 나요. 그리고 머리말이 **없는** 쪽지를 어디서 찾을지는 매니저의 종류(컨텍스트 구현체)마다 달라요(4.3).

---

## 4. 🟢 핵심 개념과 동작 원리

위치 문자열 하나가 `Resource`가 되는 과정이에요(`DefaultResourceLoader#getResource`, 패턴이면 `PathMatchingResourcePatternResolver`).

```mermaid
flowchart TD
    A["위치 문자열<br>예: classpath:menu/menus.csv"] --> P{"① 등록된<br>ProtocolResolver가<br>처리하나?"}
    P -->|예| PR["그 Resolver가 만든 Resource<br>(Boot의 base64: 등)"]
    P -->|아니오| W{"⑤ classpath*: 이거나<br>* ** ? 패턴?"}
    W -->|예| M["ResourcePatternResolver가<br>Resource[] 여러 개"]
    W -->|아니오| S{"② / 로 시작?"}
    S -->|예| CTX["컨텍스트별 getResourceByPath<br>(클래스패스·파일·서블릿 루트)"]
    S -->|아니오| C{"③ classpath: ?"}
    C -->|예| CP["ClassPathResource"]
    C -->|아니오| U{"④ URL로 해석되나?"}
    U -->|"file:"| FU["FileUrlResource"]
    U -->|"https: jar: …"| UR["UrlResource"]
    U -->|"아니오 (접두사 없음)"| CTX
```

1. **확장 지점 먼저** — 등록된 `ProtocolResolver`가 처리하면 그 결과를 써요(Spring Boot는 `base64:`를 이렇게 추가해요).
2. **`/`로 시작하면 컨텍스트에게** — `getResourceByPath()`로 넘겨요. 이 메서드는 **컨텍스트 종류마다 다르게** 구현돼요.
3. **`classpath:`면 클래스패스** — 접두사를 떼고 `ClassPathResource`를 만들어요.
4. **URL이면 URL** — `file:`이면 `FileUrlResource`, `https:`·`jar:` 등은 `UrlResource`. URL도 아니면(접두사 없는 상대 경로) 2번처럼 `getResourceByPath()`로 가요.
5. **여러 개를 찾는 경우** — `classpath*:`나 `*`·`**`·`?` 패턴이면 `ResourcePatternResolver#getResources()`가 **배열**로 돌려줘요. `ApplicationContext`가 이 인터페이스를 구현해요.

### 4.1 `Resource` — 무엇을 감추나

`Resource`는 `InputStreamSource`(메서드 `getInputStream()` 하나)를 상속한 인터페이스예요. 핵심은 **"어디에 있든 스트림으로는 읽을 수 있다"**는 약속이에요. 나머지는 구현체에 따라 될 수도, 안 될 수도 있어요.

| 메서드 | 하는 일 | 항상 되나? |
|---|---|---|
| `getInputStream()` | 내용을 읽는 **새** 스트림 | 존재하면 거의 항상 (`InputStreamResource`만 한 번) |
| `getContentAsString(Charset)` · `getContentAsByteArray()` | 스트림으로 전부 읽기 (6.0.5+) | 위와 같음 |
| `exists()` · `isReadable()` | 실제로 있는지 / 읽을 수 있는지 | 예 (판정만) |
| `getURL()` · `getURI()` | 주소 | 대부분 |
| `isFile()` · `getFile()` · `getFilePath()` | 디스크 파일로 다루기 (`getFilePath()`는 7.0+) | **아니요** — JAR 안·원격이면 실패 |
| `getDescription()` | 오류 메시지용 설명 (`class path resource [menu/menus.csv]`) | 예 |

### 4.2 대표 구현체

| 구현체 | 무엇을 감싸나 | ☕ Spring Café 예 |
|---|---|---|
| `ClassPathResource` | 클래스패스의 항목 (`ClassLoader`로 찾음) | JAR에 함께 들어간 `menu/menus.csv` |
| `FileSystemResource` | 파일 시스템 경로 (`java.nio.file.Path` 기반, 쓰기 가능) | 운영 서버의 `/opt/cafe/banner.txt` |
| `FileUrlResource` | `file:` URL (쓰기 가능) | `file:/opt/cafe/banner.txt`로 지정했을 때 |
| `UrlResource` | 임의의 URL (`https:`, `jar:` …) | 본사 공지 `https://hq.example.com/notice.txt` |
| `ServletContextResource` | 웹 애플리케이션 루트 기준 경로 (`spring-web`) | WAR의 `/WEB-INF/…` |
| `ByteArrayResource` | 메모리의 바이트 배열 | 테스트용 가짜 메뉴 데이터 |
| `InputStreamResource` | 이미 열린 스트림 — **한 번만** 읽을 수 있음 | 업로드된 파일 스트림을 그대로 넘길 때 |

그 밖에 NIO `Path`용 `PathResource`, 자바 모듈용 `ModuleResource`(6.1+)가 있어요. 쓰기가 필요하면 `WritableResource`(`getOutputStream()`)를 구현한 `FileSystemResource`·`FileUrlResource`·`PathResource`를 써요.

### 4.3 `ResourceLoader`와 접두사 규칙

`ResourceLoader`는 "위치 문자열 → `Resource`"를 해 주는 인터페이스예요(`getResource(String)`). 모든 `ApplicationContext`가 `ResourceLoader`예요.

| 위치 문자열 | 결과 | 설명 |
|---|---|---|
| `classpath:menu/menus.csv` | `ClassPathResource` | 클래스패스 루트 기준. 앞의 `/`는 떼고 찾아요 |
| `file:/opt/cafe/banner.txt` | `FileUrlResource` | 파일 시스템 |
| `https://hq.example.com/notice.txt` | `UrlResource` | 원격. 읽을 때 네트워크 요청 |
| `menu/menus.csv` 또는 `/menu/menus.csv` | **컨텍스트마다 다름** | 아래 표 |

**접두사가 없을 때**가 함정이에요. `getResourceByPath()`의 구현이 컨텍스트마다 달라요.

| 컨텍스트 | 접두사 없는 경로의 기준 |
|---|---|
| `AnnotationConfigApplicationContext`, `GenericApplicationContext` (기본 `DefaultResourceLoader`) | **클래스패스** |
| `FileSystemXmlApplicationContext` | **작업 폴더** — `/`로 시작해도 앞의 `/`를 떼고 상대 경로로 봐요 |
| `GenericWebApplicationContext`, Boot의 `ServletWebServerApplicationContext` | **웹 애플리케이션 루트**(`ServletContext`). Boot는 `ServletContext`가 아직 없으면 클래스패스 |

그래서 Spring Boot 웹 앱에서 `@Value("menu/menus.csv") Resource`라고 쓰면 클래스패스가 아니라 **서블릿 컨텍스트 루트**에서 찾아요. **접두사는 항상 명시**하는 게 안전해요.

### 4.4 `classpath:` vs `classpath*:` 그리고 패턴

클래스패스에는 폴더와 JAR가 **여러 개** 있어요. 같은 경로의 파일이 여러 곳에 있을 수 있어요.

| 위치 문자열 | 찾는 결과 | 내부 동작 |
|---|---|---|
| `classpath:META-INF/cafe-menu.properties` | **첫 번째 하나** | `ClassLoader#getResource` |
| `classpath*:META-INF/cafe-menu.properties` | **모든 위치에서 전부** | `ClassLoader#getResources` |
| `classpath:cafe/**/*-menu.xml` | **첫 번째** `cafe/` 폴더 아래에서만 패턴 매칭 | 루트(`cafe/`)를 `getResource`로 하나만 찾음 |
| `classpath*:cafe/**/*-menu.xml` | **모든** `cafe/` 폴더 아래에서 패턴 매칭 | 루트를 `getResources`로 전부 찾음 |
| `classpath*:*.xml` | JAR **루트**의 파일은 못 찾을 수 있음 | JDK `getResources("")`가 폴더만 돌려줌 (5.1에서 확인) |

`*`는 `classpath*:`에서 **와일드카드가 아니라 "전부"라는 뜻**이에요. 패턴 기호(`*`, `**`)는 경로 쪽에 따로 붙어요. 둘은 독립적이에요.

> [!info]- 💡 잠깐, Ant 스타일 패턴은 어떻게 읽어요?
> 스프링은 경로 패턴에 `AntPathMatcher`를 써요.
> - `?` — 한 글자: `menu?.csv` → `menu1.csv`
> - `*` — 한 폴더 단계 안의 0글자 이상: `menu/*.csv` → `menu/menus.csv` (하위 폴더는 아님)
> - `**` — 0개 이상의 폴더 단계: `cafe/**/*.xml` → `cafe/a.xml`, `cafe/x/y/b.xml`
>
> 패턴이 시작되기 **전의 고정된 앞부분**(`cafe/`)이 '루트 폴더'가 돼요. 스프링은 루트를 먼저 찾고, 그 아래를 폴더면 파일 시스템으로, JAR면 JAR 항목 목록으로 훑어요. 컴포넌트 스캔도 이 방식으로 `classpath*:cafe/**/*.class`를 찾아요([[02-06_컴포넌트_스캔|02-06]]).

---

## 5. 🟡 코드로 보기

> 5.2·5.3은 같은 패키지에 있다고 가정하고 `package`·`import`는 생략했어요.

### 5.1 순수 Java로 보는 `classpath:` vs `classpath*:`

스프링의 두 접두사는 결국 JDK `ClassLoader`의 두 메서드예요. 커피 모듈(폴더)과 디저트 모듈(JAR)이 **같은 이름**의 파일을 가진 상황을 만들어 직접 확인해 볼게요.

```java
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;

public class ClasspathStar {
    static String base;

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("cafe");
        base = dir.toUri().toURL().toString();

        // ① 커피 모듈: 폴더 (IDE에서 실행할 때의 build/classes 같은 곳)
        Path coffee = dir.resolve("coffee-classes");
        Files.createDirectories(coffee.resolve("META-INF"));
        Files.writeString(coffee.resolve("META-INF/cafe-menu.properties"), "menu=아메리카노");

        // ② 디저트 모듈: JAR 파일 (의존성으로 들어온 라이브러리 같은 곳)
        Path dessert = dir.resolve("dessert.jar");
        try (var jar = new JarOutputStream(Files.newOutputStream(dessert))) {
            jar.putNextEntry(new JarEntry("META-INF/cafe-menu.properties"));
            jar.write("menu=치즈케이크".getBytes(StandardCharsets.UTF_8));
            jar.closeEntry();
        }

        URL[] classpath = {coffee.toUri().toURL(), dessert.toUri().toURL()};
        try (var cl = new URLClassLoader(classpath, null)) {                    // ③ 부모 없이 두 곳만
            String name = "META-INF/cafe-menu.properties";

            System.out.println("getResource  → " + shorten(cl.getResource(name)));      // ④ = classpath:

            List<URL> all = Collections.list(cl.getResources(name));                    // ⑤ = classpath*:
            System.out.println("getResources → " + all.size() + "개");
            for (URL url : all) {
                try (var in = url.openStream()) {
                    System.out.println("  " + shorten(url) + " : "
                            + new String(in.readAllBytes(), StandardCharsets.UTF_8));
                }
            }

            List<URL> roots = Collections.list(cl.getResources(""));                   // ⑥ 루트("")를 물으면?
            System.out.println("getResources(\"\") → " + roots.size() + "개 " + roots.stream().map(ClasspathStar::shorten).toList());
        }
    }

    static String shorten(URL url) {
        return url.toString().replace(base, "file:…/");
    }
}
// 출력 (java -Dstdout.encoding=UTF-8 ClasspathStar.java, JDK 21에서 실행. 임시 폴더 경로는 …로 줄임):
// getResource  → file:…/coffee-classes/META-INF/cafe-menu.properties
// getResources → 2개
//   file:…/coffee-classes/META-INF/cafe-menu.properties : menu=아메리카노
//   jar:file:…/dessert.jar!/META-INF/cafe-menu.properties : menu=치즈케이크
// getResources("") → 1개 [file:…/coffee-classes/]
```

①②③ 내 리소스 폴더와 의존성 JAR만 있는 클래스패스를 흉내 냈어요(부모 로더 `null`).
④ `getResource`는 클래스패스 순서상 **첫 번째**만 돌려주고, 디저트 메뉴는 조용히 무시돼요. 이게 `classpath:`예요.
⑤ `getResources`는 **모든 위치**를 돌려줘요(JAR 안은 `jar:file:…!/…` URL). 이게 `classpath*:`예요.
⑥ 루트(`""`)를 물으면 **폴더만** 나오고 JAR는 빠져요. `classpath*:*.xml`이 JAR 루트를 놓칠 수 있다는 경고의 원인이에요(스프링의 보완책은 8장 🔬 2).

### 5.2 스프링 최소 예제 — 접두사가 구현체를 고른다

```java
public class ResourceLoaderDemo {
    public static void main(String[] args) {
        ResourceLoader loader = new DefaultResourceLoader();                     // ① 컨텍스트 없이도 사용 가능
        String[] locations = {
                "classpath:menu/menus.csv",
                "file:/opt/cafe/banner.txt",
                "https://hq.example.com/notice.txt",
                "menu/menus.csv"
        };
        for (String location : locations) {
            Resource resource = loader.getResource(location);                    // ② 아직 아무것도 읽지 않음
            System.out.println(location + " → " + resource.getClass().getSimpleName());
        }
    }
}
// 출력 (DefaultResourceLoader#getResource 분기로 계산):
// classpath:menu/menus.csv → ClassPathResource
// file:/opt/cafe/banner.txt → FileUrlResource
// https://hq.example.com/notice.txt → UrlResource
// menu/menus.csv → ClassPathContextResource
```

① `DefaultResourceLoader`는 `spring-core`에 있어서 컨테이너 없이도 써요. 모든 `ApplicationContext`가 이 클래스를 상속(또는 위임)해요.
② `getResource()`는 **핸들만** 만들어요. 파일이 없어도 예외 없이, `exists()`나 `getInputStream()`을 부를 때 확인해요.
마지막 줄의 `ClassPathContextResource`는 `DefaultResourceLoader` 안의 `ClassPathResource` 하위 클래스예요. `new FileSystemResourceLoader()`로 바꾸면 이 줄이 `FileSystemContextResource`(작업 폴더 기준)가 돼요.

### 5.3 ☕ Spring Café 실무 — 주입받고, 스트림으로 읽고, 모듈마다 모으기

```java
@Component
public class MenuSeedLoader implements ApplicationRunner {
    private final Resource seed;

    public MenuSeedLoader(
            @Value("${cafe.menu.seed:classpath:menu/menus.csv}") Resource seed) {   // ① 위치는 설정으로
        this.seed = seed;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        if (!seed.exists()) {                                                    // ② 핸들이니 존재 확인
            throw new IllegalStateException("메뉴 초기 데이터가 없어요: " + seed.getDescription());
        }
        String csv = seed.getContentAsString(StandardCharsets.UTF_8);            // ③ 스트림 기반 — JAR에서도 OK
        csv.lines().skip(1).forEach(line -> System.out.println("메뉴 등록: " + line));
    }
}

@Component
public class MenuExtensionLoader {
    private final ResourcePatternResolver resolver;

    public MenuExtensionLoader(ResourcePatternResolver resolver) {               // ④ 컨텍스트가 주입됨
        this.resolver = resolver;
    }

    public Map<String, Integer> loadAll() throws IOException {
        Map<String, Integer> menus = new LinkedHashMap<>();
        Resource[] files = resolver.getResources("classpath*:META-INF/cafe/*-menu.properties"); // ⑤
        for (Resource file : files) {
            Properties props = new Properties();
            try (InputStream in = file.getInputStream()) {                       // ⑥ 매번 새 스트림, 꼭 닫기
                props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
            props.forEach((name, price) -> menus.put((String) name, Integer.parseInt((String) price)));
        }
        return menus;
    }
}
```

```properties
# application.properties — 운영에서만 외부 파일로 교체
cafe.menu.seed=file:/opt/cafe/menus.csv
```

① 스프링이 `@Value` 문자열을 `Resource`로 바꿔 줘요. 기본값은 JAR 안의 `classpath:` 파일이고, 운영에서는 설정 한 줄로 `file:` 위치로 바뀌어요. **코드는 그대로**예요.
② 핸들이라 위치가 틀려도 주입은 성공해요. 시작할 때 `exists()`로 확인하면 "주문 때 처음 터지는" 일을 막아요.
③ `getContentAsString()`은 `getInputStream()`을 써서 폴더·JAR·원격 어디서나 동작해요.
④ `ResourcePatternResolver`(또는 `ResourceLoader`)로 주입받으면 **현재 `ApplicationContext`**가 들어와요. 컨텍스트가 `prepareBeanFactory()`에서 `ResourceLoader`를 주입 가능한 의존성으로 등록해 두기 때문이에요([[02-16_refresh_완전_해부|02-16]]).
⑤ 커피·디저트·시즌 모듈 JAR의 `coffee-menu.properties`, `dessert-menu.properties`…가 **전부** 모여요. 패턴 앞에 루트 폴더(`META-INF/cafe/`)가 있어 JAR 안에서도 안전해요.
⑥ `getInputStream()`은 호출할 때마다 **새 스트림**을 열어요. 연 사람이 닫아야 하니 `try-with-resources`로 감싸요.

`Resource[]`를 바로 주입받을 수도 있어요. `@Value("classpath*:META-INF/cafe/*-menu.properties") Resource[] files`라고 쓰면 스프링이 패턴을 풀어 배열로 넣어 줘요.

> [!example] 🧪 직접 해보기
> 1. Boot 프로젝트에 `src/main/resources/menu/menus.csv`를 만들고 5.3의 `MenuSeedLoader`를 넣어 실행해 보세요. 첫 줄(헤더)을 뺀 메뉴가 찍혀요.
> 2. `run()`에 `System.out.println(seed.getURL());`을 넣고 **IDE 실행**과 **`bootJar` 후 `java -jar`**를 비교해 보세요. IDE는 `file:…/build/resources/main/menu/menus.csv`, 실행 JAR는 `jar:nested:…!/BOOT-INF/classes/!/menu/menus.csv` 꼴이에요. `seed.getFile()`도 찍어 보면 실행 JAR에서만 실패해요(7장 함정 1).

---

## 6. 🟡 흔한 오해 바로잡기

> [!failure] ❌ 오해 1: "`classpath*:`의 `*`는 와일드카드다"
> **왜 그렇게 생각하기 쉬울까?** `*`는 어디서나 "아무거나"라는 뜻으로 쓰니까요.
> ✅ **사실**: `classpath*:`의 `*`는 **"모든 클래스패스 위치에서"**라는 뜻이에요. 패턴이 하나도 없는 `classpath*:META-INF/cafe-menu.properties`도 의미가 있어요(같은 이름 파일 **전부**). 내부적으로 `ClassLoader#getResources`를 불러요(5.1의 ⑤). 패턴 기호 `*`·`**`는 경로 부분에 별도로 쓰는 것이고, 접두사와 조합할 수 있을 뿐이에요.

> [!failure] ❌ 오해 2: "`Resource`를 주입받았으니 파일이 있는 것이다"
> **왜 그렇게 생각하기 쉬울까?** `File` 객체처럼 "그 파일 자체"를 들고 있다고 느껴서요.
> ✅ **사실**: `Resource#exists()` 자바독은 "`Resource` 핸들의 존재는 유효한 설명자라는 것만 보장한다"고 적어요. 위치에 오타가 나도 주입은 성공하고, 읽을 때 `FileNotFoundException`(`class path resource [menu/menu.csv] cannot be opened because it does not exist`)이 나요.

> [!failure] ❌ 오해 3: "`/`로 시작하는 경로는 항상 절대 경로다"
> **왜 그렇게 생각하기 쉬울까?** 리눅스에서 `/`는 파일 시스템 루트니까요.
> ✅ **사실**: 접두사가 없으면 **컨텍스트의 `getResourceByPath()`**가 정해요(4.3 표). `FileSystemXmlApplicationContext`는 앞의 `/`를 떼고 **작업 폴더 기준 상대 경로**로 봐요 — 레퍼런스 문서의 'FileSystemResource Caveats'가 바로 이 경고예요. 파일 시스템 절대 경로를 원하면 `file:/opt/cafe/banner.txt`처럼 `file:`을 붙이세요.

---

## 7. 🟡 실무 함정과 베스트 프랙티스

> [!warning] ⚠️ 함정 1: IDE에서는 되는데 `java -jar`에서 `FileNotFoundException`
> **증상**: 로컬에서는 잘 읽히던 메뉴 파일이 배포 후 시작 시점에 실패해요.
> ```
> java.io.FileNotFoundException: class path resource [menu/menus.csv] cannot be resolved to absolute file path
> because it does not reside in the file system: jar:nested:/app/cafe.jar/!BOOT-INF/classes/!/menu/menus.csv
> ```
> **원인**: `getFile()`은 URL 프로토콜이 `file:`일 때만 `File`을 만들 수 있어요(`ResourceUtils#getFile`). IDE에서는 리소스가 `build/resources/main` **폴더**에 있어 `file:`이지만, Boot 실행 JAR에서는 **JAR 안의 JAR 항목**이라 `jar:` URL이에요. JDK 수준에서 왜 그런지는 [[01-05_클래스로더와_클래스패스|01-05]] 5.4에서 직접 실행해 봤어요.
> **해결**: ⓐ `getInputStream()`·`getContentAsString()`처럼 **스트림으로** 읽어요. ⓑ 꼭 `File`이 필요한 라이브러리라면 임시 파일로 복사해 넘겨요(`Files.copy(resource.getInputStream(), tmp, REPLACE_EXISTING)`). ⓒ 운영 중 바뀌는 파일은 처음부터 JAR 밖에 두고 `file:`로 지정해요.

> [!warning] ⚠️ 함정 2: 패턴이 리소스 일부만 찾는다
> **증상**: 모듈 JAR마다 넣은 `*-menu.xml`이 한 모듈 것만 읽히거나, JAR 안의 것은 아예 안 읽혀요.
> **원인**: ⓐ `classpath:cafe/**/*-menu.xml`은 루트 `cafe/`를 **하나만** 찾아요. ⓑ `classpath*:*-menu.xml`처럼 루트 폴더 없이 시작하면 JAR 루트를 놓칠 수 있어요(5.1의 ⑥).
> **해결**: **`classpath*:`** + 패턴 앞에 **고정 폴더 최소 하나**(`classpath*:META-INF/cafe/*-menu.xml`). 레퍼런스 문서도 JAR에서 오는 와일드카드 해석은 실제 배포 환경에서 꼭 테스트하라고 권해요.

> [!warning] ⚠️ 함정 3: `InputStreamResource`를 두 번 읽기
> **증상**: 업로드 스트림을 `InputStreamResource`로 감싸 넘겼더니 `IllegalStateException: InputStream has already been read …`.
> **원인**: `InputStreamResource`는 `spring-core` 구현체 가운데 유일하게 `isOpen()`이 `true`로, 스트림을 **한 번만** 줘요. 응답 크기를 재려고 한 번 읽어도 그 한 번이 소모돼요.
> **해결**: 여러 번 읽어야 하면 `ByteArrayResource`나 파일 기반 구현체를 쓰세요.

**베스트 프랙티스**

- **접두사는 항상 명시**해요. 같은 `menu/menus.csv`가 테스트 컨텍스트에서는 클래스패스, Boot 웹 앱에서는 서블릿 루트로 해석될 수 있어요.
- **읽기는 스트림으로, 위치는 설정으로**. `getFile()`은 `isFile()`로 확인한 뒤에만, 위치는 `@Value("${…:classpath:…}") Resource`로.
- **여러 모듈에서 모을 땐 `classpath*:` + 루트 폴더 있는 패턴**. 파일 이름에 모듈 이름을 넣으면 어느 JAR에서 왔는지 추적하기 쉬워요.
- **원격 `UrlResource`는 신중히**. `https:` 리소스는 읽을 때마다 네트워크 요청이고, 스프링은 타임아웃을 따로 걸지 않아요(타임아웃용 훅 `customizeConnection(HttpURLConnection)`이 기본은 빈 메서드). 운영 API 호출이라면 HTTP 클라이언트([[07-01_HTTP_클라이언트_지도|07-01]])를 쓰세요.

---

## 8. 🔴 깊이 파기 — 내부 구현

**Spring Framework 7.0.9 · Boot 4.1.1 소스**로 위치 문자열이 `Resource`가 되기까지를 따라가 볼게요.

> [!info]- 🔬 소스 코드로 확인 1 — `DefaultResourceLoader#getResource()`의 분기 (펼치기)
> 4장의 그림이 그대로 코드예요.
> ```java
> for (ProtocolResolver protocolResolver : getProtocolResolvers()) {   // ① 확장 지점 (4.3+)
>     Resource resource = protocolResolver.resolve(location, this);
>     if (resource != null) return resource;
> }
> if (location.startsWith("/")) return getResourceByPath(location);    // ② 컨텍스트별
> else if (location.startsWith(CLASSPATH_URL_PREFIX))                   // ③ "classpath:"
>     return new ClassPathResource(location.substring(CLASSPATH_URL_PREFIX.length()), getClassLoader());
> try {
>     URL url = ResourceUtils.toURL(location);                          // ④ URI → URL 시도
>     return (ResourceUtils.isFileURL(url) ? new FileUrlResource(url) : new UrlResource(url));
> } catch (MalformedURLException ex) {
>     return getResourceByPath(location);                               // 접두사 없는 상대 경로
> }
> ```
> (가독성을 위해 중괄호를 줄였어요.) `getResourceByPath()`를 재정의한 컨텍스트 목록이 4.3의 표예요. Boot의 `ProtocolResolverApplicationContextInitializer`는 `spring.factories`의 `ProtocolResolver`(기본 `Base64ProtocolResolver`: `base64:` → `ByteArrayResource`)를 `addProtocolResolver()`로 붙여요.
>
> 📁 `spring-core/.../core/io/DefaultResourceLoader.java`, `.../util/ResourceUtils.java`, `spring-web/.../support/GenericWebApplicationContext.java`, `spring-boot/.../io/ProtocolResolverApplicationContextInitializer.java`

> [!info]- 🔬 소스 코드로 확인 2 — `PathMatchingResourcePatternResolver#getResources()` (펼치기)
> `AbstractApplicationContext`는 생성자에서 `getResourcePatternResolver()`로 이 리졸버를 만들어 두고 `getResources()`를 위임해요.
> - **`classpath*:` + 패턴 없음** → 모듈 경로 검색(`findAllModulePathResources`, 6.0+) 뒤 `findAllClassPathResources()` → `doFindAllClassPathResources()`가 `cl.getResources(path)`의 URL을 전부 `Resource`로 바꿔요. 경로가 빈 문자열이면 `addAllClassLoaderJarRoots()`로 `URLClassLoader`의 JAR와 `java.class.path`를 추가로 뒤져 5.1 ⑥의 JDK 한계를 메워요.
> - **패턴 있음** → `findPathMatchingResources()`가 `determineRootDir()`로 고정된 앞부분(`classpath*:META-INF/cafe/`)을 떼어 **`getResources(rootDir)`를 재귀 호출**해요. 루트가 `classpath:`면 하나, `classpath*:`면 전부가 되는 이유예요(함정 2의 ⓐ). 루트마다 JAR면 `doFindPathMatchingJarResources()`, 폴더면 `doFindPathMatchingFileResources()`로 훑어요. 루트 탐색 결과는 `rootDirCache`에 캐시되고 6.2부터 `clearCache()`로 비울 수 있어요.
>
> 📁 `spring-core/.../core/io/support/PathMatchingResourcePatternResolver.java`

> [!info]- 🔬 소스 코드로 확인 3 — `@Value("classpath:…") Resource`가 변환되는 길 (펼치기)
> 1. `DefaultListableBeanFactory#doResolveDependency()`가 `@Value` 문자열의 `${…}`·`#{…}`를 풀고 `TypeConverter#convertIfNecessary()`로 `Resource`에 맞춰요.
> 2. 변환기는 컨텍스트가 `prepareBeanFactory()`에서 등록한 **`ResourceEditorRegistrar`**의 `PropertyEditor`예요. `Resource`·`File`·`Path`·`InputStream`·`URL`에는 `ResourceEditor` 계열, 컨텍스트가 `ResourcePatternResolver`면 `Resource[]`에 `ResourceArrayPropertyEditor`를 둬요.
> 3. `ResourceEditor#setAsText()`가 `resourceLoader.getResource(location)`을 불러요. 이 로더가 **바로 그 `ApplicationContext`**라서 4.3의 "컨텍스트마다 다른 해석"이 여기도 적용돼요.
>
> 등록은 `overrideDefaultEditor()`라 '기본 편집기' 취급이에요. 그래서 `ConversionService`가 같은 변환을 지원하면 그쪽이 먼저예요 — 이 우선순위는 [[03-04_타입_변환|03-04]]에서 이어서 봐요.
>
> 📁 `spring-beans/.../support/ResourceEditorRegistrar.java`, `spring-core/.../core/io/ResourceEditor.java`, `spring-beans/.../TypeConverterDelegate.java`

> [!info]- 🔬 설계 의도 — 왜 `java.net.URL`을 그대로 쓰지 않았을까 (펼치기)
> - **URL로는 부족했다**: 레퍼런스 문서는 클래스패스나 `ServletContext` 기준 자원을 위한 표준 `URL` 구현이 없고, `URL`에는 존재 여부를 확인하는 메서드도 없다는 점을 `Resource`가 생긴 이유로 들어요.
> - **내용이 아니라 설명자**: 읽기 전까지 I/O가 없어서, 수많은 설정 위치를 가볍게 들고 다니다 필요할 때만 열어요.
> - **스트림만 필수**: 계약의 중심을 `getInputStream()`에 두고 `getFile()`은 "될 때만"으로 남겨, 폴더·JAR·원격·메모리가 같은 API로 섞여요.

---

## 9. 🔴 버전별 변화와 설계 역사

> [!note] 🕰 버전별 차이
> | 시기 | 변화 | 의미 |
> |---|---|---|
> | Spring 1.0 (2004) | `Resource`, `ResourceLoader`, `ClassPathResource`, `FileSystemResource`, `ResourcePatternResolver`(1.0.2) | XML 설정 파일을 어디서든 읽기 위한 출발점 |
> | Spring 4.0 · 4.3 · 5.0.2 | `PathResource` · `ProtocolResolver` · `FileUrlResource` | NIO 경로, 사용자 정의 접두사, 쓰기 가능한 `file:` URL |
> | Spring 6.0 | `classpath*:`가 **모듈 경로를 먼저** 검색 | JPMS로 배포한 앱 지원 |
> | Spring 6.0.5 | `getContentAsString()`·`getContentAsByteArray()` | 스트림 읽기 보일러플레이트 제거 |
> | Spring 6.1 | `ModuleResource` | 모듈 안 리소스 |
> | Boot 3.2 | 새 실행 JAR 로더와 `nested:` URL (`jar:nested:…!/BOOT-INF/classes/!/…`) | 실행 JAR 안 리소스 URL 모양이 바뀜 |
> | **Spring 7.0** | `Resource#getFilePath()` 추가 | 기본 파일 시스템 밖(zip 등)의 `Path`까지 일관되게 |

---

## 10. 🧠 기억 고리

> [!summary] 한 장 요약
> - **`Resource`** = 위치를 감춘 자원 **핸들**. `getInputStream()`은 어디서나, `getFile()`은 파일 시스템일 때만.
> - **접두사가 구현체를 고른다**: `classpath:` → `ClassPathResource`, `file:` → `FileUrlResource`, `https:` → `UrlResource`, **없음 → 컨텍스트마다 다름**.
> - **`classpath:` = `getResource`(첫 하나), `classpath*:` = `getResources`(전부)**. 패턴은 루트 폴더를 하나 이상 두고 시작해요.
> - JAR 안은 파일이 아니에요 → **스트림으로 읽기**, 위치는 `@Value("${…}") Resource`로 설정에서.
> - 🔑 **한 문장 암기**: "**쪽지엔 머리말, 꺼낼 땐 스트림, 전부 모을 땐 별표.**"

🔗 **연결 고리**
- 이 장이 기대는 개념: [[01-05_클래스로더와_클래스패스|01-05 클래스로더·JAR]], [[02-03_BeanFactory와_ApplicationContext|02-03 ApplicationContext = ResourcePatternResolver]], [[03-01_Environment와_프로파일|03-01 @Value와 플레이스홀더]]
- 이 장을 기반으로 하는 개념: [[02-06_컴포넌트_스캔|02-06 classpath*: 스캔]] → [[03-04_타입_변환|03-04 문자열 → 타입 변환]] → [[05-05_자동_구성의_원리|05-05 모든 JAR의 imports 읽기]] → [[05-07_외부_설정과_우선순위|05-07 외부 설정 파일 위치]] → [[16-05_실행_가능한_JAR_구조|16-05 실행 JAR 구조]]

---

## 11. 🏋️ 연습 문제

**문제 1. (출력 예측)** 아래 코드의 출력은? (`new AnnotationConfigApplicationContext()`는 기본 `DefaultResourceLoader` 동작을 써요.)

```java
var context = new AnnotationConfigApplicationContext();
System.out.println(context.getResource("classpath:/menu/menus.csv").getClass().getSimpleName());
System.out.println(context.getResource("/menu/menus.csv").getClass().getSimpleName());
System.out.println(context.getResource("jar:file:/app/dessert.jar!/menu.csv").getClass().getSimpleName());
```

> [!success]- 정답과 해설
> ```
> ClassPathResource
> ClassPathContextResource
> UrlResource
> ```
> 첫 줄은 `classpath:` 분기(앞의 `/`는 `ClassPathResource`가 떼요), 둘째 줄은 `/`로 시작해 `getResourceByPath()` → `ClassPathContextResource`, 셋째 줄은 URL이지만 프로토콜이 `jar`라서 `UrlResource`예요.

**문제 2. (버그 찾기)** 아래 코드는 IDE에서는 잘 되는데, 실행 JAR로 배포하면 시작이 실패해요. 원인과 고친 코드를 말해 보세요.

```java
@Component
public class ReceiptTemplate {
    private final String template;

    public ReceiptTemplate(@Value("classpath:templates/receipt.txt") Resource resource) throws IOException {
        this.template = Files.readString(resource.getFile().toPath());
    }
}
```

> [!success]- 정답과 해설
> 실행 JAR 안의 리소스는 `jar:nested:…` URL이라 `getFile()`이 `FileNotFoundException`(`… does not reside in the file system`)을 던져요. 스트림 기반으로 바꾸세요.
> ```java
> this.template = resource.getContentAsString(StandardCharsets.UTF_8);
> ```
> `getFilePath()`(7.0)로 바꿔도 해결되지 않아요. 기본 구현이 `getFile().toPath()`라서 같은 이유로 실패해요.

**문제 3. (설계 선택)** Spring Café를 모듈로 나눴어요. `cafe-coffee.jar`, `cafe-dessert.jar`, `cafe-season.jar`가 각각 `META-INF/cafe/<모듈>-menu.properties`를 가져요. 아래 위치 문자열 중 세 파일을 **모두** 안정적으로 찾는 것은?
- (A) `classpath:META-INF/cafe/*-menu.properties`
- (B) `classpath*:*-menu.properties`
- (C) `classpath*:META-INF/cafe/*-menu.properties`

> [!success]- 정답과 해설
> **(C)** 예요. (A)는 루트 `META-INF/cafe/`를 `getResource`로 **하나만** 찾으니 첫 번째 JAR의 파일만 나와요. (B)는 경로가 틀렸을 뿐 아니라, 루트 폴더 없이 패턴을 시작해서 JAR 루트를 못 찾을 수 있어요. (C)는 모든 위치의 `META-INF/cafe/`를 찾은 뒤 각 JAR 안에서 패턴을 매칭해요.

---

## 12. 🎤 면접 질문

> [!question]- Q. 스프링의 `Resource` 추상화는 왜 필요하고, 무엇을 제공하나요?
> `Resource`는 클래스패스·파일 시스템·URL·서블릿 컨텍스트처럼 **위치가 다른 자원을 하나의 인터페이스로** 다루게 해 주는 추상화입니다. JDK `URL`로는 클래스패스 같은 위치를 표준 방식으로 표현하거나 존재 여부를 확인하기 어려웠기 때문입니다. 핵심 계약은 `getInputStream()`이고 `getFile()` 등은 구현체가 지원할 때만 동작합니다. 위치는 `classpath:`·`file:` 같은 접두사로 고르므로, `@Value("${cafe.menu.seed:classpath:menu/menus.csv}") Resource`처럼 받으면 운영에서 설정만으로 외부 파일로 바꿀 수 있습니다.
>
> ↳ **꼬리 질문**: 접두사 없이 `"config/menu.xml"`이라고 쓰면? → 컨텍스트의 `getResourceByPath()`가 정합니다. `AnnotationConfigApplicationContext`는 클래스패스, `FileSystemXmlApplicationContext`는 작업 폴더, 웹 컨텍스트는 웹 애플리케이션 루트입니다.
>
> ↳ **꼬리 질문**: `Resource` 객체가 있으면 파일이 존재한다고 볼 수 있나요? → 아닙니다. 핸들일 뿐이라 `exists()`로 확인해야 하고, 없으면 읽는 시점에 `FileNotFoundException`이 납니다.

> [!question]- Q. `classpath:`와 `classpath*:`의 차이는요?
> `classpath:`는 `ClassLoader#getResource`처럼 클래스패스 순서상 **첫 번째로 찾은 하나**만, `classpath*:`는 `ClassLoader#getResources`로 **모든 폴더·JAR에서 같은 경로를 전부** 찾습니다. 여러 모듈 JAR에 같은 이름의 설정 파일이 흩어져 있을 때 `classpath*:`가 필요하고, 컴포넌트 스캔이나 Boot의 자동 구성 목록 읽기도 같은 원리입니다.
>
> ↳ **꼬리 질문**: `classpath*:*.xml`은 왜 위험한가요? → JDK `getResources("")`가 JAR 루트를 돌려주지 않아 JAR 루트의 파일을 놓칠 수 있습니다. 패턴 앞에 고정 폴더를 하나 이상 두는 게 안전합니다.
> ↳ **꼬리 질문**: `classpath:` + 패턴은요? → 패턴 앞의 루트 폴더를 하나만 찾으므로, 같은 패키지가 여러 JAR에 있으면 일부만 매칭됩니다.

> [!question]- Q. 실행 JAR로 배포한 뒤 `resource.getFile()`이 실패하는 이유와 해결책은요?
> JAR 안의 항목은 파일 시스템의 파일이 아니라 `jar:` URL로 가리키는 압축 항목이고, `getFile()`은 URL 프로토콜이 `file`일 때만 `File`을 만들 수 있기 때문입니다. IDE에서는 리소스가 빌드 폴더에 있어 성공하니 배포 후에야 드러납니다. `getInputStream()`·`getContentAsString()`으로 읽고, 꼭 파일이 필요하면 임시 파일로 복사합니다.
>
> ↳ **꼬리 질문**: `@Value("classpath:…") Resource`는 어떻게 문자열에서 객체가 되나요? → 컨텍스트가 등록한 `ResourceEditorRegistrar`의 `ResourceEditor`가 `ApplicationContext#getResource()`를 호출해 만듭니다.

---

## ✅ 셀프 체크

- [ ] `Resource`가 감추는 것과, `getInputStream()`·`getFile()`의 지원 범위 차이를 설명할 수 있다
- [ ] `classpath:`·`file:`·`https:`·접두사 없음이 각각 어떤 구현체가 되는지 예측할 수 있다
- [ ] `classpath:`와 `classpath*:`의 차이를 `getResource`/`getResources`로 설명하고, 안전한 패턴을 고를 수 있다
- [ ] 실행 JAR에서 `getFile()`이 실패하는 이유를 말하고 스트림 기반으로 고칠 수 있다
- [ ] `@Value`로 `Resource`·`Resource[]`를, 생성자로 `ResourcePatternResolver`를 주입받는 코드를 쓸 수 있다

## 📚 참고 자료

- [Spring Framework Reference — Resources](https://docs.spring.io/spring-framework/reference/core/resources.html) — 접두사 표, `classpath*:`와 이식성 경고, `FileSystemResource` 주의점, `@Value`로 `Resource`·`Resource[]` 주입 — 확인 2026-10-22
- 소스 대조: `spring-framework` v7.0.9 — `Resource`, `DefaultResourceLoader`, `ClassPathResource`, `FileUrlResource`, `UrlResource`, `InputStreamResource`, `ResourceUtils`, `PathMatchingResourcePatternResolver`, `ResourceEditor`, `ResourceEditorRegistrar`, `AbstractApplicationContext`, `FileSystemXmlApplicationContext`, `GenericWebApplicationContext`, `TypeConverterDelegate` / `spring-boot` v4.1.1 — `ServletWebServerApplicationContext`, `ProtocolResolverApplicationContextInitializer`, `Base64ProtocolResolver`, `NestedLocation`, `JarUrl`
- 실행 확인: `ClasspathStar.java` (JDK 21)

---

⬅️ 이전: [[03-01_Environment와_프로파일|03-01 Environment · Profile · PropertySource · @Value]] · 🗺 [[03-00_코어_핵심_기능_개요|파트 지도]] · ➡️ 다음: [[03-03_애플리케이션_이벤트|03-03 애플리케이션 이벤트]]
