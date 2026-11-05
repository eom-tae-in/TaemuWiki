---
id: "02-02"
title: JDK·JRE·JVM
part: "[[02-00_자바_시작하기_지도]]"
level: 1
since: ""
checked_jdk: 25
status: review
prereq: ["[[02-01_자바란_무엇인가]]"]
aliases: [JDK, JRE, JVM, Java Development Kit, Java Runtime Environment, Java Virtual Machine, 자바 개발 도구, 자바 실행 환경, jlink, 맞춤 런타임, 런타임 이미지, java.base, jdeps, 모듈]
tags: [java/start, level/1]
---

# 02-02. JDK·JRE·JVM — 자바를 설치하면 무엇을 받나

> [!abstract] 🧭 이 노트의 자리
> **앞에서** "자바"가 언어·JVM·표준 라이브러리를 아우르는 플랫폼이라는 걸 봤어요([[02-01_자바란_무엇인가|02-01]]).
> **이 노트**에서는 그 플랫폼을 실제로 설치할 때 받는 **JDK**, 예전에 따로 있던 **JRE**, 그리고 그 안의 **JVM**이 각각 무엇이고 어떻게 포함 관계를 이루는지 봐요. JRE가 왜 사라졌는지, 대신 무엇을 쓰는지도요.
> **다음**에는 JDK를 만드는 곳이 여러 군데인 이유와 라이선스를 봐요: [[02-03_JDK_배포판과_라이선스|02-03 JDK 배포판과 라이선스]]
>
> **본편** 약 13분 · **🔎 더 깊이**는 두 번째 읽을 때 · 난이도 🌱 Lv1

## 1. 한 문장으로, 그리고 비유

> **JVM은 바이트코드를 실행하는 엔진, JRE는 JVM에 표준 라이브러리를 더한 "실행 세트", JDK는 JRE에 컴파일러 같은 개발 도구를 더한 "개발 세트"예요.**

> [!tip] 🏭 자바 공장 비유 — 공장, 공장 + 부품 창고, 공장 + 부품 창고 + 설계 사무실
> - **JVM** = 공장 건물과 기계. 공용어 지시서(바이트코드)를 받아 실제로 일을 해요
> - **JRE** = 공장 + **표준 부품 창고**(표준 라이브러리). 완성된 지시서를 받아 **돌리기만** 하는 지점에 필요한 세트예요
> - **JDK** = 공장 + 부품 창고 + **설계 사무실**(번역가 `javac`, 지시서 판독기 `javap`, 공장 진단 도구 `jcmd` …). 지시서를 **만들고** 돌리는 본사에 필요한 세트예요
>
> **비유가 깨지는 지점**: 요즘은 "돌리기만 하는 지점"용 세트(JRE)를 오라클이 따로 만들어 주지 않아요. 대신 각 지점이 **필요한 부품만 골라 담은 맞춤 세트**를 직접 만들어요(jlink, 5장).

## 2. 왜 필요할까 — "자바를 깔아 주세요"가 무슨 뜻일까

자바 프로그램을 실행하려면 "자바가 깔려 있어야" 해요. 그런데 다운로드 페이지에는 JDK가 있고, 옛 문서에는 JRE가 나오고, 오류 메시지에는 JVM이 나와요. 이걸 구별하지 못하면 이런 일이 생겨요.

- 서버에 실행용만 깔았더니 `javac`가 없다고 나와요(`javac: command not found`).
- 도커 이미지에 전체 JDK를 넣었더니 이미지가 수백 MB가 됐어요.
- 문제를 진단하려고 `jcmd`를 치려는데 운영 서버에는 없어요.

무엇이 무엇을 포함하는지 알면 어디에 무엇을 깔아야 하는지 바로 정할 수 있어요.

## 3. 세 가지의 포함 관계

