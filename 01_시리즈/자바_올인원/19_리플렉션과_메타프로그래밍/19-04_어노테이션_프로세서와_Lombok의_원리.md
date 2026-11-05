---
id: "19-04"
title: 어노테이션 프로세서와 Lombok의 원리
part: "[[19-00_리플렉션과_메타프로그래밍_지도]]"
level: 4
since: "6"
checked_jdk: 25
status: review
prereq: ["[[19-03_어노테이션_심화]]", "[[02-08_자바_프로그램의_일생]]"]
aliases: [어노테이션 프로세서, annotation processor, APT, JSR 269, AbstractProcessor, RoundEnvironment, Filer, Messager, 처리 라운드, processing round, -processor, -processorpath, -proc:full, -proc:none, 코드 생성, Lombok, 롬복, 구문 트리, AST, Compiler Tree API, com.sun.source, TreeMaker, JCTree, MapStruct, AutoValue, Dagger, delombok]
tags: [java/annotation, java/tools, level/4, interview]
---

# 19-04. 어노테이션 프로세서와 Lombok의 원리 — 컴파일러 안에서 일하기

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(19-03) 어노테이션을 **실행 중에** 리플렉션으로 읽었어요. 하지만 `@Retention(SOURCE)` 어노테이션(`@Override`)처럼 실행 중엔 없는 꼬리표도 일을 해요. 컴파일러가 읽으니까요.
> **이 노트**에서는 컴파일러에 끼워 넣는 플러그인, **어노테이션 프로세서**를 세 개 직접 만들어요. 첫째는 레코드에 `@GenBuilder`를 붙이면 `PointBuilder.java`를 새로 만들어요. 생성된 파일 때문에 컴파일이 **세 라운드** 돌았어요. 둘째는 `@Immutable` 클래스의 `final` 아닌 필드를 찾아 **컴파일 오류**로 막았어요. 셋째는 Lombok처럼 **컴파일 중인 코드의 구문 트리를 고쳐**, 소스에 없는 `println`을 메서드 맨 앞에 넣었어요. 셋째만은 javac 내부 API가 필요해서, 옵션 없이 돌리자 `IllegalAccessError`로 javac가 멈췄어요. 그리고 JDK 23부터는 클래스 경로에 프로세서가 있어도 **저절로 돌지 않았어요**.
> **다음**은 실행 중에 클래스를 만들어 메서드 호출을 가로채는 동적 프록시예요: [[19-05_동적_프록시|19-05 동적 프록시]]
>
> **본편** 약 35분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🔥 Lv4

## 1. 한 문장으로, 그리고 비유

> **어노테이션 프로세서는 javac가 소스를 읽은 뒤 바이트코드를 만들기 전에 불러 주는 플러그인이에요. 공개 API(JSR 269)로는 코드를 읽고, 새 소스 파일을 만들고, 오류·경고를 낼 수 있지만, 이미 있는 코드를 고칠 수는 없어요. Lombok은 javac 내부의 구문 트리를 직접 고치는 방식으로 그 선을 넘어요.**

> [!tip] 🏭 자바 공장 비유 — 설계 검토실의 보조원
> 설계도(소스)가 공장(컴파일러)에 들어오면, 제조에 들어가기 전에 **검토실**을 거쳐요. 검토실에는 보조원(프로세서)들이 앉아 있어요.
> - "빌더 도장"이 찍힌 설계도를 보면, 그 부품을 조립하는 **보조 설계도를 새로 그려** 서류함에 넣어요(새 소스 파일). 새로 들어온 설계도도 검토실을 한 바퀴 더 돌아요(라운드).
> - "불변 도장"이 찍혔는데 고정되지 않은 부품이 있으면 **반려**해요(컴파일 오류).
> - 공식 규정상 보조원은 들어온 설계도에 **손을 댈 수 없어요**. 그런데 Lombok 보조원은 뒷문으로 원본 설계도에 직접 선을 그려 넣어요.
>
> **비유가 깨지는 지점**: 진짜 검토실은 설계도를 다 읽은 뒤에 검토하지만, 프로세서가 보는 시점엔 아직 **타입 검사 전**이에요. 그래서 새로 만든 클래스(`PointBuilder`)를 쓰는 코드가 "없는 클래스"라고 실패하지 않고, 다음 라운드에서 맞춰져요.

## 2. 프로세서가 사는 자리

