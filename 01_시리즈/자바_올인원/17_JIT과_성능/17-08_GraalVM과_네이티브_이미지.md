---
id: "17-08"
title: GraalVM과 네이티브 이미지
part: "[[17-00_JIT과_성능_지도]]"
level: 3
since: "9"
checked_jdk: 25
status: review
prereq: ["[[17-07_시작_시간_최적화]]", "[[17-03_JIT_최적화_기법]]"]
aliases: [GraalVM, 그랄VM, Graal, Graal JIT, 네이티브 이미지, native image, native-image, Substrate VM, AOT 컴파일, ahead-of-time compilation, 닫힌 세계, closed-world assumption, 도달성 분석, reachability analysis, points-to analysis, reachability-metadata.json, reflect-config, native-image-agent, 빌드 시점 초기화, initialize-at-build-time, 이미지 힙, image heap, PGO, jlink, jaotc, JVMCI, Truffle, 부분 탈출 분석]
tags: [java/jit, java/jvm, level/3]
---

# 17-08. GraalVM과 네이티브 이미지 — JVM 없이 실행 파일로

> [!abstract] 🧭 이 노트의 자리
> **앞에서**(17-07) JVM을 그대로 두고 시작 준비물을 캐시에 담아 서비스 시작을 140 → 106 ms로 줄였어요. 더 멀리 가는 길이 있어요. **프로그램 전체를 빌드할 때 기계어로 컴파일해 JVM 없는 실행 파일**로 만드는 GraalVM 네이티브 이미지예요.
> **이 노트**에서는 그 길의 원리와 값을 봐요. 이 환경엔 GraalVM이 없어서(외부 실행 파일을 받지 않아요), 네이티브 이미지가 쓰는 **닫힌 세계 분석을 장난감으로 직접 만들어** 돌렸어요. 작은 앱의 `main`에서 출발하자 메서드 **19,241개**(타입 2,517개)가 "닿는 코드"로 잡혔어요. 한 번도 실행되지 않는 `Rare`는 들어가고, 아무도 안 쓰는 `Unused`와 **변수 이름으로 찾는** `PluginB`는 빠졌어요. 같은 앱을 JVM은 클래스 829개만, 실행한 길만 로드했어요. OpenJDK 안의 작게 만들기(`jlink`)는 380 MiB JDK를 81 MiB 런타임으로 줄였고요.
> **다음**은 성능을 "재는" 법이에요. 순진한 벤치마크가 왜 거짓말하는지부터요: [[17-09_마이크로벤치마크와_JMH|17-09 마이크로벤치마크와 JMH]]
>
> **본편** 약 30분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌳 Lv3

## 1. 한 문장으로, 그리고 비유

> **GraalVM은 자바로 쓴 JIT 컴파일러(Graal)와, 그 컴파일러로 프로그램을 빌드할 때 통째로 기계어 실행 파일로 만드는 네이티브 이미지를 담은 배포판이에요. 네이티브 이미지는 "실행 중에 새 코드가 생기지 않는다"는 닫힌 세계 가정 아래 `main`에서 닿는 코드만 골라 컴파일하므로 시작이 빠르고 메모리가 작지만, 리플렉션 같은 동적 기능은 미리 알려 줘야 하고 실행 중 프로파일로 다시 최적화하지 못해요.**

> [!tip] 🏭 자바 공장 비유 — 공장을 자판기로 찍어 내기
> 지금까지의 공장(JVM)은 아침마다 설계도를 펼치고, 신입이 일하다가 숙련공이 기록을 보고 지시서를 고쳐 쓰는 곳이었어요.
> 네이티브 이미지는 공장 대신 **자판기**를 만들어요. 출시 전에 "이 기계가 할 수 있는 모든 일"을 설계도에서 따라가 보고(도달성 분석), 그 일만 하는 기계 부품을 미리 다 깎아 넣어요(AOT 컴파일). 전원을 켜면 바로 동작해요. 신입도 숙련공도, 설계도 창고도 없어요.
> - 설계도에 "어떤 부품이든 이름표를 보고 가져와라"(리플렉션)라고 쓰여 있으면, 출시 전에 어떤 이름표가 올지 알려 줘야 해요. 모르는 부품은 자판기 안에 없거든요.
>
> **비유가 깨지는 지점**: 자판기도 "출시 전에 미리 돌려 본 기록"(PGO)을 넣으면 숙련공의 지시서 비슷한 최적화를 할 수 있어요. 다만 실행 중에 다시 고쳐 쓰지는 못해요(17-04의 탈최적화·재컴파일이 없어요).