```mermaid
flowchart TB
    subgraph JDK["JDK — 개발 세트"]
        direction TB
        T["개발 도구<br>javac · javap · jshell · jdb<br>jcmd · jlink · jar …"]
        subgraph JRE["JRE — 실행 세트 (개념)"]
            direction TB
            L["표준 라이브러리<br>java.base · java.sql · java.net.http …"]
            subgraph JVM["JVM — 실행 엔진"]
                E["클래스 로더 · 인터프리터 · JIT · GC"]
            end
        end
    end

    classDef purple fill:#F3F0FF,stroke:#7048E8,color:#1F2328
    classDef gray fill:#F1F3F5,stroke:#868E96,color:#1F2328
    classDef blue fill:#E7F0FF,stroke:#2F6FEB,color:#1F2328
    class T purple
    class L gray
    class E blue
```

| | 들어 있는 것 | 누가 필요로 하나 |
|---|---|---|
| **JVM** (Java Virtual Machine) | 바이트코드를 불러오고(클래스 로더), 실행하고(인터프리터·JIT), 메모리를 관리하는(GC) 엔진 | 모든 자바 프로그램 |
| **JRE** (Java Runtime Environment) | JVM + 표준 라이브러리 + `java` 실행 명령 | 완성된 자바 프로그램을 **실행만** 하는 곳 |
| **JDK** (Java Development Kit) | JRE + 컴파일러(`javac`)와 개발·진단 도구 | 자바로 **개발**하는 곳, 진단이 필요한 서버 |

JDK 25의 `bin` 폴더에는 실행 파일이 30개 있어요(이 노트를 쓸 때 확인한 목록이에요).

```text
jar jarsigner java javac javadoc javap jcmd jconsole jdb jdeprscan jdeps jfr jhsdb jimage
jinfo jlink jmap jmod jnativescan jpackage jps jrunscript jshell jstack jstat jstatd
jwebserver keytool rmiregistry serialver
```

이 중 **실행에 꼭 필요한 건 `java` 하나**예요. 나머지는 개발·진단·포장용 도구예요. 앞으로 자주 쓸 것만 먼저 알아 두세요.

| 도구 | 하는 일 | 자세히 |
|---|---|---|
| `javac` | 소스(`.java`) → 바이트코드(`.class`) | [[02-07_javac와_java\|02-07 javac와 java]] |
| `java` | 바이트코드 실행 (소스 파일을 바로 실행하기도 해요) | [[02-07_javac와_java\|02-07 javac와 java]] |
| `jshell` | 코드를 한 줄씩 바로 실행해 보는 대화형 도구 | [[02-09_JShell로_실험하기\|02-09 JShell로 실험하기]] |
| `javap` | `.class` 파일 들여다보기(바이트코드 보기) | 01-01 실습 |
| `jcmd` | 실행 중인 JVM에 명령 보내기(스레드 덤프, 힙 정보 …) | [[18-02_jcmd_하나로_끝내기\|18-02 jcmd 하나로 끝내기]] |
| `jlink` | 필요한 모듈만 담은 맞춤 런타임 만들기 | 5장 |

**핵심 정리** — JVM ⊂ JRE ⊂ JDK. 실행에는 JVM + 표준 라이브러리(JRE에 해당)가, 개발에는 거기에 도구를 더한 JDK가 필요해요.

## 4. JRE는 어디로 갔을까

자바 8까지 오라클은 **JDK**(개발용)와 **JRE**(실행용)를 따로 배포했어요. 일반 사용자는 JRE만 깔면 됐어요. 웹 브라우저에서 애플릿을 돌리거나, 바탕화면에서 자바 프로그램을 실행하던 시절이에요.

**자바 11부터 오라클은 JRE를 따로 배포하지 않아요.** 이유는 세 가지예요.