```text
javac 파이프라인
소스 파싱 → 심볼 등록(Enter) → [어노테이션 처리 라운드 1 → 새 파일? → 라운드 2 → … → 마지막 라운드] → 타입 검사(Attr) → 흐름 분석 → 문법 설탕 걷어내기 → 바이트코드
                               └── 프로세서가 여기서 일해요 ──┘
```

프로세서는 `javax.annotation.processing.Processor`를 구현해요(보통 `AbstractProcessor`를 상속).

```java
@SupportedAnnotationTypes("lab.Annotations.GenBuilder")          // 무엇을 처리하나
public class BuilderProcessor extends AbstractProcessor {
    @Override public SourceVersion getSupportedSourceVersion() { return SourceVersion.latestSupported(); }
    @Override public boolean process(Set<? extends TypeElement> annos, RoundEnvironment env) {
        for (Element e : env.getElementsAnnotatedWith(GenBuilder.class)) { … }   // 이번 라운드의 대상
        return true;                                                             // true = 이 어노테이션은 내가 처리 끝
    }
}
```

프로세서가 쓰는 도구는 `processingEnv`에 들어 있어요.

| 도구 | 하는 일 |
|---|---|
| `Elements`, `Types` | 코드를 **모델**(`TypeElement`, `ExecutableElement`, `VariableElement`, `TypeMirror`)로 읽기 — 리플렉션의 컴파일 시간판 |
| `Filer` | 새 소스·클래스·리소스 파일 만들기 |
| `Messager` | 오류·경고·안내를 **소스 위치와 함께** 내기 |
| `RoundEnvironment` | 이번 라운드의 루트 요소, 어노테이션별 대상, 마지막 라운드인지 |

**핵심 정리** — 프로세서는 파싱·심볼 등록 뒤, 타입 검사 전에 라운드로 돌아요. 공개 API로 코드를 모델로 읽고(`Elements`), 새 파일을 만들고(`Filer`), 진단을 내요(`Messager`).

## 3. 새 파일 만들기와 라운드

레코드에 `@GenBuilder`를 붙이면 빌더를 만드는 프로세서예요(실습 ①).

```java
@GenBuilder record Point(int x, int y) {}
…
Point p = new PointBuilder().x(1).y(2).build();          // PointBuilder는 소스에 없음 — 프로세서가 만듦
```

```text
javac -processor lab.BuilderProcessor,lab.ImmutableChecker -XprintRounds …     (종료 0, 1,221 ms)
Round 1:  input files: {app.Point, app.Money, app.App}
  Note: [BuilderProcessor] 라운드 1 · 대상 [Point] · 이번 라운드의 루트 [App, Money, Point] · 마지막? false
Round 2:  input files: {app.PointBuilder}
  Note: [BuilderProcessor] 라운드 2 · 대상 [] · 이번 라운드의 루트 [PointBuilder] · 마지막? false
Round 3:  input files: {}
  Note: [BuilderProcessor] 라운드 3 · 대상 [] · 이번 라운드의 루트 [] · 마지막? true

생성된 파일 app/PointBuilder.java:
  public final class PointBuilder {
      private int x;  private int y;
      public PointBuilder x(int v) { this.x = v; return this; }
      public PointBuilder y(int v) { this.y = v; return this; }
      public Point build() { return new Point(x, y); }
  }
실행 → [Point[x=1, y=2], 5]
```

- **라운드 1**: 원래 소스 세 클래스. 프로세서가 `PointBuilder.java`를 만들어요.
- **라운드 2**: 새로 생긴 파일만 다시 처리 대상이 돼요. 생성된 코드에도 어노테이션이 있으면 또 처리할 수 있어요.
- **마지막 라운드**: 더 만들 게 없으면 `processingOver() = true`로 한 번 더 불러 줘서 정리할 기회를 줘요.
- `App`이 라운드 1에서 `PointBuilder`를 참조해도 실패하지 않아요. 타입 검사는 모든 라운드가 끝난 뒤에 하니까요.

이게 MapStruct(매퍼 구현 생성), Dagger(의존성 주입 코드 생성), AutoValue·Immutables(값 클래스), Hibernate 메타모델 생성기, JMH(벤치마크 하니스), Micronaut·Quarkus(빈 정의를 컴파일 때 생성)가 쓰는 정석 방식이에요. **새 파일만 만들고 기존 코드는 건드리지 않아요.** 그래서 생성된 코드를 열어 볼 수 있고(`-s` 폴더), 디버거로 따라갈 수 있고, JDK가 바뀌어도 잘 깨지지 않아요.