## 2. GraalVM은 지금 무엇인가

이름 하나에 여러 가지가 들어 있어서 헷갈리기 쉬워요.

| 구성 요소 | 무엇 | 지금(2026년) |
|---|---|---|
| **Graal 컴파일러** | 자바로 쓴 최적화 컴파일러. JVMCI로 HotSpot에 꽂으면 C2 대신 JIT으로 동작 | OpenJDK에선 JDK 17에 실험 기능이 제거됨(JEP 410). Oracle JDK 23·24의 실험 옵션도 중단 발표 — C2로 옮기라고 안내 |
| **네이티브 이미지** | Graal로 프로그램 전체를 AOT 컴파일해 실행 파일을 만듦. 작은 런타임(Substrate VM)이 GC·스레드를 맡음 | GraalVM 배포판에서 계속. Oracle은 GraalVM for JDK 24를 마지막으로 Java SE 제품에서 분리 |
| **Truffle·다중 언어** | GraalJS, GraalPy, Wasm 등을 같은 VM에서 | Oracle이 앞으로 집중하겠다고 밝힌 쪽 |

배포판은 커뮤니티판(오픈소스)과 Oracle GraalVM(무료 이용 약관 GFTC)이 있고, 2026년 8월 기준 최신은 **GraalVM 25.3.4.1**이에요. 이 노트의 실습 JDK와 같은 **JDK 25.0.4.1** 위에 만들어졌어요. 한편 "자바 시작을 빠르게"라는 목표는 OpenJDK 본류에서 Project Leyden(17-07의 AOT 캐시)이 이어 가고 있어요.

**핵심 정리** — GraalVM = Graal JIT + 네이티브 이미지 + 다중 언어예요. Graal JIT은 OpenJDK·Oracle JDK에서 빠졌고, 네이티브 이미지는 GraalVM 배포판(최신 25.3.4.1, JDK 25.0.4.1 기반)으로 계속돼요.

## 3. 닫힌 세계 분석 — 무엇이 실행 파일에 들어가나

네이티브 이미지 빌드의 핵심은 **도달성 분석**이에요. `main`에서 출발해 호출·`new`·필드 접근을 따라가며 "실행될 수 있는" 메서드를 모두 모아요. 가상 호출은 "실제로 객체가 만들어지는 타입" 중 그 메서드를 가진 것으로만 이어요. 모인 코드만 기계어로 컴파일하고 나머지는 버려요.

이 원리를 확인하려고 ClassFile API로 **장난감 분석기**(RTA, Rapid Type Analysis)를 직접 만들어, 리플렉션·프록시·람다·리소스를 섞은 작은 앱 `NativeApp`에 돌렸어요(실습 ③).

```java
Greeter g = args.length > 5 ? new Rare() : new Hello();            // Rare는 실제로는 거의 안 감
...
Object a = Class.forName("NativeApp$PluginA")...newInstance();       // 이름이 상수
Object b = Class.forName("NativeApp$Plugin" + which)...newInstance(); // 이름이 변수(실행하면 PluginB)
Greeter p = (Greeter) Proxy.newProxyInstance(...);
```

```text
분석 0.97초 · 닿는 메서드 19,241개(앱 8 · JDK 19,233) · 타입 2,517개 · 바이트코드 1,122 KiB · 객체가 만들어지는 타입 1,826개
앱 클래스: Hello 포함 · Rare 포함 · Unused 빠짐 · PluginA 포함 · PluginB 빠짐
동적 기능 호출 지점: Class.forName("NativeApp$PluginA") · Class.forName(변수) · Method.invoke · Proxy.newProxyInstance · Class.getResource("/NativeApp.class")
PluginB를 '설정'으로 등록하면: PluginB 포함
```

- **`Rare`는 들어가요.** 실행되지 않아도 코드에 `new Rare()`가 보이니까요. 분석은 "실행될 수 있는" 것을 모아요.
- **`Unused`는 빠져요.** 어디서도 닿지 않아요. 앱이 작아지는 이유예요.
- **`PluginA`(상수 이름)는 분석기가 알아내요.** 실제 네이티브 이미지도 상수 문자열의 `Class.forName`을 빌드 시점에 풀어요.
- **`PluginB`(변수 이름)는 빠져요.** 실행 파일 안에 없으니, 네이티브 이미지에서 이 코드는 `ClassNotFoundException`이 나요. 그래서 **메타데이터**(`reachability-metadata.json`)로 "이 클래스를 리플렉션용으로 넣어라"라고 알려 줘야 해요. 장난감 분석기에 같은 등록을 하자 `PluginB`가 들어왔어요.
- 앱 코드 몇 줄인데 JDK 메서드가 **1만 9천 개** 끌려왔어요. 문자열 형식화·컬렉션·스트림·리플렉션이 JDK의 넓은 영역에 닿기 때문이에요. 실제 네이티브 이미지는 더 정밀한 분석(points-to)과 JDK 대체 코드로 이보다 적게 담지만, 원리는 같아요.