1. **브라우저 플러그인 시대가 끝났어요.** 애플릿과 Java Web Start(웹에서 내려받아 실행하는 기능)가 자바 11에서 빠지면서, "일반 사용자 PC에 자바 실행 환경을 미리 깔아 둔다"는 모델이 필요 없어졌어요.
2. **모듈 시스템(자바 9)이 생겼어요.** 표준 라이브러리가 `java.base`, `java.sql`, `java.desktop` 같은 **모듈 69개**로 나뉘었고(JDK 25 기준), 이제 프로그램마다 필요한 모듈만 골라 담은 런타임을 만들 수 있어요.
3. **배포 방식이 바뀌었어요.** 요즘 자바 프로그램은 서버나 컨테이너에 **런타임을 함께 넣어서** 배포해요. 공용 JRE를 기다릴 필요가 없어요.

> [!warning] ⚠️ 함정: "JRE만 있으면 되겠지"는 진단할 때 후회해요
> 운영 서버나 컨테이너에 실행용 런타임만 넣으면 이미지가 작아지는 대신 `jcmd`, `jstack` 같은 진단 도구가 없어요. 장애가 났을 때 스레드 덤프 하나 뜨기 어려워져요. 작은 이미지를 쓰더라도 **진단 방법을 미리 정해 두세요**(진단 도구가 든 이미지를 따로 두기, JFR을 켜 두기 등) → [[18-01_JDK_도구_지도|18-01 JDK 도구 지도]]

참고로 오라클 말고 다른 배포판(이클립스 Temurin 등)은 지금도 **JRE 형태의 패키지**를 따로 내놓기도 해요. 개념으로서 "실행 전용 세트"는 여전히 쓰이는 셈이에요(→ [[02-03_JDK_배포판과_라이선스|02-03 JDK 배포판과 라이선스]]).

**핵심 정리** — 자바 11부터 오라클은 JRE를 따로 배포하지 않아요. 애플릿 시대가 끝났고, 모듈 시스템 덕분에 필요한 것만 담은 런타임을 직접 만들 수 있기 때문이에요.

## 5. jlink — 내 프로그램 전용 런타임 만들기

**`jlink`** 는 필요한 모듈만 골라 **맞춤 런타임**을 만드는 JDK 도구예요(자바 9부터). 간단한 프로그램이 어떤 모듈을 쓰는지 `jdeps`로 확인하고, 그 모듈만 담은 런타임을 만들어 봤어요(실습 1, JDK 25).

```bash
jdeps --print-module-deps classes       # → java.base   (기본 모듈 하나면 충분)
jlink --add-modules java.base --output mini \
      --strip-debug --no-header-files --no-man-pages
mini/bin/java -cp classes Hello
```

```text
안녕, 작은 자바 런타임!
실려 있는 모듈: 1개
```

| | 크기 | 모듈 |
|---|---|---|
| 전체 JDK 25 (이 노트의 실습 환경) | 약 331MB | 69개 + 개발 도구 |
| `jlink`로 만든 런타임 (`java.base`만) | 약 55MB | 1개 |
| 위 + 압축 옵션 `--compress zip-9` | 약 42MB | 1개 |

`mini/bin`에는 `java`와 `keytool` 두 개만 있어요. 이게 오늘날의 "JRE"예요. 표준 JRE 하나를 모두가 나눠 쓰는 대신, **프로그램마다 딱 맞는 실행 세트**를 만들어 함께 배포해요.

> [!example]- 🔮 예측해 보기: `java.base`만 담은 런타임에서 `java.sql.Connection`을 쓰는 프로그램을 실행하면 어떻게 될까요? (생각한 뒤 펼치기)
> **`NoClassDefFoundError`(또는 클래스를 찾지 못하는 오류)로 실패해요.** `java.sql` 패키지는 `java.base`가 아니라 `java.sql` 모듈에 있어요. 그래서 맞춤 런타임을 만들 때는 `jdeps`로 필요한 모듈을 먼저 확인하고(`--print-module-deps`), 리플렉션처럼 `jdeps`가 못 보는 사용까지 테스트로 확인해야 해요.