**핵심 정리** — `Filer`로 새 소스를 만들면 다음 라운드에서 그것도 처리되고, 더 없으면 `processingOver`로 끝나요(실측 3라운드). 타입 검사는 라운드가 끝난 뒤라 생성된 클래스를 미리 써도 돼요.

## 4. 검사해서 오류 내기

`@Immutable` 클래스에 `final` 아닌 필드가 있으면 막는 프로세서예요(실습 ②).

```java
@Immutable class Account { final String id; long balance; String owner; … }
```

```text
javac -processor lab.ImmutableChecker … → 종료 1
src/app/Account.java:5: error: @Immutable인 Account의 필드 'balance'은 final이어야 해요
    long balance;
         ^
src/app/Account.java:6: error: @Immutable인 Account의 필드 'owner'은 final이어야 해요
    String owner;
           ^
2 errors
```

`Messager.printMessage(ERROR, 메시지, 요소)`에 요소를 넘기면 javac가 그 요소의 소스 위치를 찾아 **보통의 컴파일 오류처럼** 보여 줘요. IDE에서도 빨간 줄로 나와요. 팀 규칙(불변 클래스, 금지된 API, 이름 규칙)을 테스트가 아니라 **컴파일 단계**에서 강제할 수 있어요. Error Prone, NullAway, Checker Framework(19-03의 타입 어노테이션 검사)가 이런 검사기의 큰 버전이에요(정확히는 일부는 javac 플러그인 API도 함께 써요).

**핵심 정리** — `Messager`에 요소를 넘겨 오류를 내면 소스 위치가 붙은 진짜 컴파일 오류가 돼요(실측 2 errors, 종료 1). 규칙을 컴파일 단계에서 강제해요.

## 5. Lombok의 원리 — 구문 트리를 고치기

공개 API로는 **이미 있는 클래스에 메서드를 더하거나 몸통을 바꿀 수 없어요.** `Filer`는 새 파일만 만들고, `Elements`는 읽기 전용이에요. 그런데 Lombok의 `@Getter`는 바로 그 클래스에 게터를 더하죠. 어떻게 할까요?

javac는 소스를 **구문 트리**(AST, `com.sun.tools.javac.tree.JCTree`)로 들고 있어요. 공개 API인 Compiler Tree API(`com.sun.source.util.Trees`)로 요소에서 그 트리를 얻을 수 있는데, 받은 객체를 javac 내부 클래스로 **캐스팅**하면 고칠 수 있어요. 메서드 맨 앞에 로그를 넣는 `@Traced` 프로세서를 만들었어요(실습 ③).

```java
JCTree.JCMethodDecl method = (JCTree.JCMethodDecl) trees.getTree(m);     // 공개 API로 얻고, 내부 타입으로 캐스팅
TreeMaker make = TreeMaker.instance(ctx);                                  // javac 내부의 트리 공장
JCTree.JCStatement log = make.Exec(make.Apply(…, System.out.println, "→ add 들어감"));
method.body.stats = method.body.stats.prepend(log);                         // 몸통 맨 앞에 문장 끼우기
```

```text
프로세서 컴파일, --add-exports 없이 → error: package com.sun.tools.javac.processing is not visible
javac(옵션 없이)로 @Traced 처리 → 종료 3 · java.lang.IllegalAccessError: class lab.TraceInjector … cannot access class
    com.sun.tools.javac.processing.JavacProcessingEnvironment (in module jdk.compiler) because module jdk.compiler does not export
    com.sun.tools.javac.processing to unnamed module
javac -J--add-exports=jdk.compiler/com.sun.tools.javac.tree=ALL-UNNAMED … → 종료 0
실행 → [Point[x=1, y=2], → add 들어감, 5]                ← 소스에 없는 println
javap -c app.App:
  static int add(int, int);
     0: getstatic     System.out
     3: ldc           "→ add 들어감"
     5: invokevirtual PrintStream.println
     8: iload_0 · 9: iload_1 · 10: iadd · 11: ireturn
```

이것이 Lombok의 원리예요. `@Getter`·`@Setter`·`@Builder`·`@Data`·`@SneakyThrows`가 붙은 클래스의 트리에 메서드·필드·문장을 직접 끼워 넣어요. 끼운 뒤 javac의 다음 단계(타입 검사, 바이트코드 생성)는 원래부터 그 코드가 있었던 것처럼 처리해요(실측 바이트코드).

대가도 실측 그대로예요.