**핵심 정리** — 네이티브 이미지는 `main`에서 정적으로 닿는 코드만 담아요(장난감 분석: 메서드 19,241개). 실행 안 되는 `Rare`는 들어가고, 변수 이름의 리플렉션 대상 `PluginB`는 빠져서 메타데이터로 알려 줘야 해요.

## 4. JVM은 정반대 — 열린 세계

같은 `NativeApp`을 JVM으로 돌리며 `-Xlog:class+load`를 봤어요(실습 ④).

```text
로드한 클래스 829개 · 앱 클래스 [NativeApp, NativeApp$Greeter, NativeApp$Hello, NativeApp$$Lambda/…, NativeApp$PluginA, NativeApp$PluginB, NativeApp$$Lambda/…]
실행 중에 만든 클래스(프록시·람다 등) 16개
```

JVM은 **실행한 길에서 필요할 때만** 클래스를 로드해요(15-08). 그래서 `Rare`는 로드되지 않고, 이름을 실행 중에 정하는 `PluginB`는 그때 찾아서 로드해요. 프록시·람다 클래스는 실행 중에 **만들어** 내기도 해요(16개). 이게 "열린 세계"예요. 어떤 클래스가 올지 끝까지 모르는 대신 무엇이든 받아들일 수 있어요. 스프링 같은 프레임워크가 리플렉션·프록시·바이트코드 생성을 마음껏 쓰는 게 이 덕분이에요.

| | JVM(열린 세계) | 네이티브 이미지(닫힌 세계) |
|---|---|---|
| 무엇이 들어가나 | 실행하며 필요한 것만, 그때그때 | 빌드 때 닿을 수 있는 것 전부, 미리 |
| 리플렉션·프록시·동적 로딩 | 그냥 됨 | 메타데이터로 미리 알려야 함 · 실행 중 새 클래스 정의는 안 됨 |
| 컴파일 | 실행 중 JIT, 프로파일로 재최적화·탈최적화 | 빌드 때 한 번(PGO로 보완) |
| 클래스 초기화 | 처음 쓸 때 | 실행 시점(기본) 또는 빌드 시점 — 빌드 시점이면 그 결과가 실행 파일에 굳음 |

**핵심 정리** — JVM은 실행한 길만 필요할 때 로드했어요(829개, `Rare` 없음, `PluginB` 실행 중 로드). 네이티브 이미지는 반대로 닿을 수 있는 것을 미리 다 담고, 담지 않은 것은 실행 중에 생길 수 없어요.

## 5. 무엇을 얻고 무엇을 잃나

JVM 쪽 기준선을 쟀어요(실습 ①②).

```text
hello 출력                      40.7 ms · 최대 RSS 41,800 KiB
NativeApp(리플렉션·프록시·람다)   60.6 ms · 최대 RSS 43,980 KiB
JDK 설치 크기 380 MiB → jlink로 java.base만(CDS 포함) 81 MiB · hello 39.1 ms(그대로)
```

네이티브 이미지는 JVM을 준비하는 단계(클래스 로딩·검증·인터프리터·JIT 데우기)가 아예 없어서, 보통 수 ms~수십 ms에 최고 속도로 시작하고 메모리도 적게 써요. hello world 실행 파일은 최근 커뮤니티판에서 수 MB까지 작아졌어요. 대가도 분명해요.

| | JVM + JIT | JVM + AOT 캐시(17-07) | 네이티브 이미지 |
|---|---|---|---|
| 시작 | 수십~수백 ms | 조금 빠름 | 가장 빠름 |
| 메모리 | 큼(JIT·메타데이터·코드 캐시) | 비슷 | 작음 |
| 최고 처리량 | 높음(프로파일 기반 재최적화) | 같음 | 보통 더 낮음 — PGO(Oracle GraalVM)로 좁힘 |
| 빌드 | 빠름 | 훈련 실행 추가 | 수 분, 메모리 수 GB |
| 동적 기능 | 다 됨 | 다 됨 | 메타데이터 필요, 실행 중 클래스 생성 불가 |
| 도구 | JFR·JMX·에이전트 등 전부 | 전부 | 일부(JFR 부분 지원, Java 에이전트 제한) |
| GC | 전부 | 전부 | Serial(커뮤니티판 기본) 등 일부 |