**핵심 정리** — `jlink`로 필요한 모듈만 담은 런타임을 만들 수 있어요. 오늘날의 JRE는 "프로그램마다 만드는 맞춤 실행 세트"예요.

## 6. 📌 한 장 요약

> [!success] 📌 한 장 요약 — 복습할 땐 이것만
> 1. **JVM** = 바이트코드 실행 엔진(클래스 로더·인터프리터·JIT·GC)
> 2. **JRE** = JVM + 표준 라이브러리 → 실행용. **JDK** = JRE + 개발 도구(`javac`·`javap`·`jshell`·`jcmd`·`jlink` …) → 개발용
> 3. 포함 관계: **JVM ⊂ JRE ⊂ JDK**. 실행에 꼭 필요한 명령은 `java` 하나
> 4. 자바 11부터 오라클은 JRE를 따로 배포하지 않아요(애플릿 종료 + 모듈 시스템 + 런타임을 함께 배포하는 방식)
> 5. 표준 라이브러리는 **모듈**로 나뉘어 있어요(JDK 25에 69개, 핵심은 `java.base`)
> 6. **`jdeps`** 로 필요한 모듈을 찾고 **`jlink`** 로 맞춤 런타임을 만들어요(실습: 331MB → 42~55MB)

## 7. ✅ 스스로 설명해 보기

- [ ] JVM, JRE, JDK를 포함 관계로 설명할 수 있다
- [ ] 실행만 하는 서버와 개발하는 컴퓨터에 각각 무엇이 필요한지 말할 수 있다
- [ ] 오라클이 자바 11부터 JRE를 따로 배포하지 않는 이유를 말할 수 있다
- [ ] `jlink`가 무엇을 만드는 도구인지 말할 수 있다

> [!example]- 🧩 퀴즈 1: 운영 서버에서 `javac`는 없는데 `java -version`은 잘 나와요. 이 서버에서 할 수 있는 일과 없는 일은? (클릭해서 정답 확인)
> **정답**: 이미 컴파일된 자바 프로그램(`.class`, `.jar`)은 **실행할 수 있어요.** 소스를 **컴파일할 수는 없어요.**
> **해설**: 실행용 런타임(JRE에 해당)만 깔린 상태예요. 단, 자바 11부터는 `java Hello.java`처럼 소스 파일 하나를 바로 실행하는 기능이 있는데, 이 기능은 `jdk.compiler` 모듈이 런타임에 들어 있어야 동작해요. 맞춤 런타임에는 보통 없어요.

> [!example]- 🧩 퀴즈 2: 도커 이미지 크기를 줄이려고 할 때 쓸 수 있는 방법 두 가지는? (클릭해서 정답 확인)
> **정답**: (1) 전체 JDK 대신 **실행용 이미지**(배포판이 내놓는 JRE 이미지)를 쓰기, (2) **`jlink`로 맞춤 런타임**을 만들어 넣기
> **해설**: 둘 다 개발 도구를 빼서 작아져요. 대신 진단 도구도 빠지니, 장애 때 어떻게 들여다볼지 함께 정해 둬요 → [[20-10_컨테이너로_배포하기|20-10 컨테이너로 배포하기]]

> [!success] ➡️ 다음 노트
> [[02-03_JDK_배포판과_라이선스|02-03 JDK 배포판과 라이선스]] — JDK를 내려받으려고 보니 오라클, 이클립스, 아마존, 마이크로소프트… 왜 이렇게 많을까? 무엇을 써도 될까?

---

## 🔎 더 깊이 — 두 번째 읽을 때

> [!info] 여기부터는 2회독용이에요
> 직접 해보기 → 내부 동작 → 버전별 변화 → 흔한 오해 → 실무 → 면접 순서예요.

### 🛠️ 직접 해보기

실습 파일: `_examples/02-02/Hello.java`