- **javac 내부 API**(`com.sun.tools.javac.*`)는 `jdk.compiler` 모듈이 내보내지 않는 패키지라, 모듈 경계를 넘어야 해요(실측 `IllegalAccessError`). Lombok은 자체 클래스 로더와 우회 기법으로 이 경계를 넘어요. 그래서 **새 JDK가 나오면 Lombok도 그 JDK를 지원하는 버전으로 올려야** 해요. 내부 구조가 바뀌면 깨지니까요.
- 이클립스는 javac가 아니라 자체 컴파일러(ECJ)를 써서 Lombok이 그쪽도 따로 고쳐요. IntelliJ는 플러그인이 같은 일을 흉내 내요.
- 소스와 바이트코드가 달라져요. 디버거가 없는 줄로 뛰거나, 정적 분석 도구가 생성된 메서드를 못 보는 일이 생겨요. `delombok`으로 "Lombok이 만든 코드"를 소스로 펼쳐 볼 수 있어요.

**Lombok을 쓸까?** — 레코드(05-03)가 생긴 뒤로 `@Value`·`@Data`의 상당 부분은 언어가 대신해요. 빌더·위임 같은 남은 편의는 Lombok, 표준 방식(생성된 새 파일)을 원하면 AutoValue·Immutables·RecordBuilder 같은 프로세서, 혹은 IDE 생성 기능이 선택지예요. 팀이 JDK를 빨리 올리는 편이면 Lombok 버전 업그레이드를 업그레이드 체크리스트에 넣으세요.

**핵심 정리** — 공개 API는 새 파일만 만들고 기존 코드는 못 고쳐요. Lombok은 javac 내부 구문 트리(`JCTree`)를 직접 고쳐서(실측 소스에 없는 `println`이 바이트코드에) 이를 넘고, 그 대가로 내부 API 접근(실측 `IllegalAccessError`)과 JDK마다 업데이트가 필요해요.

## 6. 켜고 끄기 — JDK 23의 변화

프로세서는 어떻게 javac에 붙을까요?

- `-processor 클래스이름,…` + `-processorpath 경로`(또는 모듈 경로) — 명시적으로
- 클래스 경로(또는 프로세서 경로)의 jar 안 `META-INF/services/javax.annotation.processing.Processor` 파일 — **서비스 찾기**로 자동 발견(19-09)
- `JavaCompiler.CompilationTask.setProcessors(…)` — 코드로(퀴즈 2)

JDK 23부터 **클래스 경로에서 자동 발견된 프로세서는 기본으로 돌지 않아요**(실습 ④).

```text
javac -cp proc App.java              → 종료 1 · src/app/App.java:8: error: cannot find symbol   (PointBuilder가 안 만들어짐)
javac -proc:full -cp proc App.java   → 종료 0 · 라운드 메시지 3번
```

모르는 사이에 의존성 jar의 프로세서가 컴파일에 끼어드는 걸 막으려는 변화예요(JDK 21·22는 "이렇게 바뀔 예정" 안내를 냈어요). 메이븐은 `annotationProcessorPaths`, 그레이들은 `annotationProcessor` 설정으로 **명시적으로** 지정하는 게 정석이에요. Lombok이 업그레이드 뒤 "갑자기 게터가 없다"는 오류를 내면 이것부터 확인하세요. `-proc:none`은 끄기, `-proc:only`는 처리만 하고 컴파일은 안 하기예요.

**비용** — 같은 코드를 손으로 쓴 빌더와 함께 `-proc:none`으로 컴파일하면 1,099 ms, 프로세서 셋을 붙이면 1,288 ms였어요(실측, javac 시작 포함). 프로세서가 많고 무거우면(전체 클래스를 훑는 프로세서) 증분 컴파일이 깨져 빌드가 느려져요. 그레이들은 프로세서가 "격리형/집계형"을 선언해야 증분 처리를 해 줘요.

**핵심 정리** — `-processor`·프로세서 경로·서비스 파일·`setProcessors`로 붙어요. JDK 23부터 클래스 경로의 자동 발견은 기본 꺼짐(실측 `cannot find symbol` → `-proc:full`로 해결). 빌드 도구에 명시적으로 지정하세요.