그래서 고르는 기준은 이래요. **자주 뜨고 지는 것**(서버리스 함수, 명령줄 도구, 빠르게 늘었다 줄어드는 작은 서비스)에는 네이티브 이미지가 잘 맞아요. **오래 떠서 많이 처리하는 서버**는 JIT의 최고 처리량과 다 되는 도구가 더 값져요. 그 사이에서 OpenJDK만으로 할 수 있는 건 AOT 캐시(시작), `jlink`(배포 크기)예요. `jlink` 런타임은 java.base만 담아도 CDS 없이 만들면 시작이 오히려 느렸고(73 ms), `--generate-cds-archive`를 줘야 같았어요(39 ms).

**핵심 정리** — 네이티브 이미지는 시작·메모리를 얻고, 최고 처리량·동적 기능·빌드 시간·도구를 내줘요. 자주 뜨는 작은 프로그램엔 네이티브, 오래 도는 서버엔 JIT가 보통 맞아요. OpenJDK 안에선 AOT 캐시와 `jlink`(380 → 81 MiB)가 있어요.

## 6. 동적 기능을 알려 주는 법

닫힌 세계에서 리플렉션·프록시·리소스·직렬화·JNI를 쓰려면 빌드에 메타데이터를 줘야 해요.

- **메타데이터 파일**: jar 안 `META-INF/native-image/<그룹>/<이름>/reachability-metadata.json`에 "이 클래스의 이 생성자·메서드를 리플렉션용으로", "이 인터페이스 조합의 프록시를", "이 리소스를" 같은 항목을 적어요.
- **추적 에이전트**: JVM에서 `-agentlib:native-image-agent=config-output-dir=…`로 앱을 돌리면, 실제로 쓰인 리플렉션·리소스를 기록해 메타데이터를 만들어 줘요. 실행한 길만 기록하니, 테스트가 덮지 못한 길은 빠져요(실습의 `PluginB`처럼).
- **공용 저장소와 프레임워크**: 자주 쓰는 라이브러리의 메타데이터를 모은 GraalVM Reachability Metadata Repository가 있고, Spring Boot 3·Quarkus·Micronaut는 빌드할 때 앱을 분석해 메타데이터와 프록시 대체 코드를 생성해요.
- **클래스 초기화**: 기본은 실행 시점 초기화예요. 빌드 시점으로 옮기면(`--initialize-at-build-time`) 그 클래스의 `static` 필드 값이 이미지 힙에 **굳어서** 실행 파일에 들어가요. 빌드 기계의 환경 변수, 시각, 난수 시드가 운영에서 그대로 쓰이는 사고가 여기서 나요.

**핵심 정리** — 동적 기능은 `reachability-metadata.json`으로 알려 주고, 추적 에이전트·공용 저장소·프레임워크가 만드는 걸 도와요. 빌드 시점 초기화는 값을 실행 파일에 굳히니 조심하세요.

> [!example]- 🔮 예측해 보기: 플러그인 이름을 설정 파일에서 읽어 `Class.forName(pluginName)`으로 로드하는 서비스를 네이티브 이미지로 바꿨어요. 추적 에이전트로 메타데이터를 만들 때는 기본 플러그인 `CsvExporter`만 쓰는 테스트를 돌렸어요. 운영에서 설정을 `JsonExporter`로 바꾸면? (클릭해서 정답 확인)
> **정답**: `ClassNotFoundException`(또는 리플렉션 실패)이 나요. 추적 에이전트는 **실행한 길**만 기록하니 `CsvExporter`만 메타데이터에 들어갔고, `JsonExporter`는 이름이 변수라 도달성 분석도 찾지 못해 실행 파일에 아예 없어요. 실습에서 변수 이름의 `PluginB`가 빠진 것과 같은 구조예요. JVM에선 그때 찾아 로드하니 문제가 없었을 거예요. 고치는 법은 가능한 플러그인을 메타데이터에 모두 적거나, `ServiceLoader`처럼 빌드 시점에 목록을 알 수 있는 방식으로 바꾸는 거예요.
> **흔한 오해**: "JVM에서 테스트를 다 통과했으니 네이티브에서도 된다" — 닫힌 세계에선 "실행되지 않은 길"이 곧 "없는 코드"일 수 있어요. 네이티브 실행 파일로도 테스트를 돌려야 해요.
> **더 생각해 보기**: 같은 이유로 JSON 라이브러리가 리플렉션으로 필드를 읽는 클래스가 메타데이터에서 빠지면, 오류 없이 **빈 객체**가 직렬화될 수도 있어요(🔥 실무 사고).