> [!todo] 🛠️ 실습 1 — 나만의 작은 런타임 만들기
> ```bash
> cd _examples/02-02
> javac -d classes Hello.java
> jdeps --print-module-deps classes
> jlink --add-modules java.base --output mini --strip-debug --no-header-files --no-man-pages
> du -sh mini                          # 크기 확인 (Windows는 탐색기 속성)
> mini/bin/java -cp classes Hello      # 실려 있는 모듈: 1개
> java -cp classes Hello               # 전체 JDK에서는 실려 있는 모듈이 수십 개
> ```
> **바꿔 볼 것**: `--add-modules java.base,java.sql`로 만들면 크기가 얼마나 늘어나는지 보세요. `mini/bin/java --list-modules`로 들어 있는 모듈 목록도 확인해요.

> [!todo] 🛠️ 실습 2 — 내 JDK 들여다보기
> ```bash
> java --list-modules | wc -l          # 모듈 수 (JDK 25: 69)
> ls "$(dirname "$(dirname "$(readlink -f "$(which java)")")")/bin"   # 리눅스: 도구 목록
> ls "$(/usr/libexec/java_home)/bin"    # macOS: 도구 목록
> cat "$(/usr/libexec/java_home)/release"   # macOS: 이 JDK를 누가 만들었는지(IMPLEMENTOR)
> ```

### 🔬 내부 동작

#### JDK 폴더의 생김새

| 폴더 | 들어 있는 것 |
|---|---|
| `bin/` | `java`, `javac` 등 실행 파일 |
| `lib/` | JVM 본체(`server/libjvm.so` 등), 표준 라이브러리를 압축해 담은 **`modules`** 파일, 설정 |
| `conf/` | 보안·네트워크·로깅 설정 파일 |
| `jmods/` | `jlink`가 재료로 쓰는 모듈 파일들(배포판에 따라 없을 수 있어요) |
| `include/` | C로 자바와 연결할 때(JNI) 쓰는 헤더 |
| `release` | 버전·만든 곳(`IMPLEMENTOR`) 등이 적힌 텍스트 파일 |

자바 8까지의 JDK에는 `jre/`라는 하위 폴더와 표준 라이브러리 전체를 담은 거대한 **`rt.jar`** 가 있었어요. 자바 9의 모듈화(JEP 220)로 둘 다 사라지고, 표준 라이브러리는 `lib/modules`라는 하나의 이미지 파일(jimage 형식)에 모듈별로 담겼어요.

#### JVM은 사실 라이브러리예요

`bin/java`는 작은 실행 파일(런처)이고, 진짜 JVM은 `lib/server/libjvm.so`(macOS는 `libjvm.dylib`, 윈도는 `jvm.dll`) 같은 **공유 라이브러리**예요. 런처가 명령줄 옵션을 읽고 이 라이브러리를 불러 JVM을 띄워요. 그래서 C로 만든 프로그램 안에 JVM을 띄울 수도 있어요(JNI의 Invocation API).

#### 진짜 "JRE 없는 실행"도 있어요

GraalVM 네이티브 이미지는 프로그램을 **JVM 없이 도는 실행 파일**로 AOT 컴파일해요(01-07). 이 경우 JVM도 JRE도 필요 없지만, 실행 중 최적화(JIT)와 일부 동적 기능을 포기해요 → [[17-08_GraalVM과_네이티브_이미지|17-08 GraalVM과 네이티브 이미지]]

### 🕰️ 버전별 변화