> [!example]- 🔮 예측해 보기: JDK 21에서 잘 빌드되던 프로젝트를 JDK 25로 올렸더니, Lombok `@Getter`를 붙인 클래스를 쓰는 곳마다 `error: cannot find symbol … method getName()`이 났어요. Lombok은 `compileOnly`(그레이들) 의존성으로만 들어 있어요. 무엇을 의심하고 어떻게 고치나요? (클릭해서 정답 확인)
> **정답**: 두 가지를 의심해요. ① **JDK 23부터 클래스 경로의 프로세서가 기본으로 돌지 않아요**(6절, 실측). Lombok jar가 컴파일 클래스 경로에만 있으면 프로세서가 안 돌아 게터가 생기지 않아요. 그레이들이면 `annotationProcessor 'org.projectlombok:lombok:…'`, 메이븐이면 `maven-compiler-plugin`의 `annotationProcessorPaths`에 Lombok을 넣어요(임시로는 `-proc:full`). ② **Lombok 버전이 JDK 25를 지원하나**: Lombok은 javac 내부 구문 트리를 고쳐서(5절) 새 JDK마다 지원 버전이 따로 있어요. 오래된 Lombok이면 `IllegalAccessError`나 내부 클래스 오류가 나요. 최신 Lombok으로 올려요.
> **흔한 오해**: "의존성에 있으면 프로세서도 돈다" — JDK 23부터는 명시해야 돌아요.
> **더 생각해 보기**: 레코드로 바꿀 수 있는 `@Value` 클래스는 이참에 레코드로 바꾸면 Lombok 의존이 줄어요.

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. 프로세서 = 파싱·심볼 등록 뒤, 타입 검사 전에 도는 javac 플러그인(JSR 269)
> 2. `@SupportedAnnotationTypes` + `process(annos, env)` · `Elements`·`Types`(읽기) · `Filer`(새 파일) · `Messager`(진단)
> 3. 라운드: 새 파일 → 다음 라운드 → 없으면 `processingOver` (실측 3라운드)
> 4. 생성 방식(MapStruct·Dagger·AutoValue·Micronaut): 새 파일만, 기존 코드 불변, 열어 볼 수 있음
> 5. 검사 방식: `Messager`에 요소 → 위치 붙은 컴파일 오류(실측 2 errors)
> 6. Lombok: javac 내부 `JCTree`를 직접 고침(실측 소스에 없는 println) · 내부 API 접근(실측 `IllegalAccessError`) · 새 JDK마다 업데이트 · `delombok`
> 7. 붙이기: `-processor`·프로세서 경로·`META-INF/services`·`setProcessors` · JDK 23+ 클래스 경로 자동 발견은 꺼짐 → `-proc:full`/빌드 도구에 명시
> 8. `-proc:none`·`-proc:only`·`-XprintRounds`·`-s 생성폴더`

## 8. ✅ 스스로 설명해 보기

- [ ] javac 파이프라인에서 프로세서가 도는 위치와 라운드가 반복되는 이유를 설명할 수 있다
- [ ] 프로세서로 할 수 있는 일 세 가지(읽기·만들기·진단)와 할 수 없는 일을 말할 수 있다
- [ ] Lombok이 공개 API의 한계를 어떻게 넘는지, 그 대가가 무엇인지 설명할 수 있다
- [ ] JDK 23 이후 프로세서가 안 도는 문제를 진단하고 고칠 수 있다
- [ ] 생성 방식 프로세서와 Lombok 방식의 장단점을 비교할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. 표준 어노테이션 처리 API(`Filer`)로 이미 있는 클래스에 메서드를 추가할 수 있다
> B. 프로세서가 만든 소스 파일은 다음 라운드에서 다시 처리 대상이 된다
> C. `@Retention(SOURCE)` 어노테이션도 어노테이션 프로세서는 읽을 수 있다
> D. JDK 25에서 의존성 jar의 `META-INF/services`에 등록된 프로세서는 아무 옵션 없이도 자동으로 실행된다
> E. Lombok은 javac 내부의 구문 트리를 고치는 방식이라 JDK 버전에 민감하다
> **정답**: B, C, E
> **해설**: `Filer`는 새 파일만 만들어요(A). 프로세서는 컴파일 중의 소스를 보니 `SOURCE` 보존도 읽어요(C). JDK 23부터 클래스 경로의 자동 발견은 기본으로 꺼져요(D, 실측 `cannot find symbol`).