## 7. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. GraalVM = Graal JIT(자바로 쓴 컴파일러) + 네이티브 이미지 + 다중 언어 · Graal JIT은 OpenJDK(17)·Oracle JDK에서 빠짐 · 최신 25.3.4.1(JDK 25.0.4.1)
> 2. 네이티브 이미지 = 빌드 때 도달성 분석 → 닿는 코드만 AOT 컴파일 + 이미지 힙 → 실행 파일
> 3. 장난감 분석: 메서드 19,241개 · `Rare` 포함 · `Unused` 빠짐 · 상수 `forName` 포함 · 변수 `forName` 빠짐
> 4. JVM(열린 세계): 실행한 길만 그때 로드(829개), 실행 중 클래스 생성 가능
> 5. 얻는 것: 시작·메모리 · 잃는 것: 최고 처리량(PGO로 보완), 동적 기능 자유, 빌드 시간, 도구
> 6. 동적 기능: `reachability-metadata.json` · 추적 에이전트(실행한 길만) · 프레임워크 생성
> 7. 빌드 시점 초기화 = 값이 실행 파일에 굳음
> 8. OpenJDK 안의 대안: AOT 캐시(시작), `jlink`(380 → 81 MiB, CDS 포함해야 시작 유지)

## 8. ✅ 스스로 설명해 보기

- [ ] GraalVM의 세 구성 요소와 각각의 현재 상태를 말할 수 있다
- [ ] 닫힌 세계 분석이 무엇을 담고 무엇을 빼는지 예로 설명할 수 있다
- [ ] JVM의 지연 로딩과 네이티브 이미지의 차이를 말할 수 있다
- [ ] 네이티브 이미지를 고를 때와 피할 때를 말할 수 있다
- [ ] 리플렉션을 쓰는 코드를 네이티브 이미지로 만들 때 해야 할 일을 말할 수 있다

> [!example]- 🧩 퀴즈 1: 맞는 설명을 모두 고르세요 (클릭해서 정답 확인)
> A. 네이티브 이미지에는 코드에서 정적으로 닿을 수 있으면 한 번도 실행되지 않는 메서드도 들어간다
> B. `Class.forName(변수)`로 찾는 클래스는 설정 없이도 네이티브 이미지가 자동으로 포함한다
> C. 네이티브 이미지는 실행 중 프로파일을 보고 코드를 다시 컴파일하지 않는다
> D. JDK 25에서 `java -XX:+UseGraalJIT`처럼 OpenJDK에 Graal JIT을 켜는 옵션이 기본으로 있다
> E. `jlink`는 필요한 모듈만 담은 자바 런타임을 만들지만, 여전히 JVM과 JIT으로 실행된다
> **정답**: A, C, E
> **해설**: 변수 이름은 빌드 때 알 수 없어 메타데이터가 필요해요(B, 장난감 분석에서 `PluginB` 빠짐). Graal JIT은 JDK 17에 OpenJDK에서 제거됐어요(D).

> [!example]- 🧩 퀴즈 2: 다음을 JVM으로 `java -Xlog:class+load -cp out Quiz`처럼 실행하고 `Quiz`가 들어간 로그 줄과 프로그램 출력만 보면? (클릭해서 정답 확인)
> ```java
> public class Quiz {
>     static class Rare { static void go() { System.out.println("rare"); } }
>     static class Common { static void go() { System.out.println("common"); } }
>
>     public static void main(String[] args) {
>         if (args.length > 5) Rare.go();
>         Common.go();
>     }
> }
> ```
> **정답**:
> ```text
> [info][class,load] Quiz source: file:…/out/
> [info][class,load] Quiz$Common source: file:…/out/
> common
> ```
> **해설**: JVM은 실행한 길에서 필요할 때만 클래스를 로드해요. `args.length > 5`가 거짓이라 `Rare`는 **로드조차 되지 않아요.** 기본 세 번, Serial·Parallel·ZGC·`-Xint`로 한 번씩 실행해 모두 같았어요. 반면 이 클래스 파일에 장난감 닫힌 세계 분석기를 돌리면 `Quiz.main`, `Quiz$Rare.go`, `Quiz$Common.go` 세 메서드가 모두 "닿는 코드"로 잡혀요. 네이티브 이미지라면 `Rare`도 실행 파일에 들어간다는 뜻이에요.