| 버전 | 변화 | 근거 |
|---|---|---|
| ~8 | JDK와 JRE를 따로 배포. JDK 안에 `jre/` 폴더와 `rt.jar` | |
| 9 | **모듈 시스템**, 모듈화된 런타임 이미지(`rt.jar`·`jre/` 폴더 제거), **`jlink`**, `jdeps --print-module-deps` 등 | JEP 200, JEP 220, JEP 282 |
| 11 | 오라클이 JRE 별도 배포 중단. 애플릿·Java Web Start 등 배포 기술 제거 | Oracle JDK 11 릴리스 노트 |
| 14 | `jpackage` (설치 파일 만들기, 16에서 정식) | JEP 343, JEP 392 |
| 24 | `jmods/` 없이도 `jlink`로 런타임을 만들 수 있게(배포판 선택 사항) | JEP 493 |

### ⚠️ 흔한 오해

> [!bug] 🙅 흔한 오해: "JVM은 하나뿐이다"
> **사실**: JVM은 **명세(JVMS)** 이고, 그걸 구현한 제품이 여러 개예요. 가장 널리 쓰이는 건 OpenJDK의 **HotSpot**이고, IBM 계열의 **OpenJ9**, 오라클의 **GraalVM** 등이 있어요 → [[15-02_JVM_명세와_구현|15-02 JVM 명세와 구현]]

> [!bug] 🙅 흔한 오해: "JRE가 사라졌으니 자바 프로그램을 실행하려면 무조건 JDK 전체를 깔아야 한다"
> **사실**: 실행만 할 거면 배포판의 실행용 패키지(JRE 이미지)나 `jlink`로 만든 맞춤 런타임으로 충분해요. 오라클이 **따로 배포하지 않을 뿐** 실행용 세트라는 개념은 그대로예요.

### 🏭 20년차 실무 노트

- **개발 PC에는 JDK, 운영에는 작게.** 운영 컨테이너는 실행용 이미지나 jlink 런타임으로 줄이되, 진단용으로 `jcmd`가 든 이미지를 하나 더 준비해 두거나 JFR을 상시로 켜 두는 팀이 많아요.
- **`jdeps`는 업그레이드 도구이기도 해요.** `jdeps --jdk-internals my.jar`로 프로그램이 JDK 내부 API(`sun.misc.*` 등)를 쓰는지 찾아요. 버전을 올릴 때 깨지는 지점을 미리 알려 줘요 → [[27-18_마이그레이션_가이드|27-18 마이그레이션 가이드]]
- **데스크톱 앱 배포는 `jpackage`.** 사용자 PC에 자바를 깔게 하는 대신, 런타임을 품은 설치 파일(`.dmg`, `.msi`, `.deb`)을 만들어 배포해요 → [[20-05_jlink·jpackage|20-05 jlink·jpackage]]

### 🎤 면접 포인트

> [!question]- Q. JDK, JRE, JVM의 차이는?
> **답변 뼈대**: JVM은 바이트코드를 실행하는 가상 머신이고, JRE는 JVM에 표준 라이브러리를 더한 실행 환경, JDK는 JRE에 컴파일러(`javac`)와 개발·진단 도구를 더한 개발 키트입니다. 포함 관계는 JVM ⊂ JRE ⊂ JDK입니다.
> **꼬리 질문** → "요즘도 JRE를 쓰나요?" → 오라클은 자바 11부터 JRE를 따로 배포하지 않고, 대신 모듈 시스템과 `jlink`로 애플리케이션에 맞춘 런타임을 만들어 함께 배포하는 방식을 권장합니다. 일부 배포판은 여전히 JRE 패키지를 제공합니다.

### 🔗 근거

- 실행 확인(JDK 25.0.4, 우분투): `bin/` 도구 30개, `java --list-modules` 69개, JDK 폴더 약 331MB, `jdeps --print-module-deps`, `jlink --add-modules java.base`로 만든 런타임 약 55MB(`--compress zip-9`로 약 42MB), 부트 레이어 모듈 수(전체 JDK 61개, 맞춤 런타임 1개)
- JEP 200 (The Modular JDK), JEP 220 (Modular Run-Time Images), JEP 282 (jlink), JEP 343·392 (jpackage), JEP 493 (Linking Run-Time Images without JMODs)