> [!example]- 🧩 퀴즈 2: 출력은? (클릭해서 정답 확인)
> ```java
> import java.io.Writer;
> import java.net.URI;
> import java.nio.file.Files;
> import java.util.*;
> import javax.annotation.processing.*;
> import javax.lang.model.SourceVersion;
> import javax.lang.model.element.TypeElement;
> import javax.tools.*;
>
> public class Quiz {
>     @SupportedAnnotationTypes("*")
>     static class Counter extends AbstractProcessor {
>         final List<String> log = new ArrayList<>();
>         @Override public SourceVersion getSupportedSourceVersion() { return SourceVersion.latestSupported(); }
>         @Override public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment env) {
>             log.add(env.getRootElements().size() + (env.processingOver() ? "!" : ""));
>             if (env.getRootElements().stream().anyMatch(e -> e.getSimpleName().contentEquals("A"))) {
>                 try (Writer w = processingEnv.getFiler().createSourceFile("B").openWriter()) { w.write("class B { A a; }"); }
>                 catch (Exception e) { throw new RuntimeException(e); }
>             }
>             return false;
>         }
>     }
>
>     public static void main(String[] args) throws Exception {
>         JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
>         JavaFileObject src = new SimpleJavaFileObject(URI.create("string:///A.java"), JavaFileObject.Kind.SOURCE) {
>             @Override public CharSequence getCharContent(boolean ignore) { return "class A {} class A2 {}"; }
>         };
>         StandardJavaFileManager fm = javac.getStandardFileManager(null, null, null);
>         var out = Files.createTempDirectory("quiz").toFile();
>         fm.setLocation(StandardLocation.CLASS_OUTPUT, List.of(out));
>         fm.setLocation(StandardLocation.SOURCE_OUTPUT, List.of(out));
>         Counter counter = new Counter();
>         JavaCompiler.CompilationTask task = javac.getTask(null, fm, null, null, null, List.of(src));
>         task.setProcessors(List.of(counter));
>         System.out.println(task.call() + " " + counter.log);
>     }
> }
> ```
> **정답**:
> ```text
> true [2, 1, 0!]
> ```
> **해설**: 라운드 1의 루트는 소스 파일의 두 클래스 `A`, `A2`예요(2). `A`를 보고 `B`를 만들었으니, 라운드 2의 루트는 새로 생긴 `B` 하나예요(1). 라운드 2엔 `A`가 없으니 더 만들지 않고, 마지막 라운드는 루트 0개에 `processingOver()`가 `true`예요(`0!`). `B`가 `A`를 참조해도 타입 검사는 라운드가 끝난 뒤라 문제없이 컴파일돼요(`true`). `setProcessors`로 직접 넘긴 프로세서는 JDK 23 이후에도 명시적인 것으로 보고 돌아요. 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 모두 같았어요.

> [!success] ➡️ 다음 노트
> [[19-05_동적_프록시|19-05 동적 프록시]] — 컴파일 때가 아니라 **실행 중에** 클래스를 만들어 메서드 호출을 가로채는 법, 그리고 스프링 AOP의 원리예요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(프로세서가 발견되고 불리는 순서, 모델 API와 트리 API, 트리를 고친 뒤의 일) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/19-04/` (`ProcLab.java` — 프로세서 세 개와 예제 앱을 문자열로 담고 있다가 임시 폴더에 풀어 javac로: ⓪ 프로세서 컴파일과 내부 패키지, ① `@GenBuilder`와 라운드, ② `@Immutable` 오류, ③ `@Traced` 구문 트리 고치기와 `javap`, ④ JDK 23의 자동 발견, ⑤ 컴파일 비용 / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/19-04
> javac -d out ProcLab.java && java -Dstdout.encoding=UTF-8 -cp out ProcLab        # 약 15초
> ```
> **변형 과제**
> 1. `BuilderProcessor`가 만든 `PointBuilder`에도 `@GenBuilder`를 붙여 생성하게 하면 라운드가 몇 번 도나요? 끝나지 않는 생성을 어떻게 막을까요?
> 2. `ImmutableChecker`에 "필드 타입이 `List`·`Map` 같은 변경 가능한 컬렉션이면 경고"(`Kind.WARNING`)를 더해 보세요.
> 3. `TraceInjector`를 고쳐, 메서드가 **끝날 때**(모든 `return` 앞) 걸린 시간을 찍게 해 보세요. `try`/`finally`로 몸통을 감싸는 트리를 만들어야 해요.

### 🔬 내부 동작

#### 프로세서가 발견되고 불리는 순서