> [!success] ➡️ 다음 노트
> [[17-09_마이크로벤치마크와_JMH|17-09 마이크로벤치마크와 JMH]] — 지금까지의 실습에서 "데우기", "결과 소비", "여러 번 재서 최소·중앙값"을 왜 했는지, 순진한 벤치마크가 어떻게 거짓말하는지 정리해요.

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작(장난감 분석기의 규칙, 진짜 분석과의 차이, 이미지 힙, Substrate VM, PGO) → 버전별 변화 → 다른 언어로 치면 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/17-08/` (`Native.java` — ① JVM 기준선, ② jlink, ③ 장난감 닫힌 세계 분석(RTA), ④ JVM이 로드한 것 / 분석 대상 앱 `app/NativeApp.java` / 기준선 측정용 `Mem.java` / 퀴즈 확인 `quiz/Quiz.java`)

> [!todo] 🛠️ 실습
> ```bash
> cd _examples/17-08
> javac -d out Native.java && java -Dstdout.encoding=UTF-8 -cp out Native      # 약 10초
> # GraalVM이 있다면(이 노트의 환경엔 없음)
> native-image -cp app-classes NativeApp && ./nativeapp B
> ```
> **변형 과제**
> 1. `NativeApp`의 `xs.stream()…` 한 줄을 지우고 분석기를 다시 돌려 보세요. 닿는 JDK 메서드가 몇 개 줄어드나요?
> 2. 분석기의 가상 호출 규칙을 "객체가 만들어진 타입만"에서 "로드된 모든 하위 타입"(CHA)으로 바꾸면 결과가 얼마나 커지나요? RTA가 왜 더 정밀한지 확인해 보세요.
> 3. 퀴즈 2의 `Rare`에 `static { System.out.println("init"); }`을 넣고, "빌드 시점 초기화"였다면 이 줄이 언제 찍혔을지 생각해 보세요.

### 🔬 내부 동작

#### 장난감 분석기의 규칙

실습의 분석기는 이렇게 동작해요. ① `main`을 시작점으로 넣어요. ② 닿은 메서드의 바이트코드를 훑어 `invokestatic`·`invokespecial`은 그 메서드를, `new C`는 "C의 객체가 생김"을, `getstatic`·`putstatic`은 그 클래스의 `<clinit>`을 닿은 것으로 표시해요. ③ `invokevirtual`·`invokeinterface`는 호출 지점의 (메서드 이름, 선언 타입)을 기록해 두고, 그 선언 타입의 하위 타입 중 **객체가 만들어진** 타입의 구현만 닿은 것으로 해요. 나중에 새 타입의 객체가 생기면 기록된 호출들을 다시 맞춰 봐요. ④ `invokedynamic`(람다)은 부트스트랩 인자의 메서드 핸들(람다 몸체)을 닿은 것으로 해요. ⑤ `ldc "문자열"` 바로 뒤의 `Class.forName`은 그 이름의 클래스를 넣어요. 이 단순한 규칙만으로도 "실행 여부와 상관없는 포함", "변수 이름 리플렉션의 누락"이 그대로 재현됐어요.

#### 진짜 분석은 더 정밀하다

네이티브 이미지의 분석은 **points-to 분석**이에요. "이 변수가 가리킬 수 있는 객체의 타입 집합"을 흐름을 따라 계산해서, 같은 인터페이스 호출이라도 그 지점에 실제로 올 수 있는 타입만 이어요. 장난감 RTA는 프로그램 전체에서 한 번이라도 만들어진 타입이면 다 이어서 더 많이 담아요. 또 GraalVM은 JDK의 일부를 네이티브 이미지용 코드로 **대체**(substitution)해서, 로깅·보안 관리자 같은 큰 영역이 끌려오지 않게 해요. 그래서 실제 이미지는 장난감 결과보다 작아요.

#### 이미지 힙과 Substrate VM

빌드 시점에 초기화된 클래스의 `static` 객체들은 **이미지 힙**으로 실행 파일 안에 그대로 담겨요. 실행하면 그 영역을 메모리에 매핑하는 것만으로 객체가 "이미 있는" 상태가 돼요(17-07의 CDS 미리 만든 객체와 같은 발상). 실행 파일 안에는 Substrate VM이라는 작은 런타임이 같이 들어가서 GC(커뮤니티판 기본은 Serial, Oracle GraalVM은 G1도), 스레드, 예외 처리, 안전 지점을 맡아요. 클래스 로더·바이트코드 검증기·인터프리터·JIT은 없어요.

#### PGO — 미리 모은 프로파일

JIT이 강한 이유는 실행 중 프로파일(17-02)이에요. 네이티브 이미지는 그게 없어서 가상 호출 인라이닝·분기 배치에서 손해를 봐요. Oracle GraalVM의 PGO는 계측용 이미지(`--pgo-instrument`)를 대표 부하로 돌려 프로파일 파일을 만들고, 그걸 넣어 다시 빌드(`--pgo`)해요. 17-07의 AOT 캐시가 훈련 실행의 프로파일을 담는 것과 같은 생각이에요. 다만 실행 중 가정이 깨져도 되돌릴(탈최적화) 수 없으니, 가정을 보수적으로 해요.

### 🕰️ 버전별 변화

| 시기 | 변화 | 근거 |
|---|---|---|
| JDK 9 | `jaotc` 실험 AOT 컴파일러(Graal 기반) | JEP 295 |
| JDK 10 | Graal을 실험 JIT으로(JVMCI) | JEP 317 |
| 2018 | GraalVM 1.0 | |
| JDK 17 | OpenJDK에서 실험 AOT·Graal JIT 제거 | JEP 410 |
| 2023 | "GraalVM for JDK 17/20"으로 JDK 버전에 맞춘 이름, Oracle GraalVM 무료 이용 약관(GFTC) | |
| 2025 | Oracle: GraalVM for JDK 24가 Java SE 제품으로서 마지막, Oracle JDK의 Graal JIT 옵션 중단, 다중 언어에 집중 | [ADTmag](https://adtmag.com/Articles/2025/09/30/Oracle-shifts-GraalVM-focus-away-from-Java.aspx) |
| 2026-08 | GraalVM 25.3.4.1 (커뮤니티판은 OpenJDK 25.0.4.1 기반) | [릴리스 노트](https://www.graalvm.org/release-notes/25.3/) |

### 🔁 다른 언어로 치면

- **Go, Rust, C**: 처음부터 실행 파일로 컴파일하는 "닫힌 세계"예요. 대신 리플렉션이 제한적이거나(Go의 `reflect`는 컴파일된 타입 정보만) 없어요.
- **C#(.NET)**: Native AOT가 거의 같은 길이에요. 쓰지 않는 코드를 잘라 내고(trimming), 리플렉션에는 주석·설정이 필요하고, 실행 중 코드 생성이 안 돼요.
- **Kotlin**: Kotlin/Native가 LLVM으로 실행 파일을 만들고, JVM용 Kotlin은 네이티브 이미지와도 함께 써요.

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "네이티브 이미지가 JVM보다 항상 빠르다"
> **사실**: 시작과 메모리는 보통 크게 앞서지만, 오래 도는 최고 처리량은 프로파일로 재최적화하는 JIT이 보통 더 높아요. PGO로 차이를 좁혀요.

> [!bug] 🙅 흔한 오해: "GraalVM = 네이티브 이미지"
> **사실**: GraalVM은 Graal JIT, 네이티브 이미지, 다중 언어(Truffle)를 담은 배포판이에요. 그중 Graal JIT은 OpenJDK·Oracle JDK에서 빠졌고, 네이티브 이미지는 GraalVM 배포판으로 계속돼요.

> [!bug] 🙅 흔한 오해: "추적 에이전트로 만든 설정이면 충분하다"
> **사실**: 에이전트는 실행한 길만 기록해요. 테스트가 지나가지 않은 리플렉션은 빠져요(실습의 변수 이름 `PluginB`처럼).

### 🏭 20년차 실무 노트

- **CI에서 네이티브 실행 파일로도 테스트하세요.** JVM에서 통과한 테스트가 네이티브에서 깨지는 건 흔해요. 리플렉션 누락은 대부분 "그 길을 실행해야" 드러나요.
- **빌드 비용을 계산에 넣으세요.** 네이티브 이미지 빌드는 수 분, 메모리 수 GB가 들어요. 빌드가 잦은 팀은 개발 중엔 JVM, 배포 단계에서만 네이티브로 가요.
- **관측 도구가 달라져요.** Java 에이전트 기반 APM, JMX, 힙 덤프 도구가 그대로 되지 않을 수 있어요. 도입 전에 운영 모니터링이 네이티브에서 되는지 먼저 확인하세요.

> [!danger] 🔥 실무 사고 — 네이티브로 바꾼 뒤 API 응답에서 필드가 사라졌어요
> **증상**: 시작 시간을 줄이려고 주문 조회 서비스를 네이티브 이미지로 바꿨어요. 배포 후 일부 응답에서 `discount` 객체가 `{}`로 나갔어요. 오류 로그는 없었어요. JVM으로 돌리는 테스트는 모두 통과했어요.
> **원인**: JSON 라이브러리가 리플렉션으로 `Discount` 클래스의 게터를 찾는데, 그 타입은 다형 필드(`Object promo`)에 실행 중에만 들어오는 타입이라 도달성 분석이 리플렉션 대상으로 잡지 못했고, 추적 에이전트를 돌린 테스트도 할인이 없는 주문만 썼어요. 메타데이터에 없는 클래스의 게터는 "없는 것"으로 보여, 라이브러리는 오류 없이 빈 객체를 썼어요(실습의 `PluginB`와 같은 구조).
> **해결**: 다형 필드에 올 수 있는 타입을 메타데이터에 모두 등록하고, 응답 스냅샷 테스트를 **네이티브 실행 파일로** 돌리는 CI 단계를 추가했어요.
> **교훈**: 닫힌 세계에서 "모르는 것"은 오류가 아니라 **없는 것**이 될 수 있어요. 네이티브로 갈 땐 네이티브로 테스트하세요.

### 🎤 면접 포인트

> [!question]- Q. GraalVM 네이티브 이미지는 어떻게 동작하고, JVM과 비교해 장단점은 무엇인가요?
> **답변 뼈대**: 네이티브 이미지는 빌드 시점에 `main`에서 출발하는 도달성 분석(points-to)으로 실행될 수 있는 코드만 모아 Graal 컴파일러로 미리 기계어로 만들고, 빌드 시점에 초기화된 객체를 이미지 힙으로 담아, Substrate VM이라는 작은 런타임과 함께 하나의 실행 파일로 만듭니다. 실행 중에 새 클래스가 생기지 않는다는 닫힌 세계 가정을 하므로 클래스 로딩·인터프리터·JIT 데우기가 없어 시작이 매우 빠르고 메모리가 적습니다. 대신 리플렉션·프록시·리소스·직렬화 같은 동적 기능은 메타데이터로 미리 알려야 하고, 실행 중 프로파일 기반 재최적화가 없어 최고 처리량은 보통 JIT보다 낮으며(PGO로 보완), 빌드가 오래 걸리고 일부 관측 도구가 제한됩니다. 그래서 서버리스·CLI처럼 자주 뜨고 지는 작업에 적합하고, 오래 도는 대용량 서버는 JIT가 유리한 경우가 많습니다.
> **꼬리 질문** → "OpenJDK만으로 시작을 줄이려면?" → AOT 캐시(JDK 24~, Project Leyden)로 클래스 로드·링크와 프로파일을 미리 담고, `jlink`로 필요한 모듈만 담은 런타임을 만듭니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 리눅스 6.18 x86_64, CPU 2개, GraalVM 없음): `Native.java`(① 40.7 ms·41,800 KiB / 60.6 ms·43,980 KiB · JDK 380 MiB, ② `jdeps` → java.base · `jlink` 81 MiB(CDS 포함), CDS 없이 54 MiB에 hello 73 ms → 포함 39 ms, ③ 0.97초 · 19,241 메서드 · 2,517 타입 · 1,826 객체 타입 · 포함/빠짐 · 동적 호출 지점 · `PluginB` 등록 시 포함, ④ 로드 829개 · 실행 중 생성 16개), 퀴즈 2(기본 세 번 + Serial·Parallel·ZGC·`-Xint` 동일, 장난감 분석에서 `Quiz$Rare.go` 포함)
- [GraalVM 25.3 릴리스 노트(25.3.4.1, 2026-08-25, JDK 25.0.4.1 기반)](https://www.graalvm.org/release-notes/25.3/), [Oracle shifts GraalVM focus away from Java (ADTmag, 2025-09-30)](https://adtmag.com/Articles/2025/09/30/Oracle-shifts-GraalVM-focus-away-from-Java.aspx), [GraalVM CE 25.1.3 Native Image hello world 6.5MB (Phoronix)](https://phoronix.com/news/GraalVM-Community-25.1.3), JEP 295(AOT Compilation), JEP 317(Experimental Java-Based JIT Compiler), JEP 410(Remove the Experimental AOT and JIT Compiler)