javac는 `JavacProcessingEnvironment`를 만들며 프로세서를 찾아요. `-processor`가 있으면 그 이름들만 프로세서 경로에서 로드하고, 없으면(그리고 처리가 켜져 있으면) `ServiceLoader`로 `META-INF/services/javax.annotation.processing.Processor`를 읽어요(19-09). 각 라운드에서 javac는 "이번 라운드에 나타난 어노테이션 타입들"을 모아, 프로세서 목록을 순서대로 돌며 `getSupportedAnnotationTypes()`가 맞는 프로세서에 넘겨요. 프로세서가 `true`를 돌려주면 그 어노테이션은 **소비**돼 뒤의 프로세서에 안 가요. `"*"`를 지원한다고 한 프로세서는 어노테이션이 없어도 매 라운드 불려요(퀴즈 2). 한번 불린 프로세서는 이후 모든 라운드에서 계속 불려요.

#### 모델 API와 트리 API

`javax.lang.model`(Elements, TypeMirror)은 **선언**의 모델이에요. 클래스·메서드·필드의 이름, 타입, 수식어, 어노테이션은 보지만 메서드 몸통은 못 봐요. 몸통까지 보려면 Compiler Tree API(`com.sun.source.tree`, `Trees.getTree`)를 써야 해요. 이건 `jdk.compiler` 모듈이 **공식으로 내보내는** 읽기 전용 인터페이스(`MethodTree`, `BlockTree`…)예요. 그 뒤의 구현 클래스(`com.sun.tools.javac.tree.JCTree.JCMethodDecl`)는 내보내지 않는 내부라서, 캐스팅해 필드를 고치려면 `--add-exports`가 필요했어요(실측 ⓪·③). Lombok이 "공개 API로 얻고 내부 타입으로 캐스팅"하는 바로 그 지점이에요.

#### 트리를 고친 뒤의 일

`@Traced` 예제는 **메서드 몸통**만 고쳐서 쉬웠어요. 몸통의 이름 해석과 타입 검사(Attr)는 처리 라운드가 끝난 뒤라, 끼워 넣은 `System.out.println(…)`도 평범한 코드처럼 해석됐어요. 반면 Lombok의 `@Getter`처럼 **새 멤버**를 더하려면 더 어려워요. 클래스의 멤버 목록(심볼 테이블)은 처리 전에 이미 등록됐으니, 트리에 메서드를 끼우는 것과 함께 그 심볼도 직접 등록해야 다른 클래스에서 `getName()`을 찾을 수 있어요. Lombok의 javac 처리기 코드 대부분이 이런 내부 단계 맞추기예요.

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| 5 | `apt` 도구(별도 실행, 비표준 API) | |
| 6 | javac에 통합된 표준 어노테이션 처리(`javax.annotation.processing`), Compiler Tree API | JSR 269 |
| 8 | `apt` 제거, 타입 어노테이션도 처리 대상 | JEP 117 |
| 9 | 모듈 — `jdk.compiler` 내부 패키지가 캡슐화됨, `--processor-module-path` | JEP 261 |
| 16~17 | 강한 캡슐화 기본·`--illegal-access` 삭제 — 내부 API를 쓰는 처리기는 우회 필요 | JEP 396·403 |
| 21~22 | 암묵적 처리에 대한 안내 메시지 | |
| 23 | 클래스 경로의 프로세서 자동 실행이 기본 꺼짐(`-proc:full`로 켬) | |

### 🔁 다른 언어로 치면

- **Kotlin**: kapt(자바 프로세서를 돌리려고 스텁을 만듦)가 느려서, 코틀린 전용 KSP(Kotlin Symbol Processing)가 나왔어요. 역시 "새 파일만 생성"이 원칙이에요.
- **C#**: Source Generators가 같은 역할이에요. 컴파일 중에 코드 모델을 읽고 새 소스를 더하지만, 기존 코드는 고칠 수 없어요 — 자바와 같은 선이에요.
- **Rust**: 절차적 매크로(`#[derive(Debug)]`)가 컴파일 시간에 토큰을 받아 코드를 만들어요. 언어가 공식으로 "코드를 고쳐서 돌려주기"를 허용한다는 점이 Lombok과 달라요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "Lombok은 리플렉션으로 동작한다"
> **사실**: 컴파일할 때 구문 트리를 고쳐요. 실행 중엔 Lombok이 없어요(실측 바이트코드에 메서드가 그대로 있음).

> [!bug] 🙅 흔한 오해: "어노테이션 프로세서로 기존 클래스에 메서드를 추가할 수 있다"
> **사실**: 공개 API(`Filer`)는 새 파일만 만들어요. 기존 코드를 고치려면 javac 내부 API가 필요해요(실측 `IllegalAccessError`).

> [!bug] 🙅 흔한 오해: "의존성에 넣기만 하면 프로세서가 돈다"
> **사실**: JDK 23부터 클래스 경로의 자동 발견은 꺼져 있어요(실측). 빌드 도구에 명시해요.

### 🏭 20년차 실무 노트

- **생성된 코드도 코드예요.** `-s`(메이븐 `target/generated-sources/annotations`) 폴더를 IDE 소스로 잡고, 문제가 생기면 생성된 파일부터 열어 보세요. MapStruct 매핑 오류의 대부분이 생성 코드 한 줄로 설명돼요.
- **팀 규칙은 프로세서나 Error Prone 검사로.** 코드 리뷰에서 매번 지적하는 규칙(로그에 개인정보 금지, 특정 API 금지)은 컴파일 오류로 만들면 다시는 리뷰에 안 올라와요.
- **Lombok은 "JDK 업그레이드 체크리스트"에.** 새 JDK를 쓰기 전에 Lombok의 지원 버전부터 확인하고, `@Data` 대신 레코드로 바꿀 수 있는 클래스를 조금씩 옮기면 의존이 줄어요.

> [!danger] 🔥 실무 사고 — 프로세서가 몰래 끼어 빌드가 두 배 느려졌어요
> **증상**: 의존성 하나를 추가한 뒤로 증분 빌드가 매번 전체 빌드처럼 오래 걸렸어요. 코드 변경은 없었어요.
> **원인**: 새 의존성 jar에 `META-INF/services`로 등록된 어노테이션 프로세서가 들어 있었어요(JDK 21 시절이라 자동으로 돌았어요). 그 프로세서가 `"*"`를 지원한다고 선언해 모든 클래스를 매 라운드 훑었고, 그레이들에 증분 처리 유형을 선언하지 않아 매번 전체 재컴파일을 일으켰어요.
> **해결**: 프로세서 경로를 명시적으로 관리하도록 바꾸고(`-proc:full` 대신 필요한 프로세서만), 그 의존성은 프로세서가 없는 아티팩트로 교체했어요. JDK 23 이후 기본값과 같은 방향이에요.
> **교훈**: 컴파일러에 끼어드는 코드는 명시적으로 고르세요. JDK 23의 기본값 변경이 바로 이 사고를 막으려는 거예요.

### 🎤 면접 포인트

> [!question]- Q. Lombok은 어떻게 동작하나요? 어노테이션 프로세서와 무엇이 다른가요?
> **답변 뼈대**: 어노테이션 프로세서는 javac가 소스를 파싱한 뒤 타입 검사 전에 부르는 플러그인으로, 표준 API로는 코드를 모델로 읽고 새 소스 파일을 만들고 진단을 낼 수 있지만 기존 코드는 고칠 수 없습니다. MapStruct나 Dagger는 이 방식으로 새 클래스를 생성합니다. Lombok도 프로세서로 등록되지만, 공개 Tree API로 얻은 구문 트리를 javac 내부 클래스로 캐스팅해 게터·생성자·빌더를 해당 클래스의 트리에 직접 끼워 넣습니다. 그래서 별도 파일 없이 같은 클래스에 메서드가 생기지만, 모듈이 내보내지 않는 javac 내부 API를 써야 해서 새 JDK마다 Lombok 업데이트가 필요하고, 소스와 바이트코드가 달라 디버깅·정적 분석에 영향이 있습니다.
> **꼬리 질문** → "JDK 업그레이드 뒤 Lombok 게터를 못 찾는다면요?" → JDK 23부터 클래스 경로의 프로세서가 자동으로 돌지 않으니 빌드 도구의 프로세서 경로에 Lombok을 명시하고, Lombok을 그 JDK를 지원하는 버전으로 올립니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4.1, 리눅스 6.18 x86_64): `ProcLab.java`(⓪ 내부 패키지 없이 프로세서 컴파일 실패 문구, ① `-XprintRounds` 라운드 3개와 생성 파일 전문·실행 결과, ② `@Immutable` 오류 두 개, ③ 옵션 없을 때 `IllegalAccessError`(종료 3)와 `-J--add-exports` 후 실행 결과·`javap` 바이트코드, ④ 클래스 경로 자동 발견 꺼짐과 `-proc:full`, ⑤ 컴파일 시간), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일)
- JSR 269, `javax.annotation.processing`·`javax.lang.model`·`com.sun.source` API 문서, javac 도구 문서(JDK 25 — `-proc` 정책), JEP 117·261·396·403, Project Lombok 문서(작동 방식·`delombok`)
